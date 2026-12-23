package mmorpg.core.field;

import java.util.ArrayList;
import java.util.List;

/**
 * 큰 상징물 둘레 뜰 (2026-12-03 빈 곳 점검 — 사용자 "세계수나 큰 저울 같은거는 퀄을 올려"). 섬 꾸밈이 비워 둔 세계수 둘레 (반지름 126) · 큰 저울 둘레 (105) 가
 * 빈 풀밭 (13,200 · 7,000 + 6,300칸²) 이었음.
 * <ul>
 * <li>세계수의 뜰 (마을 섬 0, −215): 땅 위로 드러난 큰 뿌리 일곱 (창백한 참나무 — 나무 줄기와 같은 재료 · 순례길을 아치로 넘음 · 이끼 · 늘어진 뿌리) · 순례길 (반지름 44 ·
 * 등 · 제물 단) · 우르드의 샘 (뿌리 하나가 물에 닿음 · 흰 진흙 테 · 세 노른 · 백조 둘) · 미미르의 샘 (우물 집 · 물 밑에 빛나는 오딘의 눈 · 돌 머리) · 나무 잎을 뜯는 네 사슴
 * (잎 돋은 뿔) · 룬 선돌 고리 (반지름 92) · 어린 세계수 숲 다섯 · 꽃 들 (나무 그늘 = 이끼 · 고사리)</li>
 * <li>저울의 뜰 (바위 나라 섬 2600, 2600 — 남북이 거울처럼 같음): 회의장 남 · 북 문에서 내려가는 계단 길 (가운데 물길 · 층마다 작은 폭포 · 타일 띠 · 등 기둥 · 측백 줄) ·
 * 끝 전망대 (오벨리스크 둘 · 작은 저울 · 걸상) · 양쪽 기하학 꽃밭 (여덟 갈래 별 · 고리 · 대각 무늬 — 회양목 울 · 꽃 색 띠) · 큰 추 넷 · 균형 바위</li>
 * </ul>
 * 낮은 바닥 (길 · 꽃 · 꽃밭) 은 칸마다 계산하는 조각 (맨 앞 — 다른 모든 것이 덮음), 서 있는 것은 설계 (Blueprint).
 */
final class FieldGrounds {
    private FieldGrounds() {}

    static double h(int a, int b, int salt) {
        return FieldNoise.hash(a, b, salt);
    }

    static double smooth(double e0, double e1, double v) {
        double t = Math.max(0, Math.min(1, (v - e0) / (e1 - e0)));
        return t * t * (3 - 2 * t);
    }

    static int ground(FieldTerrain t, int x, int z) {
        return FieldHel.ground(t, x, z);
    }

    /** 설계 +z 가 (dx, dz) 쪽을 보게 하는 앞 */
    static String faceToward(double dx, double dz) {
        if (Math.abs(dx) > Math.abs(dz)) return dx > 0 ? "east" : "west";
        return dz > 0 ? "south" : "north";
    }

    /**
     * 뜰 빈터 (FieldTerrain.sample 이 칸마다 부름 — 바이옴만 같은 지역 빈터로): 뜰은 칸마다 땅 위 한 칸 (꽃 · 길 · 꽃밭 · 산울타리) 을 바꾸고 샘 · 사슴 · 선돌을
     * 놓으므로 그 안에 바닐라 나무가 나면 줄기가 잘려 뜨거나 볼거리를 가림 (CI 47032013234 사진: 미미르의 샘이 마을 숲 바이옴에 묻힘).
     * 세계수 = 반지름 100 또는 꽃 들 가장자리 + 2 안, 큰 저울 = 반지름 104 안 (끝 전망대까지).
     */
    static boolean glade(FieldPlan.Site tree, FieldPlan.Site scale, FieldPlan.Island is, double x, double z) {
        if (tree != null && Math.abs(x - tree.x()) < 122 && Math.abs(z - tree.z()) < 122) {
            double cx = Math.floor(tree.x()) + 0.5;
            double cz = Math.floor(tree.z()) + 0.5;
            double r = Math.hypot(x + 0.5 - cx, z + 0.5 - cz);
            if (r < 100 || r < 122 && r < TreeMeadow.edge(Math.atan2(z + 0.5 - cz, x + 0.5 - cx)) + 2) return is != null && is.id().equals(tree.island());
        }
        if (scale != null && Math.abs(x - scale.x()) < 104 && Math.abs(z - scale.z()) < 104 && Math.hypot(x - scale.x(), z - scale.z()) < 104) {
            return is != null && is.id().equals(scale.island());
        }
        return false;
    }

    public static void build(FieldTerrain t, List<FieldBuild.Piece> pieces, List<Blueprint> bps) {
        FieldPlan.Site tree = t.plan().site("tree");
        // 2026-12-23 한마당: 세계수가 마을 한가운데 (FieldCapital 의 세계수 광장이 뜰) — 큰 뜰 (샘 · 선돌 · 숲) 은 짓지 않음
        if (tree != null && !FieldTerrain.treeInTown(t.plan())) worldTree(t, tree, pieces, bps);
        FieldPlan.Site scale = t.plan().site("sage_scale");
        if (scale != null) scaleGarden(t, scale, pieces, bps);
    }

    /** 반지름 r 둘레에서 길이 지나는 쪽 (라디안) */
    static List<Double> roadAngles(FieldTerrain t, double cx, double cz, double r) {
        List<Double> out = new ArrayList<>();
        FieldTerrain.Column c = new FieldTerrain.Column();
        boolean prev = false;
        double start = 0;
        int n = 360;
        boolean first = false;
        for (int i = 0; i <= n + 1; i++) {
            double a = 2 * Math.PI * (i % n) / n;
            t.sample((int) Math.floor(cx + Math.cos(a) * r), (int) Math.floor(cz + Math.sin(a) * r), c);
            boolean on = (c.flags & (FieldTerrain.ROAD | FieldTerrain.ROAD_EDGE)) != 0;
            if (i == 0) first = on;
            if (on && !prev) start = 2 * Math.PI * i / n;
            if (!on && prev && i > 0) out.add((start + 2 * Math.PI * (i - 1) / n) / 2);
            prev = on;
        }
        if (first && prev) out.add(start); // 0° 를 지나는 길
        return out;
    }

    static double angDist(double a, double b) {
        double d = Math.abs(a - b) % (2 * Math.PI);
        return Math.min(d, 2 * Math.PI - d);
    }

    /** a 가 막힌 쪽 (길 · 이미 쓴 자리) 에서 tol 안이면 비키게 (±5° 씩 · 45° 까지) */
    static double clearOf(double a, List<Double> blocked, double tol) {
        for (int k = 0; k <= 9; k++) {
            for (int sgn = -1; sgn <= 1; sgn += 2) {
                double b = a + sgn * k * Math.toRadians(5);
                boolean ok = true;
                for (double q : blocked) ok &= angDist(b, q) >= tol;
                if (ok) return b;
            }
        }
        return a;
    }

    // ================================================================== 세계수의 뜰

    static final double RING = 44;
    static final String WOOD = "minecraft:pale_oak_wood[axis=y]";

