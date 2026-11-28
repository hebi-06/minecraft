package mmorpg.fabric.job;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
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
 * 2026-11-28 수호기사 각성 이그드라실 워든 (피닉스 가드 자리 — 사용자 "전사 각성과 수호기사 각성을 추가할거임", 고른 컨셉: 특성 "막을 때 뿌리가 내려 밀려나지 않고 막은 피해
 * 일부가 아군 회복" · ① 뿌리가 적을 묶어 끌어옴 (도발) ② 나무 방패로 돌진 ③ 가시덩굴 고리 ④ 태세: 나무 껍질 갑옷 ⑤ 궁: 거대한 세계수 뿌리가 솟아 요새 · 색: 이끼 초록 ·
 * 나무껍질 갈색 · 꽃빛): 루트 그래스프 · 오크 램 · 쏜 바인드 · 바크 아머 · 월드 트리 포트리스. 특성 「뿌리 내림」 · 바크 아머의 가시 · 수액은 JobTraits15. 뿌리는 3D
 * (tools/vfx_hd.py world_root), 덩굴 · 꽃 · 가시 고리는 칠한 그림 (세계수 묶음 el_grove). 몸 쓰는 직업 기준 (제 몸 · 방패), 화면은 흔들지 않음.
 */
final class WardenSkills {
    private WardenSkills() {}

    static final double[] MOSS = JobTraits15.MOSS;
    static final double[] BLOSSOM = JobTraits15.BLOSSOM;
    static final double[] SAP = JobTraits15.SAP;
    /** 세계수 뿌리 모델: 밑동 (땅에 닿는 자리) · 크기 1 의 높이 (칸) */
    static final double[] ROOT_BASE = {8, -14, 8};
    static final double ROOT_H = 40 / 16.0;

    static void register() {
        JobSystem.register("yggwarden_grasp", WardenSkills::grasp);
        JobSystem.register("yggwarden_ram", WardenSkills::ram);
        JobSystem.register("yggwarden_thorns", WardenSkills::thorns);
        JobSystem.register("yggwarden_bark", WardenSkills::bark);
        JobSystem.register("yggwarden_ult", WardenSkills::ult);
    }

    // ------------------------------------------------------------ 3D 세계수 뿌리

    /** 뿌리 회전: 모델 +Y = up (자라는 쪽) · 끝이 휘는 쪽 (모델 −Z) = bend */
    static Quaternionf rootPose(Vec3 up, Vec3 bend) {
        return JobAxe3d.pose(up, bend);
    }

    /**
     * 3D 세계수 뿌리 하나 (tools/vfx_hd.py world_root): 밑동 g 에서 rise 틱 동안 솟음 (크기 0.08 → scale · 밑동은 땅) · 자라는 쪽 up · 끝이 휘는 쪽 bend → hold 틱 서 있다 sink
     * 틱 동안 땅 속으로 가라앉으며 작아짐. viewers = 볼 사람 (null = 모두). 소품 (부른 쪽이 더 움직일 수 있음)
     */
    static Vfx.Prop root(ServerLevel level, Vec3 g, Vec3 up, Vec3 bend, double scale, int rise, int hold, int sink, Predicate<ServerPlayer> viewers) {
        int r = Math.max(1, rise);
        Vfx.Fx fx = viewers == null ? RuneProps.fx(level, g, r + hold + sink + 4) : Vfx.at(level, g, r + hold + sink + 4, viewers);
        Quaternionf q = rootPose(up, bend);
        Vfx.Prop p = RuneProps.prop(fx, RuneProps.WORLD_ROOT, g, ROOT_BASE, q, scale * 0.08, MOSS, BLOSSOM);
        fx.on(1, () -> p.to(g, q, scale, r));
        fx.on(r + hold, () -> p.to(V.add(g, up, -ROOT_H * scale * 0.9), q, scale * 0.3, Math.max(1, sink)));
        fx.on(r + hold + Math.max(1, sink) + 1, p::remove);
        return p;
    }

    /** 뿌리 끝 (밑동 g · 자라는 쪽 up · 크기 scale — 휨은 셈하지 않음) */
    static Vec3 rootTip(Vec3 g, Vec3 up, double scale) {
        return V.add(g, up, ROOT_H * scale * 0.92);
    }

