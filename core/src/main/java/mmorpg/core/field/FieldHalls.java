package mmorpg.core.field;

import static mmorpg.core.field.FieldCivic.archTop;
import static mmorpg.core.field.FieldCivic.archTopZ;
import static mmorpg.core.field.FieldCivic.hanging;
import static mmorpg.core.field.FieldCivic.stair;

/**
 * 2026-12-22 한마당 건물 둘째 묶음 (사용자 카드 "왕성 · 훈련장 · 룬 공방 · 여관" — 길드 · 마탑 · 시전과 같은 방식: 잘 지은 마크 건축에서 되풀이되는
 * 실루엣 · 깊이 · 아래가 어두운 그러데이션 · 빛 블록 · 둘레 소품, claude/capital-landmarks.md). 설계 좌표는 앞 = +z (Blueprint 가 돌림).
 */
public final class FieldHalls {
    private FieldHalls() {}

    static final String STONE = FieldCivic.STONE;
    static final String STONE_LOW = FieldCivic.STONE_LOW;
    static final String TRIM = FieldCivic.TRIM;
    static final String PLASTER = FieldCivic.PLASTER;
    static final String BEAM = "minecraft:stripped_dark_oak_log";
    static final String POST = "minecraft:dark_oak_log";

    // ------------------------------------------------------------------ 여관

    public static final int INN_W = 15;
    public static final int INN_D = 21;

