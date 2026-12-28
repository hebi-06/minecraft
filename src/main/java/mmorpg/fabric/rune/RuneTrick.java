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
 * <p>
 * 2026-12-28 연출 강화 (사용자 "로키 룬 리메이크" → 카드 "따로 두고 연출만 강화" — 피해 · 때 · 범위는 그대로): 칠한 묶음 el_shadow (PhantomFx.runeLib
 * trick → 그림자 — 검보라 · 자홍: 분홍 참격 · 터짐 · 고리가 칠한 그림으로 · 환영 묶음은 청록이 섞여 로키 빛과 어긋났음). 붉은 먼지 기둥 대신 진홍 벨벳 막
 * (lk_curtain — 시전자 반대쪽 반원에 세워 땅에서 솟음 · 주름이 일렁임 · 마지막에 땅으로 내려감 = 막이 내림), 균열 그림 대신 로키의 반쪽 가면 (lk_lmask —
 * 나타남 · 숨 쉼 · 할퀼 때 가운데로 달려듦 · 금 · 깨짐), 할큄마다 가운데에 큰 X 자국 (el_shadow_xslash), 무대 위 조명 (el_circus_spot), 깨질 때 조각
 * (el_shadow_shard) · 큰 터짐 (el_shadow_boom).
 * 먼지 (바닐라 dust) 는 모두 뺌.
 */
final class RuneTrick {
    private RuneTrick() {}

