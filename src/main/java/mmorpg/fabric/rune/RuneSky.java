package mmorpg.fabric.rune;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import mmorpg.core.Obj;
import mmorpg.core.Runes;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.job.SkyArt;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import mmorpg.fabric.vfx.VfxKit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-03 새 룬 19 의 3묶음 — 쏘고 던지는 다섯 (사용자 "일반 3개 추가, 희귀 5개 추가, 고귀 7개 추가 영우 3개 추가 초월 1개 더 추가하자" → 컨셉 문서 「새 룬 19」 확인
 * "이대로 진행해"): 무속성 · 민첩 느낌 · 그림 묶음 strike (검사의 은빛 달빛 묶음 el_steel + 새 그림 빛의 매 · 초승달 원반 · 빛의 활 — job.SkyArt). 판정은 숨긴 옛 룬 (관통 화살 ·
 * 칼날 부채 · 매 사냥 · 천궁) 을 바탕으로, 그림 · 연출은 새로 (도트 2D + 3D 빛 화살 · 투영 칼날). 옛 함수 이름 (pierceArrow · bladeFan · falconStrike · skyBow) 과
 * 겹치지 않게 새 이름.
 * <ul>
 * <li>피어싱 애로 (일반 · 시전 0.5초): 손 앞에 빛의 활이 그려지며 시위를 당김 (charge 틱 — 3인칭 몸 앞에 세운 활 · 1인칭 조준점 아래) → 3D 빛 화살이 앞 range 칸 (벽 앞까지)
 * 을 speed 칸/틱으로 꿰뚫음 (겨눈 적이 있으면 그 몸을 지나 · 폭 width 칸 · 위력 × mult) → 지나간 자리마다 split 틱 뒤 빛줄이 갈라지며 한 번 더 (위력 × crush). 동작 rn_pierce_arrow (motionAt — 놓는 칸)</li>
 * <li>팰컨 다이브 (희귀 · 단일): 빛의 매가 어깨에서 날아올라 겨눈 적 (range 칸 · cone 도) 위를 돌고 first 틱부터 gap 틱마다 내리꽂힘 (hits 번 · 위력 × mult) → 넷째 가장
 * 큰 급강하 (둘레 radius 칸 · 위력 × crush) 뒤 빛 깃털로 흩어짐. 동작 rn_falcon_strike</li>
 * <li>블레이드 팬 (희귀 · 중거리): throwAt 틱에 투영 칼날 blades 개를 앞 부채꼴 (fan 도 · range 칸) 로 던짐 (speed 칸/틱 — 처음 닿은 적 · 벽 · 끝에 박힘, 적마다 한 번
 * 위력 × mult) → burst 틱에 박힌 칼날이 한꺼번에 터짐 (둘레 radius 칸 · 적마다 한 번 위력 × crush). 동작 rn_blade_fan</li>
 * <li>크레센트 글레이브 (고귀 · 중거리): throwAt 틱에 초승달 원반을 겨눈 적 (range 칸 · cone 도 — 없으면 앞으로) 에게 던짐 (speed 칸/틱) → 둘레 bounceRange 칸의 안 맞은 적
 * bounces 명 사이를 gap 틱마다 튀며 벰 (위력 × mult · 튄 자리를 잇는 달빛 줄) → 마지막 적에서 돌다가 (첫 적을 친 지 10틱 넘게) 손으로 휘어 돌아오며 지나는 길 (폭 width
 * 칸) 의 적을 다시 벰 (위력 × crush). 동작 rn_axe_boomerang</li>
 * <li>스카이 보우 (초월 · 시전 1초): 조준한 곳 (range 칸) 하늘에 거대한 빛의 활이 그려지며 시위가 당겨지고 first 틱부터 gap 틱마다 거대한 3D 빛 화살 hits 발이 내리꽂힘
 * (둘레 radius 칸 · 꽂힌 자리 빛기둥 · 위력 × mult) → 마지막 화살 gap 틱 뒤 둘레 rainRadius 칸에 화살비 (위력 × crush). 쓴 사람의 1인칭에는 조준한 곳 너머
 * 하늘 (화면 위쪽) 에 같은 활. 6돌 쌍둥이 활 (finale — 하늘의 활이 둘 · 화살비가
 * 두 겹, 피해는 그대로). 동작 rn_sky_bow</li>
 * </ul>
 * 피해 시각 = 표 (RUNE_SPREAD) 의 w · t. 같은 적은 10틱 넘게 띄움 (Kit.reserveHit — 몹 무적 시간). 화면 흔들림은 없음 (사용자 "화면 흔들림은 넣지마 멀미나").
 */
final class RuneSky {
    private RuneSky() {}

    static void register() {
        RuneCast.register("lightPierce", RuneSky::lightPierce);
        RuneCast.register("falconDive", RuneSky::falconDive);
        RuneCast.register("fanBlades", RuneSky::fanBlades);
        RuneCast.register("crescentGlaive", RuneSky::crescentGlaive);
        RuneCast.register("heavenBow", RuneSky::heavenBow);
    }

    // ------------------------------------------------------------ 공용

    private static final double[] GLOW = SkyArt.GLOW;
    private static final double[] CORE = SkyArt.CORE;

    /** 잡아 둔 틱에 룬 피해 (같은 적 10틱 띄움 — RuneWater.hit 과 같은 틀). then: 피해가 들어갔으면 */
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

    /** 화면 위쪽 (보는 쪽에 수직 — 고개를 들고 숙여도 화면에서 위) */
    private static Vec3 screenUp(Vec3 look) {
        Vec3 up = V.sub(V.UP, V.scale(look, V.dot(V.UP, look)));
        double l = V.len(up);
        return l < 1e-4 ? V.UP : V.scale(up, 1 / l);
    }

    /** 3인칭 몸 앞 활 자리 (눈 아래 0.3 · 보는 쪽 0.95칸) */
    private static Vec3 bowAt(ServerPlayer sp) {
        return V.add(V.up(sp.getEyePosition(), -0.3), sp.getViewVector(1F), 0.95);
    }

    /** 1인칭 조준점 아래 활 자리 (눈앞 1.8칸 · 화면 아래 0.5) */
    private static Vec3 fpBowAt(ServerPlayer sp) {
        Vec3 view = sp.getViewVector(1F);
        return V.add(V.add(sp.getEyePosition(), view, 1.8), screenUp(view), -0.5);
    }

    /** 몸 가운데 (빛 · 조각이 터지는 자리) */
    private static Vec3 body(LivingEntity e) {
        return Kit.bodyPoint(e);
    }

    private static Vec3 ground(ServerLevel level, Vec3 at) {
        return VfxKit.ground(level, at);
    }

