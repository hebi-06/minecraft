package mmorpg.fabric.job;

import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-28 돌파 다양화 (룬 3돌 특성 · 6돌 각성 — rune.RuneAwaken): 룬 쪽이 부르는 칠한 그림 (원소 묶음 PhantomFx). theme = 묶음 이름 (rune_break.json
 * awaken.&lt;fn&gt;.theme). 묶음에 없는 그림은 가까운 묶음 (alt) → 창 (금빛) 묶음에서 빌림, 그래도 없으면 그리지 않음 (그림판이 없으면 Vfx.sheet 가 던짐)
 */
public final class AwakenArt {
    private AwakenArt() {}

    /** 묶음 이름 → 원소 묶음 */
    static PhantomFx.Lib lib(String theme) {
        if (theme == null) return PhantomFx.LANCE;
        return switch (theme) {
            case "giant" -> PhantomFx.GIANT;
            case "lance" -> PhantomFx.LANCE;
            case "shadow" -> PhantomFx.SHADOW;
            case "frost" -> PhantomFx.FROST;
            case "bear" -> PhantomFx.BEAR;
            case "ward" -> PhantomFx.WARD;
            case "exec" -> PhantomFx.EXEC;
            case "volt" -> PhantomFx.VOLT;
            case "water" -> PhantomFx.WATER;
            case "steel" -> PhantomFx.STEEL;
            case "gale" -> PhantomFx.GALE;
            case "holy" -> PhantomFx.HOLY;
            case "thunder" -> PhantomFx.THUNDER;
            case "rune" -> PhantomFx.RUNE;
            case "element", "gold" -> PhantomFx.ELEMENT;
            case "tyrant" -> PhantomFx.TYRANT;
            case "blood" -> PhantomFx.BLOOD;
            case "rage" -> PhantomFx.RAGE;
            case "dragon" -> PhantomFx.DRAGONL;
            case "soul" -> PhantomFx.SOUL;
            case "petal" -> PhantomFx.PETALS;
            case "grove" -> PhantomFx.GROVE;
            case "hel" -> PhantomFx.HEL;
            case "abyss" -> PhantomFx.ABYSS;
            case "illusion" -> PhantomFx.ILLUSION;
            case "arcane" -> PhantomFx.ARCANE;
            default -> PhantomFx.LANCE;
        };
    }

    /** 빌릴 가까운 묶음 (그림이 모자란 묶음 — 빛 · 꽃 · 혼 · 비전 · 헬) */
    private static PhantomFx.Lib alt(PhantomFx.Lib L) {
        if (L == PhantomFx.HOLY) return PhantomFx.LANCE;
        if (L == PhantomFx.PETALS) return PhantomFx.GROVE;
        if (L == PhantomFx.SOUL) return PhantomFx.REAP;
        if (L == PhantomFx.ARCANE) return PhantomFx.RUNE;
        if (L == PhantomFx.HEL) return PhantomFx.ABYSS;
        if (L == PhantomFx.ILLUSION) return PhantomFx.SHADOW;
        return null;
    }

    /** sheet 들 (L.n(이름)) 이 모두 있는 묶음 — theme → 가까운 묶음 → 창 묶음 (없으면 null) */
    static PhantomFx.Lib pick(String theme, String... sheets) {
        PhantomFx.Lib L = lib(theme);
        if (all(L, sheets)) return L;
        PhantomFx.Lib A = alt(L);
        if (A != null && all(A, sheets)) return A;
        return all(PhantomFx.LANCE, sheets) ? PhantomFx.LANCE : null;
    }

    private static boolean all(PhantomFx.Lib L, String... sheets) {
        for (String s : sheets) if (!Vfx.hasSheet(L.n(s))) return false;
        return true;
    }

    /** 묶음의 빛 (0 ~ 1) */
    public static double[] glow(String theme) {
        return rgb(lib(theme).glow());
    }

    /** 묶음의 심지 빛 (흰빛 쪽 — 두 번째 빛과 흰빛 사이) */
    public static double[] core(String theme) {
        double[] t = rgb(lib(theme).trace());
        return new double[] {0.5 + t[0] * 0.5, 0.5 + t[1] * 0.5, 0.5 + t[2] * 0.5};
    }

    private static double[] rgb(int c) {
        return new double[] {(c >> 16 & 255) / 255.0, (c >> 8 & 255) / 255.0, (c & 255) / 255.0};
    }

