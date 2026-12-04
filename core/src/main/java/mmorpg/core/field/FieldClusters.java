package mmorpg.core.field;

import java.util.List;

/**
 * 성긴 섬의 큰 무리 꾸밈 (2026-12-03 빈 곳 점검 — 사용자 "늘려"): 무언가 놓인 땅이 사막 4.4% · 불 나라 3.0% · 균열 곶 6.4% · 바위 나라 7.3% (승인한 공허 섬 시안 16.7%)
 * 이고 흩뿌림이 1 ~ 3칸짜리 위주라 멀리서 들판으로 보였음 → 40칸 격자마다 (섬마다 확률) 지름 10 ~ 18칸의 큰 무리 하나.
 * <ul>
 * <li>사막 (모래 언덕): 무너진 열주 · 거대 갈비뼈 · 선인장 뜰 · 바위 아치 · 작은 오아시스 / 메사: 후두 무리 · 붉은 아치 · 붉은 갈비뼈</li>
 * <li>불 나라 (전쟁의 신의 땅): 옛 싸움터 (꽂힌 창 · 깃발 · 방패 · 부서진 투석기 · 그을린 땅) · 무너진 망루 · 후두 무리 · 그을린 숲 · 용암 구멍 들</li>
 * <li>균열 곶 (공허): 수정 들 · 흑요석 가시 숲 · 공허 폐허 · 버섯 숲</li>
 * <li>바위 나라 (무게 · 균형): 균형 바위 · 자작 숲 · 돌무더기 들 · 바위 언덕 · 작은 저울이 선 폐허 뜰</li>
 * </ul>
 * 흩뿌림보다 먼저 놓고 자리를 비움 (흩뿌림 · 숲이 비켜 감). 무리 안 낱 조각은 저마다 제 땅 높이 (FieldIsles.foot).
 */
final class FieldClusters {
    /** 격자 칸 (섬마다) */
    static int cell(String terrain) {
        return switch (terrain) {
            case "desert", "cape" -> 34;
            case "shieldwall" -> 36;
            default -> 40;
        };
    }

    private FieldClusters() {}

    static double h(int a, int b, int salt) {
        return FieldNoise.hash(a, b, salt);
    }

    /** 40칸 칸마다 무리가 설 확률 (0 = 이 섬엔 없음) */
    static double chance(String terrain) {
        return switch (terrain) {
            case "desert" -> 0.75;
            case "shieldwall" -> 0.68;
            case "cape" -> 0.72;
            case "sage" -> 0.6;
            default -> 0;
        };
    }

    /** 무리 종류 (섬 · 바이옴 · 굴림 r) — null = 비움 */
    static String pick(String terrain, String biome, double r) {
        return switch (terrain) {
            case "desert" -> {
                if (biome.contains("mesa")) yield r < 0.3 ? "hoodoos" : r < 0.55 ? "butte_red" : r < 0.75 ? "arch_red" : "ribs_red";
                if (biome.contains("oasis")) yield r < 0.5 ? "oasis" : "colonnade";
                yield r < 0.18 ? "colonnade" : r < 0.34 ? "ribs" : r < 0.5 ? "cactus_garden" : r < 0.72 ? "butte" : r < 0.86 ? "arch" : "oasis";
            }
            case "shieldwall" -> {
                if (biome.contains("fissure")) yield r < 0.5 ? "obsidian_grove" : "vents";
                yield r < 0.26 ? "battlefield" : r < 0.42 ? "watchtower" : r < 0.56 ? "hoodoos" : r < 0.7 ? "butte_war" : r < 0.86 ? "charred_grove" : "vents";
            }
            case "cape" -> r < 0.3 ? "crystal_field" : r < 0.55 ? "obsidian_grove" : r < 0.8 ? "void_ruin" : "fungus_copse";
            case "sage" -> {
                if (biome.contains("weightless")) yield r < 0.5 ? "balanced_rocks" : "crystal_field";
                yield r < 0.26 ? "balanced_rocks" : r < 0.48 ? "birch_grove" : r < 0.64 ? "cairn_field" : r < 0.82 ? "tor" : "ruin_court";
            }
            default -> null;
        };
    }

    /** 섬 하나의 무리 (흩뿌림보다 먼저 — 놓은 자리는 keep 에 더함) */
    static void place(FieldIsles.Ctx k, List<double[]> keep, FieldPlan.Island is) {
        double p = chance(is.terrain());
        if (p <= 0) return;
        int R = FieldIsles.reach(is);
        int cell = cell(is.terrain());
        for (int gx = (int) Math.floor((is.x() - R) / cell); gx <= (int) Math.floor((is.x() + R) / cell); gx++) {
            for (int gz = (int) Math.floor((is.z() - R) / cell); gz <= (int) Math.floor((is.z() + R) / cell); gz++) {
                if (h(gx, gz, 601) > p) continue;
                int x = gx * cell + 9 + (int) (h(gx, gz, 602) * (cell - 18));
                int z = gz * cell + 9 + (int) (h(gx, gz, 603) * (cell - 18));
                if (Math.hypot(x - is.x(), z - is.z()) > R || FieldIsles.near(keep, x, z, 12)) continue;
                FieldTerrain.Column c = k.c;
                if (!FieldIsles.free(k.t, c, is, x, z, 14, 12)) continue;
                String kind = pick(is.terrain(), c.biome, h(gx, gz, 604));
                if (kind == null) continue;
                int g = FieldIsles.foot(k, x, z, 5, 4);
                if (g < 0) continue;
                String face = FieldIsles.FACES[(int) (h(gx, gz, 605) * 4)];
                int seed = gx * 92821 + gz * 31 + is.index() * 7;
                build(k, is, kind, x, g, z, face, seed);
                keep.add(new double[] {x, z, 12});
            }
        }
    }

