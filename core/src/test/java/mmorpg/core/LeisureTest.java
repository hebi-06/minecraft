package mmorpg.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * 2026-12-27 낚시 · 채집 · 도감 · 요리 시험 (JUnit 없이 main — check-core.sh): 표 모양 (물고기 74 = 섬 열둘 × 여섯 + 전설 둘 · 채집 48 · 표류물 12 · 요리 12),
 * 물고기 고르기 (물 · 때 · 날씨 · 숙련 문 · 전설 조건 · 빈 자리 대신), 운이 위 등급을 늘림, 크기 범위, 게이지가 사람 손으로 할 만한지 (반응 늦은 봇이 일반 95% · 영웅 70% ·
 * 초월 55% 넘게 낚음 — 손을 놓으면 0%), 숙련 곡선, 도감 보상 (영구 스탯 합이 작음), 요리 재료 고르기.
 */
public final class LeisureTest {
    private LeisureTest() {}

    private static final List<String> BAD = new ArrayList<>();
    private static int ok;

    private static void check(boolean cond, String what) {
        if (cond) ok++;
        else BAD.add(what);
    }

    public static void main(String[] args) {
        shape();
        pools();
        gauge();
        mastery();
        dex();
        cooking();
        prices();
        System.out.println("LeisureTest: " + ok + " ok, " + BAD.size() + " failed");
        for (String b : BAD) System.out.println("  FAIL " + b);
        if (!BAD.isEmpty()) System.exit(1);
    }

    static void shape() {
        check(Leisure.fish().size() == 74, "74 fish " + Leisure.fish().size());
        check(Leisure.gather().size() == 48, "48 gather " + Leisure.gather().size());
        check(Leisure.drifts().size() == 12, "12 drifts");
        check(Leisure.foods().size() == 12, "12 foods");
        check(Leisure.regions().size() == 12, "12 regions");
        Set<String> ids = new HashSet<>();
        for (String c : Leisure.CATEGORIES) for (String id : Leisure.entries(c)) check(ids.add(id), "unique id " + id);
        check(Leisure.entries("fish").size() == 74 && Leisure.entries("gather").size() == 48, "entries cover all");
        for (Leisure.Region r : Leisure.regions()) {
            int[] g = new int[5];
            boolean common = false;
            for (Leisure.Fish f : Leisure.fish()) {
                if (!f.region().equals(r.id())) continue;
                g[f.gradeIndex()]++;
                common |= f.gradeIndex() == 0;
            }
            check(g[0] == 2 && g[1] == 1 && g[2] == 1 && g[3] == 1 && g[4] == 1, r.id() + " grades 2/1/1/1/1");
            check(common, r.id() + " has a common fish");
            int gn = 0;
            for (Leisure.Gather x : Leisure.gather()) if (x.region().equals(r.id())) gn++;
            check(gn == 4, r.id() + " 4 gather");
        }
        int legends = 0;
        for (Leisure.Fish f : Leisure.fish()) {
            if (f.legend()) legends++;
            check(f.minSize() > 0 && f.maxSize() > f.minSize(), "size range " + f.id());
            check(f.colors().size() == 4, "4 colors " + f.id());
            check(!f.lore().isEmpty() && !f.name().isEmpty(), "name/lore " + f.id());
        }
        check(legends == 2, "2 legends");
        check(Leisure.rods().size() == 5 && Leisure.rod(0).zone() == 1 && Leisure.rod(4).zone() > Leisure.rod(3).zone(), "rods rise");
        for (int i = 1; i < Leisure.rods().size(); i++) {
            check(Leisure.rod(i).zone() > Leisure.rod(i - 1).zone() && Leisure.rod(i).waitMult() < Leisure.rod(i - 1).waitMult() && Leisure.rod(i).luck() > Leisure.rod(i - 1).luck(),
                    "rod " + i + " better than " + (i - 1));
        }
        check(Leisure.gradeColor("transcend") == 0xFF4A4A && Leisure.gradeColor("rare") == 0x4FA3FF && Leisure.gradeColor("common") == 0xF2F2F2, "grade colors (white · blue · purple · orange · red)");
    }

