package mmorpg.fabric.rune;

import java.util.function.Predicate;
import mmorpg.core.Obj;
import mmorpg.core.Runes;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-28 아홉째 한정 초월 룬 프레이의 검 (freyr · freyrSword — 사용자 "연속참이하는 한정 룬 만들거임 그냥 주위에 많은 참격으로 베는건데 쿨타임이 짧음" ·
 * 카드 컨셉 "프레이의 검 — 스스로 싸우는 신의 검이 내 주위를 돌며 연속으로 벰" · "12초 너무 짧은거 같은데 20초로 하자"):
 * <ol>
 * <li>쓸 때: 머리 위 하늘에서 햇빛 기둥과 함께 신의 검 (3D — tools/vfx_freyr.py freyr_sword · 금빛 외곽 빛) 이 칼끝을 아래로 나타나 둘레로 내려옴</li>
 * <li>charge 틱부터: 검이 칼끝을 바깥으로 눕혀 시전자 둘레를 돎 (gap 틱에 한 바퀴 — 몸을 따라감). 한 바퀴마다 (hits 번) 둘레 radius 칸 적 모두 mult
 *     (흰 기울임 숫자) · 금빛 한 바퀴 베기 (칠한 묶음 ak — spin) · 둘레에 초승달 참격 셋 · 맞은 적에 X 베기</li>
 * <li>마지막 바퀴 + finish 틱: 검이 앞 하늘로 솟았다 칼끝부터 땅에 내리꽂힘 → 햇빛 폭발 · 땅 충격파 · 금 — 둘레 적 모두 crush (굵은 흰 숫자 !)</li>
 * <li>6돌 「태양의 검」 (피해 없음): 내리꽂기 때 앞 하늘에서 거대한 프레이의 검이 함께 내려와 땅에 꽂히고 햇빛이 터짐</li>
 * </ol>
 * 무속성 · 흔들림 없음. 값: rules_more.json RUNES.freyr.transcend (0돌 1.4 × 10 + 4.9 = 18.9 — 한정 초당 값 × 20초) · rune_break.json freyrSword.
 */
final class RuneFreyr {
    private RuneFreyr() {}

    static final String FN = "freyrSword";
    static final String MODEL = "rpg:vfx/freyr_sword";
    /** 금빛 (칠한 묶음 ak 와 같은 색조) · 흰 금 심 · 햇빛 */
    static final double[] GOLD = {1.0, 0.8, 0.3};
    static final double[] CORE = {1.0, 0.97, 0.86};
    static final double[] SUN = {1.0, 0.9, 0.55};
    static final int OUTLINE = 0xFFD24E;
    /** 칠한 그림 묶음 (아스널 킹의 금빛 — 한 바퀴 베기 · X 베기 · 터짐 · 충격파 · 금 · 섬광) */
    static final String LIB = "ak";
    /** 검 길이 (칸 — 자루 끝에서 칼끝) · 쥔 곳의 몸에서 거리 · 도는 높이 */
    static final double LEN = 3.4;
    static final double HILT_R = 1.5;
    static final double ORBIT_Y = 1.0;
    /** 6돌 거대한 검 길이 · 앞 거리 */
    static final double GIANT_LEN = 12.0;
    static final double GIANT_AHEAD = 9.0;
    /** 1인칭 눈에서 이만큼 안의 칠한 그림은 그 사람에게 보내지 않음 */
    static final double NEAR_EYE = 2.2;

    static void register() {
        RuneCast.register(FN, RuneFreyr::cast);
    }

