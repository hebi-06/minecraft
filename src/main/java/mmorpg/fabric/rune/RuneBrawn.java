package mmorpg.fabric.rune;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import mmorpg.core.Obj;
import mmorpg.core.Runes;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.job.BrawnArt;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import mmorpg.fabric.vfx.VfxKit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-03 새 룬 19 의 4묶음 — 힘 · 체력 셋 (사용자 "일반 3개 추가, 희귀 5개 추가, 고귀 7개 추가 영우 3개 추가 초월 1개 더 추가하자" → 컨셉 문서 「새 룬 19」 확인
 * "이대로 진행해"): 그림 묶음 terra (곰의 흙 · 호박빛 el_bear — 3D 바위 가시 · 바위) · gladiator (강철 푸른빛 el_ward — 3D 사슬 갈고리 · 사슬 고리), 다리 job.BrawnArt.
 * 판정은 숨긴 옛 룬 (공중 부양 · 사슬 갈고리) 을 바탕으로, 그림 · 연출은 새로.
 * <ul>
 * <li>어퍼 크래시 (희귀 · 힘 · 근거리): slashAt 틱에 무기로 앞 range 칸 (cone 도) 을 퍼 올려 벰 (3D 칼이 앞 아래 → 머리 위 · 앞을 보는 세로 칼빛 · 흙기둥) — 맞은 적 위력 ×
 * mult · lift 칸 띄움 (보스 제외) → 뛰어올라 (몸이 포물선) slam 틱에 공중에서 내리꽂아 내려선 자리 둘레 radius 칸 (위력 × crush — 충격 고리 · 금 간 땅 · 바위 가시 고리 ·
 * 튀는 돌). 동작 rn_lift_slam</li>
 * <li>볼더 토스 (고귀 · 힘 · 원거리 시전 0.6초 · 바위): 앞 땅이 갈라지며 큰 바위 (3D) 가 뜯겨 머리 위로 떠오름 (0 ~ throwAt 틱 — 1인칭은 화면 위쪽에 작은 바위) → 조준한 곳
 * (range 칸) 으로 포물선 (flight 틱 · 굴러 돎) → 떨어진 자리에서 깨지며 둘레 radius 칸 (위력 × mult · 기절 stun 틱) → 깨진 바위 조각 여섯이 사방으로 튀어 shardAt 틱 뒤
 * 떨어지며 둘레 shardRadius 칸 (위력 × crush). 동작 rn_titan_smash</li>
 * <li>체인 훅 (고귀 · 체력 · 중거리): throwAt 틱에 사슬 갈고리 (3D 갈고리 · 사슬 고리) 를 겨눈 적 (range 칸 · cone 도) 에게 던져 fly 틱에 걸고 (위력 × mult) pullTicks 틱에 내
 * 앞으로 끌어옴 (보스 제외) → 갈고리가 손으로 돌아와 머리 위에서 돎 → slamAt 틱에 사슬을 내려쳐 끌어온 자리 둘레 radius 칸 (위력 × crush · 기절 stun 틱). 동작 rn_chain_hook
 * → slamAt − 8 틱에 rn_war_chains_slam</li>
 * </ul>
 * 피해 시각 = 표 (RUNE_SPREAD) 의 w · t. 같은 적은 10틱 넘게 띄움 (Kit.reserveHit — 몹 무적 시간). 화면 흔들림은 없음 (사용자 "화면 흔들림은 넣지마 멀미나").
 * 1인칭: 쓴 사람 눈앞 1.4칸 안에는 큰 그림을 두지 않음 (칼빛 · 바위 · 사슬은 1인칭 자리를 따로)
 */
final class RuneBrawn {
    private RuneBrawn() {}

    static void register() {
        RuneCast.register("upperCrash", RuneBrawn::upperCrash);
        RuneCast.register("boulderToss", RuneBrawn::boulderToss);
        RuneCast.register("hookSlam", RuneBrawn::hookSlam);
    }

    // ------------------------------------------------------------ 공용

    private static final String EARTH = BrawnArt.EARTH;
    private static final String WARD = BrawnArt.WARD;
    private static final double[] EARTH_GLOW = BrawnArt.EARTH_GLOW;
    private static final double[] EARTH_CORE = BrawnArt.EARTH_CORE;
    private static final double[] WARD_GLOW = BrawnArt.WARD_GLOW;
    private static final double[] WARD_CORE = BrawnArt.WARD_CORE;

    /** 잡아 둔 틱에 룬 피해 (같은 적 10틱 띄움 — RuneSky.hit 과 같은 틀). then: 피해가 들어갔으면 */
    private static void hit(ServerPlayer sp, String life, LivingEntity e, double P, double mult, String stat, Consumer<LivingEntity> then) {
        if (!(mult > 0)) return;
        Kit.hitAt(sp, e, Kit.reserveHit(sp, e, Tasks.now()), () -> RuneKit.sameLife(sp, life), () -> {
            if (RuneKit.runeHit(sp, e, P, mult, stat) > 0 && then != null) then.accept(e);
        });
    }

