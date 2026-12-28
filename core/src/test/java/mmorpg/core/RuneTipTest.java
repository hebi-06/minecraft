package mmorpg.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 0.16.1 시험 (JUnit 없이 main — check-core.sh): 자바 판 룬 툴팁 (RuneTip — 사용자 요청 "위력×32 대신 총 피해량처럼 구체적으로 · 쓸모없는 줄 · 연출 줄 빼기 ·
 * 돌파 · 주스탯 / 다른 스탯 계수는 남기기").
 * <ul>
 * <li>모든 룬 93 (0.24.0 — 만년빙하까지) × 돌파 0 ~ 6: "위력" 이 남지 않음 (모두 숫자), 뺀 줄 (용도 · 공식 · 연출 · 터치 · 돌파 안내 · 총 피해 글자 · 한정 뽑기) 없음,
 * 계수 줄 (주스탯 계수 · 다른 스탯 0.85 / 적용 = …) · 돌파 줄 있음, 줄 길이 · 줄 수 상한, 마지막 줄 = 조작</li>
 * <li>총 피해 = 위력 P (스탯 트리 배수 포함) × 돌파 계수 × 배율 합 (Runes.runeTotalMult), 초월은 3 · 6돌마다 그 단계의 총 피해</li>
 * <li>회복 = 최대 체력 × 비율 × (1 + 적용 스탯 × 1%), 스탯을 모르면 "위력×N" · "최대 체력 N%+"</li>
 * <li>대조 시험 함수 Runes.runeLore 는 그대로 (애드온 문구 — 위력×)</li>
 * </ul>
 * 하나라도 틀리면 종료 코드 1.
 */
public final class RuneTipTest {
    private RuneTipTest() {}

    private static final List<String> BAD = new ArrayList<>();
    private static int ok;

    private static void check(boolean cond, String what) {
        if (cond) ok++;
        else BAD.add(what);
    }

    private static Map<String, Double> stats(double str, double dex, double vit, double intl) {
        Map<String, Double> b = new LinkedHashMap<>();
        b.put("str", str);
        b.put("dex", dex);
        b.put("vit", vit);
        b.put("int", intl);
        b.put("point", 0.0);
        b.put("lvmax", 40.0);
        return Stats.effectiveStats(b, Map.of(), 0);
    }

    /** 2026-12-24 룬 피해 툴팁 숫자 (룬 몫 SkillShare.RUNE 곱함 — 직업 6 : 룬 4) */
    private static String dm(double v) {
        return RuneTip.fmt(v * SkillShare.RUNE * LevelScale.of(40)); // 2026-12-24 보는 사람 40렙 — P 42 × 레벨 계수 (LevelScale)
    }

    private static List<String> plain(List<String> lines) {
        List<String> out = new ArrayList<>();
        for (String l : lines) out.add(RuneTip.plain(l));
        return out;
    }

    private static String joined(List<String> lines) {
        return String.join("\n", plain(lines));
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-9;
    }

    /** 위력 42 로 보는 사람 (40렙 — 네 스탯 고르게, 합 125. 2026-12-05 스탯 역할 2판부터 룬 위력은 레벨 비례라 스탯과 상관없이 42) */
    private static RuneTip.Viewer v42(String fam) {
        return new RuneTip.Viewer(stats(31, 31, 31, 32), 1, 131);
    }

    private static Runes.Rune rune(String family, String grade) {
        return Runes.parseRune(Runes.runeId(family, grade));
    }

    public static void main(String[] argv) {
        // 숫자 글자
        check(RuneTip.num(1344).equals("1,344") && RuneTip.num(77.76).equals("77.8") && RuneTip.num(12).equals("12") && RuneTip.num(0).equals("0")
                && RuneTip.num(99.96).equals("100") && RuneTip.num(100.4).equals("100") && RuneTip.num(Double.NaN).equals("0"), "num");
        // 2026-12-23 보이는 단위 (Units ×250): 피해 · 회복 글자는 ×HP
        check(RuneTip.fmt(5.376).equals(RuneTip.num(5.376 * Units.HP)) && RuneTip.fmt(0).equals("0") && RuneTip.fmt(Double.NaN).equals("0"), "fmt in display units " + RuneTip.fmt(5.376));

        Map<String, Double> even = stats(31, 31, 31, 32);
        double treeMult = 1.1;
        RuneTip.Viewer v = new RuneTip.Viewer(even, treeMult, 131);
        String[] gone = {"위력", "용도", "레벨 공격력", "연출", "터치:", "누르면 사용", "룬술사 '돌파'", "총 피해를 띄움", "한정 뽑기", "근원의 프리즘", "별똥별 비",
            "심판의 눈", "빙하의 왕관", "오로라"}; // 2026-12-28 세계수 개화 · 심연의 문 = 6돌 각성 이름 (툴팁에 나옴);
        int runes = 0;
        int maxLen = 0;
        int maxLines = 0;
        for (String fam : Runes.ALL_FAMILIES) {
            for (String g : Runes.GRADE_ORDER) {
                Runes.Rune r = rune(fam, g);
                if (r == null) continue;
                runes++;
                for (int lv = 0; lv <= RuneBreak.max(); lv++) {
                    List<String> ls = RuneTip.detail(r, lv, v);
                    List<String> p = plain(ls);
                    String all = String.join("\n", p);
                    String id = r.id() + "@" + lv;
                    for (String w : gone) check(!all.contains(w), id + " has no '" + w + "'");
                    for (String l : p) {
                        maxLen = Math.max(maxLen, l.length());
                        // 2026-12-23 보이는 단위 ×250 (Units — 숫자가 길어짐: "79,279"): 36 → 40자 · 20 → 22줄
                        check(l.length() <= 40, id + " line short: " + l);
                    }
                    maxLines = Math.max(maxLines, ls.size());
                    check(ls.size() <= 22, id + " lines " + ls.size());
                    check(ls.get(0).contains("재사용") && p.get(0).contains(Js.str(r.cd()) + "초"), id + " head " + p.get(0));
                    check(p.get(p.size() - 1).equals(RuneTip.CONTROL), id + " control last");
                    check(p.contains(RuneTip.BASIS) || p.contains(RuneTip.BASIS_SELF), id + " basis line");
                    // 계수 줄 (그대로)
                    Obj f = Rules.get().obj("RUNE_FAMILIES").obj(fam);
                    String coef = f.truthy("set") ? null : f.truthy("mix") ? "적용 = 마력 + 힘·민첩" : f.truthy("best") ? "적용 = 가장 높은 스탯 × 1.0"
                            : f.truthy("sum") ? "적용 = 네 스탯의 합 × 1.0" : Runes.coefText(fam) + " · 다른 스탯 0.85";
                    // 2026-11-17 새 룬 (계열 없음): 스탯 줄 없음 · 머리에 거리 (사용자 "표시를 없애")
                    // 2026-12-05 스탯 역할 2판: 룬은 레벨 비례 — 계수 줄 대신 "피해 = 레벨 비례" (새 룬은 줄 없음)
                    if (StatRoles.runeLevel()) {
                        check(!all.contains("적용 =") && !all.contains("다른 스탯"), id + " no coef line");
                        check(coef == null ? !all.contains("레벨 비례") : all.contains("피해 = 레벨 비례 (스탯과 상관없음)"), id + " level line");
                        if (coef == null) check(p.get(0).contains(Runes.rangeName(r)), id + " range in head " + p.get(0));
                    } else if (coef == null) {
                        check(!all.contains("적용 =") && !all.contains("다른 스탯"), id + " no coef line");
                        check(p.get(0).contains(Runes.rangeName(r)), id + " range in head " + p.get(0));
                    } else check(all.contains(coef), id + " coef line '" + coef + "'");
                    // 돌파 줄
                    check(all.contains("돌파 " + RuneBreak.stars(lv)), id + " break summary");
                    // 총 피해 = P × 계수 × 배율 합
                    Obj d = RuneBreak.def(r, lv);
                    boolean strike = fam.equals(Rules.get().obj("RUNE_STRIKE").str("family"));
                    boolean body = fam.equals(Rules.get().obj("RUNE_BODY").str("family"));
                    double P = Runes.runePower(even, fam) * treeMult * Runes.damageScale(r); // 0.49.0 유틸 값 · 시간 보정 (툴팁 숫자에 들어감)
                    double total = RuneBreak.total(r, lv); // 2026-12-28 돌파 특성 · 각성의 몫까지 (본 피해 + 모듈)
                    if (!strike && !body && total > 0) {
                        String want = "총 피해 " + RuneTip.fmt(P * RuneBreak.coef(lv) * total * SkillShare.RUNE);
                        check(p.stream().anyMatch(l -> l.startsWith("⚔ " + want)), id + " total '" + want + "' in " + all);
                    }
                    // 0.49.0 피해 보정 줄: 유틸 값 (유틸이 있는 피해 룬 · 평타 강화) · 시간 보정 (선딜 · 지속 — 피해 룬만, 평타 강화 없음)
                    boolean utilLine = all.contains("유틸 −" + Js.str(Math.round(Runes.utilCost(r) * 100)) + "%");
                    check(utilLine == (Runes.utilCost(r) > 1e-9 && (strike || total > 0)), id + " util line " + Runes.utils(r) + " in " + all);
                    boolean timeLine = all.contains("시간 보정 +" + Js.str(Math.round((Runes.timeMult(r) - 1) * 100)) + "%");
                    check(timeLine == (Runes.timeMult(r) > 1 + 1e-9 && !strike && total > 0), id + " time line " + Runes.timeMult(r) + " in " + all);
                    check(!all.contains("지속 보정 +"), id + " no 0.26.0 spread line");
                    // 0.50.0 범위 보정 줄 (단일 +15% · 좁은 범위 +8% — 혼자면 "범위 보정 +15% 포함 (단일)", 다른 보정과 함께면 "… · 단일 +15% 포함")
                    double am = Runes.areaMult(r);
                    String ap = "+" + Js.str(Math.round((am - 1) * 100)) + "%";
                    boolean areaLine = am > 1 + 1e-9 && (all.contains(Runes.areaName(Runes.areaKind(r)) + " " + ap) || all.contains("범위 보정 " + ap));
                    check(areaLine == (am > 1 + 1e-9 && (strike || total > 0)), id + " area line " + Runes.areaKind(r) + " in " + all);
                    if (strike && d.truthy("bonus")) check(all.contains("평타마다 +" + RuneTip.fmt(P * RuneBreak.coef(lv) * d.num("bonus") * SkillShare.RUNE)), id + " strike bonus");
                    if (body && total > 0) check(all.contains("쓸 때 충격파 " + RuneTip.fmt(P * RuneBreak.coef(lv) * total * SkillShare.RUNE)), id + " body shockwave");
                    // 2026-12-28 돌파 특성 · 각성 (영웅 · 초월 · 한정): 3 · 6돌 줄 (특성 · 각성 이름, 초월은 그 단계의 총 피해)
                    if (RuneBreak.awakened(r)) {
                        check(all.contains("돌파 특성 · 각성 (3돌 · 6돌)"), id + " tier head");
                        for (RuneBreak.Tier tier : RuneBreak.awakenTiers(r)) {
                            int t = tier.at();
                            String star = (lv >= t ? RuneBreak.STAR : RuneBreak.STAR_EMPTY) + t + "돌 " + RuneBreak.tierTitle(tier);
                            check(p.stream().anyMatch(l -> l.startsWith(star)), id + " tier " + t + " line '" + star + "'");
                            double tt = RuneBreak.total(r, t);
                            if (RuneBreak.tiered(r) && !strike && !body && tt > 0) {
                                String want = "총 피해 " + RuneTip.fmt(P * RuneBreak.coef(t) * tt * SkillShare.RUNE);
                                check(all.contains(want), id + " tier total '" + want + "'");
                            }
                        }
                    } else {
                        check(!all.contains("초월 돌파") && !all.contains("돌파 특성"), id + " no tier lines");
                    }
                }
            }
        }
        check(runes == 183, "183 runes (옛 120 — 숨김 · 2026-11-17 새 룬 30 · 2026-11-28 근접 딜 5 · 지원 5 · 한정 헬헤임의 문 1 · 2026-12-03 번개 5 · 물 4 · 쏘고 던지는 5 · 힘 · 체력 · 지원 5 · 2026-12-19 한정 선왕의 기록 1 · 2026-12-27 한정 속이는 자의 기록 1 · 2026-12-28 한정 프레이의 검 1) " + runes);

        // 0.24.0 만년빙하: 얼음 3 × 8 + 빙하 붕괴 10 (P 42 → 126 × 8번 + 420 — 나눔이 길어 다음 줄), 필드 · 빙결 줄, 3 · 6돌 (필드 · 얼음 수 · 빙결)
        List<String> gl = plain(RuneTip.detail(rune("glacier", "transcend"), 0, v42("glacier")));
        String glj = String.join("\n", gl);
        // 0.49.0 빙결 2초 −20% × 시간 보정 (선딜 0.85초 · 장판 · 4초 넘게 → 최대 ×1.3) → 2026-11-17 한정 룬끼리 밸런스: 유틸 값 × 36/32 (재사용 맞춤 — 22.5%),
        // 예산은 34 그대로 (사용자 "얼음 여왕의 분노는 신급 기술 … 살짝 더 좋게" — 32/36 맞춤을 되돌림)
        double gS = Runes.damageScale(rune("glacier", "transcend"));
        check(near(gS, (1 - 0.2 * 36 / 32.0) * 1.3 * 0.95) && gl.contains("⚔ 총 피해 " + dm(1428 * gS))
                // 2026-12-23 보이는 단위 ×250 (숫자가 길어 나눔이 다음 줄로 갈 수 있음 — "+ " 로 이어짐)
                && (gl.contains("  얼음 " + dm(126 * gS) + " × 8번 + 빙하 붕괴 " + dm(420 * gS))
                        || gl.contains("  얼음 " + dm(126 * gS) + " × 8번") && gl.contains("  + 빙하 붕괴 " + dm(420 * gS)))
                && gl.contains("유틸 −23% · 시간 보정 +30% 포함")
                && gl.contains("조준한 곳 반지름 6칸 얼음 필드 · 0.7초마다")
                && gl.contains("필드 안 적마다 발밑에서 거대한 얼음이 솟음") && gl.contains("빙결: 같은 적 3번 → 2초") && gl.get(0).equals("재사용 32초 · 한정 · 원소 얼음 −5%")
                && glj.contains("띄움"), "glacier: " + gl);
        // 2026-11-18 보스 파쇄 (사용자 "파쇄 피해 넣기"): 빙결 차례 (8 ÷ 3 = 2번) 마다 34 × 0.225 ÷ 0.775 ÷ 2 — 보스에게 준 피해 = 가치 그대로
        double sh = Runes.bossShatter(rune("glacier", "transcend").def(), Runes.utilCost(rune("glacier", "transcend")));
        check(near(sh, 34 * 0.225 / 0.775 / 2) && Runes.bossShatterTurns(rune("glacier", "transcend").def()) == 2
                && near((34 + sh * 2) * gS, 34 * 1.3 * 0.95) && gl.contains("파쇄: 보스는 얼지 않고 +" + dm(42 * sh * gS) + " × 2번"), "glacier boss shatter: " + gl);
        check(Runes.bossShatterTurns(RuneBreak.def(rune("glacier", "transcend"), 6)) == 4
                && near(Runes.bossShatter(RuneBreak.defAll(rune("glacier", "transcend"), 6), 0.225), 53 * 0.225 / 0.775 / 4)
                && near(Runes.bossShatter(rune("endless", "transcend").def(), 0.225), 0), "shatter 6 turns · only glacier");
        check(glj.contains("☆3돌 특성 「서리 결정」") && glj.contains("총 피해 " + dm(42 * 1.3 * 42 * gS)) && !glj.contains("얼음 필드 6 → 7칸")
                && glj.contains("빙결 2 → 2.5초") && glj.contains("☆6돌 각성 「얼음 여왕의 창」") && glj.contains("총 피해 " + dm(42 * 1.6 * 53 * gS))
                && glj.contains("얼음 필드 6 → 8칸") && glj.contains("빙결 2.5 → 3초"), "glacier tiers: " + glj);
        String gl6 = joined(RuneTip.detail(rune("glacier", "transcend"), 6, v42("glacier"))).replace("\n  + ", " + "); // 2026-12-23 나뉜 줄을 이어 봄
        // 2026-11-29 6돌 둘째 타격 (again 0.5 — 빙하 붕괴 13 을 둘로: 첫째 13 ÷ 1.5 · 둘째 = 첫째 × 0.5 — 2026-12-20 무너지는 왕관 → 얼음 여왕의 창)
        // 2026-12-28 3돌 특성 「서리 결정」 (총 피해의 10% — 본 피해 90%)
        check(gl6.contains("⚔ 총 피해 " + dm(42 * 1.6 * 53 * gS)) && gl6.contains("얼음 " + dm(42 * 1.6 * 40.0 / 12 * 0.9 * gS) + " × 12번 + 빙하 붕괴 " + dm(42 * 1.6 * 13 * 0.9 / 1.5 * gS))
                && gl6.contains("얼음 여왕의 창 " + dm(42 * 1.6 * 13 * 0.9 * 0.5 / 1.5 * gS)) && gl6.contains("돌파 " + dm(42 * 1.6 * 53 * 0.1 * gS))
                && gl6.contains("반지름 8칸 얼음 필드") && gl6.contains("같은 적 3번 → 3초"),
                "glacier 6: " + gl6);

        // 2026-11-28 헬헤임의 문 (한정 · 신급): 망자의 손 2.5 × 8 + 영혼의 폭풍 14 (P 42 → 105 × 8번 + 588 — 2026-11-29 굘 강의 물결 → 망자의 쇄도 → 영혼의 폭풍), 유틸 끌어감 · 붙잡음 −20% ·
        // 시간 +30% · 무속성,
        // 흐름 줄 셋 · 보스 줄 (끌려가지 않는 대신 +25%), 3 · 6돌 (범위 · 횟수 · 위력)
        List<String> hl = plain(RuneTip.detail(rune("helheim", "transcend"), 0, v42("helheim")));
        String hlj = String.join("\n", hl);
        double hS = Runes.damageScale(rune("helheim", "transcend"));
        check(near(hS, 0.8 * 1.3 * 1.125) && hl.get(0).equals("재사용 36초 · 한정") && hl.contains("⚔ 총 피해 " + dm(42 * 34 * hS))
                && hlj.contains("망자의 손 " + dm(105 * hS) + " × 8번") && hlj.contains("영혼의 폭풍 " + dm(588 * hS))
                && hlj.contains("유틸 −20%") && hlj.contains("조준한 곳 반지름 7칸 · 그 뒤에 헬헤임의 문이 솟아 열림") && hlj.contains("0.5초마다 망자의 손이 적을 붙잡아 문 앞으로 끌어감")
                && hlj.contains("보스: 끌려가지 않는 대신 피해 +25%"), "helheim: " + hl);
        check(hlj.contains("☆3돌 특성 「영혼 수확」") && hlj.contains("총 피해 " + dm(42 * 1.3 * 42 * hS)) && !hlj.contains("망자의 손 8 → 10번")
                && hlj.contains("☆6돌 각성 「쌍둥이 문」") && hlj.contains("총 피해 " + dm(42 * 1.6 * 53 * hS)) && hlj.contains("망자의 손 범위 7 → 9칸"), "helheim tiers: " + hlj);
        String hl6 = joined(RuneTip.detail(rune("helheim", "transcend"), 6, v42("helheim")));
        check(hl6.contains("⚔ 총 피해 " + dm(42 * 1.6 * 53 * hS)) && hl6.contains("반지름 9칸") && hl6.contains("× 12번"), "helheim 6: " + hl6);

        // 0.20.0 심연의 낙인 (적 약화 — 피해 없음): 적이 받는 피해 + · 주는 피해 − (스탯 합 125: 0돌 20% · 3돌 26% · 6돌 32%)
        // → 2026-11-18 사용자 "곱 유지 · 낙인 낮춤": 적이 받는 피해만 × 0.75 (15 · 19.5 · 24%)
        Runes.Rune aby = rune("abyss", "transcend");
        String a0 = joined(RuneTip.detail(aby, 0, v));
        check(a0.contains("✦ 적이 받는 피해 +15%") && a0.contains("◈ 적이 주는 피해 -20%") && !a0.contains("총 피해") && a0.contains(RuneTip.BASIS_SELF), "brand 0: " + a0);
        check(a0.contains("조준한 곳 반지름 6칸 안 적 · 10초 (보스 포함)") && a0.contains("세기 = 10% + 스탯 합×0.08% (최대 22%)")
                && a0.contains("적이 받는 피해는 세기 × 0.75") && a0.contains("모든 플레이어의 피해에 · 가호와 곱"), "brand flow: " + a0);
        check(a0.contains("낙인 +19.5% · -26% · 지속 10 → 12초") && a0.contains("반지름 6 → 7칸") && a0.contains("☆6돌 각성 「심연의 문」") && a0.contains("낙인 +24% · -32%") && a0.contains("지속 12 → 14초")
                && a0.contains("사거리 20 → 24칸"), "brand tiers: " + a0);
        String a6 = joined(RuneTip.detail(aby, 6, v));
        check(a6.contains("✦ 적이 받는 피해 +24%") && a6.contains("◈ 적이 주는 피해 -32%") && a6.contains("반지름 8칸") && a6.contains("14초"), "brand 6: " + a6);
        String abn = joined(RuneTip.detail(aby, 0, null));
        check(abn.contains("적이 받는 피해 +7.5% + 스탯 비례") && abn.contains("☆3돌 특성 「심연의 손아귀」 · 낙인 ×1.3"), "brand without stats: " + abn);

        // 0.19.0 세계수의 가호 (버프 — 피해 없음): 가하는 피해 + · 받는 피해 − (스탯 합 125: 0돌 20% · 3돌 26% · 6돌 32%)
        Runes.Rune ygg = rune("yggdrasil", "transcend");
        String y0 = joined(RuneTip.detail(ygg, 0, v));
        check(y0.contains("✦ 가하는 피해 +20%") && y0.contains("◈ 받는 피해 -20%") && !y0.contains("총 피해") && y0.contains(RuneTip.BASIS_SELF), "grace 0: " + y0);
        check(y0.contains("반지름 8칸 안 아군 (나 포함) · 12초") && y0.contains("세기 = 10% + 스탯 합×0.08% (최대 22%)") && y0.contains("겹치지 않음"), "grace flow: " + y0);
        check(y0.contains("가호 26% · 지속 12 → 14초") && y0.contains("반지름 8 → 10칸") && y0.contains("☆6돌 각성 「세계수 개화」") && y0.contains("가호 32%") && y0.contains("지속 14 → 16초"),
                "grace tiers: " + y0);
        String y6 = joined(RuneTip.detail(ygg, 6, v));
        check(y6.contains("✦ 가하는 피해 +32%") && y6.contains("◈ 받는 피해 -32%") && y6.contains("반지름 12칸") && y6.contains("16초")
                && y6.contains("세기 = 16% + 스탯 합×0.128% (최대 35.2%)"), "grace 6: " + y6);
        String yn = joined(RuneTip.detail(ygg, 0, null));
        check(yn.contains("가하는 피해 +10% + 스탯 비례") && yn.contains("☆3돌 특성 「새싹」 · 가호 ×1.3"), "grace without stats: " + yn);

        // 하나씩: 메테오 (마력 125 — P 42)
        Map<String, Double> mage = stats(0, 0, 0, 125);
        RuneTip.Viewer vm = new RuneTip.Viewer(mage, 1, 250);
        Runes.Rune meteor = rune("int", "transcend");
        String m0 = joined(RuneTip.detail(meteor, 0, vm));
        double mS = Runes.damageScale(meteor); // 0.49.0 띄움 −5% × 선딜 1.5초 +30% (한 방이라 지속 0)
        check(near(mS, 0.95 * 1.3 * 0.95) && m0.contains("⚔ 총 피해 " + dm(1344 * mS)) && m0.contains("유틸 −5% · 시간 보정 +30% 포함")
                && m0.contains("불붙음 5초 · 띄움")
                && m0.contains(StatRoles.runeLevel() ? "피해 = 레벨 비례 (스탯과 상관없음)" : "마력 계수 1.0 · 다른 스탯 0.85"), "meteor 0: " + m0);
        // 2026-12-28 돌파 다양화: 운석 3돌 「잔불」 (총 39 — 예전 33 + 불바다 6) · 6돌 「유성우」 (총 50 — 예전 44 + 6), 범위 강화 줄은 없음
        check(m0.contains("☆3돌 특성 「잔불」") && m0.contains("총 피해 " + dm(42 * 1.3 * 39 * mS)) && !m0.contains("운석 범위")
                && m0.contains("피해 " + dm(42 * 1.3 * 39 * 0.1 * mS)), "meteor tier 3 numbers: " + m0);
        check(m0.contains("☆6돌 각성 「유성우」") && m0.contains("총 피해 " + dm(42 * 1.6 * 50 * mS)) && m0.contains("피해 " + dm(42 * 1.6 * 50 * 0.2 * mS)),
                "meteor tier 6 total: " + m0);
        String m6 = joined(RuneTip.detail(meteor, 6, vm));
        check(m6.contains("⚔ 총 피해 " + dm(42 * 1.6 * 50 * mS)) && m6.contains("본 피해 " + dm(42 * 1.6 * 35 * mS)) && m6.contains("돌파 " + dm(42 * 1.6 * 15 * mS))
                && m6.contains("돌파 ★★★★★★ 6/6 · 계수 ×1.6") && m6.contains("기절 1초"), "meteor 6: " + m6);
        // 천붕 6돌: 각성 「천검우」 (예전 한 번 더 28% — 총 피해 39 × 1.28 그대로)
        String hf = joined(RuneTip.detail(rune("str", "transcend"), 6, new RuneTip.Viewer(stats(125, 0, 0, 0), 1, 250)));
        check(hf.contains("★6돌 각성 「천검우」") && hf.contains("총 피해 " + dm(42 * 1.6 * 39 * 1.28 * Runes.damageScale(rune("str", "transcend")))) && !hf.contains("◆ 검이"),
                "heavenFall awakening: " + hf);
        List<String> hfl = plain(RuneTip.lines(rune("str", "transcend"), 6, new RuneTip.Viewer(stats(125, 0, 0, 0), 1, 250), false));
        check(hfl.get(hfl.size() - 2).equals("특성 「잔향」 · 각성 「천검우」") && hfl.stream().anyMatch(l -> l.startsWith("피해량: ") && l.contains("(돌파)")), "active tiers line " + hfl);
        // 0.17.0 무간참역 → 2026-11-17 도감 메모 ("모든 틱 데미지가 같은 데미지로 … 쿨타임 증가 40초 … 데미지 증가"): 베기 10 + 마무리 일섬 = 같은 배율 11번 (34 ÷ 11),
        // 재사용 40초 · 예산 × 40/36 (scale), 영역 줄, 6돌 기절
        List<String> en = plain(RuneTip.detail(rune("endless", "transcend"), 0, v42("endless")));
        double eS = Runes.damageScale(rune("endless", "transcend")); // 유틸 없음 × (선딜 0.8초 · 장판 · 4초 넘게 → 최대 ×1.3) × 40/36
        double eEach = 42 * 34 / 11.0;
        String enj = String.join("\n", en);
        check(near(eS, 1.3 * 1.1111) && enj.contains("총 피해 " + dm(eEach * 11 * eS)) && enj.contains("베기 " + dm(eEach * eS) + " × 11번 · 마무리 일섬까지")
                && en.contains("영역 반지름 8칸 · 0.5초마다 영역 안 모든 적")
                && en.get(0).equals("재사용 40초 · 한정") && en.stream().anyMatch(l -> l.contains(StatRoles.runeLevel() ? "피해 = 레벨 비례 (스탯과 상관없음)" : "적용 = 네 스탯의 합 × 1.0")),
                "endless: " + en);
        // 2026-11-11 룬마다 재사용 (cd): 만년빙하 32초 · 세계수의 가호 48초 · 심연의 낙인 42초
        check(plain(RuneTip.detail(rune("glacier", "transcend"), 0, v42("glacier"))).get(0).startsWith("재사용 32초 · 한정"), "glacier cd 32");
        check(plain(RuneTip.detail(rune("yggdrasil", "transcend"), 0, v42("yggdrasil"))).get(0).startsWith("재사용 48초 · 한정"), "yggdrasil cd 48");
        check(plain(RuneTip.detail(rune("abyss", "transcend"), 0, v42("abyss"))).get(0).startsWith("재사용 42초 · 한정"), "abyss cd 42");
        String en6 = joined(RuneTip.detail(rune("endless", "transcend"), 6, v42("endless")));
        check(en6.contains("총 피해 " + dm(42 * 1.6 * 53 * eS)) && en6.contains("기절 1초") && en6.contains("영역 반지름 12칸") && en6.contains("각성 「하늘 가르기」"),
                "endless 6: " + en6);
        // 0.18.0 대지 가르기: 대검 16 (먼저) + 여진 3 × 6 (P 42 → 672 + 126 × 6번), 균열 줄 (앞으로 14칸 · 폭 5칸), 6돌 20칸 · 폭 7칸 · 기절
        List<String> te = plain(RuneTip.detail(rune("terra", "transcend"), 0, v42("terra")));
        String tej = String.join("\n", te);
        // 2026-11-17 도감 메모 ("유틸 띄움 삭제 … 소량의 쿨타임 증가로 인한 데미지 증가"): 띄움 없음 · 재사용 40초 · 예산 × 40/36 (scale 1.1111)
        double tS = Runes.damageScale(rune("terra", "transcend")); // (선딜 1.2초 · 장판 → 최대 ×1.3) × 원소 바위 −5% × 40/36
        check(near(tS, 1.3 * 0.95 * 1.1111) && tej.contains("⚔ 총 피해 " + dm(1428 * tS)) && tej.contains("대검 " + dm(672 * tS) + " + 여진 " + dm(126 * tS) + " × 6번")
                && te.contains("앞으로 14칸 균열 (폭 5칸) 안 모든 적")
                && te.contains("대검이 내려친 뒤 0.5초마다 여진") && te.get(0).equals("재사용 40초 · 한정 · 원소 바위 −5%") && !tej.contains("띄움"), "terra: " + te);
        String te6 = joined(RuneTip.detail(rune("terra", "transcend"), 6, v42("terra")));
        check(te6.contains("⚔ 총 피해 " + dm(42 * 1.6 * 53 * tS)) && te6.contains("기절 1초") && te6.contains("앞으로 20칸 균열 (폭 7칸)") && !te6.contains("지맥 폭발"),
                "terra 6: " + te6);
        // 적월 강림 6돌: 나눔이 길면 다음 줄 (이어지는 줄은 "+ ")
        List<String> cm = plain(RuneTip.detail(rune("reaper", "transcend"), 6, new RuneTip.Viewer(stats(0, 84, 0, 41), 1, 131)));
        int ti = -1;
        for (int i = 0; i < cm.size(); i++) if (cm.get(i).startsWith("⚔ 총 피해 ")) ti = i;
        // 2026-12-23 보이는 단위 ×250: 숫자가 길어 출혈도 다음 줄로 ("  + 출혈 …") — 달 추락은 그 뒤 어느 줄
        boolean fall = false;
        for (int i = ti + 2; ti > 0 && i < Math.min(cm.size(), ti + 4); i++) fall |= cm.get(i).startsWith("  + 달 추락 ");
        check(ti > 0 && !cm.get(ti).contains("(") && cm.get(ti + 1).startsWith("  칼날 ") && fall, "crimson moon split breakdown " + cm);
        check(!cm.get(0).contains("전용"), "reaper head: no weapon-only (0.27.0) " + cm.get(0));
        // 생명의 샘: 회복 = 최대 체력 × 14% × (1 + 체력 31 × 1%)
        Runes.Rune spring = rune("vit", "rare");
        String sp = joined(RuneTip.detail(spring, 0, new RuneTip.Viewer(even, 1, 131)));
        String heal = RuneTip.fmt(131 * 0.14 * Runes.supportScale(even, "vit"));
        check(sp.contains("✚ 회복 " + heal + " (0.5초마다 4번 나눠)") && sp.contains(RuneTip.BASIS_SELF) && !sp.contains("총 피해"), "life spring: " + sp);
        // 2돌: 회복도 계수 (scaleKeys) — 14% × 1.2
        String sp2 = joined(RuneTip.detail(spring, 2, new RuneTip.Viewer(even, 1, 131)));
        check(sp2.contains("✚ 회복 " + RuneTip.fmt(131 * 0.14 * 1.2 * Runes.supportScale(even, "vit"))), "life spring 2: " + sp2);
        // 대천사 강림: 보호막 씩 · 상한 (최대 체력 × cap — 배율 없음)
        String an = joined(RuneTip.detail(rune("holy", "transcend"), 0, new RuneTip.Viewer(even, 1, 131)));
        check(an.contains("◈ 보호막 ") && an.contains("(최대 " + RuneTip.fmt(131 * 0.25) + ")") && an.contains("신성 피해 · 언데드 ×1.5"), "archangel: " + an);
        // 피의 칼날 (평타 강화): 평타마다 + · 합
        String bb = joined(RuneTip.detail(rune("strike", "hero"), 0, new RuneTip.Viewer(stats(125, 0, 0, 0), 1, 250)));
        // 0.50.0 범위 보정: 평타에 덧붙임 = 단일 +15% (63.1 × 1.15 = 72.6) — 유틸과 한 줄
        // 2026-12-23 보이는 단위 ×250 (Units): 평타마다 72.6 × HP · 12번 합 871 × HP (반올림 1% 안)
        java.util.regex.Matcher bm = java.util.regex.Pattern.compile("⚔ 평타마다 \\+([0-9,.]+) \\(12번 합 \\+([0-9,.]+)\\)").matcher(bb);
        // 2026-12-24 룬 몫 (SkillShare.RUNE) 곱함
        double bb1 = 72.6 * LevelScale.of(40) * SkillShare.RUNE, bb12 = 871 * LevelScale.of(40) * SkillShare.RUNE; // 2026-12-24 레벨 계수 (보는 사람 40렙)
        boolean bbNums = bm.find() && Math.abs(Double.parseDouble(bm.group(1).replace(",", "")) - bb1) <= bb1 * 0.01
                && Math.abs(Double.parseDouble(bm.group(2).replace(",", "")) - bb12) <= bb12 * 0.01;
        check(bbNums && bb.contains("유틸 −10% · 단일 +15% 포함") && bb.indexOf("유틸 −10%") > bb.indexOf("⚔ 평타마다")
                && bb.contains(StatRoles.runeLevel() ? "피해 = 레벨 비례 (스탯과 상관없음)" : "적용 = 가장 높은 스탯 × 1.0"), "blood blade (0.49.0 평타 흡혈 −10% · 0.50.0 단일 +15%): " + bb);
        // 신체 강화 일반: 효과 한 줄 · 피해 없음 → 기준 줄은 내 스탯만
        String fs = joined(RuneTip.detail(rune("body", "common"), 0, new RuneTip.Viewer(even, 1, 131)));
        check(fs.contains("지속 5초 · 이동 속도 II · 받는 피해 -15%") && fs.contains(RuneTip.BASIS_SELF), "fighting spirit: " + fs);
        // 처형: 약한 적 배율 · 마검 해방: 마검 부여 숫자
        String ex = joined(RuneTip.detail(rune("axe", "hero"), 0, v));
        check(ex.contains("체력 35% 이하 적 ×1.5"), "execute: " + ex);
        String sb = joined(RuneTip.detail(rune("spellblade", "transcend"), 0, v));
        check(sb.contains("마검 부여: 평타 3번") && sb.matches("(?s).*평타 \\+[0-9,.]+ · 관통 4칸.*") && sb.contains(StatRoles.runeLevel() ? "피해 = 레벨 비례 (스탯과 상관없음)" : "마력 2 : 힘·민첩 1 → 최대 +20%"), "spellblade: " + sb);

        // 스탯을 모를 때: 위력×N · 비율
        String n0 = joined(RuneTip.detail(meteor, 0, null));
        check(n0.contains("총 피해 위력×37.54") && n0.contains("유틸 −5% · 시간 보정 +30% 포함") && !n0.contains(RuneTip.BASIS),
                "no viewer meteor (32 × 띄움 0.95 × 시간 보정 1.3 × 불 0.95): " + n0);
        String ns = joined(RuneTip.detail(spring, 0, null));
        check(ns.contains("회복 최대 체력 14%+"), "no viewer spring: " + ns);

        // 대조 시험 함수는 그대로 (애드온 문구)
        check(String.join("\n", Runes.runeLore(meteor, false)).contains("위력×32"), "runeLore unchanged");

        // 2026-12-28 새 형식 (사용자 스크린샷 · "피해량: 95%×연타 수 + 마무리" · "공격력•마력 현재 기준 100%에서 … 돌파하면 높아지고" · 보스 추가피해량 · 접고 펼치기):
        // 분류 · 설명 (+ 속성 문장) · 쿨타임 · 피해량 (공격력 · 마력 100% 기준 %) · 추가 옵션 (접힘) · 돌파 별
        String[] noise = {"재사용", "유틸", "시간 보정", "범위 보정", "적용 =", "레벨 비례", "등급 상한", "숫자:", "우클릭:", "위력", "⚔"};
        int compactMax = 0;
        for (String fam : Runes.ALL_FAMILIES) {
            for (String g : Runes.GRADE_ORDER) {
                Runes.Rune r = rune(fam, g);
                if (r == null) continue;
                for (int lv : new int[] {0, 3, 6}) {
                    List<String> ls = RuneTip.lines(r, lv, v);
                    List<String> p = plain(ls);
                    String all = String.join("\n", p);
                    String id = r.id() + "@" + lv + " compact";
                    compactMax = Math.max(compactMax, ls.size());
                    check(ls.size() >= 7 && ls.size() <= 14, id + " lines " + ls.size() + ": " + all);
                    check(p.get(0).startsWith("분류: ") && p.get(0).contains(r.gradeName()), id + " category first: " + p.get(0));
                    check(all.contains(RuneBreak.def(r, lv).text("desc").strip()), id + " desc: " + all);
                    check(all.contains("\n쿨타임: " + Js.str(Math.round(r.cd() * 10) / 10.0) + "s"), id + " cooldown: " + all);
                    check(all.contains(plain(List.of(RuneTip.MORE_CLOSED)).get(0)), id + " more (closed): " + all);
                    check(p.get(p.size() - 1).startsWith("돌파 " + RuneBreak.stars(lv) + " " + lv + "/" + RuneBreak.max()), id + " break last: " + p.get(p.size() - 1));
                    for (String w : noise) check(!all.contains(w), id + " no '" + w + "': " + all);
                    double total = Runes.runeTotalMult(RuneBreak.def(r, lv));
                    boolean strike = fam.equals(Rules.get().obj("RUNE_STRIKE").str("family"));
                    if (total > 0 || strike) {
                        check(all.contains("피해량: ") && all.contains("%") && all.contains("속성") && all.contains("피해를 입힌다."), id + " damage line: " + all);
                    }
                    // 펼치면: 접힌 줄 대신 펼친 줄 + 더 많은 줄
                    List<String> open = plain(RuneTip.lines(r, lv, v, true));
                    check(String.join("\n", open).contains(plain(List.of(RuneTip.MORE_OPEN)).get(0)) && open.size() >= p.size(), id + " expanded: " + open);
                }
            }
        }
        // 2026-12-28 직업 피해 나눔: 시각 키 (burstAt) 를 피해로 잡지 않음 · 셈 낱말 · 물결 · 같은 값 합침
        check(partsText(Jobs.job("arcmage"), "arcmage_ult").equals("4x7 28x1"), "arcmage_ult parts " + partsText(Jobs.job("arcmage"), "arcmage_ult"));
        check(partsText(Jobs.job("lancer"), "lancer_ult").equals("1.75x16 30x1"), "lancer_ult parts " + partsText(Jobs.job("lancer"), "lancer_ult"));
        check(partsText(Jobs.job("bladeranger"), "bladeranger_storm").equals("2.1x6"), "bladeranger_storm parts " + partsText(Jobs.job("bladeranger"), "bladeranger_storm"));
        check(partsText(Jobs.job("assassin"), "assassin_ult").equals("3x6 20x1"), "assassin_ult parts " + partsText(Jobs.job("assassin"), "assassin_ult"));
        // 돌파하면 % 가 오름 (같은 룬 0 → 6돌) · 프레이의 검 3판: 베기만 × 20 (마무리 없음) → 6돌 × 30
        String f0 = joined(RuneTip.lines(rune("freyr", "transcend"), 0, v));
        String f6 = joined(RuneTip.lines(rune("freyr", "transcend"), 6, v));
        check(f0.contains("×20") && !f0.contains("×20 + ") && f6.contains("×30") && !f0.equals(f6), "freyr damage 0 · 6: " + f0 + " | " + f6);
        check(f0.contains("무 속성") && f0.contains("쿨타임: 20s"), "freyr element · cd: " + f0);
        // 보스 추가피해량 (헬헤임의 문 — 보스는 끌려가지 않음)
        String hg = joined(RuneTip.lines(rune("helheim", "transcend"), 0, v));
        check(hg.contains("보스 추가피해량: +") && hg.contains("보스에게 추가 피해를 입힌다."), "helheim boss bonus: " + hg);
        String sc = joined(RuneTip.lines(spring, 0, v));
        check(sc.contains("✚ 회복 "), "spring compact: " + sc);
        // 2026-12-28 직업 스킬 설명 새 형식 (JobTip): 피해 나눔의 합 = 배율 합 · 피해량 % · 쿨타임 · 접힌 줄 · 강화 별 · 펼치면 더 많은 줄
        List<Jobs.Job> everyJob = new java.util.ArrayList<>(Jobs.all());
        everyJob.addAll(Jobs.allAdvanced()); // 2026-12-28 2차 직업도
        for (Jobs.Job j : everyJob) {
            for (Jobs.Skill k : j.skills()) {
                if (k == null) continue;
                List<String> jl = plain(JobTip.lines(j, k, 0, false));
                String ja = String.join("\n", jl);
                check(jl.get(0).startsWith("분류: 직업 스킬") && ja.contains("쿨타임: ") && ja.contains(plain(List.of(RuneTip.MORE_CLOSED)).get(0))
                        && jl.get(jl.size() - 1).contains("+0"), k.id() + " job tip: " + ja);
                check(JobTip.lines(j, k, 2, true).size() >= jl.size(), k.id() + " job tip expanded");
                if (k.total() > 0) {
                    double sum = 0;
                    for (double[] part : JobTip.parts(k)) sum += part[0] * part[1];
                    check(Math.abs(sum - k.total()) < 1e-6 && ja.contains("피해량: ") && ja.contains("%"), k.id() + " job parts " + sum + " vs " + k.total() + ": " + ja);
                }
            }
        }

        System.out.println("RuneTipTest: " + ok + " ok, " + BAD.size() + " bad (lines max " + maxLines + " · width max " + maxLen + " · compact max " + compactMax + ")");
        for (int i = 0; i < Math.min(40, BAD.size()); i++) System.out.println("  BAD " + BAD.get(i));
        if (!BAD.isEmpty()) System.exit(1);
    }

    static String partsText(Jobs.Job j, String id) {
        for (Jobs.Skill k : j.skills()) {
            if (k == null || !k.id().equals(id)) continue;
            StringBuilder b = new StringBuilder();
            for (double[] p : JobTip.parts(k)) b.append(b.length() == 0 ? "" : " ").append(Js.str(p[0])).append('x').append(Js.str(p[1]));
            return b.toString();
        }
        return "none";
    }
}
