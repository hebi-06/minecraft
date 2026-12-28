package mmorpg.fabric.rune;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.core.Runes;
import mmorpg.core.Weapon;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.RpgStats;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.skill.Status;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 룬 쓰기 (runes.js "쓰기" · 재사용 대기 표시): 룬 효과 표 (RUNE_FN — 계열마다 register), 재사용 대기 (가방 아이콘의 쓸기 표시 · 스킬 칸에도 — SkillBarNet),
 * 콤보 (암살자 계열이 넣음) · 쓴 뒤 할 일 (마검사 계열의 마검 부여), 화면 하단 상태 줄 (룬 이름 · 준비 · 적용 스탯 · 보호막 · 덧붙임).
 * 룬은 요구 스탯 없음. 위력 P = 룬 위력 (runePower — 실제 스탯) × 콤보 배율 × 돌파 계수 (8단계 — 룬 아이템의 돌파 단계, Breakthrough)
 * × 피해 배율 (0.49.0 — 유틸 값 · 선딜 · 지속 보정, Runes.damageScale).
 * 자바 판 (11단계): 룬은 스킬 칸 (SkillBar) 에서 키로만 씀 — 들고 우클릭 · 칸을 고르면 바로 쓰기 (애드온의 터치) 는 없음.
 */
public final class RuneCast {
    private RuneCast() {}

    /** 룬 효과 하나 (runes.js 의 groundSlam 등): P = 위력, k = r.def(). false = 대상이 없어 취소 (재사용 대기 없음) */
    @FunctionalInterface
    public interface RuneFn {
        boolean cast(ServerPlayer sp, Runes.Rune r, double P, Obj k);
    }

    /** 콤보 계획 (암살자 계열): 위력 배율 · 나갈 틱 (앞 룬의 마지막 타격 뒤 — 지금보다 뒤면 그때 나감) */
    public record Plan(double mult, long start) {}

    /** 암살자 룬 콤보 (runes.js comboPlan · comboCommit · comboLanded · comboRollback · comboOf) — 암살자 계열이 넣음 */
    public interface Combo {
        /** 이번에 쓸 룬의 콤보 계획 */
        Plan plan(ServerPlayer sp, Runes.Rune r);

        /** 계획을 적음 (콤보 상태 — 아래 셋에 다시 넘김) */
        Object commit(ServerPlayer sp, Runes.Rune r, Plan plan);

        /** 룬이 나감 */
        void landed(ServerPlayer sp, Runes.Rune r, Object state);

        /** 나가지 못함 (대상이 사라짐 · 죽음) — 적은 것을 되돌림 */
        void rollback(ServerPlayer sp, Runes.Rune r, Object state);

        /** 죽거나 차원을 옮김: state 가 지금 콤보면 끝냄 */
        void drop(ServerPlayer sp, Object state);

        /** 상태 줄 덧붙임 (" §8| §d암살자 2/5 §l3 콤보" — 없으면 "") */
        String hud(ServerPlayer sp);
    }

    /** 룬이 나간 뒤 할 일 (계열 → 마검사: 마검 부여) */
    @FunctionalInterface
    public interface AfterCast {
        void run(ServerPlayer sp, Runes.Rune r, double P);
    }