    static final String FN = "trickRecord";
    static final double[] PINK = {1.0, 0.36, 0.78};
    static final double[] CORE = {1.0, 0.9, 0.97};
    static final double[] VIOLET = {0.58, 0.28, 1.0};
    static final double[] RED = {0.86, 0.1, 0.2};
    /** 칠한 그림판 (환영 묶음 · 서커스 조명) */
    static final String CURTAIN = "lk_curtain";
    static final String MASK = "lk_lmask";
    static final String XSLASH = "el_shadow_xslash";
    static final String SHARD = "el_shadow_shard";
    static final String BOOM = "el_shadow_boom";
    static final String FLASH = "el_shadow_flash";
    static final String SPOT = "el_circus_spot";
    /** 막 수 (시전자 반대쪽 반원 — 무대 뒤 막: 둘레를 다 두르면 시전자 · 카메라 쪽 시야를 막았음, CI 52200272110) · 벌린 각 · 가면 크기 (칸) */
    static final int PANELS = 7;
    static final double PANEL_ARC = Math.toRadians(170);
    static final double MASK_SIZE = 2.0;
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
        // 거짓의 막 (2026-12-28 칠한 그림): 시전자 반대쪽 반원에 진홍 벨벳 막 PANELS 장 (안 · 밖 두 면 — 무대 뒤 막) — 땅속에서 솟아 (10틱) 주름이 일렁이고
        // 마지막에 땅으로 내려감 (막이 내림)
        double panelW = (R + 0.6) * PANEL_ARC / PANELS * 1.06;
        double farA = V.len(toMe) > 1e-3 ? Math.atan2(-toMe.z, -toMe.x) : 0;
        double panelH = panelW / Math.max(0.2, Vfx.hasSheet(CURTAIN) ? Vfx.sheet(CURTAIN).aspect() : 0.49);
        java.util.List<Vfx.Sprite> curtain = new ArrayList<>();
        if (Vfx.hasSheet(CURTAIN)) {
            for (int i = 0; i < PANELS; i++) {
                double a = farA - PANEL_ARC / 2 + PANEL_ARC * (i + 0.5) / PANELS;
                Vec3 p = new Vec3(c.x + Math.cos(a) * (R + 0.6), c.y, c.z + Math.sin(a) * (R + 0.6));
                org.joml.Quaternionf q = Vfx.look(V.flat(V.sub(c, p)), V.UP);
                for (int side = 0; side < 2; side++) {
                    Vfx.Sprite cs = fx.sprite(CURTAIN, V.up(p, -panelH * 0.55)).fixed(q).size(panelH);
                    if (side == 1) cs.mirror();
                    Vec3 up = V.up(p, panelH * 0.5 - 0.05);
                    int rise = 10 + (i % 3);
                    fx.on(1 + i % 3, () -> cs.to(up, panelH, rise));
                    cs.play(2 + i % 4, 0, 2, 8, true);
                    curtain.add(cs);
                }
            }
        }
        // 무대 위 조명 (서커스 조명 — 위에서 내리비추는 빛 원뿔 · 바닥 웅덩이)
        if (Vfx.hasSheet(SPOT)) {
            double spotH = 10.0;
            RuneKit.later(Math.max(1, charge - 8), () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                Vfx.Fx sf = Vfx.at(level, V.up(c, spotH * 0.5 - 0.3), crushAt - charge + 14);
                sf.sprite(SPOT, V.up(c, spotH * 0.5 - 0.3)).vertical().size(spotH).alpha(0.85).play(0, 0, Vfx.sheet(SPOT).frames(), 3, true)
                        .fade(crushAt - charge + 6, 6);
            });
        }

        // ---- 거울 가면 넷: 둘레에서 하나씩 떠올라 가운데를 봄 (분홍 틈 — 숨 쉬듯)
        List<Vec3> masks = new ArrayList<>();
        for (int i = 0; i < MASKS; i++) {
            // 2026-12-28 가면도 막처럼 시전자 반대쪽 반원 (앞쪽 가면이 카메라 · 1인칭 앞에서 과녁을 가렸음, CI 52202871417)
            double a = Math.atan2(-toMe.z, -toMe.x) + Math.toRadians(-72 + 48 * i);
            if (V.len(toMe) <= 1e-3) a = a0 + i * Math.PI * 2 / MASKS;
            masks.add(new Vec3(c.x + Math.cos(a) * (R - 0.6), c.y + MASK_Y, c.z + Math.sin(a) * (R - 0.6)));
        }
        Vfx.Sprite[] faces = new Vfx.Sprite[MASKS];
        for (int i = 0; i < MASKS; i++) {
            Vec3 m = masks.get(i);
            int at = 2 + i * 3;
            int ii = i;
            RuneKit.later(at, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, m.x, m.y, m.z, 16, 0.3, 0.4, 0.3, 0.05);
                SkillFx.play(level, "entity.illusioner.mirror_move", m, 1.2, 0.6);
                if (!Vfx.hasSheet(MASK)) return;
                // 가면: 0 나타남 → 1 · 2 숨 쉼 (되풀이) — 할퀼 때 3 · 끝에 4 (금) · 5 (깨짐)
                Vfx.Sprite face = fx.sprite(MASK, m).size(MASK_SIZE * 0.4).frame(0);
                faces[ii] = face;
                RuneKit.later(1, () -> face.to(m, MASK_SIZE, 4));
                face.play(fx.age() + 5, 1, 2, 6, true);
            });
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
                        "color", PINK, "aura", VIOLET));
                // 2026-12-28 가면이 가운데로 달려들어 할퀴고 돌아감 · 가운데 큰 X 자국 (엇갈림을 번갈아)
                Vfx.Sprite face = faces[idx % MASKS];
                if (face != null) {
                    face.frame(3);
                    face.to(V.add(m, V.unit(in), 1.4), MASK_SIZE * 1.15, 2);
                    RuneKit.later(3, () -> face.to(m, MASK_SIZE, 4));
                }
                xslash(level, sp, V.up(c, 1.3), R * 1.05, idx % 2 == 0 ? 20 : -20);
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
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, b.x, b.y + 12, b.z, 220, 3, 9, 3, 0.3);
                level.sendParticles(ParticleTypes.END_ROD, b.x, b.y + 12, b.z, 40, 2, 8, 2, 0.06);
                once(level, FLASH, V.up(b, 12), 12, null);
                g.discard();
            });
        }

        // ---- 깨지는 가면 (crushAt): 가면들이 한꺼번에 깨지며 공허 파편
        RuneKit.later(crushAt - 4, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            for (Vfx.Sprite face : faces) {
                if (face == null) continue;
                face.frame(4);
                face.size(MASK_SIZE * 1.1);
            }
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
            RuneKit.novaRing(level, c, 0.8, R * 1.3, PINK, CORE, Opt.of("life", 0.5));
            tiledOnce(level, BOOM, mid, R * 1.2, null, farEye(mid));
            once(level, FLASH, mid, R * 0.9, farEye(mid));
            // 가면이 깨져 거울 조각 · 막이 땅으로 내려감 (막이 내림)
            for (int i = 0; i < MASKS; i++) {
                Vec3 m = masks.get(i);
                Vfx.Sprite face = faces[i];
                if (face != null) {
                    face.frame(5);
                    face.fade(fx.age(), 5);
                }
                once(level, SHARD, m, 2.6, null);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, m.x, m.y, m.z, 30, 0.4, 0.4, 0.4, 0.15);
            }
            for (int i = 0; i < curtain.size(); i++) {
                Vfx.Sprite cs = curtain.get(i);
                cs.to(V.up(cs.pos(), -panelH - 0.5), panelH, 6 + (i / 2) % 3);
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

    // ------------------------------------------------------------ 2026-12-28 칠한 그림 (환영 묶음)

    /** 가운데 큰 X 자국 (2 × 2 조각 · 카메라를 봄 · 1틱마다 칸) — 눈이 가까운 사람 (1인칭) 에게는 보내지 않음 */
    static void xslash(ServerLevel level, ServerPlayer sp, Vec3 at, double size, double roll) {
        if (!Vfx.hasSheet(XSLASH + "_00")) return;
        int frames = Vfx.sheet(XSLASH + "_00").frames();
        Vfx.Fx fx = Vfx.at(level, at, frames + 4, farEye(at));
        double t = size / 2;
        for (int rr = 0; rr < 2; rr++) {
            for (int cc = 0; cc < 2; cc++) {
                Vfx.Sprite s = fx.sprite(XSLASH + "_" + rr + cc, at);
                s.roll(roll, 0);
                s.size(t).offset((cc - 0.5) * t, (0.5 - rr) * t);
                s.play(0, 0, frames, 1, false);
            }
        }
    }

    /** 2 × 2 조각 그림 한 번 (이름_rc · q null = 카메라를 봄) */
    static void tiledOnce(ServerLevel level, String base, Vec3 at, double size, org.joml.Quaternionf q, java.util.function.Predicate<ServerPlayer> who) {
        if (!Vfx.hasSheet(base + "_00")) return;
        int frames = Vfx.sheet(base + "_00").frames();
        Vfx.Fx fx = who == null ? Vfx.at(level, at, frames + 4) : Vfx.at(level, at, frames + 4, who);
        double t = size / 2;
        for (int rr = 0; rr < 2; rr++) {
            for (int cc = 0; cc < 2; cc++) {
                Vfx.Sprite s = fx.sprite(base + "_" + rr + cc, at);
                if (q != null) s.fixed(q);
                s.size(t).offset((cc - 0.5) * t, (0.5 - rr) * t);
                s.play(0, 0, frames, 1, false);
            }
        }
    }

    /** 한 장 그림 한 번 (카메라를 봄 · 1틱마다 칸) */
    static void once(ServerLevel level, String sheet, Vec3 at, double size, java.util.function.Predicate<ServerPlayer> who) {
        if (!Vfx.hasSheet(sheet)) return;
        int frames = Vfx.sheet(sheet).frames();
        Vfx.Fx fx = who == null ? Vfx.at(level, at, frames + 4) : Vfx.at(level, at, frames + 4, who);
        fx.sprite(sheet, at).size(size).play(0, 0, frames, 1, false);
    }

    /** 눈이 at 에서 2.2칸 밖인 사람만 (1인칭 화면을 덮지 않게) */
    static java.util.function.Predicate<ServerPlayer> farEye(Vec3 at) {
        return p -> p.getEyePosition().distanceTo(at) > 2.2;
    }
}
