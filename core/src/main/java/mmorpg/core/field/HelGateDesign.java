package mmorpg.core.field;

import java.util.ArrayList;
import java.util.List;

/**
 * 헬헤임 신전 문의 모양 (2026-12-04 사용자 "B로 하자" — 7장 무대): 7-2 를 진행 중인 사람에게만 보이는 문 (게임 쪽 field.HelGate 가 표시 엔티티로 띄움).
 * 블록이 아니라 상자 목록 — 상자마다 블록 상태 하나 · 가운데 · 크기 · z 축 둘레 회전 (뿔 · 긁힌 자국). 마인크래프트 클래스를 쓰지 않음 (미리 보기 · 시험).
 * <p>
 * 좌표 (문 틀): 원점 = 싸움 원 가운데 칸 (제단 자리 x, 바닥 위 첫 칸 y) 에서 남쪽으로 R + 1 칸의 칸 모서리. x = 동쪽, y = 위, z = 남쪽 (망자의 길 쪽 · 바깥).
 * 가운데 줄 x = 0.5 (원 가운데 · 망자의 길 가운데). 서쪽 절반은 흰 (방해석 · 석영 · 뼈), 동쪽 절반은 검은 (흑암 · 심층암) — 반은 산 사람 반은 시체인 헬,
 * 원 북쪽 거상 둘과 같은 쪽.
 * <ul>
 * <li>기둥 둘 (2 × 2 · 높이 12) · 바깥 버팀벽 계단 (6 · 4 · 2) · 들보 (높이 2) · 계단 박공 (5 · 3 · 1) · 꼭대기 영혼 랜턴 · 기둥 위 영혼 랜턴 · 엇걸린 뿔 둘
 * (서쪽 뼈 · 동쪽 현무암).</li>
 * <li>문짝 둘 (3.5 × 9 · 두께 0.4 — 길 너비 7 과 같은 틈): 테 · 판 · 경첩 띠, 바깥 면에 뿔 자국 (긁힌 줄 셋씩 열 무리 — 흰 문짝은 검은 줄, 검은 문짝은 흰 줄),
 * 가운데 걸친 둥근 문양 (금 테 · 서쪽 반은 검고 동쪽 반은 흰 — 문짝과 반대 빛, 반대 빛의 점 하나씩).</li>
 * <li>문짝 사이 틈 (검은 줄 — 뿔피리를 불면 영혼 빛), 들보 앞 고드름.</li>
 * </ul>
 * 문짝은 안쪽 (북쪽 · 원 쪽) 으로 열림: 서쪽 문짝은 x = {@link #HINGE_W} · z = {@link #HINGE_Z} 를 축으로 +각, 동쪽은 x = {@link #HINGE_E} 를 축으로 −각
 * (y 둘레 오른손 회전 — +x 가 −z 쪽으로).
 */
public final class HelGateDesign {
    private HelGateDesign() {}

    /** 상자의 무리: 문짝 둘은 열릴 때 함께 돎, 틈 · 빛나는 것은 뿔피리 연출에서 바뀜 */
    public enum Group {
        /** 기둥 · 들보 · 박공 · 뿔 · 고드름 (움직이지 않음) */
        FRAME,
        /** 서쪽 (흰) 문짝과 그 위의 것 */
        LEAF_W,
        /** 동쪽 (검은) 문짝과 그 위의 것 */
        LEAF_E,
        /** 문짝 사이 틈 */
        SEAM
    }

    /**
     * 상자 하나: block = 블록 상태 ("minecraft:bone_block[axis=y]"), (x, y, z) = 가운데, (sx, sy, sz) = 크기 (회전 전 — 칸), rotZ = z 축 둘레 회전 (라디안,
     * +y 가 −x 쪽으로), glow = 늘 밝게, mark = 뿔 자국 무리 번호 (0 = 아님, 1 ~ MARKS — 뿔피리에 차례로 빛남)
     */
    public record Part(String block, Group group, double x, double y, double z, double sx, double sy, double sz, double rotZ, boolean glow, int mark) {}

