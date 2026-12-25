package mmorpg.fabric.job;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-25 팔라딘 직업 스킬 (사용자 "팔라딘 게존 스킬셋도 비꿀거임" · 카드 성뢰 심판관 — "3스킬하고 5스킬은 다시 만들자" → 썬더 크로스 · 성뢰의 십자가, jobs.json
 * paladin — 금빛 · 하늘빛 성뢰, 특성 「심판」 JobTraits4): 썬더 콤보 · 라이트닝 러시 · 썬더 크로스 · 크루세이드 · 성뢰의 십자가. 스킬 id 는 예전 성기사 그대로 (강화 기록 ·
 * 그림 · 동작 열쇠 — paladin_smite = 썬더 콤보 · charge = 라이트닝 러시 · quake = 썬더 크로스 · oath = 크루세이드 · ult = 성뢰의 십자가).
 * 피해 = 위력 P × 배율 (JobKit.strike — 같은 적을 여러 번 치는 것은 10틱 넘게 띄움). 연출 = 2D 그림 (JobFx — 벼락 · 번개 고리 · 망치 휘두름 · 천둥 바퀴 자국 · 빛기둥)
 * + 조각 물체 (성뢰의 십자가 holy_cross — tools/vfx_shapes.py). 화면은 흔들지 않음.
 */
final class PaladinSkills {
    private PaladinSkills() {}

    /** 흙먼지 (누런 회색) */
    private static final double[] DUST = {0.62, 0.52, 0.4};
    /** 먹구름 (짙은 보라 회색 · 그보다 옅은 쪽) */
    static final double[] CLOUD = {0.16, 0.14, 0.24}; // 2026-11-16 package — PhantomFx.painter (뇌광 묶음)
    static final double[] CLOUD_CORE = {0.34, 0.31, 0.46};
    /** 성뢰의 십자가 (조각 물체 — 쥔 곳 = 밑동 가운데 · 높이 64px · 가로 34px · 가운데 46px) */
    static final String CROSS = "holy_cross";
    static final double CROSS_PX = 64;
    static final double CROSS_MID = 46.0 / 64.0;
    /** 십자가 몸 (금빛 결정) · 속빛 (하늘빛 — 번개가 쏟아질 때마다 흰빛 쪽으로) */
    private static final double[] CROSS_GOLD = {1.0, 0.8, 0.26};
    private static final double[] CROSS_SKY = {0.62, 0.9, 1.0};
    private static final double[] CROSS_WHITE = {0.94, 0.98, 1.0};

    static void register() {
        JobSystem.register("paladin_smite", PaladinSkills::smite);
        JobSystem.register("paladin_charge", PaladinSkills::charge);
        JobSystem.register("paladin_quake", PaladinSkills::quake);
        JobSystem.register("paladin_oath", PaladinSkills::oath);
        JobSystem.register("paladin_ult", PaladinSkills::ult);
    }

    /** 발 앞 ahead 칸의 땅 */
    static Vec3 groundAhead(ServerPlayer sp, Vec3 from, Vec3 f, double ahead) {
        Vec3 a = V.add(from, f, ahead);
        return new Vec3(a.x, RuneKit.groundAt(sp.level(), a, from.y), a.z);
    }

    /** 벼락 한 줄기: 내리치는 벼락 · 발밑 번개 고리 · 불티 · 소리 */
    static void boltFx(ServerLevel level, Vec3 ground, Jobs.Job j, double height, double scale) {
        JobFx.thunder(level, ground, height, j, 0.42, Opt.empty());
        JobFx.volt(level, V.up(ground, 0.08), 1.1 * scale, j, 0.4, Opt.empty());
        SkillFx.sparks(level, V.up(ground, 0.3), JobKit.glow(j), (int) Math.round(6 * scale), 4);
        SkillFx.play(level, "entity.lightning_bolt.impact", ground, 1.3, 0.55);
    }

    /** 맞은 적 위로 떨어지는 작은 벼락 (적을 따라감) */
    private static void boltOn(LivingEntity e, Jobs.Job j, double scale) {
        if (!(e.level() instanceof ServerLevel el)) return;
        Opt o = Opt.of("vel", RuneKit.entVel(e), "alpha", 0.95);
        JobFx.thunder(el, e.position(), (6.5 + e.getBbHeight()) * scale, j, 0.3, o);
        JobFx.volt(el, V.up(e.position(), 0.08), (0.8 + Kit.bodyPad(e) * 0.5) * scale, j, 0.3, Opt.of("vel", RuneKit.entVel(e)));
    }

    private static double num(List<?> l, int i, double fallback) {
        return l != null && i < l.size() && l.get(i) instanceof Number n ? n.doubleValue() : fallback;
    }

    // ------------------------------------------------------------ 썬더 콤보

    /**
     * 썬더 콤보: at 틱마다 망치 한 번 (hits 배율 · arcs° · 앞 reach 칸 부채꼴) — 내려찍기 → 옆으로 크게 휘두르기 → 올려쳐 띄움 (lift). 칠 때마다 한 걸음 (step 칸) 나아가고
     * 맞은 적마다 벼락 · 심판 + judge. 그림: 내려찍기는 번개 망치 휘두름 (rfx_jmaulswing) · 땅의 금, 휘두르기 · 올려치기는 큰 베기 (기울기) · 끝은 번개 고리 · 빛 터짐
     */
    static boolean smite(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        String life = RuneKit.lifeToken(sp);
        List<?> hits = k.def().list("hits");
        List<?> at = k.def().list("at");
        List<?> arcs = k.def().list("arcs");
        int n = Math.min(hits.size(), at.size());
        for (int i = 0; i < n; i++) {
            int ii = i;
            int t = (int) num(at, i, 3 + i * 11);
            double mult = num(hits, i, 1);
            double arc = num(arcs, i, 120);
            if (i == 0) {
                // 내려찍기 앞 2틱: 오른쪽 위에서 휘둘러 내려치는 번개 망치 (3인칭 — 앞 땅 · 1인칭 — 눈앞 아래)
                RuneKit.later(Math.max(0, t - 2), () -> {
                    if (!RuneKit.sameLife(sp, life)) return;
                    ServerLevel lv = sp.level();
                    Vec3 f = Kit.facingOf(sp);
                    JobFx.maulSwing(lv, V.up(groundAhead(sp, sp.position(), f, 1.7), 0.05), 2.0, j, 0.3, JobFx.hide1p(sp));
                    Vec3 look = sp.getViewVector(1F);
                    JobFx.maulSwing(lv, V.add(V.add(sp.getEyePosition(), look, 2.7), JobFx.screenUp(look), -0.95), 1.3, j, 0.3, JobFx.only1p(sp));
                });
            }
            RuneKit.later(t, () -> {
                if (RuneKit.sameLife(sp, life)) comboHit(sp, j, k, P, ii, n, mult, arc, life);
            });
        }
        return true;
    }

