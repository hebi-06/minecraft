package mmorpg.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;

/**
 * 2026-12-04 갑옷 개편 — 섬마다 갑옷 · 주옵션 · 부옵션 (자바 전용 규칙 rules_more.json ARMOR_GEAR — 순수 규칙 (대조 시험) 에는 없어서 {@link #enabled()} false,
 * 예전 갑옷은 {@link Armor} 그대로). 사용자: "갑옷 스탯이 주옵션, 부옵션으로 나누고 주옵션에는 부옵션보다 훨씬 많은 옵션을 주고 고정임 해당 갑옷이 어떤 컨셉의
 * 갑옷인지 알려줌", "부옵션에는 모든 갑옷이 같은 부옵션을 공유함", "각 초월 갑옷에는 특수 능력이 있음", "일반은 없고 희귀는 하나 고귀는 2개 영웅은 3개 초월은 4개",
 * "등급이 올라갈때마다 주옵션이 좋아짐", "갑옷의 레벨 증가 제한을 없앨거임" (→ 강화 상한 없음), "지역마다 갑옷이 다름" · "각 지역마다 특색에 맞춰서 각 등급별로 4개씩"
 * (→ 섬마다 · 컨셉 4종 × 네 부위 한 벌). 2026-12-10 사용자 "각 섬마다 갑옷의 종류를 5개이상씩 만들라고 각 등급마다" · "내가 말한건 저게 아닌데 등급마다 이름하고
 * 컨셉이 다 달라야 하는건데" → 고른 것 "능력이 등급마다 다름" · "5개": 세트 = 섬 × 등급 × 계열 (12 × 5 × 5 = 300). 컨셉 25 = 계열 다섯 ({@link #lines()}) × 다섯,
 * 섬마다 한 등급에 계열마다 하나씩 — 한 섬 안에서 컨셉은 한 등급에만 ({@link #gradeOf(String, String)} · {@link #sets(String, String)}).
 * <ul>
 *   <li>아이템 = 섬 × 컨셉 25 × 부위 넷 (1,200) — {@code rpg:armor_<섬>_<컨셉>_<부위>}. 세트 (섬 · 컨셉) 의 등급은 정해져 있음 — 큐브 · 상점은 그 등급으로만 줌.
 *       부옵션 · 강화 단계는 아이템마다 ({@link Worn} — 등급도 아이템에 적혀 있음: 셈은 적힌 등급으로).</li>
 *   <li>주옵션 = 컨셉의 한 벌 기준값 (40렙 일반) × 섬 레벨 배율 × 등급 배율 × 부위 몫 × (1 + 강화 배율), 0.1 단위.</li>
 *   <li>부옵션 = 모든 갑옷이 같은 풀에서 등급 수만큼 (2026-12-28 부터 같은 부옵션이 여러 줄 나올 수 있음 — 값은 반으로 쪼갬), 값은 범위 안 무작위 × 섬 레벨 배율
 *       (주옵션과 같은 배율 · 등급과 상관없음).</li>
 *   <li>방어력 (모든 컨셉 같음) = 섬 레벨의 한 벌 값 × 부위 몫 × (1 + 등급 순번 × gradeStep), 입은 것 (합 + 방어력 깡) × (1 + 방어력 % 합),
 *       받는 피해 감소 = 방어력 ÷ (방어력 + k), 최대 max.</li>
 *   <li>초월: 컨셉마다 특수 능력 하나 (부위마다 — 같은 능력 부위끼리 더해짐). 새 컨셉 열다섯의 능력 글은 규칙의 틀 (ability.text — {@link #fill}).</li>
 *   <li>요구: 최고 레벨 ≥ 섬 레벨 (스탯 요구 없음).</li>
 *   <li>2026-12-11 깡 컨셉 「무쇠」 (사용자 "각 무기도 주옵션도 있음 … 주 옵션과 별개로 기본 공격력은 있음 방어구도 포함 … 주옵션없고 깡공만 높은 무기나 방어구도
 *       있으면 좋을듯"): 26번째 컨셉 (계열 「기본」) — 주옵션 · 특수 능력 없음, 그 부위의 기본 방어력 × (1 + set % × 등급 배율 × (1 + 강화 배율))
 *       ({@link #defense(Def, String, int)} · 스탯 합 {@link #totals} 에는 없음). 섬마다 한 세트 (일반 → 희귀 → 고귀 → 영웅 을 섬 차례로 — 초월은 늘 특수 능력이
 *       있어서 없음) = 세트 312 · 아이템 1,248. 부옵션은 다른 세트와 같음 (빼는 갈래 없음).</li>
 *   <li>2026-12-11 사용자 "갑옷은 몬스터를 잡으면 낮은 확률로 장비 큐브가 나오고 그 큐브를 까면 장비가 나오는 뽑기형식으로 할거임 제작은 안하고 그 다음 안쓰는 장비나
 *       큐브는 장비분해로 골드로 벌수 있음": 몬스터 드랍 = 그 섬의 장비 큐브 ({@link #cubeId} — 쌓임), 열면 {@link #rollCube} (등급 → 세트 → 부위 → 부옵션).
 *       제작은 없음 (craftCost 등을 지움). 장비 분해 = {@link #salvageGold} · {@link #cubeGold} 골드.</li>
 * </ul>
 */
public final class ArmorGear {
    private ArmorGear() {}

    /** 아이템 ID 앞부분 (예전 갑옷과 같음 — 예전은 등급이 ID 에 있음: rpg:armor_str_l40_common_chest) */
    public static final String PREFIX = "rpg:armor_";
    /** 부위 차례 */
    public static final List<String> PIECES = List.of("helmet", "chest", "legs", "boots");

    private static final Rules R = Rules.get();
    private static final Obj CFG = R.root().objOrNull("ARMOR_GEAR");

    /**
     * 컨셉 하나: 키 · 이름 (공격력) · 계열 (attack …) · 주옵션 스탯 · 한 벌 기준값 · 글자 색 · 배지 색 · 설명 · 특수 능력 설정 ·
     * 깡 컨셉인지 (2026-12-11 「무쇠」 — 주옵션 · 특수 능력 없음, 그 부위의 기본 방어력 × (1 + {@link #mainValue} %): stat = defBase 는 글자용)
     */
    public record Concept(String key, String name, String line, String stat, double set, String color, int[] rgb, String desc, Obj ability, boolean raw) {
        public String colored() {
            return color + name;
        }

        public String abilityName() {
            return ability == null ? "" : ability.strOr("name", "");
        }
    }

    /**
     * 섬 하나: 키 (섬 맵 ID) · 섬 이름 · 섬 갑옷 묶음 이름 · 레벨 (착용) · 컨셉 (2026-12-10 스물다섯 + 2026-12-11 깡 하나 — 등급 차례 · 그 안에서 계열 차례) ·
     * 상점에서 파는지 · 몬스터가 장비 큐브를 떨어뜨리는지 · 자리표 그림 · 등급 → 그 등급의 컨셉 다섯 (계열 차례) · 컨셉 → 등급 · 컨셉 → 세트 이름
     * (2026-12-11 제작이 없어져 제작 재료 items 는 뺌)
     */
    public record Island(String key, String name, String set, int level, List<String> concepts, boolean shop, boolean drops, String look,
            Map<String, List<String>> byGrade, Map<String, String> gradeOf, Map<String, String> names) {}

    /** 아이템 하나 (등록 — 섬 × 컨셉 × 부위) */
    public record Def(String id, String island, String concept, String piece) {
        /** 착용 레벨 (섬 레벨) */
        public int level() {
            Island i = ArmorGear.island(island);
            return i == null ? 0 : i.level();
        }
    }

    /** 부옵션 한 줄 */
    public record Sub(String kind, double value) {}

    /** 입은 갑옷 하나 (아이템 + 그 아이템의 등급 · 부옵션 · 강화) */
    public record Worn(Def def, String grade, List<Sub> subs, int enh) {}

