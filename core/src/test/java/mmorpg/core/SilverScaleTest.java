package mmorpg.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 2026-12-26 실버 단위 시험 (JUnit 없이 main — check-core.sh): 곡선 (20렙까지 ×1 · 25렙 ×10 · 30렙 ×50 · 40렙 ×230 · 50렙 ×586 · 60렙 ×1,100 · 사이는 로그로 이음),
 * 둥글게 (1,000 부터 유효 숫자 셋), 규칙을 읽을 때 바꾼 값 — 레바테인 제작 30만 · 재료 2배 · 초반 제작은 실버 2배만 · 몬스터 · 보스 실버 · 상점 · 전리품 · 장신구.
 * 하나라도 틀리면 종료 코드 1.
 */
public final class SilverScaleTest {
    private SilverScaleTest() {}

    private static final List<String> BAD = new ArrayList<>();
    private static int ok;

    private static void check(boolean cond, String what) {
        if (cond) ok++;
        else BAD.add(what);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-6 * Math.max(1, Math.abs(b));
    }

    /** 무기 컨셉 제작법 (컨셉 · 레벨 — 종류 제한이 없는 첫 줄) */
    private static Obj craft(String concept, double level) {
        for (Obj o : WeaponConcepts.craftRules()) {
            if (o.str("concept").equals(concept) && o.num("level") == level && !o.has("types")) return o;
        }
        return null;
    }

    /** [키, 수] 목록에서 그 키의 수 */
    private static double pair(Obj o, String list, String key) {
        List<Object> l = o.listOrNull(list);
        if (l == null) return -1;
        for (Object x : l) if (x instanceof List<?> p && key.equals(p.get(0))) return ((Number) p.get(1)).doubleValue();
        return -1;
    }