    static void pools() {
        // 마을 섬 민물 · 낮 · 숙련 1: 붕어 · 무지개송어 · 잎잉어 (밤 은어 · 비 이슬 잉어 · 영웅 문 · 바다 전갱이 빠짐)
        List<Leisure.Fish> p = Leisure.pool(new Leisure.Spot("midgard", "fresh", false, false, false, 1, true, true));
        Set<String> ids = ids(p);
        check(ids.contains("midgard_crucian") && ids.contains("midgard_rainbow_trout") && ids.contains("midgard_leaf_carp"), "midgard fresh day " + ids);
        check(!ids.contains("midgard_scad") && !ids.contains("midgard_moon_sweetfish") && !ids.contains("midgard_dew_koi"), "no sea · night · rain · gated " + ids);
        // 숙련 12 · 밤 · 비: 은어 (영웅) · 이슬 잉어 (초월)
        ids = ids(Leisure.pool(new Leisure.Spot("midgard", "fresh", true, true, false, 12, true, true)));
        check(ids.contains("midgard_moon_sweetfish") && ids.contains("midgard_dew_koi") && !ids.contains("midgard_leaf_carp"), "night rain mastery 12 " + ids);
        // 숙련 5 (영웅 문 열림 · 초월 아직)
        ids = ids(Leisure.pool(new Leisure.Spot("midgard", "fresh", true, true, false, 5, true, true)));
        check(ids.contains("midgard_moon_sweetfish") && !ids.contains("midgard_dew_koi"), "mastery 5: hero yes transcend no " + ids);
        // 번개 나라 논: 논우렁이 + 민물 (은어 낮) · 천둥이면 벼락 메기 (숙련 5)
        ids = ids(Leisure.pool(new Leisure.Spot("thunder", "paddy", false, true, true, 5, false, false)));
        check(ids.contains("thunder_snail") && ids.contains("thunder_sweetfish") && ids.contains("thunder_bolt_catfish"), "paddy thunder " + ids);
        ids = ids(Leisure.pool(new Leisure.Spot("thunder", "fresh", false, false, false, 5, false, false)));
        check(!ids.contains("thunder_snail") && !ids.contains("thunder_bolt_catfish"), "no paddy snail in river · no bolt catfish without thunder " + ids);
        // 폭포 밑: 등용 잉어 (초월 · 숙련 12) · 전설 (숙련 20 · 낮 안드바리 · 밤 로키 연어 — 조건)
        ids = ids(Leisure.pool(new Leisure.Spot("thunder", "fall", false, false, false, 20, true, true)));
        check(ids.contains("thunder_dragon_carp") && ids.contains("legend_andvari") && !ids.contains("legend_loki_salmon"), "fall day legends " + ids);
        ids = ids(Leisure.pool(new Leisure.Spot("thunder", "fall", true, false, false, 20, true, false)));
        check(!ids.contains("legend_loki_salmon") && !ids.contains("legend_andvari"), "loki needs its flag · andvari only by day " + ids);
        ids = ids(Leisure.pool(new Leisure.Spot("thunder", "fall", true, false, false, 20, true, true)));
        check(ids.contains("legend_loki_salmon"), "loki at night with flag " + ids);
        ids = ids(Leisure.pool(new Leisure.Spot("thunder", "fall", false, false, false, 19, true, true)));
        check(!ids.contains("legend_andvari"), "legend gate 20 " + ids);
        ids = ids(Leisure.pool(new Leisure.Spot("thunder", "fresh", false, false, false, 30, true, true)));
        check(!ids.contains("legend_andvari") && !ids.contains("thunder_dragon_carp"), "not in a river " + ids);
        // 바다 물고기가 없는 섬의 바다 → 그 섬의 일반 물고기
        ids = ids(Leisure.pool(new Leisure.Spot("harvest", "sea", false, false, false, 1, false, false)));
        check(!ids.isEmpty() && ids.stream().allMatch(i -> Leisure.fishById(i).gradeIndex() == 0), "empty spot falls back to commons " + ids);
        // 운: 위 등급 무게가 늘어남
        List<Leisure.Fish> all = Leisure.pool(new Leisure.Spot("tides", "sea", true, true, true, 30, false, false));
        double hi0 = share(all, 0), hi25 = share(all, 25);
        check(hi25 > hi0 * 1.3, "luck raises rare share " + hi0 + " -> " + hi25);
        // 고르기 분포 (바다 섬 여섯 모두 · 운 0): 일반이 가장 흔함
        List<Leisure.Fish> six = new ArrayList<>();
        for (Leisure.Fish f : Leisure.fish()) if (f.region().equals("tides")) six.add(f);
        Map<String, Integer> n = new HashMap<>();
        Random rnd = new Random(7);
        for (int i = 0; i < 20000; i++) n.merge(Leisure.roll(six, 0, rnd.nextDouble()).grade(), 1, Integer::sum);
        check(n.getOrDefault("common", 0) > n.getOrDefault("rare", 0) && n.getOrDefault("rare", 0) > n.getOrDefault("noble", 0)
                && n.getOrDefault("noble", 0) > n.getOrDefault("hero", 0) && n.getOrDefault("hero", 0) > n.getOrDefault("transcend", 0), "rarity order " + n);
        // 크기
        Leisure.Fish crucian = Leisure.fishById("midgard_crucian");
        check(Leisure.size(crucian, 0, false) == crucian.minSize() && Leisure.size(crucian, 1, false) == crucian.maxSize(), "size bounds");
        check(Leisure.size(crucian, 0.5, true) > Leisure.size(crucian, 0.5, false), "perfect adds size");
        check(Leisure.size(crucian, 0.5, false) < (crucian.minSize() + crucian.maxSize()) / 2, "small fish common");
        // 표류물
        check(Leisure.driftChance("sea") > Leisure.driftChance("fresh"), "drifts more at sea");
        Map<String, Integer> dn = new HashMap<>();
        for (int i = 0; i < 5000; i++) dn.merge(Leisure.rollDrift(0, rnd.nextDouble()).grade(), 1, Integer::sum);
        check(dn.getOrDefault("common", 0) > dn.getOrDefault("transcend", 0), "drift rarity " + dn);
        // 기다림
        check(Leisure.biteWait(Leisure.rod(4), true, true, 1) < Leisure.biteWait(Leisure.rod(0), false, false, 1), "rod · school · rain shorten the wait");
    }

