package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.BossKit.bossHit;
import static mmorpg.fabric.boss.BossKit.fighters;
import static mmorpg.fabric.boss.BossKit.hdist;
import static mmorpg.fabric.boss.BossKit.inFan;
import static mmorpg.fabric.boss.BossKit.knock;
import static mmorpg.fabric.boss.BossKit.meleeTarget;
import static mmorpg.fabric.boss.BossKit.pair;
import static mmorpg.fabric.boss.BossKit.play;
import static mmorpg.fabric.boss.BossKit.random;
import static mmorpg.fabric.boss.BossKit.rnd;
import static mmorpg.fabric.boss.BossKit.snd;
import static mmorpg.fabric.boss.BossKit.sound;
import static mmorpg.fabric.boss.BossKit.title;
import static mmorpg.fabric.boss.BossLoki.ahead;
import static mmorpg.fabric.boss.BossLoki.angOf;
import static mmorpg.fabric.boss.BossLoki.arenaRadius;
import static mmorpg.fabric.boss.BossLoki.clamp;
import static mmorpg.fabric.boss.BossLoki.clock;
import static mmorpg.fabric.boss.BossLoki.dirOf;
import static mmorpg.fabric.boss.BossLoki.dirTo;
import static mmorpg.fabric.boss.BossLoki.knockIn;
import static mmorpg.fabric.boss.BossLoki.ok;
import static mmorpg.fabric.boss.BossLoki.setProp;
import static mmorpg.fabric.boss.BossLoki.targets;
import static mmorpg.fabric.boss.BossLoki.toward;
import static mmorpg.fabric.boss.BossLoki.turnToward;
import static mmorpg.fabric.boss.BossLoki.up;
import static mmorpg.fabric.boss.Bosses.step;

import java.util.ArrayDeque;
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
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.Status;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * 2027-01-01 주간 레이드 보스 발드르 (Lv.60 — 공허가 죽음을 먹어 버린 빛의 신 · 수치는 rules_more BOSSES.baldr · claude/baldr-raid.md): 빛이 꺼진 전당 (신전 테마 sun_hall · 엔드 차원 —
 * {@link BaldrStage}) 에서 싸움. 사용자 "새레이드부터 만들자" · 모습은 사진 「타이탄 크래그」 느낌 (큰 덩어리 — tools/chunky_baldr.py) · "조금 더 어렵게" (로키보다).
 * 그림도 덩어리 ({@link Chunky}): 네모 예고 · 터지는 기둥 · 날아가는 금 칼날 · 네모난 빛줄기. 바닥은 한 변 tile 칸의 바둑판.
 * 걷는 보스 (중력 · 충돌 없음 — 모듈이 매 틱 옮김, rpg:gait → walk 무게) · rpg:phase 1 = 온몸이 먹힌 텍스처 + 부서진 후광 (idle2). 엔진 평타는 쓰지 않음.
 * <ul>
 * <li>1 정오 (100 ~ 60%): 해 내려치기 (앞 네모 + 앞으로 뻗는 기둥) · 쓸어내기 (앞 반원) · 해바닥 (바둑판이 번갈아 터짐) · 칼날 햇살 (여덟 줄) · 일식의 눈 (따라오는 빛줄기)</li>
 * <li>2 일식 (60 ~ 25%): 공허 손 (발밑 네모에서 손톱이 솟음) · 삼키는 해 (끌어당겨 내려침)</li>
 * <li>3 한밤 (25% ~): 바닥 칸이 꺼짐 (머무르면 피해) · 쉬는 틈이 줄어듦</li>
 * <li>협동 기믹 여섯은 {@link BaldrActs} · 쓰러질 때의 연출은 {@link BaldrStory}</li>
 * </ul>
 */
public final class BossBaldr implements BossModule {
    public static final String KEY = "baldr";
    static final String ATK = BossLoki.ATK;
    static final double DEG = Math.PI / 180;
    static final double TAU = Math.PI * 2;
    static final long NEVER = Long.MAX_VALUE;
    public static final String STAG_MARK = "§e빈틈 ";
    public static final int ARRIVE = 72;
    /** 모델 1px = 배율 / 16 블록: 쉬는 눈의 높이 · 앞 거리 (블록 — tools/chunky_baldr.py 로 잼) */
    static final double EYE_Y = 21.5;
    static final double EYE_F = 4.4;
    public static final List<String> PATTERNS = List.of("slam", "sweep", "tiles", "rays", "gaze", "hands", "pull");

    /** 시험 · 영상: 다음 pick 에서 이 패턴 (PATTERNS · oath · mirror · noon · ship · hodr · rings · awaken · nightfall · eclipse) */
    public static String forceNext;
    /** 영상 boss:baldr:more (2 · 3페이즈 차례) */
    public static volatile boolean demoMore;
    /** 영상 (scene:raid_baldr): 이 차례로 (null 이면 DEMO · DEMO_MORE) · 차례가 바뀔 때마다 부름 (카메라) */
    public static volatile List<String> demoList;
    public static volatile java.util.function.Consumer<String> demoCam = id -> {};

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public List<String> propIds() {
        return List.of(BossLoki.STRING);
    }

    // ------------------------------------------------------------ 기억

    public static final class M extends Bosses.Mem {
        public final BossLoki.Body body = new BossLoki.Body();
        public final Map<String, Long> next = new HashMap<>();
        public long nextAttack;
        public String lastPattern;
        public int phase = 1;
        /** 넘어갈 페이즈 (체력이 닿음 — 협동이 끝난 뒤 다음 pick) */
        public int pending;
        public long staggerUntil;
        public double bonus;
        /** 비틀거려 무릎을 꿇은 동작 중 (끝나면 일어섬) */
        public boolean kneeling;
        /** 맹세 실패의 방패 (받는 피해 × (1 − shield)) */
        public long shieldUntil;
        public double shield;
        public long t0;
        public long limit;
        public long collapseAt;
        public final Set<Long> warned = new HashSet<>();
        public ServerBossEvent timer;
        public boolean raid;
        public boolean ending;
        public ArrayDeque<String> demo;
        public Vec3 filmHome;
        public Gaze gaze;
        /** 끌어당김 (삼키는 해): 끝 틱 · 머리 위의 검은 해 */
        public long pullUntil;
        final List<Display.BlockDisplay> pullArt = new ArrayList<>();
        /** 해바닥의 지난 모양 */
        public int lastMode = -1;
        /** 꺼진 칸 (3페이즈) */
        public final List<Dark> dark = new ArrayList<>();
        public long darkNext = NEVER;
        public final BaldrActs.S acts = new BaldrActs.S();
        double stepAt;
        /** 끝 연출 (BaldrStory.finale): 헬 · 뽑힌 가지 · 떠오르는 해 · 햇살 */
        mmorpg.fabric.rune.RuneMob hel;
        LokiActs.Group branch;
        final List<Display.BlockDisplay> sun = new ArrayList<>();
        final List<Chunky.Beam> rays = new ArrayList<>();
        /** 시험 기록 */
        public int tileHits;
        public int darkHits;
    }

    /** 일식의 눈: 빛줄기 · 시작 · 끝 틱 · 노리는 사람 */
    public static final class Gaze {
        public long from;
        public long to;
        public UUID who;
        public Chunky.Beam beam;
    }

    /** 꺼진 칸: 가운데 · 꺼지는 틱 · 돌아오는 틱 · 그림 */
    public record Dark(int i, int j, Vec3 at, long from, long until, List<Display.BlockDisplay> art) {}

    public static M mem(Bosses.Unit u) {
        return u != null && u.mem instanceof M m ? m : null;
    }

    static boolean live(Bosses.Unit u, M m) {
        return u.alive && mem(u) == m && Bosses.encounterAt(u.enc.a) == u.enc;
    }

    /** 밤 그림 (2페이즈부터 — 보라) */
    static boolean night(Bosses.Unit u) {
        M m = mem(u);
        return m != null && m.phase >= 2;
    }

    /** 페이즈마다 다른 값 (목록이 짧으면 마지막 값) */
    static double per(Obj d, String key, int phase) {
        List<Double> l = d.numbersOrNull(key);
        if (l == null || l.isEmpty()) return d.num(key);
        return l.get(Math.min(l.size(), phase) - 1);
    }

