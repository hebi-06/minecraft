package mmorpg.fabric;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Obj;
import mmorpg.core.Weapon;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 12단계 새 무기의 기본 공격 특징 (TYPES[종류] — rules_more.json). 근접 평타의 피해가 실제로 들어간 뒤 (DamageNumbers — 참격 연출 다음) 부름.
 * <ul>
 *   <li>낫 sweep: 맞힌 적 말고 앞 cone° · range 칸 안의 다른 적 (적대 무리 · 결투 상대 — Kit.splashFoe, 눈에서 보이는) 에게 준 피해 × ratio,
 *       맞은 자리에 낫 빛 불꽃 (0.25.2 — 작은 참격 대신: 낫의 참격은 휘두른 초승달 하나만)</li>
 *   <li>전투 망치 quake: 맞힌 적 둘레 radius 칸의 다른 적에게 준 피해 × ratio + 살짝 띄움 (lift)</li>
 *   <li>성스러운 홀 lifesteal: 준 피해 × rate 만큼 회복 (한 번에 최대 체력 × cap 까지 — 초록 + 숫자)</li>
 *   <li>창 reach 는 아이템 속성 (RpgWeaponItem) 이라 여기 없음</li>
 * </ul>
 * 번진 피해는 평타 공식을 다시 거치지 않음 (스킬 피해처럼 그대로 · 숫자는 평타 색 — 치명타였으면 금색) 이라 다시 번지지 않음.
 * 0.39.0 참격 범위 피해 (SwingArea — MOTION.area.enabled): 범위 안 적은 모두 평타 한 번 그대로 맞으므로 낫 넓게 베기 · 회전 베기 (40%) 는 없음,
 * 전투 망치 지진은 한 번 휘두를 때 처음 맞은 적에서만 (범위로 맞은 적은 빼고), 홀 흡혈 상한은 한 번 휘두를 때마다.
 */
public final class WeaponTraits {
    private WeaponTraits() {}

    /** 한 번에 번지는 적 수 상한 */
    static final int MAX_SPLASH = 6;

    /** 0.29.0 낫 넓게 베기를 바꾸는 것 (사신 현신 — {범위 칸, 비율}, null = 그대로) */
    @FunctionalInterface
    public interface SweepMod {
        double[] mod(ServerPlayer sp, Weapon w);
    }

    public static SweepMod sweepMod = (sp, w) -> null;

    /** 0.29.0 넓게 베기가 다른 적에게 들어감 (사신 「혼」 — 맞힌 적마다 +1) */
    public static java.util.function.BiConsumer<ServerPlayer, LivingEntity> swept = (sp, e) -> {};