    static double share(List<Leisure.Fish> pool, double luck) {
        double t = 0, hi = 0;
        for (Leisure.Fish f : pool) {
            double w = Leisure.weight(f, luck);
            t += w;
            if (f.gradeIndex() >= 2) hi += w;
        }
        return hi / t;
    }

    static Set<String> ids(List<Leisure.Fish> l) {
        Set<String> out = new HashSet<>();
        for (Leisure.Fish f : l) out.add(f.id());
        return out;
    }

    /** 반응이 delay 틱 늦고 가끔 (8%) 손이 엇나가는 봇 (칸 가운데가 물고기보다 왼쪽이면 누름 — 빠르기로 조금 앞을 봄) 이 낚은 몫 */
    static double botRate(String grade, String behavior, boolean legend, double zoneMult, int delay, int tries, long seed) {
        Random rnd = new Random(seed);
        Random hand = new Random(seed * 31 + 7);
        int caught = 0;
        for (int t = 0; t < tries; t++) {
            Leisure.Gauge g = new Leisure.Gauge(grade, behavior, legend, zoneMult, rnd::nextDouble);
            double[] seen = new double[delay + 1];
            double[] seenZone = new double[delay + 1];
            double[] seenVel = new double[delay + 1];
            int res = 0;
            for (int k = 0; k < 2400 && res == 0; k++) {
                for (int i = 0; i < delay; i++) {
                    seen[i] = seen[i + 1];
                    seenZone[i] = seenZone[i + 1];
                    seenVel[i] = seenVel[i + 1];
                }
                seen[delay] = g.fishPos;
                seenZone[delay] = g.zoneCenter();
                seenVel[delay] = g.zoneVel;
                boolean shift = seenZone[0] + seenVel[0] * 4 < seen[0];
                if (hand.nextDouble() < 0.08) shift = !shift;
                res = g.step(shift);
            }
            if (res == 1) caught++;
        }
        return caught / (double) tries;
    }

