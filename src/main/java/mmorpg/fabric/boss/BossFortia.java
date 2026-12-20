package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.Bosses.step;
import static mmorpg.fabric.boss.BossKit.disc;
import static mmorpg.fabric.boss.BossKit.fanMarks;
import static mmorpg.fabric.boss.BossKit.fighters;
import static mmorpg.fabric.boss.BossKit.hdist;
import static mmorpg.fabric.boss.BossKit.inFan;
import static mmorpg.fabric.boss.BossKit.knock;
import static mmorpg.fabric.boss.BossKit.lineMarks;
import static mmorpg.fabric.boss.BossKit.meleeTarget;
import static mmorpg.fabric.boss.BossKit.nearSegment;
import static mmorpg.fabric.boss.BossKit.pair;
import static mmorpg.fabric.boss.BossKit.play;
import static mmorpg.fabric.boss.BossKit.random;
import static mmorpg.fabric.boss.BossKit.rnd;
import static mmorpg.fabric.boss.BossKit.say;
import static mmorpg.fabric.boss.BossKit.snd;
import static mmorpg.fabric.boss.BossKit.title;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Js;
import mmorpg.core.Obj;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.npc.GodNpcs;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vanilla.Cutscene;
import mmorpg.fabric.vanilla.RigActor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 2026-12-19 신의 시험 — 포르티아 「물러서지 않는 불」 (불 · 전쟁의 신 — 5장 5-5 「성지의 맞짱」). 사용자: "스토리에 속성 신이랑 싸우는 갓도 넣고 싶음 스토리
 * 보스로 번개랑 불만 플레이어랑 싸우게 하고 싶은네" · 고른 것 "시험 맞짱" (신은 힘의 일부만 — 쓰러뜨리지 않고 인정받음) · "사람 크기 + 거대한 형상" · 다음 작업
 * "포르티아로". 기획 claude/god-bosses.md, 수치 BOSSES.fortia, 마당 ArenaThemes fortia (성벽 심장의 성지 — 방패 담장 · 가운데 화로 · 가장자리 타는 테).
 * <ul>
 * <li>규칙 하나: 안전한 곳은 늘 앞이다 (다른 보스와 거꾸로 — 멀어지면 맞고 다가서면 산다). 가장자리 타는 테에 밀려나면 타고 포르티아가 회복 ("물러섰잖아. 다시.")</li>
 * <li>몸: 보스 엔티티는 보이지 않는 맞는 칸 · 체력 · 보스 막대뿐 — 보이는 몸은 뼈 몸 배우 ({@link RigActor}). 1페이즈 = 변장한 티아 (붉은 머리 · 맨주먹 — tia 스킨),
 * 체력 phase2.at 에서 화로의 불씨가 솟아 변장이 타오르고 포르티아 (신 NPC 와 같은 스킨 · 흑요석 칼날 머리띠 · 창 · 화로 방패 · 등의 화살)</li>
 * <li>1페이즈 (티아): 정권 연타 (앞 부채꼴 셋) · 돌려차기 (둘레 고리 — 그녀 품이 안전) · 박치기 돌진 · 발 박기 (반격 자세 — 이때 치면 반격)</li>
 * <li>받아치기: 돌진 (박치기 · 방패) 의 금빛 번쩍임 동안 그녀 앞에서 치면 돌진이 멎고 빈틈. 피하면 그냥 지나감</li>
 * <li>2페이즈 (포르티아): 창 세 번 찌르기 · 방패 돌진 · 창 던지기 (꽂힌 창 둘레로 불기둥 고리가 번짐 — 그녀 곁만 안전) · 화로 방패 내려찍기 · 방패 성벽 (가장자리에서
 * 방패 줄이 조여 옴 — 그녀 곁으로)</li>
 * <li>끝 「물러서지 않는 불」 (체력 finale.at — 그 아래로는 깎이지 않음): 창을 땅에 박고 등 뒤에 거대한 불의 여신 · 불의 해일이 밀어냄 — 끝날 때 그녀 곁에 버텨 선
 * 사람이 있으면 불씨가 터지며 시험 통과 (Bosses.trial 글), 없으면 "물러섰잖아. 다시."</li>
 * </ul>
 * 화면 흔들림 없음 (스킬 · 보스 패턴 — 사용자 2026-11-18). 패턴 설명 글은 BossKit.hint* (BOSS_HINTS 가 꺼져 있으면 안 보임), 이야기 대사 · 받아치기 알림 ·
 * 페이즈 알림은 늘 보임.
 */
public final class BossFortia implements BossModule {
    static final String KEY = "fortia";
    /** 불 (공용 스킬 불과 같은 주황 · 밝은 심지) */
    public static final double[] FIRE = {1.0, 0.42, 0.12};
    public static final double[] EMBER = {1.0, 0.82, 0.45};
    /** 예고 (붉은 사암 바닥에서 보이는 진홍) */
    public static final double[] MARK = {1.0, 0.18, 0.1};
    /** 안전 (초록) */
    public static final double[] SAFE = {0.45, 1.0, 0.55};
    /** 받아치기 번쩍임 (금빛) */
    public static final double[] GLINT = {1.0, 0.88, 0.32};
    /** 빈틈 (분홍) */
    public static final double[] OPEN = {1.0, 0.45, 0.85};
    /** 발 박기 (반격 자세 — 붉은 기운) */
    public static final double[] STANCE = {1.0, 0.16, 0.06};
    static final double TAU = Math.PI * 2;
    static final double DEG = Math.PI / 180;
    static final long NEVER = Long.MAX_VALUE;
    /** 피해 숫자 앞 표시 (BOSS_HINTS.marks 일 때만 보임 — 배율은 늘) */
    public static final String OPEN_MARK = "§d빈틈 ";
    public static final String STANCE_MARK = "§c반격 ";
    /** 등장 (3인칭 연출 — 화로가 타오르고 티아가 맨손으로 섬, 이 틱 뒤 싸움) */
    public static final int ARRIVE = 120;
    /** 영상 (filmDemo): 사람 앞 몇 칸에 서는지 */
    static final double FILM_FRONT = 3.2;
    /** 거대한 불의 여신: 사람들 반대쪽에서 비켜 서는 각 (라디안) · 솟기 전 땅속 깊이 */
    static final double GIANT_SIDE = 0.28;
    static final double GIANT_SINK = 12;
    /** 시험 · 영상: 다음 pick 에서 이 패턴 (jab · kick · headbutt · stance · thrust · charge · throw · slam · wall · awaken · finale — 쓰면 비움) */
    public static String forceNext;
    /** 1페이즈 (티아) · 2페이즈 (포르티아) 패턴 */
    public static final List<String> P1 = List.of("jab", "kick", "headbutt", "stance");
    public static final List<String> P2 = List.of("thrust", "charge", "throw", "slam");
    /** 받아치기가 되는 돌진 */
    static final Set<String> DASHES = Set.of("headbutt", "charge");

    @Override
    public String key() {
        return KEY;
    }

    // ------------------------------------------------------------ 기억

    /** 싸움의 기억: 몸 · 패턴마다 다음 틱 · 다음 공격 · 빈틈 · 페이즈 · 배우 · 받아치기 · 발 박기 · 타는 테 · 창 · 방패 성벽 · 해일 · 영상 차례 */
    public static final class M extends Bosses.Mem {
        public final Body body = new Body();
        public final Map<String, Long> next = new HashMap<>();
        public long nextAttack;
        public long openUntil;
        public boolean phase2;
        public boolean phase2Pending;
        public boolean finale;
        public boolean finalePending;
        public long t0;
        public long phase2At = NEVER;
        public long wallAt = NEVER;
        public Move move;
        public int orbitDir = 1;
        public long flipAt;
        public long stepAt;
        public boolean dashing;
        public RigActor actor;
        /** 지금 배우의 모습 (tia · fortia) */
        public String actorKind;
        public RigActor giant;
        public double giantAng;
        public long giantT0;
        /** 받아치기: 금빛 번쩍임이 끝나는 틱 · 그 돌진 · 받아친 수 */
        public long flashUntil;
        public String flashKind;
        public int parries;
        /** 돌진에 맞은 사람 (돌진마다 한 번) */
        final Set<UUID> dashHit = new HashSet<>();
        /** 돌진 불꼬리 (지난 틱 발 자리) */
        Vec3 dashPrev;
        /** 발 박기 (반격 자세) 가 끝나는 틱 · 반격한 수 */
        public long stanceUntil;
        public int counters;
        final Map<UUID, Long> counterAt = new HashMap<>();
        /** 타는 테: 사람마다 마지막으로 태운 틱 · 말한 틱 · 회복한 틱 · 회복한 수 */
        final Map<UUID, Long> edgeAt = new HashMap<>();
        final Map<UUID, Long> edgeSaid = new HashMap<>();
        public long healAt = -NEVER / 2;
        public int edgeHeals;
        /** 던진 창 (꽂힌 동안) */
        public Spear spear;
        /** 방패 성벽: 방패 줄 · 가운데 · 처음 반지름 · 시작 틱 · 맞은 사람 */
        public Shields shields;
        public Vec3 wallCenter;
        public double wallR0;
        public long wallT0;
        final Set<UUID> wallHit = new HashSet<>();
        /** 물러서지 않는 불: 이번 해일의 시작 틱 · 길이 · 다시 한 수 · 지나간 해일 수 */
        public long finaleT0;
        public int finaleLen;
        public int finaleTries;
        public int waves;
        public boolean finaleDone;
        public ServerPlayer lastHitter;
        public final Set<String> told = new HashSet<>();
        /** 3인칭 연출 (돌아가는 장면 · 종류 arrive · awaken · ending — 모두 건너뛰면 그 뒤로 바로) */
        public Cutscene.Run scene;
        public String sceneKind;
        /** 영상 (Bosses.filmDemo): 남은 패턴 차례 · 단계 (0 = 1페이즈 · 1 = 2페이즈 · 2 = 끝) */
        public final Deque<String> demo = new ArrayDeque<>();
        public int demoStage = -1;
    }

    /** 몸: 자리 (x, z — 바닥 높이 + 높이 h), 몸 방향 yaw (라디안, +x 에서 +z 쪽으로), 패턴 중 돌아볼 쪽 want */
    public static final class Body {
        public double x;
        public double z;
        public double h;
        public double yaw;
        public Double want;
        double[] placed;
    }

    /** 움직임 (돌진 · 뛰기): from → to (바닥), 시작 틱 · 걸리는 틱 · 포물선 높이 · 처음 · 끝 높이 */
    public record Move(Vec3 from, Vec3 to, long t0, long time, double height, double h0, double h1, String kind) {}

    /** 이 싸움의 기억 (시작 전이면 null) */
    public static M mem(Bosses.Unit u) {
        return u != null && u.mem instanceof M m ? m : null;
    }

    // ------------------------------------------------------------ 도우미

    static boolean ok(Entity e) {
        return e != null && !e.isRemoved();
    }

    static Vec3 dirTo(Vec3 a, Vec3 b) {
        return BossVoidKnight.dirTo(a, b);
    }

    static double angOf(Vec3 d) {
        return Math.atan2(d.z, d.x);
    }

    static Vec3 dirOf(double a) {
        return new Vec3(Math.cos(a), 0, Math.sin(a));
    }

    static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    static Obj D(Bosses.Unit u) {
        return u.def.obj("drive");
    }

    static double arenaRadius(Bosses.Unit u) {
        return u.enc.def.obj("arena").num("radius");
    }

    /** 처음 나오는 패턴은 규칙을 알림 (싸움마다 한 번 — BOSS_HINTS.chat 일 때만 보임) */
    static void explain(Bosses.Unit u, String id, String text) {
        M m = mem(u);
        if (m == null || !m.told.add(id)) return;
        BossKit.hintSay(u, text);
    }

    /** 말하는 이 (1페이즈 티아 · 2페이즈 포르티아) */
    static String speaker(Bosses.Unit u) {
        M m = mem(u);
        return m != null && "fortia".equals(m.actorKind) ? "포르티아" : "티아";
    }

    /** 이야기 대사 (늘 보임 · 연출을 보는 사람은 아래 띠 자막으로 보므로 채팅은 뺌) */
    static void line(Bosses.Unit u, String text) {
        List<ServerPlayer> to = new ArrayList<>();
        for (ServerPlayer p : BossKit.audience(u)) if (!Cutscene.watching(p)) to.add(p);
        String who = speaker(u);
        say(u, (who.equals("티아") ? "§6[티아] §f" : "§c[포르티아] §f") + text, to);
    }

    /** 가운데에서 keep 칸 안 · 화로 (brazier 칸) 밖으로 */
    static Vec3 keepIn(Bosses.Unit u, double x, double z) {
        Vec3 c = u.center;
        double K = D(u).num("keep");
        double P = D(u).num("brazier");
        double dx = x - c.x;
        double dz = z - c.z;
        double r = Math.hypot(dx, dz);
        if (r > K) {
            dx = dx / r * K;
            dz = dz / r * K;
        } else if (r < P) {
            if (r < 1e-6) {
                dx = P;
                dz = 0;
            } else {
                dx = dx / r * P;
                dz = dz / r * P;
            }
        }
        return new Vec3(c.x + dx, c.y, c.z + dz);
    }

