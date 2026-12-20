package mmorpg.fabric.rune;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Obj;
import mmorpg.core.Runes;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vanilla.RigActor;
import mmorpg.fabric.vfx.Vfx;
import mmorpg.fabric.vfx.VfxKit;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-19 일곱째 한정 초월 룬 선왕의 기록 (oath · oathRecord — 6장 「맹세」 의 보상 룬돌 · 사용자 "새 한정 룬까지" — 얼음 · 맹세):
 * <ol>
 * <li>쓸 때: 시전자 발밑 서리 룬 · 손에서 조준한 곳으로 얼음빛 · 그 자리 얼음 마법진이 퍼짐 · 하늘 높이 선왕의 거대한 얼음 칼 (3D 룬 칼 — 칼끝이 아래 · 얼음빛 날 · 금빛 홈)
 * 이 나타나 빛을 모으며 내려옴</li>
 * <li>charge 틱: 칼이 내리꽂힘 — 첫 맥동 (결계의 맥동 위력 mult · 밀쳐냄 knock) · 큰 충격 고리 · 얼음 금 · 눈보라 · 둘레 (반지름 radius) 에 작은 얼음 칼 여덟이
 * 하나씩 내리꽂혀 맹세의 결계</li>
 * <li>gap 틱마다 결계가 맥동 (hits 번 — 첫 맥동 포함): 큰 칼에서 결계 칼로 금빛 줄 · 얼음 고리가 가운데에서 결계까지 퍼짐 · 안의 적 모두 mult · 둔화 slowTicks</li>
 * <li>마지막 맥동 + finish 틱: 칼들이 부서지며 맹세의 파편 (crush — 얼음 파편이 사방으로 · 흰 · 금빛 번쩍 · 밀쳐냄)</li>
 * <li>6돌 「선왕의 환영」 (피해 없음): 큰 칼 뒤에 거대한 선왕의 형상 (얼음빛 빛 몸 — old_king) 이 무릎 꿇고 칼을 함께 꽂음 → 파편 때 눈송이 빛으로 흩어짐</li>
 * </ol>
 * 원소 얼음 (얼음빛 숫자) · 흔들림 없음. 값: rules_more.json RUNES.oath.transcend (0돌 2.5 × 8 + 14 = 34) · rune_break.json oathRecord.
 */
final class RuneOath {
    private RuneOath() {}

    static final String FN = "oathRecord";
    static final double[] ICE = {0.5, 0.84, 1.0};
    static final double[] CORE = {0.94, 0.99, 1.0};
    static final double[] GOLD = {1.0, 0.86, 0.46};
    static final double[] DEEP = {0.16, 0.36, 0.66};
    /** 큰 칼 길이 · 결계 칼 길이 (칸) · 큰 칼이 나타나는 높이 */
    static final double BIG = 9.0;
    static final double SMALL = 3.4;
    static final double SKY = 18;
    /** 결계 칼 수 */
    static final int RING = 8;
    /** 결계 칼이 하나씩 꽂히는 틈 (틱) */
    static final int RING_GAP = 2;

