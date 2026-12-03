package mmorpg.fabric.job;

import java.util.function.Predicate;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-03 새 룬 19 의 4묶음 힘 · 체력 다섯 중 셋 (rune.RuneBrawn — 어퍼 크래시 · 볼더 토스 · 체인 훅) 이 부르는 그림: JobFx · PhantomFx 는 job 꾸러미 안에만 열려 있어
 * 룬 꾸러미가 쓰는 다리 (SkyArt · WaterArt · RuneArt 와 같은 틀). 묶음 둘 — 땅 (EARTH = 곰의 흙 · 호박빛 묶음 el_bear: 룬 계열 terra) · 수호 (WARD = 강철 푸른빛 방패
 * 묶음 el_ward: 룬 계열 gladiator — 사슬). 공용 그림 (섬광 · 터짐 · 충격파 · 금 간 땅 · 흙먼지 · 튀는 돌 · 칼빛 초승달) 을 그 묶음 빛으로 — 두 묶음에 없는 그림판
 * (2 × 2 crack · 일섬 cut) 은 쓰지 않음 (Vfx.sheet 가 없는 이름에 예외).
 * 보는 사람 값은 JobFx 와 같음: {@link #hideFor} = 쓴 사람이 1인칭이면 숨김 · {@link #onlyFor} = 쓴 사람의 1인칭에만
 */
public final class BrawnArt {
    private BrawnArt() {}

    /** 땅 묶음 (흙 · 호박빛 — 룬 계열 terra) */
    public static final String EARTH = "el_bear";
    /** 수호 묶음 (강철 푸른빛 — 룬 계열 gladiator) */
    public static final String WARD = "el_ward";
    /** 땅 빛 (호박빛) · 속빛 · 수호 빛 (강철 푸른빛) · 속빛 */
    public static final double[] EARTH_GLOW = rgb(PhantomFx.GLOW_BEAR);
    public static final double[] EARTH_CORE = rgb(0xFFE2A8);
    public static final double[] WARD_GLOW = rgb(PhantomFx.GLOW_WARD);
    public static final double[] WARD_CORE = rgb(0xF0F6FF);

    private static double[] rgb(int c) {
        return new double[] {((c >> 16) & 255) / 255.0, ((c >> 8) & 255) / 255.0, (c & 255) / 255.0};
    }

    private static PhantomFx.Lib L(String lib) {
        return WARD.equals(lib) ? PhantomFx.WARD : PhantomFx.BEAR;
    }

    private static void with(String lib, Runnable r) {
        SkillFx.withLib(lib, r);
    }

    /** 쓴 사람이 1인칭이면 숨김 (걸러내기) */
    public static Predicate<ServerPlayer> hideFor(ServerPlayer sp) {
        return PhantomFx.hide1p(sp);
    }

    /** 쓴 사람의 1인칭에만 (걸러내기) */
    public static Predicate<ServerPlayer> onlyFor(ServerPlayer sp) {
        return PhantomFx.only1p(sp);
    }

    /** 섬광 (1인칭 눈 바로 앞이면 거름) */
    public static void flash(String lib, ServerLevel level, Vec3 at, double size, Predicate<ServerPlayer> who) {
        with(lib, () -> PhantomFx.flash(level, L(lib), at, size, who));
    }

    /** 큰 터짐 (덩이 · 땅 충격파 · 자국 · 불씨 · 조각 — 가운데 c 몸 높이 · 반지름 rad) */
    public static void boom(String lib, ServerLevel level, Vec3 c, double rad, Predicate<ServerPlayer> who) {
        with(lib, () -> PhantomFx.boom(level, L(lib), c, rad, who));
    }

    /** 작은 터짐 (크기 size 칸) */
    public static void boomSmall(String lib, ServerLevel level, Vec3 c, double size) {
        with(lib, () -> PhantomFx.boomSmall(level, L(lib), c, size));
    }

    /** 맞은 자리 (섬광 · 불씨 · 조각 — 크기 size) */
    public static void impact(String lib, ServerLevel level, Vec3 at, double size) {
        with(lib, () -> PhantomFx.impact(level, L(lib), at, size));
    }

    /** 땅 충격파 (속이 빈 고리가 퍼짐 — 지름 size 칸 · every 틱마다 한 칸) */
    public static void shock(String lib, ServerLevel level, Vec3 ground, double size, int every, Predicate<ServerPlayer> who) {
        with(lib, () -> PhantomFx.shock(level, L(lib), ground, size, every, who));
    }

    /** 내려찍은 자리 (충격파 · 금 간 자국 · 흙먼지 · 불씨 — 반지름 radius 칸) */
    public static void smash(String lib, ServerLevel level, Vec3 at, double radius, Predicate<ServerPlayer> who) {
        with(lib, () -> PhantomFx.smash(level, L(lib), at, radius, who));
    }

    /**
     * 갈라진 땅 (지름 size 칸): 곰 · 수호 묶음에는 2 × 2 crack 그림판이 없어 (원소 공용 묶음처럼) 한 장 금 간 자국 crack_s 를 크게 — 그림판이 도트가 뭉개지지 않는 크기
     * (sheet_sizes — 곰 6.4 · 수호 9.4칸) 까지. 2 × 2 판이 있는 묶음이면 그것으로 (every 틱마다 금이 번짐)
     */
    public static void crack(String lib, ServerLevel level, Vec3 ground, double size, int every) {
        PhantomFx.Lib l = L(lib);
        if (PhantomFx.has(l, "crack_00")) with(lib, () -> PhantomFx.crack(level, l, ground, size, 0, every));
        else with(lib, () -> PhantomFx.crackS(level, l, ground, Math.min(size, WARD.equals(lib) ? 9.4 : 6.4), null));
    }

    /** 작은 금 간 자국 (땅에 누움 — 지름 size) */
    public static void mark(String lib, ServerLevel level, Vec3 ground, double size, Predicate<ServerPlayer> who) {
        with(lib, () -> PhantomFx.crackS(level, L(lib), ground, size, who));
    }

    /** 흙먼지 (땅 g · 크기 size) */
    public static void dust(String lib, ServerLevel level, Vec3 ground, double size) {
        with(lib, () -> PhantomFx.dust(level, L(lib), ground, size));
    }

    /** 튀는 돌 n 개 (곰 묶음의 흙 · 호박빛 조각 — 빠르기 speed · 크기 size) */
    public static void rocks(ServerLevel level, Vec3 at, int n, double speed, double size) {
        PhantomFx.rocks(level, at, n, speed, size);
    }

    /** 조각 n 개 (가운데 c 에서 사방으로 dist 칸 — life 틱) */
    public static void shards(String lib, ServerLevel level, Vec3 c, int n, double dist, double size, int life) {
        with(lib, () -> PhantomFx.shards(level, L(lib), c, n, dist, size, life));
    }

    /** 불씨 n 개 (가운데 c 에서 사방으로 dist 칸 — life 틱) · 볼 사람 걸러내기 */
    public static void sparks(String lib, ServerLevel level, Vec3 c, int n, double dist, double size, int life, Predicate<ServerPlayer> who) {
        with(lib, () -> PhantomFx.embersFor(level, L(lib), c, n, dist, size, life, who));
    }

    /** X 베기 자국 (카메라를 봄 — 크기 size · 기울기 roll) */
    public static void xslash(String lib, ServerLevel level, Vec3 c, double size, double roll) {
        with(lib, () -> PhantomFx.xslash(level, L(lib), c, size, roll));
    }

    /**
     * 카메라를 보는 칼빛 초승달 (보는 사람 누구에게나 화면에서 같은 기울기 — 앞을 봄): 가운데 at · 칼빛 너비 width 칸 · 기울기 tilt (95 = 위에서 아래로 내리침 · 275 = 아래에서
     * 위로 올려 벰)
     */
    public static void slashBill(String lib, ServerLevel level, Vec3 at, double width, double tilt, Predicate<ServerPlayer> who) {
        with(lib, () -> PhantomFx.slashBill(level, L(lib), at, width, tilt, who));
    }

    /** 1인칭 눈앞 큰 베기 (쓴 사람의 1인칭에만 — 카메라를 봄, 기울기는 slashBill 과 같음) */
    public static Vfx.Fx eyeSlash(String lib, ServerPlayer sp, Vec3 at, double width, double tilt) {
        return PhantomFx.eyeSlash(sp, L(lib), at, width, tilt);
    }

    /** 한 바퀴 베기 고리 (눕힘 — 가운데 c · 반지름 radius 칸 · reverse = 반시계 · 불투명 alpha) · 볼 사람 */
    public static void spin(String lib, ServerLevel level, Vec3 c, double radius, boolean reverse, double alpha, Predicate<ServerPlayer> who) {
        with(lib, () -> PhantomFx.spin(level, L(lib), c, radius, reverse, alpha, 6, who));
    }

    /** 땅 고리 (grow 틱에 커지고 hold 틱 머문 뒤 옅어짐) */
    public static Vfx.Fx ring(String lib, ServerLevel level, Vec3 center, double r, int grow, int hold) {
        return PhantomFx.ring(level, L(lib), center, r, grow, hold);
    }

    /** 기둥 (세움 · 아래 끝 = 땅 foot · 높이 h 칸 — every 틱마다 한 칸) */
    public static void pillar(String lib, ServerLevel level, Vec3 foot, double h, int every, Predicate<ServerPlayer> who) {
        with(lib, () -> PhantomFx.pillar(level, L(lib), foot, h, every, who));
    }
}