    static void worldTree(FieldTerrain t, FieldPlan.Site s, List<FieldBuild.Piece> pieces, List<Blueprint> bps) {
        int cx = (int) Math.floor(s.x());
        int cz = (int) Math.floor(s.z());
        int seed = 20261203;
        List<Double> roads = roadAngles(t, cx + 0.5, cz + 0.5, 52);
        List<Double> used = new ArrayList<>(roads);
        // 우르드의 샘 · 미미르의 샘 (길에서 25° 밖 · 서로 마주 봄)
        double aU = clearOf(Math.toRadians(20), used, Math.toRadians(25));
        used.add(aU);
        double aM = clearOf(aU + Math.PI, used, Math.toRadians(25));
        used.add(aM);
        double rU = 60;
        double rM = 64;
        int ux = (int) Math.round(cx + Math.cos(aU) * rU);
        int uz = (int) Math.round(cz + Math.sin(aU) * rU);
        int mx = (int) Math.round(cx + Math.cos(aM) * rM);
        int mz = (int) Math.round(cz + Math.sin(aM) * rM);
        double pondR = 7;

        // 낮은 바닥: 순례길 · 샘으로 가는 갈림길 · 꽃 들 · 나무 그늘 (맨 앞)
        List<double[]> spurs = new ArrayList<>();
        spurs.add(new double[] {cx + Math.cos(aU) * (RING + 1), cz + Math.sin(aU) * (RING + 1), cx + Math.cos(aU) * (rU - pondR - 1.5), cz + Math.sin(aU) * (rU - pondR - 1.5)});
        spurs.add(new double[] {cx + Math.cos(aM) * (RING + 1), cz + Math.sin(aM) * (RING + 1), cx + Math.cos(aM) * (rM - 4.5), cz + Math.sin(aM) * (rM - 4.5)});
        pieces.add(0, new TreeMeadow(t, cx + 0.5, cz + 0.5, spurs));

        Blueprint w = new Blueprint(0, 0, 0, "south"); // 세계 칸 그대로 (뿌리 · 샘)
        bps.add(w);

        // 큰 뿌리 일곱 (하나는 우르드의 샘 물에 닿고 하나는 미미르의 샘으로)
        List<Double> rootAs = new ArrayList<>();
        int n = 7;
        List<Double> rootBlock = new ArrayList<>(roads);
        for (int i = 0; i < n; i++) {
            double a0 = aU + 2 * Math.PI * i / n;
            int target = i == 0 ? 1 : 0;
            if (i != 0 && angDist(a0, aM) < Math.PI / n) {
                a0 = aM;
                target = 2;
            }
            if (target == 0) a0 = clearOf(a0, rootBlock, Math.toRadians(12));
            rootBlock.add(a0);
            rootAs.add(a0);
            double len = target == 1 ? rU - pondR + 2.5 : target == 2 ? rM - 5 : 50 + h(seed, i, 901) * 26;
            root(t, w, cx + 0.5, cz + 0.5, a0, len, target, seed + i * 31);
        }
        // 순례길 등 (30° 마다 · 길 · 뿌리 · 샘 쪽은 비움)
        List<Double> ringBlock = new ArrayList<>(roads);
        ringBlock.addAll(rootAs);
        ringBlock.add(aU);
        ringBlock.add(aM);
        for (int i = 0; i < 12; i++) {
            double a = 2 * Math.PI * i / 12 + Math.toRadians(7);
            boolean ok = true;
            for (double q : ringBlock) ok &= angDist(a, q) >= Math.toRadians(7);
            if (!ok) continue;
            int x = (int) Math.round(cx + 0.5 + Math.cos(a) * (RING + 3.2));
            int z = (int) Math.round(cz + 0.5 + Math.sin(a) * (RING + 3.2));
            Blueprint b = new Blueprint(x, ground(t, x, z), z, "south");
            if (i % 4 == 2) offering(b, seed + i);
            else pathLantern(b, seed + i);
            bps.add(b);
        }
        // 우르드의 샘
        urd(t, w, bps, ux, uz, pondR, aU, seed + 1);
        // 미미르의 샘 (앞 = 나무 쪽)
        int gm = ground(t, mx, mz);
        Blueprint mb = new Blueprint(mx, gm, mz, faceToward(cx - mx, cz - mz));
        mimir(mb, seed + 2);
        bps.add(mb);
        // 네 사슴 (나무를 봄 — 길 · 샘 · 뿌리에서 비킴)
        List<Double> stagBlock = new ArrayList<>(roads);
        stagBlock.add(aU);
        stagBlock.add(aM);
        for (int i = 0; i < 4; i++) {
            double a = clearOf(aU + Math.PI / 4 + i * Math.PI / 2, stagBlock, Math.toRadians(16));
            stagBlock.add(a);
            double r = 70 + h(seed, i, 902) * 6;
            int x = (int) Math.round(cx + 0.5 + Math.cos(a) * r);
            int z = (int) Math.round(cz + 0.5 + Math.sin(a) * r);
            Blueprint b = new Blueprint(x, ground(t, x, z), z, faceToward(cx - x, cz - z));
            stag(b, i % 2 == 0, seed + i * 7);
            bps.add(b);
        }
        // 룬 선돌 고리 (반지름 92 · 열둘 · 길은 비움 · 둘은 쓰러짐)
        for (int i = 0; i < 12; i++) {
            double a = 2 * Math.PI * i / 12 + (h(seed, i, 903) - 0.5) * 0.12;
            boolean ok = true;
            for (double q : roads) ok &= angDist(a, q) >= Math.toRadians(6);
            if (!ok) continue;
            int x = (int) Math.round(cx + 0.5 + Math.cos(a) * 92);
            int z = (int) Math.round(cz + 0.5 + Math.sin(a) * 92);
            Blueprint b = new Blueprint(x, ground(t, x, z), z, faceToward(cx - x, cz - z));
            runeStone(b, seed + i * 13, i == 3 || i == 8);
            bps.add(b);
        }
        // 사진첩 자리표 (fieldd 가 view_ · look_ 짝을 찍음 — 눈에서 약 5청크 안만 그려지므로 가까이)
        int gy = ground(t, cx, cz);
        double va = aU + 0.62;
        w.mark("view_tree", cx + 0.5 + Math.cos(va) * 70, gy + 30, cz + 0.5 + Math.sin(va) * 70, "north");
        w.mark("look_tree", cx + 0.5, gy + 6, cz + 0.5, "north");
        w.mark("view_urd", cx + 0.5 + Math.cos(aU - 0.3) * (rU + 15), gy + 10, cz + 0.5 + Math.sin(aU - 0.3) * (rU + 15), "north");
        w.mark("look_urd", ux + 0.5, gy + 2, uz + 0.5, "north");
        w.mark("view_mimir", cx + 0.5 + Math.cos(aM - 0.22) * (rM - 15), gy + 7, cz + 0.5 + Math.sin(aM - 0.22) * (rM - 15), "north");
        w.mark("look_mimir", cx + 0.5 + Math.cos(aM) * (rM + 4), gy + 3, cz + 0.5 + Math.sin(aM) * (rM + 4), "north");
        // 어린 세계수 숲 다섯 (반지름 100 ~ 122 · 사슴 사이 · 길에서 8칸)
        FieldTerrain.Column c = new FieldTerrain.Column();
        for (int i = 0; i < 5; i++) {
            double a = aU + Math.toRadians(36) + i * 2 * Math.PI / 5;
            for (int k = 0; k < 4; k++) {
                double r = 102 + h(seed, i * 5 + k, 904) * 18;
                double aa = a + (h(seed, i * 5 + k, 905) - 0.5) * 0.16;
                int x = (int) Math.round(cx + 0.5 + Math.cos(aa) * r);
                int z = (int) Math.round(cz + 0.5 + Math.sin(aa) * r);
                t.sample(x, z, c);
                if (!c.land() || c.hasWater() || (c.flags & (FieldTerrain.ROAD | FieldTerrain.ROAD_EDGE | FieldTerrain.RIVER)) != 0 || t.roadDistance(x, z) < 8) continue;
                Blueprint b = new Blueprint(x, c.ground, z, "south");
                youngTree(b, seed + i * 17 + k);
                bps.add(b);
            }
        }
    }

