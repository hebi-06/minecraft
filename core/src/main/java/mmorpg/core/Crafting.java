package mmorpg.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Weapon crafting at the smith (config.js {@code BOSS_CRAFT}, {@code craftMaterials}, {@code craftUseLines}) plus the Java-only
 * recipes of rules_more.json {@code CRAFT_MORE} (stage 12 — the four new weapon types: noble from monster drops only, hero · transcend
 * like BOSS_CRAFT). With pure rules (the parity test) there is no CRAFT_MORE, so everything is exactly the add-on's.
 */
public final class Crafting {
    private Crafting() {}

    private static final Rules R = Rules.get();
    private static final Obj WEAPON_NAMES = R.obj("WEAPON_NAMES");

    /** All recipes: BOSS_CRAFT in order, then CRAFT_MORE (Java overlay). */
    public static final List<Obj> RECIPES = recipes();

    private static List<Obj> recipes() {
        List<Obj> out = new ArrayList<>(R.root().objsOrNull("BOSS_CRAFT"));
        List<Obj> more = R.root().objsOrNull("CRAFT_MORE");
        if (more != null) out.addAll(more);
        return List.copyOf(out);
    }

    /**
     * 2026-12-11 무기 컨셉: 지금 만들 수 있는 무기의 제작법 — 컨셉 무기 하나 (종류 · 컨셉 · 레벨) 마다 하나, 재료 모양은 RECIPES 와 같고
     * {@code type} · {@code grade} (컨셉의 등급) · {@code level} · {@code concept} 가 그 무기의 것. 차례: 컨셉 차례 (일반 → 초월) → 레벨 → 종류.
     * <ul>
     * <li>예전 제작법 (RECIPES — 종류마다 재료가 다름) 은 {@link WeaponConcepts#craftTarget} 의 컨셉 무기를 만듦 (영웅 30 → 심해, 초월 40 → 세계수, 고귀 → 황금).
     * <li>컨셉 제작법 (WEAPON_CONCEPTS.craft) 은 그 컨셉의 모든 종류에 같은 재료 ({@code types} 가 있으면 그 종류만 — 예전 제작법에 없던 종류를 채움).
     * </ul>
     * 2026-12-31 지금 고를 수 있는 직업의 무기만 ({@link Jobs#weaponTypes} — 숨긴 직업의 방패 · 마검 · 창 · 낫 은 제작 창에도 재료 설명에도 없음).
     * 컨셉 규칙이 없으면 (순수 규칙) RECIPES 그대로.
     */
    public static List<Obj> conceptRecipes() {
        if (!WeaponConcepts.enabled()) return RECIPES;
        List<Obj> all = new ArrayList<>();
        List<String> use = Jobs.weaponTypes();
        for (Obj r : RECIPES) {
            Weapon w = use.contains(r.str("type")) ? WeaponConcepts.craftTarget(r.str("type"), r.str("grade"), r.num("level")) : null;
            if (w != null) all.add(forWeapon(r, w));
        }
        for (Obj r : WeaponConcepts.craftRules()) {
            WeaponConcepts.Concept c = WeaponConcepts.get(r.str("concept"));
            if (c == null) continue;
            // types 가 있으면 그 종류만 (예전 보스 무기 제작법에 없던 종류를 채우는 줄 — 심해 활 · 방패, 세계수 검 · 방패)
            List<Object> only = r.has("types") ? r.list("types") : null;
            for (String t : WeaponConcepts.shownTypes(c)) {
                if (only != null && !only.contains(t)) continue;
                Weapon w = Weapons.conceptWeapon(t, c.key(), (int) r.num("level"));
                if (w != null) all.add(forWeapon(r, w));
            }
        }
        List<String> order = WeaponConcepts.keys();
        List<String> types = Weapons.allTypes();
        all.sort(java.util.Comparator.<Obj>comparingInt(r -> order.indexOf(r.str("concept"))).thenComparingDouble(r -> r.num("level"))
                .thenComparingInt(r -> types.indexOf(r.str("type"))));
        return List.copyOf(all);
    }

    /** 제작법에 그 무기의 종류 · 등급 · 레벨 · 컨셉을 적은 것 (재료는 그대로) */
    private static Obj forWeapon(Obj r, Weapon w) {
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        for (String k : r.keys()) if (!k.equals("types") && !k.startsWith("_")) m.put(k, r.get(k));
        m.put("type", w.type());
        m.put("grade", w.grade().id());
        m.put("level", (double) w.level());
        m.put("concept", w.concept());
        return new Obj(java.util.Collections.unmodifiableMap(m), "craft." + w.id());
    }

