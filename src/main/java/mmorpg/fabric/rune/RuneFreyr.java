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
 * <li>charge 틱부터 gap 틱마다 (hits 번): 검이 몸 둘레 다른 자리 (앞 · 뒤 · 옆) 에서 가로 · 세로 · 대각선으로 번갈아 휘두름 (방향도 왔다 갔다 — 2026-12-28 2판
 *     사용자 "너무 가로로만 베는데"). 베기마다 둘레 radius 칸 적 모두 mult (흰 기울임 숫자) · 그 면의 큰 금빛 반달 (칠한 묶음 ak) · 둘레에 작은 반달 둘 · 맞은 적에 X 베기</li>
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
    /** 2판 베기: 휘두르는 축의 높이 · 몸에서 축까지 (앞 베기는 1인칭 눈을 피해 더 앞) · 축에서 칼자루까지 · 반쪽 각 · 휘두르는 틱 */
    static final double CUT_Y = 1.15;
    static final double FRONT_PUSH = 1.4;
    static final double SIDE_PUSH = 0.6;
    static final double REACH = 0.8;
    static final double HALF = 75;
    static final int SWING_TICKS = 5;
    /** 베기 차례 (보는 쪽 기준 자리 · 면의 기울기 — 0 가로 · 90 세로 · ±45 대각선): 앞 가로 → 앞 세로 → 오른쪽 대각선 → 왼쪽 대각선 → 뒤 가로 → 앞 올려 베기 … */
    static final double[] CUT_YAW = {0, 0, 70, -70, 180, 0, 135, -45, 0, 180, 100, -100, 30, -150, 0, 180};
    static final double[] CUT_TILT = {0, 90, 45, -45, 0, -90, -45, 45, 0, 90, 30, -30, 60, -60, 90, 0};

    /** 베기 하나: 보는 쪽에서 돌린 자리 yaw (도) · 면 기울기 tilt (도) · 거꾸로 (왔다 갔다) */
    record Cut(double yaw, double tilt, boolean reverse) {
        /** 그 자리 쪽 (수평) */
        Vec3 out(Vec3 fwd) {
            Vec3 f = V.flat(fwd);
            f = V.len(f) > 1e-6 ? V.unit(f) : new Vec3(0, 0, 1);
            double r = Math.toRadians(yaw);
            return new Vec3(f.x * Math.cos(r) - f.z * Math.sin(r), 0, f.x * Math.sin(r) + f.z * Math.cos(r));
        }

        /** 면 안의 둘째 축 (자리 쪽과 직교 — 가로면 옆, 세로면 위) */
        Vec3 axis(Vec3 fwd) {
            Vec3 o = out(fwd);
            Vec3 side = new Vec3(-o.z, 0, o.x);
            double t = Math.toRadians(tilt);
            return V.unit(V.add(V.scale(side, Math.cos(t)), V.scale(V.UP, Math.sin(t))));
        }

        /** 칼끝 방향 (a 도 — 0 = 자리 쪽 · ±HALF 가 휘두름의 양 끝) */
        Vec3 dir(Vec3 fwd, double a) {
            double r = Math.toRadians(a);
            Vec3 d = V.add(V.scale(out(fwd), Math.cos(r)), V.scale(axis(fwd), Math.sin(r)));
            // 칼끝이 땅을 파고들지 않게 (아래로 많이 가면 조금 들어 올림)
            return d.y < -0.55 ? V.unit(new Vec3(d.x, -0.55, d.z)) : V.unit(d);
        }

        /** 넓은 면 (면의 법선 — 날이 휘두르는 쪽으로 앞장섬) */
        Vec3 face(Vec3 fwd) {
            return V.unit(V.cross(out(fwd), axis(fwd)));
        }

        double a0() {
            return reverse ? HALF : -HALF;
        }

        /** 그 면의 반달 그림 기울기 (RuneKit.arc spin — 0 누움 · 90 섬) */
        double spin() {
            return reverse ? -tilt : tilt;
        }
    }

    /** i 번째 베기 (차례를 되풀이 · 방향은 번갈아) */
    static Cut cut(int i) {
        int k = Math.floorMod(i, CUT_YAW.length);
        return new Cut(CUT_YAW[k], CUT_TILT[k], i % 2 == 1);
    }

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

        // 2026-12-28 2판 (사용자 "너무 가로로만 베는데 세로가로 대각선 이런식으로 왔다 갔다하면서 베게"): 돌기 대신 베기마다 몸 둘레 다른 자리 (앞 · 뒤 · 옆) 에서
        // 가로 · 세로 · 대각선으로 번갈아 휘두름 (방향도 왔다 갔다) — 칼자루는 몸 가까이 (앞 베기는 1인칭 눈을 피해 조금 앞), 칼끝이 그 면 안에서 150° 를 그음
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
        int orbitEnd = lastHit + 3;
        for (int i = 0; i < hits; i++) {
            int hitAt = charge + i * gap;
            int from = hitAt - SWING_TICKS / 2;
            Cut cut = cut(i);
            RuneSwords.Frame frame = new RuneSwords.Frame() {
                public Vec3 pivot() {
                    Vec3 f = Kit.facingOf(sp);
                    return V.up(V.add(sp.position(), cut.out(f), cut.yaw() == 0 ? FRONT_PUSH : SIDE_PUSH), CUT_Y);
                }

                public Vec3 fwd() {
                    return Kit.facingOf(sp);
                }
            };
            // 다음 베기의 시작 자세로 옮겨 감 (처음은 하늘에서 내려옴 — charge 틱에 걸쳐)
            int moveAt = i == 0 ? 3 : from - 4;
            int moveTicks = i == 0 ? Math.max(2, from - 3) : 4;
            fx.on(moveAt, () -> {
                if (done[0]) return;
                Vec3 f = frame.fwd();
                Vec3 d = cut.dir(f, cut.a0());
                blade.pose(V.add(frame.pivot(), d, REACH), d, cut.face(f), moveTicks);
            });
            RuneSwords.swing(blade, from, SWING_TICKS, frame, REACH, (f, a) -> cut.dir(f, a), cut::face, cut.a0(), -cut.a0(), "out");
            if (i % 2 == 0) fx.on(from + 2, () -> {
                Vec3 tip = blade.tip();
                level.sendParticles(ParticleTypes.WAX_ON, tip.x, tip.y, tip.z, 6, 0.3, 0.3, 0.3, 0.08);
            });
        }

        // ---- 베기마다 (hits 번): 그 면의 금빛 참격 (칠한 묶음 ak — 큰 반달 · 둘레에 작은 반달 둘) · 둘레의 적 · X 베기
        for (int i = 0; i < hits; i++) {
            int at = charge + i * gap;
            int idx = i;
            Cut cut = cut(i);
            RuneKit.later(at, () -> {
                if (!RuneKit.sameLife(sp, life)) {
                    retire.run();
                    return;
                }
                Vec3 c = sp.position();
                Vec3 f = Kit.facingOf(sp);
                Vec3 o = cut.out(f);
                Vec3 mid = V.up(V.add(c, o, (cut.yaw() == 0 ? FRONT_PUSH : SIDE_PUSH) + REACH + 1.4), CUT_Y);
                if (RuneKit.camDist(sp, mid) >= 2.4) {
                    RuneKit.arc(level, mid, o, Opt.of("shape", "heavy", "flip", cut.reverse(), "size", 3.8, "life", 0.24, "speed", 0.0, "spin", cut.spin(),
                            "color", GOLD, "aura", CORE));
                }
                for (int q = 0; q < 2; q++) {
                    Cut extra = cut(idx * 3 + q + 5);
                    Vec3 eo = extra.out(f);
                    Vec3 p = V.up(V.add(c, eo, R * (0.45 + 0.2 * Kit.rand())), 0.6 + Kit.rand() * 1.2);
                    if (RuneKit.camDist(sp, p) < 3.0) continue;
                    RuneKit.arc(level, p, eo, Opt.of("shape", q == 0 ? "arc" : "thin", "flip", extra.reverse(), "size", 2.2 + Kit.rand() * 0.6, "life", 0.2, "speed", 0.0,
                            "spin", extra.spin(), "color", GOLD, "aura", CORE));
                }
                if (idx % 3 == 0) RuneKit.novaRing(level, V.up(c, 0.06), R * 0.3, R * 0.75, GOLD, CORE, Opt.of("life", 0.3, "alpha", 0.55));
                SkillFx.play(level, "entity.player.attack.sweep", c, 0.9, 0.85 + 0.03 * idx);
                SkillFx.play(level, "item.trident.throw", c, 0.6, 1.3 + 0.02 * idx);
                if (idx % 3 == 0) SkillFx.play(level, "block.amethyst_block.chime", c, 1.0, 1.4);
                for (LivingEntity e : Kit.around(sp, c, R + 0.5, 4)) {
                    RuneLimited.hit(sp, life, e, P, mult, DamageNumbers.Style.CUT, tally, x -> {
                        Vec3 b = RuneLimited.body(x);
                        tiled(level, LIB + "_xslash", b, 1.9, null, cut.spin() + Kit.rand() * 30, 1, farEye(b));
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
