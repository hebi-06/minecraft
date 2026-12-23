package mmorpg.core;

import java.util.Locale;

/**
 * 2026-12-23 보이는 숫자의 단위 (사용자 "종결 무기인데 공격력 53.2는 좀 아니라고 생각하긴 해 그냥 1XXXX 이렇게 해도 됨" · 카드 "내 체력까지 전부 ×250"):
 * 공격력 · 깡 공격력 · 피해 숫자 · 체력 (몹 · 보스 · 나) · 회복 · 보호막을 보일 때만 × {@link #HP}. 속의 셈 (피해 · 체력 · 회복) 은 그대로라 세기는 바뀌지 않음
 * (레바테인 +10 공격력 53.2 → 13,300 · 60렙 최대 체력 170 → 42,500).
 *
 * <p>규칙 UNITS.hp (자바 전용 rules_more — 대조 시험의 애드온 규칙에는 없어 1: 그때는 모든 글자가 예전 그대로).
 */
public final class Units {
    private Units() {}

    private static final Obj CFG = Rules.get().root().objOrNull("UNITS");

    /** 보이는 숫자 = 속 값 × HP (대조 시험 · 규칙이 없으면 1) */
    public static final double HP = CFG == null ? 1 : Math.max(1, CFG.numOr("hp", 1));

    /** 단위를 쓰는지 (1 이 아님) */
    public static boolean on() {
        return HP != 1;
    }

    /** 보이는 값 (속 값 × HP) */
    public static double hp(double v) {
        return Double.isFinite(v) ? v * HP : v;
    }

    /** 보이는 정수 (반올림) */
    public static long round(double v) {
        return Double.isFinite(v) ? Math.round(v * HP) : 0;
    }

    /** 보이는 글자 — 반올림 정수, 세 자리마다 쉼표 (13,300). 단위가 없으면 old (예전 글자) */
    public static String text(double v, String old) {
        return on() ? group(round(v)) : old;
    }

    /** 보이는 글자 — 단위가 없으면 소수 첫째 자리까지 (Js.str — 53.2) */
    public static String text(double v) {
        return text(v, Js.str(Js.round(v * 10) / 10));
    }

    /** 세 자리마다 쉼표 (−1,250 · 13,300) */
    public static String group(long n) {
        return String.format(Locale.ROOT, "%,d", n);
    }
}
