package mmorpg.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 2026-12-04 갑옷 개편 (rules_more.json ARMOR_GEAR — 주옵션 · 부옵션 · 초월 특수 능력 · 강화 상한 없음 · 2026-12-10 세트 300: 섬 × 등급 × 계열 — 등급마다 컨셉이 다름) 시험
 * (JUnit 없이 main — check-core.sh).
 * 하나라도 틀리면 종료 코드 1.
 * <ul>
 * <li>섬 12 × 컨셉 25 × 부위 4 = 1,200, ID 겹침 없음 · 섬마다 등급 다섯 × 계열 다섯 (한 섬 안에서 컨셉은 한 등급에만) · 예전 갑옷 ID 는 새 갑옷이 아님</li>
 * <li>주옵션: 40렙 일반 한 벌 = 기준값, 등급마다 커짐, 가장 작은 부위 (신발) 일반 주옵션 ≥ 같은 스탯 부옵션 최대 × 3 · 그 부위의 주옵션 스탯은 부옵션으로 안 나옴 ·
 * 세트 이름 300 (섬 × 컨셉 — 모두 다름)</li>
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
        // 2026-12-11 깡 컨셉 「무쇠」 (26번째 — 계열 「기본」 에 혼자): 주옵션 · 특수 능력 없음 · 기본 방어력이 높음
        check(ArmorGear.concepts().size() == 26 && ArmorGear.concepts().get(25).equals("raw"), "25 concepts + raw " + ArmorGear.concepts());
        List<String> fiveLines = List.of("attack", "swift", "magic", "guard", "fortune");
        check(ArmorGear.lines().equals(List.of("attack", "swift", "magic", "guard", "fortune", "plain")) && ArmorGear.lineName("guard").equals("생존")
                && ArmorGear.lineName("plain").equals("기본"), "five lines + plain " + ArmorGear.lines());
        for (String line : ArmorGear.lines()) {
            int n = 0;
            for (String c : ArmorGear.concepts()) if (ArmorGear.line(c).equals(line)) n++;
            check(n == (line.equals("plain") ? 1 : 5), line + " has five concepts (plain: one) " + n);
        }
        check(ArmorGear.islands().size() == 12, "12 islands " + ArmorGear.islands().size());
        List<ArmorGear.Def> all = ArmorGear.all();
        Set<String> ids = new HashSet<>();
        for (ArmorGear.Def d : all) ids.add(d.id());
        check(all.size() == 1248 && ids.size() == 1248, "1248 unique items (12 × 26 × 4) " + all.size() + " / " + ids.size());
        Set<String> used = new HashSet<>();
        int prevLevel = -1;
        for (ArmorGear.Island i : ArmorGear.islands()) {
            check(i.concepts().size() == 26 && new HashSet<>(i.concepts()).size() == 26 && ArmorGear.concepts().containsAll(i.concepts()), i.key() + " all 26 concepts " + i.concepts());
            // 2026-12-10 사용자 "등급마다 이름하고 컨셉이 다 달라야": 등급마다 다섯 (계열마다 하나), 한 섬 안에서 컨셉은 한 등급에만
            Set<String> inIsle = new HashSet<>();
            for (String g : ArmorGear.grades()) {
                List<String> at = ArmorGear.sets(i.key(), g);
                List<String> lineOrder = new ArrayList<>();
                for (String c : at) {
                    lineOrder.add(ArmorGear.line(c));
                    check(inIsle.add(c), i.key() + " " + c + " is on one grade only (again at " + g + ")");
                    check(g.equals(ArmorGear.gradeOf(i.key(), c)) && c.equals(ArmorGear.lineConcept(i.key(), ArmorGear.line(c), g)), i.key() + " " + g + " " + c + " grade / line lookup");
                }
                // 그 섬의 깡 세트가 있는 등급만 여섯 (끝에 「기본」 계열) — 초월에는 없음 (초월은 늘 특수 능력이 있음)
                boolean rawHere = "raw".equals(ArmorGear.lineConcept(i.key(), "plain", g));
                List<String> want = new ArrayList<>(fiveLines);
                if (rawHere) want.add("plain");
                check(at.size() == (rawHere ? 6 : 5) && lineOrder.equals(want) && !(rawHere && g.equals("transcend")), i.key() + " " + g + " has one set per line " + at);
            }
            check(inIsle.size() == 26 && ArmorGear.gradeOf(i.key(), "raw") != null, i.key() + " 26 sets over five grades " + inIsle.size());
            check(i.level() >= prevLevel, i.key() + " islands in level order");
            prevLevel = i.level();
            used.addAll(i.concepts());
        }
        check(used.size() == 26, "every concept is on some island " + used);
        // 모든 컨셉이 어느 섬에서는 초월 (특수 능력을 얻을 수 있음) · 어느 섬에서는 일반
        for (String c : ArmorGear.concepts()) {
            Set<String> at = new HashSet<>();
            for (ArmorGear.Island i : ArmorGear.islands()) at.add(ArmorGear.gradeOf(i.key(), c));
            if (c.equals("raw")) check(at.equals(Set.of("common", "rare", "noble", "hero")), "raw sets are common ~ hero (never transcend) " + at);
            else check(at.contains("transcend") && at.contains("common") && at.size() >= 4, c + " grades across islands " + at);
        }
        check(ArmorGear.sets("muspel", "transcend").equals(List.of("atk", "critDmg", "elem", "hp", "raid")) && ArmorGear.sets("muspel", "nope").isEmpty()
                && ArmorGear.sets("nowhere", "rare").isEmpty() && ArmorGear.gradeOf("muspel", "nope") == null, "muspel transcend sets " + ArmorGear.sets("muspel", "transcend"));
        check("transcend".equals(ArmorGear.gradeOf(ArmorGear.def("muspel", "atk", "chest"))) && "common".equals(ArmorGear.gradeOf(ArmorGear.def("midgard", "atk", "chest")))
                && "common".equals(ArmorGear.gradeOf((ArmorGear.Def) null)), "grade of an item's set");
        ArmorGear.Def d = ArmorGear.def("rpg:armor_sands_crit_chest");
        check(d != null && d.island().equals("sands") && d.concept().equals("crit") && d.piece().equals("chest") && d.level() == 8, "parse rpg:armor_sands_crit_chest");
        check(ArmorGear.def("rpg:armor_str_l40_common_chest") == null && ArmorGear.def("rpg:armor_sands_hp_chest") != null && ArmorGear.def("rpg:armor_sands_hp_gloves") == null,
                "old ids are not items · every island has every concept");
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
            // 깡 컨셉: 부위마다 같은 % (그 부위의 기본 방어력에 — 섬 레벨 · 부위 몫 없음)
            if (con.raw()) check(near(set, con.set() * 4, 1e-9) && ArmorGear.mainValue(c, 0, "common", "boots", 0) == con.set() && ArmorGear.abilityText(c, 1).isEmpty(), "raw: same % on every piece " + set);
            else check(near(set, con.set(), 0.21), c + " L40 common set " + set + " ~ " + con.set());
            double prev = -1;
            for (String g : ArmorGear.grades()) {
                double v = ArmorGear.mainValue(c, 40, g, "chest", 0);
                check(v > prev, c + " main grows with grade " + g + " " + v);
                prev = v;
            }
            if (!con.raw()) check(!ArmorGear.abilityText(c, 1).isEmpty() && !ArmorGear.abilityText(c, 4).equals(ArmorGear.abilityText(c, 1)), c + " ability text scales");
        }
        // 2026-12-04 사용자 "부옵션하고 주옵션 경계를 확실히 나누고": 40렙 일반 가장 작은 부위 (신발) 의 주옵션 ≥ 같은 스탯 부옵션 최대 × 3 (반올림 0.1 — 2.9배까지),
        // 초월은 × 5 넘게 · 투구는 × 4 가까이
        for (String c : ArmorGear.concepts()) {
            ArmorGear.Concept con = ArmorGear.concept(c);
            if (!ArmorGear.subKinds().contains(con.stat())) continue;
            double subMax = ArmorGear.subRange(con.stat(), 40)[1];
            double boots = ArmorGear.mainValue(c, 40, "common", "boots", 0);
            double bootsT = ArmorGear.mainValue(c, 40, "transcend", "boots", 0);
            double helm = ArmorGear.mainValue(c, 40, "common", "helmet", 0);
            // 2026-12-23 치명 둘 (치명타 · 파괴) 은 경계 예외 (사용자 "부옵션으로 치확을 안가져가고 치명타 피해를 다 챙겨서 너무 쎄짐" · 카드 "치확 부옵 2~3개 기준 50%"):
            // 부옵션으로 챙기는 스탯이라 한 줄이 한 부위 주옵만큼 — 대신 한 벌 (40렙 일반) 이 부옵 최대 둘보다 큼
            if (List.of("crit", "critDmg").contains(c)) {
                double set = ArmorGear.mainValue(c, 40, "common", "helmet", 0) + ArmorGear.mainValue(c, 40, "common", "chest", 0)
                        + ArmorGear.mainValue(c, 40, "common", "legs", 0) + boots;
                check(subMax > 0 && set >= 2 * subMax, c + " set ≥ two subs: " + set + " vs sub max " + subMax);
                continue;
            }
            // 2026-12-23 사용자 "부옵션에 있는 수치도 더 줘도 될듯 그만큼 주옵션은 조금만 올리자" (카드 부옵 ×2 · 주옵 ×1.2): 경계는 예전의 0.6배 (신발 1.7배 · 초월 3배 · 투구 2.2배)
            check(subMax > 0 && boots / subMax >= 1.7 && bootsT / subMax >= 3 && helm / subMax >= 2.2,
                    c + " main ≫ sub: boots " + boots + " · transcend boots " + bootsT + " · helmet " + helm + " vs sub max " + subMax);
        }
        // 그 부위의 주옵션과 같은 갈래는 부옵션으로 나오지 않음 (모든 아이템 · 초월 넷 — 난수 여러 가지)
        boolean noMain = true;
        double[] rs = {0.0, 0.99, 0.5, 0.25, 0.75, 0.1, 0.9, 0.33};
        int[] ri = {0};
        for (ArmorGear.Def x : ArmorGear.all()) {
            String stat = ArmorGear.concept(x.concept()).stat();
            for (int k = 0; k < 6; k++) {
                for (ArmorGear.Sub sub : ArmorGear.rollSubs(x, "transcend", () -> rs[ri[0]++ % rs.length])) noMain &= !ArmorGear.family(stat).contains(sub.kind());
            }
        }
        check(noMain, "subs never repeat the piece's main stat family");
        check(ArmorGear.family("atk").containsAll(List.of("atk", "atkFlat")) && ArmorGear.family("hp").contains("hpPct") && ArmorGear.family("defPct").contains("def")
                && ArmorGear.family("crit").equals(List.of("crit")) && ArmorGear.family(null).isEmpty(), "main stat families");
        // 세트 이름 (2026-12-10 섬 · 컨셉마다 하나 — 300개 모두 다름 · 그 섬에서 그 컨셉은 한 등급에만) · 아이템 이름 = 세트 이름 + 부위
        List<String> everySet = ArmorGear.setNames();
        Set<String> setNames = new HashSet<>(everySet);
        check(everySet.size() == 312 && setNames.size() == 312 && !setNames.contains(""), "312 distinct set names (300 + 깡 12) " + everySet.size() + " / " + setNames.size());
        check(ArmorGear.setName("muspel", "atk").equals("붉은 가시") && ArmorGear.setName("muspel", "boss").equals("거인 토벌대")
                && ArmorGear.setName("midgard", "atk").equals("견습 검사") && ArmorGear.setName("sands", "hp").equals("오아시스 샘")
                && ArmorGear.setName("sage", "rune").equals("고대 룬") && ArmorGear.setName("muspel", "atk", "common").equals("붉은 가시")
                && ArmorGear.setName("muspel", "nope").equals("무스펠") && ArmorGear.setName("nowhere", "atk").isEmpty(), "set name by island · concept");
        String nmHero = ArmorGear.name(ArmorGear.def("muspel", "boss", "helmet"), "hero", 0, false);
        check(nmHero.endsWith("거인 토벌대 투구"), "hero name " + nmHero);
        String nm = ArmorGear.name(ArmorGear.def("muspel", "atk", "helmet"), "transcend", 3, false);
        check(nm.endsWith("+3 붉은 가시 투구") && !nm.contains("무스펠"), "name " + nm);
        check(near(ArmorGear.mainValue("atk", 40, "common", "chest", 0), 5.6, 1e-9), "atk L40 chest 5.6 (2026-12-23 ×1.2 · 9판 16)");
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
                check(subs.size() == ArmorGear.subCount(g) && inRange, g + " " + i.key() + " subs " + subs);
            }
        }
        // 2026-12-28 같은 부옵션이 여러 줄 (줄마다 풀에서 다시 뽑음) · 값은 반 (치명타 피해 40렙 [1.75 → 1.8, 2.6])
        double[] same = {0.3, 0.5, 0.3, 0.9, 0.3, 0.1, 0.3, 0.7};
        int[] si = {0};
        List<ArmorGear.Sub> twice = ArmorGear.rollSubs(40, "transcend", () -> same[si[0]++ % same.length]);
        check(twice.size() == 4 && twice.stream().map(ArmorGear.Sub::kind).distinct().count() == 1, "same sub on every line " + twice);
        double[] cd40 = ArmorGear.subRange("critDmg", 40);
        check(near(cd40[0], 1.8, 1e-9) && near(cd40[1], 2.6, 1e-9), "critDmg 40 halved " + cd40[0] + " " + cd40[1]);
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
        check(near(c10.rate(), 0.128, 1e-9) && c10.stone() == 7 && c10.bright() == 4, "+11 cost " + c10);
        check(near(c14.rate(), 0.067, 1e-9) && near(c40.rate(), 0.001, 1e-9) && c40.stone() > c14.stone(), "rates fade to 0.1% " + c14 + " " + c40); // 2027-01-02 단계마다 × 0.85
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
        // 2026-12-11 마을 섬도 큐브가 나옴 (제작이 없어져 마을 섬 희귀 ~ 초월의 길이 큐브뿐)
        check(ArmorGear.dropIsland("midgard", 8).key().equals("midgard") && ArmorGear.dropIsland(null, 4).key().equals("harvest")
                && ArmorGear.dropIsland(null, 58).level() == 55 && ArmorGear.dropIsland(null, -1).key().equals("midgard"), "drop island by level (the town drops too)");
        // 2026-12-10 모든 섬에 모든 계열 · 등급 → 그 레벨 이하 가장 높은 섬
        check(ArmorGear.islandAtMost(40).key().equals("shieldwall") && ArmorGear.islandAtMost(39).key().equals("snowcrown") && ArmorGear.islandAtMost(30).key().equals("frost")
                && ArmorGear.islandAtMost(-3).key().equals("midgard") && ArmorGear.islandAtMost(99).level() == 55, "island ≤ level");
        // 드랍 컨셉 = 그 섬 · 그 등급의 다섯 가운데 하나
        ArmorGear.Island musp = ArmorGear.island("muspel");
        check("atk".equals(ArmorGear.rollConcept(musp, "transcend", () -> 0.0)) && "raid".equals(ArmorGear.rollConcept(musp, "transcend", () -> 0.9999))
                && "elem".equals(ArmorGear.rollConcept(musp, "transcend", () -> 0.5)) && "steal".equals(ArmorGear.rollConcept(musp, "common", () -> 0.0))
                && ArmorGear.rollConcept(musp, "nope", () -> 0.5) == null && ArmorGear.rollConcept(null, "rare", () -> 0.5) == null, "roll concept within the grade");
        check(ArmorGear.shopIsland(0).key().equals("midgard") && ArmorGear.shopIsland(10).key().equals("sands") && ArmorGear.shopIsland(40).key().equals("shieldwall")
                && ArmorGear.shopIsland(60).key().equals("shieldwall"), "shop island by level");
        // 2026-12-11 장비 큐브 (몬스터 드랍 = 큐브 · 열면 등급 → 세트 → 부위 → 부옵션) · 장비 분해 (골드) — 제작은 없음
        check(ArmorGear.cubeIslands().size() == 12 && ArmorGear.cubeIslands().get(0).key().equals("midgard"), "a cube on every island " + ArmorGear.cubeIslands().size());
        for (ArmorGear.Island i : ArmorGear.cubeIslands()) {
            String cid = ArmorGear.cubeId(i.key());
            check(cid.equals("rpg:gear_cube_" + i.key()) && ArmorGear.cubeIsland(cid) == i && ArmorGear.cubeName(i).equals(i.name() + " 장비 큐브"), "cube id · name " + cid);
            List<String> cl = ArmorGear.cubeLore(i);
            // 2026-12-22 TMI 없음: 섬 · 착용 레벨 · 등급 확률 · 여는 법만 (분해 골드 · 자동분해 · 괄호 풀이 줄 없음)
            check(cl.size() >= 5 && cl.size() <= 6 && cl.get(0).contains(i.name()) && cl.get(0).contains(i.level() + "렙") && String.join(" ", cl).contains("초월")
                    && !String.join(" ", cl).contains("골드") && !String.join(" ", cl).contains("("), "cube lore " + cl);
            for (String l : cl) check(l.startsWith("§r"), "cube lore line starts plain: " + l);
            // 어떤 난수로 열어도 그 섬 · 굴린 등급의 세트 · 부옵션 수는 등급 수
            for (double x : new double[] {0, 0.3, 0.62, 0.63, 0.87, 0.9, 0.96, 0.99, 0.996, 0.9999}) {
                ArmorGear.Roll r = ArmorGear.rollCube(i, () -> x);
                check(r != null && r.def().island().equals(i.key()) && r.grade().equals(ArmorGear.gradeOf(r.def())) && r.grade().equals(ArmorGear.rollGrade(() -> x))
                        && r.subs().size() == ArmorGear.subCount(r.grade()), "cube roll " + i.key() + " " + x + " → " + r);
            }
        }
        check(ArmorGear.cubeIsland("rpg:gear_cube_nowhere") == null && ArmorGear.cubeIsland("rpg:armor_sands_crit_chest") == null && ArmorGear.cubeIsland(null) == null, "not a cube");
        // 2026-12-23 등급 큐브 (사용자 "일반 박스, 희귀 박스, 등등 초월 박스 … 해당하는 등급의 박스를 열면 그 등급에 맞게"): 섬 × 등급 다섯, 열면 늘 그 등급
        check(ArmorGear.cubeGrades().equals(List.of("common", "rare", "noble", "hero", "transcend")), "cube grades " + ArmorGear.cubeGrades());
        for (ArmorGear.Island i : ArmorGear.cubeIslands()) {
            int prevGold = 0;
            for (String g : ArmorGear.cubeGrades()) {
                String gid = ArmorGear.cubeId(i.key(), g);
                check(gid.equals("rpg:gear_cube_" + i.key() + "_" + g) && ArmorGear.cubeIsland(gid) == i && g.equals(ArmorGear.cubeGrade(gid))
                        && ArmorGear.cubeName(i, g).equals(i.name() + " " + ArmorGear.gradeName(g) + " 장비 큐브") && ArmorGear.cubeTitle(i, g, false).contains(ArmorGear.gradeColor(g, false)),
                        "graded cube id · name " + gid);
                List<String> gl = ArmorGear.cubeLore(i, g);
                check(gl.size() == 5 && gl.get(0).contains(i.level() + "렙") && gl.get(2).contains(ArmorGear.gradeName(g)) && !String.join(" ", gl).contains("(")
                        && !String.join(" ", gl).contains("%"), "graded cube lore " + gl);
                for (String l : gl) check(l.startsWith("§r"), "graded cube lore line starts plain: " + l);
                for (double x : new double[] {0, 0.3, 0.62, 0.87, 0.99, 0.9999}) {
                    ArmorGear.Roll r = ArmorGear.rollCube(i, g, () -> x);
                    check(r != null && r.grade().equals(g) && r.def().island().equals(i.key()) && g.equals(ArmorGear.gradeOf(r.def())) && r.subs().size() == ArmorGear.subCount(g),
                            "graded cube roll " + gid + " " + x + " → " + r);
                }
                // 열지 않고 분해 = 그 등급 갑옷을 분해한 값 (등급이 높을수록 많거나 같음)
                int cg = ArmorGear.cubeGold(i, g);
                check(cg == ArmorGear.salvageGold(ArmorGear.def(i.key(), i.concepts().get(0), "helmet"), g) && cg >= Math.max(1, prevGold), "graded cube gold " + gid + " " + cg);
                prevGold = cg;
            }
            check(ArmorGear.cubeGrade(ArmorGear.cubeId(i.key())) == null && ArmorGear.cubeId(i.key(), null).equals(ArmorGear.cubeId(i.key()))
                    && ArmorGear.cubeName(i, null).equals(ArmorGear.cubeName(i)) && ArmorGear.cubeLore(i, null).equals(ArmorGear.cubeLore(i))
                    && ArmorGear.cubeGold(i, null) == ArmorGear.cubeGold(i), "old cube stays random " + i.key());
        }
        check(ArmorGear.cubeIsland("rpg:gear_cube_sands_nope") == null && ArmorGear.cubeGrade("rpg:gear_cube_sands_nope") == null && ArmorGear.cubeGrade("rpg:gear_cube_nowhere_rare") == null
                && ArmorGear.cubeGrade(null) == null && ArmorGear.cubeGrade("rpg:armor_sands_crit_chest") == null, "not a graded cube");
        check(ArmorGear.rollCube(musp, "transcend", () -> 0.0).grade().equals("transcend") && ArmorGear.rollCube(musp, "common", () -> 0.9999).grade().equals("common")
                && ArmorGear.rollCube(null, "rare", () -> 0.5) == null, "graded cube ignores the grade weights");
        ArmorGear.Roll top = ArmorGear.rollCube(musp, () -> 0.9999);
        check(top.grade().equals("transcend") && top.def().concept().equals("raid") && top.def().piece().equals("boots") && top.subs().size() == 4, "best roll " + top);
        ArmorGear.Roll low = ArmorGear.rollCube(musp, () -> 0.0);
        check(low.grade().equals("common") && low.def().concept().equals("steal") && low.def().piece().equals("helmet") && low.subs().isEmpty(), "lowest roll " + low);
        check(ArmorGear.rollCube(null, () -> 0.5) == null && ArmorGear.cubeMulti() == 10 && ArmorGear.cubeOpenTicks() == 26, "cube settings");
        // 열 때마다 등급 몫대로 (1만 번 — 씨앗을 정한 난수)
        java.util.Random rnd = new java.util.Random(20261211L);
        Map<String, Integer> cubeGrades = new java.util.HashMap<>();
        java.util.Set<String> setsSeen = new java.util.HashSet<>();
        for (int n = 0; n < 10000; n++) {
            ArmorGear.Roll r = ArmorGear.rollCube(musp, rnd::nextDouble);
            cubeGrades.merge(r.grade(), 1, Integer::sum);
            setsSeen.add(r.def().concept());
        }
        check(Math.abs(cubeGrades.get("common") - 6200) < 250 && Math.abs(cubeGrades.get("rare") - 2500) < 250 && Math.abs(cubeGrades.get("noble") - 900) < 150
                && Math.abs(cubeGrades.getOrDefault("hero", 0) - 350) < 100 && cubeGrades.getOrDefault("transcend", 0) > 15 && cubeGrades.getOrDefault("transcend", 0) < 100,
                "cube grade shares " + cubeGrades);
        check(setsSeen.size() == 26 && setsSeen.contains("raw"), "every set of the island comes out of its cube " + setsSeen.size());
        // 분해 골드: 등급 값 × 섬 레벨 배율 (반올림 · 최소 1) — 등급이 높을수록 · 섬이 높을수록 많거나 같음
        check(ArmorGear.salvageEnabled(), "salvage on");
        ArmorGear.Def lowChest = ArmorGear.def("midgard", "atk", "chest");
        ArmorGear.Def midChest = ArmorGear.def("shieldwall", "atk", "chest");
        ArmorGear.Def topChest = ArmorGear.def("rift", "steal", "chest");
        check(ArmorGear.salvageGold(lowChest, "common") == 1 && ArmorGear.salvageGold(lowChest, "rare") == 1 && ArmorGear.salvageGold(lowChest, "noble") == 2
                && ArmorGear.salvageGold(lowChest, "hero") == 5 && ArmorGear.salvageGold(lowChest, "transcend") == 15, "salvage at level 0");
        check(ArmorGear.salvageGold(midChest, "common") == 1 && ArmorGear.salvageGold(midChest, "rare") == 2 && ArmorGear.salvageGold(midChest, "noble") == 4
                && ArmorGear.salvageGold(midChest, "hero") == 10 && ArmorGear.salvageGold(midChest, "transcend") == 30, "salvage at level 40");
        check(ArmorGear.salvageGold(topChest, "common") == 1 && ArmorGear.salvageGold(topChest, "rare") == 3 && ArmorGear.salvageGold(topChest, "noble") == 6
                && ArmorGear.salvageGold(topChest, "hero") == 14 && ArmorGear.salvageGold(topChest, "transcend") == 41, "salvage at level 55 " + ArmorGear.salvageGold(topChest, "noble"));
        check(ArmorGear.salvageGold(null, "hero") == 0 && ArmorGear.salvageGold(midChest, "nope") == 0, "nothing for unknown");
        int prevCube = 0;
        for (ArmorGear.Island i : ArmorGear.cubeIslands()) {
            int cg = ArmorGear.cubeGold(i);
            double ev = ArmorGear.cubeExpectedGold(i);
            // 열지 않고 분해 = 1 골드부터, 열어서 분해하는 기대값보다 많지 않음 (여는 쪽이 손해가 아님)
            check(cg >= 1 && cg >= prevCube && cg <= ev + 1e-9 && ev < 4, "cube gold " + i.key() + " " + cg + " ≤ expected " + ev);
            prevCube = cg;
            int prev = 0;
            for (String g : ArmorGear.grades()) {
                int v = ArmorGear.salvageGold(ArmorGear.def(i.key(), i.concepts().get(0), "helmet"), g);
                check(v >= Math.max(1, prev), "salvage grows with grade " + i.key() + " " + g + " " + v);
                prev = v;
            }
        }
        // 2026-12-26 실버 단위 (SilverScale): 40렙 상점 기본 값 32 × 230 = 7,360 → 부위 × 0.3 · 0.45 · 0.4 · 0.25 (올림), 20렙 아래는 그대로
        double shopBase40 = SilverScale.round(32 * SilverScale.of(40));
        int shopH = (int) Math.ceil(shopBase40 * 0.3 - 1e-9), shopC = (int) Math.ceil(shopBase40 * 0.45 - 1e-9), shopL = (int) Math.ceil(shopBase40 * 0.4 - 1e-9), shopF = (int) Math.ceil(shopBase40 * 0.25 - 1e-9);
        check(ArmorGear.shopPrice(40, "chest") == shopC && ArmorGear.shopSetPrice(40) == (int) Math.floor((shopH + shopC + shopL + shopF) * 0.9) && ArmorGear.shopPrice(8, "chest") == 2,
                "shop prices " + ArmorGear.shopPrice(40, "chest") + " " + ArmorGear.shopSetPrice(40) + " " + ArmorGear.shopPrice(8, "chest"));

        // 예전 갑옷 · 글자
        // 2026-12-10 예전 갑옷 → 그 컨셉이 그 등급인 가까운 섬 (10렙 안), 없으면 같은 계열의 그 등급 세트 (등급을 지킴 — 컨셉은 그 계열 안에서 바뀔 수 있음)
        for (String t : List.of("str", "dex", "vit", "strvit", "int", "intstr", "strdex", "dexint", "vitstr", "intvit")) {
            for (double lv : List.of(0.0, 10.0, 20.0, 30.0, 40.0, 50.0)) {
                for (String g : ArmorGear.grades()) {
                    ArmorGear.Def ld = ArmorGear.legacyDef(t, lv, "chest", g);
                    check(ld != null && ArmorGear.line(ld.concept()).equals(ArmorGear.line(ArmorGear.legacyConcept(t))) && g.equals(ArmorGear.gradeOf(ld)) && ld.level() <= Math.max(lv, 0),
                            "legacy " + t + " " + lv + " " + g + " → " + ld);
                }
            }
        }
        check(ArmorGear.legacyDef("str", 40, "helmet", "transcend").id().equals("rpg:armor_shieldwall_atk_helmet")
                && ArmorGear.legacyDef("str", 0, "boots", "common").id().equals("rpg:armor_midgard_atk_boots")
                && ArmorGear.legacyDef("vit", 40, "chest", "transcend").id().equals("rpg:armor_shieldwall_shield_chest")
                && ArmorGear.legacyDef("dex", 20, "boots", "common").id().equals("rpg:armor_thunder_dodge_boots")
                && ArmorGear.legacyDef("dex", 10, "boots", "common").id().equals("rpg:armor_midgard_crit_boots")
                && ArmorGear.legacyDef("int", 50, "helmet", "transcend").id().equals("rpg:armor_cape_cdr_helmet")
                && ArmorGear.legacyDef("str", 40, "chest", "nope") == null, "legacy str 40 초월 → 불꽃 군단 · vit 40 초월 → 방패 성벽");
        // 왕실 보상 (초월 한 벌): 그 컨셉이 30 ~ 40렙 섬에서 초월이면 그 세트, 아니면 40렙 이하 가장 높은 섬의 같은 계열 초월
        check(ArmorGear.rewardDef("str", 40, "chest").id().equals("rpg:armor_shieldwall_atk_chest") && ArmorGear.rewardDef("int", 40, "chest").id().equals("rpg:armor_snowcrown_int_chest")
                && ArmorGear.rewardDef("dex", 40, "chest").id().equals("rpg:armor_snowcrown_crit_chest") && ArmorGear.rewardDef("strvit", 40, "chest").id().equals("rpg:armor_snowcrown_def_chest")
                && ArmorGear.rewardDef("vit", 40, "chest").id().equals("rpg:armor_shieldwall_shield_chest"), "royal reward sets " + ArmorGear.rewardDef("vit", 40, "chest"));
        for (String t : List.of("str", "dex", "vit", "strvit", "int")) check("transcend".equals(ArmorGear.gradeOf(ArmorGear.rewardDef(t, 40, "helmet"))), "royal " + t + " is a transcend set");
        String name = ArmorGear.name(d, "transcend", 7, false);
        check(name.endsWith("+7 전갈 독침 갑옷") && ArmorGear.name(d, "hero", 0, false).endsWith("전갈 독침 갑옷"), "name " + name);
        List<String> lore = ArmorGear.lore(d, "transcend", List.of(new ArmorGear.Sub("exp", 2)), 3);
        String all2 = String.join("\n", lore);
        check(all2.contains("사막 섬") && all2.contains("주옵션") && all2.contains("치명타 확률") && all2.contains("부옵션") && all2.contains("경험치 획득량")
                && all2.contains("특수 능력") && all2.contains("매의 눈") && all2.contains("요구 레벨 §f8") && !all2.contains("강화 +3") && !all2.contains("렙)"), "lore\n" + all2);
        // 2026-12-22 TMI 없음: 부옵션 없는 일반 갑옷은 부옵션 칸이 없음 (예전 "없음 (희귀부터 등급마다 하나씩)")
        String plainCommon = String.join("\n", ArmorGear.lore(d, "common", List.of(), 0));
        check(!plainCommon.contains("부옵션") && !plainCommon.contains("희귀부터") && !plainCommon.contains("("), "common lore without TMI\n" + plainCommon);
        // 칸 나눔: 주옵션 · 부옵션 · 특수 능력 · 방어력 사이마다 나눔 줄, 주옵션이 부옵션보다 먼저
        int rules = 0;
        for (String l : lore) if (l.contains("────")) rules++;
        check(rules == 4 && all2.indexOf("주옵션") < all2.indexOf("부옵션") && all2.indexOf("부옵션") < all2.indexOf("특수 능력"), "lore sections " + rules);
        check(!String.join("\n", ArmorGear.lore(d, "hero", List.of(), 0)).contains("특수 능력"), "no ability below transcend");
        // 2026-12-23 운영자 부옵션 명령어: 부옵션을 정한 갑옷 (fixed) 의 빈 목록 = 부옵션 없음 (칸 없음) · 견본 (fixed 아님) 은 "얻을 때 N개 굴림"
        String fixedEmpty = String.join("\n", ArmorGear.lore(d, "hero", List.of(), 0, -1, true));
        String sampleEmpty = String.join("\n", ArmorGear.lore(d, "hero", List.of(), 0, -1, false));
        check(!fixedEmpty.contains("부옵션") && !fixedEmpty.contains("굴림") && sampleEmpty.contains("얻을 때 3개 굴림"), "fixed empty subs\n" + fixedEmpty);
        String fixedMore = String.join("\n", ArmorGear.lore(d, "rare", List.of(new ArmorGear.Sub("boss", 30), new ArmorGear.Sub("critDmg", 50), new ArmorGear.Sub("hp", 7)), 0, -1, true));
        check(fixedMore.contains("보스 피해 §f+30%") && fixedMore.contains("치명타 피해 §f+50%") && fixedMore.contains("체력 §f" + Units.at(d.level(), () -> ArmorGear.fmt("hp", 7))), "fixed subs beyond the grade count\n" + fixedMore);
        // 고를 수 있는 옵션 종류 (stats) 에 부옵션 풀이 모두 있음 (이름이 있음)
        for (String k : ArmorGear.subKinds()) check(ArmorGear.statKinds().contains(k) && !ArmorGear.statName(k).equals(k), "stat kind has a name " + k);
        // 2026-12-04 사용자: 주옵션 머리 줄에 컨셉 없음 · 부옵션 머리 줄에 줄 수 없음 · "부위끼리 더해짐" 없음
        check(!all2.contains("컨셉") && !all2.contains("1줄") && !all2.contains("부위끼리") && lore.contains("§r§3부옵션"), "lore headers\n" + all2);
        // 특수 능력 글은 끝난 문장 ("…니다.") — "한 번 더" 로 끝나지 않음
        for (String c : ArmorGear.concepts()) {
            if (ArmorGear.raw(c)) continue; // 깡 컨셉은 특수 능력이 없음 (아래 깡 컨셉 확인)
            String t = ArmorGear.abilityText(c, 1);
            check(t.endsWith("니다.") && !t.endsWith("한 번 더"), c + " ability sentence: " + t);
            // 단계 값 (2026-12-04 사용자 "단계 값 5/10/15/20%"): 1 ~ 4부위 값 · 끝난 문장, 입은 수의 단계만 밝게
            String plain = ArmorGear.abilitySteps(c, -1, "§f").replaceAll("§.", "");
            check(plain.endsWith("니다.") && plain.chars().filter(ch -> ch == '/').count() >= 3 && !plain.contains("{") && !t.contains("{"), c + " steps: " + plain);
            check(!ArmorGear.concept(c).abilityName().isEmpty() && !ArmorGear.concept(c).desc().isEmpty() && !ArmorGear.statName(ArmorGear.concept(c).stat()).equals(ArmorGear.concept(c).stat()),
                    c + " ability name · desc · stat name");
            check(!ArmorGear.abilitySteps(c, -1, "§f").contains("§e§l") && !ArmorGear.abilitySteps(c, 0, "§f").contains("§e§l"), c + " no bright step when unknown / none");
            check(ArmorGear.abilitySteps(c, 3, "§f").contains("§e§l"), c + " step 3 bright");
        }
        // 2026-12-04 사용자 "공격력 빼고 다 올리자": 치명타 · 파괴 · 질풍 · 마력 해방 · 행운 (공격력 「광전」 은 그대로)
        // 2026-12-05 스탯 역할 2판 (사용자 "4. 바꿔"): 무기 치명 0 · 민첩 치명 → 치명타 9 · 3.5, 파괴 45 · 7, 질풍 35 · 10, 마력 = 마력 % (matk) 15 (힐러 · 마법 직업)
        // 2026-12-23 9판 (치명 너프 — 카드 목표 중종결 치명타 갑옷 70% · 파괴 갑옷 ×2.5): 치명타 17.7 · 파괴 36.4, 공격력 16, 마력 24 「마력 해방」 가하는 피해 3 · 룬 「룬 공명」 가하는 피해 1
        check(ArmorGear.concept("crit").set() == 17.7 && ArmorGear.ability("crit", "crit") == 3.5, "crit 17.7 (9판) · 3.5");
        check(ArmorGear.concept("critDmg").set() == 36.4 && ArmorGear.ability("critDmg", "critDmg") == 7, "critDmg 36.4 (9판) · 7");
        check(ArmorGear.concept("aspd").set() == 42 && ArmorGear.ability("aspd", "aspd") == 10, "aspd 42 · 10");
        // 2026-12-23 마법 계열 10판 (사용자 "가하는 피해 증가, 룬 피해 증가, 마력 % 증가 이런식에 특수 효과가 여러개" · 고름 "마법 계열 다섯의 효과를 다르게"):
        // 마력 「마력 해방」 마력 % 6 · 룬 「룬 공명」 룬 피해 2.5 (쌓임 3) · 원소 「원소 폭주」 가하는 피해 3 — 다섯이 모두 다른 것을 올림
        // 2026-12-28 마력 주옵션 24 → 18.6 (부옵션을 쪼갠 뒤 물리 · 마력 세팅이 비슷하게 깎이게 — 사용자 "고르게 맞추기")
        check(ArmorGear.concept("int").set() == 18.6 && ArmorGear.concept("int").stat().equals("matk") && ArmorGear.ability("int", "matk") == 6
                && ArmorGear.ability("int", "dealt") == 0, "int matk 18.6 · special matk 6 (10판)");
        check(ArmorGear.abilityText("int", 4).equals("스킬을 쓰면 6초 동안 마력이 24% 오릅니다.")
                && ArmorGear.abilityText("rune", 2).equals("스킬을 쓸 때마다 6초 동안 룬 피해가 5% 오르며, 3번까지 쌓입니다.")
                && ArmorGear.abilityText("elem", 4).equals("원소 반응을 일으키면 6초 동안 가하는 피해가 12% 오릅니다."),
                "magic specials " + ArmorGear.abilityText("int", 4) + " / " + ArmorGear.abilityText("rune", 2) + " / " + ArmorGear.abilityText("elem", 4));
        java.util.Set<String> magicSpecials = new java.util.HashSet<>();
        for (String c : List.of("int", "cdr", "rune", "elem", "heal")) {
            check("magic".equals(ArmorGear.concept(c).line()), c + " is in the magic line");
            String t = ArmorGear.abilityText(c, 1);
            magicSpecials.add(t.contains("마력이") ? "matk" : t.contains("룬 피해") ? "rune" : t.contains("가하는 피해") ? "dealt" : t.contains("재사용") ? "cdr" : t.contains("회복량") ? "heal" : t);
        }
        check(magicSpecials.equals(java.util.Set.of("matk", "rune", "dealt", "cdr", "heal")), "five different magic specials " + magicSpecials);
        check(ArmorGear.ability("drop", "chance") == 5 && ArmorGear.concept("atk").set() == 16 && ArmorGear.ability("atk", "atk") == 5 && ArmorGear.ability("atk", "hpCut") == 5,
                "drop 5 · atk 16 (9판)");
        check(ArmorGear.abilitySteps("crit", -1, "§f").replaceAll("§.", "").contains("3.5/7/10.5/14%p"), "crit steps " + ArmorGear.abilitySteps("crit", -1, "§f").replaceAll("§.", ""));
        // 직업 스킬 · 룬 치명 (Combat.skillCritMult — 바탕 = 무기 + 스탯 트리로 나눔): 갑옷 · 아티팩트 치명이 없으면 평균 1
        check(Math.abs(Combat.skillCritExpected(0.54, 2.5, 0.54, 2.5) - 1) < 1e-12, "skill crit avg 1 without armor");
        double eb = 1 + 0.54 * 1.5;
        check(Math.abs(Combat.skillCritMult(true, 0.54, 2.5, 2.5) - 2.5 / eb) < 1e-12 && Math.abs(Combat.skillCritMult(false, 0.54, 2.5, 2.5) - 1 / eb) < 1e-12,
                "skill crit one hit");
        check(Combat.skillCritExpected(0.11, 1.7, 0.45, 1.7) > 1.2 && Combat.skillCritExpected(0.11, 1.7, 0.11, 2.3) > 1.05, "armor crit · crit dmg raise skills");
        check(Math.abs(Combat.critExpect(1.2, 2) - (1 + Combat.critCap())) < 1e-12, "crit cap " + Combat.critCap());
        check(ArmorGear.abilitySteps("raid", -1, "§f").replaceAll("§.", "").equals("보스를 잡으면 5/10/15/20% 확률로 보상 아이템을 한 번 더 받습니다."),
                "raid steps " + ArmorGear.abilitySteps("raid", -1, "§f"));
        check(ArmorGear.abilitySteps("raid", 2, "§f").contains("§75§8/§e§l10§8/§715§8/§720§f%"), "raid step 2 " + ArmorGear.abilitySteps("raid", 2, "§f"));
        check(ArmorGear.abilitySteps("atk", -1, "§f").replaceAll("§.", "").equals("최대 체력이 5/10/15/20% 줄고, 그만큼 공격력이 오릅니다."),
                "atk steps " + ArmorGear.abilitySteps("atk", -1, "§f").replaceAll("§.", ""));
        check(ArmorGear.abilitySteps("hp", -1, "§f").replaceAll("§.", "").contains("0.6/1.2/1.8/2.4%"), "hp steps");
        String seen = String.join("\n", ArmorGear.lore(d, "transcend", List.of(), 0, 2));
        check(seen.contains(ArmorGear.abilitySteps(d.concept(), 2, "§f")) && seen.indexOf("§e§l", seen.indexOf("특수 능력")) > 0, "lore worn 2\n" + seen);
        check(ArmorGear.lack(d, 7).equals(List.of("레벨 8")) && ArmorGear.lack(d, 8).isEmpty(), "level requirement only");
        // 2026-12-10 새 컨셉 열다섯: 능력 글은 규칙의 틀 ({키} 그대로 · {키*} 부위 수만큼) · 주옵션 글 · 셈 값
        check(ArmorGear.abilitySteps("basic", -1, "§f").replaceAll("§.", "").equals("평타를 칠 때마다 3초 동안 평타 피해가 1.5/3/4.5/6% 오르며, 5번까지 쌓입니다."),
                "basic steps " + ArmorGear.abilitySteps("basic", -1, "§f").replaceAll("§.", ""));
        check(ArmorGear.abilityText("regen", 2).equals("체력이 30% 아래로 떨어지면 60초에 한 번, 최대 체력의 12%를 바로 회복합니다."), "regen text " + ArmorGear.abilityText("regen", 2));
        check(ArmorGear.abilitySteps("shield", 4, "§f").contains("§72§8/§74§8/§76§8/§e§l8§f%"), "shield step 4 " + ArmorGear.abilitySteps("shield", 4, "§f"));
        check(ArmorGear.abilityText("nope", 1).isEmpty() && ArmorGear.abilitySteps("nope", 1, "§f").isEmpty(), "unknown concept has no ability text");
        String runeLore = String.join("\n", ArmorGear.lore(ArmorGear.def("sage", "rune", "chest"), "transcend", List.of(), 0));
        check(runeLore.contains("룬 피해") && runeLore.contains("룬 공명") && runeLore.contains("쌓입니다."), "new concept lore\n" + runeLore);
        check(ArmorGear.line("shield", 6).equals("10초마다 최대 체력 보호막 +6%") && ArmorGear.line("regen", 1.5).equals("5초마다 최대 체력 재생 +1.5%")
                && ArmorGear.line("steal", 5).equals("5초마다 최대 체력 흡혈 +5%") && ArmorGear.line("thorns", 30).equals("최대 체력 비례 가시 피해 +30%")
                && ArmorGear.line("mob", 14).equals("일반 몬스터 피해 +14%"),
                "new stat lines " + ArmorGear.line("shield", 6));
        check(ArmorGear.mechanic("dodgeCap", 0) == 35 && ArmorGear.mechanic("regenSecs", 0) == 5 && ArmorGear.mechanic("shieldSecs", 0) == 10 && ArmorGear.mechanic("nope", 7) == 7,
                "mechanics");
        // 작은 값 주옵션도 가장 낮은 섬 (0렙) 의 가장 작은 부위에서 0 이 되지 않음
        for (String c : ArmorGear.concepts()) {
            check(ArmorGear.mainValue(c, 0, "common", "boots", 0) >= 0.1, c + " L0 common boots main " + ArmorGear.mainValue(c, 0, "common", "boots", 0));
        }
        // 2026-12-23 체력 · 공격력 깡 = 보이는 단위 (Units ×250 — "+3,000"), 나머지는 그대로
        // 2026-12-24 깡 = 적힌 값 × 레벨 계수 (Units.flat — 정하지 않으면 60렙 ×250)
        check(ArmorGear.fmt("hp", 12).equals(Units.on() ? "+" + Units.flatText(12, "12") : "+12") && ArmorGear.fmt("crit", 1.5).equals("+1.5%p")
                && ArmorGear.fmt("atkFlat", 1.5).equals(Units.on() ? "+" + Units.flatText(1.5, "1.5") : "+1.5") && ArmorGear.fmt("def", 4).equals("+4"),
                "fmt " + ArmorGear.fmt("hp", 12) + " " + ArmorGear.fmt("crit", 1.5) + " " + ArmorGear.fmt("atkFlat", 1.5));

        // 2026-12-11 깡 컨셉 「무쇠」 (사용자 "주옵션없고 깡공만 높은 무기나 방어구도 있으면 좋을듯"): 주옵션 · 특수 능력 없음 — 그 부위의 기본 방어력 × (1 + 30% × 등급 배율 × 강화)
        ArmorGear.Concept rawC = ArmorGear.concept("raw");
        check(rawC != null && rawC.raw() && rawC.name().equals("무쇠") && rawC.ability() == null && rawC.abilityName().isEmpty() && rawC.set() == 30 && ArmorGear.raw("raw")
                && !ArmorGear.raw("def") && !ArmorGear.raw("nope") && !ArmorGear.raw((ArmorGear.Def) null), "raw concept " + rawC);
        Map<String, String> rawGrades = new java.util.LinkedHashMap<>();
        for (ArmorGear.Island i : ArmorGear.islands()) rawGrades.put(i.key(), ArmorGear.gradeOf(i.key(), "raw"));
        check(rawGrades.toString().equals("{midgard=common, harvest=rare, sands=noble, tides=hero, thunder=common, frost=rare, snowcrown=noble, shieldwall=hero, muspel=common, "
                + "cape=rare, rift=noble, sage=hero}"), "raw set grades by island " + rawGrades);
        check(ArmorGear.setName("midgard", "raw").equals("대장간 무쇠") && ArmorGear.setName("sage", "raw").equals("통바위") && ArmorGear.sets("midgard", "common").size() == 6
                && ArmorGear.sets("midgard", "common").get(5).equals("raw") && ArmorGear.sets("midgard", "rare").size() == 5, "raw set names · the town's common sets");
        check(ArmorGear.mainValue("raw", 0, "common", "boots", 0) == 30 && ArmorGear.mainValue("raw", 55, "common", "chest", 0) == 30 && ArmorGear.mainValue("raw", 40, "rare", "chest", 0) == 36
                && ArmorGear.mainValue("raw", 40, "noble", "legs", 0) == 42 && ArmorGear.mainValue("raw", 40, "hero", "helmet", 0) == 48
                && near(ArmorGear.mainValue("raw", 40, "hero", "helmet", 10), 48 * 1.52, 0.05), "raw % by grade · enhance " + ArmorGear.mainValue("raw", 40, "hero", "helmet", 10));
        ArmorGear.Def rawChest = ArmorGear.def("shieldwall", "raw", "chest");
        ArmorGear.Def plainChest = ArmorGear.def("shieldwall", "basic", "chest");
        int heroBase = ArmorGear.defense(40, "hero", "chest");
        check(rawChest != null && rawChest.id().equals("rpg:armor_shieldwall_raw_chest") && "hero".equals(ArmorGear.gradeOf(rawChest)) && ArmorGear.raw(rawChest)
                && ArmorGear.defense(plainChest, "hero") == heroBase && ArmorGear.defense(plainChest, "hero", 10) == heroBase
                && ArmorGear.defense(rawChest, "hero") == (int) Math.round(heroBase * 1.48) && ArmorGear.defense(rawChest, "hero", 10) == (int) Math.round(heroBase * (1 + 48 * 1.52 / 100)),
                "raw chest defense " + heroBase + " → " + ArmorGear.defense(rawChest, "hero") + " → +10 " + ArmorGear.defense(rawChest, "hero", 10));
        // 한 벌: 스탯 합에는 없고 (주옵션이 아님) 방어력 합에 들어감 — 방어력 % · 깡 부옵션은 그 위에
        List<ArmorGear.Worn> rawWorn = new ArrayList<>();
        int rawBase = 0;
        int plainBase = 0;
        for (String p : ArmorGear.PIECES) {
            rawWorn.add(new ArmorGear.Worn(ArmorGear.def("shieldwall", "raw", p), "hero", p.equals("chest") ? List.of(new ArmorGear.Sub("defPct", 2), new ArmorGear.Sub("def", 4)) : List.of(), 0));
            rawBase += ArmorGear.defense(ArmorGear.def("shieldwall", "raw", p), "hero");
            plainBase += ArmorGear.defense(40, "hero", p);
        }
        Map<String, Double> rawTot = ArmorGear.totals(rawWorn);
        check(!rawTot.containsKey("defBase") && rawTot.size() == 2 && near(rawTot.get("defPct"), 2, 1e-9), "raw set totals have no main option " + rawTot);
        check(near(rawBase, plainBase * 1.48, 2.1) && near(ArmorGear.defenseTotal(rawWorn, rawTot), (rawBase + 4) * 1.02, 1e-6) && ArmorGear.abilityPieces(rawWorn).isEmpty(),
                "raw set defense " + plainBase + " → " + rawBase + " · total " + ArmorGear.defenseTotal(rawWorn, rawTot));
        // 같은 등급의 수호 (방어력 % 주옵션) 한 벌보다 방어력이 높음 (깡이 깡인 값) — 40렙 영웅 · 55렙 영웅
        for (String isle : List.of("shieldwall", "sage")) {
            ArmorGear.Island at2 = ArmorGear.island(isle);
            double plain2 = 0;
            double raw2 = 0;
            for (String p : ArmorGear.PIECES) {
                plain2 += ArmorGear.defense(at2.level(), "hero", p);
                raw2 += ArmorGear.defense(ArmorGear.def(isle, "raw", p), "hero");
            }
            double guard = plain2 * (1 + ArmorGear.concept("def").set() * ArmorGear.levelMult(at2.level()) * 1.6 / 100);
            check(raw2 > guard && ArmorGear.reduction(raw2) < 0.9, isle + " raw set " + raw2 + " > guard set " + guard + " (reduction " + ArmorGear.reduction(raw2) + ")");
        }
        // 부옵션: 빼는 갈래 없음 (방어력 · 방어력 % 도 나옴)
        Set<String> rawSubs = new HashSet<>();
        java.util.Random rr = new java.util.Random(7L);
        for (int n = 0; n < 400; n++) for (ArmorGear.Sub sub : ArmorGear.rollSubs(rawChest, "hero", rr::nextDouble)) rawSubs.add(sub.kind());
        check(rawSubs.contains("def") && rawSubs.contains("defPct") && rawSubs.size() == ArmorGear.subKinds().size(), "raw pieces roll every sub kind " + rawSubs);
        // 글: 주옵션 자리에 "깡 방어" (2026-12-22 괄호 풀이 없음) · 기본 방어력 줄 · 특수 능력 없음 · 방어력 줄은 덤을 넣은 값
        List<String> rawLore = ArmorGear.lore(rawChest, "hero", List.of(new ArmorGear.Sub("hp", 3)), 0);
        String rawAll = String.join("\n", rawLore);
        check(rawAll.contains("깡 방어") && !rawAll.contains("주옵션 없음") && rawAll.contains("기본 방어력 +48%") && !rawAll.contains("§6§l주옵션") && !rawAll.contains("특수 능력")
                && rawAll.contains("방어력 §f" + ArmorGear.defense(rawChest, "hero")) && rawAll.contains("부옵션") && rawAll.contains("불 나라 섬"), "raw lore\n" + rawAll);
        String rawEnh = String.join("\n", ArmorGear.lore(rawChest, "hero", List.of(), 10));
        check(!rawEnh.contains("기본 방어력 덤") && rawEnh.contains("방어력 §f" + ArmorGear.defense(rawChest, "hero", 10)), "raw +10 lore\n" + rawEnh);
        check(ArmorGear.name(rawChest, "hero", 0, false).endsWith("통짜 강철 갑옷") && ArmorGear.line("defBase", 30).equals("기본 방어력 +30%"), "raw name · line " + ArmorGear.name(rawChest, "hero", 0, false));
        // 큐브: 그 섬의 깡 세트 등급을 굴리면 여섯 가운데 하나 (마지막 = 깡)
        check("raw".equals(ArmorGear.rollConcept(musp, "common", () -> 0.9999)) && "steal".equals(ArmorGear.rollConcept(musp, "common", () -> 0.0)), "raw comes out of the island's cube");

        // 2026-12-12 큐브 자동분해: 단계 0 꺼짐 → 1 일반 이하 → 2 희귀 이하 → 3 고귀 이하 → 4 영웅 이하 → 꺼짐 (초월은 늘 가방으로)
        check(ArmorGear.autoSalvageMax() == 4, "auto salvage up to hero " + ArmorGear.autoSalvageMax());
        int step = 0;
        StringBuilder cycle = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            step = ArmorGear.autoSalvageNext(step);
            cycle.append(step);
        }
        check(cycle.toString().equals("123401") && ArmorGear.autoSalvageNext(9) == 0 && ArmorGear.autoSalvageNext(-3) == 0, "one press = one step up, then off " + cycle);
        check(!ArmorGear.autoSalvages(0, "common") && ArmorGear.autoSalvages(1, "common") && !ArmorGear.autoSalvages(1, "rare") && ArmorGear.autoSalvages(2, "rare")
                && ArmorGear.autoSalvages(2, "common") && !ArmorGear.autoSalvages(3, "hero") && ArmorGear.autoSalvages(4, "hero") && !ArmorGear.autoSalvages(4, "transcend")
                && !ArmorGear.autoSalvages(99, "transcend") && ArmorGear.autoSalvages(99, "hero") && !ArmorGear.autoSalvages(2, "nope"), "which grades a step salvages");
        check(ArmorGear.autoSalvageLabel(0, false).equals("§7꺼짐") && ArmorGear.autoSalvageLabel(1, false).endsWith("일반 이하")
                && ArmorGear.autoSalvageLabel(4, false).equals(ArmorGear.gradeColor("hero", false) + "영웅 이하") && ArmorGear.autoSalvageLabel(7, true).endsWith("영웅 이하")
                && "rare".equals(ArmorGear.autoSalvageGrade(2)) && ArmorGear.autoSalvageGrade(0) == null && ArmorGear.autoSalvageClamp(-1) == 0 && ArmorGear.autoSalvageClamp(9) == 4,
                "auto salvage labels " + ArmorGear.autoSalvageLabel(2, false));
        check(ArmorGear.cubeLore(musp).stream().noneMatch(l -> l.contains("자동분해")), "cube lore has no auto salvage TMI (2026-12-22)");

        System.out.println("ArmorGearTest: " + ok + " ok, " + BAD.size() + " bad");
        for (String b : BAD) System.out.println("  BAD " + b);
        if (!BAD.isEmpty()) System.exit(1);
    }
}