    static void gauge() {
        // 손을 놓으면 (칸이 왼쪽 벽) 놓침 · 늘 누르면 (오른쪽 벽) 거의 놓침
        Random rnd = new Random(3);
        int idle = 0, hold = 0;
        for (int t = 0; t < 300; t++) {
            Leisure.Gauge g = new Leisure.Gauge("common", "calm", false, 1, rnd::nextDouble);
            int r = 0;
            for (int k = 0; k < 2400 && r == 0; k++) r = g.step(false);
            if (r == 1) idle++;
            Leisure.Gauge h = new Leisure.Gauge("rare", "dart", false, 1, rnd::nextDouble);
            r = 0;
            for (int k = 0; k < 2400 && r == 0; k++) r = h.step(true);
            if (r == 1) hold++;
        }
        check(idle <= 15, "idle hands mostly lose " + idle + "/300");
        check(hold <= 60, "always holding mostly loses " + hold + "/300");
        double c = botRate("common", "calm", false, 1, 6, 400, 11);
        double r = botRate("rare", "dart", false, 1, 6, 400, 12);
        double h = botRate("hero", "wild", false, Leisure.zoneMult(Leisure.rod(1), 5), 6, 400, 13);
        double tr = botRate("transcend", "wild", false, Leisure.zoneMult(Leisure.rod(2), 12), 6, 400, 14);
        double lg = botRate("transcend", "legend", true, Leisure.zoneMult(Leisure.rod(3), 20), 6, 400, 15);
        System.out.printf("  gauge bot (6-tick delay, 8%% slips): common %.2f · rare %.2f · hero %.2f · transcend %.2f · legend %.2f%n", c, r, h, tr, lg);
        check(c >= 0.95, "common catchable " + c);
        check(r >= 0.85, "rare catchable " + r);
        check(h >= 0.65, "hero catchable " + h);
        check(tr >= 0.50, "transcend catchable with gold rod · mastery 12 " + tr);
        check(lg >= 0.30 && lg <= 0.90, "legend hard but possible " + lg);
        check(c >= h && h > lg, "harder grades are harder " + c + " " + h + " " + lg);
        // 좋은 낚싯대가 쉬움
        double basic = botRate("hero", "wild", false, Leisure.zoneMult(Leisure.rod(0), 1), 6, 400, 21);
        double best = botRate("hero", "wild", false, Leisure.zoneMult(Leisure.rod(4), 30), 6, 400, 21);
        check(best > basic, "better rod · mastery helps " + basic + " -> " + best);
        // 낚는 시간 (일반 · 봇): 3 ~ 15초 안
        Random r2 = new Random(5);
        Leisure.Gauge g = new Leisure.Gauge("common", "calm", false, 1, r2::nextDouble);
        int res = 0;
        while (res == 0 && g.ticks < 2400) res = g.step(g.zoneCenter() + g.zoneVel * 4 < g.fishPos);
        check(res == 1 && g.ticks >= 70 && g.ticks <= 300, "common takes 3.5 ~ 15 s " + g.ticks);
        check(g.zoneW > 15 && g.zoneW < 40, "zone width " + g.zoneW);
    }

    static void mastery() {
        check(Leisure.level(0) == 1 && Leisure.masteryMax() == 30, "level 1 at 0");
        long total = 0;
        for (int lv = 1; lv < 30; lv++) {
            check(Leisure.need(lv) > 0 && (lv == 1 || Leisure.need(lv) >= Leisure.need(lv - 1)), "need rises " + lv);
            total += Leisure.need(lv);
        }
        check(Leisure.level(total) == 30 && Leisure.level(total - 1) == 29, "level 30 at total " + total);
        check(total > 15000 && total < 60000, "total xp to 30 " + total);
        long to10 = 0;
        for (int lv = 1; lv < 10; lv++) to10 += Leisure.need(lv);
        check(to10 / 12 >= 60 && to10 / 12 <= 200, "~100 rare catches to 10: " + to10 / 12);
        check(Leisure.fishXp("hero", true) > Leisure.fishXp("hero", false), "perfect gives more");
        check(Leisure.zoneMult(Leisure.rod(0), 30) > Leisure.zoneMult(Leisure.rod(0), 1), "mastery widens zone");
        check(Leisure.gatherTicks("common", 30) < Leisure.gatherTicks("common", 1), "mastery gathers faster");
        long[] p = Leisure.progress(Leisure.need(1) + 3);
        check(p[0] == 3 && p[1] == Leisure.need(2), "progress inside level");
    }

    static void dex() {
        Set<String> claimed = new HashSet<>();
        for (Leisure.Milestone m : Leisure.milestones()) claimed.add(m.key());
        Map<String, Double> st = Leisure.statTotals(claimed);
        check(st.getOrDefault("atk", 0.0) == 2 && st.getOrDefault("hpPct", 0.0) == 4 && st.getOrDefault("critDmg", 0.0) == 2 && st.getOrDefault("def", 0.0) == 1
                && st.getOrDefault("speed", 0.0) == 2 && st.getOrDefault("rune", 0.0) == 2, "small permanent totals " + st);
        for (Leisure.Milestone m : Leisure.milestones()) {
            check(m.at() <= Leisure.entries(m.category()).size(), "milestone reachable " + m.key());
            check(m.title() != null || !m.stats().isEmpty() || m.gold() > 0 || !m.items().isEmpty(), "milestone gives something " + m.key());
        }
        List<String> found = new ArrayList<>(Leisure.entries("fish").subList(0, 10));
        List<Leisure.Milestone> c = Leisure.claimable(found, Set.of());
        check(c.size() == 1 && c.get(0).key().equals("fish:10"), "10 fish → first reward " + c);
        check(Leisure.claimable(found, Set.of("fish:10")).isEmpty(), "claimed once");
        check(Leisure.islandDone("midgard", Leisure.entries("fish").subList(0, 6)) && !Leisure.islandDone("harvest", found), "island done");
        check(Leisure.islandSilver("sage") > Leisure.islandSilver("midgard"), "island silver by level");
        check("title_andvari_ring".equals(Leisure.legendTitle("legend_andvari")) && Leisure.legendTitle("midgard_crucian") == null, "legend titles");
        check(Leisure.count("fish", found) == 10, "count");
    }

