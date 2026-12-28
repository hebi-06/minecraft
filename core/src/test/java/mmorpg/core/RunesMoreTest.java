package mmorpg.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 0.12.6 시험 (JUnit 없이 main — check-core.sh): 사신 계열 룬 (피의 초승달 — 0.12.6 에는 낫 전용, 0.27.0 부터 아무 무기나) · 성기사 룬 적용 스탯 (체력 + 힘 × 0.5) (자바 전용 덧붙임).
 * <ul>
 * <li>계열 17개 (중력 다음 사신), 룬 아이템 85 · 사신 다섯 등급 (이름 · 함수 · 배율 합 4 · 7 · 12 · 20 · 32 — 출혈 포함), 뽑기에 같은 확률</li>
 * <li>무기 조건 없음 (0.27.0 사용자 "사신의 룬 조건인 낫을 없애고"): weaponOnly 없음 · usableWith (낫 · 칼 · 맨손 모두), 설명 줄에 "낫 전용" 없음 (출혈 · 흡혈 · 낙인 · 달 추락)</li>
 * <li>적용 스탯: 사신 = 민첩 + 마력 × 0.5, 성기사 = 체력 + 힘 × 0.5</li>
 * <li>적월 강림 돌파 (3돌: 범위 · 칼날 · 출혈, 6돌: 추락 위력 · 범위 · 칼날 · 흡혈)</li>
 * </ul>
 * 하나라도 틀리면 종료 코드 1.
 */
public final class RunesMoreTest {
    private RunesMoreTest() {}

    private static final List<String> BAD = new ArrayList<>();
    private static int ok;

    private static void check(boolean cond, String what) {
        if (cond) ok++;
        else BAD.add(what);
    }

    private static void near(double a, double b, String what) {
        check(Math.abs(a - b) < 1e-9, what + " (" + a + " vs " + b + ")");
    }

    private static Map<String, Double> stats(double str, double dex, double intl, double vit) {
        Map<String, Double> s = new HashMap<>();
        s.put("str", str);
        s.put("dex", dex);
        s.put("int", intl);
        s.put("vit", vit);
        s.put("lvmax", 40.0);
        return s;
    }

    private static String plain(List<String> lines) {
        return String.join("\n", lines).replaceAll("§.", "");
    }

