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
            out.add(b.piece("harbor_" + h.island()));
            marks.addAll(b.marks());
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
