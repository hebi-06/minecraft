package mmorpg.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.DoubleSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Rune skills: config.js {@code runeId} and the pure parts of runes.js (item ids, power P = level
 * base × (1 + applied stat × RUNE.perPoint), damage totals, the draw, lore) and runesmith.js
 * {@code grindValue}. Stats are passed in as a map (runes.js reads them from the player:
 * getStatsCached, i.e. {@link Stats#effectiveStats}).
 */
public final class Runes {
    private Runes() {}

    private static final Rules R = Rules.get();
    private static final Obj RUNE = R.obj("RUNE");
    private static final Obj RUNES = R.obj("RUNES");
    private static final Obj FAMILIES = R.obj("RUNE_FAMILIES");
    private static final Obj RUNE_GRADES = R.obj("RUNE_GRADES");
    private static final Obj RUNE_STRIKE = R.obj("RUNE_STRIKE");
    private static final Obj RUNE_BODY = R.obj("RUNE_BODY");
    private static final Obj RUNE_COMBO = R.obj("RUNE_COMBO");
    private static final Obj RUNE_SPELLBLADE = R.obj("RUNE_SPELLBLADE");
    private static final Obj RUNE_SPIRITS = R.obj("RUNE_SPIRITS");
    private static final Obj RUNE_SMITH = R.obj("RUNE_SMITH");
    private static final Obj LEVEL_DAMAGE = R.obj("LEVEL_DAMAGE");
    private static final List<String> STAT_ORDER = R.strings("RUNE_STAT_ORDER");
    /**
     * LEVEL_DAMAGE levels, ascending ({@code Object.keys(LEVEL_DAMAGE).map(Number).sort((a, b) => a - b)}) — up to RUNE_BASE_MAX_LEVEL when the
     * rules have it (0.36.0: LEVEL_DAMAGE 45 ~ 60 is for transcend weapons raised past 40 only; the rune / job skill base stays the 40렙 value).
     */
    private static final double[] LEVEL_KEYS = LEVEL_DAMAGE.keys().stream().mapToDouble(Double::parseDouble)
            .filter(l -> l <= R.root().numOr("RUNE_BASE_MAX_LEVEL", Double.POSITIVE_INFINITY)).sorted().toArray();

    /** 데이터의 계열 순서 (RUNE_FAMILY_ORDER 그대로 — 숨긴 계열 포함) */
    public static final List<String> DATA_ORDER = R.strings("RUNE_FAMILY_ORDER");
    /**
     * 2026-11-14 숨긴 계열 (RUNE_HIDDEN — 사용자 "룬도 줄이자 … 나머지 다 없애고" · "둘 다 숨김"): 정의 · 코드 · 아이템은 그대로 (이미 가진 룬은 씀),
     * 뽑기 계열 · 한정 픽업 · 창작 탭에서만 빠짐. 대조 시험 (rules.json 만) 이면 빈 목록
     */
    public static final List<String> HIDDEN = R.root().has("RUNE_HIDDEN") ? R.strings("RUNE_HIDDEN") : List.of();
    /** RUNE_FAMILY_ORDER − RUNE_HIDDEN (the draw picks one of these with equal chance). */
    public static final List<String> FAMILY_ORDER = DATA_ORDER.stream().filter(f -> !HIDDEN.contains(f)).toList();
    /**
     * 0.16.0 (자바 전용): 한정 뽑기 전용 계열 (RUNE_LIMITED_ORDER — 초월 하나씩). 룬 뽑기권 · 고급 · 스탯 뽑기권의 계열 (FAMILY_ORDER) 에는 없고
     * 관리자가 한정 뽑기의 초월 픽업으로 고를 때만 나옴. 대조 시험 (rules.json 만 — 애드온 그대로) 이면 빈 목록
     */
    public static final List<String> LIMITED_ORDER = R.root().has("RUNE_LIMITED_ORDER") ? R.strings("RUNE_LIMITED_ORDER") : List.of();
    /** 모든 계열 (뽑기 계열 · 숨긴 계열 (데이터 순서) · 한정 계열) — 아이템 · 이름 풀이 · 명령어 · 정렬 */
    public static final List<String> ALL_FAMILIES = joined(joined(FAMILY_ORDER, hiddenDefined()), LIMITED_ORDER);

    /**
     * 숨긴 계열 중 정의가 있는 것 (2026-11-17 룬 재개발 — 옛 계열 9 는 RUNE_FAMILY_ORDER 에서 빠지고 RUNE_HIDDEN 에만 있음: 옛 아이템을 읽고 새 룬으로 바꾸려고 남김)
     */
    private static List<String> hiddenDefined() {
        List<String> out = new ArrayList<>();
        for (String f : DATA_ORDER) if (HIDDEN.contains(f)) out.add(f);
        for (String f : HIDDEN) if (!out.contains(f) && R.obj("RUNE_FAMILIES").has(f) && R.obj("RUNES").has(f)) out.add(f);
        return out;
    }
    /** 2026-11-14 게임에 나오는 계열 (뽑기 계열 다음에 한정 계열 — 숨긴 계열 빼고): 한정 픽업 · 창작 탭 · 영상 셈 */
    public static final List<String> ACTIVE_FAMILIES = joined(FAMILY_ORDER, LIMITED_ORDER);
    /** runes.js GRADE_ORDER. */
    public static final List<String> GRADE_ORDER = List.of("common", "rare", "noble", "hero", "transcend");

    /** runes.js RUNE_RE ({@code matches()} = JS {@code ^…$}) — 0.16.0 한정 계열도 */
    private static final Pattern RUNE_RE = Pattern.compile("rpg:rune_("
            + ALL_FAMILIES.stream().map(Pattern::quote).collect(Collectors.joining("|"))
            + ")_(common|rare|noble|hero|transcend)");

    private static List<String> joined(List<String> a, List<String> b) {
        List<String> out = new ArrayList<>(a);
        for (String x : b) if (!out.contains(x)) out.add(x);
        return List.copyOf(out);
    }

    /** 0.16.0: 한정 뽑기 전용 계열인지 (초월 하나 — 한정 뽑기의 초월 픽업으로만 나옴) */
    public static boolean limited(String family) {
        return LIMITED_ORDER.contains(family);
    }

    /** 2026-11-14 숨긴 계열인지 (RUNE_HIDDEN) */
    public static boolean hidden(String family) {
        return HIDDEN.contains(family);
    }
    /** runes.js STRIKE_BONUS_FNS: strike runes that add power × bonus to each of {@code hits} basic attacks. */
    private static final Set<String> STRIKE_BONUS_FNS = Set.of("edgeHone", "cleave", "bloodBlade", "swordGod");
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V"};

    /**
     * A rune item (runes.js parseRune).
     *
     * @param stat    the family's representative stat (icon group), {@code famName}: family name
     * @param def     RUNES[family][grade] (fn = effect, mult/hits/... = its numbers)
     * @param cd      cooldown in seconds (def.cd when the rune sets its own, else RUNE_GRADES)
     */
    public record Rune(String id, String family, String stat, String famName, String grade, Obj def, double cd, String gradeName, String gradeColor) {}

    /** One stat term of the applied stat: raw × coef. */
    public record Part(String stat, double raw, double coef) {}

    /**
     * runes.js runeStat result: the applied stat {@code value} and how it came about.
     *
     * @param stat   stat shown as representative, {@code raw}/{@code coef}: its value and coefficient
     * @param parts  terms for display
     * @param off    true when another stat × RUNE.offStat won
     * @param mix    spellblade mix bonus (0 … mix), {@code hasMix}: the family has one
     * @param best   body/strike families: the highest stat × 1.0
     */
    public record Applied(String stat, double raw, double value, double coef, List<Part> parts, boolean off, double mix, boolean hasMix, boolean best) {}

    /** Result of a draw. */
    public record Roll(String family, String stat, String grade) {}

    // ------------------------------------------------------------------ ids

    /** config.js runeId: {@code rpg:rune_<family>_<grade>}. */
    public static String runeId(String family, String grade) {
        return "rpg:rune_" + family + "_" + grade;
    }

    /** runes.js parseRune: the rune of an item id, or null. */
    public static Rune parseRune(String typeId) {
        Matcher m = RUNE_RE.matcher(typeId == null ? "" : typeId);
        if (!m.matches()) return null;
        String family = m.group(1);
        String grade = m.group(2);
        Obj byGrade = RUNES.objOrNull(family);
        Obj def = byGrade == null ? null : byGrade.objOrNull(grade);
        Obj f = FAMILIES.objOrNull(family);
        if (def == null || f == null) return null;
        Grade g = R.grade(grade);
        // 2026-11-11 룬마다 재사용 (def.cd — 사용자 도감 표시: 세계수의 가호 48 · 심연의 낙인 42 · 만년빙하 32), 없으면 등급의 재사용
        return new Rune(typeId, family, f.str("stat"), f.str("name"), grade, def, def.has("cd") ? def.num("cd") : RUNE_GRADES.obj(grade).num("cd"),
                g == null ? grade : g.name(), g == null ? "§f" : g.color());
    }

    // ------------------------------------------------------------------ power

    /**
     * runes.js runeLevelBase: LEVEL_DAMAGE at the highest XP level, linear between table levels. 2026-12-24 × 레벨 계수 ({@link LevelScale} — 그 레벨:
     * 룬 · 직업 스킬 · 아티팩트 · 전투력의 맨손 몫이 내 최고 레벨을 따름)
     */
    public static double runeLevelBase(double level) {
        return runeLevelBaseRaw(level) * LevelScale.of(level);
    }

    /** 레벨 계수 없는 레벨 기본값 (runes.js runeLevelBase 그대로) */
    public static double runeLevelBaseRaw(double level) {
        double[] keys = LEVEL_KEYS;
        double lv = Math.max(0, Double.isNaN(level) ? 0 : level);
        if (lv <= keys[0]) return levelDamage(keys[0]);
        for (int i = 1; i < keys.length; i++) {
            if (lv <= keys[i]) {
                double a = keys[i - 1];
                double b = keys[i];
                return levelDamage(a) + ((levelDamage(b) - levelDamage(a)) * (lv - a)) / (b - a);
            }
        }
        return levelDamage(keys[keys.length - 1]);
    }

    private static double levelDamage(double level) {
        return LEVEL_DAMAGE.num(Js.str(level));
    }

    /**
     * runes.js mixBonus (spellblade families): 0 … max, larger the closer int ÷ ratio is to the higher
     * of str/dex. {@code max}/{@code ratio} null = absent (no bonus / ratio 1).
     */
    public static double mixBonus(Map<String, Double> s, Double max, Double ratio) {
        double m = max == null ? 0 : max;
        if (!(m > 0)) return 0;
        double r = ratio == null ? 1 : ratio;
        double phys = Math.max(Stats.get(s, "str"), Stats.get(s, "dex"));
        double mag = Stats.get(s, "int") / (r > 0 ? r : 1);
        double hi = Math.max(phys, mag);
        return hi > 0 ? (m * Math.min(phys, mag)) / hi : 0;
    }

    /**
     * runes.js runeStat: applied stat of a family = max(Σ stat × family coefficient × (1 + mix),
     * any stat × RUNE.offStat); body/strike ("best") families take the highest stat × 1.0.
     */
    public static Applied runeStat(Map<String, Double> s, String family) {
        Obj f = FAMILIES.objOrNull(family);
        if (f != null && f.truthy("best")) {
            String k0 = STAT_ORDER.get(0);
            for (String k : STAT_ORDER) if (Stats.get(s, k) > Stats.get(s, k0)) k0 = k;
            double raw = Stats.get(s, k0);
            return new Applied(k0, raw, raw, 1, List.of(new Part(k0, raw, 1)), false, 0, false, true);
        }
        // unknown family: { stat: family, coef: { [family]: 1 } }
        String fStat = f == null ? family : f.str("stat");
        Map<String, Double> coef = new LinkedHashMap<>();
        if (f == null) coef.put(family, 1.0);
        else for (String k : f.obj("coef").keys()) coef.put(k, f.obj("coef").num(k));
        List<Part> parts = new ArrayList<>();
        for (Map.Entry<String, Double> e : coef.entrySet()) parts.add(new Part(e.getKey(), Stats.get(s, e.getKey()), e.getValue()));
        Double fMix = f == null ? null : f.numOrNull("mix");
        double mix = mixBonus(s, fMix, f == null ? null : f.numOrNull("ratio"));
        double sum = 0;
        for (Part x : parts) sum = sum + x.raw() * x.coef();
        Double ownCoef = coef.get(fStat);
        Applied best = new Applied(fStat, Stats.get(s, fStat), sum * (1 + mix), ownCoef != null ? ownCoef : 1, List.copyOf(parts),
                false, mix, (fMix == null ? 0 : fMix) > 0, false);
        double off = RUNE.num("offStat");
        for (String k : STAT_ORDER) {
            double v = Stats.get(s, k) * off;
            if (v > best.value()) best = new Applied(k, Stats.get(s, k), v, off, List.of(new Part(k, Stats.get(s, k), off)), true, 0, false, false);
        }
        return best;
    }

    /** runes.js runeStatLabel: "힘 100 × 0.85", "힘 100 + 체력 40 × 0.5 · 섞음 +12%". */
    public static String runeStatLabel(Applied e) {
        return runeStatLabel(e, " × ");
    }

    public static String runeStatLabel(Applied e, String sep) {
        // 0.16.0 한정 계열 (네 스탯의 합 — 계수가 모두 같음): "총 스탯 600" (계수가 1 이 아니면 " × 계수")
        if (!e.off() && e.parts().size() == STAT_ORDER.size() && e.parts().stream().allMatch(p -> p.coef() == e.parts().get(0).coef())) {
            double sum = 0;
            for (Part p : e.parts()) sum += p.raw();
            double c = e.parts().get(0).coef();
            return "총 스탯 " + Js.str(sum) + (c == 1 ? "" : sep + Js.str(c));
        }
        if (e.parts().size() == 1) {
            Part p = e.parts().get(0);
            return Stats.info(p.stat()).str("name") + " " + Js.str(p.raw()) + sep + Js.str(p.coef());
        }
        StringJoiner j = new StringJoiner(" + ");
        for (int i = 0; i < e.parts().size(); i++) {
            Part x = e.parts().get(i);
            if (e.hasMix() && !(x.raw() > 0 || i == 0)) continue; // 섞음 계열: 0 인 스탯은 뺌
            j.add(Stats.info(x.stat()).str("name") + " " + Js.str(x.raw()) + (x.coef() == 1 ? "" : sep + Js.str(x.coef())));
        }
        String sum = j.toString();
        return e.mix() > 0 ? sum + " · 섞음 +" + Js.str(Js.round(e.mix() * 100)) + "%" : sum;
    }

    /** runes.js runePower: P = runeLevelBase(s.lvmax) × (1 + applied stat × RUNE.perPoint). */
    public static double runePower(Map<String, Double> s, String family) {
        return runePower(s, family, null);
    }

    /**
     * 룬 위력 P. 2026-12-05 스탯 역할 2판 (StatRoles.runeLevel): 레벨 비례 — 스탯과 상관없음. 규칙이 없으면 예전 그대로 (적용 스탯 — 새 룬은 네 스탯의 합).
     * w 는 쓰지 않음 (1판의 요구 체력 몫 — 부르는 곳을 그대로 두려고 남김)
     */
    public static double runePower(Map<String, Double> s, String family, Weapon w) {
        // 2026-12-05 스탯 역할 2판 (사용자 "룬 스킬에 마력계수 공격력 계수 다시 삭제하고 레벨비례 데미지로"): 레벨 기본값 × (1 + 그 레벨의 스탯 포인트 × perPoint) —
        // 예전에 한 스탯만 찍은 사람의 위력 그대로, 어떻게 찍어도 같음 (w 는 쓰지 않음)
        if (StatRoles.runeLevel()) return runeLevelBase(Stats.get(s, "lvmax")) * (1 + StatRoles.levelPoints(Stats.get(s, "lvmax")) * RUNE.num("perPoint"));
        return runeLevelBase(Stats.get(s, "lvmax")) * (1 + runeStat(s, family).value() * RUNE.num("perPoint"));
    }

    /** 계열의 스탯 (아이콘 묶음 — 힘 · 민첩 · 마력 · 체력, 모르는 계열이면 그 이름) */
    public static String familyStat(String family) {
        Obj f = family == null ? null : FAMILIES.objOrNull(family);
        return f == null ? family : f.strOr("stat", family);
    }

    /** runes.js supportScale: heal/shield multiplier = 1 + applied stat × perPoint × 0.5. */
    public static double supportScale(Map<String, Double> s, String family) {
        // 2026-12-05 스탯 역할 2판: 룬은 레벨 비례 — 회복 · 보호량도 그 레벨의 스탯 포인트로
        if (StatRoles.runeLevel()) return 1 + StatRoles.levelPoints(Stats.get(s, "lvmax")) * RUNE.num("perPoint") * 0.5;
        return 1 + runeStat(s, family).value() * RUNE.num("perPoint") * 0.5;
    }

    /**
     * 0.19.0 세계수의 가호 (한정 버프 룬 — 자바 전용): 가하는 피해 증가 비율 = graceUp + min(gracePer × 적용 스탯, graceCap).
     * 돌파 계수는 RuneBreak.def 가 값 넷 모두에 곱함 (scaleKeys — min(c·a, c·b) = c·min(a, b) 라 가호 전체 × 계수) — 단계의 정의를 그대로 넘김
     */
    public static double graceUp(Obj d, double applied) {
        return supportOf(d, "graceUp", "gracePer", "graceCap", applied);
    }

    /** 0.19.0 세계수의 가호: 받는 피해 감소 비율 = graceCut + min(gracePer × 적용 스탯, graceCap) */
    public static double graceCut(Obj d, double applied) {
        return supportOf(d, "graceCut", "gracePer", "graceCap", applied);
    }

    /**
     * 0.20.0 심연의 낙인 (한정 약화 룬 — 자바 전용): 낙인 찍힌 적이 받는 피해 증가 비율 = brandUp + min(brandPer × 적용 스탯, brandCap)
     * (돌파 계수는 가호처럼 scaleKeys 로 값 넷에)
     */
    public static double brandUp(Obj d, double applied) {
        return supportOf(d, "brandUp", "brandPer", "brandCap", applied) * brandUpMul(d);
    }

    /**
     * 2026-11-18 낙인의 받는 피해 증가만 곱하는 값 (rules_more abyss brandUpMul — 없으면 1): 사용자 "가하는 피해 버프 받고 그 딜에 플러스로 또 뻥튀기" →
     * "곱 유지 · 낙인 낮춤" — 0돌 15 · 3돌 19.5 · 6돌 24% (주는 피해 감소는 세기 그대로)
     */
    public static double brandUpMul(Obj d) {
        return d == null ? 1 : d.numOr("brandUpMul", 1);
    }

    /** 0.20.0 심연의 낙인: 낙인 찍힌 적이 주는 피해 감소 비율 = brandCut + min(brandPer × 적용 스탯, brandCap) */
    public static double brandCut(Obj d, double applied) {
        return supportOf(d, "brandCut", "brandPer", "brandCap", applied);
    }

    /** 낙인 룬 (적이 받는 피해 · 주는 피해 값이 있는 약화) 인지 */
    public static boolean isBrand(Obj d) {
        return d != null && (d.truthy("brandUp") || d.truthy("brandCut"));
    }

    /** 낙인 세기 공식 글자 (가호와 같은 모양) */
    public static String brandFormula(Obj d) {
        return supportFormula(d, "brandUp", "brandCut", "brandPer", "brandCap");
    }

    /** 피해 대신 세기 (%) 를 쓰는 한정 룬 (0.19.0 가호 · 0.20.0 낙인) 인지 */
    public static boolean isSupport(Obj d) {
        return isGrace(d) || isBrand(d);
    }

    /**
     * 가호 세기 공식 글자 ("세기 = 10% + 스탯 합×0.08% (최대 22%)" — 단계의 정의 d 의 값 그대로라 돌파 계수가 들어 있음, 받는 피해 기본 값이 다르면
     * "세기 = 10 · 12% + …")
     */
    public static String graceFormula(Obj d) {
        return supportFormula(d, "graceUp", "graceCut", "gracePer", "graceCap");
    }

    private static String supportFormula(Obj d, String upKey, String cutKey, String perKey, String capKey) {
        double up = d.numOr(upKey, 0);
        double cut = d.numOr(cutKey, 0);
        String base = Math.abs(up - cut) < 1e-9 ? pct1(up) : pct1(up) + " · " + pct1(cut);
        return "세기 = " + base + "% + 스탯 합×" + Js.str(Math.round(d.numOr(perKey, 0) * 100000) / 1000.0) + "% (최대 " + pct1(Math.max(up, cut) + d.numOr(capKey, 0)) + "%)";
    }

    /** 비율 → 백분율 글자 (소수 한 자리까지 — 0.286 → "28.6") */
    private static String pct1(double frac) {
        return Js.str(Math.round(frac * 1000) / 10.0);
    }

    /** 가호 룬 (가하는 피해 · 받는 피해 값이 있는 버프) 인지 */
    public static boolean isGrace(Obj d) {
        return d != null && (d.truthy("graceUp") || d.truthy("graceCut"));
    }

    /** 기본 + min(스탯당 × 적용 스탯, 상한) — 가호 · 낙인 공용 (적용 스탯을 모르면 기본만) */
    private static double supportOf(Obj d, String key, String perKey, String capKey, double applied) {
        double s = applied > 0 && Double.isFinite(applied) ? applied : 0;
        return d.numOr(key, 0) + Math.min(d.numOr(perKey, 0) * s, d.numOr(capKey, 0));
    }

    /**
     * runes.js runeTotalMult: one use's damage on one target in units of P (conditional extras, undead
     * and combo multipliers excluded; poison included). Strike runes: their basic-attack bonus total.
     */
    public static double runeTotalMult(Obj def) {
        String fn = def.strOrNull("fn");
        if ("flurry".equals(fn)) return def.numOr("echo", 0) * RUNE_STRIKE.num("echoHits");
        if (fn != null && STRIKE_BONUS_FNS.contains(fn)) return def.numOr("bonus", 0) * def.numOr("hits", 1);
        if (!def.truthy("mult")) return 0;
        double mult = def.num("mult");
        if ("bulwark".equals(fn) || "undyingPact".equals(fn)) return mult * Math.floor(def.numOr("ticks", Double.NaN) / def.numOr("pulse", Double.NaN));
        // 정령왕 강림 (12단계 — 자바 전용): 정령 공격 mult × hits + 원소 마무리 넷 elemMult × 4 + 원소 붕괴 burstMult
        if ("spiritKing".equals(fn)) return mult * def.numOr("hits", 1) + def.numOr("elemMult", 0) * 4 + def.numOr("burstMult", 0);
        return mult * def.numOr("hits", 1) + def.numOr("dot", 0) * def.numOr("dots", 0) + def.numOr("crush", 0);
    }

    // ------------------------------------------------------------------ 0.49.0 유틸 값 · 시간 보정 (0.26.0 지속 보정을 넓힘)

    /**
     * 0.49.0 룬 재설계 (RUNE_SPREAD — rules_more.json): 룬 (계열.등급) 마다 쓴 때부터 마지막 피해까지의 틱 t · 첫 피해까지의 틱 w (선딜) · 장판 zone ·
     * 유틸 u (기절 · 끌당 · 흡혈 · 받는 피해 증가 … — 같은 등급의 순수 딜 룬 대비 깎는 몫). 0.26.0 지속 보정 (사용자 "풀딜을 다 때릴려면 시간이 걸리거나
     * 장판기인 애들은 한방 딜 애들보다 조금 더 쎄게") 에 0.49.0 선딜 보정 · 유틸 값을 더함. 대조 시험 (rules.json 만) 이면 없음 — 모두 1
     */
    private static final Obj SPREAD = R.root().has("RUNE_SPREAD") ? R.obj("RUNE_SPREAD") : null;

    /**
     * 2026-11-17 룬 재개발 (rules_runes.json RUNE_SET — tools/rune_set.py): 계열 없는 새 룬 30 의 거리 (range) · 시전 · 시간 · 유틸 표 (spread). 대조 시험이면 null
     */
    private static final Obj SET = R.root().has("RUNE_SET") ? R.obj("RUNE_SET") : null;

    /** 시간 보정 · 유틸 표 (룬 계열.등급 → {t, w, zone, u}) — 새 룬은 RUNE_SET.spread (+ r 거리 · cast 시전), 없으면 null */
    public static Obj spreadEntry(Rune r) {
        if (r == null) return null;
        String key = r.family() + "." + r.grade();
        if (SET != null && SET.obj("spread").has(key)) return SET.obj("spread").obj(key);
        if (SPREAD == null) return null;
        return SPREAD.obj("runes").objOrNull(key);
    }

    /** 2026-11-17 계열 없는 새 룬인지 (RUNE_FAMILIES 의 set — 계열 이름 · 스탯 계수를 보이지 않음) */
    public static boolean isSet(String family) {
        Obj f = FAMILIES.objOrNull(family);
        return f != null && f.truthy("set");
    }

    /** 새 룬의 거리 단계 (melee · mid · far — 없으면 null) */
    public static String rangeKind(Rune r) {
        Obj e = spreadEntry(r);
        return e == null ? null : e.strOrNull("r");
    }

    /** 거리 보정 (근 ×1.2 · 중 ×1.1 · 원 ×1.0 — 사용자 "구분하고 싶은건 그냥 근접하고 원거리의 차이") — 없으면 1 */
    public static double rangeMult(Rune r) {
        String k = rangeKind(r);
        return k == null || SET == null ? 1 : SET.obj("range").numOr(k, 1);
    }

    /** 거리 이름 ("근거리") — 없으면 null */
    public static String rangeName(Rune r) {
        String k = rangeKind(r);
        return k == null || SET == null ? null : SET.obj("rangeName").strOrNull(k);
    }

    /** 원거리 시전 (초 — 동작 안의 선딜 포함, 그동안 느리게 걷기) — 시전이 없으면 0 */
    public static double castSeconds(Rune r) {
        Obj e = spreadEntry(r);
        return e == null ? 0 : e.numOr("cast", 0);
    }

    /** 시전 중 동작 전에 먼저 기다리는 틱 (시전 − 동작 안의 선딜) */
    public static int castAddTicks(Rune r) {
        Obj e = spreadEntry(r);
        return e == null ? 0 : (int) e.numOr("castAdd", 0);
    }

    /** 2026-11-17 새 룬의 예산 맞춤 (def.scale = 등급 초당 값 × 재사용 ÷ 옛 동작의 배율 합) — 없으면 1 */
    public static double budgetScale(Rune r) {
        return r == null ? 1 : r.def().numOr("scale", 1);
    }

    /** 선딜 틱 (쓴 때부터 첫 피해까지 — windup.min 틱 미만은 0, 표에 없으면 0) */
    public static int windupTicks(Rune r) {
        Obj e = spreadEntry(r);
        if (e == null || !e.has("t")) return 0;
        double w = e.numOr("w", 0);
        return w >= SPREAD.obj("windup").num("min") ? (int) w : 0;
    }

    /** 선딜 보정 (틱마다 windup.perTick — 0.5초 +10%, 최대 windup.max) */
    public static double windupBonus(Rune r) {
        Obj wu = SPREAD == null ? null : SPREAD.obj("windup");
        if (wu == null || castSeconds(r) > 0) return 0; // 2026-11-17 원거리 시전은 선딜 보정 없음 (거리 보정 안)
        // 2026-11-17 막는 선딜 (spread.guard — 램파트: 선딜 3초 동안 받는 피해 −50%) 은 선딜 보정 없음 — 선딜이 위험이 아니라 유틸 (피해 감소 값으로 냄)
        Obj e = spreadEntry(r);
        if (e != null && e.truthy("guard")) return 0;
        return Math.min(wu.num("max"), windupTicks(r) * wu.num("perTick"));
    }

    /**
     * 지속 보정 단계 (첫 피해부터 마지막 피해까지 d = t − w — null = 한방 · d 가 instant 틱 안 · 표에 t 없음): short (d 가 short 틱 안 — 연타 ·
     * 늦게 맞는 한 방) · long (그보다 김) · zone (장판) · zoneLong (d 가 zoneLong 틱 넘는 장판)
     */
    public static String spreadKind(Rune r) {
        Obj e = spreadEntry(r);
        if (e == null || !e.has("t")) return null;
        double d = Math.max(0, e.num("t") - windupTicks(r));
        if (e.truthy("zone")) return d > SPREAD.num("zoneLong") ? "zoneLong" : "zone";
        if (d <= SPREAD.num("instant")) return null;
        return d > SPREAD.num("short") ? "long" : "short";
    }

    /** 지속 보정 (단계의 bonus — 한방이면 0) */
    public static double spreadBonus(Rune r) {
        String k = spreadKind(r);
        return k == null ? 0 : SPREAD.obj("bonus").num(k);
    }

    /** 시간 보정 배율 = min(cap, (1 + 선딜) × (1 + 지속)) — 표에 없으면 1 */
    public static double timeMult(Rune r) {
        if (SPREAD == null) return 1;
        return Math.min(SPREAD.numOr("cap", Double.POSITIVE_INFINITY), (1 + windupBonus(r)) * (1 + spreadBonus(r)));
    }

    /** 시간 보정이 상한에 닿았는지 */
    public static boolean timeCapped(Rune r) {
        return SPREAD != null && SPREAD.has("cap") && (1 + windupBonus(r)) * (1 + spreadBonus(r)) > SPREAD.num("cap") + 1e-9;
    }

    /** 이 룬의 유틸 (RUNE_SPREAD.utils 의 이름 — 표 순서) */
    public static List<String> utils(Rune r) {
        Obj e = spreadEntry(r);
        if (e == null || !e.has("u")) return List.of();
        List<String> out = new ArrayList<>();
        for (Object o : e.list("u")) out.add(String.valueOf(o));
        return List.copyOf(out);
    }

    /** 유틸 이름 ("기절 1초") */
    public static String utilName(String key) {
        Obj u = SPREAD == null ? null : SPREAD.obj("utils").objOrNull(key);
        return u == null ? key : u.str("name");
    }

    /** 유틸 값 합 (깎는 몫 — 최대 utilMax) */
    public static double utilCost(Rune r) {
        if (SPREAD == null) return 0;
        double sum = 0;
        for (String k : utils(r)) sum += utilValue(r, k);
        return Math.min(SPREAD.numOr("utilMax", 1), sum * utilCdFactor(r));
    }

    /**
     * 룬 하나의 유틸 값 (재사용 맞춤 앞): 표 (RUNE_SPREAD.utils) 의 값 — 2026-11-18 룬마다 매긴 값 (RUNE_SET.spread.&lt;룬&gt;.uCost — 받는 피해 감소는 세기 × 시간 비례,
     * 사용자 "비례로 다시 매김": 기준 −30% · 2초 = 0.1) 이 있으면 그 값
     */
    public static double utilValue(Rune r, String util) {
        Obj e = spreadEntry(r);
        Obj own = e == null ? null : e.objOrNull("uCost");
        if (own != null && own.has(util)) return own.num(util);
        return SPREAD == null ? 0 : SPREAD.obj("utils").obj(util).num("cost");
    }

    /**
     * 2026-11-18 얼음 여왕의 분노 (rules_more glacier shatterBoss — 사용자 "파쇄 피해 넣기"): 보스는 얼지 않으므로 빙결 차례의 얼음이 빙결 값만큼 더 셈.
     * 빙결 차례 한 번의 더하는 배율 = 한 번의 배율 합 (얼음 mult × hits + 붕괴 crush) × 유틸 ÷ (1 − 유틸) ÷ 빙결 차례 수 ({@link #bossShatterTurns}) — 보스에게 준
     * 피해 합 = 가치 (예산 × 시간 · 원소 보정) 그대로. 단계의 정의 k (돌파 — 얼음 수 · 배율이 바뀜) · 유틸 값 util ({@link #utilCost}). 아니면 0
     */
    public static double bossShatter(Obj k, double util) {
        if (k == null || !k.truthy("shatterBoss") || !(util > 0) || util >= 1) return 0;
        double total = k.numOr("mult", 0) * k.numOr("hits", 1) + k.numOr("crush", 0);
        return total * util / (1 - util) / bossShatterTurns(k);
    }

    /**
     * 2026-11-28 헬헤임의 문 (rules_more helheim bossUtil — 사용자 "한정룬으로 헬의 힘을 쓰는 룬"): 보스는 망자의 손에 끌려가지도 붙잡히지도 않으므로 (보스 싸움의
     * 흐름 — 만년빙하의 빙결과 같음) 그 유틸 값만큼 보스에게는 모든 타격 × 1 ÷ (1 − 유틸) → 보스에게 준 피해 합 = 가치 (예산 × 시간 보정) 그대로. 단계의 정의 k ·
     * 유틸 값 util ({@link #utilCost}). 아니면 1
     */
    public static double bossUtilMult(Obj k, double util) {
        if (k == null || !k.truthy("bossUtil") || !(util > 0) || util >= 1) return 1;
        return 1 / (1 - util);
    }

    /**
     * 2026-11-29 헬헤임의 문 6돌 쌍둥이 문 (rune_break helheimGate twin — 사용자 룬 도감 표시 "6돌 특수효과로 문 한개 더 소환해서 양쪽에서 끌어가면서 딜 주는걸로 대신
     * 추가된 문은 기존 문보다 약하게 떄림" · 물음 답 "총합 그대로 나눔"): 망자의 손이 기존 문 (0 · 2 · 4 … 번째) · 맞은편 문 (1 · 3 · 5 … 번째) 에서 번갈아 나오고 맞은편 문의
     * 손 하나 = 기존 문의 손 × twin. 손 합 = mult × hits 그대로 (총 피해 · 예산이 바뀌지 않음). 반환 = {기존 문의 손 하나, 맞은편 문의 손 하나} (twin 이 없으면 {mult, 0})
     */
    public static double[] twinMults(Obj d) {
        double m = d.numOr("mult", 0);
        double k = d.numOr("twin", 0);
        int h = (int) Math.round(d.numOr("hits", 1));
        if (!(k > 0) || h < 2) return new double[] {m, 0};
        int nA = (h + 1) / 2;
        int nB = h / 2;
        double a = m * h / (nA + k * nB);
        return new double[] {a, a * k};
    }

    /**
     * 2026-11-29 6돌 한 번 더 (rune_break earthSplitter · glacierField again — 사용자 룬 도감 표시 "6돌 추가 효과로 한번 더 내려찍음" (대지 가르기) · "6돌 효과 추가"
     * (얼음 여왕의 분노 — 무너지는 왕관, Claude 가 정함 → 2026-12-20 얼음 여왕의 창)): 마무리 (crush) 를 둘로 나눔 — 둘째 = 첫째 × again, 합 = crush 그대로. 반환 = {첫째, 둘째} (again 이 없으면
     * {crush, 0})
     */
    public static double[] againSplit(Obj d) {
        double c = d.numOr("crush", 0);
        double k = d.numOr("again", 0);
        if (!(k > 0)) return new double[] {c, 0};
        return new double[] {c / (1 + k), c * k / (1 + k)};
    }

    /** 한 번 쓸 때 보스에게 빙결 차례가 오는 수 (얼음 수 ÷ chill — 보스는 얼지 않아 냉기가 계속 쌓임, 최소 1) */
    public static int bossShatterTurns(Obj k) {
        int chill = Math.max(1, (int) k.numOr("chill", 3));
        return Math.max(1, (int) k.numOr("hits", 1) / chill);
    }

    /**
     * 2026-11-17 유틸 값의 재사용 맞춤 (새 룬 30 · 한정 룬 — 사용자 "한정 룬은 한정룬 끼리 보고 각 등급끼리만 봤을때 밸런스"): 유틸 값 표는 등급 기준 재사용
     * (RUNE_SET.baseCd — 일반 8 · 희귀 12 · 고귀 18 · 영웅 26 · 초월 · 한정 36초) 의 값 → × 기준 ÷ 룬의 재사용. 유틸은 한 번에 같은 것을 주므로 재사용이 길면 드물게
     * 켜져 초당 값이 작음 (예산은 재사용에 비례하니 깎는 몫을 그대로 두면 쿨이 긴 룬이 유틸 값을 더 냄). 옛 룬 · 대조 시험은 1
     */
    public static double utilCdFactor(Rune r) {
        if (r == null || SET == null || !SET.has("baseCd") || !(r.cd() > 0)) return 1;
        String key = limited(r.family()) ? "limited" : isSet(r.family()) ? r.grade() : null;
        double base = key == null ? 0 : SET.obj("baseCd").numOr(key, 0);
        return base > 0 ? base / r.cd() : 1;
    }

    // ------------------------------------------------------------------ 0.50.0 범위 보정 (사용자 "범위가 작거나 단일 공격인 애들은 계수를 좀 더 주자")

    /**
     * 범위 단계 (RUNE_SPREAD.runes 의 a — 직업 스킬은 jobs.json 의 a): single = 한 적만 침 (겨눈 적 · 처음 맞은 적 · 평타에 덧붙임), narrow = 맞는 넓이
     * area.narrow.max 칸² 이하 (줄 · 좁은 부채꼴 · 둘레 3칸 안팎 — 설계표의 넓이), 없으면 null (그보다 넓음 — 보정 없음)
     */
    public static String areaKind(Rune r) {
        Obj e = spreadEntry(r);
        return e == null ? null : e.strOrNull("a");
    }

    /** 범위 보정 = 1 + 단계의 bonus (단일 +15% · 좁은 범위 +8%) — 단계가 없거나 대조 시험이면 1 */
    public static double areaMult(Rune r) {
        return areaMult(areaKind(r));
    }

    /** 범위 단계 kind 의 배율 (룬 · 직업 스킬이 같은 표 RUNE_SPREAD.area) */
    public static double areaMult(String kind) {
        Obj a = kind == null || SPREAD == null ? null : SPREAD.objOrNull("area");
        Obj k = a == null ? null : a.objOrNull(kind);
        return k == null ? 1 : 1 + k.num("bonus");
    }

    /** 범위 단계 이름 ("단일" · "좁은 범위") — 없으면 null */
    public static String areaName(String kind) {
        Obj a = kind == null || SPREAD == null ? null : SPREAD.objOrNull("area");
        Obj k = a == null ? null : a.objOrNull(kind);
        return k == null ? null : k.str("name");
    }

    /**
     * 피해 배율 = (1 − 유틸 값 합) × 시간 보정 × 범위 보정. 피해에만 (룬을 쓸 때 위력 P 에 곱함 · 툴팁의 총 피해도) — 재사용 대기 · 회복 · 보호막은 그대로.
     * 대조 시험 (표 없음) 이면 1
     */
    public static double damageScale(Rune r) {
        // 2026-11-17 거리 · 예산 맞춤 (새 룬) · 2026-11-28 등급 상한
        return Math.min(scaleMods(r), gradeCap(r)) * budgetScale(r);
    }

    /** 등급 상한 앞의 보정 곱 = (1 − 유틸 값 합) × 시간 보정 × 범위 보정 × 원소 × 거리 */
    public static double scaleMods(Rune r) {
        return (1 - utilCost(r)) * timeMult(r) * areaMult(r) * Elements.mult(element(r)) * rangeMult(r);
    }

    /**
     * 2026-11-28 등급 상한 (사용자 "다음 등급을 못 넘게 상한" — 0 ~ 2돌 한 대상 피해/초 가운데가 영웅 0.889 · 초월 0.866 으로 거꾸로였음 · 노움 1.037):
     * 보정 곱 ({@link #scaleMods}) 의 상한 = 다음 등급 초당 값 ÷ 이 등급 초당 값 (RUNE_SET.budget ÷ baseCd — 일반 ×1.167 · 희귀 ×1.143 · 고귀 ×1.154 ·
     * 영웅 ×1.156) → 0돌 피해/초 (위력 P 의 몇 배) 가 다음 등급의 기준 초당 값을 넘지 않음. 한정 · 옛 룬 · 대조 시험 (표 없음) 은 상한 없음 (무한).
     * 2026-11-28 다섯째 (사용자 "모두가 해당 룬을 쓸거 같다는거 있으면 없애"): 초월은 위 등급이 없어 상한이 없었음 → 그랜드 크로스 0돌 피해/초 112% (다른 초월
     * 80 ~ 89%) 로 근접이면 모두 고를 룬 → 초월의 다음 = 한정 룬 기준 (RUNE_SET.budget.limited ÷ baseCd.limited — 34 ÷ 36 = 94.4%, ×1.0625)
     */
    public static double gradeCap(Rune r) {
        if (r == null || SET == null || !SET.has("budget") || !SET.has("baseCd") || !isSet(r.family())) return Double.POSITIVE_INFINITY;
        int i = GRADE_ORDER.indexOf(r.grade());
        if (i < 0) return Double.POSITIVE_INFINITY;
        String up = i + 1 < GRADE_ORDER.size() ? GRADE_ORDER.get(i + 1) : "limited";
        double here = gradePerSec(r.grade()), next = gradePerSec(up);
        return here > 0 && next > 0 ? next / here : Double.POSITIVE_INFINITY;
    }

    /** 등급의 기준 초당 값 (배율 합 ÷ 기준 재사용 — 일반 0.5 · 희귀 0.583 · 고귀 0.667 · 영웅 0.769 · 초월 0.889 · "limited" 한정 0.944) — 표에 없으면 0 */
    public static double gradePerSec(String grade) {
        if (SET == null || !SET.has("budget") || !SET.has("baseCd")) return 0;
        double cd = SET.obj("baseCd").numOr(grade, 0);
        return cd > 0 ? SET.obj("budget").numOr(grade, 0) / cd : 0;
    }

    /** 등급 상한으로 깎인 몫 (0.14 = −14% — 상한 아래면 0 · 피해가 없는 지원 룬도 0: 2026-11-28 다섯째 초월 상한에서 에덴 블룸 보정 곱 1.1 > 1.0625 — 깎을 피해가 없음) */
    public static double gradeCapCut(Rune r) {
        if (r == null || runeTotalMult(r.def()) <= 0) return 0;
        double m = scaleMods(r), cap = gradeCap(r);
        return m > cap + 1e-12 ? 1 - cap / m : 0;
    }

    /** 2026-11-07 이 룬의 원소 (RUNE_SPREAD.runes 의 elem — 불 · 물 · 전기 · 얼음 · 바위 · multi, 무속성이면 null) */
    public static String element(Rune r) {
        return Elements.of(spreadEntry(r));
    }

    // ------------------------------------------------------------------ draw and grinding

    /** runes.js gradeWeights: grade → weight of a ticket (adv = high ticket, RUNE.advWeights). */
    public static Map<String, Double> gradeWeights(boolean adv) {
        Map<String, Double> out = new LinkedHashMap<>();
        for (String g : GRADE_ORDER) out.put(g, adv ? RUNE.obj("advWeights").numOr(g, 0) : RUNE_GRADES.obj(g).num("weight"));
        return out;
    }

    /**
     * runes.js rollRune: grade by weight, family uniformly. {@code rand} is called twice (grade, then
     * family) and should return values in [0, 1) like Math.random.
     */
    public static Roll rollRune(DoubleSupplier rand, boolean adv) {
        Map<String, Double> w = gradeWeights(adv);
        double total = 0;
        for (String g : GRADE_ORDER) total = total + w.get(g);
        double x = rand.getAsDouble() * total;
        String grade = GRADE_ORDER.get(GRADE_ORDER.size() - 1);
        for (String g : GRADE_ORDER) {
            if (w.get(g) <= 0) continue; // 나오지 않는 등급 (고급 뽑기권의 일반)
            if (x < w.get(g)) {
                grade = g;
                break;
            }
            x -= w.get(g);
        }
        // 2026-11-17 룬 재개발: 그 등급이 있는 룬 중 같은 확률 (새 룬은 등급 하나씩 — 등급마다 6)
        List<String> pool = familiesOf(grade);
        int n = pool.size();
        double i = Math.min(n - 1, Math.floor(rand.getAsDouble() * n));
        if (!(i >= 0)) throw new IllegalArgumentException("random value out of [0, 1)");
        String family = pool.get((int) i);
        return new Roll(family, FAMILIES.obj(family).str("stat"), grade);
    }

    /** 뽑기에서 나오는 룬 수 (뽑기 계열 × 그 계열에 있는 등급 — 2026-11-17 새 룬은 30) */
    public static int drawCount() {
        int n = 0;
        for (String f : FAMILY_ORDER) for (String g : GRADE_ORDER) if (hasGrade(f, g)) n++;
        return n;
    }

    /** 픽업으로 고를 수 있는 룬 (뽑기 계열 · 한정 계열 중 등급 grade 가 있는 것 — 초월 픽업은 한정 룬도) */
    public static List<String> pickable(String grade) {
        List<String> out = new ArrayList<>();
        for (String f : "transcend".equals(grade) ? ACTIVE_FAMILIES : FAMILY_ORDER) if (hasGrade(f, grade)) out.add(f);
        return List.copyOf(out);
    }

    /** 계열 family 에 등급 grade 의 룬이 있는지 */
    public static boolean hasGrade(String family, String grade) {
        Obj byGrade = RUNES.objOrNull(family);
        return byGrade != null && byGrade.has(grade);
    }

    /** 뽑기 계열 (FAMILY_ORDER) 중 등급 grade 의 룬이 있는 것 (데이터 순서) */
    public static List<String> familiesOf(String grade) {
        List<String> out = new ArrayList<>();
        for (String f : FAMILY_ORDER) {
            Obj byGrade = RUNES.objOrNull(f);
            if (byGrade != null && byGrade.has(grade)) out.add(f);
        }
        return out.isEmpty() ? FAMILY_ORDER : List.copyOf(out);
    }

    /**
     * 룬 종류 글자 ("도끼 룬" — 새 룬은 계열이 없어 "룬"): 아이템 이름 · 창의 작은 글자
     */
    public static String kindLabel(Rune r) {
        return r == null || isSet(r.family()) ? "룬" : r.famName() + " 룬";
    }

    /**
     * 스탯 룬 뽑기권 (7단계 스탯 트리 — 애드온에는 없음): 등급은 {@link #rollRune} 과 같은 무게로, 계열은 family 하나로 정함.
     * {@code rand} 는 한 번 (등급) 부름.
     */
    public static Roll rollRuneOf(DoubleSupplier rand, boolean adv, String family) {
        if (!FAMILY_ORDER.contains(family) && HIDDEN.contains(family)) return rollRune(rand, adv); // 2026-11-17 계열 없음 — 일반 뽑기와 같음
        if (!FAMILY_ORDER.contains(family)) throw new IllegalArgumentException("unknown rune family: " + family);
        Map<String, Double> w = gradeWeights(adv);
        double total = 0;
        for (String g : GRADE_ORDER) total = total + w.get(g);
        double x = rand.getAsDouble() * total;
        String grade = GRADE_ORDER.get(GRADE_ORDER.size() - 1);
        for (String g : GRADE_ORDER) {
            if (w.get(g) <= 0) continue;
            if (x < w.get(g)) {
                grade = g;
                break;
            }
            x -= w.get(g);
        }
        return new Roll(family, FAMILIES.obj(family).str("stat"), grade);
    }

    /** runesmith.js grindValue: rune shards from grinding one rune. */
    public static double grindValue(Rune r) {
        return r == null ? 0 : RUNE_SMITH.obj("grind").numOr(r.grade(), 0);
    }

    // ------------------------------------------------------------------ lore (runes.js runeLore)

    /** runes.js runeLore: item lore lines ({@code dark} = colors for light backgrounds). */
    public static List<String> runeLore(Rune r, boolean dark) {
        String L = dark ? "§8" : "§7";
        String N = dark ? "§0" : "§f";
        Obj d = r.def();
        String head = "§r" + L + r.famName() + " 룬 · " + r.gradeName() + " · 재사용 " + Js.str(r.cd()) + "초";
        if (Js.utf8Length(head) > 50) head = "§r" + L + r.famName() + " · " + r.gradeName() + " · 재사용 " + Js.str(r.cd()) + "초";
        if (isSet(r.family())) { // 2026-11-17 계열 · 스탯 표시 없음 (사용자 "표시를 없애")
            String rn = rangeName(r);
            head = "§r" + L + r.gradeName() + " · 재사용 " + Js.str(r.cd()) + "초" + (rn == null ? "" : " · " + rn);
        }
        List<String> lines = new ArrayList<>();
        lines.add(head);
        lines.add("§r" + L + d.text("desc"));
        if (d.truthy("use")) lines.add("§r" + L + "용도 " + N + d.text("use"));
        double total = r.family().equals(RUNE_STRIKE.str("family")) ? 0 : runeTotalMult(d);
        if (isSet(r.family()) && total > 0) total = total * damageScale(r); // 2026-11-17 새 룬: 예산 · 거리 · 유틸 · 시간이 든 배율
        if (total > 0 && d.truthy("crush") && evenFinish(d)) {
            // 2026-11-17 무간참역 (도감 메모 "모든 틱 데미지가 같은 데미지로"): 마무리도 같은 배율 — 배율 × (hits + 1)
            lines.add("§r" + L + "피해 " + N + "위력×" + Js.str(round1(total)) + L + " (" + Js.str(Math.round(d.num("mult") * 100) / 100.0) + "×"
                    + Js.str(d.numOr("hits", 1) + 1) + ")");
        } else if (total > 0 && d.truthy("crush")) {
            String each = d.numOr("hits", 1) > 1 ? d.text("mult") + "×" + d.text("hits") : d.text("mult");
            lines.add("§r" + L + "피해 " + N + "위력×" + Js.str(round1(total)) + L + " (" + each + " + " + d.text("crush") + ")");
        } else if (total > 0) {
            lines.add("§r" + L + "피해 " + N + "위력×" + Js.str(round1(total)) + L + (d.truthy("hits") ? " (" + d.text("hits") + "번)" : ""));
        }
        // 0.12.6 사신 계열의 지속 피해는 출혈 (암살자 독 표창은 애드온 그대로 중독), 0.25.0 화산은 화상 (def.dotName)
        String dotName = dotName(r.family(), d) + " ";
        if (d.truthy("dot")) lines.add("§r" + L + dotName + N + "위력×" + d.text("dot") + L + ", " + sec20(d, "dotGap") + "초마다 " + d.text("dots") + "번");
        if (d.truthy("splashMult")) lines.add("§r" + L + "주위 " + d.text("splash") + "칸 " + N + "위력×" + d.text("splashMult"));
        if (total > 0 && r.family().equals("holy")) lines.add("§r" + L + "신성 피해 · 언데드 " + N + RUNE.text("undeadBonus") + "배");
        if (d.truthy("reduce")) lines.add("§r" + L + "받는 피해 " + N + "-" + Js.str(Js.round(d.num("reduce") * 100)) + "%");
        boolean buff = r.family().equals(RUNE_BODY.str("family")) || r.family().equals(RUNE_STRIKE.str("family"));
        if (!buff && d.truthy("leech") && d.truthy("heal")) {
            // 2026-11-28 새 버서커 (rageSlam): 광폭화 동안 모든 공격 흡혈 — 준 피해의 leech, 1초에 최대 체력 × heal × 회복 배율까지
            lines.add("§r" + L + "흡혈 " + N + "준 피해의 " + Js.str(Js.round(d.num("leech") * 100)) + "%" + L + " (1초에 최대 체력 " + Js.str(round1(d.num("heal") * 100))
                    + "%+까지)");
        } else if (!buff && d.truthy("heal") && d.truthy("healMax")) {
            lines.add("§r" + L + "흡혈 " + N + "적마다 최대 체력 " + Js.str(Js.round(d.num("heal") * 100)) + "%+");
        } else if (!buff && d.truthy("heal")) {
            double times = "undyingPact".equals(d.strOrNull("fn")) ? d.numOr("ticks", Double.NaN) / d.numOr("pulse", Double.NaN) : d.numOr("hits", 1);
            lines.add("§r" + L + "회복 " + N + "최대 체력 " + Js.str(Js.round(d.num("heal") * 100 * times)) + "%+");
        }
        if (d.truthy("shield") && d.truthy("cap")) {
            lines.add("§r" + L + "보호막 " + N + Js.str(Js.round(d.num("shield") * 100)) + "%씩" + L + " (최대 " + Js.str(Js.round(d.num("cap") * 100)) + "%)");
        } else if (d.truthy("shield")) {
            lines.add("§r" + L + "보호막 " + N + "최대 체력 " + Js.str(Js.round(d.num("shield") * 100)) + "%+");
        }
        Obj f = FAMILIES.objOrNull(r.family());
        if (f != null && f.truthy("mix")) {
            // 마검사 · 원소 검사: 섞음 보너스, 피해 종류, 마검 부여
            lines.add("§r" + L + "적용 = 마력 + 힘·민첩 × " + Js.str(f.obj("coef").numOr("str", 1)));
            lines.add("§r" + L + "마력 " + Js.str(f.numOr("ratio", 1)) + " : 힘·민첩 1 → 최대 " + N + "+" + Js.str(Js.round(f.num("mix") * 100)) + "%");
            String kind = d.strOrNull("kind");
            lines.add("§r" + L + "피해 종류: " + ("magic".equals(kind) ? "마력(마법)" : "sword".equals(kind) ? "검(공격)" : "검(공격) + 마력(마법)"));
            if (d.truthy("imbue")) {
                Obj imbue = RUNE_SPELLBLADE.obj("imbue");
                lines.add("§r" + (dark ? "§1" : "§9") + "마검 부여" + L + ": 평타 " + imbue.text("hits") + "번 (룬 뒤 " + Js.str(imbue.num("ticks") / 20) + "초)");
                lines.add("§r" + L + "평타 " + N + "+위력×" + d.text("imbue") + L + " · 관통 " + imbue.text("pierce") + "칸");
            }
        } else if (f != null && f.truthy("set")) {
            // 2026-11-17 새 룬: 스탯 줄 없음 (룬 위력 = 네 스탯의 합 — 누가 써도 같음, 사용자 "표시를 없애")
        } else if (f != null && f.truthy("best")) {
            lines.add("§r" + L + "적용 = 가장 높은 스탯 × 1.0");
        } else if (f != null && f.truthy("sum")) {
            // 0.16.0 한정 계열: 네 스탯의 합 (스탯을 어떻게 찍어도 같은 세기)
            double c = f.obj("coef").numOr("int", 1);
            lines.add("§r" + L + "적용 = 네 스탯의 합 × " + Js.toFixed(c, 1));
            lines.add("§r" + L + "힘 + 민첩 + 체력 + 마력 · 어떻게 찍어도 같음");
        } else {
            lines.add("§r" + L + coefText(r.family()) + " · 다른 스탯 " + RUNE.text("offStat"));
        }
        // 0.12.6 (자바 전용): 무기 전용 계열 (사신 = 낫) — 그 무기를 든 동안만 씀
        String only = weaponOnly(r.family());
        if (only != null) lines.add("§r" + (dark ? "§4" : "§c") + weaponName(only) + " 전용" + L + " · 다른 무기로는 쓰지 못함");
        if (REAPER.equals(r.family())) lines.addAll(reaperLore(d, L, dark));
        // 0.25.0 두 스탯 계열: 흐름 줄 (def.flow)
        for (String l : flowLines(d)) lines.add("§r" + L + l);
        // 0.16.0: 한정 뽑기 전용 룬 · 흐름
        if (limited(r.family())) {
            lines.add("§r" + (dark ? "§6" : "§e") + "한정 룬" + L + " · 한정 뽑기의 초월 픽업으로만");
            lines.addAll(limitedLore(d, L, dark));
            // 2026-11-28 헬헤임의 문: 보스는 끌려가지 않는 대신 피해 + (유틸 값만큼 — bossUtilMult)
            double bm = bossUtilMult(d, utilCost(r));
            if (bm > 1) lines.add("§r" + L + "보스는 끌려가지 않는 대신 피해 " + N + "+" + Js.str(Js.round((bm - 1) * 100)) + "%");
        }
        if (buff) lines.addAll(buffLore(r, L, dark));
        if (d.truthy("el")) lines.addAll(elementLore(d, L, dark));
        if (d.truthy("spirits")) lines.addAll(spiritLore(d, L, dark));
        if (r.family().equals("gravity")) lines.addAll(gravityLore(d, L, dark));
        if (isSet(r.family())) lines.add("§r" + L + "위력 = 레벨 · 네 스탯의 합 (누가 써도 같음)"); // 2026-11-17 새 룬
        else if (!isSupport(d)) lines.add("§r" + L + "위력 = 레벨 공격력×(1+스탯×" + Js.str(Js.round(RUNE.num("perPoint") * 100)) + "%)"); // 가호 · 낙인 룬은 위력을 쓰지 않음
        if (r.family().equals(RUNE_COMBO.str("family"))) {
            lines.add("§r" + (dark ? "§5" : "§d") + "콤보" + L + ": " + Js.str(Js.round(RUNE_COMBO.num("window") / 20)) + "초 안에 다른 암살자 룬");
            lines.add("§r" + L + "이을 때마다 피해 +" + Js.str(Js.round(RUNE_COMBO.num("step") * 100)) + "% (" + RUNE_COMBO.text("minOwned") + "종부터)");
            lines.add("§r" + L + "5종을 모두 이으면 §5" + RUNE_COMBO.obj("finisher").text("name"));
        }
        lines.add("§r§8터치: 칸을 고르면 바로 사용");
        lines.add("§r§8누르면 사용 · 요구 스탯 없음");
        return lines;
    }

    /** 0.12.6 사신 계열 (낫 전용 — 피의 초승달): 낙인 · 적월 강림의 흐름 */
    private static List<String> reaperLore(Obj d, String L, boolean dark) {
        String N = dark ? "§0" : "§f";
        String fn = d.strOrNull("fn");
        List<String> out = new ArrayList<>();
        if ("bloodHarvest".equals(fn)) out.add("§r" + L + "두 번 휘두름 (" + sec(d.numOr("gap", Double.NaN)) + " 사이)");
        if ("bloodBrand".equals(fn)) out.add("§r" + L + "낙인 " + d.text("targets") + "명 → " + sec(d.numOr("delay", Double.NaN)) + " 뒤 폭발");
        if ("crimsonMoon".equals(fn)) {
            out.add("§r" + L + "칼날 " + sec(d.numOr("gap", Double.NaN)) + "마다 " + d.text("hits") + "번 (반지름 " + d.text("radius") + "칸)");
            out.add("§r" + L + "달 추락 " + N + "위력×" + d.text("crush"));
        }
        return out;
    }

    /** 0.16.0 한정 초월 룬: 흐름 (2026-11-11 처음 셋 — 만상귀일 · 칠성 강림 · 천공의 눈 — 을 뺌) */
    private static List<String> limitedLore(Obj d, String L, boolean dark) {
        String N = dark ? "§0" : "§f";
        String fn = d.strOrNull("fn");
        List<String> out = new ArrayList<>();
        if (isGrace(d)) {
            // 0.19.0 세계수의 가호: 피해 없음 — 가호 (스탯 합 125 기준) · 세기 공식 · 범위 (끝 요약 글자는 0.20.1 에서 뺌)
            double up = graceUp(d, GRACE_REF);
            double cut = graceCut(d, GRACE_REF);
            out.add("§r" + L + "가호 (스탯 합 " + Js.str(GRACE_REF) + "): " + N + "가하는 피해 +" + Js.str(Js.round(up * 100)) + "%");
            out.add("§r" + L + "    · " + N + "받는 피해 -" + Js.str(Js.round(cut * 100)) + "%" + L + " (다른 감소와는 센 것 하나)");
            out.add("§r" + L + graceFormula(d));
            out.add("§r" + L + "쓴 자리 반지름 " + d.text("radius") + "칸 안 아군 (나 포함) · " + sec(d.numOr("ticks", Double.NaN)));
            return out;
        }
        if (isBrand(d)) {
            // 0.20.0 심연의 낙인: 피해 없음 — 낙인 (스탯 합 125 기준) · 세기 공식 · 범위 (끝 요약 글자는 0.20.1 에서 뺌)
            double up = brandUp(d, GRACE_REF);
            double cut = brandCut(d, GRACE_REF);
            out.add("§r" + L + "낙인 (스탯 합 " + Js.str(GRACE_REF) + "): " + N + "적이 받는 피해 +" + Js.str(Math.round(up * 1000) / 10.0) + "%");
            out.add("§r" + L + "    · " + N + "적이 주는 피해 -" + Js.str(Js.round(cut * 100)) + "%" + L + " (가호와 곱)");
            out.add("§r" + L + brandFormula(d));
            out.add("§r" + L + "조준한 곳 반지름 " + d.text("radius") + "칸 안 적 (보스 포함) · " + sec(d.numOr("ticks", Double.NaN)));
            return out;
        }
        if (d.truthy("stun")) out.add("§r" + L + "맞은 적 기절 " + sec(d.num("stun")));
        return out; // 끝에 띄우던 총 피해 글자 줄은 0.20.1 에서 뺌 (사용자 "체감으로만")
    }

    /** 가호 룬 설명의 기준 스탯 합 (40렙 125포인트) */
    static final double GRACE_REF = 125;

    /** 0.12.6 사신 계열 */
    public static final String REAPER = "reaper";

    /**
     * 0.12.6 (자바 전용): 이 계열의 룬을 쓰려면 들어야 하는 무기 종류 (RUNE_FAMILIES[family].weapon — 사신 = scythe, 없으면 null — 아무 무기나)
     */
    public static String weaponOnly(String family) {
        Obj f = FAMILIES.objOrNull(family);
        return f == null ? null : f.strOrNull("weapon");
    }

    /** 이 룬을 이 무기 종류를 든 채 쓸 수 있는지 (weaponType = 손에 든 RPG 무기의 종류, 없으면 null) */
    public static boolean usableWith(Rune r, String weaponType) {
        String only = r == null ? null : weaponOnly(r.family());
        return only == null || only.equals(weaponType);
    }

    /** 무기 종류 이름 ("낫") */
    public static String weaponName(String type) {
        Obj t = R.obj("TYPES").objOrNull(type);
        return t == null ? type : t.str("name");
    }

    /** runes.js coefText: "민첩 계수 1.0", 도끼 "힘 1.0 + 체력 0.5". (RuneTip 도 씀) */
    static String coefText(String family) {
        Obj f = FAMILIES.objOrNull(family);
        Obj coef = f == null ? null : f.objOrNull("coef");
        List<String> keys = coef == null ? List.of() : List.copyOf(coef.keys());
        if (keys.size() == 1) return Stats.info(keys.get(0)).str("name") + " 계수 " + Js.toFixed(coef.num(keys.get(0)), 1);
        StringJoiner j = new StringJoiner(" + ");
        for (String k : keys) j.add(Stats.info(k).str("name") + " " + Js.toFixed(coef.num(k), 1));
        return j.toString();
    }

    /** runes.js elementLore (원소 검사): fire / ice / thunder lines. */
    private static List<String> elementLore(Obj d, String L, boolean dark) {
        String fire = "§r" + (dark ? "§4" : "§6") + "불" + L + ": 불붙음 " + d.text("fire") + "초";
        String ice = "§r" + (dark ? "§3" : "§b") + "얼음" + L + ": 구속 " + roman(d.numOr("slowAmp", 0)) + " " + Js.str(d.numOr("slowTicks", 0) / 20) + "초";
        String thunder = "§r" + (dark ? "§6" : "§e") + "번개" + L + ": " + d.text("chain") + "칸 안 한 명에 위력×" + d.text("chainMult");
        String el = d.strOrNull("el");
        if ("fire".equals(el)) return List.of(fire);
        if ("ice".equals(el)) return List.of(ice);
        if ("thunder".equals(el)) return List.of(thunder);
        List<String> out = new ArrayList<>();
        if ("elementRelease".equals(d.strOrNull("fn"))) {
            out.add("§r" + L + "검기 셋: 불 · 얼음 · 번개");
            out.add("§r" + L + "적마다 한 번 (먼저 닿은 검기)");
        } else {
            out.add("§r" + L + "불 → 얼음 → 번개 (" + Js.str(d.numOr("gap", 10) / 20) + "초마다)");
        }
        out.add(fire);
        out.add(ice);
        out.add(thunder);
        return out;
    }

    /** 마무리 (crush) 가 한 번의 배율 (mult) 과 같은 룬 — 2026-11-17 무간참역 (모든 틱이 같은 피해) */
    public static boolean evenFinish(Obj d) {
        return d.truthy("crush") && d.numOr("mult", 0) > 0 && Math.abs(d.num("crush") - d.num("mult")) < 1e-6;
    }

    /** runes.js gravityLore (중력): pull, lift, crush and slow lines. */
    private static List<String> gravityLore(Obj d, String L, boolean dark) {
        String N = dark ? "§0" : "§f";
        String fn = d.strOrNull("fn");
        List<String> out = new ArrayList<>();
        if ("gravityOrb".equals(fn)) {
            out.add("§r" + L + "끌어당김: 반지름 " + d.text("pull") + "칸 · " + sec(d.numOr("pullTicks", Double.NaN)));
            out.add("§r" + L + "→ 반지름 " + d.text("radius") + "칸 폭발");
        }
        if ("gravityWell".equals(fn)) {
            out.add("§r" + L + "끌어당김: 반지름 " + d.text("pull") + "칸 · " + sec(d.numOr("hits", Double.NaN) * d.numOr("gap", Double.NaN)));
            out.add("§r" + L + sec(d.numOr("gap", Double.NaN)) + "마다 " + N + "위력×" + d.text("mult") + L + " · 구속 " + roman(d.numOr("slowAmp", 0)));
        }
        if ("blackHole".equals(fn)) {
            out.add("§r" + L + "빨아들여 띄움: 반지름 " + d.text("pull") + "칸 · " + sec(d.numOr("hits", Double.NaN) * d.numOr("gap", Double.NaN)));
            out.add("§r" + L + sec(d.numOr("gap", Double.NaN)) + "마다 " + N + "위력×" + d.text("mult"));
        }
        if (d.truthy("lift")) out.add("§r" + L + "띄움 " + sec(d.numOr("gap", Double.NaN)) + " (그 동안 공격 못 함)");
        if ("liftSlam".equals(fn)) out.add("§r" + L + "내리꽂기: " + N + "위력×" + d.text("mult"));
        if (d.truthy("crush")) {
            String crushName = d.text("crushName");
            out.add("§r" + L + crushName + ": " + N + "위력×" + d.text("crush") + ("붕괴".equals(crushName) ? L + " (반지름 " + d.text("radius") + "칸)" : ""));
        }
        if (d.truthy("slowTicks")) out.add("§r" + L + "짓눌림: 구속 " + roman(d.numOr("slowAmp", 0)) + " " + sec(d.num("slowTicks")));
        out.add("§r" + L + "보스는 끌리거나 뜨지 않음");
        return out;
    }

    /** runes.js spiritLore (정령사): which spirits, how they attack. */
    private static List<String> spiritLore(Obj d, String L, boolean dark) {
        String G = dark ? "§2" : "§a";
        String secs = Js.str(d.numOr("ticks", Double.NaN) / 20);
        List<Object> spirits = d.list("spirits");
        if (spirits.size() > 1) {
            StringJoiner names = new StringJoiner("·");
            for (Object k : spirits) names.add(RUNE_SPIRITS.obj((String) k).text("name"));
            return List.of(
                    "§r" + G + "정령" + L + ": 넷 " + secs + "초 (정령마다 " + Js.str(Js.round(d.numOr("hits", Double.NaN) / spirits.size())) + "번)",
                    "§r" + L + names,
                    "§r" + L + "보는 적부터 노림");
        }
        String key = (String) spirits.get(0);
        Obj s = RUNE_SPIRITS.obj(key);
        String how = switch (key) {
            case "salamander" -> "불덩이 폭발 " + s.text("radius") + "칸 · 불붙음 " + s.text("fire") + "초";
            case "undine" -> "물줄기 " + s.text("radius") + "칸 · 밀침 · 구속 " + Js.str(s.numOr("slowTicks", 0) / 20) + "초";
            case "sylph" -> "꿰뚫고 " + s.text("pierce") + "칸 너머까지 돌진 · 띄움";
            case "gnome" -> Js.str(s.numOr("warn", 0) / 20) + "초 뒤 가시 " + s.text("radius") + "칸 · 구속 II";
            default -> "undefined";
        };
        return List.of("§r" + G + "정령" + L + ": " + s.text("name") + " " + secs + "초", "§r" + L + how, "§r" + L + "보는 적부터 노림");
    }

    /** runes.js buffLore (신체 강화 · 평타 강화): duration and effects. */
    private static List<String> buffLore(Rune r, String L, boolean dark) {
        String N = dark ? "§0" : "§f";
        Obj d = r.def();
        List<String> out = new ArrayList<>();
        if (r.family().equals(RUNE_BODY.str("family"))) {
            out.add("§r" + L + "지속 " + N + sec(d.numOr("ticks", Double.NaN)));
            if (d.has("speed")) {
                String roman = romanOrNull(d.numOr("speed", Double.NaN));
                out.add("§r" + L + "이동 속도 " + N + (roman != null ? roman : Js.str(d.numOr("speed", Double.NaN) + 1)));
            }
            if (d.truthy("statUp")) out.add("§r" + L + "모든 스탯 " + N + "+" + Js.str(Js.round(d.num("statUp") * 100)) + "%");
            if (d.truthy("steadfast")) out.add("§r" + L + "보스 기술에 밀려나지 않음");
            if (d.truthy("heal")) out.add("§r" + L + sec(d.numOr("pulse", Double.NaN)) + "마다 " + N + "최대 체력 " + Js.str(round1(d.num("heal") * 100)) + "%+");
            if (d.truthy("mult")) out.add("§r" + L + "쓸 때 충격파 반지름 " + d.text("radius") + "칸");
        } else {
            out.add("§r" + L + (d.truthy("hits") ? "평타 " + d.text("hits") + "번 · " : "") + sec(d.numOr("ticks", Double.NaN)) + " 동안");
            if (d.truthy("bonus")) out.add("§r" + L + "평타마다 " + N + "+위력×" + d.text("bonus"));
            if (d.truthy("rangedCd")) out.add("§r" + L + "활·완드 재사용 " + N + "-" + Js.str(Js.round((1 - d.num("rangedCd")) * 100)) + "%");
            if (d.truthy("echo")) out.add("§r" + L + "근접 " + N + "+위력×" + d.text("echo") + L + " · 옆의 적도");
            if (d.truthy("cleave")) {
                out.add("§r" + L + "근접: 앞 부채꼴 " + d.text("cleave") + "칸");
                out.add("§r" + L + "활·완드: 맞은 적 뒤 " + d.text("splash") + "칸");
            }
            if (d.truthy("heal")) out.add("§r" + L + "맞히면 " + N + "최대 체력 " + Js.str(round1(d.num("heal") * 100)) + "%+");
            if (d.truthy("wave")) out.add("§r" + L + "평타마다 검기 " + d.text("wave") + "칸 관통");
            if (d.truthy("crit")) out.add("§r" + L + "평타 치명타 " + N + "+" + Js.str(Js.round(d.num("crit") * 100)) + "%p");
        }
        return out;
    }

    /** runes.js round1. */
    private static double round1(double n) {
        return Js.round(n * 10) / 10;
    }

    /** "1.5초" from ticks (runes.js sec). */
    private static String sec(double ticks) {
        return Js.str(round1(ticks / 20)) + "초";
    }

    /** 0.25.0 두 스탯 계열 여섯 (해류 · 골렘 · 무투 · 사냥꾼 · 화산 · 투사 — 자바 전용) */
    public static final List<String> PAIR_FAMILIES = List.of("tide", "golem", "monk", "hunter", "volcano", "gladiator");

    /**
     * 룬 정의의 흐름 줄 (0.25.0 — def.flow: 글자 목록, {key} = 그 값 · {t:key} = 그 틱을 초로). 툴팁 (RuneTip) · 아이템 설명 (runeLore) 이 같은 줄을 씀
     */
    public static List<String> flowLines(Obj d) {
        List<String> out = new ArrayList<>();
        List<Object> list = d.listOrNull("flow");
        if (list == null) return out;
        Pattern p = Pattern.compile("\\{(t:)?([A-Za-z]+)\\}");
        for (Object o : list) {
            Matcher m = p.matcher(String.valueOf(o));
            StringBuilder sb = new StringBuilder();
            while (m.find()) {
                String key = m.group(2);
                String v = m.group(1) != null ? sec(d.numOr(key, 0)) : d.has(key) ? d.text(key) : "?";
                m.appendReplacement(sb, Matcher.quoteReplacement(v));
            }
            m.appendTail(sb);
            out.add(sb.toString());
        }
        return out;
    }

    /** 지속 피해의 이름 (def.dotName — 없으면 사신은 출혈, 나머지는 중독) */
    public static String dotName(String family, Obj d) {
        if (d.truthy("dotName")) return d.text("dotName");
        return REAPER.equals(family) ? "출혈" : "중독";
    }

    /** {@code ${d[key] / 20}}. */
    private static String sec20(Obj d, String key) {
        return Js.str(d.numOr(key, Double.NaN) / 20);
    }

    /** {@code ${ROMAN[i]}} ("undefined" outside I … V). */
    private static String roman(double i) {
        String r = romanOrNull(i);
        return r != null ? r : "undefined";
    }

    private static String romanOrNull(double i) {
        return i >= 0 && i < ROMAN.length && i == Math.rint(i) ? ROMAN[(int) i] : null;
    }
}
