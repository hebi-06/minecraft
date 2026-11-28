package mmorpg.fabric.job;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Jobs;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.Ult;
import mmorpg.fabric.skill.Guards;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-11-28 전사 각성 자이언트 슬레이어 (워로드 자리 — 사용자 "전사 각성과 수호기사 각성을 추가할거임", 고른 컨셉: 특성 "맞힐 때마다 도끼가 커짐 (최대 3배 — 범위 ·
 * 피해 증가), 보스에 강함" · ① 커진 도끼로 앞을 내려찍음 ② 뛰어올라 착지 충격파 ③ 거대한 도끼로 앞을 크게 휩쓺 ④ 태세: 도끼가 단숨에 최대 크기 ⑤ 궁: 하늘까지 닿는
 * 도끼로 내려찍어 땅이 쪼개짐 · 색: 무쇠 · 서리 낀 강철 · 붉은 룬): 자이언트 폴 · 퀘이크 리프 · 타이탄 스윕 · 자이언트 하트 · 헤븐 클리버. 특성 「거대화」 는
 * JobTraits18 — 스킬의 3D 도끼 (tools/vfx_hd.py giant_axe) 크기 · 범위가 거대화만큼 커짐. 몸 쓰는 직업 기준 (제 몸 · 제 도끼), 화면은 흔들지 않음.
 */
final class GiantslayerSkills {
    private GiantslayerSkills() {}

    /** 거대화 0 의 3D 도끼 크기 (길이 약 2.5칸 — 직업 도끼와 비슷) */
    static final double AXE = 0.85;
    private static final double[] RUNE = JobTraits18.RUNE;
    private static final double[] STEEL = JobTraits18.STEEL;

    static void register() {
        JobSystem.register("giantslayer_cleave", GiantslayerSkills::cleave);
        JobSystem.register("giantslayer_leap", GiantslayerSkills::leap);
        JobSystem.register("giantslayer_sweep", GiantslayerSkills::sweep);
        JobSystem.register("giantslayer_heart", GiantslayerSkills::heart);
        JobSystem.register("giantslayer_ult", GiantslayerSkills::ult);
    }

    // ------------------------------------------------------------ 3D 도끼 내려치기

    /** 내려치는 각 deg (머리 위 0° → 앞 90° → 앞 아래) 의 자루 쪽 (손잡이 → 도끼머리) */
    private static Vec3 haftAt(Vec3 f, double deg) {
        double r = Math.toRadians(deg);
        return V.add(V.scale(V.UP, Math.cos(r)), f, Math.sin(r));
    }

    /** 내려치는 각 deg 의 3D 도끼 회전 (자루 = haftAt · 날 = 내려치는 쪽) */
    private static Quaternionf chopPose(Vec3 f, double deg) {
        double r = Math.toRadians(deg);
        return JobAxe3d.pose(haftAt(f, deg), V.add(V.scale(V.UP, -Math.sin(r)), f, Math.cos(r)));
    }

    /**
     * 커진 도끼를 들어 내려침: 손잡이 자리 grip (틱마다 다시 읽음 — 뛰는 몸을 따라감) 를 축으로 a0 (뒤 위) → a1 (앞 땅) 을 up 틱 들어 올리며 자라고 (작게 → scale)
     * down 틱 내려침 (내려칠수록 빨라짐) → hold 틱 박혀 있다 오그라들며 사라짐. 도끼머리가 닿는 자리를 돌려줌 (마지막 grip 기준 — 부른 쪽은 그 틱에 다시 셈)
     */
    static void chop(ServerPlayer sp, java.util.function.Supplier<Vec3> grip, java.util.function.Supplier<Vec3> grip1p, Vec3 f, double a0, double a0fp, double a1,
            int up, int down, int hold, double scale) {
        // 2026-11-28 CI 46149108920 1인칭 영상: 어깨 위 손잡이에서 자란 자루가 눈앞을 지나 화면을 갈색 띠로 덮었음 → 둘레 사람 · 3인칭은 그대로 (주인이 1인칭이면 숨김),
        // 주인의 1인칭에는 손잡이를 눈앞 아래로 옮긴 도끼 (곧게 선 데서 내려침 — 자루가 눈 위를 지나지 않음)
        int life = Math.max(1, up + down) + hold + 8;
        chopIn(Vfx.at(sp.level(), grip.get(), life, PhantomFx.hide1p(sp)), grip, f, a0, a1, up, down, hold, scale);
        chopIn(Vfx.at(sp.level(), grip1p.get(), life, PhantomFx.only1p(sp)), grip1p, f, a0fp, a1, up, down, hold, scale);
    }

    /** 1인칭 도끼 손잡이: 발 위 h · 앞 ahead · 오른쪽 side (몸을 따라감) */
    static java.util.function.Supplier<Vec3> grip1p(ServerPlayer sp, Vec3 f, double ahead, double h, double side) {
        Vec3 r = V.rightOf(f);
        return () -> V.add(V.up(V.add(sp.position(), f, ahead), h), r, side);
    }

