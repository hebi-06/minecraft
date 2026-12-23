package mmorpg.core;

import java.util.List;

/**
 * 2026-12-23 룬 치명 계열 (rules_more RUNE_CRIT — 사용자 "룬 스킬중 접촉기가 아니면 치명타가 터지지않게 할거임 … BUT 무간참역(컨셉 때문에 예외),
 * 대지가르기 같은 애들은 터짐" · 카드 "물리 투사체는 터짐"): 치명이 터지는 계열은 families 에 적힌 것만 (무기 · 몸 · 거대한 무기로 치는 접촉기, 화살 · 던진 무기 ·
 * 바위 같은 물리 투사체, 예외 무간참역). 규칙이 없으면 (애드온 그대로의 대조 시험) 모두 터짐 — 예전 그대로
 */
public final class RuneCrit {
    private RuneCrit() {}

    private static Obj cfg() {
        return Rules.get().root().objOrNull("RUNE_CRIT");
    }

    /** 규칙이 있는지 */
    public static boolean enabled() {
        return cfg() != null;
    }

    /**
     * 그 계열의 룬 피해가 치명이 터지는지. family 는 계열 이름 또는 "계열:등급" (Tasks 꼬리표 꼴) — 규칙이 없거나 계열을 모르면 (null · 빈 글) true
     */
    public static boolean critOn(String family) {
        Obj c = cfg();
        if (c == null || family == null || family.isEmpty()) return true;
        int k = family.indexOf(':');
        String f = k < 0 ? family : family.substring(0, k);
        List<Object> fams = c.listOrNull("families");
        return fams == null || fams.contains(f);
    }
}
