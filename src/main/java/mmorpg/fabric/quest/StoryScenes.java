package mmorpg.fabric.quest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import mmorpg.core.field.Blueprint;
import mmorpg.core.field.FieldBuild;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.field.FieldWorld;
import mmorpg.fabric.mob.Monsters;
import mmorpg.fabric.mob.RpgMonster;
import mmorpg.fabric.vanilla.Cutscene;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-21 새 메인 이야기 서장 ~ 4장의 자리 · 연출 (StoryFlow 의 훅): 이야기 자리 목표 (scene) 를 채우는 곳 · 물결 (풀린 힘의 허수아비 떼 · 약초 정원의 그렌델).
 * 장면마다의 3인칭 연출은 StoryCuts (장마다 채움 — 없으면 자리에 닿는 순간 바로 채움).
 */
public final class StoryScenes {
    private StoryScenes() {}

    /** 자리 목표: 단계 ID → {자리표, 닿는 거리} */
    record Spot(String mark, double radius) {}

    static final Map<String, Spot> SPOTS = new HashMap<>();
    /** 연출을 트는 중인 사람 (같은 연출을 두 번 틀지 않게) */
    static final Map<UUID, String> PLAYING = new HashMap<>();

    static void init() {
        SPOTS.put(StoryQuests.stepId("c2", 8), new Spot("story_ruins_mural", 5));
        SPOTS.put(StoryQuests.stepId("c2", 9), new Spot("story_ruins_altar", 4));
        SPOTS.put(StoryQuests.stepId("c2", 12), new Spot("story_west_port", 6));
        SPOTS.put(StoryQuests.stepId("c3", 6), new Spot("story_tide_boat", 5));
        SPOTS.put(StoryQuests.stepId("c3", 8), new Spot("story_garden", 12));
        SPOTS.put(StoryQuests.stepId("c4", 1), new Spot("story_tide_boat", 5));
        SPOTS.put(StoryQuests.stepId("c4", 13), new Spot("story_camp", 9));
        SPOTS.put(StoryQuests.stepId("c4", 16), new Spot("story_pass", 8));
        StoryFlow.scenePlace = StoryScenes::place;
        StoryFlow.sceneAccepted = StoryScenes::accepted;
        StoryFlow.sceneReady = StoryScenes::ready;
        StoryFlow.sceneFinished = StoryScenes::finished;
        ServerTickEvents.END_SERVER_TICK.register(StoryScenes::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> died(entity));
        StoryCuts.init();
    }

    // ------------------------------------------------------------ 자리

    private static Map<String, Vec3> marks;

    /** 섬 맵 자리표 (이름 → 자리 — 한 번 셈. 없으면 null) */
    public static Vec3 mark(String id) {
        if (marks == null) {
            Map<String, Vec3> m = new HashMap<>();
            for (Blueprint.Mark k : FieldBuild.build(FieldWorld.terrain()).marks()) m.put(k.id(), new Vec3(k.x(), k.y(), k.z()));
            marks = m;
        }
        return marks.get(id);
    }

    static String status(ServerPlayer p, String id) {
        Quest q = Quests.getQuest(id);
        return q == null ? "" : Quests.statusOf(p, q);
    }

    static boolean busy(ServerPlayer p) {
        return Cutscene.watching(p) || p.isSpectator() || !p.isAlive() || !FieldWorld.isField(p.level());
    }

