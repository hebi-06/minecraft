package mmorpg.fabric.job;

import java.util.function.Predicate;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-03 룬이 부르는 은빛 하늘 그림 (새 룬 19 의 3묶음 쏘고 던지는 다섯 — rune.RuneSky): JobFx · PhantomFx · ArrowFx 는 job 꾸러미 안에만 열려 있어 룬 꾸러미가 쓰는
 * 다리 (WaterArt · RuneArt 와 같은 틀). 모두 검사의 은빛 달빛 묶음 (el_steel — PhantomFx.STEEL: 남빛 테 · 하늘빛 몸 · 흰 심 · 청록 끝빛) 으로 칠함 — 공용 그림 (섬광 ·
 * 터짐 · 충격파 · 일섬 · 빛기둥 · 고리 · 조각 · 불씨) 과 새 그림 (tools/jobvfx/sky.py — 빛의 매 · 초승달 원반 · 빛의 활, lance.py 깃털) · 3D 빛 화살 (ArrowFx).
 * 보는 사람 값은 JobFx 와 같음: {@link #hideFor} = 쓴 사람이 1인칭이면 숨김 · {@link #onlyFor} = 쓴 사람의 1인칭에만
 */
public final class SkyArt {
    private SkyArt() {}

    /** 하늘빛 (룬 계열 strike · 강철 빛) · 흰 심 · 청록 끝빛 */
    public static final double[] GLOW = {0.6, 0.8, 1.0};
    public static final double[] CORE = {0.92, 0.97, 1.0};
    public static final double[] TIP = {0.55, 0.95, 1.0};
    /** 강철 묶음 이름 (SkillFx.withLib — PhantomFx.forcedLib) */
    public static final String LIB = "el_steel";

    private static PhantomFx.Lib L() {
        return PhantomFx.STEEL;
    }

    private static void with(Runnable r) {
        SkillFx.withLib(LIB, r);
    }

    /** 쓴 사람이 1인칭이면 숨김 (JobFx 보는 사람 값) */
    public static Opt hide1p(ServerPlayer sp) {
        return JobFx.hide1p(sp);
    }

    /** 쓴 사람이 1인칭이면 숨김 (걸러내기) */
    public static Predicate<ServerPlayer> hideFor(ServerPlayer sp) {
        return PhantomFx.hide1p(sp);
    }

    /** 쓴 사람의 1인칭에만 (걸러내기) */
    public static Predicate<ServerPlayer> onlyFor(ServerPlayer sp) {
        return PhantomFx.only1p(sp);
    }

    // ------------------------------------------------------------ 빛의 활 (sky.py bow — 활대 가로 · 화살 = 그림 위)

    /** 빛의 활 하나 (판 하나 또는 앞뒤 두 면) — 칸 차례 · 자리 · 방향을 함께 바꿈 */
    public static final class Bow {
        public final Vfx.Fx fx;
        final Vfx.Sprite[] s;
        final boolean fixedFace;

        Bow(Vfx.Fx fx, Vfx.Sprite[] s, boolean fixedFace) {
            this.fx = fx;
            this.s = s;
            this.fixedFace = fixedFace;
        }

        /** 나이 from 부터 every 틱마다 칸 first ~ first + count − 1 */
        public Bow play(int from, int first, int count, int every, boolean loop) {
            for (Vfx.Sprite x : s) x.play(from, first, count, every, loop);
            return this;
        }

        /** 자리 at · (고정 판이면) 화살 쪽 ey · 앞면 ez 로 ticks 틱 */
        public Bow pose(Vec3 at, Vec3 ey, Vec3 ez, int ticks) {
            for (Vfx.Sprite x : s) {
                x.to(at, -1, ticks);
                if (fixedFace && ey != null && ez != null) x.face(faceOf(ey, ez), ticks);
            }
            return this;
        }

        public Bow size(double blocks, int ticks) {
            for (Vfx.Sprite x : s) x.to(null, blocks, ticks);
            return this;
        }

        /** 화면에서 돌림 (카메라를 보는 활 — 180 = 화살이 화면 아래) */
        public Bow roll(double deg, int ticks) {
            for (Vfx.Sprite x : s) x.roll(deg, ticks);
            return this;
        }

        public Bow fade(int from, int ticks) {
            for (Vfx.Sprite x : s) x.fade(from, ticks);
            return this;
        }

        public Bow until(int at) {
            for (Vfx.Sprite x : s) x.until(at);
            return this;
        }

        public void remove() {
            for (Vfx.Sprite x : s) x.remove();
        }
    }

    /** 활 판 방향: 그림 +y (화살) = ey · 앞면 = ez (ey 에 수직이 되게 맞춤) · 그림 +x = ey × ez */
    static Quaternionf faceOf(Vec3 ey, Vec3 ez) {
        Vec3 y = V.unit(ey);
        Vec3 z = V.sub(ez, V.scale(y, V.dot(ez, y)));
        if (V.len(z) < 1e-4) z = Math.abs(y.y) < 0.9 ? V.UP : new Vec3(1, 0, 0);
        z = V.unit(V.sub(z, V.scale(y, V.dot(z, y))));
        Vec3 x = V.unit(V.cross(y, z));
        return Vfx.basis(x, y, z);
    }

    /**
     * 세운 빛의 활 (앞뒤 두 면 — 뒷면은 거울: 화살 축은 그대로): 가운데 at · 화살 쪽 ey · 면이 보는 쪽 ez · 크기 size 칸 (그림 너비 — 활대는 너비의 0.84) · life 틱
     */
    public static Bow bow(ServerLevel level, Vec3 at, Vec3 ey, Vec3 ez, double size, int life, Predicate<ServerPlayer> who) {
        String n = L().n("bow");
        Vfx.Fx fx = Vfx.at(level, at, life + 2, who);
        if (!Vfx.hasSheet(n)) return new Bow(fx, new Vfx.Sprite[0], true);
        Quaternionf q = faceOf(ey, ez);
        Vfx.Sprite[] s = new Vfx.Sprite[2];
        for (int i = 0; i < 2; i++) {
            s[i] = fx.sprite(n, at);
            s[i].fixed(q);
            if (i == 1) s[i].mirror();
            s[i].size(size);
            s[i].frame(0);
        }
        return new Bow(fx, s, true);
    }

    /** 카메라를 보는 빛의 활 (화살 = 화면 위 — 1인칭 조준점 아래 · roll 180 이면 화살이 화면 아래 — 하늘의 활) */
    public static Bow bowFacing(ServerLevel level, Vec3 at, double size, int life, Predicate<ServerPlayer> who) {
        String n = L().n("bow");
        Vfx.Fx fx = Vfx.at(level, at, life + 2, who);
        if (!Vfx.hasSheet(n)) return new Bow(fx, new Vfx.Sprite[0], false);
        Vfx.Sprite s = fx.sprite(n, at);
        s.size(size);
        s.frame(0);
        return new Bow(fx, new Vfx.Sprite[] {s}, false);
    }

    // ------------------------------------------------------------ 빛의 매 · 초승달 원반 · 깃털

    /** 빛의 매 (카메라를 봄 · 머리 = 화면 위): 0 ~ 4 날갯짓을 2틱마다 되풀이 — 부르는 쪽이 옮기고 (to) 칸을 바꾸고 (play) 돌리고 (roll — 180 = 머리가 아래) 지움 */
    public static Vfx.Sprite falcon(Vfx.Fx fx, Vec3 at, double size) {
        Vfx.Sprite s = fx.sprite(L().n("falcon"), at);
        s.size(size);
        s.play(0, 0, 5, 2, true);
        return s;
    }

    /** 초승달 원반 (카메라를 봄 — 여덟 칸이 1틱마다 돎, 부르는 쪽이 판도 돌림) */
    public static Vfx.Sprite disc(Vfx.Fx fx, Vec3 at, double size) {
        Vfx.Sprite s = fx.sprite(L().n("disc"), at);
        s.size(size);
        s.play(0, 0, 8, 1, true);
        return s;
    }

    /** 깃털 n 장 (가운데 c 에서 사방 · 위로 쏠려 dist 칸 날렸다가 나풀거리며 떨어짐 — life 틱) */
    public static void feathers(ServerLevel level, Vec3 c, int n, double dist, double size, int life, Predicate<ServerPlayer> who) {
        String name = L().n("feather");
        if (!Vfx.hasSheet(name) || n <= 0) return;
        int Lf = Math.max(10, life);
        Vfx.Fx fx = Vfx.at(level, c, Lf + 4, who);
        int frames = Vfx.sheet(name).frames();
        for (int i = 0; i < n; i++) {
            double a = Kit.rand() * Math.PI * 2;
            double up = 0.3 + Kit.rand() * 0.9;
            Vec3 d = V.unit(new Vec3(Math.cos(a), up, Math.sin(a)));
            double dd = dist * (0.45 + Kit.rand() * 0.7);
            double sz = size * (0.7 + Kit.rand() * 0.6);
            Vec3 p1 = V.add(c, d, dd * 0.7);
            Vec3 p2 = V.up(V.add(c, V.flat(d), dd * 1.1), -dd * 0.5 - 0.6);
            Vfx.Sprite s = fx.sprite(name, c);
            s.size(sz * 0.5);
            s.play(0, (int) (Kit.rand() * frames), frames, 2, true);
            int t1 = 3 + (int) (Kit.rand() * 2);
            fx.on(1, () -> s.to(p1, sz, t1));
            fx.on(1 + t1, () -> s.to(p2, sz * 0.8, Math.max(4, Lf - t1 - 2)));
            s.fade(Lf - 5, 5);
        }
    }

    /**
     * 3D 빛 화살 (rune_arrow · 길이 len 칸): 오늬 from → 촉이 to 에 ticks 틱에 닿음 → stick 틱 꽂혀 있다가 작아지며 사라짐 (follow 가 있으면 그 몸을 따라감)
     */
    public static void arrow(ServerLevel level, Vec3 from, Vec3 to, int ticks, double len, int stick, LivingEntity follow) {
        ArrowFx.arrow3d(level, from, to, ticks, len, stick, follow, GLOW, CORE);
    }

    /** 같은 것 — 볼 사람 걸러내기 (who: null 이면 모두) */
    public static void arrow(ServerLevel level, Vec3 from, Vec3 to, int ticks, double len, int stick, LivingEntity follow, Predicate<ServerPlayer> who) {
        ArrowFx.arrow3d(level, from, to, ticks, len, stick, follow, GLOW, CORE, who);
    }

    // ------------------------------------------------------------ 공용 그림 (은빛 강철 결)

    /** 섬광 (사방으로 뻗는 빛살 — 1인칭 눈 바로 앞이면 거름) */
    public static void flash(ServerLevel level, Vec3 at, double size, Predicate<ServerPlayer> who) {
        with(() -> PhantomFx.flash(level, L(), at, size, who));
    }

    /** 큰 터짐 (빛 덩이 · 땅 충격파 · 그을린 자국 · 불씨 · 조각 — 가운데 c 몸 높이 · 반지름 rad) */
    public static void boom(ServerLevel level, Vec3 c, double rad, Predicate<ServerPlayer> who) {
        with(() -> PhantomFx.boom(level, L(), c, rad, who));
    }

    /** 작은 터짐 (빛 덩이 · 땅 충격파 · 자국 · 불씨 · 조각 — 크기 size 칸) */
    public static void boomSmall(ServerLevel level, Vec3 c, double size) {
        with(() -> PhantomFx.boomSmall(level, L(), c, size));
    }

    /** 맞은 자리 (섬광 · 불씨 · 조각 — 크기 size) */
    public static void impact(ServerLevel level, Vec3 at, double size) {
        with(() -> PhantomFx.impact(level, L(), at, size));
    }

    /** 땅 충격파 (속이 빈 고리가 퍼짐 — 지름 size 칸 · every 틱마다 한 칸) */
    public static void shock(ServerLevel level, Vec3 ground, double size, int every, Predicate<ServerPlayer> who) {
        with(() -> PhantomFx.shock(level, L(), ground, size, every, who));
    }

    /** 땅 고리 (예고 · 테두리 — grow 틱에 커지고 hold 틱 머문 뒤 옅어짐) */
    public static Vfx.Fx ring(ServerLevel level, Vec3 center, double r, int grow, int hold) {
        return PhantomFx.ring(level, L(), center, r, grow, hold);
    }

    /** 세운 고리 (면이 normal 을 봄 — 쏘는 축을 감싸는 바람 고리) */
    public static Vfx.Fx ringFacing(ServerLevel level, Vec3 c, double r, Vec3 normal, int grow, int hold, Predicate<ServerPlayer> who, double alpha) {
        return PhantomFx.ringFacing(level, L(), c, r, normal, grow, hold, who, alpha);
    }

    /** 빛기둥 (세움 · 아래 끝 = 땅 foot · 높이 h 칸 — every 틱마다 한 칸) */
    public static void pillar(ServerLevel level, Vec3 foot, double h, int every, Predicate<ServerPlayer> who) {
        with(() -> PhantomFx.pillar(level, L(), foot, h, every, who));
    }

    /** 일섬 (from → to 빛줄 — 2틱 그어짐 → hold 틱 머묾 → burst 면 터져 갈라짐 · 아니면 옅어짐) */
    public static Vfx.Fx cut(ServerLevel level, Vec3 from, Vec3 to, int hold, boolean burst, Predicate<ServerPlayer> who) {
        return PhantomFx.cut(level, L(), from, to, hold, burst, who);
    }

    /** X 베기 자국 (카메라를 봄 — 크기 size · 기울기 roll) */
    public static void xslash(ServerLevel level, Vec3 c, double size, double roll) {
        with(() -> PhantomFx.xslash(level, L(), c, size, roll));
    }

    /** 강철 조각 n 개 (가운데 c 에서 사방으로 dist 칸 — life 틱) */
    public static void shards(ServerLevel level, Vec3 c, int n, double dist, double size, int life) {
        with(() -> PhantomFx.shards(level, L(), c, n, dist, size, life));
    }

    /** 빛 알갱이 n 개 (가운데 c 에서 사방으로 dist 칸 — life 틱) · 볼 사람 걸러내기 */
    public static void sparks(ServerLevel level, Vec3 c, int n, double dist, double size, int life, Predicate<ServerPlayer> who) {
        with(() -> PhantomFx.embersFor(level, L(), c, n, dist, size, life, who));
    }

    /** 반짝임 (섬광 + 남는 별빛 — vel 로 흐름) */
    public static void glint(ServerLevel level, Vec3 at, double size, double life, Vec3 vel, Predicate<ServerPlayer> who) {
        with(() -> PhantomFx.glint(level, L(), at, size, life, vel, who));
    }

    /** 그을린 빛 자국 (땅에 누움 — 지름 size) */
    public static void mark(ServerLevel level, Vec3 ground, double size, Predicate<ServerPlayer> who) {
        with(() -> PhantomFx.crackS(level, L(), ground, size, who));
    }

    /** 빛 먼지 (땅 g · 크기 size) */
    public static void dust(ServerLevel level, Vec3 ground, double size) {
        with(() -> PhantomFx.dust(level, L(), ground, size));
    }

    /** 빛 구슬 (되풀이 — 부르는 쪽이 옮기고 키우고 지움) */
    public static Vfx.Sprite orb(Vfx.Fx fx, Vec3 at, double size) {
        return PhantomFx.charge(fx, L(), at, size, false);
    }
}
