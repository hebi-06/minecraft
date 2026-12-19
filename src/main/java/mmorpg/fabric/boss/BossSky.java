package mmorpg.fabric.boss;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Tasks;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

/**
 * 2026-12-19 싸움터의 하늘 시각 (신의 시험 이나에 — 사용자 카드 답 "밤으로": 벼락맞이 밤 · 번개가 잘 보이게): 싸움터 둘레 사람에게만 밤 하늘을 보임
 * (모드 · 모드 없는 클라이언트 모두 — 바닐라 시각 패킷). 세계의 시각은 그대로 (다른 곳 사람은 낮 그대로).
 * <p>방법: 이 사람에게 가는 시각 패킷을 보내기 직전에 (VanillaPackets.rewrite → {@link #rewrite}) 하루 시각을 바꾸고 시계를 멈춘 새 패킷으로.
 * 26.3 의 시각 패킷은 (게임 틱, 시계마다 상태 Map) — 상태 레코드의 첫 long = 쌓인 틱 · 이름에 rate · speed 가 든 수 = 0 · paused 류 = true.
 * 옛 모양 (long, long, boolean) · (long, long) 이면 (게임 틱, 하루 시각, 안 흐름) 으로 새로 만듦. 판마다 모양이 다를 수 있어 반사로 읽음 —
 * 못 읽으면 한 번 로그를 남기고 아무것도 안 함.
 * <p>처음 · 끝: 서버가 시각 패킷을 언제 보내는지 (1초마다 · 바뀔 때만) 와 상관없이 — 시작할 때와 끝날 때 (show 가 KEEP 틱 동안 안 불리면) 서버가
 * 이 사람에게 세계 정보 (시각 포함) 를 다시 보내게 함 (PlayerList.sendLevelInfo · 없으면 마지막으로 본 패킷). 시작이면 그 패킷이 밤으로 바뀌어 가고,
 * 끝이면 진짜 시각 그대로 감.
 */
public final class BossSky {
    private BossSky() {}

    /** show 를 부른 뒤 이만큼 (틱) 동안 이 사람의 시각 패킷을 바꿈 */
    static final int KEEP = 30;

    private record Want(long dayTime, long until) {}

    private static final Map<UUID, Want> WANT = new ConcurrentHashMap<>();
    /** 사람마다 마지막으로 본 (서버가 보낸) 시각 패킷 — sendLevelInfo 가 없을 때 다시 보냄 */
    private static final Map<UUID, Packet<?>> LAST = new ConcurrentHashMap<>();
    private static Constructor<?> ctor;
    /** −1 = 아직 · −2 = 못 씀 · 0 = (long, long, boolean) · 1 = (long, long) · 2 = (long, Map) */
    private static int kind = -1;
    private static Method levelInfo;
    private static boolean warned, told;
    private static long since = -1;
    /** 시험 · 로그: 본 시각 패킷 · 바꾼 패킷 · 다시 보내게 한 수 */
    public static long seen, rewritten, pushed;

