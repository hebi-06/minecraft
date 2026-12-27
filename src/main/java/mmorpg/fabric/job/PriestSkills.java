package mmorpg.fabric.job;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Jobs;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneMob;
import mmorpg.fabric.rune.Ult;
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
 * 2026-12-27 빛의 성녀 — 2차 세인트 배틀 힐러 (jobs.json advance saint — 금빛 · 흰빛, 특성 「신앙」 · 은총 · 축복 + 성흔 — PriestLine. 같은 날 1차 사제에서 옮김 —
 * 사용자 "1차를 꽃의 성녀로 하고 2차를 빛의 성녀로"): 홀리 스마이트 · 세라핌 차지 · 디바인 서클 · 배틀 프레이어 · 아크엔젤 디센트. 다섯 스킬 모두 적을 침 — 피해가 들어가면 은총 (가장 다친 아군에게 빛이 날아가 회복 — 배율에 비례) · 신앙 +1. 피해 = 위력 P × 배율 (마법).
 * 연출 = 성광 묶음 (금빛 굵은 광선 · 빛기둥 · 빛 고리 · 회복 십자 · 깃털) · 3D 빛의 창 (PriestLine.lightSpear) · 날개 여섯 (LightWings) · 대천사 (rpg:job_angel).
 */
final class PriestSkills {
    private PriestSkills() {}

    /** 성광 금빛 · 새벽빛 (PhantomFx.painter → 성광 묶음) */
    static final double[] GOLD = {1, 0.84, 0.42};
    static final double[] DAWN = {1, 0.97, 0.86};
    /** 아크엔젤 디센트의 빛의 대천사 (tools/job_mobs_art.py job_angel — 동작 descend · raise · slam · vanish) · 크기 (모델 키 3칸 × 3.5 ≈ 10.5칸) */
    static final String ANGEL = "rpg:job_angel";
    static final double ANGEL_SCALE = 3.2;
    /** 대천사가 창을 내리꽂는 동작 (slam) 이 땅에 닿는 틱 */
    static final int ANGEL_SLAM_AT = 10;

    /**
     * 2026-12-27 빛 스킬 다섯은 2차 세인트 (빛의 성녀) 의 칸 (사용자 "컨셉을 1차를 꽃의 성녀로 하고 2차를 빛의 성녀로" — 카드 '통째로 맞바꿈'): 스킬 id 는 칸 그대로라
     * 세인트의 saint_* id 에 이음 (1차 사제의 꽃 스킬은 SaintSkills)
     */
    static void register() {
        JobSystem.register("saint_accord", PriestSkills::smite);
        JobSystem.register("saint_veil", PriestSkills::seraph);
        JobSystem.register("saint_wing", PriestSkills::circle);
        JobSystem.register("saint_bond", PriestSkills::prayer);
        JobSystem.register("saint_ult", PriestSkills::ult);
    }

    private static Vec3 tip(ServerPlayer sp) {
        return PriestLine.tip(sp);
    }

    /** 살아 있고 맞을 수 있는 적인지 */
    static boolean live(ServerPlayer sp, LivingEntity e) {
        return e != null && e.isAlive() && !e.isRemoved() && e.level() == sp.level() && Kit.canHit(sp, e);
    }

    // ------------------------------------------------------------ 홀리 스마이트