    // ------------------------------------------------------------ 몸

    public static Vec3 feetOf(Bosses.Unit u) {
        BossLoki.Body b = mem(u).body;
        return new Vec3(b.x, u.center.y, b.z);
    }

    static Vec3 faceOf(Bosses.Unit u) {
        return dirOf(mem(u).body.yaw);
    }

    /** 몸의 오른쪽 */
    static Vec3 rightOf(Vec3 dir) {
        return new Vec3(-dir.z, 0, dir.x);
    }

    public static Vec3 eyeAt(Bosses.Unit u) {
        Vec3 f = feetOf(u);
        Vec3 d = faceOf(u);
        return new Vec3(f.x + d.x * EYE_F, f.y + EYE_Y, f.z + d.z * EYE_F);
    }

    static void place(Bosses.Unit u) {
        BossLoki.Body b = mem(u).body;
        double[] k = {b.x, b.z, b.yaw};
        if (b.placed != null && java.util.Arrays.equals(b.placed, k) && ok(u.boss)) return;
        b.placed = k;
        u.api.pose(u, new Vec3(b.x, u.center.y, b.z), b.yaw);
    }

    public static void setBody(Bosses.Unit u, double x, double z, double yaw) {
        BossLoki.Body b = mem(u).body;
        Vec3 at = BossLoki.keepIn(u, x, z);
        b.x = at.x;
        b.z = at.z;
        b.yaw = yaw;
        b.want = null;
        place(u);
    }

    static ServerPlayer nearest(Bosses.Unit u, List<ServerPlayer> list, double maxDist) {
        Vec3 b = feetOf(u);
        List<ServerPlayer> pool = new ArrayList<>();
        for (ServerPlayer p : list) if (hdist(p.position(), b) <= maxDist && Math.abs(p.getY() - u.center.y) < 5) pool.add(p);
        return meleeTarget(u, pool, b);
    }

    static ServerPlayer farthest(Bosses.Unit u, List<ServerPlayer> list) {
        Vec3 b = feetOf(u);
        ServerPlayer out = null;
        double best = -1;
        for (ServerPlayer p : list) {
            double d = hdist(p.position(), b);
            if (d > best) {
                best = d;
                out = p;
            }
        }
        return out;
    }

    static void bodyTick(Bosses.Unit u) {
        M m = mem(u);
        BossLoki.Body b = m.body;
        b.gait = toward(b.gait, b.gaitTo, 0.08);
        b.gaitSent = setProp(u, "rpg:gait", clamp(b.gait, 0, 1), b.gaitSent);
        int phase = m.phase >= 2 ? 1 : 0;
        if ((b.phaseSent == null || b.phaseSent != phase) && ok(u.boss)) {
            u.boss.setProp("rpg:phase", phase);
            b.phaseSent = phase;
        }
    }

    static void standTick(Bosses.Unit u) {
        BossLoki.Body b = mem(u).body;
        b.gaitTo = 0;
        if (b.want != null) b.yaw = turnToward(b.yaw, b.want, u.def.obj("drive").num("turn") * 1.6 * DEG);
        place(u);
    }