    static void build(FieldIsles.Ctx k, FieldPlan.Island is, String kind, int x, int g, int z, String face, int seed) {
        switch (kind) {
            case "colonnade" -> colonnade(k.add(x, g, z, face), seed);
            case "ribs" -> ribs(k.add(x, g, z, face), seed, "minecraft:sand");
            case "ribs_red" -> ribs(k.add(x, g, z, face), seed, "minecraft:red_sand");
            case "cactus_garden" -> cactusGarden(k, is, x, z, face, seed);
            case "arch" -> arch(k.add(x, g, z, face), seed, false);
            case "butte" -> butte(k.add(x, g, z, face), seed, DUNE_BANDS, 1.0);
            case "butte_red" -> butte(k.add(x, g, z, face), seed, MESA_BANDS, 1.0);
            case "butte_war" -> butte(k.add(x, g, z, face), seed, WAR_BANDS, 0.9);
            case "arch_red" -> arch(k.add(x, g, z, face), seed, true);
            case "oasis" -> oasis(k, is, x, g, z, face, seed);
            case "hoodoos" -> hoodoos(k, is, x, z, face, seed);
            case "battlefield" -> battlefield(k, is, x, g, z, face, seed);
            case "watchtower" -> watchtower(k.add(x, g, z, face), seed);
            case "charred_grove" -> charredGrove(k, is, x, z, face, seed);
            case "vents" -> vents(k, is, x, z, face, seed);
            case "crystal_field" -> crystalField(k, is, x, z, face, seed);
            case "obsidian_grove" -> obsidianGrove(k, is, x, z, face, seed);
            case "void_ruin" -> voidRuin(k, is, x, z, face, seed);
            case "fungus_copse" -> fungusCopse(k, is, x, z, face, seed);
            case "balanced_rocks" -> balancedRocks(k, is, x, z, face, seed);
            case "birch_grove" -> birchGrove(k, is, x, z, face, seed);
            case "cairn_field" -> cairnField(k, is, x, z, face, seed);
            case "tor" -> tor(k.add(x, g, z, face), seed);
            case "ruin_court" -> ruinCourt(k.add(x, g, z, face), seed);
            default -> {
            }
        }
    }

    /** 무리 안 낱 조각 하나 (설계 dx · dz — 돌린 세계 칸의 제 땅 높이) · 놓을 수 없으면 null */
    static Blueprint sub(FieldIsles.Ctx k, FieldPlan.Island is, int x, int z, String face, int dx, int dz, int reach, int steep) {
        int tr = FieldIsles.turns(face);
        int wx = FieldIsles.wx(x, tr, dx, dz);
        int wz = FieldIsles.wz(z, tr, dx, dz);
        if (!FieldIsles.free(k.t, k.c, is, wx, wz, 6, 3)) return null;
        int g = FieldIsles.foot(k, wx, wz, reach, steep);
        if (g < 0) return null;
        return k.add(wx, g, wz, face);
    }

    /** 무리 안 둥글게 흩은 자리 (n 개 · 반지름 r0 ~ r1 · 서로 gap 칸) */
    static int[][] spots(int seed, int n, double r0, double r1, double gap, int salt) {
        int[][] out = new int[n][];
        int got = 0;
        for (int i = 0; i < n * 6 && got < n; i++) {
            double a = h(seed, i, salt) * Math.PI * 2;
            double r = r0 + (r1 - r0) * Math.sqrt(h(seed, i, salt + 1));
            int x = (int) Math.round(Math.cos(a) * r);
            int z = (int) Math.round(Math.sin(a) * r);
            boolean ok = true;
            for (int j = 0; j < got; j++) ok &= Math.hypot(x - out[j][0], z - out[j][1]) >= gap;
            if (ok) out[got++] = new int[] {x, z};
        }
        return java.util.Arrays.copyOf(out, got);
    }

    /** 바위 덩이 (타원체 · 겉 거칠게) — 가운데 (cx, cy, cz) · 반지름 rx · ry · rz */
    static void blob(Blueprint b, double cx, double cy, double cz, double rx, double ry, double rz, String mat, int seed) {
        for (int x = (int) Math.floor(cx - rx - 1); x <= Math.ceil(cx + rx + 1); x++) {
            for (int y = (int) Math.floor(cy - ry - 1); y <= Math.ceil(cy + ry + 1); y++) {
                for (int z = (int) Math.floor(cz - rz - 1); z <= Math.ceil(cz + rz + 1); z++) {
                    double q = sq((x - cx) / rx) + sq((y - cy) / ry) + sq((z - cz) / rz);
                    if (q <= 1 + 0.35 * (FieldNoise.hash(x * 7 + seed, y * 13 + z, 611) - 0.5)) b.set(x, y, z, mat);
                }
            }
        }
    }

    static double sq(double v) {
        return v * v;
    }

    // ================================================================== 사막

    /** 띠 무늬 (사암 사이 주황 · 흰 · 노란 점토 — 모래 위에서 눈에 띄게) */
    // 2026-12-03 CI 47032013234 사진: 흰 테라코타 (분홍빛) · 노랑 띠가 두 칸마다 바뀌어 층 케이크처럼 보임 → 사암 바탕에 주황 · 노랑 띠는 드물게
    static final String[] DUNE_BANDS = {"minecraft:sandstone", "minecraft:smooth_sandstone", "minecraft:sandstone", "minecraft:orange_terracotta", "minecraft:sandstone",
        "minecraft:cut_sandstone", "minecraft:smooth_sandstone", "minecraft:sandstone", "minecraft:yellow_terracotta", "minecraft:smooth_sandstone"};
    static final String[] MESA_BANDS = {"minecraft:red_sandstone", "minecraft:terracotta", "minecraft:orange_terracotta", "minecraft:red_sandstone", "minecraft:white_terracotta",
        "minecraft:brown_terracotta", "minecraft:red_terracotta", "minecraft:smooth_red_sandstone"};
    static final String[] WAR_BANDS = {"minecraft:red_sandstone", "minecraft:red_terracotta", "minecraft:smooth_red_sandstone", "minecraft:brown_terracotta", "minecraft:terracotta",
        "minecraft:red_sandstone", "minecraft:orange_terracotta"};

