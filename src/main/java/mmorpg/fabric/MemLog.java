package mmorpg.fabric;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * 2026-12-25 게임 시험 서버의 메모리 기록 (CI 51804360400 · 51807662118 — 팔라딘 · 다크 나이트 새 스킬셋 뒤 4분쯤에 힙 4GB 가 참): 30초마다 쓴 힙 · 기다리는 일 · 떠 있는
 * 효과 · 잡아 둔 타격 칸 · 사람 · 엔티티 수를 한 줄 ([memlog]). 게임 시험 서버 (-Dmmorpg.memlog) 에서만
 */
public final class MemLog {
    private MemLog() {}

    static void init() {
        if (!Boolean.getBoolean("mmorpg.memlog")) return;
        ServerTickEvents.END_SERVER_TICK.register(MemLog::tick);
    }

    private static void tick(MinecraftServer server) {
        long now = Tasks.now();
        if (now % 600 != 0) return;
        Runtime rt = Runtime.getRuntime();
        long used = (rt.totalMemory() - rt.freeMemory()) >> 20;
        int entities = 0;
        for (ServerLevel level : server.getAllLevels()) {
            for (var ignored : level.getAllEntities()) entities++;
        }
        Mmorpg.LOG.info("[memlog] tick {} heap {}MB / {}MB · tasks {} · vfx {} · reserved {} · players {} · entities {}", now, used, rt.maxMemory() >> 20,
                Tasks.pending(), mmorpg.fabric.vfx.Vfx.active(), mmorpg.fabric.skill.Kit.reservedHits(), server.getPlayerList().getPlayerCount(), entities);
    }
}
