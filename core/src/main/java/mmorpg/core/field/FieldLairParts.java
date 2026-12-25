package mmorpg.core.field;

import mmorpg.core.field.FieldLairs.Mat;

/**
 * 2026-12-25 사냥터 부락 · 보금자리의 조각 (FieldLairs): 집 (무덤 둔덕 · 바위 굴 · 굴 · 둥지 · 긴 집 · 니세 오두막 · 초가 · 조개 둔덕 · 수정 첨탑 · 그림자 비석 …) ·
 * 가운데 (룬 돌 고리 · 거인의 검 · 큰 허수아비 · 전갈 뼈 · 번개 첨탑 · 떠 있는 바위 …) · 소품. 설계 좌표 (앞 = +z — 문이 광장을 봄), 0 = 땅 높이.
 */
final class FieldLairParts {
    private FieldLairParts() {}

    static double h(int seed, int i) {
        return FieldBurg.h(seed, i, 9800 + i);
    }

    /** 반지름 r 의 둥근 칸 (설계 좌표) 마다 */
    interface Cell {
        void at(int x, int z, double d);
    }

    static void disc(double r, Cell c) {
        int R = (int) Math.ceil(r);
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                double d = Math.hypot(x, z);
                if (d <= r) c.at(x, z, d);
            }
        }
    }

    // ------------------------------------------------------------------ 집

    /** 무덤 둔덕 (드라우그): 반지름 4 의 흙 둔덕 (위는 top) · 앞 돌 문간 (기둥 둘 · 상인방) · 어두운 굴 · 양옆 룬 선돌 · 영혼 등 */
    static void barrow(Blueprint b, Mat m, int seed, String top) {
        b.air(-5, 1, -5, 5, 6, 5);
        disc(4.6, (x, z, d) -> {
            int hh = (int) Math.round((1 - Math.pow(d / 4.9, 2)) * 4.2);
            for (int y = 1; y <= hh; y++) b.set(x, y, z, y == hh ? top : "minecraft:coarse_dirt|minecraft:dirt|minecraft:coarse_dirt");
        });
        // 굴: 앞에서 가운데까지 (너비 1 · 높이 2)
        b.fill(0, 1, 1, 0, 2, 5, "minecraft:air");
        b.fill(-1, 1, 4, -1, 3, 4, "minecraft:mossy_stone_bricks|minecraft:stone_bricks|minecraft:cracked_stone_bricks");
        b.fill(1, 1, 4, 1, 3, 4, "minecraft:mossy_stone_bricks|minecraft:stone_bricks|minecraft:cracked_stone_bricks");
        b.fill(-1, 3, 4, 1, 3, 4, "minecraft:stone_bricks");
        b.set(0, 3, 4, "minecraft:chiseled_stone_bricks");
        b.set(0, 1, 1, "minecraft:soul_lantern[hanging=false]");
        b.set(0, 2, 3, "minecraft:cobweb");
        for (int side = -1; side <= 1; side += 2) {
            b.fill(side * 3, 1, 5, side * 3, 2 + (int) (h(seed, side + 2) * 2), 5, "minecraft:stone|minecraft:andesite|minecraft:cobblestone");
            b.set(side * 3, 1, 6, "minecraft:skeleton_skull[rotation=0]");
        }
    }

    /** 무덤 돌 무리: 묘비 셋 ~ 다섯 (돌벽돌 담 · 깎은 돌) · 꽃 대신 거미줄 · 영혼 등 하나 */
    static void graves(Blueprint b, Mat m, int seed) {
        int n = 3 + (int) (h(seed, 1) * 3);
        for (int i = 0; i < n; i++) {
            int x = -2 + (i % 3) * 2;
            int z = i < 3 ? -1 : 1;
            b.set(x, 0, z + 1, "minecraft:coarse_dirt|minecraft:podzol");
            String stone = h(seed, 10 + i) < 0.5 ? "minecraft:stone_brick_wall" : "minecraft:cobblestone_wall";
            b.set(x, 1, z, h(seed, 20 + i) < 0.35 ? "minecraft:chiseled_stone_bricks" : stone);
            if (h(seed, 30 + i) < 0.3) b.set(x, 2, z, "minecraft:stone_brick_wall");
        }
        b.set(0, 1, 1, "minecraft:cobweb");
        b.set(2, 1, -2, "minecraft:soul_lantern[hanging=false]");
    }

    /** 바위 굴 (짐승): 반지름 3.6 의 바위 둔덕 (stone 섞음) · 앞 굴 입구 (너비 3 · 높이 2) · 입구 뼈 · 위 top (눈 · 모래 · 이끼) */
    static void rockDen(Blueprint b, Mat m, int seed, String top) {
        b.air(-4, 1, -4, 4, 6, 4);
        disc(3.7, (x, z, d) -> {
            int hh = (int) Math.round((1 - Math.pow(d / 4.1, 2)) * 4.6 + (h(seed, x * 7 + z) - 0.5) * 1.4);
            for (int y = 1; y <= hh; y++) b.set(x, y, z, y == hh && top != null ? top : m.stone());
        });
        b.fill(-1, 1, 0, 1, 2, 4, "minecraft:air");
        b.fill(0, 3, 1, 0, 3, 3, "minecraft:air");
        b.set(0, 0, 0, "minecraft:coarse_dirt");
        b.set(-1, 1, 4, "minecraft:bone_block[axis=x]");
        b.set(1, 1, 3, "minecraft:skeleton_skull[rotation=" + (int) (h(seed, 3) * 16) + "]");
        b.set(0, 1, -1, "minecraft:bone_block[axis=z]");
    }

    /** 굴 구멍 (전갈 · 웜 · 굴착자): 반지름 2.6 둔덕 (rim) · 가운데 깊이 3 구멍 · 바닥 거미줄 */
    static void burrow(Blueprint b, Mat m, int seed, String rim) {
        b.air(-3, 1, -3, 3, 3, 3);
        disc(2.7, (x, z, d) -> {
            if (d >= 1.3) {
                int hh = d < 2.1 ? 2 : 1;
                for (int y = 1; y <= hh; y++) b.set(x, y, z, rim);
            } else {
                for (int y = -2; y <= 0; y++) b.set(x, y, z, "minecraft:air");
                b.set(x, -3, z, rim);
            }
        });
        b.set(0, -2, 0, "minecraft:cobweb");
        if (h(seed, 1) < 0.5) b.set(2, 1, -2, "minecraft:bone_block[axis=y]");
    }

    /** 둥지: 반지름 2.6 고리 (ring — 통나무 · 건초 · 대나무 · 뼈) · 안 깔개 (floor) · 알 (egg — 빛나는 개구리불) */
    static void nest(Blueprint b, int seed, String ring, String floor, String egg) {
        b.air(-3, 1, -3, 3, 3, 3);
        disc(2.8, (x, z, d) -> {
            if (d >= 1.8) {
                b.set(x, 1, z, ring);
                if (h(seed, x * 5 + z * 11) < 0.45) b.set(x, 2, z, ring);
            } else b.set(x, 0, z, floor);
        });
        b.set(0, 1, 0, egg);
        b.set(1, 1, 0, egg);
        if (h(seed, 2) < 0.6) b.set(0, 1, -1, egg);
        if (h(seed, 3) < 0.4) b.set(-1, 1, 1, egg);
    }

    /** 긴 집 (바이킹 — 드라우그 · 그렌델): 너비 7 · 길이 11 · 돌 밑단 · 통나무 기둥 · 판자 벽 · 맞배 지붕 · 앞 문 (너비 3). ruined 이면 지붕 · 벽이 군데군데 무너짐 */
    static void longhouse(Blueprint b, Mat m, int seed, boolean ruined) {
        b.air(-5, 1, -6, 5, 9, 6);
        b.fill(-3, 0, -5, 3, 0, 5, m.floor());
        for (int z = -5; z <= 5; z++) {
            for (int x = -3; x <= 3; x++) {
                boolean edge = Math.abs(x) == 3 || Math.abs(z) == 5;
                if (!edge) continue;
                b.set(x, 1, z, m.stone());
                boolean post = (Math.abs(x) == 3 && Math.floorMod(z, 3) == 0) || (Math.abs(z) == 5 && Math.abs(x) == 3);
                for (int y = 2; y <= 3; y++) {
                    if (ruined && !post && h(seed, x * 31 + z * 7 + y) < 0.22) continue;
                    b.set(x, y, z, post ? m.logY() : m.plank());
                }
            }
        }
        // 맞배 지붕: x = ±4 (처마) → 0 (용마루) — 계단 (가운데가 높게)
        for (int z = -6; z <= 6; z++) {
            if (ruined && h(seed, 400 + z) < 0.3 && Math.abs(z) < 5) continue;
            for (int i = 0; i <= 4; i++) {
                int y = 4 + i;
                if (i == 4) {
                    b.set(0, y, z, m.plank());
                    continue;
                }
                b.set(-4 + i, y, z, m.roof() + "[facing=east,half=bottom]");
                b.set(4 - i, y, z, m.roof() + "[facing=west,half=bottom]");
                if (i > 0) {
                    b.set(-4 + i, y - 1, z, m.plank());
                    b.set(4 - i, y - 1, z, m.plank());
                }
            }
        }
        // 박공 (앞뒤 벽 위 세모)
        for (int zz : new int[] {-5, 5}) {
            for (int i = 0; i < 4; i++) for (int x = -3 + i; x <= 3 - i; x++) b.set(x, 4 + i, zz, m.plank());
            // 용마루 끝 뿔 (엇갈린 장대)
            b.set(-1, 8, zz + Integer.signum(zz), m.fence());
            b.set(1, 8, zz + Integer.signum(zz), m.fence());
        }
        // 문 (앞 +z)
        b.fill(-1, 1, 5, 1, 3, 5, "minecraft:air");
        b.set(-2, 4, 6, m.lamp() + "[hanging=true]");
        b.set(2, 4, 6, m.lamp() + "[hanging=true]");
        // 안: 긴 화로 · 의자
        b.fill(0, 0, -3, 0, 0, 2, "minecraft:cobblestone");
        b.set(0, 1, -1, "minecraft:campfire[lit=" + (ruined ? "false" : "true") + ",signal_fire=false]");
        b.fill(-2, 1, -3, -2, 1, 3, m.stairs() + "[facing=east,half=bottom]");
        b.fill(2, 1, -3, 2, 1, 3, m.stairs() + "[facing=west,half=bottom]");
        if (ruined) {
            for (int i = 0; i < 6; i++) b.set(-2 + (int) (h(seed, 600 + i) * 5), 2 + (int) (h(seed, 610 + i) * 2), -4 + (int) (h(seed, 620 + i) * 8), "minecraft:cobweb");
            b.set(-4, 1, 2, m.logZ());
            b.set(-4, 1, 3, m.logZ());
        }
    }

    /** 니세 오두막: 5 × 5 · 하얀 벽 · 통나무 모서리 · 가파른 붉은 지붕 · 돌 굴뚝 (연기) · 창 · 꽃 상자 · 문 (앞) */
    static void gnomeHouse(Blueprint b, Mat m, int seed, String roofColor) {
        String st = "minecraft:" + roofColor + "_wool_stairs";
        String full = "minecraft:" + roofColor + "_wool";
        b.air(-3, 1, -3, 3, 8, 4);
        b.fill(-2, 0, -2, 2, 0, 2, m.floor());
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.abs(x) < 2 && Math.abs(z) < 2) continue;
                boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2;
                for (int y = 1; y <= 2; y++) b.set(x, y, z, corner ? "minecraft:stripped_oak_log[axis=y]" : "minecraft:white_terracotta|minecraft:calcite|minecraft:white_terracotta");
            }
        }
        b.set(-2, 2, 0, "minecraft:glass_pane");
        b.set(2, 2, 0, "minecraft:glass_pane");
        // 지붕: 앞뒤 (z) 로 긴 맞배 — x = ±3 처마에서 0 용마루까지
        for (int z = -3; z <= 3; z++) {
            for (int i = 0; i <= 3; i++) {
                int y = 3 + i;
                if (i == 3) {
                    b.set(0, y, z, full);
                    continue;
                }
                b.set(-3 + i, y, z, st + "[facing=east,half=bottom]");
                b.set(3 - i, y, z, st + "[facing=west,half=bottom]");
                if (i > 0) {
                    b.set(-3 + i, y - 1, z, full);
                    b.set(3 - i, y - 1, z, full);
                }
            }
        }
        for (int zz : new int[] {-2, 2}) for (int i = 0; i < 3; i++) for (int x = -2 + i; x <= 2 - i; x++) if (zz == -2 || x != 0 || i > 0) b.set(x, 3 + i, zz, "minecraft:oak_planks");
        // 문 · 굴뚝 · 꽃 상자
        b.fill(0, 1, 2, 0, 2, 2, "minecraft:air");
        b.set(0, 3, 3, m.lamp() + "[hanging=true]");
        b.fill(1, 1, -2, 1, 6, -2, "minecraft:cobblestone");
        b.set(1, 7, -2, "minecraft:campfire[lit=true,signal_fire=false]");
        b.set(-1, 1, 3, "minecraft:flower_pot");
        b.set(1, 1, 3, h(seed, 1) < 0.5 ? "minecraft:potted_red_mushroom" : "minecraft:potted_poppy");
        b.set(0, 1, 0, "minecraft:red_carpet");
        b.set(-1, 1, -1, "minecraft:barrel[facing=up]");
    }

    /** 초가 (번개 나라 — 갓파 · 카마이타치): 5 × 7 · 짙은 참나무 뼈대 · 흰 벽 · 마루 (발 기둥 위 반 블록) · 대나무 지붕 · 앞 툇마루 */
    static void thatchHut(Blueprint b, Mat m, int seed) {
        b.air(-4, 1, -4, 4, 8, 5);
        for (int x = -2; x <= 2; x++) {
            for (int z = -3; z <= 3; z++) {
                boolean edge = Math.abs(x) == 2 || Math.abs(z) == 3;
                b.set(x, 1, z, (Math.abs(x) == 2 && Math.abs(z) == 3) ? m.logY() : "minecraft:" + "dark_oak_fence");
                b.set(x, 2, z, "minecraft:dark_oak_slab[type=bottom]");
                if (!edge) continue;
                boolean post = Math.abs(x) == 2 && (Math.abs(z) == 3 || z == 0);
                for (int y = 3; y <= 4; y++) b.set(x, y, z, post ? m.logY() : "minecraft:white_terracotta|minecraft:mud_bricks|minecraft:white_terracotta");
            }
        }
        b.fill(-1, 1, -2, 1, 1, 2, "minecraft:air");
        // 툇마루 · 계단
        b.fill(-2, 2, 4, 2, 2, 4, "minecraft:dark_oak_slab[type=bottom]");
        b.set(0, 1, 5, "minecraft:dark_oak_stairs[facing=north,half=bottom]");
        b.fill(0, 3, 3, 0, 4, 3, "minecraft:air");
        // 네모 지붕 (모임 지붕): 처마 한 칸 밖에서 안으로
        for (int i = 0; i <= 3; i++) {
            int y = 5 + i;
            int x0 = -3 + i;
            int x1 = 3 - i;
            int z0 = -4 + i;
            int z1 = 4 - i;
            if (x0 > x1 || z0 > z1) break;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                    if (!edge) {
                        b.set(x, y, z, "minecraft:bamboo_mosaic");
                        continue;
                    }
                    String f = z == z0 ? "south" : z == z1 ? "north" : x == x0 ? "east" : "west";
                    b.set(x, y, z, "minecraft:bamboo_mosaic_stairs[facing=" + f + ",half=bottom]");
                }
            }
        }
        b.set(0, 9, 0, "minecraft:bamboo_mosaic_slab[type=bottom]");
        b.set(-3, 4, 4, m.lamp() + "[hanging=true]");
        b.set(2, 3, 5, "minecraft:barrel[facing=up]");
    }

    /** 떠내려온 나무 그늘막 (바다): 기둥 넷 · 비스듬한 지붕 (판자 계단) · 걸린 다시마 · 그물 (거미줄) */
    static void shelter(Blueprint b, Mat m, int seed) {
        b.air(-3, 1, -2, 3, 5, 2);
        b.fill(-2, 1, -2, -2, 3, -2, "minecraft:stripped_spruce_log[axis=y]");
        b.fill(2, 1, -2, 2, 3, -2, "minecraft:stripped_spruce_log[axis=y]");
        b.fill(-2, 1, 2, -2, 2, 2, "minecraft:stripped_spruce_log[axis=y]");
        b.fill(2, 1, 2, 2, 2, 2, "minecraft:stripped_spruce_log[axis=y]");
        b.fill(-3, 4, -2, 3, 4, -2, "minecraft:spruce_slab[type=bottom]");
        b.fill(-3, 3, -1, 3, 3, 0, "minecraft:spruce_stairs[facing=north,half=top]");
        b.fill(-3, 3, 1, 3, 3, 2, "minecraft:spruce_slab[type=top]");
        b.set(0, 1, -1, "minecraft:dried_kelp_block");
        b.set(-1, 1, -1, "minecraft:barrel[facing=up]");
        b.set(1, 2, 2, "minecraft:cobweb");
        b.set(0, 2, 1, m.lamp() + "[hanging=true]");
    }

    /** 조개 둔덕 (껍데기 괴물): 반지름 3.2 의 뼈 · 흰 테라코타 둥근 껍데기 (나선 줄 — 프리즈머린) · 앞 구멍 · 바다 피클 빛 */
    static void shellMound(Blueprint b, int seed, double r) {
        b.air((int) -r - 1, 1, (int) -r - 1, (int) r + 1, (int) r + 2, (int) r + 1);
        disc(r, (x, z, d) -> {
            int hh = (int) Math.round(Math.sqrt(Math.max(0, r * r - d * d)) * 0.9);
            double ang = Math.atan2(z, x);
            for (int y = 1; y <= Math.max(1, hh); y++) {
                boolean band = Math.floorMod((int) Math.round(ang * 3 / Math.PI + d * 0.9 + y * 0.6), 4) == 0;
                b.set(x, y, z, band ? "minecraft:prismarine" : "minecraft:bone_block[axis=y]|minecraft:white_terracotta|minecraft:calcite");
            }
        });
        b.fill(0, 1, 1, 0, 2, (int) Math.ceil(r), "minecraft:air");
        b.set(0, 1, 0, "minecraft:sea_pickle[pickles=4,waterlogged=false]");
        b.set(-1, 1, (int) Math.ceil(r) + 1, "minecraft:sea_pickle[pickles=3,waterlogged=false]");
    }

    /** 연못 (닉스 · 갓파): 반지름 r 물 (깊이 2) · 이끼 돌 둘레 · 연잎 · 고사리 */
    static void pond(Blueprint b, int seed, double r) {
        int R = (int) Math.ceil(r) + 1;
        b.air(-R, 1, -R, R, 2, R);
        disc(r + 1, (x, z, d) -> {
            if (d <= r) {
                b.set(x, 0, z, "minecraft:water");
                b.set(x, -1, z, d < r - 1 ? "minecraft:water" : "minecraft:mud");
                b.set(x, -2, z, "minecraft:mud");
                if (h(seed, x * 13 + z * 7) < 0.18) b.set(x, 1, z, "minecraft:lily_pad");
            } else {
                b.set(x, 0, z, "minecraft:mossy_cobblestone|minecraft:moss_block|minecraft:mud");
                if (h(seed, x * 3 + z * 17) < 0.3) b.set(x, 1, z, "minecraft:fern");
            }
        });
    }

    /** 수정 첨탑 (공허): 흑요석 · 우는 흑요석 기둥 (높이 h, 아래 굵게) · 자수정 송이 · 끝 막대 · 둘레 깨진 심층암 */
    static void spire(Blueprint b, int seed, int hgt) {
        b.air(-2, 1, -2, 2, hgt + 2, 2);
        for (int y = 1; y <= hgt; y++) {
            double w = (1 - (double) y / (hgt + 1)) * 1.8;
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (Math.hypot(x, z) > w + 0.2) continue;
                    b.set(x, y, z, h(seed, y * 17 + x * 5 + z) < 0.3 ? "minecraft:crying_obsidian" : "minecraft:obsidian");
                }
            }
        }
        b.set(0, hgt + 1, 0, "minecraft:amethyst_cluster[facing=up]");
        for (int[] d : new int[][] {{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
            b.set(d[0], 1, d[1], "minecraft:amethyst_cluster[facing=up]");
            b.set(d[0], 0, d[1], "minecraft:cracked_deepslate_tiles|minecraft:cobbled_deepslate");
        }
        b.set(1, 2, 1, "minecraft:end_rod[facing=up]");
    }

    /** 공허 알주머니: 보라 색유리 반구 (반지름 2) · 안에 끝 막대 · 진주 개구리불 */
    static void pod(Blueprint b, int seed) {
        b.air(-3, 1, -3, 3, 4, 3);
        disc(2.6, (x, z, d) -> {
            int hh = (int) Math.round(Math.sqrt(Math.max(0, 6.5 - d * d)));
            for (int y = 1; y <= hh; y++) {
                boolean shell = Math.hypot(d, y - 0.5) > 1.6;
                b.set(x, y, z, shell ? (h(seed, x * 9 + z + y * 3) < 0.4 ? "minecraft:magenta_stained_glass" : "minecraft:purple_stained_glass") : "minecraft:air");
            }
        });
        b.set(0, 1, 0, "minecraft:pearlescent_froglight");
        b.set(0, 2, 0, "minecraft:end_rod[facing=up]");
    }

    /** 공중 색유리 구슬 (공허 해파리): 높이 hgt 에 반지름 1.6 구슬 · 아래로 늘어진 끝 막대 · 사슬 */
    static void orb(Blueprint b, int seed, int hgt) {
        for (int x = -2; x <= 2; x++) {
            for (int y = -2; y <= 2; y++) {
                for (int z = -2; z <= 2; z++) {
                    double d = Math.sqrt(x * x + y * y + z * z);
                    if (d > 1.9) continue;
                    b.set(x, hgt + y, z, d < 1.0 ? "minecraft:pearlescent_froglight" : "minecraft:purple_stained_glass|minecraft:magenta_stained_glass|minecraft:pink_stained_glass");
                }
            }
        }
        b.fill(0, hgt - 5, 0, 0, hgt - 3, 0, "minecraft:end_rod[facing=down]");
    }

    /** 그림자 비석 (공허 추적자): 2 × 2 검은돌 기둥 (높이 hgt) · 위 영혼 모닥불 · 아래 영혼 흙 */
    static void monolith(Blueprint b, int seed, int hgt) {
        b.air(-2, 1, -2, 3, hgt + 2, 3);
        disc(2.2, (x, z, d) -> b.set(x, 0, z, h(seed, x * 3 + z) < 0.5 ? "minecraft:soul_soil" : "minecraft:soul_sand"));
        b.fill(0, 1, 0, 1, hgt, 1, "minecraft:polished_blackstone_bricks|minecraft:blackstone|minecraft:cracked_polished_blackstone_bricks");
        b.set(0, hgt / 2, 0, "minecraft:chiseled_polished_blackstone");
        b.set(1, hgt / 2 + 1, 1, "minecraft:gilded_blackstone");
        b.fill(0, hgt + 1, 0, 1, hgt + 1, 1, "minecraft:soul_campfire[lit=true,signal_fire=false]");
    }

    /** 검은 갈비뼈 (공허 거수 — 큰 짐승 뼈): 등뼈 (z 줄) · 갈비 다섯 쌍 (흑요석 · 검은돌) · 두개골 */
    static void darkRibs(Blueprint b, int seed) {
        b.air(-5, 1, -5, 5, 8, 7);
        b.fill(0, 7, -4, 0, 7, 4, "minecraft:obsidian");
        for (int z = -4; z <= 4; z += 2) {
            for (int side = -1; side <= 1; side += 2) {
                b.set(side, 7, z, "minecraft:polished_blackstone");
                b.set(side * 2, 6, z, "minecraft:polished_blackstone");
                b.set(side * 3, 5, z, "minecraft:polished_blackstone");
                b.fill(side * 4, 1, z, side * 4, 4, z, "minecraft:obsidian|minecraft:crying_obsidian|minecraft:obsidian");
            }
        }
        b.fill(-1, 1, 5, 1, 3, 6, "minecraft:obsidian");
        b.set(-1, 2, 7, "minecraft:crying_obsidian");
        b.set(1, 2, 7, "minecraft:crying_obsidian");
        b.set(0, 1, 0, "minecraft:amethyst_cluster[facing=up]");
    }

    /** 뼈 갈비 (굴론 · 짐승 잔해): 등뼈 · 갈비 셋 쌍 · 두개골 */
    static void ribcage(Blueprint b, int seed) {
        b.air(-3, 1, -3, 3, 5, 4);
        b.fill(0, 4, -2, 0, 4, 2, "minecraft:bone_block[axis=z]");
        for (int z = -2; z <= 2; z += 2) {
            for (int side = -1; side <= 1; side += 2) {
                b.set(side, 4, z, "minecraft:bone_block[axis=x]");
                b.fill(side * 2, 1, z, side * 2, 3, z, "minecraft:bone_block[axis=y]");
            }
        }
        b.set(0, 1, 3, "minecraft:bone_block[axis=y]");
        b.set(0, 2, 3, "minecraft:skeleton_skull[rotation=0]");
    }

    /** 얼음 가시 (서리 거인): 굳은 얼음 기둥 (높이 hgt — 아래 굵게) · 꼭대기 얼음 */
    static void iceSpike(Blueprint b, int seed, int hgt) {
        for (int y = 1; y <= hgt; y++) {
            double w = (1 - (double) y / (hgt + 1)) * 1.6;
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (Math.hypot(x, z) <= w + 0.15) b.set(x, y, z, y >= hgt - 1 ? "minecraft:ice" : "minecraft:packed_ice");
        }
        b.set(1, 1, 1, "minecraft:snow_block");
        b.set(-1, 1, -1, "minecraft:packed_ice");
    }

    /** 큰 가죽 천막 (서리 거인 우두머리): 너비 9 · 길이 11 의 양털 계단 천막 · 통나무 장대 · 매머드 뼈 (뼈 블록) 기둥 */
    static void bigTent(Blueprint b, Mat m, int seed, String color) {
        String st = "minecraft:" + color + "_wool_stairs";
        String wool = "minecraft:" + color + "_wool";
        b.air(-5, 1, -6, 5, 8, 6);
        b.fill(-4, 0, -5, 4, 0, 5, m.floor());
        for (int z = -5; z <= 5; z++) {
            for (int i = 0; i <= 4; i++) {
                int y = 1 + i;
                if (i == 4) {
                    b.set(0, y, z, wool);
                    continue;
                }
                b.set(-4 + i, y, z, st + "[facing=east,half=bottom]");
                b.set(4 - i, y, z, st + "[facing=west,half=bottom]");
            }
        }
        for (int i = 0; i < 4; i++) for (int x = -3 + i; x <= 3 - i; x++) b.set(x, 1 + i, -5, wool);
        b.fill(-1, 1, 5, 1, 3, 5, "minecraft:air");
        b.set(0, 4, 5, wool);
        for (int z : new int[] {-5, 5}) {
            b.set(-1, 6, z, m.fence());
            b.set(1, 6, z, m.fence());
            b.set(-2, 7, z, m.fence());
            b.set(2, 7, z, m.fence());
        }
        b.fill(-4, 1, 6, -4, 3, 6, "minecraft:bone_block[axis=y]");
        b.fill(4, 1, 6, 4, 3, 6, "minecraft:bone_block[axis=y]");
        b.set(-3, 4, 6, "minecraft:bone_block[axis=x]");
        b.set(3, 4, 6, "minecraft:bone_block[axis=x]");
        b.fill(-1, 1, -3, 1, 1, -1, "minecraft:" + color + "_carpet");
        b.set(0, 1, 0, "minecraft:campfire[lit=true,signal_fire=false]");
    }

    /** 무너진 헛간 (허수아비 밭): 5 × 7 붉은 판자 벽 (군데군데 빠짐) · 반쯤 무너진 맞배 지붕 · 건초 · 거미줄 */
    static void ruinedBarn(Blueprint b, Mat m, int seed) {
        b.air(-4, 1, -4, 4, 7, 4);
        b.fill(-2, 0, -3, 2, 0, 3, "minecraft:coarse_dirt|minecraft:dirt");
        for (int x = -2; x <= 2; x++) {
            for (int z = -3; z <= 3; z++) {
                if (Math.abs(x) < 2 && Math.abs(z) < 3) continue;
                boolean post = Math.abs(x) == 2 && Math.abs(z) == 3;
                for (int y = 1; y <= 3; y++) {
                    if (!post && h(seed, x * 7 + z * 13 + y) < 0.25) continue;
                    b.set(x, y, z, post ? "minecraft:dark_oak_log[axis=y]" : "minecraft:mangrove_planks|minecraft:mangrove_planks|minecraft:spruce_planks");
                }
            }
        }
        for (int z = -4; z <= 4; z++) {
            if (z > 0 && h(seed, 200 + z) < 0.55) continue;
            for (int i = 0; i <= 2; i++) {
                b.set(-3 + i, 4 + i, z, "minecraft:dark_oak_stairs[facing=east,half=bottom]");
                b.set(3 - i, 4 + i, z, "minecraft:dark_oak_stairs[facing=west,half=bottom]");
            }
            b.set(0, 7, z, "minecraft:dark_oak_slab[type=bottom]");
        }
        b.fill(-1, 1, 3, 1, 3, 3, "minecraft:air");
        b.fill(-1, 1, -2, 1, 1, -1, "minecraft:hay_block[axis=x]");
        b.set(0, 2, -2, "minecraft:hay_block[axis=y]");
        b.set(1, 3, 0, "minecraft:cobweb");
        b.set(-1, 3, 1, "minecraft:cobweb");
    }

    /** 건초 더미 (3 × 3 · 2단) · 꼭대기 하나 · 기댄 쇠스랑 (울타리) */
    static void haystack(Blueprint b, int seed) {
        b.fill(-1, 1, -1, 1, 1, 1, "minecraft:hay_block[axis=y]");
        b.fill(-1, 2, -1, 0, 2, 0, "minecraft:hay_block[axis=x]");
        b.set(0, 3, 0, "minecraft:hay_block[axis=y]");
        b.set(2, 1, 0, "minecraft:oak_fence");
    }

    /** 시든 밭: 5 × 5 고랑 (거친 흙 · 흙) · 죽은 덤불 · 시든 밀 대신 마른 풀 · 호박 하나 */
    static void deadField(Blueprint b, int seed) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                b.set(x, 0, z, Math.floorMod(x, 2) == 0 ? "minecraft:coarse_dirt" : "minecraft:rooted_dirt");
                if (Math.floorMod(x, 2) == 0 && h(seed, x * 5 + z) < 0.55) b.set(x, 1, z, "minecraft:dead_bush");
            }
        }
        b.set(1, 1, -1, h(seed, 1) < 0.5 ? "minecraft:carved_pumpkin[facing=south]" : "minecraft:pumpkin");
    }

    /** 진흙 웅덩이 (멧돼지): 반지름 r 진흙 (한 칸 낮게) · 거친 흙 · 뿌리 흙 테 */
    static void wallow(Blueprint b, int seed, double r) {
        disc(r + 1, (x, z, d) -> {
            if (d <= r) {
                b.set(x, 0, z, "minecraft:air");
                b.set(x, -1, z, "minecraft:mud");
            } else b.set(x, 0, z, "minecraft:coarse_dirt|minecraft:rooted_dirt|minecraft:mud");
        });
    }

    /** 뿌리째 뽑힌 그루터기: 통나무 · 뿌리 흙 · 맹그로브 뿌리 · 거친 흙 */
    static void stump(Blueprint b, int seed) {
        b.set(0, 1, 0, "minecraft:oak_log[axis=y]");
        if (h(seed, 1) < 0.5) b.set(0, 2, 0, "minecraft:oak_log[axis=y]");
        b.set(1, 1, 0, "minecraft:mangrove_roots");
        b.set(-1, 1, 1, "minecraft:mangrove_roots");
        b.set(0, 1, -1, "minecraft:rooted_dirt");
        b.set(2, 1, 1, "minecraft:oak_log[axis=x]");
        b.set(3, 1, 1, "minecraft:oak_log[axis=x]");
    }

    /** 무너진 우리 (멧돼지): 4 × 4 부서진 울타리 · 건초 · 엎어진 여물통 (덫문) */
    static void brokenPen(Blueprint b, int seed) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.abs(x) < 2 && Math.abs(z) < 2) continue;
                if (h(seed, x * 11 + z * 3) < 0.35) continue;
                b.set(x, 1, z, "minecraft:oak_fence");
            }
        }
        b.set(0, 1, 0, "minecraft:hay_block[axis=x]");
        b.set(-1, 1, 1, "minecraft:composter");
        b.set(1, 1, -1, "minecraft:oak_trapdoor[facing=north,half=bottom,open=false]");
    }

    /** 사암 첨탑 (전갈 둥지 담 · 집 사이): 높이 hgt 의 울퉁불퉁한 사암 기둥 */
    static void sandSpire(Blueprint b, int seed, int hgt) {
        for (int y = 1; y <= hgt; y++) {
            double w = (1 - (double) y / (hgt + 2)) * 1.5 + 0.2;
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (Math.hypot(x + (h(seed, y) - 0.5) * 0.6, z) > w + 0.2) continue;
                    String band = switch (Math.floorMod(y + seed, 5)) {
                        case 0 -> "minecraft:orange_terracotta";
                        case 1 -> "minecraft:sandstone|minecraft:smooth_sandstone";
                        case 2 -> "minecraft:terracotta";
                        case 3 -> "minecraft:white_terracotta";
                        default -> "minecraft:brown_terracotta|minecraft:terracotta";
                    };
                    b.set(x, y, z, band);
                }
            }
        }
    }

    /** 이끼 선돌 사당 (닉스): 이끼 돌 셋 · 가운데 빛 돌 (바다 등불을 이끼 돌로 감쌈) · 고사리 */
    static void mossShrine(Blueprint b, int seed) {
        b.fill(-1, 1, -1, 1, 1, 1, "minecraft:mossy_cobblestone|minecraft:moss_block");
        b.set(0, 2, 0, "minecraft:sea_lantern");
        b.set(0, 3, 0, "minecraft:mossy_cobblestone_slab[type=bottom]");
        b.fill(-2, 1, 0, -2, 3, 0, "minecraft:mossy_stone_bricks");
        b.fill(2, 1, 0, 2, 2, 0, "minecraft:mossy_stone_bricks");
        b.set(0, 1, 2, "minecraft:fern");
        b.set(1, 1, -2, "minecraft:large_fern[half=lower]");
        b.set(1, 2, -2, "minecraft:large_fern[half=upper]");
    }

    /** 벼락 맞은 사당 (라이주): 짙은 참나무 뼈대 · 반쯤 무너진 지붕 · 그을린 바닥 · 피뢰침 · 구리 등 (켜짐) */
    static void scorchedShrine(Blueprint b, int seed) {
        b.air(-3, 1, -3, 3, 7, 3);
        b.fill(-2, 0, -2, 2, 0, 2, "minecraft:blackstone|minecraft:basalt[axis=y]|minecraft:coarse_dirt");
        for (int[] p : new int[][] {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) b.fill(p[0], 1, p[1], p[0], 3 + (int) (h(seed, p[0] + p[1] * 3) * 2), p[1], "minecraft:stripped_dark_oak_log[axis=y]");
        b.fill(-3, 4, -3, 3, 4, 3, "minecraft:dark_oak_slab[type=bottom]");
        b.fill(-1, 4, -1, 1, 4, 1, "minecraft:air");
        b.fill(-3, 4, 1, 3, 4, 3, "minecraft:air");
        b.set(0, 1, -1, "minecraft:waxed_copper_bulb[lit=true]");
        b.set(0, 2, -1, "minecraft:lightning_rod[facing=up]");
        b.set(1, 1, 1, "minecraft:blackstone_slab[type=bottom]");
    }

    /** 대나무 숲 덩이 (카마이타치): 대나무 블록 기둥 (높이 제각각 — 몇은 베인 듯 낮게) · 대나무 울타리 */
    static void bambooClump(Blueprint b, int seed) {
        for (int i = 0; i < 7; i++) {
            int x = -2 + (int) (h(seed, i) * 5);
            int z = -2 + (int) (h(seed, 10 + i) * 5);
            int hh = h(seed, 20 + i) < 0.35 ? 2 : 4 + (int) (h(seed, 30 + i) * 5);
            b.fill(x, 1, z, x, hh, z, "minecraft:bamboo_block[axis=y]");
            if (hh > 3) b.set(x, hh + 1, z, "minecraft:bamboo_fence");
            else b.set(x, hh + 1, z, "minecraft:stripped_bamboo_block[axis=x]");
        }
    }

    /** 족제비 굴 (카마이타치): 뿌리 밑 작은 굴 — 흙 둔덕 · 그루터기 · 굴 입구 */
    static void weaselDen(Blueprint b, Mat m, int seed) {
        b.air(-3, 1, -3, 3, 4, 3);
        disc(2.6, (x, z, d) -> {
            int hh = d < 1.6 ? 2 : 1;
            for (int y = 1; y <= hh; y++) b.set(x, y, z, "minecraft:rooted_dirt|minecraft:coarse_dirt|minecraft:moss_block");
        });
        b.fill(0, 1, 0, 0, 1, 3, "minecraft:air");
        b.fill(-1, 2, 0, 1, 3, 0, "minecraft:dark_oak_log[axis=y]");
        b.set(0, 4, 0, "minecraft:dark_oak_log[axis=y]");
        b.set(1, 1, 2, "minecraft:mangrove_roots");
        b.set(-1, 1, 2, "minecraft:bamboo_fence");
    }

    /** 떠 있는 바위 (부유 가오리 · 섬): 높이 hgt 에 반지름 r 의 납작한 바위 (위 이끼 · 칼사이트, 아래 자수정 · 응회암) · 아래로 매달린 자수정 */
    static void floatRock(Blueprint b, int seed, int hgt, double r) {
        int R = (int) Math.ceil(r);
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                double d = Math.hypot(x, z);
                if (d > r) continue;
                int down = (int) Math.round((1 - d / (r + 0.5)) * r * 0.9 + h(seed, x * 7 + z) * 1.2);
                for (int y = -down; y <= 0; y++) b.set(x, hgt + y, z, y == 0 ? "minecraft:moss_block|minecraft:calcite|minecraft:moss_block" : "minecraft:tuff|minecraft:calcite|minecraft:polished_tuff|minecraft:tuff");
                if (h(seed, 50 + x * 3 + z) < 0.12) b.set(x, hgt + 1, z, "minecraft:amethyst_cluster[facing=up]");
                if (d < r * 0.5 && h(seed, 80 + x + z * 9) < 0.35) b.set(x, hgt - down - 1, z, "minecraft:amethyst_cluster[facing=down]");
            }
        }
        b.set(0, hgt + 1, 0, h(seed, 3) < 0.5 ? "minecraft:flowering_azalea" : "minecraft:azalea");
    }

    /** 대장간 (무게 골렘): 돌 단 · 모루 · 용광로 · 대장장이 탁자 · 솥 · 매달린 사슬 · 돌 덩이 */
    static void forge(Blueprint b, int seed) {
        b.air(-3, 1, -2, 3, 5, 2);
        b.fill(-3, 0, -2, 3, 0, 2, "minecraft:polished_tuff|minecraft:tuff_bricks");
        b.set(-2, 1, -1, "minecraft:blast_furnace[facing=south,lit=true]");
        b.set(-1, 1, -1, "minecraft:smithing_table");
        b.set(1, 1, 0, "minecraft:anvil[facing=east]");
        b.set(2, 1, -1, "minecraft:cauldron");
        b.fill(-3, 1, -2, -3, 4, -2, "minecraft:polished_tuff");
        b.fill(3, 1, -2, 3, 4, -2, "minecraft:polished_tuff");
        b.fill(-3, 5, -2, 3, 5, -2, "minecraft:tuff_brick_slab[type=bottom]");
        b.set(0, 4, -2, "minecraft:iron_chain[axis=y]");
        b.set(0, 3, -2, "minecraft:iron_chain[axis=y]");
        b.set(0, 2, -2, "minecraft:heavy_core");
        b.set(2, 1, 1, "minecraft:polished_andesite");
        b.set(2, 2, 1, "minecraft:polished_andesite_slab[type=bottom]");
    }

    /** 부서진 골렘 (무게 골렘 우두머리 자리): 쓰러진 큰 돌 몸 (머리 · 몸통 · 팔 둘) · 눈 (초록 개구리불) · 금 (깨진 돌) */
    static void golemWreck(Blueprint b, int seed) {
        b.air(-5, 1, -5, 5, 5, 5);
        // 몸통 (누움): 5 × 3 × 4
        b.fill(-2, 1, -2, 2, 3, 1, "minecraft:polished_andesite|minecraft:polished_tuff|minecraft:cracked_stone_bricks");
        b.set(0, 3, -1, "minecraft:chiseled_tuff");
        // 머리 (몸통 앞으로 굴러 떨어짐)
        b.fill(-1, 1, 3, 1, 3, 5, "minecraft:polished_andesite");
        b.set(-1, 2, 5, "minecraft:verdant_froglight");
        b.set(1, 2, 5, "minecraft:verdant_froglight");
        b.set(0, 3, 4, "minecraft:cracked_stone_bricks");
        // 팔 (옆에 놓임)
        b.fill(-5, 1, -3, -4, 2, 1, "minecraft:polished_andesite|minecraft:andesite");
        b.fill(4, 1, -1, 5, 2, 3, "minecraft:polished_andesite|minecraft:andesite");
        b.set(5, 3, 3, "minecraft:iron_chain[axis=y]");
        b.set(-4, 3, -3, "minecraft:moss_carpet");
    }

    /** 돌이 된 모험가 (바실리스크): 받침 · 다리 · 몸 · 머리 · 팔 (자세마다) · 칼 (쇠 창살) */
    static void statue(Blueprint b, int seed) {
        b.set(0, 1, 0, "minecraft:polished_andesite");
        b.set(0, 2, 0, "minecraft:stone_brick_wall");
        b.set(0, 3, 0, "minecraft:stone");
        b.set(0, 4, 0, "minecraft:chiseled_stone_bricks");
        int pose = (int) (h(seed, 1) * 3);
        if (pose == 0) {
            b.set(1, 3, 0, "minecraft:stone_brick_wall");
            b.set(1, 4, 0, "minecraft:iron_bars");
            b.set(1, 5, 0, "minecraft:iron_bars");
            b.set(-1, 3, 0, "minecraft:stone_button[face=wall,facing=west,powered=false]");
        } else if (pose == 1) {
            b.set(-1, 3, 0, "minecraft:stone_brick_wall");
            b.set(1, 3, 0, "minecraft:stone_brick_wall");
            b.set(0, 3, 1, "minecraft:stone_slab[type=top]");
        } else {
            b.set(0, 3, 1, "minecraft:stone_brick_wall");
            b.set(0, 4, 1, "minecraft:stone_button[face=floor,facing=south,powered=false]");
            b.set(1, 2, 0, "minecraft:cracked_stone_bricks");
        }
        b.set(1, 1, 1, "minecraft:cobblestone_slab[type=bottom]");
        b.set(-1, 1, -1, "minecraft:moss_carpet");
    }

    /** 깨진 돌 무더기 */
    static void rubble(Blueprint b, int seed) {
        b.set(0, 1, 0, "minecraft:cracked_stone_bricks");
        b.set(1, 1, 0, "minecraft:stone_brick_slab[type=bottom]");
        b.set(0, 1, 1, "minecraft:mossy_cobblestone_slab[type=bottom]");
        if (h(seed, 1) < 0.5) b.set(0, 2, 0, "minecraft:stone_brick_stairs[facing=north,half=bottom]");
    }

    /** 다시마 · 해초 더미 · 바다 피클 */
    static void kelpPile(Blueprint b, int seed) {
        b.set(0, 1, 0, "minecraft:dried_kelp_block");
        b.set(1, 1, 0, "minecraft:dried_kelp_block");
        b.set(0, 2, 0, "minecraft:dried_kelp_block");
        b.set(-1, 1, 1, "minecraft:sea_pickle[pickles=3,waterlogged=false]");
    }

    /** 죽은 산호 바위 */
    static void coralRock(Blueprint b, int seed) {
        b.set(0, 1, 0, "minecraft:dead_brain_coral_block|minecraft:dead_tube_coral_block");
        b.set(1, 1, 0, "minecraft:dead_horn_coral_block|minecraft:dead_bubble_coral_block");
        b.set(0, 2, 0, "minecraft:dead_fire_coral_block|minecraft:dead_brain_coral_block");
        b.set(0, 1, 1, "minecraft:dead_tube_coral_fan[waterlogged=false]");
    }

    /** 그을린 나무 (라이주): 벗긴 짙은 참나무 줄기 · 부러진 가지 · 바닥 현무암 */
    static void deadTree(Blueprint b, int seed, String log) {
        int hh = 4 + (int) (h(seed, 1) * 3);
        b.fill(0, 1, 0, 0, hh, 0, log);
        b.set(1, hh - 1, 0, "minecraft:" + (log.contains("dark_oak") ? "dark_oak" : "spruce") + "_fence");
        b.set(-1, hh - 2, 0, "minecraft:" + (log.contains("dark_oak") ? "dark_oak" : "spruce") + "_fence");
        b.set(0, hh - 1, 1, "minecraft:" + (log.contains("dark_oak") ? "dark_oak" : "spruce") + "_fence");
        b.set(0, 0, 0, "minecraft:coarse_dirt");
    }

    /** 고드름 · 눈 더미 (서리) */
    static void snowDrift(Blueprint b, int seed) {
        b.fill(-1, 1, 0, 1, 1, 0, "minecraft:snow_block");
        b.set(0, 2, 0, "minecraft:snow_block");
        b.set(0, 1, 1, "minecraft:snow[layers=4]");
        b.set(2, 1, 0, "minecraft:snow[layers=2]");
    }

    /** 구리 등 말뚝 (번개 나라): 돌 등 (석등) */
    static void stoneLantern(Blueprint b, int seed) {
        FieldNations.stoneLantern(b);
    }

    /** 공허 수정 송이 무리 (작은 것) */
    static void crystals(Blueprint b, int seed) {
        b.set(0, 1, 0, "minecraft:amethyst_block");
        b.set(0, 2, 0, "minecraft:amethyst_cluster[facing=up]");
        b.set(1, 1, 0, "minecraft:large_amethyst_bud[facing=up]");
        b.set(0, 1, 1, "minecraft:medium_amethyst_bud[facing=up]");
        b.set(-1, 0, 0, "minecraft:crying_obsidian");
    }

    /** 룬 선돌: 높이 2 ~ 3 돌 · 깎은 돌 · (영혼) 등 */
    static void runeStone(Blueprint b, int seed, String stone, String rune, String lamp) {
        int hh = 2 + (int) (h(seed, 1) * 2);
        b.fill(0, 1, 0, 0, hh, 0, stone);
        b.set(0, hh, 0, rune);
        if (lamp != null) b.set(1, 1, 0, lamp);
    }

    /** 호박 (하나 · 둘 — 몇은 깎은 얼굴) */
    static void pumpkins(Blueprint b, int seed) {
        b.set(0, 1, 0, h(seed, 1) < 0.5 ? "minecraft:carved_pumpkin[facing=south]" : "minecraft:pumpkin");
        if (h(seed, 2) < 0.6) b.set(1, 1, 0, "minecraft:pumpkin");
        if (h(seed, 3) < 0.3) b.set(0, 1, 1, "minecraft:jack_o_lantern[facing=south]");
    }

    /** 작은 허수아비 */
    static void scarecrow(Blueprint b, int seed) {
        FieldCamps.scarecrow(b);
    }

    /** 텃밭 (니세): 젖은 밭 3 × 3 · 당근 · 비트 · 울타리 한쪽 */
    static void garden(Blueprint b, int seed) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                b.set(x, 0, z, "minecraft:farmland[moisture=7]");
                b.set(x, 1, z, (x + z) % 2 == 0 ? "minecraft:carrots[age=7]" : "minecraft:beetroots[age=3]");
            }
        }
        b.fill(-2, 1, -1, -2, 1, 1, "minecraft:oak_fence");
    }

    /** 버섯 (붉은 · 갈색) · 고사리 */
    static void mushrooms(Blueprint b, int seed) {
        b.set(0, 0, 0, "minecraft:podzol");
        b.set(0, 1, 0, h(seed, 1) < 0.6 ? "minecraft:red_mushroom" : "minecraft:brown_mushroom");
        b.set(1, 0, 0, "minecraft:podzol");
        b.set(1, 1, 0, "minecraft:fern");
    }

    /** 고사리 덤불 */
    static void ferns(Blueprint b, int seed) {
        b.set(0, 1, 0, "minecraft:fern");
        b.set(1, 1, 0, "minecraft:fern");
        b.set(0, 1, 1, h(seed, 1) < 0.5 ? "minecraft:fern" : "minecraft:moss_carpet");
        b.set(0, 0, 0, "minecraft:moss_block");
    }

    /** 끈적한 꿀 (웜 유충의 점액) */
    static void goo(Blueprint b, int seed) {
        b.set(0, 1, 0, "minecraft:honey_block");
        if (h(seed, 1) < 0.6) b.set(1, 1, 0, "minecraft:honey_block");
        b.set(0, 0, 1, "minecraft:honeycomb_block");
    }

    /** 죽은 덤불 무리 */
    static void deadBushes(Blueprint b, int seed) {
        b.set(0, 1, 0, "minecraft:dead_bush");
        b.set(1, 1, 1, "minecraft:dead_bush");
        if (h(seed, 1) < 0.5) b.set(-1, 1, 0, "minecraft:dead_bush");
    }

    /** 거미줄 */
    static void cobweb(Blueprint b, int seed) {
        b.set(0, 1, 0, "minecraft:cobweb");
        if (h(seed, 1) < 0.4) b.set(1, 1, 0, "minecraft:cobweb");
    }

    /** 바다 피클 무리 (빛) */
    static void pickles(Blueprint b, int seed) {
        b.set(0, 1, 0, "minecraft:sea_pickle[pickles=" + (2 + (int) (h(seed, 1) * 3)) + ",waterlogged=false]");
        b.set(1, 1, 0, "minecraft:sea_pickle[pickles=2,waterlogged=false]");
    }

    /** 그을린 땅 (라이주): 현무암 · 검은돌 얼룩 (평평 — 밟고 지나감) */
    static void scorch(Blueprint b, int seed) {
        disc(1.6, (x, z, d) -> b.set(x, 0, z, h(seed, x * 5 + z) < 0.5 ? "minecraft:blackstone" : "minecraft:basalt[axis=y]"));
    }

    /** 베어 낸 대나무 더미 */
    static void cutBamboo(Blueprint b, int seed) {
        b.fill(-1, 1, 0, 1, 1, 0, "minecraft:stripped_bamboo_block[axis=x]");
        b.set(0, 2, 0, "minecraft:bamboo_block[axis=x]");
        b.set(2, 1, 0, "minecraft:bamboo_fence");
    }

    /** 다듬은 돌 덩이 (무게 골렘): 광택 안산암 · 응회암 벽돌 덩이 */
    static void stoneCubes(Blueprint b, int seed) {
        b.set(0, 1, 0, "minecraft:polished_andesite");
        b.set(1, 1, 0, "minecraft:tuff_bricks");
        b.set(0, 2, 0, "minecraft:polished_andesite_slab[type=bottom]");
        if (h(seed, 1) < 0.5) b.set(0, 1, 1, "minecraft:polished_tuff");
    }

    /** 진달래 덤불 */
    static void azalea(Blueprint b, int seed) {
        b.set(0, 1, 0, h(seed, 1) < 0.5 ? "minecraft:flowering_azalea" : "minecraft:azalea");
        b.set(0, 0, 0, "minecraft:moss_block");
    }

    /** 뼈 말뚝 (광장 둘레 — 뼈 기둥 · 해골) */
    static void bonePost(Blueprint b, int seed) {
        b.set(0, 1, 0, "minecraft:bone_block[axis=y]");
        b.set(0, 2, 0, "minecraft:bone_block[axis=y]");
        b.set(0, 3, 0, "minecraft:skeleton_skull[rotation=" + Math.floorMod(seed, 16) + "]");
    }

    /** 잭오랜턴 말뚝 */
    static void lanternPost(Blueprint b, int seed) {
        b.set(0, 1, 0, "minecraft:dark_oak_fence");
        b.set(0, 2, 0, "minecraft:dark_oak_fence");
        b.set(0, 3, 0, "minecraft:jack_o_lantern[facing=south]");
    }

    /** 공허 금 간 바닥 (구멍 없이): 깨진 심층암 · 우는 흑요석 줄 */
    static void crack(Blueprint b, int seed) {
        for (int i = -3; i <= 3; i++) {
            int x = i;
            int z = (int) Math.round(Math.sin(i * 0.9 + h(seed, 1) * 6) * 1.2);
            b.set(x, 0, z, Math.abs(i) < 2 ? "minecraft:crying_obsidian" : "minecraft:cracked_deepslate_tiles");
        }
        b.set(0, 1, 0, "minecraft:end_rod[facing=up]");
    }
}
