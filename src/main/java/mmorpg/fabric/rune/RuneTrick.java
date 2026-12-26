package mmorpg.fabric.rune;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Obj;
import mmorpg.core.Runes;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import mmorpg.fabric.vfx.VfxKit;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-27 여덟째 한정 초월 룬 속이는 자의 기록 (trick · trickRecord — 8장 「아버지」 의 룬돌 · 주간 레이드 로키 20% — 사용자 카드 "한정 룬 「속이는 자의 기록」"):
 * <ol>
 * <li>쓸 때: 시전자 발밑 분홍 룬 · 손에서 조준한 곳으로 분홍 빛 · 그 자리 둘레 (반지름 radius) 에 붉은 거짓의 막이 솟고 거울 가면 넷 (분홍 틈 — 가운데를 봄) 이
 *     하나씩 떠오름</li>
 * <li>charge 틱부터 gap 틱마다 (hits 번): 가면 하나가 차례로 가운데를 향해 공허 손톱으로 할큄 — 안의 적 모두 mult · 가운데로 끌어당김 (pull) · 둔화 slowTicks</li>
 * <li>마지막 할큄 + finish 틱: 가면들이 한꺼번에 깨지며 공허 파편 (crush — 분홍 · 흰 번쩍 · 거꾸로 이는 보라 가루)</li>
 * <li>6돌 「로키의 인사」 (피해 없음): 막 뒤에서 거대한 로키 (거울 모습) 가 나타나 깊이 인사 → 파편 때 분홍 빛으로 흩어짐</li>
 * </ol>
 * 무속성 (흰 숫자 — 치명타는 규칙대로) · 흔들림 없음. 값: rules_more.json RUNES.trick.transcend (0돌 2.5 × 8 + 14 = 34) · rune_break.json trickRecord.
 */
final class RuneTrick {
    private RuneTrick() {}

    static final String FN = "trickRecord";
    static final double[] PINK = {1.0, 0.36, 0.78};
    static final double[] CORE = {1.0, 0.9, 0.97};
    static final double[] VIOLET = {0.58, 0.28, 1.0};
    static final double[] RED = {0.86, 0.1, 0.2};
    static final DustParticleOptions CURTAIN = new DustParticleOptions(0xB00D28, 1.25F);
    static final DustParticleOptions FRINGE = new DustParticleOptions(0xFFD36B, 1.1F);
    static final DustParticleOptions PINK_DUST = new DustParticleOptions(0xFF5CC8, 1.3F);
    /** 가면 수 · 높이 (칸) */
    static final int MASKS = 4;
    static final double MASK_Y = 2.6;
    /** 6돌 로키의 거울 모습 (보스 소품 — 키 약 28칸) */
    static final String GIANT = "rpg:prop_loki_mirror";

    static void register() {
        RuneCast.register(FN, RuneTrick::cast);
    }

    static boolean cast(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        boolean fin = RuneLimited.finale(sp, r);
        double R = k.num("radius");
        Vec3 c = RuneKit.groundAim(sp, k.numOr("range", 20));
        int charge = (int) k.num("charge");
        int gap = (int) k.num("gap");
        int hits = (int) k.num("hits");
        double mult = k.num("mult");
        double crush = k.num("crush");
        double pull = k.numOr("pull", 0.25);
        int slow = (int) k.numOr("slowTicks", 24);
        int lastHit = charge + (hits - 1) * gap;
        int crushAt = lastHit + (int) k.numOr("finish", 14);
        RuneLimited.Tally tally = new RuneLimited.Tally();
        RuneKit.ultSkyFor(sp, level, c, FN, crushAt + 30, null);
        Vec3 toMe = V.flat(V.sub(sp.position(), c));
        double a0 = V.len(toMe) > 1e-3 ? Math.atan2(toMe.z, toMe.x) + Math.PI / MASKS : 0;
        Vfx.Fx fx = Vfx.at(level, c, crushAt + 40);

        // ---- 쓸 때: 발밑 분홍 룬 · 손에서 분홍 빛 · 거짓의 막이 솟음
        SkillFx.rune(level, sp.position(), Opt.of("size", 1.5, "life", (charge + 4) / 20.0, "color", PINK, "alpha", 0.9, "rate", 140.0, "progress", 1.0));
        Vec3 hand = V.add(V.up(sp.getEyePosition(), -0.4), V.rightOf(Kit.facingOf(sp)), 0.35);
        RuneKit.flyStreak(level, hand, V.up(c, 0.4), 32, PINK, CORE, 0.9, 0.3);
        RuneKit.selfCue(sp, PINK, CORE, true);
        VfxKit.ring(fx, c, R, PINK, 0, crushAt);
        SkillFx.play(level, "entity.illusioner.prepare_mirror", c, 0.9, 1.0);
        SkillFx.play(level, "block.wool.place", c, 0.6, 1.0);
        // 거짓의 막 (2026-12-27): 둘레에 세로 주름 (막의 골) — 막이 바닥에서 솟아 6칸까지 (예전엔 높이를 무작위로 흩뿌려 영상에서 붉은 점이 화면 곳곳에 튀었음 —
        // CI 51981964027). 골 24 개 · 안 · 밖 번갈아 (주름) · 0.7칸 간격 세로 줄 · 위 끝은 금빛 술
        for (int t = 0; t < crushAt; t += 4) {
            int tt = t;
            RuneKit.later(tt, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                double h = Math.min(6.0, 0.8 + tt * 0.3);
                for (int i = 0; i < 24; i++) {
                    double a = Math.PI * 2 * i / 24;
                    double rr = R + (i % 2 == 0 ? 0.45 : 0.85);
                    double x = c.x + Math.cos(a) * rr;
                    double z = c.z + Math.sin(a) * rr;
                    for (double y = 0.2; y <= h; y += 0.7) level.sendParticles(CURTAIN, x, c.y + y, z, 1, 0, 0, 0, 0);
                    if (i % 2 == 0) level.sendParticles(FRINGE, x, c.y + h + 0.15, z, 1, 0, 0, 0, 0);
                }
            });
        }

