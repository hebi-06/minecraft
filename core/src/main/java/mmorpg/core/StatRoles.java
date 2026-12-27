package mmorpg.core;

import java.util.Map;

/**
 * 스탯 역할 (자바 전용 규칙 rules_more STAT_ROLES — 대조 시험의 애드온 규칙에는 없어 그때는 예전 그대로).
 *
 * <p>1판 (2026-12-05 오전): 사용자 "무기에 치명트 확률을 없앨거여서 그만큼의 치명타를 다른곳에서 채워야해서 민첩에 줄까" · "공격력을 총 2개로 나눌생각임 공격력과 마력
 * 스탯으로 나눠서 서로 다른 스킬 쓰게" · "마력은 치명타 딜이 안들어가게 설계할거임 대신 그만큼 깡공은 쎄게" → "민첩은 그냥 치명타만 올려줌 … 초반에 빨리 차는 곡선".
 *
 * <p>2판 (2026-12-05 오후): 사용자 "무기에 요구스탯을 없앨거임 본인이 찍고 싶은 스텟 찍을수 있게 할거고 탱커나 힐러, 메지션 같은 애들한테만 체력 계수, 마력 계수 줄거고 이것도
 * 나중에 직업 반전되면 체력 계수 쓰다가 반전되면 공격력 계수 쓰게 하기 이런식으로 바꿀거임, 민첩급으로 다 내리자" · "룬 스킬에 마력계수 공격력 계수 다시 삭제하고 레벨비례
 * 데미지로 수정해".
 *
 * <p>3판 (2026-12-05 저녁): 사용자 "치명타 피해 비율도 검과 도끼 단검 활 다 같게 만들고 민첩을 찍으면 치명타 피해를 늘려주게 하자".
 *
 * <p>4판 (2026-12-05 밤): 사용자 "치명타를 후반 지향 스탯으로 바꾸자 그리고 모든 무기의 피해를 비슷하게 할거거든? 근접 애들만 그거 패치하고 더 지켜보자".
 * <ul>
 *   <li>무기 요구 스탯 없음 (CONFIG.REQUIREMENT_ENABLED false) · 치명타 확률 0 · 치명타 배율은 모든 무기가 같음 (critMult — 칼과 같은 1.5 + 등급마다 0.05)</li>
 *   <li>민첩 = 치명타 확률 (4판: 1당 critPer · 최대 critMax) + 치명타 피해 (1당 critDmgPer — 배율에 더함) · 공속 (물리만)</li>
 *   <li>4판: 근접 딜러 무기 (단검 · 도끼 · 창 · 낫) 의 피해 계수 = 칼과 같은 1.25 (typeDamage — 방패 · 홀 · 활 · 완드는 그대로)</li>
 *   <li>5판: 직업 줄의 성장 곡선 (growth — 레벨에 따른 나가는 피해 배율: 매지션 · 궁수 후반 지향, 전사 초반 지향). 6판 (2026-12-18): 전사 줄 0.97 → 0.95 (검사와 같은
 *       세기 — 말 없음) · 2차 직업 id 의 표 (워록 · 다크 나이트 — 체력이 가득할 때 또래와 같고 피를 낼수록 위)</li>
 *   <li>직업 계수 스탯 (coef): 탱커 = 체력, 힐러 · 마법 = 마력, 나머지 (반전 2차의 딜러 포함) = 힘. 직업 위력 = 레벨 기본값 × (1 + 계수 스탯 × rate)</li>
 *   <li>마력 계수 = 마법: 치명타 없음 · × magicMult, 마력 %. 힘 · 체력 계수 = 물리: 치명타 (민첩 + 스탯 트리 · 장비), 공격력 %</li>
 *   <li>평타: 직업 무기면 직업 계수 스탯, 아니면 무기 종류의 스탯 (weaponStat — 없으면 힘). 1포인트당 = basicPer 표 (홀 1.5%) → 무기 종류의 perPoint (방패 ·
 *       망치 0.5%) → rate</li>
 *   <li>직업 스킬 치명: 바탕 = 스탯 트리만 (찍은 민첩의 확률 · 피해만큼 평균이 오름). 룬 · 공용 스킬 (runeLevel): 위력 = 레벨 기본값 × (1 + 그 레벨의 스탯 포인트 ×
 *       RUNE.perPoint) — 스탯과 상관없음, 치명은 스탯 (민첩 확률 · 피해 + 트리) 바탕으로 나눠 장비 치명만 평균을 올림</li>
 *   <li>민첩의 공격 속도 (ATTACK_SPEED) 는 그대로, 민첩이 무기 공격력에 더하던 몫은 없음</li>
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

    /** 물리 기본 스탯 (힘 — 직업이 없거나 표에 없는 직업 · 무기) */
    public static String physStat() {
        Obj c = cfg();
        return c == null ? "str" : c.strOr("phys", "str");
    }

    /** 마법 스탯 (마력) */
    public static String magicStat() {
        Obj c = cfg();
        return c == null ? "int" : c.strOr("magic", "int");
    }

    /** 치명타 스탯 (민첩) */
    public static String critStat() {
        Obj c = cfg();
        return c == null ? "dex" : c.strOr("crit", "dex");
    }

    /** 계수 스탯 1포인트당 위력 (rate — 힘 · 체력 1.5%, 마력 2%) */
    public static double rate(String stat) {
        Obj c = cfg();
        Obj r = c == null ? null : c.objOrNull("rate");
        if (r != null && stat != null && r.has(stat)) return r.num(stat);
        return Stats.damagePerPoint(stat);
    }

    /** 마법 피해 배율 (치명타 대신 — 2판 1.0: 마력 계수가 힘 · 체력보다 높음) */
    public static double magicMult() {
        Obj c = cfg();
        return c == null ? 1 : c.numOr("magicMult", 1);
    }

    /** 민첩 치명타 확률의 상한 (0 ~ 1) */
    public static double critMax() {
        Obj c = cfg();
        return c == null ? 0 : c.numOr("critMax", 0.6);
    }

    /** 민첩 1포인트당 치명타 확률 (4판 — 곧은 선: 후반 지향) */
    public static double critPer() {
        Obj c = cfg();
        return c == null ? 0 : c.numOr("critPer", 0.005);
    }

    /**
     * 민첩 dex 의 치명타 확률 = min(critMax, 민첩 × critPer) — 규칙이 없으면 0. 4판 (사용자 "치명타를 후반 지향 스탯으로 바꾸자"): 곧은 선 (예전 1 ~ 3판은 처음에 빨리
     * 차는 곡선 critMax × 민첩 ÷ (민첩 + 30)) — 치명 피해도 1당 오르니 기대 피해는 민첩을 많이 찍을수록 더 크게 오름
     */
    public static double critOfDex(double dex) {
        if (!enabled() || !(dex > 0)) return 0;
        return Math.min(critMax(), critPer() * dex);
    }

    /** 스탯 s 의 민첩 치명타 확률 */
    public static double critOf(Map<String, Double> s) {
        return critOfDex(Stats.get(s, critStat()));
    }

    /** 민첩 1포인트당 치명타 피해 (치명타 배율에 더함 — 4판 0.01: 민첩 40 → +0.4) */
    public static double critDmgPer() {
        Obj c = cfg();
        return c == null ? 0 : c.numOr("critDmgPer", 0);
    }

    /** 민첩 dex 의 치명타 피해 (치명타 배율에 더할 값 — 규칙이 없으면 0) */
    public static double critDmgOfDex(double dex) {
        if (!enabled() || !(dex > 0)) return 0;
        return critDmgPer() * dex;
    }

    /** 스탯 s 의 민첩 치명타 피해 (치명타 배율에 더할 값) */
    public static double critDmgOf(Map<String, Double> s) {
        return critDmgOfDex(Stats.get(s, critStat()));
    }

    /**
     * 무기 종류의 피해 계수 (4판 — 사용자 "모든 무기의 피해를 비슷하게 할거거든? 근접 애들만 그거 패치하고 더 지켜보자"): typeDamage 표에 있으면 그 값 (근접 딜러 무기 =
     * 칼과 같은 1.25), 없으면 무기 종류의 damage
     */
    public static double typeDamage(String type, double own) {
        Obj c = cfg();
        Obj t = c == null ? null : c.objOrNull("typeDamage");
        return t != null && type != null && t.has(type) ? t.num(type) : own;
    }

    /**
     * 무기의 치명타 배율 (3판 — 사용자 "치명타 피해 비율도 검과 도끼 단검 활 다 같게"): 모든 무기 종류가 같음 — critMult.base + 등급 번호 × critMult.perGrade (칼과 같은
     * 1.5 ~ 1.7). 규칙에 critMult 가 없으면 NaN (무기 종류의 배율 그대로)
     */
    public static double weaponCritMult(int gradeIndex) {
        Obj c = cfg();
        Obj m = c == null ? null : c.objOrNull("critMult");
        if (m == null) return Double.NaN;
        return m.numOr("base", 1.5) + Math.max(0, gradeIndex) * m.numOr("perGrade", 0);
    }

    /** 마법 스탯인지 (룬 계열 · 공용 스킬 나무의 스탯 — 방어 무시 피해 종류만, 2판부터 위력 · 치명은 레벨 · 직업을 따름) */
    public static boolean isMagicStat(String stat) {
        return enabled() && magicStat().equals(stat);
    }

    /** 직업의 계수 스탯 (coef 표 — 2차는 제 id 로: 반전 2차가 표에 없으면 힘). 직업이 없으면 null */
    public static String coefStat(Jobs.Job j) {
        if (j == null) return null;
        Obj c = cfg();
        Obj t = c == null ? null : c.objOrNull("coef");
        if (t != null) {
            for (String stat : t.keys()) {
                for (Object o : t.list(stat)) if (j.id().equals(String.valueOf(o))) return stat;
            }
        }
        return physStat();
    }

    /** 마력 계수 직업 (마법 — 매지션 · 사제 · 마검사 계열 · 세인트 …) 인지 */
    public static boolean isMagicJob(Jobs.Job j) {
        return enabled() && j != null && magicStat().equals(coefStat(j));
    }

    /** 무기 종류의 스탯 (weaponStat — 직업 무기가 아닐 때 평타: 완드 · 홀 · 마검 마력, 방패 · 망치 체력, 나머지 힘) */
    public static String weaponStat(String type) {
        Obj c = cfg();
        Obj t = c == null ? null : c.objOrNull("weaponStat");
        String s = t == null || type == null ? null : t.strOrNull(type);
        return s != null ? s : physStat();
    }

    /** 마법 무기 종류인지 (무기 종류의 스탯이 마력 — 직업 없이 들었을 때) */
    public static boolean isMagicType(String type) {
        return enabled() && magicStat().equals(weaponStat(type));
    }

    /**
     * 직업 줄의 성장 곡선 (growth — 5판, 사용자 "메지션도 후반 지향으로 바꾸고 싶은데 전사는 왜케 쎄냐 전사는 현제 궁수정도로 맞추고 궁수도 후반지향으로 후반에
     * 0.96정당도만 올릴까?"): 레벨 lv 의 나가는 피해 배율 (평타 · 직업 스킬 · 룬 · 공용 스킬 — 회복은 아님). 표는 1차 직업 id → {레벨: 배율}, 2차 직업은 1차의 표.
     * 기준 레벨 사이는 곧은 선, 밖은 끝 값. 표에 없으면 1. 2026-12-18 6판: 2차 직업 id 의 표가 있으면 그것 (그 2차만 — 워록 · 다크 나이트: 1차 사제 · 수호기사 줄은 그대로)
     */
    public static double growth(Jobs.Job j, double lv) {
        return baseGrowth(j, lv) * levelFix(j, lv);
    }

    /** 성장 곡선 (growth 표만 — 1차 레벨대 맞춤 {@link #levelFix} 빼고). 말 ({@link #growthText}) · 예전 판의 값은 이것 */
    public static double baseGrowth(Jobs.Job j, double lv) {
        Obj c = cfg();
        Obj g = c == null || j == null ? null : c.objOrNull("growth");
        Obj a = g == null ? null : j.advanced() && g.objOrNull(j.id()) != null ? g.objOrNull(j.id()) : g.objOrNull(j.advanced() ? j.base() : j.id());
        return curve(a, lv);
    }

    /**
     * 2026-12-27 1차 직업 레벨대 맞춤 (levelFix — 사용자 "60레벨 기준으로 하면 안되지 초반에 쓰다가 버리는 애들인데 50레벨 되면 다 넘어가는데 다 비슷하게"): 1차 직업
     * id → {레벨: 배율} (성장 곡선에 곱함 · 2차 직업은 1 · 표 끝 50렙 = 1 이라 50렙부터는 그대로). 레벨 잼 (RpgJobBalanceProbe 10 · 20 · 30 · 40렙) 에서 1차 딜러
     * 여섯이 같게 · 사제 (힐러) 는 그 0.8
     */
    public static double levelFix(Jobs.Job j, double lv) {
        Obj c = cfg();
        Obj f = c == null || j == null || j.advanced() ? null : c.objOrNull("levelFix");
        return curve(f == null ? null : f.objOrNull(j.id()), lv);
    }

    /** 표 {레벨: 배율} 의 lv 값 — 기준 레벨 사이는 곧은 선, 밖은 끝 값. 표가 없으면 1 */
    private static double curve(Obj a, double lv) {
        if (a == null || a.keys().isEmpty()) return 1;
        java.util.TreeMap<Double, Double> pts = new java.util.TreeMap<>();
        for (String k : a.keys()) pts.put(Double.parseDouble(k), a.num(k));
        if (lv <= pts.firstKey()) return pts.firstEntry().getValue();
        if (lv >= pts.lastKey()) return pts.lastEntry().getValue();
        Map.Entry<Double, Double> lo = pts.floorEntry(lv), hi = pts.ceilingEntry(lv);
        if (hi.getKey().equals(lo.getKey())) return lo.getValue();
        return lo.getValue() + (hi.getValue() - lo.getValue()) * (lv - lo.getKey()) / (hi.getKey() - lo.getKey());
    }

    /**
     * 성장 곡선의 말 ("후반 지향" · "초반 지향" — 끝 레벨의 배율이 처음보다 5% 넘게 크거나 작으면, 없으면 null). 1차 줄의 표만 봄 — 2차 직업 id 의 표 (6판 워록 ·
     * 다크 나이트) 는 그 2차가 있는 50 ~ 60렙의 세기를 맞추는 값이라 말을 붙이지 않음
     */
    public static String growthText(Jobs.Job j) {
        Obj c = cfg();
        Obj g = c == null || j == null ? null : c.objOrNull("growth");
        if (g != null && j.advanced() && g.objOrNull(j.id()) != null) return null;
        Obj a = g == null ? null : g.objOrNull(j.advanced() ? j.base() : j.id());
        if (a == null || a.keys().isEmpty()) return null;
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (String k : a.keys()) {
            lo = Math.min(lo, Double.parseDouble(k));
            hi = Math.max(hi, Double.parseDouble(k));
        }
        double first = curve(a, lo), last = curve(a, hi);
        if (last > first * 1.05) return "후반 지향";
        if (last < first * 0.95) return "초반 지향";
        return null;
    }

    /** 숨기지 않은 직업 (1차 · 2차) 가운데 무기 종류 type 을 직업 무기로 쓰는 마법 (magic) 또는 물리 직업이 있는지 — 무기 설명의 치명타 줄 */
    public static boolean visibleJobUses(String type, boolean magic) {
        if (!enabled() || type == null) return false;
        for (Jobs.Job j : Jobs.all()) {
            if (Jobs.hidden(j.id())) continue;
            if (j.usesWeapon(type) && isMagicJob(j) == magic) return true;
            for (Jobs.Job a : Jobs.visibleAdvancedOf(j.id())) if (a.usesWeapon(type) && isMagicJob(a) == magic) return true;
        }
        return false;
    }

    /** 평타의 스탯: 직업 j 의 무기면 직업 계수 스탯, 아니면 무기 종류의 스탯 */
    public static String basicStat(Weapon w, Jobs.Job j) {
        if (j != null && w != null && j.usesWeapon(w.type())) return coefStat(j);
        return weaponStat(w == null ? null : w.type());
    }

    /** 평타가 마법 (치명타 없음 · × magicMult · 마력 %) 인지 */
    public static boolean isMagicBasic(Weapon w, Jobs.Job j) {
        return enabled() && w != null && magicStat().equals(basicStat(w, j));
    }

    /** 평타의 스탯 1포인트당 공격력 (typePer — 무기 w 의 종류) */
    public static double basicPer(Weapon w, String stat) {
        return typePer(w == null ? null : w.type(), w == null ? null : w.typeDef(), stat);
    }

    /**
     * 무기 종류의 평타 1포인트당 공격력: basicPer 표 (홀 1.5% — 사제 · 세인트의 평타가 요구 체력 없이 마력 · 민첩으로 예전보다 세지지 않게) → 무기 종류의 perPoint
     * (방패 · 망치 0.5%) → 계수 스탯의 rate. def = 무기 종류 정의 (없으면 null)
     */
    public static double typePer(String type, Obj def, String stat) {
        Obj c = cfg();
        Obj t = c == null ? null : c.objOrNull("basicPer");
        if (t != null && type != null && t.has(type)) return t.num(type);
        Double own = def == null ? null : def.numOrNull("perPoint");
        return own != null ? own : rate(stat);
    }

    /** 평타의 스탯 몫 (무기 공격력 배율 = 1 + 이 값) */
    public static double weaponSum(Map<String, Double> s, Weapon w, Jobs.Job j) {
        if (w == null) return 0;
        String st = basicStat(w, j);
        return Stats.get(s, st) * basicPer(w, st);
    }

    /** 직업 위력 배율 1 + 계수 스탯 × rate (직업이 없으면 힘) */
    public static double jobPower(Map<String, Double> s, Jobs.Job j) {
        String st = j == null ? physStat() : coefStat(j);
        return 1 + Stats.get(s, st) * rate(st);
    }

    /** 룬 · 공용 스킬이 레벨 비례인지 (사용자 "룬 스킬에 마력계수 공격력 계수 다시 삭제하고 레벨비례 데미지로") */
    public static boolean runeLevel() {
        Obj c = cfg();
        return c != null && c.truthy("runeLevel");
    }

    /** 최고 레벨 lv 의 스탯 포인트 (시작 + 레벨마다) — 룬 위력의 레벨 몫 */
    public static double levelPoints(double lv) {
        Obj cf = Rules.get().obj("CONFIG");
        return cf.numOr("START_POINTS", 5) + cf.numOr("POINTS_PER_LEVEL", 3) * Math.max(0, Double.isNaN(lv) ? 0 : lv);
    }

    /** 스탯 글 ("힘 70" · "마력 125") */
    public static String statLabel(Map<String, Double> s, String stat) {
        return Stats.info(stat).str("name") + " " + Js.str(Math.round(Stats.get(s, stat) * 10) / 10.0);
    }
}
