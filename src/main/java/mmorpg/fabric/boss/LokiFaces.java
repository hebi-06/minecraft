package mmorpg.fabric.boss;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.quest.HelActors;
import mmorpg.fabric.rune.RuneMob;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vanilla.RigActor;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-27 로키 「아는 얼굴들」 (claude/quest-story-ch8.md 8-4 · claude/loki-raid.md — 레이드 2페이즈 25% · 8-4 무대 위 작은 기믹): 하랄 · 시그리드 · 하늬 · 헬의 모습
 * 넷이 무대 가장자리에서 가운데로 걸어옴. 하나가 진짜 로키 — 발밑 그림자가 갈고리 손 (분홍 갈고리 무늬). 진짜를 치면 이김 · 가짜를 치면 그 얼굴이 웃으며 연기로 흩어짐 ·
 * 가운데에 닿으면 짐. 그림자를 보는 사람 (seers — null 이면 모두 · 레이드는 한 사람 「진짜를 보는 눈」).
 * <ul>
 * <li>몸: 사람 셋은 {@link RigActor} (그 사람 스킨) · 헬은 {@link HelActors#hel} — 맞는 칸은 보이지 않는 소품 rpg:prop_loki_face (몸을 따라감)</li>
 * <li>싸움 안 (enc 가 있음): 맞는 칸을 그 싸움의 소품으로 (Bosses.addProp — 모듈 propHit 이 {@link #faceOf} 로 가름)</li>
 * <li>싸움 밖 (8-4 — enc 없음): 맞는 칸을 맞으면 ({@link ServerLivingEntityEvents#ALLOW_DAMAGE}) 피해 없이 {@link Run#hit} 에 그 얼굴 · 때린 사람</li>
 * </ul>
 */
public final class LokiFaces {
    private LokiFaces() {}

    public static final String FACE = "rpg:prop_loki_face";
    static final double[] PINK = {1.0, 0.36, 0.78};
    static final DustParticleOptions CLAW = new DustParticleOptions(0xFF4FC8, 1.3F);
    static final DustParticleOptions CLAW_DARK = new DustParticleOptions(0x3A0F4A, 1.6F);
    /** 사람 얼굴 셋 (스킨 · 이름) — 넷째는 헬 */
    static final String[][] PEOPLE = {{"/assets/rpg/textures/entity/god/haral.png", "하랄", "0"}, {"/assets/rpg/textures/entity/god/sigrid.png", "시그리드", "1"},
            {"/assets/rpg/textures/entity/god/hanui.png", "하늬", "1"}};

    /** 얼굴 하나: 몸 (사람 · 헬) · 맞는 칸 · 출발 · 지금 자리 · 진짜인지 · 사라졌는지 · 이름 */
    public static final class Face {
        RigActor rig;
        RuneMob hel;
        public BedrockMob hit;
        final Vec3 from;
        public Vec3 pos;
        public final boolean real;
        public boolean gone;
        public final String who;

        Face(Vec3 from, boolean real, String who) {
            this.from = from;
            this.pos = from;
            this.real = real;
            this.who = who;
        }
    }

    /** 한 판: 세계 · 가운데 · 얼굴들 · 시작 틱 · 걷는 틱 · 그림자를 보는 사람 (null = 모두) · 끝났는지 · 이겼는지 · 싸움 밖에서 맞은 얼굴 (한 번) */
    public static final class Run {
        public final ServerLevel level;
        public final Vec3 center;
        public final List<Face> faces = new ArrayList<>();
        public final long t0;
        public final int time;
        public final Set<UUID> seers;
        public final Bosses.Enc enc;
        public boolean done;
        public Boolean won;
        /** 싸움 밖: 맞은 얼굴 · 때린 사람 (살피는 쪽이 읽고 비움) */
        public Face hitFace;
        public ServerPlayer hitBy;

        Run(ServerLevel level, Vec3 center, int time, Set<UUID> seers, Bosses.Enc enc) {
            this.level = level;
            this.center = center;
            this.t0 = Tasks.now();
            this.time = Math.max(20, time);
            this.seers = seers;
            this.enc = enc;
        }

        public Face real() {
            for (Face f : faces) if (f.real) return f;
            return null;
        }
    }

    /** 싸움 밖의 판 (맞는 칸 UUID → 판) */
    static final Map<UUID, Run> LOOSE = new ConcurrentHashMap<>();
    private static boolean hooked;

    static void hook() {
        if (hooked) return;
        hooked = true;
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            Run r = LOOSE.get(entity.getUUID());
            if (r == null) return true;
            if (!r.done && r.hitFace == null && source.getEntity() instanceof ServerPlayer sp) {
                Face f = faceOf(r, entity);
                if (f != null && !f.gone) {
                    r.hitFace = f;
                    r.hitBy = sp;
                }
            }
            return false;
        });
    }

    static float yawOf(Vec3 f) {
        return (float) Math.toDegrees(Math.atan2(-f.x, f.z));
    }

    static Vec3 flat(Vec3 v) {
        double L = Math.hypot(v.x, v.z);
        return L < 1e-6 ? new Vec3(0, 0, 1) : new Vec3(v.x / L, 0, v.z / L);
    }

    /**
     * 시작: 가운데 center (바닥) 둘레 ring 칸에서 넷이 time 틱 동안 가운데로 걸어옴. seers = 그림자를 보는 사람 (null = 모두), enc = 싸움 (없으면 null — 싸움 밖)
     */
    public static Run start(ServerLevel level, Vec3 center, double ring, int time, Collection<UUID> seers, Bosses.Enc enc) {
        hook();
        Run r = new Run(level, center, time, seers == null ? null : new HashSet<>(seers), enc);
        double a0 = BossKit.random() * Math.PI * 2;
        int real = BossKit.rnd(0, 3);
        for (int i = 0; i < 4; i++) {
            double a = a0 + i * Math.PI / 2;
            Vec3 from = new Vec3(center.x + Math.cos(a) * ring, center.y, center.z + Math.sin(a) * ring);
            Vec3 face = flat(center.subtract(from));
            String who = i < 3 ? PEOPLE[i][1] : "헬";
            Face f = new Face(from, i == real, who);
            if (i < 3) {
                // 자세 없이 (옮기면 배우가 스스로 걸음 — RigActor walkPos)
                f.rig = RigActor.spawn(level, from, yawOf(face), new RigActor.Look(PEOPLE[i][0], "1".equals(PEOPLE[i][2]), null, null, null).bright());
            } else {
                f.hel = HelActors.hel(level, false, from, face, time + 60);
            }
            try {
                f.hit = BossKit.spawn(level, FACE, from, yawOf(face));
            } catch (RuntimeException e) {
                f.hit = null;
            }
            if (f.hit != null) {
                f.hit.setNameTag("§7" + who);
                if (enc != null) Bosses.addProp(enc, f.hit);
                else LOOSE.put(f.hit.getUUID(), r);
            }
            r.faces.add(f);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y + 1.2, from.z, 30, 0.4, 0.8, 0.4, 0.05);
        }
        BossKit.play(level, "entity.illusioner.prepare_mirror", center, 0.8, 1.2);
        return r;
    }

    /** 이 엔티티 (맞는 칸) 의 얼굴 (없으면 null) */
    public static Face faceOf(Run r, Entity e) {
        if (r == null || e == null) return null;
        for (Face f : r.faces) if (f.hit != null && f.hit.getUUID().equals(e.getUUID())) return f;
        return null;
    }

    /** 매 틱: 얼굴들을 가운데로 (가운데 2칸 앞에서 멈춤) · 그림자 · 남은 시간이 다 되면 false (짐) — 끝났으면 아무것도 안 함 */
    public static boolean tick(Run r, long now) {
        if (r == null || r.done) return true;
        double k = Math.min(1, (now - r.t0) / (double) r.time);
        for (Face f : r.faces) {
            if (f.gone) continue;
            Vec3 dir = flat(r.center.subtract(f.from));
            double total = Math.max(0, Math.hypot(r.center.x - f.from.x, r.center.z - f.from.z) - 2.0);
            f.pos = f.from.add(dir.scale(total * k));
            float yaw = yawOf(dir);
            if (f.rig != null && f.rig.alive()) f.rig.moveTo(f.pos, yaw);
            if (f.hel != null && f.hel.alive()) f.hel.place(f.pos);
            if (f.hit != null && !f.hit.isRemoved()) BossKit.teleport(f.hit, f.pos, f.pos.add(dir));
            if (now % 3 == 0) shadow(r, f, dir);
        }
        return k < 1;
    }

    /** 발밑 그림자: 진짜는 갈고리 손 (분홍 네 줄 · 검보라 손바닥) — 보는 사람에게만, 가짜는 둥근 그림자 (모두에게 같음 — 보지 못하는 사람에겐 넷 다 같아 보임) */
    static void shadow(Run r, Face f, Vec3 dir) {
        Vec3 c = new Vec3(f.pos.x, r.center.y + 0.06, f.pos.z);
        List<ServerPlayer> viewers = new ArrayList<>();
        for (ServerPlayer p : r.level.players()) if (p.distanceToSqr(c) < 64 * 64) viewers.add(p);
        for (ServerPlayer p : viewers) {
            boolean sees = r.seers == null || r.seers.contains(p.getUUID());
            if (!f.real || !sees) {
                r.level.sendParticles(p, CLAW_DARK, true, false, c.x, c.y + 0.05, c.z, 4, 0.35, 0.0, 0.35, 0);
                continue;
            }
            // 갈고리 손: 손바닥 + 앞으로 휜 손가락 넷 (분홍)
            Vec3 side = new Vec3(-dir.z, 0, dir.x);
            r.level.sendParticles(p, CLAW_DARK, true, false, c.x, c.y + 0.05, c.z, 6, 0.3, 0.0, 0.3, 0);
            for (int i = 0; i < 4; i++) {
                double s = (i - 1.5) * 0.42;
                for (int j = 1; j <= 4; j++) {
                    double fwd = 0.3 + j * 0.32;
                    double bend = j * j * 0.03 * Math.signum(s == 0 ? 1 : s);
                    Vec3 q = c.add(dir.scale(fwd)).add(side.scale(s + bend));
                    r.level.sendParticles(p, CLAW, true, false, q.x, q.y + 0.04, q.z, 1, 0, 0, 0, 0);
                }
            }
            SkillFx.fxFor(p, "rpg:tele_disc", c, Opt.of("dir", Vec3.ZERO, "size", 0.9, "life", 0.25, "color", PINK, "alpha", 0.7));
        }
    }

    /** 가짜 하나가 웃으며 연기로 흩어짐 */
    public static void pop(Run r, Face f) {
        if (f == null || f.gone) return;
        f.gone = true;
        Vec3 at = f.pos;
        r.level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1.0, at.z, 30, 0.4, 0.9, 0.4, 0.02);
        r.level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1.2, at.z, 20, 0.4, 0.8, 0.4, 0.05);
        BossKit.play(r.level, "entity.witch.celebrate", at, 1.1, 0.9);
        removeBody(r, f);
    }

    static void removeBody(Run r, Face f) {
        if (f.rig != null) f.rig.remove();
        if (f.hel != null) f.hel.discard();
        if (f.hit != null) {
            LOOSE.remove(f.hit.getUUID());
            if (r.enc != null) Bosses.dropProp(r.enc, f.hit);
            if (!f.hit.isRemoved()) f.hit.discard();
        }
    }

    /** 판을 닫음 (won = 이겼는지): 남은 얼굴들을 모두 거둠 */
    public static void close(Run r, boolean won) {
        if (r == null || r.done) return;
        r.done = true;
        r.won = won;
        for (Face f : r.faces) {
            if (!f.gone) {
                Vec3 at = f.pos;
                r.level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1.0, at.z, 16, 0.3, 0.8, 0.3, 0.02);
            }
            f.gone = true;
            removeBody(r, f);
        }
    }
}