    static double hdist(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    /** 길 안내 (이야기 자리 목표 · 첫 전직) */
    static Vec3 place(ServerPlayer p, Quest q) {
        if (p == null || q == null || !FieldWorld.isField(p.level())) return null;
        Spot s = SPOTS.get(q.id);
        if (s != null) return mark(s.mark());
        if (q.id.equals(StoryQuests.stepId("c1", 9))) return mark("job_farm");
        if (q.id.equals(StoryQuests.stepId("c0", 6))) return mark("dummy");
        if (q.id.equals(StoryQuests.stepId("c1", 10))) {
            Wave w = WAVES.get(p.getUUID());
            return w != null ? w.center : null;
        }
        return null;
    }

    // ------------------------------------------------------------ 훅

    /** 단계를 받음 */
    static void accepted(ServerPlayer p, Quest q) {
        String id = q.id;
        if (id.equals(StoryQuests.stepId("c0", 3))) tutor(p, id, 0, TheaterScenes.BOARD, TheaterScenes.MARKET);
        else if (id.equals(StoryQuests.stepId("c0", 4))) tutor(p, id, 0, TheaterScenes.TRAVEL, TheaterScenes.STATS);
        if (id.equals(StoryQuests.stepId("c1", 10))) {
            // 풀린 힘: 둘레에서 남은 허수아비 떼가 일어섬 (연출 뒤)
            Tasks.later(30, () -> startWave(p, q, "scarecrow", p.position(), 8, 4, 9));
            return;
        }
        StoryCuts.onAccepted(p, q);
    }

    /** 목표를 채움 — 연출이 맡으면 true (끝나면 StoryFlow.finishNow) */
    static boolean ready(ServerPlayer p, Quest q) {
        return StoryCuts.onReady(p, q);
    }

    /** 끝냄 */
    static void finished(ServerPlayer p, Quest q) {
        StoryCuts.onFinished(p, q);
    }

    // ------------------------------------------------------------ 틱 (자리 목표)

    static void tick(MinecraftServer server) {
        long now = Tasks.now();
        if (now % 10 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            try {
                check(p);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[story] scene check {}", p.getName().getString(), e);
            }
        }
        if (now % 20 == 0) waveTick(server);
    }

    static void check(ServerPlayer p) {
        if (busy(p) || PLAYING.containsKey(p.getUUID())) return;
        // 2026-12-27 서장 튜토리얼 단계가 받은 채로 비어 있으면 (예전 심부름 단계를 받아 둔 사람 · 받을 때 틀지 못함) 다시 틂
        Long tAt = TUTORING.get(p.getUUID());
        if (tAt == null || Tasks.now() - tAt > 900) for (int n = 3; n <= 4; n++) {
            String id = StoryQuests.stepId("c0", n);
            if (status(p, id).equals("active")) {
                if (n == 3) tutor(p, id, 0, TheaterScenes.BOARD, TheaterScenes.MARKET);
                else tutor(p, id, 0, TheaterScenes.TRAVEL, TheaterScenes.STATS);
                return;
            }
        }
        for (Map.Entry<String, Spot> e : SPOTS.entrySet()) {
            if (!status(p, e.getKey()).equals("active")) continue;
            Vec3 at = mark(e.getValue().mark());
            if (at == null || hdist(p.position(), at) > e.getValue().radius() || Math.abs(p.getY() - at.y) > 8) continue;
            Quest q = Quests.getQuest(e.getKey());
            if (q == null) continue;
            if (q.id.equals(StoryQuests.stepId("c3", 8))) {
                // 약초 정원: 그렌델 물결
                if (!WAVES.containsKey(p.getUUID())) startWave(p, q, "grendel", at, q.count, 3, 7);
                continue;
            }
            arrive(p, q);
            return;
        }
    }

    /** 2026-12-27 튜토리얼 장면을 트는 중인 사람 → 마지막으로 이어 간 틱 (서장 「모험가 수첩」 · 「섬과 섬 사이」 — 45초 넘게 멈췄으면 (나갔다 들어옴) 다시 틂) */
    static final Map<UUID, Long> TUTORING = new HashMap<>();

    /**
     * 2026-12-27 서장 튜토리얼 단계 (사용자 "쓸대없이 빵 돌리기 이런거 하지 말고 그냥 튜토리얼 보여주고 이런거 있다 이정도면"): 높새 앞에서 장면들을 차례로 틂
     * (이미 본 장면은 건너뜀 · 처음 보는 장면은 끝까지) → 다 끝나면 단계를 채움 (auto — 저절로 끝 · 다음 단계를 받음). 장면을 틀 수 없는 사람 (시험 서버 · 가짜
     * 플레이어 · 머리 없는 창) 은 2틱 뒤 바로 채움. 싸우는 중 · 다른 연출 · 창이 열린 동안은 1초마다 다시 (1분 넘으면 채움)
     */
    static void tutor(ServerPlayer p, String questId, int waited, String... scenes) {
        tutorFrom(p, questId, scenes, 0, waited);
    }

    private static void tutorFrom(ServerPlayer p, String questId, String[] scenes, int from, int waited) {
        if (p.isRemoved() || !status(p, questId).equals("active")) {
            TUTORING.remove(p.getUUID());
            return;
        }
        TUTORING.put(p.getUUID(), Tasks.now());
        int i = from;
        while (i < scenes.length && TheaterScenes.seen(p, scenes[i])) i++;
        boolean test = TheaterScenes.TESTS || mmorpg.fabric.ui.Forms.HEADLESS.contains(p.getUUID()) || "test-mock-player".equals(p.getName().getString());
        if (i >= scenes.length || test || waited > 1200) {
            Tasks.later(2, () -> {
                TUTORING.remove(p.getUUID());
                if (!p.isRemoved() && status(p, questId).equals("active")) Quests.sceneStep(p, questId, 1);
            });
            return;
        }
        int at = i;
        if (!TheaterScenes.calm(p) || !TheaterScenes.play(p, scenes[at], () -> Tasks.later(6, () -> tutorFrom(p, questId, scenes, at + 1, 0)))) {
            Tasks.later(20, () -> tutorFrom(p, questId, scenes, at, waited + 20));
        }
    }

    /** 자리에 닿음: 연출이 있으면 틀고 (끝나면 채움), 없으면 바로 채움 */
    static void arrive(ServerPlayer p, Quest q) {
        PLAYING.put(p.getUUID(), q.id);
        Runnable done = () -> {
            PLAYING.remove(p.getUUID());
            if (!p.isRemoved()) Quests.sceneStep(p, q.id, q.count);
        };
        if (!StoryCuts.onArrive(p, q, done)) done.run();
    }

    // ------------------------------------------------------------ 물결

    /** 한 사람의 물결: 부른 몬스터 · 남은 수 · 자리 */
    static final class Wave {
        final String questId;
        final String mob;
        final Vec3 center;
        final int max;
        final double rMin;
        final double rMax;
        final List<UUID> mobs = new ArrayList<>();
        int spawned;
        final int total;

        Wave(String questId, String mob, Vec3 center, int total, int max, double rMin, double rMax) {
            this.questId = questId;
            this.mob = mob;
            this.center = center;
            this.total = total;
            this.max = max;
            this.rMin = rMin;
            this.rMax = rMax;
        }
    }

    static final Map<UUID, Wave> WAVES = new HashMap<>();
    static final Map<UUID, UUID> WAVE_OWNER = new HashMap<>();

    /** 물결 시작: total 마리 (한꺼번에 max 까지) — center 둘레 rMin ~ rMax */
    static void startWave(ServerPlayer p, Quest q, String mob, Vec3 center, int total, int max, double rMax) {
        if (p.isRemoved()) return;
        Wave w = new Wave(q.id, mob, center, total, max, Math.min(3, rMax * 0.5), rMax);
        WAVES.put(p.getUUID(), w);
        for (int i = 0; i < max; i++) {
            int ii = i;
            Tasks.later(i * 8, () -> spawnWave(p, w, ii));
        }
    }

    static void spawnWave(ServerPlayer p, Wave w, int i) {
        if (p.isRemoved() || WAVES.get(p.getUUID()) != w || w.spawned >= w.total) return;
        ServerLevel level = p.level();
        double a = Math.PI * 2 * ((i * 0.618) % 1.0);
        double r = w.rMin + (w.rMax - w.rMin) * ((i * 0.37) % 1.0);
        Vec3 at = new Vec3(w.center.x + Math.cos(a) * r, w.center.y, w.center.z + Math.sin(a) * r);
        at = ground(level, at);
        float yaw = (float) Math.toDegrees(Math.atan2(-(p.getX() - at.x), p.getZ() - at.z));
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.5, at.z, 6, 0.3, 0.4, 0.3, 0.01);
        RpgMonster m = Monsters.spawnAt(level, w.mob, at, yaw);
        if (m == null) return;
        w.spawned++;
        w.mobs.add(m.getUUID());
        WAVE_OWNER.put(m.getUUID(), p.getUUID());
    }