    static void register() {
        RuneCast.register(FN, RuneOath::cast);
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
        double knock = k.numOr("knock", 0.5);
        int slow = (int) k.numOr("slowTicks", 24);
        int lastHit = charge + (hits - 1) * gap;
        int crushAt = lastHit + (int) k.numOr("finish", 14);
        RuneLimited.Tally tally = new RuneLimited.Tally();
        RuneKit.ultSkyFor(sp, level, c, FN, crushAt + 30, null);
        // 칼날 면이 시전자 쪽과 옆 사이 45° (1인칭 · 옆 3인칭 모두 날의 너비가 보이게 — 핏빛 일격과 같음)
        Vec3 toMe = V.flat(V.sub(sp.position(), c));
        Vec3 face = RuneKit.turn(V.len(toMe) > 1e-3 ? V.unit(toMe) : new Vec3(0, 0, 1), 45);
        Vfx.Fx fx = Vfx.at(level, c, crushAt + 40);

        // ---- 쓸 때: 발밑 서리 룬 · 손에서 얼음빛 · 얼음 마법진이 퍼짐 · 종소리
        SkillFx.rune(level, sp.position(), Opt.of("size", 1.5, "life", (charge + 4) / 20.0, "color", ICE, "alpha", 0.9, "rate", 140.0, "progress", 1.0));
        Vec3 hand = V.add(V.up(sp.getEyePosition(), -0.4), V.rightOf(Kit.facingOf(sp)), 0.35);
        RuneKit.flyStreak(level, hand, V.up(c, 0.4), 32, ICE, CORE, 0.9, 0.3);
        RuneKit.selfCue(sp, ICE, CORE, true);
        RuneGlacier.frostSigil(level, c, R * 0.3, ICE, CORE, Opt.of("life", charge / 20.0, "grow", 2.4, "spinRate", 40.0, "alpha", 0.85, "fade", 0.15));
        VfxKit.ring(fx, c, R, GOLD, 0, charge);
        SkillFx.play(level, "block.bell.resonate", c, 0.9, 1.0);
        SkillFx.play(level, "block.amethyst_block.resonate", c, 0.7, 1.2);
        SkillFx.play(level, "beacon.power", sp.position(), 1.5, 0.6);

        // ---- 하늘의 큰 얼음 칼: 높이 SKY 에 작게 나타나 커지며 빛을 모으고 내려옴 → charge − 2 에 내리꽂힘
        double s = RuneProps.scaleFor(BIG, RuneProps.SWORD_LEN);
        double rest = BIG / 2 - 1.2; // 꽂혔을 때 가운데 높이 (칼끝 땅속 1.2칸)
        Vec3 sky0 = V.up(c, SKY);
        Vfx.Prop big = RuneProps.prop(fx, RuneProps.SWORD, sky0, RuneProps.SWORD_MID, RuneProps.along(V.DOWN, face), s * 0.2, ICE, GOLD);
        fx.on(1, () -> big.size(s, charge - 6));
        Vfx.Sprite halo = fx.sprite("glow", V.up(sky0, -BIG / 2)).color(ICE).size(1.2).alpha(0.75);
        halo.to(null, 4.0, charge - 4);
        for (int t = 2; t < charge - 3; t += 2) {
            int tt = t;
            fx.on(tt, () -> {
                Vec3 p = V.up(c, SKY - (SKY - BIG) * 0.35 * tt / charge);
                big.move(p, 2);
                halo.to(V.up(p, -BIG / 2), -1, 2);
                VfxKit.sparks(fx, V.up(p, -BIG / 2), tt % 4 == 0 ? GOLD : ICE, 2, 1.4, 0);
                IceFx.snow(level, V.up(c, 6 + Kit.rand() * 6), 2, R * 0.6, 0.2, 0.02);
            });
        }
        fx.on(charge - 3, () -> {
            halo.remove();
            big.to(V.up(c, rest + 2.4), null, s, 2);
            SkillFx.play(level, "item.trident.riptide_3", c, 0.6, 1.2);
        });
        fx.on(charge - 1, () -> big.to(V.up(c, rest), null, s, 1));

        // ---- 6돌 선왕의 환영: 큰 칼 뒤 (시전자 반대쪽) 에 거대한 선왕 (얼음빛 빛 몸) 이 무릎 꿇고 함께 꽂음 → 파편 때 흩어짐
        RigActor[] king = new RigActor[1];
        if (fin) {
            Vec3 behind = V.add(c, V.flat(V.sub(c, sp.position())).lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : V.unit(V.flat(V.sub(c, sp.position()))), 3.4);
            float yaw = (float) Math.toDegrees(Math.atan2(-(c.x - behind.x), c.z - behind.z));
            // (CI 50560353242: 3.2배는 큰 칼 · 과녁 뒤에 가려 옅게 보였음 → 4.4배 · 테두리 빛 · 칼이 내려오기 시작할 때부터)
            RuneKit.later(Math.max(1, charge - 16), () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                king[0] = RigActor.spawn(level, behind, yaw, new RigActor.Look("/assets/rpg/textures/entity/god/old_king.png", false, null, null, null).light(0xBFE8FF))
                        .outline(0xE8F6FF);
                king[0].scaleTo(4.4F);
                king[0].play("st_offer", 1F);
                VfxKit.burst(fx, V.up(behind, 3.0), 4.0, ICE, 0);
                SkillFx.play(level, "block.beacon.activate", behind, 0.6, 1.0);
            });
            RuneKit.later(crushAt + 2, () -> {
                if (king[0] == null) return;
                Vec3 b = V.up(king[0].position(), 3.0);
                level.sendParticles(ParticleTypes.SNOWFLAKE, b.x, b.y, b.z, 80, 1.6, 2.4, 1.6, 0.06);
                level.sendParticles(ParticleTypes.END_ROD, b.x, b.y, b.z, 30, 1.2, 2.0, 1.2, 0.04);
                king[0].remove();
            });
        }

