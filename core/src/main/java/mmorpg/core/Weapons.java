package mmorpg.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Weapons: the weapon rules of config.js (valid combinations, requirements, damage scaling), the
 * item id scheme and lore helpers of weapons.js, and smith.js {@code nextLevelOf}.
 */
public final class Weapons {
    private Weapons() {}

    private static final Rules R = Rules.get();
    private static final Obj CONFIG = R.obj("CONFIG");
    private static final List<Double> LEVELS = R.numbers("LEVELS");
    private static final Obj GRADE_LEVELS = R.obj("GRADE_LEVELS");
    private static final Obj TYPE_ONLY = R.obj("TYPE_ONLY");
    private static final Obj TYPES = R.obj("TYPES");
    private static final Obj WEAPON_NAMES = R.obj("WEAPON_NAMES");
    private static final Obj LOOK = R.obj("LOOK");
    private static final Obj LEVEL_DAMAGE = R.obj("LEVEL_DAMAGE");
    private static final Obj REQ = R.obj("REQ");
    private static final Obj SHIELD = R.obj("SHIELD");
    private static final Obj SHOP = R.obj("SHOP");
    private static final Obj SMITH = R.obj("SMITH");
    private static final Obj WAND = R.obj("WAND");
    private static final Obj BOW = R.obj("BOW");
    /** 2027-01-02 마법책 평타 (자바 전용 — 규칙이 없으면 null) */
    private static final Obj TOME = R.root().objOrNull("TOME");

    /** 마법책 평타 (정령 탄) 의 사거리 — 글자 */
    private static String tomeRange() {
        return TOME == null ? "12" : TOME.text("range");
    }
    private static final double CRIT_CAP = R.num("CRIT_CAP");
    /**
     * 0.36.0 초월 무기 레벨 올리기 (Java-only — rules_more.json WEAPON_LEVEL_UP, null with pure rules): 40 → 45 → … → 60렙, 값은 골드 + 재료.
     * 치명타 · 치명타 배율 · 방패 상시 감소 · 막기는 critLevel (40) 의 값에서 멈춤 — 올린 레벨은 기본 피해 (LEVEL_DAMAGE) · 요구 스탯만 바꿈.
     */
    private static final Obj LEVEL_UP = R.root().objOrNull("WEAPON_LEVEL_UP");
    private static final double CRIT_LEVEL = LEVEL_UP == null ? Double.POSITIVE_INFINITY : LEVEL_UP.numOr("critLevel", Double.POSITIVE_INFINITY);

    /**
     * weapons.js ID_RE ({@code matches()} = JS {@code ^…$}): the add-on's seven types, plus the Java-only types of TYPES
     * (stage 12 — rules_more.json: 창 · 낫 · 전투 망치 · 성스러운 홀; with pure rules TYPES has exactly the seven).
     */
    private static final Pattern ID_RE = Pattern.compile("rpg:(" + String.join("|", typeAlternatives()) + ")_l([0-9]+)_([a-z]+)");
    /** parseWeapon cache, as weapons.js (empty = not a weapon). */
    private static final Map<String, Optional<Weapon>> CACHE = new ConcurrentHashMap<>();

    /** One stat requirement. */
    public record Req(String stat, double value) {}

    /** One stat that raises weapon damage by {@code per} per point. */
    public record Scaling(String stat, double per) {}

    /** Something missing to use a weapon: a level ({@code stat == null}, {@code value} = level) or a stat. */
    public record Lack(String stat, double value) {
        public static Lack level(double level) {
            return new Lack(null, level);
        }

        /** 2026-12-23 장비 칸: 장착하지 않은 무기를 듦 (서버가 더함 — 모드 없는 클라이언트) */
        public static Lack equip() {
            return new Lack("equip", 0);
        }

        public boolean isLevel() {
            return stat == null;
        }

        public boolean isEquip() {
            return "equip".equals(stat);
        }

        /** 2026-12-23 직업 무기가 아님 (사용자 "해당하는 직업이 아니면 해당 무기를 못 장착하고 평타를 때릴려고 하면 해당하는 무기가 아닙니다" — 서버가 더함) */
        public static Lack job() {
            return new Lack("job", 0);
        }

        public boolean isJob() {
            return "job".equals(stat);
        }
    }

    /**
     * smith.js nextLevelOf: the raised weapon and its cost — 영웅: 실버 (emerald) + 별철 광석 (ore), 0.36.0 초월: 골드 (gold) + 재료 (items —
     * 아이템 ID → 수, 적힌 차례).
     */
    public record SmithStep(Weapon to, double emerald, double ore, double gold, Map<String, Integer> items) {
        public SmithStep(Weapon to, double emerald, double ore) {
            this(to, emerald, ore, 0, Map.of());
        }
    }

    /** The add-on's ID_RE types (in its order), then any other TYPES key (Java-only types — lower-case letters only). */
    private static List<String> typeAlternatives() {
        List<String> out = new ArrayList<>(List.of("sword", "dagger", "axe", "shield", "bow", "wand", "greatsword"));
        for (String t : TYPES.keys()) if (!out.contains(t) && t.matches("[a-z]+")) out.add(t);
        return out;
    }

    /**
     * All weapon types in display order: TYPE_ORDER (the six table types), then the TYPE_ONLY types (마검 · stage 12 types —
     * only their listed grade levels exist). The order RpgItems registers and /weapon suggests.
     */
    public static List<String> allTypes() {
        List<String> out = new ArrayList<>(R.strings("TYPE_ORDER"));
        for (String t : TYPE_ONLY.keys()) if (!out.contains(t) && !t.startsWith("_")) out.add(t);
        return List.copyOf(out);
    }

    /** The Java-only weapon types (TYPE_ORDER_MORE — stage 12: lance · scythe · hammer · scepter; empty with pure rules). */
    public static List<String> moreTypes() {
        List<Object> raw = R.root().listOrNull("TYPE_ORDER_MORE");
        List<String> out = new ArrayList<>();
        if (raw != null) for (Object o : raw) out.add(String.valueOf(o));
        return List.copyOf(out);
    }

    /** Ranged types (bow · wand): press to shoot the aimed target, sneak / hold for skills. */
    public static boolean isRangedType(String type) {
        return "bow".equals(type) || "wand".equals(type);
    }

    /** Skills of this type deal magic damage (wand; stage 12 types with TYPES[type].magic — 성스러운 홀). */
    public static boolean isMagicType(String type) {
        if ("wand".equals(type)) return true;
        Obj t = TYPES.objOrNull(type);
        return t != null && t.truthy("magic");
    }

