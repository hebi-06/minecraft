package mmorpg.core.field;

import java.util.ArrayList;
import java.util.List;

/**
 * 불 나라 섬 — 방패 성벽 (2026-12-19 5장 「물러서지 않는 불」 · 사용자 "성벽부터 다" — claude/landmark-builds.md 3절 · claude/quest-story-ch5-7.md).
 * <ul>
 * <li>남쪽 큰 성벽: 남쪽 절벽 안쪽을 따라 도는 호 (가운데 WX, WZ · 안 반지름 RI · 두께 T · ±HALF) — 높이 약 40 (걷는 길 TOP). 바다 쪽 면은 방패 (지름 5 · 7
 * 둥근 블록 무늬 — 짙은 참나무 테 · 붉은 · 주황 · 검은 테라코타 무늬 넷 · 가운데 쇠 꼭지) 를 한 칸 내밀어 덮고, 방패 사이는 흑암 벽돌 · 마그마 · 버섯불,
 * 단마다 불씨 띠 (마그마 줄). 안쪽 면은 붉은 사암 (부벽 · 붉은 네더 벽돌 띠). 위는 걷는 길 (바다 쪽 성가퀴 · 모닥불).
 * 큰 문 동쪽 바깥 면의 한 줄 (방패 12장 자리) 은 무너진 채 — 5-6 에서 그 사람에게만 다시 채워짐 (자리표 fire_slot_NN).</li>
 * <li>큰 문 요새: 성벽 가운데 줄 위의 둥근 보루 (반지름 GR · 위 = 수르트 스토리 레이드 테라스 — 5-8). 남북으로 큰 문 굴 (너비 9 · 높이 약 20) 이 지나고,
 * 바깥 문 위에 망루 (꼭대기 = 티아가 걸터앉는 자리 — 5-9 · 자리표 tia_seat).</li>
 * <li>성벽 심장의 보루: 큰 성벽 안쪽에 붙은 둥근 보루 (b_fortia 자리 · 안 반지름 BI) — 방패로 쌓은 둥근 방 · 하늘로 뚫린 연기 구멍 · 북쪽 굴 하나 (5-5 · 5-7).
 * 가운데 싸움 원은 보스 필드 (게임 쪽 ArenaThemes fortia — 원 안만).</li>
 * <li>끝 탑 둘 · 족장의 천막 마을 ({@link #village} — 가르둔의 천막 · 술집 · 연병장 · 이동 지점 · 전사들의 천막 · 대장간).</li>
 * </ul>
 * 이 조각들은 섬 꾸밈 (FieldDecor) · 보스 영역 (FieldDomains) 뒤에 놓아 그 칸을 덮음. 좌표: 북쪽 = −z, 동쪽 = +x.
 */
public final class FieldFire {
    private FieldFire() {}

    // ------------------------------------------------------------------ 큰 성벽 · 요새 · 보루 자리

    /** 2026-12-24 섬을 옮긴 칸 (FieldPlan.moved — 처음 설계 자리 섬 (0, 4500) 에서): 아래 좌표는 처음 자리 + 이만큼 */
    static final int[] MOVED = FieldPlan.moved("shieldwall");
    /** 성벽 호의 가운데 · 안 반지름 · 두께 · 반 각 (남쪽 = +z 에서 동쪽 +) */
    public static final double WX = 0 + MOVED[0];
    public static final double WZ = 4380 + MOVED[1];
    public static final double RI = 490;
    public static final double T = 10;
    public static final double RO = RI + T;
    public static final double HALF = Math.toRadians(27);
    /** 걷는 길 (바닥 블록) 높이 */
    public static final int TOP = 124;
    /** 큰 문 요새 (위 = 테라스) */
    public static final double GX = WX;
    public static final double GZ = WZ + RI + T / 2;
    public static final int GR = 46;
    /** 큰 문 굴 바닥 · 반 너비 · 아치 꼭대기 */
    static final int GATE_FLOOR = 85;
    static final int GATE_HALF = 4;
    static final int GATE_TOP = 105;
    /** 성지 보루 (b_fortia 자리 둘레): 안 반지름 · 바깥 반지름 · 높이 */
    static final int BI = 26;
    static final int BO = 30;
    static final int BH = 24;
    /** 끝 탑 반지름 */
    static final double TR = 8.5;
    /** 무너진 줄: 바깥 면 방패 줄 1 (가운데 높이 100), 호 좌표 s 가 이 범위인 방패 열둘 */
    static final double BROKEN_S0 = 58;
    static final int BROKEN_N = 12;

    static final String[] TERRA = {"minecraft:red_terracotta", "minecraft:orange_terracotta", "minecraft:black_terracotta"};

    static double h(long a, long b, int salt) {
        return FieldNoise.hash(a, b, salt);
    }

    /** 끝 탑 가운데 (side −1 서 · +1 동) */
    static double[] towerAt(int side) {
        double a = side * HALF;
        return new double[] {WX + (RI + T / 2) * Math.sin(a), WZ + (RI + T / 2) * Math.cos(a)};
    }

    static boolean inTower(double x, double z) {
        for (int side : new int[] {-1, 1}) {
            double[] c = towerAt(side);
            if (Math.hypot(x - c[0], z - c[1]) <= TR) return true;
        }
        return false;
    }

    static boolean inFortress(double x, double z) {
        return Math.hypot(x - GX, z - GZ) <= GR;
    }

    // ------------------------------------------------------------------ 방패 무늬 (면 좌표 s · y)

    /** 방패 줄 가운데 높이 (아래에서 위로) */
    static final int[] ROWS = {92, 100, 108, 116};

    /**
     * 면 (호 좌표 s · 높이 y) 의 방패 블록 (없으면 null). 줄 k 마다 8칸 간격 (홀수 줄은 4칸 밀림), 방패마다 지름 7 (70%) · 5, 무늬 넷 (반 · 넷으로 · 고리 ·
     * 갈매기) · 색 둘 (붉은 · 주황 · 검은 테라코타 가운데), 테 = 짙은 참나무, 가운데 꼭지 = 쇠 (다섯에 하나는 금). broken 이면 무너진 줄은 비움.
     */
    static String shield(double s, int y, int salt, boolean broken) {
        int k = (int) Math.round((y - ROWS[0]) / 8.0);
        if (k < 0 || k >= ROWS.length) return null;
        double off = (k % 2 == 1 ? 4 : 0) + 2;
        long m = Math.round((s - off) / 8.0);
        double sc = m * 8 + off;
        double dx = s - sc;
        double dy = y - ROWS[k];
        if (broken && isBroken(k, sc)) return null;
        double q = h(m * 7 + k, salt, 4401);
        double R = q < 0.3 ? 2.6 : 3.55;
        double r = Math.hypot(dx, dy);
        if (r > R) return null;
        if (r > R - (R > 3 ? 1.1 : 0.95)) return h(Math.round(s * 3), y, 4402) < 0.7 ? "minecraft:dark_oak_planks" : "minecraft:stripped_dark_oak_log[axis=y]";
        // 꼭지 (큰 방패만 — 2026-12-19 CI 사진: 흰 쇠 꼭지 둘레가 둥근 무늬면 눈처럼 보여 고리 무늬를 빼고 꼭지는 어둡게 · 다섯에 하나 금)
        if (R > 3 && r < 0.75) return h(m, k + salt, 4403) < 0.2 ? "minecraft:gold_block" : "minecraft:polished_deepslate";
        int ca = (int) (h(m, k * 13 + salt, 4404) * 3);
        int cb = (ca + 1 + (int) (h(m, k * 17 + salt, 4405) * 2)) % 3;
        String A = TERRA[ca];
        String B = TERRA[cb];
        int kind = (int) (h(m * 3 + 1, k + salt, 4406) * 4);
        return switch (kind) {
            case 0 -> dx < 0 ? A : B;
            case 1 -> (dx < 0) == (dy < 0) ? A : B;
            case 2 -> Math.abs(dy) < 0.9 ? B : A;
            default -> Math.abs(Math.abs(dx) - (dy + 1.2)) < 0.9 ? B : A;
        };
    }

    /** 무너진 줄 방패의 한 칸 (세계 x · y · z · 블록) */
    public record Cell(int x, int y, int z, String block) {}

