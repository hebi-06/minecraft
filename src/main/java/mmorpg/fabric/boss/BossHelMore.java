package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.Bosses.step;
import static mmorpg.fabric.boss.BossKit.disc;
import static mmorpg.fabric.boss.BossKit.fanMarks;
import static mmorpg.fabric.boss.BossKit.fighters;
import static mmorpg.fabric.boss.BossKit.hdist;
import static mmorpg.fabric.boss.BossKit.inFan;
import static mmorpg.fabric.boss.BossKit.lineMarks;
import static mmorpg.fabric.boss.BossKit.pair;
import static mmorpg.fabric.boss.BossKit.play;
import static mmorpg.fabric.boss.BossKit.random;
import static mmorpg.fabric.boss.BossKit.rnd;
import static mmorpg.fabric.boss.BossKit.showFaceText;
import static mmorpg.fabric.boss.BossKit.snd;
import static mmorpg.fabric.boss.BossKit.sound;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Obj;
import mmorpg.fabric.BedrockText;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.quest.HelActors;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneMob;
import mmorpg.fabric.rune.RuneProps;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vanilla.RigActor;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 2026-12-26 헬 덧붙임 (사용자 "보스들 새로운 패턴 만들라고 한거 넣엇음? 특히 헬이 너무 단순하다고 했었잖아" → 카드 넷 모두 + "망자의 저울같이 신박한 컨셉이면 좋겠음" →
 * 영상을 보고 "너무 밋밋한데 더 추가하자" → 카드 "새 패턴 더 추가 · 패턴 연계 · 겹쳐 쓰기 · 싸움터 연출" — 수치는 rules_more BOSSES.hel 의 scales · dance · giant · march ·
 * door · spears · combo · stage). 모듈은 {@link BossHel} 그대로 — 고르기 · 기억 (BossHel.M.more) · 틱 · 끝을 이 클래스로 넘김.
 * <ul>
 * <li>망자의 저울 (scales): 가운데 제단에서 금빛 저울이 솟고 금빛 원 안이 두 접시 (산 자 = 보랏빛 · 죽은 자 = 얼음빛 반쪽) · 모두의 머리 위 표식 — 저울대가 지금 무게대로 기욺
 * (제 표식이 아닌 접시에 선 사람이 있는 쪽이 내려감). 두 접시가 내리침: 원 밖 · 다른 접시 = 피해, 다른 표식이 선 접시의 맞는 사람도 crush 몫. 2페이즈는 90° 돌아 한 번 더</li>
 * <li>죽음의 춤 (dance — 2페이즈): 서로 다른 사람의 등 뒤에서 짧은 손톱 셋 — 자리마다 헬의 잔상 → 마지막에 모두의 발밑 망자의 손과 함께 잔상들이 같은 손톱을 다시</li>
 * <li>거대한 헬의 환영 — 망자의 선율 (giant): 필드 밖 거대한 헬 · 필드가 현 여덟 줄로 · 선율을 먼저 들려주고 같은 차례로 거대한 망자의 손이 홀수 · 짝수 줄을 번갈아 · 마지막
 * 화음은 금빛 두 줄만 남김</li>
 * <li>망자의 행렬 (march): 네 성문에서 등불을 든 길잡이가 이끄는 망자 행렬이 헬에게 걸어옴 (헬과 따로 — 그동안 헬은 다른 패턴) · 닿으면 회복 · 길잡이를 쓰러뜨리면 흩어짐</li>
 * <li>헬헤임의 문 (door): 필드 가장자리에 헬헤임의 문 — 열리면 문 쪽으로 끌려감 · 문지방은 피해 · 끝에 문짝이 쾅. 금빛 봉인 둘을 함께 밟으면 일찍 닫힘 (헬이 멈춤)</li>
 * <li>망자의 창 비 (spears): 하늘에서 망자의 창 세 차례 (모두의 자리 → 가운데 둘레 → 흩어짐) · 꽂힌 창은 남음 → 헬의 시선 — 꽂힌 창이 시선을 막고 부서짐</li>
 * <li>연계 · 겹쳐 쓰기 (combo): 사슬 → 손톱 · 굘 강 + 망자의 손 · (2페이즈) 장막 + 작은 망자의 손 · 안개 걸음 → 사슬 · 경계 + 창 비</li>
 * <li>싸움터 (stage): 하늘의 헬의 두 눈 · 담장 너머 지켜보는 망자 · 2페이즈 얼음 금 · 장막의 3D 망자의 손 (예전 장막이 영상에서 옅었음)</li>
 * </ul>
 * 화면은 흔들지 않음 (사용자 "화면 흔들림은 넣지마 멀미나"). 패턴 안내 글자는 BossKit.hint* 로만 (BOSS_HINTS), 카운트는 숫자만.
 */
public final class BossHelMore {
    private BossHelMore() {}

    static final double TAU = Math.PI * 2;
    static final Vec3 UP = new Vec3(0, 1, 0);
    static final Vec3 DOWN = new Vec3(0, -1, 0);
    /** 산 자 (헬의 산 쪽 — 보랏빛) · 죽은 자 (죽은 쪽 — 얼음빛): 헬헤임의 문 룬 · 헬 모델과 같은 두 색 */
    public static final double[] LIFE = {0.74, 0.42, 1.0};
    public static final double[] ICE = {0.5, 0.86, 1.0};
    public static final double[] RED = {1.0, 0.25, 0.2};
    static final double[] HEAL = {0.35, 1.0, 0.55};
    static final double[] GOLD_CORE = {1.0, 0.95, 0.72};
    static final double[] SPEAR_BONE = {0.84, 0.92, 1.0};
    /** 장막 안쪽 겹 (검보라 그늘) */
    static final double[] SHADOW = {0.16, 0.08, 0.3};

    /** 3D 조각 물체 (tools/vfx_shapes.py) · 아이템 모델 물체 (tools/vfx_hel.py — 한정 룬 헬헤임의 문) */
    static final String SCALE_POST = "hel_scale_post";
    static final String SCALE_BEAM = "hel_scale_beam";
    static final String SCALE_PAN = "hel_scale_pan";
    static final String SPEAR = "hel_spear";
    static final String GATE = "rpg:vfx/hel_gate";
    static final String DOOR_L = "rpg:vfx/hel_door_l";
    static final String DOOR_R = "rpg:vfx/hel_door_r";
    static final String PORTAL = "rpg:vfx/hel_portal";
    static final String HAND = "rpg:vfx/dead_hand";
    static final double[] GATE_GRIP = {8, -16, 8};
    static final double GATE_PX = 48;
    static final double[] HINGE_L = {-2, -16, 8};
    static final double[] HINGE_R = {18, -16, 8};
    static final double[] HAND_BASE = {8, -14, 8};
    static final double HAND_PX = 38;
    /** 저울대 고리 높이 (기둥 모델 164 px) · 접시 거리 (저울대 모델 ±104 px) · 접시 바닥 (고리 아래 3.45 칸) */
    static final double POST_PIVOT = 164 / 16.0;
    static final double PAN_ARM = 104 / 16.0;
    static final double PAN_DROP = 3.45;
    /** 창: 모델 길이 100 px · 크기 · 땅에 묻히는 칸 */
    static final double SPEAR_SCALE = 0.85;
    static final double SPEAR_BURY = 1.2;
    /** 2D 그림판 (묶음 el_hel — 한정 룬 헬헤임의 문과 같은 그림: 하늘의 두 눈 · 섬광) */
    static final String EYE_DEAD = "el_hel_eyed";
    static final String EYE_LIVE = "el_hel_eyel";
    static final String FLASH = "el_hel_flash";
    /** 망자의 행렬 (헬헤임의 망자 — tools/pc_bosses.py · tools/hel_dead_tex.py) */
    public static final String DEAD = "rpg:prop_hel_dead";
    static final String LABEL_TAG = "rpg_hel_dead_label";
    /** 지켜보는 망자 (6장 망자 사자 스킨 — 넋빛) */
    static final RigActor.Look CROWD_LOOK = new RigActor.Look("/assets/rpg/textures/entity/god/messenger.png", false, null, null, null).light(0x8ED6FF);
    /** 마지막 선율의 음 (줄마다 — 오음 음계) */
    static final double[] NOTE = {0.5, 0.56, 0.63, 0.75, 0.84, 1.0, 1.12, 1.26, 1.5, 1.68};

    /** 연계 (1페이즈 · 2페이즈) */
    public static final List<String> COMBO1 = List.of("chainClaw", "riverHands");
    public static final List<String> COMBO2 = List.of("chainClaw", "riverHands", "veilHands", "blinkChain", "divideSpears");

    // ------------------------------------------------------------ 기억

    /** 싸움의 덧붙인 기억 (BossHel.M.more): 틀 밖에서 도는 일 · 저울 · 행렬 · 문 · 거대한 환영 · 꽂힌 창 · 잔상 · 싸움터 · 바꾼 블록 */
    public static final class State {
        final List<Later> later = new ArrayList<>();
        public Scales scales;
        public final List<Column> columns = new ArrayList<>();
        public long marchEnd;
        public Door door;
        public Giant giant;
        public final List<Spear> spears = new ArrayList<>();
        public final List<RuneMob> echoes = new ArrayList<>();
        public Stage stage;
        public BossCurtain curtain2;
        final List<Vfx.Fx> fxs = new ArrayList<>();
        /** 이어 쓸 패턴 (연계 — 지금 틀이 끝나면 바로) */
        public String queued;
        public long queuedAt;
        public String lastCombo;
        public final ArenaEdits edits = new ArenaEdits();
    }

    record Later(long at, Bosses.StepFn fn) {}

    static State st(Bosses.Unit u) {
        BossHel.M m = BossHel.mem(u);
        return m == null ? null : m.more;
    }

    /** 틀 밖의 일 (겹쳐 쓰는 패턴 · 연출): dt 틱 뒤 fn — 모듈 틱이 부름 (싸움이 끝나면 버림) */
    static void later(Bosses.Unit u, int dt, Bosses.StepFn fn) {
        State s = st(u);
        if (s != null) s.later.add(new Later(Tasks.now() + Math.max(0, dt), fn));
    }

    // ------------------------------------------------------------ 도우미

    static Vec3 up(Vec3 v, double dy) {
        return new Vec3(v.x, v.y + dy, v.z);
    }

    static Vec3 add(Vec3 a, Vec3 d, double k) {
        return new Vec3(a.x + d.x * k, a.y + d.y * k, a.z + d.z * k);
    }

    static Vec3 unit(Vec3 v) {
        double L = v.length();
        return L < 1e-9 ? UP : v.scale(1 / L);
    }

    /** 모델 +X = n (가로) · +Y = 위 · +Z = n × 위 */
    static Quaternionf yawRot(Vec3 n) {
        Vec3 z = unit(n.cross(UP));
        return Vfx.basis(n, UP, z);
    }

    /** 손의 회전 (한정 룬 헬헤임의 문과 같음): 모델 +Y = 팔 (axis) · +Z = 손바닥이 보는 쪽 (palm — axis 에 수직으로 맞춤) */
    static Quaternionf handRot(Vec3 axis, Vec3 palm) {
        Vec3 y = unit(axis);
        Vec3 z = palm.subtract(y.scale(palm.dot(y)));
        if (z.length() < 1e-4) z = Math.abs(y.y) < 0.9 ? y.cross(UP) : new Vec3(1, 0, 0);
        z = unit(z);
        Vec3 x = unit(y.cross(z));
        return Vfx.basis(x, y, z);
    }

    /** 사람들 한가운데 (가로) */
    static Vec3 centroid(List<ServerPlayer> ps, Vec3 fallback) {
        if (ps.isEmpty()) return fallback;
        double x = 0;
        double z = 0;
        for (ServerPlayer p : ps) {
            x += p.getX();
            z += p.getZ();
        }
        return new Vec3(x / ps.size(), fallback.y, z / ps.size());
    }

    /** 가운데에서 사람들 반대쪽 (가로 단위 — 사람들이 가운데에 모였으면 아무 쪽) */
    static Vec3 awayFromParty(Bosses.Unit u) {
        Vec3 c = u.center;
        Vec3 cen = centroid(BossHel.targets(u), c);
        return hdist(cen, c) < 1.5 ? BossHel.dirOf(random() * TAU) : BossHel.dirTo(cen, c);
    }

    static void shuffle(List<?> l) {
        Collections.shuffle(l, new java.util.Random((long) (random() * 1e12)));
    }

    // ------------------------------------------------------------ 틱 · 끝