    private static Vfx.Prop chopIn(Vfx.Fx fx, java.util.function.Supplier<Vec3> grip, Vec3 f, double a0, double a1, int up, int down, int hold, double scale) {
        int n = Math.max(1, up + down);
        Vec3 g0 = grip.get();
        Vfx.Prop p = JobTraits18.axe(fx, g0, JobTraits18.GRIP, chopPose(f, a0 - 30), scale * 0.35);
        for (int i = 1; i <= n; i++) {
            int ii = i;
            fx.on(i, () -> {
                double a;
                double s;
                if (ii <= up) {
                    double t = ii / (double) Math.max(1, up);
                    a = a0 - 30 + 30 * t;
                    s = scale * (0.35 + 0.65 * t * (2 - t));
                } else {
                    double t = (ii - up) / (double) Math.max(1, down);
                    a = a0 + (a1 - a0) * t * t;
                    s = scale;
                }
                p.to(grip.get(), chopPose(f, a), s, 1);
            });
        }
        fx.on(n + hold, () -> p.size(scale * 0.08, 6));
        fx.on(n + hold + 6, p::remove);
        return p;
    }

    /** 내려친 도끼머리가 닿는 땅 (손잡이 grip 에서 a1 쪽으로 REACH × scale) */
    private static Vec3 headAt(ServerLevel level, Vec3 grip, Vec3 f, double a1, double scale, double groundY) {
        Vec3 h = V.add(grip, haftAt(f, a1), JobTraits18.REACH * scale);
        return new Vec3(h.x, RuneKit.groundAt(level, V.up(h, 1.5), groundY), h.z);
    }

    /** 이 자리가 앞으로 뻗은 띠 (origin 에서 f 쪽 0 ~ len · 폭 width) 안인지 (몸 반지름 덤) */
    static boolean inStrip(LivingEntity e, Vec3 origin, Vec3 f, double len, double width) {
        Vec3 d = V.sub(e.position(), origin);
        double along = d.x * f.x + d.z * f.z;
        double side = Math.abs(d.x * f.z - d.z * f.x);
        double pad = Kit.bodyPad(e) * 0.6;
        return along >= -0.6 - pad && along <= len + pad && side <= width / 2 + pad;
    }