    static boolean cast(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        boolean fin = RuneLimited.finale(sp, r);
        double R = k.num("radius");
        int charge = (int) k.num("charge");
        int gap = Math.max(10, (int) k.num("gap"));
        int hits = (int) k.num("hits");
        double mult = k.num("mult");
        double crush = k.num("crush");
        int lastHit = charge + (hits - 1) * gap;
        int crushAt = lastHit + (int) k.numOr("finish", 16);
        int endAt = crushAt + 16;
        RuneLimited.Tally tally = new RuneLimited.Tally();
        Vec3 c0 = sp.position();
        Vec3 f0 = Kit.facingOf(sp);
        RuneKit.ultSkyFor(sp, level, c0, FN, endAt + 20, null);
        RuneKit.selfCue(sp, GOLD, CORE, true);
        double th0 = Math.atan2(f0.z, f0.x) + Math.PI * 0.5; // 오른쪽에서 시작
        double omega = Math.PI * 2 / gap; // 한 바퀴 = gap 틱 (위에서 보아 시계 방향)

        Vfx.Fx fx = RuneProps.fx(level, c0, endAt + 12);
        // ---- 쓸 때: 머리 위 햇빛 기둥 · 검이 칼끝을 아래로 나타남
        Vec3 top = V.up(c0, 6.2);
        RuneSwords.Blade blade = RuneSwords.phantom(fx, MODEL, top, V.DOWN, f0, LEN, 0.2, GOLD, CORE);
        blade.prop.outline(OUTLINE);
        blade.grow(1, 4);
        RuneKit.skyFlare(level, V.up(c0, 5.0), 3.2, SUN, CORE, Opt.of("life", 0.6));
        RuneKit.novaRing(level, V.up(c0, 0.05), 0.6, R * 1.1, GOLD, CORE, Opt.of("life", 0.5, "alpha", 0.85));
        sprite(level, LIB + "_flash", V.up(c0, 6.0), 3.0, 0, 1, null);
        level.sendParticles(ParticleTypes.WAX_ON, c0.x, c0.y + 4.5, c0.z, 40, 0.4, 2.0, 0.4, 0.4);
        level.sendParticles(ParticleTypes.END_ROD, c0.x, c0.y + 4.0, c0.z, 14, 0.25, 1.6, 0.25, 0.02);
        SkillFx.play(level, "block.beacon.activate", c0, 1.4, 1.2);
        SkillFx.play(level, "item.trident.riptide_2", c0, 1.3, 0.9);

        // 몸을 따라감 (표시 엔티티는 1틱 늦게 따라오므로 움직인 만큼 앞당김 — RuneSwords.orbit 과 같음)
        Vec3[] last = {c0};
        boolean[] done = {false};
        Runnable retire = () -> {
            if (done[0]) return;
            done[0] = true;
            Vec3 h = blade.hilt();
            blade.grow(0.1, 6);
            blade.prop.move(V.up(h, 1.6), 6);
            level.sendParticles(ParticleTypes.WAX_ON, h.x, h.y + 0.6, h.z, 24, 0.4, 0.6, 0.4, 0.3);
            fx.on(fx.age() + 7, blade::remove);
        };
        int orbitEnd = lastHit + 2;
        fx.each(1, orbitEnd, 1, t -> {
            if (done[0]) return;
            if (!RuneKit.sameLife(sp, life)) {
                retire.run();
                return;
            }
            Vec3 c = sp.position();
            Vec3 lead = V.sub(c, last[0]);
            last[0] = c;
            if (V.len(lead) > 2) lead = Vec3.ZERO; // 순간 이동
            Vec3 cc = V.add(c, lead);
            double th = th0 + omega * (t - charge);
            Vec3 out = new Vec3(Math.cos(th), 0, Math.sin(th));
            if (t < charge) {
                // 내려옴: 머리 위 (칼끝 아래) → 첫 자리 (칼끝 바깥) — charge 틱에 걸쳐
                double u = t / (double) charge;
                double e = u * u * (3 - 2 * u);
                Vec3 hiltTop = V.up(cc, 6.2 - 0.8 * e);
                Vec3 hiltRing = V.up(V.add(cc, out, HILT_R), ORBIT_Y);
                Vec3 h = V.add(V.scale(hiltTop, 1 - e), V.scale(hiltRing, e));
                Vec3 d = V.unit(V.add(V.scale(V.DOWN, 1 - e), V.scale(out, e + 1e-3)));
                blade.pose(h, d, e < 0.5 ? f0 : V.UP, 1);
                return;
            }
            // 돎: 칼끝은 바깥 (조금 앞으로 기울여 날이 앞장섬) · 넓은 면은 위 · 위아래로 조금 일렁임
            Vec3 tan = new Vec3(-Math.sin(th), 0, Math.cos(th));
            Vec3 d = V.unit(V.add(out, tan, 0.18));
            double bob = 0.12 * Math.sin(t * 0.7);
            blade.pose(V.up(V.add(cc, out, HILT_R), ORBIT_Y + bob), d, V.UP, 1);
            if (t % 2 == 0) {
                Vec3 tip = blade.tip();
                level.sendParticles(ParticleTypes.WAX_ON, tip.x, tip.y, tip.z, 2, 0.15, 0.1, 0.15, 0.05);
            }
        });

        // ---- 한 바퀴마다 (hits 번): 둘레의 적 · 금빛 한 바퀴 베기 · 초승달 셋 · X 베기
        for (int i = 0; i < hits; i++) {
            int at = charge + i * gap;
            int idx = i;
            RuneKit.later(at, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                Vec3 c = sp.position();
                spin(level, V.up(c, 0.6), R, idx % 2 == 1);
                for (int q = 0; q < 3; q++) {
                    double a = th0 + omega * (idx * gap) + Math.PI * 2 * q / 3 + Kit.rand() * 0.6;
                    Vec3 o = new Vec3(Math.cos(a), 0, Math.sin(a));
                    Vec3 p = V.up(V.add(c, o, R * 0.62), 0.7 + Kit.rand() * 0.9);
                    if (RuneKit.camDist(sp, p) < 3.0) continue;
                    RuneKit.arc(level, p, o, Opt.of("shape", q == 0 ? "heavy" : "arc", "flip", (idx + q) % 2 == 0, "size", 2.2 + Kit.rand() * 0.6, "life", 0.22,
                            "speed", 0.0, "spin", (Kit.rand() - 0.5) * 40, "color", GOLD, "aura", CORE));
                }
                RuneKit.novaRing(level, V.up(c, 0.06), R * 0.3, R * 0.75, GOLD, CORE, Opt.of("life", 0.3, "alpha", 0.6));
                SkillFx.play(level, "entity.player.attack.sweep", c, 0.9, 0.85 + 0.03 * idx);
                SkillFx.play(level, "item.trident.throw", c, 0.6, 1.3 + 0.02 * idx);
                if (idx % 3 == 0) SkillFx.play(level, "block.amethyst_block.chime", c, 1.0, 1.4);
                for (LivingEntity e : Kit.around(sp, c, R + 0.5, 4)) {
                    RuneLimited.hit(sp, life, e, P, mult, DamageNumbers.Style.CUT, tally, x -> {
                        Vec3 b = RuneLimited.body(x);
                        tiled(level, LIB + "_xslash", b, 1.9, null, Kit.rand() * 360, 1, farEye(b));
                        level.sendParticles(ParticleTypes.WAX_ON, b.x, b.y, b.z, 5, 0.25, 0.3, 0.25, 0.25);
                    });
                }
            });
        }

