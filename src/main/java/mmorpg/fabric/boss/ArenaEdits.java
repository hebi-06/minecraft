package mmorpg.fabric.boss;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-04 보스 새 패턴이 싸움 중에 바꾸는 필드 블록 (밀 이랑이 타고 · 말뚝이 살아나고 · 바위 기둥이 쓰러지고 …): 바꾸기 전 모습을 칸마다 한 번 적어 두고
 * 싸움이 끝나면 모두 되돌림 ({@link #restore}). 놓기는 짓기와 같은 방식 (이웃을 건드리지 않음 — {@link ArenaBuild#FLAGS}).
 */
public final class ArenaEdits {
    /** 바꾼 칸 → 처음 모습 */
    public final Map<BlockPos, BlockState> changed = new LinkedHashMap<>();

    /** 칸 하나를 바꿈 (그 자리의 지금 모습을 한 번만 적음). 불러오지 않은 칸이면 아무것도 안 함 */
    public void set(ServerLevel dim, BlockPos pos, BlockState s) {
        if (!dim.isLoaded(pos)) return;
        changed.putIfAbsent(pos.immutable(), dim.getBlockState(pos));
        dim.setBlock(pos, s, ArenaBuild.FLAGS);
    }

    public void set(ServerLevel dim, Arena.Cell c, BlockState s) {
        set(dim, new BlockPos(c.x(), c.y(), c.z()), s);
    }

    /** 바꾼 칸을 처음 모습으로 (싸움 끝) */
    public void restore(ServerLevel dim) {
        for (Map.Entry<BlockPos, BlockState> e : changed.entrySet()) {
            if (dim.isLoaded(e.getKey())) dim.setBlock(e.getKey(), e.getValue(), ArenaBuild.FLAGS);
        }
        changed.clear();
    }

    /** 묶음을 설계대로 다시 놓음 (적은 처음 모습도 지움 — 이미 설계 모습) */
    public void placeGroup(ServerLevel dim, Arena.Group g) {
        for (Arena.Cell c : g.cells()) {
            ArenaBlocks.place(dim, c);
            changed.remove(new BlockPos(c.x(), c.y(), c.z()));
        }
    }

    /** 설계대로 다시 놓음 (싸움 시작 — 지난 싸움이 바꾼 채 남았을 수 있음: 서버가 싸움 중에 꺼졌을 때) */
    public static void placePlan(ServerLevel dim, Arena.Group g) {
        for (Arena.Cell c : g.cells()) ArenaBlocks.place(dim, c);
    }

    /** from → to 사이 (가로, 0.4칸마다) 에 단단한 블록 (바닥 floorY 에서 dy 층) 이 있으면 true — 엄폐물 (건초 더미 · 바위 기둥 · 무더기 …) */
    public static boolean covered(ServerLevel dim, double floorY, Vec3 from, Vec3 to, int dy) {
        double L = Math.hypot(to.x - from.x, to.z - from.z);
        int n = (int) Math.ceil(L / 0.4);
        int y = (int) Math.floor(floorY) + dy;
        for (int i = 1; i < n; i++) {
            double t = (double) i / n;
            BlockPos pos = BlockPos.containing(from.x + (to.x - from.x) * t, y, from.z + (to.z - from.z) * t);
            if (!dim.isLoaded(pos)) continue;
            if (!dim.getBlockState(pos).getCollisionShape(dim, pos).isEmpty()) return true;
        }
        return false;
    }
}
