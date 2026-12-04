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
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-04 초월 갑옷 특수 능력 (사용자 "각 초월 갑옷에는 특수 능력이 있음 예를 들어서 피해를 입으면 데미지 감소, 피해를 주면 몇초 동안 치명타니 공격력 증가, 체력을 % 깍는
 * 대신 그만큼의 공격력 증가"): 컨셉마다 하나 (core.ArmorGear.abilityText — 값은 rules ARMOR_GEAR.concepts.*.ability), 부위마다 — 같은 능력의 초월 부위끼리 더해짐 (n 부위 = × n).
 * <ul>
 *   <li>공격력 「광전」: 늘 — 최대 체력 −hpCut × n %, 공격력 +atk × n %</li>
 *   <li>치명타 「매의 눈」: 피해를 주면 secs 초 동안 치명타 확률 +crit × n %p (다시 맞히면 시간이 새로)</li>
 *   <li>파괴 「처형」: 치명타를 맞히면 secs 초 동안 치명타 피해 +critDmg × n % (stacks 번까지 — 맞힐 때마다 시간이 새로)</li>
 *   <li>생명 「재생」: every 초마다 최대 체력 heal × n % 회복 (다쳤을 때)</li>
 *   <li>수호 「철벽」: 피해를 입으면 secs 초 동안 받는 피해 −cut × n % (stacks 번까지)</li>
 *   <li>마력 「마력 해방」: 스킬을 쓰면 secs 초 동안 룬 피해 +rune × n %</li>
 *   <li>행운 「행운」: 몬스터를 잡으면 chance × n % 확률로 전리품 한 번 더</li>
 *   <li>약탈 「약탈」: 보스를 잡으면 chance × n % 확률로 보상 아이템 한 번 더 (Bosses.rerollChance)</li>
 *   <li>탐험 「깨달음」: 몬스터를 잡으면 chance × n % 확률로 경험치 mult 배</li>
 *   <li>질풍 「질풍」: 평타 every 번마다 secs 초 동안 공격 속도 +aspd × n %</li>
 * </ul>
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
        final Map<String, Long> fxAt = new ConcurrentHashMap<>();
    }

    private static final Map<UUID, P> STATE = new ConcurrentHashMap<>();
    /** 시험이 정할 수 있는 난수 (행운 · 깨달음 · 약탈 — 0 이상 1 미만) */
    public static java.util.function.DoubleSupplier rand = Math::random;

    static void init() {
        DamageNumbers.HitHook hit = DamageNumbers.hitHook;
        DamageNumbers.hitHook = (a, v, d, c) -> {
            hit.hit(a, v, d, c);
            onHit(a, c);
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

    // ------------------------------------------------------------ 값 (다른 기능이 읽음)

    /** 스탯 트리 · 장신구 합에 더할 걸린 버프 (공격력 · 치명타 · 치명타 피해 · 룬 피해) */
    static Map<String, Double> extras(ServerPlayer sp) {
        P p = peek(sp);
        if (p == null || p.pieces.isEmpty()) return Map.of();
        Map<String, Double> out = new LinkedHashMap<>();
        long t = now();
        int atk = p.pieces.getOrDefault("atk", 0);
        if (atk > 0) out.put("atk", v("atk", "atk") * atk);
        int crit = p.pieces.getOrDefault("crit", 0);
        if (crit > 0 && t < p.critUntil) out.put("crit", v("crit", "crit") * crit);
        int cd = p.pieces.getOrDefault("critDmg", 0);
        if (cd > 0 && t < p.critDmgUntil && p.critDmgStacks > 0) out.put("critDmg", v("critDmg", "critDmg") * cd * p.critDmgStacks);
        int rune = p.pieces.getOrDefault("int", 0);
        if (rune > 0 && t < p.runeUntil) out.put("rune", v("int", "rune") * rune);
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

    /** 「철벽」 받는 피해 −% (걸린 동안 · 쌓인 만큼) */
    static double defCut(ServerPlayer sp) {
        P p = peek(sp);
        int n = pieces(sp, "def");
        return p == null || n == 0 || now() >= p.wallUntil ? 0 : v("def", "cut") * n * p.wallStacks;
    }

    /** 「약탈」 보스 보상 아이템을 한 번 더 굴릴 확률 (0 ~ 1) */
    static double rerollChance(ServerPlayer sp) {
        return Math.min(1, v("raid", "chance") * pieces(sp, "raid") / 100);
    }

    // ------------------------------------------------------------ 걸림

    /** 맞힘 (DamageNumbers.hitHook) */
    static void onHit(ServerPlayer sp, boolean crit) {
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

    /** 스킬을 씀 (SkillBarNet.skillHook) */
    static void onSkill(ServerPlayer sp) {
        P p = peek(sp);
        if (p == null || p.pieces.getOrDefault("int", 0) == 0) return;
        boolean fresh = now() >= p.runeUntil;
        p.runeUntil = now() + Math.round(v("int", "secs") * 20);
        if (fresh) fx(sp, "int", 8, "block.enchantment_table.use", 1.3);
    }

    /** 평타 (근접 휘두름 · 활 · 완드) */
    static void onBasic(ServerPlayer sp) {
        P p = peek(sp);
        if (p == null || p.pieces.getOrDefault("aspd", 0) == 0) return;
        int every = (int) Math.max(1, v("aspd", "every"));
        p.basics++;
        if (p.basics % every != 0) return;
        p.aspdUntil = now() + Math.round(v("aspd", "secs") * 20);
        fx(sp, "aspd", 10, "entity.breeze.wind_burst", 1.5);
    }

    /** 0.5초마다 (ArmorSystem): 「재생」 */
    static void tick(ServerPlayer sp) {
        P p = peek(sp);
        if (p == null) return;
        int n = p.pieces.getOrDefault("hp", 0);
        if (n == 0 || !RpgHealth.isRpgMode(sp) || sp.isDeadOrDying()) return;
        long t = now();
        if (t < p.regenAt) return;
        p.regenAt = t + Math.round(v("hp", "every") * 20);
        double max = sp.getMaxHealth();
        if (sp.getHealth() >= max - 1e-3) return;
        double got = RpgHealth.healBy(sp, max * v("hp", "heal") * n / 100);
        if (got > 0) fx(sp, "hp", 5, "block.amethyst_block.chime", 1.8);
    }

    /** 몬스터를 잡음 (Loot.killHook — 경험치 · 전리품 다음): 「행운」 · 「깨달음」 */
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
        ArmorGear.Concept c = ArmorGear.concept(concept);
        double[] rgb = c == null ? new double[] {1, 1, 1} : new double[] {c.rgb()[0] / 255.0, c.rgb()[1] / 255.0, c.rgb()[2] / 255.0};
        Vec3 at = V.up(sp.position(), 1.0);
        SkillFx.sparks(level, at, rgb, sparks, 3);
        SkillFx.burst(level, at, rgb, 0.9, 0.3);
        SkillFx.playFor(sp, sound, pitch, 0.5);
    }
}