    /** 썬더 콤보 한 번 (i = 0 내려찍기 · 1 휘두르기 · 마지막 = 올려치기) */
    private static void comboHit(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P, int i, int n, double mult, double arc, String life) {
        ServerLevel level = sp.level();
        Vec3 f = Kit.facingOf(sp);
        double step = k.num("step", 0.45);
        if (step > 0 && !Status.isRooted(sp) && !Kit.ridingAny(sp)) {
            double free = Kit.reachFlat(level, sp.position(), f, step);
            if (free > 0.1) Kit.moveTo(sp, V.add(sp.position(), f, Math.min(step, free)));
        }
        Vec3 c = sp.position();
        double reach = k.num("reach", 3.6);
        boolean last = i == n - 1;
        Vec3 g = groundAhead(sp, c, f, 1.7);
        if (i == 0) {
            JobFx.slash(sp, j, 2.3, 0.1, 2.0, 95.0, 0.22);
            JobFx.smash(level, V.up(g, 0.05), 1.6, j, 0.45, Opt.empty());
            RuneKit.glowCrack(level, g, 1.3, JobKit.glow(j), JobKit.core(j), Opt.of("life", 0.9));
            SkillFx.sparks(level, V.up(g, 0.2), DUST, 6, 3);
            SkillFx.play(level, "mace.heavy_smash_ground", g, 1.0, 0.9);
        } else if (!last) {
            JobFx.slash(sp, j, 2.2, 0.2, 2.4, 172.0, 0.22);
            for (int s = 0; s < 4; s++) {
                Vec3 d = V.turnY(f, (s / 3.0 - 0.5) * arc * 0.85);
                JobFx.dash(level, V.up(V.add(c, d, 1.0), 1.0), V.up(V.add(c, d, reach), 0.9), j, 0.25, Opt.of("alpha", 0.85));
            }
            SkillFx.play(level, "entity.player.attack.sweep", c, 0.75, 0.9);
        } else {
            JobFx.slash(sp, j, 2.2, 0.05, 2.3, 275.0, 0.25);
            JobFx.volt(level, V.up(g, 0.1), 2.4, j, 0.45, Opt.empty());
            JobFx.burst(level, V.up(g, 1.0), 1.4, j, 0.3, Opt.empty());
            RuneKit.novaRing(level, g, 0.8, 2.2, JobKit.glow(j), JobKit.core(j), Opt.of("life", 0.4));
            SkillFx.play(level, "item.trident.thunder", g, 1.6, 0.4);
            SkillFx.play(level, "entity.player.attack.knockback", c, 0.8, 0.9);
        }
        SkillFx.sparks(level, V.up(g, 0.5), JobKit.glow(j), 6 + i * 3, 4);
        List<LivingEntity> hits = RuneKit.coneTargets(sp, reach, arc, 10);
        int judge = (int) k.num("judge", 1);
        double lift = k.num("lift", 0.45);
        int[] cnt = {0};
        for (LivingEntity e : hits) {
            JobKit.strike(sp, e, j, P, mult, false, false, life, 0, d -> {
                JobTraits4.judge(sp, e, j, judge);
                if (last && JobKit.pushable(e)) RuneKit.knock(e, f, 0.12, lift);
                if (cnt[0]++ >= 6) return;
                JobFx.hit(e, j, 1.0 + 0.15 * i);
                boltOn(e, j, last ? 1.25 : 1.0);
            });
        }
        if (hits.isEmpty() && last) boltFx(level, groundAhead(sp, c, f, reach * 0.7), j, 8, 0.9);
        if (!hits.isEmpty()) SkillFx.play(level, "entity.lightning_bolt.impact", c, 1.4 + i * 0.1, 0.4);
    }

    // ------------------------------------------------------------ 라이트닝 러시