    /**
     * 뷰트 (홀로 선 바위 탑): 밑 반지름 3.5 ~ 5.5 (방향마다 울퉁불퉁) · 높이 9 ~ 16 · 두 칸마다 띠 · 단단한 층은 한 칸 나옴 · 평평한 꼭대기 (조금 내민 덮개 · 마른 덤불) ·
     * 밑 무너진 돌 (멀리서 보이는 큰 조각 — 2026-12-03 성긴 섬)
     */
    static void butte(Blueprint b, int seed, String[] bands, double scale) {
        double r0 = 3.5 + h(seed, 1, 661) * 2;
        int H = (int) Math.round((9 + h(seed, 2, 661) * 7) * scale);
        int off = (int) (h(seed, 3, 661) * bands.length);
        double ph1 = h(seed, 4, 661) * 6.283;
        double ph2 = h(seed, 5, 661) * 6.283;
        int R = (int) Math.ceil(r0 * 1.35) + 2;
        for (int y = -3; y <= H; y++) {
            double f = Math.max(0, y) / (double) H;
            double ry = r0 * (1 - 0.18 * f) + ((Math.floorMod(y + off, 4) == 0) ? 0.6 : 0) + (y >= H - 1 ? 0.7 : 0);
            for (int x = -R; x <= R; x++) {
                for (int z = -R; z <= R; z++) {
                    double a = Math.atan2(z, x);
                    double rr = ry * (1 + 0.16 * Math.sin(3 * a + ph1) + 0.09 * Math.sin(5 * a + ph2));
                    double d = Math.hypot(x, z);
                    if (d > rr) continue;
                    if (d > rr - 1 && y > 0 && y < H - 1 && FieldNoise.hash(x + seed, y * 7 + z, 662) < 0.12) continue; // 깎인 겉
                    b.set(x, y, z, bands[Math.floorMod(y / 2 + off, bands.length)]);
                }
            }
        }
        // 꼭대기 · 밑 무너진 돌
        b.set(0, H + 1, 0, "minecraft:dead_bush");
        for (int i = 0; i < 10; i++) {
            double a = h(seed, i, 663) * 6.283;
            double d = r0 + 1 + h(seed, i, 664) * 3;
            int x = (int) Math.round(Math.cos(a) * d);
            int z = (int) Math.round(Math.sin(a) * d);
            b.fill(x, 0, z, x, h(seed, i, 665) < 0.4 ? 2 : 1, z, bands[(off + i) % bands.length]);
        }
    }

    /** 무너진 열주: 두 줄 × 넷 기둥 (받침 · 1칸 기둥 · 머리 · 이어진 들보 — 셋에 하나는 부러짐) · 쓰러진 기둥 · 무너진 돌 · 모래 더미 */
    static void colonnade(Blueprint b, int seed) {
        String base = "minecraft:cut_sandstone";
        String shaft = "minecraft:smooth_sandstone|minecraft:sandstone|minecraft:smooth_sandstone";
        int[] hs = new int[8];
        for (int row = 0; row < 2; row++) {
            for (int i = 0; i < 4; i++) {
                int q = row * 4 + i;
                int cx = -6 + i * 4;
                int cz = row == 0 ? -3 : 3;
                double r = h(seed, q, 611);
                int H = r < 0.4 ? 7 : r < 0.65 ? 2 + (int) (h(seed, q, 612) * 3) : r < 0.85 ? 4 + (int) (h(seed, q, 613) * 2) : 0;
                hs[q] = H;
                b.fill(cx - 1, -3, cz - 1, cx + 1, 0, cz + 1, base);
                if (H == 0) {
                    b.set(cx, 1, cz, "minecraft:sandstone_slab[type=bottom]");
                    continue;
                }
                b.fill(cx, 1, cz, cx, H, cz, shaft);
                if (H >= 7) {
                    b.set(cx, H + 1, cz, "minecraft:chiseled_sandstone");
                    b.set(cx - 1, H + 1, cz, "minecraft:sandstone_stairs[facing=east,half=top]");
                    b.set(cx + 1, H + 1, cz, "minecraft:sandstone_stairs[facing=west,half=top]");
                } else {
                    b.set(cx, H + 1, cz, h(seed, q, 614) < 0.5 ? "minecraft:sandstone_slab[type=bottom]" : "minecraft:sandstone_stairs[facing=north]");
                    // 부러진 토막 (곁에 누움)
                    int dir = h(seed, q, 615) < 0.5 ? 1 : -1;
                    b.fill(cx + dir, 1, cz + 2 * dir, cx + dir, 1, cz + 2 * dir + dir, "minecraft:smooth_sandstone");
                }
            }
        }
        // 들보: 이웃한 두 기둥이 모두 서 있으면 (높이 7) 머리 위로
        for (int row = 0; row < 2; row++) {
            for (int i = 0; i < 3; i++) {
                if (hs[row * 4 + i] < 7 || hs[row * 4 + i + 1] < 7) continue;
                int cz = row == 0 ? -3 : 3;
                b.fill(-6 + i * 4, 9, cz, -2 + i * 4, 9, cz, "minecraft:cut_sandstone");
                b.set(-4 + i * 4, 10, cz, "minecraft:cut_sandstone_slab[type=bottom]");
            }
        }
        // 쓰러진 기둥 (가운데 길) · 깨진 머리
        int fx = -3 + (int) (h(seed, 9, 616) * 4);
        b.fill(fx, 1, 0, fx + 5, 1, 0, "minecraft:smooth_sandstone");
        b.set(fx + 6, 1, 0, "minecraft:chiseled_sandstone");
        b.set(fx + 2, 0, 0, "minecraft:smooth_sandstone");
        // 무너진 돌 · 모래 더미
        for (int i = 0; i < 12; i++) {
            int x = (int) Math.round((h(seed, i, 617) - 0.5) * 18);
            int z = (int) Math.round((h(seed, i, 618) - 0.5) * 12);
            double r = h(seed, i, 619);
            if (r < 0.35) b.set(x, 1, z, "minecraft:sandstone_slab[type=bottom]");
            else if (r < 0.55) b.set(x, 1, z, "minecraft:cut_sandstone");
            else if (r < 0.8) {
                b.set(x, 1, z, "minecraft:sand");
                b.set(x + 1, 1, z, "minecraft:sand");
            } else b.set(x, 1, z, "minecraft:dead_bush");
        }
    }

