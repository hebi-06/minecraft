package mmorpg.fabric.job;

import java.util.function.Predicate;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-03 룬이 부르는 칠한 번개 그림 (새 룬 19 의 1묶음 번개 다섯 — rune.RuneVolt): JobFx · PhantomFx 는 job 꾸러미 안에만 열려 있어 룬 꾸러미가 쓰는 다리.
 * 모두 전격 묶음 (el_volt — PhantomFx.VOLT: 남보랏빛 몸 · 푸른 흰 번개 · 먹구름빛 연기, tools/jobvfx/element.py volt) 으로 칠함 — 뇌광 · 폭군과 같은 그림
 * (벼락 · 번개 고리 · 번개 줄 · 먹구름 · 번개 기둥 · 바퀴 자국 — thunder.py · storm.py) 과 공용 그림 (섬광 · 터짐 · 충격파 · 땅 자국 · 불티 · 모으는 빛).
 * 보는 사람 값 (o 의 view · owner) 은 JobFx 와 같음: {@link #hide1p} = 쓴 사람이 1인칭이면 숨김 · {@link #only1p} = 쓴 사람의 1인칭에만
 */
public final class RuneArt {
    private RuneArt() {}

    /** 전격 빛 (룬 계열 storm 의 빛 — rules RUNE.color storm) · 속빛 · 번개 불티 빛: PhantomFx.painter 가 이 배열을 전격 묶음으로 칠함 */
    public static final double[] GLOW = {0.62, 0.48, 1.0};
    public static final double[] CORE = {0.9, 0.92, 1.0};
    public static final double[] SPARK = {0.66, 0.86, 1.0};
    /** 전격 묶음 이름 (SkillFx.withLib — PhantomFx.forcedLib) */
    public static final String LIB = "el_volt";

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

    /** 내리치는 벼락 (아래 끝 ground · 높이 height 칸 — 위에서 내려와 번쩍 → 가지가 갈라져 깜빡이며 사라짐) */
    public static void thunder(ServerLevel level, Vec3 ground, double height, double life, Opt o) {
        with(() -> JobFx.thunder(level, ground, height, GLOW, CORE, life, o));
    }

    /** 먹구름 (가운데 at · 너비 size × 2 · 높이 size 칸 — 0 ~ 1 모여 듦 · 2 ~ 5 일렁임 (loop) · 6 ~ 7 흩어짐) */
    public static void cloud(ServerLevel level, Vec3 at, double size, int from, int count, double life, boolean loop, Opt o) {
        with(() -> JobFx.cloud(level, at, size, from, count, life, loop, o, GLOW, CORE));
    }

    /** 번개 기둥 (아래 끝 ground · 높이 height 칸 — 0 길잡이 · 1 내리꽂힘 · 2 땅에 튐 · 3 ~ 5 지직임 (loop) · 6 끊어짐 · 7 불티) */
    public static void pillar(ServerLevel level, Vec3 ground, double height, int from, int count, double life, boolean loop, Opt o) {
        with(() -> JobFx.pillar(level, ground, height, from, count, life, loop, o, GLOW, CORE));
    }

    /** 번개 줄 (from → to — 3.5칸 넘으면 조각, o 의 flash 면 번쩍 → 가지 → 사그라짐 한 번 · 아니면 life 동안 지직임) */
    public static void arc(ServerLevel level, Vec3 from, Vec3 to, double life, Opt o) {
        with(() -> JobFx.arc(level, from, to, GLOW, CORE, life, o));
    }

    /** 땅에 눕는 번개 고리 (반지름 radius 칸 — 나타나 지직거리다 사라짐) */
    public static void volt(ServerLevel level, Vec3 center, double radius, double life, Opt o) {
        with(() -> JobFx.volt(level, center, radius, GLOW, CORE, life, o));
    }

    /** 땅을 기는 번개 자국 (from → to 사이 땅에 그을린 두 줄 · 지직거리는 번개 — JobFx.wheel 과 같은 셈) */
    public static void wheel(ServerLevel level, Vec3 from, Vec3 to, double life, Opt o) {
        double len = V.hdist(from, to);
        if (len < 0.2) return;
        Vec3 f = V.flat(V.sub(to, from));
        double spin = Math.toDegrees(Math.atan2(f.z, -f.x));
        with(() -> JobFx.two(level, "jwheel", JobFx.WHEEL, V.lerp(from, to, 0.5), life, o.with("dir", V.UP, "size", len / 2 * 1.24, "spin", spin), GLOW, CORE));
    }

    /** 터짐 (카메라를 봄 — 크기에 따라 섬광 · 작은 폭발 · 큰 폭발) */
    public static void burst(ServerLevel level, Vec3 at, double size, double life, Opt o) {
        with(() -> JobFx.burst(level, at, size, GLOW, CORE, life, o));
    }

    /** 섬광 (흰 별 모양 · 빛살 · 퍼지는 고리 — 1인칭 눈 바로 앞이면 거름) */
    public static void flash(ServerLevel level, Vec3 at, double size, Predicate<ServerPlayer> who) {
        with(() -> PhantomFx.flash(level, PhantomFx.VOLT, at, size, who));
    }

    /** 큰 폭발 (불덩이 · 땅 충격파 · 그을린 땅 · 불티 · 조각 — 가운데 c 몸 높이 · 반지름 rad) */
    public static void boom(ServerLevel level, Vec3 c, double rad, Predicate<ServerPlayer> who) {
        with(() -> PhantomFx.boom(level, PhantomFx.VOLT, c, rad, who));
    }

    /** 땅 충격파 (속이 빈 고리가 퍼짐 — 지름 size 칸 · every 틱마다 한 칸) */
    public static void shock(ServerLevel level, Vec3 ground, double size, int every, Predicate<ServerPlayer> who) {
        with(() -> PhantomFx.shock(level, PhantomFx.VOLT, ground, size, every, who));
    }

    /** 그을린 땅 한 장 (지름 size 칸) */
    public static void crack(ServerLevel level, Vec3 ground, double size, Predicate<ServerPlayer> who) {
        with(() -> PhantomFx.crackS(level, PhantomFx.VOLT, ground, size, who));
    }

    /** 땅 고리 (예고 · 테두리 — grow 틱에 커지고 hold 틱 머문 뒤 옅어짐) */
    public static Vfx.Fx ring(ServerLevel level, Vec3 center, double r, int grow, int hold) {
        return PhantomFx.ring(level, PhantomFx.VOLT, center, r, grow, hold);
    }

    /** 번개 불티 n 개 (가운데 c 에서 사방으로 dist 칸 — life 틱) */
    public static void embers(ServerLevel level, Vec3 c, int n, double dist, double size, int life) {
        with(() -> PhantomFx.embers(level, PhantomFx.VOLT, c, n, dist, size, life));
    }

    /** 먹구름빛 연기 · 흙먼지 (땅 g · 크기 size) */
    public static void dust(ServerLevel level, Vec3 ground, double size) {
        with(() -> PhantomFx.dust(level, PhantomFx.VOLT, ground, size));
    }

    /** 전기 구슬 (모으는 빛 — 되풀이: 부르는 쪽이 옮기고 키우고 지움) */
    public static Vfx.Sprite orb(Vfx.Fx fx, Vec3 at, double size) {
        return PhantomFx.charge(fx, PhantomFx.VOLT, at, size, false);
    }
}
