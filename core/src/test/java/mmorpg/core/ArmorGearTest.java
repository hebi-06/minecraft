package mmorpg.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 2026-12-04 갑옷 개편 (rules_more.json ARMOR_GEAR — 섬마다 컨셉 넷 · 주옵션 · 부옵션 · 초월 특수 능력 · 강화 상한 없음) 시험 (JUnit 없이 main — check-core.sh).
 * 하나라도 틀리면 종료 코드 1.
 * <ul>
 * <li>섬 12 × 컨셉 4 × 부위 4 = 192, ID 겹침 없음 · 섬마다 컨셉 넷 (겹치지 않음) · 예전 갑옷 ID 는 새 갑옷이 아님</li>
 * <li>주옵션: 40렙 일반 한 벌 = 기준값, 등급마다 커짐, 가장 작은 부위 (투구) 일반 주옵션 ≥ 같은 스탯 부옵션 최대 × 2 (모든 섬)</li>
 * <li>부옵션: 등급 수 (0 · 1 · 2 · 3 · 4) · 한 부위 안에서 겹치지 않음 · 범위 안</li>
 * <li>방어력 · 받는 피해 감소 (예전 한 벌 감소와 비슷 · 최대 90%) · 합 (방어력 % · 깡)</li>
 * <li>강화: +10 까지 무기 표, 그 뒤 확률 5% 까지 줄고 재료 · 효과는 끝없이 오름</li>
 * <li>드랍 섬 (잡은 자리 · 작은 섬 · 섬 밖은 레벨) · 등급 무게 · 제작 · 상점 비용 · 예전 갑옷 바꾸기 · 이름 · 설명 · 특수 능력 글</li>
 * </ul>
 */
public final class ArmorGearTest {
    private ArmorGearTest() {}

    private static final List<String> BAD = new ArrayList<>();
    private static int ok;

    private static void check(boolean cond, String what) {
        if (cond) ok++;
        else BAD.add(what);
    }

    private static boolean near(double a, double b, double eps) {
        return Math.abs(a - b) <= eps;
    }