    /** 넓게 베기의 {범위, 비율} (직업 태세가 바꾸면 그것) */
    static double[] sweepOf(ServerPlayer sp, Weapon w, Obj sweep) {
        double[] m = null;
        try {
            m = sweepMod.mod(sp, w);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] sweep mod", e);
        }
        return m != null && m.length >= 2 ? m : new double[] {sweep.num("range"), sweep.num("ratio")};
    }

    /**
     * 근접 평타가 victim 에게 dealt 만큼 들어감 (crit = 치명타였는지)
     */
    public static void hit(ServerPlayer sp, LivingEntity victim, Weapon w, boolean crit, double dealt) {
        Obj t = w.typeDef();
        if (t == null || !(dealt > 0) || sp.isRemoved()) return;
        // 0.20.0 넓게 베기 · 내려찍기는 맞힌 적의 낙인 몫을 빼고 번짐 (번진 적에게 낙인이 있으면 거기서 다시 곱함 — 두 번 세지 않게). 흡혈은 실제로 준 피해 그대로
        double mt = RpgCombat.takenMult.applyAsDouble(victim);
        double base = mt > 0 ? dealt / mt : dealt;
        Obj sweep = t.objOrNull("sweep");
        if (!mmorpg.core.Motions.areaEnabled()) {
            // 0.38.0 회전 베기 (연타 3단 — 칼 · 마검 · 낫): 둘레 (뒤 · 옆 포함) 의 다른 적에게 맞힌 피해 × MOTION.spin.ratio (낫은 넓게 베기 대신 — 범위 · 비율은 큰 쪽).
            // 0.39.0 참격 범위 피해를 켜면 범위 안 모두 100% 라 없음
            if (mmorpg.fabric.motion.MotionSystem.spinNow(sp) && mmorpg.core.Motions.combo(w.type()).contains("spin")) spin(sp, victim, w, crit, base, sweep);
            else if (sweep != null) sweep(sp, victim, w, crit, base, sweep);
        }
        Obj quake = t.objOrNull("quake");
        if (quake != null && SwingArea.claimQuake(sp)) quake(sp, victim, crit, base, quake);
        Obj steal = t.objOrNull("lifesteal");
        if (steal != null) lifesteal(sp, dealt, steal);
    }

    /** 낫: 앞 부채꼴의 다른 적 */
    static List<LivingEntity> sweepTargets(ServerPlayer sp, LivingEntity victim, Obj sweep) {
        return sweepTargets(sp, victim, sweep, sweep.num("range"));
    }

    /** 같은 것 — 범위 range 칸 (0.29.0 사신 현신) */
    static List<LivingEntity> sweepTargets(ServerPlayer sp, LivingEntity victim, Obj sweep, double range) {
        Vec3 pos = sp.position();
        Vec3 f = Kit.facingOf(sp);
        double half = Math.toRadians(sweep.num("cone") / 2);
        List<LivingEntity> cone = new ArrayList<>();
        for (LivingEntity e : Kit.around(sp, pos, range, 2)) {
            if (e != victim && Kit.splashFoe(sp, e) && Kit.bodyInCone(e, pos, f, half, 0.6)) cone.add(e);
        }
        List<LivingEntity> out = Kit.visibleFrom(sp, sp.getEyePosition(), cone);
        out.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(sp)));
        return out.size() > MAX_SPLASH ? new ArrayList<>(out.subList(0, MAX_SPLASH)) : out;
    }

    private static void sweep(ServerPlayer sp, LivingEntity victim, Weapon w, boolean crit, double dealt, Obj sweep) {
        ServerLevel level = sp.level();
        double[] rr = sweepOf(sp, w, sweep);
        double amount = dealt * rr[1];
        Obj style = Slash.styleOf(sp, w);
        double[] glow = style != null && style.has("glow") ? Kit.rgb(style.get("glow")) : new double[] {0.66, 0.5, 1};
        for (LivingEntity e : sweepTargets(sp, victim, sweep, rr[0])) {
            if (!Kit.applySkillDamage(sp, e, amount, crit, Kit.Cause.ATTACK, crit ? DamageNumbers.Style.CRIT : DamageNumbers.Style.NORMAL)) continue;
            try {
                swept.accept(sp, e);
            } catch (RuntimeException err) {
                Mmorpg.LOG.warn("[mmorpg] swept hook", err);
            }
            Vec3 c = Kit.bodyPoint(e);
            Vec3 u = V.unit(V.sub(c, sp.getEyePosition()));
            Vec3 front = V.add(c, u, -0.35);
            SkillFx.burst(level, front, glow, 0.55, 0.2);
            SkillFx.sparks(level, front, glow, 6, 3);
        }
    }

    /** 0.38.0 회전 베기: 둘레 range 칸의 다른 적 (방향 상관없이 — 눈에서 보이는, 가까운 순 MAX_SPLASH 명) */
    static List<LivingEntity> spinTargets(ServerPlayer sp, LivingEntity victim, double range) {
        List<LivingEntity> around = new ArrayList<>();
        for (LivingEntity e : Kit.around(sp, sp.position(), range, 2)) {
            if (e != victim && Kit.splashFoe(sp, e)) around.add(e);
        }
        List<LivingEntity> out = Kit.visibleFrom(sp, sp.getEyePosition(), around);
        out.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(sp)));
        return out.size() > MAX_SPLASH ? new ArrayList<>(out.subList(0, MAX_SPLASH)) : out;
    }

    /** 회전 베기의 {범위, 비율}: MOTION.spin (낫은 넓게 베기 — 사신 현신 포함 — 와 비교해 큰 쪽) */
    static double[] spinOf(ServerPlayer sp, Weapon w, Obj sweep) {
        double range = mmorpg.core.Motions.spinRange();
        double ratio = mmorpg.core.Motions.spinRatio();
        if (sweep != null) {
            double[] rr = sweepOf(sp, w, sweep);
            range = Math.max(range, rr[0]);
            ratio = Math.max(ratio, rr[1]);
        }
        return new double[] {range, ratio};
    }

    private static void spin(ServerPlayer sp, LivingEntity victim, Weapon w, boolean crit, double dealt, Obj sweep) {
        ServerLevel level = sp.level();
        double[] rr = spinOf(sp, w, sweep);
        double amount = dealt * rr[1];
        Obj style = Slash.styleOf(sp, w);
        double[] glow = style != null && style.has("glow") ? Kit.rgb(style.get("glow")) : new double[] {0.9, 0.9, 1};
        for (LivingEntity e : spinTargets(sp, victim, rr[0])) {
            if (!Kit.applySkillDamage(sp, e, amount, crit, Kit.Cause.ATTACK, crit ? DamageNumbers.Style.CRIT : DamageNumbers.Style.NORMAL)) continue;
            if (sweep != null) {
                try {
                    swept.accept(sp, e); // 낫: 사신 「혼」 (넓게 베기와 같음)
                } catch (RuntimeException err) {
                    Mmorpg.LOG.warn("[mmorpg] swept hook", err);
                }
            }
            Vec3 c = Kit.bodyPoint(e);
            Vec3 u = V.unit(V.sub(c, sp.getEyePosition()));
            Vec3 front = V.add(c, u, -0.35);
            SkillFx.burst(level, front, glow, 0.55, 0.2);
            SkillFx.sparks(level, front, glow, 6, 3);
        }
    }

    /** 전투 망치: 맞힌 적 둘레의 다른 적 */
    static List<LivingEntity> quakeTargets(ServerPlayer sp, LivingEntity victim, Obj quake) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : Kit.around(sp, victim.position(), quake.num("radius"), 1.5)) {
            if (e != victim && Kit.splashFoe(sp, e) && !SwingArea.inSwing(sp, e)) out.add(e); // 0.39.0 이번 휘두르기의 범위로 맞는 적은 빼고
        }
        out.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(victim)));
        return out.size() > MAX_SPLASH ? new ArrayList<>(out.subList(0, MAX_SPLASH)) : out;
    }

    private static void quake(ServerPlayer sp, LivingEntity victim, boolean crit, double dealt, Obj quake) {
        ServerLevel level = sp.level();
        double amount = dealt * quake.num("ratio");
        Vec3 c = victim.position();
        for (LivingEntity e : quakeTargets(sp, victim, quake)) {
            if (!Kit.applySkillDamage(sp, e, amount, crit, Kit.Cause.ATTACK, crit ? DamageNumbers.Style.CRIT : DamageNumbers.Style.NORMAL)) continue;
            Vec3 d = V.flat(V.sub(e.position(), c));
            Kit.knockback(e, d.x * 0.2, d.z * 0.2, quake.num("lift"));
            // 2026-11-26 맞은 적의 흙먼지는 평타 맞힘 그림 (Slash.hitFx — 끔)
            if (Slash.hitFx()) SkillFx.fx(level, "rpg:dust", V.up(e.position(), 0.2), Opt.of("size", 0.7, "life", 0.5, "color", new double[] {0.62, 0.52, 0.4}, "alpha", 0.7));
        }
        if (crit) Fx.sound(level, c, SoundEvents.MACE_SMASH_GROUND_HEAVY, 0.8, 0.6);
    }

    /** 0.30.0 홀 흡혈이 넘침 (체력이 가득이라 다 못 받은 몫 — 사제 「신앙」: 둘레의 다친 아군에게): (홀을 든 사람, 넘친 양) */
    public static java.util.function.BiConsumer<ServerPlayer, Double> stealOverflow = (sp, extra) -> {};

    /**
     * 2026-12-26 홀 흡혈 배수 (1 = 그대로 · 0 = 없음 — JobTraits14: 워록은 0, 사용자 "… 너무 피흡이 잘됨 특히 워록" — 워록의 흡혈은 블러드 체인 · 피의 창세록만. 남겨 두면
     * 60렙 초월 잼에서 휘두를 때마다 최대 체력 1% · 평균 초당 1.25% 로 두 스킬의 흡혈 (평균 초당 1%) 보다 컸음)
     */
    public static java.util.function.ToDoubleFunction<ServerPlayer> stealScale = sp -> 1;

    /**
     * 성스러운 홀: 준 피해의 rate (한 번 휘두를 때 최대 체력 × cap 까지 — 0.39.0 범위로 여럿을 맞혀도 합해서) — 실제로 회복한 양. 2026-12-26 직업 흡혈과 같은 1초 칸
     * (JobLeech — 사용자 "일반 모피흡 있는 애들 모피흡 비중을 맞추자 … 특히 워록": 흡혈 모두 합해 1초에 최대 체력 3% 까지). 넘침 (사제 「신앙」) 은 체력이 가득이라 못 받은
     * 몫만 — 칸에 막힌 몫은 넘치지 않음
     */
    static double lifesteal(ServerPlayer sp, double dealt, Obj steal) {
        if (!sp.isAlive() || sp.getHealth() <= 0) return 0;
        double scale = stealScale.applyAsDouble(sp);
        if (!(scale > 0)) return 0;
        double room = RpgHealth.maxOf(sp) * steal.num("cap") - SwingArea.healed(sp);
        double want = Math.min(dealt * steal.num("rate") * scale, Math.max(0, room));
        if (!(want > 0)) return 0;
        SwingArea.addHealed(sp, want);
        double[] parts = mmorpg.fabric.job.JobLeech.healParts(sp, want, mmorpg.fabric.job.JobLeech.cap(), "scepter", false);
        double healed = parts[0];
        if (healed >= 0.05) DamageNumbers.show(sp, healed, DamageNumbers.Style.HEAL, "", 0);
        if (parts[1] - healed >= 0.05) {
            try {
                stealOverflow.accept(sp, parts[1] - healed);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[mmorpg] steal overflow", e);
            }
        }
        return healed;
    }
}
