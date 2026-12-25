package mmorpg.core.field;

import java.util.ArrayList;
import java.util.List;

/**
 * 2026-12-25 사냥터 = 그곳에 사는 무리의 터 (사용자 "사냥터도 더 크게 오크 부락 같은걸로 만들어서 사냥터라는걸 알게 해 그 지역에 사는 주민처럼 마을느낌 아니면 다른
 * 객체들은 거기에 터를 꾸렸다는걸 보여주는 건축을 해 필요하면 다른 사람들 건축 참고해서 만들어").
 * <p>
 * 한 사냥터 (반지름 {@link FieldHunt#A}): 가운데 마당 (반지름 {@link #YARD} — 몬스터가 나오고 싸우는 곳, 비워 둠 · 가운데 상징 하나) · 그 둘레 집 고리
 * (반지름 {@link #HOME_R} — 움막 · 천막 · 굴 · 둥지 · 수정 …, 문은 마당을 봄) · 사이사이 소품 · 바깥 담 (목책 · 돌담 · 바위 · 뼈 · 대나무 · 수정 …) · 길이
 * 들어오는 곳마다 문 (문루 · 뼈 아치 · 선돌 …).
 * <p>
 * 참고한 남의 건축 (짜임만): 오크 야영지 (목책 + 바깥 말뚝 · 문 하나 · 둥근 움막 · 우두머리 자리), 고블린 야영지 (네거리 둘레 천막 고리 · 모닥불 · 망루 · 깎은 말뚝
 * 담 · 우두머리의 나무 왕좌), 짐승 굴 · 둥지 (뼈 더미 둔덕 · 굴 입구).
 */
final class FieldLairs {
    private FieldLairs() {}

    /** 광장 반지름 (가운데 — 비워 둠. 몬스터는 광장 · 길 · 집 사이 (가운데 24칸 안 하늘이 보이는 땅) 에서 나와 26칸 안을 돌아다님 — HuntZones) */
    static final int YARD = 16;
    /** 안쪽 집 고리 반지름 (큰 움막 — 가운데에서 4.6칸 안 → 17.4 ~ 26.6) */
    static final double HOME_R = 22;
    /** 바깥 집 고리 반지름 (담 곁 천막 · 작은 움막 — 26 ~ 34) */
    static final double HOME_R2 = 30;

    // ------------------------------------------------------------------ 재료

    /**
     * @param log 기둥 통나무 (axis 없이 — 붙임)
     * @param plank 판자 · @param stairs 계단 (상태 없이) · @param slab 반 블록 · @param fence 울타리
     * @param stone 밑돌 (| 섞음) · @param wall 돌 담 · @param cloth 천 (양털 색 이름) · @param floor 집 바닥 · @param path 길 (| 섞음) · @param mess 마당 얼룩
     * @param lamp 등 · @param banner 깃발 색 · @param roof 지붕 계단 (상태 없이)
     */
    record Mat(String log, String plank, String stairs, String slab, String fence, String stone, String wall, String cloth, String floor, String path, String mess,
            String lamp, String banner, String roof, String top) {
        /** 껍질 벗긴 통나무 (같은 나무) */
        String stripped() {
            return (log.contains("stripped_") ? log : log.replace("minecraft:", "minecraft:stripped_")) + "[axis=y]";
        }

        String logY() {
            return log + "[axis=y]";
        }

        String logX() {
            return log + "[axis=x]";
        }

        String logZ() {
            return log + "[axis=z]";
        }
    }

    static final Mat NORTH = new Mat("minecraft:spruce_log", "minecraft:spruce_planks", "minecraft:spruce_stairs", "minecraft:spruce_slab", "minecraft:spruce_fence",
            "minecraft:cobblestone|minecraft:mossy_cobblestone|minecraft:stone|minecraft:cobblestone", "minecraft:cobblestone_wall", "brown",
            "minecraft:spruce_planks|minecraft:packed_mud", "minecraft:gravel|minecraft:coarse_dirt|minecraft:packed_mud|minecraft:gravel",
            "minecraft:coarse_dirt|minecraft:gravel|minecraft:packed_mud|minecraft:podzol", "minecraft:lantern", "light_blue", "minecraft:spruce_stairs",
            "minecraft:snow_block");
    /** 서리 섬 망자 (드라우그): 영혼 등 · 회색 깃발 */
    static final Mat NORTH_DEAD = new Mat("minecraft:spruce_log", "minecraft:spruce_planks", "minecraft:spruce_stairs", "minecraft:spruce_slab", "minecraft:spruce_fence",
            "minecraft:mossy_cobblestone|minecraft:cobblestone|minecraft:mossy_stone_bricks|minecraft:cracked_stone_bricks", "minecraft:mossy_cobblestone_wall", "gray",
            "minecraft:spruce_planks|minecraft:coarse_dirt", "minecraft:gravel|minecraft:coarse_dirt|minecraft:podzol|minecraft:gravel",
            "minecraft:podzol|minecraft:coarse_dirt|minecraft:gravel|minecraft:mossy_cobblestone", "minecraft:soul_lantern", "gray", "minecraft:spruce_stairs",
            "minecraft:snow_block");
    static final Mat FARM = new Mat("minecraft:oak_log", "minecraft:oak_planks", "minecraft:oak_stairs", "minecraft:oak_slab", "minecraft:oak_fence",
            "minecraft:cobblestone|minecraft:mossy_cobblestone|minecraft:cobblestone", "minecraft:cobblestone_wall", "yellow",
            "minecraft:oak_planks|minecraft:packed_mud", "minecraft:dirt_path|minecraft:coarse_dirt|minecraft:dirt_path",
            "minecraft:coarse_dirt|minecraft:rooted_dirt|minecraft:dirt|minecraft:coarse_dirt", "minecraft:lantern", "yellow", "minecraft:dark_oak_stairs",
            "minecraft:moss_block");
    static final Mat DESERT = new Mat("minecraft:stripped_acacia_log", "minecraft:smooth_sandstone", "minecraft:sandstone_stairs", "minecraft:sandstone_slab",
            "minecraft:acacia_fence", "minecraft:terracotta|minecraft:orange_terracotta|minecraft:sandstone|minecraft:brown_terracotta|minecraft:smooth_sandstone",
            "minecraft:sandstone_wall", "orange",
            "minecraft:smooth_sandstone|minecraft:sand", "minecraft:smooth_sandstone|minecraft:sand|minecraft:gravel|minecraft:sand",
            "minecraft:sand|minecraft:coarse_dirt|minecraft:gravel|minecraft:sand", "minecraft:lantern", "orange", "minecraft:sandstone_stairs", "minecraft:sand");
    static final Mat SEA = new Mat("minecraft:stripped_spruce_log", "minecraft:spruce_planks", "minecraft:spruce_stairs", "minecraft:spruce_slab", "minecraft:spruce_fence",
            "minecraft:cobblestone|minecraft:mossy_cobblestone|minecraft:prismarine|minecraft:cobblestone", "minecraft:cobblestone_wall", "blue",
            "minecraft:spruce_planks|minecraft:gravel", "minecraft:gravel|minecraft:sand|minecraft:coarse_dirt|minecraft:gravel",
            "minecraft:sand|minecraft:gravel|minecraft:coarse_dirt|minecraft:clay", "minecraft:lantern", "blue", "minecraft:spruce_stairs", "minecraft:moss_block");
    static final Mat VOID = new Mat("minecraft:crimson_stem", "minecraft:deepslate_bricks", "minecraft:deepslate_brick_stairs", "minecraft:deepslate_brick_slab",
            "minecraft:crimson_fence", "minecraft:obsidian|minecraft:crying_obsidian|minecraft:obsidian|minecraft:cobbled_deepslate", "minecraft:deepslate_brick_wall", "purple",
            "minecraft:deepslate_tiles|minecraft:tuff", "minecraft:tuff|minecraft:cobbled_deepslate|minecraft:deepslate_tiles|minecraft:tuff",
            "minecraft:cracked_deepslate_tiles|minecraft:tuff|minecraft:crying_obsidian|minecraft:cobbled_deepslate", "minecraft:soul_lantern", "purple",
            "minecraft:deepslate_brick_stairs", "minecraft:crying_obsidian");
    static final Mat THUNDER = new Mat("minecraft:dark_oak_log", "minecraft:dark_oak_planks", "minecraft:dark_oak_stairs", "minecraft:dark_oak_slab",
            "minecraft:bamboo_fence", "minecraft:andesite|minecraft:cobblestone|minecraft:stone|minecraft:andesite", "minecraft:andesite_wall", "yellow",
            "minecraft:dark_oak_planks|minecraft:packed_mud", "minecraft:coarse_dirt|minecraft:dirt_path|minecraft:gravel|minecraft:coarse_dirt",
            "minecraft:coarse_dirt|minecraft:gravel|minecraft:dirt|minecraft:coarse_dirt", "minecraft:lantern", "yellow", "minecraft:bamboo_mosaic_stairs",
            "minecraft:moss_block");
    static final Mat BAMBOO = new Mat("minecraft:bamboo_block", "minecraft:bamboo_planks", "minecraft:bamboo_stairs", "minecraft:bamboo_slab", "minecraft:bamboo_fence",
            "minecraft:andesite|minecraft:cobblestone|minecraft:mossy_cobblestone", "minecraft:andesite_wall", "yellow", "minecraft:bamboo_planks|minecraft:packed_mud",
            "minecraft:coarse_dirt|minecraft:dirt_path|minecraft:gravel|minecraft:coarse_dirt", "minecraft:coarse_dirt|minecraft:moss_block|minecraft:dirt|minecraft:coarse_dirt",
            "minecraft:lantern", "lime", "minecraft:bamboo_mosaic_stairs", "minecraft:moss_block");
    static final Mat SAGE = new Mat("minecraft:pale_oak_log", "minecraft:polished_tuff", "minecraft:tuff_brick_stairs", "minecraft:tuff_brick_slab",
            "minecraft:pale_oak_fence", "minecraft:polished_tuff|minecraft:tuff_bricks|minecraft:tuff|minecraft:calcite", "minecraft:tuff_brick_wall", "white",
            "minecraft:polished_tuff|minecraft:calcite", "minecraft:tuff|minecraft:gravel|minecraft:andesite|minecraft:tuff",
            "minecraft:calcite|minecraft:tuff|minecraft:gravel|minecraft:andesite", "minecraft:lantern", "white", "minecraft:tuff_brick_stairs", "minecraft:moss_block");

    // ------------------------------------------------------------------ 한 사냥터

    /** 한 사냥터를 지을 때의 자리 · 이미 쓴 곳 */
    static final class Camp {
        final FieldTerrain t;
        final String id;
        final int cx;
        final int cz;
        final int gy;
        final double[] gates;
        final Mat m;
        final List<Blueprint> bps = new ArrayList<>();
        /** 쓴 자리 (x, z, 반지름) */
        final List<double[]> taken = new ArrayList<>();
        int salt;

        Camp(FieldTerrain t, String id, int cx, int cz, int gy, double[] gates, Mat m) {
            this.t = t;
            this.id = id;
            this.cx = cx;
            this.cz = cz;
            this.gy = gy;
            this.gates = gates;
            this.m = m;
        }

        /** 0 ~ 1 (이 사냥터 · 번호마다 같음) */
        double rnd(int i) {
            return FieldBurg.h(cx * 31L + i, cz * 17L - i, 9700 + i);
        }

        int seed(int i) {
            return (int) (rnd(i) * 1_000_000);
        }

        /** 문에서 가운데로 가는 길 위인지 (길 가운데에서 w 칸 안) */
        boolean lane(double x, double z, double w) {
            double d = Math.hypot(x - cx - 0.5, z - cz - 0.5);
            return FieldBurg.gateArc(gates, Math.atan2(z - cz - 0.5, x - cx - 0.5), d) <= w;
        }

        /** 반지름 r 의 것을 (x, z) 에 둘 수 있는지: 길 · 마당 · 담 · 쓴 곳을 비킴 */
        boolean free(double x, double z, double r) {
            double d = Math.hypot(x - cx - 0.5, z - cz - 0.5);
            if (d - r < YARD + 0.6 || d + r > FieldHunt.A - 0.7) return false;
            // 길: 가운데 선에서 r + 2.5 칸 안이면 안 됨
            if (lane(x, z, r + 2.5)) return false;
            for (double[] o : taken) if (Math.hypot(o[0] - x, o[1] - z) < o[2] + r + 0.6) return false;
            return true;
        }

        void take(double x, double z, double r) {
            taken.add(new double[] {x, z, r});
        }

        /** (x, z) 에서 가운데를 보는 쪽 */
        String faceIn(double x, double z) {
            return FieldBurg.cardinal(cx + 0.5 - x, cz + 0.5 - z);
        }

        Blueprint at(double x, double z, String facing) {
            Blueprint b = new Blueprint((int) Math.floor(x), gy, (int) Math.floor(z), facing);
            bps.add(b);
            return b;
        }

