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
 * 2027-01-02 마력 1차 정령술사 (사용자 "1차랑 각성은 정령을 소환해 공격하는 컨셉임" · 카드 "동물 정령 (불여우 · 물뱀 · 번개새 · 얼음사슴 · 바위곰)"): 스킬마다 다른 속성의 3D 정령
 * (tools/spirit_mobs.py) 이 나와 직접 싸움 — 폭스 플레어 (불여우가 달려들어 물고 공중제비를 돌며 여우불 셋) · 썬더 윙 (번개새가 낚아채 나를 태우고 날며 벼락) · 타이드 서펀트
 * (물뱀이 똬리로 조이고 내리덮침) · 프로스트 혼 (얼음사슴이 내달렸다 되돌아와 들이받음) · 가이아 베어 (땅에서 일어선 바위곰이 내리찍음). 끝난 정령은 작아져 곁에 남음
 * ({@link SpiritLine#stay}). 그림 · 소리 · 숫자는 그 정령의 속성 빛 ({@link SpiritFx#tint}).
 */
final class SpiritistSkills {
    private SpiritistSkills() {}

    static void register() {
        JobSystem.register("spiritist_fox", SpiritistSkills::fox);
        JobSystem.register("spiritist_wing", SpiritistSkills::wing);
        JobSystem.register("spiritist_tide", SpiritistSkills::tide);
        JobSystem.register("spiritist_horn", SpiritistSkills::horn);
        JobSystem.register("spiritist_ult", SpiritistSkills::ult);
    }

    /** 겨눈 적이 없음 (안내만 — 재사용 대기 없음) */
    static boolean noTarget(ServerPlayer sp, Jobs.Skill k) {
        Notify.notify(sp, "§c" + k.name() + " §7— 겨눈 적이 없습니다", 30);
        return false;
    }

    /** 조준한 곳의 땅 (겨눈 적이 있으면 그 발밑 — range 칸) */
    static Vec3 groundAim(ServerPlayer sp, double range) {
        LivingEntity t = Kit.pickTarget(sp, range, 10);
        if (t != null) return SpiritFx.ground(sp.level(), t.position());
        return RuneKit.groundAim(sp, range);
    }

    // ------------------------------------------------------------ 폭스 플레어 (불)

    /**
     * 폭스 플레어: 내 오른쪽 앞에 불여우가 튀어나와 겨눈 적 (range 칸) 에게 달려들어 biteAt 틱에 물고 (bite) → 뒤로 공중제비를 돌며 꼬리를 휘둘러 여우불 셋이 부챗살로 날아가
     * flareAt 틱에 한 점에 꽂힘 (flare × flares — 숫자 세 줄). 물린 적이 쓰러지면 여우불은 그 둘레의 적에게
     */
    static boolean fox(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        LivingEntity t = Kit.pickTarget(sp, k.num("range", 16), 12);
        if (t == null) return noTarget(sp, k);
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Jobs.Job fj = SpiritFx.tint(j, SpiritFx.FIRE);
        int biteAt = Math.max(5, (int) k.num("biteAt", 9));
        int flareAt = Math.max(biteAt + 10, (int) k.num("flareAt", 22));
        int flares = Math.max(1, (int) k.num("flares", 3));
        double scale = 1.5;
        Vec3 f = Kit.facingOf(sp);
        Vec3 r = V.rightOf(f);
        // 1인칭 화면의 오른쪽 가장자리에서 튀어나와 비스듬히 달려듦 (몸이 눈앞을 덮지 않게 넉넉히 떨어져서)
        Vec3 at = SpiritFx.ground(level, V.add(V.add(sp.position(), r, 2.5), f, 2.1));
        RuneMob m = SpiritLine.call(sp, "spirit_fox", SpiritFx.FIRE, at, V.sub(t.position(), at), scale, flareAt + 40);
        SpiritFx.appear(level, SpiritFx.FIRE, at, 1.6);
        SkillFx.play(level, "entity.fox.screech", at, 1.3, 0.55);
        Vec3[] last = {t.position()};
        // 몸통 (크기 1.5) 의 입이 적의 몸에 닿는 자리: 적 가운데에서 여우 쪽으로 2.0칸 (+ 몸 여유)
        java.util.function.Supplier<Vec3> front = () -> {
            if (!t.isRemoved()) last[0] = t.position();
            Vec3 d = V.sub(at, last[0]);
            Vec3 u = Math.hypot(d.x, d.z) < 0.3 ? V.scale(f, -1) : V.unit(V.flat(d));
            return SpiritFx.ground(level, V.add(last[0], u, 2.0 + Kit.bodyPad(t)));
        };
        if (m != null) {
            m.hold("run");
            RuneKit.later(2, () -> m.moveTo(front, biteAt - 4, 0.5, RuneMob.IN, false));
            for (int q = 3; q < biteAt; q += 2) {
                RuneKit.later(q, () -> {
                    if (m.alive()) SpiritFx.trail(level, SpiritFx.FIRE, m.pos(), 1.5);
                });
            }
            RuneKit.later(biteAt - 3, () -> {
                m.face(V.sub(last[0], m.pos()));
                m.anim("bite");
            });
        }
        RuneKit.later(biteAt, () -> {
            if (RuneKit.sameLife(sp, life)) SkillFx.play(level, "entity.fox.bite", last[0], 0.8, 1.2);
        });
        JobKit.strike(sp, t, fj, P, k.num("bite", 2.2), true, false, life, biteAt, x -> SpiritFx.hit(sp, t, fj, SpiritFx.FIRE, 1.15));
        // 뒤로 공중제비 (biteAt + 2 ~ + 6) — 떠 있는 동안 꼬리를 휘두르기 시작 (whip 은 5틱 뒤가 정점)
        int whipAt = flareAt - 9;
        int fireAt = flareAt - 4;
        if (m != null) {
            RuneKit.later(biteAt + 2, () -> {
                if (!m.alive()) return;
                Vec3 back = V.sub(m.pos(), last[0]);
                Vec3 u = Math.hypot(back.x, back.z) < 0.2 ? V.scale(f, -1) : V.unit(V.flat(back));
                Vec3 side = V.rightOf(u);
                m.face(V.scale(u, -1));
                m.moveTo(SpiritFx.ground(level, V.add(V.add(m.pos(), u, 2.2), side, -0.9)), 5, 1.7, RuneMob.LINEAR, false);
                SkillFx.play(level, "entity.player.attack.sweep", m.pos(), 1.5, 0.6);
            });
            RuneKit.later(whipAt, () -> m.anim("whip"));
        }
        RuneKit.later(fireAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            LivingEntity e = SpiritFx.heir(sp, t, last[0], 5);
            Vec3 to = e != null ? Kit.bodyPoint(e) : V.up(last[0], 1.0);
            Vec3 body = m != null && m.alive() ? V.up(m.pos(), 1.9) : V.up(at, 1.9);
            Vec3 d = V.flat(V.sub(to, body));
            Vec3 side = V.rightOf(V.len(d) < 1e-3 ? f : V.unit(d));
            int fly = flareAt - fireAt;
            for (int i = 0; i < flares; i++) {
                double o = i - (flares - 1) / 2.0;
                Vec3 from = V.up(V.add(body, side, o * 1.25), 0.75 - Math.abs(o) * 0.55);
                PhantomFx.flash(level, PhantomFx.DRAGONL, from, 1.3);
                SpiritFx.shot(level, SpiritFx.FIRE, from, to, fly, 0.62);
            }
            SkillFx.play(level, "entity.blaze.shoot", body, 1.1, 0.9);
            SkillFx.play(level, "item.firecharge.use", body, 1.4, 0.6);
            if (e == null) return;
            JobKit.strikeSplit(sp, e, fj, P, k.num("flare", 1.6) * flares, flares, 2, true, false, life, fly, x -> {
                SpiritFx.hit(sp, e, fj, SpiritFx.FIRE, 1.4);
                PhantomFx.boomSmall(level, PhantomFx.DRAGONL, Kit.bodyPoint(e), 1.7 + Kit.bodyPad(e));
                SkillFx.play(level, "entity.generic.explode", e.position(), 1.5, 0.45);
            });
        });
        RuneKit.later(flareAt + 5, () -> SpiritLine.stay(sp, SpiritFx.FIRE, "spirit_fox", m, life));
        return true;
    }

    // ------------------------------------------------------------ 썬더 윙 (번개)

    /**
     * 썬더 윙: 등 뒤 하늘에서 커다란 번개새가 내려와 grabAt 틱에 나를 낚아채고 flyTicks 틱 동안 앞으로 dist 칸 (벽 앞까지) 날아감 (liftHeight 칸 떠오르는 포물선) — 지나간 길
     * (폭 width 칸) 의 적마다 벼락 (strike). 묶였거나 타고 있으면 쓰지 않음
     */
    static boolean wing(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        if (Status.isRooted(sp) || Kit.ridingAny(sp)) {
            Notify.notify(sp, "§c" + k.name() + " §7— 지금은 움직일 수 없습니다", 30);
            return false;
        }
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Jobs.Job tj = SpiritFx.tint(j, SpiritFx.THUNDER);
        int grabAt = Math.max(2, (int) k.num("grabAt", 4));
        int fly = Math.max(4, (int) k.num("flyTicks", 10));
        double width = k.num("width", 3);
        Vec3 f = Kit.facingOf(sp);
        Vec3 r = V.rightOf(f);
        Vec3 start = sp.position();
        double dist = Math.max(1.0, RuneKit.dashDistance(sp, f, k.num("dist", 10), 0.3, 1.5));
        double scale = 1.9;
        RpgCombat.setSteadfast(sp, grabAt + fly + 2);
        Vec3 from = V.up(V.add(V.add(start, f, -4.5), r, 1.0), 4.2);
        RuneMob m = SpiritLine.call(sp, "spirit_bird", SpiritFx.THUNDER, from, f, scale, grabAt + fly + 50);
        PhantomFx.burst(level, PhantomFx.VOLT, V.up(from, 1.0), 1.2, null);
        SkillFx.play(level, "entity.phantom.swoop", start, 1.1, 1.0);
        SkillFx.play(level, "item.trident.thunder", start, 1.6, 0.45);
        // 새의 발톱이 어깨 위 · 조금 앞 (1인칭에서 머리 · 날갯짓이 화면 위에 보임)
        java.util.function.Supplier<Vec3> over = () -> {
            Vec3 p = JobMove.predict(sp, 3);
            return V.up(V.add(p == null ? sp.position() : p, f, 1.25), 1.95);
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
            RuneArt.volt(level, V.up(SpiritFx.ground(level, sp.position()), 0.1), 1.8, 0.4, Opt.empty());
            PhantomFx.dust(level, PhantomFx.VOLT, SpiritFx.ground(level, sp.position()), 2.0);
            SkillFx.play(level, "entity.ender_dragon.flap", sp.position(), 1.5, 0.8);
            SkillFx.play(level, "entity.parrot.fly", sp.position(), 0.6, 1.0);
        });
        // 나는 동안 지나는 자리 양옆에 벼락 (2틱마다 번갈아 — 1인칭 눈앞은 비움)
        for (int q = 0; q < fly; q += 2) {
            int qq = q;
            RuneKit.later(grabAt + 1 + q, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                double s = Math.min(dist + 4.5, dist * (qq + 1.0) / fly + 6.5); // 날아가는 앞쪽에 먼저 떨어짐 (1인칭에서 벼락 사이를 지나가게)
                double side = (qq / 2) % 2 == 0 ? 1 : -1;
                Vec3 g = SpiritFx.ground(level, V.add(V.add(start, f, s), r, side * (width * 0.5 + 0.35)));
                // 내 1인칭에는 눈앞을 덮어도 거두지 않는 그림으로 따로 (보통 거름은 벼락의 높이로 재어 5.6칸 안이면 거둠 — 지나치는 벼락이 한 틱 만에 사라졌음)
                RuneArt.thunder(level, g, 7.5, 0.35, Opt.of("view", 1.0, "owner", (double) sp.getId()));
                RuneArt.thunder(level, g, 7.5, 0.35, Opt.of("view", 2.0, "owner", (double) sp.getId()));
                RuneArt.volt(level, V.up(g, 0.08), 1.1, 0.35, Opt.empty());
                RuneArt.crack(level, g, 1.6, null);
                if (qq % 4 == 0) SkillFx.play(level, "entity.lightning_bolt.impact", g, 1.3, 0.6);
            });
        }
        for (Kit.LineHit h : Kit.lineHits(sp, V.up(start, 1.1), f, dist + 0.8, width / 2)) {
            LivingEntity e = h.e();
            int at = grabAt + 1 + (int) Math.round(Math.max(0, h.t()) / dist * fly);
            RuneKit.later(at, () -> {
                if (RuneKit.sameLife(sp, life) && !e.isRemoved() && e.isAlive()) RuneArt.thunder(level, SpiritFx.ground(level, e.position()), 7.5 + Kit.bodyPad(e), 0.38, Opt.empty());
            });
            JobKit.strike(sp, e, tj, P, k.num("strike", 4.2), true, false, life, at, x -> SpiritFx.hit(sp, e, tj, SpiritFx.THUNDER, 1.4));
        }
        // 놓아 주고 솟구쳐 한 바퀴 돌아 곁으로
        RuneKit.later(grabAt + fly + 2, () -> {
            if (m == null || !m.alive()) return;
            m.moveTo(V.up(V.add(V.add(sp.position(), f, 4.5), r, 2.0), 4.0), 8, 0, RuneMob.OUT, true);
            SkillFx.play(level, "entity.phantom.flap", m.pos(), 0.9, 0.8);
        });
        RuneKit.later(grabAt + fly + 10, () -> SpiritLine.stay(sp, SpiritFx.THUNDER, "spirit_bird", m, life));
        return true;
    }

    // ------------------------------------------------------------ 타이드 서펀트 (물)

    /**
     * 타이드 서펀트: 조준한 곳 (range 칸) 둘레 radius 칸에 소용돌이 · 물뱀이 솟아 똬리로 돌며 조임 (first 틱부터 gap 틱마다 tug × tugs — 가운데로 끌어모음) → 물속으로
     * 들었다가 몸을 높이 세워 slamAt 틱에 내리덮침 (slam · stun 틱 기절)
     */
    static boolean tide(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Jobs.Job wj = SpiritFx.tint(j, SpiritFx.WATER);
        Vec3 c = groundAim(sp, k.num("range", 14));
        double R = k.num("radius", 4);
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
        // 고리 가운데 반지름 ≈ 크기 · 바깥 ≈ 크기 × 1.31칸 (2.35 면 3.1칸) — 가까운 곳에 쓰면 내 몸 · 1인칭 눈을 지나지 않게 작게
        double coil = Math.max(1.05, Math.min(2.35, (V.hdist(c, sp.position()) - 1.0) / 1.31));
        RuneMob m = SpiritLine.call(sp, "spirit_serpent", SpiritFx.WATER, V.up(c, -1.4), f, coil, slamAt + 60);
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
                WaterArt.splash(level, SpiritFx.around(level, c, 1.2, n * 120 + 40), 2.4, 0.5, null);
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
        double big = 1.75;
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
                m.place(V.up(root, -2.4));
                m.moveTo(V.up(root, 0.1), 6, 0, RuneMob.OUT, false);
                m.anim("strike");
            }
            WaterArt.geyser(level, c, 4.2, 2, null);
            WaterArt.splash(level, c, 3.4, 0.5, null);
            SkillFx.play(level, "item.trident.riptide_3", c, 0.8, 1.0);
            SkillFx.play(level, "entity.elder_guardian.ambient", c, 1.3, 0.9);
        });
        RuneKit.later(slamAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            SpiritFx.boom(level, SpiritFx.WATER, c, R);
            for (int i = 0; i < 6; i++) WaterArt.splash(level, SpiritFx.around(level, c, R * 0.8, i * 60 + 15), 2.0, 0.5, null);
            SkillFx.play(level, "item.mace.smash_ground_heavy", c, 0.9, 0.8);
            for (LivingEntity e : Kit.around(sp, c, R, 3.5)) {
                JobKit.strike(sp, e, wj, P, k.num("slam", 8.4), true, false, life, 0, x -> {
                    SpiritFx.hit(sp, e, wj, SpiritFx.WATER, 1.7);
                    if (!JobKit.isBoss(e)) RuneKit.stun(e, (int) k.num("stun", 10), SpiritFx.core(SpiritFx.WATER), true);
                });
            }
        });
        RuneKit.later(slamAt + 8, () -> SpiritLine.stay(sp, SpiritFx.WATER, "spirit_serpent", m, life));
        return true;
    }

    // ------------------------------------------------------------ 프로스트 혼 (얼음)

    /**
     * 프로스트 혼: 오른쪽 뒤에서 얼음사슴이 나타나 startAt 틱에 내달려 runTicks 틱 동안 앞 length 칸 (폭 width) 을 얼리며 지나감 (pass · slow 틱 둔화 — 지나간 길 양옆에 얼음 가시)
     * → 끝에서 미끄러지며 돌아서 뿔을 낮추고 backAt 틱부터 backTicks 틱 동안 되돌아와 들이받음 (gore · 띄움 lift)
     */
    static boolean horn(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Jobs.Job ij = SpiritFx.tint(j, SpiritFx.ICE);
        int startAt = Math.max(2, (int) k.num("startAt", 6));
        int run = Math.max(4, (int) k.num("runTicks", 9));
        int backAt = Math.max(startAt + run + 4, (int) k.num("backAt", 21));
        int back = Math.max(3, (int) k.num("backTicks", 7));
        double width = k.num("width", 2.6);
        Vec3 f = Kit.facingOf(sp);
        Vec3 r = V.rightOf(f);
        Vec3 o = sp.position();
        // 달리는 길은 벽 앞까지 (겨눈 쪽 수평)
        double len = Math.max(4, Math.min(k.num("length", 14), Kit.rayDist(level, V.up(o, 1.1), f, k.num("length", 14)) - 0.6));
        double scale = 1.6;
        Vec3 from = SpiritFx.ground(level, V.add(V.add(o, r, 2.5), f, 1.9)); // 오른쪽 앞 (1인칭 화면 오른쪽에서 발을 구르다 달려 나감)
        RuneMob m = SpiritLine.call(sp, "spirit_stag", SpiritFx.ICE, from, f, scale, backAt + back + 60);
        SpiritFx.appear(level, SpiritFx.ICE, from, 2.4);
        SkillFx.play(level, "entity.horse.angry", from, 0.8, 0.9);
        java.util.function.DoubleFunction<Vec3> path = s -> SpiritFx.ground(level, V.add(V.add(o, r, 2.5 * Math.max(0, Math.min(1, 1 - (s - 1.9) / 5.0))), f, s));
        if (m != null) {
            m.hold("gallop");
            m.moveTo(path.apply(2.3), startAt, 0.3, RuneMob.IN, false);
            RuneKit.later(startAt, () -> {
                // 두 토막으로 이어 달림 (1인칭 화면 오른쪽에서 일곱 칸쯤의 가운데 줄로)
                m.moveTo(path.apply(Math.min(len, 7.0)), Math.max(1, (int) Math.round(run * Math.min(1, 6.4 / len))), 0, RuneMob.LINEAR, false);
            });
            if (len > 7.5) RuneKit.later(startAt + Math.max(1, (int) Math.round(run * 6.4 / len)) + 1, () -> m.moveTo(path.apply(len), Math.max(2,
                    run - (int) Math.round(run * 6.4 / len)), 0, RuneMob.LINEAR, false));
        }
        // 지나간 길: 2칸마다 양옆 얼음 가시 · 얼어붙은 땅 · 눈
        for (double s = 1.5; s < len; s += 1.9) {
            double ss = s;
            int at = startAt + (int) Math.round(s / len * run);
            RuneKit.later(at, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                Vec3 g = path.apply(ss);
                for (int side = -1; side <= 1; side += 2) {
                    Vec3 p = SpiritFx.ground(level, V.add(g, r, side * (width * 0.5 + Kit.rand() * 0.35)));
                    RuneProps.iceSpike(level, p, 0.9 + Kit.rand() * 0.8, 26, Kit.rand() * 360);
                }
                PhantomFx.crackS(level, PhantomFx.FROST, g, 2.4);
                IceFx.snow(level, V.up(g, 0.5), 10, 0.7, 0.3, 0.04);
            });
        }
        RuneKit.later(startAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            SkillFx.play(level, "entity.horse.gallop", o, 0.9, 1.2);
            SkillFx.play(level, "block.powder_snow.break", o, 0.7, 1.2);
        });
        for (Kit.LineHit h : Kit.lineHits(sp, V.up(o, 1.1), f, len, width / 2)) {
            LivingEntity e = h.e();
            int at = startAt + (int) Math.round(Math.max(0, h.t()) / len * run);
            JobKit.strike(sp, e, ij, P, k.num("pass", 5.6), true, false, life, at, x -> {
                SpiritFx.hit(sp, e, ij, SpiritFx.ICE, 1.1);
                RuneKit.effect(e, "slowness", (int) k.num("slow", 40), 1);
                JobFx.frost(e, SpiritFx.glow(SpiritFx.ICE), SpiritFx.core(SpiritFx.ICE), (int) k.num("slow", 40));
            });
        }
        // 끝에서 미끄러지며 돌아섬
        int turn = startAt + run + 2;
        RuneKit.later(turn, () -> {
            if (m == null || !m.alive() || !RuneKit.sameLife(sp, life)) return;
            m.face(V.scale(f, -1));
            Vec3 g = m.pos();
            m.moveTo(SpiritFx.ground(level, V.add(g, f, 0.9)), Math.max(1, backAt - turn), 0.5, RuneMob.OUT, false);
            PhantomFx.dust(level, PhantomFx.FROST, SpiritFx.ground(level, g), 2.2);
            IceFx.shards(level, V.up(g, 0.3), 16, 0.8, 0.3, 0.16);
            SkillFx.play(level, "entity.horse.breathe", g, 0.7, 1.2);
            SkillFx.play(level, "block.glass.break", g, 0.7, 0.8);
        });
        JobKit.motionLater(sp, k.id() + ":back", backAt - 3, life);
        // 되돌아오며 들이받음: 그때 길 위의 적 모두 — 적을 뚫고 나와 내 오른쪽 앞에서 미끄러져 멈춤 (적 뒤에 멈추면 1인칭에서 사슴이 적에 가려 안 보였음 — 영상 53301171830)
        RuneKit.later(backAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            SkillFx.play(level, "entity.horse.gallop", sp.position(), 1.2, 1.3);
            SkillFx.play(level, "item.trident.riptide_2", sp.position(), 1.4, 0.6);
            List<Kit.LineHit> hits = Kit.lineHits(sp, V.up(o, 1.1), f, len, width / 2 + 0.3);
            double near = hits.isEmpty() ? 2.6 : Math.max(0, hits.get(0).t());
            int arrive = Math.max(3, (int) Math.round((len - near) / len * back) - 1);
            if (m != null && m.alive()) {
                m.face(V.scale(f, -1));
                double bend = Math.min(len, 6.9);
                int far = len - bend < 0.5 ? 0 : Math.max(2, (int) Math.round((len - bend) / len * back));
                if (far > 0) m.moveTo(path.apply(bend), far, 1.5, RuneMob.LINEAR, false); // 크게 뛰어 적의 머리 위로 보임
                RuneKit.later(far, () -> {
                    if (m.alive()) m.moveTo(path.apply(2.9), Math.max(3, back - far + 1), 0.3, RuneMob.OUT, true);
                });
                RuneKit.later(back + 2, () -> {
                    if (!m.alive()) return;
                    PhantomFx.dust(level, PhantomFx.FROST, SpiritFx.ground(level, m.pos()), 1.8);
                    m.face(f);
                });
                for (int q = 1; q < back; q += 2) {
                    RuneKit.later(q, () -> {
                        if (m.alive()) SpiritFx.trail(level, SpiritFx.ICE, m.pos(), 2.0);
                    });
                }
                RuneKit.later(Math.max(0, arrive - 4), () -> m.anim("gore"));
            }
            for (Kit.LineHit h : hits) {
                LivingEntity e = h.e();
                int at = Math.max(0, (int) Math.round((len - Math.max(0, h.t())) / len * back) - 1);
                JobKit.strike(sp, e, ij, P, k.num("gore", 11.2), true, false, life, at, x -> {
                    SpiritFx.hit(sp, e, ij, SpiritFx.ICE, 1.7);
                    PhantomFx.boomSmall(level, PhantomFx.FROST, Kit.bodyPoint(e), 2.0 + Kit.bodyPad(e));
                    for (int i = 0; i < 4; i++) {
                        Vec3 p = SpiritFx.around(level, e.position(), 0.9 + Kit.bodyPad(e), i * 90 + Kit.rand() * 40);
                        RuneProps.iceSpike(level, p, 1.4 + Kit.rand() * 0.7, 12, Kit.rand() * 360);
                    }
                    SkillFx.play(level, "entity.goat.ram_impact", e.position(), 0.8, 1.2);
                    if (JobKit.pushable(e)) RuneKit.knock(e, V.scale(f, -1), 0.25, k.num("lift", 0.55));
                });
            }
        });
        RuneKit.later(backAt + back + 4, () -> SpiritLine.stay(sp, SpiritFx.ICE, "spirit_stag", m, life));
        return true;
    }

    // ------------------------------------------------------------ 가이아 베어 (바위)

    /**
     * 가이아 베어: 조준한 곳 (range 칸) 이 갈라지며 emergeAt 틱에 그 너머에서 산만 한 바위곰이 솟아오름 (emerge — 둘레 emergeRadius 칸) → 나를 보고 포효 · 두 발로 일어섰다가
     * slamAt 틱에 두 앞발로 조준한 곳을 내리찍음 (slam — 둘레 radius 칸 · stun 틱 기절) → spikeAt 틱까지 갈라진 땅에서 바위 가시가 고리로 번져 솟음 (spike — 둘레
     * spikeRadius 칸)
     */
    static boolean ult(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Jobs.Job rj = SpiritFx.tint(j, SpiritFx.ROCK);
        Vec3 c = groundAim(sp, k.num("range", 16));
        int emergeAt = Math.max(4, (int) k.num("emergeAt", 12));
        int slamAt = Math.max(emergeAt + 20, (int) k.num("slamAt", 38));
        int spikeAt = Math.max(slamAt + 6, (int) k.num("spikeAt", 50));
        double er = k.num("emergeRadius", 5);
        double R = k.num("radius", 7);
        double sr = k.num("spikeRadius", 9);
        double scale = 3.8;
        Vec3 f = Kit.facingOf(sp);
        // 곰은 조준한 곳 너머 비스듬히 서서 이쪽을 봄 — 앞발 (뿌리 앞 1.28칸 × 크기) 이 조준한 곳에 떨어지게
        Vec3 dir = V.turnY(V.scale(f, -1), -20);
        // 숙인 머리가 앞발보다 2.3칸쯤 더 나옴 → 바로 앞에 쓰면 그만큼 물러서서 (1인칭 눈앞을 머리가 덮지 않게)
        Vec3 root = V.add(c, dir, -1.28 * scale - Math.max(0, Math.min(2.6, 4.9 - V.hdist(c, sp.position()))));
        Vec3 g = new Vec3(root.x, c.y, root.z);
        PhantomFx.ring(level, PhantomFx.BEAR, c, R, 8, slamAt - 10);
        for (int i = 0; i < 5; i++) PhantomFx.rift(level, PhantomFx.BEAR, c, V.turnY(f, i * 72 + 20), er, 14, 1.8);
        SkillFx.play(level, "block.deepslate.break", c, 0.5, 1.3);
        SkillFx.play(level, "entity.warden.dig", c, 0.8, 1.2);
        RuneMob m = SpiritLine.call(sp, "spirit_bear", SpiritFx.ROCK, V.up(g, -7.5), dir, scale, spikeAt + 60);
        if (m != null) RuneKit.later(3, () -> m.moveTo(g, emergeAt - 2, 0, RuneMob.OUT, false));
        for (int q = 2; q < emergeAt; q += 3) {
            int qq = q;
            RuneKit.later(q, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                PhantomFx.rocks(level, V.up(g, 0.4), 8, 6.0, 0.34);
                PhantomFx.dust(level, PhantomFx.BEAR, SpiritFx.around(level, g, 2.2, qq * 77), 3.2);
            });
        }
        RuneKit.later(emergeAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            PhantomFx.smash(level, PhantomFx.BEAR, c, er, null);
            EarthFx.boulders(level, c, f, 9, 1.2, er * 0.8, 0.35, 0.8, 4.0, SpiritFx.glow(SpiritFx.ROCK));
            for (int i = 0; i < 6; i++) EarthFx.spike3d(level, SpiritFx.around(level, c, er * 0.7, i * 60 + 10), 0.6 + Kit.rand() * 0.25, 0.1, 0.8, SpiritFx.glow(SpiritFx.ROCK));
            SkillFx.play(level, "item.mace.smash_ground_heavy", c, 0.7, 1.2);
            SkillFx.play(level, "entity.warden.emerge", c, 1.3, 0.8);
            for (LivingEntity e : Kit.around(sp, c, er, 3.5)) {
                JobKit.strike(sp, e, rj, P, k.num("emerge", 8), true, false, life, 0, x -> {
                    SpiritFx.hit(sp, e, rj, SpiritFx.ROCK, 1.2);
                    if (JobKit.pushable(e)) RuneKit.knock(e, V.sub(e.position(), c), 0.1, 0.35);
                });
            }
        });
        // 포효 → 두 발로 일어섬 (rear 12틱 · 끝 자세) → 내리찍음 (slam 은 튼 뒤 5틱에 닿음)
        int roarAt = emergeAt;
        int rearAt = Math.max(roarAt + 6, slamAt - 17);
        RuneKit.later(roarAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            if (m != null) m.anim("roar");
            SkillFx.play(level, "entity.warden.roar", g, 1.1, 1.5);
            SkillFx.play(level, "entity.polar_bear.warning", g, 0.5, 1.6);
            PhantomFx.ringFacing(level, PhantomFx.BEAR, V.add(V.up(g, 5.2), dir, 5.2), 2.6, dir, 6, 2, null, 0.9);
        });
        RuneKit.later(rearAt, () -> {
            if (m != null) m.hold("rear");
        });
        JobKit.motionLater(sp, k.id() + ":slam", slamAt - 8, life);
        RuneKit.later(slamAt - 5, () -> {
            if (m != null) m.hold("slam");
            if (RuneKit.sameLife(sp, life)) SkillFx.play(level, "entity.ravager.attack", g, 0.5, 1.4);
        });
        RuneKit.later(slamAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            PhantomFx.boom(level, PhantomFx.BEAR, V.up(c, 0.5), R * 0.8, null);
            PhantomFx.shock(level, PhantomFx.BEAR, c, R * 2.2, 1);
            PhantomFx.crackS(level, PhantomFx.BEAR, c, R * 1.3);
            PhantomFx.rocks(level, V.up(c, 0.5), 22, 8.0, 0.4);
            for (int i = 0; i < 8; i++) PhantomFx.rift(level, PhantomFx.BEAR, c, V.turnY(f, i * 45 + 12), sr, sr / ((spikeAt - slamAt) / 20.0), 2.2);
            SkillFx.play(level, "item.mace.smash_ground_heavy", c, 0.55, 1.6);
            SkillFx.play(level, "entity.generic.explode", c, 0.7, 1.0);
            SkillFx.play(level, "block.deepslate.break", c, 0.5, 1.5);
            for (LivingEntity e : Kit.around(sp, c, R, 4)) {
                JobKit.strike(sp, e, rj, P, k.num("slam", 32), true, true, life, 0, x -> {
                    SpiritFx.hit(sp, e, rj, SpiritFx.ROCK, 2.0);
                    if (!JobKit.isBoss(e)) RuneKit.stun(e, (int) k.num("stun", 10), SpiritFx.core(SpiritFx.ROCK), true);
                });
            }
        });
        // 바위 가시가 세 고리로 번짐 (가운데 → 바깥 — 마지막 고리와 함께 피해)
        double[] rings = {sr * 0.33, sr * 0.62, sr * 0.9};
        for (int q = 0; q < rings.length; q++) {
            int qq = q;
            double rr = rings[q];
            RuneKit.later(slamAt + (int) Math.round((spikeAt - slamAt) * (q + 1) / (double) rings.length) - 1, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                int n = 5 + qq * 3;
                for (int i = 0; i < n; i++) {
                    Vec3 p = SpiritFx.around(level, c, rr, i * 360.0 / n + qq * 17 + Kit.rand() * 10);
                    EarthFx.spike3d(level, p, 0.75 + qq * 0.16 + Kit.rand() * 0.3, 0.1, 0.9, SpiritFx.glow(SpiritFx.ROCK));
                    if (i % 2 == 0) PhantomFx.dust(level, PhantomFx.BEAR, p, 1.8);
                }
                SkillFx.play(level, "block.stone.break", c, 0.6 + qq * 0.1, 1.3);
            });
        }
        RuneKit.later(spikeAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            SkillFx.play(level, "item.mace.smash_ground", c, 0.6, 1.2);
            List<LivingEntity> list = Kit.around(sp, c, sr, 4);
            for (LivingEntity e : list) {
                JobKit.strike(sp, e, rj, P, k.num("spike", 16), true, false, life, 0, x -> {
                    SpiritFx.hit(sp, e, rj, SpiritFx.ROCK, 1.5);
                    if (JobKit.pushable(e)) RuneKit.knock(e, V.sub(e.position(), c), 0.05, 0.45);
                });
            }
        });
        RuneKit.later(spikeAt + 8, () -> SpiritLine.stay(sp, SpiritFx.ROCK, "spirit_bear", m, life));
        return true;
    }
}