        // ---- 거울 가면 넷: 둘레에서 하나씩 떠올라 가운데를 봄 (분홍 틈 — 숨 쉬듯)
        List<Vec3> masks = new ArrayList<>();
        for (int i = 0; i < MASKS; i++) {
            double a = a0 + i * Math.PI * 2 / MASKS;
            masks.add(new Vec3(c.x + Math.cos(a) * (R - 0.6), c.y + MASK_Y, c.z + Math.sin(a) * (R - 0.6)));
        }
        for (int i = 0; i < MASKS; i++) {
            Vec3 m = masks.get(i);
            Vec3 in = V.flat(V.sub(c, m));
            int at = 2 + i * 3;
            RuneKit.later(at, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, m.x, m.y, m.z, 16, 0.3, 0.4, 0.3, 0.05);
                SkillFx.play(level, "entity.illusioner.mirror_move", m, 1.2, 0.6);
            });
            for (int t = at; t < crushAt; t += 6) {
                int tt = t;
                RuneKit.later(t, () -> {
                    if (!RuneKit.sameLife(sp, life)) return;
                    double breathe = 1.0 + 0.12 * Math.sin(tt * 0.4);
                    RuneKit.rfx2(level, "rift", m, Opt.of("dir", in, "size", 1.3 * breathe, "life", 0.35, "alpha", 0.9, "fade", 0.4), PINK, CORE);
                });
            }
        }

        // ---- 할큄 (charge 부터 gap 틱마다 — 가면이 차례로): 공허 손톱 · 안의 적 · 끌어당김 · 둔화
        for (int i = 0; i < hits; i++) {
            int at = charge + i * gap;
            int idx = i;
            RuneKit.later(at, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                Vec3 m = masks.get(idx % MASKS);
                Vec3 in = V.flat(V.sub(c, m));
                Vec3 mid = V.up(V.add(m, in, R * 0.45), -0.8);
                SkillFx.arc(level, mid, in, Opt.of("shape", "heavy", "flip", idx % 2 == 0, "size", R * 0.9, "life", 0.3, "speed", 0.0, "spin", idx % 2 == 0 ? 50 : -50,
                        "color", VIOLET, "aura", PINK));
                RuneKit.novaRing(level, c, R * 0.2, 3.0, PINK, CORE, Opt.of("life", 0.35, "alpha", 0.8));
                VfxKit.sparks(fx, V.up(c, 0.8), PINK, 6, 1.8, 0);
                SkillFx.play(level, "entity.phantom.bite", c, 0.9 + idx * 0.04, 0.9);
                SkillFx.play(level, "entity.player.attack.sweep", c, 0.7, 0.7);
                for (LivingEntity e : Kit.around(sp, c, R + 0.5, 4)) {
                    RuneLimited.hit(sp, life, e, P, mult, DamageNumbers.Style.HAND, tally, x -> {
                        Vec3 to = V.flat(V.sub(c, x.position()));
                        if (V.len(to) > 0.8 && pull > 0) Kit.knockback(x, V.unit(to).x * pull, V.unit(to).z * pull, 0.05);
                        if (slow > 0) x.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, slow, 1, false, false, true));
                    });
                }
            });
        }

        // ---- 6돌 로키의 인사: 막 뒤 (시전자 반대쪽) 에 거대한 로키 (거울 모습) 가 나타나 깊이 인사 → 파편 때 분홍 빛으로 흩어짐
        BedrockMob[] giant = new BedrockMob[1];
        if (fin) {
            Vec3 away = V.len(toMe) > 1e-3 ? V.unit(toMe) : new Vec3(0, 0, 1);
            Vec3 behind = V.add(c, away, -(R + 9.0)); // 2026-12-27 더 뒤로 (키 약 28칸 — 가까우면 다리만 보였음)
            float yaw = (float) Math.toDegrees(Math.atan2(-away.x, away.z));
            RuneKit.later(Math.max(1, charge - 12), () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                try {
                    giant[0] = mmorpg.fabric.boss.BossKit.spawn(level, GIANT, behind, yaw);
                } catch (RuntimeException e) {
                    giant[0] = null;
                }
                if (giant[0] == null) return;
                giant[0].setNoAi(true);
                giant[0].playAnimation("animation.rpg.prop.loki_mirror.appear", "rpg_atk", "0");
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, behind.x, behind.y + 10, behind.z, 120, 3, 8, 3, 0.2);
                SkillFx.play(level, "entity.illusioner.cast_spell", behind, 0.6, 1.2);
            });
            RuneKit.later(charge + 16, () -> {
                if (giant[0] != null && !giant[0].isRemoved()) giant[0].playAnimation("animation.rpg.prop.loki_mirror.laugh", "rpg_atk", "0");
            });
            RuneKit.later(crushAt + 2, () -> {
                BedrockMob g = giant[0];
                if (g == null || g.isRemoved()) return;
                Vec3 b = g.position();
                level.sendParticles(PINK_DUST, b.x, b.y + 12, b.z, 160, 3, 9, 3, 0);
                level.sendParticles(ParticleTypes.END_ROD, b.x, b.y + 12, b.z, 40, 2, 8, 2, 0.06);
                g.discard();
            });
        }

        // ---- 깨지는 가면 (crushAt): 가면들이 한꺼번에 깨지며 공허 파편
        RuneKit.later(crushAt - 4, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            for (Vec3 m : masks) RuneKit.rfx2(level, "rift", m, Opt.of("dir", V.flat(V.sub(c, m)), "size", 2.0, "life", 0.25, "alpha", 1.0, "fade", 0.2), PINK, CORE);
            SkillFx.play(level, "block.amethyst_block.resonate", c, 1.6, 1.4);
        });
        RuneKit.later(crushAt, () -> {
            if (!RuneKit.sameLife(sp, life)) {
                fx.end();
                return;
            }
            for (LivingEntity e : Kit.around(sp, c, R + 0.5, 4)) {
                RuneLimited.hit(sp, life, e, P, crush, DamageNumbers.Style.SOULSTORM, tally, x -> RuneKit.knock(x, V.sub(x.position(), c), 0.45, 0.3));
            }
            Vec3 mid = V.up(c, 1.8);
            VfxKit.burst(fx, mid, 5.4, CORE, 0);
            VfxKit.burst(fx, V.up(c, 1.2), 4.2, PINK, 1);
            RuneKit.skyFlare(level, mid, 12, PINK, CORE, Opt.of("life", 0.7));
            RuneKit.novaRing(level, c, 1.0, R * 2.0, CORE, PINK, Opt.of("life", 0.7));
            RuneKit.novaRing(level, c, 0.8, R * 1.3, VIOLET, CORE, Opt.of("life", 0.5));
            for (Vec3 m : masks) {
                level.sendParticles(PINK_DUST, m.x, m.y, m.z, 30, 0.5, 0.5, 0.5, 0);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, m.x, m.y, m.z, 30, 0.4, 0.4, 0.4, 0.15);
            }
            level.sendParticles(ParticleTypes.END_ROD, mid.x, mid.y, mid.z, 40, 1.4, 1.6, 1.4, 0.12);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y + 0.5, c.z, 160, R * 0.4, 0.4, R * 0.4, 0.2);
            SkillFx.play(level, "block.glass.break", c, 0.6, 1.6);
            SkillFx.play(level, "block.amethyst_cluster.break", c, 0.7, 1.4);
            SkillFx.play(level, "entity.witch.celebrate", c, 0.7, 1.0);
            RuneKit.later(10, fx::end);
        });
        RuneLimited.saveTally(sp, FN, tally, crushAt + 4);
        return true;
    }
}
