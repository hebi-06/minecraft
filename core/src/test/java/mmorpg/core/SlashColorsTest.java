package mmorpg.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 2027-01-01 평타 색 (SlashColors — rules_more SLASH_COLOR, JUnit 없이 main — check-core.sh):
 * <ul>
 * <li>표: 2차 직업 모두 · 무기 컨셉 모두에 색이 있음 (다른 이름은 없음) · 1차 직업은 없음</li>
 * <li>2차 전직 전 = 든 무기의 색 (날 끝은 희게 — 레바테인 · 미스틸테인은 컨셉의 core), 2차 직업 = 몸통 직업 색 · 날 끝 무기 색</li>
 * <li>어느 직업이 어느 무기를 들어도 날 끝이 밝고 몸통과 구별됨 · 모양 (폭 · 길이 · 삶) 은 무기 종류 그대로</li>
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
        table();
        mixing();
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

    /** 1차 직업 · 2차 직업 모두 (숨긴 직업도 — 다시 켜도 색이 있게) */
    private static List<Jobs.Job> jobs() {
        List<Jobs.Job> out = new ArrayList<>(Jobs.all());
        out.addAll(Jobs.allAdvanced());
        return out;
    }

    static void table() {
        check(SlashColors.enabled(), "enabled");
        Set<String> want = new java.util.HashSet<>();
        for (Jobs.Job j : jobs()) {
            if (j.advanced()) want.add(j.id());
            else check(SlashColors.job(j.id()) == null, "first job has no color of its own: " + j.id());
        }
        check(want.size() >= 14 && SlashColors.jobs().equals(want), "every second job has a color " + want + " vs " + SlashColors.jobs());
        check(SlashColors.weapons().equals(new java.util.HashSet<>(WeaponConcepts.keys())), "every weapon concept has a color " + SlashColors.weapons());
        check(SlashColors.job(null) == null && SlashColors.job("") == null && SlashColors.glow(null) == null && SlashColors.edge("nope") == null, "unknown → none");
        for (String c : WeaponConcepts.keys()) {
            double[] g = SlashColors.glow(c);
            double[] e = SlashColors.edge(c);
            check(g != null && e != null && max(e) > 0.95, c + " edge is bright " + Arrays.toString(e));
            // 제 참격 색이 있는 컨셉 (레바테인 · 미스틸테인): 두 표가 같은 색
            Obj own = WeaponConcepts.slash(c);
            if (own != null && g != null) check(own.list("glow").equals(List.of(own.list("glow").get(0), own.list("glow").get(1), own.list("glow").get(2)))
                    && dist(g, new double[] {num(own, 0), num(own, 1), num(own, 2)}) < 1e-9, c + " same color as the concept's own slash");
        }
    }

    private static double num(Obj o, int i) {
        return ((Number) o.list("glow").get(i)).doubleValue();
    }

    static void mixing() {
        for (String c : WeaponConcepts.keys()) {
            SlashColors.Tint t = SlashColors.of(c, null);
            check(t != null && !t.job() && Arrays.equals(t.body(), SlashColors.glow(c)) && max(t.core()) > 0.9, c + " before the second job: weapon color");
            for (Jobs.Job j : jobs()) {
                SlashColors.Tint m = SlashColors.of(c, j.id());
                if (!j.advanced()) {
                    check(m != null && !m.job() && Arrays.equals(m.body(), t.body()) && Arrays.equals(m.core(), t.core()), c + " " + j.id() + " first job = weapon color");
                    continue;
                }
                check(m != null && m.job() && Arrays.equals(m.body(), SlashColors.job(j.id())), c + " " + j.id() + " body = job color");
                if (m == null) continue;
                // 날 끝: 무기 색 그대로, 몸통과 가까우면 희게 — 어느 쪽이든 몸통에서 떨어지고 밝음
                check(Arrays.equals(m.core(), SlashColors.edge(c)) || dist(m.body(), SlashColors.edge(c)) < 0.34, c + " " + j.id() + " edge = weapon color");
                check(dist(m.body(), m.core()) >= 0.34 && max(m.core()) >= 0.9, c + " " + j.id() + " edge stands out " + dist(m.body(), m.core()));
            }
        }
        // 색이 없는 무기 (예전 조합): 직업 색이 있으면 직업 색 · 흰 날, 없으면 정하지 않음 (무기 종류의 색)
        SlashColors.Tint legacy = SlashColors.of(null, "bloodknight");
        check(legacy != null && legacy.arm() == null && Arrays.equals(legacy.body(), SlashColors.job("bloodknight")) && max(legacy.core()) > 0.9, "legacy weapon + second job");
        check(SlashColors.of(null, null) == null && SlashColors.of(null, "swordsman") == null, "legacy weapon, no second job → type color");
        // 날 끝이 묻히지 않게: 금빛 직업 + 황금 무기
        double[] gold = SlashColors.job("swordmaster");
        double[] e = SlashColors.edgeOn(gold, SlashColors.weapon("gold"));
        check(!Arrays.equals(e, SlashColors.edge("gold")) && e[2] > SlashColors.edge("gold")[2], "near color → whiter edge");
        check(SlashColors.edgeOn(gold, SlashColors.weapon("bluesteel")) == SlashColors.edge("bluesteel"), "far color → edge as it is");
        // 금빛 소드마스터 + 레바테인: 주황 날 끝은 금빛에 묻히므로 레바테인의 본색 (붉은 날) — 같은 푸른 빛끼리 (프로스트 레이더 + 물결) 는 희게
        check(SlashColors.edgeOn(gold, SlashColors.weapon("laevateinn")) == SlashColors.glow("laevateinn"), "near edge, other hue → the weapon's own color");
        double[] ice = SlashColors.edgeOn(SlashColors.job("frostraider"), SlashColors.weapon("tide"));
        check(!Arrays.equals(ice, SlashColors.glow("tide")) && min(ice) > min(SlashColors.edge("tide")), "same hue → whiter");
        // 평타 강화 모습 (몸통만 그 색): 어느 모습 · 어느 무기든 날 끝이 몸통과 떨어짐 (흰빛 모습 명경지수는 무기 색 그대로가 가장 멂)
        for (String look : SwingLooks.keys()) {
            double[] body = SwingLooks.of(look).glow();
            for (String c : WeaponConcepts.keys()) {
                double d = dist(body, SlashColors.edgeOn(body, SlashColors.weapon(c)));
                check(d >= (look.equals("swordsman_mirror") ? 0.03 : 0.34), look + " " + c + " edge on the look's body " + d);
            }
        }
    }

    static void styles() {
        for (String c : WeaponConcepts.keys()) {
            WeaponConcepts.Concept k = WeaponConcepts.get(c);
            for (String type : WeaponConcepts.types(k)) {
                Weapon w = Weapons.conceptWeapon(type, c, k.maxLevel());
                Obj base = Weapons.slashStyle(w.look() != null ? w.look() : type);
                for (String job : new String[] {null, "swordsman", "swordmaster", "darkknight"}) {
                    Obj st = SlashColors.style(w, job);
                    if (base == null) {
                        check(st == null, w.id() + " no melee style (bow · wand)");
                        continue;
                    }
                    SlashColors.Tint t = SlashColors.of(c, job);
                    boolean shape = true;
                    for (String key : base.keys()) if (!Set.of("glow", "core", "aura").contains(key)) shape &= Objects.equals(base.get(key), st.get(key));
                    check(shape, w.id() + " " + job + " keeps its shape");
                    check(st.list("glow").equals(List.of(t.body()[0], t.body()[1], t.body()[2])) && st.list("core").equals(List.of(t.core()[0], t.core()[1], t.core()[2])),
                            w.id() + " " + job + " colors");
                    check(SlashColors.style(w, job) == st, w.id() + " cached");
                }
            }
        }
        // 예전 조합 무기 (컨셉 없음): 2차 직업 전에는 모양 그대로
        Weapon old = Weapons.weaponFrom("sword", 20, "rare");
        check(SlashColors.style(old, null) == Weapons.slashStyle("sword") && SlashColors.style(old, "bloodknight").list("glow").get(0).equals(SlashColors.job("bloodknight")[0]),
                "legacy sword style");
        check(Jobs.allAdvanced().size() == SlashColors.jobs().size() && Jobs.allAdvanced().stream().allMatch(Jobs.Job::advanced), "second jobs counted");
    }

    static void skins() {
        double[] pink = {1, 0.62, 0.78};
        SlashColors.Paint sakura = SlashColors.skin("sakura_sword", pink);
        check(sakura != null && Arrays.equals(sakura.glow(), pink) && max(sakura.edge()) > 0.95, "skin color");
        SlashColors.Tint t = SlashColors.mix(sakura, "darkknight");
        check(t.job() && Arrays.equals(t.body(), SlashColors.job("darkknight")) && Arrays.equals(t.core(), sakura.edge()), "second job + skin: the edge follows the skin");
        check(Arrays.equals(SlashColors.mix(sakura, null).body(), pink), "first job + skin: the skin's color");
        Weapon w = Weapons.conceptWeapon("sword", "bamboo", 20);
        check(SlashColors.style(w, sakura, null).list("glow").equals(List.of(1.0, 0.62, 0.78)) && !SlashColors.style(w, sakura, null).equals(SlashColors.style(w, null)),
                "skin style on a bamboo sword");
        for (String type : Weapons.allTypes()) {
            for (String[] g : new String[][] {{"common", "iron"}, {"rare", "bluesteel"}, {"noble", "gold"}}) {
                SlashColors.Paint p = SlashColors.skin("classic_" + type + "_" + g[0], new double[] {0.1, 0.1, 0.1});
                check(p != null && Arrays.equals(p.glow(), SlashColors.glow(g[1])) && Arrays.equals(p.edge(), SlashColors.edge(g[1])), "classic " + type + " " + g[0]);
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