    /** 거대 갈비뼈: 모래에 반쯤 묻힌 등뼈 (길이 15) · 갈비 일곱 쌍 (위로 굽어 오름 · 몇은 부러짐) · 큰 머리뼈 (눈구멍 · 턱) · 흩어진 뼈 */
    static void ribs(Blueprint b, int seed, String sand) {
        for (int x = -7; x <= 7; x++) {
            int y = (int) Math.round(1.2 * Math.cos(x / 8.0 * Math.PI / 2));
            b.set(x, y, 0, "minecraft:bone_block[axis=x]");
            b.set(x, y - 1, 0, sand);
            if (Math.abs(x) % 2 == 1 && h(seed, x, 621) < 0.5) b.set(x, y + 1, 0, "minecraft:bone_block[axis=y]");
        }
        for (int i = 0; i < 7; i++) {
            int x = -6 + i * 2;
            double R = 3.2 + 2.0 * Math.sin((i + 0.5) / 7.0 * Math.PI);
            for (int side = -1; side <= 1; side += 2) {
                double stop = h(seed, i * 2 + side, 622) < 0.25 ? 0.45 + 0.4 * h(seed, i, 623) : 1;
                for (double a = 0.05; a <= Math.PI * 0.62 * stop; a += 0.12) {
                    int z = side * (int) Math.round(R * Math.sin(a));
                    int y = 1 + (int) Math.round(R * (1 - Math.cos(a)) * 1.15);
                    b.set(x, y, z, a < Math.PI * 0.25 ? "minecraft:bone_block[axis=z]" : "minecraft:bone_block[axis=y]");
                }
            }
        }
        // 머리뼈 (등뼈 앞 x = 8 ~ 12)
        b.fill(8, 0, -2, 11, 3, 2, "minecraft:bone_block[axis=x]");
        b.fill(12, 0, -1, 13, 2, 1, "minecraft:bone_block[axis=x]");
        b.set(10, 2, -2, "minecraft:air");
        b.set(10, 2, 2, "minecraft:air");
        b.set(9, 2, -2, "minecraft:air");
        b.set(9, 2, 2, "minecraft:air");
        b.fill(12, 3, -1, 13, 3, 1, "minecraft:air");
        b.set(13, 1, 0, "minecraft:air");
        b.fill(8, 4, -1, 10, 4, 1, "minecraft:bone_block[axis=x]");
        // 뿔 (머리 위로 굽음)
        for (int side = -1; side <= 1; side += 2) {
            b.set(9, 5, side * 2, "minecraft:bone_block[axis=y]");
            b.set(8, 6, side * 3, "minecraft:bone_block[axis=y]");
            b.set(7, 7, side * 3, "minecraft:bone_block[axis=x]");
        }
        // 묻힘 · 흩어진 뼈
        for (int i = 0; i < 14; i++) {
            int x = (int) Math.round((h(seed, i, 624) - 0.5) * 22);
            int z = (int) Math.round((h(seed, i, 625) - 0.5) * 14);
            double r = h(seed, i, 626);
            if (r < 0.45) b.set(x, 1, z, sand);
            else if (r < 0.7) b.set(x, 1, z, "minecraft:bone_block[axis=x]");
            else if (r < 0.85) b.set(x, 1, z, "minecraft:dead_bush");
            else b.set(x, 1, z, "minecraft:skeleton_skull[rotation=" + (int) (h(seed, i, 627) * 16) + "]");
        }
    }

    /** 선인장 뜰: 선인장 여덟 ~ 열하나 (높이 1 ~ 4 · 몇은 꽃) · 마른 덤불 · 작은 바위 · 해골 */
    static void cactusGarden(FieldIsles.Ctx k, FieldPlan.Island is, int x, int z, String face, int seed) {
        int[][] at = spots(seed, 8 + (int) (h(seed, 1, 631) * 4), 0, 7, 2, 632);
        for (int i = 0; i < at.length; i++) {
            Blueprint b = sub(k, is, x, z, face, at[i][0], at[i][1], 1, 2);
            if (b == null) continue;
            int H = 1 + (int) (h(seed, i, 633) * 4);
            b.set(0, 0, 0, "minecraft:sand");
            b.fill(0, 1, 0, 0, H, 0, "minecraft:cactus");
            if (H >= 2 && h(seed, i, 634) < 0.35) b.set(0, H + 1, 0, "minecraft:cactus_flower");
            if (h(seed, i, 635) < 0.4) {
                b.set(1, 0, 1, "minecraft:sand");
                b.set(1, 1, 1, "minecraft:dead_bush");
            }
        }
        for (int i = 0; i < 3; i++) {
            Blueprint b = sub(k, is, x, z, face, (int) ((h(seed, i, 636) - 0.5) * 14), (int) ((h(seed, i, 637) - 0.5) * 14), 1, 3);
            if (b == null) continue;
            if (i == 0) {
                b.set(0, 1, 0, "minecraft:skeleton_skull[rotation=" + (int) (h(seed, i, 638) * 16) + "]");
                b.set(1, 1, 0, "minecraft:bone_block[axis=x]");
            } else FieldIsles.rocks(b, seed + i, "minecraft:sandstone|minecraft:smooth_sandstone|minecraft:sandstone", null);
        }
    }

    /** 바위 아치 (자연 사암 — 폭 9 ~ 12 · 높이 7 ~ 10 · 띠 무늬 · 다리는 굵게) · 밑 무너진 돌 */
    static void arch(Blueprint b, int seed, boolean red) {
        double hw = 4.5 + h(seed, 1, 641) * 1.5;
        double ht = 7 + h(seed, 2, 641) * 3;
        String[] bands = red ? new String[] {"minecraft:red_sandstone", "minecraft:terracotta", "minecraft:orange_terracotta", "minecraft:red_sandstone",
            "minecraft:smooth_red_sandstone", "minecraft:red_terracotta"}
                : new String[] {"minecraft:sandstone", "minecraft:smooth_sandstone", "minecraft:sandstone", "minecraft:cut_sandstone", "minecraft:smooth_sandstone"};
        int off = (int) (h(seed, 3, 641) * bands.length);
        for (int x = (int) -hw - 3; x <= hw + 3; x++) {
            for (int y = -2; y <= ht + 3; y++) {
                for (int z = -3; z <= 3; z++) {
                    // 가운데 줄까지 거리: 반타원 (x = hw cos t, y = ht sin t) 위 가장 가까운 점
                    double best = 1e9;
                    for (double t = 0; t <= Math.PI; t += 0.05) {
                        double px = hw * Math.cos(t);
                        double py = ht * Math.sin(t);
                        best = Math.min(best, Math.hypot(x - px, (y - py) * 0.9));
                    }
                    double thick = 1.4 + (y < 3 ? 1.1 * (3 - y) / 3 : 0) + 0.35 * FieldNoise.hash(x + seed, y * 5 + z, 642);
                    if (Math.hypot(best, z * 0.8) <= thick) b.set(x, y, z, bands[Math.floorMod(y / 2 + off, bands.length)]);
                }
            }
        }
        for (int i = 0; i < 8; i++) {
            int x = (int) Math.round((h(seed, i, 643) - 0.5) * (hw * 2 + 6));
            int z = (int) Math.round((h(seed, i, 644) - 0.5) * 8);
            b.set(x, 1, z, h(seed, i, 645) < 0.5 ? bands[0] : (red ? "minecraft:red_sandstone_slab[type=bottom]" : "minecraft:sandstone_slab[type=bottom]"));
        }
    }

