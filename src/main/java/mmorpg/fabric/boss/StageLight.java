package mmorpg.fabric.boss;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 2027-01-01 지은 무대의 블록 빛 점검. 필드를 다 짓자마자 붙잡은 땅을 놓으면 청크가 내려가면서 아직 줄 서 있던 빛 계산이 함께 사라져, 기둥 · 바닥 몇 청크가 어두운 채로
 * 저장됨 (발드르의 전당 영상 CI 53140758829: 같은 전당인데 실행마다 다른 쪽 기둥이 회색 — 엔드는 하늘 빛이 없어 바로 보임).
 * <ul>
 *   <li>다 지은 뒤 ({@link #settle}) 땅을 조금 더 붙잡고, 어두운 자리가 없을 때까지 {@link #repair} 한 다음 놓음.</li>
 *   <li>레이드 무대에 사람이 들어올 때도 ({@link #arrived}) 한 번 봄 — 예전에 어두운 채로 저장된 무대 (로키) 도 고쳐짐.</li>
 * </ul>
 * 어두운 자리 = 빛나는 블록인데 곁의 빈칸이 어두운 곳 · 청크 경계에서 이웃한 빈칸의 빛이 둘 이상 차이 나는 곳. 그 자리에서 빛을 다시 계산하게 하면 (checkBlock) 빛이 이어 퍼짐.
 */
public final class StageLight {
    private StageLight() {}

    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-arena");

    /** 이만큼 밝은 블록만 빛나는 블록으로 봄 */
    private static final int SOURCE = 8;
    private static final int LIMIT = 20_000;
    /** 다 지은 뒤 붙잡아 두는 틱 (어두운 자리가 없어도 · 있으면 길게) · 보는 간격 */
    private static final int HOLD = 100, HOLD_MAX = 1200, EVERY = 40;

    private static final class Settle {
        final Arena.Altar altar;
        final ServerLevel level;
        final String area;
        int age;
        int fixed;

        Settle(Arena.Altar altar, ServerLevel level, String area) {
            this.altar = altar;
            this.level = level;
            this.area = area;
        }
    }

    private static final List<Settle> SETTLING = new ArrayList<>();
    /** 이번 서버에서 사람이 들어올 때 본 무대 */
    private static final java.util.Set<Arena.Altar> SEEN = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    /** 시험 · 영상: 고친 자리 수 (모두) */
    public static long repaired;

    static void clear() {
        SETTLING.clear();
        SEEN.clear();
    }

    private static double half(Arena.Altar a) {
        return Arena.arenaSize(a).radius() + 4 + Arena.margin(a);
    }

    private static int low(Arena.Altar a) {
        return a.y - 24;
    }

    private static int high(Arena.Altar a) {
        return a.y + Arena.arenaSize(a).height();
    }

    /** 영상 · 시험: 그 무대의 어두운 자리 수 (지금 불러온 청크) */
    public static int darkCount(Arena.Altar a) {
        ServerLevel level = Arena.levelOf(a);
        return level == null ? -1 : dark(level, Arena.arenaCenter(a), half(a), low(a), high(a)).size();
    }

    /** 다 지은 필드: 빛 계산이 끝날 때까지 땅을 붙잡아 둠 (area = 지을 때 붙잡은 이름, 없으면 null) */
    static void settle(Arena.Altar a, ServerLevel level, String area) {
        SETTLING.add(new Settle(a, level, area));
    }

    /** 레이드 무대에 사람이 들어옴: 서버가 켜진 뒤 처음이면 땅이 불러와진 뒤 한 번 봄 */
    public static void arrived(Arena.Altar a) {
        ServerLevel level = Arena.levelOf(a);
        if (level == null || !SEEN.add(a)) return;
        settle(a, level, Ticking.holdArea(level, Arena.arenaCenter(a), half(a), "l"));
    }

    /** ArenaBuild 의 틱 */
    static void tick() {
        for (Iterator<Settle> it = SETTLING.iterator(); it.hasNext();) {
            Settle s = it.next();
            if (++s.age % EVERY != 0) continue;
            int n;
            try {
                n = repair(s.level, Arena.arenaCenter(s.altar), half(s.altar), low(s.altar), high(s.altar));
            } catch (RuntimeException e) {
                LOG.warn("[mmorpg] stage light " + s.altar, e);
                n = 0;
            }
            s.fixed += n;
            if (s.age < HOLD || n > 0 && s.age < HOLD_MAX) continue;
            it.remove();
            Ticking.releaseArea(s.area);
            if (s.fixed > 0) LOG.info("[mmorpg] stage light {}: {} dark spots recomputed, {} left after {} ticks", s.altar, s.fixed, n, s.age);
        }
    }

    /** 어두운 자리를 찾아 그 자리의 빛을 다시 계산하게 함 → 찾은 수 (불러온 청크만) */
    public static int repair(ServerLevel level, Vec3 c, double half, int y0, int y1) {
        List<BlockPos> dark = dark(level, c, half, y0, y1);
        var light = level.getChunkSource().getLightEngine();
        for (BlockPos p : dark) light.checkBlock(p);
        repaired += dark.size();
        return dark.size();
    }

    /** 어두운 자리 (위 설명) */
    public static List<BlockPos> dark(ServerLevel level, Vec3 c, double half, int y0, int y1) {
        List<BlockPos> out = new ArrayList<>();
        int lo = Math.max(level.getMinY(), y0);
        int hi = Math.min(level.getMinY() + level.getHeight() - 1, y1);
        int cx0 = Math.floorDiv((int) Math.floor(c.x - half), 16);
        int cx1 = Math.floorDiv((int) Math.floor(c.x + half), 16);
        int cz0 = Math.floorDiv((int) Math.floor(c.z - half), 16);
        int cz1 = Math.floorDiv((int) Math.floor(c.z + half), 16);
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                sources(level, chunk, cx, cz, lo, hi, out);
                if (cx > cx0 && level.getChunkSource().getChunkNow(cx - 1, cz) != null) border(level, cx * 16, cz * 16, true, lo, hi, out);
                if (cz > cz0 && level.getChunkSource().getChunkNow(cx, cz - 1) != null) border(level, cx * 16, cz * 16, false, lo, hi, out);
                if (out.size() >= LIMIT) return out;
            }
        }
        return out;
    }

    private static int glow(ServerLevel level, BlockPos p) {
        return level.getBrightness(LightLayer.BLOCK, p);
    }

    /** 빛나는 블록 곁의 빈칸이 어두운 곳 */
    private static void sources(ServerLevel level, LevelChunk chunk, int cx, int cz, int lo, int hi, List<BlockPos> out) {
        BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos();
        for (int sy = Math.floorDiv(lo, 16); sy <= Math.floorDiv(hi, 16); sy++) {
            LevelChunkSection s = chunk.getSection(chunk.getSectionIndex(Math.max(lo, sy * 16)));
            if (s.hasOnlyAir() || !s.maybeHas(st -> st.getLightEmission() >= SOURCE)) continue;
            for (int i = 0; i < 4096; i++) {
                int x = i & 15;
                int z = i >> 4 & 15;
                int y = i >> 8 & 15;
                BlockState st = s.getBlockState(x, y, z);
                int e = st.getLightEmission();
                if (e < SOURCE) continue;
                BlockPos p = new BlockPos(cx * 16 + x, sy * 16 + y, cz * 16 + z);
                for (Direction d : Direction.values()) {
                    n.setWithOffset(p, d);
                    if (!level.isLoaded(n) || !level.getBlockState(n).isAir() || glow(level, n) >= e - 1) continue;
                    out.add(p);
                    break;
                }
            }
        }
    }

    /** 청크 경계 (서쪽 또는 북쪽 면) 에서 이웃한 두 빈칸의 빛이 둘 이상 차이 나는 곳 — 어두운 쪽 */
    private static void border(ServerLevel level, int x0, int z0, boolean west, int lo, int hi, List<BlockPos> out) {
        BlockPos.MutableBlockPos a = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos b = new BlockPos.MutableBlockPos();
        for (int y = lo; y <= hi; y++) {
            for (int k = 0; k < 16; k++) {
                a.set(west ? x0 : x0 + k, y, west ? z0 + k : z0);
                b.set(west ? x0 - 1 : x0 + k, y, west ? z0 + k : z0 - 1);
                int la = glow(level, a);
                int lb = glow(level, b);
                if (Math.abs(la - lb) <= 1 || !level.getBlockState(a).isAir() || !level.getBlockState(b).isAir()) continue;
                out.add((la < lb ? a : b).immutable());
            }
        }
    }
}
