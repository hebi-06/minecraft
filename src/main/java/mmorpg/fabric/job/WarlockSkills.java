package mmorpg.fabric.job;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import mmorpg.core.Jobs;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneProps;
import mmorpg.fabric.rune.RuneSwords;
import mmorpg.fabric.rune.Ult;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-23 워록 리메이크 (사용자 "진짜 하이리턴 하이 리스크로 할거고 본인 체력만 갈가 먹어" · "컨셉은 뱀파이어인데 피를 무기로 만들면서 싸우는 애임", jobs.json advance
 * warlock — 특성 「피의 갈망」 JobTraits14): 제 피를 깎아 무기를 빚는 원거리 마법 딜러 — 생귄 레인 (등 뒤에 맺힌 피의 창 40발이 한 적에게 유도) · 크림슨 크로스 (양옆 피의
 * 검 둘이 X 자로 교차) · 블러드 윙 (등 뒤 박쥐 날개 — 가하는 피해) · 블러드 체인 (바닥에서 솟는 피의 사슬 — 흡혈) · 피의 창세록 (머리에 씌워지는 피의 왕관 — 흡혈 · 모든
 * 스킬 강화). 체력 소모는 JobTraits14.payBlood (지금 체력의 몫 — 최대 체력 20% 아래로는 깎지 않음) · 창세록 동안 × costUp. 3D 물체: 피의 창 · 검 · 날개
 * (tools/vfx_blocky.py) · 피의 왕관 (조각 물체 — tools/vfx_shapes.py). 화면은 흔들지 않음. 피해 = 위력 P × 배율 (마법).
 */
final class WarlockSkills {
    private WarlockSkills() {}

    static final double[] BLOOD = JobTraits14.BLOOD;
    static final double[] BLOOD_CORE = JobTraits14.BLOOD_CORE;
    static final double[] WGOLD = JobTraits14.WGOLD;
    static final double[] WGOLD_CORE = JobTraits14.WGOLD_CORE;
    /** 3D 피의 무기 물들임 (결정 · 속빛 핏줄) */
    static final double[] CRYS = {0.85, 0.06, 0.16};
    static final double[] CRYS_CORE = {1.0, 0.5, 0.48};

    /** 피의 창 (blood_spear — 촉 +Y, 촉 끝 y 30.4 · 물미 끝 y −15.6 · 가운데 (8, 7.4, 8)) */
    static final String SPEAR = "rpg:vfx/blood_spear";
    static final double SPEAR_LEN = 46.0;
    static final double[] SPEAR_MID = {8, 7.4, 8};
    /** 피의 마법진 웅덩이 (blood_circle — 앞면 +Z · 지름 32px · 가운데 (8, 8, 8)) · 물들임 (밝은 핏빛 — 바탕은 그림이 짙게) */
    static final String CIRCLE = "rpg:vfx/blood_circle";
    static final double CIRCLE_D = 32.0;
    static final double[] CIRCLE_TINT = {1.0, 0.18, 0.24};
    /** 피의 검 (blood_sword — 룬 전용 검과 같은 쥔 곳 · 길이: RuneProps.SWORD_*) */
    static final String SWORD = "rpg:vfx/blood_sword";
    /** 피의 날개 (blood_wing — 오른쪽 날개: 뿌리 (8, 4, −14) · 바깥 +Z · 위 +Y · 펼친 너비 약 42px) */
    static final String WING = "rpg:vfx/blood_wing";
    static final double[] WING_ROOT = {8, 4, -14};
    static final double WING_SPAN = 42.0;
    /** 피의 왕관 (조각 물체 blood_crown — 쥔 곳 = 바닥 가운데 · 위 +Y · 앞 +Z · 지름 약 14px) */
    static final String CROWN = "blood_crown";
    static final double CROWN_D = 14.0;
    /** 피의 사슬 고리 (blood_link — chain_link 와 같은 꼴 · 크기, 결정 · 빛) */
    static final String LINK_MODEL = "rpg:vfx/blood_link";
    static final double LINK = 0.8;

    private static final Map<UUID, Wings> WINGS = new HashMap<>();
    private static final Map<UUID, Crown> CROWNS = new HashMap<>();
    private static final Map<UUID, Rain> RAINS = new HashMap<>();

    static void register() {
        JobSystem.register("warlock_rain", WarlockSkills::rain);
        JobSystem.register("warlock_cross", WarlockSkills::cross);
        JobSystem.register("warlock_wings", WarlockSkills::wings);
        JobSystem.register("warlock_chain", WarlockSkills::chain);
        JobSystem.register("warlock_ult", WarlockSkills::ult);
    }

    /** 홀 끝 (손 앞) */
    static Vec3 tip(ServerPlayer sp) {
        RuneKit.Hand h = RuneKit.handOf(sp);
        return V.up(V.add(h.hand(), h.f(), 0.45), 0.25);
    }

    /** 땅 (턱 하나) */
    static Vec3 ground(ServerLevel level, Vec3 p) {
        return ThunderlordSkills.ground(level, p);
    }

    /** 가슴 */
    static Vec3 chest(ServerPlayer sp) {
        return V.up(sp.position(), sp.getBbHeight() * 0.62);
    }

    /** 머리 위 (왕관 바닥 — 눈 + 0.2칸: 웅크리면 같이 내려감) */
    static Vec3 head(ServerPlayer sp) {
        return V.up(sp.getEyePosition(), 0.2);
    }

    /** 살아 있고 같은 삶인지 */
    private static boolean live(ServerPlayer sp, String life) {
        return RuneKit.sameLife(sp, life) && !sp.isRemoved() && !sp.isDeadOrDying();
    }

    /**
     * 피를 빨아들임: 나에게 raw (준 피해 × drain) 흡혈 — 2026-12-26 직업 흡혈 한 길 (JobLeech — 1초에 최대 체력 3% 까지 · 모든 직업 흡혈 합, 파티 회복 기여로 세지
     * 않음) · 적의 몸에서 가슴으로 핏방울
     */
    private static void drink(ServerPlayer sp, LivingEntity e, double raw) {
        if (!(raw > 0) || sp.isDeadOrDying()) return;
        int prev = Tasks.actor(-1);
        try {
            JobLeech.heal(sp, raw, JobLeech.cap(), "warlock_chain", true);
        } finally {
            Tasks.actor(prev);
        }
        if (e != null && e.level() instanceof ServerLevel el && RuneKit.fxQuota("warlockDrink", 8)) {
            Vec3 b = Kit.bodyPoint(e);
            for (int q = 0; q < 2; q++) JobFx.soulFly(el, V.add(b, new Vec3((Kit.rand() - 0.5) * 0.5, (Kit.rand() - 0.5) * 0.5, (Kit.rand() - 0.5) * 0.5)), chest(sp),
                    10 + q * 1.5, 0.2, BLOOD, BLOOD_CORE, Opt.empty());
        }
    }

    // ------------------------------------------------------------ 생귄 레인

    /** 생귄 레인 한 번 (다시 쓰거나 직업을 바꾸면 멈춤) */
    private static final class Rain {
        boolean stop;
    }

