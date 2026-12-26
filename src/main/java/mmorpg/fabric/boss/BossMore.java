package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.BossKit.fighters;
import static mmorpg.fabric.boss.BossKit.hdist;
import static mmorpg.fabric.boss.BossKit.random;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mmorpg.core.Js;
import mmorpg.core.Obj;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.vanilla.RigActor;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-26 필드 보스 덧붙임 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘" → 카드: 필드 보스 열 모두 · 보스마다 2개씩 ·
 * 필드를 덮는 큰 광역기 + 헬처럼 규칙 있는 기믹 · 보스마다 새 모션 · 싸움터 연출도). 보스마다 {@link Add} 하나 (More*.java) — 큰 광역기 · 규칙 있는 기믹.
 * 수치는 규칙 BOSSES.&lt;키&gt;.more.&lt;이름&gt; (every · first · from) · 2단계 문턱 more.phase (기본 0.5).
 * 2026-12-26 싸움터 배경 (하늘 · 먼 그림자 · 유령선 · 똬리 · 균열 …) 은 모두 뺌 (사용자 "배경은 다 지우자 너무 짜친다") — 기믹이 쓰는 그림 (하늘의 별자리 · 해 · 달 …) 만 남음.
 * <p>
 * 엔진 ({@link Bosses}) 이 모듈 훅 곁에서 부름: {@link #start} (싸움 시작 뒤) · {@link #tick} (모듈 틱 뒤) · {@link #pick} (모듈 pick 앞 — 그 마리에게 틀이 없을 때) ·
 * {@link #end} (쓰러질 때 · 치울 때) · {@link #propHit} / {@link #propDied} (덧붙임이 세운 맞는 소품). 헬은 BossHelMore 가 따로 맡음 (여기에 없음).
 * 화면은 흔들지 않음 (사용자 "화면 흔들림은 넣지마 멀미나"). 패턴 안내 글자는 BossKit.hint* 로만 (BOSS_HINTS), 카운트는 숫자만.
 */
public final class BossMore {
    private BossMore() {}

    /** 영상 (VanillaProbe boss:&lt;키&gt;:more): 이 키의 싸움은 덧붙임을 차례로 (Add.demo) — 끝나면 null */
    public static volatile String demo;
    /** 시험이 끔 (다른 보스 시험 — 덧붙임이 끼어들지 않게) */
    public static volatile boolean enabled = true;

    static final Map<String, Add> ADDS = new LinkedHashMap<>();

    static {
        reg(new MoreScarecrow());
        reg(new MoreScorpions());
        reg(new MoreKraken());
        reg(new MoreWorm());
        reg(new MoreJormungandr());
        reg(new MoreNidhogg());
        reg(new MoreSkoll());
        reg(new MoreYmir());
        reg(new MoreSurtr());
        reg(new MoreVoidKnight());
    }

    static void reg(Add a) {
        ADDS.put(a.key(), a);
    }

    public static Add add(String key) {
        return ADDS.get(key);
    }

    /** 보스마다 덧붙임 */
    public interface Add {
        /** 보스 키 (BOSSES) */
        String key();

        /** 기믹 이름 (규칙 more.&lt;이름&gt;) — 고르는 차례 */
        List<String> ids();

        /** 영상 차례 (기믹 이름 · "stage2" = 2단계로) */
        default List<String> demo() {
            List<String> out = new ArrayList<>(ids());
            out.add("stage2");
            out.addAll(ids());
            return out;
        }

        /** 모듈 상태로 보아 기믹을 시작해도 되는지 (모듈의 큰 패턴 · 갇힌 사람 · 땅속 …) */
        default boolean free(Bosses.Unit u, State s) {
            return true;
        }

        /** 시험이 모듈 패턴을 시킨 채 (forceNext) — 끼어들지 않음 */
        default boolean forced() {
            return false;
        }

        /** 이 마리가 그 기믹을 쓸 수 있는지 (여러 마리 보스) */
        default boolean unitOk(Bosses.Unit u, String id) {
            return true;
        }

        /** 시작: 걸리는 틱 (0 = 시작하지 않음 — 조금 뒤 다시) */
        int start(Bosses.Unit u, String id, State s, long now, List<ServerPlayer> list);

        /** 매 틱 (진행 중인 기믹) */
        default void tick(Bosses.Enc enc, State s, long now) {}

        /** 끝 (쓰러짐 · 치움 — 한 번만 부름) */
        default void end(Bosses.Enc enc, State s) {}

        default boolean propHit(Bosses.Enc enc, State s, Entity prop, ServerPlayer p, double amount, double left) {
            return false;
        }

        default boolean propDied(Bosses.Enc enc, State s, Entity prop, ServerPlayer p) {
            return false;
        }
    }

    /** 싸움 하나의 덧붙임 기억 (Bosses.Enc.more) */
    public static final class State {
        public final Add add;
        public final Bosses.Enc enc;
        public final Obj cfg;
        public final long t0;
        public final Map<String, Long> next = new HashMap<>();
        final List<Later> later = new ArrayList<>();
        /** 끝에 치울 것: 효과 · 엔티티 (배우 · 글자) · 군중 · 블록 */
        public final List<Vfx.Fx> fxs = new ArrayList<>();
        public final List<Entity> ents = new ArrayList<>();
        public final List<RigActor> rigs = new ArrayList<>();
        public final ArenaEdits edits = new ArenaEdits();
        /** 덧붙임이 세운 맞는 소품 (엔진 소품 — propHit 을 이쪽으로) */
        public final Set<Entity> props = new HashSet<>();
        public final Set<String> told = new HashSet<>();
        public String last;
        public long busyUntil;
        public boolean phase2;
        public boolean ended;
        public ArrayDeque<String> demo;
        public long demoNext;
        /** 영상: 찍는 사람이 설 곳 (기믹마다 되돌림 — 끌려가거나 밀려 카메라 밖으로 나가지 않게) */
        public Vec3 filmHome;
        public float filmYaw;
        /** 보스마다 진행 중인 기믹 */
        public Object data;

        State(Add add, Bosses.Enc enc, Obj cfg, long now) {
            this.add = add;
            this.enc = enc;
            this.cfg = cfg;
            this.t0 = now;
        }

        public Obj d(String id) {
            return cfg.obj(id);
        }
    }

    record Later(long at, Bosses.Unit u, Bosses.StepFn fn) {}

    public static State st(Bosses.Unit u) {
        return u == null || u.enc == null ? null : u.enc.more;
    }

    /** 틀 밖의 일: dt 틱 뒤 fn (덧붙임 틱이 부름 — 싸움이 끝나면 버림) */
    public static void later(Bosses.Unit u, int dt, Bosses.StepFn fn) {
        State s = st(u);
        if (s != null && !s.ended) s.later.add(new Later(Tasks.now() + Math.max(0, dt), u, fn));
    }

    // ------------------------------------------------------------ 시험

    /** 덧붙임 기억 (없으면 null) */
    public static State state(Bosses.Enc enc) {
        return enc == null ? null : enc.more;
    }

    /** 기믹을 바로 시작 (때 · 모듈 상태를 보지 않음): 걸리는 틱 (0 = 시작하지 않음) */
    public static int force(Bosses.Enc enc, String id) {
        State s = enc.more;
        if (s == null) return 0;
        return startOne(enc, s, id, Tasks.now(), fighters(enc));
    }

    /** 스스로 고르지 않게 (시험이 부르는 것만) */
    public static void hush(Bosses.Enc enc) {
        State s = enc.more;
        if (s != null) s.next.replaceAll((k, v) -> Long.MAX_VALUE / 4);
    }

    // ------------------------------------------------------------ 엔진 훅

    /** 싸움 시작 (모듈 start 뒤) */
    static void start(Bosses.Enc enc) {
        Add a = ADDS.get(enc.key);
        Obj cfg = enc.def.objOrNull("more");
        if (a == null || cfg == null || !enabled) return;
        long now = Tasks.now();
        State s = new State(a, enc, cfg, now);
        enc.more = s;
        for (String id : a.ids()) {
            Obj d = cfg.objOrNull(id);
            if (d != null) s.next.put(id, now + (long) d.numOr("first", 600));
        }
        if (Bosses.filmDemo && enc.key.equals(demo)) {
            s.demo = new ArrayDeque<>(a.demo());
            s.demoNext = now + 60;
            if (enc.starter != null && !enc.starter.isRemoved()) {
                s.filmHome = enc.starter.position();
                s.filmYaw = enc.starter.getYRot();
            }
        }
    }

    /** 매 틱 (모듈 틱 뒤) */
    static void tick(Bosses.Enc enc, long now, List<ServerPlayer> list) {
        State s = enc.more;
        if (s == null || s.ended) return;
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
                    l.fn().run(l.u(), now);
                } catch (RuntimeException e) {
                    Mmorpg.LOG.warn("[mmorpg] boss more later " + enc.key, e);
                }
                if (s.ended) return;
            }
        }
        if (!s.phase2 && s.demo == null && encRatio(enc) <= s.cfg.numOr("phase", 0.5)) phase(enc, s);
        try {
            s.add.tick(enc, s, now);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] boss more tick " + enc.key, e);
        }
    }

    /** 싸움의 남은 체력 비율 (여러 마리면 마리들의 평균 — 쓰러진 마리는 0) */
    static double encRatio(Bosses.Enc enc) {
        if (enc.units.size() <= 1 || enc.units.contains(enc)) return Bosses.ratio(enc);
        double sum = 0;
        for (Bosses.Unit u : enc.units) sum += Bosses.ratio(u);
        return sum / enc.units.size();
    }

    static void phase(Bosses.Enc enc, State s) {
        s.phase2 = true;
    }

    /** 기믹 고르기 (모듈 pick 앞 — 그 마리에게 틀이 없을 때): 시작했으면 true */
    static boolean pick(Bosses.Unit u, long now, List<ServerPlayer> list) {
        State s = st(u);
        if (s == null || s.ended || !enabled || s.add.forced()) return false;
        if (s.demo != null) return demoPick(u, s, now, list);
        if (now < s.busyUntil || !s.add.free(u, s)) return false;
        double r = Bosses.ratio(u);
        String chosen = null;
        for (String id : s.add.ids()) {
            Obj d = s.cfg.objOrNull(id);
            if (d == null || !s.add.unitOk(u, id) || r > d.numOr("from", 1.01)) continue;
            Long at = s.next.get(id);
            if (at == null || now < at) continue;
            // 둘 다 때가 됐으면 지난번과 다른 것
            if (chosen == null || id.equals(s.last) == false && chosen.equals(s.last)) chosen = id;
        }
        if (chosen == null) return false;
        int dur = startOne(u, s, chosen, now, list);
        Obj d = s.cfg.obj(chosen);
        if (dur <= 0) {
            s.next.put(chosen, now + 40);
            return false;
        }
        s.next.put(chosen, now + Math.max(40, (long) (every(d) * Math.max(0.1, u.cdMult))));
        return true;
    }

    static int startOne(Bosses.Unit u, State s, String id, long now, List<ServerPlayer> list) {
        int dur;
        try {
            dur = s.add.start(u, id, s, now, list);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] boss more start " + s.enc.key + " " + id, e);
            dur = 0;
        }
        if (dur > 0) {
            s.last = id;
            s.busyUntil = now + dur + (long) s.cfg.numOr("gap", 60);
            Mmorpg.LOG.info("[boss-more] {} {} start · {} ticks", s.enc.key, id, dur);
        }
        return dur;
    }

    /** 영상: 차례대로 (틀이 없을 때) */
    static boolean demoPick(Bosses.Unit u, State s, long now, List<ServerPlayer> list) {
        if (now < s.demoNext) return false;
        String id = s.demo.peek();
        if (id == null) {
            s.demo = null;
            return false;
        }
        if (id.equals("stage2")) {
            s.demo.poll();
            s.phase2 = false;
            phase(s.enc, s);
            Mmorpg.LOG.info("[vanilla-probe] more demo {} stage2 true tick {}", s.enc.key, now);
            s.demoNext = now + 60;
            return false;
        }
        if (!s.add.unitOk(u, id) || !s.add.free(u, s)) return false;
        s.demo.poll();
        if (s.filmHome != null) {
            for (ServerPlayer p : fighters(u)) {
                if (hdist(p.position(), s.filmHome) < 1.5) continue;
                p.teleportTo(p.level(), s.filmHome.x, s.filmHome.y, s.filmHome.z, java.util.Set.of(), s.filmYaw, 0F, true);
                mmorpg.fabric.skill.Kit.launch(p, 0, 0, 0);
            }
        }
        int dur = startOne(u, s, id, now, list);
        Mmorpg.LOG.info("[vanilla-probe] more demo {} {} {} tick {}", s.enc.key, id, dur > 0, now);
        s.demoNext = now + Math.max(40, dur) + (long) s.cfg.numOr("demoGap", 70);
        if (s.demo.isEmpty()) s.demo = null;
        return dur > 0;
    }

    /** 끝 (쓰러짐 · 치움): 한 번만 */
    static void end(Bosses.Enc enc) {
        State s = enc.more;
        if (s == null || s.ended) return;
        s.ended = true;
        s.later.clear();
        try {
            s.add.end(enc, s);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] boss more end " + enc.key, e);
        }
        for (Vfx.Fx f : s.fxs) {
            try {
                f.end();
            } catch (RuntimeException ignored) {
                // 이미 끝남
            }
        }
        s.fxs.clear();
        for (Entity e : s.ents) if (!e.isRemoved()) e.discard();
        s.ents.clear();
        for (RigActor r : s.rigs) {
            try {
                r.remove();
            } catch (RuntimeException ignored) {
                // 이미 치움
            }
        }
        s.rigs.clear();
        for (Entity e : new ArrayList<>(s.props)) Bosses.dropProp(enc, e);
        s.props.clear();
        s.edits.restore(enc.dim);
    }

    static boolean propHit(Bosses.Enc enc, Entity prop, ServerPlayer p, double amount, double left) {
        State s = enc.more;
        if (s == null || s.ended || !s.props.contains(prop)) return false;
        try {
            return s.add.propHit(enc, s, prop, p, amount, left);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] boss more prop " + enc.key, e);
            return true;
        }
    }

    static boolean propDied(Bosses.Enc enc, Entity prop, ServerPlayer p) {
        State s = enc.more;
        if (s == null || s.ended || !s.props.contains(prop)) return false;
        try {
            return s.add.propDied(enc, s, prop, p);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] boss more prop died " + enc.key, e);
            return true;
        }
    }

    // ------------------------------------------------------------ 도우미

    static final double TAU = Math.PI * 2;
    static final Vec3 UP = new Vec3(0, 1, 0);

    /** 재사용 대기 (설정 every — 수 하나 또는 [최소, 최대]) */
    static double every(Obj d) {
        if (d.get("every") instanceof List<?>) {
            List<Double> range = d.numbersOrNull("every");
            if (range.size() >= 2) return range.get(0) + random() * (range.get(1) - range.get(0));
            if (range.size() == 1) return range.get(0);
        }
        return d.numOr("every", 600);
    }

    /** 처음 나오는 기믹은 규칙을 알림 (싸움마다 한 번 — BOSS_HINTS.chat 일 때만 보임) */
    static void explain(Bosses.Unit u, String id, String text) {
        State s = st(u);
        if (s == null || !s.told.add(id)) return;
        BossKit.hintSay(u, text);
    }

    static double arenaR(Bosses.Unit u) {
        return Arena.arenaSize(u.enc.a).radius();
    }

    /** 필드 바닥 (발 높이) */
    static Vec3 floor(Bosses.Unit u, double x, double z) {
        return new Vec3(x, u.enc.center.y, z);
    }

    static Vec3 up(Vec3 v, double dy) {
        return new Vec3(v.x, v.y + dy, v.z);
    }

    static Vec3 add(Vec3 a, Vec3 d, double k) {
        return new Vec3(a.x + d.x * k, a.y + d.y * k, a.z + d.z * k);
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

    /** 가로 오른쪽 (dir 을 볼 때) */
    static Vec3 rightOf(Vec3 dir) {
        return new Vec3(-dir.z, 0, dir.x);
    }

    /** 모델 +X = n (가로) · +Y = 위 · +Z = n × 위 */
    static Quaternionf yawRot(Vec3 n) {
        Vec3 x = new Vec3(n.x, 0, n.z).normalize();
        Vec3 z = x.cross(UP).normalize();
        return Vfx.basis(x, UP, z);
    }

    /** 무리의 가운데 (없으면 fallback) */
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

    /** 사람들 반대쪽 (가운데에서) — 사람이 가운데에 모였으면 아무 쪽 */
    static Vec3 awayFromParty(Bosses.Unit u) {
        Vec3 c = u.enc.center;
        Vec3 cen = centroid(fighters(u), c);
        return hdist(cen, c) < 1.5 ? dirOf(random() * TAU) : dirTo(cen, c);
    }

    /** 발이 땅에서 떴는지 (뛰기 · 낙하) — 바닥 높이 floorY 기준 */
    static boolean airborne(ServerPlayer p, double floorY) {
        return !p.onGround() && p.getY() - floorY > 0.35;
    }

    /** 맞히기 (가로로 kx · kz 밀고 lift 띄움 — 필드 밖으로는 밀지 않음) */
    static boolean hit(Bosses.Unit u, ServerPlayer p, double damage, double kx, double kz, double lift) {
        Vec3 c = u.enc.center;
        double R = arenaR(u);
        // 담장 가까이에서는 바깥으로 밀지 않음
        double ox = p.getX() - c.x;
        double oz = p.getZ() - c.z;
        double r = Math.hypot(ox, oz);
        if (r > R - 3 && r > 1e-6 && kx * ox + kz * oz > 0) {
            double k = (kx * ox + kz * oz) / (r * r);
            kx -= ox * k;
            kz -= oz * k;
        }
        return BossKit.bossHit(u, p, damage, Opt.of("knock", BossKit.knock(kx, kz, lift)));
    }

    /** 맞히기 + 효과 (id · 틱) */
    static boolean hitFx(Bosses.Unit u, ServerPlayer p, double damage, String effect, int ticks, int amp) {
        return BossKit.bossHit(u, p, damage, Opt.of("effect", BossKit.effect(effect, ticks, amp)));
    }

    /** 고리 예고 (r0 ~ r1): 바깥 · 안 테두리 + 그 사이 판 (가로 격자) */
    static void ringMarks(ServerLevel dim, Vec3 c, double r0, double r1, int ticks, double[] color) {
        double life = Math.max(0.1, ticks / 20.0);
        double step = 1.6;
        for (double r = r0 + step / 2; r <= r1; r += step) {
            int n = Math.max(6, (int) Math.ceil(TAU * r / step));
            for (int i = 0; i < n; i++) {
                double a = TAU * i / n;
                mmorpg.fabric.skill.SkillFx.fx(dim, "rpg:tele_fill", new Vec3(c.x + Math.cos(a) * r, c.y + 0.07, c.z + Math.sin(a) * r),
                        Opt.of("dir", Vec3.ZERO, "size", step * 0.9, "life", life, "color", color, "alpha", 0.45, "grow", 1.0));
            }
        }
        BossKit.disc(dim, c, r1, ticks, color, Opt.of("fill", false));
        if (r0 > 0.5) BossKit.disc(dim, c, r0, ticks, color, Opt.of("fill", false, "alpha", 0.6));
    }

    /** 넓은 자리 예고: 가운데 c 에서 반지름 R 안의 격자 칸 (가운데 기준) 가운데 keep 인 곳 */
    /**
     * 2026-12-26 굵은 원 테 (사용자 "공허붕괴 같은것도 노란색선이 잘안보인다는 피드백 있었잖아 그런거 해결해"): 어두운 바탕 테 둘 (안 · 밖) 사이에
     * 색 테 셋 (r - 0.3 · r · r + 0.3) — 밝은 바닥 · 어두운 바닥 어디서든 한 칸 가까운 굵은 선으로 보임
     */
    static void boldRing(ServerLevel dim, Vec3 c, double r, int ticks, double[] color, double alpha) {
        double life = Math.max(0.1, ticks / 20.0);
        for (double dr : new double[] {-0.65, 0.65}) {
            mmorpg.fabric.skill.SkillFx.fx(dim, "rpg:tele_disc", new Vec3(c.x, c.y + 0.05, c.z), Opt.of("dir", Vec3.ZERO, "size", Math.max(0.3, r + dr), "life", life, "color",
                    BossKit.DARK, "alpha", 0.6));
        }
        for (double dr : new double[] {-0.3, 0, 0.3}) {
            mmorpg.fabric.skill.SkillFx.fx(dim, "rpg:tele_disc", new Vec3(c.x, c.y + 0.065, c.z), Opt.of("dir", Vec3.ZERO, "size", Math.max(0.3, r + dr), "life", life, "color",
                    color, "alpha", alpha));
        }
    }

    /** 고리 띠 채우기 (r0 ~ r1): 띠 폭에 맞춘 판 (넓은 띠는 큰 판 — 판 수를 줄임) */
    static void bandFill(ServerLevel dim, Vec3 c, double r0, double r1, int ticks, double[] color, double alpha) {
        double life = Math.max(0.1, ticks / 20.0);
        double w = Math.max(0.6, r1 - r0);
        double step = Math.max(1.6, Math.min(3.2, w / 2));
        for (double r = r0 + step / 2; r < r1 + step * 0.25; r += step) {
            double rr = Math.min(r, r1 - step * 0.4);
            int n = Math.max(6, (int) Math.ceil(TAU * rr / step));
            for (int i = 0; i < n; i++) {
                double a = TAU * (i + 0.5 * ((int) (r / step) & 1)) / n;
                mmorpg.fabric.skill.SkillFx.fx(dim, "rpg:tele_fill", new Vec3(c.x + Math.cos(a) * rr, c.y + 0.07, c.z + Math.sin(a) * rr), Opt.of("dir", Vec3.ZERO, "size",
                        step * 0.95, "life", life, "color", color, "alpha", alpha, "grow", 1.0));
            }
        }
    }

    static void areaMarks(ServerLevel dim, Vec3 c, double R, double grid, int ticks, double[] color, double alpha,
            java.util.function.BiPredicate<Double, Double> keep) {
        double life = Math.max(0.1, ticks / 20.0);
        for (double x = -R; x <= R; x += grid) {
            for (double z = -R; z <= R; z += grid) {
                if (Math.hypot(x, z) > R || !keep.test(x, z)) continue;
                mmorpg.fabric.skill.SkillFx.fx(dim, "rpg:tele_fill", new Vec3(c.x + x, c.y + 0.07, c.z + z), Opt.of("dir", Vec3.ZERO, "size", grid * 0.88,
                        "life", life, "color", color, "alpha", alpha, "grow", 1.0));
            }
        }
    }

    /** 사람 머리 위 숫자 (카운트 — 숫자만) */
    static void count(Bosses.Unit u, ServerPlayer p, int n, String color) {
        BossKit.showFaceText(p, color + "§l" + n, Opt.of("dist", 2.4, "up", 0.5));
    }

    /** 신전 담장 위 (반지름 R + 0.5 바로 밖의 막힌 칸 위 — 위 두 칸이 빔) 자리 — 담장이 없으면 둑 R + 1.7 의 빈 칸, 둘 다 없으면 null */
    static Vec3 wallSpot(ServerLevel level, Vec3 c, double R, double a) {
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

    /** 효과 하나 (끝에 치움) */
    static Vfx.Fx fx(State s, Vec3 at, int life) {
        Vfx.Fx f = mmorpg.fabric.rune.RuneProps.fx(s.enc.dim, at, life);
        s.fxs.add(f);
        if (s.fxs.size() > 64) s.fxs.removeIf(x -> x.age() >= x.life());
        return f;
    }

    static int ticks(double v) {
        return (int) Js.round(v);
    }
}
