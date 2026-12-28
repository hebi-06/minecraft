package mmorpg.fabric.duel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.UnitLevels;
import mmorpg.fabric.job.CommonSkills;
import mmorpg.fabric.job.JobSkills;
import mmorpg.fabric.rune.RuneCast;
import mmorpg.fabric.vanilla.VanillaBossBar;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;

/**
 * 2026-12-29 결투 준비 (사용자 "pvp 시작하면 자동으로 힐되고 쿨타임 초기화 시키고 상대방 hp도 뜨게 해주삼").
 * <ul>
 * <li>결투가 시작될 때 (결투장으로 옮길 때 · 3 2 1 뒤 시작할 때) 둘 다 체력 가득 · 불 · 해로운 효과 지움 · 직업 · 룬 · 공용 스킬 재사용 대기 지움 (스킬 칸 덮개 · 가방 쓸기도)</li>
 * <li>결투 전 상태 (체력 비율 · 재사용 대기) 를 적어 두고, 결투가 끝나 원래 자리로 돌아갈 때 되돌림 — 결투를 걸었다 바로 끝내 체력 · 재사용 대기를 채우는 꼼수
 * (보스 앞 등) 를 막음. 결투 동안 쓴 재사용 대기는 버리고, 결투 전의 것은 그 사이에도 흘러감</li>
 * <li>화면 위 상대 체력 막대 (보스 체력바와 같은 그림 — VanillaBossBar look {@link #LOOK}: 이름 · 채움 · 숫자 = 상대 레벨 단위), 3 2 1 부터 결투 끝까지</li>
 * </ul>
 */
public final class DuelPrep {
    private DuelPrep() {}

    /** 체력 막대 모양 (tools/vanilla_bossbar.py LOOKS — 한 줄 · 진홍) */
    public static final String LOOK = "rpg:duel";

    record Snap(float hpRatio, Map<String, long[]> job, Map<String, long[]> rune, long[] common) {}

    private static final Map<UUID, Snap> SNAPS = new HashMap<>();
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
    private static final Map<UUID, String> BAR_KEYS = new HashMap<>();

    // ------------------------------------------------------------ 결투 전 상태

    /** 결투 전 상태를 적어 둠 — 앞 결투에서 아직 돌아가지 않아 적어 둔 것이 있으면 그것을 둠 (결투를 이어 걸어 채우지 못하게) */
    static void save(ServerPlayer sp) {
        if (sp == null) return;
        SNAPS.computeIfAbsent(sp.getUUID(), k -> new Snap(sp.getHealth() / Math.max(1F, sp.getMaxHealth()), JobSkills.snapshot(sp), RuneCast.snapshot(sp),
                CommonSkills.snapshot(sp)));
    }

    /** 체력 가득 · 불 · 해로운 효과 · 재사용 대기 지움 */
    static void refresh(ServerPlayer sp) {
        if (sp == null || sp.isRemoved() || sp.isDeadOrDying()) return;
        JobSkills.resetCooldowns(sp);
        RuneCast.resetCooldowns(sp);
        CommonSkills.restore(sp, null);
        sp.clearFire();
        for (MobEffectInstance e : new ArrayList<>(sp.getActiveEffects())) {
            if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) sp.removeEffect(e.getEffect());
        }
        RpgHealth.healFull(sp);
    }

    /** 결투 전 상태로 (결투가 끝나 돌아갈 때) — 적어 둔 것이 없으면 아무것도 */
    static void restore(ServerPlayer sp) {
        if (sp == null) return;
        Snap s = SNAPS.remove(sp.getUUID());
        if (s == null || sp.isRemoved() || sp.isDeadOrDying()) return;
        sp.setHealth(Math.max(1F, Math.min(sp.getMaxHealth(), s.hpRatio() * sp.getMaxHealth())));
        JobSkills.restore(sp, s.job());
        RuneCast.restore(sp, s.rune());
        CommonSkills.restore(sp, s.common());
    }

    /** 시험: 적어 둔 결투 전 상태가 있는지 */
    public static boolean saved(UUID id) {
        return SNAPS.containsKey(id);
    }

    // ------------------------------------------------------------ 상대 체력 막대

    /** viewer 의 화면 위에 상대 체력 막대 */
    static void showBar(ServerPlayer viewer) {
        if (viewer == null || BARS.containsKey(viewer.getUUID())) return;
        ServerBossEvent e = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);
        e.setDarkenScreen(false);
        e.setPlayBossMusic(false);
        e.setCreateWorldFog(false);
        BARS.put(viewer.getUUID(), e);
        BAR_KEYS.remove(viewer.getUUID());
        update(viewer.level().getServer(), viewer.getUUID(), e);
        e.addPlayer(viewer);
    }

    /** 막대를 뗌 */
    static void hideBar(UUID id) {
        ServerBossEvent e = BARS.remove(id);
        BAR_KEYS.remove(id);
        if (e != null) e.removeAllPlayers();
    }

    /** 2틱마다 (DuelSystem): 상대 체력이 바뀌었으면 막대를 새로, 결투가 끝났으면 뗌 */
    static void barTick(MinecraftServer s) {
        for (Map.Entry<UUID, ServerBossEvent> en : new ArrayList<>(BARS.entrySet())) {
            if (Duels.of(en.getKey()) == null) {
                hideBar(en.getKey());
                continue;
            }
            update(s, en.getKey(), en.getValue());
        }
    }

    private static void update(MinecraftServer s, UUID viewer, ServerBossEvent e) {
        Duels.Duel d = Duels.of(viewer);
        if (d == null || s == null) return;
        ServerPlayer o = s.getPlayerList().getPlayer(d.partner());
        String name = d.partnerName();
        float hp = o == null ? 0F : Math.max(0F, o.getHealth());
        float max = o == null ? 1F : Math.max(1F, o.getMaxHealth());
        String key = UnitLevels.at(o, () -> VanillaBossBar.key(LOOK, name, null, hp, max));
        if (key.equals(BAR_KEYS.get(viewer))) return;
        BAR_KEYS.put(viewer, key);
        e.setName(UnitLevels.at(o, () -> VanillaBossBar.title(LOOK, name, null, hp, max)));
        e.setProgress(Math.max(0F, Math.min(1F, hp / max)));
    }

    /** 시험: 상대 체력 막대가 떠 있는지 · 막대 열쇠 (이름 | 남은 줄 | 채움 | 숫자) */
    public static String barKey(UUID viewer) {
        return BARS.containsKey(viewer) ? BAR_KEYS.getOrDefault(viewer, "") : null;
    }

    static void clearAll() {
        for (ServerBossEvent e : BARS.values()) e.removeAllPlayers();
        BARS.clear();
        BAR_KEYS.clear();
        SNAPS.clear();
    }
}
