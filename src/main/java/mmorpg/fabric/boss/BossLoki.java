package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.Bosses.step;
import static mmorpg.fabric.boss.BossKit.bossHit;
import static mmorpg.fabric.boss.BossKit.bossSize;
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
import static mmorpg.fabric.boss.BossKit.snd;
import static mmorpg.fabric.boss.BossKit.sound;
import static mmorpg.fabric.boss.BossKit.title;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Js;
import mmorpg.core.Obj;
import mmorpg.fabric.FxDisplays;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.quest.HelActors;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneMob;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.Status;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-27 주간 레이드 보스 로키 (Lv.60 — 거짓과 변신의 신 · 수치는 rules_more BOSSES.loki · claude/loki-raid.md): 공허 속 마술 무대 (신전 테마 void_stage · 엔드
 * 차원 — {@link LokiStage}) 에서 싸움. 사용자 "로키는 초월보스도 아니고 필드보스도 아닌 주에 한번씩만 돌수 있는 레이드 보스" · "여러 사람이 들어가는 만큼 더 어렵게
 * 협동해야하는 기믹" → 파티 3명 이상 · 주 1회 ({@link RaidWeekly}) · 레이드에만 나오는 협동 기믹 (coop).
 * 움직이지 않는 보스 (중력 · 충돌 없음) 를 모듈이 매 틱 옮김 (떠서 다가옴 — 속성 rpg:gait → walk 무게, rpg:phase 1 = 깨진 가면 idle2). 엔진 평타는 쓰지 않음.
 * 패턴 시각은 캔버스 동작 그대로 (b-loki-anim.js — 설정의 hit · length):
 * <ul>
 * <li>갈고리 손: 앞 부채꼴을 X 자로 두 번 · 뱀의 혀: 앞 줄을 묾 → 독 웅덩이 · 갈라지는 무대: 가장 먼 셋의 자리에서 결정이 솟음 · 거짓 예언: 웃으면 원 밖, 쉿 하면 원 안이 터짐 ·
 * 가면 무도회: 넷으로 나뉨 (가짜는 좌우가 뒤집힌 거울 모습 — 진짜를 치면 멈칫, 가짜를 치면 그 사람이 맞음, 못 찾으면 넷이 구슬) · 원거리 견제 속임수 구슬</li>
 * <li>체력 50%: (레이드) 막간극 — 막이 무대를 가르고 파티 반이 무대 뒤로 → 뒤쪽은 꼭두각시 줄을 끊고 앞쪽은 버팀 → 깨진 가면 (가면을 뜯어 부숨 · 재사용 × phase2.cd) ·
 * 탈바꿈 큰 뱀 · 틈을 여는 헬 (헬의 환영이 망자의 손) · 아는 얼굴들 (25% 한 번 — {@link LokiFaces})</li>
 * <li>협동 기믹 (레이드만): 무대 조명 (사람 수만큼의 조명 원에 한 명씩) · 짝 가면 (같은 색끼리 붙고 흰 가면은 떨어짐) · 떨어지는 샹들리에 (여럿이 나눠 맞음) ·
 * 진짜를 보는 눈 (가면 무도회 · 아는 얼굴들의 진짜를 한 사람만 봄)</li>
 * <li>제한 시간 (enrage.limit): 막이 내림 — 로키가 깊이 인사하고 막이 내려 무대 위 모두 즉사</li>
 * </ul>
 * 이야기 갈래 loki_story (8장 8-5 「아버지」): 같은 패턴 · 약하게 · 협동 기믹 없음 + {@link LokiStory} (헬이 곁에서 붙잡음 · 헬 쪽 큰 공격은 멈칫 · 「멈칫」 · 「…헬.」).
 */
public final class BossLoki implements BossModule {
    static final String KEY = "loki";
    public static final double[] PINK = {1.0, 0.36, 0.78};
    public static final double[] VIOLET = {0.58, 0.28, 1.0};
    public static final double[] LIGHT = {1.0, 0.88, 0.97};
    public static final double[] DEEP = {0.18, 0.07, 0.28};
    /** 예고 (검은 무대 바닥에서 보이게 밝은 분홍) */
    public static final double[] MARK = {1.0, 0.34, 0.86};
    public static final double[] GOLD = {1.0, 0.84, 0.42};
    public static final double[] RED = {1.0, 0.2, 0.26};
    public static final double[] BLUE = {0.32, 0.58, 1.0};
    public static final double[] WHITE = {1.0, 1.0, 1.0};
    static final double TAU = Math.PI * 2;
    static final double DEG = Math.PI / 180;
    static final long NEVER = Long.MAX_VALUE;
    /** 동작 틀 (공격 자세) */
    public static final String ATK = "rpg_atk";
    /** 가면 무도회의 가짜 · 아는 얼굴의 맞는 칸 · 막간극의 꼭두각시 줄 (소품) */
    public static final String MIRROR = "rpg:prop_loki_mirror";
    public static final String STRING = "rpg:prop_loki_string";
    static final String MIRROR_ANIM = "animation.rpg.prop.loki_mirror.";
    /** 피해 숫자 앞 표시 (멈칫 — 받는 피해 덤) */
    public static final String STAG_MARK = "§d멈칫 ";
    /** 등장 (균열에서 솟아 두 팔을 펼침 — 동작 spawn 3.6초) */
    public static final int ARRIVE = 72;
    static final DustParticleOptions PINK_DUST = new DustParticleOptions(0xFF5CC8, 1.4F);
    static final DustParticleOptions RED_DUST = new DustParticleOptions(0xFF3344, 1.5F);
    static final DustParticleOptions BLUE_DUST = new DustParticleOptions(0x5294FF, 1.5F);
    static final DustParticleOptions WHITE_DUST = new DustParticleOptions(0xFFFFFF, 1.5F);
    static final DustParticleOptions GOLD_DUST = new DustParticleOptions(0xFFD66B, 1.3F);
    /** 짝 가면 (멀리서도 보이게 크게) */
    static final DustParticleOptions MASK_RED = new DustParticleOptions(0xFF3344, 2.3F);
    static final DustParticleOptions MASK_BLUE = new DustParticleOptions(0x4F8CFF, 2.3F);
    static final DustParticleOptions MASK_WHITE = new DustParticleOptions(0xFFFFFF, 2.0F);

    /**
     * 시험 · 영상: 다음 pick 에서 이 패턴 (claw · tongue · stage · prophecy · masque · serpent · helgate · faces · spot · masks · chandelier · interlude · awaken · curtain ·
     * 3판 cards · sleipnir · naglfar · saw · mistletoe · bowl · net · ragnarok)
     */
    public static String forceNext;
    /** 영상 boss:loki:more (2 · 3페이즈 차례 DEMO_MORE) — VanillaProbe 가 세움 */
    public static volatile boolean demoMore;

    private final String key;

    public BossLoki() {
        this(KEY);
    }

    /** 이 모듈이 맡은 보스 키 (loki · 8장 이야기 loki_story — 같은 싸움 · 약하게 · 헬과 함께) */
    public BossLoki(String key) {
        this.key = key;
    }

    @Override
    public String key() {
        return key;
    }

    @Override
    public List<String> propIds() {
        return List.of(MIRROR, LokiFaces.FACE, STRING);
    }

    // ------------------------------------------------------------ 기억

    public static final class M extends Bosses.Mem {
        public final Body body = new Body();
        public final Map<String, Long> next = new HashMap<>();
        public long nextAttack;
        public String lastPattern;
        public boolean phase2;
        public boolean awakenPending;
        public boolean interludeDone;
        public boolean facesDone;
        /** 멈칫 (패턴 없음 · 받는 피해 +bonus) */
        public long staggerUntil;
        public double bonus;
        /** 막간극 실패의 보호막 (받는 피해 × (1 − shield)) */
        public long shieldUntil;
        public double shield;
        public long t0;
        public long limit;
        public long collapseAt;
        public final Set<Long> warned = new HashSet<>();
        public ServerBossEvent timer;
        public final Set<String> told = new HashSet<>();
        public boolean vanished;
        public Masque masque;
        public LokiFaces.Run faces;
        public final List<Pool> pools = new ArrayList<>();
        public Spot spot;
        public Masks masks;
        public Chandelier chand;
        public Interlude inter;
        public final Map<String, Long> coopNext = new HashMap<>();
        public RuneMob illusion;
        /** 레이드 (협동 기믹이 있음 — 이야기 갈래는 false) */
        public boolean raid;
        /** 이야기 갈래 (LokiStory) */
        public LokiStory.S story;
        /** 끝 연출 중 (이야기 — 「…헬.」) */
        public boolean ending;
        /** 영상 (Bosses.filmDemo): 남은 패턴 차례 */
        public java.util.ArrayDeque<String> demo;
        /** 영상: 찍는 사람의 처음 자리 (카메라가 고정이라 멀리 가면 다음 차례 전에 되돌림) */
        public Vec3 filmHome;
        /** 2026-12-27 3판: 새 패턴 · 새 협동 · 3페이즈 ({@link LokiActs}) */
        public final LokiActs.S acts = new LokiActs.S();
    }

    /** 몸: 바닥 자리 (x, z) · 방향 yaw (라디안 — +x 에서 +z 쪽) · 돌아볼 쪽 want · 떠서 다가옴 무게 */
    public static final class Body {
        public double x;
        public double z;
        public double yaw;
        public Double want;
        public double gait;
        public double gaitTo;
        Double gaitSent;
        Integer phaseSent;
        double[] placed;
    }

    /** 뱀의 혀 독 웅덩이: 줄 (from → to · 폭) · 끝 틱 · 다음 피해 틱 */
    public record Pool(Vec3 from, Vec3 to, double width, long until, long[] nextAt) {}

    /** 가면 무도회: 가짜 셋 · 진짜 자리 · 끝 틱 · 그림자를 보는 사람 (null = 모두) */
    public static final class Masque {
        public final List<BedrockMob> fakes = new ArrayList<>();
        public Vec3 realAt;
        public long until;
        public Set<UUID> seers;
    }

    /** 무대 조명: 원 자리 · 끝 틱 */
    public static final class Spot {
        public final List<Vec3> circles = new ArrayList<>();
        public long until;
        public final List<Display.BlockDisplay> lamps = new ArrayList<>();
        /** 원마다 위의 자리 표시 (○ 빈 · ● 한 명 · ✖ 둘 이상) */
        public final List<Display.TextDisplay> marks = new ArrayList<>();
    }

    /** 짝 가면: 사람 → 색 (0 붉은 · 1 푸른 · 2 흰) · 끝 틱 */
    public static final class Masks {
        public final Map<UUID, Integer> color = new HashMap<>();
        public long until;
        /** 머리 위 큰 가면 표시 (◆ — 색) */
        public final Map<UUID, Display.TextDisplay> tags = new HashMap<>();
    }

    /** 떨어지는 샹들리에: 자리 · 끝 틱 · 그림 */
    public static final class Chandelier {
        public Vec3 at;
        public long t0;
        public long until;
        public final List<Display.BlockDisplay> parts = new ArrayList<>();
        /** 원 위의 인원 점 (● 안에 선 사람 · ○ 모자란 자리) */
        public Display.TextDisplay pips;
    }

    /** 막간극: 끝 틱 · 무대 뒤로 간 사람 · 줄 · 막 그림 · 가르는 줄 (z 방향 — 무대 가운데를 지나는 동서 줄의 북쪽이 뒤) */
    public static final class Interlude {
        public long until;
        public final Set<UUID> back = new HashSet<>();
        public final List<BedrockMob> strings = new ArrayList<>();
        public final List<Display.BlockDisplay> curtain = new ArrayList<>();
        public Vec3 axis;
        public Vec3 normal;
        /** 막 위의 남은 줄 수 (✂ n) */
        public Display.TextDisplay count;
    }

    public static M mem(Bosses.Unit u) {
        return u != null && u.mem instanceof M m ? m : null;
    }

    // ------------------------------------------------------------ 도우미

    static boolean ok(Entity e) {
        return e != null && !e.isRemoved();
    }

    static Vec3 dirTo(Vec3 a, Vec3 b) {
        double dx = b.x - a.x;
        double dz = b.z - a.z;
        double L = Math.hypot(dx, dz);
        return L < 1e-6 ? new Vec3(0, 0, 1) : new Vec3(dx / L, 0, dz / L);
    }

    static double angOf(Vec3 d) {
        return Math.atan2(d.z, d.x);
    }

    static Vec3 dirOf(double a) {
        return new Vec3(Math.cos(a), 0, Math.sin(a));
    }

    static double wrapPi(double a) {
        double w = ((a % TAU) + TAU) % TAU;
        return w > Math.PI ? w - TAU : w;
    }

    static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    static double turnToward(double cur, double want, double step) {
        double d = wrapPi(want - cur);
        return Math.abs(d) <= step ? want : cur + Math.signum(d) * step;
    }

    static double toward(double v, double to, double s) {
        return Math.abs(to - v) <= s ? to : v + Math.signum(to - v) * s;
    }

    static Vec3 ahead(Vec3 p, Vec3 dir, double d) {
        return new Vec3(p.x + dir.x * d, p.y, p.z + dir.z * d);
    }

