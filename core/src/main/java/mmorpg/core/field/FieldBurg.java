package mmorpg.core.field;

import java.util.ArrayList;
import java.util.List;

/**
 * 2026-12-22 성채 마을 (사용자 "에초에 섬이 큰게 아니라 마을이나 성이 개작네 애네 좀 키우고 섬도 좀 줄이고"): 거점 · 작은 마을을 둘러싸는 새 동네.
 * <ul>
 * <li>성벽 (돌 · 사암 · 검은돌 — 걷는 길 · 성가퀴 / 통나무 울타리) 과 성문 (길이 성벽을 건너는 곳마다 — 문 위 들보 · 양옆 탑) · 벽 탑 (원뿔 지붕 또는 평평한 성가퀴)</li>
 * <li>본성 (성문 사이가 가장 넓게 빈 쪽 — 성벽에 걸쳐 섬 · 네 모서리 작은 탑 · 깃발 · 깃대)</li>
 * <li>길: 옛 거점 둘레 길 · 성문 길 · 성벽 안 둘레 길. 집: 둘레 길 양쪽 (성벽 쪽은 길을 보고 · 안쪽은 길을 보고) — 줄집 · 긴 집 · 흙벽돌 집 (섬마다)</li>
 * <li>빈 땅: 나무 · 꽃밭 · 짐 · 등</li>
 * </ul>
 * 가운데 (core 반지름 안) 의 옛 거점 건물 · NPC 자리표는 그대로 둠 (이 조각을 먼저 놓고 거점 설계가 덮음). 좌표: 북쪽 = −z, 동쪽 = +x, 각 0 = 동쪽 · π/2 = 남쪽.
 */
final class FieldBurg {
    private FieldBurg() {}

    /**
     * 차림: wall 성벽 몸 (| 섞음) · walk 성벽 위 · merlon 성가퀴 · trim 탑 띠 · 본성 모서리 · cone 탑 원뿔 지붕 (null = 평평한 성가퀴) · path 길 바닥 · banner 벽 깃발 ·
     * lamp 등 · house 집 (row 줄집 · long 긴 집 · adobe 흙벽돌 · mixed 줄집 + 긴 집) · palisade 통나무 울타리 · wallH 성벽 높이 · facades 줄집 차림 · styles 긴 집 차림 ·
     * yard 빈 땅 (tree 나무 · palm 야자 · spruce 가문비 · ember 화로).
     */
    record Theme(String wall, String walk, String merlon, String trim, String cone, String path, String banner, String lamp, String house, boolean palisade,
            int wallH, FieldRows.Facade[] facades, FieldTown.Style[] styles, String yard) {}

    static final FieldRows.Facade[] F = FieldRows.FACADES;

    /** 농장 섬 (올라프의 농가) — 돌 성벽 · 짙은 원뿔 지붕 · 흰 회벽 줄집과 긴 집 */
    static final Theme FARM = new Theme("minecraft:stone_bricks|minecraft:cobblestone|minecraft:stone_bricks|minecraft:mossy_stone_bricks|minecraft:andesite",
            "minecraft:stone_bricks", "minecraft:stone_bricks", "minecraft:polished_andesite", "minecraft:dark_oak_planks",
            "minecraft:dirt_path|minecraft:coarse_dirt|minecraft:dirt_path|minecraft:gravel|minecraft:dirt_path", "minecraft:yellow_wall_banner", "minecraft:lantern",
            "mixed", false, 8, new FieldRows.Facade[] {F[0], F[1], F[6], F[7], F[2]}, new FieldTown.Style[] {FieldTown.OAK, FieldTown.BIRCH, FieldTown.SPRUCE},
            "tree");
    /** 사막 섬 (라그나르의 오아시스) — 사암 성벽 · 평평한 성가퀴 탑 · 흙벽돌 집 · 야자 */
    static final Theme DESERT = new Theme("minecraft:sandstone|minecraft:smooth_sandstone|minecraft:sandstone|minecraft:cut_sandstone",
            "minecraft:smooth_sandstone", "minecraft:cut_sandstone", "minecraft:chiseled_sandstone", null,
            "minecraft:smooth_sandstone|minecraft:sand|minecraft:cut_sandstone|minecraft:smooth_sandstone", "minecraft:orange_wall_banner", "minecraft:lantern",
            "adobe", false, 8, F, new FieldTown.Style[] {FieldTown.OAK}, "palm");
    /** 바다 섬 (비요른의 항구) — 이끼 낀 돌 성벽 · 슬레이트 원뿔 · 가문비 줄집 */
    static final Theme HARBOR = new Theme("minecraft:stone_bricks|minecraft:mossy_stone_bricks|minecraft:cobblestone|minecraft:mossy_cobblestone",
            "minecraft:stone_bricks", "minecraft:mossy_stone_bricks", "minecraft:spruce_log[axis=y]", "minecraft:deepslate_tiles",
            "minecraft:cobblestone|minecraft:gravel|minecraft:andesite|minecraft:cobblestone", "minecraft:blue_wall_banner", "minecraft:lantern", "mixed", false, 7,
            new FieldRows.Facade[] {F[1], F[3], F[4], F[0]}, new FieldTown.Style[] {FieldTown.SPRUCE, FieldTown.DARK, FieldTown.BIRCH}, "tree");
    /** 북쪽 섬 (스카디의 사냥막) — 통나무 울타리 · 긴 집 · 가문비 */
    static final Theme NORTH = new Theme("minecraft:spruce_log[axis=y]", "minecraft:spruce_planks", "minecraft:spruce_fence", "minecraft:stripped_spruce_log[axis=y]",
            "minecraft:dark_oak_planks", "minecraft:gravel|minecraft:coarse_dirt|minecraft:packed_mud|minecraft:gravel", "minecraft:light_blue_wall_banner",
            "minecraft:lantern", "long", true, 6, new FieldRows.Facade[] {F[1], F[3]}, new FieldTown.Style[] {FieldTown.DARK, FieldTown.SPRUCE}, "spruce");
    /** 무스펠 섬 (불꽃 전초기지) — 검은돌 성벽 · 화로 */
    static final Theme EMBER = new Theme("minecraft:polished_blackstone_bricks|minecraft:cracked_polished_blackstone_bricks|minecraft:polished_blackstone_bricks|minecraft:blackstone",
            "minecraft:polished_blackstone", "minecraft:polished_blackstone_bricks", "minecraft:gilded_blackstone", "minecraft:deepslate_tiles",
            "minecraft:blackstone|minecraft:basalt[axis=y]|minecraft:polished_blackstone|minecraft:blackstone", "minecraft:red_wall_banner", "minecraft:lantern", "row",
            false, 8, new FieldRows.Facade[] {F[5], F[3],
                new FieldRows.Facade("minecraft:polished_blackstone_bricks|minecraft:blackstone", "minecraft:dark_oak_log", "minecraft:stripped_dark_oak_log",
                        "minecraft:red_nether_bricks", "minecraft:deepslate_tile_stairs", "minecraft:deepslate_tiles", "minecraft:dark_oak_door",
                        "minecraft:dark_oak_trapdoor", "minecraft:dark_oak_stairs")},
            new FieldTown.Style[] {FieldTown.DARK}, "ember");
    /** 작은 마을 — 낮은 통나무 울타리 · 긴 집 · 나무 */
    static final Theme HAMLET = new Theme("minecraft:oak_log[axis=y]", "minecraft:oak_planks", "minecraft:oak_fence", "minecraft:stripped_oak_log[axis=y]",
            "minecraft:dark_oak_planks", "minecraft:dirt_path|minecraft:coarse_dirt|minecraft:dirt_path|minecraft:dirt_path", "minecraft:white_wall_banner",
            "minecraft:lantern", "mixed", true, 3, new FieldRows.Facade[] {F[1], F[6], F[7], F[0]},
            new FieldTown.Style[] {FieldTown.OAK, FieldTown.SPRUCE, FieldTown.BIRCH, FieldTown.DARK}, "tree");

