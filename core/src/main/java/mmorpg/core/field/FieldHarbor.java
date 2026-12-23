package mmorpg.core.field;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 2026-12-22 섬마다 항구 (사용자 "항구를 만들어서 항구에서는 섬끼리 움직이고 메뉴창에서 하는 TP는 해당 섬 위치 이동으로"): 섬의 큰 마을 (거점 · 한마당 · 도착 광장)
 * 에서 가장 가까운 낮은 바닷가에 잔교 (나무 갑판 · 기둥 · 난간 · 등 · 끝은 T 자) · 대어 놓은 배 (돛 · 돛대 · 방패 줄) · 뱃사공 오두막. 자리표: ferry_&lt;섬&gt; (뱃사공 —
 * 누르면 세계 지도로 다른 섬) · harbor_&lt;섬&gt; (다른 섬에서 배로 오면 내리는 곳). 땅은 고르지 않음 — 바닷가가 낮은 쪽을 고름 (절벽은 피함).
 * 설계: 앞 (+z) 이 바다 쪽, (0, 0, 0) = 첫 물 칸 · 갑판 높이.
 */
public final class FieldHarbor {
    private FieldHarbor() {}

    /** 섬 → 항구를 둘 마을 자리 */
    static final String[][] HOMES = {{"midgard", "town"}, {"harvest", "farm_camp"}, {"sands", "desert_camp"}, {"tides", "sea_camp"}, {"frost", "north_camp"},
        {"snowcrown", "snow_gate"}, {"thunder", "thunder_village"}, {"shieldwall", "shield_gate"}, {"muspel", "muspel_camp"}, {"cape", "void_camp"},
        {"rift", "rift_gate"}, {"sage", "sage_west"}};

    /** 항구 하나: 섬 · 마을 자리 · 첫 물 칸 · 바다 쪽 · 갑판 높이 */
    public record Harbor(String island, String home, int x, int z, String facing, int deck) {
        /** 바다 쪽 단위 (x, z) */
        public int[] dir() {
            return switch (facing) {
                case "east" -> new int[] {1, 0};
                case "west" -> new int[] {-1, 0};
                case "north" -> new int[] {0, -1};
                default -> new int[] {0, 1};
            };
        }
    }

    private static final Map<FieldTerrain, List<Harbor>> CACHE = Collections.synchronizedMap(new WeakHashMap<>());

    /** 항구 모두 (지형마다 한 번) */
    public static List<Harbor> harbors(FieldTerrain t) {
        List<Harbor> h = CACHE.get(t);
        if (h == null) {
            h = find(t);
            CACHE.put(t, h);
        }
        return h;
    }

    /** 이 마을 자리의 항구 (없으면 null) */
    public static Harbor of(FieldTerrain t, String home) {
        for (Harbor h : harbors(t)) if (h.home().equals(home)) return h;
        return null;
    }