    /** 틀이 없을 때: 가까운 사람을 보며, 멀면 무겁게 걸어감 (가운데에서 keep 칸 안) — 걸을 때 발소리 · 흙먼지 */
    static void driveTick(Bosses.Unit u, long now, List<ServerPlayer> list) {
        M m = mem(u);
        BossLoki.Body b = m.body;
        Obj D = u.def.obj("drive");
        ServerPlayer t = nearest(u, list, 999);
        if (t == null) {
            b.gaitTo = 0;
            place(u);
            return;
        }
        Vec3 me = feetOf(u);
        b.yaw = turnToward(b.yaw, angOf(dirTo(me, t.position())), D.num("turn") * DEG);
        double d = hdist(me, t.position());
        Vec3 at = BossLoki.keepIn(u, b.x + Math.cos(b.yaw) * D.num("walk"), b.z + Math.sin(b.yaw) * D.num("walk"));
        double moved = Math.hypot(at.x - b.x, at.z - b.z);
        if (d > D.num("far") && moved > D.num("walk") * 0.4) {
            b.x = at.x;
            b.z = at.z;
            b.gaitTo = 1;
            m.stepAt += 1;
            if (m.stepAt >= 24) {
                m.stepAt = 0;
                play(u.dim, "entity.iron_golem.step", me, 0.5, 1.6);
                play(u.dim, "block.stone.break", me, 0.5, 0.7);
                u.dim.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, me.x, me.y + 0.2, me.z, 6, 2.2, 0.1, 2.2, 0.01);
            }
        } else b.gaitTo = 0;
        place(u);
    }

    /** 빈틈: 무릎을 꿇음 · ticks 동안 패턴 없음 · 받는 피해 +bonus */
    public static void stagger(Bosses.Unit u, int ticks, double bonus) {
        M m = mem(u);
        long now = Tasks.now();
        boolean was = m.staggerUntil > now;
        m.staggerUntil = Math.max(m.staggerUntil, now + ticks);
        m.bonus = Math.max(was ? m.bonus : 0, bonus);
        u.cast = null;
        endGaze(m);
        endPull(m);
        if (!m.kneeling) u.api.anim(u, "stagger", null, ATK, "0");
        m.kneeling = true;
        Vec3 f = feetOf(u);
        Chunky.wave(u.dim, up(f, 0.1), 3, 13, 12, night(u));
        Chunky.debris(u.dim, up(f, 9), 14, 9, Chunky.gold(), Chunky.white(), Chunky.night());
        play(u.dim, "entity.iron_golem.damage", f, 0.5, 2);
        play(u.dim, "block.anvil.land", f, 0.5, 1);
    }

    static void staggerTick(Bosses.Unit u, long now) {
        M m = mem(u);
        if (!m.kneeling || now < m.staggerUntil) return;
        m.kneeling = false;
        m.bonus = 0;
        u.api.anim(u, "rise", null, ATK, "0");
        m.nextAttack = Math.max(m.nextAttack, now + 20);
    }

    // ------------------------------------------------------------ 바닥 칸

    static double tile(Bosses.Unit u) {
        return u.def.numOr("tile", 6);
    }

    /** 칸 (i, j) 의 가운데 */
    static Vec3 cell(Bosses.Unit u, int i, int j) {
        double T = tile(u);
        return new Vec3(u.center.x + (i + 0.5) * T, u.center.y, u.center.z + (j + 0.5) * T);
    }

    /** 싸움 원 안의 칸들 (가운데가 원에서 조금 안쪽) */
    public static List<int[]> cells(Bosses.Unit u) {
        double T = tile(u);
        double R = arenaRadius(u);
        int n = (int) Math.ceil(R / T);
        List<int[]> out = new ArrayList<>();
        for (int i = -n; i < n; i++) {
            for (int j = -n; j < n; j++) if (Math.hypot((i + 0.5) * T, (j + 0.5) * T) <= R - T * 0.22) out.add(new int[] {i, j});
        }
        return out;
    }

    static int[] cellOf(Bosses.Unit u, Vec3 p) {
        double T = tile(u);
        return new int[] {(int) Math.floor((p.x - u.center.x) / T), (int) Math.floor((p.z - u.center.z) / T)};
    }

    /** 해바닥의 모양 mode 에서 w 번째에 터지는 칸인지: 0 바둑판 · 1 세로줄 · 2 가로줄 · 3 네모 고리 · 4 큰 바둑판 (두 칸씩) */
    public static boolean burns(int mode, int w, int i, int j) {
        int k = switch (mode) {
            case 1 -> i;
            case 2 -> j;
            case 3 -> Math.max(Math.abs(2 * i + 1), Math.abs(2 * j + 1)) / 2;
            case 4 -> Math.floorDiv(i, 2) + Math.floorDiv(j, 2);
            default -> i + j;
        };
        return Math.floorMod(k + w, 2) == 0;
    }

    static final Vec3 EAST = new Vec3(1, 0, 0);

    /** 이어진 칸 덩어리: 가운데 · 동서 길이 · 남북 길이 */
    record Rect(Vec3 at, double lx, double lz) {}

    /** w 번째에 터지는 칸을 네모 덩어리로 묶음 */
    static List<Rect> rects(Bosses.Unit u, int mode, int w) {
        List<int[]> all = new ArrayList<>();
        for (int[] c : cells(u)) if (burns(mode, w, c[0], c[1])) all.add(c);
        return rects(u, all);
    }

    /** 칸들을 이어진 네모 덩어리로 묶음 (동서로 늘린 뒤 남북으로) */
    static List<Rect> rects(Bosses.Unit u, List<int[]> cells) {
        Set<Long> left = new java.util.LinkedHashSet<>();
        List<int[]> all = new ArrayList<>(cells);
        for (int[] c : all) left.add(key(c[0], c[1]));
        all.sort(java.util.Comparator.<int[]>comparingInt(c -> c[1]).thenComparingInt(c -> c[0]));
        double T = tile(u);
        List<Rect> out = new ArrayList<>();
        for (int[] c : all) {
            if (!left.contains(key(c[0], c[1]))) continue;
            int i1 = c[0];
            while (left.contains(key(i1 + 1, c[1]))) i1++;
            int j1 = c[1];
            grow:
            while (true) {
                for (int i = c[0]; i <= i1; i++) if (!left.contains(key(i, j1 + 1))) break grow;
                j1++;
            }
            for (int i = c[0]; i <= i1; i++) for (int j = c[1]; j <= j1; j++) left.remove(key(i, j));
            out.add(new Rect(new Vec3(u.center.x + (c[0] + i1 + 1) * T / 2, u.center.y, u.center.z + (c[1] + j1 + 1) * T / 2), (i1 - c[0] + 1) * T, (j1 - c[1] + 1) * T));
        }
        return out;
    }

    private static long key(int i, int j) {
        return ((long) i << 32) ^ (j & 0xFFFFFFFFL);
    }

    public static boolean tiles(Bosses.Unit u, long now, List<ServerPlayer> list) {
        M m = mem(u);
        int mode = rnd(0, 4);
        if (mode == m.lastMode) mode = (mode + 1) % 5;
        return tilesAs(u, mode, (int) per(u.def.obj("tiles"), "waves", m.phase), true);
    }

    /** anim = 두 손바닥으로 바닥을 침 (맹세 동안은 몸짓 없이 한 번만) */
    public static boolean tilesAs(Bosses.Unit u, int mode, int waves, boolean anim) {
        Obj d = u.def.obj("tiles");
        M m = mem(u);
        m.lastMode = mode;
        int hit = (int) d.num("hit");
        int gap = (int) per(d, "gap", m.phase);
        List<Bosses.Step> steps = new ArrayList<>();
        for (int w = 0; w < waves; w++) {
            int ww = w;
            int boom = hit + w * gap;
            int show = w == 0 ? 1 : boom - gap;
            steps.add(step(show, (x, n) -> {
                // 이어진 칸은 한 덩어리로 (표시 수를 줄임 — 바둑판만 칸마다)
                for (Rect r : rects(x, mode, ww)) {
                    if (mode == 0) Chunky.plate(x.dim, r.at(), EAST, r.lx(), r.lz(), boom - show, night(x));
                    else Chunky.square(x.dim, r.at(), EAST, r.lx(), r.lz(), boom - show, night(x));
                }
                play(x.dim, snd(x, "tile"), x.center, 0.6 + ww * 0.15, 2);
            }));
            steps.add(step(boom, (x, n) -> {
                for (int[] c : cells(x)) if (burns(mode, ww, c[0], c[1])) Chunky.pillar(x.dim, cell(x, c[0], c[1]), EAST, tile(x) - 0.4, tile(x) - 0.4, 3.6, night(x));
                for (ServerPlayer p : targets(x)) {
                    int[] c = cellOf(x, p.position());
                    if (!burns(mode, ww, c[0], c[1])) continue;
                    if (bossHit(x, p, d.num("damage"), Opt.of("noSource", true, "knock", knock(0, 0, 0.45)))) mem(x).tileHits++;
                }
                play(x.dim, "entity.generic.explode", x.center, 1.2, 1.2);
                play(x.dim, snd(x, "stone"), x.center, 0.5, 2);
            }));
        }
        int len = (int) Math.max(d.num("length"), hit + (waves - 1) * gap + 12);
        if (anim) {
            u.api.anim(u, "tiles", null, ATK, "0");
            sound(u, snd(u, "swing"), up(feetOf(u), 12), 0.5, 1.5);
            u.api.cast(u, "tiles", len, steps);
        } else {
            for (Bosses.Step s : steps) Tasks.later((int) s.at(), () -> {
                if (live(u, m) && !m.ending) s.fn().run(u, Tasks.now());
            });
        }
        return true;
    }

    // ------------------------------------------------------------ 해 내려치기

    public static boolean slam(Bosses.Unit u, long now, List<ServerPlayer> list) {
        ServerPlayer t = nearest(u, list, u.def.obj("slam").num("reach"));
        return t != null && slamAt(u, dirTo(feetOf(u), t.position()));
    }

    public static boolean slamAt(Bosses.Unit u, Vec3 dir) {
        Obj d = u.def.obj("slam");
        M m = mem(u);
        boolean nt = night(u);
        Vec3 me = feetOf(u);
        double half = d.num("half");
        int hit = (int) d.num("hit");
        Vec3 at = ahead(me, dir, d.num("ahead"));
        m.body.want = angOf(dir);
        Chunky.square(u.dim, at, dir, half * 2, half * 2, hit, nt);
        // 앞으로 뻗는 기둥 (1페이즈 셋 · 2페이즈 다섯 · 3페이즈 세 갈래)
        Obj W = d.obj("wave");
        int steps = m.phase == 1 ? 3 : (int) W.num("steps");
        int gap = (int) W.num("gap");
        double wh = W.num("half");
        double[] spread = m.phase >= 3 ? new double[] {-28, 0, 28} : new double[] {0};
        List<Bosses.Step> todo = new ArrayList<>();
        Set<UUID> struck = new HashSet<>();
        for (double s : spread) {
            Vec3 dd = dirOf(angOf(dir) + s * DEG);
            for (int i = 0; i < steps; i++) {
                int t = hit + (i + 1) * gap;
                Vec3 c = ahead(at, dd, half + wh + i * wh * 2);
                if (hdist(c, u.center) > arenaRadius(u) + 1) break;
                Chunky.square(u.dim, c, dd, wh * 2, wh * 2, t, nt);
                todo.add(step(t, (x, n) -> {
                    Chunky.pillar(x.dim, c, dd, wh * 2, wh * 2, 5.5, nt);
                    play(x.dim, snd(x, "stone"), c, 0.6, 1.4);
                    for (ServerPlayer p : targets(x)) {
                        if (struck.contains(p.getUUID()) || !Chunky.inSquare(p.position(), c, dd, wh * 2, wh * 2, 0.3)) continue;
                        struck.add(p.getUUID());
                        bossHit(x, p, W.num("damage"), Opt.of("noSource", true, "knock", knock(0, 0, 0.6)));
                    }
                }));
            }
        }
        todo.add(0, step(hit, (x, n) -> {
            for (ServerPlayer p : targets(x)) {
                if (!Chunky.inSquare(p.position(), at, dir, half * 2, half * 2, 0.3)) continue;
                Vec3 away = dirTo(at, p.position());
                double[] kk = knockIn(x, p, away.x * 0.9, away.z * 0.9);
                bossHit(x, p, d.num("damage"), Opt.of("directional", true, "knock", knock(kk[0], kk[1], 0.5)));
            }
            Chunky.pillar(x.dim, at, dir, half * 1.7, half * 1.7, 4, nt);
            Chunky.wave(x.dim, up(at, 0.1), half * 0.6, half * 1.5, 7, nt);
            Chunky.debris(x.dim, at, 16, 8, nt ? Chunky.night() : Chunky.gold(), Chunky.white(), nt ? Chunky.deep() : Chunky.goldRim());
            sound(x, snd(x, "hit"), at, 0.6, 1.8);
            play(x.dim, "entity.generic.explode", at, 0.7, 1.2);
        }));
        u.api.anim(u, "slam", null, ATK, "0");
        sound(u, snd(u, "swing"), up(me, 14), 0.5, 1.6);
        u.api.cast(u, "slam", (int) d.num("length"), todo);
        return true;
    }

    // ------------------------------------------------------------ 쓸어내기

    public static boolean sweep(Bosses.Unit u, long now, List<ServerPlayer> list) {
        ServerPlayer t = nearest(u, list, u.def.obj("sweep").num("reach") + 2);
        return t != null && sweepAt(u, dirTo(feetOf(u), t.position()));
    }

    public static boolean sweepAt(Bosses.Unit u, Vec3 dir) {
        Obj d = u.def.obj("sweep");
        Vec3 me = feetOf(u);
        double R = d.num("reach");
        double cone = d.num("cone");
        int hit = (int) d.num("hit");
        mem(u).body.want = angOf(dir);
        // 앞 반원에 드는 바닥 칸이 통째로 물듦 (칸 위에 서 있으면 맞음) · 왼쪽에서 오른쪽으로 차례로 솟음
        List<int[]> area = new ArrayList<>();
        for (int[] c : cells(u)) if (inFan(cell(u, c[0], c[1]), me, dir, R, cone, 1.2)) area.add(c);
        area.sort(java.util.Comparator.comparingDouble(c -> -side(me, dir, cell(u, c[0], c[1]))));
        Set<Long> on = new HashSet<>();
        for (int[] c : area) on.add(key(c[0], c[1]));
        for (Rect r : rects(u, area)) Chunky.square(u.dim, r.at(), EAST, r.lx(), r.lz(), hit, true);
        u.api.anim(u, "sweep", null, ATK, "0");
        sound(u, snd(u, "void"), up(me, 10), 1.4, 1.2);
        u.api.cast(u, "sweep", (int) d.num("length"), step(hit, (x, n) -> {
            Vec3 side = rightOf(dir);
            for (ServerPlayer p : targets(x)) {
                int[] pc = cellOf(x, p.position());
                if (!on.contains(key(pc[0], pc[1]))) continue;
                double[] kk = knockIn(x, p, side.x * 1.0 + dir.x * 0.3, side.z * 1.0 + dir.z * 0.3);
                bossHit(x, p, d.num("damage"), Opt.of("directional", true, "knock", knock(kk[0], kk[1], 0.4)));
            }
            for (int i = 0; i < area.size(); i++) {
                int[] c = area.get(i);
                Tasks.later(1 + i * 6 / Math.max(1, area.size()), () -> Chunky.pillar(x.dim, cell(x, c[0], c[1]), EAST, tile(x) - 0.4, tile(x) - 0.4, 4.4, true));
            }
            sound(x, snd(x, "hit"), ahead(me, dir, R * 0.6), 0.9, 1.4);
            play(x.dim, "entity.player.attack.sweep", ahead(me, dir, R * 0.6), 0.5, 2);
        }));
        return true;
    }

    /** 몸의 왼쪽 (+) · 오른쪽 (−) 으로 얼마나 벗어났는지 */
    static double side(Vec3 me, Vec3 dir, Vec3 p) {
        return (p.x - me.x) * dir.z - (p.z - me.z) * dir.x;
    }

    // ------------------------------------------------------------ 칼날 햇살

    public static boolean rays(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj d = u.def.obj("rays");
        M m = mem(u);
        boolean nt = night(u);
        Vec3 me = feetOf(u);
        int hit = (int) d.num("hit");
        int gap = (int) d.num("gap");
        int count = (int) d.num("count");
        int volleys = (int) per(d, "volleys", m.phase);
        int fly = (int) d.num("fly");
        double w = d.num("width");
        double R = arenaRadius(u);
        ServerPlayer t = nearest(u, list, 999);
        double a0 = t == null ? m.body.yaw : angOf(dirTo(me, t.position()));
        List<Bosses.Step> steps = new ArrayList<>();
        for (int v = 0; v < volleys; v++) {
            int boom = hit + v * gap;
            int show = v == 0 ? 1 : boom - gap;
            double off = a0 + v * TAU / count / 2;
            steps.add(step(show, (x, n) -> {
                for (int k = 0; k < count; k++) {
                    Vec3 dd = dirOf(off + k * TAU / count);
                    Chunky.square(x.dim, ahead(me, dd, (R + 4) / 2), dd, R - 4, w, boom - show, nt);
                }
            }));
            steps.add(step(boom, (x, n) -> {
                for (int k = 0; k < count; k++) {
                    Vec3 dd = dirOf(off + k * TAU / count);
                    Chunky.blade(x.dim, ahead(me, dd, 5), ahead(me, dd, R), 2.2, fly, nt, 1.7);
                    // 칼날이 지나간 자리마다 솟음
                    for (int i = 0; i < 4; i++) {
                        Vec3 q = ahead(me, dd, 10 + i * 7);
                        Tasks.later(2 + i * 2, () -> Chunky.slab(x.dim, q, dd, 4.6, w * 0.85, 4.4, nt));
                    }
                }
                sound(x, snd(x, "ray"), me, 0.6, 2);
                play(x.dim, snd(x, "break"), me, 0.6, 1);
            }));
            steps.add(step(boom + 3, (x, n) -> {
                for (ServerPlayer p : targets(x)) {
                    for (int k = 0; k < count; k++) {
                        Vec3 dd = dirOf(off + k * TAU / count);
                        if (!Chunky.inSquare(p.position(), ahead(me, dd, (R + 4) / 2), dd, R - 4, w, 0.25)) continue;
                        double[] kk = knockIn(x, p, dd.x * 0.5, dd.z * 0.5);
                        bossHit(x, p, d.num("damage"), Opt.of("noSource", true, "knock", knock(kk[0], kk[1], 0.3)));
                        break;
                    }
                }
            }));
        }
        u.api.anim(u, "rays", null, ATK, "0");
        sound(u, snd(u, "light"), up(me, 20), 1.3, 1.6);
        u.api.cast(u, "rays", (int) Math.max(d.num("length"), hit + (volleys - 1) * gap + 14), steps);
        return true;
    }

    // ------------------------------------------------------------ 일식의 눈

    public static boolean gaze(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj d = u.def.obj("gaze");
        M m = mem(u);
        ServerPlayer t = farthest(u, list);
        if (t == null) return false;
        Vec3 dir = dirTo(feetOf(u), t.position());
        m.body.want = angOf(dir);
        Gaze g = new Gaze();
        g.from = now + (long) d.num("from");
        g.to = now + (long) d.num("to");
        g.who = t.getUUID();
        m.gaze = g;
        double R = arenaRadius(u);
        Chunky.square(u.dim, ahead(feetOf(u), dir, (R + 6) / 2), dir, R - 6, d.num("width"), (int) d.num("from"), night(u));
        u.api.anim(u, "gaze", null, ATK, "0");
        sound(u, snd(u, "void"), eyeAt(u), 0.7, 2);
        u.api.cast(u, "gaze", (int) d.num("length"), step((int) d.num("from"), (x, n) -> sound(x, "entity.warden.sonic_boom", eyeAt(x), 1.3, 1.6)));
        return true;
    }

    static void endGaze(M m) {
        if (m.gaze == null) return;
        if (m.gaze.beam != null) m.gaze.beam.remove();
        m.gaze = null;
    }

    static void gazeTick(Bosses.Unit u, long now) {
        M m = mem(u);
        Gaze g = m.gaze;
        if (g == null || now < g.from) return;
        Obj d = u.def.obj("gaze");
        if (now > g.to || u.cast == null || !"gaze".equals(u.cast.id)) {
            endGaze(m);
            return;
        }
        ServerPlayer t = BaldrActs.player(u, g.who);
        if (t == null || !targets(u).contains(t)) {
            t = farthest(u, targets(u));
            if (t != null) g.who = t.getUUID();
        }
        m.body.want = null;
        if (t != null) m.body.yaw = turnToward(m.body.yaw, angOf(dirTo(feetOf(u), t.position())), d.num("turn") * (m.phase >= 3 ? 1.25 : 1) * DEG);
        Vec3 f = feetOf(u);
        Vec3 dir = faceOf(u);
        double R = arenaRadius(u);
        // 숙인 자세의 눈 (앞 8 · 높이 18.4) → 바닥의 앞 8칸 → 원 끝
        Vec3 eye = new Vec3(f.x + dir.x * 8.0, f.y + 18.2, f.z + dir.z * 8.0);
        Vec3 near = ahead(f, dir, 9);
        Vec3 end = new Vec3(f.x + dir.x * R, f.y + 0.9, f.z + dir.z * R);
        if (g.beam == null) g.beam = Chunky.beam(u.dim, eye, end, d.num("width") * 0.55, night(u), (int) (g.to - now) + 6);
        else if (now % 2 == 0) g.beam.aim(eye, end, d.num("width") * (0.5 + 0.06 * (now / 2 % 2)), 2);
        if (now % 4 == 0) {
            for (double r = 12; r < R; r += 5) {
                Vec3 q = ahead(f, dir, r);
                u.dim.sendParticles(ParticleTypes.END_ROD, q.x, q.y + 0.4, q.z, 2, 0.6, 0.2, 0.6, 0.05);
            }
            play(u.dim, snd(u, "beam"), near, 1.8, 1);
        }
        if ((now - g.from) % (long) d.num("tick") == 0) {
            Vec3 mid = ahead(f, dir, (R + 6) / 2);
            Chunky.square(u.dim, mid, dir, R - 6, d.num("width") * 0.8, 6, night(u));
            for (ServerPlayer p : targets(u)) {
                if (Chunky.inSquare(p.position(), mid, dir, R - 6, d.num("width"), 0.2)) bossHit(u, p, d.num("damage"), Opt.of("noSource", true));
            }
        }
    }

    // ------------------------------------------------------------ 공허 손 (2페이즈)

    public static boolean hands(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj d = u.def.obj("hands");
        M m = mem(u);
        int hit = (int) d.num("hit");
        int gap = (int) d.num("gap");
        List<Bosses.Step> steps = new ArrayList<>();
        for (int w = 0; w < (int) d.num("waves"); w++) steps.add(step(hit + w * gap, (x, n) -> handsRound(x, d)));
        u.api.anim(u, "call", null, ATK, "0");
        sound(u, snd(u, "void"), up(feetOf(u), 24), 0.8, 1.6);
        m.body.want = null;
        u.api.cast(u, "hands", (int) Math.max(d.num("length"), hit + (d.num("waves") - 1) * gap + 10), steps);
        return true;
    }

    /** 사람마다 발밑 네모 (windup 틱) → 공허의 손톱 다섯이 솟아 오므림 */
    static void handsRound(Bosses.Unit u, Obj d) {
        M m = mem(u);
        int wu = (int) d.num("windup");
        double h = d.num("half");
        for (ServerPlayer t : targets(u)) {
            Vec3 c = new Vec3(t.getX(), u.center.y, t.getZ());
            Vec3 dir = dirTo(feetOf(u), c);
            Chunky.square(u.dim, c, dir, h * 2, h * 2, wu, true);
            Tasks.later(wu, () -> {
                if (!live(u, m) || m.ending) return;
                claws(u, c, dir, h);
                for (ServerPlayer p : targets(u)) {
                    if (!Chunky.inSquare(p.position(), c, dir, h * 2, h * 2, 0.25)) continue;
                    if (bossHit(u, p, d.num("damage"), Opt.of("noSource", true))) Status.root(p, (int) d.num("root"), BossKit.rootLabel(d.str("name")));
                }
            });
        }
        play(u.dim, "entity.warden.tendril_clicks", u.center, 0.6, 2);
    }

    static void claws(Bosses.Unit u, Vec3 c, Vec3 dir, double h) {
        for (int i = 0; i < 5; i++) {
            double a = angOf(dir) + TAU * i / 5;
            Vec3 o = dirOf(a);
            org.joml.Quaternionf lean = Chunky.yaw(o).rotateZ(0.25F);
            org.joml.Quaternionf shut = Chunky.yaw(o).rotateZ(0.95F);
            Display.BlockDisplay f = Chunky.put(u.dim, c, i % 2 == 0 ? Chunky.night() : Chunky.deep(), new Vec3(o.x * h * 0.8, -1.5, o.z * h * 0.8), 1.0, 3.0, 1.1, lean, 34, 13);
            Chunky.then(f, 1, Chunky.box(new Vec3(o.x * h * 0.8, 2.1, o.z * h * 0.8), 1.0, 4.6, 1.1, lean), 3);
            Chunky.then(f, 5, Chunky.box(new Vec3(o.x * h * 0.45, 2.0, o.z * h * 0.45), 0.95, 4.6, 1.05, shut), 4);
            Chunky.then(f, 22, Chunky.box(new Vec3(o.x * h * 0.45, -3.2, o.z * h * 0.45), 0.9, 4.6, 1.0, shut), 9);
        }
        play(u.dim, "entity.evoker_fangs.attack", c, 0.6, 1.4);
        u.dim.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y + 0.5, c.z, 24, h * 0.5, 0.4, h * 0.5, 0.08);
    }

    // ------------------------------------------------------------ 삼키는 해 (2페이즈)

    public static boolean pull(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj d = u.def.obj("pull");
        M m = mem(u);
        Vec3 f = feetOf(u);
        double R = d.num("radius");
        int hit = (int) d.num("hit");
        Vec3 face = faceOf(u);
        Chunky.square(u.dim, f, face, R * 2, R * 2, hit, true);
        // 머리 위의 검은 해 (네모) — 커지다가 내려침과 함께 떨어져 터짐
        Vec3 top = up(f, 33);
        Display.BlockDisplay sun = Chunky.put(u.dim, top, Chunky.dark(), Vec3.ZERO, 1, 1, 1, new org.joml.Quaternionf(), hit + 6, 15);
        Display.BlockDisplay rim = Chunky.put(u.dim, top, Chunky.nightRim(), Vec3.ZERO, 0.6, 1.2, 1.2, new org.joml.Quaternionf(), hit + 6, 15);
        org.joml.Quaternionf q = new org.joml.Quaternionf().rotateY(0.785F).rotateX(0.6F);
        org.joml.Quaternionf flat = Chunky.yaw(face);
        Chunky.then(sun, 4, Chunky.box(Vec3.ZERO, 9.6, 9.6, 9.6, q), 50);
        Chunky.then(rim, 4, Chunky.box(Vec3.ZERO, 8.2, 11, 11, q), 50);
        Chunky.then(sun, hit - 5, Chunky.box(new Vec3(0, -32, 0), 12, 3, 12, flat), 5);
        Chunky.then(rim, hit - 5, Chunky.box(new Vec3(0, -32.4, 0), 14, 2.2, 14, flat), 5);
        m.pullArt.add(sun);
        m.pullArt.add(rim);
        m.pullUntil = now + (long) d.num("to");
        u.api.anim(u, "pull", null, ATK, "0");
        sound(u, "entity.warden.sonic_charge", top, 0.5, 2);
        u.api.cast(u, "pull", (int) d.num("length"), step(hit, (x, n) -> {
            mem(x).pullUntil = 0;
            mem(x).pullArt.clear();
            for (ServerPlayer p : targets(x)) {
                if (!Chunky.inSquare(p.position(), f, face, R * 2, R * 2, 0.3)) continue;
                Vec3 away = dirTo(f, p.position());
                double[] kk = knockIn(x, p, away.x * 1.3, away.z * 1.3);
                bossHit(x, p, d.num("damage"), Opt.of("noSource", true, "knock", knock(kk[0], kk[1], 0.6)));
            }
            Chunky.wave(x.dim, up(f, 0.1), 3, R, 8, true);
            Chunky.debris(x.dim, f, 26, 12, Chunky.dark(), Chunky.night(), Chunky.nightRim());
            double a0 = angOf(face);
            for (int i = 0; i < 8; i++) {
                // 네모의 네 귀퉁이 · 네 변
                double k = i % 2 == 0 ? 0.72 : 0.72 * Math.sqrt(2);
                Chunky.pillar(x.dim, ahead(f, dirOf(a0 + TAU * i / 8), R * k), face, 6, 6, i % 2 == 0 ? 8 : 6, true);
            }
            sound(x, snd(x, "hit"), f, 0.5, 2);
            play(x.dim, "entity.warden.sonic_boom", f, 0.6, 1.4);
        }));
        return true;
    }

    static void endPull(M m) {
        m.pullUntil = 0;
        for (Display.BlockDisplay d : m.pullArt) FxDisplays.remove(d);
        m.pullArt.clear();
    }

    static void pullTick(Bosses.Unit u, long now) {
        M m = mem(u);
        Obj d = u.def.obj("pull");
        if (u.cast == null || !"pull".equals(u.cast.id)) {
            endPull(m); // 끊겼음 (빈틈 · 페이즈) — 머리 위의 검은 해를 거둠
            return;
        }
        if (m.pullUntil <= now) return;
        long from = m.pullUntil - (long) (d.num("to") - d.num("from"));
        if (now < from) return;
        Vec3 f = feetOf(u);
        if (now % 6 == 0) {
            for (ServerPlayer p : targets(u)) {
                double r = hdist(p.position(), f);
                if (r < 5) continue;
                Vec3 in = dirTo(p.position(), f);
                double k = d.num("force") * 6;
                Kit.knockback(p, in.x * k, in.z * k, 0.06);
            }
        }
        if (now % 2 == 0) {
            for (int i = 0; i < 8; i++) {
                double a = random() * TAU;
                double r = 12 + random() * 20;
                u.dim.sendParticles(ParticleTypes.REVERSE_PORTAL, f.x + Math.cos(a) * r, f.y + 0.6 + random() * 3, f.z + Math.sin(a) * r, 2, 0.2, 0.2, 0.2, 0.02);
            }
        }
    }

    // ------------------------------------------------------------ 페이즈

    /** 2 일식: 가슴을 움켜쥐고 떨다가 온몸이 먹힘 (burst 틱 — 텍스처 · 부서진 후광) */
    public static void awaken(Bosses.Unit u, long now) {
        M m = mem(u);
        Obj P = u.def.obj("phase2");
        m.pending = 0;
        u.cast = null;
        u.immune = true;
        int len = (int) P.num("awaken");
        int burst = (int) P.num("burst");
        Vec3 f = feetOf(u);
        u.api.anim(u, "awaken", null, ATK, "0");
        sound(u, snd(u, "dark"), f, 0.5, 2);
        for (int i = 0; i < burst; i += 6) {
            int ii = i;
            Tasks.later(i, () -> {
                if (live(u, m)) Chunky.debris(u.dim, up(f, 8 + ii * 0.2), 4, 5, Chunky.white(), Chunky.gold());
            });
        }
        u.api.cast(u, "awaken", len, step(burst, (x, n) -> {
            m.phase = 2;
            x.cdMult = P.num("cd");
            bodyTick(x);
            title(x, "§5§l일식", "");
            double R = arenaRadius(x);
            Chunky.wave(x.dim, up(f, 0.2), 3, R, 16, true);
            Chunky.debris(x.dim, up(f, 12), 40, 16, Chunky.white(), Chunky.gold(), Chunky.night(), Chunky.dark());
            sound(x, snd(x, "roar"), f, 0.6, 2);
            play(x.dim, snd(x, "break"), f, 0.5, 2);
            play(x.dim, "entity.wither.spawn", f, 1.2, 0.5);
        }), step(len - 2, (x, n) -> {
            x.immune = false;
            long t = Tasks.now();
            for (String id : List.of("hands", "pull")) m.next.put(id, t + (long) x.def.obj(id).num("first"));
            m.nextAttack = t + 16;
        }));
    }

    /** 3 한밤: 두 주먹으로 바닥을 부숨 → 칸이 꺼지기 시작 */
    public static void nightfall(Bosses.Unit u, long now) {
        M m = mem(u);
        Obj P = u.def.obj("phase3");
        m.pending = 0;
        u.cast = null;
        u.immune = true;
        int len = (int) P.num("intro");
        Vec3 f = feetOf(u);
        u.api.anim(u, "nightfall", null, ATK, "0");
        sound(u, snd(u, "roar"), f, 0.5, 2);
        u.api.cast(u, "nightfall", len, step((int) P.num("hit"), (x, n) -> {
            m.phase = 3;
            x.cdMult = P.num("cd");
            title(x, "§1§l한밤", "");
            double R = arenaRadius(x);
            Chunky.wave(x.dim, up(f, 0.2), 4, R, 14, true);
            Chunky.debris(x.dim, ahead(f, faceOf(x), 15), 36, 14, Chunky.deep(), Chunky.night(), Chunky.dark());
            for (int i = 0; i < 12; i++) {
                int k = i;
                Tasks.later(2 + i, () -> Chunky.pillar(x.dim, ahead(f, dirOf(TAU * k / 12), 20 + (k % 3) * 5), dirOf(TAU * k / 12), 5, 5, 8, true));
            }
            sound(x, snd(x, "hit"), f, 0.4, 2);
            play(x.dim, "entity.generic.explode", f, 0.5, 2);
        }), step(len - 2, (x, n) -> {
            x.immune = false;
            long t = Tasks.now();
            m.darkNext = t + 30;
            m.nextAttack = t + 16;
        }));
    }

    /** 3페이즈: dark.every 틱마다 칸 여럿이 꺼짐 (이웃 칸은 늘 남음 — 바둑판 한쪽에서만 고름) */
    static void darkTick(Bosses.Unit u, long now) {
        M m = mem(u);
        Obj D = u.def.obj("phase3").obj("dark");
        m.dark.removeIf(k -> {
            if (now < k.until()) return false;
            for (Display.BlockDisplay d : k.art()) FxDisplays.remove(d);
            return true;
        });
        if (m.phase >= 3 && !m.ending && now >= m.darkNext) {
            m.darkNext = now + (long) D.num("every");
            List<int[]> pool = new ArrayList<>();
            int par = rnd(0, 1);
            for (int[] c : cells(u)) if (Math.floorMod(c[0] + c[1], 2) == par) pool.add(c);
            Collections.shuffle(pool);
            int n = (int) Math.round(cells(u).size() * D.num("share"));
            int wu = (int) D.num("windup");
            int ticks = (int) D.num("ticks");
            double T = tile(u);
            for (int i = 0; i < Math.min(n, pool.size()); i++) {
                int[] c = pool.get(i);
                Vec3 at = cell(u, c[0], c[1]);
                Chunky.plate(u.dim, at, EAST, T, T, wu, true);
                List<Display.BlockDisplay> art = new ArrayList<>();
                Dark k = new Dark(c[0], c[1], at, now + wu, now + wu + ticks, art);
                m.dark.add(k);
                Tasks.later(wu, () -> {
                    if (!live(u, m) || m.ending) return;
                    org.joml.Quaternionf q = new org.joml.Quaternionf();
                    // 꺼진 칸: 검은 판 (둘레의 줄은 바닥 그대로) — 표시 하나
                    art.add(Chunky.put(u.dim, at, Chunky.dark(), new Vec3(0, 0.07, 0), T - 1.0, 0.1, T - 1.0, q, ticks, 0));
                    u.dim.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 0.4, at.z, 10, T * 0.3, 0.2, T * 0.3, 0.05);
                });
            }
            Tasks.later(wu, () -> play(u.dim, "block.deepslate.break", u.center, 0.5, 2));
        }
        if (now % (long) D.num("tick") != 0 || m.dark.isEmpty()) return;
        for (ServerPlayer p : targets(u)) {
            int[] c = cellOf(u, p.position());
            if (p.getY() > u.center.y + 1.4) continue;
            for (Dark k : m.dark) {
                if (k.i() != c[0] || k.j() != c[1] || now < k.from() || now >= k.until()) continue;
                if (bossHit(u, p, D.num("damage"), Opt.of("noSource", true))) m.darkHits++;
                break;
            }
        }
    }

    // ------------------------------------------------------------ 해가 삼켜짐 (제한 시간)

    public static long timeLeft(Bosses.Unit u, long now) {
        M m = mem(u);
        return m == null ? 0 : Math.max(0, m.limit - now);
    }

    static void enrageTick(Bosses.Unit u, long now) {
        M m = mem(u);
        Obj E = u.def.obj("enrage");
        long left = m.limit - now;
        if (ok(u.boss)) {
            u.boss.setBarTime(Math.max(0, left), left <= 1200);
            m.timer = u.boss.bossRow();
            if (now % 10 == 0) for (ServerPlayer p : BossKit.audience(u)) u.boss.holdBarFor(p, 25);
        }
        for (Double w : E.numbersOrNull("warn")) {
            long wt = Math.round(w);
            if (left <= wt && left > wt - 20 && m.warned.add(wt)) {
                BossKit.hintSay(u, "§e[보스] §f해가 삼켜질 때까지 §e" + clock(wt) + "§f — 넘기면 전당 위 모두 즉사합니다");
                play(u.dim, snd(u, "bell"), feetOf(u), 0.6, 1);
            }
        }
        if (left > 0 && left <= 200 && left % 20 == 0) {
            title(u, "§4§l" + (left / 20), "");
            play(u.dim, snd(u, "tick"), feetOf(u), 0.5, 1.2);
        }
        if (left <= 0 && now >= m.collapseAt) {
            m.collapseAt = now + (long) E.num("every");
            eclipse(u, now);
        }
    }

    /** 해가 삼켜짐: 검은 네모 해가 내려와 전당을 덮음 → 모두 즉사 */
    public static void eclipse(Bosses.Unit u, long now) {
        int wu = (int) u.def.obj("enrage").num("windup");
        clearAll(u);
        u.cast = null;
        u.immune = true;
        u.api.anim(u, "eclipse", null, ATK, "0");
        sound(u, snd(u, "dark"), u.center, 0.4, 2);
        double R = arenaRadius(u);
        Vec3 top = up(u.center, 60);
        Display.BlockDisplay sun = Chunky.put(u.dim, top, Chunky.dark(), Vec3.ZERO, 20, 20, 20, new org.joml.Quaternionf(), wu + 20, 15);
        Chunky.then(sun, 2, Chunky.box(new Vec3(0, -48, 0), R * 2.2, 30, R * 2.2, new org.joml.Quaternionf()), wu - 2);
        u.api.cast(u, "eclipse", wu + 20, step(wu, (x, n) -> {
            for (ServerPlayer p : fighters(x)) Status.kill(p, x.boss);
            play(x.dim, "entity.warden.sonic_boom", x.center, 0.4, 2);
        }), step(wu + 16, (x, n) -> x.immune = false));
    }

    static void clearAll(Bosses.Unit u) {
        M m = mem(u);
        if (m == null) return;
        endGaze(m);
        endPull(m);
        for (Dark k : m.dark) for (Display.BlockDisplay d : k.art()) FxDisplays.remove(d);
        m.dark.clear();
        m.darkNext = NEVER;
        BaldrActs.clear(u);
    }

    // ------------------------------------------------------------ 패턴 고르기

    static void after(Bosses.Unit u, String id, long now) {
        M m = mem(u);
        Obj d = u.def.obj(id);
        m.next.put(id, now + (long) Js.round(d.num("every") * u.cdMult));
        double[] gap = pair(m.phase >= 3 ? u.def.obj("phase3") : m.phase == 2 ? u.def.obj("phase2") : u.def, "gap");
        long end = u.cast != null ? u.cast.until : now;
        m.nextAttack = end + (long) (gap[0] + random() * (gap[1] - gap[0]));
    }

    static boolean ready(M m, String id, long now) {
        return now >= m.next.getOrDefault(id, 0L);
    }

    static boolean run(Bosses.Unit u, String id, long now, List<ServerPlayer> list) {
        return switch (id) {
            case "slam" -> slam(u, now, list);
            case "sweep" -> sweep(u, now, list);
            case "tiles" -> tiles(u, now, list);
            case "rays" -> rays(u, now, list);
            case "gaze" -> gaze(u, now, list);
            case "hands" -> hands(u, now, list);
            case "pull" -> pull(u, now, list);
            default -> false;
        };
    }

    static boolean forced(Bosses.Unit u, String id, long now, List<ServerPlayer> list) {
        M m = mem(u);
        boolean r = switch (id) {
            case "awaken" -> {
                awaken(u, now);
                yield true;
            }
            case "nightfall" -> {
                nightfall(u, now);
                yield true;
            }
            case "eclipse" -> {
                eclipse(u, now);
                yield true;
            }
            case "finale" -> {
                List<ServerPlayer> ts = targets(u);
                BaldrStory.finale(u, ts.isEmpty() ? null : ts.get(0));
                yield true;
            }
            default -> BaldrActs.COOPS.contains(id) ? BaldrActs.startCoop(u, id, now) : run(u, id, now, list);
        };
        if (r && PATTERNS.contains(id)) {
            after(u, id, now);
            m.lastPattern = id;
        }
        return r;
    }

    /** 영상 boss:baldr (1페이즈) · boss:baldr:more (일식부터 끝까지). 찍는 사람이 하나뿐이라 협동의 동료 몫은 저절로 ({@link BaldrActs#demo}) */
    public static final List<String> DEMO = List.of("slam", "tiles", "oath", "sweep", "rays", "mirror", "gaze", "noon", "slam", "ship");
    public static final List<String> DEMO_MORE = List.of("awaken", "hands", "hodr", "pull", "rings", "tiles", "nightfall", "slam", "rays", "finale");

    /** 영상 scene:raid_baldr (엔드의 전당에서 처음부터 끝까지) */
    public static final List<String> DEMO_RAID = List.of("slam", "tiles", "rays", "oath", "ship", "awaken", "sweep", "pull", "nightfall", "slam", "finale");
    /** 영상 scene:raid_baldr_acts: 나머지 협동 넷 (빛 잇기 · 정오의 심판 · 눈먼 형제 · 드라우프니르) 과 눈 · 손 */
    public static final List<String> DEMO_RAID_ACTS = List.of("sweep", "mirror", "noon", "gaze", "awaken", "hodr", "hands", "rings");

    static boolean demoPick(Bosses.Unit u, M m, long now, List<ServerPlayer> list) {
        if (now < m.nextAttack || u.cast != null || BaldrActs.coopActive(u)) return false;
        if (m.filmHome == null) {
            List<ServerPlayer> ts0 = targets(u);
            if (!ts0.isEmpty()) m.filmHome = ts0.get(0).position();
        } else {
            for (ServerPlayer p : targets(u)) if (hdist(p.position(), m.filmHome) > 6 && !Status.isRooted(p)) BossKit.teleport(p, m.filmHome, feetOf(u));
        }
        String id = m.demo.poll();
        if (id == null) {
            m.demo = null;
            return false;
        }
        boolean ok = forced(u, id, now, list);
        mmorpg.fabric.Mmorpg.LOG.info("[vanilla-probe] baldr demo {} {} tick {}", id, ok, now);
        if (ok) BaldrActs.demo(u, id);
        if (ok) demoCam.accept(id);
        m.nextAttack = (u.cast != null ? u.cast.until : now) + 34;
        return ok;
    }

    @Override
    public boolean pick(Bosses.Unit u, long now, List<ServerPlayer> list) {
        M m = mem(u);
        if (m == null || m.ending || m.kneeling || now < m.staggerUntil) return false;
        String f = forceNext;
        if (f != null) {
            forceNext = null;
            return forced(u, f, now, list);
        }
        if (BaldrActs.guarding(u)) return BaldrActs.guardPick(u, now);
        if (m.pending > 0 && !BaldrActs.coopActive(u)) {
            if (m.pending == 2) awaken(u, now);
            else nightfall(u, now);
            return true;
        }
        if (m.demo != null) return demoPick(u, m, now, list);
        if (BaldrActs.coopPick(u, now)) return true;
        if (now < m.nextAttack || BaldrActs.holds(u)) return false;
        ServerPlayer t = nearest(u, list, 999);
        if (t == null) return false;
        double d = hdist(t.position(), feetOf(u));
        List<String> ids = new ArrayList<>();
        List<Double> ws = new ArrayList<>();
        java.util.function.BiConsumer<String, Double> add = (id, w) -> {
            if (ready(m, id, now) && BaldrActs.allows(u, id)) {
                ids.add(id);
                ws.add(w);
            }
        };
        if (d <= u.def.obj("slam").num("reach")) add.accept("slam", 3.0);
        if (d <= u.def.obj("sweep").num("reach") + 2) add.accept("sweep", 2.4);
        add.accept("tiles", 1.8);
        add.accept("rays", 1.6);
        add.accept("gaze", 1.3);
        if (m.phase >= 2) {
            add.accept("hands", 1.9);
            add.accept("pull", 1.2);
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
                return true;
            }
            ids.remove(i);
            ws.remove(i);
        }
        m.nextAttack = now + 6;
        return false;
    }

    // ------------------------------------------------------------ 모듈

    @Override
    public void start(Bosses.Enc enc) {
        long now = Tasks.now();
        Obj d = enc.def;
        Vec3 c = enc.center;
        M m = new M();
        m.raid = true;
        Vec3 p = enc.starter != null && !enc.starter.isRemoved() ? enc.starter.position() : new Vec3(c.x, c.y, c.z + 10);
        m.body.x = c.x;
        m.body.z = c.z;
        m.body.yaw = angOf(dirTo(c, p));
        m.t0 = now;
        m.limit = now + (long) d.obj("enrage").num("limit");
        m.collapseAt = m.limit;
        for (String id : PATTERNS) m.next.put(id, now + ARRIVE + (long) d.obj(id).numOr("first", 30));
        m.nextAttack = now + ARRIVE + 20;
        enc.mem = m;
        for (Bosses.Unit u : enc.units) u.mem = m;
        enc.meleeAt = NEVER;
        place(enc);
        bodyTick(enc);
        BaldrActs.start(enc, m, now);
        if (Bosses.filmDemo) {
            m.demo = new ArrayDeque<>(demoList != null ? demoList : demoMore ? DEMO_MORE : DEMO);
            if (demoMore && ok(enc.boss)) enc.boss.setHealth(enc.boss.getMaxHealth() * 0.6F);
        }
        // 등장: 바닥에서 솟아 웅크린 채 후광이 모이고 눈이 켜짐 (무적)
        enc.immune = true;
        enc.api.anim(enc, "spawn", null, ATK, "0");
        Vec3 at = feetOf(enc);
        Chunky.debris(enc.dim, at, 24, 9, Chunky.white(), Chunky.deep(), Chunky.gold());
        sound(enc, snd(enc, "stone"), at, 0.4, 2);
        sound(enc, "entity.iron_golem.damage", at, 0.4, 2);
        enc.api.cast(enc, "arrive", ARRIVE, step(36, (x, n) -> {
            sound(x, snd(x, "light"), up(at, 18), 0.6, 2);
            Chunky.wave(x.dim, up(at, 0.1), 3, 16, 14, false);
        }), step(ARRIVE - 4, (x, n) -> x.immune = false));
        enrageTick(enc, now);
    }

    @Override
    public void tick(Bosses.Enc enc, long now, List<ServerPlayer> list) {
        Bosses.Unit u = enc;
        M m = mem(enc);
        if (!u.alive || !ok(u.boss) || m == null) return;
        if (!m.ending) enrageTick(u, now);
        if (!enc.alive || Bosses.encounterAt(enc.a) != enc) return;
        if (m.ending) {
            standTick(u);
            return;
        }
        staggerTick(u, now);
        gazeTick(u, now);
        pullTick(u, now);
        darkTick(u, now);
        BaldrActs.tick(u, now);
        if (u.cast != null || m.kneeling || BaldrActs.guarding(u) || BaldrActs.coopActive(u)) standTick(u);
        else {
            m.body.want = null;
            driveTick(u, now, list != null ? list : targets(u));
        }
        bodyTick(u);
        ambientTick(u, now);
    }

    static void ambientTick(Bosses.Unit u, long now) {
        M m = mem(u);
        Vec3 f = feetOf(u);
        if (now % 6 == 0) {
            u.dim.sendParticles(m.phase >= 2 ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.END_ROD, f.x, f.y + 14, f.z, m.phase >= 2 ? 6 : 2, 4, 6, 4, 0.01);
        }
        // 네모 테: 방패 = 몸에 붙은 금 테 · 빈틈 = 바깥으로 퍼지는 테
        if (now < m.shieldUntil && now % 12 == 0) Chunky.wave(u.dim, up(f, 0.1), 5.5, 6, 10, false);
        if (m.kneeling && now % 16 == 0) Chunky.wave(u.dim, up(f, 0.1), 6.5, 10, 12, false);
    }

    @Override
    public Bosses.Hurt hurt(Bosses.Unit u, ServerPlayer p, double amount, Bosses.Hit h) {
        M m = mem(u);
        if (m == null) return null;
        if (m.ending || BaldrActs.guarding(u)) return Bosses.Hurt.of(0);
        long now = Tasks.now();
        BaldrActs.heard(u, p);
        double a = amount;
        String mark = null;
        if (now < m.staggerUntil && m.bonus > 0) {
            a *= 1 + m.bonus;
            mark = STAG_MARK;
        }
        if (now < m.shieldUntil) a *= 1 - m.shield;
        // 페이즈를 건너뛰지 않게: 협동 기믹 동안 (다음 페이즈가 미뤄진 동안) 은 그 페이즈의 바닥 체력 밑으로 내려가지 않음
        double floor = m.phase == 1 ? u.def.obj("phase2").num("at") - 0.1 : m.phase == 2 ? u.def.obj("phase3").num("at") - 0.08 : 0;
        if (floor > 0 && ok(u.boss)) a = Math.min(a, Math.max(0, u.boss.getHealth() - u.boss.getMaxHealth() * floor));
        // 마지막 일격: 체력 1 에서 멈추고 끝 연출 (끝나면 처치)
        if (ok(u.boss) && u.boss.getHealth() - a <= 1) {
            double left = u.boss.getHealth() - 1;
            BaldrStory.finale(u, p);
            return Bosses.Hurt.of(Math.max(0, left));
        }
        if (a == amount && mark == null) return null;
        return mark != null ? Bosses.Hurt.of(a, mark) : Bosses.Hurt.of(a);
    }

    @Override
    public void afterHurt(Bosses.Unit u, ServerPlayer p, double amount, double left) {
        M m = mem(u);
        if (m == null || m.ending) return;
        double r = u.api.ratio(u);
        if (m.phase == 1 && r <= u.def.obj("phase2").num("at")) m.pending = 2;
        else if (m.phase == 2 && r <= u.def.obj("phase3").num("at")) m.pending = 3;
    }

    @Override
    public void propHit(Bosses.Enc enc, Entity prop, ServerPlayer p, double amount, double left) {
        if (mem(enc) != null && p != null) BaldrActs.propHit(enc, prop, p);
    }

    @Override
    public boolean farOk(Bosses.Unit u, long now) {
        M m = mem(u);
        return m != null && !m.ending && u.cast == null && !m.kneeling && now < m.limit && !BaldrActs.coopActive(u);
    }

    /** 원거리 견제 (해 조각): 오른손으로 튕김 */
    @Override
    public Vec3 farFrom(Bosses.Unit u, Obj style) {
        M m = mem(u);
        if (m == null || !ok(u.boss)) return null;
        u.api.anim(u, "flick", null, "rpg_far", "0");
        return up(ahead(feetOf(u), faceOf(u), 12), 12);
    }

    @Override
    public void fogCleared(Bosses.Enc enc, ServerPlayer p) {
        if (enc.mem != null && enc.mem.fog != null) enc.mem.fog.remove(p.getUUID());
    }

    @Override
    public void dying(Bosses.Enc enc) {
        M m = mem(enc);
        if (m == null) return;
        clearAll(enc);
        // 끝 연출이 몸을 이미 빛으로 흩었음
        if (m.ending) {
            if (ok(enc.boss)) enc.boss.setInvisible(true);
            return;
        }
        if (ok(enc.boss)) enc.api.anim(enc, "die", null, "die", "0");
        play(enc.dim, snd(enc, "death"), feetOf(enc), 0.5, 2);
    }

    @Override
    public List<String> killNote(Bosses.Enc enc) {
        M m = mem(enc);
        if (m == null) return null;
        return List.of("§e처치 시간 §f" + clock(Tasks.now() - m.t0) + " §7/ 제한 " + clock((long) enc.def.obj("enrage").num("limit")));
    }

    @Override
    public void end(Bosses.Enc enc) {
        M m = mem(enc);
        if (m == null) return;
        clearAll(enc);
        BaldrStory.end(m);
    }
}
