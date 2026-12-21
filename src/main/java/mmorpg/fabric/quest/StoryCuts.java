package mmorpg.fabric.quest;

import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.skill.SkillFx;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2026-12-21 새 메인 이야기 서장 ~ 4장의 3인칭 연출 모음 (장마다 StoryCuts0 … — 대본 claude/quest-story-ch0-1.md · ch2 · ch3-4). 연출이 아직 없는 단계는
 * 받는 순간 · 자리에 닿는 순간 바로 채움 (이야기가 막히지 않게).
 */
public final class StoryCuts {
    private StoryCuts() {}

    static void init() {}

    /** 받으면 바로 채우는 이야기 단계 (연출 — 진주 · 밀물 · 두 옥좌 · 다섯째 기억) */
    static boolean instant(String id) {
        return id.equals(StoryQuests.stepId("c3", 9)) || id.equals(StoryQuests.stepId("c3", 11)) || id.equals(StoryQuests.stepId("c4", 3))
                || id.equals(StoryQuests.stepId("c4", 15));
    }

    /** 단계를 받음 */
    static void onAccepted(ServerPlayer p, Quest q) {
        if (instant(q.id)) Tasks.later(20, () -> {
            if (!p.isRemoved()) Quests.sceneStep(p, q.id, q.count);
        });
    }

    /** 목표를 채움 — 연출이 맡으면 true */
    static boolean onReady(ServerPlayer p, Quest q) {
        return false;
    }

    /** 자리에 닿음 — 연출을 틀면 true (끝나면 done) */
    static boolean onArrive(ServerPlayer p, Quest q, Runnable done) {
        return false;
    }

    /** 끝냄 */
    static void onFinished(ServerPlayer p, Quest q) {
        if (q.id.equals(StoryQuests.stepId("c0", 11))) {
            // 서장 끝 → 지도 안내 (연출 「성문 밖」 은 StoryCuts0)
            Tasks.later(40, () -> {
                if (p.isRemoved()) return;
                Notify.title(p, "§6서장 끝", "§71장 마른 밭의 왕", 10, 70, 20);
                SkillFx.playFor(p, "random.levelup", 0.9, 0.6);
                Notify.notify(p, "§b[지도] §fShift + F 메뉴의 §e지도§f에서 §e농장 섬§f을 누르면 이동합니다", 160);
            });
        }
    }
}
