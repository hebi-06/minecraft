package mmorpg.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 무기 컨셉 (2026-12-11 — rules_more.json {@code WEAPON_CONCEPTS}, 자바 전용: 순수 규칙에는 없음 · {@link #enabled()} false).
 *
 * <p>사용자: "무기는 다 같은 컨셉으로 … 레바테인 조각으로 만든 무기는 다 레바테인인데 디자인만 단검이고 디자인만 활이고 … 서리 검, 서리 단검 …
 * 무기도 등급에 따라 부옵션이 존재하고 초월급은 특수 능력 … 초월 1 · 영웅 2 · 고귀 3 · 희귀 8 · 일반 14" ·
 * 2026-12-30 "레바테인 너무 만들기 쉬운거 같음 고귀등급으로 하향시키고 초월등급은 다른걸로 만들거임" → 초월 1 (미스틸테인), 2026-12-31 "영웅으로 바꿔" → 영웅 3 (레바테인).
 * "각 무기도 주옵션도 있음, 주옵션은 그 무기의 컨셉을 나타내는거임 그리고 주 옵션과 별개로 기본 공격력은 있음 … 주옵션없고 깡공만 높은 무기".
 *
 * <ul>
 * <li>무기 = 컨셉 × 종류 × 레벨 단계. 아이템 {@code rpg:<종류>_<컨셉>_l<레벨>} ({@link #id}). 등급은 컨셉마다 정해짐.
 * <li>기본 공격력 · 치명타 배율 · 방패 값 = 그 종류 · 레벨 · 등급의 지금 식 그대로 ({@link Weapons}), 깡공 컨셉 (raw) 만 기본 공격력 × (1 + raw).
 * <li>주옵션 = 컨셉마다 스탯 하나 ({@link #mainStat} · {@link #mainValue} — ARMOR_GEAR.stats 의 이름, power = 물리 종류는 공격력 % · 마력 종류는 마력 %).
 * <li>부옵션 = 등급 수만큼 얻을 때 굴림 ({@link #rollSubs} — 주옵션과 같은 갈래는 나오지 않음). 아이템마다 적어 둠 (서버 쪽 WeaponData).
 * <li>든 무기의 주옵션 + 부옵션 ({@link #totals}) 은 갑옷의 스탯 합에 더해짐 (서버 ArmorSystem).
 * <li>예전 조합 {@code rpg:<종류>_l<레벨>_<등급>} 은 그대로 읽히고 그대로 동작 (주옵션 없음). 그 칸의 기본 컨셉 = {@link #cell} —
 *     접속 때 바뀌는 무기 · 무기 상점이 파는 무기 ({@link Weapons#currentWeapon} · {@link Weapons#current}).
 * </ul>
 */
public final class WeaponConcepts {
    private WeaponConcepts() {}

    private static final Rules R = Rules.get();
    private static final Obj CFG = R.root().objOrNull("WEAPON_CONCEPTS");
    private static final Obj TYPES = R.obj("TYPES");

    /**
     * @param levels 레벨 단계 (오름차순)
     * @param stat   주옵션 스탯 (ARMOR_GEAR.stats 의 키 또는 "power") — 깡공 컨셉은 null
     * @param value  주옵션 값 (40렙 · 일반 등급 배율 1 기준)
     * @param raw    깡공 컨셉 (주옵션 없음 · 기본 공격력 × (1 + WEAPON_CONCEPTS.raw))
     */
    public record Concept(String key, String name, String grade, List<Integer> levels, String stat, double value, boolean raw, int[] rgb, String desc) {
        public int minLevel() {
            return levels.get(0);
        }

        public int maxLevel() {
            return levels.get(levels.size() - 1);
        }
    }

    /** 컨셉 무기 아이템 ID 의 세 조각 */
    public record Parsed(String type, String concept, int level) {}

    private static final Map<String, Concept> BY_KEY = load();
    private static final Pattern ID_RE = BY_KEY.isEmpty() ? null
            : Pattern.compile("rpg:([a-z]+)_(" + String.join("|", BY_KEY.keySet()) + ")_l([0-9]+)");

    private static Map<String, Concept> load() {
        Map<String, Concept> out = new LinkedHashMap<>();
        if (CFG == null) return out;
        Obj all = CFG.obj("concepts");
        for (Object k : CFG.list("order")) {
            String key = String.valueOf(k);
            Obj c = all.obj(key);
            List<Integer> levels = new ArrayList<>();
            for (double l : c.numbersOrNull("levels")) levels.add((int) l);
            levels.sort(null);
            Obj main = c.objOrNull("main");
            int[] rgb = {255, 255, 255};
            List<Double> col = c.numbersOrNull("rgb");
            if (col != null && col.size() == 3) rgb = new int[] {(int) (double) col.get(0), (int) (double) col.get(1), (int) (double) col.get(2)};
            out.put(key, new Concept(key, c.str("name"), c.str("grade"), List.copyOf(levels), main == null ? null : main.str("stat"),
                    main == null ? 0 : main.num("value"), c.truthy("raw"), rgb, c.strOr("desc", "")));
        }
        return java.util.Collections.unmodifiableMap(out);
    }

    /** 무기 컨셉 규칙이 있는지 (자바 덧붙임 규칙 — 대조 시험의 순수 규칙에는 없음) */
    public static boolean enabled() {
        return !BY_KEY.isEmpty();
    }

    /** 컨셉 키 (적힌 차례 — 일반 → 초월) */
    public static List<String> keys() {
        return List.copyOf(BY_KEY.keySet());
    }

    public static List<Concept> all() {
        return List.copyOf(BY_KEY.values());
    }

    public static Concept get(String key) {
        return key == null ? null : BY_KEY.get(key);
    }

    public static List<Concept> ofGrade(String grade) {
        List<Concept> out = new ArrayList<>();
        for (Concept c : BY_KEY.values()) if (c.grade().equals(grade)) out.add(c);
        return out;
    }

    /** 이 컨셉에 있는 무기 종류 ({@link Weapons#allTypes} 차례 — typeOnly 의 종류는 적힌 컨셉에만: 마검 = 레바테인 · 미스틸테인) */
    public static List<String> types(Concept c) {
        List<String> out = new ArrayList<>();
        if (c == null) return out;
        Obj only = CFG.objOrNull("typeOnly");
        for (String t : Weapons.allTypes()) {
            List<Object> list = only == null ? null : only.listOrNull(t);
            if (list == null || list.contains(c.key())) out.add(t);
        }
        return out;
    }

    /** 2026-12-31 대장장이에 나오는 종류: 이 컨셉의 종류 가운데 지금 고를 수 있는 직업의 무기 ({@link Jobs#weaponTypes}) */
    public static List<String> shownTypes(Concept c) {
        return types(c).stream().filter(Jobs.weaponTypes()::contains).toList();
    }

    public static boolean hasType(Concept c, String type) {
        return types(c).contains(type);
    }

    /** 컨셉 이름에 붙는 종류 이름 ("검" · "단검" — typeNames, 없으면 TYPES 의 이름) */
    public static String typeName(String type) {
        Obj names = CFG == null ? null : CFG.objOrNull("typeNames");
        String n = names == null ? null : names.strOrNull(type);
        if (n != null) return n;
        Obj t = TYPES.objOrNull(type);
        return t == null ? type : t.str("name");
    }

    /** "서리 검" · "레바테인 활" */
    public static String title(Concept c, String type) {
        return c.name() + " " + typeName(type);
    }

    // ------------------------------------------------------------------ 아이템 ID

    /** {@code rpg:<종류>_<컨셉>_l<레벨>} */
    public static String id(String type, String concept, int level) {
        return "rpg:" + type + "_" + concept + "_l" + level;
    }

    /** 컨셉 무기 ID 를 읽음 (그 컨셉에 그 종류 · 그 레벨 단계가 있어야 함 — 아니면 null) */
    public static Parsed parse(String itemId) {
        if (ID_RE == null || itemId == null) return null;
        Matcher m = ID_RE.matcher(itemId);
        if (!m.matches()) return null;
        Concept c = BY_KEY.get(m.group(2));
        int level;
        try {
            level = Integer.parseInt(m.group(3));
        } catch (NumberFormatException e) {
            return null;
        }
        if (c == null || !c.levels().contains(level) || !hasType(c, m.group(1))) return null;
        return new Parsed(m.group(1), c.key(), level);
    }

    /** 모든 컨셉 무기 ID (컨셉 차례 → 종류 → 레벨) — 아이템 등록 · 그림 도구 */
    public static List<String> allIds() {
        List<String> out = new ArrayList<>();
        for (Concept c : BY_KEY.values()) for (String t : types(c)) for (int l : c.levels()) out.add(id(t, c.key(), l));
        return out;
    }

    // ------------------------------------------------------------------ 예전 조합 → 컨셉

    /**
     * 예전 조합 (등급 · 레벨) 의 기본 컨셉 (cells): 같은 레벨의 칸, 없으면 가장 가까운 아래 레벨의 칸, 그것도 없으면 가장 낮은 칸. 그 등급의 칸이 없으면 null.
     * 예전 무기가 바뀌는 컨셉 · 무기 상점이 파는 컨셉.
     */
    public static Concept cell(String grade, double level) {
        Obj cells = CFG == null ? null : CFG.objOrNull("cells");
        Obj row = cells == null ? null : cells.objOrNull(grade);
        if (row == null) return null;
        String best = null;
        double bestL = Double.NaN;
        String lowest = null;
        double lowestL = Double.NaN;
        for (String k : row.keys()) {
            double l = Double.parseDouble(k);
            if (Double.isNaN(lowestL) || l < lowestL) {
                lowestL = l;
                lowest = row.str(k);
            }
            if (l <= level && (Double.isNaN(bestL) || l > bestL)) {
                bestL = l;
                best = row.str(k);
            }
        }
        return get(best != null ? best : lowest);
    }

    /**
     * 2026-12-30 예전 조합 무기가 바뀌는 컨셉을 따로 정한 등급 (legacyCells — 초월 → 레바테인: 새 초월 미스틸테인을 그냥 받지 않게). 없으면 null ({@link #cell} 을 씀)
     */
    public static Concept legacyCell(String grade) {
        Obj m = CFG == null ? null : CFG.objOrNull("legacyCells");
        String key = m == null ? null : m.strOrNull(grade);
        return key == null ? null : get(key);
    }

    /** 2026-12-30 아직 만들 수 없는 컨셉 (soon — 재료가 정해지지 않음): 대장장이 창에 자물쇠 칸으로만 보임. level = 보여 줄 무기의 레벨, mats · where = 글 두 줄 */
    public record Soon(Concept concept, int level, String mats, String where) {}

    /** 그 등급의 아직 만들 수 없는 컨셉 (제작법이 생기면 규칙에서 지움) */
    public static List<Soon> soon(String grade) {
        List<Soon> out = new ArrayList<>();
        Obj m = CFG == null ? null : CFG.objOrNull("soon");
        if (m == null) return out;
        for (String k : m.keys()) {
            Concept c = get(k);
            Obj o = m.objOrNull(k);
            if (c != null && o != null && c.grade().equals(grade)) {
                out.add(new Soon(c, (int) o.numOr("level", c.maxLevel()), o.strOr("mats", "재료: 아직 알려지지 않음"), o.strOr("where", "")));
            }
        }
        return out;
    }

    /** 그 컨셉의 레벨 단계 가운데 level 이하에서 가장 높은 것 (모두 더 높으면 가장 낮은 단계) */
    public static int tier(Concept c, double level) {
        int best = c.minLevel();
        for (int l : c.levels()) if (l <= level) best = Math.max(best, l);
        return best;
    }

    // ------------------------------------------------------------------ 제작

    /**
     * 예전 제작법 (BOSS_CRAFT · CRAFT_MORE 의 종류 · 등급 · 레벨) 이 만드는 컨셉: craftCells 에 적힌 칸은 그 컨셉 (초월 40렙 → 세계수), 아니면 그 칸의
     * 기본 컨셉 ({@link #cell} — 영웅 30 → 심해 · 고귀 10 · 20 → 황금). 그 컨셉에 그 종류가 없으면 null
     */
    public static Weapon craftTarget(String type, String grade, double level) {
        Obj cells = CFG == null ? null : CFG.objOrNull("craftCells");
        Obj row = cells == null ? null : cells.objOrNull(grade);
        String key = row == null ? null : row.strOrNull(Js.str(level));
        Concept c = key != null ? get(key) : cell(grade, level);
        if (c == null || !hasType(c, type)) return null;
        return Weapons.conceptWeapon(type, c.key(), tier(c, level));
    }

    /** 컨셉 제작법 (craft — 그 컨셉의 모든 종류가 같은 재료: concept · level · mat · count · also · drops · emerald · ore) */
    public static List<Obj> craftRules() {
        List<Obj> list = CFG == null ? null : CFG.objsOrNull("craft");
        return list == null ? List.of() : list;
    }

    // ------------------------------------------------------------------ 주옵션 · 깡공

    /** 깡공 컨셉의 기본 공격력 덤 (0.08 = +8% — 아니면 0) */
    public static double rawBonus(Concept c) {
        return c != null && c.raw() && CFG != null ? CFG.numOr("raw", 0) : 0;
    }

    /** power 가 그 무기 종류에서 뜻하는 스탯: 주 스탯이 마력인 종류 (완드 · 마검 · 홀) 는 마력 % (matk), 나머지는 공격력 % (atk) */
    public static String power(String type) {
        Obj t = TYPES.objOrNull(type);
        return t != null && "int".equals(t.strOrNull("stat")) ? "matk" : "atk";
    }

    /** 그 종류 무기에서의 주옵션 스탯 (깡공 컨셉은 null) */
    public static String mainStat(Concept c, String type) {
        if (c == null || c.stat() == null) return null;
        return c.stat().equals("power") ? power(type) : c.stat();
    }

    /** 레벨 배율 (40렙 = 1) */
    public static double levelMult(double level) {
        return CFG == null ? 1 : ArmorGear.curve(CFG.obj("levelMult"), level);
    }

    static double gradeMult(String grade) {
        return CFG == null ? 1 : CFG.obj("gradeMult").numOr(grade, 1);
    }

    /** 주옵션 값 (0.1 단위 — 깡공 컨셉은 0) */
    public static double mainValue(Concept c, double level) {
        if (c == null || c.stat() == null) return 0;
        return ArmorGear.round1(c.value() * levelMult(level) * gradeMult(c.grade()));
    }

    /** 무기의 컨셉 (예전 조합 무기 · 컨셉 규칙이 없으면 null) */
    public static Concept of(Weapon w) {
        return w == null ? null : get(w.concept());
    }

    // ------------------------------------------------------------------ 부옵션

    public static int subCount(String grade) {
        return CFG == null ? 0 : (int) CFG.obj("subCount").numOr(grade, 0);
    }

    /** 부옵션 종류 (풀 — 적힌 차례, power 는 그 종류의 공격력 % 또는 마력 % 로) */
    public static List<String> subKinds(String type) {
        List<String> out = new ArrayList<>();
        if (CFG == null) return out;
        for (String k : CFG.obj("subs").keys()) {
            String kind = k.equals("power") ? power(type) : k;
            if (!out.contains(kind)) out.add(kind);
        }
        return out;
    }

    /** 부옵션 한 줄의 범위 [최소, 최대] (그 레벨 — kind 는 풀린 이름: atk · matk 는 power 의 값) */
    public static double[] subRange(String kind, double level) {
        if (CFG == null) return new double[] {0, 0};
        Obj subs = CFG.obj("subs");
        List<Double> r = subs.numbersOrNull(kind);
        if (r == null && (kind.equals("atk") || kind.equals("matk"))) r = subs.numbersOrNull("power");
        if (r == null) return new double[] {0, 0};
        double m = levelMult(level);
        return new double[] {ArmorGear.round1(r.get(0) * m), ArmorGear.round1(r.get(1) * m)};
    }

    /** 부옵션을 굴림 (등급 수만큼 · 2026-12-28 부터 같은 부옵션이 여러 줄 나올 수 있음 · 주옵션과 같은 갈래는 빼고 · 0.1 단위 최소 0.1) — 예전 조합 무기는 빈 목록 */
    public static List<ArmorGear.Sub> rollSubs(Weapon w, DoubleSupplier rng) {
        List<ArmorGear.Sub> out = new ArrayList<>();
        Concept c = of(w);
        if (c == null) return out;
        int n = subCount(c.grade());
        List<String> pool = subKinds(w.type());
        pool.removeAll(ArmorGear.family(mainStat(c, w.type())));
        for (int i = 0; i < n && !pool.isEmpty(); i++) {
            // 2026-12-28 같은 부옵션이 여러 줄 나올 수 있음 (갑옷과 같음 — 값은 반으로 쪼갬: rules_more WEAPON_CONCEPTS.subs)
            String k = pool.get(Math.min(pool.size() - 1, (int) Math.floor(rng.getAsDouble() * pool.size())));
            double[] r = subRange(k, w.level());
            out.add(new ArmorGear.Sub(k, Math.max(0.1, ArmorGear.round1(r[0] + (r[1] - r[0]) * rng.getAsDouble()))));
        }
        return out;
    }

    /** 든 무기의 주옵션 + 부옵션 (스탯 → 값, 0.1 단위) — 갑옷의 스탯 합에 더함. 예전 조합 무기는 빈 묶음 */
    public static Map<String, Double> totals(Weapon w, List<ArmorGear.Sub> subs) {
        return totals(w, subs, 1);
    }

    /** 2026-12-23 제작 품질 quality (0 ~ 1 — 주옵션 = 최대 × 품질, 사용자 "무기 제작시 품질에 따라 주옵션의 % 나 스탯이 달라짐 … 0% = 0%, 100% = 100%") */
    public static Map<String, Double> totals(Weapon w, List<ArmorGear.Sub> subs, double quality) {
        Map<String, Double> out = new LinkedHashMap<>();
        Concept c = of(w);
        if (c == null) return out;
        String stat = mainStat(c, w.type());
        if (stat != null) out.merge(stat, mainValue(c, w.level()) * Math.max(0, Math.min(1, quality)), Double::sum);
        if (subs != null) for (ArmorGear.Sub s : subs) out.merge(s.kind(), s.value(), Double::sum);
        out.replaceAll((k, v) -> ArmorGear.round1(v));
        return out;
    }

    // ------------------------------------------------------------------ 분해 (2026-12-12)

    private static Obj salvage() {
        return CFG == null ? null : CFG.objOrNull("salvage");
    }

    /** 무기 분해가 있는지 (규칙에 salvage) */
    public static boolean salvageEnabled() {
        return salvage() != null;
    }

    /**
     * 컨셉 무기 한 자루를 분해하면 받는 골드: 등급 값 × 레벨 배율 (레벨 사이는 이음 · 반올림). 0 = 분해할 수 없음 — 예전 조합 무기 · 낮은 레벨의 일반 무기
     * (전리품 몇 개로 만드는 무기가 골드가 되지 않게 — 갑옷과 달리 최소 1 이 없음)
     */
    public static int salvageGold(Weapon w) {
        Obj s = salvage();
        Concept c = of(w);
        if (s == null || c == null) return 0;
        double base = s.obj("gold").numOr(c.grade(), 0);
        return base <= 0 ? 0 : (int) Math.max(0, Math.round(base * ArmorGear.curve(s.obj("levelScale"), w.level())));
    }

    /** 분해하면 돌려받는 재료: 보스 재료 키 · 수 */
    public record Back(String mat, int count) {}

    /** 2027-01-01 이 무기를 분해하면 골드와 함께 돌려받는 재료 (salvage.back.&lt;컨셉&gt; — 레바테인 = 미스틸테인에 드는 조각, 없으면 null) */
    public static Back salvageBack(Weapon w) {
        Obj s = salvage();
        Concept c = of(w);
        Obj b = s == null || c == null ? null : s.objOrNull("back");
        b = b == null ? null : b.objOrNull(c.key());
        int n = b == null ? 0 : SilverScale.mats(b.num("count"));
        return n <= 0 ? null : new Back(b.str("mat"), n);
    }

    // ------------------------------------------------------------------ 특수 능력 (초월)

    /** 2026-12-30 컨셉의 평타 참격 색 (concepts.&lt;컨셉&gt;.slash — glow · core · aura · crit, 없으면 null = 종류 · 등급의 모양 그대로) */
    public static Obj slash(String concept) {
        Obj all = CFG == null || concept == null ? null : CFG.obj("concepts").objOrNull(concept);
        return all == null ? null : all.objOrNull("slash");
    }

    /** 컨셉의 특수 능력 규칙 (special — 없으면 null) */
    public static Obj special(Concept c) {
        Obj all = CFG == null || c == null ? null : CFG.objOrNull("special");
        return all == null ? null : all.objOrNull(c.key());
    }

    public static double special(Concept c, String key, double def) {
        Obj s = special(c);
        return s == null ? def : s.numOr(key, def);
    }

    /** 특수 능력 글 ({키} = 그 값) — 없으면 "" */
    public static String specialText(Concept c) {
        Obj s = special(c);
        return s == null ? "" : ArmorGear.fill(s, k -> Js.str(s.numOr(k, 0)));
    }

    // ------------------------------------------------------------------ 글자

    /**
     * 무기 설명의 컨셉 줄 (주옵션 또는 깡공 · 부옵션 · 특수 능력). subs null = 아직 굴리지 않은 아이템 (상점 · 제작 창의 견본 — "얻을 때 N개 굴림").
     * dark = 밝은 바탕 (상자 창 글) 용 색 — 줄 수를 줄인 한 줄씩.
     */
    public static List<String> lore(Weapon w, List<ArmorGear.Sub> subs, boolean dark) {
        return lore(w, subs, dark, null);
    }

    /** quality = 제작 품질 (0 ~ 1 — null 이면 품질이 없는 무기: 주옵션 그대로 · 품질 줄 없음) */
    public static List<String> lore(Weapon w, List<ArmorGear.Sub> subs, boolean dark, Double quality) {
        return Units.at(w.level(), () -> lore0(w, subs, dark, quality));
    }

    private static List<String> lore0(Weapon w, List<ArmorGear.Sub> subs, boolean dark, Double quality) {
        List<String> out = new ArrayList<>();
        Concept c = of(w);
        if (c == null) return out;
        String stat = mainStat(c, w.type());
        double q = quality == null ? 1 : Math.max(0, Math.min(1, quality));
        String qTag = quality == null ? "" : (dark ? " §8(품질 " : (q >= 1 ? " §6(품질 " : " §8(품질 ")) + Math.round(q * 100) + "%)";
        String main = stat != null ? ArmorGear.line(stat, ArmorGear.round1(mainValue(c, w.level()) * q)) + qTag
                : "기본 공격력 +" + Js.str(ArmorGear.round1(rawBonus(c) * 100)) + "%";
        int n = subCount(c.grade());
        boolean rolled = subs != null && !subs.isEmpty();
        // 2026-12-23 운영자 부옵션 명령어 (/부옵션 비우기): 굴린 뒤 빈 목록 = 부옵션 없는 무기 — 부옵션 칸을 그리지 않음 ("얻을 때 N개 굴림" 은 견본 (null) 에만)
        boolean sample = subs == null;
        Obj sp = special(c);
        if (dark) {
            out.add(stat != null ? "§r§8주옵션: §0" + main : "§r§8깡공: §0" + main);
            if (rolled) {
                List<String> parts = new ArrayList<>();
                for (ArmorGear.Sub s : subs) parts.add(ArmorGear.statName(s.kind()) + " §0" + ArmorGear.fmt(s.kind(), s.value()) + "§8");
                out.add("§r§8부옵션: " + String.join(" · ", parts));
            } else if (sample && n > 0) {
                out.add("§r§8부옵션: §0얻을 때 " + n + "개 굴림");
            }
            if (sp != null) out.add("§r§8특수 능력 §4「" + sp.strOr("name", c.name()) + "」§8: " + specialText(c));
            return out;
        }
        out.add(ArmorGear.RULE);
        out.add(stat != null ? "§r§6§l주옵션" : "§r§6§l깡공");
        out.add("§r§e  ◆ §l" + main);
        if (rolled || sample && n > 0) {
            out.add(ArmorGear.RULE);
            out.add("§r§3부옵션");
            if (!rolled) {
                out.add("§r§8  얻을 때 " + n + "개 굴림");
            } else {
                for (ArmorGear.Sub s : subs) out.add("§r§8  · §7" + ArmorGear.statName(s.kind()) + " §f" + ArmorGear.fmt(s.kind(), s.value())
                        + ArmorGear.rollTag(s.value(), subRange(s.kind(), w.level())));
            }
        }
        if (sp != null) {
            out.add(ArmorGear.RULE);
            out.add("§r§c§l특수 능력§r§8 │ §c「" + sp.strOr("name", c.name()) + "」");
            // 긴 글은 여러 줄로 (한 줄이면 설명 창이 화면 너비를 넘음 — 2026-12-11 사진첩에서 봄)
            for (String part : wrap(specialText(c), WRAP)) out.add("§r§f  " + part);
        }
        return out;
    }

    /** 특수 능력 글 한 줄의 너비 (한글 한 자 = 1, 그 밖 = 0.6) */
    static final double WRAP = 24;

    /** 글을 낱말 사이에서 끊어 여러 줄로 (한 줄 너비 max — 한글 한 자 = 1 · 그 밖 = 0.6). 낱말 하나가 max 를 넘으면 그 낱말만 한 줄 */
    public static List<String> wrap(String text, double max) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        StringBuilder line = new StringBuilder();
        double width = 0;
        for (String word : text.split(" ")) {
            if (word.isEmpty()) continue;
            double w = 0;
            for (int i = 0; i < word.length(); i++) w += word.charAt(i) >= 0x1100 ? 1 : 0.6;
            if (line.length() > 0 && width + 0.6 + w > max) {
                out.add(line.toString());
                line.setLength(0);
                width = 0;
            }
            if (line.length() > 0) {
                line.append(' ');
                width += 0.6;
            }
            line.append(word);
            width += w;
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }
}