    /**
     * 생귄 레인 (사용자 "여러 개의 피의 창을 만들어 무수히 발사한다 (지속기 및 연타기 연타 40연타 피의 창은 유도로 단일 대상에게 날라감, 지속시간 10초)" · 카드 "움직이며
     * 자동 발사" · "아처 2차 각성 처럼 마법진 처럼 생긴 피웅덩이에서 창이 나갔으면 좋겠음"): 어깨 뒤 아치에 피의 마법진 웅덩이 여섯이 과녁 쪽을 보고 열려 몸을 따라옴 →
     * every 틱마다 pair 발씩 (창세록 ultPair) 마법진 가운데서 피의 창이 촉부터 나와 (EMERGE 틱) 겨눈 적 하나에게 휘어 날아가 first 틱부터 꽂힘 (spear × 발 수 — 한 번에
     * 들어가고 숫자는 발마다) · 그 적이 쓰러지면 가까운 적에게. 체력 소모 없음 — 피의 창세록 동안은 지금 체력 ultCost (10%) · 60발. 쓰는 동안 움직이며 다른 스킬도 씀
     */
    static boolean rain(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level0 = sp.level();
        String life = RuneKit.lifeToken(sp);
        boolean rev = JobTraits14.revelOn(sp);
        if (rev) JobTraits14.payBlood(sp, j, k.num("ultCost", 0.1));
        int pair = Math.max(1, (int) k.num("pair", 2));
        int per = rev ? Math.max(pair, (int) k.num("ultPair", 3)) : pair;
        int volleys = Math.max(1, (int) k.num("spears", 40) / pair);
        int first = Math.max(3, (int) k.num("first", 10));
        int every = Math.max(10, (int) k.num("every", 10));
        int flight = Math.max(2, Math.min(first - 1, (int) k.num("flight", 7)));
        double range = JobUpgrades.num(sp, k, "range", 16);
        double spear = k.num("spear", 0.5);
        Rain run = new Rain();
        Rain old = RAINS.put(sp.getUUID(), run);
        if (old != null) old.stop = true;
        int last = first + (volleys - 1) * every;
        LivingEntity[] cur = {Kit.pickTarget(sp, range, 14)};
        Gates gates = new Gates(sp, life, run, last + 2, rev, cur, range);
        LivingEntity[] aimed = new LivingEntity[volleys];
        SkillFx.play(level0, "entity.warden.heartbeat", sp.position(), 1.3, 0.8);
        SkillFx.play(level0, "block.bubble_column.upwards_inside", sp.position(), 1.4, 0.6);
        SkillFx.play(level0, "item.trident.return", sp.position(), 0.7, 0.8);
        JobFx.burst(level0, V.add(chest(sp), Kit.facingOf(sp), -0.5), 0.8, BLOOD, BLOOD_CORE, 0.3, Opt.of("vel", RuneKit.bodyVel(sp)));
        int emerge = Math.max(0, Math.min(EMERGE, first - flight));
        for (int i = 0; i < volleys; i++) {
            int ii = i;
            int launch = first - flight + i * every;
            RuneKit.later(launch - emerge, () -> {
                if (run.stop || !live(sp, life)) return;
                LivingEntity e = retarget(sp, cur, range);
                aimed[ii] = e;
                for (int s = 0; s < per; s++) flySpear(sp, life, gates, gates.pick(ii * per + s), e, emerge, flight, s);
                if (ii % 3 == 0) SkillFx.play(sp.level(), "entity.player.hurt_sweet_berry_bush", sp.position(), 1.3, 0.35);
            });
            RuneKit.later(launch + flight, () -> {
                if (run.stop || !live(sp, life)) return;
                LivingEntity e = aimed[ii];
                if (e == null || !e.isAlive() || e.isRemoved()) return;
                JobKit.strikeSplit(sp, e, j, P, spear * per, per, per >= 3 ? 2 : 3, true, false, life, 0, d -> {
                    if (!(e.level() instanceof ServerLevel el)) return;
                    Vec3 b = Kit.bodyPoint(e);
                    JobFx.burst(el, b, 0.55 + Kit.bodyPad(e) * 0.3, BLOOD, BLOOD_CORE, 0.22, Opt.of("vel", RuneKit.entVel(e)));
                    SkillFx.sparks(el, b, BLOOD_CORE, 5 + per, 3.5);
                    SkillFx.play(el, "item.trident.hit", b, 1.0 + Kit.rand() * 0.3, 0.55);
                    if (ii % 4 == 3) JobFx14.heart(el, RuneKit.overHead(e, 0.5), 0.35 + Kit.bodyPad(e) * 0.15, 6, 2, 0.3, false, Opt.of("vel", RuneKit.entVel(e)),
                            BLOOD, BLOOD_CORE);
                });
            });
        }
        RuneKit.later(last + 4, () -> {
            if (RAINS.get(sp.getUUID()) == run) RAINS.remove(sp.getUUID());
        });
        return true;
    }

    /** 생귄 레인의 과녁: 맞히던 적이 살아 있고 가까우면 그대로 → 겨눈 적 → 가장 가까운 적 (없으면 null) */
    private static LivingEntity retarget(ServerPlayer sp, LivingEntity[] cur, double range) {
        LivingEntity e = cur[0];
        if (e != null && e.isAlive() && !e.isRemoved() && e.level() == sp.level() && e.distanceTo(sp) <= range + 4 && Kit.canHit(sp, e)) return e;
        LivingEntity n = Kit.pickTarget(sp, range, 30);
        if (n == null) {
            double best = Double.MAX_VALUE;
            for (LivingEntity x : Kit.around(sp, sp.position(), range, 6)) {
                if (!x.isAlive() || x.isRemoved()) continue;
                double d = x.distanceToSqr(sp);
                if (d < best) {
                    best = d;
                    n = x;
                }
            }
        }
        cur[0] = n;
        return n;
    }

    /** 피의 창이 마법진에서 촉부터 나오는 틱 */
    static final int EMERGE = 3;

    /**
     * 피의 창 하나: 마법진 gi 가운데 뒤에서 촉부터 나와 (emerge 틱 — 커지며 반쯤 나옴 · 마법진을 따라옴) → 그 마법진이 부풀며 쏨 → 위로 조금 휘어 flight 틱에 적 e 의 몸에
     * 꽂힘 (틱마다 다시 잼 — 유도 · 촉이 나아가는 쪽) → 작아지며 사라짐. 적이 없으면 보는 쪽 12칸으로 날아가 흩어짐. s = 같이 쏜 창의 차례 (첫 창만 소리)
     */
    private static void flySpear(ServerPlayer sp, String life, Gates gates, int gi, LivingEntity e, int emerge, int flight, int s) {
        ServerLevel level = sp.level();
        Vec3 c0 = gates.slot(gi);
        Vfx.Fx fx = RuneProps.fx(level, c0, emerge + flight + 8);
        double len = 1.7;
        double sc = RuneProps.scaleFor(len, SPEAR_LEN);
        Vec3 miss = V.up(gates.goal(), -0.8); // 과녁이 없으면 겨눈 곳 땅에 꽂힘
        java.util.function.Supplier<Vec3> goal = () -> e != null && e.isAlive() && !e.isRemoved() ? Kit.bodyPoint(e) : miss;
        Vec3 u0 = V.unit(V.sub(goal.get(), c0));
        Vfx.Prop p = RuneProps.prop(fx, SPEAR, V.add(c0, u0, -len * 0.45), SPEAR_MID, RuneProps.along(u0, sideOf(u0)), sc * 0.15, CRYS, CRYS_CORE);
        Vec3[] from = {c0};
        Vec3[] ctrl = {c0};
        Vec3[] prev = {c0};
        java.util.function.IntConsumer shoot = t -> {
            Vec3 c = gates.slot(gi);
            Vec3 u = V.unit(V.sub(goal.get(), c));
            from[0] = c;
            prev[0] = c;
            ctrl[0] = V.add(c, u, 1.8);
            gates.fire(gi);
            JobFx.burst(level, V.add(c, u, 0.15), 0.45, BLOOD, BLOOD_CORE, 0.18, Opt.empty());
            if (s == 0) SkillFx.play(level, "item.trident.throw", c, 1.15 + Kit.rand() * 0.25, 0.5);
        };
        if (emerge <= 0) shoot.accept(0);
        fx.each(1, emerge + flight, 1, t -> {
            if (!RuneKit.sameLife(sp, life)) {
                fx.end();
                return;
            }
            Vec3 g = goal.get();
            if (t <= emerge) {
                // 촉부터 나옴: 마법진 (머리 위 하늘 — 몸을 따라옴) 가운데 뒤에서 과녁 쪽 (앞 아래) 으로 미끄러지며 커짐 — 끝에 창의 가운데가 마법진 자리 (반쯤 나옴)
                Vec3 c = gates.slot(gi);
                Vec3 u = V.unit(V.sub(g, c));
                double k = RuneSwords.ease(t / (double) emerge, "out");
                p.to(V.add(c, u, -len * 0.45 * (1 - k)), RuneProps.along(u, sideOf(u)), sc * (0.15 + 0.85 * k), 1);
                if (t == emerge) shoot.accept(t);
                return;
            }
            int tf = t - emerge;
            double uu = Math.pow(tf / (double) flight, 1.15);
            Vec3 dirEnd = V.unit(V.sub(g, ctrl[0]));
            Vec3 end = V.add(g, dirEnd, -len * 0.3); // 촉이 몸에 조금 박힘
            Vec3 at = bez(from[0], ctrl[0], end, uu);
            Vec3 d = V.sub(at, prev[0]);
            Vec3 dir = V.len(d) < 1e-4 ? dirEnd : V.unit(d);
            p.to(at, RuneProps.along(dir, sideOf(dir)), sc, 1);
            if (tf % 2 == 1 && RuneKit.fxQuota("warlockRainTrail", 10)) JobFx.line(level, prev[0], at, BLOOD, BLOOD_CORE, 0.12, Opt.of("alpha", 0.55));
            prev[0] = at;
        });
        fx.on(emerge + flight + 1, () -> p.to(p.pos(), null, sc * 0.2, 3));
        fx.on(emerge + flight + 4, p::remove);
        if (e == null) fx.on(emerge + flight, () -> JobFx.burst(level, miss, 0.5, BLOOD, BLOOD_CORE, 0.25, Opt.empty()));
    }