        /** 가운데에서 각 a · 반지름 r 인 자리 */
        double[] polar(double a, double r) {
            return new double[] {cx + 0.5 + Math.cos(a) * r, cz + 0.5 + Math.sin(a) * r};
        }

        /** 집 고리 자리: n 개를 고르게 (문 곁은 뺌) · 첫 자리 각 a0 */
        List<double[]> homeSlots(int n, double a0, double fp) {
            List<double[]> out = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                double a = a0 + Math.PI * 2 * i / n;
                double[] p = polar(a, HOME_R);
                if (!free(p[0], p[1], fp)) {
                    // 조금 비껴 봄 (± 0.12 라디안)
                    boolean ok = false;
                    for (double da : new double[] {0.12, -0.12, 0.24, -0.24}) {
                        double[] q = polar(a + da, HOME_R);
                        if (free(q[0], q[1], fp)) {
                            p = q;
                            a += da;
                            ok = true;
                            break;
                        }
                    }
                    if (!ok) continue;
                }
                out.add(new double[] {p[0], p[1], a});
            }
            return out;
        }
    }

    /** 사냥터 하나 (FieldHunt.build 가 부름): 몬스터에 맞는 터 — 담 · 바닥 조각을 out 에, 집 · 소품 설계를 bps 에 */
    static void build(FieldTerrain t, FieldPlan.Site s, FieldPlan.Island is, int cx, int cz, double[] gates, double toIsland, List<FieldBuild.Piece> out,
            List<Blueprint> bps) {
        FieldTerrain.Column c = new FieldTerrain.Column();
        t.sample(cx, cz, c);
        String mob = s.mob() == null ? "" : s.mob();
        Lair L = lair(mob, is.terrain());
        if (L == null) return;
        Camp k = new Camp(t, s.id(), cx, cz, c.ground, gates, L.mat);
        out.add(new Grounds(k, L));
        L.recipe.build(k, toIsland);
        bps.addAll(k.bps);
    }

    /** 담 종류 · 문 종류 · 재료 · 짓는 법 */
    record Lair(String wall, Mat mat, Recipe recipe) {}

    interface Recipe {
        void build(Camp k, double toIsland);
    }

    /** 몬스터 → 터 (없으면 null — 예전 울타리) */
    static Lair lair(String mob, String terrain) {
        return switch (mob) {
            case "troll" -> new Lair("palisade", NORTH, FieldLairs::trollCamp);
            case "draugr" -> lair("stones", NORTH_DEAD, FieldLairs::draugr);
            case "frost_giant" -> lair("rocks", NORTH, FieldLairs::frostGiant);
            case "frost_wolf" -> lair("rocks", NORTH, FieldLairs::frostWolf);
            case "scarecrow" -> lair("hedge", FARM, FieldLairs::scarecrowField);
            case "nisse" -> lair("stones", FARM, FieldLairs::nisseHamlet);
            case "boar" -> lair("hedge", FARM, FieldLairs::boarWallow);
            case "gulon" -> lair("bones", DESERT, FieldLairs::gulonDen);
            case "sand_scorpion" -> lair("rocks", DESERT, FieldLairs::scorpionNest);
            case "worm_larva" -> lair("rocks", DESERT, FieldLairs::larvaHatchery);
            case "skeljaskrimsli" -> lair("driftwood", SEA, FieldLairs::shellColony);
            case "crab" -> lair("rocks", SEA, FieldLairs::crabColony);
            case "nix" -> lair("stones", SEA, FieldLairs::nixPond);
            case "grendel" -> lair("broken", NORTH, FieldLairs::grendelHall);
            case "void_jelly", "void_borer", "void_behemoth", "void_leaper", "void_stalker" -> lair("crystals", VOID, m -> voidRift(m, mob));
            case "kappa" -> lair("palisade", BAMBOO, FieldLairs::kappaVillage);
            case "raiju" -> lair("stones", RAIJU, FieldLairs::raijuShrine);
            case "kamaitachi" -> lair("palisade", BAMBOO, FieldLairs::kamaitachiGrove);
            case "float_ray" -> lair("colonnade", SAGE, FieldLairs::floatIsles);
            case "weight_golem" -> lair("colonnade", SAGE, FieldLairs::golemWorks);
            case "basilisk" -> lair("ruins", SAGE, FieldLairs::basiliskNest);
            default -> null;
        };
    }

    static Lair lair(String wall, Mat m, java.util.function.Function<Mat, Spec> f) {
        Spec sp = f.apply(m);
        return new Lair(wall, m, (k, toIsland) -> settle(k, toIsland, sp));
    }

    static final Mat RAIJU = new Mat("minecraft:dark_oak_log", "minecraft:dark_oak_planks", "minecraft:dark_oak_stairs", "minecraft:dark_oak_slab",
            "minecraft:dark_oak_fence", "minecraft:blackstone|minecraft:basalt[axis=y]|minecraft:cobblestone|minecraft:andesite", "minecraft:blackstone_wall", "yellow",
            "minecraft:dark_oak_planks|minecraft:blackstone", "minecraft:coarse_dirt|minecraft:gravel|minecraft:blackstone|minecraft:coarse_dirt",
            "minecraft:blackstone|minecraft:basalt[axis=y]|minecraft:coarse_dirt|minecraft:gravel", "minecraft:lantern", "yellow", "minecraft:dark_oak_stairs",
            "minecraft:blackstone");

    static Home home(double fp, java.util.function.BiConsumer<Blueprint, Integer> b) {
        return new Home(fp, b);
    }

    static Prop prop(double r, java.util.function.BiConsumer<Blueprint, Integer> b) {
        return new Prop(r, b);
    }

    /** 드라우그 무덤 마을: 마른 돌담 · 선돌 문 (영혼 등) · 가운데 룬 돌 고리 (영혼 불) · 무너진 긴 집 · 무덤 둔덕 · 묘비 · 마른 나무 · 영혼 등 말뚝 */
    static Spec draugr(Mat m) {
        String st = "minecraft:stone|minecraft:andesite|minecraft:mossy_cobblestone";
        Prop grave = prop(2.8, (b, s) -> FieldLairParts.graves(b, m, s));
        Prop rune = prop(1.0, (b, s) -> FieldLairParts.runeStone(b, s, st, "minecraft:chiseled_stone_bricks", "minecraft:soul_lantern[hanging=false]"));
        Prop tree = prop(1.4, (b, s) -> FieldLairParts.deadTree(b, s, "minecraft:stripped_spruce_log[axis=y]"));
        return new Spec((k, ga) -> arch(k, ga, 3.0, 4, st, "minecraft:stone_bricks", "minecraft:skeleton_skull[rotation=0]", "minecraft:soul_lantern[hanging=true]"),
                (b, s) -> FieldLairCenters.runeCircle(b, s), home(6.8, (b, s) -> FieldLairParts.longhouse(b, m, s, true)), grave, 8,
                new Home[] {home(5.6, (b, s) -> FieldLairParts.barrow(b, m, s, "minecraft:snow_block")), home(2.8, grave.place()),
                        home(5.6, (b, s) -> FieldLairParts.barrow(b, m, s, "minecraft:podzol")), home(1.4, tree.place())},
                11, new Home[] {home(2.8, grave.place()), home(3.5, (b, s) -> hut(b, m, 2, 3, s)), home(1.4, tree.place()), home(1.0, rune.place())}, null,
                new Prop[] {rune, prop(1.2, (b, s) -> bones(b, s)), tree, grave}, (b, n) -> lampPost(b, m), 14,
                new Prop[] {prop(1.0, (b, s) -> bones(b, s)), prop(1.0, (b, s) -> boulder(b, m, s)), prop(0.8, (b, s) -> FieldLairParts.cobweb(b, s)), tree}, 30,
                new Prop[] {prop(0.8, (b, s) -> FieldLairParts.cobweb(b, s)), rune}, 5);
    }

    /** 서리 거인 야영지: 바위 고리 · 얼음 문 · 가운데 땅에 꽂힌 거인의 검 · 큰 가죽 천막 (매머드 뼈) · 천막 · 얼음 가시 · 큰 화로 · 갈비뼈 · 눈 더미 */
    static Spec frostGiant(Mat m) {
        Prop spike = prop(2.2, (b, s) -> FieldLairParts.iceSpike(b, s, 5 + Math.floorMod(s, 4)));
        return new Spec((k, ga) -> arch(k, ga, 3.4, 6, "minecraft:packed_ice|minecraft:blue_ice|minecraft:packed_ice", "minecraft:packed_ice", "minecraft:snow_block",
                "minecraft:lantern[hanging=true]"), (b, s) -> FieldLairCenters.giantSword(b, s), home(7.0, (b, s) -> FieldLairParts.bigTent(b, m, s, "white")),
                prop(2.3, (b, s) -> firePit(b, m, true)), 7,
                new Home[] {home(4.6, (b, s) -> hut(b, m, 3, 4, s, "minecraft:white_wool_stairs", "minecraft:white_wool")), home(3.6, (b, s) -> hideTent(b, m, "white", s)),
                        home(2.2, spike.place()), home(2.3, (b, s) -> firePit(b, m, true))},
                10, new Home[] {home(3.6, (b, s) -> hideTent(b, m, "brown", s)), home(2.2, spike.place()), home(3.5, (b, s) -> hut(b, m, 2, 3, s)),
                        home(2.2, (b, s) -> rack(b, m, "white"))}, null,
                new Prop[] {prop(3.4, (b, s) -> FieldLairParts.ribcage(b, s)), prop(1.2, (b, s) -> bones(b, s)), prop(1.6, (b, s) -> boulder(b, m, s)), spike},
                (b, n) -> lampPost(b, m), 12,
                new Prop[] {prop(1.4, (b, s) -> FieldLairParts.snowDrift(b, s)), prop(1.0, (b, s) -> boulder(b, m, s)), prop(1.0, (b, s) -> bones(b, s))}, 30,
                new Prop[] {prop(1.6, (b, s) -> FieldLairParts.iceSpike(b, s, 3))}, 6);
    }

    /** 서리 늑대 굴: 바위 고리 (문 없이 틈) · 가운데 우두머리 바위 (늑대 두개골) · 바위 굴 · 짐승 갈비뼈 · 뼈 더미 · 눈 더미 */
    static Spec frostWolf(Mat m) {
        Home den = home(4.4, (b, s) -> FieldLairParts.rockDen(b, m, s, "minecraft:snow_block"));
        Prop rib = prop(3.4, (b, s) -> FieldLairParts.ribcage(b, s));
        return new Spec(null, (b, s) -> FieldLairCenters.alphaRock(b, s), den, rib, 7,
                new Home[] {den, home(3.4, rib.place()), home(1.4, (b, s) -> FieldLairParts.snowDrift(b, s))},
                10, new Home[] {den, home(1.2, (b, s) -> bones(b, s)), home(1.4, (b, s) -> FieldLairParts.snowDrift(b, s))}, null,
                new Prop[] {prop(1.2, (b, s) -> bones(b, s)), prop(1.6, (b, s) -> boulder(b, m, s)), prop(1.4, (b, s) -> FieldLairParts.snowDrift(b, s)), rib},
                (b, n) -> bones(b, n), 8,
                new Prop[] {prop(1.4, (b, s) -> FieldLairParts.snowDrift(b, s)), prop(1.0, (b, s) -> boulder(b, m, s)), prop(1.0, (b, s) -> bones(b, s))}, 30,
                new Prop[] {prop(1.0, (b, s) -> bones(b, s))}, 6);
    }

    /** 저주받은 밭 (허수아비): 덤불 울 (잭오랜턴 기둥) · 나무 문 · 가운데 큰 허수아비 · 무너진 헛간 · 시든 밭 · 건초 더미 · 작은 허수아비 · 호박 · 잭오랜턴 말뚝 */
    static Spec scarecrowField(Mat m) {
        Prop field = prop(3.6, (b, s) -> FieldLairParts.deadField(b, s));
        Prop hay = prop(2.0, (b, s) -> FieldLairParts.haystack(b, s));
        Prop crow = prop(1.2, (b, s) -> FieldLairParts.scarecrow(b, s));
        return new Spec((k, ga) -> arch(k, ga, 3.0, 4, "minecraft:dark_oak_log[axis=y]", "minecraft:dark_oak_planks", "minecraft:jack_o_lantern[facing=south]",
                "minecraft:lantern[hanging=true]"), (b, s) -> FieldLairCenters.bigScarecrow(b, s), home(5.6, (b, s) -> FieldLairParts.ruinedBarn(b, m, s)), field, 8,
                new Home[] {home(5.6, (b, s) -> FieldLairParts.ruinedBarn(b, m, s)), home(3.6, field.place()), home(2.0, hay.place()), home(1.2, crow.place())},
                11, new Home[] {home(3.6, field.place()), home(2.0, hay.place()), home(1.2, crow.place()), home(1.2, (b, s) -> FieldLairParts.pumpkins(b, s))}, null,
                new Prop[] {prop(2.3, (b, s) -> firePit(b, m, true)), hay, prop(1.2, (b, s) -> bones(b, s)), prop(2.2, (b, s) -> rack(b, m, "brown"))},
                (b, n) -> FieldLairParts.lanternPost(b, n), 14,
                new Prop[] {hay, prop(1.2, (b, s) -> FieldLairParts.pumpkins(b, s)), prop(1.0, (b, s) -> bones(b, s))}, 30,
                new Prop[] {prop(1.2, (b, s) -> FieldLairParts.pumpkins(b, s)), crow}, 6);
    }

    /** 니세 마을: 낮은 돌담 · 돌 문 (등) · 가운데 죽솥 · 붉은 지붕 오두막 (굴뚝 연기) · 텃밭 · 건초 · 짐 · 장작 · 버섯 · 등 말뚝 */
    static Spec nisseHamlet(Mat m) {
        Home red = home(4.4, (b, s) -> FieldLairParts.gnomeHouse(b, m, s, "red"));
        Home brown = home(4.4, (b, s) -> FieldLairParts.gnomeHouse(b, m, s, "brown"));
        Prop garden = prop(2.4, (b, s) -> FieldLairParts.garden(b, s));
        return new Spec((k, ga) -> arch(k, ga, 2.6, 3, "minecraft:cobblestone|minecraft:mossy_cobblestone", "minecraft:oak_planks", "minecraft:lantern[hanging=false]",
                "minecraft:lantern[hanging=true]"), (b, s) -> FieldLairCenters.porridge(b, m, s), red, prop(2.0, (b, s) -> FieldLairParts.haystack(b, s)), 9,
                new Home[] {red, red, brown, home(2.4, garden.place())},
                12, new Home[] {red, home(2.4, garden.place()), home(2.0, (b, s) -> FieldLairParts.haystack(b, s)), home(1.6, (b, s) -> stock(b, m, s))}, null,
                new Prop[] {prop(1.6, (b, s) -> stock(b, m, s)), prop(2.2, (b, s) -> firewood(b, m)), garden, prop(1.0, (b, s) -> FieldLairParts.mushrooms(b, s))},
                (b, n) -> lampPost(b, m), 14,
                new Prop[] {prop(1.0, (b, s) -> stock(b, m, s)), prop(1.2, (b, s) -> firewood(b, m)), prop(1.0, (b, s) -> FieldLairParts.mushrooms(b, s))}, 30,
                new Prop[] {prop(1.0, (b, s) -> FieldLairParts.mushrooms(b, s))}, 8);
    }

    /** 멧돼지 진흙탕: 덤불 울 (문 없이) · 가운데 큰 진흙 웅덩이 · 웅덩이 · 뽑힌 그루터기 · 부서진 우리 · 건초 · 뼈 */
    static Spec boarWallow(Mat m) {
        Prop mud = prop(3.4, (b, s) -> FieldLairParts.wallow(b, s, 2.2));
        Prop stump = prop(3.2, (b, s) -> FieldLairParts.stump(b, s));
        Prop pen = prop(2.8, (b, s) -> FieldLairParts.brokenPen(b, s));
        Prop hay = prop(2.0, (b, s) -> FieldLairParts.haystack(b, s));
        return new Spec(null, (b, s) -> FieldLairParts.wallow(b, s, 4.2), home(2.8, pen.place()), mud, 8,
                new Home[] {home(3.4, mud.place()), home(3.2, stump.place()), home(2.8, pen.place()), home(2.0, hay.place())},
                11, new Home[] {home(3.2, stump.place()), home(3.4, mud.place()), home(2.0, hay.place()), home(3.6, (b, s) -> FieldLairParts.deadField(b, s))}, null,
                new Prop[] {prop(1.2, (b, s) -> bones(b, s)), hay, stump, prop(1.6, (b, s) -> boulder(b, m, s))}, null, 0,
                new Prop[] {prop(1.0, (b, s) -> boulder(b, m, s)), prop(1.0, (b, s) -> bones(b, s)), prop(1.0, (b, s) -> FieldLairParts.mushrooms(b, s))}, 26,
                new Prop[] {prop(1.0, (b, s) -> bones(b, s))}, 6);
    }

    /** 굴론 소굴: 뼈 울 · 갈비뼈 문 · 가운데 큰 뼈 더미 · 사암 굴 · 짐승 갈비뼈 · 사암 첨탑 · 죽은 덤불 · 거미줄 · 뼈 말뚝 */
    static Spec gulonDen(Mat m) {
        Home den = home(4.4, (b, s) -> FieldLairParts.rockDen(b, m, s, "minecraft:sand"));
        Prop rib = prop(3.4, (b, s) -> FieldLairParts.ribcage(b, s));
        return new Spec(FieldLairs::ribGate, (b, s) -> FieldLairCenters.bonePile(b, s), den, rib, 8,
                new Home[] {den, home(3.4, rib.place()), home(1.2, (b, s) -> bones(b, s))},
                11, new Home[] {home(3.4, rib.place()), den, home(1.8, (b, s) -> FieldLairParts.sandSpire(b, s, 4)), home(1.2, (b, s) -> bones(b, s))}, null,
                new Prop[] {prop(1.2, (b, s) -> bones(b, s)), prop(1.0, (b, s) -> FieldLairParts.deadBushes(b, s)), prop(0.8, (b, s) -> FieldLairParts.cobweb(b, s)), rib},
                (b, n) -> FieldLairParts.bonePost(b, n), 12,
                new Prop[] {prop(1.0, (b, s) -> bones(b, s)), prop(1.0, (b, s) -> FieldLairParts.deadBushes(b, s)), prop(1.0, (b, s) -> boulder(b, m, s))}, 28,
                new Prop[] {prop(1.0, (b, s) -> bones(b, s)), prop(0.8, (b, s) -> FieldLairParts.cobweb(b, s))}, 6);
    }

    /** 모래 전갈 둥지: 바위 고리 · 가운데 큰 전갈 뼈 (꼬리 · 독침) · 굴 구멍 · 사암 첨탑 · 갈비뼈 · 죽은 덤불 */
    static Spec scorpionNest(Mat m) {
        Home hole = home(3.2, (b, s) -> FieldLairParts.burrow(b, m, s, "minecraft:sand|minecraft:sandstone"));
        Home spire = home(2.0, (b, s) -> FieldLairParts.sandSpire(b, s, 4 + Math.floorMod(s, 4)));
        return new Spec(null, (b, s) -> FieldLairCenters.scorpionBones(b, s), home(4.4, (b, s) -> FieldLairParts.rockDen(b, m, s, "minecraft:sand")),
                prop(2.0, spire.build()), 9, new Home[] {hole, spire, hole, home(1.2, (b, s) -> bones(b, s))},
                12, new Home[] {hole, spire, home(3.4, (b, s) -> FieldLairParts.ribcage(b, s)), hole}, null,
                new Prop[] {prop(1.2, (b, s) -> bones(b, s)), prop(1.0, (b, s) -> FieldLairParts.deadBushes(b, s)), prop(0.8, (b, s) -> FieldLairParts.cobweb(b, s))},
                null, 0, new Prop[] {prop(1.0, (b, s) -> bones(b, s)), prop(1.0, (b, s) -> FieldLairParts.deadBushes(b, s)), prop(1.0, (b, s) -> boulder(b, m, s))}, 26,
                new Prop[] {prop(1.6, (b, s) -> FieldLairParts.sandSpire(b, s, 3))}, 6);
    }

    /** 웜 유충 산란터: 바위 고리 · 가운데 빛나는 알 무리 (꿀 점액) · 알 둥지 · 굴 구멍 · 점액 · 뼈 */
    static Spec larvaHatchery(Mat m) {
        Home nest = home(2.8, (b, s) -> FieldLairParts.nest(b, s, "minecraft:sandstone|minecraft:sand", "minecraft:sand", "minecraft:ochre_froglight"));
        Home hole = home(3.2, (b, s) -> FieldLairParts.burrow(b, m, s, "minecraft:sand|minecraft:sandstone"));
        return new Spec(null, (b, s) -> FieldLairCenters.eggCluster(b, s), hole, prop(2.8, nest.build()), 9,
                new Home[] {nest, hole, home(1.0, (b, s) -> FieldLairParts.goo(b, s)), nest},
                12, new Home[] {hole, nest, home(1.2, (b, s) -> bones(b, s)), home(1.8, (b, s) -> FieldLairParts.sandSpire(b, s, 3))}, null,
                new Prop[] {prop(1.0, (b, s) -> FieldLairParts.goo(b, s)), prop(1.2, (b, s) -> bones(b, s)), prop(1.0, (b, s) -> FieldLairParts.deadBushes(b, s))},
                null, 0, new Prop[] {prop(1.0, (b, s) -> bones(b, s)), prop(1.0, (b, s) -> FieldLairParts.deadBushes(b, s)), prop(1.0, (b, s) -> boulder(b, m, s))}, 26,
                new Prop[] {prop(1.0, (b, s) -> FieldLairParts.goo(b, s))}, 6);
    }

    /** 껍데기 괴물 무리: 떠내려온 나무 울 · 고래 갈비뼈 문 · 가운데 큰 조개 둔덕 · 조개 둔덕 · 그늘막 · 죽은 산호 · 다시마 더미 · 바다 피클 빛 */
    static Spec shellColony(Mat m) {
        return new Spec(FieldLairs::ribGate, (b, s) -> FieldLairParts.shellMound(b, s, 3.6), home(4.6, (b, s) -> FieldLairParts.shellMound(b, s, 3.4)),
                prop(1.6, (b, s) -> FieldLairParts.kelpPile(b, s)), 8,
                new Home[] {home(4.0, (b, s) -> FieldLairParts.shellMound(b, s, 3.0)), home(3.6, (b, s) -> FieldLairParts.shelter(b, m, s)),
                        home(1.6, (b, s) -> FieldLairParts.coralRock(b, s)), home(1.6, (b, s) -> FieldLairParts.kelpPile(b, s))},
                11, new Home[] {home(3.4, (b, s) -> FieldLairParts.shellMound(b, s, 2.5)), home(3.6, (b, s) -> FieldLairParts.shelter(b, m, s)),
                        home(1.6, (b, s) -> FieldLairParts.coralRock(b, s)), home(1.6, (b, s) -> FieldLairParts.kelpPile(b, s))}, null,
                new Prop[] {prop(1.6, (b, s) -> FieldLairParts.kelpPile(b, s)), prop(1.6, (b, s) -> FieldLairParts.coralRock(b, s)), prop(1.2, (b, s) -> bones(b, s)),
                        prop(1.0, (b, s) -> FieldLairParts.pickles(b, s))},
                (b, n) -> lampPost(b, m), 12,
                new Prop[] {prop(1.0, (b, s) -> FieldLairParts.kelpPile(b, s)), prop(1.0, (b, s) -> FieldLairParts.coralRock(b, s)), prop(1.0, (b, s) -> bones(b, s))}, 28,
                new Prop[] {prop(0.8, (b, s) -> FieldLairParts.pickles(b, s))}, 8);
    }

    /** 게 군락: 바위 고리 · 가운데 큰 게 껍데기 · 모래 굴 · 물웅덩이 · 그늘막 · 조개 둔덕 · 산호 · 다시마 */
    static Spec crabColony(Mat m) {
        Home hole = home(3.2, (b, s) -> FieldLairParts.burrow(b, m, s, "minecraft:sand|minecraft:gravel"));
        return new Spec(null, (b, s) -> FieldLairCenters.crabShell(b, s), home(3.6, (b, s) -> FieldLairParts.shelter(b, m, s)),
                prop(3.2, (b, s) -> FieldLairParts.pond(b, s, 2.0)), 9,
                new Home[] {hole, home(3.2, (b, s) -> FieldLairParts.pond(b, s, 2.0)), home(3.6, (b, s) -> FieldLairParts.shelter(b, m, s)),
                        home(1.6, (b, s) -> FieldLairParts.coralRock(b, s))},
                12, new Home[] {hole, home(1.6, (b, s) -> FieldLairParts.coralRock(b, s)), home(1.6, (b, s) -> FieldLairParts.kelpPile(b, s)),
                        home(3.4, (b, s) -> FieldLairParts.shellMound(b, s, 2.5))}, null,
                new Prop[] {prop(1.6, (b, s) -> FieldLairParts.kelpPile(b, s)), prop(1.6, (b, s) -> FieldLairParts.coralRock(b, s)), prop(1.2, (b, s) -> bones(b, s)),
                        prop(1.0, (b, s) -> FieldLairParts.pickles(b, s))},
                null, 0, new Prop[] {prop(1.0, (b, s) -> FieldLairParts.kelpPile(b, s)), prop(1.0, (b, s) -> FieldLairParts.coralRock(b, s)),
                        prop(1.0, (b, s) -> boulder(b, m, s))}, 26,
                new Prop[] {prop(0.8, (b, s) -> FieldLairParts.pickles(b, s))}, 6);
    }

    /** 닉스의 연못: 이끼 돌담 · 이끼 돌 문 · 가운데 이끼 돌 고리 (빛 돌) · 연못 (연잎) · 이끼 선돌 사당 · 고사리 · 바위 */
    static Spec nixPond(Mat m) {
        return new Spec((k, ga) -> arch(k, ga, 3.0, 4, "minecraft:mossy_stone_bricks|minecraft:mossy_cobblestone", "minecraft:mossy_stone_bricks",
                "minecraft:moss_carpet", "minecraft:lantern[hanging=true]"), (b, s) -> FieldLairCenters.spiritStones(b, s),
                home(5.0, (b, s) -> FieldLairParts.pond(b, s, 3.5)), prop(2.6, (b, s) -> FieldLairParts.mossShrine(b, s)), 8,
                new Home[] {home(4.0, (b, s) -> FieldLairParts.pond(b, s, 2.6)), home(2.6, (b, s) -> FieldLairParts.mossShrine(b, s)),
                        home(3.4, (b, s) -> FieldLairParts.pond(b, s, 2.0)), home(1.6, (b, s) -> boulder(b, m, s))},
                11, new Home[] {home(3.4, (b, s) -> FieldLairParts.pond(b, s, 2.0)), home(2.6, (b, s) -> FieldLairParts.mossShrine(b, s)),
                        home(1.4, (b, s) -> FieldLairParts.ferns(b, s)), home(1.6, (b, s) -> boulder(b, m, s))}, null,
                new Prop[] {prop(1.6, (b, s) -> boulder(b, m, s)), prop(1.4, (b, s) -> FieldLairParts.ferns(b, s)), prop(1.0, (b, s) -> FieldLairParts.mushrooms(b, s))},
                (b, n) -> lampPost(b, m), 12,
                new Prop[] {prop(1.0, (b, s) -> boulder(b, m, s)), prop(1.0, (b, s) -> FieldLairParts.ferns(b, s))}, 26,
                new Prop[] {prop(1.0, (b, s) -> FieldLairParts.ferns(b, s))}, 8);
    }

    /** 그렌델 소굴: 군데군데 쓰러진 목책 · 문루 · 가운데 뼈 왕좌 더미 · 무너진 긴 집 (잔치 집) · 찢긴 천막 · 움막 · 시렁 · 뼈 · 거미줄 · 해골 말뚝 */
    static Spec grendelHall(Mat m) {
        return new Spec((k, ga) -> gatehouse(k, ga, 5), (b, s) -> FieldLairCenters.boneThrone(b, s), home(6.8, (b, s) -> FieldLairParts.longhouse(b, m, s, true)),
                prop(1.2, (b, s) -> bones(b, s)), 8,
                new Home[] {home(4.6, (b, s) -> hut(b, m, 3, 4, s)), home(3.6, (b, s) -> hideTent(b, m, "brown", s)), home(2.2, (b, s) -> rack(b, m, "red")),
                        home(1.2, (b, s) -> bones(b, s))},
                11, new Home[] {home(3.6, (b, s) -> hideTent(b, m, "gray", s)), home(3.5, (b, s) -> hut(b, m, 2, 3, s)), home(2.2, (b, s) -> firewood(b, m)),
                        home(1.2, (b, s) -> bones(b, s))}, "spruce",
                new Prop[] {prop(1.2, (b, s) -> bones(b, s)), prop(2.3, (b, s) -> firePit(b, m, false)), prop(2.2, (b, s) -> rack(b, m, "brown")),
                        prop(1.6, (b, s) -> stock(b, m, s))},
                (b, n) -> skullStake(b, m, n), 12,
                new Prop[] {prop(1.0, (b, s) -> bones(b, s)), prop(1.2, (b, s) -> firewood(b, m)), prop(0.8, (b, s) -> FieldLairParts.cobweb(b, s))}, 30,
                new Prop[] {prop(1.0, (b, s) -> bones(b, s)), prop(0.8, (b, s) -> FieldLairParts.cobweb(b, s))}, 6);
    }

    /** 공허 균열 터 (해파리 · 굴착자 · 거수 · 도약자 · 추적자): 수정 울 · 흑요석 문 (보라 유리 가로대 · 끝 막대) · 가운데 공허 첨탑 (추적자는 그림자 비석 고리) · 무리마다 다른 집 */
    static Spec voidRift(Mat m, String mob) {
        Home spire = home(2.4, (b, s) -> FieldLairParts.spire(b, s, 5 + Math.floorMod(s, 4)));
        Home tall = home(2.4, (b, s) -> FieldLairParts.spire(b, s, 8 + Math.floorMod(s, 4)));
        Home pod = home(3.0, (b, s) -> FieldLairParts.pod(b, s));
        Home crack = home(3.4, (b, s) -> FieldLairParts.crack(b, s));
        Home cry = home(1.4, (b, s) -> FieldLairParts.crystals(b, s));
        Home orb = home(2.4, (b, s) -> FieldLairParts.orb(b, s, 8 + Math.floorMod(s, 3)));
        Home bore = home(3.2, (b, s) -> FieldLairParts.burrow(b, m, s, "minecraft:cobbled_deepslate|minecraft:crying_obsidian|minecraft:cobbled_deepslate"));
        Home mono = home(2.6, (b, s) -> FieldLairParts.monolith(b, s, 5 + Math.floorMod(s, 4)));
        Home[] inner;
        Home[] outer;
        Home chief;
        java.util.function.BiConsumer<Blueprint, Integer> center = (b, s) -> FieldLairCenters.riftSpire(b, s);
        switch (mob) {
            case "void_jelly" -> {
                inner = new Home[] {pod, orb, spire, cry};
                outer = new Home[] {orb, spire, pod, crack};
                chief = pod;
            }
            case "void_borer" -> {
                inner = new Home[] {bore, spire, bore, crack};
                outer = new Home[] {bore, cry, spire, bore};
                chief = home(4.4, (b, s) -> FieldLairParts.rockDen(b, m, s, "minecraft:crying_obsidian"));
            }
            case "void_behemoth" -> {
                inner = new Home[] {spire, pod, crack, cry};
                outer = new Home[] {spire, cry, pod, crack};
                chief = home(8.0, (b, s) -> FieldLairParts.darkRibs(b, s));
            }
            case "void_leaper" -> {
                inner = new Home[] {tall, spire, tall, cry};
                outer = new Home[] {tall, crack, spire, tall};
                chief = tall;
            }
            default -> {
                inner = new Home[] {mono, crack, mono, cry};
                outer = new Home[] {mono, cry, crack, mono};
                chief = home(2.6, (b, s) -> FieldLairParts.monolith(b, s, 9));
                center = (b, s) -> FieldLairCenters.shadowCircle(b, s);
            }
        }
        return new Spec((k, ga) -> arch(k, ga, 3.0, 6, "minecraft:obsidian|minecraft:crying_obsidian|minecraft:obsidian", "minecraft:purple_stained_glass",
                "minecraft:end_rod[facing=up]", "minecraft:soul_lantern[hanging=true]"), center, chief, prop(1.4, cry.build()), 8, inner, 11, outer, null,
                new Prop[] {prop(1.4, cry.build()), prop(3.4, crack.build()), prop(2.4, spire.build())}, (b, n) -> lampPost(b, m), 14,
                new Prop[] {prop(1.0, cry.build()), prop(1.0, (b, s) -> boulder(b, m, s))}, 28,
                new Prop[] {mob.equals("void_leaper") ? prop(2.4, tall.build()) : prop(2.4, (b, s) -> FieldLairParts.orb(b, s, 10))}, mob.equals("void_jelly") ? 6 : 4);
    }

    /** 갓파 마을: 대나무 목책 · 나무 문 (등) · 가운데 갓파 사당 (오이 바침 · 석등) · 초가 (툇마루) · 연못 (연잎) · 석등 · 시렁 · 짐 */
    static Spec kappaVillage(Mat m) {
        Home hut = home(5.8, (b, s) -> FieldLairParts.thatchHut(b, m, s));
        Home pond = home(3.4, (b, s) -> FieldLairParts.pond(b, s, 2.0));
        return new Spec((k, ga) -> arch(k, ga, 3.0, 5, "minecraft:dark_oak_log[axis=y]", "minecraft:dark_oak_planks", null, "minecraft:lantern[hanging=true]"),
                (b, s) -> FieldLairCenters.kappaShrine(b, s), hut, prop(3.4, pond.build()), 8,
                new Home[] {hut, pond, home(0.8, (b, s) -> FieldLairParts.stoneLantern(b, s)), home(2.2, (b, s) -> rack(b, m, "white"))},
                11, new Home[] {hut, pond, home(2.2, (b, s) -> rack(b, m, "light_gray")), home(1.6, (b, s) -> stock(b, m, s))}, null,
                new Prop[] {prop(0.8, (b, s) -> FieldLairParts.stoneLantern(b, s)), prop(1.6, (b, s) -> stock(b, m, s)), prop(1.0, (b, s) -> FieldLairParts.pickles(b, s))},
                (b, n) -> FieldLairParts.stoneLantern(b, n), 14,
                new Prop[] {prop(1.0, (b, s) -> stock(b, m, s)), prop(1.2, (b, s) -> FieldLairParts.cutBamboo(b, s))}, 28,
                new Prop[] {prop(1.0, (b, s) -> FieldLairParts.pickles(b, s))}, 6);
    }

    /** 라이주 벼락터: 그을린 돌담 · 나무 문 (피뢰침 · 구리 등) · 가운데 번개 첨탑 · 벼락 맞은 사당 · 그을린 나무 · 석등 · 그을린 땅 */
    static Spec raijuShrine(Mat m) {
        Home shrine = home(4.2, (b, s) -> FieldLairParts.scorchedShrine(b, s));
        Home tree = home(1.4, (b, s) -> FieldLairParts.deadTree(b, s, "minecraft:stripped_dark_oak_log[axis=y]"));
        return new Spec((k, ga) -> arch(k, ga, 3.0, 5, "minecraft:stripped_dark_oak_log[axis=y]", "minecraft:dark_oak_planks", "minecraft:lightning_rod[facing=up]",
                "minecraft:waxed_copper_bulb[lit=true]"), (b, s) -> FieldLairCenters.lightningSpire(b, s), shrine, prop(1.4, tree.build()), 8,
                new Home[] {shrine, tree, home(0.8, (b, s) -> FieldLairParts.stoneLantern(b, s)), home(1.8, (b, s) -> FieldLairParts.scorch(b, s))},
                11, new Home[] {tree, shrine, home(0.8, (b, s) -> FieldLairParts.stoneLantern(b, s)), home(1.6, (b, s) -> boulder(b, m, s))}, null,
                new Prop[] {prop(1.4, tree.build()), prop(1.8, (b, s) -> FieldLairParts.scorch(b, s)), prop(0.8, (b, s) -> FieldLairParts.stoneLantern(b, s))},
                (b, n) -> FieldLairParts.stoneLantern(b, n), 12,
                new Prop[] {prop(1.0, (b, s) -> boulder(b, m, s)), prop(1.4, tree.build())}, 26,
                new Prop[] {prop(1.8, (b, s) -> FieldLairParts.scorch(b, s))}, 8);
    }

    /** 카마이타치 대숲: 대나무 목책 · 대나무 문 · 가운데 대나무 회오리 (바람 자국) · 대나무 덩이 · 족제비 굴 · 초가 · 건초 · 베어 낸 대나무 */
    static Spec kamaitachiGrove(Mat m) {
        Home clump = home(3.2, (b, s) -> FieldLairParts.bambooClump(b, s));
        Home den = home(3.2, (b, s) -> FieldLairParts.weaselDen(b, m, s));
        return new Spec((k, ga) -> arch(k, ga, 3.0, 5, "minecraft:bamboo_block[axis=y]", "minecraft:stripped_bamboo_block[axis=y]", null, "minecraft:lantern[hanging=true]"),
                (b, s) -> FieldLairCenters.bambooWhirl(b, s), home(5.8, (b, s) -> FieldLairParts.thatchHut(b, m, s)), prop(3.2, clump.build()), 8,
                new Home[] {clump, den, home(2.0, (b, s) -> FieldLairParts.haystack(b, s)), clump},
                11, new Home[] {den, clump, home(5.8, (b, s) -> FieldLairParts.thatchHut(b, m, s)), home(2.0, (b, s) -> FieldLairParts.haystack(b, s))}, null,
                new Prop[] {prop(1.2, (b, s) -> FieldLairParts.cutBamboo(b, s)), prop(2.0, (b, s) -> FieldLairParts.haystack(b, s)),
                        prop(0.8, (b, s) -> FieldLairParts.stoneLantern(b, s))},
                (b, n) -> FieldLairParts.stoneLantern(b, n), 12,
                new Prop[] {prop(1.2, (b, s) -> FieldLairParts.cutBamboo(b, s)), prop(1.0, (b, s) -> stock(b, m, s)), prop(1.0, (b, s) -> boulder(b, m, s))}, 26,
                new Prop[] {prop(1.2, (b, s) -> FieldLairParts.cutBamboo(b, s))}, 6);
    }

    /** 부유 가오리 떠돌섬: 돌 기둥 줄 · 기둥 문 · 가운데 광장 위 큰 떠 있는 바위 (선돌 넷) · 떠 있는 바위 무리 · 자수정 · 칼사이트 바위 · 진달래 */
    static Spec floatIsles(Mat m) {
        Home low = home(3.2, (b, s) -> FieldLairParts.floatRock(b, s, 7 + Math.floorMod(s, 3), 2.8));
        Home high = home(2.6, (b, s) -> FieldLairParts.floatRock(b, s, 10 + Math.floorMod(s, 3), 2.2));
        return new Spec((k, ga) -> arch(k, ga, 3.0, 5, "minecraft:polished_tuff", "minecraft:tuff_bricks", "minecraft:lantern[hanging=false]",
                "minecraft:lantern[hanging=true]"), (b, s) -> FieldLairCenters.floatingIsle(b, s), home(4.0, (b, s) -> FieldLairParts.floatRock(b, s, 9, 3.5)),
                prop(1.4, (b, s) -> FieldLairParts.crystals(b, s)), 8,
                new Home[] {low, home(1.6, (b, s) -> boulder(b, m, s)), high, home(1.4, (b, s) -> FieldLairParts.crystals(b, s))},
                11, new Home[] {high, home(1.4, (b, s) -> FieldLairParts.crystals(b, s)), low, home(1.0, (b, s) -> FieldLairParts.azalea(b, s))}, null,
                new Prop[] {prop(1.4, (b, s) -> FieldLairParts.crystals(b, s)), prop(1.6, (b, s) -> boulder(b, m, s)), prop(1.0, (b, s) -> FieldLairParts.azalea(b, s))},
                (b, n) -> lampPost(b, m), 14,
                new Prop[] {prop(1.0, (b, s) -> boulder(b, m, s)), prop(1.0, (b, s) -> FieldLairParts.crystals(b, s))}, 26,
                new Prop[] {prop(2.6, (b, s) -> FieldLairParts.floatRock(b, s, 8, 2.0))}, 6);
    }

    /** 무게 골렘 공방 터: 돌 기둥 줄 · 기둥 문 · 가운데 룬 바닥 (무거운 핵 · 룬 기둥) · 쓰러진 큰 골렘 · 대장간 · 다듬은 돌 · 깨진 돌 · 룬 선돌 */
    static Spec golemWorks(Mat m) {
        Prop rune = prop(1.0, (b, s) -> FieldLairParts.runeStone(b, s, "minecraft:polished_tuff", "minecraft:chiseled_tuff", "minecraft:lantern[hanging=false]"));
        return new Spec((k, ga) -> arch(k, ga, 3.0, 5, "minecraft:polished_andesite|minecraft:polished_tuff", "minecraft:tuff_bricks", "minecraft:chiseled_tuff",
                "minecraft:lantern[hanging=true]"), (b, s) -> FieldLairCenters.runeFloor(b, s), home(6.2, (b, s) -> FieldLairParts.golemWreck(b, s)),
                prop(3.6, (b, s) -> FieldLairParts.forge(b, s)), 8,
                new Home[] {home(3.6, (b, s) -> FieldLairParts.forge(b, s)), home(1.6, (b, s) -> FieldLairParts.stoneCubes(b, s)), home(1.0, rune.place()),
                        home(1.4, (b, s) -> FieldLairParts.rubble(b, s))},
                11, new Home[] {home(3.6, (b, s) -> FieldLairParts.forge(b, s)), home(1.4, (b, s) -> FieldLairParts.rubble(b, s)),
                        home(1.6, (b, s) -> FieldLairParts.stoneCubes(b, s)), home(1.0, rune.place())}, null,
                new Prop[] {prop(1.4, (b, s) -> FieldLairParts.rubble(b, s)), prop(1.6, (b, s) -> FieldLairParts.stoneCubes(b, s)), rune},
                (b, n) -> lampPost(b, m), 14,
                new Prop[] {prop(1.0, (b, s) -> FieldLairParts.rubble(b, s)), prop(1.0, (b, s) -> FieldLairParts.stoneCubes(b, s)), prop(1.0, (b, s) -> boulder(b, m, s))}, 26,
                new Prop[] {prop(1.0, (b, s) -> FieldLairParts.rubble(b, s))}, 6);
    }

    /** 바실리스크 둥지: 부서진 돌 기둥 줄 · 무너진 문 · 가운데 깨진 원 (돌이 된 모험가 셋) · 초록 알 둥지 · 돌이 된 모험가 (광장을 두름) · 깨진 돌 · 이끼 바위 */
    static Spec basiliskNest(Mat m) {
        Home nest = home(3.0, (b, s) -> FieldLairParts.nest(b, s, "minecraft:mossy_cobblestone|minecraft:stone|minecraft:cobblestone", "minecraft:moss_block",
                "minecraft:verdant_froglight"));
        Home statue = home(1.6, (b, s) -> FieldLairParts.statue(b, s));
        return new Spec((k, ga) -> arch(k, ga, 3.0, 4, "minecraft:stone_bricks|minecraft:cracked_stone_bricks|minecraft:mossy_stone_bricks",
                "minecraft:stone_brick_slab[type=bottom]", null, null), (b, s) -> FieldLairCenters.petrifiedCircle(b, s), nest, prop(1.6, statue.build()), 9,
                new Home[] {statue, nest, home(1.4, (b, s) -> FieldLairParts.rubble(b, s)), statue},
                12, new Home[] {statue, home(1.4, (b, s) -> FieldLairParts.rubble(b, s)), home(1.6, (b, s) -> boulder(b, m, s)), nest}, null,
                new Prop[] {prop(1.6, statue.build()), prop(1.4, (b, s) -> FieldLairParts.rubble(b, s)), prop(1.6, (b, s) -> boulder(b, m, s))},
                (b, n) -> FieldLairParts.statue(b, n), 12,
                new Prop[] {prop(1.0, (b, s) -> FieldLairParts.rubble(b, s)), prop(1.0, (b, s) -> boulder(b, m, s))}, 26,
                new Prop[] {prop(1.6, statue.build())}, 4);
    }

    // ------------------------------------------------------------------ 담 · 바닥 (칸마다)

    /** 바닥 (길 · 마당 얼룩 · 안쪽 둘레 길) · 바깥 담 (문 자리는 비움) */
    static final class Grounds implements FieldBuild.Piece {
        final Camp k;
        final Lair L;

        Grounds(Camp k, Lair L) {
            this.k = k;
            this.L = L;
        }

        @Override
        public int minX() {
            return k.cx - FieldHunt.A - 3;
        }

        @Override
        public int maxX() {
            return k.cx + FieldHunt.A + 3;
        }

        @Override
        public int minZ() {
            return k.cz - FieldHunt.A - 3;
        }

        @Override
        public int maxZ() {
            return k.cz + FieldHunt.A + 3;
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            if (!ground.land() || ground.hasWater()) return;
            double dx = x + 0.5 - k.cx - 0.5;
            double dz = z + 0.5 - k.cz - 0.5;
            double d = Math.hypot(dx, dz);
            int A = FieldHunt.A;
            if (d > A + 2.5) return;
            int gy = ground.ground;
            double ang = Math.atan2(dz, dx);
            double arc = FieldBurg.gateArc(k.gates, ang, d);
            Mat m = L.mat;
            double hv = FieldBurg.h(x, z, 9711);
            // 바닥: 문에서 가운데로 가는 길 · 마당 둘레 길 · 마당 얼룩 (밟아 다진 땅)
            boolean lane = arc <= 1.6 + (hv < 0.3 ? 0.6 : 0) && d < A + 2.5;
            boolean ring = d >= YARD + 0.2 && d < YARD + 1.6 + (hv < 0.25 ? 0.7 : 0);
            if (lane || ring) out.set(gy, FieldBurg.pick(m.path(), x, gy, z));
            else if (d < YARD && FieldNoise.hash(x / 3, z / 3, 9712) < 0.32 && hv < 0.7) out.set(gy, FieldBurg.pick(m.mess(), x, gy, z));
            // 담
            if (d < A - 0.5 || d >= A + 0.5 || arc <= 2.6) {
                // 바깥 말뚝 (목책): 담 밖 1.5 ~ 2.5 칸 · 드문드문
                if ((L.wall.equals("palisade") || L.wall.equals("broken")) && d >= A + 1.4 && d < A + 2.4 && arc > 3.4 && hv < 0.22) {
                    out.set(gy + 1, m.logY());
                    out.set(gy + 2, m.fence());
                }
                return;
            }
            int seg = (int) Math.floor((ang + Math.PI) * A / 1.0);
            double sh = FieldBurg.h(seg, 0, 9713);
            double sh2 = FieldBurg.h(seg, 1, 9714);
            // 접선 쪽 (가로 블록의 축)
            String along = Math.abs(Math.sin(ang)) > Math.abs(Math.cos(ang)) ? "x" : "z";
            switch (L.wall) {
                case "palisade", "broken" -> {
                    // 깎은 통나무 말뚝: 높이 4 ~ 5 (칸마다 다름) · 끝은 울타리 (뾰족) · 7칸마다 굵은 기둥 + 등. broken (그렌델) = 군데군데 쓰러짐
                    if (L.wall.equals("broken") && sh2 < 0.16) {
                        out.set(gy + 1, m.log() + "[axis=" + along + "]");
                        break;
                    }
                    int h = 4 + (sh < 0.45 ? 1 : 0) - (L.wall.equals("broken") && sh2 < 0.3 ? 2 : 0);
                    boolean post = Math.floorMod(seg, 7) == 0;
                    for (int y = gy + 1; y <= gy + h; y++) out.set(y, post ? m.logY() : FieldBurg.pick(m.logY() + "|" + m.logY() + "|" + m.stripped(), x, y, z));
                    out.set(gy + h + 1, post ? m.lamp() + "[hanging=false]" : m.fence());
                }
                case "stones" -> {
                    // 마른 돌담: 높이 2 ~ 3 · 위 돌 담 (반쯤) · 드문드문 무너짐
                    if (sh2 < 0.06) break;
                    int h = 2 + (sh < 0.35 ? 1 : 0) - (sh2 < 0.14 ? 1 : 0);
                    for (int y = gy + 1; y <= gy + h; y++) out.set(y, FieldBurg.pick(m.stone(), x, y, z));
                    if (sh < 0.5) out.set(gy + h + 1, m.wall());
                }
                case "rocks" -> {
                    // 바위 고리: 2.5칸 마디마다 높이 0 ~ 4 (이웃과 이어지게 고름) · 위 덮개 (눈 · 모래 · 이끼)
                    int k2 = (int) Math.floor((ang + Math.PI) * A / 2.5);
                    double r0 = FieldBurg.h(k2, 2, 9715);
                    double r1 = FieldBurg.h(k2 + 1, 2, 9715);
                    double f = (ang + Math.PI) * A / 2.5 - k2;
                    double hv2 = r0 + (r1 - r0) * f;
                    int h = hv2 < 0.12 ? 0 : 1 + (int) Math.floor(hv2 * 3.4);
                    for (int y = gy + 1; y <= gy + h; y++) out.set(y, y == gy + h && h >= 2 ? m.top() : FieldBurg.pick(m.stone(), x, y, z));
                }
                case "bones" -> {
                    // 뼈 울: 세 칸마다 뼈 기둥 (높이 3 · 여섯 칸마다 해골) · 사이 가로 뼈
                    if (Math.floorMod(seg, 3) == 0) {
                        for (int y = gy + 1; y <= gy + 3; y++) out.set(y, "minecraft:bone_block[axis=y]");
                        if (Math.floorMod(seg, 6) == 0) out.set(gy + 4, "minecraft:skeleton_skull[rotation=" + Math.floorMod(seg, 16) + "]");
                    } else {
                        out.set(gy + 1, "minecraft:bone_block[axis=" + along + "]");
                        if (sh < 0.3) out.set(gy + 2, "minecraft:bone_block[axis=" + along + "]");
                    }
                }
                case "crystals" -> {
                    // 수정 울: 1.5칸 마디마다 흑요석 · 우는 흑요석 가시 (높이 1 ~ 5) · 위 자수정 · 밑 심층암
                    int k2 = (int) Math.floor((ang + Math.PI) * A / 1.5);
                    double c1 = FieldBurg.h(k2, 3, 9716);
                    int h = c1 < 0.12 ? 1 : 1 + (int) Math.floor(FieldBurg.h(k2, 4, 9717) * 5);
                    out.set(gy, FieldBurg.pick("minecraft:cobbled_deepslate|minecraft:deepslate_tiles", x, gy, z));
                    for (int y = gy + 1; y <= gy + h; y++) out.set(y, FieldBurg.h(x * 3 + y, z, 9718) < 0.3 ? "minecraft:crying_obsidian" : "minecraft:obsidian");
                    if (h >= 3 && c1 < 0.6) out.set(gy + h + 1, "minecraft:amethyst_cluster[facing=up]");
                }
                case "hedge" -> {
                    // 덤불 울 (밭): 잎 덤불 높이 2 · 네 칸마다 부서진 울타리 기둥 · 드문드문 빔
                    if (sh2 < 0.1) break;
                    if (Math.floorMod(seg, 4) == 0) {
                        out.set(gy + 1, m.fence());
                        out.set(gy + 2, m.fence());
                        if (sh < 0.25) out.set(gy + 3, "minecraft:jack_o_lantern[facing=" + FieldBurg.cardinal(-Math.cos(ang), -Math.sin(ang)) + "]");
                    } else {
                        out.set(gy + 1, FieldBurg.pick("minecraft:oak_leaves[persistent=true]|minecraft:azalea_leaves[persistent=true]|minecraft:oak_leaves[persistent=true]", x, gy, z));
                        if (sh < 0.6) out.set(gy + 2, "minecraft:oak_leaves[persistent=true]");
                    }
                }
                case "colonnade", "ruins" -> {
                    // 돌 기둥 줄 (현자의 섬): 다섯 칸마다 기둥 (높이 4 · 위 깎은 돌 · 등) · 사이 낮은 담. ruins (바실리스크) = 기둥이 반쯤 부러짐 · 담도 빔
                    boolean ruin = L.wall.equals("ruins");
                    if (Math.floorMod(seg, 5) == 0) {
                        int h = ruin && sh < 0.45 ? 1 + (int) (sh2 * 2) : 4;
                        for (int y = gy + 1; y <= gy + h; y++) out.set(y, FieldBurg.pick(m.stone(), x, y, z));
                        if (h == 4) {
                            out.set(gy + 5, "minecraft:chiseled_tuff");
                            if (Math.floorMod(seg, 10) == 0) out.set(gy + 6, m.lamp() + "[hanging=false]");
                        }
                    } else if (!(ruin && sh2 < 0.35)) out.set(gy + 1, m.wall());
                }
                case "driftwood" -> {
                    // 떠내려온 나무 울 (바다): 높이 1 ~ 4 의 껍질 벗긴 통나무 · 밑 죽은 산호
                    if (sh2 < 0.08) break;
                    int h = 1 + (int) Math.floor(sh * 3.6);
                    for (int y = gy + 1; y <= gy + h; y++) out.set(y, m.stripped());
                    if (sh2 < 0.3) out.set(gy + 1, FieldBurg.pick("minecraft:dead_brain_coral_block|minecraft:dead_tube_coral_block|minecraft:dead_horn_coral_block", x, gy, z));
                }
                default -> out.set(gy + 1, m.fence());
            }
        }
    }

    // ------------------------------------------------------------------ 문

    /** 문루: 문 길 양옆 (접선 ± 4) 에 3 × 3 탑 둘 · 사이 들보 (높이 5) · 해골 · 깃발 · 등 */
    static void gatehouse(Camp k, double ga, int h) {
        double A = FieldHunt.A;
        double ux = Math.cos(ga);
        double uz = Math.sin(ga);
        double tx = -uz;
        double tz = ux;
        double px = k.cx + 0.5 + ux * A;
        double pz = k.cz + 0.5 + uz * A;
        String out = FieldBurg.cardinal(ux, uz);
        Mat m = k.m;
        for (int side = -1; side <= 1; side += 2) {
            double qx = px + tx * 4.2 * side;
            double qz = pz + tz * 4.2 * side;
            Blueprint b = k.at(qx, qz, out);
            b.air(-1, 1, -1, 1, h + 3, 1);
            b.fill(-1, 0, -1, 1, 0, 1, FieldBurg.pick(m.stone(), (int) qx, 0, (int) qz));
            b.fill(-1, 1, -1, 1, 1, 1, m.stone());
            for (int[] p : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) b.fill(p[0], 2, p[1], p[0], h, p[1], m.logY());
            b.fill(0, 2, -1, 0, h - 1, -1, m.plank());
            b.fill(0, 2, 1, 0, h - 1, 1, m.plank());
            b.fill(-1, 2, 0, -1, h - 1, 0, m.plank());
            b.fill(1, 2, 0, 1, h - 1, 0, m.plank());
            b.fill(-1, h, -1, 1, h, 1, m.plank());
            // 위: 난간 (울타리) · 모서리 깃대 · 등
            b.walls(-1, h + 1, -1, 1, h + 1, 1, m.fence());
            b.set(0, h + 1, 0, "minecraft:air");
            b.set(-1, h + 2, -1, m.fence());
            b.set(1, h + 2, 1, m.fence());
            b.set(-1, h + 3, -1, "minecraft:skeleton_skull[rotation=" + 0 + "]");
            b.set(1, h + 3, 1, m.lamp() + "[hanging=false]");
            // 바깥 면 깃발
            b.set(0, h - 1, 2, "minecraft:" + m.banner() + "_wall_banner[facing=south]");
        }
        // 들보: 두 탑 사이 (높이 h − 1) — 칸을 잇는 줄
        Blueprint beam = new Blueprint(k.cx, k.gy, k.cz, "south");
        k.bps.add(beam);
        for (double s = -3.0; s <= 3.0; s += 0.35) {
            int bx = (int) Math.floor(px + tx * s) - k.cx;
            int bz = (int) Math.floor(pz + tz * s) - k.cz;
            beam.set(bx, h - 1, bz, "minecraft:stripped_spruce_wood");
            beam.set(bx, h, bz, Math.abs(s) < 0.6 ? "minecraft:skeleton_skull[rotation=0]" : m.fence());
        }
        // 들보 아래 걸린 등 둘
        for (int side = -1; side <= 1; side += 2) {
            int bx = (int) Math.floor(px + tx * 1.6 * side) - k.cx;
            int bz = (int) Math.floor(pz + tz * 1.6 * side) - k.cz;
            beam.set(bx, h - 2, bz, m.lamp() + "[hanging=true]");
        }
        k.take(px, pz, 6.5);
    }

    /** 문 기둥 둘 (접선 ± half) · 위 가로대 (높이 h) · 위 장식 (top — 두 칸마다) · 아래 걸린 등 (light) — 선돌 · 얼음 · 수정 · 신사 문 */
    static void arch(Camp k, double ga, double half, int h, String pillar, String lintel, String top, String light) {
        double A = FieldHunt.A;
        double ux = Math.cos(ga);
        double uz = Math.sin(ga);
        double tx = -uz;
        double tz = ux;
        double px = k.cx + 0.5 + ux * A;
        double pz = k.cz + 0.5 + uz * A;
        Blueprint w = new Blueprint(k.cx, k.gy, k.cz, "south");
        k.bps.add(w);
        for (int side = -1; side <= 1; side += 2) {
            for (double t = half - 0.6; t <= half + 0.6; t += 0.6) {
                for (double o = -0.6; o <= 0.6; o += 0.6) {
                    int bx = (int) Math.floor(px + tx * t * side + ux * o) - k.cx;
                    int bz = (int) Math.floor(pz + tz * t * side + uz * o) - k.cz;
                    w.fill(bx, 1, bz, bx, h, bz, pillar);
                }
            }
        }
        int i = 0;
        for (double t = -half - 0.6; t <= half + 0.6; t += 0.35) {
            int bx = (int) Math.floor(px + tx * t) - k.cx;
            int bz = (int) Math.floor(pz + tz * t) - k.cz;
            w.set(bx, h + 1, bz, lintel);
            if (top != null && (i++ % 6 == 0 || Math.abs(t) < 0.2)) w.set(bx, h + 2, bz, top);
        }
        if (light != null) {
            for (int side = -1; side <= 1; side += 2) {
                int bx = (int) Math.floor(px + tx * 1.6 * side) - k.cx;
                int bz = (int) Math.floor(pz + tz * 1.6 * side) - k.cz;
                w.set(bx, h, bz, light);
            }
        }
        k.take(px, pz, half + 2.5);
    }

    /** 갈비뼈 문 (굴론 · 껍데기 괴물): 문 길을 따라 뼈 아치 셋 (가운데 위 해골) — 큰 짐승 뼈 굴로 들어가는 듯 */
    static void ribGate(Camp k, double ga) {
        double A = FieldHunt.A;
        double ux = Math.cos(ga);
        double uz = Math.sin(ga);
        double tx = -uz;
        double tz = ux;
        Blueprint w = new Blueprint(k.cx, k.gy, k.cz, "south");
        k.bps.add(w);
        for (double o : new double[] {-3.0, 0, 3.0}) {
            double px = k.cx + 0.5 + ux * (A + o);
            double pz = k.cz + 0.5 + uz * (A + o);
            double rr = o == 0 ? 3.9 : 3.5;
            for (double t = -rr; t <= rr; t += 0.2) {
                int y = 1 + (int) Math.round(Math.sqrt(Math.max(0, rr * rr - t * t)) * 1.5);
                int bx = (int) Math.floor(px + tx * t) - k.cx;
                int bz = (int) Math.floor(pz + tz * t) - k.cz;
                w.set(bx, y, bz, "minecraft:bone_block[axis=y]");
                if (Math.abs(t) > rr - 0.7) w.fill(bx, 1, bz, bx, y, bz, "minecraft:bone_block[axis=y]");
            }
            if (o == 0) {
                int bx = (int) Math.floor(px) - k.cx;
                int bz = (int) Math.floor(pz) - k.cz;
                w.set(bx, 2 + (int) Math.round(rr * 1.5), bz, "minecraft:skeleton_skull[rotation=0]");
            }
        }
        k.take(k.cx + 0.5 + ux * A, k.cz + 0.5 + uz * A, 6.5);
    }

    // ------------------------------------------------------------------ 짜임 (부락 · 보금자리 모두)

    interface Gate {
        void place(Camp k, double ga);
    }

    /**
     * 터 짜임: 문 (gate) · 가운데 (center) · 우두머리 집 (chief — 큰 문 맞은편 바깥 고리) · 그 앞 (front — 안쪽 고리) · 안쪽 고리 n1 · 바깥 고리 n2 · 문 곁 망루
     * (towerWood) · 집 사이 (gaps) · 광장 둘레 (yard) · 담 곁 (wallProps) · 남은 틈 (extra)
     */
    record Spec(Gate gate, java.util.function.BiConsumer<Blueprint, Integer> center, Home chief, Prop front, int n1, Home[] inner, int n2, Home[] outer,
            String towerWood, Prop[] gaps, java.util.function.BiConsumer<Blueprint, Integer> yard, int yardN, Prop[] wallProps, int wallN, Prop[] extra, int extraN) {}

    static void settle(Camp k, double toIsland, Spec sp) {
        if (sp.gate() != null) for (double ga : k.gates) sp.gate().place(k, ga);
        if (sp.center() != null) sp.center().accept(k.at(k.cx + 0.5, k.cz + 0.5, "south"), k.seed(1));
        double main = k.gates.length > 0 ? k.gates[0] : toIsland;
        double back = main + Math.PI;
        if (sp.chief() != null) {
            double[] cp = k.polar(back, Math.min(HOME_R2 - 0.5, FieldHunt.A - 1.0 - sp.chief().fp()));
            if (k.free(cp[0], cp[1], sp.chief().fp())) {
                sp.chief().build().accept(k.at(cp[0], cp[1], k.faceIn(cp[0], cp[1])), k.seed(40));
                k.take(cp[0], cp[1], sp.chief().fp());
            }
        }
        if (sp.front() != null) {
            double[] tp = k.polar(back, HOME_R - 1);
            if (k.free(tp[0], tp[1], sp.front().r())) {
                sp.front().place().accept(k.at(tp[0], tp[1], k.faceIn(tp[0], tp[1])), k.seed(41));
                k.take(tp[0], tp[1], sp.front().r());
            }
        }
        List<double[]> homes = new ArrayList<>();
        if (sp.inner() != null) homes.addAll(ring(k, sp.n1(), HOME_R, main + Math.PI / sp.n1(), sp.inner(), 0));
        if (sp.outer() != null) homes.addAll(ring(k, sp.n2(), HOME_R2, main + Math.PI / sp.n2() + 0.14, sp.outer(), 50));
        if (sp.towerWood() != null) gateTowers(k, 8, sp.towerWood(), true);
        if (sp.gaps() != null) fillGaps(k, homes, sp.gaps(), 0);
        if (sp.yard() != null) yardRing(k, sp.yardN(), 0.6, sp.yard());
        if (sp.wallProps() != null) alongWall(k, sp.wallN(), sp.wallProps());
        if (sp.extra() != null) {
            int salt = 800;
            for (Prop pr : sp.extra()) {
                scatter(k, sp.extraN(), pr.r(), pr.place(), salt);
                salt += 100;
            }
        }
    }

    // ------------------------------------------------------------------ 집

    /**
     * 둥근 움막 (앞 = +z 문): 반지름 r 의 돌 밑단 · 통나무 벽 (높이 wallH) · 원뿔 지붕 (처마 1칸) · 꼭대기 모닥불 연기 · 문 곁 해골 말뚝 · 문 위 걸린 등
     */
    static void hut(Blueprint b, Mat m, int r, int wallH, int seed) {
        hut(b, m, r, wallH, seed, m.roof(), m.plank());
    }

    /** 둥근 움막 — 지붕 계단 roof · 지붕 속 roofFill (가죽 지붕이면 양털 계단 · 양털) */
    static void hut(Blueprint b, Mat m, int r, int wallH, int seed, String roof, String roofFill) {
        int R = r + 1;
        b.air(-R, 1, -R, R, wallH + R + 2, R);
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                double d = Math.hypot(x, z);
                if (d < r + 0.5) b.set(x, 0, z, m.floor());
                if (d >= r - 0.5 && d < r + 0.5) {
                    b.set(x, 1, z, m.stone());
                    for (int y = 2; y <= wallH; y++) {
                        boolean beam = Math.floorMod(x * 3 + z * 7, 4) == 0;
                        b.set(x, y, z, beam ? m.logY() : FieldBurg.pick(m.plank() + "|" + m.logY() + "|" + m.plank(), x + seed, y, z));
                    }
                }
            }
        }
        // 지붕: 처마 (R) 부터 한 칸씩 좁혀 꼭대기까지 — 바깥 고리는 계단 (가운데 쪽이 높게), 안은 판자
        for (int k = 0; k <= R; k++) {
            double rr = R - k;
            int y = wallH + 1 + k;
            for (int x = -R; x <= R; x++) {
                for (int z = -R; z <= R; z++) {
                    double d = Math.hypot(x, z);
                    if (d >= rr + 0.5) continue;
                    if (rr > 0 && d >= rr - 0.5) {
                        String f = FieldBurg.cardinal(-x, -z);
                        b.set(x, y, z, roof + "[facing=" + f + ",half=bottom]");
                    } else b.set(x, y, z, roofFill);
                }
            }
        }
        int top = wallH + 1 + R;
        b.set(0, top, 0, "minecraft:campfire[lit=true,signal_fire=false]");
        b.set(0, top - 1, 0, m.plank());
        // 문 (가운데 쪽): 너비 1 · 높이 2 · 들보 · 곁 해골 말뚝 · 문 앞 등
        b.fill(0, 1, r, 0, 2, r, "minecraft:air");
        b.set(0, 1, r - 1, "minecraft:air");
        b.set(-1, 3, r, m.logX());
        b.set(0, 3, r, m.logX());
        b.set(1, 3, r, m.logX());
        b.set(0, 0, r, FieldBurg.pick(m.path(), seed, 0, 0));
        for (int side = -1; side <= 1; side += 2) {
            b.set(side * 2, 1, r + 1, m.fence());
            b.set(side * 2, 2, r + 1, m.fence());
            b.set(side * 2, 3, r + 1, "minecraft:skeleton_skull[rotation=0]");
        }
        b.set(1, wallH, r + 1, m.lamp() + "[hanging=true]");
        // 안: 깔개 · 통 · 모피
        b.set(0, 1, 0, "minecraft:" + m.cloth() + "_carpet");
        b.set(-1, 1, -1, "minecraft:white_carpet");
        b.set(1, 1, -r + 1, "minecraft:barrel[facing=up]");
        // 바깥 벽에 걸어 말리는 가죽
        b.set(-r, 2, 0, "minecraft:" + m.cloth() + "_wool");
        b.set(r, 2, 1, "minecraft:white_wool");
    }

    /** 가죽 천막 (앞 = +z): 너비 5 · 길이 7 · 통나무 뼈대 (앞뒤로 엇갈려 솟은 장대) · 양털 계단 비탈 · 앞 트임 */
    static void hideTent(Blueprint b, Mat m, String color, int seed) {
        String st = "minecraft:" + color + "_wool_stairs";
        String wool = "minecraft:" + color + "_wool";
        b.air(-3, 1, -3, 3, 6, 4);
        b.fill(-2, 0, -3, 2, 0, 3, m.floor());
        for (int z = -3; z <= 3; z++) {
            b.set(-2, 1, z, st + "[facing=east,half=bottom]");
            b.set(-1, 2, z, st + "[facing=east,half=bottom]");
            b.set(0, 3, z, wool);
            b.set(1, 2, z, st + "[facing=west,half=bottom]");
            b.set(2, 1, z, st + "[facing=west,half=bottom]");
            b.set(-1, 1, z, z == 3 ? "minecraft:air" : "minecraft:air");
        }
        // 뒤 막음 · 앞 트임 (가운데 높이 2)
        b.fill(-1, 1, -3, 1, 2, -3, wool);
        b.set(-1, 1, 3, wool);
        b.set(1, 1, 3, wool);
        // 장대: 앞뒤 끝에서 엇갈려 솟음 (용마루 위로 2칸)
        for (int z : new int[] {-3, 3}) {
            b.set(0, 4, z, m.fence());
            b.set(0, 5, z, m.fence());
        }
        b.fill(0, 4, -2, 0, 4, 2, m.logZ());
        // 안: 깔개 · 짐
        b.set(0, 1, 0, "minecraft:" + m.cloth() + "_carpet");
        b.set(0, 1, -2, "minecraft:barrel[facing=up]");
        b.set(0, 0, 3, FieldBurg.pick(m.path(), seed, 0, 1));
    }

    // ------------------------------------------------------------------ 가운데

    /** 토템 기둥: 돌 받침 · 통나무 기둥 (높이 h) · 얼굴 (깎은 호박) · 뿔 (뼈) · 해골 · 네 면 깃발 · 둘레 해골 말뚝 넷 */
    static void totem(Blueprint b, Mat m, int h) {
        b.air(-1, 1, -1, 1, h + 3, 1);
        b.fill(-1, 0, -1, 1, 0, 1, m.stone());
        b.fill(-1, 1, -1, 1, 1, 1, m.stone());
        for (int[] p : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) b.set(p[0], 2, p[1], m.wall());
        b.fill(0, 2, 0, 0, h, 0, m.logY());
        // 얼굴 둘 (네 면 — 앞뒤 깎은 호박 · 옆 통나무)
        for (int y : new int[] {h - 4, h - 1}) {
            b.set(0, y, 0, "minecraft:carved_pumpkin[facing=south]");
        }
        b.set(0, h - 4, 0, "minecraft:jack_o_lantern[facing=north]");
        // 날개 (덫문을 편 팔) · 뿔
        b.set(-1, h - 2, 0, "minecraft:spruce_trapdoor[facing=west,half=top,open=false]");
        b.set(1, h - 2, 0, "minecraft:spruce_trapdoor[facing=east,half=top,open=false]");
        b.set(-1, h, 0, "minecraft:bone_block[axis=x]");
        b.set(1, h, 0, "minecraft:bone_block[axis=x]");
        b.set(-1, h + 1, 0, m.fence());
        b.set(1, h + 1, 0, m.fence());
        b.set(0, h + 1, 0, "minecraft:skeleton_skull[rotation=8]");
        // 깃발 (네 면)
        b.set(0, h - 3, 1, "minecraft:" + m.banner() + "_wall_banner[facing=south]");
        b.set(0, h - 3, -1, "minecraft:" + m.banner() + "_wall_banner[facing=north]");
        b.set(1, h - 3, 0, "minecraft:white_wall_banner[facing=east]");
        b.set(-1, h - 3, 0, "minecraft:white_wall_banner[facing=west]");
        // 둘레 해골 말뚝 (반지름 4) · 받침 등
        for (int[] p : new int[][] {{4, 0}, {-4, 0}, {0, 4}, {0, -4}}) {
            b.set(p[0], 1, p[1], m.fence());
            b.set(p[0], 2, p[1], m.fence());
            b.set(p[0], 3, p[1], "minecraft:skeleton_skull[rotation=" + 0 + "]");
        }
        b.set(-1, 3, 1, m.lamp() + "[hanging=false]");
        b.set(1, 3, -1, m.lamp() + "[hanging=false]");
    }

    // ------------------------------------------------------------------ 소품

    /** 모닥불 자리: 돌 담 둘레 (밟지 않게) · 가운데 모닥불 · 통나무 의자 셋 · 솥 */
    static void firePit(Blueprint b, Mat m, boolean pot) {
        b.air(-2, 1, -2, 2, 3, 2);
        b.set(0, 0, 0, "minecraft:cobblestone");
        b.set(0, 1, 0, "minecraft:campfire[lit=true,signal_fire=false]");
        for (int[] p : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, 1}, {-1, 1}, {1, -1}}) b.set(p[0], 1, p[1], m.wall());
        if (pot) {
            b.set(0, 2, 0, "minecraft:cauldron");
            b.set(-1, 2, 0, m.fence());
            b.set(1, 2, 0, m.fence());
            b.set(-1, 3, 0, m.logX());
            b.set(0, 3, 0, m.logX());
            b.set(1, 3, 0, m.logX());
        }
        b.set(-2, 1, 1, m.logZ());
        b.set(2, 1, -1, m.logZ());
        b.set(0, 1, 2, m.logX());
    }

    /** 가죽 말리는 시렁: 기둥 둘 · 위 가로대 · 걸린 가죽 (양털) */
    static void rack(Blueprint b, Mat m, String color) {
        b.air(-2, 1, 0, 2, 3, 0);
        b.set(-2, 1, 0, m.fence());
        b.set(-2, 2, 0, m.fence());
        b.set(2, 1, 0, m.fence());
        b.set(2, 2, 0, m.fence());
        b.fill(-2, 3, 0, 2, 3, 0, m.logX());
        b.set(-1, 2, 0, "minecraft:" + color + "_wool");
        b.set(1, 2, 0, "minecraft:white_wool");
        b.set(0, 2, 0, "minecraft:" + color + "_carpet");
    }

    /** 뼈 더미: 뼈 블록 (가로 · 세로 섞음) · 해골 */
    static void bones(Blueprint b, int seed) {
        String[] axes = {"x", "y", "z"};
        b.set(0, 1, 0, "minecraft:bone_block[axis=" + axes[Math.floorMod(seed, 3)] + "]");
        b.set(1, 1, 0, "minecraft:bone_block[axis=" + axes[Math.floorMod(seed / 3, 3)] + "]");
        b.set(0, 1, 1, "minecraft:bone_block[axis=x]");
        b.set(0, 2, 0, "minecraft:skeleton_skull[rotation=" + Math.floorMod(seed, 16) + "]");
        if (Math.floorMod(seed, 2) == 0) b.set(-1, 1, 1, "minecraft:skeleton_skull[rotation=" + Math.floorMod(seed / 7, 16) + "]");
    }

    /** 장작더미: 가로 통나무 2단 · 도끼 대신 숫돌 */
    static void firewood(Blueprint b, Mat m) {
        b.fill(-1, 1, 0, 1, 1, 0, m.logZ());
        b.fill(-1, 2, 0, 0, 2, 0, m.logZ());
        b.set(2, 1, 0, "minecraft:grindstone[face=floor,facing=north]");
    }

    /** 바위 (이끼 낀 돌 덩이) */
    static void boulder(Blueprint b, Mat m, int seed) {
        b.fill(0, 1, 0, 1, 1, 1, m.stone());
        b.set(0, 2, 0, m.stone());
        if (Math.floorMod(seed, 2) == 0) b.set(1, 2, 1, m.stone());
    }

    /** 깃대: 통나무 (높이 5) · 위 두 면 깃발 · 꼭대기 해골 · 밑 돌 */
    static void bannerPole(Blueprint b, Mat m, String color) {
        b.set(0, 1, 0, m.stone());
        b.fill(0, 2, 0, 0, 5, 0, m.logY());
        b.set(0, 6, 0, m.fence());
        b.set(0, 7, 0, "minecraft:skeleton_skull[rotation=0]");
        b.set(0, 5, 1, "minecraft:" + color + "_wall_banner[facing=south]");
        b.set(0, 5, -1, "minecraft:" + color + "_wall_banner[facing=north]");
    }

    /** 마당 등 말뚝: 울타리 둘 · 위 등 */
    static void lampPost(Blueprint b, Mat m) {
        b.set(0, 1, 0, m.fence());
        b.set(0, 2, 0, m.fence());
        b.set(0, 3, 0, m.lamp() + "[hanging=false]");
    }

    /** 해골 말뚝 */
    static void skullStake(Blueprint b, Mat m, int seed) {
        b.set(0, 1, 0, m.fence());
        b.set(0, 2, 0, m.fence());
        b.set(0, 3, 0, "minecraft:skeleton_skull[rotation=" + Math.floorMod(seed, 16) + "]");
    }

    /** 짐 더미: 통 · 건초 */
    static void stock(Blueprint b, Mat m, int seed) {
        b.set(0, 1, 0, "minecraft:barrel[facing=up]");
        b.set(1, 1, 0, "minecraft:barrel[facing=up]");
        b.set(0, 2, 0, "minecraft:barrel[facing=up]");
        b.set(0, 1, 1, "minecraft:hay_block[axis=y]");
        if (Math.floorMod(seed, 2) == 0) b.set(1, 2, 0, m.lamp() + "[hanging=false]");
    }

    /** 우두머리 자리: 돌 단 · 뼈 왕좌 (해골 · 뿔) · 양옆 깃대 · 화로 둘 (앞 = +z) */
    static void throne(Blueprint b, Mat m) {
        b.air(-3, 1, -2, 3, 6, 2);
        b.fill(-3, 0, -2, 3, 0, 2, m.stone());
        b.fill(-2, 1, -2, 2, 1, 1, m.plank());
        b.fill(-2, 1, 2, 2, 1, 2, m.stairs() + "[facing=north,half=bottom]");
        b.set(0, 2, -1, "minecraft:bone_block[axis=y]");
        b.set(0, 2, 0, m.stairs() + "[facing=north,half=bottom]");
        b.set(0, 3, -1, "minecraft:bone_block[axis=y]");
        b.set(-1, 2, 0, "minecraft:bone_block[axis=z]");
        b.set(1, 2, 0, "minecraft:bone_block[axis=z]");
        b.set(-1, 3, -1, "minecraft:bone_block[axis=x]");
        b.set(1, 3, -1, "minecraft:bone_block[axis=x]");
        b.set(-1, 4, -1, m.fence());
        b.set(1, 4, -1, m.fence());
        b.set(0, 4, -1, "minecraft:skeleton_skull[rotation=0]");
        b.set(0, 2, 1, "minecraft:" + m.cloth() + "_carpet");
        for (int side = -1; side <= 1; side += 2) {
            b.fill(side * 3, 1, -2, side * 3, 4, -2, m.logY());
            b.set(side * 3, 4, -1, "minecraft:" + m.banner() + "_wall_banner[facing=south]");
            b.set(side * 3, 5, -2, "minecraft:skeleton_skull[rotation=0]");
            b.set(side * 2, 2, 1, "minecraft:campfire[lit=true,signal_fire=false]");
            b.set(side * 2, 1, 1, m.stone());
        }
    }

    // ------------------------------------------------------------------ 터 (몬스터마다)

    /** 집 하나: 차지하는 반지름 · 짓기 (설계 · 번호) */
    record Home(double fp, java.util.function.BiConsumer<Blueprint, Integer> build) {}

    /**
     * 집 고리: 반지름 r 에 n 자리 (첫 각 a0) · kinds 를 차례로 — 안 맞으면 뒤의 (작은) 것을 차례로 해 봄. 놓은 집 (x, z, 각) 목록
     */
    static List<double[]> ring(Camp k, int n, double r, double a0, Home[] kinds, int salt) {
        List<double[]> out = new ArrayList<>();
        for (int j = 0; j < n; j++) {
            double a = a0 + Math.PI * 2 * j / n;
            int first = j % kinds.length;
            for (int t = 0; t < kinds.length; t++) {
                Home h = kinds[(first + t) % kinds.length];
                if (t > 0 && h.fp() > kinds[first].fp()) continue;
                double[] p = null;
                double rr = Math.min(Math.max(r, YARD + 0.8 + h.fp()), FieldHunt.A - 0.9 - h.fp());
                for (double da : new double[] {0, 0.05, -0.05, 0.1, -0.1}) {
                    double[] q = k.polar(a + da, rr);
                    if (k.free(q[0], q[1], h.fp())) {
                        p = new double[] {q[0], q[1], a + da};
                        break;
                    }
                }
                if (p == null) continue;
                h.build().accept(k.at(p[0], p[1], k.faceIn(p[0], p[1])), k.seed(salt + j));
                k.take(p[0], p[1], h.fp());
                out.add(p);
                break;
            }
        }
        return out;
    }

    /** 소품 하나 (반지름 r — 놓을 수 있는지 볼 때 씀) */
    record Prop(double r, java.util.function.BiConsumer<Blueprint, Integer> place) {}

    /** 집 사이 (이웃한 두 집의 가운데 각) 마다 소품 하나: props 를 차례로 돌려 맞는 것 (안 맞으면 다음 — 작은 것) */
    static void fillGaps(Camp k, List<double[]> homes, Prop[] props, int salt) {
        if (homes.size() < 2) return;
        List<double[]> hs = new ArrayList<>(homes);
        hs.sort(java.util.Comparator.comparingDouble(h -> h[2]));
        for (int i = 0; i < hs.size(); i++) {
            double a1 = hs.get(i)[2];
            double a2 = hs.get((i + 1) % hs.size())[2] + (i + 1 == hs.size() ? Math.PI * 2 : 0);
            double mid = (a1 + a2) / 2;
            double hr = (Math.hypot(hs.get(i)[0] - k.cx - 0.5, hs.get(i)[1] - k.cz - 0.5) + Math.hypot(hs.get((i + 1) % hs.size())[0] - k.cx - 0.5,
                    hs.get((i + 1) % hs.size())[1] - k.cz - 0.5)) / 2;
            for (double rr : new double[] {hr, hr + 1.5, hr - 1.5}) {
                double[] p = k.polar(mid, rr);
                boolean done = false;
                for (int j = 0; j < props.length; j++) {
                    Prop pr = props[Math.floorMod(i + j + salt, props.length)];
                    if (!k.free(p[0], p[1], pr.r())) continue;
                    pr.place().accept(k.at(p[0], p[1], k.faceIn(p[0], p[1])), k.seed(salt + i * 7 + j));
                    k.take(p[0], p[1], pr.r());
                    done = true;
                    break;
                }
                if (done) break;
            }
        }
    }

    /** 마당 둘레 (반지름 YARD + 2) 에 고르게 n 개 (길은 비킴) — 사냥터 마당을 두른 말뚝 · 깃대 */
    static void yardRing(Camp k, int n, double r, java.util.function.BiConsumer<Blueprint, Integer> place) {
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * (i + 0.5) / n;
            double[] p = k.polar(a, YARD + 2.0);
            if (!k.free(p[0], p[1], r)) continue;
            place.accept(k.at(p[0], p[1], k.faceIn(p[0], p[1])), i);
            k.take(p[0], p[1], r);
        }
    }

    /** 담 안쪽을 따라 (반지름 A − 2.2) n 자리 · 빈 곳에 작은 소품 (차례로) */
    static void alongWall(Camp k, int n, Prop[] props) {
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * (i + k.rnd(1300 + i) * 0.5) / n;
            double[] p = k.polar(a, FieldHunt.A - 2.2);
            Prop pr = props[Math.floorMod(i * 7 + k.seed(1400 + i), props.length)];
            if (!k.free(p[0], p[1], pr.r())) continue;
            if (k.rnd(1500 + i) < 0.3) continue;
            pr.place().accept(k.at(p[0], p[1], k.faceIn(p[0], p[1])), k.seed(1600 + i));
            k.take(p[0], p[1], pr.r());
        }
    }

    /** 문마다 안쪽 한 옆에 망루 (4 × 4 · 높이 h) */
    static void gateTowers(Camp k, int h, String wood, boolean skull) {
        for (double ga : k.gates) {
            for (double da : new double[] {0.42, -0.42, 0.55, -0.55}) {
                double[] q = k.polar(ga + da, FieldHunt.A - 4.2);
                double qx = q[0] - 1.5;
                double qz = q[1] - 1.5;
                if (!k.free(q[0], q[1], 3.0)) continue;
                Blueprint b = k.at(qx, qz, "south");
                FieldCamps.watchtower(b, h, wood);
                if (skull) b.set(0, h + 5, 0, "minecraft:skeleton_skull[rotation=0]");
                b.set(3, h + 5, 3, "minecraft:" + k.m.banner() + "_wool");
                k.take(q[0], q[1], 3.0);
                break;
            }
        }
    }

    /** 소품을 고리 사이사이에 (반지름 16.5 ~ 23): kinds 를 차례로 · 둘 곳이 없으면 넘어감 */
    static void scatter(Camp k, int n, double r, java.util.function.BiConsumer<Blueprint, Integer> place, int salt) {
        int placed = 0;
        for (int i = 0; i < n * 8 && placed < n; i++) {
            double a = k.rnd(salt + i) * Math.PI * 2;
            double rr = YARD + 2.5 + k.rnd(salt + 100 + i) * (FieldHunt.A - YARD - 4.5);
            double[] p = k.polar(a, rr);
            if (!k.free(p[0], p[1], r)) continue;
            Blueprint b = k.at(p[0], p[1], k.faceIn(p[0], p[1]));
            place.accept(b, k.seed(salt + 200 + i));
            k.take(p[0], p[1], r);
            placed++;
        }
    }

    /**
     * 트롤 부락 (서리 섬): 가문비 목책 (깎은 말뚝 · 바깥 말뚝) · 문마다 문루 (해골 · 깃발) 와 안쪽 망루 · 가운데 토템 (얼굴 · 뼈 뿔 · 깃발) · 광장을 두른 깃대 · 등 말뚝 ·
     * 안쪽 고리 큰 움막 (가죽 · 판자 지붕) · 바깥 고리 천막 · 작은 움막 · 우두머리 움막과 그 앞 뼈 왕좌 (큰 문 맞은편) · 집 사이 모닥불 솥 · 가죽 시렁 · 장작 · 짐 · 뼈
     * 더미 · 목책 곁 장작 · 통 · 바위 · 해골 말뚝
     */
    static void trollCamp(Camp k, double toIsland) {
        Mat m = k.m;
        for (double ga : k.gates) gatehouse(k, ga, 6);
        Blueprint c = k.at(k.cx + 0.5, k.cz + 0.5, "south");
        totem(c, m, 11);
        k.take(k.cx + 0.5, k.cz + 0.5, 4.5);
        double main = k.gates.length > 0 ? k.gates[0] : toIsland;
        // 우두머리: 큰 문 맞은편 — 바깥 고리에 큰 움막 (반지름 4) · 그 앞 (안쪽 고리) 에 뼈 왕좌
        double back = main + Math.PI;
        double[] cp = k.polar(back, HOME_R2 - 0.5);
        if (k.free(cp[0], cp[1], 5.6)) {
            Blueprint b = k.at(cp[0], cp[1], k.faceIn(cp[0], cp[1]));
            hut(b, m, 4, 5, k.seed(40), "minecraft:white_wool_stairs", "minecraft:white_wool");
            b.set(-3, 8, 0, m.banner().equals("") ? m.fence() : "minecraft:" + m.banner() + "_wool");
            k.take(cp[0], cp[1], 5.6);
        }
        double[] tp = k.polar(back, HOME_R - 1);
        if (k.free(tp[0], tp[1], 3.6)) {
            throne(k.at(tp[0], tp[1], k.faceIn(tp[0], tp[1])), m);
            k.take(tp[0], tp[1], 3.6);
        }
        String wool = "minecraft:brown_wool_stairs";
        String woolFull = "minecraft:brown_wool";
        Home bigWool = new Home(4.6, (b, s) -> hut(b, m, 3, 4, s, wool, woolFull));
        Home bigWood = new Home(4.6, (b, s) -> hut(b, m, 3, 4, s));
        Home tentB = new Home(3.6, (b, s) -> hideTent(b, m, "brown", s));
        Home tentW = new Home(3.6, (b, s) -> hideTent(b, m, "white", s));
        Home small = new Home(3.5, (b, s) -> hut(b, m, 2, 3, s));
        Home smallWool = new Home(3.5, (b, s) -> hut(b, m, 2, 3, s, wool, woolFull));
        List<double[]> homes = new ArrayList<>();
        homes.addAll(ring(k, 8, HOME_R, main + Math.PI / 8, new Home[] {bigWool, bigWood, tentB, small}, 0));
        homes.addAll(ring(k, 11, HOME_R2, main + Math.PI / 11 + 0.14, new Home[] {tentW, small, tentB, smallWool}, 50));
        gateTowers(k, 8, "spruce", true);
        // 집 사이
        fillGaps(k, homes, new Prop[] {
            new Prop(2.3, (b, s) -> firePit(b, m, true)),
            new Prop(2.2, (b, s) -> rack(b, m, s % 2 == 0 ? "brown" : "light_gray")),
            new Prop(1.6, (b, s) -> stock(b, m, s)),
            new Prop(2.2, (b, s) -> firewood(b, m)),
            new Prop(1.2, (b, s) -> bones(b, s)),
        }, 0);
        // 광장 둘레: 깃대 · 등 말뚝 엇갈려 (집 · 소품을 놓은 뒤 빈 곳에)
        yardRing(k, 20, 0.6, (b, n) -> {
            if (n % 2 == 0) bannerPole(b, m, n % 4 == 0 ? m.banner() : "white");
            else lampPost(b, m);
        });
        // 목책 안쪽을 따라: 장작 · 통 · 뼈 · 바위
        alongWall(k, 36, new Prop[] {
            new Prop(1.2, (b, s) -> firewood(b, m)),
            new Prop(1.0, (b, s) -> stock(b, m, s)),
            new Prop(1.0, (b, s) -> bones(b, s)),
            new Prop(1.0, (b, s) -> boulder(b, m, s)),
        });
        // 남은 틈: 바위 · 뼈 · 해골 말뚝 (작은 것)
        scatter(k, 6, 1.2, (b, s) -> boulder(b, m, s), 800);
        scatter(k, 6, 1.0, (b, s) -> bones(b, s), 500);
        scatter(k, 5, 0.6, (b, s) -> skullStake(b, m, s), 700);
    }
}