    /** 강화 한 번의 비용: 성공 확률 · 강화석 · 빛나는 강화석 (실패해도 단계는 그대로) */
    public record EnhCost(double rate, int stone, int bright) {}

    /** 2026-12-11 장비 큐브를 열어 나온 것 하나: 갑옷 (섬 · 컨셉 · 부위) · 등급 · 굴린 부옵션 */
    public record Roll(Def def, String grade, List<Sub> subs) {}

    private static final List<String> ORDER = new ArrayList<>();
    private static final Map<String, Concept> CONCEPTS = new LinkedHashMap<>();
    private static final Map<String, Island> ISLANDS = new LinkedHashMap<>();
    private static final Map<String, Def> DEFS = new LinkedHashMap<>();

    static {
        if (CFG != null) {
            Obj cs = CFG.obj("concepts");
            for (Object o : CFG.list("order")) {
                String k = (String) o;
                Obj c = cs.obj(k);
                List<Double> rgb = c.numbersOrNull("rgb");
                int[] col = rgb == null ? new int[] {255, 255, 255} : new int[] {rgb.get(0).intValue(), rgb.get(1).intValue(), rgb.get(2).intValue()};
                CONCEPTS.put(k, new Concept(k, c.str("name"), c.strOr("line", ""), c.str("stat"), c.num("set"), c.strOr("color", "§f"), col, c.strOr("desc", ""),
                        c.objOrNull("ability"), c.truthy("raw")));
                ORDER.add(k);
            }
            Obj is = CFG.obj("islands");
            for (String k : is.keys()) {
                Obj i = is.obj(k);
                // sets.<등급> = {컨셉: 세트 이름} (계열 차례) — 한 섬 안에서 컨셉은 한 등급에만
                List<String> concepts = new ArrayList<>();
                Map<String, List<String>> byGrade = new LinkedHashMap<>();
                Map<String, String> gradeOf = new LinkedHashMap<>();
                Map<String, String> names = new LinkedHashMap<>();
                Obj sets = i.obj("sets");
                for (String g : sets.keys()) {
                    Obj row = sets.obj(g);
                    List<String> at = new ArrayList<>();
                    for (String c : row.keys()) {
                        if (!CONCEPTS.containsKey(c) || gradeOf.containsKey(c)) throw new IllegalStateException("ARMOR_GEAR " + k + " " + g + " " + c);
                        at.add(c);
                        concepts.add(c);
                        gradeOf.put(c, g);
                        names.put(c, row.str(c));
                    }
                    byGrade.put(g, List.copyOf(at));
                }
                ISLANDS.put(k, new Island(k, i.str("name"), i.str("set"), (int) i.num("level"), List.copyOf(concepts), i.truthy("shop"),
                        !i.has("drops") || i.truthy("drops"), i.strOr("look", "l0"), Collections.unmodifiableMap(byGrade), Collections.unmodifiableMap(gradeOf),
                        Collections.unmodifiableMap(names)));
            }
            for (Island i : ISLANDS.values()) {
                for (String c : i.concepts()) {
                    for (String p : PIECES) {
                        String id = id(i.key(), c, p);
                        DEFS.put(id, new Def(id, i.key(), c, p));
                    }
                }
            }
        }
    }

    /** 새 갑옷을 쓰는지 (규칙에 ARMOR_GEAR) */
    public static boolean enabled() {
        return CFG != null;
    }

    // ------------------------------------------------------------------ 표

    /** 컨셉 키 (차례대로) */
    public static List<String> concepts() {
        return Collections.unmodifiableList(ORDER);
    }

    public static Concept concept(String key) {
        return key == null ? null : CONCEPTS.get(key);
    }

    /** 계열 키 (공격 · 치명 속도 · 마법 · 생존 · 보상 — 적힌 차례 = 창의 칸 차례) */
    public static List<String> lines() {
        Obj l = CFG == null ? null : CFG.objOrNull("lines");
        return l == null ? List.of() : new ArrayList<>(l.keys());
    }

    /** 계열 이름 ("공격") */
    public static String lineName(String line) {
        Obj l = CFG == null || line == null ? null : CFG.obj("lines").objOrNull(line);
        return l == null ? "" : l.strOr("name", line);
    }

    /** 그 컨셉의 계열 (모르면 "") */
    public static String line(String concept) {
        Concept c = concept(concept);
        return c == null ? "" : c.line();
    }

    /** 그 섬 · 그 등급의 컨셉 (계열 차례로 다섯 — 2026-12-11 그 섬의 깡 세트가 있는 등급은 여섯 · 모르면 빈 목록) */
    public static List<String> sets(String island, String grade) {
        Island i = island(island);
        List<String> l = i == null || grade == null ? null : i.byGrade().get(grade);
        return l == null ? List.of() : l;
    }

    /** 그 세트 (섬 · 컨셉) 의 등급 (없는 세트면 null) */
    public static String gradeOf(String island, String concept) {
        Island i = island(island);
        return i == null || concept == null ? null : i.gradeOf().get(concept);
    }

    /** 그 아이템의 세트 등급 (모르면 일반) */
    public static String gradeOf(Def d) {
        String g = d == null ? null : gradeOf(d.island(), d.concept());
        return g == null ? "common" : g;
    }

    /** 그 섬 · 그 등급에서 그 계열의 컨셉 (없으면 null) */
    public static String lineConcept(String island, String line, String grade) {
        for (String c : sets(island, grade)) if (line(c).equals(line)) return c;
        return null;
    }

    /** 섬 (적힌 차례 — 레벨 차례) */
    public static List<Island> islands() {
        return List.copyOf(ISLANDS.values());
    }

    public static Island island(String key) {
        return key == null ? null : ISLANDS.get(key);
    }

    /** 섬 맵의 섬 ID → 갑옷 섬 (작은 섬은 islandAlias — 없으면 null) */
    public static Island fieldIsland(String fieldId) {
        if (fieldId == null) return null;
        Island i = ISLANDS.get(fieldId);
        if (i != null) return i;
        Obj alias = CFG.objOrNull("islandAlias");
        return alias == null ? null : ISLANDS.get(alias.strOrNull(fieldId));
    }

    /** 등록할 아이템 모두 (섬 → 컨셉 → 부위 차례) */
    public static List<Def> all() {
        return List.copyOf(DEFS.values());
    }

    /** 아이템 ID (rpg:armor_&lt;섬&gt;_&lt;컨셉 — 소문자&gt;_&lt;부위&gt; — 마인크래프트 ID 는 소문자만: critDmg → critdmg) */
    public static String id(String island, String concept, String piece) {
        return PREFIX + island.toLowerCase(java.util.Locale.ROOT) + "_" + concept.toLowerCase(java.util.Locale.ROOT) + "_" + piece;
    }

    /** 이 ID 의 새 갑옷 (아니면 null — 예전 갑옷 ID 도 null) */
    public static Def def(String id) {
        return id == null ? null : DEFS.get(id);
    }

    public static Def def(String island, String concept, String piece) {
        return def(id(island, concept, piece));
    }

    /** 부위 이름 (투구 · 갑옷 · 바지 · 신발 — ARMOR_PIECES) */
    public static String pieceName(String piece) {
        Obj p = R.obj("ARMOR_PIECES").objOrNull(piece);
        return p == null ? piece : p.str("name");
    }

    /**
     * 세트 이름 ("붉은 가시" — 2026-12-04 사용자 "무스펠 갑옷 이런식 말고 붉은 가시 갑옷 이런식으로"). 2026-12-10 세트 = 섬 × 컨셉 (그 섬에서 그 컨셉은 한 등급에만 —
     * islands.*.sets.&lt;등급&gt;.&lt;컨셉&gt;). 없는 세트면 섬의 set
     */
    public static String setName(String island, String concept) {
        Island i = island(island);
        if (i == null) return "";
        String n = concept == null ? null : i.names().get(concept);
        return n != null ? n : i.set();
    }

