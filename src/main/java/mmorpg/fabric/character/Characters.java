package mmorpg.fabric.character;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;

/**
 * 2026-12-24 캐릭터 여러 개 (사용자 "처음 들어왔을떄 바로 서버로 들어가는게 아니라 캐릭터를 여러개 키울수 있게 하고 싶음"). 지금 캐릭터 칸 (접속마다 — 1번 캐릭터 = 예전
 * 그대로) · 룬 주인 열쇠 ({@link #key}: 1번 = UUID · 그 뒤 = UUID#칸).
 */
public final class Characters {
    private Characters() {}

    /** 지금 캐릭터 칸 (UUID → 칸 — 없으면 1) */
    static final Map<UUID, Integer> CURRENT = new HashMap<>();

    /** 지금 캐릭터 칸 (1부터 — 고르지 않은 새 몸 · 모르면 1) */
    public static int slot(ServerPlayer sp) {
        Integer s = sp == null ? null : CURRENT.get(sp.getUUID());
        return s == null || s < 1 ? 1 : s;
    }

    /** 룬 주인 열쇠: 1번 캐릭터 = UUID (예전 룬과 같음) · 그 뒤 = UUID#칸 */
    public static String key(ServerPlayer sp) {
        int s = slot(sp);
        return s <= 1 ? sp.getUUID().toString() : sp.getUUID() + "#" + s;
    }

    /** 룬 주인 이름 ("홍길동" · "홍길동 (2번 캐릭터)") */
    public static String label(ServerPlayer sp) {
        int s = slot(sp);
        String n = sp.getName().getString();
        return s <= 1 ? n : n + " (" + s + "번 캐릭터)";
    }
}