    /** 무너진 줄 방패 수 */
    public static int brokenCount() {
        return BROKEN_N;
    }

    /**
     * 2026-12-19 5-6 「삼켜진 방패」: 무너진 줄의 방패 i (0 ~ BROKEN_N − 1 — 서쪽부터) 를 다시 채울 블록 (바다 쪽으로 내민 한 겹 — 세계에서는 빈 칸). 게임은 그 사람에게만
     * 표시 블록으로 보임 (FireShields). 자리표 fire_slot_NN 과 같은 가운데
     */
    public static List<Cell> brokenShield(int i) {
        long m0 = (long) Math.ceil((BROKEN_S0 - 6) / 8.0);
        long m = m0 + i;
        double sc = m * 8 + 6;
        double a = sc / RO;
        int cx = (int) Math.floor(WX + (RO + 0.5) * Math.sin(a));
        int cz = (int) Math.floor(WZ + (RO + 0.5) * Math.cos(a));
        List<Cell> out = new ArrayList<>();
        for (int x = cx - 6; x <= cx + 6; x++) {
            for (int z = cz - 6; z <= cz + 6; z++) {
                double px = x + 0.5;
                double pz = z + 0.5;
                if (inFortress(px, pz) || inTower(px, pz)) continue;
                double th = Math.atan2(px - WX, pz - WZ);
                double d = Math.hypot(px - WX, pz - WZ) - RI;
                if (Math.abs(th) > HALF || d < T || d >= T + 1) continue;
                double s = th * RO;
                if (Math.round((s - 6) / 8.0) != m) continue;
                for (int y = ROWS[1] - 5; y <= ROWS[1] + 5; y++) {
                    String b = shield(s, y, 11, false);
                    if (b != null) out.add(new Cell(x, y, z, b));
                }
            }
        }
        return out;
    }

    /** 무너진 줄의 방패인지 (줄 1 · 큰 문 동쪽 s ∈ [BROKEN_S0, BROKEN_S0 + 8 × BROKEN_N)) */
    static boolean isBroken(int k, double sc) {
        return k == 1 && sc >= BROKEN_S0 && sc < BROKEN_S0 + 8 * BROKEN_N;
    }

    /** 바깥 면 (방패 사이 · 받침 · 불씨 띠) */
    static String face(double s, int y, int x, int z, boolean brokenRow) {
        if (y <= 88) return h(x, y * 31L + z, 4410) < 0.35 ? "minecraft:polished_basalt[axis=y]" : "minecraft:basalt[axis=y]";
        if (brokenRow && y >= 96 && y <= 104) {
            double q = h(x, y * 31L + z, 4411);
            return q < 0.4 ? "minecraft:cracked_polished_blackstone_bricks" : q < 0.7 ? "minecraft:blackstone" : q < 0.85 ? "minecraft:magma_block" : "minecraft:gilded_blackstone";
        }
        if (y == 96 || y == 104 || y == 112 || y == 120) return Math.floorMod(Math.round(s), 6) == 0 ? "minecraft:shroomlight" : "minecraft:magma_block";
        double q = h(x, y * 31L + z, 4412);
        if (q < 0.03) return "minecraft:magma_block";
        if (q < 0.045) return "minecraft:shroomlight";
        if (q < 0.2) return "minecraft:cracked_polished_blackstone_bricks";
        if (q < 0.3) return "minecraft:blackstone";
        return "minecraft:polished_blackstone_bricks";
    }

    /** 안쪽 면 (마을 쪽): 붉은 사암 · 붉은 네더 벽돌 띠 */
    static String inner(int y, int x, int z) {
        if (y <= 88) return "minecraft:polished_blackstone_bricks";
        if (y == 100 || y == 116) return "minecraft:red_nether_bricks";
        if (y == 101 || y == 117) return "minecraft:nether_bricks";
        double q = h(x, y * 31L + z, 4420);
        return q < 0.55 ? "minecraft:smooth_red_sandstone" : q < 0.85 ? "minecraft:cut_red_sandstone" : "minecraft:red_sandstone";
    }

    // ------------------------------------------------------------------ 짓기

    /** 불 나라 섬의 성벽 · 요새 · 보루 · 끝 탑 (field.json landmark fire_wall 이 있을 때) */
    public static void build(FieldTerrain t, List<FieldBuild.Piece> pieces, List<Blueprint.Mark> marks) {
        FieldPlan.Site wall = t.plan().site("fire_wall");
        if (wall == null) return;
        pieces.add(new Wall());
        pieces.add(new Fortress());
        for (int side : new int[] {-1, 1}) pieces.add(new Tower(towerAt(side)));
        FieldPlan.Site sanc = t.plan().site("b_fortia");
        if (sanc != null) {
            int sg = FieldCamps.plotY(t, sanc.id(), t.plan().sea + 3);
            pieces.add(new Bastion(sanc.x(), sanc.z(), sg));
            // 5-7 꺼지지 않는 불씨: 성지의 직업 교관 (북쪽 굴 안 동쪽 — 들어오는 길을 봄)
            marks.add(new Blueprint.Mark("job_fire", sanc.x() + 4.5, sg + 1, sanc.z() - 19.5, "west"));
        }
        List<Blueprint> bps = new ArrayList<>();
        Blueprint turret = new Blueprint((int) Math.floor(GX), 0, (int) Math.floor(GZ), "south");
        gateTurret(turret);
        bps.add(turret);
        // 테라스로 오르내림 발판 (요새 북쪽 굴 어귀 동쪽 — 땅 ↔ 테라스 북쪽 가장자리)
        Blueprint lifts = new Blueprint((int) Math.floor(GX), 0, (int) Math.floor(GZ), "south");
        liftPad(lifts, 13, GATE_FLOOR, -GR - 4, true);
        liftPad(lifts, 13, TOP, -42, false);
        bps.add(lifts);
        for (Blueprint b : bps) {
            pieces.add(b.piece("fire_wall"));
            marks.addAll(b.marks());
        }
        // 무너진 줄의 방패 자리 열둘 (5-6 — 게임이 그 사람에게만 방패를 채움) · 테라스 가운데 (5-8 수르트) · 큰 문 굴 양 끝
        long m0 = (long) Math.ceil((BROKEN_S0 - 6) / 8.0);
        for (int i = 0; i < BROKEN_N; i++) {
            double sc = (m0 + i) * 8 + 6; // 줄 1 의 방패 가운데 = 8m + 4 + 2
            double a = sc / RO;
            double rr = RO + 0.5;
            marks.add(new Blueprint.Mark(String.format("fire_slot_%02d", i + 1), WX + rr * Math.sin(a), ROWS[1], WZ + rr * Math.cos(a), "south"));
        }
        marks.add(new Blueprint.Mark("surtr_terrace", GX, TOP + 1, GZ, "south"));
        marks.add(new Blueprint.Mark("fire_gate_in", GX, GATE_FLOOR + 1, GZ - GR - 2, "north"));
        marks.add(new Blueprint.Mark("fire_gate_out", GX, GATE_FLOOR + 1, GZ + GR + 2, "south"));
    }

    /** 오르내림 발판 (금 누름판 · 3 × 3 받침 · 네 귀 등불) — 자리표 lift_fire_a (아래) · lift_fire_b (테라스) */
    static void liftPad(Blueprint b, int x, int y, int z, boolean low) {
        b.fill(x - 1, y, z - 1, x + 1, y, z + 1, "minecraft:chiseled_polished_blackstone");
        b.air(x - 1, y + 1, z - 1, x + 1, y + 3, z + 1);
        b.set(x, y, z, "minecraft:gold_block");
        b.set(x, y + 1, z, "minecraft:light_weighted_pressure_plate");
        for (int[] c : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) b.set(x + c[0], y + 1, z + c[1], "minecraft:polished_blackstone_wall");
        for (int[] c : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) b.set(x + c[0], y + 2, z + c[1], "minecraft:lantern[hanging=false]");
        b.mark(low ? "lift_fire_a" : "lift_fire_b", x + 0.5, y + 1, z + 0.5, "north");
    }

    /** 큰 성벽 (요새 · 끝 탑 자리는 그것들이 덮음) */
    static final class Wall implements FieldBuild.Piece {
        @Override
        public int minX() {
            return (int) Math.floor(WX - RO * Math.sin(HALF) - TR - 4);
        }