    // ------------------------------------------------------------------ config.js

    /** config.js isValidWeapon without a type (grade table only). */
    public static boolean isValidWeapon(double level, String gradeId) {
        return isValidWeapon(level, gradeId, null);
    }

    /** config.js isValidWeapon: a combination of the current rules (TYPE_ONLY types: only their listed ones). */
    public static boolean isValidWeapon(double level, String gradeId, String type) {
        Obj only = type != null && !type.isEmpty() ? TYPE_ONLY.objOrNull(type) : null;
        List<Double> list = only != null ? only.numbersOrNull(gradeId) : GRADE_LEVELS.numbersOrNull(gradeId);
        return list != null && includes(list, level);
    }

    /** config.js nearestGradeLevel: the grade's level closest to {@code level} (first one on ties). */
    public static double nearestGradeLevel(double level, String gradeId) {
        List<Double> list = gradeLevels(gradeId);
        double best = list.get(0);
        for (double l : list) if (Math.abs(l - level) < Math.abs(best - level)) best = l;
        return best;
    }

    /** config.js gradeLevelsText: "30·35·40렙". */
    public static String gradeLevelsText(String gradeId) {
        StringJoiner j = new StringJoiner("·");
        for (double l : gradeLevels(gradeId)) j.add(Js.str(l));
        return j + "렙";
    }

    /** The current levels of a grade for one type (TYPE_ONLY types: their listed levels or none; others: GRADE_LEVELS[grade]). */
    public static List<Double> levelsOf(String type, String gradeId) {
        Obj only = type == null ? null : TYPE_ONLY.objOrNull(type);
        List<Double> list = only != null ? only.numbersOrNull(gradeId) : GRADE_LEVELS.numbersOrNull(gradeId);
        return list == null ? List.of() : list;
    }

    /**
     * The levels of a grade for one type ("10·20렙" — TYPE_ONLY types: only their listed levels, "" when the type has none of that grade;
     * other types: {@link #gradeLevelsText(String)}).
     */
    public static String gradeLevelsText(String gradeId, String type) {
        Obj only = type == null ? null : TYPE_ONLY.objOrNull(type);
        if (only == null) return TYPES.has(type == null ? "" : type) ? gradeLevelsText(gradeId) : "";
        List<Double> list = only.numbersOrNull(gradeId);
        if (list == null || list.isEmpty()) return "";
        StringJoiner j = new StringJoiner("·");
        for (double l : list) j.add(Js.str(l));
        return j + "렙";
    }

    /** config.js reqUnit (weapons and armor): (level + grade index × gradeStep) × perLevel. */
    public static double reqUnit(double level, double gradeIndex) {
        return (level + gradeIndex * REQ.num("gradeStep")) * REQ.num("perLevel");
    }

    /**
     * config.js splitReq: each stat needs ceil(unit × multiplier); with several stats the last one is
     * lowered so the sum does not exceed ceil(unit × Σ multipliers).
     */
    public static List<Req> splitReq(double unit, List<Map.Entry<String, Double>> mults) {
        List<Req> out = new ArrayList<>(mults.size());
        for (Map.Entry<String, Double> e : mults) out.add(new Req(e.getKey(), Math.ceil(unit * e.getValue() - 1e-9)));
        if (out.size() > 1) {
            double m = 0;
            for (Map.Entry<String, Double> e : mults) m = m + e.getValue();
            double total = Math.ceil(unit * m - 1e-9);
            double sum = 0;
            for (Req r : out) sum = sum + r.value();
            Req last = out.get(out.size() - 1);
            out.set(out.size() - 1, new Req(last.stat(), Math.max(0, last.value() - Math.max(0, sum - total))));
        }
        return out;
    }

    /** config.js requiredStat: the main stat requirement. */
    public static double requiredStat(double level, double gradeIndex, String type) {
        return requiredStats(level, gradeIndex, type).get(0).value();
    }

    /** config.js requiredStats: all requirements of a weapon type, main stat first (unknown type: 힘 × 1). */
    public static List<Req> requiredStats(double level, double gradeIndex, String type) {
        Obj t = TYPES.objOrNull(type);
        List<Map.Entry<String, Double>> mults = new ArrayList<>();
        mults.add(Map.entry(t == null ? "str" : t.strOr("stat", "str"), t == null ? 1 : t.numOr("req", 1)));
        Obj extra = t == null ? null : t.objOrNull("reqExtra");
        if (extra != null) for (String s : extra.keys()) mults.add(Map.entry(s, extra.num(s)));
        return splitReq(reqUnit(level, gradeIndex), mults);
    }

    /** config.js damageScaling: damage multiplier = 1 + Σ stat × per (main stat first). */
    public static List<Scaling> damageScaling(String type) {
        Obj t = TYPES.objOrNull(type);
        if (StatRoles.enabled()) {
            // 2026-12-05 스탯 역할 2판: 직업 없이 들었을 때의 평타 스탯 하나 (무기 종류의 스탯 — 완드 · 홀 · 마검 마력, 방패 · 망치 체력, 나머지 힘 · 1포인트당
            // 무기 종류의 perPoint 또는 계수) — 직업 무기면 직업 계수 스탯 (Combat.statMultiplier(s, w, j))
            String st = StatRoles.weaponStat(type);
            return List.of(new Scaling(st, StatRoles.typePer(type, t, st)));
        }
        String stat = t == null ? "str" : t.strOr("stat", "str");
        Double own = t == null ? null : t.numOrNull("perPoint");
        List<Scaling> out = new ArrayList<>();
        out.add(new Scaling(stat, own != null ? own : Stats.damagePerPoint(stat)));
        Obj bonus = t == null ? null : t.objOrNull("bonus");
        if (bonus != null) for (String s : bonus.keys()) out.add(new Scaling(s, bonus.num(s)));
        return out;
    }

    // ------------------------------------------------------------------ item ids (weapons.js)

    /** The item id weaponFrom builds: {@code rpg:<type>_l<level>_<gradeId>}. */
    public static String weaponId(String type, double level, String gradeId) {
        return "rpg:" + type + "_l" + Js.str(level) + "_" + gradeId;
    }

    /**
     * weapons.js parseWeapon: the weapon of an item id, or null. Accepts the current combinations and
     * legacy ones (any LEVEL_DAMAGE level of the six table types); TYPE_ONLY types only their own.
     */
    public static Weapon parseWeapon(String typeId) {
        if (typeId == null || !typeId.startsWith("rpg:")) return null;
        return CACHE.computeIfAbsent(typeId, Weapons::make).orElse(null);
    }