    /**
     * 여관 「바람 쉬는 집」 (잉그리드 · 폭 15 · 길이 21 — 앞 z 20 이 큰길): 아래층 돌 (맨 아래 이끼 돌 · 모서리 기둥 · 창턱 · 문 위 차양) / 위층 나무 뼈대
     * 흰 벽 (앞 · 옆으로 1칸 내밈 · 창마다 화분) / 앞 발코니 (기둥 둘 · 난간) / 짙은 참나무 맞배 지붕 (용마루 앞뒤 · 지붕창 넷 · 박공 둥근 창) / 벽돌 굴뚝 둘
     * (연기) / 옆으로 내민 등 걸이 / 앞 마당 (탁자 둘 · 걸상 · 통 · 꽃 · 등 기둥). 안: 술 판 (뒤 벽 통 · 양조대) · 탁자 넷 · 벽난로 · 샹들리에 · 위층 침상.
     */
    public static void inn(Blueprint b, String npc) {
        final int W = INN_W;
        final int D = INN_D;
        final int B = 15; // 몸채 앞 벽 z (그 앞 16 ~ 20 은 마당)
        final int c = W / 2;
        final String roofS = "minecraft:dark_oak_stairs";
        b.air(-2, 1, -2, W + 1, 26, D);
        b.fill(-1, -3, -1, W, -1, D - 1, "minecraft:cobblestone");
        b.fill(0, 0, 0, W - 1, 0, B, "minecraft:spruce_planks");
        b.fill(-1, 0, B + 1, W, 0, D - 1, "minecraft:stone_bricks|minecraft:polished_andesite|minecraft:stone_bricks|minecraft:andesite|minecraft:cobblestone");
        b.fill(c - 1, 0, B + 1, c + 1, 0, D - 1, "minecraft:polished_andesite");
        // ---------------------------------------------------------------- 아래층 돌 (1 ~ 5)
        b.walls(0, 1, 0, W - 1, 2, B, STONE_LOW);
        b.walls(0, 3, 0, W - 1, 5, B, STONE);
        for (int[] q : new int[][] {{0, 0}, {W - 1, 0}, {0, B}, {W - 1, B}}) b.fill(q[0], 1, q[1], q[0], 5, q[1], TRIM);
        // 창 (앞 둘 · 옆 셋씩): 판유리 · 아래 턱 · 위 둥근 머리
        for (int x0 : new int[] {2, W - 5}) {
            b.fill(x0, 2, B, x0 + 2, 3, B, "minecraft:glass_pane");
            b.fill(x0, 1, B + 1, x0 + 2, 1, B + 1, "minecraft:stone_brick_slab[type=top]");
            b.set(x0, 4, B, stair("minecraft:stone_brick_stairs", "west", true));
            b.set(x0 + 2, 4, B, stair("minecraft:stone_brick_stairs", "east", true));
        }
        for (int z0 : new int[] {2, 6, 10}) {
            for (int x : new int[] {0, W - 1}) {
                b.fill(x, 2, z0, x, 3, z0 + 1, "minecraft:glass_pane");
                archTopZ(b, x, z0, z0 + 1, 4, "minecraft:stone_brick_stairs");
            }
        }
        // 문 (가운데 · 나무 문틀 · 위 빛 창) · 차양 (기둥 둘 · 반 블록)
        b.fill(c - 1, 1, B, c + 1, 3, B, "minecraft:stripped_spruce_log[axis=y]");
        b.set(c, 1, B, "minecraft:spruce_door[facing=south,half=lower,hinge=left,open=false]");
        b.set(c, 2, B, "minecraft:spruce_door[facing=south,half=upper,hinge=left,open=false]");
        b.set(c, 3, B, "minecraft:glass_pane");
        b.fill(c - 1, 4, B, c + 1, 4, B, BEAM + "[axis=x]");
        b.fill(c - 2, 5, B + 1, c + 2, 5, B + 2, "minecraft:spruce_slab[type=top]");
        b.fill(c - 2, 5, B + 3, c + 2, 5, B + 3, stair("minecraft:spruce_stairs", "north", false));
        for (int x : new int[] {c - 2, c + 2}) b.fill(x, 1, B + 2, x, 4, B + 2, "minecraft:spruce_fence");
        b.set(c, 4, B + 1, "minecraft:lantern[hanging=true]");
        // ---------------------------------------------------------------- 위층 (6 ~ 10 — 앞 · 옆으로 1칸 내밈)
        int xl = -1;
        int xr = W;
        int zf = B + 1;
        b.fill(xl, 6, 0, xr, 6, zf, "minecraft:spruce_planks");
        b.fill(xl, 6, -1, xr, 6, -1, stair("minecraft:spruce_stairs", "south", true));
        b.walls(xl, 7, 0, xr, 10, zf, PLASTER);
        for (int z = 0; z <= zf; z += 3) {
            b.fill(xl, 7, z, xl, 10, z, POST + "[axis=y]");
            b.fill(xr, 7, z, xr, 10, z, POST + "[axis=y]");
        }
        b.fill(xl, 7, zf, xl, 10, zf, POST + "[axis=y]");
        b.fill(xr, 7, zf, xr, 10, zf, POST + "[axis=y]");
        for (int x = xl; x <= xr; x += 4) {
            b.fill(x, 7, 0, x, 10, 0, POST + "[axis=y]");
            b.fill(x, 7, zf, x, 10, zf, POST + "[axis=y]");
        }
        b.fill(xl, 10, 0, xr, 10, 0, BEAM + "[axis=x]");
        b.fill(xl, 10, zf, xr, 10, zf, BEAM + "[axis=x]");
        b.fill(xl, 10, 1, xl, 10, zf - 1, BEAM + "[axis=z]");
        b.fill(xr, 10, 1, xr, 10, zf - 1, BEAM + "[axis=z]");
        // 위층 창 (2칸) · 창턱의 화분
        String[] pots = {"minecraft:potted_red_tulip", "minecraft:potted_oxeye_daisy", "minecraft:potted_cornflower", "minecraft:potted_allium"};
        int pi = 0;
        for (int z = 1; z + 1 < zf; z += 3) {
            for (int[] s : new int[][] {{xl, -1}, {xr, 1}}) {
                b.fill(s[0], 8, z, s[0], 9, z + 1, "minecraft:glass_pane");
                b.fill(s[0] + s[1], 7, z, s[0] + s[1], 7, z + 1, "minecraft:spruce_slab[type=top]");
                b.set(s[0] + s[1], 8, z + (pi % 2), pots[pi++ % pots.length]);
            }
        }
        for (int x0 : new int[] {xl + 1, xr - 3}) {
            b.fill(x0 + 1, 8, zf, x0 + 2, 9, zf, "minecraft:glass_pane");
        }
        // 앞 발코니 (바닥 6 · 난간 7 · 기둥 둘) · 나가는 문
        b.fill(c - 4, 6, zf + 1, c + 4, 6, zf + 2, "minecraft:spruce_slab[type=top]");
        b.fill(c - 4, 7, zf + 2, c + 4, 7, zf + 2, "minecraft:spruce_fence");
        b.fill(c - 4, 7, zf + 1, c - 4, 7, zf + 1, "minecraft:spruce_fence");
        b.fill(c + 4, 7, zf + 1, c + 4, 7, zf + 1, "minecraft:spruce_fence");
        for (int x : new int[] {c - 4, c + 4}) b.fill(x, 1, zf + 2, x, 5, zf + 2, "minecraft:stripped_spruce_log[axis=y]");
        b.set(c, 7, zf, "minecraft:spruce_door[facing=south,half=lower,hinge=left,open=false]");
        b.set(c, 8, zf, "minecraft:spruce_door[facing=south,half=upper,hinge=left,open=false]");
        b.set(c - 3, 8, zf + 2, "minecraft:lantern[hanging=false]");
        b.set(c + 3, 8, zf + 2, "minecraft:lantern[hanging=false]");
        // ---------------------------------------------------------------- 지붕 (11 ~ 20 — 용마루 x = c, 앞뒤 박공)
        int ry = 11;
        int top = ry;
        for (int k = 0; ; k++) {
            int lx = xl - 1 + k;
            int rx = xr + 1 - k;
            int y = ry + k;
            if (lx >= rx) {
                b.fill(c, y, -1, c, y, zf + 1, "minecraft:dark_oak_slab[type=bottom]");
                top = y;
                break;
            }
            b.fill(lx, y, -1, lx, y, zf + 1, stair(roofS, "east", false));
            b.fill(rx, y, -1, rx, y, zf + 1, stair(roofS, "west", false));
            if (k > 0) {
                b.fill(lx, y - 1, -1, lx, y - 1, zf + 1, stair(roofS, "west", true));
                b.fill(rx, y - 1, -1, rx, y - 1, zf + 1, stair(roofS, "east", true));
            }
            if (lx + 1 <= rx - 1) {
                b.fill(lx + 1, y, 0, rx - 1, y, 0, PLASTER);
                b.fill(lx + 1, y, zf, rx - 1, y, zf, PLASTER);
            }
        }
        // 박공 뼈대 · 둥근 창 (앞 · 뒤)
        for (int z : new int[] {0, zf}) {
            b.fill(c, ry, z, c, top - 2, z, POST + "[axis=y]");
            b.fill(xl + 2, ry, z, xr - 2, ry, z, BEAM + "[axis=x]");
            b.fill(c - 1, ry + 3, z, c + 1, ry + 4, z, "minecraft:glass_pane");
            b.set(c, ry + 3, z, POST + "[axis=y]");
            b.set(c, ry + 4, z, POST + "[axis=y]");
        }
        b.set(c, ry + 6, zf + 1, "minecraft:yellow_wall_banner[facing=south]");
        // 지붕창 (양쪽 둘씩 — z 3 ~ 5 · 10 ~ 12)
        for (int z0 : new int[] {3, 10}) {
            for (int side = 0; side < 2; side++) {
                int x0 = side == 0 ? 1 : W - 2;
                String outF = side == 0 ? "west" : "east";
                b.fill(x0, ry + 1, z0, x0, ry + 3, z0 + 2, PLASTER);
                b.fill(x0, ry + 1, z0 + 1, x0, ry + 2, z0 + 1, "minecraft:glass_pane");
                b.set(x0, ry + 4, z0, stair(roofS, "south", false));
                b.set(x0, ry + 4, z0 + 2, stair(roofS, "north", false));
                b.set(x0, ry + 4, z0 + 1, "minecraft:dark_oak_planks");
                b.set(x0, ry + 5, z0 + 1, "minecraft:dark_oak_slab[type=bottom]");
                b.fill(x0 + (side == 0 ? -1 : 1), ry + 1, z0, x0 + (side == 0 ? -1 : 1), ry + 1, z0 + 2,
                        "minecraft:spruce_trapdoor[facing=" + outF + ",half=top,open=false]");
            }
        }
        // 굴뚝 둘 (두 칸 · 아래 돌 · 벽돌 · 꼭대기 테 · 연기): 왼쪽 벽 밖 (벽난로 자리 — z 7 · 8) · 뒤 벽 밖 (x W-4 · W-3)
        for (int[] q : new int[][] {{xl - 1, 7, 0, 1}, {W - 4, -1, 1, 0}}) {
            for (int i = 0; i < 2; i++) {
                int x = q[0] + q[2] * i;
                int z = q[1] + q[3] * i;
                b.fill(x, 1, z, x, 2, z, "minecraft:stone_bricks|minecraft:mossy_stone_bricks");
                b.fill(x, 3, z, x, top + 1, z, "minecraft:bricks");
                b.set(x, top + 2, z, "minecraft:stone_bricks");
            }
            b.set(q[0], top + 3, q[1], "minecraft:campfire[lit=true,signal_fire=false]");
            b.set(q[0] + q[2], top + 3, q[1] + q[3], "minecraft:stone_brick_slab[type=bottom]");
        }
        // 옆으로 내민 등 걸이 (오른쪽 벽 앞 귀)
        b.fill(xr + 1, 9, zf - 1, xr + 2, 9, zf - 1, "minecraft:spruce_fence");
        b.set(xr + 2, 8, zf - 1, "minecraft:lantern[hanging=true]");
        // ---------------------------------------------------------------- 앞 마당: 탁자 둘 · 걸상 · 통 · 꽃 · 등 기둥
        for (int x0 : new int[] {1, W - 2}) {
            b.set(x0, 1, B + 3, "minecraft:spruce_fence");
            b.set(x0, 2, B + 3, "minecraft:spruce_pressure_plate");
            b.set(x0 - 1, 1, B + 3, stair("minecraft:spruce_stairs", "west", false));
            b.set(x0 + 1, 1, B + 3, stair("minecraft:spruce_stairs", "east", false));
        }
        b.set(0, 1, B + 1, "minecraft:barrel[facing=up]");
        b.set(0, 2, B + 1, "minecraft:barrel[facing=up]");
        b.set(W - 1, 1, B + 1, "minecraft:barrel[facing=up]");
        for (int x = -1; x <= W; x++) {
            if (Math.abs(x - c) <= 2) continue;
            b.set(x, 1, D - 1, "minecraft:spruce_trapdoor[facing=south,half=bottom,open=true]");
        }
        String[] flowers = {"minecraft:poppy", "minecraft:dandelion", "minecraft:blue_orchid", "minecraft:oxeye_daisy", "minecraft:azure_bluet"};
        for (int x = -1; x <= W; x++) {
            if (Math.abs(x - c) <= 2) continue;
            b.set(x, 0, D - 2, "minecraft:grass_block");
            b.set(x, 1, D - 2, flowers[Math.floorMod(x * 7, flowers.length)]);
        }
        for (int x : new int[] {c - 3, c + 3}) {
            b.set(x, 1, D - 1, "minecraft:polished_andesite");
            b.fill(x, 2, D - 1, x, 3, D - 1, "minecraft:dark_oak_fence");
            b.set(x, 4, D - 1, "minecraft:lantern[hanging=false]");
        }
        // ---------------------------------------------------------------- 안: 술 판 (z 3) · 뒤 벽 통 · 탁자 넷 · 벽난로 (왼벽) · 샹들리에 · 사다리 · 위층 침상
        b.fill(2, 1, 3, W - 3, 1, 3, stair("minecraft:spruce_stairs", "north", true));
        b.fill(2, 1, 1, W - 3, 2, 1, "minecraft:barrel[facing=south]");
        b.set(3, 2, 3, "minecraft:brewing_stand");
        b.set(W - 4, 2, 3, "minecraft:flower_pot");
        b.fill(2, 3, 1, W - 3, 3, 1, "minecraft:spruce_slab[type=bottom]");
        for (int[] t : new int[][] {{3, 7}, {W - 4, 7}, {3, 11}, {W - 4, 11}}) {
            b.set(t[0], 1, t[1], "minecraft:spruce_fence");
            b.set(t[0], 2, t[1], "minecraft:spruce_pressure_plate");
            b.set(t[0] - 1, 1, t[1], stair("minecraft:spruce_stairs", "west", false));
            b.set(t[0] + 1, 1, t[1], stair("minecraft:spruce_stairs", "east", false));
        }
        b.fill(0, 1, 7, 0, 4, 9, "minecraft:bricks");
        b.set(1, 1, 8, "minecraft:campfire[lit=true,signal_fire=false]");
        b.set(1, 1, 7, "minecraft:bricks");
        b.set(1, 1, 9, "minecraft:bricks");
        b.fill(1, 2, 7, 1, 2, 9, "minecraft:brick_slab[type=top]");
        hanging(b, c, 5, 7, 1);
        hanging(b, c, 5, 11, 1);
        b.fill(W - 2, 1, B - 1, W - 2, 6, B - 1, "minecraft:ladder[facing=north]");
        for (int z : new int[] {4, 8, 12}) {
            b.set(1, 7, z, "minecraft:red_bed[facing=north,part=foot]");
            b.set(1, 7, z - 1, "minecraft:red_bed[facing=north,part=head]");
            if (z > 8) continue;
            b.set(W - 2, 7, z, "minecraft:blue_bed[facing=north,part=foot]");
            b.set(W - 2, 7, z - 1, "minecraft:blue_bed[facing=north,part=head]");
        }
        hanging(b, c, 10, 8, 1);
        if (npc != null) b.mark(npc, c + 0.5, 1, 2.5, "south");
    }

