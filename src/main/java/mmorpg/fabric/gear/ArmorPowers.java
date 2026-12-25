package mmorpg.fabric.gear;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.core.ArmorGear;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.quest.Loot;
import mmorpg.fabric.rune.SkillBarNet;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-04 초월 갑옷 특수 능력 (사용자 "각 초월 갑옷에는 특수 능력이 있음 예를 들어서 피해를 입으면 데미지 감소, 피해를 주면 몇초 동안 치명타니 공격력 증가, 체력을 % 깍는
 * 대신 그만큼의 공격력 증가"): 컨셉마다 하나 (core.ArmorGear.abilityText — 값은 rules ARMOR_GEAR.concepts.*.ability), 부위마다 — 같은 능력의 초월 부위끼리 더해짐 (n 부위 = × n).
 * <ul>
 *   <li>공격력 「광전」: 늘 — 최대 체력 −hpCut × n %, 공격력 +atk × n %</li>
 *   <li>치명타 「매의 눈」: 피해를 주면 secs 초 동안 치명타 확률 +crit × n %p · 치명타 피해 +critDmg × n % (2026-12-25 상향 — 다시 맞히면 시간이 새로)</li>
 *   <li>파괴 「처형」: 치명타를 맞히면 secs 초 동안 치명타 피해 +critDmg × n % (stacks 번까지 — 맞힐 때마다 시간이 새로)</li>
 *   <li>생명 「재생」: every 초마다 최대 체력 heal × n % 회복 (다쳤을 때)</li>
 *   <li>수호 「철벽」: 피해를 입으면 secs 초 동안 받는 피해 −cut × n % (stacks 번까지)</li>
 *   <li>마력 「마력 해방」: 스킬을 쓰면 secs 초 동안 룬 피해 +rune × n %</li>
 *   <li>행운 「행운」: 몬스터를 잡으면 chance × n % 확률로 전리품 한 번 더</li>
 *   <li>약탈 「약탈」: 보스를 잡으면 chance × n % 확률로 보상 아이템 한 번 더 (Bosses.rerollChance)</li>
 *   <li>탐험 「깨달음」: 몬스터를 잡으면 chance × n % 확률로 경험치 mult 배</li>
 *   <li>질풍 「질풍」: 평타 every 번마다 secs 초 동안 공격 속도 +aspd × n %</li>
 * </ul>
 * 2026-12-10 새 컨셉 열다섯 (사용자 "등급마다 이름하고 컨셉이 다 달라야" → 컨셉 25):
 * <ul>
 *   <li>타격 「연격」: 평타를 칠 때마다 secs 초 동안 평타 피해 +basic × n % (stacks 번까지)</li>
 *   <li>기예 「기세」: 체력이 above % 이상일 때 직업 스킬 피해 +skill × n %</li>
 *   <li>토벌 「거인 사냥」: 보스를 맞히면 secs 초 동안 보스 피해 +boss × n % (stacks 번까지)</li>
 *   <li>흡혈 「피의 갈증」: 체력이 below % 아래일 때 흡혈 +more × n %</li>
 *   <li>신속 「바람막이」: 달리는 동안 받는 피해 −cut × n %</li>
 *   <li>회피 「잔상」: 공격을 피하면 secs 초 동안 치명타 확률 +crit × n %p</li>
 *   <li>시간 「몰입」: 체력이 above % 이상일 때 재사용 대기 감소 +cdr × n %</li>
 *   <li>룬 「룬 공명」: 스킬을 쓸 때마다 secs 초 동안 룬 피해 +rune × n % (stacks 번까지)</li>
 *   <li>원소 「원소 폭주」: 원소 반응을 일으키면 secs 초 동안 공격력 · 마력 +amp × n %</li>
 *   <li>치유 「구원」: 체력이 below % 아래인 대상에게 주는 회복량 +heal × n %</li>
 *   <li>회복 「불씨」: 체력이 below % 아래로 떨어지면 cool 초에 한 번 최대 체력 heal × n % 회복</li>
 *   <li>결계 「수정 갑주」: 보호막이 있는 동안 받는 피해 −cut × n %</li>
 *   <li>가시 「가시 폭풍」: 체력이 below % 아래일 때 가시 피해 +more × n %</li>
 *   <li>재물 「황금 손」: 몬스터가 실버를 떨어뜨리면 chance × n % 확률로 두 배</li>
 *   <li>사냥 「학살」: 몬스터를 잡으면 secs 초 동안 일반 몬스터 피해 +mob × n % (stacks 번까지)</li>
 * </ul>
 * 새 주옵션 가운데 때를 재는 것도 여기 (초월이 아니어도 — 입은 갑옷의 합 ArmorSystem.total): 흡혈 (맞히는 동안 stealSecs 초마다 최대 체력의 %) · 체력 재생
 * (regenSecs 초마다) · 보호막 (shieldSecs 초마다) · 가시 (맞으면 thornsCd 초에 한 번 최대 체력의 % 를 때린 적에게) · 회피 (맞기 전에 — 상한 dodgeCap).
 * 걸릴 때 그 컨셉 색 불티 · 소리 (같은 능력은 1초에 한 번까지 — 화면이 어지럽지 않게).
 */
public final class ArmorPowers {
    private ArmorPowers() {}

    /** 사람마다: 입은 초월 부위 수 (컨셉 → n) · 걸린 버프 (끝나는 틱) · 쌓인 수 · 평타 셈 · 다음 재생 틱 · 마지막 연출 틱 */
    static final class P {
        Map<String, Integer> pieces = Map.of();
        long critUntil;
        long critDmgUntil;
        int critDmgStacks;
        long wallUntil;
        int wallStacks;
        long runeUntil;
        long aspdUntil;
        int basics;
        long regenAt;
        // 2026-12-10 새 능력: 「연격」 · 「거인 사냥」 · 「학살」 · 「룬 공명」 (끝나는 틱 · 쌓인 수), 「잔상」 · 「원소 폭주」 (끝나는 틱), 「불씨」 (다시 쓸 수 있는 틱)
        long comboUntil;
        int comboStacks;
        long huntUntil;
        int huntStacks;
        long slayUntil;
        int slayStacks;
        long echoUntil;
        int echoStacks;
        long blurUntil;
        long surgeUntil;
        long emberAt;
        // 2026-12-10 새 주옵션: 흡혈 (마지막으로 회복한 틱) · 체력 재생 · 보호막 (다음 틱) · 가시 (다시 되돌릴 수 있는 틱)
        long stealAt;
        long mendAt;
        long wardAt;
        long thornsAt;
        final Map<String, Long> fxAt = new ConcurrentHashMap<>();
    }

    private static final Map<UUID, P> STATE = new ConcurrentHashMap<>();
    /** 시험이 정할 수 있는 난수 (행운 · 깨달음 · 약탈 · 회피 · 황금 손 — 0 이상 1 미만) */
    public static java.util.function.DoubleSupplier rand = Math::random;

    static void init() {
        DamageNumbers.HitHook hit = DamageNumbers.hitHook;
        DamageNumbers.hitHook = (a, v, d, c) -> {
            hit.hit(a, v, d, c);
            onHit(a, v, d, c);
        };
        java.util.function.BiConsumer<ServerPlayer, String> skill = SkillBarNet.skillHook;
        SkillBarNet.skillHook = (sp, n) -> {
            skill.accept(sp, n);
            onSkill(sp);
        };
        java.util.function.BiConsumer<ServerPlayer, mmorpg.core.Weapon> swing = RpgCombat.swingHook;
        RpgCombat.swingHook = (sp, w) -> {
            swing.accept(sp, w);
            onBasic(sp);
        };
        java.util.function.BiConsumer<ServerPlayer, mmorpg.core.Weapon> shot = RpgCombat.shotHook;
        RpgCombat.shotHook = (sp, w) -> {
            shot.accept(sp, w);
            onBasic(sp);
        };
        // 2026-12-23 「원소 폭주」 = 가하는 피해 (평타 · 직업 스킬 · 룬 — 마법 계열 10판: 「마력 해방」 은 마력 %, 「룬 공명」 은 룬 피해 % 로 · extras)
        java.util.function.ToDoubleFunction<ServerPlayer> dealt = RpgCombat.dealtMult;
        RpgCombat.dealtMult = sp -> dealt.applyAsDouble(sp) * dealtMult(sp);
    }

    /**
     * 2026-12-23 가하는 피해 배율 (사용자 "마력 갑옷이 여러개의 바리애션이 있으면 겠다는건데 가하는 피해 증가, 룬 피해 증가, 마력 % 증가 이런식에 특수 효과가 여러개"
     * · 고름 "마법 계열 다섯의 효과를 다르게"): 원소 「원소 폭주」 — 원소 반응을 일으키면 secs 초 동안 + dealt × 부위. (마력 「마력 해방」 = 마력 % · 룬 「룬 공명」 =
     * 룬 피해 % 는 {@link #extras})
     */
    static double dealtMult(ServerPlayer sp) {
        P p = peek(sp);
        if (p == null || p.pieces.isEmpty()) return 1;
        int surge = p.pieces.getOrDefault("elem", 0);
        return surge > 0 && now() < p.surgeUntil ? 1 + v("elem", "dealt") * surge / 100 : 1;
    }

    private static P of(ServerPlayer sp) {
        return STATE.computeIfAbsent(sp.getUUID(), k -> new P());
    }

    private static P peek(ServerPlayer sp) {
        return sp == null ? null : STATE.get(sp.getUUID());
    }

    static void forget(UUID id) {
        STATE.remove(id);
    }

    /** 입은 초월 부위 수가 바뀜 (ArmorSystem) */
    static void update(ServerPlayer sp, Map<String, Integer> pieces) {
        P p = of(sp);
        p.pieces = Map.copyOf(pieces);
        if (pieces.isEmpty()) {
            p.critUntil = p.critDmgUntil = p.wallUntil = p.runeUntil = p.aspdUntil = 0;
            p.critDmgStacks = p.wallStacks = p.basics = 0;
            p.comboUntil = p.huntUntil = p.slayUntil = p.echoUntil = p.blurUntil = p.surgeUntil = 0;
            p.comboStacks = p.huntStacks = p.slayStacks = p.echoStacks = 0;
        }
    }

    /** 그 능력의 초월 부위 수 */
    public static int pieces(ServerPlayer sp, String concept) {
        P p = peek(sp);
        if (p == null) return 0;
        Integer n = p.pieces.get(concept);
        return n == null ? 0 : n;
    }

    private static double v(String concept, String key) {
        return ArmorGear.ability(concept, key);
    }

    private static long now() {
        return Tasks.now();
    }

    /** 지금 체력 ÷ 최대 체력 (0 ~ 1) */
    private static double ratio(ServerPlayer sp) {
        double max = sp.getMaxHealth();
        return max > 0 ? Math.max(0, Math.min(1, sp.getHealth() / max)) : 0;
    }

    // ------------------------------------------------------------ 값 (다른 기능이 읽음)

    /** 스탯 트리 · 장신구 합에 더할 걸린 버프 (공격력 · 마력 · 치명타 · 치명타 피해 · 룬 피해 · 재사용 대기 감소) */
    static Map<String, Double> extras(ServerPlayer sp) {
        P p = peek(sp);
        if (p == null || p.pieces.isEmpty()) return Map.of();
        Map<String, Double> out = new LinkedHashMap<>();
        long t = now();
        int atk = p.pieces.getOrDefault("atk", 0);
        if (atk > 0) out.merge("atk", v("atk", "atk") * atk, Double::sum);
        int crit = p.pieces.getOrDefault("crit", 0);
        if (crit > 0 && t < p.critUntil) {
            out.merge("crit", v("crit", "crit") * crit, Double::sum);
            out.merge("critDmg", v("crit", "critDmg") * crit, Double::sum); // 2026-12-25 상향 — 치명 피해도 (규칙에 없으면 0)
        }
        int cd = p.pieces.getOrDefault("critDmg", 0);
        if (cd > 0 && t < p.critDmgUntil && p.critDmgStacks > 0) out.merge("critDmg", v("critDmg", "critDmg") * cd * p.critDmgStacks, Double::sum);
        // 2026-12-23 마법 계열 10판: 「마력 해방」 = 스킬을 쓰면 secs 초 동안 마력 % (matk × 부위)
        int mana = p.pieces.getOrDefault("int", 0);
        if (mana > 0 && t < p.runeUntil) out.merge("matk", v("int", "matk") * mana, Double::sum);
        // 2026-12-10 「잔상」 · 「룬 공명」 · 「몰입」 (「원소 폭주」 는 2026-12-23 가하는 피해로 — {@link #dealtMult})
        int blur = p.pieces.getOrDefault("dodge", 0);
        if (blur > 0 && t < p.blurUntil) out.merge("crit", v("dodge", "crit") * blur, Double::sum);
        // 2026-12-23 마법 계열 10판: 「룬 공명」 = 스킬마다 룬 피해 % 쌓임 (rune × 부위 × 쌓인 수)
        int echo = p.pieces.getOrDefault("rune", 0);
        if (echo > 0 && t < p.echoUntil && p.echoStacks > 0) out.merge("rune", v("rune", "rune") * echo * p.echoStacks, Double::sum);
        int flow = p.pieces.getOrDefault("cdr", 0);
        if (flow > 0 && ratio(sp) >= v("cdr", "above") / 100) out.merge("cdr", v("cdr", "cdr") * flow, Double::sum);
        return out;
    }

    /** 「광전」 최대 체력 −% */
    static double hpCut(ServerPlayer sp) {
        return v("atk", "hpCut") * pieces(sp, "atk");
    }

    /** 「질풍」 공격 속도 +% (걸린 동안) */
    static double aspd(ServerPlayer sp) {
        P p = peek(sp);
        int n = pieces(sp, "aspd");
        return p == null || n == 0 || now() >= p.aspdUntil ? 0 : v("aspd", "aspd") * n;
    }

    /**
     * 받는 피해 −%: 「철벽」 (걸린 동안 · 쌓인 만큼) + 2026-12-10 「바람막이」 (달리는 동안) + 「수정 갑주」 (보호막이 있는 동안) — 더한 값 (ArmorSystem.reduction 이
     * 방어력 감소와 곱함)
     */
    static double defCut(ServerPlayer sp) {
        P p = peek(sp);
        if (p == null || p.pieces.isEmpty()) return 0;
        double cut = 0;
        int wall = p.pieces.getOrDefault("def", 0);
        if (wall > 0 && now() < p.wallUntil) cut += v("def", "cut") * wall * p.wallStacks;
        int wind = p.pieces.getOrDefault("speed", 0);
        if (wind > 0 && sp.isSprinting()) cut += v("speed", "cut") * wind;
        int ward = p.pieces.getOrDefault("shield", 0);
        if (ward > 0 && RpgHealth.shieldOf(sp) > 0) cut += v("shield", "cut") * ward;
        return cut;
    }

    /** 「약탈」 보스 보상 아이템을 한 번 더 굴릴 확률 (0 ~ 1) */
    static double rerollChance(ServerPlayer sp) {
        return Math.min(1, v("raid", "chance") * pieces(sp, "raid") / 100);
    }

    /** 2026-12-10 「연격」 평타 피해 +% (걸린 동안 · 쌓인 만큼) */
    static double basic(ServerPlayer sp) {
        P p = peek(sp);
        int n = pieces(sp, "basic");
        return p == null || n == 0 || now() >= p.comboUntil ? 0 : v("basic", "basic") * n * p.comboStacks;
    }

    /** 2026-12-10 「기세」 직업 스킬 피해 +% (체력이 above % 이상일 때) */
    static double skill(ServerPlayer sp) {
        int n = pieces(sp, "skill");
        return n == 0 || ratio(sp) < v("skill", "above") / 100 ? 0 : v("skill", "skill") * n;
    }

    /** 2026-12-10 「거인 사냥」 보스 피해 +% (걸린 동안 · 쌓인 만큼) */
    static double boss(ServerPlayer sp) {
        P p = peek(sp);
        int n = pieces(sp, "boss");
        return p == null || n == 0 || now() >= p.huntUntil ? 0 : v("boss", "boss") * n * p.huntStacks;
    }

    /** 2026-12-10 「학살」 일반 몬스터 피해 +% (걸린 동안 · 쌓인 만큼) */
    static double mob(ServerPlayer sp) {
        P p = peek(sp);
        int n = pieces(sp, "mob");
        return p == null || n == 0 || now() >= p.slayUntil ? 0 : v("mob", "mob") * n * p.slayStacks;
    }

    /** 2026-12-10 「피의 갈증」 흡혈 +% (체력이 below % 아래일 때) */
    static double stealMore(ServerPlayer sp) {
        int n = pieces(sp, "steal");
        return n == 0 || ratio(sp) >= v("steal", "below") / 100 ? 0 : v("steal", "more") * n;
    }

    /** 2026-12-10 「가시 폭풍」 가시 피해 +% (체력이 below % 아래일 때) */
    static double thornsMore(ServerPlayer sp) {
        int n = pieces(sp, "thorns");
        return n == 0 || ratio(sp) >= v("thorns", "below") / 100 ? 0 : v("thorns", "more") * n;
    }

    /** 2026-12-10 「구원」 주는 회복량 +% (받는 사람의 체력이 below % 아래일 때 — giver 가 입은 초월 치유 부위) */
    static double healMore(ServerPlayer giver, ServerPlayer target) {
        int n = pieces(giver, "heal");
        return n == 0 || target == null || ratio(target) >= v("heal", "below") / 100 ? 0 : v("heal", "heal") * n;
    }

    /** 2026-12-10 「황금 손」 실버 배 (chance × n % 확률로 2 — 아니면 1) */
    static double silverBonus(ServerPlayer sp) {
        int n = pieces(sp, "silver");
        if (n == 0 || rand.getAsDouble() >= v("silver", "chance") * n / 100) return 1;
        fx(sp, "silver", 10, "entity.player.levelup", 1.7);
        if (sp.level() instanceof ServerLevel level) DamageNumbers.showAt(level, V.up(sp.position(), 2.4), "§6황금 손! §f실버 ×2");
        return 2;
    }

    // ------------------------------------------------------------ 걸림

    /** 맞힘 (DamageNumbers.hitHook — 맞은 것 · 실제로 깎인 체력 · 치명타인지) */
    static void onHit(ServerPlayer sp, LivingEntity victim, double dealt, boolean crit) {
        if (sp == null) return;
        steal(sp, victim, dealt);
        P p = peek(sp);
        if (p == null || p.pieces.isEmpty()) return;
        long t = now();
        if (p.pieces.getOrDefault("crit", 0) > 0) {
            boolean fresh = t >= p.critUntil;
            p.critUntil = t + Math.round(v("crit", "secs") * 20);
            if (fresh) fx(sp, "crit", 6, "block.amethyst_block.resonate", 1.6);
        }
        if (crit && p.pieces.getOrDefault("critDmg", 0) > 0) {
            int max = (int) Math.max(1, v("critDmg", "stacks"));
            if (t >= p.critDmgUntil) p.critDmgStacks = 0;
            int before = p.critDmgStacks;
            p.critDmgStacks = Math.min(max, p.critDmgStacks + 1);
            p.critDmgUntil = t + Math.round(v("critDmg", "secs") * 20);
            if (p.critDmgStacks > before) fx(sp, "critDmg", 4 + p.critDmgStacks * 2, "entity.blaze.shoot", 1.2 + 0.15 * p.critDmgStacks);
        }
        // 2026-12-10 「거인 사냥」: 보스를 맞히면 쌓임
        if (p.pieces.getOrDefault("boss", 0) > 0 && victim != null && ArmorSystem.isBoss(victim)) {
            int max = (int) Math.max(1, v("boss", "stacks"));
            if (t >= p.huntUntil) p.huntStacks = 0;
            int before = p.huntStacks;
            p.huntStacks = Math.min(max, p.huntStacks + 1);
            p.huntUntil = t + Math.round(v("boss", "secs") * 20);
            if (p.huntStacks > before) fx(sp, "boss", 4 + p.huntStacks * 2, "entity.blaze.shoot", 0.9 + 0.1 * p.huntStacks);
        }
    }

    /**
     * 2026-12-10 주옵션 흡혈: 적 (플레이어 아님) 을 맞히면 1초에 한 번 최대 체력 × 흡혈 % × (지난 시간 ÷ stealSecs — 한 주기까지) 회복. 다쳤을 때만 (가득 차 있으면 다음
     * 맞힘으로 미룸)
     */
    private static void steal(ServerPlayer sp, LivingEntity victim, double dealt) {
        double pct = ArmorSystem.total(sp, "steal");
        if (!(pct > 0) || !(dealt > 0) || victim == null || victim instanceof Player || victim == sp) return;
        if (!RpgHealth.isRpgMode(sp) || sp.isDeadOrDying()) return;
        P p = of(sp);
        long t = now();
        // 처음 (아직 회복한 적 없음 — stealAt 0) 은 한 주기 몫: 서버가 막 켜져 틱 수가 작을 때 첫 흡혈이 막히거나 줄던 것 고침 (main CI 50501339749 — 게임 시험
        // newConceptCombat 이 서버 앞쪽 틱에 돌아 "steal healed 0.0")
        long since = p.stealAt == 0 ? Long.MAX_VALUE / 4 : t - p.stealAt;
        if (since < 20) return;
        double max = sp.getMaxHealth();
        if (sp.getHealth() >= max - 1e-3) return;
        double window = Math.max(20, ArmorGear.mechanic("stealSecs", 5) * 20);
        double heal = max * pct / 100 * Math.min(window, since) / window * (1 + stealMore(sp) / 100);
        p.stealAt = t;
        if (RpgHealth.healBy(sp, heal) > 0) quietFx(sp, "steal", 4);
    }

    /** 피해를 입음 (LivingEntityMixin — 갑옷 감소를 계산할 때) */
    public static void onHurt(ServerPlayer sp) {
        P p = peek(sp);
        if (p == null || p.pieces.getOrDefault("def", 0) == 0) return;
        long t = now();
        int max = (int) Math.max(1, v("def", "stacks"));
        if (t >= p.wallUntil) p.wallStacks = 0;
        int before = p.wallStacks;
        p.wallStacks = Math.min(max, p.wallStacks + 1);
        p.wallUntil = t + Math.round(v("def", "secs") * 20);
        if (p.wallStacks > before) fx(sp, "def", 4 + p.wallStacks * 2, "item.shield.block", 0.9 + 0.1 * p.wallStacks);
    }

    /**
     * 2026-12-10 주옵션 회피 (RpgHealth.dodge — 맞기 전): 회피 확률 (상한 mechanics.dodgeCap) 로 그 피해를 통째로 피함. 몬스터 · 보스가 준 피해만 (환경 · 다른 플레이어 ·
     * 무적을 넘는 피해는 피하지 않음). 피하면 「잔상」 이 걸림
     */
    static boolean dodge(ServerPlayer sp, DamageSource src, float amount) {
        if (sp == null || src == null || !(amount > 0)) return false;
        double chance = Math.min(ArmorGear.mechanic("dodgeCap", 35), ArmorSystem.total(sp, "dodge"));
        if (!(chance > 0) || !RpgHealth.isRpgMode(sp) || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        Entity by = src.getEntity();
        if (!(by instanceof LivingEntity) || by == sp || by instanceof Player) return false;
        if (rand.getAsDouble() >= chance / 100) return false;
        P p = of(sp);
        if (p.pieces.getOrDefault("dodge", 0) > 0) p.blurUntil = now() + Math.round(v("dodge", "secs") * 20);
        Long last = p.fxAt.get("dodge");
        if ((last == null || now() - last >= 20) && sp.level() instanceof ServerLevel level) DamageNumbers.showAt(level, V.up(sp.position(), 2.3), "§f회피!");
        fx(sp, "dodge", 8, "entity.breeze.wind_burst", 1.8);
        return true;
    }

    /**
     * 2026-12-10 주옵션 가시 (RpgHealth.takenHook — 받은 피해가 정해진 뒤): 몬스터 · 보스에게 맞으면 thornsCd 초에 한 번, 다음 틱에 때린 적에게 최대 체력 × 가시 % (× 「가시 폭풍」)
     * 를 되돌려 줌 (가시 피해 — 평타 공식 · 스킬 배율 없음, 가시로 받은 피해는 되돌리지 않음)
     */
    static void onTaken(ServerPlayer sp, DamageSource src, double amount) {
        if (sp == null || src == null || !(amount > 0)) return;
        double pct = ArmorSystem.total(sp, "thorns");
        if (!(pct > 0) || !RpgHealth.isRpgMode(sp) || src.is(DamageTypes.THORNS)) return;
        if (!(src.getEntity() instanceof LivingEntity foe) || foe == sp || foe instanceof Player || !foe.isAlive()) return;
        P p = of(sp);
        long t = now();
        if (t < p.thornsAt) return;
        p.thornsAt = t + Math.max(1, Math.round(ArmorGear.mechanic("thornsCd", 1) * 20));
        double dmg = sp.getMaxHealth() * pct / 100 * (1 + thornsMore(sp) / 100);
        Tasks.later(1, () -> {
            if (sp.isRemoved() || sp.isDeadOrDying() || foe.isRemoved() || !foe.isAlive() || !Kit.canHit(sp, foe)) return;
            int cd = foe.damageCooldownTime;
            foe.damageCooldownTime = 0;
            boolean ok = Kit.applySkillDamage(sp, foe, dmg, false, Kit.Cause.THORNS, DamageNumbers.Style.RUNE);
            if (!foe.isRemoved()) foe.damageCooldownTime = Math.max(cd, 0);
            if (ok && foe.level() instanceof ServerLevel level) {
                ArmorGear.Concept c = ArmorGear.concept("thorns");
                double[] rgb = c == null ? new double[] {0.3, 0.7, 0.4} : new double[] {c.rgb()[0] / 255.0, c.rgb()[1] / 255.0, c.rgb()[2] / 255.0};
                SkillFx.sparks(level, V.up(foe.position(), Math.max(0.5, foe.getBbHeight() * 0.5)), rgb, 8, 3.5);
            }
        });
    }

    /** 스킬을 씀 (SkillBarNet.skillHook) */
    static void onSkill(ServerPlayer sp) {
        P p = peek(sp);
        if (p == null || p.pieces.isEmpty()) return;
        long t = now();
        if (p.pieces.getOrDefault("int", 0) > 0) {
            boolean fresh = t >= p.runeUntil;
            p.runeUntil = t + Math.round(v("int", "secs") * 20);
            if (fresh) fx(sp, "int", 8, "block.enchantment_table.use", 1.3);
        }
        // 2026-12-10 「룬 공명」: 스킬을 쓸 때마다 쌓임
        if (p.pieces.getOrDefault("rune", 0) > 0) {
            int max = (int) Math.max(1, v("rune", "stacks"));
            if (t >= p.echoUntil) p.echoStacks = 0;
            int before = p.echoStacks;
            p.echoStacks = Math.min(max, p.echoStacks + 1);
            p.echoUntil = t + Math.round(v("rune", "secs") * 20);
            if (p.echoStacks > before) fx(sp, "rune", 4 + p.echoStacks * 2, "block.enchantment_table.use", 1.0 + 0.2 * p.echoStacks);
        }
    }

    /** 평타 (근접 휘두름 · 활 · 완드) */
    static void onBasic(ServerPlayer sp) {
        P p = peek(sp);
        if (p == null || p.pieces.isEmpty()) return;
        long t = now();
        // 2026-12-10 「연격」: 평타를 칠 때마다 쌓임
        if (p.pieces.getOrDefault("basic", 0) > 0) {
            int max = (int) Math.max(1, v("basic", "stacks"));
            if (t >= p.comboUntil) p.comboStacks = 0;
            int before = p.comboStacks;
            p.comboStacks = Math.min(max, p.comboStacks + 1);
            p.comboUntil = t + Math.round(v("basic", "secs") * 20);
            if (p.comboStacks > before && p.comboStacks == max) fx(sp, "basic", 10, "entity.blaze.shoot", 1.5);
        }
        if (p.pieces.getOrDefault("aspd", 0) == 0) return;
        int every = (int) Math.max(1, v("aspd", "every"));
        p.basics++;
        if (p.basics % every != 0) return;
        p.aspdUntil = t + Math.round(v("aspd", "secs") * 20);
        fx(sp, "aspd", 10, "entity.breeze.wind_burst", 1.5);
    }

    /** 2026-12-10 원소 반응을 일으킴 (ElementSystem.reactHook): 「원소 폭주」 */
    static void onReact(ServerPlayer sp) {
        P p = peek(sp);
        if (p == null || p.pieces.getOrDefault("elem", 0) == 0) return;
        boolean fresh = now() >= p.surgeUntil;
        p.surgeUntil = now() + Math.round(v("elem", "secs") * 20);
        if (fresh) fx(sp, "elem", 10, "block.amethyst_block.resonate", 1.2);
    }

    /** 0.5초마다 (ArmorSystem): 「재생」 · 2026-12-10 주옵션 체력 재생 · 보호막 · 「불씨」 */
    static void tick(ServerPlayer sp) {
        P p = peek(sp);
        if (p == null || !RpgHealth.isRpgMode(sp) || sp.isDeadOrDying()) return;
        long t = now();
        double max = sp.getMaxHealth();
        int n = p.pieces.getOrDefault("hp", 0);
        if (n > 0 && t >= p.regenAt) {
            p.regenAt = t + Math.round(v("hp", "every") * 20);
            if (sp.getHealth() < max - 1e-3) {
                double got = RpgHealth.healBy(sp, max * v("hp", "heal") * n / 100);
                if (got > 0) fx(sp, "hp", 5, "block.amethyst_block.chime", 1.8);
            }
        }
        // 주옵션 체력 재생: 1초마다 최대 체력 × 재생 % ÷ regenSecs (다쳤을 때)
        double regen = ArmorSystem.total(sp, "regen");
        if (regen > 0 && t >= p.mendAt) {
            p.mendAt = t + 20;
            if (sp.getHealth() < max - 1e-3) {
                double secs = Math.max(1, ArmorGear.mechanic("regenSecs", 5));
                if (RpgHealth.healBy(sp, max * regen / 100 / secs) > 0) quietFx(sp, "regen", 3);
            }
        }
        // 주옵션 보호막: shieldSecs 초마다 최대 체력 × 보호막 % 까지 채움 (더 큰 보호막이 걸려 있으면 건드리지 않음 — 남의 보호막 시간을 늘리지 않게)
        double shield = ArmorSystem.total(sp, "shield");
        if (shield > 0 && t >= p.wardAt) {
            int every = (int) Math.max(20, Math.round(ArmorGear.mechanic("shieldSecs", 10) * 20));
            p.wardAt = t + every;
            double amount = max * shield / 100;
            if (RpgHealth.shieldOf(sp) < amount - 0.05 && RpgHealth.addShield(sp, amount, every + 20, amount) > 0.05) quietFx(sp, "shield", 6);
        }
        // 「불씨」: 체력이 below % 아래로 떨어지면 cool 초에 한 번 바로 회복
        int ember = p.pieces.getOrDefault("regen", 0);
        if (ember > 0 && t >= p.emberAt && sp.getHealth() < max * v("regen", "below") / 100) {
            p.emberAt = t + Math.round(v("regen", "cool") * 20);
            double got = RpgHealth.healBy(sp, max * v("regen", "heal") * ember / 100);
            if (got > 0) {
                fx(sp, "regen", 14, "block.amethyst_block.chime", 1.2);
                if (sp.level() instanceof ServerLevel level) DamageNumbers.showAt(level, V.up(sp.position(), 2.3), "§d불씨! §a+" + DamageNumbers.numberFor(sp, got));
            }
        }
    }

    /** 몬스터를 잡음 (Loot.killHook — 경험치 · 전리품 다음): 「행운」 · 「깨달음」 · 2026-12-10 「학살」 */
    static void onKill(ServerPlayer sp, Entity dead, String key) {
        P p = peek(sp);
        if (p == null || p.pieces.isEmpty() || !(dead.level() instanceof ServerLevel level)) return;
        Vec3 at = dead.position();
        int luck = p.pieces.getOrDefault("drop", 0);
        if (luck > 0 && rand.getAsDouble() < v("drop", "chance") * luck / 100) {
            Loot.rollDrop(key, level, at, sp, true);
            fx(sp, "drop", 10, "entity.player.levelup", 1.9);
            DamageNumbers.showAt(level, V.up(at, 1.6), "§a행운!");
        }
        int wis = p.pieces.getOrDefault("exp", 0);
        if (wis > 0 && rand.getAsDouble() < v("exp", "chance") * wis / 100) {
            int xp = (int) Math.round(Loot.monsterXp(sp, key) * Loot.xpMult.applyAsDouble(sp) * Math.max(0, v("exp", "mult") - 1));
            if (xp > 0) {
                sp.giveExperiencePoints(xp);
                DamageNumbers.showAt(level, V.up(at, 1.9), "§3깨달음! §a+" + xp + " 경험치");
                fx(sp, "exp", 10, "entity.player.levelup", 1.4);
            }
        }
        if (p.pieces.getOrDefault("mob", 0) > 0) {
            long t = now();
            int max = (int) Math.max(1, v("mob", "stacks"));
            if (t >= p.slayUntil) p.slayStacks = 0;
            int before = p.slayStacks;
            p.slayStacks = Math.min(max, p.slayStacks + 1);
            p.slayUntil = t + Math.round(v("mob", "secs") * 20);
            if (p.slayStacks > before) fx(sp, "mob", 4 + p.slayStacks * 2, "entity.blaze.shoot", 1.0 + 0.12 * p.slayStacks);
        }
    }

    /** 걸린 연출: 그 컨셉 색 불티 · 소리 (같은 능력은 1초에 한 번까지) */
    private static void fx(ServerPlayer sp, String concept, int sparks, String sound, double pitch) {
        P p = peek(sp);
        long t = now();
        if (p != null) {
            Long last = p.fxAt.get(concept);
            if (last != null && t - last < 20) return;
            p.fxAt.put(concept, t);
        }
        if (!(sp.level() instanceof ServerLevel level)) return;
        Vec3 at = V.up(sp.position(), 1.0);
        double[] rgb = rgb(concept);
        SkillFx.sparks(level, at, rgb, sparks, 3);
        SkillFx.burst(level, at, rgb, 0.9, 0.3);
        SkillFx.playFor(sp, sound, pitch, 0.5);
    }

    /** 조용한 연출 (자주 걸리는 주옵션 — 흡혈 · 체력 재생 · 보호막): 그 컨셉 색 불티 조금, 소리 없음 (2초에 한 번까지) */
    private static void quietFx(ServerPlayer sp, String concept, int sparks) {
        P p = peek(sp);
        long t = now();
        if (p != null) {
            Long last = p.fxAt.get("q:" + concept);
            if (last != null && t - last < 40) return;
            p.fxAt.put("q:" + concept, t);
        }
        if (!(sp.level() instanceof ServerLevel level)) return;
        SkillFx.sparks(level, V.up(sp.position(), 1.0), rgb(concept), sparks, 2);
    }

    private static double[] rgb(String concept) {
        ArmorGear.Concept c = ArmorGear.concept(concept);
        return c == null ? new double[] {1, 1, 1} : new double[] {c.rgb()[0] / 255.0, c.rgb()[1] / 255.0, c.rgb()[2] / 255.0};
    }
}