        @Override
        public int maxX() {
            return (int) Math.ceil(WX + RO * Math.sin(HALF) + TR + 4);
        }

        @Override
        public int minZ() {
            return (int) Math.floor(WZ + (RI - 3) * Math.cos(HALF) - 4);
        }

        @Override
        public int maxZ() {
            return (int) Math.ceil(WZ + RO + 3);
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column g, FieldBuild.Out out) {
            double px = x + 0.5;
            double pz = z + 0.5;
            if (inFortress(px, pz) || inTower(px, pz)) return;
            double dx = px - WX;
            double dz = pz - WZ;
            double r = Math.hypot(dx, dz);
            double th = Math.atan2(dx, dz);
            if (Math.abs(th) > HALF) return;
            double d = r - RI;
            double s = th * RO;
            int base = Math.min(g.ground, GATE_FLOOR) - 4;
            // 안쪽 부벽 (24칸마다 · 3칸 너비 · 2칸 내밂)
            if (d >= -2 && d < 0) {
                if (Math.floorMod((long) Math.floor(s), 24) < 3) {
                    for (int y = base; y <= TOP - 6; y++) out.set(y, inner(y, x, z));
                    out.set(TOP - 5, "minecraft:red_sandstone_stairs[facing=" + facingOut(dx, dz, true) + ",half=bottom]");
                }
                return;
            }
            if (d < 0 || d >= T + 1) return;
            if (d >= T) {
                // 내민 방패 (바다 쪽)
                for (int y = 89; y <= TOP - 5; y++) {
                    String b = shield(s, y, 11, true);
                    if (b != null) out.set(y, b);
                }
                return;
            }
            boolean outer = d >= T - 1;
            boolean innerFace = d < 1;
            boolean brokenRow = outer && s >= BROKEN_S0 - 4 && s < BROKEN_S0 + 8 * BROKEN_N;
            for (int y = base; y < TOP; y++) {
                String b = outer ? face(s, y, x, z, brokenRow) : innerFace ? inner(y, x, z) : (y % 9 == 0 ? "minecraft:basalt[axis=y]" : "minecraft:blackstone");
                out.set(y, b);
            }
            // 걷는 길 (가운데 붉은 줄 · 16칸마다 가로줄)
            boolean mid = Math.abs(d - T / 2) < 0.6;
            boolean cross = Math.floorMod((long) Math.floor(s), 16) == 0;
            out.set(TOP, mid || cross ? "minecraft:red_nether_bricks" : h(x, z, 4430) < 0.2 ? "minecraft:cracked_polished_blackstone_bricks" : "minecraft:polished_blackstone_bricks");
            if (outer) {
                // 바다 쪽 성가퀴 (2칸 둘 · 1칸 비움) · 32칸마다 모닥불
                boolean merlon = Math.floorMod((long) Math.floor(s), 4) < 2;
                if (merlon) {
                    out.set(TOP + 1, "minecraft:polished_blackstone_bricks");
                    out.set(TOP + 2, "minecraft:polished_blackstone_bricks");
                    out.set(TOP + 3, Math.floorMod((long) Math.floor(s), 32) == 0 ? "minecraft:campfire[lit=true,signal_fire=false]" : "minecraft:air");
                } else {
                    out.set(TOP + 1, "minecraft:polished_blackstone_brick_slab[type=bottom]");
                    out.set(TOP + 2, "minecraft:air");
                    out.set(TOP + 3, "minecraft:air");
                }
            } else if (innerFace) {
                out.set(TOP + 1, "minecraft:red_sandstone_wall");
                out.set(TOP + 2, Math.floorMod((long) Math.floor(s), 16) == 8 ? "minecraft:lantern[hanging=false]" : "minecraft:air");
                out.set(TOP + 3, "minecraft:air");
            } else {
                for (int y = TOP + 1; y <= TOP + 4; y++) out.set(y, "minecraft:air");
            }
        }
    }

    /** 바깥 (inward false) · 안쪽 (true) 을 보는 쪽 — 네 방향 가운데 가까운 것 */
    static String facingOut(double dx, double dz, boolean inward) {
        double ax = inward ? -dx : dx;
        double az = inward ? -dz : dz;
        if (Math.abs(ax) > Math.abs(az)) return ax > 0 ? "east" : "west";
        return az > 0 ? "south" : "north";
    }

    /** 큰 문 요새 (둥근 보루 — 위 테라스 · 남북 굴 · 아치 · 내리닫이 쇠창살) */
    static final class Fortress implements FieldBuild.Piece {
        @Override
        public int minX() {
            return (int) Math.floor(GX - GR - 2);
        }

        @Override
        public int maxX() {
            return (int) Math.ceil(GX + GR + 2);
        }

        @Override
        public int minZ() {
            return (int) Math.floor(GZ - GR - 2);
        }

        @Override
        public int maxZ() {
            return (int) Math.ceil(GZ + GR + 2);
        }

        /** 굴 천장 높이 (아치 — 가운데 GATE_TOP) */
        static int ceil(int ax) {
            return GATE_TOP - (ax * ax) / 6;
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column g, FieldBuild.Out out) {
            double px = x + 0.5;
            double pz = z + 0.5;
            double dx = px - GX;
            double dz = pz - GZ;
            double d = Math.hypot(dx, dz);
            if (d > GR + 1) return;
            double a = Math.atan2(dx, dz);
            double s = a * GR;
            int ax = Math.abs(x - (int) Math.floor(GX));
            boolean tunnel = ax <= GATE_HALF;
            if (d >= GR) {
                // 내민 방패 (요새 둘레 — 굴 어귀는 비움)
                if (tunnel || ax <= GATE_HALF + 1) return;
                for (int y = 89; y <= TOP - 5; y++) {
                    String b = shield(s, y, 23, false);
                    if (b != null) out.set(y, b);
                }
                return;
            }
            int base = Math.min(g.ground, GATE_FLOOR) - 4;
            boolean outer = d >= GR - 1;
            for (int y = base; y < TOP; y++) {
                String b = outer ? face(s, y, x, z, false) : (y % 7 == 0 ? "minecraft:basalt[axis=y]" : "minecraft:blackstone");
                out.set(y, b);
            }
            // 테라스 바닥: 가운데 금 섞인 흑암 · 고리 셋 (붉은 네더 벽돌) · 바퀴살 여덟
            double deg = Math.toDegrees(a);
            boolean ring = Math.abs(d - 12) < 0.6 || Math.abs(d - 24) < 0.6 || Math.abs(d - 36) < 0.6;
            boolean spoke = d > 4 && d < GR - 2 && Math.abs(Math.IEEEremainder(deg, 45)) * Math.PI / 180 * d < 0.6;
            String floor = d < 2.5 ? "minecraft:gilded_blackstone" : ring || spoke ? "minecraft:red_nether_bricks"
                    : h(x, z, 4440) < 0.18 ? "minecraft:cracked_polished_blackstone_bricks" : "minecraft:polished_blackstone_bricks";
            out.set(TOP, floor);
            if (outer) {
                boolean merlon = Math.floorMod((long) Math.floor(s), 4) < 2;
                out.set(TOP + 1, merlon ? "minecraft:polished_blackstone_bricks" : "minecraft:polished_blackstone_brick_slab[type=bottom]");
                out.set(TOP + 2, merlon ? "minecraft:polished_blackstone_bricks" : "minecraft:air");
                out.set(TOP + 3, merlon && Math.floorMod((long) Math.floor(s), 24) == 0 ? "minecraft:campfire[lit=true,signal_fire=false]" : "minecraft:air");
            } else {
                for (int y = TOP + 1; y <= TOP + 5; y++) out.set(y, "minecraft:air");
            }
            // 남북 굴 (바닥 붉은 사암 · 아치 천장 · 매단 등불 · 어귀 아치 테 · 내리닫이 쇠창살)
            if (tunnel) {
                int c = ceil(ax);
                out.set(GATE_FLOOR, ax == 0 ? "minecraft:chiseled_red_sandstone" : ax <= 2 ? "minecraft:cut_red_sandstone" : "minecraft:smooth_red_sandstone");
                for (int y = GATE_FLOOR + 1; y <= c; y++) out.set(y, "minecraft:air");
                out.set(c + 1, ax == 0 ? "minecraft:chiseled_polished_blackstone" : "minecraft:polished_blackstone_bricks");
                if (ax == 2 && Math.floorMod(z, 8) == 0 && d < GR - 4) out.set(c, "minecraft:lantern[hanging=true]");
                if (d >= GR - 2.5) {
                    // 어귀: 쇠창살 이빨 (반쯤 올린 내리닫이)
                    if (Math.floorMod(x, 2) == 0) {
                        out.set(c, "minecraft:iron_bars");
                        out.set(c - 1, "minecraft:iron_bars");
                    }
                    out.set(c + 1, ax == 0 ? "minecraft:gilded_blackstone" : "minecraft:red_nether_bricks");
                    out.set(c + 2, "minecraft:red_nether_bricks");
                }
                return;
            }
            if (ax == GATE_HALF + 1 && d >= GR - 2.5) {
                // 어귀 양옆 기둥 (붉은 네더 벽돌 · 위 금 섞인 흑암)
                for (int y = GATE_FLOOR; y <= ceil(GATE_HALF) + 2; y++) out.set(y, y == ceil(GATE_HALF) + 2 ? "minecraft:gilded_blackstone" : "minecraft:red_nether_bricks");
            }
            if (ax == GATE_HALF + 1 && d < GR - 2.5 && Math.floorMod(z, 8) == 4) {
                // 굴 벽 불씨 (마그마 · 버섯불)
                out.set(GATE_FLOOR + 4, "minecraft:shroomlight");
            }
        }
    }

