package mmorpg.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleSupplier;

/**
 * 2026-12-27 낚시 · 채집 · 도감 · 요리 규칙 (사용자 "낚시랑 채집 컨텐츠 만들고 싶음 도감 컨텐츠도" — 카드: 셋 다 한 번에 · 게이지 붙잡기 · 도감 보상 칭호 · 꾸미기 + 작은 영구
 * 스탯 + 골드 · 재료 · 전설 물고기 · 요리). 표는 leisure.json (tools/leisure_data.py 가 만듦). 마인크래프트를 모르는 순수 계산 — 서버 (mmorpg.fabric.leisure) 가 부름.
 * <ul>
 * <li>물고기: 섬 · 물 (바다 · 민물 · 논 · 폭포 밑) · 낮밤 · 날씨로 고를 수 있는 것 → 등급 무게 (× 운) 로 하나, 크기 (작은 것이 흔함)</li>
 * <li>게이지 ({@link Gauge}): 길이 100 막대 — Shift 를 누르면 붙잡는 칸이 오른쪽으로, 떼면 왼쪽으로 흐름 · 물고기가 칸 안이면 채움이 오르고 밖이면 내림 · 가득 = 낚음 · 0 = 놓침</li>
 * <li>숙련 (낚시 · 채집 1 ~ 30): 경험치 = 등급마다 · 완벽 × 1.5 · 레벨마다 칸 · 운 · 채집 빠르기</li>
 * <li>도감: 물고기 74 · 채집 48 · 표류물 12 · 요리 12 — 모은 수마다 보상 (칭호 · 오라 · 작은 영구 스탯 · 골드 · 재료), 섬 물고기 여섯 · 전설</li>
 * <li>요리: 재료 (등급 이상 물고기 · 채집물 · 채집 종류) → 음식 (스탯 트리 종류의 버프 · 하나만)</li>
 * </ul>
 */
public final class Leisure {
    private Leisure() {}

    public static final String RESOURCE = "/mmorpg/leisure.json";
    public static final String LEGEND = "legend";
    /** 도감 분류 (창 탭 차례) */
    public static final List<String> CATEGORIES = List.of("fish", "gather", "drift", "food");

    public record Region(String id, String name, int level, int color, int order) {}

    public record GradeRule(double weight, int fishXp, int gatherXp, double sell, double gatherSell, double speed, double change, double gain, double drain) {}

    public record Behavior(double speed, double change, double jump) {}

    /** 물고기 (legend = 전설 줄 — 폭포 밑 · 숙련 · 조건) */
    public record Fish(String id, String name, String grade, String region, String water, String time, String weather, double minSize, double maxSize,
                       String behavior, String shape, List<String> colors, String pattern, String lore, boolean legend) {
        public int gradeIndex() {
            return Leisure.gradeIndex(grade);
        }
    }

    public record Drift(String id, String name, String grade, String lore) {}

    public record Gather(String id, String name, String grade, String region, String kind, String time, List<String> colors, String lore) {}

    /** 요리 재료 하나: fishGrade (이 등급 이상 물고기 — null 이면 물고기 아님) · water · regions (빈 = 어디든) · gather (채집물 id) · kind (채집 종류) · n */
    public record Need(String fishGrade, String water, List<String> regions, String gather, String kind, int n) {
        public String text() {
            if (gather != null) return entryName(gather) + " ×" + n;
            if (kind != null) return kindName(kind) + " ×" + n;
            StringBuilder b = new StringBuilder();
            if (!regions.isEmpty()) {
                List<String> names = new ArrayList<>();
                for (String r : regions) names.add(region(r) == null ? r : region(r).name());
                b.append(String.join(" · ", names)).append(' ');
            }
            if (water != null) b.append(water.equals("sea") ? "바다 " : "민물 ");
            b.append(gradeName(fishGrade)).append(gradeIndex(fishGrade) > 0 ? " 이상 " : " ").append("물고기 ×").append(n);
            return b.toString();
        }
    }

    public record Food(String id, String name, String grade, List<Need> needs, Map<String, Double> buff, String lore) {}

    public record Rod(int tier, String id, String name, String grade, double zone, double waitMult, double luck, double silver, int level, int gold, int dex) {}

    /** 도감 보상 한 칸: 분류 · 모은 수 · 칭호 · 오라 · 영구 스탯 · 골드 · 실버 기본 · 재료 [id, 수] */
    public record Milestone(String category, int at, String title, String aura, Map<String, Double> stats, int gold, double silver, List<Object[]> items) {
        public String key() {
            return category + ":" + at;
        }
    }

    record Data(List<String> grades, Map<String, GradeRule> rules, Map<String, Behavior> behaviors, List<Region> regions, List<Fish> fish, List<Drift> drifts,
                List<Gather> gather, List<Food> foods, List<Rod> rods, List<Milestone> milestones, Obj root) {}

