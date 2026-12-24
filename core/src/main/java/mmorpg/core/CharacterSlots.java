package mmorpg.core;

import java.util.List;

/**
 * 2026-12-24 캐릭터 칸 (자바 전용 — 사용자 "처음 들어왔을떄 바로 서버로 들어가는게 아니라 캐릭터를 여러개 키울수 있게 하고 싶음" · 카드 "2칸 + 골드로 늘리기"):
 * 처음 free 칸이 열려 있고 그 뒤 칸은 앞에서부터 차례로 골드로 엶 (prices — 골드), 최대 max 칸. 수치는 rules_more.json CHARACTERS.
 */
public final class CharacterSlots {
    private CharacterSlots() {}

    public static Obj cfg() {
        return Rules.get().obj("CHARACTERS");
    }

    /** 최대 칸 (2 ~ 9) */
    public static int max() {
        return Math.max(2, Math.min(9, (int) cfg().num("max")));
    }

    /** 처음부터 열린 칸 (1 ~ max) */
    public static int free() {
        return Math.max(1, Math.min(max(), (int) cfg().num("free")));
    }

    /** 칸 slot (1부터) 을 여는 골드 — 처음 열린 칸 · 범위 밖이면 -1 */
    public static long price(int slot) {
        if (slot <= free() || slot > max()) return -1;
        List<Object> list = cfg().list("prices");
        int i = slot - free() - 1;
        if (i >= list.size() || !(list.get(i) instanceof Number n)) throw new IllegalStateException("CHARACTERS.prices[" + i + "] must be a gold amount");
        return Math.max(0, n.longValue());
    }

    /** 열린 칸 수를 범위 (free ~ max) 로 */
    public static int clamp(int unlocked) {
        return Math.max(free(), Math.min(max(), unlocked));
    }

    /** 다음에 열 칸 (모두 열렸으면 -1) */
    public static int next(int unlocked) {
        int u = clamp(unlocked);
        return u >= max() ? -1 : u + 1;
    }

    /** 이야기 진행 글: 메인 퀘스트 id (mq_c3_02 → "3장" · mq_c0_… → "서장") — 모르면 "" */
    public static String chapterOf(String questId) {
        if (questId == null || !questId.startsWith("mq_c")) return "";
        int us = questId.indexOf('_', 4);
        if (us < 0) return "";
        try {
            int c = Integer.parseInt(questId.substring(4, us));
            return c <= 0 ? "서장" : c + "장";
        } catch (NumberFormatException e) {
            return "";
        }
    }

    /** "3일 전" · "오늘" · "어제" (밀리초) */
    public static String ago(long then, long now) {
        if (then <= 0) return "";
        long d = Math.max(0, now - then) / 86_400_000L;
        if (d == 0) return "오늘";
        if (d == 1) return "어제";
        return d + "일 전";
    }
}
