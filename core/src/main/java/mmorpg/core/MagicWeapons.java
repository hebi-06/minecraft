package mmorpg.core;

import java.util.List;

/**
 * 2026-12-23 완드 · 홀 = 마력 +N (사용자 "완드에 공격력 말고 마력 깡스탯으로 바꾸자 홀도 똑같이 하고" · 카드 "마력 스탯에 더함"). 규칙 MAGIC_WEAPON (자바 전용 rules_more —
 * 대조 시험의 애드온 규칙에는 없어 그때는 예전 그대로).
 * <ul>
 * <li>완드 · 홀의 주 능력치는 공격력 대신 마력 +N ({@link #weaponInt}) — 장착하면 스탯 창의 마력 보너스에 들어감 (요구 스탯 · 직업 스킬 위력에는 안 셈: 검 공격력이 스킬에
 *     안 들어가는 것과 같게)</li>
 * <li>마법 평타 피해 = 마력 (찍은 것 + 갑옷 + 무기 마력) × 마력 1 의 피해 ({@link #perPoint} = 그 무기 레벨의 일반 무기 공격력 × 1포인트당 % — 완드 2% · 홀 1.5%)</li>
 * <li>N = (무기 공격력 ÷ 그 레벨 일반 무기 공격력) × (1/p + 기준 마력) − 기준 마력 (기준 마력 = 무기 레벨 × refPerLevel): 기준 마력을 찍은 사람에게는 예전 피해
 *     (무기 공격력 × (1 + 마력 × p)) 와 같음 — 등급 · 강화 · 깡공 컨셉이 N 에 들어감 (레바테인 60렙 완드 +0 = 마력 +222 · +10 = +432)</li>
 * </ul>
 */
public final class MagicWeapons {
    private MagicWeapons() {}

    private static final Obj CFG = Rules.get().root().objOrNull("MAGIC_WEAPON");
    private static final List<String> TYPES = CFG == null ? List.of() : CFG.list("types").stream().map(String::valueOf).toList();
    private static final Obj LEVEL_DAMAGE = Rules.get().obj("LEVEL_DAMAGE");

    /** 규칙이 있는지 */
    public static boolean enabled() {
        return CFG != null && StatRoles.enabled();
    }

    /** 완드 · 홀인지 (주 능력치가 마력) */
    public static boolean is(Weapon w) {
        return w != null && enabled() && TYPES.contains(w.type());
    }

    /** 종류가 완드 · 홀인지 */
    public static boolean isType(String type) {
        return type != null && enabled() && TYPES.contains(type);
    }

    /** 1포인트당 % (완드 2% · 홀 1.5% — 평타 스탯 1포인트의 공격력 몫) */
    static double per(Weapon w) {
        return StatRoles.basicPer(w, StatRoles.magicStat());
    }

    /** 그 레벨 · 종류의 일반 무기 공격력 (강화 · 깡공 없이) */
    static double commonAttack(Weapon w) {
        String lv = Js.str(w.level());
        double d = LEVEL_DAMAGE.has(lv) ? LEVEL_DAMAGE.num(lv) : Runes.runeLevelBaseRaw(w.level());
        double t = StatRoles.typeDamage(w.type(), w.typeDef() == null ? 1 : w.typeDef().numOr("damage", 1));
        return d * t * LevelScale.of(w.level()); // 2026-12-24 레벨 계수 (무기 레벨 — 공격력과 같게: 무기 마력 N 은 그대로)
    }

    /** 마력 1 의 마법 평타 피해 (스탯 트리 · 공격력 % · 성장 곡선 전) */
    public static double perPoint(Weapon w) {
        return is(w) ? commonAttack(w) * per(w) : 0;
    }

    /** 기준 마력 (무기 레벨 × refPerLevel) */
    static double reference(Weapon w) {
        return w.level() * CFG.numOr("refPerLevel", 3);
    }

    /** 무기 마력 N (강화 enh — 정수, 0 이상). 완드 · 홀이 아니면 0 */
    public static int weaponInt(Weapon w, double enh) {
        if (!is(w)) return 0;
        double p = per(w);
        double base = commonAttack(w);
        if (!(p > 0) || !(base > 0)) return 0;
        double ratio = w.damage() * (1 + Enhance.enhanceBonus(enh)) / base;
        double ref = reference(w);
        return (int) Math.max(0, Math.round(ratio * (1 / p + ref) - ref));
    }

    /** 마법 평타 피해 (스탯 트리 · 공격력 % 전) = 마력 합 × perPoint — intTotal = 찍은 것 + 갑옷 + 무기 마력 */
    public static double damage(Weapon w, double intTotal) {
        return Math.max(0, intTotal) * perPoint(w);
    }
}
