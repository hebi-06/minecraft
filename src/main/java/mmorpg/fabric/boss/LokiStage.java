package mmorpg.fabric.boss;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import mmorpg.core.Obj;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.field.FieldWorld;
import mmorpg.fabric.field.HelRift;
import mmorpg.fabric.npc.NpcData;
import mmorpg.fabric.party.Parties;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vanilla.Cutscene;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-27 로키의 공허 속 마술 무대 (rules_more RAID — dim · stages · entry, 신전 테마 void_stage — ArenaThemes.voidStage):
 * <ul>
 * <li>엔드 차원 빈 공허 (가운데 섬에서 720칸) 에 무대 셋 — 보스 필드 제단 (키 loki · field) 을 세우고 지음 (서버가 켜진 뒤 · 지어지지 않은 것만)</li>
 * <li>들어가기: 헬헤임 신전의 대균열 틈 밑 (HelRift.riftAt) 에 들어선 사람 가운데 {@link #canEnter} (quest.Ch8Scenes — 8-3 을 받은 뒤 · 8장을 마친 사람) →
 *     무대를 골라 ({@link #pick} — 파티원이 있는 무대 · 빈 무대) 객석 뒤 도착 마루로. 도착하면 {@link #onArrive} (8-3 · 8-4 연출)</li>
 * <li>돌아가기: 도착 마루 끝 빛 문에 들어서면 신전 틈 앞 (헬 곁) 으로</li>
 * <li>공허로 떨어진 사람은 도착 마루로 건짐 · 무대 둘레의 엔더맨은 거둠 (엔드의 어둠에서 생김)</li>
 * </ul>
 */
public final class LokiStage {
    private LokiStage() {}

    public static final String KEY = "loki";
    /** 틈에 들어가 무대로 갈 수 있는 사람 (quest.Ch8Scenes 가 끼움) */
    public static Predicate<ServerPlayer> canEnter = p -> false;
    /** 틈이 밀어낼 때 알림 (quest.Ch8Scenes — 아직 못 가는 까닭 · null 이면 없음) */
    public static java.util.function.Function<ServerPlayer, String> refuseText = p -> null;
    /** 무대에 막 도착함 (quest.Ch8Scenes — 8-3 「막이 오른다」 · 8-4 「아는 얼굴들」) */
    public static BiConsumer<ServerPlayer, Arena.Altar> onArrive = (p, a) -> {};
    /** 시험 · 영상: 옮긴 수 */
    public static int travels;
    public static int returns;
    private static final Map<UUID, Long> COOL = new HashMap<>();
    private static final Map<UUID, Long> REFUSED = new HashMap<>();
    private static boolean started;
    private static final DustParticleOptions GATE = new DustParticleOptions(0xFFB8F0, 1.4F);

    static Obj raid() {
        return RaidWeekly.raid();
    }

    public static String dim() {
        return raid().strOr("dim", "minecraft:the_end");
    }

    /** 무대 자리 (RAID.stages — 제단 블록 자리) */
    public static List<BlockPos> spots() {
        List<BlockPos> out = new ArrayList<>();
        for (Object o : raid().list("stages")) {
            if (!(o instanceof List<?> l) || l.size() < 3) continue;
            out.add(new BlockPos(((Number) l.get(0)).intValue(), ((Number) l.get(1)).intValue(), ((Number) l.get(2)).intValue()));
        }
        return out;
    }

    /** 무대 제단 (있는 것 — 지어진 것만이면 built) */
    public static List<Arena.Altar> stages(boolean builtOnly) {
        List<Arena.Altar> out = new ArrayList<>();
        for (BlockPos pos : spots()) {
            Arena.Altar a = Arena.altarAt(dim(), pos);
            if (a != null && (!builtOnly || a.built)) out.add(a);
        }
        return out;
    }

    /** 도착 자리 (객석 뒤 마루 위 — 무대 쪽을 봄) */
    public static Vec3 arrival(Arena.Altar a) {
        Obj e = raid().obj("entry");
        Vec3 c = Arena.arenaCenter(a);
        return new Vec3(c.x, a.y + e.numOr("y", 5), c.z + e.numOr("back", 42));
    }

    /** 빛 문 가운데 (발) */
    public static Vec3 gate(Arena.Altar a) {
        Obj e = raid().obj("entry");
        Vec3 c = Arena.arenaCenter(a);
        return new Vec3(c.x, a.y + e.numOr("y", 5), c.z + e.numOr("exit", 46));
    }

    /** 이 사람이 서 있는 무대 (무대 둘레 — 없으면 null) */
    public static Arena.Altar stageOf(ServerPlayer p) {
        if (p == null || !dim().equals(NpcData.dimId(p.level()))) return null;
        for (Arena.Altar a : stages(false)) {
            Vec3 c = Arena.arenaCenter(a);
            double reach = Arena.arenaSize(a).radius() + Arena.margin(a) + 12;
            if (Math.hypot(p.getX() - c.x, p.getZ() - c.z) <= reach && p.getY() > a.y - 60 && p.getY() < a.y + 80) return a;
        }
        return null;
    }

    /** 무대 하나의 사람 수 (둘레) */
    static int peopleAt(Arena.Altar a) {
        ServerLevel level = Arena.levelOf(a);
        if (level == null) return 0;
        int n = 0;
        for (ServerPlayer p : level.players()) if (stageOf(p) == a) n++;
        return n;
    }

    /** 갈 무대: 파티원이 있는 무대 → 싸움이 없고 사람이 없는 무대 → 사람이 가장 적은 무대 (지어진 것만 — 없으면 null) */
    public static Arena.Altar pick(ServerPlayer p) {
        List<Arena.Altar> list = stages(true);
        if (list.isEmpty()) return null;
        Parties.Party party = Parties.of(p);
        if (party != null) {
            MinecraftServer server = p.level().getServer();
            for (UUID id : party.members()) {
                ServerPlayer m = server.getPlayerList().getPlayer(id);
                Arena.Altar at = m == null || m == p ? null : stageOf(m);
                if (at != null && at.built) return at;
            }
        }
        for (Arena.Altar a : list) if (Bosses.encounterAt(a) == null && peopleAt(a) == 0) return a;
        Arena.Altar best = null;
        int fewest = Integer.MAX_VALUE;
        for (Arena.Altar a : list) {
            int n = peopleAt(a) + (Bosses.encounterAt(a) != null ? 100 : 0);
            if (n < fewest) {
                fewest = n;
                best = a;
            }
        }
        return best;
    }

    /** 무대로 옮김 (a = null 이면 고름). 옮겼으면 그 무대 */
    public static Arena.Altar travel(ServerPlayer p, Arena.Altar a) {
        Arena.Altar to = a != null ? a : pick(p);
        if (to == null) {
            Notify.notify(p, "§d[무대] §7틈 너머의 무대가 아직 세워지는 중이다 — 조금 뒤에 다시", 80);
            return null;
        }
        ServerLevel level = Arena.levelOf(to);
        if (level == null) return null;
        Vec3 at = arrival(to);
        level.getChunk(BlockPos.containing(at));
        p.teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), 180F, 6F, true);
        p.resetFallDistance();
        COOL.put(p.getUUID(), Tasks.now());
        travels++;
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1, at.z, 60, 0.6, 1.0, 0.6, 0.08);
        SkillFx.playFor(p, "block.portal.travel", 1.6, 0.3);
        SkillFx.playFor(p, "entity.illusioner.mirror_move", 0.8, 0.8);
        Notify.notify(p, "§d공허 속 무대 §8· §7빈 객석 뒤로 나왔다 §8(돌아가려면 뒤의 빛 문으로)", 100);
        try {
            onArrive.accept(p, to);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[loki-stage] arrive", e);
        }
        return to;
    }

    /** 신전 틈 앞으로 돌아감 (헬 곁 — 틈에서 신전 쪽으로) */
    public static boolean goBack(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        ServerLevel field = server.overworld();
        Vec3 r = HelRift.riftAt();
        Vec3 h = HelRift.helAt();
        if (field == null || r == null) return false;
        Vec3 away = h != null ? new Vec3(h.x - r.x, 0, h.z - r.z) : new Vec3(0, 0, 1);
        double L = Math.max(1e-6, Math.hypot(away.x, away.z));
        Vec3 dir = new Vec3(away.x / L, 0, away.z / L);
        Vec3 base = h != null ? h : r;
        Vec3 at = new Vec3(base.x + dir.x * 6, base.y + 0.1, base.z + dir.z * 6);
        field.getChunk(BlockPos.containing(at));
        float yaw = (float) Math.toDegrees(Math.atan2(dir.x, -dir.z)); // 틈 (헬) 쪽을 봄
        p.teleportTo(field, at.x, at.y, at.z, java.util.Set.of(), yaw, 0F, true);
        p.resetFallDistance();
        COOL.put(p.getUUID(), Tasks.now());
        returns++;
        SkillFx.playFor(p, "block.portal.travel", 1.8, 0.3);
        Notify.notify(p, "§7대균열 틈 앞으로 돌아왔다", 60);
        return true;
    }

    // ------------------------------------------------------------ 틱

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(LokiStage::tick);
    }

    static void tick(MinecraftServer server) {
        long now = Tasks.now();
        if (!started && now > 100) {
            started = true;
            ensure(server);
        }
        if (now % 1200 == 600) ensure(server);
        if (now % 5 == 0) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                try {
                    check(p, now);
                } catch (RuntimeException e) {
                    Mmorpg.LOG.warn("[loki-stage] check {}", p.getName().getString(), e);
                }
            }
        }
        if (now % 4 == 0) gateFx(now);
        if (now % 100 == 50) clearEndermen();
    }

    /** 무대 셋의 제단을 세우고 (없으면) 짓기 시작 (지어지지 않은 것) — 섬 맵 세계에서만 (게임 시험 세계는 시험이 {@link #ensureNow}) */
    static void ensure(MinecraftServer server) {
        if (server.overworld() == null || !FieldWorld.isField(server.overworld())) return;
        ensureNow(server);
    }

    public static void ensureNow(MinecraftServer server) {
        ServerLevel end = NpcData.levelOf(server, dim());
        if (end == null || !BossKit.BOSSES.has(KEY)) return;
        for (BlockPos pos : spots()) {
            try {
                Arena.Altar a = Arena.altarAt(dim(), pos);
                if (a == null) {
                    a = Arena.addAltar(KEY, dim(), pos);
                    a.field = true;
                    Arena.saveAltars();
                    Mmorpg.LOG.info("[loki-stage] stage altar at {}", a);
                } else if (!a.field) {
                    a.field = true;
                    Arena.saveAltars();
                }
                if (!a.built && ArenaBuild.buildArena(a, null)) Mmorpg.LOG.info("[loki-stage] building {}", a);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[loki-stage] ensure " + pos, e);
            }
        }
    }

    static boolean cooling(ServerPlayer p, long now) {
        Long t = COOL.get(p.getUUID());
        return t != null && now - t < 40;
    }

    static void check(ServerPlayer p, long now) {
        if (p.isSpectator() || !p.isAlive() || Cutscene.watching(p) || cooling(p, now)) return;
        // 들어가기: 틈 밑 (섬 맵)
        if (p.level() instanceof ServerLevel lv && FieldWorld.isField(lv)) {
            Vec3 r = HelRift.riftAt();
            if (r == null || Math.hypot(p.getX() - r.x, p.getZ() - r.z) > 2.6 || p.getY() < r.y - 1.5 || p.getY() > r.y + 6) return;
            if (canEnter.test(p)) {
                travel(p, null);
                return;
            }
            Long last = REFUSED.get(p.getUUID());
            String why = last == null || now - last > 100 ? refuseText.apply(p) : null;
            if (why != null) {
                REFUSED.put(p.getUUID(), now);
                Notify.notify(p, why, 80);
                Vec3 h = HelRift.helAt();
                Vec3 away = h != null ? new Vec3(h.x - r.x, 0, h.z - r.z) : new Vec3(p.getX() - r.x, 0, p.getZ() - r.z);
                double L = Math.max(1e-6, Math.hypot(away.x, away.z));
                mmorpg.fabric.skill.Kit.knockback(p, away.x / L * 0.9, away.z / L * 0.9, 0.3);
                lv.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 20, 0.4, 0.6, 0.4, 0.05);
            }
            return;
        }
        Arena.Altar a = stageOf(p);
        if (a == null) return;
        // 빛 문 → 돌아감
        Vec3 g = gate(a);
        if (Math.abs(p.getX() - g.x) <= 2.2 && Math.abs(p.getZ() - g.z) <= 1.2 && p.getY() >= g.y - 0.6 && p.getY() < g.y + 4) {
            goBack(p);
            return;
        }
        // 공허로 떨어짐 → 도착 마루로
        if (p.getY() < a.y - 40) {
            Vec3 at = arrival(a);
            ServerLevel level = Arena.levelOf(a);
            if (level == null) return;
            p.teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), 180F, 6F, true);
            p.resetFallDistance();
            COOL.put(p.getUUID(), now);
            Notify.notify(p, "§7공허가 너를 무대 뒤로 뱉어냈다", 60);
        }
    }

    /** 빛 문의 빛 (가까이 사람이 있을 때 — 분홍 · 흰 빛 기둥) */
    static void gateFx(long now) {
        for (Arena.Altar a : stages(true)) {
            ServerLevel level = Arena.levelOf(a);
            if (level == null) continue;
            Vec3 g = gate(a);
            boolean near = false;
            for (ServerPlayer p : level.players()) if (p.distanceToSqr(g) < 48 * 48) near = true;
            if (!near) continue;
            for (int i = 0; i < 6; i++) {
                double x = g.x + (BossKit.random() - 0.5) * 4.6;
                double y = g.y + BossKit.random() * 5.6;
                level.sendParticles(GATE, x, y, g.z, 1, 0.02, 0.02, 0.02, 0);
            }
            level.sendParticles(ParticleTypes.END_ROD, g.x, g.y + 2.8, g.z, 2, 1.4, 1.6, 0.05, 0.01);
            if (now % 40 == 0) level.sendParticles(ParticleTypes.REVERSE_PORTAL, g.x, g.y + 2.5, g.z, 16, 1.2, 1.4, 0.1, 0.03);
        }
    }

    /** 무대 둘레의 엔더맨 거둠 (엔드의 어두운 블록 위에서 생김 — 싸움 · 연출을 가리지 않게) */
    static void clearEndermen() {
        for (Arena.Altar a : stages(false)) {
            ServerLevel level = Arena.levelOf(a);
            if (level == null) continue;
            Vec3 c = Arena.arenaCenter(a);
            double reach = Arena.arenaSize(a).radius() + Arena.margin(a) + 16;
            AABB box = new AABB(c.x - reach, a.y - 30, c.z - reach, c.x + reach, a.y + 60, c.z + reach);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, x -> !(x instanceof ServerPlayer)
                    && "minecraft:enderman".equals(BuiltInRegistries.ENTITY_TYPE.getKey(x.getType()).toString()))) {
                e.discard();
            }
        }
    }
}
