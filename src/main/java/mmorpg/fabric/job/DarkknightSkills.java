package mmorpg.fabric.job;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Jobs;
import mmorpg.core.Weapon;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.Ult;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.Status;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vanilla.RigActor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-26 다크 나이트 — 명계불 집행관 (사용자 "다크나이트 먼가 스킬셋이 너무 촌티나는데 재 설계하자" · 카드: 촌티 = 검은 태양 · 일식 소재 · 스킬 구성 · 동작 →
 * 명계불 집행관, jobs.json advance darkknight — 팔라딘의 반전: 심판의 성뢰 대신 헬의 명계불로 낙인을 새기고 처형. 특성 「낙인」 JobTraits15): 고스트플레임 크래시 ·
 * 데스 마치 · 헬 그립 · 헬하임 아머 · 라스트 벨. 스킬 id 는 예전 그대로 (강화 · 그림 · 동작 열쇠 — crunch = 고스트플레임 크래시 · lunge = 데스 마치 · feast = 헬 그립
 * · frenzy = 헬하임 아머 · ult = 라스트 벨).
 * <p>
 * 그림 = 소울 리퍼 묶음 (el_soulreap — 창백한 청백 혼불 · 짙은 남빛: PhantomFx.lib) 의 혼불 · 망자의 손 · 해골 · 비명 · 사슬 · 처형 표식 · 빛기둥 + 바닐라 혼불 파티클
 * (soul_fire_flame · soul — 모드 없는 클라이언트에서도 같음). 라스트 벨의 거대한 망자 기사는 뼈 몸 배우 (RigActor — 3D 라 어느 쪽에서 봐도 보임). 화면은 흔들지 않음.
 */
final class DarkknightSkills {
    private DarkknightSkills() {}

    static final double[] GHOST = JobTraits15.GHOST;
    static final double[] GHOST_CORE = JobTraits15.GHOST_CORE;
    static final double[] DEEP = JobTraits15.DEEP;
    /** 거대한 망자 기사 (라스트 벨 — 뼈 몸 배우): 스킨 (검은 쇠 갑옷 · 혼불 눈 틈) · 몸 둘레 빛 */
    static final String KNIGHT_SKIN = "/assets/rpg/textures/entity/god/dead_knight.png";
    static final int KNIGHT_OUTLINE = 0x8FD2FF;
    /** 망치를 들지 않았을 때 거대한 기사가 드는 망치 */
    static final String HAMMER_FALLBACK = "rpg:hammer_l40_hero";

    static void register() {
        JobSystem.register("darkknight_crunch", DarkknightSkills::crunch);
        JobSystem.register("darkknight_lunge", DarkknightSkills::lunge);
        JobSystem.register("darkknight_feast", DarkknightSkills::feast);
        JobSystem.register("darkknight_frenzy", DarkknightSkills::frenzy);
        JobSystem.register("darkknight_ult", DarkknightSkills::ult);
    }

    /** 체력을 바침 (지금 체력 × frac — 최대 체력 floor 아래로는 안 깎임 · 가슴에서 피 대신 창백한 명계불이 터짐): 바친 체력 */
    static double pay(ServerPlayer sp, Jobs.Job j, double frac) {
        return JobTraits14.payBlood(sp, j, frac, GHOST, GHOST_CORE, "particle.soul_escape");
    }

    /** 체력을 바치는 스킬: 바치고 그 스킬이 새길 낙인 수 (바쳤으면 특성 paid — 2, 바닥이라 못 바쳤으면 1) */
    private static int payBrand(ServerPlayer sp, Jobs.Job j, Jobs.Skill k) {
        double got = pay(sp, j, k.num("cost", 0.1));
        return got > 0 ? (int) JobTraits15.trait(j, "paid", 2) : 1;
    }

    private static Vec3 ground(ServerLevel level, Vec3 p, double y) {
        return new Vec3(p.x, RuneKit.groundAt(level, p, y), p.z);
    }

    /** 발 앞 ahead 칸의 땅 */
    private static Vec3 groundAhead(ServerPlayer sp, Vec3 from, Vec3 f, double ahead) {
        return ground(sp.level(), V.add(from, f, ahead), from.y);
    }

