package mmorpg.fabric.vanilla;

import eu.pb4.polymer.core.api.entity.PolymerEntityUtils;
import mmorpg.fabric.Mmorpg;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

/**
 * Polymer 엔티티 견본 캐시를 서버가 켜질 때 서버 스레드에서 한 번에 채움 (2026-12-22 · main CI 51038974266 client (ui) 멈춤).
 *
 * <p>Polymer (InternalEntityHelpers) 는 엔티티 종류마다 견본 엔티티 · 기본 데이터 칸을 처음 쓰일 때 잠금 없는 맵에 넣음. 이 맵을
 * 서버 스레드 (표시 엔티티를 만들 때 — 몬스터 뼈 · 데미지 숫자 · 이펙트) 와 네트워크 스레드 (엔티티 데이터 패킷을 고칠 때 ·
 * ClientboundSetEntityDataPacketMixin) 가 함께 써서, 새 종류가 들어가며 맵이 커지는 순간 다른 스레드가 읽으면
 * ArrayIndexOutOfBoundsException (Index 104 out of bounds for length 65) 으로 서버가 멈춤. 켜질 때 바닐라 종류를 모두 넣어 두면
 * 그 뒤로는 읽기만 해서 안전함 (Polymer 시험 모드도 SERVER_STARTING 에 바닐라 종류를 다 만들어 봄).
 * 우리 종류 (rpg:) 는 Polymer 가 찾지 않고 (바닐라 대역만 찾음) 가짜 세계에서 만들면 안 되니 뺌.
 */
public final class PolymerWarmup {
    private PolymerWarmup() {}

    static void init() {
        // 서버 스레드 · 세계를 읽기 전 · 접속을 받기 전 (전용 서버는 포트를 열기 전)
        ServerLifecycleEvents.SERVER_STARTING.register(server -> warm());
    }

    static void warm() {
        long t0 = System.nanoTime();
        int n = 0;
        int failed = 0;
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (id == null || !id.getNamespace().equals("minecraft")) continue;
            try {
                PolymerEntityUtils.getDefaultSynchedEntityData(type);
                n++;
            } catch (RuntimeException e) {
                failed++;
                Mmorpg.LOG.warn("[vanilla] polymer sample {}: {}", id, e.toString());
            }
        }
        Mmorpg.LOG.info("[vanilla] polymer entity samples {} ({} failed) {} ms", n, failed, (System.nanoTime() - t0) / 1_000_000);
    }
}
