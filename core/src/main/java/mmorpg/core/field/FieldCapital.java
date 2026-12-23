package mmorpg.core.field;

import java.util.ArrayList;
import java.util.List;

/**
 * 2026-12-23 한마당 — 시작 섬 전체가 마을, 세계수가 한가운데 (사용자 "시작의 마을 같은 경우에는 그냥 섬 모든 크기를 마을로 덮고 싶음 그리고 세계수를 중심으로 꾸며진
 * 마을이였으면 좋겠음" · 시안 1 ~ 8판 → 8판 "이대로 짓기": 섬 반지름 357 → 186 · 성벽 안을 빼곡하게 · 정갈하지 않게 · "마탑으로 가는 길하고 도보가 성벽 안에는 잘
 * 깔려있어야 함"). 좌표는 섬 가운데 (= 세계수) 기준, 북쪽 = −z, 각도는 북쪽에서 시계 방향 (도).
 * <ul>
 * <li>세계수 광장 (반지름 46): 뿌리 · 둥근 왕좌 (줄기를 두른 두 단 돌 의자 — 다섯 나라 쪽 돌길 자리만 트임) · 뿌리 뜰 (순례길 · 룬 선돌 · 꽃) · 다섯 갈래 돌길
 * (불 남 · 얼음 북서 · 물 서 · 번개 동 · 바위 남동 — 길 가운데 나라 빛 줄) · 우르드의 샘 (못 · 노른 셋 · 백조) · 미미르의 샘 · 돌 바닥 고리 (꽃밭 · 노점 · 등 · 이동 지점)</li>
 * <li>돌길: 안 고리길 50 (큰길) · 고리길 66 · 98 · 성벽 길 108, 큰길 넷 (북 = 왕성 정문 · 동 · 남 · 서는 성문을 지나 바닷가까지), 사잇길 넷 (대각 — 마탑 가는 길),
 * 길가 보도 · 등. 큰 건물은 실제 크기라 고리길 98 · 성벽 길은 큰 건물 앞에서 끊김</li>
 * <li>큰 건물: 왕성 (북 — 성벽에 걸친 성채, 정문이 세계수를 봄) · 다섯 신의 전당 (북동 — 신전 마당 · 여신상) · 북쪽 손님채 · 엘린 (동쪽 큰길 북) · 모험가 길드 (동쪽
 * 큰길 남) · 룬 공방 (남동 사잇길 끝) · 시전 (남쪽 큰길 동) · 무기소 · 하랄 (남쪽 큰길 서) · 여관 (남서 사잇길 끝) · 훈련장 · 무기 스승 넷 (서쪽 큰길) · 마탑 (북서)</li>
 * <li>집: 길마다 길가에 붙여 (너비 · 깊이 · 층이 제각각) · 남은 안마당은 작은 집, 우물 마당 셋</li>
 * <li>안쪽 성벽 (112 — 문 셋 · 문 탑 여섯 · 탑 열둘) — 큰 건물 설계 뒤에 그려 (건물의 빈칸 상자가 성벽을 파지 않게)</li>
 * <li>바깥 마을: 바깥 고리길 (146 — 해안이 가까우면 안으로 굽음) · 큰길 · 사잇길 · 광장 넷 (우물), 구역 — 솔바람 언덕 (북 · 큰 집) · 서리풀 (북서 · 약초밭) · 해돋이 (북동 ·
 * 등대) · 장인 거리 (남동 · 대장간) · 물레방아 (남서 · 냇물 · 풍차), 연못 · 밭 · 나무. 바닷가 18칸은 자연 비탈 (FieldTerrain) — 길은 땅을 따라 내려감</li>
 * </ul>
 */
public final class FieldCapital {
    private FieldCapital() {}

    static final int PLAZA = 46;
    static final int RING0 = 50;
    static final int RING1 = 66;
    static final int RING2 = 98;
    static final int LANE = 108;
    public static final int WALL = 112;
    static final int OUTER_RING = 146;
    static final double RING0_HALF = 3.5;
    static final double RING_HALF = 2.0;
    static final double LANE_HALF = 1.5;
    static final double AVE_HALF = 4.0;
    static final double DIAG_HALF = 2.5;
    static final double OUTER_HALF = 3.0;
    static final double OUT_LANE_HALF = 2.0;
    static final double WALL_HALF = 1.6;
    static final double TOWER_R = 4.6;
    /** 왕성 가운데 (z — 북쪽 성벽에 걸침) */
    static final int CASTLE_Z = -100;
    /** 집 · 큰 건물을 놓는 자리표 반지름 (섬 동쪽 끝 222 까지) */
    static final int GRID_R = 232;
    static final int[] AVENUES = {0, 90, 180, 270};
    static final int[] DIAGONALS = {45, 135, 225, 315};
    /** 세계수 광장의 다섯 나라 돌길 (각 · 빛 블록): 번개 동 · 바위 남동 · 불 남 · 물 서 · 얼음 북서 */
    static final Object[][] NATIONS = {{90, "minecraft:yellow_glazed_terracotta"}, {135, "minecraft:mud_bricks"}, {180, "minecraft:red_nether_bricks"},
        {270, "minecraft:prismarine_bricks"}, {315, "minecraft:packed_ice"}};
    /** 광장 고리의 꽃밭 · 노점 자리 (각 — 남쪽 둘은 시민 회의 자리로 비움) · 이동 지점 · 우르드 · 미미르 */
    static final double URD_A = 232;
    static final double MIMIR_A = 48;
    static final double WAY_A = 146.25;

    // ------------------------------------------------------------------ 각 · 거리

    /** 각 (북 = 0 · 동 = 90, 도) */
    static double angle(double dx, double dz) {
        double a = Math.toDegrees(Math.atan2(dx, -dz));
        return a < 0 ? a + 360 : a;
    }

    /** 반지름 r · 각 a 의 (dx, dz) */
    static double[] polar(double r, double a) {
        double t = Math.toRadians(a);
        return new double[] {r * Math.sin(t), -r * Math.cos(t)};
    }

    /** 각 a 로 뻗는 반직선까지의 거리 (뒤쪽은 아주 멀게) */
    static double rayDist(double dx, double dz, double a) {
        double t = Math.toRadians(a);
        double ux = Math.sin(t);
        double uz = -Math.cos(t);
        if (dx * ux + dz * uz < 0) return 1e9;
        return Math.abs(dx * uz - dz * ux);
    }

    /** 두 각의 차 (0 ~ 180) */
    static double angDiff(double a, double b) {
        double d = Math.abs(((a - b) % 360 + 540) % 360 - 180);
        return d;
    }

    /** 각 a 에 가장 가까운 동서남북 */
    static String cardinal(double a) {
        double m = ((a % 360) + 360) % 360;
        if (m >= 315 || m < 45) return "north";
        if (m < 135) return "east";
        if (m < 225) return "south";
        return "west";
    }

    /** 점 (px, pz) 와 선분 (ax, az) ~ (bx, bz) 의 거리 */
    static double segDist(double px, double pz, double ax, double az, double bx, double bz) {
        double vx = bx - ax;
        double vz = bz - az;
        double l2 = vx * vx + vz * vz;
        double t = l2 < 1e-9 ? 0 : Math.max(0, Math.min(1, ((px - ax) * vx + (pz - az) * vz) / l2));
        return Math.hypot(px - ax - vx * t, pz - az - vz * t);
    }

    // ------------------------------------------------------------------ 마을 지도

    /** 가운데 · 높이 · 큰 건물 자리 · 이음 길 · 마당 · 해안 */
    static final class Layout {
        final int cx;
        final int cz;
        final int g;
        /** 길을 깔지 않는 큰 건물 자리 (세계 x1 z1 x2 z2) */
        final List<int[]> land = new ArrayList<>();
        /** 이음 길 (x1 z1 x2 z2 반폭) */
        final List<double[]> spurs = new ArrayList<>();
        /** 돌 바닥 마당 (네모 x1 z1 x2 z2) */
        final List<int[]> squares = new ArrayList<>();
        /** 둥근 마당 (x z 반지름) */
        final List<double[]> rounds = new ArrayList<>();
        /** 각 (1도) 마다 해안까지 거리 · 바깥 고리길 반지름 */
        final double[] coast = new double[360];
        final double[] outer = new double[360];
        /** 왕성 몸 (성벽을 그리지 않음 · 세계 x1 z1 x2 z2) */
        int[] castle = {0, 0, -1, -1};

        Layout(int cx, int cz, int g) {
            this.cx = cx;
            this.cz = cz;
            this.g = g;
            java.util.Arrays.fill(coast, 999);
            java.util.Arrays.fill(outer, OUTER_RING);
        }

        /** 해안 (각마다) 을 재고 바깥 고리길 반지름을 정함 (해안에서 18칸 안쪽 · ±12° 고르게) */
        void measure(FieldTerrain t) {
            FieldTerrain.Column c = new FieldTerrain.Column();
            for (int a = 0; a < 360; a++) {
                double[] u = polar(1, a);
                for (int r = 100; r < 320; r++) {
                    t.sample(cx + (int) Math.round(u[0] * r), cz + (int) Math.round(u[1] * r), c);
                    if (!c.land()) {
                        coast[a] = r;
                        break;
                    }
                }
            }
            for (int a = 0; a < 360; a++) {
                double s = 0;
                for (int k = -12; k <= 12; k++) s += coast[(a + k + 360) % 360];
                outer[a] = Math.max(WALL + 16, Math.min(OUTER_RING, s / 25 - 20));
            }
        }

        double coastAt(double a) {
            return coast[(int) Math.floor(((a % 360) + 360) % 360)];
        }

