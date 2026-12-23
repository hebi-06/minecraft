package mmorpg.core;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure parts of combat.js: damage and crit multipliers and the "cannot use" warning. Stats are
 * passed in ({@code s} = effective stats, see {@link Stats#effectiveStats}); the event handling
 * that applies them needs Minecraft.
 */
public final class Combat {
    private Combat() {}

    /** combat.js MELEE. */
    private static final Set<String> MELEE = Set.of("sword", "dagger", "axe", "shield", "greatsword");
    /** combat.js critChanceOf default cap (RUNE_STRIKE.critCap). */
    private static final double CRIT_CAP = Rules.get().obj("RUNE_STRIKE").num("critCap");

    /** combat.js isMeleeWeapon (+ the Java-only stage 12 types: TYPES[type].melee — 창 · 낫 · 전투 망치 · 성스러운 홀). */
    public static boolean isMeleeWeapon(Weapon w) {
        return w != null && (MELEE.contains(w.type()) || (w.typeDef() != null && w.typeDef().truthy("melee")));
    }

    /**
     * combat.js statMultiplier: 1 + Σ stat × per over the weapon's damage scaling (skills use it too). 2026-11-14 자바 전용 규칙 ATTACK_SPEED 가 있으면
     * 민첩 몫은 {@link AttackSpeed#damageTerm} (요구 민첩 + 상한을 넘은 몫 — 나머지 민첩은 공속)
     */
    public static double statMultiplier(Map<String, Double> s, Weapon w) {
        return statMultiplier(s, w, null);
    }

    /** 2026-12-05 스탯 역할 2판 (StatRoles): 평타 스탯 = 직업 j 의 무기면 직업 계수 스탯, 아니면 무기 종류의 스탯 (힘 · 마력 · 체력) */
    public static double statMultiplier(Map<String, Double> s, Weapon w, Jobs.Job j) {
        if (StatRoles.enabled()) return 1 + StatRoles.weaponSum(s, w, j);
        if (AttackSpeed.enabled()) return 1 + AttackSpeed.statSum(s, w);
        double sum = 0;
        for (Weapons.Scaling b : w.scaling()) sum = sum + Stats.get(s, b.stat()) * b.per();
        return 1 + sum;
    }

    /** combat.js powerMultiplier: stat multiplier × (1 + enhancement bonus of the held weapon's level). */
    public static double powerMultiplier(Map<String, Double> s, Weapon w, double enhance) {
        return powerMultiplier(s, w, enhance, null);
    }

    /** 2026-12-05 직업 j 를 따른 평타 스탯 (StatRoles 2판) */
    public static double powerMultiplier(Map<String, Double> s, Weapon w, double enhance, Jobs.Job j) {
        // 2026-12-23 완드 · 홀 (MagicWeapons — 사용자 "완드에 공격력 말고 마력 깡스탯으로"): 마법 평타 = 마력 합 × 마력 1 의 피해. s 의 마력에 무기 마력이 이미
        // 들어 있어야 함 (게임: 장착하면 스탯 보너스 — 시험은 withWeaponInt), 강화는 무기 마력에 들어 있음
        if (MagicWeapons.is(w) && StatRoles.isMagicBasic(w, j) && w.damage() > 0) return MagicWeapons.damage(w, Stats.get(s, StatRoles.magicStat())) / w.damage();
        return statMultiplier(s, w, j) * (1 + Enhance.enhanceBonus(enhance));
    }

    /** 2026-12-23 스탯 s 에 무기 w (강화 enh) 의 마력을 더한 것 (완드 · 홀이 아니면 s 그대로 — 시험 · 장착 전 미리보기) */
    public static Map<String, Double> withWeaponInt(Map<String, Double> s, Weapon w, double enh) {
        int n = MagicWeapons.weaponInt(w, enh);
        if (n <= 0) return s;
        Map<String, Double> out = new java.util.LinkedHashMap<>(s);
        out.merge(StatRoles.magicStat(), (double) n, Double::sum);
        return out;
    }

    /** combat.js critChanceOf with the default cap (RUNE_STRIKE.critCap). */
    public static double critChanceOf(Weapon w, double add) {
        return critChanceOf(w, add, CRIT_CAP);
    }

    /**
     * 2026-12-05 스탯 역할 (StatRoles): 평타 치명타 확률 = 무기 (0) + add + 민첩 치명 (스탯 s), 마법 평타 (직업 없이 완드 · 홀 · 마검) 는 0. 규칙이 없으면 예전 그대로
     */
    public static double critChanceOf(Weapon w, Map<String, Double> s, double add) {
        return critChanceOf(w, s, add, null);
    }

    /** 2026-12-05 직업 j 의 평타 (StatRoles 2판 — 마력 계수면 마법: 0) */
    public static double critChanceOf(Weapon w, Map<String, Double> s, double add, Jobs.Job j) {
        if (!StatRoles.enabled()) return critChanceOf(w, add);
        if (StatRoles.isMagicBasic(w, j)) return 0;
        return critChanceOf(w, add + StatRoles.critOf(s));
    }

    /** 2026-12-05 스탯 역할 3판: 평타 치명타 배율 = 무기 배율 + add (스탯 트리 · 장비 치명 피해) + 민첩 치명타 피해 (스탯 s) */
    public static double critMultOf(Weapon w, Map<String, Double> s, double add) {
        return w.critMult() + add + StatRoles.critDmgOf(s);
    }

    /** 치명타 확률 상한 (RUNE_STRIKE.critCap — 평타 · 직업 스킬 · 룬 같음) */
    public static double critCap() {
        return CRIT_CAP;
    }

    /**
     * 2026-12-04 직업 스킬 · 룬 · 공용 스킬의 치명 (사용자 "치명 전부 스킬·룬에도" — 무기 기본 치명 · 스탯 트리 · 아티팩트 · 갑옷 모두): 한 번의 피해 배율
     * = (치명이면 m, 아니면 1) ÷ 바탕 기대 배율. 바탕 = 든 무기 + 스탯 트리 (확률 cBase · 배율 mBase — 아티팩트 · 갑옷 빼고): 직업마다 다시 맞춤
     * (사용자 "직업 스킬 · 룬 세기를 직업마다 다시 맞춤") — 갑옷 · 아티팩트 없이는 평균이 예전 그대로 (치명이 잦은 단검 · 활은 한 방이 작고 자주 터짐),
     * 갑옷 · 아티팩트의 치명 · 치명 피해만큼 평균이 오름 ({@link #skillCritExpected}).
     */
    public static double skillCritMult(boolean crit, double cBase, double mBase, double m) {
        return (crit ? m : 1) / critExpect(cBase, mBase);
    }

    /** 직업 스킬 · 룬 피해의 평균 배율 (확률 c · 배율 m ÷ 바탕) — 갑옷 · 아티팩트 치명이 없으면 1 */
    public static double skillCritExpected(double cBase, double mBase, double c, double m) {
        return critExpect(c, m) / critExpect(cBase, mBase);
    }

    /** 치명 기대 배율 1 + 확률 × (배율 − 1) (확률은 0 ~ 상한) */
    public static double critExpect(double c, double m) {
        return 1 + Math.max(0, Math.min(CRIT_CAP, c)) * Math.max(0, m - 1);
    }

    /**
     * combat.js critChanceOf: weapon crit chance plus {@code add} (sum of the crit hooks, each ≥ 0);
     * with a bonus it is capped at {@code cap}, or at the weapon's own chance if that is higher.
     */
    public static double critChanceOf(Weapon w, double add, double cap) {
        return add > 0 ? Math.min(Math.max(cap, w.critChance()), w.critChance() + add) : w.critChance();
    }

    /** combat.js reqText without a player: all requirements. */
    public static String reqText(Weapon w) {
        return reqTextFor(w, null, Map.of());
    }

    /**
     * combat.js reqText: the warning when a weapon cannot be used (level first, since stats come with
     * levels). {@code reqLevel} = stats.js reqLevelOf, {@code baseStats} = spent stats.
     */
    public static String reqText(Weapon w, double reqLevel, Map<String, Double> baseStats) {
        return reqTextFor(w, reqLevel, baseStats);
    }

    private static String reqTextFor(Weapon w, Double reqLevel, Map<String, Double> baseStats) {
        List<Weapons.Lack> lack = reqLevel == null ? List.of() : Weapons.weaponLack(w, reqLevel, baseStats);
        boolean lvLack = lack.stream().anyMatch(Weapons.Lack::isLevel);
        boolean statLack = reqLevel == null || lack.stream().anyMatch(x -> !x.isLevel());
        String reqs = Weapons.reqsText(w.reqs(), false, "§c · ");
        if (!lvLack) return "§c요구 스탯 부족: " + reqs + "§c 필요 §7(스탯 책)";
        String now = "§7(최고 레벨 " + Js.str(reqLevel) + ")";
        if (!statLack) return "§c레벨 " + w.level() + "부터 쓸 수 있는 무기 " + now;
        return "§c레벨 " + w.level() + " · " + reqs + "§c 필요 " + now;
    }
}
