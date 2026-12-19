package mmorpg.fabric.quest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import mmorpg.core.field.Blueprint;
import mmorpg.core.field.FieldBuild;
import mmorpg.core.field.FieldFire;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.BossKit;
import mmorpg.fabric.boss.BossSky;
import mmorpg.fabric.field.FieldWorld;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.mob.Monsters;
import mmorpg.fabric.mob.RpgMonster;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vanilla.Cutscene;
import mmorpg.fabric.vanilla.FarPanel;
import mmorpg.fabric.vanilla.RigActor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-19 5장 「물러서지 않는 불」 자리 연출 (사람이 그 자리에 가면 — claude/quest-story-ch5-7.md):
 * <ul>
 * <li>「방패 성벽」 (5-1 을 받은 사람이 큰 성벽 가까이 — 약 11초 · 흔들림 없음): 성벽 바깥 아래에서 위로 천천히 (수천 장의 방패 · 틈마다 불씨) → 성벽 꼭대기에서
 * 바다 쪽 · 제목 카드 "물러서지 않는 불의 나라". 한 번 (표 rpg_ch5_wall)</li>
 * <li>「불의 밤」 (5-3 — 질 수밖에 없는 장면 · 실제 싸움이 아님): 5-3 을 받은 사람이 성벽 위 (걷는 길 · 테라스) 에 오르면 그 사람에게만 밤 하늘 · 공허 도약충이
 * 성벽을 기어오름 (목표 수만큼 — 처치가 5-3 에 셈). 다 잡으면 (또는 잡아 둔 채 성벽에 오르면) 연출 — 남쪽 하늘이 붉어지고 불덩이가 바다를 건너옴 → 성벽 밖에
 * 불의 거인이 일어섬 · "불의 거인이 칼을 들리라" → 레바테인이 한 번 휘둘리자 성벽 한 줄이 무너짐 → 튕겨 나며 하늘이 돎 → "크게 돌아 전진!" → 족장의 천막에서
 * 깨어남 (가르둔 앞). 한 번 (표 rpg_ch5_night)</li>
 * </ul>
 * 배치는 그 사람 자리를 따라 (성벽 어디에 있든 카메라가 불러온 땅 안) — 성벽 호 (FieldFire WX · WZ · RI · RO · HALF · TOP · 요새 GX · GZ · GR).
 */
public final class Ch5Scenes {
    private Ch5Scenes() {}

    static final String SEEN_WALL = "rpg_ch5_wall";
    static final String SEEN_NIGHT = "rpg_ch5_night";
    static final String SEEN_MEMORY = "rpg_ch5_memory";
    /** 밤의 성벽: 한꺼번에 기어오른 도약충 수 · 부르는 틈 (틱) */
    static final int MAX_ALIVE = 5;
    static final int SPAWN_EVERY = 70;

    /** 밤의 성벽을 지키는 사람: 부른 도약충 · 다음 부를 틱 */
    static final class Watch {
        final List<UUID> mobs = new ArrayList<>();
        long next;
        boolean scene;
    }

    static final Map<UUID, Watch> WATCH = new HashMap<>();
    /** 5-7 을 끝낼 수 있게 된 틱 (큰 기억을 조금 뒤에) */
    static final Map<UUID, Long> MEMORY_READY = new HashMap<>();

    /** 큰 기억 뒤의 검은 틈 (그 사람 앞 — 추적자 무리 · 연 틱 · 자리) */
    static final class Rift {
        final List<UUID> mobs = new ArrayList<>();
        long start;
        Vec3 at;
    }

    static final Map<UUID, Rift> RIFT = new HashMap<>();
    /** 틈에서 기어오르는 공허 추적자 수 · 다 나오는 틱 · 이만큼 지나면 남은 것은 틈으로 돌아감 */
    static final int RIFT_MOBS = 5;
    static final int RIFT_OPEN = 100;
    static final int RIFT_TIME = 1200;

    /**
     * 영상 (VanillaProbe scene:ch5_wall · ch5_night · ch5_memory — 섬 맵 세계): 그 연출의 자리로 옮기고 100틱 뒤 (땅이 생기게) 틂 (퀘스트 · 물결 없이).
     * 옮긴 때부터 연출 끝까지의 틱 — 모르는 이름이면 0
     */
    public static int film(ServerPlayer p, String which) {
        ServerLevel level = p.level();
        switch (which) {
            case "ch5_wall" -> {
                Vec3 at = arc(FieldFire.RI - 24, 0.16, 0);
                int y = FieldWorld.terrain().surfaceAt((int) Math.floor(at.x), (int) Math.floor(at.z)) + 1;
                BossKit.teleport(p, new Vec3(at.x, y, at.z), arc(FieldFire.RO, 0.16, y + 10));
                Tasks.later(100, () -> wallScene(p));
                return 100 + 222;
            }
            case "ch5_night" -> {
                Vec3 at = arc(FieldFire.RI + FieldFire.T / 2, 0.2, FieldFire.TOP + 1);
                BossKit.teleport(p, at, arc(FieldFire.RO + 40, 0.2, FieldFire.TOP));
                Watch w = new Watch();
                w.scene = true;
                WATCH.put(p.getUUID(), w);
                Tasks.later(100, () -> nightScene(p, w));
                return 100 + 316;
            }
            case "ch5_memory" -> {
                Vec3 at = new Vec3(-112 + 4.5, 0, 4830 - 14);
                int y = FieldWorld.terrain().surfaceAt((int) Math.floor(at.x), (int) Math.floor(at.z)) + 1;
                for (FieldBuildMark m : marks()) if (m.id.equals("job_fire")) at = new Vec3(m.x, m.y, m.z + 3);
                BossKit.teleport(p, new Vec3(at.x, at.y > 0 ? at.y : y, at.z), new Vec3(-112, at.y + 1.6, 4830));
                Tasks.later(100, () -> memoryScene(p));
                // 뒤의 검은 틈 · 추적자 무리까지
                return 100 + 702 + 180;
            }
            default -> {
                return 0;
            }
        }
    }

    /** 섬 맵 자리표 (이름 · 자리) */
    record FieldBuildMark(String id, double x, double y, double z) {}