        double outerAt(double a) {
            double m = ((a % 360) + 360) % 360;
            int i = (int) Math.floor(m);
            double f = m - i;
            return outer[i] * (1 - f) + outer[(i + 1) % 360] * f;
        }

        boolean inLand(int x, int z) {
            for (int[] r : land) if (x >= r[0] && x <= r[2] && z >= r[1] && z <= r[3]) return true;
            return false;
        }

        boolean inCastle(int x, int z) {
            return x >= castle[0] && x <= castle[2] && z >= castle[1] && z <= castle[3];
        }

        /**
         * 칸의 길 종류: 0 없음 · 1 골목 (성벽 길) · 2 길 · 3 큰길 · 4 바깥 길 · 5 바깥 큰길
         */
        int streetAt(int x, int z) {
            double dx = x - cx + 0.5;
            double dz = z - cz + 0.5;
            double r = Math.hypot(dx, dz);
            if (r <= PLAZA) return 0;
            // 북쪽 큰길은 왕성 정문 (몸 앞 끝) 까지
            if (Math.abs(dx) <= AVE_HALF && dz < 0 && z >= castle[3] + 1 && r < WALL) return 3;
            for (double[] s : spurs) if (segDist(x + 0.5, z + 0.5, s[0], s[1], s[2], s[3]) <= s[4]) return 2;
            for (int[] q : squares) if (x >= q[0] && x <= q[2] && z >= q[1] && z <= q[3]) return 2;
            for (double[] q : rounds) if (Math.hypot(x + 0.5 - q[0], z + 0.5 - q[1]) <= q[2]) return r < WALL ? 2 : 4;
            if (inLand(x, z)) return 0;
            for (int a : AVENUES) {
                if (rayDist(dx, dz, a) <= AVE_HALF) {
                    if (r < WALL - WALL_HALF) return 3;
                    if (r > WALL + WALL_HALF) return 5;
                    return a == 0 ? 0 : 3;
                }
            }
            if (r < WALL - WALL_HALF) {
                if (Math.abs(r - RING0) <= RING0_HALF) return 3;
                for (int a : DIAGONALS) if (r <= LANE && rayDist(dx, dz, a) <= DIAG_HALF) return 2;
                if (Math.abs(r - RING1) <= RING_HALF || Math.abs(r - RING2) <= RING_HALF) return 2;
                if (Math.abs(r - LANE) <= LANE_HALF) return 1;
                return 0;
            }
            if (r > WALL + WALL_HALF) {
                double a = angle(dx, dz);
                if (Math.abs(r - outerAt(a)) <= OUTER_HALF) return 4;
                for (int d : DIAGONALS) if (rayDist(dx, dz, d) <= OUT_LANE_HALF) return 4;
            }
            return 0;
        }

        /** 성벽 탑까지 거리: 22.5° 마다 (큰길 자리 빼고) · 문 셋의 양옆 */
        double towerDist(int x, int z) {
            double px = x - cx + 0.5;
            double pz = z - cz + 0.5;
            double best = 99;
            for (int i = 0; i < 16; i++) {
                if (i % 4 == 0) continue;
                double[] p = polar(WALL, i * 22.5);
                best = Math.min(best, Math.hypot(px - p[0], pz - p[1]));
            }
            for (int a : new int[] {90, 180, 270}) {
                for (int s = -1; s <= 1; s += 2) {
                    double[] p = polar(WALL, a + s * Math.toDegrees((AVE_HALF + TOWER_R + 0.8) / WALL));
                    best = Math.min(best, Math.hypot(px - p[0], pz - p[1]));
                }
            }
            return best;
        }
    }

    // ------------------------------------------------------------------ 바닥 (광장 · 길 · 안마당)

    static String pick(String palette, int x, int y, int z) {
        String[] p = palette.split("\\|");
        return p[(int) (FieldNoise.hash(x, y * 131L + z, 23) * p.length)];
    }

    static final class Ground implements FieldBuild.Piece {
        final Layout L;
        final int R;

        Ground(Layout L, int R) {
            this.L = L;
            this.R = R;
        }

        @Override
        public int minX() {
            return L.cx - R;
        }

        @Override
        public int maxX() {
            return L.cx + R;
        }

        @Override
        public int minZ() {
            return L.cz - R;
        }

        @Override
        public int maxZ() {
            return L.cz + R;
        }

        private static void clear(FieldBuild.Out out, int y0) {
            for (int y = y0 + 1; y <= y0 + 4; y++) out.set(y, "minecraft:air");
        }

        private static void lamp(FieldBuild.Out out, int y0) {
            out.set(y0 + 1, "minecraft:andesite_wall");
            out.set(y0 + 2, "minecraft:dark_oak_fence");
            out.set(y0 + 3, "minecraft:dark_oak_fence");
            out.set(y0 + 4, "minecraft:lantern[hanging=false]");
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            int g = L.g;
            double dx = x - L.cx + 0.5;
            double dz = z - L.cz + 0.5;
            double r = Math.hypot(dx, dz);
            if (r > R || !ground.land()) return;
            double a = angle(dx, dz);
            if (r <= PLAZA) {
                plaza(x, z, r, a, out, g);
                return;
            }
            if (r < WALL - WALL_HALF) {
                if (L.inCastle(x, z)) return;
                int kind = L.streetAt(x, z);
                if (kind != 0) {
                    street(x, z, kind, out, g);
                    return;
                }
                if (!L.inLand(x, z)) {
                    // 안마당 · 골목 바닥 (집이 덮음)
                    out.set(g, pick("minecraft:coarse_dirt|minecraft:dirt_path|minecraft:gravel|minecraft:packed_mud|minecraft:dirt_path|minecraft:cobblestone|minecraft:rooted_dirt|minecraft:coarse_dirt", x, g, z));
                    clear(out, g);
                }
                return;
            }
            if (r <= WALL + WALL_HALF + 0.5) return;
            int kind = L.streetAt(x, z);
            if (kind == 0 || ground.hasWater()) return;
            // 바깥 길: 땅을 따라 (바닷가 비탈에서는 내려감)
            street(x, z, kind, out, ground.ground);
        }

        /** 길: 큰길 · 길 = 돌 (가장자리 1칸 보도 — 매끈한 안산암), 골목 = 자갈 돌, 바깥 길 = 흙길 섞임. 길가 등 (보도 칸) */
        private void street(int x, int z, int kind, FieldBuild.Out out, int y0) {
            boolean edge = isEdge(x, z, kind);
            switch (kind) {
                case 3 -> out.set(y0, edge ? "minecraft:polished_andesite" : pick("minecraft:stone_bricks|minecraft:stone_bricks|minecraft:andesite|minecraft:cracked_stone_bricks", x, y0, z));
                case 2 -> out.set(y0, edge ? "minecraft:polished_andesite" : pick("minecraft:stone_bricks|minecraft:cobblestone|minecraft:andesite|minecraft:stone_bricks", x, y0, z));
                case 1 -> out.set(y0, pick("minecraft:cobblestone|minecraft:mossy_cobblestone|minecraft:gravel", x, y0, z));
                case 5 -> out.set(y0, edge ? "minecraft:polished_andesite" : pick("minecraft:stone_bricks|minecraft:cobblestone|minecraft:andesite|minecraft:stone_bricks", x, y0, z));
                default -> out.set(y0, pick("minecraft:dirt_path|minecraft:dirt_path|minecraft:coarse_dirt|minecraft:cobblestone|minecraft:dirt_path", x, y0, z));
            }
            clear(out, y0);
            if (edge && (kind == 2 || kind == 3 || kind == 5) && lampAt(x, z, kind)) lamp(out, y0);
        }

        /** 길 가장자리 (옆 칸이 이보다 작은 길 · 길 아님) */
        private boolean isEdge(int x, int z, int kind) {
            return lower(x + 1, z, kind) || lower(x - 1, z, kind) || lower(x, z + 1, kind) || lower(x, z - 1, kind);
        }

        private boolean lower(int x, int z, int kind) {
            int k = L.streetAt(x, z);
            if (k == kind || k == 3 || kind == 5 && k == 3) return false;
            if (Math.hypot(x - L.cx + 0.5, z - L.cz + 0.5) <= PLAZA) return false;
            return k < kind || k == 4 && kind == 5;
        }

        /** 등 자리: 보도 칸 가운데 9칸 격자의 한 점 (길마다 양쪽) — 바로 옆에 다른 등이 없게 격자를 씀 */
        private boolean lampAt(int x, int z, int kind) {
            return Math.floorMod(x, 9) == 4 && Math.floorMod(z, 3) == 1 || Math.floorMod(z, 9) == 4 && Math.floorMod(x, 3) == 1;
        }

