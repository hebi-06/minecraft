package mmorpg.core.field;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 2026-12-22 사냥터 울타리 (사용자 "사냥터도 길에 그냥 널브러져 있는게 아니고 잘 정돈된 곳에서 싸우는 느낌으로" · "사냥터같은 곳도 없고"): field.json zone
 * 자리마다 반지름 A 의 둥근 사냥터 — 울타리 (섬마다 나무 · 사암 · 가문비 · 심층암 …, 4칸마다 기둥 · 둘에 하나 등) · 길이 들어오는 곳마다 입구 (높은 기둥 둘 · 등 ·
 * 깃발) · 안쪽 둘레 흙길 · 입구에서 가운데로 가는 길 · 울타리 곁 소품 (건초 · 항아리 · 통 · 화로 …). 칸마다 제 땅 높이에 놓음 — 2026-12-24 field.json 에 r 이
 * 있는 사냥터는 땅을 평평하게 고름 (FieldTerrain 자리 — 사용자 "평지 사냥터로").
 * 빈터 (나무가 나지 않음) 는 FieldTerrain 이 zone 자리 둘레 A + ZONE_CLEAR (2026-12-25 3 → 12 → 부락 35칸과 10) 칸을 볼거리 빈터처럼 다룸 · 섬 꾸밈 (FieldIsles — 숲 나무 · 바위) 도
 * 같은 칸을 비킴.
 */
final class FieldHunt {
    private FieldHunt() {}

    /** 사냥터 반지름 (울타리 · 담 줄 — 2026-12-25 부락으로 17 → 35 (사용자 "35칸으로"), FieldLairs · field.json r 39) */
    static final int A = 35;

    /** 차림: 기둥 · 울타리 · 바닥 (| 섞음) · 등 · 깃발 · 소품 종류 */
    record Style(String post, String fence, String floor, String lamp, String banner, String prop) {}

    static Style style(String terrain) {
        return switch (terrain) {
            case "desert" -> new Style("minecraft:cut_sandstone", "minecraft:sandstone_wall", "minecraft:smooth_sandstone|minecraft:sand|minecraft:sandstone",
                    "minecraft:lantern", "minecraft:orange_wall_banner", "desert");
            case "sea", "islet" -> new Style("minecraft:stripped_spruce_log[axis=y]", "minecraft:spruce_fence", "minecraft:gravel|minecraft:coarse_dirt|minecraft:gravel",
                    "minecraft:lantern", "minecraft:blue_wall_banner", "sea");
            case "north", "snowcrown" -> new Style("minecraft:spruce_log[axis=y]", "minecraft:spruce_fence", "minecraft:gravel|minecraft:packed_mud|minecraft:gravel",
                    "minecraft:lantern", "minecraft:light_blue_wall_banner", "north");
            case "void", "cape" -> new Style("minecraft:deepslate_bricks", "minecraft:deepslate_brick_wall", "minecraft:tuff|minecraft:cobbled_deepslate|minecraft:tuff",
                    "minecraft:soul_lantern", "minecraft:purple_wall_banner", "void");
            case "shieldwall", "muspel" -> new Style("minecraft:polished_blackstone_bricks", "minecraft:polished_blackstone_brick_wall",
                    "minecraft:blackstone|minecraft:basalt[axis=y]|minecraft:blackstone", "minecraft:lantern", "minecraft:red_wall_banner", "fire");
            case "thunder" -> new Style("minecraft:stripped_dark_oak_log[axis=y]", "minecraft:bamboo_fence", "minecraft:coarse_dirt|minecraft:dirt_path|minecraft:gravel",
                    "minecraft:lantern", "minecraft:yellow_wall_banner", "thunder");
            case "sage" -> new Style("minecraft:polished_tuff", "minecraft:tuff_wall", "minecraft:tuff|minecraft:gravel|minecraft:andesite", "minecraft:lantern",
                    "minecraft:white_wall_banner", "sage");
            default -> new Style("minecraft:oak_log[axis=y]", "minecraft:oak_fence", "minecraft:dirt_path|minecraft:coarse_dirt|minecraft:dirt_path",
                    "minecraft:lantern", "minecraft:yellow_wall_banner", "farm");
        };
    }

