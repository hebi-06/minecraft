package mmorpg.core.field;

/**
 * 2026-12-22 마을 섬 성 (사용자 "마을이나 성이 개작네 애네 좀 키우고"): 한마당 북문 밖에 붙은 왕성 — 성벽 네모 (53 × 37 · 높이 12 · 성가퀴) · 모서리 둥근 탑 넷
 * (원뿔 지붕 · 깃발) · 남쪽 성문 (마을 북문과 이어짐 — 양옆 네모 탑 · 내림 쇠살문) · 북쪽 작은 문 (세계수로 가는 길) · 안뜰 (우물 · 깃대 · 등 · 나무) ·
 * 본성 (21 × 15 · 높이 22 · 네 모서리 작은 탑 · 가운데 높은 탑 — 멀리서 보이는 뾰족 지붕).
 * 설계 가운데 (0, 0), 앞 (남쪽 +z) 이 마을 쪽. 블록은 마을 (FieldCity) 과 같은 돌 벽돌 · 짙은 슬레이트 기와.
 */
final class FieldCastle {
    private FieldCastle() {}

    static final int HX = 26;
    static final int HZ = 18;
    static final String WALL = "minecraft:stone_bricks|minecraft:stone_bricks|minecraft:mossy_stone_bricks|minecraft:cracked_stone_bricks|minecraft:stone_bricks";
    static final String TRIM = "minecraft:polished_andesite";
    static final String ROOF = "minecraft:deepslate_tiles";
    static final String BANNER = "minecraft:blue_wall_banner";
    /** 성벽 바깥 면 아래 (이끼 · 금이 더 많음 — 2026-12-22 아래가 어두운 그러데이션) */
    static final String WALL_LOW = "minecraft:mossy_stone_bricks|minecraft:stone_bricks|minecraft:cracked_stone_bricks|minecraft:mossy_cobblestone|minecraft:mossy_stone_bricks";