        /**
         * 세계수 광장: 뿌리 (흙 · 이끼) · 안 둘레 길 (25 ~ 27) · 둥근 왕좌 (27 ~ 30.5) · 뿌리 뜰 (30.5 ~ 38 — 풀 · 이끼 · 꽃 · 순례길 34) · 다섯 갈래 돌길 · 돌 바닥 고리
         * (38 ~ 46 — 띠 · 방사 줄)
         */
        private void plaza(int x, int z, double r, double a, FieldBuild.Out out, int g) {
            if (r < 25) {
                out.set(g, pick("minecraft:moss_block|minecraft:grass_block|minecraft:rooted_dirt|minecraft:grass_block|minecraft:moss_block|minecraft:podzol", x, g, z));
                clear(out, g);
                return;
            }
            out.set(g - 1, "minecraft:stone_bricks");
            if (r < 27) {
                out.set(g, "minecraft:polished_andesite");
                clear(out, g);
                return;
            }
            // 다섯 나라 돌길 (너비 3 · 가운데 나라 빛 줄) — 왕좌 자리에서 돌 바닥 고리까지
            for (Object[] n : NATIONS) {
                double na = ((Integer) n[0]).doubleValue();
                double off = angDiff(a, na) * Math.PI / 180 * r;
                if (off <= 1.6) {
                    out.set(g, off <= 0.6 ? (String) n[1] : "minecraft:polished_andesite");
                    clear(out, g);
                    return;
                }
            }
            if (r < 30.5) {
                // 둥근 왕좌: 안 단 (27 ~ 28.5) 은 계단 의자, 바깥 단 (28.5 ~ 30.5) 은 한 칸 위 계단 의자 — 세계수를 보고 앉음
                String back = cardinal(a);
                out.set(g, "minecraft:polished_andesite");
                clear(out, g);
                if (r < 28.5) out.set(g + 1, "minecraft:polished_andesite_stairs[facing=" + back + ",half=bottom]");
                else {
                    out.set(g + 1, "minecraft:polished_andesite");
                    out.set(g + 2, "minecraft:polished_andesite_stairs[facing=" + back + ",half=bottom]");
                }
                return;
            }
            if (r < 38) {
                // 뿌리 뜰: 순례길 (34) · 풀 · 이끼 · 꽃
                if (Math.abs(r - 34) < 1.0) {
                    out.set(g, pick("minecraft:dirt_path|minecraft:dirt_path|minecraft:gravel|minecraft:dirt_path", x, g, z));
                    clear(out, g);
                    return;
                }
                out.set(g, pick("minecraft:grass_block|minecraft:grass_block|minecraft:moss_block|minecraft:grass_block", x, g, z));
                clear(out, g);
                double f = FieldNoise.hash(x, z, 977);
                if (f < 0.16) out.set(g + 1, pick("minecraft:poppy|minecraft:dandelion|minecraft:cornflower|minecraft:oxeye_daisy|minecraft:azure_bluet|minecraft:allium|minecraft:lily_of_the_valley",
                        x, g + 1, z));
                else if (f < 0.3) out.set(g + 1, "minecraft:short_grass");
                return;
            }
            // 돌 바닥 고리: 안 · 바깥 테 (조각 돌) · 22.5° 방사 줄 (매끈한 안산암)
            String s;
            double spoke = Math.abs(((a % 22.5) + 22.5) % 22.5 - 11.25) * Math.PI / 180 * r;
            if (Math.abs(r - 38.5) < 0.6 || Math.abs(r - 45.5) < 0.6) s = "minecraft:chiseled_stone_bricks";
            else if (spoke > 10.6 * r / 42) s = "minecraft:polished_andesite";
            else s = pick("minecraft:stone_bricks|minecraft:stone_bricks|minecraft:polished_andesite|minecraft:andesite|minecraft:stone_bricks", x, g, z);
            out.set(g, s);
            clear(out, g);
        }
    }

    // ------------------------------------------------------------------ 성벽 (큰 건물 뒤에 — 건물의 빈칸 상자가 성벽을 파지 않게)

    static final class Wall implements FieldBuild.Piece {
        final Layout L;

        Wall(Layout L) {
            this.L = L;
        }

        @Override
        public int minX() {
            return L.cx - WALL - 8;
        }

        @Override
        public int maxX() {
            return L.cx + WALL + 8;
        }

        @Override
        public int minZ() {
            return L.cz - WALL - 8;
        }

        @Override
        public int maxZ() {
            return L.cz + WALL + 8;
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            if (L.inCastle(x, z)) return;
            int g = L.g;
            double dx = x - L.cx + 0.5;
            double dz = z - L.cz + 0.5;
            double r = Math.hypot(dx, dz);
            double tower = L.towerDist(x, z);
            if (tower < TOWER_R + 0.6) {
                towerColumn(x, z, tower, out, g);
                return;
            }
            if (Math.abs(r - WALL) <= WALL_HALF) wallColumn(x, z, dx, dz, r, angle(dx, dz), out, g);
        }

        /** 성벽 (두께 3): 자갈 받침 · 돌 벽돌 · 위 톱니. 문 (동 · 남 · 서 큰길) 은 아치 · 걸린 등 */
        private void wallColumn(int x, int z, double dx, double dz, double r, double a, FieldBuild.Out out, int g) {
            out.set(g - 1, "minecraft:cobblestone");
            boolean gate = false;
            for (int av : AVENUES) if (av != 0 && rayDist(dx, dz, av) <= AVE_HALF + 0.5) gate = true;
            if (gate) {
                out.set(g, pick("minecraft:stone_bricks|minecraft:cobblestone|minecraft:stone_bricks", x, g, z));
                for (int y = g + 1; y <= g + 6; y++) out.set(y, "minecraft:air");
                for (int y = g + 7; y <= g + 9; y++) out.set(y, pick("minecraft:stone_bricks|minecraft:stone_bricks|minecraft:mossy_stone_bricks", x, y, z));
                out.set(g + 10, (x + z) % 2 == 0 ? "minecraft:stone_bricks" : "minecraft:stone_brick_slab[type=bottom]");
                if (Math.abs(r - WALL) < 0.6 && Math.floorMod(x + z, 4) == 0) out.set(g + 6, "minecraft:lantern[hanging=true]");
                return;
            }
            for (int y = g; y <= g + 1; y++) out.set(y, pick("minecraft:cobblestone|minecraft:mossy_cobblestone|minecraft:cobblestone", x, y, z));
            for (int y = g + 2; y <= g + 8; y++) out.set(y, pick("minecraft:stone_bricks|minecraft:stone_bricks|minecraft:mossy_stone_bricks|minecraft:cracked_stone_bricks", x, y, z));
            if (r >= WALL + 0.8 || r <= WALL - 0.8) {
                long step = Math.round(Math.toRadians(a) * WALL / 2.0);
                out.set(g + 9, (step & 1) == 0 ? "minecraft:stone_bricks" : "minecraft:stone_brick_slab[type=bottom]");
            } else {
                out.set(g + 9, "minecraft:air");
                out.set(g + 10, "minecraft:air");
            }
        }

        /** 둥근 탑 (반지름 4.6 — 속은 비고 꼭대기 지붕 · 깃발) */
        private void towerColumn(int x, int z, double d, FieldBuild.Out out, int g) {
            out.set(g - 1, "minecraft:cobblestone");
            out.set(g, "minecraft:stone_bricks");
            if (d > TOWER_R - 0.9) {
                for (int y = g + 1; y <= g + 13; y++) {
                    out.set(y, pick("minecraft:stone_bricks|minecraft:stone_bricks|minecraft:mossy_stone_bricks|minecraft:cracked_stone_bricks", x, y, z));
                }
                if ((x + z) % 2 == 0) out.set(g + 14, "minecraft:stone_bricks");
                if (Math.floorMod(x * 5 + z * 3, 7) == 0) out.set(g + 7, "minecraft:air"); // 활 구멍
            } else {
                for (int y = g + 1; y <= g + 12; y++) out.set(y, "minecraft:air");
                out.set(g + 13, "minecraft:spruce_planks");
                int ry = g + 15 + (int) Math.round((TOWER_R - 1 - d) * 1.6);
                for (int y = g + 14; y <= ry; y++) out.set(y, y == ry ? "minecraft:deepslate_tiles" : "minecraft:air");
                if (d < 0.8) {
                    out.set(ry + 1, "minecraft:dark_oak_fence");
                    out.set(ry + 2, "minecraft:dark_oak_fence");
                    out.set(ry + 3, "minecraft:blue_wool");
                }
            }
        }
    }

    // ------------------------------------------------------------------ 차지한 칸

    /** 차지한 칸 (마을 가운데 기준 ± GRID_R) — 건물 · 길 · 나무가 겹치지 않게 */
    static final class Grid {
        final boolean[] used = new boolean[(2 * GRID_R + 1) * (2 * GRID_R + 1)];
        final int cx;
        final int cz;

        Grid(int cx, int cz) {
            this.cx = cx;
            this.cz = cz;
        }

        boolean free(int x1, int z1, int x2, int z2) {
            for (int x = x1; x <= x2; x++) {
                for (int z = z1; z <= z2; z++) {
                    int dx = x - cx;
                    int dz = z - cz;
                    if (Math.abs(dx) > GRID_R || Math.abs(dz) > GRID_R) return false;
                    if (used[(dx + GRID_R) * (2 * GRID_R + 1) + dz + GRID_R]) return false;
                }
            }
            return true;
        }

        void take(int x1, int z1, int x2, int z2) {
            for (int x = x1; x <= x2; x++) {
                for (int z = z1; z <= z2; z++) {
                    int dx = x - cx;
                    int dz = z - cz;
                    if (Math.abs(dx) <= GRID_R && Math.abs(dz) <= GRID_R) used[(dx + GRID_R) * (2 * GRID_R + 1) + dz + GRID_R] = true;
                }
            }
        }

        boolean place(Blueprint b, int margin) {
            int[] r = FieldCity.Occ.bounds(b);
            if (!free(r[0] - margin, r[2] - margin, r[1] + margin, r[3] + margin)) return false;
            take(r[0] - margin, r[2] - margin, r[1] + margin, r[3] + margin);
            return true;
        }
    }

    // ------------------------------------------------------------------ 짓기