    /** 그 자리의 땅 위 (위아래 8칸 안 — 없으면 그대로) */
    static Vec3 ground(ServerLevel level, Vec3 at) {
        net.minecraft.core.BlockPos.MutableBlockPos pos = new net.minecraft.core.BlockPos.MutableBlockPos();
        int x = (int) Math.floor(at.x);
        int z = (int) Math.floor(at.z);
        for (int dy = 6; dy >= -8; dy--) {
            int y = (int) Math.floor(at.y) + dy;
            pos.set(x, y, z);
            if (!level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir() && level.getBlockState(pos.above(2)).isAir()) {
                return new Vec3(at.x, y + 1, at.z);
            }
        }
        return at;
    }

    static void waveTick(MinecraftServer server) {
        if (WAVES.isEmpty()) return;
        for (Map.Entry<UUID, Wave> e : new ArrayList<>(WAVES.entrySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            Wave w = e.getValue();
            if (p == null || !status(p, w.questId).equals("active") || hdist(p.position(), w.center) > 80) {
                stopWave(server, e.getKey(), w);
                continue;
            }
            w.mobs.removeIf(id -> {
                Entity m = p.level().getEntity(id);
                boolean gone = m == null || !m.isAlive();
                if (gone) WAVE_OWNER.remove(id);
                return gone;
            });
            Quest q = Quests.getQuest(w.questId);
            int need = q == null ? 0 : (int) Math.max(0, q.count - Quests.progressOf(p, q));
            if (w.mobs.size() < Math.min(w.max, need) && w.spawned < w.total + 4) spawnWave(p, w, w.spawned);
        }
    }

    static void stopWave(MinecraftServer server, UUID who, Wave w) {
        WAVES.remove(who);
        ServerPlayer p = server.getPlayerList().getPlayer(who);
        for (UUID id : w.mobs) {
            WAVE_OWNER.remove(id);
            if (p == null) continue;
            Entity m = p.level().getEntity(id);
            if (m != null && m.isAlive()) m.discard();
        }
    }

    /** 물결 몬스터가 죽음 → 그 사람의 단계를 하나 셈 */
    static void died(LivingEntity e) {
        UUID who = WAVE_OWNER.remove(e.getUUID());
        if (who == null || !(e.level() instanceof ServerLevel level)) return;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(who);
        Wave w = WAVES.get(who);
        if (p == null || w == null) return;
        w.mobs.remove(e.getUUID());
        Quests.sceneStep(p, w.questId, 1);
        Quest q = Quests.getQuest(w.questId);
        if (q != null && Quests.statusOf(p, q).equals("ready")) stopWave(level.getServer(), who, w);
    }
}
