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
        if (q.id.equals(StoryQuests.stepId("c3", 11))) {
            // 밀물: 용궁에서 항구로 돌아옴 (물이 다시 차오름)
            Tasks.later(30, () -> {
                if (!p.isRemoved()) voyage(p, "npc_15", "§b밀물", "§7물이 다시 차오르고 — 항구로", () -> Quests.sceneStep(p, q.id, q.count));
            });
            return;
        }
        if (instant(q.id)) Tasks.later(20, () -> {
            if (!p.isRemoved()) Quests.sceneStep(p, q.id, q.count);
        });
    }

    /** 배 · 물길로 옮기는 이야기 자리 (단계 → {닿을 자리표, 큰 글, 작은 글}) */
    static String[] voyageOf(String id) {
        if (id.equals(StoryQuests.stepId("c2", 12))) return new String[] {"npc_15", "§f비요른의 항구", "§7서쪽 포구에서 배를 타고 바다 섬으로"};
        if (id.equals(StoryQuests.stepId("c3", 6))) return new String[] {"story_garden", "§b밀물 문", "§7물이 갈라지고 — 바다 밑 용궁으로"};
        if (id.equals(StoryQuests.stepId("c4", 1))) return new String[] {"npc_48", "§f눈꽃성", "§7북쪽 뱃길 — 얼음 바다를 건너"};
        return null;
    }

    /**
     * 배를 타고 옮김: 어두워짐 (실명 — 화면이 검게) · 물소리 · 제목 → 닿을 자리 앞으로 순간 이동 → 밝아짐. 끝나면 then (이야기 목표 채움).
     * 이야기의 배는 지도 (섬 열림) 와 상관없음 — 이야기가 데려감
     */
    static void voyage(ServerPlayer p, String mark, String title, String sub, Runnable then) {
        net.minecraft.world.phys.Vec3 to = StoryScenes.mark(mark);
        if (to == null || !(p.level() instanceof net.minecraft.server.level.ServerLevel level)) {
            then.run();
            return;
        }
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.BLINDNESS, 70, 0, false, false));
        SkillFx.playFor(p, "entity.boat.paddle_water", 0.8, 0.9);
        Notify.title(p, title, sub, 15, 50, 20);
        Tasks.later(25, () -> {
            if (p.isRemoved()) return;
            SkillFx.playFor(p, "ambient.underwater.enter", 1.0, 0.6);
            level.getChunk(net.minecraft.core.BlockPos.containing(to));
            p.stopRiding();
            p.teleportTo(level, to.x + 2, to.y, to.z + 2, java.util.Set.of(), p.getYRot(), 0F, true);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SPLASH, to.x + 2, to.y + 0.3, to.z + 2, 40, 1.2, 0.2, 1.2, 0.1);
            Tasks.later(20, () -> {
                if (p.isRemoved()) return;
                SkillFx.playFor(p, "entity.player.splash", 1.2, 0.5);
                then.run();
            });
        });
    }

    /** 목표를 채움 — 연출이 맡으면 true */
    static boolean onReady(ServerPlayer p, Quest q) {
        return false;
    }

    /** 자리에 닿음 — 연출을 틀면 true (끝나면 done) */
    static boolean onArrive(ServerPlayer p, Quest q, Runnable done) {
        String[] v = voyageOf(q.id);
        if (v != null) {
            voyage(p, v[0], v[1], v[2], done);
            return true;
        }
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