    /** weapons.js weaponFrom. */
    public static Weapon weaponFrom(String type, double level, String gradeId) {
        return parseWeapon(weaponId(type, level, gradeId));
    }

    /** slashStyle cache (empty = no such style). */
    private static final Map<String, Optional<Obj>> SLASH_STYLES = new ConcurrentHashMap<>();

    /**
     * 평타 연출 모양 SLASH[key] (Java-only, 0.12.8): a style with {@code "base": "<other key>"} takes every value of that
     * style and replaces the ones it has itself (영웅 · 초월 무기마다 색만 다른 모양 — LOOK[type_grade].slash). Chains
     * of bases are followed (at most 8). Null when SLASH has no such key.
     */
    public static Obj slashStyle(String key) {
        if (key == null) return null;
        return SLASH_STYLES.computeIfAbsent(key, k -> Optional.ofNullable(resolveSlash(k, 0))).orElse(null);
    }

    private static Obj resolveSlash(String key, int depth) {
        int at = key.indexOf('@');
        if (at > 0) {
            // 2026-12-30 제 참격 색이 있는 컨셉 ("sword@mistilteinn" — WEAPON_CONCEPTS.concepts.<컨셉>.slash): 그 종류의 모양에 색만
            Obj colors = WeaponConcepts.slash(key.substring(at + 1));
            if (colors == null) return null;
            Obj type = resolveSlash(key.substring(0, at), depth + 1);
            Map<String, Object> m = new java.util.LinkedHashMap<>();
            if (type != null) for (String k : type.keys()) m.put(k, type.get(k));
            for (String k : colors.keys()) m.put(k, colors.get(k));
            return new Obj(java.util.Collections.unmodifiableMap(m), "SLASH." + key);
        }
        Obj own = R.obj("SLASH").objOrNull(key);
        if (own == null || !own.has("base") || depth >= 8) return own;
        Obj base = resolveSlash(own.str("base"), depth + 1);
        if (base == null) return own;
        Map<String, Object> merged = new java.util.LinkedHashMap<>();
        for (String k : base.keys()) merged.put(k, base.get(k));
        for (String k : own.keys()) if (!k.equals("base")) merged.put(k, own.get(k));
        return new Obj(java.util.Collections.unmodifiableMap(merged), "SLASH." + key);
    }

    /**
     * weapons.js currentWeapon: a legacy weapon becomes the same grade's nearest current level.
     * 2026-12-11 무기 컨셉: 예전 조합 무기 (컨셉 없음) 는 같은 종류의 그 칸 기본 컨셉 무기로 ({@link #current} — 없으면 예전 규칙).
     */
    public static Weapon currentWeapon(Weapon w) {
        if (w != null && w.concept() == null && WeaponConcepts.enabled()) {
            // 2026-12-30 예전 초월 무기는 새 초월 (미스틸테인) 이 아니라 레바테인 (이제 영웅) 으로 (WEAPON_CONCEPTS.legacyCells)
            WeaponConcepts.Concept lc = WeaponConcepts.legacyCell(w.grade().id());
            Weapon c = lc != null && WeaponConcepts.hasType(lc, w.type()) ? conceptWeapon(w.type(), lc.key(), WeaponConcepts.tier(lc, w.level()))
                    : current(w.type(), w.level(), w.grade().id());
            if (c != null) return c;
        }
        if (w == null || !w.legacy()) return w;
        Weapon cur = weaponFrom(w.type(), nearestGradeLevel(w.level(), w.grade().id()), w.grade().id());
        return cur != null ? cur : w;
    }

    private static Optional<Weapon> make(String typeId) {
        // 2026-12-11 무기 컨셉 (자바 덧붙임 규칙): rpg:<종류>_<컨셉>_l<레벨>
        WeaponConcepts.Parsed p = WeaponConcepts.enabled() ? WeaponConcepts.parse(typeId) : null;
        if (p != null) return Optional.ofNullable(conceptWeapon(p));
        Matcher m = ID_RE.matcher(typeId);
        if (!m.matches()) return Optional.empty();
        String type = m.group(1);
        double level = Double.parseDouble(m.group(2)); // Number("040") = 40
        Grade g = R.grade(m.group(3));
        Obj only = TYPE_ONLY.objOrNull(type);
        if (g == null || !LEVEL_DAMAGE.has(Js.str(level)) || (only != null && !isValidWeapon(level, g.id(), type))) return Optional.empty();
        return Optional.of(makeWeapon(type, (int) level, g));
    }

