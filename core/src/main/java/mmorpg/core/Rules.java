package mmorpg.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Balance data exported from the add-on's config.js ({@code /mmorpg/rules.json} on the classpath,
 * written by tools/export_rules.mjs). Loaded once on first use and frozen (read-only).
 *
 * <p>Top-level keys are the config.js constant names ({@code TYPES}, {@code GRADES}, {@code RUNES}, ...).
 * Object key order is the JS order, so iterating a table here visits entries in the same order as
 * {@code Object.entries} in the add-on.
 *
 * <p>Java-only additions (stage 9 — the add-on is no longer developed): {@code /mmorpg/rules_more.json} is merged
 * on top ({@link #merge}): an object constant gets the overlay's entries (added after the add-on's, or replacing an
 * entry with the same key), an array or scalar constant is replaced, keys starting with "_" are comments.
 * The parity test runs with {@code -Dmmorpg.pureRules=true} (no overlay — exactly the add-on's config.js).
 */
public final class Rules {
    public static final String RESOURCE = "/mmorpg/rules.json";
    /** Java-only additions merged on top of rules.json (new monsters, leveling — stage 9). */
    public static final String MORE = "/mmorpg/rules_more.json";
    /** 2026-11-17 룬 재개발 (tools/rune_set.py 가 씀 — 계열 없는 새 룬 30 · RUNE_SET) — rules_more 위에 같은 방식으로 덧붙임 */
    public static final String RUNE_SET = "/mmorpg/rules_runes.json";
    /** System property: true = rules.json only (parity test). */
    public static final String PURE = "mmorpg.pureRules";

    private final Obj root;
    private final List<Grade> grades;

    private Rules(Map<String, Object> json) {
        this.root = new Obj(freezeMap(json), "rules");
        List<Grade> gs = new ArrayList<>();
        List<Obj> raw = root.objsOrNull("GRADES");
        if (raw == null) throw new IllegalStateException("missing array: rules.GRADES");
        for (int i = 0; i < raw.size(); i++) {
            Obj g = raw.get(i);
            gs.add(new Grade(i, g.str("id"), g.str("name"), g.str("color"), g.str("dark"), g.num("mult"), g.str("icon")));
        }
        this.grades = List.copyOf(gs);
    }

    /** The rules (loaded from the classpath on first call). */
    public static Rules get() {
        return Holder.INSTANCE;
    }

    private static final class Holder {
        private static final Rules INSTANCE = load();
    }

    private static Rules load() {
        Map<String, Object> base = read(RESOURCE);
        if (base == null) throw new IllegalStateException(RESOURCE + " is not on the classpath (generate it with tools/export_rules.mjs)");
        if (!Boolean.getBoolean(PURE)) {
            Map<String, Object> more = read(MORE);
            if (more != null) merge(base, more);
            Map<String, Object> set = read(RUNE_SET);
            if (set != null) merge(base, set);
            applyLook(base);
            resolveExtends(base);
            if (!levelScaleOff()) applyLevelScale(base);
        }
        return new Rules(base);
    }

    /**
     * 2026-12-24 레벨 계수를 끄는지 (시스템 속성 mmorpg.levelScale=off — build.gradle 이 서버 게임 시험 (runGameTest) 에만 줌): 서버 게임 시험은 패턴 · 피해 ·
     * 체력을 설계 숫자 (1렙 단위) 로 봄. 계수 자체는 core 시험 (LevelScale · Rules) 과 화면 시험 (배포와 같은 숫자) 이 봄
     */
    public static boolean levelScaleOff() {
        return "off".equals(System.getProperty("mmorpg.levelScale"));
    }

    /**
     * 2026-12-24 레벨 계수 ({@link LevelScale} — rules_more {@code LEVEL_SCALE}): 몬스터 · 보스의 속 값을 그 레벨의 계수만큼 (갈래 뒤 — 갈래도 제 레벨로).
     * 몬스터: hp × 계수 × monsterHp · 어디 있든 attack × 계수 × monsterAttack. 보스: 어디 있든 "hp" · "…Hp" (마리 · 소품 · 부하) 와 bossHpPaths
     * (부위 체력 · 깨는 데 드는 피해 — 바탕 키 또는 갈래의 바탕 키로) × 계수. 보스 공격은 서버 BossKit.bossHit 이 곱함 (설정 값은 그대로)
     */
    @SuppressWarnings("unchecked")
    static void applyLevelScale(Map<String, Object> base) {
        if (!(base.get("LEVEL_SCALE") instanceof Map<?, ?> raw)) return;
        Map<String, Object> cfg = (Map<String, Object>) raw;
        double top = num(cfg.get("top"), 1);
        if (!(top > 1)) return;
        double from = num(cfg.get("fromLevel"), 1);
        double to = num(cfg.get("toLevel"), 60);
        java.util.function.DoubleUnaryOperator g = lv -> {
            double l = Math.max(from, Math.min(to, lv));
            return Math.pow(top, (l - from) / Math.max(1, to - from));
        };
        double mHp = num(cfg.get("monsterHp"), 1);
        double mAtk = num(cfg.get("monsterAttack"), 1);
        if (base.get("MONSTERS") instanceof Map<?, ?> mons) {
            Map<String, Object> out = new LinkedHashMap<>((Map<String, Object>) mons);
            for (Map.Entry<String, Object> e : out.entrySet()) {
                if (!(e.getValue() instanceof Map<?, ?> m) || !(m.get("level") instanceof Number lv)) continue;
                Map<String, Object> d = (Map<String, Object>) deepCopy(m);
                double k = g.applyAsDouble(lv.doubleValue());
                if (d.get("hp") instanceof Number hp) d.put("hp", round1(hp.doubleValue() * k * mHp));
                scaleKeys(d, key -> key.equals("attack"), k * mAtk);
                e.setValue(d);
            }
            base.put("MONSTERS", out);
        }
        List<String> paths = new ArrayList<>();
        if (cfg.get("bossHpPaths") instanceof List<?> l) for (Object o : l) paths.add(String.valueOf(o));
        if (base.get("BOSSES") instanceof Map<?, ?> bosses) {
            Map<String, Object> out = new LinkedHashMap<>((Map<String, Object>) bosses);
            for (Map.Entry<String, Object> e : out.entrySet()) {
                if (!(e.getValue() instanceof Map<?, ?> b) || !(b.get("level") instanceof Number lv)) continue;
                Map<String, Object> d = (Map<String, Object>) deepCopy(b);
                double k = g.applyAsDouble(lv.doubleValue());
                scaleKeys(d, key -> key.equals("hp") || key.endsWith("Hp"), k);
                String variant = d.get("variantOf") instanceof String s ? s : null;
                for (String p : paths) {
                    String[] parts = p.split("\\.");
                    if (parts.length < 2 || !(parts[0].equals(e.getKey()) || parts[0].equals(variant))) continue;
                    Map<String, Object> at = d;
                    for (int i = 1; i < parts.length - 1 && at != null; i++) at = at.get(parts[i]) instanceof Map<?, ?> n ? (Map<String, Object>) n : null;
                    if (at != null && at.get(parts[parts.length - 1]) instanceof Number v) at.put(parts[parts.length - 1], round1(v.doubleValue() * k));
                }
                e.setValue(d);
            }
            base.put("BOSSES", out);
        }
    }

    /** 표 안 (목록 속까지) 의 이름이 맞는 숫자 · 숫자 목록을 k 배 (소수 첫째 자리) */
    @SuppressWarnings("unchecked")
    private static void scaleKeys(Map<String, Object> m, java.util.function.Predicate<String> key, double k) {
        for (Map.Entry<String, Object> e : m.entrySet()) {
            Object v = e.getValue();
            if (key.test(e.getKey()) && v instanceof Number n) e.setValue(round1(n.doubleValue() * k));
            else if (v instanceof Map<?, ?> sub) scaleKeys((Map<String, Object>) sub, key, k);
            else if (v instanceof List<?> l) {
                for (Object x : l) if (x instanceof Map<?, ?> sub) scaleKeys((Map<String, Object>) sub, key, k);
            }
        }
    }

    private static double num(Object o, double def) {
        return o instanceof Number n ? n.doubleValue() : def;
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }

    /** A JSON object resource (null if missing). */
    private static Map<String, Object> read(String resource) {
        try (InputStream in = Rules.class.getResourceAsStream(resource)) {
            if (in == null) return null;
            return Json.parseObject(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read " + resource, e);
        }
    }

    /**
     * Merge an overlay into rules (in place): object + object → the overlay's entries are put into the object (new keys
     * after the existing ones, same key replaced as a whole); anything else is replaced. Keys starting with "_" are skipped.
     */
    @SuppressWarnings("unchecked")
    static void merge(Map<String, Object> base, Map<String, Object> overlay) {
        for (Map.Entry<String, Object> e : overlay.entrySet()) {
            String k = e.getKey();
            if (k.startsWith("_")) continue;
            Object old = base.get(k);
            if (old instanceof Map && e.getValue() instanceof Map) {
                Map<String, Object> into = new LinkedHashMap<>((Map<String, Object>) old);
                for (Map.Entry<String, Object> x : ((Map<String, Object>) e.getValue()).entrySet()) {
                    if (!x.getKey().startsWith("_")) into.put(x.getKey(), x.getValue());
                }
                base.put(k, into);
            } else base.put(k, e.getValue());
        }
    }

    /**
     * 2026-12-20 보스 모습 덮기 (rules_more {@code BOSS_LOOK} — 애드온에서 옮긴 보스 항목 (rules.json, 대조 시험의 순수 규칙) 은 그대로 두고 안까지 합침:
     * PC 모델로 바꾼 수르트의 크기 · 몸 상자 · 이름표 높이 — 사용자 "보스 모델링 … 수르트 … pc 서버로 옮긴 만큼 더 손볼거고"). 갈래 (extends) 보다 먼저.
     */
    @SuppressWarnings("unchecked")
    static void applyLook(Map<String, Object> base) {
        if (!(base.get("BOSS_LOOK") instanceof Map<?, ?> look) || !(base.get("BOSSES") instanceof Map<?, ?> bosses)) return;
        Map<String, Object> out = new LinkedHashMap<>((Map<String, Object>) bosses);
        for (Map.Entry<?, ?> e : look.entrySet()) {
            String k = String.valueOf(e.getKey());
            if (k.startsWith("_") || !(e.getValue() instanceof Map<?, ?> v) || !(out.get(k) instanceof Map<?, ?> b)) continue;
            out.put(k, deepMerge((Map<String, Object>) b, (Map<String, Object>) v));
        }
        base.put("BOSSES", out);
    }

    /**
     * 2026-12-19 갈래 (5장 성벽 위의 수르트 surtr_wall): 표 상수의 항목에 {@code "extends": "<같은 표의 키>"} 가 있으면 그 항목을 바탕으로 깊게 합침
     * (표 + 표 → 안까지 합침, 그 밖은 갈래 값 — {@code "extends"} 는 지우고 {@code "variantOf"} 에 바탕 키 — 보스 엔티티 · 유물 드롭 표는 바탕 것). 바탕이 없거나 바탕도 갈래면 오류.
     */
    @SuppressWarnings("unchecked")
    static void resolveExtends(Map<String, Object> base) {
        for (Map.Entry<String, Object> c : base.entrySet()) {
            if (!(c.getValue() instanceof Map<?, ?> table)) continue;
            Map<String, Object> t = (Map<String, Object>) table;
            Map<String, Object> out = null;
            for (Map.Entry<String, Object> e : t.entrySet()) {
                if (!(e.getValue() instanceof Map<?, ?> v) || !(v.get("extends") instanceof String from)) continue;
                Object b = t.get(from);
                if (!(b instanceof Map<?, ?> bm) || bm.containsKey("extends")) throw new IllegalStateException(c.getKey() + "." + e.getKey() + " extends " + from);
                Map<String, Object> merged = deepMerge((Map<String, Object>) bm, (Map<String, Object>) v);
                merged.remove("extends");
                merged.put("variantOf", from);
                if (out == null) out = new LinkedHashMap<>(t);
                out.put(e.getKey(), merged);
            }
            if (out != null) c.setValue(out);
        }
    }

    /** 바탕 a 위에 b (표 + 표 → 안까지 합침 · 그 밖은 b) — 새 표 (안의 표 · 목록까지 새로 — 얼릴 때 바탕과 나누지 않게, a · b 는 그대로) */
    @SuppressWarnings("unchecked")
    static Map<String, Object> deepMerge(Map<String, Object> a, Map<String, Object> b) {
        Map<String, Object> out = (Map<String, Object>) deepCopy(a);
        for (Map.Entry<String, Object> e : b.entrySet()) {
            Object old = out.get(e.getKey());
            out.put(e.getKey(), old instanceof Map && e.getValue() instanceof Map
                    ? deepMerge((Map<String, Object>) old, (Map<String, Object>) e.getValue()) : deepCopy(e.getValue()));
        }
        return out;
    }

    /** 표 · 목록을 안까지 새로 (그 밖은 그대로) */
    @SuppressWarnings("unchecked")
    static Object deepCopy(Object v) {
        if (v instanceof Map<?, ?> m) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : m.entrySet()) out.put((String) e.getKey(), deepCopy(e.getValue()));
            return out;
        }
        if (v instanceof List<?> l) {
            List<Object> out = new java.util.ArrayList<>(l.size());
            for (Object x : l) out.add(deepCopy(x));
            return out;
        }
        return v;
    }

    /** True when the Java-only overlay is in (not the parity test's pure rules). */
    public static boolean hasMore() {
        return !Boolean.getBoolean(PURE) && Rules.class.getResource(MORE) != null;
    }

    // ------------------------------------------------------------------ typed accessors

    /** The whole document (one key per config.js constant). */
    public Obj root() {
        return root;
    }

    /** An object constant, e.g. {@code obj("TYPES")}. */
    public Obj obj(String name) {
        return root.obj(name);
    }

    /** A number constant, e.g. {@code num("CRIT_CAP")}. */
    public double num(String name) {
        return root.num(name);
    }

    /** An array constant of numbers, e.g. {@code numbers("LEVELS")}. */
    public List<Double> numbers(String name) {
        List<Double> v = root.numbersOrNull(name);
        if (v == null) throw new IllegalStateException("missing array: rules." + name);
        return v;
    }

    /** An array constant of strings, e.g. {@code strings("TYPE_ORDER")}. */
    public List<String> strings(String name) {
        List<Object> raw = root.list(name);
        List<String> out = new ArrayList<>(raw.size());
        for (Object o : raw) {
            if (!(o instanceof String s)) throw new IllegalStateException("rules." + name + " has a non-string element");
            out.add(s);
        }
        return List.copyOf(out);
    }

    /** GRADES in order. */
    public List<Grade> grades() {
        return grades;
    }

    /** The grade with this id ({@code GRADES.find(g => g.id === id)}), or null. */
    public Grade grade(String id) {
        for (Grade g : grades) if (g.id().equals(id)) return g;
        return null;
    }

    // ------------------------------------------------------------------ freezing

    private static Map<String, Object> freezeMap(Map<String, Object> map) {
        map.replaceAll((k, v) -> freeze(v));
        return Collections.unmodifiableMap(map);
    }

    @SuppressWarnings("unchecked")
    private static Object freeze(Object v) {
        if (v instanceof Map) return freezeMap((Map<String, Object>) v);
        if (v instanceof List) {
            List<Object> list = (List<Object>) v;
            list.replaceAll(Rules::freeze);
            return Collections.unmodifiableList(list);
        }
        return v;
    }
}