    public static void build(FieldTerrain t, List<FieldBuild.Piece> out, List<Blueprint.Mark> marks) {
        FieldTerrain.Column c = new FieldTerrain.Column();
        for (FieldPlan.Site s : t.plan().sites("zone")) {
            FieldPlan.Island is = t.plan().island(s.island());
            if (is == null) continue;
            Style st = style(is.terrain());
            int cx = (int) Math.round(s.x());
            int cz = (int) Math.round(s.z());
            double toIsland = Math.atan2(is.z() - cz, is.x() - cx);
            double[] gates = FieldBurg.gates(t, cx, cz, A, toIsland);
            // 2026-12-25 몬스터마다 그 무리의 터 (부락 · 보금자리 — FieldLairs)
            if (FieldLairs.lair(s.mob() == null ? "" : s.mob(), is.terrain()) != null) {
                List<Blueprint> lbps = new ArrayList<>();
                FieldLairs.build(t, s, is, cx, cz, gates, toIsland, out, lbps);
                for (Blueprint b : lbps) {
                    out.add(b.piece("hunt_" + s.id()));
                    marks.addAll(b.marks());
                }
                continue;
            }
            // 입구 기둥 (성문 각 ± 3칸) — 칸 자리 · 깃발
            Set<Long> tall = new HashSet<>();
            List<Blueprint> bps = new ArrayList<>();
            for (double ga : gates) {
                for (int side = -1; side <= 1; side += 2) {
                    double a = ga + side * 3.2 / A;
                    int px = cx + (int) Math.floor(Math.cos(a) * A + 0.5);
                    int pz = cz + (int) Math.floor(Math.sin(a) * A + 0.5);
                    tall.add(key(px, pz));
                    String face = FieldBurg.cardinal(Math.cos(ga), Math.sin(ga));
                    int ox = face.equals("east") ? 1 : face.equals("west") ? -1 : 0;
                    int oz = face.equals("south") ? 1 : face.equals("north") ? -1 : 0;
                    t.sample(px, pz, c);
                    if (!c.land() || c.hasWater()) continue;
                    Blueprint b = new Blueprint(px, c.ground, pz, "south");
                    b.set(ox, 4, oz, st.banner() + "[facing=" + face + "]");
                    bps.add(b);
                }
            }
            out.add(new Ring(st, cx, cz, gates, tall));
            // 소품: 울타리 안쪽 (A − 4) 여섯 자리 중 입구에서 먼 곳
            for (int i = 0; i < 6; i++) {
                double a = toIsland + Math.PI * 2 * (i + 0.5) / 6 + FieldBurg.h(cx, cz + i, 9601) * 0.4;
                boolean nearGate = false;
                for (double ga : gates) nearGate |= Math.abs(FieldBurg.angDiff(a, ga)) * A < 7;
                if (nearGate) continue;
                int px = cx + (int) Math.floor(Math.cos(a) * (A - 4));
                int pz = cz + (int) Math.floor(Math.sin(a) * (A - 4));
                t.sample(px, pz, c);
                if (!c.land() || c.hasWater()) continue;
                Blueprint b = new Blueprint(px, c.ground, pz, "south");
                prop(b, st.prop(), (int) (FieldBurg.h(px, pz, 9602) * 1000));
                bps.add(b);
            }
            for (Blueprint b : bps) {
                out.add(b.piece("hunt_" + s.id()));
                marks.addAll(b.marks());
            }
        }
    }

    static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    /** 울타리 · 기둥 · 등 · 바닥 (칸마다 제 땅 높이) */
    static final class Ring implements FieldBuild.Piece {
        final Style st;
        final int cx;
        final int cz;
        final double[] gates;
        final Set<Long> tall;

        Ring(Style st, int cx, int cz, double[] gates, Set<Long> tall) {
            this.st = st;
            this.cx = cx;
            this.cz = cz;
            this.gates = gates;
            this.tall = tall;
        }

        @Override
        public int minX() {
            return cx - A - 2;
        }

        @Override
        public int maxX() {
            return cx + A + 2;
        }

        @Override
        public int minZ() {
            return cz - A - 2;
        }

