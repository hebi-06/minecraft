package mmorpg.fabric.boss;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2026-12-26 싸움터의 폭풍 (크라켄 덧붙임 — 사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘" · 카드 "싸움터 연출도"): 싸우는 사람에게만 비 · 천둥 하늘.
 * 바닐라 날씨 패킷 (ClientboundGameEventPacket — 비 시작 · 비 세기 · 천둥 세기) 을 그 사람에게만 보냄 → 모드 · 모드 없는 클라이언트 모두. 세계의 날씨는 그대로
 * (다른 곳 사람은 맑은 그대로). {@link #release} 가 세계의 날씨로 되돌림 (비가 오지 않으면 비 그침 + 세기 0).
 * <p>바닐라 서버는 날씨가 바뀔 때만 세기 패킷을 보내므로 (맑은 날은 보내지 않음) 우리 비가 남음 — 그래도 덧붙임이 20틱마다 다시 보냄.
 * 비 줄기 · 빗방울은 그 자리의 바이옴이 비가 오는 곳일 때만 보이고, 하늘이 어두워지는 것은 어디서나.
 */
public final class BossRain {
    private BossRain() {}

    /** 사람 → 마지막으로 보낸 (비, 천둥) */
    private static final Map<UUID, float[]> SENT = new ConcurrentHashMap<>();

    /** 이 사람에게 비 rain · 천둥 thunder (0 ~ 1) — 처음이면 비 시작 */
    public static void show(ServerPlayer p, double rain, double thunder) {
        if (p == null || p.hasDisconnected()) return;
        float r = (float) Math.max(0, Math.min(1, rain));
        float t = (float) Math.max(0, Math.min(1, thunder));
        float[] last = SENT.get(p.getUUID());
        if (last == null) p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.START_RAINING, 0F));
        p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, r));
        p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, t));
        SENT.put(p.getUUID(), new float[] {r, t});
    }

    /** 우리가 비를 보낸 사람인지 */
    public static boolean showing(ServerPlayer p) {
        return p != null && SENT.containsKey(p.getUUID());
    }

    /** 세계의 날씨로 되돌림 (우리 비를 보낸 사람만) */
    public static void release(ServerPlayer p) {
        if (p == null || SENT.remove(p.getUUID()) == null || p.hasDisconnected()) return;
        ServerLevel level = p.level();
        if (level.isRaining()) {
            p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.START_RAINING, 0F));
        } else {
            p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.STOP_RAINING, 0F));
        }
        p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, level.getRainLevel(1F)));
        p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, level.getThunderLevel(1F)));
    }
}