    /** 마을 (가운데 = 세계수 · 바닥 높이 g) */
    public static FieldCity.Result build(FieldTerrain t, int cx, int cz, int g) {
        List<Blueprint> bps = new ArrayList<>();
        Layout L = new Layout(cx, cz, g);
        L.measure(t);
        Grid occ = new Grid(cx, cz);
        Grid houses = new Grid(cx, cz);

        // 큰 건물 (먼저 — 길이 그 자리를 비켜 감)
        landmarks(L, occ, bps);
        // 길 · 광장 · 성벽 · 물 · 비탈 자리를 차지
        FieldTerrain.Column col = new FieldTerrain.Column();
        for (int dx = -GRID_R; dx <= GRID_R; dx++) {
            for (int dz = -GRID_R; dz <= GRID_R; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                double r = Math.hypot(dx + 0.5, dz + 0.5);
                boolean block = r <= PLAZA + 0.5 || Math.abs(r - WALL) <= 5 || L.towerDist(x, z) < TOWER_R + 2 || L.streetAt(x, z) != 0;
                if (!block && r > WALL) {
                    t.sample(x, z, col);
                    block = !col.land() || col.hasWater() || col.ground != g;
                }
                if (block) occ.take(x, z, x, z);
            }
        }
        // 광장 꾸밈 · 우물 마당
        plazaDecor(t, L, bps);
        for (double[] q : L.rounds) {
            Blueprint w = new Blueprint((int) Math.floor(q[0]), g, (int) Math.floor(q[1]), "south");
            FieldTown.well(w);
            bps.add(w);
        }
        // 길가 줄집 (성벽 안 — 고리길 · 큰길 · 사잇길 양쪽) · 남은 안마당
        int[] count = {0};
        ringRow(L, a -> RING0, RING0_HALF, 1, occ, houses, bps, count, 0, true, RING1 - RING_HALF - 0.5);
        ringRow(L, a -> RING1, RING_HALF, -1, occ, houses, bps, count, 0, true, 0);
        ringRow(L, a -> RING1, RING_HALF, 1, occ, houses, bps, count, 0, true, 0);
        ringRow(L, a -> RING2, RING_HALF, -1, occ, houses, bps, count, 0, true, 0);
        ringRow(L, a -> RING2, RING_HALF, 1, occ, houses, bps, count, 0, true, LANE - LANE_HALF - 1);
        ringRow(L, a -> LANE, LANE_HALF, -1, occ, houses, bps, count, 0, true, 0);
        for (int av : AVENUES) radialRow(L, av, AVE_HALF, RING0 + 4, WALL - 4, occ, houses, bps, count, 0, true);
        for (int dg : DIAGONALS) radialRow(L, dg, DIAG_HALF, RING0 + 4, LANE - 2, occ, houses, bps, count, 0, true);
        backfill(L, PLAZA + 4, WALL - 4, occ, houses, bps, count, 0);
        // 남은 틈 (집 곁 안마당 · 골목): 통 · 볏단 · 장작 · 화분 · 물통 · 등 (사람이 사는 골목 — 사용자 "성벽 안이 너무 허전함")
        clutter(L, occ, houses, bps);
        // 바깥 마을: 바깥 고리길 · 큰길 · 사잇길 둘레 (집 사이 2 ~ 3칸 마당) · 구역 꾸밈
        districts(t, L, occ, bps);
        ringRow(L, L::outerAt, OUTER_HALF, -1, occ, houses, bps, count, 2, false, 0);
        ringRow(L, L::outerAt, OUTER_HALF, 1, occ, houses, bps, count, 2, false, 0);
        for (int av : AVENUES) radialRow(L, av, AVE_HALF, WALL + 8, GRID_R, occ, houses, bps, count, 2, false);
        for (int dg : DIAGONALS) radialRow(L, dg, OUT_LANE_HALF, WALL + 8, GRID_R, occ, houses, bps, count, 2, false);
        backfill(L, WALL + 7, GRID_R, occ, houses, bps, count, 2);
        // 나무 · 꽃 (빈 마당) · 밭
        greenery(L, occ, bps);
        List<FieldBuild.Piece> pieces = new ArrayList<>();
        List<Blueprint.Mark> marks = new ArrayList<>();
        pieces.add(new Ground(L, GRID_R));
        for (Blueprint bp : bps) {
            pieces.add(bp.piece("town"));
            marks.addAll(bp.marks());
        }
        pieces.add(new Wall(L));
        pieces.addAll(bridges(t, L));
        return new FieldCity.Result(pieces, marks);
    }

    // ------------------------------------------------------------------ 큰 건물

    /** 큰 건물을 놓고 그 자리를 길 · 집에서 뺌 (길 자리 = 설계 상자 · 집 자리 = 상자 + 여백) */
    static void add(Layout L, Grid occ, List<Blueprint> bps, Blueprint b, int margin) {
        int[] r = FieldCity.Occ.bounds(b);
        L.land.add(new int[] {r[0], r[2], r[1], r[3]});
        occ.take(r[0] - margin, r[2] - margin, r[1] + margin, r[3] + margin);
        bps.add(b);
    }

    /** 모험가 길드 회관 자리 (동쪽 큰길 남쪽 · 문이 북쪽 큰길) — FieldStory 의 길드장 자리도 이것 */
    public static Blueprint guildBlueprint(int cx, int cz, int g) {
        return FieldTown.front(cx + 84, g, cz + 7, "north", FieldCivic.GUILD_W, FieldCivic.GUILD_D);
    }

    /** 시전 왼쪽 위 (x0, z0) — 37 × 33, 들머리 문이 서쪽 (남쪽 큰길) */
    static int[] marketOrigin(int cx, int cz) {
        return new int[] {cx + 6, cz + 68};
    }

    /** 시전 가게 하나의 설계 (FieldCity.STALLS 차례 — FieldStory 의 이네 · 라라 자리도 이것) */
    public static Blueprint stallBlueprint(int cx, int cz, int g, int i) {
        int[] o = marketOrigin(cx, cz);
        int[] s = FieldCity.STALLS[i];
        return switch (s[2]) {
            case 0 -> FieldTown.front(o[0] + s[0] + 2, g, o[1] + s[1] + 3, "south", 5, 4);
            case 1 -> FieldTown.front(o[0] + s[0] + 2, g, o[1] + s[1], "north", 5, 4);
            default -> FieldTown.front(o[0] + s[0], g, o[1] + s[1] + 2, "west", 5, 4);
        };
    }

    static void landmarks(Layout L, Grid occ, List<Blueprint> bps) {
        int cx = L.cx;
        int cz = L.cz;
        int g = L.g;
        // 왕성 (북 — 성벽에 걸친 성채 · 정문이 세계수를 봄 · 뒤 작은 문이 바깥 솔바람 언덕)
        Blueprint castle = new Blueprint(cx, g, cz + CASTLE_Z, "south");
        FieldCastle.castle(castle);
        L.castle = new int[] {cx - FieldCastle.HX - 5, cz + CASTLE_Z - FieldCastle.HZ - 5, cx + FieldCastle.HX + 5, cz + CASTLE_Z + FieldCastle.HZ};
        add(L, occ, bps, castle, 1);
        // 다섯 신의 전당 (북동 — 문이 서쪽 신전 마당 · 북쪽 큰길) · 신전 마당 (고리길 66 이 지나감) · 여신상 (마당 가운데 — 세계수 쪽을 봄)
        Blueprint temple = FieldTown.front(cx + 36, g, cz - 57, "west", 25, 48);
        FieldLandmarks.cathedral(temple);
        add(L, occ, bps, temple, 1);
        L.squares.add(new int[] {cx + 5, cz - 75, cx + 32, cz - 47});
        occ.take(cx + 5, cz - 75, cx + 32, cz - 47);
        Blueprint statue = new Blueprint(cx + 19, g, cz - 61, "south");
        FieldLandmarks.goddess(statue);
        bps.add(statue);
        // 전당 남쪽 이음 길 (안 고리길 → 고리길 66 — 전당이 고리길 66 을 막은 자리를 돌아감)
        L.spurs.add(new double[] {cx + 34.5, cz - 34.5, cx + 57.5, cz - 34.5, 1.6});
        // 북쪽 손님채 (시그 — 동쪽 큰길 북쪽 · 문이 큰길) · 엘린의 집 (안 고리길 곁)
        Blueprint royal = FieldTown.front(cx + 80, g, cz - 7, "south", 15, 25);
        FieldTown.longhouseRoyal(royal, 15, 25, 7, "npc_11");
        royal.set(14, 4, 25, "minecraft:red_wall_banner[facing=south]");
        royal.set(0, 4, 25, "minecraft:red_wall_banner[facing=south]");
        add(L, occ, bps, royal, 1);
        Blueprint elin = FieldTown.front(cx + 58, g, cz - 5, "south", 7, 8);
        FieldTown.longhouse(elin, 7, 8, 4, FieldTown.BIRCH, "npc_7");
        add(L, occ, bps, elin, 1);
        // 모험가 길드 (동쪽 큰길 남쪽 — 종탑이 큰길을 봄)
        Blueprint guild = guildBlueprint(cx, cz, g);
        FieldCivic.guildHall(guild);
        add(L, occ, bps, guild, 1);
        // 룬 공방 (남동 사잇길 끝 — 문이 사잇길)
        Blueprint rune = new Blueprint(cx + 56, g, cz + 63, "north");
        FieldHalls.runeHall(rune, "npc_12");
        add(L, occ, bps, rune, 1);
        // 시전 (남쪽 큰길 동쪽)
        market(L, occ, bps);
        // 무기소 (군나르 — 남쪽 큰길 서쪽, 시전 맞은편) · 하랄의 집 (안 고리길 곁)
        Blueprint smith = FieldTown.front(cx - 5, g, cz + 83, "east", 19, 21);
        FieldLandmarks.weaponsmith(smith, "npc_9");
        add(L, occ, bps, smith, 1);
        Blueprint haral = FieldTown.front(cx - 5, g, cz + 58, "east", 7, 10);
        FieldTown.longhouse(haral, 7, 10, 4, FieldTown.SPRUCE, "npc_1");
        add(L, occ, bps, haral, 1);
        // 여관 (남서 사잇길 끝 — 문이 사잇길)
        Blueprint inn = FieldTown.front(cx - 56, g, cz + 56, "north", FieldHalls.INN_W, FieldHalls.INN_D);
        FieldHalls.inn(inn, "npc_10");
        add(L, occ, bps, inn, 1);
        // 훈련장 (서쪽 큰길 북쪽 — 허수아비 여섯) · 무기 스승 넷 (큰길 남쪽 둘 · 고리길 66 곁 둘)
        Blueprint training = new Blueprint(cx - 96, g, cz - 5, "east");
        FieldHalls.trainingYard(training, 40, 22, "npc_2");
        add(L, occ, bps, training, 1);
        String[] mentors = {"npc_3", "npc_4", "npc_5", "npc_6"};
        FieldTown.Style[] mentorStyle = {FieldTown.SPRUCE, FieldTown.DARK, FieldTown.OAK, FieldTown.BIRCH};
        int[][] mentorAt = {{-89, 6, 0}, {-78, 6, 0}, {-66, 24, 1}, {-62, 34, 1}};
        for (int i = 0; i < mentors.length; i++) {
            Blueprint m = FieldTown.front(cx + mentorAt[i][0], g, cz + mentorAt[i][1], mentorAt[i][2] == 0 ? "north" : "east", 9, 11);
            FieldTown.longhouse(m, 9, 11, 4, mentorStyle[i], mentors[i]);
            add(L, occ, bps, m, 1);
        }
        // 마탑 (북서 — 마탑 가는 길 = 북서 사잇길 · 끝에서 문 앞까지 이음 길)
        Blueprint mage = new Blueprint(cx - 59, g, cz - 59, "east");
        FieldCivic.arcaneTower(mage, "npc_8");
        add(L, occ, bps, mage, 1);
        L.spurs.add(new double[] {cx - 42.5, cz - 45.5, cx - 42.5, cz - 61.5, 1.6});
        // 우물 마당 셋 (안 고리길과 고리길 66 사이)
        for (double a : new double[] {112.5, 202.5, 292.5}) {
            double[] p = polar(59.5, a);
            L.rounds.add(new double[] {cx + p[0], cz + p[1], 5.5});
        }
    }

