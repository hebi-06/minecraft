package mmorpg.fabric.rune;

import java.util.function.Consumer;
import java.util.function.Predicate;
import mmorpg.core.Obj;
import mmorpg.core.Runes;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.job.WaterArt;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import mmorpg.fabric.vfx.VfxKit;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-03 새 룬 19 의 2묶음 — 물 넷 (사용자 "일반 3개 추가, 희귀 5개 추가, 고귀 7개 추가 영우 3개 추가 초월 1개 더 추가하자" → 컨셉 문서 「새 룬 19」 확인
 * "이대로 진행해"): 물 원소 (원소 반응 — 물 뒤 전기 룬이면 감전) · 그림 묶음 tide (물결 el_water — 바닷빛 몸 · 하늘빛 물보라 · 흰 거품, job.WaterArt). 판정은 숨긴 옛 해류 룬
 * (RuneTide 소용돌이 감옥 · 해일 — 끌어당김 · 띄움 · 밀어냄) 을 바탕으로, 그림 · 연출은 새로 (도트 2D 물 채찍 · 소용돌이 · 물대포 줄기 · 옆모습 파도 · 물보라 왕관 ·
 * 물기둥 + 바닐라 물보라). 옛 해류 룬의 함수 이름 (tideLance · healingRain · maelstrom · tidalWave · leviathan) 과 겹치지 않게 새 이름.
 * <ul>
 * <li>타이드 래시 (일반 · 민첩 · 중거리): 손에 물이 감겼다가 물 채찍이 앞 range 칸 부채꼴 (cone 도) 을 오른쪽 → 왼쪽 (first 틱 · 위력 × mult), gap 틱 뒤 왼쪽 → 오른쪽
 * (위력 × crush) 으로 휘감아 침 — 둘째에 맞은 적은 pull 칸 끌려옴 (보스 제외). 동작 rn_gale_slash (motionAt) → rn_blood_crescent (rune:tideLash:back)</li>
 * <li>메일스트롬 (희귀 · 마력 · 중거리 장판): 조준한 곳 (range 칸 안) 땅에 소용돌이 (반지름 radius 칸) — first 틱부터 gap 틱마다 물살로 hits 번 치며 가운데로 끌어당김 (보스
 * 제외) → 끝에 가운데서 물기둥이 솟아 터지며 띄움 (위력 × crush · 보스 제외). 동작 rn_maelstrom (휘젓다가 58틱에 두 손을 치켜듦)</li>
 * <li>하이드로 캐논 (고귀 · 마력 · 시전 0.8초): 두 손 앞에 물이 모였다가 (charge 틱) 조준한 곳 (range 칸 · 조준한 적 · 벽 앞까지) 까지 물대포가 꿰뚫음 (폭 width 칸 · 맞은
 * 적 모두 · 밀쳐냄) → burst 틱 뒤 끝에서 물이 터짐 (둘레 splash 칸 · 위력 × crush). 동작 rn_palm_blast (motionAt 틱 뒤 — 두 손을 내지르는 칸 = 쏘는 틱)</li>
 * <li>타이달 웨이브 (영웅 · 마력 · 시전 1초): 조준한 곳 (range 칸) 의 왼쪽에 높이 height 칸 · 폭 span 칸 파도가 솟아 (0 ~ first 틱) 오른쪽으로 sweep 칸을 휩쓸며 first 틱부터
 * gap 틱마다 덮침 (hits 번 · 밀쳐냄) → 끝에서 부서짐 (위력 × crush). 파도 자리는 쓴 사람 앞 2칸부터 (쓴 사람 쪽으로 오지 않음 — 1인칭에서는 화면을 가로질러 지나감,
 * 눈에서 6칸 안의 파도 판은 1인칭에서 뺌). 동작 rn_leviathan (두 손을 치켜들어 파도를 일으킨 뒤 20틱에 앞으로 내지름)</li>
 * </ul>
 * 피해 시각 = 표 (RUNE_SPREAD) 의 w · t. 같은 적은 10틱 넘게 띄움 (Kit.reserveHit — 몹 무적 시간). 화면 흔들림은 없음 (사용자 "화면 흔들림은 넣지마 멀미나").
 */
final class RuneWater {
    private RuneWater() {}

    static void register() {
        RuneCast.register("tideLash", RuneWater::tideLash);
        RuneCast.register("whirlpool", RuneWater::whirlpool);
        RuneCast.register("hydroCannon", RuneWater::hydroCannon);
        RuneCast.register("tidalSweep", RuneWater::tidalSweep);
    }

    // ------------------------------------------------------------ 공용

