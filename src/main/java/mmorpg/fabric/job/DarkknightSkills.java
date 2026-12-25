package mmorpg.fabric.job;

import mmorpg.core.Jobs;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneProps;
import mmorpg.fabric.rune.Ult;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.Status;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.PBridge;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-25 다크 나이트 — 일식 기사 (사용자 "디크나이트 스킬셋 바꿀거임" · 카드 일식 기사 · 망치 · 체력 소모 남김, jobs.json advance darkknight — 팔라딘의 반전:
 * 성뢰의 빛을 삼키는 검은 태양, 특성 「일식」 JobTraits15): 이클립스 크러시 · 섀도 스텝 · 그래비티 웰 · 블랙 선 · 이클립스 폴. 스킬 id 는 예전 그대로 (강화 · 그림 ·
 * 동작 열쇠 — crunch = 이클립스 크러시 · lunge = 섀도 스텝 · feast = 그래비티 웰 · frenzy = 블랙 선 · ult = 이클립스 폴).
 * 체력을 바치면 ({@link #pay} — JobTraits14.payBlood · 바닥 20%) 일식이 참. 연출 = 2D 그림 (검은 불꽃 · 검은 해 · 불길 부채꼴 · 별의 소용돌이 · 그림자 기둥) + 조각 물체
 * (검은 태양 black_sun — tools/vfx_shapes.py). 화면은 흔들지 않음.
 */
final class DarkknightSkills {
    private DarkknightSkills() {}

    static final double[] VOID = JobTraits15.VOID;
    static final double[] BLOOD = JobTraits15.BLOOD;
    static final double[] CRIMSON = JobTraits15.CRIMSON;
    static final double[] CRIMSON_CORE = JobTraits15.CRIMSON_CORE;
    /** 검은 태양 (조각 물체 — 가운데 쥠 · 코로나 끝까지 지름 약 30px) 의 코로나 결정 · 빛 끝 */
    static final String SUN = "black_sun";
    /** 자주 옮기는 해 (블랙 선 · 그래비티 웰 — 조각 열둘: 틱마다 옮기는 조각 · 패킷을 줄임) */
    static final String SUN_LITE = "black_sun_lite";
    static final double SUN_PX = 30;
    static final double[] SUN_GLOW = {0.95, 0.14, 0.2};
    static final double[] SUN_CORE = {1.0, 0.5, 0.36};
    static final double[] SUN_WHITE = {1.0, 0.86, 0.8};
    private static final double[] DUST = {0.36, 0.3, 0.32};

    static void register() {
        JobSystem.register("darkknight_crunch", DarkknightSkills::crunch);
        JobSystem.register("darkknight_lunge", DarkknightSkills::lunge);
        JobSystem.register("darkknight_feast", DarkknightSkills::feast);
        JobSystem.register("darkknight_frenzy", DarkknightSkills::frenzy);
        JobSystem.register("darkknight_ult", DarkknightSkills::ult);
    }

    /** 체력을 바침 (지금 체력 × frac — 최대 체력 floor 아래로는 안 깎임): 바친 만큼 일식이 참. 바친 체력 */
    static double pay(ServerPlayer sp, Jobs.Job j, double frac) {
        double got = JobTraits14.payBlood(sp, j, frac);
        JobTraits15.eclipseGain(sp, j, got);
        return got;
    }

    private static Vec3 ground(ServerLevel level, Vec3 p, double y) {
        return new Vec3(p.x, RuneKit.groundAt(level, p, y), p.z);
    }

    /** 발 앞 ahead 칸의 땅 */
    private static Vec3 groundAhead(ServerPlayer sp, Vec3 from, Vec3 f, double ahead) {
        return ground(sp.level(), V.add(from, f, ahead), from.y);
    }

    /** 가장 가까운 적 (range 칸 — 없으면 null) */
    private static LivingEntity nearest(ServerPlayer sp, double range) {
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : Kit.around(sp, sp.position(), range, 4)) {
            if (!e.isAlive() || e.isRemoved()) continue;
            double d = e.distanceToSqr(sp);
            if (d < bd) {
                bd = d;
                best = e;
            }
        }
        return best;
    }

    /** 겨눈 땅 (겨눈 적의 발밑 — range 칸, 없으면 앞 ahead 칸) */
    private static Vec3 aimedGround(ServerPlayer sp, double range, double ahead) {
        LivingEntity e = Kit.pickTarget(sp, range, 20);
        Vec3 c = sp.position();
        if (e != null && V.hdist(e.position(), c) <= range + 1) return ground(sp.level(), e.position(), e.getY());
        return groundAhead(sp, c, Kit.facingOf(sp), ahead);
    }

    /** 검은 불꽃 한 무더기 (서 있는 불길 · 검붉은 연기 · 불티): 아래 끝 at · 높이 약 size × 2.4 칸 */
    static void blackFlame(ServerLevel level, Vec3 at, double size, double life, Opt o) {
        JobFx.flame(level, at, size, life, o.with("alpha", o.num("alpha", 0.95)), VOID, BLOOD);
        if (RuneKit.fxQuota("dkFlameSmoke", 10)) JobFx.smoke(level, V.up(at, size * 1.6), size * 0.9, VOID, BLOOD, life + 0.2, Opt.of("dir", V.UP, "speed", 0.6, "alpha",
                0.5));
        SkillFx.sparks(level, V.up(at, size), BLOOD, 3, 2.5);
    }

    /** 맞은 적의 검은 불꽃 (불길 · 불티 · 적을 따라감) */
    private static void burnFx(LivingEntity e, double scale) {
        if (!(e.level() instanceof ServerLevel el)) return;
        Opt o = Opt.of("vel", RuneKit.entVel(e), "alpha", 0.95);
        JobFx.flame(el, e.position(), (0.45 + Kit.bodyPad(e) * 0.3) * scale, 0.45, o, VOID, BLOOD);
        SkillFx.sparks(el, Kit.bodyPoint(e), BLOOD, (int) Math.round(6 * scale), 3);
    }

    /** 검은 태양 회전 (조금씩 굴러감 — 씨앗 · 나이) */
    private static Quaternionf spin(long seed, double t, double rate) {
        return RuneProps.tumble(seed, t, rate);
    }

    // ------------------------------------------------------------ 이클립스 크러시

    /**
     * 이클립스 크러시: 지금 체력 cost 를 바쳐 망치에 검은 불꽃이 붙고 → smashAt 틱에 앞 reach 칸 (arc°) 을 내려찍음 (smash) → 되받아 올려치며 flameAt 틱에 검은 불꽃 물결이
     * 앞 flameReach 칸 (flameArc°) 으로 번짐 (flame · 마법). 그림: 망치의 검은 불길 · 내려찍기 (베기 · 땅의 검붉은 금) · 올려치기 (베기) · 땅을 핥는 불길 부채꼴 · 불기둥
     */
    static boolean crunch(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        pay(sp, j, k.num("cost", 0.1));
        String life = RuneKit.lifeToken(sp);
        ServerLevel level0 = sp.level();
        int smashAt = Math.max(2, (int) k.num("smashAt", 4));
        int flameAt = Math.max(smashAt + 10, (int) k.num("flameAt", 15));
        RuneKit.Hand h = RuneKit.handOf(sp);
        JobFx.flame(level0, V.up(h.hand(), 0.1), 0.3, (flameAt + 2) / 20.0, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp), "alpha", 0.95), VOID, BLOOD);
        SkillFx.play(level0, "item.firecharge.use", sp.position(), 0.6, 0.7);
        RuneKit.later(Math.max(0, smashAt - 2), () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 f = Kit.facingOf(sp);
            JobFx.maulSwing(sp.level(), V.up(groundAhead(sp, sp.position(), f, 1.6), 0.05), 1.9, j, 0.3, JobFx.hide1p(sp));
        });
        RuneKit.later(smashAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 c = sp.position();
            Vec3 f = Kit.facingOf(sp);
            Vec3 g = groundAhead(sp, c, f, 1.6);
            JobFx.slash(sp, j, 2.2, 0.1, 2.0, 95.0, 0.22);
            JobFx.smash(lv, V.up(g, 0.05), 1.5, j, 0.45, Opt.empty());
            RuneKit.glowCrack(lv, g, 1.3, VOID, BLOOD, Opt.of("life", 1.2));
            blackFlame(lv, g, 0.5, 0.5, Opt.empty());
            SkillFx.sparks(lv, V.up(g, 0.2), DUST, 6, 3);
            SkillFx.play(lv, "mace.heavy_smash_ground", g, 0.9, 0.9);
            int[] cnt = {0};
            for (LivingEntity e : RuneKit.coneTargets(sp, k.num("reach", 3.5), k.num("arc", 100), 10)) {
                JobKit.strike(sp, e, j, P, k.num("smash", 1.6), false, false, life, 0, d -> {
                    if (cnt[0]++ >= 6) return;
                    JobImpact.hit(sp, e, j, 1.2);
                    burnFx(e, 0.8);
                });
            }
        });
        // 되받아 올려침 (3틱 앞 — 아래에서 위로 베기 · 바람 소리)
        RuneKit.later(flameAt - 3, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            JobFx.slash(sp, j, 2.0, 0.05, 2.3, 275.0, 0.24);
            SkillFx.play(sp.level(), "entity.player.attack.sweep", sp.position(), 0.6, 0.8);
        });
        RuneKit.later(flameAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 c = sp.position();
            Vec3 f = Kit.facingOf(sp);
            double reach = k.num("flameReach", 5.5);
            double arc = k.num("flameArc", 80);
            // 땅을 핥으며 앞으로 번지는 검은 불길 부채꼴 + 부채 안 불기둥 (가까운 것부터 1틱씩)
            JobFx15.furyWide(lv, V.up(V.add(c, f, 0.5), 0.06), f, reach, arc + 40, 0, 8, 0.75, Opt.of("alpha", 1.0), VOID, BLOOD);
            for (int i = 0; i < 6; i++) {
                double s = 1.8 + (reach - 1.8) * (i / 5.0);
                double side = (i % 2 == 0 ? -1 : 1) * arc * 0.3 * Kit.rand();
                Vec3 p = ground(lv, V.add(c, V.turnY(f, side), s), c.y);
                int at = i / 2;
                RuneKit.later(at, () -> blackFlame(lv, p, 0.45 + 0.08 * (s / reach), 0.55, Opt.empty()));
            }
            JobFx.eclipse(lv, V.up(V.add(c, f, 1.2), 1.2), 0.45, CRIMSON, CRIMSON_CORE, 0.35, JobFx.hide1p(sp));
            SkillFx.play(lv, "entity.blaze.shoot", c, 0.5, 0.9);
            SkillFx.play(lv, "item.firecharge.use", c, 0.7, 0.8);
            int[] cnt = {0};
            for (LivingEntity e : RuneKit.coneTargets(sp, reach, arc, 10)) {
                JobKit.strike(sp, e, j, P, k.num("flame", 2.4), true, false, life, 0, d -> {
                    if (cnt[0]++ >= 6) return;
                    JobImpact.hit(sp, e, j, 1.4);
                    burnFx(e, 1.2);
                    if (JobKit.pushable(e)) RuneKit.knock(e, f, 0.3, 0.2);
                });
            }
        });
        return true;
    }

    // ------------------------------------------------------------ 섀도 스텝

    /**
     * 섀도 스텝: 그림자로 녹아 사라졌다가 (2틱) 겨눈 적 (range 칸 — 없으면 가장 가까운 적 · 앞 fallback 칸) 의 등 뒤 behind 칸에서 그림자 기둥과 함께 솟아 그 적을 보고 →
     * 뛰어올라 slamAt 틱에 망치를 내려찍음 (slam · stun 틱 기절, 보스 제외). 묶였거나 타고 있으면 쓰지 않음
     */
    static boolean lunge(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        if (Status.isRooted(sp) || Kit.ridingAny(sp)) {
            Notify.notify(sp, "§c" + k.name() + " §7— 지금은 움직일 수 없습니다", 30);
            return false;
        }
        ServerLevel level0 = sp.level();
        String life = RuneKit.lifeToken(sp);
        int slamAt = Math.max(6, (int) k.num("slamAt", 8));
        int sink = 2;
        double range = k.num("range", 10);
        LivingEntity e = Kit.pickTarget(sp, range, 20);
        if (e == null) e = nearest(sp, k.num("fallback", 6) + 2);
        Vec3 c0 = sp.position();
        Vec3 f = Kit.facingOf(sp);
        Vec3 land;
        if (e != null) {
            Vec3 to = V.flat(V.sub(e.position(), c0));
            Vec3 u = V.len(to) > 0.1 ? V.unit(to) : f;
            Vec3 s = JobTraits12.beyond(sp, e.position(), u, k.num("behind", 1.4) + Kit.bodyPad(e));
            if (s == null) s = JobTraits12.beyond(sp, e.position(), V.scale(u, -1), 1.0 + Kit.bodyPad(e)); // 등 뒤가 막히면 앞
            land = s != null ? s : c0;
        } else {
            double can = RuneKit.dashDistance(sp, f, k.num("fallback", 6), 0.3, 1.5);
            land = V.add(c0, f, can);
        }
        LivingEntity target = e;
        Vec3 to = land;
        RpgCombat.setSteadfast(sp, slamAt + 3);
        Kit.noFall(sp, slamAt + 30);
        if (target != null) JobFx.target(level0, RuneKit.overHead(target, 0.6), 0.45 + Kit.bodyPad(target) * 0.2, j, V.scale(f, -1), 0, slamAt / 20.0 + 0.1, Opt.of("vel",
                RuneKit.entVel(target)));
        // 녹아 사라짐: 발밑에서 솟는 검붉은 연기 · 그림자 기둥 (내려앉음) · 작은 검은 해
        JobFx.smoke(level0, V.up(c0, 0.6), 1.2, VOID, BLOOD, 0.6, Opt.of("alpha", 0.75, "dir", V.UP, "speed", 0.6));
        JobFx15.cinder(level0, c0, 2.4, 5, 3, 0.3, false, Opt.of("alpha", 0.9), VOID, BLOOD);
        JobFx.eclipse(level0, V.up(c0, 1.1), 0.5, CRIMSON, CRIMSON_CORE, 0.3, JobFx.hide1p(sp));
        SkillFx.play(level0, "entity.illusioner.mirror_move", c0, 0.6, 0.9);
        SkillFx.play(level0, "block.respawn_anchor.deplete", c0, 1.2, 0.5);
        RuneKit.later(sink, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 from = sp.position();
            Vec3 face = target != null && target.isAlive() ? V.flat(V.sub(target.position(), to)) : f;
            if (V.len(face) < 0.1) face = f;
            Vec3 fu = V.unit(face);
            float yaw = (float) Math.toDegrees(Math.atan2(-fu.x, fu.z));
            boolean moved = V.hdist(to, from) <= 0.3 || Kit.moveTo(sp, to, yaw, sp.getXRot());
            Vec3 at = moved ? to : from;
            // 지나간 그림자 줄 · 솟는 그림자 기둥 (불씨 기둥 — 검붉은) · 연기
            JobFx.line(lv, V.up(from, 0.9), V.up(at, 0.9), CRIMSON, CRIMSON_CORE, 0.3, Opt.of("alpha", 0.8));
            JobFx15.cinder(lv, at, 2.6, 0, 3, 0.25, false, Opt.of("alpha", 0.95), VOID, BLOOD);
            JobFx.smoke(lv, V.up(at, 0.5), 1.1, VOID, BLOOD, 0.6, Opt.of("alpha", 0.7, "dir", V.UP, "speed", 0.8));
            SkillFx.sparks(lv, V.up(at, 0.8), BLOOD, 8, 3);
            SkillFx.play(lv, "entity.illusioner.mirror_move", at, 0.5, 1.0);
            JobMove.run(sp, JobMove.hop(0, Math.max(2, slamAt - sink - 1), p -> p, k.num("hop", 1.0)));
        });
        RuneKit.later(Math.max(sink + 1, slamAt - 2), () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 ff = Kit.facingOf(sp);
            JobFx.maulSwing(sp.level(), V.up(groundAhead(sp, sp.position(), ff, 1.3), 0.05), 1.9, j, 0.3, JobFx.hide1p(sp));
        });
        RuneKit.later(slamAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 c = sp.position();
            Vec3 ff = Kit.facingOf(sp);
            LivingEntity x = target != null && target.isAlive() && !target.isRemoved() && target.distanceTo(sp) <= 3.4 + Kit.bodyPad(target) ? target
                    : firstFront(sp, 2.8, 100);
            Vec3 g = x != null ? ground(lv, x.position(), x.getY()) : groundAhead(sp, c, ff, 1.3);
            JobFx.slash(sp, j, 2.0, 0.15, 2.1, 95.0, 0.22);
            JobFx.smash(lv, V.up(g, 0.05), 1.8, j, 0.5, Opt.empty());
            RuneKit.glowCrack(lv, g, 1.6, VOID, BLOOD, Opt.of("life", 1.4));
            JobFx.eclipse(lv, V.up(g, 1.0), 0.75, CRIMSON, CRIMSON_CORE, 0.45, Opt.empty());
            RuneKit.novaRing(lv, g, 0.6, 2.2, CRIMSON, CRIMSON_CORE, Opt.of("life", 0.4));
            PhantomFx.rocks(lv, V.up(g, 0.3), 5, 4.0, 0.16);
            SkillFx.sparks(lv, V.up(g, 0.4), BLOOD, 12, 5);
            SkillFx.play(lv, "mace.heavy_smash_ground", g, 0.8, 1.0);
            SkillFx.play(lv, "entity.warden.attack_impact", g, 0.8, 0.8);
            if (x == null) return;
            JobKit.strike(sp, x, j, P, k.num("slam", 2.4), false, false, life, 0, d -> {
                JobImpact.hit(sp, x, j, 1.6);
                burnFx(x, 1.1);
                JobTraits4.stun(x, j, JobUpgrades.ticks(sp, k, "stun", (int) k.num("stun", 10)));
            });
        });
        return true;
    }

    /** 앞 reach 칸 · arc° 의 가장 가까운 적 (없으면 null) */
    private static LivingEntity firstFront(ServerPlayer sp, double reach, double arc) {
        var cone = RuneKit.coneTargets(sp, reach, arc, 4);
        return cone.isEmpty() ? null : cone.get(0);
    }

    // ------------------------------------------------------------ 그래비티 웰

    /**
     * 그래비티 웰: 지금 체력 cost 를 바쳐 망치로 땅을 짓누르면 겨눈 곳 (range 칸 — 없으면 앞 ahead 칸) 에 중력장이 열림 (작은 검은 태양이 떠 돎 · 땅의 검붉은 소용돌이) →
     * pullAt 틱부터 every 틱마다 pulls 번 둘레 radius 칸 적을 가운데로 끌어당기며 짓누름 (pull · 마법) → crushAt 틱에 검은 태양이 내려앉아 둘레 core 칸을 짓뭉갬 (crush ·
     * 큰 숫자)
     */
    static boolean feast(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        pay(sp, j, k.num("cost", 0.15));
        String life = RuneKit.lifeToken(sp);
        ServerLevel level0 = sp.level();
        Vec3 c0 = sp.position();
        Vec3 f0 = Kit.facingOf(sp);
        Vec3 center = aimedGround(sp, k.num("range", 8), k.num("ahead", 4));
        int pullAt = Math.max(2, (int) k.num("pullAt", 6));
        int every = Math.max(10, (int) k.num("every", 10));
        int pulls = Math.max(1, (int) k.num("pulls", 3));
        int crushAt = Math.max(pullAt + every * (pulls - 1) + 10, (int) k.num("crushAt", 38));
        double r = k.num("radius", 6);
        RpgCombat.setSteadfast(sp, 8);
        // 짓누름: 내 앞 땅의 망치 · 겨눈 곳까지 땅을 가르는 검붉은 줄
        Vec3 g0 = groundAhead(sp, c0, f0, 1.2);
        JobFx.smash(level0, V.up(g0, 0.05), 1.3, j, 0.45, Opt.empty());
        RuneKit.glowCrack(level0, g0, 1.1, VOID, BLOOD, Opt.of("life", 1.0));
        JobFx.line(level0, V.up(g0, 0.1), V.up(center, 0.1), CRIMSON, CRIMSON_CORE, 0.35, Opt.of("alpha", 0.85));
        SkillFx.play(level0, "mace.heavy_smash_ground", g0, 0.7, 0.8);
        SkillFx.play(level0, "block.respawn_anchor.charge", center, 0.5, 0.9);
        // 땅의 중력장: 별의 소용돌이 (펼쳐짐 → 이어 돎 → crushAt − 4 부터 조여 듦) · 검붉은 금
        JobFx.galaxy(level0, center, r, 0, 2, 0.3, false, Opt.of("alpha", 0.95), VOID, BLOOD);
        RuneKit.later(5, () -> {
            if (RuneKit.sameLife(sp, life)) JobFx.galaxy(sp.level(), center, r, 2, 4, (crushAt - 9) / 20.0, true, Opt.of("alpha", 0.95, "spinRate", -90.0), VOID, BLOOD);
        });
        RuneKit.later(crushAt - 4, () -> {
            if (RuneKit.sameLife(sp, life)) JobFx.galaxy(sp.level(), center, r, 6, 2, 0.25, false, Opt.of("alpha", 1.0), VOID, BLOOD);
        });
        RuneKit.glowCrack(level0, center, r * 0.55, VOID, BLOOD, Opt.of("life", crushAt / 20.0 + 0.3, "v", 1.0));
        // 떠 도는 작은 검은 태양 (2칸 위 — 지름 1.6칸): 커지며 나타남 → 끌어당길 때마다 움찔 커짐 → crushAt 에 내려앉아 부서짐
        WellSun sun = new WellSun(sp, life, center, crushAt);
        for (int i = 0; i < pulls; i++) {
            int ii = i;
            RuneKit.later(pullAt + every * i, () -> {
                if (RuneKit.sameLife(sp, life)) wellPull(sp, j, k, P, center, r, ii, sun, life);
            });
        }
        RuneKit.later(crushAt, () -> {
            if (RuneKit.sameLife(sp, life)) wellCrush(sp, j, k, P, center, sun, life);
            else sun.end(false);
        });
        return true;
    }

    /** 끌어당김 한 번: 바깥에서 가운데로 조여 드는 고리 · 적에서 태양으로 빨려 드는 검붉은 혼, 둘레 r 칸 적을 끌어당기며 짓누름 (pull · 마법) */
    private static void wellPull(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P, Vec3 center, double r, int i, WellSun sun, String life) {
        ServerLevel level = sp.level();
        JobFx.ring(level, V.up(center, 0.08), r, j, true, 0.45, Opt.of("alpha", 0.85));
        RuneKit.novaRing(level, center, r, -0.7, VOID, BLOOD, Opt.of("life", 0.4, "alpha", 0.8));
        sun.pulse(i);
        SkillFx.play(level, "entity.warden.heartbeat", center, 0.7 + i * 0.1, 1.0);
        SkillFx.play(level, "block.respawn_anchor.charge", center, 0.6 + i * 0.1, 0.5);
        int[] cnt = {0};
        for (LivingEntity e : Kit.around(sp, center, r, 3)) {
            if (JobKit.pushable(e) && V.hdist(e.position(), center) > 1.0) JobKit.reel(sp, e, () -> center, 1.6, 5, 0.9, life);
            JobKit.strike(sp, e, j, P, k.num("pull", 0.8), true, false, life, 0, d -> {
                if (cnt[0]++ >= 6 || !(e.level() instanceof ServerLevel el)) return;
                JobFx.soulFly(el, Kit.bodyPoint(e), sun.pos(), 10, 0.16, CRIMSON, CRIMSON_CORE, Opt.empty());
                SkillFx.sparks(el, Kit.bodyPoint(e), BLOOD, 4, 2);
            });
        }
    }

    /** 짓뭉갬: 검은 태양이 내려앉아 부서짐 (검은 해 번쩍 · 망치 자국 · 검붉은 금 · 충격 고리 · 돌 조각 · 불기둥), 둘레 core 칸 (crush · 큰 숫자) */
    private static void wellCrush(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P, Vec3 center, WellSun sun, String life) {
        ServerLevel level = sp.level();
        double core = k.num("core", 3);
        sun.end(true);
        JobFx.eclipse(level, V.up(center, 1.0), 1.4, CRIMSON, CRIMSON_CORE, 0.55, Opt.empty());
        JobFx.smash(level, V.up(center, 0.05), core, j, 0.55, Opt.empty());
        RuneKit.glowCrack(level, center, core, VOID, BLOOD, Opt.of("life", 1.6));
        RuneKit.novaRing(level, center, 0.8, core / 0.8 - 1, CRIMSON, CRIMSON_CORE, Opt.of("life", 0.45));
        PhantomFx.rocks(level, V.up(center, 0.3), 10, 5.0, 0.2);
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2 * i / 6 + Kit.rand() * 0.4;
            Vec3 p = ground(level, V.add(center, new Vec3(Math.cos(a), 0, Math.sin(a)), core * 0.7), center.y);
            blackFlame(level, p, 0.5, 0.6, Opt.empty());
        }
        SkillFx.sparks(level, V.up(center, 0.6), BLOOD, 18, 6);
        SkillFx.play(level, "mace.heavy_smash_ground", center, 0.6, 1.0);
        SkillFx.play(level, "entity.generic.explode", center, 0.6, 0.8);
        int[] cnt = {0};
        for (LivingEntity e : Kit.around(sp, center, core, 3)) {
            JobKit.strike(sp, e, j, P, k.num("crush", 4.8), false, true, life, 0, d -> {
                if (cnt[0]++ >= 6) return;
                JobImpact.hit(sp, e, j, 1.7);
                burnFx(e, 1.3);
            });
        }
    }

    /** 그래비티 웰의 작은 검은 태양 (2칸 위에 떠 돎 — 지름 1.6칸) */
    static final class WellSun {
        final ServerPlayer sp;
        final String life;
        final Vec3 at;
        final Vfx.Fx fx;
        final Vfx.Group g;
        final double cs;
        final long seed = (long) (Math.random() * 1e9);
        double grow = 1;
        boolean done;

        WellSun(ServerPlayer sp, String life, Vec3 center, int end) {
            this.sp = sp;
            this.life = life;
            this.at = V.up(center, 2.0);
            this.cs = RuneProps.scaleFor(1.6, SUN_PX);
            this.fx = RuneProps.fx(sp.level(), at, end + 20);
            this.g = RuneProps.shape(fx, SUN_LITE, at, spin(seed, 0, 6), cs * 0.1, SUN_GLOW, SUN_CORE);
            fx.on(1, () -> g.to(at, spin(seed, 6, 6), cs, 6));
            // 4틱마다 (보간 4틱 — 조각 열둘을 틱마다 옮기면 패킷이 많음)
            fx.each(8, end, 4, t -> {
                if (done) return;
                if (!RuneKit.sameLife(sp, life)) {
                    end(false);
                    return;
                }
                g.to(V.up(at, 0.08 * Math.sin(t * 0.2)), spin(seed, t + 4, 6), cs * grow, 4);
                if (t % 8 == 0) JobFx.smoke(sp.level(), at, 0.7, VOID, BLOOD, 0.5, Opt.of("alpha", 0.45, "dir", V.UP, "speed", 0.3));
            });
        }

        Vec3 pos() {
            return at;
        }

        /** 끌어당길 때 (i 번째): 움찔 커졌다 돌아옴 · 조금씩 커짐 */
        void pulse(int i) {
            if (done) return;
            grow = 1 + 0.12 * (i + 1);
            g.to(at, null, cs * (grow + 0.2), 2);
            SkillFx.sparks(sp.level(), at, BLOOD, 8, 3);
        }

        /** 내려앉아 부서짐 (crush) 또는 조용히 지움 */
        void end(boolean crush) {
            if (done) return;
            done = true;
            if (crush) {
                Vec3 down = V.up(at, -1.6);
                g.tint(SUN_GLOW, SUN_WHITE);
                g.to(down, null, cs * grow * 1.4, 2);
                fx.on(fx.age() + 2, () -> g.to(down, null, cs * 0.05, 5));
                fx.on(fx.age() + 8, g::remove);
            } else {
                g.to(at, null, cs * 0.05, 5);
                fx.on(fx.age() + 6, g::remove);
            }
            fx.on(fx.age() + 10, fx::end);
        }
    }

    // ------------------------------------------------------------ 블랙 선

    /**
     * 블랙 선: dur 틱 태세 — 지금 체력 cost 를 바쳐 (바닥 20%) 망치를 치켜들면 머리 위에 검은 태양이 떠오름 (조각 물체 — 나를 따라감 · 1인칭에서는 숨김). 망치 평타에 검은 불꽃
     * (평타 + 위력 × flame — JobTraits15) · 준 피해 × steal 흡혈 · 밀려나지 않음
     */
    static boolean frenzy(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        int dur = JobUpgrades.ticks(sp, k, "dur", 200); // 0.31.0 강화: 지속
        pay(sp, j, k.num("cost", 0.5));
        JobTraits.startStance(sp, k, dur);
        RpgCombat.setSteadfast(sp, dur);
        ServerLevel level = sp.level();
        Vec3 c = sp.position();
        String life = RuneKit.lifeToken(sp);
        RuneKit.Hand h = RuneKit.handOf(sp);
        JobFx.flame(level, V.up(h.hand(), 0.1), 0.4, 0.6, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp)), VOID, BLOOD);
        JobFx.smoke(level, V.up(c, 0.4), 1.6, VOID, BLOOD, 0.9, Opt.of("alpha", 0.6, "dir", V.UP, "speed", 0.7));
        RuneKit.novaRing(level, c, 0.6, 3.5, CRIMSON, CRIMSON_CORE, Opt.of("life", 0.5));
        JobFx.eyeRing(sp, j, 2.4, 1.0, 0.5);
        RuneKit.selfCue(sp, CRIMSON, CRIMSON_CORE, false);
        JobTraits15.setSun(sp, new Sun(sp, life, dur));
        SkillFx.play(level, "block.respawn_anchor.set_spawn", c, 0.6, 0.8);
        SkillFx.play(level, "entity.warden.sonic_charge", c, 1.2, 0.5);
        return true;
    }

    /**
     * 블랙 선의 머리 위 검은 태양 (지름 1.2칸): 망치에서 솟아 (8틱) 머리 위 1.5칸에 떠 나를 따라 돎 (1틱마다) · 일렁이는 코로나 (2D 검은 해 — 3인칭) · 떨어지는 핏빛 불티 →
     * 태세가 끝나면 (JobTraits15.stanceEnded) 터지며 사라짐. 쓴 사람의 1인칭에서는 숨김 (화면 위를 가리지 않게)
     */
    static final class Sun {
        static final double HIGH = 1.5;
        final ServerPlayer sp;
        final String life;
        final Vfx.Fx fx;
        final Vfx.Group g;
        final double cs;
        final long seed = (long) (Math.random() * 1e9);
        boolean done;

        Sun(ServerPlayer sp, String life, int dur) {
            this.sp = sp;
            this.life = life;
            this.cs = RuneProps.scaleFor(1.2, SUN_PX);
            int owner = sp.getId();
            this.fx = Vfx.at(sp.level(), top(), dur + 40, p -> !(p.getId() == owner && !PBridge.thirdPersonOf(p)));
            RuneKit.Hand h = RuneKit.handOf(sp);
            this.g = RuneProps.shape(fx, SUN_LITE, V.up(h.hand(), 0.3), spin(seed, 0, 4), cs * 0.15, SUN_GLOW, SUN_CORE);
            // 2틱마다 따라감 (보간 2틱 — 틱마다면 조각마다 패킷이 열 초 내내)
            fx.each(2, dur + 30, 2, t -> {
                if (done) return;
                if (!RuneKit.sameLife(sp, life) || t > 8 && !JobTraits.stanceOn(sp, JobTraits15.FRENZY)) {
                    end(t > 8);
                    return;
                }
                double u = Math.min(1, t / 8.0);
                Vec3 hand = V.up(RuneKit.handOf(sp).hand(), 0.3);
                Vec3 p = u < 1 ? V.lerp(hand, top(), 1 - (1 - u) * (1 - u)) : V.up(top(), 0.06 * Math.sin(t * 0.12));
                g.to(p, spin(seed, t, 4), cs * (0.15 + 0.85 * u), 2);
                if (t % 8 == 0 && u >= 1) {
                    ServerLevel lv = sp.level();
                    JobFx.cells(lv, "jeclipse", JobFx.ECLIPSE, 4, 4, p, 0.45, 8, true, Opt.of("size", 0.62, "vel", RuneKit.bodyVel(sp), "solo", 95.0, "owner", (double) sp
                            .getId(), "view", 1.0, "fade", 0.05, "phase", (t * 8 / 20.0) % 4), CRIMSON, CRIMSON_CORE);
                    SkillFx.fx(lv, "rpg:arrow_spark", V.up(p, -0.4), Opt.of("dir", V.DOWN, "speed", 1.2, "size", 0.12, "grow", 0.6, "life", 0.45, "color", BLOOD,
                            "alpha", 0.95));
                }
            });
        }

        private Vec3 top() {
            return V.up(sp.position(), sp.getBbHeight() + HIGH);
        }

        /** 터지며 사라짐 (burst) 또는 조용히 지움 */
        void end(boolean burst) {
            if (done) return;
            done = true;
            Vec3 at = g.pos();
            if (burst) {
                ServerLevel lv = sp.level();
                g.tint(SUN_GLOW, SUN_WHITE);
                g.to(at, null, cs * 1.5, 3);
                fx.on(fx.age() + 3, () -> g.to(at, null, cs * 0.05, 5));
                JobFx.eclipse(lv, at, 0.8, CRIMSON, CRIMSON_CORE, 0.4, Opt.empty());
                SkillFx.sparks(lv, at, BLOOD, 14, 4);
                fx.on(fx.age() + 9, g::remove);
            } else {
                g.to(at, null, cs * 0.05, 4);
                fx.on(fx.age() + 5, g::remove);
            }
            fx.on(fx.age() + 11, fx::end);
        }
    }

    // ------------------------------------------------------------ 이클립스 폴

    /**
     * 이클립스 폴: 일식을 모두 써서 (위력 × (1 + gaugeAmp × 일식 ÷ 100)) 망치를 하늘로 치켜들면 해가 가려지고 하늘이 검게 물듦 (rpg:ult_eclipse) → 겨눈 곳 (range 칸 —
     * 없으면 앞 ahead 칸) 하늘 높이에서 거대한 검은 태양 (조각 물체 — 지름 5칸) 이 나타나 내려오며 둘레 pullRadius 칸 적을 끌어당김 → fallAt 틱에 땅에 닿아 둘레 core 칸
     * (fall · stun 틱 기절, 보스 제외) → 부풀어 오르며 둘레에 검은 불기둥이 솟고 → novaAt 틱에 검은 불꽃이 터져 둘레 radius 칸 (nova · 큰 숫자)
     */
    static boolean ult(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        String life = RuneKit.lifeToken(sp);
        ServerLevel level0 = sp.level();
        Vec3 c0 = sp.position();
        double gauge = JobTraits15.takeEclipse(sp);
        double amp = 1 + k.num("gaugeAmp", 0.3) * gauge / 100;
        double PP = P * amp;
        Vec3 center = aimedGround(sp, k.num("range", 12), k.num("ahead", 5));
        int fallAt = Math.max(16, (int) k.num("fallAt", 30));
        int novaAt = Math.max(fallAt + 10, (int) k.num("novaAt", 46));
        double radius = k.num("radius", 7);
        Ult.sky(level0, c0, "rpg:ult_eclipse", novaAt + 30);
        RpgCombat.setSteadfast(sp, novaAt + 4);
        JobFx.eyeRing(sp, j, 2.4, 1.1, 0.5);
        JobFx.aura(sp, CRIMSON, CRIMSON_CORE, 3.0, 0.9, 0.9);
        SkillFx.play(level0, "block.beacon.deactivate", c0, 0.5, 1.0);
        SkillFx.play(level0, "entity.warden.sonic_charge", c0, 0.7, 0.7);
        // 치켜든 망치 끝에서 하늘로 오르는 검붉은 혼 (일식이 있으면 어깨의 검은 해도 하늘로)
        RuneKit.Hand h = RuneKit.handOf(sp);
        Vec3 sky = V.up(center, 15);
        for (int i = 0; i < 3 + (int) Math.round(gauge / 25); i++) {
            int ii = i;
            RuneKit.later(i * 2, () -> {
                if (RuneKit.sameLife(sp, life)) JobFx.soulFly(sp.level(), ii == 0 && gauge > 0 ? JobTraits15.shoulder(sp) : V.up(RuneKit.handOf(sp).hand(), 0.6), sky, 18,
                        0.22, CRIMSON, CRIMSON_CORE, Opt.empty());
            });
        }
        JobFx.flame(level0, V.up(h.hand(), 0.2), 0.45, 0.8, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp)), VOID, BLOOD);
        if (gauge > 0) JobSystem.note(sp, "§4일식 " + Math.round(gauge) + " §7— 이클립스 폴 +" + Math.round((amp - 1) * 100) + "%");
        BigSun sun = new BigSun(sp, life, center, fallAt, novaAt);
        // 땅: 커지는 그림자 (검붉은 고리) · 내려오는 동안 끌어당김 (6틱마다)
        for (int t = 4; t < fallAt; t += 6) {
            int tt = t;
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel lv = sp.level();
                double u = tt / (double) fallAt;
                JobFx.halo(lv, V.up(center, 0.06), radius * (0.4 + 0.6 * u), CRIMSON, CRIMSON_CORE, 0.45, Opt.of("alpha", 0.6 + 0.3 * u));
                if (tt >= 10) {
                    for (LivingEntity e : Kit.around(sp, center, k.num("pullRadius", 9), 4)) {
                        if (JobKit.pushable(e) && V.hdist(e.position(), center) > 2.0) JobKit.reel(sp, e, () -> center, 1.2, 5, 1.8, life);
                    }
                }
                if (tt % 12 == 10) SkillFx.play(lv, "entity.warden.heartbeat", center, 0.6, 1.0);
            });
        }
        JobKit.motionLater(sp, "darkknight_ult:slam", fallAt - 6, life);
        RuneKit.later(fallAt, () -> {
            if (RuneKit.sameLife(sp, life)) eclipseFall(sp, j, k, PP, center, sun, life);
        });
        // 부풀어 오름: 둘레에 솟는 검은 불기둥 · 검붉은 금이 번짐
        for (int t = fallAt + 3; t < novaAt; t += 3) {
            int tt = t;
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel lv = sp.level();
                double u = (tt - fallAt) / (double) (novaAt - fallAt);
                for (int i = 0; i < 2; i++) {
                    double a = Kit.rand() * Math.PI * 2;
                    double d = radius * (0.35 + 0.6 * Math.sqrt(Kit.rand()));
                    blackFlame(lv, ground(lv, V.add(center, new Vec3(Math.cos(a), 0, Math.sin(a)), d), center.y), 0.5 + 0.4 * u, 0.6, Opt.empty());
                }
                if (tt % 6 == 0) RuneKit.glowCrack(lv, center, radius * (0.5 + 0.4 * u), VOID, BLOOD, Opt.of("life", 0.8, "v", (double) (tt / 6 % 2)));
            });
        }
        JobKit.motionLater(sp, "darkknight_ult:nova", novaAt - 4, life);
        RuneKit.later(novaAt, () -> {
            if (RuneKit.sameLife(sp, life)) eclipseNova(sp, j, k, PP, center, radius, sun, life);
            else sun.end(false);
        });
        return true;
    }

    /** 땅에 닿음: 망치 자국 · 검붉은 금 · 충격 고리 · 돌 조각 · 검은 해 번쩍, 둘레 core 칸 (fall · 기절) */
    private static void eclipseFall(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P, Vec3 center, BigSun sun, String life) {
        ServerLevel level = sp.level();
        double core = k.num("core", 4);
        sun.land();
        JobFx.smash(level, V.up(center, 0.05), core, j, 0.6, Opt.empty());
        RuneKit.glowCrack(level, center, core, VOID, BLOOD, Opt.of("life", 2.0));
        RuneKit.novaRing(level, center, 1.0, core / 1.0 - 1, CRIMSON, CRIMSON_CORE, Opt.of("life", 0.5));
        PhantomFx.rocks(level, V.up(center, 0.3), 12, 5.5, 0.22);
        SkillFx.sparks(level, V.up(center, 0.5), BLOOD, 20, 6);
        SkillFx.play(level, "mace.heavy_smash_ground", center, 0.5, 1.0);
        SkillFx.play(level, "entity.generic.explode", center, 0.5, 0.9);
        int stun = JobUpgrades.ticks(sp, k, "stun", (int) k.num("stun", 20));
        int[] cnt = {0};
        for (LivingEntity e : Kit.around(sp, center, core, 4)) {
            JobKit.strike(sp, e, j, P, k.num("fall", 8), false, false, life, 0, d -> {
                JobTraits4.stun(e, j, stun);
                if (cnt[0]++ < 6) {
                    JobImpact.hit(sp, e, j, 1.6);
                    burnFx(e, 1.2);
                }
            });
        }
    }

    /** 검은 불꽃이 터짐: 검은 태양이 부풀어 터짐 · 큰 검은 해 · 불길 부채꼴 넷 · 충격 고리 둘 · 화면 번쩍 (검붉은) · 빛기둥, 둘레 radius 칸 (nova · 큰 숫자) */
    private static void eclipseNova(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P, Vec3 center, double radius, BigSun sun, String life) {
        ServerLevel level = sp.level();
        Vec3 mid = sun.pos();
        sun.end(true);
        JobFx.eclipse(level, mid, 3.2, CRIMSON, CRIMSON_CORE, 0.9, Opt.empty());
        JobFx.burst(level, mid, 3.0, CRIMSON, CRIMSON_CORE, 0.45, Opt.empty());
        for (int i = 0; i < 4; i++) {
            Vec3 d = new Vec3(Math.cos(Math.PI / 2 * i + 0.4), 0, Math.sin(Math.PI / 2 * i + 0.4));
            JobFx15.fury(level, V.up(center, 0.08), d, radius, 0, 8, 0.8, Opt.of("alpha", 1.0), VOID, BLOOD);
        }
        RuneKit.novaRing(level, center, 1.2, radius / 1.2 - 1, CRIMSON, CRIMSON_CORE, Opt.of("life", 0.55));
        RuneKit.novaRing(level, mid, 1.0, 3.5, CRIMSON, CRIMSON_CORE, Opt.of("life", 0.5, "dir", V.unit(V.flat(V.sub(sp.position(), center)))));
        Ult.flash(level, center, CRIMSON, Opt.of("time", new double[] {0.03, 0.05, 0.4}), sp);
        RuneKit.godRays(sp, level, center, radius * 0.6, 8, CRIMSON, CRIMSON_CORE, Opt.of("h", 12.0, "life", 0.9, "alpha", 0.8, "skipNear", true));
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8;
            blackFlame(level, ground(level, V.add(center, new Vec3(Math.cos(a), 0, Math.sin(a)), radius * 0.75), center.y), 0.8, 0.8, Opt.empty());
        }
        PhantomFx.rocks(level, V.up(center, 0.4), 16, 6.5, 0.24);
        JobFx.smoke(level, V.up(center, 1.0), 3.0, VOID, BLOOD, 1.2, Opt.of("alpha", 0.6, "dir", V.UP, "speed", 0.8));
        SkillFx.sparks(level, mid, BLOOD, 30, 8);
        SkillFx.play(level, "entity.generic.explode", center, 0.6, 1.0);
        SkillFx.play(level, "entity.warden.sonic_boom", center, 0.7, 0.8);
        SkillFx.play(level, "block.respawn_anchor.deplete", center, 0.5, 1.0);
        int[] cnt = {0};
        for (LivingEntity e : Kit.around(sp, center, radius, 4)) {
            JobKit.strike(sp, e, j, P, k.num("nova", 24), true, true, life, 0, d -> {
                if (JobKit.pushable(e)) RuneKit.knock(e, V.sub(e.position(), center), 0.5, 0.4);
                if (cnt[0]++ < 6) {
                    JobImpact.hit(sp, e, j, 2.0);
                    burnFx(e, 1.5);
                }
            });
        }
    }

    /**
     * 이클립스 폴의 거대한 검은 태양 (지름 5칸): 하늘 높이 (15칸) 에서 커지며 나타나 (10틱) → fallAt 까지 내려와 땅 위 2.6칸에 닿음 (빨라짐) → 부풀며 떪 → novaAt 에 터짐
     */
    static final class BigSun {
        final ServerPlayer sp;
        final String life;
        final Vec3 center;
        final Vfx.Fx fx;
        final Vfx.Group g;
        final double cs;
        final int fallAt;
        final int novaAt;
        final long seed = (long) (Math.random() * 1e9);
        Vec3 now;
        double grow = 1;
        boolean done;

        BigSun(ServerPlayer sp, String life, Vec3 center, int fallAt, int novaAt) {
            this.sp = sp;
            this.life = life;
            this.center = center;
            this.fallAt = fallAt;
            this.novaAt = novaAt;
            this.cs = RuneProps.scaleFor(5.0, SUN_PX);
            Vec3 high = V.up(center, 15);
            this.now = high;
            this.fx = RuneProps.fx(sp.level(), center, novaAt + 30);
            this.g = RuneProps.shape(fx, SUN, high, spin(seed, 0, 2), cs * 0.1, SUN_GLOW, SUN_CORE);
            fx.on(1, () -> g.to(high, spin(seed, 10, 2), cs, 10));
            Vec3 low = V.up(center, 2.6);
            // 내려옴 (천천히 → 빠르게 — 세 마디 보간: 조각 서른둘을 틱마다 옮기지 않게): 10 → 20 (12%) · 20 → 26 (51%) · 26 → fallAt (땅 위 2.6칸)
            int f0 = 10, f1 = 10 + (fallAt - 10) / 2, f2 = 10 + (fallAt - 10) * 4 / 5;
            Vec3 m1 = V.lerp(high, low, 0.125);
            Vec3 m2 = V.lerp(high, low, 0.512);
            fx.on(f0 + 1, () -> {
                if (!done) g.to(m1, spin(seed, f1, 3), cs, f1 - f0);
            });
            fx.on(f1, () -> {
                if (!done) g.to(m2, spin(seed, f2, 5), cs, f2 - f1);
            });
            fx.on(f2, () -> {
                if (!done) g.to(low, spin(seed, fallAt, 8), cs, fallAt - f2);
            });
            fx.each(11, fallAt, 3, t -> {
                if (done) return;
                if (!RuneKit.sameLife(sp, life)) {
                    end(false);
                    return;
                }
                double u = (t - 10) / (double) Math.max(1, fallAt - 10);
                now = V.lerp(high, low, u * u * u);
                ServerLevel lv = sp.level();
                JobFx.smoke(lv, now, 2.2, VOID, BLOOD, 0.6, Opt.of("alpha", 0.5, "dir", V.UP, "speed", 0.4));
                SkillFx.fx(lv, "rpg:arrow_spark", V.add(now, new Vec3(Kit.rand() - 0.5, -1.0, Kit.rand() - 0.5), 2), Opt.of("dir", V.DOWN, "speed", 3.0, "size", 0.2,
                        "grow", 0.5, "life", 0.6, "color", BLOOD, "alpha", 0.95));
            });
            // 부풀며 떪 (2틱마다)
            fx.each(fallAt + 1, novaAt + 2, 2, t -> {
                if (done) return;
                if (!RuneKit.sameLife(sp, life)) {
                    end(false);
                    return;
                }
                double u = (t - fallAt) / (double) Math.max(1, novaAt - fallAt);
                grow = 1 + 0.45 * u;
                Vec3 shake = new Vec3((Kit.rand() - 0.5) * 0.12 * u, (Kit.rand() - 0.5) * 0.12 * u, (Kit.rand() - 0.5) * 0.12 * u);
                now = V.add(low, shake);
                g.to(now, spin(seed, t, 8 + 10 * u), cs * grow, 2);
                if (t % 4 == 0) JobFx.smoke(sp.level(), now, 2.6, VOID, BLOOD, 0.5, Opt.of("alpha", 0.55, "dir", V.UP, "speed", 0.6));
            });
        }

        Vec3 pos() {
            return now;
        }

        /** 땅에 닿음: 붉게 달아오름 */
        void land() {
            if (done) return;
            g.tint(SUN_GLOW, SUN_WHITE);
            fx.on(fx.age() + 4, () -> {
                if (!done) g.tint(SUN_GLOW, SUN_CORE);
            });
        }

        /** 터짐 (크게 부풀며 사라짐) 또는 조용히 지움 */
        void end(boolean burst) {
            if (done) return;
            done = true;
            Vec3 at = now;
            if (burst) {
                g.tint(SUN_WHITE, SUN_WHITE);
                g.to(at, null, cs * grow * 1.5, 3);
                fx.on(fx.age() + 3, () -> g.to(at, null, cs * 0.05, 6));
                fx.on(fx.age() + 10, g::remove);
            } else {
                g.to(at, null, cs * 0.05, 6);
                fx.on(fx.age() + 7, g::remove);
            }
            fx.on(fx.age() + 12, fx::end);
        }
    }
}