    static void cooking() {
        Leisure.Food grilled = Leisure.foodById("food_grilled_fish");
        Map<String, Integer> have = new LinkedHashMap<>();
        have.put("midgard_crucian", 1);
        have.put("midgard_leaf", 2);
        List<String> miss = new ArrayList<>();
        Map<String, Integer> plan = Leisure.plan(grilled, have, miss);
        check(plan != null && plan.get("midgard_crucian") == 1 && plan.get("midgard_leaf") == 1, "grilled fish plan " + plan + " " + miss);
        Leisure.Food spicy = Leisure.foodById("food_spicy_stew");
        miss.clear();
        check(Leisure.plan(spicy, have, miss) == null && miss.size() == 2, "spicy stew needs 2 fish + chili " + miss);
        have.put("tides_mackerel", 1);
        have.put("shield_chili", 1);
        miss.clear();
        plan = Leisure.plan(spicy, have, miss);
        check(plan != null && plan.get("shield_chili") == 1 && plan.values().stream().mapToInt(Integer::intValue).sum() == 3, "spicy stew plan " + plan);
        // 등급 이상: 고귀 물고기 칸에 일반은 안 됨 · 영웅은 됨 · 낮은 등급부터 씀
        Leisure.Food honey = Leisure.foodById("food_honey_salmon");
        Map<String, Integer> h2 = new LinkedHashMap<>();
        h2.put("midgard_crucian", 3);
        h2.put("midgard_meadow_honey", 2);
        check(Leisure.plan(honey, h2, null) == null, "noble+ fish needed");
        h2.put("midgard_moon_sweetfish", 1);
        h2.put("midgard_leaf_carp", 1);
        plan = Leisure.plan(honey, h2, null);
        check(plan != null && plan.containsKey("midgard_leaf_carp") && !plan.containsKey("midgard_moon_sweetfish"), "uses the lowest grade that fits " + plan);
        // 전설은 요리하지 않음
        Leisure.Food feast = Leisure.foodById("food_world_feast");
        Map<String, Integer> h3 = new LinkedHashMap<>();
        h3.put("legend_andvari", 1);
        h3.put("midgard_tree_sap", 1);
        h3.put("midgard_meadow_honey", 2);
        check(Leisure.plan(feast, h3, null) == null, "legend fish never cooked");
        // 재료가 모두 있는 요리 · 버프 글
        for (Leisure.Food f : Leisure.foods()) {
            check(!f.needs().isEmpty() && !f.buff().isEmpty(), "food has needs and buff " + f.id());
            for (String k : f.buff().keySet()) check(StatTree.kind(k) != null, "buff kind exists " + f.id() + " " + k);
            check(!Leisure.buffText(f.buff()).isEmpty(), "buff text " + f.id());
        }
        check(Leisure.statText("def", 2).equals("받는 피해 -2%") && Leisure.statText("atk", 3).equals("공격력 +3%"), "stat text");
    }

    static void prices() {
        Leisure.Fish c = Leisure.fishById("midgard_crucian");
        Leisure.Fish s = Leisure.fishById("sage_fossil_fish");
        check(Leisure.fishPrice(s, s.maxSize()) > Leisure.fishPrice(c, c.maxSize()), "higher grade · island sells more");
        check(Leisure.fishPrice(c, c.maxSize()) >= Leisure.fishPrice(c, c.minSize()), "bigger sells more");
        check(Leisure.rodSilver(Leisure.rod(0)) == 0 && Leisure.rodSilver(Leisure.rod(2)) > Leisure.rodSilver(Leisure.rod(1)), "rod prices");
        check(Leisure.rollNode("midgard", 0.0) != null && Leisure.rollNode("nowhere", 0.5) == null, "node roll");
    }
}