    /** 2차 베지에 */
    private static Vec3 bez(Vec3 a, Vec3 c, Vec3 b, double u) {
        return V.lerp(V.lerp(a, c, u), V.lerp(c, b, u), u);
    }

    /** 긴 물체의 옆 (위를 피함) */
    private static Vec3 sideOf(Vec3 dir) {
        Vec3 sx = V.cross(dir, V.UP);
        return V.len(sx) < 1e-3 ? new Vec3(1, 0, 0) : V.unit(sx);
    }

    /**
     * 생귄 레인의 피의 마법진 여섯 — 2026-12-23 3판 (사용자 "저런식 말고 위에서 진짜 아처 2차 각성 처럼 위에 마법진이 생기고 거기서 피의 창이 내려꽃아지는거임 길마매쉬
     * 게이트오브바빌론 처럼" + 그림 "이런식으로" — 사람 머리 위 하늘에 넓게 한 줄, 크기 · 기울기 제각각): 쓴 사람 머리 위 (발에서 3.4 ~ 4.3칸 · 조금 뒤) 에 양옆 3칸까지
     * 늘어선 줄 ({@link #slot} — 높이 · 앞뒤 · 크기 · 기울기를 마법진마다 조금씩 다르게 정해 둠), 과녁 (없으면 겨눈 곳) 쪽 아래를 보고 4틱에 작게서 열림 · 천천히 돎 ·
     * 몸을 따라옴 (보는 쪽이 바뀌면 미끄러지듯 돌아감) · 창을 쏠 때 그 마법진이 부풂 → 끝나면 오므라들며 핏방울로 흩어짐. 창세록 동안 조금 크게.
     * (1판: 어깨 뒤 아치 · 2판: 과녁 위 하늘 — 사용자 그림은 내 머리 위)
     */
    private static final class Gates {
        static final int N = 6;
        final ServerPlayer sp;
        final String life;
        final Rain run;
        final Vfx.Fx fx;
        final Vfx.Prop[] p = new Vfx.Prop[N];
        final int[] fired = new int[N];
        final double cs;
        final int end;
        final LivingEntity[] cur;
        final double range;
        /** 마법진마다 정해 둔 높이 (발에서) · 앞뒤 (뒤 −) · 크기 배율 · 기울기 (보는 쪽을 옆 · 위로 조금 틂) */
        final double[] hi = new double[N];
        final double[] back = new double[N];
        final double[] size = new double[N];
        final double[] tiltX = new double[N];
        final double[] tiltY = new double[N];
        /** 줄이 서는 앞 (수평 — 보는 쪽을 미끄러지듯 따라감) */
        Vec3 fw;
        boolean done;

        /** 양옆 너비 (가운데에서 끝까지) */
        static final double SPREAD = 3.0;

        Gates(ServerPlayer sp, String life, Rain run, int end, boolean rev, LivingEntity[] cur, double range) {
            this.sp = sp;
            this.life = life;
            this.run = run;
            this.end = end;
            this.cur = cur;
            this.range = range;
            this.cs = RuneProps.scaleFor(rev ? 1.75 : 1.5, CIRCLE_D);
            this.fw = Kit.facingOf(sp);
            for (int i = 0; i < N; i++) {
                double u = i / (double) (N - 1) * 2 - 1;
                hi[i] = 3.6 + 0.45 * (1 - u * u) + (Kit.rand() - 0.5) * 0.5;
                back[i] = -0.5 + (Kit.rand() - 0.5) * 0.9;
                size[i] = 0.8 + 0.45 * Kit.rand();
                tiltX[i] = (Kit.rand() - 0.5) * 0.7;
                tiltY[i] = (Kit.rand() - 0.5) * 0.5;
            }
            this.fx = RuneProps.fx(sp.level(), sp.position(), end + 12);
            for (int i = 0; i < N; i++) {
                fired[i] = -100;
                p[i] = RuneProps.prop(fx, CIRCLE, slot(i), RuneProps.MID, rot(i, 0), cs * size[i] * 0.05, CIRCLE_TINT);
            }
            fx.each(1, end, 1, this::step);
            ServerLevel lv = sp.level();
            Vec3 top = V.up(sp.position(), 4.0);
            SkillFx.play(lv, "block.respawn_anchor.charge", top, 1.0, 0.7);
            SkillFx.play(lv, "block.portal.trigger", top, 0.5, 1.6);
        }

        /** 마법진 i 의 곳: 머리 위 하늘 (높이 hi · 앞뒤 back) 에 양옆으로 늘어선 줄 (−SPREAD ~ +SPREAD) */
        Vec3 slot(int i) {
            double u = i / (double) (N - 1) * 2 - 1;
            Vec3 rt = V.rightOf(fw);
            return V.add(V.add(V.up(sp.position(), hi[i]), fw, back[i]), rt, u * SPREAD);
        }

        /** 겨눌 곳: 과녁 몸 가운데 (없으면 겨눈 곳 — 앞 10칸까지 · 땅 1칸 위) */
        Vec3 goal() {
            LivingEntity e = cur[0];
            if (e != null && e.isAlive() && !e.isRemoved() && e.level() == sp.level()) return Kit.bodyPoint(e);
            Vec3 a = Kit.aimPoint(sp, Math.min(range, 10));
            return new Vec3(a.x, RuneKit.groundAt(sp.level(), a, a.y) + 1.0, a.z);
        }

        /** 마법진 i 가 보는 쪽: 겨눌 곳 (마법진마다 옆 · 위로 조금 틀어 제각각 기울어 보이게) */
        Vec3 aim(int i) {
            Vec3 d = V.sub(goal(), slot(i));
            d = V.len(d) < 1e-3 ? fw : V.unit(d);
            Vec3 side = V.rightOf(V.len(V.flat(d)) < 1e-3 ? fw : V.unit(V.flat(d)));
            return V.unit(V.add(V.add(d, side, tiltX[i]), V.UP, tiltY[i]));
        }

        /** 마법진 i 의 회전: 앞면 (+Z) 이 aim · 그 둘레로 spin 도 돎 */
        Quaternionf rot(int i, double spin) {
            Vec3 d = aim(i);
            Vec3 u0 = V.sub(V.UP, V.scale(d, V.dot(V.UP, d)));
            u0 = V.len(u0) < 1e-3 ? V.rightOf(Kit.facingOf(sp)) : V.unit(u0);
            double a = Math.toRadians(spin);
            Vec3 up = V.add(V.scale(u0, Math.cos(a)), V.cross(d, u0), Math.sin(a));
            return RuneProps.facing(d, up);
        }

        /** 차례 n 의 창이 나올 마법진 (짝은 서로 떨어진 둘 — 5 씩 건넘) */
        int pick(int n) {
            return Math.floorMod(n * 5, N);
        }

        /** 마법진 i 가 창을 쏨 (3틱 부풂) */
        void fire(int i) {
            fired[i] = fx.age();
        }

        void step(int t) {
            if (done) return;
            if (run.stop || !live(sp, life)) {
                finish(t);
                return;
            }
            double g = RuneSwords.ease(Math.min(1, t / 4.0), "out");
            // 보는 쪽을 미끄러지듯 따라감 (한 틱에 25% — 돌아서면 줄이 하늘에서 천천히 돎)
            Vec3 nf = V.lerp(fw, Kit.facingOf(sp), 0.25);
            fw = V.len(nf) < 1e-3 ? Kit.facingOf(sp) : V.unit(nf);
            for (int i = 0; i < N; i++) {
                int since = t - fired[i];
                double puff = since >= 0 && since < 4 ? 1.22 - 0.055 * since : 1;
                p[i].to(slot(i), rot(i, t * 4.0 + i * 60), cs * size[i] * (0.05 + 0.95 * g) * puff, 1);
            }
            if (t >= end) finish(t);
        }

        void finish(int t) {
            if (done) return;
            done = true;
            ServerLevel lv = sp.level();
            for (int i = 0; i < N; i++) {
                Vec3 at = p[i].pos();
                p[i].to(at, null, cs * size[i] * 0.05, 5);
                if (i % 2 == 0) JobFx.burst(lv, at, 0.45, BLOOD, BLOOD_CORE, 0.22, Opt.empty());
            }
            fx.keep(8);
            fx.on(t + 6, () -> {
                for (Vfx.Prop x : p) x.remove();
            });
        }
    }

    // ------------------------------------------------------------ 크림슨 크로스

