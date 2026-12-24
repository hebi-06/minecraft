package mmorpg.fabric.boss;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Map;
import mmorpg.fabric.Props;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2026-12-24 보스 재사용 대기는 사람마다 (사용자 "보스 잡았을때 10분 쿨이 돌잖아 그거 개인별로 돌게 해야 할듯 한명이 잡으면 계속 쿨타임이 돌고 있음"):
 * 예전엔 제단 하나에 하나 (Arena.Altar.cooldownUntil — 한 사람이 잡으면 모두 기다림) → 보상을 받은 사람에게만 BOSSES.&lt;키&gt;.cooldown 초 (기본 600).
 * 기다리는 사람은 도전할 수 없고, 남의 싸움에 들어가 도와도 그 싸움의 보상은 없음 (Bosses.celebrate). 키는 제단의 보스 키 (이야기 갈래도 같은 제단이면 같은 키).
 * 저장 = 플레이어 Props {@link #KEY} {보스 키: 끝나는 시각 (ms)} — 나갔다 들어와도 이어짐
 */
public final class BossCooldowns {
    private BossCooldowns() {}

    public static final String KEY = "rpg:boss_cd";

    /** 시험: 지금 시각 (ms) */
    public static java.util.function.LongSupplier clock = System::currentTimeMillis;

    private static JsonObject read(ServerPlayer p) {
        String raw = Props.get(p, KEY);
        if (raw == null || raw.isBlank()) return new JsonObject();
        try {
            return JsonParser.parseString(raw).getAsJsonObject();
        } catch (RuntimeException e) {
            return new JsonObject();
        }
    }

    /** 그 보스의 남은 재사용 대기 (초 — 없으면 0) */
    public static double leftSec(ServerPlayer p, String bossKey) {
        if (p == null || bossKey == null) return 0;
        JsonObject o = read(p);
        if (!o.has(bossKey)) return 0;
        try {
            return Math.max(0, (o.get(bossKey).getAsLong() - clock.getAsLong()) / 1000.0);
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** 잡은 사람의 재사용 대기 시작 (끝난 다른 보스 기록은 지움) */
    public static void start(ServerPlayer p, String bossKey, double sec) {
        if (p == null || bossKey == null || !(sec > 0)) return;
        long now = clock.getAsLong();
        JsonObject o = read(p);
        JsonObject out = new JsonObject();
        for (Map.Entry<String, com.google.gson.JsonElement> e : o.entrySet()) {
            try {
                if (e.getValue().getAsLong() > now) out.add(e.getKey(), e.getValue());
            } catch (RuntimeException ignored) {
                // 망가진 줄은 버림
            }
        }
        out.addProperty(bossKey, now + Math.round(sec * 1000));
        Props.set(p, KEY, out.toString());
    }

    /** 한 사람의 그 보스 (null = 모든 보스) 재사용 대기를 지움 */
    public static void clear(ServerPlayer p, String bossKey) {
        if (p == null) return;
        if (bossKey == null) {
            Props.set(p, KEY, "{}");
            return;
        }
        JsonObject o = read(p);
        if (o.remove(bossKey) != null) Props.set(p, KEY, o.toString());
    }

    /** 운영자 (제단 관리 · /boss cooldown): 접속한 모든 사람의 그 보스 재사용 대기를 지움 */
    public static void clearOnline(MinecraftServer server, String bossKey) {
        if (server == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) clear(p, bossKey);
    }
}
