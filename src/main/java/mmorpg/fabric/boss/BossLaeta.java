package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.Bosses.step;
import static mmorpg.fabric.boss.BossKit.bossHit;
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
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Js;
import mmorpg.core.Obj;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.job.CommonSkills;
import mmorpg.fabric.npc.GodNpcs;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.Status;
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
 * 2026-12-19 신의 시험 — 이나에 「넘치는 벼락」 (번개 · 풍요의 신 라에타 — 번개 나라가 부르는 이름). 사용자: "스토리에 속성 신이랑 싸우는 갓도 넣고 싶음 스토리
 * 보스로 번개랑 불만 플레이어랑 싸우게 하고 싶은네" · 고른 것 "시험 맞짱" (신은 힘의 일부만 — 쓰러뜨리지 않고 인정받음) · "사람 크기 + 거대한 형상".
 * 기획 claude/god-bosses.md, 수치 BOSSES.laeta, 마당 ArenaThemes inae (벼락맞이 터 — 가운데 벼락 기둥 · 가장자리 북 받침 여덟 · 도리이 넷).
 * <ul>
 * <li>몸: 보스 엔티티는 보이지 않는 맞는 칸 · 체력 · 보스 막대뿐 — 보이는 몸은 신 스킨의 뼈 몸 배우 ({@link RigActor}: 신 NPC 와 같은 스킨 · 머리 장식 · 북채 ·
 * 됫박 · 등의 고리와 북 여덟)가 플레이어 동작으로 움직임. 모드 · 모드 없는 클라이언트가 같은 것을 봄.</li>
 * <li>규칙 하나: 북이 울린 쪽에 박자 (lead 박) 뒤 벼락. 북 여덟은 받침 위에 뜬 3D 북 ({@link Drums}) — 싸움의 시계.</li>
 * <li>패턴: 북채 연타 (앞 부채꼴 두 번) · 팔방 북 (차례로 울리는 북 쪽 부채꼴에 벼락 — 2페이즈는 마주 보는 둘씩) · 번개 줄 (북과 북 사이 줄) · 벼락 도약
 * (떨어질 원 → 빈틈) · 넘침 (쌀알 — 받으면 풍요: 주는 피해 · 빠르기, 다섯을 넘기면 감전)</li>
 * <li>2페이즈 (체력 phase2.at): 등 뒤에 거대한 빛의 형상 (같은 뼈 몸을 키운 한 색 빛 — 등의 북 고리째) · 박자가 빨라짐 · 큰 북 (마당 전체 벼락 —
 * 벼락 기둥 곁만 안전)</li>
 * <li>끝 「풍년가」 (체력 finale.at — 그 아래로는 깎이지 않음): 기둥 꼭대기에서 북 연타 · 박자에 맞춘 낙뢰 비 → 가장 큰 벼락이 기둥에 내려앉고 시험 통과
 * (Bosses.trial 글 — 쓰러뜨리지 않음)</li>
 * </ul>
 * 화면 흔들림 없음 (스킬 · 보스 패턴 — 사용자 2026-11-18). 패턴 설명 글은 BossKit.hint* (BOSS_HINTS 가 꺼져 있으면 안 보임), 이야기 대사 · 풍요 수 · 2페이즈
 * 알림은 늘 보임.
 */
public final class BossLaeta implements BossModule {
    static final String KEY = "laeta";
    /** 번개 (공용 스킬 번개와 같은 금빛 · 푸른 흰 심지) */
    public static final double[] GOLD = CommonSkills.VOLT;
    public static final double[] CORE = CommonSkills.VOLT_CORE;
    /** 예고 (자갈 마당에서 보이는 주홍) */
    public static final double[] MARK = {1.0, 0.5, 0.12};
    /** 큰 북의 안전 원 (벼락 기둥 곁 — 초록) */
    public static final double[] SAFE = {0.45, 1.0, 0.55};
    /** 쌀알 */
    public static final double[] RICE = {1.0, 0.97, 0.82};
    /** 빈틈 (분홍) */
    public static final double[] OPEN = {1.0, 0.45, 0.85};
    static final double TAU = Math.PI * 2;
    static final double DEG = Math.PI / 180;
    static final long NEVER = Long.MAX_VALUE;
    /** 피해 숫자 앞 표시 (BOSS_HINTS.marks 일 때만 보임 — 배율은 늘) */
    public static final String OPEN_MARK = "§d빈틈 ";
    public static final String RICE_MARK = "§e풍요 ";
    /** 등장 (3인칭 연출 — 번개와 함께 내려서 북 여덟을 깨움, 이 틱 뒤 싸움) */
    public static final int ARRIVE = 110;
    /** 풍년가 동안 서는 높이 (벼락 기둥 피뢰침 위) */
    static final double FINALE_H = ArenaThemes.INAE_PILLAR_H + 0.25;
    /** 거대한 형상: 사람들 반대쪽에서 비켜 서는 각 (라디안 — 기둥에 가리지 않게) · 솟기 전 땅속 깊이 */
    static final double GIANT_SIDE = 0.32;
    static final double GIANT_SINK = 12;
    /** 마당 북이 뜨는 높이 (받침 위 — 바닥 기준) */
    static final double DRUM_Y = 3.7;
    /** 시험 · 영상: 다음 pick 에서 이 패턴 (strike · drums · ropes · leap · overflow · great · awaken · finale — 쓰면 비움) */
    public static String forceNext;
    /** 보통 패턴 */
    public static final List<String> PATTERNS = List.of("strike", "drums", "ropes", "leap", "overflow");

    @Override
    public String key() {
        return KEY;
    }

    // ------------------------------------------------------------ 기억

    /** 싸움의 기억: 몸 · 패턴마다 다음 틱 · 다음 공격 · 빈틈 · 페이즈 · 배우 · 북 · 쌀알 · 풍요 · 영상 차례 */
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
        public long greatAt = NEVER;
        public Move move;
        public int orbitDir = 1;
        public long flipAt;
        public long backAt;
        public long stepAt;
        public boolean dashing;
        public RigActor actor;
        public RigActor giant;
        /** 거대한 형상이 서는 쪽 (가운데에서 — 라디안) · 솟기 시작한 틱 */
        public double giantAng;
        public long giantT0;
        public Drums drums;
        public final List<Grain> grains = new ArrayList<>();
        public final Map<UUID, Rice> rice = new HashMap<>();
        final Map<UUID, Long> sparkAt = new HashMap<>();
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

    /** 움직임 (뒤로 뜀 · 도약 · 기둥 오르내림): from → to (바닥), 시작 틱 · 걸리는 틱 · 포물선 높이 · 처음 · 끝 높이 */
    public record Move(Vec3 from, Vec3 to, long t0, long time, double height, double h0, double h1, String kind) {}

    /** 쌀알: 떨어질 자리 (바닥) · 떨어지는 틱 · 사라지는 틱 */
    public static final class Grain {
        public final Vec3 at;
        public final long landAt;
        public final long until;
        boolean landed;

        Grain(Vec3 at, long landAt, long until) {
            this.at = at;
            this.landAt = landAt;
            this.until = until;
        }
    }

    /** 사람마다 받은 풍요: 수 · 끝나는 틱 */
    public static final class Rice {
        public int n;
        public long until;
    }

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

    /** 한 박 (틱 — 2페이즈는 phase2.beat) */
    public static int beat(Bosses.Unit u) {
        M m = mem(u);
        return (int) (m != null && m.phase2 ? u.def.obj("phase2").num("beat") : u.def.num("beat"));
    }

    /** 처음 나오는 패턴은 규칙을 알림 (싸움마다 한 번 — BOSS_HINTS.chat 일 때만 보임) */
    static void explain(Bosses.Unit u, String id, String text) {
        M m = mem(u);
        if (m == null || !m.told.add(id)) return;
        BossKit.hintSay(u, text);
    }

    /** 이나에의 말 (이야기 대사 — 늘 보임 · 연출을 보는 사람은 아래 띠 자막으로 보므로 채팅은 뺌) */
    static void line(Bosses.Unit u, String text) {
        List<ServerPlayer> to = new ArrayList<>();
        for (ServerPlayer p : BossKit.audience(u)) if (!mmorpg.fabric.vanilla.Cutscene.watching(p)) to.add(p);
        say(u, "§e[이나에] §f" + text, to);
    }