        // ---- 내리꽂힘 (charge): 첫 맥동 · 밀쳐냄 · 큰 고리 · 금 · 눈보라 → 결계 칼 여덟이 하나씩
        List<Vec3> ring = new ArrayList<>();
        double a0 = Math.atan2(toMe.z, toMe.x) + Math.PI / RING;
        for (int i = 0; i < RING; i++) {
            double a = a0 + i * Math.PI * 2 / RING;
            ring.add(new Vec3(c.x + Math.cos(a) * R, c.y, c.z + Math.sin(a) * R));
        }
        double ss = RuneProps.scaleFor(SMALL, RuneProps.SWORD_LEN);
        RuneKit.later(charge, () -> {
            if (!RuneKit.sameLife(sp, life)) {
                fx.end();
                return;
            }
            pulse(sp, life, level, c, R, P, mult, tally, knock, slow, true);
            RuneKit.novaRing(level, c, 0.6, R * 1.6, ICE, CORE, Opt.of("life", 0.6));
            RuneKit.glowCrack(level, c, R * 0.7, DEEP, ICE, Opt.of("life", (crushAt - charge) / 20.0, "fade", 0.3));
            VfxKit.burst(fx, V.up(c, 1.2), 4.2, ICE, 0);
            VfxKit.burst(fx, V.up(c, 1.4), 2.6, CORE, 1);
            VfxKit.crack(fx, c, R * 0.9, ICE, 0, crushAt - charge);
            VfxKit.sparks(fx, V.up(c, 0.6), GOLD, 12, 2.6, 0);
            IceFx.shards(level, V.up(c, 0.3), 24, 1.2, 0.4, 0.3);
            IceFx.snow(level, V.up(c, 0.6), 40, R * 0.5, 0.5, 0.12);
            RuneKit.zonePulse(level, c, ICE, R, 0.5);
            SkillFx.play(level, "mace.heavy_smash_ground", c, 0.7, 1.2);
            SkillFx.play(level, "block.glass.break", c, 0.6, 1.0);
            SkillFx.play(level, "block.bell.use", c, 0.5, 1.0);
        });
        List<Vfx.Prop> ringProps = new ArrayList<>();
        for (int i = 0; i < RING; i++) {
            Vec3 g = ring.get(i);
            int at = charge + 2 + i * RING_GAP;
            Vec3 out = V.flat(V.sub(g, c));
            RuneKit.later(at - 3, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                Vec3 top = V.up(g, 7);
                // 바깥으로 조금 기운 결계 칼 (칼끝이 땅에 — 날 면은 가운데를 봄)
                Vfx.Prop p = RuneProps.prop(fx, RuneProps.SWORD, top, RuneProps.SWORD_MID, RuneProps.along(V.unit(V.add(V.DOWN, out, -0.12)), out), ss, ICE, GOLD);
                ringProps.add(p);
                p.to(V.up(g, SMALL / 2 - 0.6), null, ss, 3);
            });
            RuneKit.later(at, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                RuneKit.novaRing(level, g, 0.3, 4.0, ICE, CORE, Opt.of("life", 0.35));
                IceFx.shards(level, V.up(g, 0.2), 6, 0.4, 0.3, 0.12);
                SkillFx.play(level, "block.glass.place", g, 0.9 + Kit.rand() * 0.3, 0.8);
            });
        }

        // ---- 맥동 (첫 맥동 뒤 gap 틱마다): 큰 칼 → 결계 칼 금빛 줄 · 얼음 고리 · 안의 적 · 둔화
        for (int i = 1; i < hits; i++) {
            int at = charge + i * gap;
            int idx = i;
            RuneKit.later(at, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                Vec3 hilt = V.up(c, BIG - 1.6);
                for (int j = 0; j < ring.size(); j += (idx % 2 == 0 ? 1 : 2)) RuneKit.flyStreak(level, hilt, V.up(ring.get(j), SMALL - 0.8), 40, GOLD, CORE, 0.5, 0.2);
                RuneKit.novaRing(level, c, R * 0.15, 5.8, ICE, CORE, Opt.of("life", 0.45, "alpha", 0.8));
                RuneGlacier.frostSigil(level, c, R, ICE, CORE, Opt.of("life", 0.4, "alpha", 0.55, "fade", 0.5, "spin", idx * 22.5));
                IceFx.snow(level, V.up(c, 2.5), 10, R * 0.8, 0.3, 0.04);
                SkillFx.play(level, "block.amethyst_block.chime", c, 0.8 + idx * 0.05, 1.0);
                SkillFx.play(level, "block.glass.hit", c, 1.2, 0.6);
                pulse(sp, life, level, c, R, P, mult, tally, 0, slow, false);
            });
        }

        // ---- 맹세의 파편 (crushAt): 칼들이 부서짐 — 얼음 파편이 사방으로 · 흰 · 금빛 번쩍 · 밀쳐냄
        RuneKit.later(crushAt - 4, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            big.size(s * 1.06, 3);
            for (Vfx.Prop p : ringProps) p.size(ss * 1.1, 3);
            SkillFx.play(level, "block.amethyst_block.resonate", c, 1.6, 1.4);
        });
        RuneKit.later(crushAt, () -> {
            if (!RuneKit.sameLife(sp, life)) {
                fx.end();
                return;
            }
            for (LivingEntity e : Kit.around(sp, c, R + 0.5, 4)) {
                RuneLimited.hit(sp, life, e, P, crush, DamageNumbers.Style.SHATTER, tally, x -> RuneKit.knock(x, V.sub(x.position(), c), 0.5, 0.3));
            }
            big.remove();
            for (Vfx.Prop p : ringProps) p.remove();
            Vec3 mid = V.up(c, BIG / 2);
            VfxKit.burst(fx, mid, 6.0, CORE, 0);
            VfxKit.burst(fx, V.up(c, 1.4), 4.6, ICE, 1);
            RuneKit.skyFlare(level, mid, 14, ICE, CORE, Opt.of("life", 0.7));
            RuneKit.novaRing(level, c, 1.0, R * 2.2, CORE, ICE, Opt.of("life", 0.7));
            RuneKit.novaRing(level, c, 0.8, R * 1.4, GOLD, CORE, Opt.of("life", 0.5));
            IceFx.shards(level, mid, 60, 1.6, 0.6, 0.6);
            for (Vec3 g : ring) IceFx.shards(level, V.up(g, 1.6), 14, 0.6, 0.5, 0.4);
            IceFx.snow(level, V.up(c, 1.0), 80, R, 0.8, 0.2);
            level.sendParticles(ParticleTypes.END_ROD, mid.x, mid.y, mid.z, 40, 1.4, 2.4, 1.4, 0.12);
            SkillFx.play(level, "block.glass.break", c, 0.5, 1.6);
            SkillFx.play(level, "block.amethyst_cluster.break", c, 0.6, 1.6);
            SkillFx.play(level, "entity.player.hurt_freeze", c, 0.6, 1.0);
            SkillFx.play(level, "block.bell.resonate", c, 1.2, 1.2);
            RuneKit.later(10, fx::end);
        });
        RuneLimited.saveTally(sp, FN, tally, crushAt + 4);
        return true;
    }

    /** 결계의 맥동 한 번: 안의 적 모두 (첫 맥동은 바깥으로 밀쳐냄) · 둔화 */
    static void pulse(ServerPlayer sp, String life, ServerLevel level, Vec3 c, double R, double P, double mult, RuneLimited.Tally tally, double knock, int slow, boolean first) {
        for (LivingEntity e : Kit.around(sp, c, R + 0.5, 4)) {
            RuneLimited.hit(sp, life, e, P, mult, DamageNumbers.Style.FROST, tally, x -> {
                if (first && knock > 0) RuneKit.knock(x, V.sub(x.position(), c), knock, 0.25);
                if (slow > 0) x.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, slow, 1, false, false, true));
            });
        }
    }
}
