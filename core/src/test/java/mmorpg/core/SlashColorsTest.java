package mmorpg.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 2027-01-01 평타 색 = 든 무기의 색 (SlashColors — rules_more SLASH_COLOR, JUnit 없이 main — check-core.sh):
 * <ul>
 * <li>표: 무기 컨셉 모두에 색이 있음 (다른 이름은 없음) · 레바테인 · 미스틸테인은 컨셉의 참격 색과 같음</li>
 * <li>몸통 = 무기 색 · 날 끝 = 그보다 밝고 몸통과 구별됨 · 모양 (폭 · 길이 · 삶) 은 무기 종류 그대로 · 예전 조합 무기는 무기 종류의 색</li>
 * <li>평타 강화 모습이 몸통을 바꿔도 날 끝은 무기의 색이고 몸통에 묻히지 않음</li>
 * <li>무기 스킨: 스킨의 목록 색 · 예전 등급 디자인 스킨은 그림의 색 (쇠 · 푸른 강철 · 황금 · 그람 …)</li>
 * </ul>
 * 하나라도 틀리면 종료 코드 1.
 */
public final class SlashColorsTest {
    private SlashColorsTest() {}

    private static final List<String> BAD = new ArrayList<>();
    private static int ok;

    private static void check(boolean cond, String what) {
        if (cond) ok++;
        else BAD.add(what);
    }

    public static void main(String[] args) {
        firstAsked();
        table();
        looks();
        styles();
        skins();
        System.out.println("SlashColorsTest: " + ok + " ok, " + BAD.size() + " bad");
        for (String b : BAD) System.out.println("  FAIL " + b);
        if (!BAD.isEmpty()) System.exit(1);
    }

    private static double dist(double[] a, double[] b) {
        return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }

    private static double max(double[] c) {
        return Math.max(c[0], Math.max(c[1], c[2]));
    }

    private static double min(double[] c) {
        return Math.min(c[0], Math.min(c[1], c[2]));
    }

    /** 아무 무기 색도 묻지 않은 채 스킨의 색부터 물어도 됨 (맨 먼저 부름 — 스킨의 색을 셈하다가 같은 표에 무기 색을 적어 "Recursive update" 로 평타가 터졌음) */
    static void firstAsked() {
        for (String type : Weapons.allTypes()) {
            for (String g : new String[] {"common", "rare", "noble"}) {
                try {
                    check(SlashColors.skin("classic_" + type + "_" + g, null) != null, "classic " + type + " " + g + " asked first");
                } catch (IllegalStateException e) {
                    check(false, "classic " + type + " " + g + " asked first: " + e.getMessage());
                }
            }
        }
    }

    static void table() {
        check(SlashColors.enabled(), "enabled");
        check(SlashColors.weapons().equals(new java.util.HashSet<>(WeaponConcepts.keys())), "every weapon concept has a color " + SlashColors.weapons());
        check(SlashColors.weapon(null) == null && SlashColors.weapon("nope") == null, "unknown → none");
        for (String c : WeaponConcepts.keys()) {
            SlashColors.Paint p = SlashColors.weapon(c);
            check(p != null && max(p.edge()) > 0.95, c + " edge is bright");
            if (p == null) continue;
            check(max(p.core()) > 0.9 && min(p.core()) > min(p.glow()), c + " blade edge is lighter than the body " + Arrays.toString(p.core()));
            // 제 참격 색이 있는 컨셉 (레바테인 · 미스틸테인): 두 표가 같은 색
            Obj own = WeaponConcepts.slash(c);
            if (own != null) check(dist(p.glow(), new double[] {num(own, 0), num(own, 1), num(own, 2)}) < 1e-9, c + " same color as the concept's own slash");
        }
    }

    private static double num(Obj o, int i) {
        return ((Number) o.list("glow").get(i)).doubleValue();
    }