    private static Weapon makeWeapon(String type, int level, Grade g) {
        Obj t = TYPES.obj(type);
        int gi = g.index();
        List<Req> reqs = requiredStats(level, gi, type);
        Obj look = LOOK.objOrNull(type + "_" + g.id());
        Obj names = WEAPON_NAMES.objOrNull(type);
        String designName = names == null ? null : names.strOrNull(g.id());
        String title = designName != null ? designName : g.name() + " " + t.str("name");
        boolean legacy = !isValidWeapon(level, g.id(), type);
        // 초월 = SKILLS 의 두 스킬 (애드온 규칙 — 대조 시험). 2026-11-16 자바 판은 무기 스킬을 지움 (사용자 "무기 스킬도 빼고 대신 무기 디자인을 늘리건데")
        // → 자바 덧붙임 규칙 (rules_more) 이 있으면 스킬 없음. 구버전 조합은 없음
        List<Obj> skills = legacy || Rules.hasMore() ? null : g.id().equals("transcend") ? Skills.weaponSkills(type) : null;
        if (skills != null) skills = List.copyOf(skills);
        // 2026-12-05 스탯 역할 4판: 근접 딜러 무기의 피해 계수 = 칼과 같음 (StatRoles.typeDamage)
        // 2026-12-24 레벨 계수 (LevelScale — 카드 "무기 레벨 따라"): × 그 무기 레벨의 계수 (1렙 ×1 → 60렙 ×250)
        double damage = round1(LEVEL_DAMAGE.num(Js.str(level)) * StatRoles.typeDamage(type, t.num("damage")) * g.mult() * LevelScale.of(level));
        // 치명타는 무기 종류 · 레벨 · 등급으로만 (스탯은 치명타를 올리지 않음)
        double critLv = Math.min(level, CRIT_LEVEL);
        // 2026-12-05 스탯 역할 (StatRoles): 무기의 치명타 확률 없음 (확률은 민첩 — 배율은 그대로)
        double critChance = StatRoles.enabled() ? 0 : Math.min(CRIT_CAP, t.num("crit") + critLv * t.num("critPerLevel") + gi * t.num("critPerGrade"));
        double critMult = Js.round((t.num("critMult") + critLv * t.num("critMultPerLevel") + gi * t.num("critMultPerGrade")) * 100) / 100;
        // 2026-12-05 스탯 역할 3판 (사용자 "치명타 피해 비율도 검과 도끼 단검 활 다 같게"): 모든 무기 종류가 같은 배율 (칼과 같음 — 등급만), 나머지는 민첩 치명타 피해
        double uni = StatRoles.weaponCritMult(gi);
        if (!Double.isNaN(uni)) critMult = Js.round(uni * 100) / 100;
        double passive = 0;
        double block = 0;
        if (type.equals("shield")) {
            // 0.36.0: 올린 초월 방패 (45 ~ 60렙) 의 상시 감소 · 막기는 40렙 값 (치명타와 같은 critLevel)
            passive = Math.min(SHIELD.num("passiveCap"), SHIELD.num("passiveBase") + critLv * SHIELD.num("passivePerLevel") + gi * SHIELD.num("passivePerGrade"));
            block = Math.min(SHIELD.num("blockCap"), SHIELD.num("blockBase") + critLv * SHIELD.num("blockPerLevel") + gi * SHIELD.num("blockPerGrade"));
        }
        String key = type + "_l" + level + "_" + g.id();
        String label = look == null ? null : look.strOrNull("label");
        return new Weapon("rpg:" + key, type, level, gi, g, t, t.str("stat"), reqs.get(0).value(), List.copyOf(reqs), List.copyOf(damageScaling(type)),
                "textures/items/rpg/" + type + "/" + key, title,
                g.color() + title + "§r§7 [" + level + "렙]", g.dark() + title + "§r§8 [" + level + "렙]",
                label != null ? label : t.str("name"), look == null ? null : look.strOrNull("slash"),
                legacy, skills, damage, critChance, critMult, passive, block, null);
    }

    /**
     * 2026-12-11 컨셉 무기: 그 종류 · 레벨 · 컨셉의 등급으로 만든 무기 ({@link #makeWeapon} — 기본 공격력 · 치명타 배율 · 방패 값 · 평타 모양 그대로) 에
     * 컨셉의 이름 · ID 를 입힘. 깡공 컨셉은 기본 공격력 × (1 + raw). 구버전 표시 · 무기 스킬 없음. 주옵션 · 부옵션은 {@link WeaponConcepts}.
     */
    private static Weapon conceptWeapon(WeaponConcepts.Parsed p) {
        WeaponConcepts.Concept c = WeaponConcepts.get(p.concept());
        Grade g = c == null ? null : R.grade(c.grade());
        if (g == null || !TYPES.has(p.type()) || !LEVEL_DAMAGE.has(Js.str((double) p.level()))) return null;
        Weapon b = makeWeapon(p.type(), p.level(), g);
        String key = p.type() + "_" + c.key();
        String title = WeaponConcepts.title(c, p.type());
        double damage = round1(b.damage() * (1 + WeaponConcepts.rawBonus(c)));
        return new Weapon(WeaponConcepts.id(p.type(), c.key(), p.level()), b.type(), b.level(), b.gradeIndex(), b.grade(), b.typeDef(), b.stat(), b.req(), b.reqs(),
                b.scaling(), "textures/items/rpg/" + p.type() + "/" + key, title,
                g.color() + title + "§r§7 [" + p.level() + "렙]", g.dark() + title + "§r§8 [" + p.level() + "렙]",
                b.typeLabel(), WeaponConcepts.slash(c.key()) == null ? b.look() : p.type() + "@" + c.key(), // 2026-12-30 컨셉이 제 참격 색을 가지면 그것
                false, null, damage, b.critChance(), b.critMult(), b.passive(), b.block(), c.key());
    }

    /** 컨셉 무기 (그 컨셉에 그 종류 · 레벨 단계가 없으면 null) */
    public static Weapon conceptWeapon(String type, String concept, int level) {
        return parseWeapon(WeaponConcepts.id(type, concept, level));
    }

    /**
     * 2026-12-11 그 종류 · 등급 · 레벨 칸의 지금 무기: 컨셉 규칙이 있으면 그 칸의 기본 컨셉 무기 ({@link WeaponConcepts#cell} — 레벨 단계는 level 이하에서
     * 가장 높은 것), 없으면 예전 조합 무기 ({@link #weaponFrom} — 없는 조합이면 null). 상점 · 제작 · 명령 · 보상처럼 무기를 새로 주는 곳이 씀.
     * {@link #weaponFrom} 은 예전 조합 그대로 (예전 아이템 · 시험).
     */
    public static Weapon current(String type, double level, String gradeId) {
        if (!WeaponConcepts.enabled()) return isValidWeapon(level, gradeId, type) ? weaponFrom(type, level, gradeId) : null;
        WeaponConcepts.Concept c = WeaponConcepts.cell(gradeId, level);
        if (c == null || !WeaponConcepts.hasType(c, type)) return null;
        return conceptWeapon(type, c.key(), WeaponConcepts.tier(c, level));
    }

    // ------------------------------------------------------------------ prices and requirements (weapons.js)

    /** weapons.js round1: one decimal ({@code Math.round(x * 10) / 10}). */
    public static double round1(double x) {
        return Js.round(x * 10) / 10;
    }

    /** 2026-11-08 스탯 1 포인트가 더하는 공격력 (무기 설명 — 1 보다 작으면 소수 둘째, 아니면 첫째 자리) */
    public static double flatPer(double x) {
        return x < 1 ? Js.round(x * 100) / 100 : round1(x);
    }

    /** weapons.js pct: "12.5%". */
    public static String pct(double x) {
        return Js.str(round1(x * 100)) + "%";
    }

    /** weapons.js shopPrice (에메랄드). */
    public static double shopPrice(Weapon w) {
        double base = SHOP.obj("basePrice").numOr(Js.str(w.level()), 1);
        return Math.max(1, Math.ceil(base * SHOP.obj("gradePriceMult").numOr(w.grade().id(), 1) * SHOP.obj("typePriceMult").numOr(w.type(), 1)));
    }

