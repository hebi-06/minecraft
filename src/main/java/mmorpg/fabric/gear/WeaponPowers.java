package mmorpg.fabric.gear;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.core.Jobs;
import mmorpg.core.Obj;
import mmorpg.core.Weapon;
import mmorpg.core.WeaponConcepts;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.job.ElementSystem;
import mmorpg.fabric.job.JobSystem;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import mmorpg.fabric.vfx.VfxKit;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-11 무기 컨셉: 초월 컨셉 무기의 특수 능력 (사용자 "초월급은 특수 능력이 존재함" — rules_more.json WEAPON_CONCEPTS.special).
 *
 * <p>레바테인 「종말의 불꽃」: 그 무기를 오른손에 들고 적을 맞힐 때마다 불씨가 하나 쌓인다 (최대 stacks · 마지막으로 쌓인 뒤 secs 초 — 한 틱의 여러 타격은 하나).
 * 불씨가 가득 찬 뒤의 타격이 폭발해 맞은 적 둘레 radius 칸의 적 (맞은 적도) 에게 그 타격 피해의 burst % 를 불 피해로 준다 (숫자는 불 색).
 * 폭발 피해는 불씨를 쌓지 않는다. 종류 (검 · 활 · 완드 …) 와 무관하게 평타 · 직업 스킬 · 룬 모두 쌓는다.
 *
 * <p>연출 (3D 효과 엔진 — 모드가 없어도 보임): 불씨마다 손 높이의 작은 불티 · 음이 올라가는 소리, 가득 차면 몸 둘레 불 고리, 폭발은 번쩍임 · 불 터짐 둘 ·
 * 폭발 범위 고리 둘 · 불티 · 튀는 검은 날 조각 · 땅에 남는 달궈진 금. 색은 무기의 모습 (검은 날 · 붉은 결) 에 맞춘 검붉은 불 (2026-12-12).
 * 화면 흔들림 없음.
 */
public final class WeaponPowers {
    private WeaponPowers() {}

    private static final class S {
        int embers;
        long until;
        long last = -1;
    }

    private static final Map<UUID, S> STATE = new ConcurrentHashMap<>();
    /** 폭발 피해를 주는 중 (그 피해가 다시 불씨를 쌓지 않게 — 서버 스레드만) */
    private static boolean bursting;

    // 2026-12-12 레바테인의 모습 (검은 날 · 붉게 달아오른 결 — 사용자 "레바테인 컨셉의 디자인 이런 느낌으로 할거임") 에 맞춘 색: 검붉은 불 · 달아오른 주황 · 번쩍임
    private static final double[] FIRE = {0.95, 0.12, 0.07};
    private static final double[] FLAME = {1.0, 0.42, 0.14};
    private static final double[] EMBER = {0.86, 0.09, 0.06};
    private static final double[] FLASH = {1.0, 0.66, 0.36};
    /** 폭발에 튀는 조각: 검은 날 조각 (흑요석 · 흑암) 과 달궈진 돌 */
    private static final String[] SHARDS = {"minecraft:obsidian", "minecraft:blackstone", "minecraft:magma_block", "minecraft:obsidian"};

    /** ArmorSystem.init */
    static void init() {
        DamageNumbers.HitHook hit = DamageNumbers.hitHook;
        DamageNumbers.hitHook = (a, v, d, c) -> {
            hit.hit(a, v, d, c);
            try {
                onHit(a, v, d);
            } catch (RuntimeException e) {
                mmorpg.fabric.Mmorpg.LOG.warn("[mmorpg] weapon power", e);
            }
        };
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATE.remove(handler.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATE.clear());
    }

    /** 지금 쌓인 불씨 (시간이 지났으면 0 — HUD · 시험) */
    public static int embers(ServerPlayer sp) {
        S s = sp == null ? null : STATE.get(sp.getUUID());
        return s == null || Tasks.now() >= s.until ? 0 : s.embers;
    }

    /** 시험: 불씨를 정함 */
    public static void setEmbers(ServerPlayer sp, int n, int ticks) {
        S s = STATE.computeIfAbsent(sp.getUUID(), k -> new S());
        s.embers = Math.max(0, n);
        s.until = Tasks.now() + ticks;
        s.last = -1;
    }

    /** 오른손에 든 무기의 특수 능력 규칙 (쓸 수 없는 무기 · 능력 없는 무기는 null) */
    static Obj specialOf(ServerPlayer sp) {
        Weapon w = WeaponData.concept(sp.getMainHandItem());
        WeaponConcepts.Concept c = WeaponConcepts.of(w);
        Obj rule = WeaponConcepts.special(c);
        if (rule == null || !RpgHealth.isRpgMode(sp) || !RpgCombat.lackOf(sp, w).isEmpty()) return null;
        return rule;
    }