    static List<Harbor> find(FieldTerrain t) {
        List<Harbor> out = new ArrayList<>();
        FieldTerrain.Column c = new FieldTerrain.Column();
        int sea = t.plan().sea;
        for (String[] hm : HOMES) {
            FieldPlan.Site s = t.plan().site(hm[1]);
            FieldPlan.Island is = t.plan().island(hm[0]);
            if (s == null || is == null) continue;
            double best = 1e9;
            Harbor pick = null;
            // 2026-12-23 한마당 (섬 전체가 마을 · 세계수 한가운데): 동쪽 큰길 끝 (동문 → 바닷가) 에 — 시안 8판의 항구 자리
            boolean capital = hm[0].equals(s.island()) && FieldTerrain.treeInTown(t.plan()) && s.kind().equals("town");
            if (capital) {
                int sx = (int) Math.round(s.x());
                int sz = (int) Math.round(s.z());
                for (int k = FieldCapital.WALL + 20; k < FieldCapital.WALL + 220 && pick == null; k++) {
                    t.sample(sx + k, sz, c);
                    if (c.land()) continue;
                    pick = new Harbor(hm[0], hm[1], sx + k, sz, "east", sea + 2);
                }
                if (pick != null) {
                    out.add(pick);
                    continue;
                }
            }
            // 네 방향으로 곧게 (잔교 · 배가 네 방향만) — 마을 둘레에서 바다 쪽으로, 첫 물 칸까지 (160칸 안), 바다가 22칸 넘게 이어지고 바닷가 땅이 낮은 곳
            for (int off = -60; off <= 60; off += 4) {
                for (String face : new String[] {"east", "west", "north", "south"}) {
                    int dx = face.equals("east") ? 1 : face.equals("west") ? -1 : 0;
                    int dz = face.equals("south") ? 1 : face.equals("north") ? -1 : 0;
                    int sx = (int) Math.round(s.x()) + (dx == 0 ? off : 0);
                    int sz = (int) Math.round(s.z()) + (dz == 0 ? off : 0);
                    int start = (int) Math.round(s.r()) + 8;
                    int coast = -1;
                    for (int k = start; k < start + 160; k++) {
                        t.sample(sx + dx * k, sz + dz * k, c);
                        if (c.island != null && !c.island.id().equals(is.id()) && c.land()) break;
                        if (!c.land()) {
                            coast = k;
                            break;
                        }
                    }
                    if (coast < 0) continue;
                    int cx = sx + dx * coast;
                    int cz = sz + dz * coast;
                    boolean open = true;
                    for (int k = 1; k <= 24 && open; k += 3) {
                        t.sample(cx + dx * k, cz + dz * k, c);
                        open = !c.land();
                        for (int w = -6; w <= 6 && open; w += 6) {
                            t.sample(cx + dx * k + dz * w, cz + dz * k + dx * w, c);
                            open = !c.land() || k < 4;
                        }
                    }
                    if (!open) continue;
                    // 바닷가 땅 높이 (첫 물 칸 뒤 2 ~ 8칸)
                    int land = sea;
                    for (int k = 2; k <= 8; k += 2) {
                        t.sample(cx - dx * k, cz - dz * k, c);
                        if (c.land()) land = Math.max(land, c.ground);
                    }
                    double score = coast + Math.abs(off) * 0.6 + Math.max(0, land - (sea + 4)) * 10;
                    if (score < best) {
                        best = score;
                        pick = new Harbor(hm[0], hm[1], cx, cz, face, sea + 2);
                    }
                }
            }
            if (pick != null) out.add(pick);
        }
        return List.copyOf(out);
    }

    /** 이 마을 자리 가운데에서 항구 쪽 각 (라디안 — 성문 · 길을 냄, 없으면 NaN) */
    static double angleFrom(FieldTerrain t, String home, double x, double z) {
        Harbor h = of(t, home);
        return h == null ? Double.NaN : Math.atan2(h.z() - z, h.x() - x);
    }

    public static void build(FieldTerrain t, List<FieldBuild.Piece> out, List<Blueprint.Mark> marks) {
        for (Harbor h : harbors(t)) {
            Blueprint b = new Blueprint(h.x(), h.deck(), h.z(), h.facing());
            pier(b);
            ship(b);
            post(b);
            b.mark("ferry_" + h.island(), -1.5, 1, -3.5, "north");
            b.mark("harbor_" + h.island(), 0.5, 1, 1.5, "north");
            // 2026-12-23 잔교 뭍 끝에서 마을 쪽 땅까지 계단 길 (Ramp — 잔교보다 먼저: 잔교 · 배가 덮음)
            out.add(new Ramp(t, h));
            out.add(b.piece("harbor_" + h.island()));
            marks.addAll(b.marks());
        }
    }

    /** 잔교의 뭍 끝 (첫 물 칸에서 뭍 쪽 몇 칸 — pier 의 z −8) */
    static final int PIER_LAND = 8;

