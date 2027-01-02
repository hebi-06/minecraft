package mmorpg.core;

import java.util.List;

/**
 * Weapon enhancement: config.js {@code enhanceBonus}, {@code enhanceCost} and weapons.js {@code enhanceOf}.
 *
 * <p>2027-01-02 no upper limit (user: "강화의 제한선을 안둘래 대신 강화가 높아질수록 실패 확률도 높아짐 성공 확률은 희박해지고"): +1 … +10 come from the table (rules.json ENHANCE), every step after that
 * is computed from rules_more ENHANCE_AFTER (success = the last table rate × rateMul per step, never below rateMin). Pure rules (no ENHANCE_AFTER) stop at +10.
 */
public final class Enhance {
    private Enhance() {}

    private static final Obj ENHANCE = Rules.get().obj("ENHANCE");
    private static final List<Double> BONUS = ENHANCE.numbersOrNull("bonus");

    /** Last level of the table (ENHANCE.max = 10 — the highest level of the original rules). */
    public static final double MAX = ENHANCE.num("max");
    private static final Obj AFTER = Rules.get().root().objOrNull("ENHANCE_AFTER");
    /** Highest level that can be stored (999 — in practice no limit; 10 in the pure rules). */
    public static final int CAP = AFTER == null ? (int) MAX : (int) AFTER.numOr("cap", 999);

    /** No upper limit (rules_more ENHANCE_AFTER) */
    public static boolean endless() {
        return AFTER != null;
    }

    /** Success rate {@code over} steps after the last table step: last × mul^over, three decimals, at least min (shared with the armor) */
    public static double rateAfter(double last, int over, double mul, double min) {
        return Math.max(min, Math.round(last * Math.pow(mul, Math.max(0, over)) * 1000) / 1000.0);
    }

    /**
     * Cost of one attempt: success {@code rate}, materials after the grade multiplier (rounded up), and
     * whether a failure drops one level ({@code down}, unless a guard scroll is used).
     */
    public record Cost(double rate, double stone, double bright, boolean down) {}

    /** config.js enhanceBonus: weapon damage increase of level n (+10 = 0.52, then ENHANCE_AFTER.bonus per level), n floored and clamped to 0 … {@link #CAP}. */
    public static double enhanceBonus(double n) {
        return bonus(BONUS, n, AFTER == null ? 0 : AFTER.num("bonus"));
    }

    /** Table value, and after its end {@code step} per level (two decimals) */
    private static double bonus(List<Double> table, double n, double step) {
        int i = (int) Math.max(0, Math.min(CAP, Math.floor(Double.isNaN(n) ? 0 : n)));
        int last = table.size() - 1;
        if (i <= last) return table.get(i);
        return Math.round((table.get(last) + step * (i - last)) * 100) / 100.0;
    }

    /** config.js enhanceCost: the cost to go from n to n + 1, or null when there is no such step. */
    public static Cost enhanceCost(double n, String gradeId) {
        Obj s = ENHANCE.obj("steps").objOrNull(Js.str(n + 1));
        double k = ENHANCE.obj("gradeCost").numOr(gradeId, 1);
        if (s == null) {
            if (AFTER == null || !(n >= MAX) || n >= CAP || n != Math.rint(n)) return null;
            Obj last = ENHANCE.obj("steps").obj(Js.str(MAX));
            int over = (int) (n + 1 - MAX);
            return new Cost(rateAfter(last.num("rate"), over, AFTER.num("rateMul"), AFTER.num("rateMin")), Math.ceil((last.num("stone") + AFTER.num("stone") * over) * k - 1e-9),
                    Math.ceil(Math.ceil(last.num("bright") + AFTER.num("bright") * over) * k - 1e-9), n + 1 >= ENHANCE.num("downFrom"));
        }
        return new Cost(s.num("rate"), Math.ceil(s.num("stone") * k - 1e-9), Math.ceil(s.num("bright") * k - 1e-9), n + 1 >= ENHANCE.num("downFrom"));
    }

    // ------------------------------------------------------------------ 0.43.0 장신구 · 아티팩트 강화 (rules_more ENHANCE_GEAR — 자바 전용)

    private static final Obj GEAR = Rules.get().root().objOrNull("ENHANCE_GEAR");
    private static final List<Double> GEAR_BONUS = GEAR == null ? List.of() : GEAR.numbersOrNull("bonus");

    /** 장신구 · 아티팩트 강화를 쓰는지 (순수 규칙에는 없음) */
    public static boolean gearEnabled() {
        return GEAR != null && !GEAR_BONUS.isEmpty();
    }

    /** 장신구 옵션 · 아티팩트 스탯 줄의 강화 배율 몫 (단계 n — +10 = 0.5, 그 뒤 단계마다 ENHANCE_AFTER.gear): 값 × (1 + gearBonus) */
    public static double gearBonus(double n) {
        return GEAR_BONUS.isEmpty() ? 0 : bonus(GEAR_BONUS, n, AFTER == null ? 0 : AFTER.num("gear"));
    }

    /** 장신구 · 아티팩트 강화 한 번 (n → n + 1): 무기와 같은 확률 · 하락, 재료 × ENHANCE_GEAR.costScale (올림). 없는 단계면 null */
    public static Cost gearCost(double n, String gradeId) {
        Cost c = enhanceCost(n, gradeId);
        if (c == null) return null;
        double k = GEAR == null ? 1 : GEAR.numOr("costScale", 1);
        if (k == 1) return c;
        return new Cost(c.rate(), Math.ceil(c.stone() * k - 1e-9), Math.ceil(c.bright() * k - 1e-9), c.down());
    }

    /**
     * weapons.js enhanceOf, given the item's stored "rpg:enhance" value: a positive number floored and
     * capped at {@link #CAP} (10 in the pure rules), anything else 0.
     */
    public static double enhanceOf(Object stored) {
        if (stored instanceof Number num && num.doubleValue() > 0) return Math.min(CAP, Math.floor(num.doubleValue()));
        return 0;
    }
}
