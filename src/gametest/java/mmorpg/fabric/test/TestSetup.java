package mmorpg.fabric.test;

import io.netty.channel.Channel;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.fabric.stattree.StatTrees;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 게임 시험 모드의 준비 (main 진입점 — 서버 시험 · 화면 시험 둘 다):
 * 스탯 트리 (7단계) · 2026-12-04 직업 스킬 · 룬 치명은 시험 서버에서 기본으로 꺼 둠 — 기존 시험 · 사진첩은 스탯을 찍고 정해진 피해 · 최대 체력 · 치명타 · 가방 칸을 확인하므로
 * (스탯 트리가 켜지면 보너스 · 뽑기권이 더해짐). 스탯 트리 시험 · 사진첩은 {@link #treeOn} 으로 그 플레이어만 켬. 실제 게임은 모두 켜져 있음.
 */
public final class TestSetup implements ModInitializer {
    /** 스탯 트리를 켠 플레이어 */
    static final Set<UUID> TREE_ON = ConcurrentHashMap.newKeySet();
    /** 2026-12-04 직업 스킬 · 룬 치명을 켠 플레이어 (기존 시험은 정해진 스킬 · 룬 피해를 확인하므로 꺼 둠 — 스탯 트리와 같은 까닭) */
    static final Set<UUID> SKILL_CRIT_ON = ConcurrentHashMap.newKeySet();

    @Override
    public void onInitialize() {
        StatTrees.active = sp -> TREE_ON.contains(sp.getUUID());
        mmorpg.fabric.RpgCombat.skillCritOn = sp -> SKILL_CRIT_ON.contains(sp.getUUID());
        mmorpg.fabric.RpgPlayers.refundOn = sp -> false; // 2026-12-05 스탯 역할 돌려주기 끔 (시험이 찍은 스탯을 지우지 않게)
        mmorpg.fabric.boss.BossIntro.on = e -> false; // 2026-12-23 보스 입장 연출 끔 (기존 보스 시험의 부른 뒤 틱 그대로 — 연출 시험 · 영상은 BossIntro.FORCE)
        ServerTickEvents.END_SERVER_TICK.register(TestSetup::drainMocks);
        ServerEntityEvents.ENTITY_UNLOAD.register((e, level) -> {
            if (e instanceof ServerPlayer p) drained += drain(p);
        });
    }

    // ------------------------------------------------------------ 시험 플레이어의 쌓인 패킷 (2026-12-25)

    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-gametest");
    private static Field connField, chanField;
    private static boolean broken;
    private static long drained;

    /**
     * 시험 플레이어 (GameTestHelper.makeMockServerPlayerInLevel · 사진첩의 두 번째 플레이어 — 가짜 연결 EmbeddedChannel) 에게 보낸 패킷은
     * 아무도 읽지 않아 연결에 쌓임 — 끝 장비 잼 (27명이 300초씩 서로의 스킬 연출을 받음) 에서 게임 시험 서버 힙 4GB 가 참 (CI 51805643206 · 51807662118 · 51813139884).
     * 1초마다 쌓인 패킷을 버림. 시험은 보낸 패킷을 읽지 않음 (outboundMessages · readOutbound 를 쓰는 곳 없음). 진짜 연결은 건드리지 않음.
     */
    static void drainMocks(MinecraftServer s) {
        if (broken || s.getTickCount() % 20 != 0) return;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) drained += drain(p);
        if (s.getTickCount() % 600 == 0 && drained > 0) {
            LOG.info("[mockdrain] tick {} released {} packets", s.getTickCount(), drained);
            drained = 0;
        }
    }

    private static int drain(ServerPlayer p) {
        EmbeddedChannel ch = mockChannel(p);
        if (ch == null) return 0;
        try {
            int n = ch.outboundMessages().size();
            if (n > 0) ch.releaseOutbound();
            return n;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** 플레이어 연결의 netty 채널이 가짜 (EmbeddedChannel) 면 그것 — 필드는 이름이 아니라 종류로 찾음 (Connection · Channel) */
    private static EmbeddedChannel mockChannel(ServerPlayer p) {
        if (broken || p.connection == null) return null;
        try {
            if (connField == null) {
                connField = fieldOf(ServerCommonPacketListenerImpl.class, Connection.class);
                chanField = fieldOf(Connection.class, Channel.class);
                if (connField == null || chanField == null) {
                    broken = true;
                    LOG.warn("[mockdrain] cannot find Connection / Channel fields — mock packets are kept");
                    return null;
                }
            }
            Object c = connField.get(p.connection);
            Object ch = c == null ? null : chanField.get(c);
            return ch instanceof EmbeddedChannel e ? e : null;
        } catch (IllegalArgumentException e) {
            return null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
            LOG.warn("[mockdrain] off: {}", e.toString());
            return null;
        }
    }

    private static Field fieldOf(Class<?> start, Class<?> type) {
        for (Class<?> c = start; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (type.isAssignableFrom(f.getType()) && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                    f.setAccessible(true);
                    return f;
                }
            }
        }
        return null;
    }

    /** 이 플레이어의 직업 스킬 · 룬 치명을 켬 */
    static void skillCritOn(ServerPlayer sp) {
        SKILL_CRIT_ON.add(sp.getUUID());
    }

    /** 이 플레이어의 스탯 트리를 켬 (보너스 · 이미 자란 칸의 보상 — 서버 스레드에서) */
    static void treeOn(ServerPlayer sp) {
        TREE_ON.add(sp.getUUID());
        StatTrees.refresh(sp, true);
        mmorpg.fabric.RpgHealth.refreshMax(sp, false);
    }

    static void treeOff(ServerPlayer sp) {
        TREE_ON.remove(sp.getUUID());
        StatTrees.refresh(sp, false);
        mmorpg.fabric.RpgHealth.refreshMax(sp, false);
    }
}