    /** 문 틈 (x) 과 높이 · 문짝 두께 */
    public static final double OPEN_X0 = -3;
    public static final double OPEN_X1 = 4;
    public static final double SEAM_X = 0.5;
    public static final double DOOR_H = 9;
    public static final double LEAF_Z0 = 0.15;
    public static final double LEAF_Z1 = 0.55;
    /** 경첩 축 (서 · 동) · 축의 z (문짝 안쪽 면) */
    public static final double HINGE_W = OPEN_X0;
    public static final double HINGE_E = OPEN_X1;
    public static final double HINGE_Z = LEAF_Z0;
    /** 기둥 (x 구간 · z 0 ~ 2 · 높이) */
    public static final double PILLAR_W0 = -5;
    public static final double PILLAR_W1 = -3;
    public static final double PILLAR_E0 = 4;
    public static final double PILLAR_E1 = 6;
    public static final double PILLAR_D = 2;
    public static final int PILLAR_H = 12;

    static final String PALE_BODY = "minecraft:calcite";
    static final String PALE_RIB = "minecraft:bone_block[axis=y]";
    static final String PALE_SMOOTH = "minecraft:smooth_quartz";
    static final String PALE_CHISEL = "minecraft:chiseled_quartz_block";
    static final String PALE_BRICK = "minecraft:quartz_bricks";
    static final String DARK_BODY = "minecraft:polished_blackstone_bricks";
    static final String DARK_RIB = "minecraft:polished_blackstone";
    static final String DARK_SMOOTH = "minecraft:polished_blackstone";
    static final String DARK_CHISEL = "minecraft:chiseled_polished_blackstone";
    static final String BASE = "minecraft:polished_deepslate";
    static final String BASE2 = "minecraft:deepslate_tiles";
    static final String GOLD = "minecraft:gold_block";
    static final String SOUL_LANTERN = "minecraft:soul_lantern[hanging=false]";

    private static volatile List<Part> cached;

    /** 문의 상자 모두 (늘 같은 차례 — 처음 부를 때 한 번 만듦) */
    public static List<Part> parts() {
        List<Part> c = cached;
        if (c == null) {
            List<Part> out = new ArrayList<>();
            pillars(out);
            lintel(out);
            leaves(out);
            emblem(out);
            marks(out);
            horns(out);
            ice(out);
            out.add(new Part("minecraft:black_concrete", Group.SEAM, SEAM_X, DOOR_H / 2, (LEAF_Z0 + LEAF_Z1) / 2 + 0.03, 0.07, DOOR_H, LEAF_Z1 - LEAF_Z0 + 0.1, 0,
                    false, 0));
            cached = c = List.copyOf(out);
        }
        return c;
    }

    /** 한 칸 블록 (칸 모서리 x, y, z) */
    static Part cell(List<Part> out, String block, Group g, double x, double y, double z) {
        Part p = new Part(block, g, x + 0.5, y + 0.5, z + 0.5, 1, 1, 1, 0, false, 0);
        out.add(p);
        return p;
    }