    /** 공격이 닿는 사람 (싸우는 사람 — 바닥 둘레 위아래 4칸) */
    static List<ServerPlayer> targets(Bosses.Unit u) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : fighters(u)) if (Math.abs(p.getY() - u.center.y) < 4) out.add(p);
        return out;
    }

    /** list 중 몸에서 가장 가까운 사람 (maxDist 안 — 없으면 null) */
    static ServerPlayer nearest(Bosses.Unit u, List<ServerPlayer> list, double maxDist) {
        Vec3 b = feetOf(u);
        List<ServerPlayer> pool = new ArrayList<>();
        for (ServerPlayer p : list) if (hdist(p.position(), b) <= maxDist && Math.abs(p.getY() - u.center.y) < 4) pool.add(p);
        return meleeTarget(u, pool, b);
    }

    /** list 중 몸에서 가장 먼 사람 (없으면 null) */
    static ServerPlayer farthest(Bosses.Unit u, List<ServerPlayer> list) {
        Vec3 b = feetOf(u);
        ServerPlayer best = null;
        double bd = -1;
        for (ServerPlayer p : list) {
            if (Math.abs(p.getY() - u.center.y) >= 4) continue;
            double d = hdist(p.position(), b);
            if (d > bd) {
                bd = d;
                best = p;
            }
        }
        return best;
    }

    /** 밀어내는 힘: 담장 가까이에서는 바깥 성분을 뺌 (필드 밖으로 날아가지 않게 — 타는 테까지는 밀림) */
    static double[] knockIn(Bosses.Unit u, ServerPlayer p, double kx, double kz) {
        Vec3 c = u.center;
        double rx = p.getX() - c.x;
        double rz = p.getZ() - c.z;
        double r = Math.hypot(rx, rz);
        if (r < arenaRadius(u) - 3 || r < 1e-6) return new double[] {kx, kz};
        double ux = rx / r;
        double uz = rz / r;
        double out = kx * ux + kz * uz;
        if (out <= 0) return new double[] {kx, kz};
        return new double[] {kx - ux * (out + 0.15), kz - uz * (out + 0.15)};
    }

    static ItemStack model(String id) {
        Identifier rl = Identifier.tryParse(id);
        if (rl == null) return ItemStack.EMPTY;
        ItemStack s = new ItemStack(Items.PAPER);
        s.set(DataComponents.ITEM_MODEL, rl);
        return s;
    }

    static int rgbInt(double[] c) {
        int r = (int) Math.round(clamp(c[0], 0, 1) * 255);
        int g = (int) Math.round(clamp(c[1], 0, 1) * 255);
        int b = (int) Math.round(clamp(c[2], 0, 1) * 255);
        return (r << 16) | (g << 8) | b;
    }

    /** 동작을 len 틱에 맞춘 빠르기 */
    static double fit(String motion, int len) {
        return Math.max(0.3, RigActor.ticksOf(motion, 1F) / (double) Math.max(4, len));
    }

    // ------------------------------------------------------------ 몸 · 배우

    /** 몸 (엔티티 자리): 바닥 높이 + h */
    public static Vec3 bodyOf(Bosses.Unit u) {
        Body b = mem(u).body;
        return new Vec3(b.x, u.center.y + b.h, b.z);
    }

    /** 몸 발밑 바닥 */
    public static Vec3 feetOf(Bosses.Unit u) {
        Body b = mem(u).body;
        return new Vec3(b.x, u.center.y, b.z);
    }

    /** 가슴 높이 (주먹 · 창끝이 나가는 곳) */
    static Vec3 chestOf(Bosses.Unit u) {
        Vec3 b = bodyOf(u);
        Vec3 f = dirOf(mem(u).body.yaw);
        return new Vec3(b.x + f.x * 0.4, b.y + 1.3, b.z + f.z * 0.4);
    }

    /**
     * 모습: tia = 변장 (붉은 머리 · 맨주먹 — 손에 든 것 없음), fortia = 신 NPC 와 같은 모습 (gods.json fortia — 머리띠 · 창 · 방패 · 등의 화살), giant = 마지막의 거대한
     * 불의 여신 (한 색 빛 · 늘 밝게). 해 질 녘 하늘 (sky) 이면 늘 밝게 — 어두워지는 마당에서도 또렷이
     */
    static RigActor.Look look(Bosses.Unit u, String kind) {
        return look(u.def, kind);
    }

    /** 모습 (보스 설정 def — 2026-12-19 5장 「ㄳ」 연출이 포르티아 설정으로 티아 · 거대한 불의 여신을 세울 때도) */
    public static RigActor.Look look(Obj def, String kind) {
        Obj A = def.obj("actor");
        RigActor.Look l;
        if ("tia".equals(kind)) {
            Obj T = A.obj("tia");
            l = new RigActor.Look(T.str("skin"), T.truthy("slim"), null, null, null);
        } else {
            GodNpcs.God g = GodNpcs.get(KEY);
            List<GodNpcs.Prop> props = new ArrayList<>(g != null ? g.props() : List.of());
            // 붉은 망토 (신 NPC 는 마네킹 프로필 망토 — 배우는 등 소품으로): 목 뒤 위 가운데에 걸고 아래 끝이 조금 뒤로
            String cape = A.strOrNull("cape");
            Identifier capeId = cape == null ? null : Identifier.tryParse(cape);
            if (capeId != null) props.add(0, new GodNpcs.Prop(capeId, 1F, List.of(new GodNpcs.Op("t", null, 0F, 24F, 2.05F), new GodNpcs.Op("r", "x", -7F, 0F, 0F))));
            l = new RigActor.Look(A.str("skin"), A.truthy("slim"), A.strOrNull("head"), A.strOrNull("main"), A.strOrNull("off")).withProps(props);
            if ("giant".equals(kind)) return l.light(rgbInt(BossKit.rgb(A, "light")));
        }
        return def.numOrNull("sky") != null ? l.bright() : l;
    }

    /** 몸 상태대로 배우 · 엔티티를 옮김 (엔티티는 그대로면 보내지 않음) */
    static void place(Bosses.Unit u) {
        M m = mem(u);
        Body b = m.body;
        if (m.actor != null) m.actor.moveTo(new Vec3(b.x, u.center.y + b.h, b.z), BossKit.yawOfAng(b.yaw));
        double[] k = {b.x, b.z, b.h, b.yaw};
        if (b.placed != null && Arrays.equals(b.placed, k) && ok(u.boss)) return;
        b.placed = k;
        u.api.pose(u, new Vec3(b.x, u.center.y + b.h, b.z), b.yaw);
    }

    /** 몸을 x, z 에 (keep 안 · 화로 밖), yaw 쪽을 보게, 땅 위. 시험도 씀 */
    public static void setBody(Bosses.Unit u, double x, double z, double yaw) {
        M m = mem(u);
        Vec3 at = keepIn(u, x, z);
        m.body.x = at.x;
        m.body.z = at.z;
        m.body.yaw = yaw;
        m.body.h = 0;
        m.body.want = null;
        m.move = null;
        place(u);
    }

    /** 동작 (배우가 있으면) */
    static void act(Bosses.Unit u, String motion, double speed) {
        M m = mem(u);
        if (m != null && m.actor != null) m.actor.play(motion, (float) speed);
    }

    /** 배우를 kind 모습으로 (지금 자리 · 방향 — 이미 그 모습이면 그대로) */
    static void dress(Bosses.Unit u, String kind) {
        M m = mem(u);
        if (m.actor != null && kind.equals(m.actorKind)) return;
        Vec3 at = bodyOf(u);
        if (m.actor != null) m.actor.remove();
        m.actor = RigActor.spawn(u.dim, at, BossKit.yawOfAng(m.body.yaw), look(u, kind));
        m.actorKind = kind;
    }

    /** 고개: 가장 가까운 사람 쪽 */
    static void lookTick(Bosses.Unit u, List<ServerPlayer> list) {
        M m = mem(u);
        if (m.actor == null) return;
        ServerPlayer t = nearest(u, list, 40);
        if (t == null) {
            m.actor.look(0, 0);
            return;
        }
        Vec3 b = bodyOf(u);
        double want = Math.toDegrees(Math.atan2(t.getZ() - b.z, t.getX() - b.x));
        double body = Math.toDegrees(m.body.yaw);
        double rel = ((want - body) % 360 + 540) % 360 - 180;
        double dy = t.getEyeY() - (b.y + 1.6);
        double pitch = -Math.toDegrees(Math.atan2(dy, Math.max(0.5, hdist(t.position(), b))));
        m.actor.look((float) rel, (float) pitch);
    }

    /** 패턴 동안: 원하는 쪽 (body.want) 으로 몸을 돌림 (제자리) */
    static void standTick(Bosses.Unit u) {
        Body b = mem(u).body;
        if (b.want != null) b.yaw = BossVoidKnight.turnToward(b.yaw, b.want, D(u).num("turn") * 1.5 * DEG);
        place(u);
    }

    /** 움직임 한 번 (to 는 keep 안 · 화로 밖 — free 면 그대로): time 틱, 포물선 height, 높이 h0 → h1 */
    static void startMove(Bosses.Unit u, Vec3 to, long time, double height, double h0, double h1, String kind, boolean free) {
        M m = mem(u);
        Vec3 dest = free ? new Vec3(to.x, u.center.y, to.z) : keepIn(u, to.x, to.z);
        m.move = new Move(feetOf(u), dest, Tasks.now(), Math.max(1, time), height, h0, h1, kind);
    }

    static void startMove(Bosses.Unit u, Vec3 to, long time, double height, String kind) {
        startMove(u, to, time, height, 0, 0, kind, false);
    }

    static void moveTick(Bosses.Unit u, long now) {
        M m = mem(u);
        Move mv = m.move;
        if (mv == null) return;
        Body b = m.body;
        double k = clamp((double) (now - mv.t0()) / mv.time(), 0, 1);
        b.x = mv.from().x + (mv.to().x - mv.from().x) * k;
        b.z = mv.from().z + (mv.to().z - mv.from().z) * k;
        b.h = mv.h0() + (mv.h1() - mv.h0()) * k + mv.height() * 4 * k * (1 - k);
        if (b.want != null) b.yaw = BossVoidKnight.turnToward(b.yaw, b.want, D(u).num("turn") * 2 * DEG);
        if (k >= 1) {
            m.move = null;
            b.h = mv.h1();
        }
        place(u);
    }

    /**
     * 공격 사이 움직임 (이나에와 같은 틀 — 뒤로 뛰지 않음: 물러서지 못하는 신): 가장 가까운 사람 쪽을 보며 — 멀면 달려듦, 그 사이면 orbit 칸 거리로 둘레를 돎
     * (2페이즈 × fast). 너무 붙어도 버팀
     */
    static void driveTick(Bosses.Unit u, long now, List<ServerPlayer> list) {
        M m = mem(u);
        Body b = m.body;
        Obj D = D(u);
        double fast = m.phase2 ? D.num("fast") : 1;
        Vec3 bp = feetOf(u);
        ServerPlayer t = nearest(u, list, 999);
        if (t == null) {
            m.dashing = false;
            place(u);
            return;
        }
        double d = hdist(t.position(), bp);
        double want = angOf(dirTo(bp, t.position()));
        b.yaw = BossVoidKnight.turnToward(b.yaw, want, D.num("turn") * DEG);
        if (Bosses.filmDemo) {
            // 영상: 사람 앞 (가운데 쪽에서 왼쪽으로 50° · FILM_FRONT 칸) 에 섬 — 영상 카메라 (사람 뒤에서 가운데를 봄) 안에, 검은 화로와 겹치지 않게
            Vec3 tp = t.position();
            Vec3 toC = hdist(tp, u.center) < 0.5 ? dirOf(b.yaw + Math.PI) : dirTo(tp, u.center);
            double fa = Math.toRadians(50);
            Vec3 fd = new Vec3(toC.x * Math.cos(fa) + toC.z * Math.sin(fa), 0, toC.z * Math.cos(fa) - toC.x * Math.sin(fa));
            Vec3 spot = keepIn(u, tp.x + fd.x * FILM_FRONT, tp.z + fd.z * FILM_FRONT);
            double dd = Math.hypot(spot.x - b.x, spot.z - b.z);
            if (dd > 0.05) {
                double st = Math.min(dd, dd > 3 ? D.num("dash") : 0.16);
                b.x += (spot.x - b.x) / dd * st;
                b.z += (spot.z - b.z) / dd * st;
            }
            m.dashing = false;
            place(u);
            return;
        }
        if (d > D.num("far")) {
            if (!m.dashing) {
                m.dashing = true;
                act(u, "dash", 1);
                play(u.dim, snd(u, "step"), bp, 0.8, 0.9);
            }
            double step = Math.min(D.num("dash") * fast, d - D.num("orbit"));
            Vec3 dir = dirTo(bp, t.position());
            Vec3 at = keepIn(u, b.x + dir.x * step, b.z + dir.z * step);
            b.x = at.x;
            b.z = at.z;
            if (now % 3 == 0) u.dim.sendParticles(ParticleTypes.FLAME, b.x, u.center.y + 0.2, b.z, 2, 0.25, 0.05, 0.25, 0.01);
        } else {
            m.dashing = false;
            if (now >= m.flipAt) {
                if (random() < 0.6) m.orbitDir = -m.orbitDir;
                double[] fl = pair(D, "flip");
                m.flipAt = now + rnd((int) fl[0], (int) fl[1]);
            }
            Vec3 radial = dirTo(t.position(), bp);
            Vec3 tan = new Vec3(-radial.z * m.orbitDir, 0, radial.x * m.orbitDir);
            // 물러서지 않음: 너무 붙으면 다가서지 않을 뿐 (뒤로 가는 몫은 0)
            double corr = clamp((D.num("orbit") - d) * 0.1, -0.1, 0);
            double sp = D.num("strafe") * fast;
            Vec3 v = new Vec3(tan.x * sp + radial.x * corr, 0, tan.z * sp + radial.z * corr);
            Vec3 at = keepIn(u, b.x + v.x, b.z + v.z);
            if (Math.hypot(at.x - (b.x + v.x), at.z - (b.z + v.z)) > 0.05) m.orbitDir = -m.orbitDir;
            b.x = at.x;
            b.z = at.z;
        }
        place(u);
        if (now >= m.stepAt) {
            m.stepAt = now + (m.dashing ? 6 : 11);
            play(u.dim, snd(u, "step"), bp, m.dashing ? 1.0 : 0.85, 0.5);
        }
    }

    // ------------------------------------------------------------ 연출 도우미

    /** 서서 일렁이는 불꽃 한 장 (rpg:fire_wall) */
    static void flame(ServerLevel dim, Vec3 at, double size, double life) {
        SkillFx.fx(dim, "rpg:fire_wall", at, Opt.of("size", size, "life", life, "color", FIRE, "alpha", 0.95, "spin", random() * 360));
    }

    /** 불씨 (위로 흩날림) */
    static void embers(ServerLevel dim, Vec3 at, double size) {
        SkillFx.fx(dim, "rpg:ember", at, Opt.of("size", size, "life", 0.8, "speed", 2.0, "color", EMBER, "alpha", 0.9));
    }

    /** 터지는 불 (충격파 · 불꽃 · 불씨) */
    static void blast(ServerLevel dim, Vec3 at, double radius) {
        SkillFx.fx(dim, "rpg:bash_burst", new Vec3(at.x, at.y + 1, at.z), Opt.of("dir", new Vec3(0, 0, 1), "size", radius * 1.1, "life", 0.45, "color", FIRE, "alpha", 0.95));
        SkillFx.fx(dim, "rpg:shock_ring", new Vec3(at.x, at.y + 0.1, at.z), Opt.of("dir", Vec3.ZERO, "size", radius, "life", 0.5, "color", FIRE, "alpha", 0.9));
        flame(dim, at, radius * 0.9, 0.6);
        embers(dim, new Vec3(at.x, at.y + 0.3, at.z), radius * 0.6);
    }

    /** 빈틈 시작: open 틱 동안 받는 피해 +opening.bonus */
    static void open(Bosses.Unit u, int ticks) {
        M m = mem(u);
        m.openUntil = Tasks.now() + ticks;
        Vec3 f = feetOf(u);
        play(u.dim, snd(u, "open"), f, 0.6, 0.6);
        for (ServerPlayer p : fighters(u)) {
            if (hdist(p.position(), f) <= 16) BossKit.hintFace(p, "§d§l빈틈! §f지금 공격", Opt.of("dist", 2.4, "up", 0.45));
        }
        explain(u, "open", "§d[보스] 빈틈: §f받아치기 · 내려찍기 · 방패 성벽 뒤 잠깐 숨을 고릅니다 — 그동안 받는 피해 +"
                + Js.str(Js.round(u.def.obj("opening").num("bonus") * 100)) + "%");
    }

    /** 빈틈인지 (시험) */
    public static boolean opened(Bosses.Unit u, long now) {
        M m = mem(u);
        return m != null && now < m.openUntil;
    }

    // ------------------------------------------------------------ 피해

    /** 부채꼴 안의 사람에게 피해 (몸 쪽에서 오는 공격 — 방패로 막을 수 있음) · 밀기 */
    static void hitFan(Bosses.Unit u, Vec3 apex, Vec3 dir, double radius, double cone, double damage, double push) {
        for (ServerPlayer p : targets(u)) {
            if (!inFan(p.position(), apex, dir, radius, cone, 0.5)) continue;
            Vec3 away = dirTo(apex, p.position());
            double[] kk = knockIn(u, p, (dir.x + away.x) * 0.5 * push, (dir.z + away.z) * 0.5 * push);
            bossHit(u, p, damage, Opt.of("knock", knock(kk[0], kk[1], 0.25), "directional", true));
        }
    }

    /** 보스의 한 방 (BossKit.bossHit) — 영상 (filmDemo) 에서는 밀지 않음: 영상 카메라가 사람을 따라가므로 밀려나면 그녀가 화면 밖으로 나감 */
    static boolean bossHit(Bosses.Unit u, ServerPlayer p, double damage, Opt o) {
        return BossKit.bossHit(u, p, damage, Bosses.filmDemo && o != null ? o.with("knock", null) : o);
    }

    /** 밀기 (Kit.knockback) — 영상에서는 밀지 않음 */
    static void shove(ServerPlayer p, double x, double z, double up) {
        if (!Bosses.filmDemo) Kit.knockback(p, x, z, up);
    }

    /** 불 피해 (발밑에서 솟는 불 — 방향 막기 없음 · 밀지 않음) */
    static void hitFire(Bosses.Unit u, ServerPlayer p, double damage) {
        bossHit(u, p, damage, Opt.of("noSource", true, "cause", "magic"));
    }

    // ------------------------------------------------------------ 타는 테 (가장자리)

    /** 가장자리 band 칸: 불꽃이 일렁이고, 그 안에 선 사람은 타고 (every 틱마다) 포르티아가 회복 (healEvery 틱에 한 번) — "물러섰잖아. 다시." */
    static void edgeTick(Bosses.Unit u, long now, List<ServerPlayer> list) {
        M m = mem(u);
        Obj E = u.def.obj("edge");
        double R = arenaRadius(u);
        double band = E.num("band");
        Vec3 c = u.center;
        if (now % 2 == 0) {
            for (int i = 0; i < 3; i++) {
                double a = random() * TAU;
                double r = R - band * random();
                u.dim.sendParticles(ParticleTypes.FLAME, c.x + Math.cos(a) * r, c.y + 0.15, c.z + Math.sin(a) * r, 1, 0.15, 0.1, 0.15, 0.015);
            }
        }
        if (now % 9 == 0) {
            double a = random() * TAU;
            double r = R - band * (0.3 + 0.5 * random());
            flame(u.dim, new Vec3(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r), 1.0 + random() * 0.8, 0.7);
        }
        if (u.immune && !m.finale) return;
        for (ServerPlayer p : list) {
            double r = hdist(p.position(), c);
            if (r <= R - band || Math.abs(p.getY() - c.y) > 4) continue;
            UUID id = p.getUUID();
            if (now - m.edgeAt.getOrDefault(id, -999L) < E.num("every")) continue;
            m.edgeAt.put(id, now);
            hitFire(u, p, E.num("damage"));
            flame(u.dim, p.position(), 1.5, 0.5);
            play(u.dim, snd(u, "burn"), p.position(), 1.2, 0.6);
            explain(u, "edge", "§e[보스] 타는 테: §f가장자리로 밀려나면 타고 포르티아가 회복합니다 — §e안전한 곳은 늘 앞");
            if (!m.finale && ok(u.boss) && now - m.healAt >= E.num("healEvery")) {
                m.healAt = now;
                m.edgeHeals++;
                double max = u.boss.getMaxHealth();
                u.boss.setHealth((float) Math.min(max, u.boss.getHealth() + max * E.num("heal")));
                Vec3 b = bodyOf(u);
                embers(u.dim, new Vec3(b.x, b.y + 1, b.z), 1.2);
                RuneKit.streak(u.dim, new Vec3(p.getX(), p.getY() + 0.6, p.getZ()), new Vec3(b.x, b.y + 1.1, b.z), FIRE, 0.1, 0.3);
            }
            if (now - m.edgeSaid.getOrDefault(id, -999L) >= 200) {
                m.edgeSaid.put(id, now);
                line(u, "물러섰잖아. 다시.");
            }
        }
    }

    // ------------------------------------------------------------ 패턴: 정권 연타 (티아)

    public static boolean jab(Bosses.Unit u, long now, List<ServerPlayer> list) {
        ServerPlayer t = nearest(u, list, u.def.obj("jab").num("reach") + 3);
        if (t == null) return false;
        return jabAt(u, dirTo(feetOf(u), t.position()));
    }

    /** 정권 연타: 앞 부채꼴 (reach · cone) 을 hits 번 — 칠 때마다 가까운 사람 쪽으로 다시 겨눔 */
    public static boolean jabAt(Bosses.Unit u, Vec3 dir0) {
        Obj J = u.def.obj("jab");
        M m = mem(u);
        int wu = (int) J.num("windup");
        int hits = (int) J.num("hits");
        int bt = (int) J.num("between");
        double reach = J.num("reach");
        double cone = J.num("cone");
        m.body.want = angOf(dir0);
        fanMarks(u.dim, feetOf(u), dir0, reach, cone, wu, MARK);
        act(u, "rn_hundred_fists", fit("rn_hundred_fists", wu + bt * hits));
        play(u.dim, snd(u, "swing"), feetOf(u), 1.3, 0.6);
        explain(u, "jab", "§e[보스] 정권 연타: §f앞 부채꼴을 세 번 — 옆으로");
        List<Bosses.Step> steps = new ArrayList<>();
        for (int i = 0; i < hits; i++) {
            final int k = i;
            steps.add(step(wu + (long) k * bt, (x, n) -> {
                M mm = mem(x);
                Vec3 f = feetOf(x);
                ServerPlayer tt = nearest(x, targets(x), reach + 2);
                Vec3 d = tt != null ? dirTo(f, tt.position()) : dirOf(mm.body.yaw);
                mm.body.want = angOf(d);
                if (k + 1 < hits) fanMarks(x.dim, f, d, reach, cone, bt, MARK);
                hitFan(x, f, d, reach, cone, J.num("damage"), 0.35);
                Vec3 fist = new Vec3(f.x + d.x * 1.3, f.y + 1.25, f.z + d.z * 1.3);
                SkillFx.ring(x.dim, fist, d, FIRE, 1.1, 0.25, 3.0);
                flame(x.dim, new Vec3(f.x + d.x * 2.2, f.y, f.z + d.z * 2.2), 1.4, 0.3);
                play(x.dim, snd(x, "punch"), fist, 0.9 + k * 0.1, 0.9);
            }));
        }
        u.api.cast(u, "jab", wu + bt * hits + 6, steps);
        return true;
    }

    /** 연타가 닿지 않으면: 대상 앞으로 달려든 뒤 다시 (영상 차례 맨 앞 · 시험은 forceNext) */
    static boolean jabToward(Bosses.Unit u, List<ServerPlayer> list, String id) {
        ServerPlayer t = nearest(u, list, 999);
        if (t == null) return false;
        M m = mem(u);
        Vec3 d = dirTo(t.position(), feetOf(u));
        Vec3 at = keepIn(u, t.getX() + d.x * 1.8, t.getZ() + d.z * 1.8);
        m.body.want = angOf(dirTo(feetOf(u), at));
        act(u, "dash", 1);
        play(u.dim, snd(u, "step"), feetOf(u), 1.1, 0.8);
        startMove(u, at, 8, 0.3, "dash");
        if (Bosses.filmDemo) m.demo.addFirst(id);
        else forceNext = id;
        return true;
    }

    // ------------------------------------------------------------ 패턴: 돌려차기 (티아)

    public static boolean kick(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj K = u.def.obj("kick");
        ServerPlayer t = nearest(u, list, K.num("radius") + 1.5);
        if (t == null) return false;
        return kickNow(u, dirTo(feetOf(u), t.position()));
    }

    /** 돌려차기: 발을 박고 windup 틱 뒤 둘레 고리 (inner 밖 · radius 안) 를 차서 밀어냄 — 그녀 품 (초록 원) 이 안전 */
    public static boolean kickNow(Bosses.Unit u, Vec3 face) {
        Obj K = u.def.obj("kick");
        M m = mem(u);
        int wu = (int) K.num("windup");
        double inner = K.num("inner");
        double R = K.num("radius");
        Vec3 f = feetOf(u);
        m.body.want = angOf(face);
        disc(u.dim, f, R, wu, MARK);
        disc(u.dim, f, inner, wu, SAFE, Opt.of("fill", false, "alpha", 1.0));
        act(u, "rn_counter_stance", fit("rn_counter_stance", wu));
        play(u.dim, snd(u, "charge"), f, 1.4, 0.6);
        explain(u, "kick", "§e[보스] 돌려차기: §f발을 박고 둘레를 찹니다 — §a그녀 품 (초록 원 안)§f이 안전");
        u.api.cast(u, "kick", wu + 12, step(Math.max(0, wu - 4), (x, n) -> act(x, "spin2", 1.4)), step(wu, (x, n) -> {
            Vec3 ff = feetOf(x);
            for (ServerPlayer p : targets(x)) {
                double d = hdist(p.position(), ff);
                if (d <= inner || d > R + 0.3) continue;
                Vec3 away = dirTo(ff, p.position());
                double[] kk = knockIn(x, p, away.x * K.num("push"), away.z * K.num("push"));
                bossHit(x, p, K.num("damage"), Opt.of("knock", knock(kk[0], kk[1], 0.35), "directional", true));
            }
            RuneKit.novaRing(x.dim, ff, inner, R - inner, FIRE, EMBER, Opt.of("life", 0.4));
            for (int i = 0; i < 10; i++) {
                double a = i * TAU / 10;
                flame(x.dim, new Vec3(ff.x + Math.cos(a) * (inner + R) / 2, ff.y, ff.z + Math.sin(a) * (inner + R) / 2), 1.2, 0.35);
            }
            play(x.dim, snd(x, "swing"), ff, 0.7, 1.0);
            play(x.dim, snd(x, "fire"), ff, 0.8, 0.8);
        }));
        return true;
    }

    // ------------------------------------------------------------ 패턴: 돌진 (박치기 — 티아 · 방패 — 포르티아) · 받아치기

    public static boolean dash(Bosses.Unit u, String id, List<ServerPlayer> list) {
        ServerPlayer t = nearest(u, list, 999);
        if (t == null) return false;
        return dashAt(u, id, dirTo(feetOf(u), t.position()));
    }

    /**
     * 돌진 (id = headbutt · charge): 고개를 숙이고 (방패를 앞으로) windup 틱 — 마지막 flash 틱은 금빛 번쩍임 (받아치기: 그녀 앞에서 치면 멎고 빈틈) — 뒤 앞으로
     * length 칸 들이받음 (폭 width — 지나가는 몸에 닿은 사람마다 한 번)
     */
    public static boolean dashAt(Bosses.Unit u, String id, Vec3 dir) {
        Obj X = u.def.obj(id);
        M m = mem(u);
        int wu = (int) X.num("windup");
        int flash = (int) Math.min(wu, X.num("flash"));
        double w = X.num("width");
        Vec3 f = feetOf(u);
        Vec3 end = keepIn(u, f.x + dir.x * X.num("length"), f.z + dir.z * X.num("length"));
        double L = hdist(f, end);
        int run = Math.max(3, (int) Math.ceil(L / X.num("speed")));
        boolean shield = id.equals("charge");
        m.body.want = angOf(dir);
        lineMarks(u.dim, f, end, w * 2, wu, MARK);
        act(u, shield ? "guard" : "rn_counter_stance", fit(shield ? "guard" : "rn_counter_stance", wu));
        play(u.dim, snd(u, "charge"), f, 0.9, 0.8);
        explain(u, "dash", "§e[보스] 돌진: §f금빛으로 번쩍이는 동안 §6정면에서 치면 받아치기§f — 멎고 §d빈틈§f. 아니면 옆으로");
        List<Bosses.Step> steps = new ArrayList<>();
        steps.add(step(wu - flash, (x, n) -> flashStart(x, id, flash)));
        steps.add(step(wu, (x, n) -> {
            M mm = mem(x);
            mm.flashUntil = 0;
            mm.dashHit.clear();
            mm.dashPrev = feetOf(x);
            mm.body.want = angOf(dirTo(feetOf(x), end));
            // 박차고 나감: 발밑 불꽃 터짐 · 뒤로 불티
            Vec3 f0 = feetOf(x);
            SkillFx.fx(x.dim, "rpg:shock_ring", new Vec3(f0.x, f0.y + 0.1, f0.z), Opt.of("dir", Vec3.ZERO, "size", 2.2, "life", 0.3, "color", FIRE, "alpha", 0.9));
            flame(x.dim, f0, 1.8, 0.35);
            startMove(x, end, run, 0.15, "dash");
            act(x, shield ? "jb_guardian_rush" : "rn_shield_rush", fit(shield ? "jb_guardian_rush" : "rn_shield_rush", run + 4));
            play(x.dim, snd(x, "dash"), feetOf(x), shield ? 0.8 : 1.1, 1.0);
        }));
        for (int k = 1; k <= run + 1; k++) steps.add(step(wu + k, (x, n) -> dashHits(x, id)));
        steps.add(step(wu + run + 2, (x, n) -> {
            Vec3 ff = feetOf(x);
            blast(x.dim, ff, shield ? 2.6 : 2.0);
            play(x.dim, snd(x, shield ? "clang" : "punch"), ff, 0.6, 1.2);
        }));
        u.api.cast(u, id, wu + run + 14, steps);
        return true;
    }

    /** 금빛 번쩍임 시작 (받아치기 창) */
    static void flashStart(Bosses.Unit u, String id, int ticks) {
        M m = mem(u);
        m.flashUntil = Tasks.now() + ticks;
        m.flashKind = id;
        Vec3 c = chestOf(u);
        Vec3 fwd = dirOf(m.body.yaw);
        SkillFx.ring(u.dim, c, fwd, GLINT, 2.0, Math.max(0.2, ticks / 20.0), 1.0);
        SkillFx.fx(u.dim, "rpg:bash_burst", c, Opt.of("dir", fwd, "size", 1.3, "life", Math.max(0.2, ticks / 20.0), "color", GLINT, "alpha", 0.95));
        u.dim.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 16, 0.3, 0.4, 0.3, 0.06);
        play(u.dim, snd(u, "clang"), c, 1.8, 1.2);
    }

    /** 돌진하는 몸에 닿은 사람 (돌진마다 한 번) */
    static void dashHits(Bosses.Unit u, String id) {
        M m = mem(u);
        Obj X = u.def.obj(id);
        Vec3 b = feetOf(u);
        Vec3 fwd = dirOf(m.body.yaw);
        for (ServerPlayer p : targets(u)) {
            if (m.dashHit.contains(p.getUUID()) || hdist(p.position(), b) > X.num("width") + 0.6) continue;
            m.dashHit.add(p.getUUID());
            Vec3 away = dirTo(b, p.position());
            double[] kk = knockIn(u, p, (fwd.x + away.x) * 0.6 * X.num("push"), (fwd.z + away.z) * 0.6 * X.num("push"));
            bossHit(u, p, X.num("damage"), Opt.of("knock", knock(kk[0], kk[1], 0.35), "directional", true));
            flame(u.dim, p.position(), 1.3, 0.35);
        }
        // 불꼬리: 지난 자리에서 지금 자리까지 가슴 높이 불줄기 · 발밑 불꽃 (빠른 돌진이 눈에 남게)
        if (m.dashPrev != null && hdist(m.dashPrev, b) > 0.2) {
            RuneKit.streak(u.dim, new Vec3(m.dashPrev.x, m.dashPrev.y + 1.0, m.dashPrev.z), new Vec3(b.x, b.y + 1.0, b.z), FIRE, 0.32, 0.3);
            flame(u.dim, m.dashPrev, 1.2, 0.3);
        }
        m.dashPrev = b;
        u.dim.sendParticles(ParticleTypes.FLAME, b.x, b.y + 0.6, b.z, 5, 0.3, 0.4, 0.3, 0.03);
    }

    /** 받아침: 돌진이 멎고 비틀 — 금빛 터짐 · 쇳소리 · 빈틈 */
    static void parried(Bosses.Unit u, ServerPlayer p) {
        M m = mem(u);
        m.flashUntil = 0;
        m.parries++;
        if (u.cast != null && DASHES.contains(u.cast.id)) u.cast = null;
        m.move = null;
        m.body.h = 0;
        place(u);
        Vec3 b = chestOf(u);
        SkillFx.fx(u.dim, "rpg:bash_burst", b, Opt.of("dir", dirTo(b, p.position()), "size", 2.4, "life", 0.45, "color", GLINT, "alpha", 1.0));
        RuneKit.novaRing(u.dim, feetOf(u), 0.4, 3.5, GLINT, EMBER, Opt.of("life", 0.5));
        u.dim.sendParticles(ParticleTypes.END_ROD, b.x, b.y, b.z, 30, 0.4, 0.5, 0.4, 0.25);
        play(u.dim, snd(u, "parry"), b, 0.8, 1.6);
        play(u.dim, snd(u, "clang"), b, 0.7, 1.6);
        act(u, "guard", 0.6);
        title(u, "", "§6받아쳤다!", List.of(p));
        if (m.told.add("parry_line")) line(u, m.phase2 ? "…좋은 손이네. 하나 더." : "오, 받아쳤어?");
        int open = (int) u.def.obj("parry").num("open");
        open(u, open);
        m.nextAttack = Math.max(m.nextAttack, Tasks.now() + open + 6);
    }

    /** 받아치기 창인지 (시험) */
    public static boolean flashing(Bosses.Unit u, long now) {
        M m = mem(u);
        return m != null && now < m.flashUntil;
    }

    // ------------------------------------------------------------ 패턴: 발 박기 (티아 — 반격 자세)

    public static boolean stance(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj S = u.def.obj("stance");
        M m = mem(u);
        int t = (int) S.num("ticks");
        m.stanceUntil = now + t;
        ServerPlayer tt = nearest(u, list, 999);
        if (tt != null) m.body.want = angOf(dirTo(feetOf(u), tt.position()));
        act(u, "rn_counter_stance", fit("rn_counter_stance", t));
        play(u.dim, snd(u, "charge"), feetOf(u), 0.6, 1.0);
        explain(u, "stance", "§e[보스] 발 박기: §f제자리 반격 자세 — §c이때 치면 반격§f합니다. 기다리세요");
        u.api.cast(u, "stance", t + 4, step(t, (x, n) -> mem(x).stanceUntil = 0));
        return true;
    }

    /** 반격: 친 사람에게 불 주먹 (2틱 뒤 — 방향 막기 없음 · 밀어냄) */
    static void counter(Bosses.Unit u, ServerPlayer p) {
        M m = mem(u);
        m.counters++;
        Tasks.later(2, () -> {
            if (!Bosses.live(u.enc) || !u.alive || p.isRemoved()) return;
            M mm = mem(u);
            Vec3 f = feetOf(u);
            mm.body.want = angOf(dirTo(f, p.position()));
            act(u, "rn_stone_fist", 1.6);
            Vec3 c = chestOf(u);
            Vec3 at = new Vec3(p.getX(), p.getY() + 1.0, p.getZ());
            RuneKit.streak(u.dim, c, at, FIRE, 0.22, 0.25);
            blast(u.dim, p.position(), 1.4);
            Vec3 away = dirTo(f, p.position());
            double[] kk = knockIn(u, p, away.x * 1.1, away.z * 1.1);
            bossHit(u, p, u.def.obj("stance").num("counter"), Opt.of("knock", knock(kk[0], kk[1], 0.4)));
            play(u.dim, snd(u, "counter"), at, 0.9, 1.2);
            if (mm.told.add("counter_line")) line(u, "지금은 아니지.");
        });
    }

    /** 반격 자세인지 (시험) */
    public static boolean stancing(Bosses.Unit u, long now) {
        M m = mem(u);
        return m != null && now < m.stanceUntil;
    }

    // ------------------------------------------------------------ 패턴: 창 세 번 찌르기 (포르티아)

    public static boolean thrust(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj T = u.def.obj("thrust");
        ServerPlayer t = nearest(u, list, T.num("reach") + 2);
        if (t == null) return false;
        return thrustAt(u, dirTo(feetOf(u), t.position()));
    }

    /** 창 찌르기: 앞으로 곧은 줄 (reach · 폭 width) 을 hits 번 — 찌를 때마다 가까운 사람 쪽으로 다시 겨눔 */
    public static boolean thrustAt(Bosses.Unit u, Vec3 dir0) {
        Obj T = u.def.obj("thrust");
        M m = mem(u);
        int wu = (int) T.num("windup");
        int hits = (int) T.num("hits");
        int bt = (int) T.num("between");
        double reach = T.num("reach");
        double w = T.num("width");
        Vec3 f0 = feetOf(u);
        m.body.want = angOf(dir0);
        lineMarks(u.dim, f0, new Vec3(f0.x + dir0.x * reach, f0.y, f0.z + dir0.z * reach), w, wu, MARK);
        act(u, "jb_lancer_triple", fit("jb_lancer_triple", wu + bt * hits));
        play(u.dim, snd(u, "swing"), f0, 0.9, 0.7);
        explain(u, "thrust", "§e[보스] 창 찌르기: §f앞으로 곧은 줄을 세 번 — 줄 옆으로 (그녀 곁도 줄 밖이면 안전)");
        List<Bosses.Step> steps = new ArrayList<>();
        for (int i = 0; i < hits; i++) {
            final int k = i;
            steps.add(step(wu + (long) k * bt, (x, n) -> {
                M mm = mem(x);
                Vec3 f = feetOf(x);
                ServerPlayer tt = nearest(x, targets(x), reach + 2);
                Vec3 d = k == 0 ? dir0 : (tt != null ? dirTo(f, tt.position()) : dirOf(mm.body.yaw));
                mm.body.want = angOf(d);
                Vec3 tip = new Vec3(f.x + d.x * reach, f.y, f.z + d.z * reach);
                for (ServerPlayer p : targets(x)) {
                    if (!nearSegment(p.position(), f, tip, w * 0.5 + 0.3)) continue;
                    double[] kk = knockIn(x, p, d.x * 0.8, d.z * 0.8);
                    bossHit(x, p, T.num("damage"), Opt.of("knock", knock(kk[0], kk[1], 0.2), "directional", true));
                }
                Vec3 c = chestOf(x);
                RuneKit.streak(x.dim, c, new Vec3(tip.x, c.y, tip.z), FIRE, 0.18, 0.22);
                for (int s = 1; s <= 3; s++) flame(x.dim, new Vec3(f.x + d.x * reach * s / 3.5, f.y, f.z + d.z * reach * s / 3.5), 1.0, 0.3);
                play(x.dim, snd(x, "spear"), c, 1.1 + k * 0.1, 0.9);
                // 다음 찌름 예고 (그때 가까운 사람 쪽)
                if (k + 1 < hits) {
                    ServerPlayer nt = nearest(x, targets(x), reach + 2);
                    Vec3 nd = nt != null ? dirTo(f, nt.position()) : d;
                    lineMarks(x.dim, f, new Vec3(f.x + nd.x * reach, f.y, f.z + nd.z * reach), w, bt, MARK);
                }
            }));
        }
        u.api.cast(u, "thrust", wu + bt * hits + 6, steps);
        return true;
    }

    // ------------------------------------------------------------ 패턴: 창 던지기 (포르티아)

    public static boolean throwSpear(Bosses.Unit u, long now, List<ServerPlayer> list) {
        ServerPlayer far = farthest(u, list);
        if (far == null) return false;
        Vec3 f = feetOf(u);
        Vec3 spot = keepIn(u, far.getX(), far.getZ());
        if (hdist(spot, f) < 6) {
            Vec3 d = dirTo(f, far.position());
            spot = keepIn(u, f.x + d.x * 8, f.z + d.z * 8);
        }
        return throwAt(u, spot);
    }

    /**
     * 창 던지기: spot 땅에 창을 꽂고 (fly 틱) 창 둘레에서 불기둥 고리 waves 겹이 번짐 (한 겹 step 칸 · between 틱마다) — 그녀 곁 (safe 칸 안 — 화로 방패가 막음) 만
     * 안전. 끝나면 창이 손으로 돌아옴
     */
    public static boolean throwAt(Bosses.Unit u, Vec3 spot) {
        Obj T = u.def.obj("throw");
        M m = mem(u);
        int wu = (int) T.num("windup");
        int fly = (int) T.num("fly");
        int waves = (int) T.num("waves");
        int bt = (int) T.num("between");
        double stepR = T.num("step");
        double safe = T.num("safe");
        m.body.want = angOf(dirTo(feetOf(u), spot));
        disc(u.dim, spot, 1.3, wu + fly, MARK);
        act(u, "throw_weapon", fit("throw_weapon", wu + 6));
        play(u.dim, snd(u, "charge"), feetOf(u), 1.0, 0.7);
        explain(u, "throw", "§e[보스] 창 던지기: §f꽂힌 창 둘레로 불기둥 고리가 번집니다 — §a그녀 곁 (초록 원)§f만 안전");
        int land = wu + fly;
        List<Bosses.Step> steps = new ArrayList<>();
        steps.add(step(wu, (x, n) -> {
            M mm = mem(x);
            if (mm.actor != null) mm.actor.hands(false, true);
            RuneKit.streak(x.dim, chestOf(x), new Vec3(spot.x, spot.y + 0.8, spot.z), FIRE, 0.16, Math.max(0.2, fly / 20.0));
            play(x.dim, snd(x, "spear"), chestOf(x), 0.8, 1.0);
        }));
        steps.add(step(land, (x, n) -> {
            M mm = mem(x);
            if (mm.spear != null) mm.spear.destroy();
            mm.spear = Spear.spawn(x, spot);
            blast(x.dim, spot, 1.6);
            play(x.dim, snd(x, "spearhit"), spot, 0.8, 1.2);
            disc(x.dim, spot, waves * stepR, waves * bt + 6, MARK, Opt.of("alpha", 0.9));
            disc(x.dim, feetOf(x), safe, waves * bt + 6, SAFE, Opt.of("fill", false, "alpha", 1.0));
            act(x, "guard", 0.5);
        }));
        for (int wv = 0; wv < waves; wv++) {
            final int k = wv;
            steps.add(step(land + 6 + (long) k * bt, (x, n) -> fireWave(x, spot, k * stepR, (k + 1) * stepR)));
        }
        int back = land + 6 + waves * bt + 4;
        steps.add(step(back, (x, n) -> {
            M mm = mem(x);
            if (mm.spear != null) {
                RuneKit.streak(x.dim, new Vec3(spot.x, spot.y + 0.8, spot.z), chestOf(x), FIRE, 0.14, 0.25);
                mm.spear.destroy();
                mm.spear = null;
            }
            if (mm.actor != null) mm.actor.hands(true, true);
            play(x.dim, snd(x, "spear"), chestOf(x), 1.3, 0.8);
        }));
        u.api.cast(u, "throw", back + 6, steps);
        return true;
    }

    /** 창 둘레 고리 (r0 ~ r1) 의 불기둥 — 그녀 곁 (safe) 은 막음 */
    static void fireWave(Bosses.Unit u, Vec3 spot, double r0, double r1) {
        Obj T = u.def.obj("throw");
        double safe = T.num("safe");
        Vec3 f = feetOf(u);
        for (ServerPlayer p : targets(u)) {
            double d = hdist(p.position(), spot);
            if (d < r0 - 0.4 || d > r1 + 0.4) continue;
            if (hdist(p.position(), f) <= safe + 0.2) continue;
            Vec3 away = dirTo(spot, p.position());
            shove(p, away.x * 0.5, away.z * 0.5, 0.35);
            hitFire(u, p, T.num("damage"));
        }
        double rm = (r0 + r1) / 2;
        int n = Math.max(8, (int) Math.round(rm * 2.4));
        double R = arenaRadius(u);
        for (int i = 0; i < n; i++) {
            double a = i * TAU / n + random() * 0.2;
            Vec3 at = new Vec3(spot.x + Math.cos(a) * rm, spot.y, spot.z + Math.sin(a) * rm);
            if (hdist(at, u.center) > R + 0.5 || hdist(at, f) <= safe) continue;
            flame(u.dim, at, 1.6 + random() * 0.6, 0.45);
        }
        SkillFx.fx(u.dim, "rpg:shock_ring", new Vec3(spot.x, spot.y + 0.1, spot.z), Opt.of("dir", Vec3.ZERO, "size", r1, "life", 0.45, "color", FIRE, "alpha", 0.85));
        play(u.dim, snd(u, "fire"), spot, 0.7 + r1 * 0.03, 1.0);
    }

    /** 꽂힌 창 (표시 엔티티 — 신 NPC 의 창 모델 · 조금 기울게) */
    public static final class Spear extends ElementHolder {
        final ItemDisplayElement el;

        Spear(ItemStack spear) {
            el = new ItemDisplayElement(spear);
            el.setItemDisplayContext(ItemDisplayContext.NONE);
            el.setDisplaySize(0F, 0F);
            el.setViewRange(2F);
            el.setBrightness(Brightness.FULL_BRIGHT);
            el.setTransformation(new Matrix4f().rotateZ((float) Math.toRadians(14)).rotateX((float) Math.toRadians(-8)).scale(1.4F));
            el.setOffset(new Vec3(0, 0.15, 0));
            addElement(el);
        }

        static Spear spawn(Bosses.Unit u, Vec3 at) {
            Spear s = new Spear(model(u.def.obj("actor").str("main")));
            ChunkAttachment.ofTicking(s, u.dim, at);
            return s;
        }
    }

    // ------------------------------------------------------------ 패턴: 화로 방패 내려찍기 (포르티아)

    public static boolean slam(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj S = u.def.obj("slam");
        Vec3 bp = feetOf(u);
        ServerPlayer t = null;
        double best = -1;
        for (ServerPlayer p : list) {
            double d = hdist(p.position(), bp);
            if (d < S.num("min") || d > S.num("max") || Math.abs(p.getY() - u.center.y) >= 4) continue;
            if (d > best) {
                best = d;
                t = p;
            }
        }
        if (t == null) return false;
        return slamTo(u, keepIn(u, t.getX(), t.getZ()));
    }

    /** 내려찍기 (spot = 떨어질 바닥): 원 예고 windup 틱 → jump 틱 동안 뛰어 화로 방패로 내려찍음 (원 안 피해 · 불) → 빈틈 */
    public static boolean slamTo(Bosses.Unit u, Vec3 spot) {
        Obj S = u.def.obj("slam");
        M m = mem(u);
        int wu = (int) S.num("windup");
        int jump = (int) S.num("jump");
        int open = (int) S.num("open");
        double r = S.num("radius");
        m.body.want = angOf(dirTo(feetOf(u), spot));
        disc(u.dim, spot, r, wu + jump, MARK);
        play(u.dim, snd(u, "charge"), feetOf(u), 0.7, 0.8);
        explain(u, "slam", "§e[보스] 방패 내려찍기: §f멀리 있는 사람에게 뛰어내립니다 — 원 밖으로, 내려앉은 뒤 §d빈틈");
        act(u, "jb_warrior_charge_slam", fit("jb_warrior_charge_slam", wu + jump + 6));
        u.api.cast(u, "slam", wu + jump + open + 8, step(Math.max(0, wu - 6), (x, n) -> {
            Vec3 f = feetOf(x);
            x.dim.sendParticles(ParticleTypes.FLAME, f.x, f.y + 0.2, f.z, 12, 0.5, 0.1, 0.5, 0.05);
        }), step(wu, (x, n) -> {
            startMove(x, spot, jump, S.num("height"), "slam");
            play(x.dim, snd(x, "dash"), feetOf(x), 0.8, 0.9);
        }), step(wu + jump, (x, n) -> {
            for (ServerPlayer p : targets(x)) {
                if (hdist(p.position(), spot) > r + 0.3) continue;
                Vec3 away = dirTo(spot, p.position());
                double[] kk = knockIn(x, p, away.x * 0.8, away.z * 0.8);
                bossHit(x, p, S.num("damage"), Opt.of("knock", knock(kk[0], kk[1], 0.45)));
            }
            blast(x.dim, spot, r);
            SkillFx.fx(x.dim, "rpg:ground_crack", new Vec3(spot.x, spot.y + 0.05, spot.z), Opt.of("dir", Vec3.ZERO, "spin", random() * 360, "size", r * 2, "life", 1.4,
                    "color", new double[] {0.25, 0.08, 0.04}, "alpha", 0.9));
            for (int i = 0; i < 8; i++) {
                double a = i * TAU / 8;
                flame(x.dim, new Vec3(spot.x + Math.cos(a) * r * 0.75, spot.y, spot.z + Math.sin(a) * r * 0.75), 1.6, 0.5);
            }
            play(x.dim, snd(x, "heavy"), spot, 1.0, 1.2);
            play(x.dim, snd(x, "clang"), spot, 0.5, 1.0);
            open(x, open);
        }));
        return true;
    }

    // ------------------------------------------------------------ 방패 성벽 (포르티아 — 때마다)

    /**
     * 방패 성벽: 가장자리 (가장 먼 사람 + 2.5칸 — 마당 반지름까지) 에서 방패 줄이 ticks 틱 동안 그녀 둘레 safe 칸까지 조여 옴. 지나가는 줄에 닿은 사람은 맞고 안쪽으로
     * 밀림 (한 번). 그녀 곁만 안전. 다 조이면 방패가 부서지고 빈틈
     */
    public static boolean wall(Bosses.Unit u, long now) {
        Obj W = u.def.obj("wall");
        M m = mem(u);
        int ticks = (int) W.num("ticks");
        double safe = W.num("safe");
        Vec3 f = feetOf(u);
        double far = 0;
        for (ServerPlayer p : targets(u)) far = Math.max(far, hdist(p.position(), f));
        double r0 = clamp(far + 2.5, safe + 6, arenaRadius(u) + 1);
        double[] ev = pair(W, "every");
        m.wallAt = Bosses.filmDemo ? NEVER : now + (long) (rnd((int) ev[0], (int) ev[1]) * u.cdMult) + ticks;
        if (m.shields != null) m.shields.destroy();
        m.shields = Shields.spawn(u, f, r0, model(u.def.obj("actor").str("off")));
        m.wallCenter = f;
        m.wallR0 = r0;
        m.wallT0 = now;
        m.wallHit.clear();
        ServerPlayer t = nearest(u, targets(u), 999);
        if (t != null) m.body.want = angOf(dirTo(f, t.position()));
        act(u, "jb_guardian_bulwark", fit("jb_guardian_bulwark", 30));
        disc(u.dim, f, safe, ticks, SAFE, Opt.of("fill", false, "alpha", 1.0));
        play(u.dim, snd(u, "wall"), f, 0.6, 2.0);
        play(u.dim, snd(u, "drum"), f, 0.5, 2.0);
        line(u, "방패 성벽. 물러설 데는 없어.");
        explain(u, "wall", "§e[보스] 방패 성벽: §f가장자리에서 방패 줄이 조여 옵니다 — §a그녀 곁 (초록 원)§f으로 들어가세요");
        u.api.cast(u, "wall", ticks + (int) W.num("open") + 4, step(ticks, (x, n) -> wallBreak(x)));
        return true;
    }

    /** 방패 줄이 조여 옴 (틱마다 — 반지름 · 닿은 사람) */
    static void wallTick(Bosses.Unit u, long now) {
        M m = mem(u);
        if (m.shields == null || m.shields.broken) return;
        Obj W = u.def.obj("wall");
        double safe = W.num("safe");
        double k = clamp((now - m.wallT0) / W.num("ticks"), 0, 1);
        double e = k * k * (3 - 2 * k) * 0.35 + k * 0.65;
        double r = m.wallR0 + (safe - m.wallR0) * e;
        m.shields.radius = (float) r;
        Vec3 c = m.wallCenter;
        for (ServerPlayer p : targets(u)) {
            if (m.wallHit.contains(p.getUUID())) continue;
            double d = hdist(p.position(), c);
            if (d <= safe + 0.2 || Math.abs(d - r) > 0.9) continue;
            m.wallHit.add(p.getUUID());
            Vec3 in = dirTo(p.position(), c);
            shove(p, in.x * 0.9, in.z * 0.9, 0.3);
            bossHit(u, p, W.num("damage"), Opt.of("noSource", true, "cause", "magic"));
            flame(u.dim, p.position(), 1.6, 0.4);
            play(u.dim, snd(u, "clang"), p.position(), 0.8, 1.0);
        }
        if (now % 3 == 0) {
            for (int i = 0; i < 4; i++) {
                double a = random() * TAU;
                u.dim.sendParticles(ParticleTypes.FLAME, c.x + Math.cos(a) * r, c.y + 0.3, c.z + Math.sin(a) * r, 1, 0.1, 0.2, 0.1, 0.02);
            }
        }
        if (now % 10 == 0) play(u.dim, snd(u, "wall"), c, 0.7 + k * 0.5, 1.2);
    }

    /** 다 조임: 방패가 부서지고 빈틈 */
    static void wallBreak(Bosses.Unit u) {
        M m = mem(u);
        Obj W = u.def.obj("wall");
        if (m.shields != null) {
            Vec3 c = m.wallCenter;
            double r = m.shields.radius;
            for (int i = 0; i < m.shields.count(); i++) {
                double a = i * TAU / m.shields.count();
                Vec3 at = new Vec3(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r);
                if (i % 2 == 0) flame(u.dim, at, 1.4, 0.4);
                u.dim.sendParticles(ParticleTypes.LAVA, at.x, at.y + 1, at.z, 1, 0.2, 0.2, 0.2, 0.0);
            }
            m.shields.destroy();
            m.shields = null;
            play(u.dim, snd(u, "break"), c, 0.8, 2.0);
            play(u.dim, snd(u, "break"), c, 0.6, 2.0);
        }
        open(u, (int) W.num("open"));
    }

    /** 방패 줄 (표시 엔티티 — 신 NPC 의 화로 방패 모델이 가운데를 보며 둘러섬 · 반지름은 모듈이 틱마다) */
    public static final class Shields extends ElementHolder {
        final Vec3 center;
        final ItemDisplayElement[] els;
        public float radius;
        boolean broken;
        int age;

        Shields(Vec3 center, float radius, ItemStack shield, int n) {
            this.center = center;
            this.radius = radius;
            els = new ItemDisplayElement[n];
            for (int i = 0; i < n; i++) {
                ItemDisplayElement e = new ItemDisplayElement(shield.copy());
                e.setItemDisplayContext(ItemDisplayContext.NONE);
                e.setInterpolationDuration(2);
                e.setTeleportDuration(2);
                e.setDisplaySize(0F, 0F);
                e.setViewRange(2F);
                e.setBrightness(Brightness.FULL_BRIGHT);
                addElement(e);
                els[i] = e;
            }
            pose();
        }

        static Shields spawn(Bosses.Unit u, Vec3 center, double r0, ItemStack shield) {
            int n = (int) clamp(Math.round(r0 * 2.6), 16, 40);
            Shields s = new Shields(center, (float) r0, shield, n);
            ChunkAttachment.ofTicking(s, u.dim, center);
            return s;
        }

        int count() {
            return els.length;
        }

        @Override
        protected void onTick() {
            age++;
            pose();
        }

        void pose() {
            int n = els.length;
            float rise = Math.min(1F, age / 8F);
            for (int i = 0; i < n; i++) {
                double a = i * TAU / n;
                // 방패 면 (모델 z) 이 가운데를 봄 — 이나에의 북과 같은 셈
                float phi = (float) Math.atan2(-Math.cos(a), -Math.sin(a));
                float s = 1.7F * rise;
                Matrix4f m = new Matrix4f().rotateY(phi).rotateX((float) Math.toRadians(4 * Math.sin(age * 0.2 + i))).scale(s).rotateY((float) Math.PI);
                els[i].setOffset(new Vec3(Math.cos(a) * radius, 0.95 - (1 - rise) * 1.6, Math.sin(a) * radius));
                els[i].setTransformation(m);
                els[i].startInterpolationIfDirty();
            }
        }
    }

    // ------------------------------------------------------------ 2페이즈: 불씨가 솟아 변장이 타오름

    /**
     * 체력 phase2.at: 화로의 불씨가 솟아 티아에게 — 변장이 타오르고 포르티아 (창 · 화로 방패 · 머리띠) 의 모습. roar 틱 무적 · 3인칭 연출 (화로 너머로 솟는 불씨 →
     * 타오르는 티아 → 낮은 데서 올려다본 포르티아)
     */
    public static void awaken(Bosses.Unit u, long now) {
        M m = mem(u);
        Obj P = u.def.obj("phase2");
        m.phase2 = true;
        m.phase2Pending = false;
        m.phase2At = now;
        u.immune = true;
        m.move = null;
        m.body.h = 0;
        m.flashUntil = 0;
        m.stanceUntil = 0;
        int roar = (int) P.num("roar");
        Vec3 c = u.center;
        ServerPlayer t = nearest(u, targets(u), 999);
        if (t != null) m.body.want = angOf(dirTo(feetOf(u), t.position()));
        act(u, "rn_awakening", fit("rn_awakening", 34));
        play(u.dim, snd(u, "charge"), c, 0.6, 2);
        play(u.dim, snd(u, "fire"), c, 0.5, 2);
        title(u, "§c§l물러서지 않는 불", "§f변장이 타오릅니다");
        m.scene = Cutscene.playWithoutSelf(u.dim, targets(u), awakenShots(u), List.of(
                new Cutscene.Line(4, 26, "티아", "제법인데. …조금만 진심."),
                new Cutscene.Line(30, roar - 2, "포르티아", "물러서라고? 못 해. 그건 내가 모르는 말이다.")), null);
        m.sceneKind = "awaken";
        m.nextAttack = now + roar + 10;
        List<Bosses.Step> steps = new ArrayList<>();
        // 화로의 불씨가 솟아 그녀에게 (불줄기)
        for (int i = 0; i < 8; i++) {
            final int k = i;
            steps.add(step(2 + k * 3, (x, n) -> {
                Vec3 cc = x.center;
                Vec3 top = new Vec3(cc.x, cc.y + 1.6, cc.z);
                RuneKit.streak(x.dim, top, chestOf(x), FIRE, 0.14 + k * 0.02, 0.3);
                flame(x.dim, new Vec3(cc.x, cc.y + 1, cc.z), 2.0 + k * 0.3, 0.5);
                embers(x.dim, chestOf(x), 0.8);
            }));
        }
        steps.add(step(20, (x, n) -> {
            Vec3 f = feetOf(x);
            for (int i = 0; i < 6; i++) flame(x.dim, new Vec3(f.x + (random() - 0.5) * 1.2, f.y, f.z + (random() - 0.5) * 1.2), 2.6, 0.6);
            play(x.dim, snd(x, "fire"), f, 0.6, 1.6);
        }));
        steps.add(step(26, (x, n) -> {
            Vec3 f = feetOf(x);
            blast(x.dim, f, 2.8);
            RuneKit.novaRing(x.dim, f, 0.5, 6, FIRE, EMBER, Opt.of("life", 0.6));
            dress(x, "fortia");
            act(x, "rn_guard_shout", fit("rn_guard_shout", 30));
            play(x.dim, snd(x, "roar"), f, 0.7, 2.5);
            play(x.dim, snd(x, "bell"), f, 0.6, 2.0);
        }));
        steps.add(step(Math.max(1, roar - 4), (x, n) -> awakenDone(x)));
        u.api.cast(u, "awaken", roar, steps);
    }

    /** 2페이즈 전환 끝 (연출을 다 봤거나 모두 건너뜀): 포르티아 모습 · 싸움 다시 (방패 성벽 first 틱 뒤) */
    static void awakenDone(Bosses.Unit u) {
        M m = mem(u);
        if (u.cast != null && "awaken".equals(u.cast.id)) u.cast = null;
        dress(u, "fortia");
        if (!u.immune) return;
        u.immune = false;
        long now = Tasks.now();
        m.wallAt = now + (long) u.def.obj("wall").num("first");
        m.nextAttack = Math.max(m.nextAttack, now + 10);
        for (String id : P2) m.next.putIfAbsent(id, now + (long) (u.def.obj(id).numOrNull("first") != null ? u.def.obj(id).num("first") : 30));
    }

    /** 전환 연출의 컷: ① 옆에서 티아 (화로의 불씨가 솟아 들어감) ② 그녀 발치 낮은 데서 올려다본 포르티아 */
    static List<Cutscene.Shot> awakenShots(Bosses.Unit u) {
        M m = mem(u);
        Vec3 c = u.center;
        Vec3 b = feetOf(u);
        ServerPlayer p = nearest(u, targets(u), 999);
        Vec3 toP = p != null ? dirTo(b, p.position()) : dirOf(m.body.yaw);
        Vec3 side = new Vec3(-toP.z, 0, toP.x);
        Vec3 chest = new Vec3(b.x, b.y + 1.4, b.z);
        // ① 옆에서: 그녀와 화로 사이 (화로 쪽으로 3칸까지) 를 6칸 옆 — 사람들 쪽 — 에서 봄 (화로에서 솟은 불씨가 화면을 가로질러 그녀에게)
        Vec3 toC = hdist(b, c) < 0.5 ? dirOf(m.body.yaw) : dirTo(b, c);
        double dC = Math.min(hdist(b, c) * 0.5, 3.0);
        Vec3 sideC = new Vec3(-toC.z, 0, toC.x);
        if (sideC.x * toP.x + sideC.z * toP.z < 0) sideC = sideC.scale(-1);
        Vec3 mid = new Vec3(b.x + toC.x * dC, b.y, b.z + toC.z * dC);
        Vec3 a1 = new Vec3(mid.x + sideC.x * 6.2, b.y + 2.8, mid.z + sideC.z * 6.2);
        Vec3 a2 = new Vec3(mid.x + sideC.x * 4.8 - toC.x * 0.6, b.y + 2.0, mid.z + sideC.z * 4.8 - toC.z * 0.6);
        Vec3 b1 = new Vec3(b.x + toP.x * 3.2 + side.x * 1.6, b.y + 0.5, b.z + toP.z * 3.2 + side.z * 1.6);
        Vec3 b2 = new Vec3(b.x + toP.x * 2.6 - side.x * 1.2, b.y + 0.4, b.z + toP.z * 2.6 - side.z * 1.2);
        int roar = (int) u.def.obj("phase2").num("roar");
        return List.of(new Cutscene.Shot(a1, a2, new Vec3(mid.x, b.y + 1.3, mid.z), chest, 28),
                new Cutscene.Shot(b1, b2, new Vec3(chest.x, chest.y + 0.4, chest.z), new Vec3(chest.x, chest.y + 0.7, chest.z), roar - 28));
    }

    // ------------------------------------------------------------ 끝: 물러서지 않는 불

    /**
     * 물러서지 않는 불 (체력 finale.at): 무적 — 창을 땅에 박고, 등 뒤 (사람들 반대쪽 가장자리 밖) 에 거대한 불의 여신이 솟음. ticks 틱 동안 every 틱마다 불의 해일이
     * 밀어냄 (far 칸 밖이면 탐). 끝날 때 누군가 그녀 near 칸 안에 버텨 서 있으면 불씨가 터지며 시험 통과, 아무도 없으면 "물러섰잖아. 다시." (해일을 처음부터)
     */
    public static void finale(Bosses.Unit u, long now) {
        M m = mem(u);
        m.finale = true;
        m.finalePending = false;
        u.immune = true;
        m.openUntil = 0;
        m.flashUntil = 0;
        m.stanceUntil = 0;
        m.move = null;
        m.body.h = 0;
        if (m.shields != null) {
            m.shields.destroy();
            m.shields = null;
        }
        if (m.spear != null) {
            m.spear.destroy();
            m.spear = null;
        }
        dress(u, "fortia");
        if (m.actor != null) m.actor.hands(true, true);
        ServerPlayer t = nearest(u, targets(u), 999);
        if (t != null) m.body.want = angOf(dirTo(feetOf(u), t.position()));
        act(u, "jb_guardian_ult", fit("jb_guardian_ult", 30));
        Vec3 c = u.center;
        title(u, "§c§l물러서지 않는 불", "§f불의 해일을 뚫고 그녀 곁에 버텨 서세요");
        line(u, "자, 마지막이다. 물러서지 마.");
        play(u.dim, snd(u, "roar"), c, 0.5, 3);
        play(u.dim, snd(u, "bell"), c, 0.5, 2.5);
        // 거대한 불의 여신 (사람들 무게 중심의 반대쪽 — 없으면 포르티아 등 뒤)
        double sx = 0;
        double sz = 0;
        int n = 0;
        for (ServerPlayer p : targets(u)) {
            sx += p.getX();
            sz += p.getZ();
            n++;
        }
        m.giantAng = n > 0 ? angOf(dirTo(new Vec3(sx / n, c.y, sz / n), c)) : m.body.yaw + Math.PI;
        if (n > 0 && Math.hypot(sx / n - c.x, sz / n - c.z) < 1) m.giantAng = m.body.yaw + Math.PI;
        m.giantAng += GIANT_SIDE;
        double gr = arenaRadius(u) + 4;
        Vec3 gAt = new Vec3(c.x + Math.cos(m.giantAng) * gr, c.y - GIANT_SINK, c.z + Math.sin(m.giantAng) * gr);
        if (m.giant != null) m.giant.remove();
        m.giant = RigActor.spawn(u.dim, gAt, BossKit.yawOfAng(m.giantAng + Math.PI), look(u, "giant"));
        m.giant.scaleTo(2F);
        m.giantT0 = now;
        Tasks.later(18, () -> {
            RigActor g = mem(u) != null ? mem(u).giant : null;
            if (g != null && g.alive()) g.play("rn_guard_shout", 0.7F);
        });
        finaleRun(u, now);
    }

    /** 불의 해일 한 판 (ticks 틱 — 영상은 짧게): 끝에 버텨 섰는지 봄 */
    static void finaleRun(Bosses.Unit u, long now) {
        M m = mem(u);
        Obj F = u.def.obj("finale");
        int len = (int) (F.num("ticks") * (Bosses.filmDemo ? 0.6 : 1));
        m.finaleT0 = now;
        m.finaleLen = len;
        disc(u.dim, feetOf(u), F.num("near"), len, SAFE, Opt.of("fill", false, "alpha", 1.0));
        u.api.cast(u, "finale", len + 2, step(len, (x, t) -> finaleEnd(x)));
    }

    /** 해일 (틱마다): every 틱마다 그녀에게서 바깥으로 불의 고리 — 사람을 밀어냄 · far 칸 밖이면 탐 */
    static void finaleTick(Bosses.Unit u, long now) {
        M m = mem(u);
        if (!m.finale || m.finaleDone || m.finaleT0 <= 0) return;
        Obj F = u.def.obj("finale");
        long t = now - m.finaleT0;
        if (t < 0 || t >= m.finaleLen) return;
        Vec3 f = feetOf(u);
        if (t % 20 == 0) disc(u.dim, f, F.num("near"), 20, SAFE, Opt.of("fill", false, "alpha", 1.0));
        if (t % (long) F.num("every") != 0) return;
        m.waves++;
        double push = F.num("push");
        for (ServerPlayer p : targets(u)) {
            double d = hdist(p.position(), f);
            Vec3 out = d < 0.3 ? dirOf(random() * TAU) : dirTo(f, p.position());
            shove(p, out.x * push, out.z * push, 0.05);
            if (d > F.num("far")) hitFire(u, p, F.num("damage"));
        }
        RuneKit.novaRing(u.dim, f, 0.8, F.num("far") + 3, FIRE, EMBER, Opt.of("life", 0.45));
        for (int i = 0; i < 6; i++) {
            double a = random() * TAU;
            double r = 2 + random() * 8;
            flame(u.dim, new Vec3(f.x + Math.cos(a) * r, f.y, f.z + Math.sin(a) * r), 1.4 + random(), 0.4);
        }
        if (t % 20 == 0) play(u.dim, snd(u, "fire"), f, 0.6 + random() * 0.2, 2.0);
    }

    /** 해일 끝: 그녀 곁 (near) 에 버텨 선 사람이 있으면 통과 장면, 없으면 다시 (영상은 늘 통과) */
    static void finaleEnd(Bosses.Unit u) {
        M m = mem(u);
        if (m == null || m.finaleDone) return;
        Obj F = u.def.obj("finale");
        Vec3 f = feetOf(u);
        boolean held = Bosses.filmDemo;
        for (ServerPlayer p : targets(u)) if (hdist(p.position(), f) <= F.num("near") + 0.3) held = true;
        if (!held) {
            m.finaleTries++;
            line(u, "물러섰잖아. 다시.");
            play(u.dim, snd(u, "fire"), f, 0.5, 2.0);
            finaleRun(u, Tasks.now());
            return;
        }
        m.finaleDone = true;
        endingRun(u);
    }

    /** 통과 장면: 불씨가 터짐 → "안 물러섰네. 끝까지." → "물러서는 법은 안 가르쳐 준다. 나도 몰라서." → 시험 통과 */
    static void endingRun(Bosses.Unit u) {
        M m = mem(u);
        Vec3 f = feetOf(u);
        m.scene = Cutscene.playWithoutSelf(u.dim, targets(u), endingShots(u), List.of(
                new Cutscene.Line(8, 30, "포르티아", "안 물러섰네. 끝까지."),
                new Cutscene.Line(30, 58, "포르티아", "물러서는 법은 안 가르쳐 준다. 나도 몰라서.")), null);
        m.sceneKind = "ending";
        act(u, "rn_guard_shout", 0.8);
        u.api.cast(u, "ending", 62, step(2, (x, t) -> {
            Vec3 ff = feetOf(x);
            Vec3 cc = x.center;
            // 불씨가 터짐: 화로 · 그녀 둘레 · 하늘로
            blast(x.dim, ff, 4.0);
            RuneKit.novaRing(x.dim, ff, 0.5, 10, FIRE, EMBER, Opt.of("life", 0.7));
            for (int i = 0; i < 10; i++) {
                double a = i * TAU / 10;
                flame(x.dim, new Vec3(ff.x + Math.cos(a) * 3, ff.y, ff.z + Math.sin(a) * 3), 2.4, 0.7);
            }
            flame(x.dim, new Vec3(cc.x, cc.y + 1, cc.z), 4.5, 1.0);
            embers(x.dim, new Vec3(cc.x, cc.y + 2, cc.z), 3.0);
            x.dim.sendParticles(ParticleTypes.LAVA, ff.x, ff.y + 1, ff.z, 30, 2.0, 1.0, 2.0, 0.0);
            play(x.dim, snd(x, "roar"), ff, 0.6, 3);
            play(x.dim, snd(x, "bell"), ff, 0.9, 3);
            RigActor g = mem(x).giant;
            if (g != null) g.play("rn_guard_shout", 0.9F);
        }), step(16, (x, t) -> act(x, "shop_hand", 0.8)), step(58, (x, t) -> passed(x)));
        line(u, "안 물러섰네. 끝까지.");
        Tasks.later(30, () -> {
            if (Bosses.live(u.enc) && u.alive) line(u, "물러서는 법은 안 가르쳐 준다. 나도 몰라서.");
        });
        if (ok(u.boss)) u.boss.setHealth(Math.max(1F, (float) (u.boss.getMaxHealth() * u.def.obj("finale").num("at"))));
        play(u.dim, snd(u, "charge"), f, 0.5, 2);
    }

    /** 끝 연출의 컷: ① 해일이 걷힌 마당 — 버텨 선 사람 뒤에서 포르티아 ② 그녀 곁 낮은 데서 (불씨가 터짐 · 웃음) */
    static List<Cutscene.Shot> endingShots(Bosses.Unit u) {
        Vec3 b = feetOf(u);
        ServerPlayer p = nearest(u, targets(u), 999);
        Vec3 toP = p != null ? dirTo(b, p.position()) : dirOf(mem(u).body.yaw);
        Vec3 side = new Vec3(-toP.z, 0, toP.x);
        Vec3 chest = new Vec3(b.x, b.y + 1.4, b.z);
        Vec3 a1 = new Vec3(b.x + toP.x * 7 + side.x * 2.5, b.y + 2.2, b.z + toP.z * 7 + side.z * 2.5);
        Vec3 a2 = new Vec3(b.x + toP.x * 5.5 + side.x * 1.5, b.y + 1.8, b.z + toP.z * 5.5 + side.z * 1.5);
        Vec3 b1 = new Vec3(b.x + toP.x * 2.6 - side.x * 1.8, b.y + 1.0, b.z + toP.z * 2.6 - side.z * 1.8);
        Vec3 b2 = new Vec3(b.x + toP.x * 2.2 - side.x * 0.9, b.y + 1.3, b.z + toP.z * 2.2 - side.z * 0.9);
        return List.of(new Cutscene.Shot(a1, a2, chest, chest, 26), new Cutscene.Shot(b1, b2, chest, new Vec3(chest.x, chest.y + 0.2, chest.z), 32));
    }

    /** 시험 통과: 엔진의 쓰러짐 길 (보상 · 퀘스트 · Bosses.trial 글) — 모듈 dying 이 인사 */
    static void passed(Bosses.Unit u) {
        M m = mem(u);
        if (m == null || !u.alive || !Bosses.live(u.enc)) return;
        u.immune = false;
        ServerPlayer by = m.lastHitter != null && !m.lastHitter.isRemoved() ? m.lastHitter : nearest(u, targets(u), 999);
        Bosses.unitDied(u.enc, u, by);
    }

    /** 거대한 불의 여신: 솟아오름 (giantT0 부터 40틱 — 크기 2 → giant · 땅속에서 위로), 그 뒤 숨 쉬듯 · 불꽃 · 고개는 사람 쪽 */
    static void giantTick(Bosses.Unit u, long now, List<ServerPlayer> list) {
        M m = mem(u);
        RigActor g = m.giant;
        if (g == null || !g.alive()) return;
        double k = clamp((now - m.giantT0) / 40.0, 0, 1);
        double e = 1 - Math.pow(1 - k, 3);
        double big = u.def.obj("actor").num("giant");
        double gr = arenaRadius(u) + 4;
        Vec3 c = u.center;
        double breath = Math.sin(now * 0.05) * 0.15;
        g.scaleTo((float) (2 + (big - 2) * e + breath * e));
        g.moveTo(new Vec3(c.x + Math.cos(m.giantAng) * gr, c.y - GIANT_SINK + (GIANT_SINK - 1) * e, c.z + Math.sin(m.giantAng) * gr), BossKit.yawOfAng(m.giantAng + Math.PI));
        ServerPlayer t = nearest(u, list, 999);
        if (t != null) {
            double want = Math.toDegrees(Math.atan2(t.getZ() - g.position().z, t.getX() - g.position().x));
            double body = Math.toDegrees(m.giantAng + Math.PI);
            double rel = ((want - body) % 360 + 540) % 360 - 180;
            g.look((float) rel, 28F);
        }
        if (now % 5 == 0 && k >= 1) {
            Vec3 at = g.position();
            u.dim.sendParticles(ParticleTypes.FLAME, at.x, at.y + big * 1.2, at.z, 6, big * 0.4, big * 0.6, big * 0.4, 0.03);
        }
    }

    // ------------------------------------------------------------ 고르기

    static long cdOf(Bosses.Unit u, double ticks) {
        M m = mem(u);
        double k = u.cdMult * (m != null && m.phase2 ? u.def.obj("phase2").num("cd") : 1);
        return (long) Js.round(ticks * k);
    }

    /** 패턴 시작 뒤: 그 패턴의 다음 틱 · 다음 공격 (틀 끝 + gap) */
    static void after(Bosses.Unit u, String id, long now) {
        M m = mem(u);
        Obj d = u.def.obj(id);
        m.next.put(id, now + cdOf(u, d.num("every")));
        double[] gap = pair(m.phase2 ? u.def.obj("phase2") : u.def, "gap");
        if (Bosses.filmDemo) gap = new double[] {10, 16};
        long end = u.cast != null ? u.cast.until : now;
        m.nextAttack = end + rnd((int) gap[0], (int) gap[1]);
    }

    static boolean ready(M m, String id, long now) {
        return now >= m.next.getOrDefault(id, 0L);
    }

    static boolean run(Bosses.Unit u, String id, long now, List<ServerPlayer> list) {
        return switch (id) {
            case "jab" -> jab(u, now, list);
            case "kick" -> kick(u, now, list);
            case "headbutt", "charge" -> dash(u, id, list);
            case "stance" -> stance(u, now, list);
            case "thrust" -> thrust(u, now, list);
            case "throw" -> throwSpear(u, now, list);
            case "slam" -> slam(u, now, list);
            default -> false;
        };
    }

    /** forceNext · 영상 차례의 패턴을 바로 (시작했으면 true) */
    static boolean forced(Bosses.Unit u, String id, long now, List<ServerPlayer> list) {
        M m = mem(u);
        boolean r = switch (id) {
            case "wall" -> m.phase2 && wall(u, now);
            case "awaken" -> {
                awaken(u, now);
                yield true;
            }
            case "finale" -> {
                finale(u, now);
                yield true;
            }
            // 시험 · 영상: 거리가 맞지 않아도 (연타 · 찌르기 · 돌려차기는 그쪽으로 달려든 뒤 · 내려찍기는 가까운 사람 둘레로)
            case "jab" -> jab(u, now, list) || jabToward(u, list, "jab");
            case "thrust" -> thrust(u, now, list) || jabToward(u, list, "thrust");
            case "kick" -> kick(u, now, list) || jabToward(u, list, "kick");
            case "slam" -> slam(u, now, list) || slamNear(u, list);
            default -> run(u, id, now, list);
        };
        if (r && (P1.contains(id) || P2.contains(id))) after(u, id, now);
        else if (r && id.equals("wall")) {
            double[] gap = pair(u.def.obj("phase2"), "gap");
            m.nextAttack = (u.cast != null ? u.cast.until : now) + rnd((int) gap[0], (int) gap[1]);
        }
        return r;
    }

    static boolean slamNear(Bosses.Unit u, List<ServerPlayer> list) {
        ServerPlayer t = farthest(u, list);
        if (t == null) return false;
        Vec3 bp = feetOf(u);
        Vec3 d = dirTo(bp, t.position());
        double dist = Math.max(5, hdist(t.position(), bp));
        return slamTo(u, keepIn(u, bp.x + d.x * dist, bp.z + d.z * dist));
    }

    @Override
    public boolean pick(Bosses.Unit u, long now, List<ServerPlayer> list) {
        M m = mem(u);
        if (m == null || m.move != null || m.finale) return false;
        String f = forceNext;
        if (f != null) {
            forceNext = null;
            return forced(u, f, now, list);
        }
        if (m.phase2Pending && !m.phase2) {
            awaken(u, now);
            return true;
        }
        if (m.finalePending) {
            finale(u, now);
            return true;
        }
        if (Bosses.filmDemo && demoPick(u, now, list)) return true;
        if (m.phase2 && now >= m.wallAt && wall(u, now)) {
            double[] gap = pair(u.def.obj("phase2"), "gap");
            m.nextAttack = u.cast.until + rnd((int) gap[0], (int) gap[1]);
            return true;
        }
        if (now < m.nextAttack) return false;
        Vec3 bp = feetOf(u);
        ServerPlayer t = nearest(u, list, 999);
        if (t == null) return false;
        double d = hdist(t.position(), bp);
        List<String> ids = new ArrayList<>();
        List<Double> ws = new ArrayList<>();
        java.util.function.BiConsumer<String, Double> add = (id, w) -> {
            if (ready(m, id, now) && w > 0) {
                ids.add(id);
                ws.add(w);
            }
        };
        if (!m.phase2) {
            if (d <= u.def.obj("jab").num("reach") + 1) add.accept("jab", 3.5);
            if (d <= u.def.obj("kick").num("radius") + 1) add.accept("kick", 2.2);
            if (d >= 2.5) add.accept("headbutt", d > 6 ? 3.0 : 1.8);
            add.accept("stance", 1.2);
        } else {
            if (d <= u.def.obj("thrust").num("reach") + 1) add.accept("thrust", 3.0);
            if (d >= 2.5) add.accept("charge", d > 6 ? 2.6 : 1.6);
            ServerPlayer far = farthest(u, list);
            if (far != null && hdist(far.position(), bp) >= 5) add.accept("throw", 1.8);
            double fd = far != null ? hdist(far.position(), bp) : 0;
            if (fd >= u.def.obj("slam").num("min") && fd <= u.def.obj("slam").num("max")) add.accept("slam", 2.2);
        }
        while (!ids.isEmpty()) {
            double sum = 0;
            for (double w : ws) sum += w;
            double r = random() * sum;
            int i = 0;
            while (i < ids.size() - 1 && r >= ws.get(i)) r -= ws.get(i++);
            String id = ids.get(i);
            if (run(u, id, now, list)) {
                after(u, id, now);
                return true;
            }
            ids.remove(i);
            ws.remove(i);
        }
        m.nextAttack = now + 6;
        return false;
    }

    /**
     * 영상 (Bosses.filmDemo — VanillaProbe boss:fortia): 한 편에 싸움 전체가 들어가게 — 티아의 패턴 넷을 차례로, 체력을 2페이즈 문턱으로 내려 변장이 타오름 ·
     * 포르티아의 패턴 다섯 (방패 성벽 포함), 그 뒤 마지막 문턱으로 내려 물러서지 않는 불 (영상은 늘 통과)
     */
    static boolean demoPick(Bosses.Unit u, long now, List<ServerPlayer> list) {
        M m = mem(u);
        if (now < m.nextAttack) return false;
        if (m.demoStage < 0) {
            m.demoStage = 0;
            m.demo.addAll(List.of("jab", "kick", "headbutt", "stance"));
        }
        if (m.demo.isEmpty()) {
            if (m.demoStage == 0) {
                m.demoStage = 1;
                if (ok(u.boss)) u.boss.setHealth((float) (u.boss.getMaxHealth() * (u.def.obj("phase2").num("at") - 0.01)));
                m.demo.addAll(List.of("thrust", "throw", "wall", "charge", "slam"));
                awaken(u, now);
                return true;
            }
            if (m.demoStage == 1) {
                m.demoStage = 2;
                if (ok(u.boss)) u.boss.setHealth((float) (u.boss.getMaxHealth() * (u.def.obj("finale").num("at") + 0.001)));
                finale(u, now);
                return true;
            }
            return false;
        }
        String id = m.demo.pollFirst();
        return forced(u, id, now, list);
    }

    // ------------------------------------------------------------ 모듈

    @Override
    public void start(Bosses.Enc enc) {
        long now = Tasks.now();
        Obj d = enc.def;
        Vec3 c = enc.center;
        Vec3 p = enc.starter != null && !enc.starter.isRemoved() ? enc.starter.position() : new Vec3(c.x, c.y, c.z + 8);
        M m = new M();
        // 부른 사람의 맞은편 — 화로 너머에 섬 (부른 사람이 가운데 곁에 서 있어도 겹치지 않고, 장면이 늘 같은 구도)
        Vec3 toward = dirTo(c, p);
        double off = d.obj("drive").num("brazier") + 2.2;
        m.body.x = c.x - toward.x * off;
        m.body.z = c.z - toward.z * off;
        m.body.yaw = angOf(dirTo(new Vec3(m.body.x, c.y, m.body.z), p));
        m.t0 = now;
        for (String id : P1) {
            Obj o = d.obj(id);
            m.next.put(id, now + (long) (o.numOrNull("first") != null ? o.num("first") : ARRIVE + 20));
        }
        m.nextAttack = now + ARRIVE + 12;
        m.flipAt = now + 40;
        enc.mem = m;
        for (Bosses.Unit u : enc.units) u.mem = m;
        enc.meleeAt = NEVER;
        Vec3 at = new Vec3(m.body.x, c.y, m.body.z);
        place(enc);
        enc.immune = true;
        play(enc.dim, snd(enc, "summon"), c, 0.8, 2);
        // 등장 (3인칭 연출 — 무적): 성지 (방패 담장 · 화로의 꺼지지 않는 불씨 · 하늘로 뚫린 연기 구멍) → 화로가 타오르며 티아가 맨손으로 섬 → 둘레 공기가 불처럼 일렁임
        m.scene = Cutscene.playWithoutSelf(enc.dim, fighters(enc), arriveShots(enc, at, toward), List.of(
                new Cutscene.Line(34, 66, "티아", "여기선 내가 좀 세."),
                new Cutscene.Line(68, 100, "티아", "물러서면 지는 거고, 버티면 이기는 거야."),
                new Cutscene.Line(102, ARRIVE - 2, null, "물러서지 않는 불\n신의 시험 · 포르티아")), null);
        m.sceneKind = "arrive";
        List<Bosses.Step> steps = new ArrayList<>();
        steps.add(step(4, (x, t) -> {
            Vec3 cc = x.center;
            flame(x.dim, new Vec3(cc.x, cc.y + 1, cc.z), 2.6, 0.9);
            embers(x.dim, new Vec3(cc.x, cc.y + 2, cc.z), 1.6);
            play(x.dim, snd(x, "fire"), cc, 0.6, 1.6);
        }));
        steps.add(step(20, (x, t) -> arriveBody(x)));
        steps.add(step(34, (x, t) -> line(x, "여기선 내가 좀 세.")));
        steps.add(step(48, (x, t) -> {
            act(x, "rn_counter_stance", 0.8);
            Vec3 f = feetOf(x);
            RuneKit.novaRing(x.dim, f, 0.5, 4, FIRE, EMBER, Opt.of("life", 0.6));
            for (int i = 0; i < 8; i++) {
                double a = i * TAU / 8;
                flame(x.dim, new Vec3(f.x + Math.cos(a) * 1.6, f.y, f.z + Math.sin(a) * 1.6), 1.6, 0.8);
            }
            play(x.dim, snd(x, "fire"), f, 0.8, 1.2);
        }));
        steps.add(step(68, (x, t) -> line(x, "물러서면 지는 거고, 버티면 이기는 거야.")));
        steps.add(step(84, (x, t) -> {
            act(x, "rn_hundred_fists", 1.2);
            play(x.dim, snd(x, "punch"), chestOf(x), 1.0, 1.0);
        }));
        steps.add(step(ARRIVE - 4, (x, t) -> arriveDone(x)));
        enc.api.cast(enc, "arrive", ARRIVE, steps);
    }

    /** 등장: 화로의 불이 솟으며 티아가 섬 (이미 있으면 그대로) */
    static void arriveBody(Bosses.Unit u) {
        M m = mem(u);
        if (m.actor != null) return;
        Vec3 at = feetOf(u);
        blast(u.dim, at, 2.0);
        dress(u, "tia");
        m.actor.play("rune_channel", 1F);
    }

    /** 등장 끝 (연출을 다 봤거나 모두 건너뜀): 몸 · 싸움 시작 */
    static void arriveDone(Bosses.Unit u) {
        M m = mem(u);
        arriveBody(u);
        if (u.cast != null && "arrive".equals(u.cast.id)) u.cast = null;
        if (!u.immune) return;
        u.immune = false;
        long now = Tasks.now();
        m.nextAttack = Math.max(m.nextAttack, now + 12);
        BossKit.hintSay(u, "§e[보스] 티아: §f안전한 곳은 §e늘 앞§f — 멀어지면 맞고 다가서면 삽니다. 가장자리 §c타는 테§f를 조심하세요");
    }

    /**
     * 등장 연출의 컷 (at = 설 자리 — 화로 너머 · toward = 가운데에서 부른 사람 쪽): ① 부른 사람 뒤 담장 위 높이에서 화로 (연기 구멍 — 하늘로 오르는 연기) 를
     * 내려다봄 — 불 너머로 티아가 섬 ② 화로 곁 낮은 데서 그녀 얼굴을 돎 ③ 그녀 앞으로 천천히 다가감
     */
    static List<Cutscene.Shot> arriveShots(Bosses.Unit u, Vec3 at, Vec3 toward) {
        Vec3 c = u.center;
        Vec3 side = new Vec3(-toward.z, 0, toward.x);
        Vec3 fire = new Vec3(c.x, c.y + 1.2, c.z);
        Vec3 chest = new Vec3(at.x, at.y + 1.4, at.z);
        Vec3 a1 = new Vec3(c.x + toward.x * 14 + side.x * 5, c.y + 9, c.z + toward.z * 14 + side.z * 5);
        Vec3 a2 = new Vec3(c.x + toward.x * 11 + side.x * 2, c.y + 6, c.z + toward.z * 11 + side.z * 2);
        Vec3 b1 = new Vec3(at.x + toward.x * 2.8 + side.x * 2.4, at.y + 1.0, at.z + toward.z * 2.8 + side.z * 2.4);
        Vec3 b2 = new Vec3(at.x + toward.x * 2.6 - side.x * 2.2, at.y + 1.6, at.z + toward.z * 2.6 - side.z * 2.2);
        Vec3 c2 = new Vec3(at.x + toward.x * 2.0 - side.x * 0.8, at.y + 1.5, at.z + toward.z * 2.0 - side.z * 0.8);
        return List.of(new Cutscene.Shot(a1, a2, fire, fire, 32), new Cutscene.Shot(b1, b2, chest, chest, 50), new Cutscene.Shot(b2, c2, chest, chest, ARRIVE - 82));
    }

    /** 장면을 모두 건너뛰었으면 그 뒤로 바로 (등장 · 전환 · 끝) */
    static void sceneTick(Bosses.Unit u) {
        M m = mem(u);
        Cutscene.Run r = m.scene;
        if (r == null || !r.ended()) return;
        m.scene = null;
        if (r.t() >= r.total() - 2) return;
        switch (m.sceneKind == null ? "" : m.sceneKind) {
            case "arrive" -> arriveDone(u);
            case "awaken" -> awakenDone(u);
            case "ending" -> passed(u);
            default -> {
            }
        }
    }

    @Override
    public void tick(Bosses.Enc enc, long now, List<ServerPlayer> list) {
        Bosses.Unit u = enc;
        M m = mem(enc);
        if (!u.alive || !ok(u.boss) || m == null) return;
        List<ServerPlayer> ts = list != null ? list : targets(u);
        moveTick(u, now);
        if (m.move == null) {
            if (u.cast != null || m.finale) standTick(u);
            else {
                m.body.want = null;
                driveTick(u, now, ts);
            }
        }
        sceneTick(u);
        // 3인칭 장면 동안 머리 위 이름표 (보스 이름) 를 숨김 — 장면이 끝나면 다시
        boolean inScene = m.scene != null && !m.scene.ended();
        if (u.boss.isCustomNameVisible() == inScene) u.boss.setCustomNameVisible(!inScene);
        lookTick(u, ts);
        skyTick(u);
        edgeTick(u, now, targets(u));
        wallTick(u, now);
        finaleTick(u, now);
        giantTick(u, now, ts);
        ambientTick(u, now);
    }

    /** 해 질 녘 하늘 (sky): 싸움터 둘레 사람에게만 (BossSky — 세계 시각은 그대로) */
    static void skyTick(Bosses.Unit u) {
        Double sky = u.def.numOrNull("sky");
        if (sky == null) return;
        for (ServerPlayer p : BossKit.audience(u)) BossSky.show(p, sky.longValue());
    }

    /** 몸 둘레 불티 (2페이즈 더 많이) · 빈틈 동안 발밑 분홍 고리 · 발 박기 동안 붉은 기운 · 화로의 불씨 */
    static void ambientTick(Bosses.Unit u, long now) {
        M m = mem(u);
        Vec3 b = bodyOf(u);
        Vec3 c = u.center;
        if (now % 5 == 0) u.dim.sendParticles(ParticleTypes.FLAME, b.x, b.y + 1.0, b.z, m.phase2 ? 3 : 1, 0.3, 0.5, 0.3, 0.01);
        if (now % 7 == 0) u.dim.sendParticles(ParticleTypes.FLAME, c.x, c.y + 1.4, c.z, 3, 0.2, 0.3, 0.2, 0.02);
        if (now < m.openUntil && now % 8 == 0) {
            SkillFx.fx(u.dim, "rpg:tele_disc", new Vec3(b.x, c.y + 0.07, b.z), Opt.of("dir", Vec3.ZERO, "size", 1.8, "life", 0.4, "color", OPEN, "alpha", 0.9));
        }
        if (now < m.stanceUntil && now % 4 == 0) {
            SkillFx.fx(u.dim, "rpg:tele_disc", new Vec3(b.x, c.y + 0.07, b.z), Opt.of("dir", Vec3.ZERO, "size", 1.6, "life", 0.25, "color", STANCE, "alpha", 0.95));
            u.dim.sendParticles(ParticleTypes.FLAME, b.x, b.y + 1.0, b.z, 4, 0.35, 0.6, 0.35, 0.03);
        }
    }

    /** 받아치기 · 반격 자세 · 빈틈 배율, 마지막 문턱 아래로는 깎이지 않음 (문턱에 닿으면 다음 pick 에서 물러서지 않는 불) */
    @Override
    public Bosses.Hurt hurt(Bosses.Unit u, ServerPlayer p, double amount, Bosses.Hit h) {
        M m = mem(u);
        if (m == null) return null;
        long now = Tasks.now();
        if (p != null) m.lastHitter = p;
        // 받아치기: 금빛 번쩍임 동안 그녀 앞에서 침
        if (p != null && now < m.flashUntil && !m.finale) {
            Obj P = u.def.obj("parry");
            Vec3 b = feetOf(u);
            Vec3 fwd = dirOf(m.body.yaw);
            Vec3 to = dirTo(b, p.position());
            double ang = Math.toDegrees(Math.acos(clamp(fwd.x * to.x + fwd.z * to.z, -1, 1)));
            if (hdist(p.position(), b) <= P.num("range") && ang <= P.num("cone") / 2) parried(u, p);
        }
        double k = 1;
        String mark = "";
        if (now < m.stanceUntil && p != null) {
            k *= u.def.obj("stance").num("cut");
            mark = STANCE_MARK;
            if (now - m.counterAt.getOrDefault(p.getUUID(), -999L) >= 12) {
                m.counterAt.put(p.getUUID(), now);
                counter(u, p);
            }
        } else if (now < m.openUntil) {
            k *= 1 + u.def.obj("opening").num("bonus");
            mark = OPEN_MARK;
        }
        double amt = amount * k;
        if (ok(u.boss)) {
            double max = u.boss.getMaxHealth();
            double hp = u.boss.getHealth();
            double floor = max * u.def.obj("finale").num("at");
            if (hp - amt <= floor) {
                amt = Math.max(0, hp - floor);
                if (!m.finale) m.finalePending = true;
            }
        }
        return Bosses.Hurt.of(amt, mark);
    }

    /** 체력이 phase2.at 아래로 → 다음 pick 에서 2페이즈 */
    @Override
    public void afterHurt(Bosses.Unit u, ServerPlayer p, double amount, double left) {
        M m = mem(u);
        if (m == null || m.phase2 || m.phase2Pending) return;
        if (u.api.ratio(u) <= u.def.obj("phase2").num("at")) m.phase2Pending = true;
    }

    @Override
    public boolean farOk(Bosses.Unit u, long now) {
        return false;
    }

    @Override
    public void fogCleared(Bosses.Enc enc, ServerPlayer p) {
        if (enc.mem != null && enc.mem.fog != null) enc.mem.fog.remove(p.getUUID());
    }

    /** 시험 통과 (엔진 bossDied → 보상 앞): 땅에 서서 인사 · 불씨 */
    @Override
    public void dying(Bosses.Enc enc) {
        M m = mem(enc);
        if (m == null) return;
        m.move = null;
        m.body.h = 0;
        try {
            place(enc);
        } catch (RuntimeException e) {
            // 무시
        }
        act(enc, "shop_hand", 0.8);
        Vec3 at = bodyOf(enc);
        enc.dim.sendParticles(ParticleTypes.LAVA, at.x, at.y + 1.2, at.z, 20, 1.0, 1.0, 1.0, 0.0);
        enc.dim.sendParticles(ParticleTypes.FLAME, at.x, at.y + 1.2, at.z, 40, 1.0, 1.2, 1.0, 0.05);
    }

    /** 처치 (통과) 뒤 순위 아래: 걸린 시간 · 받아친 수 */
    @Override
    public List<String> killNote(Bosses.Enc enc) {
        M m = mem(enc);
        if (m == null) return null;
        long took = Tasks.now() - m.t0;
        return List.of("§e시험 시간 §f" + (took / 1200) + ":" + String.format(java.util.Locale.ROOT, "%02d", (took / 20) % 60) + " §7· §6받아치기 §f" + m.parries);
    }

    /** 끝 (통과 · 초기화 모두): 창 · 방패 줄 지움. 통과면 배우는 잠깐 남아 인사한 뒤 불꽃으로 사라지고 (여신은 가라앉음), 초기화면 바로 */
    @Override
    public void end(Bosses.Enc enc) {
        M m = mem(enc);
        if (m == null) return;
        boolean won = "dead".equals(enc.state);
        if (m.scene != null) {
            Cutscene.stop(m.scene, false);
            m.scene = null;
        }
        m.move = null;
        enc.immune = false;
        BossKit.clearBossFog(enc);
        if (m.shields != null) {
            m.shields.destroy();
            m.shields = null;
        }
        if (m.spear != null) {
            m.spear.destroy();
            m.spear = null;
        }
        RigActor a = m.actor;
        RigActor g = m.giant;
        m.actor = null;
        m.giant = null;
        ServerLevel level = enc.dim;
        if (!won) {
            if (a != null) {
                blast(level, a.position(), 1.6);
                a.remove();
            }
            if (g != null) g.remove();
            return;
        }
        if (g != null) BossLaeta.sink(g, 0, 40);
        // 인사가 끝날 때까지 해 질 녘 (그 뒤 BossSky 가 해 뜨듯 진짜 시각으로)
        Double sky = enc.def.numOrNull("sky");
        if (sky != null) {
            List<ServerPlayer> near = BossKit.audience(enc);
            for (int t = 1; t <= 72; t++) Tasks.later(t, () -> {
                for (ServerPlayer p : near) BossSky.show(p, sky.longValue());
            });
        }
        if (a != null) {
            Tasks.later(70, () -> {
                if (!a.alive()) return;
                Vec3 p = a.position();
                blast(level, p, 2.0);
                level.sendParticles(ParticleTypes.LAVA, p.x, p.y + 1, p.z, 16, 0.6, 1.0, 0.6, 0.0);
                SkillFx.play(level, "entity.blaze.shoot", p, 0.8, 1.5);
                a.remove();
            });
        }
    }

    // ------------------------------------------------------------ 시험

    /** 몸 배우 (시험) */
    public static RigActor actorOf(Bosses.Unit u) {
        M m = mem(u);
        return m == null ? null : m.actor;
    }

    /** 배우의 모습 (시험 — tia · fortia) */
    public static String actorKind(Bosses.Unit u) {
        M m = mem(u);
        return m == null ? null : m.actorKind;
    }

    /** 거대한 불의 여신 (시험 — 마지막 전이면 null) */
    public static RigActor giantOf(Bosses.Unit u) {
        M m = mem(u);
        return m == null ? null : m.giant;
    }

    /** 방패 성벽 (시험) */
    public static Shields shieldsOf(Bosses.Unit u) {
        M m = mem(u);
        return m == null ? null : m.shields;
    }

    /** 꽂힌 창 (시험) */
    public static Spear spearOf(Bosses.Unit u) {
        M m = mem(u);
        return m == null ? null : m.spear;
    }

    /** 받아친 수 · 반격한 수 · 타는 테 회복 수 (시험) */
    public static int[] countsOf(Bosses.Unit u) {
        M m = mem(u);
        return m == null ? new int[3] : new int[] {m.parries, m.counters, m.edgeHeals};
    }

    /** 물러서지 않는 불을 다시 한 수 · 끝났는지 (시험) */
    public static int finaleTriesOf(Bosses.Unit u) {
        M m = mem(u);
        return m == null ? 0 : m.finaleTries;
    }
}