    private static final Data DATA = load();
    private static final Map<String, Object> BY_ID = new HashMap<>();

    static {
        for (Fish f : DATA.fish) BY_ID.put(f.id(), f);
        for (Drift d : DATA.drifts) BY_ID.put(d.id(), d);
        for (Gather g : DATA.gather) BY_ID.put(g.id(), g);
        for (Food f : DATA.foods) BY_ID.put(f.id(), f);
    }

    private static Data load() {
        Obj root;
        try (InputStream in = Leisure.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IllegalStateException(RESOURCE + " 이 없음");
            root = new Obj(Json.parseObject(new String(in.readAllBytes(), StandardCharsets.UTF_8)), "leisure");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        List<String> grades = new ArrayList<>();
        for (Object o : root.list("grades")) grades.add(String.valueOf(o));
        Map<String, GradeRule> rules = new LinkedHashMap<>();
        Obj gr = root.obj("gradeRules");
        for (String g : grades) {
            Obj o = gr.obj(g);
            rules.put(g, new GradeRule(o.num("weight"), (int) o.num("fishXp"), (int) o.num("gatherXp"), o.num("sell"), o.num("gatherSell"), o.num("speed"),
                    o.num("change"), o.num("gain"), o.num("drain")));
        }
        Map<String, Behavior> beh = new LinkedHashMap<>();
        Obj bo = root.obj("behavior");
        for (String k : bo.keys()) {
            Obj o = bo.obj(k);
            beh.put(k, new Behavior(o.num("speed"), o.num("change"), o.num("jump")));
        }
        List<Region> regions = new ArrayList<>();
        int ord = 0;
        for (Obj o : root.objsOrNull("regions")) regions.add(new Region(o.str("id"), o.str("name"), (int) o.num("level"), Integer.parseInt(o.str("color"), 16), ord++));
        List<Fish> fish = new ArrayList<>();
        for (Obj o : root.objsOrNull("fish")) {
            List<Double> size = o.numbersOrNull("size");
            fish.add(new Fish(o.str("id"), o.str("name"), o.str("grade"), o.str("region"), o.str("water"), o.str("time"), o.str("weather"), size.get(0), size.get(1),
                    o.str("behavior"), o.str("shape"), strings(o.list("colors")), o.str("pattern"), o.str("lore"), o.truthy("legend")));
        }
        List<Drift> drifts = new ArrayList<>();
        for (Obj o : root.objsOrNull("drifts")) drifts.add(new Drift(o.str("id"), o.str("name"), o.str("grade"), o.str("lore")));
        List<Gather> gather = new ArrayList<>();
        for (Obj o : root.objsOrNull("gather")) {
            gather.add(new Gather(o.str("id"), o.str("name"), o.str("grade"), o.str("region"), o.str("kind"), o.str("time"), strings(o.list("colors")), o.str("lore")));
        }
        List<Food> foods = new ArrayList<>();
        for (Obj o : root.objsOrNull("foods")) {
            List<Need> needs = new ArrayList<>();
            for (Obj n : o.objsOrNull("needs")) {
                List<String> regs = n.has("regions") ? strings(n.list("regions")) : List.of();
                needs.add(new Need(n.strOrNull("fish"), n.strOrNull("water"), regs, n.strOrNull("gather"), n.strOrNull("kind"), (int) n.num("n")));
            }
            Map<String, Double> buff = new LinkedHashMap<>();
            Obj b = o.obj("buff");
            for (String k : b.keys()) buff.put(k, b.num(k));
            foods.add(new Food(o.str("id"), o.str("name"), o.str("grade"), List.copyOf(needs), Map.copyOf(buff), o.str("lore")));
        }
        List<Rod> rods = new ArrayList<>();
        int tier = 0;
        for (Obj o : root.objsOrNull("rods")) {
            rods.add(new Rod(tier++, o.str("id"), o.str("name"), o.str("grade"), o.num("zone"), o.num("wait"), o.num("luck"), o.num("silver"), (int) o.num("level"),
                    (int) o.num("gold"), (int) o.num("dex")));
        }
        List<Milestone> ms = new ArrayList<>();
        Obj dex = root.obj("dex");
        for (String cat : CATEGORIES) {
            for (Obj o : dex.objsOrNull(cat)) {
                Map<String, Double> stats = new LinkedHashMap<>();
                Obj so = o.objOrNull("stats");
                if (so != null) for (String k : so.keys()) stats.put(k, so.num(k));
                List<Object[]> items = new ArrayList<>();
                List<Object> raw = o.listOrNull("items");
                if (raw != null) {
                    for (Object it : raw) {
                        if (it instanceof List<?> l && l.size() == 2) items.add(new Object[] {String.valueOf(l.get(0)), ((Number) l.get(1)).intValue()});
                    }
                }
                ms.add(new Milestone(cat, (int) o.num("at"), o.strOrNull("title"), o.strOrNull("aura"), Map.copyOf(stats), (int) o.numOr("gold", 0), o.numOr("silver", 0),
                        List.copyOf(items)));
            }
        }
        return new Data(List.copyOf(grades), rules, beh, List.copyOf(regions), List.copyOf(fish), List.copyOf(drifts), List.copyOf(gather), List.copyOf(foods),
                List.copyOf(rods), List.copyOf(ms), root);
    }

    private static List<String> strings(List<Object> l) {
        List<String> out = new ArrayList<>();
        for (Object o : l) out.add(String.valueOf(o));
        return List.copyOf(out);
    }

    // ------------------------------------------------------------ 표

    public static List<String> grades() {
        return DATA.grades;
    }

    public static int gradeIndex(String grade) {
        int i = DATA.grades.indexOf(grade);
        return Math.max(0, i);
    }

    /** 등급 이름 (일반 · 희귀 · 고귀 · 영웅 · 초월) */
    public static String gradeName(String grade) {
        try {
            Grade g = Rules.get().grade(grade);
            if (g != null) return g.name();
        } catch (RuntimeException ignored) {
            // 규칙이 없는 시험
        }
        return switch (grade == null ? "" : grade) {
            case "rare" -> "희귀";
            case "noble" -> "고귀";
            case "hero" -> "영웅";
            case "transcend" -> "초월";
            default -> "일반";
        };
    }

    /** 등급 색 (사용자 규칙: 일반 흰 · 희귀 파랑 · 고귀 보라 · 영웅 주황 · 초월 빨강) */
    public static int gradeColor(String grade) {
        return switch (grade == null ? "" : grade) {
            case "rare" -> 0x4FA3FF;
            case "noble" -> 0xB66BFF;
            case "hero" -> 0xFF9A2E;
            case "transcend" -> 0xFF4A4A;
            default -> 0xF2F2F2;
        };
    }

    /** 등급 글자 색 (§ 코드) */
    public static String gradeCode(String grade) {
        return switch (grade == null ? "" : grade) {
            case "rare" -> "§9";
            case "noble" -> "§d";
            case "hero" -> "§6";
            case "transcend" -> "§c";
            default -> "§f";
        };
    }

    public static GradeRule rule(String grade) {
        GradeRule r = DATA.rules.get(grade);
        return r == null ? DATA.rules.get(DATA.grades.get(0)) : r;
    }

    public static Behavior behavior(String id) {
        Behavior b = DATA.behaviors.get(id);
        return b == null ? DATA.behaviors.get("calm") : b;
    }

    public static List<Region> regions() {
        return DATA.regions;
    }

    public static Region region(String id) {
        for (Region r : DATA.regions) if (r.id().equals(id)) return r;
        return null;
    }

    public static List<Fish> fish() {
        return DATA.fish;
    }

    public static List<Drift> drifts() {
        return DATA.drifts;
    }

    public static List<Gather> gather() {
        return DATA.gather;
    }

    public static List<Food> foods() {
        return DATA.foods;
    }

    public static List<Rod> rods() {
        return DATA.rods;
    }

    public static Rod rod(int tier) {
        return DATA.rods.get(Math.max(0, Math.min(DATA.rods.size() - 1, tier)));
    }

    public static Rod rodById(String id) {
        for (Rod r : DATA.rods) if (r.id().equals(id)) return r;
        return null;
    }

    public static Fish fishById(String id) {
        return BY_ID.get(id) instanceof Fish f ? f : null;
    }

    public static Gather gatherById(String id) {
        return BY_ID.get(id) instanceof Gather g ? g : null;
    }

    public static Drift driftById(String id) {
        return BY_ID.get(id) instanceof Drift d ? d : null;
    }

    public static Food foodById(String id) {
        return BY_ID.get(id) instanceof Food f ? f : null;
    }

    /** 도감 항목 id 가 있는지 (물고기 · 채집물 · 표류물 · 요리) */
    public static boolean known(String id) {
        return BY_ID.containsKey(id);
    }

    /** 항목 이름 (없으면 id) */
    public static String entryName(String id) {
        Object o = BY_ID.get(id);
        if (o instanceof Fish f) return f.name();
        if (o instanceof Gather g) return g.name();
        if (o instanceof Drift d) return d.name();
        if (o instanceof Food f) return f.name();
        return id;
    }

    /** 항목 등급 (없으면 common) */
    public static String entryGrade(String id) {
        Object o = BY_ID.get(id);
        if (o instanceof Fish f) return f.grade();
        if (o instanceof Gather g) return g.grade();
        if (o instanceof Drift d) return d.grade();
        if (o instanceof Food f) return f.grade();
        return "common";
    }

    /** 항목 분류 (fish · gather · drift · food — 없으면 "") */
    public static String category(String id) {
        Object o = BY_ID.get(id);
        if (o instanceof Fish) return "fish";
        if (o instanceof Gather) return "gather";
        if (o instanceof Drift) return "drift";
        if (o instanceof Food) return "food";
        return "";
    }

    /** 분류의 항목 id (도감 차례) */
    public static List<String> entries(String category) {
        List<String> out = new ArrayList<>();
        switch (category) {
            case "fish" -> {
                for (Region r : DATA.regions) for (Fish f : DATA.fish) if (f.region().equals(r.id())) out.add(f.id());
                for (Fish f : DATA.fish) if (f.legend()) out.add(f.id());
            }
            case "gather" -> {
                for (Region r : DATA.regions) for (Gather g : DATA.gather) if (g.region().equals(r.id())) out.add(g.id());
            }
            case "drift" -> {
                for (Drift d : DATA.drifts) out.add(d.id());
            }
            case "food" -> {
                for (Food f : DATA.foods) out.add(f.id());
            }
            default -> {
            }
        }
        return out;
    }

    public static String kindName(String kind) {
        return switch (kind == null ? "" : kind) {
            case "herb" -> "약초";
            case "flower" -> "꽃";
            case "ore" -> "광석";
            case "crystal" -> "수정";
            case "shell" -> "조개";
            case "bug" -> "곤충";
            case "mushroom" -> "버섯";
            default -> "채집물";
        };
    }

    public static String waterName(String water) {
        return switch (water == null ? "" : water) {
            case "sea" -> "바다";
            case "paddy" -> "논";
            case "fall" -> "폭포 밑";
            default -> "민물";
        };
    }

    public static String timeName(String time) {
        return switch (time == null ? "" : time) {
            case "day" -> "낮";
            case "night" -> "밤";
            default -> "언제나";
        };
    }

    public static String weatherName(String weather) {
        return switch (weather == null ? "" : weather) {
            case "rain" -> "비";
            case "thunder" -> "천둥";
            default -> "";
        };
    }

    public static double num(String path, double fallback) {
        Obj o = DATA.root;
        String[] parts = path.split("\\.");
        for (int i = 0; i < parts.length - 1; i++) {
            o = o.objOrNull(parts[i]);
            if (o == null) return fallback;
        }
        return o.numOr(parts[parts.length - 1], fallback);
    }

    // ------------------------------------------------------------ 물고기 고르기

    /** 물 종류가 맞는지: sea = 바다만 · fresh = 민물 · 논 · 폭포 밑 · paddy = 논만 · fall = 폭포 밑만 */
    public static boolean waterFits(String fishWater, String here) {
        return switch (fishWater) {
            case "sea" -> "sea".equals(here);
            case "fresh" -> !"sea".equals(here);
            case "paddy" -> "paddy".equals(here);
            case "fall" -> "fall".equals(here);
            default -> true;
        };
    }

    /** 날씨가 맞는지: rain = 비 · 천둥 · thunder = 천둥만 */
    public static boolean weatherFits(String fishWeather, boolean rain, boolean thunder) {
        return switch (fishWeather) {
            case "rain" -> rain || thunder;
            case "thunder" -> thunder;
            default -> true;
        };
    }

    /** 이 사람이 지금 낚을 수 있는 물고기의 조건 (낚시 자리 · 때 · 숙련 · 전설 조건) */
    public record Spot(String region, String water, boolean night, boolean rain, boolean thunder, int mastery, boolean andvari, boolean loki) {}

    /** 고를 수 있는 물고기 (섬 · 물 · 때 · 날씨 · 숙련 문) — 빈 목록이면 그 섬의 일반 물고기 (물 상관없이) */
    public static List<Fish> pool(Spot s) {
        Obj gates = DATA.root.obj("mastery").obj("fish").obj("gates");
        int heroGate = (int) gates.numOr("hero", 0), transGate = (int) gates.numOr("transcend", 0), legendGate = (int) gates.numOr("legend", 0);
        List<Fish> out = new ArrayList<>();
        for (Fish f : DATA.fish) {
            boolean legendFish = f.legend();
            if (legendFish) {
                if (s.mastery() < legendGate || !"fall".equals(s.water())) continue;
                if (f.id().equals("legend_andvari") && !s.andvari()) continue;
                if (f.id().equals("legend_loki_salmon") && !s.loki()) continue;
            } else if (!f.region().equals(s.region())) {
                continue;
            }
            if (!waterFits(f.water(), s.water())) continue;
            if (f.time().equals("day") && s.night() || f.time().equals("night") && !s.night()) continue;
            if (!weatherFits(f.weather(), s.rain(), s.thunder())) continue;
            int gi = f.gradeIndex();
            if (gi >= 3 && s.mastery() < heroGate) continue;
            if (gi >= 4 && !legendFish && s.mastery() < transGate) continue;
            out.add(f);
        }
        if (out.stream().noneMatch(f -> !f.legend())) {
            for (Fish f : DATA.fish) if (f.region().equals(s.region()) && f.gradeIndex() == 0) out.add(f);
        }
        if (out.isEmpty()) {
            Fish any = fishById("midgard_scad");
            if (any != null) out.add(any);
        }
        return out;
    }

    /** 등급 무게 × 운: 일반은 그대로, 위 등급은 × (1 + 운 % × 등급 순번 / 2) — 전설은 초월 무게 × 0.25 */
    public static double weight(Fish f, double luck) {
        double w = rule(f.grade()).weight();
        int gi = f.gradeIndex();
        if (gi > 0) w *= 1 + Math.max(0, luck) / 100 * gi / 2;
        if (f.legend()) w *= 0.25;
        return w;
    }

    /** 고르기 (r = 0 이상 1 미만) */
    public static Fish roll(List<Fish> pool, double luck, double r) {
        double total = 0;
        for (Fish f : pool) total += weight(f, luck);
        double at = Math.max(0, Math.min(0.999999, r)) * total;
        for (Fish f : pool) {
            at -= weight(f, luck);
            if (at < 0) return f;
        }
        return pool.get(pool.size() - 1);
    }

    /** 표류물이 걸리는 확률 % (물 종류마다) */
    public static double driftChance(String water) {
        Obj d = DATA.root.obj("bite").obj("driftChance");
        return d.numOr(water == null ? "fresh" : water, 3);
    }

    /** 표류물 고르기 (등급 무게 × 운) */
    public static Drift rollDrift(double luck, double r) {
        double total = 0;
        for (Drift d : DATA.drifts) total += dw(d, luck);
        double at = Math.max(0, Math.min(0.999999, r)) * total;
        for (Drift d : DATA.drifts) {
            at -= dw(d, luck);
            if (at < 0) return d;
        }
        return DATA.drifts.get(DATA.drifts.size() - 1);
    }

    private static double dw(Drift d, double luck) {
        double w = rule(d.grade()).weight();
        int gi = gradeIndex(d.grade());
        if (gi > 0) w *= 1 + Math.max(0, luck) / 100 * gi / 2;
        return w;
    }

    /** 크기 (cm, 소수 한 자리): 작은 것이 흔함 (r^1.6), 완벽하게 낚으면 위로 10% 더 */
    public static double size(Fish f, double r, boolean perfect) {
        double t = Math.pow(Math.max(0, Math.min(1, r)), 1.6);
        if (perfect) t = Math.min(1.1, t + 0.1);
        double v = f.minSize() + (f.maxSize() - f.minSize()) * t;
        return Math.round(v * 10) / 10.0;
    }

    /** 크기 몫 (0 = 가장 작음 · 1 = 가장 큼 · 1.1 = 완벽으로 넘침) */
    public static double sizeT(Fish f, double size) {
        double span = f.maxSize() - f.minSize();
        return span <= 0 ? 0.5 : (size - f.minSize()) / span;
    }

    /** 입질까지 기다리는 틱 (낚싯대 · 물고기 떼 · 비) */
    public static int biteWait(Rod rod, boolean school, boolean rain, double r) {
        Obj b = DATA.root.obj("bite");
        double t = b.num("min") + (b.num("max") - b.num("min")) * Math.max(0, Math.min(1, r));
        t *= rod == null ? 1 : rod.waitMult();
        if (school) t *= b.num("school");
        if (rain) t *= b.num("rain");
        return (int) Math.max(30, Math.round(t));
    }

    /** 입질 창 (우클릭할 시간 — 틱) */
    public static int nibbleTicks() {
        return (int) DATA.root.obj("bite").numOr("nibble", 40);
    }

    // ------------------------------------------------------------ 파는 값

    /** 물고기 파는 값 (실버): 등급 기본 × 섬 레벨 실버 단위 × (0.7 + 0.6 × 크기 몫) */
    public static long fishPrice(Fish f, double size) {
        Region r = region(f.region());
        int level = r == null ? 30 : r.level();
        double t = Math.max(0, Math.min(1.1, sizeT(f, size)));
        return Math.max(1, SilverScale.amount(rule(f.grade()).sell() * (0.7 + 0.6 * t), level));
    }

    public static long gatherPrice(Gather g) {
        Region r = region(g.region());
        return Math.max(1, SilverScale.amount(rule(g.grade()).gatherSell(), r == null ? 30 : r.level()));
    }

    public static long driftPrice(Drift d) {
        return Math.max(1, SilverScale.amount(rule(d.grade()).sell() * 1.5, 30));
    }

    /** 낚싯대 값 (실버 — 0 이면 실버로 사지 않음) */
    public static long rodSilver(Rod r) {
        return r.silver() <= 0 ? 0 : SilverScale.amount(r.silver(), r.level());
    }

    // ------------------------------------------------------------ 숙련

    public static int masteryMax() {
        return (int) DATA.root.obj("mastery").num("max");
    }

    /** 레벨 lv → lv + 1 에 필요한 경험치 */
    public static long need(int lv) {
        Obj m = DATA.root.obj("mastery");
        return Math.round(m.num("base") * Math.pow(Math.max(1, lv), m.num("exp")));
    }

    /** 쌓인 경험치 → 레벨 (1 ~ max) */
    public static int level(long xp) {
        int lv = 1;
        long left = Math.max(0, xp);
        while (lv < masteryMax() && left >= need(lv)) {
            left -= need(lv);
            lv++;
        }
        return lv;
    }

    /** 이 레벨 안에서 쌓은 것 · 필요한 것 {in, need} (최대면 {0, 0}) */
    public static long[] progress(long xp) {
        int lv = 1;
        long left = Math.max(0, xp);
        while (lv < masteryMax() && left >= need(lv)) {
            left -= need(lv);
            lv++;
        }
        return lv >= masteryMax() ? new long[] {0, 0} : new long[] {left, need(lv)};
    }

    public static int fishXp(String grade, boolean perfect) {
        int x = rule(grade).fishXp();
        return perfect ? (int) Math.round(x * 1.5) : x;
    }

    public static int gatherXp(String grade) {
        return rule(grade).gatherXp();
    }

    public static double zoneMult(Rod rod, int mastery) {
        double per = DATA.root.obj("mastery").obj("fish").num("zonePerLevel");
        return (rod == null ? 1 : rod.zone()) * (1 + per * (Math.max(1, mastery) - 1));
    }

    public static double luck(Rod rod, int mastery) {
        double per = DATA.root.obj("mastery").obj("fish").num("luckPerLevel");
        return (rod == null ? 0 : rod.luck()) + per * (Math.max(1, mastery) - 1);
    }

    /** 채집 시간 (틱 — 등급 · 숙련) */
    public static int gatherTicks(String grade, int mastery) {
        Obj g = DATA.root.obj("gatherRules");
        double base = g.obj("time").numOr(grade, 40);
        double per = DATA.root.obj("mastery").obj("gather").num("speedPerLevel");
        return (int) Math.max(10, Math.round(base / (1 + per * (Math.max(1, mastery) - 1))));
    }

    /** 채집 두 배 확률 % (숙련) */
    public static double gatherDouble(int mastery) {
        return DATA.root.obj("mastery").obj("gather").num("doublePerLevel") * (Math.max(1, mastery) - 1);
    }

    /** 빛나는 변종 확률 % (숙련) */
    public static double glowChance(int mastery) {
        Obj g = DATA.root.obj("gatherRules");
        return g.num("glow") + DATA.root.obj("mastery").obj("gather").num("glowPerLevel") * (Math.max(1, mastery) - 1);
    }

    public static int glowYield() {
        return (int) DATA.root.obj("gatherRules").num("glowYield");
    }

    public static int nodesPerIsland() {
        return (int) DATA.root.obj("gatherRules").num("perIsland");
    }

    public static int gatherRespawn() {
        return (int) DATA.root.obj("gatherRules").num("respawn");
    }

    public static int foodDuration() {
        return (int) DATA.root.obj("food").num("duration");
    }

    /** 섬의 채집 지점에 둘 채집물 고르기 (등급 무게 — 그 섬 넷 가운데) */
    public static Gather rollNode(String region, double r) {
        Obj gw = DATA.root.obj("gatherRules").obj("gradeWeight");
        List<Gather> mine = new ArrayList<>();
        for (Gather g : DATA.gather) if (g.region().equals(region)) mine.add(g);
        if (mine.isEmpty()) return null;
        double total = 0;
        for (Gather g : mine) total += gw.numOr(g.grade(), 1);
        double at = Math.max(0, Math.min(0.999999, r)) * total;
        for (Gather g : mine) {
            at -= gw.numOr(g.grade(), 1);
            if (at < 0) return g;
        }
        return mine.get(mine.size() - 1);
    }

    // ------------------------------------------------------------ 게이지

    /**
     * 손맛 게이지 (길이 100): 붙잡는 칸 (zonePos ~ zonePos + zoneW) 이 Shift 로 오른쪽 · 떼면 왼쪽, 물고기 자리 fishPos 가 움직임 (목표로 다가가다 가끔 멀리 튐 — 등급
     * 빠르기 × 움직임), 칸 안이면 채움 + gain · 밖이면 − drain. 결과 1 = 낚음 · −1 = 놓침 · 0 = 계속.
     */
    public static final class Gauge {
        public final double length;
        public final double zoneW;
        public double zonePos;
        public double zoneVel;
        public double fishPos;
        public double fishTarget;
        public double progress;
        public int ticks;
        public boolean perfect = true;
        public boolean inside;
        /** 전설: 가짜 물고기 자리 (로키 — 화면에 둘, 진짜는 fishPos) · 없으면 −1 */
        public double fakePos = -1;
        private final double push, fall, maxSpeed, damp, bounce, drift;
        private final double speed, change, jump, gain, drain;
        private final boolean legend;
        private final DoubleSupplier rng;

        public Gauge(Fish f, double zoneMult, DoubleSupplier rng) {
            this(f.grade(), f.behavior(), f.legend(), zoneMult, rng);
        }

        public Gauge(String grade, String behavior, boolean legend, double zoneMult, DoubleSupplier rng) {
            Obj g = DATA.root.obj("gauge");
            this.length = g.num("length");
            this.zoneW = Math.min(length * 0.6, g.num("zone") * Math.max(0.5, zoneMult));
            this.push = g.num("push");
            this.fall = g.num("fall");
            this.maxSpeed = g.num("maxSpeed");
            this.damp = g.num("damp");
            this.bounce = g.num("bounce");
            this.drift = g.obj("driftGrade").numOr(grade, 0.1);
            GradeRule r = rule(grade);
            Behavior b = behavior(behavior);
            this.speed = r.speed() * b.speed();
            this.change = r.change() * b.change();
            this.jump = b.jump();
            this.gain = r.gain() * (legend ? 0.92 : 1); // 전설: 더 천천히 차고 더 빨리 빠짐
            this.drain = r.drain() * (legend ? 1.08 : 1);
            this.legend = legend;
            this.rng = rng;
            this.progress = g.num("start");
            this.zonePos = (length - zoneW) / 2;
            this.fishPos = length / 2;
            this.fishTarget = fishPos;
        }

        /** 한 틱: shift = Shift 를 누르고 있음. 결과 1 = 낚음 · −1 = 놓침 · 0 = 계속 */
        public int step(boolean shift) {
            ticks++;
            // 붙잡는 칸
            zoneVel += shift ? push : -fall;
            zoneVel *= damp;
            zoneVel = Math.max(-maxSpeed, Math.min(maxSpeed, zoneVel));
            zonePos += zoneVel;
            if (zonePos < 0) {
                zonePos = 0;
                zoneVel = -zoneVel * bounce;
            } else if (zonePos > length - zoneW) {
                zonePos = length - zoneW;
                zoneVel = -zoneVel * bounce;
            }
            // 물고기: 가끔 새 목표 (멀리 튐 = jump 확률로 먼 곳), 목표로 다가감 + 흘러감
            if (rng.getAsDouble() < change) {
                if (rng.getAsDouble() < jump) fishTarget = rng.getAsDouble() * length;
                else fishTarget = Math.max(0, Math.min(length, fishPos + (rng.getAsDouble() - 0.5) * length * 0.35));
            }
            double dx = fishTarget - fishPos;
            double sp = speed * (0.6 + 0.4 * rng.getAsDouble());
            fishPos += Math.max(-sp, Math.min(sp, dx * 0.12 + Math.signum(dx) * Math.min(Math.abs(dx), sp * 0.5)));
            fishPos += (rng.getAsDouble() - 0.5) * drift * 4;
            if (legend && rng.getAsDouble() < 0.01) { // 전설: 번쩍 자리를 옮김
                fishPos = rng.getAsDouble() * length;
                fishTarget = fishPos;
            }
            if (legend) fakePos = (fakePos < 0 ? length - fishPos : fakePos + (length - fishPos - fakePos) * 0.2);
            fishPos = Math.max(0, Math.min(length, fishPos));
            // 채움
            inside = fishPos >= zonePos && fishPos <= zonePos + zoneW;
            if (inside) progress += gain;
            else {
                progress -= drain;
                perfect = false;
            }
            if (progress >= 1) {
                progress = 1;
                return 1;
            }
            if (progress <= 0) {
                progress = 0;
                return -1;
            }
            return 0;
        }

        public double zoneCenter() {
            return zonePos + zoneW / 2;
        }
    }

    // ------------------------------------------------------------ 도감

    public static List<Milestone> milestones() {
        return DATA.milestones;
    }

    public static List<Milestone> milestones(String category) {
        List<Milestone> out = new ArrayList<>();
        for (Milestone m : DATA.milestones) if (m.category().equals(category)) out.add(m);
        return out;
    }

    /** 모은 수 (분류 안에서 found 에 든 것) */
    public static int count(String category, Collection<String> found) {
        int n = 0;
        for (String id : entries(category)) if (found.contains(id)) n++;
        return n;
    }

    /** 받을 수 있는 (아직 안 받은) 보상 */
    public static List<Milestone> claimable(Collection<String> found, Set<String> claimed) {
        List<Milestone> out = new ArrayList<>();
        for (Milestone m : DATA.milestones) if (!claimed.contains(m.key()) && count(m.category(), found) >= m.at()) out.add(m);
        return out;
    }

    /** 받은 보상의 영구 스탯 합 (스탯 트리 종류 → 값) */
    public static Map<String, Double> statTotals(Set<String> claimed) {
        Map<String, Double> out = new LinkedHashMap<>();
        for (Milestone m : DATA.milestones) {
            if (!claimed.contains(m.key())) continue;
            for (Map.Entry<String, Double> e : m.stats().entrySet()) out.merge(e.getKey(), e.getValue(), Double::sum);
        }
        return out;
    }

    /** 섬 물고기 여섯을 모두 모았는지 */
    public static boolean islandDone(String region, Collection<String> found) {
        int n = 0, have = 0;
        for (Fish f : DATA.fish) {
            if (!f.region().equals(region)) continue;
            n++;
            if (found.contains(f.id())) have++;
        }
        return n > 0 && have == n;
    }

    public static int islandGold() {
        return (int) DATA.root.obj("dex").obj("island").numOr("gold", 0);
    }

    public static long islandSilver(String region) {
        Region r = region(region);
        return SilverScale.amount(DATA.root.obj("dex").obj("island").numOr("silver", 0), r == null ? 30 : r.level());
    }

    /** 전설 물고기의 칭호 장식 (없으면 null) */
    public static String legendTitle(String fishId) {
        Obj l = DATA.root.obj("dex").obj("legend");
        return l.strOrNull(fishId);
    }

    // ------------------------------------------------------------ 요리

    /** 가진 재료 하나 (id · 수) */
    public record Stock(String id, int count) {}

    /**
     * 요리에 쓸 재료 고르기: 가진 것 (id → 수) 에서 재료마다 — 채집물 id 먼저, 그다음 채집 종류, 물고기는 조건이 엄한 것 (높은 등급) 부터 · 같은 조건이면 낮은 등급 ·
     * 싼 것부터. 다 맞으면 {id → 쓸 수}, 모자라면 null (missing 에 모자란 재료 글)
     */
    public static Map<String, Integer> plan(Food food, Map<String, Integer> have, List<String> missing) {
        Map<String, Integer> left = new HashMap<>(have);
        Map<String, Integer> use = new LinkedHashMap<>();
        List<Need> order = new ArrayList<>(food.needs());
        order.sort((a, b) -> Integer.compare(rank(b), rank(a)));
        boolean ok = true;
        for (Need n : order) {
            int want = n.n();
            List<String> cands = new ArrayList<>();
            for (Map.Entry<String, Integer> e : left.entrySet()) if (e.getValue() > 0 && fits(n, e.getKey())) cands.add(e.getKey());
            cands.sort((a, b) -> {
                int ga = gradeIndex(entryGrade(a)), gb = gradeIndex(entryGrade(b));
                return ga != gb ? Integer.compare(ga, gb) : a.compareTo(b);
            });
            for (String id : cands) {
                if (want <= 0) break;
                int take = Math.min(want, left.get(id));
                left.merge(id, -take, Integer::sum);
                use.merge(id, take, Integer::sum);
                want -= take;
            }
            if (want > 0) {
                ok = false;
                if (missing != null) missing.add(n.text() + " §8(모자람 " + want + ")");
            }
        }
        return ok ? use : null;
    }

    private static int rank(Need n) {
        if (n.gather() != null) return 100;
        if (n.kind() != null) return 50;
        return 10 + gradeIndex(n.fishGrade()) * 2 + (n.regions().isEmpty() ? 0 : 1) + (n.water() == null ? 0 : 1);
    }

    /** 이 재료 칸에 이 아이템이 맞는지 */
    public static boolean fits(Need n, String id) {
        if (n.gather() != null) return n.gather().equals(id);
        if (n.kind() != null) {
            Gather g = gatherById(id);
            return g != null && g.kind().equals(n.kind());
        }
        Fish f = fishById(id);
        if (f == null || f.legend()) return false; // 전설은 요리하지 않음
        if (f.gradeIndex() < gradeIndex(n.fishGrade())) return false;
        if (n.water() != null && !n.water().equals(f.water())) return false;
        return n.regions().isEmpty() || n.regions().contains(f.region());
    }

    /** 버프 글 ("공격력 +3% · 최대 체력 +2%") */
    public static String buffText(Map<String, Double> buff) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Double> e : buff.entrySet()) out.add(statText(e.getKey(), e.getValue()));
        return String.join(" · ", out);
    }

    /** 스탯 트리 종류 한 줄 ("공격력 +3%" · "받는 피해 -2%") */
    public static String statText(String kind, double v) {
        String num = v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(Math.round(v * 10) / 10.0);
        return switch (kind) {
            case "atk" -> "공격력 +" + num + "%";
            case "matk" -> "마력 +" + num + "%";
            case "rune" -> "룬 피해 +" + num + "%";
            case "crit" -> "치명타 확률 +" + num + "%p";
            case "critDmg" -> "치명타 피해 +" + num + "%";
            case "hpPct" -> "최대 체력 +" + num + "%";
            case "hp" -> "최대 체력 +" + num;
            case "def" -> "받는 피해 -" + num + "%";
            case "speed" -> "이동 속도 +" + num + "%";
            case "cdr" -> "재사용 대기 -" + num + "%";
            default -> kind + " +" + num;
        };
    }
}