    /**
     * 크림슨 크로스 (사용자 "hp를 소모하여 피의 검을 만들어 전방을 휩쓴다 (좌우에 하나씩 피의 검을 만들어 교차하면서 한번씩 벰)"): 지금 체력 cost (창세록 × costUp) 를
     * 바쳐 양옆에 거대한 피의 검 둘을 빚음 → crossAt 틱 두 검이 앞에서 X 자로 교차해 벰 (앞 reach 칸 · arc 도 — slash × 2: 한 번에 들어가고 숫자 둘) · 앞으로 X 자
     * 검기. 피의 창세록 동안은 again 틱에 되돌아오며 한 번 더 교차 (4타)
     */
    static boolean cross(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level0 = sp.level();
        String life = RuneKit.lifeToken(sp);
        boolean rev = JobTraits14.revelOn(sp);
        JobTraits14.payBlood(sp, j, JobTraits14.costOf(sp, j, k.num("cost", 0.15)));
        int at = Math.max(4, (int) k.num("crossAt", 10));
        int again = Math.max(at + 10, (int) k.num("again", 20));
        double reach = JobUpgrades.num(sp, k, "reach", 6);
        double arc = k.num("arc", 140);
        double slash = k.num("slash", 4.0);
        bloodSwords(sp, life, at, rev ? again : -1);
        // 피가 양손 바깥으로 모여 검이 됨
        Vec3 f = Kit.facingOf(sp);
        Vec3 r = V.rightOf(f);
        for (int side = -1; side <= 1; side += 2) {
            Vec3 h = V.up(V.add(sp.position(), r, side * 0.8), 1.3);
            for (int q = 0; q < 4; q++) {
                Vec3 s = V.add(h, new Vec3((Kit.rand() - 0.5) * 2.4, (Kit.rand() - 0.3) * 1.8, (Kit.rand() - 0.5) * 2.4));
                JobFx.soulFly(level0, s, h, 9 + Kit.rand() * 3, 0.22, BLOOD, BLOOD_CORE, Opt.empty());
            }
        }
        SkillFx.play(level0, "entity.warden.heartbeat", sp.position(), 1.2, 0.8);
        SkillFx.play(level0, "item.trident.riptide_1", sp.position(), 1.4, 0.5);
        RuneKit.later(at, () -> crossHit(sp, j, P, life, reach, arc, slash, 0));
        if (rev) {
            JobKit.motionLater(sp, "warlock_cross:again", again - 4, life);
            RuneKit.later(again, () -> crossHit(sp, j, P, life, reach, arc, slash, 1));
        }
        return true;
    }

    /** X 자 교차 베기 한 번 (n = 0 처음 · 1 되돌아옴): 눈앞 베기 두 장 · 앞으로 날아가는 X 자 검기 · 앞 부채꼴 적에게 slash × 2 */
    private static void crossHit(ServerPlayer sp, Jobs.Job j, double P, String life, double reach, double arc, double slash, int n) {
        if (!live(sp, life)) return;
        ServerLevel lv = sp.level();
        Vec3 f = Kit.facingOf(sp);
        double tilt = n == 0 ? 38 : 34;
        JobFx.slash(sp, j, 1.6, 0.15, 2.1, tilt, 0.3);
        JobFx.slash(sp, j, 1.6, 0.15, 2.1, -tilt, 0.3);
        JobFx.slashWave(sp, j, tilt, 1.6, reach, 28);
        JobFx.slashWave(sp, j, -tilt, 1.6, reach, 28);
        SkillFx.play(lv, "entity.player.attack.sweep", sp.position(), 0.7, 1.0);
        SkillFx.play(lv, "item.trident.hit_ground", sp.position(), 0.8, 0.8);
        SkillFx.play(lv, "entity.player.hurt_sweet_berry_bush", sp.position(), 0.6, 0.6);
        double cosHalf = Math.cos(Math.toRadians(arc / 2));
        int[] cnt = {0};
        for (LivingEntity e : Kit.around(sp, sp.position(), reach + 0.5, 3)) {
            if (!e.isAlive() || e.isRemoved()) continue;
            Vec3 d = V.flat(V.sub(e.position(), sp.position()));
            if (V.len(d) > 0.8 && V.dot(V.unit(d), f) < cosHalf) continue;
            JobKit.strikeSplit(sp, e, j, P, slash * 2, 2, 3, true, false, life, 0, dd -> {
                JobImpact.hit(sp, e, j, 1.1);
                if (cnt[0]++ < 6 && e.level() instanceof ServerLevel el) {
                    Vec3 b = Kit.bodyPoint(e);
                    JobFx.burst(el, b, 0.8 + Kit.bodyPad(e) * 0.4, BLOOD, BLOOD_CORE, 0.28, Opt.of("vel", RuneKit.entVel(e)));
                    JobFx14.geyser(el, ground(el, e.position()), 1.5 + Kit.bodyPad(e), 0, 7, 0.5, Opt.of("vel", RuneKit.entVel(e)), BLOOD, BLOOD_CORE);
                    SkillFx.sparks(el, b, BLOOD_CORE, 10, 4.5);
                }
            });
        }
    }

    /**
     * 크림슨 크로스의 3D 피의 검 둘 (양옆 — 손잡이가 어깨 바깥 0.8칸 · 몸을 따라옴): 0 ~ 6 자라며 맺힘 (날이 바깥 위를 봄) → at − 2 뒤로 젖힘 → at 두 날이 앞에서 지나쳐
     * X 자로 교차 (왼 검은 왼쪽 위 → 오른쪽 아래 · 오른 검은 오른쪽 위 → 왼쪽 아래 면에서 휘두름) → 휘두른 끝에 머묾 → (again > 0 — 창세록) 되돌아오며 다시 교차 →
     * 부서져 흩어짐
     */
    private static void bloodSwords(ServerPlayer sp, String life, int at, int again) {
        ServerLevel level = sp.level();
        int last = again > 0 ? again : at;
        int end = last + 7;
        Vfx.Fx fx = RuneProps.fx(level, sp.position(), end + 12);
        double s = RuneProps.scaleFor(3.0, RuneProps.SWORD_LEN);
        Vfx.Prop[] sw = new Vfx.Prop[2];
        for (int i = 0; i < 2; i++) sw[i] = RuneProps.prop(fx, SWORD, pivot(sp, i), RuneProps.SWORD_HILT, swordRot(sp, i, 110), s * 0.08, CRYS, CRYS_CORE);
        boolean[] dead = {false};
        fx.each(1, end, 1, t -> {
            if (dead[0]) return;
            if (!live(sp, life)) {
                dead[0] = true;
                for (Vfx.Prop x : sw) x.remove();
                return;
            }
            double th = swordAngle(t, at, again);
            double g = RuneSwords.ease(Math.min(1, t / 6.0), "out");
            for (int i = 0; i < 2; i++) sw[i].to(pivot(sp, i), swordRot(sp, i, th + (t < at - 2 ? 4 * Math.sin(t * 0.5 + i) : 0)), s * (0.08 + 0.92 * g), 1);
        });
        fx.on(end, () -> {
            if (dead[0]) return;
            ServerLevel lv = sp.level();
            for (int i = 0; i < 2; i++) {
                Vec3 mid = V.add(pivot(sp, i), bladeDir(sp, i, swordAngle(end, at, again)), 1.5);
                JobFx.burst(lv, mid, 0.9, BLOOD, BLOOD_CORE, 0.3, Opt.empty());
                SkillFx.sparks(lv, mid, BLOOD_CORE, 12, 4.0);
                sw[i].to(mid, null, s * 0.1, 4);
            }
            SkillFx.play(lv, "block.glass.break", sp.position(), 0.6, 0.6);
        });
        fx.on(end + 5, () -> {
            for (Vfx.Prop x : sw) x.remove();
        });
    }

    /** 검이 휘두르는 면 안의 각 (도 — 90 = 제 바깥 · 0 = 앞 · − = 반대쪽 앞) — 틱 t */
    private static double swordAngle(int t, int at, int again) {
        if (t <= at - 3) return 110;
        if (t == at - 2) return 125;
        if (t == at - 1) return 62;
        if (t == at) return -22;
        if (t == at + 1) return -55;
        if (again <= 0 || t < again - 2) return -62;
        if (t == again - 2) return -72;
        if (t == again - 1) return -26;
        if (t == again) return 22;
        if (t == again + 1) return 58;
        return 66;
    }

    /** 검 i (0 왼 · 1 오른) 의 손잡이 (어깨 바깥 0.8칸 · 가슴 높이 조금 위) */
    private static Vec3 pivot(ServerPlayer sp, int i) {
        Vec3 f = Kit.facingOf(sp);
        return V.up(V.add(V.add(sp.position(), V.rightOf(f), i == 0 ? -0.8 : 0.8), f, 0.15), 1.3);
    }