    /** weapons.js reqsText, light-background colors off: "§c힘 22§7 · §d체력 11". */
    public static String reqsText(List<Req> reqs) {
        return reqsText(reqs, false);
    }

    public static String reqsText(List<Req> reqs, boolean dark) {
        return reqsText(reqs, dark, dark ? "§8 · " : "§7 · ");
    }

    public static String reqsText(List<Req> reqs, boolean dark, String sep) {
        StringJoiner j = new StringJoiner(sep);
        for (Req r : reqs) {
            Obj info = Stats.info(r.stat());
            j.add((dark ? info.str("dark") : info.str("color")) + info.str("name") + " " + Js.str(r.value()));
        }
        return j.toString();
    }

    /** weapons.js needsLevel: level-gated weapon (렙제, not for level 0). */
    public static boolean needsLevel(Weapon w) {
        return CONFIG.truthy("WEAPON_LEVEL_REQUIRED") && w != null && w.level() > 0;
    }

    /**
     * weapons.js weaponLack: what is missing to use {@code w} at highest XP level {@code lv} with
     * spent stats {@code s} (armor bonus not counted). Empty when usable.
     */
    public static List<Lack> weaponLack(Weapon w, double lv, Map<String, Double> s) {
        List<Lack> out = new ArrayList<>();
        if (needsLevel(w) && lv < w.level()) out.add(Lack.level(w.level()));
        if (requirementOn()) {
            for (Req r : w.reqs()) if (Stats.get(s, r.stat()) < r.value()) out.add(new Lack(r.stat(), r.value()));
        }
        return out;
    }

    /** 요구 스탯을 검사 · 보여 주는지 (CONFIG.REQUIREMENT_ENABLED — 2026-12-05 스탯 역할 2판: 자바 서버는 없음 · 요구 레벨만) */
    public static boolean requirementOn() {
        return CONFIG.truthy("REQUIREMENT_ENABLED");
    }

    /** 대장간 글의 요구 줄: 요구 스탯 (검사할 때) 또는 요구 레벨 */
    public static String reqLine(Weapon w, boolean dark) {
        if (requirementOn()) return "요구 스탯: " + reqsText(w.reqs(), dark);
        return "요구 레벨 " + (dark ? "§0" : "§f") + w.level();
    }

    /** weapons.js levelNote: " §7(레벨 40부터 사용 · 지금 최고 레벨 32)" while the level is too low, else "". */
    public static String levelNote(Weapon w, double lv) {
        return needsLevel(w) && lv < w.level() ? " §7(레벨 " + w.level() + "부터 사용 · 지금 최고 레벨 " + Js.str(lv) + ")" : "";
    }

    // ------------------------------------------------------------------ lore (weapons.js)

    /** weapons.js weaponInfo (item lore, no enhancement). */
    public static List<String> weaponInfo(Weapon w) {
        return weaponInfo(w, false, 0);
    }

    /**
     * weapons.js weaponInfo: item lore lines. {@code dark} = colors for light backgrounds (chest UI);
     * {@code enh} = enhancement level (adds the enhanced damage and an enhancement line).
     */
    public static List<String> weaponInfo(Weapon w, boolean dark, double enh) {
        return weaponInfo(w, dark, enh, null);
    }

    /**
     * 2026-12-22 사용자 "갑옷 같은 곳에 … 이런 TMI 들 없애 가독성 떨어져": 아이템 · 상점 · 대장장이 창의 무기 설명 (간단) — 종류 · 등급, 공격력 (강화를 넣은 값),
     * 활 · 완드 사거리, 방패 피해 감소 · 막기, 컨셉 줄 (주옵션 · 부옵션 · 특수 능력), 요구 레벨. 치명타 · 스탯 계수 · 공속 · 평타 특성 · 괄호 풀이는 뺌
     * (자세한 줄은 {@link #weaponInfo(Weapon, boolean, double, List)} — 시험이 계산을 확인하는 데 씀)
     */
    public static List<String> weaponTip(Weapon w, boolean dark, double enh, List<ArmorGear.Sub> subs) {
        return weaponTip(w, dark, enh, subs, null);
    }

    /** quality = 제작 품질 (2026-12-23 — null 이면 없음) */
    public static List<String> weaponTip(Weapon w, boolean dark, double enh, List<ArmorGear.Sub> subs, Double quality) {
        // 2026-12-24 보이는 단위 = 이 무기 레벨 (Units — 1렙 무기는 옛 숫자, 60렙은 ×250)
        return Units.at(w.level(), () -> weaponTip0(w, dark, enh, subs, quality));
    }

    private static List<String> weaponTip0(Weapon w, boolean dark, double enh, List<ArmorGear.Sub> subs, Double quality) {
        String L = dark ? "§8" : "§7";
        String V = dark ? "§0" : "§f";
        List<String> lines = new ArrayList<>();
        lines.add("§r" + L + w.typeLabel() + " · " + (dark ? w.grade().dark() : w.grade().color()) + w.grade().name());
        double atk = enh > 0 ? round1(w.damage() * (1 + Enhance.enhanceBonus(enh))) : w.damage();
        // 2026-12-23 완드 · 홀 = 마력 +N (MagicWeapons — 사용자 "완드에 공격력 말고 마력 깡스탯으로 바꾸자 홀도 똑같이"), 나머지 공격력은 보이는 단위 (Units ×250 —
        // 사용자 "종결 무기인데 공격력 53.2는 좀 아니라고 … 그냥 1XXXX")
        if (MagicWeapons.is(w)) lines.add("§r" + L + "마력 " + V + "§l+" + MagicWeapons.weaponInt(w, enh) + "§r" + L + " · 마법 피해");
        else lines.add("§r" + L + "공격력 " + V + "§l" + Units.text(atk, Js.str(atk)) + (w.type().equals("wand") ? "§r" + L + " · 마법 피해" : ""));
        if (w.type().equals("wand")) lines.add("§r" + L + "사거리 " + V + WAND.text("range") + "칸");
        if (w.type().equals("bow")) lines.add("§r" + L + "사거리 " + V + BOW.text("range") + "칸");
        if (w.type().equals("tome")) lines.add("§r" + L + "사거리 " + V + tomeRange() + "칸"); // 2027-01-02 마법책 — 정령 탄
        if (w.type().equals("shield")) lines.add("§r" + L + "피해 감소 " + V + pct(w.passive()) + L + " · 막기 " + V + pct(w.block()));
        if (w.concept() != null) lines.addAll(WeaponConcepts.lore(w, subs, dark, quality));
        if (needsLevel(w)) {
            if (w.concept() != null && !dark) lines.add(ArmorGear.RULE);
            lines.add("§r" + L + "요구 레벨 " + V + w.level());
        }
        if (w.legacy()) lines.add("§r§8구버전 무기");
        return lines;
    }

