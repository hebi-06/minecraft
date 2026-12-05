package mmorpg.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 2026-12-05 스탯 역할 시험 (rules_more STAT_ROLES — core StatRoles): 무기 치명 확률 0 · 민첩 치명 곡선 · 물리 (힘) · 마법 (마력 — 치명 없음 · × magicMult) ·
 * 요구 체력 몫 · 단검 · 활 · 낫 요구 ½ + ½ · 글자.
 */
public final class StatRolesTest {
    private static int ok = 0;
    private static final List<String> BAD = new ArrayList<>();

    private static void check(boolean c, String what) {
        if (c) ok++;
        else BAD.add(what);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-9;
    }

    private static Map<String, Double> stats(double str, double dex, double in, double vit) {
        Map<String, Double> s = new HashMap<>();
        s.put("str", str);
        s.put("dex", dex);
        s.put("int", in);
        s.put("vit", vit);
        s.put("lvmax", 40.0);
        return s;
    }

    public static void main(String[] args) {
        check(StatRoles.enabled(), "STAT_ROLES present (Java rules)");
        // 민첩 치명: 55 × 민첩 ÷ (민첩 + 30) — 처음에 빨리 참
        check(near(StatRoles.critOfDex(0), 0) && near(StatRoles.critOfDex(30), 0.275) && near(StatRoles.critOfDex(-5), 0), "dex crit 0 · 30 → 27.5%");
        check(Math.abs(StatRoles.critOfDex(35) - 0.2962) < 1e-3 && Math.abs(StatRoles.critOfDex(125) - 0.4435) < 1e-3 && StatRoles.critOfDex(10000) < 0.55,
                "dex crit 35 · 125 · cap");
        check(StatRoles.critOfDex(10) - StatRoles.critOfDex(0) > StatRoles.critOfDex(110) - StatRoles.critOfDex(100) * 1, "early points worth more");

        // 무기: 치명 확률 0 (배율 그대로) · 마법 무기 셋
        for (String t : Weapons.allTypes()) {
            for (Grade g : Rules.get().grades()) {
                for (double lv : new double[] {0, 10, 20, 30, 40}) {
                    Weapon w = Weapons.weaponFrom(t, lv, g.id());
                    if (w == null) continue;
                    check(w.critChance() == 0, t + " " + g.id() + " " + lv + " crit 0");
                    check(w.critMult() >= 1.5, t + " " + g.id() + " " + lv + " crit mult kept " + w.critMult());
                }
            }
            check(StatRoles.isMagicType(t) == List.of("wand", "scepter", "greatsword").contains(t), t + " magic weapon");
        }
        Weapon sword = Weapons.weaponFrom("sword", 40, "transcend");
        Weapon dagger = Weapons.weaponFrom("dagger", 40, "transcend");
        Weapon bow = Weapons.weaponFrom("bow", 40, "transcend");
        Weapon wand = Weapons.weaponFrom("wand", 40, "transcend");
        Weapon shield = Weapons.weaponFrom("shield", 40, "transcend");
        Weapon axe = Weapons.weaponFrom("axe", 40, "transcend");
        Weapon scepter = Weapons.weaponFrom("scepter", 40, "transcend");
        check(near(sword.critMult(), 1.7) && near(dagger.critMult(), 2.5) && near(bow.critMult(), 2.5), "crit mults 1.7 · 2.5 · 2.5");

        // 요구: 단검 · 활 · 낫 = 민첩 ½ + 힘 ½ (모든 레벨), 나머지 그대로
        for (String t : List.of("dagger", "bow", "scythe")) {
            for (double lv : new double[] {10, 20, 30, 40}) {
                for (Grade g : Rules.get().grades()) {
                    Weapon w = Weapons.weaponFrom(t, lv, g.id());
                    if (w == null) continue;
                    check(w.reqs().size() == 2 && w.reqs().get(0).stat().equals("dex") && w.reqs().get(1).stat().equals("str")
                            && Math.abs(w.reqs().get(0).value() - w.reqs().get(1).value()) <= 1, t + " " + lv + " " + g.id() + " reqs ½ + ½ " + w.reqs());
                }
            }
        }
        check(dagger.reqs().get(0).value() == 55 && dagger.reqs().get(1).value() == 55, "40 transcend dagger dex 55 + str 55 " + dagger.reqs());
        check(sword.reqs().size() == 1 && sword.reqs().get(0).value() == 110 && shield.reqs().get(0).stat().equals("vit") && shield.reqs().get(0).value() == 110,
                "sword · shield reqs unchanged");

        // 평타 스탯 배율: 물리 = 1 + 힘 × 2% (민첩 없음), 마법 = 1 + 마력 × 2%, 요구 체력 몫 × 그 무기의 체력 계수 (0.5%)
        check(near(Combat.statMultiplier(stats(70, 55, 0, 0), dagger), 2.4) && near(Combat.statMultiplier(stats(0, 125, 0, 0), dagger), 1), "dagger = str only");
        check(near(Combat.statMultiplier(stats(0, 0, 125, 0), wand), 3.5) && near(Combat.statMultiplier(stats(125, 0, 0, 0), wand), 1), "wand = int only");
        check(near(Combat.statMultiplier(stats(15, 0, 0, 125), shield), 1 + 15 * 0.02 + 110 * 0.005), "shield = str + vit (up to req 110) × 0.5%");
        check(near(Combat.statMultiplier(stats(89, 0, 0, 36), axe), 1 + 89 * 0.02 + 36 * 0.005), "axe = old strength (str 2% + vit 0.5%)");
        check(near(Combat.statMultiplier(stats(0, 0, 89, 36), scepter), 1 + 89 * 0.02 + 36 * 0.005), "scepter = int 2% + vit 0.5%");

        // 치명 확률: 물리 = add + 민첩, 마법 무기 = 0
        check(near(Combat.critChanceOf(dagger, stats(70, 55, 0, 0), 0.05), 0.05 + StatRoles.critOfDex(55)), "dagger crit = tree + dex");
        check(Combat.critChanceOf(wand, stats(0, 125, 125, 0), 0.5) == 0, "wand never crits");

        // 위력: 물리 직업 = 힘 (+ 든 무기의 요구 체력), 마력 직업 = 마력, 룬 = 계열 스탯이 마력이면 마력 아니면 힘
        Jobs.Job sw = Jobs.job("swordsman"), mg = Jobs.job("mage"), gu = Jobs.job("guardian"), pr = Jobs.job("priest"), as = Jobs.job("assassin");
        check(!StatRoles.isMagicJob(sw) && StatRoles.isMagicJob(mg) && StatRoles.isMagicJob(pr) && StatRoles.isMagicJob(Jobs.job("spellblade")) && !StatRoles.isMagicJob(gu)
                && !StatRoles.isMagicJob(as), "magic jobs = mage · priest · spellblade lines");
        for (Jobs.Job a : Jobs.visibleAdvancedOf("mage")) check(StatRoles.isMagicJob(a), a.id() + " magic (mage line)");
        for (Jobs.Job a : Jobs.visibleAdvancedOf("swordsman")) check(!StatRoles.isMagicJob(a), a.id() + " physical (swordsman line)");
        check(near(Jobs.power(as, stats(70, 55, 0, 0)), 12 * 2.4) && near(Jobs.power(mg, stats(0, 0, 125, 0)), 42), "job power by role");
        check(near(Jobs.power(gu, stats(15, 0, 0, 110), shield), 42) && near(Jobs.power(gu, stats(15, 0, 0, 110)), 12 * 1.3), "guardian: required vit counts with the shield");
        check(near(Jobs.power(pr, stats(0, 0, 89, 36), scepter), 42) && near(Jobs.power(pr, stats(0, 0, 89, 36), sword), 12 * (1 + 89 * 0.02)),
                "priest: required vit counts only with a magic weapon");
        int magicRunes = 0, physRunes = 0;
        for (String fam : Runes.FAMILY_ORDER) {
            if (!Runes.isSet(fam)) continue;
            boolean m = StatRoles.isMagicFamily(fam);
            check(m == "int".equals(Runes.familyStat(fam)), fam + " magic = int family");
            if (m) magicRunes++;
            else physRunes++;
            check(near(Runes.runePower(stats(70, 55, 0, 0), fam), m ? 12 : 12 * 2.4) && near(Runes.runePower(stats(0, 0, 125, 0), fam), m ? 42 : 12), fam + " rune power");
        }
        check(magicRunes >= 10 && physRunes > magicRunes, "rune pools: magic " + magicRunes + " · physical " + physRunes);

        // 글자: 무기 설명 (치명 배율 · 확률은 민첩 / 마법 · 치명타 없음), 요구 체력 줄
        String sl = String.join("\n", Weapons.weaponInfo(sword));
        String wl = String.join("\n", Weapons.weaponInfo(wand));
        String hl = String.join("\n", Weapons.weaponInfo(shield));
        check(sl.contains("치명타 배율") && sl.contains("확률은 민첩") && sl.contains("힘 1당 공격력") && !sl.contains("민첩 1당 공격력"), "sword lore " + sl);
        check(wl.contains("마법 · 치명타 없음") && wl.contains("마력 1당 공격력"), "wand lore " + wl);
        check(hl.contains("체력 1당 공격력") && hl.contains("요구 110까지"), "shield lore " + hl);
        check(StatRoles.statLabel(stats(70, 55, 0, 0), null, false).equals("힘 70") && StatRoles.statLabel(stats(0, 0, 89, 36), scepter, true).equals("마력 125"),
                "stat labels");

        System.out.println("StatRolesTest: " + ok + " ok, " + BAD.size() + " bad");
        for (String b : BAD) System.out.println("  BAD " + b);
        if (!BAD.isEmpty()) System.exit(1);
    }
}