        // ---- 마무리: 앞 하늘로 솟음 → 칼끝부터 내리꽂힘 → 햇빛 폭발
        Vec3[] impact = {c0};
        fx.on(orbitEnd + 1, () -> {
            if (done[0] || !RuneKit.sameLife(sp, life)) {
                retire.run();
                return;
            }
            Vec3 c = sp.position();
            Vec3 f = Kit.facingOf(sp);
            impact[0] = V.add(c, f, 2.2);
            blade.pose(V.up(impact[0], 6.4), V.DOWN, f, 6);
            level.sendParticles(ParticleTypes.WAX_ON, impact[0].x, impact[0].y + 6.0, impact[0].z, 30, 0.5, 0.8, 0.5, 0.3);
            SkillFx.play(level, "item.trident.riptide_3", c, 1.0, 1.2);
        });
        fx.on(crushAt - 3, () -> {
            if (done[0]) return;
            Vec3 g = impact[0];
            Vec3 f = Kit.facingOf(sp);
            blade.pose(V.up(g, blade.reach() - 0.55), V.DOWN, f, 3);
            RuneKit.later(1, () -> level.sendParticles(ParticleTypes.END_ROD, g.x, g.y + 2.5, g.z, 10, 0.1, 1.6, 0.1, 0.01));
        });
        RuneKit.later(crushAt, () -> {
            if (!RuneKit.sameLife(sp, life)) {
                retire.run();
                return;
            }
            Vec3 c = sp.position();
            Vec3 g = impact[0];
            for (LivingEntity e : Kit.around(sp, c, R + 0.5, 4)) {
                RuneLimited.hit(sp, life, e, P, crush, DamageNumbers.Style.ISSEOM, tally, null);
            }
            tiled(level, LIB + "_boom", V.up(g, 1.4), 5.2, null, 0, 1, farEye(V.up(g, 1.4)));
            tiled(level, LIB + "_shock", V.up(g, 0.05), R * 2.4, Vfx.flat(Kit.rand() * 360), 0, 1, null);
            tiled(level, LIB + "_crack", V.up(g, 0.04), R * 1.5, Vfx.flat(Kit.rand() * 360), 0, 2, null);
            sprite(level, LIB + "_flash", V.up(g, 1.6), 4.0, 0, 1, farEye(V.up(g, 1.6)));
            RuneKit.novaRing(level, V.up(c, 0.08), 1.0, R * 2.0, GOLD, CORE, Opt.of("life", 0.7));
            RuneKit.skyFlare(level, V.up(g, 2.2), 8, SUN, CORE, Opt.of("life", 0.7));
            RuneKit.glowCrack(level, g, R * 0.95, GOLD, CORE, Opt.of("life", 1.6, "fade", 0.5, "v", 1.0));
            RuneKit.later(2, () -> RuneKit.ultFlashFor(sp, level, g, FN, "flash", Opt.empty()));
            level.sendParticles(ParticleTypes.WAX_ON, g.x, g.y + 1.0, g.z, 90, R * 0.35, 0.8, R * 0.35, 0.6);
            level.sendParticles(ParticleTypes.END_ROD, g.x, g.y + 1.2, g.z, 26, 0.8, 1.4, 0.8, 0.14);
            level.sendParticles(ParticleTypes.FIREWORK, g.x, g.y + 0.6, g.z, 30, 1.2, 0.3, 1.2, 0.18);
            SkillFx.play(level, "block.bell.use", g, 1.0, 1.3);
            SkillFx.play(level, "entity.generic.explode", g, 0.7, 1.5);
            SkillFx.play(level, "block.beacon.power_select", g, 1.2, 1.4);
        });
        // 꽂힌 검이 잠시 남았다가 햇빛 가루로 흩어짐
        fx.on(crushAt + 12, () -> {
            if (done[0]) return;
            done[0] = true;
            Vec3 h = blade.hilt();
            blade.grow(0.05, 4);
            level.sendParticles(ParticleTypes.WAX_ON, h.x, h.y, h.z, 36, 0.3, 1.0, 0.3, 0.35);
            fx.on(crushAt + 17, blade::remove);
        });