    /**
     * 큰 뿌리 하나: 줄기 밑 (반지름 9) 에서 바깥으로 구불구불 (굵기 3.1 → 0.8 · 대부분 땅에 반쯤 묻힘) · 순례길에서 아치로 솟아 길을 넘음 · 몇은 한 번 더 솟음 ·
     * 위 이끼 · 아치 밑 늘어진 뿌리 · 곁 진달래 덤불. target 1 = 우르드의 샘 물로 내려감, 2 = 미미르의 샘 곁
     */
    static void root(FieldTerrain t, Blueprint w, double cx, double cz, double a0, double len, int target, int seed) {
        double ph = h(seed, 1, 911) * 6.283;
        double ph2 = h(seed, 2, 911) * 6.283;
        double archR = 56 + h(seed, 3, 911) * 12;
        boolean arch2 = target == 0 && h(seed, 4, 911) < 0.6 && len > archR + 6;
        List<int[]> tops = new ArrayList<>();
        for (double r = 9; r <= len; r += 0.5) {
            double a = a0 + 0.2 * Math.sin(r / 11 + ph) * smooth(9, 20, r) * (target == 0 ? 1 : 1 - smooth(len - 22, len - 6, r)) + 0.07 * Math.sin(r / 4.3 + ph2);
            double px = cx + Math.cos(a) * r;
            double pz = cz + Math.sin(a) * r;
            double tk = Math.max(0.8, 3.1 - 2.2 * (r - 9) / Math.max(1, len - 9));
            double lift = -0.45 * tk;
            lift += 4.2 * Math.max(0, 1 - Math.pow((r - RING) / 5.5, 2)); // 순례길을 넘는 아치
            if (arch2) lift += 2.8 * Math.max(0, 1 - Math.pow((r - archR) / 4.5, 2));
            if (target == 1) lift -= 1.6 * smooth(len - 5, len, r); // 물로 들어감
            int gx = (int) Math.floor(px);
            int gz = (int) Math.floor(pz);
            int gp = ground(t, gx, gz);
            double py = gp + 0.5 + lift;
            int R = (int) Math.ceil(tk) + 1;
            for (int dx = -R; dx <= R; dx++) {
                for (int dy = -R; dy <= R; dy++) {
                    for (int dz = -R; dz <= R; dz++) {
                        double bx = Math.floor(px) + dx + 0.5;
                        double by = Math.floor(py) + dy + 0.5;
                        double bz = Math.floor(pz) + dz + 0.5;
                        double q = (bx - px) * (bx - px) + (by - py) * (by - py) + (bz - pz) * (bz - pz);
                        if (q <= tk * tk) w.set((int) Math.floor(bx), (int) Math.floor(by), (int) Math.floor(bz), WOOD);
                    }
                }
            }
            if (((int) (r * 2)) % 3 == 0) tops.add(new int[] {gx, (int) Math.floor(py + tk), gz, (int) Math.floor(py - tk), gp, (int) (r * 10)});
        }
        // 위 이끼 · 아치 밑 늘어진 뿌리 · 곁 덤불 (나무 몸통 뒤에 — 덮어쓰지 않게 마지막에)
        for (int[] q : tops) {
            double p = h(q[0], q[2], 912);
            if (p < 0.32) w.set(q[0], q[1] + 1, q[2], p < 0.08 ? "minecraft:flowering_azalea" : "minecraft:moss_carpet");
            if (q[3] - q[4] >= 2 && h(q[2], q[0], 913) < 0.45) w.set(q[0], q[3] - 1, q[2], "minecraft:hanging_roots");
            if (q[3] - q[4] < 1 && h(q[0] + 7, q[2], 914) < 0.05 && q[5] > 160) w.set(q[0] + 2, q[4] + 1, q[2], "minecraft:azalea");
        }
    }

    /** 순례길 등 (이끼 돌 받침 · 돌벽 기둥 · 등) */
    static void pathLantern(Blueprint b, int seed) {
        b.set(0, 0, 0, "minecraft:mossy_stone_bricks");
        b.fill(0, 1, 0, 0, 2, 0, "minecraft:mossy_stone_brick_wall");
        b.set(0, 3, 0, "minecraft:lantern[hanging=false]");
        if (h(seed, 1, 921) < 0.5) b.set(1, 1, 0, "minecraft:fern");
    }

    /** 제물 단 (이끼 돌 단 · 켠 양초 · 꽃 화분) */
    static void offering(Blueprint b, int seed) {
        b.fill(-1, 0, 0, 1, 0, 0, "minecraft:mossy_stone_bricks");
        b.set(-1, 1, 0, "minecraft:stone_brick_slab[type=bottom]");
        b.set(0, 1, 0, "minecraft:chiseled_stone_bricks");
        b.set(1, 1, 0, "minecraft:stone_brick_slab[type=bottom]");
        b.set(0, 2, 0, "minecraft:candle[candles=3,lit=true]");
        b.set(-1, 2, 0, "minecraft:potted_cornflower");
        b.set(1, 2, 0, "minecraft:potted_lily_of_the_valley");
        b.set(0, 1, 1, "minecraft:moss_carpet");
    }

