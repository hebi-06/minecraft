package mmorpg.core;

import java.util.Locale;

/**
 * 보스 체력바 계산 (2026-12-22 · 사용자 "보스 체력바가 아티팩트에 있는대로 안나옴" — 클로드 디자인 「보스 몹 PC」 의 체력바 미리보기):
 * 이름 · 남은 체력 수치 · 남은 줄 수 (x) · 제한 시간. 한 줄 = 최대 체력 ÷ 줄 수, 줄이 바뀌면 색이 바뀌고 아래에 다음 줄 색이 깔림
 * (보스마다 두 색 — 맨 위 줄이 첫 색, 줄마다 번갈아). 마지막 줄은 아래가 빈 바탕.
 *
 * <p>그리기는 모드 없는 클라이언트도 보는 보스 막대 제목 글자 (fabric vanilla.VanillaBossBar — 그림 글꼴), 여기는 수만.
 */
public final class BossBarView {
    private BossBarView() {}

    /**
     * 한 순간의 막대.
     *
     * @param lines     줄 수 (1 이상)
     * @param remaining 남은 줄 수 (화면의 x — 살아 있으면 1 이상, 0 = 죽음)
     * @param fillPx    지금 줄의 채움 너비 (0 ~ width — 살아 있으면 1 이상)
     * @param first     지금 줄이 첫 색인지 (맨 위 줄 = 첫 색, 줄마다 번갈아)
     * @param underlay  아래에 다음 줄이 깔리는지 (남은 줄이 2 이상 — 다음 줄은 다른 색)
     */
    public record State(int lines, int remaining, int fillPx, boolean first, boolean underlay) {}

    /** 체력 hp / 최대 max, 줄 수 lines, 채움 칸 너비 width */
    public static State of(double hp, double max, int lines, int width) {
        int n = Math.max(1, lines);
        if (!(max > 0) || !(hp > 0)) return new State(n, 0, 0, true, false);
        double h = Math.min(hp, max);
        double per = max / n;
        // 줄 경계에서 흔들리지 않게 (부동소수 — 꼭 맞으면 위 줄을 가득 채운 채로)
        int r = (int) Math.ceil(h / per - 1e-9);
        r = Math.max(1, Math.min(n, r));
        double inLine = h - (r - 1) * per;
        int px = (int) Math.round(inLine / per * width);
        px = Math.max(1, Math.min(width, px));
        int k = n - r;
        return new State(n, r, px, k % 2 == 0, r > 1);
    }

    /** 남은 체력 글자 (올림 · 세 자리마다 쉼표 — 2,200,000) */
    public static String hp(double hp) {
        long v = hp > 0 ? (long) Math.ceil(hp - 1e-9) : 0;
        return String.format(Locale.ROOT, "%,d", v);
    }

    /** 남은 비율 글자 (올림 — 73%) */
    public static String percent(double hp, double max) {
        if (!(max > 0) || !(hp > 0)) return "0%";
        long v = (long) Math.ceil(Math.min(1, hp / max) * 100 - 1e-9);
        return Math.max(1, v) + "%";
    }

    /** 남은 시간 글자 (틱 → 분:초 두 자리씩, 초는 올림 — 12000 = 10:00 · 1 = 00:01) */
    public static String clock(long ticks) {
        long s = Math.max(0, (ticks + 19) / 20);
        return String.format(Locale.ROOT, "%02d:%02d", s / 60, s % 60);
    }

    /** "x" 글자 (남은 줄 수 — 곱하기 표 ×) */
    public static String times(int remaining) {
        return "×" + Math.max(0, remaining);
    }

    /**
     * 막대 위 이름: 보스 이름표 (BossKit.bossLabel — "§e[Lv.18] §6모래의 사냥꾼 §c거대 사막 전갈") 로 시작하면 그 앞부분을 이름 (흰색) 으로 바꾸고 뒤는 그대로
     * (거대 웜의 구출 진행 "|||||  0/110" 같은 덧붙임). 이름표 꼴이 아니면 글자 그대로 (수르트 업화 "§6무스펠의 업화").
     */
    public static String title(String text, String label) {
        if (text == null) return "";
        if (label != null && !label.isEmpty() && text.startsWith(label)) {
            String rest = text.substring(label.length());
            return "§f" + shortName(label) + rest;
        }
        return text;
    }

    /** 이름표의 이름 (마지막 §c 조각 — 없으면 서식을 뺀 글자) */
    public static String shortName(String label) {
        if (label == null) return "";
        int at = label.lastIndexOf("§c");
        String s = at >= 0 ? label.substring(at + 2) : label;
        return s.replaceAll("§.", "").trim();
    }
}
