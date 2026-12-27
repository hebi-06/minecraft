package mmorpg.fabric.job;

import java.util.List;
import mmorpg.core.Jobs;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.rune.RuneKit;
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
 * 2026-12-27 꽃의 성녀 — 1차 사제 배틀 힐러 (jobs.json priest, 특성 「신앙」 + 꽃씨 — PriestLine. 같은 날 2차 세인트에서 옮김 — 사용자 "1차를 꽃의 성녀로 하고 2차를
 * 빛의 성녀로"): 페탈 블레이드 · 블로섬 블링크 · 로즈 가든 · 버터플라이 댄스 · 엘리시움 블룸. 직업 스킬 · 홀 평타가 맞힌 적에 꽃씨 (다섯이면 피며 터짐 — 아군 회복), 맞을 때마다 은총. 피해 = 위력 P × 배율 (마법).
 * 연출 = 꽃잎 묶음 (분홍 벚꽃 · 꽃잎 · 연꽃 · 일섬) · 성광 (금빛 나비 · 빛살) · 이끼 덩굴 (세계수 묶음).
 */
final class SaintSkills {
    private SaintSkills() {}

    static final double[] GOLD = JobTraits14.GOLD;
    static final double[] GOLD_CORE = JobTraits14.GOLD_CORE;
    static final double[] LEAF = JobTraits14.LEAF;
    static final double[] LEAF_CORE = JobTraits14.LEAF_CORE;
    static final double[] PETAL = JobTraits14.PETAL;
    static final double[] PETAL_CORE = JobTraits14.PETAL_CORE;
    /** 장미 정원의 덩굴 (이끼 · 꽃빛 — 세계수 묶음의 덩굴 그림) */
    static final double[] VINE = JobTraits15.MOSS;
    static final double[] VINE_CORE = JobTraits15.BLOSSOM;

    /**
     * 2026-12-27 꽃 스킬 다섯은 1차 사제 (꽃의 성녀) 의 칸 (사용자 "컨셉을 1차를 꽃의 성녀로 하고 2차를 빛의 성녀로" — 카드 '통째로 맞바꿈'): 스킬 id 는 칸 그대로라
     * 사제의 priest_* id 에 이음 (2차 세인트의 빛 스킬은 PriestSkills)
     */
    static void register() {
        JobSystem.register("priest_heal", SaintSkills::blade);
        JobSystem.register("priest_step", SaintSkills::blink);
        JobSystem.register("priest_hymn", SaintSkills::garden);
        JobSystem.register("priest_stigma", SaintSkills::dance);
        JobSystem.register("priest_ult", SaintSkills::ult);
    }

    static Vec3 chest(ServerPlayer p) {
        return JobTraits14.chest(p);
    }

    /** 벚꽃 하나 (꽃잎 묶음 — 카메라를 봄 · 도는 꽃): o 의 dir · speed 로 날아감 */
    static void blossom(ServerLevel level, Vec3 at, double size, double life, Opt o) {
        JobFx.cells(level, "jpetal2", JobFx.PETAL, 0, 4, at, life, 10, true, o.with("size", size, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360, "fade", o.num(
                "fade", 0.15)), PETAL, PETAL_CORE);
    }

    /** 장미 한 송이 (rfx_jrose — 피어나 꽃잎이 흩어짐 · 꽃잎 빛) */
    static void rose(ServerLevel level, Vec3 at, double size, double life, Opt o) {
        JobFx.two(level, "jrose", JobFx.ROSE, at, life, o.with("size", size, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 30 - 15, "fade", o.num("fade", 0.2)),
                PETAL, PETAL_CORE);
    }

    // ------------------------------------------------------------ 페탈 블레이드

    /**
     * 페탈 블레이드: 홀을 두 번 휘둘러 꽃잎 초승달 칼날 둘을 앞으로 날림 (hitAt 틱 — 길이 length · 폭 width · 꿰뚫음 · blade × 2) — 칼날 = 앞으로 불룩한 벚꽃 띠 · 꽃잎
     * 일섬. 맞은 적 꽃씨 +1 · 은총 (스킬의 grace — 칼날마다 반)
     */
    static boolean blade(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        String life = RuneKit.lifeToken(sp);
        PriestLine.Cast cast = PriestLine.begin(sp, j, k);
        List<Double> hitAt = k.def().numbersOrNull("hitAt");
        int[] at = hitAt != null && hitAt.size() >= 2 ? new int[] {hitAt.get(0).intValue(), hitAt.get(1).intValue()} : new int[] {4, 14};
        int blades = Math.max(1, Math.min(at.length, (int) k.num("blades", 2)));
        double length = k.num("length", 8);
        double width = k.num("width", 3);
        double mult = k.num("blade", 2.0);
        for (int b = 0; b < blades; b++) {
            int bb = b;
            int launch = Math.max(0, at[b] - 3);
            RuneKit.later(launch, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel level = sp.level();
                Vec3 f = Kit.facingOf(sp);
                Vec3 from = V.up(V.add(sp.position(), f, 0.6), 1.15);
                double len = Math.max(1.5, RuneKit.rayLength(level, from, f, length));
                int fly = Math.max(2, at[bb] - launch + 2);
                double speed = len / (fly / 20.0);
                petalCrescent(level, from, f, width, speed, fly, bb == 0 ? 14 : -14);
                // 2026-12-27 더 화려하게: 휘두른 자리에 꽃이 터지고 · 같은 띠를 조금 뒤에 한 겹 더 (잔상)
                JobFx14.bloom(level, V.add(from, f, 0.4), 0.7, 4, 4, 0.3, false, JobFx.hide1p(sp).with("alpha", 0.9), PETAL, PETAL_CORE);
                RuneKit.later(2, () -> petalCrescent(level, from, f, width * 0.8, speed, fly, bb == 0 ? 10 : -10));
                JobFx.line(level, from, V.add(from, f, len), PETAL, PETAL_CORE, fly / 20.0 + 0.15, Opt.empty());
                SkillFx.play(level, "entity.player.attack.sweep", from, 1.5 + bb * 0.15, 0.7);
                SkillFx.play(level, "block.cherry_leaves.break", from, 1.3, 0.6);
                RuneKit.later(at[bb] - launch, () -> {
                    if (!RuneKit.sameLife(sp, life)) return;
                    for (Kit.LineHit lh : Kit.lineHits(sp, from, f, len, width / 2)) {
                        LivingEntity e = lh.e();
                        JobKit.strike(sp, e, j, P, mult, true, false, life, 0, d -> {
                            cast.landed(bb, mult, e);
                            if (e.level() instanceof ServerLevel el && RuneKit.fxQuota("saintBladeHit", 6)) {
                                Vec3 p = Kit.bodyPoint(e);
                                JobFx14.bloom(el, p, 0.75 + Kit.bodyPad(e) * 0.3, 4, 4, 0.4, false, Opt.of("vel", RuneKit.entVel(e)), PETAL, PETAL_CORE);
                                JobFx.burst(el, p, 0.8 + Kit.bodyPad(e) * 0.3, PETAL, PETAL_CORE, 0.3, Opt.of("vel", RuneKit.entVel(e)));
                                for (int q = 0; q < 6; q++) JobTraits14.petal(el, p, V.unit(new Vec3(Kit.rand() - 0.5, 0.5, Kit.rand() - 0.5)), 3.0, 0.14, 0.45, Opt.empty());
                            }
                        });
                    }
                });
            });
        }
        return true;
    }

    /**
     * 꽃잎 초승달 칼날: from 에서 앞 f 쪽으로 불룩한 벚꽃 띠 (너비 width — 아홉 송이) 가 speed 칸/초로 ticks 틱 날아감 · 뒤로 꽃잎이 흩날림. tilt = 띠의 기울기 (도 —
     * 첫 칼날은 오른쪽이 아래 · 둘째는 왼쪽이 아래)
     */
    static void petalCrescent(ServerLevel level, Vec3 from, Vec3 f, double width, double speed, int ticks, double tilt) {
        Vec3 right = V.rightOf(f);
        double life = ticks / 20.0;
        int n = 13;
        for (int i = 0; i < n; i++) {
            double u = i / (double) (n - 1) * 2 - 1;
            double side = u * width / 2;
            double bulge = (1 - u * u) * width * 0.28;
            double up = Math.tan(Math.toRadians(tilt)) * side;
            Vec3 p = V.up(V.add(V.add(from, right, side), f, bulge), up);
            double size = 0.36 - Math.abs(u) * 0.12;
            blossom(level, p, size, life, Opt.of("dir", f, "speed", speed, "spinRate", 600.0 * (i % 2 == 0 ? 1 : -1)));
        }
        for (int q = 0; q < 10; q++) {
            int at = (int) Math.round(ticks * (q + 1) / 11.0);
            double side = (Kit.rand() - 0.5) * width;
            Vec3 p = V.add(V.add(from, f, speed * at / 20.0), right, side);
            Vec3 back = V.unit(V.add(V.scale(f, -0.6), new Vec3((Kit.rand() - 0.5) * 0.8, 0.5 + Kit.rand() * 0.4, (Kit.rand() - 0.5) * 0.8)));
            RuneKit.later(at, () -> JobTraits14.petal(level, p, back, 1.8 + Kit.rand(), 0.13, 0.55, Opt.empty()));
        }
    }

    // ------------------------------------------------------------ 블로섬 블링크

    /**
     * 블로섬 블링크: 몸이 꽃잎으로 흩어져 누르는 쪽 (가만히 있으면 앞 · 뒤로 누르면 물러남) dist 칸 (벽 · 낭떠러지 앞까지) 으로 바로 옮김 — 떠난 자리의 꽃이 터짐 (둘레
     * radius 칸 burst) → arriveAt 틱에 닿은 자리에 다시 피어남 (둘레 radius 칸 아군 · 나 shieldFor 틱 보호막) → burstAt 틱에 닿은 자리의 꽃이 터짐 (burst)
     */
    static boolean blink(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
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
        Vec3 end = spots.get(spots.size() - 1).p();
        PriestLine.Cast cast = PriestLine.begin(sp, j, k);
        String life = RuneKit.lifeToken(sp);
        double radius = k.num("radius", 3);
        double burst = k.num("burst", 1.2);
        int arriveAt = Math.max(1, (int) k.num("arriveAt", 6));
        int burstAt = Math.max(arriveAt + 1, (int) k.num("burstAt", 10));
        // 흩어짐: 몸에서 꽃잎이 사방으로 · 큰 꽃 · 닿을 자리로 흐르는 꽃잎 줄기
        Vec3 c0 = chest(sp);
        JobFx14.bloom(level, c0, 1.0, 5, 3, 0.4, false, Opt.of("alpha", 0.95), PETAL, PETAL_CORE);
        for (int i = 0; i < 14; i++) {
            double a = i * JobTraits14.TAU / 14 + Kit.rand() * 0.3;
            Vec3 d = V.unit(new Vec3(Math.cos(a), 0.2 + Kit.rand() * 0.6, Math.sin(a)));
            JobTraits14.petal(level, V.add(c0, d, 0.3), d, 3.5 + Kit.rand() * 2, 0.16, 0.55, Opt.empty());
        }
        Vec3 c1 = V.up(end, 1.1);
        Vec3 path = V.sub(c1, c0);
        double plen = V.len(path);
        if (plen > 0.3) {
            Vec3 u = V.scale(path, 1 / plen);
            for (int i = 0; i < 10; i++) {
                Vec3 p = V.add(V.add(c0, u, Kit.rand() * 0.6), new Vec3((Kit.rand() - 0.5) * 0.7, (Kit.rand() - 0.5) * 0.7, (Kit.rand() - 0.5) * 0.7));
                JobTraits14.petal(level, p, u, plen / (arriveAt / 20.0) * (0.85 + Kit.rand() * 0.3), 0.15, arriveAt / 20.0 + 0.05, Opt.empty());
            }
        }
        SkillFx.play(level, "block.cherry_leaves.break", start, 1.2, 1.0);
        SkillFx.play(level, "entity.illusioner.mirror_move", start, 1.5, 0.6);
        Kit.noFall(sp, burstAt + 20);
        Kit.moveTo(sp, end);
        JobFx.cornerSmoke(sp, j, 0.8, 0.3, 0.5, Vec3.ZERO);
        // 떠난 자리의 꽃이 터짐 (1틱 뒤)
        RuneKit.later(1, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            flowerBurst(lv, start, radius);
            for (LivingEntity e : Kit.around(sp, start, radius, 3)) JobKit.strike(sp, e, j, P, burst, true, false, life, 0, d -> cast.landed(0, burst, e));
        });
        // 다시 피어남: 닿은 자리에 큰 꽃 · 연꽃 · 둘레 아군 보호막
        double shield = JobUpgrades.num(sp, k, "shield", 0.12);
        int shieldFor = (int) k.num("shieldFor", 100);
        RuneKit.later(arriveAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 at = sp.position();
            JobFx14.bloom(lv, chest(sp), 1.1, 2, 4, 0.45, false, JobFx.hide1p(sp).with("alpha", 0.9, "vel", RuneKit.bodyVel(sp)), PETAL, PETAL_CORE);
            JobFx14.lotus(lv, V.up(at, 0.06), radius * 1.1, 0, 6, 0.6, false, Opt.of("alpha", 0.9, "vel", RuneKit.bodyVel(sp)), PETAL, PETAL_CORE);
            RuneKit.novaRing(lv, at, 0.5, radius * 1.1 / 0.5, PETAL, PETAL_CORE, Opt.of("life", 0.35));
            JobFx.eyeRing(sp, j, 2.4, 0.7, 0.35);
            for (ServerPlayer o : JobTraits4.allies(sp, at, radius)) {
                double max = RpgHealth.maxOf(o);
                RpgHealth.addShield(o, max * shield, shieldFor, max * shield);
                JobFx.aegis(lv, V.up(o.position(), 1.1), 0.45, j, 0, 0.45, (o == sp ? JobFx.hide1p(sp) : Opt.empty()).with("vel", RuneKit.bodyVel(o)));
            }
            SkillFx.play(lv, "block.azalea_leaves.place", at, 1.2, 0.9);
            SkillFx.play(lv, "item.armor.equip_gold", at, 1.4, 0.6);
        });
        RuneKit.later(burstAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 at = sp.position();
            flowerBurst(lv, at, radius);
            for (LivingEntity e : Kit.around(sp, at, radius, 3)) JobKit.strike(sp, e, j, P, burst, true, false, life, 0, d -> cast.landed(1, burst, e));
        });
        return true;
    }

    /** 꽃이 터짐 (땅 g · 둘레 r): 큰 벚꽃 · 연꽃 · 꽃잎 고리 · 소리 */
    static void flowerBurst(ServerLevel level, Vec3 g, double r) {
        JobFx14.bloom(level, V.up(g, 0.9), 1.2, 2, 6, 0.55, false, Opt.of("alpha", 0.95), PETAL, PETAL_CORE);
        JobFx14.lotus(level, V.up(g, 0.06), r, 4, 4, 0.5, false, Opt.of("alpha", 0.85), PETAL, PETAL_CORE);
        RuneKit.novaRing(level, g, 0.6, r / 0.6 - 1, PETAL, PETAL_CORE, Opt.of("life", 0.4));
        // 2026-12-27 더 화려하게: 둘레에 장미 다섯이 피고 · 꽃빛이 솟음
        for (int i = 0; i < 5; i++) {
            double a = i * JobTraits14.TAU / 5 + Kit.rand() * 0.4;
            rose(level, V.up(PriestLine.ground(level, V.add(g, new Vec3(Math.cos(a), 0, Math.sin(a)), r * 0.7)), 0.45), 0.5, 0.7, Opt.empty());
        }
        JobFx.beam(level, V.up(g, 0.1), V.up(g, 5), PETAL, PETAL_CORE, 1.4, 0.4, Opt.of("alpha", 0.8));
        for (int i = 0; i < 12; i++) {
            double a = i * JobTraits14.TAU / 12 + Kit.rand() * 0.3;
            Vec3 d = V.unit(new Vec3(Math.cos(a), 0.25 + Kit.rand() * 0.4, Math.sin(a)));
            JobTraits14.petal(level, V.up(g, 0.5), d, 4.0 + Kit.rand() * 2, 0.16, 0.55, Opt.empty());
        }
        SkillFx.play(level, "block.cherry_leaves.break", g, 1.0, 1.0);
        SkillFx.play(level, "block.amethyst_block.resonate", g, 1.7, 0.5);
    }

    // ------------------------------------------------------------ 로즈 가든

    /**
     * 로즈 가든: 겨눈 곳 (range — 없으면 앞 6칸) 둘레 radius 칸에 장미 정원 (땅의 연꽃 · 가장자리 장미 · 도는 꽃잎) → first 틱부터 every 틱마다 thorns 번 가시덩굴이
     * 솟아 안의 적을 휘감음 (thorn · 둔화 · 꽃씨 +1) · 안의 아군 (나 포함) 최대 체력 × zoneHeal 회복 → bloomAt 틱에 정원이 한꺼번에 피며 안의 적 꽃씨가 모두 개화
     * (꽃씨 하나당 perSeed — 큰 숫자)
     */
    static boolean garden(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level0 = sp.level();
        String life = RuneKit.lifeToken(sp);
        PriestLine.Cast cast = PriestLine.begin(sp, j, k);
        double r = k.num("radius", 6);
        LivingEntity t = Kit.pickTarget(sp, k.num("range", 12), 12);
        Vec3 f = Kit.facingOf(sp);
        Vec3 c = t != null ? PriestLine.ground(level0, t.position()) : PaladinSkills.groundAhead(sp, sp.position(), f, 6);
        int n = Math.max(1, (int) k.num("thorns", 8));
        int first = Math.max(4, (int) k.num("first", 10));
        int every = Math.max(10, (int) k.num("every", 10));
        int bloomAt = (int) k.num("bloomAt", first + n * every);
        double thorn = k.num("thorn", 0.9);
        double perSeed = k.num("perSeed", 0.6);
        int slow = (int) k.num("slow", 1);
        double zoneHeal = JobUpgrades.num(sp, k, "zoneHeal", 0.015);
        JobFx14.lotus(level0, V.up(c, 0.06), r, 0, 3, first / 20.0, false, Opt.of("alpha", 0.9, "fade", 0.0), PETAL, PETAL_CORE);
        for (int i = 0; i < 10; i++) {
            double a = i * JobTraits14.TAU / 10;
            Vec3 p = V.up(PriestLine.ground(level0, V.add(c, new Vec3(Math.cos(a), 0, Math.sin(a)), r * 0.95)), 0.5);
            int at = i;
            RuneKit.later(at, () -> rose(level0, p, 0.7, 1.6, Opt.empty()));
        }
        // 2026-12-27 더 화려하게 (사용자 "전체적으로 덜 화려함"): 정원 끝까지 퍼지는 꽃잎 고리 · 가운데 솟는 꽃빛 기둥 · 꽃잎 소용돌이
        RuneKit.novaRing(level0, c, 0.6, r / 0.6, PETAL, PETAL_CORE, Opt.of("life", 0.5));
        JobFx.beam(level0, V.up(c, 0.1), V.up(c, 7.5), PETAL, PETAL_CORE, 1.8, 0.55, Opt.of("alpha", 0.85));
        JobFx14.bloom(level0, V.up(c, 1.4), 1.6, 2, 6, 0.7, false, Opt.of("alpha", 0.95), PETAL, PETAL_CORE);
        for (int i = 0; i < 14; i++) {
            double a = i * JobTraits14.TAU / 14;
            Vec3 p = V.up(V.add(c, new Vec3(Math.cos(a), 0, Math.sin(a)), r * 0.35), 0.3);
            Vec3 d = V.unit(new Vec3(-Math.sin(a) * 0.8, 1.0, Math.cos(a) * 0.8));
            JobTraits14.petal(level0, p, d, 3.5 + Kit.rand() * 1.5, 0.2, 0.9, Opt.empty());
        }
        for (int t2 = 0; t2 < bloomAt; t2 += 20) {
            int tt = t2;
            RuneKit.later(Math.max(first - 1, t2), () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel level = sp.level();
                JobFx14.lotus(level, V.up(c, 0.06), r, 3, 3, 1.1, true, Opt.of("alpha", 0.75, "fade", 0.08, "spin", tt * 1.5), PETAL, PETAL_CORE);
                // 2026-12-27 정원 둘레: 칠한 꽃잎 고리 (분홍 · 초록이 섞여 흙빛으로 보였음 — CI 52068577361) 대신 1초마다 가장자리까지 퍼지는 분홍 물결 · 가장자리 장미 다섯
                // (작게 시작해 퍼짐 — 큰 그림은 가까운 1인칭 눈앞 거름에 걸려 쓴 사람에게 안 보임)
                RuneKit.novaRing(level, c, r * 0.55, 0.82, PETAL, PETAL_CORE, Opt.of("life", 1.0, "alpha", 0.75, "fade", 0.45));
                for (int q = 0; q < 5; q++) {
                    double a = (q + (tt / 20) * 0.5) * JobTraits14.TAU / 5;
                    rose(level, V.up(PriestLine.ground(level, V.add(c, new Vec3(Math.cos(a), 0, Math.sin(a)), r * 0.95)), 0.5), 0.6, 1.0, Opt.empty());
                }
            });
        }
        SkillFx.play(level0, "block.azalea_leaves.place", c, 0.8, 1.0);
        SkillFx.play(level0, "block.beacon.activate", c, 1.6, 0.5);
        for (int i = 0; i < n; i++) {
            int ii = i;
            RuneKit.later(first + i * every, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel level = sp.level();
                int shown = 0;
                for (LivingEntity e : Kit.around(sp, c, r, 4)) {
                    if (shown++ < 6) vines(level, e);
                    RuneKit.effect(e, "slowness", every + 12, slow);
                    JobKit.strike(sp, e, j, P, thorn, true, false, life, 0, d -> cast.landed(ii, thorn, e));
                }
                for (ServerPlayer o : JobTraits4.allies(sp, c, r)) {
                    PriestLine.healOver(sp, j, o, RpgHealth.maxOf(o) * zoneHeal);
                    if (RuneKit.fxQuota("saintGardenHeal", 6)) JobFx14.bloom(level, V.up(o.position(), o.getBbHeight() + 0.5), 0.22, 2, 5, 0.45, false, (o == sp ? JobFx.hide1p(sp)
                            : Opt.empty()).with("vel", RuneKit.bodyVel(o)), PETAL, PETAL_CORE);
                }
                for (int q = 0; q < 8; q++) {
                    double a = q * JobTraits14.TAU / 8 + ii * 0.35;
                    Vec3 p = V.up(V.add(c, new Vec3(Math.cos(a), 0, Math.sin(a)), r * (0.4 + 0.5 * ((q % 2)))), 0.4 + (q % 3) * 0.4);
                    Vec3 tan = V.unit(new Vec3(-Math.sin(a), 0.3, Math.cos(a)));
                    JobTraits14.petal(level, p, tan, 3.0, 0.2, 0.6, Opt.empty());
                }
                // 2026-12-27 정원 곳곳에 장미가 피어나고 · 가장자리에서 꽃잎이 솟음
                for (int q = 0; q < 4; q++) {
                    double a = Kit.rand() * JobTraits14.TAU;
                    Vec3 p = V.up(PriestLine.ground(level, V.add(c, new Vec3(Math.cos(a), 0, Math.sin(a)), r * (0.25 + 0.65 * Kit.rand()))), 0.45);
                    rose(level, p, 0.5 + Kit.rand() * 0.15, 0.8, Opt.empty());
                }
                for (int q = 0; q < 6; q++) {
                    double a = q * JobTraits14.TAU / 6 + ii * 0.5;
                    Vec3 p = V.up(V.add(c, new Vec3(Math.cos(a), 0, Math.sin(a)), r * 0.95), 0.2);
                    JobTraits14.petal(level, p, V.unit(new Vec3(-Math.cos(a) * 0.25, 1.0, -Math.sin(a) * 0.25)), 3.0 + Kit.rand() * 1.5, 0.18, 0.7, Opt.empty());
                }
                if (ii % 2 == 0) RuneKit.novaRing(level, c, r * 0.3, r * 0.7 / (r * 0.3), PETAL, PETAL_CORE, Opt.of("life", 0.4, "alpha", 0.55));
                SkillFx.play(level, "block.sweet_berry_bush.place", c, 0.8 + ii * 0.05, 0.8);
            });
        }
        RuneKit.later(bloomAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel level = sp.level();
            JobFx14.lotus(level, V.up(c, 0.08), r, 4, 4, 0.7, false, Opt.of("alpha", 0.95), PETAL, PETAL_CORE);
            JobFx14.bloom(level, V.up(c, 1.6), 2.4, 2, 6, 0.9, false, Opt.of("alpha", 0.95), PETAL, PETAL_CORE);
            RuneKit.novaRing(level, c, 0.8, r / 0.8 - 1, PETAL, PETAL_CORE, Opt.of("life", 0.5));
            // 2026-12-27 활짝: 하늘로 치솟는 꽃빛 기둥 · 한 박자 뒤 더 크게 퍼지는 고리
            JobFx.beam(level, V.up(c, 0.1), V.up(c, 11), PETAL, PETAL_CORE, 2.8, 0.7, Opt.of("alpha", 0.9));
            JobFx.burst(level, V.up(c, 1.2), 2.2, PETAL, PETAL_CORE, 0.5, Opt.empty());
            RuneKit.later(5, () -> RuneKit.novaRing(level, c, 1.0, r * 1.3 - 1, PETAL, PETAL_CORE, Opt.of("life", 0.55, "alpha", 0.8)));
            for (int i = 0; i < 12; i++) {
                double a = i * JobTraits14.TAU / 12;
                Vec3 p = V.up(PriestLine.ground(level, V.add(c, new Vec3(Math.cos(a), 0, Math.sin(a)), r * (0.3 + 0.6 * Kit.rand()))), 0.6);
                rose(level, p, 0.55, 0.8, Opt.empty());
            }
            for (int i = 0; i < 24; i++) {
                double a = Kit.rand() * JobTraits14.TAU;
                Vec3 p = V.up(V.add(c, new Vec3(Math.cos(a), 0, Math.sin(a)), Kit.rand() * r), 0.3);
                JobTraits14.petal(level, p, V.unit(new Vec3((Kit.rand() - 0.5) * 0.5, 1, (Kit.rand() - 0.5) * 0.5)), 4.0 + Kit.rand() * 3, 0.2, 0.9, Opt.empty());
            }
            SkillFx.play(level, "block.cherry_leaves.break", c, 0.8, 1.0);
            SkillFx.play(level, "block.amethyst_block.resonate", c, 1.2, 0.9);
            SkillFx.play(level, "entity.player.levelup", c, 1.7, 0.45);
            for (LivingEntity e : Kit.around(sp, c, r, 4)) {
                int s = PriestLine.takeSeeds(sp, e);
                if (s <= 0) continue;
                double m = perSeed * s;
                JobKit.strike(sp, e, j, P, m, true, true, life, 0, d -> {
                    cast.landed(n, 0, null);
                    if (e.level() instanceof ServerLevel el) {
                        JobFx14.bloom(el, Kit.bodyPoint(e), 0.9 + Kit.bodyPad(e) * 0.4 + s * 0.1, 2, 6, 0.6, false, Opt.of("vel", RuneKit.entVel(e)), PETAL, PETAL_CORE);
                        JobFx.burst(el, Kit.bodyPoint(e), 1.0 + Kit.bodyPad(e) * 0.4, PETAL, PETAL_CORE, 0.35, Opt.of("vel", RuneKit.entVel(e)));
                    }
                });
            }
        });
        return true;
    }

    /** 가시덩굴: 적 둘레 땅 세 곳에서 덩굴이 솟아 몸을 휘감음 (세계수 묶음 덩굴) · 발밑 장미 */
    static void vines(ServerLevel level, LivingEntity e) {
        Vec3 b = V.up(Kit.bodyPoint(e), 0.2);
        double pad = Kit.bodyPad(e);
        double a0 = Kit.rand() * JobTraits14.TAU;
        for (int q = 0; q < 3; q++) {
            double a = a0 + q * JobTraits14.TAU / 3;
            Vec3 g = PriestLine.ground(level, V.add(e.position(), new Vec3(Math.cos(a), 0, Math.sin(a)), 1.1 + pad));
            JobFx15.tendril(level, V.up(g, 0.05), V.add(b, new Vec3(Math.cos(a + 1.2), 0, Math.sin(a + 1.2)), 0.25 + pad * 0.5), 0, 4, 0.45, false, Opt.of("alpha", 0.95), VINE,
                    VINE_CORE);
        }
        rose(level, V.up(e.position(), 0.35), 0.35 + pad * 0.2, 0.6, Opt.of("vel", RuneKit.entVel(e)));
        if (RuneKit.fxQuota("saintVineSound", 2)) SkillFx.play(level, "block.vine.place", e.position(), 0.8, 0.8);
    }

    // ------------------------------------------------------------ 버터플라이 댄스

    /**
     * 버터플라이 댄스 (태세 dur 틱): 빛의 나비 butterflies 마리가 둘레를 맴돎 — 홀 평타 · 직업 스킬이 맞을 때마다 쉬는 나비 하나가 그 적에게 날아가 한 번 더 침 (평타 ×
     * ratio · 꽃씨 +1) → 가장 다친 아군에게 날아가 회복 (allyHeal) → back 틱 뒤 다시 맴돎 (PriestLine.butterfly)
     */
    static boolean dance(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        int dur = (int) Math.round(JobUpgrades.num(sp, k, "dur", 210));
        JobTraits.startStance(sp, k, dur);
        PriestLine.danceStart(sp);
        ServerLevel level = sp.level();
        Vec3 c = chest(sp);
        for (int i = 0; i < 3; i++) {
            Vec3 to = PriestLine.flyAt(sp, i, mmorpg.fabric.Tasks.now() + 6);
            JobFx14.flyTo(level, V.up(c, 0.2), to, 6, 0.32, 0.4, Opt.of("alpha", 0.95), GOLD, GOLD_CORE);
        }
        for (int i = 0; i < 16; i++) {
            Vec3 d = V.unit(new Vec3(Kit.rand() - 0.5, 0.3 + Kit.rand() * 0.6, Kit.rand() - 0.5));
            JobFx14.fly(level, V.add(c, d, 0.4), 0.2, 0, 6, 0.8 + Kit.rand() * 0.3, true, Opt.of("dir", d, "speed", 2.0 + Kit.rand() * 1.5, "alpha", 0.85), i % 2 == 0 ? GOLD
                    : PETAL, i % 2 == 0 ? GOLD_CORE : PETAL_CORE);
        }
        JobFx14.lotus(level, V.up(sp.position(), 0.06), 2.6, 0, 6, 0.8, false, Opt.of("alpha", 0.9), PETAL, PETAL_CORE);
        JobFx.aura(sp, GOLD, GOLD_CORE, 2.4, 0.7, 0.7);
        // 2026-12-27 더 화려하게: 몸 둘레로 꽃잎 소용돌이가 솟고 · 금빛 고리가 퍼짐
        Vec3 g0 = sp.position();
        for (int i = 0; i < 12; i++) {
            double a = i * JobTraits14.TAU / 12;
            int at = i / 3;
            Vec3 p = V.up(V.add(g0, new Vec3(Math.cos(a), 0, Math.sin(a)), 1.2), 0.2 + i * 0.12);
            Vec3 d = V.unit(new Vec3(-Math.sin(a), 0.9, Math.cos(a)));
            RuneKit.later(at, () -> JobTraits14.petal(level, p, d, 3.0, 0.18, 0.8, Opt.empty()));
        }
        RuneKit.novaRing(level, g0, 0.5, 6, GOLD, GOLD_CORE, Opt.of("life", 0.4, "alpha", 0.8));
        SkillFx.play(level, "block.amethyst_block.resonate", sp.position(), 1.6, 0.8);
        SkillFx.play(level, "entity.allay.ambient_with_item", sp.position(), 1.4, 0.6);
        return true;
    }

    // ------------------------------------------------------------ 엘리시움 블룸

    /**
     * 엘리시움 블룸: 꽃이 피는 봄밤 (rpg:ult_spring) — 발밑 둘레 radius 칸에 거대한 빛의 연꽃 · 앞 하늘에 꽃봉오리 → 안의 아군 (나 포함) undying 틱 쓰러지지 않음 · 나쁜
     * 효과 제거 → first 틱부터 every 틱마다 volleys 번 꽃비 (안의 적 petal · 꽃씨 +1 — 이 동안 꽃씨는 피지 않고 모임) → finalAt 틱 연꽃이 활짝 피며 모든 꽃씨가 한꺼번에
     * 개화 (꽃씨 하나당 per — 큰 숫자) + 아군 모두 최대 체력 × heal 회복
     */
    static boolean ult(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level0 = sp.level();
        String life = RuneKit.lifeToken(sp);
        PriestLine.Cast cast = PriestLine.begin(sp, j, k);
        int volleys = Math.max(1, (int) k.num("volleys", 8));
        int first = Math.max(6, (int) k.num("first", 20));
        int every = Math.max(10, (int) k.num("every", 10));
        int finalAt = (int) k.num("finalAt", first + volleys * every + 2);
        double r = k.num("radius", 12);
        double heal = JobUpgrades.num(sp, k, "heal", 0.25);
        int undying = (int) k.num("undying", 80);
        Vec3 c0 = sp.position();
        Vec3 f = Kit.facingOf(sp);
        Vec3 ground = PriestLine.ground(level0, c0);
        PriestLine.holdBlooms(sp, true);
        Ult.sky(level0, c0, "rpg:ult_spring", finalAt + 30);
        for (ServerPlayer o : JobTraits4.allies(sp, ground, r)) {
            RuneKit.cleanse(o);
            JobTraits14.bloomFor(o, undying);
        }
        JobFx14.lotus(level0, V.up(ground, 0.06), r, 0, 3, 0.45, false, Opt.of("alpha", 0.95), PETAL, PETAL_CORE);
        Vec3 budAt = V.up(V.add(ground, f, 2.5), 3.6);
        Vec3 look = sp.getViewVector(1F);
        Vec3 bud1p = V.add(V.add(sp.getEyePosition(), look, 2.0), JobFx.screenUp(look), 0.85);
        JobFx14.bloom(level0, V.up(budAt, -1.0), 1.8, 0, 2, 0.5, false, JobFx.hide1p(sp).with("dir", V.UP, "speed", 2.0), PETAL, PETAL_CORE);
        // 땅의 연꽃 · 하늘의 꽃봉오리: 20틱마다 다시 그림 (1.15초 — 겹쳐 이어짐). 2026-12-27 CI 52055367621 영상: 한 번에 5초짜리로 그리면 꽃잎 비 (그림이 보는 사람마다
        // 하나씩) 가 이펙트 상한 (Vfx.MAX_FX — 오래된 것부터 지움) 을 채워 처음 그린 연꽃 · 꽃봉오리가 먼저 지워져 보이지 않았음
        for (int t = 9; t < finalAt - 2; t += 20) {
            int tt = t;
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel lv = sp.level();
                double rest = Math.min(1.15, (finalAt - tt + 2) / 20.0);
                JobFx14.lotus(lv, V.up(ground, 0.06), r, 3, 3, rest, true, Opt.of("alpha", 0.9, "fade", 0.12, "spin", tt * 1.5), PETAL, PETAL_CORE);
                JobFx14.bloom(lv, budAt, 1.8 + tt * 0.002, 0, 2, rest, true, JobFx.hide1p(sp).with("fps", 4.0, "fade", 0.12, "spin", 0.0), PETAL, PETAL_CORE);
                JobFx14.bloom(lv, bud1p, 0.36, 0, 2, rest, true, JobFx.only1p(sp).with("fps", 4.0, "fade", 0.12, "spin", 0.0), PETAL, PETAL_CORE);
                // 정원의 꽃 여섯 (둘레 r × 0.5 · 눈높이 — 활짝 핀 채 빛살): 땅의 큰 연꽃은 1인칭 발밑이라 보이지 않으니 (PhantomFx 눈앞 거름) 둘레의 꽃이 정원을 보여 줌
                for (int q = 0; q < 6; q++) {
                    double a = q * JobTraits14.TAU / 6 + 0.5;
                    Vec3 fp = V.up(V.add(ground, new Vec3(Math.cos(a), 0, Math.sin(a)), r * 0.5), 1.3 + (q % 2) * 0.5);
                    JobFx14.bloom(lv, fp, 0.95, tt < 12 ? 2 : 4, tt < 12 ? 4 : 2, rest, tt >= 12, Opt.of("fps", 6.0, "fade", 0.12, "alpha", 0.95), PETAL, PETAL_CORE);
                }
            });
        }
        RuneKit.godRays(sp, level0, ground, 2.5, 5, GOLD, GOLD_CORE, Opt.of("h", 11.0, "life", 1.0, "alpha", 0.6, "skipNear", true));
        JobFx.aura(sp, j, 3.0, 1.0, 1.0);
        JobFx.eyeRing(sp, j, 2.4, 1.1, 0.5);
        SkillFx.play(level0, "block.beacon.activate", c0, 1.2, 0.8);
        SkillFx.play(level0, "block.amethyst_block.resonate", c0, 0.8, 1.0);
        for (int i = 0; i < volleys; i++) {
            int ii = i;
            RuneKit.later(first + i * every, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel lv = sp.level();
                double turn = ii % 2 == 0 ? 1 : -1;
                // 꽃잎 비 (2026-12-27 26 → 14 · 조금 크게 — 그림이 보는 사람마다 하나씩이라 이펙트 상한을 덜 씀)
                for (int q = 0; q < 14; q++) {
                    double a = q * JobTraits14.TAU / 14 + ii * 0.4;
                    double rr = r * (0.3 + 0.65 * ((q % 3) / 2.0));
                    Vec3 p = V.up(V.add(ground, new Vec3(Math.cos(a), 0, Math.sin(a)), rr), 2.5 + (q % 4) * 0.7);
                    Vec3 d = V.unit(new Vec3(-Math.sin(a) * turn * 0.6, -1, Math.cos(a) * turn * 0.6));
                    JobTraits14.petal(lv, p, d, 4.5 + (q % 3), 0.38, 0.7, Opt.empty());
                }
                JobFx14.bloom(lv, budAt, 1.95, 1, 1, 0.3, false, JobFx.hide1p(sp).with("alpha", 0.9), PETAL, PETAL_CORE);
                SkillFx.play(lv, "block.cherry_leaves.break", ground, 0.9 + ii * 0.03, 0.8);
                double petal = k.num("petal", 2.5);
                for (LivingEntity e : Kit.around(sp, ground, r, 4)) {
                    JobKit.strike(sp, e, j, P, petal, true, false, life, 0, d -> {
                        cast.landed(ii, petal, e);
                        if (e.level() instanceof ServerLevel el && RuneKit.fxQuota("saintUltHit", 6)) {
                            JobFx14.bloom(el, Kit.bodyPoint(e), 0.75 + Kit.bodyPad(e) * 0.35, 5, 3, 0.4, false, Opt.of("vel", RuneKit.entVel(e)), PETAL, PETAL_CORE);
                            for (int q = 0; q < 2; q++) JobTraits14.petal(el, Kit.bodyPoint(e), V.unit(new Vec3(Kit.rand() - 0.5, Kit.rand() * 0.6, Kit.rand() - 0.5)), 4.0, 0.24,
                                    0.5, Opt.empty());
                        }
                    });
                }
            });
        }
        JobKit.motionLater(sp, "priest_ult:bloom", finalAt - 4, life);
        RuneKit.later(finalAt, () -> {
            PriestLine.holdBlooms(sp, false);
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 flowerAt = V.up(budAt, -0.3);
            JobFx14.bloom(lv, flowerAt, 3.2, 2, 6, 1.2, false, JobFx.hide1p(sp).with("alpha", 1.0), PETAL, PETAL_CORE);
            JobFx14.bloom(lv, flowerAt, 3.8, 3, 4, 1.0, false, JobFx.hide1p(sp).with("alpha", 0.35, "coreAlpha", 0.3), GOLD, GOLD_CORE);
            JobFx14.bloom(lv, bud1p, 0.55, 2, 6, 1.0, false, JobFx.only1p(sp), PETAL, PETAL_CORE);
            JobFx14.lotus(lv, V.up(ground, 0.06), r, 5, 3, 0.7, false, Opt.of("alpha", 0.95), PETAL, PETAL_CORE);
            Ult.flash(lv, ground, GOLD, Opt.empty(), sp);
            RuneKit.godRays(sp, lv, ground, r * 0.5, 8, GOLD, GOLD_CORE, Opt.of("h", 12.0, "life", 1.0, "alpha", 0.75, "skipNear", true));
            RuneKit.novaRing(lv, ground, 0.8, r / 0.8 - 1, PETAL, PETAL_CORE, Opt.of("life", 0.55));
            for (int i = 0; i < 14; i++) {
                Vec3 d = V.unit(new Vec3(Kit.rand() - 0.5, 0.2 + Kit.rand() * 0.8, Kit.rand() - 0.5));
                JobFx14.fly(lv, V.add(flowerAt, d, 0.6), 0.32, 0, 6, 1.0 + Kit.rand() * 0.4, true, Opt.of("dir", d, "speed", 2.5 + Kit.rand() * 2.5, "alpha", 0.95), i % 3 == 0
                        ? LEAF : GOLD, i % 3 == 0 ? LEAF_CORE : GOLD_CORE);
            }
            for (int i = 0; i < 20; i++) {
                Vec3 d = V.unit(new Vec3(Kit.rand() - 0.5, Kit.rand() * 0.7 - 0.2, Kit.rand() - 0.5));
                JobTraits14.petal(lv, V.add(flowerAt, d, 0.8), d, 3.5 + Kit.rand() * 3, 0.22, 1.0, Opt.empty());
            }
            SkillFx.play(lv, "block.amethyst_block.resonate", ground, 0.7, 1.0);
            SkillFx.play(lv, "block.beacon.power_select", ground, 1.4, 0.9);
            SkillFx.play(lv, "entity.player.levelup", ground, 1.5, 0.6);
            for (ServerPlayer o : JobTraits4.allies(sp, ground, r)) {
                PriestLine.healOver(sp, j, o, RpgHealth.maxOf(o) * heal);
                Opt oo = (o == sp ? JobFx.hide1p(sp) : Opt.empty()).with("vel", V.add(RuneKit.bodyVel(o), new Vec3(0, 0.5, 0)));
                JobFx14.bloom(lv, V.up(o.position(), o.getBbHeight() + 0.7), 0.6, 2, 5, 0.8, false, oo, PETAL, PETAL_CORE);
                JobFx.healCross(lv, V.up(o.position(), 1.3), 0.55, j, 0.7, oo);
            }
            double per = k.num("per", 2.4);
            for (LivingEntity e : Kit.around(sp, ground, r, 4)) {
                int s = PriestLine.takeSeeds(sp, e);
                if (s <= 0) continue;
                JobKit.strike(sp, e, j, P, per * s, true, true, life, 0, d -> {
                    cast.landed(volleys, 0, null);
                    JobImpact.fx(sp, e, j, 1.4);
                    if (e.level() instanceof ServerLevel el) {
                        JobFx14.bloom(el, Kit.bodyPoint(e), 1.0 + Kit.bodyPad(e) * 0.4 + s * 0.12, 2, 6, 0.6, false, Opt.of("vel", RuneKit.entVel(e)), PETAL, PETAL_CORE);
                        JobFx.burst(el, Kit.bodyPoint(e), 1.1 + Kit.bodyPad(e) * 0.5, GOLD, GOLD_CORE, 0.35, Opt.of("vel", RuneKit.entVel(e)));
                    }
                });
            }
        });
        return true;
    }
}
