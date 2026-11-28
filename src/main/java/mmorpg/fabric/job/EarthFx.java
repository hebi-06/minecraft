package mmorpg.fabric.job;

import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneProps;
import mmorpg.fabric.rune.RuneSwing;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-11-28 땅 가르기 · 3D 돌창 · 튀는 바위 (옛 워로드 WarlordSkills 에서 옮김 — 워로드는 지움, 사용자 "전사 각성과 수호기사 각성을 추가할거임"): 블러드 나이트 ·
 * 마검사 · 아케인 블레이드 · 엘리멘탈 블레이드 · 자이언트 슬레이어 · 이그드라실 워든이 씀
 */
final class EarthFx {
    private EarthFx() {}

    /** 갈라진 틈 (거의 검은 흙빛) */
    private static final double[] RIFT = {0.05, 0.03, 0.02};
    /** 흙먼지 (누런 회색) */
    static final double[] DUST = {0.62, 0.52, 0.4};
    private static final double[] WHITE = RuneKit.WHITE;

    /** 땅 높이로 내린 자리 */
    static Vec3 ground(ServerLevel level, Vec3 p) {
        return new Vec3(p.x, RuneKit.groundAt(level, V.up(p, 0.6), p.y), p.z);
    }

    /**
     * 2026-11-13 3D 돌창 (RuneProps.rockSpike — 2D rfx_jspike 대신, 사용자 "곰과 땅 연출을 3d로"): size = 예전 2D 그림 크기 (높이 약 size × 2.2 칸), rise + hold 초
     * 서 있다가 가라앉음 · 금 사이 빛 = glow
     */
    static void spike3d(ServerLevel level, Vec3 ground, double size, double rise, double hold, double[] glow) {
        RuneProps.rockSpike(level, ground, size * 2.2, Math.max(2, (int) Math.round((rise + hold) * 20)), Kit.rand() * 360, glow);
    }

    /** 2026-11-13 땅에서 솟아 튀는 3D 바위 (RuneSwing.erupt): 앞 f 둘레 220° 만 (뒤 — 3인칭 카메라 쪽으로 날아오는 바위가 화면을 덮지 않게) */
    static void boulders(ServerLevel level, Vec3 c, Vec3 f, int n, double r0, double r1, double s0, double s1, double out, double[] glow) {
        RuneSwing.erupt(level, c, f, n, 220, r0, r1, s0, s1, out, glow);
    }

    /** 앞으로 뻗는 균열 한 갈래 (조각마다 그 자리에 닿는 때 — 어두운 틈 · 직업 빛 · 흰 금, 땅에 눕힘) · 튀는 돌 · 흙먼지. 닿는 데 걸리는 틱은 speed 칸/초 */
    static void rift(ServerLevel level, Vec3 g, Vec3 f, double len, double[] glow, double width, double speed) {
        // 2026-11-16 위르드식: 이 빛을 칠하는 묶음 (마검사 · 아케인 블레이드 룬 · 엘리멘탈 블레이드 바위 · 자이언트 슬레이어 거인) 에 땅 가르기 그림이 있으면 칠한 균열
        PhantomFx.Lib L = PhantomFx.painter(glow);
        if (L != null && PhantomFx.has(L, "rift")) {
            riftPainted(level, L, g, f, len, width, speed);
            return;
        }
        double piece = 1.8;
        double spin = Math.toDegrees(Math.atan2(f.z, -f.x));
        for (double s = 0.3; s < len; s += piece) {
            double a0 = s;
            double a1 = Math.min(len, s + piece * 1.3);
            int at = (int) Math.round(a0 / speed * 20);
            RuneKit.later(at, () -> {
                Vec3 mid = V.add(g, f, (a0 + a1) / 2);
                Vec3 m = new Vec3(mid.x, RuneKit.groundAt(level, mid, g.y), mid.z);
                double size = (a1 - a0) / 2 * 1.3 * width;
                Opt base = Opt.of("dir", V.UP, "size", size, "life", 1.8, "fade", 0.35, "spin", spin + (Kit.rand() < 0.5 ? 180 : 0));
                RuneKit.rfx(level, "fissure", V.up(m, 0.035), base.with("cell", 0.0, "color", RIFT, "alpha", 0.92));
                RuneKit.rfx(level, "fissure", V.up(m, 0.055), base.with("cell", 1.0, "color", glow, "alpha", 0.95));
                RuneKit.rfx(level, "fissure", V.up(m, 0.075), base.with("cell", 2.0, "color", WHITE, "alpha", 1.0));
                PhantomFx.rocks(level, V.up(m, 0.15), 2, 3.2, 0.15);
                SkillFx.sparks(level, V.up(m, 0.15), DUST, 4, 2.6);
            });
        }
    }

    private static void riftPainted(ServerLevel level, PhantomFx.Lib L, Vec3 g, Vec3 f, double len, double width, double speed) {
        double piece = Math.max(1.0, Math.min(3.0, 1.6 * width));
        PhantomFx.rift(level, L, g, f, len, speed, piece);
        Vec3 h = V.flat(f);
        if (V.len(h) < 1e-6) return;
        Vec3 u = V.unit(h);
        for (double s = 0.3; s < len; s += piece * 1.6) {
            double ss = s;
            RuneKit.later((int) Math.round(s / Math.max(1, speed) * 20), () -> {
                Vec3 m = ground(level, V.add(g, u, ss + piece * 0.4));
                PhantomFx.rocks(level, V.up(m, 0.15), 2, 3.2, 0.15);
                WyrdKit.sparks(level, L, V.up(m, 0.2), 4, 2.6, null);
            });
        }
    }
}