    /** 시전: 들머리 문 (서쪽 = 남쪽 큰길) · 우물 마당 · 구리 지붕 시장 · 가게 열 · 등 · 수레 */
    static void market(Layout L, Grid occ, List<Blueprint> bps) {
        int g = L.g;
        int[] o = marketOrigin(L.cx, L.cz);
        int x0 = o[0];
        int z0 = o[1];
        L.land.add(new int[] {x0, z0, x0 + 36, z0 + 32});
        occ.take(x0 - 1, z0 - 1, x0 + 37, z0 + 33);
        Blueprint floor = new Blueprint(x0, g, z0, "south");
        floor.fill(0, 0, 0, 36, 0, 32, "minecraft:stone_bricks|minecraft:andesite|minecraft:polished_andesite|minecraft:cobblestone");
        floor.air(0, 1, 0, 36, 4, 32);
        bps.add(floor);
        Blueprint hall = new Blueprint(x0 + 9, g, z0 + 10, "south");
        FieldCivic.marketHall(hall);
        bps.add(hall);
        Blueprint gate = new Blueprint(x0, g, z0 + 16, "south");
        FieldCivic.marketGate(gate);
        bps.add(gate);
        Blueprint w = new Blueprint(x0 + 5, g, z0 + 16, "south");
        FieldTown.well(w);
        bps.add(w);
        String[][] goods = {{"minecraft:red_wool", "minecraft:melon", "shop_0"}, {"minecraft:blue_wool", "minecraft:pumpkin", "shop_5"},
                {"minecraft:green_wool", "minecraft:hay_block[axis=y]", "shop_10"}, {"minecraft:yellow_wool", "minecraft:bookshelf", null},
                {"minecraft:yellow_wool", "minecraft:hay_block[axis=y]", null}, {"minecraft:pink_wool", "minecraft:cake[bites=0]", null},
                {"minecraft:red_wool", "minecraft:barrel[facing=up]", null}, {"minecraft:green_wool", "minecraft:decorated_pot[facing=south]", null},
                {"minecraft:red_wool", "minecraft:melon", null}, {"minecraft:blue_wool", "minecraft:pumpkin", null}};
        for (int i = 0; i < FieldCity.STALLS.length; i++) {
            Blueprint st = stallBlueprint(L.cx, L.cz, g, i);
            FieldTown.stall(st, goods[i][0], goods[i][1], goods[i][2]);
            bps.add(st);
        }
        for (int[] c : new int[][] {{x0 + 7, z0 + 8}, {x0 + 29, z0 + 8}, {x0 + 7, z0 + 23}, {x0 + 29, z0 + 23}}) {
            Blueprint lamp = new Blueprint(c[0], g, c[1], "south");
            lamp.set(0, 1, 0, "minecraft:polished_andesite");
            lamp.fill(0, 2, 0, 0, 3, 0, "minecraft:dark_oak_fence");
            lamp.set(0, 4, 0, "minecraft:lantern[hanging=false]");
            bps.add(lamp);
        }
        for (int[] c : new int[][] {{x0 + 33, z0 + 8}, {x0 + 4, z0 + 9}}) {
            Blueprint cart = new Blueprint(c[0], g, c[1], "south");
            cart.fill(-1, 1, 0, 1, 1, 2, "minecraft:spruce_slab[type=top]");
            cart.set(-2, 1, 0, "minecraft:spruce_trapdoor[facing=west,half=bottom,open=true]");
            cart.set(-2, 1, 2, "minecraft:spruce_trapdoor[facing=west,half=bottom,open=true]");
            cart.set(2, 1, 0, "minecraft:spruce_trapdoor[facing=east,half=bottom,open=true]");
            cart.set(2, 1, 2, "minecraft:spruce_trapdoor[facing=east,half=bottom,open=true]");
            cart.set(0, 2, 1, "minecraft:hay_block[axis=x]");
            cart.set(-1, 2, 0, "minecraft:barrel[facing=up]");
            cart.set(1, 2, 2, "minecraft:pumpkin");
            bps.add(cart);
        }
    }

    // ------------------------------------------------------------------ 세계수 광장 꾸밈

    /**
     * 우르드의 샘 (남서 뜰 — 못 · 방해석 테 · 연잎 · 노른 셋 · 백조 둘) · 미미르의 샘 (북동 뜰 — 우물 집 · 미미르의 머리) · 룬 선돌 열하나 (뜰) · 꽃밭 · 노점 · 등 ·
     * 이동 지점 (돌 바닥 고리) · 다섯 돌길 끝 나라 깃발
     */
    static void plazaDecor(FieldTerrain t, Layout L, List<Blueprint> bps) {
        int cx = L.cx;
        int cz = L.cz;
        int g = L.g;
        // 우르드의 샘
        double[] u = polar(35.5, URD_A);
        int ux = cx + (int) Math.round(u[0]);
        int uz = cz + (int) Math.round(u[1]);
        Blueprint urd = new Blueprint(ux, g, uz, "south");
        urdPond(urd);
        bps.add(urd);
        String[][] norns = {{"minecraft:white_wool", "minecraft:light_gray_wool"}, {"minecraft:light_gray_wool", "minecraft:gray_wool"},
            {"minecraft:white_wool", "minecraft:black_wool"}};
        double[] tan = polar(1, URD_A + 90);
        double[] out = polar(1, URD_A);
        double[][] nornAt = {{tan[0] * 7, tan[1] * 7}, {-tan[0] * 7, -tan[1] * 7}, {out[0] * 7 + tan[0] * 3, out[1] * 7 + tan[1] * 3}};
        for (int i = 0; i < 3; i++) {
            int nx = ux + (int) Math.round(nornAt[i][0]);
            int nz = uz + (int) Math.round(nornAt[i][1]);
            Blueprint n = new Blueprint(nx, g, nz, cardinal(angle(ux - nx, uz - nz)));
            FieldGrounds.norn(n, norns[i][0], norns[i][1], i);
            bps.add(n);
        }
        Blueprint swans = new Blueprint(ux, g - 1, uz, "south");
        FieldGrounds.swan(swans);
        bps.add(swans);
        // 미미르의 샘 (머리가 바깥쪽 — 앞 +z 가 나무 쪽)
        double[] m = polar(37.5, MIMIR_A);
        Blueprint mimir = new Blueprint(cx + (int) Math.round(m[0]), g, cz + (int) Math.round(m[1]), cardinal(MIMIR_A + 180));
        FieldGrounds.mimir(mimir, 7);
        bps.add(mimir);
        // 룬 선돌 (뜰 36.3 — 돌길 · 샘 곁은 비움)
        int k = 0;
        for (int i = 0; i < 24 && k < 11; i++) {
            double a = i * 15 + 7.5;
            boolean near = angDiff(a, URD_A) < 22 || angDiff(a, MIMIR_A) < 18;
            for (Object[] n : NATIONS) near |= angDiff(a, ((Integer) n[0]).doubleValue()) < 6;
            if (near || i % 2 == 1 && k >= 6) continue;
            double[] p = polar(36.3, a);
            Blueprint rs = new Blueprint(cx + (int) Math.round(p[0]), g, cz + (int) Math.round(p[1]), cardinal(a + 180));
            FieldGrounds.runeStone(rs, 300 + i, false);
            bps.add(rs);
            k++;
        }
        // 돌 바닥 고리: 꽃밭 · 노점 (번갈아) · 이동 지점 — 남쪽 (시민 회의 자리) 은 비움
        int f = 0;
        for (int i = 0; i < 16; i++) {
            double a = i * 22.5 + 11.25;
            if (angDiff(a, 180) < 15 || angDiff(a, URD_A) < 12 || angDiff(a, MIMIR_A) < 12) continue;
            double[] p = polar(42.3, a);
            int px = cx + (int) Math.round(p[0]);
            int pz = cz + (int) Math.round(p[1]);
            if (angDiff(a, WAY_A) < 1) {
                Blueprint way = new Blueprint(px, g, pz, "south");
                FieldTown.waystone(way, "waystone_midgard");
                bps.add(way);
                continue;
            }
            if (f++ % 2 == 0) {
                Blueprint bed = new Blueprint(px, g, pz, "south");
                FieldLandmarks.planter(bed, f % 4 < 2 ? 0 : 1);
                bps.add(bed);
            } else {
                // 노점 (앞이 나무 쪽 — 5 × 4)
                String face = cardinal(a + 180);
                Blueprint st = FieldTown.front(px, g, pz, face, 5, 4);
                String[][] goods = {{"minecraft:orange_wool", "minecraft:honey_block"}, {"minecraft:light_blue_wool", "minecraft:flowering_azalea"},
                    {"minecraft:lime_wool", "minecraft:melon"}, {"minecraft:magenta_wool", "minecraft:cake[bites=0]"}};
                String[] gd = goods[f % goods.length];
                FieldTown.stall(st, gd[0], gd[1], null);
                bps.add(st);
            }
        }
        // 등 (돌 바닥 고리 바깥 테 — 큰길 · 사잇길 사이 여덟)
        for (int i = 0; i < 8; i++) {
            double[] p = polar(44.8, i * 45 + 22.5);
            Blueprint lamp = new Blueprint(cx + (int) Math.round(p[0]), g, cz + (int) Math.round(p[1]), "south");
            lamp.set(0, 1, 0, "minecraft:chiseled_stone_bricks");
            lamp.fill(0, 2, 0, 0, 3, 0, "minecraft:dark_oak_fence");
            lamp.set(0, 4, 0, "minecraft:lantern[hanging=false]");
            lamp.set(0, 5, 0, "minecraft:dark_oak_trapdoor[half=bottom,facing=north,open=false]");
            bps.add(lamp);
        }
        // 다섯 돌길 끝 (돌 바닥 고리 안 테) 나라 빛 기둥 둘
        for (Object[] n : NATIONS) {
            double a = ((Integer) n[0]).doubleValue();
            for (int s = -1; s <= 1; s += 2) {
                double[] p = polar(38.6, a + s * 4.2);
                Blueprint post = new Blueprint(cx + (int) Math.round(p[0]), g, cz + (int) Math.round(p[1]), "south");
                post.set(0, 1, 0, "minecraft:chiseled_stone_bricks");
                post.set(0, 2, 0, (String) n[1]);
                post.set(0, 3, 0, "minecraft:andesite_wall");
                post.set(0, 4, 0, "minecraft:lantern[hanging=false]");
                bps.add(post);
            }
        }
    }