    /** 바깥 문 위 망루 (꼭대기 = 티아가 걸터앉는 자리 — 5-9): 설계 (0, 0) = 요새 가운데 */
    static void gateTurret(Blueprint b) {
        int zc = GR + 3;
        for (int x = -4; x <= 4; x++) {
            for (int z = zc - 4; z <= zc + 4; z++) {
                double r = Math.hypot(x, z - zc);
                if (r > 4.2) continue;
                // 받침 (내민 까치발) · 몸 · 꼭대기 성가퀴
                if (r > 3.2) {
                    b.fill(x, GATE_TOP + 4, z, x, TOP + 13, z, Math.floorMod(x + z, 5) == 0 ? "minecraft:cracked_polished_blackstone_bricks" : "minecraft:polished_blackstone_bricks");
                    if (Math.floorMod(x + z, 2) == 0) b.set(x, TOP + 14, z, "minecraft:polished_blackstone_bricks");
                } else {
                    b.fill(x, GATE_TOP + 4, z, x, TOP + 12, z, "minecraft:blackstone");
                    b.set(x, TOP + 13, z, r < 1 ? "minecraft:magma_block" : "minecraft:polished_blackstone_bricks");
                    b.set(x, TOP + 14, z, "minecraft:air");
                }
                if (r > 2.2) b.set(x, GATE_TOP + 3, z, "minecraft:polished_blackstone_brick_stairs[facing=" + (Math.abs(x) > Math.abs(z - zc) ? (x > 0 ? "west" : "east") : (z > zc ? "north" : "south")) + ",half=top]");
            }
        }
        // 망루 바깥 (바다 쪽) 면에 큰 방패 하나 · 불씨 띠
        for (int y = TOP - 4; y <= TOP + 4; y++) {
            for (int x = -4; x <= 4; x++) {
                double r = Math.hypot(x, y - TOP);
                if (r > 4.3) continue;
                b.set(x, y, zc + 5, r > 3.4 ? "minecraft:dark_oak_planks" : r < 0.9 ? "minecraft:gold_block" : Math.abs(x) < 1 || Math.abs(y - TOP) < 1 ? "minecraft:black_terracotta" : "minecraft:red_terracotta");
            }
        }
        for (int x = -3; x <= 3; x++) b.set(x, TOP + 9, zc - 4, "minecraft:magma_block");
        b.set(0, TOP + 14, zc, "minecraft:campfire[lit=true,signal_fire=true]");
        // 티아의 자리: 망루 꼭대기 북쪽 끝 (테라스를 봄)
        b.mark("tia_seat", 0.5, TOP + 14, zc - 3 + 0.5, "north");
    }

    /** 끝 탑 (성벽 두 끝): 둥근 탑 · 불씨 띠 · 성가퀴 · 꼭대기 불 그릇 */
    static final class Tower implements FieldBuild.Piece {
        final double cx;
        final double cz;

        Tower(double[] c) {
            cx = c[0];
            cz = c[1];
        }

        @Override
        public int minX() {
            return (int) Math.floor(cx - TR - 1);
        }

        @Override
        public int maxX() {
            return (int) Math.ceil(cx + TR + 1);
        }

        @Override
        public int minZ() {
            return (int) Math.floor(cz - TR - 1);
        }

        @Override
        public int maxZ() {
            return (int) Math.ceil(cz + TR + 1);
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column g, FieldBuild.Out out) {
            double d = Math.hypot(x + 0.5 - cx, z + 0.5 - cz);
            if (d > TR) return;
            int base = g.ground - 4;
            int top = TOP + 8;
            boolean rim = d > TR - 1;
            double s = Math.atan2(x + 0.5 - cx, z + 0.5 - cz) * TR;
            for (int y = base; y < top; y++) out.set(y, rim ? face(s, y, x, z, false) : "minecraft:blackstone");
            out.set(top, d < 2 ? "minecraft:magma_block" : "minecraft:polished_blackstone_bricks");
            if (rim) {
                boolean merlon = Math.floorMod((long) Math.floor(s), 3) < 2;
                out.set(top + 1, merlon ? "minecraft:polished_blackstone_bricks" : "minecraft:polished_blackstone_brick_slab[type=bottom]");
                out.set(top + 2, merlon ? "minecraft:polished_blackstone_brick_wall" : "minecraft:air");
            } else if (d < 2) {
                out.set(top + 1, "minecraft:campfire[lit=true,signal_fire=true]");
            } else {
                out.set(top + 1, "minecraft:air");
                out.set(top + 2, "minecraft:air");
            }
        }
    }

    /**
     * 성벽 심장의 보루 (b_fortia 자리 둘레): 둥근 벽 (BI ~ BO · 높이 BH) — 안쪽 면은 방패, 꼭대기 안쪽으로 내민 턱 (연기 구멍 테) · 성가퀴. 북쪽 굴 하나.
     * 방 (싸움 원 밖 ~ 벽) 바닥은 흑암 벽돌 · 붉은 사암 바퀴살, 벽 앞에 모닥불 기둥 여덟 · 방패 더미 · 매단 사슬 등불. 싸움 원 (반지름 16 안) 은 비워 둠 (보스 필드).
     */
    static final class Bastion implements FieldBuild.Piece {
        final double cx;
        final double cz;
        final int g;

        Bastion(double x, double z, int g) {
            cx = x;
            cz = z;
            this.g = g;
        }

        @Override
        public int minX() {
            return (int) Math.floor(cx - BO - 2);
        }

        @Override
        public int maxX() {
            return (int) Math.ceil(cx + BO + 2);
        }

        @Override
        public int minZ() {
            return (int) Math.floor(cz - BO - 2);
        }