    /**
     * 2026-12-23 성문 각 (FieldBurg — 사용자 "항구 앞이 벽으로 막혀있거나"): 잔교의 곧은 줄 (뭍 쪽) 이 성벽 고리 (가운데 cx · cz, 반지름 R) 와 만나는 곳의 각. 줄이 고리를 지나지
     * 않으면 가운데에서 항구 쪽 각 ({@link #angleFrom}), 항구가 없으면 NaN. 예전에는 늘 가운데에서 항구 쪽이라 잔교 줄과 어긋난 성벽이 길을 막았음
     */
    static double gateAngle(FieldTerrain t, String home, double cx, double cz, double R) {
        Harbor h = of(t, home);
        if (h == null) return Double.NaN;
        int[] d = h.dir();
        double sx = h.x() + 0.5 - d[0] * PIER_LAND;
        double sz = h.z() + 0.5 - d[1] * PIER_LAND;
        // 뭍 쪽 (−dir) 으로 k: |S − dir·k − C| = R 의 작은 근 (k ≥ 0)
        double ux = -d[0];
        double uz = -d[1];
        double fx = sx - cx;
        double fz = sz - cz;
        double b = fx * ux + fz * uz;
        double c = fx * fx + fz * fz - R * R;
        double disc = b * b - c;
        if (disc >= 0) {
            double k = -b - Math.sqrt(disc);
            if (k < 0) k = -b + Math.sqrt(disc);
            if (k >= 0) return Math.atan2(sz + uz * k - cz, sx + ux * k - cx);
        }
        return Math.atan2(h.z() - cz, h.x() - cx);
    }

    /**
     * 2026-12-23 항구 길 (사용자 "다른 섬들도 다시 제배치하거나 다시 만들어야 할듯 항구 앞이 벽으로 막혀있거나 지형이 뒤틀령 있음"): 잔교 뭍 끝 (갑판 높이) 에서 뭍 쪽 곧은
     * 줄로 땅에 닿을 때까지 — 한 칸에 한 칸까지만 오르내림 (오를 때는 계단 블록 — 뛰지 않고 걸어 오름), 높은 땅은 깎고 (옆은 비탈로 — 깎은 벽이 서지 않게), 낮은 땅 · 물은
     * 메우거나 널 길 (기둥). 너비 5 (+ 옆 비탈 4). 땅과 세 칸 이어 같으면 끝 (성벽 안 마을 땅까지 — 성문은 잔교 줄에 FieldBurg.gates).
     */
    static final class Ramp implements FieldBuild.Piece {
        static final int HALF = 2;
        static final int BLEND = 4;
        static final int MAX = 72;
        final int[] dir;
        final double sx;
        final double sz;
        final int[] prof;
        final int len;
        final int minX;
        final int maxX;
        final int minZ;
        final int maxZ;
        final String stairs;

        Ramp(FieldTerrain t, Harbor h) {
            dir = h.dir();
            int ux = -dir[0];
            int uz = -dir[1];
            sx = h.x() + 0.5 + ux * PIER_LAND;
            sz = h.z() + 0.5 + uz * PIER_LAND;
            int[] p = new int[MAX + 1];
            p[0] = h.deck();
            FieldTerrain.Column c = new FieldTerrain.Column();
            int n = 0;
            int same = 0;
            for (int k = 1; k <= MAX; k++) {
                double x = sx + ux * k;
                double z = sz + uz * k;
                t.sample((int) Math.floor(x), (int) Math.floor(z), c);
                boolean dry = c.land() && !c.hasWater();
                int want = dry ? c.ground : h.deck();
                int v = Math.max(p[k - 1] - 1, Math.min(p[k - 1] + 1, want));
                p[k] = v;
                n = k;
                same = dry && v == c.ground ? same + 1 : 0;
                if (same >= 3) break;
            }
            prof = java.util.Arrays.copyOf(p, n + 1);
            len = n;
            double ex = sx + ux * len;
            double ez = sz + uz * len;
            int pad = HALF + BLEND + 1;
            minX = (int) Math.floor(Math.min(sx, ex)) - pad;
            maxX = (int) Math.ceil(Math.max(sx, ex)) + pad;
            minZ = (int) Math.floor(Math.min(sz, ez)) - pad;
            maxZ = (int) Math.ceil(Math.max(sz, ez)) + pad;
            // 오르는 쪽 (뭍 쪽) 을 보는 계단
            String face = ux > 0 ? "east" : ux < 0 ? "west" : uz > 0 ? "south" : "north";
            stairs = "minecraft:stone_brick_stairs[facing=" + face + ",half=bottom,shape=straight,waterlogged=false]";
        }

        @Override
        public int minX() {
            return minX;
        }

        @Override
        public int maxX() {
            return maxX;
        }

        @Override
        public int minZ() {
            return minZ;
        }

