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

    static void init() {
        StoryFlow.opening = StoryCuts::opening;
    }

    // ------------------------------------------------------------ 서장 「둥근 왕좌」 — 시민 회의 (첫 접속)

    /** 시민 회의 배우 (둥근 광장 둘레 — 높새는 북쪽에서 남쪽을 봄): 스킨 · 가는 팔 · 광장 가운데에서의 각도 (도) */
    static final Object[][] COUNCIL = {{"nopsae", false, 270.0}, {"citizen_a", false, 330.0}, {"citizen_b", true, 30.0}, {"citizen_c", false, 210.0},
        {"citizen_d", true, 150.0}};

    /**
     * 2026-12-21 서장 첫 장면 (대본 claude/quest-story-ch0-1.md 0-1): 한마당 둥근 광장 — 왕관을 쓴 시민 다섯이 둥글게 서서 다툼 → 길드장 높새 "정숙" →
     * 세계수에서 잎 하나가 떨어짐. 처음 들어온 사람이 마을 가까이 (200칸) 있을 때만 — 아니면 바로 then
     */
    static void opening(ServerPlayer p, Runnable then) {
        if (!(p.level() instanceof net.minecraft.server.level.ServerLevel level)) {
            then.run();
            return;
        }
        mmorpg.core.field.FieldTerrain t = mmorpg.fabric.field.FieldWorld.terrain();
        mmorpg.core.field.FieldPlan.Site town = t.plan().site("town");
        mmorpg.core.field.FieldPlan.Site tree = t.plan().site("tree");
        if (town == null || p.position().distanceTo(new net.minecraft.world.phys.Vec3(town.x(), p.getY(), town.z())) > 200) {
            then.run();
            return;
        }
        int g = t.plan().sea + 9;
        for (mmorpg.core.field.FieldTerrain.Plot pl : t.plots()) if (pl.id().equals("town")) g = pl.y();
        // 2026-12-23 한마당 (세계수가 마을 한가운데 — FieldCapital): 회의는 세계수 남쪽 둥근 왕좌 앞 (불의 돌길 곁 · 광장 돌 바닥 고리)
        boolean capital = mmorpg.core.field.FieldTerrain.treeInTown(t.plan());
        net.minecraft.world.phys.Vec3 C = new net.minecraft.world.phys.Vec3(town.x() + 0.5, g + 1, town.z() + 0.5 + (capital ? 40 : 0));
        net.minecraft.world.phys.Vec3 crown = tree == null ? C.add(0, 60, -200) : new net.minecraft.world.phys.Vec3(tree.x(), g + 70, tree.z());
        double R = 7.5;
        java.util.List<mmorpg.fabric.vanilla.RigActor> cast = new java.util.ArrayList<>();
        net.minecraft.world.phys.Vec3 nop = null;
        for (Object[] c : COUNCIL) {
            double a = Math.toRadians((Double) c[2]);
            net.minecraft.world.phys.Vec3 at = C.add(Math.cos(a) * R, 0, Math.sin(a) * R);
            float yaw = (float) Math.toDegrees(Math.atan2(-(C.x - at.x), C.z - at.z));
            cast.add(mmorpg.fabric.vanilla.RigActor.spawn(level, at, yaw,
                    new mmorpg.fabric.vanilla.RigActor.Look("/assets/rpg/textures/entity/god/" + c[0] + ".png", (Boolean) c[1], "rpg:vcos/crown", null, null)));
            if (c[0].equals("nopsae")) nop = at;
        }
        net.minecraft.world.phys.Vec3 N = nop;
        net.minecraft.world.phys.Vec3 nHead = N.add(0, 1.62, 0);
        net.minecraft.world.phys.Vec3 toC = C.subtract(N).normalize();
        int T1 = 110, T2 = 150, T3 = 90, T4 = 110;
        java.util.List<mmorpg.fabric.vanilla.Cutscene.Shot> shots = java.util.List.of(
                // 1 세계수의 우듬지에서 둥근 광장으로 내려옴
                new mmorpg.fabric.vanilla.Cutscene.Shot(C.add(0, 16, 30), C.add(0, 9, 22), crown, C.add(0, 1.2, 0), T1),
                // 2 둥글게 선 시민들 (둘레를 천천히 돎)
                mmorpg.fabric.vanilla.Cutscene.Shot.linear(C.add(-11, 3.2, 6), C.add(-6, 3.0, 11), C.add(0, 1.4, 0), C.add(0, 1.4, 0), T2),
                // 3 높새 가까이 ("정숙")
                new mmorpg.fabric.vanilla.Cutscene.Shot(nHead.add(toC.scale(3.0)).add(0.4, 0.1, 0), nHead.add(toC.scale(2.2)).add(0.2, 0.05, 0), nHead, nHead, T3),
                // 4 잎 하나 — 고개를 들어 세계수 쪽 하늘
                new mmorpg.fabric.vanilla.Cutscene.Shot(C.add(2, 2.2, 4), C.add(2, 2.4, 4), C.add(0, 6, -4), crown, T4));
        int a2 = T1, a3 = T1 + T2, a4 = T1 + T2 + T3;
        java.util.List<mmorpg.fabric.vanilla.Cutscene.Line> lines = java.util.List.of(
                new mmorpg.fabric.vanilla.Cutscene.Line(10, T1 - 6, null, "서장 · 세계수 아래\n한마당 — 둥근 광장의 시민 회의"),
                new mmorpg.fabric.vanilla.Cutscene.Line(a2 + 6, a2 + 52, "왕관 쓴 시민", "올해 곡물 값은 묶어 둬야 합니다!"),
                new mmorpg.fabric.vanilla.Cutscene.Line(a2 + 56, a2 + 100, "왕관 쓴 시민", "묶어요? 그럼 농부들은 뭘 먹고 삽니까!"),
                new mmorpg.fabric.vanilla.Cutscene.Line(a2 + 104, a2 + T2 - 4, "왕관 쓴 시민", "밭이 바깥부터 마른다는 말도 있던데…"),
                new mmorpg.fabric.vanilla.Cutscene.Line(a3 + 10, a3 + T3 - 6, "길드장 높새", "정숙. …다음 안건."),
                new mmorpg.fabric.vanilla.Cutscene.Line(a4 + 30, a4 + T4 - 4, "길드장 높새", "…이 철에 떨어질 잎이 아닌데."));
        // 다툼 소리 · 의사봉 · 떨어지는 잎 (잎은 세계수 쪽에서 카메라 앞으로)
        Tasks.later(a2 + 8, () -> SkillFx.playFor(p, "entity.villager.no", 1.0, 0.6));
        Tasks.later(a2 + 58, () -> SkillFx.playFor(p, "entity.villager.no", 0.85, 0.6));
        Tasks.later(a3 + 8, () -> SkillFx.playFor(p, "block.wood.place", 0.7, 1.0));
        for (int k = 0; k < T4; k += 3) {
            int kk = k;
            Tasks.later(a4 + k, () -> {
                double f = kk / (double) T4;
                net.minecraft.world.phys.Vec3 leaf = C.add(Math.sin(kk * 0.15) * 1.2, 8.5 - f * 6.5, -3 + f * 6);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.CHERRY_LEAVES, leaf.x, leaf.y, leaf.z, 1, 0.05, 0.05, 0.05, 0.0);
                if (kk % 9 == 0) level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, leaf.x, leaf.y, leaf.z, 1, 0.02, 0.02, 0.02, 0.0);
            });
        }
        Tasks.later(a4 + 24, () -> SkillFx.playFor(p, "block.amethyst_block.chime", 1.3, 0.8));
        mmorpg.fabric.vanilla.Cutscene.play(level, java.util.List.of(p), shots, lines, () -> {
            for (mmorpg.fabric.vanilla.RigActor r : cast) r.remove();
            then.run();
        });
        Tasks.later(T1 + T2 + T3 + T4 + 40, () -> {
            for (mmorpg.fabric.vanilla.RigActor r : cast) if (r.alive()) r.remove();
        });
    }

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
