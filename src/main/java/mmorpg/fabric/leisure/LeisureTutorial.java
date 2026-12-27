package mmorpg.fabric.leisure;

import mmorpg.fabric.quest.TheaterScenes;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2026-12-27 낚시 · 채집 튜토리얼 연출 (사용자 "낚시랑 채집 튜토리얼도"): 처음 만날 때 먼저 틂 (TheaterScenes.firstThen — 처음엔 끝까지) — 낚시 = 어부에게 낚싯대를
 * 받았을 때 · 처음 던졌을 때, 채집 = 처음 반짝이는 지점을 눌렀을 때. 길라잡이 (quest.Pathfinder) 에도 알림.
 */
public final class LeisureTutorial {
    private LeisureTutorial() {}

    /** 어부에게서 첫 낚싯대 */
    static void firstRod(ServerPlayer sp) {
        mmorpg.fabric.Tasks.later(10, () -> {
            if (!sp.isRemoved()) TheaterScenes.firstThen(sp, TheaterScenes.FISHING, null);
        });
    }

    /** 어부와 말함 */
    static void metFisher(ServerPlayer sp) {
        mmorpg.fabric.quest.Pathfinder.mark(sp, "fisher");
    }

    /** 처음 던짐 (찌가 물에 닿음) — 장면을 틀었으면 true (그 던짐은 거둠) */
    static boolean firstCast(ServerPlayer sp) {
        return TheaterScenes.firstThen(sp, TheaterScenes.FISHING, null);
    }

    /** 처음 채집 지점을 누름 — 장면을 틀었으면 true (then = 끝난 뒤) */
    static boolean firstGather(ServerPlayer sp, Runnable then) {
        return TheaterScenes.firstThen(sp, TheaterScenes.GATHER, then);
    }
}
