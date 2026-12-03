package mmorpg.fabric.job;

import java.util.function.Predicate;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-03 룬이 부르는 칠한 물 그림 (새 룬 19 의 2묶음 물 넷 — rune.RuneWater): JobFx · PhantomFx 는 job 꾸러미 안에만 열려 있어 룬 꾸러미가 쓰는 다리 (RuneArt 와 같은 틀).
 * 모두 물결 묶음 (el_water — PhantomFx.WATER: 바닷빛 몸 · 하늘빛 물보라 · 흰 거품, tools/jobvfx/element.py water · water.py) 으로 칠함 — 공용 그림 (물 채찍 판 · 물보라 터짐 ·
 * 물결 고리 · 젖은 자국 · 물방울 · 물안개 · 물 구슬) 과 묶음 그림 (소용돌이 · 물대포 줄기 · 옆모습 파도 · 물벽 · 물보라 왕관 · 물기둥 · 젖은 땅).
 * 보는 사람 값 (o 의 view · owner) 은 JobFx 와 같음: {@link #hide1p} = 쓴 사람이 1인칭이면 숨김 · {@link #only1p} = 쓴 사람의 1인칭에만
 */
public final class WaterArt {
    private WaterArt() {}

    /** 물 빛 (룬 계열 tide · 원소 물 빛) · 거품 속빛 · 물보라 빛: PhantomFx.painter 가 이 배열을 물결 묶음으로 칠함 (물 채찍 판 — RuneKit.arc) */
    public static final double[] GLOW = {0.34, 0.66, 1.0};
    public static final double[] CORE = {0.86, 0.96, 1.0};
    public static final double[] FOAM = {0.92, 0.98, 1.0};
    /** 물결 묶음 이름 (SkillFx.withLib — PhantomFx.forcedLib) */
    public static final String LIB = "el_water";

    private static PhantomFx.Lib L() {
        return PhantomFx.WATER;
    }

    private static void with(Runnable r) {
        SkillFx.withLib(LIB, r);
    }

    /** 쓴 사람이 1인칭이면 숨김 (JobFx 보는 사람 값) */
    public static Opt hide1p(ServerPlayer sp) {
        return JobFx.hide1p(sp);
    }

    /** 쓴 사람의 1인칭에만 (JobFx 보는 사람 값) */
    public static Opt only1p(ServerPlayer sp) {
        return JobFx.only1p(sp);
    }

    /** 쓴 사람이 1인칭이면 숨김 (걸러내기) */
    public static Predicate<ServerPlayer> hideFor(ServerPlayer sp) {
        return PhantomFx.hide1p(sp);
    }

    /** 쓴 사람의 1인칭에만 (걸러내기) */
    public static Predicate<ServerPlayer> onlyFor(ServerPlayer sp) {
        return PhantomFx.only1p(sp);
    }

    // ------------------------------------------------------------ 묶음 그림

    /**
     * 물보라 왕관 (세움 · 아래 끝 = 땅 g · 높이 h 칸 — 튐 → 왕관이 솟음 → 방울로 흩어져 떨어짐 여덟 칸을 life 초에) + 바닐라 물보라 겹
     */
    public static void splash(ServerLevel level, Vec3 g, double h, double life, Predicate<ServerPlayer> who) {
        String s = L().n("splash");
        if (!Vfx.hasSheet(s)) return;
        int ticks = Math.max(4, (int) Math.round(life * 20));
        Vec3 at = V.up(g, h * 0.475); // 그림 아래 끝 (y −0.95) = 땅
        Vfx.Fx fx = Vfx.at(level, at, ticks + 2, who);
        Vfx.Sprite sp = fx.sprite(s, at);
        sp.vertical();
        sp.size(h);
        int frames = Vfx.sheet(s).frames();
        sp.play(0, 0, frames, Math.max(1, ticks / frames), false);
        sp.until(ticks + 1);
        splashDots(level, V.up(g, 0.3), (int) Math.round(6 + h * 6), 0.3 + h * 0.15, 0.2, who);
    }

    /**
     * 2026-12-03 바닐라 물보라 알갱이 (ParticleTypes.SPLASH) — 볼 사람 who 에게만 (null = 모두). 쓴 사람 발밑 물보라의 알갱이가 그 사람 1인칭 화면 가장자리에 파란 네모로 떴음
     * (워터 베일 1인칭 영상 CI 47066456717) → 물보라 그림과 같은 걸러내기
     */
    public static void splashDots(ServerLevel level, Vec3 at, int count, double spread, double speed, Predicate<ServerPlayer> who) {
        if (who == null) {
            SkillFx.particle(level, ParticleTypes.SPLASH, at, count, spread, speed);
            return;
        }
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(at) > 64 * 64 || !who.test(p)) continue;
            level.sendParticles(p, ParticleTypes.SPLASH, false, false, at.x, at.y, at.z, count, spread, spread, spread, speed);
        }
    }

    /**
     * 땅에 누운 소용돌이 (가운데 c · 반지름 r 칸): 8틱에 작게서 펼쳐지고 ticks 틱 동안 여덟 칸이 돌며 (물살이 안으로 빨려 듦) 판이 spin 도/초로 돎 → 8틱에 옅어짐.
     * 반환 = 그림 (부르는 쪽이 오므리거나 지움 — 물기둥이 솟을 때)
     */
    public static Vfx.Sprite vortex(ServerLevel level, Vec3 c, double r, int ticks, double spin, double alpha) {
        String s = L().n("vortex");
        if (!Vfx.hasSheet(s)) return null;
        Vec3 at = V.up(c, 0.05);
        Vfx.Fx fx = Vfx.at(level, at, ticks + 10);
        double full = r * 2 / 0.92; // 그림의 바깥 테 = 반 크기 × 0.92
        double a0 = Kit.rand() * 360;
        Vfx.Sprite sp = fx.sprite(s, at);
        sp.fixed(Vfx.flat(0));
        sp.roll(a0, 0);
        sp.size(full * 0.3);
        if (alpha < 0.999) sp.alpha(alpha);
        sp.play(0, 0, Vfx.sheet(s).frames(), 2, true);
        fx.on(1, () -> sp.to(null, full, 8));
        fx.each(2, ticks, 3, t -> sp.roll(a0 + t / 20.0 * spin, 3));
        sp.fade(ticks, 8);
        return sp;
    }

    /**
     * 물대포 줄기 (from → to — 그림 +x 가 가는 쪽으로 누워 보는 사람마다 그 사람의 눈 쪽을 봄 (2틱마다 다시 돌림) · 굵기 thick 칸 · life 초 동안 흐르는 결이 되풀이):
     * 조각을 조금씩 겹쳐 이음 (끝은 그림에서 옅음). 줄기가 짧으면 조각 하나를 가로로 눌러 맞춤 (2026-12-03 CI 47045787410 — 길이에 맞춰 그림 높이를 줄이던 1판은
     * 3칸 줄기가 0.4칸 굵기로 가늘어졌음). o = 보는 사람 값 (view · owner) · alpha
     */
    public static void jet(ServerLevel level, Vec3 from, Vec3 to, double thick, double life, Opt o) {
        String s = L().n("jet");
        if (!Vfx.hasSheet(s)) return;
        Vec3 dv = V.sub(to, from);
        double len = V.len(dv);
        if (len < 0.3) return;
        final Vec3 d = V.scale(dv, 1 / len);
        double aspect = Vfx.sheet(s).aspect();
        double H = thick / 0.6; // 그림 높이 (몸 굵기 = 높이의 0.6)
        double W = H * aspect;
        int n = Math.max(1, (int) Math.ceil((len - W * 0.1) / (W * 0.9)));
        double w = len / (n * 0.9 + 0.1); // 조각 너비 (겹침 0.1)
        double sx = Math.min(1, w / W);
        int ticks = Math.max(2, (int) Math.round(life * 20));
        int frames = Vfx.sheet(s).frames();
        double alpha = Math.min(1, o.num("alpha", 1));
        Predicate<ServerPlayer> base = PhantomFx.who(o);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(from) > 128 * 128 || (base != null && !base.test(p))) continue;
            int id = p.getId();
            Predicate<ServerPlayer> one = q -> q.getId() == id;
            Predicate<ServerPlayer> each = base == null ? one : base instanceof Vfx.FirstPerson ? (Vfx.FirstPerson) q -> base.test(q) && one.test(q) : base.and(one);
            Vfx.Fx fx = Vfx.at(level, V.add(from, d, len / 2), ticks + 2, each);
            for (int i = 0; i < n; i++) {
                final Vec3 c = V.add(from, d, w * 0.5 + i * w * 0.9);
                Vfx.Sprite sp = fx.sprite(s, c);
                sp.fixed(PhantomFx.lookDir(d, c, p));
                sp.size(H);
                if (sx < 0.999) sp.squash(sx, 1);
                if (alpha < 0.999) sp.alpha(alpha);
                sp.play(0, 0, frames, 1, true);
                sp.fade(Math.max(1, ticks - 4), 4);
                fx.each(2, ticks, 2, t -> sp.face(PhantomFx.lookDir(d, c, p), 2));
            }
        }
    }

    /**
     * 파도 판 하나 (name = wave 옆모습 · wall 앞모습 — 아래 끝 = 땅 g · 물마루 높이 h 칸 · 가로 sx 배, 면 = face 쪽 (뒷면은 거울), 그림 +x = face 를 보는 사람의 오른쪽): 나이 0 부터
     * every 틱마다 칸 first ~ first + count − 1 (loop 면 되풀이) · ticks 틱 동안 vel (칸/초) 로 움직임 · 끝에 지움. 반환 = 효과
     */
    public static Vfx.Fx wave(ServerLevel level, String name, Vec3 g, Vec3 face, double h, double sx, int first, int count, int every, boolean loop, int ticks,
            Vec3 vel, double alpha, Predicate<ServerPlayer> who) {
        String s = L().n(name);
        if (!Vfx.hasSheet(s)) return null;
        double H = h / 0.78; // 그림 높이 (물마루 = 높이의 0.78 · 아래 끝 = 땅)
        Vec3 at = V.up(g, H * 0.48);
        Vfx.Fx fx = Vfx.at(level, at, ticks + 2, who);
        Quaternionf q = PhantomFx.dirFace(V.unit(face));
        for (int side = 0; side < 2; side++) {
            Vfx.Sprite sp = fx.sprite(s, at);
            sp.fixed(q);
            if (side == 1) sp.mirror();
            sp.size(H);
            if (Math.abs(sx - 1) > 1e-3) sp.squash(sx, 1);
            if (alpha < 0.999) sp.alpha(alpha);
            sp.play(0, first, count, every, loop);
            if (vel != null && V.len(vel) > 1e-4) {
                // 한 번에 길게 옮기면 (보간 59틱 한도) 끊기지 않게 6틱마다 이어서
                for (int t = 0; t < ticks; t += 6) {
                    final int t0 = t;
                    final int dur = Math.min(6, ticks - t);
                    fx.on(Math.max(1, t0), () -> sp.to(V.add(at, vel, (t0 + dur) / 20.0), -1, dur));
                }
            }
            sp.until(ticks + 1);
        }
        return fx;
    }

    /** 물기둥 (세움 · 아래 끝 = 땅 g · 높이 h 칸 — 땅이 부풀어 솟구침 → 꼭대기 왕관 물보라 → 가늘어지며 방울 · 흐려짐 여덟 칸을 every 틱마다) + 바닐라 물보라 겹 */
    public static void geyser(ServerLevel level, Vec3 g, double h, int every, Predicate<ServerPlayer> who) {
        String s = L().n("geyser");
        if (!Vfx.hasSheet(s)) return;
        double H = h / 0.81; // 그림 높이 (꼭대기 왕관 = 높이의 0.81 · 아래 끝 = 땅)
        Vec3 at = V.up(g, H * 0.5);
        int frames = Vfx.sheet(s).frames();
        Vfx.Fx fx = Vfx.at(level, at, frames * every + 3, who);
        Vfx.Sprite sp = fx.sprite(s, at);
        sp.vertical();
        sp.size(H);
        sp.play(0, 0, frames, Math.max(1, every), false);
        sp.until(frames * every + 1);
        for (int i = 0; i < 3; i++) {
            final int ii = i;
            fx.on(1 + i * 3, () -> SkillFx.particle(level, ParticleTypes.SPLASH, V.up(g, h * (0.5 + 0.25 * ii)), 30, 0.6, 0.35));
        }
    }

    /** 젖은 땅 · 웅덩이 (땅에 누움 — 가운데 g · 반지름 r 칸): 튀며 퍼짐 → 물결 (되풀이) → ticks 틱에 빨려 들며 줄어들어 흐려짐 */
    public static void pool(ServerLevel level, Vec3 g, double r, int ticks, double alpha) {
        String s = L().n("pool");
        if (!Vfx.hasSheet(s)) return;
        Vec3 at = V.up(g, 0.03);
        Vfx.Fx fx = Vfx.at(level, at, ticks + 10);
        Vfx.Sprite sp = fx.sprite(s, at);
        sp.fixed(Vfx.flat(Kit.rand() * 360));
        sp.size(r * 2 / 0.85);
        if (alpha < 0.999) sp.alpha(alpha);
        sp.play(0, 0, 2, 2, false);
        fx.on(4, () -> sp.play(4, 2, 4, 3, true));
        fx.on(ticks, () -> sp.play(ticks, 6, 2, 4, false));
        sp.until(ticks + 9);
    }

    // ------------------------------------------------------------ 공용 그림 (물 결)

    /** 물보라 터짐 (카메라를 봄 — 크기에 따라 물 섬광 · 작은 물보라 · 큰 물보라) */
    public static void burst(ServerLevel level, Vec3 at, double size, double life, Opt o) {
        with(() -> JobFx.burst(level, at, size, GLOW, CORE, life, o));
    }

    /** 물 섬광 (사방으로 튀는 물줄기 · 방울 — 1인칭 눈 바로 앞이면 거름) */
    public static void flash(ServerLevel level, Vec3 at, double size, Predicate<ServerPlayer> who) {
        with(() -> PhantomFx.flash(level, PhantomFx.WATER, at, size, who));
    }

    /** 큰 물보라 (물덩이 · 땅 물결 고리 · 젖은 자국 · 물방울 — 가운데 c 몸 높이 · 반지름 rad) */
    public static void boom(ServerLevel level, Vec3 c, double rad, Predicate<ServerPlayer> who) {
        with(() -> PhantomFx.boom(level, PhantomFx.WATER, c, rad, who));
    }

    /** 땅 물결 고리 (속이 빈 고리가 퍼짐 — 지름 size 칸 · every 틱마다 한 칸) */
    public static void shock(ServerLevel level, Vec3 ground, double size, int every, Predicate<ServerPlayer> who) {
        with(() -> PhantomFx.shock(level, PhantomFx.WATER, ground, size, every, who));
    }

    /** 젖은 자국 한 장 (지름 size 칸) */
    public static void wet(ServerLevel level, Vec3 ground, double size, Predicate<ServerPlayer> who) {
        with(() -> PhantomFx.crackS(level, PhantomFx.WATER, ground, size, who));
    }

    /** 땅 고리 (예고 · 테두리 — grow 틱에 커지고 hold 틱 머문 뒤 옅어짐) */
    public static Vfx.Fx ring(ServerLevel level, Vec3 center, double r, int grow, int hold) {
        return PhantomFx.ring(level, PhantomFx.WATER, center, r, grow, hold);
    }

    /** 물방울 n 개 (가운데 c 에서 사방으로 dist 칸 — life 틱) */
    public static void drops(ServerLevel level, Vec3 c, int n, double dist, double size, int life) {
        with(() -> PhantomFx.embers(level, PhantomFx.WATER, c, n, dist, size, life));
    }

    /** 같은 것 — 볼 사람 걸러내기 (바닐라 겹 없음 · 쓴 사람 손 둘레처럼 1인칭 눈 바로 앞이면 hideFor) */
    public static void drops(ServerLevel level, Vec3 c, int n, double dist, double size, int life, Predicate<ServerPlayer> who) {
        with(() -> PhantomFx.embersFor(level, PhantomFx.WATER, c, n, dist, size, life, who));
    }

    /** 물안개 (땅 g · 크기 size) */
    public static void mist(ServerLevel level, Vec3 ground, double size) {
        with(() -> PhantomFx.dust(level, PhantomFx.WATER, ground, size));
    }

    /** 물 구슬 (되풀이 — 부르는 쪽이 옮기고 키우고 지움) */
    public static Vfx.Sprite orb(Vfx.Fx fx, Vec3 at, double size) {
        return PhantomFx.charge(fx, PhantomFx.WATER, at, size, false);
    }

    // ------------------------------------------------------------ 2026-12-03 4묶음 지원 둘 (워터 베일 · 힐링 레인 — water.py cloud · rain · ripple · veil)

    /** 그림판이 있는지 (리소스 팩에 없으면 부르는 쪽이 예전 그림 · 바닐라로) */
    public static boolean has(String name) {
        return Vfx.hasSheet(L().n(name));
    }

    /**
     * 밝은 비구름 한 덩이 (카메라를 봄 · 높이 size · 너비 size × 2 칸): 0 ~ 1 모여 듦 (3틱마다) → 부르는 쪽이 loop 로 2 ~ 5 일렁임 · 6 ~ 7 흩어짐 (play)
     */
    public static Vfx.Sprite cloud(Vfx.Fx fx, Vec3 at, double size) {
        Vfx.Sprite s = fx.sprite(L().n("cloud"), at);
        s.size(size);
        s.play(0, 0, 2, 3, false);
        return s;
    }

    /** 빗줄기 다발 (세로축만 카메라를 봄 · 높이 size · 너비 size ÷ 2 칸 — 4칸이 1틱마다 되풀이: 빗줄기가 떨어짐) */
    public static Vfx.Sprite rain(Vfx.Fx fx, Vec3 at, double size) {
        Vfx.Sprite s = fx.sprite(L().n("rain"), at);
        s.vertical();
        s.size(size);
        s.play(0, 0, 4, 1, true);
        return s;
    }

    /** 빗방울 물결 (땅에 누움 · 지름 size 칸 — 여덟 칸을 every 틱마다 한 번) · 볼 사람 */
    public static void ripple(ServerLevel level, Vec3 g, double size, int every, Predicate<ServerPlayer> who) {
        String n = L().n("ripple");
        if (!Vfx.hasSheet(n)) return;
        int frames = Vfx.sheet(n).frames();
        int e = Math.max(1, every);
        Vfx.Fx fx = Vfx.at(level, g, frames * e + 3, who);
        Vfx.Sprite s = fx.sprite(n, V.up(g, 0.04));
        s.fixed(Vfx.flat(Kit.rand() * 360));
        s.size(size);
        s.play(0, 0, frames, e, false);
        s.fade(frames * e - 3, 3);
    }

    /**
     * 몸을 감싸는 물의 장막 (세로축만 카메라를 봄 · 높이 size · 너비 size × 0.7 칸): 0 ~ 1 아래에서 솟아 감쌈 (2틱마다) → 부르는 쪽이 loop 로 2 ~ 5 일렁임 · 6 ~ 7 깨짐 (play)
     */
    public static Vfx.Sprite veil(Vfx.Fx fx, Vec3 at, double size) {
        Vfx.Sprite s = fx.sprite(L().n("veil"), at);
        s.vertical();
        s.size(size);
        s.play(0, 0, 2, 2, false);
        return s;
    }

    /** 물보라 터짐 (덩이 · 물방울 — 가운데 at · 크기 size) */
    public static void impact(ServerLevel level, Vec3 at, double size) {
        with(() -> PhantomFx.impact(level, PhantomFx.WATER, at, size));
    }
}