    /** at 에서 가까운 적 (range 칸 — 가까운 순, max 명) */
    private static List<LivingEntity> nearestFoes(ServerPlayer sp, Vec3 at, double range, int max) {
        List<LivingEntity> list = new ArrayList<>();
        for (LivingEntity e : Kit.around(sp, at, range, 4)) if (e.isAlive() && !e.isRemoved()) list.add(e);
        list.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(at)));
        return list.size() > max ? new ArrayList<>(list.subList(0, max)) : list;
    }

    /** 겨눈 땅 (겨눈 적의 발밑 — range 칸, 없으면 앞 ahead 칸) */
    private static Vec3 aimedGround(ServerPlayer sp, double range, double ahead) {
        LivingEntity e = Kit.pickTarget(sp, range, 20);
        Vec3 c = sp.position();
        if (e != null && V.hdist(e.position(), c) <= range + 1) return ground(sp.level(), e.position(), e.getY());
        return groundAhead(sp, c, Kit.facingOf(sp), ahead);
    }

    /** 명계불 한 무더기 (땅 g 에 선 창백한 혼불 · 남빛 연기 · 바닐라 혼불 불티): 높이 약 size × 2 칸 */
    static void ghostFlame(ServerLevel level, Vec3 g, double size, double life, Jobs.Job j, Opt o) {
        JobFx.soul(level, V.up(g, size), size, j, life, o);
        if (RuneKit.fxQuota("dkGhostSmoke", 8)) JobFx.smoke(level, V.up(g, size * 2.0), size * 0.8, j, life + 0.2, Opt.of("dir", V.UP, "speed", 0.6, "alpha", 0.4));
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, g.x, g.y + size * 0.6, g.z, Math.max(2, (int) Math.round(7 * size)), size * 0.25, size * 0.3, size * 0.25,
                0.02);
    }

    /** 맞은 적의 명계불 (맞음 섬광 · 몸에 붙는 혼불 · 혼불 불티 — 적을 따라감) */
    private static void ghostHit(ServerPlayer sp, LivingEntity e, Jobs.Job j, double scale) {
        JobImpact.hit(sp, e, j, scale);
        if (!(e.level() instanceof ServerLevel el)) return;
        double pad = Kit.bodyPad(e);
        JobFx.soul(el, V.up(e.position(), (0.45 + pad * 0.3) * scale), (0.3 + pad * 0.2) * scale, j, 0.45, Opt.of("vel", RuneKit.entVel(e)));
        Vec3 b = Kit.bodyPoint(e);
        el.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, b.x, b.y, b.z, (int) Math.round(6 * scale), 0.25 + pad * 0.2, 0.35, 0.25 + pad * 0.2, 0.03);
    }

    /** 머리 위의 해골 비명 (처형 · 낙인이 가득 · 혼불이 터짐 — 해골 그림 4 ~ 5 칸: 턱이 벌어져 비명 → 연기로 흩어짐) */
    static void skullScream(LivingEntity e, Jobs.Job j, double size) {
        if (!(e.level() instanceof ServerLevel el)) return;
        JobFx.skull(el, RuneKit.overHead(e, 0.55), size + Kit.bodyPad(e) * 0.25, 4, 2, 0.45, false, Opt.of("vel", RuneKit.entVel(e)), j);
    }

    // ------------------------------------------------------------ 고스트플레임 크래시

    /**
     * 고스트플레임 크래시: 지금 체력 cost 를 바쳐 망치에 명계불이 붙고 → smashAt 틱에 앞 reach 칸 (arc°) 을 내려찍음 (smash) → wispFrom 틱에 땅에 남은 명계불이 혼불 wisps
     * 개로 갈라져 땅을 타고 둘레 wispRange 칸의 가까운 적을 쫓아가 wispAt 틱에 터짐 (wisp · 마법 — 적이 혼불보다 적으면 한 적에 여럿이 한 번에). 맞힌 적마다 낙인 +2
     * (바쳤으면). 그림: 망치의 명계불 · 내려찍기 (휘두른 자국 · 망치 자국 · 땅의 청백 금 · 혼불 셋) · 땅을 타는 혼불 (혼불 그림 + 땅의 혼불 불티 줄) · 터짐 (해골 비명)
     */
    static boolean crunch(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        int mark = payBrand(sp, j, k);
        String life = RuneKit.lifeToken(sp);
        ServerLevel level0 = sp.level();
        int smashAt = Math.max(2, (int) k.num("smashAt", 4));
        int wispFrom = Math.max(smashAt + 1, (int) k.num("wispFrom", smashAt + 2));
        int wispAt = Math.max(Math.max(smashAt + 10, wispFrom + 2), (int) k.num("wispAt", 16));
        RuneKit.Hand h = RuneKit.handOf(sp);
        JobFx.soul(level0, V.up(h.hand(), 0.3), 0.3, j, (smashAt + 2) / 20.0, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp)));
        SkillFx.play(level0, "particle.soul_escape", sp.position(), 0.8, 1.0);
        SkillFx.play(level0, "item.firecharge.use", sp.position(), 0.5, 0.5);
        RuneKit.later(Math.max(0, smashAt - 2), () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 f = Kit.facingOf(sp);
            JobFx.maulSwing(sp.level(), V.up(groundAhead(sp, sp.position(), f, 1.6), 0.05), 1.9, j, 0.3, JobFx.hide1p(sp));
        });
        Vec3[] impact = {null};
        RuneKit.later(smashAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 c = sp.position();
            Vec3 f = Kit.facingOf(sp);
            Vec3 g = groundAhead(sp, c, f, 1.6);
            impact[0] = g;
            JobFx.slash(sp, j, 2.2, 0.1, 2.0, 95.0, 0.22);
            JobFx.smash(lv, V.up(g, 0.05), 1.5, j, 0.45, Opt.empty());
            RuneKit.glowCrack(lv, g, 1.5, DEEP, GHOST, Opt.of("life", 1.2));
            for (int i = 0; i < 3; i++) ghostFlame(lv, ground(lv, V.add(g, V.turnY(f, -55 + 55 * i), 0.7), g.y), 0.34, 0.6, j, Opt.empty());
            lv.sendParticles(ParticleTypes.SOUL, g.x, g.y + 0.3, g.z, 8, 0.6, 0.2, 0.6, 0.02);
            SkillFx.play(lv, "mace.heavy_smash_ground", g, 0.9, 0.9);
            SkillFx.play(lv, "block.soul_sand.break", g, 0.6, 1.0);
            int[] cnt = {0};
            for (LivingEntity e : RuneKit.coneTargets(sp, k.num("reach", 3.5), k.num("arc", 120), 10)) {
                JobKit.strike(sp, e, j, P, k.num("smash", 1.6), false, false, life, 0, d -> {
                    JobTraits15.brand(sp, e, j, mark);
                    if (cnt[0]++ < 6) ghostHit(sp, e, j, 1.0);
                });
            }
        });
        RuneKit.later(wispFrom, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 f = Kit.facingOf(sp);
            Vec3 g = impact[0] != null ? impact[0] : groundAhead(sp, sp.position(), f, 1.6);
            int n = Math.max(1, (int) k.num("wisps", 3));
            int fly = Math.max(2, wispAt - wispFrom);
            List<LivingEntity> foes = nearestFoes(sp, g, k.num("wispRange", 8), n);
            SkillFx.play(lv, "particle.soul_escape", g, 1.1, 1.0);
            if (foes.isEmpty()) {
                // 쫓을 적이 없으면 앞으로 흩어져 꺼짐
                for (int i = 0; i < n; i++) {
                    Vec3 to = ground(lv, V.add(g, V.turnY(f, -35 + 35 * i), 4.5), g.y);
                    groundWisp(lv, g, () -> to, fly, j, i, n);
                }
                return;
            }
            int[] got = new int[foes.size()];
            for (int i = 0; i < n; i++) got[i % foes.size()]++;
            for (int q = 0; q < foes.size(); q++) {
                LivingEntity e = foes.get(q);
                int many = got[q];
                for (int w = 0; w < many; w++) groundWisp(lv, g, () -> e.isRemoved() ? g : e.position(), fly, j, w, many);
                RuneKit.later(fly, () -> {
                    if (!RuneKit.sameLife(sp, life) || !e.isAlive() || e.isRemoved()) return;
                    JobKit.strike(sp, e, j, P, k.num("wisp", 0.8) * many, true, false, life, 0, d -> {
                        JobTraits15.brand(sp, e, j, mark);
                        wispPop(sp, e, j, many);
                    });
                });
            }
        });
        return true;
    }

    /**
     * 땅을 타는 혼불 하나 (from → to(), fly 틱): 혼불 그림이 낮게 날아감 · 지나가는 땅에 혼불 불티 줄 (to 를 틱마다 다시 읽어 적을 따라감). idx / count = 여럿이
     * 한 적에게 갈 때 옆으로 벌어져 출발
     */
    private static void groundWisp(ServerLevel level, Vec3 from, java.util.function.Supplier<Vec3> to, int fly, Jobs.Job j, int idx, int count) {
        Vec3 end0 = to.get();
        Vec3 d = V.flat(V.sub(end0, from));
        double side = count > 1 ? (idx - (count - 1) / 2.0) * 0.8 : 0;
        Vec3 off = V.len(d) > 0.1 ? V.scale(V.rightOf(V.unit(d)), side) : Vec3.ZERO;
        Vec3 start = V.add(from, off, 1.0);
        double len = Math.max(0.6, V.len(V.sub(end0, start)));
        JobFx.soulFly(level, V.up(start, 0.45), V.up(end0, 0.45), len / (fly / 20.0), 0.34, j, Opt.empty());
        for (int t = 1; t < fly; t++) {
            int tt = t;
            RuneKit.later(t, () -> {
                double u = tt / (double) fly;
                Vec3 p0 = V.lerp(start, to.get(), u);
                Vec3 p = new Vec3(p0.x, RuneKit.groundAt(level, p0, p0.y) + 0.12, p0.z);
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 3, 0.1, 0.04, 0.1, 0.01);
                if (tt % 3 == 0) level.sendParticles(ParticleTypes.SOUL, p.x, p.y + 0.15, p.z, 1, 0.05, 0.05, 0.05, 0.01);
            });
        }
    }

    /** 혼불이 적에게 닿아 터짐 (청백 섬광 · 해골 비명 · 혼불 불티 · 소리) */
    private static void wispPop(ServerPlayer sp, LivingEntity e, Jobs.Job j, int many) {
        if (!(e.level() instanceof ServerLevel el)) return;
        Vec3 b = Kit.bodyPoint(e);
        double s = 0.8 + 0.2 * many + Kit.bodyPad(e) * 0.3;
        JobFx.burst(el, b, s, j, 0.3, Opt.of("vel", RuneKit.entVel(e)));
        ghostHit(sp, e, j, 0.9 + 0.15 * many);
        skullScream(e, j, 0.4 + 0.08 * many);
        el.sendParticles(ParticleTypes.SOUL, b.x, b.y, b.z, 4 + many * 2, 0.3, 0.4, 0.3, 0.03);
        if (RuneKit.fxQuota("dkWispPop" + sp.getId(), 2)) SkillFx.play(el, "particle.soul_escape", b, 1.3, 1.2);
    }

    // ------------------------------------------------------------ 데스 마치

    /**
     * 데스 마치: 땅이 갈라지며 망자의 손 hands 개가 길 양옆으로 줄지어 솟아 겨눈 적 (range 칸 — 없으면 가장 가까운 적 · 앞 fallback 칸) 까지 길을 냄 → dashAt 틱부터
     * steps 틱 동안 그 길을 질주해 적 앞에 섬 (밀려나지 않음) → slamAt 틱에 망치를 내려찍음 (slam · 낙인 +1) · 땅에서 솟은 손이 그 적을 붙잡음 (root 틱 묶음 — 보스는
     * 느려짐만). 묶였거나 타고 있으면 쓰지 않음
     */
    static boolean lunge(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        if (Status.isRooted(sp) || Kit.ridingAny(sp)) {
            Notify.notify(sp, "§c" + k.name() + " §7— 지금은 움직일 수 없습니다", 30);
            return false;
        }
        ServerLevel level0 = sp.level();
        String life = RuneKit.lifeToken(sp);
        int dashAt = Math.max(1, (int) k.num("dashAt", 2));
        int steps = Math.max(1, (int) k.num("steps", 4));
        int slamAt = Math.max(dashAt + steps + 1, (int) k.num("slamAt", 8));
        LivingEntity e = Kit.pickTarget(sp, k.num("range", 10), 20);
        if (e == null) {
            List<LivingEntity> near = nearestFoes(sp, sp.position(), k.num("fallback", 6) + 2, 1);
            e = near.isEmpty() ? null : near.get(0);
        }
        Vec3 c0 = sp.position();
        Vec3 dir = Kit.facingOf(sp);
        double want = k.num("fallback", 6);
        if (e != null) {
            Vec3 to = V.flat(V.sub(e.position(), c0));
            if (V.len(to) > 0.1) dir = V.unit(to);
            want = Math.max(0, V.len(to) - 1.3 - Kit.bodyPad(e));
        }
        double free = want > 0.3 ? Kit.reachFlat(level0, c0, dir, want) : 0;
        List<Kit.Spot> spots = free > 0.3 ? Kit.dashSpots(level0, c0, dir, free) : List.of();
        Vec3 stop = spots.isEmpty() ? c0 : spots.get(spots.size() - 1).p();
        mmorpg.fabric.Mmorpg.LOG.info("[dk-march] c0={} target={} want={} free={} spots={} stop={}", c0, e == null ? null : e.position(), want, free, spots.size(), stop);
        Vec3 f = dir;
        LivingEntity target = e;
        RpgCombat.setSteadfast(sp, slamAt + 3);
        Kit.noFall(sp, slamAt + 30);
        // 땅이 갈라짐: 발밑에서 과녁까지 청백 금 줄 · 출발 자리의 혼불
        Vec3 end = target != null ? ground(level0, target.position(), target.getY()) : ground(level0, V.add(c0, f, want), c0.y);
        JobFx.line(level0, V.up(c0, 0.06), V.up(end, 0.06), j, (slamAt + 6) / 20.0, Opt.of("alpha", 0.85));
        RuneKit.glowCrack(level0, c0, 1.0, DEEP, GHOST, Opt.of("life", 0.8));
        ghostFlame(level0, c0, 0.34, 0.5, j, Opt.empty());
        if (target != null) JobFx.target(level0, RuneKit.overHead(target, 0.6), 0.45 + Kit.bodyPad(target) * 0.2, j, V.scale(f, -1), 0, slamAt / 20.0 + 0.1, Opt.of(
                "vel", RuneKit.entVel(target)));
        SkillFx.play(level0, "entity.wither_skeleton.ambient", c0, 0.5, 1.0);
        SkillFx.play(level0, "block.soul_soil.break", c0, 0.6, 1.0);
        // 길 양옆으로 줄지어 솟는 망자의 손 (가까운 것부터 — 질주보다 조금 먼저)
        int hands = Math.max(2, (int) k.num("hands", 8));
        double len = Math.max(1.0, V.hdist(end, c0));
        Vec3 side = V.rightOf(f);
        for (int i = 0; i < hands; i++) {
            double s = len * (i + 1) / (hands + 1);
            double lr = i % 2 == 0 ? 1.0 : -1.0;
            Vec3 p = ground(level0, V.add(V.add(c0, f, s), side, lr * (0.95 + 0.15 * Kit.rand())), c0.y);
            int at = Math.min(dashAt + steps - 1, i * (dashAt + steps) / hands);
            RuneKit.later(at, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel lv = sp.level();
                JobFx.hand(lv, p, 0.42 + 0.06 * Kit.rand(), j, 0.95, Opt.empty());
                lv.sendParticles(ParticleTypes.SOUL, p.x, p.y + 0.2, p.z, 2, 0.2, 0.1, 0.2, 0.01);
            });
        }
        // 질주 (JobMove — 길 끝 stop 으로 · 끝에서 조금 느려짐)
        RuneKit.later(dashAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 from = sp.position();
            if (V.hdist(stop, from) > 0.3) JobMove.run(sp, JobMove.to(0, steps, p -> stop, JobMove.OUT));
            JobFx.dash(lv, V.up(from, 0.9), V.up(stop, 0.9), j, 0.35, JobFx.hide1p(sp));
            JobFx.speed(sp, j, 0.3, 0.9);
            SkillFx.play(lv, "entity.phantom.swoop", from, 0.7, 0.9);
        });
        for (int t = dashAt; t <= dashAt + steps; t++) {
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                Vec3 p = sp.position();
                sp.level().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y + 0.6, p.z, 5, 0.3, 0.5, 0.3, 0.02);
            });
        }
        RuneKit.later(Math.max(dashAt + 1, slamAt - 2), () -> {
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
            mmorpg.fabric.Mmorpg.LOG.info("[dk-march] slam at={} target={} dist={} x={}", c, target == null ? null : target.position(), target == null ? -1 : target.distanceTo(sp), x);
            Vec3 g = x != null ? ground(lv, x.position(), x.getY()) : groundAhead(sp, c, ff, 1.3);
            JobFx.slash(sp, j, 2.0, 0.15, 2.1, 95.0, 0.22);
            JobFx.smash(lv, V.up(g, 0.05), 1.8, j, 0.5, Opt.empty());
            RuneKit.glowCrack(lv, g, 1.6, DEEP, GHOST, Opt.of("life", 1.4));
            RuneKit.novaRing(lv, g, 0.6, 2.2, GHOST, GHOST_CORE, Opt.of("life", 0.4));
            PhantomFx.rocks(lv, V.up(g, 0.3), 5, 4.0, 0.16);
            lv.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, g.x, g.y + 0.4, g.z, 16, 0.6, 0.3, 0.6, 0.04);
            SkillFx.play(lv, "mace.heavy_smash_ground", g, 0.8, 1.0);
            SkillFx.play(lv, "entity.warden.attack_impact", g, 0.8, 0.8);
            if (x == null) return;
            int root = JobUpgrades.ticks(sp, k, "root", (int) k.num("root", 20));
            JobKit.strike(sp, x, j, P, k.num("slam", 2.4), false, false, life, 0, d -> {
                JobTraits15.brand(sp, x, j, 1);
                ghostHit(sp, x, j, 1.3);
                RuneKit.effect(x, "slowness", root, JobKit.isBoss(x) ? 1 : 10);
                // 발밑에서 솟아 붙잡는 손 둘 (앞뒤)
                if (x.level() instanceof ServerLevel el) {
                    Vec3 xg = ground(el, x.position(), x.getY());
                    double pad = Kit.bodyPad(x);
                    JobFx.hand(el, V.add(xg, ff, -0.35 - pad * 0.5), 0.55 + pad * 0.3, j, root / 20.0 + 0.2, Opt.empty());
                    JobFx.hand(el, V.add(xg, ff, 0.35 + pad * 0.5), 0.5 + pad * 0.3, j, root / 20.0 + 0.2, Opt.empty());
                }
            });
        });
        return true;
    }

    /** 앞 reach 칸 · arc° 의 가장 가까운 적 (없으면 null) */
    private static LivingEntity firstFront(ServerPlayer sp, double reach, double arc) {
        var cone = RuneKit.coneTargets(sp, reach, arc, 4);
        return cone.isEmpty() ? null : cone.get(0);
    }

    // ------------------------------------------------------------ 헬 그립

    /**
     * 헬 그립: 지금 체력 cost 를 바쳐 겨눈 곳 (range 칸 — 없으면 앞 ahead 칸) 땅이 갈라지며 거대한 망자의 손 (높이 약 6칸) 과 작은 손 여섯이 솟음 → grabAt 틱부터
     * every 틱마다 grabs 번 둘레 radius 칸 적을 움켜쥐어 가운데로 끌어당김 (grab · 마법 · 사슬 · 발밑의 손 — 다음 움켜쥠까지 묶임) → 마지막 움켜쥠 뒤 땅에 처형 표식이
     * 그어짐 → leapAt 틱에 손 위로 뛰어올라 crushAt 틱에 내려찍어 처형 (둘레 core 칸 crush · 큰 숫자 · 명계불 기둥). 맞힌 적마다 낙인 +2 (바쳤으면)
     */
    static boolean feast(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        int mark = payBrand(sp, j, k);
        String life = RuneKit.lifeToken(sp);
        ServerLevel level0 = sp.level();
        Vec3 c0 = sp.position();
        Vec3 f0 = Kit.facingOf(sp);
        Vec3 center = aimedGround(sp, k.num("range", 8), k.num("ahead", 4));
        int grabAt = Math.max(2, (int) k.num("grabAt", 6));
        int every = Math.max(10, (int) k.num("every", 10));
        int grabs = Math.max(1, (int) k.num("grabs", 3));
        int lastGrab = grabAt + every * (grabs - 1);
        int crushAt = Math.max(lastGrab + 10, (int) k.num("crushAt", 38));
        int leapAt = Math.max(lastGrab + 1, Math.min(crushAt - 6, (int) k.num("leapAt", 28)));
        double r = k.num("radius", 5);
        RpgCombat.setSteadfast(sp, 8);
        // 왼손으로 땅을 움켜쥠: 발 앞 혼불 · 겨눈 곳까지 땅을 타는 청백 줄 · 땅이 갈라지며 명계의 빛 · 둘레 고리 · 솟는 혼
        Vec3 g0 = groundAhead(sp, c0, f0, 1.0);
        ghostFlame(level0, g0, 0.3, 0.5, j, Opt.empty());
        JobFx.line(level0, V.up(g0, 0.08), V.up(center, 0.08), j, 0.45, Opt.of("alpha", 0.85));
        RuneKit.glowCrack(level0, center, r * 0.6, DEEP, GHOST, Opt.of("life", crushAt / 20.0 + 0.3, "v", 1.0));
        JobFx.halo(level0, V.up(center, 0.06), r, j, (crushAt + 2) / 20.0, Opt.of("alpha", 0.8));
        level0.sendParticles(ParticleTypes.SOUL, center.x, center.y + 0.3, center.z, 20, r * 0.4, 0.1, r * 0.4, 0.02);
        SkillFx.play(level0, "entity.wither_skeleton.ambient", c0, 0.6, 0.9);
        SkillFx.play(level0, "particle.soul_escape", center, 0.6, 1.0);
        SkillFx.play(level0, "block.soul_soil.break", center, 0.5, 1.0);
        // 거대한 손 (가운데 — 솟아 움켜쥐고 처형 때 가라앉음) · 둘레의 작은 손 여섯
        RuneKit.later(2, () -> {
            if (RuneKit.sameLife(sp, life)) JobFx.hand(sp.level(), center, 1.5, j, (crushAt - 2 + 4) / 20.0, Opt.empty());
        });
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2 * i / 6 + 0.3;
            Vec3 p = ground(level0, V.add(center, new Vec3(Math.cos(a), 0, Math.sin(a)), r * 0.62), center.y);
            int at = 3 + i % 3;
            RuneKit.later(at, () -> {
                if (RuneKit.sameLife(sp, life)) JobFx.hand(sp.level(), p, 0.5, j, (crushAt - at) / 20.0, Opt.empty());
            });
        }
        for (int i = 0; i < grabs; i++) {
            int ii = i;
            RuneKit.later(grabAt + every * i, () -> {
                if (RuneKit.sameLife(sp, life)) gripGrab(sp, j, k, P, center, r, ii, mark, life);
            });
        }
        // 처형 표식: 마지막 움켜쥠에 붓 획 둘이 그어짐 → 맥동 → 처형 때 번쩍 (gripCrush)
        double core = k.num("core", 3);
        RuneKit.later(lastGrab, () -> {
            if (RuneKit.sameLife(sp, life)) JobFx.xmark(sp.level(), center, core * 1.1, 0, 3, Math.max(0.15, (leapAt - lastGrab) / 20.0), false, Opt.empty(), GHOST,
                    GHOST_CORE);
        });
        RuneKit.later(leapAt, () -> {
            if (RuneKit.sameLife(sp, life)) JobFx.xmark(sp.level(), center, core * 1.1, 3, 3, (crushAt - leapAt) / 20.0, true, Opt.empty(), GHOST, GHOST_CORE);
        });
        // 뛰어오름 (손 위로 — 가운데 바로 앞에 내려앉음)
        JobKit.motionLater(sp, "darkknight_feast:leap", leapAt, life);
        RuneKit.later(leapAt, () -> {
            if (!RuneKit.sameLife(sp, life) || Status.isRooted(sp) || Kit.ridingAny(sp)) return;
            Vec3 at = sp.position();
            Vec3 toMe = V.flat(V.sub(at, center));
            Vec3 land = V.len(toMe) > 1.2 ? ground(sp.level(), V.add(center, V.unit(toMe), 0.9), center.y) : at;
            RpgCombat.setSteadfast(sp, crushAt - leapAt + 4);
            JobMove.run(sp, JobMove.hop(0, crushAt - leapAt, p -> land, 2.2));
            ghostFlame(sp.level(), at, 0.34, 0.5, j, Opt.empty());
            SkillFx.play(sp.level(), "entity.phantom.flap", at, 0.6, 1.0);
        });
        RuneKit.later(crushAt - 2, () -> {
            if (RuneKit.sameLife(sp, life)) JobFx.maulSwing(sp.level(), V.up(center, 0.05), 2.2, j, 0.3, JobFx.hide1p(sp));
        });
        RuneKit.later(crushAt, () -> {
            if (RuneKit.sameLife(sp, life)) gripCrush(sp, j, k, P, center, mark, life);
        });
        return true;
    }

    /** 움켜쥠 한 번 (i 번째): 조여 드는 고리 · 적에서 가운데로 사슬 · 발밑의 손 · 둘째에 비명, 둘레 r 칸 적을 끌어당기며 짓누름 (grab · 마법 · 다음까지 묶임) */
    private static void gripGrab(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P, Vec3 center, double r, int i, int mark, String life) {
        ServerLevel level = sp.level();
        JobFx.ring(level, V.up(center, 0.1), r, j, true, 0.4, Opt.of("alpha", 0.85));
        if (i == 1) JobFx.wail(level, V.up(center, 2.4), 1.1, j, 0.6, Opt.empty());
        level.sendParticles(ParticleTypes.SOUL, center.x, center.y + 1.0, center.z, 6, 1.0, 0.8, 1.0, 0.02);
        SkillFx.play(level, "entity.warden.heartbeat", center, 0.7 + i * 0.1, 1.0);
        SkillFx.play(level, "block.chain.place", center, 0.6 + i * 0.1, 1.0);
        int[] cnt = {0};
        int hold = Math.max(4, (int) k.num("every", 10));
        for (LivingEntity e : Kit.around(sp, center, r, 3)) {
            if (JobKit.pushable(e) && V.hdist(e.position(), center) > 1.0) JobKit.reel(sp, e, () -> center, 1.6, 5, 0.9, life);
            if (cnt[0]++ < 6 && e.level() instanceof ServerLevel el) {
                JobFx.chain(el, Kit.bodyPoint(e), V.up(center, 1.3), j, 0.5, 0.45, Opt.empty());
                JobFx.hand(el, ground(el, e.position(), e.getY()), 0.38 + Kit.bodyPad(e) * 0.2, j, 0.5, Opt.of("vel", RuneKit.entVel(e)));
            }
            JobKit.strike(sp, e, j, P, k.num("grab", 0.8), true, false, life, 0, d -> {
                JobTraits15.brand(sp, e, j, mark);
                RuneKit.effect(e, "slowness", hold, JobKit.isBoss(e) ? 1 : 10);
                if (e.level() instanceof ServerLevel el) {
                    Vec3 b = Kit.bodyPoint(e);
                    el.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, b.x, b.y, b.z, 4, 0.25, 0.3, 0.25, 0.02);
                }
            });
        }
    }

    /** 처형: 망치로 내려찍음 — 처형 표식이 번쩍 · 명계불 기둥 · 청백 금 · 충격 고리 · 둘레 혼불 · 돌 조각 · 해골 비명, 둘레 core 칸 (crush · 큰 숫자) */
    private static void gripCrush(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P, Vec3 center, int mark, String life) {
        ServerLevel level = sp.level();
        double core = k.num("core", 3);
        JobFx.slash(sp, j, 1.6, 0.2, 2.4, 95.0, 0.24);
        JobFx.smash(level, V.up(center, 0.05), core, j, 0.6, Opt.empty());
        JobFx.xmark(level, center, core * 1.1, 6, 2, 0.6, false, Opt.empty(), GHOST, GHOST_CORE);
        PhantomFx.pillar(level, PhantomFx.SOULREAP, center, 6.5, 1);
        RuneKit.novaRing(level, center, 0.8, core / 0.8 - 1, GHOST, GHOST_CORE, Opt.of("life", 0.45));
        RuneKit.glowCrack(level, center, core, DEEP, GHOST, Opt.of("life", 1.6));
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2 * i / 6 + Kit.rand() * 0.4;
            ghostFlame(level, ground(level, V.add(center, new Vec3(Math.cos(a), 0, Math.sin(a)), core * 0.75), center.y), 0.45, 0.7, j, Opt.empty());
        }
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x, center.y + 0.5, center.z, 40, core * 0.4, 0.4, core * 0.4, 0.06);
        level.sendParticles(ParticleTypes.SOUL, center.x, center.y + 0.8, center.z, 14, core * 0.3, 0.6, core * 0.3, 0.04);
        PhantomFx.rocks(level, V.up(center, 0.3), 8, 5.0, 0.2);
        SkillFx.play(level, "mace.heavy_smash_ground", center, 0.6, 1.0);
        SkillFx.play(level, "entity.warden.attack_impact", center, 0.7, 0.9);
        SkillFx.play(level, "particle.soul_escape", center, 0.5, 1.2);
        int[] cnt = {0};
        for (LivingEntity e : Kit.around(sp, center, core, 3)) {
            JobKit.strike(sp, e, j, P, k.num("crush", 4.8), false, true, life, 0, d -> {
                JobTraits15.brand(sp, e, j, mark);
                if (cnt[0]++ < 6) {
                    ghostHit(sp, e, j, 1.4);
                    skullScream(e, j, 0.5);
                }
            });
        }
    }

    // ------------------------------------------------------------ 헬하임 아머

    /**
     * 헬하임 아머: dur 틱 태세 — 지금 체력 cost 를 바쳐 (바닥 20%) 갑옷 틈마다 명계불이 터져 나옴 (몸의 혼불 띠 · 어깨 · 등 · 발밑 고리 · 비명 지르며 흩어지는 망령).
     * 망치 평타에 명계불 (평타 + 위력 × flame — JobTraits15) · 평타가 낙인 +brand · 준 피해 × steal 흡혈 · 밀려나지 않음
     */
    static boolean frenzy(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        int dur = JobUpgrades.ticks(sp, k, "dur", 200); // 0.31.0 강화: 지속
        pay(sp, j, k.num("cost", 0.5));
        JobTraits.startStance(sp, k, dur);
        RpgCombat.setSteadfast(sp, dur);
        ServerLevel level = sp.level();
        Vec3 c = sp.position();
        Opt self = JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp));
        JobFx.aura(sp, j, 2.6, 0.9, 0.9);
        for (Vec3 p : JobTraits15.armorGaps(sp)) JobFx.soul(level, p, 0.3, j, 0.8, self);
        RuneKit.novaRing(level, c, 0.6, 3.5, GHOST, GHOST_CORE, Opt.of("life", 0.5));
        JobFx.halo(level, V.up(c, 0.06), 2.6, j, 0.8, Opt.of("alpha", 0.8));
        JobFx.wail(level, V.up(c, 1.8), 1.1, j, 0.6, self);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, c.x, c.y + 1.0, c.z, 30, 0.4, 0.8, 0.4, 0.04);
        level.sendParticles(ParticleTypes.SOUL, c.x, c.y + 1.2, c.z, 10, 0.5, 0.6, 0.5, 0.03);
        JobFx.eyeRing(sp, j, 2.4, 1.0, 0.5);
        RuneKit.selfCue(sp, GHOST, GHOST_CORE, false);
        SkillFx.play(level, "particle.soul_escape", c, 0.6, 1.2);
        SkillFx.play(level, "entity.wither.ambient", c, 1.4, 0.35);
        SkillFx.play(level, "item.armor.equip_netherite", c, 0.7, 1.0);
        return true;
    }

    // ------------------------------------------------------------ 라스트 벨

    /**
     * 라스트 벨: 하늘이 명계빛으로 물들고 (rpg:ult_bell) 발밑 · 앞의 처형대 (앞 ahead 칸 — 둘레 zone 칸) 에 청백 고리 → 등 뒤 오른쪽 땅에서 거대한 망자 기사 (뼈 몸 배우 —
     * giant 배) 가 솟아 망치를 치켜듦 → tollAt 틱부터 every 틱마다 명계의 종이 tolls 번 울림 (둘레 radius 칸 적을 처형대로 끌어당김 · toll · 마법 · 낙인 +1) → 처형대에
     * 처형 표식이 그어짐 → chopAt 틱에 기사가 단두대처럼 내리침 (처형대 둘레 zone 칸 chop · stun 틱 기절 · 큰 숫자 · 낙인 +1) → 체력 execute + 낙인 하나당 executePer
     * 아래가 된 적은 처형 (보스 제외)
     */
    static boolean ult(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        String life = RuneKit.lifeToken(sp);
        ServerLevel level0 = sp.level();
        Vec3 c0 = sp.position();
        Vec3 f0 = Kit.facingOf(sp);
        int tollAt = Math.max(2, (int) k.num("tollAt", 10));
        int every = Math.max(10, (int) k.num("every", 10));
        int tolls = Math.max(1, (int) k.num("tolls", 3));
        int lastToll = tollAt + every * (tolls - 1);
        int chopAt = Math.max(lastToll + 10, (int) k.num("chopAt", 46));
        double radius = k.num("radius", 9);
        double zoneR = k.num("zone", 4.5);
        Vec3 zone = groundAhead(sp, c0, f0, k.num("ahead", 3.5));
        Ult.sky(level0, c0, "rpg:ult_bell", chopAt + 30);
        RpgCombat.setSteadfast(sp, chopAt + 4);
        JobFx.eyeRing(sp, j, 2.4, 1.1, 0.5);
        JobFx.aura(sp, j, 3.0, 0.9, 0.9);
        JobFx.halo(level0, V.up(c0, 0.06), radius, j, (chopAt + 6) / 20.0, Opt.of("alpha", 0.55));
        JobFx.halo(level0, V.up(zone, 0.07), zoneR, j, (chopAt + 6) / 20.0, Opt.of("alpha", 0.9));
        level0.sendParticles(ParticleTypes.SOUL, c0.x, c0.y + 0.4, c0.z, 24, radius * 0.35, 0.2, radius * 0.35, 0.02);
        SkillFx.play(level0, "block.bell.resonate", c0, 0.5, 1.0);
        SkillFx.play(level0, "entity.warden.sonic_charge", c0, 0.6, 0.5);
        RuneKit.Hand h = RuneKit.handOf(sp);
        JobFx.soul(level0, V.up(h.hand(), 0.3), 0.4, j, 0.9, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp)));
        DeadKnight knight = new DeadKnight(sp, life, j, c0, f0, zone, k.num("giant", 4.4), chopAt);
        for (int i = 0; i < tolls; i++) {
            int ii = i;
            RuneKit.later(tollAt + every * i, () -> {
                if (RuneKit.sameLife(sp, life)) toll(sp, j, k, P, zone, radius, ii, knight, life);
            });
        }
        // 처형대의 처형 표식: 그어짐 → 맥동 → 단두대 때 번쩍 (chop)
        RuneKit.later(chopAt - 14, () -> {
            if (RuneKit.sameLife(sp, life)) JobFx.xmark(sp.level(), zone, zoneR, 0, 3, 0.3, false, Opt.empty(), GHOST, GHOST_CORE);
        });
        RuneKit.later(chopAt - 8, () -> {
            if (RuneKit.sameLife(sp, life)) JobFx.xmark(sp.level(), zone, zoneR, 3, 3, 0.4, true, Opt.empty(), GHOST, GHOST_CORE);
        });
        JobKit.motionLater(sp, "darkknight_ult:chop", chopAt - 4, life);
        RuneKit.later(chopAt, () -> {
            if (RuneKit.sameLife(sp, life)) chop(sp, j, k, P, zone, zoneR, knight, life);
            else knight.end();
        });
        return true;
    }

    /** 종이 울림 (i 번째): 종소리 · 발밑에서 퍼지는 청백 물결 · 땅에서 솟는 비명 · 기사의 빛, 둘레 radius 칸 적을 처형대로 끌어당김 (toll · 마법 · 낙인 +1) */
    private static void toll(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P, Vec3 zone, double radius, int i, DeadKnight knight, String life) {
        ServerLevel level = sp.level();
        Vec3 c = sp.position();
        SkillFx.play(level, "block.bell.use", c, 0.5 + 0.08 * i, 1.4);
        SkillFx.play(level, "block.bell.resonate", c, 0.6 + 0.1 * i, 0.8);
        RuneKit.novaRing(level, c, 0.8, radius / 0.8 - 1, GHOST, GHOST_CORE, Opt.of("life", 0.6));
        RuneKit.novaRing(level, V.up(c, 1.6), 0.6, 2.4, GHOST, GHOST_CORE, Opt.of("life", 0.45, "dir", Kit.facingOf(sp)));
        for (int q = 0; q < 2; q++) {
            double a = Kit.rand() * Math.PI * 2;
            double d = radius * (0.35 + 0.5 * Kit.rand());
            Vec3 p = ground(level, V.add(c, new Vec3(Math.cos(a), 0, Math.sin(a)), d), c.y);
            JobFx.wail(level, V.up(p, 1.2), 0.9, j, 0.6, Opt.of("dir", V.UP, "speed", 1.2));
            level.sendParticles(ParticleTypes.SOUL, p.x, p.y + 0.4, p.z, 4, 0.3, 0.3, 0.3, 0.03);
        }
        knight.pulse();
        int[] cnt = {0};
        for (LivingEntity e : Kit.around(sp, c, radius, 4)) {
            if (JobKit.pushable(e) && V.hdist(e.position(), zone) > 1.0) JobKit.reel(sp, e, () -> zone, 2.2, 6, 1.0, life);
            JobKit.strike(sp, e, j, P, k.num("toll", 2), true, false, life, 0, d -> {
                JobTraits15.brand(sp, e, j, 1);
                if (cnt[0]++ < 6 && e.level() instanceof ServerLevel el) {
                    JobFx.soulFly(el, Kit.bodyPoint(e), knight.chest(), 10, 0.2, j, Opt.empty());
                    Vec3 b = Kit.bodyPoint(e);
                    el.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, b.x, b.y, b.z, 4, 0.25, 0.3, 0.25, 0.02);
                }
            });
        }
    }

    /**
     * 단두대: 기사의 망치가 처형대에 내리꽂힘 — 처형 표식 번쩍 · 망치 자국 · 명계불 기둥 다섯 · 충격 고리 둘 · 청백 금 · 빛살 · 화면 번쩍 (청백) · 둘레 혼불 · 돌 조각,
     * 처형대 둘레 zone 칸 (chop · stun 기절 · 큰 숫자 · 낙인 +1) → 처형 (JobTraits15.executeLow)
     */
    private static void chop(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P, Vec3 zone, double zoneR, DeadKnight knight, String life) {
        ServerLevel level = sp.level();
        knight.chopped();
        JobFx.xmark(level, zone, zoneR, 6, 2, 0.7, false, Opt.empty(), GHOST, GHOST_CORE);
        JobFx.smash(level, V.up(zone, 0.05), zoneR, j, 0.7, Opt.empty());
        PhantomFx.pillar(level, PhantomFx.SOULREAP, zone, 9.0, 1);
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 2 * i + 0.4;
            PhantomFx.pillar(level, PhantomFx.SOULREAP, ground(level, V.add(zone, new Vec3(Math.cos(a), 0, Math.sin(a)), zoneR * 0.7), zone.y), 5.0, 1);
        }
        RuneKit.novaRing(level, zone, 1.0, zoneR / 1.0 - 1, GHOST, GHOST_CORE, Opt.of("life", 0.55));
        RuneKit.novaRing(level, zone, 1.2, zoneR * 1.8 / 1.2 - 1, GHOST, GHOST_CORE, Opt.of("life", 0.8, "alpha", 0.6));
        RuneKit.glowCrack(level, zone, zoneR, DEEP, GHOST, Opt.of("life", 2.0));
        RuneKit.godRays(sp, level, zone, zoneR * 0.6, 8, GHOST, GHOST_CORE, Opt.of("h", 12.0, "life", 0.9, "alpha", 0.8, "skipNear", true));
        Ult.flash(level, zone, GHOST, Opt.of("time", new double[] {0.03, 0.05, 0.4}), sp);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8;
            ghostFlame(level, ground(level, V.add(zone, new Vec3(Math.cos(a), 0, Math.sin(a)), zoneR * 0.8), zone.y), 0.6, 0.9, j, Opt.empty());
        }
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, zone.x, zone.y + 0.6, zone.z, 70, zoneR * 0.4, 0.5, zoneR * 0.4, 0.08);
        level.sendParticles(ParticleTypes.SOUL, zone.x, zone.y + 1.0, zone.z, 24, zoneR * 0.35, 0.8, zoneR * 0.35, 0.05);
        PhantomFx.rocks(level, V.up(zone, 0.3), 14, 6.0, 0.24);
        SkillFx.play(level, "block.bell.use", zone, 0.4, 1.6);
        SkillFx.play(level, "mace.heavy_smash_ground", zone, 0.5, 1.2);
        SkillFx.play(level, "entity.generic.explode", zone, 0.5, 0.9);
        SkillFx.play(level, "particle.soul_escape", zone, 0.5, 1.4);
        int stun = JobUpgrades.ticks(sp, k, "stun", (int) k.num("stun", 20));
        int[] cnt = {0};
        for (LivingEntity e : Kit.around(sp, zone, zoneR, 4)) {
            JobKit.strike(sp, e, j, P, k.num("chop", 26), false, true, life, 0, d -> {
                JobTraits15.brand(sp, e, j, 1);
                boolean fx = cnt[0]++ < 6;
                if (fx) ghostHit(sp, e, j, 1.6);
                if (!JobTraits15.executeLow(sp, e, j, k.num("execute", 0.1), k.num("executePer", 0.05))) {
                    JobTraits4.stun(e, j, stun);
                    if (fx) skullScream(e, j, 0.55);
                }
            });
        }
    }

    /** 이 사람이 든 망치의 아이템 모델 (거대한 기사가 같은 망치를 듦 — 망치가 아니면 기본 망치) */
    private static String hammerModel(ServerPlayer sp) {
        ItemStack st = sp.getMainHandItem();
        Weapon w = RpgCombat.weaponOf(st);
        Identifier id = st.isEmpty() ? null : st.get(DataComponents.ITEM_MODEL);
        return id != null && w != null && "hammer".equals(w.type()) ? id.toString() : HAMMER_FALLBACK;
    }

    /**
     * 라스트 벨의 거대한 망자 기사 (뼈 몸 배우 RigActor — 검은 쇠 갑옷 · 혼불 눈 틈 · 몸 둘레 청백 빛, 3D 라 어느 쪽에서 봐도 보임): 쓴 사람의 등 뒤 오른쪽 땅에서
     * 명계불 기둥과 함께 솟아 (scale 배까지 커짐) 처형대를 보고 망치를 치켜듦 (다크 나이트 라스트 벨 동작) → chopAt 5틱 전에 내리치는 동작 → 내리친 채 잠깐 →
     * 줄어들며 혼불로 흩어짐. 몸에서 혼불 불티가 피어오름
     */
    static final class DeadKnight {
        final ServerPlayer sp;
        final String life;
        final Jobs.Job j;
        final Vec3 at;
        final double scale;
        final RigActor actor;
        boolean done;

        DeadKnight(ServerPlayer sp, String life, Jobs.Job j, Vec3 c0, Vec3 f0, Vec3 zone, double scale, int chopAt) {
            this.sp = sp;
            this.life = life;
            this.j = j;
            this.scale = scale;
            ServerLevel level = sp.level();
            Vec3 p = V.add(V.add(c0, f0, -1.2), V.rightOf(f0), 2.2);
            this.at = new Vec3(p.x, RuneKit.groundAt(level, p, c0.y), p.z);
            Vec3 d = V.flat(V.sub(zone, at));
            if (V.len(d) < 0.1) d = f0;
            float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
            this.actor = RigActor.spawn(level, at, yaw, new RigActor.Look(KNIGHT_SKIN, false, null, hammerModel(sp), null).bright()).outline(KNIGHT_OUTLINE);
            actor.scaleTo(0.6F);
            actor.play("jb_darkknight_ult", 1F);
            // 솟음: 발밑의 명계불 기둥 · 갈라지는 땅 · 혼 → 2틱마다 커짐 (16틱에 scale 배)
            PhantomFx.pillar(level, PhantomFx.SOULREAP, at, 4.0 + scale, 1);
            RuneKit.glowCrack(level, at, 2.2, DEEP, GHOST, Opt.of("life", 2.4));
            level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 0.5, at.z, 20, 0.8, 0.6, 0.8, 0.04);
            SkillFx.play(level, "entity.wither.spawn", at, 0.7, 0.3);
            for (int t = 2; t <= 16; t += 2) {
                int tt = t;
                RuneKit.later(t, () -> {
                    if (done) return;
                    if (!RuneKit.sameLife(sp, life)) {
                        end();
                        return;
                    }
                    double u = tt / 16.0;
                    actor.scaleTo((float) (0.6 + (scale - 0.6) * (1 - (1 - u) * (1 - u))));
                });
            }
            // 몸에서 피어오르는 혼불 불티 (4틱마다 — 기사의 크기만큼 넓게)
            for (int t = 4; t < chopAt + 12; t += 4) {
                RuneKit.later(t, () -> {
                    if (done || !RuneKit.sameLife(sp, life)) return;
                    ServerLevel lv = sp.level();
                    double s = scale;
                    lv.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + s * 1.0, at.z, 8, s * 0.22, s * 0.45, s * 0.22, 0.02);
                    lv.sendParticles(ParticleTypes.SOUL, at.x, at.y + s * 1.5, at.z, 2, s * 0.2, s * 0.3, s * 0.2, 0.02);
                });
            }
            RuneKit.later(Math.max(17, chopAt - 5), () -> {
                if (!done && RuneKit.sameLife(sp, life)) actor.play("jb_darkknight_ult_chop", 1F);
            });
        }

        /** 가슴 (혼이 빨려 드는 자리) */
        Vec3 chest() {
            return V.up(at, scale * 1.35);
        }

        /** 종이 울릴 때: 가슴의 혼불 · 둘레 고리 */
        void pulse() {
            if (done) return;
            ServerLevel lv = sp.level();
            JobFx.soul(lv, chest(), 0.5 + scale * 0.12, j, 0.5, Opt.empty());
            RuneKit.novaRing(lv, V.up(at, 0.1), 1.0, 1.6, GHOST, GHOST_CORE, Opt.of("life", 0.4, "alpha", 0.7));
        }

        /** 내리쳤음: 12틱 뒤 줄어들기 시작해 혼불로 흩어짐 */
        void chopped() {
            if (done) return;
            RuneKit.later(12, () -> {
                if (!done) actor.scaleTo((float) (scale * 0.75));
            });
            RuneKit.later(16, () -> {
                if (done) return;
                actor.scaleTo((float) (scale * 0.25));
                ServerLevel lv = sp.level();
                lv.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + scale * 0.9, at.z, 40, scale * 0.25, scale * 0.5, scale * 0.25, 0.05);
                lv.sendParticles(ParticleTypes.SOUL, at.x, at.y + scale * 1.2, at.z, 16, scale * 0.25, scale * 0.4, scale * 0.25, 0.04);
                SkillFx.play(lv, "particle.soul_escape", at, 0.6, 1.2);
            });
            RuneKit.later(20, this::end);
        }

        void end() {
            if (done) return;
            done = true;
            actor.remove();
        }
    }
}
