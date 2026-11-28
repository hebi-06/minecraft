package mmorpg.core.field;

import java.util.ArrayList;
import java.util.List;

/**
 * 섬 꾸밈 (2026-11-28 사용자: "그냥 아무것도 없는 평지나 민둥산이 많은거 같음 도중도중에 작은 마을이나 오두막 나무나 있어보이는 숲 같은것도 넣고 지역 특색의
 * 맞추거나 폭포 같은것도"): 시안 = 공허 섬.
 * <ul>
 * <li>꾸밈 자리 (field.json kind decor · build): 옛 마을 터 (ruin_village — 균열이 마을을 가로지름, 수정이 예배당 지붕을 뚫음) · 감시 초소 (outpost) ·
 * 오두막 (hut — 굴뚝 연기) · 선돌 고리 (stones) · 수정 버섯 숲 (grove — 땅을 고르지 않음) · 큰 공허 버섯나무 (giant_fungus — 섬의 상징).</li>
 * <li>흩뿌림 (섬마다 표): 칸 격자마다 한 번 — 공허 땅은 바위 · 수정 · 부러진 기둥 · 작은 버섯 · 마른 덤불, 헬헤임 (영역 밖) 은 마른 창백한 나무 · 뼈 무더기 ·
 * 비석 · 얼음 가시. 길 · 강 · 자리 · 해안 · 영역은 비움.</li>
 * </ul>
 * 모든 자리는 무늬 (FieldNoise.hash) 로 정해짐 — 같은 세계는 늘 같은 모습.
 */
public final class FieldDecor {
    private FieldDecor() {}

    static final int CELL = 18;

    public static void build(FieldTerrain t, List<FieldBuild.Piece> pieces, List<Blueprint.Mark> marks) {
        List<Blueprint> bps = new ArrayList<>();
        List<double[]> keep = new ArrayList<>(); // 흩뿌림이 피할 둥근 자리 (x, z, r)
        for (FieldPlan.Site s : t.plan().sites) {
            if (s.kind().equals("boss")) keep.add(new double[] {s.x(), s.z(), Math.max(40, s.r() + 50)});
            else if (s.r() > 0) keep.add(new double[] {s.x(), s.z(), s.r() + 8});
        }
        for (FieldTerrain.Crossing c : t.crossings()) keep.add(new double[] {c.x(), c.z(), c.half() + 8});
        for (FieldPlan.Site s : t.plan().sites("decor")) {
            if (s.build() == null) continue;
            int x = (int) Math.round(s.x());
            int z = (int) Math.round(s.z());
            int g = FieldCamps.plotY(t, s.id(), t.plan().sea + 3);
            int seed = s.id().hashCode();
            switch (s.build()) {
                case "ruin_village" -> ruinVillage(bps, x, g, z, seed);
                case "outpost" -> outpost(bps, x, g, z);
                case "hut" -> hut(bps, x, g, z, seed);
                case "stones" -> stones(bps, x, g, z, seed);
                case "grove" -> grove(t, pieces, bps, s, seed);
                case "giant_fungus" -> {
                    Blueprint b = new Blueprint(x, FieldHel.ground(t, x, z), z, "south");
                    fungus(b, 30, 12, 4, seed, true);
                    bps.add(b);
                }
                default -> {
                }
            }
        }
        scatter(t, bps, keep);
        for (Blueprint b : bps) {
            pieces.add(b.piece("decor"));
            marks.addAll(b.marks());
        }
    }

    static double h(int a, int b, int salt) {
        return FieldNoise.hash(a, b, salt);
    }

    // ------------------------------------------------------------------ 옛 마을 터

