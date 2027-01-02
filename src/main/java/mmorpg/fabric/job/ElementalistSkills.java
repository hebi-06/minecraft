package mmorpg.fabric.job;

import java.util.List;
import mmorpg.core.Jobs;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.rune.IceFx;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneMob;
import mmorpg.fabric.rune.RuneProps;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.Status;
import mmorpg.fabric.skill.V;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 2027-01-02 정령술사 각성 엘리멘탈리스트 (사용자 "1차랑 각성은 정령을 소환해 공격하는 컨셉임" · 2판 "정령 등급을 하위 정령, 중위 정령, 고위 정령, 최고위 정령으로 해서 궁은 화염 최고위 정령이
 * 공격하는걸로"): 1차와 같은 소환이지만 모두 고위 정령 — 트라이테일 블레이즈 (세 꼬리 불여우가 여우불 아홉) · 썬더버드 윙 (썬더버드가 나를 낚아채 날며 벼락) · 레비아탄 타이드 (레비아탄이 똬리로 조이고
 * 해일로 덮침) · 글레이셜 스탬피드 (큰뿔사슴 떼가 세 번 휩씀) · 나인테일 인페르노 (화염의 최고위 정령 구미호). 끝난 정령은 하위 정령으로 작아져 곁에 셋까지 남고, 셋이 모인 채 쓰면 공명
 * ({@link SpiritLine#resonate}).
 */
final class ElementalistSkills {
    private ElementalistSkills() {}

    static void register() {
        JobSystem.register("elementalist_tritail", ElementalistSkills::tritail);
        JobSystem.register("elementalist_wing", ElementalistSkills::wing);
        JobSystem.register("elementalist_tide", ElementalistSkills::tide);
        JobSystem.register("elementalist_stampede", ElementalistSkills::stampede);
        JobSystem.register("elementalist_ult", ElementalistSkills::ult);
    }

    /** 공명: 정령 셋이 모여 있으면 겨눈 적 (없으면 가까운 적) 에게 */
    private static void resonate(ServerPlayer sp, Jobs.Job j, LivingEntity t) {
        SpiritLine.resonate(sp, j, JobSystem.power(sp, j), t != null ? t : Kit.pickTarget(sp, 14, 20));
    }

    // ------------------------------------------------------------ 트라이테일 블레이즈 (불)

    /**
     * 트라이테일 블레이즈: 오른쪽 앞에 고위 화염 정령 세 꼬리 불여우가 나타나 꼬리를 휘둘러 flareAt 틱에 꼬리마다 여우불 셋이 겨눈 적 (range 칸) 에게 쏟아짐 (flare × flares — 숫자 아홉 줄) →
     * 뛰어올라 pounceAt 틱에 덮쳐 물어뜯음 (pounce). 그 사이 쓰러지면 둘레의 적에게
     */
    static boolean tritail(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        LivingEntity t = Kit.pickTarget(sp, k.num("range", 16), 12);
        if (t == null) return SpiritistSkills.noTarget(sp, k);
        resonate(sp, j, t);
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Jobs.Job fj = SpiritFx.tint(j, SpiritFx.FIRE);
        int flareAt = Math.max(9, (int) k.num("flareAt", 12));
        int flares = Math.max(1, (int) k.num("flares", 9));
        int pounceAt = Math.max(flareAt + 12, (int) k.num("pounceAt", 30));
        double scale = 2.4;
        Vec3 f = Kit.facingOf(sp);
        Vec3 r = V.rightOf(f);
        // 1인칭 화면의 오른쪽 앞 (거리 약 6칸 — 부채처럼 편 꼬리까지 들어옴, 눈앞을 덮지 않게)
        Vec3 at = SpiritFx.ground(level, V.add(V.add(sp.position(), r, 4.1), f, 4.3));
        RuneMob m = SpiritLine.call(sp, "spirit_fox3", SpiritFx.FIRE, at, V.sub(t.position(), at), scale, pounceAt + 40);
        SpiritFx.appear(level, SpiritFx.FIRE, at, 3.0);
        PhantomFx.pillar(level, PhantomFx.DRAGONL, at, 6.5, 1);
        SkillFx.play(level, "entity.fox.screech", at, 0.7, 1.0);
        SkillFx.play(level, "entity.blaze.ambient", at, 0.8, 0.8);
        Vec3[] last = {t.position()};
        if (m != null) RuneKit.later(2, () -> m.anim("whip"));
        // 세 꼬리 끝에서 하나씩 세 번 — flareAt 틱부터 꽂힘
        int fly = 5;
        for (int i = 0; i < flares; i++) {
            int ii = i;
            RuneKit.later(Math.max(1, flareAt - fly + i / 3), () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                if (!t.isRemoved()) last[0] = t.position();
                Vec3 to = t.isRemoved() ? V.up(last[0], 1.0) : Kit.bodyPoint(t);
                Vec3 base = m != null && m.alive() ? m.pos() : at;
                Vec3 d = V.flat(V.sub(to, base));
                Vec3 u = V.len(d) < 1e-3 ? f : V.unit(d);
                Vec3 side = V.rightOf(u);
                int tail = ii % 3 - 1; // 왼 · 가운데 · 오른 꼬리 (휘두르는 동안 머리 높이로 솟음 — 뿌리에서 1.7칸 × 크기)
                Vec3 from = V.up(V.add(V.add(base, side, tail * 0.5 * scale), u, -0.3 * scale), (1.75 - Math.abs(tail) * 0.25) * scale);
                PhantomFx.flash(level, PhantomFx.DRAGONL, from, 1.5);
                SpiritFx.shot(level, SpiritFx.FIRE, from, V.add(to, new Vec3(Kit.rand() - 0.5, Kit.rand() - 0.3, Kit.rand() - 0.5), 0.6), fly, 0.68);
                if (ii % 3 == 0) {
                    SkillFx.play(level, "entity.blaze.shoot", from, 1.0 + ii * 0.06, 0.9);
                    SkillFx.play(level, "item.firecharge.use", from, 1.3, 0.5);
                }
            });
        }
        JobKit.strikeSplit(sp, t, fj, P, k.num("flare", 0.6) * flares, flares, 1, true, false, life, flareAt, x -> {
            SpiritFx.hit(sp, t, fj, SpiritFx.FIRE, 1.4);
            for (int q = 0; q < 3; q++) {
                RuneKit.later(q * 2, () -> PhantomFx.boomSmall(level, PhantomFx.DRAGONL, V.add(Kit.bodyPoint(t), new Vec3(Kit.rand() - 0.5, Kit.rand() - 0.5, Kit.rand() - 0.5), 0.9),
                        1.6 + Kit.bodyPad(t)));
            }
        });
        // 덮침: 높이 뛰어올라 (bite 는 3틱 뒤 닿음) 적의 몸으로
        int leapAt = pounceAt - 9;
        LivingEntity[] prey = {t};
        RuneKit.later(leapAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            if (!t.isRemoved()) last[0] = t.position();
            prey[0] = SpiritFx.heir(sp, t, last[0], 6);
            LivingEntity e = prey[0];
            if (m != null && m.alive()) {
                m.hold("run");
                Vec3 from = m.pos();
                m.moveTo(() -> {
                    if (e != null && !e.isRemoved()) last[0] = e.position();
                    Vec3 d = V.sub(from, last[0]);
                    Vec3 u = Math.hypot(d.x, d.z) < 0.3 ? V.scale(f, -1) : V.unit(V.flat(d));
                    // 바로 앞의 적이면 적 너머 쪽에 내려앉음 (커다란 몸이 내 눈앞을 덮지 않게)
                    if (V.hdist(last[0], sp.position()) < 5) u = V.unit(V.add(u, f, 0.9));
                    return SpiritFx.ground(level, V.add(last[0], u, 2.8 + (e == null ? 0 : Kit.bodyPad(e))));
                }, 8, 2.6, RuneMob.LINEAR, false);
                m.face(V.sub(last[0], from));
                for (int q = 1; q < 8; q += 2) {
                    RuneKit.later(q, () -> {
                        if (m.alive()) SpiritFx.trail(level, SpiritFx.FIRE, m.pos(), 2.2);
                    });
                }
                RuneKit.later(6, () -> m.anim("bite"));
            }
            SkillFx.play(level, "entity.fox.screech", last[0], 0.6, 0.9);
            if (e == null) return;
            JobKit.strike(sp, e, fj, P, k.num("pounce", 1.6), true, false, life, pounceAt - leapAt, x -> {
                SpiritFx.hit(sp, e, fj, SpiritFx.FIRE, 1.5);
                PhantomFx.smash(level, PhantomFx.DRAGONL, e.position(), 2.4, null);
                SkillFx.play(level, "entity.fox.bite", e.position(), 0.6, 1.4);
                SkillFx.play(level, "entity.generic.explode", e.position(), 1.4, 0.5);
            });
        });
        RuneKit.later(pounceAt + 6, () -> SpiritLine.stay(sp, SpiritFx.FIRE, "spirit_fox3", m, life));
        return true;
    }

    // ------------------------------------------------------------ 썬더버드 윙 (번개)

    /**
     * 썬더버드 윙: 등 뒤 하늘에서 거대한 썬더버드가 내려와 grabAt 틱에 나를 낚아채고 flyTicks 틱 동안 앞으로 dist 칸 (벽 앞까지) 날아감 (liftHeight 칸 떠오르는 포물선) — 지나간 길
     * (폭 width 칸) 의 적마다 벼락 (strike). 묶였거나 타고 있으면 쓰지 않음
     */
    static boolean wing(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        if (Status.isRooted(sp) || Kit.ridingAny(sp)) {
            Notify.notify(sp, "§c" + k.name() + " §7— 지금은 움직일 수 없습니다", 30);
            return false;
        }
        resonate(sp, j, null);
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Jobs.Job tj = SpiritFx.tint(j, SpiritFx.THUNDER);
        int grabAt = Math.max(2, (int) k.num("grabAt", 4));
        int fly = Math.max(4, (int) k.num("flyTicks", 10));
        double width = k.num("width", 4);
        Vec3 f = Kit.facingOf(sp);
        Vec3 r = V.rightOf(f);
        Vec3 start = sp.position();
        double dist = Math.max(1.0, RuneKit.dashDistance(sp, f, k.num("dist", 12), 0.3, 1.5));
        double scale = 2.5;
        RpgCombat.setSteadfast(sp, grabAt + fly + 2);
        Vec3 from = V.up(V.add(V.add(start, f, -4.5), r, 1.0), 4.2);
        RuneMob m = SpiritLine.call(sp, "spirit_thunderbird", SpiritFx.THUNDER, from, f, scale, grabAt + fly + 50);
        PhantomFx.burst(level, PhantomFx.VOLT, V.up(from, 1.0), 1.8, null);
        SkillFx.play(level, "entity.phantom.swoop", start, 1.1, 1.0);
        SkillFx.play(level, "item.trident.thunder", start, 1.6, 0.45);
        // 새의 발톱이 어깨 위 · 조금 앞 (1인칭에서 머리 · 날갯짓이 화면 위에 보임)
        java.util.function.Supplier<Vec3> over = () -> {
            Vec3 p = JobMove.predict(sp, 3);
            return V.up(V.add(p == null ? sp.position() : p, f, 1.35), 2.0);
        };
        if (m != null) {
            m.hold("glide");
            m.moveTo(over, grabAt, 0, RuneMob.OUT, false);
            RuneKit.later(grabAt, () -> {
                if (!m.alive()) return;
                m.hold("fly");
                m.follow(over, () -> f, 1.0, fly + 1);
            });
        }
        JobMove.run(sp, JobMove.hop(grabAt, grabAt + fly, JobMove.landAhead(sp, dist, start.y), JobMove.hopPeak(sp, start, V.add(start, f, dist),
                k.num("liftHeight", 1.6))));
        // 낚아챔: 발밑 번개 고리 · 날갯짓
        RuneKit.later(grabAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            RuneArt.volt(level, V.up(SpiritFx.ground(level, sp.position()), 0.1), 2.6, 0.45, Opt.empty());
            PhantomFx.dust(level, PhantomFx.VOLT, SpiritFx.ground(level, sp.position()), 2.0);
            SkillFx.play(level, "entity.ender_dragon.flap", sp.position(), 1.5, 0.8);
            SkillFx.play(level, "entity.parrot.fly", sp.position(), 0.6, 1.0);
        });
        // 나는 동안 지나는 자리 양옆에 벼락 기둥이 나란히 (2틱마다 둘씩 — 1인칭 눈앞은 비움)
        for (int q = 0; q < fly; q += 2) {
            int qq = q;
            RuneKit.later(grabAt + 1 + q, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                double s = Math.min(dist + 4.5, dist * (qq + 1.0) / fly + 6.5); // 날아가는 앞쪽에 먼저 떨어짐 (1인칭에서 벼락 사이를 지나가게)
                for (int side = -1; side <= 1; side += 2) {
                Vec3 g = SpiritFx.ground(level, V.add(V.add(start, f, s), r, side * (width * 0.5 + 0.35 + Kit.rand() * 0.5)));
                // 내 1인칭에는 눈앞을 덮어도 거두지 않는 그림으로 따로 (보통 거름은 벼락의 높이로 재어 5.6칸 안이면 거둠 — 지나치는 벼락이 한 틱 만에 사라졌음)
                RuneArt.thunder(level, g, 9.5, 0.38, Opt.of("view", 1.0, "owner", (double) sp.getId()));
                RuneArt.thunder(level, g, 9.5, 0.38, Opt.of("view", 2.0, "owner", (double) sp.getId()));
                RuneArt.volt(level, V.up(g, 0.08), 1.4, 0.35, Opt.empty());
                RuneArt.crack(level, g, 2.0, null);
                if (side > 0 && qq % 4 == 0) SkillFx.play(level, "entity.lightning_bolt.impact", g, 1.3, 0.6);
                }
            });
        }
        java.util.Set<java.util.UUID> struck = new java.util.HashSet<>();
        for (Kit.LineHit h : Kit.lineHits(sp, V.up(start, 1.1), f, dist + 0.8, width / 2)) {
            LivingEntity e = h.e();
            struck.add(e.getUUID());
            int at = grabAt + 1 + (int) Math.round(Math.max(0, h.t()) / dist * fly);
            RuneKit.later(at, () -> {
                if (RuneKit.sameLife(sp, life) && !e.isRemoved() && e.isAlive()) RuneArt.thunder(level, SpiritFx.ground(level, e.position()), 9.5 + Kit.bodyPad(e), 0.4, Opt.empty());
            });
            JobKit.strike(sp, e, tj, P, k.num("strike", 4.2), true, false, life, at, x -> SpiritFx.hit(sp, e, tj, SpiritFx.THUNDER, 1.4));
        }
        // 내려앉은 자리: 번개 고리 · 벼락 여섯 — 아직 맞지 않은 적만
        RuneKit.later(grabAt + fly, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 c = SpiritFx.ground(level, sp.position());
            double lr = k.num("landRadius", 4);
            SpiritFx.boom(level, SpiritFx.THUNDER, V.add(c, f, 1.6), lr * 0.8);
            for (int i = 0; i < 6; i++) RuneArt.thunder(level, SpiritFx.around(level, c, lr * 0.9, i * 60 + 30), 9, 0.42, Opt.empty());
            RuneArt.volt(level, V.up(c, 0.1), lr, 0.5, Opt.empty());
            SkillFx.play(level, "entity.lightning_bolt.thunder", c, 1.4, 0.8);
            for (LivingEntity e : Kit.around(sp, c, lr, 3.5)) {
                if (!struck.add(e.getUUID())) continue;
                JobKit.strike(sp, e, tj, P, k.num("strike", 4.2), true, false, life, 0, x -> SpiritFx.hit(sp, e, tj, SpiritFx.THUNDER, 1.4));
            }
        });
        // 놓아 주고 솟구쳐 한 바퀴 돌아 곁으로
        RuneKit.later(grabAt + fly + 2, () -> {
            if (m == null || !m.alive()) return;
            m.moveTo(V.up(V.add(V.add(sp.position(), f, 4.5), r, 2.0), 4.0), 8, 0, RuneMob.OUT, true);
            SkillFx.play(level, "entity.phantom.flap", m.pos(), 0.9, 0.8);
        });
        RuneKit.later(grabAt + fly + 10, () -> SpiritLine.stay(sp, SpiritFx.THUNDER, "spirit_thunderbird", m, life));
        return true;
    }

    // ------------------------------------------------------------ 레비아탄 타이드 (물)

    /**
     * 레비아탄 타이드: 조준한 곳 (range 칸) 둘레 radius 칸에 큰 소용돌이 · 레비아탄이 솟아 똬리로 돌며 조임 (first 틱부터 gap 틱마다 tug × tugs — 가운데로 끌어모음) → 물속으로
     * 들었다가 몸을 높이 세워 slamAt 틱에 내리덮침 (slam · stun 틱 기절)
     */
    static boolean tide(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Jobs.Job wj = SpiritFx.tint(j, SpiritFx.WATER);
        Vec3 c = SpiritistSkills.groundAim(sp, k.num("range", 14));
        resonate(sp, j, null);
        double R = k.num("radius", 5);
        int first = Math.max(3, (int) k.num("first", 8));
        int gap = Math.max(4, (int) k.num("gap", 10));
        int tugs = Math.max(1, (int) k.num("tugs", 3));
        int slamAt = Math.max(first + gap * (tugs - 1) + 8, (int) k.num("slamAt", 40));
        int lastTug = first + gap * (tugs - 1);
        Vec3 f = Kit.facingOf(sp);
        WaterArt.vortex(level, c, R, slamAt - 2, 260, 0.95);
        WaterArt.splash(level, c, 3.0, 0.55, null);
        SkillFx.play(level, "item.trident.riptide_1", c, 0.8, 1.0);
        SkillFx.play(level, "block.bubble_column.whirlpool_inside", c, 0.9, 1.4);
        // 고리 가운데 반지름 ≈ 크기 · 바깥 ≈ 크기 × 1.31칸 (3 이면 3.9칸) — 가까운 곳에 쓰면 내 몸 · 1인칭 눈을 지나지 않게 작게
        double coil = Math.max(1.05, Math.min(3.0, (V.hdist(c, sp.position()) - 1.0) / 1.31));
        RuneMob m = SpiritLine.call(sp, "spirit_leviathan", SpiritFx.WATER, V.up(c, -1.6), f, coil, slamAt + 60);
        if (m != null) {
            m.hold("coil");
            m.moveTo(V.up(c, 0.25), 6, 0, RuneMob.OUT, false);
        }
        RuneKit.later(4, () -> {
            if (RuneKit.sameLife(sp, life)) SkillFx.play(level, "entity.hostile.splash", c, 0.8, 1.0);
        });
        for (int i = 0; i < tugs; i++) {
            int n = i;
            RuneKit.later(first + gap * i, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                // 조일 때마다 똬리가 좁아졌다가 (3틱) 조금 풀림 · 물보라가 안에서 솟음
                if (m != null && m.alive()) {
                    double s0 = coil * (1 - 0.06 * n);
                    for (int q = 1; q <= 3; q++) {
                        double s = s0 * (1 - 0.05 * q);
                        RuneKit.later(q - 1, () -> m.size(s));
                    }
                    RuneKit.later(6, () -> m.size(s0 * 0.94));
                }
                WaterArt.shock(level, c, R * 2.1, 1, null);
                for (int i2 = 0; i2 < 3; i2++) WaterArt.splash(level, SpiritFx.around(level, c, R * 0.62, i2 * 120 + n * 40), 2.8, 0.5, null);
                WaterArt.geyser(level, SpiritFx.around(level, c, 1.0, n * 120 + 40), 3.0, 2, null);
                WaterArt.drops(level, V.up(c, 0.8), 10, 2.0, 0.34, 16);
                SkillFx.play(level, "item.trident.riptide_2", c, 1.1 + n * 0.12, 0.8);
                SkillFx.play(level, "entity.generic.splash", c, 0.8, 0.8);
                for (LivingEntity e : Kit.around(sp, c, R, 3)) {
                    JobKit.reel(sp, e, () -> c, 1.9, 6, 0.9, life);
                    JobKit.strike(sp, e, wj, P, k.num("tug", 1.4), true, false, life, 0, x -> SpiritFx.hit(sp, e, wj, SpiritFx.WATER, 0.8));
                }
            });
        }
        // 물속으로 들어갔다가 (lastTug + 2 ~) → 반대쪽에서 솟아 몸을 세움 (strike 는 튼 뒤 11틱에 머리가 땅에 닿음 · 머리는 뿌리 앞 3.83칸 × 크기)
        double big = 2.2;
        Vec3 dir = V.turnY(V.scale(f, -1), 24);
        Vec3 root = V.add(c, dir, -3.83 * big);
        int riseAt = slamAt - 11;
        JobKit.motionLater(sp, k.id() + ":slam", slamAt - 6, life);
        RuneKit.later(Math.min(riseAt - 1, lastTug + 1), () -> {
            if (m != null && m.alive()) m.moveTo(V.up(c, -3.2), Math.max(1, riseAt - lastTug - 1), 0, RuneMob.IN, false);
        });
        RuneKit.later(riseAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            if (m != null && m.alive()) {
                m.still();
                m.size(big);
                m.face(dir);
                m.place(V.up(root, -2.8));
                m.moveTo(V.up(root, 0.1), 6, 0, RuneMob.OUT, false);
                m.anim("strike");
            }
            WaterArt.geyser(level, c, 5.6, 2, null);
            for (int i = 0; i < 4; i++) WaterArt.geyser(level, SpiritFx.around(level, c, R * 0.7, i * 90 + 20), 3.4, 2, null);
            WaterArt.splash(level, c, 3.8, 0.5, null);
            SkillFx.play(level, "item.trident.riptide_3", c, 0.8, 1.0);
            SkillFx.play(level, "entity.elder_guardian.ambient", c, 1.3, 0.9);
        });
        RuneKit.later(slamAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            SpiritFx.boom(level, SpiritFx.WATER, c, R);
            for (int i = 0; i < 8; i++) WaterArt.splash(level, SpiritFx.around(level, c, R * 0.85, i * 45 + 15), 2.6, 0.5, null);
            // 해일: 여섯 쪽으로 밀려 나가는 물벽
            for (int i = 0; i < 6; i++) {
                Vec3 d = V.turnY(f, i * 60);
                WaterArt.wave(level, "wall", SpiritFx.ground(level, V.add(c, d, 1.4)), V.scale(d, -1), 2.3, 1.3, 3, 3, 2, true, 9, V.scale(d, (R - 1.0) / 0.45), 0.9, null);
            }
            SkillFx.play(level, "item.mace.smash_ground_heavy", c, 0.9, 0.8);
            for (LivingEntity e : Kit.around(sp, c, R, 3.5)) {
                JobKit.strike(sp, e, wj, P, k.num("slam", 8.4), true, false, life, 0, x -> {
                    SpiritFx.hit(sp, e, wj, SpiritFx.WATER, 1.7);
                    if (!JobKit.isBoss(e)) RuneKit.stun(e, (int) k.num("stun", 10), SpiritFx.core(SpiritFx.WATER), true);
                });
            }
        });
        RuneKit.later(slamAt + 8, () -> SpiritLine.stay(sp, SpiritFx.WATER, "spirit_leviathan", m, life));
        return true;
    }

    // ------------------------------------------------------------ 글레이셜 스탬피드 (얼음)

    /** 떼가 달리는 줄 (오른쪽 칸 — 가운데 1칸은 비움: 쓴 사람의 몸 · 1인칭 화면을 지나지 않게) */
    private static final double[][] LANES = {{-2.3, 1.2, 2.4}, {-1.25, -2.5, 2.1}, {-2.2, 1.15, -1.1}};

    /**
     * 글레이셜 스탬피드: 고위 얼음 정령 큰뿔사슴 떼가 등 뒤에서 나타나 앞 length 칸 (폭 width) 을 세 번 휩쓸고 지나감 (herd × herds — first 틱부터 gap 틱마다 · 둔화) → 거대한 우두머리가 내달려 hornAt
     * 틱에 뿔로 들이받아 얼림 (horn · freeze 틱 빙결)
     */
    static boolean stampede(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        resonate(sp, j, null);
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Jobs.Job ij = SpiritFx.tint(j, SpiritFx.ICE);
        int first = Math.max(5, (int) k.num("first", 8));
        int gap = Math.max(4, (int) k.num("gap", 10));
        int herds = Math.max(1, (int) k.num("herds", 3));
        int run = Math.max(4, (int) k.num("runTicks", 8));
        int hornAt = Math.max(first + gap * herds, (int) k.num("hornAt", 40));
        double width = k.num("width", 5);
        Vec3 o = sp.position();
        Vec3 f = Kit.facingOf(sp);
        Vec3 r = V.rightOf(f);
        double len = Math.max(5, Math.min(k.num("length", 16), Kit.rayDist(level, V.up(o, 1.1), f, k.num("length", 16)) - 0.4));
        double back = 3.5;
        double pace = (len + back) / (run + 2.0); // 칸/틱
        PhantomFx.dust(level, PhantomFx.FROST, SpiritFx.ground(level, V.add(o, f, -2.5)), 3.4);
        IceFx.snow(level, V.up(V.add(o, f, -2.5), 1.0), 30, 1.0, 0.8, 0.04);
        SkillFx.play(level, "entity.horse.angry", o, 0.7, 1.2);
        SkillFx.play(level, "block.powder_snow.break", o, 0.5, 1.4);
        for (int w = 0; w < herds; w++) {
            int ww = w;
            int startAt = Math.max(0, first + gap * w - 3);
            RuneKit.later(startAt, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                double[] lanes = LANES[ww % LANES.length];
                for (int i = 0; i < lanes.length; i++) {
                    double lane = lanes[i];
                    int lag = i == 1 ? 1 : 0;
                    Vec3 a = SpiritFx.ground(level, V.add(V.add(o, r, lane), f, -back));
                    RuneMob s = RuneMob.spawn("rpg:spirit_elk", level, a, f, run + 16, 1.35 + Kit.rand() * 0.3, true);
                    if (s == null) continue;
                    s.layer("rise", "summon");
                    s.hold("gallop");
                    s.moveTo(SpiritFx.ground(level, V.add(V.add(o, r, lane), f, len)), run + 2 + lag, 0, RuneMob.LINEAR, false);
                    for (int q = 2; q <= run + 2; q += 3) {
                        RuneKit.later(q, () -> {
                            if (s.alive()) SpiritFx.trail(level, SpiritFx.ICE, s.pos(), 1.6);
                        });
                    }
                    RuneKit.later(run + 3 + lag, () -> {
                        SpiritFx.vanish(level, SpiritFx.ICE, s.pos(), 1.6);
                        IceFx.shards(level, V.up(s.pos(), 1.0), 12, 0.5, 0.6, 0.15);
                        s.leave("vanish", 7);
                    });
                }
                // 지나간 길: 서리가 깔리고 양옆으로 얼음이 솟음
                for (double s = 2.0; s < len; s += 2.6) {
                    double ss = s;
                    int when = (int) Math.round((back + s) / pace);
                    RuneKit.later(when, () -> {
                        Vec3 g = SpiritFx.ground(level, V.add(o, f, ss));
                        PhantomFx.crackS(level, PhantomFx.FROST, V.add(g, r, (Kit.rand() - 0.5) * width * 0.6), 2.4);
                        int sd = ((int) Math.round(ss / 2.6) + ww) % 2 == 0 ? 1 : -1;
                        RuneProps.iceSpike(level, SpiritFx.ground(level, V.add(g, r, sd * (width * 0.5 + 0.3 + Kit.rand() * 0.5))), 0.9 + Kit.rand() * 0.8, 14, Kit.rand() * 360);
                        IceFx.snow(level, V.up(g, 0.6), 6, width * 0.35, 0.4, 0.06);
                    });
                }
                SkillFx.play(level, "entity.horse.gallop", sp.position(), 0.9 + ww * 0.08, 1.4);
                SkillFx.play(level, "entity.ravager.step", sp.position(), 1.1, 1.0);
                for (Kit.LineHit h : Kit.lineHits(sp, V.up(o, 1.1), f, len, width / 2)) {
                    LivingEntity e = h.e();
                    int at = (int) Math.round((back + Math.max(0, h.t())) / pace);
                    JobKit.strike(sp, e, ij, P, k.num("herd", 4), true, false, life, at, x -> {
                        SpiritFx.hit(sp, e, ij, SpiritFx.ICE, 1.15);
                        RuneKit.effect(e, "slowness", 30, 1);
                        JobFx.frost(e, SpiritFx.glow(SpiritFx.ICE), SpiritFx.core(SpiritFx.ICE), 20);
                    });
                }
            });
        }
        // 우두머리: 등 뒤 왼쪽에서 일어서 내달려 (가장 가까운 적 앞에서) 들이받음
        double scale = 2.6;
        int callAt = Math.max(0, hornAt - 16);
        RuneMob[] boss = {null};
        RuneKit.later(callAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 a = SpiritFx.ground(level, V.add(V.add(o, r, -2.0), f, -3.0));
            boss[0] = SpiritLine.call(sp, "spirit_elk", SpiritFx.ICE, a, f, scale, hornAt - callAt + 60);
            SpiritFx.appear(level, SpiritFx.ICE, a, 3.4);
            SkillFx.play(level, "entity.horse.angry", a, 0.55, 1.4);
        });
        RuneKit.later(hornAt - 8, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            List<Kit.LineHit> hits = Kit.lineHits(sp, V.up(o, 1.1), f, len, width / 2);
            double near = hits.isEmpty() ? len * 0.6 : Math.max(0, hits.get(0).t());
            RuneMob m = boss[0];
            if (m != null && m.alive()) {
                m.hold("gallop");
                // 뿔 끝 (뿌리 앞 1.8칸 × 크기) 이 적에 닿는 곳까지 — 왼쪽으로 비켜 달려 가운데로
                double stop = Math.max(0.5, near - 1.5 * scale);
                m.moveTo(SpiritFx.ground(level, V.add(V.add(o, r, near < 4 ? -1.7 : -0.6), f, stop)), 8, 0, RuneMob.IN, false);
                if (!hits.isEmpty()) RuneKit.later(3, () -> m.face(V.sub(hits.get(0).e().position(), m.pos())));
                RuneKit.later(4, () -> m.anim("gore"));
            }
            SkillFx.play(level, "entity.horse.gallop", sp.position(), 0.7, 1.5);
            for (Kit.LineHit h : hits) {
                LivingEntity e = h.e();
                int at = 8 + (int) Math.round(Math.max(0, h.t() - near) * 0.35);
                JobKit.strike(sp, e, ij, P, k.num("horn", 4.8), true, false, life, at, x -> {
                    SpiritFx.hit(sp, e, ij, SpiritFx.ICE, 1.7);
                    PhantomFx.boomSmall(level, PhantomFx.FROST, Kit.bodyPoint(e), 2.2 + Kit.bodyPad(e));
                    for (int i = 0; i < 5; i++) {
                        RuneProps.iceSpike(level, SpiritFx.around(level, e.position(), 1.0 + Kit.bodyPad(e), i * 72 + Kit.rand() * 30), 1.4 + Kit.rand() * 0.9, 16, Kit.rand() * 360);
                    }
                    SkillFx.play(level, "entity.goat.ram_impact", e.position(), 0.7, 1.3);
                    if (!JobKit.isBoss(e)) {
                        int frz = (int) k.num("freeze", 10);
                        RuneKit.stun(e, frz, SpiritFx.core(SpiritFx.ICE), false);
                        SpiritFx.freeze(e, frz + 4);
                    }
                });
            }
        });
        RuneKit.later(hornAt + 8, () -> SpiritLine.stay(sp, SpiritFx.ICE, "spirit_elk", boss[0], life));
        return true;
    }

    // ------------------------------------------------------------ 나인테일 인페르노 (화염의 최고위 정령)

    /**
     * 나인테일 인페르노: 조준한 곳 (range 칸) 의 하늘이 열리고 (불의 문 · 불기둥) 화염의 최고위 정령 구미호가 불덩이로 떨어져 landAt 틱에 내려앉음 (land — 둘레 landRadius 칸) → 울부짖으며 아홉
     * 꼬리를 펼쳐 first 틱부터 gap 틱마다 여우불 아홉이 하늘로 솟았다 비처럼 쏟아짐 (foxfire × volleys — 둘레 fireRadius 칸) → 하늘로 뛰어올라 몸을 말아 불덩이가 되어 crashAt 틱에 내리꽂힘
     * (crash — 둘레 radius 칸 · stun 틱 기절)
     */
    static boolean ult(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Jobs.Job fj = SpiritFx.tint(j, SpiritFx.FIRE);
        PhantomFx.Lib L = PhantomFx.DRAGONL;
        Vec3 c = SpiritistSkills.groundAim(sp, k.num("range", 14));
        resonate(sp, j, null);
        int landAt = Math.max(16, (int) k.num("landAt", 24));
        int first = Math.max(landAt + 10, (int) k.num("first", 40));
        int gap = Math.max(4, (int) k.num("gap", 10));
        int volleys = Math.max(1, (int) k.num("volleys", 5));
        int crashAt = Math.max(first + gap * (volleys - 1) + 10, (int) k.num("crashAt", 96));
        double R = k.num("radius", 8);
        double fr = k.num("fireRadius", 7);
        double scale = 3.0;
        Vec3 f = Kit.facingOf(sp);
        Vec3 r = V.rightOf(f);
        // 구미호는 오른쪽 너머에서 비스듬히 이쪽을 봄 (1인칭에 활짝 편 아홉 꼬리까지 들어옴). 바로 앞을 겨눠도 그림은 5.5칸 앞에서, 맞는 자리는 겨눈 곳
        Vec3 mid = V.hdist(c, sp.position()) >= 5.5 ? c : SpiritFx.ground(level, V.add(new Vec3(sp.getX(), c.y, sp.getZ()), f, 5.5));
        Vec3 dir = V.unit(V.add(V.scale(r, -0.5), f, -0.87));
        double far = Math.max(2.0, Math.min(5.2, Kit.rayDist(level, V.up(mid, 1.6), V.scale(dir, -1), 7.0) - 1.6));
        Vec3 g = SpiritFx.ground(level, V.add(mid, dir, -far));
        // 하늘의 문: 위에 누운 불 고리 둘 · 땅의 소환진 · 빨려 오르는 불티
        Vec3 sky = V.up(g, 13);
        PhantomFx.ringFacing(level, L, sky, 4.4, new Vec3(0, -1, 0), 8, landAt - 6, null, 0.95);
        RuneKit.later(3, () -> PhantomFx.ringFacing(level, L, V.up(sky, -1.4), 2.8, new Vec3(0, -1, 0), 6, landAt - 8, null, 0.9));
        PhantomFx.ring(level, L, g, 4.2, 8, landAt - 8);
        PhantomFx.ring(level, L, mid, k.num("landRadius", 7), 10, landAt - 10);
        for (int q = 2; q < landAt - 4; q += 3) {
            int qq = q;
            RuneKit.later(q, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                PhantomFx.flame(level, L, SpiritFx.around(level, g, 3.9, qq * 47), 2.4, 1);
                PhantomFx.flame(level, L, SpiritFx.around(level, g, 3.9, qq * 47 + 180), 2.4, 1);
                PhantomFx.embers(level, L, V.up(g, 0.5), 5, 3.4, 0.45, 20);
            });
        }
        SkillFx.play(level, "block.beacon.activate", g, 0.7, 1.4);
        SkillFx.play(level, "item.firecharge.use", g, 0.5, 1.2);
        SkillFx.play(level, "entity.fox.screech", sky, 0.5, 1.6);
        // 불덩이로 떨어짐 (클라이언트의 자리 보간 3틱 앞서)
        RuneMob[] fox = {null};
        int dropAt = Math.max(4, landAt - 12);
        RuneKit.later(dropAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            RuneMob m = RuneMob.spawn("rpg:spirit_ninetail", level, V.up(g, 14), dir, crashAt - dropAt + 60, scale, true);
            fox[0] = m;
            PhantomFx.pillar(level, L, g, 14, 1);
            SkillFx.play(level, "entity.blaze.shoot", g, 0.4, 1.6);
            if (m == null) return;
            m.hold("curl");
            m.moveTo(g, landAt - dropAt - 3, 0, RuneMob.IN, false);
        });
        for (int q = dropAt + 1; q < landAt; q += 2) {
            RuneKit.later(q, () -> {
                if (fox[0] != null && fox[0].alive()) SpiritFx.trail(level, SpiritFx.FIRE, V.up(fox[0].pos(), 1.0), 3.6);
            });
        }
        RuneKit.later(landAt - 1, () -> {
            if (fox[0] == null || !fox[0].alive()) return;
            fox[0].still();
            fox[0].anim("land");
        });
        RuneKit.later(landAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            double lr = k.num("landRadius", 7);
            SpiritFx.boom(level, SpiritFx.FIRE, g, 4.4);
            PhantomFx.shock(level, L, g, lr * 2.3, 1);
            PhantomFx.shock(level, L, mid, lr * 1.9, 1);
            PhantomFx.crackS(level, L, g, 7.5);
            for (int i = 0; i < 8; i++) {
                Vec3 p = SpiritFx.around(level, mid, lr * 0.8, i * 45 + 12);
                RuneKit.later(i % 2, () -> PhantomFx.flame(level, L, p, 3.4, 2));
            }
            SkillFx.play(level, "item.mace.smash_ground_heavy", g, 0.7, 1.3);
            SkillFx.play(level, "entity.generic.explode", g, 0.7, 1.2);
            for (LivingEntity e : Kit.around(sp, c, lr, 5)) {
                JobKit.strike(sp, e, fj, P, k.num("land", 12), true, false, life, 0, x -> {
                    SpiritFx.hit(sp, e, fj, SpiritFx.FIRE, 1.5);
                    if (JobKit.pushable(e)) RuneKit.knock(e, V.sub(e.position(), g), 0.25, 0.3);
                });
            }
        });
        // 울부짖음: 아홉 꼬리가 활짝 — 뒤로 커다란 불 고리
        RuneKit.later(landAt + 4, () -> {
            if (fox[0] == null || !fox[0].alive() || !RuneKit.sameLife(sp, life)) return;
            fox[0].anim("howl");
            Vec3 back = V.add(V.up(g, 1.15 * scale), dir, -0.55 * scale);
            PhantomFx.ringFacing(level, L, back, 1.75 * scale, dir, 7, first + gap * volleys - landAt - 8, null, 0.9);
            PhantomFx.ringFacing(level, L, V.add(V.up(g, 1.2 * scale), dir, 0.9 * scale), 2.2, dir, 5, 2, null, 0.9);
            SkillFx.play(level, "entity.ender_dragon.growl", g, 1.5, 1.0);
            SkillFx.play(level, "entity.fox.screech", g, 0.45, 1.8);
            SkillFx.play(level, "entity.warden.roar", g, 1.6, 0.9);
        });
        // 여우불 비: 꼬리 끝 아홉에서 하늘로 솟았다가 (4틱) 쏟아짐 (4틱) — 맞는 틱에 땅에 꽂힘
        JobKit.motionLater(sp, k.id() + ":breath", first - 4, life);
        for (int i = 0; i < volleys; i++) {
            int n = i;
            int at = first + gap * i;
            RuneKit.later(Math.max(0, at - 12), () -> {
                if (fox[0] != null && fox[0].alive()) fox[0].anim("volley");
            });
            RuneKit.later(Math.max(0, at - 8), () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                List<LivingEntity> prey = Kit.around(sp, c, fr, 5);
                for (int q = 0; q < 9; q++) {
                    double a = Math.toRadians(-80 + 20.0 * q);
                    Vec3 side = V.rightOf(dir);
                    Vec3 tip = V.add(V.up(g, (0.7 + Math.cos(a) * 1.45) * scale), side, Math.sin(a) * 1.5 * scale);
                    Vec3 to = q < prey.size() && q < 4 ? prey.get(q).position() : SpiritFx.around(level, mid, fr * (0.25 + 0.7 * Kit.rand()), (q * 40 + n * 23) % 360 + Kit.rand() * 20);
                    Vec3 apex = V.up(V.lerp(tip, to, 0.55), 7.5 + Kit.rand() * 1.5);
                    SpiritFx.shot(level, SpiritFx.FIRE, tip, apex, 4, 0.7);
                    RuneKit.later(4, () -> SpiritFx.shot(level, SpiritFx.FIRE, apex, V.up(to, 0.4), 4, 0.95));
                    int qq = q;
                    RuneKit.later(8, () -> {
                        if (qq % 2 == 0) PhantomFx.boomSmall(level, L, V.up(to, 0.6), 2.2);
                        PhantomFx.flame(level, L, SpiritFx.ground(level, to), 2.6, 1);
                    });
                }
                SkillFx.play(level, "entity.blaze.shoot", g, 0.7 + n * 0.06, 1.2);
                SkillFx.play(level, "item.firecharge.use", g, 0.9, 0.9);
            });
            RuneKit.later(at, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                SkillFx.play(level, "entity.generic.explode", c, 1.3 + n * 0.05, 0.8);
                PhantomFx.crackS(level, L, SpiritFx.around(level, mid, fr * 0.45, n * 72), 3.4);
                for (LivingEntity e : Kit.around(sp, c, fr, 5)) {
                    JobKit.strike(sp, e, fj, P, k.num("foxfire", 3.2), true, false, life, 0, x -> SpiritFx.hit(sp, e, fj, SpiritFx.FIRE, 1.2));
                }
            });
        }
        // 하늘로 뛰어올라 몸을 말고 불덩이로 내리꽂힘
        int leapAt = crashAt - 19;
        JobKit.motionLater(sp, k.id() + ":stomp", crashAt - 10, life);
        RuneKit.later(leapAt - 3, () -> {
            if (fox[0] != null && fox[0].alive()) fox[0].anim("pounce");
        });
        RuneKit.later(leapAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            PhantomFx.ring(level, L, mid, R, 8, 10);
            PhantomFx.burst(level, L, V.up(g, 1.5), 2.6, null);
            PhantomFx.dust(level, L, g, 4.0);
            SkillFx.play(level, "entity.fox.screech", g, 0.6, 1.5);
            SkillFx.play(level, "item.trident.riptide_3", g, 0.6, 1.2);
            if (fox[0] == null || !fox[0].alive()) return;
            fox[0].hold("curl");
            fox[0].moveTo(V.up(mid, 15), 8, 0, RuneMob.OUT, false);
        });
        for (int q = leapAt + 1; q < crashAt; q++) {
            RuneKit.later(q, () -> {
                if (fox[0] != null && fox[0].alive()) SpiritFx.trail(level, SpiritFx.FIRE, V.up(fox[0].pos(), 1.0), 4.4);
            });
        }
        RuneKit.later(crashAt - 10, () -> {
            if (fox[0] != null && fox[0].alive()) fox[0].moveTo(mid, 7, 0, RuneMob.IN, false);
            if (RuneKit.sameLife(sp, life)) SkillFx.play(level, "entity.blaze.shoot", mid, 0.35, 1.8);
        });
        RuneKit.later(crashAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            PhantomFx.boom(level, L, V.up(mid, 0.5), R * 0.85, null);
            PhantomFx.pillar(level, L, mid, 15, 2, null);
            PhantomFx.crackS(level, L, mid, R * 1.5);
            PhantomFx.shock(level, L, mid, R * 2.3, 1);
            RuneKit.later(3, () -> PhantomFx.shock(level, L, mid, R * 2.8, 1));
            for (int ring = 0; ring < 2; ring++) {
                int n = 6 + ring * 4;
                double rr = R * (0.45 + ring * 0.42);
                for (int i = 0; i < n; i++) {
                    Vec3 p = SpiritFx.around(level, mid, rr, i * 360.0 / n + ring * 15);
                    RuneKit.later(1 + ring * 3 + i % 2, () -> PhantomFx.flame(level, L, p, 4.2, 2));
                }
            }
            if (fox[0] != null && fox[0].alive()) {
                fox[0].still();
                fox[0].anim("land");
            }
            SkillFx.play(level, "item.mace.smash_ground_heavy", c, 0.5, 1.7);
            SkillFx.play(level, "entity.generic.explode", c, 0.5, 1.4);
            SkillFx.play(level, "entity.dragon_fireball.explode", c, 0.7, 1.2);
            for (LivingEntity e : Kit.around(sp, c, R, 5)) {
                JobKit.strike(sp, e, fj, P, k.num("crash", 28), true, true, life, 0, x -> {
                    SpiritFx.hit(sp, e, fj, SpiritFx.FIRE, 2.2);
                    if (!JobKit.isBoss(e)) RuneKit.stun(e, (int) k.num("stun", 10), SpiritFx.core(SpiritFx.FIRE), true);
                });
            }
        });
        RuneKit.later(crashAt + 14, () -> {
            if (fox[0] != null && fox[0].alive() && RuneKit.sameLife(sp, life)) fox[0].anim("howl");
        });
        RuneKit.later(crashAt + 30, () -> {
            RuneMob m = fox[0];
            if (m == null || !m.alive()) return;
            PhantomFx.pillar(level, L, m.pos(), 8, 1);
            PhantomFx.embers(level, L, V.up(m.pos(), 2.4), 20, 3.2, 0.5, 26);
            SkillFx.play(level, "block.beacon.deactivate", m.pos(), 1.2, 1.0);
            m.leave("vanish", 9);
        });
        return true;
    }
}