    public static void main(String[] argv) {
        check(Rules.hasMore(), "overlay present");
        // 2026-11-17 룬 재개발: 데이터 순서 = 새 룬 30 (등급 순), 옛 계열 스물셋 (2026-11-14 숨긴 열넷 + 남겨 쓰던 아홉) 은 모두 숨김 — 정의 · 아이템은 남김 (접속 때 새 룬으로)
        // 2026-12-03 새 룬 19 의 1묶음 번개 다섯 (스파크 체인 · 라이트닝 스트라이크 · 스태틱 케이지 · 썬더 클리브 · 스톰 클라우드) → 45 · 2묶음 물 넷 → 49
        check(Runes.DATA_ORDER.size() == 59 && Runes.DATA_ORDER.stream().allMatch(Runes::isSet), "family order (data) = 59 set runes (2026-12-03 번개 다섯 · 물 넷 · 쏘고 던지는 다섯 · 힘 · 체력 · 지원 다섯) " + Runes.DATA_ORDER);
        check(Runes.HIDDEN.size() == 23 && Runes.HIDDEN.containsAll(List.of("str", "dex", "vit", "int", "axe", "bow", "assassin", "blade", "spirit", "holy", "storm",
                "spellblade", "element", "gravity", "reaper", "tide", "golem", "monk", "hunter", "volcano", "gladiator", "body", "strike")), "hidden families " + Runes.HIDDEN);
        check(Runes.FAMILY_ORDER.equals(Runes.DATA_ORDER), "draw families = set runes " + Runes.FAMILY_ORDER);
        for (String f : Runes.HIDDEN) check(Runes.hidden(f) && Runes.parseRune(Runes.runeId(f, "hero")) != null && Runes.ALL_FAMILIES.contains(f)
                && !Runes.ACTIVE_FAMILIES.contains(f), f + " hidden but kept (data · item)");

        // 사신 다섯 등급
        String[] fns = {"bloodCrescent", "bloodHarvest", "bloodWhirl", "bloodBrand", "crimsonMoon"};
        String[] names = {"피의 초승달", "핏빛 수확", "피의 회오리", "피의 낙인", "적월 강림"};
        double[] totals = {4, 7, 12, 20, 32};
        for (int i = 0; i < 5; i++) {
            String g = Runes.GRADE_ORDER.get(i);
            Runes.Rune r = Runes.parseRune(Runes.runeId("reaper", g));
            check(r != null, "reaper " + g);
            if (r == null) continue;
            check(r.famName().equals("사신") && r.stat().equals("dex"), "family " + r.famName());
            check(r.def().str("fn").equals(fns[i]) && r.def().str("name").equals(names[i]), "def " + g + " " + r.def().str("fn"));
            near(Runes.runeTotalMult(r.def()), totals[i], "total " + g);
            // 같은 등급 다른 피해 룬과 같은 배율 합 (힘 계열)
            double strTotal = Runes.runeTotalMult(Runes.parseRune(Runes.runeId("str", g)).def());
            check(Math.abs(Runes.runeTotalMult(r.def()) - strTotal) < 0.1, "same total as str " + g + " (" + strTotal + ")");
            List<String> lore = Runes.runeLore(r, false);
            String text = plain(lore);
            check(!text.contains("전용"), "lore: no weapon-only line (0.27.0) " + g);
            check(!text.contains("중독"), "no poison wording " + g);
            if (r.def().truthy("dot")) check(text.contains("출혈 위력×" + r.def().text("dot")), "lore bleed " + g + ": " + text);
            if (r.def().truthy("healMax")) check(text.contains("흡혈"), "lore lifesteal " + g);
            for (String l : lore) check(Js.utf8Length(l) <= 60, "lore line short " + g + ": " + l);
        }
        String moon = plain(Runes.runeLore(Runes.parseRune("rpg:rune_reaper_transcend"), false));
        check(moon.contains("달 추락 위력×14") && moon.contains("6번"), "crimson moon lore " + moon);
        check(plain(Runes.runeLore(Runes.parseRune("rpg:rune_reaper_hero"), false)).contains("낙인 5명"), "brand lore");
        // 독 표창은 그대로 중독, 다른 계열은 무기 전용이 아님
        Runes.Rune stars = Runes.parseRune("rpg:rune_assassin_rare");
        check(plain(Runes.runeLore(stars, false)).contains("중독") && !plain(Runes.runeLore(stars, false)).contains("전용"), "poison stars lore unchanged");

        // 0.27.0: 사신 룬의 낫 조건을 뺌 (사용자 "사신의 룬 조건인 낫을 없애고") — 무기 전용 계열이 없음
        Runes.Rune reaper = Runes.parseRune("rpg:rune_reaper_common");
        Runes.Rune str = Runes.parseRune("rpg:rune_str_common");
        check(Runes.weaponOnly("reaper") == null && Runes.weaponOnly("str") == null, "weaponOnly: none");
        check(Runes.usableWith(reaper, "scythe") && Runes.usableWith(reaper, "sword") && Runes.usableWith(reaper, null), "reaper with any weapon");
        check(Runes.usableWith(str, null) && Runes.usableWith(str, "scythe"), "other families: any weapon");
        for (String fam : Runes.ALL_FAMILIES) check(Runes.weaponOnly(fam) == null, fam + " no weapon-only");
        check(Runes.weaponName("scythe").equals("낫"), "weapon name");

        // 적용 스탯
        Map<String, Double> s = stats(60, 100, 40, 100);
        near(Runes.runeStat(s, "reaper").value(), 100 + 40 * 0.5, "reaper applied = dex + int × 0.5");
        near(Runes.runeStat(s, "holy").value(), 100 + 60 * 0.5, "holy applied = vit + str × 0.5");
        Map<String, Double> vitOnly = stats(0, 0, 0, 100);
        near(Runes.runeStat(vitOnly, "holy").value(), 100, "holy with vit only");
        Obj holy = Rules.get().obj("RUNE_FAMILIES").obj("holy");
        check(holy.obj("coef").keys().size() == 2 && holy.obj("coef").num("str") == 0.5 && holy.str("stat").equals("vit"), "holy coef");
        check(plain(Runes.runeLore(Runes.parseRune("rpg:rune_holy_common"), false)).contains("체력 1.0 + 힘 0.5"), "holy lore coef");

        // 뽑기 (2026-11-17 룬 재개발): 등급 → 그 등급의 룬 여섯 중 같은 확률 — 샐러맨더 자리
        List<String> draw = Runes.familiesOf("common");
        check(draw.size() == 11 && draw.contains("salamander") && draw.contains("crosscut") && draw.contains("lifebolt") && draw.contains("sparkchain") && draw.contains("tidelash")
                && draw.contains("piercingarrow") && !draw.contains("spirit"), "common pool 11 " + draw);
        int at = draw.indexOf("salamander");
        double[] seq = {0.0, (at + 0.5) / draw.size()};
        int[] k = {0};
        Runes.Roll roll = Runes.rollRune(() -> seq[k[0]++], false);
        check(roll.family().equals("salamander") && roll.grade().equals("common"), "roll salamander " + roll);
        check(Runes.parseRune(Runes.runeId(roll.family(), roll.grade())) != null, "rolled rune exists");
        // 2026-12-03 등급마다 룬 수가 다름 (일반 9 · 희귀 9 · 고귀 10 · 영웅 9 · 초월 8) → "등급 안의 룬 중 하나"
        check(String.valueOf(Rules.get().obj("RUNE").list("ticketLore")).contains("등급 안의 룬 중 하나"), "ticket lore any rune in grade");
        check(Runes.drawCount() == 59, "draw count 59 " + Runes.drawCount());
        check(Rules.get().obj("RUNE").obj("color").has("reaper"), "reaper color");

        // 적월 강림 돌파 (2026-12-28 돌파 다양화: 예전 범위 · 타수 · 마무리 강화는 피해 성장 grow 로 — 3돌 출혈 · 6돌 흡혈은 그대로, 6돌 각성 「쌍월」 20%)
        Runes.Rune cm = Runes.parseRune("rpg:rune_reaper_transcend");
        check(RuneBreak.tiered(cm) && RuneBreak.awakened(cm), "crimson moon tiered");
        Obj d3 = RuneBreak.def(cm, 3);
        near(d3.num("radius"), 7, "3: radius as before");
        near(d3.num("hits"), 6, "3: hits as before");
        near(d3.num("dot"), 1, "3: bleed");
        near(d3.num("dots"), 4, "3: bleed count");
        near(RuneBreak.total(cm, 3), 39, "3: total 39");
        Obj d6 = RuneBreak.def(cm, 6);
        near(d6.num("heal"), 0.08 * RuneBreak.coef(6), "6: lifesteal × coef");
        near(RuneBreak.total(cm, 6), 50, "6: total 50");
        near(Runes.runeTotalMult(d6), 50 * 0.8, "6: main 80% (쌍월 20%)");
        check(cm.def().numOrNull("dot") == null, "no bleed at 0");

        // 0.25.0 두 스탯 계열 여섯 (사용자: "룬에 마력+체력, 체력+힘, 민첩+힘 등 다양한 스탯 연계" → 조합마다 새 계열 · 보조 × 0.5)
        String[][] pairs = {{"tide", "int", "vit", "해류"}, {"golem", "vit", "int", "골렘"}, {"monk", "dex", "str", "무투"}, {"hunter", "dex", "vit", "사냥꾼"},
            {"volcano", "str", "int", "화산"}, {"gladiator", "vit", "dex", "투사"}};
        check(Runes.PAIR_FAMILIES.size() == 6, "pair families six (숨김) " + Runes.PAIR_FAMILIES);
        java.util.Set<String> fnsSeen = new java.util.HashSet<>();
        java.util.Set<String> pairSet = new java.util.HashSet<>();
        for (String[] p : pairs) {
            String fam = p[0];
            Obj f = Rules.get().obj("RUNE_FAMILIES").obj(fam);
            check(f.str("stat").equals(p[1]) && f.str("name").equals(p[3]) && f.obj("coef").keys().size() == 2 && f.obj("coef").num(p[1]) == 1
                    && f.obj("coef").num(p[2]) == 0.5 && !f.truthy("weapon") && !f.truthy("limited"), fam + " family " + f);
            check(Rules.get().obj("RUNE").obj("color").has(fam), fam + " color");
            check(Runes.weaponOnly(fam) == null && !Runes.limited(fam), fam + " any weapon · not limited");
            pairSet.add(p[1] + "+" + p[2]);
            // 적용 스탯 = 주 + 보조 × 0.5 (보조만 찍으면 다른 스탯 0.85 가 큼)
            Map<String, Double> s2 = stats(0, 0, 0, 0);
            s2.put(p[1], 100.0);
            s2.put(p[2], 60.0);
            near(Runes.runeStat(s2, fam).value(), 100 + 60 * 0.5, fam + " applied = main + sub × 0.5");
            Map<String, Double> subOnly = stats(0, 0, 0, 0);
            subOnly.put(p[2], 100.0);
            near(Runes.runeStat(subOnly, fam).value(), 85, fam + " sub only → off stat 0.85");
            for (int i = 0; i < 5; i++) {
                String g = Runes.GRADE_ORDER.get(i);
                Runes.Rune r = Runes.parseRune(Runes.runeId(fam, g));
                check(r != null, fam + " " + g);
                if (r == null) continue;
                check(r.famName().equals(p[3]) && r.stat().equals(p[1]), fam + " " + g + " family name");
                near(Runes.runeTotalMult(r.def()), totals[i], fam + " " + g + " total");
                String fn = r.def().str("fn");
                check(fnsSeen.add(fn), "unique fn " + fn);
                check(r.cd() == Rules.get().obj("RUNE_GRADES").obj(g).num("cd"), fam + " " + g + " cooldown");
                List<String> flow = Runes.flowLines(r.def());
                check(!flow.isEmpty(), fam + " " + g + " flow");
                for (String l : flow) check(!l.contains("{") && !l.contains("?") && l.length() <= 34, fam + " " + g + " flow line: " + l);
                String text = plain(Runes.runeLore(r, false));
                check(text.contains(p[3] + " 룬") && text.contains(flow.get(0)) && text.contains(Runes.coefText(fam)), fam + " " + g + " lore: " + text);
                if (r.def().truthy("dot")) check(text.contains(Runes.dotName(fam, r.def()) + " 위력×"), fam + " " + g + " dot lore");
            }
            Runes.Rune ult = Runes.parseRune(Runes.runeId(fam, "transcend"));
            check(RuneBreak.tiered(ult), fam + " transcend tiered");
            double t3 = RuneBreak.total(ult, 3);
            double t6 = RuneBreak.total(ult, 6);
            check(t3 >= 38 && t3 <= 39.5 && Math.abs(t6 - 50) < 1e-9, fam + " transcend totals 3 · 6 = " + t3 + " · " + t6);
            // 2026-12-28 돌파 다양화: 범위는 그대로 (예전에는 6돌에 범위가 커졌음 — 각성 모듈이 모양을 바꿈)
            near(RuneBreak.def(ult, 6).num("radius"), ult.def().num("radius"), fam + " 6 radius as before");
            check(!RuneBreak.awakenTiers(ult).get(1).mods().isEmpty(), fam + " 6 awakening module");
        }
        check(pairSet.equals(java.util.Set.of("int+vit", "vit+int", "dex+str", "dex+vit", "str+int", "vit+dex")), "six missing pairs " + pairSet);
        check(Runes.dotName("volcano", Runes.parseRune("rpg:rune_volcano_common").def()).equals("화상") && Runes.dotName("reaper", cm.def()).equals("출혈")
                && Runes.dotName("assassin", stars.def()).equals("중독"), "dot names");
        Obj ge3 = RuneBreak.def(Runes.parseRune("rpg:rune_volcano_transcend"), 3);
        near(ge3.num("dot"), 1, "grand eruption 3: burn after the blast");
        near(RuneBreak.total(Runes.parseRune("rpg:rune_volcano_transcend"), 3), 39, "grand eruption 3 total 39");

        System.out.println("RunesMoreTest: " + ok + " ok, " + BAD.size() + " bad");
        for (String b : BAD) System.out.println("  BAD " + b);
        if (!BAD.isEmpty()) System.exit(1);
    }
}