    /** 옛 마을 터: 가운데 우물 · 무너진 집 넷 · 예배당 (수정이 지붕을 뚫음) · 마른 밭 · 수레 · 마을을 가로지르는 균열 */
    static void ruinVillage(List<Blueprint> bps, int x, int g, int z, int seed) {
        Blueprint w = new Blueprint(x, g, z, "south");
        well(w);
        // 땅: 옛 길 (자갈 · 흙길이 섞임)
        for (int dx = -20; dx <= 20; dx++) {
            for (int dz = -20; dz <= 20; dz++) {
                double r = Math.hypot(dx, dz);
                boolean lane = Math.abs(dz) <= 1 && Math.abs(dx) <= 20 || Math.abs(dx) <= 1 && Math.abs(dz) <= 20 || r >= 3 && r <= 4.5;
                if (lane && h(x + dx, z + dz, 31) < 0.75) w.set(dx, 0, dz, "minecraft:gravel|minecraft:coarse_dirt|minecraft:cobbled_deepslate|minecraft:gravel");
            }
        }
        // 균열 (북서 → 남동, 수정 · 우는 흑요석)
        for (int k = -22; k <= 22; k++) {
            int cx = k;
            int cz = (int) Math.round(-k * 0.55 + 3 * Math.sin(k * 0.4)) + 7;
            w.fill(cx, -3, cz, cx, 0, cz, "minecraft:air");
            w.set(cx, -4, cz, "minecraft:crying_obsidian|minecraft:obsidian|minecraft:crying_obsidian");
            w.set(cx, 0, cz + 1, "minecraft:obsidian|minecraft:cobbled_deepslate");
            w.set(cx, 0, cz - 1, "minecraft:crying_obsidian|minecraft:tuff");
            if (h(seed, k, 32) < 0.3) w.set(cx, 1, cz + 1, "minecraft:amethyst_cluster[facing=up,waterlogged=false]");
            if (h(seed, k, 33) < 0.2) w.set(cx, -3, cz, "minecraft:large_amethyst_bud[facing=up,waterlogged=false]");
        }
        // 마른 밭 (동남쪽)
        for (int dx = 5; dx <= 12; dx++) {
            for (int dz = 6; dz <= 12; dz++) {
                w.set(dx, 0, dz, dz % 2 == 0 ? "minecraft:coarse_dirt" : "minecraft:rooted_dirt");
                if (dz % 2 == 1 && h(x + dx, z + dz, 34) < 0.35) w.set(dx, 1, dz, "minecraft:dead_bush");
            }
        }
        for (int dx = 4; dx <= 13; dx++) {
            if (h(x + dx, z, 35) < 0.7) w.set(dx, 1, 5, "minecraft:spruce_fence");
            if (h(x + dx, z, 36) < 0.5) w.set(dx, 1, 13, "minecraft:spruce_fence");
        }
        // 수레 (부서짐)
        w.fill(-7, 1, 5, -5, 1, 6, "minecraft:spruce_slab[type=bottom]");
        w.set(-8, 1, 5, "minecraft:spruce_fence");
        w.set(-6, 2, 6, "minecraft:barrel[facing=up,open=false]");
        w.set(-4, 1, 7, "minecraft:spruce_trapdoor[facing=north,half=bottom,open=true]");
        bps.add(w);
        int[][] houses = {{-14, -8, 1}, {-13, 10, 1}, {2, -15, 0}, {14, -7, 3}};
        String[] facing = {"south", "east", "north", "west"};
        for (int i = 0; i < houses.length; i++) {
            int[] p = houses[i];
            Blueprint hb = new Blueprint(x + p[0], g, z + p[1], facing[p[2]]);
            ruinHouse(hb, seed + i * 17);
            bps.add(hb);
        }
        Blueprint ch = new Blueprint(x + 4, g, z + 17, "north");
        chapel(ch, seed);
        bps.add(ch);
    }

    static void well(Blueprint b) {
        b.fill(-1, -3, -1, 1, 0, 1, "minecraft:cobbled_deepslate|minecraft:mossy_cobblestone");
        b.fill(-2, 1, -2, 2, 1, 2, "minecraft:cobbled_deepslate_wall");
        b.air(-1, 1, -1, 1, 1, 1);
        b.fill(-1, -3, -1, 1, -1, 1, "minecraft:water");
        b.air(-1, 0, -1, 1, 0, 1);
        b.set(0, -1, 0, "minecraft:water");
        for (int[] c : new int[][] {{-2, -2}, {2, 2}, {2, -2}, {-2, 2}}) b.fill(c[0], 2, c[1], c[0], 3, c[1], "minecraft:dark_oak_fence");
        b.fill(-2, 4, -2, 2, 4, 2, "minecraft:dark_oak_slab[type=bottom]");
        b.air(-1, 4, 1, 1, 4, 2);
        b.set(0, 3, 0, "minecraft:iron_chain[axis=y]");
        b.set(0, 2, 0, "minecraft:lantern[hanging=true]");
    }