    /** 성 전체 (b 의 (0, 0, 0) = 가운데 · 땅 높이) */
    static void castle(Blueprint b) {
        b.air(-HX - 6, 1, -HZ - 6, HX + 6, 44, HZ + 6);
        b.fill(-HX, -6, -HZ, HX, 0, HZ, "minecraft:cobblestone");
        // 안뜰 바닥: 돌 벽돌 · 가운데 십자 길 (안산암)
        b.fill(-HX + 3, 0, -HZ + 3, HX - 3, 0, HZ - 3, "minecraft:stone_bricks|minecraft:andesite|minecraft:stone_bricks|minecraft:cobblestone");
        b.fill(-2, 0, -HZ, 2, 0, HZ, "minecraft:polished_andesite");
        b.fill(-HX + 3, 0, 6, HX - 3, 0, 8, "minecraft:polished_andesite");
        curtain(b);
        for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) cornerTower(b, sx * HX, sz * HZ, sx, sz);
        gatehouse(b);
        postern(b);
        keep(b, 0, -5);
        yard(b);
    }

    /** 성벽 (두께 3 · 높이 12 · 바깥 성가퀴 · 안쪽 걷는 길) */
    static void curtain(Blueprint b) {
        int H = 12;
        for (int x = -HX; x <= HX; x++) {
            for (int z = -HZ; z <= HZ; z++) {
                int ex = HX - Math.abs(x);
                int ez = HZ - Math.abs(z);
                int e = Math.min(ex, ez);
                if (e > 2) continue;
                b.fill(x, 1, z, x, H, z, WALL);
                if (e == 0) {
                    b.set(x, H + 1, z, "minecraft:stone_bricks");
                    if (Math.floorMod(x + z, 2) == 0) b.set(x, H + 2, z, "minecraft:stone_bricks");
                } else {
                    b.set(x, H, z, "minecraft:stone_brick_slab[type=top]");
                }
                if (e == 0 && (Math.floorMod(x, 6) == 0 && ez == 0 || Math.floorMod(z, 6) == 0 && ex == 0)) b.set(x, 7, z, "minecraft:air");
            }
        }
        // 바깥 띠 · 아래 기단
        for (int x = -HX; x <= HX; x++) {
            b.set(x, H - 3, -HZ, TRIM);
            b.set(x, H - 3, HZ, TRIM);
            b.set(x, 1, -HZ, "minecraft:cobblestone");
            b.set(x, 1, HZ, "minecraft:cobblestone");
        }
        for (int z = -HZ; z <= HZ; z++) {
            b.set(-HX, H - 3, z, TRIM);
            b.set(HX, H - 3, z, TRIM);
            b.set(-HX, 1, z, "minecraft:cobblestone");
            b.set(HX, 1, z, "minecraft:cobblestone");
        }
        // 2026-12-22 깊이 · 그러데이션 (사용자 "마크 건축물들 잘 지어진것들 참고해서" — 왕성도): 바깥 면 아래 두 줄은 이끼 돌, 성가퀴 아래 받침 띠
        // (바깥으로 거꾸로 계단 — 그림자 줄), 앞 (남) 성벽 바깥에 파란 깃발 (성문 둘레는 성문이 덮음)
        for (int x = -HX; x <= HX; x++) {
            for (int z : new int[] {-HZ, HZ}) {
                b.fill(x, 2, z, x, 3, z, WALL_LOW);
                b.set(x, H - 1, z + (z > 0 ? 1 : -1), "minecraft:stone_brick_stairs[facing=" + (z > 0 ? "north" : "south") + ",half=top]");
            }
        }
        for (int z = -HZ; z <= HZ; z++) {
            for (int x : new int[] {-HX, HX}) {
                b.fill(x, 2, z, x, 3, z, WALL_LOW);
                b.set(x + (x > 0 ? 1 : -1), H - 1, z, "minecraft:stone_brick_stairs[facing=" + (x > 0 ? "west" : "east") + ",half=top]");
            }
        }
        for (int x = -HX + 6; x <= HX - 6; x += 7) {
            if (Math.abs(x) < 8) continue;
            b.set(x, H - 3, HZ + 1, BANNER + "[facing=south]");
            b.set(x, H - 3, -HZ - 1, BANNER + "[facing=north]");
        }
        // 안쪽 계단 (양옆 — 성벽 위로)
        for (int side = -1; side <= 1; side += 2) {
            int x0 = side * (HX - 3);
            for (int k = 0; k < 12; k++) {
                if (k > 0) b.fill(x0, 1, -8 + k, x0, k, -8 + k, "minecraft:stone_bricks");
                b.set(x0, 1 + k, -8 + k, "minecraft:stone_brick_stairs[facing=north,half=bottom]");
            }
        }
    }

    /** 모서리 둥근 탑: 반지름 5 · 높이 20 · 성가퀴 · 원뿔 지붕 · 깃발 둘 (바깥 두 면) */
    static void cornerTower(Blueprint b, int cx, int cz, int sx, int sz) {
        int R = 5;
        int H = 20;
        double ro = R + 0.4;
        for (int x = -R - 2; x <= R + 2; x++) {
            for (int z = -R - 2; z <= R + 2; z++) {
                double d = Math.hypot(x, z);
                if (d <= ro) {
                    b.fill(cx + x, -6, cz + z, cx + x, H, cz + z, WALL);
                    if (d > ro - 1.1) {
                        b.set(cx + x, H - 4, cz + z, TRIM);
                        b.set(cx + x, 10, cz + z, TRIM);
                    }
                }
                if (d > ro && d <= ro + 1.05) {
                    b.set(cx + x, H, cz + z, "minecraft:stone_bricks");
                    b.set(cx + x, H + 1, cz + z, "minecraft:stone_bricks");
                    if (Math.floorMod(x + z, 2) == 0) b.set(cx + x, H + 2, cz + z, "minecraft:stone_bricks");
                }
                if (d <= ro + 0.6) {
                    int ry = H + 2 + (int) Math.round((ro + 0.6 - d) * 2.1);
                    b.fill(cx + x, H + 1, cz + z, cx + x, ry, cz + z, ROOF);
                }
            }
        }
        int peak = H + 2 + (int) Math.round((ro + 0.6) * 2.1);
        b.fill(cx, peak + 1, cz, cx, peak + 3, cz, "minecraft:dark_oak_fence");
        b.set(cx, peak + 4, cz, "minecraft:lightning_rod[facing=up]");
        // 활 틈 · 깃발 · 등
        for (int y : new int[] {5, 9, 14}) {
            b.set(cx + sx * R, y, cz, "minecraft:air");
            b.set(cx + sx * R, y + 1, cz, "minecraft:air");
            b.set(cx, y, cz + sz * R, "minecraft:air");
            b.set(cx, y + 1, cz + sz * R, "minecraft:air");
        }
        b.set(cx + sx * (R + 1), H - 2, cz + sz * 2, BANNER + "[facing=" + (sx > 0 ? "east" : "west") + "]");
        b.set(cx + sx * 2, H - 2, cz + sz * (R + 1), BANNER + "[facing=" + (sz > 0 ? "south" : "north") + "]");
        b.set(cx + sx * 3, H - 1, cz + sz * 4, "minecraft:lantern[hanging=true]");
    }

    /** 남쪽 성문 (마을 북문과 맞닿음): 문 5칸 · 양옆 네모 탑 (7 × 7 · 높이 18) · 문 위 방 · 쇠살문 · 깃발 · 등 */
    static void gatehouse(Blueprint b) {
        int z0 = HZ - 3;
        int z1 = HZ + 3;
        for (int side = -1; side <= 1; side += 2) {
            int x0 = side < 0 ? -9 : 3;
            int x1 = side < 0 ? -3 : 9;
            b.fill(x0, -6, z0, x1, 17, z1, WALL);
            b.fill(x0, 13, z0, x1, 13, z1, TRIM);
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                    if (edge) {
                        b.set(x, 18, z, "minecraft:stone_bricks");
                        if (Math.floorMod(x + z, 2) == 0) b.set(x, 19, z, "minecraft:stone_bricks");
                    }
                }
            }
            b.fill(x0 + 1, 17, z0 + 1, x1 - 1, 17, z1 - 1, "minecraft:stone_bricks");
            int mid = side < 0 ? -6 : 6;
            for (int y : new int[] {6, 10, 15}) b.fill(mid, y, z1, mid, y + 1, z1, "minecraft:air");
            b.set(mid, 11, z1 + 1, BANNER + "[facing=south]");
            b.set(mid, 4, z1 + 1, "minecraft:lantern[hanging=false]");
            b.set(mid, 3, z1 + 1, "minecraft:stone_brick_wall");
        }
        // 문 위 (들보 · 방) · 통로
        b.fill(-2, 7, z0, 2, 15, z1, WALL);
        b.fill(-2, 16, z0, 2, 16, z1, "minecraft:stone_bricks");
        for (int x = -2; x <= 2; x++) if (Math.floorMod(x, 2) == 0) b.set(x, 17, z1, "minecraft:stone_bricks");
        b.fill(-2, 1, z0 - 1, 2, 6, z1 + 1, "minecraft:air");
        b.fill(-2, 0, z0 - 1, 2, 0, z1 + 1, "minecraft:polished_andesite");
        b.fill(-2, 6, z1, 2, 6, z1, "minecraft:iron_bars");
        b.set(0, 6, z1, TRIM);
        b.set(0, 9, z1 + 1, BANNER + "[facing=south]");
        b.set(0, 6, z0 - 1, "minecraft:lantern[hanging=true]");
    }

    /** 북쪽 작은 문 (세계수 길 — 3칸) */
    static void postern(Blueprint b) {
        b.fill(-1, 1, -HZ - 1, 1, 4, -HZ + 3, "minecraft:air");
        b.fill(-1, 0, -HZ - 1, 1, 0, -HZ + 3, "minecraft:polished_andesite");
        b.fill(-2, 5, -HZ, 2, 5, -HZ, TRIM);
        b.set(-2, 4, -HZ - 1, "minecraft:lantern[hanging=false]");
        b.set(2, 4, -HZ - 1, "minecraft:lantern[hanging=false]");
        b.set(-2, 3, -HZ - 1, "minecraft:stone_brick_wall");
        b.set(2, 3, -HZ - 1, "minecraft:stone_brick_wall");
    }

    /** 본성: 가운데 (kx, kz) · 21 × 15 · 높이 22 · 성가퀴 · 네 모서리 작은 탑 · 가운데 높은 탑 (높이 34 · 원뿔) · 남쪽 큰 문 · 계단 · 창 */
    static void keep(Blueprint b, int kx, int kz) {
        int hx = 10;
        int hz = 7;
        int H = 22;
        b.fill(kx - hx, -6, kz - hz, kx + hx, 0, kz + hz, "minecraft:cobblestone");
        b.walls(kx - hx, 1, kz - hz, kx + hx, H, kz + hz, WALL);
        for (int y : new int[] {7, 14}) {
            b.fill(kx - hx + 1, y, kz - hz + 1, kx + hx - 1, y, kz + hz - 1, "minecraft:spruce_planks");
            b.walls(kx - hx, y, kz - hz, kx + hx, y, kz + hz, TRIM);
        }
        b.fill(kx - hx, H, kz - hz, kx + hx, H, kz + hz, "minecraft:stone_bricks");
        for (int x = kx - hx - 1; x <= kx + hx + 1; x++) {
            for (int z = kz - hz - 1; z <= kz + hz + 1; z++) {
                boolean edge = x == kx - hx - 1 || x == kx + hx + 1 || z == kz - hz - 1 || z == kz + hz + 1;
                if (!edge) continue;
                b.set(x, H, z, "minecraft:stone_bricks");
                b.set(x, H + 1, z, "minecraft:stone_bricks");
                if (Math.floorMod(x + z, 2) == 0) b.set(x, H + 2, z, "minecraft:stone_bricks");
            }
        }
        // 창 (아치 — 층마다 3칸 간격)
        for (int y : new int[] {3, 10, 17}) {
            for (int x = kx - hx + 3; x <= kx + hx - 3; x += 4) {
                b.fill(x, y, kz + hz, x, y + 2, kz + hz, "minecraft:glass_pane");
                b.fill(x, y, kz - hz, x, y + 2, kz - hz, "minecraft:glass_pane");
                b.set(x, y + 3, kz + hz + 1, "minecraft:stone_brick_slab[type=top]");
            }
            for (int z = kz - hz + 3; z <= kz + hz - 3; z += 4) {
                b.fill(kx - hx, y, z, kx - hx, y + 2, z, "minecraft:glass_pane");
                b.fill(kx + hx, y, z, kx + hx, y + 2, z, "minecraft:glass_pane");
            }
        }
        // 모서리 작은 탑 (반지름 2.5 · 높이 H + 6 · 원뿔)
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int ox = kx + sx * hx;
                int oz = kz + sz * hz;
                for (int x = -3; x <= 3; x++) {
                    for (int z = -3; z <= 3; z++) {
                        double d = Math.hypot(x, z);
                        if (d <= 2.6) b.fill(ox + x, -4, oz + z, ox + x, H + 6, oz + z, WALL);
                        if (d <= 3.2) {
                            int ry = H + 7 + (int) Math.round((3.2 - d) * 2.2);
                            b.fill(ox + x, H + 7, oz + z, ox + x, ry, oz + z, ROOF);
                        }
                    }
                }
                b.set(ox, H + 15, oz, "minecraft:lightning_rod[facing=up]");
            }
        }
        // 가운데 높은 탑 (7 × 7 · 높이 34 · 원뿔 · 깃대)
        int tz = kz - 1;
        b.fill(kx - 3, H + 1, tz - 3, kx + 3, 34, tz + 3, WALL);
        b.fill(kx - 3, 30, tz - 3, kx + 3, 30, tz + 3, TRIM);
        for (int x : new int[] {kx - 3, kx + 3}) b.fill(x, 26, tz, x, 28, tz, "minecraft:glass_pane");
        for (int z : new int[] {tz - 3, tz + 3}) b.fill(kx, 26, z, kx, 28, z, "minecraft:glass_pane");
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                double d = Math.max(Math.abs(x), Math.abs(z));
                int ry = 35 + (int) Math.round((4.2 - d) * 2.6);
                if (d <= 4) b.fill(kx + x, 35, tz + z, kx + x, ry, tz + z, ROOF);
            }
        }
        b.fill(kx, 47, tz, kx, 50, tz, "minecraft:dark_oak_fence");
        b.set(kx + 1, 49, tz, BANNER + "[facing=east]");
        b.set(kx - 1, 49, tz, BANNER + "[facing=west]");
        // 남쪽 큰 문 · 앞 계단 · 깃발 · 등
        b.fill(kx - 1, 1, kz + hz, kx + 1, 4, kz + hz, "minecraft:air");
        b.set(kx, 5, kz + hz, TRIM);
        b.set(kx - 1, 1, kz + hz, "minecraft:dark_oak_door[facing=south,half=lower,hinge=left,open=false]");
        b.set(kx - 1, 2, kz + hz, "minecraft:dark_oak_door[facing=south,half=upper,hinge=left,open=false]");
        b.set(kx + 1, 1, kz + hz, "minecraft:dark_oak_door[facing=south,half=lower,hinge=right,open=false]");
        b.set(kx + 1, 2, kz + hz, "minecraft:dark_oak_door[facing=south,half=upper,hinge=right,open=false]");
        b.fill(kx - 3, 0, kz + hz + 1, kx + 3, 0, kz + hz + 3, "minecraft:polished_andesite");
        for (int x : new int[] {kx - 4, kx + 4}) {
            b.set(x, 9, kz + hz + 1, BANNER + "[facing=south]");
            b.set(x, 3, kz + hz + 1, "minecraft:lantern[hanging=false]");
            b.fill(x, 1, kz + hz + 1, x, 2, kz + hz + 1, "minecraft:stone_brick_wall");
        }
        // 안: 붉은 길 · 기둥 · 등
        b.fill(kx - 1, 1, kz - hz + 2, kx + 1, 1, kz + hz - 1, "minecraft:red_carpet");
        for (int z = kz - hz + 2; z <= kz + hz - 2; z += 4) {
            b.fill(kx - 4, 1, z, kx - 4, 6, z, "minecraft:polished_andesite");
            b.fill(kx + 4, 1, z, kx + 4, 6, z, "minecraft:polished_andesite");
        }
        b.set(kx, 6, kz, "minecraft:lantern[hanging=true]");
        b.set(kx, 13, kz, "minecraft:lantern[hanging=true]");
    }

    /** 안뜰: 우물 · 깃대 둘 · 등 · 나무 · 짐 · 마구간 (동쪽 벽 곁) */
    static void yard(Blueprint b) {
        // 우물 (남동)
        b.fill(12, 1, 9, 14, 1, 11, "minecraft:stone_bricks");
        b.set(13, 1, 10, "minecraft:water");
        for (int[] p : new int[][] {{12, 9}, {14, 9}, {12, 11}, {14, 11}}) b.fill(p[0], 2, p[1], p[0], 3, p[1], "minecraft:dark_oak_fence");
        b.fill(12, 4, 9, 14, 4, 11, "minecraft:dark_oak_slab[type=bottom]");
        // 깃대 (문 안쪽 양옆)
        for (int x : new int[] {-6, 6}) {
            b.fill(x, 1, 11, x, 9, 11, "minecraft:dark_oak_fence");
            b.set(x, 8, 12, BANNER + "[facing=south]");
        }
        // 등 기둥
        for (int[] p : new int[][] {{-12, 4}, {12, 4}, {-12, -10}, {12, -10}, {-4, 13}, {4, 13}}) {
            b.fill(p[0], 1, p[1], p[0], 3, p[1], "minecraft:dark_oak_fence");
            b.set(p[0], 4, p[1], "minecraft:lantern[hanging=false]");
        }
        // 나무 · 꽃 (서쪽 뜰)
        for (int[] p : new int[][] {{-18, 10}, {-14, 13}, {-19, -10}}) {
            Blueprint t = b;
            t.set(p[0], 0, p[1], "minecraft:grass_block");
            t.fill(p[0], 1, p[1], p[0], 4, p[1], "minecraft:oak_log[axis=y]");
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (x * x + z * z > 5) continue;
                    t.set(p[0] + x, 4, p[1] + z, "minecraft:oak_leaves[persistent=true]");
                    if (x * x + z * z <= 2) t.set(p[0] + x, 5, p[1] + z, "minecraft:oak_leaves[persistent=true]");
                }
            }
            t.set(p[0], 4, p[1], "minecraft:oak_log[axis=y]");
        }
        // 마구간 (동쪽 벽 곁 — 지붕 · 칸막이 · 건초)
        b.fill(17, 1, -12, 22, 1, 2, "minecraft:spruce_planks");
        b.fill(17, 5, -13, 23, 5, 3, "minecraft:spruce_slab[type=bottom]");
        for (int z = -12; z <= 2; z += 3) {
            b.fill(17, 1, z, 17, 4, z, "minecraft:spruce_log[axis=y]");
            b.fill(18, 1, z, 22, 1, z, "minecraft:spruce_fence");
        }
        b.fill(20, 1, -11, 22, 2, -10, "minecraft:hay_block[axis=y]");
        b.set(21, 1, -4, "minecraft:hay_block[axis=y]");
        // 짐 (서쪽 벽 곁)
        for (int z = -10; z <= -4; z += 2) {
            b.set(-21, 1, z, "minecraft:barrel[facing=up]");
            b.set(-22, 1, z + 1, "minecraft:barrel[facing=up]");
        }
    }
}
