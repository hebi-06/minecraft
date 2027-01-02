package mmorpg.fabric.job;

import java.util.List;
import mmorpg.core.Jobs;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.rune.IceFx;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneMob;
import mmorpg.fabric.rune.RuneProps;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 2027-01-02 정령술사 각성 엘리멘탈리스트 (사용자 "1차랑 각성은 정령을 소환해 공격하는 컨셉임"): 1차와 같은 소환이지만 정령이 모두 커지고 무리 · 변종으로 나옴 — 나인테일 블레이즈 (구미호의
 * 여우불 아홉) · 레비아탄 코일 (물룡이 나를 감아 지키고 헤엄쳐 나감) · 썬더버드 스톰 (거대한 번개새가 맴돌며 벼락) · 글레이셜 스탬피드 (얼음사슴 떼가 세 번 휩쓺) · 프라이멀 키메라
 * (다섯 정령이 합쳐진 태초의 짐승). 끝난 정령은 곁에 셋까지 남고, 셋이 모인 채 쓰면 공명 ({@link SpiritLine#resonate}).
 */
final class ElementalistSkills {
    private ElementalistSkills() {}

    /** 키메라가 숨결을 뿜는 차례 */
    private static final List<String> ORDER = List.of(SpiritFx.FIRE, SpiritFx.WATER, SpiritFx.THUNDER, SpiritFx.ICE, SpiritFx.ROCK);

    static void register() {
        JobSystem.register("elementalist_ninetail", ElementalistSkills::ninetail);
        JobSystem.register("elementalist_coil", ElementalistSkills::coil);
        JobSystem.register("elementalist_storm", ElementalistSkills::storm);
        JobSystem.register("elementalist_stampede", ElementalistSkills::stampede);
        JobSystem.register("elementalist_ult", ElementalistSkills::ult);
    }

    /** 공명: 정령 셋이 모여 있으면 겨눈 적 (없으면 가까운 적) 에게 */
    private static void resonate(ServerPlayer sp, Jobs.Job j, LivingEntity t) {
        SpiritLine.resonate(sp, j, JobSystem.power(sp, j), t != null ? t : Kit.pickTarget(sp, 14, 20));
    }

    // ------------------------------------------------------------ 나인테일 블레이즈 (불)

    /**
     * 나인테일 블레이즈: 오른쪽 앞에 거대한 구미호가 나타나 꼬리 아홉을 펼치고 flareAt 틱에 꼬리 끝마다 여우불이 겨눈 적 (range 칸) 에게 쏟아짐 (flare × flares — 숫자 아홉 줄) →
     * 뛰어올라 pounceAt 틱에 덮쳐 물어뜯음 (pounce). 그 사이 쓰러지면 둘레의 적에게
     */
    static boolean ninetail(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        LivingEntity t = Kit.pickTarget(sp, k.num("range", 16), 12);
        if (t == null) return SpiritistSkills.noTarget(sp, k);
        resonate(sp, j, t);
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Jobs.Job fj = SpiritFx.tint(j, SpiritFx.FIRE);
        int flareAt = Math.max(9, (int) k.num("flareAt", 12));
        int flares = Math.max(1, (int) k.num("flares", 9));
        int pounceAt = Math.max(flareAt + 12, (int) k.num("pounceAt", 30));
        double scale = 2.1;
        Vec3 f = Kit.facingOf(sp);
        Vec3 r = V.rightOf(f);
        // 1인칭 화면의 오른쪽 앞 (거리 약 6칸 — 부채처럼 편 꼬리까지 들어옴, 눈앞을 덮지 않게)
        Vec3 at = SpiritFx.ground(level, V.add(V.add(sp.position(), r, 4.1), f, 4.3));
        RuneMob m = SpiritLine.call(sp, "spirit_ninetail", SpiritFx.FIRE, at, V.sub(t.position(), at), scale, pounceAt + 40);
        SpiritFx.appear(level, SpiritFx.FIRE, at, 3.0);
        PhantomFx.pillar(level, PhantomFx.DRAGONL, at, 6.5, 1);
        SkillFx.play(level, "entity.fox.screech", at, 0.7, 1.0);
        SkillFx.play(level, "entity.blaze.ambient", at, 0.8, 0.8);
        Vec3[] last = {t.position()};
        if (m != null) RuneKit.later(2, () -> m.anim("whip"));
        // 꼬리 끝 아홉 (부챗살) 에서 셋씩 세 번 — flareAt 틱부터 꽂힘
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
                double a = Math.toRadians(-78 + 156.0 * ((ii * 4) % flares) / Math.max(1, flares - 1));
                Vec3 from = V.up(V.add(V.add(base, side, Math.sin(a) * 1.35 * scale), u, -0.35 * scale), (1.05 + Math.cos(a) * 1.35) * scale);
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
                    return SpiritFx.ground(level, V.add(last[0], u, 2.5 + (e == null ? 0 : Kit.bodyPad(e))));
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
        RuneKit.later(pounceAt + 6, () -> SpiritLine.stay(sp, SpiritFx.FIRE, "spirit_ninetail", m, life));
        return true;
    }

    // ------------------------------------------------------------ 레비아탄 코일 (물)

    /**
     * 레비아탄 코일: 물룡이 내 몸을 휘감아 돌며 지켜 줌 (최대 체력 × shieldMax 보호막 · shieldFor 틱) → surgeAt 틱에 풀려 나가 surgeTicks 틱 동안 앞 length 칸 (폭 width) 을 헤엄쳐
     * 밀어냄 (surge · knock — 물벽이 함께 밀려감)
     */
    static boolean coil(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        resonate(sp, j, null);
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Jobs.Job wj = SpiritFx.tint(j, SpiritFx.WATER);
        int surgeAt = Math.max(5, (int) k.num("surgeAt", 12));
        int ticks = Math.max(4, (int) k.num("surgeTicks", 10));
        double len = k.num("length", 10);
        double width = k.num("width", 3.4);
        double scale = 1.55;
        Vec3 o = sp.position();
        RuneMob m = SpiritLine.call(sp, "spirit_serpent", SpiritFx.WATER, V.up(o, 0.2), Kit.facingOf(sp), scale, surgeAt + ticks + 60);
        if (m != null) {
            m.hold("coil");
            m.follow(() -> V.up(sp.position(), 0.35), null, 1.0, surgeAt + 2);
        }
        // 머리는 뿌리 앞 6.05칸 × 크기 — 몸이 내 오른쪽을 스치며 풀려 나가 머리가 사거리 끝까지. 몹의 자리는 클라이언트가 3틱 늦게 따라가므로 3틱 먼저 새 몸으로 내보냄
        // (똬리 튼 몸을 그 자리로 옮기면 길게 펴진 몸이 등 뒤로 순간 이동해 보였음 — 영상 53291396133)
        double head = 6.05 * scale;
        RuneMob[] dash = {null};
        RuneKit.later(Math.max(1, surgeAt - 3), () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 c = sp.position();
            Vec3 f = Kit.facingOf(sp);
            Vec3 r = V.rightOf(f);
            double L = Math.max(3, Math.min(len, Kit.rayDist(level, V.up(c, 1.1), f, len) + 0.5));
            RuneMob d = RuneMob.spawn("rpg:spirit_serpent", level, V.up(V.add(V.add(c, f, 0.4 - head), r, 1.3), 0.6), f, ticks + 80, scale, true);
            dash[0] = d;
            if (d == null) return;
            d.hold("swim");
            d.moveTo(V.up(V.add(V.add(c, f, L - head), r, 0.25), 0.75), ticks, 0, RuneMob.LINEAR, false);
        });
        RuneKit.later(surgeAt, () -> {
            if (m != null && m.alive()) m.leave("vanish", 5);
            WaterArt.splash(level, sp.position(), 3.0, 0.45, PhantomFx.hide1p(sp));
        });
        WaterArt.vortex(level, o, 2.1, surgeAt + 2, 320, 0.9);
        WaterArt.splash(level, o, 2.4, 0.5, PhantomFx.hide1p(sp));
        SkillFx.play(level, "item.trident.riptide_2", o, 1.1, 0.9);
        SkillFx.play(level, "entity.elder_guardian.ambient", o, 1.5, 0.6);
        RuneKit.later(3, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            double max = RpgHealth.maxOf(sp);
            double amount = max * k.num("shieldMax", 0.12);
            RpgHealth.addShield(sp, amount, (int) k.num("shieldFor", 80), amount);
            JobFx.aura(sp, SpiritFx.glow(SpiritFx.WATER), SpiritFx.core(SpiritFx.WATER), 2.4, 0.6, 0.8);
            SkillFx.play(level, "block.conduit.activate", sp.position(), 1.4, 0.8);
        });
        RuneKit.later(surgeAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 c = sp.position();
            Vec3 f = Kit.facingOf(sp);
            Vec3 r = V.rightOf(f);
            double L = Math.max(3, Math.min(len, Kit.rayDist(level, V.up(c, 1.1), f, len) + 0.5));
            double speed = L / (ticks / 20.0);
            WaterArt.wave(level, "wall", SpiritFx.ground(level, V.add(c, f, 1.2)), V.scale(f, -1), 2.1, 1.35, 3, 3, 2, true, ticks, V.scale(f, speed), 0.9, null);
            WaterArt.shock(level, c, 5.0, 1, null);
            for (double s = 1.5; s < L; s += 2) {
                double ss = s;
                RuneKit.later((int) Math.round(s / L * ticks), () -> {
                    Vec3 g = SpiritFx.ground(level, V.add(c, f, ss));
                    WaterArt.splash(level, V.add(g, r, width * 0.45), 1.7, 0.45, null);
                    WaterArt.splash(level, V.add(g, r, -width * 0.45), 1.7, 0.45, null);
                    WaterArt.wet(level, g, 2.6, null);
                });
            }
            SkillFx.play(level, "item.trident.riptide_3", c, 0.9, 1.1);
            SkillFx.play(level, "entity.hostile.splash", c, 0.7, 1.0);
            for (Kit.LineHit h : Kit.lineHits(sp, V.up(c, 1.1), f, L, width / 2)) {
                LivingEntity e = h.e();
                int at = Math.max(0, (int) Math.round(Math.max(0, h.t()) / L * ticks));
                JobKit.strike(sp, e, wj, P, k.num("surge", 4.2), true, false, life, at, x -> {
                    SpiritFx.hit(sp, e, wj, SpiritFx.WATER, 1.4);
                    if (JobKit.pushable(e)) RuneKit.knock(e, f, k.num("knock", 0.9), 0.3);
                });
            }
        });
        RuneKit.later(surgeAt + ticks + 3, () -> SpiritLine.stay(sp, SpiritFx.WATER, "spirit_serpent", dash[0], life));
        return true;
    }

    // ------------------------------------------------------------ 썬더버드 스톰 (번개)

    /**
     * 썬더버드 스톰: 조준한 곳 (range 칸) 하늘을 거대한 번개새가 맴돌며 first 틱부터 gap 틱마다 둘레 radius 칸에 벼락을 떨어뜨림 (bolt × bolts) → 높이 솟구쳐 날개를 접고 diveAt 틱에
     * 내리꽂힘 (dive)
     */
    static boolean storm(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Jobs.Job tj = SpiritFx.tint(j, SpiritFx.THUNDER);
        Vec3 c = SpiritistSkills.groundAim(sp, k.num("range", 16));
        resonate(sp, j, null);
        double R = k.num("radius", 5);
        int first = Math.max(6, (int) k.num("first", 10));
        int gap = Math.max(4, (int) k.num("gap", 10));
        int bolts = Math.max(1, (int) k.num("bolts", 6));
        int diveAt = Math.max(first + gap * (bolts - 1) + 10, (int) k.num("diveAt", 72));
        double scale = 2.9;
        double lift = 4.1;
        Vec3 f0 = Kit.facingOf(sp);
        long t0 = Tasks.now();
        double a0 = Kit.rand() * Math.PI * 2;
        java.util.function.Function<Double, Vec3> orbit = q -> {
            double a = a0 + q * 0.11;
            return V.up(V.add(V.add(c, f0, 1.6), new Vec3(Math.cos(a), 0, Math.sin(a)), 4.6), lift + Math.sin(q * 0.16) * 0.5); // 넓고 낮게 — 1인칭 하늘에도 보이게
        };
        Vec3 start = orbit.apply(0.0);
        RuneMob m = SpiritLine.call(sp, "spirit_bird", SpiritFx.THUNDER, start, V.rightOf(V.unit(V.flat(V.sub(c, start)))), scale, diveAt + 60);
        if (m != null) {
            m.hold("fly");
            m.follow(() -> orbit.apply((double) (Tasks.now() - t0 + 3)), () -> V.sub(orbit.apply((double) (Tasks.now() - t0 + 4)), orbit.apply((double) (Tasks.now() - t0 + 2))), 1.0,
                    diveAt - 15);
        }
        PhantomFx.burst(level, PhantomFx.VOLT, start, 1.8, null);
        PhantomFx.ring(level, PhantomFx.VOLT, c, R, 8, first + gap * bolts - 8);
        RuneArt.volt(level, V.up(c, 0.1), R * 0.9, 0.6, Opt.empty());
        SkillFx.play(level, "entity.phantom.swoop", c, 0.6, 1.4);
        SkillFx.play(level, "item.trident.thunder", c, 0.9, 1.0);
        for (int i = 0; i < bolts; i++) {
            int n = i;
            // 벼락 그림은 길잡이 (2 ~ 3틱) 뒤에 땅을 때리므로 그만큼 먼저 — 맞는 틱에 굵은 줄기가 땅에 닿음
            RuneKit.later(Math.max(1, first + gap * i - 3), () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                int q = 0;
                for (LivingEntity e : Kit.around(sp, c, R, 4)) if (q++ < 4) RuneArt.thunder(level, SpiritFx.ground(level, e.position()), 11, 0.42, Opt.empty());
                for (int w = 0; w < 3; w++) {
                    Vec3 g = SpiritFx.around(level, c, R * (0.5 + Kit.rand() * 0.5), (w * 120 + n * 47) % 360 + Kit.rand() * 40);
                    RuneArt.thunder(level, g, 9 + Kit.rand() * 3, 0.42, Opt.empty());
                    RuneKit.later(3, () -> {
                        RuneArt.crack(level, g, 2.0, null);
                        RuneArt.volt(level, V.up(g, 0.08), 1.5, 0.35, Opt.empty());
                    });
                }
                if (n % 2 == 1) RuneArt.volt(level, V.up(c, 0.1), R * 0.9, 0.6, Opt.empty());
            });
            RuneKit.later(first + gap * i, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                int q = 0;
                for (LivingEntity e : Kit.around(sp, c, R, 4)) {
                    // 새의 몸에서 적에게 뻗는 번개 줄기
                    if (q++ < 3 && m != null && m.alive()) RuneArt.arc(level, V.up(m.pos(), 1.0), Kit.bodyPoint(e), 0.25, Opt.of("flash", 1.0));
                    JobKit.strike(sp, e, tj, P, k.num("bolt", 1.4), true, false, life, 0, x -> SpiritFx.hit(sp, e, tj, SpiritFx.THUNDER, 1.0));
                }
                if (m != null && m.alive()) RuneArt.flash(level, V.up(m.pos(), 1.2), 2.8, null);
                SkillFx.play(level, "entity.lightning_bolt.impact", c, 1.1 + n * 0.05, 0.9);
                if (n % 2 == 0) SkillFx.play(level, "entity.phantom.flap", c, 0.7, 1.0);
            });
        }
        // 높이 솟구쳤다가 날개를 접고 내리꽂힘 (dive 7틱)
        RuneKit.later(diveAt - 14, () -> {
            if (m == null || !m.alive() || !RuneKit.sameLife(sp, life)) return;
            m.face(V.sub(c, sp.position()));
            m.moveTo(V.up(c, 9.5), 8, 0, RuneMob.OUT, false);
            m.anim("cry");
            SkillFx.play(level, "entity.parrot.fly", c, 0.4, 1.4);
            SkillFx.play(level, "entity.phantom.bite", c, 0.5, 1.2);
        });
        RuneKit.later(diveAt - 6, () -> {
            if (m == null || !m.alive() || !RuneKit.sameLife(sp, life)) return;
            m.hold("dive");
            m.moveTo(V.up(c, 0.5), 6, 0, RuneMob.IN, false);
            SkillFx.play(level, "entity.phantom.swoop", c, 1.0, 1.3);
        });
        RuneKit.later(diveAt - 3, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            RuneArt.thunder(level, c, 13, 0.5, Opt.empty());
            for (int i = 0; i < 6; i++) RuneArt.thunder(level, SpiritFx.around(level, c, R * 0.78, i * 60 + 20), 10, 0.45, Opt.empty());
        });
        RuneKit.later(diveAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            SpiritFx.boom(level, SpiritFx.THUNDER, c, R * 0.95);
            SkillFx.play(level, "entity.lightning_bolt.thunder", c, 1.3, 0.9);
            for (LivingEntity e : Kit.around(sp, c, R, 4)) {
                JobKit.strike(sp, e, tj, P, k.num("dive", 4.2), true, false, life, 0, x -> SpiritFx.hit(sp, e, tj, SpiritFx.THUNDER, 1.7));
            }
        });
        RuneKit.later(diveAt + 7, () -> SpiritLine.stay(sp, SpiritFx.THUNDER, "spirit_bird", m, life));
        return true;
    }

    // ------------------------------------------------------------ 글레이셜 스탬피드 (얼음)

    /** 떼가 달리는 줄 (오른쪽 칸 — 가운데 1칸은 비움: 쓴 사람의 몸 · 1인칭 화면을 지나지 않게) */
    private static final double[][] LANES = {{-2.3, 1.2, 2.4}, {-1.25, -2.5, 2.1}, {-2.2, 1.15, -1.1}};

    /**
     * 글레이셜 스탬피드: 얼음사슴 떼가 등 뒤에서 나타나 앞 length 칸 (폭 width) 을 세 번 휩쓸고 지나감 (herd × herds — first 틱부터 gap 틱마다 · 둔화) → 거대한 우두머리가 내달려 hornAt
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
        IceFx.snow(level, V.up(V.add(o, f, -2.5), 1.0), 30, 1.8, 0.8, 0.05);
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
                    RuneMob s = RuneMob.spawn("rpg:spirit_stag", level, a, f, run + 16, 1.15 + Kit.rand() * 0.25, true);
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
        double scale = 2.3;
        int callAt = Math.max(0, hornAt - 16);
        RuneMob[] boss = {null};
        RuneKit.later(callAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 a = SpiritFx.ground(level, V.add(V.add(o, r, -2.0), f, -3.0));
            boss[0] = SpiritLine.call(sp, "spirit_stag", SpiritFx.ICE, a, f, scale, hornAt - callAt + 60);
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
                // 뿔 끝 (뿌리 앞 1.4칸 × 크기) 이 적에 닿는 곳까지 — 왼쪽으로 비켜 달려 가운데로
                double stop = Math.max(0.5, near - 1.3 * scale);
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
        RuneKit.later(hornAt + 8, () -> SpiritLine.stay(sp, SpiritFx.ICE, "spirit_stag", boss[0], life));
        return true;
    }

    // ------------------------------------------------------------ 프라이멀 키메라 (다섯)

    /**
     * 프라이멀 키메라: 조준한 곳 (range 칸) 오른쪽 너머에서 다섯 정령이 소용돌이치며 하나로 합쳐져 태초의 짐승이 됨 → roarAt 틱에 포효 (roar — 조준한 곳 둘레 roarRadius 칸) → first 틱부터
     * gap 틱마다 다섯 속성의 숨결을 차례로 뿜음 (breath × breaths — 짐승 앞 breathRange 칸 · cone 도와 조준한 곳 둘레 5칸, 속성마다 원소를 묻혀 반응이 이어짐) → stompAt 틱에 뛰어들어
     * 온몸으로 내리찍음 (stomp — 둘레 radius 칸 · stun 틱)
     */
    static boolean ult(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Vec3 c = SpiritistSkills.groundAim(sp, k.num("range", 14));
        resonate(sp, j, null);
        int roarAt = Math.max(16, (int) k.num("roarAt", 24));
        int first = Math.max(roarAt + 10, (int) k.num("first", 40));
        int gap = Math.max(4, (int) k.num("gap", 10));
        int breaths = Math.max(1, (int) k.num("breaths", 5));
        int stompAt = Math.max(first + gap * (breaths - 1) + 10, (int) k.num("stompAt", 96));
        double R = k.num("radius", 8);
        double scale = 3.0;
        Vec3 f = Kit.facingOf(sp);
        // 짐승은 오른쪽 너머에서 비스듬히 (내 쪽으로 30도 튼 옆모습 — 1인칭에 온몸이 들어옴) 숨결을 왼쪽으로 가로질러 뿜고, 끝에 뛰어들어 앞발 (뿌리 앞 1.39칸 × 크기) 로 조준한 곳을 찍음.
        // 바로 앞을 겨눠도 그림은 5.5칸 앞에서 (커다란 머리가 내 눈앞을 덮지 않게 — 영상 53291396133), 맞는 자리는 겨눈 곳
        Vec3 r = V.rightOf(f);
        Vec3 mid = V.hdist(c, sp.position()) >= 5.5 ? c : SpiritFx.ground(level, V.add(new Vec3(sp.getX(), c.y, sp.getZ()), f, 5.5));
        Vec3 dir = V.unit(V.add(V.scale(r, -0.87), f, -0.5));
        double far = Math.max(1.39 * scale, Math.min(7.8, Kit.rayDist(level, V.up(mid, 1.6), V.scale(dir, -1), 9.0) - 1.2));
        Vec3 g = SpiritFx.ground(level, V.add(mid, dir, -far));
        Vec3 pounce = SpiritFx.ground(level, V.add(mid, dir, -1.39 * scale));
        int fuse = Math.max(10, roarAt - 9);
        // 다섯 정령이 둘레를 돌며 모여듦 (나선)
        for (int i = 0; i < ORDER.size(); i++) {
            String el = ORDER.get(i);
            double a0 = i * Math.PI * 2 / ORDER.size();
            long t0 = Tasks.now();
            java.util.function.Function<Long, Vec3> path = t -> {
                double u = Math.min(1, t / (double) fuse);
                double a = a0 + u * u * 6.0;
                double rr = 4.4 * (1 - u * u) + 0.2;
                return V.up(V.add(g, new Vec3(Math.cos(a), 0, Math.sin(a)), rr), 0.3 + u * 2.6);
            };
            RuneMob s = RuneMob.spawn("rpg:" + SpiritLine.key(el, true), level, path.apply(0L), V.sub(g, path.apply(0L)), fuse + 20, el.equals(SpiritFx.WATER) ? 0.7 : 1.05, true);
            SpiritFx.appear(level, el, path.apply(0L), 1.3);
            if (s == null) continue;
            s.layer("rise", "summon");
            s.hold(switch (el) {
                case SpiritFx.WATER -> "swim";
                case SpiritFx.THUNDER -> "fly";
                case SpiritFx.ICE -> "gallop";
                case SpiritFx.ROCK -> "walk";
                default -> "run";
            });
            s.follow(() -> path.apply(Tasks.now() - t0 + 2), () -> V.sub(path.apply(Tasks.now() - t0 + 3), path.apply(Tasks.now() - t0 + 1)), 1.0, fuse + 2);
            for (int q = 2; q < fuse; q += 3) {
                RuneKit.later(q, () -> {
                    if (s.alive()) SpiritFx.trail(level, el, s.pos(), 1.2);
                });
            }
            RuneKit.later(fuse, s::discard);
        }
        SkillFx.play(level, "block.beacon.activate", g, 1.1, 1.2);
        SkillFx.play(level, "block.amethyst_block.resonate", g, 0.7, 1.6);
        RuneMob[] beast = {null};
        RuneKit.later(fuse, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 b = V.up(g, 3.0);
            for (int i = 0; i < ORDER.size(); i++) {
                String el = ORDER.get(i);
                double a = i * Math.PI * 2 / ORDER.size();
                PhantomFx.burst(level, SpiritFx.lib(el), V.add(b, new Vec3(Math.cos(a), 0.4 * Math.sin(a * 2), Math.sin(a)), 1.5), 1.7, null);
                PhantomFx.embers(level, SpiritFx.lib(el), b, 10, 3.6, 0.5, 24);
            }
            PhantomFx.shock(level, PhantomFx.REAP, g, 9, 1);
            beast[0] = RuneMob.spawn("rpg:spirit_chimera", level, g, dir, stompAt - fuse + 40, scale, true);
            if (beast[0] != null) beast[0].layer("rise", "summon");
            SkillFx.play(level, "entity.generic.explode", g, 0.6, 1.3);
            SkillFx.play(level, "entity.warden.emerge", g, 1.5, 0.8);
        });
        // 포효
        RuneKit.later(roarAt - 4, () -> {
            if (beast[0] != null) beast[0].anim("roar");
            if (RuneKit.sameLife(sp, life)) {
                SkillFx.play(level, "entity.warden.roar", g, 0.9, 1.7);
                SkillFx.play(level, "entity.ravager.roar", g, 0.6, 1.5);
            }
        });
        RuneKit.later(roarAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            double rr = k.num("roarRadius", 7);
            Vec3 mouth = V.add(V.up(g, 1.64 * scale), dir, 1.5 * scale);
            PhantomFx.ringFacing(level, PhantomFx.REAP, mouth, 2.6, dir, 5, 2, null, 0.95);
            RuneKit.later(3, () -> PhantomFx.ringFacing(level, PhantomFx.REAP, V.add(mouth, dir, 1.0), 3.8, dir, 6, 2, null, 0.8));
            PhantomFx.shock(level, PhantomFx.REAP, g, rr * 2.4, 1);
            PhantomFx.shock(level, PhantomFx.REAP, mid, rr * 2.0, 1);
            PhantomFx.dust(level, PhantomFx.REAP, g, 4.5);
            for (LivingEntity e : Kit.around(sp, c, rr, 5)) {
                JobKit.strike(sp, e, j, P, k.num("roar", 12), true, false, life, 0, x -> {
                    JobImpact.hit(sp, e, j, 1.4);
                    if (JobKit.pushable(e)) RuneKit.knock(e, dir, 0.3, 0.3);
                });
            }
        });
        // 다섯 숨결 (breath 동작은 1.3초 — 두 번 이어 틂)
        JobKit.motionLater(sp, k.id() + ":breath", first - 4, life);
        for (int q = first - 7; q < first + gap * (breaths - 1); q += 24) {
            RuneKit.later(q, () -> {
                if (beast[0] != null) beast[0].anim("breath");
            });
        }
        double reach = k.num("breathRange", 12);
        double cone = k.num("cone", 70);
        for (int i = 0; i < breaths; i++) {
            String el = ORDER.get(i % ORDER.size());
            RuneKit.later(Math.max(0, first + gap * i - 3), () -> {
                if (RuneKit.sameLife(sp, life)) breathFx(level, el, V.add(V.up(g, 0.35 * scale), dir, 1.6 * scale), dir, g.y, reach - 1.6 * scale, cone);
            });
            RuneKit.later(first + gap * i, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                Jobs.Job ej = SpiritFx.tint(j, el);
                ElementSystem.with(el, () -> {
                    java.util.Set<LivingEntity> prey = new java.util.LinkedHashSet<>(Kit.around(sp, c, 5, 5));
                    prey.addAll(RuneKit.coneAround(sp, g, dir, reach, cone));
                    for (LivingEntity e : prey) {
                        JobKit.strike(sp, e, ej, P, k.num("breath", 3.2), true, false, life, 0, x -> SpiritFx.hit(sp, e, ej, el, 1.2));
                    }
                });
            });
        }
        // 온몸으로 내리찍음 (stomp 는 튼 뒤 15틱에 닿음)
        JobKit.motionLater(sp, k.id() + ":stomp", stompAt - 10, life);
        RuneKit.later(stompAt - 15, () -> {
            if (beast[0] != null) beast[0].anim("stomp");
            if (RuneKit.sameLife(sp, life)) SkillFx.play(level, "entity.ravager.roar", g, 0.45, 1.5);
        });
        RuneKit.later(stompAt - 12, () -> {
            if (beast[0] != null && beast[0].alive()) beast[0].moveTo(pounce, 9, 1.6, RuneMob.LINEAR, false); // 뛰어듦 (클라이언트의 자리 보간 3틱 앞서)
        });
        RuneKit.later(stompAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            PhantomFx.boom(level, PhantomFx.REAP, V.up(mid, 0.5), R * 0.75, null);
            PhantomFx.crackS(level, PhantomFx.BEAR, mid, R * 1.3);
            for (int i = 0; i < ORDER.size(); i++) {
                String el = ORDER.get(i);
                Vec3 p = SpiritFx.around(level, mid, R * 0.62, i * 72 + 18);
                RuneKit.later(i, () -> SpiritFx.boom(level, el, p, 2.6));
            }
            SkillFx.play(level, "item.mace.smash_ground_heavy", c, 0.5, 1.7);
            SkillFx.play(level, "entity.generic.explode", c, 0.6, 1.2);
            for (LivingEntity e : Kit.around(sp, c, R, 5)) {
                JobKit.strike(sp, e, j, P, k.num("stomp", 28), true, true, life, 0, x -> {
                    JobImpact.hit(sp, e, j, 2.2);
                    if (!JobKit.isBoss(e)) RuneKit.stun(e, (int) k.num("stun", 10), JobKit.core(j), true);
                });
            }
        });
        RuneKit.later(stompAt + 14, () -> {
            RuneMob b = beast[0];
            if (b == null || !b.alive()) return;
            for (String el : ORDER) PhantomFx.embers(level, SpiritFx.lib(el), V.up(b.pos(), 3.5), 8, 2.6, 0.45, 24);
            SkillFx.play(level, "block.beacon.deactivate", b.pos(), 1.2, 1.0);
            b.leave("vanish", 13);
        });
        return true;
    }

    /** 키메라의 숨결 하나 (입 mouth 에서 dir 쪽 len 칸 · cone 도 — 땅 높이 y0): 속성마다 다른 줄기 */
    private static void breathFx(ServerLevel level, String el, Vec3 mouth, Vec3 dir, double y0, double len, double cone) {
        PhantomFx.burst(level, SpiritFx.lib(el), mouth, 1.4, null);
        int n = switch (el) {
            case SpiritFx.WATER -> 3;
            case SpiritFx.THUNDER -> 5;
            case SpiritFx.ROCK -> 7;
            default -> 5;
        };
        for (int i = 0; i < n; i++) {
            double a = n == 1 ? 0 : -cone * 0.42 + cone * 0.84 * i / (n - 1);
            Vec3 d = V.turnY(dir, a);
            double L = len * (0.75 + Kit.rand() * 0.3);
            Vec3 g = V.add(new Vec3(mouth.x, y0, mouth.z), d, L);
            Vec3 to = V.up(SpiritFx.ground(level, g), 0.4);
            switch (el) {
                case SpiritFx.WATER -> {
                    WaterArt.jet(level, mouth, to, 1.25, 0.4, Opt.empty());
                    RuneKit.later(4, () -> WaterArt.splash(level, V.up(to, -0.4), 2.6, 0.5, null));
                }
                case SpiritFx.THUNDER -> {
                    Vec3 mid = V.up(V.lerp(mouth, to, 0.5), (Kit.rand() - 0.4) * 1.6);
                    RuneArt.arc(level, mouth, mid, 0.32, Opt.empty());
                    RuneArt.arc(level, mid, to, 0.32, Opt.empty());
                    RuneKit.later(3, () -> RuneArt.volt(level, V.up(to, -0.3), 1.5, 0.35, Opt.empty()));
                }
                case SpiritFx.ICE -> {
                    JobFx.spell(level, 1, mouth, to, 1.5, 0.22, SpiritFx.glow(el), SpiritFx.core(el));
                    RuneKit.later(4, () -> {
                        RuneProps.iceSpike(level, V.up(to, -0.4), 1.8 + Kit.rand(), 16, Kit.rand() * 360);
                        IceFx.snow(level, to, 10, 0.8, 0.5, 0.05);
                    });
                }
                case SpiritFx.ROCK -> {
                    SpiritFx.shot(level, el, mouth, to, 5, 0.8);
                    RuneKit.later(5, () -> {
                        EarthFx.spike3d(level, V.up(to, -0.4), 0.7 + Kit.rand() * 0.3, 0.1, 0.5, SpiritFx.glow(el));
                        PhantomFx.dust(level, PhantomFx.BEAR, V.up(to, -0.4), 2.0);
                    });
                }
                default -> {
                    SpiritFx.shot(level, el, mouth, to, 5, 1.1);
                    for (int q = 1; q <= 3; q++) {
                        Vec3 p = SpiritFx.ground(level, V.lerp(new Vec3(mouth.x, y0, mouth.z), g, 0.25 + q * 0.25));
                        RuneKit.later(q + 1, () -> PhantomFx.flame(level, PhantomFx.DRAGONL, p, 1.9, 1));
                    }
                }
            }
        }
        switch (el) {
            case SpiritFx.WATER -> SkillFx.play(level, "item.trident.riptide_3", mouth, 1.0, 1.2);
            case SpiritFx.THUNDER -> SkillFx.play(level, "item.trident.thunder", mouth, 1.3, 1.0);
            case SpiritFx.ICE -> SkillFx.play(level, "block.glass.break", mouth, 0.6, 1.4);
            case SpiritFx.ROCK -> SkillFx.play(level, "block.deepslate.break", mouth, 0.5, 1.6);
            default -> SkillFx.play(level, "entity.ghast.shoot", mouth, 0.7, 1.4);
        }
    }
}