    private static boolean noTarget(ServerPlayer sp, Obj k) {
        Notify.warn(sp, "§c" + k.str("name") + ": §7" + k.text("range") + "칸 안에 대상이 없습니다");
        return false;
    }

    /** 쓴 사람이 보는 쪽 (수평 · 길이 1) */
    private static Vec3 front(ServerPlayer sp) {
        Vec3 d = V.flat(sp.getViewVector(1F));
        return V.len(d) < 1e-6 ? Kit.facingOf(sp) : V.unit(d);
    }

    /** 화면 위쪽 (보는 쪽에 수직) */
    private static Vec3 screenUp(Vec3 look) {
        Vec3 up = V.sub(V.UP, V.scale(look, V.dot(V.UP, look)));
        double l = V.len(up);
        return l < 1e-4 ? V.UP : V.scale(up, 1 / l);
    }

    private static Vec3 body(LivingEntity e) {
        return Kit.bodyPoint(e);
    }

    private static Vec3 ground(ServerLevel level, Vec3 at) {
        return VfxKit.ground(level, at);
    }

    /** 위로 띄움 (높이 h 칸 — 보스 제외: 무게가 없는 몹은 그대로 빠르기) */
    private static void launch(LivingEntity e, Vec3 f, double h) {
        if (PairKit.boss(e) || e.isRemoved()) return;
        RuneKit.knock(e, f, 0.1, 0.32 + 0.14 * h);
    }

    // ------------------------------------------------------------ 어퍼 크래시 (희귀)

    /** 뛰어오르는 높이 · 앞으로 나아가는 거리 (칸) */
    private static final double UC_PEAK = 2.8;
    private static final double UC_ADVANCE = 1.3;

