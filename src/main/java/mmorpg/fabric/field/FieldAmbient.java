package mmorpg.fabric.field;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.field.Blueprint;
import mmorpg.core.field.FieldBuild;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 섬 맵의 움직이는 꾸밈 (2026-11-28 공허 섬 시안 — 폭포): 자리표 mist (폭포가 강에 닿는 곳 — 물보라 · 피어오르는 안개) · mist_top (폭포가 넘치는 바위
 * 가장자리 — 물방울) · 2026-11-29 ember · ember_top (용암 폭포 — 튀는 용암 · 연기 · 불티) · frost (언 폭포 — 눈송이 · 반짝임). 가까이 (NEAR 칸) 사람이 있을 때만 EVERY 틱마다 파티클 (모드 없는 클라이언트도 보이는 바닐라 파티클).
 */
public final class FieldAmbient {
    private FieldAmbient() {}

    static final double NEAR = 96;
    static final int EVERY = 4;

    private record Spot(String id, Vec3 at) {}

    /** 2026-11-29 섬마다 꾸밈 (FieldIsles 폭포 바위산): 용암 폭포 ember · ember_top, 언 폭포 frost */
    static final java.util.Set<String> KINDS = java.util.Set.of("mist", "mist_top", "ember", "ember_top", "frost");

    private static volatile List<Spot> spots;
    private static int clock;

    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(FieldAmbient::tick);
    }

    static List<Spot> spots() {
        List<Spot> s = spots;
        if (s == null) {
            synchronized (FieldAmbient.class) {
                s = spots;
                if (s == null) {
                    List<Spot> out = new ArrayList<>();
                    for (Blueprint.Mark m : FieldBuild.build(FieldWorld.terrain()).marks()) {
                        if (KINDS.contains(m.id())) out.add(new Spot(m.id(), new Vec3(m.x(), m.y(), m.z())));
                    }
                    spots = s = List.copyOf(out);
                }
            }
        }
        return s;
    }

    private static void tick(MinecraftServer server) {
        if (++clock % EVERY != 0) return;
        ServerLevel level = server.overworld();
        if (!FieldWorld.isField(level) || spots().isEmpty()) return;
        for (Spot sp : spots()) {
            boolean near = false;
            for (ServerPlayer p : level.players()) {
                if (p.position().distanceToSqr(sp.at()) < NEAR * NEAR) {
                    near = true;
                    break;
                }
            }
            if (!near) continue;
            Vec3 a = sp.at();
            if (sp.id().equals("mist")) {
                // 폭 5 폭포가 닿는 물 위: 흰 물보라 · 낮게 퍼지는 안개 · 튀는 물방울
                level.sendParticles(ParticleTypes.CLOUD, a.x, a.y + 0.6, a.z, 6, 2.2, 0.5, 1.6, 0.02);
                level.sendParticles(ParticleTypes.SPLASH, a.x, a.y + 0.2, a.z, 24, 2.4, 0.2, 2.0, 0.3);
                level.sendParticles(ParticleTypes.FALLING_WATER, a.x, a.y + 3, a.z, 6, 2.4, 2.0, 2.0, 0);
                if (clock % (EVERY * 3) == 0) level.sendParticles(ParticleTypes.POOF, a.x, a.y + 1.2, a.z, 4, 3.0, 0.8, 2.6, 0.01);
            } else if (sp.id().equals("mist_top")) {
                level.sendParticles(ParticleTypes.FALLING_WATER, a.x, a.y - 0.4, a.z, 4, 0.4, 0.1, 2.0, 0);
                level.sendParticles(ParticleTypes.SPLASH, a.x - 0.5, a.y + 0.1, a.z, 6, 0.4, 0.05, 2.0, 0.1);
            } else if (sp.id().equals("ember")) {
                // 용암 폭포가 닿는 웅덩이: 튀는 용암 · 피어오르는 연기 · 불티
                level.sendParticles(ParticleTypes.LAVA, a.x, a.y + 0.3, a.z, 3, 1.6, 0.2, 1.4, 0);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, a.x, a.y + 1.0, a.z, 3, 1.8, 0.6, 1.6, 0.01);
                level.sendParticles(ParticleTypes.FLAME, a.x, a.y + 0.4, a.z, 6, 1.8, 0.3, 1.6, 0.01);
            } else if (sp.id().equals("ember_top")) {
                level.sendParticles(ParticleTypes.DRIPPING_LAVA, a.x, a.y - 0.4, a.z, 3, 0.8, 0.1, 0.3, 0);
                level.sendParticles(ParticleTypes.SMOKE, a.x, a.y + 0.3, a.z, 2, 0.8, 0.1, 0.3, 0.01);
            } else {
                // 언 폭포: 흩날리는 눈송이 · 반짝임
                level.sendParticles(ParticleTypes.SNOWFLAKE, a.x, a.y, a.z, 6, 1.6, 3.0, 1.2, 0.01);
                level.sendParticles(ParticleTypes.END_ROD, a.x, a.y, a.z, 1, 1.4, 2.5, 1.0, 0.005);
            }
        }
    }
}