    /** 평타 강화 모습 (몸통만 그 색): 어느 모습 · 어느 무기든 날 끝이 몸통과 떨어짐 (흰빛 모습 명경지수는 무기 색 그대로가 가장 멂) */
    static void looks() {
        for (String look : SwingLooks.keys()) {
            double[] body = SwingLooks.of(look).glow();
            if (body == null) continue; // 거대화: 범위만 (색은 든 무기의 것)
            for (String c : WeaponConcepts.keys()) {
                double[] e = SlashColors.edgeOn(body, SlashColors.weapon(c));
                check(dist(body, e) >= (look.equals("swordsman_mirror") ? 0.03 : 0.34) && max(e) >= 0.9, look + " " + c + " edge on the look's body " + dist(body, e));
                check(e == SlashColors.weapon(c).edge() || dist(body, SlashColors.weapon(c).edge()) < 0.34, look + " " + c + " edge = the weapon's color");
            }
        }
        check(SlashColors.edgeOn(new double[] {1, 0, 0}, null) == null, "no weapon color → none");
        double[] gold = {1, 0.76, 0.24};
        double[] e = SlashColors.edgeOn(gold, SlashColors.weapon("gold"));
        check(e != SlashColors.weapon("gold").edge() && e[2] > SlashColors.weapon("gold").edge()[2], "near color → whiter edge");
        check(SlashColors.edgeOn(gold, SlashColors.weapon("bluesteel")) == SlashColors.weapon("bluesteel").edge(), "far color → edge as it is");
        // 금빛 몸통 + 레바테인: 주황 날 끝은 묻히므로 레바테인의 본색 (붉은 날)
        check(SlashColors.edgeOn(gold, SlashColors.weapon("laevateinn")) == SlashColors.weapon("laevateinn").glow(), "near edge, other hue → the weapon's own color");
    }

    static void styles() {
        for (String c : WeaponConcepts.keys()) {
            WeaponConcepts.Concept k = WeaponConcepts.get(c);
            SlashColors.Paint p = SlashColors.weapon(c);
            for (String type : WeaponConcepts.types(k)) {
                Weapon w = Weapons.conceptWeapon(type, c, k.maxLevel());
                Obj base = Weapons.slashStyle(w.look() != null ? w.look() : type);
                Obj st = SlashColors.style(w);
                if (base == null) {
                    check(st == null, w.id() + " no melee style (bow · wand)");
                    continue;
                }
                boolean shape = true;
                for (String key : base.keys()) if (!Set.of("glow", "core").contains(key)) shape &= Objects.equals(base.get(key), st.get(key));
                check(shape, w.id() + " keeps its shape");
                check(st.list("glow").equals(List.of(p.glow()[0], p.glow()[1], p.glow()[2])) && st.list("core").equals(List.of(p.core()[0], p.core()[1], p.core()[2])),
                        w.id() + " colors");
                check(SlashColors.style(w) == st, w.id() + " cached");
            }
        }
        // 예전 조합 무기 (컨셉 없음): 무기 종류의 모양 · 색 그대로
        check(SlashColors.style(Weapons.weaponFrom("sword", 20, "rare")) == Weapons.slashStyle("sword"), "legacy sword style");
    }

    static void skins() {
        double[] pink = {1, 0.62, 0.78};
        SlashColors.Paint sakura = SlashColors.skin("sakura_sword", pink);
        check(sakura != null && Arrays.equals(sakura.glow(), pink) && max(sakura.edge()) > 0.95, "skin color");
        Weapon w = Weapons.conceptWeapon("sword", "bamboo", 20);
        check(SlashColors.style(w, sakura).list("glow").equals(List.of(1.0, 0.62, 0.78)) && !SlashColors.style(w, sakura).equals(SlashColors.style(w)),
                "skin style on a bamboo sword");
        for (String type : Weapons.allTypes()) {
            for (String[] g : new String[][] {{"common", "iron"}, {"rare", "bluesteel"}, {"noble", "gold"}}) {
                SlashColors.Paint p = SlashColors.skin("classic_" + type + "_" + g[0], new double[] {0.1, 0.1, 0.1});
                check(p != null && p.glow() == SlashColors.weapon(g[1]).glow() && p.core() == SlashColors.weapon(g[1]).core(), "classic " + type + " " + g[0]);
            }
            for (String g : new String[] {"hero", "transcend"}) {
                if (Weapons.weaponFrom(type, 40, g) == null) continue;
                SlashColors.Paint p = SlashColors.skin("classic_" + type + "_" + g, new double[] {0.1, 0.1, 0.1});
                Obj st = Weapons.slashStyle(Weapons.weaponFrom(type, 40, g).look());
                check(p != null && st != null && Math.abs(p.glow()[0] - ((Number) st.list("glow").get(0)).doubleValue()) < 1e-9 && max(p.edge()) > 0.95,
                        "classic " + type + " " + g + " = the design's color");
            }
        }
        check(SlashColors.skin(null, pink) == null, "no skin");
    }
}