    /** 무너진 집 (7 × 6, 문 = +z): 기초 · 짙은 참나무 뼈대 · 돌 벽 (칸마다 무너진 높이) · 반쯤 남은 지붕 · 거미줄 · 깨진 통 */
    static void ruinHouse(Blueprint b, int seed) {
        b.air(-4, 1, -4, 4, 8, 4);
        b.fill(-3, 0, -3, 3, 0, 3, "minecraft:cobbled_deepslate|minecraft:mossy_cobblestone|minecraft:cobbled_deepslate");
        b.fill(-2, 0, -2, 2, 0, 2, "minecraft:dark_oak_planks|minecraft:spruce_planks|minecraft:coarse_dirt");
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                if (Math.abs(x) != 3 && Math.abs(z) != 3) continue;
                boolean corner = Math.abs(x) == 3 && Math.abs(z) == 3;
                int hh = corner ? 4 + (int) (h(seed, x * 7 + z, 41) * 2) : (int) Math.floor(h(seed, x * 13 + z * 3, 42) * 4.6);
                if (z == 3 && x == 0) hh = 0; // 문
                if (corner) b.fill(x, 1, z, x, hh, z, "minecraft:dark_oak_log[axis=y]");
                else if (hh > 0) b.fill(x, 1, z, x, hh, z, "minecraft:cobbled_deepslate|minecraft:tuff|minecraft:mossy_cobblestone|minecraft:cobblestone");
                if (!corner && hh >= 3 && (x == 0 || z == 0)) b.set(x, 2, z, "minecraft:air");
            }
        }
        // 남은 지붕 (북쪽 비탈 반쯤)
        for (int x = -4; x <= 4; x++) {
            if (h(seed, x, 43) < 0.35) continue;
            b.set(x, 5, -3, "minecraft:dark_oak_stairs[facing=south,half=bottom]");
            if (h(seed, x, 44) < 0.6) b.set(x, 6, -2, "minecraft:dark_oak_stairs[facing=south,half=bottom]");
            if (h(seed, x, 45) < 0.3) b.set(x, 7, -1, "minecraft:dark_oak_slab[type=bottom]");
        }
        b.fill(-3, 5, 0, 3, 5, 0, "minecraft:dark_oak_log[axis=x]");
        b.set(0, 5, 0, "minecraft:air");
        b.set(-2, 1, -2, "minecraft:barrel[facing=up,open=true]");
        b.set(2, 1, -2, "minecraft:crafting_table");
        b.set(1, 1, 1, "minecraft:spruce_slab[type=bottom]");
        if (h(seed, 1, 46) < 0.6) b.set(-2, 4, -2, "minecraft:cobweb");
        if (h(seed, 2, 46) < 0.6) b.set(2, 3, 2, "minecraft:cobweb");
        b.set(-1, 1, 2, "minecraft:cobbled_deepslate_slab[type=bottom]");
        b.set(3, 1, 4, "minecraft:cobblestone");
        b.set(-4, 1, 1, "minecraft:cobbled_deepslate_slab[type=bottom]");
    }

    /** 예배당 터 (9 × 13, 정면 = +z): 높은 벽 (뾰족 창) · 종탑 그루터기 · 가운데에서 지붕을 뚫고 솟은 자수정 덩이 (빛) */
    static void chapel(Blueprint b, int seed) {
        b.air(-5, 1, -7, 5, 14, 7);
        b.fill(-4, 0, -6, 4, 0, 6, "minecraft:tuff_bricks|minecraft:cracked_deepslate_tiles|minecraft:tuff_bricks");
        for (int x = -4; x <= 4; x++) {
            for (int z = -6; z <= 6; z++) {
                if (Math.abs(x) != 4 && Math.abs(z) != 6) continue;
                int top = 6 - (int) (h(seed, x * 11 + z, 51) * (z > 0 ? 5 : 2));
                if (Math.abs(x) == 4 && Math.abs(z) == 6) top = 7;
                if (z == 6 && Math.abs(x) <= 1) top = 0;
                if (top > 0) b.fill(x, 1, z, x, top, z, "minecraft:tuff_bricks|minecraft:cracked_deepslate_bricks|minecraft:tuff_bricks|minecraft:mossy_stone_bricks");
            }
        }
        // 뾰족 창 (옆벽)
        for (int z : new int[] {-3, 0, 3}) {
            for (int x : new int[] {-4, 4}) {
                b.fill(x, 2, z, x, 4, z, "minecraft:air");
                b.set(x, 5, z, "minecraft:tuff_brick_wall");
            }
        }
        // 종탑 그루터기 (뒤) · 떨어진 종
        b.fill(-1, 1, -7, 1, 9, -5, "minecraft:tuff_bricks");
        b.air(0, 7, -7, 0, 9, -5);
        b.set(0, 1, -4, "minecraft:bell[attachment=floor,facing=south,powered=false]");
        // 자수정 덩이: 바닥에서 지붕 위까지
        for (int y = 0; y <= 11; y++) {
            double r = 2.6 - y * 0.18;
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    double d = Math.hypot(x + Math.sin(y * 0.7), z);
                    if (d > r) continue;
                    String blk = d > r - 1 ? "minecraft:amethyst_block|minecraft:budding_amethyst|minecraft:amethyst_block" : "minecraft:amethyst_block";
                    b.set(x, y + 1, z, blk);
                }
            }
        }
        for (int[] p : new int[][] {{-3, 1}, {3, -1}, {2, 3}, {-2, -3}, {0, 4}}) b.set(p[0], 1, p[1], "minecraft:amethyst_cluster[facing=up,waterlogged=false]");
        b.set(0, 13, 0, "minecraft:amethyst_cluster[facing=up,waterlogged=false]");
        b.set(1, 9, 0, "minecraft:large_amethyst_bud[facing=up,waterlogged=false]");
        b.set(-1, 7, 1, "minecraft:crying_obsidian");
        // 무너진 지붕 조각 · 긴 의자
        for (int z = 2; z <= 4; z++) {
            b.set(-2, 1, z, "minecraft:dark_oak_stairs[facing=south,half=bottom]");
            b.set(2, 1, z, h(seed, z, 52) < 0.5 ? "minecraft:dark_oak_stairs[facing=south,half=bottom]" : "minecraft:dark_oak_slab[type=bottom]");
        }
        b.set(-3, 1, -2, "minecraft:candle[candles=3,lit=false]");
        b.set(3, 1, -2, "minecraft:cobweb");
    }

    // ------------------------------------------------------------------ 감시 초소

    /** 감시 초소: 통나무 울타리 (남쪽 문) · 망루 (북쪽 — 헬의 영역을 봄) · 보랏빛 천막 둘 · 모닥불 · 깃발 · 상자 */
    static void outpost(List<Blueprint> bps, int x, int g, int z) {
        Blueprint b = new Blueprint(x, g, z, "south");
        int R = 11;
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                double r = Math.hypot(dx, dz);
                if (r < R - 0.5 || r > R + 0.5) continue;
                if (dz > 8 && Math.abs(dx) <= 2) continue; // 문
                int hh = 3 + (int) (h(x + dx, z + dz, 61) * 2);
                b.fill(dx, 1, dz, dx, hh, dz, "minecraft:dark_oak_log[axis=y]");
                b.set(dx, hh + 1, dz, "minecraft:dark_oak_fence");
            }
        }
        b.fill(-3, 1, R - 1, -3, 5, R - 1, "minecraft:dark_oak_log[axis=y]");
        b.fill(3, 1, R - 1, 3, 5, R - 1, "minecraft:dark_oak_log[axis=y]");
        b.fill(-3, 6, R - 1, 3, 6, R - 1, "minecraft:dark_oak_log[axis=x]");
        b.set(-3, 7, R - 1, "minecraft:lantern[hanging=false]");
        b.set(3, 7, R - 1, "minecraft:lantern[hanging=false]");
        b.set(0, 5, R - 1, "minecraft:iron_chain[axis=y]");
        b.set(0, 4, R - 1, "minecraft:lantern[hanging=true]");
        Blueprint tower = new Blueprint(x - 2, g, z - 9, "south");
        FieldCamps.watchtower(tower, 9, "dark_oak");
        bps.add(tower);
        Blueprint t1 = new Blueprint(x - 8, g, z - 2, "south");
        FieldCamps.tent(t1, "purple");
        bps.add(t1);
        Blueprint t2 = new Blueprint(x + 4, g, z - 3, "south");
        FieldCamps.tent(t2, "black");
        bps.add(t2);
        Blueprint f = new Blueprint(x, g, z + 3, "south");
        FieldCamps.campfire(f, false);
        bps.add(f);
        // 깃발 (보랏빛 — 공허 감시대) · 무기 걸이 · 상자
        for (int[] p : new int[][] {{-6, 6}, {6, 6}}) {
            b.fill(p[0], 1, p[1], p[0], 3, p[1], "minecraft:dark_oak_fence");
            b.set(p[0], 4, p[1], "minecraft:purple_banner[rotation=8]");
        }
        b.fill(7, 1, -1, 9, 1, -1, "minecraft:dark_oak_fence");
        b.set(7, 2, -1, "minecraft:iron_bars");
        b.set(9, 2, -1, "minecraft:iron_bars");
        b.set(-9, 1, 3, "minecraft:barrel[facing=up,open=false]");
        b.set(-9, 1, 4, "minecraft:barrel[facing=up,open=false]");
        b.set(-9, 2, 3, "minecraft:barrel[facing=up,open=false]");
        b.set(-8, 1, 5, "minecraft:hay_block[axis=y]");
        b.set(8, 1, 4, "minecraft:smithing_table");
        b.set(8, 1, 5, "minecraft:grindstone[face=floor,facing=north]");
        bps.add(b);
    }

    // ------------------------------------------------------------------ 오두막

    /** 오두막 (6 × 5, 문 = +z): 돌 기초 · 가문비 통나무 벽 · 계단 지붕 · 굴뚝 (연기) · 창 · 장작더미 · 울타리 마당 · 등 */
    static void hut(List<Blueprint> bps, int x, int g, int z, int seed) {
        String face = new String[] {"south", "east", "west", "north"}[(int) (h(seed, 1, 71) * 4)];
        Blueprint b = new Blueprint(x, g, z, face);
        b.air(-5, 1, -4, 5, 9, 6);
        b.fill(-3, 0, -2, 3, 0, 2, "minecraft:cobbled_deepslate");
        b.fill(-3, 1, -2, 3, 3, 2, "minecraft:spruce_planks");
        for (int[] c : new int[][] {{-3, -2}, {3, -2}, {-3, 2}, {3, 2}}) b.fill(c[0], 1, c[1], c[0], 3, c[1], "minecraft:spruce_log[axis=y]");
        b.air(-2, 1, -1, 2, 3, 1);
        b.fill(-2, 0, -1, 2, 0, 1, "minecraft:spruce_planks");
        b.fill(-3, 1, -2, 3, 1, -2, "minecraft:cobbled_deepslate");
        b.set(0, 1, 2, "minecraft:spruce_door[facing=south,half=lower,hinge=left,open=false,powered=false]");
        b.set(0, 2, 2, "minecraft:spruce_door[facing=south,half=upper,hinge=left,open=false,powered=false]");
        b.set(-2, 2, 2, "minecraft:glass_pane");
        b.set(2, 2, 2, "minecraft:glass_pane");
        b.set(-3, 2, 0, "minecraft:glass_pane");
        b.set(3, 2, 0, "minecraft:glass_pane");
        // 지붕 (동서로 비탈)
        for (int k = 0; k <= 3; k++) {
            for (int zz = -3; zz <= 3; zz++) {
                b.set(-4 + k, 4 + k, zz, "minecraft:dark_oak_stairs[facing=east,half=bottom]");
                b.set(4 - k, 4 + k, zz, "minecraft:dark_oak_stairs[facing=west,half=bottom]");
            }
            if (k < 3) {
                b.fill(-3 + k + 1, 4 + k, -2, 3 - k - 1, 4 + k, -2, "minecraft:spruce_planks");
                b.fill(-3 + k + 1, 4 + k, 2, 3 - k - 1, 4 + k, 2, "minecraft:spruce_planks");
            }
        }
        b.fill(0, 7, -3, 0, 7, 3, "minecraft:dark_oak_slab[type=bottom]");
        // 굴뚝 (뒤 서쪽) · 연기
        b.fill(-2, 1, -3, -2, 8, -3, "minecraft:cobblestone|minecraft:mossy_cobblestone");
        b.set(-2, 9, -3, "minecraft:campfire[lit=true,signal_fire=true,facing=north]");
        // 안 · 밖
        b.set(2, 1, -1, "minecraft:barrel[facing=up,open=false]");
        b.set(-2, 1, -1, "minecraft:furnace[facing=east,lit=true]");
        b.set(1, 1, -1, "minecraft:brown_carpet");
        b.set(1, 3, 1, "minecraft:lantern[hanging=true]");
        b.set(1, 2, 3, "minecraft:wall_torch[facing=south]");
        b.fill(4, 1, -2, 4, 2, 0, "minecraft:spruce_log[axis=z]");
        b.set(4, 1, 1, "minecraft:spruce_log[axis=z]");
        for (int xx = -4; xx <= 4; xx++) {
            if (h(seed, xx, 72) < 0.8) b.set(xx, 1, 6, "minecraft:spruce_fence");
        }
        b.fill(-4, 1, 3, -4, 1, 6, "minecraft:spruce_fence");
        b.fill(4, 1, 3, 4, 1, 6, "minecraft:spruce_fence");
        b.air(0, 1, 6, 0, 1, 6);
        b.fill(-3, 0, 4, -1, 0, 5, "minecraft:rooted_dirt");
        b.set(-3, 1, 4, "minecraft:dead_bush");
        b.set(-1, 1, 5, "minecraft:pale_moss_carpet[bottom=true]");
        b.set(2, 1, 4, "minecraft:spruce_log[axis=y]");
        bps.add(b);
    }

    // ------------------------------------------------------------------ 선돌 고리

    /** 선돌 고리: 둥근 돌길 · 선돌 아홉 (높이 3 ~ 6, 가운데 줄에 빛나는 룬 — 우는 흑요석) · 가운데 제단 돌 · 영혼 랜턴 */
    static void stones(List<Blueprint> bps, int x, int g, int z, int seed) {
        Blueprint b = new Blueprint(x, g, z, "south");
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                double r = Math.hypot(dx, dz);
                if (r >= 6.5 && r <= 8.5 && h(x + dx, z + dz, 81) < 0.8) b.set(dx, 0, dz, "minecraft:tuff_bricks|minecraft:polished_tuff|minecraft:cracked_deepslate_tiles");
                if (r <= 2.5) b.set(dx, 0, dz, "minecraft:polished_tuff");
            }
        }
        int n = 9;
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n + h(seed, i, 82) * 0.2;
            int sx = (int) Math.round(Math.cos(a) * 7.5);
            int sz = (int) Math.round(Math.sin(a) * 7.5);
            int hh = 3 + (int) (h(seed, i, 83) * 4);
            if (h(seed, i, 84) < 0.15) {
                // 쓰러진 돌
                int ox = (int) Math.round(Math.cos(a));
                int oz = (int) Math.round(Math.sin(a));
                for (int k = 0; k < hh; k++) b.set(sx + ox * k, 1, sz + oz * k, "minecraft:chiseled_deepslate|minecraft:deepslate_tiles");
                continue;
            }
            b.fill(sx, 1, sz, sx, hh, sz, "minecraft:deepslate_tiles|minecraft:polished_deepslate|minecraft:deepslate_tiles");
            b.set(sx, 1 + hh / 2, sz, "minecraft:crying_obsidian");
            b.set(sx, hh + 1, sz, "minecraft:deepslate_tile_slab[type=bottom]");
        }
        b.fill(-1, 1, -1, 1, 1, 1, "minecraft:polished_deepslate");
        b.set(0, 2, 0, "minecraft:chiseled_deepslate");
        b.set(0, 3, 0, "minecraft:soul_lantern[hanging=false]");
        b.set(1, 2, 1, "minecraft:candle[candles=2,lit=true]");
        b.set(-1, 2, -1, "minecraft:amethyst_cluster[facing=up,waterlogged=false]");
        bps.add(b);
    }

    // ------------------------------------------------------------------ 수정 버섯 숲

    /**
     * 수정 버섯 숲 (공허 섬): 8칸 격자마다 큰 뒤틀린 버섯 (줄기 높이 7 ~ 16 · 갓 반지름 3 ~ 5 · 버섯불), 가운데 큰 것 하나, 땅은 뒤틀린 균사 · 뿌리 · 싹 ·
     * 자수정 송이. 제 땅 높이 (땅을 고르지 않음).
     */
    static void grove(FieldTerrain t, List<FieldBuild.Piece> pieces, List<Blueprint> bps, FieldPlan.Site s, int seed) {
        int cx = (int) Math.round(s.x());
        int cz = (int) Math.round(s.z());
        int R = (int) Math.round(s.r());
        pieces.add(new Cover(cx, cz, R));
        FieldTerrain.Column c = new FieldTerrain.Column();
        Blueprint big = new Blueprint(cx, FieldHel.ground(t, cx, cz), cz, "south");
        fungus(big, 20, 8, 2, seed, false);
        bps.add(big);
        for (int gx = -R; gx <= R; gx += 8) {
            for (int gz = -R; gz <= R; gz += 8) {
                int x = cx + gx + (int) ((h(cx + gx, cz + gz, 91) - 0.5) * 6);
                int z = cz + gz + (int) ((h(cx + gx, cz + gz, 92) - 0.5) * 6);
                double r = Math.hypot(x - cx, z - cz);
                if (r > R || r < 9) continue;
                if (h(x, z, 93) > 0.85 - 0.25 * (r / R)) continue; // 가장자리는 듬성듬성
                t.sample(x, z, c);
                if (!c.land() || c.hasWater() || (c.flags & (FieldTerrain.ROAD | FieldTerrain.RIVER | FieldTerrain.PLOT | FieldTerrain.LANDING)) != 0) continue;
                Blueprint b = new Blueprint(x, c.ground, z, "south");
                double q = h(x, z, 94);
                fungus(b, 7 + (int) (q * 9), 3 + (int) (q * 2.5), 1, x * 31 + z, false);
                bps.add(b);
            }
        }
    }

    /**
     * 뒤틀린 버섯 (줄기 굵기 thick × thick · 높이 h · 갓 반지름 cap): 갓 = 납작한 반구 (가장자리가 처짐) · 버섯불 점 · 갓 밑 늘어진 사마귀 · 밑동 뿌리.
     * giant = 섬의 상징 (뿌리 더 넓게 · 갓 밑 빛 · 둘레 수정)
     */
    static void fungus(Blueprint b, int h, int cap, int thick, int seed, boolean giant) {
        int lo = -(thick - 1) / 2;
        int hi = thick / 2;
        int lean = (int) Math.round((h(seed, 1, 95) - 0.5) * 2);
        int bend = h / 2;
        for (int y = 0; y <= h; y++) {
            int ox = y > bend ? lean : 0;
            b.fill(lo + ox, y, lo, hi + ox, y, hi, "minecraft:warped_stem[axis=y]");
        }
        // 뿌리 (밑동 둘레 — 큰 것은 두 칸 밖까지)
        int rr = thick + (giant ? 3 : 1);
        for (int k = 0; k < (giant ? 10 : 4); k++) {
            double a = Math.PI * 2 * k / (giant ? 10 : 4) + h(seed, k, 96);
            for (int s = 1; s <= rr; s++) {
                int x = (int) Math.round(Math.cos(a) * (s + thick / 2.0));
                int z = (int) Math.round(Math.sin(a) * (s + thick / 2.0));
                int y = Math.max(0, (giant ? 3 : 1) - s);
                b.fill(x, 0, z, x, y, z, "minecraft:warped_hyphae[axis=y]");
            }
        }
        int top = h + 1;
        int ox = lean;
        for (int x = -cap; x <= cap; x++) {
            for (int z = -cap; z <= cap; z++) {
                double r = Math.hypot(x, z);
                if (r > cap + 0.4) continue;
                double k = r / cap;
                int y = top + (int) Math.round((1 - k * k) * cap * 0.55);
                String blk = h(seed + x, z, 97) < (giant ? 0.1 : 0.07) ? "minecraft:shroomlight" : "minecraft:warped_wart_block";
                b.set(x + ox, y, z, blk);
                if (k > 0.75) {
                    b.set(x + ox, y - 1, z, "minecraft:warped_wart_block");
                    // 늘어진 사마귀 (갓 가장자리 밑)
                    if (h(seed + z, x, 98) < 0.3) {
                        int drop = 1 + (int) (h(seed - x, z, 99) * (giant ? 5 : 3));
                        b.fill(x + ox, y - 1 - drop, z, x + ox, y - 2, z, "minecraft:warped_wart_block");
                        if (giant && h(seed, x * z, 100) < 0.4) b.set(x + ox, y - 2 - drop, z, "minecraft:shroomlight");
                    }
                } else if (k < 0.7) b.set(x + ox, y - 1, z, "minecraft:warped_wart_block");
            }
        }
        if (giant) {
            // 갓 밑 빛 · 둘레 수정 송이 · 줄기 둘레 덩굴
            for (int k = 0; k < 8; k++) {
                double a = Math.PI * k / 4;
                int x = (int) Math.round(Math.cos(a) * 6);
                int z = (int) Math.round(Math.sin(a) * 6);
                b.set(x, 1, z, "minecraft:amethyst_cluster[facing=up,waterlogged=false]");
                b.set(x, 0, z, "minecraft:budding_amethyst");
                double kk = 6.0 / cap;
                int yc = top + (int) Math.round((1 - kk * kk) * cap * 0.55);
                b.set(x + ox, yc - 2, z, "minecraft:shroomlight");
            }
        }
    }

    /** 숲 바닥: 뒤틀린 균사 얼룩 · 뿌리 · 싹 (길 · 강 · 자리 제외) */
    static final class Cover implements FieldBuild.Piece {
        final int cx;
        final int cz;
        final int R;

        Cover(int cx, int cz, int R) {
            this.cx = cx;
            this.cz = cz;
            this.R = R;
        }

        @Override
        public int minX() {
            return cx - R - 6;
        }

        @Override
        public int maxX() {
            return cx + R + 6;
        }

        @Override
        public int minZ() {
            return cz - R - 6;
        }

        @Override
        public int maxZ() {
            return cz + R + 6;
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            double r = Math.hypot(x - cx, z - cz);
            if (r > R + 6 || !ground.land() || ground.hasWater()) return;
            if ((ground.flags & (FieldTerrain.ROAD | FieldTerrain.RIVER | FieldTerrain.PLOT | FieldTerrain.LANDING)) != 0) return;
            double n = 0.55 * FieldNoise.hash(x, z, 101) + 0.45 * (0.5 + 0.5 * Math.sin(x * 0.23 + 1.7) * Math.cos(z * 0.19 - 0.6));
            double edge = r <= R ? 0 : (r - R) / 6;
            if (n < 0.42 + edge * 0.5) return;
            out.set(ground.ground, "minecraft:warped_nylium");
            double p = FieldNoise.hash(x, z, 102);
            if (p < 0.16) out.set(ground.ground + 1, "minecraft:warped_roots");
            else if (p < 0.26) out.set(ground.ground + 1, "minecraft:nether_sprouts");
            else if (p < 0.28) out.set(ground.ground + 1, "minecraft:warped_fungus");
            else if (p > 0.985) out.set(ground.ground + 1, "minecraft:amethyst_cluster[facing=up,waterlogged=false]");
        }
    }

    // ------------------------------------------------------------------ 흩뿌림

    /** 섬마다의 흩뿌림 (지금은 공허 섬) */
    static void scatter(FieldTerrain t, List<Blueprint> bps, List<double[]> keep) {
        FieldTerrain.Column c = new FieldTerrain.Column();
        for (FieldPlan.Island is : t.plan().islands) {
            if (!is.id().equals("rift")) continue;
            int R = (int) is.radius();
            int x0 = (int) Math.floor((is.x() - R) / CELL);
            int x1 = (int) Math.floor((is.x() + R) / CELL);
            int z0 = (int) Math.floor((is.z() - R) / CELL);
            int z1 = (int) Math.floor((is.z() + R) / CELL);
            for (int gx = x0; gx <= x1; gx++) {
                for (int gz = z0; gz <= z1; gz++) {
                    double roll = h(gx, gz, 111);
                    if (roll > 0.62) continue;
                    int x = gx * CELL + 3 + (int) (h(gx, gz, 112) * (CELL - 6));
                    int z = gz * CELL + 3 + (int) (h(gx, gz, 113) * (CELL - 6));
                    boolean near = false;
                    for (double[] k : keep) near |= Math.hypot(x - k[0], z - k[1]) < k[2];
                    if (near) continue;
                    t.sample(x, z, c);
                    if (c.island == null || !c.island.id().equals(is.id()) || !c.land() || c.hasWater() || c.coast < 14 || c.floatTop > c.floatBottom) continue;
                    if ((c.flags & (FieldTerrain.ROAD | FieldTerrain.ROAD_EDGE | FieldTerrain.RIVER | FieldTerrain.PLOT | FieldTerrain.LANDING)) != 0) continue;
                    if (t.roadDistance(x, z) < 7) continue;
                    // 발밑 고르기: 둘레 네 칸 중 가장 낮은 땅 (높은 쪽은 묻힘)
                    int g = c.ground;
                    boolean steep = false;
                    for (int[] d : new int[][] {{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
                        int gg = FieldHel.ground(t, x + d[0], z + d[1]);
                        steep |= Math.abs(gg - c.ground) > 3;
                        g = Math.min(g, gg);
                    }
                    if (steep) continue;
                    boolean hel = c.biome.equals("mmorpg:helheim");
                    Blueprint b = new Blueprint(x, g, z, new String[] {"south", "west", "north", "east"}[(int) (h(gx, gz, 114) * 4)]);
                    double k = roll / 0.62;
                    int seed = gx * 7919 + gz;
                    if (hel) {
                        if (k < 0.42) FieldHel.paleTree(b, 6 + (int) (h(gx, gz, 115) * 6), seed);
                        else if (k < 0.6) bones(b, seed);
                        else if (k < 0.75) graveCluster(b, seed);
                        else if (k < 0.88) iceShard(b, seed);
                        else boulder(b, seed);
                    } else {
                        if (k < 0.3) boulder(b, seed);
                        else if (k < 0.48) crystal(b, seed);
                        else if (k < 0.62) brokenPillar(b, seed);
                        else if (k < 0.85) fungus(b, 4 + (int) (h(gx, gz, 116) * 4), 2, 1, seed, false);
                        else deadShrub(b, seed);
                    }
                    bps.add(b);
                }
            }
        }
    }

    /** 바위 (응회암 · 심층암 덩이 2 ~ 3칸) */
    static void boulder(Blueprint b, int seed) {
        int r = 1 + (int) (h(seed, 1, 121) * 2);
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                double d = Math.hypot(x, z);
                if (d > r + 0.3) continue;
                int hh = (int) Math.round((r + 0.6 - d) * 1.3 + h(seed + x, z, 122));
                if (hh > 0) b.fill(x, 0, z, x, hh, z, "minecraft:tuff|minecraft:cobbled_deepslate|minecraft:deepslate|minecraft:tuff");
            }
        }
        if (h(seed, 2, 121) < 0.4) b.set(r, 1, 0, "minecraft:cobbled_deepslate_slab[type=bottom]");
    }

    /** 자수정 송이 (돋은 덩이 · 송이 · 둘레 방해석) */
    static void crystal(Blueprint b, int seed) {
        b.fill(-1, 0, -1, 1, 0, 1, "minecraft:calcite|minecraft:smooth_basalt|minecraft:calcite");
        b.fill(0, 1, 0, 0, 1 + (int) (h(seed, 1, 123) * 2), 0, "minecraft:amethyst_block|minecraft:budding_amethyst");
        int top = 2 + (int) (h(seed, 1, 123) * 2);
        b.set(0, top, 0, "minecraft:amethyst_cluster[facing=up,waterlogged=false]");
        b.set(1, 1, 0, "minecraft:amethyst_cluster[facing=up,waterlogged=false]");
        b.set(-1, 1, 1, "minecraft:large_amethyst_bud[facing=up,waterlogged=false]");
        b.set(0, 1, -1, "minecraft:medium_amethyst_bud[facing=up,waterlogged=false]");
    }

    /** 부러진 기둥 (심층암 타일 · 옆에 쓰러진 토막) */
    static void brokenPillar(Blueprint b, int seed) {
        int hh = 2 + (int) (h(seed, 1, 124) * 4);
        b.fill(0, 0, 0, 0, hh, 0, "minecraft:deepslate_tiles|minecraft:cracked_deepslate_tiles|minecraft:polished_deepslate");
        b.set(0, 1, 0, "minecraft:chiseled_deepslate");
        b.set(0, hh + 1, 0, "minecraft:deepslate_tile_slab[type=bottom]");
        b.set(2, 1, 0, "minecraft:deepslate_tiles");
        b.set(3, 1, 0, "minecraft:cracked_deepslate_tiles");
        b.set(1, 1, 1, "minecraft:deepslate_tile_slab[type=bottom]");
    }

    /** 마른 덤불 (굵은 흙 얼룩) */
    static void deadShrub(Blueprint b, int seed) {
        b.set(0, 0, 0, "minecraft:coarse_dirt");
        b.set(0, 1, 0, "minecraft:dead_bush");
        b.set(1, 0, 0, "minecraft:rooted_dirt");
        if (h(seed, 1, 125) < 0.5) {
            b.set(-1, 0, 1, "minecraft:coarse_dirt");
            b.set(-1, 1, 1, "minecraft:dead_bush");
        }
    }

    /** 뼈 무더기 (뼈 블록 · 해골 · 영혼 흙) */
    static void bones(Blueprint b, int seed) {
        b.fill(-1, 0, -1, 1, 0, 1, "minecraft:soul_soil|minecraft:bone_block[axis=y]|minecraft:soul_soil");
        b.set(0, 1, 0, "minecraft:bone_block[axis=x]");
        b.set(1, 1, 0, "minecraft:bone_block[axis=z]");
        b.set(0, 2, 0, "minecraft:skeleton_skull[rotation=" + (int) (h(seed, 1, 126) * 16) + "]");
        if (h(seed, 2, 126) < 0.5) b.set(-1, 1, 1, "minecraft:bone_block[axis=y]");
        if (h(seed, 3, 126) < 0.3) b.set(1, 1, -1, "minecraft:bone_block[axis=x]");
    }

    /** 비석 두셋 */
    static void graveCluster(Blueprint b, int seed) {
        for (int i = 0; i < 3; i++) {
            if (i == 2 && h(seed, i, 127) < 0.5) break;
            int x = i * 2 - 2;
            b.set(x, 1, 0, i % 2 == 0 ? "minecraft:cobbled_deepslate_wall" : "minecraft:polished_blackstone_wall");
            if (i == 1) b.set(x, 2, 0, "minecraft:deepslate_tile_slab[type=bottom]");
            b.set(x, 0, 1, "minecraft:coarse_dirt");
        }
        if (h(seed, 9, 127) < 0.35) b.set(0, 1, 1, "minecraft:white_candle[candles=1,lit=true]");
    }

    /** 얼음 가시 (단단한 얼음 · 푸른 얼음 — 니플헬의 찬 기운) */
    static void iceShard(Blueprint b, int seed) {
        int hh = 3 + (int) (h(seed, 1, 128) * 5);
        b.fill(0, 0, 0, 0, hh, 0, "minecraft:packed_ice|minecraft:blue_ice|minecraft:packed_ice");
        b.fill(1, 0, 0, 1, hh / 2, 0, "minecraft:packed_ice");
        b.fill(0, 0, 1, 0, hh / 3, 1, "minecraft:blue_ice");
        b.set(-1, 0, 0, "minecraft:packed_ice");
        b.set(0, 1, -1, "minecraft:snow[layers=2]");
    }
}
