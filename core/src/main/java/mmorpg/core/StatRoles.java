package mmorpg.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 2026-12-05 스탯 역할 시험 (자바 전용 규칙 rules_more STAT_ROLES — 대조 시험의 애드온 규칙에는 없어 그때는 예전 그대로).
 * 사용자 "무기에 치명타 확률을 없앨거여서 그만큼의 치명타를 다른곳에서 채워야해서 민첩에 줄까" · "공격력을 총 2개로 나눌생각임 공격력과 마력 스탯으로 나눠서 서로 다른 스킬
 * 쓰게" · "마력은 치명타 딜이 안들어가게 설계할거임 대신 그만큼 깡공은 쎄게" → 고른 것: "민첩은 그냥 치명타만 올려줌 공격력은 힘 스탯에서 챙기라고 할거임 초반에 빨리 차는
 * 곡선" · "룬도 물리·마법을 따름".
 * <ul>
 *   <li>무기의 치명타 확률 0 (배율은 그대로). 확률 = 민첩 critMax × 민첩 ÷ (민첩 + critHalf) + 스탯 트리 · 장비 — 물리만</li>
 *   <li>물리 (힘 = 공격력): 물리 무기 평타 · 물리 직업 (마력이 첫 스탯이 아닌 1차 계열) 의 스킬 · 물리 룬 (힘 · 민첩 · 체력 계열) · 힘 · 민첩 · 체력 나무 공용 스킬.
 *       위력 1 + 힘 × perPoint, 치명타 있음</li>
 *   <li>마법 (마력): 마법 무기 (magicWeapons) 평타 · 마력 직업 (매지션 · 사제 · 마검사 계열) 의 스킬 · 마법 룬 (마력 계열) · 마력 나무 공용 스킬. 위력 1 + 마력 ×
 *       perPoint, 치명타 없음 · 피해 × magicMult (물리의 평균 치명 몫만큼 깡공이 셈)</li>
 *   <li>체력 요구 (방패 · 도끼 · 망치 · 홀): 요구한 체력만큼 그 무기의 피해 스탯 (물리 무기 = 힘, 마법 무기 = 마력) 에도 셈 (vitCounts — 체력은 최대 체력만 주므로
 *       탱커 · 힐러가 요구 때문에 딜을 잃지 않게)</li>
 *   <li>요구 스탯 (req): 단검 · 활 · 낫 = 민첩 ½ + 힘 ½ (민첩이 공격력을 주지 않으므로 — 사용자 "공격력은 힘 스탯에서 챙기라고")</li>
 *   <li>민첩의 공격 속도 (ATTACK_SPEED) 는 그대로, 민첩이 무기 공격력에 더하던 몫 (요구 민첩 · 상한을 넘은 민첩) 은 없음</li>
 * </ul>
 */
public final class StatRoles {
    private StatRoles() {}

    private static Obj cfg() {
        return Rules.get().root().objOrNull("STAT_ROLES");
    }

    /** 규칙이 있는지 (애드온 그대로의 대조 시험에서는 없음) */
    public static boolean enabled() {
        return cfg() != null;
    }

    /** 물리 피해 스탯 (힘) */
    public static String physStat() {
        Obj c = cfg();
        return c == null ? "str" : c.strOr("phys", "str");
    }

    /** 마법 피해 스탯 (마력) */
    public static String magicStat() {
        Obj c = cfg();
        return c == null ? "int" : c.strOr("magic", "int");
    }

    /** 치명타 스탯 (민첩) */
    public static String critStat() {
        Obj c = cfg();
        return c == null ? "dex" : c.strOr("crit", "dex");
    }

    /** 피해 스탯 1포인트당 위력 (평타는 무기 종류의 perPoint 가 있으면 그것 — 방패 · 망치) */
    public static double perPoint() {
        Obj c = cfg();
        return c == null ? 0.02 : c.numOr("perPoint", 0.02);
    }

    /** 마법 피해 배율 (치명타 대신) */
    public static double magicMult() {
        Obj c = cfg();
        return c == null ? 1 : c.numOr("magicMult", 1);
    }

    /** 민첩 치명타의 끝 값 (0 ~ 1) */
    public static double critMax() {
        Obj c = cfg();
        return c == null ? 0 : c.numOr("critMax", 0.55);
    }

    /** 민첩 치명타가 끝 값의 절반이 되는 민첩 */
    public static double critHalf() {
        Obj c = cfg();
        return c == null ? 30 : c.numOr("critHalf", 30);
    }

    /** 민첩 dex 의 치명타 확률 (0 ~ critMax — 규칙이 없으면 0) */
    public static double critOfDex(double dex) {
        if (!enabled() || !(dex > 0)) return 0;
        return critMax() * dex / (dex + critHalf());
    }

    /** 스탯 s 의 민첩 치명타 확률 */
    public static double critOf(Map<String, Double> s) {
        return critOfDex(Stats.get(s, critStat()));
    }