    /** 같은 것 — 등급은 쓰지 않음 (세트 하나에 이름 하나 · 예전 부르는 곳을 위해 남김) */
    public static String setName(String island, String concept, String grade) {
        return setName(island, concept);
    }

    public static String setName(Def d) {
        return d == null ? "" : setName(d.island(), d.concept());
    }

    /** 같은 것 — 등급은 쓰지 않음 */
    public static String setName(Def d, String grade) {
        return setName(d);
    }

    /** 세트 이름 모두 (섬 → 등급 → 계열 차례 — 섬 12 × 등급 5 × 계열 5 = 300) */
    public static List<String> setNames() {
        List<String> out = new ArrayList<>();
        for (Island i : ISLANDS.values()) for (String c : i.concepts()) out.add(setName(i.key(), c));
        return out;
    }

    /** 부위 몫 (한 벌 = 1) */
    public static double share(String piece) {
        return CFG.obj("pieces").numOr(piece, 0.25);
    }

    public static int gradeIndex(String grade) {
        Grade g = R.grade(grade);
        return g == null ? 0 : g.index();
    }

    /** 등급 ID 차례 (일반 ~ 초월) */
    public static List<String> grades() {
        List<String> out = new ArrayList<>();
        for (Grade g : R.grades()) out.add(g.id());
        return out;
    }

    public static int subCount(String grade) {
        return (int) CFG.obj("subCount").numOr(grade, 0);
    }

    /** 레벨 → 값 (점 사이 직선 — 처음보다 낮으면 처음 값, 끝보다 높으면 끝 값) */
    static double curve(Obj points, double level) {
        double prevL = Double.NaN;
        double prevV = 0;
        for (String k : points.keys()) {
            double l = Double.parseDouble(k);
            double v = points.num(k);
            if (level <= l) {
                if (Double.isNaN(prevL)) return v;
                return prevV + (v - prevV) * (level - prevL) / (l - prevL);
            }
            prevL = l;
            prevV = v;
        }
        return prevV;
    }

    /** 섬 레벨 배율 (40렙 = 1) */
    public static double levelMult(double level) {
        return curve(CFG.obj("levelMult"), level);
    }

    static double gradeMult(String grade) {
        return CFG.obj("gradeMult").numOr(grade, 1);
    }

    /** 0.1 단위 반올림 */
    public static double round1(double x) {
        return Math.round(x * 10) / 10.0;
    }

    static double round2(double x) {
        return Math.round(x * 100) / 100.0;
    }

    // ------------------------------------------------------------------ 주옵션 · 부옵션 · 방어력

    /**
     * 주옵션 값 (그 컨셉의 주옵션 스탯 — 0.1 단위). 깡 컨셉 (2026-12-11 「무쇠」) 은 그 부위의 기본 방어력에 더하는 % (등급 배율 · 강화만 —
     * 섬 레벨 배율 · 부위 몫 없음: 기본 방어력이 이미 레벨 · 부위를 따름)
     */
    public static double mainValue(String concept, double level, String grade, String piece, int enh) {
        Concept c = concept(concept);
        if (c == null) return 0;
        if (c.raw()) return round1(c.set() * gradeMult(grade) * (1 + enhanceBonus(enh)));
        return round1(c.set() * levelMult(level) * gradeMult(grade) * share(piece) * (1 + enhanceBonus(enh)));
    }

    /** 깡 컨셉인지 (주옵션 · 특수 능력 없음 — 기본 방어력이 높음) */
    public static boolean raw(String concept) {
        Concept c = concept(concept);
        return c != null && c.raw();
    }

    public static boolean raw(Def d) {
        return d != null && raw(d.concept());
    }

    public static double mainValue(Def d, String grade, int enh) {
        return mainValue(d.concept(), d.level(), grade, d.piece(), enh);
    }

    public static double mainValue(Worn w) {
        return mainValue(w.def(), w.grade(), w.enh());
    }

    /** 부옵션 종류 (풀 — 적힌 차례) */
    public static List<String> subKinds() {
        return new ArrayList<>(CFG.obj("subs").keys());
    }

    /** 부옵션 한 줄의 범위 [최소, 최대] (그 레벨) */
    public static double[] subRange(String kind, double level) {
        List<Double> r = CFG.obj("subs").numbersOrNull(kind);
        if (r == null) return new double[] {0, 0};
        double m = levelMult(level);
        return new double[] {round1(r.get(0) * m), round1(r.get(1) * m)};
    }

    /**
     * 2026-12-23 부옵션의 굴림 % (사용자 "모든 부옵션도 랜덤한 %를 부여해서 능력치도 다 다르게"): 값이 그 레벨 범위 [최소, 최대] 의 어디인지 0 ~ 100%
     * (범위 밖 — 운영자가 정한 값 — 은 0 · 100 으로)
     */
    public static int rollPct(double value, double[] range) {
        if (range == null || range.length < 2 || range[1] <= range[0]) return 100;
        return (int) Math.round(Math.max(0, Math.min(1, (value - range[0]) / (range[1] - range[0]))) * 100);
    }

    /** 설명 줄 끝의 굴림 % (" §8(73%)" — 100% 는 금색) */
    public static String rollTag(double value, double[] range) {
        int p = rollPct(value, range);
        return (p >= 100 ? " §6(" : " §8(") + p + "%)";
    }

    /** 부옵션을 굴림 (등급 수만큼 — 2026-12-28 부터 같은 부옵션이 여러 줄 나올 수 있음, 0.1 단위 · 최소 0.1) */
    public static List<Sub> rollSubs(double level, String grade, DoubleSupplier rng) {
        return rollSubs(level, grade, null, rng);
    }

    /** 그 부위의 부옵션 (주옵션과 같은 갈래는 부옵션으로 나오지 않음 — 2026-12-04 사용자 "부옵션하고 주옵션 경계를 확실히 나누고") */
    public static List<Sub> rollSubs(Def d, String grade, DoubleSupplier rng) {
        Concept c = d == null ? null : concept(d.concept());
        return rollSubs(d == null ? 0 : d.level(), grade, c == null || c.raw() ? null : c.stat(), rng); // 깡 컨셉은 주옵션이 없어 빼는 갈래도 없음
    }

    /** 주옵션과 같은 갈래의 부옵션 (부옵션에서 뺌): 공격력 % · 깡 공격력, 체력 · 체력 %, 방어력 · 방어력 % — 나머지는 그 스탯 하나 */
    public static List<String> family(String stat) {
        if (stat == null) return List.of();
        return switch (stat) {
            case "atk", "atkFlat" -> List.of("atk", "atkFlat");
            case "hp", "hpPct" -> List.of("hp", "hpPct");
            case "def", "defPct" -> List.of("def", "defPct");
            default -> List.of(stat);
        };
    }

    /** exclude = 그 부위의 주옵션 스탯 (그 갈래 전부 뽑지 않음 — 없으면 null) */
    public static List<Sub> rollSubs(double level, String grade, String exclude, DoubleSupplier rng) {
        int n = subCount(grade);
        List<String> pool = subKinds();
        pool.removeAll(family(exclude));
        List<Sub> out = new ArrayList<>();
        for (int i = 0; i < n && !pool.isEmpty(); i++) {
            // 2026-12-28 같은 부옵션이 여러 줄 나올 수 있음 (사용자 "치명타 피해가 하나 있으면 다른 부옵션에는 치명타 피해가 안나오는거 같던데 나오게 해줘" —
            // 줄마다 풀에서 다시 뽑음, 값은 반으로 쪼갬: rules_more ARMOR_GEAR.subs)
            String k = pool.get(Math.min(pool.size() - 1, (int) Math.floor(rng.getAsDouble() * pool.size())));
            double[] r = subRange(k, level);
            out.add(new Sub(k, Math.max(0.1, round1(r[0] + (r[1] - r[0]) * rng.getAsDouble()))));
        }
        return out;
    }