    static Vec3 up(Vec3 v, double dy) {
        return new Vec3(v.x, v.y + dy, v.z);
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

    /** 가운데에서 keep 칸 안으로 */
    static Vec3 keepIn(Bosses.Unit u, double x, double z) {
        Vec3 c = u.center;
        double K = u.def.obj("drive").num("keep");
        double r = Math.hypot(x - c.x, z - c.z);
        if (r <= K) return new Vec3(x, c.y, z);
        return new Vec3(c.x + ((x - c.x) / r) * K, c.y, c.z + ((z - c.z) / r) * K);
    }

    /** 밀어내는 힘: 무대 가장자리 5칸 안에서는 바깥 성분을 뺌 (무대 밖 공허로 날아가지 않게) */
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

    /** 공격이 닿는 사람 (싸우는 사람 — 무대 위아래 4칸) */
    static List<ServerPlayer> targets(Bosses.Unit u) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : fighters(u)) if (Math.abs(p.getY() - u.center.y) < 4) out.add(p);
        return out;
    }

    static ServerPlayer nearest(Bosses.Unit u, List<ServerPlayer> list, double maxDist) {
        Vec3 b = feetOf(u);
        List<ServerPlayer> pool = new ArrayList<>();
        for (ServerPlayer p : list) if (hdist(p.position(), b) <= maxDist && Math.abs(p.getY() - u.center.y) < 4) pool.add(p);
        return meleeTarget(u, pool, b);
    }

    /** 몸 높이 (모델 키 — 배율 3.2 · 약 28칸) */
    static double heightOf(Bosses.Unit u) {
        return bossSize(u.def).height() * 1.22;
    }

    // ------------------------------------------------------------ 몸

    public static Vec3 feetOf(Bosses.Unit u) {
        Body b = mem(u).body;
        return new Vec3(b.x, u.center.y, b.z);
    }

    static void place(Bosses.Unit u) {
        Body b = mem(u).body;
        double[] k = {b.x, b.z, b.yaw};
        if (b.placed != null && java.util.Arrays.equals(b.placed, k) && ok(u.boss)) return;
        b.placed = k;
        u.api.pose(u, new Vec3(b.x, u.center.y, b.z), b.yaw);
    }

    /** 몸을 x, z 에 (keep 안으로), yaw 쪽을 보게. 시험 · 연출도 씀 */
    public static void setBody(Bosses.Unit u, double x, double z, double yaw) {
        Body b = mem(u).body;
        Vec3 at = keepIn(u, x, z);
        b.x = at.x;
        b.z = at.z;
        b.yaw = yaw;
        b.want = null;
        place(u);
    }

    static Double setProp(Bosses.Unit u, String id, double v, Double last) {
        double r = Js.round(v * 100) / 100;
        if (last != null && (r == last || (Math.abs(r - last) < 0.05 - 1e-9 && Math.abs(r) != 1 && r != 0))) return last;
        if (!ok(u.boss)) return last;
        u.boss.setProp(id, r);
        return r;
    }

    static void bodyTick(Bosses.Unit u) {
        M m = mem(u);
        Body b = m.body;
        b.gait = toward(b.gait, b.gaitTo, 0.1);
        b.gaitSent = setProp(u, "rpg:gait", clamp(b.gait, 0, 1), b.gaitSent);
        int phase = m.phase2 ? 1 : 0;
        if ((b.phaseSent == null || b.phaseSent != phase) && ok(u.boss)) {
            u.boss.setProp("rpg:phase", phase);
            b.phaseSent = phase;
        }
    }

    static void standTick(Bosses.Unit u) {
        Body b = mem(u).body;
        b.gaitTo = 0;
        if (b.want != null) b.yaw = turnToward(b.yaw, b.want, u.def.obj("drive").num("turn") * 1.5 * DEG);
        place(u);
    }

    /** 틀이 없을 때: 가장 가까운 사람 쪽을 보며 — 멀면 (far 칸 넘게) 떠서 다가옴 (glide 칸/틱), 가까우면 그 자리 */
    static void driveTick(Bosses.Unit u, long now, List<ServerPlayer> list) {
        M m = mem(u);
        Body b = m.body;
        Obj D = u.def.obj("drive");
        ServerPlayer t = nearest(u, list, 999);
        if (t == null) {
            b.gaitTo = 0;
            place(u);
            return;
        }
        Vec3 me = feetOf(u);
        Vec3 to = dirTo(me, t.position());
        double d = hdist(me, t.position());
        b.yaw = turnToward(b.yaw, angOf(to), D.num("turn") * DEG);
        if (d > D.num("far")) {
            double sp = D.num("glide");
            Vec3 at = keepIn(u, b.x + to.x * sp, b.z + to.z * sp);
            b.x = at.x;
            b.z = at.z;
            b.gaitTo = 1;
        } else b.gaitTo = 0;
        place(u);
    }

    // ------------------------------------------------------------ 멈칫 · 그림

    /** 멈칫: ticks 동안 패턴 없음 · 받는 피해 +bonus (분홍 "멈칫") · 비틀거리는 동작 */
    public static void stagger(Bosses.Unit u, int ticks, double bonus) {
        M m = mem(u);
        long now = Tasks.now();
        boolean was = m.staggerUntil > now;
        m.staggerUntil = Math.max(m.staggerUntil, now + ticks);
        m.bonus = Math.max(was ? m.bonus : 0, bonus);
        u.cast = null;
        if (ok(u.boss)) u.api.anim(u, "stagger", null, ATK, "0");
        Vec3 f = feetOf(u);
        nova(u.dim, f, 6.0, PINK, LIGHT, 0.6);
        u.dim.sendParticles(ParticleTypes.REVERSE_PORTAL, f.x, f.y + heightOf(u) * 0.5, f.z, 60, 2.0, heightOf(u) * 0.3, 2.0, 0.08);
        play(u.dim, "entity.illusioner.hurt", f, 0.6, 1.2);
        play(u.dim, "block.glass.break", f, 0.7, 1);
    }

    public static boolean staggered(Bosses.Unit u, long now) {
        M m = mem(u);
        return m != null && now < m.staggerUntil;
    }

    /** 손톱 · 결정이 땅을 친 자리 */
    static void impact(Bosses.Unit u, Vec3 at, double r) {
        nova(u.dim, at, r + 0.5, PINK, LIGHT, 0.5);
        RuneKit.glowCrack(u.dim, at, r * 0.9, VIOLET, PINK, Opt.of("life", 1.4, "fade", 0.5));
        SkillFx.fx(u.dim, "rpg:ground_crack", new Vec3(at.x, at.y + 0.05, at.z), Opt.of("dir", Vec3.ZERO, "spin", random() * 360, "size", r * 1.6, "life", 1.3, "color", DEEP,
                "alpha", 0.9));
        u.dim.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 0.3, at.z, 30, r * 0.35, 0.2, r * 0.35, 0.06);
    }

    /** 땅에 퍼지는 충격 고리: 반지름 R 의 0.3 배에서 R 까지 (RuneKit.novaRing — 시작 반지름 × (1 + grow)) */
    public static void nova(ServerLevel level, Vec3 at, double R, double[] glow, double[] core, double life) {
        RuneKit.novaRing(level, at, Math.max(0.2, R * 0.3), 2.33, glow, core, Opt.of("life", life));
    }

    static void rift(ServerLevel level, Vec3 at, double size, double life) {
        RuneKit.rfx2(level, "rift", at, Opt.of("dir", new Vec3(0, 1, 0), "size", size, "life", life, "grow", 0.5, "alpha", 0.95, "fade", 0.35), PINK, LIGHT);
    }

    /** 공허 손톱 궤적 (초승달 — spin 기울기 도) */
    static void slash(Bosses.Unit u, Vec3 at, Vec3 dir, double size, double spin, boolean flip) {
        SkillFx.arc(u.dim, at, dir, Opt.of("shape", "heavy", "flip", flip, "size", size, "life", 0.32, "speed", 0.0, "spin", spin, "color", VIOLET, "aura", PINK));
    }

    // ------------------------------------------------------------ 패턴: 갈고리 손

    public static boolean claw(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj d = u.def.obj("claw");
        ServerPlayer t = nearest(u, list, d.num("reach") + 4);
        if (t == null) return false;
        return clawAt(u, dirTo(feetOf(u), t.position()));
    }

    public static boolean clawAt(Bosses.Unit u, Vec3 dir) {
        Obj d = u.def.obj("claw");
        M m = mem(u);
        Vec3 apex = feetOf(u);
        double R = d.num("reach");
        double cone = d.num("cone");
        int h1 = (int) d.num("hit");
        int h2 = (int) d.num("hit2");
        if (LokiStory.hesitates(u, apex, dir, R, cone, 0)) return true;
        m.body.want = angOf(dir);
        fanMarks(u.dim, apex, dir, R, cone, h1, MARK);
        u.api.anim(u, "claw", null, ATK, "0");
        sound(u, snd(u, "swing"), up(apex, 10), 0.5, 0.7);
        play(u.dim, "entity.illusioner.prepare_mirror", apex, 0.6, 0.8);
        explain(u, "claw", "§d[보스] 갈고리 손: §f공허 손을 어깨 뒤로 치켜들면 앞 부채꼴을 X 자로 두 번 할큅니다");
        u.api.cast(u, "claw", (int) d.num("length"), step(h1, (x, n) -> {
            clawHit(x, apex, dir, R, cone, d.num("damage"), false);
            fanMarks(x.dim, apex, dir, R, cone, h2 - h1, MARK);
        }), step(h2, (x, n) -> clawHit(x, apex, dir, R, cone, d.num("damage"), true)));
        return true;
    }

    static void clawHit(Bosses.Unit u, Vec3 apex, Vec3 dir, double R, double cone, double damage, boolean second) {
        for (ServerPlayer p : targets(u)) {
            if (!inFan(p.position(), apex, dir, R, cone, 0.5)) continue;
            Vec3 away = dirTo(apex, p.position());
            double[] kk = knockIn(u, p, (dir.x + away.x) * 0.45, (dir.z + away.z) * 0.45);
            bossHit(u, p, damage, Opt.of("knock", knock(kk[0], kk[1], 0.35), "directional", true));
        }
        Vec3 mid = ahead(apex, dir, R * 0.5);
        slash(u, up(mid, 1.6), dir, R * 0.85, second ? -48 : 48, second);
        slash(u, up(mid, 1.2), dir, R * 0.6, second ? -40 : 40, !second);
        impact(u, ahead(apex, dir, R * 0.65), 2.4);
        sound(u, snd(u, "hit"), mid, 0.8, 1);
        play(u.dim, "entity.phantom.bite", mid, 0.6, 1);
    }

    // ------------------------------------------------------------ 패턴: 뱀의 혀

    public static boolean tongue(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj d = u.def.obj("tongue");
        ServerPlayer t = nearest(u, list, d.num("reach") + 6);
        if (t == null) return false;
        return tongueAt(u, dirTo(feetOf(u), t.position()));
    }

    public static boolean tongueAt(Bosses.Unit u, Vec3 dir) {
        Obj d = u.def.obj("tongue");
        M m = mem(u);
        Vec3 from = ahead(feetOf(u), dir, 2.0);
        double L = d.num("reach");
        double w = d.num("width");
        Vec3 to = ahead(from, dir, L);
        int h = (int) d.num("hit");
        if (LokiStory.hesitates(u, from, dir, L, 0, w)) return true;
        m.body.want = angOf(dir);
        lineMarks(u.dim, from, to, w, h, MARK);
        u.api.anim(u, "tongue", null, ATK, "0");
        play(u.dim, "entity.ravager.stunned", from, 1.4, 0.6);
        play(u.dim, "entity.cat.hiss", from, 0.7, 1);
        explain(u, "tongue", "§d[보스] 뱀의 혀: §f지팡이의 뱀이 입을 벌리면 앞 줄을 내리꽂듯 물고, 그 줄에 독 웅덩이가 남습니다");
        u.api.cast(u, "tongue", (int) d.num("length"), step(h, (x, n) -> {
            for (ServerPlayer p : targets(x)) {
                if (!nearSegment(p.position(), from, to, w / 2 + 0.3)) continue;
                bossHit(x, p, d.num("damage"), Opt.of("noSource", true, "knock", knock(dir.x * 0.3, dir.z * 0.3, 0.3)));
            }
            Vec3 bite = ahead(from, dir, L * 0.85);
            impact(x, bite, 2.0);
            x.dim.sendParticles(ParticleTypes.WITCH, bite.x, bite.y + 0.6, bite.z, 40, 1.2, 0.4, 1.2, 0.05);
            play(x.dim, "entity.evoker_fangs.attack", bite, 0.7, 1);
            long now2 = Tasks.now();
            mem(x).pools.add(new Pool(from, to, w, now2 + (long) d.num("pool"), new long[] {now2 + 6}));
        }));
        return true;
    }

    static void poolTick(Bosses.Unit u, long now) {
        M m = mem(u);
        if (m.pools.isEmpty()) return;
        Obj d = u.def.obj("tongue");
        for (Pool pl : new ArrayList<>(m.pools)) {
            if (now >= pl.until()) {
                m.pools.remove(pl);
                continue;
            }
            if (now % 4 == 0) {
                double L = hdist(pl.from(), pl.to());
                Vec3 dir = dirTo(pl.from(), pl.to());
                for (double s = 0.8; s < L; s += 1.8) {
                    Vec3 q = ahead(pl.from(), dir, s);
                    SkillFx.fx(u.dim, "rpg:tele_fill", new Vec3(q.x, q.y + 0.07, q.z), Opt.of("dir", Vec3.ZERO, "size", pl.width() * 0.55, "life", 0.25, "color", VIOLET,
                            "alpha", 0.42, "grow", 1.0));
                }
                Vec3 mid = ahead(pl.from(), dir, L / 2);
                u.dim.sendParticles(ParticleTypes.WITCH, mid.x, mid.y + 0.3, mid.z, 6, L * 0.3, 0.1, 0.6, 0.01);
            }
            if (now >= pl.nextAt()[0]) {
                pl.nextAt()[0] = now + (long) d.num("poolTick");
                for (ServerPlayer p : targets(u)) {
                    if (nearSegment(p.position(), pl.from(), pl.to(), pl.width() / 2)) bossHit(u, p, d.num("poolDamage"), Opt.of("noSource", true));
                }
            }
        }
    }

    // ------------------------------------------------------------ 패턴: 갈라지는 무대

    public static boolean stage(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj d = u.def.obj("stage");
        if (targets(u).isEmpty()) return false;
        M m = mem(u);
        int h = (int) d.num("hit");
        int delay = (int) d.num("delay");
        int count = (int) d.num("count");
        double r = d.num("radius");
        u.api.anim(u, "stage", null, ATK, "0");
        play(u.dim, "block.respawn_anchor.charge", feetOf(u), 0.7, 0.8);
        explain(u, "stage", "§d[보스] 갈라지는 무대: §f손톱을 무대에 꽂으면 가장 먼 사람들에게 금이 달려가 그 자리에서 결정이 솟습니다 — 서 있던 자리에서 비키세요");
        u.api.cast(u, "stage", (int) d.num("length"), step(h, (x, n) -> {
            Vec3 f = feetOf(x);
            impact(x, ahead(f, dirOf(mem(x).body.yaw), 4), 3.0);
            sound(x, snd(x, "heavy"), f, 0.7, 1);
            List<ServerPlayer> pool = new ArrayList<>(targets(x));
            pool.sort((a, b) -> Double.compare(hdist(b.position(), f), hdist(a.position(), f)));
            List<Vec3> spots = new ArrayList<>();
            for (int i = 0; i < Math.min(count, pool.size()); i++) spots.add(new Vec3(pool.get(i).getX(), x.center.y, pool.get(i).getZ()));
            for (Vec3 s : spots) {
                lineMarks(x.dim, f, s, 0.8, delay, VIOLET);
                disc(x.dim, s, r, delay, MARK);
                BossMore.boldRing(x.dim, s, r, delay, MARK, 0.95);
            }
            x.api.cast(x, "stage_erupt", delay + 4, step(delay, (y, n2) -> {
                for (Vec3 s : spots) {
                    for (ServerPlayer p : targets(y)) {
                        if (hdist(p.position(), s) <= r + 0.3) bossHit(y, p, d.num("damage"), Opt.of("noSource", true, "knock", knock(0, 0, 0.7)));
                    }
                    rift(y.dim, up(s, 1.4), 1.8, 0.8);
                    nova(y.dim, s, r + 0.6, PINK, LIGHT, 0.45);
                    y.dim.sendParticles(ParticleTypes.END_ROD, s.x, s.y + 1.2, s.z, 24, 0.6, 1.4, 0.6, 0.06);
                    play(y.dim, "block.amethyst_cluster.break", s, 0.7, 1);
                }
            }));
        }));
        return true;
    }

    // ------------------------------------------------------------ 패턴: 거짓 예언

    public static boolean prophecy(Bosses.Unit u, long now, List<ServerPlayer> list) {
        return prophecyAs(u, random() < 0.5);
    }

    /** laugh = 웃음 (원 밖이 터짐) · 아니면 쉿 (원 안이 터짐) */
    public static boolean prophecyAs(Bosses.Unit u, boolean laugh) {
        Obj d = u.def.obj("prophecy");
        double R = d.num("radius");
        int rev = (int) d.num("reveal");
        int h = (int) d.num("hit");
        Vec3 c = feetOf(u);
        double edge = arenaRadius(u) - 0.5;
        u.api.anim(u, laugh ? "laugh" : "hush", null, ATK, "0");
        BossMore.boldRing(u.dim, c, R, rev, VIOLET, 0.9);
        play(u.dim, "block.bell.resonate", c, 0.8, 1);
        explain(u, "prophecy", "§d[보스] 거짓 예언: §f지팡이를 높이 들고 예언한 뒤 — 입을 크게 벌려 웃으면 원 밖, 검지를 입술에 대면 원 안이 터집니다");
        u.api.cast(u, "prophecy", (int) d.num("length"), step(rev, (x, n) -> {
            int life = h - rev;
            if (laugh) {
                BossMore.bandFill(x.dim, c, R, edge, life, MARK, 0.42);
                BossMore.boldRing(x.dim, c, R, life, GOLD, 1.0);
                sound(x, snd(x, "laugh"), c, 0.7, 1.5);
            } else {
                SkillFx.fx(x.dim, "rpg:tele_fill", up(c, 0.07), Opt.of("dir", Vec3.ZERO, "size", R, "life", life / 20.0, "color", MARK, "alpha", 0.45, "grow", 1.0));
                BossMore.boldRing(x.dim, c, R, life, GOLD, 1.0);
                sound(x, snd(x, "hush"), c, 0.9, 1.5);
            }
        }), step(h, (x, n) -> {
            for (ServerPlayer p : targets(x)) {
                boolean in = hdist(p.position(), c) <= R;
                if (laugh != in) bossHit(x, p, d.num("damage"), Opt.of("noSource", true, "knock", knock(0, 0, 0.5)));
            }
            if (laugh) {
                for (int i = 0; i < 16; i++) {
                    double a = TAU * i / 16;
                    Vec3 q = new Vec3(c.x + Math.cos(a) * (R + 4), c.y, c.z + Math.sin(a) * (R + 4));
                    rift(x.dim, up(q, 1.2), 1.4, 0.6);
                }
            } else {
                nova(x.dim, c, R, PINK, LIGHT, 0.6);
                x.dim.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y + 0.5, c.z, 120, R * 0.4, 0.3, R * 0.4, 0.1);
            }
            sound(x, snd(x, "heavy"), c, 0.6, 1.2);
        }));
        return true;
    }

    // ------------------------------------------------------------ 패턴: 가면 무도회

    public static boolean masque(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj d = u.def.obj("masque");
        M m = mem(u);
        if (m.masque != null || targets(u).isEmpty()) return false;
        int split = (int) d.num("split");
        u.api.anim(u, "masque", null, ATK, "0");
        play(u.dim, "entity.illusioner.prepare_mirror", feetOf(u), 0.8, 1.2);
        explain(u, "masque", "§d[보스] 가면 무도회: §f로키가 넷으로 나뉩니다 — 가짜는 좌우가 뒤집힌 거울 모습 (가면이 오른쪽 · 공허 팔이 왼쪽). 진짜를 치면 멈칫, 가짜를 치면 그 사람이 맞습니다");
        u.api.cast(u, "masque", (int) d.num("length"), step(split, (x, n) -> masqueSplit(x)));
        return true;
    }

    static void masqueSplit(Bosses.Unit u) {
        Obj d = u.def.obj("masque");
        M m = mem(u);
        long now = Tasks.now();
        Vec3 c = u.center;
        double ring = d.num("ring");
        double a0 = random() * TAU;
        int real = rnd(0, 3);
        Masque q = new Masque();
        q.until = now + (long) d.num("time");
        for (int i = 0; i < 4; i++) {
            double a = a0 + i * TAU / 4;
            Vec3 at = new Vec3(c.x + Math.cos(a) * ring, c.y, c.z + Math.sin(a) * ring);
            double yaw = angOf(dirTo(at, c));
            rift(u.dim, up(at, 3), 3.0, 0.8);
            u.dim.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 6, at.z, 60, 1.5, 5, 1.5, 0.1);
            if (i == real) {
                q.realAt = at;
                setBody(u, at.x, at.z, yaw);
                continue;
            }
            BedrockMob e;
            try {
                e = BossKit.spawn(u.dim, MIRROR, at, BossKit.yawOfAng(yaw));
            } catch (RuntimeException err) {
                e = null;
            }
            if (e == null) continue;
            e.setNameTag(u.boss != null && u.boss.getCustomName() != null ? u.boss.getCustomName().getString() : "로키");
            BossKit.teleport(e, at, at.add(dirOf(yaw)));
            u.api.addProp(u.enc, e);
            q.fakes.add(e);
        }
        // 레이드: 진짜를 보는 눈 (한 사람) · 이야기: 모두
        List<ServerPlayer> ts = targets(u);
        if (m.raid && !ts.isEmpty()) {
            ServerPlayer seer = ts.get(rnd(0, ts.size() - 1));
            q.seers = new HashSet<>(List.of(seer.getUUID()));
            seerMark(u, seer, (int) d.num("time"));
        }
        m.masque = q;
        play(u.dim, snd(u, "vanish"), c, 0.8, 1.2);
    }

    /** 진짜를 보는 눈: 그 사람 머리 위에 분홍 눈 (모두에게 보임 — 누가 보는지 알게) */
    static void seerMark(Bosses.Unit u, ServerPlayer seer, int ticks) {
        UUID id = seer.getUUID();
        // 2026-12-27 머리 위 큰 눈 (◉ — 모두에게 보임: 누가 보는지 알게) · 보는 사람에게만 진짜 쪽 분홍 빛줄기 (masqueTick · LokiFaces)
        Display.TextDisplay eye = LokiActs.label(u.dim, seer.position().add(0, 3.0, 0), "§d§l◉", 3.6, ticks + 10);
        for (int t = 0; t < ticks; t += 2) {
            Tasks.later(t, () -> {
                ServerPlayer p = u.dim.getServer().getPlayerList().getPlayer(id);
                if (p == null || p.isRemoved()) return;
                FxDisplays.glide(eye, p.position().add(0, 3.0, 0), 1);
                u.dim.sendParticles(PINK_DUST, p.getX(), p.getY() + 2.6, p.getZ(), 2, 0.18, 0.05, 0.18, 0);
            });
        }
        BossKit.hintFace(seer, "§d§l진짜를 보는 눈 §f— 진짜의 발밑에 갈고리 그림자", Opt.of("dist", 2.4, "up", 0.45));
        SkillFx.playFor(seer, "block.amethyst_block.chime", 1.4, 1);
    }

    static void masqueTick(Bosses.Unit u, long now) {
        M m = mem(u);
        Masque q = m.masque;
        if (q == null) return;
        // 진짜의 그림자 (보는 사람에게만 — 이야기는 모두) · 가짜는 어두운 둥근 그림자
        if (now % 3 == 0 && q.realAt != null) {
            for (ServerPlayer p : BossKit.audience(u)) {
                boolean sees = q.seers == null || q.seers.contains(p.getUUID());
                Vec3 at = feetOf(u);
                if (sees && q.seers != null) LokiActs.dustLineFor(p, p.getEyePosition().add(0, -0.4, 0), up(at, 6), PINK_DUST, 1.3);
                if (sees) {
                    for (int i = 0; i < 4; i++) {
                        double s = (i - 1.5) * 1.0;
                        Vec3 dir = dirOf(m.body.yaw);
                        Vec3 side = new Vec3(-dir.z, 0, dir.x);
                        for (int j = 1; j <= 5; j++) {
                            Vec3 qq = ahead(at, dir, 0.8 + j * 0.7).add(side.scale(s + j * j * 0.04 * Math.signum(s)));
                            u.dim.sendParticles(p, PINK_DUST, true, false, qq.x, at.y + 0.08, qq.z, 1, 0, 0, 0, 0);
                        }
                    }
                }
            }
        }
        if (now >= q.until) {
            masqueEnd(u, false);
        }
    }

    /** 가면 무도회 끝 (found = 진짜를 찾음): 가짜를 거둠 · 못 찾았으면 넷이 함께 구슬 */
    static void masqueEnd(Bosses.Unit u, boolean found) {
        M m = mem(u);
        Masque q = m.masque;
        if (q == null) return;
        m.masque = null;
        Obj d = u.def.obj("masque");
        List<Vec3> shooters = new ArrayList<>();
        shooters.add(feetOf(u));
        for (BedrockMob e : q.fakes) {
            if (ok(e)) {
                shooters.add(e.position());
                Vec3 at = e.position();
                u.dim.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 8, at.z, 40, 1.5, 5, 1.5, 0.02);
                e.playAnimation(MIRROR_ANIM + "laugh", ATK, "0");
            }
        }
        if (found) {
            for (BedrockMob e : q.fakes) dropMirror(u, e);
            stagger(u, (int) d.num("stagger"), d.num("bonus"));
            play(u.dim, snd(u, "mask"), feetOf(u), 0.8, 1);
            return;
        }
        // 못 찾음: 넷이 구슬 (사람마다 발밑 원 — orbWindup 틱 뒤)
        u.api.anim(u, "orb", null, ATK, "0");
        sound(u, snd(u, "laugh"), feetOf(u), 0.6, 1.4);
        int wu = (int) d.num("orbWindup");
        double r = d.num("orbRadius");
        List<Vec3> spots = new ArrayList<>();
        for (ServerPlayer p : targets(u)) spots.add(new Vec3(p.getX(), u.center.y, p.getZ()));
        for (Vec3 s : spots) {
            disc(u.dim, s, r, wu, MARK);
            for (Vec3 from : shooters) lineMarks(u.dim, from, s, 0.4, wu, VIOLET);
        }
        u.api.cast(u, "masque_orbs", wu + 6, step(wu, (x, n) -> {
            for (Vec3 s : spots) {
                for (ServerPlayer p : targets(x)) if (hdist(p.position(), s) <= r + 0.3) bossHit(x, p, d.num("orbs"), Opt.of("noSource", true));
                nova(x.dim, s, r, PINK, LIGHT, 0.45);
                x.dim.sendParticles(ParticleTypes.WITCH, s.x, s.y + 0.6, s.z, 20, r * 0.4, 0.3, r * 0.4, 0.05);
            }
            play(x.dim, "entity.generic.explode", x.center, 0.9, 0.8);
            for (BedrockMob e : q.fakes) dropMirror(x, e);
        }));
    }

    static void dropMirror(Bosses.Unit u, BedrockMob e) {
        if (e == null) return;
        u.api.dropProp(u.enc, e);
        if (!e.isRemoved()) e.discard();
    }

    // ------------------------------------------------------------ 패턴: 탈바꿈 — 큰 뱀 (2페이즈)

    public static boolean serpent(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj d = u.def.obj("serpent");
        ServerPlayer t = nearest(u, list, d.num("reach") + 6);
        if (t == null) return false;
        return serpentAt(u, dirTo(feetOf(u), t.position()));
    }

    public static boolean serpentAt(Bosses.Unit u, Vec3 dir) {
        Obj d = u.def.obj("serpent");
        M m = mem(u);
        Vec3 from = ahead(feetOf(u), dir, 2.0);
        double L = d.num("reach");
        double w = d.num("width");
        Vec3 to = ahead(from, dir, L);
        int h = (int) d.num("hit");
        int pullAt = (int) d.num("pullAt");
        if (LokiStory.hesitates(u, from, dir, L, 0, w)) return true;
        m.body.want = angOf(dir);
        lineMarks(u.dim, from, to, w, h, MARK);
        u.api.anim(u, "serpent", null, ATK, "0");
        sound(u, snd(u, "snake"), from, 1.3, 0.7);
        explain(u, "serpent", "§d[보스] 탈바꿈 — 큰 뱀: §f오른팔이 뱀 머리로 바뀌면 앞 긴 줄을 물고 끌어옵니다");
        Set<UUID> bitten = new HashSet<>();
        u.api.cast(u, "serpent", (int) d.num("length"), step(h, (x, n) -> {
            for (ServerPlayer p : targets(x)) {
                if (!nearSegment(p.position(), from, to, w / 2 + 0.3)) continue;
                if (bossHit(x, p, d.num("damage"), Opt.of("noSource", true))) bitten.add(p.getUUID());
            }
            Vec3 bite = ahead(from, dir, L * 0.9);
            impact(x, bite, 2.4);
            play(x.dim, "entity.evoker_fangs.attack", bite, 0.6, 1);
        }), step(pullAt, (x, n) -> {
            Vec3 f = feetOf(x);
            for (ServerPlayer p : targets(x)) {
                if (!bitten.contains(p.getUUID())) continue;
                Vec3 back = dirTo(p.position(), f);
                double k = Math.min(d.num("pull"), Math.max(0, hdist(p.position(), f) - 4)) * 0.16;
                mmorpg.fabric.skill.Kit.knockback(p, back.x * k, back.z * k, 0.35);
            }
        }));
        return true;
    }

    // ------------------------------------------------------------ 패턴: 틈을 여는 헬 (2페이즈)

    public static boolean helgate(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj d = u.def.obj("helgate");
        M m = mem(u);
        if (targets(u).isEmpty() || (m.illusion != null && m.illusion.alive())) return false;
        int summon = (int) d.num("summon");
        int count = (int) d.num("count");
        int wu = (int) d.num("windup");
        int gap = (int) d.num("gap");
        u.api.anim(u, "summon", null, ATK, "0");
        play(u.dim, "block.end_portal_frame.fill", feetOf(u), 0.6, 1);
        explain(u, "helgate", "§d[보스] 틈을 여는 헬: §f로키가 틈에서 헬의 환영을 꺼냅니다 — 환영은 망자의 손을 빠르게 (사람마다 발밑 원 · 세 번)");
        int total = summon + count * gap + wu + 30;
        u.api.cast(u, "helgate", summon + 8, step(summon, (x, n) -> {
            Vec3 c = x.center;
            Vec3 f = feetOf(x);
            Vec3 back = dirTo(f, c);
            Vec3 at = keepIn(x, c.x + back.x * 12, c.z + back.z * 12);
            at = new Vec3(at.x, c.y, at.z);
            rift(x.dim, up(at, 2.5), 3.0, 1.0);
            RuneMob ill = HelActors.hel(x.dim, true, at, dirTo(at, c), total + 20);
            mem(x).illusion = ill;
            HelActors.hold(ill, "hands");
            for (int t = 0; t < total; t += 6) {
                Tasks.later(t, () -> {
                    if (ill != null && ill.alive()) HelActors.phantomAura(x.dim, ill.pos(), ill.forward());
                });
            }
            for (int i = 0; i < count; i++) {
                int at0 = i * gap;
                Tasks.later(at0, () -> handsRound(x, wu, d));
            }
            Tasks.later(count * gap + wu + 20, () -> {
                if (ill != null && ill.alive()) HelActors.dissolve(x.dim, ill, ill.pos(), 10);
                if (mem(x) != null) mem(x).illusion = null;
            });
        }));
        return true;
    }

    /** 망자의 손 한 번: 사람마다 발밑 원 (windup 틱) → 손이 솟아 붙잡음 */
    static void handsRound(Bosses.Unit u, int wu, Obj d) {
        if (!u.alive || mem(u) == null || mem(u).ending) return;
        double r = d.num("radius");
        List<Vec3> spots = new ArrayList<>();
        for (ServerPlayer p : targets(u)) spots.add(new Vec3(p.getX(), u.center.y, p.getZ()));
        for (Vec3 s : spots) {
            disc(u.dim, s, r, wu, HelActors.SOUL);
            BossMore.boldRing(u.dim, s, r, wu, HelActors.PALE, 0.9);
        }
        play(u.dim, "entity.evoker.prepare_summon", u.center, 1.2, 0.8);
        Tasks.later(wu, () -> {
            if (!u.alive || mem(u) == null || mem(u).ending) return;
            for (Vec3 s : spots) {
                for (ServerPlayer p : targets(u)) {
                    if (hdist(p.position(), s) <= r + 0.3) {
                        bossHit(u, p, d.num("damage"), Opt.of("noSource", true));
                        p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 2, false, false));
                    }
                }
                RuneMob h = HelActors.hand(u.dim, s, dirTo(s, u.center), 0.9, 50);
                if (h != null) {
                    Tasks.later(6, () -> HelActors.handAnim(h, "grab"));
                    Tasks.later(14, () -> HelActors.handAnim(h, "hold"));
                    Tasks.later(30, () -> HelActors.sink(u.dim, h, 14));
                }
                u.dim.sendParticles(ParticleTypes.SCULK_SOUL, s.x, s.y + 0.6, s.z, 12, r * 0.3, 0.3, r * 0.3, 0.02);
            }
            play(u.dim, "entity.evoker_fangs.attack", u.center, 0.8, 1);
        });
    }

    // ------------------------------------------------------------ 패턴: 아는 얼굴들 (레이드 25% · 한 번)

    public static boolean faces(Bosses.Unit u, long now) {
        Obj d = u.def.objOrNull("faces");
        M m = mem(u);
        if (d == null || m.faces != null) return false;
        m.facesDone = true;
        u.cast = null;
        u.immune = true;
        m.vanished = true;
        u.api.anim(u, "vanish", null, ATK, "0");
        play(u.dim, snd(u, "vanish"), feetOf(u), 0.6, 1.2);
        List<ServerPlayer> ts = targets(u);
        java.util.Collection<UUID> seers = null;
        if (m.raid && !ts.isEmpty()) {
            ServerPlayer seer = ts.get(rnd(0, ts.size() - 1));
            seers = List.of(seer.getUUID());
            seerMark(u, seer, (int) d.num("time") + 20);
        }
        java.util.Collection<UUID> sees = seers;
        explain(u, "faces", "§d[보스] 아는 얼굴들: §f하랄 · 시그리드 · 하늬 · 헬의 모습 넷이 걸어옵니다 — 발밑 그림자가 갈고리 손인 하나가 진짜");
        Tasks.later(26, () -> {
            if (!u.alive || mem(u) != m) return;
            if (ok(u.boss)) u.boss.setInvisible(true);
            m.faces = LokiFaces.start(u.dim, u.center, d.num("ring"), (int) d.num("time"), sees, u.enc);
        });
        return true;
    }

    static void facesTick(Bosses.Unit u, long now) {
        M m = mem(u);
        if (m.faces == null) return;
        if (!LokiFaces.tick(m.faces, now)) facesEnd(u, null);
    }

    /** 아는 얼굴들 끝: real = 진짜 얼굴 (찾음 — 그 자리에서 나타나 멈칫) · null = 놓침 (모두 맞음 · 가운데에서 나타남) */
    static void facesEnd(Bosses.Unit u, LokiFaces.Face real) {
        M m = mem(u);
        LokiFaces.Run r = m.faces;
        if (r == null) return;
        Obj d = u.def.obj("faces");
        LokiFaces.close(r, real != null);
        m.faces = null;
        m.vanished = false;
        u.immune = false;
        Vec3 at = real != null ? real.pos : u.center;
        setBody(u, at.x, at.z, angOf(dirTo(at, u.center)));
        if (ok(u.boss)) u.boss.setInvisible(false);
        u.api.anim(u, "appear", null, ATK, "0");
        rift(u.dim, up(at, 3), 3.0, 0.8);
        if (real != null) {
            Tasks.later(20, () -> {
                if (u.alive && mem(u) == m) stagger(u, (int) d.num("stagger"), d.num("bonus"));
            });
            return;
        }
        for (ServerPlayer p : targets(u)) bossHit(u, p, d.num("fail"), Opt.of("noSource", true, "knock", knock(0, 0, 0.6)));
        sound(u, snd(u, "laugh"), at, 0.6, 1.5);
        nova(u.dim, u.center, arenaRadius(u), PINK, LIGHT, 0.8);
    }

    // ------------------------------------------------------------ 협동: 무대 조명

    public static boolean spot(Bosses.Unit u, long now) {
        Obj S = coop(u, "spot");
        M m = mem(u);
        if (S == null || m.spot != null) return false;
        List<ServerPlayer> alive = targets(u);
        int n = Math.max(1, alive.size());
        int time = (int) S.num("time");
        double ring = arenaRadius(u) * S.num("ring");
        // 3페이즈 (불타는 무대): 원이 불 밖에 놓이지 않게
        ring = Math.min(ring, LokiActs.safeRadius(u) - S.num("radius") - 1.5);
        double a0 = random() * TAU;
        Spot sp = new Spot();
        sp.until = now + time;
        for (int i = 0; i < n; i++) {
            double a = a0 + TAU * i / n;
            sp.circles.add(new Vec3(u.center.x + Math.cos(a) * ring, u.center.y, u.center.z + Math.sin(a) * ring));
        }
        m.spot = sp;
        u.api.anim(u, "laugh", null, ATK, "0");
        sound(u, snd(u, "dark"), u.center, 0.6, 1.5);
        // 2026-12-27 어둠 효과 (DARKNESS) 는 뺌 — CI 51975211486 영상에서 화면 전체가 4초 동안 까맣게 되어 조명 원이 보이지 않았음.
        // 대신 무대 위에 먹빛 연기가 깔리고 조명 원만 밝게 (아래 spotTick)
        u.dim.sendParticles(ParticleTypes.SQUID_INK, u.center.x, u.center.y + 1.2, u.center.z, 160, arenaRadius(u) * 0.45, 0.6, arenaRadius(u) * 0.45, 0.02);
        // 조명 등 (원 위 높이 lamp — 빛나는 블록 표시) · 2026-12-27 빛 원뿔 (흰 유리 넷을 아래로 넓게 — 멀리서도 원이 어디인지) · 원 위 자리 표시
        double lampH = S.numOr("lamp", 14);
        double cr = S.num("radius");
        net.minecraft.world.level.block.state.BlockState housing = mmorpg.fabric.quest.Theater.state("black_concrete", Blocks.BLACKSTONE);
        net.minecraft.world.level.block.state.BlockState lens = mmorpg.fabric.quest.Theater.state("pearlescent_froglight", Blocks.SHROOMLIGHT);
        int life = time + 30;
        for (Vec3 c : sp.circles) {
            // 2026-12-27 3판 2: 무대 조명 등 (검은 갓 · 아래로 빛나는 렌즈 · 위로 매단 사슬) — 앞 판의 등 하나는 멀리서 병마개처럼 보였음
            java.util.List<Display.BlockDisplay> ds = new ArrayList<>();
            ds.add(FxDisplays.block(u.dim, up(c, lampH), housing, FxDisplays.of(new Vec3(-1.3, 0.2, -1.3), new org.joml.Quaternionf(), 2.6, 1.7, 2.6), life, FxDisplays.light(4, 4)));
            ds.add(FxDisplays.block(u.dim, up(c, lampH), lens, FxDisplays.of(new Vec3(-1.15, 0.0, -1.15), new org.joml.Quaternionf(), 2.3, 0.25, 2.3), life, FxDisplays.light(15, 15)));
            ds.add(FxDisplays.block(u.dim, up(c, lampH + 1.9), Blocks.IRON_CHAIN.defaultBlockState(), FxDisplays.of(new Vec3(-0.5, 0, -0.5), new org.joml.Quaternionf(), 1, 12, 1), life,
                    FxDisplays.light(8, 8)));
            // 빛 원뿔: 렌즈 가장자리에서 원 둘레로 내려오는 빛살 열여섯 (가는 흰 막대 — 유리 층을 쌓으면 테두리 때문에 유리 탑처럼 보였음 · CI 52031896872)
            net.minecraft.world.level.block.state.BlockState ray = mmorpg.fabric.quest.Theater.state("white_concrete", Blocks.QUARTZ_BLOCK);
            int rays = 16;
            double t = 0.11;
            for (int i = 0; i < rays; i++) {
                double a = TAU * i / rays;
                Vec3 top = new Vec3(Math.cos(a) * 1.05, lampH, Math.sin(a) * 1.05);
                Vec3 bot = new Vec3(Math.cos(a) * (cr - 0.1), 0.05, Math.sin(a) * (cr - 0.1));
                Vec3 v = bot.subtract(top);
                double L = v.length();
                org.joml.Quaternionf q = new org.joml.Quaternionf().rotationTo(0F, 1F, 0F, (float) (v.x / L), (float) (v.y / L), (float) (v.z / L));
                org.joml.Vector3f corner = new org.joml.Vector3f((float) (t / 2), 0F, (float) (t / 2));
                q.transform(corner);
                ds.add(FxDisplays.block(u.dim, c, ray, FxDisplays.of(new Vec3(top.x - corner.x(), top.y - corner.y(), top.z - corner.z()), q, t, L, t), life,
                        FxDisplays.light(15, 15)));
            }
            for (Display.BlockDisplay d : ds) if (d != null) sp.lamps.add(d);
            Display.TextDisplay mark = LokiActs.label(u.dim, up(c, 4.6), "§6§l○", 4.5, time + 30);
            if (mark != null) sp.marks.add(mark);
        }
        explain(u, "spot", "§6[레이드] 무대 조명: §f무대가 어두워지고 조명 원이 사람 수만큼 켜집니다 — 한 원에 한 명씩. 빈 원이 있으면 모두 크게 맞고, 한 원에 둘이 서면 과부하");
        return true;
    }

    static void spotTick(Bosses.Unit u, long now) {
        M m = mem(u);
        Spot sp = m.spot;
        if (sp == null) return;
        Obj S = coop(u, "spot");
        double r = S.num("radius");
        long left = sp.until - now;
        if (now % 4 == 0) {
            List<ServerPlayer> ts0 = targets(u);
            for (int i = 0; i < sp.circles.size(); i++) {
                Vec3 c = sp.circles.get(i);
                int in = 0;
                for (ServerPlayer p : ts0) if (hdist(p.position(), c) <= r + 0.25) in++;
                // 자리 표시: 빈 원 금빛 ○ · 한 명 흰 ● · 둘 이상 붉은 ✖ (바닥 판도 같은 색)
                double[] col = in == 0 ? GOLD : in == 1 ? WHITE : RED;
                SkillFx.fx(u.dim, "rpg:tele_fill", up(c, 0.07), Opt.of("dir", Vec3.ZERO, "size", r, "life", 0.25, "color", col, "alpha", in == 1 ? 0.75 : 0.55, "grow", 1.0));
                BossMore.boldRing(u.dim, c, r, 5, col, 1.0);
                if (i < sp.marks.size()) FxDisplays.retext(sp.marks.get(i), net.minecraft.network.chat.Component.literal(in == 0 ? "§6§l○" : in == 1 ? "§f§l●" : "§c§l✖"));
                for (double y = 0.5; y < S.numOr("lamp", 14); y += 1.5) u.dim.sendParticles(ParticleTypes.END_ROD, c.x, c.y + y, c.z, 1, r * 0.25, 0.3, r * 0.25, 0.0);
            }
        }
        if (left > 0 && left <= 100 && left % 20 == 0) {
            title(u, "§6§l" + (left / 20), "");
            play(u.dim, snd(u, "tick"), u.center, 0.6, 1.2);
        }
        if (left > 0) return;
        m.spot = null;
        for (Display.BlockDisplay d : sp.lamps) FxDisplays.remove(d);
        for (Display.TextDisplay d : sp.marks) FxDisplays.remove(d);
        List<ServerPlayer> ts = targets(u);
        int empty = 0;
        Set<UUID> over = new HashSet<>();
        for (Vec3 c : sp.circles) {
            List<ServerPlayer> in = new ArrayList<>();
            for (ServerPlayer p : ts) if (hdist(p.position(), c) <= r + 0.25) in.add(p);
            if (in.isEmpty()) empty++;
            if (in.size() >= 2) for (ServerPlayer p : in) over.add(p.getUUID());
            nova(u.dim, c, r + 0.4, GOLD, LIGHT, 0.4);
        }
        for (ServerPlayer p : ts) {
            if (over.contains(p.getUUID())) {
                bossHit(u, p, S.num("over"), Opt.of("noSource", true));
                p.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 20, 0.4, 0.6, 0.4, 0.2);
            }
        }
        if (empty > 0) {
            // 암전: 모두 맞음 · 로키 회복
            for (ServerPlayer p : ts) bossHit(u, p, S.num("fail"), Opt.of("noSource", true));
            heal(u, S.num("heal"));
            sound(u, snd(u, "laugh"), u.center, 0.5, 1.6);
            u.dim.sendParticles(ParticleTypes.SQUID_INK, u.center.x, u.center.y + 2, u.center.z, 200, 10, 2, 10, 0.05);
            return;
        }
        if (!over.isEmpty()) return;
        // 성공: 조명이 로키를 비춤 — 멈칫
        Vec3 f = feetOf(u);
        sound(u, snd(u, "light"), f, 0.9, 1.4);
        for (double y = 0; y < heightOf(u); y += 1.0) u.dim.sendParticles(ParticleTypes.END_ROD, f.x, f.y + y, f.z, 4, 1.2, 0.3, 1.2, 0.02);
        stagger(u, (int) S.num("stagger"), S.num("bonus"));
    }

    static void heal(Bosses.Unit u, double frac) {
        if (!ok(u.boss) || !(frac > 0)) return;
        float max = u.boss.getMaxHealth();
        u.boss.setHealth((float) Math.min(max, u.boss.getHealth() + max * frac));
        Vec3 f = feetOf(u);
        u.dim.sendParticles(ParticleTypes.HEART, f.x, f.y + heightOf(u) * 0.6, f.z, 12, 2, 2, 2, 0.05);
    }

    static Obj coop(Bosses.Unit u, String id) {
        Obj c = u.def.objOrNull("coop");
        return c == null ? null : c.objOrNull(id);
    }

    // ------------------------------------------------------------ 협동: 짝 가면 (2페이즈)

    public static boolean masks(Bosses.Unit u, long now) {
        Obj K = coop(u, "masks");
        M m = mem(u);
        List<ServerPlayer> ts = targets(u);
        if (K == null || m.masks != null || ts.size() < LokiActs.minPlayers()) return false;
        List<ServerPlayer> order = new ArrayList<>(ts);
        Collections.shuffle(order);
        Masks mk = new Masks();
        mk.until = now + (long) K.num("time");
        for (int i = 0; i < order.size(); i++) {
            int col = i < (order.size() / 2) * 2 ? (i / 2) % 2 : 2;
            mk.color.put(order.get(i).getUUID(), col);
        }
        // 2026-12-27 머리 위 큰 가면 표시 (◆ 붉은 · 푸른 · 흰) — 사람을 따라다님
        for (Map.Entry<UUID, Integer> e : mk.color.entrySet()) {
            ServerPlayer p = u.dim.getServer().getPlayerList().getPlayer(e.getKey());
            if (p == null) continue;
            String glyph = e.getValue() == 0 ? "§c§l◆" : e.getValue() == 1 ? "§9§l◆" : "§f§l◆";
            Display.TextDisplay tag = LokiActs.label(u.dim, p.position().add(0, 3.0, 0), glyph, 4.6, (int) K.num("time") + 20);
            if (tag != null) mk.tags.put(e.getKey(), tag);
        }
        m.masks = mk;
        u.api.anim(u, "masque", null, ATK, "0");
        play(u.dim, "entity.illusioner.cast_spell", u.center, 1.0, 1.2);
        explain(u, "masks", "§6[레이드] 짝 가면: §f머리 위 가면 색이 같은 사람끼리 붙어 서세요 (3칸 안). 흰 가면은 모두에게서 떨어지세요 (6칸 밖)");
        return true;
    }

    static void masksTick(Bosses.Unit u, long now) {
        M m = mem(u);
        Masks mk = m.masks;
        if (mk == null) return;
        Obj K = coop(u, "masks");
        Map<UUID, ServerPlayer> who = new HashMap<>();
        for (ServerPlayer p : targets(u)) who.put(p.getUUID(), p);
        for (Map.Entry<UUID, Display.TextDisplay> e : mk.tags.entrySet()) {
            ServerPlayer p = who.get(e.getKey());
            if (p != null) FxDisplays.glide(e.getValue(), p.position().add(0, 2.9, 0), 1);
        }
        if (now % 3 == 0) {
            for (Map.Entry<UUID, Integer> e : mk.color.entrySet()) {
                ServerPlayer p = who.get(e.getKey());
                if (p == null) continue;
                DustParticleOptions dust = e.getValue() == 0 ? MASK_RED : e.getValue() == 1 ? MASK_BLUE : MASK_WHITE;
                // 발밑 색 고리 · 머리 위 색 기둥
                LokiActs.dustRing(u.dim, p.position(), 1.3, 0.12, dust, 14, now * 0.2);
                for (double y = 2.2; y < 4.4; y += 0.45) u.dim.sendParticles(dust, p.getX(), p.getY() + y, p.getZ(), 1, 0, 0, 0, 0);
                if (e.getValue() == 2) {
                    // 흰 가면: 둘레 far 칸 고리 (아무도 들어오면 안 되는 곳)
                    LokiActs.dustRing(u.dim, p.position(), K.num("far"), 0.15, MASK_WHITE, 40, now * 0.05);
                    continue;
                }
                // 짝 줄 (같은 색끼리 — 가슴 높이)
                for (Map.Entry<UUID, Integer> f : mk.color.entrySet()) {
                    if (!f.getValue().equals(e.getValue()) || f.getKey().compareTo(e.getKey()) <= 0) continue;
                    ServerPlayer q = who.get(f.getKey());
                    if (q != null) LokiActs.dustLine(u.dim, p.position().add(0, 1.3, 0), q.position().add(0, 1.3, 0), dust, 0.7);
                }
            }
        }
        long left = mk.until - now;
        if (left > 0 && left <= 100 && left % 20 == 0) title(u, "§d§l" + (left / 20), "");
        if (left > 0) return;
        m.masks = null;
        for (Display.TextDisplay d : mk.tags.values()) FxDisplays.remove(d);
        double near = K.num("near");
        double far = K.num("far");
        Set<UUID> hit = new HashSet<>();
        for (Map.Entry<UUID, Integer> e : mk.color.entrySet()) {
            ServerPlayer p = who.get(e.getKey());
            if (p == null) continue;
            if (e.getValue() == 2) {
                for (ServerPlayer o : who.values()) {
                    if (o == p || hdist(o.position(), p.position()) > far) continue;
                    hit.add(p.getUUID());
                    hit.add(o.getUUID());
                }
                continue;
            }
            ServerPlayer mate = null;
            for (Map.Entry<UUID, Integer> f : mk.color.entrySet()) {
                if (!f.getKey().equals(e.getKey()) && f.getValue().equals(e.getValue())) mate = who.get(f.getKey());
            }
            if (mate != null && hdist(mate.position(), p.position()) > near) hit.add(p.getUUID());
        }
        for (UUID id : hit) {
            ServerPlayer p = who.get(id);
            if (p == null) continue;
            bossHit(u, p, K.num("damage"), Opt.of("noSource", true));
            p.level().sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 2.2, p.getZ(), 12, 0.3, 0.2, 0.3, 0.02);
        }
        for (ServerPlayer p : who.values()) {
            if (!hit.contains(p.getUUID())) p.level().sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 2.4, p.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
        }
        play(u.dim, "block.glass.break", u.center, 1.0, 1.2);
    }

    // ------------------------------------------------------------ 협동: 떨어지는 샹들리에

    public static boolean chandelier(Bosses.Unit u, long now) {
        Obj C = coop(u, "chandelier");
        M m = mem(u);
        List<ServerPlayer> ts = targets(u);
        if (C == null || m.chand != null || ts.isEmpty()) return false;
        ServerPlayer t = ts.get(rnd(0, ts.size() - 1));
        Vec3 at = keepIn(u, t.getX() + (random() - 0.5) * 3, t.getZ() + (random() - 0.5) * 3);
        Chandelier ch = new Chandelier();
        ch.at = new Vec3(at.x, u.center.y, at.z);
        ch.t0 = now;
        ch.until = now + (long) C.num("time");
        double drop = C.num("drop");
        int time = (int) C.num("time");
        // 그림 (2026-12-27 크게 — 무대 반지름 36): 금 고리 열둘 (반지름 원의 0.8 배) + 촛불 + 가운데 몸 + 위로 늘어진 사슬 넷 — drop 칸 위에서 time 틱 동안 내려옴
        // (빠르게 — 끝 무렵 떨어짐)
        Vec3 top = up(ch.at, drop);
        double cr = C.num("radius") * 0.8;
        List<Object[]> made = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            double a = TAU * i / 12;
            Vec3 off = new Vec3(Math.cos(a) * cr - 0.5, -0.5, Math.sin(a) * cr - 0.5);
            made.add(new Object[] {Blocks.GOLD_BLOCK, off, 1.0, 14});
            made.add(new Object[] {Blocks.SHROOMLIGHT, off.add(0.25, 1.0, 0.25), 0.5, 15});
        }
        made.add(new Object[] {Blocks.GOLD_BLOCK, new Vec3(-1.0, -1.0, -1.0), 2.0, 14});
        made.add(new Object[] {Blocks.SHROOMLIGHT, new Vec3(-0.6, -2.2, -0.6), 1.2, 15});
        for (int i = 0; i < 4; i++) {
            double a = TAU * i / 4 + TAU / 8;
            made.add(new Object[] {Blocks.IRON_CHAIN, new Vec3(Math.cos(a) * cr * 0.6 - 0.5, 0.6, Math.sin(a) * cr * 0.6 - 0.5), 1.0, 10});
        }
        for (int k = 1; k <= 8; k++) made.add(new Object[] {Blocks.IRON_CHAIN, new Vec3(-0.5, 0.6 + k * 2.0, -0.5), 1.0, 10});
        for (Object[] mk : made) {
            net.minecraft.world.level.block.Block blk = (net.minecraft.world.level.block.Block) mk[0];
            Vec3 off = (Vec3) mk[1];
            double sc = (Double) mk[2];
            int lit = (Integer) mk[3];
            Display.BlockDisplay part = FxDisplays.block(u.dim, top, blk.defaultBlockState(), FxDisplays.of(off, new org.joml.Quaternionf(), sc, blk == Blocks.IRON_CHAIN && off.y > 1 ? 2.0 : sc, sc),
                    time + 10, FxDisplays.light(lit, 15));
            if (part == null) continue;
            ch.parts.add(part);
            // 끝 무렵 빠르게 떨어지게: 처음 3/4 동안 조금 · 마지막 1/4 동안 끝까지
            int slow = time * 3 / 4;
            double sy = blk == Blocks.IRON_CHAIN && off.y > 1 ? 2.0 : sc;
            FxDisplays.move(part, FxDisplays.of(off.add(0, -drop * 0.25, 0), new org.joml.Quaternionf(), sc, sy, sc), slow);
            Tasks.later(slow, () -> FxDisplays.move(part, FxDisplays.of(off.add(0, -drop + 1.0, 0), new org.joml.Quaternionf(), sc, sy, sc), time - slow));
        }
        ch.pips = LokiActs.label(u.dim, up(ch.at, 4.0), pips(0, Math.max(1, ts.size() - 1)), 4.4, time + 10);
        m.chand = ch;
        play(u.dim, "block.chain.place", top, 0.6, 1.2);
        explain(u, "chandelier", "§6[레이드] 떨어지는 샹들리에: §f붉은 원에 거대한 샹들리에가 떨어집니다 — 여럿이 원 안에서 함께 받아야 버팁니다 (인원 − 1 명 이상)");
        return true;
    }

    static void chandelierTick(Bosses.Unit u, long now) {
        M m = mem(u);
        Chandelier ch = m.chand;
        if (ch == null) return;
        Obj C = coop(u, "chandelier");
        double r = C.num("radius");
        if (now % 4 == 0) {
            double prog = Math.min(1, (now - ch.t0) / (double) Math.max(1, ch.until - ch.t0));
            SkillFx.fx(u.dim, "rpg:tele_fill", up(ch.at, 0.07), Opt.of("dir", Vec3.ZERO, "size", r, "life", 0.25, "color", RED, "alpha", 0.45, "grow", 1.0));
            // 커지는 그림자 (떨어질수록 짙고 넓게)
            SkillFx.fx(u.dim, "rpg:tele_fill", up(ch.at, 0.09), Opt.of("dir", Vec3.ZERO, "size", Math.max(0.6, r * prog), "life", 0.25, "color", DEEP, "alpha", 0.5 + 0.4 * prog,
                    "grow", 1.0));
            BossMore.boldRing(u.dim, ch.at, r, 5, RED, 1.0);
            List<ServerPlayer> ts0 = targets(u);
            int in0 = 0;
            for (ServerPlayer p : ts0) if (hdist(p.position(), ch.at) <= r + 0.3) in0++;
            FxDisplays.retext(ch.pips, net.minecraft.network.chat.Component.literal(pips(in0, Math.max(1, ts0.size() - 1))));
        }
        long left = ch.until - now;
        if (left > 0 && left <= 100 && left % 20 == 0) title(u, "§c§l" + (left / 20), "");
        if (left > 0) return;
        m.chand = null;
        for (Display.BlockDisplay d : ch.parts) FxDisplays.remove(d);
        FxDisplays.remove(ch.pips);
        List<ServerPlayer> ts = targets(u);
        List<ServerPlayer> in = new ArrayList<>();
        for (ServerPlayer p : ts) if (hdist(p.position(), ch.at) <= r + 0.3) in.add(p);
        int need = Math.max(1, ts.size() - 1);
        double dmg = C.num("damage");
        if (in.isEmpty()) {
            for (ServerPlayer p : ts) bossHit(u, p, C.num("empty"), Opt.of("noSource", true));
        } else {
            double each = in.size() >= need ? dmg / in.size() : dmg;
            for (ServerPlayer p : in) bossHit(u, p, each, Opt.of("noSource", true, "knock", knock(0, 0, 0.5)));
        }
        nova(u.dim, ch.at, r + 1, GOLD, LIGHT, 0.6);
        u.dim.sendParticles(ParticleTypes.FLAME, ch.at.x, ch.at.y + 0.6, ch.at.z, 60, r * 0.5, 0.3, r * 0.5, 0.06);
        u.dim.sendParticles(GOLD_DUST, ch.at.x, ch.at.y + 0.8, ch.at.z, 60, r * 0.5, 0.6, r * 0.5, 0.1);
        play(u.dim, "block.anvil.land", ch.at, 0.6, 1.2);
        play(u.dim, "block.glass.break", ch.at, 0.7, 1.2);
        play(u.dim, "block.bell.use", ch.at, 0.5, 1);
    }

    /** 인원 점: 안에 선 사람 ● (금빛 — 필요한 만큼) · 모자란 자리 ○ (회색) · 넘친 사람은 금빛 ● 를 더 */
    static String pips(int in, int need) {
        StringBuilder b = new StringBuilder();
        int k = Math.max(need, in);
        for (int i = 0; i < k; i++) b.append(i < in ? "§6§l●" : "§7§l○");
        return b.toString();
    }

    // ------------------------------------------------------------ 협동: 막간극 (레이드 50% · 한 번)

    public static void interlude(Bosses.Unit u, long now) {
        Obj I = coop(u, "interlude");
        M m = mem(u);
        m.interludeDone = true;
        if (I == null) return;
        u.cast = null;
        Interlude it = new Interlude();
        it.until = now + (long) I.num("time");
        Vec3 c = u.center;
        // 가르는 줄: 로키의 몸 쪽 (앞) · 반대쪽 (뒤 — 꼭두각시 줄)
        Vec3 fwd = dirTo(c, feetOf(u));
        if (hdist(c, feetOf(u)) < 2) fwd = dirOf(m.body.yaw);
        it.normal = fwd.scale(-1);
        it.axis = c;
        // 사람 반 (무작위) 을 뒤로
        List<ServerPlayer> ts = new ArrayList<>(targets(u));
        Collections.shuffle(ts);
        int nBack = Math.max(1, ts.size() / 2);
        double R = arenaRadius(u);
        for (int i = 0; i < ts.size(); i++) {
            ServerPlayer p = ts.get(i);
            boolean back = i < nBack;
            Vec3 dest = c.add(it.normal.scale((back ? 1 : -1) * R * 0.45)).add(new Vec3(-it.normal.z, 0, it.normal.x).scale((i % 2 == 0 ? 1 : -1) * (2 + i)));
            if (back) it.back.add(p.getUUID());
            BossKit.teleport(p, new Vec3(dest.x, c.y + 0.1, dest.z), back ? dest.add(it.normal) : dest.subtract(it.normal));
            p.level().sendParticles(ParticleTypes.REVERSE_PORTAL, dest.x, dest.y + 1, dest.z, 20, 0.4, 0.8, 0.4, 0.05);
        }
        // 로키는 앞쪽으로
        Vec3 front = c.add(it.normal.scale(-R * 0.55));
        setBody(u, front.x, front.z, angOf(it.normal.scale(-1)));
        // 막 (붉은 천 — 블록 표시 판 넷: 무대를 가로지름)
        Vec3 side = new Vec3(-it.normal.z, 0, it.normal.x);
        int life = (int) I.num("time") + 20;
        for (int k = -2; k < 2; k++) {
            Vec3 at = c.add(side.scale(k * R / 2.0));
            float yaw = (float) Math.atan2(side.z, side.x);
            org.joml.Quaternionf rot = new org.joml.Quaternionf().rotateY(-yaw);
            Display.BlockDisplay d = FxDisplays.block(u.dim, at, mmorpg.fabric.quest.Theater.state("red_wool", Blocks.NETHER_WART_BLOCK), FxDisplays.of(Vec3.ZERO, rot, R / 2.0 + 0.2, I.num("wall") + 4, 0.3),
                    life, FxDisplays.light(10, 15));
            if (d != null) it.curtain.add(d);
            // 막 위 금빛 술 (막의 끝선)
            Display.BlockDisplay fr = FxDisplays.block(u.dim, at.add(0, I.num("wall") + 4, 0), Blocks.GOLD_BLOCK.defaultBlockState(), FxDisplays.of(Vec3.ZERO, rot, R / 2.0 + 0.2, 0.5, 0.4),
                    life, FxDisplays.light(14, 15));
            if (fr != null) it.curtain.add(fr);
        }
        it.count = LokiActs.label(u.dim, up(c, I.num("wall") + 7), "§d✂ §f" + (int) I.num("strings"), 4.2, life);
        // 꼭두각시 줄 (뒤쪽 · 맞는 소품)
        int n = (int) I.num("strings");
        double hp = Math.max(1, u.boss.getMaxHealth() * I.num("stringHp"));
        for (int i = 0; i < n; i++) {
            double s = (i - (n - 1) / 2.0) * (R * 0.55);
            Vec3 at = c.add(it.normal.scale(R * 0.62)).add(side.scale(s));
            BedrockMob e;
            try {
                e = BossKit.spawn(u.dim, STRING, new Vec3(at.x, c.y, at.z), 0F);
            } catch (RuntimeException err) {
                e = null;
            }
            if (e == null) continue;
            e.setNameTag("§d꼭두각시 줄");
            u.api.addProp(u.enc, e, hp, 7.4);
            it.strings.add(e);
        }
        m.inter = it;
        u.immune = false;
        sound(u, snd(u, "curtain"), c, 0.6, 1.5);
        play(u.dim, "block.wool.place", c, 0.5, 1.5);
        explain(u, "interlude", "§6[레이드] 막간극: §f막이 무대를 가릅니다 — 무대 뒤는 꼭두각시 줄 셋을 끊고, 앞쪽은 로키를 버티세요. 시간 안에 못 끊으면 로키가 보호막과 함께 회복합니다");
    }

    static void interludeTick(Bosses.Unit u, long now) {
        M m = mem(u);
        Interlude it = m.inter;
        if (it == null) return;
        Obj I = coop(u, "interlude");
        // 줄 그림: 하늘 높이까지 늘어진 분홍 실
        if (now % 2 == 0) {
            for (BedrockMob e : it.strings) {
                if (!ok(e)) continue;
                Vec3 at = e.position();
                // 하늘까지 늘어진 굵은 분홍 실 (막 너머에서도 보이게 높이 30) · 밑동의 빛
                for (double y = 0.5; y < 30; y += 0.9) u.dim.sendParticles(LokiActs.MAG_DUST, at.x, at.y + y, at.z, 1, 0.03, 0.1, 0.03, 0);
                SkillFx.fx(u.dim, "rpg:tele_disc", up(at, 0.08), Opt.of("dir", Vec3.ZERO, "size", 2.2, "life", 0.2, "color", PINK, "alpha", 0.9));
            }
        }
        // 막을 넘으려는 사람은 제 쪽으로 밀어냄
        for (ServerPlayer p : targets(u)) {
            double sd = (p.getX() - it.axis.x) * it.normal.x + (p.getZ() - it.axis.z) * it.normal.z;
            boolean back = it.back.contains(p.getUUID());
            if (back && sd < 1.0) mmorpg.fabric.skill.Kit.knockback(p, it.normal.x * 0.6, it.normal.z * 0.6, 0.2);
            if (!back && sd > -1.0) mmorpg.fabric.skill.Kit.knockback(p, -it.normal.x * 0.6, -it.normal.z * 0.6, 0.2);
        }
        int alive = 0;
        for (BedrockMob e : it.strings) {
            Bosses.PropInfo pi = Bosses.propInfoOf(e);
            if (ok(e) && (pi == null || !pi.dead)) alive++;
        }
        long left = it.until - now;
        if (now % 5 == 0) FxDisplays.retext(it.count, net.minecraft.network.chat.Component.literal("§d✂ §f" + alive + " §7· §f" + ((left + 19) / 20)));
        if (left > 0 && left <= 100 && left % 20 == 0) title(u, "§d§l" + (left / 20), "");
        if (alive > 0 && left > 0) return;
        m.inter = null;
        for (Display.BlockDisplay d : it.curtain) FxDisplays.remove(d);
        FxDisplays.remove(it.count);
        for (BedrockMob e : it.strings) {
            u.api.dropProp(u.enc, e);
            if (ok(e)) e.discard();
        }
        sound(u, snd(u, "curtain"), u.center, 0.8, 1.5);
        if (alive == 0) {
            // 줄이 끊김: 쓰러짐 (멈칫 · 받는 피해 +50%)
            stagger(u, (int) I.num("stagger"), I.num("bonus"));
            m.awakenPending = true;
            return;
        }
        // 실패: 보호막 · 회복
        m.shield = I.num("shield");
        m.shieldUntil = now + (long) I.num("shieldTicks");
        heal(u, I.num("heal"));
        sound(u, snd(u, "laugh"), feetOf(u), 0.6, 1.5);
        m.awakenPending = true;
    }

    /** 막간극 줄 하나가 끊김 */
    @Override
    public void propDied(Bosses.Enc enc, Entity prop, ServerPlayer p) {
        M m = mem(enc);
        if (m == null || m.inter == null) return;
        propDiedFx(enc, prop);
    }

    /** 줄이 끊기는 모습 · 거둠 (영상은 저절로) */
    static void propDiedFx(Bosses.Unit u, Entity prop) {
        Vec3 at = prop.position();
        u.dim.sendParticles(PINK_DUST, at.x, at.y + 3, at.z, 60, 0.3, 3, 0.3, 0);
        u.dim.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 8, at.z, 20, 0.2, 6, 0.2, 0.02);
        play(u.dim, "block.vine.break", at, 0.6, 1.5);
        play(u.dim, "entity.leash_knot.break", at, 0.8, 1);
        if (prop instanceof BedrockMob b) {
            u.api.dropProp(u.enc, b);
            if (!b.isRemoved()) b.discard();
        }
    }

    // ------------------------------------------------------------ 깨진 가면 (2페이즈)

    /** 2페이즈로 (깨진 가면 동작 없이 — 이야기 「멈칫」 이 동작을 틂): 재사용 배율 · 새 패턴 · 짝 가면의 첫 틱 */
    public static void phase2Now(Bosses.Unit u, long t) {
        M m = mem(u);
        Obj P = u.def.obj("phase2");
        m.awakenPending = false;
        m.phase2 = true;
        u.cdMult = P.num("cd");
        m.next.put("serpent", t + (long) u.def.obj("serpent").num("first"));
        m.next.put("helgate", t + (long) u.def.obj("helgate").num("first"));
        Obj ng = u.def.objOrNull("naglfar");
        if (ng != null) m.next.put("naglfar", t + (long) ng.numOr("first", 300));
        m.nextAttack = t + 20;
    }

    public static void awaken(Bosses.Unit u, long now) {
        M m = mem(u);
        Obj P = u.def.obj("phase2");
        m.awakenPending = false;
        m.phase2 = true;
        u.cast = null;
        u.immune = true;
        int len = (int) P.num("awaken");
        u.api.anim(u, "awaken", null, ATK, "0");
        sound(u, snd(u, "roar"), feetOf(u), 0.7, 1.4);
        u.cdMult = P.num("cd");
        explain(u, "awaken", "§d[보스] 깨진 가면: §f로키가 가면을 뜯어 부숩니다 — 탈바꿈 · 틈을 여는 헬이 더해지고 쉬는 틈이 줄어듭니다");
        u.api.cast(u, "awaken", len, step(36, (x, n) -> {
            Vec3 f = feetOf(x);
            Vec3 head = up(f, heightOf(x) * 0.86);
            play(x.dim, snd(x, "mask"), head, 0.6, 1.5);
            x.dim.sendParticles(PINK_DUST, head.x, head.y, head.z, 80, 1.5, 1.2, 1.5, 0);
            x.dim.sendParticles(ParticleTypes.END_ROD, head.x, head.y, head.z, 40, 1.0, 1.0, 1.0, 0.1);
            nova(x.dim, f, arenaRadius(x), PINK, LIGHT, 0.9);
        }), step(len - 2, (x, n) -> {
            x.immune = false;
            if (ok(x.boss)) x.boss.stopAnimation(ATK);
            phase2Now(x, Tasks.now());
        }));
    }

    // ------------------------------------------------------------ 막이 내림 (제한 시간)

    static String clock(long ticks) {
        long s = Math.max(0, (ticks + 19) / 20);
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }

    public static long timeLeft(Bosses.Unit u, long now) {
        M m = mem(u);
        return m == null ? 0 : Math.max(0, m.limit - now);
    }

    static void timerTick(Bosses.Unit u, long now) {
        M m = mem(u);
        long left = Math.max(0, m.limit - now);
        if (!ok(u.boss)) return;
        u.boss.setBarTime(left, left <= 1200);
        m.timer = u.boss.bossRow();
        if (now % 10 == 0) for (ServerPlayer p : BossKit.audience(u)) u.boss.holdBarFor(p, 25);
    }

    static void enrageTick(Bosses.Unit u, long now, List<ServerPlayer> list) {
        M m = mem(u);
        Obj E = u.def.obj("enrage");
        timerTick(u, now);
        long left = m.limit - now;
        for (Double w : E.numbersOrNull("warn")) {
            long wt = Math.round(w);
            if (left <= wt && left > wt - 20 && m.warned.add(wt)) {
                BossKit.hintSay(u, "§d[보스] §f막이 내릴 때까지 §d" + clock(wt) + "§f — 넘기면 무대 위 모두 즉사합니다");
                play(u.dim, "block.bell.resonate", feetOf(u), 0.6, 1);
            }
        }
        if (left > 0 && left <= 200 && left % 20 == 0) {
            title(u, "§4§l" + (left / 20), "");
            play(u.dim, snd(u, "tick"), feetOf(u), 0.5, 1.2);
        }
        if (left <= 0 && now >= m.collapseAt) {
            m.collapseAt = now + (long) E.num("every");
            curtain(u, now);
        }
    }

    /** 막이 내림: 틀을 끊고 깊이 인사 → 무대 둘레에서 붉은 막이 내려옴 → windup 틱 뒤 무대 위 모두 즉사 */
    public static void curtain(Bosses.Unit u, long now) {
        M m = mem(u);
        Obj E = u.def.obj("enrage");
        int wu = (int) E.num("windup");
        clearAll(u);
        u.cast = null;
        u.immune = true;
        u.api.anim(u, "bow", null, ATK, "0");
        BossKit.hintTitle(u, "§4§l막이 내림", "§f제한 시간이 지났습니다");
        sound(u, snd(u, "curtain"), u.center, 0.5, 1.5);
        for (ServerPlayer p : fighters(u)) p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, wu + 60, 0, false, false));
        double R = arenaRadius(u) + 1;
        for (int t = 0; t < wu; t += 3) {
            int tt = t;
            Tasks.later(t, () -> {
                double y = 30 * (1 - tt / (double) wu);
                for (int i = 0; i < 48; i++) {
                    double a = TAU * i / 48;
                    u.dim.sendParticles(RED_DUST, u.center.x + Math.cos(a) * R, u.center.y + y, u.center.z + Math.sin(a) * R, 3, 0.2, 1.2, 0.2, 0);
                }
            });
        }
        u.api.cast(u, "curtain", wu + 20, step(wu, (x, n) -> {
            for (ServerPlayer p : fighters(x)) Status.kill(p, x.boss);
            play(x.dim, "block.wool.break", x.center, 0.5, 1.5);
            nova(x.dim, x.center, R, RED, LIGHT, 0.8);
        }), step(wu + 16, (x, n) -> x.immune = false));
    }

    /** 돌아가는 기믹 · 소품을 모두 거둠 (막이 내림 · 끝) */
    static void clearAll(Bosses.Unit u) {
        M m = mem(u);
        if (m == null) return;
        if (m.masque != null) {
            for (BedrockMob e : m.masque.fakes) dropMirror(u, e);
            m.masque = null;
        }
        if (m.faces != null) {
            LokiFaces.close(m.faces, false);
            m.faces = null;
        }
        if (m.spot != null) {
            for (Display.BlockDisplay d : m.spot.lamps) FxDisplays.remove(d);
            for (Display.TextDisplay d : m.spot.marks) FxDisplays.remove(d);
            m.spot = null;
        }
        if (m.masks != null) for (Display.TextDisplay d : m.masks.tags.values()) FxDisplays.remove(d);
        m.masks = null;
        if (m.chand != null) {
            for (Display.BlockDisplay d : m.chand.parts) FxDisplays.remove(d);
            FxDisplays.remove(m.chand.pips);
            m.chand = null;
        }
        LokiActs.clear(u);
        if (m.inter != null) {
            for (Display.BlockDisplay d : m.inter.curtain) FxDisplays.remove(d);
            FxDisplays.remove(m.inter.count);
            for (BedrockMob e : m.inter.strings) {
                u.api.dropProp(u.enc, e);
                if (ok(e)) e.discard();
            }
            m.inter = null;
        }
        m.pools.clear();
        if (m.illusion != null && m.illusion.alive()) m.illusion.discard();
        m.illusion = null;
        m.vanished = false;
        if (ok(u.boss)) u.boss.setInvisible(false);
    }

    // ------------------------------------------------------------ 패턴 고르기

    static void after(Bosses.Unit u, String id, long now) {
        M m = mem(u);
        Obj d = u.def.obj(id);
        m.next.put(id, now + (long) Js.round(d.num("every") * u.cdMult));
        double[] gap = pair(m.acts.phase3 ? u.def.obj("phase3") : m.phase2 ? u.def.obj("phase2") : u.def, "gap");
        long end = u.cast != null ? u.cast.until : now;
        // 새 패턴 (카드 · 말 · 배) 은 손짓만 틀 — 3페이즈 전에는 그 패턴이 끝난 뒤 쉬는 틈 (겹치지 않게)
        if (LokiActs.EVENTS.contains(id) && !m.acts.phase3) end = Math.max(end, m.acts.eventUntil);
        m.nextAttack = end + rnd((int) gap[0], (int) gap[1]);
    }

    public static final List<String> PATTERNS = List.of("claw", "tongue", "stage", "prophecy", "masque", "serpent", "helgate", "cards", "sleipnir", "naglfar");

    /**
     * 영상 차례 (Bosses.filmDemo — VanillaProbe boss:loki): 1페이즈 다섯 · 협동 둘 (무대 조명 · 샹들리에) · 막간극 (줄은 저절로 끊김) → 깨진 가면 → 큰 뱀 · 틈을 여는 헬 ·
     * 아는 얼굴들 (진짜를 저절로 찾음) · 마무리 둘. 서버 기록 [vanilla-probe] loki demo &lt;패턴&gt; &lt;시작했는지&gt; tick &lt;틱&gt;
     */
    public static final List<String> DEMO = List.of("claw", "cards", "spot", "stage", "sleipnir", "saw", "prophecy", "chandelier", "tongue", "mistletoe", "masque",
            "claw");
    /**
     * 2026-12-27 영상 boss:loki:more (체력 52% 에서 시작): 막간극 → 깨진 가면 → 나글파르 · 짝 가면 · 큰 뱀 · 시긴의 그릇 · 틈을 여는 헬 · 그물 · 아는 얼굴들 →
     * 라그나로크 (3페이즈 — 불타는 무대) → 돌아오는 나글파르 · 카드 · 말 (겹침). 찍는 사람이 하나뿐이라 동료 몫 (상자 · 매듭 · 겨우살이) 은 저절로
     */
    public static final List<String> DEMO_MORE = List.of("interlude", "naglfar", "masks", "serpent", "bowl", "helgate", "net", "faces", "ragnarok", "naglfar", "cards",
            "sleipnir");

    static boolean demoPick(Bosses.Unit u, M m, long now, List<ServerPlayer> list) {
        if (now < m.nextAttack || u.cast != null) return false;
        // 2026-12-27 3판 2: 찍는 사람이 조명 원 · 막 뒤 · 말에 밀림으로 멀리 가면 (고정) 카메라 밖 — 협동이 없을 때 처음 자리로 되돌림
        if (m.filmHome == null) {
            List<ServerPlayer> ts0 = targets(u);
            if (!ts0.isEmpty()) m.filmHome = ts0.get(0).position();
        } else if (!LokiActs.coopActive(u)) {
            for (ServerPlayer p : targets(u)) {
                if (hdist(p.position(), m.filmHome) > 6 && !Status.isRooted(p)) BossKit.teleport(p, m.filmHome, feetOf(u));
            }
        }
        String id = m.demo.poll();
        if (id == null) {
            m.demo = null;
            return false;
        }
        boolean ok = forced(u, id, now, list);
        mmorpg.fabric.Mmorpg.LOG.info("[vanilla-probe] loki demo {} {} tick {}", id, ok, now);
        if (ok && id.equals("spot") && m.spot != null) {
            // 찍는 사람을 조명 원 안으로 (성공 — 조명이 로키를 비추고 멈칫)
            Spot sp = m.spot;
            Tasks.later(30, () -> {
                List<ServerPlayer> ts = targets(u);
                for (int i = 0; i < ts.size() && i < sp.circles.size(); i++) {
                    Vec3 c = sp.circles.get(i);
                    BossKit.teleport(ts.get(i), new Vec3(c.x, u.center.y + 0.1, c.z), feetOf(u));
                }
            });
        }
        if (ok && id.equals("interlude") && m.inter != null) {
            // 줄을 저절로 끊음 (뒤로 간 찍는 사람 대신)
            Interlude it = m.inter;
            for (int i = 0; i < it.strings.size(); i++) {
                BedrockMob e = it.strings.get(i);
                Tasks.later(70 + i * 20, () -> {
                    if (mem(u) == null || mem(u).inter != it || !ok(e)) return;
                    propDiedFx(u, e);
                });
            }
        }
        if (ok && id.equals("faces")) {
            Tasks.later(26 + (int) (u.def.obj("faces").num("time") * 0.55), () -> {
                M mm = mem(u);
                if (mm != null && mm.faces != null) facesEnd(u, mm.faces.real());
            });
        }
        // 2026-12-27 찍는 사람이 하나뿐: 동료 몫 (상자 부수기 · 겨우살이로 치기 · 매듭 끊기) 을 저절로
        if (ok && id.equals("saw")) LokiActs.demoSaw(u);
        if (ok && id.equals("mistletoe")) LokiActs.demoMist(u);
        if (ok && id.equals("net")) LokiActs.demoNet(u);
        m.nextAttack = (u.cast != null ? u.cast.until : now) + 34;
        return ok;
    }

    static boolean ready(M m, String id, long now) {
        return now >= m.next.getOrDefault(id, 0L);
    }

    /** 바쁜지 (가면 무도회 · 아는 얼굴들 · 사라짐 · 연출 — 다른 패턴 없음). 막간극은 앞쪽에만 갈고리 손 · 뱀의 혀 (pick) */
    static boolean busy(M m) {
        return m.masque != null || m.faces != null || m.vanished || m.ending;
    }

    /** 제자리에 (돌아보기만): 바쁠 때 · 막간극 (막 앞에 섬) */
    static boolean rooted(M m) {
        return busy(m) || m.inter != null;
    }

    /** 막간극 동안: 막 앞쪽 사람에게만 갈고리 손 · 뱀의 혀 */
    static boolean interludePick(Bosses.Unit u, long now, List<ServerPlayer> list) {
        M m = mem(u);
        if (now < m.nextAttack) return false;
        List<ServerPlayer> front = new ArrayList<>();
        for (ServerPlayer p : list) if (!m.inter.back.contains(p.getUUID())) front.add(p);
        if (front.isEmpty()) return false;
        for (String id : List.of("claw", "tongue")) {
            if (!ready(m, id, now) || !run(u, id, now, front)) continue;
            after(u, id, now);
            m.lastPattern = id;
            return true;
        }
        m.nextAttack = now + 10;
        return false;
    }

    static boolean run(Bosses.Unit u, String id, long now, List<ServerPlayer> list) {
        return switch (id) {
            case "claw" -> claw(u, now, list);
            case "tongue" -> tongue(u, now, list);
            case "stage" -> stage(u, now, list);
            case "prophecy" -> prophecy(u, now, list);
            case "masque" -> masque(u, now, list);
            case "serpent" -> serpent(u, now, list);
            case "helgate" -> helgate(u, now, list);
            case "cards" -> LokiActs.cards(u, now, list);
            case "sleipnir" -> LokiActs.sleipnir(u, now, list);
            case "naglfar" -> LokiActs.naglfar(u, now, list);
            default -> false;
        };
    }

    /** forceNext 의 패턴을 바로 (시작했으면 true) */
    static boolean forced(Bosses.Unit u, String id, long now, List<ServerPlayer> list) {
        M m = mem(u);
        boolean r = switch (id) {
            case "faces" -> faces(u, now);
            case "spot" -> spot(u, now);
            case "masks" -> masks(u, now);
            case "chandelier" -> chandelier(u, now);
            case "interlude" -> {
                interlude(u, now);
                yield true;
            }
            case "awaken" -> {
                awaken(u, now);
                yield true;
            }
            case "curtain" -> {
                curtain(u, now);
                yield true;
            }
            case "saw", "mistletoe", "bowl", "net" -> LokiActs.startCoop(u, id, now);
            case "ragnarok" -> {
                LokiActs.ragnarok(u, now);
                yield true;
            }
            default -> run(u, id, now, list);
        };
        if (r && PATTERNS.contains(id)) {
            after(u, id, now);
            m.lastPattern = id;
        }
        return r;
    }

    /** 협동 기믹 차례 (레이드 — 2026-12-27 3판: 일곱을 돌아가며 한 번에 하나 · {@link LokiActs#coopPick}) */
    static boolean coopPick(Bosses.Unit u, long now) {
        return LokiActs.coopPick(u, now);
    }

    @Override
    public boolean pick(Bosses.Unit u, long now, List<ServerPlayer> list) {
        M m = mem(u);
        if (m == null || busy(m) || now < m.staggerUntil) return false;
        String f = forceNext;
        if (f != null) {
            forceNext = null;
            return forced(u, f, now, list);
        }
        if (m.inter != null) return interludePick(u, now, list);
        if (m.awakenPending && !m.phase2) {
            if (m.raid && !m.interludeDone && coop(u, "interlude") != null) {
                interlude(u, now);
                return true;
            }
            if (LokiStory.on(u)) return LokiStory.halfway(u, now);
            awaken(u, now);
            return true;
        }
        if (m.acts.phase3Pending) {
            LokiActs.ragnarok(u, now);
            return true;
        }
        if (m.phase2 && !m.facesDone && u.def.objOrNull("faces") != null && u.api.ratio(u) <= u.def.obj("faces").num("at")) return faces(u, now);
        // 2026-12-27 가면극 · 막간극 · 아는 얼굴 뒤 무대 가장자리에 남았으면 먼저 가운데로 (깨진 가면 · 얼굴 놀이 다음)
        if (homeAway(u)) {
            home(u, now, list);
            return true;
        }
        if (m.demo != null) return demoPick(u, m, now, list);
        if (coopPick(u, now)) return true;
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
        if (d <= u.def.obj("claw").num("reach") + 2) add.accept("claw", 3.0);
        if (d <= u.def.obj("tongue").num("reach") + 3) add.accept("tongue", 2.2);
        add.accept("stage", 1.6);
        add.accept("prophecy", 1.4);
        add.accept("masque", 1.0);
        // 2026-12-27 3판 새 패턴 (이벤트 — 3페이즈 전에는 하나씩)
        boolean eventFree = m.acts.phase3 || now >= m.acts.eventUntil;
        if (eventFree && u.def.objOrNull("cards") != null) add.accept("cards", 1.6);
        if (eventFree && u.def.objOrNull("sleipnir") != null) add.accept("sleipnir", 1.3);
        if (m.phase2) {
            if (d <= u.def.obj("serpent").num("reach") + 3) add.accept("serpent", 2.4);
            add.accept("helgate", 1.4);
            if (eventFree && u.def.objOrNull("naglfar") != null) add.accept("naglfar", 1.2);
        }
        int last = ids.indexOf(m.lastPattern);
        if (last >= 0 && ids.size() > 1) {
            ids.remove(last);
            ws.remove(last);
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
                m.lastPattern = id;
                doubleCast(u, m, id, now, list);
                return true;
            }
            ids.remove(i);
            ws.remove(i);
        }
        m.nextAttack = now + 6;
        return false;
    }

    /** 3페이즈 겹치기 (phase3.double 확률): 큰 패턴을 쓴 김에 이벤트 패턴 (카드 · 말 · 배) 하나를 함께 — 이미 진행 중이면 없음 */
    static void doubleCast(Bosses.Unit u, M m, String first, long now, List<ServerPlayer> list) {
        if (!m.acts.phase3 || LokiActs.EVENTS.contains(first) || now < m.acts.eventUntil) return;
        Obj P = u.def.objOrNull("phase3");
        if (P == null || random() >= P.numOr("double", 0)) return;
        List<String> ev = new ArrayList<>(LokiActs.EVENTS);
        Collections.shuffle(ev);
        for (String id : ev) {
            if (u.def.objOrNull(id) == null || !ready(m, id, now)) continue;
            Bosses.Cast keep = u.cast;
            u.cast = null;
            LokiActs.quiet = true;
            boolean ok;
            try {
                ok = run(u, id, now, list);
            } finally {
                LokiActs.quiet = false;
                u.cast = keep;
            }
            if (!ok) continue;
            m.next.put(id, now + (long) Js.round(u.def.obj(id).num("every") * u.cdMult));
            return;
        }
    }

    /** 무대 가운데에서 4칸 넘게 떨어져 있음 (가면극 · 막간극 · 아는 얼굴 뒤 — 그 자리에 남아 있음) */
    static boolean homeAway(Bosses.Unit u) {
        Body b = mem(u).body;
        return b != null && Math.hypot(b.x - u.center.x, b.z - u.center.z) > 4.0;
    }

    /**
     * 2026-12-27 가운데로 돌아옴 (피해 없음 · 22틱): 그 자리에서 분홍 틈으로 사라지고 무대 가운데 (조명 · 샹들리에 · 무대 함정의 기준) 에서 가장 가까운 사람을
     * 보며 나타남. 무대 기믹이 모두 가운데를 기준으로 하고, 보스가 무대 가장자리에 남으면 화면 (영상 카메라 · 사람) 밖으로 벗어나 패턴이 잘 안 보였음
     */
    static void home(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Vec3 from = feetOf(u);
        u.api.anim(u, "vanish", null, ATK, "0");
        rift(u.dim, up(from, 3), 3.0, 0.6);
        u.dim.sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y + 6, from.z, 80, 1.6, 5, 1.6, 0.12);
        sound(u, "entity.illusioner.mirror_move", from, 0.9, 1.1);
        u.api.cast(u, "home", 22, step(10, (x, n) -> {
            ServerPlayer t = nearest(x, targets(x), 999);
            Vec3 c = x.center;
            double yaw = t != null ? angOf(dirTo(c, t.position())) : mem(x).body.yaw;
            setBody(x, c.x, c.z, yaw);
            x.api.anim(x, "appear", null, ATK, "0");
            rift(x.dim, up(c, 3), 3.4, 0.7);
            x.dim.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 4, c.z, 40, 1.4, 3, 1.4, 0.05);
            sound(x, "entity.illusioner.prepare_mirror", c, 0.9, 1.2);
        }), step(21, (x, n) -> {
            if (ok(x.boss)) x.boss.stopAnimation(ATK);
        }));
    }

    // ------------------------------------------------------------ 모듈

    @Override
    public void start(Bosses.Enc enc) {
        long now = Tasks.now();
        Obj d = enc.def;
        Vec3 c = enc.center;
        M m = new M();
        m.raid = d.objOrNull("coop") != null;
        Vec3 p = enc.starter != null && !enc.starter.isRemoved() ? enc.starter.position() : new Vec3(c.x, c.y, c.z + 10);
        // 무대 뒤쪽 (부른 사람 반대쪽) 에서 솟아오름
        Vec3 away = dirTo(p, c);
        m.body.x = c.x + away.x * 4;
        m.body.z = c.z + away.z * 4;
        m.body.yaw = angOf(dirTo(new Vec3(m.body.x, c.y, m.body.z), p));
        m.t0 = now;
        m.limit = now + (long) d.obj("enrage").num("limit");
        m.collapseAt = m.limit;
        for (String id : PATTERNS) {
            Obj o = d.objOrNull(id);
            if (o != null) m.next.put(id, now + ARRIVE + (long) o.numOr("first", 40));
        }
        m.nextAttack = now + ARRIVE + 20;
        enc.mem = m;
        for (Bosses.Unit u : enc.units) u.mem = m;
        enc.meleeAt = NEVER;
        place(enc);
        bodyTick(enc);
        // 이야기 갈래: 헬 · 체력
        LokiActs.start(enc, m, now);
        if (LokiStory.on(enc)) LokiStory.start(enc, m, now);
        else if (Bosses.filmDemo) {
            m.demo = new java.util.ArrayDeque<>(demoMore ? DEMO_MORE : DEMO);
            if (demoMore && ok(enc.boss)) enc.boss.setHealth(enc.boss.getMaxHealth() * 0.52F);
        }
        // 등장: 균열에서 솟아 두 팔을 펼침 (무적)
        enc.immune = true;
        enc.api.anim(enc, "spawn", null, ATK, "0");
        Vec3 at = feetOf(enc);
        rift(enc.dim, up(at, 3), 4.0, 1.6);
        enc.dim.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 4, at.z, 120, 2.0, 4.0, 2.0, 0.2);
        sound(enc, snd(enc, "summon"), at, 0.6, 1.4);
        enc.api.cast(enc, "arrive", ARRIVE, step(30, (x, n) -> sound(x, snd(x, "appear"), at, 0.7, 1.2)), step(ARRIVE - 4, (x, n) -> {
            x.immune = false;
            BossKit.hintSay(x, "§d[보스] 로키: §f공허에 잠식된 거짓과 변신의 신 — 바닥의 §d분홍 예고§f를 보고 피하세요. 가면 무도회 · 아는 얼굴들은 진짜를 찾아 치세요");
            BossKit.hintSay(x, "§4[보스] 제한 시간 " + clock((long) x.def.obj("enrage").num("limit")) + " §f— 넘기면 §4막이 내려§f 무대 위 모두 즉사합니다");
        }));
        timerTick(enc, now);
    }

    @Override
    public void tick(Bosses.Enc enc, long now, List<ServerPlayer> list) {
        Bosses.Unit u = enc;
        M m = mem(enc);
        if (!u.alive || !ok(u.boss) || m == null) return;
        if (!m.ending) enrageTick(u, now, list);
        if (!enc.alive || Bosses.encounterAt(enc.a) != enc) return;
        poolTick(u, now);
        masqueTick(u, now);
        facesTick(u, now);
        spotTick(u, now);
        masksTick(u, now);
        chandelierTick(u, now);
        interludeTick(u, now);
        LokiActs.tick(u, now);
        if (LokiStory.on(u)) LokiStory.tick(enc, m, now);
        if (u.cast != null || rooted(m) || now < m.staggerUntil) standTick(u);
        else {
            m.body.want = null;
            driveTick(u, now, list != null ? list : targets(u));
        }
        bodyTick(u);
        ambientTick(u, now);
    }

    /** 몸 둘레 공허 알갱이 · 둘레를 도는 결정 빛 (2페이즈 더 많이) · 보호막 동안 분홍 막 */
    static void ambientTick(Bosses.Unit u, long now) {
        M m = mem(u);
        if (m.vanished) return;
        Vec3 f = feetOf(u);
        double h = heightOf(u);
        if (now % 5 == 0) u.dim.sendParticles(ParticleTypes.REVERSE_PORTAL, f.x, f.y + h * 0.5, f.z, m.phase2 ? 8 : 4, 1.4, h * 0.3, 1.4, 0.02);
        if (now % 10 == 0) u.dim.sendParticles(PINK_DUST, f.x, f.y + 0.2, f.z, 6, 2.5, 0.05, 2.5, 0);
        if (now < m.shieldUntil && now % 6 == 0) {
            SkillFx.fx(u.dim, "rpg:tele_disc", up(f, 0.08), Opt.of("dir", Vec3.ZERO, "size", 4.0, "life", 0.3, "color", PINK, "alpha", 0.9));
            u.dim.sendParticles(ParticleTypes.ENCHANT, f.x, f.y + h * 0.4, f.z, 12, 2, h * 0.3, 2, 0.4);
        }
        if (now < m.staggerUntil && now % 8 == 0) {
            SkillFx.fx(u.dim, "rpg:tele_disc", up(f, 0.07), Opt.of("dir", Vec3.ZERO, "size", 3.0, "life", 0.4, "color", PINK, "alpha", 0.9));
        }
    }

    /** 받는 피해: 멈칫 동안 +bonus · 보호막 동안 × (1 − shield) · 가면 무도회의 진짜를 맞힘 · 이야기 끝 (쓰러지기 전 「…헬.」) */
    @Override
    public Bosses.Hurt hurt(Bosses.Unit u, ServerPlayer p, double amount, Bosses.Hit h) {
        M m = mem(u);
        if (m == null) return null;
        long now = Tasks.now();
        if (m.masque != null && p != null) {
            masqueEnd(u, true);
            BossKit.hintFace(p, "§d§l진짜를 찾았습니다!", Opt.of("dist", 2.2, "up", 0.4));
        }
        Bosses.Hurt mist = LokiActs.hurt(u, p, amount);
        if (mist != null) return mist;
        double a = amount;
        String mark = null;
        if (now < m.staggerUntil && m.bonus > 0) {
            a *= 1 + m.bonus;
            mark = STAG_MARK;
        }
        if (now < m.shieldUntil) a *= 1 - m.shield;
        Bosses.Hurt story = LokiStory.hurt(u, p, a);
        if (story != null) return story;
        if (a == amount && mark == null) return null;
        return mark != null ? Bosses.Hurt.of(a, mark) : Bosses.Hurt.of(a);
    }

    @Override
    public void afterHurt(Bosses.Unit u, ServerPlayer p, double amount, double left) {
        M m = mem(u);
        if (m == null) return;
        // 2026-12-27 3페이즈 라그나로크 (레이드 — 2페이즈 뒤 체력 phase3.at)
        Obj P3 = u.def.objOrNull("phase3");
        if (m.raid && m.phase2 && P3 != null && !m.acts.phase3 && !m.acts.phase3Pending && u.api.ratio(u) <= P3.num("at")) m.acts.phase3Pending = true;
        if (m.phase2 || m.awakenPending) return;
        if (u.api.ratio(u) <= u.def.obj("phase2").num("at")) m.awakenPending = true;
    }

    /** 소품이 맞음: 가면 무도회의 가짜 (그 사람이 맞음) · 아는 얼굴 (진짜 · 가짜) */
    @Override
    public void propHit(Bosses.Enc enc, Entity prop, ServerPlayer p, double amount, double left) {
        M m = mem(enc);
        if (m == null || p == null) return;
        if (LokiActs.propHit(enc, prop, p, amount)) return;
        if (m.masque != null) {
            for (BedrockMob e : new ArrayList<>(m.masque.fakes)) {
                if (e != prop) continue;
                Obj d = enc.def.obj("masque");
                bossHit(enc, p, d.num("wrong"), Opt.of("noSource", true, "knock", knock(0, 0, 0.6)));
                Vec3 at = e.position();
                enc.dim.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 8, at.z, 40, 1.5, 5, 1.5, 0.02);
                nova(enc.dim, at, 4, PINK, LIGHT, 0.5);
                play(enc.dim, "entity.witch.celebrate", at, 1.0, 1);
                m.masque.fakes.remove(e);
                dropMirror(enc, e);
                return;
            }
        }
        if (m.faces != null) {
            LokiFaces.Face f = LokiFaces.faceOf(m.faces, prop);
            if (f == null || f.gone) return;
            if (f.real) {
                facesEnd(enc, f);
                return;
            }
            LokiFaces.pop(m.faces, f);
            Obj d = enc.def.obj("faces");
            if (m.raid) for (ServerPlayer q : targets(enc)) bossHit(enc, q, d.num("fail"), Opt.of("noSource", true));
            else bossHit(enc, p, d.num("fail"), Opt.of("noSource", true));
        }
    }

    @Override
    public boolean farOk(Bosses.Unit u, long now) {
        M m = mem(u);
        return m != null && u.cast == null && !busy(m) && now < m.limit && now >= m.staggerUntil && m.spot == null && m.chand == null && m.inter == null;
    }

    /** 원거리 견제 (속임수 구슬): 지팡이를 채찍처럼 휘둘러 끝에서 쏨 — 왼손 지팡이 끝 높이 */
    @Override
    public Vec3 farFrom(Bosses.Unit u, Obj style) {
        M m = mem(u);
        if (m == null || !ok(u.boss)) return null;
        u.api.anim(u, "orb", null, "rpg_far", "0");
        Vec3 f = feetOf(u);
        Vec3 left = new Vec3(Math.sin(m.body.yaw), 0, -Math.cos(m.body.yaw));
        return new Vec3(f.x + left.x * 3.5, f.y + heightOf(u) * 0.62, f.z + left.z * 3.5);
    }

    @Override
    public void fogCleared(Bosses.Enc enc, ServerPlayer p) {
        if (enc.mem != null && enc.mem.fog != null) enc.mem.fog.remove(p.getUUID());
    }

    /** 쓰러질 때: 기믹을 거두고 흩어지는 동작 (die — "…헬" 을 남기고 흩어짐) */
    @Override
    public void dying(Bosses.Enc enc) {
        M m = mem(enc);
        if (m == null) return;
        clearAll(enc);
        // 이야기 「…헬.」: 연출이 이미 흩어지는 동작을 틀었음 (조용한 끝 — 몸은 엔진이 바로 거둠)
        if (m.story != null && m.story.finale) {
            if (ok(enc.boss)) enc.boss.setInvisible(true);
            return;
        }
        if (ok(enc.boss)) {
            enc.boss.setInvisible(false);
            enc.boss.stopAnimation(ATK);
            enc.api.anim(enc, "die", null, "die", "0");
        }
        Vec3 at = feetOf(enc);
        rift(enc.dim, up(at, 3), 4.0, 2.0);
        enc.dim.sendParticles(PINK_DUST, at.x, at.y + 10, at.z, 160, 3, 8, 3, 0);
        enc.dim.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 8, at.z, 200, 3, 8, 3, 0.2);
        play(enc.dim, snd(enc, "death"), at, 0.7, 1.4);
    }

    @Override
    public List<String> killNote(Bosses.Enc enc) {
        M m = mem(enc);
        if (m == null) return null;
        long took = Tasks.now() - m.t0;
        return List.of("§d처치 시간 §f" + clock(took) + " §7/ 제한 " + clock((long) enc.def.obj("enrage").num("limit")));
    }

    @Override
    public void end(Bosses.Enc enc) {
        M m = mem(enc);
        if (m == null) return;
        if (ok(enc.boss)) enc.boss.setBarTime(-1, false);
        clearAll(enc);
        enc.immune = false;
        if (LokiStory.on(enc)) LokiStory.end(enc, m);
        BossKit.clearBossFog(enc);
    }
}