    static List<FieldBuildMark> marks() {
        List<FieldBuildMark> out = new ArrayList<>();
        for (Blueprint.Mark m : FieldBuild.build(FieldWorld.terrain()).marks()) out.add(new FieldBuildMark(m.id(), m.x(), m.y(), m.z()));
        return out;
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Ch5Scenes::tick);
    }

    static void tick(MinecraftServer server) {
        long now = Tasks.now();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Watch w = WATCH.get(p.getUUID());
            if (w != null) BossSky.show(p, 18000);
            if (now % 10 != 0) continue;
            try {
                Rift r = RIFT.get(p.getUUID());
                if (r != null) riftCheck(p, r, now);
                check(p, w, now);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[ch5] scene check {}", p.getName().getString(), e);
            }
        }
        if (now % 100 == 0) {
            WATCH.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
            RIFT.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        }
    }

    // ------------------------------------------------------------ 자리

    /** 성벽 호 가운데에서의 각 (남쪽 = 0 · 동쪽 +) */
    static double angleOf(Vec3 p) {
        return Math.atan2(p.x - FieldFire.WX, p.z - FieldFire.WZ);
    }

    /** 성벽 호의 반지름 r · 각 a 자리 (높이 y) */
    static Vec3 arc(double r, double a, double y) {
        return new Vec3(FieldFire.WX + r * Math.sin(a), y, FieldFire.WZ + r * Math.cos(a));
    }

    /** 성벽 위 (걷는 길 · 큰 문 요새 테라스) 에 서 있는지 */
    static boolean onWall(ServerPlayer p) {
        Vec3 v = p.position();
        if (v.y < FieldFire.TOP - 1 || v.y > FieldFire.TOP + 8) return false;
        if (Math.hypot(v.x - FieldFire.GX, v.z - FieldFire.GZ) <= FieldFire.GR) return true;
        double r = Math.hypot(v.x - FieldFire.WX, v.z - FieldFire.WZ);
        return r >= FieldFire.RI - 1 && r <= FieldFire.RO + 1 && Math.abs(angleOf(v)) <= FieldFire.HALF;
    }

    /** 큰 성벽 가까이 (안쪽 90칸 · 바깥 40칸 · 호 안) */
    static boolean nearWall(ServerPlayer p) {
        Vec3 v = p.position();
        if (v.y < 70 || v.y > 150) return false;
        double r = Math.hypot(v.x - FieldFire.WX, v.z - FieldFire.WZ);
        return r >= FieldFire.RI - 90 && r <= FieldFire.RO + 40 && Math.abs(angleOf(v)) <= FieldFire.HALF;
    }

    /** 연출을 놓을 각: 그 사람의 각 (끝 탑 · 요새 가운데를 조금 비킴) */
    static double stageAngle(ServerPlayer p) {
        double a = Math.max(-FieldFire.HALF + 0.06, Math.min(FieldFire.HALF - 0.06, angleOf(p.position())));
        double fort = (FieldFire.GR + 12) / FieldFire.RO;
        if (Math.abs(a) < fort) a = a < 0 ? -fort : fort;
        return a;
    }

    static String status(ServerPlayer p, int step) {
        Quest q = Quests.getQuest(SideQuests.nationId("ch5", step));
        return q == null ? "" : Quests.statusOf(p, q);
    }

    static boolean busy(ServerPlayer p) {
        return Cutscene.watching(p) || p.isSpectator() || !p.isAlive() || !FieldWorld.isField(p.level());
    }

    // ------------------------------------------------------------ 한 사람 살피기

    static void check(ServerPlayer p, Watch w, long now) {
        if (busy(p)) return;
        // 「2차 전직의 큰 기억」 (5-7 — 2차 전직을 하면 · 이미 했으면 받은 바로 뒤 — 전직 창 · 빛기둥이 끝나게 2초 뒤)
        if (!p.entityTags().contains(SEEN_MEMORY) && status(p, 7).equals("ready")) {
            long since = MEMORY_READY.computeIfAbsent(p.getUUID(), k -> now);
            if (now - since >= 40) {
                MEMORY_READY.remove(p.getUUID());
                p.addTag(SEEN_MEMORY);
                memoryScene(p);
                return;
            }
        } else MEMORY_READY.remove(p.getUUID());
        // 「방패 성벽」
        if (!p.entityTags().contains(SEEN_WALL) && nearWall(p)) {
            String s1 = status(p, 1);
            if (s1.equals("active") || s1.equals("ready")) {
                p.addTag(SEEN_WALL);
                wallScene(p);
                return;
            }
        }
        // 「불의 밤」
        if (p.entityTags().contains(SEEN_NIGHT)) {
            if (w != null) stopWatch(p, w);
            return;
        }
        String s3 = status(p, 3);
        boolean on = onWall(p);
        if (s3.equals("ready") && on) {
            if (w == null) {
                w = new Watch();
                WATCH.put(p.getUUID(), w);
            }
            w.scene = true;
            p.addTag(SEEN_NIGHT);
            nightScene(p, w);
            return;
        }
        if (!s3.equals("active")) {
            if (w != null && !w.scene) stopWatch(p, w);
            return;
        }
        if (w == null) {
            if (!on) return;
            w = new Watch();
            w.next = now + 30;
            WATCH.put(p.getUUID(), w);
            Notify.title(p, "§c밤의 성벽", "§7성벽을 기어오르는 공허 도약충을 막아라", 10, 50, 20);
            p.level().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.AMBIENT, 2F, 0.5F);
        }
        // 성벽에서 멀어지면 (60칸) 그만 (다시 오르면 처음부터)
        double r = Math.hypot(p.getX() - FieldFire.WX, p.getZ() - FieldFire.WZ);
        boolean away = !nearWall(p) || r < FieldFire.RI - 60 || p.getY() < FieldFire.TOP - 30;
        if (away) {
            stopWatch(p, w);
            return;
        }
        w.mobs.removeIf(id -> {
            Entity e = p.level().getEntity(id);
            return e == null || !e.isAlive();
        });
        if (now >= w.next && w.mobs.size() < MAX_ALIVE && on) {
            w.next = now + SPAWN_EVERY;
            for (int i = 0; i < 2 && w.mobs.size() < MAX_ALIVE; i++) {
                RpgMonster m = spawnClimber(p, i);
                if (m != null) w.mobs.add(m.getUUID());
            }
        }
    }

    static void stopWatch(ServerPlayer p, Watch w) {
        WATCH.remove(p.getUUID());
        for (UUID id : w.mobs) {
            Entity e = p.level().getEntity(id);
            if (e != null && e.isAlive()) e.discard();
        }
        w.mobs.clear();
    }

    /** 성벽 바깥 면을 기어올라 그 사람 둘레 걷는 길에 내려앉는 도약충 (요새 테라스면 테라스 가장자리) */
    static RpgMonster spawnClimber(ServerPlayer p, int i) {
        ServerLevel level = p.level();
        double side = (i == 0 ? 1 : -1) * (10 + BossKit.random() * 6);
        Vec3 at;
        if (Math.hypot(p.getX() - FieldFire.GX, p.getZ() - FieldFire.GZ) <= FieldFire.GR) {
            double a = BossKit.random() * Math.PI * 2;
            at = new Vec3(FieldFire.GX + Math.sin(a) * 24, FieldFire.TOP + 1, FieldFire.GZ + Math.cos(a) * 24);
        } else {
            double a = angleOf(p.position()) + side / (FieldFire.RI + FieldFire.T / 2);
            if (Math.abs(a) > FieldFire.HALF - 0.02) a = angleOf(p.position()) - side / (FieldFire.RI + FieldFire.T / 2);
            at = arc(FieldFire.RI + FieldFire.T / 2, a, FieldFire.TOP + 1);
        }
        // 바깥 면에서 솟아오름 (불티 · 공허 빛)
        Vec3 out = arc(FieldFire.RO + 1, angleOf(at), FieldFire.TOP - 6);
        SkillFx.fx(level, "rpg:ember", out, Opt.of("size", 2.0, "life", 0.8, "speed", 2.0, "color", new double[] {0.6, 0.2, 0.9}, "alpha", 0.9));
        float yaw = (float) Math.toDegrees(Math.atan2(-(p.getX() - at.x), p.getZ() - at.z));
        return Monsters.spawnAt(level, "void_leaper", at, yaw);
    }

    // ------------------------------------------------------------ 무스펠 먼 풍경 판

    /** 무스펠 먼 풍경 판 (tools/scenery_panels.py — rpg:scenery/muspel_far) · 폭 · 분화구 자리 (u · v — 왼쪽 · 가운데 · 오른쪽) */
    static final String MUSPEL = "scenery/muspel_far";
    static final double MUSPEL_W = 72;
    /** 눈에서 판까지 (클라이언트가 불러온 땅 안 — 시야 6청크 96칸에서도 보이게 · CI 영상 시안 3: 110칸에 세운 판이 안 보였음) */
    static final double MUSPEL_D = 80;
    static final double[][] MUSPEL_PEAKS = {{0.24, 0.50}, {0.52, 0.22}, {0.79, 0.44}};
    /** 바다 높이 (field.json seaLevel) · 바다가 끝나 보이는 거리 (시야 끝 안개 — 판 밑동을 그 줄에 앉힘) */
    static final double SEA = 63, HORIZON = 110;

    /** 무스펠 판 아래 가운데: 눈 eye 에서 d 쪽 dist 칸 — 판 밑동이 수평선 (바다가 끝나 보이는 줄) 에 앉게 */
    static Vec3 muspelBottom(Vec3 eye, Vec3 d, double dist) {
        Vec3 h = new Vec3(d.x, 0, d.z).normalize();
        return new Vec3(eye.x + h.x * dist, eye.y - dist * (eye.y - SEA) / HORIZON, eye.z + h.z * dist);
    }

    /** 그 사람에게만 무스펠 판을 세우고 (눈 eye · 쪽 d · dist 칸) after 틱 뒤에 치움 */
    static FarPanel muspel(ServerPlayer p, Vec3 eye, Vec3 d, double dist, int after) {
        FarPanel f = FarPanel.show(p, MUSPEL, muspelBottom(eye, d, dist), d.scale(-1), MUSPEL_W);
        Tasks.later(after, f::remove);
        return f;
    }

    // ------------------------------------------------------------ 「방패 성벽」

    static void wallScene(ServerPlayer p) {
        ServerLevel level = p.level();
        double a = stageAngle(p);
        Vec3 n = new Vec3(Math.sin(a), 0, Math.cos(a));
        Vec3 face = arc(FieldFire.RO, a, 0);
        // 성벽을 따라 큰 문 쪽 (가운데 각 0 쪽) · 2 컷 (사용자 "바다 쪽 컷: 주황 하늘과 바다만 — 밋밋함"): 바깥 면 곁 위에서 방패 면 · 성가퀴가 큰 문 쪽으로 멀어지고,
        // 바다 건너 수평선에 무스펠 (화산 셋 — 먼 풍경 판 · 대본 "성벽이 바다 건너 검은 화산섬을 보고 서 있다")
        Vec3 tw = new Vec3(Math.cos(a), 0, -Math.sin(a)).scale(a > 0 ? -1 : 1);
        Vec3 e0 = arc(FieldFire.RO + 3, a, FieldFire.TOP + 8);
        Vec3 e1 = e0.add(tw.scale(5)).add(0, 0.4, 0);
        Vec3 d = n.scale(0.75).add(tw).normalize();
        Vec3 dp = n.add(tw.scale(0.3)).normalize();
        Vec3 look = e0.add(d.scale(100)).add(0, -22, 0);
        List<Cutscene.Shot> shots = List.of(
                new Cutscene.Shot(new Vec3(face.x + n.x * 15, 97, face.z + n.z * 15), new Vec3(face.x + n.x * 14, 108, face.z + n.z * 14),
                        new Vec3(face.x, 96, face.z), new Vec3(face.x, 120, face.z), 110),
                new Cutscene.Shot(e0, e1, look, look.add(tw.scale(6)), 112));
        Tasks.later(102, () -> {
            if (!p.isRemoved()) muspel(p, e0, dp, MUSPEL_D, 140);
        });
        // 클라이언트는 몸 둘레 땅만 불러옴 (카메라는 몸과 떨어짐) — 성벽에서 멀면 연출 동안 몸을 성벽 위 걷는 길로 옮겼다가 끝나면 제자리
        Vec3 back = p.position();
        Vec3 backLook = back.add(Vec3.directionFromRotation(p.getXRot(), p.getYRot()));
        Vec3 stand = arc(FieldFire.RI + FieldFire.T / 2.0, a, FieldFire.TOP + 1);
        boolean moved = back.distanceTo(stand) > 24;
        if (moved) BossKit.teleport(p, stand, stand.add(n.scale(10)).add(0, 1.6, 0));
        Cutscene.play(level, List.of(p), shots, List.of(new Cutscene.Line(124, 220, null, "물러서지 않는 불의 나라\n방패 성벽")), () -> {
            if (moved && !p.isRemoved() && p.isAlive()) BossKit.teleport(p, back, backLook.add(0, 1.6, 0));
        });
        for (int t = 0; t < 220; t += 22) {
            int tt = t;
            Tasks.later(t, () -> {
                if (p.isRemoved()) return;
                level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.AMBIENT, 1.6F, tt % 44 == 0 ? 0.5F : 0.6F);
            });
        }
    }

    // ------------------------------------------------------------ 「불의 밤」

    static void nightScene(ServerPlayer p, Watch w) {
        ServerLevel level = p.level();
        for (UUID id : w.mobs) {
            Entity e = level.getEntity(id);
            if (e != null && e.isAlive()) e.discard();
        }
        w.mobs.clear();
        double a = stageAngle(p);
        Vec3 n = new Vec3(Math.sin(a), 0, Math.cos(a));
        Vec3 side = new Vec3(n.z, 0, -n.x);
        double ground = FieldWorld.terrain().surfaceAt((int) Math.floor(arc(FieldFire.RO + 26, a, 0).x), (int) Math.floor(arc(FieldFire.RO + 26, a, 0).z)) + 1;
        Vec3 land = arc(FieldFire.RO + 26, a + 0.02, ground);
        Vec3 eye = p.getEyePosition().add(n.scale(2)).add(0, 3, 0);
        Vec3 wallTop = arc(FieldFire.RO + 7, a - 0.04, FieldFire.TOP - 8);
        // 1 컷: 바다 건너 무스펠 (먼 풍경 판 — 성벽 위 그 사람 눈에서 바다 쪽 110칸) 의 화산 셋이 한꺼번에 터지고, 가운데 분화구에서 불덩이가 바다를 건너옴
        FarPanel far = muspel(p, eye, n, MUSPEL_D, 92);
        Vec3 toEye = n.scale(-1);
        Vec3[] craters = new Vec3[MUSPEL_PEAKS.length];
        for (int i = 0; i < craters.length; i++) craters[i] = far.at(MUSPEL_PEAKS[i][0], MUSPEL_PEAKS[i][1], toEye, 2);
        Vec3 c0 = craters[1];
        Vec3 c2 = land.add(0, 12, 0);
        Vec3 c1 = c0.add(c2).scale(0.5).add(0, 46, 0);
        // 3 컷: 성벽 밖 비스듬히 (거인 옆 · 성벽 면이 보이게) — 레바테인 한 번에 성벽 한 줄이 무너짐 (사용자 "거인 곁 낮은 컷" — 카메라가 거인 얼굴에 붙었음)
        Vec3 sc = land.add(side.scale(30)).add(n.scale(8));
        double sy = Math.max(ground, FieldWorld.terrain().surfaceAt((int) Math.floor(sc.x), (int) Math.floor(sc.z)) + 1) + 8;
        Vec3 side0 = new Vec3(sc.x, sy, sc.z);
        Vec3 side1 = side0.add(side.scale(-2.5)).add(0, -0.3, 0);
        Vec3 mid = land.add(n.scale(-13));
        Vec3 midLook = new Vec3(mid.x, (ground + 100) / 2.0 + 3, mid.z);
        List<Cutscene.Shot> shots = new ArrayList<>();
        // 1 성벽 위에서 바다 쪽 — 무스펠이 터지고 불덩이가 건너옴 (따라 내려봄)
        shots.add(new Cutscene.Shot(eye.add(0, 0.4, 0), eye.add(0, 0.6, 0), c0.add(0, 10, 0), land.add(0, 20, 0), 80));
        // 2 성벽 위에서 내려다봄 — 불길 속에서 거인이 일어섬
        shots.add(new Cutscene.Shot(wallTop, wallTop.add(side.scale(2)), land.add(0, 10, 0), land.add(0, 20, 0), 70));
        // 3 거인 옆 비스듬히 — 레바테인 한 번 · 성벽 한 줄
        shots.add(new Cutscene.Shot(side0, side1, midLook.add(0, 1, 0), midLook, 56));
        // 4 성벽 위 그 사람의 눈 — 불길이 덮치고 뒤로 밀려남 (사용자 "검을 휘두를 때 화면이 올라감" — 위로 들리지 않게 뒤 · 아래로)
        shots.add(new Cutscene.Shot(eye, eye.add(n.scale(-7)).add(0, -2, 0), land.add(0, 14, 0), land.add(0, 9, 0), 30));
        // 5 바닥에 누워 밤하늘 (전사들이 둘러멤 — 목소리)
        Vec3 lie = arc(FieldFire.RI - 6, a, p.getY() - 0.5);
        shots.add(new Cutscene.Shot(lie, lie.add(n.scale(-4)), lie.add(0, 30, 0).add(n.scale(-6)), lie.add(0, 30, 0).add(n.scale(-14)), 66));
        BedrockMob[] giant = new BedrockMob[1];
        Cutscene.play(level, List.of(p), shots, List.of(
                new Cutscene.Line(8, 60, "시그리드", "…남쪽 하늘이 붉어."),
                new Cutscene.Line(84, 148, null, "불의 거인이 칼을 들리라"),
                new Cutscene.Line(240, 272, "가르둔", "크게 돌아 전진!"),
                new Cutscene.Line(274, 302, "전사들", "크게 돌아 전진!")), () -> wake(p));
        // 무스펠이 터짐 (세 분화구 한꺼번에 · 그 뒤 잔불)
        double[] lavaC = {1.0, 0.45, 0.08};
        double[] lavaW = {1.0, 0.85, 0.5};
        Tasks.later(6, () -> {
            for (Vec3 c : craters) {
                SkillFx.fx(level, "rpg:fire_wall", c, Opt.of("size", 9.0, "life", 1.2, "color", lavaC, "alpha", 0.95));
                SkillFx.fx(level, "rpg:ember", c, Opt.of("size", 6.0, "life", 1.4, "speed", 6.0, "color", new double[] {1.0, 0.62, 0.2}, "alpha", 0.95));
                SkillFx.fx(level, "rpg:shock_ring", c, Opt.of("dir", toEye, "size", 12.0, "life", 0.8, "color", lavaC, "alpha", 0.9));
                mmorpg.fabric.rune.RuneKit.skyFlare(level, c, 22, lavaC, lavaW, Opt.of("life", 0.7));
            }
            SkillFx.play(level, "random.explode", p.position(), 0.5, 1.6);
            SkillFx.play(level, "ambient.weather.thunder", p.position(), 0.5, 1.0);
        });
        for (int t = 12; t <= 84; t += 6) {
            Tasks.later(t, () -> {
                for (Vec3 c : craters) SkillFx.fx(level, "rpg:ember", c, Opt.of("size", 3.5, "life", 1.0, "speed", 4.0, "color", new double[] {1.0, 0.55, 0.15}, "alpha", 0.9));
            });
        }
        // 불덩이 (1 컷) — 가운데 분화구에서 솟아 바다를 건너 내려앉는 자리로 (둥근 길)
        for (int t = 8; t <= 72; t += 2) {
            int tt = t;
            Tasks.later(t, () -> {
                double k = (tt - 8) / 64.0;
                double u = 1 - k;
                Vec3 at = c0.scale(u * u).add(c1.scale(2 * u * k)).add(c2.scale(k * k));
                SkillFx.fx(level, "rpg:fire_wall", at, Opt.of("size", 10.0 + k * 8, "life", 0.7, "color", lavaC, "alpha", 0.95, "spin", tt * 12.0));
                SkillFx.fx(level, "rpg:ember", at, Opt.of("size", 8.0, "life", 1.0, "speed", 4.0, "color", new double[] {1.0, 0.62, 0.2}, "alpha", 0.9));
                if (tt % 8 == 0) mmorpg.fabric.rune.RuneKit.skyFlare(level, at, 14 + k * 10, new double[] {1.0, 0.5, 0.1}, lavaW, Opt.of("life", 0.5));
            });
        }
        // 거인이 일어섬 (2 컷) — 수르트 엔티티 (싸움 없는 연출 배우)
        Tasks.later(74, () -> {
            float yaw = (float) Math.toDegrees(Math.atan2(n.x, -n.z));
            giant[0] = BossKit.spawn(level, "rpg:boss_surtr", land, yaw);
            if (giant[0] != null) giant[0].playAnimation("animation.rpg.boss.surtr.roar_hold", null, null);
            SkillFx.fx(level, "rpg:shock_ring", land.add(0, 0.2, 0), Opt.of("dir", Vec3.ZERO, "size", 14.0, "life", 0.9, "color", new double[] {1.0, 0.45, 0.08}, "alpha", 0.95));
            for (int i = 0; i < 8; i++) {
                double b = i * Math.PI / 4;
                SkillFx.fx(level, "rpg:fire_wall", land.add(Math.cos(b) * 6, 0, Math.sin(b) * 6), Opt.of("size", 5.0, "life", 1.6, "color", new double[] {1.0, 0.3, 0.05}, "alpha", 0.95));
            }
            SkillFx.play(level, "random.explode", p.position(), 0.6, 1.4);
        });
        // 레바테인 한 번 (3 컷) → 성벽 한 줄의 방패가 무너짐 (불 · 터짐 · 연기 — 그 사람 자리 둘레 줄 1)
        Tasks.later(158, () -> {
            if (giant[0] != null && giant[0].isAlive()) giant[0].playAnimation("animation.rpg.boss.surtr.sweep", null, null);
        });
        Tasks.later(184, () -> {
            for (int k = -6; k <= 6; k++) {
                Vec3 at = arc(FieldFire.RO + 0.5, a + k * 8.0 / FieldFire.RO, 100);
                SkillFx.fx(level, "rpg:bash_burst", at, Opt.of("dir", n, "size", 4.0, "life", 0.5, "color", new double[] {1.0, 0.45, 0.08}, "alpha", 0.95));
                SkillFx.fx(level, "rpg:dust", at, Opt.of("size", 5.0, "life", 1.4, "color", new double[] {0.32, 0.28, 0.26}, "alpha", 0.8));
            }
            SkillFx.play(level, "random.explode", p.position(), 0.5, 2.0);
            SkillFx.play(level, "random.anvil_land", p.position(), 0.6, 1.6);
        });
        Tasks.later(206, () -> {
            Vec3 front = eye.add(n.scale(3)).add(0, -0.5, 0);
            SkillFx.fx(level, "rpg:bash_burst", front, Opt.of("dir", n.scale(-1), "size", 5.0, "life", 0.5, "color", lavaC, "alpha", 1.0));
            SkillFx.fx(level, "rpg:fire_wall", eye.add(n.scale(4)), Opt.of("size", 7.0, "life", 0.9, "color", new double[] {1.0, 0.3, 0.05}, "alpha", 0.95));
            mmorpg.fabric.rune.RuneKit.skyFlare(level, eye.add(n.scale(5)), 9, lavaC, lavaW, Opt.of("life", 0.6));
            SkillFx.play(level, "random.explode", p.position(), 0.7, 1.6);
        });
        for (int t = 210; t <= 232; t += 3) {
            Tasks.later(t, () -> SkillFx.fx(level, "rpg:ember", eye.add(n.scale(2 + BossKit.random() * 3)).add(side.scale((BossKit.random() - 0.5) * 6)),
                    Opt.of("size", 2.5, "life", 0.8, "speed", 3.0, "color", new double[] {1.0, 0.55, 0.15}, "alpha", 0.95)));
        }
        Tasks.later(320, () -> {
            if (giant[0] != null) giant[0].discard();
        });
    }

    // ------------------------------------------------------------ 「2차 전직의 큰 기억」

    static final double[] WHITE = {1.0, 0.98, 0.92};
    static final double[] GOLD = {1.0, 0.8, 0.35};
    static final double[] DARK = {0.16, 0.06, 0.24};
    static final double[] BLACK = {0.04, 0.02, 0.06};

    /** 화면을 덮는 흰 빛 (카메라 바로 앞 — 흰 터짐 · 고리 · 섬광) */
    static void whiteOut(ServerLevel level, Vec3 eye, Vec3 f, double k) {
        Vec3 at = eye.add(f.scale(1.4));
        SkillFx.fx(level, "rpg:bash_burst", at, Opt.of("dir", f.scale(-1), "size", 4.0 * k, "life", 0.5, "color", WHITE, "alpha", 1.0));
        SkillFx.fx(level, "rpg:shock_ring", at, Opt.of("dir", f.scale(-1), "size", 3.0 * k, "life", 0.4, "color", WHITE, "alpha", 1.0));
        mmorpg.fabric.rune.RuneKit.skyFlare(level, eye.add(f.scale(3)), 6 * k, WHITE, WHITE, Opt.of("life", 0.6));
    }

    /**
     * 「2차 전직의 큰 기억」 (5-7 — 약 34초 · 얼굴은 빛으로 가림 · claude/quest-story-ch5-7.md): 그 사람의 눈 → 빛기둥과 불씨의 빛이 화면을 덮음 → 어둠 (검보라 안개 · 밤 —
     * 그 사람 머리 위 40칸 허공) · 쏟아지는 검은 것들 앞에 선 빛 하나 → 빛의 어깨 너머 — 금 간 눈이 빛을 봄 · 빛이 앞으로 나감 → 맞부딪침 · 하늘이 둘로 갈라짐 (느리게) →
     * 빛 가까이 — 빛에 금이 가고 조각이 떨어짐 → 하얗게 · "되찾은 힘이 몸에 맞는다" → 진짜 밤하늘 · 보는 이들의 눈 셋이 한꺼번에 뜸. 끝나면 [메인] 알림 (티아에게)
     */
    static void memoryScene(ServerPlayer p) {
        ServerLevel level = p.level();
        Vec3 eye0 = p.getEyePosition();
        float yaw = p.getYRot();
        Vec3 f = new Vec3(-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw)));
        Vec3 s = new Vec3(-f.z, 0, f.x);
        Vec3 v = new Vec3(p.getX(), Math.min(p.getY() + 110, level.getMaxY() - 20), p.getZ());
        Vec3 fig0 = v.add(f.scale(6)).add(0, -1.6, 0);
        Vec3 fig1 = v.add(f.scale(9.5)).add(0, -1.6, 0);
        Vec3 eyeAt = v.add(f.scale(14)).add(0, 1.8, 0);
        Vec3 meet = v.add(f.scale(11.5)).add(0, 0.4, 0);
        List<Cutscene.Shot> shots = List.of(
                // 1 그 사람의 눈 → 하얗게
                new Cutscene.Shot(eye0, eye0.add(f.scale(0.4)), eye0.add(f.scale(6)), eye0.add(f.scale(6)).add(0, 1.5, 0), 50),
                // 2 어둠 · 쏟아지는 검은 것들 앞의 빛
                new Cutscene.Shot(v.add(f.scale(-2.5)).add(0, 0.3, 0), v.add(f.scale(0.3)).add(0, 0.1, 0), v.add(f.scale(10)).add(0, 0.6, 0), v.add(f.scale(10)).add(0, 0.4, 0), 140),
                // 3 빛의 어깨 너머 — 금 간 눈 · 빛이 앞으로
                new Cutscene.Shot(v.add(f.scale(2.4)).add(s.scale(1.3)).add(0, 0.5, 0), v.add(f.scale(5.5)).add(s.scale(1.2)).add(0, 0.6, 0), eyeAt, eyeAt.add(0, 0.4, 0), 140),
                // 4 맞부딪침 · 하늘이 갈라짐 (넓게)
                new Cutscene.Shot(v.add(f.scale(-4)).add(s.scale(-2)).add(0, 2.2, 0), v.add(f.scale(-5)).add(s.scale(-2.5)).add(0, 2.8, 0), meet, meet.add(0, 3, 0), 140),
                // 5 빛 가까이 — 금 · 조각
                new Cutscene.Shot(fig1.add(f.scale(-2.4)).add(s.scale(0.9)).add(0, 1.6, 0), fig1.add(f.scale(-1.9)).add(s.scale(0.7)).add(0, 1.5, 0), fig1.add(0, 1.3, 0),
                        fig1.add(0, 1.0, 0), 80),
                // 6 하얗게
                new Cutscene.Shot(v, v.add(f.scale(0.2)), v.add(f.scale(6)), v.add(f.scale(6)), 50),
                // 7 진짜 밤하늘 — 보는 이들의 눈 셋
                new Cutscene.Shot(eye0, eye0.add(0, 0.3, 0), eye0.add(f.scale(4)).add(0, 30, 0), eye0.add(f.scale(5)).add(0, 32, 0), 100));
        Cutscene.play(level, List.of(p), shots, List.of(new Cutscene.Line(552, 600, null, "되찾은 힘이 몸에 맞는다")), () -> {
            BossKit.setBossFog(p, null, true);
            if (!p.isRemoved()) riftOpen(p);
        });
        // 밤 하늘 (장면 내내)
        for (int t = 0; t <= 700; t += 2) Tasks.later(t, () -> {
            if (!p.isRemoved()) BossSky.show(p, 18000);
        });
        // 1: 빛기둥 · 맥박 → 흰 빛
        SkillFx.fx(level, "rpg:fire_wall", p.position(), Opt.of("size", 3.0, "life", 2.4, "color", WHITE, "alpha", 0.9));
        for (int t = 0; t < 40; t += 10) {
            int tt = t;
            Tasks.later(t, () -> SkillFx.play(level, "random.levelup", p.position(), 0.5 + tt * 0.01, 0.8));
        }
        for (int t = 22; t <= 48; t += 3) {
            int tt = t;
            Tasks.later(t, () -> whiteOut(level, eye0, f, 0.6 + (tt - 22) / 26.0));
        }
        // 2: 어둠 (검보라 안개) · 빛 · 쏟아지는 검은 것들
        RigActor[] fig = new RigActor[1];
        Tasks.later(46, () -> {
            BossKit.setBossFog(p, "rpg:void_collapse", false);
            // 빛 사람 꼴 (사용자 "회색 마네킹처럼 보임"): 옷 · 얼굴 없는 흰 빛 몸 (tools/god_skins.py light_body) · 늘 밝게 · 금빛 테두리
            fig[0] = RigActor.spawn(level, fig0, yaw, new RigActor.Look("/assets/rpg/textures/entity/god/light_body.png", false, null, null, null).light(0xFFF8EC))
                    .outline(0xFFE2A0);
        });
        for (int t = 52; t <= 330; t += 3) {
            int tt = t;
            Tasks.later(t, () -> {
                double side = (BossKit.random() - 0.5) * 12;
                double up = (BossKit.random() - 0.3) * 6;
                Vec3 at = v.add(f.scale(12 + BossKit.random() * 4)).add(s.scale(side)).add(0, up, 0);
                SkillFx.fx(level, "rpg:dust", at, Opt.of("size", 3.5 + BossKit.random() * 3, "life", 1.6, "color", tt % 2 == 0 ? BLACK : DARK, "alpha", 0.95));
                SkillFx.fx(level, "rpg:ember", at.add(f.scale(-2)), Opt.of("size", 3.5, "life", 1.1, "speed", 4.0, "color", BLACK, "alpha", 0.95));
                if (tt % 9 == 0) SkillFx.fx(level, "rpg:dust", at.add(f.scale(-4)), Opt.of("size", 6.0, "life", 1.8, "color", DARK, "alpha", 0.85));
            });
        }
        // 빛 사람 꼴: 몸 둘레 흰 불티가 피어오르고 얼굴은 흰 빛에 가림 (깨질 때까지)
        for (int t = 50; t <= 534; t += 3) {
            int tt = t;
            Tasks.later(t, () -> {
                double k = Math.max(0, Math.min(1, (tt - 262) / 64.0));
                Vec3 at = new Vec3(fig0.x + (fig1.x - fig0.x) * k, fig0.y, fig0.z + (fig1.z - fig0.z) * k);
                Vec3 o = at.add((BossKit.random() - 0.5) * 0.9, 0.3 + BossKit.random() * 1.5, (BossKit.random() - 0.5) * 0.9);
                SkillFx.fx(level, "rpg:ember", o, Opt.of("size", 0.9, "life", 0.9, "speed", 0.7, "color", tt % 2 == 0 ? WHITE : GOLD, "alpha", 0.95));
                if (tt % 6 == 2) mmorpg.fabric.rune.RuneKit.skyFlare(level, at.add(0, 1.62, 0).add(f.scale(-0.3)), 0.9, WHITE, WHITE, Opt.of("life", 0.35));
            });
        }
        // 3: 금 간 눈이 뜸 (감음 → 반 → 뜸) · 금 · 빛이 앞으로
        Tasks.later(196, () -> SkillFx.fx(level, "rpg:rfx_skyeye", eyeAt, Opt.of("dir", f.scale(-1), "size", 9.0, "life", 6.6, "cell", 0.0, "frames", 4.0, "fps", 1.6,
                "color", new double[] {1.0, 0.9, 0.8}, "alpha", 1.0, "fade", 0.1)));
        Tasks.later(250, () -> mmorpg.fabric.rune.RuneKit.glowCrack(level, eyeAt.add(f.scale(-0.2)), 6.0, new double[] {0.6, 0.2, 0.9}, WHITE,
                Opt.of("dir", f.scale(-1), "life", 4.0, "grow", 0.2)));
        for (int t = 262; t <= 326; t += 2) {
            int tt = t;
            Tasks.later(t, () -> {
                if (fig[0] == null || !fig[0].alive()) return;
                double k = (tt - 262) / 64.0;
                fig[0].moveTo(new Vec3(fig0.x + (fig1.x - fig0.x) * k, fig0.y, fig0.z + (fig1.z - fig0.z) * k), yaw);
            });
        }
        // 4: 맞부딪침 · 하늘이 둘로 갈라짐 (느리게)
        Tasks.later(340, () -> {
            for (int i = 0; i < 3; i++) SkillFx.fx(level, "rpg:bash_burst", meet, Opt.of("dir", f.scale(-1), "size", 5.0 + i * 3, "life", 0.6, "color", i == 1 ? GOLD : WHITE, "alpha", 1.0));
            SkillFx.fx(level, "rpg:shock_ring", meet, Opt.of("dir", f.scale(-1), "size", 14.0, "life", 1.0, "color", WHITE, "alpha", 0.95));
            SkillFx.play(level, "random.explode", p.position(), 0.5, 1.5);
            SkillFx.play(level, "ambient.weather.thunder", p.position(), 0.6, 1.2);
        });
        Tasks.later(352, () -> mmorpg.fabric.rune.RuneKit.glowCrack(level, v.add(f.scale(15)).add(0, 4, 0), 10.0, WHITE, GOLD,
                Opt.of("dir", f.scale(-1), "life", 5.0, "grow", 1.6, "v", 1.0)));
        // 5: 빛에 금이 가고 조각이 떨어짐 → 깨짐
        Tasks.later(476, () -> mmorpg.fabric.rune.RuneKit.glowCrack(level, fig1.add(0, 1.2, 0).add(f.scale(-0.35)), 1.4, GOLD, WHITE, Opt.of("dir", f.scale(-1), "life", 2.0, "grow", 0.6)));
        for (int t = 488; t <= 540; t += 3) {
            int tt = t;
            Tasks.later(t, () -> {
                Vec3 at = fig1.add((BossKit.random() - 0.5) * 1.2, 0.4 + BossKit.random() * 1.6, (BossKit.random() - 0.5) * 1.2);
                SkillFx.fx(level, "rpg:ember", at, Opt.of("size", 1.4, "life", 0.9, "speed", 1.2, "color", WHITE, "alpha", 1.0));
                if (tt % 9 == 0) SkillFx.play(level, "random.glass", p.position(), 0.7 + BossKit.random() * 0.4, 1.0);
            });
        }
        Tasks.later(536, () -> {
            if (fig[0] != null) fig[0].remove();
            SkillFx.fx(level, "rpg:bash_burst", fig1.add(0, 1, 0), Opt.of("dir", f.scale(-1), "size", 3.0, "life", 0.5, "color", WHITE, "alpha", 1.0));
        });
        // 6: 하얗게 → 안개를 걷음
        for (int t = 548; t <= 590; t += 3) Tasks.later(t, () -> whiteOut(level, v, f, 1.3));
        Tasks.later(590, () -> BossKit.setBossFog(p, null, true));
        // 7: 보는 이들의 눈 셋이 한꺼번에 뜸 (아래를 봄)
        Tasks.later(612, () -> {
            Vec3 sky = eye0.add(f.scale(5)).add(0, 30, 0);
            for (int i = -1; i <= 1; i++) {
                Vec3 at = sky.add(s.scale(i * 9)).add(f.scale(Math.abs(i) * -2)).add(0, Math.abs(i) * -3, 0);
                SkillFx.fx(level, "rpg:rfx_skyeye", at, Opt.of("dir", new Vec3(0, -1, 0), "size", i == 0 ? 8.0 : 6.0, "life", 4.4, "cell", 0.0, "frames", 4.0,
                        "fps", 3.0, "color", new double[] {1.0, 0.95, 0.85}, "alpha", 1.0, "fade", 0.25));
            }
            SkillFx.play(level, "beacon.activate", p.position(), 0.5, 1.2);
        });
    }

    // ------------------------------------------------------------ 큰 기억 뒤 — 검은 틈

    static final double[] VIOLET = {0.6, 0.2, 0.9};

    /** 그 사람 앞 3 ~ 7칸의 빈 바닥 (발 · 머리 자리가 비고 아래가 막힘) — 없으면 그 사람 자리 */
    static Vec3 openSpot(ServerLevel level, Vec3 from, Vec3 f) {
        for (int d = 7; d >= 3; d--) {
            Vec3 c = from.add(f.scale(d));
            for (int dy = 1; dy >= -2; dy--) {
                BlockPos q = BlockPos.containing(c.x, from.y + 0.2 + dy, c.z);
                if (level.getBlockState(q).isAir() && level.getBlockState(q.above()).isAir()
                        && !level.getBlockState(q.below()).getCollisionShape(level, q.below()).isEmpty())
                    return new Vec3(c.x, q.getY(), c.z);
            }
        }
        return from;
    }

    /**
     * 큰 기억 뒤 바로 (claude/quest-story-ch5-7.md 5-7): 성벽 쪽에서 북이 울리고, 그 사람 앞 바닥에 검은 틈이 벌어져 공허 추적자 무리가 기어오름 · 화면 아래 "[메인] 2차
     * 스킬로 쓸어버리자". 다 잡거나 (또는 60초 · 멀리 가면) 틈이 닫히고 [메인] 티아에게
     */
    static void riftOpen(ServerPlayer p) {
        ServerLevel level = p.level();
        float yaw = p.getYRot();
        Vec3 f = new Vec3(-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw)));
        Vec3 at = openSpot(level, p.position(), f);
        Rift r = new Rift();
        r.start = Tasks.now();
        r.at = at;
        RIFT.put(p.getUUID(), r);
        // 성벽 쪽에서 북 (점점 빠르게)
        int[] beats = {0, 16, 30, 42, 52, 60, 66, 72};
        for (int i = 0; i < beats.length; i++) {
            int ii = i;
            Tasks.later(beats[i], () -> {
                if (!p.isRemoved()) level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.AMBIENT, 2F, ii % 2 == 0 ? 0.5F : 0.62F);
            });
        }
        // 바닥이 갈라짐 (검보라 금 · 검은 연기 · 공허 불티)
        Tasks.later(20, () -> {
            mmorpg.fabric.rune.RuneKit.glowCrack(level, at.add(0, 0.06, 0), 3.6, VIOLET, DARK, Opt.of("dir", new Vec3(0, 1, 0), "life", 5.0, "grow", 0.5));
            SkillFx.fx(level, "rpg:shock_ring", at.add(0, 0.2, 0), Opt.of("dir", Vec3.ZERO, "size", 7.0, "life", 0.8, "color", VIOLET, "alpha", 0.9));
            SkillFx.play(level, "random.explode", at, 0.6, 0.9);
        });
        for (int t = 24; t <= RIFT_OPEN + 40; t += 4) {
            Tasks.later(t, () -> {
                Vec3 o = at.add((BossKit.random() - 0.5) * 3, 0.3, (BossKit.random() - 0.5) * 3);
                SkillFx.fx(level, "rpg:dust", o, Opt.of("size", 2.2 + BossKit.random() * 1.5, "life", 1.4, "color", BLACK, "alpha", 0.9));
                SkillFx.fx(level, "rpg:ember", o, Opt.of("size", 1.6, "life", 0.9, "speed", 2.0, "color", VIOLET, "alpha", 0.9));
            });
        }
        // 추적자 무리가 틈에서 기어오름 (하나씩)
        for (int i = 0; i < RIFT_MOBS; i++) {
            int ii = i;
            Tasks.later(30 + i * 14, () -> {
                if (p.isRemoved() || RIFT.get(p.getUUID()) != r) return;
                double b = ii * 2.4;
                Vec3 m = at.add(Math.cos(b) * 1.3, 0, Math.sin(b) * 1.3);
                float my = (float) Math.toDegrees(Math.atan2(-(p.getX() - m.x), p.getZ() - m.z));
                RpgMonster mob = Monsters.spawnAt(level, "void_stalker", m, my);
                if (mob != null) r.mobs.add(mob.getUUID());
                SkillFx.fx(level, "rpg:bash_burst", m.add(0, 0.4, 0), Opt.of("dir", new Vec3(0, 1, 0), "size", 2.0, "life", 0.4, "color", VIOLET, "alpha", 0.9));
            });
        }
        Tasks.later(44, () -> {
            if (!p.isRemoved()) Notify.notify(p, "§6[메인] §f2차 스킬로 쓸어버리자", 160);
        });
    }

    /** 검은 틈: 다 잡으면 (또는 60초 · 64칸 밖) 닫힘 → [메인] 티아에게 */
    static void riftCheck(ServerPlayer p, Rift r, long now) {
        if (now - r.start < RIFT_OPEN) return;
        ServerLevel level = p.level();
        r.mobs.removeIf(id -> {
            Entity e = level.getEntity(id);
            return e == null || !e.isAlive();
        });
        boolean over = now - r.start > RIFT_TIME || p.position().distanceTo(r.at) > 64;
        if (!r.mobs.isEmpty() && !over) return;
        RIFT.remove(p.getUUID());
        for (UUID id : r.mobs) {
            Entity e = level.getEntity(id);
            if (e != null && e.isAlive()) {
                SkillFx.fx(level, "rpg:dust", e.position().add(0, 0.8, 0), Opt.of("size", 2.5, "life", 1.2, "color", BLACK, "alpha", 0.9));
                e.discard();
            }
        }
        // 틈이 닫힘 (흰 빛 · 금빛 고리)
        SkillFx.fx(level, "rpg:shock_ring", r.at.add(0, 0.2, 0), Opt.of("dir", Vec3.ZERO, "size", 6.0, "life", 0.7, "color", GOLD, "alpha", 0.9));
        SkillFx.fx(level, "rpg:bash_burst", r.at.add(0, 0.5, 0), Opt.of("dir", new Vec3(0, 1, 0), "size", 3.0, "life", 0.5, "color", WHITE, "alpha", 1.0));
        SkillFx.play(level, "beacon.deactivate", r.at, 1.2, 0.8);
        if (!p.isRemoved()) Notify.notify(p, "§6[메인] §f두 번째 힘이 깨어났다 §8· §7붉은 머리 티아에게 가자", 140);
    }

    /** 족장의 천막에서 깨어남 (가르둔 앞 — 어둠이 걷힘) */
    static void wake(ServerPlayer p) {
        WATCH.remove(p.getUUID());
        if (p.isRemoved()) return;
        Vec3 g = null;
        for (Blueprint.Mark m : FieldBuild.build(FieldWorld.terrain()).marks()) if (m.id().equals("npc_23")) g = new Vec3(m.x(), m.y(), m.z());
        if (g != null) BossKit.teleport(p, g.add(0, 0, -3), g.add(0, 1.6, 0));
        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0, false, false));
        Notify.notify(p, "§7…천막에서 눈을 떴다. §f가르둔§7과 말하자", 120);
    }
}