        // ---- 6돌 태양의 검: 앞 하늘에서 거대한 프레이의 검이 내려와 꽂힘 (피해 없음)
        if (fin) {
            Vec3 fw = V.flat(f0);
            Vec3 gp = V.add(c0, V.len(fw) > 1e-3 ? V.unit(fw) : new Vec3(0, 0, 1), GIANT_AHEAD);
            RuneSwords.Blade[] giant = new RuneSwords.Blade[1];
            fx.on(Math.max(1, crushAt - 16), () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                giant[0] = RuneSwords.phantom(fx, MODEL, V.up(gp, 30), V.DOWN, fw, GIANT_LEN, 0.3, GOLD, CORE);
                giant[0].prop.outline(OUTLINE);
                giant[0].grow(1, 6);
                RuneKit.skyFlare(level, V.up(gp, 26), 14, SUN, CORE, Opt.of("life", 0.9));
                SkillFx.play(level, "block.beacon.activate", gp, 2.0, 0.6);
            });
            fx.on(Math.max(2, crushAt - 10), () -> {
                if (giant[0] != null) giant[0].pose(V.up(gp, giant[0].reach() - 2.5), V.DOWN, fw, 10);
            });
            fx.on(crushAt, () -> {
                if (giant[0] == null) return;
                tiled(level, LIB + "_shock", V.up(gp, 0.06), 16, Vfx.flat(Kit.rand() * 360), 0, 1, null);
                tiled(level, LIB + "_boom", V.up(gp, 2.5), 10, null, 0, 1, null);
                RuneKit.novaRing(level, V.up(gp, 0.1), 2.0, 14, GOLD, CORE, Opt.of("life", 0.9));
                RuneKit.skyFlare(level, V.up(gp, 6), 16, SUN, CORE, Opt.of("life", 1.0));
                level.sendParticles(ParticleTypes.END_ROD, gp.x, gp.y + 6, gp.z, 60, 1.2, 5.0, 1.2, 0.08);
                level.sendParticles(ParticleTypes.WAX_ON, gp.x, gp.y + 3, gp.z, 120, 2.5, 2.0, 2.5, 0.8);
                SkillFx.play(level, "item.trident.thunder", gp, 0.8, 1.4);
            });
            fx.on(crushAt + 20, () -> {
                if (giant[0] == null) return;
                giant[0].grow(0.05, 6);
                level.sendParticles(ParticleTypes.WAX_ON, gp.x, gp.y + 8, gp.z, 140, 1.5, 6.0, 1.5, 0.5);
                fx.on(crushAt + 27, giant[0]::remove);
            });
        }
        RuneLimited.saveTally(sp, FN, tally, crushAt + 4);
        return true;
    }

    // ------------------------------------------------------------ 칠한 그림 (묶음 ak)

    /** 금빛 한 바퀴 베기 (spin — 허리 아래 높이에 눕힘, 8칸을 1틱마다): 반지름 r · 반대로 돌면 spinm */
    static void spin(ServerLevel level, Vec3 c, double r, boolean reverse) {
        tiled(level, LIB + (reverse ? "_spinm" : "_spin"), c, r * 2 / 0.8, Vfx.flat(Kit.rand() * 360), 0, 1, null);
    }

    /** 2 × 2 조각 그림 (이름_rc): 가운데 at · 한 변 size 칸 · q (null = 카메라를 봄) · 화면 돌림 roll · every 틱마다 칸 · 볼 사람 who (null = 모두) */
    static void tiled(ServerLevel level, String base, Vec3 at, double size, Quaternionf q, double roll, int every, Predicate<ServerPlayer> who) {
        if (!Vfx.hasSheet(base + "_00")) return;
        int frames = Vfx.sheet(base + "_00").frames();
        Vfx.Fx fx = who == null ? Vfx.at(level, at, frames * every + 4) : Vfx.at(level, at, frames * every + 4, who);
        double t = size / 2;
        for (int rr = 0; rr < 2; rr++) {
            for (int cc = 0; cc < 2; cc++) {
                Vfx.Sprite s = fx.sprite(base + "_" + rr + cc, at);
                if (q != null) s.fixed(q);
                if (roll != 0) s.roll(roll, 0);
                s.size(t).offset((cc - 0.5) * t, (0.5 - rr) * t);
                s.play(0, 0, frames, every, false);
            }
        }
    }

    /** 한 장 그림 (카메라를 봄): every 틱마다 칸 → 마지막 칸 뒤 지움 */
    static void sprite(ServerLevel level, String sheet, Vec3 at, double size, double roll, int every, Predicate<ServerPlayer> who) {
        if (!Vfx.hasSheet(sheet)) return;
        int frames = Vfx.sheet(sheet).frames();
        Vfx.Fx fx = who == null ? Vfx.at(level, at, frames * every + 4) : Vfx.at(level, at, frames * every + 4, who);
        Vfx.Sprite s = fx.sprite(sheet, at).size(size);
        if (roll != 0) s.roll(roll, 0);
        s.play(0, 0, frames, every, false);
    }

    /** 눈이 at 에서 NEAR_EYE 칸 밖인 사람만 (1인칭 화면을 덮지 않게) */
    static Predicate<ServerPlayer> farEye(Vec3 at) {
        return p -> p.getEyePosition().distanceTo(at) > NEAR_EYE;
    }
}
