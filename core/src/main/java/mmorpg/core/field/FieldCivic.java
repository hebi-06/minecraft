package mmorpg.core.field;

/**
 * 2026-12-22 한마당의 큰 건물 다시 짓기 (사용자 "랜드마크들은 특별히 힘을 더 써서 잘 만들어야 함 마탑이나 시전이나 길드나 이런거"): 모험가 길드 회관 · 마탑 ·
 * 시전 (장터). 설계 좌표 — 앞 = +z (설계의 남쪽), 왼쪽 위 = (0, 0), y 0 = 바닥.
 */
public final class FieldCivic {
    private FieldCivic() {}

    static final String GOLD = "minecraft:gold_block";
    static final String STONE = "minecraft:stone_bricks|minecraft:stone_bricks|minecraft:stone_bricks|minecraft:mossy_stone_bricks|minecraft:cracked_stone_bricks";
    /** 돌벽 맨 아래 두 줄 (땅에 닿아 이끼 · 금이 더 많음 — 마크 건축의 아래가 어두운 그러데이션) */
    static final String STONE_LOW = "minecraft:mossy_stone_bricks|minecraft:stone_bricks|minecraft:cracked_stone_bricks|minecraft:mossy_cobblestone|minecraft:mossy_stone_bricks";
    static final String TRIM = "minecraft:polished_andesite";
    static final String FRAME = "minecraft:dark_oak_log";
    static final String PLASTER = "minecraft:calcite";

    // ------------------------------------------------------------------ 도움 (모양)

    /** 가로 (x) 로 지붕 기와 계단 한 줄 */
    static String stair(String block, String facing, boolean top) {
        return block + "[facing=" + facing + ",half=" + (top ? "top" : "bottom") + "]";
    }