    /** 검 i 가 휘두르는 면의 바깥 (0 왼: 왼쪽 위 · 1 오른: 오른쪽 위 — 25° 기움) */
    private static Vec3 lateral(ServerPlayer sp, int i) {
        Vec3 r = V.rightOf(Kit.facingOf(sp));
        double side = i == 0 ? -1 : 1;
        double tau = Math.toRadians(25);
        return V.unit(V.add(V.scale(r, side * Math.cos(tau)), V.UP, Math.sin(tau)));
    }

    /** 검 i 의 날 방향 (면 안의 각 th) */
    private static Vec3 bladeDir(ServerPlayer sp, int i, double th) {
        double a = Math.toRadians(th);
        return V.unit(V.add(V.scale(Kit.facingOf(sp), Math.cos(a)), lateral(sp, i), Math.sin(a)));
    }

    /** 검 i 의 회전 (날 = 모델 +Y · 넓은 면이 휘두르는 면 안 — 날이 앞장서 벰) */
    private static Quaternionf swordRot(ServerPlayer sp, int i, double th) {
        Vec3 d = bladeDir(sp, i, th);
        Vec3 n = V.cross(Kit.facingOf(sp), lateral(sp, i));
        if (V.len(n) < 1e-4) n = V.UP;
        return RuneProps.along(d, V.unit(n));
    }

    // ------------------------------------------------------------ 블러드 윙

    /**
     * 블러드 윙 (사용자 "현재 hp의 50%를 소모하여 피의 날개를 펼친다 (피의 날개는 피해 증가량이 굉장히 높음)" · "피의 날개를 필떄에는 등 뒤에 날개가 나오게"): 지금 체력
     * cost (창세록 × costUp) 를 바쳐 dur 틱 태세 — 가하는 피해 + amp (창세록 동안 ultAmp — JobTraits14.wingsMult). 등 뒤 날개 뿌리에서 접힌 3D 박쥐 날개가 솟아
     * 펼쳐지고 (8틱) 몸을 따라오며 천천히 날갯짓 · 끝나면 접히며 핏방울로 흩어짐
     */
    static boolean wings(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level0 = sp.level();
        String life = RuneKit.lifeToken(sp);
        JobTraits14.payBlood(sp, j, JobTraits14.costOf(sp, j, k.num("cost", 0.5)));
        int dur = (int) Math.round(JobUpgrades.num(sp, k, "dur", 240));
        JobTraits.startStance(sp, k, dur);
        Wings old = WINGS.remove(sp.getUUID());
        if (old != null) old.end();
        WINGS.put(sp.getUUID(), new Wings(sp, life, dur));
        Vec3 f = Kit.facingOf(sp);
        Vec3 back = V.add(V.up(sp.position(), 1.35), f, -0.35);
        JobFx.burst(level0, back, 1.3, BLOOD, BLOOD_CORE, 0.35, Opt.of("vel", RuneKit.bodyVel(sp)));
        SkillFx.sparks(level0, back, BLOOD_CORE, 18, 5.0);
        RuneKit.novaRing(level0, V.up(sp.position(), 0.1), 0.6, 3.2, BLOOD, BLOOD_CORE, Opt.of("life", 0.45));
        for (int q = 0; q < 10; q++) {
            double a = q * JobTraits14.TAU / 10;
            Vec3 from = V.up(V.add(sp.position(), new Vec3(Math.cos(a), 0, Math.sin(a)), 2.4), 0.2 + Kit.rand() * 1.4);
            JobFx.soulFly(level0, from, back, 8 + q * 0.4, 0.24, BLOOD, BLOOD_CORE, Opt.empty());
        }
        SkillFx.play(level0, "entity.ender_dragon.flap", sp.position(), 1.3, 0.9);
        SkillFx.play(level0, "entity.phantom.flap", sp.position(), 0.8, 1.0);
        SkillFx.play(level0, "entity.warden.heartbeat", sp.position(), 1.0, 1.0);
        double amp = JobTraits14.revelOn(sp) ? k.num("ultAmp", 1.0) : k.num("amp", 0.6);
        JobSystem.note(sp, "§4" + k.name() + " §7— " + Math.round(dur / 20.0) + "초 · 가하는 피해 +" + Math.round(amp * 100) + "%");
        return true;
    }

    /**
     * 등 뒤 3D 피의 날개 한 쌍 (LightWings 와 같은 셈 — ArrowFx.wingPose): 접힌 채 날개 뿌리 (어깨 뒤 1.36칸) 에서 솟아 open 틱에 펼쳐짐 → 틱마다 몸을 따라옴 (앞질러
     * 옮김) · 28틱마다 천천히 날갯짓 · 피의 창세록 동안 1.2배 → 끝나거나 죽으면 위로 접히며 작아져 핏방울로 흩어짐.
     * 2026-12-27 몸에 붙은 효과 (Vfx.worn — 사용자 "워록 날개 왕관이 3인칭으로 봤을때 안 보임 · 다른 사람은 보이는데 본인이 안 보임"): 눈이 날개 상자 안이라 눈 거름이 쓴
     * 사람에게서 날개를 늘 거뒀음 → 쓴 사람에게는 표시한 사본 (1인칭은 셰이더가 숨기고 3인칭은 보임 · 그 사람 화면의 몸에 태움). 몸 기준점 = 앞지른 점 (사본은 앞지르지 않음)
     */
    static final class Wings {
        final ServerPlayer sp;
        final String life;
        final Vfx.Fx fx;
        final Vfx.Prop[] w = new Vfx.Prop[2];
        final double ws;
        final int total;
        final int open = 8;
        Vec3 last;
        boolean done;

        Wings(ServerPlayer sp, String life, int total) {
            this.sp = sp;
            this.life = life;
            this.total = total;
            this.fx = Vfx.worn(sp.level(), sp.position(), total + 30, sp, false);
            this.ws = RuneProps.scaleFor(2.4, WING_SPAN);
            Vec3 c0 = sp.position();
            Vec3 f0 = Kit.facingOf(sp);
            for (int i = 0; i < 2; i++) {
                ArrowFx.WingPose p = pose(c0, f0, i, 80, -40);
                w[i] = RuneProps.prop(fx, WING, p.at(), WING_ROOT, p.rot(), ws * 0.15, CRYS, CRYS_CORE);
            }
            this.last = c0;
            fx.each(1, total + 4, 1, this::step);
        }

        /** 날개 i (0 오른 · 1 왼) 의 자세: 뒤로 젖힘 sweep · 위로 듦 flap (도) */
        private ArrowFx.WingPose pose(Vec3 c, Vec3 f, int i, double sweep, double flap) {
            return ArrowFx.wingPose(c, f, i == 0 ? 1 : -1, sweep, flap, 1.36, 0.16);
        }

        void end() {
            if (!done) fold(last, Kit.facingOf(sp), fx.age());
        }

        private void step(int t) {
            if (done) return;
            boolean gone = !live(sp, life) || sp.level() != fx.level();
            Vec3 c = gone ? last : sp.position();
            Vec3 lead = V.sub(c, last);
            last = c;
            if (V.len(lead) > 3) lead = Vec3.ZERO;
            Vec3 cc = V.add(c, lead);
            Vec3 f = Kit.facingOf(sp);
            if (gone || t >= total) {
                fold(cc, f, t);
                return;
            }
            fx.ref(cc);
            double k = RuneSwords.ease(Math.min(1, t / (double) open), "out");
            double ph = 2 * Math.PI * (t % 28) / 28.0;
            double flap = -40 * (1 - k) + (10 - 16 * Math.cos(ph)) * k;
            double sweep = 80 * (1 - k) + (14 + 6 * Math.cos(ph)) * k;
            double big = JobTraits14.revelOn(sp) ? 1.2 : 1.0;
            for (int i = 0; i < 2; i++) {
                ArrowFx.WingPose p = pose(cc, f, i, sweep, flap);
                w[i].to(p.at(), p.rot(), ws * big * (0.15 + 0.85 * k), 1);
            }
        }

        private void fold(Vec3 cc, Vec3 f, int t) {
            done = true;
            if (WINGS.get(sp.getUUID()) == this) WINGS.remove(sp.getUUID());
            ServerLevel lv = fx.level();
            fx.ref(cc);
            for (int i = 0; i < 2; i++) {
                ArrowFx.WingPose p = pose(cc, f, i, 70, 55);
                w[i].to(V.up(p.at(), 0.4), p.rot(), ws * 0.1, 6);
            }
            fx.keep(12);
            fx.on(t + 6, () -> {
                Vec3 back = V.add(V.up(cc, 1.6), f, -0.4);
                JobFx.burst(lv, back, 0.9, BLOOD, BLOOD_CORE, 0.3, Opt.empty());
                SkillFx.sparks(lv, back, BLOOD_CORE, 10, 3.0);
                for (Vfx.Prop x : w) x.remove();
            });
        }
    }

