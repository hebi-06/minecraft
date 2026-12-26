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
 * <p>26.3 의 시각 패킷 = (게임 틱, 바뀐 시계만 — 시계 → ClockNetworkState(long totalTicks, float partialTick, float rate)). 서버는 접속 · 바뀔 때 (전체)
 * 와 가끔 (빈 Map) 만 보내고 클라이언트가 rate 로 스스로 흐름 (CI 50434562205 · 50438053517 — 1분에 2 ~ 6번, 마지막 패킷의 Map 이 비어 있기도 함). 그래서
 * 사람마다 시계별 마지막 진짜 상태 (+ 받은 틱) 를 모아 두고 ({@link #rewrite} — VanillaPackets.rewrite 가 보내기 직전에 부름) 우리 패킷을 직접 만듦:
 * <ul>
 * <li>시작: START 틱 동안 지금 시각에서 앞으로 (해가 지며) 목표 시각까지 빠르게 흐르고 (틱마다 보냄 · rate = 그 빠르기라 사이도 매끄럽게) 그 뒤 멈춤 (rate 0).
 * 모은 시계가 없으면 서버가 세계 정보를 다시 보내게 해서 (PlayerList.sendLevelInfo — 시계 전체) 그것을 바꿈</li>
 * <li>싸우는 동안 서버의 진짜 시각 패킷은 우리 것으로 바꿔 보냄 (진짜 상태는 모아 둠)</li>
 * <li>끝: show 가 KEEP 틱 동안 안 불리면 END 틱 동안 목표 시각에서 앞으로 (날이 밝으며) 진짜 시각까지 흐른 뒤 sendLevelInfo (진짜 시계 그대로)</li>
 * </ul>
 * 옛 모양 ((long, long, boolean) 등) 이면 목표 시각으로만 바꿈. 못 읽으면 한 번 로그를 남기고 아무것도 안 함.
 */
public final class BossSky {
    private BossSky() {}

    /** show 를 부른 뒤 이만큼 (틱) 동안 이 사람의 하늘을 바꿈 */
    static final int KEEP = 30;
    /** 밤으로 흐르는 틱 · 날이 밝는 틱 (해 질 녘 · 해 뜰 녘에 머무는 몫이 커서 — CI 50440256447 영상: 50틱 smoothstep 은 노을이 0.4초뿐) */
    static final int START = 70, END = 70;
    /** 노을 (해 질 녘) · 해 뜰 녘 (하루 시각 — 지날 때 DWELL 배 천천히) */
    static final long[][] DWELL_WIN = {{11500, 13800}, {22300, 24300}};
    static final double DWELL = 6;
    static final long DAY = 24000L;
    /** 어두워질 때 앞으로 흐르는 가장 긴 몫 (아침 4000 부터는 해가 지며) · 밝아질 때 (3/4 하루까지) */
    static final long FORWARD_START = 14000L, FORWARD_END = 18000L;

    /** from = 흐름을 시작할 하루 시각 (−1 = 진짜 시각에서 — 2026-12-26 싸우는 중 목표가 바뀌면 지난 목표에서: CI 51916792768 영상 — 핏빛 달로 바뀔 때 낮이 3초 비침) */
    private record Want(long target, long until, long start, long from) {}

    private record Release(long target, long start) {}

    /** 시계 하나의 마지막 진짜 상태와 받은 틱 */
    private record Clock(Object state, long tick) {}

    private static final Map<UUID, Want> WANT = new ConcurrentHashMap<>();
    private static final Map<UUID, Release> RELEASE = new ConcurrentHashMap<>();
    /** 사람마다 시계 → 마지막 진짜 상태 (서버가 그 사람에게 보낸 것) */
    private static final Map<UUID, Map<Object, Clock>> CLOCKS = new ConcurrentHashMap<>();
    /** 사람마다 마지막으로 서버에 시계 전체를 보내게 한 틱 */
    private static final Map<UUID, Long> PUSHED = new ConcurrentHashMap<>();
    /** 지금 우리 패킷을 보내는 사람 (rewrite 가 그대로 둠) */
    private static ServerPlayer ours;
    private static Constructor<?> ctor;
    /** −1 = 아직 · −2 = 못 씀 · 0 = (long, long, boolean) · 1 = (long, long) · 2 = (long, Map) */
    private static int kind = -1;
    private static Method levelInfo;
    private static boolean warned, told, toldShape;
    private static long since = -1;
    /** 시험 · 로그: 본 시각 패킷 · 바꾼 · 만든 패킷 · 서버에 다시 보내게 한 수 */
    public static long seen, rewritten, pushed;

    /** 서버 틱 (흐름 · 되돌리기) — Bosses.init */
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
        UUID id = p.getUUID();
        Want before = WANT.get(id);
        if (before != null && before.target() == dayTime) {
            WANT.put(id, new Want(dayTime, now + KEEP, before.start(), before.from()));
            return true;
        }
        // 싸우는 중 목표가 바뀜 (보이던 하늘이 있음) → 지난 목표에서 새 목표로 흐름. 새로 (밝아지던 중이면 거기서 다시 어두워짐) → 진짜 시각에서 셈
        long from = before != null && before.until() >= now ? Math.floorMod(before.target(), DAY) : -1;
        RELEASE.remove(id);
        WANT.put(id, new Want(dayTime, now + KEEP, now, from));
        send(p);
        return true;
    }

    /** 이 사람이 지금 싸움터의 하늘을 보는지 (시험) */
    public static boolean showing(ServerPlayer p) {
        Want w = p == null ? null : WANT.get(p.getUUID());
        return w != null && w.until() >= Tasks.now();
    }

    /** 지금 하늘을 보냄: 모은 시계로 만든 우리 패킷 · 시계를 모르면 서버가 세계 정보 (시계 전체) 를 다시 보내게 (보내는 길에 rewrite 가 바꿈) */
    private static void send(ServerPlayer p) {
        Packet<?> pk = null;
        try {
            pk = build(p, Tasks.now());
        } catch (ReflectiveOperationException | RuntimeException e) {
            warn("build", e);
        }
        if (pk == null) {
            // 시계를 모름 → 서버가 시계 전체를 보내게 (1초에 한 번까지 — 시계가 없는 세계에서 틱마다 보내지 않게)
            Long last = PUSHED.get(p.getUUID());
            long now = Tasks.now();
            if (last == null || now - last >= 20) {
                PUSHED.put(p.getUUID(), now);
                push(p);
            }
            return;
        }
        ours = p;
        try {
            p.connection.send(pk);
        } finally {
            ours = null;
        }
    }

    /** 서버가 이 사람에게 세계 정보 (시각 포함) 를 다시 보내게 함 */
    private static void push(ServerPlayer p) {
        pushed++;
        try {
            if (levelInfo != null && p.level() instanceof ServerLevel sl) {
                levelInfo.invoke(sl.getServer().getPlayerList(), p, sl);
                return;
            }
            if (kind == 0 || kind == 1) {
                Want w = WANT.get(p.getUUID());
                long game = p.level().getGameTime();
                if (w != null) p.connection.send(kind == 0 ? (Packet<?>) ctor.newInstance(game, w.target(), false) : (Packet<?>) ctor.newInstance(game, w.target()));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            warn("push", e);
        }
    }

    private static void warn(String what, Exception e) {
        if (warned) return;
        warned = true;
        Mmorpg.LOG.warn("[mmorpg] boss sky {}: {}", what, e.toString());
    }

    private static void tick(MinecraftServer server) {
        long now = Tasks.now();
        if (since < 0) since = now;
        if (!told && now - since >= 1200 && !server.getPlayerList().getPlayers().isEmpty()) {
            told = true;
            Mmorpg.LOG.info("[mmorpg] boss sky: {} time packets seen in {} ticks ({} players) · rewritten {} · pushed {}", seen, now - since,
                    server.getPlayerList().getPlayerCount(), rewritten, pushed);
        }
        if (now % 6000 == 0) {
            CLOCKS.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
            PUSHED.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        }
        if (WANT.isEmpty() && RELEASE.isEmpty()) return;
        PlayerList pl = server.getPlayerList();
        for (Iterator<Map.Entry<UUID, Want>> it = WANT.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Want> e = it.next();
            Want w = e.getValue();
            ServerPlayer p = pl.getPlayer(e.getKey());
            if (p == null || p.isRemoved()) {
                it.remove();
                continue;
            }
            if (w.until() < now) {
                // 싸움이 끝남 → 날이 밝음 (모은 시계가 있을 때 — 없으면 바로 진짜로)
                it.remove();
                Map<Object, Clock> cs = CLOCKS.get(e.getKey());
                if (kind == 2 && cs != null && !cs.isEmpty()) {
                    RELEASE.put(e.getKey(), new Release(w.target(), now));
                    send(p);
                } else push(p);
                continue;
            }
            // 어두워지는 동안 틱마다 · 다 어두워진 틱에 한 번 더 (멈춘 하늘)
            if (now - w.start() <= START) send(p);
        }
        for (Iterator<Map.Entry<UUID, Release>> it = RELEASE.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Release> e = it.next();
            ServerPlayer p = pl.getPlayer(e.getKey());
            if (p == null || p.isRemoved()) {
                it.remove();
                continue;
            }
            if (now - e.getValue().start() >= END) {
                it.remove();
                push(p); // 진짜 시계 그대로
                continue;
            }
            send(p);
        }
    }

    /** 보내기 직전 (VanillaPackets.rewrite — 모든 사람): 진짜 시각 패킷이면 시계 상태를 모으고, 이 사람이 싸움터의 하늘이면 우리 패킷으로 */
    public static Packet<?> rewrite(ServerPlayer sp, Packet<?> packet) {
        if (!(packet instanceof ClientboundSetTimePacket) || sp == null) return packet;
        if (ours == sp) return packet;
        seen++;
        long now = Tasks.now();
        UUID id = sp.getUUID();
        setup();
        if (kind == 2) {
            try {
                Map<?, ?> m = clocksOf(packet);
                if (m != null && !m.isEmpty()) {
                    Map<Object, Clock> cs = CLOCKS.computeIfAbsent(id, k -> new ConcurrentHashMap<>());
                    for (Map.Entry<?, ?> e : m.entrySet()) cs.put(e.getKey(), new Clock(e.getValue(), now));
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                warn("read", e);
            }
        }
        Want w = WANT.get(id);
        if (w != null && w.until() < now) w = null;
        Release r = w == null ? RELEASE.get(id) : null;
        if (w == null && r == null) return packet;
        try {
            Packet<?> out;
            if (kind == 2) out = build(sp, now);
            else if (kind == 0 || kind == 1) {
                long game = sp.level().getGameTime();
                long t = w != null ? w.target() : r.target();
                out = kind == 0 ? (Packet<?>) ctor.newInstance(game, t, false) : (Packet<?>) ctor.newInstance(game, t);
                rewritten++;
            } else out = null;
            return out == null ? packet : out;
        } catch (ReflectiveOperationException | RuntimeException e) {
            warn("rewrite", e);
            return packet;
        }
    }

    /** 패킷의 시계 Map (레코드 구성 요소 · 필드 중 Map) */
    private static Map<?, ?> clocksOf(Object packet) throws ReflectiveOperationException {
        Map<?, ?> clocks = null;
        for (Object v : values(packet)) if (v instanceof Map<?, ?> m) clocks = m;
        return clocks;
    }

    /** 이 사람의 모은 시계 모두로 만든 지금 하늘 패킷 (어두워지는 · 멈춘 · 밝아지는). 시계를 모르거나 바꿀 것이 없으면 null */
    private static Packet<?> build(ServerPlayer p, long now) throws ReflectiveOperationException {
        if (kind != 2) return null;
        UUID id = p.getUUID();
        Want w = WANT.get(id);
        if (w != null && w.until() < now) w = null;
        Release r = w == null ? RELEASE.get(id) : null;
        Map<Object, Clock> cs = CLOCKS.get(id);
        if ((w == null && r == null) || cs == null || cs.isEmpty()) return null;
        Map<Object, Object> out = new LinkedHashMap<>();
        boolean any = false;
        for (Map.Entry<Object, Clock> e : cs.entrySet()) {
            Clock c = e.getValue();
            Object s = clockAt(c.state(), Math.max(0, now - c.tick()), now, w, r);
            any |= s != c.state();
            out.put(e.getKey(), s);
        }
        if (!toldShape) {
            toldShape = true;
            Object v = cs.values().iterator().next().state();
            Mmorpg.LOG.info("[mmorpg] boss sky: clocks {} · state {} {} · changed {}", cs.size(), v == null ? "-" : v.getClass().getName(),
                    v == null ? "" : shape(v.getClass()), any);
        }
        if (!any) return null;
        Class<?>[] types = ctor.getParameterTypes();
        Object[] args = new Object[types.length];
        long game = p.level().getGameTime();
        for (int i = 0; i < types.length; i++) args[i] = types[i] == long.class ? (Object) game : out;
        rewritten++;
        return (Packet<?>) ctor.newInstance(args);
    }

    /** 하루 시각 t 를 지나는 무게 (노을 · 해 뜰 녘은 DWELL) */
    static double weight(double t) {
        double d = ((t % DAY) + DAY) % DAY;
        for (long[] w : DWELL_WIN) {
            if (w[1] > DAY) {
                if (d >= w[0] || d < w[1] - DAY) return DWELL;
            } else if (d >= w[0] && d < w[1]) return DWELL;
        }
        return 1;
    }

    /** 하루 시각 day0 에서 앞으로 go 틱 가는 길의 몫 tau (0..1) 자리 — 무게만큼 천천히 (뒤로 가는 길은 그대로) */
    static double along(long day0, long go, double tau) {
        if (go <= 0) return go * tau;
        if (tau <= 0) return 0;
        if (tau >= 1) return go;
        int n = 96;
        double step = go / (double) n;
        double[] cum = new double[n + 1];
        for (int i = 0; i < n; i++) cum[i + 1] = cum[i] + weight(day0 + (i + 0.5) * step);
        double want = tau * cum[n];
        for (int i = 0; i < n; i++) {
            if (cum[i + 1] >= want) {
                double f = (want - cum[i]) / Math.max(1e-9, cum[i + 1] - cum[i]);
                return (i + f) * step;
            }
        }
        return go;
    }

    /** smoothstep */
    static double ease(double k) {
        k = Math.max(0, Math.min(1, k));
        return k * k * (3 - 2 * k);
    }

    /** smoothstep 의 기울기 (k 로) */
    static double easeSlope(double k) {
        if (k <= 0 || k >= 1) return 0;
        return 6 * k * (1 - k);
    }

    /**
     * 시계 상태 하나: 진짜 지금 cur = 쌓인 틱 + dt × rate. 목표까지 앞으로 남은 몫 ahead = (목표 − cur 의 하루 시각) mod 하루.
     * 어두워지는 중: cur + go × ease(k) (go = ahead, 너무 멀면 뒤로) · rate = 진짜 rate + go × ease'(k) / START — 다 되면 rate 0 (멈춤).
     * 밝아지는 중: (cur + ahead) + back × ease(k) (back = 하루 − ahead, 너무 멀면 뒤로) — 끝에는 진짜 시각과 같은 하늘.
     * 첫 long = 쌓인 틱 · 이름에 rate · speed 가 든 수 = 위의 rate · 나머지 (partialTick 등) 그대로. 못 바꾸면 그대로
     */
    private static Object clockAt(Object state, long dt, long now, Want w, Release r) throws ReflectiveOperationException {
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
        int ti = -1, ri = -1;
        for (int i = 0; i < types.size(); i++) {
            String n = names.get(i).toLowerCase(Locale.ROOT);
            if (ti < 0 && types.get(i) == long.class) ti = i;
            else if (ri < 0 && (n.contains("rate") || n.contains("speed")) && (types.get(i) == float.class || types.get(i) == double.class)) ri = i;
        }
        if (ti < 0) return state;
        double rate = ri < 0 ? 1.0 : ((Number) vals.get(ri)).doubleValue();
        long cur = (Long) vals.get(ti) + Math.round(dt * rate);
        long target = w != null ? w.target() : r.target();
        long ahead = Math.floorMod(target - Math.floorMod(cur, DAY), DAY);
        double shown;
        double speed;
        boolean frozen = false;
        long day0 = Math.floorMod(cur, DAY);
        if (w != null) {
            // 앞으로 (해가 짐 — 노을에서 천천히) — 너무 멀면 (밤에 싸우기 시작 등) 뒤로 조금. 목표가 바뀌었으면 지난 목표 (from) 에서
            long base = w.from() >= 0 ? w.from() : day0;
            long off = Math.floorMod(base - day0, DAY);
            long ahead2 = Math.floorMod(target - base, DAY);
            long go = ahead2 > FORWARD_START ? ahead2 - DAY : ahead2;
            double k = (now - w.start()) / (double) START;
            double at = along(base, go, ease(k));
            shown = cur + off + at;
            frozen = k >= 1;
            speed = frozen ? 0 : rate + (along(base, go, ease(k + 1.0 / START)) - at);
        } else {
            // 앞으로 (날이 밝음 — 해 뜰 녘에서 천천히) — 거의 하루를 돌아야 하면 뒤로
            long back = ahead == 0 ? 0 : DAY - ahead;
            if (back > FORWARD_END) back -= DAY;
            long from = Math.floorMod(target, DAY);
            double k = (now - r.start()) / (double) END;
            double at = along(from, back, ease(k));
            shown = cur + ahead + at;
            speed = k >= 1 ? rate : rate + (along(from, back, ease(k + 1.0 / END)) - at);
        }
        Object[] args = vals.toArray();
        args[ti] = (long) Math.floor(shown);
        if (ri >= 0) args[ri] = types.get(ri) == float.class ? (Object) (float) speed : (Object) speed;
        for (int i = 0; i < types.size(); i++) {
            if (i == ti || i == ri || types.get(i) != boolean.class) continue;
            String n = names.get(i).toLowerCase(Locale.ROOT);
            if (n.contains("paus") || n.contains("frozen") || n.contains("stop")) args[i] = frozen;
        }
        Constructor<?> k = c.getDeclaredConstructor(types.toArray(new Class<?>[0]));
        k.setAccessible(true);
        return k.newInstance(args);
    }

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

    /** 쓸 수 있는지 (시험) */
    public static boolean available() {
        setup();
        return kind >= 0;
    }
}
