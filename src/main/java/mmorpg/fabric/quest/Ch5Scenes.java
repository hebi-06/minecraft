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
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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
                check(p, w, now);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[ch5] scene check {}", p.getName().getString(), e);
            }
        }
        if (now % 100 == 0) WATCH.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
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

    // ------------------------------------------------------------ 「방패 성벽」

    static void wallScene(ServerPlayer p) {
        ServerLevel level = p.level();
        double a = stageAngle(p);
        Vec3 n = new Vec3(Math.sin(a), 0, Math.cos(a));
        Vec3 face = arc(FieldFire.RO, a, 0);
        Vec3 walk = arc(FieldFire.RI + FieldFire.T / 2, a - 0.05, FieldFire.TOP + 3);
        Vec3 sea0 = arc(FieldFire.RO + 160, a - 0.12, FieldFire.TOP - 20);
        Vec3 sea1 = arc(FieldFire.RO + 160, a + 0.06, FieldFire.TOP - 16);
        List<Cutscene.Shot> shots = List.of(
                new Cutscene.Shot(new Vec3(face.x + n.x * 17, 86, face.z + n.z * 17), new Vec3(face.x + n.x * 15, 101, face.z + n.z * 15),
                        new Vec3(face.x, 92, face.z), new Vec3(face.x, 119, face.z), 110),
                new Cutscene.Shot(walk, walk.add(0, 0.6, 0), sea0, sea1, 112));
        Cutscene.play(level, List.of(p), shots, List.of(new Cutscene.Line(124, 220, null, "물러서지 않는 불의 나라\n방패 성벽")), null);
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
        Vec3 eye = p.getEyePosition();
        Vec3 sky0 = arc(FieldFire.RO + 280, a - 0.05, FieldFire.TOP + 70);
        Vec3 wallTop = arc(FieldFire.RO + 2, a - 0.05, FieldFire.TOP + 6);
        Vec3 low = land.add(n.scale(20)).add(side.scale(12)).add(0, 4, 0);
        Vec3 faceRow = arc(FieldFire.RO, a, 100);
        List<Cutscene.Shot> shots = new ArrayList<>();
        // 1 성벽 위에서 남쪽 — 붉은 하늘 · 바다를 건너오는 불덩이
        shots.add(new Cutscene.Shot(eye.add(0, 0.4, 0), eye.add(0, 0.6, 0), sky0, land.add(0, 20, 0), 80));
        // 2 성벽 위에서 내려다봄 — 불길 속에서 거인이 일어섬
        shots.add(new Cutscene.Shot(wallTop, wallTop.add(side.scale(2)), land.add(0, 10, 0), land.add(0, 20, 0), 70));
        // 3 성벽 밖 낮은 데서 — 레바테인 한 번에 성벽 한 줄이 무너짐
        shots.add(new Cutscene.Shot(low, low.add(n.scale(3)), faceRow.add(0, 4, 0), faceRow, 65));
        // 4 튕겨 남 — 하늘과 불이 돎 (넷)
        for (int k = 0; k < 4; k++) {
            double b0 = a + Math.PI / 2 * k;
            double b1 = a + Math.PI / 2 * (k + 1);
            Vec3 e0 = eye.add(0, 2 + k * 2.5, 0);
            Vec3 e1 = eye.add(0, 2 + (k + 1) * 2.5, 0);
            shots.add(new Cutscene.Shot(e0, e1, e0.add(Math.sin(b0) * 10, 6 - k * 4, Math.cos(b0) * 10), e1.add(Math.sin(b1) * 10, 2 - k * 4, Math.cos(b1) * 10), 10));
        }
        // 5 바닥에 누워 밤하늘 (전사들이 둘러멤 — 목소리)
        Vec3 lie = arc(FieldFire.RI - 6, a, p.getY() - 0.5);
        shots.add(new Cutscene.Shot(lie, lie.add(n.scale(-4)), lie.add(0, 30, 0).add(n.scale(-6)), lie.add(0, 30, 0).add(n.scale(-14)), 66));
        BedrockMob[] giant = new BedrockMob[1];
        Cutscene.play(level, List.of(p), shots, List.of(
                new Cutscene.Line(8, 60, "시그리드", "…남쪽 하늘이 붉어."),
                new Cutscene.Line(84, 148, null, "불의 거인이 칼을 들리라"),
                new Cutscene.Line(258, 288, "가르둔", "크게 돌아 전진!"),
                new Cutscene.Line(290, 320, "전사들", "크게 돌아 전진!")), () -> wake(p));
        // 불덩이 (1 컷) — 하늘에서 내려앉는 자리로
        for (int t = 0; t <= 70; t += 2) {
            int tt = t;
            Tasks.later(t, () -> {
                double k = tt / 70.0;
                Vec3 at = new Vec3(sky0.x + (land.x - sky0.x) * k, sky0.y + (land.y + 12 - sky0.y) * k, sky0.z + (land.z - sky0.z) * k);
                SkillFx.fx(level, "rpg:fire_wall", at, Opt.of("size", 6.0 + k * 4, "life", 0.6, "color", new double[] {1.0, 0.45, 0.08}, "alpha", 0.95, "spin", tt * 12.0));
                if (tt % 6 == 0) SkillFx.fx(level, "rpg:ember", at, Opt.of("size", 5.0, "life", 0.9, "speed", 3.0, "color", new double[] {1.0, 0.62, 0.2}, "alpha", 0.9));
            });
        }
        // 거인이 일어섬 (2 컷) — 수르트 엔티티 (싸움 없는 연출 배우)
        Tasks.later(74, () -> {
            float yaw = (float) Math.toDegrees(Math.atan2(n.x, -n.z));
            giant[0] = BossKit.spawn(level, "rpg:boss_surtr", land, yaw);
            if (giant[0] != null) {
                giant[0].setInvulnerable(true);
                giant[0].playAnimation("animation.rpg.boss.surtr.roar_hold", null, null);
            }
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
        Tasks.later(330, () -> {
            if (giant[0] != null) giant[0].discard();
        });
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
