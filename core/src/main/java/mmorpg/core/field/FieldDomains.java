package mmorpg.core.field;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Obj;
import mmorpg.core.Rules;

/**
 * 보스 영역 (2026-11-29 사용자: "이런 느낌으로 다른 섬도 하자" — 헬의 영역 (FieldHel) 처럼 보스마다 그 보스다운 땅과 신전). 보스 자리 (field.json r) 를
 * 평평하게 고른 터에: 싸움 원 (게임 쪽 ArenaThemes — 들어가면 도전 창) · 원 뒤 신전 · 어귀 문에서 원까지 길 · 보스다운 꾸밈.
 * <p>
 * 설계 좌표: 보스 자리가 가운데, +z = 어귀 (섬의 거점 쪽 — FieldTerrain.fieldDir), 높이 dy 0 = 고른 땅. 보스마다 함수 하나.
 */
public final class FieldDomains {
    private FieldDomains() {}

    /** 영역 하나 짓는 자리 */
    static final class Dom {
        final FieldTerrain t;
        final FieldPlan.Site s;
        final int sx;
        final int sz;
        final int g;
        final int R;
        final int F;
        final String facing;
        final int turns;
        final List<Blueprint> bps = new ArrayList<>();
        final List<FieldBuild.Piece> pieces;
        final List<Blueprint.Mark> marks;

        Dom(FieldTerrain t, FieldPlan.Site s, List<FieldBuild.Piece> pieces, List<Blueprint.Mark> marks) {
            this.t = t;
            this.s = s;
            this.pieces = pieces;
            this.marks = marks;
            sx = (int) Math.floor(s.x());
            sz = (int) Math.floor(s.z());
            g = FieldCamps.plotY(t, s.id(), t.plan().sea + 3);
            Obj ar = Rules.get().obj("BOSSES").obj(s.boss()).obj("arena");
            R = (int) ar.numOr("radius", 20);
            F = (int) Math.round(s.r());
            facing = t.fieldFacing(s);
            turns = switch (facing) {
                case "west" -> 1;
                case "north" -> 2;
                case "east" -> 3;
                default -> 0;
            };
        }

        /** 영역 바탕 (자리 땅 높이 · 영역 방향) */
        Blueprint main() {
            Blueprint b = new Blueprint(sx, g, sz, facing);
            bps.add(b);
            return b;
        }

        int wx(int dx, int dz) {
            return switch (turns) {
                case 1 -> sx - dz;
                case 2 -> sx - dx;
                case 3 -> sx + dz;
                default -> sx + dx;
            };
        }

        int wz(int dx, int dz) {
            return switch (turns) {
                case 1 -> sz + dx;
                case 2 -> sz - dz;
                case 3 -> sz - dx;
                default -> sz + dz;
            };
        }

        /** 설계 방향 (영역 안에서) → 세계 방향 */
        String face(String local) {
            int lt = switch (local) {
                case "west" -> 1;
                case "north" -> 2;
                case "east" -> 3;
                default -> 0;
            };
            return new String[] {"south", "west", "north", "east"}[(turns + lt) % 4];
        }

        /** 설계 (dx, dz) 의 제 땅 높이에 선 조각 */
        Blueprint at(int dx, int dz, String local) {
            int x = wx(dx, dz);
            int z = wz(dx, dz);
            Blueprint b = new Blueprint(x, FieldHel.ground(t, x, z), z, face(local));
            bps.add(b);
            return b;
        }

        /** 설계 (dx, dz) 가 고른 터 밖이면 그 칸 땅 · 안이면 자리 높이 */
        int groundAt(int dx, int dz) {
            return FieldHel.ground(t, wx(dx, dz), wz(dx, dz));
        }
    }

    public static void build(FieldTerrain t, List<FieldBuild.Piece> pieces, List<Blueprint.Mark> marks) {
        for (FieldPlan.Site s : t.plan().sites("boss")) {
            if (s.r() <= 0 || s.boss() == null || s.boss().equals("hel")) continue;
            Dom d = new Dom(t, s, pieces, marks);
            switch (s.boss()) {
                case "scarecrow_king" -> scarecrow(d);
                case "scorpions" -> scorpions(d);
                case "great_worm" -> worm(d);
                case "kraken" -> kraken(d);
                case "jormungandr" -> jormungandr(d);
                case "nidhogg" -> nidhogg(d);
                case "skoll_hati" -> skollHati(d);
                case "ymir" -> ymir(d);
                case "void_knight" -> voidKnight(d);
                case "surtr" -> surtr(d);
                default -> {
                    continue;
                }
            }
            for (Blueprint b : d.bps) {
                pieces.add(b.piece("domain_" + s.boss()));
                marks.addAll(b.marks());
            }
            // 사진첩 자리표: 어귀 위 (view_*) 에서 원 뒤 신전 (look_*) 쪽
            Blueprint v = new Blueprint(d.sx, d.g, d.sz, d.facing);
            v.mark("view_" + s.boss(), 0.5, 24, d.R + 26.5, "north");
            v.mark("look_" + s.boss(), 0.5, 10, -(d.R + 12) + 0.5, "north");
            marks.addAll(v.marks());
        }
    }

    static double h(int a, int b, int salt) {
        return FieldNoise.hash(a, b, salt);
    }

    // ================================================================== 공통

    /** 원에서 어귀까지 길 (설계 z0 → z1 · 폭 2w+1 · 가장자리 edge) — 위는 비움 */
    static void avenue(Blueprint b, int z0, int z1, int w, String floor, String edge) {
        b.air(-w - 1, 1, z0, w + 1, 5, z1);
        b.fill(-w, 0, z0, w, 0, z1, floor);
        if (edge != null) {
            b.fill(-w - 1, 0, z0, -w - 1, 0, z1, edge);
            b.fill(w + 1, 0, z0, w + 1, 0, z1, edge);
        }
    }

    // ================================================================== 허수아비 왕 (농장 섬)

    /**
     * 허수아비 왕의 들 (농장 섬 2760, −10 · 어귀 서쪽): 추수의 전당 (붉은 헛간 신전 — 두 꺾임 지붕 · 흰 테 · 활짝 연 큰 문 · 건초 다락 · 지붕 위 작은 탑과
     * 바람개비) · 곡식 저장탑 · 황금 밀밭 (물길로 젖은 밭) · 허수아비 군대 · 호박 밭 · 건초 더미 · 길가 호박 등 · 목장 문 · 거대 허수아비 (원 옆).
     */
    static void scarecrow(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        int zf = -(R + 10);
        barn(b, zf);
        silo(b, 16, zf - 9);
        avenue(b, R + 2, F - 9, 2, "minecraft:dirt_path|minecraft:dirt_path|minecraft:coarse_dirt|minecraft:dirt_path", "minecraft:spruce_slab[type=bottom]");
        // 원 뒤 (신전 앞마당) — 흙길
        b.fill(-2, 0, zf + 1, 2, 0, -(R + 2), "minecraft:dirt_path|minecraft:coarse_dirt");
        // 길가: 6칸마다 (울타리 기둥 + 호박 등) · (건초 + 랜턴) 번갈아
        int i = 0;
        for (int z = R + 5; z <= F - 12; z += 6, i++) {
            for (int x : new int[] {-4, 4}) {
                if (i % 2 == 0) {
                    b.fill(x, 1, z, x, 2, z, "minecraft:spruce_fence");
                    b.set(x, 3, z, "minecraft:jack_o_lantern[facing=" + (x < 0 ? "east" : "west") + "]");
                } else {
                    b.set(x, 1, z, "minecraft:hay_block[axis=y]");
                    b.set(x, 2, z, "minecraft:lantern[hanging=false]");
                }
            }
        }
        ranchGate(b, F - 8);
        // 밀밭 (길 양쪽 · 원 앞에서 문 앞까지) — 9칸마다 물길
        for (int side : new int[] {-1, 1}) {
            for (int x = 7; x <= 34; x++) {
                int wx = side * x;
                for (int z = R + 4; z <= F - 12; z++) {
                    if (Math.hypot(wx, z) > F - 3) continue;
                    if (x % 9 == 7) {
                        b.set(wx, 0, z, "minecraft:water");
                        b.set(wx, 1, z, "minecraft:air");
                        continue;
                    }
                    b.set(wx, 0, z, "minecraft:farmland[moisture=7]");
                    double p = h(wx, z, 201);
                    b.set(wx, 1, z, p < 0.06 ? "minecraft:air" : p < 0.12 ? "minecraft:wheat[age=4]" : "minecraft:wheat[age=7]");
                }
            }
            // 밭 가장자리 울타리 (군데군데 끊김)
            for (int z = R + 4; z <= F - 12; z++) {
                if (h(side, z, 202) < 0.8) b.set(side * 6, 1, z, "minecraft:spruce_fence");
            }
        }
        // 허수아비 군대 (밭 가운데 · 줄지어)
        for (int side : new int[] {-1, 1}) {
            for (int z = R + 8; z <= F - 16; z += 9) {
                for (int x : new int[] {12, 21, 30}) {
                    int wx = side * x + (int) ((h(x, z, 203) - 0.5) * 3);
                    if (Math.hypot(wx, z) > F - 6) continue;
                    smallScarecrow(b, wx, z, side < 0 ? "east" : "west", (int) (h(wx, z, 204) * 4));
                }
            }
        }
        // 원 양옆: 호박 밭 · 건초 더미 · 수레
        for (int side : new int[] {-1, 1}) {
            for (int x = R + 5; x <= R + 16; x++) {
                for (int z = -R + 2; z <= R - 4; z++) {
                    double p = h(side * x, z, 205);
                    if (p < 0.12) b.set(side * x, 1, z, "minecraft:pumpkin");
                    else if (p < 0.15) b.set(side * x, 1, z, "minecraft:carved_pumpkin[facing=" + (side < 0 ? "east" : "west") + "]");
                    else if (p < 0.2) b.set(side * x, 1, z, "minecraft:melon");
                    if (p < 0.3) b.set(side * x, 0, z, "minecraft:coarse_dirt|minecraft:podzol|minecraft:coarse_dirt");
                }
            }
            hayStack(b, side * (R + 9), R - 2);
            hayStack(b, side * (R + 13), -R + 4);
        }
        // 거대 허수아비 (원 북쪽 · 서쪽 옆 — 원을 내려다봄)
        giantScarecrow(b, -(R + 12), -6);
        // 영역 둘레 — 마른 사과나무 몇 · 돌담
        for (int k = 0; k < 10; k++) {
            double a = Math.PI * 2 * k / 10 + h(k, 1, 206) * 0.4;
            int r = F - 6 - (int) (h(k, 2, 207) * 8);
            int x = (int) Math.round(Math.cos(a) * r);
            int z = (int) Math.round(Math.sin(a) * r);
            if (Math.abs(x) < 10 && z > 0) continue; // 길
            if (z < zf + 4 && z > zf - 40 && Math.abs(x) < 26) continue; // 헛간 · 저장탑
            if (Math.abs(x) <= 34 && z >= R + 4 && z <= F - 12) continue; // 밭
            orchardTree(b, x, z, k);
        }
    }

