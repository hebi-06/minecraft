package mmorpg.fabric.test;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * 시험용 과녁 (쓰러지지 않는 몹): 최대 체력은 바닐라 상한 (1024) 이라 센 스킬 한 번에도 쓰러질 수 있어서,
 * 맞을 때마다 받은 피해를 더해 두고 체력을 다시 가득 채움 (쓰러질 피해도 막고 채움). 이름표 mmorpg_test_dummy.
 */
final class TestDummies {
    private TestDummies() {}

    static final String TAG = "mmorpg_test_dummy";
    static final float HP = 1024F;
    private static final Map<UUID, Double> DEALT = new ConcurrentHashMap<>();
    /** 0.50.0 때린 이가 있는 피해만 (벽 속 숨막힘 · 떨어짐 등 주변 피해 빼고 — 직업 시간 시험이 스킬의 타격 틱만 재게) */
    private static final Map<UUID, Double> BY = new ConcurrentHashMap<>();
    /** 2026-12-24 룬이 준 피해만 (Tasks.rune — 룬을 쓰는 동안 · 뒤에 나가는 타격도) — 직업 : 룬 몫 재기 (RpgBalanceProbe) */
    private static final Map<UUID, Double> RUNE = new ConcurrentHashMap<>();
    /** 2026-12-25 때린 사람마다 (과녁|때린 이 — 여러 직업을 한 번에 재는 RpgJobBalanceProbe: 다른 자리의 범위 · 소환이 섞이지 않게) */
    private static final Map<String, Double> FROM = new ConcurrentHashMap<>();
    private static final Map<String, Double> RUNE_FROM = new ConcurrentHashMap<>();
    /** 직업 스킬 (Tasks.paint — 직업 스킬 · 태세 연출 동안, 룬이 아닌 것) */
    private static final Map<String, Double> JOB_FROM = new ConcurrentHashMap<>();
    private static boolean installed;

    /** 서버 스레드에서 한 번 (여러 번 불러도 됨) */
    static synchronized void install() {
        if (installed) return;
        installed = true;
        ServerLivingEntityEvents.AFTER_DAMAGE.register((e, source, base, taken, blocked) -> {
            if (!e.entityTags().contains(TAG)) return;
            DEALT.merge(e.getUUID(), (double) taken, Double::sum);
            if (source.getEntity() != null) BY.merge(e.getUUID(), (double) taken, Double::sum);
            if (mmorpg.fabric.Tasks.rune() != null) RUNE.merge(e.getUUID(), (double) taken, Double::sum);
            if (source.getEntity() != null) {
                String key = e.getUUID() + "|" + source.getEntity().getUUID();
                FROM.merge(key, (double) taken, Double::sum);
                if (mmorpg.fabric.Tasks.rune() != null) RUNE_FROM.merge(key, (double) taken, Double::sum);
                else if (mmorpg.fabric.Tasks.paint() != null) JOB_FROM.merge(key, (double) taken, Double::sum);
            }
            e.setHealth(e.getMaxHealth());
        });
        ServerLivingEntityEvents.ALLOW_DEATH.register((e, source, amount) -> {
            if (!e.entityTags().contains(TAG)) return true;
            e.setHealth(e.getMaxHealth()); // 이어서 AFTER_DAMAGE 가 이 피해를 더함
            return false;
        });
    }

    /** 과녁으로 만듦 (움직이지 않음 · 방어 0 · 체력 1024 · 쓰러지지 않음) */
    static <T extends Mob> T make(T m) {
        install();
        m.setNoAi(true);
        m.setSilent(true);
        m.setPersistenceRequired();
        m.getAttribute(Attributes.ARMOR).setBaseValue(0);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
        m.setHealth(HP);
        m.addTag(TAG);
        return m;
    }

    /** 이 과녁이 받은 피해 합 */
    static double dealt(LivingEntity e) {
        return DEALT.getOrDefault(e.getUUID(), 0.0);
    }

    /** 이 과녁이 때린 이가 있는 피해로 받은 합 (주변 피해 빼고) */
    static double dealtBy(LivingEntity e) {
        return BY.getOrDefault(e.getUUID(), 0.0);
    }

    /** 이 과녁이 룬에게 받은 합 */
    static double dealtByRune(LivingEntity e) {
        return RUNE.getOrDefault(e.getUUID(), 0.0);
    }

    /** 이 과녁이 attacker 에게 받은 합 */
    static double dealtFrom(LivingEntity e, net.minecraft.world.entity.Entity attacker) {
        return FROM.getOrDefault(e.getUUID() + "|" + attacker.getUUID(), 0.0);
    }

    /** 이 과녁이 attacker 의 룬에게 받은 합 */
    static double dealtByRuneFrom(LivingEntity e, net.minecraft.world.entity.Entity attacker) {
        return RUNE_FROM.getOrDefault(e.getUUID() + "|" + attacker.getUUID(), 0.0);
    }

    /** 이 과녁이 attacker 의 직업 스킬 (Tasks.paint) 에게 받은 합 */
    static double dealtByJobFrom(LivingEntity e, net.minecraft.world.entity.Entity attacker) {
        return JOB_FROM.getOrDefault(e.getUUID() + "|" + attacker.getUUID(), 0.0);
    }

    static void reset() {
        DEALT.clear();
        BY.clear();
        RUNE.clear();
        FROM.clear();
        RUNE_FROM.clear();
        JOB_FROM.clear();
    }
}
