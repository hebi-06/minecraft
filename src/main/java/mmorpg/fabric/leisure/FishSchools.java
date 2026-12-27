package mmorpg.fabric.leisure;

import java.util.ArrayList;
import java.util.List;
import mmorpg.fabric.Tasks;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-27 물고기 떼 (낚시 아이디어 — "거품 나는 물고기 떼 자리"): 낚싯대를 든 사람 앞 물 위에 가끔 생기는 거품 · 물결 자리 (1분). 찌가 그 안 (3.5칸) 에 떨어지면
 * 입질이 빠르고 (기다림 × 0.45) 운 +15 (Fishing). 누구에게나 보임 (물보라 · 거품 · 작은 빛).
 */
final class FishSchools {
    private FishSchools() {}

    record School(ServerLevel level, Vec3 at, long until) {}

    static final List<School> LIST = new ArrayList<>();
    static final double RANGE = 3.5;
    static final int LIFE = 1200, EVERY = 400;

    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(FishSchools::tick);
    }

    static boolean near(ServerLevel level, Vec3 p) {
        long now = Tasks.now();
        for (School s : LIST) {
            if (s.level == level && s.until > now && Math.hypot(s.at.x - p.x, s.at.z - p.z) <= RANGE && Math.abs(s.at.y - p.y) < 4) return true;
        }
        return false;
    }

    /** 시험 · 사진: 이 자리에 물고기 떼 (ticks 틱) */
    static void testAdd(ServerLevel level, Vec3 at, int ticks) {
        LIST.add(new School(level, at, Tasks.now() + ticks));
    }

    private static void tick(MinecraftServer server) {
        long now = Tasks.now();
        LIST.removeIf(s -> s.until <= now);
        if (now % 4 == 0) {
            for (School s : LIST) {
                Vec3 a = s.at;
                s.level.sendParticles(ParticleTypes.BUBBLE_POP, a.x, a.y + 0.1, a.z, 3, 1.3, 0.02, 1.3, 0.02);
                s.level.sendParticles(ParticleTypes.FISHING, a.x, a.y + 0.05, a.z, 2, 1.2, 0.0, 1.2, 0.02);
                if (now % 12 == 0) s.level.sendParticles(ParticleTypes.SPLASH, a.x, a.y + 0.1, a.z, 4, 1.0, 0.05, 1.0, 0.1);
                if (now % 20 == 0) s.level.sendParticles(ParticleTypes.GLOW, a.x, a.y + 0.3, a.z, 1, 1.0, 0.1, 1.0, 0.01);
            }
        }
        if (now % EVERY != 37 || LIST.size() > 40) return;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp.isSpectator() || LeisureItems.rodTier(Fishing.rodStack(sp)) < 0) continue;
            ServerLevel level = sp.level();
            boolean has = false;
            for (School s : LIST) if (s.level == level && s.at.distanceTo(sp.position()) < 28) has = true;
            if (has || Fishing.rand.getAsDouble() > 0.6) continue;
            Vec3 at = waterNear(level, sp);
            if (at != null) LIST.add(new School(level, at, now + LIFE));
        }
    }

    /** 그 사람 앞 6 ~ 18칸의 물 위 (몇 번 해 봄 — 없으면 null) */
    static Vec3 waterNear(ServerLevel level, ServerPlayer sp) {
        Vec3 look = sp.getLookAngle();
        Vec3 f = new Vec3(look.x, 0, look.z);
        f = f.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : f.normalize();
        Vec3 side = new Vec3(-f.z, 0, f.x);
        for (int i = 0; i < 8; i++) {
            double d = 6 + Fishing.rand.getAsDouble() * 12, s = (Fishing.rand.getAsDouble() - 0.5) * 10;
            Vec3 p = sp.position().add(f.scale(d)).add(side.scale(s));
            int x = (int) Math.floor(p.x), z = (int) Math.floor(p.z);
            if (!level.isLoaded(new BlockPos(x, 64, z))) continue;
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            BlockPos w = new BlockPos(x, y - 1, z);
            if (level.getFluidState(w).is(FluidTags.WATER) && level.getFluidState(w.below()).is(FluidTags.WATER)) return new Vec3(x + 0.5, y, z + 0.5);
        }
        return null;
    }
}