    /**
     * 홀리 스마이트: 홀을 하늘로 치켜들면 겨눈 적 (range — 없으면 앞 fallback 칸) 발밑에 금빛 고리 · 하늘의 한 점이 빛남 → pillarAt 틱에 빛의 기둥이 꽂힘 (그 적 · 둘레
     * 1.2칸 pillar) → burstAt 틱에 기둥이 터지며 둘레 radius 칸에 빛 조각 (burst · 큰 숫자) — 튄 빛이 가장 다친 아군에게 (은총 = 스킬의 grace 모두)
     */
    static boolean smite(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level0 = sp.level();
        String life = RuneKit.lifeToken(sp);
        PriestLine.Cast cast = PriestLine.begin(sp, j, k);
        LivingEntity target = Kit.pickTarget(sp, k.num("range", 12), 10);
        Vec3 f = Kit.facingOf(sp);
        Vec3 spot0 = target != null ? target.position() : PaladinSkills.groundAhead(sp, sp.position(), f, k.num("fallback", 6));
        int pillarAt = Math.max(1, (int) k.num("pillarAt", 6));
        int burstAt = Math.max(pillarAt + 1, (int) k.num("burstAt", 16));
        double radius = k.num("radius", 2.5);
        Vec3[] at = {spot0};
        Vec3 t0 = tip(sp);
        JobFx.burst(level0, V.up(t0, 0.3), 0.5, GOLD, DAWN, 0.35, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp)));
        for (int i = 0; i < 4; i++) {
            SkillFx.fx(level0, "rpg:arrow_spark", V.add(t0, new Vec3((Kit.rand() - 0.5) * 0.4, Kit.rand() * 0.3, (Kit.rand() - 0.5) * 0.4)), Opt.of("dir", V.UP, "speed", 2.4,
                    "size", 0.13, "grow", 0.5, "life", 0.4, "color", DAWN, "alpha", 1.0));
        }
        JobFx.ring(level0, V.up(spot0, 0.06), radius, j, false, burstAt / 20.0 + 0.2, Opt.of("alpha", 0.6));
        JobFx.healCross(level0, V.up(spot0, 11), 0.7, GOLD, DAWN, pillarAt / 20.0 + 0.15, Opt.of("alpha", 0.95));
        SkillFx.play(level0, "block.beacon.activate", sp.position(), 1.8, 0.45);
        SkillFx.play(level0, "block.amethyst_block.resonate", sp.position(), 1.5, 0.6);
        // 2026-12-27 더 화려하게 (사용자 "전체적으로 덜 화려함"): 기둥과 함께 하늘에서 3D 빛의 창이 내리꽂힘 (3틱 — 기둥 틱에 꽂힘)
        RuneKit.later(Math.max(0, pillarAt - 3), () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 g = PriestLine.ground(sp.level(), live(sp, target) ? target.position() : spot0);
            PriestLine.lightSpear(sp.level(), V.up(g, 12), V.up(g, 0.15), 3, 4.2, burstAt - pillarAt + 2);
        });
        RuneKit.later(pillarAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel level = sp.level();
            Vec3 g = PriestLine.ground(level, live(sp, target) ? target.position() : spot0);
            at[0] = g;
            PriestLine.beamDown(level, g, 14, 1.6, 0.55);
            RuneKit.godRays(sp, level, g, 1.3, 4, GOLD, DAWN, Opt.of("h", 9.0, "life", 0.7, "alpha", 0.7, "skipNear", true));
            JobFx.burst(level, V.up(g, 0.4), 1.1, GOLD, DAWN, 0.35, Opt.empty());
            JobFx.ring(level, V.up(g, 0.08), 1.4, j, true, 0.45, Opt.empty());
            SkillFx.play(level, "block.respawn_anchor.charge", g, 1.6, 0.8);
            SkillFx.play(level, "entity.lightning_bolt.impact", g, 2.0, 0.22);
            List<LivingEntity> hit = new ArrayList<>();
            if (live(sp, target)) hit.add(target);
            for (LivingEntity e : Kit.around(sp, g, 1.2, 4)) if (!hit.contains(e)) hit.add(e);
            for (LivingEntity e : hit) JobKit.strike(sp, e, j, P, k.num("pillar", 1.2), true, false, life, 0, d -> cast.landed(0, 0, e));
        });
        // 서 있는 빛기둥 (꽂힌 뒤 터질 때까지 — 가늘게 맥동)
        for (int t = pillarAt + 4; t < burstAt; t += 4) {
            RuneKit.later(t, () -> {
                if (RuneKit.sameLife(sp, life)) PriestLine.beamDown(sp.level(), at[0], 12, 0.9, 0.3);
            });
        }
        RuneKit.later(burstAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel level = sp.level();
            Vec3 g = at[0];
            JobFx.burst(level, V.up(g, 1.0), 2.3, GOLD, DAWN, 0.5, Opt.empty());
            JobFx.ring(level, V.up(g, 0.08), radius, j, false, 0.5, Opt.empty());
            RuneKit.zonePulse(level, V.up(g, 0.1), GOLD, radius, 0.5);
            JobFx.sparks(level, V.up(g, 1.0), j, 14, 7);
            JobFx.healCross(level, V.up(g, 2.4), 0.75, GOLD, DAWN, 0.6, Opt.empty());
            RuneKit.novaRing(level, V.up(g, 0.1), 0.6, radius / 0.6 + 1, GOLD, DAWN, Opt.of("life", 0.45));
            RuneKit.godRays(sp, level, g, radius, 6, GOLD, DAWN, Opt.of("h", 10.0, "life", 0.8, "alpha", 0.75, "skipNear", true));
            JobFx.feathers(level, V.up(g, 1.4), 10, 1.4, 0.32, GOLD, DAWN, 1.3, Opt.empty());
            SkillFx.play(level, "block.respawn_anchor.deplete", g, 1.4, 0.8);
            SkillFx.play(level, "block.amethyst_block.break", g, 1.2, 0.9);
            SkillFx.play(level, "entity.generic.explode", g, 1.8, 0.3);
            for (LivingEntity e : Kit.around(sp, g, radius, 3)) {
                JobKit.strike(sp, e, j, P, k.num("burst", 2.8), true, true, life, 0, d -> cast.landed(1, k.total(), e));
            }
        });
        return true;
    }

    // ------------------------------------------------------------ 세라핌 차지

    /**
     * 세라핌 차지: 빛의 날개 여섯을 펴고 누르는 쪽 (가만히 있으면 앞 · 뒤로 누르면 물러남 — PriestLine.pressDir) 으로 dist 칸 (벽 · 낭떠러지 앞까지) 을 steps 틱에 날아감 —
     * 지나간 자리의 아군 (나 포함) shieldFor 틱 보호막 (최대 체력 × shield), 끝에 지나간 길의 빛이 터져 길 위 적 (폭 width) 에게 total. 묶였거나 막히면 쓰지 않음
     */
    static boolean seraph(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level = sp.level();
        if (Status.isRooted(sp) || Kit.ridingAny(sp)) {
            Notify.notify(sp, "§c" + k.name() + " §7— 지금은 움직일 수 없습니다", 30);
            return false;
        }
        Vec3 start = sp.position();
        Vec3 dir = PriestLine.pressDir(sp);
        double free = Kit.reachFlat(level, start, dir, k.num("dist", 7));
        List<Kit.Spot> spots = free > 0.4 ? Kit.dashSpots(level, start, dir, free) : List.of();
        if (spots.isEmpty()) {
            Notify.notify(sp, "§c" + k.name() + " §7— 그쪽이 막혔습니다", 30);
            return false;
        }
        PriestLine.Cast cast = PriestLine.begin(sp, j, k);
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
        Kit.noFall(sp, steps + 20);
        LightWings wings = new LightWings(sp, 3, 1.7, steps + 16, 3, 1, 0.8, PriestLine.SPEAR_GROOVE, GOLD);
        RuneKit.later(1, wings::beat);
        JobFx.aura(sp, GOLD, DAWN, 2.4, 0.5, 0.8);
        JobFx.feathers(level, V.up(start, 1.4), 6, 0.8, 0.17, GOLD, DAWN, 1.0, Opt.empty());
        JobFx.burst(level, V.up(start, 1.0), 0.9, GOLD, DAWN, 0.3, JobFx.hide1p(sp));
        SkillFx.play(level, "entity.ender_dragon.flap", start, 1.6, 0.6);
        SkillFx.play(level, "block.amethyst_block.resonate", start, 1.6, 0.7);
        double width = k.num("width", 2.5);
        double shield = JobUpgrades.num(sp, k, "shield", 0.12);
        int shieldFor = (int) k.num("shieldFor", 100);
        Vec3 vel = V.scale(dir, len / steps * 20);
        Set<UUID> shielded = new HashSet<>();
        for (int s = 0; s < marks.size(); s++) {
            Vec3 to = marks.get(s);
            RuneKit.later(s, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                Vec3 prev = sp.position();
                if (!Kit.moveTo(sp, to)) return;
                JobFx.dash(d, V.up(prev, 1.0), V.up(to, 1.0), GOLD, DAWN, 0.35, JobFx.hide1p(sp).with("alpha", 0.85));
                JobFx.speed(sp, GOLD, DAWN, 0.12, 0.7, vel);
                if (RuneKit.fxQuota("priestSeraphFeather", 2)) JobFx.feathers(d, V.up(V.lerp(prev, to, 0.5), 1.3), 2, 0.5, 0.15, GOLD, DAWN, 0.8, Opt.empty());
                for (ServerPlayer o : JobTraits4.allies(sp, V.lerp(prev, to, 0.5), width + V.len(V.sub(to, prev)) / 2)) {
                    if (!shielded.add(o.getUUID())) continue;
                    double max = RpgHealth.maxOf(o);
                    RpgHealth.addShield(o, max * shield, shieldFor, max * shield);
                    JobFx.aegis(d, V.up(o.position(), 1.1), 0.45, j, 0, 0.45, (o == sp ? JobFx.hide1p(sp) : Opt.empty()).with("vel", RuneKit.bodyVel(o)));
                    SkillFx.play(d, "item.armor.equip_gold", o.position(), 1.4, 0.7);
                }
            });
        }
        Vec3 end = marks.get(marks.size() - 1);
        RuneKit.later(steps, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel d = sp.level();
            Vec3 a = V.up(start, 1.0);
            Vec3 b = V.up(end, 1.0);
            Vec3 ab = V.sub(b, a);
            double L = V.len(ab);
            if (L < 0.3) return;
            Vec3 u = V.scale(ab, 1 / L);
            JobFx.line(d, a, b, GOLD, DAWN, 0.5, Opt.empty());
            for (int i = 0; i < 3; i++) JobFx.burst(d, V.lerp(a, b, 0.2 + i * 0.3), 0.8, GOLD, DAWN, 0.35, Opt.empty());
            JobFx.eyeRing(sp, j, 2.4, 0.8, 0.35);
            // 2026-12-27 더 화려하게: 지나간 길에서 빛의 깃털이 흩날리고 닿은 자리에 빛 고리 · 기둥
            JobFx.feathers(d, V.lerp(a, b, 0.5), 12, Math.max(1.0, L * 0.4), 0.3, GOLD, DAWN, 1.2, Opt.empty());
            RuneKit.novaRing(d, V.up(end, 0.1), 0.5, 4, GOLD, DAWN, Opt.of("life", 0.4));
            PriestLine.beamDown(d, end, 8, 1.0, 0.35);
            SkillFx.play(d, "entity.firework_rocket.blast", b, 1.6, 0.5);
            SkillFx.play(d, "block.amethyst_block.break", a, 1.4, 0.6);
            for (Kit.LineHit lh : Kit.lineHits(sp, a, u, L, width * 0.6)) {
                LivingEntity e = lh.e();
                JobKit.strike(sp, e, j, P, k.total(), true, false, life, 0, dd -> {
                    cast.landed(0, k.total(), e);
                    if (e.level() instanceof ServerLevel el) JobFx.burst(el, Kit.bodyPoint(e), 0.6 + Kit.bodyPad(e) * 0.3, GOLD, DAWN, 0.25, Opt.of("vel", RuneKit.entVel(e)));
                });
            }
        });
        return true;
    }

    // ------------------------------------------------------------ 디바인 서클

    /**
     * 디바인 서클: 겨눈 곳 (range — 없으면 앞 6칸) 바닥에 둘레 radius 칸 금빛 법진 (두 겹 고리 · 룬 띠 · 가운데 연꽃) → first 틱부터 every 틱마다 spears 번 하늘에서 3D 빛의
     * 창이 원 안 적에게 꽂힘 (spear) · 원 안 아군 (나 포함) 최대 체력 × zoneHeal 회복 → finalAt 틱에 법진이 하늘로 솟구치는 빛 기둥 (final · 큰 숫자)
     */
    static boolean circle(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level0 = sp.level();
        String life = RuneKit.lifeToken(sp);
        PriestLine.Cast cast = PriestLine.begin(sp, j, k);
        double r = k.num("radius", 6);
        LivingEntity t = Kit.pickTarget(sp, k.num("range", 12), 12);
        Vec3 f = Kit.facingOf(sp);
        Vec3 c = t != null ? PriestLine.ground(level0, t.position()) : PaladinSkills.groundAhead(sp, sp.position(), f, 6);
        int n = Math.max(1, (int) k.num("spears", 8));
        int first = Math.max(5, (int) k.num("first", 10));
        int every = Math.max(10, (int) k.num("every", 10));
        int finalAt = (int) k.num("finalAt", first + n * every);
        double spear = k.num("spear", 0.6);
        double zoneHeal = JobUpgrades.num(sp, k, "zoneHeal", 0.015);
        JobFx14.lotus(level0, V.up(c, 0.08), r * 0.45, 0, 3, first / 20.0, false, Opt.of("alpha", 0.8, "fade", 0.0), GOLD, DAWN);
        for (int t2 = 0; t2 < finalAt; t2 += 20) {
            int tt = t2;
            RuneKit.later(t2, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel level = sp.level();
                JobFx.ring(level, V.up(c, 0.06), r, j, (tt / 20) % 2 == 1, 1.1, Opt.of("alpha", 0.75));
                JobFx.runeRing(level, V.up(c, 0.07), r * 0.8, j, 12, tt * 3.0, 1.1, Opt.of("alpha", 0.7));
                if (tt > 0) JobFx14.lotus(level, V.up(c, 0.08), r * 0.45, 3, 3, 1.1, true, Opt.of("alpha", 0.6, "fade", 0.1, "spin", tt * 2.0), GOLD, DAWN);
            });
        }
        SkillFx.play(level0, "block.beacon.activate", c, 1.4, 0.6);
        SkillFx.play(level0, "block.enchantment_table.use", c, 1.2, 0.8);
        for (int i = 0; i < n; i++) {
            int ii = i;
            int at = first + i * every;
            RuneKit.later(at - 5, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel level = sp.level();
                int shown = 0;
                for (LivingEntity e : Kit.around(sp, c, r, 4)) {
                    if (shown++ >= 6) break;
                    Vec3 b = Kit.bodyPoint(e);
                    PriestLine.lightSpear(level, V.add(b, new Vec3((Kit.rand() - 0.5) * 1.2, 9, (Kit.rand() - 0.5) * 1.2)), b, 5, 2.0, 3);
                }
                // 2026-12-27 더 화려하게: 원 안 땅에 꽂히는 창 둘 → 넷 (적이 없어도 창 비가 보이게)
                for (int q = 0; q < 4; q++) {
                    double a = Kit.rand() * JobTraits14.TAU;
                    Vec3 g = PriestLine.ground(level, V.add(c, new Vec3(Math.cos(a), 0, Math.sin(a)), Kit.rand() * r * 0.9));
                    PriestLine.lightSpear(level, V.add(g, new Vec3((Kit.rand() - 0.5) * 1.5, 9, (Kit.rand() - 0.5) * 1.5)), V.up(g, 0.1), 5, 1.8, 4);
                }
            });
            RuneKit.later(at, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel level = sp.level();
                for (LivingEntity e : Kit.around(sp, c, r, 4)) {
                    JobKit.strike(sp, e, j, P, spear, true, false, life, 0, d -> {
                        cast.landed(ii, spear, e);
                        if (e.level() instanceof ServerLevel el && RuneKit.fxQuota("priestCircleHit", 6)) {
                            JobFx.burst(el, Kit.bodyPoint(e), 0.55 + Kit.bodyPad(e) * 0.3, GOLD, DAWN, 0.25, Opt.of("vel", RuneKit.entVel(e)));
                        }
                    });
                }
                for (ServerPlayer o : JobTraits4.allies(sp, c, r)) {
                    PriestLine.healOver(sp, j, o, RpgHealth.maxOf(o) * zoneHeal);
                    if (RuneKit.fxQuota("priestCircleHeal", 6)) JobFx.healCross(level, V.up(o.position(), 2.2), 0.2, j, 0.5, (o == sp ? JobFx.hide1p(sp) : Opt.empty()).with("vel",
                            V.add(RuneKit.bodyVel(o), new Vec3(0, 0.7, 0))));
                }
                SkillFx.play(level, "item.trident.hit", c, 1.3 + ii * 0.04, 0.55);
            });
        }
        RuneKit.later(finalAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel level = sp.level();
            JobFx.beam(level, V.up(c, 0.1), V.up(c, 16), GOLD, DAWN, 4.5, 0.7, Opt.of("alpha", 1.0));
            RuneKit.godRays(sp, level, c, r * 0.85, 10, GOLD, DAWN, Opt.of("h", 14.0, "life", 0.9, "alpha", 0.75, "skipNear", true));
            JobFx.burst(level, V.up(c, 1.0), 2.6, GOLD, DAWN, 0.5, Opt.empty());
            JobFx.ring(level, V.up(c, 0.08), r, j, false, 0.6, Opt.empty());
            JobFx14.lotus(level, V.up(c, 0.1), r * 0.7, 5, 3, 0.6, false, Opt.of("alpha", 0.9), GOLD, DAWN);
            // 2026-12-27 더 화려하게: 솟는 빛과 함께 원 둘레에서 빛의 창 여덟이 하늘로 솟구침 · 퍼지는 빛 고리 · 깃털
            for (int q = 0; q < 8; q++) {
                double a = q * JobTraits14.TAU / 8;
                Vec3 g = PriestLine.ground(level, V.add(c, new Vec3(Math.cos(a), 0, Math.sin(a)), r * 0.85));
                PriestLine.lightSpear(level, V.up(g, 0.2), V.up(g, 11), 6, 2.4, 2);
            }
            RuneKit.novaRing(level, V.up(c, 0.12), 0.8, r / 0.8, GOLD, DAWN, Opt.of("life", 0.6));
            JobFx.feathers(level, V.up(c, 2.0), 14, r * 0.5, 0.36, GOLD, DAWN, 1.5, Opt.empty());
            SkillFx.play(level, "block.respawn_anchor.deplete", c, 1.0, 0.9);
            SkillFx.play(level, "entity.generic.explode", c, 1.5, 0.45);
            SkillFx.play(level, "block.beacon.power_select", c, 1.6, 0.8);
            double fin = k.num("final", 2.4);
            for (LivingEntity e : Kit.around(sp, c, r, 4)) JobKit.strike(sp, e, j, P, fin, true, true, life, 0, d -> cast.landed(n, fin, e));
        });
        return true;
    }

    // ------------------------------------------------------------ 배틀 프레이어

    /**
     * 배틀 프레이어 (태세 dur 틱): 하늘의 빛이 내려와 홀 머리에 모임 — 홀 평타가 빛의 창 셋 (PriestLine.prayerVolley) · 평타 은총 graceBasic · 세 번째 평타마다 작은 빛
     * 기둥. 머리 위 빛의 고리 · 등 뒤 작은 빛 날개 둘 (PriestLine.prayerStart)
     */
    static boolean prayer(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        int dur = (int) Math.round(JobUpgrades.num(sp, k, "dur", 210));
        JobTraits.startStance(sp, k, dur);
        PriestLine.prayerStart(sp, dur);
        ServerLevel level = sp.level();
        Vec3 c = sp.position();
        PriestLine.beamDown(level, c, 11, 1.3, 0.6);
        RuneKit.godRays(sp, level, c, 2.2, 6, GOLD, DAWN, Opt.of("h", 9.0, "life", 0.8, "alpha", 0.7, "skipNear", true));
        JobFx.halo(level, V.up(c, sp.getBbHeight() + 0.45), 0.55, GOLD, DAWN, 1.0, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp)));
        JobFx.aura(sp, GOLD, DAWN, 2.6, 0.8, 0.8);
        JobFx.eyeRing(sp, j, 2.4, 0.9, 0.5);
        JobFx.feathers(level, V.up(c, 2.8), 7, 1.1, 0.18, GOLD, DAWN, 1.3, Opt.empty());
        SkillFx.play(level, "block.beacon.power_select", c, 1.2, 0.8);
        SkillFx.play(level, "block.amethyst_block.resonate", c, 0.9, 0.8);
        SkillFx.play(level, "entity.allay.ambient_with_item", c, 1.1, 0.6);
        return true;
    }

    // ------------------------------------------------------------ 아크엔젤 디센트

    /**
     * 아크엔젤 디센트: 하늘이 열리며 (rpg:ult_heaven) 날개 여섯의 거대한 빛의 대천사 (rpg:job_angel × ANGEL_SCALE — 키 약 10칸) 가 앞 13칸 하늘에서 내려와 나를 봄 →
     * 둘레 radius 칸 아군 (나 포함) undying 틱 쓰러지지 않음 · 나쁜 효과 제거 → 대천사가 창을 치켜들어 first 틱부터 every 틱마다 volleys 번 빛의 창 비 (둘레 radius 칸 적
     * spear) → finalAt 틱에 창을 내리꽂아 큰 빛 폭발 (final · 큰 숫자) · 아군 모두 최대 체력 × heal 회복 → 대천사가 빛 깃털로 흩어짐
     */
    static boolean ult(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level0 = sp.level();
        String life = RuneKit.lifeToken(sp);
        PriestLine.Cast cast = PriestLine.begin(sp, j, k);
        Vec3 c0 = sp.position();
        Vec3 f = Kit.facingOf(sp);
        Vec3 spot = PaladinSkills.groundAhead(sp, c0, f, 3.0);
        double r = k.num("radius", 10);
        int volleys = Math.max(1, (int) k.num("volleys", 8));
        int first = Math.max(6, (int) k.num("first", 24));
        int every = Math.max(10, (int) k.num("every", 10));
        int finalAt = (int) k.num("finalAt", first + volleys * every + 2);
        int undying = (int) k.num("undying", 80);
        double heal = JobUpgrades.num(sp, k, "heal", 0.25);
        Ult.sky(level0, c0, "rpg:ult_heaven", finalAt + 30);
        JobFx.aura(sp, GOLD, DAWN, 3.0, 0.9, 1.0);
        JobFx.eyeRing(sp, j, 2.4, 1.1, 0.5);
        SkillFx.play(level0, "block.beacon.activate", c0, 1.0, 0.9);
        SkillFx.play(level0, "entity.allay.ambient_without_item", c0, 0.8, 0.8);
        // 대천사: 앞 13칸 땅 위 1칸 (나를 봄 · 원 끝) — 하늘 14칸 위에서 내려옴 (18틱). 2026-12-27 CI 52055367621 영상: 앞 8칸 · ×3.5 는 머리 · 고리 · 위 날개가
        // 화면 위로 잘림 (눈높이에서 세로 시야 ±35° — 키 약 10칸이 다 보이려면 13칸쯤 떨어져야 함)
        Vec3 angelAt = V.up(PaladinSkills.groundAhead(sp, c0, f, 13.0), 1.0);
        Vec3 face = V.scale(f, -1);
        RuneMob angel = RuneMob.spawn(ANGEL, level0, V.up(angelAt, 14), face, finalAt + 40, ANGEL_SCALE, true);
        if (angel != null) {
            angel.face(face);
            angel.anim("descend");
            angel.moveTo(angelAt, 18, 0, RuneMob.OUT, false);
        }
        RuneKit.godRays(sp, level0, angelAt, 2.5, 6, GOLD, DAWN, Opt.of("h", 16.0, "life", 1.2, "alpha", 0.7, "skipNear", true));
        JobFx.feathers(level0, V.up(angelAt, 9), 10, 2.5, 0.3, GOLD, DAWN, 1.6, Opt.empty());
        // 강림 (12틱): 아군 쓰러지지 않음 · 정화 · 몸의 빛
        RuneKit.later(12, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel level = sp.level();
            JobFx.ring(level, V.up(spot, 0.06), r, j, false, 0.8, Opt.of("alpha", 0.8));
            RuneKit.zonePulse(level, V.up(spot, 0.1), GOLD, r, 0.6);
            for (ServerPlayer o : JobTraits4.allies(sp, spot, r)) {
                RuneKit.cleanse(o);
                JobTraits4.dawnFor(o, undying);
                JobFx.halo(level, V.up(o.position(), o.getBbHeight() + 0.4), 0.5, GOLD, DAWN, 1.0, (o == sp ? JobFx.hide1p(sp) : Opt.empty()).with("vel", RuneKit.bodyVel(o)));
                JobFx.aura(o, GOLD, DAWN, 2.4, 0.8, 0.7);
            }
            SkillFx.play(level, "block.bell.resonate", spot, 1.2, 0.8);
        });
        RuneKit.later(18, () -> {
            if (angel != null && angel.alive()) angel.hold("raise");
            // 2026-12-27 더 화려하게: 대천사가 내려앉는 순간 — 몸에서 큰 빛이 터지고 발밑에서 빛 고리가 퍼지며 깃털이 흩날림
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel level = sp.level();
            JobFx.burst(level, V.up(angelAt, ANGEL_SCALE * 1.7), 4.2, GOLD, DAWN, 0.6, Opt.empty());
            RuneKit.novaRing(level, V.up(PriestLine.ground(level, angelAt), 0.1), 1.0, 9, GOLD, DAWN, Opt.of("life", 0.7));
            JobFx.feathers(level, V.up(angelAt, ANGEL_SCALE * 2.2), 16, ANGEL_SCALE * 1.4, 0.4, GOLD, DAWN, 2.0, Opt.empty());
            SkillFx.play(level, "block.beacon.power_select", angelAt, 0.8, 1.0);
        });
        Vec3 tipAt = V.add(V.up(angelAt, ANGEL_SCALE * 3.3), f, -0.4);
        for (int i = 0; i < volleys; i++) {
            int ii = i;
            int at = first + i * every;
            RuneKit.later(at - 5, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel level = sp.level();
                RuneKit.skyFlare(level, tipAt, 1.4, GOLD, DAWN, Opt.of("life", 0.45));
                // 2026-12-27 더 화려하게: 창끝에서 원 가운데로 내리쏘는 빛줄기 (대천사가 창 비를 부르는 모습)
                JobFx.beam(level, tipAt, V.up(spot, 0.3), GOLD, DAWN, 3.0, 0.3, Opt.of("alpha", 0.7));
                int shown = 0;
                for (LivingEntity e : Kit.around(sp, spot, r, 5)) {
                    if (shown++ >= 8) break;
                    Vec3 b = Kit.bodyPoint(e);
                    PriestLine.lightSpear(level, V.add(b, new Vec3((Kit.rand() - 0.5) * 1.6, 10, (Kit.rand() - 0.5) * 1.6)), b, 5, 2.4, 3);
                }
                for (int q = 0; q < 4; q++) {
                    double a = Kit.rand() * JobTraits14.TAU;
                    Vec3 g = PriestLine.ground(level, V.add(spot, new Vec3(Math.cos(a), 0, Math.sin(a)), 1.5 + Kit.rand() * (r - 1.5)));
                    PriestLine.lightSpear(level, V.add(g, new Vec3((Kit.rand() - 0.5) * 2, 10, (Kit.rand() - 0.5) * 2)), V.up(g, 0.1), 5, 2.0, 4);
                }
                SkillFx.play(level, "item.trident.throw", spot, 0.9 + Kit.rand() * 0.2, 0.7);
            });
            RuneKit.later(at, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel level = sp.level();
                double spear = k.num("spear", 2.5);
                for (LivingEntity e : Kit.around(sp, spot, r, 5)) {
                    JobKit.strike(sp, e, j, P, spear, true, false, life, 0, d -> {
                        cast.landed(ii, spear, e);
                        if (e.level() instanceof ServerLevel el && RuneKit.fxQuota("priestUltHit", 6)) {
                            JobFx.burst(el, Kit.bodyPoint(e), 0.7 + Kit.bodyPad(e) * 0.3, GOLD, DAWN, 0.3, Opt.of("vel", RuneKit.entVel(e)));
                            JobFx.ring(el, V.up(e.position(), 0.08), 1.0 + Kit.bodyPad(e), j, ii % 2 == 1, 0.35, Opt.of("alpha", 0.8));
                        }
                    });
                }
                SkillFx.play(level, "item.trident.hit", spot, 1.0 + ii * 0.05, 0.7);
            });
        }
        // 대천사가 창을 내리꽂을 때 세인트도 일어서며 홀을 내리침 (동작 jb_priest_ult_toll — 16틱 · 내리치는 순간이 4틱 뒤)
        JobKit.motionLater(sp, "saint_ult:toll", finalAt - 4, life);
        RuneKit.later(finalAt - ANGEL_SLAM_AT, () -> {
            if (angel != null && angel.alive()) angel.anim("slam");
            SkillFx.play(sp.level(), "entity.allay.item_taken", spot, 0.7, 0.9);
        });
        RuneKit.later(finalAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel level = sp.level();
            Ult.flash(level, spot, GOLD, Opt.empty(), sp);
            PriestLine.lightSpear(level, V.up(spot, 12), V.up(spot, 0.2), 2, 5.0, 10);
            JobFx.beam(level, V.up(spot, 0.1), V.up(spot, 18), GOLD, DAWN, 5, 0.8, Opt.of("alpha", 1.0));
            RuneKit.godRays(sp, level, spot, r * 0.6, 12, GOLD, DAWN, Opt.of("h", 16.0, "life", 1.0, "alpha", 0.8, "skipNear", true));
            JobFx.burst(level, V.up(spot, 1.2), 3.6, GOLD, DAWN, 0.6, Opt.empty());
            JobFx.ring(level, V.up(spot, 0.08), r, j, false, 0.7, Opt.empty());
            JobFx.ring(level, V.up(spot, 0.1), r * 0.6, j, true, 0.6, Opt.empty());
            RuneKit.zonePulse(level, V.up(spot, 0.12), GOLD, r, 0.7);
            // 2026-12-27 더 화려하게: 두 겹 충격 고리 · 원 둘레에서 솟구치는 빛의 창 열둘 · 깃털 폭풍
            RuneKit.novaRing(level, V.up(spot, 0.12), 1.0, r, GOLD, DAWN, Opt.of("life", 0.7));
            for (int q = 0; q < 12; q++) {
                double a = q * JobTraits14.TAU / 12;
                Vec3 g = PriestLine.ground(level, V.add(spot, new Vec3(Math.cos(a), 0, Math.sin(a)), r * 0.8));
                PriestLine.lightSpear(level, V.up(g, 0.2), V.up(g, 13), 7, 3.0, 2);
            }
            JobFx.feathers(level, V.up(spot, 3.0), 24, r * 0.6, 0.42, GOLD, DAWN, 2.0, Opt.empty());
            RuneKit.later(5, () -> {
                if (RuneKit.sameLife(sp, life)) RuneKit.novaRing(sp.level(), V.up(spot, 0.14), 1.0, r * 1.3, GOLD, DAWN, Opt.of("life", 0.6));
            });
            SkillFx.play(level, "entity.generic.explode", spot, 1.2, 0.8);
            SkillFx.play(level, "block.respawn_anchor.deplete", spot, 0.8, 1.0);
            SkillFx.play(level, "block.bell.use", spot, 0.6, 1.0);
            double fin = k.num("final", 12);
            for (LivingEntity e : Kit.around(sp, spot, r, 5)) JobKit.strike(sp, e, j, P, fin, true, true, life, 0, d -> cast.landed(volleys, fin, e));
            for (ServerPlayer o : JobTraits4.allies(sp, spot, r)) {
                PriestLine.healOver(sp, j, o, RpgHealth.maxOf(o) * heal);
                JobFx.healCross(level, V.up(o.position(), 2.3), 0.55, j, 0.7, (o == sp ? JobFx.hide1p(sp) : Opt.empty()).with("vel", V.add(RuneKit.bodyVel(o), new Vec3(0, 0.5,
                        0))));
            }
        });
        RuneKit.later(finalAt + 6, () -> {
            if (angel != null && angel.alive()) angel.leave("vanish", 14);
            JobFx.feathers(sp.level(), V.up(angelAt, ANGEL_SCALE * 1.6), 16, ANGEL_SCALE * 0.9, 0.35, GOLD, DAWN, 2.0, Opt.empty());
            SkillFx.play(sp.level(), "block.amethyst_block.chime", angelAt, 0.8, 0.9);
        });
        return true;
    }
}
