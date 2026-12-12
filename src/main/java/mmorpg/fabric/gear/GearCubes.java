package mmorpg.fabric.gear;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import mmorpg.core.ArmorGear;
import mmorpg.core.Economy;
import mmorpg.fabric.BedrockText;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.economy.EconomyItems;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.quest.Loot;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import mmorpg.fabric.vfx.VfxKit;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-11 장비 큐브 (사용자 "갑옷은 몬스터를 잡으면 낮은 확률로 장비 큐브가 나오고 그 큐브를 까면 장비가 나오는 뽑기형식으로 할거임 제작은 안하고"):
 * <ul>
 *   <li>드랍 ({@link #drop} — ArmorSystem 의 몬스터 처치 훅): ArmorGear.dropChance × 드랍 확률 옵션 — 잡은 자리의 섬 (섬 밖이면 몬스터 레벨 이하 가장 높은 섬) 의
 *       큐브 하나. 몸에서 튀어 올랐다가 잡은 사람에게 빨려 들고 (Loot.absorb) 금빛 빛기둥 · 화면 하단 알림. 무엇이 들었는지는 열 때 정해짐 (큐브는 쌓임).</li>
 *   <li>열기 ({@link #open} — 큐브를 들고 우클릭, 웅크리면 ArmorGear.cubeMulti 개까지 한 번에): 큐브를 먼저 쓰고 갑옷을 굴린 뒤 (core ArmorGear.rollCube — 등급 →
 *       그 등급의 세트 다섯 가운데 하나 → 부위 → 부옵션) 연출이 끝나면 줌. 연출 = 몸 앞에 큐브 (3D — 모드가 없어도 보이는 표시 엔티티, vfx.Vfx) 가 떠올라
 *       점점 빨리 돌며 테두리 빛이 흰빛에서 등급 색으로 한 단계씩 올라가다 (나온 것 가운데 가장 높은 등급에서 멈춤) 터짐 → 등급 색 빛기둥 · 고리 · 불꽃,
 *       갑옷이 튀어나와 빨려 듦. 영웅 이상은 큰 빛기둥 · 큰 글자 · 서버 전체 알림. 화면 흔들림 없음.</li>
 *   <li>연출 중에 나가면 그 자리에서 가방으로 (가득이면 발밑), 죽었거나 다른 세계로 갔으면 큐브가 있던 자리에 떨어뜨림. 서버가 꺼질 때도 가방으로.</li>
 *   <li>2026-12-12 자동분해 ({@link CubeAuto} — 사람마다 고른 단계): 나온 갑옷 가운데 그 단계 이하 등급은 가방 대신 골드로 (장비 분해와 같은 값 —
 *       core ArmorGear.salvageGold). 연출은 그대로 (큐브의 색은 나온 것 가운데 가장 높은 등급 — 분해된 것도), 갑옷 대신 금화가 튀어나와 빨려 들어 지갑으로
 *       (나갔으면 바로 지갑으로). 알림에 분해된 수 · 골드, 큰 글자 · 서버 전체 알림은 가방으로 들어온 것만.</li>
 * </ul>
 */
public final class GearCubes {
    private GearCubes() {}

    /** 갑옷이 하나씩 튀어나오는 간격 (틱 — 여러 개를 한 번에 열 때) */
    static final int POP_GAP = 2;
    /** 등급 색이 한 단계 오르는 간격 (틱) · 첫 단계가 오르는 틱 */
    static final int CLIMB_GAP = 4;
    static final int CLIMB_FROM = 6;
    private static final double[] GOLD = {1.0, 0.82, 0.3};

    /** 열어 나온 것 하나 (굴림 · 그 갑옷 아이템 · 2026-12-12 자동분해로 받는 골드 — 0 이면 가방으로) */
    public record Opened(ArmorGear.Roll roll, ItemStack stack, int autoGold) {
        public Opened(ArmorGear.Roll roll, ItemStack stack) {
            this(roll, stack, 0);
        }

        /** 자동분해된 것인지 (갑옷 대신 골드) */
        public boolean auto() {
            return autoGold > 0;
        }

        /** 줄 것: 갑옷, 자동분해된 것은 그 골드만큼의 금화 (보여 주기만 — 지갑으로 들어감) */
        ItemStack payout() {
            return auto() ? new ItemStack(EconomyItems.coin(Economy.Kind.GOLD), Math.min(64, autoGold)) : stack;
        }
    }

    /** 연출이 끝나기를 기다리는 갑옷 (사람마다 — 연출 중에는 다시 열 수 없음) */
    private static final class Opening {
        final List<ItemStack> items = new ArrayList<>();
        long until;
    }

    private static final Map<UUID, Opening> OPENING = new HashMap<>();
    /** 시험용: 마지막으로 떨어진 큐브 · 마지막으로 열어 나온 갑옷 (가방으로 들어오는 것) · 2026-12-12 마지막으로 자동분해된 수 · 그 골드 */
    public static volatile ItemStack lastDrop = ItemStack.EMPTY;
    public static volatile List<ItemStack> lastOpened = List.of();
    public static volatile int lastAutoCount;
    public static volatile long lastAutoGold;

    /** ArmorSystem.init */
    static void init() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> flush(handler.player));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) flush(p);
            OPENING.clear();
        });
    }

    /** 그 섬의 큐브 n 개 (큐브가 없는 섬이면 빈 아이템) */
    public static ItemStack stack(ArmorGear.Island island, int n) {
        GearCubeItem item = island == null ? null : GearItems.cubeItem(island.key());
        return item == null ? ItemStack.EMPTY : new ItemStack(item, Math.max(1, n));
    }

    /** 큐브를 여는 중인지 (연출이 끝나기 전) */
    public static boolean opening(ServerPlayer sp) {
        Opening o = sp == null ? null : OPENING.get(sp.getUUID());
        return o != null && Tasks.now() <= o.until;
    }

    // ------------------------------------------------------------ 드랍

    /** 몬스터를 잡았을 때 (ArmorSystem 의 처치 훅): 확률로 그 섬의 장비 큐브 하나 */
    static void drop(ServerPlayer sp, Entity dead, String key) {
        if (sp == null || dead == null || !(dead.level() instanceof ServerLevel level) || !ArmorGear.enabled()) return;
        double chance = ArmorGear.dropChance() * Math.max(0, Loot.dropMult.applyAsDouble(sp));
        if (ArmorSystem.rand.getAsDouble() >= chance) return;
        mmorpg.fabric.mob.Monsters.Kind k = mmorpg.fabric.mob.Monsters.kind(key);
        double lv = k == null ? 1 : k.level();
        ArmorGear.Island isle = ArmorGear.dropIsland(ArmorSystem.fieldIslandAt(level, dead.position()), lv);
        ItemStack cube = stack(isle, 1);
        if (cube.isEmpty()) return;
        Vec3 at = V.up(dead.position(), Math.max(0.5, dead.getBbHeight() * 0.6));
        Loot.absorb(sp, level, at, cube, null);
        cubeDropFx(level, dead.position());
        lastDrop = cube.copy();
        Notify.notify(sp, "§e" + ArmorGear.cubeName(isle) + "§f 획득 §7(들고 우클릭: 열기)", 50);
    }

    /** 큐브가 떨어질 때: 금빛 빛기둥 · 불꽃 · 맑은 소리 (무엇이 들었는지는 아직 모름 — 등급 색은 열 때) */
    private static void cubeDropFx(ServerLevel level, Vec3 at) {
        double h = 1.9;
        SkillFx.fx(level, "rpg:arrow_shot", V.up(at, h), Opt.of("dir", V.UP, "speed", 0.0, "size", h, "thick", 0.28, "life", 1.1, "color", GOLD, "alpha", 0.9));
        SkillFx.fx(level, "rpg:arrow_shot", V.up(at, h), Opt.of("dir", V.UP, "speed", 0.0, "size", h * 0.96, "thick", 0.08, "life", 1.0, "color", SkillFx.WHITE, "alpha", 0.95));
        SkillFx.sparks(level, V.up(at, 0.6), GOLD, 8, 2.5);
        SkillFx.play(level, "block.amethyst_block.chime", at, 1.2, 1.0);
    }

    // ------------------------------------------------------------ 열기

    /** 큐브 n 개를 굴림 (아이템까지 — 줄 수 없는 것은 뺌) */
    public static List<Opened> roll(ArmorGear.Island island, int n) {
        return roll(island, n, 0);
    }

    /**
     * 큐브 n 개를 굴림 — 자동분해 단계 autoStep (0 = 꺼짐) 이하 등급은 갑옷 대신 골드 (장비 분해와 같은 값 — 값이 0 이면 분해하지 않고 가방으로)
     */
    public static List<Opened> roll(ArmorGear.Island island, int n, int autoStep) {
        List<Opened> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            ArmorGear.Roll r = ArmorGear.rollCube(island, ArmorSystem.rand);
            if (r == null) continue;
            ItemStack s = ArmorData.create(r.def(), r.grade(), r.subs(), 0);
            if (s.isEmpty()) continue;
            int gold = ArmorGear.autoSalvages(autoStep, r.grade()) ? ArmorGear.salvageGold(r.def(), r.grade()) : 0;
            out.add(new Opened(r, s, Math.max(0, gold)));
        }
        return out;
    }

    /**
     * 손에 든 큐브를 엶 (many = 웅크림 — 든 묶음에서 ArmorGear.cubeMulti 개까지). 큐브는 바로 쓰고 (연출의 색을 보고 되돌릴 수 없게) 갑옷은 연출 끝에.
     * 연 수 (열지 못하면 0 — 큐브가 아님 · 여는 중)
     */
    public static int open(ServerPlayer sp, InteractionHand hand, boolean many) {
        if (sp == null || sp.isSpectator() || !sp.isAlive()) return 0;
        ItemStack held = sp.getItemInHand(hand);
        if (!(held.getItem() instanceof GearCubeItem cube)) return 0;
        if (opening(sp)) {
            Notify.warn(sp, "§7큐브를 여는 중입니다");
            return 0;
        }
        ArmorGear.Island isle = cube.island();
        int n = Math.min(held.getCount(), many ? ArmorGear.cubeMulti() : 1);
        List<Opened> got = roll(isle, n, CubeAuto.step(sp));
        if (got.isEmpty()) {
            Notify.warn(sp, "§c이 큐브는 열 수 없습니다");
            return 0;
        }
        if (!sp.getAbilities().instabuild) held.shrink(got.size());
        reveal(sp, isle, got);
        return got.size();
    }

    /** 나온 것 가운데 가장 높은 등급 */
    static String best(List<Opened> got) {
        String best = "common";
        for (Opened g : got) if (ArmorGear.gradeIndex(g.roll().grade()) > ArmorGear.gradeIndex(best)) best = g.roll().grade();
        return best;
    }

    /** 큐브가 다 떠오른 높이 (발에서) — 먼저 머리 위, 천장이 낮으면 눈높이 */
    private static final double[] SPOT_HEIGHTS = {2.2, 1.5};
    /** 큐브까지의 거리 (몸 앞) — 막혔으면 더 가까이 */
    private static final double[] SPOT_AHEAD = {2.0, 1.4, 0.9};

    /**
     * 큐브가 뜨는 자리: 몸 앞 2칸 · 머리보다 조금 위 (발에서 2.2칸 — 1인칭에서는 화면 위쪽 가운데라 조준점 · 큰 글자를 가리지 않고,
     * 3인칭 뒤 카메라에서는 머리 위로 보임. 가슴 · 머리 높이면 자기 몸에 가려짐 — CI 48753739404 · 48755715757 사진).
     * 그 칸이 막혔으면 (낮은 천장 · 벽) 눈높이 → 더 가까이, 다 막혔으면 머리 위
     */
    private static Vec3 spot(ServerPlayer sp) {
        ServerLevel level = sp.level();
        Vec3 f = Vec3.directionFromRotation(0, sp.getYRot());
        for (double up : SPOT_HEIGHTS) {
            for (double d : SPOT_AHEAD) {
                Vec3 p = new Vec3(sp.getX() + f.x * d, sp.getY() + up, sp.getZ() + f.z * d);
                BlockPos bp = BlockPos.containing(p);
                if (level.getBlockState(bp).getCollisionShape(level, bp).isEmpty()) return p;
            }
        }
        return new Vec3(sp.getX(), sp.getY() + 2.6, sp.getZ());
    }

    /** 연출을 시작하고, 끝나면 갑옷을 줌 */
    private static void reveal(ServerPlayer sp, ArmorGear.Island isle, List<Opened> got) {
        ServerLevel level = sp.level();
        MinecraftServer server = level.getServer();
        UUID id = sp.getUUID();
        int ticks = ArmorGear.cubeOpenTicks();
        Opening o = new Opening();
        List<ItemStack> copies = new ArrayList<>();
        List<ItemStack> payouts = new ArrayList<>();
        int autoCount = 0;
        long autoGold = 0;
        for (Opened g : got) {
            ItemStack pay = g.payout();
            payouts.add(pay);
            o.items.add(pay);
            if (g.auto()) {
                autoCount++;
                autoGold += g.autoGold();
            } else {
                copies.add(g.stack().copy());
            }
        }
        o.until = Tasks.now() + ticks + (long) got.size() * POP_GAP + 2;
        OPENING.put(id, o);
        lastOpened = List.copyOf(copies);
        lastAutoCount = autoCount;
        lastAutoGold = autoGold;
        String best = best(got);
        Vec3 at = spot(sp);
        Vec3 feet = VfxKit.ground(level, new Vec3(at.x, sp.getY(), at.z));
        show(level, sp, isle, at, feet, best, ticks, autoCount > 0);
        for (int i = 0; i < got.size(); i++) {
            ItemStack pay = payouts.get(i);
            Tasks.later(ticks + i * POP_GAP, () -> deliver(server, id, o, pay, level, at));
        }
        Tasks.later(ticks, () -> announce(server, id, level, isle, got, best));
        Tasks.later(ticks + got.size() * POP_GAP + 1, () -> OPENING.remove(id, o));
    }

    /** 자동분해로 받는 금화인지 (보여 주기만 하고 지갑으로 — 큐브에서 나오는 것은 갑옷 아니면 이 금화) */
    private static boolean isGold(ItemStack stack) {
        return stack.is(EconomyItems.coin(Economy.Kind.GOLD));
    }

    /**
     * 갑옷 하나를 줌: 큐브가 있던 자리에서 튀어나와 빨려 듦 — 그 사이 죽었거나 다른 세계로 갔으면 그 자리에 떨어뜨림 (이미 받았으면 아무것도 안 함).
     * 2026-12-12 자동분해된 것은 금화가 튀어나와 빨려 들고 지갑으로 (죽었거나 다른 세계로 갔으면 바로 지갑으로)
     */
    private static void deliver(MinecraftServer server, UUID id, Opening o, ItemStack stack, ServerLevel level, Vec3 from) {
        if (!remove(o.items, stack)) return;
        ServerPlayer now = server == null ? null : server.getPlayerList().getPlayer(id);
        boolean away = now == null || now.isRemoved() || !now.isAlive() || now.level() != level;
        if (isGold(stack)) {
            int gold = stack.getCount();
            if (now == null || now.isRemoved()) level.addFreshEntity(new ItemEntity(level, from.x, from.y, from.z, stack.copy()));
            else if (away) Wallet.give(now, Economy.Kind.GOLD, gold);
            else Loot.absorb(now, level, from, stack, got -> Wallet.give(now, Economy.Kind.GOLD, got.getCount()));
            return;
        }
        if (away) {
            level.addFreshEntity(new ItemEntity(level, from.x, from.y, from.z, stack.copy()));
            return;
        }
        Loot.absorb(now, level, from, stack, null);
    }

    /** 목록에서 바로 그 아이템 (같은 객체) 하나를 뺌 — 같은 수의 금화가 여럿이어도 하나씩 */
    private static boolean remove(List<ItemStack> items, ItemStack stack) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i) == stack) {
                items.remove(i);
                return true;
            }
        }
        return false;
    }

    /** 연출을 기다리던 갑옷을 바로 가방으로 (나갈 때 · 서버가 꺼질 때 — 가득이면 발밑, 시험도 부름) */
    public static void flush(ServerPlayer sp) {
        Opening o = sp == null ? null : OPENING.remove(sp.getUUID());
        if (o == null) return;
        List<ItemStack> left = new ArrayList<>(o.items);
        o.items.clear();
        for (ItemStack s : left) {
            if (isGold(s)) { // 2026-12-12 자동분해된 것의 골드는 바로 지갑으로
                Wallet.give(sp, Economy.Kind.GOLD, s.getCount());
                continue;
            }
            ItemStack rest = s.copy();
            if (!sp.getInventory().add(rest) && !rest.isEmpty()) sp.level().addFreshEntity(new ItemEntity(sp.level(), sp.getX(), sp.getY() + 0.2, sp.getZ(), rest));
        }
    }

    /**
     * 터질 때의 알림: 연 사람에게 나온 것 (하나 = 화면 하단 · 여럿 = 채팅 요약), 영웅 이상은 큰 글자 · 서버 전체 채팅.
     * 2026-12-12 자동분해된 것은 "→ 자동분해 골드 +N" (하나) · 요약 아래 "자동분해 N개 → 골드 +M" (여럿), 큰 글자 · 서버 전체 알림은 가방으로 들어온 것만
     */
    private static void announce(MinecraftServer server, UUID id, ServerLevel level, ArmorGear.Island isle, List<Opened> got, String best) {
        ServerPlayer sp = server == null ? null : server.getPlayerList().getPlayer(id);
        if (sp == null || sp.isRemoved()) return;
        int autoCount = 0;
        long autoGold = 0;
        String keptBest = null;
        for (Opened g : got) {
            if (g.auto()) {
                autoCount++;
                autoGold += g.autoGold();
            } else if (keptBest == null || ArmorGear.gradeIndex(g.roll().grade()) > ArmorGear.gradeIndex(keptBest)) {
                keptBest = g.roll().grade();
            }
        }
        if (got.size() == 1) {
            Opened g = got.get(0);
            String what = ArmorGear.gradeColor(g.roll().grade(), false) + ArmorGear.gradeName(g.roll().grade()) + " §f" + plainName(g);
            Notify.notify(sp, g.auto() ? what + " §8→ §6자동분해 골드 +" + g.autoGold() : what + " §7획득", 60);
        } else {
            Map<String, Integer> byGrade = new LinkedHashMap<>();
            for (String gr : ArmorGear.grades()) byGrade.put(gr, 0);
            for (Opened g : got) byGrade.merge(g.roll().grade(), 1, Integer::sum);
            List<String> parts = new ArrayList<>();
            for (Map.Entry<String, Integer> e : byGrade.entrySet()) {
                if (e.getValue() > 0) parts.add(ArmorGear.gradeColor(e.getKey(), false) + ArmorGear.gradeName(e.getKey()) + " " + e.getValue());
            }
            Notify.say(sp, "§e" + ArmorGear.cubeName(isle) + " ×" + got.size() + " §7→ " + String.join("§8 · ", parts));
            List<String> names = new ArrayList<>();
            for (Opened g : got) {
                if (!g.auto() && ArmorGear.gradeIndex(g.roll().grade()) >= 1 && names.size() < 6) names.add(ArmorGear.name(g.roll().def(), g.roll().grade(), 0, false));
            }
            if (!names.isEmpty()) Notify.say(sp, "§7  " + String.join("§8, ", names));
            if (autoCount > 0) {
                Notify.say(sp, "§6  자동분해 §f" + autoCount + "개 §8→ §6골드 +" + Economy.fmt(autoGold) + " §8(" + ArmorGear.autoSalvageLabel(CubeAuto.step(sp), false) + "§8)");
            }
        }
        if (keptBest == null || !ArmorGear.announces(keptBest)) return;
        Notify.title(sp, "", ArmorGear.gradeColor(keptBest, false) + ArmorGear.gradeName(keptBest) + " 갑옷!", 5, 40, 15);
        for (Opened g : got) {
            if (g.auto() || !ArmorGear.announces(g.roll().grade())) continue;
            Component msg = Component.literal(BedrockText.toJava("§6[장비 큐브] §f" + sp.getPlainTextName() + "§7님이 "))
                    .append(Component.literal(BedrockText.toJava(ArmorGear.name(g.roll().def(), g.roll().grade(), 0, false))))
                    .append(Component.literal(BedrockText.toJava("§7" + objectParticle(plainName(g)) + " 뽑았습니다!")));
            for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(msg);
        }
    }

    /** 목적격 조사: 받침이 있으면 "을" · 없으면 "를" ("신발을" · "투구를" — 한글이 아니면 "을") */
    static String objectParticle(String word) {
        if (word == null || word.isEmpty()) return "을";
        char c = word.charAt(word.length() - 1);
        if (c < 0xAC00 || c > 0xD7A3) return "을";
        return (c - 0xAC00) % 28 != 0 ? "을" : "를";
    }

    /** "유적 벽화 갑옷" (세트 이름 · 부위 — 색 없이) */
    private static String plainName(Opened g) {
        return ArmorGear.setName(g.roll().def()) + " " + ArmorGear.pieceName(g.roll().def().piece());
    }

    // ------------------------------------------------------------ 열기 연출 (Vfx — 모드가 없는 클라이언트도 같은 것을 봄)

    /**
     * 큐브가 발밑 문양 위로 떠올라 (6틱) 점점 빨리 돌며, {@link #CLIMB_FROM} 틱부터 {@link #CLIMB_GAP} 틱마다 테두리 빛 · 문양 색이 한 등급씩 오름 (가장 높은
     * 등급 best 에서 멈춤 — 일반이면 흰빛 그대로), ticks 틱에 부풀었다 터짐: 등급 색 터짐 · 고리 · 불꽃 · 빛기둥 (ArmorSystem.dropFx — 영웅 이상은 크게 · 소리),
     * 영웅 = 고리 · 불꽃 한 번 더, 초월 = 큰 문양 · 고리 셋 · 2초 동안 피어오르는 불꽃. auto = 자동분해된 것이 있음 (터질 때 금빛 불똥 · 모루 소리).
     */
    private static void show(ServerLevel level, ServerPlayer sp, ArmorGear.Island isle, Vec3 at, Vec3 feet, String best, int ticks, boolean auto) {
        List<String> grades = ArmorGear.grades();
        int gi = Math.max(0, grades.indexOf(best));
        double[] white = ArmorSystem.gradeRgb("common");
        double[] end = ArmorSystem.gradeRgb(best);
        float yaw0 = (float) Math.toRadians(-sp.getYRot());
        Vec3 start = V.up(at, -0.5);
        Vfx.Fx fx = Vfx.at(level, at, ticks + 48);
        Vfx.Prop cube = fx.prop(ArmorGear.cubeId(isle.key()), start, p -> {
            p.grip(8, 8, 8).bright();
            p.outline(Vfx.rgb(white));
            p.to(start, new Quaternionf().rotateY(yaw0), 0.25, 0);
        });
        SkillFx.play(level, "random.enderchestopen", at, 1.3, 0.8);
        SkillFx.play(level, "block.enchanting_table.use", at, 1.2, 0.7);
        // 지금 단계 (0 = 흰빛 … gi = 나온 등급) — 틱마다의 일이 읽음
        int[] step = {0};
        for (int k = 1; k <= gi; k++) {
            final int kk = k;
            int t = CLIMB_FROM + (k - 1) * CLIMB_GAP;
            if (t >= ticks) break;
            fx.on(t, () -> {
                step[0] = kk;
                double[] col = ArmorSystem.gradeRgb(grades.get(kk));
                cube.outline(Vfx.rgb(col));
                VfxKit.glow(fx, cube.pos(), 1.5 + 0.2 * kk, col, 0.55, CLIMB_GAP + 3);
                VfxKit.sparks(fx, cube.pos(), col, 4 + kk, 0.9, 0);
                VfxKit.ring(fx, feet, 0.9 + 0.2 * kk, col, 0, 8);
                SkillFx.play(level, "block.amethyst_block.chime", at, 0.8 + 0.2 * kk, 1.0);
            });
        }
        // 떠오르며 돎 (2틱마다 다음 모습으로 — 보간)
        fx.each(1, ticks - 1, 2, t -> {
            double rise = Math.min(1, t / 6.0);
            double deg = 14.0 * t + 0.9 * t * t;
            double tilt = Math.toRadians(10 * Math.sin(t * 0.45));
            boolean swell = t >= ticks - 4;
            Vec3 pos = V.up(start, 0.5 * rise + 0.05 * Math.sin(t * 0.5));
            Quaternionf rot = new Quaternionf().rotateY(yaw0 + (float) Math.toRadians(deg)).rotateX((float) tilt);
            cube.to(pos, rot, swell ? 0.9 : 0.25 + 0.45 * rise, 2);
            double[] col = ArmorSystem.gradeRgb(grades.get(Math.min(gi, step[0])));
            SkillFx.rune(level, feet, Opt.of("size", 1.1 + t * 0.03, "life", 0.14, "color", col, "alpha", 0.9, "progress", 1.0, "rate", 0.0, "spin", t * 14.0));
            if (t % 4 == 1) SkillFx.sparks(level, pos, col, 2, 1.2);
        });
        // 터짐 (그림은 몸 앞 2칸이라 1인칭에서 화면을 덮지 않게 작게 — 4칸짜리 터짐은 화면 가득 굵은 픽셀로 보였음, CI 48753739404)
        fx.on(ticks, () -> {
            cube.to(at, null, 0.05, 2);
            VfxKit.burst(fx, at, 1.4 + 0.35 * gi, end, 0);
            VfxKit.sparks(fx, at, end, 10 + 5 * gi, 1.2 + 0.25 * gi, 0);
            VfxKit.ring(fx, feet, 1.2 + 0.35 * gi, end, 0, 10);
            VfxKit.glow(fx, at, 1.6 + 0.35 * gi, end, 0.7, 8);
            ArmorSystem.dropFx(level, feet, best);
            SkillFx.play(level, "entity.firework_rocket.blast", at, 1.2, 0.6);
            if (auto) { // 2026-12-12 자동분해된 것이 있음: 금빛 불똥 · 모루 소리 (금화가 튀어나와 빨려 듦 — deliver)
                VfxKit.sparks(fx, at, GOLD, 10, 1.3, 1);
                VfxKit.ring(fx, feet, 1.0, GOLD, 2, 8);
                SkillFx.play(level, "random.anvil_use", at, 1.7, 0.35);
            }
            if (gi >= 3) {
                VfxKit.ring(fx, feet, 2.0 + 0.4 * (gi - 3), end, 3, 12);
                VfxKit.sparks(fx, V.up(at, 0.4), end, 14, 2.0, 3);
                VfxKit.burst(fx, V.up(at, 0.7), 1.2, Vfx.mix(end, VfxKit.WHITE, 0.5), 4);
            }
            if (gi >= 4) {
                VfxKit.ring(fx, feet, 2.8, end, 6, 14);
                SkillFx.play(level, "beacon.power", at, 1.4, 0.7);
                fx.each(ticks + 1, ticks + 40, 2, t -> {
                    SkillFx.rune(level, feet, Opt.of("size", 2.0, "life", 0.14, "color", end, "alpha", 0.95, "progress", 1.0, "rate", 0.0, "spin", t * 9.0));
                    if (t % 4 == 1) VfxKit.sparks(fx, V.up(feet, 0.3 + (t - ticks) * 0.05), end, 3, 1.6, 0);
                });
            }
        });
        fx.on(ticks + 2, cube::remove);
    }
}