    /** 가운데에서 keep 칸 안 · 벼락 기둥 (pillar 칸) 밖으로 */
    static Vec3 keepIn(Bosses.Unit u, double x, double z) {
        Vec3 c = u.center;
        double K = D(u).num("keep");
        double P = D(u).num("pillar");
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

    /** 밀어내는 힘: 담장 가까이에서는 바깥 성분을 뺌 (필드 밖으로 날아가지 않게) */
    static double[] knockIn(Bosses.Unit u, ServerPlayer p, double kx, double kz) {
        Vec3 c = u.center;
        double rx = p.getX() - c.x;
        double rz = p.getZ() - c.z;
        double r = Math.hypot(rx, rz);
        if (r < arenaRadius(u) - 5 || r < 1e-6) return new double[] {kx, kz};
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

    /** 됫박 · 북채 높이 (손 — 쌀알 · 번개가 나가는 곳) */
    static Vec3 handOf(Bosses.Unit u) {
        Vec3 b = bodyOf(u);
        Vec3 f = dirOf(mem(u).body.yaw);
        return new Vec3(b.x + f.x * 0.5, b.y + 1.45, b.z + f.z * 0.5);
    }

    /** 신 모습 (신 NPC 자료 gods.json laeta — 없으면 설정 actor): giant = 등 뒤의 거대한 빛의 형상 (한 색 · 늘 밝게) */
    static RigActor.Look look(Bosses.Unit u, boolean giant) {
        Obj A = u.def.obj("actor");
        GodNpcs.God g = GodNpcs.get(KEY);
        String skin = A.str("skin");
        RigActor.Look l = new RigActor.Look(skin, A.truthy("slim"), A.strOrNull("head"), A.strOrNull("main"), A.strOrNull("off"))
                .withProps(g != null ? g.props() : List.of());
        if (giant) return l.light(rgbInt(BossKit.rgb(A, "light")));
        // 벼락맞이 밤 (sky) 에는 늘 밝게 — 어두운 마당에서도 또렷이
        return u.def.numOrNull("sky") != null ? l.bright() : l;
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

    /** 몸을 x, z 에 (keep 안 · 기둥 밖), yaw 쪽을 보게, 땅 위. 시험도 씀 */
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

    /** 움직임 한 번 (to 는 keep 안 · 기둥 밖 — free 면 그대로): time 틱, 포물선 height, 높이 h0 → h1 */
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
     * 공격 사이 움직임 (BossVoidKnight.driveTick 과 같은 틀): 가장 가까운 사람 쪽을 보며 — 멀면 달려듦, 너무 붙으면 뒤로 뜀, 그 사이면 orbit 칸 거리를 두고
     * 둘레를 돎 (2페이즈 × fast). 걸음은 배우가 움직인 만큼 다리를 저음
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
        if (d > D.num("far")) {
            if (!m.dashing) {
                m.dashing = true;
                act(u, "dash", 1);
                play(u.dim, snd(u, "dash"), bp, 1.2, 0.7);
            }
            double step = Math.min(D.num("dash") * fast, d - D.num("orbit"));
            Vec3 dir = dirTo(bp, t.position());
            Vec3 at = keepIn(u, b.x + dir.x * step, b.z + dir.z * step);
            b.x = at.x;
            b.z = at.z;
            if (now % 4 == 0) u.dim.sendParticles(ParticleTypes.ELECTRIC_SPARK, b.x, u.center.y + 0.4, b.z, 3, 0.3, 0.2, 0.3, 0.05);
        } else {
            m.dashing = false;
            if (d < D.num("near") && now >= m.backAt) {
                backstep(u, t);
                return;
            }
            if (now >= m.flipAt) {
                if (random() < 0.6) m.orbitDir = -m.orbitDir;
                double[] fl = pair(D, "flip");
                m.flipAt = now + rnd((int) fl[0], (int) fl[1]);
            }
            Vec3 radial = dirTo(t.position(), bp);
            Vec3 tan = new Vec3(-radial.z * m.orbitDir, 0, radial.x * m.orbitDir);
            double corr = clamp((D.num("orbit") - d) * 0.1, -0.1, 0.1);
            double sp = D.num("strafe") * fast;
            Vec3 v = new Vec3(tan.x * sp + radial.x * corr, 0, tan.z * sp + radial.z * corr);
            Vec3 at = keepIn(u, b.x + v.x, b.z + v.z);
            if (Math.hypot(at.x - (b.x + v.x), at.z - (b.z + v.z)) > 0.05) m.orbitDir = -m.orbitDir;
            b.x = at.x;
            b.z = at.z;
        }
        place(u);
        if (now >= m.stepAt) {
            m.stepAt = now + (m.dashing ? 6 : 10);
            play(u.dim, snd(u, "step"), bp, m.dashing ? 1.1 : 0.9, 0.5);
        }
    }

    /** 뒤로 뜀: 대상 반대쪽으로 back 칸 (backTicks 틱) */
    public static void backstep(Bosses.Unit u, ServerPlayer from) {
        M m = mem(u);
        Obj D = D(u);
        Vec3 bp = feetOf(u);
        Vec3 away = from != null ? dirTo(from.position(), bp) : dirOf(m.body.yaw + Math.PI);
        if (from != null) m.body.want = angOf(dirTo(bp, from.position()));
        int t = (int) D.num("backTicks");
        startMove(u, new Vec3(bp.x + away.x * D.num("back"), bp.y, bp.z + away.z * D.num("back")), t, 0.7, "back");
        m.backAt = Tasks.now() + (long) D.num("backEvery");
        act(u, "rn_backstep", 14.0 / Math.max(4, t + 3));
        play(u.dim, "item.trident.riptide_1", bp, 1.4, 0.45);
        u.dim.sendParticles(ParticleTypes.ELECTRIC_SPARK, bp.x, bp.y + 0.3, bp.z, 8, 0.4, 0.1, 0.4, 0.1);
    }

    // ------------------------------------------------------------ 연출 도우미

    /** 하늘에서 벼락 한 줄기 (그림 · 소리) — size 가 크면 땅의 고리 · 번쩍임도 큼 */
    static void bolt(Bosses.Unit u, Vec3 ground, double height, double size, boolean sound) {
        CommonSkills.godBolt(u.dim, ground, height, size);
        if (sound) {
            play(u.dim, snd(u, "zap"), ground, 0.8 + random() * 0.3, 1.2);
            if (size > 1.5) play(u.dim, snd(u, "thunder"), ground, 0.9 + random() * 0.2, 2.5);
        }
    }

    /** 빈틈 시작: open 틱 동안 받는 피해 +opening.bonus — 발밑 분홍 고리 (맥박) */
    static void open(Bosses.Unit u, int ticks) {
        M m = mem(u);
        m.openUntil = Tasks.now() + ticks;
        Vec3 f = feetOf(u);
        play(u.dim, snd(u, "open"), f, 0.6, 0.6);
        for (ServerPlayer p : fighters(u)) {
            if (hdist(p.position(), f) <= 16) BossKit.hintFace(p, "§d§l빈틈! §f지금 공격", Opt.of("dist", 2.4, "up", 0.45));
        }
        explain(u, "open", "§d[보스] 빈틈: §f이나에는 도약 · 큰 북 뒤 잠깐 숨을 고릅니다 — 그동안 받는 피해 +"
                + Js.str(Js.round(u.def.obj("opening").num("bonus") * 100)) + "%");
    }

    /** 빈틈인지 (시험) */
    public static boolean opened(Bosses.Unit u, long now) {
        M m = mem(u);
        return m != null && now < m.openUntil;
    }

    // ------------------------------------------------------------ 마당의 북 여덟

    /** 마당의 북 i 의 각 (라디안 — ArenaThemes.INAE_DRUM_DEG) */
    public static double drumAng(int i) {
        return ArenaThemes.INAE_DRUM_DEG[Math.floorMod(i, 8)] * DEG;
    }

    /** 마당의 북 i 의 받침 칸 가운데 (바닥 — 받침 블록과 같은 반올림) */
    public static Vec3 drumFloor(Bosses.Unit u, int i) {
        ArenaThemes.Spot s = ArenaThemes.polar(arenaRadius(u) - ArenaThemes.INAE_DRUM_IN, ArenaThemes.INAE_DRUM_DEG[Math.floorMod(i, 8)]);
        return new Vec3(u.center.x + s.dx(), u.center.y, u.center.z + s.dz());
    }

    /**
     * 받침 위에 뜬 북 여덟 (신 NPC 의 북 모델 rpg:god/laeta_drum — 가운데를 봄): 등장 때 받침에서 떠오르고 (rise), 울리면 잠깐 커지고 (pulse), 2페이즈에는 더 높이
     * (lift), 끝나면 작아지며 사라짐 (fade). 표시 엔티티라 모든 클라이언트가 봄
     */
    public static final class Drums extends ElementHolder {
        final Vec3 center;
        final Vec3[] at = new Vec3[8];
        final ItemDisplayElement[] els = new ItemDisplayElement[8];
        final float[] pulse = new float[8];
        float rise;
        float lift;
        float liftTo;
        float fade = 1;
        boolean fading;
        int age;

        Drums(Vec3 center, Vec3[] floor) {
            this.center = center;
            for (int i = 0; i < 8; i++) {
                at[i] = floor[i];
                ItemDisplayElement e = new ItemDisplayElement(model("rpg:god/laeta_drum"));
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

        static Drums spawn(Bosses.Unit u) {
            Vec3[] f = new Vec3[8];
            for (int i = 0; i < 8; i++) f[i] = drumFloor(u, i);
            Drums d = new Drums(u.center, f);
            ChunkAttachment.ofTicking(d, u.dim, u.center);
            return d;
        }

        /** 북 i 의 가운데 (세계) */
        public Vec3 drumAt(int i) {
            Vec3 f = at[Math.floorMod(i, 8)];
            return new Vec3(f.x, f.y + DRUM_Y + lift * 1.6 + 0.12 * Math.sin(age * 0.09 + i), f.z);
        }

        void pulse(int i, float p) {
            int k = Math.floorMod(i, 8);
            pulse[k] = Math.max(pulse[k], p);
        }

        @Override
        protected void onTick() {
            age++;
            rise += (1 - rise) * 0.12F;
            lift += (liftTo - lift) * 0.08F;
            if (fading) fade = Math.max(0, fade - 0.06F);
            for (int i = 0; i < 8; i++) pulse[i] = Math.max(0, pulse[i] - 0.2F);
            pose();
            if (fading && fade <= 0) destroy();
        }

        void pose() {
            for (int i = 0; i < 8; i++) {
                Vec3 c = drumAt(i);
                double a = Math.atan2(at[i].z - center.z, at[i].x - center.x);
                // 북 면 (모델 z) 이 가운데를 봄: Ry(φ) 가 +z 를 가운데 쪽 (−cos a, −sin a) 으로 · 살짝 흔들림 (울리면 크게)
                float phi = (float) Math.atan2(-Math.cos(a), -Math.sin(a));
                float s = 3.2F * (0.2F + 0.8F * rise) * (1 + 0.4F * pulse[i]) * fade;
                float sway = (float) Math.toRadians(5 * Math.sin(age * 0.07 + i * 0.8) + 14 * pulse[i]);
                Matrix4f m = new Matrix4f().rotateY(phi).rotateX(sway * 0.6F).rotateZ(sway).scale(s).rotateY((float) Math.PI);
                els[i].setOffset(new Vec3(c.x - center.x, (c.y - center.y) - (1 - rise) * 2.4, c.z - center.z));
                els[i].setTransformation(m);
                els[i].startInterpolationIfDirty();
            }
        }
    }

    /** 북 i 가 울림: 북이 커지고 · 북 면에서 고리 · 북 소리 (pitch — 낮을수록 큰 북) */
    static void drumHit(Bosses.Unit u, int i, double pitch, float power) {
        M m = mem(u);
        if (m.drums == null) return;
        m.drums.pulse(i, power);
        Vec3 c = m.drums.drumAt(i);
        Vec3 toC = dirTo(c, u.center);
        SkillFx.ring(u.dim, c, toC, GOLD, 1.6 + power, 0.35, 3.0);
        u.dim.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 6, 0.5, 0.5, 0.5, 0.15);
        play(u.dim, snd(u, "drum"), c, pitch, 2.0);
        play(u.dim, "block.note_block.basedrum", u.center, pitch, 0.8);
    }

    // ------------------------------------------------------------ 피해

    /** 부채꼴 안의 사람에게 피해 (몸 쪽에서 오는 공격 — 방패로 막을 수 있음) · 밀기 */
    static void hitFan(Bosses.Unit u, Vec3 apex, Vec3 dir, double radius, double cone, double damage, double push) {
        for (ServerPlayer p : targets(u)) {
            if (!inFan(p.position(), apex, dir, radius, cone, 0.5)) continue;
            Vec3 away = dirTo(apex, p.position());
            double[] kk = knockIn(u, p, (dir.x + away.x) * 0.5 * push, (dir.z + away.z) * 0.5 * push);
            bossHit(u, p, damage, Opt.of("knock", knock(kk[0], kk[1], 0.3), "directional", true));
        }
    }

    /** 하늘에서 떨어지는 벼락 피해 (방향 막기 없음 · 밀지 않음) */
    static void hitSky(Bosses.Unit u, ServerPlayer p, double damage) {
        bossHit(u, p, damage, Opt.of("noSource", true, "cause", "lightning"));
    }

    // ------------------------------------------------------------ 패턴: 북채 연타

    public static boolean strike(Bosses.Unit u, long now, List<ServerPlayer> list) {
        ServerPlayer t = nearest(u, list, u.def.obj("strike").num("reach") + 3);
        if (t == null) return false;
        return strikeAt(u, dirTo(feetOf(u), t.position()));
    }

    /** 북채 연타 (dir = 첫 타 방향 — 다음 타는 그때 가장 가까운 사람 쪽): 부채꼴 예고 → 휘두름마다 금빛 번개 궤적 · 끝의 작은 벼락 */
    public static boolean strikeAt(Bosses.Unit u, Vec3 dir0) {
        Obj S = u.def.obj("strike");
        M m = mem(u);
        int wu = (int) S.num("windup");
        int hits = (int) S.num("hits");
        int between = (int) S.num("between");
        double reach = S.num("reach");
        double cone = S.num("cone");
        Vec3 apex0 = feetOf(u);
        m.body.want = angOf(dir0);
        fanMarks(u.dim, apex0, dir0, reach, cone, wu, MARK);
        play(u.dim, snd(u, "charge"), apex0, 1.6, 0.5);
        u.dim.sendParticles(ParticleTypes.ELECTRIC_SPARK, apex0.x, apex0.y + 1.5, apex0.z, 10, 0.3, 0.4, 0.3, 0.08);
        explain(u, "strike", "§e[보스] 북채 연타: §f북채를 들면 앞 부채꼴을 두 번 내려칩니다 — 첫 타 뒤 곧 둘째 부채꼴");
        Vec3[] dirs = new Vec3[hits];
        dirs[0] = dir0;
        List<Bosses.Step> steps = new ArrayList<>();
        for (int k = 0; k < hits; k++) {
            final int kk = k;
            int at = wu + k * between;
            steps.add(step(Math.max(0, at - 4), (x, n) -> act(x, kk % 2 == 0 ? "slash_v" : "slash_h", 1.0)));
            steps.add(step(at, (x, n) -> {
                Vec3 apex = feetOf(x);
                Vec3 d = dirs[kk] != null ? dirs[kk] : dirOf(mem(x).body.yaw);
                hitFan(x, apex, d, reach, cone, S.num("damage"), 0.6);
                Vec3 mid = new Vec3(apex.x + d.x * reach * 0.45, apex.y + 1.3, apex.z + d.z * reach * 0.45);
                SkillFx.arc(x.dim, mid, d, Opt.of("shape", "heavy", "flip", kk % 2 == 1, "size", reach * 0.75, "life", 0.3, "spin", kk % 2 == 0 ? 90.0 : 0.0,
                        "color", GOLD, "aura", CORE));
                Vec3 tip = new Vec3(apex.x + d.x * reach * 0.8, apex.y, apex.z + d.z * reach * 0.8);
                bolt(x, tip, 9, 1, false);
                SkillFx.bolt(x.dim, new Vec3(apex.x, apex.y + 1.4, apex.z), new Vec3(tip.x, tip.y + 0.2, tip.z), CORE, Opt.of("jag", 0.5, "thick", 0.08, "life", 0.25));
                play(x.dim, snd(x, "swing"), apex, 0.9, 0.9);
                play(x.dim, snd(x, "zap"), tip, 1.3, 0.9);
                // 다음 타: 그때 가장 가까운 사람 쪽 · 예고
                if (kk + 1 < hits) {
                    ServerPlayer t2 = nearest(x, targets(x), reach + 3);
                    Vec3 nd = t2 != null ? dirTo(apex, t2.position()) : d;
                    dirs[kk + 1] = nd;
                    mem(x).body.want = angOf(nd);
                    fanMarks(x.dim, apex, nd, reach, cone, between, MARK);
                }
            }));
        }
        u.api.cast(u, "strike", wu + (hits - 1) * between + 12, steps);
        return true;
    }

    // ------------------------------------------------------------ 패턴: 팔방 북

    public static boolean drums(Bosses.Unit u, long now, List<ServerPlayer> list) {
        // 첫 북: 가장 가까운 사람 쪽 북 (그 사람부터 쫓김)
        ServerPlayer t = nearest(u, list, 999);
        int start = rnd(0, 7);
        if (t != null) {
            double a = Math.atan2(t.getZ() - u.center.z, t.getX() - u.center.x);
            int best = 0;
            double bd = 9;
            for (int i = 0; i < 8; i++) {
                double d = Math.abs(BossVoidKnight.wrapPi(a - drumAng(i)));
                if (d < bd) {
                    bd = d;
                    best = i;
                }
            }
            start = best;
        }
        return drumsFrom(u, start, random() < 0.5 ? 1 : -1);
    }

    /**
     * 팔방 북 (start 북부터 way 쪽으로 차례로): 북이 울린 쪽 부채꼴 (가운데에서 cone 도 · inner 칸 밖) 에 lead 박 뒤 벼락. 2페이즈는 마주 보는 북 둘씩.
     * 이나에는 제자리에서 박자마다 북채를 내려침 (허공의 북)
     */
    public static boolean drumsFrom(Bosses.Unit u, int start, int way) {
        Obj Dr = u.def.obj("drums");
        M m = mem(u);
        int beats = (int) Dr.num("beats");
        int beat = beat(u);
        int lead = (int) u.def.num("lead");
        boolean pairs = m.phase2;
        double R = arenaRadius(u);
        double cone = Dr.num("cone");
        double inner = Dr.num("inner");
        m.body.want = angOf(dirTo(feetOf(u), u.center));
        act(u, "cast_up", 1);
        play(u.dim, snd(u, "charge"), feetOf(u), 1.2, 0.6);
        explain(u, "drums", "§e[보스] 팔방 북: §f북이 울린 쪽 (주홍 부채꼴) 에 §e" + lead + "박 뒤§f 벼락 — 북이 차례로 돕니다");
        List<Bosses.Step> steps = new ArrayList<>();
        int pre = 8;
        for (int k = 0; k < beats; k++) {
            final int i = Math.floorMod(start + k * way, 8);
            int at = pre + k * beat;
            steps.add(step(Math.max(0, at - 3), (x, n) -> act(x, "smite", Math.max(1.0, 9.0 / Math.max(4, beat - 1)))));
            steps.add(step(at, (x, n) -> {
                for (int j : pairs ? new int[] {i, i + 4} : new int[] {i}) {
                    drumHit(x, j, 0.9, 1);
                    fanMarks(x.dim, x.center, dirOf(drumAng(j)), R, cone, lead * beat, MARK, 1.5);
                }
            }));
            steps.add(step(at + lead * beat, (x, n) -> {
                for (int j : pairs ? new int[] {i, i + 4} : new int[] {i}) wedgeStrike(x, j, R, cone, inner, Dr.num("damage"));
            }));
        }
        u.api.cast(u, "drums", pre + (beats - 1) * beat + lead * beat + 10, steps);
        return true;
    }

    /** 북 j 쪽 부채꼴에 벼락: 안의 사람 (inner 칸 밖) 피해 · 줄기 셋 */
    static void wedgeStrike(Bosses.Unit u, int j, double R, double cone, double inner, double damage) {
        Vec3 dir = dirOf(drumAng(j));
        Vec3 c = u.center;
        for (ServerPlayer p : targets(u)) {
            if (hdist(p.position(), c) < inner || !inFan(p.position(), c, dir, R + 0.5, cone, 0.4)) continue;
            hitSky(u, p, damage);
        }
        double half = cone * 0.5 * DEG * 0.7;
        double base = drumAng(j);
        for (int s = 0; s < 3; s++) {
            double r = inner + 2 + (R - inner - 3) * (s + random() * 0.6) / 3.0;
            double a = base + (random() * 2 - 1) * half;
            bolt(u, new Vec3(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r), 14 + random() * 6, s == 1 ? 1.6 : 1, s == 1);
        }
    }

    // ------------------------------------------------------------ 패턴: 번개 줄

    public static boolean ropes(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj Ro = u.def.obj("ropes");
        int count = (int) Ro.num("count");
        int skip = (int) Ro.num("skip");
        List<Integer> starts = new ArrayList<>();
        for (int i = 0; i < 8; i++) starts.add(i);
        starts = BossKit.shuffle(starts);
        List<int[]> lines = new ArrayList<>();
        for (int i = 0; i < count && i < starts.size(); i++) lines.add(new int[] {starts.get(i), starts.get(i) + skip});
        return ropesOf(u, lines);
    }

    /** 번개 줄 (북 a → 북 b 줄마다): windup 틱 동안 줄이 지직이며 예고 → 줄을 따라 벼락 (폭 width 안의 사람 피해) */
    public static boolean ropesOf(Bosses.Unit u, List<int[]> lines) {
        Obj Ro = u.def.obj("ropes");
        M m = mem(u);
        int wu = (int) Ro.num("windup");
        double width = Ro.num("width");
        m.body.want = angOf(dirTo(feetOf(u), u.center));
        act(u, "cast_up", 0.8);
        play(u.dim, snd(u, "charge"), feetOf(u), 0.9, 0.8);
        explain(u, "ropes", "§e[보스] 번개 줄: §f북과 북 사이에 줄이 걸리면 곧 그 줄을 따라 벼락 — 줄 밖으로");
        for (int[] l : lines) {
            Vec3 a = drumFloor(u, l[0]);
            Vec3 b = drumFloor(u, l[1]);
            lineMarks(u.dim, a, b, width, wu, MARK);
        }
        List<Bosses.Step> steps = new ArrayList<>();
        for (int t = 0; t < wu; t += 4) {
            steps.add(step(t, (x, n) -> {
                Drums dr = mem(x).drums;
                if (dr == null) return;
                for (int[] l : lines) {
                    SkillFx.bolt(x.dim, dr.drumAt(l[0]), dr.drumAt(l[1]), GOLD, Opt.of("jag", 0.6, "thick", 0.05, "life", 0.22));
                    if ((n / 4) % 2 == 0) {
                        dr.pulse(l[0], 0.5F);
                        dr.pulse(l[1], 0.5F);
                    }
                }
            }));
        }
        steps.add(step(Math.max(0, wu - 4), (x, n) -> act(x, "smite", 1)));
        steps.add(step(wu, (x, n) -> {
            Drums dr = mem(x).drums;
            for (int[] l : lines) {
                Vec3 a = drumFloor(x, l[0]);
                Vec3 b = drumFloor(x, l[1]);
                for (ServerPlayer p : targets(x)) if (nearSegment(p.position(), a, b, width + 0.3)) hitSky(x, p, Ro.num("damage"));
                if (dr != null) {
                    SkillFx.bolt(x.dim, dr.drumAt(l[0]), dr.drumAt(l[1]), CORE, Opt.of("jag", 0.4, "thick", 0.14, "life", 0.4));
                    drumHit(x, l[0], 1.1, 1);
                    drumHit(x, l[1], 1.1, 1);
                }
                for (int s = 1; s <= 3; s++) {
                    double k = s / 4.0;
                    bolt(x, new Vec3(a.x + (b.x - a.x) * k, a.y, a.z + (b.z - a.z) * k), 12, s == 2 ? 1.5 : 1, s == 2);
                }
            }
        }));
        u.api.cast(u, "ropes", wu + 14, steps);
        return true;
    }

    // ------------------------------------------------------------ 패턴: 벼락 도약

    public static boolean leap(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj L = u.def.obj("leap");
        Vec3 bp = feetOf(u);
        ServerPlayer t = null;
        double best = -1;
        for (ServerPlayer p : list) {
            double d = hdist(p.position(), bp);
            if (d < L.num("min") || d > L.num("max") || Math.abs(p.getY() - u.center.y) >= 4) continue;
            if (d > best) {
                best = d;
                t = p;
            }
        }
        if (t == null) return false;
        return leapTo(u, keepIn(u, t.getX(), t.getZ()));
    }

    /** 벼락 도약 (spot = 떨어질 바닥): 원 예고 windup 틱 → jump 틱 동안 뛰어 북채로 내려찍음 (원 안 피해 · 큰 벼락) → 빈틈 */
    public static boolean leapTo(Bosses.Unit u, Vec3 spot) {
        Obj L = u.def.obj("leap");
        M m = mem(u);
        int wu = (int) L.num("windup");
        int jump = (int) L.num("jump");
        int open = (int) L.num("open");
        double r = L.num("radius");
        m.body.want = angOf(dirTo(feetOf(u), spot));
        disc(u.dim, spot, r, wu + jump, MARK);
        play(u.dim, snd(u, "charge"), feetOf(u), 0.7, 0.8);
        explain(u, "leap", "§e[보스] 벼락 도약: §f주홍 원에 뛰어내려 내려찍습니다 — 원 밖으로, 내려앉은 뒤 §d빈틈");
        act(u, "rn_leap_slam", 18.0 / (jump + 6));
        u.api.cast(u, "leap", wu + jump + open + 8, step(Math.max(0, wu - 6), (x, n) -> {
            Vec3 f = feetOf(x);
            x.dim.sendParticles(ParticleTypes.ELECTRIC_SPARK, f.x, f.y + 0.2, f.z, 12, 0.5, 0.1, 0.5, 0.2);
        }), step(wu, (x, n) -> {
            startMove(x, spot, jump, L.num("height"), "leap");
            play(x.dim, snd(x, "dash"), feetOf(x), 0.8, 0.9);
        }), step(wu + jump, (x, n) -> {
            for (ServerPlayer p : targets(x)) {
                if (hdist(p.position(), spot) > r + 0.3) continue;
                Vec3 away = dirTo(spot, p.position());
                double[] kk = knockIn(x, p, away.x * 0.8, away.z * 0.8);
                bossHit(x, p, L.num("damage"), Opt.of("knock", knock(kk[0], kk[1], 0.45)));
            }
            bolt(x, spot, 26, 2.4, true);
            RuneKit.novaRing(x.dim, spot, 0.5, r, GOLD, CORE, Opt.of("life", 0.5));
            play(x.dim, snd(x, "heavy"), spot, 1.0, 1.2);
            open(x, open);
        }));
        return true;
    }

    // ------------------------------------------------------------ 패턴: 넘침 (쌀알)

    public static boolean overflow(Bosses.Unit u, long now, List<ServerPlayer> list) {
        M m = mem(u);
        Obj O = u.def.obj("overflow");
        if (m.grains.size() >= O.num("grains") * 3) return false;
        List<ServerPlayer> to = new ArrayList<>();
        for (ServerPlayer p : list) if (Math.abs(p.getY() - u.center.y) < 4) to.add(p);
        if (to.isEmpty()) return false;
        to = BossKit.shuffle(to);
        if (to.size() > 4) to = new ArrayList<>(to.subList(0, 4));
        return overflowOn(u, to);
    }

    /** 넘침: 됫박을 들어 쌀알을 하늘로 — 사람마다 grains 알이 둘레 scatter 칸에 쏟아짐 (fall 틱 뒤 앉음 · life 틱 남음) */
    public static boolean overflowOn(Bosses.Unit u, List<ServerPlayer> to) {
        Obj O = u.def.obj("overflow");
        M m = mem(u);
        if (!to.isEmpty()) m.body.want = angOf(dirTo(feetOf(u), to.get(0).position()));
        act(u, "throw", 0.8);
        play(u.dim, snd(u, "laugh"), feetOf(u), 1.1, 0.9);
        if (m.told.add("overflow_line")) line(u, "자, 이것도 받고, 저것도 받아!");
        explain(u, "overflow", "§e[보스] 넘침: §f쌀알을 받으면 §e풍요§f (이나에에게 주는 피해 · 빠르기) — " + (int) O.num("max") + "개를 넘기면 §c넘쳐서 감전");
        u.api.cast(u, "overflow", 26, step(7, (x, n) -> {
            Vec3 hand = handOf(x);
            SkillFx.burst(x.dim, hand, RICE, 1.2, 0.3);
            x.dim.sendParticles(ParticleTypes.END_ROD, hand.x, hand.y + 0.3, hand.z, 18, 0.25, 0.6, 0.25, 0.25);
            play(x.dim, snd(x, "overflow"), hand, 1.6, 0.8);
            int fall = (int) O.num("fall");
            double sc = O.num("scatter");
            for (ServerPlayer p : to) {
                for (int g = 0; g < (int) O.num("grains"); g++) {
                    double a = random() * TAU;
                    double r = 1.6 + random() * (sc - 1.6);
                    Vec3 spot = keepIn(x, p.getX() + Math.cos(a) * r, p.getZ() + Math.sin(a) * r);
                    long land = n + fall + g * 2;
                    mem(x).grains.add(new Grain(spot, land, land + (long) O.num("life")));
                    disc(x.dim, spot, 0.9, fall + g * 2, GOLD, Opt.of("fill", false, "alpha", 0.7));
                    RuneKit.flyStreak(x.dim, new Vec3(spot.x, spot.y + 7, spot.z), new Vec3(spot.x, spot.y + 0.3, spot.z), 7 / ((fall + g * 2) / 20.0), RICE, GOLD, 0.35,
                            0.12);
                }
            }
        }));
        return true;
    }

    /** 쌀알: 앉으면 반짝이며 남고, 사람이 닿으면 풍요 (넘치면 감전) */
    static void grainTick(Bosses.Unit u, long now) {
        M m = mem(u);
        Obj O = u.def.obj("overflow");
        double rr = O.num("radius");
        List<ServerPlayer> ps = targets(u);
        for (Iterator<Grain> it = m.grains.iterator(); it.hasNext();) {
            Grain g = it.next();
            if (now >= g.until) {
                u.dim.sendParticles(ParticleTypes.WAX_OFF, g.at.x, g.at.y + 0.3, g.at.z, 3, 0.15, 0.1, 0.15, 0.02);
                it.remove();
                continue;
            }
            if (now < g.landAt) continue;
            if (!g.landed) {
                g.landed = true;
                CommonSkills.voltRing(u.dim, new Vec3(g.at.x, g.at.y + 0.08, g.at.z), 0.8, 0.4, RICE, GOLD);
                u.dim.sendParticles(ParticleTypes.END_ROD, g.at.x, g.at.y + 0.2, g.at.z, 4, 0.1, 0.05, 0.1, 0.03);
                play(u.dim, "block.amethyst_block.chime", g.at, 1.6, 0.5);
            }
            if ((now + g.at.x) % 4 < 1) {
                u.dim.sendParticles(ParticleTypes.END_ROD, g.at.x, g.at.y + 0.35, g.at.z, 1, 0.08, 0.08, 0.08, 0.0);
                u.dim.sendParticles(ParticleTypes.WAX_ON, g.at.x, g.at.y + 0.25, g.at.z, 1, 0.12, 0.05, 0.12, 0.0);
            }
            if (now % 20 == 0) disc(u.dim, g.at, 0.7, 20, GOLD, Opt.of("fill", false, "alpha", 0.55));
            for (ServerPlayer p : ps) {
                if (hdist(p.position(), g.at) > rr || Math.abs(p.getY() - g.at.y) > 2) continue;
                it.remove();
                takeRice(u, p, now);
                break;
            }
        }
    }

    /** 쌀알 한 알을 받음: 풍요 +1 (주는 피해 · 빠르기) — max 를 넘기면 넘쳐서 감전 (피해 · 속박 · 풍요 0) */
    public static void takeRice(Bosses.Unit u, ServerPlayer p, long now) {
        M m = mem(u);
        Obj O = u.def.obj("overflow");
        Rice r = m.rice.computeIfAbsent(p.getUUID(), k -> new Rice());
        if (now >= r.until) r.n = 0;
        r.n++;
        Vec3 at = p.position();
        if (r.n > (int) O.num("max")) {
            r.n = 0;
            r.until = 0;
            hitSky(u, p, O.num("shock"));
            Status.root(p, (int) O.num("stun"), BossKit.rootLabel("감전"));
            bolt(u, at, 12, 1.4, true);
            CommonSkills.voltRing(u.dim, new Vec3(at.x, at.y + 0.1, at.z), 1.6, 0.6, GOLD, CORE);
            BossKit.notify(p, "§c§l넘쳤다! §f감전", 40);
            return;
        }
        r.until = now + (long) O.num("ticks");
        BossKit.addEffect(p, "speed", (int) O.num("ticks"), r.n >= 4 ? 1 : 0, false);
        play(u.dim, snd(u, "grain"), at, 0.9 + r.n * 0.12, 0.8);
        u.dim.sendParticles(ParticleTypes.WAX_ON, at.x, at.y + 1, at.z, 8, 0.3, 0.5, 0.3, 0.05);
        BossKit.notify(p, "§e풍요 §f" + r.n + "§7/" + (int) O.num("max"), 40);
    }

    /** 풍요 수 (시험 — 끝났으면 0) */
    public static int riceOf(Bosses.Unit u, ServerPlayer p) {
        M m = mem(u);
        Rice r = m == null ? null : m.rice.get(p.getUUID());
        return r == null || Tasks.now() >= r.until ? 0 : r.n;
    }

    /** 땅에 남은 쌀알 수 (시험) */
    public static int grainCount(Bosses.Unit u) {
        M m = mem(u);
        return m == null ? 0 : m.grains.size();
    }

    /** 풍요가 있는 사람 둘레의 불티 (수만큼) · 끝난 풍요 지움 */
    static void riceTick(Bosses.Unit u, long now) {
        M m = mem(u);
        if (now % 10 != 0) return;
        for (ServerPlayer p : fighters(u)) {
            Rice r = m.rice.get(p.getUUID());
            if (r == null) continue;
            if (now >= r.until) {
                m.rice.remove(p.getUUID());
                continue;
            }
            u.dim.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1.0, p.getZ(), r.n * 2, 0.35, 0.5, 0.35, 0.03);
        }
    }

    // ------------------------------------------------------------ 2페이즈: 거대한 형상 · 큰 북

    /** 2페이즈 시작: 무적 roar 틱 — 등 뒤 (사람들 반대쪽 가장자리) 에 거대한 빛의 형상이 솟고, 마당의 북이 높이 뜸 */
    public static void awaken(Bosses.Unit u, long now) {
        M m = mem(u);
        Obj P = u.def.obj("phase2");
        m.phase2 = true;
        m.phase2Pending = false;
        m.phase2At = now;
        u.immune = true;
        m.move = null;
        m.body.h = 0;
        int roar = (int) P.num("roar");
        // 형상이 설 쪽: 사람들 무게 중심의 반대쪽 (없으면 이나에의 등 뒤)
        double sx = 0;
        double sz = 0;
        int n = 0;
        for (ServerPlayer p : targets(u)) {
            sx += p.getX();
            sz += p.getZ();
            n++;
        }
        Vec3 c = u.center;
        m.giantAng = n > 0 ? angOf(dirTo(new Vec3(sx / n, c.y, sz / n), c)) : m.body.yaw + Math.PI;
        if (n > 0 && Math.hypot(sx / n - c.x, sz / n - c.z) < 1) m.giantAng = m.body.yaw + Math.PI;
        // 가운데 벼락 기둥이 형상의 몸통을 가리지 않게 조금 비켜 섬
        m.giantAng += GIANT_SIDE;
        m.body.want = angOf(dirTo(feetOf(u), c));
        act(u, "rn_awakening", 1);
        Vec3 f = feetOf(u);
        bolt(u, f, 30, 2.6, true);
        play(u.dim, snd(u, "roar"), c, 0.7, 3);
        play(u.dim, snd(u, "bell"), c, 0.6, 2);
        // 연출을 보지 않는 둘레 사람 (보는 사람은 큰 글자가 막힘 — 자막으로)
        title(u, "§e§l넘치는 벼락", "§f하늘의 큰 북이 울립니다");
        // 거대한 형상 (가장자리 밖 — 땅에서 솟아오름)
        double gr = arenaRadius(u) + 4;
        Vec3 gAt = new Vec3(c.x + Math.cos(m.giantAng) * gr, c.y - GIANT_SINK, c.z + Math.sin(m.giantAng) * gr);
        if (m.giant != null) m.giant.remove();
        m.giant = RigActor.spawn(u.dim, gAt, BossKit.yawOfAng(m.giantAng + Math.PI), look(u, true));
        m.giant.scaleTo(2F);
        m.giantT0 = now;
        // 3인칭 연출: 이나에 뒤에서 솟는 형상 (사람들 뒤 → 이나에 발치에서 올려다봄)
        m.scene = Cutscene.playWithoutSelf(u.dim, targets(u), awakenShots(u), List.of(
                new Cutscene.Line(6, 34, "이나에", "아직 반밖에 안 줬는데?"),
                new Cutscene.Line(36, roar - 2, "이나에", "자, 하늘의 큰 북이야 — 더 크게 줄게!")), null);
        m.sceneKind = "awaken";
        if (m.drums != null) m.drums.liftTo = 1;
        m.nextAttack = now + roar + 10;
        List<Bosses.Step> steps = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            final int k = i;
            steps.add(step(10 + i * 3, (x, t) -> drumHit(x, k, 0.6 + k * 0.08, 1)));
        }
        steps.add(step(34, (x, t) -> {
            RigActor g = mem(x).giant;
            if (g != null) g.play("cast_up", 0.7F);
            play(x.dim, snd(x, "thunder"), x.center, 0.7, 3);
        }));
        steps.add(step(Math.max(1, roar - 4), (x, t) -> awakenDone(x)));
        u.api.cast(u, "awaken", roar, steps);
    }

    /** 2페이즈 전환 끝 (연출을 다 봤거나 모두 건너뜀): 형상은 다 솟은 채 · 싸움 다시 */
    static void awakenDone(Bosses.Unit u) {
        M m = mem(u);
        if (u.cast != null && "awaken".equals(u.cast.id)) u.cast = null;
        long now = Tasks.now();
        if (now - m.giantT0 < 40) m.giantT0 = now - 40;
        if (!u.immune) return;
        u.immune = false;
        m.greatAt = now + (long) u.def.obj("great").num("first");
        m.nextAttack = Math.max(m.nextAttack, now + 10);
    }

    /** 전환 연출의 컷: ① 사람들 뒤에서 이나에 너머 솟는 형상 ② 이나에 발치에서 형상을 올려다봄 */
    static List<Cutscene.Shot> awakenShots(Bosses.Unit u) {
        M m = mem(u);
        Vec3 c = u.center;
        Vec3 g = dirOf(m.giantAng);
        Vec3 side = new Vec3(-g.z, 0, g.x);
        Vec3 b = feetOf(u);
        double gr = arenaRadius(u) + 4;
        Vec3 giant = new Vec3(c.x + g.x * gr, c.y + 9, c.z + g.z * gr);
        Vec3 a1 = new Vec3(c.x - g.x * 16 + side.x * 4, c.y + 5, c.z - g.z * 16 + side.z * 4);
        Vec3 a2 = new Vec3(c.x - g.x * 12 + side.x * 2, c.y + 7, c.z - g.z * 12 + side.z * 2);
        Vec3 b1 = new Vec3(b.x - g.x * 4 + side.x * 2.5, b.y + 0.8, b.z - g.z * 4 + side.z * 2.5);
        Vec3 b2 = new Vec3(b.x - g.x * 5 - side.x * 2, b.y + 0.6, b.z - g.z * 5 - side.z * 2);
        int roar = (int) u.def.obj("phase2").num("roar");
        return List.of(new Cutscene.Shot(a1, a2, new Vec3(b.x, b.y + 2, b.z), giant, 34),
                new Cutscene.Shot(b1, b2, new Vec3(giant.x, giant.y + 4, giant.z), new Vec3(giant.x, giant.y + 6, giant.z), roar - 34));
    }

    /** 형상: 솟아오름 (giantT0 부터 40틱 — 크기 2 → giant · 땅속에서 위로), 그 뒤 숨 쉬듯 · 고개는 이나에 둘레의 사람 쪽 */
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
        if (now % 6 == 0 && k >= 1) {
            Vec3 at = g.position();
            u.dim.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + big * 1.2, at.z, 4, big * 0.4, big * 0.6, big * 0.4, 0.05);
        }
    }

    /**
     * 큰 북 (2페이즈): 형상이 등의 북을 beats 번 울림 (한 박 = 박자 × 2) — 마당 전체가 차오르고, 벼락 기둥 곁 (safe 칸) 만 초록. 마지막 박에 마당 전체 벼락 · 가장 큰
     * 벼락은 기둥이 대신 받음. 그 뒤 이나에 빈틈
     */
    public static boolean great(Bosses.Unit u, long now) {
        Obj G = u.def.obj("great");
        M m = mem(u);
        int beats = (int) G.num("beats");
        int gb = beat(u) * 2;
        int total = beats * gb;
        double R = arenaRadius(u);
        double safe = G.num("safe");
        Vec3 c = u.center;
        double[] ev = pair(G, "every");
        // 영상 (filmDemo): 큰 북은 차례에 넣은 한 번만
        m.greatAt = Bosses.filmDemo ? NEVER : now + (long) (rnd((int) ev[0], (int) ev[1]) * u.cdMult) + total;
        m.body.want = angOf(dirTo(feetOf(u), c));
        act(u, "rn_thundercloud", 36.0 / Math.max(12, total));
        disc(u.dim, c, R, total, MARK, Opt.of("alpha", 0.9));
        disc(u.dim, c, safe, total, SAFE, Opt.of("fill", false, "alpha", 1.0));
        explain(u, "great", "§e[보스] 큰 북: §f거대한 형상이 큰 북을 " + beats + "번 울리면 마당 전체에 벼락 — §a가운데 벼락 기둥 곁§f만 안전");
        RigActor g = m.giant;
        if (g != null) g.play("cast_up", (float) (14.0 / Math.max(8, gb)));
        List<Bosses.Step> steps = new ArrayList<>();
        for (int b = 0; b < beats; b++) {
            final int k = b;
            steps.add(step((long) k * gb + 2, (x, t) -> {
                M mm = mem(x);
                RigActor gg = mm.giant;
                if (gg != null) {
                    gg.play("smite", 1.2F);
                    int pi = 1 + Math.floorMod(k * 3, Math.max(1, gg.props() - 1));
                    gg.pulse(pi, 1F);
                    Vec3 dAt = gg.propAt(pi);
                    SkillFx.ring(x.dim, dAt, dirTo(dAt, x.center), GOLD, 6.0, 0.5, 4.0);
                    play(x.dim, snd(x, "bigdrum"), dAt, 0.6, 4);
                }
                play(x.dim, snd(x, "drum"), x.center, 0.5 + k * 0.05, 3);
                // 기둥이 받을 자리 표시 (안전 원 둘레 번쩍임)
                CommonSkills.voltRing(x.dim, new Vec3(x.center.x, x.center.y + 0.1, x.center.z), safe, 0.4, SAFE, CORE);
                for (int i = 0; i < 8; i++) if ((i + k) % 2 == 0) drumHit(x, i, 0.5, 0.6F);
            }));
        }
        steps.add(step(total - 3, (x, t) -> {
            RigActor gg = mem(x).giant;
            if (gg != null) gg.play("slam", 1.2F);
        }));
        steps.add(step(total, (x, t) -> {
            Vec3 cc = x.center;
            // 기둥이 받음: 가장 큰 벼락 (피뢰침 끝)
            Vec3 top = new Vec3(cc.x, cc.y + ArenaThemes.INAE_PILLAR_H, cc.z);
            CommonSkills.godBolt(x.dim, top, 34, 3.2);
            CommonSkills.voltRing(x.dim, new Vec3(cc.x, cc.y + 0.12, cc.z), safe, 0.9, GOLD, CORE);
            play(x.dim, snd(x, "thunder"), cc, 0.6, 4);
            play(x.dim, snd(x, "bell"), top, 0.8, 2);
            for (ServerPlayer p : targets(x)) {
                if (hdist(p.position(), cc) <= safe + 0.2) {
                    BossKit.hintFace(p, "§a기둥이 받아냈습니다", Opt.of("dist", 2.4, "up", 0.3));
                    continue;
                }
                hitSky(x, p, G.num("damage"));
                bolt(x, p.position(), 18, 1.3, false);
            }
            // 마당 전체 벼락 (그림 — 두 틱에 나눠)
            for (int s = 0; s < 14; s++) {
                final int ss = s;
                Tasks.later(ss / 5, () -> {
                    double a = random() * TAU;
                    double r = safe + 1.5 + random() * (R - safe - 2.5);
                    bolt(x, new Vec3(cc.x + Math.cos(a) * r, cc.y, cc.z + Math.sin(a) * r), 18 + random() * 8, ss % 4 == 0 ? 1.8 : 1, ss % 5 == 0);
                });
            }
            open(x, (int) G.num("open"));
        }));
        u.api.cast(u, "great", total + (int) G.num("open") + 6, steps);
        return true;
    }

    // ------------------------------------------------------------ 끝: 풍년가

    /**
     * 풍년가 (체력 finale.at): 무적 — 벼락 기둥 꼭대기로 뛰어올라 북 연타 (한 박 finale.beat · beats 박): 박마다 북이 울리고 둘 (마지막 last 박은 셋) 의
     * 낙뢰 원 (한 사람 발밑 · 마당 어딘가) — 두 박 뒤 떨어짐. 끝에 가장 큰 벼락이 기둥 (과 이나에) 에 내려앉고 시험 통과
     */
    public static void finale(Bosses.Unit u, long now) {
        M m = mem(u);
        Obj F = u.def.obj("finale");
        m.finale = true;
        m.finalePending = false;
        u.immune = true;
        m.openUntil = 0;
        int beats = (int) F.num("beats");
        int last = (int) F.num("last");
        int beat = (int) F.num("beat");
        double R = arenaRadius(u);
        Vec3 c = u.center;
        title(u, "§6§l풍년가", "§f끝까지 받아 내면 시험 통과");
        line(u, "풍년가다! 끝까지 받아!");
        play(u.dim, snd(u, "bell"), c, 1.0, 2.5);
        // 기둥 꼭대기로 (피뢰침 위)
        m.body.want = angOf(dirTo(feetOf(u), c));
        act(u, "leap_slam", 0.9);
        startMove(u, c, 16, 2.5, 0, FINALE_H, "finale", true);
        int pre = 22;
        List<Bosses.Step> steps = new ArrayList<>();
        for (int b = 0; b < beats; b++) {
            final int k = b;
            int at = pre + k * beat;
            steps.add(step(Math.max(0, at - 2), (x, t) -> act(x, k % 2 == 0 ? "smite" : "slash_h", Math.max(1.0, 9.0 / Math.max(4, beat - 1)))));
            steps.add(step(at, (x, t) -> {
                M mm = mem(x);
                int count = k >= beats - last ? 3 : 2;
                drumHit(x, k, 0.9 + (k % 4) * 0.1, 1);
                drumHit(x, k + 4, 0.9 + (k % 4) * 0.1, 0.7F);
                if (mm.giant != null && mm.giant.props() > 1) {
                    int pi = 1 + Math.floorMod(k, mm.giant.props() - 1);
                    mm.giant.pulse(pi, 1F);
                    if (k % 2 == 0) mm.giant.play("smite", 1.3F);
                }
                List<ServerPlayer> ps = targets(x);
                double rr = F.num("radius");
                for (int s = 0; s < count; s++) {
                    Vec3 spot;
                    if (s == 0 && !ps.isEmpty()) {
                        ServerPlayer p = ps.get(Math.floorMod(k, ps.size()));
                        spot = new Vec3(p.getX() + (random() - 0.5), c.y, p.getZ() + (random() - 0.5));
                    } else {
                        double a = random() * TAU;
                        double r = 3 + random() * (R - 4);
                        spot = new Vec3(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r);
                    }
                    final Vec3 sp = spot;
                    disc(x.dim, sp, rr, beat * 2, MARK);
                    Tasks.later(beat * 2, () -> {
                        if (!Bosses.live(x.enc) || !x.alive) return;
                        for (ServerPlayer p : targets(x)) if (hdist(p.position(), sp) <= rr + 0.2) hitSky(x, p, F.num("damage"));
                        bolt(x, sp, 16 + random() * 6, 1.2, true);
                    });
                }
                Vec3 top = bodyOf(x);
                SkillFx.bolt(x.dim, new Vec3(top.x, top.y + 1.6, top.z), new Vec3(top.x, top.y + 9, top.z), CORE, Opt.of("jag", 0.5, "thick", 0.08, "life", 0.2));
            }));
        }
        int end = pre + beats * beat + beat * 2;
        steps.add(step(end, (x, t) -> {
            RigActor gg = mem(x).giant;
            if (gg != null) gg.play("cast_up", 0.8F);
            act(x, "rn_awakening", 1);
            for (int i = 0; i < 8; i++) drumHit(x, i, 0.5, 1);
            play(x.dim, snd(x, "charge"), x.center, 0.5, 2);
            // 3인칭 연출 (끝): 기둥 위의 이나에 → 가장 큰 벼락 → 내려서 웃음 — 다 보면 (또는 모두 건너뛰면) 시험 통과
            M mm = mem(x);
            mm.scene = Cutscene.playWithoutSelf(x.dim, targets(x), endingShots(x), List.of(
                    new Cutscene.Line(16, 32, null, "풍년가"),
                    new Cutscene.Line(30, 58, "이나에", "다 받았네! …그럼 좀 더 줘도 되겠다!")), null);
            mm.sceneKind = "ending";
        }));
        steps.add(step(end + 16, (x, t) -> {
            Vec3 cc = x.center;
            Vec3 top = bodyOf(x);
            CommonSkills.godBolt(x.dim, new Vec3(cc.x, cc.y + ArenaThemes.INAE_PILLAR_H, cc.z), 40, 4.0);
            CommonSkills.godBolt(x.dim, top, 40, 2.0);
            for (int s = 0; s < 8; s++) {
                double a = s * TAU / 8 + random() * 0.3;
                bolt(x, new Vec3(cc.x + Math.cos(a) * 6, cc.y, cc.z + Math.sin(a) * 6), 22, 1.4, false);
            }
            CommonSkills.voltRing(x.dim, new Vec3(cc.x, cc.y + 0.12, cc.z), 7, 1.0, GOLD, CORE);
            play(x.dim, snd(x, "thunder"), cc, 0.5, 5);
            play(x.dim, snd(x, "thunder"), cc, 0.8, 5);
            play(x.dim, snd(x, "bell"), cc, 1.2, 3);
            x.dim.sendParticles(ParticleTypes.END_ROD, top.x, top.y + 1, top.z, 60, 1.5, 1.5, 1.5, 0.25);
        }));
        steps.add(step(end + 30, (x, t) -> {
            line(x, "다 받았네! …그럼 좀 더 줘도 되겠다!");
            play(x.dim, snd(x, "laugh"), bodyOf(x), 1.0, 1.2);
            // 기둥 곁으로 내려섬 (가장 가까운 사람 쪽)
            ServerPlayer p = nearest(x, targets(x), 999);
            Vec3 cc = x.center;
            Vec3 d = p != null ? dirTo(cc, p.position()) : dirOf(mem(x).body.yaw);
            Vec3 down = new Vec3(cc.x + d.x * (D(x).num("pillar") + 0.4), cc.y, cc.z + d.z * (D(x).num("pillar") + 0.4));
            mem(x).body.want = angOf(d);
            startMove(x, down, 16, 1.0, FINALE_H, 0, "finale_down", true);
            act(x, "rn_backstep", 0.9);
        }));
        steps.add(step(end + 58, (x, t) -> passed(x)));
        u.api.cast(u, "finale", end + 62, steps);
    }

    /** 끝 연출의 컷: ① 마당 가장자리 낮은 곳에서 기둥 위의 이나에를 올려다봄 (가장 큰 벼락) ② 내려서는 이나에 앞으로 다가감 */
    static List<Cutscene.Shot> endingShots(Bosses.Unit u) {
        Vec3 c = u.center;
        ServerPlayer p = nearest(u, targets(u), 999);
        Vec3 d = p != null ? dirTo(c, p.position()) : dirOf(mem(u).body.yaw);
        Vec3 side = new Vec3(-d.z, 0, d.x);
        Vec3 top = new Vec3(c.x, c.y + FINALE_H + 1.2, c.z);
        Vec3 land = new Vec3(c.x + d.x * (D(u).num("pillar") + 0.4), c.y + 1.3, c.z + d.z * (D(u).num("pillar") + 0.4));
        Vec3 a1 = new Vec3(c.x + d.x * 15 + side.x * 5, c.y + 1.5, c.z + d.z * 15 + side.z * 5);
        Vec3 a2 = new Vec3(c.x + d.x * 13 + side.x * 3, c.y + 2.5, c.z + d.z * 13 + side.z * 3);
        Vec3 b1 = new Vec3(land.x + d.x * 6 + side.x * 2, land.y + 1.5, land.z + d.z * 6 + side.z * 2);
        Vec3 b2 = new Vec3(land.x + d.x * 3.2 + side.x * 0.8, land.y + 0.4, land.z + d.z * 3.2 + side.z * 0.8);
        return List.of(new Cutscene.Shot(a1, a2, top, top, 30), new Cutscene.Shot(b1, b2, top, land, 28));
    }

    /** 시험 통과: 엔진의 쓰러짐 길 (보상 · 퀘스트 · Bosses.trial 글) — 모듈 dying 이 인사 */
    static void passed(Bosses.Unit u) {
        M m = mem(u);
        if (m == null || !u.alive || !Bosses.live(u.enc)) return;
        u.immune = false;
        ServerPlayer by = m.lastHitter != null && !m.lastHitter.isRemoved() ? m.lastHitter : nearest(u, targets(u), 999);
        Bosses.unitDied(u.enc, u, by);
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
            case "strike" -> strike(u, now, list);
            case "drums" -> drums(u, now, list);
            case "ropes" -> ropes(u, now, list);
            case "leap" -> leap(u, now, list);
            case "overflow" -> overflow(u, now, list);
            default -> false;
        };
    }

    /** forceNext · 영상 차례의 패턴을 바로 (시작했으면 true) */
    static boolean forced(Bosses.Unit u, String id, long now, List<ServerPlayer> list) {
        M m = mem(u);
        boolean r = switch (id) {
            case "great" -> m.phase2 && great(u, now);
            case "awaken" -> {
                awaken(u, now);
                yield true;
            }
            case "finale" -> {
                finale(u, now);
                yield true;
            }
            // 시험 · 영상: 거리가 맞지 않아도 (도약은 가까운 사람 둘레로 · 연타는 그쪽으로)
            case "leap" -> leap(u, now, list) || leapNear(u, list);
            case "strike" -> strike(u, now, list) || strikeToward(u, list);
            default -> run(u, id, now, list);
        };
        if (r && PATTERNS.contains(id)) after(u, id, now);
        else if (r && id.equals("great")) {
            double[] gap = pair(u.def.obj("phase2"), "gap");
            m.nextAttack = (u.cast != null ? u.cast.until : now) + rnd((int) gap[0], (int) gap[1]);
        }
        return r;
    }

    static boolean leapNear(Bosses.Unit u, List<ServerPlayer> list) {
        ServerPlayer t = nearest(u, list, 999);
        if (t == null) return false;
        Vec3 bp = feetOf(u);
        Vec3 d = dirTo(t.position(), bp);
        return leapTo(u, keepIn(u, t.getX() + d.x * 1.5, t.getZ() + d.z * 1.5));
    }

    /** 연타가 닿지 않으면: 대상 앞으로 달려든 뒤 (8틱) 다시 연타 (영상 차례 맨 앞 · 시험은 forceNext) */
    static boolean strikeToward(Bosses.Unit u, List<ServerPlayer> list) {
        ServerPlayer t = nearest(u, list, 999);
        if (t == null) return false;
        M m = mem(u);
        Vec3 d = dirTo(t.position(), feetOf(u));
        Vec3 at = keepIn(u, t.getX() + d.x * 2.4, t.getZ() + d.z * 2.4);
        m.body.want = angOf(dirTo(feetOf(u), at));
        act(u, "dash", 1);
        play(u.dim, snd(u, "dash"), feetOf(u), 1.2, 0.8);
        startMove(u, at, 8, 0.3, "dash");
        if (Bosses.filmDemo) m.demo.addFirst("strike");
        else forceNext = "strike";
        return true;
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
        if (m.phase2 && now >= m.greatAt && great(u, now)) {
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
        if (d <= u.def.obj("strike").num("reach") + 1) add.accept("strike", 3.5);
        add.accept("drums", 2.0);
        add.accept("ropes", 1.6);
        if (d >= u.def.obj("leap").num("min") && d <= u.def.obj("leap").num("max")) add.accept("leap", 2.6);
        add.accept("overflow", 1.4);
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
     * 영상 (Bosses.filmDemo — VanillaProbe boss:laeta): 한 편에 싸움 전체가 들어가게 — 1페이즈 패턴 다섯을 차례로, 체력을 2페이즈 문턱으로 내려 형상 · 큰 북 ·
     * 둘씩 울리는 북, 그 뒤 풍년가 문턱으로 내려 끝까지
     */
    static boolean demoPick(Bosses.Unit u, long now, List<ServerPlayer> list) {
        M m = mem(u);
        if (now < m.nextAttack) return false;
        if (m.demoStage < 0) {
            m.demoStage = 0;
            m.demo.addAll(List.of("drums", "overflow", "strike", "leap", "ropes"));
        }
        if (m.demo.isEmpty()) {
            if (m.demoStage == 0) {
                m.demoStage = 1;
                if (ok(u.boss)) u.boss.setHealth((float) (u.boss.getMaxHealth() * (u.def.obj("phase2").num("at") - 0.01)));
                m.demo.addAll(List.of("great", "drums"));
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
        if (forced(u, id, now, list)) return true;
        return false;
    }

    // ------------------------------------------------------------ 모듈

    @Override
    public void start(Bosses.Enc enc) {
        long now = Tasks.now();
        Obj d = enc.def;
        Vec3 c = enc.center;
        Vec3 p = enc.starter != null && !enc.starter.isRemoved() ? enc.starter.position() : new Vec3(c.x, c.y, c.z + 8);
        M m = new M();
        Vec3 toward = dirTo(c, p);
        double off = d.obj("drive").num("pillar") + 1.2;
        m.body.x = c.x + toward.x * off;
        m.body.z = c.z + toward.z * off;
        m.body.yaw = angOf(dirTo(new Vec3(m.body.x, c.y, m.body.z), p));
        m.t0 = now;
        for (String id : PATTERNS) {
            Obj o = d.obj(id);
            m.next.put(id, now + (long) (o.numOrNull("first") != null ? o.num("first") : ARRIVE + 20));
        }
        m.nextAttack = now + ARRIVE + 12;
        m.flipAt = now + 40;
        enc.mem = m;
        for (Bosses.Unit u : enc.units) u.mem = m;
        enc.meleeAt = NEVER;
        Vec3 at = new Vec3(m.body.x, c.y, m.body.z);
        // 등장 (3인칭 연출 — 무적): 북 여덟이 받침에서 떠오름 → 하늘이 갈라지며 벼락과 함께 내려섬 → 됫박을 내밂 → 북 여덟을 차례로 깨움 → 물러서서 싸움
        m.drums = Drums.spawn(enc);
        place(enc);
        enc.immune = true;
        play(enc.dim, snd(enc, "summon"), c, 0.8, 2);
        m.scene = Cutscene.playWithoutSelf(enc.dim, fighters(enc), arriveShots(enc, at, toward), List.of(
                new Cutscene.Line(14, 46, "이나에", "넘치게 줄 테니까 — 받아 봐!"),
                new Cutscene.Line(50, 82, "이나에", "둥 · 둥 — 쾅! 박자 놓치지 말고!"),
                new Cutscene.Line(84, ARRIVE - 2, null, "넘치는 벼락\n신의 시험 · 이나에")), null);
        m.sceneKind = "arrive";
        List<Bosses.Step> steps = new ArrayList<>();
        steps.add(step(4, (x, t) -> play(x.dim, snd(x, "charge"), x.center, 0.6, 2)));
        steps.add(step(10, (x, t) -> arriveBody(x)));
        steps.add(step(14, (x, t) -> line(x, "넘치게 줄 테니까 — 받아 봐!")));
        steps.add(step(36, (x, t) -> {
            act(x, "shop_hand", 1);
            play(x.dim, snd(x, "laugh"), bodyOf(x), 1.2, 1);
        }));
        for (int i = 0; i < 8; i++) {
            final int k = i;
            steps.add(step(50 + i * 4, (x, t) -> {
                drumHit(x, k, 0.7 + k * 0.1, 1);
                if (k % 2 == 0) act(x, "smite", 1.1);
            }));
        }
        steps.add(step(86, (x, t) -> {
            for (int i = 0; i < 8; i++) drumHit(x, i, 0.6, 1);
            bolt(x, new Vec3(x.center.x, x.center.y + ArenaThemes.INAE_PILLAR_H, x.center.z), 26, 2.4, true);
            act(x, "cast_up", 1);
        }));
        steps.add(step(ARRIVE - 4, (x, t) -> arriveDone(x)));
        enc.api.cast(enc, "arrive", ARRIVE, steps);
    }

    /** 등장: 벼락과 함께 몸이 나타남 (이미 있으면 그대로) */
    static void arriveBody(Bosses.Unit u) {
        M m = mem(u);
        if (m.actor != null) return;
        Vec3 at = feetOf(u);
        bolt(u, at, 30, 2.6, true);
        m.actor = RigActor.spawn(u.dim, at, BossKit.yawOfAng(m.body.yaw), look(u, false));
        m.actor.play("rune_channel", 1F);
    }

    /** 등장 끝 (연출을 다 봤거나 모두 건너뜀): 몸 · 북 · 싸움 시작 */
    static void arriveDone(Bosses.Unit u) {
        M m = mem(u);
        arriveBody(u);
        if (u.cast != null && "arrive".equals(u.cast.id)) u.cast = null;
        if (!u.immune) return;
        u.immune = false;
        long now = Tasks.now();
        m.nextAttack = Math.max(m.nextAttack, now + 12);
        BossKit.hintSay(u, "§e[보스] 이나에: §f북이 울린 쪽에 §e박자 뒤 벼락§f — 둥 · 둥 · 쾅. 주홍 예고를 보고 계속 움직이세요");
    }

    /**
     * 등장 연출의 컷 (at = 내려설 자리 · toward = 가운데에서 부른 사람 쪽): ① 부른 사람 뒤 높이에서 벼락 기둥 꼭대기를 보며 다가감 (하늘이 갈라짐) ② 내려선
     * 이나에 둘레를 낮게 돎 (북을 깨움) ③ 뒤로 높이 빠지며 마당 전체
     */
    static List<Cutscene.Shot> arriveShots(Bosses.Unit u, Vec3 at, Vec3 toward) {
        Vec3 c = u.center;
        Vec3 side = new Vec3(-toward.z, 0, toward.x);
        Vec3 top = new Vec3(c.x, c.y + ArenaThemes.INAE_PILLAR_H - 1, c.z);
        Vec3 chest = new Vec3(at.x, at.y + 1.3, at.z);
        Vec3 a1 = new Vec3(c.x + toward.x * 17, c.y + 10, c.z + toward.z * 17);
        Vec3 a2 = new Vec3(c.x + toward.x * 12 + side.x * 3, c.y + 6, c.z + toward.z * 12 + side.z * 3);
        Vec3 b1 = new Vec3(at.x + toward.x * 3.6 + side.x * 2.6, at.y + 1.1, at.z + toward.z * 3.6 + side.z * 2.6);
        Vec3 b2 = new Vec3(at.x + toward.x * 3.4 - side.x * 2.4, at.y + 2.0, at.z + toward.z * 3.4 - side.z * 2.4);
        Vec3 c2 = new Vec3(c.x + toward.x * 19 - side.x * 5, c.y + 12, c.z + toward.z * 19 - side.z * 5);
        return List.of(new Cutscene.Shot(a1, a2, top, chest, 30), new Cutscene.Shot(b1, b2, chest, chest, 52),
                new Cutscene.Shot(b2, c2, chest, new Vec3(c.x, c.y + 2, c.z), ARRIVE - 82));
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
        grainTick(u, now);
        riceTick(u, now);
        giantTick(u, now, ts);
        ambientTick(u, now);
    }

    /** 벼락맞이 밤 (사용자 카드 답 "밤으로"): 싸움터 둘레 사람에게만 하늘 시각 sky (BossSky — 세계 시각은 그대로) */
    static void skyTick(Bosses.Unit u) {
        Double sky = u.def.numOrNull("sky");
        if (sky == null) return;
        for (ServerPlayer p : BossKit.audience(u)) BossSky.show(p, sky.longValue());
    }

    /** 몸 둘레 불티 (2페이즈 더 많이) · 빈틈 동안 발밑 분홍 고리 · 풍년가 동안 기둥에 감기는 번개 */
    static void ambientTick(Bosses.Unit u, long now) {
        M m = mem(u);
        Vec3 b = bodyOf(u);
        if (now % 5 == 0) u.dim.sendParticles(ParticleTypes.ELECTRIC_SPARK, b.x, b.y + 1.1, b.z, m.phase2 ? 4 : 2, 0.35, 0.5, 0.35, 0.02);
        if (now < m.openUntil && now % 8 == 0) {
            SkillFx.fx(u.dim, "rpg:tele_disc", new Vec3(b.x, u.center.y + 0.07, b.z), Opt.of("dir", Vec3.ZERO, "size", 1.8, "life", 0.4, "color", OPEN, "alpha", 0.9));
        }
        if (m.finale && now % 6 == 0) {
            Vec3 c = u.center;
            double a = now * 0.4;
            SkillFx.bolt(u.dim, new Vec3(c.x + Math.cos(a) * 0.7, c.y + 1, c.z + Math.sin(a) * 0.7),
                    new Vec3(c.x + Math.cos(a + 2) * 0.7, c.y + ArenaThemes.INAE_PILLAR_H - 1, c.z + Math.sin(a + 2) * 0.7), GOLD, Opt.of("jag", 0.4, "thick", 0.06,
                            "life", 0.25));
        }
    }

    /** 빈틈 · 풍요 배율, 풍년가 문턱 아래로는 깎이지 않음 (문턱에 닿으면 다음 pick 에서 풍년가) */
    @Override
    public Bosses.Hurt hurt(Bosses.Unit u, ServerPlayer p, double amount, Bosses.Hit h) {
        M m = mem(u);
        if (m == null) return null;
        long now = Tasks.now();
        if (p != null) m.lastHitter = p;
        double k = 1;
        String mark = "";
        if (now < m.openUntil) {
            k *= 1 + u.def.obj("opening").num("bonus");
            mark = OPEN_MARK;
        }
        Rice r = p == null ? null : m.rice.get(p.getUUID());
        if (r != null && now < r.until && r.n > 0) {
            k *= 1 + u.def.obj("overflow").num("atk") * r.n;
            mark += RICE_MARK;
            // 쌓인 풍요가 이나에에게 방전 (금빛 줄기 — 사람마다 8틱에 한 번)
            if (now - m.sparkAt.getOrDefault(p.getUUID(), -100L) >= 8) {
                m.sparkAt.put(p.getUUID(), now);
                Vec3 b = bodyOf(u);
                RuneKit.streak(u.dim, new Vec3(p.getX(), p.getY() + 1.1, p.getZ()), new Vec3(b.x, b.y + 1.1, b.z), GOLD, 0.12, 0.2);
            }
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

    /** 시험 통과 (엔진 bossDied → 보상 앞): 땅에 내려 인사 (됫박을 내밂) · 금빛 반짝임 */
    @Override
    public void dying(Bosses.Enc enc) {
        M m = mem(enc);
        if (m == null) return;
        m.move = null;
        m.body.h = 0;
        m.grains.clear();
        try {
            place(enc);
        } catch (RuntimeException e) {
            // 무시
        }
        act(enc, "shop_hand", 0.8);
        Vec3 at = bodyOf(enc);
        enc.dim.sendParticles(ParticleTypes.WAX_ON, at.x, at.y + 1.2, at.z, 40, 1.2, 1.0, 1.2, 0.1);
        enc.dim.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1.2, at.z, 30, 1.0, 1.2, 1.0, 0.08);
    }

    /** 처치 (통과) 뒤 순위 아래: 걸린 시간 */
    @Override
    public List<String> killNote(Bosses.Enc enc) {
        M m = mem(enc);
        if (m == null) return null;
        long took = Tasks.now() - m.t0;
        return List.of("§e시험 시간 §f" + (took / 1200) + ":" + String.format(java.util.Locale.ROOT, "%02d", (took / 20) % 60));
    }

    /**
     * 끝 (통과 · 초기화 모두): 쌀알 · 풍요 지움. 통과면 배우는 잠깐 남아 인사한 뒤 빛으로 사라지고 (형상은 가라앉음) 북은 작아지며 사라짐, 초기화면 바로 (번쩍임과 함께)
     */
    @Override
    public void end(Bosses.Enc enc) {
        M m = mem(enc);
        if (m == null) return;
        boolean won = "dead".equals(enc.state);
        if (m.scene != null) {
            Cutscene.stop(m.scene, false);
            m.scene = null;
        }
        m.grains.clear();
        m.rice.clear();
        m.move = null;
        enc.immune = false;
        BossKit.clearBossFog(enc);
        RigActor a = m.actor;
        RigActor g = m.giant;
        Drums dr = m.drums;
        m.actor = null;
        m.giant = null;
        m.drums = null;
        ServerLevel level = enc.dim;
        if (!won) {
            if (a != null) {
                CommonSkills.godBolt(level, a.position(), 20, 1.4);
                a.remove();
            }
            if (g != null) g.remove();
            if (dr != null) dr.destroy();
            return;
        }
        if (dr != null) dr.fading = true;
        if (g != null) sink(g, 0, 40);
        // 인사가 끝날 때까지 밤 하늘 (그 뒤 세계 시각이 1초 안에 되돌림)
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
                CommonSkills.godBolt(level, p, 26, 1.6);
                level.sendParticles(ParticleTypes.END_ROD, p.x, p.y + 1, p.z, 40, 0.6, 1.0, 0.6, 0.12);
                SkillFx.play(level, "entity.lightning_bolt.thunder", p, 1.2, 1.5);
                a.remove();
            });
        }
    }

    /** 형상이 가라앉으며 작아짐 (t / total — 다 되면 치움) */
    static void sink(RigActor g, int t, int total) {
        if (!g.alive()) return;
        if (t >= total) {
            g.remove();
            return;
        }
        double k = 1 - (double) t / total;
        Vec3 p = g.position();
        g.scaleTo((float) Math.max(0.05, k * 9));
        g.moveTo(new Vec3(p.x, p.y - 0.25, p.z), g.yaw());
        Tasks.later(1, () -> sink(g, t + 1, total));
    }

    // ------------------------------------------------------------ 시험

    /** 몸 배우 (시험) */
    public static RigActor actorOf(Bosses.Unit u) {
        M m = mem(u);
        return m == null ? null : m.actor;
    }

    /** 거대한 형상 (시험 — 2페이즈 전이면 null) */
    public static RigActor giantOf(Bosses.Unit u) {
        M m = mem(u);
        return m == null ? null : m.giant;
    }

    /** 몸 높이 (시험 — 기둥 위 · 뛰는 중이면 0 보다 큼) */
    public static double heightOf(Bosses.Unit u) {
        M m = mem(u);
        return m == null ? 0 : m.body.h;
    }

    /** 마당의 북 (시험) */
    public static Drums drumsOf(Bosses.Unit u) {
        M m = mem(u);
        return m == null ? null : m.drums;
    }
}