    /** 간단 설명 (강화 · 부옵션 없음) */
    public static List<String> weaponTip(Weapon w) {
        return weaponTip(w, false, 0, null);
    }

    /**
     * 2026-12-11 무기 컨셉: 컨셉 무기는 끝에 주옵션 (또는 깡공) · 부옵션 · 특수 능력 줄 ({@link WeaponConcepts#lore}).
     * subs = 그 아이템의 부옵션 (null = 아직 굴리지 않은 견본 — "얻을 때 N개 굴림"). 예전 조합 무기는 달라지지 않음.
     */
    public static List<String> weaponInfo(Weapon w, boolean dark, double enh, List<ArmorGear.Sub> subs) {
        return Units.at(w.level(), () -> weaponInfo0(w, dark, enh, subs));
    }

    private static List<String> weaponInfo0(Weapon w, boolean dark, double enh, List<ArmorGear.Sub> subs) {
        String L = dark ? "§8" : "§7";
        String V = dark ? "§0" : "§f";
        List<String> lines = new ArrayList<>();
        lines.add("§r" + L + w.typeLabel() + " · 레벨 " + w.level() + " · " + (dark ? w.grade().dark() : w.grade().color()) + w.grade().name());
        if (w.type().equals("shield")) lines.add("§r" + L + "오른손에 들고 때리는 무기");
        // 2026-11-08 (사용자 "무기에도 공격력으로 표시 … 무기 공격력만으로 표시해서 이 무기가 얼마나 쎈지 표시하자 그냥 %로 쎄지는게 아니라" · "깡딜로 하자"):
        // 모든 무기를 "공격력" 으로 (완드는 뒤에 마법 피해 · 방어 무시), 스탯 줄은 1 포인트가 더하는 공격력 숫자로 (대조 시험에서 뺌 — 모바일 애드온은 개발 안 함)
        String label = "공격력";
        String kind = w.type().equals("wand") ? L + " · 마법 피해 (방어 무시)" : "";
        double base0 = w.damage() * (1 + Enhance.enhanceBonus(enh));
        boolean magicWeapon = MagicWeapons.is(w);
        if (magicWeapon) {
            // 2026-12-23 완드 · 홀 = 마력 +N (MagicWeapons — 강화도 마력으로)
            int n = MagicWeapons.weaponInt(w, enh);
            int n0 = MagicWeapons.weaponInt(w, 0);
            if (enh > 0) {
                lines.add("§r" + L + "마력 " + V + "+" + n + L + " (기본 +" + n0 + ")" + kind);
                lines.add("§r§6강화 +" + Js.str(enh) + L + " · 마력 +" + (n - n0));
            } else {
                lines.add("§r" + L + "마력 " + V + "+" + n + kind);
            }
        } else if (enh > 0) {
            double bonus = Enhance.enhanceBonus(enh);
            double now = round1(w.damage() * (1 + bonus));
            // 2026-12-23 보이는 단위 (Units ×250)
            lines.add("§r" + L + label + " " + V + Units.text(now, Js.str(now)) + L + " (기본 " + Units.text(w.damage(), Js.str(w.damage())) + ")" + kind);
            // 0.44.1 (사용자 "피해 +N% 이것도 공격력 N 이렇게"): 강화 몫을 % 대신 더해진 공격력으로
            String up = label + " +" + Units.text(now - w.damage(), Js.str(round1(now - w.damage())));
            lines.add("§r§6강화 +" + Js.str(enh) + L + " · " + up);
        } else {
            lines.add("§r" + L + label + " " + V + Units.text(w.damage(), Js.str(w.damage())) + kind);
        }
        // 2026-11-14 민첩 = 공속 (자바 전용 ATTACK_SPEED): 활 · 완드 재사용 대기도 공속 바탕 배율 (rangedSlow) — 공속으로 빨라짐
        double slow = AttackSpeed.enabled() ? AttackSpeed.rangedSlow() : 1;
        String bySpeed = AttackSpeed.enabled() ? L + " (공속으로 빨라짐)" : "";
        if (w.type().equals("wand")) {
            lines.add("§r" + L + "사거리 " + V + WAND.text("range") + "칸" + L + " · 재사용 " + V + Js.str(round1(WAND.num("cooldownTicks") * slow / 20)) + "초"
                    + bySpeed);
            lines.add("§r" + L + "시전 " + V + Js.str(WAND.num("castTicks") / 20) + "초" + L + " (선딜레이)");
        }
        if (w.type().equals("bow")) lines.add("§r" + L + "사거리 " + V + BOW.text("range") + "칸" + L + " · 재사용 " + V
                + Js.str(round1(BOW.num("cooldownTicks") * slow / 20)) + "초" + bySpeed);
        if (w.type().equals("tome")) lines.add("§r" + L + "사거리 " + V + tomeRange() + "칸" + L + " · 정령 탄");
        if (AttackSpeed.enabled() && Combat.isMeleeWeapon(w)) lines.add("§r" + L + "평타 " + V + Js.str(round1(Motions.attackInterval() / 20.0)) + "초마다"
                + bySpeed);
        if (StatRoles.enabled()) {
            // 2026-12-05 스탯 역할 3판: 치명타 배율 (모든 무기 같음) — 확률 · 피해는 민첩이 올림. 마력으로 치는 평타 (마법) 는 치명타 없음: 완드 · 홀 · 마검은 마법 (홀을
            // 직업 무기로 쓰는 힘 계수 직업 — 워록 — 은 물리), 다른 무기도 마력 계수 직업의 무기면 마법 (숨긴 직업은 말하지 않음)
            String dex = Stats.info(StatRoles.critStat()).str("name");
            if (StatRoles.isMagicType(w.type())) {
                lines.add("§r" + L + "마법 평타 (마력 · 치명타 없음)");
                if (StatRoles.visibleJobUses(w.type(), false)) lines.add("§r" + L + "힘 · 체력 계수 직업은 치명타 " + V + "×" + Js.str(w.critMult()) + L + " + " + dex);
            } else {
                // 2026-12-23 치명 너프: 민첩은 확률만 (critDmgPer 0 — 치명타 피해는 갑옷 · 부옵션)
                lines.add("§r" + L + "치명타 배율 " + V + "×" + Js.str(w.critMult()) + L + " + " + dex + (StatRoles.critDmgPer() > 0 ? " (확률 · 피해)" : " (확률)"));
                if (StatRoles.visibleJobUses(w.type(), true)) lines.add("§r" + L + "마력 계수 직업은 치명타 없음");
            }
        } else lines.add("§r" + L + "치명타 " + V + pct(w.critChance()) + L + " · 배율 " + V + "×" + Js.str(w.critMult()));
        // 2026-12-23 완드 · 홀: 마력 1 의 마법 평타 피해 (MagicWeapons.perPoint — 보이는 단위)
        if (magicWeapon) lines.add("§r" + L + Stats.info(StatRoles.magicStat()).str("name") + " 1당 피해 " + V + "+" + Units.text(MagicWeapons.perPoint(w),
                Js.str(flatPer(MagicWeapons.perPoint(w)))) + L + " (찍은 마력 + 무기 마력)");
        for (Scaling b : w.scaling()) {
            if (b.per() <= 0 || magicWeapon) continue;
            if (AttackSpeed.enabled() && b.stat().equals(AttackSpeed.stat())) {
                // 민첩 계수: 요구 민첩만큼은 늘 공격력 (예전 세기) · max(공속 상한, 요구) 를 넘은 1당 공격력 — 그 사이는 공속
                double req = AttackSpeed.reqOf(w);
                lines.add("§r" + L + Stats.info(b.stat()).str("name") + " 요구만큼 공격력 " + V + "+" + Units.text(base0 * b.per() * req, Js.str(flatPer(base0 * b.per() * req)))
                        + L + " · " + Js.str(Math.max(AttackSpeed.cap(), req)) + " 넘은 1당 " + V + "+" + Units.text(base0 * b.per(), Js.str(flatPer(base0 * b.per()))));
                continue;
            }
            if (StatRoles.enabled()) {
                // 2026-12-05 스탯 역할 2판: 직업 무기면 직업 계수 스탯 (탱커 체력 · 힐러 · 마법 마력 · 나머지 힘)
                lines.add("§r" + L + Stats.info(b.stat()).str("name") + " 1당 공격력 " + V + "+" + Units.text(base0 * b.per(), Js.str(flatPer(base0 * b.per())))
                        + L + " (직업이 있으면 직업 계수)");
                continue;
            }
            lines.add("§r" + L + Stats.info(b.stat()).str("name") + " 1당 공격력 " + V + "+" + Units.text(base0 * b.per(), Js.str(flatPer(base0 * b.per()))));
        }
        if (AttackSpeed.enabled()) lines.add("§r" + L + Stats.info(AttackSpeed.stat()).str("name") + " 1당 공속 " + V + "+" + pct(AttackSpeed.perPoint()) + L + " (" + Js.str(
                AttackSpeed.cap()) + "까지 ×" + Js.str(AttackSpeed.maxSpeed()) + ")");
        lines.addAll(traitLines(w.typeDef(), L, V));
        if (w.type().equals("shield")) {
            lines.add("§r" + L + "피해 감소 " + V + pct(w.passive()));
            // 0.12.5 (자바 전용 — 상한 25%): 상한을 글자로 (대조 시험의 애드온 규칙에는 없음)
            lines.add("§r" + L + "체력 1포인트당 감소 " + V + "+" + Js.str(round1(SHIELD.num("passivePerVit") * 100)) + "%p"
                    + (Rules.hasMore() ? L + " (최대 " + pct(SHIELD.num("passiveCap")) + ")" : ""));
            lines.add("§r" + L + "웅크려 막기 " + V + pct(w.block()));
            lines.add("§r" + L + "때리면 " + V + Js.str(SHIELD.num("bashBlockLockTicks") / 20) + "초" + L + " 동안 막기 풀림");
        }
        if (needsLevel(w)) lines.add("§r" + L + "요구 레벨: " + V + w.level());
        if (requirementOn()) lines.add("§r" + L + "요구 스탯: " + reqsText(w.reqs(), dark));
        if (w.skills() != null) lines.addAll(skillLines(w, dark));
        if (w.legacy()) lines.add("§r§8구버전 무기 (새로 얻을 수 없음)");
        if (w.concept() != null) lines.addAll(WeaponConcepts.lore(w, subs, dark));
        return lines;
    }