    /**
     * 추수의 전당 (붉은 헛간 신전): 폭 21 · 깊이 27 · 벽 8 · 두 꺾임 지붕 (아래 2:1 · 위 1:1 — 꼭대기 23) · 흰 테 (모서리 · 띠 · 문틀) · 활짝 연 큰 문 (X 버팀
     * 문짝) · 건초 다락 문과 도르래 · 옆 창 (덧창) · 지붕 위 작은 탑과 바람개비 · 안: 건초 더미 · 호박 · 건초 옥좌.
     */
    static void barn(Blueprint b, int zf) {
        int HW = 10;
        int D = 27;
        int zb = zf - D + 1;
        String wall = "minecraft:mangrove_planks|minecraft:mangrove_planks|minecraft:mangrove_planks|minecraft:stripped_mangrove_log[axis=y]";
        String white = "minecraft:stripped_birch_log[axis=y]";
        String roof = "minecraft:dark_oak_stairs";
        String roofFull = "minecraft:dark_oak_planks";
        b.air(-HW - 3, 1, zf + 3, HW + 3, 30, zb - 3);
        // 돌 기초 · 바닥
        b.fill(-HW, 0, zf, HW, 0, zb, "minecraft:cobblestone|minecraft:mossy_cobblestone|minecraft:cobblestone");
        b.fill(-HW + 1, 0, zf - 1, HW - 1, 0, zb + 1, "minecraft:spruce_planks|minecraft:spruce_planks|minecraft:hay_block[axis=x]");
        // 벽 (붉은 판자) · 흰 모서리 · 흰 허리띠 (dy 4)
        b.fill(-HW, 1, zf, HW, 8, zb, wall);
        b.air(-HW + 1, 1, zf - 1, HW - 1, 8, zb + 1);
        for (int[] c : new int[][] {{-HW, zf}, {HW, zf}, {-HW, zb}, {HW, zb}}) b.fill(c[0], 0, c[1], c[0], 8, c[1], white);
        for (int z = zf; z >= zb; z--) {
            b.set(-HW, 4, z, "minecraft:stripped_birch_log[axis=z]");
            b.set(HW, 4, z, "minecraft:stripped_birch_log[axis=z]");
            b.set(-HW, 8, z, "minecraft:stripped_birch_log[axis=z]");
            b.set(HW, 8, z, "minecraft:stripped_birch_log[axis=z]");
        }
        for (int x = -HW; x <= HW; x++) {
            b.set(x, 8, zf, "minecraft:stripped_birch_log[axis=x]");
            b.set(x, 8, zb, "minecraft:stripped_birch_log[axis=x]");
        }
        // 옆 창 (덧창) · 기둥 (4칸마다 흰 세로 띠)
        for (int z = zf - 4; z > zb; z -= 4) {
            for (int x : new int[] {-HW, HW}) {
                b.fill(x, 1, z, x, 7, z, white);
                int wz = z - 2;
                if (wz <= zb) continue;
                b.fill(x, 5, wz, x, 6, wz, "minecraft:glass_pane");
                String fo = x < 0 ? "west" : "east";
                b.set(x + (x < 0 ? -1 : 1), 5, wz + 1, "minecraft:spruce_trapdoor[facing=" + fo + ",half=top,open=true]");
                b.set(x + (x < 0 ? -1 : 1), 5, wz - 1, "minecraft:spruce_trapdoor[facing=" + fo + ",half=top,open=true]");
            }
        }
        // 지붕 (두 꺾임): 아래 x ±10 → ±7 한 칸에 두 칸 오름, 위 ±6 → ±1 1:1, 용마루 0
        int[][] prof = {{11, 9}, {10, 10}, {9, 12}, {8, 14}, {7, 16}, {6, 17}, {5, 18}, {4, 19}, {3, 20}, {2, 21}, {1, 22}};
        for (int z = zf + 1; z >= zb - 1; z--) {
            for (int[] p : prof) {
                int x = p[0];
                int y = p[1];
                boolean steep = x >= 8 && x <= 10;
                for (int sd : new int[] {-1, 1}) {
                    String fo = sd < 0 ? "east" : "west";
                    if (steep) b.set(sd * x, y - 1, z, roofFull);
                    b.set(sd * x, y, z, roof + "[facing=" + fo + ",half=bottom]");
                }
            }
            b.set(0, 23, z, "minecraft:dark_oak_slab[type=bottom]");
            b.set(0, 22, z, roofFull);
        }
        // 박공 (앞뒤 세모 벽 — 붉은 판자): 칸마다 지붕 밑까지
        for (int zz : new int[] {zf, zb}) {
            for (int x = -HW + 1; x <= HW - 1; x++) {
                int ax = Math.abs(x);
                int top = 21;
                for (int[] p : prof) if (p[0] == ax) top = p[1] - (ax >= 8 && ax <= 10 ? 2 : 1);
                for (int y = 9; y <= top; y++) b.set(x, y, zz, wall);
            }
        }
        // 정면: 큰 문 (활짝) · 흰 문틀 · X 버팀 문짝 (벽에 붙어 열림)
        b.air(-3, 1, zf, 3, 6, zf);
        b.fill(-4, 1, zf, -4, 7, zf, white);
        b.fill(4, 1, zf, 4, 7, zf, white);
        b.fill(-4, 7, zf, 4, 7, zf, "minecraft:stripped_birch_log[axis=x]");
        for (int sd : new int[] {-1, 1}) {
            for (int k = 0; k < 4; k++) {
                int x = sd * (5 + k);
                b.fill(x, 1, zf + 1, x, 6, zf + 1, "minecraft:mangrove_planks");
                b.set(x, 1 + k, zf + 1, "minecraft:stripped_birch_log[axis=y]");
                b.set(x, 6 - k, zf + 1, "minecraft:stripped_birch_log[axis=y]");
            }
            b.fill(sd * 5, 1, zf + 1, sd * 8, 1, zf + 1, "minecraft:stripped_birch_log[axis=x]");
            b.fill(sd * 5, 6, zf + 1, sd * 8, 6, zf + 1, "minecraft:stripped_birch_log[axis=x]");
        }
        // 건초 다락 문 · 도르래 (들보 · 사슬 · 매단 랜턴) · 둥근 창
        b.air(-1, 11, zf, 1, 14, zf);
        b.fill(-2, 10, zf, 2, 10, zf, "minecraft:stripped_birch_log[axis=x]");
        b.fill(-2, 15, zf, 2, 15, zf, "minecraft:stripped_birch_log[axis=x]");
        b.fill(-2, 11, zf, -2, 14, zf, white);
        b.fill(2, 11, zf, 2, 14, zf, white);
        b.set(0, 11, zf, "minecraft:hay_block[axis=x]");
        b.fill(0, 16, zf + 1, 0, 16, zf + 3, "minecraft:dark_oak_log[axis=z]");
        b.set(0, 15, zf + 3, "minecraft:iron_chain[axis=y]");
        b.set(0, 14, zf + 3, "minecraft:lantern[hanging=true]");
        b.set(0, 18, zf, "minecraft:jack_o_lantern[facing=" + "south" + "]");
        b.set(-1, 18, zf, "minecraft:stripped_birch_log[axis=y]");
        b.set(1, 18, zf, "minecraft:stripped_birch_log[axis=y]");
        // 문 위 · 앞 랜턴 · 주황 깃발
        b.set(-5, 7, zf + 1, "minecraft:lantern[hanging=false]");
        b.set(5, 7, zf + 1, "minecraft:lantern[hanging=false]");
        for (int x : new int[] {-7, 7}) b.set(x, 13, zf + 1, "minecraft:orange_wall_banner[facing=south]");
        // 지붕 위 작은 탑 (환기탑) · 바람개비
        int cz = (zf + zb) / 2;
        b.fill(-2, 23, cz - 2, 2, 23, cz + 2, roofFull);
        b.fill(-2, 24, cz - 2, 2, 26, cz + 2, "minecraft:mangrove_planks");
        b.air(-1, 24, cz - 1, 1, 26, cz + 1);
        for (int[] c : new int[][] {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) b.fill(c[0], 24, cz + c[1], c[0], 26, cz + c[1], white);
        for (int x = -1; x <= 1; x++) {
            b.set(x, 25, cz - 2, "minecraft:spruce_fence");
            b.set(x, 25, cz + 2, "minecraft:spruce_fence");
            b.set(-2, 25, cz + x, "minecraft:spruce_fence");
            b.set(2, 25, cz + x, "minecraft:spruce_fence");
        }
        for (int k = 0; k <= 2; k++) {
            int y = 27 + k;
            int r0 = 3 - k;
            for (int x = -r0; x <= r0; x++) {
                b.set(x, y, cz - r0, roof + "[facing=south,half=bottom]");
                b.set(x, y, cz + r0, roof + "[facing=north,half=bottom]");
            }
            for (int z = cz - r0 + 1; z <= cz + r0 - 1; z++) {
                b.set(-r0, y, z, roof + "[facing=east,half=bottom]");
                b.set(r0, y, z, roof + "[facing=west,half=bottom]");
            }
            if (r0 > 1) b.fill(-r0 + 1, y, cz - r0 + 1, r0 - 1, y, cz + r0 - 1, roofFull);
        }
        b.set(0, 30, cz, roofFull);
        b.set(0, 31, cz, "minecraft:lightning_rod[facing=up]");
        b.set(0, 32, cz, "minecraft:carved_pumpkin[facing=south]");
        // 안: 들보 · 매단 랜턴 · 건초 더미 · 호박 · 건초 옥좌 (뒤)
        for (int z = zf - 3; z > zb; z -= 5) {
            b.fill(-HW + 1, 8, z, HW - 1, 8, z, "minecraft:dark_oak_log[axis=x]");
            for (int x : new int[] {-5, 5}) {
                b.set(x, 7, z, "minecraft:iron_chain[axis=y]");
                b.set(x, 6, z, "minecraft:lantern[hanging=true]");
            }
        }
        for (int[] p : new int[][] {{-8, -4}, {-8, -5}, {-7, -4}, {8, -9}, {8, -10}, {7, -9}, {-8, -14}, {8, -18}, {-8, -19}}) {
            b.set(p[0], 1, zf + p[1], "minecraft:hay_block[axis=y]");
            if ((p[0] + p[1]) % 3 == 0) b.set(p[0], 2, zf + p[1], "minecraft:hay_block[axis=x]");
        }
        for (int[] p : new int[][] {{-6, -7}, {6, -12}, {-7, -16}, {7, -21}}) b.set(p[0], 1, zf + p[1], "minecraft:pumpkin");
        int tz = zb + 2;
        b.fill(-3, 1, tz, 3, 2, tz + 1, "minecraft:hay_block[axis=x]");
        b.fill(-2, 3, tz, 2, 3, tz, "minecraft:hay_block[axis=x]");
        b.set(0, 3, tz + 1, "minecraft:spruce_stairs[facing=north,half=bottom]");
        b.fill(0, 4, tz, 0, 6, tz, "minecraft:hay_block[axis=y]");
        b.set(0, 7, tz, "minecraft:jack_o_lantern[facing=south]");
        b.set(-2, 4, tz, "minecraft:jack_o_lantern[facing=south]");
        b.set(2, 4, tz, "minecraft:jack_o_lantern[facing=south]");
        b.fill(-1, 1, zf - 1, 1, 1, tz + 3, "minecraft:red_carpet");
    }

    /** 곡식 저장탑 (설계 x, z 가운데 · 반지름 3 · 돌 밑동 · 테라코타 몸 · 구리 둥근 머리 · 사다리) */
    static void silo(Blueprint b, int cx, int cz) {
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                double r = Math.hypot(x, z);
                if (r > 3.5) continue;
                boolean rim = r > 2.5;
                for (int y = 0; y <= 18; y++) {
                    if (!rim && y > 0) continue;
                    b.set(cx + x, y, cz + z, y <= 3 ? "minecraft:cobblestone|minecraft:mossy_cobblestone" : y % 5 == 0 ? "minecraft:stripped_birch_log[axis=y]" : "minecraft:terracotta|minecraft:brown_terracotta|minecraft:terracotta");
                }
                double k = Math.max(0, 3.5 - r);
                int top = 19 + (int) Math.round(k * 1.1);
                b.fill(cx + x, 19, cz + z, cx + x, top, cz + z, "minecraft:waxed_weathered_cut_copper");
            }
        }
        b.set(cx, 24, cz, "minecraft:lightning_rod[facing=up]");
        for (int y = 1; y <= 18; y++) b.set(cx - 4, y, cz, "minecraft:ladder[facing=west]");
    }

    /** 목장 문 (설계 z): 굵은 통나무 기둥 둘 · 가로대 · 매단 랜턴 · 기둥 위 호박 · 양옆 울타리 */
    static void ranchGate(Blueprint b, int z) {
        for (int x : new int[] {-5, 5}) {
            b.fill(x, 0, z, x, 8, z, "minecraft:stripped_dark_oak_log[axis=y]");
            b.set(x, 9, z, "minecraft:carved_pumpkin[facing=south]");
            for (int k = 1; k <= 10; k++) {
                int xx = x + (x < 0 ? -k : k);
                if (h(xx, z, 208) < 0.85) b.set(xx, 1, z, "minecraft:spruce_fence");
            }
        }
        b.fill(-6, 8, z, 6, 8, z, "minecraft:stripped_dark_oak_log[axis=x]");
        b.fill(-5, 7, z, -4, 7, z, "minecraft:spruce_stairs[facing=west,half=top]");
        b.fill(4, 7, z, 5, 7, z, "minecraft:spruce_stairs[facing=east,half=top]");
        for (int x : new int[] {-2, 2}) {
            b.set(x, 7, z, "minecraft:iron_chain[axis=y]");
            b.set(x, 6, z, "minecraft:lantern[hanging=true]");
        }
        b.set(0, 9, z, "minecraft:jack_o_lantern[facing=south]");
    }

    /** 작은 허수아비 (울타리 기둥 · 건초 몸 · 팔 · 호박 머리 · 가끔 모자) */
    static void smallScarecrow(Blueprint b, int x, int z, String face, int kind) {
        b.set(x, 1, z, "minecraft:spruce_fence");
        b.set(x, 2, z, "minecraft:hay_block[axis=y]");
        b.set(x, 3, z, kind == 0 ? "minecraft:jack_o_lantern[facing=" + face + "]" : "minecraft:carved_pumpkin[facing=" + face + "]");
        boolean alongX = face.equals("north") || face.equals("south");
        b.set(x + (alongX ? 1 : 0), 2, z + (alongX ? 0 : 1), "minecraft:spruce_fence");
        b.set(x - (alongX ? 1 : 0), 2, z - (alongX ? 0 : 1), "minecraft:spruce_fence");
        if (kind >= 2) b.set(x, 4, z, kind == 2 ? "minecraft:brown_carpet" : "minecraft:black_carpet");
    }

    /** 건초 더미 (피라미드 · 쇠스랑 대신 울타리) */
    static void hayStack(Blueprint b, int x, int z) {
        b.fill(x - 1, 1, z - 1, x + 1, 1, z + 1, "minecraft:hay_block[axis=y]");
        b.fill(x - 1, 2, z, x, 2, z, "minecraft:hay_block[axis=x]");
        b.set(x, 3, z, "minecraft:hay_block[axis=y]");
        b.set(x + 2, 1, z, "minecraft:spruce_fence");
        b.set(x + 2, 2, z, "minecraft:spruce_fence");
    }

    /**
     * 거대 허수아비 (허수아비 왕의 상 — 높이 약 20): 굵은 기둥 · 가로 팔 (누더기 망토가 늘어짐) · 건초와 갈색 양털 몸 · 3 × 3 호박 머리 (빛나는 눈 · 입) ·
     * 넓은 챙 검은 모자 · 손에 든 낫 (울타리 · 철 막대) — 원을 봄 (+x).
     */
    static void giantScarecrow(Blueprint b, int x, int z) {
        String post = "minecraft:stripped_dark_oak_log[axis=y]";
        b.fill(x - 2, 0, z - 2, x + 2, 0, z + 2, "minecraft:coarse_dirt|minecraft:podzol");
        b.fill(x, 1, z, x, 15, z, post);
        b.fill(x - 1, 1, z, x - 1, 2, z, "minecraft:stripped_dark_oak_wood");
        b.fill(x + 1, 1, z, x + 1, 2, z, "minecraft:stripped_dark_oak_wood");
        // 몸 (건초 · 갈색 양털 누더기)
        b.fill(x - 1, 6, z - 1, x + 1, 11, z + 1, "minecraft:hay_block[axis=y]");
        b.fill(x - 1, 6, z - 2, x + 1, 11, z - 2, "minecraft:brown_wool|minecraft:hay_block[axis=y]|minecraft:brown_wool");
        b.fill(x - 1, 6, z + 2, x + 1, 11, z + 2, "minecraft:brown_wool|minecraft:hay_block[axis=y]|minecraft:brown_wool");
        b.fill(x + 2, 7, z - 1, x + 2, 11, z + 1, "minecraft:brown_wool|minecraft:orange_wool|minecraft:brown_wool");
        b.fill(x + 2, 4, z, x + 2, 6, z, "minecraft:brown_wool");
        // 팔 (가로대 — z 방향) · 늘어진 망토
        b.fill(x, 11, z - 7, x, 11, z + 7, "minecraft:stripped_dark_oak_log[axis=z]");
        for (int s = -1; s <= 1; s += 2) {
            for (int k = 3; k <= 6; k++) {
                int drop = 1 + (int) (h(x, k * s, 209) * 3);
                b.fill(x + 1, 11 - drop, z + s * k, x + 1, 10, z + s * k, "minecraft:brown_wool|minecraft:gray_wool");
            }
            b.set(x, 10, z + s * 7, "minecraft:hay_block[axis=y]");
        }
        // 낫 (오른손)
        b.fill(x + 1, 6, z + 7, x + 1, 14, z + 7, "minecraft:spruce_fence");
        b.fill(x + 2, 14, z + 7, x + 4, 14, z + 7, "minecraft:iron_bars");
        b.set(x + 4, 13, z + 7, "minecraft:iron_bars");
        // 머리 (호박 3 × 3) · 눈 · 입 (빛)
        b.fill(x - 1, 12, z - 1, x + 1, 14, z + 1, "minecraft:pumpkin");
        b.set(x + 1, 13, z - 1, "minecraft:jack_o_lantern[facing=east]");
        b.set(x + 1, 13, z + 1, "minecraft:jack_o_lantern[facing=east]");
        b.set(x + 1, 12, z, "minecraft:jack_o_lantern[facing=east]");
        b.set(x + 1, 14, z, "minecraft:pumpkin");
        // 모자 (넓은 챙 · 높은 머리)
        b.fill(x - 2, 15, z - 2, x + 2, 15, z + 2, "minecraft:black_carpet");
        b.fill(x - 1, 15, z - 1, x + 1, 17, z + 1, "minecraft:black_wool");
        b.fill(x - 1, 16, z - 1, x + 1, 16, z + 1, "minecraft:black_wool");
        b.set(x, 18, z, "minecraft:black_carpet");
        b.fill(x - 1, 15, z - 1, x + 1, 15, z + 1, "minecraft:orange_wool");
        b.fill(x - 1, 16, z - 1, x + 1, 17, z + 1, "minecraft:black_wool");
        // 까마귀 대신 매단 랜턴 둘 (팔 끝)
        b.set(x, 10, z - 6, "minecraft:iron_chain[axis=y]");
        b.set(x, 9, z - 6, "minecraft:lantern[hanging=true]");
    }

    /** 마른 사과나무 (짧은 줄기 · 둥근 잎 · 사과 대신 호박 하나 밑) */
    static void orchardTree(Blueprint b, int x, int z, int seed) {
        int hh = 4 + (int) (h(seed, 3, 210) * 3);
        b.fill(x, 1, z, x, hh, z, "minecraft:oak_log[axis=y]");
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    double r = Math.hypot(dx, dz) + Math.abs(dy) * 0.8;
                    if (r > 2.4 || h(x + dx * 3 + dy, z + dz, 211) < 0.15) continue;
                    if (dx == 0 && dz == 0 && dy < 1) continue;
                    b.set(x + dx, hh + dy + 1, z + dz, "minecraft:oak_leaves[persistent=true]|minecraft:oak_leaves[persistent=true]|minecraft:flowering_azalea_leaves[persistent=true]");
                }
            }
        }
        if (h(seed, 4, 212) < 0.5) b.set(x + 1, 1, z, "minecraft:pumpkin");
    }

    // ================================================================== 공통 (2): 계단 신전 · 기둥 문 · 오벨리스크 · 뼈 아치

    /**
     * 계단 신전 (지구라트): 앞 zf 에서 뒤로 · 밑단 반폭 hw · 단 tiers (단마다 높이 3 · 3칸씩 들어감) · 단 가장자리 띠 (accent) · 가운데 큰 계단 · 꼭대기 사당 (문 ·
     * 빛) · 단 모서리 화로. sink = 땅에 묻힌 깊이 (모래에 반쯤 묻힌 신전).
     */
    static void ziggurat(Blueprint b, int zf, int hw, int tiers, String body, String band, String top, String stairs, String light, int sink) {
        int depth = hw * 2 + 1;
        int cz = zf - hw;
        b.air(-hw - 2, 1, zf + 2, hw + 2, tiers * 3 + 14, zf - depth - 2);
        for (int k = 0; k < tiers; k++) {
            int r = hw - k * 3;
            int y0 = k * 3 - sink;
            int y1 = y0 + 2;
            b.fill(-r, Math.min(y0, 0), cz - r, r, y1, cz + r, body);
            b.walls(-r, y1, cz - r, r, y1, cz + r, band);
            // 모서리 화로
            if (y1 + 1 >= 1) {
                for (int[] c : new int[][] {{-r, -r}, {r, -r}, {-r, r}, {r, r}}) {
                    b.set(c[0], y1 + 1, cz + c[1], "minecraft:campfire[lit=true,signal_fire=false,facing=south]");
                }
            }
        }
        int topY = tiers * 3 - sink;
        // 가운데 큰 계단 (앞쪽 · 폭 7)
        for (int y = Math.max(1, 1 - sink); y <= topY; y++) {
            int z = cz + hw - (y + sink - 1);
            if (z < cz) break;
            for (int x = -3; x <= 3; x++) b.set(x, y, z, stairs + "[facing=north,half=bottom]");
            b.fill(-3, Math.max(0, y - 4), z - 1, 3, y, z - 1, body);
            b.set(-4, y, z, band);
            b.set(4, y, z, band);
        }
        // 꼭대기 사당 (5 × 5 · 문 · 빛나는 머리)
        int r = hw - tiers * 3;
        int sy = topY + 1;
        b.fill(-3, sy, cz - 3, 3, sy + 5, cz + 3, top);
        b.air(-2, sy, cz - 2, 2, sy + 4, cz + 2);
        b.air(-1, sy, cz + 3, 1, sy + 3, cz + 3);
        b.fill(-4, sy + 6, cz - 4, 4, sy + 6, cz + 4, band);
        b.fill(-2, sy + 7, cz - 2, 2, sy + 7, cz + 2, top);
        b.set(0, sy + 8, cz, light);
        b.set(0, sy + 1, cz - 1, light);
        for (int[] c : new int[][] {{-3, 3}, {3, 3}}) b.set(c[0], sy + 4, cz + c[1] + 1, "minecraft:lantern[hanging=false]");
        if (r < 3) b.fill(-3, topY, cz - 3, 3, topY, cz + 3, body);
    }

    /** 오벨리스크 (받침 3 × 3 · 기둥 · 끝) */
    static void obelisk(Blueprint b, int x, int z, int hgt, String base, String shaft, String tip) {
        b.fill(x - 1, 0, z - 1, x + 1, 1, z + 1, base);
        b.fill(x, 2, z, x, hgt, z, shaft);
        b.set(x, hgt + 1, z, tip);
    }

    /** 두 기둥 문 (탑 반폭 2 · 높이 hgt · 가로대 · 가운데 빛) */
    static void pylonGate(Blueprint b, int z, int hgt, String body, String band, String light, String banner) {
        for (int sd : new int[] {-1, 1}) {
            int x0 = sd * 4;
            int x1 = sd * 8;
            for (int y = 0; y <= hgt; y++) {
                int in = y > hgt * 2 / 3 ? 1 : 0;
                b.fill(Math.min(x0, x1) + in, y, z - 2 + in, Math.max(x0, x1) - in, y, z + 2 - in, y % 5 == 4 ? band : body);
            }
            b.fill(Math.min(x0, x1), hgt + 1, z - 2, Math.max(x0, x1), hgt + 1, z + 2, band);
            if (banner != null) b.set(sd * 6, hgt - 3, z + 3, banner);
        }
        b.fill(-4, hgt - 2, z - 1, 4, hgt, z + 1, body);
        b.fill(-4, hgt + 1, z - 1, 4, hgt + 1, z + 1, band);
        b.set(0, hgt - 3, z + 2, light);
        b.air(-3, 1, z - 2, 3, hgt - 3, z + 2);
    }

    /** 뼈 아치 (등뼈 마디 — 반지름 rad · 마디 중심 (x, z) · 축 alongX: 아치가 x 로 걸침) */
    static void boneArch(Blueprint b, int x, int z, int rad, boolean alongX, String mat) {
        for (int k = 0; k <= 16; k++) {
            double a = Math.PI * k / 16;
            int u = (int) Math.round(Math.cos(a) * rad);
            int y = (int) Math.round(Math.sin(a) * rad * 1.1);
            for (int t = -1; t <= 0; t++) b.set(alongX ? x + u : x + t, y, alongX ? z + t : z + u, mat);
        }
    }

    // ================================================================== 사막 전갈 (사막 섬)

    /**
     * 전갈의 신전 (사막 섬 360, 2490 · 어귀 북쪽): 사암 지구라트 (다섯 단 · 주황 테라코타 띠 · 꼭대기 금 사당) · 원 옆 거대 전갈 상 (집게 · 들어 올린 꼬리 ·
     * 흑요석 독침) · 오벨리스크 길 · 두 기둥 문 · 모래 위 뼈와 선인장.
     */
    static void scorpions(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        String sand = "minecraft:sandstone|minecraft:cut_sandstone|minecraft:sandstone|minecraft:smooth_sandstone";
        ziggurat(b, -(R + 8), 16, 5, sand, "minecraft:orange_terracotta", "minecraft:cut_sandstone", "minecraft:sandstone_stairs", "minecraft:shroomlight", 0);
        b.set(0, 24, -(R + 8) - 16, "minecraft:gold_block");
        avenue(b, R + 2, F - 9, 2, "minecraft:smooth_sandstone|minecraft:cut_sandstone|minecraft:smooth_sandstone", "minecraft:orange_terracotta");
        for (int z = R + 6; z <= F - 13; z += 8) {
            for (int x : new int[] {-5, 5}) obelisk(b, x, z, 7 + (z / 8) % 2 * 2, "minecraft:cut_sandstone", "minecraft:chiseled_sandstone|minecraft:sandstone", "minecraft:gold_block");
        }
        pylonGate(b, F - 7, 12, "minecraft:sandstone|minecraft:cut_sandstone", "minecraft:orange_terracotta", "minecraft:shroomlight", "minecraft:orange_wall_banner[facing=south]");
        scorpionStatue(b, -(R + 14), -2);
        // 모래 위: 뼈 · 선인장 · 무너진 기둥
        for (int k = 0; k < 14; k++) {
            double a = Math.PI * 2 * k / 14 + h(k, 1, 221) * 0.3;
            int r = R + 12 + (int) (h(k, 2, 222) * (F - R - 18));
            int x = (int) Math.round(Math.cos(a) * r);
            int z = (int) Math.round(Math.sin(a) * r);
            if (Math.abs(x) < 9 && z > 0) continue;
            if (z < -(R + 4) && Math.abs(x) < 20) continue;
            if (Math.abs(x + R + 14) < 10 && Math.abs(z + 2) < 12) continue;
            int kind = k % 3;
            if (kind == 0) {
                b.fill(x, 1, z, x, 2 + (int) (h(k, 3, 223) * 2), z, "minecraft:cactus");
            } else if (kind == 1) {
                b.set(x, 1, z, "minecraft:bone_block[axis=x]");
                b.set(x + 1, 1, z, "minecraft:bone_block[axis=y]");
                b.set(x + 1, 2, z, "minecraft:skeleton_skull[rotation=4]");
            } else {
                b.fill(x, 1, z, x, 2 + (int) (h(k, 4, 224) * 3), z, "minecraft:cut_sandstone|minecraft:chiseled_sandstone");
                b.set(x + 1, 1, z, "minecraft:sandstone_slab[type=bottom]");
            }
        }
    }

    /**
     * 거대 전갈 상 (원 옆 — 원 (+x) 을 봄): 몸 마디 넷 (사암 · 테라코타) · 다리 여덟 · 집게 둘 · 들어 올려 원 쪽으로 굽은 꼬리 (마디 일곱) · 흑요석 독침 · 금 눈.
     */
    static void scorpionStatue(Blueprint b, int x, int z) {
        String body = "minecraft:cut_sandstone|minecraft:smooth_sandstone|minecraft:cut_sandstone";
        String dark = "minecraft:terracotta|minecraft:brown_terracotta";
        b.fill(x - 7, 0, z - 4, x + 5, 0, z + 4, "minecraft:smooth_sandstone|minecraft:sand");
        // 몸 (뒤 → 앞: x−5 … x+3)
        for (int k = 0; k < 4; k++) {
            int cx = x - 5 + k * 2;
            int w = k == 0 || k == 3 ? 2 : 3;
            b.fill(cx, 2, z - w, cx + 1, 3, z + w, body);
            b.fill(cx, 4, z - w + 1, cx + 1, 4, z + w - 1, dark);
        }
        // 머리 · 눈
        b.fill(x + 3, 2, z - 2, x + 4, 3, z + 2, body);
        b.set(x + 5, 3, z - 1, "minecraft:gold_block");
        b.set(x + 5, 3, z + 1, "minecraft:gold_block");
        // 다리 (양쪽 넷)
        for (int k = 0; k < 4; k++) {
            int lx = x - 4 + k * 2;
            for (int sd : new int[] {-1, 1}) {
                b.set(lx, 2, z + sd * 4, dark);
                b.set(lx, 1, z + sd * 5, dark);
                b.set(lx, 1, z + sd * 6, "minecraft:sandstone_wall");
            }
        }
        // 집게 (팔 · 두 갈래 집게)
        for (int sd : new int[] {-1, 1}) {
            b.fill(x + 5, 2, z + sd * 3, x + 7, 2, z + sd * 3, dark);
            b.fill(x + 8, 2, z + sd * 2, x + 8, 3, z + sd * 4, body);
            b.fill(x + 9, 2, z + sd * 2, x + 10, 2, z + sd * 2, body);
            b.fill(x + 9, 3, z + sd * 4, x + 10, 3, z + sd * 4, body);
        }
        // 꼬리 (뒤에서 위로 · 앞으로 굽음) · 독침
        int[][] tail = {{-7, 3}, {-8, 5}, {-8, 7}, {-7, 9}, {-5, 11}, {-3, 12}, {-1, 12}, {1, 11}};
        for (int[] p : tail) {
            b.fill(x + p[0], p[1], z - 1, x + p[0] + 1, p[1] + 1, z + 1, body);
            b.set(x + p[0], p[1] + 2, z, dark);
        }
        b.set(x + 2, 10, z, "minecraft:obsidian");
        b.set(x + 3, 9, z, "minecraft:crying_obsidian");
        b.set(x + 3, 8, z, "minecraft:obsidian");
    }

    // ================================================================== 거대 웜 (사막 섬)

    /**
     * 웜의 구덩이 (사막 섬 −320, 2780 · 어귀 북쪽): 모래에 반쯤 묻힌 붉은 사암 신전 (지구라트 아래 둘째 단까지 묻힘) · 원 옆에서 모래를 꿰뚫고 오르내리는 거대
     * 웜의 등뼈 (뼈 아치 여섯 · 머리뼈와 이빨) · 깊은 구덩이 셋 · 붉은 바위 기둥 · 두 기둥 문 · 붉은 사암 길.
     */
    static void worm(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        String red = "minecraft:red_sandstone|minecraft:cut_red_sandstone|minecraft:red_sandstone|minecraft:smooth_red_sandstone";
        ziggurat(b, -(R + 8), 16, 5, red, "minecraft:terracotta", "minecraft:cut_red_sandstone", "minecraft:red_sandstone_stairs", "minecraft:shroomlight", 5);
        // 묻힌 둘레에 모래 언덕
        for (int x = -22; x <= 22; x++) {
            for (int z = -(R + 8) - 38; z <= -(R + 8) + 4; z++) {
                double r = Math.max(Math.abs(x), Math.abs(z + R + 24));
                if (r < 17 || r > 21) continue;
                int hh = (int) Math.round((21 - r) * 0.8 + h(x, z, 231) * 1.5);
                if (hh > 0) b.fill(x, 1, z, x, hh, z, "minecraft:sand|minecraft:red_sand|minecraft:sand");
            }
        }
        avenue(b, R + 2, F - 9, 2, "minecraft:smooth_red_sandstone|minecraft:cut_red_sandstone|minecraft:red_sand", "minecraft:terracotta");
        for (int z = R + 6; z <= F - 13; z += 8) {
            for (int x : new int[] {-5, 5}) obelisk(b, x, z, 6, "minecraft:cut_red_sandstone", "minecraft:red_sandstone|minecraft:chiseled_red_sandstone", "minecraft:lantern[hanging=false]");
        }
        pylonGate(b, F - 7, 12, "minecraft:red_sandstone|minecraft:cut_red_sandstone", "minecraft:terracotta", "minecraft:shroomlight", "minecraft:red_wall_banner[facing=south]");
        // 웜 등뼈: 원 서쪽에서 모래를 꿰뚫는 마디 여섯 (z 를 따라 · 반지름이 오르내림)
        int wx = -(R + 13);
        for (int k = 0; k < 6; k++) {
            int z = -14 + k * 6;
            int rad = 5 + (int) Math.round(2.5 * Math.sin(k * 0.9));
            boneArch(b, wx + (int) Math.round(3 * Math.sin(k * 0.7)), z, rad, true, "minecraft:bone_block[axis=y]");
            b.fill(wx - rad - 1, 0, z - 1, wx + rad + 1, 0, z + 1, "minecraft:sand|minecraft:red_sand");
        }
        // 머리뼈 (북쪽 끝 · 벌린 턱 · 이빨)
        int hz = -22;
        b.fill(wx - 4, 1, hz - 3, wx + 4, 7, hz + 2, "minecraft:bone_block[axis=y]");
        b.air(wx - 3, 2, hz - 3, wx + 3, 5, hz + 1);
        for (int x = -3; x <= 3; x += 2) {
            b.set(wx + x, 5, hz - 3, "minecraft:pointed_dripstone[thickness=tip,vertical_direction=down,waterlogged=false]");
            b.set(wx + x, 2, hz - 3, "minecraft:pointed_dripstone[thickness=tip,vertical_direction=up,waterlogged=false]");
        }
        b.set(wx - 2, 6, hz - 3, "minecraft:black_concrete");
        b.set(wx + 2, 6, hz - 3, "minecraft:black_concrete");
        // 구덩이 셋 (모래 비탈 · 가운데 어두운 구멍)
        for (int[] p : new int[][] {{R + 16, 10}, {R + 12, -18}, {-(R + 6), R + 14}}) sinkhole(b, p[0], p[1], 5);
        // 붉은 바위 기둥
        for (int k = 0; k < 8; k++) {
            double a = Math.PI * 2 * k / 8 + 0.3;
            int r = F - 10;
            int x = (int) Math.round(Math.cos(a) * r);
            int z = (int) Math.round(Math.sin(a) * r);
            if (Math.abs(x) < 10 && z > 0) continue;
            int hh = 6 + (int) (h(k, 7, 232) * 8);
            for (int y = 0; y <= hh; y++) {
                String m = y % 3 == 2 ? "minecraft:terracotta" : y % 3 == 1 ? "minecraft:orange_terracotta" : "minecraft:red_sandstone";
                int rr = y > hh - 2 ? 0 : 1;
                b.fill(x - rr, y, z - rr, x + rr, y, z + rr, m);
            }
        }
    }

    /** 모래 구덩이 (반지름 r · 비탈 · 가운데 깊은 구멍 — 웜 굴) */
    static void sinkhole(Blueprint b, int x, int z, int r) {
        for (int dx = -r - 2; dx <= r + 2; dx++) {
            for (int dz = -r - 2; dz <= r + 2; dz++) {
                double q = Math.hypot(dx, dz);
                if (q > r + 2) continue;
                if (q <= r) {
                    int depth = (int) Math.round((r - q) * 1.2) + 1;
                    b.air(x + dx, 1 - depth, z + dz, x + dx, 2, z + dz);
                    b.set(x + dx, -depth, z + dz, q < 1.5 ? "minecraft:black_concrete" : "minecraft:sand|minecraft:red_sand");
                    if (q < 1.5) b.fill(x + dx, -depth - 6, z + dz, x + dx, -depth, z + dz, "minecraft:air");
                } else if (h(x + dx, z + dz, 233) < 0.5) b.set(x + dx, 1, z + dz, "minecraft:sand");
            }
        }
    }

    // ================================================================== 크라켄 (바다 섬)

    /**
     * 크라켄의 바다 신전 (바다 섬 −2790, −170 · 어귀 동쪽): 프리즈머린 둥근 신전 (기둥 현관 · 박공 · 짙은 프리즈머린 둥근 지붕 · 바다 랜턴 꼭대기) · 원을 둘러
     * 땅에서 솟은 촉수 여섯 (굽은 기둥 · 빨판) · 부서진 배 (돛대 · 찢긴 돛) · 죽은 산호 · 바다 랜턴 길 · 촉수 아치 문.
     */
    static void kraken(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        rotunda(b, -(R + 17), 9, "minecraft:prismarine_bricks|minecraft:prismarine|minecraft:prismarine_bricks", "minecraft:dark_prismarine",
                "minecraft:dark_prismarine_stairs", "minecraft:prismarine_brick_stairs", "minecraft:sea_lantern", "minecraft:light_blue_stained_glass");
        avenue(b, R + 2, F - 9, 2, "minecraft:prismarine_bricks|minecraft:dark_prismarine|minecraft:prismarine_bricks", "minecraft:dark_prismarine");
        for (int z = R + 5; z <= F - 12; z += 6) {
            for (int x : new int[] {-4, 4}) {
                b.fill(x, 1, z, x, 2, z, "minecraft:prismarine_wall");
                b.set(x, 3, z, "minecraft:sea_lantern");
            }
        }
        // 촉수 여섯 (원 둘레 · 원 쪽으로 굽음)
        for (int k = 0; k < 6; k++) {
            double a = Math.PI * 2 * (k + 0.5) / 6;
            int x = (int) Math.round(Math.cos(a) * (R + 8));
            int z = (int) Math.round(Math.sin(a) * (R + 8));
            if (z > R) continue;
            tentacle(b, x, z, -Math.cos(a), -Math.sin(a), 14 + (int) (h(k, 1, 241) * 6), k);
        }
        // 촉수 아치 문 (두 촉수가 위에서 맞닿음)
        int gz = F - 7;
        for (int sd : new int[] {-1, 1}) {
            for (int k = 0; k <= 12; k++) {
                double t = k / 12.0;
                int x = sd * (int) Math.round(6 - 5 * Math.sin(t * Math.PI / 2) * t);
                int y = (int) Math.round(t * 11);
                int th = k < 6 ? 1 : 0;
                b.fill(x - th, y, gz - th, x + th, y, gz + th, k % 3 == 0 ? "minecraft:dark_prismarine" : "minecraft:prismarine");
                if (k % 3 == 1) b.set(x + sd * (th + 1), y, gz, "minecraft:prismarine_wall");
            }
        }
        b.set(0, 11, gz, "minecraft:sea_lantern");
        // 부서진 배 (원 남쪽 옆)
        wreck(b, R + 14, -6);
        // 죽은 산호 · 바다 랜턴 무더기
        for (int k = 0; k < 18; k++) {
            int x = (int) ((h(k, 1, 242) - 0.5) * 2 * (F - 8));
            int z = (int) ((h(k, 2, 243) - 0.5) * 2 * (F - 8));
            if (Math.hypot(x, z) < R + 6 || Math.hypot(x, z) > F - 4 || Math.abs(x) < 7 && z > 0 || z < -(R + 4) && Math.abs(x) < 16) continue;
            String[] coral = {"minecraft:dead_brain_coral_block", "minecraft:dead_tube_coral_block", "minecraft:dead_fire_coral_block", "minecraft:dead_horn_coral_block"};
            b.set(x, 1, z, coral[k % 4]);
            if (k % 2 == 0) b.set(x + 1, 1, z, coral[(k + 1) % 4]);
            b.set(x, 2, z, k % 3 == 0 ? "minecraft:dead_brain_coral" : "minecraft:dead_tube_coral");
        }
    }

    /**
     * 둥근 신전 (가운데 zc · 반지름 r): 둥근 벽 (기둥띠 · 창) · 둥근 지붕 (반구) · 꼭대기 빛 · 앞 현관 (기둥 넷 · 박공) · 계단 기단.
     */
    static void rotunda(Blueprint b, int zc, int r, String wall, String roofFull, String roofStair, String stair2, String light, String glass) {
        int H = 10;
        b.air(-r - 4, 1, zc + r + 9, r + 4, H + r + 8, zc - r - 3);
        b.fill(-r - 2, 0, zc - r - 2, r + 2, 1, zc + r + 2, roofFull);
        for (int x = -r - 1; x <= r + 1; x++) {
            for (int z = -r - 1; z <= r + 1; z++) {
                double q = Math.hypot(x, z);
                if (q > r + 0.5) continue;
                if (q > r - 0.6) {
                    double ang = Math.atan2(z, x);
                    boolean pil = Math.floorMod((int) Math.round(ang / (Math.PI / 8)), 2) == 0;
                    b.fill(x, 2, zc + z, x, H, zc + z, pil ? roofFull : wall);
                    if (!pil) b.fill(x, 5, zc + z, x, 8, zc + z, glass);
                } else b.set(x, 1, zc + z, "minecraft:dark_prismarine|minecraft:prismarine_bricks");
            }
        }
        // 둥근 지붕
        for (int x = -r - 1; x <= r + 1; x++) {
            for (int z = -r - 1; z <= r + 1; z++) {
                double q = Math.hypot(x, z);
                if (q > r + 0.6) continue;
                int top = H + 1 + (int) Math.round(Math.sqrt(Math.max(0, (r + 0.6) * (r + 0.6) - q * q)) * 0.75);
                b.set(x, top, zc + z, roofFull);
                b.set(x, top - 1, zc + z, roofFull);
            }
        }
        int crown = H + 1 + (int) Math.round((r + 0.6) * 0.75);
        b.set(0, crown + 1, zc, light);
        b.set(0, crown + 2, zc, "minecraft:prismarine_wall");
        b.set(0, crown + 3, zc, light);
        // 안 빛 · 가운데 받침
        b.fill(-1, 2, zc - 1, 1, 2, zc + 1, roofFull);
        b.set(0, 3, zc, light);
        // 현관 (앞 +z · 기둥 넷 · 박공)
        int pz0 = zc + r;
        int pz1 = zc + r + 5;
        b.fill(-6, 1, pz0, 6, 1, pz1, roofFull);
        for (int x : new int[] {-5, -2, 2, 5}) b.fill(x, 2, pz1 - 1, x, 8, pz1 - 1, "minecraft:prismarine_bricks");
        b.fill(-6, 9, pz0, 6, 9, pz1, roofFull);
        for (int k = 0; k <= 6; k++) {
            for (int z = pz0; z <= pz1; z++) {
                b.set(-7 + k, 10 + k, z, roofStair + "[facing=east,half=bottom]");
                b.set(7 - k, 10 + k, z, roofStair + "[facing=west,half=bottom]");
            }
            for (int x = -6 + k; x <= 6 - k; x++) b.set(x, 10 + k, pz1, roofFull);
        }
        b.set(0, 13, pz1 + 1, light);
        b.air(-2, 2, zc + r - 1, 2, 7, zc + r);
        for (int x = -6; x <= 6; x++) b.set(x, 1, pz1 + 1, stair2 + "[facing=north,half=bottom]");
    }

    /** 촉수 (밑동 (x, z) · 굽는 방향 (ux, uz) · 높이 hgt): 굵기가 줄며 원 쪽으로 휘고 끝이 말림 · 빨판 (짙은 프리즈머린) */
    static void tentacle(Blueprint b, int x, int z, double ux, double uz, int hgt, int seed) {
        double px = x;
        double pz = z;
        for (int y = 0; y <= hgt; y++) {
            double t = (double) y / hgt;
            double r = 2.2 * (1 - t) + 0.5;
            px += ux * (t * t * 1.6);
            pz += uz * (t * t * 1.6);
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    double q = Math.hypot(dx, dz);
                    if (q > r) continue;
                    String m = q > r - 0.8 && (y + dx + dz) % 4 == 0 ? "minecraft:dark_prismarine" : "minecraft:prismarine|minecraft:warped_wart_block|minecraft:prismarine";
                    b.set((int) Math.round(px) + dx, y, (int) Math.round(pz) + dz, m);
                }
            }
        }
        b.set((int) Math.round(px + ux), hgt, (int) Math.round(pz + uz), "minecraft:prismarine");
        b.set((int) Math.round(px + ux * 2), hgt - 1, (int) Math.round(pz + uz * 2), "minecraft:prismarine");
    }

    /** 부서진 배 (선체 반쪽 · 갑판 · 돛대 · 찢긴 돛 · 거미줄 · 상자) */
    static void wreck(Blueprint b, int x, int z) {
        for (int k = -7; k <= 7; k++) {
            int w = 3 - Math.abs(k) / 3;
            for (int sd : new int[] {-1, 1}) {
                b.fill(x + sd * w, 0, z + k, x + sd * w, 2 + (Math.abs(k) < 5 ? 1 : 0), z + k, "minecraft:spruce_planks|minecraft:dark_oak_planks|minecraft:spruce_planks");
            }
            b.fill(x - w + 1, 0, z + k, x + w - 1, 0, z + k, "minecraft:spruce_planks");
            if (h(x, k, 244) < 0.4) b.set(x + (k % 2 == 0 ? 1 : -1), 1, z + k, "minecraft:spruce_slab[type=bottom]");
        }
        b.fill(x, 1, z - 1, x, 11, z - 1, "minecraft:stripped_spruce_log[axis=y]");
        b.fill(x - 3, 9, z - 1, x + 3, 9, z - 1, "minecraft:stripped_spruce_log[axis=x]");
        for (int xx = -3; xx <= 3; xx++) {
            int drop = 2 + (int) (h(xx, z, 245) * 4);
            b.fill(x + xx, 9 - drop, z, x + xx, 8, z, xx % 3 == 0 ? "minecraft:cobweb" : "minecraft:white_wool");
        }
        b.set(x, 1, z + 4, "minecraft:barrel[facing=up,open=false]");
        b.set(x + 1, 1, z + 5, "minecraft:chest[facing=west,type=single,waterlogged=false]");
    }

    // ================================================================== 요르문간드 (뱀의 섬)

    /**
     * 세계 뱀의 섬 (뱀의 섬 −3090, 300 · 어귀 동쪽): 우로보로스 문 (제 꼬리를 문 뱀 — 선 고리 · 비늘 · 금 눈) 이 원 뒤 신전 대신 섬 · 땅에서 솟았다 들어가는
     * 뱀 등뼈 (이끼 낀 돌 아치) · 룬 선돌 고리 · 바다 랜턴 길.
     */
    static void jormungandr(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        ouroboros(b, -(R + 12), 13);
        avenue(b, R + 2, F - 8, 2, "minecraft:mossy_stone_bricks|minecraft:stone_bricks|minecraft:mossy_cobblestone", "minecraft:prismarine_bricks");
        for (int z = R + 5; z <= F - 10; z += 6) {
            for (int x : new int[] {-4, 4}) {
                b.fill(x, 1, z, x, 2, z, "minecraft:mossy_stone_brick_wall");
                b.set(x, 3, z, "minecraft:sea_lantern");
            }
        }
        // 뱀 등뼈 (원 둘레 반 바퀴 — 남서쪽)
        for (int k = 0; k < 9; k++) {
            double a = Math.PI * (0.55 + k * 0.11);
            int x = (int) Math.round(Math.cos(a) * (R + 14));
            int z = (int) Math.round(Math.sin(a) * (R + 14));
            int rad = 3 + (k % 3);
            boneArch(b, x, z, rad, Math.abs(Math.sin(a)) > 0.7, k % 2 == 0 ? "minecraft:mossy_stone_bricks" : "minecraft:prismarine_bricks");
        }
        // 룬 선돌 (반지름 R + 6 둘레 · 원 문 사이)
        for (int k = 0; k < 8; k++) {
            double a = Math.PI * 2 * (k + 0.5) / 8;
            int x = (int) Math.round(Math.cos(a) * (R + 6));
            int z = (int) Math.round(Math.sin(a) * (R + 6));
            int hh = 3 + (int) (h(k, 1, 251) * 3);
            b.fill(x, 1, z, x, hh, z, "minecraft:mossy_cobblestone|minecraft:mossy_stone_bricks|minecraft:cobblestone");
            b.set(x, hh / 2 + 1, z, "minecraft:prismarine");
        }
    }

    /** 우로보로스 (설계 z 가운데 · 반지름 r — x·y 평면에 선 고리, 두께 3 · 비늘 무늬 · 머리가 꼭대기에서 꼬리를 묾) */
    static void ouroboros(Blueprint b, int z, int r) {
        b.fill(-r - 4, 0, z - 3, r + 4, 0, z + 3, "minecraft:mossy_stone_bricks|minecraft:stone_bricks");
        for (int k = 0; k < 360; k += 2) {
            double a = Math.toRadians(k);
            int x = (int) Math.round(Math.cos(a) * r);
            int y = r + 1 + (int) Math.round(Math.sin(a) * r);
            for (int t = -1; t <= 1; t++) {
                for (int dz = -1; dz <= 1; dz++) {
                    double ox = Math.cos(a) * t;
                    double oy = Math.sin(a) * t;
                    String m = (k / 10 + t + dz) % 3 == 0 ? "minecraft:dark_prismarine" : "minecraft:prismarine|minecraft:green_terracotta|minecraft:prismarine";
                    b.set((int) Math.round(x + ox), (int) Math.round(y + oy), z + dz, m);
                }
            }
        }
        // 머리 (꼭대기 오른쪽) · 눈 · 문 꼬리
        int hy = 2 * r + 1;
        b.fill(1, hy - 1, z - 2, 4, hy + 2, z + 2, "minecraft:dark_prismarine");
        b.set(3, hy + 1, z - 2, "minecraft:gold_block");
        b.set(3, hy + 1, z + 2, "minecraft:gold_block");
        b.fill(-2, hy - 1, z - 1, 0, hy, z + 1, "minecraft:prismarine");
        b.set(5, hy, z, "minecraft:dark_prismarine_stairs[facing=west,half=top]");
        // 받침 · 바다 랜턴
        for (int x : new int[] {-r, r}) {
            b.fill(x - 1, 0, z - 2, x + 1, 2, z + 2, "minecraft:stone_bricks");
            b.set(x, 3, z + 2, "minecraft:sea_lantern");
        }
    }

    // ================================================================== 공통 (3): 박공 전당

    /** 전당 재료 */
    record Pal(String wall, String trim, String roofStair, String roofFull, String floor, String glass, String light, String hang, String banner, String post) {}

    /**
     * 박공 전당 (앞 zf 에서 뒤로 · 반폭 hw · 깊이 dd · 벽 높이 wh): 두 단 기단 (앞 계단) · 벽 · 모서리와 4칸마다 버팀벽 (위 랜턴) · 옆 높은 창 · 1:1 박공 지붕 (4칸마다
     * 갈비 · 처마 받침) · 앞 박공 둥근 창 · 아치 정문 · 현관 기둥 둘과 작은 박공 · 앞 깃발 · 안: 기둥 두 줄 · 매단 등 · 제단.
     */
    static void gableHall(Blueprint b, int zf, int hw, int dd, int wh, Pal p) {
        int zb = zf - dd + 1;
        b.air(-hw - 4, 1, zf + 6, hw + 4, wh + hw + 8, zb - 3);
        for (int k = 1; k <= 2; k++) {
            int w = hw + 4 - k;
            b.fill(-w, 0, zf + 4 - k, w, k, zb - 3 + k, p.trim());
            for (int x = -w; x <= w; x++) b.set(x, k, zf + 4 - k, p.roofStair() + "[facing=north,half=bottom]");
        }
        int fy = 2;
        b.fill(-hw + 1, fy, zf - 1, hw - 1, fy, zb + 1, p.floor());
        b.fill(-hw, fy + 1, zf, hw, fy + wh, zb, p.wall());
        b.air(-hw + 1, fy + 1, zf - 1, hw - 1, fy + wh, zb + 1);
        for (int z = zf; z >= zb; z -= 4) {
            for (int sd : new int[] {-1, 1}) {
                b.fill(sd * hw, fy + 1, z, sd * hw, fy + wh, z, p.trim());
                b.fill(sd * (hw + 1), fy + 1, z, sd * (hw + 1), fy + wh - 3, z, p.trim());
                b.set(sd * (hw + 1), fy + wh - 2, z, p.roofStair() + "[facing=" + (sd < 0 ? "east" : "west") + ",half=bottom]");
                if (z != zf && z != zb) b.set(sd * (hw + 1), fy + wh - 1, z, p.light());
            }
        }
        for (int z = zf - 2; z > zb; z -= 4) {
            for (int sd : new int[] {-1, 1}) b.fill(sd * hw, fy + 4, z, sd * hw, fy + wh - 2, z, p.glass());
        }
        // 지붕
        int RW = hw + 1;
        int eave = fy + wh + 1;
        for (int k = 0; k < RW; k++) {
            int y = eave + k;
            for (int z = zf + 1; z >= zb - 1; z--) {
                boolean rib = Math.floorMod(z - zf - 1, 4) == 0;
                String st = rib ? p.trim().replace("|", "#").split("#")[0] : p.roofStair();
                if (rib) {
                    b.set(-RW + k, y, z, p.roofStair() + "[facing=east,half=bottom]");
                    b.set(RW - k, y, z, p.roofStair() + "[facing=west,half=bottom]");
                    b.set(-RW + k, y - 1, z, st);
                    b.set(RW - k, y - 1, z, st);
                } else {
                    b.set(-RW + k, y, z, p.roofStair() + "[facing=east,half=bottom]");
                    b.set(RW - k, y, z, p.roofStair() + "[facing=west,half=bottom]");
                }
            }
            for (int x = -(hw - k - 1); x <= hw - k - 1; x++) {
                b.set(x, y, zf, p.wall());
                b.set(x, y, zb, p.wall());
            }
        }
        b.fill(0, eave + RW, zf + 1, 0, eave + RW, zb - 1, p.roofFull());
        b.fill(0, eave + RW - 1, zf, 0, eave + RW - 1, zb, p.roofFull());
        // 둥근 창 (앞 박공)
        int wc = eave + 5;
        for (int x = -3; x <= 3; x++) {
            for (int y = -3; y <= 3; y++) {
                double r = Math.hypot(x, y);
                if (r <= 2.6) b.set(x, wc + y, zf, x == 0 || y == 0 ? p.trim().split("\\|")[0] : p.glass());
                else if (r <= 3.5) b.set(x, wc + y, zf, p.trim().split("\\|")[0]);
            }
        }
        b.set(0, wc, zf, p.light().contains("lantern") ? p.glass() : p.light());
        // 정문 (아치) · 현관
        b.air(-3, fy + 1, zf, 3, fy + 6, zf);
        b.air(-2, fy + 7, zf, 2, fy + 7, zf);
        b.set(-3, fy + 7, zf, p.roofStair() + "[facing=west,half=top]");
        b.set(3, fy + 7, zf, p.roofStair() + "[facing=east,half=top]");
        for (int x : new int[] {-5, 5}) {
            b.fill(x, fy + 1, zf + 3, x, fy + 7, zf + 3, p.trim());
            b.set(x, fy + 8, zf + 3, p.light());
        }
        b.fill(-6, fy + 8, zf + 1, 6, fy + 8, zf + 3, p.roofFull());
        for (int k = 0; k <= 5; k++) {
            for (int z = zf + 1; z <= zf + 4; z++) {
                b.set(-7 + k, fy + 9 + k, z, p.roofStair() + "[facing=east,half=bottom]");
                b.set(7 - k, fy + 9 + k, z, p.roofStair() + "[facing=west,half=bottom]");
            }
            for (int x = -6 + k; x <= 6 - k; x++) b.set(x, fy + 9 + k, zf + 3, p.wall());
        }
        if (p.banner() != null) {
            for (int x : new int[] {-hw + 3, hw - 3}) b.set(x, fy + wh - 2, zf + 1, p.banner());
        }
        // 안: 기둥 두 줄 · 매단 등 · 제단 (뒤)
        for (int z = zf - 4; z > zb + 4; z -= 5) {
            for (int x : new int[] {-hw / 2, hw / 2}) {
                b.fill(x, fy + 1, z, x, fy + wh, z, p.trim());
                b.set(x + (x < 0 ? 2 : -2), fy + wh - 1, z, p.hang());
            }
        }
        b.fill(-3, fy + 1, zb + 1, 3, fy + 1, zb + 3, p.trim());
        b.fill(-2, fy + 2, zb + 1, 2, fy + 2, zb + 2, p.roofFull());
        b.set(0, fy + 3, zb + 1, p.light());
    }

    // ================================================================== 니드호그 (북쪽 섬)

    /**
     * 뿌리 갉는 용 (북쪽 섬 −420, −2370 · 어귀 동쪽): 나스트론드 (시체의 물가 — 뱀 등뼈로 엮은 검은 전당: 짙은 참나무 · 심층암 · 뼈 갈비) · 영역 위를 가로질러
     * 아치로 솟은 세계수의 거대한 뿌리 셋 (갉아 먹힌 자국 · 늘어진 뿌리 · 이끼) · 용의 뼈 (머리뼈 · 날개뼈) · 뼈 기둥 길.
     */
    static void nidhogg(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        Pal p = new Pal("minecraft:dark_oak_planks|minecraft:deepslate_bricks|minecraft:dark_oak_planks", "minecraft:stripped_dark_oak_log[axis=y]|minecraft:bone_block[axis=y]",
                "minecraft:deepslate_tile_stairs", "minecraft:deepslate_tiles", "minecraft:dark_oak_planks|minecraft:deepslate_tiles", "minecraft:green_stained_glass",
                "minecraft:soul_lantern[hanging=false]", "minecraft:soul_lantern[hanging=true]", "minecraft:green_wall_banner[facing=south]", "minecraft:dark_oak_fence");
        gableHall(b, -(R + 8), 12, 26, 10, p);
        avenue(b, R + 2, F - 9, 2, "minecraft:rooted_dirt|minecraft:coarse_dirt|minecraft:podzol|minecraft:mud_bricks", "minecraft:dark_oak_log[axis=z]");
        for (int z = R + 5; z <= F - 12; z += 6) {
            for (int x : new int[] {-4, 4}) {
                b.fill(x, 1, z, x, 4, z, "minecraft:bone_block[axis=y]");
                b.set(x, 5, z, "minecraft:skeleton_skull[rotation=" + (x < 0 ? 12 : 4) + "]");
            }
        }
        // 세계수의 뿌리 셋 (영역을 가로지르는 큰 아치)
        rootArch(b, -(F - 8), -6, F - 10, 20, 31, 0);
        rootArch(b, -(F - 14), R + 12, F - 22, 9, 15, 1);
        rootArch(b, R + 6, -(R + 4), F - 6, -(R + 26), 17, 2);
        // 용의 뼈 (원 남쪽 옆): 머리뼈 · 날개뼈 둘
        dragonSkull(b, R + 16, 6);
        for (int sd : new int[] {-1, 1}) {
            for (int k = 0; k <= 10; k++) {
                int x = R + 12 + k;
                int y = 1 + (int) Math.round(Math.sin(k / 10.0 * Math.PI) * 6);
                b.set(x, y, 6 + sd * (3 + k / 2), "minecraft:bone_block[axis=x]");
            }
        }
        // 문: 뱀 기둥 둘 (뼈 · 짙은 참나무 · 늘어진 뿌리)
        for (int x : new int[] {-5, 5}) {
            b.fill(x, 0, F - 8, x, 9, F - 8, "minecraft:dark_oak_log[axis=y]");
            for (int y = 1; y <= 9; y += 2) b.set(x + (x < 0 ? -1 : 1), y, F - 8, "minecraft:bone_block[axis=y]");
            b.set(x, 10, F - 8, "minecraft:soul_lantern[hanging=false]");
        }
        b.fill(-5, 9, F - 8, 5, 9, F - 8, "minecraft:dark_oak_log[axis=x]");
        for (int x = -4; x <= 4; x += 2) b.set(x, 8, F - 8, "minecraft:hanging_roots");
    }

    /** 뿌리 아치 (설계 (x0, z0) → (x1, z1) · 높이 hgt · 굵기가 가운데서 줄고 · 이끼 · 늘어진 뿌리 · 갉힌 자국) */
    static void rootArch(Blueprint b, int x0, int z0, int x1, int z1, int hgt, int seed) {
        int n = Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0)) * 2;
        for (int k = 0; k <= n; k++) {
            double t = (double) k / n;
            double x = x0 + (x1 - x0) * t + Math.sin(t * 7 + seed) * 1.5;
            double z = z0 + (z1 - z0) * t + Math.cos(t * 5 + seed) * 1.5;
            double y = Math.sin(t * Math.PI) * hgt - 2;
            double r = 2.6 - Math.sin(t * Math.PI) * 1.1;
            for (int dx = -3; dx <= 3; dx++) {
                for (int dy = -3; dy <= 3; dy++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        if (Math.sqrt(dx * dx + dy * dy + dz * dz) > r) continue;
                        int yy = (int) Math.round(y) + dy;
                        if (yy < 0) continue;
                        String m = dy == (int) Math.ceil(r) - 1 && h(k, dx + dz, 261 + seed) < 0.4 ? "minecraft:moss_block" : "minecraft:dark_oak_wood|minecraft:mangrove_wood|minecraft:dark_oak_wood";
                        if (Math.abs(t - 0.62) < 0.02 && dy > 0) m = "minecraft:stripped_dark_oak_wood"; // 갉힌 자국
                        b.set((int) Math.round(x) + dx, yy, (int) Math.round(z) + dz, m);
                    }
                }
            }
            if (k % 5 == 0 && y > 4) {
                b.set((int) Math.round(x), (int) Math.round(y - r - 1), (int) Math.round(z), "minecraft:hanging_roots");
            }
        }
    }

    /** 용의 머리뼈 (설계 (x, z) · 앞 = −x — 원 쪽) */
    static void dragonSkull(Blueprint b, int x, int z) {
        b.fill(x - 3, 1, z - 3, x + 3, 6, z + 3, "minecraft:bone_block[axis=y]");
        b.air(x - 3, 2, z - 2, x - 1, 4, z + 2);
        b.fill(x - 7, 1, z - 2, x - 4, 2, z + 2, "minecraft:bone_block[axis=x]");
        b.fill(x - 7, 4, z - 2, x - 4, 4, z + 2, "minecraft:bone_block[axis=x]");
        for (int k = -1; k <= 1; k += 2) {
            b.set(x - 6, 3, z + k * 2, "minecraft:pointed_dripstone[thickness=tip,vertical_direction=up,waterlogged=false]");
            b.set(x - 2, 5, z + k * 3, "minecraft:black_concrete");
            b.fill(x + 2, 6, z + k * 2, x + 5, 9, z + k * 3, "minecraft:bone_block[axis=y]");
        }
    }

    // ================================================================== 스콜과 하티 (북쪽 섬)

    /**
     * 해와 달의 쫓김 (북쪽 섬 420, −2390 · 어귀 남쪽): 해의 탑 (금 · 버섯불 원판) 과 달의 탑 (석영 · 진주빛 개구리불 원판) 이 전당 양옆에 · 북유럽 긴 전당
     * (가문비 · 돌 · 해와 달 무늬) · 길 어귀의 두 늑대 상 (해를 쫓는 스콜 — 잿빛, 달을 쫓는 하티 — 흰빛) · 해·달 줄에 맞춘 선돌.
     */
    static void skollHati(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        Pal p = new Pal("minecraft:spruce_planks|minecraft:stone_bricks|minecraft:spruce_planks", "minecraft:stripped_spruce_log[axis=y]",
                "minecraft:spruce_stairs", "minecraft:spruce_planks", "minecraft:spruce_planks|minecraft:polished_andesite", "minecraft:yellow_stained_glass",
                "minecraft:lantern[hanging=false]", "minecraft:lantern[hanging=true]", "minecraft:yellow_wall_banner[facing=south]", "minecraft:spruce_fence");
        gableHall(b, -(R + 8), 11, 24, 9, p);
        celestialTower(b, -(R + 22), -(R + 16), true);
        celestialTower(b, R + 22, -(R + 16), false);
        avenue(b, R + 2, F - 9, 2, "minecraft:polished_andesite|minecraft:stone_bricks|minecraft:andesite", "minecraft:spruce_slab[type=bottom]");
        for (int z = R + 5; z <= F - 12; z += 6) {
            for (int x : new int[] {-4, 4}) {
                b.fill(x, 1, z, x, 2, z, "minecraft:stone_brick_wall");
                b.set(x, 3, z, x < 0 ? "minecraft:shroomlight" : "minecraft:pearlescent_froglight[axis=y]");
            }
        }
        wolf(b, -9, F - 10, "minecraft:gray_wool|minecraft:light_gray_wool", "minecraft:gold_block");
        wolf(b, 9, F - 10, "minecraft:white_wool|minecraft:light_gray_wool", "minecraft:quartz_block");
        for (int k = 0; k < 10; k++) {
            double a = Math.PI * 2 * k / 10;
            int x = (int) Math.round(Math.cos(a) * (R + 8));
            int z = (int) Math.round(Math.sin(a) * (R + 8));
            if (z < -(R + 2) || Math.abs(x) < 6 && z > 0) continue;
            int hh = 4 + (int) (h(k, 1, 271) * 3);
            b.fill(x, 1, z, x, hh, z, "minecraft:stone|minecraft:andesite|minecraft:mossy_cobblestone");
            b.set(x, hh + 1, z, k % 2 == 0 ? "minecraft:gold_block" : "minecraft:quartz_block");
        }
    }

    /** 해 · 달 탑 (설계 (x, z) · 3 × 3 · 높이 24 · 꼭대기 원판 지름 9 — 해 = 금 · 버섯불, 달 = 석영 · 개구리불) */
    static void celestialTower(Blueprint b, int x, int z, boolean sun) {
        String body = sun ? "minecraft:stone_bricks|minecraft:gold_block|minecraft:stone_bricks|minecraft:stone_bricks" : "minecraft:stone_bricks|minecraft:quartz_bricks|minecraft:stone_bricks";
        b.fill(x - 2, 0, z - 2, x + 2, 2, z + 2, "minecraft:polished_andesite");
        b.fill(x - 1, 3, z - 1, x + 1, 22, z + 1, body);
        b.fill(x - 2, 22, z - 2, x + 2, 22, z + 2, sun ? "minecraft:gold_block" : "minecraft:quartz_block");
        String disc = sun ? "minecraft:gold_block" : "minecraft:quartz_block";
        String core = sun ? "minecraft:shroomlight" : "minecraft:pearlescent_froglight[axis=y]";
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                double r = Math.hypot(dx, dy);
                if (r > 4.4) continue;
                if (!sun && Math.hypot(dx - 2, dy - 1) < 3.2) continue; // 달 = 초승달
                b.set(x + dx, 28 + dy, z, r < 2.8 ? core : disc);
            }
        }
        if (sun) {
            for (int k = 0; k < 8; k++) {
                double a = Math.PI * k / 4;
                b.set(x + (int) Math.round(Math.cos(a) * 6), 28 + (int) Math.round(Math.sin(a) * 6), z, "minecraft:gold_block");
            }
        }
        b.fill(x, 23, z, x, 23, z, "minecraft:iron_chain[axis=y]");
    }

    /** 늑대 상 (설계 (x, z) · 앞 = −z (원 쪽) · 앉아서 울부짖음 · 몸 wool · 눈 eye) */
    static void wolf(Blueprint b, int x, int z, String fur, String eye) {
        b.fill(x - 2, 0, z - 3, x + 2, 1, z + 4, "minecraft:polished_andesite");
        b.fill(x - 1, 2, z, x + 1, 4, z + 3, fur);
        b.fill(x - 1, 2, z - 2, x + 1, 6, z - 1, fur);
        b.fill(x - 1, 7, z - 2, x + 1, 9, z - 1, fur);
        b.fill(x, 9, z - 4, x, 10, z - 3, fur);
        b.set(x, 11, z - 4, fur);
        b.set(x - 1, 10, z - 1, fur);
        b.set(x + 1, 10, z - 1, fur);
        b.set(x - 1, 8, z - 3, eye);
        b.set(x + 1, 8, z - 3, eye);
        b.fill(x, 2, z + 4, x, 4, z + 5, fur);
        b.set(x - 1, 2, z - 3, fur);
        b.set(x + 1, 2, z - 3, fur);
    }

    // ================================================================== 이미르 (북쪽 섬)

    /**
     * 서리 거인의 시신 (북쪽 섬 0, −2860 · 어귀 남쪽): 얼음 전당 (단단한 얼음 벽 · 푸른 얼음 기둥 · 눈 지붕) · 원 옆 얼음에 반쯤 묻힌 거인의 해골 (머리뼈 지름
     * 11 · 갈비 · 팔뼈) · 얼음 봉우리 · 모닥불 (따뜻한 자리) · 얼음 기둥 길.
     */
    static void ymir(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        Pal p = new Pal("minecraft:packed_ice|minecraft:packed_ice|minecraft:snow_block", "minecraft:blue_ice", "minecraft:polished_diorite_stairs",
                "minecraft:snow_block", "minecraft:packed_ice|minecraft:polished_diorite", "minecraft:light_blue_stained_glass", "minecraft:soul_lantern[hanging=false]",
                "minecraft:soul_lantern[hanging=true]", "minecraft:light_blue_wall_banner[facing=south]", "minecraft:diorite_wall");
        gableHall(b, -(R + 8), 12, 26, 11, p);
        avenue(b, R + 2, F - 9, 2, "minecraft:packed_ice|minecraft:snow_block|minecraft:polished_diorite", "minecraft:blue_ice");
        for (int z = R + 5; z <= F - 12; z += 6) {
            for (int x : new int[] {-4, 4}) {
                b.fill(x, 1, z, x, 3, z, "minecraft:blue_ice");
                b.set(x, 4, z, "minecraft:soul_lantern[hanging=false]");
            }
        }
        giantSkull(b, -(R + 14), -4);
        // 갈비 (머리뼈 남쪽으로 · 얼음에 반쯤)
        for (int k = 0; k < 6; k++) boneArch(b, -(R + 14), 10 + k * 4, 6 - k / 2, true, "minecraft:bone_block[axis=y]");
        // 팔뼈 (원 동쪽) · 얼음 봉우리
        for (int k = 0; k <= 22; k++) b.fill(R + 10 + k / 2, 1 + (k > 11 ? 1 : 0), -12 + k, R + 11 + k / 2, 2, -12 + k, "minecraft:bone_block[axis=z]");
        for (int k = 0; k < 6; k++) {
            double a = Math.PI * 2 * k / 6 + 0.4;
            int x = (int) Math.round(Math.cos(a) * (F - 10));
            int z = (int) Math.round(Math.sin(a) * (F - 10));
            if (Math.abs(x) < 10 && z > 0) continue;
            int hh = 8 + (int) (h(k, 1, 281) * 8);
            for (int y = 0; y <= hh; y++) {
                int rr = y < hh / 3 ? 2 : y < hh * 2 / 3 ? 1 : 0;
                b.fill(x - rr, y, z - rr, x + rr, y, z + rr, "minecraft:packed_ice|minecraft:blue_ice|minecraft:ice");
            }
        }
        // 따뜻한 모닥불 (길 양옆)
        for (int x : new int[] {-12, 12}) {
            b.fill(x - 1, 0, R + 10 - 1, x + 1, 0, R + 10 + 1, "minecraft:cobblestone");
            b.set(x, 1, R + 10, "minecraft:campfire[lit=true,signal_fire=false,facing=south]");
        }
        // 얼음 문 (푸른 얼음 기둥 둘 · 고드름 가로대)
        for (int x : new int[] {-5, 5}) b.fill(x, 0, F - 8, x, 10, F - 8, "minecraft:blue_ice");
        b.fill(-5, 10, F - 8, 5, 10, F - 8, "minecraft:packed_ice");
        for (int x = -4; x <= 4; x += 2) b.fill(x, 8, F - 8, x, 9, F - 8, "minecraft:ice");
    }

    /** 거인의 머리뼈 (지름 11 · 얼음에 반쯤 묻힘 · 눈구멍 · 이빨 · 원 쪽 (+x) 을 봄) */
    static void giantSkull(Blueprint b, int x, int z) {
        for (int dx = -6; dx <= 6; dx++) {
            for (int dy = -2; dy <= 10; dy++) {
                for (int dz = -6; dz <= 6; dz++) {
                    double r = Math.sqrt(dx * dx * 1.0 + (dy - 4) * (dy - 4) * 1.2 + dz * dz);
                    if (r > 6.2 || dy < 0) continue;
                    boolean shell = r > 5.0;
                    if (!shell) continue;
                    b.set(x + dx, dy, z + dz, dy < 2 ? "minecraft:packed_ice" : "minecraft:bone_block[axis=y]");
                }
            }
        }
        for (int dz : new int[] {-3, 3}) {
            b.fill(x + 5, 5, z + dz - 1, x + 6, 7, z + dz + 1, "minecraft:air");
            b.set(x + 4, 6, z + dz, "minecraft:soul_lantern[hanging=false]");
        }
        b.fill(x + 5, 1, z - 3, x + 7, 2, z + 3, "minecraft:bone_block[axis=x]");
        for (int dz = -3; dz <= 3; dz += 2) b.set(x + 7, 3, z + dz, "minecraft:pointed_dripstone[thickness=tip,vertical_direction=up,waterlogged=false]");
        b.fill(x - 7, 0, z - 7, x + 8, 1, z + 7, "minecraft:snow_block|minecraft:packed_ice|minecraft:snow_block");
    }

    // ================================================================== 공허 기사 (균열 곶)

    /**
     * 무너진 공허 요새 (균열 곶 0, −3360 · 어귀 남쪽): 무너진 성 (가운데 큰 탑 · 양옆 탑 · 이어진 성벽 — 꼭대기가 깨지고 우는 흑요석 줄기) · 보랏빛 깃발 · 길
     * 어귀에 대검을 땅에 꽂은 거대 기사 상 · 흑요석 가시 · 자수정.
     */
    static void voidKnight(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        String wall = "minecraft:deepslate_bricks|minecraft:polished_blackstone_bricks|minecraft:cracked_deepslate_bricks|minecraft:deepslate_bricks";
        int zk = -(R + 16);
        // 가운데 큰 탑 (9 × 9 · 30) · 양옆 탑 (7 × 7 · 22) · 성벽
        ruinTower(b, 0, zk, 4, 30, wall, 0);
        ruinTower(b, -18, zk + 4, 3, 22, wall, 1);
        ruinTower(b, 18, zk + 4, 3, 22, wall, 2);
        for (int sd : new int[] {-1, 1}) {
            for (int x = 5; x <= 14; x++) {
                int hh = 12 - (int) (h(sd * x, 1, 291) * 5);
                b.fill(sd * x, 0, zk + 3, sd * x, hh, zk + 5, wall);
                if (x % 2 == 0) b.set(sd * x, hh + 1, zk + 5, "minecraft:polished_blackstone_wall");
                if (h(sd * x, 2, 292) < 0.3) b.set(sd * x, hh / 2, zk + 5, "minecraft:crying_obsidian");
            }
        }
        b.air(-2, 1, zk + 4, 2, 7, zk + 6);
        avenue(b, R + 2, F - 9, 2, "minecraft:polished_deepslate|minecraft:deepslate_tiles|minecraft:cracked_deepslate_tiles", "minecraft:obsidian");
        for (int z = R + 5; z <= F - 12; z += 6) {
            for (int x : new int[] {-4, 4}) {
                b.fill(x, 1, z, x, 3, z, "minecraft:obsidian|minecraft:crying_obsidian");
                b.set(x, 4, z, "minecraft:amethyst_cluster[facing=up,waterlogged=false]");
            }
        }
        knightStatue(b, 0, F - 14);
        for (int k = 0; k < 8; k++) {
            double a = Math.PI * 2 * k / 8 + 0.2;
            int x = (int) Math.round(Math.cos(a) * (F - 10));
            int z = (int) Math.round(Math.sin(a) * (F - 10));
            if (Math.abs(x) < 12 && z > 0 || z < -(R + 6) && Math.abs(x) < 26) continue;
            Blueprint c = b;
            int hh = 7 + (int) (h(k, 1, 293) * 9);
            for (int y = 0; y <= hh; y++) {
                int rr = y < hh / 2 ? 1 : 0;
                c.fill(x - rr, y, z - rr, x + rr, y, z + rr, "minecraft:obsidian|minecraft:crying_obsidian|minecraft:obsidian");
            }
            c.set(x + 2, 1, z, "minecraft:amethyst_cluster[facing=up,waterlogged=false]");
        }
    }

    /** 무너진 탑 (가운데 (x, z) · 반폭 r · 높이 hgt — 꼭대기 깨짐 · 창 · 보랏빛 깃발) */
    static void ruinTower(Blueprint b, int x, int z, int r, int hgt, String wall, int seed) {
        b.fill(x - r, 0, z - r, x + r, hgt, z + r, wall);
        b.air(x - r + 1, 1, z - r + 1, x + r - 1, hgt, z + r - 1);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
                int broke = (int) (h(x + dx, z + dz, 294 + seed) * 7);
                b.air(x + dx, hgt - broke, z + dz, x + dx, hgt, z + dz);
            }
        }
        for (int y = 6; y < hgt - 6; y += 6) {
            b.fill(x, y, z + r, x, y + 2, z + r, "minecraft:purple_stained_glass");
            b.fill(x - r, y, z, x - r, y + 2, z, "minecraft:purple_stained_glass");
            b.fill(x + r, y, z, x + r, y + 2, z, "minecraft:purple_stained_glass");
        }
        b.set(x - 1, hgt - 9, z + r + 1, "minecraft:purple_wall_banner[facing=south]");
        b.set(x + 1, hgt - 9, z + r + 1, "minecraft:purple_wall_banner[facing=south]");
        b.fill(x - r + 1, 0, z - r + 1, x + r - 1, 0, z + r - 1, "minecraft:polished_deepslate");
        b.set(x, 1, z, "minecraft:crying_obsidian");
        b.set(x, 2, z, "minecraft:amethyst_cluster[facing=up,waterlogged=false]");
    }

    /** 거대 기사 상 (설계 (x, z) · 높이 약 18 · 대검을 땅에 꽂고 두 손을 칼자루에 · 투구 눈빛 · 망토) — 원 쪽 (−z) 을 봄 */
    static void knightStatue(Blueprint b, int x, int z) {
        String armor = "minecraft:polished_blackstone|minecraft:polished_deepslate";
        b.fill(x - 3, 0, z - 2, x + 3, 2, z + 3, "minecraft:polished_blackstone_bricks");
        b.fill(x - 2, 3, z, x - 1, 8, z + 1, armor);
        b.fill(x + 1, 3, z, x + 2, 8, z + 1, armor);
        b.fill(x - 2, 9, z - 1, x + 2, 14, z + 1, armor);
        b.fill(x - 3, 13, z - 1, x + 3, 14, z + 1, "minecraft:polished_blackstone_bricks");
        b.fill(x - 3, 9, z, x - 3, 12, z, armor);
        b.fill(x + 3, 9, z, x + 3, 12, z, armor);
        b.fill(x - 2, 4, z + 2, x + 2, 13, z + 2, "minecraft:purple_wool|minecraft:black_wool");
        b.fill(x - 1, 15, z - 1, x + 1, 17, z + 1, "minecraft:polished_blackstone");
        b.set(x, 16, z - 1, "minecraft:crying_obsidian");
        b.set(x, 18, z, "minecraft:polished_blackstone_wall");
        // 대검 (앞 · 땅에 꽂힘)
        b.fill(x, 3, z - 2, x, 11, z - 2, "minecraft:iron_block|minecraft:amethyst_block|minecraft:iron_block");
        b.fill(x - 2, 11, z - 2, x + 2, 11, z - 2, "minecraft:gold_block");
        b.fill(x, 12, z - 2, x, 13, z - 2, "minecraft:polished_blackstone_wall");
        b.set(x, 14, z - 2, "minecraft:amethyst_block");
        b.set(x - 1, 10, z - 1, armor);
        b.set(x + 1, 10, z - 1, armor);
    }

    // ================================================================== 수르트 (무스펠 섬)

    /**
     * 수르트의 불꽃 대장간 (무스펠 섬 0, 6680 · 어귀 북쪽): 검은 돌 대장간 신전 (네더 벽돌 · 마그마 띠 · 굴뚝 셋 연기 · 앞 용암 도랑) · 원 옆 땅에 꽂힌 거대한 불꽃
     * 검 (높이 약 30 · 칼날 = 버섯불 · 주황 유리 · 칼자루 금 · 둘레 불길) · 용암 웅덩이 · 현무암 기둥 · 화로 길.
     */
    static void surtr(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        Pal p = new Pal("minecraft:nether_bricks|minecraft:polished_blackstone_bricks|minecraft:nether_bricks", "minecraft:polished_blackstone|minecraft:magma_block",
                "minecraft:nether_brick_stairs", "minecraft:blackstone", "minecraft:polished_blackstone_bricks|minecraft:magma_block", "minecraft:orange_stained_glass",
                "minecraft:lantern[hanging=false]", "minecraft:lantern[hanging=true]", "minecraft:red_wall_banner[facing=south]", "minecraft:nether_brick_fence");
        gableHall(b, -(R + 8), 14, 28, 12, p);
        // 굴뚝 셋 (연기)
        for (int x : new int[] {-10, 0, 10}) {
            int zc = -(R + 8) - 20;
            b.fill(x - 1, 14, zc - 1, x + 1, 34, zc + 1, "minecraft:blackstone|minecraft:polished_blackstone_bricks");
            b.set(x, 35, zc, "minecraft:campfire[lit=true,signal_fire=true,facing=north]");
        }
        // 앞 용암 도랑 (전당 앞 가로)
        for (int x = -14; x <= 14; x++) {
            if (Math.abs(x) <= 3) continue;
            b.set(x, 0, -(R + 3), "minecraft:lava");
            b.set(x, -1, -(R + 3), "minecraft:blackstone");
        }
        avenue(b, R + 2, F - 9, 3, "minecraft:polished_blackstone_bricks|minecraft:blackstone|minecraft:cracked_polished_blackstone_bricks", "minecraft:magma_block");
        for (int z = R + 5; z <= F - 12; z += 7) {
            for (int x : new int[] {-5, 5}) {
                b.fill(x, 1, z, x, 2, z, "minecraft:polished_blackstone_bricks");
                b.set(x, 3, z, "minecraft:campfire[lit=true,signal_fire=false,facing=south]");
            }
        }
        flameSword(b, -(R + 14), 4);
        // 용암 웅덩이 · 현무암 기둥 (둘레)
        for (int k = 0; k < 10; k++) {
            double a = Math.PI * 2 * k / 10 + 0.15;
            int r = F - 14;
            int x = (int) Math.round(Math.cos(a) * r);
            int z = (int) Math.round(Math.sin(a) * r);
            if (Math.abs(x) < 12 && z > 0 || z < -(R + 4) && Math.abs(x) < 22) continue;
            if (k % 2 == 0) {
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        double q = Math.hypot(dx, dz);
                        if (q < 2.2) b.set(x + dx, 0, z + dz, "minecraft:lava");
                        else if (q < 3.4) b.set(x + dx, 0, z + dz, "minecraft:magma_block|minecraft:blackstone");
                    }
                }
            } else {
                int hh = 6 + (int) (h(k, 1, 301) * 10);
                for (int y = 0; y <= hh; y++) b.fill(x, y, z, x + (y < hh / 2 ? 1 : 0), y, z + (y < hh / 2 ? 1 : 0), "minecraft:basalt[axis=y]|minecraft:polished_basalt[axis=y]");
            }
        }
        // 문: 마그마 기둥 둘 · 불
        for (int x : new int[] {-6, 6}) {
            b.fill(x, 0, F - 8, x, 9, F - 8, "minecraft:polished_blackstone_bricks|minecraft:magma_block");
            b.set(x, 10, F - 8, "minecraft:netherrack");
            b.set(x, 11, F - 8, "minecraft:fire");
        }
        b.fill(-6, 9, F - 8, 6, 9, F - 8, "minecraft:blackstone");
    }

    /** 거대한 불꽃 검 (설계 (x, z) · 땅에 비스듬히 꽂힘 · 칼날 버섯불과 주황 유리 · 금 코등이 · 칼자루 · 둘레 불길 · 녹은 땅) */
    static void flameSword(Blueprint b, int x, int z) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double q = Math.hypot(dx, dz);
                if (q > 5.2) continue;
                b.set(x + dx, 0, z + dz, q < 2 ? "minecraft:magma_block" : "minecraft:magma_block|minecraft:blackstone|minecraft:netherrack");
                if (q > 2.5 && h(x + dx, z + dz, 302) < 0.25) {
                    b.set(x + dx, 0, z + dz, "minecraft:netherrack");
                    b.set(x + dx, 1, z + dz, "minecraft:fire");
                }
            }
        }
        for (int y = 1; y <= 22; y++) {
            int lean = y / 7;
            for (int dz = -1; dz <= 1; dz++) {
                String m = dz == 0 ? "minecraft:shroomlight" : "minecraft:orange_stained_glass|minecraft:yellow_stained_glass";
                if (y > 19 && dz != 0) continue;
                b.set(x + lean, y, z + dz, m);
            }
        }
        int gy = 23;
        int lx = x + 3;
        b.fill(lx, gy, z - 4, lx, gy, z + 4, "minecraft:gold_block");
        b.fill(lx, gy + 1, z, lx, gy + 5, z, "minecraft:polished_blackstone_bricks");
        b.set(lx, gy + 6, z, "minecraft:gold_block");
        b.set(lx, gy + 7, z, "minecraft:shroomlight");
    }
}
