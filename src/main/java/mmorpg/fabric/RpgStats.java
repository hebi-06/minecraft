package mmorpg.fabric;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import mmorpg.core.Stats;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerPlayer;

/**
 * 실제 스탯 (stats.js getStatsCached): (찍은 스탯 + 장비 보너스) × (1 + 룬 버프 비율), 반올림.
 * 장비 보너스 (입은 갑옷 — ArmorSystem 이 0.5초마다) · 룬 버프 (신체 강화 룬의 모든 스탯 +%) 는 저장하지 않음 (다시 계산 · 룬이 지움).
 */
public final class RpgStats {
    private RpgStats() {}

    /** 룬 버프 비율 (플레이어 → 0.2 = +20%) */
    private static final Map<UUID, Double> BUFFS = new HashMap<>();
    /** 장비 보너스 (플레이어 → {str, dex, int, vit}) */
    private static final Map<UUID, Map<String, Double>> BONUS = new HashMap<>();
    /** 2026-12-23 장착한 완드 · 홀의 마력 (core MagicWeapons — BONUS 의 마력에 이미 들어 있음, 직업 스킬 위력에서는 뺌) */
    private static final Map<UUID, Double> WEAPON_INT = new HashMap<>();

    static void init() {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            BUFFS.clear();
            BONUS.clear();
            WEAPON_INT.clear();
        });
    }

    static void forget(UUID id) {
        BUFFS.remove(id);
        BONUS.remove(id);
        WEAPON_INT.remove(id);
    }

    /** 2026-12-23 장착한 완드 · 홀의 마력 (없으면 0) */
    public static double weaponIntOf(ServerPlayer sp) {
        return WEAPON_INT.getOrDefault(sp.getUUID(), 0.0);
    }

    /** 2026-12-23 장착한 완드 · 홀의 마력을 적음 (ArmorSystem — setBonus 바로 앞) */
    public static void setWeaponInt(ServerPlayer sp, double v) {
        if (v > 0) WEAPON_INT.put(sp.getUUID(), v);
        else WEAPON_INT.remove(sp.getUUID());
    }

    /** 2026-12-23 장비 보너스에서 무기 마력 (완드 · 홀) 을 뺀 것 — 전투력 (무기 몫은 따로) · 직업 스킬 위력 */
    public static Map<String, Double> bonusNoWeapon(ServerPlayer sp) {
        double w = weaponIntOf(sp);
        if (!(w > 0)) return bonusOf(sp);
        Map<String, Double> b = new HashMap<>(bonusOf(sp));
        b.computeIfPresent("int", (k, v) -> Math.max(0, v - w));
        return b;
    }

    /**
     * 2026-12-23 직업 스킬 위력을 셀 스탯: 실제 스탯에서 무기 마력 (완드 · 홀 — 사용자 "완드에 공격력 말고 마력 깡스탯으로") 을 뺀 것. 검 공격력이 직업 스킬에 안 들어가는
     * 것과 같게 — 무기 마력은 마법 평타에만
     */
    public static Map<String, Double> skillStats(ServerPlayer sp) {
        if (!(weaponIntOf(sp) > 0)) return effective(sp);
        return Stats.effectiveStats(RpgData.of(sp).base(), bonusNoWeapon(sp), buffOf(sp));
    }

    /** 실제 스탯 {str, dex, int, vit, point, lvmax} — 무기 피해 · 최대 체력 · 룬 위력이 모두 이것 */
    public static Map<String, Double> effective(ServerPlayer sp) {
        return Stats.effectiveStats(RpgData.of(sp).base(), bonusOf(sp), buffOf(sp));
    }

    /** 룬 버프 비율 (없으면 0) */
    public static double buffOf(ServerPlayer sp) {
        return BUFFS.getOrDefault(sp.getUUID(), 0.0);
    }

    /** 장비 보너스 (없으면 빈 것) */
    public static Map<String, Double> bonusOf(ServerPlayer sp) {
        return BONUS.getOrDefault(sp.getUUID(), Map.of());
    }

    /**
     * 룬 버프를 바꿈 (stats.js setStatBuff — 0 이면 없앰). 바뀌었으면 최대 체력을 다시 계산 (늘면 그만큼 차고, 줄면 넘친 것만 깎임) 하고
     * 클라이언트 (스탯 창 · HUD) 에 보냄. 바뀌었는지
     */
    public static boolean setBuff(ServerPlayer sp, double pct) {
        double prev = buffOf(sp);
        double next = pct > 0 ? pct : 0;
        if (Math.abs(prev - next) < 1e-9) return false;
        if (next > 0) BUFFS.put(sp.getUUID(), next);
        else BUFFS.remove(sp.getUUID());
        if (!sp.isRemoved()) {
            RpgHealth.refreshMax(sp, false);
            RpgNet.sync(sp, false);
        }
        return true;
    }

    /**
     * 장비 보너스를 바꿈 (stats.js setStatBonus — 입은 갑옷). 바뀌었으면 최대 체력을 남은 비율 그대로 다시 계산 (체력 갑옷을 입고 벗어도
     * 체력이 차지 않게) 하고 클라이언트에 보냄. 바뀌었는지
     */
    public static boolean setBonus(ServerPlayer sp, Map<String, Double> bonus) {
        Map<String, Double> next = new HashMap<>();
        for (Map.Entry<String, Double> e : bonus.entrySet()) if (e.getValue() != null && e.getValue() > 0) next.put(e.getKey(), e.getValue());
        if (next.equals(bonusOf(sp))) return false;
        if (next.isEmpty()) BONUS.remove(sp.getUUID());
        else BONUS.put(sp.getUUID(), Map.copyOf(next));
        if (!sp.isRemoved()) {
            RpgHealth.refreshMax(sp, true);
            RpgNet.sync(sp, false);
        }
        return true;
    }
}
