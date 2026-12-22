package mmorpg.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 2026-12-22 보스 체력바 (BossBarView — 클로드 디자인 「보스 몹 PC」 체력바) 시험 (JUnit 없이 main — check-core.sh): 줄 나누기 · 채움 너비 · 줄 경계 ·
 * 색 번갈아 · 아래 다음 줄 · 죽음 · 체력 글자 (올림 · 쉼표) · 비율 · 시간 글자 · 이름 (이름표 앞부분 → 이름, 덧붙임은 그대로).
 */
public final class BossBarViewTest {
    private BossBarViewTest() {}

    private static final List<String> BAD = new ArrayList<>();
    private static int ok;

    private static void check(boolean cond, String what) {
        if (cond) ok++;
        else BAD.add(what);
    }

    public static void main(String[] args) {
        int w = 236;
        // 가득: 맨 위 줄 (첫 색) 이 가득 · 아래에 다음 줄
        BossBarView.State s = BossBarView.of(7500, 7500, 25, w);
        check(s.remaining() == 25 && s.fillPx() == w && s.first() && s.underlay(), "full " + s);
        // 한 줄 = 300: 7350 → 남은 줄 25 · 지금 줄 150 / 300 = 절반
        s = BossBarView.of(7350, 7500, 25, w);
        check(s.remaining() == 25 && s.fillPx() == 118 && s.first(), "half of the top line " + s);
        // 줄 경계: 7200 = 위 줄이 다 깎임 → 남은 24 · 둘째 색 가득
        s = BossBarView.of(7200, 7500, 25, w);
        check(s.remaining() == 24 && s.fillPx() == w && !s.first() && s.underlay(), "line boundary " + s);
        s = BossBarView.of(7199, 7500, 25, w);
        check(s.remaining() == 24 && s.fillPx() == 235 && !s.first(), "just below the boundary " + s);
        // 셋째 줄은 다시 첫 색
        s = BossBarView.of(6900, 7500, 25, w);
        check(s.remaining() == 23 && s.first(), "third line is the first color again " + s);
        // 마지막 줄: 아래는 빈 바탕
        s = BossBarView.of(150, 7500, 25, w);
        check(s.remaining() == 1 && !s.underlay() && s.fillPx() == 118, "last line " + s);
        // 조금 남아도 1칸은 보임
        s = BossBarView.of(0.2, 7500, 25, w);
        check(s.remaining() == 1 && s.fillPx() == 1, "a sliver stays visible " + s);
        // 죽음 · 이상한 값
        s = BossBarView.of(0, 7500, 25, w);
        check(s.remaining() == 0 && s.fillPx() == 0 && !s.underlay(), "dead " + s);
        s = BossBarView.of(100, 0, 25, w);
        check(s.remaining() == 0, "no max " + s);
        s = BossBarView.of(9000, 7500, 25, w);
        check(s.remaining() == 25 && s.fillPx() == w, "over max is clamped " + s);
        s = BossBarView.of(50, 100, 0, w);
        check(s.lines() == 1 && s.remaining() == 1 && s.fillPx() == 118 && !s.underlay(), "at least one line " + s);
        // 헬 (220만 · 99줄): 줄 수 · 마지막 줄까지 번갈아 (99줄 → 마지막 줄 k = 98 짝수 = 첫 색)
        s = BossBarView.of(2_200_000, 2_200_000, 99, w);
        check(s.remaining() == 99 && s.first(), "hel full " + s);
        s = BossBarView.of(1, 2_200_000, 99, w);
        check(s.remaining() == 1 && s.first() && !s.underlay(), "hel last line " + s);
        // 글자
        check(BossBarView.hp(2_200_000).equals("2,200,000") && BossBarView.hp(7499.2).equals("7,500") && BossBarView.hp(0.3).equals("1")
                && BossBarView.hp(0).equals("0") && BossBarView.hp(-5).equals("0") && BossBarView.hp(999).equals("999"), "hp text");
        check(BossBarView.percent(730, 1000).equals("73%") && BossBarView.percent(1, 1000).equals("1%") && BossBarView.percent(1000, 1000).equals("100%")
                && BossBarView.percent(0, 1000).equals("0%"), "percent text");
        check(BossBarView.clock(12000).equals("10:00") && BossBarView.clock(11041).equals("09:13") && BossBarView.clock(1).equals("00:01")
                && BossBarView.clock(0).equals("00:00") && BossBarView.clock(-40).equals("00:00") && BossBarView.clock(36000).equals("30:00"), "clock text");
        check(BossBarView.times(67).equals("×67") && BossBarView.times(-1).equals("×0"), "times text");
        // 이름: 이름표 → 이름 (흰색), 덧붙임 (거대 웜 구출 진행) 은 그대로, 다른 글자는 그대로
        String label = "§e[Lv.18] §6모래의 사냥꾼 §c거대 사막 전갈";
        check(BossBarView.title(label, label).equals("§f거대 사막 전갈"), "title from the label: " + BossBarView.title(label, label));
        String worm = "§e[Lv.25] §6대지의 포식자 §c거대 웜";
        check(BossBarView.title(worm + " §a|||§8||||||| §f30/110", worm).equals("§f거대 웜 §a|||§8||||||| §f30/110"), "worm rescue keeps the tail");
        check(BossBarView.title("§6무스펠의 업화", "§6무스펠의 업화 §7— 피해로 깎기").equals("§6무스펠의 업화"), "other text stays");
        check(BossBarView.shortName("§e[Lv.58] §6헬헤임의 주인 §c헬").equals("헬") && BossBarView.shortName("§6무스펠의 업화").equals("무스펠의 업화"), "short name");

        System.out.println("BossBarViewTest: " + ok + " ok, " + BAD.size() + " failed");
        for (String b : BAD) System.out.println("  FAIL " + b);
        if (!BAD.isEmpty()) System.exit(1);
    }
}
