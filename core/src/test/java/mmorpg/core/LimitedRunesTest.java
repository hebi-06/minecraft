package mmorpg.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 0.16.0 시험 (JUnit 없이 main — check-core.sh): 한정 초월 룬 셋 (만상귀일 · 칠성 강림 · 천공의 눈 — 자바 전용 덧붙임).
 * <ul>
 * <li>계열: RUNE_LIMITED_ORDER = endless (0.17.0 무간참역) · terra (0.18.0 대지 가르기) · yggdrasil (0.19.0 세계수의 가호 — 버프)
 *     (2026-11-11 처음 셋 arcana · dipper · skyeye 를 뺌 — 사용자 "삭제하고 다른 컨셉의 룬 추가 예정")
 * · abyss (0.20.0 심연의 낙인 — 적 약화) · glacier (0.24.0 만년빙하 — 얼음 필드), 뽑기 계열 (FAMILY_ORDER 17) 에는 없음, 모든 계열 25 (뒤에 여덟), 초월 하나씩</li>
 * <li>0.24.0 만년빙하: 배율 합 34 · 42 · 53 (얼음 3 × 8 + 붕괴 10 → 3 × 10 + 12 → 3.33 × 12 + 13 — 2026-11-18 6돌 55 → 53), 필드 6 → 7 → 8칸 · 빙결 2 → 2.5 → 3초 (같은 적 3번), 6돌 연출 (빙하의 왕관)</li>
 * <li>0.20.0 심연의 낙인: 피해 없음, 낙인 = brandUp (주는 피해 brandCut) + min(brandPer × 네 스탯의 합, brandCap) × 돌파 계수 (가호와 같은 틀 —
 * 0돌 20% · 3돌 26% · 6돌 32%), 지속 10 → 12 → 14초 · 반지름 6 → 7 → 8칸 · 6돌 사거리 24칸, 6돌 연출 (심연의 문)</li>
 * <li>0.19.0 세계수의 가호: 피해 없음, 가호 = graceUp (받는 피해 graceCut) + min(gracePer × 네 스탯의 합, graceCap), 돌파 계수가 값 넷 모두에
 * (40렙 125포인트 0돌 20% · 3돌 26% · 6돌 32%, 스탯 합 150 에서 최대), 단계는 지속 12 → 14 → 16초 · 반지름 8 → 10 → 12칸, 6돌 연출 (세계수 개화)</li>
 * <li>적용 스탯 = 네 스탯의 합 × 1.0 (스탯을 어떻게 찍어도 같은 위력 — 40렙 125포인트 = 한 스탯만 찍은 자기 계열 룬과 같은 P 42), 알림 글자 "총 스탯 N"</li>
 * <li>배율 합 34 (다른 초월 32 보다 6.25% 위 — 사용자 요청 '5% ~ 12% 더 쎄게'), 재사용 대기 36초, 설명 줄 (한정 룬 · 네 스탯의 합 · 흐름 — 0.20.1 부터 끝에 띄우는
 * 총 피해 · 요약 글자 줄 없음)</li>
 * <li>뽑기: 룬 뽑기권 · 고급 · 스탯 뽑기권에는 나오지 않음, 한정 뽑기의 초월 픽업으로만 (영웅 픽업 · 놓친 결과 · 다른 등급에는 없음)</li>
 * <li>돌파 3 · 6돌 (배율 합 42 · 55 — 0 · 3 · 6돌 모두 처음 설계 (32 · 38 ~ 39.2 · 49.4 ~ 50 — 다른 초월과 같은 줄) 보다 5 ~ 12% 위),
 * 6돌 전용 연출 (finale — 피해 없음: 근원의 프리즘 · 별똥별 비 · 심판의 눈)</li>
 * </ul>
 * 하나라도 틀리면 종료 코드 1.
 */
public final class LimitedRunesTest {
    private LimitedRunesTest() {}

    private static final List<String> BAD = new ArrayList<>();
    private static int ok;

    private static void check(boolean cond, String what) {
        if (cond) ok++;
        else BAD.add(what);
    }

    private static void near(double a, double b, String what) {
        check(Math.abs(a - b) < 1e-9, what + " (" + a + " vs " + b + ")");
    }

    private static Map<String, Double> stats(double str, double dex, double vit, double intl) {
        Map<String, Double> s = new HashMap<>();
        s.put("str", str);
        s.put("dex", dex);
        s.put("vit", vit);
        s.put("int", intl);
        s.put("lvmax", 40.0);
        return s;
    }

    private static String plain(List<String> lines) {
        return String.join("\n", lines).replaceAll("§.", "");
    }