    /** 둥근 원판 (y 한 층, 반지름 r — 칸 가운데가 r 안) */
    static void disk(Blueprint b, int cx, int cz, int y, double r, String block) {
        int R = (int) Math.ceil(r);
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                if (Math.hypot(x, z) <= r) b.set(cx + x, y, cz + z, block);
            }
        }
    }

    /** 둥근 벽 (y0 ~ y1, 바깥 반지름 r · 두께 t) */
    static void tube(Blueprint b, int cx, int cz, int y0, int y1, double r, double t, String block) {
        int R = (int) Math.ceil(r);
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                double d = Math.hypot(x, z);
                if (d <= r && d > r - t) b.fill(cx + x, y0, cz + z, cx + x, y1, cz + z, block);
            }
        }
    }

    /**
     * 문 · 창의 둥근 머리 (가로 열린 칸 x1 ~ x2 · 벽 z · 꼭대기 y): 위 귀에 거꾸로 놓은 계단 — 거꾸로 계단은 facing 쪽 아래 4분의 1이 차므로
     * 왼쪽 귀 (x1) 는 서쪽 (기둥 쪽) 을 봐야 둥글게 깎인 머리가 됨
     */
    static void archTop(Blueprint b, int x1, int x2, int z, int y, String stairs) {
        b.set(x1, y, z, stair(stairs, "west", true));
        b.set(x2, y, z, stair(stairs, "east", true));
    }

    /** archTop 의 z 방향 (열린 칸 z1 ~ z2 · 벽 x) */
    static void archTopZ(Blueprint b, int x, int z1, int z2, int y, String stairs) {
        b.set(x, y, z1, stair(stairs, "north", true));
        b.set(x, y, z2, stair(stairs, "south", true));
    }

    /** 걸린 등 (사슬 n 칸 아래 등) */
    static void hanging(Blueprint b, int x, int yTop, int z, int chain) {
        for (int i = 0; i < chain; i++) b.set(x, yTop - i, z, "minecraft:iron_chain[axis=y]");
        b.set(x, yTop - chain, z, "minecraft:lantern[hanging=true]");
    }

    /** 화로 (받침 + 모닥불) */
    static void brazier(Blueprint b, int x, int y, int z) {
        b.set(x, y, z, "minecraft:polished_andesite");
        b.set(x, y + 1, z, "minecraft:campfire[lit=true,signal_fire=false]");
    }

    // ------------------------------------------------------------------ 마탑

    /** 마탑 마당 반지름 (FieldCity 가 둘레 2칸 더 차지) */
    public static final int TOWER_COURT = 12;

    /** 둘레 방향이 가장 가까운 k · 45° 에서 몇 도 떨어졌나 (0 ~ 22.5 — 문 쪽 +z 는 90° 라 0) */
    static double off45(int x, int z) {
        double m = ((Math.toDegrees(Math.atan2(z, x)) % 45) + 45) % 45;
        return 22.5 - Math.abs(m - 22.5);
    }

    /** 둥근 벽 바깥에 붙는 받침 계단 방향 (벽 쪽을 봄) */
    static String inward(int x, int z) {
        if (Math.abs(x) >= Math.abs(z)) return x > 0 ? "west" : "east";
        return z > 0 ? "north" : "south";
    }

    /** 마탑 몸통 바깥 반지름 (높이마다 — 마크 건축의 탑처럼 20칸쯤마다 좁아짐: 28 · 46 에서 반 칸씩) */
    static double towerRadius(int y) {
        return y < 28 ? 6.5 : y < 46 ? 6.0 : 5.5;
    }

    /** 마탑 벽: 아래로 갈수록 어두운 흰 돌 (가로 띠 없이 칸마다 섞여 번짐 — 바닥 · 모서리가 어둡게 바래는 그러데이션) */
    static String towerWall(int y) {
        if (y < 7) return "minecraft:polished_diorite|minecraft:diorite|minecraft:polished_andesite|minecraft:calcite";
        if (y < 14) return "minecraft:calcite|minecraft:polished_diorite|minecraft:polished_diorite|minecraft:diorite";
        if (y < 30) return "minecraft:calcite|minecraft:calcite|minecraft:polished_diorite";
        return "minecraft:calcite|minecraft:calcite|minecraft:calcite|minecraft:polished_diorite";
    }

    /** 세로 한 줄을 같은 블록끼리 묶어 쌓음 (at(y) — null 이면 그 칸은 건드리지 않음) */
    static void column(Blueprint b, int x, int z, int y0, int y1, java.util.function.IntFunction<String> at) {
        int s = y0;
        String cur = at.apply(y0);
        for (int y = y0 + 1; y <= y1 + 1; y++) {
            String nx = y <= y1 ? at.apply(y) : null;
            if (y > y1 || !java.util.Objects.equals(nx, cur)) {
                if (cur != null) b.fill(x, s, z, x, y - 1, z, cur);
                s = y;
                cur = nx;
            }
        }
    }

    /** 각도 (도) 가 다른 각도에서 몇 도 떨어졌나 (0 ~ 180) */
    static double angleGap(double a, double c) {
        double g = Math.abs(((a - c) % 360 + 360) % 360);
        return g > 180 ? 360 - g : g;
    }

    /**
     * 마탑 — 별을 읽는 흰 탑 (가운데 (0, 0), 문 = 설계 +z). 볼바가 예언을 읽는 곳이라 꼭대기가 관측실이다. 2026-12-22 마크 건축 참고 (사용자 "유튜브나 검색에
     * 마크 건축물들 잘 지어진것들 참고해서"): 20칸쯤마다 좁아지는 몸통 · 한쪽에 붙은 작은 탑 (비대칭 실루엣) · 첨탑 둘레 작은 뾰족탑 넷 · 아래가 어두운 그러데이션 벽 ·
     * 창마다 턱과 처마 (깊이) · 천장에 사슬로 건 자수정 · 바닥 마법진.
     * 마당 (반지름 12): 돌 바닥 · 자수정 고리와 빛나는 마디 여덟 (마법진) · 낮은 흰 담 · 영혼 등 기둥 · 앞 아치 문 · 떠 있는 수정을 얹은 오벨리스크 넷 · 길까지 이어진 길.
     * 받침 (반지름 9 · 높이 3) 에 판 큰 계단 · 검은 테 문간 · 문 위 장미창 · 검은 지느러미 버팀.
     * 몸통 (반지름 6.5 → 6 → 5.5 · 꼭대기 58): 16 · 28 · 46 의 검은 띠와 자수정 줄 · 나선으로 도는 보라 창 · 33 둘레 발코니 · 뒤 왼쪽의 작은 탑 (꼭대기 47).
     * 관측실 (반지름 8.6 · 세 단으로 내민 받침 · 흰 기둥 · 큰 보라 창) · 원뿔 첨탑 (66 → 90, 자수정 띠 · 금 끝 · 둘레 뾰족탑 넷) · 그 위에 떠 있는 큰 수정 ·
     * 첨탑 둘레 떠 있는 돌 고리.
     * 1층: 작은 마법진 바닥 · 책장 고리 · 마법 부여대 · 독서대 · 양조대 · 가마솥 · 사슬에 건 자수정 — 볼바 자리 (npc).
     */
    public static void arcaneTower(Blueprint b, String npc) {
        final int F = 4;
        final int H = 58;
        final String dark = "minecraft:deepslate_tiles";
        final String trim = "minecraft:polished_deepslate";
        final String glow = "minecraft:pearlescent_froglight";
        final String glass = "minecraft:purple_stained_glass";
        final int C = TOWER_COURT;
        // 뒤 왼쪽 작은 탑 (가운데 · 반지름 · 꼭대기)
        final int tx = -7;
        final int tz = -3;
        final double tr = 2.6;
        final int TT = 38;
        final double tAng = Math.toDegrees(Math.atan2(tz, tx));
        b.air(-C - 1, 1, -C - 1, C + 1, 106, C + 1);
        // ---------------------------------------------------------------- 마당
        for (int x = -C; x <= C; x++) {
            for (int z = -C; z <= C; z++) {
                double d = Math.hypot(x, z);
                if (d > C + 0.4) continue;
                double o = off45(x, z);
                b.fill(x, -3, z, x, -1, z, "minecraft:cobblestone");
                String floor = ((int) Math.floor(d)) % 2 == 0 ? "minecraft:polished_andesite" : "minecraft:smooth_stone";
                if (Math.abs(d - 10.5) < 0.55) floor = o > 20.5 ? glow : "minecraft:amethyst_block";
                else if (d > 9.2 && d < 11.8 && o > 21.6) floor = "minecraft:calcite";
                b.set(x, 0, z, floor);
                if (d > C - 0.6 && !(z > 0 && Math.abs(x) <= 2)) {
                    // 낮은 흰 담 (돌 + 반 블록 — 담 블록은 세계를 만들 때 이어지지 않아 기둥만 늘어서 보였음, CI 50997176887)
                    b.set(x, 1, z, "minecraft:polished_diorite");
                    b.set(x, 2, z, "minecraft:polished_diorite_slab[type=bottom]");
                }
            }
        }
        for (int k = 0; k < 8; k++) {
            if (k == 2) continue;
            double a = Math.toRadians(k * 45);
            int px = (int) Math.round(Math.cos(a) * C);
            int pz = (int) Math.round(Math.sin(a) * C);
            b.fill(px, 1, pz, px, 3, pz, dark);
            b.set(px, 4, pz, "minecraft:soul_lantern[hanging=false]");
        }
        // 앞 아치 문 (z 12) · 길 (z 13 ~ 14)
        b.air(-2, 1, C + 1, 2, 4, C + 2);
        b.fill(-2, 0, C, 2, 0, C, "minecraft:polished_diorite");
        b.fill(-1, 0, C + 1, 1, 0, C + 2, "minecraft:polished_diorite");
        for (int x : new int[] {-3, 3}) {
            b.fill(x, 1, C, x, 5, C, dark);
            b.set(x, 6, C, "minecraft:deepslate_tile_wall");
            b.set(x, 7, C, "minecraft:amethyst_cluster[facing=up]");
        }
        b.fill(-2, 5, C, 2, 5, C, "minecraft:deepslate_tile_slab[type=top]");
        archTop(b, -2, 2, C, 4, "minecraft:deepslate_tile_stairs");
        b.set(0, 6, C, "minecraft:amethyst_block");
        b.set(-1, 6, C, stair("minecraft:deepslate_tile_stairs", "east", false));
        b.set(1, 6, C, stair("minecraft:deepslate_tile_stairs", "west", false));
        // 대각선 오벨리스크 넷 (위에 떠 있는 수정)
        for (int k = 0; k < 4; k++) {
            double a = Math.toRadians(45 + 90 * k);
            int ox = (int) Math.round(Math.cos(a) * 7.2);
            int oz = (int) Math.round(Math.sin(a) * 7.2);
            ox += Integer.signum(ox) * 2;
            oz += Integer.signum(oz) * 2;
            b.fill(ox, 1, oz, ox, 4, oz, dark);
            b.set(ox, 5, oz, "minecraft:deepslate_tile_slab[type=bottom]");
            b.set(ox, 7, oz, "minecraft:amethyst_cluster[facing=down]");
            b.set(ox, 8, oz, "minecraft:amethyst_block");
            b.set(ox, 9, oz, "minecraft:amethyst_cluster[facing=up]");
        }
        // ---------------------------------------------------------------- 받침 (반지름 9 · 높이 3) · 지느러미 버팀 (작은 탑 쪽은 빼고)
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 10; z++) {
                double d = Math.hypot(x, z);
                if (d <= 9.0) {
                    b.fill(x, 1, z, x, F - 2, z, towerWall(1));
                    b.set(x, F - 1, z, d > 8.2 ? trim : "minecraft:polished_diorite");
                }
                double ang = Math.toDegrees(Math.atan2(z, x));
                if (off45(x, z) > 21.3 && d > 6.5 && d <= 9.6 && angleGap(ang, tAng) > 32) {
                    int top = (int) Math.round(F + (9.6 - d) * 4.6);
                    b.fill(x, 1, z, x, top, z, "minecraft:deepslate_bricks");
                    b.set(x, top + 1, z, "minecraft:polished_deepslate_wall");
                }
            }
        }
        // 큰 계단 (받침을 파서 — z 8 ~ 10, 폭 5)
        for (int x = -2; x <= 2; x++) {
            b.fill(x, 1, 8, x, F - 1, 10, "minecraft:air");
            b.fill(x, 1, 8, x, 2, 8, "minecraft:polished_diorite");
            b.set(x, 3, 8, stair("minecraft:polished_diorite_stairs", "north", false));
            b.set(x, 1, 9, "minecraft:polished_diorite");
            b.set(x, 2, 9, stair("minecraft:polished_diorite_stairs", "north", false));
            b.set(x, 1, 10, stair("minecraft:polished_diorite_stairs", "north", false));
        }
        for (int x : new int[] {-3, 3}) {
            b.fill(x, 1, 8, x, 3, 10, trim);
            b.set(x, 4, 10, "minecraft:soul_lantern[hanging=false]");
        }
        // ---------------------------------------------------------------- 몸통 (좁아지는 둥근 벽 · 10칸마다 마루)
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                final double d = Math.hypot(x, z);
                if (d > 6.5) continue;
                column(b, x, z, F, H, y -> {
                    double ro = towerRadius(y);
                    if (d > ro) return "minecraft:air";
                    if (d > ro - 1.3) return towerWall(y);
                    return (y - F) % 10 == 9 ? "minecraft:dark_oak_planks" : "minecraft:air";
                });
                if (d > 5.2) b.set(x, F - 1, z, towerWall(F - 1));
                else b.set(x, F - 1, z, Math.abs(d - 3) < 0.5 ? "minecraft:amethyst_block" : d < 0.5 ? glow : "minecraft:polished_deepslate");
            }
        }
        // 띠 (16 · 28 · 46 — 28 · 46 은 좁아지는 곳의 처마): 검은 돌 · 자수정 · 반 블록
        for (int y : new int[] {16, 28, 46}) {
            double inner = towerRadius(y);
            double outer = towerRadius(y - 1) + 1.0;
            for (int x = -8; x <= 8; x++) {
                for (int z = -8; z <= 8; z++) {
                    double d = Math.hypot(x, z);
                    if (d <= inner || d > outer) continue;
                    b.set(x, y, z, trim);
                    b.set(x, y + 1, z, "minecraft:amethyst_block");
                    b.set(x, y + 2, z, "minecraft:polished_deepslate_slab[type=bottom]");
                }
            }
        }
        // 나선 창: 3칸마다 40° 씩 돌며 좁고 긴 보라 창 · 아래 턱 · 위 처마 · 안쪽 빛 (띠 · 발코니 · 문 위 · 작은 탑 쪽은 비움)
        for (int y = 8, k = 0; y + 2 <= H - 4; y += 3, k++) {
            boolean hit = false;
            for (int yy = y - 1; yy <= y + 3; yy++) {
                for (int bnd : new int[] {16, 28, 46}) if (yy >= bnd && yy <= bnd + 2) hit = true;
                if (yy >= 32 && yy <= 36) hit = true;
            }
            if (hit) continue;
            double deg = 90 + k * 40;
            if (y < 15 && angleGap(deg, 90) < 30) continue;
            if (angleGap(deg, tAng) < 34) continue;
            double ro = towerRadius(y);
            double a = Math.toRadians(deg);
            double ca = Math.cos(a);
            double sa = Math.sin(a);
            int wx = (int) Math.round(ca * (ro - 0.5));
            int wz = (int) Math.round(sa * (ro - 0.5));
            int ox = (int) Math.round(ca * (ro + 0.5));
            int oz = (int) Math.round(sa * (ro + 0.5));
            b.fill(wx, y, wz, wx, y + 2, wz, glass);
            if (ox != wx || oz != wz) {
                b.set(ox, y - 1, oz, "minecraft:deepslate_tile_slab[type=top]");
                b.set(ox, y + 3, oz, stair("minecraft:deepslate_tile_stairs", inward(ox, oz), true));
            }
            // 창 뒤 벽 칸: 유리 · 빛 · 유리 (밤에 창이 보랏빛으로 빛남)
            int ix = (int) Math.round(ca * (ro - 1.2));
            int iz = (int) Math.round(sa * (ro - 1.2));
            if (ix != wx || iz != wz) {
                b.set(ix, y, iz, glass);
                b.set(ix, y + 1, iz, glow);
                b.set(ix, y + 2, iz, glass);
            }
        }
        // 문간 (z 7): 검은 테 · 둥근 머리 · 자수정 쐐기돌 · 보라 깃발 · 문 (z 6) · 문 위 빛 창 · 장미창 (가운데 y 10)
        b.fill(-1, F, 6, 1, F + 3, 7, "minecraft:air");
        b.fill(-1, F, 6, -1, F + 2, 6, towerWall(F));
        b.fill(1, F, 6, 1, F + 2, 6, towerWall(F));
        b.set(0, F, 6, "minecraft:dark_oak_door[facing=north,half=lower,hinge=left,open=false]");
        b.set(0, F + 1, 6, "minecraft:dark_oak_door[facing=north,half=upper,hinge=left,open=false]");
        b.set(0, F + 2, 6, glass);
        b.fill(-1, F + 3, 6, 1, F + 3, 6, towerWall(F + 3));
        for (int x : new int[] {-2, 2}) b.fill(x, F, 7, x, F + 3, 7, dark);
        archTop(b, -1, 1, 7, F + 3, "minecraft:deepslate_tile_stairs");
        b.fill(-2, F + 4, 7, 2, F + 4, 7, "minecraft:deepslate_tile_slab[type=bottom]");
        b.set(0, F + 4, 7, "minecraft:amethyst_block");
        b.set(-2, F + 2, 8, "minecraft:purple_wall_banner[facing=south]");
        b.set(2, F + 2, 8, "minecraft:purple_wall_banner[facing=south]");
        for (int x = -2; x <= 2; x++) {
            for (int y = 8; y <= 12; y++) {
                double d = Math.hypot(x, y - 10);
                if (d > 2.3) continue;
                b.set(x, y, 6, x == 0 && y == 10 ? glow : (x == 0 || y == 10) ? trim : glass);
            }
        }
        // ---------------------------------------------------------------- 33 둘레 발코니 (바닥 33 · 난간 · 받침 계단 · 나가는 문 넷)
        for (int x = -9; x <= 9; x++) {
            for (int z = -9; z <= 9; z++) {
                double d = Math.hypot(x, z);
                if (d <= 6.0 || d > 8.4) continue;
                b.set(x, 33, z, "minecraft:dark_oak_slab[type=top]");
                if (d > 7.5) b.set(x, 34, z, "minecraft:dark_oak_fence");
                if (d <= 7.2) b.set(x, 32, z, stair("minecraft:deepslate_tile_stairs", inward(x, z), true));
            }
        }
        for (int k = 0; k < 4; k++) {
            int dx = new int[] {1, 0, -1, 0}[k];
            int dz = new int[] {0, 1, 0, -1}[k];
            for (int t = 5; t <= 6; t++) b.fill(dx * t, 34, dz * t, dx * t, 35, dz * t, "minecraft:air");
            b.set(dx * 8 + dz, 35, dz * 8 + dx, "minecraft:soul_lantern[hanging=false]");
        }
        // ---------------------------------------------------------------- 뒤 왼쪽 작은 탑 (가운데에서 7.6 · 반지름 2.6 — 몸통 밖으로 3칸 나옴 · 꼭대기 38 · 원뿔 지붕 39 ~ 48 · 창 둘)
        for (int x = tx - 4; x <= tx + 4; x++) {
            for (int z = tz - 4; z <= tz + 4; z++) {
                double d = Math.hypot(x - tx, z - tz);
                if (d <= tr) column(b, x, z, 1, TT, FieldCivic::towerWall);
                for (int y : new int[] {16, 28}) {
                    if (d > tr && d <= tr + 1.0 && Math.hypot(x, z) > towerRadius(y) + 0.6) {
                        b.set(x, y, z, trim);
                        b.set(x, y + 1, z, "minecraft:amethyst_block");
                        b.set(x, y + 2, z, "minecraft:polished_deepslate_slab[type=bottom]");
                    }
                }
                if (d > tr && d <= tr + 1.0 && Math.hypot(x, z) > towerRadius(TT)) b.set(x, TT, z, stair("minecraft:deepslate_tile_stairs", inward(x - tx, z - tz), true));
            }
        }
        for (int i = 0; i <= 9; i++) {
            double rr = (tr + 1.0) * (1 - i / 9.0);
            for (int x = tx - 4; x <= tx + 4; x++) {
                for (int z = tz - 4; z <= tz + 4; z++) {
                    double d = Math.hypot(x - tx, z - tz);
                    if (d > rr || (i != 0 && d <= rr - 1.4)) continue;
                    if (Math.hypot(x, z) <= towerRadius(TT + 1 + i)) continue;
                    b.set(x, TT + 1 + i, z, i == 4 ? "minecraft:amethyst_block" : dark);
                }
            }
        }
        b.set(tx, TT + 11, tz, "minecraft:amethyst_block");
        b.set(tx, TT + 12, tz, "minecraft:amethyst_cluster[facing=up]");
        for (int y : new int[] {20, 31}) {
            double a = Math.toRadians(tAng + (y == 20 ? 0 : 25));
            int wx = tx + (int) Math.round(Math.cos(a) * (tr - 0.4));
            int wz = tz + (int) Math.round(Math.sin(a) * (tr - 0.4));
            b.fill(wx, y, wz, wx, y + 2, wz, glass);
        }
        // ---------------------------------------------------------------- 관측실 (바닥 H · 세 단 받침 · 흰 기둥 · 큰 보라 창 · 뚜껑 H+7)
        int cy = H;
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 10; z++) {
                double d = Math.hypot(x, z);
                double ro = towerRadius(cy - 1);
                if (d > ro && d <= ro + 1.0) b.set(x, cy - 3, z, stair("minecraft:deepslate_tile_stairs", inward(x, z), true));
                if (d > ro && d <= ro + 2.0) b.set(x, cy - 2, z, d <= ro + 1.0 ? trim : stair("minecraft:deepslate_tile_stairs", inward(x, z), true));
                if (d > ro && d <= 8.6) b.set(x, cy - 1, z, d > 7.6 ? "minecraft:polished_deepslate_slab[type=top]" : trim);
                if (d <= 8.6) b.set(x, cy, z, d <= ro - 1.3 ? "minecraft:dark_oak_planks" : trim);
                if (d > 7.3 && d <= 8.6) {
                    b.fill(x, cy + 1, z, x, cy + 6, z, off45(x, z) < 3.5 ? towerWall(cy) : glass);
                    b.set(x, cy + 7, z, trim);
                }
                if (d <= 7.3) b.fill(x, cy + 1, z, x, cy + 7, z, "minecraft:air");
            }
        }
        b.set(0, cy + 1, 0, "minecraft:enchanting_table");
        b.set(2, cy + 1, 0, "minecraft:lectern[facing=west]");
        b.set(-2, cy + 1, 1, "minecraft:cartography_table");
        hanging(b, 0, cy + 6, 0, 2);
        // ---------------------------------------------------------------- 첨탑 (원뿔 24칸 — 자수정 띠 · 금 끝) · 둘레 뾰족탑 넷
        int sy = cy + 8;
        int SH = 24;
        for (int i = 0; i <= SH; i++) {
            double rr = 9.6 * (1 - i / (double) SH);
            int n = (int) Math.ceil(rr);
            for (int x = -n; x <= n; x++) {
                for (int z = -n; z <= n; z++) {
                    double d = Math.hypot(x, z);
                    if (d > rr) continue;
                    if (i != 0 && d <= rr - 1.4) continue;
                    String t = i % 6 == 3 ? "minecraft:amethyst_block" : dark;
                    if (i == 0 && d > 8.6) t = "minecraft:deepslate_tile_slab[type=bottom]";
                    b.set(x, sy + i, z, t);
                }
            }
        }
        for (int[] q : new int[][] {{6, 6}, {-6, 6}, {6, -6}, {-6, -6}}) {
            b.fill(q[0] - 1, sy, q[1] - 1, q[0] + 1, sy + 2, q[1] + 1, dark);
            b.set(q[0], sy + 3, q[1], "minecraft:amethyst_block");
            b.fill(q[0], sy + 4, q[1], q[0], sy + 6, q[1], dark);
            b.set(q[0], sy + 7, q[1], "minecraft:deepslate_tile_wall");
            b.set(q[0], sy + 8, q[1], "minecraft:amethyst_cluster[facing=up]");
            for (int[] e : new int[][] {{1, 0, 0}, {-1, 0, 1}, {0, 1, 2}, {0, -1, 3}}) {
                String f = new String[] {"west", "east", "north", "south"}[e[2]];
                b.set(q[0] + e[0] * 2, sy + 2, q[1] + e[1] * 2, stair("minecraft:deepslate_tile_stairs", f, false));
            }
        }
        b.set(0, sy + SH + 1, 0, GOLD);
        b.set(0, sy + SH + 2, 0, "minecraft:end_rod[facing=up]");
        // 떠 있는 큰 수정 (첨탑 끝 위 — 마름모 · 속에 빛)
        int qy = sy + SH + 9;
        for (int dy = -4; dy <= 4; dy++) {
            int rr = 2 - Math.abs(dy) / 2;
            for (int x = -rr; x <= rr; x++) {
                for (int z = -rr; z <= rr; z++) {
                    int m = Math.abs(x) + Math.abs(z);
                    if (m > rr) continue;
                    b.set(x, qy + dy, z, m == 0 ? glow : m == rr ? "minecraft:amethyst_block" : glass);
                }
            }
        }
        b.set(0, qy + 5, 0, "minecraft:amethyst_cluster[facing=up]");
        b.set(0, qy - 5, 0, "minecraft:amethyst_cluster[facing=down]");
        // 첨탑 둘레 떠 있는 돌 고리 (반지름 12 · 조각 여덟 — 높낮이 번갈아)
        int ry = sy + 9;
        for (int k = 0; k < 8; k++) {
            double a0 = Math.toRadians(k * 45 + 6);
            double a1 = Math.toRadians(k * 45 + 33);
            for (double a = a0; a <= a1; a += 0.03) {
                int x = (int) Math.round(Math.cos(a) * 12);
                int z = (int) Math.round(Math.sin(a) * 12);
                b.set(x, ry + (k % 2), z, k % 2 == 0 ? trim : "minecraft:amethyst_block");
            }
        }
        // ---------------------------------------------------------------- 1층 서고
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                double d = Math.hypot(x, z);
                if (d < 4.2 || d > 5.2) continue;
                if (z >= 3 && Math.abs(x) <= 1) continue;
                b.fill(x, F, z, x, F + 2, z, "minecraft:bookshelf");
            }
        }
        b.set(0, F, 0, "minecraft:enchanting_table");
        b.set(2, F, -1, "minecraft:brewing_stand");
        b.set(-2, F, -1, "minecraft:water_cauldron[level=3]");
        b.set(-2, F, -3, "minecraft:lectern[facing=south]");
        b.set(2, F, -3, "minecraft:amethyst_block");
        b.set(2, F + 1, -3, "minecraft:amethyst_cluster[facing=up]");
        // 사다리 (z −4 — 위로 갈수록 좁아지는 벽에도 붙게 뒤에 기둥) · 가운데 걸린 등 · 사슬에 건 자수정
        b.fill(0, F, -5, 0, H - 1, -5, towerWall(20));
        b.fill(0, F, -4, 0, H, -4, "minecraft:ladder[facing=south]");
        for (int y = F + 8; y < H; y += 10) b.set(0, y, 0, "minecraft:soul_lantern[hanging=true]");
        for (int[] q : new int[][] {{-2, 1}, {2, 1}, {0, -2}}) {
            b.fill(q[0], F + 6, q[1], q[0], F + 8, q[1], "minecraft:iron_chain[axis=y]");
            b.set(q[0], F + 5, q[1], "minecraft:amethyst_block");
            b.set(q[0], F + 4, q[1], "minecraft:amethyst_cluster[facing=down]");
        }
        if (npc != null) b.mark(npc, 0.5, F, 2.5, "south");
    }

    // ------------------------------------------------------------------ 시전 (장터) 지붕 시장 · 들머리 문

    public static final int HALL_W = 19;
    public static final int HALL_D = 12;

    /**
     * 시전 한가운데 지붕 시장 (폭 19 · 길이 12, 사방이 트임 — 설계 좌표 그대로 남쪽 보기): 돌 기둥 (긴 쪽 넷씩 · 짧은 쪽 가운데 문 둘레 둘씩) · 둥근 머리 ·
     * 검은 참나무 들보 · 구리 지붕 (용마루 x 방향 · 13) · 양 끝 박공 (나무 뼈대 · 흰 벽 · 둥근 창) · 용마루 가운데 종 달린 작은 탑 (구리 뾰족 지붕 · 피뢰침) ·
     * 처마 들보의 색 깃발 · 안의 가게 판 두 줄 (물건) · 들보에 걸린 등.
     */
    public static void marketHall(Blueprint b) {
        final int W = HALL_W;
        final int D = HALL_D;
        final int E = 6;
        final String roof = "minecraft:waxed_cut_copper_stairs";
        final String beam = "minecraft:stripped_dark_oak_log";
        final String pillar = "minecraft:stone_bricks";
        b.air(-1, 1, -1, W, 22, D);
        for (int x = 0; x < W; x++) {
            for (int z = 0; z < D; z++) {
                boolean edge = x == 0 || z == 0 || x == W - 1 || z == D - 1;
                b.set(x, 0, z, edge || (x + z) % 2 == 0 ? "minecraft:polished_andesite" : "minecraft:stone_bricks");
            }
        }
        // 기둥 · 들보 · 둥근 머리
        java.util.List<int[]> pil = new java.util.ArrayList<>();
        for (int x = 0; x < W; x += 6) {
            pil.add(new int[] {x, 0});
            pil.add(new int[] {x, D - 1});
        }
        for (int z : new int[] {4, 7}) {
            pil.add(new int[] {0, z});
            pil.add(new int[] {W - 1, z});
        }
        for (int[] q : pil) {
            b.set(q[0], 1, q[1], "minecraft:polished_andesite");
            b.fill(q[0], 2, q[1], q[0], E - 2, q[1], pillar);
            b.set(q[0], E - 1, q[1], "minecraft:chiseled_stone_bricks");
        }
        b.fill(0, E, 0, W - 1, E, 0, beam + "[axis=x]");
        b.fill(0, E, D - 1, W - 1, E, D - 1, beam + "[axis=x]");
        b.fill(0, E, 1, 0, E, D - 2, beam + "[axis=z]");
        b.fill(W - 1, E, 1, W - 1, E, D - 2, beam + "[axis=z]");
        for (int x = 0; x + 6 < W; x += 6) {
            archTop(b, x + 1, x + 5, 0, E - 1, "minecraft:stone_brick_stairs");
            archTop(b, x + 1, x + 5, D - 1, E - 1, "minecraft:stone_brick_stairs");
        }
        for (int x : new int[] {0, W - 1}) {
            archTopZ(b, x, 1, 3, E - 1, "minecraft:stone_brick_stairs");
            archTopZ(b, x, 8, 10, E - 1, "minecraft:stone_brick_stairs");
        }
        // 가로 들보 (6 · 12) · 걸린 등
        for (int x = 6; x < W - 1; x += 6) {
            b.fill(x, E, 1, x, E, D - 2, beam + "[axis=z]");
            b.set(x, E - 1, 3, "minecraft:lantern[hanging=true]");
            b.set(x, E - 1, D - 4, "minecraft:lantern[hanging=true]");
        }
        // 지붕 (구리 · 처마 E+1 에서 용마루 E+7 까지) · 안쪽 판
        for (int k = 0; k <= D / 2; k++) {
            int y = E + 1 + k;
            int zn = -1 + k;
            int zs = D - k;
            b.fill(-1, y, zn, W, y, zn, stair(roof, "south", false));
            b.fill(-1, y, zs, W, y, zs, stair(roof, "north", false));
            if (k > 0) {
                b.fill(-1, y - 1, zn, W, y - 1, zn, stair("minecraft:dark_oak_stairs", "north", true));
                b.fill(-1, y - 1, zs, W, y - 1, zs, stair("minecraft:dark_oak_stairs", "south", true));
            }
            // 박공 (양 끝 x 0 · W-1): 흰 벽 · 나무 뼈대
            if (k < D / 2) {
                for (int x : new int[] {0, W - 1}) {
                    for (int z = zn + 1; z <= zs - 1; z++) {
                        boolean timber = k == 0 || z == zn + 1 || z == zs - 1 || z == 2 || z == D - 3;
                        b.set(x, y, z, timber ? beam + "[axis=y]" : "minecraft:calcite");
                    }
                }
            }
        }
        b.fill(-1, E + 1 + D / 2 + 1, D / 2 - 1, W, E + 1 + D / 2 + 1, D / 2, "minecraft:waxed_cut_copper_slab[type=bottom]");
        // 박공 둥근 창 (가운데 z 5 · 6, y E+3 ~ E+4)
        for (int x : new int[] {0, W - 1}) {
            b.fill(x, E + 3, D / 2 - 1, x, E + 4, D / 2, "minecraft:orange_stained_glass");
            b.set(x, E + 2, D / 2 - 1, beam + "[axis=y]");
            b.set(x, E + 2, D / 2, beam + "[axis=y]");
        }
        // 용마루 가운데 작은 종탑 (x 8 ~ 10 · z 4 ~ 7): 받침 · 트인 종 칸 · 구리 뾰족 지붕 · 피뢰침
        int c0 = W / 2 - 1;
        int c1 = W / 2 + 1;
        int t = E + 5;
        b.fill(c0, t, 4, c1, t + 3, 7, "minecraft:dark_oak_planks");
        b.fill(c0, t + 3, 4, c1, t + 3, 7, beam + "[axis=x]");
        for (int[] q : new int[][] {{c0, 4}, {c1, 4}, {c0, 7}, {c1, 7}}) b.fill(q[0], t + 4, q[1], q[0], t + 6, q[1], beam + "[axis=y]");
        b.set(W / 2, t + 6, 5, "minecraft:dark_oak_planks");
        b.set(W / 2, t + 5, 5, "minecraft:bell[attachment=ceiling,facing=north]");
        b.fill(c0, t + 7, 4, c1, t + 7, 7, "minecraft:dark_oak_planks");
        b.fill(c0 - 1, t + 7, 3, c1 + 1, t + 7, 3, stair(roof, "south", false));
        b.fill(c0 - 1, t + 7, 8, c1 + 1, t + 7, 8, stair(roof, "north", false));
        b.fill(c0 - 1, t + 7, 4, c0 - 1, t + 7, 7, stair(roof, "east", false));
        b.fill(c1 + 1, t + 7, 4, c1 + 1, t + 7, 7, stair(roof, "west", false));
        b.fill(c0, t + 8, 4, c1, t + 8, 4, stair(roof, "south", false));
        b.fill(c0, t + 8, 7, c1, t + 8, 7, stair(roof, "north", false));
        b.fill(c0, t + 8, 5, c0, t + 8, 6, stair(roof, "east", false));
        b.fill(c1, t + 8, 5, c1, t + 8, 6, stair(roof, "west", false));
        b.fill(W / 2, t + 8, 5, W / 2, t + 8, 6, "minecraft:waxed_cut_copper");
        b.set(W / 2, t + 9, 5, "minecraft:waxed_cut_copper_slab[type=bottom]");
        b.set(W / 2, t + 9, 6, "minecraft:waxed_cut_copper_slab[type=bottom]");
        b.set(W / 2, t + 10, 5, "minecraft:waxed_lightning_rod[facing=up]");
        // 처마 들보의 색 깃발 (빨강 · 노랑 · 파랑 · 초록)
        String[] flags = {"red", "yellow", "blue", "green"};
        int fi = 0;
        for (int x = 2; x < W - 1; x += 2) {
            if (x % 6 == 0) continue;
            b.set(x, E, -1, "minecraft:" + flags[fi % 4] + "_wall_banner[facing=north]");
            b.set(x, E, D, "minecraft:" + flags[(fi + 2) % 4] + "_wall_banner[facing=south]");
            fi++;
        }
        for (int z : new int[] {2, D - 3}) {
            b.set(-1, E, z, "minecraft:" + flags[(z + 1) % 4] + "_wall_banner[facing=west]");
            b.set(W, E, z, "minecraft:" + flags[z % 4] + "_wall_banner[facing=east]");
        }
        // 안: 가게 판 두 줄 (z 3 · D-4 — 가로 들보 아래는 지나는 길) · 물건
        String[] goods = {"minecraft:melon", "minecraft:pumpkin", "minecraft:hay_block[axis=y]", "minecraft:barrel[facing=up]", "minecraft:decorated_pot[facing=south]",
                "minecraft:cake[bites=0]", "minecraft:potted_red_tulip", "minecraft:beehive[facing=south,honey_level=5]", "minecraft:potted_azure_bluet", "minecraft:dried_kelp_block"};
        int gi = 0;
        for (int z : new int[] {3, D - 4}) {
            for (int x = 2; x <= W - 3; x++) {
                if (x % 6 == 0) continue;
                b.set(x, 1, z, "minecraft:spruce_slab[type=top]");
                if (x % 2 == 0) b.set(x, 2, z, goods[gi++ % goods.length]);
            }
            b.set(1, 1, z, "minecraft:barrel[facing=up]");
            b.set(W - 2, 1, z, "minecraft:barrel[facing=up]");
        }
        // 용마루 밑 걸린 등 셋
        for (int x : new int[] {3, W / 2, W - 4}) {
            for (int y = E + 2; y <= E + 6; y++) b.set(x, y, D / 2 - 1, "minecraft:iron_chain[axis=y]");
            b.set(x, E + 1, D / 2 - 1, "minecraft:lantern[hanging=true]");
        }
    }

    /**
     * 시전 들머리 문 (설계 x 0 ~ 2 · z -4 ~ 4, 길은 -x 쪽 — 남쪽 보기 그대로): 돌 기둥 둘 · 검은 들보 · 구리 맞배 지붕 · 걸린 등 둘 ·
     * 길 쪽과 안쪽에 큰 붉은 깃발
     */
    public static void marketGate(Blueprint b) {
        final String beam = "minecraft:stripped_dark_oak_log";
        final String roof = "minecraft:waxed_cut_copper_stairs";
        for (int z : new int[] {-4, 4}) {
            b.set(1, 1, z, "minecraft:polished_andesite");
            b.fill(1, 2, z, 1, 5, z, "minecraft:stone_bricks");
            b.set(1, 6, z, "minecraft:chiseled_stone_bricks");
            b.set(0, 1, z, "minecraft:stone_brick_stairs[facing=east,half=bottom]");
            b.set(2, 1, z, "minecraft:stone_brick_stairs[facing=west,half=bottom]");
        }
        b.fill(1, 7, -5, 1, 7, 5, beam + "[axis=z]");
        b.fill(0, 8, -6, 0, 8, 6, stair(roof, "east", false));
        b.fill(2, 8, -6, 2, 8, 6, stair(roof, "west", false));
        b.fill(1, 8, -6, 1, 8, 6, "minecraft:waxed_cut_copper");
        b.fill(1, 9, -6, 1, 9, 6, "minecraft:waxed_cut_copper_slab[type=bottom]");
        b.set(1, 6, -2, "minecraft:lantern[hanging=true]");
        b.set(1, 6, 2, "minecraft:lantern[hanging=true]");
        b.set(0, 7, 0, "minecraft:red_wall_banner[facing=west]");
        b.set(2, 7, 0, "minecraft:red_wall_banner[facing=east]");
    }

    // ------------------------------------------------------------------ 모험가 길드 회관

    /** 길드 회관 크기: 폭 (설계 x) · 길이 (설계 z — 앞 마당 포함) */
    public static final int GUILD_W = 19;
    public static final int GUILD_D = 36;
    /** 안 자리: 접수대 뒤 길드장 (높새 — FieldStory) · 직업 교관 */
    public static final double[] GUILD_MASTER = {9.5, 1, 5.5};
    public static final double[] GUILD_JOB = {5.5, 1, 5.5};

    /**
     * 모험가 길드 회관 (폭 19 · 길이 36, 앞 (설계 +z) 이 길): 큰 홀 (z 0 ~ 30) — 아래층 돌 (높이 7 — 둥근 머리 긴 창 · 기둥) · 위 두 층 나무 뼈대 회벽
     * (1칸 내밈) · 짙은 청록 기와 (용마루 28 · 옆 창 넷) · 가운데 종탑 (홀 앞으로 4칸 — 아래는 문간, 길드 문장 (금 테 · 파란 바탕 · 엇갈린 두 칼) · 시계 ·
     * 종 · 피라미드 지붕 · 파란 깃발, 꼭대기 48쯤) · 앞 마당 (계단 · 화로 둘 · 지붕 달린 의뢰 게시판 · 짐) · 벽난로 굴뚝.
     * 안: 파란 깔개 · 접수대 (길드장 · 직업 교관) · 의뢰 게시판 · 탁자 넷 · 벽난로 · 샹들리에 · 2층 침상 · 3층 서고.
     */
    public static void guildHall(Blueprint b) {
        final int W = GUILD_W;
        final int F = 30; // 홀 앞 벽 z
        final int D = GUILD_D;
        final int c = 9;
        final String roofS = "minecraft:dark_prismarine_stairs";
        final String roof = "minecraft:dark_prismarine";
        b.air(-3, 1, -2, W + 2, 40, D + 1);
        // 바탕 · 바닥
        b.fill(-1, -3, 0, W, -1, D - 1, "minecraft:cobblestone");
        b.fill(0, 0, 0, W - 1, 0, F, TRIM);
        b.fill(1, 0, 1, W - 2, 0, F - 1, "minecraft:dark_oak_planks");
        // ---------------------------------------------------------------- 아래층 돌 (1 ~ 7)
        b.walls(0, 1, 0, W - 1, 2, F, STONE_LOW);
        b.walls(0, 3, 0, W - 1, 7, F, STONE);
        for (int z = 0; z <= F; z += 4) {
            b.fill(0, 1, z, 0, 7, z, TRIM);
            b.fill(W - 1, 1, z, W - 1, 7, z, TRIM);
        }
        b.fill(0, 1, F, 0, 7, F, TRIM);
        b.fill(W - 1, 1, F, W - 1, 7, F, TRIM);
        for (int x = 0; x < W; x += 6) b.fill(x, 1, 0, x, 7, 0, TRIM);
        // 긴 창 (둥근 머리): 옆 벽 z 2 ~ 26 · 뒤 벽
        for (int z = 2; z <= 26; z += 4) {
            for (int x : new int[] {0, W - 1}) {
                b.fill(x, 2, z, x, 5, z + 1, "minecraft:glass_pane");
                archTopZ(b, x, z, z + 1, 6, "minecraft:stone_brick_stairs");
                b.set(x, 1, z, "minecraft:polished_andesite_slab[type=top]");
                b.set(x, 1, z + 1, "minecraft:polished_andesite_slab[type=top]");
            }
        }
        for (int x = 3; x <= 15; x += 6) b.fill(x, 2, 0, x + 1, 5, 0, "minecraft:glass_pane");
        // 처마 띠 (8): 바깥으로 계단
        b.fill(-1, 8, -1, W, 8, -1, stair("minecraft:polished_andesite_stairs", "south", true));
        b.fill(-1, 8, F + 1, W, 8, F + 1, stair("minecraft:polished_andesite_stairs", "north", true));
        b.fill(-1, 8, 0, -1, 8, F, stair("minecraft:polished_andesite_stairs", "east", true));
        b.fill(W, 8, 0, W, 8, F, stair("minecraft:polished_andesite_stairs", "west", true));
        // ---------------------------------------------------------------- 위 두 층 (9 ~ 16 — 옆으로 1칸 내밈)
        int xl = -1;
        int xr = W;
        b.fill(xl, 8, 0, xr, 8, F, "minecraft:spruce_planks");
        b.fill(xl, 12, 0, xr, 12, F, "minecraft:spruce_planks");
        for (int y0 : new int[] {9, 13}) {
            b.walls(xl, y0, 0, xr, y0 + 3, F, PLASTER);
            // 뼈대: 3칸마다 기둥 · 위아래 들보
            for (int z = 0; z <= F; z += 3) {
                b.fill(xl, y0, z, xl, y0 + 3, z, FRAME + "[axis=y]");
                b.fill(xr, y0, z, xr, y0 + 3, z, FRAME + "[axis=y]");
            }
            b.fill(xl, y0, F, xl, y0 + 3, F, FRAME + "[axis=y]");
            b.fill(xr, y0, F, xr, y0 + 3, F, FRAME + "[axis=y]");
            for (int x = xl; x <= xr; x += 4) {
                b.fill(x, y0, 0, x, y0 + 3, 0, FRAME + "[axis=y]");
                b.fill(x, y0, F, x, y0 + 3, F, FRAME + "[axis=y]");
            }
            b.fill(xl, y0 + 3, 0, xr, y0 + 3, 0, "minecraft:stripped_dark_oak_log[axis=x]");
            b.fill(xl, y0 + 3, F, xr, y0 + 3, F, "minecraft:stripped_dark_oak_log[axis=x]");
            b.fill(xl, y0 + 3, 1, xl, y0 + 3, F - 1, "minecraft:stripped_dark_oak_log[axis=z]");
            b.fill(xr, y0 + 3, 1, xr, y0 + 3, F - 1, "minecraft:stripped_dark_oak_log[axis=z]");
            // 창: 기둥 사이 가운데 (2칸) · 창턱
            for (int z = 1; z + 1 < F; z += 3) {
                b.fill(xl, y0 + 1, z, xl, y0 + 2, z + 1, "minecraft:glass_pane");
                b.fill(xr, y0 + 1, z, xr, y0 + 2, z + 1, "minecraft:glass_pane");
                b.fill(xl - 1, y0, z, xl - 1, y0, z + 1, "minecraft:spruce_trapdoor[facing=west,half=top,open=false]");
                b.fill(xr + 1, y0, z, xr + 1, y0, z + 1, "minecraft:spruce_trapdoor[facing=east,half=top,open=false]");
            }
            for (int x = xl + 1; x < xr; x += 4) {
                b.fill(x + 1, y0 + 1, 0, x + 2, y0 + 2, 0, "minecraft:glass_pane");
            }
        }
        // ---------------------------------------------------------------- 지붕 (17 ~ 28 — 용마루 x = c, 박공은 앞 · 뒤)
        int ry = 17;
        for (int k = 0; ; k++) {
            int lx = xl - 1 + k;
            int rx = xr + 1 - k;
            int y = ry + k;
            if (lx >= rx) {
                b.fill(c, y - 1, -1, c, y - 1, F + 1, roof);
                b.fill(c, y, -1, c, y, F + 1, "minecraft:dark_prismarine_slab[type=bottom]");
                break;
            }
            if (lx == rx - 1 || lx + 1 == rx) {
                b.fill(lx, y, -1, rx, y, F + 1, roof);
                break;
            }
            b.fill(lx, y, -1, lx, y, F + 1, stair(roofS, "east", false));
            b.fill(rx, y, -1, rx, y, F + 1, stair(roofS, "west", false));
            if (k > 0) {
                b.fill(lx, y - 1, -1, lx, y - 1, F + 1, stair(roofS, "west", true));
                b.fill(rx, y - 1, -1, rx, y - 1, F + 1, stair(roofS, "east", true));
            }
            // 박공 벽 (앞 · 뒤)
            if (lx + 1 <= rx - 1) {
                b.fill(lx + 1, y, 0, rx - 1, y, 0, PLASTER);
                b.fill(lx + 1, y, F, rx - 1, y, F, PLASTER);
            }
        }
        // 박공 뼈대 (가운데 기둥 · 가로 들보)
        b.fill(c, 17, F, c, 26, F, FRAME + "[axis=y]");
        b.fill(c, 17, 0, c, 26, 0, FRAME + "[axis=y]");
        b.fill(1, 17, F, W - 2, 17, F, "minecraft:stripped_dark_oak_log[axis=x]");
        b.fill(1, 17, 0, W - 2, 17, 0, "minecraft:stripped_dark_oak_log[axis=x]");
        // 옆 지붕창 (좌 · 우 둘씩): 지붕에서 튀어나온 작은 박공
        for (int z0 : new int[] {8, 19}) {
            for (int side = 0; side < 2; side++) {
                int x0 = side == 0 ? 0 : W - 1;
                int out = side == 0 ? -1 : 1;
                b.fill(x0, 18, z0, x0, 20, z0 + 2, PLASTER);
                b.fill(x0, 18, z0 + 1, x0, 19, z0 + 1, "minecraft:glass_pane");
                b.fill(x0 + out, 18, z0, x0 + out, 18, z0 + 2, "minecraft:spruce_trapdoor[facing=" + (side == 0 ? "west" : "east") + ",half=top,open=false]");
                b.set(x0, 21, z0, stair(roofS, "south", false));
                b.set(x0, 21, z0 + 2, stair(roofS, "north", false));
                b.set(x0, 21, z0 + 1, roof);
                b.set(x0, 22, z0 + 1, "minecraft:dark_prismarine_slab[type=bottom]");
            }
        }
        // ---------------------------------------------------------------- 가운데 종탑 (x 6 ~ 12 · z 28 ~ 34 — 홀 앞으로 4칸 나옴): 아래는 문간 (아치 통로)
        final int t0 = 6;
        final int t1 = 12;
        final int u0 = 27;
        final int u1 = 34;
        b.fill(t0, 0, u0, t1, 0, u1, TRIM);
        b.fill(t0, 1, u0, t1, 33, u1, STONE);
        b.fill(t0 + 1, 1, u0 + 1, t1 - 1, 33, u1 - 1, "minecraft:air");
        for (int[] k : new int[][] {{t0, u0}, {t1, u0}, {t0, u1}, {t1, u1}}) b.fill(k[0], 1, k[1], k[0], 33, k[1], TRIM);
        // 층 띠 (9 · 17 · 27)
        for (int y : new int[] {9, 17, 27}) {
            b.fill(t0 - 1, y, u0, t0 - 1, y, u1, stair("minecraft:polished_andesite_stairs", "east", true));
            b.fill(t1 + 1, y, u0, t1 + 1, y, u1, stair("minecraft:polished_andesite_stairs", "west", true));
            b.fill(t0, y, u1 + 1, t1, y, u1 + 1, stair("minecraft:polished_andesite_stairs", "north", true));
        }
        // 문간: 앞 · 뒤 아치 (x 8 ~ 10, 높이 6) — 홀 앞 벽도 뚫음
        for (int z : new int[] {u1, u0, F}) {
            b.fill(c - 1, 1, z, c + 1, 5, z, "minecraft:air");
            archTop(b, c - 1, c + 1, z, 5, "minecraft:stone_brick_stairs");
            b.set(c, 5, z, "minecraft:air");
        }
        b.fill(c - 2, 6, u1, c + 2, 6, u1, "minecraft:chiseled_stone_bricks");
        b.set(c, 6, u1, GOLD);
        b.fill(t0 + 1, 0, u0 + 1, t1 - 1, 0, u1 - 1, "minecraft:polished_andesite");
        b.fill(c - 1, 0, u0 + 1, c + 1, 0, u1 - 1, "minecraft:dark_oak_planks");
        hanging(b, c, 6, u0 + 3, 1);
        // 문장 (탑 앞면 y 10 ~ 16, 가운데 (c, 13) · 반지름 3.6): 금 테 · 파란 바탕 · 엇갈린 두 칼 (석영 날 · 금 손잡이)
        for (int x = c - 4; x <= c + 4; x++) {
            for (int y = 9; y <= 17; y++) {
                double d = Math.hypot(x - c, y - 13);
                if (d > 3.7) continue;
                int uu = x - c;
                double vv = y - 13;
                String sb = d > 2.9 ? GOLD : "minecraft:blue_concrete";
                if (d <= 2.9 && Math.abs(Math.abs(uu) - Math.abs(vv)) < 0.6) sb = vv < -1 ? GOLD : "minecraft:quartz_block";
                b.set(x, y, u1 + 1, sb);
            }
        }
        // 좁은 창 · 시계 (y 19 ~ 25 — 지붕 위로 보임) · 종 칸 (28 ~ 31, 네 면 열림) · 처마 (32 ~ 33)
        b.fill(c, 15, u1, c, 16, u1, "minecraft:glass_pane");
        for (int x = t0; x <= t1; x++) {
            for (int y = 18; y <= 26; y++) {
                double d = Math.hypot(x - c, y - 22);
                if (d > 3.2) continue;
                b.set(x, y, u1 + 1, d > 2.4 ? GOLD : "minecraft:white_concrete");
            }
        }
        b.fill(c, 22, u1 + 1, c, 24, u1 + 1, "minecraft:black_concrete");
        b.fill(c + 1, 22, u1 + 1, c + 2, 22, u1 + 1, "minecraft:black_concrete");
        for (int z : new int[] {u0, u1}) b.fill(c - 1, 28, z, c + 1, 31, z, "minecraft:air");
        for (int x : new int[] {t0, t1}) b.fill(x, 28, u0 + 2, x, 31, u1 - 2, "minecraft:air");
        for (int z : new int[] {u0, u1}) archTop(b, c - 1, c + 1, z, 31, "minecraft:stone_brick_stairs");
        b.fill(t0 + 1, 27, u0 + 1, t1 - 1, 27, u1 - 1, "minecraft:spruce_planks");
        b.set(c, 31, (u0 + u1) / 2, "minecraft:bell[attachment=ceiling,facing=south]");
        b.fill(t0 - 1, 32, u0 - 1, t1 + 1, 32, u1 + 1, "minecraft:polished_andesite_slab[type=bottom]");
        b.fill(t0, 32, u0, t1, 33, u1, TRIM);
        b.fill(t0 + 1, 32, u0 + 1, t1 - 1, 33, u1 - 1, "minecraft:air");
        // 탑 지붕 (피라미드 34 ~ 38 · 작은 뾰족 지붕 · 금 꼭지 · 깃대 · 파란 깃발 — 꼭대기 48쯤)
        int tzc = (u0 + u1) / 2;
        for (int k = 0; ; k++) {
            int a0 = t0 - 1 + k;
            int a1 = t1 + 1 - k;
            int b0 = u0 - 1 + k;
            int b1 = u1 + 1 - k;
            int y = 34 + k;
            if (a0 >= a1 || b0 >= b1) {
                b.fill(c, y, tzc, c, y + 2, tzc, roof);
                b.set(c, y + 3, tzc, GOLD);
                b.fill(c, y + 4, tzc, c, y + 8, tzc, "minecraft:spruce_fence");
                b.set(c + 1, y + 7, tzc, "minecraft:blue_wall_banner[facing=east]");
                b.set(c - 1, y + 7, tzc, "minecraft:blue_wall_banner[facing=west]");
                b.set(c, y + 9, tzc, "minecraft:lightning_rod[facing=up]");
                break;
            }
            b.fill(a0, y, b0, a1, y, b0, stair(roofS, "south", false));
            b.fill(a0, y, b1, a1, y, b1, stair(roofS, "north", false));
            b.fill(a0, y, b0 + 1, a0, y, b1 - 1, stair(roofS, "east", false));
            b.fill(a1, y, b0 + 1, a1, y, b1 - 1, stair(roofS, "west", false));
            if (a0 + 1 <= a1 - 1 && b0 + 1 <= b1 - 1) b.fill(a0 + 1, y, b0 + 1, a1 - 1, y, b1 - 1, roof);
        }
        // 탑 옆 깃발 (앞면 좌우 · 8층 높이)
        b.set(t0, 6, u1 + 1, "minecraft:blue_wall_banner[facing=south]");
        b.set(t1, 6, u1 + 1, "minecraft:blue_wall_banner[facing=south]");
        // ---------------------------------------------------------------- 앞 마당 (탑 양옆 · 계단 · 화로 · 의뢰 게시판)
        b.fill(0, 0, F + 1, W - 1, 0, D - 2, "minecraft:polished_andesite|minecraft:andesite|minecraft:polished_andesite");
        b.fill(0, 0, D - 1, W - 1, 0, D - 1, stair("minecraft:stone_brick_stairs", "north", false));
        brazier(b, t0 - 2, 0, u1);
        brazier(b, t1 + 2, 0, u1);
        b.set(t0 - 2, -1, u1, "minecraft:cobblestone");
        b.set(t1 + 2, -1, u1, "minecraft:cobblestone");
        // 의뢰 게시판 (왼쪽 — 지붕 달린 판, 앞을 봄)
        b.fill(1, 1, F + 3, 4, 1, F + 3, "minecraft:dark_oak_fence");
        b.fill(1, 2, F + 3, 4, 4, F + 3, "minecraft:dark_oak_planks");
        for (int[] n : new int[][] {{1, 2}, {2, 3}, {3, 2}, {4, 4}, {2, 4}, {1, 4}, {4, 2}}) {
            b.set(n[0], n[1], F + 4, "minecraft:birch_trapdoor[facing=south,half=bottom,open=true]");
        }
        b.fill(0, 5, F + 3, 5, 5, F + 3, "minecraft:dark_oak_slab[type=bottom]");
        b.set(0, 1, F + 3, "minecraft:dark_oak_fence");
        b.set(5, 1, F + 3, "minecraft:dark_oak_fence");
        b.fill(0, 2, F + 3, 0, 4, F + 3, "minecraft:dark_oak_fence");
        b.fill(5, 2, F + 3, 5, 4, F + 3, "minecraft:dark_oak_fence");
        // 오른쪽: 짐 · 통 · 등
        b.set(15, 1, F + 2, "minecraft:barrel[facing=up]");
        b.set(16, 1, F + 2, "minecraft:barrel[facing=up]");
        b.set(15, 2, F + 2, "minecraft:barrel[facing=up]");
        b.set(17, 1, F + 3, "minecraft:hay_block[axis=x]");
        b.set(W - 1, 1, F + 4, "minecraft:lantern[hanging=false]");
        b.set(0, 1, F + 5, "minecraft:lantern[hanging=false]");
        // ---------------------------------------------------------------- 굴뚝 (오른쪽 벽 z 16)
        b.fill(W, 1, 15, W, 30, 17, "minecraft:bricks");
        b.fill(W, 29, 15, W, 30, 17, "minecraft:mud_bricks");
        b.set(W, 31, 16, "minecraft:campfire[lit=true,signal_fire=true]");
        // ---------------------------------------------------------------- 안: 큰 홀
        b.fill(c - 1, 1, 9, c + 1, 1, F - 1, "minecraft:blue_carpet");
        // 접수대 (z 7): 돌 받침 · 짙은 판 · 가운데 틈 · 장부 (독서대) · 등
        b.fill(3, 1, 7, 15, 1, 7, TRIM);
        b.fill(3, 2, 7, 15, 2, 7, "minecraft:dark_oak_slab[type=bottom]");
        b.fill(2, 1, 7, 2, 2, 7, "minecraft:air");
        b.set(c + 2, 2, 7, "minecraft:lectern[facing=south]");
        b.set(4, 3, 7, "minecraft:lantern[hanging=false]");
        b.set(14, 3, 7, "minecraft:lantern[hanging=false]");
        // 접수대 뒤 (z 1 ~ 6): 서류 선반 · 상자 · 깃발
        b.fill(1, 1, 1, W - 2, 3, 1, "minecraft:bookshelf");
        for (int x = 3; x <= 15; x += 4) b.set(x, 1, 2, "minecraft:barrel[facing=up]");
        b.set(c, 5, 1, "minecraft:blue_wall_banner[facing=south]");
        b.set(c - 3, 5, 1, "minecraft:white_wall_banner[facing=south]");
        b.set(c + 3, 5, 1, "minecraft:white_wall_banner[facing=south]");
        // 의뢰 게시판 (왼쪽 벽 z 11 ~ 19)
        b.fill(1, 2, 11, 1, 5, 19, "minecraft:dark_oak_planks");
        int[][] notes = {{2, 11}, {3, 12}, {4, 13}, {2, 14}, {3, 15}, {5, 16}, {2, 17}, {4, 18}, {3, 19}, {5, 12}, {5, 19}, {4, 15}};
        for (int[] n : notes) b.set(2, n[0], n[1], "minecraft:birch_trapdoor[facing=east,half=bottom,open=true]");
        b.set(2, 6, 15, "minecraft:lantern[hanging=true]");
        // 탁자 넷 · 의자
        for (int[] t : new int[][] {{5, 12}, {5, 21}, {15, 12}, {15, 21}}) {
            b.set(t[0], 1, t[1], "minecraft:dark_oak_fence");
            b.set(t[0], 2, t[1], "minecraft:dark_oak_pressure_plate");
            b.set(t[0] - 1, 1, t[1], stair("minecraft:spruce_stairs", "west", false));
            b.set(t[0] + 1, 1, t[1], stair("minecraft:spruce_stairs", "east", false));
            b.set(t[0], 1, t[1] - 1, stair("minecraft:spruce_stairs", "north", false));
            b.set(t[0], 1, t[1] + 1, stair("minecraft:spruce_stairs", "south", false));
        }
        // 벽난로 (오른쪽 벽 z 15 ~ 17)
        b.fill(W - 2, 1, 14, W - 2, 5, 18, "minecraft:bricks");
        b.fill(W - 2, 1, 15, W - 2, 2, 17, "minecraft:air");
        b.set(W - 2, 1, 16, "minecraft:campfire[lit=true,signal_fire=false]");
        b.fill(W - 3, 3, 14, W - 3, 3, 18, "minecraft:spruce_slab[type=top]");
        b.set(W - 3, 4, 16, "minecraft:decorated_pot[facing=west]");
        // 샹들리에 (사슬 · 등 · 둘레 등)
        for (int z : new int[] {13, 22}) {
            hanging(b, c + 1, 7, z, 1);
            b.set(c, 5, z, "minecraft:lantern[hanging=true]");
            b.set(c + 2, 5, z, "minecraft:lantern[hanging=true]");
            b.fill(c, 6, z, c + 2, 6, z, "minecraft:iron_chain[axis=x]");
        }
        // 사다리 (뒤 왼쪽) · 2층 침상 · 3층 서고
        b.fill(1, 1, 3, 1, 15, 3, "minecraft:ladder[facing=east]");
        b.set(1, 8, 3, "minecraft:ladder[facing=east]");
        b.set(1, 12, 3, "minecraft:ladder[facing=east]");
        for (int z = 7; z <= 25; z += 6) {
            b.set(W - 2, 9, z, "minecraft:blue_bed[facing=east,part=head]");
            b.set(W - 3, 9, z, "minecraft:blue_bed[facing=east,part=foot]");
            b.set(1, 9, z + 2, "minecraft:blue_bed[facing=west,part=head]");
            b.set(2, 9, z + 2, "minecraft:blue_bed[facing=west,part=foot]");
        }
        for (int x = 3; x <= 15; x += 3) b.fill(x, 13, 3, x, 15, 3, "minecraft:bookshelf");
        hanging(b, c, 11, 15, 1);
        hanging(b, c, 15, 15, 1);
        b.mark("job", GUILD_JOB[0], GUILD_JOB[1], GUILD_JOB[2], "south");
    }
}
