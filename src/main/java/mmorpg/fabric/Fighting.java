package mmorpg.fabric;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.fabric.skill.Kit;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2027-01-02 싸우는 중인지 (사용자 "싸울때 플레이어가 메뉴창 들어가지는거릉 플레이어 쉬프트 우클릭 누르면 나오는거 싸유는 동안 안나오게 하고"): 보스 싸움 (도전한 파티) · 결투
 * (3 · 2 · 1 포함) · 무한의 탑 · 나를 노리는 몬스터가 있음 · 10초 안에 무엇인가를 맞힘 (몬스터 · 보스 · 결투 상대 · 허수아비) 이나 몬스터에게 맞음 · 5초 안에 다침.
 * 플레이어 창 (social.PlayerMenu) 이 봄.
 */
public final class Fighting {
    private Fighting() {}

    /** 마지막으로 맞힌 뒤 이만큼 (틱) 은 싸우는 중 */
    public static final int AFTER_HIT = 200;
    /** 무엇에든 다친 뒤 이만큼 (틱) 은 싸우는 중 (몬스터에게 맞은 것은 TheaterScenes.calm 이 10초) */
    public static final int AFTER_HURT = 100;
    private static final Map<UUID, Long> HIT_AT = new ConcurrentHashMap<>();

    static void init() {
        RpgLeave.register((handler, server) -> forget(handler.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> HIT_AT.clear());
    }

    /** 이 사람의 피해가 들어감 (DamageNumbers.feedback — 바닐라 피해 · 보스 엔진 모두) */
    static void hit(ServerPlayer attacker) {
        HIT_AT.put(attacker.getUUID(), Tasks.now());
    }

    public static boolean now(ServerPlayer sp) {
        if (sp == null) return false;
        UUID id = sp.getUUID();
        long now = Tasks.now();
        Long hit = HIT_AT.get(id);
        if (hit != null && now - hit < AFTER_HIT) return true;
        if (now - Kit.lastHurtTick(sp, null) < AFTER_HURT) return true;
        return mmorpg.fabric.duel.Duels.inDuel(id) || mmorpg.fabric.tower.TowerRun.fighting(sp) || !mmorpg.fabric.quest.TheaterScenes.calm(sp);
    }

    /** 나감 · 시험: 맞힌 기록을 지움 */
    public static void forget(UUID id) {
        HIT_AT.remove(id);
    }
}