    // ------------------------------------------------------------------ 룬 공방 (스타브 교회 모양)

    public static final int RUNE_W = 17;
    public static final int RUNE_D = 13;

    /**
     * 룬 공방 (에이빈드 · 폭 17 · 길이 13, 가운데 (0, 0) — 앞 = +z 큰길): 북쪽 나라의 나무 교회 (스타브) 모양 — 돌 받침 위 검은 나무 기둥 벽 · 둘레 낮은 처마
     * 회랑 · 세 단으로 올라가는 가파른 지붕 · 단마다 박공 끝에 용머리 · 꼭대기 뾰족탑 · 좁은 창에 푸른 빛 (룬). 둘레: 빛이끼 낀 룬돌 다섯 · 룬을 벼리는 화덕
     * (풀무 · 모루 · 숫돌 · 모닥불 차양). 안: 룬 판 탁자 · 책장 · 마법 부여대.
     */
    public static void runeHall(Blueprint b, String npc) {
        final String wood = "minecraft:stripped_dark_oak_log[axis=y]";
        final String shingle = "minecraft:spruce_stairs";
        final String rune = "minecraft:cyan_stained_glass";
        final String glow = "minecraft:sea_lantern";
        b.air(-9, 1, -7, 9, 30, 7);
        b.fill(-8, -3, -6, 8, -1, 6, "minecraft:cobblestone");
        b.fill(-8, 0, -6, 8, 0, 6, "minecraft:coarse_dirt|minecraft:podzol|minecraft:moss_block|minecraft:coarse_dirt");
        // 돌 받침 (11 × 11)
        b.fill(-5, 0, -5, 5, 0, 5, "minecraft:mossy_cobblestone|minecraft:cobblestone|minecraft:stone_bricks|minecraft:mossy_stone_bricks");
        b.fill(-4, 0, -4, 4, 0, 4, "minecraft:spruce_planks");
        // ---------------------------------------------------------------- 1단 몸채 (7 × 7 · 1 ~ 5) · 둘레 회랑 (처마 4 · 기둥)
        b.walls(-3, 1, -3, 3, 5, 3, wood);
        b.fill(-3, 1, -3, 3, 1, 3, "minecraft:dark_oak_planks");
        b.fill(-2, 1, -2, 2, 5, 2, "minecraft:air");
        for (int x : new int[] {-3, 3}) b.fill(x, 1, -3, x, 5, -3, "minecraft:dark_oak_log[axis=y]");
        for (int x : new int[] {-3, 3}) b.fill(x, 1, 3, x, 5, 3, "minecraft:dark_oak_log[axis=y]");
        // 문 (앞 가운데 · 둥근 머리) · 좁은 룬 창 (옆 · 뒤)
        b.set(0, 1, 3, "minecraft:dark_oak_door[facing=south,half=lower,hinge=left,open=false]");
        b.set(0, 2, 3, "minecraft:dark_oak_door[facing=south,half=upper,hinge=left,open=false]");
        b.set(0, 3, 3, rune);
        b.set(-1, 3, 3, stair("minecraft:dark_oak_stairs", "west", true));
        b.set(1, 3, 3, stair("minecraft:dark_oak_stairs", "east", true));
        for (int[] w : new int[][] {{-3, 0}, {3, 0}, {0, -3}}) {
            b.fill(w[0], 2, w[1], w[0], 4, w[1], rune);
            int ix = w[0] - Integer.signum(w[0]);
            int iz = w[1] - Integer.signum(w[1]);
            b.set(ix, 3, iz, glow);
        }
        // 회랑 처마 (몸채 둘레 1칸 — 4 높이, 기둥 여덟)
        for (int x = -4; x <= 4; x++) {
            b.set(x, 4, -4, stair(shingle, "south", false));
            b.set(x, 4, 4, stair(shingle, "north", false));
        }
        for (int z = -3; z <= 3; z++) {
            b.set(-4, 4, z, stair(shingle, "east", false));
            b.set(4, 4, z, stair(shingle, "west", false));
        }
        for (int[] q : new int[][] {{-4, -4}, {4, -4}, {-4, 4}, {4, 4}, {-4, 0}, {4, 0}, {0, -4}}) b.fill(q[0], 1, q[1], q[0], 3, q[1], "minecraft:dark_oak_fence");
        b.fill(-1, 1, 4, 1, 3, 4, "minecraft:air");
        b.set(-1, 3, 4, "minecraft:dark_oak_fence");
        b.set(1, 3, 4, "minecraft:dark_oak_fence");
        b.set(0, 3, 5, "minecraft:lantern[hanging=false]");
        // ---------------------------------------------------------------- 1단 지붕 (6 ~ 9 — 사방에서 가파르게, 네 박공 끝 용머리)
        for (int k = 0; k <= 3; k++) {
            int y = 6 + k;
            int r = 4 - k;
            for (int x = -r; x <= r; x++) {
                b.set(x, y, -r, stair(shingle, "south", false));
                b.set(x, y, r, stair(shingle, "north", false));
            }
            for (int z = -r + 1; z <= r - 1; z++) {
                b.set(-r, y, z, stair(shingle, "east", false));
                b.set(r, y, z, stair(shingle, "west", false));
            }
        }
        // 1단 박공 (앞뒤 · 옆) 과 용머리: 박공 끝에서 바깥 위로 굽은 목
        for (int[] g : new int[][] {{0, 1}, {0, -1}, {1, 0}, {-1, 0}}) {
            int ex = g[0] * 5;
            int ez = g[1] * 5;
            b.set(ex, 6, ez, "minecraft:dark_oak_planks");
            b.set(ex, 7, ez, "minecraft:dark_oak_fence");
            b.set(ex + g[0], 8, ez + g[1], "minecraft:dark_oak_fence");
            b.set(ex + g[0], 9, ez + g[1], stair("minecraft:dark_oak_stairs", face(g[0], g[1]), true));
        }
        // ---------------------------------------------------------------- 2단 (5 × 5 · 9 ~ 12) · 2단 지붕 (13 ~ 15)
        b.walls(-2, 9, -2, 2, 12, 2, wood);
        for (int[] w : new int[][] {{-2, 0}, {2, 0}, {0, -2}, {0, 2}}) {
            b.fill(w[0], 10, w[1], w[0], 11, w[1], rune);
        }
        b.set(0, 10, 0, glow);
        b.fill(-1, 9, -1, 1, 9, 1, "minecraft:dark_oak_planks");
        for (int k = 0; k <= 2; k++) {
            int y = 13 + k;
            int r = 3 - k;
            for (int x = -r; x <= r; x++) {
                b.set(x, y, -r, stair(shingle, "south", false));
                b.set(x, y, r, stair(shingle, "north", false));
            }
            for (int z = -r + 1; z <= r - 1; z++) {
                b.set(-r, y, z, stair(shingle, "east", false));
                b.set(r, y, z, stair(shingle, "west", false));
            }
        }
        for (int[] g : new int[][] {{0, 1}, {0, -1}, {1, 0}, {-1, 0}}) {
            int ex = g[0] * 3;
            int ez = g[1] * 3;
            b.set(ex, 13, ez, "minecraft:dark_oak_planks");
            b.set(ex + g[0], 14, ez + g[1], "minecraft:dark_oak_fence");
            b.set(ex + g[0], 15, ez + g[1], stair("minecraft:dark_oak_stairs", face(g[0], g[1]), true));
        }
        // ---------------------------------------------------------------- 3단 탑 (3 × 3 · 15 ~ 18 · 빛 창) · 뾰족탑 (19 ~ 25) · 끝 쇠 장식
        b.walls(-1, 15, -1, 1, 18, 1, wood);
        b.set(0, 16, 1, rune);
        b.set(0, 16, -1, rune);
        b.set(1, 16, 0, rune);
        b.set(-1, 16, 0, rune);
        b.set(0, 16, 0, glow);
        for (int x = -2; x <= 2; x++) {
            b.set(x, 19, -2, stair(shingle, "south", false));
            b.set(x, 19, 2, stair(shingle, "north", false));
        }
        for (int z = -1; z <= 1; z++) {
            b.set(-2, 19, z, stair(shingle, "east", false));
            b.set(2, 19, z, stair(shingle, "west", false));
        }
        b.fill(-1, 19, -1, 1, 20, 1, "minecraft:spruce_planks");
        for (int x = -1; x <= 1; x++) {
            b.set(x, 21, -1, stair(shingle, "south", false));
            b.set(x, 21, 1, stair(shingle, "north", false));
        }
        b.set(-1, 21, 0, stair(shingle, "east", false));
        b.set(1, 21, 0, stair(shingle, "west", false));
        b.fill(0, 21, 0, 0, 23, 0, "minecraft:spruce_planks");
        b.set(0, 24, 0, "minecraft:spruce_fence");
        b.set(0, 25, 0, "minecraft:lightning_rod[facing=up]");
        // ---------------------------------------------------------------- 둘레: 룬돌 다섯 (빛이끼) · 화덕 (오른쪽 앞)
        int[][] stones = {{-7, -2, 4}, {-7, 3, 3}, {-6, -5, 3}, {6, -5, 4}, {7, -1, 3}};
        String[] faces = {"minecraft:chiseled_deepslate", "minecraft:chiseled_polished_blackstone", "minecraft:chiseled_tuff"};
        for (int i = 0; i < stones.length; i++) {
            int[] s = stones[i];
            b.set(s[0], 1, s[1], "minecraft:polished_deepslate");
            b.fill(s[0], 2, s[1], s[0], s[2], s[1], faces[i % faces.length]);
            b.set(s[0], s[2] + 1, s[1], "minecraft:deepslate_tile_slab[type=bottom]");
            String side = s[0] < 0 ? "west" : "east";
            b.set(s[0] + (s[0] < 0 ? 1 : -1), 2, s[1], "minecraft:glow_lichen[" + side + "=true]");
            b.set(s[0], 0, s[1] + 1, "minecraft:moss_block");
        }
        // 화덕: 풀무 (용광로) · 모루 · 숫돌 · 모닥불 · 가문비 차양 (x 5 ~ 8 · z 2 ~ 5)
        b.fill(5, 0, 2, 8, 0, 5, "minecraft:stone_bricks|minecraft:cobblestone");
        b.fill(5, 4, 2, 8, 4, 5, "minecraft:spruce_slab[type=bottom]");
        for (int[] q : new int[][] {{5, 5}, {8, 5}, {8, 2}}) b.fill(q[0], 1, q[1], q[0], 3, q[1], "minecraft:spruce_fence");
        b.set(7, 1, 2, "minecraft:blast_furnace[facing=south,lit=true]");
        b.set(8, 1, 3, "minecraft:campfire[lit=true,signal_fire=false]");
        b.set(6, 1, 4, "minecraft:anvil[facing=east]");
        b.set(7, 1, 5, "minecraft:grindstone[face=floor,facing=north]");
        b.set(8, 1, 4, "minecraft:barrel[facing=up]");
        // 안: 룬 판 탁자 (가운데) · 책장 · 마법 부여대
        b.set(0, 1, 0, "minecraft:enchanting_table");
        b.fill(-2, 1, -2, 2, 2, -2, "minecraft:bookshelf");
        b.set(-2, 1, 1, "minecraft:lectern[facing=east]");
        b.set(2, 1, 1, "minecraft:cartography_table");
        hanging(b, 0, 5, 0, 1);
        if (npc != null) b.mark(npc, 0.5, 1, 6.5, "south");
    }

