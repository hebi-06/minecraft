package mmorpg.fabric.tower;

import java.util.function.Function;
import mmorpg.core.Tower;
import mmorpg.fabric.npc.NpcData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-29 무한의 탑 무대 (사용자 "무한의 탑" — 혼자 도전): 엔드 차원의 빈 공허 (가운데 섬과 바깥 섬 사이 — 로키 무대와 같은 띠) 에 둥근 층 무대 {@link Tower#slots()} 곳
 * (한 사람에 한 곳 · x 로 {@link Tower#gap()} 칸마다). 층의 테마 (10층마다 — 새벽 · 서리 · 불꽃 · 번개 · 대지 · 샘 · 공허) 가 바뀌면 같은 모양에 블록만 바꿔 다시 지음
 * (가운데 밑 표식 블록이 지금 테마).
 * <ul>
 * <li>바닥 (반지름 {@link #R}): 가운데 문장 · 고리 · 바퀴살 · 바깥 띠, 남쪽 끝 나가기 발판 (깬 뒤에만), 테 (금 점) · 기둥 여덟 (등) · 아래로 좁아지는 받침</li>
 * <li>보이지 않는 벽 · 지붕 (방벽 — 떨어지거나 도약으로 나가지 않게) · 보이지 않는 빛</li>
 * </ul>
 */
final class TowerArena {
    private TowerArena() {}

    /** 바닥 반지름 · 지붕 높이 (바닥 위 칸) */
    static final int R = 15, CEIL = 14;
    /** 들어오는 자리 (가운데에서 남쪽) · 나가기 발판 (남쪽) */
    static final double SPAWN_Z = 11.5, EXIT_Z = 13.5;

    /** 시험: 무대 차원 (기본 = TOWER.dim) · 첫 무대 가운데 (기본 = TOWER.origin) */
    static Function<MinecraftServer, ServerLevel> levelOf = s -> NpcData.levelOf(s, Tower.dim());
    static BlockPos origin = null;

    static BlockPos origin() {
        if (origin != null) return origin;
        int[] o = Tower.origin();
        return new BlockPos(o[0], o[1], o[2]);
    }

    static ServerLevel level(MinecraftServer s) {
        return s == null ? null : levelOf.apply(s);
    }

    /** 무대 k 의 가운데 (바닥 블록 자리) */
    static BlockPos center(int k) {
        return origin().offset(k * Tower.gap(), 0, 0);
    }

    static Vec3 mid(int k) {
        BlockPos c = center(k);
        return new Vec3(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5);
    }

    static Vec3 spawn(int k) {
        return mid(k).add(0, 0, SPAWN_Z);
    }

    static Vec3 exit(int k) {
        return mid(k).add(0, 0, EXIT_Z);
    }

    /** 이 사람이 있는 무대 (없으면 -1) */
    static int slotAt(ServerPlayer p) {
        if (p == null || !(p.level() instanceof ServerLevel lv) || lv != level(lv.getServer())) return -1;
        BlockPos o = origin();
        if (p.getY() < o.getY() - 40 || p.getY() > o.getY() + CEIL + 20) return -1;
        for (int k = 0; k < Tower.slots(); k++) {
            Vec3 m = mid(k);
            if (Math.hypot(p.getX() - m.x, p.getZ() - m.z) <= R + 8) return k;
        }
        return -1;
    }

    /** 이 자리 (x, y, z) 가 어느 무대 둘레인지 (돌아갈 자리가 무대 안이면 쓰지 않음) */
    static boolean near(ServerLevel lv, double x, double y, double z) {
        if (lv == null || lv != level(lv.getServer())) return false;
        BlockPos o = origin();
        if (y < o.getY() - 40 || y > o.getY() + CEIL + 20) return false;
        for (int k = 0; k < Tower.slots(); k++) {
            Vec3 m = mid(k);
            if (Math.hypot(x - m.x, z - m.z) <= R + 8) return true;
        }
        return false;
    }

    /** 이 블록 자리가 어느 무대 안인지 (부수기 · 놓기 막기) */
    static boolean inAny(ServerLevel lv, BlockPos pos) {
        if (lv == null || lv != level(lv.getServer())) return false;
        BlockPos o = origin();
        if (pos.getY() < o.getY() - 20 || pos.getY() > o.getY() + CEIL + 4) return false;
        for (int k = 0; k < Tower.slots(); k++) {
            BlockPos c = center(k);
            if (Math.hypot(pos.getX() - c.getX(), pos.getZ() - c.getZ()) <= R + 4) return true;
        }
        return false;
    }

    // ------------------------------------------------------------ 테마

    /** 테마 블록: 바닥 둘 · 고리 · 강조 · 테 · 테 위 반 블록 · 받침 위 · 깊은 받침 · 기둥 · 기둥 머리 · 등 · 표식 */
    record Palette(BlockState a, BlockState b, BlockState ring, BlockState accent, BlockState rim, BlockState rimTop, BlockState under, BlockState deep,
            BlockState pillar, BlockState cap, BlockState lamp, BlockState marker) {}

    static BlockState d(Block b) {
        return b.defaultBlockState();
    }

    /** 26.3 에는 색 블록 · 구리 블록 필드가 없음 (Blocks.WHITE_CONCRETE · WAXED_CUT_COPPER) → 이름으로 (없으면 fallback) */
    static BlockState n(String id, Block fallback) {
        return mmorpg.fabric.quest.Theater.state(id, fallback);
    }

    static final Palette[] PALETTES = {
        // 새벽 회랑 (시작 — 흰 석영 · 금)
        new Palette(d(Blocks.SMOOTH_QUARTZ), d(Blocks.QUARTZ_BRICKS), d(Blocks.CHISELED_QUARTZ_BLOCK), d(Blocks.GOLD_BLOCK), d(Blocks.POLISHED_BLACKSTONE_BRICKS),
                d(Blocks.POLISHED_BLACKSTONE_BRICK_SLAB), d(Blocks.POLISHED_DEEPSLATE), d(Blocks.DEEPSLATE_BRICKS), d(Blocks.QUARTZ_PILLAR), d(Blocks.CHISELED_QUARTZ_BLOCK),
                d(Blocks.LANTERN), n("white_concrete", Blocks.STONE)),
        // 서리 회랑 (니바리아 — 다진 얼음 · 푸른 얼음 · 눈)
        new Palette(d(Blocks.PACKED_ICE), d(Blocks.SNOW_BLOCK), d(Blocks.BLUE_ICE), d(Blocks.SEA_LANTERN), d(Blocks.CALCITE), d(Blocks.SMOOTH_QUARTZ_SLAB),
                d(Blocks.PACKED_ICE), d(Blocks.BLUE_ICE), d(Blocks.PACKED_ICE), d(Blocks.CALCITE), d(Blocks.SOUL_LANTERN), n("light_blue_concrete", Blocks.STONE)),
        // 불꽃 회랑 (포르티아 — 검은돌 · 마그마 · 금 박힌 검은돌)
        new Palette(d(Blocks.POLISHED_BLACKSTONE), d(Blocks.BLACKSTONE), d(Blocks.MAGMA_BLOCK), d(Blocks.SHROOMLIGHT), d(Blocks.GILDED_BLACKSTONE),
                d(Blocks.POLISHED_BLACKSTONE_SLAB), d(Blocks.BLACKSTONE), d(Blocks.BASALT), d(Blocks.POLISHED_BASALT), d(Blocks.RED_NETHER_BRICKS),
                d(Blocks.LANTERN), n("orange_concrete", Blocks.STONE)),
        // 번개 회랑 (라에타 — 구리 · 금 · 노란 유약)
        new Palette(n("waxed_cut_copper", Blocks.STONE_BRICKS), n("waxed_exposed_cut_copper", Blocks.STONE_BRICKS), n("yellow_glazed_terracotta", Blocks.GOLD_BLOCK), d(Blocks.GOLD_BLOCK),
                n("waxed_oxidized_cut_copper", Blocks.STONE_BRICKS), n("waxed_cut_copper_slab", Blocks.SMOOTH_STONE_SLAB), n("waxed_copper_block", Blocks.STONE_BRICKS), d(Blocks.POLISHED_DEEPSLATE),
                n("waxed_copper_block", Blocks.STONE_BRICKS), d(Blocks.GOLD_BLOCK), d(Blocks.LANTERN), n("yellow_concrete", Blocks.STONE)),
        // 대지 회랑 (그라비스 — 심층암 타일 · 진흙 벽돌 · 응회암)
        new Palette(d(Blocks.DEEPSLATE_TILES), d(Blocks.MUD_BRICKS), d(Blocks.TUFF_BRICKS), d(Blocks.OCHRE_FROGLIGHT), d(Blocks.POLISHED_TUFF),
                d(Blocks.TUFF_BRICK_SLAB), d(Blocks.PACKED_MUD), d(Blocks.DEEPSLATE), d(Blocks.TUFF_BRICKS), d(Blocks.CHISELED_TUFF), d(Blocks.LANTERN),
                n("brown_concrete", Blocks.STONE)),
        // 샘의 회랑 (생명의 신 — 프리즈머린 · 바다 랜턴)
        new Palette(d(Blocks.PRISMARINE_BRICKS), d(Blocks.PRISMARINE), d(Blocks.DARK_PRISMARINE), d(Blocks.SEA_LANTERN), d(Blocks.DARK_PRISMARINE),
                d(Blocks.DARK_PRISMARINE_SLAB), d(Blocks.PRISMARINE), d(Blocks.DARK_PRISMARINE), d(Blocks.PRISMARINE_BRICKS), d(Blocks.SEA_LANTERN),
                d(Blocks.SOUL_LANTERN), n("cyan_concrete", Blocks.STONE)),
        // 공허 회랑 (흑요석 · 우는 흑요석 · 퍼퍼 · 자수정)
        new Palette(d(Blocks.OBSIDIAN), d(Blocks.END_STONE_BRICKS), d(Blocks.CRYING_OBSIDIAN), d(Blocks.AMETHYST_BLOCK), d(Blocks.PURPUR_BLOCK),
                d(Blocks.PURPUR_SLAB), d(Blocks.OBSIDIAN), d(Blocks.CRYING_OBSIDIAN), d(Blocks.PURPUR_PILLAR), d(Blocks.AMETHYST_BLOCK), d(Blocks.SOUL_LANTERN),
                n("purple_concrete", Blocks.STONE))
    };

    static Palette palette(int theme) {
        return PALETTES[Math.floorMod(theme, PALETTES.length)];
    }

    // ------------------------------------------------------------ 짓기

    /** 무대 k 를 그 테마로 (이미 그 테마면 그대로) — 새로 지었으면 true */
    static boolean build(ServerLevel level, int k, int theme) {
        BlockPos c = center(k);
        int reach = R + 4;
        for (int cx = (c.getX() - reach) >> 4; cx <= (c.getX() + reach) >> 4; cx++) {
            for (int cz = (c.getZ() - reach) >> 4; cz <= (c.getZ() + reach) >> 4; cz++) level.getChunk(cx, cz);
        }
        Palette p = palette(theme);
        BlockPos mark = c.below(2);
        if (level.getBlockState(mark).is(p.marker().getBlock()) && level.getBlockState(c.below(3)).is(Blocks.REINFORCED_DEEPSLATE)) return false;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double dd = Math.hypot(dx, dz);
                double ang = Math.toDegrees(Math.atan2(dz, dx));
                int x = c.getX() + dx, z = c.getZ() + dz, y = c.getY();
                if (dd <= R + 0.5) {
                    set(level, m, x, y, z, floor(p, dd, ang, dx, dz));
                    for (int h = 1; h <= CEIL; h++) set(level, m, x, y + h, z, Blocks.AIR.defaultBlockState());
                } else if (dd <= R + 1.5) {
                    set(level, m, x, y, z, Math.floorMod(Math.round(ang / 7.5), 3) == 0 ? p.accent() : p.rim());
                    set(level, m, x, y + 1, z, p.rimTop());
                    for (int h = 2; h <= CEIL; h++) set(level, m, x, y + h, z, Blocks.AIR.defaultBlockState());
                }
                // 받침 (아래로 좁아짐)
                if (dd <= R + 1.5) {
                    int depth = 1 + (int) ((R + 1.5 - dd) * 0.55);
                    for (int h = 1; h <= depth; h++) {
                        BlockState st = h == 1 ? p.under() : h == depth ? p.deep() : (Math.floorMod(dx * 7 + dz * 13 + h * 5, 9) == 0 ? p.deep() : p.under());
                        set(level, m, x, y - h, z, st);
                    }
                }
                // 보이지 않는 벽 · 지붕
                if (dd > R + 1.5 && dd <= R + 2.5) for (int h = 1; h <= CEIL; h++) set(level, m, x, y + h, z, Blocks.BARRIER.defaultBlockState());
                if (dd <= R + 2.5) set(level, m, x, y + CEIL + 1, z, Blocks.BARRIER.defaultBlockState());
            }
        }
        // 기둥 여덟 (테 위) · 등 · 기둥 사이 아래로 늘어진 사슬 등
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(22.5 + i * 45);
            int x = c.getX() + (int) Math.round(Math.cos(a) * (R + 1));
            int z = c.getZ() + (int) Math.round(Math.sin(a) * (R + 1));
            for (int h = 1; h <= 5; h++) set(level, m, x, c.getY() + h, z, p.pillar());
            set(level, m, x, c.getY() + 6, z, p.cap());
            set(level, m, x, c.getY() + 7, z, p.lamp().hasProperty(LanternBlock.HANGING) ? p.lamp().setValue(LanternBlock.HANGING, false) : p.lamp());
            double b = Math.toRadians(i * 45);
            int hx = c.getX() + (int) Math.round(Math.cos(b) * (R - 2));
            int hz = c.getZ() + (int) Math.round(Math.sin(b) * (R - 2));
            int depth = 1 + (int) ((R + 1.5 - (R - 2)) * 0.55);
            for (int h = 1; h <= 3; h++) set(level, m, hx, c.getY() - depth - h, hz, Blocks.IRON_CHAIN.defaultBlockState());
            BlockState hang = p.lamp().hasProperty(LanternBlock.HANGING) ? p.lamp().setValue(LanternBlock.HANGING, true) : p.lamp();
            set(level, m, hx, c.getY() - depth - 4, hz, hang);
        }
        // 보이지 않는 빛
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(i * 45);
            set(level, m, c.getX() + (int) Math.round(Math.cos(a) * 8), c.getY() + 4, c.getZ() + (int) Math.round(Math.sin(a) * 8), Blocks.LIGHT.defaultBlockState());
            set(level, m, c.getX() + (int) Math.round(Math.cos(a) * 13), c.getY() + 3, c.getZ() + (int) Math.round(Math.sin(a) * 13), Blocks.LIGHT.defaultBlockState());
        }
        set(level, m, c.getX(), c.getY() + 6, c.getZ(), Blocks.LIGHT.defaultBlockState());
        set(level, m, mark.getX(), mark.getY(), mark.getZ(), p.marker());
        set(level, m, c.getX(), c.getY() - 3, c.getZ(), Blocks.REINFORCED_DEEPSLATE.defaultBlockState());
        return true;
    }

    /** 바닥 무늬: 가운데 강조 · 고리 · 바퀴살 · 금 점 고리 · 바깥 띠 · 남쪽 들어오는 줄 · 나가기 발판 */
    static BlockState floor(Palette p, double dd, double ang, int dx, int dz) {
        if (dz == (int) Math.floor(EXIT_Z) && Math.abs(dx) <= 1) return p.accent();
        if (dx == 0 && dz >= 7 && dz <= 12) return p.ring();
        if (dd < 1.5) return p.accent();
        if (dd < 3.0) return p.ring();
        if (dd < 4.0) return p.b();
        double spoke = Math.abs(((ang % 45) + 45) % 45 - 22.5);
        if (dd < 9.5) return spoke > 22.5 - Math.toDegrees(0.55 / Math.max(1, dd)) ? p.b() : p.a();
        if (dd < 10.5) return spoke > 22.5 - Math.toDegrees(0.7 / dd) ? p.accent() : p.ring();
        if (dd < 13.5) return p.a();
        return p.b();
    }

    private static void set(ServerLevel level, BlockPos.MutableBlockPos m, int x, int y, int z, BlockState st) {
        m.set(x, y, z);
        if (level.getBlockState(m) != st) level.setBlock(m, st, 2);
    }
}
