package mmorpg.fabric.quest;

import java.util.List;
import java.util.Map;

/**
 * 2026-12-21 예전 프로토타입 「무기의 길」 진행 → 새 메인 이야기 (사용자 카드 "새 이야기로 바꿈 (Recommended)" — 새로 시작하는 사람은 서장부터, 이미
 * 진행한 사람은 한 만큼 새 장을 끝낸 것으로). 예전 18단계 · 31단계는 앞의 옮기기 (MainQuests.migrateMainState · migrateRState) 가 46단계 (sNN) 로
 * 바꿔 둔 뒤 부름. 처음 한 번 (표 {@link #KEY}) — 예전 기록은 지우지 않음.
 * <ul>
 * <li>무기의 길을 골랐으면 서장 끝 · 허수아비 킹 → 1장 · 거대 웜 → 2장 · 요르문간드 → 3장 · 이미르 (예전 이야기 끝) → 4장 끝</li>
 * <li>끝낸 장의 단계는 모두 끝낸 것으로 (보상은 다시 주지 않음). 진행 중이던 예전 단계는 버림 — 다음 장의 첫 단계부터</li>
 * </ul>
 * 마인크래프트 클래스를 쓰지 않음.
 */
public final class StoryMigrate {
    private StoryMigrate() {}

    /** 옮긴 기록 표시 */
    public static final String KEY = "_mig_story";

    /** 장을 끝낸 것으로 보는 예전 보스 (장 1 ~ 4 — 서장은 무기의 길을 고른 것) */
    static final List<String> CHAPTER_BOSS = List.of("scarecrow_king", "great_worm", "jormungandr", "ymir");

    /**
     * 옮기기 (처음 한 번 — 바꿨으면 끝낸 장 수 0 ~ 5, 이미 옮겼으면 −1). path = 고른 무기의 길 ("" = 아직), chose = 예전 무기 고르기를 끝냈는지
     */
    public static int migrate(Map<String, Quest.Entry> st, String path) {
        if (st.containsKey(KEY)) return -1;
        st.put(KEY, new Quest.Entry("d", 0, 1));
        boolean chose = MainQuests.isPath(path) || done(st, MainQuests.MAIN_CHOOSE);
        if (!chose) return 0;
        int chapters = 1;
        for (int i = 0; i < CHAPTER_BOSS.size(); i++) {
            int step = MainQuests.mainBossStep(CHAPTER_BOSS.get(i));
            if (step > 0 && MainQuests.isPath(path) && done(st, MainQuests.mainId(path, step))) chapters = i + 2;
        }
        // 예전 이야기를 끝까지 마쳤으면 (마지막 귀환) 모두
        if (MainQuests.isPath(path) && done(st, MainQuests.mainId(path, MainQuests.PATH_STEPS))) chapters = StoryQuests.CHAPTERS.size();
        for (int c = 0; c < chapters && c < StoryQuests.CHAPTERS.size(); c++) {
            for (String id : StoryQuests.chapterIds(StoryQuests.CHAPTERS.get(c).id())) {
                Quest.Entry e = st.get(id);
                if (!(e != null && e.c > 0)) st.put(id, new Quest.Entry("d", 0, 1));
            }
        }
        return chapters;
    }

    static boolean done(Map<String, Quest.Entry> st, String id) {
        Quest.Entry e = st.get(id);
        return e != null && e.c > 0;
    }
}