    /** 우르드의 샘 (작은 못 — 반지름 4 · 방해석 테 · 연잎 · 반딧불이 덤불) */
    static void urdPond(Blueprint b) {
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                double d = Math.hypot(x, z);
                if (d <= 3.7) {
                    b.set(x, -3, z, "minecraft:clay");
                    b.fill(x, -2, z, x, 0, z, "minecraft:water[level=0]");
                    b.air(x, 1, z, x, 2, z);
                } else if (d <= 4.8) {
                    b.set(x, -1, z, "minecraft:stone_bricks");
                    b.set(x, 0, z, "minecraft:calcite");
                    b.air(x, 1, z, x, 2, z);
                }
            }
        }
        b.set(1, 1, -1, "minecraft:lily_pad");
        b.set(-2, 1, 2, "minecraft:lily_pad");
        b.set(4, 1, 2, "minecraft:firefly_bush");
        b.set(-4, 1, -2, "minecraft:firefly_bush");
    }

    // ------------------------------------------------------------------ 집

    /** 반지름 (각마다) */
    interface Radius {
        double at(double a);
    }

    /**
     * 고리길 (반지름 R(a) · 반폭 half) 의 한쪽 (side +1 = 바깥 · −1 = 안) 에 길을 보는 집을 빼곡히 — 너비 · 깊이 · 층 · 물러남이 제각각, 3 ~ 5채마다 골목 (성벽 안),
     * gap = 집 사이 (바깥 마을은 마당) · maxR = 집 뒤 끝 반지름 한계 (0 이면 없음)
     */
    static void ringRow(Layout L, Radius R, double half, int side, Grid occ, Grid houses, List<Blueprint> bps, int[] count, int gap, boolean city, double maxR) {
        double t = FieldNoise.hash((long) R.at(0), side, 81) * 4;
        int run = 0;
        while (t < 360) {
            double rr = R.at(t);
            double rf = rr + side * (half + 0.6);
            double h = FieldNoise.hash((long) (t * 10), (long) (rr * 7) + side, 82);
            int W = city ? (h < 0.3 ? 7 : h < 0.6 ? 9 : h < 0.8 ? 5 : 11) : (h < 0.5 ? 7 : h < 0.85 ? 9 : 11);
            int D0 = city ? 8 + (int) (FieldNoise.hash((long) (t * 10), (long) rr, 83) * 5) : 7 + (int) (FieldNoise.hash((long) (t * 10), (long) rr, 83) * 3);
            boolean placed = false;
            double a = t + Math.toDegrees((W / 2.0) / rf);
            double[] p = polar(rf, a);
            String facing = cardinal(side > 0 ? a + 180 : a);
            for (int D = D0; D >= 6 && !placed; D--) {
                for (int push = 0; push <= 4 && !placed; push++) {
                    double back = rf + side * (D + push);
                    if (maxR > 0 && side > 0 && back > maxR) break;
                    if (side < 0 && back < PLAZA + 4) break;
                    int[] b = backStep(facing);
                    int fx = L.cx + (int) Math.round(p[0]) + b[0] * push;
                    int fz = L.cz + (int) Math.round(p[1]) + b[1] * push;
                    placed = tryHouse(L, fx, fz, facing, W, D, occ, houses, bps, count, gap, city, rr < RING1 + 1);
                }
            }
            if (placed) {
                run++;
                int alley = city && run >= 3 + (int) (FieldNoise.hash((long) t, (long) rr, 68) * 3) ? 2 : 0;
                if (alley > 0) run = 0;
                t += Math.toDegrees((W + gap + alley) / rf);
            } else {
                t += Math.toDegrees(1.0 / rf);
            }
        }
    }

    /** 곧은 길 (각 a · 반폭 half) 의 양옆에 길을 보는 집 (반지름 from ~ to) */
    static void radialRow(Layout L, double a, double half, double from, double to, Grid occ, Grid houses, List<Blueprint> bps, int[] count, int gap, boolean city) {
        for (int side = -1; side <= 1; side += 2) {
            double r = from;
            int run = 0;
            while (r < to) {
                double h = FieldNoise.hash((long) (r * 10), (long) (a * 3) + side, 84);
                int W = h < 0.35 ? 7 : h < 0.7 ? 9 : 5;
                int D = city ? 8 + (int) (FieldNoise.hash((long) (r * 10), (long) a, 85) * 4) : 7 + (int) (FieldNoise.hash((long) (r * 10), (long) a, 85) * 3);
                double[] c = polar(r + W / 2.0, a);
                double[] nrm = polar(1, a + 90 * side);
                double off = half + 0.6;
                int fx = L.cx + (int) Math.round(c[0] + nrm[0] * off);
                int fz = L.cz + (int) Math.round(c[1] + nrm[1] * off);
                String facing = cardinal(a + 90 * side + 180);
                boolean ok = false;
                int[] bs = backStep(facing);
                for (int push = 0; push <= 4 && !ok; push++) ok = tryHouse(L, fx + bs[0] * push, fz + bs[1] * push, facing, W, D, occ, houses, bps, count, gap, city, false);
                if (ok) {
                    run++;
                    int alley = city && run >= 3 + (int) (FieldNoise.hash((long) r, (long) a, 69) * 3) ? 2 : 0;
                    if (alley > 0) run = 0;
                    r += W + gap + alley;
                } else r += 1;
            }
        }
    }

    /** 집 앞 두 줄 (문간 계단 · 차양 — 다른 집 · 살림 소품이 문을 막지 않게) 을 차지 */
    static void porch(Grid occ, int fx, int fz, String facing, int W) {
        int h = W / 2;
        int[] b = backStep(facing);
        for (int k = 1; k <= 2; k++) {
            int x = fx - b[0] * k;
            int z = fz - b[1] * k;
            if (b[0] == 0) occ.take(x - h, z, x + h, z);
            else occ.take(x, z - h, x, z + h);
        }
    }

    /** 보는 쪽의 반대 (집 뒤로) 한 칸 */
    static int[] backStep(String facing) {
        return switch (facing) {
            case "north" -> new int[] {0, 1};
            case "east" -> new int[] {-1, 0};
            case "west" -> new int[] {1, 0};
            default -> new int[] {0, -1};
        };
    }

    /** 문 앞으로 n 칸 안에 길이 있는지 (사이는 안마당 자갈 — 걸어 나감) */
    static boolean streetAhead(Layout L, int fx, int fz, String facing, int n) {
        int[] d = backStep(facing);
        for (int k = 1; k <= n; k++) if (L.streetAt(fx - d[0] * k, fz - d[1] * k) != 0) return true;
        return false;
    }

    /** 문 앞 칸 */
    static int[] doorCell(int fx, int fz, String facing) {
        return switch (facing) {
            case "north" -> new int[] {fx, fz - 1};
            case "east" -> new int[] {fx + 1, fz};
            case "west" -> new int[] {fx - 1, fz};
            default -> new int[] {fx, fz + 1};
        };
    }

    /** 집 하나 (앞 가운데 (fx, fz) · 보는 쪽) — 땅이 비었으면 놓고 true */
    static boolean tryHouse(Layout L, int fx, int fz, String facing, int W, int D, Grid occ, Grid houses, List<Blueprint> bps, int[] count, int gap, boolean city,
                            boolean tall) {
        int[] r = FieldCity.footprint(fx, fz, facing, W, D);
        if (!occ.free(r[0], r[1], r[2], r[3])) return false;
        if (!houses.free(r[0] - gap, r[1] - gap, r[2] + gap, r[3] + gap)) return false;
        if (!streetAhead(L, fx, fz, facing, 5)) return false;
        int n = count[0]++;
        double h2 = FieldNoise.hash(n, 5, 63);
        int stories = city ? (h2 < (tall ? 0.7 : 0.45) ? 3 : 2) : (h2 < 0.3 ? 2 : 1);
        boolean shop = city && FieldNoise.hash(n, 6, 64) < 0.35;
        boolean frontGable = FieldNoise.hash(n, 7, 65) < 0.45;
        FieldRows.Facade fac = FieldRows.FACADES[(int) (FieldNoise.hash(n, 8, 66) * FieldRows.FACADES.length)];
        Blueprint bp = FieldTown.front(fx, L.g, fz, facing, W, D);
        FieldRows.rowhouse(bp, W, D, stories, fac, frontGable, shop, n);
        occ.take(r[0], r[1], r[2], r[3]);
        houses.take(r[0], r[1], r[2], r[3]);
        porch(occ, fx, fz, facing, W);
        bps.add(bp);
        return true;
    }

    /** 빈 땅 (안마당 · 성벽 곁 · 바깥 마을): 3칸 격자를 돌며 작은 집 — 문 앞 칸이 비었거나 길인 쪽 (margin = 집 사이) */
    static void backfill(Layout L, double rMin, double rMax, Grid occ, Grid houses, List<Blueprint> bps, int[] count, int margin) {
        boolean city = margin == 0;
        String[] facings = {"south", "east", "north", "west"};
        int R = (int) rMax;
        int step = city ? 2 : 3;
        for (int gx = -R; gx <= R; gx += step) {
            for (int gz = -R; gz <= R; gz += step) {
                double rr = Math.hypot(gx, gz);
                if (rr < rMin || rr > rMax) continue;
                double ang = angle(gx, gz);
                // 솔바람 언덕 (북쪽 바깥): 큰 집 · 정원
                boolean manor = !city && angDiff(ang, 0) < 40;
                int[][] sizes = city ? new int[][] {{7, 9}, {9, 8}, {5, 8}, {7, 7}, {5, 6}, {5, 5}} : manor ? new int[][] {{11, 9}, {9, 9}, {7, 8}} : new int[][] {{7, 8}, {9, 8}, {7, 7}, {5, 6}};
                int fx = L.cx + gx;
                int fz = L.cz + gz;
                boolean placed = false;
                for (int[] sz : sizes) {
                    if (placed) break;
                    int start = (int) (FieldNoise.hash(gx, gz, 71) * 4);
                    for (int k = 0; k < 4 && !placed; k++) {
                        String facing = facings[(start + k) % 4];
                        int[] r = FieldCity.footprint(fx, fz, facing, sz[0], sz[1]);
                        boolean inside = true;
                        for (int[] p : new int[][] {{r[0], r[1]}, {r[2], r[1]}, {r[0], r[3]}, {r[2], r[3]}}) {
                            double pr = Math.hypot(p[0] - L.cx + 0.5, p[1] - L.cz + 0.5);
                            inside &= pr >= rMin && pr <= rMax;
                        }
                        if (!inside || !occ.free(r[0], r[1], r[2], r[3])) continue;
                        int gap = city ? 0 : margin + 1;
                        if (!houses.free(r[0] - gap, r[1] - gap, r[2] + gap, r[3] + gap)) continue;
                        int[] door = doorCell(fx, fz, facing);
                        if (L.streetAt(door[0], door[1]) == 0 && !occ.free(door[0], door[1], door[0], door[1])) continue;
                        int n = count[0]++;
                        FieldRows.Facade fac = FieldRows.FACADES[(int) (FieldNoise.hash(n, 8, 66) * FieldRows.FACADES.length)];
                        Blueprint bp = FieldTown.front(fx, L.g, fz, facing, sz[0], sz[1]);
                        int stories = city ? (FieldNoise.hash(n, 5, 63) < 0.4 ? 3 : 2) : manor ? 2 : (FieldNoise.hash(n, 5, 63) < 0.3 ? 2 : 1);
                        FieldRows.rowhouse(bp, sz[0], sz[1], stories, fac, FieldNoise.hash(n, 7, 65) < 0.4, false, n);
                        occ.take(r[0], r[1], r[2], r[3]);
                        porch(occ, fx, fz, facing, sz[0]);
                        houses.take(r[0], r[1], r[2], r[3]);
                        bps.add(bp);
                        placed = true;
                    }
                }
            }
        }
    }

    /** 성벽 안 집 곁 빈 칸에 작은 살림 (한 칸 — 집 벽에 기댐) */
    static void clutter(Layout L, Grid occ, Grid houses, List<Blueprint> bps) {
        String[][] props = {
            {"minecraft:barrel[facing=up]", "minecraft:barrel[facing=up]"}, {"minecraft:barrel[facing=up]"}, {"minecraft:hay_block[axis=y]"},
            {"minecraft:hay_block[axis=x]", "minecraft:hay_block[axis=z]"}, {"minecraft:composter[level=4]"}, {"minecraft:spruce_log[axis=x]", "minecraft:spruce_log[axis=x]"},
            {"minecraft:oak_log[axis=z]"}, {"minecraft:water_cauldron[level=3]"}, {"minecraft:decorated_pot[facing=south]"}, {"minecraft:spruce_slab[type=top]", "*pot"},
            {"minecraft:spruce_fence", "minecraft:lantern[hanging=false]"}, {"minecraft:smoker[facing=south,lit=false]"},
            {"minecraft:grindstone[face=floor,facing=north]"}, {"minecraft:bee_nest[facing=south,honey_level=3]"}, {"minecraft:moss_block", "minecraft:azalea"}};
        String[] pots = {"minecraft:potted_red_tulip", "minecraft:potted_poppy", "minecraft:potted_cornflower", "minecraft:potted_azure_bluet", "minecraft:potted_fern"};
        for (int gx = -LANE; gx <= LANE; gx++) {
            for (int gz = -LANE; gz <= LANE; gz++) {
                double r = Math.hypot(gx + 0.5, gz + 0.5);
                if (r < RING0 + RING0_HALF + 1 || r > LANE - LANE_HALF - 0.5) continue;
                int x = L.cx + gx;
                int z = L.cz + gz;
                if (L.inLand(x, z) || !occ.free(x, z, x, z)) continue;
                boolean wall = !houses.free(x - 1, z, x - 1, z) || !houses.free(x + 1, z, x + 1, z) || !houses.free(x, z - 1, x, z - 1) || !houses.free(x, z + 1, x, z + 1);
                if (!wall || FieldNoise.hash(x, z, 991) > 0.34) continue;
                String[] pr = props[(int) (FieldNoise.hash(x, z, 992) * props.length)];
                Blueprint b = new Blueprint(x, L.g, z, "south");
                for (int k = 0; k < pr.length; k++) {
                    String blk = pr[k].equals("*pot") ? pots[(int) (FieldNoise.hash(x, z, 993) * pots.length)] : pr[k];
                    b.set(0, 1 + k, 0, blk);
                }
                bps.add(b);
                // 이웃 칸도 비워 둠 (골목이 막히지 않게)
                occ.take(x - 1, z - 1, x + 1, z + 1);
            }
        }
    }

    // ------------------------------------------------------------------ 바깥 마을 구역

    /** 바깥 광장 넷 (큰길 × 바깥 고리길 — 둥근 돌 바닥 · 우물) · 해돋이 등대 · 물레방아 풍차 · 장인 거리 대장간 · 서리풀 약초밭 */
    static void districts(FieldTerrain t, Layout L, Grid occ, List<Blueprint> bps) {
        int g = L.g;
        for (int av : AVENUES) {
            double[] p = polar(L.outerAt(av), av);
            double[] side = polar(9, av + 90);
            double qx = L.cx + p[0] + side[0];
            double qz = L.cz + p[1] + side[1];
            if (!flat(t, L, (int) qx, (int) qz, 6)) continue;
            L.rounds.add(new double[] {qx, qz, 7.5});
            occ.take((int) qx - 8, (int) qz - 8, (int) qx + 8, (int) qz + 8);
        }
        // 해돋이 (북동 해안): 등대 — 해안에서 8칸 안쪽 땅
        for (double a = 40; a <= 70; a += 5) {
            double[] p = polar(L.coastAt(a) - 9, a);
            int x = L.cx + (int) Math.round(p[0]);
            int z = L.cz + (int) Math.round(p[1]);
            FieldTerrain.Column c = t.sample(x, z, new FieldTerrain.Column());
            if (!c.land() || c.hasWater()) continue;
            Blueprint lh = new Blueprint(x, c.ground, z, "south");
            FieldCamps.lighthouse(lh, 18);
            int[] r = FieldCity.Occ.bounds(lh);
            occ.take(r[0] - 1, r[2] - 1, r[1] + 1, r[3] + 1);
            bps.add(lh);
            break;
        }
        // 물레방아 (남서): 풍차 둘
        int mills = 0;
        for (double a = 200; a <= 255 && mills < 2; a += 6) {
            for (double r = WALL + 16; r <= WALL + 50 && mills < 2; r += 6) {
                double[] p = polar(r, a);
                int x = L.cx + (int) Math.round(p[0]);
                int z = L.cz + (int) Math.round(p[1]);
                Blueprint wm = new Blueprint(x, g, z, cardinal(a + 180));
                FieldCamps.windmill(wm);
                if (!flat(t, L, x, z, 7) || !occ.place(wm, 2)) continue;
                bps.add(wm);
                mills++;
                r += 30;
            }
        }
        // 장인 거리 (남동): 대장간 둘
        int forges = 0;
        for (double a = 120; a <= 165 && forges < 2; a += 7) {
            double[] p = polar(WALL + 14, a);
            int x = L.cx + (int) Math.round(p[0]);
            int z = L.cz + (int) Math.round(p[1]);
            Blueprint sm = new Blueprint(x, g, z, "south");
            FieldTown.smithy(sm, null);
            if (!flat(t, L, x + 5, z + 4, 7) || !occ.place(sm, 2)) continue;
            bps.add(sm);
            forges++;
            a += 14;
        }
        // 서리풀 (북서): 약초밭 (낮은 울타리 · 꽃 줄)
        int herbs = 0;
        for (double a = 285; a <= 340 && herbs < 4; a += 9) {
            double[] p = polar(WALL + 22 + (herbs % 2) * 9, a);
            int x = L.cx + (int) Math.round(p[0]);
            int z = L.cz + (int) Math.round(p[1]);
            Blueprint hb = new Blueprint(x - 4, g, z - 3, "south");
            herbBed(hb, herbs);
            if (!flat(t, L, x, z, 5) || !occ.place(hb, 1)) continue;
            bps.add(hb);
            herbs++;
        }
    }

    /** (x, z) 둘레 반지름 rad 가 마을 높이로 평평한 땅인지 */
    static boolean flat(FieldTerrain t, Layout L, int x, int z, int rad) {
        FieldTerrain.Column c = new FieldTerrain.Column();
        for (int ox = -rad; ox <= rad; ox += rad) {
            for (int oz = -rad; oz <= rad; oz += rad) {
                t.sample(x + ox, z + oz, c);
                if (!c.land() || c.hasWater() || c.ground != L.g) return false;
            }
        }
        return true;
    }

    /** 약초밭 9 × 7 (가문비 울타리 · 거름흙 줄 · 꽃 · 약초) */
    static void herbBed(Blueprint b, int seed) {
        String[] plants = {"minecraft:allium", "minecraft:azure_bluet", "minecraft:lily_of_the_valley", "minecraft:cornflower", "minecraft:fern", "minecraft:oxeye_daisy"};
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 7; z++) {
                boolean rim = x == 0 || x == 8 || z == 0 || z == 6;
                b.air(x, 1, z, x, 3, z);
                if (rim) {
                    b.set(x, 0, z, "minecraft:coarse_dirt");
                    b.set(x, 1, z, x == 4 && z == 6 ? "minecraft:air" : "minecraft:spruce_fence");
                } else if (z % 2 == 1) {
                    b.set(x, 0, z, "minecraft:farmland[moisture=7]");
                    b.set(x, 1, z, plants[(x + seed * 2 + z) % plants.length]);
                } else b.set(x, 0, z, "minecraft:dirt_path");
            }
        }
        b.set(0, 2, 0, "minecraft:lantern[hanging=false]");
    }

    /**
     * 2026-12-23 항구 길 (사용자 "항구 앞이 벽으로 막혀있거나 … 이런거는 해결해야 할"): 성벽 밖 동쪽 큰길 (항구 — FieldHarbor 는 z 가운데 줄을 따라 동쪽 바다) 둘레 half 칸 —
     * 나무 · 꽃 · 밭 · 바깥 마을 줄을 두지 않음 (길 끝에서 배다리가 보이게)
     */
    static boolean harborWay(Layout L, int x, int z, int half) {
        return x - L.cx > WALL + WALL_HALF + 2 && Math.abs(z - L.cz) <= half;
    }

    /** 빈 마당에 나무 · 꽃 (성벽 안은 드물게), 바깥 빈 땅에 밭 */
    static void greenery(Layout L, Grid occ, List<Blueprint> bps) {
        int R = GRID_R - 2;
        for (int gx = -R; gx <= R; gx += 6) {
            for (int gz = -R; gz <= R; gz += 6) {
                int x = L.cx + gx + (int) (FieldNoise.hash(gx, gz, 41) * 4) - 2;
                int z = L.cz + gz + (int) (FieldNoise.hash(gx, gz, 42) * 4) - 2;
                double r = Math.hypot(x - L.cx, z - L.cz);
                if (r < PLAZA + 4 || harborWay(L, x, z, 16)) continue;
                double roll = FieldNoise.hash(gx, gz, 43);
                boolean inside = r < WALL - 2;
                if (roll < (inside ? 0.25 : 0.5)) {
                    Blueprint tr = new Blueprint(x, L.g, z, "south");
                    FieldTown.tree(tr, (int) (FieldNoise.hash(gx, gz, 44) * 3), 4 + (int) (FieldNoise.hash(gx, gz, 45) * 2));
                    if (occ.place(tr, 0)) bps.add(tr);
                } else if (roll < (inside ? 0.45 : 0.75)) {
                    Blueprint fl = new Blueprint(x, L.g, z, "south");
                    FieldTown.flowers(fl, (int) (roll * 100));
                    if (occ.place(fl, 0)) bps.add(fl);
                }
            }
        }
        String[] crops = {"minecraft:wheat[age=7]", "minecraft:carrots[age=7]", "minecraft:potatoes[age=7]", "minecraft:beetroots[age=3]"};
        int f = 0;
        for (int i = 0; i < 36; i++) {
            double a = i * 10 + 5;
            double[] p = polar(L.outerAt(a) + 16, a);
            int fx = L.cx + (int) Math.round(p[0]) - 7;
            int fz = L.cz + (int) Math.round(p[1]) - 5;
            if (harborWay(L, fx + 6, fz + 4, 14)) continue;
            Blueprint fb = new Blueprint(fx, L.g, fz, "south");
            FieldTown.field(fb, 13, 9, crops[f % crops.length]);
            if (occ.place(fb, 1)) {
                bps.add(fb);
                f++;
            }
        }
    }

    // ------------------------------------------------------------------ 다리 (냇물을 건너는 길)

    /** 길 (서쪽 큰길 · 바깥 고리길 · 사잇길) 이 냇물을 건너는 곳에 돌 아치 다리 */
    static List<FieldBuild.Piece> bridges(FieldTerrain t, Layout L) {
        List<FieldBuild.Piece> out = new ArrayList<>();
        FieldTerrain.Column c = new FieldTerrain.Column();
        // 길 칸 가운데 물 칸이 이어진 곳 (x 또는 z 줄) 을 찾아 다리 하나씩 — 가로 · 세로 두 방향으로 훑음
        java.util.Set<Long> done = new java.util.HashSet<>();
        int R = GRID_R;
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                int x = L.cx + dx;
                int z = L.cz + dz;
                if (Math.hypot(dx, dz) < WALL + 4 || done.contains(key(x, z))) continue;
                if (L.streetAt(x, z) == 0) continue;
                t.sample(x, z, c);
                if ((c.flags & FieldTerrain.RIVER) == 0) continue;
                // 길 방향: 큰길 (동서 / 남북) · 고리길 (접선) — 칸의 각에서
                // 냇물을 가로지르는 쪽 (물기 있는 칸이 짧은 쪽 — x 또는 z) · 26칸 넘으면 놓지 않음 (냇물을 따라 길게 놓이지 않게)
                int[] spanX = wetSpan(t, c, x, z, 1, 0);
                int[] spanZ = wetSpan(t, c, x, z, 0, 1);
                boolean alongX = spanX[0] + spanX[1] <= spanZ[0] + spanZ[1];
                int sx = alongX ? 1 : 0;
                int sz = alongX ? 0 : 1;
                int lo = alongX ? spanX[0] : spanZ[0];
                int hi = alongX ? spanX[1] : spanZ[1];
                if (lo + hi > 26) continue;
                for (int k = -lo; k <= hi; k++) for (int w = -4; w <= 4; w++) done.add(key(x + sx * k + sz * w, z + sz * k + sx * w));
                double ax = x - sx * (lo + 4) + 0.5;
                double az = z - sz * (lo + 4) + 0.5;
                double bx = x + sx * (hi + 4) + 0.5;
                double bz = z + sz * (hi + 4) + 0.5;
                out.add(new FieldBuild.Bridge(new FieldTerrain.Span(new FieldPlan.Bridge("midgard_stream", "midgard_stream"), ax, az, bx, bz, L.g), t.plan().sea));
            }
        }
        return out;
    }

    /** (x, z) 에서 (sx, sz) 쪽 · 반대쪽으로 물기 있는 칸 수 */
    private static int[] wetSpan(FieldTerrain t, FieldTerrain.Column c, int x, int z, int sx, int sz) {
        int lo = 0;
        int hi = 0;
        while (lo < 40 && wet(t, c, x - sx * (lo + 1), z - sz * (lo + 1))) lo++;
        while (hi < 40 && wet(t, c, x + sx * (hi + 1), z + sz * (hi + 1))) hi++;
        return new int[] {lo, hi};
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    private static boolean wet(FieldTerrain t, FieldTerrain.Column c, int x, int z) {
        t.sample(x, z, c);
        return c.land() && ((c.flags & FieldTerrain.RIVER) != 0 || c.ground < t.plan().sea + 6);
    }
}
