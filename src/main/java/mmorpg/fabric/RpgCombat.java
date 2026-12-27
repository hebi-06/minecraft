package mmorpg.fabric;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import mmorpg.core.Combat;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.core.Stats;
import mmorpg.core.Weapon;
import mmorpg.core.Weapons;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 무기 전투 (combat.js): 평타 피해 공식 · 요구 스탯 · 치명타, 활 · 완드 (누르거나 몹을 치면 바라보는 대상에 명중), 방패 감소.
 * 수치는 모두 규칙 코어 (Combat · Weapons · Stats) — 애드온과 같은 식.
 */
public final class RpgCombat {
    private RpgCombat() {}

    private static final Obj BOW = Rules.get().obj("BOW");
    private static final Obj WAND = Rules.get().obj("WAND");
    private static final Obj SHIELD = Rules.get().obj("SHIELD");

    /** 시험용: 치명타를 정함 (null = 확률대로) */
    public static Boolean forceCrit = null;

    /** 0.27.0 이번 평타가 치명타로 확정인지 (검사 섬보 — 확인하면 그 확정을 씀, 평타 · 활 · 완드가 실제로 나갈 때만 부름) */
    public static java.util.function.BiPredicate<ServerPlayer, Weapon> sureCrit = (p, w) -> false;

    /** 0.28.0 평타 배율 (직업 특성 — 전사 분노 · 궁수 호흡, 1 = 그대로): 근접 평타 · 활 · 완드 명중의 피해에 곱함 (치명타 · 더한 피해 전) */
    public static java.util.function.ToDoubleBiFunction<ServerPlayer, Weapon> basicMult = (p, w) -> 1;

    /**
     * 0.29.0 근접 평타 배율 — 맞을 적을 아는 것 (창술사 「창끝」 사거리 끝자락 + · 암살자 암영의 첫 공격 ×, 1 = 그대로): basicMult 와 곱함 (치명타 · 더한 피해 전).
     * 맞을 것이 생명체가 아니면 victim = null
     */
    @FunctionalInterface
    public interface MeleeMult {
        double mult(ServerPlayer sp, Weapon w, LivingEntity victim);
    }

    public static MeleeMult meleeMult = (sp, w, victim) -> 1;

    /** 0.51.0 활 · 완드 평타 배율 — 맞는 적을 아는 것 (배틀 아처 「난사」: 가까운 적 + · 먼 적 −, 1 = 그대로): rangedHit 의 피해에 곱함 (치명타 · 더한 피해 전) */
    public static MeleeMult rangedMult = (sp, w, victim) -> 1;

    /**
     * 0.28.0 활 · 완드 평타를 바꾸는 직업 특성 (job.JobTraitsMore — 궁수 호흡 · 정조준 · 바람 타기, 매지션 마나 과부하): 사거리 더하기 · 관통 · 쏜 뒤 (덧쏘기 · 연출)
     */
    public interface RangedMod {
        /** 사거리에 더할 칸 */
        double range(ServerPlayer sp, Weapon w);

        /** 관통 폭 (칸 — 0 = 처음 맞는 대상만): 조준선 위의 적을 모두 맞힘 */
        double pierce(ServerPlayer sp, Weapon w);

        /** 쏨 (재사용 대기를 건 뒤 · 맞기 전): 맞힐 대상 (없으면 null) · 나가는 자리 · 단위 방향 · 머리에서 잰 거리 */
        void fired(ServerPlayer sp, Weapon w, LivingEntity target, Vec3 from, Vec3 dir, double dist);
    }

    public static RangedMod rangedMod = new RangedMod() {
        @Override
        public double range(ServerPlayer sp, Weapon w) {
            return 0;
        }

        @Override
        public double pierce(ServerPlayer sp, Weapon w) {
            return 0;
        }

        @Override
        public void fired(ServerPlayer sp, Weapon w, LivingEntity target, Vec3 from, Vec3 dir, double dist) {}
    };