    /** 맞힘 (DamageNumbers.hitHook — 맞은 것 · 실제로 깎인 체력) */
    static void onHit(ServerPlayer sp, LivingEntity victim, double dealt) {
        if (bursting || sp == null || victim == null || victim == sp || victim instanceof Player || !(dealt > 0)) return;
        Obj rule = specialOf(sp);
        if (rule == null) return;
        S s = STATE.computeIfAbsent(sp.getUUID(), k -> new S());
        long t = Tasks.now();
        if (s.last == t) return; // 한 틱의 여러 타격 (광역 스킬) 은 한 번만
        s.last = t;
        if (t >= s.until) s.embers = 0;
        int max = (int) Math.max(1, rule.numOr("stacks", 5));
        long hold = Math.round(rule.numOr("secs", 6) * 20);
        if (s.embers >= max) {
            s.embers = 0;
            s.until = 0;
            burst(sp, victim, dealt * rule.numOr("burst", 50) / 100, rule.numOr("radius", 3), rule.strOr("element", "fire"));
            return;
        }
        s.embers++;
        s.until = t + hold;
        emberFx(sp, s.embers, max);
    }

    /** 불씨 하나: 손 높이의 불티 (쌓일수록 많이) · 한 음씩 올라가는 소리, 가득 차면 몸 둘레 불 고리 */
    private static void emberFx(ServerPlayer sp, int n, int max) {
        if (!(sp.level() instanceof ServerLevel level)) return;
        Vec3 at = V.up(sp.position(), 1.1);
        SkillFx.sparks(level, at, n >= max ? FLAME : FIRE, 3 + n * 2, 2.2);
        SkillFx.play(level, "note.pling", at, 0.8 + 0.18 * n, 0.35);
        if (n >= max) {
            Vfx.Fx fx = Vfx.at(level, sp.position(), 14);
            VfxKit.ring(fx, sp.position(), 1.3, FLAME, 0, 10);
            SkillFx.play(level, "fire.ignite", at, 0.8, 0.7);
        }
    }

    /**
     * 폭발: 맞은 적 둘레의 적에게 불 피해 (한 틱 뒤 — 지금 들어가는 타격의 무적 시간과 겹치지 않게) · 불 터짐.
     * 원소 맥락을 불로 두고 넣어서 숫자가 불 색으로 뜨고 (DamageNumbers.ruleColor) 맞은 적에 불이 묻음 (다른 원소가 묻어 있으면 반응 — 위력은 직업 위력)
     */
    private static void burst(ServerPlayer sp, LivingEntity victim, double amount, double radius, String element) {
        if (!(victim.level() instanceof ServerLevel level) || !(amount > 0)) return;
        Vec3 center = V.up(victim.position(), Math.max(0.5, victim.getBbHeight() * 0.5));
        Vec3 ground = victim.position();
        // 불 터짐 (크기는 장비 큐브 터짐과 같은 자 — 1인칭 화면을 덮지 않게 지름 2.6칸까지): 번쩍임 → 터짐 둘 → 땅 고리 둘 (폭발 범위) → 불티 두 번 → 검은 날 조각 →
        // 달궈진 금 (1.5초)
        Vfx.Fx fx = Vfx.at(level, center, 40);
        VfxKit.glow(fx, center, 3.0, FLASH, 0.5, 7);
        VfxKit.burst(fx, center, 2.6, FIRE, 0);
        VfxKit.burst(fx, center, 1.5, FLAME, 2);
        VfxKit.ring(fx, ground, radius, FIRE, 0, 10);
        VfxKit.ring(fx, ground, radius * 0.6, FLAME, 2, 9);
        VfxKit.sparks(fx, center, FLAME, 16, 2.2, 0);
        VfxKit.sparks(fx, V.up(center, 0.5), FIRE, 10, 1.6, 4);
        VfxKit.rocks(fx, center, 7, 5.2, 0.3, SHARDS, 1);
        VfxKit.crack(fx, ground, radius * 1.3, EMBER, 1, 30);
        SkillFx.play(level, "random.explode", center, 1.25, 0.8);
        SkillFx.play(level, "mob.blaze.shoot", center, 0.7, 0.9);
        Tasks.later(1, () -> {
            if (sp.isRemoved() || sp.isDeadOrDying()) return;
            List<LivingEntity> hit = new ArrayList<>();
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius + 1))) {
                if (e instanceof Player || !Kit.canHit(sp, e) || e.position().distanceTo(ground) > radius + e.getBbWidth() * 0.5) continue;
                hit.add(e);
            }
            Jobs.Job job = JobSystem.job(sp);
            double power = job == null ? 0 : JobSystem.basePower(sp, job); // 2026-12-24 직업 몫 배율 없이 (무기 능력)
            bursting = true;
            try {
                ElementSystem.with(element, power, true, () -> {
                    for (LivingEntity e : hit) {
                        int cd = e.damageCooldownTime;
                        e.damageCooldownTime = 0;
                        // 2026-12-12 그 타격 피해에는 공격 쪽 배율 (보스 · 일반 몬스터 피해 % — RpgCombat.pairMult 의 ArmorSystem.foeMult) 이 이미 들어 있다 →
                        // 폭발에 한 번 더 곱해지지 않게 미리 나눠 둠 (폭발 = 그 타격 피해의 burst % 그대로)
                        double base = amount / Math.max(1, ArmorSystem.foeMult(sp, e));
                        boolean ok = Kit.applySkillDamage(sp, e, base, false, Kit.Cause.MAGIC, DamageNumbers.Style.RUNE);
                        if (!e.isRemoved()) e.damageCooldownTime = Math.max(cd, 0);
                        if (ok) ElementSystem.onHit(sp, e);
                    }
                });
            } finally {
                bursting = false;
            }
        });
    }
}
