package mmorpg.fabric;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/**
 * 2026-12-24 나감 (캐릭터 여러 개 — character.Characters): 우리 계통의 "나갔을 때" 정리 (파티 · 거래 · 연출 · 무대 · 기록 …) 를 한곳에 모음. 등록하면 Fabric 의
 * 나감 (DISCONNECT) 에도 걸리고, 캐릭터를 바꿀 때 (연결은 그대로 둔 채 설정 단계로 돌아감 — Fabric 은 그때 나감을 부르지 않음) {@link #fire} 로 같은 정리를 부름.
 */
public final class RpgLeave {
    private RpgLeave() {}

    private static final List<ServerPlayConnectionEvents.Disconnect> OURS = new ArrayList<>();

    /** 나감 정리를 등록 (Fabric DISCONNECT 와 캐릭터 바꾸기 둘 다) */
    public static void register(ServerPlayConnectionEvents.Disconnect cb) {
        OURS.add(cb);
        ServerPlayConnectionEvents.DISCONNECT.register(cb);
    }

    /** 캐릭터 바꾸기: 우리 정리만 부름 (몸을 세계에서 빼기 바로 전 — 진짜 나감과 같은 때) */
    public static void fire(ServerGamePacketListenerImpl handler, MinecraftServer server) {
        for (ServerPlayConnectionEvents.Disconnect cb : new ArrayList<>(OURS)) {
            try {
                cb.onPlayDisconnect(handler, server);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[leave] {}", cb, e);
            }
        }
    }

    /** 시험: 등록된 수 */
    public static int count() {
        return OURS.size();
    }
}