    /**
     * 어퍼 크래시: slashAt − 2 틱에 3D 칼이 앞 아래에서 머리 위로 휘둘러지고 slashAt 틱에 앞을 보는 세로 칼빛 (아래 → 위 · 3인칭은 카메라를 봄 · 1인칭 눈앞 가운데) ·
     * 앞 땅의 흙기둥 셋 (3D 바위 가시) · 흙먼지 · 튀는 돌 — 앞 range 칸 cone 도 안의 적 위력 × mult · lift 칸 띄움 → slashAt + 3 틱에 뛰어오름 (UC_PEAK 칸 · 앞 UC_ADVANCE 칸,
     * 머리 위로 치켜든 3D 칼) → slam 틱에 내려서며 칼을 내리꽂음: 내려선 자리 둘레 radius 칸 위력 × crush · 충격 고리 · 갈라진 땅 · 바위 가시 고리 (여섯) · 튀는 돌
     */
    static boolean upperCrash(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        int slashAt = (int) k.num("slashAt");
        int slam = (int) k.num("slam");
        double range = k.num("range");
        double cone = k.num("cone");
        double lift = k.num("lift");
        double radius = k.num("radius");
        double mult = k.num("mult");
        double crush = k.num("crush");
        // 퍼 올리는 3D 칼 (앞 아래 −70° → 머리 위 100°)
        RuneSwing.sword(sp, life, 1.15, 0.6, 3.2, 90, -70, 100, Math.max(0, slashAt - 2), 3, 2, "out", EARTH_GLOW, EARTH_CORE);
        SkillFx.play(level, "entity.player.attack.sweep", sp.position(), 1.2, 0.7);
        RuneKit.later(slashAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel d = sp.level();
            Vec3 ff = front(sp);
            Vec3 pos = sp.position();
            // 앞을 보는 세로 칼빛 (아래 → 위): 3인칭 몸 앞 · 1인칭 눈앞 가운데 (앞 참격 규칙)
            BrawnArt.slashBill(EARTH, d, V.up(V.add(pos, ff, 1.5), 1.2), 3.4, 275, BrawnArt.hideFor(sp));
            Vec3 view = sp.getViewVector(1F);
            BrawnArt.eyeSlash(EARTH, sp, V.add(V.add(sp.getEyePosition(), view, 1.7), screenUp(view), 0.1), 1.7, 275);
            // 앞 땅의 흙기둥 셋 · 흙먼지 · 튀는 돌
            for (int i = 0; i < 3; i++) {
                Vec3 g = ground(d, V.add(V.add(pos, ff, 1.7 + (i == 1 ? 0.7 : 0)), V.rightOf(ff), (i - 1) * 1.0));
                RuneProps.rockSpike(d, g, 1.5 + Kit.rand() * 0.6 + (i == 1 ? 0.5 : 0), 7, Kit.rand() * 360, EARTH_GLOW);
                BrawnArt.dust(EARTH, d, g, 1.6);
            }
            BrawnArt.rocks(d, V.up(V.add(pos, ff, 2.0), 0.4), 6, 4.0, 0.32);
            SkillFx.play(d, "entity.player.attack.knockback", pos, 1.2, 0.6);
            SkillFx.play(d, "block.rooted_dirt.break", V.add(pos, ff, 2), 1.4, 0.6);
            SkillFx.play(d, "entity.breeze.wind_burst", pos, 0.8, 0.8);
            for (LivingEntity e : RuneKit.coneTargets(sp, range, cone, 12)) {
                hit(sp, life, e, P, mult, r.stat(), x -> BrawnArt.flash(EARTH, d, body(x), 1.3, null));
                launch(e, ff, lift);
            }
        });
        // 뛰어오름 → 내리꽂음 (몸이 포물선 — 착지 틱 = slam)
        int jumpAt = slashAt + 3;
        RuneKit.later(jumpAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 ff = front(sp);
            Vec3 start = sp.position();
            double can = RuneKit.dashDistance(sp, ff, UC_ADVANCE, 1.2, 2.2);
            Vec3 land = V.add(start, ff, Math.min(UC_ADVANCE, can));
            int air = Math.max(1, slam - jumpAt);
            // 치켜든 칼 (머리 위 — 뛰는 동안) → 내려서며 내리꽂음 (slam − 3 ~ slam)
            RuneSwing.sword(sp, life, 1.15, 0.6, 3.2, 90, 100, -60, Math.max(1, air - 3), 3, 4, "in", EARTH_GLOW, EARTH_CORE);
            BrawnArt.dust(EARTH, sp.level(), start, 1.4);
            RuneKit.leap(sp, land, UC_PEAK, air, EARTH_GLOW, EARTH_CORE, () -> {
                ServerLevel d = sp.level();
                Vec3 c = sp.position();
                Vec3 g = ground(d, c);
                Vec3 f2 = front(sp);
                BrawnArt.smash(EARTH, d, g, radius, null);
                BrawnArt.boom(EARTH, d, V.up(V.add(g, f2, 1.0), 0.5), radius * 0.6, BrawnArt.hideFor(sp));
                BrawnArt.shock(EARTH, d, V.up(g, 0.04), radius * 2.4, 1, null);
                // 바위 가시 고리 (여섯 — 바깥으로 기울어 솟음)
                for (int i = 0; i < 6; i++) {
                    Vec3 dir = RuneKit.turn(f2, i * 60 + 30);
                    Vec3 sg = ground(d, V.add(g, dir, radius * 0.75));
                    RuneProps.rockSpike(d, sg, 1.1 + Kit.rand() * 0.5, 8, Kit.rand() * 360, EARTH_GLOW);
                }
                BrawnArt.rocks(d, V.up(g, 0.5), 10, 5.0, 0.36);
                BrawnArt.slashBill(EARTH, d, V.up(V.add(c, f2, 1.4), 1.0), 3.0, 95, BrawnArt.hideFor(sp));
                SkillFx.play(d, "mace.heavy_smash_ground", g, 1.0, 0.8);
                SkillFx.play(d, "entity.generic.explode", g, 0.8, 0.7);
                SkillFx.play(d, "block.stone.break", g, 1.4, 0.6);
                for (LivingEntity e : Kit.around(sp, g, radius, 3)) {
                    hit(sp, life, e, P, crush, r.stat(), x -> {
                        BrawnArt.flash(EARTH, d, body(x), 1.6, null);
                        BrawnArt.xslash(EARTH, d, body(x), 1.5, Kit.rand() * 40 - 20);
                    });
                }
            }, false);
        });
        return true;
    }

    // ------------------------------------------------------------ 볼더 토스 (고귀)

    /** 바위 지름 (칸) · 던질 때 포물선 높이 */
    private static final double BOULDER = 1.6;
    private static final double BOULDER_ARC = 2.6;

    /** 들어 올린 바위 자리 (머리 위 — 3인칭) */
    private static Vec3 overhead(ServerPlayer sp) {
        return V.add(V.up(sp.position(), sp.getBbHeight() + 0.9), front(sp), 0.25);
    }

    /** 1인칭 화면 위쪽 작은 바위 자리 (눈앞 2.2칸 · 화면 위 0.75) */
    private static Vec3 fpOverhead(ServerPlayer sp) {
        Vec3 view = sp.getViewVector(1F);
        return V.add(V.add(sp.getEyePosition(), view, 2.2), screenUp(view), 0.75);
    }

    /**
     * 볼더 토스: 0 틱 앞 1.6칸 땅이 갈라지며 (금 · 흙먼지 · 튀는 돌) 3D 바위가 뜯겨 나와 throwAt 틱까지 머리 위로 떠오름 (천천히 구름 — 1인칭은 화면 위쪽에 작은 바위가 따로) →
     * throwAt 틱에 조준한 곳 (range 칸) 으로 포물선 (높이 BOULDER_ARC · flight 틱 · 빠르게 구름) → 떨어진 틱: 바위가 깨지며 둘레 radius 칸 위력 × mult · 기절 stun 틱 (큰 터짐 ·
     * 갈라진 땅 · 충격파 · 바위 가시 셋 · 튀는 돌) → 깨진 조각 여섯 (작은 3D 바위) 이 사방 2 ~ shardRadius 칸으로 튀어 shardAt 틱 뒤 떨어짐 — 둘레 shardRadius 칸 위력 × crush
     */
    static boolean boulderToss(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        int throwAt = (int) k.num("throwAt");
        int flight = (int) k.num("flight");
        int shardAt = (int) k.num("shardAt");
        int stun = (int) k.num("stun");
        double range = k.num("range");
        double radius = k.num("radius");
        double shardR = k.num("shardRadius");
        double mult = k.num("mult");
        double crush = k.num("crush");
        Vec3 f = front(sp);
        Vec3 rip = ground(level, V.add(sp.position(), f, 1.6));
        Vec3 c = ground(level, RuneKit.groundAim(sp, range));
        int land = throwAt + flight;
        double s = RuneProps.scaleFor(BOULDER, RuneProps.BOULDER_D);
        long seed = (long) (Kit.rand() * 1e9);
        // 3D 바위 (다른 사람 · 쓴 사람 3인칭 — 쓴 사람 1인칭에서는 숨김: 머리 위 바위가 화면 위 끝에 검은 쐐기로 걸쳤음, 1인칭 영상 CI 47066456717)
        Vfx.Fx fx = Vfx.at(level, rip, land + 4, BrawnArt.hideFor(sp));
        Vfx.Prop b = RuneProps.prop(fx, RuneProps.BOULDER, V.up(rip, -BOULDER * 0.5), RuneProps.MID, RuneProps.tumble(seed, 0, 0), s * 0.55, EARTH_GLOW);
        // 1인칭 화면 위쪽 작은 바위 (쓴 사람의 1인칭에만 — 던질 때 사라짐)
        Vfx.Fx fpx = Vfx.at(level, fpOverhead(sp), throwAt + 2, BrawnArt.onlyFor(sp));
        double fs = RuneProps.scaleFor(0.55, RuneProps.BOULDER_D);
        Vfx.Prop fb = RuneProps.prop(fpx, RuneProps.BOULDER, V.up(fpOverhead(sp), -0.6), RuneProps.MID, RuneProps.tumble(seed, 0, 0), fs * 0.4, EARTH_GLOW);
        // 뜯겨 나오는 자리: 갈라짐 · 흙먼지 · 튀는 돌
        BrawnArt.crack(EARTH, level, rip, 2.6, 2);
        BrawnArt.dust(EARTH, level, rip, 2.0);
        BrawnArt.rocks(level, V.up(rip, 0.3), 6, 2.6, 0.3);
        SkillFx.play(level, "block.rooted_dirt.break", rip, 1.4, 0.5);
        SkillFx.play(level, "block.stone.break", rip, 1.2, 0.6);
        SkillFx.play(level, "entity.iron_golem.attack", sp.position(), 1.0, 0.6);
        Vec3[] held = {overhead(sp)};
        for (int t = 1; t < throwAt; t++) {
            final double u = t / (double) (throwAt - 1);
            final int tt = t;
            fx.on(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                Vec3 top = overhead(sp);
                double e = 1 - (1 - u) * (1 - u);
                held[0] = V.lerp(V.up(rip, BOULDER * 0.3), top, e);
                b.to(held[0], RuneProps.tumble(seed, tt, 6), s * (0.55 + 0.45 * e), 1);
                fb.to(V.up(fpOverhead(sp), -0.6 * (1 - e)), RuneProps.tumble(seed, tt, 6), fs * (0.4 + 0.6 * e), 1);
            });
        }
        fx.on(1, () -> BrawnArt.sparks(EARTH, level, V.up(rip, 0.6), 5, 1.0, 0.26, 12, null));
        // 던짐: 머리 위 → 조준한 곳 (포물선 · 빠르게 구름)
        Vec3[] from = {null};
        Vec3 hitAt = V.up(c, BOULDER * 0.42);
        fx.on(throwAt, () -> {
            from[0] = RuneKit.sameLife(sp, life) ? overhead(sp) : held[0];
            fb.remove();
            if (RuneKit.sameLife(sp, life)) fpFlight(sp, fpOverhead(sp), hitAt, flight, seed, fs);
            SkillFx.play(sp.level(), "entity.player.attack.strong", sp.position(), 1.2, 0.6);
            SkillFx.play(sp.level(), "entity.breeze.shoot", sp.position(), 1.0, 0.5);
        });
        for (int i = 1; i <= flight; i++) {
            final double u = i / (double) flight;
            final int tt = throwAt + i;
            fx.on(tt, () -> {
                Vec3 a = from[0] != null ? from[0] : held[0];
                Vec3 p = V.add(V.lerp(a, hitAt, u), V.UP, BOULDER_ARC * 4 * u * (1 - u));
                b.to(p, RuneProps.tumble(seed, tt, 38), s, 1);
                // 날아가는 바위 뒤 불티 (흙먼지는 14틱 머물러 하늘 높이 주황 얼룩으로 남았음, CI 47070760838)
                BrawnArt.sparks(EARTH, sp.level(), V.up(p, -0.2), 3, 0.5, 0.22, 7, null);
            });
        }
        fx.on(land, b::remove);
        // 떨어짐: 깨지며 터짐 · 피해 · 기절
        RuneKit.later(land, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel d = sp.level();
            Vec3 g = ground(d, c);
            BrawnArt.boom(EARTH, d, V.up(g, 0.7), radius * 0.75, null);
            BrawnArt.smash(EARTH, d, g, radius, null);
            BrawnArt.rocks(d, V.up(g, 0.6), 12, 5.5, 0.4);
            for (int i = 0; i < 3; i++) {
                Vec3 sg = ground(d, V.add(g, RuneKit.turn(new Vec3(1, 0, 0), i * 120 + Kit.rand() * 40), 1.1));
                RuneProps.rockSpike(d, sg, 1.0 + Kit.rand() * 0.6, 9, Kit.rand() * 360, EARTH_GLOW);
            }
            SkillFx.play(d, "entity.generic.explode", g, 1.0, 0.7);
            SkillFx.play(d, "block.stone.break", g, 1.6, 0.5);
            SkillFx.play(d, "mace.heavy_smash_ground", g, 1.0, 0.7);
            for (LivingEntity e : Kit.around(sp, g, radius, 3)) {
                hit(sp, life, e, P, mult, r.stat(), x -> {
                    BrawnArt.flash(EARTH, d, body(x), 1.5, null);
                    if (!PairKit.boss(x)) RuneKit.stun(x, stun, EARTH_GLOW, true);
                });
            }
            shards(sp, life, d, g, shardR, shardAt, seed, P, crush, r);
        });
        return true;
    }

    /**
     * 쓴 사람 1인칭의 던진 바위 (그 사람 1인칭에만): 화면 위쪽 작은 바위 자리 (from) 에서 조준한 곳 (to) 까지 포물선 (flight 틱 · 굴러 돎) — 크기는 작은 바위 (fs) 에서 큰 바위로
     * 자라 멀어질수록 화면에서 같은 크기쯤
     */
    private static void fpFlight(ServerPlayer sp, Vec3 from, Vec3 to, int flight, long seed, double fs) {
        ServerLevel level = sp.level();
        double s = RuneProps.scaleFor(BOULDER, RuneProps.BOULDER_D);
        Vfx.Fx fx = Vfx.at(level, from, flight + 2, BrawnArt.onlyFor(sp));
        Vfx.Prop q = RuneProps.prop(fx, RuneProps.BOULDER, from, RuneProps.MID, RuneProps.tumble(seed, 0, 0), fs, EARTH_GLOW);
        for (int i = 1; i <= flight; i++) {
            final double u = i / (double) flight;
            final int tt = i;
            fx.on(i, () -> q.to(V.add(V.lerp(from, to, u), V.UP, BOULDER_ARC * 0.6 * 4 * u * (1 - u)), RuneProps.tumble(seed, tt, 38), fs + (s - fs) * u, 1));
        }
        fx.on(flight, q::remove);
    }

    /** 깨진 바위 조각 여섯: g 에서 사방 2 ~ shardR 칸으로 포물선 (shardAt 틱 · 굴러 돎) → 떨어진 자리 흙먼지 · 튀는 돌 → 둘레 shardR 칸 위력 × crush (적마다 한 번) */
    private static void shards(ServerPlayer sp, String life, ServerLevel level, Vec3 g, double shardR, int shardAt, long seed, double P, double crush, Runes.Rune r) {
        Vfx.Fx fx = RuneProps.fx(level, g, shardAt + 14);
        int n = 6;
        Vec3[] lands = new Vec3[n];
        double a0 = Kit.rand() * 360;
        for (int i = 0; i < n; i++) {
            Vec3 dir = RuneKit.turn(new Vec3(1, 0, 0), a0 + i * 60 + (Kit.rand() - 0.5) * 24);
            double dist = 2.0 + Kit.rand() * (shardR - 2.0);
            Vec3 to = ground(level, V.add(g, dir, dist));
            lands[i] = to;
            final long sd = seed + 11 + i;
            double cs = RuneProps.scaleFor(0.45 + Kit.rand() * 0.25, RuneProps.BOULDER_D);
            Vec3 from = V.up(g, 0.9);
            Vfx.Prop q = RuneProps.prop(fx, RuneProps.BOULDER, from, RuneProps.MID, RuneProps.tumble(sd, 0, 0), cs * 0.6, EARTH_GLOW);
            double hgt = 1.8 + Kit.rand() * 1.4;
            for (int t = 1; t <= shardAt; t++) {
                final double u = t / (double) shardAt;
                final int tt = t;
                fx.on(t, () -> q.to(V.add(V.lerp(from, V.up(to, 0.15), u), V.UP, hgt * 4 * u * (1 - u)), RuneProps.tumble(sd, tt, 45), tt <= 2 ? cs * (0.6 + 0.2 * tt) : cs, 1));
            }
            fx.on(shardAt + 6, () -> q.to(V.up(to, -0.4), null, cs * 0.4, 6));
            fx.on(shardAt + 12, q::remove);
        }
        RuneKit.later(shardAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel d = sp.level();
            for (Vec3 p : lands) {
                BrawnArt.dust(EARTH, d, p, 1.3);
                BrawnArt.mark(EARTH, d, V.up(p, 0.02), 1.4, null);
                BrawnArt.rocks(d, V.up(p, 0.3), 3, 2.0, 0.24);
            }
            BrawnArt.shock(EARTH, d, V.up(g, 0.04), shardR * 2.2, 1, null);
            SkillFx.play(d, "block.stone.fall", g, 1.4, 0.7);
            SkillFx.play(d, "block.gravel.break", g, 1.2, 0.8);
            Set<UUID> struck = new HashSet<>();
            for (LivingEntity e : Kit.around(sp, g, shardR, 3)) {
                if (!struck.add(e.getUUID())) continue;
                hit(sp, life, e, P, crush, r.stat(), x -> BrawnArt.impact(EARTH, d, body(x), 0.8));
            }
        });
    }

    // ------------------------------------------------------------ 체인 훅 (고귀)

    /** 사슬 고리 크기 (모델 몫 — 1 = 고리 0.6칸 · 간격 0.41칸) · 고리 수 (12칸 넘게) */
    private static final double LINK = 0.8;
    private static final double LINK_3P = 1.05;
    private static final int LINKS = 40;

    /** 고리 i 의 회전 (긴 축 = dir, 짝 · 홀이 긴 축 둘레로 90° 엇갈림) */
    private static Quaternionf linkRot(Vec3 dir, int i) {
        Vec3 ref = Math.abs(dir.y) < 0.95 ? V.UP : new Vec3(1, 0, 0);
        Vec3 side = V.unit(V.cross(dir, ref));
        if (i % 2 == 1) side = V.unit(V.cross(dir, side));
        return RuneProps.along(dir, side);
    }

    /** 사슬 고리들을 a → b 줄에 늘어놓음 (sag 칸 아래로 늘어짐 · 안 쓰는 고리는 a 에 작게 숨김) */
    private static void layLinks(Vfx.Prop[] links, Vec3 a, Vec3 b, double scale, double sag, int ticks) {
        Vec3 d = V.sub(b, a);
        double len = V.len(d);
        Vec3 u = len < 1e-4 ? V.UP : V.scale(d, 1 / len);
        double step = RuneProps.CHAIN_STEP / 16.0 * scale;
        int n = Math.min(links.length, (int) Math.ceil(len / step));
        for (int i = 0; i < links.length; i++) {
            if (i < n) {
                double q = Math.min(len, step * (i + 0.5)) / Math.max(len, 1e-4);
                Vec3 p = V.add(V.lerp(a, b, q), V.UP, -sag * 4 * q * (1 - q));
                links[i].to(p, linkRot(u, i), scale, ticks);
            } else links[i].to(a, linkRot(u, i), scale * 0.02, ticks);
        }
    }

    /** 사슬의 손 쪽 끝: 3인칭 = 손 · 1인칭 = 눈앞 1.5칸 화면 오른쪽 아래 (손의 고리가 화면을 덮지 않게) */
    private static Vec3 chainStart(ServerPlayer sp, boolean fp) {
        if (!fp) return RuneKit.handOf(sp).hand();
        Vec3 view = sp.getViewVector(1F);
        return V.add(V.add(V.add(sp.getEyePosition(), view, 1.5), screenUp(view), -0.42), V.rightOf(front(sp)), 0.3);
    }

    /** 사슬 갈고리 한 벌 (갈고리 · 고리들 — 볼 사람 who · 고리 크기 link: 3인칭은 굵게 — 영상 카메라 거리에서 가늘었음, CI 47066456717) */
    private record Chain(Vfx.Fx fx, Vfx.Prop hook, Vfx.Prop[] links, double hs, double hookLen, boolean fp, double link) {}

    private static Chain chain(ServerLevel level, Vec3 at, int life, Predicate<ServerPlayer> who, boolean fp) {
        Vfx.Fx fx = Vfx.at(level, at, life, who);
        double hs = RuneProps.scaleFor(fp ? 0.95 : 1.25, RuneProps.GRAPPLE_HOOK_LEN);
        double hookLen = RuneProps.GRAPPLE_HOOK_LEN / 16.0 * hs;
        double link = fp ? LINK : LINK_3P;
        Vec3 u0 = new Vec3(1, 0, 0);
        Vfx.Prop hook = RuneProps.prop(fx, RuneProps.GRAPPLE_HOOK, at, RuneProps.GRAPPLE_HOOK_TAIL, RuneProps.along(u0, V.cross(u0, V.UP)), hs * 0.4, WARD_GLOW, WARD_CORE);
        Vfx.Prop[] links = new Vfx.Prop[LINKS];
        for (int i = 0; i < LINKS; i++) links[i] = RuneProps.prop(fx, RuneProps.CHAIN_LINK, at, RuneProps.MID, linkRot(u0, i), link * 0.02, WARD_GLOW);
        return new Chain(fx, hook, links, hs, hookLen, fp, link);
    }

    /**
     * 1인칭 사슬을 돌리는 자리 (눈앞 1.7칸 · 화면 위 0.62 — 사슬이 눈 가까이를 지나지 않게: 머리 위로 돌리면 고리가 화면을 큰 잿빛 판으로 덮었음, CI 47066456717 ·
     * 2.6칸이면 끌어온 적 (내 앞 1.8칸 + 몸) 뒤에 가려 안 보였음, CI 47070760838)
     */
    private static Vec3 fpHub(ServerPlayer sp) {
        Vec3 view = sp.getViewVector(1F);
        return V.add(V.add(sp.getEyePosition(), view, 1.7), screenUp(view), 0.62);
    }

    /** 갈고리 끝 tip (갈고리가 a → tip 쪽을 봄) · 사슬 a → 갈고리 꼬리 (크기 k 몫 · 늘어짐 sag) */
    private static void pose(Chain ch, Vec3 a, Vec3 tip, double k, double sag) {
        Vec3 u = V.sub(tip, a);
        if (V.len(u) < 0.05) u = new Vec3(1, 0, 0);
        u = V.unit(u);
        Vec3 tail = V.add(tip, u, -ch.hookLen() * k);
        Vec3 side = V.cross(u, V.UP).lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : V.cross(u, V.UP);
        ch.hook().to(tail, RuneProps.along(u, side), ch.hs() * k, 1);
        layLinks(ch.links(), a, tail, ch.link() * k, sag, 1);
    }

    private static void drop(Chain ch) {
        ch.hook().remove();
        for (Vfx.Prop l : ch.links()) l.remove();
    }

    /**
     * 체인 훅: throwAt 틱에 손에서 3D 사슬 갈고리가 겨눈 적 몸으로 뻗음 (fly 틱 — 사슬이 풀려 나감, 1인칭은 눈앞 1.5칸 화면 오른쪽 아래에서) → 꽂힘: 위력 × mult (쇳소리 · 섬광 ·
     * 불씨) → pullTicks 틱에 내 앞 1.8칸으로 끌어옴 (보스 제외 — 사슬이 짧아짐 · 끌려온 길 흙먼지) → 갈고리가 빠져 손으로 돌아와 (3틱) 머리 위에서 돎 (사슬 고리 여섯) →
     * slamAt 틱에 사슬을 내려침: 끌어온 자리 (보스면 그 자리) 둘레 radius 칸 위력 × crush · 기절 stun 틱 (사슬이 땅에 내리꽂힘 · 앞을 보는 내리치는 칼빛 · 충격파 · 금 간 땅)
     */
    static boolean hookSlam(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        double range = k.num("range");
        LivingEntity target = Kit.pickTarget(sp, range, k.num("cone"));
        if (target == null) return noTarget(sp, k);
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        int throwAt = (int) k.num("throwAt");
        int fly = Math.max(1, (int) k.num("fly"));
        int pullT = Math.max(1, (int) k.num("pullTicks"));
        int slamAt = (int) k.num("slamAt");
        int stun = (int) k.num("stun");
        double radius = k.num("radius");
        double mult = k.num("mult");
        double crush = k.num("crush");
        int hookAt = throwAt + fly;
        int pulled = hookAt + pullT;
        int back = pulled + 3;
        boolean boss = PairKit.boss(target);
        Vec3 f0 = front(sp);
        Vec3[] slamPt = {ground(level, V.add(sp.position(), f0, 1.8))};
        int span = slamAt + 10;
        Chain c3 = chain(level, chainStart(sp, false), span, BrawnArt.hideFor(sp), false);
        Chain c1 = chain(level, chainStart(sp, true), span, BrawnArt.onlyFor(sp), true);
        Vec3[] tipAt = {body(target)};
        SkillFx.play(level, "entity.fishing_bobber.throw", sp.position(), 0.8, 0.7);
        SkillFx.play(level, "block.chain.place", sp.position(), 1.2, 0.7);
        // 사슬 · 갈고리: 틱마다 손 · 대상을 다시 잼
        c3.fx().each(throwAt, span - 2, 1, t -> {
            if (!RuneKit.sameLife(sp, life)) return;
            for (Chain ch : new Chain[] {c3, c1}) {
                Vec3 a = chainStart(sp, ch.fp());
                Vec3 tb = target.isRemoved() ? tipAt[0] : body(target);
                if (t <= hookAt) {
                    // 뻗어 나감 (갈고리가 손 크기에서 커짐)
                    double u = (t - throwAt + 1) / (double) (fly + 1);
                    pose(ch, a, V.lerp(a, tb, u), 0.5 + 0.5 * u, 0.0);
                } else if (t <= pulled) {
                    pose(ch, a, tb, 1.0, 0.0);
                } else if (t <= back) {
                    // 빠져 손으로 돌아옴 (늘어지며)
                    double u = (t - pulled) / 3.0;
                    pose(ch, a, V.lerp(tipAt[0], V.add(a, front(sp), 0.6), u), 1.0 - 0.3 * u, 0.4 * (1 - u));
                } else if (t < slamAt - 1) {
                    // 머리 위에서 돎 (반지름 1.25 · 틱마다 50°) — 1인칭은 눈앞 2.6칸 화면 위쪽의 작은 원 (반지름 0.45)
                    double ang = Math.toRadians((t - back) * 50.0);
                    Vec3 ff = front(sp);
                    if (ch.fp()) {
                        Vec3 rim = V.add(V.add(fpHub(sp), V.rightOf(ff), Math.cos(ang) * 0.36), screenUp(sp.getViewVector(1F)), Math.sin(ang) * 0.22);
                        pose(ch, a, rim, 0.6, 0.04);
                    } else {
                        Vec3 hub = V.up(sp.position(), sp.getBbHeight() + 0.75);
                        Vec3 rim = V.add(V.add(hub, ff, Math.cos(ang) * 1.25), V.rightOf(ff), Math.sin(ang) * 1.25);
                        pose(ch, V.add(a, V.UP, 0.5), rim, 0.85, 0.1);
                    }
                } else {
                    // 내려침 (slamAt − 1 ~ slamAt: 머리 위 → 앞 땅, 1인칭은 화면 위쪽 → 앞 땅)
                    double u = Math.min(1, (t - (slamAt - 1)) / 1.0);
                    Vec3 up = ch.fp() ? fpHub(sp) : V.up(V.add(sp.position(), front(sp), 0.6), sp.getBbHeight() + 1.4);
                    pose(ch, a, V.lerp(up, V.up(slamPt[0], 0.1), u), 1.0, 0.0);
                }
                if (t <= pulled) tipAt[0] = tb;
            }
        });
        c3.fx().on(span - 1, () -> {
            drop(c3);
            drop(c1);
        });
        // 꽂힘 → 끌어옴
        RuneKit.later(hookAt, () -> {
            if (!RuneKit.sameLife(sp, life) || target.isRemoved()) return;
            ServerLevel d = sp.level();
            Vec3 tb = body(target);
            hit(sp, life, target, P, mult, r.stat(), x -> {
                BrawnArt.flash(WARD, d, body(x), 1.5, null);
                BrawnArt.sparks(WARD, d, body(x), 6, 1.0, 0.26, 10, null);
            });
            SkillFx.play(d, "block.chain.hit", tb, 1.2, 0.8);
            SkillFx.play(d, "item.trident.hit", tb, 1.0, 0.7);
            if (boss) {
                slamPt[0] = ground(d, target.position());
                return;
            }
            Vec3 from = target.position();
            Vec3 ff = front(sp);
            Vec3 to = ground(d, V.add(sp.position(), ff, 1.8 + Kit.bodyPad(target)));
            slamPt[0] = to;
            for (int i = 1; i <= pullT; i++) {
                final double u = i / (double) pullT;
                final boolean puff = i % 2 == 0;
                RuneKit.later(i, () -> {
                    if (!RuneKit.sameLife(sp, life) || target.isRemoved()) return;
                    Vec3 p = V.lerp(from, to, u * u * (3 - 2 * u));
                    RuneKit.moveTo(target, new Vec3(p.x, RuneKit.groundAt(d, p, p.y), p.z), null);
                    if (puff) BrawnArt.dust(WARD, d, target.position(), 1.0);
                });
            }
            RuneKit.later(pullT, () -> SkillFx.play(sp.level(), "block.chain.break", sp.position(), 1.0, 0.7));
        });
        // 둘째 동작 (사슬을 머리 위로 들어 내려침 — 8.4틱에 내려침)
        RuneKit.later(Math.max(back, slamAt - 8), () -> {
            if (RuneKit.sameLife(sp, life)) mmorpg.fabric.motion.MotionSystem.skill(sp, "rune:hookSlam:slam");
        });
        RuneKit.later(back + 1, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            SkillFx.play(sp.level(), "item.trident.riptide_1", sp.position(), 0.8, 1.2);
            // 머리 위에서 도는 사슬의 한 바퀴 베기 고리 (수호 묶음 spin — 눕힘 · 3인칭 · 다른 사람: 3D 사슬만으로는 도는 것이 잘 안 보였음)
            BrawnArt.spin(WARD, sp.level(), V.up(sp.position(), sp.getBbHeight() + 0.75), 1.35, false, 0.85, BrawnArt.hideFor(sp));
        });
        // 내려침
        RuneKit.later(slamAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel d = sp.level();
            Vec3 g = slamPt[0];
            Vec3 ff = front(sp);
            BrawnArt.smash(WARD, d, g, radius, null);
            BrawnArt.shock(WARD, d, V.up(g, 0.04), radius * 2.4, 1, null);
            BrawnArt.mark(WARD, d, V.up(g, 0.02), radius * 1.8, null);
            BrawnArt.boom(WARD, d, V.up(g, 0.5), radius * 0.6, BrawnArt.hideFor(sp));
            BrawnArt.slashBill(WARD, d, V.up(V.add(sp.position(), ff, 1.5), 1.1), 3.0, 95, BrawnArt.hideFor(sp));
            Vec3 view = sp.getViewVector(1F);
            BrawnArt.eyeSlash(WARD, sp, V.add(V.add(sp.getEyePosition(), view, 1.7), screenUp(view), -0.1), 1.6, 95);
            BrawnArt.rocks(d, V.up(g, 0.4), 6, 3.5, 0.3);
            SkillFx.play(d, "block.chain.fall", g, 1.4, 0.6);
            SkillFx.play(d, "mace.heavy_smash_ground", g, 1.0, 0.9);
            SkillFx.play(d, "block.anvil.land", g, 0.6, 0.7);
            for (LivingEntity e : Kit.around(sp, g, radius, 3)) {
                hit(sp, life, e, P, crush, r.stat(), x -> {
                    BrawnArt.flash(WARD, d, body(x), 1.5, null);
                    if (!PairKit.boss(x)) RuneKit.stun(x, stun, WARD_GLOW, true);
                });
            }
        });
        return true;
    }
}