    /** 띠 안의 적 (가운데 + 둘레 반지름으로 찾고 띠로 거름 · 높이 3칸) */
    static List<LivingEntity> strip(ServerPlayer sp, Vec3 origin, Vec3 f, double len, double width) {
        Vec3 mid = V.add(origin, f, len / 2);
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : Kit.around(sp, V.up(mid, 1.0), Math.hypot(len / 2, width / 2) + 1.0, 3.0)) if (inStrip(e, origin, f, len, width)) out.add(e);
        return out;
    }

    /** 내려찍은 자리의 연출: 칠한 갈라지는 땅 · 터짐 · 3D 돌창 · 튀는 돌 · 붉은 불씨 · 흙먼지 · 소리 (k = 크기 배 — 거대화) */
    private static void impact(ServerPlayer sp, Jobs.Job j, Vec3 ground, double radius, double k) {
        ServerLevel level = sp.level();
        JobFx.smash(level, V.up(ground, 0.05), radius, j, 0.5 + 0.08 * k, Opt.empty());
        JobFx.burst(level, V.up(ground, 0.45), 0.7 + 0.25 * k, j, 0.32, Opt.empty());
        PhantomFx.rocks(level, V.up(ground, 0.2), (int) Math.round(5 + 3 * k), 4.2, 0.14 + 0.03 * k);
        PhantomFx.embers(level, PhantomFx.lib(j), V.up(ground, 0.4), (int) Math.round(6 + 3 * k), 1.2 + 0.4 * k, 0.24, 12);
        JobFx.dirt(level, ground, j, (int) Math.round(5 + 3 * k), 3, EarthFx.DUST);
        for (int i = 0; i < 3 + (int) k; i++) {
            double a = Kit.rand() * Math.PI * 2;
            double r = radius * (0.55 + Kit.rand() * 0.45);
            EarthFx.spike3d(level, EarthFx.ground(level, new Vec3(ground.x + Math.cos(a) * r, ground.y, ground.z + Math.sin(a) * r)), 0.32 + 0.1 * k, 0.15, 0.35, RUNE);
        }
        SkillFx.play(level, "mace.heavy_smash_ground", ground, 0.8, 0.9);
        SkillFx.play(level, "random.anvil_land", ground, 0.5, 0.45);
    }

    // ------------------------------------------------------------ 자이언트 폴

    /**
     * 자이언트 폴: 앞으로 lunge 칸 뛰어오르며 (windup 틱 · hop 칸 높이) 커진 3D 도끼를 머리 뒤까지 들어 올렸다가 내려찍음 → 앞 len 칸 · 폭 width 칸 띠 (mult — 거대화만큼
     * 길고 넓음) · 찍은 자리부터 땅이 갈라짐 (붉은 룬 빛)
     */
    static boolean cleave(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        int windup = Math.max(2, (int) k.num("windup", 8));
        String life = RuneKit.lifeToken(sp);
        ServerLevel level0 = sp.level();
        Vec3 f0 = Kit.facingOf(sp);
        double area = JobTraits18.area(sp);
        double big = JobTraits18.axeScale(sp);
        double scale = AXE * big;
        Vec3 land = JobMove.landAhead(sp, k.num("lunge", 1.2), sp.getY()).apply(sp.position());
        JobMove.run(sp, JobMove.hop(0, windup, JobMove.at(land), k.num("hop", 0.9)));
        RpgCombat.setSteadfast(sp, windup + 4);
        // 손잡이: 오른 어깨 위 (1인칭에서 자루가 화면 가운데를 가르지 않게 조금 오른쪽) — 몸을 따라감
        Vec3 r0 = V.rightOf(f0);
        java.util.function.Supplier<Vec3> grip = () -> V.add(V.up(V.add(sp.position(), f0, 0.4), 1.9), r0, 0.35);
        chop(sp, grip, grip1p(sp, f0, 2.0, 0.95, 0.55), f0, -45, 5, 112, Math.max(1, windup - 3), 3, 6, scale);
        JobFx.charge(sp, j, new Vec3(0.35, 2.3, -0.35), windup - 1, 0.55 + 0.1 * big);
        PhantomFx.embers(level0, PhantomFx.lib(j), V.up(grip.get(), 0.6), 4 + (int) (2 * big), 0.8, 0.2, 10);
        SkillFx.play(level0, "mob.ravager.roar", sp.position(), 1.5, 0.35);
        SkillFx.play(level0, "item.armor.equip_iron", sp.position(), 0.7, 0.8);
        RuneKit.later(windup, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel level = sp.level();
            Vec3 f = f0;
            Vec3 g = EarthFx.ground(level, sp.position());
            double len = k.num("len", 3.6) * area;
            double width = k.num("width", 2.4) * area;
            Vec3 head = headAt(level, grip.get(), f, 112, scale, sp.getY());
            // 내려찍음: 눈앞을 위 → 아래로 긋는 곧은 칼빛 (1인칭 전방 · 3인칭 세운 반달) · 도끼머리 자리 터짐 · 띠를 따라 갈라지는 땅
            JobFx.slash(sp, j, 2.2, 0.15, 1.8 + 0.25 * big, 95.0, 0.22);
            impact(sp, j, head, 1.6 + 0.4 * big, big);
            EarthFx.rift(level, V.add(g, f, 0.6), f, len + 0.8, RUNE, 0.9 + 0.25 * big, 30);
            SkillFx.play(level, "entity.player.attack.sweep", head, 0.6, 0.9);
            Set<UUID> seen = new HashSet<>();
            int[] cnt = {0};
            for (LivingEntity e : strip(sp, g, f, len, width)) {
                if (!seen.add(e.getUUID())) continue;
                JobKit.strike(sp, e, j, P, k.num("mult", 6.5), false, false, life, 0, d -> {
                    if (cnt[0]++ >= 8) return;
                    JobImpact.hit(sp, e, j, 1.4 + 0.2 * big);
                });
            }
        });
        return true;
    }

    // ------------------------------------------------------------ 퀘이크 리프

    /**
     * 퀘이크 리프: 겨눈 곳 (range 칸 — 겨눈 적 앞, 없으면 앞 fallback 칸) 으로 leap 틱 높이 (peak 칸) 뛰어오름 — 커진 3D 도끼를 머리 위로 든 채 → 내려앉으며 내려찍음:
     * 둘레 radius 칸 (거대화만큼 넓음) 충격파 (slam · 띄움 lift) · 땅에 둥근 금 · 둘레에 3D 돌창
     */
    static boolean leap(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        int leapT = Math.max(4, (int) k.num("leap", 12));
        String life = RuneKit.lifeToken(sp);
        ServerLevel level0 = sp.level();
        Vec3 c0 = sp.position();
        Vec3 f0 = Kit.facingOf(sp);
        LivingEntity t = Kit.pickTarget(sp, k.num("range", 10), 25);
        Vec3 to;
        if (t != null) {
            // 땅 위 거리는 뺀 그대로에서 (V.flat 은 단위 벡터 — CI 46149108920: 거리가 늘 1 이라 뛰지 않고 제자리에서 내려찍었음 · 프로스트 레이더와 같은 함정)
            Vec3 d = new Vec3(t.getX() - c0.x, 0, t.getZ() - c0.z);
            double dist = Math.hypot(d.x, d.z);
            to = dist > 1.4 ? V.add(c0, V.unit(d), dist - 1.1 - Kit.bodyPad(t) * 0.5) : c0;
        } else to = JobMove.landAhead(sp, k.num("fallback", 6), c0.y).apply(c0);
        Vec3 face = Math.hypot(to.x - c0.x, to.z - c0.z) > 0.5 ? V.flat(V.sub(to, c0)) : f0;
        JobMove.run(sp, JobMove.hop(0, leapT, JobMove.at(to), k.num("peak", 3.4)));
        RpgCombat.setSteadfast(sp, leapT + 4);
        double area = JobTraits18.area(sp);
        double big = JobTraits18.axeScale(sp);
        double scale = AXE * big;
        Vec3 r0 = V.rightOf(face);
        java.util.function.Supplier<Vec3> grip = () -> V.add(V.up(V.add(sp.position(), face, 0.3), 1.9), r0, 0.3);
        // 뛰는 동안 머리 위로 든 도끼가 자람 (머리 뒤 −35° 로 버팀) → 마지막 3틱 내려침
        chop(sp, grip, grip1p(sp, face, 2.0, 1.0, 0.55), face, -35, 5, 118, Math.max(1, leapT - 3), 3, 5, scale);
        JobFx.dirt(level0, c0, j, 8, 3, EarthFx.DUST);
        JobFx.ring(level0, V.up(c0, 0.06), 1.4, j, false, 0.35, Opt.empty());
        SkillFx.play(level0, "mace.smash_air", c0, 0.7, 0.8);
        SkillFx.play(level0, "entity.ravager.step", c0, 0.6, 1.0);
        // 뛰는 길: 붉은 불씨 줄기
        for (int s = 2; s < leapT; s += 3) {
            RuneKit.later(s, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                PhantomFx.embers(sp.level(), PhantomFx.lib(j), V.up(sp.position(), 1.2), 3, 0.5, 0.18, 8);
            });
        }
        RuneKit.later(leapT, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel level = sp.level();
            Vec3 g = EarthFx.ground(level, sp.position());
            double R = k.num("radius", 3.0) * area;
            JobFx.slash(sp, j, 2.0, 0.2, 1.6 + 0.2 * big, 95.0, 0.22);
            impact(sp, j, V.add(g, face, 1.0), R, big);
            SkillFx.shock(level, V.up(g, 0.1), RUNE, R * 2.0, 0.45);
            JobFx15.halo(level, V.up(g, 0.08), R, 0.45, Opt.of("alpha", 0.95), RUNE, STEEL);
            JobFx.ring(level, V.up(g, 0.1), R * 0.9, j, false, 0.3, Opt.of("alpha", 0.9));
            SkillFx.play(level, "item.mace.smash_ground_heavy", g, 0.8, 1.0);
            for (LivingEntity e : Kit.around(sp, V.up(g, 0.8), R, 2.5)) {
                JobKit.strike(sp, e, j, P, k.num("slam", 3.9), false, false, life, 0, d -> {
                    JobImpact.hit(sp, e, j, 1.3);
                    if (JobKit.pushable(e)) Kit.launch(e, 0, k.num("lift", 0.7), 0);
                });
            }
        });
        return true;
    }

    // ------------------------------------------------------------ 타이탄 스윕

    /**
     * 타이탄 스윕: 도끼를 몸 왼쪽 뒤로 크게 비틀어 windup 틱 동안 도끼가 거대하게 자람 (보통 도끼의 1.5배 × 거대화 — 붉은 룬이 달아오름) → 몸을 크게 돌려 앞 arc° 를
     * 오른쪽으로 휩쓺 (5틱): 둘레 radius 칸 (거대화만큼 넓음 — sweep · 밀쳐냄 · slowFor 틱 둔화)
     */
    static boolean sweep(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        int windup = Math.max(2, (int) k.num("windup", 14));
        String life = RuneKit.lifeToken(sp);
        ServerLevel level0 = sp.level();
        Vec3 f0 = Kit.facingOf(sp);
        double area = JobTraits18.area(sp);
        double big = JobTraits18.axeScale(sp);
        double scale = AXE * big * 1.5;
        double arc = k.num("arc", 300);
        RpgCombat.setSteadfast(sp, windup + 6);
        // 감음: 몸 왼쪽 뒤 낮게 도끼가 자라며 붉게 달아오름 (머리는 바깥 · 자루는 몸쪽 — 가로로 누움)
        Vec3 r0 = V.rightOf(f0);
        double startDeg = arc / 2;
        // 2026-11-28 CI 46149108920 1인칭 영상: 가슴 높이 손잡이의 자루가 화면 아래를 크게 덮었음 → 주인의 1인칭에는 손잡이를 무릎 높이 · 조금 앞으로 (자루는 화면 밖 아래 ·
        // 도끼머리가 앞을 지나는 것이 보임), 둘레 사람 · 3인칭은 그대로
        int n = 5;
        for (int v = 0; v < 2; v++) {
            boolean fp = v == 1;
            java.util.function.Supplier<Vec3> pv = fp ? () -> V.add(V.up(sp.position(), 0.5), f0, 0.5) : () -> V.up(sp.position(), 1.1);
            Vfx.Fx fx = Vfx.at(level0, sp.position(), windup + 16, fp ? PhantomFx.only1p(sp) : PhantomFx.hide1p(sp));
            Vfx.Prop p = JobTraits18.axe(fx, pv.get(), JobTraits18.GRIP, sweepPose(f0, r0, startDeg + 25), scale * 0.3);
            for (int i = 1; i <= windup; i++) {
                double t = i / (double) windup;
                double a = startDeg + 25 - 25 * t;
                double s = scale * (0.3 + 0.7 * t * (2 - t));
                fx.on(i, () -> p.to(pv.get(), sweepPose(f0, r0, a), s, 1));
            }
            // 휩쓸기: 5틱에 arc° (오른쪽으로 — 앞을 지남)
            for (int i = 1; i <= n; i++) {
                double t = i / (double) n;
                double a = startDeg - arc * t;
                fx.on(windup + i, () -> p.to(pv.get(), sweepPose(f0, r0, a), scale, 1));
            }
            fx.on(windup + n + 3, () -> p.size(scale * 0.08, 6));
            fx.on(windup + n + 9, p::remove);
        }
        JobFx.charge(sp, j, new Vec3(-1.2, 1.0, -0.6), windup - 1, 0.6 + 0.1 * big);
        for (int q = 2; q < windup; q += 4) {
            RuneKit.later(q, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                Vec3 head = V.add(V.up(sp.position(), 1.1), V.add(V.scale(f0, Math.cos(Math.toRadians(startDeg))), r0, -Math.sin(Math.toRadians(startDeg))),
                        JobTraits18.REACH * scale * 0.8);
                PhantomFx.embers(sp.level(), PhantomFx.lib(j), head, 3 + (int) big, 0.6, 0.2, 10);
            });
        }
        SkillFx.play(level0, "item.armor.equip_iron", sp.position(), 0.6, 0.9);
        SkillFx.play(level0, "block.grindstone.use", sp.position(), 0.6, 0.6);
        RuneKit.later(windup, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel level = sp.level();
            Vec3 c = sp.position();
            double R = k.num("radius", 5.0) * area;
            // 휩쓴 자리: 땅에 누운 큰 한 바퀴 베기 (앞을 지나는 반달) · 눈앞 가로 칼빛 (1인칭 전방) · 흙먼지 고리 · 붉은 불씨
            JobFx.ring(level, V.up(c, 0.9), R * 0.92, j, true, 0.3, Opt.of("alpha", 0.95));
            JobFx.ring(level, V.up(c, 0.4), R * 0.7, j, true, 0.26, Opt.of("alpha", 0.7));
            JobFx.slash(sp, j, 2.4, 0.3, 3.0 + 0.3 * big, 180.0, 0.24);
            JobFx15.halo(level, V.up(c, 0.08), R, 0.4, Opt.of("alpha", 0.85), RUNE, STEEL);
            JobFx.dirt(level, c, j, 10 + (int) (3 * big), 4, EarthFx.DUST);
            for (int q = 0; q < 6; q++) {
                double a = Math.toRadians(startDeg - arc * (q + 0.5) / 6);
                Vec3 at = V.add(V.up(c, 1.0), V.add(V.scale(f0, Math.cos(a)), r0, -Math.sin(a)), R * 0.8);
                PhantomFx.embers(level, PhantomFx.lib(j), at, 3, 0.8, 0.22, 10);
            }
            SkillFx.play(level, "entity.player.attack.sweep", c, 0.5, 1.0);
            SkillFx.play(level, "mace.smash_air", c, 0.6, 0.9);
            SkillFx.play(level, "entity.ravager.roar", c, 1.2, 0.5);
            int slow = JobUpgrades.ticks(sp, k, "slowFor", (int) k.num("slowFor", 40));
            int[] cnt = {0};
            for (LivingEntity e : Kit.around(sp, V.up(c, 1.0), R, 2.5)) {
                Vec3 d = V.flat(V.sub(e.position(), c));
                if (Math.hypot(e.getX() - c.x, e.getZ() - c.z) > 0.8) { // 땅 위 거리 (V.flat 은 단위 벡터)
                    double ang = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, V.dot(V.unit(d), f0)))));
                    if (ang > arc / 2 + 10) continue; // 바로 뒤 (휩쓸지 않은 몫)
                }
                JobKit.strike(sp, e, j, P, k.num("sweep", 11.7), false, false, life, 0, dd -> {
                    if (cnt[0]++ < 8) JobImpact.hit(sp, e, j, 1.5);
                    if (JobKit.pushable(e)) RuneKit.knock(e, V.len(d) > 0.1 ? d : f0, k.num("knock", 0.9), 0.3);
                    if (!JobKit.isBoss(e)) RuneKit.effect(e, "slowness", slow, 1);
                });
            }
        });
        return true;
    }

    /** 가로 휩쓸기 각 a (도 — 0 = 앞, + = 왼쪽) 의 도끼 회전: 자루 = 그 쪽으로 누움 (조금 아래) · 날 = 도는 쪽 (오른쪽으로 — 시계) */
    private static Quaternionf sweepPose(Vec3 f, Vec3 r, double a) {
        double rad = Math.toRadians(a);
        Vec3 out = V.add(V.scale(f, Math.cos(rad)), r, -Math.sin(rad));
        Vec3 haft = V.unit(V.add(out, V.UP, -0.12));
        Vec3 tangent = V.add(V.scale(f, -Math.sin(rad)), r, -Math.cos(rad));
        return JobAxe3d.pose(haft, V.scale(tangent, -1));
    }

    // ------------------------------------------------------------ 자이언트 하트

    /**
     * 자이언트 하트 (태세 dur 틱): 거대화가 단숨에 최대 (그동안 줄지 않음 — JobTraits18) · 받는 피해 − guard · 밀려나지 않음 · 도끼 평타 + cleave (JobTraits18). 켜질 때: 가슴의
     * 붉은 고동 셋 · 손의 도끼가 머리 위로 솟으며 단숨에 최대 크기로 자랐다 손으로 거둬짐
     */
    static boolean heart(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        int dur = JobUpgrades.ticks(sp, k, "dur", (int) k.num("dur", 180));
        JobTraits.startStance(sp, k, dur);
        Guards.set(sp, dur, k.num("guard", 0.1), null, p -> JobTraits.stanceOn(p, k.id()));
        RpgCombat.setSteadfast(sp, dur);
        JobTraits18.heartOn(sp, j);
        ServerLevel level = sp.level();
        Vec3 c = sp.position();
        String life = RuneKit.lifeToken(sp);
        // 심장 고동 셋 (발밑 붉은 고리가 퍼짐 · 고동 소리)
        for (int q = 0; q < 3; q++) {
            int qq = q;
            RuneKit.later(q * 3, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                JobFx15.halo(sp.level(), V.up(sp.position(), 0.08), 1.2 + qq * 1.2, 0.45, Opt.of("alpha", 0.95 - qq * 0.15), RUNE, STEEL);
                SkillFx.play(sp.level(), "entity.warden.heartbeat", sp.position(), 0.8 + qq * 0.1, 1.0);
            });
        }
        // 도끼가 머리 위로 솟아 단숨에 3배로 (붉은 룬이 타오름) → 손으로 거둬짐
        double scale = AXE * (1 + JobTraits18.trait(j, "size", 0.2) * (j.trait() == null ? 10 : j.trait().max()));
        Vec3 f = Kit.facingOf(sp);
        Vfx.Fx fx = Vfx.at(level, c, 30, PhantomFx.hide1p(sp));
        Quaternionf upright = JobAxe3d.pose(V.UP, f);
        Vfx.Prop p = JobTraits18.axe(fx, V.up(RuneKit.handOf(sp).hand(), 0.3), JobTraits18.GRIP, upright, AXE * 0.6);
        fx.on(1, () -> p.to(V.up(sp.position(), 2.2), upright, scale, 5));
        fx.on(8, () -> p.to(V.up(sp.position(), 2.4), JobAxe3d.turn(upright, V.UP, 30), scale * 1.04, 6));
        fx.on(18, () -> p.to(V.up(RuneKit.handOf(sp).hand(), 0.3), JobAxe3d.turn(upright, V.UP, 60), AXE, 5));
        fx.on(23, p::remove);
        // 1인칭 (머리 위는 화면 밖): 눈앞 오른쪽에서 앞으로 50° 기운 채 솟아 자람 — 도끼머리가 화면 위쪽에 보임 → 손으로 거둬짐
        Vfx.Fx fx1 = Vfx.at(level, c, 30, PhantomFx.only1p(sp));
        Vec3 tilt = V.unit(V.add(V.scale(V.UP, 0.64), f, 0.77));
        Quaternionf lean = JobAxe3d.pose(tilt, V.add(V.scale(V.UP, 0.77), f, -0.64));
        java.util.function.Supplier<Vec3> g1 = grip1p(sp, f, 1.8, 0.7, 0.75);
        Vfx.Prop p1 = JobTraits18.axe(fx1, g1.get(), JobTraits18.GRIP, lean, AXE * 0.6);
        fx1.on(1, () -> p1.to(g1.get(), lean, scale * 0.8, 5));
        fx1.on(8, () -> p1.to(g1.get(), lean, scale * 0.84, 6));
        fx1.on(18, () -> p1.to(V.up(RuneKit.handOf(sp).hand(), 0.3), lean, AXE * 0.6, 5));
        fx1.on(23, p1::remove);
        RuneKit.later(5, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 top = V.up(sp.position(), 2.2 + JobTraits18.REACH * scale);
            JobFx.burst(sp.level(), top, 1.4, j, 0.4, Opt.empty());
            PhantomFx.embers(sp.level(), PhantomFx.lib(j), top, 12, 1.6, 0.26, 14);
        });
        JobFx.aura(sp, j, 3.4, 1.0, 1.0);
        JobFx.ring(level, V.up(c, 0.06), 2.4, j, false, 0.5, Opt.empty());
        SkillFx.play(level, "entity.ravager.roar", c, 0.8, 1.0);
        SkillFx.play(level, "random.anvil_use", c, 0.5, 0.6);
        return true;
    }

    // ------------------------------------------------------------ 헤븐 클리버

    /** 헤븐 클리버의 도끼 크기 (거대화 0 = 길이 약 13칸 · 10 = 약 26칸) */
    private static final double SKY_AXE = 4.5;

    /**
     * 헤븐 클리버: 하늘이 어두워지고 (rpg:ult_ash) 도끼를 하늘로 치켜들면 붉은 룬이 타오르며 도끼가 구름에 닿도록 자람 (windup 틱 — 떨리며 버팀) → 앞으로 내려찍음:
     * 앞 len 칸 · 폭 width 칸 띠 (slam · 큰 숫자 — 거대화만큼 길고 넓음) → splitAt 틱에 찍힌 자리를 따라 땅이 쪼개지며 3D 바위가 솟음 (split · 띄움 lift)
     */
    static boolean ult(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        int windup = Math.max(10, (int) k.num("windup", 30));
        int splitAt = Math.max(windup + 10, (int) k.num("splitAt", 44));
        String life = RuneKit.lifeToken(sp);
        ServerLevel level0 = sp.level();
        Vec3 c0 = sp.position();
        Vec3 f0 = Kit.facingOf(sp);
        double area = JobTraits18.area(sp);
        double big = JobTraits18.axeScale(sp);
        double scale = SKY_AXE * (1 + (big - 1) * 0.5);
        double len = k.num("len", 14) * area;
        double width = k.num("width", 4.0) * area;
        RpgCombat.setSteadfast(sp, splitAt + 6);
        Ult.sky(level0, c0, "rpg:ult_ash", splitAt + 40);
        Ult.flash(level0, c0, RUNE, Opt.of("radius", 8.0, "time", new double[] {0.03, 0.05, 0.3}), sp);
        SkillFx.play(level0, "entity.ravager.roar", c0, 0.6, 1.0);
        SkillFx.play(level0, "mob.wither.spawn", c0, 1.4, 0.4);
        JobFx.charge(sp, j, new Vec3(0.0, 2.6, 0.0), windup - 4, 1.0);
        // 하늘로 치켜든 도끼: 손잡이 (머리 위) 를 축으로 똑바로 서서 자라고 (0 → windup − 6) 떨리며 버팀 → 머리 뒤로 젖혔다 (−25°) 앞으로 내려찍음 (마지막 4틱)
        Vec3 r0 = V.rightOf(f0);
        java.util.function.Supplier<Vec3> grip = () -> V.add(V.up(sp.position(), 2.0), r0, 0.2);
        int grow = Math.max(4, windup - 6);
        int n = windup + (splitAt - windup) + 8;
        // 2026-11-28 CI 46149108920 1인칭 영상: 머리 위 손잡이의 도끼는 1인칭에서 통째로 안 보였음 (눈을 품은 상자 — 거둬짐) → 주인의 1인칭에는 손잡이를 눈앞 3칸 ·
        // 오른쪽으로 (솟는 자루가 앞에 서고 내려찍을 때 도끼머리가 하늘에서 화면 안으로 떨어짐), 둘레 사람 · 3인칭은 그대로
        java.util.function.Supplier<Vec3> grip1 = grip1p(sp, f0, 3.2, 0.3, 0.9);
        for (int v = 0; v < 2; v++) {
            boolean fp = v == 1;
            java.util.function.Supplier<Vec3> gr = fp ? grip1 : grip;
            Vfx.Fx fx = Vfx.at(level0, gr.get(), n + 10, fp ? PhantomFx.only1p(sp) : PhantomFx.hide1p(sp));
            Vfx.Prop p = JobTraits18.axe(fx, gr.get(), JobTraits18.GRIP, chopPose(f0, 0), AXE);
            for (int i = 1; i <= grow; i++) {
                double t = i / (double) grow;
                double s = AXE + (scale - AXE) * t * (2 - t);
                double wob = Math.sin(i * 1.7) * 2.0 * t;
                fx.on(i, () -> p.to(gr.get(), chopPose(f0, wob), s, 1));
            }
            for (int i = grow + 1; i <= windup - 4; i++) {
                double wob = Math.sin(i * 2.3) * 3.0;
                fx.on(i, () -> p.to(gr.get(), chopPose(f0, (fp ? 4 : -8) + wob), scale, 1));
            }
            for (int i = windup - 3; i <= windup; i++) {
                double t = (i - (windup - 4)) / 4.0;
                double a0 = fp ? -6 : -25;
                double a = a0 + (100 - a0) * t * t;
                fx.on(i, () -> p.to(gr.get(), chopPose(f0, a), scale, 1));
            }
            fx.on(splitAt + 2, () -> p.size(scale * 0.05, 8));
            fx.on(splitAt + 10, p::remove);
        }
        // 자라는 동안: 도끼 둘레로 붉은 불씨가 감겨 오름 · 도끼 끝 (하늘) 에 붉은 빛 · 발밑 룬 고리
        for (int q = 2; q < windup - 4; q += 3) {
            int qq = q;
            RuneKit.later(q, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel lv = sp.level();
                double s = Math.min(scale, AXE + (scale - AXE) * Math.min(1, qq / (double) grow));
                Vec3 top = V.add(grip.get(), V.UP, JobTraits18.REACH * s);
                PhantomFx.embers(lv, PhantomFx.lib(j), top, 5, 1.4, 0.3, 14);
                PhantomFx.embers(lv, PhantomFx.lib(j), V.add(grip.get(), V.UP, JobTraits18.REACH * s * 0.45), 3, 1.0, 0.24, 12);
                if (qq % 6 == 2) JobFx15.halo(lv, V.up(sp.position(), 0.08), 2.4 + qq * 0.08, 0.4, Opt.of("alpha", 0.8), RUNE, STEEL);
            });
        }
        RuneKit.later(grow, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 top = V.add(grip.get(), V.UP, JobTraits18.REACH * scale);
            JobFx.burst(sp.level(), top, 2.2, j, 0.45, Opt.empty());
            SkillFx.play(sp.level(), "random.anvil_use", sp.position(), 0.4, 0.9);
        });
        // 내려찍음
        RuneKit.later(windup, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 g = EarthFx.ground(lv, sp.position());
            Vec3 head = V.add(g, f0, Math.min(len, JobTraits18.REACH * scale * 0.95));
            JobFx.slash(sp, j, 2.6, 0.1, 3.4, 95.0, 0.26);
            for (double s = 2.0; s <= len; s += 3.0) impact(sp, j, EarthFx.ground(lv, V.add(g, f0, s)), Math.min(3.2, width * 0.6), big + 0.6);
            Ult.flash(lv, head, RUNE, Opt.empty(), sp);
            SkillFx.shock(lv, V.up(head, 0.1), RUNE, width * 1.5, 0.5);
            JobFx15.halo(lv, V.up(head, 0.08), width * 1.2, 0.5, Opt.of("alpha", 1.0), RUNE, STEEL);
            SkillFx.play(lv, "entity.generic.explode", head, 0.6, 1.0);
            SkillFx.play(lv, "item.mace.smash_ground_heavy", head, 0.6, 1.0);
            for (LivingEntity e : strip(sp, g, f0, len, width)) {
                JobKit.strike(sp, e, j, P, k.num("slam", 30), false, true, life, 0, d -> JobImpact.hit(sp, e, j, 2.2));
            }
        });
        // 쪼개짐: 찍힌 자리를 따라 땅이 갈라지며 (가까운 쪽부터) 3D 바위 · 돌창이 솟음
        RuneKit.later(splitAt - 6, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 g = EarthFx.ground(lv, sp.position());
            EarthFx.rift(lv, V.add(g, f0, 0.8), f0, len, RUNE, 1.6 + 0.2 * big, 60);
            SkillFx.play(lv, "block.deepslate.break", g, 0.5, 1.0);
        });
        RuneKit.later(splitAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 g = EarthFx.ground(lv, sp.position());
            // 2026-11-28 CI 46149108920 영상: 돌창 · 바위가 먼 영상 카메라에서 작은 돌로만 보였음 → 갈라진 줄 양옆으로 큰 돌창 (가까운 쪽부터 차례로) · 큰 바위
            int q = 0;
            for (double s = 2.9; s <= len; s += 1.4, q++) { // 2.9칸부터 (CI 46152183509 1인칭: 1.5칸의 돌창이 화면 옆을 크게 덮었음)
                double side = (q % 2 == 0 ? 1 : -1) * width * (0.22 + 0.08 * (q % 3));
                Vec3 at = EarthFx.ground(lv, V.add(V.add(g, f0, s), V.rightOf(f0), side));
                double size = (1.0 + 0.18 * big) * (0.8 + 0.4 * Math.sin(s * 1.3) * Math.sin(s * 1.3));
                RuneKit.later((int) (s / 3.0), () -> EarthFx.spike3d(lv, at, size, 0.12, 0.9, RUNE));
            }
            EarthFx.boulders(lv, V.add(g, f0, len * 0.5), f0, 10 + (int) (2 * big), 0.5, len * 0.5, 0.8, 1.4, 1.8, RUNE);
            for (double s = 3.0; s <= len; s += 4.0) PhantomFx.embers(lv, PhantomFx.lib(j), V.up(EarthFx.ground(lv, V.add(g, f0, s)), 0.6), 8, 1.8, 0.3, 14);
            Ult.flash(lv, V.add(g, f0, len * 0.5), RUNE, Opt.empty(), sp);
            SkillFx.play(lv, "entity.generic.explode", V.add(g, f0, len * 0.5), 0.5, 1.0);
            SkillFx.play(lv, "block.basalt.break", g, 0.5, 1.0);
            for (LivingEntity e : strip(sp, g, f0, len, width)) {
                JobKit.strike(sp, e, j, P, k.num("split", 22), false, true, life, 0, d -> {
                    JobImpact.hit(sp, e, j, 2.0);
                    if (JobKit.pushable(e)) Kit.launch(e, 0, k.num("lift", 0.9), 0);
                });
            }
        });
        return true;
    }
}