    /** 그리다가 난 오류는 남기고 넘어감 (그림 하나 때문에 룬 피해가 멈추지 않게) */
    private static void safe(String what, Runnable r) {
        try {
            r.run();
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] awaken art {}", what, e);
        }
    }

    // ------------------------------------------------------------ 터짐 · 땅

    /** 큰 폭발 (불덩이 · 충격파 · 그을린 땅 · 불씨 · 조각): 가운데 c (몸 높이) · 반지름 rad */
    public static void boom(ServerLevel level, String theme, Vec3 c, double rad) {
        PhantomFx.Lib L = pick(theme, "boom_00", "shock_00");
        if (L != null) safe("boom", () -> PhantomFx.boom(level, L, c, rad));
    }

    /** 작은 폭발 (한 장 — 땅에 가까우면 충격 · 그을림도): 가운데 c · 크기 size */
    public static void boomSmall(ServerLevel level, String theme, Vec3 c, double size) {
        PhantomFx.Lib L = pick(theme, "boom_s", "shock_s", "crack_s");
        if (L != null) safe("boomSmall", () -> PhantomFx.boomSmall(level, L, c, size));
    }

    /** 착탄 (섬광 · 불씨 · 조각) */
    public static void impact(ServerLevel level, String theme, Vec3 c, double size) {
        PhantomFx.Lib L = pick(theme, "flash");
        if (L != null) safe("impact", () -> PhantomFx.impact(level, L, c, size));
    }

    /** 땅 충격파 (속이 빈 고리가 퍼짐): 땅 g · 지름 size */
    public static void shock(ServerLevel level, String theme, Vec3 g, double size) {
        PhantomFx.Lib L = pick(theme, "shock_00");
        if (L != null) safe("shock", () -> PhantomFx.shock(level, L, g, size, 1));
    }

    /** 그을린 땅 (달아오른 금이 식음): 땅 g · 지름 size */
    public static void crack(ServerLevel level, String theme, Vec3 g, double size) {
        PhantomFx.Lib L = pick(theme, "crack_00");
        if (L != null) safe("crack", () -> PhantomFx.crack(level, L, g, size, 0, 2));
    }

    /** 땅 고리 (예고 · 테두리): 가운데 c (땅) · 반지름 r — grow 틱에 커지고 hold 틱 머묾 */
    public static void ring(ServerLevel level, String theme, Vec3 c, double r, int grow, int hold) {
        PhantomFx.Lib L = pick(theme, "ring_00");
        if (L != null) safe("ring", () -> PhantomFx.ring(level, L, c, r, grow, hold));
    }

    /** X 베기 (두 줄기가 차례로 · 교차점 섬광): 가운데 c · 크기 size · 화면 돌림 roll */
    public static void xslash(ServerLevel level, String theme, Vec3 c, double size, double roll) {
        PhantomFx.Lib L = pick(theme, "xslash_00");
        if (L != null) safe("xslash", () -> PhantomFx.xslash(level, L, c, size, roll));
    }

    /** 섬광 */
    public static void flash(ServerLevel level, String theme, Vec3 at, double size) {
        PhantomFx.Lib L = pick(theme, "flash");
        if (L != null) safe("flash", () -> PhantomFx.flash(level, L, at, size));
    }

    /** 불씨 n 개 (사방으로 솟았다 떨어짐) */
    public static void embers(ServerLevel level, String theme, Vec3 c, int n, double dist, double size, int life) {
        PhantomFx.Lib L0 = lib(theme);
        PhantomFx.Lib L = Vfx.hasSheet(L0.n(L0.ember())) ? L0 : Vfx.hasSheet(PhantomFx.LANCE.n(PhantomFx.LANCE.ember())) ? PhantomFx.LANCE : null;
        if (L != null) safe("embers", () -> PhantomFx.embers(level, L, c, n, dist, size, life));
    }

    /** 조각 n 개 */
    public static void shards(ServerLevel level, String theme, Vec3 c, int n, double dist, double size, int life) {
        PhantomFx.Lib L = pick(theme, "shard");
        if (L != null) safe("shards", () -> PhantomFx.shards(level, L, c, n, dist, size, life));
    }

    /** 솟는 빛기둥 (세로 그림): 발 자리 foot · 높이 h */
    public static void pillar(ServerLevel level, String theme, Vec3 foot, double h) {
        PhantomFx.Lib L = pick(theme, "pillar");
        if (L != null) safe("pillar", () -> PhantomFx.pillar(level, L, foot, h, 1));
    }

    /** 솟았다 사그라드는 불꽃 혀 */
    public static void flame(ServerLevel level, String theme, Vec3 foot, double h) {
        PhantomFx.Lib L = pick(theme, "flame");
        if (L != null) safe("flame", () -> PhantomFx.flame(level, L, foot, h, 1));
        else pillar(level, theme, foot, h);
    }

    /** 날아가는 검기 (카메라를 보는 초승달): at 에서 dir 쪽으로 speed 칸/초 · 반폭 half · 기울기 tilt (0 위로 불룩 · 90 세로) · life 초 */
    public static void wave(ServerLevel level, String theme, Vec3 at, Vec3 dir, double speed, double half, double tilt, double life) {
        PhantomFx.Lib L = pick(theme, "slashm_00");
        if (L != null) safe("wave", () -> PhantomFx.wave(level, L, at, dir, speed, half, tilt, life, null, 1.0));
    }

    /** 휘두른 빛의 초승달 (휘두른 면에 고정 — 몸 둘레 큰 베기): 가운데 c · 불룩한 쪽 bulge · 휘두르는 쪽 sweep · 반지름 r */
    public static void slash(ServerLevel level, String theme, Vec3 c, Vec3 bulge, Vec3 sweep, double r) {
        PhantomFx.Lib L = pick(theme, "slash_00");
        if (L != null) safe("slash", () -> PhantomFx.slash(level, L, c, bulge, sweep, r));
    }

    // ------------------------------------------------------------ 그림 한 장 (묶음마다 다른 것 — 가시 · 물기둥 · 벼락 · 늑대 · 매 · 연꽃 …)

    /** 묶음 (또는 가까운 묶음) 의 kind 그림판 이름 (없으면 null) */
    public static String sheetName(String theme, String kind) {
        PhantomFx.Lib L = pick(theme, kind);
        return L == null ? null : L.n(kind);
    }

    /** 이 묶음 (또는 가까운 묶음) 에 kind 그림이 있는지 */
    public static boolean has(String theme, String kind) {
        return pick(theme, kind) != null;
    }

    /**
     * 한 장 그림 kind (한 번 재생 — loop 면 life 틱 동안 되풀이): at · 크기 size · 세로 (vertical — 세로축으로만 돎, 발 자리에서 위로) · 돌림 roll.
     * 없는 그림이면 false
     */
    public static boolean sprite(ServerLevel level, String theme, String kind, Vec3 at, double size, boolean vertical, double roll, int every, int life,
            boolean loop) {
        PhantomFx.Lib L = pick(theme, kind);
        if (L == null) return false;
        String name = L.n(kind);
        boolean[] ok = {false};
        safe("sprite " + name, () -> {
            Vfx.Sheet s = Vfx.sheet(name);
            int ticks = loop ? Math.max(2, life) : s.frames() * Math.max(1, every) + 2;
            Vfx.Fx fx = Vfx.at(level, at, ticks + 4);
            Vec3 p = vertical ? V.up(at, size * 0.5) : at;
            Vfx.Sprite sp = PhantomFx.single(fx, name, p, size, roll, Math.max(1, every), loop);
            if (vertical) sp.vertical();
            if (loop) sp.fade(Math.max(1, ticks - 6), 6);
            ok[0] = true;
        });
        return ok[0];
    }

    /**
     * 움직이는 한 장 그림 (매 · 늑대 · 혼 · 회오리 …): from 에서 to 로 ticks 틱에 · 크기 size → endSize, 칸을 every 틱마다 되풀이. 없는 그림이면 false
     */
    public static boolean flyer(ServerLevel level, String theme, String kind, Vec3 from, Vec3 to, double size, double endSize, int ticks, int every, boolean mirror) {
        PhantomFx.Lib L = pick(theme, kind);
        if (L == null) return false;
        String name = L.n(kind);
        boolean[] ok = {false};
        safe("flyer " + name, () -> {
            int t = Math.max(1, ticks);
            Vfx.Fx fx = Vfx.at(level, from, t + 8);
            Vfx.Sprite sp = PhantomFx.single(fx, name, from, size, 0, Math.max(1, every), true);
            if (mirror) sp.mirror();
            fx.on(1, () -> sp.to(to, endSize, t));
            sp.fade(t + 1, 6);
            ok[0] = true;
        });
        return ok[0];
    }

    /** 큰 그림 하나 (2 × 2 조각 — 은하 · 핏빛 달 · 일식 · 문양 · 빛 고리): 가운데 at · 한 변 size · facing (null = 카메라) · 돌림 roll. 반환 = 효과 (없으면 null) */
    public static Vfx.Fx tiled(ServerLevel level, String theme, String kind, Vec3 at, double size, Quaternionf facing, double roll, int every) {
        PhantomFx.Lib L = pick(theme, kind + "_00");
        if (L == null) return null;
        Vfx.Fx[] out = {null};
        safe("tiled " + kind, () -> out[0] = PhantomFx.tiled(level, L.n(kind), 2, at, size, facing, roll, 0, Math.max(1, every)));
        return out[0];
    }

    /** 땅에 눕힌 돌림 (yaw 도) */
    public static Quaternionf flat(double yawDeg) {
        return PhantomFx.flat(yawDeg);
    }

    /** 빛 고리의 빛 · 묶음 이름을 원소 셋 (불 · 얼음 · 번개) 과 넷 (+ 땅) 으로 */
    public static final String[] ELEMENTS3 = {"dragon", "frost", "thunder"};
    public static final String[] ELEMENTS4 = {"dragon", "frost", "thunder", "bear"};

    /** 둘레 작은 빛 알갱이 무리 (몸 · 무기의 빛남): 묶음의 불씨를 둥글게 */
    public static void sparkle(ServerLevel level, String theme, Vec3 c, double r) {
        embers(level, theme, c, 6 + (int) (r * 3), r, 0.3, 14);
        if (Kit.rand() < 0.5) shards(level, theme, c, 3, r * 0.8, 0.3, 12);
    }
}