    /** 바깥 (dx, dz) 쪽을 보는 계단 방향 */
    static String face(int dx, int dz) {
        if (dx > 0) return "east";
        if (dx < 0) return "west";
        return dz > 0 ? "south" : "north";
    }

    // ------------------------------------------------------------------ 훈련장

    /**
     * 훈련장 (브란 · W × D — 앞 = +z): 돌 받침 위 가문비 울타리 · 깃대 기둥 (깃발 · 등) · 앞 · 왼쪽 문 · 땅 (흙 · 자갈 · 모래 결) / 뒤: 활터 (건초 받침 과녁 ·
     * 쏘는 줄) / 가운데: 허수아비 줄 (게임이 세움 — 자리표 dummy) / 앞 왼쪽: 겨루기 원 (모래 · 돌 테 · 네 기둥 깃발) / 앞 오른쪽: 교관 정자 (지붕 · 걸상) ·
     * 무기 걸이 (창 · 방패 대신 피뢰침 · 숫돌 · 모루) · 물통 · 짐.
     */
    public static void trainingYard(Blueprint b, int W, int D, String npc) {
        b.air(0, 1, 0, W - 1, 9, D - 1);
        b.fill(0, -2, 0, W - 1, -1, D - 1, "minecraft:dirt");
        b.fill(0, 0, 0, W - 1, 0, D - 1, "minecraft:coarse_dirt|minecraft:dirt_path|minecraft:gravel|minecraft:coarse_dirt|minecraft:packed_mud");
        // 울타리: 돌 받침 (0) 위 가문비 울타리 · 기둥마다 돌
        for (int x = 0; x < W; x++) {
            for (int z : new int[] {0, D - 1}) {
                b.set(x, 0, z, "minecraft:stone_bricks|minecraft:mossy_stone_bricks|minecraft:stone_bricks");
                b.set(x, 1, z, x % 5 == 0 ? "minecraft:stone_brick_wall" : "minecraft:spruce_fence");
            }
        }
        for (int z = 1; z < D - 1; z++) {
            for (int x : new int[] {0, W - 1}) {
                b.set(x, 0, z, "minecraft:stone_bricks|minecraft:mossy_stone_bricks|minecraft:stone_bricks");
                b.set(x, 1, z, z % 5 == 0 ? "minecraft:stone_brick_wall" : "minecraft:spruce_fence");
            }
        }
        b.air(W / 2 - 1, 1, D - 1, W / 2 + 1, 1, D - 1);
        b.air(0, 1, D / 2, 0, 1, D / 2 + 1);
        // 깃대 기둥 (네 귀 · 앞 문 둘): 통나무 · 위 깃발 (빨강 · 파랑 번갈아) · 등
        int[][] poles = {{0, 0}, {W - 1, 0}, {0, D - 1}, {W - 1, D - 1}, {W / 2 - 2, D - 1}, {W / 2 + 2, D - 1}};
        for (int i = 0; i < poles.length; i++) {
            int[] p = poles[i];
            b.fill(p[0], 1, p[1], p[0], 5, p[1], "minecraft:stripped_spruce_log[axis=y]");
            b.set(p[0], 6, p[1], "minecraft:lantern[hanging=false]");
            String col = i % 2 == 0 ? "red" : "blue";
            String f = p[1] == 0 ? "north" : "south";
            b.set(p[0], 4, p[1] + (p[1] == 0 ? -1 : 1), "minecraft:" + col + "_wall_banner[facing=" + f + "]");
        }
        // 뒤: 활터 — 건초 받침 과녁 · 쏘는 줄 (반 블록)
        for (int x = 4; x < W - 3; x += 5) {
            b.set(x, 1, 2, "minecraft:hay_block[axis=y]");
            b.set(x, 2, 2, "minecraft:target");
            b.set(x - 1, 1, 2, "minecraft:hay_block[axis=x]");
            b.set(x + 1, 1, 2, "minecraft:hay_block[axis=x]");
        }
        for (int x = 2; x < W - 2; x++) b.set(x, 0, 6, "minecraft:polished_andesite");
        // 가운데: 허수아비 자리 (게임이 훈련용 허수아비를 세움) · 발밑 모래
        int n = 0;
        for (int x = 5; x < W - 4 && n < 6; x += 6) {
            b.mark("dummy", x + 0.5, 1, D / 2 + 1.5, "south");
            b.fill(x - 1, 0, D / 2, x + 1, 0, D / 2 + 2, "minecraft:sand");
            n++;
        }
        // 앞 왼쪽: 겨루기 원 (반지름 3.5 · 모래 · 돌 테 · 네 기둥)
        int rx = 6;
        int rz = D - 5;
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                double d = Math.hypot(x, z);
                if (d > 4.3) continue;
                b.set(rx + x, 0, rz + z, d > 3.4 ? "minecraft:polished_andesite" : "minecraft:smooth_sandstone|minecraft:sand|minecraft:sandstone");
            }
        }
        for (int[] q : new int[][] {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
            b.fill(rx + q[0], 1, rz + q[1], rx + q[0], 2, rz + q[1], "minecraft:spruce_fence");
            b.set(rx + q[0], 3, rz + q[1], "minecraft:torch");
        }
        // 앞 오른쪽: 교관 정자 (x W-11 ~ W-3 · z D-7 ~ D-3): 기둥 넷 · 가문비 지붕 · 걸상 · 무기 걸이
        int px0 = W - 11;
        int px1 = W - 3;
        int pz0 = D - 7;
        int pz1 = D - 3;
        b.fill(px0, 0, pz0, px1, 0, pz1, "minecraft:spruce_planks");
        for (int[] q : new int[][] {{px0, pz0}, {px1, pz0}, {px0, pz1}, {px1, pz1}}) b.fill(q[0], 1, q[1], q[0], 3, q[1], "minecraft:stripped_spruce_log[axis=y]");
        b.fill(px0, 4, pz0, px1, 4, pz1, BEAM + "[axis=x]");
        b.fill(px0 + 1, 4, pz0 + 1, px1 - 1, 4, pz1 - 1, "minecraft:spruce_planks");
        for (int x = px0 - 1; x <= px1 + 1; x++) {
            b.set(x, 5, pz0 - 1, stair("minecraft:spruce_stairs", "south", false));
            b.set(x, 5, pz1 + 1, stair("minecraft:spruce_stairs", "north", false));
            b.set(x, 6, pz0, stair("minecraft:spruce_stairs", "south", false));
            b.set(x, 6, pz1, stair("minecraft:spruce_stairs", "north", false));
            b.fill(x, 7, pz0 + 1, x, 7, pz1 - 1, "minecraft:spruce_slab[type=bottom]");
        }
        for (int x : new int[] {px0 - 1, px1 + 1}) {
            b.fill(x, 5, pz0, x, 5, pz1, "minecraft:spruce_planks");
            b.fill(x, 6, pz0 + 1, x, 6, pz1 - 1, "minecraft:spruce_planks");
        }
        b.fill(px0 + 1, 1, pz1, px1 - 1, 1, pz1, stair("minecraft:spruce_stairs", "south", false));
        hanging(b, (px0 + px1) / 2, 3, (pz0 + pz1) / 2, 0);
        // 무기 걸이 (정자 왼쪽): 가문비 판 위 창 (피뢰침) · 숫돌 · 모루 · 물통 · 짐
        b.fill(px0 - 4, 1, pz1, px0 - 2, 1, pz1, "minecraft:spruce_slab[type=top]");
        for (int x = px0 - 4; x <= px0 - 2; x++) b.set(x, 2, pz1, "minecraft:lightning_rod[facing=up]");
        b.set(px0 - 4, 1, pz1 - 2, "minecraft:grindstone[face=floor,facing=east]");
        b.set(px0 - 3, 1, pz1 - 2, "minecraft:anvil[facing=east]");
        b.set(px0 - 2, 1, pz1 - 2, "minecraft:water_cauldron[level=3]");
        b.set(2, 1, D - 3, "minecraft:barrel[facing=up]");
        b.set(2, 2, D - 3, "minecraft:barrel[facing=up]");
        b.set(3, 1, D - 3, "minecraft:hay_block[axis=y]");
        b.set(W - 2, 1, 2, "minecraft:barrel[facing=up]");
        b.set(W - 2, 1, 3, "minecraft:composter[level=0]");
        if (npc != null) b.mark(npc, (px0 + px1) / 2 + 0.5, 1, pz0 + 1.5, "south");
    }
}