    /** 한 부위의 기본 방어력 (정수) */
    public static int defense(double level, String grade, String piece) {
        Obj d = CFG.obj("defense");
        double set = curve(d.obj("set"), level);
        return (int) Math.round(set * share(piece) * (1 + d.numOr("gradeStep", 0) * gradeIndex(grade)));
    }

    /** 그 아이템의 기본 방어력 (강화 0) */
    public static int defense(Def d, String grade) {
        return defense(d, grade, 0);
    }

    /** 그 아이템의 기본 방어력: 깡 컨셉 (2026-12-11 「무쇠」) 은 × (1 + {@link #mainValue} % — 강화하면 그 덤이 오름), 나머지는 강화와 무관 */
    public static int defense(Def d, String grade, int enh) {
        int base = defense(d.level(), grade, d.piece());
        return raw(d) ? (int) Math.round(base * (1 + mainValue(d, grade, enh) / 100)) : base;
    }

    public static int defense(Worn w) {
        return defense(w.def(), w.grade(), w.enh());
    }

    /** 방어력의 받는 피해 감소 (0 ~ max) */
    public static double reduction(double defense) {
        Obj d = CFG.obj("defense");
        if (!(defense > 0)) return 0;
        return Math.min(d.numOr("max", 0.9), defense / (defense + d.numOr("k", 50)));
    }

    /** 입은 것의 주옵션 + 부옵션 합 (스탯 → 값) */
    public static Map<String, Double> totals(List<Worn> worn) {
        Map<String, Double> out = new LinkedHashMap<>();
        for (Worn w : worn) {
            Concept c = concept(w.def().concept());
            if (c == null) continue;
            if (!c.raw()) out.merge(c.stat(), mainValue(w), Double::sum); // 깡 컨셉의 덤은 그 부위의 기본 방어력에 (defense)
            for (Sub s : w.subs()) out.merge(s.kind(), s.value(), Double::sum);
        }
        out.replaceAll((k, v) -> round1(v));
        return out;
    }

    /** 입은 것의 방어력: (기본 방어력 합 + 방어력 (깡)) × (1 + 방어력 % ÷ 100) — totals 는 {@link #totals} */
    public static double defenseTotal(List<Worn> worn, Map<String, Double> totals) {
        double base = 0;
        for (Worn w : worn) base += defense(w);
        double flat = totals.getOrDefault("def", 0.0);
        double pct = totals.getOrDefault("defPct", 0.0);
        return Math.max(0, (base + flat) * (1 + pct / 100));
    }