        @Override
        public int maxZ() {
            return cz + A + 2;
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            if (!ground.land() || ground.hasWater()) return;
            double dx = x + 0.5 - cx;
            double dz = z + 0.5 - cz;
            double d = Math.hypot(dx, dz);
            if (d > A + 1.5) return;
            int gy = ground.ground;
            double ang = Math.atan2(dz, dx);
            double arc = FieldBurg.gateArc(gates, ang, d);
            // 입구 기둥 (높이 4 · 위 등)
            if (tall.contains(key(x, z))) {
                for (int y = gy + 1; y <= gy + 4; y++) out.set(y, st.post());
                out.set(gy + 5, st.lamp() + "[hanging=false]");
                return;
            }
            // 바닥: 안쪽 둘레 길 · 입구에서 가운데로
            boolean track = d >= A - 3.6 && d < A - 1.4;
            boolean lane = d < A + 1.5 && arc <= 1.6;
            if (track || lane) out.set(gy, FieldBurg.pick(st.floor(), x, gy, z));
            if (d < A - 0.5 || d >= A + 0.5) return;
            if (arc <= 2.6) return;
            // 울타리 · 4칸마다 기둥 (둘에 하나 등)
            int k = (int) Math.floor((ang + Math.PI) * A / 4.0);
            double frac = (ang + Math.PI) * A / 4.0 - k;
            if (frac < 0.25) {
                out.set(gy + 1, st.post());
                out.set(gy + 2, st.post());
                if (Math.floorMod(k, 2) == 0) out.set(gy + 3, st.lamp() + "[hanging=false]");
            } else {
                out.set(gy + 1, st.fence());
            }
        }
    }

    /** 울타리 곁 소품 (섬마다) */
    static void prop(Blueprint b, String kind, int seed) {
        int v = Math.floorMod(seed, 3);
        switch (kind) {
            case "desert" -> {
                if (v == 0) {
                    b.set(0, 1, 0, "minecraft:decorated_pot");
                    b.set(1, 1, 0, "minecraft:decorated_pot");
                } else if (v == 1) {
                    b.set(0, 1, 0, "minecraft:bone_block[axis=x]");
                    b.set(1, 1, 1, "minecraft:bone_block[axis=z]");
                } else {
                    b.set(0, 1, 0, "minecraft:cut_sandstone");
                    b.set(0, 2, 0, "minecraft:chiseled_sandstone");
                    b.set(0, 3, 0, "minecraft:torch");
                }
            }
            case "sea" -> {
                b.set(0, 1, 0, "minecraft:barrel[facing=up]");
                if (v != 2) b.set(1, 1, 0, "minecraft:barrel[facing=up]");
                if (v == 0) b.set(0, 2, 0, "minecraft:lantern[hanging=false]");
            }
            case "north" -> {
                b.set(0, 0, 0, "minecraft:cobblestone");
                b.set(0, 1, 0, "minecraft:campfire[lit=true,signal_fire=false]");
                if (v != 0) {
                    b.set(2, 1, 0, "minecraft:spruce_log[axis=z]");
                    b.set(-2, 1, 0, "minecraft:spruce_log[axis=z]");
                }
            }
            case "void" -> {
                b.set(0, 1, 0, "minecraft:crying_obsidian");
                b.set(0, 2, 0, "minecraft:amethyst_cluster[facing=up]");
                if (v == 1) b.set(1, 1, 0, "minecraft:obsidian");
            }
            case "fire" -> {
                b.set(0, 1, 0, "minecraft:polished_blackstone_bricks");
                b.set(0, 2, 0, "minecraft:magma_block");
                b.set(0, 3, 0, "minecraft:campfire[lit=true,signal_fire=false]");
            }
            case "thunder" -> FieldNations.stoneLantern(b);
            case "sage" -> {
                b.set(0, 1, 0, "minecraft:cobblestone");
                b.set(0, 2, 0, "minecraft:andesite");
                if (v != 0) b.set(0, 3, 0, "minecraft:stone_button[face=floor,facing=north,powered=false]");
            }
            default -> {
                if (v == 0) {
                    b.set(0, 1, 0, "minecraft:hay_block[axis=y]");
                    b.set(1, 1, 0, "minecraft:hay_block[axis=x]");
                    b.set(0, 2, 0, "minecraft:hay_block[axis=y]");
                } else if (v == 1) {
                    FieldCamps.scarecrow(b);
                } else {
                    b.set(0, 1, 0, "minecraft:barrel[facing=up]");
                    b.set(0, 2, 0, "minecraft:lantern[hanging=false]");
                }
            }
        }
    }
}