    /** 잡아 둔 틱에 룬 피해 (같은 적 10틱 띄움 — RuneVolt.hit 과 같은 틀). then: 피해가 들어갔으면 */
    private static void hit(ServerPlayer sp, String life, LivingEntity e, double P, double mult, String stat, Consumer<LivingEntity> then) {
        if (!(mult > 0)) return;
        Kit.hitAt(sp, e, Kit.reserveHit(sp, e, Tasks.now()), () -> RuneKit.sameLife(sp, life), () -> {
            if (RuneKit.runeHit(sp, e, P, mult, stat) > 0 && then != null) then.accept(e);
        });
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

    /** 1인칭 화면 오른쪽 아래 (눈앞 ahead 칸 — 손끝 물 구슬) */
    private static Vec3 fpHand(ServerPlayer sp, double ahead) {
        Vec3 view = sp.getViewVector(1F);
        Vec3 right = V.rightOf(V.flat(view));
        return V.add(V.add(V.add(sp.getEyePosition(), view, ahead), right, 0.34 * ahead / 0.9), screenUp(view), -0.27 * ahead / 0.9);
    }

    /** 1인칭 화면 아래 가운데 (눈앞 1칸 · 아래 0.3 — 두 손 앞 물 구슬) */
    private static Vec3 fpLow(ServerPlayer sp) {
        Vec3 view = sp.getViewVector(1F);
        return V.add(V.add(sp.getEyePosition(), view, 1.0), screenUp(view), -0.3);
    }

    /** 3인칭 두 손 앞 (가슴 높이 · 보는 쪽 0.75칸) */
    private static Vec3 chest(ServerPlayer sp) {
        return V.add(V.up(sp.position(), 1.2), sp.getViewVector(1F), 0.75);
    }

    /** 수평으로 r 칸 안 아무 데 */
    private static Vec3 jitter(Vec3 c, double r) {
        double a = Kit.rand() * Math.PI * 2;
        double d = Math.sqrt(Kit.rand()) * r;
        return new Vec3(c.x + Math.cos(a) * d, c.y, c.z + Math.sin(a) * d);
    }

    /** 맞은 자리의 물보라 (적 발밑 왕관 · 몸의 물방울) */
    private static void soak(ServerLevel level, LivingEntity e, double k) {
        double pad = Kit.bodyPad(e);
        WaterArt.splash(level, VfxKit.ground(level, e.position()), (1.3 + pad) * k, 0.45, null);
        WaterArt.drops(level, Kit.bodyPoint(e), 5, 0.8 * k, 0.28, 12);
        SkillFx.particle(level, ParticleTypes.SPLASH, Kit.bodyPoint(e), 10, 0.3, 0.15);
    }

    /** 손끝에 물이 감김 (ticks 틱): 3인칭 — 오른손 앞 물 구슬이 커지고 물방울이 튐, 1인칭 — 화면 오른쪽 아래의 작은 물 구슬 (손을 따라감) */
    private static void handWater(ServerPlayer sp, String life, int ticks) {
        ServerLevel level = sp.level();
        Vec3 h0 = RuneKit.bowHand(sp);
        Vfx.Fx out = Vfx.at(level, h0, ticks + 5, WaterArt.hideFor(sp));
        Vfx.Sprite o3 = WaterArt.orb(out, h0, 0.25);
        Vec3 f0 = fpHand(sp, 1.0);
        Vfx.Fx eye = Vfx.at(level, f0, ticks + 5, WaterArt.onlyFor(sp));
        Vfx.Sprite o1 = WaterArt.orb(eye, f0, 0.08);
        out.each(1, ticks, 1, t -> {
            if (!RuneKit.sameLife(sp, life)) {
                o3.remove();
                o1.remove();
                return;
            }
            double q = t / (double) Math.max(1, ticks);
            Vec3 h = RuneKit.bowHand(sp);
            o3.to(h, 0.25 + 0.35 * q, 1);
            o1.to(fpHand(sp, 1.0), 0.08 + 0.08 * q, 1);
            // 2026-12-03 CI 47045787410 1인칭: 손의 바닐라 물보라는 눈앞에서 큰 파란 네모로 화면을 덮었음 → 3인칭 손의 물방울 그림만.
            // CI 47048098101 1인칭: 그 물방울도 눈 0.5칸 앞이라 화면 가운데 큰 덩어리 → 쓴 사람 1인칭에서 거름 (1인칭은 화면 아래 구슬만)
            if (t % 3 == 0) WaterArt.drops(sp.level(), h, 2, 0.5, 0.22, 8, WaterArt.hideFor(sp));
        });
        o3.fade(ticks, 3);
        o1.fade(ticks, 3);
    }

    // ------------------------------------------------------------ 타이드 래시 (일반)

    /**
     * 타이드 래시: 손에 물이 감김 (first 틱) → 물 채찍이 앞 range 칸 부채꼴을 오른쪽 → 왼쪽 (위력 × mult) → gap 틱 뒤 왼쪽 → 오른쪽 (위력 × crush · 맞은 적 pull 칸
     * 끌어옴). 채찍 판 = 물결 묶음의 휘두른 자국 (전방 참격 — 3인칭은 휘두른 면 그대로 · 1인칭은 눈 아래 누운 반달), 채찍 끝 호를 따라 물보라 · 물방울
     */
    static boolean tideLash(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        int first = (int) k.num("first");
        int gap = (int) k.num("gap");
        handWater(sp, life, first);
        SkillFx.play(level, "item.bucket.fill", sp.position(), 1.3, 0.6);
        lash(sp, r, P, k, life, first, true, k.num("mult"), 0);
        // 둘째 휘두름 동작 (rn_blood_crescent — 왼쪽 → 오른쪽 0 ~ 3.6틱 → 맞는 틱 3틱 전에)
        RuneKit.later(first + gap - 3, () -> {
            if (RuneKit.sameLife(sp, life)) mmorpg.fabric.motion.MotionSystem.skill(sp, "rune:tideLash:back");
        });
        lash(sp, r, P, k, life, first + gap, false, k.num("crush"), k.num("pull"));
        return true;
    }

    /** 채찍 한 번 (at 틱 — rightToLeft 면 오른쪽 → 왼쪽): 물 채찍 판 · 부채꼴 끝을 따라 물보라 · 맞은 적 (pull 칸 끌어옴 — 0 이면 그대로) */
    private static void lash(ServerPlayer sp, Runes.Rune r, double P, Obj k, String life, int at, boolean rightToLeft, double mult, double pull) {
        RuneKit.later(at, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel d = sp.level();
            Vec3 f = front(sp);
            Vec3 side = V.rightOf(f);
            Vec3 c = sp.position();
            double range = k.num("range");
            double half = Math.toRadians(k.num("cone") / 2);
            RuneKit.arc(d, V.up(V.add(c, f, range * 0.46), 1.0), f, Opt.of("shape", "arc", "flip", rightToLeft, "size", range * 0.72, "life", 0.32, "speed", 0.0,
                    "spin", 0.0, "front", true, "color", WaterArt.GLOW, "aura", WaterArt.CORE));
            // 채찍 끝 (부채꼴 끝 호) 을 따라 휘두르는 쪽으로 한 틱씩: 물보라 왕관 · 물방울 · 바닐라 물보라
            for (int i = 0; i <= 4; i++) {
                double a = rightToLeft ? half - 2 * half * i / 4 : -half + 2 * half * i / 4;
                Vec3 dir = V.add(V.scale(f, Math.cos(a)), side, Math.sin(a));
                Vec3 p = VfxKit.ground(d, V.add(c, dir, range * 0.82));
                RuneKit.later(i, () -> {
                    if (!RuneKit.sameLife(sp, life)) return;
                    ServerLevel lv = sp.level();
                    WaterArt.splash(lv, p, 1.1, 0.4, null);
                    WaterArt.drops(lv, V.up(p, 0.5), 3, 0.7, 0.26, 10);
                    SkillFx.particle(lv, ParticleTypes.SPLASH, V.up(p, 0.4), 8, 0.4, 0.2);
                });
            }
            SkillFx.play(d, "entity.player.splash.high_speed", c, 1.5, 0.55);
            SkillFx.play(d, "item.trident.riptide_1", c, 1.7, 0.4);
            for (LivingEntity e : RuneKit.coneTargets(sp, range, k.num("cone"), 12)) {
                hit(sp, life, e, P, mult, r.stat(), x -> {
                    soak(sp.level(), x, 1.0);
                    if (pull > 0 && !PairKit.boss(x)) {
                        Vec3 to = V.flat(V.sub(sp.position(), x.position()));
                        double dist = V.len(to);
                        if (dist > 1.8) RuneKit.knock(x, to, Math.min(pull, dist - 1.5) * 0.45, 0.12);
                    }
                });
            }
        });
    }