    /** One material of a recipe: {@code kind} "boss" (BOSS_MATERIALS key) or "drop" (MONSTER_DROPS key). */
    public record Material(String key, String kind, double count) {}

    /**
     * config.js craftMaterials: main boss material, other boss materials, then monster drops. A Java-only recipe without
     * {@code mat} (noble — monster drops only) starts with its drops.
     */
    public static List<Material> craftMaterials(Obj recipe) {
        List<Material> out = new ArrayList<>();
        if (recipe.has("mat")) out.add(new Material(recipe.strOrNull("mat"), "boss", recipe.num("count")));
        addPairs(out, recipe.listOrNull("also"), "boss");
        addPairs(out, recipe.listOrNull("drops"), "drop");
        return out;
    }

    private static void addPairs(List<Material> out, List<Object> pairs, String kind) {
        if (pairs == null) return;
        for (Object p : pairs) {
            List<?> pair = (List<?>) p;
            out.add(new Material((String) pair.get(0), kind, ((Number) pair.get(1)).doubleValue()));
        }
    }

    /**
     * 2026-12-11 무기 컨셉: 재료 설명의 "무기 제작" 줄 — 그 재료를 쓰는 컨셉 무기 ("§r§f심해 단검 §7영웅 8"). 컨셉의 모든 종류가 같은 수를 쓰면
     * 한 줄로 ("§r§f서리 무기 §7희귀 12").
     */
    private static List<String> conceptUseLines(String kind, String key) {
        java.util.Map<String, List<String>> titles = new java.util.LinkedHashMap<>(); // "컨셉|레벨|수" → 그 무기 이름들
        java.util.Map<String, Integer> total = new java.util.HashMap<>(); // "컨셉|레벨" → 제작법 수
        for (Obj r : conceptRecipes()) {
            String group = r.str("concept") + "|" + Js.str(r.num("level"));
            total.merge(group, 1, Integer::sum);
            for (Material m : craftMaterials(r)) {
                if (!m.kind().equals(kind) || !Objects.equals(m.key(), key)) continue;
                Weapon w = Weapons.conceptWeapon(r.str("type"), r.str("concept"), (int) r.num("level"));
                titles.computeIfAbsent(group + "|" + Js.str(m.count()), k -> new ArrayList<>()).add(w == null ? r.str("type") : w.title());
                break;
            }
        }
        List<String> out = new ArrayList<>();
        for (java.util.Map.Entry<String, List<String>> e : titles.entrySet()) {
            String[] k = e.getKey().split("\\|");
            WeaponConcepts.Concept c = WeaponConcepts.get(k[0]);
            Grade g = c == null ? null : R.grade(c.grade());
            String word = g == null ? "" : g.name();
            if (c != null && e.getValue().size() == total.getOrDefault(k[0] + "|" + k[1], 0) && e.getValue().size() > 1) {
                out.add("§r§f" + c.name() + " 무기 §7" + word + " " + k[2]);
            } else {
                for (String t : e.getValue()) out.add("§r§f" + t + " §7" + word + " " + k[2]);
            }
        }
        return out;
    }

    /** The grade word of a recipe line ("영웅" · "초월" — and "고귀" for the Java-only noble recipes). */
    public static String gradeWord(String grade) {
        return switch (grade) {
            case "hero" -> "영웅";
            case "noble" -> "고귀";
            default -> "초월";
        };
    }

    /**
     * config.js craftUseLines: the "보스 무기 제작" lore lines of a material — one per recipe using it
     * ("§r§f그림자 단검 §7영웅 8"), in recipe order (BOSS_CRAFT, then CRAFT_MORE).
     */
    public static List<String> craftUseLines(String kind, String key) {
        if (WeaponConcepts.enabled()) return conceptUseLines(kind, key);
        List<String> out = new ArrayList<>();
        for (Obj r : RECIPES) {
            for (Material m : craftMaterials(r)) {
                if (m.kind().equals(kind) && Objects.equals(m.key(), key)) {
                    String grade = r.str("grade");
                    out.add("§r§f" + WEAPON_NAMES.obj(r.str("type")).text(grade) + " §7" + gradeWord(grade) + " " + Js.str(m.count()));
                    break;
                }
            }
        }
        return out;
    }
}