    /** 초월 특수 능력: 컨셉 → 입은 초월 부위 수 */
    public static Map<String, Integer> abilityPieces(List<Worn> worn) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (Worn w : worn) if ("transcend".equals(w.grade())) out.merge(w.def().concept(), 1, Integer::sum);
        return out;
    }

    /** 특수 능력 설정 값 (한 부위) */
    public static double ability(String concept, String key) {
        Concept c = concept(concept);
        return c == null || c.ability() == null ? 0 : c.ability().numOr(key, 0);
    }

    /** 2026-12-10 새 주옵션의 셈 값 (mechanics — 회피 상한 dodgeCap · 흡혈 stealSecs · 재생 regenSecs · 보호막 shieldSecs · 가시 thornsCd, 없으면 def) */
    public static double mechanic(String key, double def) {
        Obj m = CFG == null ? null : CFG.objOrNull("mechanics");
        return m == null ? def : m.numOr(key, def);
    }

    // ------------------------------------------------------------------ 글자

    /** 스탯 이름이 있는 옵션 종류 모두 (stats — 주옵션 · 부옵션 · 능력에 쓰는 것, 적힌 차례 — 2026-12-23 운영자 부옵션 명령어가 고를 수 있는 것) */
    public static List<String> statKinds() {
        return new ArrayList<>(CFG.obj("stats").keys());
    }

    public static String statName(String kind) {
        Obj s = CFG.obj("stats").objOrNull(kind);
        return s == null ? kind : s.str("name");
    }

    public static String unit(String kind) {
        Obj s = CFG.obj("stats").objOrNull(kind);
        return s == null ? "" : s.strOr("unit", "");
    }

    /** "+4.2%" · "+12" · "+1.5%p". 2026-12-24 공격력 (깡) · 체력 (깡) 은 적힌 값 × 레벨 계수 (Units.flat — 그 아이템 레벨: lore 가 정함) */
    public static String fmt(String kind, double v) {
        if (Units.on() && hpUnit(kind)) return (v >= 0 ? "+" : "") + Units.flatText(v, Js.str(round1(v)));
        return (v >= 0 ? "+" : "") + Js.str(round1(v)) + unit(kind);
    }

    /** 2026-12-23 체력 단위의 스탯인지 (공격력 깡 · 체력 깡 — 보일 때 ×Units.HP) */
    public static boolean hpUnit(String kind) {
        return "atkFlat".equals(kind) || "hp".equals(kind);
    }

    /** "공격력 +4.2%" */
    public static String line(String kind, double v) {
        return statName(kind) + " " + fmt(kind, v);
    }

    /** 특수 능력 글 (부위 수 n — 값은 n 배) */
    public static String abilityText(String concept, int n) {
        Concept c = concept(concept);
        if (c == null || c.ability() == null) return "";
        Obj a = c.ability();
        java.util.function.Function<String, String> v = k -> Js.str(round1(a.numOr(k, 0) * n));
        java.util.function.Function<String, String> f = k -> Js.str(a.numOr(k, 0));
        // 2026-12-04 사용자 "특수능력 설명에서 한번 더에서 끝내지 말고 문장을 끝내": 모두 끝난 문장 (…니다.)
        return switch (concept) {
            case "atk" -> "최대 체력이 " + v.apply("hpCut") + "% 줄어드는 대신 공격력이 " + v.apply("atk") + "% 오릅니다.";
            case "crit" -> a.numOr("critDmg", 0) > 0
                    ? "피해를 주면 " + f.apply("secs") + "초 동안 치명타 확률이 " + v.apply("crit") + "%p, 치명타 피해가 " + v.apply("critDmg") + "% 오릅니다."
                    : "피해를 주면 " + f.apply("secs") + "초 동안 치명타 확률이 " + v.apply("crit") + "%p 오릅니다.";
            case "critDmg" -> "치명타를 맞히면 " + f.apply("secs") + "초 동안 치명타 피해가 " + v.apply("critDmg") + "% 오르며, " + f.apply("stacks") + "번까지 쌓입니다.";
            case "hp" -> f.apply("every") + "초마다 최대 체력의 " + v.apply("heal") + "%를 회복합니다.";
            case "def" -> "피해를 입으면 " + f.apply("secs") + "초 동안 받는 피해가 " + v.apply("cut") + "% 줄며, " + f.apply("stacks") + "번까지 쌓입니다.";
            case "drop" -> "몬스터를 잡으면 " + v.apply("chance") + "% 확률로 전리품을 한 번 더 얻습니다.";
            case "raid" -> "보스를 잡으면 " + v.apply("chance") + "% 확률로 보상 아이템을 한 번 더 받습니다.";
            case "exp" -> "몬스터를 잡으면 " + v.apply("chance") + "% 확률로 경험치를 " + f.apply("mult") + "배로 얻습니다.";
            case "aspd" -> "평타를 " + f.apply("every") + "번 칠 때마다 " + f.apply("secs") + "초 동안 공격 속도가 " + v.apply("aspd") + "% 오릅니다.";
            default -> a.has("text") ? fill(a, v) : "";
        };
    }

    /**
     * 2026-12-10 능력 글의 틀 (ability.text — 새 컨셉 열다섯): {키} = 그 값 그대로, {키*} = 부위 수만큼 커지는 값 (scaled 가 그 자리 글자를 만듦 —
     * n 배 값 또는 1 ~ 4부위 단계)
     */
    static String fill(Obj a, java.util.function.Function<String, String> scaled) {
        String t = a.strOr("text", "");
        StringBuilder b = new StringBuilder();
        int i = 0;
        while (i < t.length()) {
            int open = t.indexOf('{', i);
            int close = open < 0 ? -1 : t.indexOf('}', open);
            if (open < 0 || close < 0) {
                b.append(t, i, t.length());
                break;
            }
            b.append(t, i, open);
            String key = t.substring(open + 1, close);
            if (key.endsWith("*")) b.append(scaled.apply(key.substring(0, key.length() - 1)));
            else b.append(Js.str(a.numOr(key, 0)));
            i = close + 1;
        }
        return b.toString();
    }

    /** 같은 능력 초월 부위 최대 (투구 · 갑옷 · 바지 · 신발) */
    public static final int MAX_PIECES = 4;

    /**
     * 특수 능력 글 — 부위 수만큼 커지는 값은 1 ~ 4부위 단계로 ("5/10/15/20%"). 2026-12-04 사용자 (단계 값 5/10/15/20% — "지금 입은 부위 수의 값만 밝은 색,
     * 나머지 회색"): worn = 보는 사람이 입은 같은 능력 초월 부위 수 → 그 단계만 노랑 굵게 · 나머지 회색 (0 이면 모두 회색), -1 (모름 — 상점 · 제작 미리 보기) 이면
     * 모두 base 색. base = 이 글의 바탕 색 (단계 뒤에 다시).
     */
    public static String abilitySteps(String concept, int worn, String base) {
        Concept c = concept(concept);
        if (c == null || c.ability() == null) return "";
        Obj a = c.ability();
        java.util.function.Function<String, String> st = k -> steps(a.numOr(k, 0), worn, base);
        java.util.function.Function<String, String> f = k -> Js.str(a.numOr(k, 0));
        return base + switch (concept) {
            case "atk" -> a.numOr("hpCut", 0) == a.numOr("atk", 0)
                    ? "최대 체력이 " + st.apply("hpCut") + "% 줄고, 그만큼 공격력이 오릅니다."
                    : "최대 체력이 " + st.apply("hpCut") + "% 줄어드는 대신 공격력이 " + st.apply("atk") + "% 오릅니다.";
            case "crit" -> a.numOr("critDmg", 0) > 0
                    ? "피해를 주면 " + f.apply("secs") + "초 동안 치명타 확률이 " + st.apply("crit") + "%p, 치명타 피해가 " + st.apply("critDmg") + "% 오릅니다."
                    : "피해를 주면 " + f.apply("secs") + "초 동안 치명타 확률이 " + st.apply("crit") + "%p 오릅니다.";
            case "critDmg" -> "치명타를 맞히면 " + f.apply("secs") + "초 동안 치명타 피해가 " + st.apply("critDmg") + "% 오르며, " + f.apply("stacks") + "번까지 쌓입니다.";
            case "hp" -> f.apply("every") + "초마다 최대 체력의 " + st.apply("heal") + "%를 회복합니다.";
            case "def" -> "피해를 입으면 " + f.apply("secs") + "초 동안 받는 피해가 " + st.apply("cut") + "% 줄며, " + f.apply("stacks") + "번까지 쌓입니다.";
            case "drop" -> "몬스터를 잡으면 " + st.apply("chance") + "% 확률로 전리품을 한 번 더 얻습니다.";
            case "raid" -> "보스를 잡으면 " + st.apply("chance") + "% 확률로 보상 아이템을 한 번 더 받습니다.";
            case "exp" -> "몬스터를 잡으면 " + st.apply("chance") + "% 확률로 경험치를 " + f.apply("mult") + "배로 얻습니다.";
            case "aspd" -> "평타를 " + f.apply("every") + "번 칠 때마다 " + f.apply("secs") + "초 동안 공격 속도가 " + st.apply("aspd") + "% 오릅니다.";
            default -> a.has("text") ? fill(a, st) : "";
        };
    }

    /** "5/10/15/20" (한 부위 값 × 1 ~ 4) — worn 단계만 §e§l, 나머지 §7 (worn &lt; 0 이면 모두 base), 사이 "/" 는 §8, 끝에 base 색 */
    static String steps(double per, int worn, String base) {
        StringBuilder b = new StringBuilder();
        for (int i = 1; i <= MAX_PIECES; i++) {
            if (i > 1) b.append("§8/");
            b.append(worn < 0 ? base : i == worn ? "§e§l" : "§7").append(Js.str(round1(per * i)));
        }
        return b.append(base).toString();
    }

    public static String gradeColor(String grade, boolean dark) {
        Grade g = R.grade(grade);
        return g == null ? (dark ? "§0" : "§f") : dark ? g.dark() : g.color();
    }

    public static String gradeName(String grade) {
        Grade g = R.grade(grade);
        return g == null ? grade : g.name();
    }

    /** 이름: "+7 붉은 가시 투구" (세트 이름 · 등급 색 — dark = 밝은 바탕용 · 섬 · 컨셉 · 레벨은 설명 첫 줄) */
    public static String name(Def d, String grade, int enh, boolean dark) {
        return gradeColor(grade, dark) + (enh > 0 ? "+" + enh + " " : "") + setName(d) + " " + pieceName(d.piece());
    }

    /** 설명의 칸 나눔 줄 */
    static final String RULE = "§r§8──────────────";

    /**
     * 아이템 설명 (색 있는 줄 — 어두운 바탕). 2026-12-04 사용자 "부옵션하고 주옵션 경계를 확실히 나누고": 칸마다 나눔 줄 · 머리 줄 —
     * 주옵션 (금색 · 굵게 · ◆) / 부옵션 (회색 · 작은 점) / 초월 특수 능력 / 방어력 · 요구 레벨 · 강화
     */
    public static List<String> lore(Def d, String grade, List<Sub> subs, int enh) {
        return lore(d, grade, subs, enh, -1);
    }

    /** worn = 보는 사람이 입은 같은 특수 능력 초월 부위 수 (단계 값에서 그 단계만 밝게 — 모르면 -1) */
    public static List<String> lore(Def d, String grade, List<Sub> subs, int enh, int worn) {
        return lore(d, grade, subs, enh, worn, false);
    }

    /**
     * fixed = 부옵션이 정해진 아이템 (2026-12-23 운영자 부옵션 명령어 — 빈 목록이면 부옵션 없는 갑옷: 부옵션 칸을 그리지 않음). false 면 빈 목록 = 아직 굴리지 않은
     * 견본 ("얻을 때 N개 굴림" — 상점 · 창작 탭)
     */
    public static List<String> lore(Def d, String grade, List<Sub> subs, int enh, int worn, boolean fixed) {
        // 2026-12-24 보이는 단위 = 이 갑옷 레벨 (Units — 깡 공격력 · 깡 체력 부옵션)
        return Units.at(d.level(), () -> lore0(d, grade, subs, enh, worn, fixed));
    }

    private static List<String> lore0(Def d, String grade, List<Sub> subs, int enh, int worn, boolean fixed) {
        List<String> out = new ArrayList<>();
        Concept c = concept(d.concept());
        Island i = island(d.island());
        if (c == null || i == null) return out;
        // 2026-12-22 사용자 "갑옷 같은 곳에 없음(희귀부터 등급마다 하나씩) 이런 TMI 들 없애 가독성 떨어져": 머리 줄의 (N렙) · 괄호 풀이 · 부옵션 없음 줄 · 강화 배율 줄을 뺌
        // (강화 단계는 이름의 +N, 값은 이미 강화를 넣은 숫자 · 요구 레벨은 끝 줄)
        out.add("§r§7" + i.name() + " · " + pieceName(d.piece()) + " · " + gradeColor(grade, false) + gradeName(grade));
        out.add(RULE);
        // 2026-12-04 사용자 "주옵션 왼쪽에 있는 컨셉 없애고 부옵션 왼쪽에 4줄 글도 지워 … 그 아래 부위끼리 더해짐 없애": 머리 줄은 "주옵션" · "부옵션" 만
        // 2026-12-11 깡 컨셉 (「무쇠」): 주옵션 자리에 "깡 방어" — 무기의 깡공 컨셉과 같은 모양 (WeaponConcepts.lore)
        out.add(c.raw() ? "§r§6§l깡 방어" : "§r§6§l주옵션");
        out.add("§r§e  ◆ §l" + line(c.stat(), mainValue(d, grade, enh)));
        if (!subs.isEmpty() || !fixed && subCount(grade) > 0) {
            out.add(RULE);
            out.add("§r§3부옵션");
            if (subs.isEmpty()) out.add("§r§8  얻을 때 " + subCount(grade) + "개 굴림");
            else for (Sub s : subs) out.add("§r§8  · §7" + statName(s.kind()) + " §f" + fmt(s.kind(), s.value()) + rollTag(s.value(), subRange(s.kind(), d.level())));
        }
        if ("transcend".equals(grade) && c.ability() != null) {
            out.add(RULE);
            out.add("§r§c§l특수 능력§r§8 │ §c「" + c.abilityName() + "」");
            out.add("§r  " + abilitySteps(d.concept(), worn, "§f"));
        }
        out.add(RULE);
        out.add("§r§7방어력 §f" + defense(d, grade, enh) + "§8 · §7요구 레벨 §f" + d.level());
        return out;
    }

    /** 착용에 모자란 것 ("레벨 40" — 없으면 빈 목록) */
    public static List<String> lack(Def d, double reqLevel) {
        return reqLevel < d.level() ? List.of("레벨 " + d.level()) : List.of();
    }

    // ------------------------------------------------------------------ 강화 (상한 없음)

    private static Obj enh() {
        return CFG.obj("enhance");
    }

    /** 강화 배율 (n 단계 — 주옵션 × (1 + 이 값)): +10 까지 무기와 같음, 그 뒤 단계마다 bonusStep */
    public static double enhanceBonus(int n) {
        if (n <= 0 || CFG == null) return 0;
        List<Double> b = enh().numbersOrNull("bonus");
        int last = b.size() - 1;
        if (n <= last) return b.get(n);
        return round2(b.get(last) + enh().num("bonusStep") * (n - last));
    }

    /** n → n + 1 강화 비용 (등급 배수 · 올림) */
    public static EnhCost enhanceCost(int n, String grade) {
        Obj e = enh();
        List<Double> rate = e.numbersOrNull("rate");
        List<Double> stone = e.numbersOrNull("stone");
        List<Double> bright = e.numbersOrNull("bright");
        int last = rate.size() - 1;
        double r;
        double st;
        double br;
        if (n <= last) {
            r = rate.get(n);
            st = stone.get(n);
            br = bright.get(n);
        } else {
            int over = n - last;
            r = Enhance.rateAfter(rate.get(last), over, e.num("rateMul"), e.num("rateMin")); // 2027-01-02 무기와 같은 셈 (단계마다 희박해짐)
            st = stone.get(last) + over;
            br = bright.get(last) + Math.ceil(over / 2.0);
        }
        double k = e.obj("gradeCost").numOr(grade, 1);
        return new EnhCost(r, (int) Math.ceil(st * k - 1e-9), (int) Math.ceil(br * k - 1e-9));
    }

    /** 이 단계부터 성공하면 서버 전체 알림 */
    public static int enhanceAnnounceFrom() {
        return (int) enh().numOr("announceFrom", 10);
    }

    // ------------------------------------------------------------------ 드랍 · 제작 · 상점

    /** 몬스터를 잡을 때 갑옷이 나올 확률 (드랍 확률 옵션을 곱하기 전) */
    public static double dropChance() {
        return CFG.obj("drop").num("chance");
    }

    /** 등급 굴림 (drop.grades 무게) */
    public static String rollGrade(DoubleSupplier rng) {
        Obj g = CFG.obj("drop").obj("grades");
        double sum = 0;
        for (String k : g.keys()) sum += g.num(k);
        double x = rng.getAsDouble() * sum;
        String last = "common";
        for (String k : g.keys()) {
            last = k;
            x -= g.num(k);
            if (x < 0) return k;
        }
        return last;
    }

    /** 등급 무게 (몫 — 합 1) */
    public static double gradeWeight(String grade) {
        Obj g = CFG.obj("drop").obj("grades");
        double sum = 0;
        for (String k : g.keys()) sum += g.num(k);
        return sum > 0 ? g.numOr(grade, 0) / sum : 0;
    }

    /** 드랍을 알릴 등급인지 (이 등급 이상 — 빛기둥 · 채팅) */
    public static boolean announces(String grade) {
        return gradeIndex(grade) >= gradeIndex(CFG.obj("drop").strOr("announceFrom", "hero"));
    }

    /**
     * 몬스터 갑옷 드랍의 섬: 잡은 자리의 섬 (섬 맵 ID — {@link #fieldIsland}, 드랍이 있는 섬), 아니면 몬스터 레벨 이하에서 가장 높은 드랍 섬 (없으면 가장 낮은 드랍 섬)
     */
    public static Island dropIsland(String fieldId, double monsterLevel) {
        Island at = fieldIsland(fieldId);
        if (at != null && at.drops()) return at;
        Island best = null;
        Island lowest = null;
        for (Island i : ISLANDS.values()) {
            if (!i.drops()) continue;
            if (lowest == null || i.level() < lowest.level()) lowest = i;
            if (i.level() <= monsterLevel && (best == null || i.level() > best.level())) best = i;
        }
        return best != null ? best : lowest;
    }

    /** 몬스터 갑옷 드랍의 컨셉: 그 섬 · 그 등급의 세트 (다섯 — 깡 세트가 있는 등급은 여섯) 가운데 하나 (없으면 null) */
    public static String rollConcept(Island island, String grade, DoubleSupplier rng) {
        List<String> l = island == null ? List.<String>of() : sets(island.key(), grade);
        if (l.isEmpty()) return null;
        return l.get(Math.min(l.size() - 1, (int) Math.floor(rng.getAsDouble() * l.size())));
    }

    /** 레벨이 maxLevel 이하로 가장 높은 섬 (없으면 가장 낮은 섬 — 같은 레벨이면 뒤에 적힌 섬) — 예전 갑옷 바꾸기 · 왕실 퀘스트 */
    public static Island islandAtMost(double maxLevel) {
        Island best = null;
        Island lowest = null;
        for (Island i : ISLANDS.values()) {
            if (lowest == null || i.level() < lowest.level()) lowest = i;
            if (i.level() <= maxLevel && (best == null || i.level() >= best.level())) best = i;
        }
        return best != null ? best : lowest;
    }

    /** 상점이 파는 섬 (상점 레벨 이하에서 가장 높은 shop 섬 — 없으면 가장 낮은 shop 섬) */
    public static Island shopIsland(double shopLevel) {
        Island best = null;
        Island lowest = null;
        for (Island i : ISLANDS.values()) {
            if (!i.shop()) continue;
            if (lowest == null || i.level() < lowest.level()) lowest = i;
            if (i.level() <= shopLevel && (best == null || i.level() >= best.level())) best = i;
        }
        return best != null ? best : lowest;
    }

    // ------------------------------------------------------------------ 장비 큐브 · 장비 분해 (2026-12-11)

    /** 장비 큐브 아이템 ID 앞부분 (rpg:gear_cube_<섬>) */
    public static final String CUBE_PREFIX = "rpg:gear_cube_";

    private static Obj cube() {
        return CFG.objOrNull("cube");
    }

    /** 장비 큐브가 있는 섬 (몬스터가 큐브를 떨어뜨리는 섬 — 섬 차례) */
    public static List<Island> cubeIslands() {
        List<Island> out = new ArrayList<>();
        if (CFG == null || cube() == null) return out;
        for (Island i : ISLANDS.values()) if (i.drops()) out.add(i);
        return out;
    }

    /** 그 섬의 장비 큐브 아이템 ID */
    public static String cubeId(String island) {
        return CUBE_PREFIX + island;
    }

    /**
     * 2026-12-23 등급 큐브 (사용자 "일반 박스, 희귀 박스, 등등 초월 박스 이런식으로 나눠서 해당하는 등급의 박스를 열면 그 등급에 맞게 나오게 할거임 그래서 큐브 분해를
     * 둔거임" · "드랍떄 일반 장비 상자가 62 희귀 장비 상자가 25 고귀가 9 영웅이 3.5 초월이 0.5% 보스는 상자를 많이 줌 %는 똑같이"): 등급은 떨어질 때 굴림 (drop.grades
     * 무게 — {@link #rollGrade}), 열면 그 등급의 갑옷. 아이템 ID rpg:gear_cube_&lt;섬&gt;_&lt;등급&gt; (grade 가 null 이면 예전 큐브 — 열 때 등급을 굴림)
     */
    public static String cubeId(String island, String grade) {
        return grade == null ? cubeId(island) : CUBE_PREFIX + island + "_" + grade;
    }

    /** 큐브가 있는 등급 (드랍 무게가 있는 등급 — 등급 차례) */
    public static List<String> cubeGrades() {
        List<String> out = new ArrayList<>();
        if (CFG == null || cube() == null) return out;
        for (String g : grades()) if (gradeWeight(g) > 0) out.add(g);
        return out;
    }

    /** 장비 큐브 아이템 ID → 등급 (2026-12-23 등급 큐브 — 예전 큐브 · 큐브가 아니면 null) */
    public static String cubeGrade(String itemId) {
        if (itemId == null || !itemId.startsWith(CUBE_PREFIX) || cube() == null) return null;
        String rest = itemId.substring(CUBE_PREFIX.length());
        int u = rest.lastIndexOf('_');
        if (u <= 0) return null;
        Island i = ISLANDS.get(rest.substring(0, u));
        String g = rest.substring(u + 1);
        return i != null && i.drops() && cubeGrades().contains(g) ? g : null;
    }

    /** 장비 큐브 아이템 ID → 섬 (예전 큐브 · 등급 큐브 — 큐브가 아니면 null) */
    public static Island cubeIsland(String itemId) {
        if (itemId == null || !itemId.startsWith(CUBE_PREFIX) || cube() == null) return null;
        String rest = itemId.substring(CUBE_PREFIX.length());
        Island i = ISLANDS.get(rest);
        if (i == null && cubeGrade(itemId) != null) i = ISLANDS.get(rest.substring(0, rest.lastIndexOf('_')));
        return i != null && i.drops() ? i : null;
    }

    /** 큐브 이름 ("사막 섬 장비 큐브") */
    public static String cubeName(Island island) {
        return island.name() + " " + cube().strOr("name", "장비 큐브");
    }

    /** 2026-12-23 큐브 이름 ("사막 섬 희귀 장비 큐브" — 색 없이, grade 가 null 이면 예전 큐브) */
    public static String cubeName(Island island, String grade) {
        return grade == null ? cubeName(island) : island.name() + " " + gradeName(grade) + " " + cube().strOr("name", "장비 큐브");
    }

    /** 2026-12-23 큐브 이름 (색 있음 — 섬은 노랑 · 등급 낱말부터 등급 색, dark = 밝은 바탕용 색) */
    public static String cubeTitle(Island island, String grade, boolean dark) {
        String head = dark ? "§0" : "§e";
        if (grade == null) return head + cubeName(island);
        return head + island.name() + " " + gradeColor(grade, dark) + gradeName(grade) + " " + cube().strOr("name", "장비 큐브");
    }

    /** 웅크리고 우클릭 한 번에 여는 큐브 수 */
    public static int cubeMulti() {
        Obj c = cube();
        return c == null ? 1 : (int) Math.max(1, c.numOr("multi", 10));
    }

    /** 열기 연출 틱 (큐브가 떠서 돌다가 터질 때까지) */
    public static int cubeOpenTicks() {
        Obj c = cube();
        return c == null ? 26 : (int) Math.max(8, c.numOr("openTicks", 26));
    }

    // ---- 큐브 자동분해 (2026-12-12 사용자 "큐브 자동분해 … 한번 누르면 일반등급이하 분해 한번 더 누르면 희귀 등급 이하 분해 이런식으로 쭉쭉")

    /**
     * 자동분해의 가장 높은 단계 (규칙 cube.autoSalvage = 고를 수 있는 가장 높은 등급 — "hero" 면 4: 1 일반 이하 · 2 희귀 이하 · 3 고귀 이하 · 4 영웅 이하).
     * 0 = 자동분해 없음 (규칙이 없거나 장비 분해가 없음). 그 위 등급 (초월) 은 어떤 단계에서도 가방으로
     */
    public static int autoSalvageMax() {
        Obj c = CFG == null ? null : cube();
        String top = c == null || !salvageEnabled() ? null : c.strOrNull("autoSalvage");
        int i = top == null ? -1 : grades().indexOf(top);
        return i < 0 ? 0 : i + 1;
    }

    /** 단계를 범위 안으로 (0 ~ {@link #autoSalvageMax}) */
    public static int autoSalvageClamp(int step) {
        return Math.max(0, Math.min(autoSalvageMax(), step));
    }

    /** 단추를 한 번 누른 다음 단계: 꺼짐 → 일반 이하 → 희귀 이하 → … → 가장 높은 단계 → 꺼짐 */
    public static int autoSalvageNext(int step) {
        int max = autoSalvageMax();
        return max <= 0 || step >= max || step < 0 ? 0 : step + 1;
    }

    /** 그 단계에서 이 등급의 갑옷이 큐브에서 나오면 바로 분해되는지 (단계 n = 등급 순번 n - 1 이하) */
    public static boolean autoSalvages(int step, String grade) {
        int s = autoSalvageClamp(step);
        int g = grades().indexOf(grade);
        return s > 0 && g >= 0 && g < s;
    }

    /** 단계의 가장 높은 등급 ("rare" — 꺼짐이면 null) */
    public static String autoSalvageGrade(int step) {
        int s = autoSalvageClamp(step);
        return s <= 0 ? null : grades().get(s - 1);
    }

    /** 단계 이름 (색 있음): "꺼짐" · "일반 이하" · "희귀 이하" … (dark = 밝은 바탕용 색) */
    public static String autoSalvageLabel(int step, boolean dark) {
        String g = autoSalvageGrade(step);
        return g == null ? (dark ? "§8꺼짐" : "§7꺼짐") : gradeColor(g, dark) + gradeName(g) + " 이하";
    }

    /**
     * 큐브 하나를 엶: 등급 (drop.grades 무게) → 그 섬 · 그 등급의 세트 (다섯 · 깡 세트가 있는 등급은 여섯) 가운데 하나 → 부위 넷 가운데 하나 → 부옵션 (등급 수만큼). 굴릴 수 없으면 null
     */
    public static Roll rollCube(Island island, DoubleSupplier rng) {
        return island == null ? null : rollCube(island, rollGrade(rng), rng);
    }

    /** 2026-12-23 등급 큐브를 엶: 그 등급 그대로 → 그 섬 · 그 등급의 세트 가운데 하나 → 부위 → 부옵션 (grade 가 null 이면 예전 큐브 — 등급을 굴림) */
    public static Roll rollCube(Island island, String grade, DoubleSupplier rng) {
        if (island == null) return null;
        if (grade == null) return rollCube(island, rng);
        String concept = rollConcept(island, grade, rng);
        if (concept == null) return null;
        String piece = PIECES.get(Math.min(PIECES.size() - 1, (int) Math.floor(rng.getAsDouble() * PIECES.size())));
        Def d = def(island.key(), concept, piece);
        return d == null ? null : new Roll(d, grade, rollSubs(d, grade, rng));
    }

    /** 2026-12-23 큐브 설명 — 등급 큐브: 섬 · 요구 레벨 · 나오는 등급 · 여는 법 (grade 가 null 이면 예전 큐브의 설명) */
    public static List<String> cubeLore(Island island, String grade) {
        if (grade == null || island == null) return cubeLore(island);
        List<String> out = new ArrayList<>();
        out.add("§r§7" + island.name() + " 갑옷 하나 · 착용 " + island.level() + "렙");
        out.add(RULE);
        out.add("§r" + gradeColor(grade, false) + gradeName(grade) + " 등급§r§7 갑옷이 나옵니다");
        out.add(RULE);
        out.add("§r§e우클릭: 열기 §8· §e웅크리고 우클릭: " + cubeMulti() + "개 한 번에");
        return out;
    }

    /** 큐브 설명 (색 있는 줄): 섬 · 요구 레벨 · 등급 확률 · 여는 법 · 분해 골드 */
    public static List<String> cubeLore(Island island) {
        List<String> out = new ArrayList<>();
        if (island == null) return out;
        // 2026-12-22 사용자 "TMI 들 없애 가독성 떨어져": 괄호 풀이 · 여는 때 정해짐 · 분해 골드 · 자동분해 안내 줄을 뺌 (섬 · 등급 확률 · 여는 법만)
        out.add("§r§7" + island.name() + " 갑옷 하나 · 착용 " + island.level() + "렙");
        out.add(RULE);
        StringBuilder odds = new StringBuilder("§r");
        int n = 0;
        for (String g : grades()) {
            double w = gradeWeight(g) * 100;
            if (w <= 0) continue;
            if (n == 3) {
                out.add(odds.toString());
                odds = new StringBuilder("§r");
            } else if (n > 0) {
                odds.append("§8 · ");
            }
            odds.append(gradeColor(g, false)).append(gradeName(g)).append("§r§7 ").append(Js.str(round2(w))).append("%");
            n++;
        }
        out.add(odds.toString());
        out.add(RULE);
        out.add("§r§e우클릭: 열기 §8· §e웅크리고 우클릭: " + cubeMulti() + "개 한 번에");
        return out;
    }

    private static Obj salvage() {
        return CFG == null ? null : CFG.objOrNull("salvage");
    }

    /** 장비 분해가 있는지 (규칙에 salvage) */
    public static boolean salvageEnabled() {
        return salvage() != null;
    }

    private static int salvageGold(double base, double level) {
        Obj s = salvage();
        if (s == null || base <= 0) return 0;
        return (int) Math.max(1, Math.round(base * curve(s.obj("levelScale"), level)));
    }

    /** 갑옷 하나를 분해하면 받는 골드 (등급 값 × 섬 레벨 배율 — 반올림 · 최소 1, 분해가 없으면 0) */
    public static int salvageGold(Def d, String grade) {
        Obj s = salvage();
        return s == null || d == null ? 0 : salvageGold(s.obj("gold").numOr(grade, 0), d.level());
    }

    /** 장비 큐브 하나를 열지 않고 분해하면 받는 골드 */
    public static int cubeGold(Island island) {
        Obj s = salvage();
        return s == null || island == null ? 0 : salvageGold(s.numOr("cube", 0), island.level());
    }

    /** 2026-12-23 등급 큐브 하나를 열지 않고 분해하면 받는 골드 = 그 등급 갑옷을 분해한 값 (열고 분해하는 수고를 덞 — grade 가 null 이면 예전 큐브의 값) */
    public static int cubeGold(Island island, String grade) {
        if (grade == null) return cubeGold(island);
        Obj s = salvage();
        return s == null || island == null ? 0 : salvageGold(s.obj("gold").numOr(grade, 0), island.level());
    }

    /** 큐브 하나를 열어 나온 갑옷을 분해할 때의 기대 골드 (등급 무게로 — 밸런스 표 · 시험용) */
    public static double cubeExpectedGold(Island island) {
        double sum = 0;
        if (island == null) return 0;
        Def any = island.concepts().isEmpty() ? null : def(island.key(), island.concepts().get(0), "chest");
        for (String g : grades()) sum += gradeWeight(g) * salvageGold(any, g);
        return sum;
    }

    /** 상점 기본 값 (SHOP.basePrice 의 레벨 이하 가장 높은 칸) */
    static double basePrice(double level) {
        Obj bp = R.obj("SHOP").obj("basePrice");
        double best = 1;
        double bestL = Double.NEGATIVE_INFINITY;
        for (String k : bp.keys()) {
            double l = Double.parseDouble(k);
            if (l <= level && l > bestL) {
                bestL = l;
                best = bp.num(k);
            }
        }
        return best;
    }

    /** 상점 값 (일반 — 예전 갑옷과 같은 식: 기본 값 × 부위 값 몫, 올림 · 최소 1) */
    public static int shopPrice(double level, String piece) {
        return (int) Math.max(1, Math.ceil(basePrice(level) * R.obj("ARMOR_PIECES").obj(piece).num("price") - 1e-9));
    }

    /** 상점 한 벌 값 (네 부위 × 할인 — 내림) */
    public static int shopSetPrice(double level) {
        double sum = 0;
        for (String p : PIECES) sum += shopPrice(level, p);
        return (int) Math.max(1, Math.floor(sum * R.obj("ARMOR_SHOP").num("setDiscount")));
    }

    // ------------------------------------------------------------------ 예전 갑옷

    /** 예전 갑옷 계열 (str · dex …) 의 새 컨셉 (없으면 첫 컨셉) */
    public static String legacyConcept(String type) {
        String c = CFG.obj("legacy").strOrNull(type);
        return c != null && CONCEPTS.containsKey(c) ? c : ORDER.isEmpty() ? "atk" : ORDER.get(0);
    }

    /**
     * 예전 갑옷 (계열 · 레벨 · 부위 · 등급) 을 바꿀 새 갑옷 (2026-12-10 — 세트마다 등급이 정해져 있어 등급을 지킴): ① 예전 계열의 컨셉 ({@link #legacyConcept}) 이 그 등급인
     * 섬 가운데 레벨이 oldLevel − mechanics.rewardNear 이상 · oldLevel 이하로 가장 높은 섬의 그 세트, ② 그런 섬이 없으면 oldLevel 이하 가장 높은 섬에서 같은 계열의 그 등급
     * 세트 (컨셉이 그 계열 안에서 바뀜: 체력 계열 40렙 초월 → 불 나라 섬 생존 계열 초월 「방패 성벽」)
     */
    public static Def legacyDef(String type, double oldLevel, String piece, String grade) {
        String c = legacyConcept(type);
        double near = mechanic("rewardNear", 10);
        Island exact = null;
        for (Island i : ISLANDS.values()) {
            if (grade == null || !grade.equals(i.gradeOf().get(c)) || i.level() > oldLevel || i.level() < oldLevel - near) continue;
            if (exact == null || i.level() >= exact.level()) exact = i;
        }
        if (exact != null) return def(exact.key(), c, piece);
        Island i = islandAtMost(oldLevel);
        if (i == null) return null;
        String same = lineConcept(i.key(), line(c), grade);
        return same == null ? null : def(i.key(), same, piece);
    }

    /** 2026-12-10 왕실 퀘스트 보상 (초월 한 벌 — 예전 계열 → 컨셉): {@link #legacyDef} 의 초월 (검 → 불꽃 군단 · 완드 → 눈꽃 여왕 · 방패 → 방패 성벽) */
    public static Def rewardDef(String type, double maxLevel, String piece) {
        return legacyDef(type, maxLevel, piece, "transcend");
    }
}