    public static void main(String[] argv) {
        check(Rules.hasMore(), "overlay present");
        List<String> lim = Runes.LIMITED_ORDER;
        check(lim.equals(List.of("endless", "terra", "yggdrasil", "abyss", "glacier", "helheim", "oath", "trick", "freyr")), "limited order " + lim); // 2026-12-28 프레이의 검 // 2026-11-28 헬헤임의 문 · 2026-12-19 선왕의 기록 (6장) · 2026-12-27 속이는 자의 기록 (8장 · 로키 레이드)
        for (String gone : List.of("arcana", "dipper", "skyeye")) {
            check(Runes.parseRune(Runes.runeId(gone, "transcend")) == null && !Runes.ALL_FAMILIES.contains(gone), gone + " removed (2026-11-11)");
        }
        check(Runes.FAMILY_ORDER.size() == 59, "draw families 59 (2026-11-17 새 룬 — 옛 계열 스물셋 숨김 · 2026-11-28 근접 딜 · 지원 다섯씩 · 2026-12-03 번개 다섯 · 물 넷 · 쏘고 던지는 다섯 · 힘 · 체력 · 지원 다섯) "
                + Runes.FAMILY_ORDER.size());
        for (String f : lim) check(!Runes.FAMILY_ORDER.contains(f), f + " not in the draw families");
        check(Runes.ALL_FAMILIES.size() == 91 && Runes.ALL_FAMILIES.subList(82, 91).equals(lim), "all families (2026-11-28 근접 딜 · 지원 다섯씩 · 헬헤임 · 2026-12-03 번개 다섯 · 물 넷 · 쏘고 던지는 다섯 · 힘 · 체력 · 지원 다섯 더함) "
                + Runes.ALL_FAMILIES);
        check(Runes.ACTIVE_FAMILIES.size() == 68 && Runes.ACTIVE_FAMILIES.subList(59, 68).equals(lim), "active families " + Runes.ACTIVE_FAMILIES);
        check(!Runes.limited("int") && Runes.limited("endless"), "limited()");

        // 초월 하나씩 · 이름 · 함수 · 배율 합 34 · 재사용 대기 (36초, 2026-11-11 만년빙하 32초 — 룬의 cd)
        String[] fams = {"endless", "terra", "glacier", "helheim"};
        String[] fns = {"endlessSlash", "earthSplitter", "glacierField", "helheimGate"};
        // 2026-11-17 도감 메모: 만년빙하 → 얼음 여왕의 분노 · 대지 가르기 재사용 36 → 40초 (예산 × 40/36 — scale) · 무간참역 모든 틱 같은 피해 · 재사용 40초 (× 40/36)
        // 2026-11-28 헬헤임의 문 (신급 — 재사용 36초 · 한 번의 예산 × 36/32)
        String[] names = {"무간참역", "대지 가르기", "얼음 여왕의 분노", "헬헤임의 문"};
        String[] famNames = {"무간", "대지", "빙하", "헬헤임"};
        double[] cds = {40, 40, 32, 36};
        for (int i = 0; i < fams.length; i++) {
            for (String g : Runes.GRADE_ORDER) {
                Runes.Rune r = Runes.parseRune(Runes.runeId(fams[i], g));
                check(g.equals("transcend") == (r != null), fams[i] + " " + g + " exists only as transcend");
            }
            Runes.Rune r = Runes.parseRune(Runes.runeId(fams[i], "transcend"));
            if (r == null) continue;
            check(r.def().str("fn").equals(fns[i]) && r.def().str("name").equals(names[i]), fams[i] + " fn/name " + r.def().str("fn"));
            check(r.famName().equals(famNames[i]) && r.stat().equals("int"), fams[i] + " family name / magic stat");
            near(r.cd(), cds[i], fams[i] + " cd");
            near(Runes.runeTotalMult(r.def()), 34, fams[i] + " total ×34");
            check(Rules.get().obj("RUNE").obj("color").has(fams[i]), fams[i] + " color");
            String lore = plain(Runes.runeLore(r, false));
            check(lore.contains("한정 룬") && lore.contains("한정 뽑기의 초월 픽업으로만"), fams[i] + " lore limited: " + lore);
            check(lore.contains("네 스탯의 합 × 1.0") && lore.contains("어떻게 찍어도 같음"), fams[i] + " lore sum");
            check(!lore.contains("총 피해") && lore.contains("위력×34"), fams[i] + " lore: ×34, no total-text line (0.20.1): " + lore);
            check(!lore.contains("다른 스탯 0.85"), fams[i] + " no off-stat line");
        }
        check(plain(Runes.runeLore(Runes.parseRune("rpg:rune_endless_transcend"), false)).contains("(3.09×11)"), "endless parts 3.09 × 11 (모든 틱 같은 피해)");
        check(Runes.evenFinish(Runes.parseRune("rpg:rune_endless_transcend").def()) && !Runes.evenFinish(Runes.parseRune("rpg:rune_terra_transcend").def()), "endless even finish");
        check(plain(Runes.runeLore(Runes.parseRune("rpg:rune_terra_transcend"), false)).contains("(3×6 + 16)"), "terra parts 3×6 + 16");
        check(plain(Runes.runeLore(Runes.parseRune("rpg:rune_glacier_transcend"), false)).contains("(3×8 + 10)"), "glacier parts 3×8 + 10");
        check(Runes.parseRune("rpg:rune_endless_hero") == null && Runes.parseRune("rpg:rune_nope_transcend") == null, "no other ids");
        check(plain(Runes.runeLore(Runes.parseRune("rpg:rune_glacier_transcend"), false)).contains("재사용 32초"), "glacier lore cooldown 32");

        // 적용 스탯 = 네 스탯의 합 (40렙 125포인트면 어떻게 찍어도 P 42 = 한 스탯만 찍은 자기 룬)
        for (double[] st : new double[][] {{125, 0, 0, 0}, {0, 0, 0, 125}, {42, 42, 41, 0}, {10, 5, 20, 90}, {31, 31, 31, 32}}) {
            Map<String, Double> s = stats(st[0], st[1], st[2], st[3]);
            for (String f : fams) {
                Runes.Applied a = Runes.runeStat(s, f);
                near(a.value(), 125, f + " applied " + java.util.Arrays.toString(st));
                near(Runes.runePower(s, f), 12 * (1 + 125 * 0.02) * LevelScale.of(40), f + " P " + java.util.Arrays.toString(st)); // 2026-12-05 스탯 역할 2판: 레벨 비례 (40렙 = 42) · 2026-12-24 × 레벨 계수
                check(!a.off(), f + " never the off-stat");
                check(Runes.runeStatLabel(a).equals("총 스탯 125"), f + " label " + Runes.runeStatLabel(a));
            }
        }
        near(Runes.runePower(stats(0, 0, 0, 125), "int"), 42 * LevelScale.of(40), "pure mage meteor P 42 (same)");
        near(Runes.runePower(stats(42, 42, 41, 0), "int"), (StatRoles.runeLevel() ? 42 : 12 * (1 + 42 * 0.85 * 0.02)) * LevelScale.of(40), "balanced build meteor P (스탯 역할 2판: 레벨 비례 42)");
        near(Runes.runeStat(stats(150, 150, 150, 150), "endless").value(), 600, "600 = all four");
        check(Runes.runeStatLabel(Runes.runeStat(stats(10, 5, 20, 90), "int")).equals("마력 90 × 1"), "other labels unchanged " + Runes.runeStatLabel(Runes.runeStat(stats(10, 5, 20, 90), "int")));

        // 뽑기: 룬 뽑기권 · 고급 — 한정 계열은 나오지 않음 (계열 자리를 고르게 모두 훑음)
        for (boolean adv : new boolean[] {false, true}) {
            for (int fi = 0; fi < 40; fi++) {
                double[] seq = {0.999, (fi + 0.5) / 40.0};
                int[] k = {0};
                Runes.Roll roll = Runes.rollRune(() -> seq[k[0]++], adv);
                check(!Runes.limited(roll.family()), "roll " + roll);
            }
        }
        check(Gacha.standard().families().equals(Runes.FAMILY_ORDER) && Gacha.advanced().families().equals(Runes.FAMILY_ORDER), "standard / advanced pools");
        boolean threw = false;
        try {
            Gacha.single("endless");
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        check(threw, "no single-family ticket for a limited family");

        // 한정 뽑기 설정: 초월 픽업만 (영웅 픽업이면 까닭)
        long now = 1_000_000L;
        Gacha.Spec ok5 = Gacha.Spec.defaults("t", "칼의 축제", List.of("endless"), List.of("shadowblitz"), now);
        check(ok5.problems().isEmpty(), "limited family as transcend pickup ok " + ok5.problems());
        Gacha.Spec mixed = Gacha.Spec.defaults("t", "섞음", List.of("terra", "meteor"), List.of(), now);
        check(mixed.problems().isEmpty(), "limited + normal pickup ok " + mixed.problems());
        Gacha.Spec bad4 = Gacha.Spec.defaults("t", "영웅", List.of("meteor"), List.of("glacier"), now);
        check(bad4.problems().contains("한정 룬은 초월 픽업만: glacier"), "limited hero pickup refused " + bad4.problems());
        Gacha.Spec unknown = Gacha.Spec.defaults("t", "모름", List.of("nope"), List.of(), now);
        check(unknown.problems().contains("모르는 계열: nope"), "unknown family " + unknown.problems());
        check(ok5.banner().families().equals(Runes.FAMILY_ORDER), "limited banner pool = draw families");

        // 한정 뽑기 모의 (시드 고정): 한정 계열은 초월 · 픽업일 때만, 놓친 결과 · 다른 등급에는 없음
        Gacha.Banner b = Gacha.Spec.defaults("t", "무간", List.of("endless", "glacier"), List.of("int", "blade"), now).banner();
        // 2026-11-11 지운 계열이 저장된 픽업에 남아 있으면 뽑을 때 뺌
        check(Gacha.Spec.defaults("t", "옛", List.of("arcana", "terra"), List.of(), now).banner().featured5().equals(List.of("terra")), "removed family dropped from saved pickup");
        Random rnd = new Random(7);
        Gacha.Counter c = Gacha.Counter.ZERO;
        Map<String, Integer> seen = new LinkedHashMap<>();
        int top = 0;
        int lostTop = 0;
        for (int i = 0; i < 20000; i++) {
            Gacha.Result res = Gacha.pull(b, c, 1, rnd::nextDouble);
            c = res.counter();
            Gacha.Pull p = res.pulls().get(0);
            if (Runes.limited(p.family())) {
                seen.merge(p.family(), 1, Integer::sum);
                check(p.grade().equals("transcend") && p.featured() && !p.lost(), "limited only as a featured transcend " + p);
            }
            if (p.grade().equals("transcend")) {
                top++;
                if (p.lost()) {
                    lostTop++;
                    check(!Runes.limited(p.family()), "lost pull is not limited " + p);
                }
            }
            check(Runes.parseRune(p.id()) != null, "pulled rune exists " + p.id());
        }
        check(seen.getOrDefault("endless", 0) > 0 && seen.getOrDefault("glacier", 0) > 0 && !seen.containsKey("terra"), "only the picked limited families " + seen);
        check(top > 100 && lostTop > 0 && lostTop < top, "transcend " + top + " lost " + lostTop);

        // 돌파 3 · 6돌 (배율 합: 0돌 34 · 3돌 42 · 6돌 53 — 2026-11-18 사용자 "53으로": 초월 돌파 선 32 · 39 · 50 과 같은 기울기)
        double[][] totals = {{34, 42, 53}, {3 * 6 + 16, 3 * 7 + 21, 3.25 * 8 + 27}, {3 * 8 + 10, 3 * 10 + 12, 40.0 / 12 * 12 + 13}, {2.5 * 8 + 14, 2.5 * 10 + 17, 2.75 * 12 + 20}};
        // 처음 설계 (다른 초월과 같은 줄) — 사용자 요청 '5% ~ 12% 더 쎄게': 0 · 3 · 6돌 모두 이 값의 1.05 ~ 1.12 배
        // (0.17.0 무간참역 · 0.18.0 대지 가르기는 처음부터 이 줄로 — 다른 초월의 기준 32 · 39 · 50 보다 5 ~ 12% 위)
        double[][] first = {{32, 39, 50}, {32, 39, 50}, {32, 39, 50}, {32, 39, 50}};
        for (int i = 0; i < fams.length; i++) {
            Runes.Rune r = Runes.parseRune(Runes.runeId(fams[i], "transcend"));
            check(RuneBreak.tiered(r), fams[i] + " tiered");
            // 2026-12-28 돌파 다양화: 총 피해 (본 피해 + 3돌 특성) 는 그대로 — 예전 3돌 범위 · 타수 · 마무리 강화는 피해 성장 grow 로
            near(RuneBreak.total(r, 0), totals[i][0], fams[i] + " 0 total");
            near(RuneBreak.total(r, 3), totals[i][1], fams[i] + " 3 total");
            near(RuneBreak.total(r, 6), totals[i][2], fams[i] + " 6 total");
            // 2026-11-17 무간참역: 0 · 3 · 6돌 모두 마무리 일섬 = 한 번의 베기 (같은 피해)
            if (fams[i].equals("endless")) for (int lv : new int[] {0, 3, 6}) check(Runes.evenFinish(RuneBreak.def(r, lv)), "endless " + lv + " even finish");
            for (int lv = 0; lv <= 6; lv++) {
                double cur = RuneBreak.total(r, lv);
                double was = first[i][lv < 3 ? 0 : lv < 6 ? 1 : 2];
                check(cur >= was * 1.05 - 1e-9 && cur <= was * 1.12 + 1e-9, fams[i] + " " + lv + "돌 +" + Math.round((cur / was - 1) * 1000) / 10.0 + "% (5 ~ 12%)");
            }
            RuneBreak.Extra fin = RuneBreak.extra(fns[i]);
            check(fin != null && "finale".equals(fin.type()) && fin.at() == 6, fams[i] + " 6 finale (no echo)");
            check(RuneBreak.extraFor(r, 5) == null && RuneBreak.extraFor(r, 6) == fin, fams[i] + " finale from 6");
            near(Runes.runeTotalMult(RuneBreak.echoDef(r, 6)), Runes.runeTotalMult(RuneBreak.def(r, 6)), fams[i] + " finale adds no damage");
            for (String l : RuneBreak.tierLines(r, 6, false)) check(l.replaceAll("§.", "").length() <= 40, fams[i] + " tier line short: " + l);
        }

        // 0.24.0 만년빙하: 단계마다 필드 반지름 · 거대한 얼음 수 · 빙결 시간 (같은 적 3번), 사거리 20칸, 6돌 연출 (빙하의 왕관)
        Runes.Rune gla = Runes.parseRune("rpg:rune_glacier_transcend");
        check(gla != null, "glacier rune");
        if (gla != null) {
            // 2026-12-28 돌파 다양화: 3돌은 필드 · 얼음 수 그대로 (빙결만 — 피해는 성장 42/34), 6돌은 전용 연출의 값 그대로
            double[][] at = {{6, 8, 40, 10}, {6, 8, 50, 10 * 42.0 / 34}, {8, 12, 60, 13}};
            for (int i = 0; i < 3; i++) {
                Obj d = RuneBreak.defAll(gla, i * 3);
                near(d.num("radius"), at[i][0], "glacier radius " + i * 3);
                near(d.num("hits"), at[i][1], "glacier hits " + i * 3);
                near(d.num("frost"), at[i][2], "glacier frost " + i * 3);
                near(d.num("crush"), at[i][3], "glacier crush " + i * 3);
                near(d.num("chill"), 3, "glacier chill " + i * 3);
                near(d.num("range"), 20, "glacier range " + i * 3);
            }
            check(RuneBreak.changeTexts(gla, 3).contains("빙결 2 → 2.5초") && RuneBreak.changeTexts(gla, 6).contains("얼음 필드 6 → 8칸"), "glacier change texts "
                    + RuneBreak.changeTexts(gla, 6));
        }

        // 2026-11-28 헬헤임의 문 (사용자 "한정룬으로 헬의 힘을 쓰는 룬" — 고른 것: 헬헤임의 문 · 헬의 일부만 · 신급): 망자의 손 2.5 × 8 + 영혼의 폭풍 14 (→ 2.5 × 10 + 17 →
        // 2.75 × 12 + 20), 범위 7 → 8 → 9칸 · 사거리 20, 유틸 끌어감 · 붙잡음 (20%), 보스는 끌려가지 않는 대신 모든 타격 × 1.25, 6돌 영혼의 대폭풍 (피해 없음).
        // 2026-11-29 도감 메모 "파도랑 창 없애고 망자들이 밖으로 엄청 많이 나가면서 폭딜을 넣는거로 하자" — 굘 강의 물결 · 망자의 창 → 망자의 쇄도 · 망자의 군세 → (판 3 "영혼의 폭풍이 불어서 쟤네를 공격하는 거임") 영혼의 폭풍 · 영혼의 대폭풍 (값 그대로)
        Runes.Rune hel = Runes.parseRune("rpg:rune_helheim_transcend");
        check(hel != null, "helheim rune");
        if (hel != null) {
            double[][] at = {{7, 10, 2.5, 8, 14}, {7, 10, 2.5 * 42.0 / 34, 8, 14 * 42.0 / 34}, {9, 10, 2.75, 12, 20}}; // 2026-12-28 3돌 = 성장 42/34
            for (int i = 0; i < 3; i++) {
                Obj d = RuneBreak.defAll(hel, i * 3);
                near(d.num("radius"), at[i][0], "helheim radius " + i * 3);
                near(d.num("gap"), at[i][1], "helheim gap " + i * 3);
                near(d.num("mult"), at[i][2], "helheim hands " + i * 3);
                near(d.num("hits"), at[i][3], "helheim hits " + i * 3);
                near(d.num("crush"), at[i][4], "helheim crush " + i * 3);
                near(d.num("range"), 20, "helheim range " + i * 3);
            }
            check(Runes.utils(hel).equals(List.of("pull", "root")), "helheim utils " + Runes.utils(hel));
            near(Runes.utilCdFactor(hel), 1, "helheim util cd factor (36 ÷ 36)");
            near(Runes.utilCost(hel), 0.2, "helheim util 20%");
            near(Runes.budgetScale(hel), 1.125, "helheim scale 36 ÷ 32");
            near(34 * Runes.budgetScale(hel) / hel.cd(), 34 / 32.0, "helheim per-second budget = queen of ice (신급)");
            check(Runes.element(hel) == null, "helheim no element");
            near(Runes.damageScale(hel), 0.8 * 1.3 * 1.125, "helheim scale (1 − 20%) × 1.3 × 1.125");
            near(Runes.bossUtilMult(hel.def(), Runes.utilCost(hel)), 1.25, "helheim boss × 1.25");
            near(Runes.bossUtilMult(gla.def(), 0.225), 1, "boss util only helheim");
            String lore = plain(Runes.runeLore(hel, false));
            check(lore.contains("(2.5×8 + 14)") && lore.contains("재사용 36초") && lore.contains("헬헤임의 문이 솟아 열림") && lore.contains("망자의 손이 적을 붙잡아 문 앞으로 끌어감")
                    && lore.contains("영혼의 폭풍이 불어 나와 붙잡힌 적을 휩쓺") && !lore.contains("굘 강") && !lore.contains("쇄도") && lore.contains("보스는 끌려가지 않는 대신 피해 +25%"), "helheim lore: " + lore);
            check(RuneBreak.changeTexts(hel, 3).isEmpty() && RuneBreak.changeTexts(hel, 6).contains("영혼의 폭풍 위력 ×14 → ×20"),
                    "helheim change texts " + RuneBreak.changeTexts(hel, 6));
            RuneBreak.Extra fin = RuneBreak.extra("helheimGate");
            // 2026-11-29 6돌 쌍둥이 문 (사용자 룬 도감 표시 · 물음 답 "좌우로 마주 봄" · "총합 그대로 나눔"): 맞은편 문의 손 = 기존 문 × 0.5, 손 합 그대로 (2.75 × 12 = 33)
            check(fin != null && fin.text().startsWith("쌍둥이 문"), "helheim 6 finale: twin gates " + (fin == null ? "none" : fin.text()));
            for (int lv : new int[] {0, 3, 5}) near(Runes.twinMults(RuneBreak.def(hel, lv))[1], 0, "helheim no twin below 6 (" + lv + ")");
            double[] tw = Runes.twinMults(RuneBreak.def(hel, 6));
            near(RuneBreak.def(hel, 6).num("twin"), 0.5, "helheim 6 twin 0.5");
            near(tw[0], 33.0 / 9, "helheim 6 main gate hand 33 ÷ (6 + 0.5 × 6)");
            near(tw[1], tw[0] * 0.5, "helheim 6 twin gate hand = main × 0.5");
            near(tw[0] * 6 + tw[1] * 6, 2.75 * 12, "helheim 6 hands sum 33");
            near(Runes.runeTotalMult(RuneBreak.def(hel, 6)), 53, "helheim 6 total 53 with the twin gate");
            List<String> tip6 = RuneTip.detail(hel, 6, null).stream().map(x -> x.replaceAll("§.", "")).toList();
            check(tip6.stream().anyMatch(l -> l.contains(RuneTip.TWIN_NOTE)), "helheim 6 tip twin " + tip6);
            check(RuneTip.detail(hel, 3, null).stream().map(x -> x.replaceAll("§.", "")).anyMatch(l -> l.contains("◆ 쌍둥이 문")), "helheim 3 tip: 6돌 twin gate line");
            check(RuneTip.detail(hel, 0, null).stream().map(x -> x.replaceAll("§.", "")).noneMatch(l -> l.contains(RuneTip.TWIN_NOTE)), "helheim 0 tip no twin");
        }

        // 2026-11-29 6돌 한 번 더 (again — 대지 가르기 "6돌 추가 효과로 한번 더 내려찍음" · 얼음 여왕의 분노 "6돌 효과 추가"): 마무리를 둘로 — 둘째 = 첫째 × 0.5, 합 그대로
        for (String[] fa : new String[][] {{"terra", "다시 내려찍기", "◆ 한 번 더 내려찍음"}, {"glacier", "얼음 여왕의 창", "◆ 얼음 여왕의 창"}}) {
            Runes.Rune ar = Runes.parseRune(Runes.runeId(fa[0], "transcend"));
            check(ar != null, fa[0] + " rune");
            if (ar == null) continue;
            for (int lv : new int[] {0, 3, 5}) near(Runes.againSplit(RuneBreak.def(ar, lv))[1], 0, fa[0] + " no again below 6 (" + lv + ")");
            Obj d6 = RuneBreak.def(ar, 6);
            double[] sp = Runes.againSplit(d6);
            near(sp[0] + sp[1], d6.num("crush"), fa[0] + " 6 split sum = crush");
            near(sp[1], sp[0] * 0.5, fa[0] + " 6 second = first × 0.5");
            near(RuneBreak.total(ar, 6), 53, fa[0] + " 6 total 53");
            List<String> t6 = RuneTip.detail(ar, 6, null).stream().map(x -> x.replaceAll("§.", "")).toList();
            List<String> t0 = RuneTip.detail(ar, 0, null).stream().map(x -> x.replaceAll("§.", "")).toList();
            check(t6.stream().anyMatch(l -> l.contains(fa[1])) && t0.stream().anyMatch(l -> l.contains(fa[2])) && t0.stream().noneMatch(l -> l.contains(fa[1] + " ")),
                    fa[0] + " tips " + t6 + " / " + t0);
        }

        // 0.19.0 세계수의 가호 (한정 버프 룬 — 사용자 요청 "가하는 피해 증가 버프 · 받는 피해 감소")
        for (String g : Runes.GRADE_ORDER) check(g.equals("transcend") == (Runes.parseRune(Runes.runeId("yggdrasil", g)) != null), "yggdrasil only transcend " + g);
        Runes.Rune ygg = Runes.parseRune("rpg:rune_yggdrasil_transcend");
        check(ygg != null, "yggdrasil rune");
        if (ygg != null) {
            check(ygg.def().str("fn").equals("worldTreeGrace") && ygg.def().str("name").equals("세계수의 가호") && ygg.famName().equals("세계수"), "yggdrasil def");
            near(ygg.cd(), 48, "yggdrasil cd (2026-11-11 — 가호 12초라 48초)");
            near(Runes.runeTotalMult(ygg.def()), 0, "yggdrasil deals no damage");
            check(Runes.isGrace(ygg.def()) && !Runes.isGrace(Runes.parseRune("rpg:rune_terra_transcend").def()) && !Runes.isGrace(Runes.parseRune("rpg:rune_body_transcend").def()),
                    "isGrace only the grace rune");
            check(Rules.get().obj("RUNE").obj("color").has("yggdrasil"), "yggdrasil color");
            double S = Runes.runeStat(stats(31, 31, 31, 32), "yggdrasil").value();
            near(S, 125, "yggdrasil applied = four stats");
            near(Runes.runeStat(stats(125, 0, 0, 0), "yggdrasil").value(), 125, "yggdrasil any build");
            near(Runes.graceUp(ygg.def(), S), 0.2, "0 up 20%");
            near(Runes.graceCut(ygg.def(), S), 0.2, "0 cut 20%");
            near(Runes.graceUp(ygg.def(), 0), 0.1, "base 10% without stats");
            near(Runes.graceUp(ygg.def(), Double.NaN), 0.1, "NaN stats = base");
            near(Runes.graceUp(ygg.def(), 100), 0.18, "100 → 18%");
            near(Runes.graceUp(ygg.def(), 150), 0.22, "150 → 22% (cap)");
            near(Runes.graceCut(ygg.def(), 600), 0.22, "cap 22%");
            near(Runes.graceUp(RuneBreak.def(ygg, 1), S), 0.22, "1 × 1.1");
            near(Runes.graceUp(RuneBreak.def(ygg, 3), S), 0.26, "3 up 26%");
            near(Runes.graceCut(RuneBreak.def(ygg, 3), S), 0.26, "3 cut 26%");
            near(Runes.graceUp(RuneBreak.def(ygg, 6), S), 0.32, "6 up 32%");
            near(Runes.graceCut(RuneBreak.def(ygg, 6), 600), 0.22 * 1.6, "6 cap 35.2%");
            double[][] tier = {{240, 8, 2.8}, {280, 10, 2.8}, {320, 12, 4.2}}; // 2026-11-29 6돌 "세계수가 밝게 빛나고 더 커짐" — 3.4 → 4.2
            for (int i = 0; i < 3; i++) {
                Obj d = RuneBreak.def(ygg, i * 3);
                near(d.num("ticks"), tier[i][0], "ticks " + i * 3);
                near(d.num("radius"), tier[i][1], "radius " + i * 3);
                near(d.num("tree"), tier[i][2], "tree " + i * 3);
            }
            RuneBreak.Extra fin = RuneBreak.extra("worldTreeGrace");
            check(fin != null && "finale".equals(fin.type()) && fin.at() == 6, "yggdrasil 6 finale");
            for (String l : RuneBreak.tierLines(ygg, 6, false)) check(l.replaceAll("§.", "").length() <= 40, "yggdrasil tier line short: " + l);
            String lore = plain(Runes.runeLore(ygg, false));
            check(lore.contains("한정 룬") && lore.contains("네 스탯의 합 × 1.0"), "yggdrasil lore limited / sum: " + lore);
            check(lore.contains("가하는 피해 +20%") && lore.contains("받는 피해 -20%") && lore.contains("반지름 8칸") && lore.contains("12초"), "yggdrasil lore grace: " + lore);
            check(!lore.contains("더한 피해") && !lore.contains("막은 피해") && !lore.contains("위력") && !lore.contains("총 피해"), "yggdrasil lore no damage / summary: " + lore);
            String lore6 = plain(RuneBreak.lore(ygg, 6, false));
            check(lore6.contains("가하는 피해 +32%") && lore6.contains("반지름 12칸") && lore6.contains("16초"), "yggdrasil 6 lore: " + lore6);
        }

        // 0.20.0 심연의 낙인 (한정 약화 룬 — 사용자가 고름: 적이 받는 피해 + · 주는 피해 −, 세계수의 가호와 곱연산)
        for (String g : Runes.GRADE_ORDER) check(g.equals("transcend") == (Runes.parseRune(Runes.runeId("abyss", g)) != null), "abyss only transcend " + g);
        Runes.Rune aby = Runes.parseRune("rpg:rune_abyss_transcend");
        check(aby != null, "abyss rune");
        if (aby != null) {
            check(aby.def().str("fn").equals("abyssBrand") && aby.def().str("name").equals("심연의 낙인") && aby.famName().equals("심연"), "abyss def");
            near(aby.cd(), 42, "abyss cd (2026-11-11)");
            near(Runes.runeTotalMult(aby.def()), 0, "abyss deals no damage");
            check(Runes.isBrand(aby.def()) && !Runes.isGrace(aby.def()) && Runes.isSupport(aby.def()) && ygg != null && !Runes.isBrand(ygg.def())
                    && !Runes.isSupport(Runes.parseRune("rpg:rune_terra_transcend").def()), "isBrand / isSupport");
            check(Rules.get().obj("RUNE").obj("color").has("abyss"), "abyss color");
            double S = Runes.runeStat(stats(31, 31, 31, 32), "abyss").value();
            near(S, 125, "abyss applied = four stats");
            // 2026-11-18 사용자 "곱 유지 · 낙인 낮춤": 적이 받는 피해 증가만 세기 × 0.75 (주는 피해 감소는 세기 그대로)
            near(Runes.brandUpMul(aby.def()), 0.75, "abyss up mul");
            near(Runes.brandUp(aby.def(), S), 0.15, "abyss 0 up 15%");
            near(Runes.brandCut(aby.def(), S), 0.2, "abyss 0 cut 20%");
            near(Runes.brandUp(aby.def(), 0), 0.075, "abyss base 7.5%");
            near(Runes.brandUp(aby.def(), 150), 0.165, "abyss cap at 150 (22% × 0.75)");
            near(Runes.brandCut(aby.def(), 600), 0.22, "abyss cap 22%");
            near(Runes.brandUp(RuneBreak.def(aby, 3), S), 0.195, "abyss 3 up 19.5%");
            near(Runes.brandCut(RuneBreak.def(aby, 6), S), 0.32, "abyss 6 32%");
            near(Runes.brandUp(RuneBreak.def(aby, 6), 600), 0.22 * 1.6 * 0.75, "abyss 6 up cap 26.4%");
            double[][] at = {{200, 6, 20}, {240, 7, 20}, {280, 8, 24}};
            for (int i = 0; i < 3; i++) {
                Obj d = RuneBreak.def(aby, i * 3);
                near(d.num("ticks"), at[i][0], "abyss ticks " + i * 3);
                near(d.num("radius"), at[i][1], "abyss radius " + i * 3);
                near(d.num("range"), at[i][2], "abyss range " + i * 3);
            }
            RuneBreak.Extra fin = RuneBreak.extra("abyssBrand");
            check(fin != null && "finale".equals(fin.type()) && fin.at() == 6, "abyss 6 finale");
            for (String l : RuneBreak.tierLines(aby, 6, false)) check(l.replaceAll("§.", "").length() <= 40, "abyss tier line short: " + l);
            String lore = plain(Runes.runeLore(aby, false));
            check(lore.contains("한정 룬") && lore.contains("네 스탯의 합 × 1.0"), "abyss lore limited / sum: " + lore);
            check(lore.contains("적이 받는 피해 +15%") && lore.contains("적이 주는 피해 -20%") && lore.contains("가호와 곱") && lore.contains("반지름 6칸")
                    && lore.contains("10초"), "abyss lore brand: " + lore);
            check(!lore.contains("더한 피해") && !lore.contains("줄인 피해") && !lore.contains("위력") && !lore.contains("총 피해"), "abyss lore no damage / summary: " + lore);
            String lore6 = plain(RuneBreak.lore(aby, 6, false));
            check(lore6.contains("적이 받는 피해 +24%") && lore6.contains("반지름 8칸") && lore6.contains("14초"), "abyss 6 lore: " + lore6);
        }

        System.out.println("LimitedRunesTest: " + ok + " ok, " + BAD.size() + " bad");
        for (String x : BAD) System.out.println("  BAD " + x);
        if (!BAD.isEmpty()) System.exit(1);
    }
}