    public static void main(String[] args) {
        check(SilverScale.ON, "silver scale on (rules_more SILVER_SCALE)");
        // 곡선
        check(near(SilverScale.of(1), 1) && near(SilverScale.of(10), 1) && near(SilverScale.of(20), 1), "early ×1");
        check(near(SilverScale.of(25), 10) && near(SilverScale.of(30), 50) && near(SilverScale.of(40), 230) && near(SilverScale.of(50), 586)
                && near(SilverScale.of(60), 1100) && near(SilverScale.of(70), 1100), "points");
        check(near(SilverScale.of(35), Math.sqrt(50 * 230.0)) && SilverScale.of(45) > 230 && SilverScale.of(45) < 586, "log between points");
        double prev = 0;
        for (int lv = 1; lv <= 60; lv++) {
            check(SilverScale.of(lv) >= prev, "rising at " + lv);
            prev = SilverScale.of(lv);
        }
        check(near(SilverScale.craftSilver(), 2) && near(SilverScale.craftMats(), 2), "craft ×2 · ×2");
        // 둥글게
        check(SilverScale.round(58_880) == 58_900 && SilverScale.round(300_032) == 300_000 && SilverScale.round(187_520) == 188_000, "3 significant digits");
        check(SilverScale.round(0.4) == 1 && SilverScale.round(0) == 0 && SilverScale.round(999.4) == 999 && SilverScale.round(9_600) == 9_600, "small numbers");
        check(SilverScale.amount(40, 10) == 40 && SilverScale.amount(80, 50) == 46_900, "amount");
        check(SilverScale.mats(10) == 20 && SilverScale.mats(0) == 0 && SilverScale.mats(3) == 6, "mats ×2");

        // 레바테인 (사용자 "레비아탄 제조시 30만 실버 소모")
        Obj lae = craft("laevateinn", 50);
        check(lae != null, "laevateinn recipe");
        if (lae != null) {
            check(lae.num("emerald") == 300_000, "laevateinn 300,000 silver: " + lae.num("emerald"));
            check(lae.num("emeraldBase") == 256 && lae.num("count") == 20 && lae.num("countBase") == 10, "laevateinn shards 10 → 20");
            check(pair(lae, "also", "muspel_heart") == 8 && pair(lae, "drops", "void_stalker") == 24 && pair(lae, "drops", "void_jelly") == 16 && lae.num("ore") == 12,
                    "laevateinn mats ×2");
        }
        // 중반 1만 대 · 초반은 제작 실버 2배만
        Obj frost = craft("frost", 30);
        check(frost != null && frost.num("emerald") == 9_600 && pair(frost, "drops", "frost_wolf") == 24, "frost 30 = 9,600");
        Obj flame = craft("flame", 40);
        check(flame != null && flame.num("emerald") == 58_900, "flame 40 = 58,900");
        Obj scorpion = craft("scorpion", 10);
        check(scorpion != null && scorpion.num("emerald") == 64 && pair(scorpion, "drops", "sand_scorpion") == 20, "scorpion 10 = 32 × 2 · mats ×2");
        // 예전 제작법도
        for (Obj r : Crafting.RECIPES) {
            double base = r.numOr("emeraldBase", -1);
            check(base > 0 && r.num("emerald") == SilverScale.round(base * SilverScale.of(r.num("level")) * 2), "old recipe " + r.strOr("type", "?") + " " + r.strOr("grade", "?"));
        }

        // 몬스터 실버 · 전리품 파는 값 (몬스터 레벨)
        Obj mons = Rules.get().obj("MONSTERS");
        Obj stalker = mons.obj("void_stalker");
        List<Double> em = stalker.numbersOrNull("emerald");
        check(em != null && em.get(1) == SilverScale.round(4 * SilverScale.of(48)) && em.get(2) == SilverScale.round(7 * SilverScale.of(48)), "void stalker silver " + em);
        List<Double> early = mons.obj("sand_scorpion").numbersOrNull("emerald");
        check(early != null && early.get(1) == 1 && early.get(2) == 2, "early monster silver unchanged " + early);
        Obj drops = Rules.get().obj("MONSTER_DROPS");
        check(drops.obj("frost_giant").num("price") == SilverScale.round(5 * SilverScale.of(39)) && drops.obj("boar").num("price") == 1, "loot price (서리 거인 5 × 배율)");

        // 보스 실버 (보스 레벨)
        List<Double> hel = Rules.get().obj("BOSSES").obj("hel").obj("loot").numbersOrNull("emerald");
        check(hel != null && hel.get(0) == SilverScale.round(64 * SilverScale.of(58)) && hel.get(1) == SilverScale.round(80 * SilverScale.of(58)), "hel silver " + hel);
        List<Double> king = Rules.get().obj("BOSSES").obj("scarecrow_king").obj("loot").numbersOrNull("emerald");
        check(king != null && king.get(0) == 8 && king.get(1) == 12, "scarecrow king silver unchanged");

        // 상점 (그 레벨 칸)
        Obj bp = Rules.get().obj("SHOP").obj("basePrice");
        check(bp.num("20") == 16 && bp.num("30") == 1_200 && bp.num("60") == SilverScale.round(48 * 1100), "shop base price");

        // 장신구 (등급의 착용 레벨 · 실버 × 2 · 재료 × 2 · 골드 그대로)
        Obj cost = Rules.get().obj("ARTIFACTS").obj("cost");
        check(cost.obj("common").num("silver") == 40 && cost.obj("noble").num("silver") == 8_000, "artifact silver");
        check(cost.obj("noble").obj("items").num("rpg:loot_grendel") == 20 && cost.obj("hero").num("gold") == 3
                && cost.obj("transcend").obj("items").num("rpg:laevateinn_shard") == 4, "artifact mats ×2 · gold same");

        System.out.println("SilverScaleTest: " + ok + " ok, " + BAD.size() + " bad");
        for (String s : BAD) System.out.println("  BAD " + s);
        if (!BAD.isEmpty()) System.exit(1);
    }
}