        @Override
        public int maxZ() {
            return (int) Math.ceil(cz + BO + 2);
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            double dx = x + 0.5 - cx;
            double dz = z + 0.5 - cz;
            double d = Math.hypot(dx, dz);
            if (d > BO + 0.5) return;
            double a = Math.atan2(dx, dz);
            double deg = Math.toDegrees(a);
            // 북쪽 굴 (−z · 너비 3 · 높이 5)
            boolean door = dz < 0 && Math.abs(dx) <= 1.6;
            int top = g + BH;
            if (d < BI) {
                // 방: 싸움 원 (16) 밖 바닥 · 위는 비움 (원 안은 게임 쪽 신전이 놓음)
                if (d <= 15.5) return;
                for (int y = g + 1; y <= top + 2; y++) out.set(y, "minecraft:air");
                boolean spoke = Math.abs(Math.IEEEremainder(deg, 30)) * Math.PI / 180 * d < 0.7;
                out.set(g, spoke ? "minecraft:cut_red_sandstone" : h(x, z, 4450) < 0.25 ? "minecraft:cracked_polished_blackstone_bricks" : "minecraft:polished_blackstone_bricks");
                if (d >= BI - 2) {
                    // 연기 구멍 테 (안으로 내민 턱) · 그 아래 매단 등불
                    out.set(top - 1, "minecraft:polished_blackstone_bricks");
                    out.set(top, "minecraft:polished_blackstone_brick_slab[type=bottom]");
                    if (Math.abs(Math.IEEEremainder(deg, 45)) * Math.PI / 180 * d < 0.6 && d < BI - 1) {
                        for (int y = top - 5; y <= top - 2; y++) out.set(y, "minecraft:iron_chain[axis=y]");
                        out.set(top - 6, "minecraft:lantern[hanging=true]");
                    }
                }
                // 벽 앞 모닥불 기둥 여덟 (22.5° 어긋나게 — 굴 자리 빼고) · 방패 더미
                double pa = Math.IEEEremainder(deg - 22.5, 45);
                if (Math.abs(d - 23) < 0.8 && Math.abs(pa) * Math.PI / 180 * d < 0.8 && !(dz < 0 && Math.abs(dx) < 5)) {
                    for (int y = g + 1; y <= g + 4; y++) out.set(y, "minecraft:cut_red_sandstone");
                    out.set(g + 5, "minecraft:chiseled_red_sandstone");
                    out.set(g + 6, "minecraft:campfire[lit=true,signal_fire=false]");
                } else if (Math.abs(d - 21.5) < 1 && h(x, z, 4451) < 0.09 && !(dz < 0 && Math.abs(dx) < 4)) {
                    out.set(g + 1, h(x, z, 4452) < 0.5 ? "minecraft:dark_oak_slab[type=bottom]" : "minecraft:spruce_trapdoor[facing=north,half=bottom,open=false]");
                }
                return;
            }
            // 벽
            boolean innerFace = d < BI + 1;
            boolean outerFace = d >= BO - 1;
            double s = a * BI;
            for (int y = g - 4; y <= top; y++) {
                String b;
                if (innerFace) {
                    String sh = y > g + 1 && y < top - 2 ? shieldIn(s, y - g) : null;
                    b = sh != null ? sh : (y - g == 6 || y - g == 14) ? "minecraft:magma_block" : h(x, y * 31L + z, 4453) < 0.2 ? "minecraft:cracked_polished_blackstone_bricks" : "minecraft:polished_blackstone_bricks";
                } else if (outerFace) {
                    b = inner(y - g + 85, x, z);
                } else {
                    b = "minecraft:blackstone";
                }
                out.set(y, b);
            }
            if (outerFace) {
                boolean merlon = Math.floorMod((long) Math.floor(a * BO), 4) < 2;
                out.set(top + 1, merlon ? "minecraft:red_sandstone" : "minecraft:red_sandstone_slab[type=bottom]");
                out.set(top + 2, merlon ? "minecraft:red_sandstone_wall" : "minecraft:air");
            } else {
                out.set(top + 1, "minecraft:air");
            }
            if (door) {
                // 굴: 바닥 붉은 사암 · 높이 5 · 어귀 아치 (붉은 네더 벽돌 · 가운데 금 섞인 흑암)
                out.set(g, "minecraft:cut_red_sandstone");
                for (int y = g + 1; y <= g + 5; y++) out.set(y, "minecraft:air");
                out.set(g + 6, Math.abs(dx) < 0.6 ? "minecraft:gilded_blackstone" : "minecraft:red_nether_bricks");
                if (d >= BO - 1.5) out.set(g + 5, Math.abs(dx) < 0.6 ? "minecraft:air" : "minecraft:red_nether_brick_slab[type=top]");
            }
        }

        /** 방 안쪽 면 방패 (지름 5 — 줄 셋, 높이 g + 4 · 10 · 16) */
        static String shieldIn(double s, int dy) {
            int[] rows = {4, 10, 16};
            int k = -1;
            for (int i = 0; i < rows.length; i++) if (Math.abs(dy - rows[i]) <= 2) k = i;
            if (k < 0) return null;
            double off = k % 2 == 1 ? 3 : 0;
            long m = Math.round((s - off) / 6.0);
            double sc = m * 6 + off;
            double ddx = s - sc;
            double ddy = dy - rows[k];
            double r = Math.hypot(ddx, ddy);
            if (r > 2.6) return null;
            if (r > 1.7) return "minecraft:dark_oak_planks";
            if (r < 0.7) return "minecraft:iron_block";
            int c = (int) (h(m, k, 4455) * 3);
            return (ddx < 0) == (ddy < 0) ? TERRA[c] : TERRA[(c + 1) % 3];
        }
    }

    // ------------------------------------------------------------------ 족장의 천막 마을