    /**
     * Basic-attack traits of the stage 12 types (TYPES[type] — Java overlay only, so the add-on's types get no line):
     * reach (창 — 사거리 +칸), sweep (낫 — 앞 cone° · range 칸의 다른 적 ratio), quake (전투 망치 — 맞힌 적 둘레 radius 칸의 다른 적 ratio),
     * lifesteal (성스러운 홀 — 준 피해의 rate 회복, 한 번에 최대 체력의 cap 까지). (magic — 무기 스킬이 마법 피해 — 은 2026-11-16 무기 스킬과 함께 줄을 뺌)
     */
    public static List<String> traitLines(Obj t, String L, String V) {
        List<String> out = new ArrayList<>();
        if (t == null) return out;
        Double reach = t.numOrNull("reach");
        if (reach != null && reach > 0) out.add("§r" + L + "찌르기: 사거리 " + V + "+" + Js.str(reach) + "칸");
        Obj sweep = t.objOrNull("sweep");
        if (sweep != null) {
            out.add("§r" + L + "넓게 베기: 앞 " + V + Js.str(sweep.num("cone")) + "° · " + Js.str(sweep.num("range")) + "칸" + L + "의");
            out.add("§r" + L + " 다른 적에게 피해 " + V + Js.str(Js.round(sweep.num("ratio") * 100)) + "%");
        }
        Obj quake = t.objOrNull("quake");
        if (quake != null) {
            out.add("§r" + L + "내려찍기: 맞힌 적 둘레 " + V + Js.str(quake.num("radius")) + "칸" + L + "의");
            out.add("§r" + L + " 다른 적에게 피해 " + V + Js.str(Js.round(quake.num("ratio") * 100)) + "%");
        }
        Obj steal = t.objOrNull("lifesteal");
        if (steal != null) {
            out.add("§r" + L + "성스러운 일격: 준 피해의 " + V + Js.str(Js.round(steal.num("rate") * 100)) + "%" + L + " 회복");
            out.add("§r" + L + " (한 번에 최대 체력의 " + Js.str(round1(steal.num("cap") * 100)) + "%까지)");
        }
        return out;
    }