    public static void main(String[] args) {
        check(ArmorGear.enabled(), "ARMOR_GEAR rules present");
        check(ArmorGear.concepts().size() == 10, "10 concepts " + ArmorGear.concepts());
        check(ArmorGear.islands().size() == 12, "12 islands " + ArmorGear.islands().size());
        List<ArmorGear.Def> all = ArmorGear.all();
        Set<String> ids = new HashSet<>();
        for (ArmorGear.Def d : all) ids.add(d.id());
        check(all.size() == 192 && ids.size() == 192, "192 unique items " + all.size() + " / " + ids.size());
        Set<String> used = new HashSet<>();
        int prevLevel = -1;
        for (ArmorGear.Island i : ArmorGear.islands()) {
            check(i.concepts().size() == 4 && new HashSet<>(i.concepts()).size() == 4, i.key() + " four distinct concepts " + i.concepts());
            check(i.level() >= prevLevel, i.key() + " islands in level order");
            prevLevel = i.level();
            used.addAll(i.concepts());
            check(i.items().size() == 2, i.key() + " two craft items " + i.items());
        }
        check(used.size() == 10, "every concept is on some island " + used);
        ArmorGear.Def d = ArmorGear.def("rpg:armor_sands_crit_chest");
        check(d != null && d.island().equals("sands") && d.concept().equals("crit") && d.piece().equals("chest") && d.level() == 8, "parse rpg:armor_sands_crit_chest");
        check(ArmorGear.def("rpg:armor_str_l40_common_chest") == null && ArmorGear.def("rpg:armor_sands_hp_chest") == null, "old ids · concepts off the island are not items");
        check(Armor.parseArmor("rpg:armor_sands_crit_chest") == null, "new id is not old armor");
        // 마인크래프트 ID 는 [a-z0-9/._-] 만 (2026-12-04 CI: rpg:armor_sands_critDmg_helmet 으로 서버가 못 뜸)
        boolean lower = true;
        for (ArmorGear.Def x : ArmorGear.all()) lower &= x.id().matches("rpg:[a-z0-9/._-]+") && ArmorGear.def(x.id()) == x;
        check(lower && ArmorGear.def("sands", "critDmg", "helmet").id().equals("rpg:armor_sands_critdmg_helmet"), "ids are lowercase (critDmg → critdmg)");

        // 주옵션
        for (String c : ArmorGear.concepts()) {
            ArmorGear.Concept con = ArmorGear.concept(c);
            double set = 0;
            for (String p : ArmorGear.PIECES) set += ArmorGear.mainValue(c, 40, "common", p, 0);
            check(near(set, con.set(), 0.21), c + " L40 common set " + set + " ~ " + con.set());
            double prev = -1;
            for (String g : ArmorGear.grades()) {
                double v = ArmorGear.mainValue(c, 40, g, "chest", 0);
                check(v > prev, c + " main grows with grade " + g + " " + v);
                prev = v;
            }
            check(!ArmorGear.abilityText(c, 1).isEmpty() && !ArmorGear.abilityText(c, 4).equals(ArmorGear.abilityText(c, 1)), c + " ability text scales");
        }
        for (ArmorGear.Island i : ArmorGear.islands()) {
            for (String c : i.concepts()) {
                ArmorGear.Concept con = ArmorGear.concept(c);
                if (!ArmorGear.subKinds().contains(con.stat())) continue;
                double main = ArmorGear.mainValue(c, i.level(), "common", "helmet", 0);
                double subMax = Math.max(0.1, ArmorGear.subRange(con.stat(), i.level())[1]);
                check(main + 0.1 >= subMax * 2 - 1e-9, i.key() + " " + c + " helmet main " + main + " ≥ 2 × sub max " + subMax);
            }
        }
        check(near(ArmorGear.mainValue("atk", 40, "common", "chest", 0), 3.5, 1e-9), "atk L40 chest 3.5");
        check(near(ArmorGear.levelMult(45), 1.125, 1e-9) && near(ArmorGear.levelMult(-5), 0.15, 1e-9) && near(ArmorGear.levelMult(99), 1.5, 1e-9), "level curve");
        check(ArmorGear.mainValue(d, "hero", 0) > ArmorGear.mainValue(d, "common", 0), "sands crit hero > common");

        // 부옵션
        double[] seq = {0.0, 0.5, 0.99, 0.2, 0.7, 0.4, 0.9, 0.1};
        int[] at = {0};
        for (String g : ArmorGear.grades()) {
            for (ArmorGear.Island i : ArmorGear.islands()) {
                List<ArmorGear.Sub> subs = ArmorGear.rollSubs(i.level(), g, () -> seq[at[0]++ % seq.length]);
                Set<String> kinds = new HashSet<>();
                boolean inRange = true;
                for (ArmorGear.Sub s : subs) {
                    kinds.add(s.kind());
                    double[] r = ArmorGear.subRange(s.kind(), i.level());
                    if (s.value() < Math.max(0.1, r[0]) - 1e-9 || s.value() > Math.max(0.1, r[1]) + 1e-9) inRange = false;
                }
                check(subs.size() == ArmorGear.subCount(g) && kinds.size() == subs.size() && inRange, g + " " + i.key() + " subs " + subs);
            }
        }
        check(ArmorGear.subCount("common") == 0 && ArmorGear.subCount("rare") == 1 && ArmorGear.subCount("noble") == 2 && ArmorGear.subCount("hero") == 3
                && ArmorGear.subCount("transcend") == 4, "sub counts 0 1 2 3 4");
        check(ArmorGear.subKinds().size() >= 13, "sub pool " + ArmorGear.subKinds());

        // 방어력
        int set40 = 0;
        int set20 = 0;
        for (String p : ArmorGear.PIECES) {
            set40 += ArmorGear.defense(40, "common", p);
            set20 += ArmorGear.defense(20, "common", p);
        }
        check(set40 == 170 && set20 == 80, "defense sets L40 " + set40 + " L20 " + set20);
        check(near(ArmorGear.reduction(set40), 0.774, 0.002) && near(ArmorGear.reduction(set20), 0.615, 0.002) && ArmorGear.reduction(0) == 0
                && near(ArmorGear.reduction(100000), 0.9, 1e-9), "reduction curve " + ArmorGear.reduction(set40) + " " + ArmorGear.reduction(set20));
        check(ArmorGear.defense(40, "transcend", "chest") > ArmorGear.defense(40, "common", "chest"), "grade adds defense");
        List<ArmorGear.Worn> worn = new ArrayList<>();
        worn.add(new ArmorGear.Worn(ArmorGear.def("frost", "def", "chest"), "transcend", List.of(new ArmorGear.Sub("def", 5), new ArmorGear.Sub("crit", 0.5)), 0));
        worn.add(new ArmorGear.Worn(ArmorGear.def("frost", "def", "legs"), "transcend", List.of(new ArmorGear.Sub("defPct", 1.5)), 0));
        worn.add(new ArmorGear.Worn(ArmorGear.def("sands", "crit", "helmet"), "common", List.of(), 0));
        Map<String, Double> tot = ArmorGear.totals(worn);
        double defPct = ArmorGear.mainValue("def", 29, "transcend", "chest", 0) + ArmorGear.mainValue("def", 29, "transcend", "legs", 0) + 1.5;
        check(near(tot.get("defPct"), defPct, 0.05) && near(tot.get("def"), 5, 1e-9) && near(tot.get("crit"), 0.5 + ArmorGear.mainValue("crit", 8, "common", "helmet", 0), 1e-9),
                "totals " + tot);
        double base = ArmorGear.defense(29, "transcend", "chest") + ArmorGear.defense(29, "transcend", "legs") + ArmorGear.defense(8, "common", "helmet");
        check(near(ArmorGear.defenseTotal(worn, tot), (base + 5) * (1 + tot.get("defPct") / 100), 1e-6), "defense total " + ArmorGear.defenseTotal(worn, tot));
        Map<String, Integer> ab = ArmorGear.abilityPieces(worn);
        check(ab.getOrDefault("def", 0) == 2 && !ab.containsKey("crit"), "ability pieces " + ab);

        // 강화 (상한 없음)
        ArmorGear.EnhCost c0 = ArmorGear.enhanceCost(0, "common");
        ArmorGear.EnhCost c9 = ArmorGear.enhanceCost(9, "common");
        ArmorGear.EnhCost c10 = ArmorGear.enhanceCost(10, "common");
        ArmorGear.EnhCost c14 = ArmorGear.enhanceCost(14, "common");
        ArmorGear.EnhCost c40 = ArmorGear.enhanceCost(40, "transcend");
        check(near(c0.rate(), 0.95, 1e-9) && c0.stone() == 1 && c0.bright() == 0, "+1 cost " + c0);
        check(near(c9.rate(), 0.15, 1e-9) && c9.stone() == 6 && c9.bright() == 3, "+10 cost " + c9);
        check(near(c10.rate(), 0.13, 1e-9) && c10.stone() == 7 && c10.bright() == 4, "+11 cost " + c10);
        check(near(c14.rate(), 0.05, 1e-9) && near(c40.rate(), 0.05, 1e-9) && c40.stone() > c14.stone(), "rate floor 5% " + c14 + " " + c40);
        check(ArmorGear.enhanceCost(0, "transcend").stone() == 3 && ArmorGear.enhanceCost(9, "transcend").bright() == 8, "transcend ×2.5 (ceil)");
        check(near(ArmorGear.enhanceBonus(10), 0.52, 1e-9) && near(ArmorGear.enhanceBonus(11), 0.6, 1e-9) && near(ArmorGear.enhanceBonus(20), 1.32, 1e-9)
                && ArmorGear.enhanceBonus(100) > ArmorGear.enhanceBonus(99), "enhance bonus " + ArmorGear.enhanceBonus(11) + " " + ArmorGear.enhanceBonus(20));
        check(ArmorGear.mainValue("atk", 40, "common", "chest", 10) > ArmorGear.mainValue("atk", 40, "common", "chest", 0) * 1.5, "+10 main ×1.52");

        // 드랍 · 제작 · 상점
        double wsum = 0;
        for (String g : ArmorGear.grades()) wsum += ArmorGear.gradeWeight(g);
        check(near(wsum, 1, 1e-9) && ArmorGear.gradeWeight("transcend") < ArmorGear.gradeWeight("hero"), "grade weights " + wsum);
        check(ArmorGear.rollGrade(() -> 0.0).equals("common") && ArmorGear.rollGrade(() -> 0.9999).equals("transcend") && ArmorGear.rollGrade(() -> 0.7).equals("rare"),
                "roll grade bounds");
        check(ArmorGear.announces("hero") && ArmorGear.announces("transcend") && !ArmorGear.announces("noble"), "announce hero+");
        check(ArmorGear.dropIsland("sands", 1).key().equals("sands") && ArmorGear.dropIsland("serpent", 32).key().equals("tides"), "drop island by field id · alias");
        check(ArmorGear.dropIsland("midgard", 8).key().equals("sands") && ArmorGear.dropIsland(null, 4).key().equals("harvest")
                && ArmorGear.dropIsland(null, 58).level() == 55 && ArmorGear.dropIsland(null, -1).key().equals("harvest"), "drop island by level (town has no drops)");
        check(ArmorGear.islandFor("int", 40).key().equals("snowcrown") && ArmorGear.islandFor("atk", 40).key().equals("shieldwall")
                && ArmorGear.islandFor("hp", 40).key().equals("frost"), "island for concept ≤ 40");
        check(ArmorGear.shopIsland(0).key().equals("midgard") && ArmorGear.shopIsland(10).key().equals("sands") && ArmorGear.shopIsland(40).key().equals("shieldwall")
                && ArmorGear.shopIsland(60).key().equals("shieldwall"), "shop island by level");
        check(ArmorGear.craftGrades().equals(List.of("rare", "noble", "hero", "transcend")), "craft grades " + ArmorGear.craftGrades());
        ArmorGear.Cost rift = ArmorGear.craftSetCost("rift", "transcend");
        check(rift != null && rift.gold() >= 25 && rift.items().getOrDefault("rpg:loot_void_behemoth", 0) >= 100, "transcend rift set " + rift);
        ArmorGear.Cost r0 = ArmorGear.craftCost("harvest", "rare", "helmet");
        check(r0 != null && r0.silver() > 0 && r0.gold() == 0 && r0.items().containsKey("rpg:loot_nisse"), "rare harvest helmet " + r0);
        check(ArmorGear.craftCost("harvest", "common", "chest") == null && ArmorGear.craftCost("nowhere", "rare", "chest") == null, "common / unknown island not crafted");
        check(ArmorGear.shopPrice(40, "chest") == 15 && ArmorGear.shopSetPrice(40) == (int) Math.floor((10 + 15 + 13 + 8) * 0.9) && ArmorGear.shopPrice(8, "chest") == 2,
                "shop prices " + ArmorGear.shopPrice(40, "chest") + " " + ArmorGear.shopSetPrice(40) + " " + ArmorGear.shopPrice(8, "chest"));

        // 예전 갑옷 · 글자
        for (String t : List.of("str", "dex", "vit", "strvit", "int", "intstr", "strdex", "dexint", "vitstr", "intvit")) {
            for (double lv : List.of(0.0, 10.0, 20.0, 30.0, 40.0, 50.0)) {
                ArmorGear.Def ld = ArmorGear.legacyDef(t, lv, "chest");
                check(ld != null && ld.concept().equals(ArmorGear.legacyConcept(t)), "legacy " + t + " " + lv + " → " + ld);
            }
        }
        check(ArmorGear.legacyDef("str", 40, "helmet").id().equals("rpg:armor_shieldwall_atk_helmet") && ArmorGear.legacyDef("str", 0, "boots").id().equals("rpg:armor_midgard_atk_boots"),
                "legacy str 40 → 방패 성벽 공격력");
        String name = ArmorGear.name(d, "hero", 7, false);
        check(name.contains("+7 붉은 모래 갑옷") && name.contains("치명타") && name.contains("[8렙]"), "name " + name);
        List<String> lore = ArmorGear.lore(d, "transcend", List.of(new ArmorGear.Sub("exp", 2)), 3);
        String all2 = String.join("\n", lore);
        check(all2.contains("사막 섬") && all2.contains("주옵션") && all2.contains("치명타 확률") && all2.contains("부옵션") && all2.contains("경험치 획득량")
                && all2.contains("특수 능력") && all2.contains("매의 눈") && all2.contains("요구: 레벨 8") && all2.contains("강화 +3"), "lore\n" + all2);
        check(!String.join("\n", ArmorGear.lore(d, "hero", List.of(), 0)).contains("특수 능력"), "no ability below transcend");
        check(ArmorGear.lack(d, 7).equals(List.of("레벨 8")) && ArmorGear.lack(d, 8).isEmpty(), "level requirement only");
        check(ArmorGear.fmt("hp", 12).equals("+12") && ArmorGear.fmt("crit", 1.5).equals("+1.5%p"), "fmt " + ArmorGear.fmt("hp", 12) + " " + ArmorGear.fmt("crit", 1.5));

        System.out.println("ArmorGearTest: " + ok + " ok, " + BAD.size() + " bad");
        for (String b : BAD) System.out.println("  BAD " + b);
        if (!BAD.isEmpty()) System.exit(1);
    }
}