    /** 모듈 틱 (BossHel.tick — 헬이 틀 · 안개 속이어도) */
    static void tick(Bosses.Unit u, long now) {
        State s = st(u);
        if (s == null) return;
        if (!s.later.isEmpty()) {
            List<Later> due = new ArrayList<>();
            for (Iterator<Later> it = s.later.iterator(); it.hasNext();) {
                Later l = it.next();
                if (l.at() <= now) {
                    due.add(l);
                    it.remove();
                }
            }
            due.sort(Comparator.comparingLong(Later::at));
            for (Later l : due) {
                try {
                    l.fn().run(u, now);
                } catch (RuntimeException e) {
                    Mmorpg.LOG.warn("[mmorpg] hel later", e);
                }
            }
        }
        try {
            if (s.scales != null) scalesTick(u, s.scales, now);
            if (!s.columns.isEmpty()) marchTick(u, s, now);
            if (s.door != null) doorTick(u, s, s.door, now);
            if (!s.spears.isEmpty()) spearsTick(u, s, now);
            if (!s.echoes.isEmpty() && now % 4 == 0) {
                s.echoes.removeIf(e -> !e.alive());
                for (RuneMob e : s.echoes) BossHel.souls(u.dim, up(e.pos(), 1.2), 0.5, 2);
            }
            if (s.stage != null) stageTick(u, s.stage, now);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] hel more tick", e);
        }
    }

    /** 싸움 끝 · 쓰러짐: 모두 치우고 바꾼 블록을 되돌림 (여러 번 불러도 됨) */
    static void cleanup(Bosses.Enc enc) {
        State s = st(enc);
        if (s == null) return;
        s.later.clear();
        if (s.scales != null) s.scales.fx.end();
        s.scales = null;
        for (Column c : s.columns) for (Walker w : c.walkers) dropWalker(enc, w);
        s.columns.clear();
        if (s.door != null) s.door.fx.end();
        s.door = null;
        if (s.giant != null) {
            if (s.giant.actor != null) s.giant.actor.discard();
            s.giant.fx.end();
        }
        s.giant = null;
        for (Spear sp : s.spears) sp.fx.end();
        s.spears.clear();
        for (RuneMob e : s.echoes) e.discard();
        s.echoes.clear();
        if (s.curtain2 != null) s.curtain2.drop();
        s.curtain2 = null;
        for (Vfx.Fx f : s.fxs) f.end();
        s.fxs.clear();
        if (s.stage != null) stageEnd(s.stage);
        s.stage = null;
        s.edits.restore(enc.dim);
        s.queued = null;
    }

    // ------------------------------------------------------------ 고르기 (BossHel.pick 이 부름)

    /** 이 패턴을 지금 고를 수 있는지 (따로 도는 것이 이미 있으면 안 됨) */
    static boolean free(Bosses.Unit u, String id) {
        State s = st(u);
        return switch (id) {
            case "scales" -> s.scales == null;
            case "march" -> s.columns.isEmpty();
            case "door" -> s.door == null;
            case "giant" -> s.giant == null;
            default -> true;
        };
    }

    /** 패턴 하나 (시작했으면 true) */
    static boolean start(Bosses.Unit u, String id, long now, List<ServerPlayer> list) {
        if (id.startsWith("c:")) return comboAt(u, id.substring(2), now, list);
        return switch (id) {
            case "scales" -> scales(u, now, list);
            case "dance" -> dance(u, now, list);
            case "giant" -> giant(u, now, list);
            case "march" -> march(u, now, list);
            case "door" -> door(u, now, list);
            case "spears" -> spears(u, now, list);
            case "combo" -> combo(u, now, list);
            default -> false;
        };
    }

    /** 연계의 다음 패턴 (지금 틀이 끝나면 — BossHel.pick 이 먼저 봄) */
    static void queue(Bosses.Unit u, String id) {
        State s = st(u);
        s.queued = id;
        s.queuedAt = u.cast != null ? u.cast.until : Tasks.now();
    }

    /** 이어 쓸 패턴을 바로 */
    static boolean startQueued(Bosses.Unit u, String id, long now, List<ServerPlayer> list) {
        ServerPlayer t = BossHel.nearest(u, BossHel.targets(u), 999);
        switch (id) {
            case "claw" -> {
                if (t == null) return false;
                return BossHel.clawAt(u, BossHel.dirTo(BossHel.feetOf(u), t.position()));
            }
            case "chain" -> {
                if (BossHel.chain(u, now, list)) return true;
                if (t == null || hdist(t.position(), BossHel.feetOf(u)) < 0.5) return false;
                return BossHel.chainAt(u, List.of(BossHel.dirTo(BossHel.feetOf(u), t.position())));
            }
            default -> {
                return false;
            }
        }
    }

    // ------------------------------------------------------------ 망자의 저울

    /** 저울 한 판: 물체 · 가운데 · 산 자 쪽 방향 · 원 · 표식 · 판결 틱 · 몇 번째 */
    public static final class Scales {
        final Vfx.Fx fx;
        public final Vec3 c;
        public double ang;
        public final double ring;
        Vfx.Group post;
        Vfx.Group beam;
        Vfx.Group panL;
        Vfx.Group panD;
        double tilt;
        /** 사람 → 표식 (true = 산 자 · false = 죽은 자) */
        public final Map<UUID, Boolean> marks = new HashMap<>();
        public long judgeAt;
        public int round;
        public boolean last;
        final long t0;
        boolean slamming;

        Scales(Vfx.Fx fx, Vec3 c, double ang, double ring, long t0) {
            this.fx = fx;
            this.c = c;
            this.ang = ang;
            this.ring = ring;
            this.t0 = t0;
        }

        Vec3 n() {
            return BossHel.dirOf(ang);
        }

        Vec3 pivot() {
            return up(c, POST_PIVOT);
        }

        Quaternionf base() {
            return yawRot(n());
        }

        Quaternionf beamRot() {
            return base().mul(new Quaternionf().rotateZ((float) Math.toRadians(tilt)));
        }

        /** 저울대 끝 고리 (side +1 = 산 자 쪽) */
        Vec3 hook(int side) {
            Vector3f v = new Vector3f((float) (side * PAN_ARM), -0.5F, 0F);
            beamRot().transform(v);
            Vec3 p = pivot();
            return new Vec3(p.x + v.x, p.y + v.y, p.z + v.z);
        }

        /** 산 자 쪽 반쪽에 있는지 (가운데를 지나는 선의 + 쪽) */
        boolean lifeSide(Vec3 p) {
            Vec3 n = n();
            return (p.x - c.x) * n.x + (p.z - c.z) * n.z >= 0;
        }

        /** 접시 바닥이 땅에 닿는 고리 자리 (side 쪽 반쪽 가운데) */
        Vec3 ground(int side) {
            return up(add(c, n(), side * PAN_ARM), PAN_DROP);
        }

        void tiltTo(double deg, int ticks) {
            tilt = deg;
            beam.turn(beamRot(), ticks);
            if (!slamming) {
                panL.move(hook(1), ticks);
                panD.move(hook(-1), ticks);
            }
        }
    }

    public static boolean scales(Bosses.Unit u, long now, List<ServerPlayer> list) {
        if (BossHel.targets(u).isEmpty() || st(u).scales != null) return false;
        return scalesAt(u, random() * TAU);
    }

    /** 망자의 저울 한 번 (ang = 산 자 쪽 방향 — 사진첩 · 시험도 씀) */
    public static boolean scalesAt(Bosses.Unit u, double ang) {
        Obj d = u.def.obj("scales");
        BossHel.M m = BossHel.mem(u);
        State S = m.more;
        if (S.scales != null) return false;
        int jump = (int) d.num("jump");
        int wu = BossHel.windup(u, d.num("windup"));
        int second = BossHel.windup(u, d.num("second"));
        boolean twice = m.phase2;
        Vec3 c = BossHel.floorAt(u, u.center.x, u.center.z);
        int j1 = jump + wu;
        int j2 = j1 + 16 + second;
        int end = (twice ? j2 : j1) + 12;
        int total = end + 22;
        Vfx.Fx fx = RuneProps.fx(u.dim, c, total + 40);
        Scales G = new Scales(fx, c, ang, d.num("ring"), Tasks.now());
        S.scales = G;
        // 헬: 가운데 선 위 (제단 옆) 로 · 두 팔을 하늘로 (저울을 받쳐 듦) · 사람들 쪽을 봄
        Vec3 line = new Vec3(-G.n().z, 0, G.n().x);
        BossHel.startMove(u, add(c, line, 2.4), jump);
        Vec3 cen = centroid(BossHel.targets(u), c);
        m.body.want = BossHel.angOf(BossHel.dirTo(add(c, line, 2.4), cen));
        u.api.anim(u, "bridge_ready", null, BossHel.ATK, "0");
        sound(u, snd(u, "bridge"), c, 0.7, 1.2);
        BossHel.explain(u, "scales", "§b[보스] 망자의 저울: §f가운데에 저울이 솟고 머리 위에 표식이 붙습니다 — §d보랏빛 (산 자)§f 은 보랏빛 접시, §b얼음빛 (죽은 자)§f 은 얼음빛 접시로 (금빛 원 안). 한 사람이라도 다른 접시에 서면 그 접시 모두가 무거워집니다");
        // 저울이 땅속에서 솟음
        G.post = RuneProps.shape(fx, SCALE_POST, up(c, -12), G.base(), 1.0, BossHel.GOLD, ICE);
        G.beam = RuneProps.shape(fx, SCALE_BEAM, up(G.pivot(), -12), G.base(), 1.0, BossHel.GOLD, GOLD_CORE);
        G.panL = RuneProps.shape(fx, SCALE_PAN, up(G.hook(1), -12), G.base(), 1.0, BossHel.GOLD, LIFE);
        G.panD = RuneProps.shape(fx, SCALE_PAN, up(G.hook(-1), -12), G.base(), 1.0, BossHel.GOLD, ICE);
        fx.on(2, () -> {
            G.post.to(c, G.base(), 1.0, jump + 4);
            G.beam.to(G.pivot(), G.base(), 1.0, jump + 4);
            G.panL.to(G.hook(1), G.base(), 1.0, jump + 4);
            G.panD.to(G.hook(-1), G.base(), 1.0, jump + 4);
        });
        RuneKit.novaRing(u.dim, c, 1.0, 12, BossHel.GOLD, GOLD_CORE, Opt.of("life", 0.8));
        BossHel.souls(u.dim, c, 2.0, 16);
        List<Bosses.Step> steps = new ArrayList<>();
        steps.add(step(jump, (x, n) -> weigh(x, G, wu, false)));
        judgeSteps(steps, G, j1, twice);
        if (twice) {
            int t2 = j1 + 16;
            steps.add(step(t2, (x, n) -> {
                // 2페이즈: 저울이 90° 돌고 표식을 다시 나눔
                G.ang += Math.PI / 2;
                G.round = 1;
                G.slamming = false;
                G.tilt = 0;
                G.post.turn(G.base(), 10);
                G.beam.turn(G.beamRot(), 10);
                G.panL.to(G.hook(1), G.base(), 1.0, 10);
                G.panD.to(G.hook(-1), G.base(), 1.0, 10);
                Vec3 l2 = new Vec3(-G.n().z, 0, G.n().x);
                BossHel.startMove(x, add(G.c, l2, 2.4), 10);
                x.api.anim(x, "bridge_ready", null, BossHel.ATK, "0");
                weigh(x, G, second, true);
            }));
            judgeSteps(steps, G, j2, false);
        }
        steps.add(step(end, (x, n) -> {
            G.judgeAt = Long.MAX_VALUE;
            for (Vfx.Group g : List.of(G.post, G.beam, G.panL, G.panD)) g.move(up(g.pos(), -12), 16);
            BossHel.souls(x.dim, G.c, 2.0, 10);
            sound(x, snd(x, "rise"), G.c, 0.6, 1);
            x.api.anim(x, "bridge_rec", null, BossHel.ATK, null);
        }));
        steps.add(step(end + 18, (x, n) -> {
            State xs = st(x);
            if (xs.scales == G) xs.scales = null;
            G.fx.end();
        }));
        u.api.cast(u, "scales", total, steps);
        return true;
    }

    /** 표식을 나누고 반쪽 · 원 예고 (ticks 틱 — 판결까지) */
    static void weigh(Bosses.Unit u, Scales G, int ticks, boolean again) {
        G.judgeAt = Tasks.now() + ticks;
        G.marks.clear();
        List<ServerPlayer> ps = new ArrayList<>(BossHel.targets(u));
        shuffle(ps);
        int lifeN = ps.size() == 1 ? (random() < 0.5 ? 1 : 0) : (ps.size() + (random() < 0.5 ? 1 : 0)) / 2;
        for (int i = 0; i < ps.size(); i++) G.marks.put(ps.get(i).getUUID(), i < lifeN);
        Vec3 n = G.n();
        Vec3 c = G.c;
        double R = G.ring;
        BossHel.areaMarks(u, c, R, ticks, LIFE, (x, z) -> x * n.x + z * n.z > BossHel.GRID * 0.3);
        BossHel.areaMarks(u, c, R, ticks, ICE, (x, z) -> x * n.x + z * n.z < -BossHel.GRID * 0.3);
        disc(u.dim, c, R, ticks, BossHel.GOLD, Opt.of("fill", false, "alpha", 0.95));
        Vec3 line = new Vec3(-n.z, 0, n.x);
        lineMarks(u.dim, add(c, line, -R), add(c, line, R), 0.7, ticks, BossHel.GOLD);
        for (int i = 0; i < 12; i++) {
            double b = i * TAU / 12;
            RuneKit.rfx2(u.dim, "rays", new Vec3(c.x + Math.cos(b) * R, c.y, c.z + Math.sin(b) * R), Opt.of("size", 1.1, "life", ticks / 20.0, "alpha", 0.85, "fade", 0.3),
                    BossHel.GOLD, GOLD_CORE, new int[] {0, 1}, 0.9);
        }
        // 접시 위 빛기둥 (그쪽 색) · 표식이 붙는 소리
        for (int side : new int[] {1, -1}) {
            Vec3 pc = add(c, n, side * PAN_ARM);
            SkillFx.beam(u.dim, pc, up(pc, 6), side > 0 ? LIFE : ICE, Opt.of("half", 0.5, "thick", 0.3, "life", 0.8, "alpha", 0.8, "fade", 0.5));
        }
        for (ServerPlayer p : ps) {
            boolean life = G.marks.get(p.getUUID());
            mark(u, p, life, 0.9);
            BossHel.souls(u.dim, p.position(), 0.4, 4);
        }
        play(u.dim, "block.amethyst_block.resonate", c, again ? 0.8 : 0.6, 1.2);
        play(u.dim, "block.bell.use", c, 0.5, 0.8);
        // 카운트 (숫자만 — 표식 색)
        for (int k = 3; k >= 1; k--) {
            int kk = k;
            later(u, ticks - kk * 20, (x, now) -> {
                Scales g = st(x).scales;
                if (g != G) return;
                for (ServerPlayer p : BossHel.targets(x)) {
                    Boolean mk = G.marks.get(p.getUUID());
                    if (mk != null) showFaceText(p, (mk ? "§d§l" : "§b§l") + kk, Opt.of("dist", 2.4, "up", 0.45));
                }
                play(x.dim, snd(x, "tick"), G.c, 0.6 + (3 - kk) * 0.2, 1);
            });
        }
    }

    /** 머리 위 표식 (산 자 = 보랏빛 · 죽은 자 = 얼음빛) */
    static void mark(Bosses.Unit u, ServerPlayer p, boolean life, double life2) {
        Vec3 h = new Vec3(p.getX(), p.getY() + p.getBbHeight() + 0.85, p.getZ());
        SkillFx.fx(u.dim, "rpg:skill_rune", h, Opt.of("dir", UP, "size", 0.95, "life", life2, "color", life ? LIFE : ICE, "alpha", 0.95));
        u.dim.sendParticles(life ? ParticleTypes.WITCH : ParticleTypes.SOUL_FIRE_FLAME, h.x, h.y + 0.2, h.z, 2, 0.15, 0.1, 0.15, 0.01);
    }

    /** 판결 단계: 3틱 앞 두 접시가 내려오기 시작 → 판결 (back = 한 번 더 — 접시를 다시 매닮) */
    static void judgeSteps(List<Bosses.Step> steps, Scales G, int at, boolean back) {
        steps.add(step(at - BossHel.LEAD - 2, (x, n) -> x.api.anim(x, "hands", null, BossHel.ATK, "0")));
        steps.add(step(at - 3, (x, n) -> {
            G.slamming = true;
            G.panL.move(G.ground(1), 3);
            G.panD.move(G.ground(-1), 3);
        }));
        steps.add(step(at, (x, n) -> judge(x, G)));
        if (back) {
            steps.add(step(at + 8, (x, n) -> {
                G.panL.move(G.hook(1), 8);
                G.panD.move(G.hook(-1), 8);
            }));
        }
    }

    /** 판결: 원 밖 · 다른 접시 = 피해, 다른 표식이 선 접시의 맞는 사람 = 피해 × crush */
    static void judge(Bosses.Unit u, Scales G) {
        Obj d = u.def.obj("scales");
        double dmg = d.num("damage");
        double crush = d.num("crush");
        G.judgeAt = Long.MAX_VALUE;
        boolean intrLife = false;
        boolean intrDeath = false;
        List<ServerPlayer> ps = BossHel.targets(u);
        for (ServerPlayer p : ps) {
            Boolean mk = G.marks.get(p.getUUID());
            if (mk == null || hdist(p.position(), G.c) > G.ring + 0.2) continue;
            boolean side = G.lifeSide(p.position());
            if (side != mk) {
                if (side) intrLife = true;
                else intrDeath = true;
            }
        }
        for (ServerPlayer p : ps) {
            Boolean mk = G.marks.get(p.getUUID());
            if (mk == null) continue;
            boolean in = hdist(p.position(), G.c) <= G.ring + 0.2;
            boolean side = G.lifeSide(p.position());
            Vec3 out = BossHel.dirTo(G.c, p.position());
            if (!in || side != mk) {
                BossHel.hit(u, p, dmg, out.x * 0.5, out.z * 0.5, 0.6);
                BossHel.souls(u.dim, p.position(), 0.6, 8);
            } else if (side ? intrLife : intrDeath) {
                BossHel.hit(u, p, dmg * crush, out.x * 0.3, out.z * 0.3, 0.4);
            }
        }
        // 두 접시가 내리침: 접시 색 터짐 (다른 표식이 선 접시는 붉게)
        for (int side : new int[] {1, -1}) {
            boolean bad = side > 0 ? intrLife : intrDeath;
            double[] col = bad ? RED : side > 0 ? LIFE : ICE;
            Vec3 pc = add(G.c, G.n(), side * PAN_ARM);
            RuneKit.novaRing(u.dim, pc, 1.2, G.ring * 0.7, col, BossHel.PALE, Opt.of("life", 0.7));
            SkillFx.fx(u.dim, "rpg:bash_burst", up(pc, 1.2), Opt.of("dir", UP, "size", 4.5, "life", 0.5, "color", col, "alpha", 0.9));
            SkillFx.fx(u.dim, "rpg:shock_ring", up(pc, 0.1), Opt.of("dir", Vec3.ZERO, "size", G.ring * 0.55, "life", 0.6, "color", col, "alpha", 0.95));
            for (int i = 0; i < 8; i++) {
                double a = i * TAU / 8 + random() * 0.3;
                BossHel.souls(u.dim, new Vec3(pc.x + Math.cos(a) * 3.5, pc.y, pc.z + Math.sin(a) * 3.5), 0.6, 4);
            }
        }
        boolean level = !intrLife && !intrDeath;
        if (level) RuneKit.novaRing(u.dim, up(G.pivot(), -0.5), 0.8, 5, BossHel.GOLD, GOLD_CORE, Opt.of("life", 0.7));
        sound(u, snd(u, "heavy"), G.c, 0.8, 1.4);
        play(u.dim, level ? "block.bell.resonate" : "block.anvil.land", G.c, level ? 1.0 : 0.6, 1);
        G.tilt = 0;
        G.beam.turn(G.beamRot(), 6);
    }

    /** 매 틱 (판결 전): 머리 위 표식 · 발밑 고리 (제 접시면 그 색, 아니면 붉게) · 저울대가 지금 무게대로 기욺 */
    static void scalesTick(Bosses.Unit u, Scales G, long now) {
        if (now >= G.judgeAt || G.slamming && now < G.judgeAt) {
            if (G.slamming && now >= G.judgeAt) G.slamming = false;
            return;
        }
        long k = now - G.t0;
        if (k % 2 != 0) return;
        int intrL = 0;
        int intrD = 0;
        for (ServerPlayer p : BossHel.targets(u)) {
            Boolean mk = G.marks.get(p.getUUID());
            if (mk == null) continue;
            boolean in = hdist(p.position(), G.c) <= G.ring;
            boolean side = G.lifeSide(p.position());
            if (in && side != mk) {
                if (side) intrL++;
                else intrD++;
            }
            if (k % 4 == 0) disc(u.dim, p.position(), 1.1, 4, in && side == mk ? (mk ? LIFE : ICE) : RED, Opt.of("fill", false, "alpha", 0.95));
            if (k % 10 == 0) mark(u, p, mk, 0.55);
        }
        double want = Math.max(-21, Math.min(21, (intrD - intrL) * 7.0));
        if (intrL + intrD > 0) want += Math.sin(k * 0.45) * 2.5;
        if (Math.abs(want - G.tilt) > 0.6 && k % 4 == 0) G.tiltTo(want, 4);
    }

    // ------------------------------------------------------------ 죽음의 춤 (2페이즈)

    public static boolean dance(Bosses.Unit u, long now, List<ServerPlayer> list) {
        List<ServerPlayer> pool = new ArrayList<>(BossHel.targets(u));
        if (pool.isEmpty()) return false;
        shuffle(pool);
        return danceAt(u, pool);
    }

    static void hide(Bosses.Unit x) {
        BossHel.M m = BossHel.mem(x);
        m.vanished = true;
        x.immune = true;
        if (BossHel.ok(x.boss)) x.boss.setInvisible(true);
    }

    static void show(Bosses.Unit x) {
        BossHel.M m = BossHel.mem(x);
        m.vanished = false;
        x.immune = false;
        if (BossHel.ok(x.boss)) x.boss.setInvisible(false);
    }

    /** 죽음의 춤 한 번 (order = 손톱을 받을 차례 — 사람이 적으면 되풀이) */
    public static boolean danceAt(Bosses.Unit u, List<ServerPlayer> order) {
        if (order.isEmpty()) return false;
        Obj d = u.def.obj("dance");
        BossHel.M m = BossHel.mem(u);
        State S = m.more;
        int count = (int) d.num("count");
        int vanish = (int) d.num("vanish");
        int wu = BossHel.windup(u, d.num("windup"));
        int gap = (int) d.num("gap");
        int echo = BossHel.windup(u, d.num("echo"));
        double reach = d.num("reach");
        double cone = d.num("cone");
        double radius = d.num("radius");
        double behind = d.num("behind");
        double dmg = d.num("damage");
        List<ServerPlayer> ord = List.copyOf(order);
        Vec3[] apex = new Vec3[count];
        Vec3[] dirs = new Vec3[count];
        RuneMob[] ghosts = new RuneMob[count];
        List<Vec3> spots = new ArrayList<>();
        m.body.want = null;
        Vec3 f0 = BossHel.feetOf(u);
        u.api.anim(u, "vanish", null, BossHel.ATK, "0");
        BossHel.souls(u.dim, f0, 1.0, 14);
        sound(u, snd(u, "vanish"), f0, 0.7, 1);
        BossHel.explain(u, "dance", "§b[보스] 죽음의 춤: §f헬이 사람들 사이를 오가며 등 뒤에서 손톱을 세 번 — 손톱을 휘두른 자리마다 잔상이 남고, 마지막에 잔상들이 같은 손톱을 다시 휘두릅니다 (발밑 망자의 손과 함께)");
        List<Bosses.Step> steps = new ArrayList<>();
        steps.add(step(vanish, (x, n) -> hide(x)));
        int tF = vanish + count * (wu + gap) + 2;
        for (int i = 0; i < count; i++) {
            int ii = i;
            int tA = vanish + i * (wu + gap);
            steps.add(step(tA, (x, n) -> {
                ServerPlayer t = ord.get(ii % ord.size());
                if (t.isRemoved() || !fighters(x).contains(t)) t = BossHel.nearest(x, BossHel.targets(x), 999);
                Vec3 spot = t == null ? BossHel.feetOf(x) : BossHel.behind(x, t, behind);
                Vec3 dir = t == null ? BossHel.dirOf(BossHel.mem(x).body.yaw) : BossHel.dirTo(spot, t.position());
                apex[ii] = spot;
                dirs[ii] = dir;
                BossHel.setBody(x, spot.x, spot.z, BossHel.angOf(dir));
                show(x);
                x.api.anim(x, "claw_ready", null, BossHel.ATK, "0");
                fanMarks(x.dim, spot, dir, reach, cone, wu, BossHel.MARK);
                disc(x.dim, spot, 1.4, wu, BossHel.MARK, Opt.of("fill", true, "alpha", 0.9));
                BossHel.souls(x.dim, spot, 0.8, 10);
                x.dim.sendParticles(ParticleTypes.CLOUD, spot.x, spot.y + 1.2, spot.z, 14, 0.5, 0.8, 0.5, 0.02);
                sound(x, snd(x, "vanish"), spot, 1.2, 1);
                sound(x, snd(x, "charge"), spot, 1.5, 0.6);
            }));
            steps.add(step(tA + wu - BossHel.LEAD, (x, n) -> x.api.anim(x, "claw", null, BossHel.ATK, "0")));
            steps.add(step(tA + wu, (x, n) -> {
                Vec3 a = apex[ii];
                Vec3 dir = dirs[ii];
                if (a == null) return;
                clawHit(x, a, dir, reach, cone, dmg);
                // 잔상: 손톱을 든 채 멈춘 헬 (영혼 빛 안개)
                RuneMob g = HelActors.hel(x.dim, false, a, dir, tF + echo + 40 - (tA + wu));
                Mmorpg.LOG.info("[hel] dance echo {} {} at {}", ii, g != null, a);
                if (g != null) {
                    HelActors.hold(g, "claw_ready");
                    ghosts[ii] = g;
                    st(x).echoes.add(g);
                }
                if (ii < count - 1) {
                    x.api.anim(x, "vanish", null, BossHel.ATK, "0");
                    hide(x);
                }
            }));
        }
        steps.add(step(tF, (x, n) -> {
            show(x);
            x.api.anim(x, "hands_ready", null, BossHel.ATK, "0");
            for (int i = 0; i < count; i++) {
                if (apex[i] == null) continue;
                fanMarks(x.dim, apex[i], dirs[i], reach, cone, echo, BossHel.DEATH);
                BossHel.souls(x.dim, apex[i], 1.2, 12);
                if (ghosts[i] != null) RuneKit.novaRing(x.dim, apex[i], 0.6, 3, BossHel.SOUL, BossHel.PALE, Opt.of("life", 0.6));
            }
            spots.clear();
            for (ServerPlayer p : BossHel.targets(x)) {
                Vec3 s = BossHel.floorAt(x, p.getX(), p.getZ());
                spots.add(s);
                disc(x.dim, s, radius, echo, BossHel.MARK);
            }
            sound(x, snd(x, "hands"), BossHel.feetOf(x), 0.7, 1.2);
            play(x.dim, "entity.warden.heartbeat", BossHel.feetOf(x), 0.8, 1.2);
        }));
        steps.add(step(tF + echo - BossHel.LEAD, (x, n) -> {
            x.api.anim(x, "hands", null, BossHel.ATK, "0");
            for (RuneMob g : ghosts) if (g != null && g.alive()) HelActors.anim(g, "claw");
        }));
        steps.add(step(tF + echo, (x, n) -> {
            Set<UUID> hitOnce = new HashSet<>();
            for (ServerPlayer p : BossHel.targets(x)) {
                Vec3 from = null;
                for (Vec3 s : spots) if (hdist(p.position(), s) <= radius + 0.3 && Math.abs(p.getY() - s.y) < 3) from = s;
                boolean inFanAny = false;
                Vec3 fanFrom = null;
                for (int i = 0; i < count; i++) {
                    if (apex[i] != null && Math.abs(p.getY() - apex[i].y) <= 3.5 && inFan(p.position(), apex[i], dirs[i], reach, cone, 0.5)) {
                        inFanAny = true;
                        fanFrom = apex[i];
                    }
                }
                if (from == null && !inFanAny) continue;
                if (!hitOnce.add(p.getUUID())) continue;
                Vec3 away = BossHel.dirTo(from != null ? from : fanFrom, p.position());
                BossHel.hit(x, p, dmg, away.x * 0.4, away.z * 0.4, 0.6);
            }
            for (Vec3 s : spots) BossHel.deadHand(x, s, radius);
            for (int i = 0; i < count; i++) {
                if (apex[i] == null) continue;
                BossHel.clawStrokes(x, apex[i], dirs[i], reach);
                BossHel.clawMarks(x, apex[i], dirs[i], reach);
            }
            sound(x, snd(x, "rise"), BossHel.feetOf(x), 0.6, 1.2);
            sound(x, snd(x, "hit"), BossHel.feetOf(x), 0.8, 1);
        }));
        steps.add(step(tF + echo + 4, (x, n) -> {
            for (RuneMob g : ghosts) {
                if (g == null || !g.alive()) continue;
                BossHel.souls(x.dim, up(g.pos(), 1.0), 1.0, 14);
                x.dim.sendParticles(ParticleTypes.CLOUD, g.pos().x, g.pos().y + 1.5, g.pos().z, 16, 0.6, 1.2, 0.6, 0.02);
                g.discard();
            }
            st(x).echoes.removeIf(e -> !e.alive());
            play(x.dim, "entity.vex.death", BossHel.feetOf(x), 0.7, 0.8);
        }));
        steps.add(step(tF + echo + 10, (x, n) -> x.api.anim(x, "hands_rec", null, BossHel.ATK, null)));
        u.api.cast(u, "dance", tF + echo + 16, steps);
        return true;
    }

    /** 죽음의 손톱 한 번 (apex → dir 부채꼴 — 피해 · 연출만: 동작 · 예고는 부른 쪽) */
    static void clawHit(Bosses.Unit x, Vec3 apex, Vec3 dir, double reach, double cone, double dmg) {
        for (ServerPlayer p : BossHel.targets(x)) {
            if (Math.abs(p.getY() - apex.y) > 3.5 || !inFan(p.position(), apex, dir, reach, cone, 0.5)) continue;
            Vec3 away = BossHel.dirTo(apex, p.position());
            BossHel.hit(x, p, dmg, (dir.x + away.x) * 0.4, (dir.z + away.z) * 0.4, 0.35);
        }
        BossHel.clawStrokes(x, apex, dir, reach);
        BossHel.clawMarks(x, apex, dir, reach);
        BossHel.souls(x.dim, add(apex, dir, reach * 0.6), 1.6, 10);
        sound(x, snd(x, "swing"), apex, 0.6, 1);
        sound(x, snd(x, "hit"), apex, 0.8, 0.9);
    }

    // ------------------------------------------------------------ 거대한 헬의 환영 — 망자의 선율

    /** 거대한 환영 한 판: 배우 · 물체 · 가운데 · 줄 방향 f (환영 → 필드) · 옆 s · 줄 수 · 폭 · 반지름 · 금빛 두 줄 (safe · safe + 1) */
    public static final class Giant {
        RuneMob actor;
        final Vfx.Fx fx;
        public final Vec3 c;
        public final Vec3 f;
        public final Vec3 s;
        public final int lanes;
        public final double w;
        public final double R;
        public final int safe;

        Giant(Vfx.Fx fx, Vec3 c, Vec3 f, int lanes, double R, int safe) {
            this.fx = fx;
            this.c = c;
            this.f = f;
            this.s = BossHel.rightOf(BossHel.angOf(f));
            this.lanes = lanes;
            this.R = R;
            this.w = 2 * R / lanes;
            this.safe = safe;
        }

        /** 줄 가운데의 옆 자리 (가운데에서) */
        public double offset(int i) {
            return (i - (lanes - 1) / 2.0) * w;
        }

        double half(int i) {
            double o = Math.abs(offset(i));
            return Math.sqrt(Math.max(1, R * R - o * o));
        }

        /** 줄의 환영 쪽 끝 · 먼 끝 */
        Vec3 near(int i) {
            return add(add(c, s, offset(i)), f, -half(i));
        }

        Vec3 far(int i) {
            return add(add(c, s, offset(i)), f, half(i));
        }

        /** 사람이 i 줄 안인지 (가장자리 0.2 칸 넘게 — 줄 사이에 안전한 틈이 없게) */
        public boolean in(Vec3 p, int i) {
            double lat = (p.x - c.x) * s.x + (p.z - c.z) * s.z;
            return Math.abs(lat - offset(i)) <= w / 2 + 0.2;
        }
    }

    static int[] lanesOf(int n, int parity) {
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < n; i++) if (i % 2 == parity) l.add(i);
        return l.stream().mapToInt(Integer::intValue).toArray();
    }

    public static boolean giant(Bosses.Unit u, long now, List<ServerPlayer> list) {
        if (BossHel.targets(u).isEmpty() || st(u).giant != null) return false;
        int lanes = (int) u.def.obj("giant").num("lanes");
        int safe = Math.max(1, lanes / 2 - 2) + (int) Math.floor(random() * 3);
        return giantAt(u, awayFromParty(u), Math.min(lanes - 2, safe));
    }

    /** 거대한 헬의 환영 한 번 (away = 가운데에서 환영이 서는 쪽 · safe = 마지막에 남는 두 줄의 앞 줄 — 사진첩 · 시험도 씀) */
    public static boolean giantAt(Bosses.Unit u, Vec3 away, int safe) {
        Obj d = u.def.obj("giant");
        BossHel.M m = BossHel.mem(u);
        State S = m.more;
        if (S.giant != null) return false;
        int N = (int) d.num("lanes");
        double R = BossHel.arenaRadius(u) - 0.3;
        Vec3 c = BossHel.floorAt(u, u.center.x, u.center.z);
        Vec3 f = new Vec3(-away.x, 0, -away.z);
        int beats = m.phase2 ? 6 : 4;
        int rise = (int) d.num("rise");
        int pv = (int) d.num("preview");
        int beat = BossHel.windup(u, d.num("beat"));
        int lead = BossHel.windup(u, d.num("lead"));
        int finLead = BossHel.windup(u, d.num("finale"));
        double dmg = d.num("damage");
        int t0p = rise + 4;
        int tPrevFin = t0p + beats * pv + 6;
        int tPerf = tPrevFin + 22;
        int lastSlam = tPerf + lead + (beats - 1) * beat;
        int tFin = lastSlam + finLead + 4;
        int total = tFin + 26;
        Vfx.Fx fx = RuneProps.fx(u.dim, c, total + 40);
        Giant G = new Giant(fx, c, f, N, R, safe);
        S.giant = G;
        List<int[]> seq = new ArrayList<>();
        for (int j = 0; j < beats; j++) seq.add(lanesOf(N, j % 2 == 0 ? 1 : 0));
        List<Integer> fin = new ArrayList<>();
        for (int i = 0; i < N; i++) if (i != safe && i != safe + 1) fin.add(i);
        int[] finA = fin.stream().mapToInt(Integer::intValue).toArray();
        // 헬: 그 자리에서 두 팔을 들어 이끎
        m.body.want = BossHel.angOf(f);
        u.api.anim(u, "bridge_ready", null, BossHel.ATK, "0");
        sound(u, snd(u, "summon"), c, 0.5, 1.6);
        BossHel.explain(u, "giant", "§b[보스] 거대한 헬의 환영: §f필드 밖에 거대한 헬이 솟아 필드를 현으로 켭니다 — 먼저 들려준 선율을 기억하세요. 홀수 줄 · 짝수 줄을 번갈아 내리치고, 마지막엔 §e금빛 두 줄§f만 남습니다");
        // 거대한 헬 (영혼 안개 속에서 솟음)
        Vec3 gAt = add(c, away, R + d.num("back"));
        RuneMob actor = HelActors.hel(u.dim, false, up(gAt, -0.6), f, total + 40);
        Mmorpg.LOG.info("[hel] giant actor {} at {}", actor != null, gAt);
        if (actor != null) {
            actor.size(actor.scale() * d.num("scale"));
            HelActors.anim(actor, "spawn");
            G.actor = actor;
        }
        for (int i = 0; i < 6; i++) BossHel.souls(u.dim, add(gAt, BossHel.rightOf(BossHel.angOf(f)), (i - 2.5) * 2.4), 2.0, 16);
        u.dim.sendParticles(ParticleTypes.CLOUD, gAt.x, gAt.y + 2, gAt.z, 60, 4, 2, 4, 0.03);
        List<Bosses.Step> steps = new ArrayList<>();
        // 현 (줄 가운데 빛줄 — 금빛 두 줄은 끝까지 금빛)
        steps.add(step(rise - 6, (x, n) -> {
            double life = (total - rise + 6) / 20.0;
            for (int i = 0; i < N; i++) {
                boolean gold = i == safe || i == safe + 1;
                SkillFx.beam(x.dim, up(G.near(i), 0.35), up(G.far(i), 0.35), gold ? BossHel.GOLD : BossHel.SOUL, Opt.of("half", gold ? 0.22 : 0.14, "thick", 0.1, "life", life,
                        "alpha", gold ? 0.95 : 0.8));
            }
            play(x.dim, "block.amethyst_block.resonate", c, 0.5, 1.4);
            if (G.actor != null) HelActors.hold(G.actor, "bridge_ready");
        }));
        // 선율을 먼저 (빠르게 — 줄마다 다른 음)
        for (int j = 0; j < beats; j++) {
            int[] ls = seq.get(j);
            steps.add(step(t0p + j * pv, (x, n) -> {
                for (int i : ls) pluck(x, G, i, 0.35, BossHel.PALE);
                play(x.dim, "block.note_block.bell", c, NOTE[ls[0] % NOTE.length], 1.4);
                play(x.dim, "block.note_block.harp", c, NOTE[ls[ls.length - 1] % NOTE.length], 1.0);
            }));
        }
        steps.add(step(tPrevFin, (x, n) -> {
            for (int i : finA) pluck(x, G, i, 0.4, BossHel.DEATH);
            for (int i : new int[] {safe, safe + 1}) pluck(x, G, i, 0.6, BossHel.GOLD);
            play(x.dim, "block.note_block.bell", c, 0.5, 1.6);
            play(x.dim, "block.note_block.bell", c, 0.75, 1.4);
            play(x.dim, "block.note_block.bell", c, 1.0, 1.2);
        }));
        // 연주: 예고 lead 틱 → 거대한 망자의 손이 그 줄들을 내리침
        for (int j = 0; j < beats; j++) {
            int[] ls = seq.get(j);
            int tm = tPerf + j * beat;
            int ts = tm + lead;
            steps.add(step(tm, (x, n) -> {
                for (int i : ls) lineMarks(x.dim, G.near(i), G.far(i), G.w * 0.95, lead, BossHel.MARK);
                for (int i : ls) pluck(x, G, i, 0.3, BossHel.PALE);
                play(x.dim, "block.note_block.bell", c, NOTE[ls[0] % NOTE.length], 1.2);
            }));
            steps.add(step(ts - 3, (x, n) -> {
                if (G.actor != null && G.actor.alive()) HelActors.anim(G.actor, "hands");
                for (int i : ls) slamHand(x, G, i);
            }));
            steps.add(step(ts, (x, n) -> slam(x, G, ls, dmg)));
        }
        // 마지막 화음: 금빛 두 줄 말고 모두
        steps.add(step(tFin - finLead, (x, n) -> {
            for (int i : finA) lineMarks(x.dim, G.near(i), G.far(i), G.w * 0.95, finLead, BossHel.DEATH);
            for (int i : new int[] {safe, safe + 1}) {
                SkillFx.beam(x.dim, up(G.near(i), 0.4), up(G.far(i), 0.4), BossHel.GOLD, Opt.of("half", 0.5, "thick", 0.25, "life", finLead / 20.0, "alpha", 0.95));
            }
            if (G.actor != null && G.actor.alive()) HelActors.hold(G.actor, "divide_ready");
            sound(x, snd(x, "charge"), c, 0.6, 1.4);
            play(x.dim, "block.note_block.bell", c, 0.5, 1.4);
        }));
        steps.add(step(tFin - BossHel.LEAD - 2, (x, n) -> {
            if (G.actor != null && G.actor.alive()) HelActors.anim(G.actor, "divide");
            x.api.anim(x, "hands", null, BossHel.ATK, "0");
        }));
        steps.add(step(tFin - 3, (x, n) -> {
            for (int i : finA) slamHand(x, G, i);
        }));
        steps.add(step(tFin, (x, n) -> {
            slam(x, G, finA, dmg);
            play(x.dim, "block.note_block.bell", c, 0.5, 2.0);
            play(x.dim, "block.note_block.bell", c, 0.63, 2.0);
            play(x.dim, "block.note_block.bell", c, 0.75, 2.0);
        }));
        steps.add(step(tFin + 12, (x, n) -> {
            if (G.actor != null && G.actor.alive()) {
                HelActors.anim(G.actor, "vanish");
                Vec3 ga = G.actor.pos();
                BossHel.souls(x.dim, ga, 3.0, 24);
                x.dim.sendParticles(ParticleTypes.CLOUD, ga.x, ga.y + 4, ga.z, 50, 4, 4, 4, 0.03);
                G.actor.leave(null, 14);
            }
            x.api.anim(x, "bridge_rec", null, BossHel.ATK, null);
        }));
        steps.add(step(total - 2, (x, n) -> {
            State xs = st(x);
            if (xs.giant == G) xs.giant = null;
        }));
        u.api.cast(u, "giant", total, steps);
        return true;
    }

    /** 현 하나를 튕김 (빛 · 영혼) */
    static void pluck(Bosses.Unit x, Giant G, int i, double life, double[] col) {
        SkillFx.beam(x.dim, up(G.near(i), 0.4), up(G.far(i), 0.4), col, Opt.of("half", 0.45, "thick", 0.22, "life", life, "alpha", 0.95, "fade", 0.5));
        Vec3 mid = add(G.c, G.s, G.offset(i));
        x.dim.sendParticles(ParticleTypes.SCULK_SOUL, mid.x, mid.y + 0.5, mid.z, 4, G.f.x * 6 + 0.2, 0.2, G.f.z * 6 + 0.2, 0.01);
    }

    /** 거대한 망자의 손 하나 (손바닥이 아래 · 손가락이 줄을 따라): 높이 떠서 → 3틱에 줄로 내리침 → 가라앉음 */
    static void slamHand(Bosses.Unit x, Giant G, int i) {
        Vec3 base = add(G.near(i), G.f, 1.0);
        double len = Math.min(10, G.half(i) * 2 - 2);
        double sc = len / (HAND_PX / 16.0);
        Quaternionf rot = handRot(G.f, DOWN);
        Vec3 lo = up(base, 0.9);
        Vfx.Prop p = RuneProps.prop(G.fx, HAND, up(base, 10), HAND_BASE, rot, sc * 0.85);
        int a = G.fx.age();
        G.fx.on(a + 1, () -> p.to(lo, null, sc, 3));
        G.fx.on(a + 12, () -> p.to(up(lo, -3.5), null, sc * 0.8, 8));
        G.fx.on(a + 21, p::remove);
    }

    /** 줄 내리침: 그 줄 안 사람 = 피해 · 손이 닿은 곳 터짐 · 줄을 따라 영혼 물결 */
    static void slam(Bosses.Unit x, Giant G, int[] ls, double dmg) {
        Set<UUID> hitOnce = new HashSet<>();
        for (ServerPlayer p : BossHel.targets(x)) {
            for (int i : ls) {
                if (!G.in(p.position(), i) || !hitOnce.add(p.getUUID())) continue;
                Vec3 out = G.s.scale(((p.getX() - G.c.x) * G.s.x + (p.getZ() - G.c.z) * G.s.z) - G.offset(i) >= 0 ? 1 : -1);
                BossHel.hit(x, p, dmg, out.x * 0.5 + G.f.x * 0.2, out.z * 0.5 + G.f.z * 0.2, 0.6);
            }
        }
        for (int i : ls) {
            Vec3 a = add(G.near(i), G.f, 4.0);
            SkillFx.fx(x.dim, "rpg:shock_ring", up(a, 0.1), Opt.of("dir", Vec3.ZERO, "size", 3.0, "life", 0.5, "color", BossHel.SOUL, "alpha", 0.95));
            SkillFx.fx(x.dim, "rpg:bash_burst", up(a, 1.0), Opt.of("dir", UP, "size", 3.2, "life", 0.45, "color", BossHel.SOUL, "alpha", 0.9));
            double L = G.half(i) * 2;
            for (int k = 0; k < 6; k++) {
                int kk = k;
                later(x, k, (y, n) -> {
                    for (double t = kk * L / 6; t < (kk + 1) * L / 6; t += 3) {
                        Vec3 q = add(G.near(i), G.f, t);
                        y.dim.sendParticles(ParticleTypes.SCULK_SOUL, q.x, q.y + 0.4, q.z, 2, G.w * 0.25, 0.2, 0.3, 0.02);
                        y.dim.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, q.x, q.y + 0.2, q.z, 1, G.w * 0.25, 0.1, 0.3, 0.01);
                        y.dim.sendParticles(ParticleTypes.WHITE_ASH, q.x, q.y + 0.8, q.z, 3, G.w * 0.3, 0.4, 0.4, 0.01);
                    }
                });
            }
        }
        sound(x, snd(x, "heavy"), G.c, 0.7, 1.4);
        play(x.dim, "block.note_block.bass", G.c, NOTE[ls[0] % NOTE.length], 1.6);
    }

    // ------------------------------------------------------------ 망자의 행렬

    /** 성문 하나의 행렬: 성문 자리 · 걸은 망자들 (맨 앞 = 길잡이) · 나온 수 · 다음에 나오는 틱 · 닫힘 · 길잡이가 쓰러짐 */
    public static final class Column {
        public final Vec3 gate;
        public final List<Walker> walkers = new ArrayList<>();
        public int spawned;
        public long nextSpawn;
        public boolean closed;
        public boolean guideDown;

        Column(Vec3 gate, long first) {
            this.gate = gate;
            this.nextSpawn = first;
        }
    }

    /** 걷는 망자 하나 (guide = 등불을 든 길잡이) */
    public static final class Walker {
        public final Entity e;
        public final boolean guide;
        public final double maxHp;
        Display.TextDisplay label;
        public boolean gone;

        Walker(Entity e, boolean guide, double maxHp) {
            this.e = e;
            this.guide = guide;
            this.maxHp = maxHp;
        }
    }

    public static boolean march(Bosses.Unit u, long now, List<ServerPlayer> list) {
        if (BossHel.targets(u).isEmpty() || !st(u).columns.isEmpty()) return false;
        return marchAt(u, 4);
    }

    /** 망자의 행렬 한 번 (gates = 성문 수 — 사진첩 · 시험도 씀) */
    public static boolean marchAt(Bosses.Unit u, int gates) {
        Obj d = u.def.obj("march");
        BossHel.M m = BossHel.mem(u);
        State S = m.more;
        if (!S.columns.isEmpty()) return false;
        int open = (int) d.num("open");
        long now = Tasks.now();
        double R = BossHel.arenaRadius(u);
        Vec3 c = BossHel.floorAt(u, u.center.x, u.center.z);
        S.marchEnd = now + open + (long) d.num("time");
        for (int k = 0; k < gates; k++) {
            Vec3 dir = BossHel.dirOf(k * Math.PI / 2);
            Vec3 g = add(c, dir, R + 0.8);
            S.columns.add(new Column(g, now + open + k * 3L));
            disc(u.dim, add(c, dir, R - 1.2), 2.2, open, BossHel.SOUL, Opt.of("fill", true, "alpha", 0.9));
            SkillFx.beam(u.dim, up(add(c, dir, R - 1.2), 0.2), up(add(c, dir, R - 1.2), 7), BossHel.SOUL, Opt.of("half", 0.6, "thick", 0.4, "life", open / 20.0, "alpha", 0.85,
                    "fade", 0.5));
            BossHel.souls(u.dim, g, 1.4, 14);
        }
        m.body.want = null;
        u.api.anim(u, "gate", null, BossHel.ATK, "0");
        sound(u, snd(u, "hands"), c, 0.6, 1.4);
        play(u.dim, "block.bell.resonate", c, 0.5, 1.4);
        BossHel.explain(u, "march", "§b[보스] 망자의 행렬: §f네 성문에서 망자의 행렬이 헬에게 걸어옵니다 — 헬에게 닿으면 헬이 회복합니다. 맨 앞 §e등불을 든 길잡이§f를 쓰러뜨리면 그 행렬이 흩어집니다");
        u.api.cast(u, "march", open + 12, step(open - 4, (x, n) -> {
            play(x.dim, "block.iron_door.open", c, 0.5, 1.6);
            for (Column col : st(x).columns) BossHel.souls(x.dim, col.gate, 1.6, 16);
        }), step(open + 6, (x, n) -> x.api.anim(x, "gate_rec", null, BossHel.ATK, null)));
        return true;
    }

    /** 망자 하나를 성문에서 (길잡이는 크게 · 이름표 · 등불 빛) */
    static void spawnWalker(Bosses.Unit u, Column col, boolean guide) {
        Obj d = u.def.obj("march");
        Vec3 at = col.gate;
        BedrockMob e = BossKit.spawn(u.dim, DEAD, at, BossKit.yawTo(at, u.center));
        if (e == null) {
            Mmorpg.LOG.warn("[mmorpg] hel march: spawn failed at {}", at);
            return;
        }
        double hp = guide ? d.num("guideHp") : d.num("deadHp");
        u.api.addProp(u.enc, e, hp, guide ? 3.4 : 2.8);
        Walker w = new Walker(e, guide, hp);
        if (guide) {
            var a = e.getAttribute(Attributes.SCALE);
            if (a != null) {
                a.setBaseValue(a.getBaseValue() * d.num("guideScale"));
                e.refreshDimensions();
            }
            w.label = label(u.dim, labelPos(e), guideTag(hp, hp));
        }
        col.walkers.add(w);
        BossHel.souls(u.dim, at, 0.8, 10);
        u.dim.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.8, at.z, 10, 0.4, 0.6, 0.4, 0.02);
        play(u.dim, guide ? "block.respawn_anchor.charge" : "entity.zombie.ambient", at, guide ? 1.4 : 0.6, 0.8);
    }

    static String guideTag(double cur, double max) {
        int n = (int) Math.max(0, Math.min(10, Math.ceil((cur / max) * 10)));
        return "§e§l망자의 길잡이\n§a" + "|".repeat(n) + "§8" + "|".repeat(10 - n);
    }

    static Vec3 labelPos(Entity e) {
        return new Vec3(e.getX(), e.getY() + e.getBbHeight() + 0.35, e.getZ());
    }

    /** 머리 위 이름표 (글자 표시 엔티티 — 늘 카메라를 봄 · 밤에도 밝게 · 저장하지 않음) */
    static Display.TextDisplay label(ServerLevel level, Vec3 at, String text) {
        Display.TextDisplay td = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, level) {
            @Override
            public boolean shouldBeSaved() {
                return false;
            }
        };
        td.setText(Component.literal(BedrockText.toJava(text)));
        td.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        td.setFlags(Display.TextDisplay.FLAG_SHADOW);
        td.setBrightnessOverride(Brightness.FULL_BRIGHT);
        td.snapTo(at.x, at.y, at.z, 0F, 0F);
        td.addTag(LABEL_TAG);
        return level.addFreshEntity(td) ? td : null;
    }

    static void dropWalker(Bosses.Enc enc, Walker w) {
        w.gone = true;
        if (w.label != null && !w.label.isRemoved()) w.label.discard();
        w.label = null;
        enc.api.dropProp(enc, w.e);
    }

    /** 매 틱: 나오기 · 헬 쪽으로 걷기 (앞 망자와 spacing 칸) · 닿으면 회복 · 길잡이 등불 */
    static void marchTick(Bosses.Unit u, State S, long now) {
        Obj d = u.def.obj("march");
        Vec3 hel = BossHel.feetOf(u);
        double speed = d.num("speed");
        double spacing = d.num("spacing");
        double reach = d.num("reach");
        int followers = (int) d.num("followers");
        boolean any = false;
        for (Column col : S.columns) {
            if (!col.closed && now >= col.nextSpawn) {
                if (now >= S.marchEnd || col.guideDown || col.spawned > followers) col.closed = true;
                else {
                    spawnWalker(u, col, col.spawned == 0);
                    col.spawned++;
                    col.nextSpawn = now + (long) d.num("spawn");
                }
            }
            if (!col.closed) any = true;
            Walker ahead = null;
            for (Walker w : col.walkers) {
                if (w.gone) continue;
                if (w.e.isRemoved() || !w.e.isAlive()) {
                    dropWalker(u.enc, w);
                    continue;
                }
                any = true;
                Vec3 p = w.e.position();
                Vec3 dir = BossHel.dirTo(p, hel);
                Vec3 next = new Vec3(p.x + dir.x * speed, u.center.y, p.z + dir.z * speed);
                if (ahead != null && !ahead.gone && hdist(next, ahead.e.position()) < spacing) next = new Vec3(p.x, u.center.y, p.z);
                BossKit.teleport(w.e, next, hel);
                if (w.label != null) BossKit.teleport(w.label, labelPos(w.e), null);
                if (w.guide && now % 10 == 0) {
                    Vec3 h = up(next, w.e.getBbHeight() + 0.2);
                    SkillFx.beam(u.dim, h, up(h, 2.4), BossHel.GOLD, Opt.of("half", 0.18, "thick", 0.12, "life", 0.55, "alpha", 0.9));
                    u.dim.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, h.x, h.y + 0.3, h.z, 3, 0.15, 0.2, 0.15, 0.01);
                } else if (!w.guide && now % 16 == 0) {
                    u.dim.sendParticles(ParticleTypes.SCULK_SOUL, next.x, next.y + 1.6, next.z, 1, 0.1, 0.2, 0.1, 0.01);
                }
                if (hdist(next, hel) <= reach) {
                    arrive(u, w);
                    continue;
                }
                ahead = w;
            }
        }
        if (!any) S.columns.clear();
    }

    /** 헬에게 닿음: 회복 (최대 체력 몫 — 초록 숫자 · 빛줄) */
    static void arrive(Bosses.Unit u, Walker w) {
        Obj d = u.def.obj("march");
        Vec3 at = w.e.position();
        dropWalker(u.enc, w);
        if (!u.alive || !Bosses.valid(u.boss)) return;
        float max = u.boss.getMaxHealth();
        double add = max * (w.guide ? d.num("guideHeal") : d.num("heal"));
        u.boss.setHealth((float) Math.min(max, u.boss.getHealth() + add));
        DamageNumbers.show(u.boss, add, DamageNumbers.Style.HEAL, "", 0.6);
        Vec3 b = up(BossHel.feetOf(u), 2.2);
        SkillFx.beam(u.dim, up(at, 1.2), b, HEAL, Opt.of("life", 0.5, "half", 0.3, "thick", 0.14));
        BossHel.souls(u.dim, at, 0.6, 8);
        SkillFx.fx(u.dim, "rpg:bash_burst", b, Opt.of("dir", UP, "size", w.guide ? 2.6 : 1.4, "life", 0.4, "color", HEAL, "alpha", 0.85));
        play(u.dim, "block.respawn_anchor.charge", b, w.guide ? 0.8 : 1.3, 0.8);
        BossKit.hintSay(u, w.guide ? "§c[보스] 망자의 길잡이가 헬에게 닿아 헬이 크게 회복했습니다" : "§c[보스] 망자가 헬에게 닿아 헬이 회복했습니다");
    }

    /** 맞음: 길잡이 이름표의 체력 막대 */
    static void propHit(Bosses.Enc enc, Entity prop, double left) {
        State S = st(enc);
        if (S == null || Double.isNaN(left)) return;
        for (Column col : S.columns) {
            for (Walker w : col.walkers) {
                if (w.e != prop || w.label == null) continue;
                w.label.setText(Component.literal(BedrockText.toJava(guideTag(left, w.maxHp))));
            }
        }
    }

    /** 쓰러짐: 길잡이면 그 성문이 닫히고 따르던 망자가 흩어짐 (true = 이 클래스의 것) */
    static boolean propDied(Bosses.Enc enc, Entity prop, ServerPlayer p) {
        State S = st(enc);
        if (S == null) return false;
        for (Column col : S.columns) {
            for (Walker w : col.walkers) {
                if (w.e != prop || w.gone) continue;
                Vec3 at = prop.position();
                dropWalker(enc, w);
                BossHel.souls(enc.dim, at, 0.8, 12);
                if (!w.guide) {
                    play(enc.dim, "entity.vex.death", at, 0.9, 0.8);
                    return true;
                }
                col.guideDown = true;
                col.closed = true;
                RuneKit.novaRing(enc.dim, at, 0.6, 4, BossHel.GOLD, GOLD_CORE, Opt.of("life", 0.6));
                SkillFx.fx(enc.dim, "rpg:bash_burst", up(at, 2.4), Opt.of("dir", UP, "size", 2.4, "life", 0.45, "color", BossHel.GOLD, "alpha", 0.9));
                play(enc.dim, "block.glass.break", at, 0.8, 1.2);
                BossKit.hintSay(enc, "§a[보스] §e" + (p != null ? p.getName().getString() : "누군가") + "§f님이 망자의 길잡이를 쓰러뜨렸습니다 — 그 행렬이 흩어집니다");
                int k = 0;
                for (Walker f : col.walkers) {
                    if (f.gone || f.guide) continue;
                    Walker ff = f;
                    later(enc, 2 + 3 * k++, (x, n) -> {
                        if (ff.gone) return;
                        Vec3 a = ff.e.position();
                        BossHel.souls(x.dim, a, 0.6, 10);
                        x.dim.sendParticles(ParticleTypes.CLOUD, a.x, a.y + 1, a.z, 8, 0.3, 0.6, 0.3, 0.02);
                        dropWalker(x.enc, ff);
                    });
                }
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------ 헬헤임의 문

    /** 문 한 짝: 물체 (틀 · 문 안 · 문짝 둘) · 문지방 g · 앞 f · 회전 · 크기 · 높이 · 끌려 들어가는 곳 · 봉인 둘 · 시작 틱 */
    public static final class Door {
        final Vfx.Fx fx;
        public final Vec3 g;
        public final Vec3 f;
        final Quaternionf q;
        final double s;
        final double H;
        Vfx.Prop frame;
        Vfx.Prop portal;
        Vfx.Prop doorL;
        Vfx.Prop doorR;
        public final Vec3 mouth;
        public final Vec3[] seals = new Vec3[2];
        public final long t0;
        public int sealed;
        public boolean done;
        public boolean sealedShut;
        long endAt;
        public final Set<UUID> eaten = new HashSet<>();

        Door(Vfx.Fx fx, Vec3 g, Vec3 f, double s, long t0) {
            this.fx = fx;
            this.g = g;
            this.f = f;
            this.q = Vfx.look(f, UP);
            this.s = s;
            this.H = GATE_PX / 16 * s;
            this.t0 = t0;
            this.mouth = add(g, f, 0.6);
            Vec3 side = BossHel.rightOf(BossHel.angOf(f));
            seals[0] = add(add(g, f, 5.5), side, 5.8);
            seals[1] = add(add(g, f, 5.5), side, -5.8);
        }

        Vec3 point(double[] px, double dy) {
            Vector3f d = new Vector3f((float) ((px[0] - GATE_GRIP[0]) / 16 * s), (float) ((px[1] - GATE_GRIP[1]) / 16 * s), (float) ((px[2] - GATE_GRIP[2]) / 16 * s));
            q.transform(d);
            return new Vec3(g.x + d.x, g.y + dy + d.y, g.z + d.z);
        }

        Quaternionf doorRot(int side, double deg) {
            return new Quaternionf(q).mul(new Quaternionf().rotateY((float) Math.toRadians(side * deg)));
        }

        void spawn(double dy) {
            Vec3 at = up(g, dy);
            frame = RuneProps.prop(fx, GATE, at, GATE_GRIP, q, s);
            portal = RuneProps.prop(fx, PORTAL, at, GATE_GRIP, q, s);
            doorL = RuneProps.prop(fx, DOOR_L, point(HINGE_L, dy), HINGE_L, doorRot(1, 0), s);
            doorR = RuneProps.prop(fx, DOOR_R, point(HINGE_R, dy), HINGE_R, doorRot(-1, 0), s);
        }

        void to(double dy, double open, int ticks) {
            Vec3 at = up(g, dy);
            frame.move(at, ticks);
            portal.move(at, ticks);
            doorL.to(point(HINGE_L, dy), doorRot(1, open), -1, ticks);
            doorR.to(point(HINGE_R, dy), doorRot(-1, open), -1, ticks);
        }
    }

    public static boolean door(Bosses.Unit u, long now, List<ServerPlayer> list) {
        if (BossHel.targets(u).isEmpty() || st(u).door != null) return false;
        return doorAt(u, awayFromParty(u));
    }

    /** 헬헤임의 문 한 번 (away = 가운데에서 문이 서는 쪽 — 사진첩 · 시험도 씀) */
    public static boolean doorAt(Bosses.Unit u, Vec3 away) {
        Obj d = u.def.obj("door");
        BossHel.M m = BossHel.mem(u);
        State S = m.more;
        if (S.door != null) return false;
        int rise = (int) d.num("rise");
        int open = (int) d.num("open");
        int pull = (int) d.num("pull");
        int total = rise + open + pull + 24;
        double R = BossHel.arenaRadius(u);
        Vec3 c = BossHel.floorAt(u, u.center.x, u.center.z);
        Vec3 g = add(c, away, R - d.num("edge"));
        Vec3 f = new Vec3(-away.x, 0, -away.z);
        Vfx.Fx fx = RuneProps.fx(u.dim, g, total + 60);
        Door D = new Door(fx, g, f, d.num("scale"), Tasks.now());
        D.spawn(-D.H - 0.5);
        fx.on(1, () -> D.to(0, 0, rise));
        fx.on(rise + 1, () -> D.to(0, 100, open));
        S.door = D;
        m.body.want = BossHel.angOf(away);
        u.api.anim(u, "gate", null, BossHel.ATK, "0");
        sound(u, snd(u, "gate"), g, 0.6, 1.6);
        BossHel.explain(u, "door", "§b[보스] 헬헤임의 문: §f필드 가장자리에 헬헤임의 문이 열려 모두를 끌어당깁니다 — 문지방에 닿으면 큰 피해. 문 앞 양옆의 §e금빛 봉인 둘§f을 두 사람이 함께 밟으면 문이 닫힙니다");
        disc(u.dim, g, 4.0, rise + open, BossHel.DEATH, Opt.of("fill", true, "alpha", 0.9));
        SkillFx.fx(u.dim, "rpg:ground_crack", up(g, 0.05), Opt.of("dir", Vec3.ZERO, "spin", random() * 360, "size", 9.0, "life", 1.4, "color", BossHel.INK, "alpha", 0.9));
        u.api.cast(u, "door", total, step(rise + open - 4, (x, n) -> x.api.anim(x, "hold", null, BossHel.ATK, "0")),
                step(total - 6, (x, n) -> x.api.anim(x, "hold_rec", null, BossHel.ATK, null)));
        return true;
    }

    static boolean occupied(Bosses.Unit u, Vec3 at, double r) {
        for (ServerPlayer p : BossHel.targets(u)) if (hdist(p.position(), at) <= r) return true;
        return false;
    }

    /** 매 틱: 끌어당김 (tug 틱마다) · 문지방 · 봉인 · 끝에 쾅 */
    static void doorTick(Bosses.Unit u, State S, Door D, long now) {
        Obj d = u.def.obj("door");
        long k = now - D.t0;
        int rise = (int) d.num("rise");
        int open = (int) d.num("open");
        int pull = (int) d.num("pull");
        int open0 = rise + open;
        if (D.done) {
            if (now >= D.endAt) {
                D.fx.end();
                if (S.door == D) S.door = null;
            }
            return;
        }
        if (k < rise && k % 3 == 0) {
            BossHel.souls(u.dim, D.g, 2.0, 6);
            SkillFx.fx(u.dim, "rpg:dust", up(D.g, 0.6), Opt.of("size", 3.0, "life", 0.6, "color", BossHel.INK, "alpha", 0.6));
        }
        if (k == rise) play(u.dim, "block.iron_door.open", D.g, 0.4, 1.6);
        if (k < open0) return;
        if (k < open0 + pull) {
            // 문 앞 소용돌이 · 문으로 빨려 드는 넋
            if (k % 6 == 0) {
                SkillFx.fx(u.dim, "rpg:whirlpool", up(D.mouth, 0.12), Opt.of("dir", Vec3.ZERO, "size", d.num("mouth") + 0.6, "life", 0.4, "spin", k * 12.0, "speed", -260.0,
                        "color", BossHel.DEATH, "alpha", 0.85));
            }
            for (int i = 0; i < 4; i++) {
                double a = random() * TAU;
                double r = 6 + random() * 16;
                Vec3 q = new Vec3(D.mouth.x + Math.cos(a) * r, D.g.y + 0.3 + random() * 2, D.mouth.z + Math.sin(a) * r);
                Vec3 v = unit(D.mouth.subtract(q).add(0, 1.2, 0));
                u.dim.sendParticles(ParticleTypes.SCULK_SOUL, q.x, q.y, q.z, 0, v.x, v.y, v.z, 0.6);
            }
            if (k % 20 == 0) play(u.dim, "block.conduit.ambient", D.g, 0.6, 1.6);
            // 봉인
            double sr = d.num("seal");
            if (k % 10 == 0) {
                double fillK = Math.min(1, D.sealed / d.num("sealNeed"));
                for (Vec3 sv : D.seals) {
                    disc(u.dim, sv, sr, 10, BossHel.GOLD, Opt.of("fill", fillK > 0, "alpha", 0.95));
                    SkillFx.beam(u.dim, up(sv, 0.1), up(sv, 2 + fillK * 5), BossHel.GOLD, Opt.of("half", 0.25 + fillK * 0.3, "thick", 0.15, "life", 0.55, "alpha", 0.9));
                }
            }
            if (occupied(u, D.seals[0], sr) && occupied(u, D.seals[1], sr)) {
                D.sealed++;
                if (D.sealed % 6 == 0) play(u.dim, "block.note_block.chime", D.g, 0.8 + D.sealed / d.num("sealNeed"), 1.2);
                if (D.sealed >= d.num("sealNeed")) {
                    sealShut(u, D, now);
                    return;
                }
            }
            // 끌어당김
            if ((k - open0) % (long) d.num("tug") == 0) {
                double strength = d.num("strength");
                for (ServerPlayer p : fighters(u)) {
                    double r = hdist(p.position(), D.mouth);
                    if (r > 44 || r < 0.6 || RpgCombat.isSteadfast(p)) continue;
                    Vec3 dir = BossHel.dirTo(p.position(), D.mouth);
                    Kit.knockback(p, dir.x * strength, dir.z * strength, 0);
                }
            }
            // 문지방: 끌려 들어감 (한 번 — 앞으로 내던져짐)
            double mr = d.num("mouth");
            for (ServerPlayer p : BossHel.targets(u)) {
                if (hdist(p.position(), D.mouth) > mr || !D.eaten.add(p.getUUID())) continue;
                BossHel.hit(u, p, d.num("damage"), D.f.x * 1.1, D.f.z * 1.1, 0.7);
                BossHel.souls(u.dim, p.position(), 0.8, 12);
                play(u.dim, "entity.warden.attack_impact", p.position(), 0.7, 1);
            }
            return;
        }
        // 끝: 문짝이 쾅 → 앞 slam 칸
        D.done = true;
        D.endAt = now + 34;
        D.to(0, 0, 6);
        D.fx.on(D.fx.age() + 6, () -> {
            double sl = d.num("slam");
            for (ServerPlayer p : BossHel.targets(u)) {
                Vec3 v = p.position().subtract(D.g);
                if (hdist(p.position(), D.g) > sl || v.x * D.f.x + v.z * D.f.z < -1) continue;
                BossHel.hit(u, p, d.num("damage"), D.f.x * 0.9, D.f.z * 0.9, 0.6);
            }
            Vec3 front = add(D.g, D.f, 3.0);
            SkillFx.fx(u.dim, "rpg:shock_ring", up(front, 0.1), Opt.of("dir", Vec3.ZERO, "size", sl * 0.7, "life", 0.6, "color", BossHel.DEATH, "alpha", 0.95));
            SkillFx.fx(u.dim, "rpg:bash_burst", up(front, 1.5), Opt.of("dir", D.f, "size", 5.0, "life", 0.5, "color", BossHel.SOUL, "alpha", 0.9));
            BossHel.souls(u.dim, front, 3.0, 24);
            sound(u, snd(u, "heavy"), D.g, 0.6, 1.6);
            play(u.dim, "block.iron_door.close", D.g, 0.4, 1.8);
        });
        D.fx.on(D.fx.age() + 12, () -> D.to(-D.H - 0.5, 0, 18));
    }

    /** 봉인: 두 사람이 함께 밟아 문이 일찍 닫힘 → 헬이 멈춤 (stun 틱) */
    static void sealShut(Bosses.Unit u, Door D, long now) {
        Obj d = u.def.obj("door");
        D.done = true;
        D.sealedShut = true;
        D.endAt = now + 30;
        D.to(0, 0, 5);
        D.fx.on(D.fx.age() + 8, () -> D.to(-D.H - 0.5, 0, 18));
        for (Vec3 sv : D.seals) {
            RuneKit.novaRing(u.dim, sv, 0.6, 5, BossHel.GOLD, GOLD_CORE, Opt.of("life", 0.7));
            SkillFx.beam(u.dim, up(sv, 0.1), up(sv, 9), BossHel.GOLD, Opt.of("half", 0.8, "thick", 0.4, "life", 0.6, "alpha", 0.95));
        }
        SkillFx.fx(u.dim, "rpg:bash_burst", up(D.g, 3), Opt.of("dir", D.f, "size", 5.0, "life", 0.6, "color", BossHel.GOLD, "alpha", 0.95));
        play(u.dim, "block.beacon.deactivate", D.g, 0.8, 1.6);
        play(u.dim, "block.iron_door.close", D.g, 0.5, 1.8);
        BossKit.hintSay(u, "§6[보스] 헬헤임의 문이 봉인되었습니다 — 헬이 잠시 멈춥니다");
        u.staggerUntil = now + (long) d.num("stun");
        u.api.cast(u, "door_end", 12, step(0, (x, n) -> x.api.anim(x, "roar", null, BossHel.ATK, null)));
    }

    // ------------------------------------------------------------ 망자의 창 비

    /** 창 하나: 물체 · 꽂히는 곳 · 떨어지는 쪽 · 꽂히는 틱 · 부서지는 틱 */
    public static final class Spear {
        final Vfx.Fx fx;
        Vfx.Group g;
        public final Vec3 at;
        final Vec3 axis;
        public final long landAt;
        public final long until;
        public boolean landed;
        public boolean broken;

        Spear(Vfx.Fx fx, Vec3 at, Vec3 axis, long landAt, long until) {
            this.fx = fx;
            this.at = at;
            this.axis = axis;
            this.landAt = landAt;
            this.until = until;
        }
    }

    public static boolean spears(Bosses.Unit u, long now, List<ServerPlayer> list) {
        if (BossHel.targets(u).isEmpty()) return false;
        return spearsAt(u, true);
    }

    /** 망자의 창 비 한 번 (gazeAfter = 끝에 헬의 시선 — 사진첩 · 시험도 씀) */
    public static boolean spearsAt(Bosses.Unit u, boolean gazeAfter) {
        Obj d = u.def.obj("spears");
        BossHel.M m = BossHel.mem(u);
        int volleys = (int) d.num("volleys");
        int gap = BossHel.windup(u, d.num("gap"));
        int fall = BossHel.windup(u, d.num("fall"));
        int last = (volleys - 1) * gap + fall;
        int after = (int) d.num("gazeAfter");
        m.body.want = null;
        BossHel.explain(u, "spears", "§b[보스] 망자의 창 비: §f헬이 팔을 들면 하늘에서 망자의 창이 쏟아집니다 (원) — 꽂힌 창은 남아 §e헬의 시선을 막아 줍니다§f (창 뒤에 숨기)");
        List<Bosses.Step> steps = new ArrayList<>();
        for (int v = 0; v < volleys; v++) {
            int vv = v;
            steps.add(step(v * gap, (x, n) -> {
                x.api.anim(x, "attack", null, BossHel.FAR, null);
                spearVolley(x, volleyPoints(x, vv), fall);
            }));
        }
        if (gazeAfter) {
            steps.add(step(last + after, (x, n) -> {
                List<ServerPlayer> ts = BossHel.targets(x);
                if (!ts.isEmpty()) BossHel.gaze(x, Tasks.now(), ts);
            }));
        }
        u.api.cast(u, "spears", last + after + 4, steps);
        return true;
    }

    /** 차례마다 창이 떨어질 곳: 0 = 모두의 자리 · 1 = 가운데 둘레 (ring) · 2 = 흩어짐 (다른 창에서 3칸 넘게) */
    static List<Vec3> volleyPoints(Bosses.Unit u, int v) {
        Obj d = u.def.obj("spears");
        Vec3 c = u.center;
        List<Vec3> out = new ArrayList<>();
        if (v == 0) {
            for (ServerPlayer p : BossHel.targets(u)) out.add(BossHel.floorAt(u, p.getX(), p.getZ()));
            return out;
        }
        if (v == 1) {
            int n = (int) d.num("ringCount");
            double r = d.num("ring");
            double a0 = random() * TAU;
            for (int i = 0; i < n; i++) out.add(BossHel.floorAt(u, c.x + Math.cos(a0 + i * TAU / n) * r, c.z + Math.sin(a0 + i * TAU / n) * r));
            return out;
        }
        double R = BossHel.arenaRadius(u);
        int n = (int) d.num("scatter");
        State S = st(u);
        for (int tries = 0; tries < 80 && out.size() < n; tries++) {
            double a = random() * TAU;
            double r = 5 + random() * (R - 8);
            Vec3 q = BossHel.floorAt(u, c.x + Math.cos(a) * r, c.z + Math.sin(a) * r);
            boolean ok = hdist(q, BossHel.feetOf(u)) > 3;
            for (Vec3 o : out) if (hdist(o, q) < 3.5) ok = false;
            for (Spear sp : S.spears) if (hdist(sp.at, q) < 3.0) ok = false;
            if (ok) out.add(q);
        }
        return out;
    }

    /** 창 한 차례: 자리마다 원 · 하늘의 창 → fall 틱에 꽂힘 (spearsTick) */
    static void spearVolley(Bosses.Unit u, List<Vec3> pts, int fall) {
        Obj d = u.def.obj("spears");
        State S = st(u);
        long now = Tasks.now();
        int stay = (int) d.num("stay");
        Vec3 from = BossHel.feetOf(u);
        for (Vec3 at : pts) {
            disc(u.dim, at, d.num("radius"), fall, BossHel.MARK);
            Vec3 lean = hdist(at, from) < 0.5 ? BossHel.dirOf(random() * TAU) : BossHel.dirTo(from, at);
            Vec3 axis = unit(new Vec3(lean.x * 0.38, -1, lean.z * 0.38));
            Vec3 sky = add(at, axis, -17);
            Vfx.Fx fx = RuneProps.fx(u.dim, at, fall + stay + 40);
            Quaternionf rot = handRot(axis.scale(-1), lean);
            Spear sp = new Spear(fx, at, axis, now + fall, now + fall + stay);
            sp.g = RuneProps.shape(fx, SPEAR, sky, rot, SPEAR_SCALE, SPEAR_BONE, BossHel.SOUL);
            Vfx.Group g = sp.g;
            Vec3 tip = add(at, axis, SPEAR_BURY);
            fx.on(Math.max(1, fall - 5), () -> g.move(tip, 5));
            S.spears.add(sp);
        }
        sound(u, snd(u, "charge"), from, 1.2, 1);
        play(u.dim, "item.trident.riptide_1", from, 0.6, 1.2);
    }

    /** 시험 · 사진첩: 이미 꽂힌 창 하나 (at = 땅 — stay 틱 동안 남음) */
    public static Spear plantSpear(Bosses.Unit u, Vec3 at) {
        Obj d = u.def.obj("spears");
        State S = st(u);
        long now = Tasks.now();
        int stay = (int) d.num("stay");
        Vec3 axis = unit(new Vec3(0.2, -1, 0.1));
        Vfx.Fx fx = RuneProps.fx(u.dim, at, stay + 30);
        Spear sp = new Spear(fx, at, axis, now, now + stay);
        sp.landed = true;
        sp.g = RuneProps.shape(fx, SPEAR, add(at, axis, SPEAR_BURY), handRot(axis.scale(-1), new Vec3(1, 0, 0)), SPEAR_SCALE, SPEAR_BONE, BossHel.SOUL);
        S.spears.add(sp);
        return sp;
    }

    /** 매 틱: 꽂힘 (원 안 피해 · 얼음 · 영혼) · 오래되면 부서짐 */
    static void spearsTick(Bosses.Unit u, State S, long now) {
        Obj d = u.def.obj("spears");
        double radius = d.num("radius");
        for (Iterator<Spear> it = S.spears.iterator(); it.hasNext();) {
            Spear sp = it.next();
            if (!sp.landed && now >= sp.landAt) {
                sp.landed = true;
                for (ServerPlayer p : BossHel.targets(u)) {
                    if (hdist(p.position(), sp.at) > radius + 0.3 || Math.abs(p.getY() - sp.at.y) > 3) continue;
                    Vec3 out = BossHel.dirTo(sp.at, p.position());
                    BossHel.hit(u, p, d.num("damage"), out.x * 0.5, out.z * 0.5, 0.5);
                }
                SkillFx.fx(u.dim, "rpg:shock_ring", up(sp.at, 0.1), Opt.of("dir", Vec3.ZERO, "size", radius, "life", 0.4, "color", BossHel.SOUL, "alpha", 0.9));
                for (int i = 0; i < 5; i++) {
                    double a = i * TAU / 5 + random() * 0.5;
                    double r = radius * (0.4 + random() * 0.5);
                    SkillFx.fx(u.dim, "rpg:ice_spike", new Vec3(sp.at.x + Math.cos(a) * r, sp.at.y, sp.at.z + Math.sin(a) * r), Opt.of("size", 0.9 + random() * 0.4,
                            "life", 0.9, "spin", random() * 30 - 15, "color", SPEAR_BONE, "alpha", 1.0));
                }
                BossHel.souls(u.dim, sp.at, 0.7, 6);
                play(u.dim, "item.trident.hit_ground", sp.at, 0.8, 1.2);
            }
            if (sp.landed && !sp.broken && now >= sp.until) breakSpear(u, sp);
            if (sp.broken) it.remove();
        }
    }

    static void breakSpear(Bosses.Unit u, Spear sp) {
        sp.broken = true;
        Vec3 mid = add(sp.at, sp.axis, -2.0);
        BossHel.souls(u.dim, mid, 0.6, 8);
        u.dim.sendParticles(ParticleTypes.SNOWFLAKE, mid.x, mid.y, mid.z, 14, 0.3, 1.2, 0.3, 0.05);
        play(u.dim, "block.glass.break", mid, 1.2, 0.8);
        sp.fx.end();
    }

    /**
     * 헬의 시선이 닿는 길이: from → dir 줄 (너비 width) 위에 꽂힌 창 (옆으로 cover 칸 안) 이 있으면 가장 가까운 창까지 (consume 이면 그 창이 부서짐 — 시선을 막음), 없으면 len.
     * BossHel.gazeAt 이 예고 줄 · 광선에 씀
     */
    public static double coverLen(Bosses.Unit u, Vec3 from, Vec3 dir, double len, double width, boolean consume) {
        State S = st(u);
        if (S == null || S.spears.isEmpty()) return len;
        double cover = u.def.obj("spears").num("cover");
        Vec3 side = BossHel.rightOf(BossHel.angOf(dir));
        Spear best = null;
        double bt = len;
        for (Spear sp : S.spears) {
            if (!sp.landed || sp.broken) continue;
            double vx = sp.at.x - from.x;
            double vz = sp.at.z - from.z;
            double t = vx * dir.x + vz * dir.z;
            double lat = Math.abs(vx * side.x + vz * side.z);
            if (t <= 0.8 || t >= bt || lat > width / 2 + cover) continue;
            best = sp;
            bt = t;
        }
        if (best != null && consume) {
            breakSpear(u, best);
            SkillFx.fx(u.dim, "rpg:bash_burst", up(best.at, 1.5), Opt.of("dir", dir.scale(-1), "size", 2.4, "life", 0.4, "color", BossHel.PALE, "alpha", 0.95));
        }
        return bt;
    }

    // ------------------------------------------------------------ 연계 · 겹쳐 쓰기

    public static boolean combo(Bosses.Unit u, long now, List<ServerPlayer> list) {
        BossHel.M m = BossHel.mem(u);
        State S = m.more;
        List<String> pool = new ArrayList<>(m.phase2 ? COMBO2 : COMBO1);
        if (S.lastCombo != null && pool.size() > 1) pool.remove(S.lastCombo);
        shuffle(pool);
        for (String id : pool) {
            if (comboAt(u, id, now, list)) return true;
        }
        return false;
    }

    /** 연계 하나 (시험 · 영상도 씀 — c:&lt;id&gt;) */
    public static boolean comboAt(Bosses.Unit u, String id, long now, List<ServerPlayer> list) {
        BossHel.M m = BossHel.mem(u);
        State S = m.more;
        Obj C = u.def.obj("combo");
        boolean ok = switch (id) {
            case "chainClaw" -> {
                if (!BossHel.chain(u, now, list)) yield false;
                queue(u, "claw");
                yield true;
            }
            case "riverHands" -> {
                if (!BossHel.river(u, now, list)) yield false;
                int wu = BossHel.windup(u, u.def.obj("river").num("windup"));
                handsOverlay(u, spotsOf(u), C.num("handsRadius"), wu + 4);
                yield true;
            }
            case "veilHands" -> {
                if (!BossHel.veil(u, now, list)) yield false;
                // 장막이 금빛 원까지 다 조여 드는 틱에 맞춰 솟음 (원 안에서 서로 비켜야 함)
                Obj v = u.def.obj("veil");
                int hw = BossHel.windup(u, 24);
                int at = (int) v.num("jump") + BossHel.windup(u, v.num("windup")) + (int) v.num("time") + 2 - hw;
                later(u, at, (x, n) -> handsOverlay(x, spotsOf(x), C.num("handsSmall"), hw));
                yield true;
            }
            case "blinkChain" -> {
                if (!BossHel.blink(u, now, list)) yield false;
                queue(u, "chain");
                yield true;
            }
            case "divideSpears" -> {
                if (!BossHel.divide(u, now, list)) yield false;
                int wu = BossHel.windup(u, u.def.obj("divide").num("windup"));
                Vec3 death = m.lastDivide;
                Vec3 from = m.lastDivideFrom != null ? m.lastDivideFrom : BossHel.feetOf(u);
                if (death != null) later(u, 6, (x, n) -> spearVolley(x, paleHalf(x, from, death), Math.max(10, wu - 12)));
                yield true;
            }
            default -> false;
        };
        if (ok) {
            S.lastCombo = id;
            Mmorpg.LOG.info("[hel] combo {}", id);
        }
        return ok;
    }

    static List<Vec3> spotsOf(Bosses.Unit u) {
        List<Vec3> out = new ArrayList<>();
        for (ServerPlayer p : BossHel.targets(u)) out.add(BossHel.floorAt(u, p.getX(), p.getZ()));
        return out;
    }

    /** 밝은 반쪽 (경계의 죽음 쪽 반대) 의 창 자리 여섯 */
    static List<Vec3> paleHalf(Bosses.Unit u, Vec3 from, Vec3 death) {
        double R = BossHel.arenaRadius(u);
        Vec3 c = u.center;
        List<Vec3> out = new ArrayList<>();
        for (int tries = 0; tries < 80 && out.size() < 6; tries++) {
            double a = random() * TAU;
            double r = 3 + random() * (R - 6);
            Vec3 q = BossHel.floorAt(u, c.x + Math.cos(a) * r, c.z + Math.sin(a) * r);
            if ((q.x - from.x) * death.x + (q.z - from.z) * death.z > -1.5) continue;
            boolean ok = true;
            for (Vec3 o : out) if (hdist(o, q) < 4) ok = false;
            if (ok) out.add(q);
        }
        return out;
    }

    /** 겹쳐 쓰는 망자의 손 (헬의 동작 없이 — 틀 밖): spots 원 → wu 틱 뒤 솟음 */
    static void handsOverlay(Bosses.Unit u, List<Vec3> spots, double radius, int wu) {
        if (spots.isEmpty()) return;
        double dmg = u.def.obj("hands").num("damage");
        List<Vec3> at = List.copyOf(spots);
        for (Vec3 s : at) {
            disc(u.dim, s, radius, wu, BossHel.MARK);
            u.dim.sendParticles(ParticleTypes.SCULK_SOUL, s.x, s.y + 0.3, s.z, 3, radius * 0.4, 0.1, radius * 0.4, 0.01);
        }
        sound(u, snd(u, "hands"), BossHel.feetOf(u), 0.9, 0.8);
        later(u, wu, (x, n) -> {
            for (ServerPlayer p : BossHel.targets(x)) {
                Vec3 from = null;
                for (Vec3 s : at) if (hdist(p.position(), s) <= radius + 0.3 && Math.abs(p.getY() - s.y) < 3) from = s;
                if (from == null) continue;
                Vec3 away = BossHel.dirTo(from, p.position());
                BossHel.hit(x, p, dmg, away.x * 0.3, away.z * 0.3, 0.7);
            }
            for (Vec3 s : at) BossHel.deadHand(x, s, radius);
            sound(x, snd(x, "rise"), BossHel.feetOf(x), 0.6, 1.2);
        });
    }

    // ------------------------------------------------------------ 장막 (2026-12-26 더 또렷하게 — 영상에서 옅었음)

    /** 헬헤임의 장막에 더함: 안쪽 검보라 겹 (같이 조여 듦) · 장막 앞의 3D 망자의 손 열둘 (솟아서 장막과 함께 가운데로) · 지켜보는 망자가 손을 뻗음 */
    static void veilExtra(Bosses.Unit u, Vec3 c, double R, double safe, int total, int time, double height) {
        State S = st(u);
        if (S.curtain2 != null) S.curtain2.drop();
        BossCurtain inner = BossCurtain.raise(u.dim, c, R - 0.9, height + 1.5, SHADOW);
        S.curtain2 = inner;
        later(u, total, (x, n) -> inner.close(safe + 0.5, time));
        later(u, total + time + 1, (x, n) -> {
            inner.drop();
            State xs = st(x);
            if (xs.curtain2 == inner) xs.curtain2 = null;
        });
        Vfx.Fx fx = RuneProps.fx(u.dim, c, total + time + 40);
        S.fxs.add(fx);
        int N = 12;
        double sc = 2.8 / (HAND_PX / 16.0);
        for (int i = 0; i < N; i++) {
            double a = i * TAU / N + random() * 0.18;
            Vec3 out = BossHel.dirOf(a);
            Vec3 at0 = add(c, out, R - 1.8);
            Vec3 at1 = add(c, out, safe + 1.3);
            Vec3 axis = unit(new Vec3(-out.x * 0.35, 1, -out.z * 0.35));
            Quaternionf rot = handRot(axis, out.scale(-1));
            Vfx.Prop p = RuneProps.prop(fx, HAND, add(at0, axis, -3.4), HAND_BASE, rot, sc * 0.8);
            int rise = Math.max(1, total - 12 + (i % 3) * 2);
            fx.on(rise, () -> p.to(at0, null, sc, 8));
            fx.on(total, () -> p.move(at1, time));
            fx.on(total + time + 2, () -> p.to(add(at1, axis, -3.4), null, sc * 0.7, 7));
            fx.on(total + time + 10, p::remove);
        }
        if (S.stage != null) for (RigActor a : S.stage.crowd) a.play("st_reach", 0.7F);
    }

    // ------------------------------------------------------------ 싸움터 (하늘의 두 눈 · 지켜보는 망자 · 얼음 금)

    public static final class Stage {
        Vfx.Fx eyes;
        Vfx.Sprite l;
        Vfx.Sprite r;
        Vec3 atL;
        Vec3 atR;
        double h;
        public final List<RigActor> crowd = new ArrayList<>();
        long nextBlink;
        long glareUntil;
        boolean glaring;
        boolean queen;
        long veinT0 = -1;
        int veinStep;

        /** 눈이 떠 있는지 (시험) */
        public boolean eyesUp() {
            return l != null && !l.gone();
        }
    }

    /** 싸움 시작 (이야기 헬은 없음): toward = 부른 사람에게서 가운데 쪽 (그 너머 하늘에 두 눈) */
    static void stageStart(Bosses.Enc enc, Vec3 toward) {
        State S = st(enc);
        if (S == null) return;
        Obj d = enc.def.objOrNull("stage");
        if (d == null) return;
        Stage G = new Stage();
        S.stage = G;
        Vec3 c = enc.center;
        double R = BossHel.arenaRadius(enc);
        // 두 눈 (보는 사람의 왼쪽 = 헬의 오른쪽 = 죽은 쪽 얼음빛 · 오른쪽 = 산 쪽 보랏빛)
        Vec3 mid = new Vec3(c.x + toward.x * d.num("eyesDist"), c.y + d.num("eyesHeight"), c.z + toward.z * d.num("eyesDist"));
        Vec3 right = new Vec3(-toward.z, 0, toward.x);
        G.h = d.num("eyesSize");
        int life = (int) (enc.def.obj("enrage").num("limit") + 8000);
        G.eyes = Vfx.at(enc.dim, mid, life);
        G.atL = add(mid, right, -G.h * 1.1);
        G.atR = add(mid, right, G.h * 1.1);
        G.l = G.eyes.sprite(EYE_DEAD, G.atL).frame(0).size(G.h);
        G.r = G.eyes.sprite(EYE_LIVE, G.atR).frame(0).size(G.h);
        for (Vfx.Sprite e : List.of(G.l, G.r)) e.play(2, 0, 4, 4, false);
        G.eyes.on(18, () -> idleEyes(G));
        double[] blink = pair(d, "blink");
        G.nextBlink = Tasks.now() + 80 + rnd((int) blink[0], (int) blink[1]);
        // 지켜보는 망자 (신전 담장 위 — 성문 · 뼈 첨탑 사이, 담장이 없으면 둑 위)
        int n = (int) d.num("crowd");
        double[] offs = {11, 38, 52, 79};
        for (int k = 0; k < 4 && G.crowd.size() < n; k++) {
            for (double o : offs) {
                if (G.crowd.size() >= n) break;
                Vec3 at = crowdSpot(enc.dim, c, R, Math.toRadians(k * 90 + o));
                if (at == null) continue;
                float yaw = RuneMob.yawOf(BossHel.dirTo(at, c));
                G.crowd.add(RigActor.spawn(enc.dim, at, yaw, CROWD_LOOK));
            }
        }
        Mmorpg.LOG.info("[hel] stage eyes at {} · crowd {}", mid, G.crowd.size());
    }

    /**
     * 지켜보는 망자가 설 곳 (a 쪽): 담장 고리 (반지름 R + 0.5 바로 밖 — 2026-12-26 CI 영상: 둑 R + 1.7 은 담장 칸이라 아무도 서지 못했음) 의 막힌 칸 위 (위 두 칸이 빔),
     * 담장이 없으면 (시험의 돌 바닥) 둑 R + 1.7 의 빈 칸. 둘 다 없으면 null
     */
    static Vec3 crowdSpot(ServerLevel level, Vec3 c, double R, double a) {
        double cos = Math.cos(a);
        double sin = Math.sin(a);
        for (double r = R + 0.55; r <= R + 2.6; r += 0.25) {
            BlockPos bp = BlockPos.containing(c.x + cos * r, c.y, c.z + sin * r);
            if (level.getBlockState(bp).isAir()) continue;
            if (level.getBlockState(bp.above()).isAir() && level.getBlockState(bp.above(2)).isAir()) return new Vec3(bp.getX() + 0.5, bp.getY() + 1.0, bp.getZ() + 0.5);
            return null;
        }
        Vec3 q = new Vec3(c.x + cos * (R + 1.7), c.y, c.z + sin * (R + 1.7));
        BlockPos bp = BlockPos.containing(q);
        return level.getBlockState(bp).isAir() && level.getBlockState(bp.above()).isAir() ? q : null;
    }

    static void idleEyes(Stage G) {
        if (G.eyes == null || G.l == null) return;
        int a = G.eyes.age();
        if (G.queen || G.glaring) {
            for (Vfx.Sprite e : List.of(G.l, G.r)) e.play(a, 4, 2, 4, true);
        } else {
            for (Vfx.Sprite e : List.of(G.l, G.r)) e.play(a, 3, 2, 8, true);
        }
    }

    /** 두 눈이 노려봄 (헬의 시선 동안) */
    static void glare(Bosses.Unit u, int ticks) {
        State S = st(u);
        if (S == null || S.stage == null || S.stage.eyes == null) return;
        Stage G = S.stage;
        G.glaring = true;
        G.glareUntil = Tasks.now() + ticks;
        idleEyes(G);
    }

    /** 두 눈에 번쩍 */
    static void eyeFlash(Bosses.Unit u, double k) {
        State S = st(u);
        if (S == null || S.stage == null || S.stage.eyes == null) return;
        Stage G = S.stage;
        int a = G.eyes.age();
        for (Vec3 at : List.of(G.atL, G.atR)) G.eyes.sprite(FLASH, at).size(G.h * k).play(a, 0, 8, 1, false).until(a + 10);
    }

    /** 각성 「망자의 여왕」: 지켜보는 망자가 무릎 꿇음 · 두 눈이 노려봄 · 바깥 마당으로 얼음 금 */
    static void awaken(Bosses.Unit u) {
        State S = st(u);
        if (S == null || S.stage == null) return;
        Stage G = S.stage;
        G.queen = true;
        idleEyes(G);
        eyeFlash(u, 1.6);
        for (RigActor a : G.crowd) a.play("st_kneel", 0.35F);
        G.veinT0 = Tasks.now();
        G.veinStep = 0;
    }

    /** 매 틱: 깜빡임 · 노려봄 끝 · 망자의 고개 · 눈의 혼불 · 얼음 금 */
    static void stageTick(Bosses.Unit u, Stage G, long now) {
        Obj d = u.def.obj("stage");
        if (G.glaring && now >= G.glareUntil) {
            G.glaring = false;
            idleEyes(G);
        }
        if (!G.glaring && !G.queen && now >= G.nextBlink && G.eyes != null && G.l != null && !G.l.gone()) {
            double[] blink = pair(d, "blink");
            G.nextBlink = now + rnd((int) blink[0], (int) blink[1]);
            int a = G.eyes.age();
            int[] fr = {2, 1, 0, 0, 1, 2};
            for (int i = 0; i < fr.length; i++) {
                int f = fr[i];
                for (Vfx.Sprite e : List.of(G.l, G.r)) e.play(a + i * 2, f, 1, 1, true);
            }
            G.eyes.on(a + fr.length * 2, () -> idleEyes(G));
        }
        if (now % 4 == 1 && !G.crowd.isEmpty()) {
            List<ServerPlayer> ps = fighters(u);
            for (RigActor a : G.crowd) {
                if (!a.alive()) continue;
                Vec3 head = up(a.position(), 1.62);
                ServerPlayer best = null;
                double bd = 40 * 40;
                for (ServerPlayer p : ps) {
                    double dd = p.distanceToSqr(head);
                    if (dd < bd) {
                        bd = dd;
                        best = p;
                    }
                }
                if (best == null) {
                    a.look(0F, 0F);
                    continue;
                }
                Vec3 to = best.getEyePosition().subtract(head);
                float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
                float rel = net.minecraft.util.Mth.wrapDegrees(yaw - a.yaw());
                float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z)));
                a.look(Math.max(-70F, Math.min(70F, rel)), Math.max(-30F, Math.min(30F, pitch)));
            }
        }
        if (now % 20 == 7) {
            for (RigActor a : G.crowd) {
                if (!a.alive()) continue;
                Vec3 h = up(a.position(), 1.6);
                u.dim.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, h.x, h.y, h.z, 1, 0.08, 0.05, 0.08, 0.0);
            }
        }
        if (G.veinT0 >= 0) veinTick(u, G, now);
    }

    /** 2페이즈 얼음 금: 굘 강 바깥에서 담장까지 여덟 갈래 (성문 · 다리 사이) — 2틱에 한 칸씩 · 밑은 청빙 (세 칸마다 바다 랜턴) */
    static void veinTick(Bosses.Unit u, Stage G, long now) {
        double r0 = ArenaThemes.HEL_RIVER + 1.6;
        double r1 = BossHel.arenaRadius(u) - 1.6;
        if ((now - G.veinT0) % 2 != 0) return;
        double r = r0 + G.veinStep;
        if (r > r1) {
            G.veinT0 = -1;
            return;
        }
        State S = st(u);
        Vec3 c = u.center;
        int fy = (int) Math.floor(c.y) - 1;
        BlockState glass = ArenaBlocks.state("minecraft:light_blue_stained_glass", null);
        BlockState ice = Blocks.BLUE_ICE.defaultBlockState();
        BlockState lamp = Blocks.SEA_LANTERN.defaultBlockState();
        for (int k = 0; k < 8; k++) {
            double a = Math.toRadians(22.5 + 45 * k) + Math.sin(r * 0.55 + k * 1.7) * 0.07;
            double x = c.x + Math.cos(a) * r;
            double z = c.z + Math.sin(a) * r;
            BlockPos top = new BlockPos((int) Math.floor(x), fy, (int) Math.floor(z));
            S.edits.set(u.dim, top, glass);
            S.edits.set(u.dim, top.below(), G.veinStep % 3 == 0 ? lamp : ice);
            if (G.veinStep % 2 == 1) {
                BlockPos side = top.offset(Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)) ? 0 : 1, 0, Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)) ? 1 : 0);
                S.edits.set(u.dim, side, glass);
                S.edits.set(u.dim, side.below(), ice);
            }
            u.dim.sendParticles(ParticleTypes.SNOWFLAKE, x, c.y + 0.3, z, 4, 0.3, 0.2, 0.3, 0.02);
            if (G.veinStep % 3 == 0) u.dim.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, c.y + 0.2, z, 1, 0.2, 0.05, 0.2, 0.01);
        }
        if (G.veinStep % 4 == 0) play(u.dim, "block.glass.place", c, 0.6 + G.veinStep * 0.03, 1.2);
        G.veinStep++;
    }

    static void stageEnd(Stage G) {
        for (RigActor a : G.crowd) a.remove();
        G.crowd.clear();
        if (G.eyes != null && G.l != null && !G.l.gone()) {
            int a = G.eyes.age();
            int[] fr = {2, 1, 0};
            for (int i = 0; i < fr.length; i++) {
                int f = fr[i];
                for (Vfx.Sprite e : List.of(G.l, G.r)) e.play(a + i * 3, f, 1, 1, true);
            }
            Vfx.Fx fx = G.eyes;
            fx.on(a + 12, fx::end);
        } else if (G.eyes != null) G.eyes.end();
    }
}