    /** 작은 오아시스: 둥근 못 (반지름 3 ~ 4 · 연잎) · 풀 테 (풀 · 고사리) · 야자 둘셋 · 덤불 · 사탕수수 */
    static void oasis(FieldIsles.Ctx k, FieldPlan.Island is, int x, int g, int z, String face, int seed) {
        Blueprint b = k.add(x, g, z, face);
        double r = 3 + h(seed, 1, 651) * 1.3;
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                double d = Math.hypot(dx, dz * 1.15) + 0.6 * (FieldNoise.hash(dx + seed, dz, 652) - 0.5);
                if (d < r) {
                    b.set(dx, -1, dz, "minecraft:sand");
                    b.set(dx, 0, dz, "minecraft:water");
                    b.air(dx, 1, dz, dx, 3, dz);
                    if (d < r - 1 && FieldNoise.hash(dx, dz + seed, 653) < 0.12) b.set(dx, 1, dz, "minecraft:lily_pad");
                } else if (d < r + 2.4) {
                    b.set(dx, 0, dz, "minecraft:grass_block");
                    double q = FieldNoise.hash(dx - seed, dz, 654);
                    if (d < r + 1 && q < 0.22) b.fill(dx, 1, dz, dx, 2 + (int) (q * 8), dz, "minecraft:sugar_cane");
                    else if (q < 0.5) b.set(dx, 1, dz, "minecraft:short_grass");
                    else if (q < 0.6) b.set(dx, 1, dz, "minecraft:fern");
                }
            }
        }
        int n = 2 + (int) (h(seed, 2, 655) * 2);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n + h(seed, i, 656);
            int px = (int) Math.round(Math.cos(a) * (r + 1.6));
            int pz = (int) Math.round(Math.sin(a) * (r + 1.6));
            FieldIsles.tree(b, px, 0, pz, "palm", seed + i * 13);
        }
        Blueprint bb = sub(k, is, x, z, face, (int) Math.round(r + 4), 1, 1, 2);
        if (bb != null) FieldIsles.bushes(bb, seed, "minecraft:jungle_leaves[persistent=true]|minecraft:azalea_leaves[persistent=true]");
    }

    /** 후두 무리 (셋 ~ 다섯 — 높이가 고르지 않게) · 붉은 바위 · 마른 덤불 */
    static void hoodoos(FieldIsles.Ctx k, FieldPlan.Island is, int x, int z, String face, int seed) {
        int[][] at = spots(seed, 3 + (int) (h(seed, 1, 661) * 3), 0, 7, 5, 662);
        for (int i = 0; i < at.length; i++) {
            Blueprint b = sub(k, is, x, z, face, at[i][0], at[i][1], 2, 4);
            if (b != null) FieldIsles.hoodoo(b, seed + i * 17, 3 + (int) (h(seed, i, 663) * 5), 3 + i);
        }
        for (int i = 0; i < 4; i++) {
            Blueprint b = sub(k, is, x, z, face, (int) ((h(seed, i, 664) - 0.5) * 18), (int) ((h(seed, i, 665) - 0.5) * 18), 1, 3);
            if (b == null) continue;
            if (i % 2 == 0) FieldIsles.rocks(b, seed + i, "minecraft:red_sandstone|minecraft:terracotta|minecraft:orange_terracotta", null);
            else FieldIsles.deadBush(b, seed + i, "minecraft:red_sand|minecraft:coarse_dirt");
        }
    }

    // ================================================================== 불 나라 (전쟁의 신)

    /** 옛 싸움터: 그을린 땅 얼룩 · 꽂힌 창 · 쓰러지고 선 깃발 · 땅에 기댄 방패 · 부서진 투석기 · 돌 탄 · 뼈 · 해골 */
    static void battlefield(FieldIsles.Ctx k, FieldPlan.Island is, int x, int g, int z, String face, int seed) {
        // 그을린 땅 (낮은 칸이라 한 장에 — 땅 높이를 따라 칸마다 놓지 않고 둘레 얼룩만)
        for (int i = 0; i < 5; i++) {
            Blueprint b = sub(k, is, x, z, face, (int) ((h(seed, i, 671) - 0.5) * 16), (int) ((h(seed, i, 672) - 0.5) * 16), 1, 2);
            if (b == null) continue;
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.hypot(dx, dz) > 2.3 || FieldNoise.hash(dx + i, dz + seed, 673) < 0.25) continue;
                    b.set(dx, 0, dz, "minecraft:coarse_dirt|minecraft:blackstone|minecraft:gravel|minecraft:coarse_dirt");
                }
            }
        }
        // 창 (막대 · 구리 촉)
        int[][] spears = spots(seed, 6 + (int) (h(seed, 2, 674) * 4), 1, 8, 2, 675);
        for (int i = 0; i < spears.length; i++) {
            Blueprint b = sub(k, is, x, z, face, spears[i][0], spears[i][1], 0, 3);
            if (b == null) continue;
            int H = 2 + (int) (h(seed, i, 676) * 3);
            b.fill(0, 1, 0, 0, H, 0, i % 3 == 0 ? "minecraft:dark_oak_fence" : "minecraft:spruce_fence");
            b.set(0, H + 1, 0, "minecraft:lightning_rod[facing=up]");
        }
        // 깃발 (전쟁의 신 — 붉은 · 검은)
        for (int i = 0; i < 3; i++) {
            Blueprint b = sub(k, is, x, z, face, (int) ((h(seed, i, 677) - 0.5) * 14), (int) ((h(seed, i, 678) - 0.5) * 14), 0, 3);
            if (b == null) continue;
            int H = 2 + (int) (h(seed, i, 679) * 3);
            b.fill(0, 1, 0, 0, H, 0, "minecraft:dark_oak_fence");
            b.set(0, H + 1, 0, (i % 2 == 0 ? "minecraft:red_banner" : "minecraft:black_banner") + "[rotation=" + (int) (h(seed, i, 680) * 16) + "]");
        }
        // 땅에 기댄 방패 (열린 문짝)
        String[] dirs = {"north", "south", "east", "west"};
        for (int i = 0; i < 4; i++) {
            Blueprint b = sub(k, is, x, z, face, (int) ((h(seed, i, 681) - 0.5) * 15), (int) ((h(seed, i, 682) - 0.5) * 15), 0, 3);
            if (b == null) continue;
            b.set(0, 1, 0, (i % 2 == 0 ? "minecraft:spruce_trapdoor" : "minecraft:dark_oak_trapdoor") + "[facing=" + dirs[(int) (h(seed, i, 683) * 4)]
                    + ",half=bottom,open=true]");
            if (h(seed, i, 684) < 0.5) b.set(1, 1, 0, "minecraft:skeleton_skull[rotation=" + (int) (h(seed, i, 685) * 16) + "]");
        }
        // 부서진 투석기 (가운데 곁)
        Blueprint c = k.add(x, g, z, face);
        c.fill(-2, 1, -1, 3, 1, -1, "minecraft:stripped_dark_oak_log[axis=x]");
        c.fill(-2, 1, 1, 2, 1, 1, "minecraft:stripped_dark_oak_log[axis=x]");
        c.fill(-2, 1, -1, -2, 1, 1, "minecraft:dark_oak_log[axis=z]");
        c.fill(2, 1, -1, 2, 1, 1, "minecraft:dark_oak_log[axis=z]");
        c.set(0, 2, -1, "minecraft:dark_oak_fence");
        c.set(0, 2, 1, "minecraft:dark_oak_fence");
        c.set(0, 3, 0, "minecraft:dark_oak_log[axis=z]");
        // 들린 팔 (비스듬히)
        c.set(1, 3, 0, "minecraft:stripped_dark_oak_log[axis=x]");
        c.set(2, 4, 0, "minecraft:stripped_dark_oak_log[axis=x]");
        c.set(3, 5, 0, "minecraft:stripped_dark_oak_log[axis=x]");
        c.set(4, 6, 0, "minecraft:barrel[facing=up]");
        // 부서진 바퀴 · 돌 탄
        c.fill(-3, 1, 2, -3, 3, 2, "minecraft:stripped_spruce_wood");
        c.set(-4, 2, 2, "minecraft:stripped_spruce_wood");
        c.set(-2, 2, 2, "minecraft:stripped_spruce_wood");
        c.set(4, 1, -3, "minecraft:cobblestone");
        c.set(5, 1, -2, "minecraft:cobblestone");
        c.set(4, 2, -3, "minecraft:cobblestone_slab[type=bottom]");
        c.set(-1, 1, -3, "minecraft:bone_block[axis=x]");
        c.set(0, 1, -3, "minecraft:skeleton_skull[rotation=6]");
    }

    /** 무너진 망루 (둥근 붉은 사암 · 반지름 3 · 높이가 고르지 않은 윗단 · 문 · 안 깨진 계단 · 무너진 조각 · 꼭대기 깃발) */
    static void watchtower(Blueprint b, int seed) {
        String wall = "minecraft:cut_red_sandstone|minecraft:red_sandstone|minecraft:smooth_red_sandstone|minecraft:cut_red_sandstone";
        int top = 0;
        int tx = 0;
        int tz = 0;
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                double d = Math.hypot(x, z);
                if (d > 3.5) continue;
                if (d < 2.4) {
                    b.fill(x, -3, z, x, 0, z, "minecraft:red_sandstone");
                    continue;
                }
                double a = Math.atan2(z, x);
                int H = 4 + (int) Math.round(5 * (0.5 + 0.5 * Math.sin(a * 1.3 + seed % 7)) + 2 * FieldNoise.hash(x + seed, z, 691));
                b.fill(x, -3, z, x, H, z, wall);
                if (H > top) {
                    top = H;
                    tx = x;
                    tz = z;
                }
                if (H >= 6 && FieldNoise.hash(x, z + seed, 692) < 0.2) b.set(x, 3, z, "minecraft:air"); // 활 구멍
            }
        }
        // 문 (앞 z+)
        b.air(0, 1, 3, 0, 2, 3);
        b.set(0, 3, 3, "minecraft:red_sandstone_stairs[facing=south,half=top]");
        // 안 계단 (깨짐)
        b.set(-1, 1, -1, "minecraft:red_sandstone_stairs[facing=east]");
        b.set(0, 2, -1, "minecraft:red_sandstone_slab[type=bottom]");
        b.set(1, 1, 1, "minecraft:red_sandstone");
        // 꼭대기 깃발
        b.set(tx, top + 1, tz, "minecraft:dark_oak_fence");
        b.set(tx, top + 2, tz, "minecraft:red_banner[rotation=" + (int) (h(seed, 1, 693) * 16) + "]");
        // 무너진 조각 (한쪽 땅에 줄 · 흩어진 돌)
        int side = h(seed, 2, 694) < 0.5 ? 1 : -1;
        for (int i = 4; i <= 8; i++) {
            b.set(side * i, 1, (i % 3) - 1, wall);
            if (i % 2 == 0) b.set(side * i, 1, i % 3, "minecraft:red_sandstone_slab[type=bottom]");
        }
        for (int i = 0; i < 6; i++) b.set((int) ((h(seed, i, 695) - 0.5) * 12), 1, (int) ((h(seed, i, 696) - 0.5) * 12), "minecraft:red_sandstone_slab[type=bottom]");
    }

    /** 그을린 숲 (그을린 나무 넷 ~ 일곱 · 재 얼룩 · 쓰러진 탄 통나무) */
    static void charredGrove(FieldIsles.Ctx k, FieldPlan.Island is, int x, int z, String face, int seed) {
        int[][] at = spots(seed, 4 + (int) (h(seed, 1, 701) * 4), 0, 7, 3, 702);
        for (int i = 0; i < at.length; i++) {
            Blueprint b = sub(k, is, x, z, face, at[i][0], at[i][1], 1, 2);
            if (b == null) continue;
            FieldIsles.charredTree(b, seed + i * 11);
            b.set(1, 0, -1, "minecraft:coarse_dirt|minecraft:tuff|minecraft:gravel");
            b.set(-1, 0, 1, "minecraft:coarse_dirt|minecraft:gravel");
        }
        Blueprint b = sub(k, is, x, z, face, 4, -5, 2, 2);
        if (b != null) {
            b.fill(0, 1, 0, 4, 1, 0, "minecraft:dark_oak_log[axis=x]");
            b.set(5, 1, 0, "minecraft:stripped_dark_oak_wood");
            b.set(2, 1, 1, "minecraft:coal_block");
        }
    }

    /** 용암 구멍 들 (둘셋 · 현무암 기둥 · 마그마 얼룩) */
    static void vents(FieldIsles.Ctx k, FieldPlan.Island is, int x, int z, String face, int seed) {
        int[][] at = spots(seed, 2 + (int) (h(seed, 1, 711) * 2), 0, 5, 5, 712);
        for (int i = 0; i < at.length; i++) {
            Blueprint b = sub(k, is, x, z, face, at[i][0], at[i][1], 2, 2);
            if (b != null) FieldIsles.lavaVent(b, seed + i);
        }
        int[][] cols = spots(seed + 5, 5 + (int) (h(seed, 2, 713) * 4), 3, 9, 2, 714);
        for (int i = 0; i < cols.length; i++) {
            Blueprint b = sub(k, is, x, z, face, cols[i][0], cols[i][1], 0, 3);
            if (b == null) continue;
            b.fill(0, -1, 0, 0, 1 + (int) (h(seed, i, 715) * 5), 0, "minecraft:basalt[axis=y]|minecraft:polished_basalt[axis=y]|minecraft:basalt[axis=y]");
            if (h(seed, i, 716) < 0.4) b.set(1, 0, 0, "minecraft:magma_block");
        }
    }

    // ================================================================== 균열 곶 (공허)

    /** 수정 들 (수정 탑 셋 ~ 다섯 · 자수정 송이 · 자수정 땅 얼룩) */
    static void crystalField(FieldIsles.Ctx k, FieldPlan.Island is, int x, int z, String face, int seed) {
        int[][] at = spots(seed, 3 + (int) (h(seed, 1, 721) * 3), 0, 7, 4, 722);
        for (int i = 0; i < at.length; i++) {
            Blueprint b = sub(k, is, x, z, face, at[i][0], at[i][1], 2, 3);
            if (b != null) FieldDecor.crystalSpire(b, seed + i * 19);
        }
        int[][] sm = spots(seed + 3, 4, 2, 9, 3, 723);
        for (int i = 0; i < sm.length; i++) {
            Blueprint b = sub(k, is, x, z, face, sm[i][0], sm[i][1], 1, 3);
            if (b != null) FieldDecor.crystal(b, seed + i * 5);
        }
    }

    /** 흑요석 가시 숲 (비스듬한 가시 넷 ~ 일곱 · 높이 4 ~ 9 · 우는 흑요석 땅) */
    static void obsidianGrove(FieldIsles.Ctx k, FieldPlan.Island is, int x, int z, String face, int seed) {
        int[][] at = spots(seed, 4 + (int) (h(seed, 1, 731) * 4), 0, 8, 3, 732);
        for (int i = 0; i < at.length; i++) {
            Blueprint b = sub(k, is, x, z, face, at[i][0], at[i][1], 1, 3);
            if (b == null) continue;
            int H = 4 + (int) (h(seed, i, 733) * 6);
            double lean = (h(seed, i, 734) - 0.5) * 0.9;
            double lz = (h(seed, i, 735) - 0.5) * 0.6;
            for (int y = -1; y <= H; y++) {
                int ox = (int) Math.round(lean * y);
                int oz = (int) Math.round(lz * y);
                String m = FieldNoise.hash(i, y + seed, 736) < 0.18 ? "minecraft:crying_obsidian" : "minecraft:obsidian";
                b.set(ox, y, oz, m);
                if (y < H / 2) {
                    b.set(ox + 1, y, oz, m);
                    if (y < H / 3) b.set(ox, y, oz + 1, "minecraft:obsidian");
                }
            }
            b.set(-1, 0, 0, "minecraft:crying_obsidian");
        }
    }

    /** 공허 폐허 (무너진 벽 · 부러진 기둥 둘 · 균열 줄) */
    static void voidRuin(FieldIsles.Ctx k, FieldPlan.Island is, int x, int z, String face, int seed) {
        Blueprint w = sub(k, is, x, z, face, -3, 0, 3, 3);
        if (w != null) FieldDecor.ruinedWall(w, seed);
        for (int i = 0; i < 2; i++) {
            Blueprint b = sub(k, is, x, z, face, -2 + i * 6, 4, 1, 3);
            if (b != null) FieldDecor.brokenPillar(b, seed + i * 7);
        }
        Blueprint c = sub(k, is, x, z, face, 2, -5, 3, 3);
        if (c != null) FieldDecor.voidCrack(c, seed + 3);
    }

    /** 버섯 숲 (뒤틀린 버섯 무리 둘셋) */
    static void fungusCopse(FieldIsles.Ctx k, FieldPlan.Island is, int x, int z, String face, int seed) {
        int[][] at = spots(seed, 2 + (int) (h(seed, 1, 741) * 2), 0, 6, 6, 742);
        for (int i = 0; i < at.length; i++) {
            Blueprint b = sub(k, is, x, z, face, at[i][0], at[i][1], 2, 3);
            if (b != null) FieldDecor.copse(b, seed + i * 23);
        }
    }

    // ================================================================== 바위 나라 (무게 · 균형)

    /** 균형 바위: 돌 무더기 둘셋 (아래 큰 덩이 → 위로 갈수록 작게 · 가는 목 위에 얹힘) · 흩어진 바위 */
    static void balancedRocks(FieldIsles.Ctx k, FieldPlan.Island is, int x, int z, String face, int seed) {
        String[] mats = {"minecraft:sandstone|minecraft:smooth_sandstone", "minecraft:calcite|minecraft:diorite", "minecraft:andesite|minecraft:stone",
            "minecraft:cut_sandstone|minecraft:smooth_sandstone"};
        int[][] at = spots(seed, 2 + (int) (h(seed, 1, 751) * 2), 0, 6, 6, 752);
        for (int i = 0; i < at.length; i++) {
            Blueprint b = sub(k, is, x, z, face, at[i][0], at[i][1], 2, 3);
            if (b == null) continue;
            int n = 2 + (int) (h(seed, i, 753) * 3);
            double y = 0;
            double r = 2.4 + h(seed, i, 754) * 0.8;
            double ox = 0;
            double oz = 0;
            for (int s = 0; s < n; s++) {
                double ry = r * (0.6 + 0.2 * h(seed, i * 5 + s, 755));
                blob(b, ox, y + ry, oz, r, ry, r * (0.8 + 0.3 * h(seed, s, 756)), mats[(i + s) % mats.length], seed + s * 3);
                y += ry * 2 - 0.4;
                // 가는 목 (위 돌이 얹힌 자리)
                if (s < n - 1) b.set((int) Math.round(ox), (int) Math.round(y), (int) Math.round(oz), "minecraft:andesite");
                y += 0.6;
                r *= 0.68 + 0.1 * h(seed, s, 757);
                ox += (h(seed, i * 7 + s, 758) - 0.5) * 1.2;
                oz += (h(seed, i * 7 + s, 759) - 0.5) * 1.2;
            }
        }
        for (int i = 0; i < 4; i++) {
            Blueprint b = sub(k, is, x, z, face, (int) ((h(seed, i, 760) - 0.5) * 18), (int) ((h(seed, i, 761) - 0.5) * 18), 1, 3);
            if (b != null) FieldIsles.rocks(b, seed + i * 3, "minecraft:sandstone|minecraft:smooth_sandstone|minecraft:calcite", null);
        }
    }

    /** 자작 숲 (자작나무 다섯 ~ 여덟 · 덤불 · 꽃 얼룩) */
    static void birchGrove(FieldIsles.Ctx k, FieldPlan.Island is, int x, int z, String face, int seed) {
        int[][] at = spots(seed, 5 + (int) (h(seed, 1, 771) * 4), 0, 8, 3, 772);
        String[] flowers = {"minecraft:allium", "minecraft:azure_bluet", "minecraft:oxeye_daisy", "minecraft:cornflower"};
        for (int i = 0; i < at.length; i++) {
            Blueprint b = sub(k, is, x, z, face, at[i][0], at[i][1], 1, 2);
            if (b == null) continue;
            FieldIsles.tree(b, 0, 0, 0, i % 4 == 3 ? "oak" : "birch", seed + i * 7);
            if (h(seed, i, 773) < 0.6) b.set(2, 1, 1, flowers[(int) (h(seed, i, 774) * flowers.length)]);
            if (h(seed, i, 775) < 0.4) b.set(-1, 1, 2, flowers[(int) (h(seed, i, 776) * flowers.length)]);
        }
        Blueprint b = sub(k, is, x, z, face, 6, 6, 1, 2);
        if (b != null) FieldIsles.bushes(b, seed, "minecraft:oak_leaves[persistent=true]|minecraft:azalea_leaves[persistent=true]|minecraft:birch_leaves[persistent=true]");
    }

    /** 돌무더기 들 (사암 돌무더기 넷 ~ 여섯 · 작은 바위) */
    static void cairnField(FieldIsles.Ctx k, FieldPlan.Island is, int x, int z, String face, int seed) {
        int[][] at = spots(seed, 4 + (int) (h(seed, 1, 781) * 3), 0, 8, 4, 782);
        for (int i = 0; i < at.length; i++) {
            Blueprint b = sub(k, is, x, z, face, at[i][0], at[i][1], 1, 2);
            if (b == null) continue;
            if (i % 3 == 2) FieldIsles.rocks(b, seed + i, "minecraft:sandstone|minecraft:smooth_sandstone|minecraft:calcite", null);
            else FieldIsles.cairn(b, seed + i * 3, "minecraft:sandstone|minecraft:cut_sandstone|minecraft:calcite", "minecraft:sandstone_wall");
        }
    }

    /** 바위 언덕 (층진 사암 · 방해석 덩이 셋넷이 겹침 · 위 풀) */
    static void tor(Blueprint b, int seed) {
        int n = 3 + (int) (h(seed, 1, 791) * 2);
        for (int i = 0; i < n; i++) {
            double cx = (h(seed, i, 792) - 0.5) * 6;
            double cz = (h(seed, i, 793) - 0.5) * 6;
            double r = 2.2 + h(seed, i, 794) * 1.6;
            double ry = 1.6 + h(seed, i, 795) * 1.8;
            blob(b, cx, ry * 0.7 + i * 0.8, cz, r, ry, r * 0.9, i % 2 == 0 ? "minecraft:sandstone|minecraft:smooth_sandstone|minecraft:sandstone" : "minecraft:calcite|minecraft:sandstone",
                    seed + i);
        }
        b.fill(-1, -2, -1, 1, 0, 1, "minecraft:sandstone");
        b.set(0, 6, 0, "minecraft:short_grass");
        b.set(1, 1, 3, "minecraft:dead_bush");
    }

    /** 폐허 뜰 (9 × 9 깨진 바닥 · 모서리 기둥 넷 (둘은 부러짐) · 낮은 담 두 쪽 · 가운데 받침 위 작은 저울) */
    static void ruinCourt(Blueprint b, int seed) {
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                double q = FieldNoise.hash(x + seed, z, 801);
                if (q < 0.18) continue; // 깨져 땅이 드러남
                b.set(x, 0, z, q < 0.6 ? "minecraft:smooth_sandstone" : q < 0.85 ? "minecraft:cut_sandstone" : "minecraft:chiseled_sandstone");
                b.fill(x, -2, z, x, -1, z, "minecraft:sandstone");
            }
        }
        int[][] corners = {{-4, -4}, {4, -4}, {-4, 4}, {4, 4}};
        for (int i = 0; i < 4; i++) {
            int H = h(seed, i, 802) < 0.5 ? 6 : 2 + (int) (h(seed, i, 803) * 2);
            b.fill(corners[i][0], 1, corners[i][1], corners[i][0], H, corners[i][1], "minecraft:smooth_sandstone|minecraft:cut_sandstone");
            b.set(corners[i][0], H + 1, corners[i][1], H >= 6 ? "minecraft:chiseled_sandstone" : "minecraft:sandstone_slab[type=bottom]");
        }
        for (int x = -3; x <= 3; x++) if (FieldNoise.hash(x, seed, 804) < 0.75) b.set(x, 1, -4, "minecraft:sandstone_wall");
        for (int z = -3; z <= 3; z++) if (FieldNoise.hash(z, seed, 805) < 0.7) b.set(-4, 1, z, "minecraft:sandstone_wall");
        // 작은 저울 (받침 · 기둥 · 들보 · 매단 접시 둘)
        b.set(0, 1, 0, "minecraft:chiseled_sandstone");
        b.fill(0, 2, 0, 0, 4, 0, "minecraft:sandstone_wall");
        b.fill(-2, 5, 0, 2, 5, 0, "minecraft:oak_fence");
        b.set(0, 5, 0, "minecraft:gold_block");
        b.set(-2, 4, 0, "minecraft:iron_chain[axis=y]");
        b.set(2, 4, 0, "minecraft:iron_chain[axis=y]");
        b.set(-2, 3, 0, "minecraft:cut_sandstone_slab[type=top]");
        b.set(2, 3, 0, "minecraft:cut_sandstone_slab[type=top]");
        b.set(3, 1, 2, "minecraft:azure_bluet");
        b.set(-2, 1, 3, "minecraft:short_grass");
    }
}