    // ------------------------------------------------------------ 루트 그래스프

    /**
     * 루트 그래스프: slamAt 틱에 방패로 앞 땅을 내리침 → graspAt 틱에 앞 reach 칸 (arc°) 의 적 발밑에서 3D 뿌리가 솟아 휘감음 (grasp · taunt 틱 도발) → pullTicks 틱
     * 동안 내 앞으로 pull 칸 끌어옴 (뿌리가 같이 끌려옴 — 밀 수 있는 적만) · 방패에서 적에게 뻗는 덩굴
     */
    static boolean grasp(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level0 = sp.level();
        String life = RuneKit.lifeToken(sp);
        int slamAt = Math.max(1, (int) k.num("slamAt", 4));
        int graspAt = Math.max(slamAt + 1, (int) k.num("graspAt", 8));
        double reach = k.num("reach", 6);
        double arc = k.num("arc", 100);
        RpgCombat.setSteadfast(sp, graspAt + 4);
        JobFx.charge(sp, j, new Vec3(0.0, 2.3, 0.2), slamAt, 0.5);
        SkillFx.play(level0, "item.shield.block", sp.position(), 0.7, 0.8);
        RuneKit.later(slamAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 f = Kit.facingOf(sp);
            Vec3 g = EarthFx.ground(lv, V.add(sp.position(), f, 1.2));
            // 방패로 내리침: 땅의 가시 고리 · 흙먼지 · 앞으로 뻗는 뿌리 줄기 (땅을 타고 부채꼴로)
            JobFx.smash(lv, V.up(g, 0.05), 1.4, j, 0.4, Opt.empty());
            JobFx.dirt(lv, g, j, 6, 3, EarthFx.DUST);
            for (int i = -1; i <= 1; i++) {
                Vec3 d = V.add(V.scale(f, Math.cos(Math.toRadians(i * arc / 3))), V.rightOf(f), Math.sin(Math.toRadians(i * arc / 3)));
                EarthFx.rift(lv, g, d, reach - 1.0, JobKit.glow(j), 0.6, 40);
            }
            SkillFx.play(lv, "item.mace.smash_ground", g, 0.9, 0.8);
            SkillFx.play(lv, "block.rooted_dirt.break", g, 0.6, 1.0);
        });
        RuneKit.later(graspAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 c = sp.position();
            Vec3 f = Kit.facingOf(sp);
            Vec3 front = V.add(c, f, 1.6);
            int pullT = Math.max(1, (int) k.num("pullTicks", 6));
            List<LivingEntity> hit = RuneKit.coneTargets(sp, reach, arc, 6);
            if (hit.isEmpty()) {
                // 아무도 없으면 앞 땅에서 뿌리 셋이 허공을 움켜쥠
                for (int i = -1; i <= 1; i++) {
                    Vec3 at = EarthFx.ground(lv, V.add(V.add(c, f, reach * 0.6), V.rightOf(f), i * 1.4));
                    root(lv, at, V.unit(V.add(V.UP, f, -0.35)), V.scale(f, -1), 0.7, 3, 6, 5, null);
                }
            }
            for (LivingEntity e : hit) {
                Vec3 eg = EarthFx.ground(lv, e.position());
                double s = 0.55 + Kit.bodyPad(e) * 0.4;
                Vec3 toMe = V.flat(V.sub(c, e.position()));
                Vec3 bend = V.len(toMe) > 0.1 ? V.unit(toMe) : V.scale(f, -1);
                // 발밑에서 솟아 휘감는 뿌리 둘 (서로 엇갈림) — 끌려오는 동안 적을 따라감
                List<Vfx.Prop> grip = new ArrayList<>();
                for (int q = 0; q < 2; q++) {
                    Vec3 side = V.scale(V.rightOf(bend), q == 0 ? 0.35 : -0.35);
                    Vec3 up = V.unit(V.add(V.UP, side, 0.6));
                    grip.add(root(lv, V.add(eg, side, 0.4), up, bend, s, 3, pullT + 4, 5, null));
                }
                for (int t = 1; t <= pullT + 3; t++) {
                    RuneKit.later(t, () -> {
                        if (!e.isAlive() || e.isRemoved()) return;
                        Vec3 now = EarthFx.ground(e.level() instanceof ServerLevel el ? el : lv, e.position());
                        for (int q = 0; q < grip.size(); q++) {
                            Vec3 side = V.scale(V.rightOf(bend), q == 0 ? 0.35 : -0.35);
                            grip.get(q).move(V.add(now, side, 0.4), 1);
                        }
                    });
                }
                JobFx15.tendril(lv, V.up(V.add(c, f, 0.6), 1.0), Kit.bodyPoint(e), 0, 4, 0.45, false, Opt.empty(), JobKit.glow(j), JobKit.core(j));
                JobTraits15.taunt(sp, e, (int) k.num("taunt", 80));
                JobKit.strike(sp, e, j, P, k.num("grasp", 4), false, false, life, 0, d -> {
                    JobImpact.hit(sp, e, j, 1.3);
                    JobKit.reel(sp, e, () -> V.add(sp.position(), Kit.facingOf(sp), 1.6), k.num("pull", 3.5), pullT, 1.0 + Kit.bodyPad(e), life);
                });
            }
            JobFx.petals(lv, V.up(front, 0.8), 6, 1.6, 0.18, j, 0.7, Opt.empty());
            SkillFx.play(lv, "block.big_dripleaf.tilt_down", c, 0.6, 1.0);
            SkillFx.play(lv, "block.rooted_dirt.place", c, 0.7, 1.0);
        });
        return true;
    }

    // ------------------------------------------------------------ 오크 램

    /**
     * 오크 램: 나무 방패를 앞세워 보는 쪽 dist 칸 (벽 · 낭떠러지 앞까지) 을 steps 틱에 내달림 (그동안 밀려나지 않음) — 길 앞 (폭 width) 에 처음 닿은 적 앞에서 멈춰
     * 방패로 들이받음 (ram · 밀쳐냄 knock — 보스 제외) · 지나간 길에 작은 3D 뿌리가 솟았다 가라앉음. 묶였거나 앞이 막히면 쓰지 않음
     */
    static boolean ram(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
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
        int steps = Math.max(1, (int) k.num("steps", 6));
        List<Vec3> marks = new ArrayList<>();
        for (int s = 1; s <= steps; s++) {
            double want = len * s / steps;
            Kit.Spot best = spots.get(0);
            for (Kit.Spot x : spots) if (Math.abs(x.s() - want) < Math.abs(best.s() - want)) best = x;
            marks.add(best.p());
        }
        String life = RuneKit.lifeToken(sp);
        double half = k.num("width", 1.8) / 2;
        RpgCombat.setSteadfast(sp, steps + 10);
        Kit.noFall(sp, steps + 30);
        JobFx.dirt(level, start, j, 8, 3, EarthFx.DUST);
        JobFx.petals(level, V.up(start, 1.0), 5, 1.4, 0.16, j, 0.6, JobFx.hide1p(sp));
        SkillFx.play(level, "item.shield.block", start, 0.6, 0.9);
        SkillFx.play(level, "entity.ravager.step", start, 0.8, 0.8);
        boolean[] done = {false};
        for (int s = 0; s < marks.size(); s++) {
            Vec3 to = marks.get(s);
            int ss = s;
            RuneKit.later(s, () -> {
                if (done[0] || !RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                Vec3 prev = sp.position();
                List<LivingEntity> hit = Kit.around(sp, V.add(to, f, 0.6), half + 0.6, 2.0);
                if (!hit.isEmpty()) {
                    done[0] = true;
                    double sPrev = V.dot(V.sub(prev, start), f);
                    double near = 1e9;
                    for (LivingEntity e : hit) near = Math.min(near, V.dot(V.sub(e.position(), start), f) - 1.3 - Kit.bodyPad(e));
                    double want = Math.max(sPrev, Math.min(len, near));
                    Kit.Spot best = null;
                    for (Kit.Spot x : spots) if (x.s() <= want + 0.05 && (best == null || x.s() > best.s())) best = x;
                    Vec3 stop = prev;
                    if (best != null && best.s() > sPrev + 0.05 && Kit.moveTo(sp, best.p())) stop = best.p();
                    JobFx.dash(d, V.up(prev, 0.9), V.up(stop, 0.9), j, 0.3, JobFx.hide1p(sp));
                    Vec3 st = stop;
                    RuneKit.later(1, () -> ramHit(sp, j, k, P, hit, f, st, life));
                    return;
                }
                if (!Kit.moveTo(sp, to)) {
                    done[0] = true;
                    return;
                }
                // 지나온 마디: 돌진 줄기 · 발밑에서 솟았다 가라앉는 작은 뿌리 (양옆 번갈아) · 꽃잎 · 1인칭 빠른 줄
                JobFx.dash(d, V.up(prev, 0.9), V.up(to, 0.9), j, 0.3, JobFx.hide1p(sp));
                Vec3 side = V.scale(V.rightOf(f), ss % 2 == 0 ? 0.7 : -0.7);
                root(d, EarthFx.ground(d, V.add(prev, side, 1.0)), V.unit(V.add(V.UP, side, 0.5)), V.scale(f, -1), 0.45, 2, 4, 6, null);
                if (ss % 2 == 0) JobFx.dirt(d, to, j, 3, 2, EarthFx.DUST);
                JobFx.speed(sp, j, ss == marks.size() - 1 ? 0.25 : 0.1, 0.8);
                if (ss == marks.size() - 1) done[0] = true;
            });
        }
        return true;
    }

    /** 들이받음: 닿은 적마다 ram · 밀쳐냄 (보스 제외) · 방패 앞 나무 조각 · 꽃잎 · 발밑에서 뿌리가 솟아 받쳐 줌 */
    private static void ramHit(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P, List<LivingEntity> hit, Vec3 f, Vec3 at, String life) {
        if (!RuneKit.sameLife(sp, life)) return;
        ServerLevel d = sp.level();
        int[] cnt = {0};
        for (LivingEntity e : hit) {
            JobKit.strike(sp, e, j, P, k.num("ram", 2.4), false, false, life, 0, x -> {
                if (JobKit.pushable(e)) RuneKit.knock(e, f, k.num("knock", 0.7), 0.3);
                if (cnt[0]++ >= 8) return;
                JobImpact.hit(sp, e, j, 1.3);
            });
        }
        Vec3 front = V.up(V.add(at, f, 1.0), 1.0);
        JobFx.burst(d, front, 1.2, j, 0.3, Opt.empty());
        PhantomFx.rocks(d, front, 5, 3.0, 0.14);
        JobFx.petals(d, front, 8, 2.2, 0.18, j, 0.6, Opt.empty());
        JobFx.slash(sp, j, 1.8, 0.2, 1.6, 0.0, 0.2);
        for (int i = -1; i <= 1; i += 2) {
            Vec3 side = V.scale(V.rightOf(f), i * 0.6);
            root(d, EarthFx.ground(d, V.add(at, side, 0.2)), V.unit(V.add(V.UP, f, 0.4)), V.scale(f, -1), 0.55, 2, 6, 5, null);
        }
        SkillFx.play(d, "entity.goat.ram_impact", at, 0.8, 1.0);
        SkillFx.play(d, "block.wood.break", at, 0.7, 1.0);
        SkillFx.play(d, "item.shield.block", at, 0.6, 0.9);
    }

    // ------------------------------------------------------------ 쏜 바인드

    /**
     * 쏜 바인드: 방패를 머리 위로 들었다 riseAt 틱에 땅에 박으면 둘레 radius 칸에 가시덩굴 고리가 솟음 (3D 뿌리 열넷이 안쪽으로 굽어 둘러쌈 · 칠한 가시 고리) — 안의 적
     * rise · root 틱 묶음 · taunt 틱 도발 → tearAt 틱에 덩굴이 조여들며 가시가 찢음 (tear) · 뿌리가 가라앉음
     */
    static boolean thorns(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level0 = sp.level();
        String life = RuneKit.lifeToken(sp);
        int riseAt = Math.max(2, (int) k.num("riseAt", 10));
        int tearAt = Math.max(riseAt + 10, (int) k.num("tearAt", 36));
        double R = k.num("radius", 5);
        RpgCombat.setSteadfast(sp, riseAt + 6);
        JobFx.charge(sp, j, new Vec3(0.0, 2.3, 0.2), riseAt - 1, 0.6);
        SkillFx.play(level0, "item.armor.equip_leather", sp.position(), 0.7, 0.9);
        List<LivingEntity> held = new ArrayList<>();
        Vec3[] center = {null};
        RuneKit.later(riseAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 c = EarthFx.ground(lv, sp.position());
            center[0] = c;
            // 땅에 박음: 가시 고리 (칠한 — 가시 테) · 둘레 뿌리 열넷 (안쪽으로 굽음) · 흙먼지 · 꽃잎
            JobFx.ring(lv, V.up(c, 0.08), R, j, false, (tearAt - riseAt) / 20.0 + 0.2, Opt.of("alpha", 0.9));
            JobFx15.halo(lv, V.up(c, 0.06), R, 0.5, Opt.of("alpha", 0.9), MOSS, BLOSSOM);
            JobFx.smash(lv, V.up(c, 0.05), 1.6, j, 0.4, Opt.empty());
            int n = 14;
            for (int i = 0; i < n; i++) {
                double a = (i + Kit.rand() * 0.3) * Math.PI * 2 / n;
                Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
                Vec3 g = EarthFx.ground(lv, V.add(c, out, R * (0.92 + Kit.rand() * 0.12)));
                Vec3 up = V.unit(V.add(V.UP, out, -0.35));
                int delay = i % 3;
                RuneKit.later(delay, () -> root(lv, g, up, V.scale(out, -1), 0.75 + Kit.rand() * 0.25, 3, tearAt - riseAt - delay + 2, 6, null));
            }
            JobFx.dirt(lv, c, j, 10, 4, EarthFx.DUST);
            SkillFx.play(lv, "item.mace.smash_ground", c, 0.8, 0.9);
            SkillFx.play(lv, "block.sweet_berry_bush.place", c, 0.6, 1.0);
            SkillFx.play(lv, "block.rooted_dirt.break", c, 0.6, 1.0);
            int root = (int) k.num("root", 40);
            for (LivingEntity e : Kit.around(sp, V.up(c, 0.8), R, 2.5)) {
                held.add(e);
                JobTraits15.taunt(sp, e, (int) k.num("taunt", 60));
                JobKit.strike(sp, e, j, P, k.num("rise", 4.8), false, false, life, 0, d -> {
                    JobImpact.hit(sp, e, j, 1.2);
                    RuneKit.effect(e, "slowness", root, JobKit.isBoss(e) ? 1 : 10);
                    // 발밑 덩굴이 휘감음 (뿌리 하나 — 굽어 적을 감쌈)
                    Vec3 eg = EarthFx.ground(lv, e.position());
                    root(lv, V.add(eg, V.flat(V.sub(c, eg)), 0.15), V.UP, V.unit(V.flat(V.sub(c, eg)).lengthSqr() > 1e-4 ? V.flat(V.sub(c, eg)) : V.rightOf(
                            Kit.facingOf(sp))), 0.5 + Kit.bodyPad(e) * 0.3, 3, tearAt - riseAt - 2, 4, null);
                });
            }
        });
        RuneKit.later(tearAt, () -> {
            if (!RuneKit.sameLife(sp, life) || center[0] == null) return;
            ServerLevel lv = sp.level();
            Vec3 c = center[0];
            // 조임: 가시 고리가 안으로 좁아지며 찢음 · 꽃잎 · 가시 터짐
            JobFx.ring(lv, V.up(c, 0.5), R * 0.6, j, true, 0.3, Opt.of("alpha", 0.95));
            JobFx15.halo(lv, V.up(c, 0.08), R * 0.5, 0.35, Opt.of("alpha", 0.95), MOSS, BLOSSOM);
            JobFx.petals(lv, V.up(c, 1.0), 12, 2.6, 0.2, j, 0.8, Opt.empty());
            SkillFx.play(lv, "block.sweet_berry_bush.break", c, 0.7, 1.0);
            SkillFx.play(lv, "entity.player.attack.sweep", c, 0.6, 0.9);
            for (LivingEntity e : Kit.around(sp, V.up(c, 0.8), R + 0.5, 2.5)) {
                JobKit.strike(sp, e, j, P, k.num("tear", 2.4), false, false, life, 0, d -> {
                    JobImpact.hit(sp, e, j, 1.1);
                    if (e.level() instanceof ServerLevel el) JobFx.burst(el, Kit.bodyPoint(e), 0.8 + Kit.bodyPad(e) * 0.3, j, 0.25, Opt.of("vel", RuneKit.entVel(e)));
                });
            }
        });
        return true;
    }

    // ------------------------------------------------------------ 바크 아머

    /**
     * 바크 아머 (태세 dur 틱): 온몸이 이끼 낀 나무껍질 갑옷으로 덮임 — 받는 피해 − cut (JobTraits15.barkCut) · 밀려나지 않음 · 맞을 때마다 가시 (JobTraits15) · 수액 × sap.
     * 켜질 때: 발밑에서 3D 뿌리 넷이 솟아 몸을 감아 오름 (태세 동안 몸을 따라 붙음 — 1인칭은 숨김) · 꽃잎 · 이끼 빛
     */
    static boolean bark(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        int dur = JobUpgrades.ticks(sp, k, "dur", (int) k.num("dur", 160));
        JobTraits.startStance(sp, k, dur);
        RpgCombat.setSteadfast(sp, dur);
        ServerLevel level = sp.level();
        Vec3 c = sp.position();
        String life = RuneKit.lifeToken(sp);
        // 몸을 감는 껍질 뿌리 넷 (몸 둘레 · 안쪽으로 굽음 — 3인칭 · 다른 사람)
        Predicate<ServerPlayer> others = mmorpg.fabric.job.PhantomFx.hide1p(sp);
        Vfx.Fx fx = Vfx.at(level, c, dur + 10, others);
        List<Vfx.Prop> wrap = new ArrayList<>();
        double[] ang = {45, 135, 225, 315};
        for (double a0 : ang) {
            Vec3 out = new Vec3(Math.cos(Math.toRadians(a0)), 0, Math.sin(Math.toRadians(a0)));
            Vec3 up = V.unit(V.add(V.UP, out, -0.18));
            Vfx.Prop p = RuneProps.prop(fx, RuneProps.WORLD_ROOT, V.add(c, out, 0.42), ROOT_BASE, rootPose(up, V.scale(out, -1)), 0.06, MOSS, BLOSSOM);
            wrap.add(p);
        }
        fx.each(1, dur, 2, age -> {
            if (!RuneKit.sameLife(sp, life) || !JobTraits.stanceOn(sp, k.id())) {
                for (Vfx.Prop p : wrap) p.size(0.01, 3);
                return;
            }
            Vec3 now = sp.position();
            double grow = Math.min(1, age / 8.0);
            for (int i = 0; i < wrap.size(); i++) {
                double a = Math.toRadians(ang[i] + age * 1.5);
                Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
                Vec3 up = V.unit(V.add(V.UP, out, -0.18));
                wrap.get(i).to(V.add(now, out, 0.42), rootPose(up, V.scale(out, -1)), 0.06 + 0.68 * grow, 2);
            }
        });
        fx.on(dur + 2, () -> {
            for (Vfx.Prop p : wrap) p.remove();
        });
        JobFx.aura(sp, j, 3.0, 0.9, 1.0);
        JobFx15.halo(level, V.up(c, 0.06), 1.8, 0.6, Opt.of("alpha", 0.9), MOSS, BLOSSOM);
        JobFx.petals(level, V.up(c, 1.0), 10, 1.8, 0.18, j, 0.8, Opt.empty());
        JobFx.dirt(level, c, j, 8, 3, EarthFx.DUST);
        for (int q = 0; q < 3; q++) {
            int qq = q;
            RuneKit.later(q * 3, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                JobFx.ring(sp.level(), V.up(sp.position(), 0.08), 1.2 + qq * 0.9, j, qq % 2 == 0, 0.4, Opt.of("alpha", 0.85 - qq * 0.15));
            });
        }
        SkillFx.play(level, "block.wood.place", c, 0.6, 1.0);
        SkillFx.play(level, "block.rooted_dirt.place", c, 0.7, 1.0);
        SkillFx.play(level, "item.armor.equip_leather", c, 0.6, 1.0);
        return true;
    }

    // ------------------------------------------------------------ 월드 트리 포트리스

    /**
     * 월드 트리 포트리스: 방패를 riseAt 틱에 땅에 박으면 둘레 radius 칸에서 세계수의 거대한 3D 뿌리 열이 솟아 안쪽으로 굽어 요새를 이룸 (rise · 띄움 lift) — dur 틱 동안
     * 안의 아군 (나 포함) 받는 피해 − guard (JobTraits4.fortStart) · 1초마다 최대 체력 × heal 회복 · 뿌리에 닿은 적은 밀려남 (push) → fallAt 틱에 뿌리들이 땅을 내리치며
     * 가라앉음 (fall · 큰 숫자). 하늘은 숲빛 (rpg:ult_wild), 화면은 흔들지 않음
     */
    static boolean ult(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level0 = sp.level();
        String life = RuneKit.lifeToken(sp);
        int riseAt = Math.max(2, (int) k.num("riseAt", 10));
        int fallAt = Math.max(riseAt + 20, (int) k.num("fallAt", 170));
        int dur = fallAt - riseAt;
        double R = k.num("radius", 7);
        Vec3 c = EarthFx.ground(level0, sp.position());
        RpgCombat.setSteadfast(sp, riseAt + 6);
        Ult.sky(level0, c, "rpg:ult_wild", fallAt + 30);
        Ult.flash(level0, c, MOSS, Opt.of("radius", 8.0, "time", new double[] {0.03, 0.05, 0.3}), sp);
        JobFx.charge(sp, j, new Vec3(0.0, 2.4, 0.2), riseAt - 1, 0.9);
        SkillFx.play(level0, "block.rooted_dirt.break", c, 0.5, 1.0);
        JobKit.motionLater(sp, "yggwarden_ult:fall", fallAt - 6, life);
        RuneKit.later(riseAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            JobTraits4.fortStart(sp, c, R, dur, k.num("guard", 0.3));
            // 세계수의 거대한 뿌리 열 (안쪽으로 굽어 위에서 만남 — 요새) · 사이사이 작은 뿌리 · 가운데 연꽃 · 가시 고리 · 흙먼지
            int n = 10;
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n + 0.15;
                Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
                Vec3 g = EarthFx.ground(lv, V.add(c, out, R));
                Vec3 up = V.unit(V.add(V.UP, out, -0.55));
                int delay = i % 3;
                RuneKit.later(delay, () -> root(lv, g, up, V.scale(out, -1), 2.3 + Kit.rand() * 0.4, 6, dur - delay - 4, 10, null));
                Vec3 g2 = EarthFx.ground(lv, V.add(c, new Vec3(Math.cos(a + Math.PI / n), 0, Math.sin(a + Math.PI / n)), R * 0.96));
                Vec3 out2 = V.unit(V.sub(g2, c).multiply(1, 0, 1));
                RuneKit.later(delay + 2, () -> root(lv, g2, V.unit(V.add(V.UP, out2, -0.3)), V.scale(out2, -1), 1.1 + Kit.rand() * 0.3, 5, dur - delay - 6, 8, null));
                RuneKit.later(delay + 3, () -> {
                    PhantomFx.rocks(lv, V.up(g, 0.3), 3, 3.5, 0.18);
                    JobFx.dirt(lv, g, j, 4, 3, EarthFx.DUST);
                });
            }
            JobFx14.lotus(lv, V.up(c, 0.1), 2.6, 0, 8, dur / 20.0, true, Opt.of("alpha", 0.75), MOSS, BLOSSOM);
            JobFx.ring(lv, V.up(c, 0.1), R, j, false, 0.8, Opt.of("alpha", 0.9));
            JobFx15.halo(lv, V.up(c, 0.08), R, 0.6, Opt.of("alpha", 1.0), MOSS, BLOSSOM);
            JobFx.petals(lv, V.up(c, 2.0), 20, 3.0, 0.22, j, 1.2, Opt.empty());
            SkillFx.play(lv, "item.mace.smash_ground_heavy", c, 0.6, 1.0);
            SkillFx.play(lv, "block.rooted_dirt.place", c, 0.5, 1.0);
            SkillFx.play(lv, "entity.warden.dig", c, 1.2, 0.6);
            for (LivingEntity e : Kit.around(sp, V.up(c, 1.0), R + 0.5, 3.0)) {
                JobKit.strike(sp, e, j, P, k.num("rise", 8), false, false, life, 0, d -> {
                    JobImpact.hit(sp, e, j, 1.5);
                    if (JobKit.pushable(e)) Kit.launch(e, 0, k.num("lift", 0.6), 0);
                });
            }
        });
        // 요새 동안: 4틱마다 뿌리에 닿은 적을 밀어냄 · 1초마다 안의 아군 회복 (꽃 · 회복 십자) · 떨어지는 꽃잎
        double push = k.num("push", 0.8);
        for (int t = riseAt + 4; t < fallAt; t += 4) {
            int tt = t;
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel lv = sp.level();
                for (LivingEntity e : Kit.around(sp, c, R + 1.3, 3)) {
                    double d = Math.hypot(e.getX() - c.x, e.getZ() - c.z);
                    if (d < R - 1.1 || !JobKit.pushable(e)) continue;
                    RuneKit.knock(e, V.sub(e.position(), c), push * 0.6, 0.12);
                }
                if ((tt - riseAt) % 20 == 0) {
                    for (ServerPlayer o : JobTraits4.allies(sp, c, R)) {
                        double got = JobTraits4.heal(o, mmorpg.fabric.RpgHealth.maxOf(o) * k.num("heal", 0.02));
                        if (got > 0) JobFx14.bloom(lv, V.up(o.position(), 1.2), 0.4, 2, 4, 0.5, false, Opt.of("vel", RuneKit.bodyVel(o), "alpha", 0.85), MOSS, BLOSSOM);
                    }
                    JobFx.ring(lv, V.up(c, 0.08), R, j, (tt / 20) % 2 == 0, 0.7, Opt.of("alpha", 0.45));
                }
                if (tt % 8 == 0) JobFx.petals(lv, V.up(c, 4.0 + Kit.rand()), 3, 0.8, 0.2, j, 1.4, Opt.empty());
            });
        }
        // 무너짐: 뿌리들이 땅을 내리치며 가라앉음 (큰 숫자) · 가시 고리 · 꽃잎 폭풍
        RuneKit.later(fallAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            JobFx.smash(lv, V.up(c, 0.05), R, j, 0.7, Opt.empty());
            SkillFx.shock(lv, V.up(c, 0.1), MOSS, R * 2.4, 0.5);
            JobFx15.halo(lv, V.up(c, 0.08), R * 1.2, 0.6, Opt.of("alpha", 1.0), MOSS, BLOSSOM);
            JobFx.petals(lv, V.up(c, 1.5), 24, 4.0, 0.24, j, 1.0, Opt.empty());
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                Vec3 g = EarthFx.ground(lv, V.add(c, new Vec3(Math.cos(a), 0, Math.sin(a)), R * 0.8));
                PhantomFx.rocks(lv, V.up(g, 0.3), 3, 3.8, 0.2);
                JobFx.dirt(lv, g, j, 4, 3, EarthFx.DUST);
            }
            Ult.flash(lv, c, MOSS, Opt.empty(), sp);
            SkillFx.play(lv, "entity.generic.explode", c, 0.6, 1.0);
            SkillFx.play(lv, "block.rooted_dirt.break", c, 0.5, 1.0);
            for (LivingEntity e : Kit.around(sp, V.up(c, 1.0), R + 0.5, 3.0)) {
                JobKit.strike(sp, e, j, P, k.num("fall", 24), false, true, life, 0, d -> {
                    JobImpact.hit(sp, e, j, 2.0);
                    if (JobKit.pushable(e)) RuneKit.knock(e, V.sub(e.position(), c), push, 0.3);
                });
            }
        });
        return true;
    }
}