    /** 꿰뚫린 자리 (섬광 · 빛 조각 · 알갱이) */
    private static void pierceMark(ServerLevel level, LivingEntity e, double k) {
        Vec3 c = body(e);
        SkyArt.flash(level, c, 1.3 * k, null);
        SkyArt.shards(level, c, 4, 1.1 * k, 0.32, 12);
        SkyArt.sparks(level, c, 6, 0.9 * k, 0.24, 10, null);
    }

    // ------------------------------------------------------------ 피어싱 애로 (일반)

    /**
     * 피어싱 애로: 빛의 활 (charge 틱 — 0 ~ 5 그려짐 · 6 ~ 7 반쯤 · 8 ~ 다 당김, 3인칭은 몸 앞 세운 활 (화살 = 보는 쪽) · 1인칭은 조준점 아래 활) → charge 틱에 놓음: 3D 빛
     * 화살이 손 앞에서 range 칸 (벽 앞까지) 을 speed 칸/틱으로 날아가 꽂힘 · 지나간 줄은 6칸 토막마다 화살이 지나는 틱에 그어져 split 틱 뒤 갈라짐 (일섬 burst) · 줄 위 적은
     * 화살이 닿는 틱에 위력 × mult, split 틱 뒤 위력 × crush
     */
    static boolean lightPierce(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        int charge = (int) k.num("charge");
        double range = k.num("range");
        double width = k.num("width");
        double speed = k.num("speed");
        int split = (int) k.num("split");
        double mult = k.num("mult");
        double crush = k.num("crush");
        Vec3 view0 = sp.getViewVector(1F);
        SkyArt.Bow b3 = SkyArt.bow(level, bowAt(sp), view0, V.rightOf(front(sp)), 1.7, charge + 10, SkyArt.hideFor(sp));
        SkyArt.Bow b1 = SkyArt.bowFacing(level, fpBowAt(sp), 0.9, charge + 10, SkyArt.onlyFor(sp));
        for (SkyArt.Bow b : new SkyArt.Bow[] {b3, b1}) {
            b.play(0, 0, 3, 2, false);
            b.fx.on(6, () -> b.play(6, 3, 1, 2, false));
            b.fx.on(8, () -> b.play(8, 4, 2, 1, true));
            b.fx.on(charge, () -> b.play(charge, 6, 1, 2, false));
            b.fx.on(charge + 2, () -> b.play(charge + 2, 7, 1, 3, false));
            b.fade(charge + 2, 4);
            b.until(charge + 7);
        }
        // 활이 겨누는 쪽을 따라감
        b3.fx.each(1, charge - 1, 1, t -> {
            if (!RuneKit.sameLife(sp, life)) {
                b3.remove();
                b1.remove();
                return;
            }
            Vec3 v = sp.getViewVector(1F);
            b3.pose(bowAt(sp), v, V.rightOf(front(sp)), 1);
            b1.pose(fpBowAt(sp), null, null, 1);
            if (t % 3 == 0) SkyArt.sparks(sp.level(), V.add(bowAt(sp), v, 0.6), 2, 0.5, 0.18, 8, SkyArt.hideFor(sp));
        });
        SkillFx.play(level, "item.crossbow.loading_start", sp.position(), 1.3, 0.8);
        SkillFx.play(level, "block.amethyst_block.chime", sp.position(), 1.6, 1.0);
        RuneKit.later(charge, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel d = sp.level();
            Vec3 eye = sp.getEyePosition();
            Vec3 view = sp.getViewVector(1F);
            Vec3 from = RuneKit.bowHand(sp);
            // 2026-12-03 겨눈 적이 있으면 (조준 보정 — 활 스킬과 같음) 손에서 그 몸 가운데를 지나 range 칸까지 (벽 앞): 시선이 땅에 먼저 닿아 앞 무리를 비껴가던 것
            // (영상 CI 47054195321 — 내려다보며 쏘면 줄이 과녁 앞 땅에 꽂힘)
            RpgCombat.Aim aim = RpgCombat.aimTarget(sp, range, RuneKit.BOW.numOr("aimAssist", 0));
            Vec3 dir;
            double len;
            if (aim.target() != null && !aim.target().isRemoved()) {
                dir = V.unit(V.sub(body(aim.target()), from));
                len = Math.max(0.5, RuneKit.rayLength(d, from, dir, range));
            } else {
                double reach = Math.max(1, RuneKit.rayLength(d, eye, view, range));
                Vec3 dv = V.sub(V.add(eye, view, reach), from);
                len = Math.max(0.5, V.len(dv));
                dir = V.scale(dv, 1 / len);
            }
            Vec3 end = V.add(from, dir, len);
            int fly = Math.max(1, (int) Math.ceil(len / speed));
            SkyArt.arrow(d, from, end, fly, 2.0, 12, null);
            // 쏘는 축을 감싸는 바람 고리 · 활 섬광 (1인칭 눈 바로 앞은 거름)
            SkyArt.ringFacing(d, V.add(from, dir, 1.2), 0.7, dir, 3, 3, SkyArt.hideFor(sp), 0.9);
            SkyArt.flash(d, V.add(from, dir, 0.9), 1.4, SkyArt.hideFor(sp));
            // 지나간 줄: 6칸 토막마다 화살이 그 토막에 들어서는 틱에 그어지고 split 틱 뒤 갈라짐 (1인칭 눈앞 2칸 안은 뺌)
            for (double s = 1.4; s < len - 0.3; s += 6) {
                final double s0 = s;
                final double s1 = Math.min(len, s + 6);
                RuneKit.later((int) Math.floor(s0 / speed), () -> {
                    if (!RuneKit.sameLife(sp, life)) return;
                    SkyArt.cut(sp.level(), V.add(from, dir, s0), V.add(from, dir, s1), Math.max(1, split - 2), true, null);
                });
            }
            SkillFx.play(d, "item.crossbow.shoot", sp.position(), 1.4, 1.0);
            SkillFx.play(d, "entity.arrow.shoot", sp.position(), 0.7, 1.0);
            for (Kit.LineHit h : RuneKit.lineTargets(sp, from, dir, len, width / 2)) {
                LivingEntity e = h.e();
                int t1 = Math.max(1, (int) Math.ceil(h.t() / speed));
                RuneKit.later(t1, () -> {
                    if (!RuneKit.sameLife(sp, life)) return;
                    hit(sp, life, e, P, mult, r.stat(), x -> {
                        pierceMark(sp.level(), x, 1.0);
                        SkillFx.play(sp.level(), "entity.arrow.hit", body(x), 1.3, 0.8);
                    });
                });
                RuneKit.later(t1 + split, () -> {
                    if (!RuneKit.sameLife(sp, life)) return;
                    hit(sp, life, e, P, crush, r.stat(), x -> {
                        ServerLevel lv = sp.level();
                        SkyArt.xslash(lv, body(x), 1.6, Kit.rand() * 40 - 20);
                        pierceMark(lv, x, 1.2);
                        SkillFx.play(lv, "block.glass.break", body(x), 1.6, 0.5);
                    });
                });
            }
            // 화살이 꽂힌 끝 (벽 · 끝) — 작은 빛 터짐
            RuneKit.later(fly, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                SkyArt.flash(sp.level(), end, 1.0, null);
                SkyArt.sparks(sp.level(), end, 5, 0.8, 0.22, 10, null);
            });
        });
        return true;
    }

    // ------------------------------------------------------------ 팰컨 다이브 (희귀)

    /**
     * 매가 도는 높이 · 반지름 (겨눈 적 발 위) · 크기 (칸 — 돌 때 · 넷째 급강하). 2026-12-03 영상 (CI 47054195321): 4.2칸 위 1.6칸 매가 3인칭 화면 위쪽 끝에 작게 · 1인칭은 화면
     * 밖 → 머리 위 (2.3칸) 를 더 넓게 · 크게 돎 (1인칭에서 먼 쪽 반 바퀴가 화면 안)
     */
    private static final double FALCON_H = 2.3;
    private static final double FALCON_R = 2.4;
    private static final double FALCON_SIZE = 2.0;
    private static final double FALCON_BIG = 2.6;

    /**
     * 팰컨 다이브: 0 ~ 8틱 오른쪽 어깨에서 날아올라 겨눈 적 위로 (날갯짓) → 겨눈 적 위 FALCON_H 칸 · 반지름 FALCON_R 칸을 돎 (틱마다 24°) → 급강하 넷: 맞는 틱 3틱 앞에
     * 머리를 아래로 (칸 6 · 판 180°) 적 바로 위로 치솟았다가 내리꽂혀 그 틱에 몸에 닿음 (위력 × mult · 넷째는 둘레 radius 칸 위력 × crush) → 4틱에 다시 돌던 자리로 솟음. 넷째 뒤 빛 깃털로 흩어짐.
     * 매는 적을 따라감 (틱마다 그 적의 자리로)
     */
    static boolean falconDive(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        LivingEntity target = Kit.pickTarget(sp, k.num("range"), k.num("cone"));
        if (target == null) return noTarget(sp, k);
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        int first = (int) k.num("first");
        int gap = (int) k.num("gap");
        int hits = (int) k.num("hits");
        double mult = k.num("mult");
        double crush = k.num("crush");
        double radius = k.num("radius");
        int last = first + hits * gap; // 넷째 (가장 큰) 급강하
        int[] dives = new int[hits + 1];
        for (int i = 0; i <= hits; i++) dives[i] = first + i * gap;
        Vec3 f0 = front(sp);
        Vec3 shoulder = V.add(V.up(sp.getEyePosition(), -0.25), V.rightOf(f0), 0.45);
        Vfx.Fx fx = Vfx.at(level, shoulder, last + 16);
        Vfx.Sprite bird = SkyArt.falcon(fx, shoulder, 0.6);
        double[] ang0 = {Math.atan2(shoulder.z - target.getZ(), shoulder.x - target.getX())};
        boolean[] gone = {false};
        SkillFx.play(level, "entity.phantom.flap", shoulder, 1.4, 1.0);
        SkillFx.play(level, "entity.parrot.fly", shoulder, 1.2, 1.0);
        SkyArt.feathers(level, shoulder, 5, 0.9, 0.35, 14, SkyArt.hideFor(sp));
        fx.each(1, last + 1, 1, t -> {
            if (gone[0]) return;
            if (!RuneKit.sameLife(sp, life) || target.isRemoved() || !target.isAlive()) {
                // 쓴 사람이 죽었거나 대상이 사라짐 — 매가 흩어짐
                gone[0] = true;
                bird.play(fx.age(), 7, 1, 3, false);
                bird.fade(fx.age() + 1, 3);
                bird.until(fx.age() + 5);
                return;
            }
            Vec3 tg = target.position();
            Vec3 tb = body(target);
            double ang = ang0[0] + Math.toRadians(24) * Math.max(0, t - 8);
            Vec3 circ = new Vec3(tg.x + Math.cos(ang) * FALCON_R, tg.y + FALCON_H + target.getBbHeight() * 0.3, tg.z + Math.sin(ang) * FALCON_R);
            // 지금 단계: 날아감 (0 ~ 8) · 급강하 (dive − 3 ~ dive) · 솟음 (dive ~ dive + 4) · 돎
            int dv = -1;
            for (int i = 0; i <= hits; i++) {
                if (t > dives[i] - 3 && t <= dives[i]) dv = i;
            }
            int up = -1;
            for (int i = 0; i < hits; i++) {
                if (t > dives[i] && t <= dives[i] + 4) up = i;
            }
            boolean big = dv == hits;
            double size = big ? FALCON_BIG : FALCON_SIZE;
            if (t <= 8) {
                double u = t / 8.0;
                Vec3 p = V.lerp(shoulder, circ, u);
                p = V.up(p, Math.sin(Math.PI * u) * 1.6);
                bird.to(p, 0.6 + (FALCON_SIZE - 0.6) * u, 1);
                if (t == 1) bird.play(1, 0, 5, 1, true); // 날아오를 때는 빠른 날갯짓
                if (t == 7) bird.play(7, 0, 5, 2, true);
            } else if (dv >= 0) {
                // 2026-12-03 급강하: 1틱에 적 바로 위 (돌던 높이 + 1칸 — 날개를 접음) 로 치솟았다가 2틱에 곧장 내리꽂힘 (낮게 돌아도 내리꽂는 맛 · 1인칭은 화면 위에서 들어옴)
                int t0 = dives[dv] - 3;
                Vec3 peak = new Vec3(circ.x + (tb.x - circ.x) * 0.75, circ.y + 1.0, circ.z + (tb.z - circ.z) * 0.75);
                Vec3 p = t == t0 + 1 ? peak : V.lerp(peak, V.up(tb, 0.4), (t - t0 - 1) / 2.0);
                if (t == t0 + 1) {
                    bird.play(t, 6, 1, 1, true);
                    bird.roll(180, 1);
                    SkillFx.play(sp.level(), "entity.phantom.swoop", p, big ? 0.9 : 1.3, 1.0);
                }
                bird.to(p, size, 1);
                // 내리꽂히는 빛줄 (매 뒤를 따라 · 짧게)
                if (t == t0 + 2) SkyArt.cut(sp.level(), peak, V.up(tb, 0.6), 1, false, null);
            } else if (up >= 0) {
                double u = (t - dives[up]) / 4.0;
                Vec3 p = V.lerp(V.up(tb, 0.6), circ, 1 - (1 - u) * (1 - u));
                if (t == dives[up] + 1) {
                    bird.roll(0, 2);
                    bird.play(t, 0, 5, 1, true);
                }
                if (t == dives[up] + 4) bird.play(t, 0, 5, 2, true);
                bird.to(p, FALCON_SIZE, 1);
            } else {
                bird.to(circ, FALCON_SIZE, 1);
            }
        });
        // 급강하가 닿는 틱: 피해 · 바람 고리 · 깃털 · 섬광
        for (int i = 0; i <= hits; i++) {
            final int ii = i;
            fx.on(dives[i], () -> {
                if (gone[0] || !RuneKit.sameLife(sp, life) || target.isRemoved()) return;
                ServerLevel lv = sp.level();
                Vec3 tb = body(target);
                Vec3 g = ground(lv, target.position());
                boolean big = ii == hits;
                if (!big) {
                    hit(sp, life, target, P, mult, r.stat(), x -> {
                        SkyArt.flash(lv, body(x), 1.5, null);
                        SkyArt.xslash(lv, body(x), 1.4, Kit.rand() * 50 - 25);
                    });
                    SkyArt.shock(lv, V.up(g, 0.03), 2.6, 1, null);
                    SkyArt.feathers(lv, tb, 6, 1.4, 0.4, 16, null);
                    SkillFx.play(lv, "entity.player.attack.sweep", tb, 1.5, 0.9);
                } else {
                    for (LivingEntity e : Kit.around(sp, target.position(), radius + Kit.bodyPad(target), 3)) {
                        hit(sp, life, e, P, crush, r.stat(), x -> SkyArt.flash(lv, body(x), 1.8, null));
                    }
                    SkyArt.boom(lv, V.up(g, 0.6), 1.1, null);
                    SkyArt.shock(lv, V.up(g, 0.03), radius * 3.2, 1, null);
                    SkyArt.feathers(lv, tb, 16, 2.6, 0.5, 22, null);
                    SkyArt.xslash(lv, tb, 2.4, 0);
                    SkillFx.play(lv, "entity.firework_rocket.large_blast", tb, 1.2, 1.0);
                    SkillFx.play(lv, "entity.phantom.flap", tb, 0.8, 1.0);
                    // 매가 빛 깃털로 흩어짐
                    gone[0] = true;
                    bird.play(fx.age(), 7, 1, 2, false);
                    bird.to(V.up(tb, 0.5), 2.8, 2);
                    bird.fade(fx.age() + 1, 4);
                    bird.until(fx.age() + 6);
                }
            });
        }
        return true;
    }

    // ------------------------------------------------------------ 블레이드 팬 (희귀)

    /** 칼날이 나타나는 자리 (손 앞 칸 — 1인칭 눈앞을 덮지 않게) · 칼날 뒤 빛줄이 시작하는 자리 */
    private static final double BLADE_START = 1.5;
    private static final double TRAIL_FROM = 3.0;

    /**
     * 블레이드 팬: throwAt 틱에 쓴 사람의 오른손 앞에서 투영 칼날 blades 개가 앞 부채꼴 (fan 도 — 보는 쪽 높낮이 절반을 따름) 로 speed 칸/틱 날아감 (칼끝 앞 · 축 둘레로 돎) →
     * 처음 닿은 적 (적마다 한 번 위력 × mult) · 벽 · range 칸에 박힘 (빛이 숨 쉼) → burst 틱에 박힌 칼날이 한꺼번에 터짐 (둘레 radius 칸 — 적마다 한 번 위력 × crush)
     */
    static boolean fanBlades(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        int n = (int) k.num("blades");
        double fan = k.num("fan");
        double range = k.num("range");
        double speed = k.num("speed");
        int throwAt = (int) k.num("throwAt");
        int burst = (int) k.num("burst");
        double radius = k.num("radius");
        double mult = k.num("mult");
        double crush = k.num("crush");
        SkillFx.play(level, "item.trident.throw", sp.position(), 1.3, 0.9);
        RuneKit.later(throwAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel d = sp.level();
            Vec3 eye = sp.getEyePosition();
            Vec3 view = sp.getViewVector(1F);
            Vec3 f = front(sp);
            Vec3 hand = RuneKit.bowHand(sp);
            List<LivingEntity> cands = Kit.around(sp, sp.position(), range + 1.5, 4);
            Set<UUID> struck = new HashSet<>();
            List<Vec3> stuck = new ArrayList<>();
            int wait = burst - throwAt;
            Vfx.Fx fx = RuneProps.fx(d, hand, wait + 8);
            for (int i = 0; i < n; i++) {
                double deg = -fan / 2 + fan * i / Math.max(1, n - 1);
                Vec3 h = RuneKit.turn(f, deg);
                Vec3 dir = V.unit(new Vec3(h.x, view.y * 0.5, h.z));
                // 처음 닿는 적 (몸이 줄에서 0.8칸 + 몸 둘레 안) · 벽 · 끝
                double stop = Math.max(1, RuneKit.rayLength(d, hand, dir, range));
                LivingEntity first = null;
                for (LivingEntity e : cands) {
                    Vec3 q = V.sub(Kit.bodyToward(e, hand, dir), hand);
                    double t = V.dot(q, dir);
                    if (t < 0 || t > stop) continue;
                    if (V.len(V.sub(q, V.scale(dir, t))) > 0.8 + Kit.bodyPad(e)) continue;
                    first = e;
                    stop = t;
                }
                final double stopAt = stop;
                Vec3 end = V.add(hand, dir, stopAt);
                int ticks = Math.max(1, (int) Math.ceil(stopAt / speed));
                stuck.add(end);
                Vec3 face0 = V.rightOf(V.flat(dir).lengthSqr() < 1e-6 ? f : V.unit(V.flat(dir)));
                // 2026-12-03 손 앞 BLADE_START 칸에서 작게 나타나 커지며 날아감 (영상 CI 47054195321: 손에서 일곱 자루가 다 자란 채 겹쳐 던지는 틱의 1인칭 화면을 덮었음)
                final double s0 = Math.min(BLADE_START, stopAt * 0.5);
                RuneSwords.Blade b = RuneSwords.blade(fx, V.add(hand, dir, s0), dir, face0, 1.25, 0.25, GLOW, CORE);
                fx.on(1, () -> b.grow(0.6, 1));
                fx.on(2, () -> b.grow(1, 1));
                for (int t = 1; t <= ticks; t++) {
                    final double u = t / (double) ticks;
                    final Vec3 face = RuneSwords.rot(face0, dir, t * 70.0);
                    fx.on(t, () -> b.pose(V.add(hand, dir, s0 + (stopAt - s0) * u - b.reach()), dir, face, 1));
                }
                // 2026-12-03 날아가는 칼날 뒤 빛줄 (두 토막 — 칼날이 그 토막에 들어서는 틱, 손 앞 TRAIL_FROM 칸부터: 1인칭 눈앞을 덮지 않게). 영상 (CI 47059104383):
                // 3D 칼날만으로는 3인칭에서 작고 1인칭에서는 뒤에서 보여 어둡게 보였음
                double a0 = Math.min(TRAIL_FROM, stopAt);
                if (stopAt - a0 > 1.0) {
                    double a1 = (a0 + stopAt) / 2;
                    for (double[] seg : new double[][] {{a0, a1}, {a1, stopAt}}) {
                        int at = Math.max(1, (int) Math.ceil((seg[0] - s0) / Math.max(0.1, stopAt - s0) * ticks));
                        RuneKit.later(at, () -> {
                            if (!RuneKit.sameLife(sp, life)) return;
                            SkyArt.cut(sp.level(), V.add(hand, dir, seg[0]), V.add(hand, dir, seg[1]), 2, false, null);
                        });
                    }
                }
                // 박힘: 끝이 조금 아래로 기울어 꽂힌 채 머묾 → 터질 때 사라짐
                final Vec3 tilt = V.unit(V.add(dir, V.DOWN, 0.35));
                fx.on(ticks + 1, () -> b.pose(V.add(end, tilt, -b.reach() * 0.75), tilt, face0, 2));
                fx.on(wait, b::remove);
                if (first != null && !struck.contains(first.getUUID())) {
                    struck.add(first.getUUID());
                    LivingEntity e = first;
                    RuneKit.later(ticks, () -> {
                        if (!RuneKit.sameLife(sp, life)) return;
                        hit(sp, life, e, P, mult, r.stat(), x -> pierceMark(sp.level(), x, 0.9));
                        SkillFx.play(sp.level(), "item.trident.hit", body(e), 1.4, 0.8);
                    });
                }
                // 박힌 자리 빛 (숨 쉼) — 2D 빛 알갱이
                RuneKit.later(ticks + 1, () -> {
                    if (!RuneKit.sameLife(sp, life)) return;
                    SkyArt.glint(sp.level(), end, 0.35, Math.max(0.2, (wait - ticks - 1) / 20.0), null, null);
                });
            }
            SkillFx.play(d, "entity.player.attack.sweep", sp.position(), 1.4, 1.0);
            // 한꺼번에 터짐
            RuneKit.later(wait, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel lv = sp.level();
                Set<UUID> boomed = new HashSet<>();
                for (Vec3 p : stuck) {
                    SkyArt.boomSmall(lv, p, 1.5);
                    SkyArt.flash(lv, p, 1.6, SkyArt.hideFor(sp));
                    for (LivingEntity e : Kit.around(sp, p, radius, 2.5)) {
                        if (!boomed.add(e.getUUID())) continue;
                        hit(sp, life, e, P, crush, r.stat(), x -> SkyArt.shards(lv, body(x), 4, 1.2, 0.34, 12));
                    }
                }
                SkillFx.play(lv, "entity.firework_rocket.blast", sp.position(), 1.2, 1.0);
                SkillFx.play(lv, "entity.generic.explode", sp.position(), 1.6, 0.5);
            });
        });
        return true;
    }

    // ------------------------------------------------------------ 크레센트 글레이브 (고귀)

    /**
     * 크레센트 글레이브: throwAt 틱에 오른손 앞에서 초승달 원반 (카메라를 보는 판 — 칸이 돌고 판도 돎) 이 겨눈 적에게 speed 칸/틱 (없으면 앞 range 칸 · 벽 앞까지 — 길 위 적을
     * 지날 때 위력 × mult) → 맞은 적에서 둘레 bounceRange 칸의 안 맞은 적에게 gap 틱마다 튐 (bounces 명까지 — 적마다 한 번 위력 × mult · 튄 자리를 잇는 달빛 줄) → 마지막 자리에서
     * 돌다가 (마지막 튐 3틱 뒤 · 첫 적을 친 지 10틱 넘게) 손으로 옆으로 휘어 돌아옴 (돌아오는 데 max(8, 거리 ÷ 1.5) 틱 — 길에서 폭 width 칸 안 적은 지날 때 위력 × crush)
     */
    static boolean crescentGlaive(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        double range = k.num("range");
        double speed = k.num("speed");
        int bounces = (int) k.num("bounces");
        double bRange = k.num("bounceRange");
        int gap = (int) k.num("gap");
        double width = k.num("width");
        int throwAt = (int) k.num("throwAt");
        double mult = k.num("mult");
        double crush = k.num("crush");
        LivingEntity first = Kit.pickTarget(sp, range, k.num("cone"));
        Vec3 hand0 = RuneKit.bowHand(sp);
        // 길 짜기: 튈 자리 (적) 차례 · 닿는 틱
        List<LivingEntity> chain = new ArrayList<>();
        List<Integer> at = new ArrayList<>();
        Vec3 outEnd;
        int outTicks;
        if (first != null) {
            chain.add(first);
            Set<UUID> used = new HashSet<>();
            used.add(first.getUUID());
            LivingEntity cur = first;
            while (chain.size() < bounces) {
                LivingEntity best = null;
                double bd = bRange + 1e-6;
                for (LivingEntity e : Kit.around(sp, cur.position(), bRange, 3)) {
                    if (used.contains(e.getUUID())) continue;
                    double dd = e.position().distanceTo(cur.position());
                    if (dd < bd) {
                        bd = dd;
                        best = e;
                    }
                }
                if (best == null) break;
                used.add(best.getUUID());
                chain.add(best);
                cur = best;
            }
            outEnd = body(first);
            outTicks = Math.max(1, (int) Math.ceil(V.len(V.sub(outEnd, hand0)) / speed));
            for (int i = 0; i < chain.size(); i++) at.add(throwAt + outTicks + i * gap);
        } else {
            Vec3 eye = sp.getEyePosition();
            Vec3 view = sp.getViewVector(1F);
            outEnd = V.add(eye, view, Math.max(1.5, RuneKit.rayLength(level, eye, view, range)));
            outTicks = Math.max(1, (int) Math.ceil(V.len(V.sub(outEnd, hand0)) / speed));
        }
        int lastHit = at.isEmpty() ? throwAt + outTicks : at.get(at.size() - 1);
        int retAt = at.isEmpty() ? throwAt + outTicks + 2 : Math.max(lastHit + 3, at.get(0) + 10);
        int total = retAt + 30;
        double[] spin = {0};
        // 원반 자리: 날아감 (throwAt ~ throwAt + outTicks) → 튐 (gap 틱마다 다음 적) → 돎 → 돌아옴
        Vec3[] pos = {hand0};
        Map<Integer, Vec3> plan = new HashMap<>();
        boolean[] done = {false};
        RuneKit.later(throwAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel d = sp.level();
            Vec3 start = RuneKit.bowHand(sp);
            Vfx.Fx dx = Vfx.at(d, start, total - throwAt + 6);
            Vfx.Sprite s = SkyArt.disc(dx, start, 0.5);
            SkillFx.play(d, "item.trident.throw", start, 1.6, 1.0);
            SkillFx.play(d, "entity.player.attack.sweep", start, 1.8, 0.6);
            // 길 위 적 (대상이 없을 때 — 앞으로 던진 원반이 지나며 벰)
            Set<UUID> outHit = new HashSet<>();
            dx.each(1, total - throwAt, 1, t -> {
                if (done[0]) return;
                if (!RuneKit.sameLife(sp, life)) {
                    done[0] = true;
                    s.fade(dx.age(), 3);
                    s.until(dx.age() + 4);
                    return;
                }
                int T = throwAt + t; // 쓴 때부터
                spin[0] += 47;
                s.roll(spin[0], 1);
                Vec3 p;
                if (T <= throwAt + outTicks) {
                    double u = t / (double) outTicks;
                    Vec3 aim = chain.isEmpty() ? outEnd : body(chain.get(0));
                    p = V.lerp(start, aim, u);
                    s.to(p, 0.5 + 0.9 * Math.min(1, u * 2), 1);
                    if (chain.isEmpty()) {
                        for (LivingEntity e : Kit.around(sp, p, 1.0 + width / 2, 2)) {
                            if (outHit.add(e.getUUID())) hit(sp, life, e, P, mult, r.stat(), x -> SkyArt.xslash(sp.level(), body(x), 1.3, Kit.rand() * 60 - 30));
                        }
                    }
                } else if (T < retAt) {
                    // 튐: 지금 맞을 적 (지난 마지막 튐의 적 → 다음 적으로 gap 틱에)
                    int i = 0;
                    while (i + 1 < at.size() && T >= at.get(i + 1)) i++;
                    LivingEntity a = chain.isEmpty() ? null : chain.get(i);
                    Vec3 pa = a == null ? outEnd : body(a);
                    if (a != null && i + 1 < at.size() && T > at.get(i)) {
                        LivingEntity b = chain.get(i + 1);
                        double u = (T - at.get(i)) / (double) gap;
                        p = V.lerp(pa, body(b), Math.min(1, u));
                    } else {
                        p = pa;
                    }
                    s.to(p, 1.4, 1);
                } else {
                    // 돌아옴: 마지막 자리 → 손 (옆으로 휘는 길)
                    Vec3 from = plan.computeIfAbsent(0, z -> pos[0]);
                    Vec3 hand = RuneKit.bowHand(sp);
                    double dist = V.len(V.sub(hand, from));
                    int dur = Math.max(8, (int) Math.ceil(dist / 1.5));
                    double u = Math.min(1, (T - retAt) / (double) dur);
                    Vec3 side = V.rightOf(V.unit(V.flat(V.sub(hand, from)).lengthSqr() < 1e-6 ? front(sp) : V.flat(V.sub(hand, from))));
                    p = V.add(V.lerp(from, hand, u), side, Math.sin(Math.PI * u) * Math.min(3.0, dist * 0.3));
                    s.to(p, 1.4 - 0.8 * u * u, 1);
                    // 길에서 폭 width 칸 안 적 (적마다 한 번)
                    for (LivingEntity e : Kit.around(sp, p, width / 2 + 0.9, 2)) {
                        if (plan.containsKey(1000 + e.getId())) continue;
                        plan.put(1000 + e.getId(), p);
                        hit(sp, life, e, P, crush, r.stat(), x -> {
                            SkyArt.xslash(sp.level(), body(x), 1.5, Kit.rand() * 60 - 30);
                            SkyArt.sparks(sp.level(), body(x), 5, 0.9, 0.24, 10, null);
                        });
                    }
                    if (u >= 1) {
                        done[0] = true;
                        s.until(dx.age() + 1);
                        SkyArt.flash(sp.level(), hand, 0.9, SkyArt.hideFor(sp));
                        SkillFx.play(sp.level(), "item.trident.return", hand, 1.4, 0.9);
                        return;
                    }
                }
                pos[0] = p;
                if (T % 2 == 0 && T < retAt) SkyArt.sparks(sp.level(), p, 1, 0.5, 0.2, 8, null);
            });
        });
        // 튐: 맞는 틱마다 피해 · 달빛 줄
        for (int i = 0; i < chain.size(); i++) {
            final int ii = i;
            LivingEntity e = chain.get(i);
            RuneKit.later(at.get(i), () -> {
                if (!RuneKit.sameLife(sp, life) || e.isRemoved()) return;
                ServerLevel lv = sp.level();
                hit(sp, life, e, P, mult, r.stat(), x -> {
                    SkyArt.xslash(lv, body(x), 1.6, Kit.rand() * 60 - 30);
                    SkyArt.flash(lv, body(x), 1.2, null);
                    SkyArt.shards(lv, body(x), 3, 1.0, 0.3, 12);
                });
                SkillFx.play(lv, "item.trident.hit", body(e), 1.6, 0.8);
                if (ii > 0) {
                    LivingEntity prev = chain.get(ii - 1);
                    if (!prev.isRemoved()) SkyArt.cut(lv, body(prev), body(e), 4, false, null);
                }
            });
        }
        return true;
    }

    // ------------------------------------------------------------ 스카이 보우 (초월)

    /**
     * 하늘의 활 (3인칭 — 조준한 곳 위, 카메라를 보는 판 · 화살이 화면 아래): 가운데 높이 · 크기 (칸 — 그림 너비, 활대는 0.85). 2026-12-03 영상 (CI 47054195321): 10.5칸 위 13칸
     * 활이 3인칭 영상 카메라 · 1인칭 화면 위로 잘려 화살만 보였음 → 5.9칸 · 7.5칸 (화살촉 2.9 ~ 오늬 8.7칸 — 이름표 위 · 영상 카메라에 거의 다)
     */
    private static final double SKYBOW_H = 5.9;
    private static final double SKYBOW_SIZE = 7.5;
    /** 그림 안 자리 (크기 몫 · 그림 가운데에서 — sky.py bow 다 당긴 칸): 화살촉 0.4 (화살 쪽) · 오늬 0.37 (반대쪽) */
    private static final double BOW_TIP = 0.4;
    private static final double BOW_NOCK = 0.37;
    /**
     * 1인칭 활 (쓴 사람의 1인칭에만 — 조준한 곳 너머 하늘): 거리 = 조준한 곳 + FP_BACK 칸 (FP_MIN 칸 넘게) · 크기 = 거리 × FP_SIZE (세로 약 17°) · 가운데 = 보는 쪽에서
     * 위로 FP_UP° (화면 위쪽 — 오늬가 화면 위 끝 안, 활대 · 줌통이 적 이름표 위) · 땅에서 FP_LOW° 아래로는 안 감 (내려다보면 땅속). 2026-12-03 영상 (CI 47059104383):
     * 화살촉을 눈높이 −3° 에 두니 활대 · 줌통이 5칸 앞 적의 머리 · 이름표 뒤에 숨어 시위만 보였음
     */
    private static final double FP_BACK = 8;
    private static final double FP_MIN = 14;
    private static final double FP_SIZE = 0.40;
    private static final double FP_UP = 26;
    private static final double FP_LOW = 10;
    /** 6돌 쌍둥이 활: 옆으로 떨어진 거리 (3인칭 칸 · 1인칭 거리 몫) · 크기 몫 */
    private static final double TWIN_SIDE = 3.0;
    private static final double TWIN_FP = 0.24;
    private static final double TWIN_SIZE = 0.85;
    /** 거대한 화살 길이 (칸 — 활에 메긴 화살 0.77 × 7.5 ≈ 5.8 의 9할) */
    private static final double SKYBOW_ARROW = 5.2;

    /** 하늘의 활 하나 (카메라를 봄 · 화살이 화면 아래) — 크기 size 칸까지 6틱에 자라고 시위를 당기고 놓는 시간표 (조준한 곳에 화살이 꽂히는 틱 lands · 화살비 rainAt) */
    private static SkyArt.Bow skyBow(ServerLevel level, Vec3 at, double size, int[] lands, int rainAt, int end, Predicate<ServerPlayer> who) {
        SkyArt.Bow b = SkyArt.bowFacing(level, at, size * 0.25, end + 2, who);
        b.roll(180, 0);
        b.fx.on(1, () -> b.size(size, 6));
        b.play(0, 0, 3, 2, false);
        b.fx.on(6, () -> b.play(6, 3, 1, 4, false));
        b.fx.on(10, () -> b.play(10, 4, 2, 2, true));
        for (int land : lands) {
            int rel = land - 3;
            b.fx.on(rel, () -> b.play(rel, 6, 1, 2, false));
            b.fx.on(rel + 2, () -> b.play(rel + 2, 3, 1, 2, false));
            b.fx.on(rel + 4, () -> b.play(rel + 4, 4, 2, 2, true));
        }
        b.fx.on(rainAt - 4, () -> b.play(rainAt - 4, 6, 1, 3, false));
        b.fx.on(rainAt + 2, () -> b.play(rainAt + 2, 7, 1, 4, false));
        b.fade(rainAt + 2, 8);
        b.until(end);
        return b;
    }

    /** 수평 보는 쪽 f 에서 위로 deg 도 (길이 1) */
    private static Vec3 elevated(Vec3 f, double deg) {
        double a = Math.toRadians(deg);
        return V.add(V.scale(f, Math.cos(a)), V.UP, Math.sin(a));
    }

    /**
     * 스카이 보우: 조준한 곳 c (range 칸 · 땅) 위 SKYBOW_H 칸에 거대한 빛의 활 (카메라를 보는 판 · 화살이 아래) 이 그려지며 (0 ~ 6틱) 시위가 당겨짐 (6 ~ first 틱) → first
     * 틱부터 gap 틱마다: 3틱 앞에 시위를 놓아 (칸 6) 거대한 3D 빛 화살이 활에서 c 둘레로 꽂힘 (빛줄 · 빛기둥 · 충격파 — 둘레 radius 칸 위력 × mult) → 다시 당김 → 마지막 화살
     * gap 틱 뒤 둘레 rainRadius 칸에 화살비 (작은 3D 화살 · 하늘에서 쏟아지는 빛줄 — 위력 × crush, 큰 터짐) → 활이 흩어짐. 쓴 사람의 1인칭에는 그 활 대신 조준한 곳 너머 하늘
     * (화면 위쪽) 에 같은 활이 그려지고 화살이 거기서 날아옴 (1인칭 활 — 내려다보면 조준한 곳 위 하늘이 화면 밖). 6돌 쌍둥이 활 (finale): 활이 둘 (옆으로 나란히 — 화살도 두
     * 발씩) · 화살비가 두 겹 (피해는 그대로)
     */
    static boolean heavenBow(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        double range = k.num("range");
        double radius = k.num("radius");
        double rainR = k.num("rainRadius");
        int first = (int) k.num("first");
        int gap = (int) k.num("gap");
        int hits = (int) k.num("hits");
        double mult = k.num("mult");
        double crush = k.num("crush");
        boolean fin = RuneLimited.finale(sp, r);
        Vec3 c = ground(level, RuneKit.groundAim(sp, range));
        Vec3 toMe = V.flat(V.sub(sp.position(), c));
        Vec3 face = V.len(toMe) < 1e-4 ? V.scale(front(sp), -1) : V.unit(toMe);
        Vec3 side = V.rightOf(V.scale(face, -1));
        int rainAt = first + hits * gap;
        int end = rainAt + 12;
        int[] lands = new int[hits];
        for (int i = 0; i < hits; i++) lands[i] = first + i * gap;
        Predicate<ServerPlayer> others = SkyArt.hideFor(sp);
        Predicate<ServerPlayer> mine = SkyArt.onlyFor(sp);
        double twin = fin ? TWIN_SIZE : 1;
        // 하늘의 활 (조준한 곳 위 — 쓴 사람의 1인칭에는 숨김): 하나 · 6돌은 옆으로 둘
        Vec3 sky = V.up(c, SKYBOW_H);
        double size3 = SKYBOW_SIZE * twin;
        List<Vec3> at3 = fin ? List.of(V.add(sky, side, -TWIN_SIDE), V.add(sky, side, TWIN_SIDE)) : List.of(sky);
        // 1인칭 활 (쓴 사람의 1인칭에만): 조준한 곳 너머 하늘 · 화면 위쪽
        Vec3 eye = sp.getEyePosition();
        Vec3 look = sp.getViewVector(1F);
        Vec3 f1 = front(sp);
        double rb = Math.max(FP_MIN, Math.hypot(c.x - eye.x, c.z - eye.z) + FP_BACK);
        double size1 = rb * FP_SIZE * twin;
        double pitch = Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, look.y))));
        Vec3 mid1 = V.add(eye, elevated(f1, Math.min(60, Math.max(FP_LOW, pitch + FP_UP))), rb);
        double tipY = mid1.y - BOW_TIP * size1;
        if (tipY < c.y + 0.5) mid1 = V.up(mid1, c.y + 0.5 - tipY);
        Vec3 right1 = V.rightOf(f1);
        List<Vec3> at1 = fin ? List.of(V.add(mid1, right1, -rb * TWIN_FP), V.add(mid1, right1, rb * TWIN_FP)) : List.of(mid1);
        for (Vec3 a : at3) skyBow(level, a, size3, lands, rainAt, end, others);
        for (Vec3 a : at1) skyBow(level, a, size1, lands, rainAt, end, mine);
        RuneKit.ultSkyFor(sp, level, c, "heavenBow", end + 20, null);
        SkillFx.play(level, "block.beacon.activate", sky, 1.4, 1.6);
        SkillFx.play(level, "item.crossbow.loading_start", sp.position(), 0.8, 1.0);
        double arrowLen = SKYBOW_ARROW * twin;
        Set<UUID> rained = new HashSet<>();
        for (int i = 0; i < hits; i++) {
            final int ii = i;
            int land = lands[i];
            // 놓음 (3틱 앞) — 거대한 3D 화살이 활의 오늬에서 꽂히는 자리로 · 빛줄 (하늘의 활 → 그 밖의 사람 · 1인칭 활 → 쓴 사람의 1인칭)
            RuneKit.later(land - 3, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                Vec3 g = ground(d, ii == 0 ? c : V.add(c, RuneKit.turn(face, ii * 72 + 20), radius * 0.35));
                Vec3 in = V.up(g, -0.6);
                for (Vec3 a : at3) {
                    SkyArt.arrow(d, V.up(a, BOW_NOCK * size3), in, 3, arrowLen, 16, null, others);
                    SkyArt.cut(d, V.up(a, -BOW_TIP * size3), V.up(g, 0.2), 3, false, others);
                }
                for (Vec3 a : at1) {
                    Vec3 u1 = screenUp(V.unit(V.sub(a, eye)));
                    SkyArt.arrow(d, V.add(a, u1, BOW_NOCK * size1), in, 3, SKYBOW_ARROW / SKYBOW_SIZE * size1, 16, null, mine);
                    SkyArt.cut(d, V.add(a, u1, -BOW_TIP * size1), V.up(g, 0.2), 3, false, mine);
                    SkyArt.flash(d, V.add(a, u1, -BOW_TIP * size1), size1 * 0.22, mine);
                }
                SkillFx.play(d, "item.crossbow.shoot", sky, 0.7, 1.6);
                if (ii == 0) RuneKit.ultFlashFor(sp, d, c, "heavenBow", "flash", mmorpg.fabric.skill.Opt.of("time", new double[] {0.03, 0, 0.3}));
            });
            // 꽂힘 — 피해 · 빛기둥 · 충격파 · 터짐
            RuneKit.later(land, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                Vec3 g = ground(d, ii == 0 ? c : V.add(c, RuneKit.turn(face, ii * 72 + 20), radius * 0.35));
                SkyArt.pillar(d, g, 9.0, 2, null);
                SkyArt.boomSmall(d, V.up(g, 0.4), 2.2);
                SkyArt.shock(d, V.up(g, 0.03), radius * 2.6, 1, null);
                SkyArt.mark(d, V.up(g, 0.02), radius * 1.4, null);
                SkillFx.play(d, "entity.firework_rocket.blast", g, 0.8, 1.6);
                SkillFx.play(d, "entity.generic.explode", g, 1.4, 0.7);
                for (LivingEntity e : Kit.around(sp, g, radius, 3)) {
                    hit(sp, life, e, P, mult, r.stat(), x -> SkyArt.flash(d, body(x), 1.5, null));
                }
            });
        }
        // 화살비: rainAt − 9 ~ rainAt − 3 틱에 하늘에서 작은 3D 화살 · 빛줄이 둘레에 쏟아짐 → rainAt 에 큰 터짐 · 피해 (땅 범위 고리는 없음 — 굵은 도트 띠, 1묶음 스톰
        // 클라우드와 같은 까닭)
        int n = fin ? 40 : 22;
        for (int j = 0; j < n; j++) {
            int startAt = rainAt - 9 + (j % 7);
            RuneKit.later(startAt, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                double a = Kit.rand() * Math.PI * 2;
                double dd = Math.sqrt(Kit.rand()) * rainR;
                Vec3 g = ground(d, new Vec3(c.x + Math.cos(a) * dd, c.y, c.z + Math.sin(a) * dd));
                BowFx.fallArrow(d, g, 1.7, 9.0, Math.max(2, rainAt - startAt - 1), 10, GLOW, CORE);
                if (Kit.rand() < 0.5) SkyArt.cut(d, V.up(g, 9.0), V.up(g, 0.3), 2, false, null);
            });
        }
        RuneKit.later(rainAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel d = sp.level();
            SkyArt.boom(d, V.up(c, 0.8), 2.2, null);
            SkyArt.shock(d, V.up(c, 0.03), rainR * 2.2, 1, null);
            SkyArt.pillar(d, c, 12.0, 2, null);
            for (int q = 0; q < 6; q++) {
                Vec3 g = ground(d, V.add(c, RuneKit.turn(face, q * 60 + 30), rainR * 0.6));
                SkyArt.boomSmall(d, V.up(g, 0.3), 1.8);
                SkyArt.pillar(d, g, 6.5, 2, null);
            }
            SkyArt.sparks(d, V.up(c, 1.2), 18, rainR * 0.8, 0.4, 20, null);
            RuneKit.ultFlashFor(sp, d, c, "heavenBow", "flash", mmorpg.fabric.skill.Opt.of("time", new double[] {0.03, 0.05, 0.45}));
            SkillFx.play(d, "entity.firework_rocket.large_blast", c, 0.7, 2.0);
            SkillFx.play(d, "entity.generic.explode", c, 0.9, 1.4);
            for (LivingEntity e : Kit.around(sp, c, rainR, 4)) {
                if (!rained.add(e.getUUID())) continue;
                hit(sp, life, e, P, crush, r.stat(), x -> {
                    SkyArt.xslash(d, body(x), 2.0, Kit.rand() * 40 - 20);
                    SkyArt.flash(d, body(x), 1.8, null);
                });
            }
        });
        return true;
    }
}