        @Override
        public int maxZ() {
            return maxZ;
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            int ux = -dir[0];
            int uz = -dir[1];
            double rx = x + 0.5 - sx;
            double rz = z + 0.5 - sz;
            double k = rx * ux + rz * uz;
            double w = Math.abs(rx * uz - rz * ux);
            if (k < -0.5 || k > len + 0.5 || w > HALF + BLEND + 0.5) return;
            int ki = (int) Math.max(0, Math.min(len, Math.round(k)));
            int y = prof[ki];
            int g = ground.ground;
            boolean dry = ground.land() && !ground.hasWater();
            if (w <= HALF + 0.5) {
                // 길: 위는 비움 (높은 땅을 깎음 — 머리 위 4칸), 아래는 메움 · 물 위는 널 길과 기둥
                for (int yy = y + 1; yy <= Math.max(g + 1, y + 4); yy++) out.set(yy, "minecraft:air");
                if (!dry && g < y) {
                    out.set(y, (ki % 2 == 0) ? "minecraft:spruce_planks" : "minecraft:stripped_spruce_log[axis=" + (ux != 0 ? "x" : "z") + "]");
                    if (w > HALF - 0.5 && ki % 4 == 0) for (int yy = g; yy < y; yy++) out.set(yy, "minecraft:spruce_log[axis=y]");
                    return;
                }
                for (int yy = g + 1; yy < y; yy++) out.set(yy, "minecraft:dirt");
                boolean rise = ki > 0 && prof[ki] > prof[ki - 1];
                if (rise) {
                    out.set(y - 1, "minecraft:stone_bricks");
                    out.set(y, stairs);
                } else {
                    out.set(y, FieldNoise.hash(x, z, 701) < 0.5 ? "minecraft:stone_bricks" : FieldNoise.hash(x, z, 702) < 0.5 ? "minecraft:cobblestone" : "minecraft:andesite");
                }
                return;
            }
            // 옆 비탈 (1:1 — 깎은 벽 · 쌓은 벽이 서지 않게)
            if (!dry) return;
            int lim = y + (int) Math.ceil(w - HALF - 0.5);
            if (g > lim) {
                for (int yy = lim + 1; yy <= g + 1; yy++) out.set(yy, "minecraft:air");
                out.set(lim, topBlock(ground));
            }
        }

        static String topBlock(FieldTerrain.Column c) {
            return FieldIsles.surf(c.top);
        }
    }

    /** 잔교: 너비 5 · z −8 (뭍) ~ 24 (바다) · 끝 T 자 (너비 11) · 4칸마다 기둥 · 난간 · 8칸마다 등 */
    static void pier(Blueprint b) {
        b.air(-6, 1, -8, 6, 5, 25);
        b.fill(-2, 0, -8, 2, 0, 24, "minecraft:spruce_planks");
        b.fill(-1, 0, -8, -1, 0, 24, "minecraft:stripped_spruce_log[axis=z]");
        b.fill(1, 0, -8, 1, 0, 24, "minecraft:stripped_spruce_log[axis=z]");
        b.fill(-5, 0, 20, 5, 0, 24, "minecraft:spruce_planks");
        b.fill(-5, 0, 22, 5, 0, 22, "minecraft:stripped_spruce_log[axis=x]");
        // 뭍 쪽 받침 (모래 · 자갈 위로 갑판이 뜨지 않게)
        b.fill(-2, -3, -8, 2, -1, -1, "minecraft:cobblestone");
        for (int z = 0; z <= 24; z += 4) {
            for (int x : new int[] {-2, 2}) b.fill(x, -9, z, x, 1, z, "minecraft:spruce_log[axis=y]");
            if (z % 8 == 0) for (int x : new int[] {-2, 2}) b.set(x, 2, z, "minecraft:lantern[hanging=false]");
        }
        for (int x : new int[] {-5, 5}) {
            for (int z : new int[] {20, 24}) {
                b.fill(x, -9, z, x, 1, z, "minecraft:spruce_log[axis=y]");
                b.set(x, 2, z, "minecraft:lantern[hanging=false]");
            }
        }
        // 난간 (배를 대는 동쪽 (+x) 은 비움)
        for (int z = 1; z <= 19; z++) if (z % 4 != 0) b.set(-2, 1, z, "minecraft:spruce_fence[north=true,south=true]");
        for (int x = -4; x <= 4; x++) if (Math.abs(x) != 2) b.set(x, 1, 24, "minecraft:spruce_fence[east=true,west=true]");
        // 짐 · 밧줄 걸이
        b.set(-1, 1, 21, "minecraft:barrel[facing=up]");
        b.set(-3, 1, 21, "minecraft:barrel[facing=up]");
        b.set(-3, 2, 21, "minecraft:barrel[facing=up]");
        b.set(4, 1, 21, "minecraft:spruce_fence");
        b.set(1, 1, 6, "minecraft:spruce_fence");
        b.set(1, 1, 18, "minecraft:spruce_fence");
    }