    static double rangedRange(ServerPlayer sp, Weapon w) {
        try {
            return Math.max(0, rangedMod.range(sp, w));
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] ranged range", e);
            return 0;
        }
    }

    static double rangedPierce(ServerPlayer sp, Weapon w) {
        try {
            return Math.max(0, rangedMod.pierce(sp, w));
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] ranged pierce", e);
            return 0;
        }
    }

    static void rangedFired(ServerPlayer sp, Weapon w, LivingEntity target, Vec3 from, Vec3 dir, double dist) {
        try {
            rangedMod.fired(sp, w, target, from, dir, dist);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] ranged fired", e);
        }
    }

    static double rangedMultOf(ServerPlayer sp, Weapon w, LivingEntity victim) {
        try {
            double k = rangedMult.mult(sp, w, victim);
            return k > 0 ? k : 1;
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] ranged mult", e);
            return 1;
        }
    }

    static double meleeMultOf(ServerPlayer sp, Weapon w, LivingEntity victim) {
        try {
            double k = meleeMult.mult(sp, w, victim);
            return k > 0 ? k : 1;
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] melee mult", e);
            return 1;
        }
    }

    static double basicMultOf(ServerPlayer sp, Weapon w) {
        try {
            double k = basicMult.applyAsDouble(sp, w);
            return k > 0 ? k : 1;
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] basic mult", e);
            return 1;
        }
    }

    /**
     * 맞히기 직전에 기억한 공격 (피해가 실제로 들어간 뒤 숫자 · 연출에 씀): 치명타였는지, 무기 (평타 · 활 · 완드 — 스킬은 null),
     * 근접 평타인지 (참격 연출), 스킬 · 룬 피해면 숫자 모양 (평타는 null — combat.js skillMarks), 평타에 더한 피해 (없으면 null)
     */
    public record Mark(boolean crit, long tick, Weapon w, boolean melee, DamageNumbers.Style style, WeaponBonus bonus, int[] grad, int split, int gap, double[] weights) {
        public Mark(boolean crit, long tick, Weapon w, boolean melee, DamageNumbers.Style style, WeaponBonus bonus) {
            this(crit, tick, w, melee, style, bonus, null, 1, 0, null);
        }

        public Mark(boolean crit, long tick, Weapon w, boolean melee, DamageNumbers.Style style, WeaponBonus bonus, int[] grad) {
            this(crit, tick, w, melee, style, bonus, grad, 1, 0, null);
        }
    }

    /**
     * 평타에 더하는 피해 하나 (룬 훅이 줌 — combat.js bonusHooks): add = 더할 양, mark = 숫자 앞 표시, key = 훅 구분,
     * style = 더한 몫의 숫자 모양 (null = 마검 부여의 보라 SPELL), grades = 평타 강화가 더한 등급들
     */
    public record Bonus(double add, String mark, String key, DamageNumbers.Style style, List<String> grades, int[] grad) {
        public Bonus(double add, String mark, String key, DamageNumbers.Style style, List<String> grades) {
            this(add, mark, key, style, grades, null);
        }
    }

    /** 평타 한 번에 더한 피해 모두: add = 합, total = 평타 + 더한 것, mark = 표시들, parts = 훅마다 */
    public record WeaponBonus(double add, double total, String mark, List<Bonus> parts) {}

    /** 평타에 더할 것 (combat.js addWeaponBonusHook): 피해를 넣기 직전 (치명타 뒤) — 없으면 null */
    @FunctionalInterface
    public interface BonusHook {
        Bonus bonus(ServerPlayer attacker, LivingEntity victim, Weapon w);
    }

    /** 0.27.0 평타에 더할 것 — 평타 피해 dmg (치명타 뒤, 더하기 전) 를 아는 훅 (직업: 명경지수 두 번째 베기 35% 등) */
    @FunctionalInterface
    public interface ScaledBonusHook {
        Bonus bonus(ServerPlayer attacker, LivingEntity victim, Weapon w, double dmg);
    }

    /** 무기로 맞힘 (평타 · 활 · 완드 피해가 실제로 들어간 뒤 — combat.js addWeaponHitHook) */
    @FunctionalInterface
    public interface HitHook {
        void hit(ServerPlayer attacker, LivingEntity victim, Weapon w, WeaponBonus bonus);
    }

    /** 평타 치명타 확률에 더할 것 (combat.js addCritBonusHook — victim 은 null 일 수 있음: 표시용) */
    @FunctionalInterface
    public interface CritHook {
        double add(ServerPlayer attacker, Weapon w, LivingEntity victim);
    }

    /** 활 · 완드 재사용 대기 배율 (combat.js addRangedCooldownHook — 가장 작은 것, 1 = 그대로) */
    @FunctionalInterface
    public interface RangedCdHook {
        double scale(ServerPlayer sp, Weapon w);
    }

    private static final List<BonusHook> BONUS_HOOKS = new ArrayList<>();
    private static final List<ScaledBonusHook> SCALED_BONUS_HOOKS = new ArrayList<>();
    private static final List<HitHook> HIT_HOOKS = new ArrayList<>();
    private static final List<CritHook> CRIT_HOOKS = new ArrayList<>();
    private static final List<RangedCdHook> RANGED_CD_HOOKS = new ArrayList<>();
    /** 평타에 더한 피해가 들어간 틱 (대상|공격자): 그 뒤 BONUS_GAP 틱 (무적 시간) 안의 평타에는 더하지 않음 */
    private static final Map<String, Long> BONUS_LANDED = new HashMap<>();
    private static final int BONUS_GAP = 10;
    /** 밀려나지 않음 (신체 강화 룬 강철 근육): 플레이어 → 끝나는 틱 */
    private static final Map<UUID, Long> STEADFAST = new HashMap<>();
    private static final double CRIT_CAP = Rules.get().obj("RUNE_STRIKE").num("critCap");

    public static void addWeaponBonusHook(BonusHook h) {
        BONUS_HOOKS.add(h);
    }

    public static void addScaledBonusHook(ScaledBonusHook h) {
        SCALED_BONUS_HOOKS.add(h);
    }

    public static void addWeaponHitHook(HitHook h) {
        HIT_HOOKS.add(h);
    }

    public static void addCritBonusHook(CritHook h) {
        CRIT_HOOKS.add(h);
    }

    public static void addRangedCooldownHook(RangedCdHook h) {
        RANGED_CD_HOOKS.add(h);
    }

    /**
     * 0.19.0 가하는 피해 배율 (세계수의 가호 룬이 넣음 — 1 = 그대로): 평타 · 활 · 완드 · 스킬 (powerOf), 평타에 더한 피해 (weaponBonus), 룬 피해 (RuneKit.runeHit)
     * 에 한 번씩 곱함. 보스 엔진 (Bosses.absorb) 도 이 값이 곱해진 피해를 받음
     */
    public static java.util.function.ToDoubleFunction<ServerPlayer> dealtMult = p -> 1;

    /**
     * 0.51.0 공격 속도 배율 (1 = 그대로 — 소드마스터 용의 피 · 블러드 나이트 광란 · 워로드 거인의 무게 · 글래디에이터 불사의 분노가 넣음): 근접 평타 사이 (Slash.admit · 보스 무적 시간 칸 — Motions.serverInterval(배율)).
     * 클라이언트 선입력은 같은 값을 게이지로 셈 (ClientJobBar.attackSpeed).
     * 2026-11-14 바탕 = 민첩의 공속 (core AttackSpeed — 민첩 1당 +1%, 100까지 ×2 · 사용자 "민첩 스탯은 공속으로 바꾸고 공속이 빠를수록 평타가 빨리 나가게"):
     * 직업 특성은 이 위에 곱함 (JobTraits5 · JobTraits15). 활 · 완드 재사용 대기 ({@link #fireRanged}) · 평타 몸 동작 빠르기 (MotionSystem.swung) 도 이 값
     */
    public static java.util.function.ToDoubleFunction<ServerPlayer> attackSpeed = p -> mmorpg.core.AttackSpeed.speed(RpgStats.effective(p));

    /** 0.51.0 근접 무기를 휘두름 (허공 포함 — Slash.once, 들 수 있는 근접 무기만): 워로드 곰의 화신의 발톱 세 줄 */
    public static java.util.function.BiConsumer<ServerPlayer, Weapon> swingHook = (p, w) -> {};

    /** {@link #basicOverride} 의 답: 그대로 (근접 평타) · 대신 쏨 (몸 동작은 하고 참격 · 근접 피해 없음) · 삼킴 (아무것도 없음) */
    public static final int BASIC_MELEE = 0;
    public static final int BASIC_CAST = 1;
    public static final int BASIC_NONE = 2;

    /**
     * 2026-12-27 근접 무기 평타를 바꾸는 직업 (사용자 "사제랑 각성 둘다 마력챔 … 평타는 중거리" · "워록 평타는 없애고"): 이 사람이 이 근접 무기를 들었을 때 평타가
     * 무엇인지 ({@link #BASIC_MELEE} · {@link #BASIC_CAST} · {@link #BASIC_NONE} — 쏘지 않고 묻기만, job.PriestLine)
     */
    public static java.util.function.ToIntBiFunction<ServerPlayer, Weapon> basicKind = (p, w) -> BASIC_MELEE;

    /**
     * 2026-12-27 바뀐 평타를 냄 (Slash.once — 휘두른 틱, 평타 사이는 Slash.admit 그대로): BASIC_CAST 면 쏘고 (primary = 눌러서 때린 몹 · 없으면 조준) true
     */
    public static BasicCast basicOverride = (sp, w, primary) -> false;

    @FunctionalInterface
    public interface BasicCast {
        boolean fire(ServerPlayer sp, Weapon w, LivingEntity primary);
    }

    /** {@link #basicKind} 를 안전하게 (오류면 그대로) */
    public static int basicKindOf(ServerPlayer sp, Weapon w) {
        if (sp == null || w == null) return BASIC_MELEE;
        try {
            return basicKind.applyAsInt(sp, w);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] basic kind", e);
            return BASIC_MELEE;
        }
    }

    /**
     * 2026-12-27 쏜 평타 (사제 · 세인트의 홀 빛 탄 · 꽃잎 탄 — job.PriestLine) 가 닿음: 평타 한 번 × ratio (평타 공식 · 치명타 · 더한 몫 · 숫자 · 맞힘 훅 — 활 · 완드의
     * 명중과 같은 길, 홀은 마법 피해), 근접 평타처럼 몹의 연속 피해 막기 시간 없이. 들어간 뒤의 일 (은총 · 꽃씨) 은 맞힘 훅 (addWeaponHitHook) 이 함
     */
    public static void castHit(ServerPlayer sp, LivingEntity target, Weapon w, double ratio) {
        if (sp == null || target == null || w == null || target.isRemoved() || !target.isAlive()) return;
        target.damageCooldownTime = 0;
        rangedHit(sp, target, w, null, ratio);
    }

    /**
     * 0.20.0 맞는 쪽 배율 (심연의 낙인이 넣음 — 1 = 그대로): 플레이어가 준 피해가 이 생명체에 들어갈 때 한 번 곱함 — 바닐라 경로는
     * LivingEntity.hurtServer 앞 (mixin), 보스 엔진은 Bosses.absorb. 공격 쪽 배율 (dealtMult — 세계수의 가호) 과는 곱
     */
    public static java.util.function.ToDoubleFunction<LivingEntity> takenMult = e -> 1;

    /**
     * 2026-12-10 공격자 · 맞는 쪽을 모두 아는 배율 (갑옷 「토벌」 보스 피해 · 「사냥」 일반 몬스터 피해 — ArmorSystem, 1 = 그대로): 플레이어가 준 피해가 들어갈 때
     * takenMult 와 같은 자리에서 한 번 곱함 (바닐라 경로 = LivingEntityMixin · 보스 엔진 = Bosses.absorb)
     */
    public static java.util.function.ToDoubleBiFunction<ServerPlayer, LivingEntity> pairMult = (p, e) -> 1;

    /** {@link #pairMult} 를 안전하게 (0 이하 · 오류면 1) */
    public static double pairMultOf(ServerPlayer attacker, LivingEntity victim) {
        if (attacker == null || victim == null) return 1;
        try {
            double k = pairMult.applyAsDouble(attacker, victim);
            return k > 0 ? k : 1;
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] pair mult", e);
            return 1;
        }
    }

    public static void setSteadfast(ServerPlayer sp, int ticks) {
        STEADFAST.merge(sp.getUUID(), Tasks.now() + ticks, Math::max);
    }

    /** 보스 · 몬스터 기술의 밀치기 · 끌어당김을 받지 않는지 */
    public static boolean isSteadfast(Entity e) {
        Long t = e == null ? null : STEADFAST.get(e.getUUID());
        return t != null && t > Tasks.now();
    }

    public static void clearSteadfast(UUID id) {
        STEADFAST.remove(id);
    }

    /**
     * 평타 치명타 확률 (combat.js critChanceOf): 무기 확률 + 훅들 (더한 것이 있으면 RUNE_STRIKE.critCap 까지 — 무기 확률이 더 높으면 그대로)
     */
    public static double critChanceOf(ServerPlayer sp, Weapon w, LivingEntity victim) {
        // 2026-12-05 스탯 역할 (core StatRoles): 마법 평타 (마력 계수 직업의 무기 · 직업 없이 완드 · 홀 · 마검) 는 치명타 없음, 물리는 민첩 치명을 더함 (무기 확률은 0)
        if (mmorpg.core.StatRoles.isMagicBasic(w, mmorpg.fabric.job.JobSystem.job(sp))) return 0;
        double add = mmorpg.core.StatRoles.critOf(RpgStats.effective(sp));
        for (CritHook h : CRIT_HOOKS) {
            try {
                add += Math.max(0, h.add(sp, w, victim));
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[mmorpg] crit bonus", e);
            }
        }
        return Combat.critChanceOf(w, add, CRIT_CAP);
    }

    static double rangedCdScale(ServerPlayer sp, Weapon w) {
        double k = 1;
        for (RangedCdHook h : RANGED_CD_HOOKS) {
            try {
                double v = h.scale(sp, w);
                if (v > 0 && v < k) k = v;
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[mmorpg] ranged cooldown", e);
            }
        }
        return k;
    }

    /** 평타 피해 dmg 에 더할 것 (combat.js weaponBonus — 없으면 null) */
    static WeaponBonus weaponBonus(ServerPlayer attacker, LivingEntity victim, Weapon w, double dmg) {
        if (BONUS_HOOKS.isEmpty() && SCALED_BONUS_HOOKS.isEmpty()) return null;
        // 무적 시간 안의 평타에는 더하지 않음 — 활 · 완드만: 근접 평타는 0.39.0 부터 몹의 연속 피해 막기 시간이 없고 (beforeAttack · areaHit) 평타 사이를
        // 서버가 막으므로 (Slash.admit 8틱 · 한 휘두르기에 적마다 한 번) 0.41.0 부터 늘 더함 (예전에는 8 ~ 9틱 만에 온 평타가 더한 피해 · 평타 강화 번 수를 빠뜨림)
        Long landed = BONUS_LANDED.get(key(victim, attacker));
        if (landed != null && !Combat.isMeleeWeapon(w) && Tasks.now() - landed < BONUS_GAP) return null;
        double add = 0, scaled = 0;
        StringBuilder mk = new StringBuilder();
        List<Bonus> parts = new ArrayList<>();
        for (BonusHook h : BONUS_HOOKS) {
            try {
                Bonus b = h.bonus(attacker, victim, w);
                if (b != null && b.add() > 0) {
                    add += b.add();
                    if (b.mark() != null) mk.append(b.mark());
                    parts.add(b);
                }
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[mmorpg] weapon bonus", e);
            }
        }
        for (ScaledBonusHook h : SCALED_BONUS_HOOKS) {
            try {
                Bonus b = h.bonus(attacker, victim, w, dmg);
                if (b != null && b.add() > 0) {
                    scaled += b.add();
                    if (b.mark() != null) mk.append(b.mark());
                    parts.add(b);
                }
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[mmorpg] weapon bonus (scaled)", e);
            }
        }
        add *= dealtMult.applyAsDouble(attacker); // 0.19.0 가호: 평타 몫 (powerOf) 과 같은 배율
        // 2026-12-05 평타 피해 dmg 에 비례하는 더한 몫 (태세 · 거인의 일격 등) 은 dmg 에 이미 dealtMult 가 들어 있어 다시 곱하지 않음 (예전에는 두 번 — 가호 · 성장 곡선)
        add += scaled;
        return add > 0 ? new WeaponBonus(add, dmg + add, mk.toString(), parts) : null;
    }

    /** 평타에 더한 피해가 들어감 (DamageNumbers — 그 뒤 무적 시간 동안은 더하지 않음) */
    public static void bonusLanded(Entity victim, Entity attacker, long tick) {
        BONUS_LANDED.put(key(victim, attacker), tick);
        if (BONUS_LANDED.size() > 512) BONUS_LANDED.values().removeIf(t -> Tasks.now() - t > 40);
    }

    /** 무기로 맞힘 훅들 (DamageNumbers 가 피해가 들어간 뒤 부름) */
    public static void weaponHit(ServerPlayer attacker, LivingEntity victim, Weapon w, WeaponBonus bonus) {
        for (HitHook h : HIT_HOOKS) {
            try {
                h.hit(attacker, victim, w, bonus);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[mmorpg] weapon hit hook", e);
            }
        }
    }

    private static final Map<String, Mark> MARKS = new HashMap<>();
    /** 활 · 완드 재사용 (플레이어|종류 → 다시 쏠 수 있는 틱) */
    private static final Map<String, Long> RANGED_READY = new HashMap<>();
    /** 방패로 때린 틱 (그 뒤 잠깐 막기 풀림) */
    private static final Map<UUID, Long> LAST_BASH = new HashMap<>();
    private static final Map<UUID, Cast> CASTING = new HashMap<>();

    static void init() {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            MARKS.clear();
            RANGED_READY.clear();
            LAST_BASH.clear();
            NO_BLOCK.clear();
            CASTING.clear();
        });
    }

    static void forget(UUID id) {
        RANGED_READY.keySet().removeIf(k -> k.startsWith(id + "|"));
        LAST_BASH.remove(id);
        CASTING.remove(id);
        STEADFAST.remove(id);
    }

    // ------------------------------------------------------------ 무기 · 요구 조건

    public static Weapon weaponOf(ItemStack stack) {
        return stack != null && stack.getItem() instanceof RpgWeaponItem item ? item.weapon() : null;
    }

    public static boolean isRanged(Weapon w) {
        return w != null && (w.type().equals("bow") || w.type().equals("wand"));
    }

    /** 요구 레벨에 쓰는 레벨 = max(최고 레벨 기록, 지금 레벨) (stats.js reqLevelOf) */
    public static double reqLevelOf(ServerPlayer sp) {
        return Stats.reqLevelOf(RpgData.of(sp).lvmax(), sp.experienceLevel);
    }

    /**
     * 손에 든 무기 w 를 쓰는 데 모자란 것: 레벨 · 찍은 스탯 ({@link #levelLackOf}) + 2026-12-23 장비 칸 (모드 없는 클라이언트 — 장착한 무기 칸 (핫바 9번) 을 든 게
     * 아니면 "장착하지 않은 무기" — {@link mmorpg.fabric.gear.Equipment})
     */
    public static List<Weapons.Lack> lackOf(ServerPlayer sp, Weapon w) {
        List<Weapons.Lack> out = levelLackOf(sp, w);
        boolean job = w != null && !mmorpg.fabric.job.JobSystem.weaponAllowed(sp, w);
        boolean equip = w != null && !mmorpg.fabric.gear.Equipment.holdingEquipped(sp);
        if (!job && !equip) return out;
        List<Weapons.Lack> more = new java.util.ArrayList<>(out);
        if (job) more.add(Weapons.Lack.job()); // 2026-12-23 직업 무기가 아님
        if (equip) more.add(Weapons.Lack.equip());
        return more;
    }

    /** 무기를 쓰는 데 모자란 것 (레벨 · 찍은 스탯 — 장비 보너스 제외 · 0.27.0 마검사 「마력 검술」: 칼의 힘 요구를 힘 + 마력으로) — 어느 칸에 있든 */
    public static List<Weapons.Lack> levelLackOf(ServerPlayer sp, Weapon w) {
        return Weapons.weaponLack(w, reqLevelOf(sp), mmorpg.fabric.job.JobSystem.reqStats(sp, w, RpgData.of(sp).base()));
    }

    /** 손에 든 무기를 쓸 수 없을 때의 알림 (장착하지 않은 무기면 그 글) */
    public static String reqText(ServerPlayer sp, Weapon w) {
        if (w != null && !mmorpg.fabric.job.JobSystem.weaponAllowed(sp, w)) return mmorpg.fabric.job.JobSystem.wrongWeaponText(sp);
        if (!mmorpg.fabric.gear.Equipment.holdingEquipped(sp)) return mmorpg.fabric.gear.Equipment.WARN;
        return levelReqText(sp, w);
    }

    /** 레벨 · 스탯이 모자란 알림 */
    public static String levelReqText(ServerPlayer sp, Weapon w) {
        return Combat.reqText(w, reqLevelOf(sp), mmorpg.fabric.job.JobSystem.reqStats(sp, w, RpgData.of(sp).base()));
    }

    /**
     * 무기 피해 배율 = 스탯 배율 × (1 + 강화 보너스 — 손에 든 그 무기의 강화 단계, combat.js powerMultiplier) × 스탯 트리 공격력 (7단계 — 평타 · 스킬)
     * × 가하는 피해 배율 (0.19.0 세계수의 가호 — {@link #dealtMult})
     */
    public static double powerOf(ServerPlayer sp, Weapon w) {
        // 0.27.0 마검사 「마력 검술」: 칼 평타 · 칼 무기 스킬의 스탯 배율 = 1 + (힘 + 마력 × 0.5) × 2% (JobSystem.damageStats — 다른 직업 · 무기는 그대로)
        Map<String, Double> eff = mmorpg.fabric.job.JobSystem.damageStats(sp, w, RpgStats.effective(sp));
        // 2026-12-05 스탯 역할 2판 (core StatRoles): 평타 스탯 = 직업 무기면 직업 계수 (탱커 체력 · 힐러 · 마법 마력 · 나머지 힘), 아니면 무기 종류의 스탯.
        // 마법 (마력) 평타 = 마력 % · × magicMult (치명타 없음)
        mmorpg.core.Jobs.Job job = mmorpg.fabric.job.JobSystem.job(sp);
        boolean magic = mmorpg.core.StatRoles.isMagicBasic(w, job);
        // 2026-12-04 갑옷 부옵션 공격력 (깡): 무기 공격력에 더함 — (무기 공격력 + 깡) × 나머지 = 무기 공격력 × 나머지 × (1 + 깡 ÷ 무기 공격력).
        // 2026-12-23 마법 평타에도 (사용자 "마력 깡스탯과 공격력 깡스탯 및 % 늘릴예정" — 예전엔 물리만, 부옵션 이름 "공격력 · 마력")
        double flat = Math.max(0, flatAtk.applyAsDouble(sp));
        double flatMult = flat > 0 ? 1 + flat / Math.max(1, w.damage()) : 1;
        return Combat.powerMultiplier(eff, w, mmorpg.fabric.gear.WeaponEnhance.held(sp, w), job) * mmorpg.fabric.stattree.StatTrees.dmgMult(sp, magic)
                * (magic ? mmorpg.core.StatRoles.magicMult() : 1) * dealtMult.applyAsDouble(sp) * flatMult; // 0.19.0 가호 (세계수의 가호 — 걸린 동안 1 + 가호)
    }

    /** 2026-12-04 무기 공격력에 더하는 깡 공격력 (ArmorSystem — 갑옷 부옵션) */
    public static java.util.function.ToDoubleFunction<ServerPlayer> flatAtk = p -> 0;

    /** 2026-12-04 활 · 완드 평타를 쏨 (ArmorPowers — 초월 「질풍」 평타 셈) */
    public static java.util.function.BiConsumer<ServerPlayer, Weapon> shotHook = (p, w) -> {};

    /**
     * 치명타 배율 = 무기 배율 + 스탯 트리 치명타 피해 (7단계 — ×1.5 에 +10% → ×1.6). 2026-12-05 스탯 역할 3판: + 민첩 치명타 피해 (core Combat.critMultOf — 무기 배율은
     * 모든 종류가 같음)
     */
    public static double critMultOf(ServerPlayer sp, Weapon w) {
        return Combat.critMultOf(w, RpgStats.effective(sp), mmorpg.fabric.stattree.StatTrees.critDmgAdd(sp));
    }

    public static boolean rollCrit(ServerPlayer sp, Weapon w) {
        return rollCrit(sp, w, null);
    }

    /** 2026-12-04 직업 스킬 · 룬 치명을 쓰는 사람 (게임 시험 — TestSetup 이 켠 사람만 · 기존 시험의 정해진 스킬 · 룬 피해를 지킴, 실제 게임 = 모두) */
    public static java.util.function.Predicate<ServerPlayer> skillCritOn = p -> true;

    /** 직업 스킬 · 룬 · 공용 스킬 한 번의 치명 (crit — 숫자 색) 과 피해 배율 (mult — core Combat.skillCritMult) */
    public record SkillCrit(boolean crit, double mult) {
        public static final SkillCrit NONE = new SkillCrit(false, 1);
    }

    /** 치명 확률 · 배율 넷 (바탕 = 든 무기 + 스탯 트리, 모두 = 아티팩트 · 갑옷 포함) */
    record CritParts(double cBase, double mBase, double c, double m) {}

    static CritParts critParts(ServerPlayer sp) {
        Weapon w = weaponOf(sp.getMainHandItem());
        double cw = w == null ? 0 : w.critChance();
        double mw = w == null ? 1.5 : w.critMult(); // 맨손 · 무기 아닌 것 = 바탕 ×1.5
        Map<String, Double> tree = mmorpg.fabric.stattree.StatTrees.totals(sp); // 나무 넷만 (아티팩트 · 갑옷 빼고 — 상한 적용)
        double cBase = Math.min(CRIT_CAP, cw + tree.getOrDefault("crit", 0.0) / 100);
        double mBase = mw + tree.getOrDefault("critDmg", 0.0) / 100;
        // 2026-12-05 스탯 역할 (core StatRoles): 무기 확률 0 · 민첩 치명 (확률 · 3판 치명타 피해) 은 바탕에 넣지 않음 (찍은 민첩만큼 평균이 오름 — 바탕 = 스탯 트리만)
        Map<String, Double> eff = RpgStats.effective(sp);
        double dex = mmorpg.core.StatRoles.critOf(eff);
        double c = Math.min(CRIT_CAP, cw + dex + mmorpg.fabric.stattree.StatTrees.critAdd(sp));
        double m = mw + mmorpg.core.StatRoles.critDmgOf(eff) + mmorpg.fabric.stattree.StatTrees.critDmgAdd(sp);
        return new CritParts(cBase, mBase, c, m);
    }

    /**
     * 2026-12-04 직업 스킬 · 룬 · 공용 스킬도 치명타 (사용자 "치명 전부 스킬·룬에도"): 확률 = 든 무기 + 스탯 트리 · 아티팩트 · 갑옷 치명 (상한 RUNE_STRIKE.critCap),
     * 배율 = 무기 배율 + 치명 피해 ({@link #critMultOf} 와 같음). 피해는 바탕 기대 배율 (무기 + 스탯 트리) 로 나눔 — 갑옷 · 아티팩트 없이는 평균 피해 그대로,
     * 갑옷 · 아티팩트 치명 · 치명 피해만큼 오름. 치명이면 숫자가 치명 색 (노랑 · 원소는 짙은 색) 이고 「처형」 이 쌓임 (DamageNumbers.hitHook).
     */
    public static SkillCrit skillCrit(ServerPlayer sp) {
        return skillCrit(sp, false);
    }

    /**
     * 2026-12-05 스탯 역할 (core StatRoles — 사용자 "마력은 치명타 딜이 안들어가게 설계할거임 대신 그만큼 깡공은 쎄게"): 마법 피해 (마력 직업 스킬 · 마법 룬 · 마력
     * 공용 스킬) 는 치명타 없이 늘 × magicMult. 물리는 {@link #skillCrit(ServerPlayer)} (민첩 치명 포함)
     */
    public static SkillCrit skillCrit(ServerPlayer sp, boolean magic) {
        if (sp == null || !skillCritOn.test(sp)) return SkillCrit.NONE;
        if (magic && mmorpg.core.StatRoles.enabled()) return new SkillCrit(false, mmorpg.core.StatRoles.magicMult());
        CritParts p = critParts(sp);
        boolean crit = forceCrit != null ? forceCrit : sp.getRandom().nextDouble() < p.c();
        return new SkillCrit(crit, Combat.skillCritMult(crit, p.cBase(), p.mBase(), p.m()));
    }

    /**
     * 2026-12-05 스탯 역할 2판: 룬 · 공용 스킬의 치명 (사용자 "룬 스킬에 마력계수 공격력 계수 다시 삭제하고 레벨비례 데미지로") — 확률은 직업 스킬과 같지만 (민첩 + 트리 +
     * 장비) 바탕 = 스탯 (민첩 + 스탯 트리) 으로 나눔 → 찍은 스탯과 상관없이 평균 1, 장비 (갑옷 · 아티팩트) 치명 · 치명 피해만 평균을 올림. 마력 계수 직업도 같음 (룬은 물리 ·
     * 마법이 없음)
     */
    public static SkillCrit runeCrit(ServerPlayer sp) {
        if (sp == null || !skillCritOn.test(sp)) return SkillCrit.NONE;
        CritParts p = critParts(sp);
        Map<String, Double> eff = RpgStats.effective(sp);
        double cBase = Math.min(CRIT_CAP, p.cBase() + mmorpg.core.StatRoles.critOf(eff));
        double mBase = p.mBase() + mmorpg.core.StatRoles.critDmgOf(eff); // 3판 민첩 치명타 피해도 바탕 (룬은 스탯과 상관없음)
        boolean crit = forceCrit != null ? forceCrit : sp.getRandom().nextDouble() < p.c();
        return new SkillCrit(crit, Combat.skillCritMult(crit, cBase, mBase, p.m()));
    }

    /** 직업 스킬 · 룬 피해의 평균 배율 (갑옷 · 아티팩트 치명 몫 — 없으면 1, 시험 · 표) */
    public static double skillCritExpected(ServerPlayer sp) {
        if (sp == null || !skillCritOn.test(sp)) return 1;
        CritParts p = critParts(sp);
        return Combat.skillCritExpected(p.cBase(), p.mBase(), p.c(), p.m());
    }

    /** 평타 치명타 (룬 훅으로 더한 확률 포함 — victim 은 null 일 수 있음) */
    public static boolean rollCrit(ServerPlayer sp, Weapon w, LivingEntity victim) {
        if (mmorpg.core.StatRoles.isMagicBasic(w, mmorpg.fabric.job.JobSystem.job(sp))) return false; // 2026-12-05 스탯 역할: 마력 (마법 평타) 은 치명타 없음
        if (forceCrit != null) return forceCrit;
        if (sureCrit.test(sp, w)) return true; // 0.27.0 검사 섬보: 다음 평타 한 번 치명타 확정 (JobSystem — 쓰면 지움)
        return sp.getRandom().nextDouble() < critChanceOf(sp, w, victim);
    }

    /** 주민 · 상인 (눌러서 거래 — 활 · 완드로 쏘지 않음) */
    public static boolean isTalkable(Entity e) {
        return e instanceof AbstractVillager;
    }

    private static String key(Entity victim, Entity attacker) {
        return victim.getUUID() + "|" + attacker.getUUID();
    }

    static void mark(Entity victim, ServerPlayer attacker, boolean crit, Weapon w, boolean melee, WeaponBonus bonus) {
        MARKS.put(key(victim, attacker), new Mark(crit, Tasks.now(), w, melee, null, bonus));
    }

    /** 스킬 · 룬 피해 표시 (숫자 모양 style — 평타 공식 · 참격 연출 없음) */
    public static void skillMark(Entity victim, ServerPlayer attacker, boolean crit, DamageNumbers.Style style) {
        MARKS.put(key(victim, attacker), new Mark(crit, Tasks.now(), null, false, style, null));
    }

    /** 0.27.0 직업 스킬 피해 표시: 숫자 모양 style + 직업 색 두 빛 그라데이션 grad {0xRRGGBB, 0xRRGGBB} (DamageNumbers.feedback) */
    public static void jobMark(Entity victim, ServerPlayer attacker, boolean crit, DamageNumbers.Style style, int[] grad) {
        MARKS.put(key(victim, attacker), new Mark(crit, Tasks.now(), null, false, style, null, grad));
    }

    /**
     * 0.28.0 빠른 연타 (메이플식 쌓이는 숫자): 한 번 들어간 피해를 split 줄의 숫자로 (줄마다 피해 ÷ split, gap 틱마다 한 줄씩 위로) — 몹 무적 시간 (10틱) 에
     * 막히지 않게 피해는 한 번에 넣음
     */
    public static void jobMark(Entity victim, ServerPlayer attacker, boolean crit, DamageNumbers.Style style, int[] grad, int split, int gap) {
        jobMark(victim, attacker, crit, style, grad, split, gap, null);
    }

    /** 0.51.0 같은 것 — 줄마다 다른 몫 (weights — 줄 수만큼 · null 이면 같게) */
    public static void jobMark(Entity victim, ServerPlayer attacker, boolean crit, DamageNumbers.Style style, int[] grad, int split, int gap, double[] weights) {
        double[] w = weights != null && weights.length == Math.max(1, split) ? weights.clone() : null;
        MARKS.put(key(victim, attacker), new Mark(crit, Tasks.now(), null, false, style, null, grad, Math.max(1, split), Math.max(0, gap), w));
    }

    /** 들어가지 않은 공격의 기억을 지움 */
    public static void dropMark(Entity victim, Entity attacker) {
        MARKS.remove(key(victim, attacker));
    }

    /** 맞은 뒤 기억을 꺼냄 (2틱 안의 공격만) */
    public static Mark takeMark(Entity victim, ServerPlayer attacker) {
        Mark m = MARKS.remove(key(victim, attacker));
        if (MARKS.size() > 256) MARKS.values().removeIf(x -> Tasks.now() - x.tick() > 40);
        return m != null && Tasks.now() - m.tick() <= 2 ? m : null;
    }

    // ------------------------------------------------------------ 평타 (PlayerMixin)

    /**
     * Player#attack 시작 (서버 · 클라이언트 둘 다). true = 바닐라 공격 취소.
     * 활 · 완드로 몹을 치면 그 몹에게 쏨 (모바일 터치와 같게), 요구 조건이 모자란 근접 무기는 막고 경고.
     */
    public static boolean beforeAttack(Player p, Entity target) {
        // 탈것에 탄 동안은 공격 없음 (riding.js — 맨손 · 모든 무기)
        if (mmorpg.fabric.mount.Riding.isMounted(p)) {
            if (p instanceof ServerPlayer sp) mmorpg.fabric.mount.Riding.blocked(sp, "attack");
            return true;
        }
        Weapon w = weaponOf(p.getMainHandItem());
        if (w == null) return false;
        if (isRanged(w)) {
            if (isTalkable(target)) return false;
            if (p instanceof ServerPlayer sp) fireRanged(sp, p.getMainHandItem(), w, target instanceof LivingEntity le ? le : null);
            return true;
        }
        if (!(p instanceof ServerPlayer sp) || !Combat.isMeleeWeapon(w)) return false;
        if (!lackOf(sp, w).isEmpty()) {
            Notify.warn(sp, reqText(sp, w));
            return true;
        }
        // 2026-12-27 바뀐 평타 (사제 · 세인트 = 홀 빛 탄 — Slash.once 가 이미 쏨 · 워록 = 평타 없음): 바닐라 근접 공격 없음
        if (basicKindOf(sp, w) != BASIC_MELEE) return true;
        if (w.type().equals("shield")) LAST_BASH.put(sp.getUUID(), Tasks.now());
        // 0.39.0 매번 온전한 피해: 몹의 연속 피해 막기 시간 (10틱 안 두 번째 피해는 차이만) 을 평타에는 없앰 — 평타 사이는 MOTION.interval 로 정함
        if (target instanceof LivingEntity le) le.damageCooldownTime = 0;
        return false;
    }

    /** 근접 평타 한 번의 피해 (평타 공식 · 치명타 · 더한 몫) */
    record Melee(double dmg, boolean crit, WeaponBonus bonus) {}

    /**
     * 근접 무기 평타 한 번 (combat.js adjustOutgoing): 무기 공격력 × 스탯 배율 × 평타 배율 × 맞을 적을 아는 배율 × 치명타 배율 + 더한 몫 (마검 부여 · 평타 강화 룬).
     * 0.39.0: 공격 대기 (바닐라 충전 0.2 + 0.8 × 충전²) 없이 늘 온전한 피해 — 평타 사이는 MOTION.interval (Slash.admit · 클라이언트 선입력)
     */
    static Melee melee(ServerPlayer sp, Weapon w, LivingEntity victim) {
        // 0.28.0 직업 특성 (전사 분노) · 0.29.0 맞을 적을 아는 배율 (창끝 · 암영 첫 공격 — 치명타 확정은 rollCrit 의 sureCrit)
        double dmg = w.damage() * powerOf(sp, w) * basicMultOf(sp, w) * meleeMultOf(sp, w, victim);
        boolean crit = rollCrit(sp, w, victim);
        if (crit) dmg *= critMultOf(sp, w);
        WeaponBonus bonus = victim != null ? weaponBonus(sp, victim, w, dmg) : null; // 마검 부여 · 평타 강화 룬
        if (bonus != null) dmg += bonus.add();
        return new Melee(dmg, crit, bonus);
    }

    /** 근접 무기 평타 피해 (Player#attack 의 바닐라 피해를 바꿈). strength (바닐라 충전) 는 0.39.0 부터 쓰지 않음 */
    public static float meleeDamage(Player p, Entity target, float vanilla, float strength) {
        if (!(p instanceof ServerPlayer sp) || target == null) return vanilla;
        Weapon w = weaponOf(p.getMainHandItem());
        if (w == null || !Combat.isMeleeWeapon(w)) return vanilla;
        Melee m = melee(sp, w, target instanceof LivingEntity le ? le : null);
        mark(target, sp, m.crit(), w, true, m.bonus());
        return (float) m.dmg();
    }

    /**
     * 0.39.0 참격 범위로 맞은 적 (조준한 적 말고 — SwingArea): 평타 한 번 그대로 (평타 공식 · 치명타 · 더한 몫 · 숫자 · 맞힘 연출 · 무기 특징 · 직업 훅 —
     * 근접 평타 표시 mark 를 거쳐 DamageNumbers 가 바닐라 공격과 같이 처리), 몹의 연속 피해 막기 시간 없이. 실제로 들어갔는지
     */
    public static boolean areaHit(ServerPlayer sp, LivingEntity victim, Weapon w) {
        if (!(victim.level() instanceof net.minecraft.server.level.ServerLevel level) || victim.isRemoved() || !victim.isAlive()) return false;
        Melee m = melee(sp, w, victim);
        mark(victim, sp, m.crit(), w, true, m.bonus());
        victim.damageCooldownTime = 0;
        boolean hurt = victim.hurtServer(level, sp.damageSources().playerAttack(sp), (float) m.dmg());
        if (!hurt) dropMark(victim, sp);
        return hurt;
    }

    // ------------------------------------------------------------ 방패 (combat.js shieldReduction)

    /**
     * 받는 피해 감소 비율 (0~1): 오른손 방패 = min(상한, 방패 감소 + 체력 × 1포인트당), 웅크리고 앞에서 온 공격은 막기 비율.
     * 방패로 때린 뒤 잠깐 (bashBlockLockTicks) 은 막기 없음.
     */
    public static double shieldReduction(ServerPlayer sp, DamageSource src) {
        lastBlocked = false;
        Weapon w = weaponOf(sp.getMainHandItem());
        if (w == null || !w.type().equals("shield")) return 0;
        if (!lackOf(sp, w).isEmpty()) {
            if (sp.isShiftKeyDown()) Notify.warn(sp, reqText(sp, w));
            return 0;
        }
        double vit = Stats.get(RpgStats.effective(sp), "vit");
        double r = Math.min(SHIELD.num("passiveCap"), w.passive() + vit * SHIELD.num("passivePerVit"));
        Entity from = src.getDirectEntity() != null ? src.getDirectEntity() : src.getEntity();
        if (sp.isShiftKeyDown() && from != null && !from.isRemoved() && !bashLocked(sp) && !noBlockNow(sp) && !blockOff.test(sp)) {
            Vec3 dir = sp.getViewVector(1F);
            double dx = from.getX() - sp.getX();
            double dz = from.getZ() - sp.getZ();
            double hv = Math.hypot(dir.x, dir.z);
            double len = Math.hypot(dx, dz) * (hv > 0 ? hv : 1);
            double dot = len > 0 ? (dx * dir.x + dz * dir.z) / len : 1;
            double b = dot > 0.2 ? w.block() : 0;
            try {
                b = Math.max(b, blockMod.block(sp, w, dot)); // 0.30.0 수호기사 철옹성 (정면 100% · 옆 60%)
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[mmorpg] block mod", e);
            }
            if (b > 0) {
                r = Math.max(r, Math.min(1, b));
                lastBlocked = true;
                Fx.block(sp);
            }
        }
        return r;
    }

    /**
     * 0.30.0 웅크려 막기의 비율을 바꾸는 것 (수호기사 철옹성 — 막는 사람 · 든 방패 · 공격이 온 쪽과 보는 쪽의 cos): 막기 비율 (0 = 그대로 — 정면 0.2 넘게면 방패의
     * 막기 비율). 큰 쪽이 들어감
     */
    @FunctionalInterface
    public interface BlockMod {
        double block(ServerPlayer sp, Weapon w, double dot);
    }

    public static BlockMod blockMod = (sp, w, dot) -> 0;

    /** 2026-11-06 웅크려 막기를 끔 (어벤저 「앙갚음」 — 막지 않고 다 맞음 · 방패의 기본 감소는 그대로) */
    public static java.util.function.Predicate<ServerPlayer> blockOff = p -> false;

    /** 0.30.0 마지막 shieldReduction 이 웅크려 막은 것인지 (RpgHealth.onLoss 가 바로 읽음 — 막은 양을 BlockHook 으로) */
    static boolean lastBlocked;

    static boolean bashLocked(ServerPlayer sp) {
        Long t = LAST_BASH.get(sp.getUUID());
        return t != null && Tasks.now() - t < SHIELD.numOr("bashBlockLockTicks", 0);
    }

    /** v1.8.0 방향이 없는 공격 (보스의 발밑 폭발 · 까마귀 · 기믹 벌 — combat.js markNoBlock): 플레이어 → 틱 */
    private static final Map<UUID, Long> NO_BLOCK = new HashMap<>();

    /** 이번 (과 다음) 틱의 피해는 웅크려 막기 (방향 막기) 가 되지 않음 — 방패의 기본 감소 · 보호 룬은 그대로 (보스 bossHit 이 부름) */
    public static void markNoBlock(ServerPlayer sp) {
        NO_BLOCK.put(sp.getUUID(), Tasks.now());
        if (NO_BLOCK.size() > 256) NO_BLOCK.values().removeIf(t -> Tasks.now() - t > 1);
    }

    public static boolean noBlockNow(ServerPlayer sp) { // 2026-11-06 센티널 헤이븐 리프 (막을 수 있는 평타인지)
        Long t = NO_BLOCK.get(sp.getUUID());
        if (t == null) return false;
        if (Tasks.now() - t > 1) {
            NO_BLOCK.remove(sp.getUUID());
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------ 활 · 완드 (combat.js castRanged)

    /**
     * 활 · 완드 발사: 바라보는 대상 (또는 forced = 눌러서 때린 몹) 에 명중. 재사용 대기는 종류마다.
     * 활은 빛줄기가 닿는 순간 (초당 arrowSpeed 칸), 완드는 마법진을 다 그린 뒤 (castTicks) 맞음.
     */
    /** 시험: 마지막 활 · 완드 재사용 대기 (틱 — 2026-11-14 공속) */
    public static int lastRangedCd;

    /** 2026-11-18 휘두르기 패킷의 마지막 틱 (사람마다 — 블록을 누르고 있으면 틱마다 옴) */
    private static final Map<java.util.UUID, Long> LAST_PUNCH = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * 2026-11-18 축복의 길: 활 · 완드는 좌클릭으로 쏨 (휘두르기 패킷 — 허공 · 블록, 우클릭은 스킬 키 SkillKeys). 몹을 누르면 공격 패킷 (beforeAttack) 이 그 몹에게 쏨 —
     * 같은 틱의 휘두르기는 재사용 대기에 걸림. 블록을 누르고 있는 동안 (캐기 — 틱마다 휘두르기) 은 처음 한 번만. 활 · 완드를 들었으면 true (근접 참격 없음)
     */
    public static boolean punchRanged(ServerPlayer sp) {
        if (sp == null) return false;
        ItemStack stack = sp.getMainHandItem();
        Weapon w = weaponOf(stack);
        if (w == null || !isRanged(w)) return false;
        long now = Tasks.now();
        Long last = LAST_PUNCH.put(sp.getUUID(), now);
        if (last != null && now >= last && now - last <= 2) return true;
        fireRanged(sp, stack, w, null);
        return true;
    }

    /** 아이템의 쿨타임 묶음 (USE_COOLDOWN 의 묶음, 없으면 아이템 id — 바닐라 ItemCooldowns 와 같음) */
    public static net.minecraft.resources.Identifier cooldownGroup(ItemStack stack) {
        net.minecraft.world.item.component.UseCooldown c = stack.get(net.minecraft.core.component.DataComponents.USE_COOLDOWN);
        net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return c != null ? c.cooldownGroup().orElse(id) : id;
    }

    /** 시험: 활 · 완드 평타를 다시 쏠 수 있을 때까지 남은 틱 (0 = 지금) */
    public static long rangedCooldownLeft(ServerPlayer sp, Weapon w) {
        Long ready = sp == null || w == null ? null : RANGED_READY.get(sp.getUUID() + "|" + w.type());
        return ready == null ? 0 : Math.max(0, ready - Tasks.now());
    }

    /** 나감 */
    public static void forgetPunch(java.util.UUID id) {
        LAST_PUNCH.remove(id);
    }

    public static void fireRanged(ServerPlayer sp, ItemStack stack, Weapon w, LivingEntity forced) {
        if (mmorpg.fabric.mount.Riding.blocked(sp, "attack")) return; // 탈것에 탄 동안 활 · 완드 평타 없음
        Obj cfg = w.type().equals("bow") ? BOW : WAND;
        double range = cfg.num("range") + rangedRange(sp, w); // 0.28.0 궁수 호흡 · 매지션 마나 과부하: 사거리 +
        String k = sp.getUUID() + "|" + w.type();
        long now = Tasks.now();
        Long ready = RANGED_READY.get(k);
        if (ready != null && ready > now) return;
        if (!lackOf(sp, w).isEmpty()) {
            Notify.warn(sp, reqText(sp, w));
            return;
        }
        // 연타 (평타 강화 룬): 재사용 대기 × 배율 (완드는 시전 시간보다 짧아지지 않게). 2026-11-14 공속: 바탕 × rangedSlow (근접 평타 0.5 → 0.8초와 같은 몫) ÷ 공속
        double speed = Math.max(0.25, attackSpeed.applyAsDouble(sp));
        int cd = (int) Math.max(w.type().equals("wand") ? WAND.num("castTicks") + 1 : 2,
                Math.round(cfg.num("cooldownTicks") * rangedCdScale(sp, w) * mmorpg.core.AttackSpeed.rangedSlow() / speed));
        RANGED_READY.put(k, now + cd);
        lastRangedCd = cd;
        shotHook.accept(sp, w);
        // 2026-11-18 축복의 길: 쿨타임 덮개는 클라이언트에만 (서버 아이템 쿨타임이면 우클릭 — 스킬 키 우 — 패킷을 서버가 막음: ServerPlayerGameMode.useItem 의
        // 쿨타임 검사, CI 44292888089 활 · 완드 영상의 우클릭 0). 쏘는 빠르기는 RANGED_READY 가 정함
        sp.connection.send(new net.minecraft.network.protocol.game.ClientboundCooldownPacket(cooldownGroup(stack), cd));
        mmorpg.fabric.vanilla.VanillaFirstPerson.basic(sp); // 2026-11-18 모드 없는 클라이언트 1인칭: 활 bow_basic · 완드 wand_basic 프레임 (쿨타임 패킷이 위를 덮음)
        if (w.type().equals("wand")) {
            if (!CASTING.containsKey(sp.getUUID())) {
                startWandCast(sp, w, forced);
                mmorpg.fabric.motion.MotionSystem.ranged(sp, "wand"); // 2026-11-27 3인칭 몸: 끝으로 원을 그리다 시전 끝에 내지름
            }
            return;
        }
        mmorpg.fabric.motion.MotionSystem.ranged(sp, "bow"); // 2026-11-27 3인칭 몸: 당겨 바로 놓음
        ServerLevel level = sp.level();
        Vec3 head = sp.getEyePosition();
        Vec3 dir;
        LivingEntity target;
        double dist;
        if (forced != null) {
            // 눌러서 때린 몹: 몸 가운데 (키의 3/4) 쪽으로, 몸 겉까지
            Vec3 d = bodyPoint(forced).subtract(head);
            double len = d.length();
            dir = len > 1e-6 ? d.scale(1 / len) : sp.getViewVector(1F);
            target = forced;
            dist = Math.max(0.5, len - 0.3);
        } else {
            Aim a = aimTarget(sp, range, cfg.numOr("aimAssist", 0));
            target = a.target();
            dist = a.dist();
            dir = a.dir();
        }
        // 0.28.0 관통 (궁수 정조준): 화살이 첫 대상에서 멈추지 않고 사거리 끝 (막힌 블록) 까지 — 길 위의 적은 화살이 닿는 틱에
        double pierce = rangedPierce(sp, w);
        double drawn = dist;
        if (pierce > 0) drawn = Math.max(dist, mmorpg.fabric.skill.Kit.rayDist(level, head, dir, range));
        Path path = arrowPath(head, dir, drawn);
        Shot shot = arrowShot(path.length());
        Fx.sound(level, head, SoundEvents.ARROW_SHOOT, 1.1, 0.8);
        int ticks = Math.max(1, (int) Math.round(shot.life() * 20));
        double[][] prevLook = Fx.pushLook(mmorpg.fabric.motion.SwingLook.shotColors(sp, w)); // 0.41.0 평타 강화 모습 (화살 색)
        try {
            Fx.arrowFx(level, path, shot, w);
        } finally {
            Fx.popLook(prevLook);
        }
        if (target != null) {
            LivingEntity t = target;
            int tt = pierce > 0 ? Math.max(1, (int) Math.round(ticks * Math.min(1, dist / Math.max(0.5, drawn)))) : ticks;
            Path tp = pierce > 0 ? arrowPath(head, dir, dist) : path;
            Tasks.later(tt, () -> rangedHit(sp, t, w, tp));
        }
        if (pierce > 0) {
            for (mmorpg.fabric.skill.Kit.LineHit lh : mmorpg.fabric.skill.Kit.lineHits(sp, head, dir, drawn, pierce)) {
                LivingEntity e = lh.e();
                if (e == target || isTalkable(e)) continue;
                double d = Math.max(0.5, lh.t());
                Path ep = arrowPath(head, dir, d);
                int et = Math.max(1, (int) Math.round(ticks * Math.min(1, d / Math.max(0.5, drawn))));
                Tasks.later(et, () -> rangedHit(sp, e, w, ep));
            }
        }
        rangedFired(sp, w, target, path.from(), dir, dist);
    }

    /**
     * 0.28.0 덧쏘기 (궁수 바람 타기의 두 번째 화살): 지금 손에서 대상의 몸 가운데로 활 화살 한 발 더 — 평타와 같은 피해 (치명타 · 더한 피해 · 맞힘 훅까지 평타 그대로).
     * 쏜 틱 (화살 수명) 뒤에 맞음. 대상이 없거나 사라졌으면 쏘지 않음 — 들어갈 틱 (쏘지 않으면 -1)
     */
    public static int extraArrow(ServerPlayer sp, LivingEntity target, Weapon w) {
        return extraArrow(sp, target, w, 1);
    }

    /** 0.31.0 덧쏘기 — 피해 × ratio (바람 타기 강화: 1 → 1.5) */
    public static int extraArrow(ServerPlayer sp, LivingEntity target, Weapon w, double ratio) {
        if (sp.isRemoved() || target == null || target.isRemoved() || !target.isAlive() || w == null || target.level() != sp.level()) return -1;
        Vec3 head = sp.getEyePosition();
        Vec3 d = bodyPoint(target).subtract(head);
        double len = d.length();
        Vec3 dir = len > 1e-6 ? d.scale(1 / len) : sp.getViewVector(1F);
        Path path = arrowPath(head, dir, Math.max(0.5, len - 0.3));
        Shot shot = arrowShot(path.length());
        Fx.sound(sp.level(), head, SoundEvents.ARROW_SHOOT, 1.3, 0.6);
        double[][] prevLook = Fx.pushLook(mmorpg.fabric.motion.SwingLook.shotColors(sp, w)); // 0.41.0 평타 강화 모습
        try {
            Fx.arrowFx(sp.level(), path, shot, w);
        } finally {
            Fx.popLook(prevLook);
        }
        int ticks = Math.max(1, (int) Math.round(shot.life() * 20));
        Tasks.later(ticks, () -> landExtra(sp, target, w, path, 2, ratio));
        return ticks;
    }

    /**
     * 0.30.0 덧쏘기가 닿음: 대상이 아직 무적 시간 (바닐라 — 앞 화살 · 다른 피해 뒤 10틱) 이면 끝날 때까지 미룸 (두 번까지). 두 번째 화살은 첫 화살과 꼭 10틱
     * 차이라 틱 순서에 따라 무적 시간에 막혀 버려질 수 있었음 (게임 시험 — 바람 타기 두 발 중 한 발만 들어감)
     */
    private static void landExtra(ServerPlayer sp, LivingEntity target, Weapon w, Path path, int retry, double ratio) {
        int wait = target.damageCooldownTime - 10;
        if (wait > 0 && retry > 0 && !target.isRemoved() && target.isAlive()) {
            Tasks.later(wait, () -> landExtra(sp, target, w, path, retry - 1, ratio));
            return;
        }
        rangedHit(sp, target, w, path, ratio);
    }

    /**
     * 2026-11-07 정령 궁수 와일드 헌트의 늑대 정령이 물어뜯음: 평타 피해 × ratio (치명타 · 더한 피해 · 맞힘 훅까지 평타 그대로 — 화살 그림 · 맞은 자리 그림 없이, 그림은
     * 늑대가 냄). 대상이 아직 무적 시간 (앞 화살 뒤 10틱) 이면 끝날 때까지 미룸 (두 번까지 — 덧쏘기와 같음). 물어뜯는 동안은 {@link #bonusHitting()} (맞힘 훅이 다시
     * 물어뜯게 하지 않게)
     */
    public static void bonusHit(ServerPlayer sp, LivingEntity target, Weapon w, double ratio) {
        landBonusHit(sp, target, w, 2, ratio);
    }

    private static boolean bonusHitting;

    /** 지금 들어가는 평타 피해가 늑대 정령의 물어뜯기인지 (맞힘 훅에서) */
    public static boolean bonusHitting() {
        return bonusHitting;
    }

    private static void landBonusHit(ServerPlayer sp, LivingEntity target, Weapon w, int retry, double ratio) {
        if (sp.isRemoved() || target.isRemoved() || !target.isAlive()) return;
        int wait = target.damageCooldownTime - 10;
        if (wait > 0 && retry > 0) {
            Tasks.later(wait, () -> landBonusHit(sp, target, w, retry - 1, ratio));
            return;
        }
        bonusHitting = true;
        try {
            rangedHit(sp, target, w, null, ratio);
        } finally {
            bonusHitting = false;
        }
    }

    /** 원거리 명중 (combat.js rangedHit): 활 = 공격 피해 (방어구 적용), 완드 = 마법 피해 (방어 무시) */
    static void rangedHit(ServerPlayer sp, LivingEntity target, Weapon w, Path path) {
        rangedHit(sp, target, w, path, 1);
    }

    /** 같은 것 — 피해 × ratio (0.31.0 덧쏘기 강화) */
    static void rangedHit(ServerPlayer sp, LivingEntity target, Weapon w, Path path, double ratio) {
        if (sp.isRemoved() || target.isRemoved() || !target.isAlive()) return;
        ServerLevel level = sp.level();
        // 0.41.0 평타 강화 모습: 맞기 전에 색을 정함 (마지막 번이면 맞은 뒤 평타 강화가 끝나도 맞은 자리는 그 색)
        double[][] look = mmorpg.fabric.motion.SwingLook.shotColors(sp, w);
        double dmg = w.damage() * powerOf(sp, w) * basicMultOf(sp, w) * rangedMultOf(sp, w, target) * (ratio > 0 ? ratio : 1); // 0.28.0 직업 특성 (궁수 호흡) · 0.51.0 난사
        boolean crit = rollCrit(sp, w, target);
        if (crit) dmg *= critMultOf(sp, w);
        WeaponBonus bonus = weaponBonus(sp, target, w, dmg);
        if (bonus != null) dmg += bonus.add();
        mark(target, sp, crit, w, false, bonus);
        DamageSource src = w.type().equals("bow") ? sp.damageSources().playerAttack(sp) : sp.damageSources().indirectMagic(sp, sp);
        boolean hurt = target.level() instanceof ServerLevel tl && target.hurtServer(tl, src, (float) dmg);
        if (!hurt) {
            MARKS.remove(key(target, sp));
            return;
        }
        if (bonusHitting) return; // 2026-11-07 늑대 정령의 물어뜯기: 맞은 자리 그림 · 소리는 늑대가
        double[][] prevLook = Fx.pushLook(look);
        try {
            // 2026-11-26 사용자 "피격시 나오는 이펙트를 지워" (평타): 맞은 자리 그림 (활 불꽃 · 완드 번쩍임 · 바닐라 crit) 은 Slash.hitFx 가 켜졌을 때만 — 소리는 그대로
            if (path != null) {
                if (Slash.hitFx()) Fx.arrowImpact(level, path.aim(), path.dir(), w);
                Fx.sound(level, path.aim(), SoundEvents.ARROW_HIT, 1.0, 0.7);
            } else {
                Vec3 at = target.getEyePosition();
                if (Slash.hitFx()) Fx.wandImpact(level, at, w);
                Fx.sound(level, at, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6, 0.5);
            }
        } finally {
            Fx.popLook(prevLook);
        }
    }

    private record Cast(Weapon w, long start, LivingEntity forced, double spin) {}

    /** 완드 시전: 매 틱 플레이어를 따라가며 마법진이 한 단계씩 그려짐. 손의 완드를 바꾸거나 쓰러지면 취소 */
    static void startWandCast(ServerPlayer sp, Weapon w, LivingEntity forced) {
        Cast cast = new Cast(w, Tasks.now(), forced, sp.getRandom().nextDouble() * 360);
        CASTING.put(sp.getUUID(), cast);
        Fx.sound(sp.level(), sp.getEyePosition(), SoundEvents.ENCHANTMENT_TABLE_USE, 1.3, 0.8);
        castStep(sp, cast);
    }

    private static void castStep(ServerPlayer sp, Cast cast) {
        if (CASTING.get(sp.getUUID()) != cast) return;
        Weapon held = weaponOf(sp.getMainHandItem());
        if (sp.isRemoved() || !sp.isAlive() || held == null || !held.id().equals(cast.w().id())) {
            CASTING.remove(sp.getUUID());
            return;
        }
        long t = Tasks.now() - cast.start();
        double castTicks = WAND.num("castTicks");
        if (t >= castTicks) {
            CASTING.remove(sp.getUUID());
            fireWand(sp, cast);
            return;
        }
        Vec3[] c = circleAt(sp);
        double[][] prevLook = Fx.pushLook(mmorpg.fabric.motion.SwingLook.shotColors(sp, cast.w())); // 0.41.0 평타 강화 모습 (마법진 색)
        try {
            Fx.magicCircle(sp.level(), c[0], cast.w(), cast.spin() + t * WAND.obj("circle").num("spinPerTick"), (t + 1) / castTicks);
        } finally {
            Fx.popLook(prevLook);
        }
        Tasks.later(1, () -> castStep(sp, cast));
    }

    /** 시전 완료: 마법진이 번쩍이고 가운데서 대상까지 궤적 + 마법 피해 */
    private static void fireWand(ServerPlayer sp, Cast cast) {
        ServerLevel level = sp.level();
        Vec3[] c = circleAt(sp);
        Vec3 from = c[0];
        Vec3 head = c[2];
        LivingEntity target;
        Vec3 aim;
        double range = WAND.num("range") + rangedRange(sp, cast.w()); // 0.28.0 마나 과부하: 사거리 +
        LivingEntity f = cast.forced();
        Vec3 fp = f != null && f.isAlive() && !f.isRemoved() && f.level() == level ? bodyPoint(f) : null;
        if (fp != null && fp.distanceTo(head) <= range + 2) {
            Vec3 d = fp.subtract(head);
            target = f;
            aim = head.add(d.normalize().scale(Math.max(0.5, d.length() - 0.3)));
        } else {
            // 다 그려진 순간 바라보는 대상 (시전 중에 조준을 옮길 수 있음)
            Aim a = aimTarget(sp, range, WAND.numOr("aimAssist", 0));
            target = a.target();
            aim = head.add(a.dir().scale(a.dist()));
        }
        // 0.28.0 관통 광선 (마나 과부하): 사거리 끝 (막힌 블록) 까지 — 광선 위의 적을 모두 (한 번에)
        double pierce = rangedPierce(sp, cast.w());
        Vec3 dir = aim.subtract(head);
        double dist = dir.length();
        dir = dist > 1e-6 ? dir.scale(1 / dist) : sp.getViewVector(1F);
        Vec3 end = aim;
        if (pierce > 0) end = head.add(dir.scale(Math.max(dist, mmorpg.fabric.skill.Kit.rayDist(level, head, dir, range))));
        double[][] prevLook = Fx.pushLook(mmorpg.fabric.motion.SwingLook.shotColors(sp, cast.w())); // 0.41.0 평타 강화 모습 (광선 색)
        try {
            Fx.circleFlash(level, from, cast.w(), cast.spin() + WAND.num("castTicks") * WAND.obj("circle").num("spinPerTick"));
            Fx.wandBeam(level, from, end, cast.w());
        } finally {
            Fx.popLook(prevLook);
        }
        Fx.sound(level, head, SoundEvents.EVOKER_CAST_SPELL, 1.5, 0.6);
        if (target != null) rangedHit(sp, target, cast.w(), null);
        if (pierce > 0) {
            for (mmorpg.fabric.skill.Kit.LineHit lh : mmorpg.fabric.skill.Kit.lineHits(sp, head, dir, end.distanceTo(head), pierce)) {
                if (lh.e() != target && !isTalkable(lh.e())) rangedHit(sp, lh.e(), cast.w(), null);
            }
        }
        rangedFired(sp, cast.w(), target, from, dir, pierce > 0 ? end.distanceTo(head) : dist);
    }

    /** 마법진 자리: 눈앞 · 완드를 든 오른손 쪽 · 조금 아래 → {자리, 바라보는 방향, 머리} */
    public static Vec3[] circleAt(ServerPlayer sp) {
        Vec3 head = sp.getEyePosition();
        Vec3 dir = sp.getViewVector(1F);
        Vec3 right = Fx.basis(dir)[0];
        Obj c = WAND.obj("circle");
        Vec3 at = head.add(dir.scale(c.num("dist"))).add(right.scale(c.num("side"))).add(0, -c.num("drop"), 0);
        return new Vec3[] {at, dir, head};
    }

    // ------------------------------------------------------------ 조준 (combat.js aimTarget · assistTarget)

    /** 맞힐 대상 (없으면 null), 머리에서 잰 연출 거리, 방향 */
    public record Aim(LivingEntity target, double dist, Vec3 dir) {}

    /** 바라보는 쪽 사거리 안의 가장 가까운 대상 (블록 뒤는 안 됨), 없으면 시선 가까이의 몹 (조준 보정 assistDeg 도) */
    public static Aim aimTarget(ServerPlayer sp, double range, double assistDeg) {
        Vec3 head = sp.getEyePosition();
        Vec3 view = sp.getViewVector(1F);
        Entity mount = sp.getVehicle();
        Vec3 end = head.add(view.scale(range));
        BlockHitResult bh = sp.level().clip(new ClipContext(head, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        double blockDist = bh.getType() == HitResult.Type.MISS ? range : head.distanceTo(bh.getLocation());
        AABB box = sp.getBoundingBox().expandTowards(view.scale(range)).inflate(1.0);
        EntityHitResult eh = ProjectileUtil.getEntityHitResult(sp, head, end, box, e -> e != mount && aimable(sp, e), range * range);
        LivingEntity target = null;
        double dist = Math.min(range, blockDist);
        if (eh != null && eh.getEntity() instanceof LivingEntity le) {
            double d = head.distanceTo(eh.getLocation());
            if (d <= blockDist + 0.25) {
                target = le;
                dist = Math.min(Math.min(range, d), blockDist);
            }
        }
        if (target == null && assistDeg > 0) {
            Aim a = assist(sp, range, assistDeg, x -> x != mount && assistable(sp, x));
            if (a != null) return a;
        }
        return new Aim(target, dist, view);
    }

    /** 바로 겨눌 수 있는 것: 살아 있는 생명체 (갑옷 거치대 제외, 다른 플레이어는 결투 상대만 — 아니면 지나가 뒤의 몹을 맞힘) */
    public static boolean aimable(ServerPlayer sp, Entity e) {
        if (!(e instanceof LivingEntity le) || e == sp || !le.isAlive() || e.isSpectator() || !e.isPickable()) return false;
        if (e instanceof Player p) return mmorpg.fabric.skill.Kit.duelPartner.test(sp, p);
        return !(e instanceof ArmorStand);
    }

    /** 조준 보정 대상: 주민 · 골렘 · 길들인 동물 · 플레이어 제외 */
    public static boolean assistable(ServerPlayer sp, LivingEntity e) {
        if (!aimable(sp, e) || isTalkable(e) || e instanceof IronGolem || e instanceof SnowGolem) return false;
        return !(e instanceof OwnableEntity o && o.getOwnerReference() != null);
    }

    /**
     * 조준 보정 (combat.js assistTarget): 시선에서 deg 도 안 (가까우면 옆으로 1칸 안) 의 대상 (ok) 중 가장 가운데에 가까운 것 (벽 뒤 제외).
     * 없으면 null. 스킬은 ok 에 맞힐 수 있는 대상 (Kit.canHit) 을 줌
     */
    public static Aim assist(ServerPlayer sp, double range, double deg, Predicate<LivingEntity> ok) {
        Vec3 head = sp.getEyePosition();
        Vec3 view = sp.getViewVector(1F);
        double cosMax = Math.cos(Math.toRadians(deg));
        AABB box = new AABB(head, head).inflate(range + 1.5);
        record Cand(LivingEntity e, Vec3 p, double len, Vec3 d, double score) {}
        List<Cand> cands = new ArrayList<>();
        for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, box, ok)) {
            Vec3 p = bodyToward(e, head, view);
            Vec3 d = p.subtract(head);
            double len = d.length();
            if (len > range + 0.5 || len < 0.3) continue;
            double c = d.dot(view) / len;
            if (c <= 0) continue;
            double lateral = Math.sqrt(Math.max(0, 1 - c * c)) * len;
            if (c < cosMax && lateral > 1.0 + bodyPad(e)) continue;
            cands.add(new Cand(e, p, len, d, Math.toDegrees(Math.acos(Math.min(1, c))) + len * 0.15));
        }
        cands.sort(Comparator.comparingDouble(Cand::score));
        for (int i = 0; i < Math.min(6, cands.size()); i++) {
            Cand c = cands.get(i);
            if (lineOfSight(sp, head, c.p())) return new Aim(c.e(), Math.max(0.5, c.len() - 0.3), c.d().normalize());
        }
        return null;
    }

    /** from 에서 to 까지 막는 블록이 없는지 (풀 · 꽃 · 물은 통과) */
    public static boolean lineOfSight(ServerPlayer sp, Vec3 from, Vec3 to) {
        double len = to.distanceTo(from);
        if (len < 0.3) return true;
        BlockHitResult hit = sp.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        return hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceTo(from) >= len - 0.35;
    }

    /** 몸 가운데 (발과 눈 사이 3/4) */
    public static Vec3 bodyPoint(Entity e) {
        return new Vec3(e.getX(), e.getY() + (e.getEyeY() - e.getY()) * 0.75, e.getZ());
    }

    /** 보통 몹보다 넓은 만큼 (가로 반폭 − 0.4 — 큰 몸은 몸 가장자리가 범위에 걸쳐도 맞음) */
    public static double bodyPad(Entity e) {
        return Math.max(0, e.getBbWidth() / 2 - 0.4);
    }

    /**
     * 스킬이 겨누는 몸의 세로 범위 {아래, 위} (combat.js bodySpan): 보통 몹은 몸 가운데 한 점,
     * 키가 2칸 넘는 몸 (보스 · 엔더맨 등) 은 발 1.28칸 위부터 머리 0.72칸 아래까지 (세로 선분)
     */
    public static double[] bodySpan(Entity e) {
        if (e.getBbHeight() > 2) return new double[] {e.getY() + 1.28, e.getY() + e.getBbHeight() - 0.72};
        double y = bodyPoint(e).y;
        return new double[] {y, y};
    }

    /** 직선 (from → 단위 방향 d) 에 가장 가까운 몸 위의 점 (키 2칸 넘는 몸은 세로 선분) */
    public static Vec3 bodyToward(Entity e, Vec3 from, Vec3 d) {
        double[] span = bodySpan(e);
        double lo = span[0];
        double hi = span[1];
        if (hi - lo < 1e-6) return new Vec3(e.getX(), lo, e.getZ());
        double wx = from.x - e.getX();
        double wz = from.z - e.getZ();
        double dw = d.x * wx + d.y * from.y + d.z * wz;
        double den = 1 - d.y * d.y;
        double s = den > 1e-6 ? (from.y - d.y * dw) / den : (lo + hi) / 2;
        return new Vec3(e.getX(), Math.max(lo, Math.min(hi, s)), e.getZ());
    }

    // ------------------------------------------------------------ 활 빛줄기 모양 (combat.js SHOT · arrowPath · arrowShot)

    public record Path(Vec3 from, Vec3 aim, Vec3 dir, double length) {}

    public record Shot(double half, double life, double speed) {}

    /** 활을 든 오른손 아래쪽에서 나와 조준점 (머리에서 dist 칸) 에 닿는 경로 */
    public static Path arrowPath(Vec3 head, Vec3 dir, double dist) {
        Vec3 right = Fx.basis(dir)[0];
        double k = Math.min(1, Math.max(0.15, dist / 1.5));
        Vec3 from = head.add(dir.scale(0.6 * k)).add(right.scale(0.28 * k)).add(0, -0.22 * k, 0);
        Vec3 aim = head.add(dir.scale(dist));
        Vec3 d = aim.subtract(from);
        double len = d.length();
        return new Path(from, aim, len > 1e-6 ? d.scale(1 / len) : dir, len);
    }

    /** 빛줄기 크기 · 수명 · 속도 (앞끝이 수명이 끝날 때 조준점에 닿음) */
    public static Shot arrowShot(double pathLength) {
        double half = Math.min(1.1, pathLength * 0.35);
        double travel = Math.max(0, pathLength - 2 * half);
        double life = Math.max(0.05, travel / BOW.num("arrowSpeed"));
        return new Shot(half, life, travel / life);
    }
}