    private static final Obj RUNE = RuneKit.RUNE;
    private static final String COMBO_FAMILY = Rules.get().obj("RUNE_COMBO").str("family");
    private static final Map<String, RuneFn> FN = new HashMap<>();
    private static final Map<String, AfterCast> AFTER_CAST = new HashMap<>();
    /** "플레이어|룬 ID" → 재사용 대기가 끝나는 틱 */
    private static final Map<String, Long> COOLDOWNS = new HashMap<>();
    public static Combo combo;
    /** 시험용: 재사용 대기를 보지 않음 */
    public static boolean ignoreCooldown;

    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (Tasks.now() % Math.max(1, (long) RUNE.num("hudEvery")) == 0) hudTick(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> COOLDOWNS.clear());
    }

    static void forget(UUID id) {
        String p = id + "|";
        COOLDOWNS.keySet().removeIf(k -> k.startsWith(p));
    }

    /** 룬 효과 등록 (RUNE_FN[fn]) */
    public static void register(String fn, RuneFn f) {
        FN.put(fn, f);
    }

    public static boolean has(String fn) {
        return FN.containsKey(fn);
    }

    /** 룬 효과 (없으면 null — 돌파 단계 효과의 "한 번 더") */
    static RuneFn fn(String name) {
        return FN.get(name);
    }

    /** 등록한 룬 효과 수 */
    public static int count() {
        return FN.size();
    }

    /** 이 계열의 룬이 나간 뒤 할 일 (계열마다 하나) */
    public static void afterCast(String family, AfterCast fn) {
        AFTER_CAST.put(family, fn);
    }

    private static String key(ServerPlayer sp, Runes.Rune r) {
        return sp.getUUID() + "|" + r.id();
    }

    /** 남은 재사용 대기 (틱, runeCooldownLeft) */
    public static long cooldownLeft(ServerPlayer sp, Runes.Rune r) {
        Long until = COOLDOWNS.get(key(sp, r));
        return until == null ? 0 : Math.max(0, until - Tasks.now());
    }

    /** 시험용: 이 사람의 룬 재사용 대기를 모두 지움 (핫바 쓸기 표시도) */
    public static void resetCooldowns(ServerPlayer sp) {
        String p = sp.getUUID() + "|";
        for (String k : COOLDOWNS.keySet()) if (k.startsWith(p)) sp.getCooldowns().removeCooldown(Identifier.parse(k.substring(p.length())));
        COOLDOWNS.keySet().removeIf(k -> k.startsWith(p));
        SkillBarNet.cooldown(sp, "*", 0, 0);
    }

    /** 2026-12-29 결투 (duel.DuelPrep): 이 사람의 룬 재사용 대기 {룬 id: [끝 틱, 0]} */
    public static Map<String, long[]> snapshot(ServerPlayer sp) {
        String p = sp.getUUID() + "|";
        Map<String, long[]> out = new HashMap<>();
        for (Map.Entry<String, Long> e : COOLDOWNS.entrySet()) if (e.getKey().startsWith(p)) out.put(e.getKey().substring(p.length()), new long[] {e.getValue(), 0});
        return out;
    }

    /** 2026-12-29 결투가 끝나 돌아갈 때: 적어 둔 룬 재사용 대기로 되돌림 (결투 동안 쓴 것은 지움 — 가방 쓸기 · 스킬 칸 덮개도) */
    public static void restore(ServerPlayer sp, Map<String, long[]> snap) {
        resetCooldowns(sp);
        if (snap == null) return;
        String p = sp.getUUID() + "|";
        long now = Tasks.now();
        for (Map.Entry<String, long[]> e : snap.entrySet()) {
            long left = e.getValue()[0] - now;
            if (left <= 0) continue;
            COOLDOWNS.put(p + e.getKey(), e.getValue()[0]);
            sp.getCooldowns().addCooldown(Identifier.parse(e.getKey()), (int) left);
            SkillBarNet.cooldown(sp, e.getKey(), (int) left, (int) left + 1); // left < total — 다시 쓴 것으로 보지 않게
        }
    }

    /** 룬 위력 P (runePower — 실제 스탯: 찍은 스탯 + 룬 버프) */
    public static double power(ServerPlayer sp, String family) {
        // 2026-12-28 공격력 · 마력 바탕 (core SkillBase — 사용자 "공격력•마력 기준으로 하자"): 장착한 무기의 공격력 · 마력 (스탯 트리 % 전) × 룬 맞춤 값.
        // 무기가 없거나 요구 조건이 모자라면 예전 위력 (레벨 비례 — 맨손)
        if (mmorpg.core.SkillBase.enabled() && mmorpg.core.SkillBase.damage()) { // 0.51.9: 피해는 예전 위력 (damage 꺼짐 — 설명 % 만 공격력 기준)
            double base = mmorpg.fabric.CombatPowers.skillBase(sp);
            if (base > 0) return base * mmorpg.core.SkillBase.rune(mmorpg.fabric.job.JobSystem.jobOf(sp));
        }
        return legacyPower(sp, family);
    }

    /** 예전 룬 위력 (레벨 비례 × 룬 몫 — 2026-12-24 직업 6 : 룬 4, core SkillShare.RUNE): 맨손 · 맞춤 값 재기 (RpgEndgameBalanceProbe [skill-base]) */
    /**
     * 0.51.9 설명의 룬 맞춤 값 (그 사람의 예전 위력 ÷ 지금 바탕 — 피해는 예전 그대로라 설명 % × 지금 보이는 공격력 = 한 타). 바탕이 없으면 (무기 없음 ·
     * 못 쓰는 무기) NaN → 설명은 표 (기준 빌드) 값
     */
    public static double tipK(ServerPlayer sp) {
        double base = mmorpg.fabric.CombatPowers.skillBase(sp);
        if (!(base > 0)) return Double.NaN;
        if (mmorpg.core.SkillBase.damage()) return mmorpg.core.SkillBase.rune(mmorpg.fabric.job.JobSystem.jobOf(sp));
        return legacyPower(sp, null) / base;
    }

    public static double legacyPower(ServerPlayer sp, String family) {
        return basePower(sp, family) * mmorpg.core.SkillShare.RUNE;
    }

    /** 룬 몫 배율 없는 위력 (공통 스킬 — 스탯 트리 스킬은 룬도 직업도 아님) */
    public static double basePower(ServerPlayer sp, String family) {
        // 2026-12-05 스탯 역할 2판 (core StatRoles — 사용자 "룬 스킬에 마력계수 공격력 계수 다시 삭제하고 레벨비례 데미지로"): 레벨 비례 (무기는 쓰지 않음)
        return Runes.runePower(RpgStats.effective(sp), family, RpgCombat.weaponOf(sp.getMainHandItem()));
    }

    /** 알림 · 행동 줄의 스탯 글 (적용 스탯 — 2026-12-05 스탯 역할 2판부터 룬은 레벨 비례라 "레벨 40") */
    static String statText(ServerPlayer sp, Runes.Rune r, String sep) {
        // 2026-12-05 스탯 역할 2판: 룬은 레벨 비례 — 스탯 대신 레벨
        if (mmorpg.core.StatRoles.runeLevel()) return "레벨 " + mmorpg.core.Js.str(mmorpg.core.Stats.get(RpgStats.effective(sp), "lvmax"));
        return Runes.runeStatLabel(applied(sp, r.family()), sep);
    }

    /** 적용 스탯 (runeStat) */
    public static Runes.Applied applied(ServerPlayer sp, String family) {
        return Runes.runeStat(RpgStats.effective(sp), family);
    }

    private static String sec(long ticks) {
        return String.format(Locale.ROOT, "%.1f", ticks / 20.0);
    }

    /** 가방 아이콘의 쓸기 표시 (같은 룬 아이템 모두 — 아이템 재사용 대기) + 스킬 칸의 덮개 · 남은 초 (클라이언트) */
    private static void startItemCooldown(ServerPlayer sp, Runes.Rune r, long ticks) {
        sp.getCooldowns().addCooldown(Identifier.parse(r.id()), (int) ticks);
        SkillBarNet.cooldown(sp, r.id(), (int) ticks, (int) ticks);
    }

    /** 재사용 대기 틱 = 룬의 초 × 20 × 스탯 트리 재사용 대기 (7단계) */
    public static long cooldownTicks(ServerPlayer sp, Runes.Rune r) {
        return Math.round(r.cd() * 20 * mmorpg.fabric.stattree.StatTrees.cdMult(sp));
    }

    /** 쓸기 표시를 풂 (룬이 나가지 않았을 때 · 재사용 대기를 돌려줄 때 — 스킬 칸도) */
    public static void clearItemCooldown(ServerPlayer sp, Runes.Rune r) {
        sp.getCooldowns().removeCooldown(Identifier.parse(r.id()));
        SkillBarNet.cooldown(sp, r.id(), 0, 0);
    }

    /** 재사용 대기 시작 (+ 핫바 쓸기 표시, 쓴 룬 이름 · 돌파 단계 · 적용 스탯 알림) */
    public static void startCooldown(ServerPlayer sp, Runes.Rune r) {
        String key = key(sp, r);
        long ticks = cooldownTicks(sp, r);
        COOLDOWNS.put(key, Tasks.now() + ticks);
        startItemCooldown(sp, r, ticks);
        String fn = r.def().strOrNull("fn");
        String tag = fn == null ? "" : Breakthrough.nameTag(Breakthrough.castLevel(sp, fn));
        Notify.notify(sp, r.gradeColor() + r.def().str("name") + tag + "§r §7(" + statText(sp, r, " × ") + ")", 24);
    }

    /** 재사용 대기를 돌려줌 (콤보로 미뤄 둔 룬이 나가지 못함) */
    public static void refundCooldown(ServerPlayer sp, Runes.Rune r) {
        COOLDOWNS.remove(key(sp, r));
        clearItemCooldown(sp, r);
    }

    /** 0.43.0 룬이 나감 (효과가 성공한 뒤 — 아티팩트 패시브) */
    public static java.util.function.BiConsumer<ServerPlayer, Runes.Rune> onCast = (p, r) -> {};

    /** 룬 쓰기 (돌파 0돌 — 시험 · 명령) */
    public static boolean castRune(ServerPlayer sp, Runes.Rune r, boolean quick) {
        return castRune(sp, r, quick, 0);
    }

    /**
     * 룬 쓰기 (castRune). 재사용 대기를 확인하고, 효과가 대상이 없어 취소하면 재사용 대기 없음.
     * 암살자 룬: 콤보 단계만큼 위력 배율, 이어 쓴 룬은 앞 룬의 마지막 타격 뒤에 나감 (그 사이 죽거나 못 나가면 재사용 대기를 돌려줌).
     * quick = 스킬 칸의 키로 쓴 것 (재사용 대기 중이면 소리 없이 알림만 — 칸의 덮개가 남은 시간을 보여 줌).
     * breakLevel = 룬 아이템의 돌파 단계 (8단계): 위력 × 계수, 룬 정의는 그 단계의 것 (초월 3 · 6돌 강화 · 회복 · 보호막 × 계수), 화면 색 연출 단계
     */
    public static boolean castRune(ServerPlayer sp, Runes.Rune base, boolean quick, int breakLevel) {
        if (base == null || sp.isRemoved()) return false;
        int lv = mmorpg.core.RuneBreak.clamp(breakLevel);
        Runes.Rune r = mmorpg.core.RuneBreak.leveled(base, lv);
        if (Status.blockedBySilence(sp)) return false; // 보스 기믹: 침묵
        if (mmorpg.fabric.mount.Riding.blocked(sp, "skill")) return false; // 탈것에 탄 동안 (riding.js)
        if (!usableNow(sp, r)) {
            // 0.12.6: 무기 전용 계열 (사신 = 낫) — 그 무기를 든 동안만 (재사용 대기 없이 막음)
            String w = Runes.weaponName(Runes.weaponOnly(r.family()));
            String text = "§c" + r.def().str("name") + " §7— " + w + objectParticle(w) + " 들어야 쓸 수 있는 룬입니다";
            if (quick) Notify.notify(sp, text, 30);
            else Notify.warn(sp, text);
            mmorpg.fabric.skill.SkillFx.playFor(sp, "note.bass", 0.6, 0.7);
            return false;
        }
        long left = cooldownLeft(sp, r);
        if (left > 0 && !ignoreCooldown) {
            String text = "§c" + r.def().str("name") + " §7재사용 대기 §f" + sec(left) + "초";
            if (quick) Notify.notify(sp, text, 20);
            else Notify.warn(sp, text);
            return false;
        }
        RuneFn fn = FN.get(r.def().str("fn"));
        if (fn == null) {
            Notify.warn(sp, "§c" + r.def().str("name") + " §7— 자바 판에는 아직 없는 룬입니다");
            return false;
        }
        Breakthrough.noteCast(sp, r, lv); // 이 룬의 돌파 단계 (화면 색 연출 · 알림)
        Combo cb = r.family().equals(COMBO_FAMILY) ? combo : null;
        Plan plan = cb == null ? null : cb.plan(sp, r);
        // 0.49.0 피해 배율: (1 − 유틸 값) × 시간 보정 (선딜 · 지속 — 0.26.0 지속 보정을 넓힘) — Runes.damageScale (RUNE_SPREAD)
        double P = power(sp, r.family()) * (plan == null ? 1 : plan.mult()) * mmorpg.core.RuneBreak.coef(lv) * Runes.damageScale(r);
        BooleanSupplier run = () -> {
            Breakthrough.noteCast(sp, r, lv); // 콤보로 늦게 나가도 이 단계
            RuneAwaken.begin(sp, r, lv, P); // 2026-12-28 돌파 다양화: 쓰는 동안 바로 맞는 타격도 3돌 특성 · 처음 맞힌 뒤의 각성을 받게
            boolean ok;
            int own = RuneKit.enter(sp); // 0.48.2 참격 판의 1인칭 나눔 (Tasks.later · SkillFx.every 가 이어 줌)
            String tg = Tasks.tag(lookFamily(r) + ":" + r.grade()); // 0.50.0 계열의 맞은 자리 · 아래 등급 그림 후광 (RuneBoost) — 2026-11-17 새 룬은 look (옛 동작의 그림 묶음)
            String rn = Tasks.rune(r.family() + ":" + r.grade()); // 2026-12-23 참 계열 (룬 치명 — core.RuneCrit)
            // 2026-11-07 원소 룬 (RUNE_SPREAD.runes elem): 쓰는 동안 맞은 적에 원소를 묻힘 — 반응 위력의 바탕 = 룬 위력 (스탯)
            Object elem = mmorpg.fabric.job.ElementSystem.enter(Runes.element(r), power(sp, r.family()), false);
            try {
                ok = fn.cast(sp, r, P, r.def());
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[mmorpg] rune {}", r.id(), e);
                ok = false;
            } finally {
                RuneKit.leave(own);
                Tasks.tag(tg);
                Tasks.rune(rn);
                mmorpg.fabric.job.ElementSystem.leave(elem);
            }
            if (ok) Breakthrough.onCast(sp, r, lv, P); // 6돌 초월: 금빛 각성 · 단계 효과 (한 번 더)
            if (ok) {
                try {
                    onCast.accept(sp, r); // 0.43.0 아티팩트 브리싱가멘 「여신의 축복」 (RelicPassives)
                } catch (RuntimeException e) {
                    Mmorpg.LOG.warn("[mmorpg] rune cast hook", e);
                }
            }
            if (ok) {
                // 0.38.0 룬 동작 (MOTION.skills — 0.46.0 룬마다 실제 행동: rune:fn · rune:fn:등급). 0.49.0 도약 룬은 motionAt 틱 뒤 (내려찍는 동작이 착지에 맞게)
                int at = (int) r.def().numOr("motionAt", 0);
                if (at <= 0) mmorpg.fabric.motion.MotionSystem.rune(sp, r.def().str("fn"), r.grade());
                else {
                    String life = RuneKit.lifeToken(sp);
                    RuneKit.later(at, () -> {
                        if (RuneKit.sameLife(sp, life)) mmorpg.fabric.motion.MotionSystem.rune(sp, r.def().str("fn"), r.grade());
                    });
                }
            }
            return ok;
        };
        // 2026-11-17 룬 재개발: 원거리 시전 — 시전 동안 느리게 걷기, 동작 안의 선딜보다 시전이 길면 그만큼 먼저 기다림 (죽거나 침묵이면 재사용 대기를 돌려줌)
        double castSec = Runes.castSeconds(r);
        if (castSec > 0) {
            RuneKit.effect(sp, "slowness", (int) Math.round(castSec * 20), 1);
            RuneKit.selfCue(sp, CAST_GLOW, RuneKit.WHITE, false);
            mmorpg.fabric.skill.SkillFx.play(sp.level(), "block.amethyst_block.resonate", sp.position(), 1.2, 0.7);
        }
        int castAdd = Runes.castAddTicks(r);
        if (castAdd > 0 && plan == null) {
            startCooldown(sp, r);
            RuneSign.show(sp, r); // 2026-11-27 시전 서명 (사용자 "룬 쓸때 룬 글자 띄울거임") — 시전을 시작한 틱
            String life = RuneKit.lifeToken(sp);
            final double castP = P;
            Tasks.later(castAdd, () -> {
                boolean ok = RuneKit.sameLife(sp, life) && !Status.blockedBySilence(sp) && run.getAsBoolean();
                if (!ok) {
                    if (!sp.isRemoved()) refundCooldown(sp, r);
                    return;
                }
                AfterCast after = AFTER_CAST.get(r.family());
                if (after != null) after.run(sp, r, castP);
            });
            return true;
        }
        long now = Tasks.now();
        if (plan != null && plan.start() > now) {
            startCooldown(sp, r);
            RuneSign.show(sp, r); // 이어 쓰는 룬: 쓴 틱
            Object st = cb.commit(sp, r, plan);
            String life = RuneKit.lifeToken(sp);
            Tasks.later((int) (plan.start() - now), () -> {
                boolean alive = RuneKit.sameLife(sp, life);
                if (!alive) cb.drop(sp, st); // 죽거나 차원이 바뀌면 콤보도 끝
                if (alive && run.getAsBoolean()) cb.landed(sp, r, st);
                else {
                    cb.rollback(sp, r, st);
                    if (!sp.isRemoved()) refundCooldown(sp, r);
                }
            });
            return true;
        }
        if (!run.getAsBoolean()) return false;
        startCooldown(sp, r);
        RuneSign.show(sp, r); // 룬이 나간 틱 (대상이 없어 취소한 룬은 없음)
        if (plan != null) cb.landed(sp, r, cb.commit(sp, r, plan));
        AfterCast after = AFTER_CAST.get(r.family());
        if (after != null) after.run(sp, r, P);
        return true;
    }

    /** 시전 표시 빛 (푸른 흰빛) */
    private static final double[] CAST_GLOW = {0.62, 0.82, 1.0};

    /** 그림 묶음 계열 (2026-11-17 새 룬 = def.look 의 계열 — 옛 동작의 위르드식 그림 · 맞은 자리, 아니면 그 룬의 계열) */
    static String lookFamily(Runes.Rune r) {
        String look = r.def().strOrNull("look");
        if (look == null || look.isEmpty()) return r.family();
        int c = look.indexOf(':');
        return c < 0 ? look : look.substring(0, c);
    }

    /** 0.12.6: 지금 든 무기로 이 룬을 쓸 수 있는지 (무기 전용 계열 — 사신 = 낫) */
    public static boolean usableNow(ServerPlayer sp, Runes.Rune r) {
        Weapon w = RpgCombat.weaponOf(sp.getMainHandItem());
        return Runes.usableWith(r, w == null ? null : w.type());
    }

    /** 목적격 조사 (받침이 있으면 "을", 없으면 "를") */
    static String objectParticle(String word) {
        if (word == null || word.isEmpty()) return "을";
        char c = word.charAt(word.length() - 1);
        if (c < 0xAC00 || c > 0xD7A3) return "을";
        return (c - 0xAC00) % 28 != 0 ? "을" : "를";
    }

    // ------------------------------------------------------------ 재사용 대기 표시

    /**
     * 상태 줄 (RUNE.hudEvery 틱마다): 룬을 들면 룬 줄 (준비 · 스킬 칸 — 룬은 스킬 칸에서만 씀), 아니면 덧붙임 (마검 부여 · 정령 · 신체 강화 · 암살자 콤보 …) 만.
     * 스킬 칸 룬의 준비 표시 · 소리는 클라이언트 (스킬 칸 반짝임)
     */
    static void hudTick(MinecraftServer server) {
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (!Notify.actionbarFree(sp)) continue;
            Runes.Rune r = RuneItems.runeOf(sp.getMainHandItem());
            if (r == null) {
                String suffix = Notify.hudSuffix(sp);
                if (suffix.isEmpty()) continue;
                Notify.bar(sp, suffix.substring(" §8| ".length()));
                continue;
            }
            long left = cooldownLeft(sp, r);
            String state = left > 0 ? "§c" + sec(left) + "초" : "§a준비";
            int slot = SkillBar.indexOf(sp, r.id());
            String where = slot >= 0 ? "§b" + (slot + 1) + "번 스킬 칸" : "§e우클릭: 스킬 칸에 올리기";
            double sh = RpgHealth.shieldOf(sp);
            Notify.bar(sp, "§7룬 " + r.gradeColor() + r.def().str("name") + Breakthrough.nameTag(Breakthrough.of(sp.getMainHandItem())) + "§r " + state + " §8| " + where
                    + " §8| §7" + statText(sp, r, "×")
                    + (sh > 0 ? " §8| §6보호막 " + (long) Math.ceil(sh) : "") + Notify.hudSuffix(sp));
        }
    }
}
