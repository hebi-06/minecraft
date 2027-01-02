package mmorpg.fabric.boss;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import mmorpg.core.Obj;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 보스 필드 (2026-11-28 사용자: "보스 이제 재단을 안만들고 필드형태로 만들거고 누가 이미 레이드를 시작하면 못 들어오게"): 제단 블록 없는 보스 자리
 * (Arena.Altar.field — 섬 맵의 보스 신전) 의 싸움 원.
 * <ul>
 * <li>원 안쪽 (반지름 = 설정 arena.radius) 에 들어가면 도전 창 ("안쪽 들어가면 도전창 뜨게") — 취소하면 원 밖으로 나갔다 들어올 때 다시.</li>
 * <li>도전 → 소환 (BOSS.summonDelay) 동안 결계가 닫힘, 닫힐 때 원 안에 있던 사람만 참가 ("시작 때 있던 사람만").</li>
 * <li>싸우는 동안: 참가자가 아닌 사람은 원에 들어올 수 없음 (밖으로 밀림), 참가자는 걸어서 나갈 수 없음 (안으로 밀림) — 쓰러진 참가자는 관전 (2027-01-02
 * {@link BossGraves}), 순간이동으로 나간 참가자는 끝날
 * 때까지 다시 못 들어옴. 접속이 끊긴 참가자는 자리가 남음.</li>
 * <li>끝나면 (처치 · 전멸 · 초기화) 결계가 풀림 (싸움이 없어짐).</li>
 * <li>파티 (2026-12-04 wip 와 합침): {@link #startRule} = Parties.startRule — 접속한 파티원이 모두 원 안에 있어야 도전 ("파티 다 들어와야 가능").
 * 결계가 닫힐 때 원 안의 사람 가운데 도전한 파티 (Bosses.allowed) 만 참가자가 되고, 나머지는 밖으로 밀림.</li>
 * </ul>
 */
public final class BossFields {
    private BossFields() {}

    /** 도전 전 확인 (by = 누른 사람, inside = 지금 원 안의 사람) → 막는 까닭 (null = 도전 가능). 기본 = 파티원이 모두 원 안 (시험이 바꿔 끼울 수 있음) */
    public static BiFunction<ServerPlayer, List<ServerPlayer>, String> startRule = mmorpg.fabric.party.Parties::startRule;

    /**
     * 2026-12-04 이야기 위상이 막은 사람 (예: 7-2 헬헤임 신전 문이 닫힌 사람 — field.HelGate 가 끼움): 원에 들어와도 도전 창이 뜨지 않고, 원 안의 사람 (도전 · 참가자)
     * 으로 세지 않음 (위상 쪽이 밖으로 밀어냄)
     */
    public static BiPredicate<ServerPlayer, Arena.Altar> sealed = (p, a) -> false;

    /**
     * 2026-12-19 이야기가 연 보스 (신의 시험 — 이나에는 번개 나라 의뢰 10단계 「벼락맞이」 를 받은 사람부터 · 끝낸 뒤에는 다시 도전): 막힌 사람은 sealed 와 같이
     * 도전 창이 뜨지 않고 원 안의 사람으로 세지 않음 (밀어내지 않음 — 둘러볼 수는 있음). quest.SideQuests 가 끼움
     */
    public static BiPredicate<ServerPlayer, Arena.Altar> storyLock = (p, a) -> false;
    /** 이야기 잠금 안내 (원에 들어온 막힌 사람에게 — 키 → 글) */
    public static java.util.function.Function<String, String> storyLockText = k -> null;

    static final int EVERY = 4;
    /** 결계 그림 (싸우는 동안 · 틱 간격) */
    static final int WALL_EVERY = 10;

    /** 지난번 확인 때 원 안에 있던 사람 (들어옴 = 이번에 처음 안) */
    private static final Map<Arena.Altar, Set<UUID>> inside = new HashMap<>();
    /** 도전 창을 띄운 때 (같은 사람에게 2초 안에 다시 띄우지 않음) */
    private static final Map<UUID, Long> asked = new HashMap<>();
    /** 밀림 알림 때 */
    private static final Map<UUID, Long> warned = new HashMap<>();

    /** 원 안인지 (가로 반지름 R · 높이는 바닥 3칸 아래 ~ 천장) */
    static boolean in(Arena.Altar a, ServerPlayer p, double R) {
        Arena.Size s = Arena.arenaSize(a);
        if (p.getY() < a.y - 3 || p.getY() > a.y + s.height() + 1) return false;
        Vec3 c = Arena.arenaCenter(a);
        return Math.hypot(p.getX() - c.x, p.getZ() - c.z) <= R;
    }

    /** 지금 원 안의 사람 (관전 · 죽은 사람 빼고) */
    public static List<ServerPlayer> insidePlayers(Arena.Altar a) {
        ServerLevel level = Arena.levelOf(a);
        List<ServerPlayer> out = new ArrayList<>();
        if (level == null) return out;
        double R = Arena.arenaSize(a).radius();
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.isAlive() && in(a, p, R) && !sealed.test(p, a) && !storyLock.test(p, a)) out.add(p);
        return out;
    }

    /** 결계가 닫혀 참가자가 정해진 싸움인지 */
    public static boolean locked(Bosses.Enc enc) {
        return enc != null && enc.locked != null && enc.lockedAt > 0;
    }

    /** 참가자인지 (닫히지 않은 싸움이면 누구나) */
    public static boolean allowed(Bosses.Enc enc, ServerPlayer p) {
        return !locked(enc) || enc.locked.contains(p.getUUID());
    }

    // ------------------------------------------------------------ 도전

    /** 원에 들어옴: 웅크린 관리자 = 관리 창, 재사용 대기 = 알림, 아니면 도전 창 */
    static void entered(ServerPlayer p, Arena.Altar a) {
        long now = Tasks.now();
        Long last = asked.get(p.getUUID());
        if (last != null && now - last < 40) return;
        asked.put(p.getUUID(), now);
        // 2026-12-20 같은 제단의 이야기 갈래 (7장 헬 — 7-4 를 진행 중인 사람에게는 이야기 헬)
        Obj def = Arena.BOSSES.obj(Bosses.keyFor(p, a));
        if (p.isShiftKeyDown() && Arena.canManage(p)) {
            Bosses.manageMenu(p, a);
            return;
        }
        double left = Bosses.waitOf(p, a);
        if (left > 0) {
            String raid = RaidWeekly.lockedText(def, left);
            BossKit.notify(p, raid != null ? raid : "§7" + def.str("name") + "에게 다시 도전하기까지 §f" + Bosses.fmtTime(left) + " §8(재사용 대기는 사람마다)", raid != null ? 100 : 60);
            return;
        }
        // 2026-12-24 (3) 처음 오는 보스 제단: 연출 「보스 제단」 먼저 (quest.TheaterScenes — 처음엔 끝까지) → 끝난 뒤 아직 원 안이고 싸움이 없으면 도전 창
        if (mmorpg.fabric.quest.TheaterScenes.firstThen(p, mmorpg.fabric.quest.TheaterScenes.BOSS, () -> {
            asked.remove(p.getUUID());
            if (Bosses.encounterAt(a) == null && insidePlayers(a).contains(p)) entered(p, a);
        })) {
            return;
        }
        Bosses.askChallenge(p, a, def, sel -> {
            if (sel != 0) {
                BossKit.notify(p, "§7다시 도전하려면 원 밖으로 나갔다가 들어오세요", 60);
                return;
            }
            start(p, a);
        });
    }

    /** 도전 (창의 "도전"): 원 안에서 · 싸움이 없고 · 재사용 대기가 아니고 · startRule 이 막지 않으면 소환 (결계가 닫히기 시작) */
    public static Bosses.Enc start(ServerPlayer by, Arena.Altar a) {
        if (Bosses.encounterAt(a) != null || !a.built || !Arena.altars().contains(a)) return null;
        if (by != null && Bosses.waitOf(by, a) > 0) return null;
        if (by == null && (a.cooldownUntil - System.currentTimeMillis()) / 1000.0 > 0) return null;
        List<ServerPlayer> in = insidePlayers(a);
        if (by != null && !in.contains(by)) {
            BossKit.notify(by, "§7원 안에서 도전해야 합니다", 60);
            return null;
        }
        // 2026-12-27 주간 레이드 (RaidWeekly): 파티 minPlayers 명 이상 · 레이드를 연 사람
        String why = RaidWeekly.check(by, a, in);
        if (why == null) why = startRule.apply(by, in);
        if (why != null) {
            if (by != null) BossKit.notify(by, why, 80);
            return null;
        }
        Bosses.Enc enc = Bosses.summon(a, by);
        if (enc == null) return null;
        enc.locked = new LinkedHashSet<>();
        for (ServerPlayer p : in) mmorpg.fabric.vanilla.VanillaMenu.closeBoss(p); // 2027-01-02 같이 온 동료의 도전 창
        double sec = Arena.BOSS.num("summonDelay") / 20.0;
        for (ServerPlayer p : BossKit.audience(enc)) {
            BossKit.notify(p, "§c결계가 §f" + Math.round(sec) + "초 §c뒤 닫힙니다 §8· §7그때 원 안에 있는 사람만 싸웁니다", 60);
        }
        return enc;
    }

    /** 결계 닫기 (소환이 끝나 보스가 나올 때 — Bosses.tick): 원 안의 사람 가운데 도전한 파티 (Bosses.allowed) = 참가자. 아무도 없으면 싸움을 거둠 */
    static void lock(Bosses.Enc enc) {
        if (enc.locked == null || enc.lockedAt > 0 || !enc.alive) return;
        enc.locked.clear();
        for (ServerPlayer p : insidePlayers(enc.a)) if (Bosses.allowed(enc, p)) enc.locked.add(p.getUUID());
        enc.lockedAt = Tasks.now();
        if (enc.locked.isEmpty()) {
            Bosses.endEncounter(enc, "empty");
            return;
        }
        Vec3 c = enc.center;
        double R = Arena.arenaSize(enc.a).radius();
        double[] col = BossKit.rgb(enc.def, "color");
        SkillFx.fx(enc.dim, "rpg:shock_ring", new Vec3(c.x, c.y + 0.15, c.z), Opt.of("dir", Vec3.ZERO, "size", R, "life", 0.9, "color", col, "alpha", 0.9));
        BossKit.play(enc.dim, "block.respawn_anchor.set_spawn", c, 0.6, 2.5);
        wall(enc, 3);
        for (ServerPlayer p : BossKit.audience(enc)) {
            boolean mine = enc.locked.contains(p.getUUID());
            BossKit.notify(p, mine ? "§c결계가 닫혔습니다 §8· §f참가자 " + enc.locked.size() + "명 §8· §7나가면 다시 들어올 수 없습니다"
                    : "§c결계가 닫혔습니다 §8· §7싸움이 끝날 때까지 들어갈 수 없습니다", 80);
        }
    }

    // ------------------------------------------------------------ 틱

    static void tick(long now) {
        if (now % EVERY != 0) return;
        for (Arena.Altar a : Arena.altars()) {
            if (!a.field || !a.built) continue;
            ServerLevel level = Arena.levelOf(a);
            if (level == null) continue;
            try {
                tickField(a, level, now);
            } catch (RuntimeException e) {
                mmorpg.fabric.Mmorpg.LOG.warn("[mmorpg] boss field " + a, e);
            }
        }
        if (now % 1200 == 0) {
            asked.entrySet().removeIf(e -> now - e.getValue() > 1200);
            warned.entrySet().removeIf(e -> now - e.getValue() > 1200);
            // 2026-12-24 목록에서 빠진 제단의 결계 벽은 내림
            List<Arena.Altar> live = Arena.altars();
            BARRIERS.entrySet().removeIf(e -> {
                if (live.contains(e.getKey())) return false;
                e.getValue().lower();
                return true;
            });
        }
    }

    /** 2027-01-02 원 안에서 일어난 사람 (BossGraves.ended): 이미 안에 있던 것으로 — 도전 창이 바로 뜨지 않게 (나갔다 들어오면 뜸) */
    static void settle(Arena.Altar a, UUID id) {
        inside.computeIfAbsent(a, k -> new HashSet<>()).add(id);
        asked.put(id, Tasks.now());
    }

    private static void tickField(Arena.Altar a, ServerLevel level, long now) {
        Bosses.Enc enc = Bosses.encounterAt(a);
        Arena.Size size = Arena.arenaSize(a);
        double R = size.radius();
        Vec3 c = Arena.arenaCenter(a);
        Set<UUID> was = inside.computeIfAbsent(a, k -> new HashSet<>());
        Set<UUID> seen = new HashSet<>();
        boolean fight = enc != null && locked(enc) && ("fight".equals(enc.state) || "intro".equals(enc.state)); // 2026-12-23 입장 연출 동안도 싸움
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            double r = Math.hypot(p.getX() - c.x, p.getZ() - c.z);
            if (r > R + 16) continue;
            boolean yOk = p.getY() >= a.y - 3 && p.getY() <= a.y + size.height() + 1;
            boolean isIn = yOk && r <= R;
            if (isIn) seen.add(p.getUUID());
            if (enc == null) {
                if (isIn && !was.contains(p.getUUID()) && !sealed.test(p, a)) {
                    if (storyLock.test(p, a)) {
                        String why = storyLockText.apply(a.key);
                        if (why != null) BossKit.notify(p, why, 60);
                    } else entered(p, a);
                }
            } else if (fight && yOk) {
                if (enc.locked.contains(p.getUUID())) {
                    if (r > R - 0.8 && r <= R + 6) pushIn(p, a, c, r, R);
                } else if (r < R + 1.2) pushOut(p, a, c, r, R, now);
            }
        }
        was.clear();
        was.addAll(seen);
        barrier(a, level, enc, fight);
        if (!fight) return;
        // 나간 참가자 (죽음 · 순간이동 · 다른 세계): 자리를 뺌 — 끊긴 사람은 그대로
        for (UUID u : new ArrayList<>(enc.locked)) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(u);
            if (p == null || BossGraves.isDown(p)) continue; // 2027-01-02 쓰러져 관전 중인 사람의 자리는 남음 (BossGraves)
            boolean away = p.level() != level || !p.isAlive() || p.isSpectator() || Math.hypot(p.getX() - c.x, p.getZ() - c.z) > R + 6
                    || p.getY() < a.y - 8 || p.getY() > a.y + size.height() + 8;
            if (away) {
                enc.locked.remove(u);
                BossKit.notify(p, "§7레이드에서 빠졌습니다 §8· §f싸움이 끝날 때까지 다시 들어갈 수 없습니다", 80);
            }
        }
        // 2026-12-24 결계는 벽 (Barrier) 이 그림 — 바닥의 영혼 불만 드문드문
        if (now % (WALL_EVERY * 2) == 0) wall(enc, 0);
    }

    /** 참가자가 아닌 사람: 밖으로 (깊이 들어왔으면 바로 옮김) + 알림 · 불꽃 */
    private static void pushOut(ServerPlayer p, Arena.Altar a, Vec3 c, double r, double R, long now) {
        double ux = r < 0.01 ? 0 : (p.getX() - c.x) / r;
        double uz = r < 0.01 ? 1 : (p.getZ() - c.z) / r;
        if (r < R - 0.5) BossKit.teleport(p, new Vec3(c.x + ux * (R + 2.5), a.y + 0.05, c.z + uz * (R + 2.5)));
        else Kit.launch(p, ux * 0.75, 0.28, uz * 0.75);
        ServerLevel level = (ServerLevel) p.level();
        Vec3 at = new Vec3(c.x + ux * R, p.getY() + 1, c.z + uz * R);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 14, 0.25, 0.6, 0.25, 0.04);
        Long last = warned.get(p.getUUID());
        if (last == null || now - last > 40) {
            warned.put(p.getUUID(), now);
            BossKit.notify(p, "§c레이드 진행 중 §8· §7시작할 때 원 안에 있던 사람만 싸울 수 있습니다", 60);
            BossKit.play(level, "block.respawn_anchor.deplete", at, 1.2, 0.8);
        }
    }

    /** 참가자: 걸어서 나가지 못하게 안으로 (많이 나갔으면 옮김) */
    private static void pushIn(ServerPlayer p, Arena.Altar a, Vec3 c, double r, double R) {
        double ux = (p.getX() - c.x) / r;
        double uz = (p.getZ() - c.z) / r;
        if (r > R + 1.5) BossKit.teleport(p, new Vec3(c.x + ux * (R - 1.5), Math.max(p.getY(), a.y + 0.05), c.z + uz * (R - 1.5)));
        else Kit.launch(p, -ux * 0.55, 0.12, -uz * 0.55);
    }

    /** 결계 그림: 원 둘레 (바닥에서 오르는 영혼 불 · 보스 색 먼지 두 줄 — 가까운 사람에게만) */
    static void wall(Bosses.Enc enc, int layers) {
        ServerLevel level = enc.dim;
        Vec3 c = enc.center;
        double R = Arena.arenaSize(enc.a).radius();
        double[] col = BossKit.rgb(enc.def, "color");
        int rgb = ((int) Math.round(col[0] * 255) << 16) | ((int) Math.round(col[1] * 255) << 8) | (int) Math.round(col[2] * 255);
        DustParticleOptions dust = new DustParticleOptions(rgb, 1.6F);
        List<ServerPlayer> near = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (Math.hypot(p.getX() - c.x, p.getZ() - c.z) < R + 48) near.add(p);
        if (near.isEmpty()) return;
        int n = (int) Math.round(Math.PI * 2 * R / 1.6);
        long phase = Tasks.now() / WALL_EVERY;
        for (int i = 0; i < n; i++) {
            double ang = Math.PI * 2 * (i + (phase % 2) * 0.5) / n;
            double x = c.x + Math.cos(ang) * R;
            double z = c.z + Math.sin(ang) * R;
            for (ServerPlayer p : near) {
                level.sendParticles(p, ParticleTypes.SOUL_FIRE_FLAME, true, false, x, c.y + 0.1, z, 1, 0.05, 0.1, 0.05, 0.02);
                for (int k = 1; k <= layers; k++) level.sendParticles(p, dust, true, false, x, c.y + 0.6 + k * 0.9, z, 1, 0.05, 0.2, 0.05, 0);
            }
        }
    }

    // ------------------------------------------------------------ 2026-12-24 결계 벽

    /** 원마다 결계 벽 (결계가 닫힌 동안 — 싸움 · 입장 연출) */
    private static final Map<Arena.Altar, Barrier> BARRIERS = new HashMap<>();

    /** 시험: 이 원의 결계 벽 (없으면 null) */
    public static Barrier barrierOf(Arena.Altar a) {
        return BARRIERS.get(a);
    }

    /** 필드 틱마다: 결계가 닫혔으면 벽을 세움 (솟아오름), 풀렸으면 내림 */
    static void barrier(Arena.Altar a, ServerLevel level, Bosses.Enc enc, boolean fight) {
        Barrier b = BARRIERS.get(a);
        // 붙은 곳이 없어진 벽 (서버를 다시 켬 · 청크가 내려감 뒤 치워짐) 은 새로
        if (b != null && b.getAttachment() == null) {
            BARRIERS.remove(a);
            b = null;
        }
        if (fight && b == null) {
            double[] col = BossKit.rgb(enc.def, "color");
            // 보스 색을 조금 밝게 (흰색 30 %) — 빗금이 하늘 · 어두운 땅 모두에서 보이게
            int rgb = 0;
            for (int k = 0; k < 3; k++) rgb = (rgb << 8) | (int) Math.round(255 * Math.min(1, col[k] * 0.7 + 0.3));
            b = new Barrier(Arena.arenaSize(a).radius(), rgb);
            ChunkAttachment.ofTicking(b, level, Arena.arenaCenter(a));
            BARRIERS.put(a, b);
            BossKit.play(level, "block.beacon.activate", Arena.arenaCenter(a), 1.2, 0.7);
        } else if (!fight && b != null) {
            BARRIERS.remove(a);
            b.lower();
        }
    }

    /**
     * 2026-12-24 결계 벽 (사용자 "원이 나오면 원대로 결계가 쳐지면 좋겠음 마크 세계경계처럼"): 싸움 원 둘레 (반지름 R 에 접한 판 n 장) 에 빗금이 위로 흐르는
     * 반투명 벽 (그림 rpg:vfx/boss_barrier — tools/boss_barrier.py, 보스 색으로 물들임 · 늘 밝음). 판 하나 = 너비 : 높이 1 : 4 (그림과 같은 비율 — 빗금 45°),
     * 높이 = 반지름 × 0.3 (8 ~ 14칸). 결계가 닫히면 {@link #RISE} 틱 동안 땅에서 솟고, 풀리면 {@link #FALL} 틱 동안 내려가 사라짐. 바닐라 아이템 표시라
     * 모드 · 모드 없는 클라이언트가 같음 (원 가운데 청크를 보는 사람 — 밖의 사람도 결계를 봄)
     */
    public static final class Barrier extends ElementHolder {
        static final int RISE = 16, FALL = 12;
        final List<ItemDisplayElement> panels = new ArrayList<>();
        final double height;
        final float width;
        int age;
        int lowerAge = -1;

        Barrier(double R, int rgb) {
            height = Math.max(8, Math.min(14, R * 0.3));
            int n = Math.max(24, (int) Math.ceil(2 * Math.PI * R / (height / 4)));
            width = (float) (2 * R * Math.tan(Math.PI / n) + 0.04);
            ItemStack st = new ItemStack(Items.PAPER);
            st.set(DataComponents.ITEM_MODEL, Mmorpg.rpg("vfx/boss_barrier"));
            st.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), List.of(rgb)));
            st.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.empty());
            float view = (float) Math.max(1.2, (2 * R + 24) / 64.0);
            for (int i = 0; i < n; i++) {
                double th = 2 * Math.PI * (i + 0.5) / n;
                ItemDisplayElement e = new ItemDisplayElement(st.copy());
                e.setOffset(new Vec3(Math.cos(th) * R, 0, Math.sin(th) * R));
                e.setBillboardMode(Display.BillboardConstraints.FIXED);
                e.setBrightness(Brightness.FULL_BRIGHT);
                e.setViewRange(view);
                e.setShadowRadius(0F);
                e.setDisplaySize(width * 1.5F, (float) height * 1.5F);
                // 판 (모델 x · y) 이 원에 접하게: 바깥쪽 (cos θ, sin θ) 에 수직인 쪽으로 x — y 축으로 −(θ + 90°)
                e.setLeftRotation(new Quaternionf().rotateY((float) -(th + Math.PI / 2)));
                e.setScale(new Vector3f(width, 0.02F, 1F));
                e.setTranslation(new Vector3f(0, 0.01F, 0));
                e.setInterpolationDuration(RISE);
                panels.add(e);
                addElement(e);
            }
        }

        @Override
        protected void onTick() {
            age++;
            if (age == 2 && lowerAge < 0) {
                for (ItemDisplayElement e : panels) {
                    e.setScale(new Vector3f(width, (float) height, 1F));
                    e.setTranslation(new Vector3f(0, (float) height / 2F, 0));
                    e.startInterpolationIfDirty();
                }
            }
            if (lowerAge >= 0 && age - lowerAge >= FALL + 2) destroy();
        }

        /** 결계가 풀림: 땅으로 내려가 사라짐 */
        void lower() {
            if (lowerAge >= 0) return;
            lowerAge = age;
            for (ItemDisplayElement e : panels) {
                e.setInterpolationDuration(FALL);
                e.setScale(new Vector3f(width, 0.02F, 1F));
                e.setTranslation(new Vector3f(0, 0.01F, 0));
                e.startInterpolationIfDirty();
            }
        }

        /** 시험: 판 수 · 높이 · 내려가는 중인지 */
        public int panelCount() {
            return panels.size();
        }

        public double wallHeight() {
            return height;
        }

        public boolean lowering() {
            return lowerAge >= 0;
        }
    }
}