    /** 배 (잔교 동쪽 +x 에 댐): 길이 17 · 너비 5 · 짙은 참나무 몸 · 가문비 갑판 · 돛대 · 붉은 흰 줄무늬 돛 · 옆에 방패 (깃발) · 앞 용머리 기둥 */
    static void ship(Blueprint b) {
        int x0 = 4;
        int x1 = 8;
        int z0 = 6;
        int z1 = 22;
        // 바닥 · 옆
        b.fill(x0 + 1, -2, z0 + 1, x1 - 1, -2, z1 - 1, "minecraft:dark_oak_planks");
        b.fill(x0, -1, z0 + 2, x0, 0, z1 - 2, "minecraft:dark_oak_planks");
        b.fill(x1, -1, z0 + 2, x1, 0, z1 - 2, "minecraft:dark_oak_planks");
        b.fill(x0 + 1, -1, z0 + 1, x1 - 1, -1, z1 - 1, "minecraft:dark_oak_planks");
        b.fill(x0 + 1, 0, z0 + 1, x1 - 1, 0, z1 - 1, "minecraft:spruce_planks");
        // 앞뒤 (좁아짐)
        b.fill(x0 + 1, -1, z1, x1 - 1, 1, z1, "minecraft:dark_oak_planks");
        b.fill(x0 + 1, -1, z0, x1 - 1, 1, z0, "minecraft:dark_oak_planks");
        b.set(x0, 1, z1 - 1, "minecraft:dark_oak_stairs[facing=south,half=bottom]");
        b.set(x1, 1, z1 - 1, "minecraft:dark_oak_stairs[facing=south,half=bottom]");
        int mx = (x0 + x1) / 2;
        b.fill(mx, 1, z1 + 1, mx, 4, z1 + 1, "minecraft:dark_oak_log[axis=y]");
        b.set(mx, 5, z1 + 2, "minecraft:dark_oak_stairs[facing=north,half=top]");
        b.fill(mx, 1, z0 - 1, mx, 3, z0 - 1, "minecraft:dark_oak_log[axis=y]");
        // 뱃전 · 방패 (깃발)
        for (int z = z0 + 2; z <= z1 - 2; z++) {
            b.set(x0, 1, z, "minecraft:dark_oak_slab[type=bottom]");
            b.set(x1, 1, z, "minecraft:dark_oak_slab[type=bottom]");
            if (z % 3 == 0) {
                String shield = z % 6 == 0 ? "minecraft:red_wall_banner" : "minecraft:white_wall_banner";
                b.set(x1 + 1, 0, z, shield + "[facing=east]");
            }
        }
        // 돛대 · 활대 · 돛 (붉은 흰 줄)
        int mz = (z0 + z1) / 2;
        b.fill(mx, 1, mz, mx, 13, mz, "minecraft:spruce_log[axis=y]");
        b.fill(mx - 4, 12, mz, mx + 4, 12, mz, "minecraft:spruce_log[axis=x]");
        for (int x = mx - 4; x <= mx + 4; x++) {
            String wool = Math.floorMod(x - mx, 2) == 0 ? "minecraft:red_wool" : "minecraft:white_wool";
            b.fill(x, 6, mz + 1, x, 11, mz + 1, wool);
        }
        b.set(mx, 14, mz, "minecraft:spruce_fence");
        b.set(mx, 15, mz, "minecraft:red_wool");
        // 밧줄 (잔교 기둥 → 뱃전)
        b.set(3, 1, 6, "minecraft:spruce_fence[east=true]");
        b.set(3, 1, 18, "minecraft:spruce_fence[east=true]");
        // 짐
        b.set(mx - 1, 1, z0 + 3, "minecraft:barrel[facing=up]");
        b.set(mx + 1, 1, z0 + 3, "minecraft:chest[facing=north]");
        b.set(mx, 2, z1 - 3, "minecraft:lantern[hanging=false]");
        b.set(mx, 1, z1 - 3, "minecraft:spruce_fence");
    }

