package mmorpg.fabric.job;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import mmorpg.core.Jobs;
import mmorpg.fabric.rune.IceFx;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneProps;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 2027-01-02 정령술사 줄 (정령술사 · 엘리멘탈리스트 · 스피릿 브롤러) 이 함께 쓰는 다섯 속성의 그림 · 소리: 속성 빛 · 그 속성의 칠한 묶음 (불 = 용 · 물 = 물결 · 번개 = 전격 ·
 * 얼음 = 서리 · 바위 = 곰), 물들인 직업 ({@link #tint} — 피해 숫자 · 맞은 자리가 그 속성의 색), 정령이 나타남 · 흩어짐 · 지나간 자리 · 탄 · 맞은 자리 · 폭발.
 * 화면은 흔들지 않음 · 하늘 배경은 깔지 않음 (사용자 "화면 흔들림은 넣지마" · "배경은 다 지우자").
 */
final class SpiritFx {
    private SpiritFx() {}

    static final String FIRE = "fire";
    static final String WATER = "water";
    static final String THUNDER = "thunder";
    static final String ICE = "ice";
    static final String ROCK = "rock";
    static final List<String> ALL = List.of(FIRE, WATER, THUNDER, ICE, ROCK);

    /** 속성 빛 (rules ELEMENTS 와 같은 값 — 배열은 따로: PhantomFx.painter 가 이 배열을 그 속성의 묶음으로 칠함) */
    private static final double[][] GLOWS = {{1.0, 0.42, 0.1}, {0.18, 0.5, 1.0}, {0.72, 0.38, 1.0}, {0.5, 0.9, 1.0}, {0.8, 0.56, 0.2}};
    private static final double[][] CORES = {{1.0, 0.9, 0.55}, {0.7, 0.92, 1.0}, {0.97, 0.88, 1.0}, {0.94, 0.99, 1.0}, {1.0, 0.86, 0.5}};

    private static int idx(String el) {
        int i = ALL.indexOf(el);
        return i < 0 ? 0 : i;
    }

    static double[] glow(String el) {
        return GLOWS[idx(el)];
    }

    static double[] core(String el) {
        return CORES[idx(el)];
    }

    /** 그 속성의 칠한 묶음 */
    static PhantomFx.Lib lib(String el) {
        return switch (el) {
            case WATER -> PhantomFx.WATER;
            case THUNDER -> PhantomFx.VOLT;
            case ICE -> PhantomFx.FROST;
            case ROCK -> PhantomFx.BEAR;
            default -> PhantomFx.DRAGONL;
        };
    }

    /** 직업 첫째 빛 → 묶음: 물들인 직업은 그 속성 · 아니면 정령의 민트빛 (사신 묶음 — 청록 혼빛) */
    static PhantomFx.Lib libOf(double[] glow0) {
        for (String el : ALL) if (glow(el) == glow0) return lib(el);
        return PhantomFx.REAP;
    }

    private static final Map<String, Jobs.Job> TINTS = new HashMap<>();

    /** 직업 j 를 속성 el 의 빛으로 (그림 · 숫자 그라데이션 — id · 스킬 · 특성은 그대로) */
    static Jobs.Job tint(Jobs.Job j, String el) {
        if (j == null || !ALL.contains(el)) return j;
        return TINTS.computeIfAbsent(j.id() + "|" + el, x -> new Jobs.Job(j.id(), j.name(), j.weapons(), j.stats(), j.rune(), j.ready(), j.scale(), j.role(), j.line(),
                new double[][] {glow(el), core(el)}, j.trait(), j.skills(), j.base(), j.path()));
    }

    // ------------------------------------------------------------ 자리

    /** 땅 높이로 내린 자리 */
    static Vec3 ground(ServerLevel level, Vec3 p) {
        return new Vec3(p.x, RuneKit.groundAt(level, V.up(p, 0.6), p.y), p.z);
    }

    /** 둘레 (가운데 c · 반지름 r · 각 도) 의 땅 */
    static Vec3 around(ServerLevel level, Vec3 c, double r, double deg) {
        double a = Math.toRadians(deg);
        return ground(level, V.add(c, new Vec3(Math.cos(a), 0, Math.sin(a)), r));
    }

    /** 맞을 적이 그 사이 쓰러졌으면 그 자리 둘레 r 칸에서 가장 가까운 적 (없으면 null) */
    static LivingEntity heir(ServerPlayer sp, LivingEntity t, Vec3 last, double r) {
        if (t != null && t.isAlive() && !t.isRemoved() && t.getHealth() > 0) return t;
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : Kit.around(sp, last, r, 3)) {
            double d = e.position().distanceToSqr(last);
            if (d < bd) {
                bd = d;
                best = e;
            }
        }
        return best;
    }

    // ------------------------------------------------------------ 나타남 · 흩어짐 · 지나간 자리

    /** 정령이 나타남 (at = 발 · size = 몸 높이 칸): 제 속성의 빛이 터지며 · 땅 고리 · 속성마다 한 겹 */
    static void appear(ServerLevel level, String el, Vec3 at, double size) {
        PhantomFx.Lib L = lib(el);
        Vec3 c = V.up(at, size * 0.45);
        PhantomFx.burst(level, L, c, Math.min(1.9, 0.5 + size * 0.45), null);
        PhantomFx.shock(level, L, ground(level, at), 1.2 + size * 1.5, 1);
        switch (el) {
            case FIRE -> {
                for (int i = 0; i < 3; i++) PhantomFx.flame(level, L, around(level, at, size * 0.45, i * 120 + 30), 0.8 + size * 0.5, 1);
                SkillFx.play(level, "item.firecharge.use", at, 1.1, 0.7);
            }
            case WATER -> {
                WaterArt.splash(level, at, 0.8 + size * 0.7, 0.5, null);
                SkillFx.play(level, "entity.generic.splash", at, 1.1, 0.8);
            }
            case THUNDER -> {
                RuneArt.volt(level, V.up(at, 0.1), 0.8 + size * 0.5, 0.35, Opt.empty());
                SkillFx.play(level, "item.trident.thunder", at, 1.7, 0.35);
            }
            case ICE -> {
                IceFx.shards(level, c, 14, size * 0.35, size * 0.35, 0.16);
                IceFx.snow(level, c, 12, size * 0.5, size * 0.5, 0.05);
                SkillFx.play(level, "block.glass.break", at, 1.5, 0.5);
                SkillFx.play(level, "block.powder_snow.break", at, 0.9, 0.9);
            }
            default -> {
                PhantomFx.rocks(level, V.up(at, 0.3), (int) Math.round(4 + size * 2), 4.2, 0.16 + size * 0.02);
                PhantomFx.dust(level, L, ground(level, at), 1.2 + size * 0.5);
                SkillFx.play(level, "block.stone.break", at, 0.7, 1.0);
            }
        }
    }

    /** 정령이 흩어짐 (곁에서 떠남 · 스킬이 끊김): 작은 빛 · 불티 */
    static void vanish(ServerLevel level, String el, Vec3 at, double size) {
        PhantomFx.Lib L = lib(el);
        Vec3 c = V.up(at, size * 0.45);
        PhantomFx.flash(level, L, c, 0.6 + size * 0.7);
        PhantomFx.embers(level, L, c, 5 + (int) (size * 2), 0.5 + size * 0.5, 0.26, 14);
    }

    /** 달리는 정령의 발자국 (2틱마다 — at = 발 · size = 몸 높이 칸) */
    static void trail(ServerLevel level, String el, Vec3 at, double size) {
        PhantomFx.Lib L = lib(el);
        switch (el) {
            case FIRE -> {
                PhantomFx.flame(level, L, ground(level, at), 0.5 + size * 0.45, 1);
                PhantomFx.embers(level, L, V.up(at, size * 0.3), 3, 0.7, 0.24, 12);
            }
            case WATER -> {
                WaterArt.splashDots(level, V.up(at, size * 0.3), 10, 0.3 + size * 0.12, 0.2, null);
                WaterArt.drops(level, V.up(at, size * 0.35), 3, 0.8, 0.22, 12);
            }
            case THUNDER -> {
                Vec3 a = V.add(V.up(at, size * 0.4), new Vec3(Kit.rand() - 0.5, Kit.rand() - 0.5, Kit.rand() - 0.5), size * 0.9);
                Vec3 b = V.add(V.up(at, size * 0.4), new Vec3(Kit.rand() - 0.5, Kit.rand() - 0.5, Kit.rand() - 0.5), size * 0.9);
                RuneArt.arc(level, a, b, 0.2, Opt.empty());
                SkillFx.particle(level, ParticleTypes.ELECTRIC_SPARK, V.up(at, size * 0.4), 5, size * 0.3, 0.12);
            }
            case ICE -> {
                IceFx.snow(level, V.up(at, 0.3), 8, 0.35 + size * 0.1, 0.25, 0.03);
                PhantomFx.crackS(level, L, ground(level, at), 1.0 + size * 0.35);
            }
            default -> {
                PhantomFx.dust(level, L, ground(level, at), 0.7 + size * 0.3);
                PhantomFx.rocks(level, V.up(at, 0.2), 2, 2.8, 0.14);
            }
        }
    }

    // ------------------------------------------------------------ 탄 · 맞은 자리 · 폭발

    /** 작은 속성 탄 하나 (from → to · ticks 틱에 닿음 · size = 굵기 칸) */
    static void shot(ServerLevel level, String el, Vec3 from, Vec3 to, int ticks, double size) {
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        if (len < 0.2) return;
        Vec3 u = V.scale(d, 1 / len);
        double life = Math.max(0.05, ticks / 20.0);
        switch (el) {
            case WATER -> {
                WaterArt.jet(level, from, to, size * 0.8, life + 0.12, Opt.empty());
                WaterArt.drops(level, to, 4, 0.9, 0.26, 12);
            }
            case THUNDER -> {
                RuneArt.arc(level, from, to, life + 0.1, Opt.of("flash", 1.0));
                RuneArt.flash(level, from, size * 1.6, null);
            }
            case ICE -> JobFx.spell(level, 1, from, to, size * 1.5, life, glow(ICE), core(ICE));
            case ROCK -> {
                double g = 14;
                Vec3 vel = new Vec3(d.x / life, d.y / life + g * life / 2, d.z / life);
                PhantomFx.lob(level, PhantomFx.BEAR, "shard", from, vel, g, life, size * 1.9, null);
                PhantomFx.lob(level, PhantomFx.BEAR, "shard", V.up(from, 0.15), V.scale(vel, 0.96), g, life, size * 1.2, null);
            }
            default -> JobFx.comet(level, from, u, size * 1.7, len / life, life, glow(FIRE), core(FIRE), Opt.empty());
        }
    }

    /** 탄을 쏘는 소리 */
    static void shotSound(ServerLevel level, String el, Vec3 at) {
        switch (el) {
            case WATER -> SkillFx.play(level, "item.trident.riptide_1", at, 1.7, 0.35);
            case THUNDER -> SkillFx.play(level, "entity.firework_rocket.blast", at, 1.7, 0.45);
            case ICE -> SkillFx.play(level, "block.amethyst_block.chime", at, 1.9, 0.6);
            case ROCK -> SkillFx.play(level, "block.deepslate.break", at, 0.9, 0.7);
            default -> SkillFx.play(level, "entity.blaze.shoot", at, 1.5, 0.35);
        }
    }

    /**
     * 정령이 친 자리 (power 1 = 보통 · 1.5 = 센 타격 · 2 = 마무리): 그 속성 빛의 맞은 자리 (JobImpact — 큰 타격 그림 · 멈칫 · 움찔) + 속성마다 한 겹. 한 틱에 여섯까지
     */
    static void hit(ServerPlayer sp, LivingEntity e, Jobs.Job tj, String el, double power) {
        if (e == null || !(e.level() instanceof ServerLevel level) || !RuneKit.fxQuota("spiritHit", 6)) return;
        JobImpact.hit(sp, e, tj, power);
        Vec3 b = Kit.bodyPoint(e);
        Vec3 feet = e.position();
        double pad = Kit.bodyPad(e);
        switch (el) {
            case FIRE -> {
                PhantomFx.flame(level, PhantomFx.DRAGONL, ground(level, feet), (1.3 + pad) * (0.7 + power * 0.4), 1);
                SkillFx.play(level, "entity.blaze.hurt", b, 0.7, 0.4);
            }
            case WATER -> {
                WaterArt.splash(level, ground(level, feet), (1.3 + pad) * (0.7 + power * 0.35), 0.45, null);
                SkillFx.play(level, "entity.generic.splash", b, 1.3, 0.6);
            }
            case THUNDER -> {
                for (int i = 0; i < 2; i++) {
                    double a = Kit.rand() * Math.PI * 2;
                    RuneArt.arc(level, b, V.add(b, new Vec3(Math.cos(a), (Kit.rand() - 0.3) * 0.8, Math.sin(a)), 1.1 + pad), 0.2, Opt.of("flash", 1.0));
                }
                SkillFx.play(level, "entity.lightning_bolt.impact", b, 1.5, 0.35);
            }
            case ICE -> {
                IceFx.shards(level, b, 12, 0.35 + pad * 0.4, 0.4, 0.2);
                SkillFx.play(level, "block.glass.break", b, 1.1, 0.55);
            }
            default -> {
                PhantomFx.rocks(level, b, (int) Math.round(3 + power * 2), 4.2, 0.2);
                SkillFx.play(level, "item.mace.smash_ground", b, 0.9, 0.6);
            }
        }
    }

    /** 속성 폭발 (땅 g · 반지름 rad): 큰 폭발 · 땅 충격파 + 속성마다 한 겹 (불기둥 · 물기둥 · 벼락 · 얼음 가시 · 바위 가시) */
    static void boom(ServerLevel level, String el, Vec3 g, double rad) {
        PhantomFx.Lib L = lib(el);
        PhantomFx.boom(level, L, V.up(g, 0.4), rad * 0.85, null);
        switch (el) {
            case FIRE -> {
                int n = Math.max(4, (int) Math.round(rad * 2.2));
                for (int i = 0; i < n; i++) {
                    Vec3 p = around(level, g, rad * 0.75, i * 360.0 / n);
                    RuneKit.later(i % 2, () -> PhantomFx.flame(level, L, p, 1.3 + rad * 0.25, 1));
                }
                SkillFx.play(level, "entity.blaze.shoot", g, 0.6, 1.0);
                SkillFx.play(level, "entity.generic.explode", g, 1.2, 0.5);
            }
            case WATER -> {
                WaterArt.geyser(level, g, 2.2 + rad * 0.9, 2, null);
                WaterArt.pool(level, g, rad * 0.8, 24, 0.9);
                SkillFx.play(level, "entity.hostile.splash", g, 0.7, 1.1);
                SkillFx.play(level, "item.trident.riptide_3", g, 0.9, 0.6);
            }
            case THUNDER -> {
                RuneArt.thunder(level, g, 8 + rad, 0.4, Opt.empty());
                RuneArt.volt(level, V.up(g, 0.1), rad * 0.9, 0.5, Opt.empty());
                SkillFx.play(level, "entity.lightning_bolt.impact", g, 0.9, 0.9);
                SkillFx.play(level, "item.trident.thunder", g, 1.2, 0.7);
            }
            case ICE -> {
                int n = Math.max(4, (int) Math.round(rad * 2));
                for (int i = 0; i < n; i++) {
                    Vec3 p = around(level, g, rad * (0.45 + 0.35 * (i % 2)), i * 360.0 / n + Kit.rand() * 20);
                    double h = 0.9 + rad * 0.2 + Kit.rand() * 0.6;
                    RuneKit.later(i % 3, () -> RuneProps.iceSpike(level, p, h, 14, Kit.rand() * 360));
                }
                IceFx.snow(level, V.up(g, 0.8), 30, Math.min(1.0, rad * 0.35), 0.5, 0.05); // 넓게 뿌리면 1인칭 눈앞의 눈송이가 화면을 덮음
                SkillFx.play(level, "block.glass.break", g, 0.7, 1.1);
                SkillFx.play(level, "block.powder_snow.break", g, 0.6, 1.2);
            }
            default -> {
                int n = Math.max(4, (int) Math.round(rad * 1.6));
                for (int i = 0; i < n; i++) {
                    Vec3 p = around(level, g, rad * (0.5 + 0.3 * (i % 2)), i * 360.0 / n + Kit.rand() * 20);
                    double s = 0.5 + rad * 0.08 + Kit.rand() * 0.2;
                    RuneKit.later(i % 3, () -> EarthFx.spike3d(level, p, s, 0.1, 0.6, glow(ROCK)));
                }
                PhantomFx.rocks(level, V.up(g, 0.3), (int) Math.round(6 + rad * 2), 5.5, 0.3);
                SkillFx.play(level, "item.mace.smash_ground_heavy", g, 0.8, 1.1);
                SkillFx.play(level, "block.deepslate.break", g, 0.6, 1.1);
            }
        }
    }

    /** 꽁꽁 얼림: 몸을 가둔 얼음 덩어리 · 서리 (ticks 틱 — 기절은 부르는 쪽) */
    static void freeze(LivingEntity e, int ticks) {
        if (!(e.level() instanceof ServerLevel level) || !RuneKit.fxQuota("spiritFreeze", 4)) return;
        IceFx.encase(level, e, e.position(), ticks);
        JobFx.frost(e, glow(ICE), core(ICE), ticks);
    }
}