    /**
     * weapons.js skillLines: controls line + name/cooldown and description lines per skill.
     * One skill (hero weapon — stage 10, Java only): "버튼: 스킬" / "웅크리면: 스킬" and "스킬 이름" without a number.
     */
    public static List<String> skillLines(Weapon w, boolean dark) {
        String L = dark ? "§8" : "§7";
        String N = dark ? "§0" : "§f";
        String B = dark ? "§3" : "§b";
        boolean ranged = isRangedType(w.type());
        boolean one = w.skills().size() == 1;
        List<String> out = new ArrayList<>();
        if (one) out.add(ranged ? "§r" + L + "웅크리면: 스킬" : "§r" + L + "버튼: 스킬");
        else out.add(ranged ? "§r" + L + "웅크리면: 스킬1, 길게: 스킬2" : "§r" + L + "버튼: 스킬1, 웅크리면: 스킬2");
        for (int i = 0; i < w.skills().size(); i++) {
            Obj k = w.skills().get(i);
            out.add("§r" + B + "스킬" + (one ? "" : String.valueOf(i + 1)) + " " + N + k.text("name") + " " + L + k.text("cd") + "초");
            out.add("§r" + L + " " + k.text("desc"));
            if (k.truthy("desc2")) out.add("§r" + L + " " + k.text("desc2"));
        }
        return out;
    }

    /** weapons.js enhancedName: "§r<color>+7 그람§r§7 [40렙]" ({@code custom} = anvil name or null). */
    public static String enhancedName(Weapon w, double n, String custom) {
        return "§r" + w.grade().color() + "+" + Js.str(n) + " " + (custom != null ? custom : w.title()) + "§r§7 [" + w.level() + "렙]";
    }

    // ------------------------------------------------------------------ smith (smith.js)

    /** smith.js nextLevelOf: a current hero weapon raised by SMITH.step levels (0.36.0: or a transcend weapon by WEAPON_LEVEL_UP.step), or null. */
    public static SmithStep nextLevelOf(Weapon w) {
        if (w != null && w.concept() != null) {
            // 2026-12-11 컨셉 무기: 같은 종류 · 레벨 · 등급의 예전 조합이 오르는 값 그대로, 같은 컨셉의 다음 레벨 단계로 (그 단계가 없는 컨셉은 오르지 않음)
            WeaponConcepts.Concept c = WeaponConcepts.get(w.concept());
            // 2026-12-30 레바테인 (영웅) 은 등급이 아니라 컨셉으로 초월 값을 씀 (WEAPON_LEVEL_UP.concepts)
            String grade = c != null && levelUpConcept(c.key()) ? LEVEL_UP.strOr("grade", "transcend") : w.grade().id();
            Weapon old = weaponFrom(w.type(), w.level(), grade);
            SmithStep s = old == null ? null : nextLevelOf(old);
            if (c == null || s == null || !c.levels().contains(s.to().level())) return null;
            Weapon to = conceptWeapon(w.type(), c.key(), s.to().level());
            return to == null ? null : new SmithStep(to, s.emerald(), s.ore(), s.gold(), s.items());
        }
        if (w != null && LEVEL_UP != null && !w.legacy() && w.grade().id().equals(LEVEL_UP.strOr("grade", "transcend"))) return nextTranscend(w);
        if (w == null || !w.grade().id().equals("hero") || w.legacy()) return null;
        double next = w.level() + SMITH.num("step");
        if (!isValidWeapon(next, "hero")) return null;
        Obj cost = SMITH.obj("cost").objOrNull(Js.str(w.level()));
        if (cost == null) return null;
        Weapon to = weaponFrom(w.type(), next, "hero");
        return to == null ? null : new SmithStep(to, cost.num("emerald"), cost.num("ore"));
    }

    /** 0.36.0: 초월 무기 한 단계 (WEAPON_LEVEL_UP.cost[지금 레벨] — 골드 + 재료), 마지막 레벨이면 null */
    private static SmithStep nextTranscend(Weapon w) {
        double next = w.level() + LEVEL_UP.numOr("step", 5);
        if (next > LEVEL_UP.numOr("max", 60) || !isValidWeapon(next, w.grade().id(), w.type())) return null;
        Obj cost = LEVEL_UP.obj("cost").objOrNull(Js.str(w.level()));
        if (cost == null) return null;
        Weapon to = weaponFrom(w.type(), next, w.grade().id());
        if (to == null) return null;
        Map<String, Integer> items = new java.util.LinkedHashMap<>();
        Obj it = cost.objOrNull("items");
        if (it != null) for (String id : it.keys()) items.put(id, (int) it.num(id));
        return new SmithStep(to, 0, 0, cost.numOr("gold", 0), java.util.Collections.unmodifiableMap(items));
    }

    /** 2026-12-30 등급과 상관없이 WEAPON_LEVEL_UP 값으로 오르는 컨셉인지 (레바테인) */
    public static boolean levelUpConcept(String concept) {
        List<Object> list = LEVEL_UP == null ? null : LEVEL_UP.listOrNull("concepts");
        return list != null && list.contains(concept);
    }

    /** 2026-12-30 WEAPON_LEVEL_UP 로 오르는 무기를 부르는 말: 컨셉이 정해져 있으면 그 이름 ("레바테인"), 아니면 "초월 무기" */
    public static String levelUpName() {
        List<Object> list = LEVEL_UP == null ? null : LEVEL_UP.listOrNull("concepts");
        List<String> names = new ArrayList<>();
        if (list != null) {
            for (Object o : list) {
                WeaponConcepts.Concept c = WeaponConcepts.get(String.valueOf(o));
                if (c != null) names.add(c.name());
            }
        }
        return names.isEmpty() ? "초월 무기" : String.join(" · ", names);
    }

    /** 0.36.0: 초월 무기 레벨 올리기 규칙이 있는지 (rules_more.json — 순수 규칙에는 없음) */
    public static boolean transcendLevelUp() {
        return LEVEL_UP != null;
    }

    // ------------------------------------------------------------------ helpers

    /** GRADE_LEVELS[gradeId] ?? LEVELS. */
    private static List<Double> gradeLevels(String gradeId) {
        List<Double> list = GRADE_LEVELS.numbersOrNull(gradeId);
        return list != null ? list : LEVELS;
    }

    /** {@code Array.prototype.includes} (SameValueZero: 0 equals -0). */
    static boolean includes(List<Double> list, double x) {
        for (double v : list) if (v == x || (Double.isNaN(v) && Double.isNaN(x))) return true;
        return false;
    }
}
