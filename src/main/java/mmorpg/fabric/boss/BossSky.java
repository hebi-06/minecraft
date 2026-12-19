package mmorpg.fabric.boss;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import mmorpg.fabric.Mmorpg;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2026-12-19 싸움터의 하늘 시각 (신의 시험 이나에 — 사용자 카드 답 "밤으로": 벼락맞이 밤 · 번개가 잘 보이게): 싸움터 둘레 사람에게만 하늘 시각 패킷을
 * 보냄 (모드 · 모드 없는 클라이언트 모두 — 바닐라 시각 패킷). 세계의 시각은 그대로 (다른 곳 사람은 낮 그대로).
 * <p>서버는 1초마다 모두에게 세계 시각을 보내므로 보스 틱 (서버 틱 끝 — 그 보냄 뒤) 마다 다시 보냄. 싸움이 끝나면 보내지 않음 → 다음 세계 시각 (1초 안) 이 되돌림.
 * 시각 패킷의 모양은 판마다 다를 수 있어 반사로 찾음 (long 세계 시각 · long 하루 시각 · boolean 흐름) — 못 찾으면 한 번 로그를 남기고 아무것도 안 함.
 */
public final class BossSky {
    private BossSky() {}

    private static Constructor<?> ctor;
    /** −1 = 아직 · −2 = 못 씀 · 0 = (long, long, boolean) · 1 = (long, long) */
    private static int kind = -1;
    /** 시험: 보낸 수 */
    public static long sent;

    private static synchronized void init() {
        if (kind != -1) return;
        kind = -2;
        List<String> sigs = new ArrayList<>();
        try {
            Class<?> c = Class.forName("net.minecraft.network.protocol.game.ClientboundSetTimePacket");
            for (Constructor<?> k : c.getConstructors()) {
                Class<?>[] t = k.getParameterTypes();
                List<String> names = new ArrayList<>();
                for (Class<?> x : t) names.add(x.getSimpleName());
                sigs.add("(" + String.join(", ", names) + ")");
                if (t.length == 3 && t[0] == long.class && t[1] == long.class && t[2] == boolean.class) {
                    ctor = k;
                    kind = 0;
                } else if (t.length == 2 && t[0] == long.class && t[1] == long.class && kind != 0) {
                    ctor = k;
                    kind = 1;
                }
            }
        } catch (ClassNotFoundException | RuntimeException e) {
            sigs.add(e.toString());
        }
        Mmorpg.LOG.info("[mmorpg] boss sky: time packet {} {}", kind >= 0 ? "ok" : "missing", sigs);
    }

    /** p 에게 하루 시각 dayTime (0 = 아침 · 6000 = 낮 · 13000 = 저녁 · 18000 = 한밤) 의 하늘을 (흐르지 않게). 보냈으면 true */
    public static boolean show(ServerPlayer p, long dayTime) {
        if (p == null || p.isRemoved() || p.connection == null) return false;
        init();
        if (kind < 0) return false;
        try {
            long game = p.level().getGameTime();
            Object pk = kind == 0 ? ctor.newInstance(game, dayTime, false) : ctor.newInstance(game, dayTime);
            p.connection.send((Packet<?>) pk);
            sent++;
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] boss sky: {}", e.toString());
            kind = -2;
            return false;
        }
    }

    /** 쓸 수 있는지 (시험) */
    public static boolean available() {
        init();
        return kind >= 0;
    }
}