    static double h(long a, long b, int salt) {
        return FieldNoise.hash(a, b, salt);
    }

    /** 섞음 (a|b|c) 에서 칸마다 하나 */
    static String pick(String mix, int x, int y, int z) {
        if (mix.indexOf('|') < 0) return mix;
        String[] p = mix.split("\\|");
        return p[(int) (h(x * 31L + y, z, 9101) * p.length) % p.length];
    }

    /** 두 각의 차 (−π ~ π) */
    static double angDiff(double a, double b) {
        double d = (a - b) % (Math.PI * 2);
        if (d > Math.PI) d -= Math.PI * 2;
        if (d < -Math.PI) d += Math.PI * 2;
        return d;
    }

    /** 벡터 (vx, vz) 와 가장 가까운 네 방향 (앞이 볼 쪽) */
    static String cardinal(double vx, double vz) {
        if (Math.abs(vx) >= Math.abs(vz)) return vx > 0 ? "east" : "west";
        return vz > 0 ? "south" : "north";
    }

    // ------------------------------------------------------------------ 성문 자리

    /**
     * 성문 각: 길 (FieldTerrain 길) 이 성벽 고리 (반지름 R) 를 건너는 곳마다 (720 등분 — 이어진 구간의 가운데). extra 각 (항구의 바다 쪽 등) 도 더함 (이미 있는
     * 성문과 0.5 라디안 안이면 뺌). 하나도 없으면 섬 가운데 쪽과 그 반대.
     */
    static double[] gates(FieldTerrain t, int cx, int cz, int R, double toIsland, double... extra) {
        List<Double> out = new ArrayList<>();
        int n = 720;
        boolean[] on = new boolean[n];
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            on[i] = t.roadDistance(cx + Math.cos(a) * R, cz + Math.sin(a) * R) < 2.5;
        }
        int start = -1;
        for (int i = 0; i < n; i++) if (!on[i]) start = i;
        if (start >= 0) {
            int i = 0;
            while (i < n) {
                int k = (start + 1 + i) % n;
                if (!on[k]) {
                    i++;
                    continue;
                }
                int len = 0;
                while (len < n && on[(k + len) % n]) len++;
                double mid = Math.PI * 2 * (k + (len - 1) / 2.0) / n;
                add(out, mid);
                i += len;
            }
        }
        // 2026-12-23 덧붙인 성문 (항구 쪽 — 잔교 줄이 성벽과 만나는 곳) 은 이미 있는 성문과 성벽 위 6칸 안일 때만 합침 (예전 0.5 라디안 — 크게 비켜 잔교 앞이 성벽으로 막혔음)
        for (double e : extra) add(out, e, Math.min(0.5, 6.0 / Math.max(1, R)));
        if (out.isEmpty()) add(out, toIsland);
        if (out.size() < 2) add(out, out.get(0) + Math.PI);
        double[] r = new double[out.size()];
        for (int i = 0; i < r.length; i++) r[i] = out.get(i);
        return r;
    }

    private static void add(List<Double> list, double a) {
        add(list, a, 0.5);
    }

    private static void add(List<Double> list, double a, double merge) {
        for (double b : list) if (Math.abs(angDiff(a, b)) < merge) return;
        list.add(a);
    }

    /** 성문 사이 가장 넓은 빈 곳의 가운데 각 (본성 자리) */
    static double widestGap(double[] gates) {
        double best = -1;
        double at = 0;
        for (int i = 0; i < 360; i++) {
            double a = Math.PI * 2 * i / 360;
            double m = 9;
            for (double g : gates) m = Math.min(m, Math.abs(angDiff(a, g)));
            if (m > best) {
                best = m;
                at = a;
            }
        }
        return at;
    }

    // ------------------------------------------------------------------ 자리 차지 (집끼리 · 길과 겹치지 않게)

    static final class Grid {
        final int cx;
        final int cz;
        final int R;
        final boolean[] used;

        Grid(int cx, int cz, int R) {
            this.cx = cx;
            this.cz = cz;
            this.R = R;
            this.used = new boolean[(2 * R + 1) * (2 * R + 1)];
        }

        boolean free(int x1, int z1, int x2, int z2) {
            for (int x = x1; x <= x2; x++) {
                for (int z = z1; z <= z2; z++) {
                    int dx = x - cx;
                    int dz = z - cz;
                    if (Math.abs(dx) > R || Math.abs(dz) > R) return false;
                    if (used[(dx + R) * (2 * R + 1) + dz + R]) return false;
                }
            }
            return true;
        }

        void take(int x1, int z1, int x2, int z2) {
            for (int x = x1; x <= x2; x++) {
                for (int z = z1; z <= z2; z++) {
                    int dx = x - cx;
                    int dz = z - cz;
                    if (Math.abs(dx) <= R && Math.abs(dz) <= R) used[(dx + R) * (2 * R + 1) + dz + R] = true;
                }
            }
        }
    }

    // ------------------------------------------------------------------ 짓기

    /** 마을 모양 (반지름들) */
    record Plan(int cx, int cz, int g, int R, int core, double ringIn, double ringOut, double[] gates, double keepAt, boolean keep, double[][] rings,
            double[] alleys) {
        /** 칸 (거리 d) 이 둘레 길 위 */
        boolean onRing(double d) {
            for (double[] r : rings) if (d >= r[0] && d < r[1]) return true;
            return false;
        }
    }

    /**
     * 성채 마을 짓기. R = 성벽 가운데 줄의 반지름, core = 옛 거점이 차지한 반지름 (안 건드림), gates = 성문 각, keep = 본성을 지음. 성벽 · 길 조각은 pieces 에
     * (거점 설계보다 먼저 — 거점이 덮음), 탑 · 본성 · 집 · 꾸밈은 bps 에.
     */
    static void build(Theme th, int cx, int cz, int g, int R, int core, double[] gates, boolean keep, int seed, List<FieldBuild.Piece> pieces, List<Blueprint> bps) {
        // 둘레 길: 옛 거점 둘레 (core ~ core + 2.8) · 성벽 바로 안 (3칸) · 그 사이가 넓으면 가운데 둘레 길 하나 더 (띠마다 집 두 줄 — 바깥 길을 보는 줄 · 안 길을 보는 줄)
        double ringOut = R - 1.5;
        double ringIn = R - 4.5;
        List<double[]> rings = new ArrayList<>();
        rings.add(new double[] {core, core + 2.8});
        double span = ringIn - (core + 2.8);
        int mids = (int) Math.floor((span + 3) / 21.0) - 1;
        for (int i = 1; i <= mids; i++) {
            double m = core + 2.8 + span * i / (mids + 1);
            rings.add(new double[] {m - 1.5, m + 1.5});
        }
        rings.add(new double[] {ringIn, ringOut});
        double keepAt = widestGap(gates);
        // 골목: 성문 사이가 70° 넘게 비면 그 가운데 (본성 쪽은 빼고) — 옛 거점 둘레 길 ~ 성벽 안 길을 잇는 2칸 길
        List<Double> al = new ArrayList<>();
        double[] sorted = gates.clone();
        java.util.Arrays.sort(sorted);
        for (int i = 0; i < sorted.length; i++) {
            double a0 = sorted[i];
            double a1 = i + 1 < sorted.length ? sorted[i + 1] : sorted[0] + Math.PI * 2;
            double gap = a1 - a0;
            int k = (int) Math.floor(gap / Math.toRadians(70));
            for (int j = 1; j <= k; j++) {
                double a = a0 + gap * j / (k + 1);
                if (keep && Math.abs(angDiff(a, keepAt)) * R < 16) continue;
                al.add(a);
            }
        }
        double[] alleys = new double[al.size()];
        for (int i = 0; i < alleys.length; i++) alleys[i] = al.get(i);
        Plan p = new Plan(cx, cz, g, R, core, ringIn, ringOut, gates, keepAt, keep, rings.toArray(new double[0][]), alleys);
        pieces.add(new Ring(th, p));
        Grid occ = new Grid(cx, cz, R + 12);
        Grid streets = new Grid(cx, cz, R + 12);
        // 차지: 옛 거점 · 길 · 성벽 띠
        for (int dx = -R - 12; dx <= R + 12; dx++) {
            for (int dz = -R - 12; dz <= R + 12; dz++) {
                double d = Math.hypot(dx + 0.5, dz + 0.5);
                double ang = Math.atan2(dz + 0.5, dx + 0.5);
                boolean road = d >= core && d < ringOut && (p.onRing(d) || gateArc(gates, ang, d) <= 2.2 || gateArc(alleys, ang, d) <= 1.1);
                boolean street = d < core + 3 || d >= ringIn - 0.2 || p.onRing(d) || gateArc(gates, ang, d) <= 3.0 || gateArc(alleys, ang, d) <= 1.8;
                if (street) occ.take(cx + dx, cz + dz, cx + dx, cz + dz);
                if (road) streets.take(cx + dx, cz + dz, cx + dx, cz + dz);
            }
        }
        // 탑: 성문 양옆 · 성벽을 따라 (본성 · 성문 곁은 빼고)
        double tr = th.palisade() ? 2.5 : 3.5;
        boolean small = th.palisade() && th.wallH() <= 3; // 작은 마을: 성문 망루만 (요새처럼 보이지 않게)
        for (double ga : gates) {
            for (int side = -1; side <= 1; side += 2) {
                double a = ga + side * (2.6 + tr + 0.6) / R;
                tower(th, p, a, true, bps, occ);
            }
        }
        double step = small ? 1e9 : th.palisade() ? 34.0 : 40.0;
        int count = small ? 0 : (int) Math.max(4, Math.round(Math.PI * 2 * R / step));
        for (int i = 0; i < count; i++) {
            double a = keepAt + Math.PI * 2 * (i + 0.5) / count;
            boolean nearGate = false;
            for (double ga : gates) nearGate |= Math.abs(angDiff(a, ga)) * R < 14 + tr;
            if (nearGate || keep && Math.abs(angDiff(a, keepAt)) * R < 18) continue;
            tower(th, p, a, false, bps, occ);
        }
        // 본성 (성벽에 걸쳐 — 반은 밖)
        if (keep) {
            int kx = cx + (int) Math.round(Math.cos(keepAt) * (R + 1));
            int kz = cz + (int) Math.round(Math.sin(keepAt) * (R + 1));
            String face = cardinal(-Math.cos(keepAt), -Math.sin(keepAt));
            Blueprint kb = new Blueprint(kx, g, kz, face);
            keep(kb, th, seed);
            bps.add(kb);
            occ.take(kx - 10, kz - 10, kx + 10, kz + 10);
        }
        // 집: 성벽 쪽 띠 (길을 봄 — 안쪽으로) · 안쪽 띠 (둘레 길을 봄 — 바깥으로). 2026-12-22 집끼리 1칸 넘게 띄움 (built — 집만 보는 자리표)
        int[] n = {seed * 1000};
        Grid built = new Grid(cx, cz, R + 12);
        for (int i = 0; i + 1 < p.rings().length; i++) {
            double b0 = p.rings()[i][1] + 0.5;
            double b1 = p.rings()[i + 1][0] - 0.5;
            houses(th, p, occ, built, b0, b1, false, n, bps);
            houses(th, p, occ, built, b0, b1, true, n, bps);
        }
        backfill(th, p, occ, built, streets, n, bps);
        // 등 · 빈 땅 꾸밈
        lamps(th, p, occ, bps);
        yards(th, p, occ, seed, bps);
    }

    /** 성문까지 호 길이 (가장 가까운 성문) */
    static double gateArc(double[] gates, double ang, double d) {
        double best = 1e9;
        for (double ga : gates) best = Math.min(best, Math.abs(Math.sin(angDiff(ang, ga))) * d + (Math.abs(angDiff(ang, ga)) > Math.PI / 2 ? 1e9 : 0));
        return best;
    }

    // ------------------------------------------------------------------ 성벽 · 길 (칸마다)

    static final class Ring implements FieldBuild.Piece {
        final Theme th;
        final Plan p;

        Ring(Theme th, Plan p) {
            this.th = th;
            this.p = p;
        }

        @Override
        public int minX() {
            return p.cx() - p.R() - 3;
        }

        @Override
        public int maxX() {
            return p.cx() + p.R() + 3;
        }

        @Override
        public int minZ() {
            return p.cz() - p.R() - 3;
        }

        @Override
        public int maxZ() {
            return p.cz() + p.R() + 3;
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            double dx = x + 0.5 - p.cx();
            double dz = z + 0.5 - p.cz();
            double d = Math.hypot(dx, dz);
            if (d > p.R() + 2.5 || !ground.land() || ground.hasWater()) return;
            int gy = ground.ground;
            double ang = Math.atan2(dz, dx);
            double arc = gateArc(p.gates(), ang, d);
            boolean radial = d >= p.core() && arc <= 2.2;
            boolean alley = d >= p.core() && d < p.ringOut() && gateArc(p.alleys(), ang, d) <= 1.1;
            if (radial || alley || p.onRing(d)) out.set(gy, pick(th.path(), x, gy, z));
            int H = th.wallH();
            if (th.palisade()) {
                if (d < p.R() - 0.5 || d >= p.R() + 0.5) return;
                if (arc <= 2.6) {
                    out.set(gy, pick(th.path(), x, gy, z));
                    return;
                }
                for (int y = gy + 1; y <= gy + H; y++) out.set(y, th.wall());
                int k = (int) Math.floor(ang * p.R());
                if (Math.floorMod(k, 2) == 0) out.set(gy + H + 1, th.merlon());
                return;
            }
            if (d < p.R() - 1.5 || d >= p.R() + 1.5) return;
            boolean gate = arc <= 2.6;
            int top = gy + H;
            int from = gate ? gy + 6 : gy + 1;
            if (gate) out.set(gy, pick(th.path(), x, gy, z));
            for (int y = from; y <= top; y++) out.set(y, pick(th.wall(), x, y, z));
            if (gate) out.set(from, th.trim());
            if (d >= p.R() + 0.5) {
                out.set(top + 1, th.merlon());
                int k = (int) Math.floor(ang * (p.R() + 1) / 2);
                if (Math.floorMod(k, 2) == 0) out.set(top + 2, th.merlon());
            } else {
                out.set(top, th.walk());
            }
        }
    }

    // ------------------------------------------------------------------ 탑

    /** 성벽 위 탑 (각 a — 성벽 가운데 줄) · gateSide = 성문 곁 (조금 높고 깃발) */
    static void tower(Theme th, Plan p, double a, boolean gateSide, List<Blueprint> bps, Grid occ) {
        int x = p.cx() + (int) Math.round(Math.cos(a) * p.R());
        int z = p.cz() + (int) Math.round(Math.sin(a) * p.R());
        String out = cardinal(Math.cos(a), Math.sin(a));
        Blueprint b = new Blueprint(x, p.g(), z, out);
        if (th.palisade()) {
            logTower(b, th, th.wallH() + (gateSide ? 5 : 3), gateSide);
            bps.add(b);
            occ.take(x - 3, z - 3, x + 3, z + 3);
            return;
        }
        int H = th.wallH() + (gateSide ? 6 : 5);
        round(b, th, 3, H, gateSide);
        bps.add(b);
        occ.take(x - 5, z - 5, x + 5, z + 5);
    }

    /** 둥근 탑: 반지름 r · 높이 H (성가퀴 둘레 · 원뿔 지붕 또는 평평) · 활 쏘는 틈 · 띠 · 깃발 (설계 +z = 바깥) */
    static void round(Blueprint b, Theme th, int r, int H, boolean banner) {
        double ro = r + 0.4;
        for (int x = -r - 2; x <= r + 2; x++) {
            for (int z = -r - 2; z <= r + 2; z++) {
                double d = Math.hypot(x, z);
                if (d <= ro) {
                    b.fill(x, -8, z, x, 0, z, "minecraft:cobblestone");
                    b.fill(x, 1, z, x, H, z, th.wall());
                    if (d > ro - 1.1) b.set(x, H - 3, z, th.trim());
                }
                // 성가퀴 (한 칸 밖으로 내밂)
                if (d > ro && d <= ro + 1.05) {
                    b.set(x, H, z, th.walk());
                    b.set(x, H + 1, z, th.merlon());
                    if (Math.floorMod(x + z, 2) == 0) b.set(x, H + 2, z, th.merlon());
                }
                if (d <= ro) b.set(x, H, z, th.walk());
                // 원뿔 지붕
                if (th.cone() != null && d <= ro + 0.6) {
                    int ry = H + 2 + (int) Math.round((ro + 0.6 - d) * 1.7);
                    b.fill(x, H + 1, z, x, ry, z, th.cone());
                }
            }
        }
        if (th.cone() != null) {
            int peak = H + 2 + (int) Math.round((ro + 0.6) * 1.7);
            b.set(0, peak + 1, 0, "minecraft:lightning_rod[facing=up]");
        } else {
            b.set(0, H + 1, 0, "minecraft:campfire[lit=true,signal_fire=false]");
        }
        // 활 쏘는 틈 (바깥 · 양옆) · 깃발 (바깥)
        for (int y : new int[] {4, 8}) {
            if (y >= H - 2) continue;
            b.set(0, y, r, "minecraft:air");
            b.set(0, y + 1, r, "minecraft:air");
            b.set(r, y, 0, "minecraft:air");
            b.set(-r, y, 0, "minecraft:air");
        }
        if (banner) b.set(0, H - 2, r + 1, th.banner() + "[facing=south]");
        // 등 (성가퀴 밑에 매달림 — 바깥 양옆)
        b.set(2, H - 1, r, th.lamp() + "[hanging=true]");
        b.set(-2, H - 1, r, th.lamp() + "[hanging=true]");
    }

    /** 통나무 망루 (울타리 위): 3 × 3 통나무 기둥 · 5 × 5 발판 · 울타리 난간 · 지붕 · 매단 등 · 깃발 (설계 +z = 바깥) */
    static void logTower(Blueprint b, Theme th, int h, boolean banner) {
        String wood = th.wall().contains("spruce") ? "spruce" : "oak";
        b.fill(-1, -6, -1, 1, h, 1, "minecraft:" + wood + "_log[axis=y]");
        b.fill(-2, h + 1, -2, 2, h + 1, 2, "minecraft:" + wood + "_planks");
        b.walls(-2, h + 2, -2, 2, h + 2, 2, "minecraft:" + wood + "_fence");
        for (int[] c : new int[][] {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) b.fill(c[0], h + 2, c[1], c[0], h + 4, c[1], "minecraft:" + wood + "_log[axis=y]");
        b.fill(-3, h + 5, -3, 3, h + 5, 3, "minecraft:" + wood + "_slab[type=bottom]");
        b.fill(-2, h + 5, -2, 2, h + 5, 2, "minecraft:" + wood + "_planks");
        b.fill(-1, h + 6, -1, 1, h + 6, 1, "minecraft:" + wood + "_slab[type=bottom]");
        b.set(0, h + 6, 0, "minecraft:" + wood + "_planks");
        b.set(0, h + 4, 0, th.lamp() + "[hanging=true]");
        if (banner) b.set(0, h, 2, th.banner() + "[facing=south]");
    }

    // ------------------------------------------------------------------ 본성

    /** 본성: 15 × 15 · 높이 19 (네 모서리 둥근 작은 탑 · 성가퀴 · 깃대) — 설계 +z (남쪽) 가 마을 가운데 쪽 (문) */
    static void keep(Blueprint b, Theme th, int seed) {
        int S = 7;
        int H = 19;
        b.air(-S - 3, 1, -S - 3, S + 3, H + 12, S + 3);
        b.fill(-S, -12, -S, S, 0, S, "minecraft:cobblestone");
        b.walls(-S, 1, -S, S, H, S, th.wall());
        b.fill(-S + 1, 1, -S + 1, S - 1, H - 1, S - 1, "minecraft:air");
        for (int y : new int[] {6, 12}) b.fill(-S + 1, y, -S + 1, S - 1, y, S - 1, "minecraft:spruce_planks");
        b.fill(-S, H, -S, S, H, S, th.walk());
        // 띠 (층마다) · 성가퀴
        for (int y : new int[] {6, 12}) {
            b.fill(-S, y, -S, S, y, -S, th.trim());
            b.fill(-S, y, S, S, y, S, th.trim());
            b.fill(-S, y, -S, -S, y, S, th.trim());
            b.fill(S, y, -S, S, y, S, th.trim());
        }
        for (int i = -S; i <= S; i++) {
            for (int[] e : new int[][] {{i, -S - 1}, {i, S + 1}, {-S - 1, i}, {S + 1, i}}) {
                b.set(e[0], H, e[1], th.walk());
                b.set(e[0], H + 1, e[1], th.merlon());
                if (Math.floorMod(i, 2) == 0) b.set(e[0], H + 2, e[1], th.merlon());
            }
        }
        // 모서리 탑 (반지름 2 · 높이 H + 5)
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int ox = sx * S;
                int oz = sz * S;
                for (int x = -3; x <= 3; x++) {
                    for (int z = -3; z <= 3; z++) {
                        double d = Math.hypot(x, z);
                        if (d > 2.5) continue;
                        b.fill(ox + x, -12, oz + z, ox + x, H + 4, oz + z, th.wall());
                        b.set(ox + x, H + 4, oz + z, th.walk());
                        if (d > 1.5) {
                            b.set(ox + x, H + 5, oz + z, th.merlon());
                            if (th.cone() != null) b.fill(ox + x, H + 5, oz + z, ox + x, H + 6, oz + z, th.cone());
                        } else if (th.cone() != null) {
                            b.fill(ox + x, H + 5, oz + z, ox + x, H + 7 + (d < 0.5 ? 2 : 0), oz + z, th.cone());
                        }
                    }
                }
                b.set(ox + sx * 2, H - 4, oz + sz * 2, "minecraft:air");
            }
        }
        // 창 (활 틈 · 위층 유리) · 문 (남쪽 3칸 아치) · 깃발 · 등
        for (int y : new int[] {3, 9, 15}) {
            for (int x : new int[] {-3, 3}) {
                b.fill(x, y, -S, x, y + 1, -S, y == 15 ? "minecraft:glass_pane" : "minecraft:iron_bars");
                b.fill(x, y, S, x, y + 1, S, y == 15 ? "minecraft:glass_pane" : "minecraft:iron_bars");
                b.fill(-S, y, x, -S, y + 1, x, "minecraft:iron_bars");
                b.fill(S, y, x, S, y + 1, x, "minecraft:iron_bars");
            }
        }
        b.fill(-1, 1, S, 1, 4, S, "minecraft:air");
        b.set(0, 5, S, th.trim());
        b.set(-1, 1, S, "minecraft:spruce_door[facing=south,half=lower,hinge=left,open=true]");
        b.set(-1, 2, S, "minecraft:spruce_door[facing=south,half=upper,hinge=left,open=true]");
        b.set(1, 1, S, "minecraft:spruce_door[facing=south,half=lower,hinge=right,open=true]");
        b.set(1, 2, S, "minecraft:spruce_door[facing=south,half=upper,hinge=right,open=true]");
        b.fill(-2, 0, S + 1, 2, 0, S + 3, "minecraft:polished_andesite");
        for (int x : new int[] {-3, 3}) {
            b.set(x, 7, S + 1, th.banner() + "[facing=south]");
            b.set(x, 4, S + 1, th.lamp() + "[hanging=false]");
        }
        b.set(0, 14, S + 1, th.banner() + "[facing=south]");
        b.set(0, 13, -S - 1, th.banner() + "[facing=north]");
        // 깃대
        b.fill(0, H + 1, 0, 0, H + 8, 0, "minecraft:spruce_fence");
        b.set(1, H + 7, 0, th.banner() + "[facing=east]");
        b.set(-1, H + 7, 0, th.banner() + "[facing=west]");
        // 안: 등 · 탁자 · 붉은 깔개
        for (int y : new int[] {5, 11, 17}) b.set(0, y, 0, "minecraft:lantern[hanging=true]");
        b.fill(-1, 1, -S + 2, 1, 1, S - 2, "minecraft:red_carpet");
    }

    // ------------------------------------------------------------------ 집

    /**
     * 2026-12-22 사용자 "건물들도 너무 따닥따닥 안붙여두고 살짝 한두칸씩은 띄어도 될듯": 집과 집 사이 1칸 넘게 (HOUSE_MARGIN — built 로 봄), 띠를 따라 다음 집은
     * 2칸쯤 뒤에서 (HOUSE_STEP)
     */
    static final int HOUSE_MARGIN = 1;
    static final double HOUSE_STEP = 2.2;

    static boolean apart(Grid built, int[] r) {
        return built.free(r[0] - HOUSE_MARGIN, r[1] - HOUSE_MARGIN, r[2] + HOUSE_MARGIN, r[3] + HOUSE_MARGIN);
    }

    /** 띠 [b0, b1] 를 따라 돌며 집을 놓음 (inward = 문이 가운데 쪽 — 앞이 b0 쪽 길) */
    static void houses(Theme th, Plan p, Grid occ, Grid built, double b0, double b1, boolean inward, int[] n, List<Blueprint> bps) {
        double rf = inward ? b0 + 0.5 : b1 - 0.5;
        double a = 0;
        double start = h(p.cx(), p.cz() + (inward ? 1 : 2), 9201) * Math.PI * 2;
        while (a < Math.PI * 2) {
            double ang = start + a;
            double vx = inward ? -Math.cos(ang) : Math.cos(ang);
            double vz = inward ? -Math.sin(ang) : Math.sin(ang);
            String facing = cardinal(vx, vz);
            boolean placed = false;
            String kind = kindOf(th, n[0]);
            int[][] sizes = sizes(kind);
            // 비스듬한 자리 (네 방향만 돌 수 있음): 앞 모서리가 길로 나오면 문을 1 ~ 3칸 뒤로 (작은 앞마당)
            for (int back = 0; back <= 3 && !placed; back++) {
                double rr = inward ? rf + back : rf - back;
                int fx = p.cx() + (int) Math.floor(Math.cos(ang) * rr);
                int fz = p.cz() + (int) Math.floor(Math.sin(ang) * rr);
                for (int[] sz : sizes) {
                    int W = sz[0];
                    for (int D = sz[1]; D >= sz[2] && !placed; D--) {
                        int[] r = FieldCity.footprint(fx, fz, facing, W, D);
                        if (!within(r, p, b0, b1) || !occ.free(r[0], r[1], r[2], r[3]) || !apart(built, r)) continue;
                        Blueprint bp = FieldTown.front(fx, p.g(), fz, facing, W, D);
                        house(th, kind, bp, W, D, n[0]++);
                        bps.add(bp);
                        occ.take(r[0], r[1], r[2], r[3]);
                        built.take(r[0], r[1], r[2], r[3]);
                        int[] door = doorCell(fx, fz, facing);
                        occ.take(door[0], door[1], door[0], door[1]);
                        a += (W + HOUSE_STEP) / rf;
                        placed = true;
                    }
                    if (placed) break;
                }
            }
            if (!placed) a += 1.0 / rf;
        }
    }

    static int[][] sizes(String kind) {
        return switch (kind) {
            case "long" -> new int[][] {{9, 13, 9}, {7, 11, 8}, {7, 9, 8}};
            case "adobe" -> new int[][] {{7, 9, 6}, {9, 9, 7}, {5, 7, 5}};
            default -> new int[][] {{7, 10, 7}, {9, 10, 7}, {5, 9, 7}};
        };
    }

    /** 문 앞 칸 (front 칸 바로 앞) */
    static int[] doorCell(int fx, int fz, String facing) {
        return switch (facing) {
            case "north" -> new int[] {fx, fz - 1};
            case "east" -> new int[] {fx + 1, fz};
            case "west" -> new int[] {fx - 1, fz};
            default -> new int[] {fx, fz + 1};
        };
    }

    /**
     * 빈 땅 채우기 (FieldCity.backfill 과 같은 방식): 3칸 격자를 돌며 작은 집 (7 × 8 · 5 × 7 · 7 × 9) 을 네 방향 가운데 문 앞 칸이 길이거나 빈 쪽으로 놓음 —
     * 문 앞 칸은 차지해 둠 (뒤에 놓는 집이 문을 막지 않게).
     */
    static void backfill(Theme th, Plan p, Grid occ, Grid built, Grid streets, int[] n, List<Blueprint> bps) {
        String[] facings = {"south", "east", "north", "west"};
        for (int gx = -p.R(); gx <= p.R(); gx += 3) {
            for (int gz = -p.R(); gz <= p.R(); gz += 3) {
                int fx = p.cx() + gx;
                int fz = p.cz() + gz;
                double d = Math.hypot(gx + 0.5, gz + 0.5);
                if (d < p.core() + 4 || d > p.ringIn() - 2) continue;
                boolean placed = false;
                String kind = kindOf(th, n[0]);
                int[][] small = kind.equals("adobe") ? new int[][] {{7, 7}, {5, 6}} : kind.equals("long") ? new int[][] {{7, 9}, {7, 8}} : new int[][] {{7, 8}, {5, 7}, {7, 9}};
                for (int[] sz : small) {
                    if (placed) break;
                    int start = (int) (h(gx, gz, 9501) * 4);
                    for (int k = 0; k < 4 && !placed; k++) {
                        String facing = facings[(start + k) % 4];
                        int[] r = FieldCity.footprint(fx, fz, facing, sz[0], sz[1]);
                        if (!within(r, p, p.core() + 3.5, p.ringIn() - 0.5) || !occ.free(r[0], r[1], r[2], r[3]) || !apart(built, r)) continue;
                        int[] door = doorCell(fx, fz, facing);
                        boolean street = !streets.free(door[0], door[1], door[0], door[1]);
                        if (!street && !occ.free(door[0], door[1], door[0], door[1])) continue;
                        Blueprint bp = FieldTown.front(fx, p.g(), fz, facing, sz[0], sz[1]);
                        house(th, kind, bp, sz[0], sz[1], n[0]++);
                        bps.add(bp);
                        occ.take(r[0], r[1], r[2], r[3]);
                        built.take(r[0], r[1], r[2], r[3]);
                        occ.take(door[0], door[1], door[0], door[1]);
                        placed = true;
                    }
                }
            }
        }
    }

    static String kindOf(Theme th, int n) {
        if (!th.house().equals("mixed")) return th.house();
        return h(n, 3, 9202) < 0.62 ? "row" : "long";
    }

    /** 네 모서리가 모두 띠 안 */
    static boolean within(int[] r, Plan p, double b0, double b1) {
        for (int[] c : new int[][] {{r[0], r[1]}, {r[2], r[1]}, {r[0], r[3]}, {r[2], r[3]}}) {
            double d = Math.hypot(c[0] + 0.5 - p.cx(), c[1] + 0.5 - p.cz());
            if (d < b0 - 0.6 || d > b1 + 0.6) return false;
        }
        return true;
    }

    static void house(Theme th, String kind, Blueprint b, int W, int D, int n) {
        switch (kind) {
            case "long" -> FieldTown.longhouse(b, W, D, 4 + (h(n, 1, 9203) < 0.3 ? 1 : 0), th.styles()[(int) (h(n, 2, 9204) * th.styles().length)], null);
            case "adobe" -> adobe(b, W, D, n);
            default -> {
                FieldRows.Facade f = th.facades()[(int) (h(n, 8, 9205) * th.facades().length)];
                int stories = h(n, 5, 9206) < 0.35 ? 3 : 2;
                FieldRows.rowhouse(b, W, D, stories, f, h(n, 7, 9207) < 0.4, h(n, 6, 9208) < 0.22, n);
            }
        }
    }

    /** 흙벽돌 집 (사막): 사암 벽 · 평평한 지붕 (난간) · 차양 · 작은 창 · 지붕 위 항아리 · 둘에 하나는 2층 (뒤로 물러남) */
    static void adobe(Blueprint b, int W, int D, int n) {
        int H = 4;
        String wall = "minecraft:smooth_sandstone|minecraft:sandstone|minecraft:smooth_sandstone";
        b.air(0, 1, 0, W - 1, H + 7, D);
        b.fill(0, -3, 0, W - 1, 0, D - 1, "minecraft:sandstone");
        b.walls(0, 1, 0, W - 1, H, D - 1, wall);
        b.fill(1, 0, 1, W - 2, 0, D - 2, "minecraft:smooth_sandstone");
        b.fill(0, H + 1, 0, W - 1, H + 1, D - 1, "minecraft:smooth_sandstone");
        // 모서리 기둥 · 난간
        for (int[] c : new int[][] {{0, 0}, {W - 1, 0}, {0, D - 1}, {W - 1, D - 1}}) b.fill(c[0], 1, c[1], c[0], H + 2, c[1], "minecraft:cut_sandstone");
        for (int x = 1; x < W - 1; x++) {
            b.set(x, H + 2, 0, "minecraft:sandstone_wall");
            b.set(x, H + 2, D - 1, "minecraft:sandstone_wall");
        }
        for (int z = 1; z < D - 1; z++) {
            b.set(0, H + 2, z, "minecraft:sandstone_wall");
            b.set(W - 1, H + 2, z, "minecraft:sandstone_wall");
        }
        int c = W / 2;
        // 문 (아치) · 창
        b.set(c, 1, D - 1, "minecraft:jungle_door[facing=north,half=lower,hinge=left,open=false]");
        b.set(c, 2, D - 1, "minecraft:jungle_door[facing=north,half=upper,hinge=left,open=false]");
        b.set(c, 3, D - 1, "minecraft:chiseled_sandstone");
        for (int x : new int[] {c - 2, c + 2}) if (x >= 1 && x <= W - 2) b.set(x, 2, D - 1, "minecraft:glass_pane");
        for (int z = 2; z < D - 2; z += 3) {
            b.set(0, 2, z, "minecraft:glass_pane");
            b.set(W - 1, 2, z, "minecraft:glass_pane");
        }
        // 차양 (문 위 — 천 두 칸)
        String[] cloth = {"minecraft:red_wool_slab[type=top]", "minecraft:blue_wool_slab[type=top]", "minecraft:green_wool_slab[type=top]"};
        String cl = cloth[Math.floorMod(n, cloth.length)];
        for (int x = Math.max(0, c - 1); x <= Math.min(W - 1, c + 1); x++) b.set(x, 3, D, cl);
        b.set(Math.max(0, c - 2), 1, D, "minecraft:spruce_fence");
        b.set(Math.max(0, c - 2), 2, D, "minecraft:spruce_fence");
        // 2층 (뒤쪽 절반)
        if (h(n, 11, 9210) < 0.5 && D >= 7) {
            int z2 = D / 2;
            b.walls(1, H + 2, 1, W - 2, H + 5, z2, wall);
            b.fill(1, H + 6, 1, W - 2, H + 6, z2, "minecraft:smooth_sandstone");
            for (int x = 1; x <= W - 2; x += 2) b.set(x, H + 7, 1, "minecraft:sandstone_wall");
            b.set(c, H + 3, z2, "minecraft:glass_pane");
            b.set(c, H + 4, z2, "minecraft:glass_pane");
        }
        // 지붕 위: 항아리 · 차양 기둥
        b.set(W - 2, H + 2, D - 2, "minecraft:decorated_pot");
        b.set(1, 1, 1, "minecraft:barrel[facing=up]");
        b.set(c, H, D / 2, "minecraft:lantern[hanging=true]");
    }

    // ------------------------------------------------------------------ 등 · 빈 땅

    /** 등: 둘레 길 · 옛 거점 둘레 길 가 (빈 칸) 에 기둥 등 (12칸마다) */
    static void lamps(Theme th, Plan p, Grid occ, List<Blueprint> bps) {
        List<Double> rings = new ArrayList<>();
        for (int i = 0; i < p.rings().length; i++) {
            if (i > 0) rings.add(p.rings()[i][0] - 0.6);
            if (i + 1 < p.rings().length) rings.add(p.rings()[i][1] + 0.6);
        }
        for (double r : rings) {
            int count = (int) Math.max(6, Math.round(Math.PI * 2 * r / 12));
            for (int i = 0; i < count; i++) {
                double a = Math.PI * 2 * i / count + 0.13;
                int x = p.cx() + (int) Math.floor(Math.cos(a) * r);
                int z = p.cz() + (int) Math.floor(Math.sin(a) * r);
                if (!occ.free(x, z, x, z) || gateArc(p.gates(), a, r) < 4) continue;
                Blueprint b = new Blueprint(x, p.g(), z, "south");
                String post = th.palisade() || th.house().equals("adobe") ? "minecraft:spruce_fence" : "minecraft:stone_brick_wall";
                if (th == EMBER) post = "minecraft:polished_blackstone_wall";
                b.fill(0, 1, 0, 0, 2, 0, post);
                b.set(0, 3, 0, th.lamp() + "[hanging=false]");
                bps.add(b);
                occ.take(x, z, x, z);
            }
        }
    }

    /** 빈 땅 (집 사이 · 성벽 곁): 나무 · 꽃밭 · 짐 (섬마다) */
    static void yards(Theme th, Plan p, Grid occ, int seed, List<Blueprint> bps) {
        for (int gx = -p.R(); gx <= p.R(); gx += 4) {
            for (int gz = -p.R(); gz <= p.R(); gz += 4) {
                int x = p.cx() + gx + (int) (h(gx, gz, 9301 + seed) * 3) - 1;
                int z = p.cz() + gz + (int) (h(gx, gz, 9302 + seed) * 3) - 1;
                double d = Math.hypot(x + 0.5 - p.cx(), z + 0.5 - p.cz());
                if (d < p.core() + 4 || d > p.R() - 3) continue;
                if (!occ.free(x - 2, z - 2, x + 2, z + 2)) {
                    if (occ.free(x, z, x, z) && h(gx, gz, 9303) < 0.35) props(th, x, p.g(), z, gx * 7 + gz, bps);
                    occ.take(x, z, x, z);
                    continue;
                }
                double roll = h(gx, gz, 9304 + seed);
                Blueprint b = new Blueprint(x, p.g(), z, "south");
                switch (th.yard()) {
                    case "palm" -> {
                        if (roll < 0.6) FieldCamps.palm(b, 5 + (int) (roll * 6), roll < 0.3 ? 1 : -1);
                        else props(th, x, p.g(), z, gx + gz * 13, bps);
                    }
                    case "spruce" -> FieldTown.tree(b, 2, 5 + (int) (roll * 3));
                    case "ember" -> {
                        b.set(0, 0, 0, "minecraft:magma_block");
                        b.fill(-1, 1, -1, 1, 1, 1, "minecraft:polished_blackstone_wall");
                        b.set(0, 1, 0, "minecraft:magma_block");
                        b.set(0, 2, 0, "minecraft:campfire[lit=true,signal_fire=false]");
                    }
                    default -> {
                        if (roll < 0.55) FieldTown.tree(b, (int) (roll * 6) % 2, 4 + (int) (roll * 4) % 2);
                        else FieldTown.flowers(b, (int) (roll * 100));
                    }
                }
                bps.add(b);
                occ.take(x - 2, z - 2, x + 2, z + 2);
            }
        }
    }

    /** 짐: 통 · 상자 · 건초 · 항아리 (한 칸 둘레) */
    static void props(Theme th, int x, int g, int z, int seed, List<Blueprint> bps) {
        Blueprint b = new Blueprint(x, g, z, "south");
        double r = h(seed, 5, 9401);
        if (th.house().equals("adobe")) {
            b.set(0, 1, 0, r < 0.5 ? "minecraft:decorated_pot" : "minecraft:barrel[facing=up]");
        } else if (r < 0.4) {
            b.set(0, 1, 0, "minecraft:barrel[facing=up]");
        } else if (r < 0.7) {
            b.set(0, 1, 0, "minecraft:hay_block[axis=y]");
        } else {
            b.set(0, 1, 0, "minecraft:composter");
        }
        bps.add(b);
    }
}