    /** 서버 틱 (끝난 사람 되돌리기) — Bosses.init */
    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(BossSky::tick);
    }

    private static synchronized void setup() {
        if (kind != -1) return;
        kind = -2;
        List<String> sigs = new ArrayList<>();
        for (Constructor<?> k : ClientboundSetTimePacket.class.getConstructors()) {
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
            } else if (t.length == 2 && t[0] == long.class && Map.class.isAssignableFrom(t[1]) && kind < 0) {
                ctor = k;
                kind = 2;
            }
        }
        for (Method m : PlayerList.class.getMethods()) {
            Class<?>[] t = m.getParameterTypes();
            if (m.getName().equals("sendLevelInfo") && t.length == 2 && t[0].isAssignableFrom(ServerPlayer.class) && t[1].isAssignableFrom(ServerLevel.class)) levelInfo = m;
        }
        Mmorpg.LOG.info("[mmorpg] boss sky: time packet {} {} · sendLevelInfo {}", kind >= 0 ? "ok " + kind : "missing", sigs, levelInfo != null ? "ok" : "missing");
    }

    /** p 에게 하루 시각 dayTime (0 = 아침 · 6000 = 낮 · 13000 = 저녁 · 18000 = 한밤) 의 하늘을 (흐르지 않게) — 싸우는 동안 틱마다 부름. 바꿀 수 있으면 true */
    public static boolean show(ServerPlayer p, long dayTime) {
        if (p == null || p.isRemoved() || p.connection == null) return false;
        setup();
        if (kind < 0) return false;
        long now = Tasks.now();
        Want before = WANT.put(p.getUUID(), new Want(dayTime, now + KEEP));
        if (before == null) push(p);
        return true;
    }

    /** 이 사람이 지금 싸움터의 하늘을 보는지 (시험) */
    public static boolean showing(ServerPlayer p) {
        Want w = p == null ? null : WANT.get(p.getUUID());
        return w != null && w.until() >= Tasks.now();
    }

    /** 서버가 이 사람에게 시각을 다시 보내게 함 (보내는 길에 rewrite 가 바꾸거나 그대로 둠) */
    private static void push(ServerPlayer p) {
        pushed++;
        try {
            if (levelInfo != null && p.level() instanceof ServerLevel sl) {
                MinecraftServer server = sl.getServer();
                levelInfo.invoke(server.getPlayerList(), p, sl);
                return;
            }
            if (kind == 0 || kind == 1) {
                // 옛 모양: 서버가 1초마다 보냄 — 시작만 바로 (끝은 서버의 다음 패킷이 되돌림)
                Want w = WANT.get(p.getUUID());
                long game = p.level().getGameTime();
                if (w != null) p.connection.send(kind == 0 ? (Packet<?>) ctor.newInstance(game, w.dayTime(), false) : (Packet<?>) ctor.newInstance(game, w.dayTime()));
                return;
            }
            Packet<?> last = LAST.get(p.getUUID());
            if (last != null) p.connection.send(last);
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (!warned) {
                warned = true;
                Mmorpg.LOG.warn("[mmorpg] boss sky push: {}", e.toString());
            }
        }
    }

    private static void tick(MinecraftServer server) {
        long now = Tasks.now();
        if (since < 0) since = now;
        if (!told && now - since >= 1200 && !server.getPlayerList().getPlayers().isEmpty()) {
            told = true;
            Mmorpg.LOG.info("[mmorpg] boss sky: {} time packets seen in {} ticks ({} players) · rewritten {} · pushed {}", seen, now - since, server.getPlayerList().getPlayerCount(), rewritten, pushed);
        }
        if (now % 6000 == 0) LAST.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        if (WANT.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, Want>> it = WANT.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Want> e = it.next();
            if (e.getValue().until() >= now) continue;
            it.remove();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p != null && !p.isRemoved()) push(p);
        }
    }

    /** 보내기 직전 (VanillaPackets.rewrite — 모든 사람): 시각 패킷이면 기억하고, 이 사람이 싸움터의 하늘이면 바꾼 새 패킷 */
    public static Packet<?> rewrite(ServerPlayer sp, Packet<?> packet) {
        if (!(packet instanceof ClientboundSetTimePacket) || sp == null) return packet;
        seen++;
        Want w = WANT.get(sp.getUUID());
        if (w == null || w.until() < Tasks.now()) {
            LAST.put(sp.getUUID(), packet);
            return packet;
        }
        setup();
        try {
            long game = sp.level().getGameTime();
            Packet<?> out;
            if (kind == 0) out = (Packet<?>) ctor.newInstance(game, w.dayTime(), false);
            else if (kind == 1) out = (Packet<?>) ctor.newInstance(game, w.dayTime());
            else if (kind == 2) out = withClocks(packet, game, w.dayTime());
            else return packet;
            if (out == null) return packet;
            rewritten++;
            return out;
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (!warned) {
                warned = true;
                Mmorpg.LOG.warn("[mmorpg] boss sky rewrite: {}", e.toString());
            }
            return packet;
        }
    }

    /** (게임 틱, 시계 Map) 패킷: 시계마다 하루 시각 t 로 멈춘 새 패킷 */
    private static Packet<?> withClocks(Packet<?> packet, long game, long t) throws ReflectiveOperationException {
        Map<?, ?> clocks = null;
        for (Object v : values(packet)) if (v instanceof Map<?, ?> m) clocks = m;
        if (clocks == null) return null;
        Map<Object, Object> out = new LinkedHashMap<>();
        boolean any = false;
        for (Map.Entry<?, ?> e : clocks.entrySet()) {
            Object s = atTime(e.getValue(), t);
            any |= s != e.getValue();
            out.put(e.getKey(), s);
        }
        if (!told2) {
            told2 = true;
            Object v = clocks.isEmpty() ? null : clocks.values().iterator().next();
            Mmorpg.LOG.info("[mmorpg] boss sky: clocks {} · state {} {} · changed {}", clocks.size(), v == null ? "-" : v.getClass().getName(), v == null ? "" : shape(v.getClass()), any);
        }
        if (!any) return null;
        Class<?>[] types = ctor.getParameterTypes();
        Object[] args = new Object[types.length];
        for (int i = 0; i < types.length; i++) args[i] = types[i] == long.class ? (Object) game : out;
        return (Packet<?>) ctor.newInstance(args);
    }

    private static boolean told2;

    /** 레코드면 구성 요소 값 · 아니면 static 이 아닌 필드 값 (선언 순서) */
    private static List<Object> values(Object o) throws ReflectiveOperationException {
        List<Object> out = new ArrayList<>();
        Class<?> c = o.getClass();
        if (c.isRecord()) {
            for (RecordComponent rc : c.getRecordComponents()) {
                Method a = rc.getAccessor();
                a.setAccessible(true);
                out.add(a.invoke(o));
            }
            return out;
        }
        for (Field f : c.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            f.setAccessible(true);
            out.add(f.get(o));
        }
        return out;
    }

    private static String shape(Class<?> c) {
        List<String> s = new ArrayList<>();
        if (c.isRecord()) for (RecordComponent rc : c.getRecordComponents()) s.add(rc.getType().getSimpleName() + " " + rc.getName());
        else for (Field f : c.getDeclaredFields()) if (!Modifier.isStatic(f.getModifiers())) s.add(f.getType().getSimpleName() + " " + f.getName());
        return s.toString();
    }

    /** 시계 상태를 하루 시각 t 로 멈춤 (첫 long = 쌓인 틱 → 그날의 t · rate · speed = 0 · paused 류 = true · ticking 류 = false). 못 바꾸면 그대로 */
    private static Object atTime(Object state, long t) throws ReflectiveOperationException {
        if (state == null) return null;
        Class<?> c = state.getClass();
        List<Class<?>> types = new ArrayList<>();
        List<String> names = new ArrayList<>();
        if (c.isRecord()) {
            for (RecordComponent rc : c.getRecordComponents()) {
                types.add(rc.getType());
                names.add(rc.getName());
            }
        } else {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                types.add(f.getType());
                names.add(f.getName());
            }
        }
        List<Object> vals = values(state);
        Object[] args = new Object[types.size()];
        boolean set = false;
        for (int i = 0; i < args.length; i++) {
            Class<?> ty = types.get(i);
            String n = names.get(i).toLowerCase(Locale.ROOT);
            Object v = vals.get(i);
            if (!set && ty == long.class) {
                long cur = (Long) v;
                v = Math.floorDiv(cur, 24000L) * 24000L + Math.floorMod(t, 24000L);
                set = true;
            } else if (n.contains("rate") || n.contains("speed")) {
                if (ty == float.class) v = 0F;
                else if (ty == double.class) v = 0D;
            } else if (ty == boolean.class) {
                if (n.contains("paus") || n.contains("frozen") || n.contains("stop")) v = true;
                else if (n.contains("tick") || n.contains("run") || n.contains("advanc") || n.contains("progress")) v = false;
            }
            args[i] = v;
        }
        if (!set) return state;
        Constructor<?> k = c.getDeclaredConstructor(types.toArray(new Class<?>[0]));
        k.setAccessible(true);
        return k.newInstance(args);
    }

    /** 쓸 수 있는지 (시험) */
    public static boolean available() {
        setup();
        return kind >= 0;
    }
}