    /**
     * 족장의 천막 마을 (camp fire_village — 가운데 x, z · 바닥 g): 큰 광장 (붉은 사암 · 가운데 화톳불) · 가르둔의 천막 (남쪽 · 둥근 가죽 천막 지름 25 · 높이 16 ·
     * 앞에 방패를 꽂은 장대 줄) · 술집 (서쪽 · 긴 나무 집 · 뿔 장식 · 긴 탁자 · 술통) · 연병장 (동쪽 · 모래 마당 · 허수아비 · 큰 북) · 이동 지점 (북쪽) ·
     * 전사들의 작은 천막 여섯 · 대장간 · 고기 굽는 화덕. NPC: 23 가르둔 · 24 티아 · 25 술집 주인 · 26 교관 전사.
     */
    static void village(List<Blueprint> bps, int x, int g, int z) {
        Blueprint sq = new Blueprint(x, g, z, "south");
        for (int dx = -13; dx <= 13; dx++) {
            for (int dz = -13; dz <= 13; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > 13.4) continue;
                sq.air(dx, 1, dz, dx, 5, dz);
                sq.set(dx, 0, dz, r > 12.4 ? "minecraft:polished_blackstone_bricks" : Math.abs(r - 7) < 0.6 ? "minecraft:red_nether_bricks"
                        : "minecraft:smooth_red_sandstone|minecraft:cut_red_sandstone|minecraft:smooth_red_sandstone|minecraft:red_sandstone");
            }
        }
        // 가운데 화톳불 (흑암 테 · 모닥불 넷)
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (Math.abs(dx) == 2 || Math.abs(dz) == 2) sq.set(dx, 1, dz, "minecraft:polished_blackstone_slab[type=bottom]");
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) sq.set(dx, 0, dz, "minecraft:magma_block");
        sq.set(0, 1, 0, "minecraft:campfire[lit=true,signal_fire=true]");
        for (int[] p : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) sq.set(p[0], 1, p[1], "minecraft:campfire[lit=true,signal_fire=false]");
        bps.add(sq);
        // 이동 지점 (광장 북쪽)
        Blueprint way = new Blueprint(x, g, z - 10, "south");
        FieldTown.waystone(way, "waystone_fire");
        bps.add(way);
        // 가르둔의 천막 (광장 남쪽 — 입구 북쪽)
        Blueprint tent = new Blueprint(x, g, z + 28, "south");
        chiefTent(tent);
        bps.add(tent);
        // 방패 장대 줄 (천막 입구에서 광장까지)
        Blueprint poles = new Blueprint(x, g, z, "south");
        for (int dz = 15; dz <= 22; dz += 3) {
            for (int dx : new int[] {-4, 4}) {
                poles.fill(dx, 1, dz, dx, 3, dz, "minecraft:dark_oak_fence");
                poles.set(dx, 4, dz, "minecraft:" + (dz % 2 == 0 ? "red" : "black") + "_banner[rotation=" + (dx < 0 ? 4 : 12) + "]");
                poles.set(dx + (dx < 0 ? 1 : -1), 2, dz, "minecraft:" + (dz % 6 == 0 ? "orange" : "red") + "_wall_banner[facing=" + (dx < 0 ? "east" : "west") + "]");
            }
            poles.fill(-3, 0, dz, 3, 0, dz, "minecraft:polished_blackstone_bricks");
        }
        bps.add(poles);
        // 술집 「뿔잔의 집」 (서쪽 — 앞 박공이 동쪽 광장 · 2026-12-19 2판: 상자 집 → 바이킹 긴 집)
        Blueprint tavern = FieldTown.front(x - 17, g, z + 1, "east", TW, TD);
        tavern(tavern);
        bps.add(tavern);
        // 연병장 (동쪽)
        Blueprint drill = new Blueprint(x + 17, g, z - 9, "south");
        drillGround(drill);
        bps.add(drill);
        // 대장간 (북서)
        Blueprint smith = FieldTown.front(x - 22, g, z - 16, "south", 11, 9);
        FieldTown.smithy(smith, null);
        bps.add(smith);
        // 전사들의 작은 천막 여섯 · 고기 굽는 화덕 둘
        int[][] tents = {{-36, -26}, {-38, 14}, {-30, 30}, {32, 26}, {40, 8}, {30, -30}};
        for (int i = 0; i < tents.length; i++) {
            Blueprint t = new Blueprint(x + tents[i][0], g, z + tents[i][1], i % 2 == 0 ? "east" : "west");
            smallTent(t, i);
            bps.add(t);
        }
        for (int[] p : new int[][] {{-14, 18}, {16, 16}}) {
            Blueprint f = new Blueprint(x + p[0], g, z + p[1], "south");
            roastPit(f);
            bps.add(f);
        }
        // 2026-12-19 2판 (사용자에게 보낸 1판 사진이 비어 보였음): 광장 둘레 무기 걸이 · 방패 더미 · 전사들의 천막 넷 더
        int[][] racks = {{-11, -16, 0}, {11, -16, 0}, {-21, 13, 0}, {16, 6, 1}, {24, -20, 0}, {-16, 24, 0}};
        for (int i = 0; i < racks.length; i++) {
            Blueprint r = new Blueprint(x + racks[i][0], g, z + racks[i][1], racks[i][2] == 0 ? "south" : "east");
            weaponRack(r, i);
            bps.add(r);
        }
        int[][] piles = {{-9, 15}, {9, -18}, {20, 18}, {-24, -10}, {30, 12}};
        for (int i = 0; i < piles.length; i++) {
            Blueprint pl = new Blueprint(x + piles[i][0], g, z + piles[i][1], i % 2 == 0 ? "south" : "west");
            shieldPile(pl, i);
            bps.add(pl);
        }
        int[][] more = {{-22, 34}, {22, 36}, {42, -18}};
        for (int i = 0; i < more.length; i++) {
            Blueprint t = new Blueprint(x + more[i][0], g, z + more[i][1], i % 2 == 0 ? "south" : "north");
            smallTent(t, i + 3);
            bps.add(t);
        }
    }

    /** 가르둔의 천막: 가운데 (0, 0) · 둥근 가죽 천막 (반지름 12 · 높이 15) · 입구 북쪽 · 안: 화로 · 깔개 · 왕좌 (NPC 23) · 걸어 둔 방패 */
    static void chiefTent(Blueprint b) {
        int R = 12;
        int H = 15;
        for (int dx = -R - 1; dx <= R + 1; dx++) {
            for (int dz = -R - 1; dz <= R + 1; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > R + 0.6) continue;
                b.air(dx, 1, dz, dx, H + 2, dz);
                b.set(dx, 0, dz, r > R - 0.6 ? "minecraft:spruce_planks" : "minecraft:brown_wool|minecraft:brown_wool|minecraft:red_wool");
                // 원뿔 가죽 (아래 세 칸은 곧게 · 그 위는 좁아짐) — 줄무늬
                for (int y = 1; y <= H; y++) {
                    double ry = y <= 3 ? R : R - (y - 3) * (R - 1.5) / (H - 3);
                    if (Math.abs(r - ry) < 0.75) {
                        String w = (y / 3) % 2 == 0 ? "minecraft:red_wool" : "minecraft:brown_wool";
                        if (y == 3 || y == 9) w = "minecraft:black_wool";
                        b.set(dx, y, dz, w);
                    }
                }
            }
        }
        // 기둥 (가운데 · 둘레 여섯)
        b.fill(0, 1, 0, 0, H + 1, 0, "minecraft:dark_oak_log[axis=y]");
        for (int k = 0; k < 6; k++) {
            double a = Math.PI * 2 * k / 6 + 0.26;
            int px = (int) Math.round(Math.sin(a) * (R - 1.5));
            int pz = (int) Math.round(Math.cos(a) * (R - 1.5));
            b.fill(px, 1, pz, px, 3, pz, "minecraft:dark_oak_log[axis=y]");
        }
        // 입구 (북쪽 — 너비 3 · 높이 5) · 양옆 횃불 장대 · 입구 위 큰 방패
        b.air(-1, 1, -R - 1, 1, 5, -R + 2);
        for (int dx : new int[] {-2, 2}) {
            b.fill(dx, 1, -R - 1, dx, 4, -R - 1, "minecraft:dark_oak_log[axis=y]");
            b.set(dx, 5, -R - 1, "minecraft:campfire[lit=true,signal_fire=false]");
        }
        // 안: 화로 (가운데 앞 — 기둥 북쪽) · 깔개 · 왕좌 (남쪽 끝 · 북쪽을 봄) · 둘레 걸어 둔 방패 · 무기 걸이
        b.fill(-1, 0, -5, 1, 0, -3, "minecraft:magma_block");
        b.set(0, 1, -4, "minecraft:campfire[lit=true,signal_fire=true]");
        for (int[] p : new int[][] {{-1, -5}, {1, -5}, {-1, -3}, {1, -3}}) b.set(p[0], 1, p[1], "minecraft:polished_blackstone_slab[type=bottom]");
        for (int dx = -3; dx <= 3; dx++) for (int dz = 2; dz <= 8; dz++) if (Math.abs(dx) + Math.abs(dz - 5) <= 5) b.set(dx, 1, dz, Math.abs(dx) <= 1 ? "minecraft:red_carpet" : "minecraft:black_carpet");
        b.set(0, 1, 8, "minecraft:dark_oak_stairs[facing=north,half=bottom]");
        b.set(-1, 1, 8, "minecraft:dark_oak_slab[type=bottom]");
        b.set(1, 1, 8, "minecraft:dark_oak_slab[type=bottom]");
        b.fill(-1, 2, 9, 1, 3, 9, "minecraft:dark_oak_planks");
        b.set(0, 4, 9, "minecraft:skeleton_skull[rotation=8]");
        b.mark("npc_23", 0.5, 1, 6.5, "north");
        for (int k = 0; k < 8; k++) {
            double a = Math.PI * 2 * k / 8 + 0.39;
            int px = (int) Math.round(Math.sin(a) * (R - 1));
            int pz = (int) Math.round(Math.cos(a) * (R - 1));
            if (pz < -R + 3) continue;
            b.set(px, 1, pz, "minecraft:" + new String[] {"red", "orange", "black"}[k % 3] + "_banner[rotation=" + Math.floorMod(8 - k * 2, 16) + "]");
        }
        b.fill(-1, 1, 0, 1, 1, 0, "minecraft:barrel[facing=up]");
        b.set(0, 2, 0, "minecraft:air");
    }

    /** 술집 너비 · 길이 (설계 x 0 ~ TW−1 · z 0 ~ TD−1 — 앞 박공 z = TD−1) */
    static final int TW = 15, TD = 27;

    /** 술집 긴 벽의 반너비 (배 모양 — 가운데 6 · 끝 5) */
    static int hallHalf(int z) {
        double t = (z - (TD - 1) / 2.0) / ((TD - 3) / 2.0);
        return 5 + (int) Math.round(Math.max(0, Math.min(1, 1 - t * t * 1.6)));
    }

    /** 지붕 마루 높이 (설계 y) */
    static final int RIDGE = 12;

    /**
     * 술집 「뿔잔의 집」 (2026-12-19 2판 — 1판은 상자 집이라 사진에서 비어 보였음): 바이킹 긴 집 — 배처럼 가운데가 불룩한 긴 벽 (짙은 참나무 기둥 · 벗긴 짙은 참나무
     * 널벽 · 흑암 기단), 끝으로 갈수록 처마가 올라가는 가파른 지붕 (짙은 참나무 계단 · 가문비 처마 줄 · 마루 들보), 박공마다 엇갈린 널 끝의 뼈 뿔, 앞 박공 큰 방패 ·
     * 처마 밑 마루 · 화로 기둥 둘. 안: 가운데 긴 화덕 (모닥불 넷), 긴 탁자 둘 · 의자, 뒤 계산대 · 술통 벽, 매단 등불, 걸린 방패 · 깃발. NPC 24 티아 · 25 술집 주인
     */
    static void tavern(Blueprint b) {
        int c = TW / 2;
        b.air(0, 1, 0, TW - 1, RIDGE + 5, TD - 1);
        for (int z = 0; z < TD; z++) {
            int zw = Math.max(1, Math.min(TD - 2, z));
            int hw = hallHalf(zw);
            boolean wallRow = z >= 1 && z <= TD - 2;
            boolean gable = z == 1 || z == TD - 2;
            for (int dx = -(hw + 1); dx <= hw + 1; dx++) {
                int x = c + dx;
                int ax = Math.abs(dx);
                int roof = RIDGE - ax;
                // 바닥 · 기단
                if (wallRow && ax <= hw) b.set(x, 0, z, ax == hw || gable ? "minecraft:polished_blackstone_bricks|minecraft:cobbled_deepslate" : "minecraft:spruce_planks|minecraft:dark_oak_planks|minecraft:spruce_planks");
                // 벽: 긴 벽 (|dx| = hw) · 박공 (z = 1 · TD−2) — 지붕 밑까지
                if (wallRow && (ax == hw || gable && ax < hw)) {
                    boolean post = ax == hw && ((z - 1) % 4 == 0 || gable);
                    for (int y = 1; y < roof; y++) {
                        String w;
                        if (post) w = "minecraft:dark_oak_log[axis=y]";
                        else if (y == 4 && ax == hw) w = "minecraft:dark_oak_log[axis=z]";
                        else if (y == 4 && gable) w = "minecraft:dark_oak_log[axis=x]";
                        else w = "minecraft:stripped_dark_oak_log[axis=y]";
                        b.set(x, y, z, w);
                    }
                    // 긴 벽 창 (기둥 사이 가운데 · 높이 3 한 칸)
                    if (ax == hw && !gable && (z - 3) % 4 == 0 && z > 2 && z < TD - 3) b.set(x, 3, z, "minecraft:spruce_trapdoor[facing=" + (dx < 0 ? "west" : "east") + ",half=top,open=true]");
                }
                // 지붕: 마루 들보 · 비탈 (계단 — 높은 쪽이 가운데) · 처마 줄 (가문비) · 속 (가문비 판)
                if (ax == 0) {
                    b.set(x, RIDGE, z, "minecraft:dark_oak_log[axis=z]");
                    b.set(x, RIDGE + 1, z, z == 0 || z == TD - 1 ? "minecraft:air" : "minecraft:spruce_slab[type=bottom]");
                } else {
                    String face = dx < 0 ? "east" : "west";
                    b.set(x, roof, z, (ax == hw + 1 ? "minecraft:spruce_stairs" : "minecraft:dark_oak_stairs") + "[facing=" + face + ",half=bottom]");
                    if (ax <= hw && wallRow) b.set(x, roof - 1, z, "minecraft:spruce_planks");
                }
            }
        }
        // 박공 끝: 엇갈린 널 (마루 위로 X) · 뼈 뿔
        for (int z : new int[] {0, TD - 1}) {
            for (int s2 : new int[] {-1, 1}) {
                b.set(c + s2, RIDGE + 1, z, "minecraft:dark_oak_planks");
                b.set(c + s2 * 2, RIDGE + 2, z, "minecraft:dark_oak_planks");
                b.set(c + s2 * 3, RIDGE + 3, z, "minecraft:bone_block[axis=y]");
                b.set(c + s2 * 3, RIDGE + 4, z, "minecraft:bone_block[axis=x]");
                b.set(c + s2 * 4, RIDGE + 4, z, "minecraft:end_rod[facing=" + (s2 < 0 ? "west" : "east") + "]");
            }
            b.set(c, RIDGE + 1, z, "minecraft:dark_oak_planks");
        }
        // 앞 (z = TD−2 박공): 문 (너비 3 · 높이 3) · 문틀 · 위에 큰 방패 · 처마 밑 마루 · 화로 기둥 둘 · 매단 등불
        int fz = TD - 2;
        b.air(c - 1, 1, fz, c + 1, 3, fz);
        b.fill(c - 2, 1, fz, c - 2, 4, fz, "minecraft:dark_oak_log[axis=y]");
        b.fill(c + 2, 1, fz, c + 2, 4, fz, "minecraft:dark_oak_log[axis=y]");
        b.fill(c - 1, 4, fz, c + 1, 4, fz, "minecraft:dark_oak_log[axis=x]");
        b.set(c, 4, fz, "minecraft:chiseled_red_sandstone");
        b.set(c - 3, 3, fz + 1, "minecraft:red_wall_banner[facing=south]");
        b.set(c + 3, 3, fz + 1, "minecraft:red_wall_banner[facing=south]");
        // 큰 방패 (지름 5 — 붉은 · 검은 넷으로 나눔 · 쇠 꼭지): 문 위 박공 (y 6 ~ 10)
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                double r = Math.hypot(dx, dy);
                if (r > 2.4) continue;
                String sh = r > 1.8 ? "minecraft:dark_oak_planks" : dx == 0 && dy == 0 ? "minecraft:iron_block" : (dx >= 0) == (dy >= 0) ? "minecraft:red_terracotta" : "minecraft:black_terracotta";
                b.set(c + dx, 8 + dy, fz + 1, sh);
            }
        }
        b.fill(c - 5, 0, TD - 1, c + 5, 0, TD - 1, "minecraft:spruce_planks");
        for (int s2 : new int[] {-1, 1}) {
            int px = c + s2 * 4;
            b.fill(px, 1, TD - 1, px, RIDGE - 4 - 1, TD - 1, "minecraft:dark_oak_fence");
            b.set(c + s2 * 3, 1, TD - 1, "minecraft:barrel[facing=up]");
            b.set(c + s2 * 6, 0, TD, "minecraft:polished_blackstone_bricks");
            b.fill(c + s2 * 6, 1, TD, c + s2 * 6, 2, TD, "minecraft:dark_oak_log[axis=y]");
            b.set(c + s2 * 6, 3, TD, "minecraft:campfire[lit=true,signal_fire=false]");
        }
        b.set(c, 5, TD - 1, "minecraft:lantern[hanging=true]");
        // 안: 가운데 긴 화덕 (흑암 테 · 마그마 · 모닥불 넷)
        for (int z = 7; z <= 19; z++) {
            for (int dx = -1; dx <= 1; dx++) {
                boolean rim = dx != 0 || z == 7 || z == 19;
                b.set(c + dx, 0, z, rim ? "minecraft:polished_blackstone_bricks" : "minecraft:magma_block");
                if (rim) b.set(c + dx, 1, z, "minecraft:polished_blackstone_slab[type=bottom]");
            }
            if (z % 3 == 0 && z > 7 && z < 19) b.set(c, 1, z, "minecraft:campfire[lit=true,signal_fire=false]");
        }
        // 긴 탁자 둘 (|dx| 3 — 울타리 다리 · 가문비 판) · 의자 (|dx| 4 · 2 — 탁자 쪽을 봄)
        for (int s2 : new int[] {-1, 1}) {
            for (int z = 6; z <= 20; z++) {
                b.set(c + s2 * 3, 1, z, z % 2 == 0 ? "minecraft:spruce_fence" : "minecraft:spruce_slab[type=top]");
                if (z % 2 == 0) b.set(c + s2 * 3, 2, z, "minecraft:spruce_pressure_plate");
                else b.set(c + s2 * 3, 1, z, "minecraft:spruce_slab[type=top]");
                if (z % 3 != 2) {
                    b.set(c + s2 * 4, 1, z, "minecraft:spruce_stairs[facing=" + (s2 < 0 ? "west" : "east") + ",half=bottom]");
                    b.set(c + s2 * 2, 1, z, "minecraft:spruce_stairs[facing=" + (s2 < 0 ? "east" : "west") + ",half=bottom]");
                }
            }
            // 탁자 위 술잔 (꽃 화분 — 빈 것) · 고기 (구운 · 장식 화분)
            b.set(c + s2 * 3, 2, 9, "minecraft:flower_pot");
            b.set(c + s2 * 3, 2, 15, "minecraft:decorated_pot");
        }
        // 뒤: 계산대 (z 4 — 짙은 참나무 · 위 반 블록) · 술통 벽 (z 2 — 둘씩 쌓음) · 걸린 방패
        for (int dx = -4; dx <= 4; dx++) {
            b.set(c + dx, 1, 4, dx == 0 ? "minecraft:dark_oak_trapdoor[facing=south,half=top,open=false]" : "minecraft:dark_oak_planks");
            if (dx != 0) b.set(c + dx, 2, 4, "minecraft:dark_oak_slab[type=bottom]");
            if (Math.abs(dx) % 2 == 0) {
                b.set(c + dx, 1, 2, "minecraft:barrel[facing=south]");
                b.set(c + dx, 2, 2, "minecraft:barrel[facing=south]");
            } else b.set(c + dx, 1, 2, "minecraft:barrel[facing=up]");
        }
        b.set(c, 3, 2, "minecraft:barrel[facing=south]");
        // 매단 등불 (사슬) · 벽 깃발 · 벽 방패 (테라코타 둥근 작은 방패)
        for (int z = 6; z <= 21; z += 5) {
            for (int s2 : new int[] {-1, 1}) {
                int x = c + s2 * 3;
                int top = RIDGE - 3 - 1;
                b.fill(x, 6, z, x, top, z, "minecraft:iron_chain[axis=y]");
                b.set(x, 5, z, "minecraft:lantern[hanging=true]");
            }
        }
        for (int z = 9; z <= 17; z += 4) {
            for (int s2 : new int[] {-1, 1}) {
                int hw = hallHalf(z);
                b.set(c + s2 * (hw - 1), 3, z, "minecraft:" + (z == 13 ? "black" : "red") + "_wall_banner[facing=" + (s2 < 0 ? "east" : "west") + "]");
            }
        }
        b.mark("npc_25", c + 0.5, 1, 3.5, "south");
        b.mark("npc_24", c + 2 + 0.5, 1, 11.5, "east");
    }

    /** 무기 걸이 (울타리 틀 · 창 셋 · 방패 하나 — 연병장 · 광장 둘레) */
    static void weaponRack(Blueprint b, int seed) {
        b.fill(-1, 1, 0, 1, 1, 0, "minecraft:dark_oak_fence");
        b.fill(-1, 2, 0, 1, 2, 0, "minecraft:dark_oak_slab[type=bottom]");
        for (int dx = -1; dx <= 1; dx++) b.set(dx, 3, 0, "minecraft:lightning_rod[facing=up]");
        b.set(seed % 2 == 0 ? 2 : -2, 1, 0, "minecraft:" + (seed % 3 == 0 ? "red" : "black") + "_terracotta");
        b.set(seed % 2 == 0 ? 2 : -2, 2, 0, "minecraft:dark_oak_trapdoor[facing=north,half=bottom,open=true]");
    }

    /** 방패 더미 (둥근 방패를 기대 놓음 — 붉은 · 검은 테라코타 · 다락문 테) */
    static void shieldPile(Blueprint b, int seed) {
        String[] cols = {"minecraft:red_terracotta", "minecraft:black_terracotta", "minecraft:orange_terracotta"};
        for (int i = 0; i < 3; i++) {
            b.set(i - 1, 1, 0, cols[(seed + i) % 3]);
            b.set(i - 1, 2, 0, "minecraft:spruce_trapdoor[facing=south,half=bottom,open=true]");
        }
        b.set(0, 1, 1, "minecraft:hay_block");
        b.set(1, 1, 1, "minecraft:barrel[facing=up]");
    }

    /** 연병장: 모래 마당 (21 × 17) · 둘레 낮은 울타리 · 허수아비 넷 (자리표 dummy) · 큰 북 (붉은 가죽 · 흰 테) · 창 걸이 · NPC 26 교관 전사 */
    static void drillGround(Blueprint b) {
        int W = 21;
        int D = 17;
        b.air(0, 1, 0, W - 1, 5, D - 1);
        b.fill(0, 0, 0, W - 1, 0, D - 1, "minecraft:red_sand|minecraft:red_sand|minecraft:coarse_dirt|minecraft:red_sand");
        b.walls(0, 1, 0, W - 1, 1, D - 1, "minecraft:dark_oak_fence");
        b.air(W / 2 - 1, 1, 0, W / 2 + 1, 1, 0);
        b.air(0, 1, D / 2 - 1, 0, 1, D / 2 + 1);
        for (int[] p : new int[][] {{0, 0}, {W - 1, 0}, {0, D - 1}, {W - 1, D - 1}}) {
            b.fill(p[0], 1, p[1], p[0], 2, p[1], "minecraft:dark_oak_log[axis=y]");
            b.set(p[0], 3, p[1], "minecraft:campfire[lit=true,signal_fire=false]");
        }
        for (int i = 0; i < 4; i++) b.mark("dummy", 4.5 + i * 4, 1, 5.5, "south");
        // 큰 북 (남쪽 가운데 — 붉은 양털 몸 · 위 흰 가죽 · 북채 걸이)
        int bx = W / 2;
        int bz = D - 4;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > 2.3) continue;
                b.set(bx + dx, 1, bz + dz, "minecraft:dark_oak_planks");
                b.set(bx + dx, 2, bz + dz, r > 1.6 ? "minecraft:red_wool" : "minecraft:note_block");
                b.set(bx + dx, 3, bz + dz, r > 1.6 ? "minecraft:black_wool" : "minecraft:white_wool");
            }
        }
        b.set(bx + 3, 1, bz, "minecraft:dark_oak_fence");
        b.set(bx + 3, 2, bz, "minecraft:end_rod[facing=up]");
        // 창 걸이 (서쪽 벽)
        for (int z = 4; z <= D - 5; z += 2) {
            b.set(1, 1, z, "minecraft:spruce_fence");
            b.set(1, 2, z, "minecraft:lightning_rod[facing=up]");
        }
        b.mark("npc_26", bx + 0.5, 1, bz - 3.5, "north");
    }

    /** 전사의 작은 천막 (세모 — 양털 지붕 · 앞 모닥불 · 방패 하나) */
    static void smallTent(Blueprint b, int seed) {
        String[] cloth = {"minecraft:red_wool", "minecraft:brown_wool", "minecraft:orange_wool"};
        String w = cloth[seed % 3];
        b.air(-3, 1, -1, 3, 4, 6);
        for (int z = 0; z <= 5; z++) {
            for (int k = 0; k <= 3; k++) {
                b.set(-3 + k, 1 + k, z, w);
                b.set(3 - k, 1 + k, z, w);
            }
        }
        b.fill(0, 1, 0, 0, 4, 0, "minecraft:spruce_fence");
        b.fill(0, 1, 5, 0, 4, 5, "minecraft:spruce_fence");
        b.set(-1, 1, 3, "minecraft:brown_carpet");
        b.set(1, 1, 3, "minecraft:brown_carpet");
        b.set(0, 1, -2, "minecraft:campfire[lit=true,signal_fire=false]");
        b.set(2, 1, -1, "minecraft:" + (seed % 2 == 0 ? "red" : "black") + "_banner[rotation=" + (seed * 3 % 16) + "]");
    }

    /** 고기 굽는 화덕 (모닥불 · 꼬치 — 울타리 둘 · 다락문) */
    static void roastPit(Blueprint b) {
        b.air(-2, 1, -1, 2, 3, 1);
        b.fill(-1, 0, -1, 1, 0, 1, "minecraft:polished_blackstone");
        b.set(0, 1, 0, "minecraft:campfire[lit=true,signal_fire=false]");
        b.set(-2, 1, 0, "minecraft:spruce_fence");
        b.set(2, 1, 0, "minecraft:spruce_fence");
        b.set(-2, 2, 0, "minecraft:spruce_fence");
        b.set(2, 2, 0, "minecraft:spruce_fence");
        b.fill(-1, 2, 0, 1, 2, 0, "minecraft:spruce_trapdoor[facing=north,half=top,open=false]");
        b.set(1, 1, 1, "minecraft:smoker[facing=south,lit=true]");
        b.set(-1, 1, 1, "minecraft:barrel[facing=up]");
    }
}