    /** 우르드의 샘: 둥근 못 (반지름 7 · 깊이 2 · 바닥 진흙 · 연잎) · 흰 진흙 테 (방해석) · 이끼 · 반딧불이 덤불 · 세 노른 (바깥쪽 — 못을 봄) · 백조 둘 */
    static void urd(FieldTerrain t, Blueprint w, List<Blueprint> bps, int ux, int uz, double rp, double aU, int seed) {
        int wy = Integer.MAX_VALUE;
        for (int i = 0; i < 9; i++) {
            double a = Math.PI * 2 * i / 8;
            double r = i == 8 ? 0 : rp;
            wy = Math.min(wy, ground(t, (int) Math.round(ux + Math.cos(a) * r), (int) Math.round(uz + Math.sin(a) * r)));
        }
        int R = (int) Math.ceil(rp) + 3;
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                double d = Math.hypot(dx, dz) + 0.7 * (FieldNoise.hash(ux + dx, uz + dz, 931) - 0.5);
                int x = ux + dx;
                int z = uz + dz;
                if (d < rp) {
                    w.set(x, wy - 2, z, "minecraft:clay|minecraft:gravel|minecraft:clay");
                    w.fill(x, wy - 1, z, x, wy, z, "minecraft:water");
                    w.fill(x, wy + 1, z, x, wy + 3, z, "minecraft:air");
                    if (d < rp - 1 && FieldNoise.hash(x, z, 932) < 0.09) w.set(x, wy + 1, z, "minecraft:lily_pad");
                } else if (d < rp + 1.5) {
                    w.set(x, wy - 1, z, "minecraft:stone");
                    w.set(x, wy, z, "minecraft:calcite|minecraft:mossy_stone_bricks|minecraft:calcite|minecraft:stone_bricks|minecraft:calcite");
                    double p = FieldNoise.hash(x, z, 933);
                    w.set(x, wy + 1, z, p < 0.18 ? "minecraft:moss_carpet" : p < 0.24 ? "minecraft:firefly_bush" : p < 0.3 ? "minecraft:lily_of_the_valley" : "minecraft:air");
                }
            }
        }
        // 세 노른 석상 (바깥쪽 · 못을 봄): 우르드 (지난 — 잿빛 돌) · 베르단디 (지금 — 흰 돌) · 스쿨드 (올 — 검은 돌 · 너울)
        // (CI 47032013234 사진: 양털 옷 + 검은 두건이 멀리서 펭귄처럼 보임 → 옷과 두건을 같은 빛 돌로)
        String[][] norns = {{"minecraft:polished_andesite", "minecraft:andesite"}, {"minecraft:calcite", "minecraft:smooth_quartz"},
            {"minecraft:polished_deepslate", "minecraft:deepslate_tiles"}};
        for (int i = 0; i < 3; i++) {
            double a = aU + (i - 1) * 0.62;
            int x = (int) Math.round(ux + Math.cos(a) * (rp + 3.6));
            int z = (int) Math.round(uz + Math.sin(a) * (rp + 3.6));
            Blueprint b = new Blueprint(x, ground(t, x, z), z, faceToward(ux - x, uz - z));
            norn(b, norns[i][0], norns[i][1], i);
            bps.add(b);
        }
        // 백조 둘 (물 위)
        for (int i = 0; i < 2; i++) {
            int x = ux + (i == 0 ? -2 : 2);
            int z = uz + (i == 0 ? 1 : -2);
            Blueprint b = new Blueprint(x, wy, z, i == 0 ? "east" : "west");
            swan(b);
            bps.add(b);
        }
    }

    /** 노른 하나 (두건 쓴 긴 옷 · 높이 7 · 받침 · 옷자락 · 어깨 · 소매 · 얼굴은 두건 안 · 손에 등) */
    static void norn(Blueprint b, String robe, String hood, int which) {
        b.fill(-1, -2, -1, 1, 0, 1, "minecraft:mossy_stone_bricks");
        for (int y = 1; y <= 2; y++) {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (!(Math.abs(x) == 1 && Math.abs(z) == 1)) b.set(x, y, z, robe);
        }
        b.set(0, 3, 0, robe);
        b.set(-1, 3, 0, robe);
        b.set(1, 3, 0, robe);
        b.set(0, 3, -1, robe);
        b.set(0, 4, 0, robe);
        b.set(-1, 4, 0, robe);
        b.set(1, 4, 0, robe);
        // 소매 (앞으로 모은 손) · 등
        b.set(-1, 3, 1, robe);
        b.set(1, 3, 1, robe);
        b.set(0, 3, 1, which == 1 ? "minecraft:lantern[hanging=false]" : which == 0 ? "minecraft:soul_lantern[hanging=false]" : "minecraft:candle[candles=1,lit=true]");
        // 머리 (얼굴 = 방해석) · 두건
        b.set(0, 5, 0, "minecraft:calcite");
        b.set(-1, 5, 0, hood);
        b.set(1, 5, 0, hood);
        b.set(0, 5, -1, hood);
        b.set(0, 6, 0, hood);
        if (which == 2) b.set(0, 5, 1, "minecraft:black_stained_glass_pane"); // 너울
        b.set(0, 1, 2, "minecraft:candle[candles=2,lit=true]");
    }

    /** 백조 (흰 몸 둘 · 목 · 머리 · 꽁지) — 물 위 */
    static void swan(Blueprint b) {
        b.set(0, 0, 0, "minecraft:white_wool");
        b.set(0, 0, -1, "minecraft:white_wool");
        b.set(0, 1, -1, "minecraft:white_carpet");
        b.set(0, 1, 1, "minecraft:white_wool");
        b.set(0, 2, 1, "minecraft:white_wool");
        b.set(0, 2, 2, "minecraft:orange_carpet");
    }

    /**
     * 미미르의 샘 (앞 +z = 나무 쪽): 둥근 우물 (돌 테 두 단 · 깊이 4 · 물 밑에 빛나는 오딘의 눈 — 바다 랜턴) · 우물 집 (기둥 넷 · 가문비 지붕 · 매단 등 · 우물로 늘어진 사슬) ·
     * 뒤 (−z) 에 반쯤 묻힌 미미르의 머리 (돌 · 감은 눈 · 이끼 수염) · 룬 돌
     */
    static void mimir(Blueprint b, int seed) {
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                double d = Math.hypot(x, z);
                if (d < 2.2) {
                    b.set(x, -4, z, "minecraft:mossy_cobblestone");
                    b.fill(x, -3, z, x, 0, z, "minecraft:water");
                    b.fill(x, 1, z, x, 3, z, "minecraft:air");
                } else if (d < 3.6) {
                    b.fill(x, -4, z, x, 1, z, "minecraft:stone_bricks|minecraft:mossy_stone_bricks|minecraft:cracked_stone_bricks|minecraft:mossy_stone_bricks");
                    if (FieldNoise.hash(x, z, 941) < 0.7) b.set(x, 2, z, "minecraft:stone_brick_slab[type=bottom]");
                }
            }
        }
        b.set(0, -4, 0, "minecraft:sea_lantern"); // 오딘의 눈
        // 우물 집
        for (int[] p : new int[][] {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) b.fill(p[0], 1, p[1], p[0], 4, p[1], "minecraft:stripped_spruce_log[axis=y]");
        b.fill(-4, 5, -4, 4, 5, 4, "minecraft:spruce_slab[type=top]");
        for (int lv = 0; lv < 3; lv++) {
            int r = 3 - lv;
            int y = 6 + lv;
            for (int x = -r; x <= r; x++) {
                b.set(x, y, -r, "minecraft:spruce_stairs[facing=south]");
                b.set(x, y, r, "minecraft:spruce_stairs[facing=north]");
            }
            for (int z = -r + 1; z <= r - 1; z++) {
                b.set(-r, y, z, "minecraft:spruce_stairs[facing=east]");
                b.set(r, y, z, "minecraft:spruce_stairs[facing=west]");
            }
            if (r > 1) b.fill(-r + 1, y, -r + 1, r - 1, y, r - 1, "minecraft:spruce_planks");
        }
        b.set(0, 9, 0, "minecraft:spruce_slab[type=bottom]");
        b.set(0, 4, 0, "minecraft:lantern[hanging=true]");
        b.fill(1, 1, 0, 1, 4, 0, "minecraft:iron_chain[axis=y]");
        // 미미르의 머리 (뒤 z = −8 가운데 · 앞을 봄)
        int hz = -9;
        for (int x = -4; x <= 4; x++) {
            for (int y = -3; y <= 7; y++) {
                for (int z = hz - 4; z <= hz + 3; z++) {
                    double q = Math.pow(x / 3.6, 2) + Math.pow((y - 2.4) / 4.4, 2) + Math.pow((z - hz + 0.4) / 3.0, 2);
                    if (q <= 1 + 0.12 * (FieldNoise.hash(x * 3 + seed, y * 5 + z, 942) - 0.5)) {
                        b.set(x, y, z, y <= 0 && FieldNoise.hash(x, y + z, 943) < 0.5 ? "minecraft:mossy_cobblestone" : "minecraft:stone|minecraft:andesite|minecraft:stone");
                    }
                }
            }
        }
        int fz = hz + 3;
        // 이마 · 감은 눈 (어두운 줄) · 코 · 다문 입 · 이끼 수염
        b.fill(-2, 5, fz, 2, 5, fz, "minecraft:stone");
        b.set(-1, 4, fz, "minecraft:deepslate");
        b.set(-2, 4, fz, "minecraft:deepslate");
        b.set(1, 4, fz, "minecraft:deepslate");
        b.set(2, 4, fz, "minecraft:deepslate");
        b.fill(0, 2, fz, 0, 4, fz, "minecraft:stone");
        b.set(0, 3, fz + 1, "minecraft:stone");
        b.set(0, 2, fz + 1, "minecraft:stone_slab[type=top]");
        b.fill(-1, 1, fz, 1, 1, fz, "minecraft:deepslate");
        for (int x = -2; x <= 2; x++) {
            b.set(x, 0, fz, "minecraft:moss_block");
            if (Math.abs(x) <= 1) b.set(x, -1, fz + 1, "minecraft:moss_block");
            if (x == 0) b.set(x, -1, fz + 2, "minecraft:moss_block");
        }
        b.set(-3, 3, fz - 1, "minecraft:vine[south=true]");
        b.set(3, 2, fz - 1, "minecraft:vine[south=true]");
        for (int x = -2; x <= 2; x++) if (FieldNoise.hash(x, seed, 944) < 0.6) b.set(x, 7, hz + (x % 2), "minecraft:moss_carpet");
        b.set(1, 8, hz, "minecraft:fern");
        // 룬 돌 둘 (머리 곁)
        for (int sx = -1; sx <= 1; sx += 2) {
            b.fill(sx * 6, 0, hz + 1, sx * 6, 3, hz + 1, "minecraft:mossy_cobblestone|minecraft:stone|minecraft:andesite");
            b.set(sx * 6, 2, hz + 1, "minecraft:chiseled_stone_bricks");
            b.set(sx * 6, 2, hz + 2, "minecraft:glow_lichen[north=true]");
        }
    }

    /** 나무 잎을 뜯는 사슴 (앞 +z = 나무 · 길이 9 · 잎 돋은 뿔) — 서 있음 · 고개 숙임 */
    static void stag(Blueprint b, boolean alert, int seed) {
        String hide = "minecraft:stripped_spruce_wood";
        String leg = "minecraft:spruce_log[axis=y]";
        for (int sx = -1; sx <= 1; sx += 2) {
            b.fill(sx, 1, -2, sx, 3, -2, leg);
            b.fill(sx, 1, 2, sx, 3, 2, leg);
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -3; z <= 3; z++) {
                if (Math.abs(x) == 1 && Math.abs(z) == 3) continue;
                b.fill(x, 4, z, x, 5, z, hide);
            }
        }
        b.fill(0, 4, -2, 0, 4, 2, "minecraft:stripped_birch_wood"); // 흰 배
        b.set(0, 5, -4, "minecraft:white_wool"); // 꼬리
        for (int x = -1; x <= 1; x++) for (int z = -2; z <= 2; z++) if (FieldNoise.hash(x + seed, z, 951) < 0.35) b.set(x, 6, z, "minecraft:moss_carpet");
        int hy;
        int hz;
        if (alert) {
            b.set(0, 6, 3, hide);
            b.set(0, 7, 4, hide);
            b.set(0, 8, 4, hide);
            b.set(0, 8, 5, hide);
            b.set(0, 8, 6, "minecraft:stripped_birch_wood");
            hy = 9;
            hz = 5;
        } else {
            b.set(0, 4, 4, hide);
            b.set(0, 3, 5, hide);
            b.set(0, 2, 5, hide);
            b.set(0, 2, 6, hide);
            b.set(0, 1, 7, "minecraft:stripped_birch_wood");
            b.set(1, 1, 7, "minecraft:short_grass");
            hy = 3;
            hz = 5;
        }
        // 뿔 (가지 셋 · 끝에 잎)
        for (int sx = -1; sx <= 1; sx += 2) {
            int[][] pts = {{sx, hy, hz}, {sx, hy + 1, hz}, {2 * sx, hy + 2, hz}, {2 * sx, hy + 3, hz - 1}, {3 * sx, hy + 3, hz + 1}, {3 * sx, hy + 4, hz}, {2 * sx, hy + 4, hz - 2}};
            for (int[] p : pts) b.set(p[0], p[1], p[2], "minecraft:dark_oak_fence");
            b.set(3 * sx, hy + 5, hz, "minecraft:flowering_azalea_leaves[persistent=true]");
            b.set(2 * sx, hy + 5, hz - 2, "minecraft:azalea_leaves[persistent=true]");
            b.set(3 * sx, hy + 4, hz + 1, "minecraft:azalea_leaves[persistent=true]");
        }
        b.fill(-1, -2, -3, 1, 0, 3, "minecraft:dirt"); // 받침 (비탈에서 다리 밑이 뜨지 않게)
        b.set(-1, 0, 0, "minecraft:moss_block");
        b.set(1, 0, 1, "minecraft:moss_block");
    }

    /** 룬 선돌 (앞 +z = 나무 · 너비 2 · 높이 4 ~ 7 · 깎은 꼭대기 · 앞면 룬과 빛 이끼 · 밑 이끼) — fallen 이면 누운 돌 */
    static void runeStone(Blueprint b, int seed, boolean fallen) {
        String mat = "minecraft:stone|minecraft:andesite|minecraft:tuff|minecraft:mossy_cobblestone|minecraft:stone";
        if (fallen) {
            b.fill(-1, 0, -3, 0, 1, 3, mat);
            b.set(0, 2, 0, "minecraft:moss_carpet");
            b.set(-1, 2, 1, "minecraft:moss_carpet");
            b.set(0, 1, 4, "minecraft:chiseled_stone_bricks");
            return;
        }
        int H = 4 + (int) (h(seed, 1, 961) * 4);
        b.fill(-1, -2, 0, 0, H - 1, 0, mat);
        b.set(h(seed, 2, 961) < 0.5 ? -1 : 0, H, 0, mat);
        if (h(seed, 3, 961) < 0.5) b.fill(-1, -2, -1, 0, H / 2, -1, mat);
        int ry = H / 2 + 1;
        b.set(-1, ry, 0, "minecraft:chiseled_stone_bricks");
        b.set(-1, ry, 1, "minecraft:glow_lichen[north=true]");
        b.set(0, ry - 1, 1, "minecraft:glow_lichen[north=true]");
        b.set(-1, 1, 1, "minecraft:moss_carpet");
        b.set(0, 1, -1, "minecraft:fern");
    }

    /** 어린 세계수 (창백한 참나무 줄기 4 ~ 6 · 가지 · 진달래 잎 덩이 반지름 2.4 ~ 3.2 · 꽃 핀 잎 · 밑 이끼) */
    static void youngTree(Blueprint b, int seed) {
        int H = 4 + (int) (h(seed, 1, 971) * 3);
        b.fill(0, 1, 0, 0, H, 0, "minecraft:pale_oak_log[axis=y]");
        b.set(1, 1, 0, WOOD);
        b.set(0, 1, -1, WOOD);
        b.set(1, H - 1, 0, "minecraft:pale_oak_log[axis=x]");
        b.set(-1, H, 0, "minecraft:pale_oak_log[axis=x]");
        double r = 2.4 + h(seed, 2, 971) * 0.8;
        for (int x = -3; x <= 3; x++) {
            for (int y = -1; y <= 3; y++) {
                for (int z = -3; z <= 3; z++) {
                    double q = Math.hypot(x, z) / r + Math.abs(y - 0.8) / 2.3;
                    if (q > 1 + 0.25 * (FieldNoise.hash(x + seed, y * 7 + z, 972) - 0.5)) continue;
                    if (x == 0 && z == 0 && y < 1) continue;
                    b.set(x, H + y, z, FieldNoise.hash(x, y + z * 3, seed) < 0.3 ? "minecraft:flowering_azalea_leaves[persistent=true]" : "minecraft:azalea_leaves[persistent=true]");
                }
            }
        }
        b.set(1, 1, 1, "minecraft:moss_carpet");
        b.set(-1, 1, 1, "minecraft:moss_carpet");
    }

    /**
     * 세계수 둘레 낮은 바닥 (칸마다 · 맨 앞 조각): 반지름 22 ~ 36 나무 그늘 (이끼 땅 · 회토 · 이끼 깔개 · 고사리 · 반딧불이 덤불), 순례길 (반지름 44 · 폭 3 —
     * 흙길 · 거친 흙 · 이끼 돌 · 자갈) · 샘으로 가는 갈림길, 그 밖 반지름 124 까지 꽃 들 (덩이 무늬 · 지역마다 꽃 종류 · 드문 큰 꽃).
     */
    static final class TreeMeadow implements FieldBuild.Piece {
        final FieldTerrain t;
        final double cx;
        final double cz;
        final List<double[]> spurs;
        static final double OUT = 124;
        static final String[] FLOWERS = {"minecraft:cornflower", "minecraft:allium", "minecraft:oxeye_daisy", "minecraft:azure_bluet", "minecraft:lily_of_the_valley",
            "minecraft:dandelion", "minecraft:poppy", "minecraft:wildflowers[flower_amount=4,facing=north]", "minecraft:pink_petals[flower_amount=3,facing=east]"};

        TreeMeadow(FieldTerrain t, double cx, double cz, List<double[]> spurs) {
            this.t = t;
            this.cx = cx;
            this.cz = cz;
            this.spurs = spurs;
        }

        @Override
        public int minX() {
            return (int) Math.floor(cx - OUT - 2);
        }

        @Override
        public int maxX() {
            return (int) Math.ceil(cx + OUT + 2);
        }

        @Override
        public int minZ() {
            return (int) Math.floor(cz - OUT - 2);
        }

        @Override
        public int maxZ() {
            return (int) Math.ceil(cz + OUT + 2);
        }

        /** 꽃 들 바깥 가장자리 반지름 (방향 ang 마다 96 ± 22) */
        static double edge(double ang) {
            return 96 + 14 * Math.sin(3 * ang + 1.7) + 8 * FieldDecor.NOISE.noise(Math.cos(ang) * 2.1 + 5, Math.sin(ang) * 2.1 - 3);
        }

        boolean path(int x, int z, double r) {
            double wob = 0.5 * FieldDecor.NOISE.noise(x / 7.0, z / 7.0);
            if (Math.abs(r - RING) < 1.9 + wob) return true;
            for (double[] s : spurs) {
                double dx = s[2] - s[0];
                double dz = s[3] - s[1];
                double l2 = dx * dx + dz * dz;
                double u = Math.max(0, Math.min(1, ((x + 0.5 - s[0]) * dx + (z + 0.5 - s[1]) * dz) / l2));
                if (Math.hypot(x + 0.5 - (s[0] + u * dx), z + 0.5 - (s[1] + u * dz)) < 1.4 + wob * 0.5) return true;
            }
            return false;
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            double r = Math.hypot(x + 0.5 - cx, z + 0.5 - cz);
            if (r < 22 || r > OUT) return;
            if (!ground.land() || ground.hasWater() || (ground.flags & (FieldTerrain.ROAD | FieldTerrain.ROAD_EDGE | FieldTerrain.RIVER | FieldTerrain.LANDING)) != 0) return;
            int g = ground.ground;
            double p = FieldNoise.hash(x, z, 981);
            if (path(x, z, r)) {
                out.set(g, p < 0.62 ? "minecraft:dirt_path" : p < 0.82 ? "minecraft:coarse_dirt" : p < 0.92 ? "minecraft:mossy_cobblestone" : "minecraft:gravel");
                out.set(g + 1, "minecraft:air");
                return;
            }
            // 바깥 가장자리: 방향마다 흔들리는 반지름 (96 ± 22) 에서 18칸에 걸쳐 옅어짐 — 둥근 테두리 없이 섬 들로 섞임
            double edge = edge(Math.atan2(z + 0.5 - cz, x + 0.5 - cx));
            double fade = 1 - smooth(edge - 18, edge, r);
            if (fade <= 0) return;
            if (r < 36) {
                double m = FieldDecor.NOISE.noise(x / 6.0 + 11, z / 6.0 - 4);
                if (m > 0.1) out.set(g, "minecraft:moss_block");
                else if (m < -0.45) out.set(g, "minecraft:podzol");
                double q = FieldNoise.hash(z, x, 982);
                if (q < 0.3) out.set(g + 1, "minecraft:moss_carpet");
                else if (q < 0.42) out.set(g + 1, "minecraft:fern");
                else if (q < 0.45) out.set(g + 1, "minecraft:firefly_bush");
                else if (q < 0.5) out.set(g + 1, "minecraft:lily_of_the_valley");
                return;
            }
            // 꽃은 덩이(drift)로만: 무늬 값이 낮은 곳은 풀밭, 높은 곳만 꽃 — 고르게 뿌린 카펫처럼 보이지 않게
            double n1 = FieldDecor.NOISE.noise(x / 11.0 + 3, z / 11.0 - 7) + 0.25 * FieldDecor.NOISE.noise(x / 4.0 - 9, z / 4.0 + 2);
            double dens = Math.max(0, Math.min(0.36, (n1 - 0.08) * 0.8)) * fade;
            if (p > dens) {
                if (p < dens + 0.14 * fade) out.set(g + 1, FieldNoise.hash(z, x, 986) < 0.85 ? "minecraft:short_grass" : "minecraft:tall_grass[half=lower]");
                if (p < dens + 0.14 * fade && FieldNoise.hash(z, x, 986) >= 0.85) out.set(g + 2, "minecraft:tall_grass[half=upper]");
                return;
            }
            double n2 = FieldDecor.NOISE.noise(x / 27.0 - 11, z / 27.0 + 5);
            int k = Math.floorMod((int) Math.floor((n2 + 1) * 4.5 + FieldNoise.hash(x, z, 983) * 1.6), FLOWERS.length);
            if (FieldNoise.hash(z, x, 984) < 0.025) {
                String tall = new String[] {"lilac", "peony", "rose_bush"}[(int) (FieldNoise.hash(x, z, 985) * 3)];
                out.set(g + 1, "minecraft:" + tall + "[half=lower]");
                out.set(g + 2, "minecraft:" + tall + "[half=upper]");
                return;
            }
            out.set(g + 1, FLOWERS[k]);
        }
    }

    // ================================================================== 저울의 뜰

    static final String TILE = FieldNations.TILE;
    static final int WALK = 5; // 계단 길 반폭 (물길 1 · 둑 1 · 걷는 곳 2 · 타일 테 1)

    static void scaleGarden(FieldTerrain t, FieldPlan.Site s, List<FieldBuild.Piece> pieces, List<Blueprint> bps) {
        int cx = (int) Math.round(s.x());
        int cz = (int) Math.round(s.z());
        int gy = FieldCamps.plotY(t, s.id(), t.plan().sea + 40);
        int seed = 20261204;
        int uEnd = 90;
        // 남북 계단 길의 층 높이 (회의장에서 멀어질수록 낮아짐 · 한 칸씩)
        int[][] levels = new int[2][uEnd + 8];
        for (int side = 0; side < 2; side++) {
            int sg = side == 0 ? -1 : 1;
            int prev = gy;
            for (int u = 14; u < uEnd + 8; u++) {
                int nat = Integer.MAX_VALUE;
                for (int v = -WALK; v <= WALK; v += WALK) nat = Math.min(nat, ground(t, cx + v, cz + sg * u));
                int y = Math.min(prev, Math.max(nat, prev - 1));
                levels[side][u] = y;
                prev = y;
            }
        }
        pieces.add(0, new Parterre(t, cx, cz, uEnd));
        Blueprint w = new Blueprint(0, 0, 0, "south");
        bps.add(w);
        // 사진첩 자리표: 북쪽 계단 길 끝 쪽에서 회의장을 · 동쪽 꽃밭 위에서
        w.mark("view_scale", cx + 5.5, levels[0][75] + 14, cz - 74.5, "north");
        w.mark("look_scale", cx + 0.5, gy + 6, cz - 16.5, "north");
        w.mark("view_scale_garden", cx + 64.5, gy + 12, cz + 34.5, "north");
        w.mark("look_scale_garden", cx + 28.5, gy - 6, cz + 52.5, "north");
        for (int side = 0; side < 2; side++) {
            int sg = side == 0 ? -1 : 1;
            int[] lv = levels[side];
            for (int u = 14; u <= uEnd; u++) {
                int y = lv[u];
                int z = cz + sg * u;
                boolean step = u > 14 && lv[u - 1] > y;
                for (int v = -WALK; v <= WALK; v++) {
                    int x = cx + v;
                    int nat = ground(t, x, z);
                    w.fill(x, Math.min(nat, y) - 3, z, x, y - 1, z, "minecraft:sandstone");
                    if (nat > y) w.fill(x, y + 1, z, x, nat + 2, z, "minecraft:air");
                    else w.fill(x, y + 1, z, x, y + 3, z, "minecraft:air");
                    int av = Math.abs(v);
                    if (av <= 1) {
                        w.set(x, y - 1, z, "minecraft:smooth_sandstone");
                        w.set(x, y, z, "minecraft:water");
                        if (step) w.set(x, y + 1, z, "minecraft:water[level=8]"); // 층 사이 작은 폭포 (떨어지는 물)
                    } else if (av == 2) {
                        w.set(x, y, z, "minecraft:cut_sandstone");
                        if (step) w.set(x, y + 1, z, "minecraft:cut_sandstone"); // 폭포 둑 (물이 걷는 곳으로 번지지 않게)
                    } else if (av == WALK) {
                        w.set(x, y, z, TILE);
                    } else {
                        w.set(x, y, z, step ? "minecraft:smooth_sandstone_stairs[facing=" + (sg < 0 ? "south" : "north") + "]" : u % 6 == 0 ? "minecraft:cut_sandstone" : "minecraft:smooth_sandstone");
                        if (step) w.set(x, y - 1, z, "minecraft:smooth_sandstone");
                    }
                }
                // 등 기둥 (8칸마다 · 길 양옆) · 측백 (그 사이)
                if (u % 8 == 2) {
                    for (int sx = -1; sx <= 1; sx += 2) {
                        Blueprint b = new Blueprint(cx + sx * (WALK + 1), y, z, "south");
                        b.fill(0, -3, 0, 0, 0, 0, "minecraft:sandstone");
                        b.fill(0, 1, 0, 0, 2, 0, "minecraft:cut_sandstone");
                        b.set(0, 3, 0, TILE);
                        b.set(0, 4, 0, "minecraft:chiseled_sandstone");
                        b.set(0, 5, 0, "minecraft:lantern[hanging=false]");
                        bps.add(b);
                    }
                } else if (u % 8 == 6) {
                    for (int sx = -1; sx <= 1; sx += 2) {
                        int x = cx + sx * (WALK + 3);
                        Blueprint b = new Blueprint(x, ground(t, x, z), z, "south");
                        cypress(b, seed + u * 3 + sx);
                        bps.add(b);
                    }
                }
            }
            // 끝 전망대 (둥근 단 · 타일 테 · 금 가운데 · 오벨리스크 둘 · 작은 저울 · 걸상)
            int y = lv[uEnd];
            int ez = cz + sg * (uEnd + 6);
            Blueprint b = new Blueprint(cx, y, ez, side == 0 ? "north" : "south");
            terrace(t, b, cx, ez, y);
            bps.add(b);
            // 큰 추 둘 (길 양쪽 — 남북 같은 자리)
            for (int sx = -1; sx <= 1; sx += 2) {
                int x = cx + sx * 34;
                int z = cz + sg * 58;
                Blueprint wb = new Blueprint(x, ground(t, x, z), z, side == 0 ? "north" : "south");
                weight(wb, sx < 0 ? 1 : 2);
                bps.add(wb);
            }
            // 균형 바위 (가장자리 둘)
            for (int sx = -1; sx <= 1; sx += 2) {
                int x = cx + sx * 56;
                int z = cz + sg * 78;
                Blueprint rb = new Blueprint(x, ground(t, x, z), z, "south");
                stack(rb, seed + side * 7 + sx);
                bps.add(rb);
            }
        }
    }

    /** 측백 (곧은 잎 기둥 — 높이 8 · 가운데가 조금 굵음) */
    static void cypress(Blueprint b, int seed) {
        b.fill(0, -1, 0, 0, 1, 0, "minecraft:oak_log[axis=y]");
        int H = 7 + (int) (h(seed, 1, 991) * 2);
        for (int y = 2; y <= H; y++) {
            b.set(0, y, 0, "minecraft:azalea_leaves[persistent=true]");
            if (y >= 3 && y <= H - 2) {
                b.set(1, y, 0, "minecraft:azalea_leaves[persistent=true]");
                b.set(-1, y, 0, "minecraft:azalea_leaves[persistent=true]");
                b.set(0, y, 1, "minecraft:azalea_leaves[persistent=true]");
                b.set(0, y, -1, "minecraft:azalea_leaves[persistent=true]");
            }
        }
        b.set(0, H + 1, 0, "minecraft:azalea_leaves[persistent=true]");
    }

    /** 전망대 (반지름 6 · 앞 = 바깥) */
    static void terrace(FieldTerrain t, Blueprint b, int wx, int wz, int y) {
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                double d = Math.hypot(x, z);
                if (d > 6.4) continue;
                b.fill(x, -9, z, x, -1, z, "minecraft:sandstone");
                b.set(x, 0, z, d > 5.5 ? TILE : d < 1.5 ? FieldNations.GOLD : d > 3.5 && d < 4.5 ? "minecraft:cut_sandstone" : "minecraft:smooth_sandstone");
                b.fill(x, 1, z, x, 4, z, "minecraft:air");
            }
        }
        FieldDomains.obelisk(b, -4, 3, 7, "minecraft:cut_sandstone", "minecraft:smooth_sandstone|minecraft:sandstone", FieldNations.GOLD);
        FieldDomains.obelisk(b, 4, 3, 7, "minecraft:cut_sandstone", "minecraft:smooth_sandstone|minecraft:sandstone", FieldNations.GOLD);
        // 작은 저울 (가운데)
        b.fill(0, 1, 0, 0, 3, 0, "minecraft:sandstone_wall");
        b.fill(-2, 4, 0, 2, 4, 0, "minecraft:oak_fence");
        b.set(0, 4, 0, FieldNations.GOLD);
        b.set(-2, 3, 0, "minecraft:iron_chain[axis=y]");
        b.set(2, 3, 0, "minecraft:iron_chain[axis=y]");
        b.set(-2, 2, 0, "minecraft:cut_sandstone_slab[type=top]");
        b.set(2, 2, 0, "minecraft:cut_sandstone_slab[type=top]");
        // 걸상 (안을 봄)
        for (int x = -2; x <= 2; x++) b.set(x, 1, 5, "minecraft:smooth_sandstone_stairs[facing=south]");
    }

    /** 큰 추 (밑 7 × 7 → 위 3 × 3 · 금 띠 · 옆면 새김 · 위 고리 (사슬) · 밑 이끼) — 1 · 2 는 새김 수 */
    static void weight(Blueprint b, int mark) {
        String m = "minecraft:polished_andesite|minecraft:andesite|minecraft:polished_andesite";
        for (int y = -2; y <= 6; y++) {
            int r = y <= 3 ? 3 : y <= 5 ? 2 : 1;
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (r == 3 && Math.abs(x) == 3 && Math.abs(z) == 3) continue;
                    b.set(x, y, z, y == 3 ? FieldNations.GOLD : m);
                }
            }
        }
        for (int i = 0; i < mark; i++) {
            b.set(-mark / 2 + i, 2, 3, "minecraft:chiseled_stone_bricks");
            b.set(-mark / 2 + i, 2, -3, "minecraft:chiseled_stone_bricks");
        }
        b.set(-1, 7, 0, "minecraft:iron_chain[axis=y]");
        b.set(1, 7, 0, "minecraft:iron_chain[axis=y]");
        b.set(-1, 8, 0, "minecraft:iron_chain[axis=y]");
        b.set(1, 8, 0, "minecraft:iron_chain[axis=y]");
        b.set(0, 9, 0, "minecraft:iron_chain[axis=x]");
        b.set(-1, 9, 0, "minecraft:iron_chain[axis=x]");
        b.set(1, 9, 0, "minecraft:iron_chain[axis=x]");
        for (int[] p : new int[][] {{-3, 1}, {2, 3}, {3, -2}, {-1, -3}}) b.set(p[0] + Integer.signum(p[0]), 1, p[1], "minecraft:moss_carpet");
    }

    /** 균형 바위 (돌 셋이 줄어들며 얹힘) */
    static void stack(Blueprint b, int seed) {
        double y = 0;
        double r = 2.6;
        String[] mats = {"minecraft:sandstone|minecraft:smooth_sandstone", "minecraft:calcite|minecraft:diorite", "minecraft:smooth_sandstone|minecraft:cut_sandstone"};
        for (int s = 0; s < 3; s++) {
            double ry = r * 0.62;
            FieldClusters.blob(b, (h(seed, s, 995) - 0.5) * 0.8, y + ry, (h(seed, s, 996) - 0.5) * 0.8, r, ry, r * 0.9, mats[s], seed + s);
            y += ry * 2 + 0.3;
            b.set(0, (int) Math.round(y - 0.5), 0, "minecraft:andesite");
            r *= 0.7;
        }
    }

    /**
     * 저울의 뜰 꽃밭 (칸마다 · 맨 앞 조각): 계단 길 양쪽 (|v| 12 ~ 60 · 회의장에서 20 ~ 길 끝 − 4 · 반지름 92 안) 의 기하학 꽃밭 — 16칸마다 13 × 13 밭 (회양목 울 · 모서리 둥근 기둥),
     * 밭마다 무늬 (여덟 갈래 별 · 고리 · 대각) 와 꽃 색 둘셋, 밭 사이 모래 길. 남북 거울. 가파른 칸 · 길 · 접시 둘레는 비움.
     */
    static final class Parterre implements FieldBuild.Piece {
        final FieldTerrain t;
        final int cx;
        final int cz;
        final int uEnd;
        static final String[][] PALETTES = {
            {"minecraft:cornflower", "minecraft:oxeye_daisy", "minecraft:allium"},
            {"minecraft:red_tulip", "minecraft:white_tulip", "minecraft:pink_tulip"},
            {"minecraft:lily_of_the_valley", "minecraft:azure_bluet", "minecraft:blue_orchid"},
            {"minecraft:orange_tulip", "minecraft:dandelion", "minecraft:poppy"}};
        static final String HEDGE = "minecraft:azalea_leaves[persistent=true]";
        static final ThreadLocal<FieldTerrain.Column> COL = ThreadLocal.withInitial(FieldTerrain.Column::new);

        Parterre(FieldTerrain t, int cx, int cz, int uEnd) {
            this.t = t;
            this.cx = cx;
            this.cz = cz;
            this.uEnd = uEnd;
        }

        @Override
        public int minX() {
            return cx - 62;
        }

        @Override
        public int maxX() {
            return cx + 62;
        }

        @Override
        public int minZ() {
            return cz - 94;
        }

        @Override
        public int maxZ() {
            return cz + 94;
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            int v = x - cx;
            int u = Math.abs(z - cz);
            int av = Math.abs(v);
            if (av < 12 || av > 60 || u < 20 || u > uEnd - 4 || Math.hypot(v, z - cz) > 92) return;
            if (!ground.land() || ground.hasWater() || (ground.flags & (FieldTerrain.ROAD | FieldTerrain.ROAD_EDGE | FieldTerrain.RIVER | FieldTerrain.LANDING)) != 0) return;
            if (ground.floatTop > ground.floatBottom) return;
            // 접시 (거점) 둘레 · 계단 길 곁 측백 줄은 비움
            if (Math.hypot(av - 80, z - cz) < 30) return;
            // 가파르면 비움
            int g = ground.ground;
            FieldTerrain.Column c = COL.get();
            int gx = t.sample(x + 1, z, c).ground;
            int gz2 = t.sample(x, z + 1, c).ground;
            if (Math.abs(gx - g) > 1 || Math.abs(gz2 - g) > 1) return;
            // 밭 격자 (16칸 · 거울: |v| · u 로)
            int bi = Math.floorDiv(av - 12, 16);
            int bj = Math.floorDiv(u - 20, 16);
            int lx = (av - 12) - bi * 16 - 8;
            int lz = (u - 20) - bj * 16 - 8;
            int ax = Math.abs(lx);
            int az = Math.abs(lz);
            if (ax > 6 || az > 6) {
                // 밭 사이 길
                // 칸마다 계산하는 조각은 "a|b" 섞기를 모름 (CI 47032013234 unknown block) — 칸 해시로 고름
                out.set(g, FieldNoise.hash(x, z, 993) < 0.33 ? "minecraft:sandstone" : "minecraft:sand");
                out.set(g + 1, "minecraft:air");
                return;
            }
            int m = Math.max(ax, az);
            if (m == 6) {
                out.set(g, "minecraft:grass_block");
                out.set(g + 1, HEDGE);
                if (ax == 6 && az == 6) out.set(g + 2, HEDGE); // 모서리 기둥
                return;
            }
            String[] pal = PALETTES[Math.floorMod(bi * 3 + bj, PALETTES.length)];
            int type = Math.floorMod(bi + bj * 2, 3);
            String f;
            if (type == 0) {
                // 여덟 갈래 별 (네모 + 마름모) · 가운데 꽃 핀 진달래
                boolean star = ax + az <= 5 || m <= 3;
                f = m <= 0 ? "minecraft:flowering_azalea" : star ? (ax + az <= 2 ? pal[2] : pal[0]) : pal[1];
            } else if (type == 1) {
                // 고리 (체비쇼프 거리 띠)
                f = m == 0 ? "minecraft:flowering_azalea" : m == 4 ? HEDGE : pal[m % 3];
            } else {
                // 대각 (X 줄 회양목 · 네 쪽 꽃 색)
                f = ax == az ? HEDGE : (lx > 0) == (lz > 0) ? pal[0] : pal[1];
                if (m == 0) f = "minecraft:flowering_azalea";
            }
            out.set(g, "minecraft:grass_block");
            out.set(g + 1, f);
        }
    }
}