    /** 뱃사공 자리 (잔교 뭍 끝): 항구 깃발 기둥 · 짐 · 등 — 오두막은 성벽 · 탑과 겹칠 수 있어 두지 않음 */
    static void post(Blueprint b) {
        b.fill(-3, 1, -6, -3, 6, -6, "minecraft:spruce_fence");
        b.set(-3, 5, -5, "minecraft:blue_wall_banner[facing=south]");
        b.set(-3, 7, -6, "minecraft:lantern[hanging=false]");
        b.set(2, 1, -6, "minecraft:barrel[facing=up]");
        b.set(2, 2, -6, "minecraft:barrel[facing=up]");
        b.set(2, 1, -5, "minecraft:barrel[facing=up]");
        b.set(-2, 1, -3, "minecraft:cartography_table");
    }

    /** (쓰지 않음 — 2026-12-22 첫 판) 뱃사공 오두막 */
    static void hut(Blueprint b) {
        int x0 = -11;
        int x1 = -5;
        int z0 = -12;
        int z1 = -6;
        b.air(x0 - 1, 1, z0 - 1, x1 + 1, 9, z1 + 1);
        b.fill(x0, -3, z0, x1, 0, z1, "minecraft:cobblestone");
        b.walls(x0, 1, z0, x1, 4, z1, "minecraft:spruce_planks");
        for (int[] p : new int[][] {{x0, z0}, {x1, z0}, {x0, z1}, {x1, z1}}) b.fill(p[0], 1, p[1], p[0], 4, p[1], "minecraft:stripped_spruce_log[axis=y]");
        // 지붕 (z 방향으로 기울어짐)
        for (int k = 0; k <= 3; k++) {
            b.fill(x0 - 1, 5 + k, z0 - 1 + k, x1 + 1, 5 + k, z0 - 1 + k, "minecraft:dark_oak_stairs[facing=south,half=bottom]");
            b.fill(x0 - 1, 5 + k, z1 + 1 - k, x1 + 1, 5 + k, z1 + 1 - k, "minecraft:dark_oak_stairs[facing=north,half=bottom]");
            if (k >= 1) {
                b.fill(x0, 5 + k - 1, z0 - 1 + k, x0, 5 + k - 1, z1 + 1 - k, "minecraft:spruce_planks");
                b.fill(x1, 5 + k - 1, z0 - 1 + k, x1, 5 + k - 1, z1 + 1 - k, "minecraft:spruce_planks");
            }
        }
        b.fill(x0 - 1, 8, z0 + 2, x1 + 1, 8, z1 - 2, "minecraft:dark_oak_slab[type=bottom]");
        int zm = (z0 + z1) / 2;
        b.set(x1, 1, zm, "minecraft:spruce_door[facing=east,half=lower,hinge=left,open=false]");
        b.set(x1, 2, zm, "minecraft:spruce_door[facing=east,half=upper,hinge=left,open=false]");
        b.set(x1 + 1, 3, zm - 1, "minecraft:lantern[hanging=false]");
        b.set(x1 + 1, 2, zm - 1, "minecraft:spruce_fence");
        b.set(x1 + 1, 1, zm - 1, "minecraft:spruce_fence");
        b.set(x0 + 1, 1, z0 + 1, "minecraft:barrel[facing=up]");
        b.set(x0 + 1, 1, z1 - 1, "minecraft:cartography_table");
        b.set(x0, 2, zm, "minecraft:glass_pane");
        b.set(x1 - 2, 2, z1, "minecraft:glass_pane");
        b.set((x0 + x1) / 2, 4, zm, "minecraft:lantern[hanging=true]");
        // 길 (오두막 문 → 잔교)
        b.fill(x1 + 1, 0, zm - 1, -3, 0, zm + 1, "minecraft:dirt_path");
        b.fill(-3, 0, zm, -3, 0, -8, "minecraft:dirt_path");
        // 바다를 보는 표지 (항구 깃발)
        b.fill(-4, 1, -9, -4, 6, -9, "minecraft:spruce_fence");
        b.set(-4, 5, -8, "minecraft:blue_wall_banner[facing=south]");
    }
}
