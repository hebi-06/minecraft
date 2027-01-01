package mmorpg.fabric.job;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import mmorpg.core.Combat;
import mmorpg.core.Jobs;
import mmorpg.core.SwingLooks;
import mmorpg.core.Weapon;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.motion.SwingLook;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneProps;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-11-28 전사 각성 자이언트 슬레이어 (워로드 자리 — 사용자 "전사 각성과 수호기사 각성을 추가할거임", 고른 컨셉 "맞힐 때마다 도끼가 커짐 (최대 3배 — 범위 · 피해
 * 증가), 보스에 강함") 특성 「거대화」 · 자이언트 하트 (태세) — jobs.json advance.giantslayer:
 * <ul>
 * <li>거대화 (0 ~ max): 도끼 평타가 맞으면 +onHit · 직업 스킬이 맞히면 +onSkill (skillGap 틱에 한 번) — 보스를 맞히면 × boss. keep 틱 동안 맞히지 못하면 decayEvery
 * 틱마다 decay 씩 줄어듦 (자이언트 하트 동안은 그대로). 하나당: 도끼 그림 크기 + size (스킬의 3D 도끼 — {@link #axeScale}) · 직업 스킬 피해 + dmg
 * ({@link #hitMult}, JobKit) · 직업 스킬 범위 + area ({@link #area}) · 도끼 평타 참격 범위 + swing (평타 강화 모습 giantslayer_giant — SwingLook: 판 · 피해 범위가
 * 같은 배율)</li>
 * <li>자이언트 하트: 거대화가 단숨에 max · 그동안 줄지 않음 · 도끼 평타가 맞으면 평타 × cleave 를 더함 (무기 덤) · 휘두를 때마다 커진 3D 도끼가 앞을 가로로 크게
 * 휩쓺 ({@link #giantSweep})</li>
 * </ul>
 * 화면은 흔들지 않음 (사용자 "화면 흔들림은 넣지마 멀미나").
 */
public final class JobTraits18 {
    private JobTraits18() {}

    static final String GS = "giantslayer";
    static final String HEART = "giantslayer_heart";
    static final String LOOK = "giantslayer_giant";
    private static final String KEY_HEART = "job_gs_heart";
    /** 붉은 룬 · 서리 낀 강철 (직업 색) · 무쇠 (짙은 쇳빛 — 연기 · 금) */
    static final double[] RUNE = {1.0, 0.32, 0.22};
    static final double[] STEEL = {0.8, 0.9, 1.0};
    static final double[] IRON = {0.22, 0.22, 0.26};

    private static final class State {
        int stacks;
        long lastHit;
        long lastDecay;
        long lastSkill = -1000;
        long lastFx;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    static void init() {
        RpgCombat.addScaledBonusHook(JobTraits18::heartBonus);
        RpgCombat.addWeaponHitHook(JobTraits18::onWeaponHit);
        java.util.function.BiConsumer<ServerPlayer, Weapon> sh = RpgCombat.swingHook;
        RpgCombat.swingHook = (sp, w) -> {
            sh.accept(sp, w);
            onSwing(sp, w);
        };
        SwingLook.addSource(JobTraits18::look);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATES.clear());
    }

    static Jobs.Job jobIf(ServerPlayer sp) {
        Jobs.Job j = JobSystem.job(sp);
        return j != null && GS.equals(j.id()) ? j : null;
    }

    static double trait(Jobs.Job j, String key, double fallback) {
        return j == null || j.trait() == null ? fallback : j.trait().def().numOr(key, fallback);
    }

    private static State of(ServerPlayer sp) {
        return STATES.computeIfAbsent(sp.getUUID(), k -> new State());
    }

    static void reset(ServerPlayer sp) {
        STATES.remove(sp.getUUID());
    }

    static void forget(UUID id) {
        STATES.remove(id);
    }

    /** 죽음 · 차원 이동: 거대화가 사라짐 */
    static void lifeEnded(UUID id) {
        State st = STATES.get(id);
        if (st != null) st.stacks = 0;
    }

    private static int max(Jobs.Job j) {
        return j == null || j.trait() == null ? 10 : Math.max(1, j.trait().max());
    }

    // ------------------------------------------------------------ 거대화

    /** 지금 거대화 (자이언트 슬레이어가 아니면 0) */
    public static int stacks(ServerPlayer sp) {
        State st = STATES.get(sp.getUUID());
        return st == null || jobIf(sp) == null ? 0 : st.stacks;
    }

    /** 시험 · 영상: 거대화를 정함 */
    public static void setStacks(ServerPlayer sp, int n) {
        Jobs.Job j = jobIf(sp);
        State st = of(sp);
        st.stacks = Math.max(0, Math.min(max(j), n));
        st.lastHit = st.lastDecay = Tasks.now();
        JobTraits.sendGauge(sp, false);
    }

    /** 도끼 그림 크기 배 (1 + size × 거대화 — 10 이면 3배) */
    static double axeScale(ServerPlayer sp) {
        Jobs.Job j = jobIf(sp);
        return j == null ? 1 : 1 + trait(j, "size", 0.2) * stacks(sp);
    }

    /** 직업 스킬 범위 배 (1 + area × 거대화) */
    static double area(ServerPlayer sp) {
        Jobs.Job j = jobIf(sp);
        return j == null ? 1 : 1 + trait(j, "area", 0.04) * stacks(sp);
    }

    /** 직업 스킬 피해 배율 (JobKit.hit — 피해 전): 1 + dmg × 거대화 */
    static double hitMult(ServerPlayer sp, LivingEntity e, Jobs.Job j) {
        if (j == null || !GS.equals(j.id())) return 1;
        return 1 + trait(j, "dmg", 0.02) * stacks(sp);
    }

    /** 직업 스킬 피해가 들어간 뒤 (JobKit.hit): 거대화 + onSkill (skillGap 틱에 한 번 — 보스는 × boss) */
    static void afterJobHit(ServerPlayer sp, LivingEntity e, Jobs.Job j, double dealt) {
        if (j == null || !GS.equals(j.id()) || e == null || !(dealt > 0)) return;
        State st = of(sp);
        long now = Tasks.now();
        if (now - st.lastSkill < (long) trait(j, "skillGap", 10)) {
            st.lastHit = now;
            return;
        }
        st.lastSkill = now;
        st.lastHit = now;
        // 다음 틱에 더함: 한 번 내려찍어 여럿을 칠 때 둘째 과녁부터 커진 거대화로 셈하지 않게 (CI 46152183509 — 헤븐 클리버 둘째 과녁 × 1.04)
        int n = (int) Math.round(trait(j, "onSkill", 2) * (JobKit.isBoss(e) ? trait(j, "boss", 2) : 1));
        RuneKit.later(1, () -> {
            if (!sp.isRemoved()) gain(sp, j, n);
        });
    }

    /** 거대화 + n (최대 max) — 다섯 · 열에 닿으면 도끼에 붉은 룬이 타오름 */
    static void gain(ServerPlayer sp, Jobs.Job j, int n) {
        if (j == null || n <= 0) return;
        State st = of(sp);
        long now = Tasks.now();
        st.lastHit = now;
        st.lastDecay = now;
        int was = st.stacks;
        st.stacks = Math.min(max(j), st.stacks + n);
        if (st.stacks != was) grewFx(sp, j, was, st.stacks);
        JobTraits.sendGauge(sp, false);
    }

    /** 커짐: 손의 도끼에 붉은 룬 불씨 (거대화만큼 많이) · 다섯 = 룬 고리 · 열 = 붉은 기둥 + 쇠 울림 + 알림 */
    private static void grewFx(ServerPlayer sp, Jobs.Job j, int was, int now) {
        ServerLevel level = sp.level();
        RuneKit.Hand h = RuneKit.handOf(sp);
        Vec3 head = V.up(V.add(h.hand(), h.f(), 0.5), 0.35);
        PhantomFx.Lib L = PhantomFx.lib(j);
        PhantomFx.embers(level, L, head, 2 + now / 2, 0.6 + now * 0.05, 0.22, 10);
        int m = max(j);
        int half = Math.max(1, m / 2);
        if (was < half && now >= half) {
            JobFx.burst(level, head, 0.42, j, 0.3, Opt.of("vel", RuneKit.bodyVel(sp)));
            JobFx.ring(level, V.up(sp.position(), 0.06), 1.4, j, false, 0.4, JobFx.hide1p(sp).with("alpha", 0.8));
            SkillFx.play(level, "block.anvil.land", sp.position(), 1.4, 0.35);
        }
        if (was < m && now >= m) {
            JobFx.burst(level, head, 0.6, j, 0.35, Opt.of("vel", RuneKit.bodyVel(sp)));
            JobFx.aura(sp, j, 3.2, 0.7, 0.9);
            SkillFx.play(level, "random.anvil_use", sp.position(), 0.6, 0.6);
            SkillFx.play(level, "entity.ravager.roar", sp.position(), 1.3, 0.5);
            Notify.notify(sp, "§c§l거대화 최대 §7— 도끼 3배 · 직업 스킬 피해 +" + Math.round(trait(j, "dmg", 0.02) * m * 100) + "%", 30);
        }
    }

    /** 4틱마다 (JobTraits.tick): 거대화가 줄어듦 · 도끼의 붉은 룬 불씨 (거대화 셋부터 — 많을수록 짙게) · 가득이면 몸의 기운 */
    static void tick(ServerPlayer sp, Jobs.Job j, long now) {
        if (!GS.equals(j.id())) return;
        State st = STATES.get(sp.getUUID());
        if (st == null || st.stacks <= 0) return;
        boolean heart = JobTraits.stanceOn(sp, HEART);
        if (!heart && now - st.lastHit >= (long) trait(j, "keep", 80) && now - st.lastDecay >= (long) trait(j, "decayEvery", 10)) {
            st.stacks = Math.max(0, st.stacks - (int) Math.max(1, trait(j, "decay", 1)));
            st.lastDecay = now;
            JobTraits.sendGauge(sp, false);
        }
        if (now - st.lastFx < 8 || sp.isSpectator() || st.stacks < 3) return;
        st.lastFx = now;
        ServerLevel level = sp.level();
        RuneKit.Hand h = RuneKit.handOf(sp);
        Vec3 head = V.up(V.add(h.hand(), h.f(), 0.45), 0.3);
        PhantomFx.embers(level, PhantomFx.lib(j), head, 1 + st.stacks / 3, 0.35 + st.stacks * 0.04, 0.18, 10);
        if (st.stacks >= max(j) && !heart) JobFx.aura(sp, j, 2.6, 0.45, 0.5);
    }

    /** 게이지 = 거대화 */
    static int gaugeValue(ServerPlayer sp, Jobs.Job j) {
        return stacks(sp);
    }

    // ------------------------------------------------------------ 평타 (거대화 · 자이언트 하트)

    /** 도끼 평타가 맞음: 거대화 + onHit (보스는 × boss) · 자이언트 하트의 덤이 들어갔으면 맞은 자리 붉은 터짐 */
    private static void onWeaponHit(ServerPlayer sp, LivingEntity victim, Weapon w, RpgCombat.WeaponBonus bonus) {
        if (w == null || victim == null || !"axe".equals(w.type()) || !Combat.isMeleeWeapon(w)) return;
        Jobs.Job j = jobIf(sp);
        if (j == null) return;
        gain(sp, j, (int) Math.round(trait(j, "onHit", 1) * (JobKit.isBoss(victim) ? trait(j, "boss", 2) : 1)));
        boolean giant = false;
        if (bonus != null) for (RpgCombat.Bonus p : bonus.parts()) if (KEY_HEART.equals(p.key())) giant = true;
        if (giant && victim.level() instanceof ServerLevel level) {
            Vec3 b = Kit.bodyPoint(victim);
            JobFx.burst(level, b, 0.9 + Kit.bodyPad(victim) * 0.5, j, 0.3, Opt.of("vel", RuneKit.entVel(victim)));
            PhantomFx.shards(level, PhantomFx.lib(j), b, 6, 1.6, 0.3, 14);
        }
    }

    /** 자이언트 하트: 도끼 평타가 맞으면 평타 × cleave 를 더함 (거인의 휘두름) */
    private static RpgCombat.Bonus heartBonus(ServerPlayer sp, LivingEntity victim, Weapon w, double dmg) {
        if (w == null || !"axe".equals(w.type()) || !(dmg > 0) || !JobTraits.stanceOn(sp, HEART)) return null;
        Jobs.Job j = jobIf(sp);
        if (j == null) return null;
        Jobs.Skill k = j.skill(HEART);
        double cleave = k == null ? 0.5 : JobUpgrades.num(sp, k, "cleave", 0.5);
        return new RpgCombat.Bonus(dmg * cleave, "", KEY_HEART, DamageNumbers.Style.JOB, null, JobKit.grad(j));
    }

    /** 자이언트 하트 동안 도끼를 휘두름: 커진 3D 도끼가 앞을 가로로 크게 휩쓺 */
    private static void onSwing(ServerPlayer sp, Weapon w) {
        if (w == null || !"axe".equals(w.type()) || !JobTraits.stanceOn(sp, HEART)) return;
        Jobs.Job j = jobIf(sp);
        if (j == null) return;
        giantSweep(sp, j, axeScale(sp), Kit.rand() < 0.5);
        SkillFx.play(sp.level(), "entity.player.attack.sweep", sp.position(), 0.5, 0.8);
        SkillFx.play(sp.level(), "mace.smash_air", sp.position(), 0.7, 0.5);
    }

    /** 평타 강화 모습 (거대화 하나 이상): 참격 범위 × (1 + swing × 거대화) — 판 · 피해 범위가 같은 배율 (BasicSlash · SwingArea). 2027-01-01 색은 든 무기의 것 (모습에 색이 없음) */
    private static void look(ServerPlayer sp, java.util.List<SwingLook.Active> out) {
        Jobs.Job j = jobIf(sp);
        State st = j == null ? null : STATES.get(sp.getUUID());
        if (st == null || st.stacks <= 0) return;
        SwingLooks.Look base = SwingLooks.of(LOOK);
        if (base == null) return;
        double scale = 1 + trait(j, "swing", 0.1) * st.stacks;
        SwingLooks.Look l = new SwingLooks.Look(base.key(), base.name(), scale, base.range(), base.glow(), base.aura(), base.weapons());
        // 끝 틱 = 다 줄어드는 틱 (맞힐 때만 바뀜 — 모드 클라이언트에 매 틱 다시 보내지 않게)
        long until = st.lastHit + (long) trait(j, "keep", 80) + (long) st.stacks * (long) trait(j, "decayEvery", 10) + 20;
        if (JobTraits.stanceOn(sp, HEART)) until = Math.max(until, Tasks.now() + 20);
        out.add(new SwingLook.Active(l, until, false));
    }

    // ------------------------------------------------------------ 3D 도끼 (스킬 · 하트)

    /** 2026-11-28 자이언트 슬레이어 도끼 (tools/vfx_hd.py giant_axe — 무쇠 머리 · 서리 낀 강철 날 · 붉은 룬 홈): 모델 축은 JobAxe3d 와 같음 (+Y 자루 · −Z 날) */
    static final String GIANT_AXE = RuneProps.GIANT_AXE;
    /** 크기 1 의 도끼 길이 (칸 — 모델 자루 끝 y −16 ~ 창끝 y 31) */
    static final double AXE_LEN = 47 / 16.0;
    static final double[] GRIP = {8, -7, 8};
    static final double[] HEAD = {8, 19, 8};
    /** 손잡이 → 도끼머리 가운데 (칸, 크기 1) */
    static final double REACH = (HEAD[1] - GRIP[1]) / 16.0;

    /** 도끼 소품 (grip = 모델의 이 점이 at) */
    static Vfx.Prop axe(Vfx.Fx fx, Vec3 at, double[] grip, Quaternionf rot, double scale) {
        return RuneProps.prop(fx, GIANT_AXE, at, grip, rot, scale, RUNE, STEEL);
    }

    /**
     * 커진 도끼의 가로 휩쓸기 (자이언트 하트 평타 · 타이탄 스윕): 어깨 (가슴 높이 · 몸 둘레) 를 손잡이로 오른쪽 뒤 (rightToLeft 면) 에서 앞을 지나 왼쪽까지 (150°)
     * 4틱 · 날은 바깥 (도는 쪽) · 자루는 바깥으로 누움 (조금 아래로 기움) → 2틱 머물렀다 오그라들며 사라짐. scale = 도끼 크기 배 (거대화)
     */
    static void giantSweep(ServerPlayer sp, Jobs.Job j, double scale, boolean rightToLeft) {
        ServerLevel level = sp.level();
        Vec3 f = Kit.facingOf(sp);
        Vec3 r = V.rightOf(f);
        double sgn = rightToLeft ? 1 : -1;
        double a0 = -75 * sgn;
        double a1 = 75 * sgn;
        int n = 4;
        // 2026-11-28 CI 46149108920 1인칭: 가슴 높이 손잡이의 자루가 화면 아래를 덮음 → 주인의 1인칭에는 무릎 높이 · 조금 앞 (도끼머리가 앞을 지나는 것만 보임)
        for (int v = 0; v < 2; v++) {
            boolean fp = v == 1;
            java.util.function.Supplier<Vec3> pv = fp ? () -> V.add(V.up(sp.position(), 0.5), f, 0.5) : () -> V.up(sp.position(), 1.25);
            Vfx.Fx fx = Vfx.at(level, pv.get(), n + 9, fp ? PhantomFx.only1p(sp) : PhantomFx.hide1p(sp));
            Vfx.Prop p = axe(fx, pv.get(), GRIP, sweepPose(f, r, a0, rightToLeft), scale * 0.85);
            for (int i = 1; i <= n; i++) {
                double t = i / (double) n;
                double a = a0 + (a1 - a0) * t;
                fx.on(i, () -> p.to(pv.get(), sweepPose(f, r, a, rightToLeft), scale, 1));
            }
            fx.on(n + 2, () -> p.size(scale * 0.1, 5));
            fx.on(n + 7, p::remove);
        }
        // 휩쓴 자리: 도끼머리가 지나는 높이의 가로 초승달 (앞을 봄) · 붉은 불씨
        double reach = REACH * scale + 0.4;
        RuneKit.later(2, () -> {
            if (sp.isRemoved()) return;
            JobFx.slash(sp, j, Math.min(2.6, 0.8 + reach * 0.35), 0.35, Math.min(3.2, 1.2 + reach * 0.4), rightToLeft ? 180.0 : 0.0, 0.2);
            PhantomFx.embers(sp.level(), PhantomFx.lib(j), V.up(V.add(sp.position(), Kit.facingOf(sp), reach * 0.7), 1.1), 6, 1.2, 0.22, 10);
        });
    }

    /** 가로 휩쓸기 각 a (도 — 0 = 앞, + = 왼쪽) 의 도끼 회전: 자루 = 그 쪽으로 누움 (조금 아래) · 날 = 도는 쪽 */
    private static Quaternionf sweepPose(Vec3 f, Vec3 r, double a, boolean rightToLeft) {
        double rad = Math.toRadians(a);
        Vec3 out = V.add(V.scale(f, Math.cos(rad)), r, -Math.sin(rad));
        Vec3 haft = V.unit(V.add(out, V.UP, -0.18));
        Vec3 tangent = V.add(V.scale(f, -Math.sin(rad)), r, -Math.cos(rad));
        Vec3 edge = rightToLeft ? tangent : V.scale(tangent, -1);
        return JobAxe3d.pose(haft, edge);
    }

    /** 자이언트 하트가 켜짐: 거대화 가득 (그동안 줄지 않음) */
    static void heartOn(ServerPlayer sp, Jobs.Job j) {
        State st = of(sp);
        int was = st.stacks;
        st.stacks = max(j);
        st.lastHit = st.lastDecay = Tasks.now();
        if (was < st.stacks) grewFx(sp, j, Math.min(was, max(j) - 1), st.stacks);
        JobTraits.sendGauge(sp, true);
    }
}