    static void box(List<Part> out, String block, Group g, double x0, double y0, double z0, double x1, double y1, double z1) {
        out.add(new Part(block, g, (x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, x1 - x0, y1 - y0, z1 - z0, 0, false, 0));
    }

    /** 가운데 줄 (x 0 ~ 1) 의 칸: 서쪽 반은 흰 것 · 동쪽 반은 검은 것 */
    static void split(List<Part> out, String pale, String dark, Group g, double y, double z) {
        box(out, pale, g, 0, y, z, SEAM_X, y + 1, z + 1);
        box(out, dark, g, SEAM_X, y, z, 1, y + 1, z + 1);
    }

    // ------------------------------------------------------------ 기둥

    /** 기둥 둘 (2 × 2 · 높이 12): 밑 둘 (윤나는 심층암 · 심층암 타일), 몸 (흰: 방해석 + 앞 바깥 모서리 뼈 / 검은: 흑암 벽돌 + 윤나는 흑암), 머리 둘 */
    static void pillars(List<Part> out) {
        for (int side : new int[] {-1, 1}) {
            boolean pale = side < 0;
            int x0 = (int) (pale ? PILLAR_W0 : PILLAR_E0);
            for (int dx = 0; dx < 2; dx++) {
                boolean outer = pale ? dx == 0 : dx == 1;
                for (int dz = 0; dz < 2; dz++) {
                    boolean front = dz == 1;
                    for (int y = 0; y < PILLAR_H; y++) {
                        String b;
                        if (y == 0) b = BASE;
                        else if (y == 1) b = BASE2;
                        else if (y == PILLAR_H - 2) b = pale ? PALE_CHISEL : DARK_CHISEL;
                        else if (y == PILLAR_H - 1) b = pale ? PALE_SMOOTH : DARK_SMOOTH;
                        else if (outer && front) b = pale ? PALE_RIB : DARK_RIB;
                        else b = pale ? PALE_BODY : DARK_BODY;
                        cell(out, b, Group.FRAME, x0 + dx, y, dz);
                    }
                }
            }
            // 기둥 위 영혼 랜턴 (기둥 가운데)
            out.add(new Part(SOUL_LANTERN, Group.FRAME, x0 + 1, PILLAR_H + 0.5, 1, 1, 1, 1, 0, true, 0));
            // 버팀벽 (기둥 바깥 계단 셋 — 높이 6 · 4 · 2, 깊이 2): 밑은 어두운 돌, 꼭대기는 제 빛
            for (int k = 0; k < BUTTRESS.length; k++) {
                int x = pale ? (int) PILLAR_W0 - 1 - k : (int) PILLAR_E1 + k;
                int h = BUTTRESS[k];
                for (int z = 0; z < 2; z++) {
                    for (int y = 0; y < h; y++) {
                        String b = y == h - 1 ? (pale ? PALE_SMOOTH : DARK_SMOOTH) : y == 0 ? BASE : (pale ? PALE_BODY : DARK_BODY);
                        cell(out, b, Group.FRAME, x, y, z);
                    }
                }
            }
        }
    }

    /** 버팀벽 계단 높이 (기둥에서 바깥으로) */
    static final int[] BUTTRESS = {6, 4, 2};

    // ------------------------------------------------------------ 들보 · 박공

    /** 들보 (문 위 y 9 ~ 10 · 두께 2) · 계단 박공 (y 11: 5칸 · y 12: 3칸 · y 13: 가운데) · 꼭대기 영혼 랜턴. 가운데 칸은 반씩 흰 · 검은 */
    static void lintel(List<Part> out) {
        int y0 = (int) DOOR_H;
        for (int y = y0; y < y0 + 2; y++) {
            boolean low = y == y0;
            for (int z = 0; z < 2; z++) {
                for (int x = (int) OPEN_X0; x < OPEN_X1; x++) {
                    if (x == 0) {
                        split(out, low ? PALE_BRICK : PALE_SMOOTH, low ? DARK_BODY : DARK_SMOOTH, Group.FRAME, y, z);
                        continue;
                    }
                    boolean pale = x < 0;
                    boolean accent = low && (x == -2 || x == 2);
                    String b = pale ? (accent ? PALE_CHISEL : low ? PALE_BRICK : PALE_SMOOTH) : (accent ? DARK_CHISEL : low ? DARK_BODY : DARK_SMOOTH);
                    cell(out, b, Group.FRAME, x, y, z);
                }
            }
        }
        int[][] steps = {{-2, 3}, {-1, 2}, {0, 1}};
        for (int i = 0; i < steps.length; i++) {
            int y = y0 + 2 + i;
            for (int z = 0; z < 2; z++) {
                for (int x = steps[i][0]; x < steps[i][1]; x++) {
                    if (x == 0) {
                        split(out, PALE_SMOOTH, DARK_SMOOTH, Group.FRAME, y, z);
                        continue;
                    }
                    cell(out, x < 0 ? PALE_BODY : DARK_BODY, Group.FRAME, x, y, z);
                }
            }
        }
        out.add(new Part(SOUL_LANTERN, Group.FRAME, SEAM_X, y0 + 5 + 0.5, 1, 1, 1, 1, 0, true, 0));
    }

    // ------------------------------------------------------------ 문짝

    /** 문짝 둘 (3.5 × 9): 바깥 기둥줄 · 위 · 아래 · 가운데 띠 = 테, 그 사이 = 판, 가운데 맞닿는 반 칸 = 테. 바깥 면에 경첩 띠 둘 (흰 문짝은 검은 · 검은 문짝은 금) */
    static void leaves(List<Part> out) {
        for (int side : new int[] {-1, 1}) {
            boolean pale = side < 0;
            Group g = pale ? Group.LEAF_W : Group.LEAF_E;
            String frame = pale ? PALE_SMOOTH : DARK_SMOOTH;
            String panel = pale ? PALE_RIB : DARK_BODY;
            for (int y = 0; y < (int) DOOR_H; y++) {
                boolean rail = y == 0 || y == (int) DOOR_H - 1 || y == 4;
                // 문짝 칸: 서쪽 −3 ~ 0.5 (−3 · −2 · −1 · 반 칸 0 ~ 0.5), 동쪽 0.5 ~ 4 (반 칸 0.5 ~ 1 · 1 · 2 · 3)
                for (int k = 0; k < 4; k++) {
                    double x0;
                    double x1;
                    boolean stile;
                    if (pale) {
                        x0 = OPEN_X0 + k;
                        x1 = k == 3 ? SEAM_X : x0 + 1;
                        stile = k == 0 || k == 3;
                    } else {
                        x0 = k == 0 ? SEAM_X : k;
                        x1 = k == 0 ? 1 : k + 1;
                        stile = k == 0 || k == 3;
                    }
                    box(out, rail || stile ? frame : panel, g, x0, y, LEAF_Z0, x1, y + 1, LEAF_Z1);
                }
            }
            // 경첩 띠 (바깥 면 · 경첩 쪽에서 2.4칸)
            String strap = pale ? DARK_SMOOTH : GOLD;
            double hx = pale ? HINGE_W : HINGE_E;
            for (double sy : new double[] {1.6, DOOR_H - 1.6}) {
                double a = hx;
                double b = hx - side * 2.4;
                box(out, strap, g, Math.min(a, b), sy - 0.17, LEAF_Z1, Math.max(a, b), sy + 0.17, LEAF_Z1 + 0.06);
            }
        }
    }

    // ------------------------------------------------------------ 문양

    /** 가운데 문양 (x 0.5 · y 4.5): 금 테 (반지름 2.1) 위에 반지름 1.9 의 둥근 판 — 서쪽 반은 검은 · 동쪽 반은 흰 (문짝과 반대), 반대 빛 점 하나씩 */
    static void emblem(List<Part> out) {
        double cy = 4.5;
        double zRim = LEAF_Z1 + 0.012;
        double zDisc = LEAF_Z1 + 0.03;
        double zDot = LEAF_Z1 + 0.045;
        double rim = 2.1;
        for (double dy = -2.0; dy <= 2.001; dy += 0.4) {
            double w = Math.sqrt(Math.max(0, rim * rim - dy * dy));
            double h = Math.abs(dy) > 1.9 ? 0.3 : 0.42;
            box(out, GOLD, Group.LEAF_W, SEAM_X - w, cy + dy - h / 2, zRim - 0.01, SEAM_X, cy + dy + h / 2, zRim + 0.01);
            box(out, GOLD, Group.LEAF_E, SEAM_X, cy + dy - h / 2, zRim - 0.01, SEAM_X + w, cy + dy + h / 2, zRim + 0.01);
        }
        double r = 1.9;
        for (double dy = -1.6; dy <= 1.601; dy += 0.4) {
            double w = Math.sqrt(Math.max(0, r * r - dy * dy));
            box(out, "minecraft:black_concrete", Group.LEAF_W, SEAM_X - w, cy + dy - 0.21, zDisc - 0.01, SEAM_X, cy + dy + 0.21, zDisc + 0.01);
            box(out, "minecraft:white_concrete", Group.LEAF_E, SEAM_X, cy + dy - 0.21, zDisc - 0.01, SEAM_X + w, cy + dy + 0.21, zDisc + 0.01);
        }
        box(out, "minecraft:white_concrete", Group.LEAF_W, SEAM_X - 1.15, cy + 0.3, zDot - 0.01, SEAM_X - 0.65, cy + 0.8, zDot + 0.01);
        box(out, "minecraft:black_concrete", Group.LEAF_E, SEAM_X + 0.65, cy - 0.8, zDot - 0.01, SEAM_X + 1.15, cy - 0.3, zDot + 0.01);
    }

    // ------------------------------------------------------------ 뿔 자국

    /**
     * 뿔 자국 무리 (가운데 x · y · 기울기 도 · 문짝 · 크기 배 — 흰 문짝 다섯 · 검은 문짝 다섯, 문양 · 경첩 띠를 비킴. 7-2 "굳게 닫힌 신전 문에 뿔 자국이
     * 가득하다")
     */
    static final double[][] MARK_AT = {
        {-1.9, 7.0, 32, -1, 1.2}, {-2.3, 2.6, -38, -1, 1.0}, {-0.6, 1.2, 24, -1, 0.8}, {-2.5, 5.6, 12, -1, 0.7}, {-0.4, 7.9, -30, -1, 0.75},
        {2.9, 7.2, -28, 1, 1.15}, {1.9, 2.2, 41, 1, 1.0}, {3.3, 3.6, -22, 1, 0.8}, {1.2, 7.7, 18, 1, 0.7}, {3.4, 1.1, 35, 1, 0.65}};
    /** 뿔 자국 무리 수 */
    public static final int MARKS = MARK_AT.length;

    /**
     * 긁힌 줄 셋씩 (길이 1.25 · 1.0 · 0.75 × 크기 배, 0.2칸 간격 · 너비 0.09) — 흰 문짝은 검은 줄, 검은 문짝은 흰 줄. 2026-12-04 줄 밑의 긁힌 자리 (잿빛 네모) 는
     * 뺌 (CI 47298998370 사진 fg_04 — 모서리가 곧은 네모라 스티커처럼 보였음)
     */
    static void marks(List<Part> out) {
        double[] len = {1.25, 1.0, 0.75};
        for (int i = 0; i < MARK_AT.length; i++) {
            double[] m = MARK_AT[i];
            boolean pale = m[3] < 0;
            double k0 = m[4];
            double a = Math.toRadians(m[2]);
            Group g = pale ? Group.LEAF_W : Group.LEAF_E;
            // 줄 방향 (회전한 +y) = (−sin a, cos a) · 옆 (줄 사이) = (cos a, sin a)
            double nx = Math.cos(a);
            double ny = Math.sin(a);
            for (int k = 0; k < 3; k++) {
                double off = (k - 1) * 0.2 * k0;
                double along = k == 2 ? 0.12 * k0 : 0; // 짧은 줄은 줄 방향으로 조금 비킴 (긁힌 자국이 고르지 않게)
                double cx = m[0] + nx * off - Math.sin(a) * along;
                double cy = m[1] + ny * off + Math.cos(a) * along;
                out.add(new Part(pale ? "minecraft:polished_blackstone" : "minecraft:calcite", g, cx, cy, LEAF_Z1 + 0.025, 0.09, len[k] * k0, 0.04, a, false,
                        i + 1));
            }
        }
    }

    // ------------------------------------------------------------ 뿔

    /** 엇걸린 뿔 둘 (박공 어깨에서 솟아 꼭대기 위에서 엇갈림): 2차 베지어 · 10토막 · 굵기 1.15 → 0.3. 서쪽 뼈 (앞 z 1.25), 동쪽 현무암 (z 1.75) */
    static void horns(List<Part> out) {
        double base = DOOR_H + 3;
        for (int side : new int[] {-1, 1}) {
            boolean pale = side < 0;
            // 서쪽 뿔: 박공 어깨 (−1.5) 에서 바깥 위로 휘었다 동쪽 위로. 동쪽 뿔은 가운데 줄 (0.5) 둘레 거울
            double[] p0 = {-1.5, base};
            double[] p1 = {-5.0, base + 4.0};
            double[] p2 = {3.2, base + 6.6};
            if (!pale) {
                p0 = new double[] {2 * SEAM_X - p0[0], p0[1]};
                p1 = new double[] {2 * SEAM_X - p1[0], p1[1]};
                p2 = new double[] {2 * SEAM_X - p2[0], p2[1]};
            }
            String b = pale ? "minecraft:bone_block[axis=y]" : "minecraft:polished_basalt[axis=y]";
            double z = pale ? 1.25 : 1.75;
            int n = 10;
            for (int i = 0; i < n; i++) {
                double t0 = i / (double) n;
                double t1 = (i + 1) / (double) n;
                double[] a = bez(p0, p1, p2, t0);
                double[] c = bez(p0, p1, p2, t1);
                double dx = c[0] - a[0];
                double dy = c[1] - a[1];
                double len = Math.hypot(dx, dy) + 0.12;
                double w = 1.15 + (0.3 - 1.15) * ((t0 + t1) / 2);
                double rot = Math.atan2(-dx, dy);
                out.add(new Part(b, Group.FRAME, (a[0] + c[0]) / 2, (a[1] + c[1]) / 2, z, w, len, w, rot, false, 0));
            }
        }
    }

    static double[] bez(double[] p0, double[] p1, double[] p2, double t) {
        double u = 1 - t;
        return new double[] {u * u * p0[0] + 2 * u * t * p1[0] + t * t * p2[0], u * u * p0[1] + 2 * u * t * p1[1] + t * t * p2[1]};
    }

    // ------------------------------------------------------------ 고드름

    /** 들보 앞 밑 (y 9 · z 1.75 ~ 1.95) 의 고드름 일곱 (굳은 얼음 — 길이 0.4 ~ 1.2) */
    static void ice(List<Part> out) {
        double[][] at = {{-2.6, 0.7}, {-1.7, 1.15}, {-0.7, 0.45}, {1.6, 0.9}, {2.5, 0.5}, {3.4, 1.05}, {-0.1, 0.8}};
        for (double[] a : at) {
            double w = 0.12 + 0.06 * (a[1] - 0.4) / 0.8;
            box(out, "minecraft:packed_ice", Group.FRAME, a[0] - w / 2, DOOR_H - a[1], 1.85 - w / 2, a[0] + w / 2, DOOR_H, 1.85 + w / 2);
        }
    }

    // ------------------------------------------------------------ 열림 (게임 쪽이 씀)

    /** 열림 각도 (0 ~ π/2) 의 차례 — 6 걸음 (걸음마다 10틱 · 걸음 안은 클라이언트 보간), 무거운 문처럼 천천히 시작해 천천히 멈춤 (smoothstep) */
    public static double openAngle(int step, int steps) {
        double s = Math.max(0, Math.min(1, step / (double) steps));
        return Math.PI / 2 * s * s * (3 - 2 * s);
    }

    /** 닫힌 문에서 사람을 밀어낼 상자 (기둥 · 버팀벽 둘씩 · 문짝 — x0, z0, x1, z1, 높이 끝 — 문짝은 늘 마지막) */
    public static double[][] solids() {
        int n = BUTTRESS.length;
        return new double[][] {
            {PILLAR_W0, 0, PILLAR_W1, PILLAR_D, PILLAR_H},
            {PILLAR_E0, 0, PILLAR_E1, PILLAR_D, PILLAR_H},
            {PILLAR_W0 - n, 0, PILLAR_W0, PILLAR_D, BUTTRESS[0]},
            {PILLAR_E1, 0, PILLAR_E1 + n, PILLAR_D, BUTTRESS[0]},
            {OPEN_X0, LEAF_Z0, OPEN_X1, LEAF_Z1, DOOR_H}};
    }
}