    /**
     * 라이트닝 러시: 몸이 번개가 되어 보는 쪽 dist 칸 (벽 · 낭떠러지 앞까지) 을 steps 틱에 내달림 — 길 위 width 칸 안의 적마다 pass (마법 · 심판) · 처음 닿은 적 앞에서
     * 멈춤 → 그 자리에서 뛰어올라 slamAt 틱에 망치를 내려찍어 둘레 radius 칸 벼락 (slam · 심판). 묶였거나 앞이 막혀 한 칸도 못 가면 쓰지 않음
     */
    static boolean charge(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level = sp.level();
        if (Status.isRooted(sp) || Kit.ridingAny(sp)) {
            Notify.notify(sp, "§c" + k.name() + " §7— 지금은 움직일 수 없습니다", 30);
            return false;
        }
        Vec3 start = sp.position();
        Vec3 f = Kit.facingOf(sp);
        double free = Kit.reachFlat(level, start, f, k.num("dist", 8));
        List<Kit.Spot> spots = free > 0.4 ? Kit.dashSpots(level, start, f, free) : List.of();
        if (spots.isEmpty()) {
            Notify.notify(sp, "§c" + k.name() + " §7— 앞이 막혔습니다", 30);
            return false;
        }
        double len = spots.get(spots.size() - 1).s();
        int steps = Math.max(1, (int) k.num("steps", 4));
        int slamAt = Math.max(steps + 6, (int) k.num("slamAt", 14));
        List<Vec3> marks = new ArrayList<>();
        for (int s = 1; s <= steps; s++) {
            double want = len * s / steps;
            Kit.Spot best = spots.get(0);
            for (Kit.Spot x : spots) if (Math.abs(x.s() - want) < Math.abs(best.s() - want)) best = x;
            marks.add(best.p());
        }
        String life = RuneKit.lifeToken(sp);
        RpgCombat.setSteadfast(sp, slamAt + 6);
        Kit.noFall(sp, slamAt + 30);
        double width = k.num("width", 1.6);
        int judge = (int) k.num("judge", 1);
        // 출발: 번쩍 · 발밑 번개 고리 · 몸에서 튀는 번개 · 소리
        JobFx.burst(level, V.up(start, 1.0), 1.1, j, 0.25, JobFx.hide1p(sp));
        JobFx.volt(level, V.up(start, 0.08), 1.4, j, 0.35, Opt.empty());
        JobFx.eyeRing(sp, j, 2.4, 0.9, 0.35);
        SkillFx.play(level, "item.trident.riptide_2", start, 1.2, 0.8);
        SkillFx.play(level, "entity.lightning_bolt.impact", start, 1.6, 0.5);
        Set<LivingEntity> passed = new HashSet<>();
        boolean[] stopped = {false};
        for (int s = 0; s < marks.size(); s++) {
            Vec3 to = marks.get(s);
            int step = s;
            boolean lastStep = s == marks.size() - 1;
            RuneKit.later(s, () -> {
                if (stopped[0] || !RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                Vec3 prev = sp.position();
                // 앞에 선 적이면 그 앞에서 멈춤 (부딪힘 — 내려찍기 자리)
                List<LivingEntity> front = Kit.around(sp, V.add(to, f, 0.6), 1.4, 2.0);
                Vec3 stop = to;
                if (!front.isEmpty()) {
                    stopped[0] = true;
                    double sPrev = V.dot(V.sub(prev, start), f);
                    double near = 1e9;
                    for (LivingEntity e : front) near = Math.min(near, V.dot(V.sub(e.position(), start), f) - 1.3 - Kit.bodyPad(e));
                    double want = Math.max(sPrev, Math.min(len, near));
                    Kit.Spot best = null;
                    for (Kit.Spot x : spots) if (x.s() <= want + 0.05 && (best == null || x.s() > best.s())) best = x;
                    stop = best != null && best.s() > sPrev + 0.05 ? best.p() : prev;
                }
                if (stop != prev && !Kit.moveTo(sp, stop)) stop = prev;
                Vec3 at = stop;
                // 번개가 된 몸: 굵은 번개 줄기 · 지나간 땅의 천둥 바퀴 자국 · 몸빛
                JobFx.arc(d, V.up(prev, 1.0), V.up(at, 1.0), JobKit.glow(j), JobKit.core(j), 0.3, JobFx.hide1p(sp));
                JobFx.dash(d, V.up(prev, 0.9), V.up(at, 0.9), j, 0.3, JobFx.hide1p(sp));
                JobFx.wheel(d, V.up(prev, 0.06), V.up(at, 0.06), j, 0.9, Opt.empty());
                JobFx.speed(sp, j, 0.2, 0.9);
                SkillFx.sparks(d, V.up(at, 0.6), JobKit.glow(j), 4, 3);
                // 지나간 길 위의 적: 감전 (pass)
                Vec3 mid = V.lerp(prev, at, 0.5);
                double seg = V.hdist(prev, at);
                for (LivingEntity e : Kit.around(sp, mid, seg / 2 + width + 1.0, 2.5)) {
                    if (passed.contains(e) || segDist(e.position(), prev, at) > width / 2 + 0.6 + Kit.bodyPad(e)) continue;
                    passed.add(e);
                    JobKit.strike(sp, e, j, P, k.num("pass", 1.3), true, false, life, 0, x -> {
                        JobTraits4.judge(sp, e, j, judge);
                        if (e.level() instanceof ServerLevel el && RuneKit.fxQuota("palRushHit", 6)) {
                            JobFx.hit(e, j, 0.9);
                            JobFx.arc(el, V.up(at, 1.0), Kit.bodyPoint(e), JobKit.glow(j), JobKit.core(j), 0.25, Opt.empty());
                        }
                    });
                }
                if (front.isEmpty() && !lastStep) return;
                stopped[0] = true;
                // 멈춘 자리에서 뛰어올라 내려찍기
                for (LivingEntity e : front) {
                    if (passed.add(e)) JobKit.strike(sp, e, j, P, k.num("pass", 1.3), true, false, life, 0, x -> JobTraits4.judge(sp, e, j, judge));
                }
                JobMove.run(sp, JobMove.hop(0, Math.max(2, slamAt - step - 1), from -> from, k.num("hop", 1.3)));
                JobKit.motionLater(sp, "paladin_charge:slam", Math.max(0, slamAt - step - 4), life);
                RuneKit.later(Math.max(1, slamAt - step), () -> {
                    if (RuneKit.sameLife(sp, life)) rushSlam(sp, j, k, P, f, life);
                });
            });
        }
        return true;
    }

    /** 수평 거리: 점 p 에서 선분 a → b */
    static double segDist(Vec3 p, Vec3 a, Vec3 b) {
        double dx = b.x - a.x;
        double dz = b.z - a.z;
        double L2 = dx * dx + dz * dz;
        double u = L2 < 1e-9 ? 0 : Math.max(0, Math.min(1, ((p.x - a.x) * dx + (p.z - a.z) * dz) / L2));
        double qx = a.x + dx * u - p.x;
        double qz = a.z + dz * u - p.z;
        return Math.sqrt(qx * qx + qz * qz);
    }

    /** 라이트닝 러시 끝: 내려찍기 — 큰 벼락 · 번개 고리 · 땅의 금 · 충격 고리, 둘레 radius 칸 (slam · 심판) */
    private static void rushSlam(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P, Vec3 f, String life) {
        ServerLevel level = sp.level();
        Vec3 c = sp.position();
        double r = k.num("radius", 3);
        Vec3 g = groundAhead(sp, c, f, 0.9);
        JobFx.slash(sp, j, 2.2, 0.15, 2.1, 95.0, 0.22);
        JobFx.thunder(level, g, 12, j, 0.45, Opt.empty());
        JobFx.volt(level, V.up(g, 0.1), r, j, 0.45, Opt.empty());
        JobFx.smash(level, V.up(g, 0.05), r * 0.7, j, 0.5, Opt.empty());
        RuneKit.novaRing(level, g, 0.6, r / 0.6 - 1, JobKit.glow(j), JobKit.core(j), Opt.of("life", 0.4));
        RuneKit.glowCrack(level, g, r * 0.6, JobKit.glow(j), JobKit.core(j), Opt.of("life", 1.0));
        PhantomFx.rocks(level, V.up(g, 0.3), 6, 4.0, 0.16);
        SkillFx.sparks(level, V.up(g, 0.4), JobKit.glow(j), 12, 5);
        SkillFx.play(level, "mace.heavy_smash_ground", g, 0.9, 1.0);
        SkillFx.play(level, "entity.lightning_bolt.thunder", g, 1.4, 0.5);
        int judge = (int) k.num("judge", 1);
        int[] cnt = {0};
        for (LivingEntity e : Kit.around(sp, c, r, 2.5)) {
            JobKit.strike(sp, e, j, P, k.num("slam", 2.0), true, false, life, 0, d -> {
                JobTraits4.judge(sp, e, j, judge);
                if (cnt[0]++ < 6) JobFx.hit(e, j, 1.1);
            });
        }
    }

    // ------------------------------------------------------------ 썬더 크로스

    /**
     * 썬더 크로스: 제자리에서 뛰어올라 slamAt 틱에 망치로 땅을 찍음 (둘레 core 칸 slam · 심판) → 땅이 십자 (앞 · 뒤 · 양옆) 로 갈라지며 번개 균열이 arm 칸까지 뻗음
     * (그림 — 틱마다 한 마디) → riseAt 틱에 균열을 따라 성뢰가 솟구침 (균열에서 width 칸 안 rise · 띄움 lift · 심판). 그림: 균열 = 천둥 바퀴 자국 · 빛나는 금 · 마디마다
     * 튀는 번개, 솟구침 = 마디마다 벼락 · 빛기둥 · 위로 솟는 불티 · 번개 고리
     */
    static boolean quake(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        String life = RuneKit.lifeToken(sp);
        int slamAt = (int) k.num("slamAt", 6);
        int riseAt = Math.max(slamAt + 10, (int) k.num("riseAt", 18));
        JobMove.run(sp, JobMove.hop(0, slamAt, from -> from, k.num("hop", 1.0)));
        RuneKit.later(Math.max(0, slamAt - 2), () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 f = Kit.facingOf(sp);
            JobFx.maulSwing(sp.level(), V.up(groundAhead(sp, sp.position(), f, 1.2), 0.05), 2.2, j, 0.3, JobFx.hide1p(sp));
        });
        RuneKit.later(slamAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel level = sp.level();
            Vec3 c = sp.position();
            Vec3 f = Kit.facingOf(sp);
            Vec3 g = new Vec3(c.x, RuneKit.groundAt(level, c, c.y), c.z);
            double core = k.num("core", 2.5);
            JobFx.slash(sp, j, 2.2, 0.15, 2.2, 95.0, 0.22);
            JobFx.smash(level, V.up(g, 0.05), core, j, 0.55, Opt.empty());
            JobFx.volt(level, V.up(g, 0.1), core, j, 0.45, Opt.empty());
            JobFx.burst(level, V.up(g, 0.6), 1.5, j, 0.3, Opt.empty());
            RuneKit.glowCrack(level, g, core * 0.8, JobKit.glow(j), JobKit.core(j), Opt.of("life", 1.6));
            PhantomFx.rocks(level, V.up(g, 0.3), 8, 4.5, 0.18);
            SkillFx.sparks(level, V.up(g, 0.4), JobKit.glow(j), 12, 5);
            SkillFx.play(level, "mace.heavy_smash_ground", g, 0.85, 1.0);
            SkillFx.play(level, "item.trident.thunder", g, 1.3, 0.45);
            int judge = (int) k.num("judge", 1);
            int[] cnt = {0};
            for (LivingEntity e : Kit.around(sp, g, core, 2.5)) {
                JobKit.strike(sp, e, j, P, k.num("slam", 3.3), false, false, life, 0, d -> {
                    JobTraits4.judge(sp, e, j, judge);
                    if (cnt[0]++ < 6) JobFx.hit(e, j, 1.1);
                });
            }
            crossCracks(sp, j, k, P, g, f, riseAt - slamAt, life);
        });
        return true;
    }

    /** 네 갈래 (앞 · 오른쪽 · 뒤 · 왼쪽 — 보는 쪽 기준) */
    private static Vec3[] arms(Vec3 f) {
        Vec3 r = V.rightOf(f);
        return new Vec3[] {f, r, V.scale(f, -1), V.scale(r, -1)};
    }

    /** 균열이 뻗음 (rise 틱 동안 — 마디 SEG 칸씩) → rise 틱에 솟구침 */
    private static void crossCracks(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P, Vec3 g, Vec3 f, int rise, String life) {
        double arm = k.num("arm", 7);
        double seg = 1.4;
        int segs = (int) Math.ceil(arm / seg);
        int spread = Math.max(1, Math.min(rise - 4, segs));
        Vec3[] dirs = arms(f);
        for (int s = 0; s < segs; s++) {
            int ss = s;
            RuneKit.later(Math.max(0, s * spread / segs), () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel level = sp.level();
                for (Vec3 d : dirs) {
                    Vec3 a = ground(level, V.add(g, d, ss * seg), g.y);
                    Vec3 b = ground(level, V.add(g, d, Math.min(arm, (ss + 1) * seg)), g.y);
                    JobFx.wheel(level, V.up(a, 0.06), V.up(b, 0.06), j, 1.2, Opt.of("alpha", 1.0));
                    JobFx.dash(level, V.up(a, 0.15), V.up(b, 0.15), j, 0.35, Opt.of("alpha", 0.9));
                    if (ss % 2 == 1) RuneKit.glowCrack(level, b, 0.9, JobKit.glow(j), JobKit.core(j), Opt.of("life", (rise - ss) / 20.0 + 0.6, "v", (double) (ss % 2)));
                    if (RuneKit.fxQuota("palCrossArc", 8)) JobFx.arc(level, V.up(a, 0.25), V.up(b, 0.35), JobKit.glow(j), JobKit.core(j), 0.2, Opt.empty());
                }
                if (ss == 0) SkillFx.play(level, "block.deepslate.break", g, 0.6, 1.0);
                if (ss == segs - 1) SkillFx.play(level, "entity.lightning_bolt.impact", g, 0.7, 0.7);
            });
        }
        RuneKit.later(rise, () -> {
            if (RuneKit.sameLife(sp, life)) crossRise(sp, j, k, P, g, dirs, arm, life);
        });
    }

    private static Vec3 ground(ServerLevel level, Vec3 p, double y) {
        return new Vec3(p.x, RuneKit.groundAt(level, p, y), p.z);
    }

    /** 성뢰가 솟구침: 갈래마다 마디 자리에 벼락 · 빛기둥 · 위로 솟는 불티, 균열에서 width 칸 안의 적 (rise · 띄움 · 심판) */
    private static void crossRise(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P, Vec3 g, Vec3[] dirs, double arm, String life) {
        ServerLevel level = sp.level();
        double width = k.num("width", 1.8);
        double[] glow = JobKit.glow(j);
        double[] core = JobKit.core(j);
        Vec3 me = sp.position();
        for (Vec3 d : dirs) {
            for (double s = 1.6; s <= arm + 0.01; s += 1.8) {
                Vec3 p = ground(level, V.add(g, d, s), g.y);
                double far = s / arm;
                int delay = (int) Math.round(far * 3);
                RuneKit.later(delay, () -> {
                    // 시전자 바로 옆 (2칸 안) 은 벼락 대신 불티만 (1인칭 화면을 덮지 않게)
                    if (Math.hypot(p.x - me.x, p.z - me.z) > 2.2) JobFx.thunder(level, p, 7.5 + far * 3, j, 0.4, Opt.of("alpha", 0.95));
                    SkillFx.fx(level, "rpg:arrow_spark", V.up(p, 0.2), Opt.of("dir", V.UP, "speed", 6.0, "size", 0.22, "grow", 0.4, "life", 0.5, "color", glow, "alpha",
                            0.95));
                    SkillFx.sparks(level, V.up(p, 0.5), core, 5, 4);
                    JobFx.volt(level, V.up(p, 0.08), 0.9, j, 0.35, Opt.empty());
                });
            }
            RuneKit.godRays(sp, level, g, arm * 0.55, 1, glow, core, Opt.of("f", d, "arc", new double[] {0, 0}, "h", 9.0, "life", 0.7, "alpha", 0.8, "skipNear", true));
            RuneKit.godRays(sp, level, g, arm * 0.95, 1, glow, core, Opt.of("f", d, "arc", new double[] {0, 0}, "h", 7.0, "life", 0.6, "alpha", 0.7, "skipNear", true));
        }
        JobFx.halo(level, V.up(g, 0.06), arm * 0.9, j, 0.6, Opt.of("alpha", 0.8));
        SkillFx.play(level, "entity.lightning_bolt.thunder", g, 1.2, 0.8);
        SkillFx.play(level, "block.beacon.power_select", g, 1.6, 0.6);
        int judge = (int) k.num("judge", 1);
        double lift = k.num("lift", 0.5);
        int[] cnt = {0};
        for (LivingEntity e : Kit.around(sp, g, arm + 1.0, 3.0)) {
            double best = 1e9;
            for (Vec3 d : dirs) best = Math.min(best, segDist(e.position(), g, V.add(g, d, arm)));
            if (best > width / 2 + 0.5 + Kit.bodyPad(e)) continue;
            JobKit.strike(sp, e, j, P, k.num("rise", 6.6), true, false, life, 0, x -> {
                JobTraits4.judge(sp, e, j, judge);
                if (JobKit.pushable(e)) RuneKit.knock(e, V.UP, 0.0, lift);
                if (cnt[0]++ < 6) {
                    JobFx.hit(e, j, 1.2);
                    boltOn(e, j, 1.1);
                }
            });
        }
    }

    // ------------------------------------------------------------ 크루세이드

    /**
     * 크루세이드: dur 틱 태세 — 망치 평타가 맞을 때마다 하늘에서 그 적에게 벼락 (평타 × bolt 더 · 심판 + judge 더 — JobTraits4) · 준 피해 × steal 흡혈 · 밀려나지 않음.
     * 그림: 등 뒤로 펼쳐지는 빛의 날개 · 하늘에서 내 망치로 떨어지는 성뢰 · 발밑 번개 고리 · 몸의 금빛 (태세 동안 JobTraits4.stanceFx — 망치에 감기는 번개)
     */
    static boolean oath(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        int dur = JobUpgrades.ticks(sp, k, "dur", 200); // 0.31.0 강화: 지속
        JobTraits.startStance(sp, k, dur);
        RpgCombat.setSteadfast(sp, dur);
        ServerLevel level = sp.level();
        Vec3 c = sp.position();
        String life = RuneKit.lifeToken(sp);
        JobFx.wing(level, JobTraits4.wingAt(sp), Kit.facingOf(sp), 1.5, j, 0.7, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp), "grow", 0.3, "alpha", 0.95, "solo",
                3.0));
        JobFx.aura(sp, j, 3.0, 1.0, 1.0);
        JobFx.eyeRing(sp, j, 2.4, 1.0, 0.5);
        RuneKit.selfCue(sp, JobKit.glow(j), JobKit.core(j), false);
        // 망치를 치켜들면 (4틱) 하늘의 성뢰가 망치로 떨어짐
        RuneKit.later(4, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 p = sp.position();
            JobFx.thunder(lv, V.add(p, Kit.facingOf(sp), 0.6), 11, j, 0.45, JobFx.hide1p(sp));
            JobFx.volt(lv, V.up(p, 0.08), 2.2, j, 0.45, Opt.empty());
            RuneKit.novaRing(lv, p, 0.7, 3.2, JobKit.glow(j), JobKit.core(j), Opt.of("life", 0.5));
            Ult.flash(lv, p, JobKit.glow(j), Opt.of("radius", 4.0, "time", new double[] {0.03, 0.05, 0.3}), sp);
            SkillFx.sparks(lv, V.up(p, 1.6), JobKit.core(j), 14, 5);
            SkillFx.play(lv, "entity.lightning_bolt.impact", p, 1.2, 0.8);
            SkillFx.play(lv, "item.trident.thunder", p, 1.0, 0.6);
        });
        SkillFx.play(level, "block.beacon.activate", c, 1.2, 0.8);
        SkillFx.play(level, "block.bell.use", c, 0.9, 0.6);
        return true;
    }

    // ------------------------------------------------------------ 성뢰의 십자가

    /**
     * 성뢰의 십자가: 망치를 땅에 꽂으면 (plantAt 틱) 앞 ahead 칸 땅에서 거대한 빛의 십자가 (조각 물체 holy_cross — 높이 약 8칸) 가 솟음 → pourAt 틱부터 every 틱마다
     * pours 번 하늘의 번개가 십자가로 쏟아져 둘레 radius 칸 적을 끌어당기며 지짐 (pour · 마법) → blastAt 틱에 십자가가 터짐 (blast · 큰 숫자 · 보스 제외 stun 틱 기절 ·
     * 밀쳐냄). 그림: 먹구름 하늘 · 꽂은 자리의 빛나는 금 · 솟는 십자가 (빛 알갱이) · 쏟아지는 굵은 번개 · 십자가 둘레 번개 고리 · 터짐 (번쩍 · 빛기둥 · 충격 고리 · 돌 조각)
     */
    static boolean ult(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        String life = RuneKit.lifeToken(sp);
        ServerLevel level0 = sp.level();
        Vec3 c0 = sp.position();
        Vec3 f = Kit.facingOf(sp);
        Vec3 center = groundAhead(sp, c0, f, k.num("ahead", 3));
        int plantAt = (int) k.num("plantAt", 8);
        int pourAt = (int) k.num("pourAt", 22);
        int every = Math.max(10, (int) k.num("every", 10));
        int pours = Math.max(1, (int) k.num("pours", 4));
        int blastAt = Math.max(pourAt + every * (pours - 1) + 10, (int) k.num("blastAt", 62));
        double radius = k.num("radius", 8);
        Ult.sky(level0, c0, "rpg:ult_storm", blastAt + 30);
        RpgCombat.setSteadfast(sp, blastAt + 6);
        JobFx.aura(sp, j, 3.0, 0.9, 1.0);
        JobFx.eyeRing(sp, j, 2.4, 1.1, 0.5);
        SkillFx.play(level0, "block.beacon.activate", c0, 0.8, 0.8);
        SkillFx.play(level0, "entity.lightning_bolt.thunder", center, 0.6, 0.5);
        // 먹구름: 십자가 위 11 ~ 13칸에 짙은 구름이 모이고 그 속에서 번개가 번쩍임
        for (int t = 0; t < blastAt; t += 4) {
            int tt = t;
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel lv = sp.level();
                double spread = 7 - Math.min(1, tt / (double) pourAt) * 3.5;
                for (int i = 0; i < 3; i++) {
                    double a = Kit.rand() * Math.PI * 2;
                    Vec3 p = V.up(V.add(center, new Vec3(Math.cos(a), 0, Math.sin(a)), spread * Math.sqrt(Kit.rand())), 11.5 + Kit.rand() * 1.5);
                    JobFx.smoke(lv, p, 2.4 + Kit.rand(), CLOUD, CLOUD_CORE, 1.0, Opt.of("alpha", 0.85, "fade", 0.5));
                }
                if (tt % 8 == 4) {
                    double a = Kit.rand() * Math.PI * 2;
                    Vec3 p = V.up(V.add(center, new Vec3(Math.cos(a), 0, Math.sin(a)), Kit.rand() * spread), 8.0);
                    JobFx.thunder(lv, p, 4.5, j, 0.2, Opt.of("alpha", 0.8));
                }
            });
        }
        // 망치를 꽂음 → 십자가가 솟음
        RuneKit.later(plantAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 me = sp.position();
            Vec3 g = groundAhead(sp, me, f, 0.9);
            JobFx.smash(lv, V.up(g, 0.05), 1.6, j, 0.5, Opt.empty());
            RuneKit.glowCrack(lv, g, 1.2, JobKit.glow(j), JobKit.core(j), Opt.of("life", 3.0));
            RuneKit.glowCrack(lv, center, 2.4, JobKit.glow(j), JobKit.core(j), Opt.of("life", (blastAt - plantAt) / 20.0 + 0.5, "v", 1.0));
            JobFx.dash(lv, V.up(g, 0.1), V.up(center, 0.1), j, 0.5, Opt.of("alpha", 0.9));
            SkillFx.sparks(lv, V.up(center, 0.3), DUST, 10, 3);
            SkillFx.play(lv, "mace.heavy_smash_ground", g, 0.7, 1.0);
            SkillFx.play(lv, "block.beacon.power_select", center, 0.7, 1.0);
        });
        HolyCross cross = new HolyCross(sp, life, center, f, plantAt + 2, blastAt);
        for (int i = 0; i < pours; i++) {
            int ii = i;
            int at = pourAt + every * i;
            RuneKit.later(at, () -> {
                if (RuneKit.sameLife(sp, life)) pour(sp, j, k, P, center, radius, ii, pours, cross, life);
            });
        }
        JobKit.motionLater(sp, "paladin_ult:blast", blastAt - 4, life);
        RuneKit.later(blastAt, () -> {
            if (RuneKit.sameLife(sp, life)) blast(sp, j, k, P, center, radius, cross, life);
            else cross.end(false);
        });
        return true;
    }

    /** 번개가 십자가로 쏟아짐: 굵은 벼락 (하늘 → 십자가 가운데) · 갈래 · 십자가 둘레 번개 고리, 둘레 radius 칸 적을 끌어당기며 지짐 (pour · 마법) */
    private static void pour(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P, Vec3 center, double radius, int i, int n, HolyCross cross, String life) {
        ServerLevel level = sp.level();
        double h = cross.height();
        Vec3 mid = V.up(center, h * CROSS_MID);
        JobFx.thunder(level, center, h + 9, j, 0.45, Opt.of("alpha", 1.0));
        JobFx.thunder(level, V.add(center, V.rightOf(cross.f), 0.4), h + 8, j, 0.35, Opt.of("alpha", 0.8));
        for (int b = 0; b < 3; b++) {
            double a = Kit.rand() * Math.PI * 2;
            Vec3 sky = V.up(V.add(center, new Vec3(Math.cos(a), 0, Math.sin(a)), 3 + Kit.rand() * 3), h + 5);
            JobFx.arc(level, sky, mid, JobKit.glow(j), JobKit.core(j), 0.25, Opt.empty());
        }
        JobFx.volt(level, V.up(center, 0.1), 2.5 + i * 0.8, j, 0.45, Opt.empty());
        JobFx.burst(level, mid, 1.6 + i * 0.25, j, 0.3, Opt.empty());
        RuneKit.novaRing(level, center, 1.0, radius / 1.0 - 1, JobKit.glow(j), JobKit.core(j), Opt.of("life", 0.45, "alpha", 0.75));
        SkillFx.sparks(level, mid, JobKit.core(j), 12, 6);
        SkillFx.play(level, "entity.lightning_bolt.thunder", center, 1.1 + i * 0.1, 0.8);
        SkillFx.play(level, "entity.lightning_bolt.impact", center, 1.0, 0.8);
        cross.charge(i + 1, n);
        double pull = k.num("pullRadius", 10);
        int[] cnt = {0};
        for (LivingEntity e : Kit.around(sp, center, pull, 4)) {
            if (JobKit.pushable(e) && V.hdist(e.position(), center) > 1.8) JobKit.reel(sp, e, () -> center, 1.4, 4, 1.6, life);
            if (V.hdist(e.position(), center) > radius + 0.5 + Kit.bodyPad(e)) continue;
            JobKit.strike(sp, e, j, P, k.num("pour", 4), true, false, life, 0, d -> {
                JobTraits4.judge(sp, e, j, 1);
                if (cnt[0]++ < 6 && e.level() instanceof ServerLevel el) {
                    JobFx.hit(e, j, 1.0);
                    JobFx.arc(el, mid, Kit.bodyPoint(e), JobKit.glow(j), JobKit.core(j), 0.25, Opt.empty());
                }
            });
        }
    }

    /** 십자가가 터짐: 번쩍 · 큰 벼락 · 빛기둥 · 충격 고리 · 돌 조각, 둘레 radius 칸 (blast · 큰 숫자 · 기절 · 밀쳐냄) */
    private static void blast(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P, Vec3 center, double radius, HolyCross cross, String life) {
        ServerLevel level = sp.level();
        double h = cross.height();
        Vec3 mid = V.up(center, h * CROSS_MID);
        cross.end(true);
        JobFx.thunder(level, center, h + 14, j, 0.55, Opt.empty());
        JobFx.burst(level, mid, 3.2, j, 0.45, Opt.empty());
        JobFx.burst(level, V.up(center, 1.0), 2.6, j, 0.4, Opt.empty());
        JobFx.volt(level, V.up(center, 0.1), radius, j, 0.6, Opt.empty());
        JobFx.smash(level, V.up(center, 0.05), radius * 0.6, j, 0.6, Opt.empty());
        JobFx.halo(level, V.up(center, 0.06), radius, j, 0.7, Opt.empty());
        RuneKit.novaRing(level, center, 1.2, radius / 1.2 - 1, JobKit.glow(j), JobKit.core(j), Opt.of("life", 0.55));
        RuneKit.novaRing(level, mid, 1.0, 4.0, JobKit.core(j), JobKit.glow(j), Opt.of("life", 0.5, "dir", cross.f));
        Ult.flash(level, center, JobKit.glow(j), Opt.empty(), sp);
        RuneKit.godRays(sp, level, center, radius * 0.6, 8, JobKit.glow(j), JobKit.core(j), Opt.of("h", 13.0, "life", 0.9, "alpha", 0.85, "skipNear", true));
        PhantomFx.rocks(level, V.up(center, 0.3), 14, 6.0, 0.22);
        SkillFx.sparks(level, mid, JobKit.core(j), 26, 8);
        SkillFx.sparks(level, V.up(center, 0.5), JobKit.glow(j), 20, 7);
        SkillFx.play(level, "entity.lightning_bolt.thunder", center, 0.8, 1.0);
        SkillFx.play(level, "entity.generic.explode", center, 0.9, 0.9);
        SkillFx.play(level, "block.glass.break", mid, 0.7, 0.8);
        int stun = (int) k.num("stun", 30);
        int[] cnt = {0};
        for (LivingEntity e : Kit.around(sp, center, radius, 4)) {
            JobKit.strike(sp, e, j, P, k.num("blast", 28), true, true, life, 0, d -> {
                JobTraits4.stun(e, j, stun);
                if (JobKit.pushable(e)) RuneKit.knock(e, V.sub(e.position(), center), 0.45, 0.45);
                if (cnt[0]++ < 6) JobFx.hit(e, j, 1.5);
            });
        }
    }

    /**
     * 빛의 십자가 (조각 물체 holy_cross): rise 틱에 땅속에서 솟기 시작해 12틱에 다 섬 (조금 흔들리며 커짐) → 번개가 쏟아질 때마다 속빛이 흰빛 쪽으로 · 조금 커짐 ·
     * 빛 알갱이 → 터지면 크게 부풀며 사라짐 (조각이 흩어짐). 보는 쪽을 봄 (앞 = 시전자 쪽)
     */
    static final class HolyCross {
        final ServerPlayer sp;
        final String life;
        final Vec3 at;
        final Vec3 f;
        final double cs;
        final double blocks;
        final Vfx.Fx fx;
        /** 터지는 틱 (이 효과의 나이 — 시전 틱 = 0) */
        final int endAt;
        Vfx.Group g;
        double grow = 1.0;
        boolean done;

        HolyCross(ServerPlayer sp, String life, Vec3 at, Vec3 f, int rise, int end) {
            this.sp = sp;
            this.life = life;
            this.at = at;
            this.f = f;
            this.blocks = 8.0;
            this.cs = RuneProps.scaleFor(blocks, CROSS_PX);
            this.endAt = end;
            this.fx = RuneProps.fx(sp.level(), at, end + 30);
            fx.on(Math.max(1, rise), this::rise);
        }

        double height() {
            return blocks * grow;
        }

        /** 앞이 시전자 쪽 (+Z = 시전자를 봄) · 위 +Y */
        Quaternionf rot(double sway) {
            Vec3 back = V.flat(V.scale(f, -1));
            Vec3 face = RuneKit.turn(back, sway);
            return RuneProps.facing(face, V.UP);
        }

        private void rise() {
            if (done) return;
            if (!RuneKit.sameLife(sp, life)) {
                end(false);
                return;
            }
            g = RuneProps.shape(fx, CROSS, V.up(at, -blocks * 0.9), rot(0), cs, CROSS_GOLD, CROSS_SKY);
            Vfx.Group gg = g;
            fx.on(fx.age() + 1, () -> {
                if (!done) gg.to(V.up(at, -0.15), rot(0), cs, 12);
            });
            ServerLevel lv = sp.level();
            Jobs.Job j = JobSystem.job(sp);
            for (int t = 0; t < 12; t += 2) {
                int tt = t;
                fx.on(fx.age() + t, () -> {
                    if (done) return;
                    SkillFx.sparks(lv, V.up(at, 0.3), DUST, 4, 3);
                    SkillFx.fx(lv, "rpg:arrow_spark", V.up(at, 0.2 + tt * 0.5), Opt.of("dir", V.UP, "speed", 3.0, "size", 0.2, "grow", 0.5, "life", 0.6, "color",
                            CROSS_GOLD, "alpha", 0.95));
                });
            }
            if (j != null) JobFx.volt(lv, V.up(at, 0.1), 2.0, j, 0.6, Opt.empty());
            SkillFx.play(lv, "block.beacon.power_select", at, 0.6, 1.0);
            SkillFx.play(lv, "block.amethyst_cluster.place", at, 0.5, 1.0);
            // 선 뒤 천천히 일렁임 (빛 알갱이가 십자가를 따라 오름) — 터질 때까지
            fx.each(fx.age() + 14, Math.max(fx.age() + 14, endAt), 6, t -> {
                if (done || g == null) return;
                if (!RuneKit.sameLife(sp, life)) {
                    end(false);
                    return;
                }
                double sway = 2.5 * Math.sin(t * 0.08);
                g.to(V.up(at, -0.15), rot(sway), cs * grow, 6);
                Vec3 p = V.up(at, height() * (0.2 + Kit.rand() * 0.7));
                SkillFx.fx(lv, "rpg:arrow_spark", p, Opt.of("dir", V.UP, "speed", 1.2, "size", 0.16, "grow", 0.6, "life", 0.7, "color", CROSS_SKY, "alpha", 0.9));
            });
        }

        /** 번개 n 번째 (of 번 가운데): 속빛이 흰빛 쪽으로 · 조금 커짐 */
        void charge(int n, int of) {
            if (done || g == null) return;
            double u = Math.min(1, n / (double) Math.max(1, of));
            grow = 1.0 + 0.06 * n;
            g.tint(CROSS_GOLD, mix(CROSS_SKY, CROSS_WHITE, u));
            g.to(V.up(at, -0.15), rot(0), cs * (grow + 0.08), 2);
            fx.on(fx.age() + 3, () -> {
                if (!done && g != null) g.to(V.up(at, -0.15), rot(0), cs * grow, 4);
            });
        }

        /** 터짐 (burst = 크게 부풀며 사라짐) 또는 조용히 지움 */
        void end(boolean burst) {
            if (done) return;
            done = true;
            if (g == null) {
                fx.end();
                return;
            }
            Vfx.Group gg = g;
            if (burst) {
                gg.tint(CROSS_WHITE, CROSS_WHITE);
                gg.to(V.up(at, -0.15), rot(0), cs * (grow * 1.4), 3);
                fx.on(fx.age() + 3, () -> gg.to(V.up(at, blocks * 0.25), rot(0), cs * 0.05, 5));
                fx.on(fx.age() + 9, gg::remove);
                fx.on(fx.age() + 11, fx::end);
            } else {
                gg.to(V.up(at, -blocks), rot(0), cs, 8);
                fx.on(fx.age() + 9, gg::remove);
                fx.on(fx.age() + 11, fx::end);
            }
        }

        private static double[] mix(double[] a, double[] b, double t) {
            return new double[] {a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
        }
    }
}