    // ------------------------------------------------------------ 메일스트롬 (희귀)

    /**
     * 메일스트롬: 조준한 곳 땅에 소용돌이 (두 겹 — 바깥 반지름 radius · 안쪽 0.55 배가 더 빨리 돎) 가 8틱에 펼쳐짐 · 땅 고리 (예고) · 테를 따라 도는 물보라 →
     * first 틱부터 gap 틱마다 물살 (물결 고리 · 물보라 왕관 · 안의 적 위력 × mult · 가운데로 끌어당김) → 끝에 소용돌이가 오므라들고 가운데서 물기둥이 솟아 터짐
     * (물보라 · 젖은 땅 · 위력 × crush · 띄움)
     */
    static boolean whirlpool(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Vec3 g = VfxKit.ground(level, RuneKit.groundAim(sp, k.num("range")));
        double R = k.num("radius");
        int first = (int) k.num("first");
        int gap = (int) k.num("gap");
        int hits = (int) k.num("hits");
        int end = first + hits * gap;
        WaterArt.ring(level, V.up(g, 0.02), R, first, end - first + 2);
        Vfx.Sprite outer = WaterArt.vortex(level, g, R, end, -210, 0.92);
        Vfx.Sprite inner = WaterArt.vortex(level, V.up(g, 0.03), R * 0.55, end, -360, 0.85);
        SkillFx.play(level, "block.bubble_column.whirlpool_inside", g, 0.8, 1.0);
        SkillFx.play(level, "item.trident.riptide_2", g, 0.8, 0.7);
        double a0 = Kit.rand() * Math.PI * 2;
        // 테를 따라 도는 물보라 (3틱마다 — 돌아가는 쪽으로 물보라 · 6틱마다 물방울)
        for (int t = 2; t < end; t += 3) {
            final int tt = t;
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                for (int j = 0; j < 4; j++) {
                    double a = a0 - tt * 0.32 + j * Math.PI / 2;
                    Vec3 p = V.up(new Vec3(g.x + Math.cos(a) * R * 0.88, g.y, g.z + Math.sin(a) * R * 0.88), 0.25);
                    d.sendParticles(ParticleTypes.SPLASH, p.x, p.y, p.z, 2, 0.15, 0.05, 0.15, 0.1);
                    d.sendParticles(ParticleTypes.BUBBLE_POP, p.x, p.y + 0.1, p.z, 1, 0.2, 0.05, 0.2, 0.02);
                }
                if (tt % 6 == 2) WaterArt.drops(d, V.up(g, 0.3), 4, R * 0.55, 0.28, 10);
            });
        }
        double mult = k.num("mult");
        double pull = k.num("pull");
        for (int i = 0; i < hits; i++) {
            final int ii = i;
            RuneKit.later(first + i * gap, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                WaterArt.shock(d, V.up(g, 0.03), R * 2.1, 1, null);
                for (int j = 0; j < 2; j++) WaterArt.splash(d, VfxKit.ground(d, jitter(g, R * 0.7)), 1.2 + Kit.rand() * 0.4, 0.4, null);
                SkillFx.play(d, "block.bubble_column.whirlpool_inside", g, 0.9 + ii * 0.05, 0.6);
                for (LivingEntity e : Kit.around(sp, g, R, 3)) {
                    hit(sp, life, e, P, mult, r.stat(), x -> {
                        if (RuneKit.fxQuota("whirlpool", 6)) soak(sp.level(), x, 0.9);
                    });
                    if (PairKit.boss(e)) continue;
                    // 가운데로 (+ 조금 돌며) 끌어당김
                    Vec3 to = V.sub(g, e.position());
                    double dist = Math.hypot(to.x, to.z);
                    if (dist < 0.6) continue;
                    Vec3 in = V.flat(to);
                    Vec3 tan = new Vec3(-in.z, 0, in.x);
                    double s = pull * Math.min(1, dist / 2.5);
                    Kit.knockback(e, in.x * s + tan.x * s * 0.5, in.z * s + tan.z * s * 0.5, 0.05);
                }
            });
        }
        // 물기둥
        double crush = k.num("crush");
        double lift = k.num("lift");
        RuneKit.later(end, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel d = sp.level();
            if (outer != null) outer.to(null, R * 0.5, 5);
            if (inner != null) inner.to(null, R * 0.3, 5);
            WaterArt.geyser(d, g, 5.6, 2, null);
            WaterArt.splash(d, g, 3.6, 0.6, null);
            WaterArt.boom(d, V.up(g, 0.4), 1.5, null);
            WaterArt.shock(d, V.up(g, 0.03), R * 2.6, 1, null);
            WaterArt.drops(d, V.up(g, 2.0), 22, 2.4, 0.4, 22);
            WaterArt.mist(d, g, 3.4);
            WaterArt.pool(d, g, R * 0.8, 30, 0.75);
            SkillFx.play(d, "entity.generic.splash", g, 0.7, 1.2);
            SkillFx.play(d, "block.bubble_column.upwards_inside", g, 1.0, 1.0);
            SkillFx.play(d, "item.trident.riptide_3", g, 0.9, 1.0);
            for (LivingEntity e : Kit.around(sp, g, R + 0.5, 4)) {
                hit(sp, life, e, P, crush, r.stat(), x -> {
                    if (RuneKit.fxQuota("whirlpoolCrush", 6)) soak(sp.level(), x, 1.2);
                    if (!PairKit.boss(x)) Kit.knockback(x, 0, 0, lift);
                });
            }
        });
        return true;
    }

    // ------------------------------------------------------------ 하이드로 캐논 (고귀)

    /**
     * 하이드로 캐논: 두 손 앞에 물 구슬이 커지며 물방울이 모임 (charge 틱 — 3인칭 가슴 앞 · 1인칭 화면 아래 가운데) → 조준한 곳 (조준한 적의 몸 · 시선이 닿은 블록 ·
     * range 칸) 까지 물대포 (가슴 앞부터 — 쓴 사람 1인칭에는 눈앞 1.5칸부터 가는 줄기) · 줄기 위 적 모두 위력 × mult · 밀쳐냄 → burst 틱 뒤 끝에서 터짐
     * (큰 물보라 · 물결 고리 · 둘레 splash 칸 위력 × crush · 바깥으로 밀어냄)
     */
    static boolean hydroCannon(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        int charge = (int) k.num("charge");
        int burst = (int) k.num("burst");
        double range = k.num("range");
        double width = k.num("width");
        double splashR = k.num("splash");
        double knock = k.num("knock");
        Vfx.Fx out = Vfx.at(level, chest(sp), charge + 4, WaterArt.hideFor(sp));
        Vfx.Sprite o3 = WaterArt.orb(out, chest(sp), 0.3);
        Vfx.Fx eye = Vfx.at(level, fpLow(sp), charge + 4, WaterArt.onlyFor(sp));
        Vfx.Sprite o1 = WaterArt.orb(eye, fpLow(sp), 0.08);
        out.each(1, charge, 1, t -> {
            if (!RuneKit.sameLife(sp, life)) {
                o3.remove();
                o1.remove();
                return;
            }
            double q = t / (double) Math.max(1, charge);
            Vec3 c = chest(sp);
            o3.to(c, 0.3 + 0.75 * q, 1);
            o1.to(fpLow(sp), 0.08 + 0.12 * q, 1);
        });
        o3.fade(charge, 2);
        o1.fade(charge, 2);
        SkillFx.play(level, "item.bucket.fill", sp.position(), 0.8, 0.9);
        SkillFx.play(level, "block.water.ambient", sp.position(), 1.3, 0.8);
        double mult = k.num("mult");
        double crush = k.num("crush");
        RuneKit.later(charge, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel d = sp.level();
            Vec3 eyeP = sp.getEyePosition();
            Vec3 view = sp.getViewVector(1F);
            LivingEntity aimed = Kit.pickTarget(sp, range, 4);
            Vec3 end = aimed != null ? Kit.bodyPoint(aimed) : V.add(eyeP, view, RuneKit.rayLength(d, eyeP, view, range));
            Vec3 from = chest(sp);
            Vec3 dv = V.sub(end, from);
            double len = Math.max(0.5, V.len(dv));
            Vec3 dir = V.scale(dv, 1 / len);
            // 물대포: 3인칭 · 둘레 사람 — 가슴 앞부터 굵게, 쓴 사람 1인칭 — 눈앞 1.5칸 (조준점 조금 아래) 부터 가늘게 (화면을 덮지 않게)
            WaterArt.jet(d, from, end, width * 0.8, 0.6, WaterArt.hide1p(sp));
            // 1인칭: 줄기 판은 눈에서 줄기 쪽으로 보면 눕은 판이 되어 보이지 않았음 (CI 47045787410) → 화면 아래 가운데에서 조준한 곳으로 물 구슬이 틱마다 날아감
            stream1p(sp, life, end, 10);
            WaterArt.flash(d, V.add(from, dir, 0.7), 1.6, WaterArt.hideFor(sp));
            // 줄기를 따라 물보라 · 끝에 닿은 자리 물보라 왕관
            for (double s = 2.6; s < len; s += 2.0) { // 눈앞 (가슴 앞 2.5칸 안) 은 빼 1인칭 화면에 큰 물보라 네모가 뜨지 않게
                Vec3 p = V.add(from, dir, s);
                d.sendParticles(ParticleTypes.SPLASH, p.x, p.y, p.z, 6, 0.3, 0.3, 0.3, 0.15);
            }
            WaterArt.splash(d, VfxKit.ground(d, end), 2.0, 0.5, null);
            WaterArt.burst(d, end, 1.4, 0.35, Opt.of());
            SkillFx.play(d, "entity.player.splash.high_speed", sp.position(), 0.7, 1.2);
            SkillFx.play(d, "item.trident.riptide_3", sp.position(), 1.3, 0.8);
            for (Kit.LineHit lh : RuneKit.lineTargets(sp, from, dir, len, width / 2)) {
                hit(sp, life, lh.e(), P, mult, r.stat(), x -> {
                    soak(sp.level(), x, 1.0);
                    if (!PairKit.boss(x)) RuneKit.knock(x, dir, knock, 0.18);
                });
            }
            // 끝에서 터짐
            RuneKit.later(burst, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel lv = sp.level();
                Vec3 g = VfxKit.ground(lv, end);
                WaterArt.boom(lv, V.up(g, 0.5), 1.4, null);
                WaterArt.splash(lv, g, 3.0, 0.6, null);
                WaterArt.shock(lv, V.up(g, 0.03), splashR * 2.2, 1, null);
                WaterArt.wet(lv, g, splashR * 1.6, null);
                WaterArt.drops(lv, V.up(g, 1.0), 16, 2.0, 0.36, 18);
                WaterArt.mist(lv, g, 2.8);
                SkillFx.play(lv, "entity.generic.splash", g, 0.8, 1.2);
                for (LivingEntity e : Kit.around(sp, end, splashR, 3)) {
                    hit(sp, life, e, P, crush, r.stat(), x -> {
                        soak(sp.level(), x, 1.1);
                        if (!PairKit.boss(x)) RuneKit.knock(x, V.sub(x.position(), g), knock * 0.7, 0.25);
                    });
                }
            });
        });
        return true;
    }

    /**
     * 쓴 사람 1인칭의 물대포: 화면 아래 가운데 (눈앞 1.3칸) 에서 조준한 곳 to 로 물 구슬이 틱마다 하나씩 (ticks 개) 날아감 — 멀어질수록 작게 보여 눈에서 뻗는 줄기처럼
     */
    private static void stream1p(ServerPlayer sp, String life, Vec3 to, int ticks) {
        // 2026-12-03 CI 47048098101 1인칭: 틱마다 구슬 하나 (1.6칸 간격) 는 줄기가 아니라 따로 나는 구슬로 보였음 → 틱마다 셋을 줄기 위 0.53칸 간격으로 (1.6칸/틱 ÷ 3)
        // 놓아 이어진 물줄기로, 눈 가까운 첫 구슬이 화면 아래를 크게 덮지 않게 눈앞 1.6칸 · 작게 (멀수록 커짐)
        final int per = 3;
        for (int t = 0; t < ticks; t++) {
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                Vec3 view = sp.getViewVector(1F);
                Vec3 from = V.add(V.add(sp.getEyePosition(), view, 1.6), screenUp(view), -0.34);
                Vec3 dv = V.sub(to, from);
                double len = Math.max(0.5, V.len(dv));
                Vec3 u = V.scale(dv, 1 / len);
                for (int i = 0; i < per; i++) {
                    double s = i * 1.6 / per;
                    if (s >= len) break;
                    Vec3 p = V.add(from, u, s);
                    int fly = Math.max(1, (int) Math.round((len - s) / 1.6));
                    Vfx.Fx fx = Vfx.at(d, p, fly + 4, WaterArt.onlyFor(sp));
                    Vfx.Sprite o = WaterArt.orb(fx, p, 0.24 + 0.5 * (s / len));
                    fx.on(1, () -> o.to(to, 0.95, fly));
                    o.fade(fly, 2);
                }
            });
        }
    }

    // ------------------------------------------------------------ 타이달 웨이브 (영웅)

    /** 파도 판이 쓴 사람 1인칭에서 빠지는 거리 (눈에서 이만큼 안의 판은 화면을 덮음) */
    private static final double WAVE_FP_NEAR = 6.0;

    /**
     * 타이달 웨이브: 파도 자리 = 쓴 사람 앞 (조준한 곳을 가운데로 · 앞쪽 끝은 2칸 밖) 폭 span 칸 × 길이 sweep 칸. 0 ~ first 틱 왼쪽 끝에서 파도가 솟음 (옆모습 판 셋 — 앞뒤
     * 깊이마다 · 앞모습 물벽 판 하나, 땅에 물이 모여 튐) → first ~ 끝 틱 오른쪽으로 휩쓸며 (물마루가 말려 넘어오는 칸 되풀이) gap 틱마다 덮침 (물마루 줄을 따라 물보라
     * 왕관 · 물결 고리 · 파도 자리 안의 적 위력 × mult · 오른쪽으로 밀어냄) → 끝 틱에 오른쪽 끝에서 부서짐 (부서지는 칸 · 큰 물보라 · 젖은 땅 · 위력 × crush)
     */
    static boolean tidalSweep(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        double range = k.num("range");
        double height = k.num("height");
        double span = k.num("span");
        double sweep = k.num("sweep");
        double knock = k.num("knock");
        int first = (int) k.num("first");
        int gap = (int) k.num("gap");
        int hits = (int) k.num("hits");
        int end = first + hits * gap;
        Vec3 f = front(sp);
        Vec3 right = V.rightOf(f);
        Vec3 c0 = sp.position();
        Vec3 aim = RuneKit.groundAim(sp, range);
        double dist = V.dot(V.sub(aim, c0), f);
        double near = Math.max(2.0, dist - span / 2);
        Vec3 center = VfxKit.ground(level, V.add(c0, f, near + span / 2));
        Vec3 start = V.add(center, right, -sweep / 2);
        Vec3 stop = V.add(center, right, sweep / 2);
        int sweepTicks = Math.max(1, end - first);
        Vec3 vel = V.scale(right, sweep / (sweepTicks / 20.0));
        Vec3 face = V.scale(f, -1);
        Vec3 eye = sp.getEyePosition();
        // 깊이 판 셋 (앞 · 가운데 · 뒤) — 쓴 사람 눈에서 가까운 판은 그 사람 1인칭에서 뺌
        double[] depth = {-span * 0.34, 0, span * 0.34};
        double[] tall = {0.92, 1.0, 0.9};
        Predicate<ServerPlayer> hide = WaterArt.hideFor(sp);
        double sH = height / 0.78;
        double wallSx = span / (sH * 1.6); // 물벽 판의 가로 (그림 512 × 320 — 높이 × 1.6) 를 파도 폭에 맞춤
        double crestAhead = sH * 1.6 * 0.1; // 옆모습 그림의 물마루 (x 0.2) 가 그림 가운데보다 앞
        for (int i = 0; i < depth.length; i++) {
            Vec3 gl = VfxKit.ground(level, V.add(start, f, depth[i]));
            Predicate<ServerPlayer> who = V.len(V.sub(V.up(gl, height * 0.5), eye)) < WAVE_FP_NEAR ? hide : null;
            double h = height * tall[i];
            // 솟음 (0 ~ first: 0 ~ 2 칸)
            WaterArt.wave(level, "wave", gl, face, h, 1, 0, 3, Math.max(1, first / 3), false, first, null, 0.95, who);
            // 휩쓺 (3 ~ 5 칸 되풀이 · 오른쪽으로)
            RuneKit.later(first, () -> {
                if (RuneKit.sameLife(sp, life)) WaterArt.wave(sp.level(), "wave", gl, face, h, 1, 3, 3, 2, true, sweepTicks, vel, 0.95, who);
            });
            // 부서짐 (6 ~ 7 칸 · 조금 밀려남)
            Vec3 gs = VfxKit.ground(level, V.add(stop, f, depth[i]));
            RuneKit.later(end, () -> {
                if (RuneKit.sameLife(sp, life)) WaterArt.wave(sp.level(), "wave", gs, face, h, 1, 6, 2, 6, false, 12, V.scale(right, 2.0), 0.95, who);
            });
        }
        // 앞모습 물벽 (물마루 자리 · 오른쪽을 봄 — 옆에서 보는 사람 · 3인칭 영상 카메라에 부피)
        Vec3 gw = VfxKit.ground(level, V.add(start, right, crestAhead));
        WaterArt.wave(level, "wall", gw, right, height, wallSx, 0, 3, Math.max(1, first / 3), false, first, null, 0.85, null);
        RuneKit.later(first, () -> {
            if (RuneKit.sameLife(sp, life)) WaterArt.wave(sp.level(), "wall", gw, right, height, wallSx, 3, 3, 2, true, sweepTicks, vel, 0.85, null);
        });
        RuneKit.later(end, () -> {
            if (RuneKit.sameLife(sp, life))
                WaterArt.wave(sp.level(), "wall", VfxKit.ground(sp.level(), V.add(stop, right, crestAhead)), right, height, wallSx, 6, 2, 6, false, 12, null, 0.85,
                        null);
        });
        // 솟을 때: 왼쪽 끝 땅에 물이 모여 튐 · 젖은 땅
        WaterArt.pool(level, start, span * 0.3, end, 0.7);
        SkillFx.play(level, "block.water.ambient", start, 0.7, 1.0);
        SkillFx.play(level, "item.trident.riptide_2", start, 0.6, 0.9);
        for (int t = 2; t < first; t += 3) {
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                Vec3 p = V.add(start, f, (Kit.rand() - 0.5) * span);
                d.sendParticles(ParticleTypes.SPLASH, p.x, p.y + 0.4, p.z, 10, 0.5, 0.3, 0.5, 0.2);
                d.sendParticles(ParticleTypes.BUBBLE_POP, p.x, p.y + 0.6, p.z, 3, 0.4, 0.3, 0.4, 0.03);
            });
        }
        RuneKit.later(first - 4, () -> {
            if (RuneKit.sameLife(sp, life)) SkillFx.play(sp.level(), "item.trident.riptide_3", start, 0.55, 1.2);
        });
        // 휩쓴 자리: 4틱마다 물마루 줄을 따라 젖은 땅 · 물방울
        for (int t = first + 2; t < end; t += 4) {
            final int tt = t;
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                Vec3 crest = V.add(start, right, sweep * (tt - first) / (double) sweepTicks + crestAhead * 0.5);
                WaterArt.pool(d, VfxKit.ground(d, V.add(crest, f, (Kit.rand() - 0.5) * span * 0.6)), 1.6, 16, 0.6);
                WaterArt.drops(d, V.up(crest, height * 0.6), 5, 1.4, 0.3, 12);
            });
        }
        // 덮침 (first + i × gap — 마지막은 부서짐)
        double mult = k.num("mult");
        double crush = k.num("crush");
        for (int i = 0; i <= hits; i++) {
            final boolean last = i == hits;
            final double s = i / (double) hits;
            RuneKit.later(first + i * gap, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                Vec3 crest = V.add(start, right, sweep * s + crestAhead);
                for (int j = 0; j < 5; j++) {
                    Vec3 p = VfxKit.ground(d, V.add(crest, f, (j / 4.0 - 0.5) * span * 0.85));
                    Predicate<ServerPlayer> who = V.len(V.sub(V.up(p, 1.2), eye)) < 4.5 ? hide : null;
                    WaterArt.splash(d, p, last ? 3.4 : 2.4, last ? 0.6 : 0.45, who);
                }
                WaterArt.shock(d, V.up(VfxKit.ground(d, crest), 0.03), span * 0.9, 1, hide);
                WaterArt.mist(d, VfxKit.ground(d, crest), last ? 4.0 : 2.8);
                SkillFx.play(d, "entity.player.splash.high_speed", crest, last ? 0.5 : 0.65, 1.4);
                SkillFx.play(d, "entity.generic.splash", crest, 0.6, 1.2);
                if (last) {
                    Vec3 gc = VfxKit.ground(d, stop);
                    WaterArt.boom(d, V.up(gc, 0.6), 2.2, hide);
                    WaterArt.drops(d, V.up(gc, 1.5), 26, 3.0, 0.42, 22);
                    for (int j = 0; j < 3; j++) WaterArt.pool(d, VfxKit.ground(d, V.add(gc, f, (j - 1) * span * 0.33)), 2.4, 30, 0.7);
                    SkillFx.play(d, "item.trident.riptide_3", gc, 0.7, 1.2);
                }
                for (LivingEntity e : zone(sp, center, f, right, span, sweep)) {
                    hit(sp, life, e, P, last ? crush : mult, r.stat(), x -> {
                        if (RuneKit.fxQuota("tidalSweep", 8)) soak(sp.level(), x, last ? 1.3 : 1.0);
                        if (!PairKit.boss(x)) RuneKit.knock(x, right, knock, last ? 0.35 : 0.2);
                    });
                }
            });
        }
        return true;
    }

    /** 파도 자리 안의 적 (가운데 c · 앞 f 로 폭 span · 오른쪽 right 로 길이 sweep + 양 끝 1칸) */
    private static java.util.List<LivingEntity> zone(ServerPlayer sp, Vec3 c, Vec3 f, Vec3 right, double span, double sweep) {
        java.util.List<LivingEntity> out = new java.util.ArrayList<>();
        double reach = Math.hypot(sweep / 2 + 1, span / 2) + 1;
        for (LivingEntity e : Kit.around(sp, c, reach, 4)) {
            double pad = Kit.bodyPad(e);
            Vec3 rel = V.sub(e.position(), c);
            if (Math.abs(V.dot(rel, right)) > sweep / 2 + 1 + pad || Math.abs(V.dot(rel, f)) > span / 2 + pad) continue;
            out.add(e);
        }
        return out;
    }
}
