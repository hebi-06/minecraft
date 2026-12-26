package mmorpg.fabric;

import java.net.SocketAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2026-12-26 통신 (사용자 "3명이 같이 하는데 걸을 때도 플레이어가 순간이동 · 멈춘 것처럼 보임" — 여는 사람은 같은 PC 라 괜찮고 밖에서 들어온 사람만):
 * <ul>
 * <li>묶어 보내기: 바닐라는 틱 안의 패킷을 모아 한 번에 내보내는데 (suspendFlushing), 모드의 틱 일 (START · END_SERVER_TICK — 효과 · HUD · 판) 은 그 밖이라 패킷
 * 하나하나가 따로 나갔음 → 틱 앞뒤의 모드 일도 모아서 한 번에</li>
 * <li>재기: /rpg net — 10초 동안 사람마다 초당 KB · 패킷 수 · 많은 종류, 핑, 서버 틱이 가장 오래 멈춘 시간 (바닐라 "Can't keep up" 은 2초 넘게 밀려야 나옴)</li>
 * <li>아끼기 (saver): 몬스터 뼈 · 퀘스트 판의 거리 — /rpg net save off 로 예전처럼 (견줘 보기)</li>
 * </ul>
 */
public final class NetMeter {
    private NetMeter() {}

    /** 재는 시간 (틱) */
    static final int SPAN = 200;

    private static volatile boolean saver = true;
    private static volatile boolean on;
    private static int left;
    private static long startedAt;
    private static long lastTick;
    private static long worstGap;
    private static Consumer<String> out = s -> {};

    /** 연결 주소 → 종류 → {바이트, 수} (네트워크 스레드에서 셈) */
    private static final Map<SocketAddress, Map<String, LongAdder[]>> WIRE = new ConcurrentHashMap<>();
    /** 사람 → 종류 → 수 (보내기를 부른 수 — 게임 시험의 가짜 연결은 네트워크를 거치지 않음) */
    private static final Map<UUID, Map<String, LongAdder>> CALLS = new ConcurrentHashMap<>();

    /** 보내는 양을 아끼는지 (VanillaModels · VanillaNav) */
    public static boolean saver() {
        return saver;
    }

    public static void saver(boolean v) {
        saver = v;
    }

    static void init() {
        Identifier first = Mmorpg.id("net_first");
        Identifier last = Mmorpg.id("net_last");
        ServerTickEvents.START_SERVER_TICK.addPhaseOrdering(first, Event.DEFAULT_PHASE);
        ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(first, Event.DEFAULT_PHASE);
        ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, last);
        // 틱 앞의 일 → 바닐라가 틱 끝에 내보냄 (resumeFlushing), 틱 뒤의 일 → 마지막에 내보냄
        ServerTickEvents.START_SERVER_TICK.register(first, NetMeter::hold);
        ServerTickEvents.END_SERVER_TICK.register(first, NetMeter::hold);
        ServerTickEvents.END_SERVER_TICK.register(last, server -> {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) if (sp.connection != null) sp.connection.resumeFlushing();
            tick(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> stop());
    }

    private static void hold(MinecraftServer server) {
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) if (sp.connection != null) sp.connection.suspendFlushing();
    }

    /** 실제로 내보낸 패킷 (PacketEncoderMixin — 압축 전 크기) */
    public static void wire(SocketAddress to, Packet<?> packet, int bytes) {
        if (!on || to == null) return;
        LongAdder[] a = WIRE.computeIfAbsent(to, k -> new ConcurrentHashMap<>())
                .computeIfAbsent(packet.getClass().getSimpleName(), k -> new LongAdder[] {new LongAdder(), new LongAdder()});
        a[0].add(bytes);
        a[1].increment();
    }

    /** 보내기를 부름 (VanillaSendMixin) */
    public static void sent(ServerPlayer sp, Packet<?> packet) {
        if (!on || sp == null) return;
        if (packet instanceof BundlePacket<?> b) {
            for (Packet<?> sub : b.subPackets()) sent(sp, sub);
            return;
        }
        CALLS.computeIfAbsent(sp.getUUID(), k -> new ConcurrentHashMap<>()).computeIfAbsent(packet.getClass().getSimpleName(), k -> new LongAdder()).increment();
    }

    /** 이 사람에게 보내기를 부른 수 (시험) */
    public static long calls(ServerPlayer sp, Class<? extends Packet<?>> type) {
        LongAdder a = CALLS.getOrDefault(sp.getUUID(), Map.of()).get(type.getSimpleName());
        return a == null ? 0 : a.sum();
    }

    /** 재기 시작 (끝나면 줄마다 to 로 · 서버 기록에도). 이미 재는 중이면 false */
    public static boolean start(int ticks, Consumer<String> to) {
        if (on) return false;
        WIRE.clear();
        CALLS.clear();
        out = to;
        left = ticks;
        worstGap = 0;
        lastTick = 0;
        startedAt = System.nanoTime();
        on = true;
        return true;
    }

    public static void stop() {
        on = false;
        out = s -> {};
        WIRE.clear();
        CALLS.clear();
    }

    private static void tick(MinecraftServer server) {
        if (!on) return;
        long t = System.nanoTime();
        if (lastTick != 0) worstGap = Math.max(worstGap, t - lastTick);
        lastTick = t;
        if (--left > 0) return;
        List<String> lines = report(server, (t - startedAt) / 1e9);
        Consumer<String> to = out;
        stop();
        for (String s : lines) {
            Mmorpg.LOG.info("[net] {}", s.replaceAll("§.", ""));
            to.accept(s);
        }
    }

    private static List<String> report(MinecraftServer server, double secs) {
        List<String> r = new ArrayList<>();
        r.add(String.format(Locale.ROOT, "§6[통신] §f%.0f초 · 서버 틱 평균 %.1fms · 가장 길게 멈춘 틱 %.0fms §7(보통 50ms) · 아끼기 %s", secs,
                server.getAverageTickTimeNanos() / 1e6, worstGap / 1e6, saver ? "켬" : "끔"));
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            Map<String, LongAdder[]> m = new HashMap<>(WIRE.getOrDefault(sp.connection.getRemoteAddress(), Map.of()));
            long bytes = 0;
            long n = 0;
            for (LongAdder[] a : m.values()) {
                bytes += a[0].sum();
                n += a[1].sum();
            }
            r.add(String.format(Locale.ROOT, "§e%s §f핑 %dms · %.1f KB/초 · 패킷 %.0f개/초", sp.getName().getString(), sp.connection.latency(), bytes / 1024.0 / secs, n / secs));
            m.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue()[0].sum(), a.getValue()[0].sum())).limit(5)
                    .forEach(e -> r.add(String.format(Locale.ROOT, "  §7%s %.1f KB/초 · %.0f개/초", e.getKey().replace("Clientbound", "").replace("Packet", ""),
                            e.getValue()[0].sum() / 1024.0 / secs, e.getValue()[1].sum() / secs)));
        }
        return r;
    }
}