    /** 마법 무기 종류인지 (완드 · 홀 · 마검) */
    public static boolean isMagicType(String type) {
        Obj c = cfg();
        if (c == null || type == null || !c.has("magicWeapons")) return false;
        for (Object o : c.list("magicWeapons")) if (type.equals(String.valueOf(o))) return true;
        return false;
    }

    public static boolean isMagicWeapon(Weapon w) {
        return w != null && isMagicType(w.type());
    }

    /** 마법 스탯 (룬 계열 · 공용 스킬 나무의 스탯) 인지 */
    public static boolean isMagicStat(String stat) {
        return enabled() && magicStat().equals(stat);
    }

    /** 마법 룬 (계열의 스탯이 마력) 인지 */
    public static boolean isMagicFamily(String family) {
        return isMagicStat(Runes.familyStat(family));
    }

    /** 마력 직업 (1차 계열의 첫 스탯이 마력 — 매지션 · 사제 · 마검사 계열) 인지 */
    public static boolean isMagicJob(Jobs.Job j) {
        if (!enabled() || j == null) return false;
        Jobs.Job b = j.advanced() ? Jobs.job(j.base()) : j;
        if (b == null || b.stats().isEmpty()) return false;
        return magicStat().equals(b.stats().get(0));
    }

    /** 요구 스탯 비율을 바꾼 무기 종류 (없으면 null — TYPES 그대로) */
    public static List<Map.Entry<String, Double>> reqMults(String type) {
        Obj c = cfg();
        Obj req = c == null ? null : c.objOrNull("req");
        Obj t = req == null || type == null ? null : req.objOrNull(type);
        if (t == null) return null;
        List<Map.Entry<String, Double>> out = new ArrayList<>();
        for (String k : t.keys()) out.add(Map.entry(k, t.num(k)));
        return out;
    }

    /** 요구 체력을 피해 스탯에 세는지 */
    public static boolean vitCounts() {
        Obj c = cfg();
        return c != null && c.truthy("vitCounts");
    }

    /** 무기 w 의 요구 체력 가운데 피해 스탯에 세는 몫 (min(체력, 요구) — 없으면 0) */
    public static double vitCounted(Map<String, Double> s, Weapon w) {
        if (!vitCounts() || w == null || w.reqs() == null) return 0;
        double v = 0;
        for (Weapons.Req r : w.reqs()) if (r.stat().equals("vit")) v += Math.min(Math.max(0, Stats.get(s, "vit")), r.value());
        return v;
    }

    /** 물리 (false) · 마법 (true) 피해 스탯 = 힘 · 마력 (+ 든 무기가 같은 갈래면 요구 체력 몫) */
    public static double damageStat(Map<String, Double> s, Weapon w, boolean magic) {
        double v = Stats.get(s, magic ? magicStat() : physStat());
        if (w != null && isMagicWeapon(w) == magic) v += vitCounted(s, w);
        return v;
    }

    /** 위력 배율 1 + 피해 스탯 × per */
    public static double power(Map<String, Double> s, Weapon w, boolean magic, double per) {
        return 1 + damageStat(s, w, magic) * per;
    }

    /** 무기 평타의 피해 스탯 (힘 · 마력) 1포인트당 공격력 (STAT_INFO perPoint — 2%) */
    public static double weaponPer(Weapon w) {
        return Stats.damagePerPoint(isMagicWeapon(w) ? magicStat() : physStat());
    }

    /**
     * 무기 평타의 요구 체력 1포인트당 공격력 = 예전 평타의 체력 계수 그대로 (주 스탯이 체력이면 그 perPoint — 방패 · 망치 0.5%, 덧 스탯이면 bonus.vit — 도끼 · 홀 0.5%)
     */
    public static double vitRate(Weapon w) {
        Obj t = w == null ? null : w.typeDef();
        if (t == null) return 0;
        double r = 0;
        if ("vit".equals(t.strOr("stat", ""))) r += t.numOr("perPoint", Stats.damagePerPoint("vit"));
        Obj b = t.objOrNull("bonus");
        if (b != null) r += b.numOr("vit", 0);
        return r;
    }

    /** 무기 평타의 스탯 몫 Σ (무기 공격력 배율 = 1 + 이 값): 피해 스탯 × 2% + 요구 체력 몫 × 그 무기의 체력 계수 */
    public static double weaponSum(Map<String, Double> s, Weapon w) {
        if (w == null) return 0;
        String st = isMagicWeapon(w) ? magicStat() : physStat();
        return Stats.get(s, st) * weaponPer(w) + vitCounted(s, w) * vitRate(w);
    }

    /** 피해 스탯 글 ("힘 70" · "마력 125") */
    public static String statLabel(Map<String, Double> s, Weapon w, boolean magic) {
        String k = magic ? magicStat() : physStat();
        return Stats.info(k).str("name") + " " + Js.str(Math.round(damageStat(s, w, magic) * 10) / 10.0);
    }
}
