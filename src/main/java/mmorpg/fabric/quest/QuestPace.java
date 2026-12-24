package mmorpg.fabric.quest;

import mmorpg.core.Obj;
import mmorpg.core.Rules;

/**
 * 2026-12-24 퀘스트 진도 (사용자 "레벨업이 빨리 되는 이유중 하나가 퀘스트가 너무 빨리 밀어지는 것도 한몫 … 몬스터 잡는거를 늘리고 드랍 아이템 모으기도 늘리고 …
 * 퀘스트 진도 속도를 낮춰야 할듯"): 메인 이야기 (서장 ~ 4장 — StoryQuests) 와 나라 이야기 (5 ~ 7장 · 번개 · 바위 나라 — SideQuests.NATIONS) 의
 * 처치 · 모으기 수 × rules_more STORY_PACE (처치 kill · 모으기 collect). 연출 단계 (scene) 의 수는 그 연출이 정한 것이라 그대로.
 * 20 이상은 5 단위로 (37.5 → 40)
 */
public final class QuestPace {
    private QuestPace() {}

    private static final Obj CFG = Rules.get().root().objOrNull("STORY_PACE");

    /** 처치 수 */
    public static int kill(int n) {
        return scale(n, CFG == null ? 1 : CFG.numOr("kill", 1));
    }

    /** 모으기 수 */
    public static int collect(int n) {
        return scale(n, CFG == null ? 1 : CFG.numOr("collect", 1));
    }

    private static final String[] ONES = {"", "하나", "둘", "셋", "넷", "다섯", "여섯", "일곱", "여덟", "아홉"};
    private static final String[] ONES_C = {"", "한", "두", "세", "네", "다섯", "여섯", "일곱", "여덟", "아홉"};
    private static final String[] TENS = {"", "열", "스물", "서른", "마흔", "쉰", "예순", "일흔", "여든", "아흔"};

    /** 고유어 수 (1 ~ 99 — 열둘 · 스물다섯 · 서른, 그 밖은 숫자) */
    public static String word(int n) {
        if (n <= 0 || n >= 100) return String.valueOf(n);
        return TENS[n / 10] + ONES[n % 10];
    }

    /** 단위 앞의 고유어 수 (열두 마리 · 스무 개 · 스물다섯 개) */
    public static String counter(int n) {
        if (n <= 0 || n >= 100) return String.valueOf(n);
        if (n == 20) return "스무";
        return TENS[n / 10] + ONES_C[n % 10];
    }

    /** 퀘스트 글 (제목 · 받기 · 진행 · 끝) 의 {n} (수) · {nc} (단위 앞의 수) 를 그 퀘스트의 수로 */
    public static void fill(com.google.gson.JsonObject q, int count) {
        for (String k : new String[] {"title", "offer", "progress", "done"}) {
            if (!q.has(k) || !q.get(k).isJsonPrimitive()) continue;
            String t = q.get(k).getAsString();
            if (t.indexOf('{') < 0) continue;
            q.addProperty(k, t.replace("{nc}", counter(count)).replace("{n}", word(count)));
        }
    }

    static int scale(int n, double k) {
        if (n <= 0 || !(k > 0) || k == 1) return n;
        long v = Math.round(n * k);
        if (v >= 20) v = Math.round(v / 5.0) * 5;
        return (int) Math.max(1, Math.min(999, v));
    }
}