    /** 태세 「블러드 윙」 이 끝남 (JobTraits14.stanceEnded) — 날개를 접음 */
    static void wingsEnded(ServerPlayer sp) {
        Wings w = WINGS.remove(sp.getUUID());
        if (w != null) w.end();
        SkillFx.play(sp.level(), "entity.phantom.flap", sp.position(), 0.6, 0.6);
    }

    // ------------------------------------------------------------ 블러드 체인

    /**
     * 블러드 체인 (사용자 "HP를 소모하여 바닥에 피의 사슬을 무수히 만들어 상대방의 HP를 흡수한다"): 지금 체력 cost (창세록 × costUp) 를 바쳐 겨눈 곳 (range 칸 — 적 ·
     * 조준한 땅, 없으면 앞 fallback 칸) 바닥에 핏물 웅덩이 · 피의 사슬이 솟음 → first 틱부터 every 틱마다 pulses 번 둘레 radius 칸 적을 사슬로 묶어 pulse (마법) · 둔화
     * · 들어간 피해 × drain 을 빨아들여 회복 (2026-12-26 JobLeech — 1초에 최대 체력 3% 까지). 피의 창세록 동안은 사슬이 두 배 (pulse × 2 — 숫자 둘) · 범위 × ultRadius
     */
    static boolean chain(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level0 = sp.level();
        String life = RuneKit.lifeToken(sp);
        boolean rev = JobTraits14.revelOn(sp);
        JobTraits14.payBlood(sp, j, JobTraits14.costOf(sp, j, k.num("cost", 0.25)));
        double range = k.num("range", 12);
        double r = JobUpgrades.num(sp, k, "radius", 6) * (rev ? k.num("ultRadius", 1.35) : 1);
        int pulses = Math.max(1, (int) k.num("pulses", 12));
        int first = Math.max(2, (int) k.num("first", 10));
        int every = Math.max(10, (int) k.num("every", 10));
        double pulse = k.num("pulse", 0.6);
        double drain = k.num("drain", 0.05);
        int slow = Math.max(0, (int) k.num("slow", 1));
        Vec3 c0 = sp.position();
        Vec3 center = null;
        LivingEntity aimed = Kit.pickTarget(sp, range, 14);
        if (aimed != null) center = ground(level0, aimed.position());
        if (center == null) {
            Vec3 aim = RuneKit.groundAim(sp, range);
            if (aim != null) center = ground(level0, aim);
        }
        if (center == null) center = ground(level0, V.add(c0, Kit.facingOf(sp), k.num("fallback", 4)));
        Vec3 c = center;
        int last = first + (pulses - 1) * every;
        JobFx14.pool(level0, V.up(c, 0.05), r, 0, 2, 0.5, false, Opt.of("alpha", 0.95), BLOOD, BLOOD_CORE);
        // 2026-12-23 영상 (CI 51347118017): 웅덩이의 고동 장 (2 ~ 5) 은 분홍 · 흰빛 고리로 보였음 → 짙은 웅덩이 한 장 (1) 을 끝까지 · 겉빛도 핏빛
        RuneKit.later(8, () -> {
            if (RuneKit.sameLife(sp, life)) JobFx14.pool(sp.level(), V.up(c, 0.05), r, 1, 1, (last - 8 + 12) / 20.0, true, Opt.of("alpha", 0.85, "fade", 0.08), BLOOD,
                    BLOOD);
        });
        JobFx.line(level0, tip(sp), V.up(c, 0.3), BLOOD, BLOOD_CORE, 0.3, Opt.of("alpha", 0.8));
        SkillFx.play(level0, "block.chain.place", c, 0.6, 1.0);
        SkillFx.play(level0, "block.bubble_column.upwards_inside", c, 0.7, 0.8);
        Chains ch = new Chains(sp, life, c, r, first, last + 6, rev);
        for (int i = 0; i < pulses; i++) {
            int ii = i;
            RuneKit.later(first + i * every, () -> {
                if (!live(sp, life)) return;
                ServerLevel lv = sp.level();
                List<LivingEntity> hit = new ArrayList<>();
                for (LivingEntity e : Kit.around(sp, c, r, 3)) if (e.isAlive() && !e.isRemoved()) hit.add(e);
                ch.pulse(hit, ii);
                // 2026-12-23 사용자 "피의 사슬은 회색이 아니라 피와 같은 적색임": 고동마다의 충격파 고리 (rpg:shock_ring) 는 사제 계열 칠한 빛 (분홍 · 흰빛 · 금빛 불티) 으로
                // 그려져 뺌 — 고동은 사슬의 부풂 · 피 튐 (Chains.pulse) 으로
                if (ii == 0) {
                    SkillFx.play(lv, "block.chain.break", c, 0.6, 1.0);
                    SkillFx.play(lv, "entity.warden.heartbeat", c, 0.9, 0.9);
                } else if (ii % 3 == 0) SkillFx.play(lv, "block.chain.step", c, 0.7, 0.8);
                for (LivingEntity e : hit) {
                    if (slow > 0) e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, every + 6, slow - 1, false, false));
                    JobKit.strikeSplit(sp, e, j, P, rev ? pulse * 2 : pulse, rev ? 2 : 1, 4, true, false, life, 0, d -> drink(sp, e, d * drain));
                }
            });
        }
        return true;
    }

    /**
     * 블러드 체인의 3D 피의 사슬: 웅덩이 가장자리 다섯 곳에서 하늘로 솟아 흔들리는 사슬 (넷 고리) · 맥동마다 웅덩이 안 적마다 둘 (창세록 넷) 땅에서 몸으로 뻗어 묶는 사슬
     * (적을 따라옴 — 쓰러지거나 나가면 땅으로 감겨 듦) · 맥동마다 고리가 부풂 → 끝나면 땅으로 가라앉음
     */
    private static final class Chains {
        static final int DECO = 5;
        static final int DECO_LINKS = 4;
        static final int BIND_LINKS = 6;
        static final int MAX_BOUND = 4;
        final ServerPlayer sp;
        final String life;
        final Vec3 c;
        final double r;
        final Vfx.Fx fx;
        final Vfx.Prop[][] deco = new Vfx.Prop[DECO][DECO_LINKS];
        final Vec3[] decoBase = new Vec3[DECO];
        final double[] decoAng = new double[DECO];
        final List<Bind> binds = new ArrayList<>();
        final int perEnemy;
        final int end;
        int beat = -100;

        record Bind(LivingEntity e, Vec3 anchor, Vfx.Prop[] links) {}

        Chains(ServerPlayer sp, String life, Vec3 c, double r, int first, int end, boolean rev) {
            this.sp = sp;
            this.life = life;
            this.c = c;
            this.r = r;
            this.end = end;
            this.perEnemy = rev ? 4 : 2;
            ServerLevel level = sp.level();
            this.fx = RuneProps.fx(level, c, end + 16);
            for (int i = 0; i < DECO; i++) {
                decoAng[i] = i * JobTraits14.TAU / DECO + Kit.rand() * 0.6;
                decoBase[i] = ground(level, V.add(c, new Vec3(Math.cos(decoAng[i]), 0, Math.sin(decoAng[i])), r * (0.55 + Kit.rand() * 0.35)));
                for (int q = 0; q < DECO_LINKS; q++) deco[i][q] = RuneProps.prop(fx, LINK_MODEL, decoBase[i], RuneProps.MID, linkRot(V.UP, q), 0.02, CRYS, CRYS_CORE);
            }
            fx.each(first - 2, end, 1, this::step);
            fx.on(end + 1, this::sink);
        }

        /** 맥동 n: 처음 보는 적을 묶음 (넷까지) · 고리가 부풂 */
        void pulse(List<LivingEntity> hit, int n) {
            beat = fx.age();
            ServerLevel level = sp.level();
            for (LivingEntity e : hit) {
                if (binds.size() >= MAX_BOUND * perEnemy) break;
                boolean has = false;
                for (Bind b : binds) if (b.e() == e) has = true;
                if (has) continue;
                for (int q = 0; q < perEnemy; q++) {
                    double a = Kit.rand() * JobTraits14.TAU;
                    Vec3 anchor = ground(level, V.add(e.position(), new Vec3(Math.cos(a), 0, Math.sin(a)), 1.1 + Kit.bodyPad(e)));
                    Vfx.Prop[] links = new Vfx.Prop[BIND_LINKS];
                    for (int i = 0; i < BIND_LINKS; i++) links[i] = RuneProps.prop(fx, LINK_MODEL, anchor, RuneProps.MID, linkRot(V.UP, i), 0.02, CRYS, CRYS_CORE);
                    binds.add(new Bind(e, anchor, links));
                    JobFx14.geyser(level, anchor, 1.2, 0, 7, 0.35, Opt.empty(), BLOOD, BLOOD_CORE);
                }
                if (e.level() instanceof ServerLevel el) SkillFx.sparks(el, Kit.bodyPoint(e), BLOOD_CORE, 8, 3.0);
            }
        }

        void step(int t) {
            if (!live(sp, life)) {
                sink();
                return;
            }
            int since = t - beat;
            double puff = since >= 0 && since < 3 ? 1.28 - 0.09 * since : 1.0;
            double grow = Math.min(1, Math.max(0, (t - 8) / 5.0));
            // 하늘로 솟아 흔들리는 사슬
            for (int i = 0; i < DECO; i++) {
                double sway = Math.sin(t * 0.18 + i * 1.7) * 0.35;
                Vec3 out = new Vec3(Math.cos(decoAng[i]), 0, Math.sin(decoAng[i]));
                Vec3 top = V.add(V.up(decoBase[i], 1.6 * grow + 0.05), out, 0.35 + sway);
                layLinks(deco[i], decoBase[i], top, LINK * puff * Math.max(0.05, grow), 1);
            }
            // 묶은 사슬: 땅 → 적의 몸 (적을 따라옴)
            for (Bind b : binds) {
                LivingEntity e = b.e();
                boolean ok = e.isAlive() && !e.isRemoved() && e.level() == fx.level() && e.distanceToSqr(c) < (r + 3) * (r + 3);
                Vec3 to = ok ? Kit.bodyPoint(e) : b.anchor();
                layLinks(b.links(), b.anchor(), to, ok ? LINK * puff : LINK * 0.05, 1);
            }
        }

        private boolean sunk;

        void sink() {
            if (sunk) return;
            sunk = true;
            fx.keep(10);
            for (int i = 0; i < DECO; i++) layLinks(deco[i], decoBase[i], V.up(decoBase[i], 0.05), LINK * 0.05, 6);
            for (Bind b : binds) layLinks(b.links(), b.anchor(), V.up(b.anchor(), 0.05), LINK * 0.05, 6);
            fx.on(fx.age() + 7, () -> {
                for (Vfx.Prop[] ls : deco) for (Vfx.Prop x : ls) x.remove();
                for (Bind b : binds) for (Vfx.Prop x : b.links()) x.remove();
            });
        }
    }

    /** 사슬 고리 i 의 회전 (긴 축 dir · 고리마다 90° 엇갈림) */
    private static Quaternionf linkRot(Vec3 dir, int i) {
        Vec3 ref = Math.abs(dir.y) < 0.95 ? V.UP : new Vec3(1, 0, 0);
        Vec3 side = V.unit(V.cross(dir, ref));
        if (i % 2 == 1) side = V.unit(V.cross(dir, side));
        return RuneProps.along(dir, side);
    }

    /** 사슬 고리들을 a → b 줄에 늘어놓음 (모자라면 끝까지 · 남는 고리는 b 에 작게 숨김) */
    private static void layLinks(Vfx.Prop[] links, Vec3 a, Vec3 b, double scale, int ticks) {
        Vec3 d = V.sub(b, a);
        double len = V.len(d);
        Vec3 u = len < 1e-4 ? V.UP : V.scale(d, 1 / len);
        double step = Math.max(1e-3, RuneProps.CHAIN_STEP / 16.0 * scale);
        int n = Math.min(links.length, (int) Math.ceil(len / step));
        for (int i = 0; i < links.length; i++) {
            if (i < n) links[i].to(V.add(a, u, Math.min(len, step * (i + 0.5))), linkRot(u, i), scale, ticks);
            else links[i].to(b, linkRot(u, i), 0.02, ticks);
        }
    }

    // ------------------------------------------------------------ 피의 창세록

    /**
     * 피의 창세록 (사용자 "이름: 개벽의 계시록 내용: 모든 피해 흡혈이 생기며 모든 스킬들이 강화된다" → "개벽의 계시록을 피의 창세록으로 수정하고 쓸떄에는 사진과 같은 머리 위
     * 왕관 같은게 나와서 씌어졌으면 좋겠음"): 핏빛 하늘 · 둘레의 피가 머리 위 높이 모여 피의 왕관이 맺힘 → 돌며 내려와 burstAt − 4 에 머리에 씌워짐 → burstAt 발밑의 피가
     * 솟구쳐 터짐 (둘레 radius 칸 burst — 큰 숫자) → dur 틱 동안 왕관을 쓴 채 모든 피해 steal 흡혈 (1초에 최대 체력 3% 까지 — JobLeech) · 모든 스킬 강화
     * (JobTraits14.revelOn — 체력 소모 × costUp)
     */
    static boolean ult(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level0 = sp.level();
        String life = RuneKit.lifeToken(sp);
        int burstAt = Math.max(12, (int) k.num("burstAt", 24));
        int land = burstAt - 4;
        int dur = (int) Math.round(JobUpgrades.num(sp, k, "dur", 300));
        double r = k.num("radius", 7);
        double mult = k.num("burst", 24);
        Vec3 c0 = sp.position();
        Ult.sky(level0, c0, "rpg:ult_feast", burstAt + 60);
        Crown old = CROWNS.remove(sp.getUUID());
        if (old != null) old.end(false);
        CROWNS.put(sp.getUUID(), new Crown(sp, life, land, burstAt + dur));
        // 둘레의 피가 머리 위 높이 (왕관이 맺히는 곳) 로 솟아 모임
        Vec3 top = V.up(head(sp), Crown.HIGH);
        for (int q = 0; q < 14; q++) {
            double a = q * JobTraits14.TAU / 14;
            Vec3 from = V.up(V.add(c0, new Vec3(Math.cos(a), 0, Math.sin(a)), 3.0 + Kit.rand()), 0.2);
            JobFx.soulFly(level0, from, top, 9 + q * 0.45, 0.26, BLOOD, BLOOD_CORE, Opt.empty());
        }
        JobFx.aura(sp, BLOOD, BLOOD_CORE, 3.0, 1.2, 1.0);
        JobFx14.pool(level0, V.up(c0, 0.05), r * 0.6, 0, 2, 0.6, false, Opt.of("alpha", 0.9), BLOOD, BLOOD_CORE);
        SkillFx.play(level0, "entity.warden.heartbeat", c0, 0.8, 1.2);
        SkillFx.play(level0, "entity.evoker.prepare_summon", c0, 0.7, 0.9);
        SkillFx.play(level0, "block.beacon.activate", c0, 0.6, 0.8);
        // 왕관이 씌워짐
        RuneKit.later(land, () -> {
            if (!live(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 h = head(sp);
            RuneKit.novaRing(lv, V.up(h, 0.1), 0.25, 2.4, BLOOD, BLOOD_CORE, Opt.of("life", 0.35));
            SkillFx.sparks(lv, h, BLOOD_CORE, 14, 3.0);
            SkillFx.play(lv, "item.armor.equip_netherite", h, 0.7, 1.0);
            SkillFx.play(lv, "block.amethyst_block.resonate", h, 0.6, 1.0);
        });
        // 터짐 · 창세록 시작
        RuneKit.later(burstAt, () -> {
            if (!live(sp, life)) return;
            ServerLevel lv = sp.level();
            Vec3 c = sp.position();
            JobTraits14.revelStart(sp, dur);
            JobSystem.note(sp, "§4§l" + k.name() + " §7— " + Math.round(dur / 20.0) + "초 · 모든 피해 흡혈 " + Math.round(k.num("steal", 0.05) * 100)
                    + "% (1초에 최대 체력 " + JobLeech.pct(JobLeech.cap()) + "% 까지) · 스킬 강화 (체력 소모 ×" + k.num("costUp", 1.5) + ")");
            JobFx14.pool(lv, V.up(c, 0.06), r, 6, 2, 0.6, false, Opt.of("alpha", 0.9), BLOOD, BLOOD_CORE);
            RuneKit.novaRing(lv, c, 0.8, r * 1.6 / 0.8 - 1, BLOOD, BLOOD_CORE, Opt.of("life", 0.55));
            JobFx14.pool(lv, V.up(c, 0.05), r * 1.3, 0, 2, 0.6, false, Opt.of("alpha", 0.9), BLOOD, BLOOD_CORE); // 2026-12-23 충격파 고리 (사제 칠한 빛 — 분홍 · 금빛) 대신 핏물
            Ult.flash(lv, c, BLOOD_CORE, Opt.empty(), sp);
            SkillFx.sparks(lv, V.up(c, 1.0), BLOOD_CORE, 40, 9.0);
            SkillFx.play(lv, "entity.generic.explode", c, 0.6, 1.0);
            SkillFx.play(lv, "entity.warden.sonic_boom", c, 1.0, 0.6);
            SkillFx.play(lv, "entity.warden.roar", c, 0.7, 0.6);
            for (int i = 0; i < 10; i++) {
                double a = i * JobTraits14.TAU / 10 + 0.3;
                JobFx14.geyser(lv, ground(lv, V.add(c, new Vec3(Math.cos(a), 0, Math.sin(a)), r * 0.9)), 4.4 + Kit.rand() * 1.4, 0, 7, 0.8, Opt.empty(), BLOOD,
                        BLOOD_CORE);
            }
            for (int i = 0; i < 6; i++) {
                double a = i * JobTraits14.TAU / 6;
                JobFx14.geyser(lv, ground(lv, V.add(c, new Vec3(Math.cos(a), 0, Math.sin(a)), r * 0.45)), 3.2 + Kit.rand(), 0, 7, 0.7, Opt.empty(), BLOOD,
                        BLOOD_CORE);
            }
            int[] cnt = {0};
            for (LivingEntity e : Kit.around(sp, c, r, 4)) {
                if (!e.isAlive() || e.isRemoved()) continue;
                JobKit.strike(sp, e, j, P, mult, true, true, life, 0, d -> {
                    JobImpact.hit(sp, e, j, 1.6);
                    if (cnt[0]++ < 8 && e.level() instanceof ServerLevel el) {
                        JobFx14.geyser(el, ground(el, e.position()), 3.8 + Kit.bodyPad(e), 0, 7, 0.7, Opt.of("vel", RuneKit.entVel(e)), BLOOD, BLOOD_CORE);
                        JobFx.burst(el, Kit.bodyPoint(e), 1.4 + Kit.bodyPad(e) * 0.5, BLOOD, BLOOD_CORE, 0.35, Opt.of("vel", RuneKit.entVel(e)));
                    }
                });
            }
        });
        return true;
    }

    /**
     * 피의 왕관 (조각 물체 blood_crown — 사용자 사진: 흰 머리 위 검붉은 가시 왕관 · 붉게 빛나는 끝): 머리 위 HIGH 칸에 크게 맺혀 돌며 → land 틱에 머리에 내려앉아
     * 씌워짐 (돌기가 잦아듦) → end 틱까지 머리를 따라옴 (뒤로 조금 기울어 · 앞 보석이 보는 쪽) → 끝나거나 창세록이 끊기면 부서져 핏방울로 흩어짐. 씌워진 뒤로는 쓴 사람의
     * 1인칭에는 띄우지 않음 (눈 바로 위 — 고개를 들면 화면을 가림)
     */
    static final class Crown {
        static final double HIGH = 2.3;
        final ServerPlayer sp;
        final String life;
        final int land;
        final int end;
        final double cs;
        final Vfx.Fx fx1;
        final Vfx.Group g1;
        Vfx.Fx fx2;
        Vfx.Group g2;
        boolean done;

        Crown(ServerPlayer sp, String life, int land, int end) {
            this.sp = sp;
            this.life = life;
            this.land = Math.max(4, land);
            this.end = end;
            this.cs = RuneProps.scaleFor(0.7, CROWN_D);
            ServerLevel level = sp.level();
            this.fx1 = RuneProps.fx(level, head(sp), this.land + 6);
            this.g1 = RuneProps.shape(fx1, CROWN, V.up(head(sp), HIGH), rot(sp, 0, 0), cs * 0.15, CRYS, CRYS_CORE);
            fx1.each(1, this.land - 1, 1, this::descend);
            fx1.on(this.land, this::wear);
        }

        /** 회전: 앞 (보석 +Z) 이 보는 쪽에서 spin 도 · 뒤로 tilt 도 기욺 */
        static Quaternionf rot(ServerPlayer sp, double spin, double tilt) {
            Vec3 f = RuneKit.turn(V.flat(Kit.facingOf(sp)), spin);
            Vec3 up = V.unit(V.add(V.UP, V.flat(Kit.facingOf(sp)), -Math.tan(Math.toRadians(tilt))));
            return RuneProps.facing(f, up);
        }

        private void descend(int t) {
            if (done || g2 != null) return;
            if (!live(sp, life)) {
                end(true);
                return;
            }
            double u = t / (double) land;
            double e = RuneSwords.ease(u, "inout");
            double spin = 540 * (1 - (1 - u) * (1 - u));
            double size = u < 0.3 ? 0.15 + 1.15 * (u / 0.3) : 1.3 - 0.3 * ((u - 0.3) / 0.7);
            g1.to(V.up(head(sp), HIGH * (1 - e)), rot(sp, spin, 8 * e), cs * size, 1);
            if (t % 3 == 0) JobFx.soulFly(sp.level(), V.up(head(sp), HIGH * (1 - e) + 0.6), V.up(head(sp), HIGH * (1 - e)), 6, 0.18, BLOOD, BLOOD_CORE, Opt.empty());
        }

        /**
         * 씌워짐: 내려오던 왕관을 지우고 쓴 사람의 1인칭에 보이지 않는 왕관으로 바꿈 (같은 곳 · 같은 크기). 2026-12-27 쓴 사람이 모드 없는 클라이언트면 표시한 사본 (Vfx.worn —
         * 1인칭은 셰이더가 숨기고 3인칭은 보임: 사용자 "워록 … 왕관이 3인칭으로 봤을때 안 보임") — 예전에는 그 사람에게 아예 보내지 않았음
         */
        private void wear() {
            if (done) return;
            g1.remove();
            if (!live(sp, life)) {
                done = true;
                return;
            }
            int left = Math.max(1, end - land);
            fx2 = Vfx.worn(sp.level(), head(sp), left + 20, sp, true);
            g2 = RuneProps.shape(fx2, CROWN, head(sp), rot(sp, 0, 8), cs, CRYS, CRYS_CORE);
            fx2.each(1, left + 2, 1, t -> {
                if (done) return;
                boolean on = t < 8 || JobTraits14.revelOn(sp);
                if (!live(sp, life) || !on || t >= left) {
                    end(true);
                    return;
                }
                double bob = 0.02 * Math.sin(t * 0.15);
                g2.to(V.up(head(sp), bob), rot(sp, 0, 8), cs, 1);
            });
        }

        /** 부서짐 (shatter) 또는 조용히 지움 */
        void end(boolean shatter) {
            if (done) return;
            done = true;
            if (CROWNS.get(sp.getUUID()) == this) CROWNS.remove(sp.getUUID());
            ServerLevel lv = sp.level();
            Vec3 at = g2 != null ? g2.pos() : g1.pos();
            if (shatter) {
                JobFx.burst(lv, V.up(at, 0.25), 0.8, BLOOD, BLOOD_CORE, 0.3, Opt.empty());
                SkillFx.sparks(lv, V.up(at, 0.25), BLOOD_CORE, 16, 3.5);
                SkillFx.play(lv, "block.glass.break", at, 0.7, 0.7);
                SkillFx.play(lv, "block.amethyst_cluster.break", at, 0.6, 0.8);
            }
            if (g2 != null) {
                g2.to(V.up(at, 0.4), null, cs * 0.1, 5);
                fx2.keep(8);
                fx2.on(fx2.age() + 6, g2::remove);
            } else {
                g1.remove();
            }
        }
    }

    /** 4틱마다 피의 창세록 동안 (JobTraits14.tick): 몸 둘레에서 왕관으로 오르는 핏방울 · 8틱마다 핏빛 기운 */
    static void revelTick(ServerPlayer sp, Jobs.Job j, long now, int left) {
        ServerLevel lv = sp.level();
        double a = Kit.rand() * JobTraits14.TAU;
        Vec3 from = V.up(V.add(sp.position(), new Vec3(Math.cos(a), 0, Math.sin(a)), 0.9), 0.2);
        JobFx.soulFly(lv, from, head(sp), 8, 0.16, BLOOD, BLOOD_CORE, JobFx.hide1p(sp));
        if (now % 8 == 0) JobFx.aura(sp, BLOOD, BLOOD_CORE, 2.2, 0.5, 0.4);
    }

    /** 직업을 바꾸거나 처음으로 (JobTraits14.reset): 날개 · 왕관 · 창 부채를 거둠 */
    static void endAll(ServerPlayer sp) {
        Wings w = WINGS.remove(sp.getUUID());
        if (w != null) w.end();
        Crown c = CROWNS.remove(sp.getUUID());
        if (c != null) c.end(false);
        Rain r = RAINS.remove(sp.getUUID());
        if (r != null) r.stop = true;
    }
}
