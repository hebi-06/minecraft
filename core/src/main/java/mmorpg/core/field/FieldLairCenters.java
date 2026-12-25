package mmorpg.core.field;

import mmorpg.core.field.FieldLairs.Mat;

/**
 * 2026-12-25 사냥터 부락 · 보금자리의 가운데 (광장 한가운데 상징 — 멀리서도 그 무리의 터인 줄 알게) 와 문. 설계 좌표 (0 = 땅 높이), 가운데 것은 반지름 5 안.
 */
final class FieldLairCenters {
    private FieldLairCenters() {}

    static double h(int seed, int i) {
        return FieldBurg.h(seed, i, 9900 + i);
    }

    /** 룬 돌 고리 (드라우그): 선돌 여덟 (반지름 4.5 · 높이 3 ~ 4) · 가운데 돌 화로의 영혼 불 · 영혼 등 */
    static void runeCircle(Blueprint b, int seed) {
        b.air(-5, 1, -5, 5, 5, 5);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8;
            int x = (int) Math.round(Math.cos(a) * 4.5);
            int z = (int) Math.round(Math.sin(a) * 4.5);
            int hh = 3 + (int) (h(seed, i) * 2);
            b.fill(x, 1, z, x, hh, z, "minecraft:stone|minecraft:andesite|minecraft:mossy_cobblestone");
            b.set(x, hh - 1, z, "minecraft:chiseled_stone_bricks");
        }
        for (int[] p : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, 1}, {-1, 1}, {1, -1}}) b.set(p[0], 1, p[1], "minecraft:stone_brick_wall");
        b.set(0, 0, 0, "minecraft:soul_soil");
        b.set(0, 1, 0, "minecraft:soul_campfire[lit=true,signal_fire=false]");
        b.set(2, 1, 2, "minecraft:soul_lantern[hanging=false]");
        b.set(-2, 1, -2, "minecraft:soul_lantern[hanging=false]");
    }

    /** 거인의 검 (서리 거인): 땅에 꽂힌 큰 검 (쇠 날 높이 8 · 가드 · 손잡이 · 머리) · 둘레 깨진 땅 · 얼음 */
    static void giantSword(Blueprint b, int seed) {
        b.air(-3, 1, -3, 3, 14, 3);
        b.fill(0, 1, 0, 0, 8, 0, "minecraft:iron_block");
        b.set(0, 1, 1, "minecraft:iron_block");
        b.set(0, 2, 1, "minecraft:iron_block");
        b.fill(0, 3, -1, 0, 7, -1, "minecraft:iron_block");
        b.set(0, 8, -1, "minecraft:light_gray_concrete");
        b.fill(-3, 9, 0, 3, 9, 0, "minecraft:polished_deepslate");
        b.set(-3, 9, 0, "minecraft:gold_block");
        b.set(3, 9, 0, "minecraft:gold_block");
        b.fill(0, 10, 0, 0, 12, 0, "minecraft:dark_oak_log[axis=y]");
        b.set(0, 13, 0, "minecraft:gold_block");
        b.set(0, 9, 1, "minecraft:blue_ice");
        b.set(0, 9, -1, "minecraft:blue_ice");
        for (int[] p : new int[][] {{-2, 1}, {2, -1}, {1, 2}, {-1, -2}, {2, 2}}) b.set(p[0], 0, p[1], "minecraft:packed_ice|minecraft:cobblestone|minecraft:gravel");
        b.set(-2, 1, 2, "minecraft:packed_ice");
        b.set(2, 1, -2, "minecraft:snow_block");
    }

    /** 우두머리 바위 (서리 늑대): 반지름 2.6 · 높이 3 의 바위 · 위 눈 · 늑대 두개골 (해골) · 둘레 뼈 */
    static void alphaRock(Blueprint b, int seed) {
        b.air(-4, 1, -4, 4, 5, 4);
        FieldLairParts.disc(2.7, (x, z, d) -> {
            int hh = (int) Math.round((1 - d / 3.3) * 3.6 + 0.6);
            for (int y = 1; y <= hh; y++) b.set(x, y, z, y == hh ? "minecraft:snow_block" : "minecraft:stone|minecraft:andesite|minecraft:cobblestone");
        });
        b.set(0, 5, 0, "minecraft:skeleton_skull[rotation=8]");
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2 * i / 6 + 0.3;
            b.set((int) Math.round(Math.cos(a) * 3.6), 1, (int) Math.round(Math.sin(a) * 3.6), i % 2 == 0 ? "minecraft:bone_block[axis=x]" : "minecraft:bone_block[axis=z]");
        }
    }

    /** 큰 허수아비 (허수아비 밭): 높이 9 기둥 · 건초 몸 · 팔 (울타리 · 건초) · 잭오랜턴 머리 · 해진 천 (검은 양털) · 발밑 짚 */
    static void bigScarecrow(Blueprint b, int seed) {
        b.air(-4, 1, -2, 4, 11, 2);
        b.fill(0, 1, 0, 0, 5, 0, "minecraft:dark_oak_log[axis=y]");
        b.fill(0, 6, 0, 0, 8, 0, "minecraft:hay_block[axis=y]");
        b.set(0, 9, 0, "minecraft:jack_o_lantern[facing=south]");
        b.set(0, 10, 0, "minecraft:dark_oak_slab[type=bottom]");
        b.fill(-4, 7, 0, 4, 7, 0, "minecraft:dark_oak_fence");
        b.set(-3, 6, 0, "minecraft:black_wool");
        b.set(3, 6, 0, "minecraft:black_wool");
        b.set(-2, 6, 0, "minecraft:brown_wool");
        b.set(2, 6, 0, "minecraft:brown_wool");
        b.set(-4, 8, 0, "minecraft:black_carpet");
        b.set(4, 8, 0, "minecraft:black_carpet");
        b.fill(-1, 1, -1, 1, 1, 1, "minecraft:hay_block[axis=y]");
        b.set(0, 1, 0, "minecraft:dark_oak_log[axis=y]");
        b.set(2, 1, 1, "minecraft:carved_pumpkin[facing=south]");
        b.set(-2, 1, -1, "minecraft:jack_o_lantern[facing=north]");
    }

    /** 큰 뼈 더미 (굴론): 반지름 2.6 의 뼈 블록 둔덕 · 해골 · 거미줄 */
    static void bonePile(Blueprint b, int seed) {
        b.air(-3, 1, -3, 3, 5, 3);
        String[] ax = {"x", "y", "z"};
        FieldLairParts.disc(2.7, (x, z, d) -> {
            int hh = (int) Math.round((1 - d / 3.2) * 3 + 0.5);
            for (int y = 1; y <= hh; y++) b.set(x, y, z, "minecraft:bone_block[axis=" + ax[(int) (h(seed, x * 7 + z * 3 + y) * 3)] + "]");
        });
        b.set(0, 4, 0, "minecraft:skeleton_skull[rotation=0]");
        b.set(2, 2, 0, "minecraft:skeleton_skull[rotation=4]");
        b.set(-1, 2, 2, "minecraft:skeleton_skull[rotation=10]");
        b.set(0, 1, 3, "minecraft:cobweb");
    }

    /** 큰 전갈 뼈 (모래 전갈): 몸 (뼈 마디 · z 줄) · 다리 넷 쌍 · 집게 둘 · 위로 휘어 오른 꼬리 · 독침 (뾰족 점적석) */
    static void scorpionBones(Blueprint b, int seed) {
        b.air(-5, 1, -7, 5, 9, 5);
        b.fill(0, 2, -2, 0, 2, 2, "minecraft:bone_block[axis=z]");
        b.fill(-1, 1, -1, 1, 1, 1, "minecraft:bone_block[axis=x]");
        for (int z = -2; z <= 1; z++) {
            for (int side = -1; side <= 1; side += 2) {
                b.set(side * 2, 1, z, "minecraft:bone_block[axis=x]");
                b.set(side * 3, 1, z + (z < 0 ? -1 : 1), "minecraft:bone_block[axis=y]");
            }
        }
        // 집게 (앞 +z)
        for (int side = -1; side <= 1; side += 2) {
            b.set(side, 1, 3, "minecraft:bone_block[axis=z]");
            b.set(side * 2, 1, 4, "minecraft:bone_block[axis=z]");
            b.set(side * 2, 2, 4, "minecraft:bone_block[axis=y]");
            b.set(side, 1, 5, "minecraft:bone_block[axis=x]");
        }
        // 꼬리: 뒤 (−z) 로 가며 올라 앞으로 휨
        int[][] tail = {{-3, 2}, {-4, 3}, {-5, 4}, {-5, 5}, {-5, 6}, {-4, 7}, {-3, 7}, {-2, 6}};
        for (int[] t : tail) b.set(0, t[1], t[0], "minecraft:bone_block[axis=y]");
        b.set(0, 5, -2, "minecraft:pointed_dripstone[thickness=tip,vertical_direction=down]");
        b.set(0, 1, 2, "minecraft:skeleton_skull[rotation=0]");
    }

    /** 알 무리 (웜 유충): 모래 둔덕 · 빛나는 알 (노랑 개구리불) · 꿀 (끈적한 점액) · 껍질 (뼈) */
    static void eggCluster(Blueprint b, int seed) {
        b.air(-4, 1, -4, 4, 4, 4);
        FieldLairParts.disc(3.6, (x, z, d) -> {
            b.set(x, 0, z, d < 2.6 ? "minecraft:sand" : "minecraft:sandstone|minecraft:sand");
            if (d < 2.8 && h(seed, x * 5 + z * 7) < 0.45) b.set(x, 1, z, h(seed, x * 11 + z) < 0.7 ? "minecraft:ochre_froglight" : "minecraft:honey_block");
            if (d < 1.5 && h(seed, x * 3 + z * 13) < 0.5) b.set(x, 2, z, "minecraft:ochre_froglight");
        });
        b.set(3, 1, 1, "minecraft:bone_block[axis=x]");
        b.set(-3, 1, -1, "minecraft:honey_block");
    }

    /** 큰 게 껍데기 (게): 붉은 · 주황 테라코타 등딱지 (납작한 반구) · 앞 집게 둘 · 다리 · 비어 있는 안 */
    static void crabShell(Blueprint b, int seed) {
        b.air(-6, 1, -5, 6, 5, 6);
        FieldLairParts.disc(3.8, (x, z, d) -> {
            int hh = (int) Math.round(Math.sqrt(Math.max(0, 14.5 - d * d)) * 0.7);
            for (int y = Math.max(1, hh - 1); y <= Math.max(1, hh); y++) b.set(x, y, z, h(seed, x * 7 + z) < 0.25 ? "minecraft:orange_terracotta" : "minecraft:red_terracotta");
        });
        b.fill(-1, 1, 2, 1, 2, 4, "minecraft:air");
        for (int side = -1; side <= 1; side += 2) {
            b.set(side * 3, 1, 4, "minecraft:red_terracotta");
            b.set(side * 4, 1, 5, "minecraft:red_terracotta");
            b.set(side * 4, 2, 5, "minecraft:red_terracotta");
            b.set(side * 3, 2, 6, "minecraft:white_terracotta");
            for (int z = -2; z <= 1; z++) b.set(side * 5, 1, z, "minecraft:orange_terracotta");
        }
    }

    /** 이끼 돌 고리 (닉스): 이끼 낀 돌 고리 (반지름 4) · 가운데 빛 돌 (이끼 돌로 감싼 바다 등불) · 고사리 */
    static void spiritStones(Blueprint b, int seed) {
        b.air(-5, 1, -5, 5, 4, 5);
        for (int i = 0; i < 10; i++) {
            double a = Math.PI * 2 * i / 10;
            int x = (int) Math.round(Math.cos(a) * 4.2);
            int z = (int) Math.round(Math.sin(a) * 4.2);
            b.fill(x, 1, z, x, 1 + (i % 3 == 0 ? 2 : 1), z, "minecraft:mossy_cobblestone|minecraft:mossy_stone_bricks|minecraft:moss_block");
        }
        FieldLairParts.mossShrine(b, seed);
    }

    /** 뼈 왕좌 더미 (그렌델): 뼈 둔덕 위 거친 왕좌 · 해골 · 부서진 방패 (덫문) */
    static void boneThrone(Blueprint b, int seed) {
        bonePile(b, seed);
        b.set(0, 3, -1, "minecraft:bone_block[axis=y]");
        b.set(0, 4, -1, "minecraft:bone_block[axis=y]");
        b.set(-1, 4, -1, "minecraft:bone_block[axis=x]");
        b.set(1, 4, -1, "minecraft:bone_block[axis=x]");
        b.set(0, 5, -1, "minecraft:skeleton_skull[rotation=0]");
        b.set(0, 4, 0, "minecraft:spruce_stairs[facing=north,half=bottom]");
        b.set(2, 1, 2, "minecraft:spruce_trapdoor[facing=north,half=bottom,open=false]");
    }

    /** 공허 첨탑 (가운데 — 크게): 흑요석 첨탑 (높이 12) · 둘레 수정 넷 · 금 간 바닥 */
    static void riftSpire(Blueprint b, int seed) {
        FieldLairParts.spire(b, seed, 12);
        for (int[] p : new int[][] {{4, 0}, {-4, 0}, {0, 4}, {0, -4}}) {
            b.set(p[0], 1, p[1], "minecraft:obsidian");
            b.set(p[0], 2, p[1], "minecraft:crying_obsidian");
            b.set(p[0], 3, p[1], "minecraft:amethyst_cluster[facing=up]");
        }
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8 + 0.4;
            b.set((int) Math.round(Math.cos(a) * 3), 0, (int) Math.round(Math.sin(a) * 3), "minecraft:crying_obsidian");
        }
    }

    /** 그림자 비석 고리 (공허 추적자): 작은 비석 여섯 (반지름 4) · 가운데 영혼 불 (돌 테) */
    static void shadowCircle(Blueprint b, int seed) {
        b.air(-5, 1, -5, 5, 6, 5);
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2 * i / 6;
            int x = (int) Math.round(Math.cos(a) * 4);
            int z = (int) Math.round(Math.sin(a) * 4);
            b.fill(x, 1, z, x, 3 + i % 2, z, "minecraft:polished_blackstone_bricks|minecraft:blackstone");
            b.set(x, 4 + i % 2, z, "minecraft:soul_lantern[hanging=false]");
        }
        for (int[] p : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, 1}, {-1, 1}, {1, -1}}) b.set(p[0], 1, p[1], "minecraft:polished_blackstone_wall");
        b.set(0, 0, 0, "minecraft:soul_soil");
        b.set(0, 1, 0, "minecraft:soul_campfire[lit=true,signal_fire=false]");
    }

    /** 갓파 사당: 돌 단 · 작은 사당 (짙은 참나무 · 대나무 지붕) · 오이 (바다 피클) 바침 · 석등 둘 · 작은 물그릇 */
    static void kappaShrine(Blueprint b, int seed) {
        b.air(-4, 1, -4, 4, 6, 4);
        b.fill(-3, 0, -3, 3, 0, 3, "minecraft:polished_andesite|minecraft:andesite");
        b.fill(-1, 1, -2, 1, 1, 0, "minecraft:polished_andesite");
        b.fill(-1, 2, -2, -1, 3, -2, "minecraft:dark_oak_log[axis=y]");
        b.fill(1, 2, -2, 1, 3, -2, "minecraft:dark_oak_log[axis=y]");
        b.set(0, 2, -2, "minecraft:dark_oak_planks");
        b.fill(-2, 4, -3, 2, 4, -1, "minecraft:bamboo_mosaic_slab[type=bottom]");
        b.set(0, 2, -1, "minecraft:sea_pickle[pickles=4,waterlogged=false]");
        b.set(0, 2, 0, "minecraft:cauldron");
        b.set(-3, 1, 2, "minecraft:polished_andesite");
        b.set(-3, 2, 2, "minecraft:andesite_wall");
        b.set(-3, 3, 2, "minecraft:lantern[hanging=false]");
        b.set(3, 1, 2, "minecraft:polished_andesite");
        b.set(3, 2, 2, "minecraft:andesite_wall");
        b.set(3, 3, 2, "minecraft:lantern[hanging=false]");
    }

    /** 번개 첨탑 (라이주): 그을린 바닥 · 구리 기둥 (밀랍 — 녹 그대로) · 구리 등 (켜짐) · 꼭대기 피뢰침 · 둘레 석등 넷 */
    static void lightningSpire(Blueprint b, int seed) {
        b.air(-4, 1, -4, 4, 12, 4);
        FieldLairParts.disc(3.6, (x, z, d) -> b.set(x, 0, z, h(seed, x * 7 + z) < 0.5 ? "minecraft:blackstone" : "minecraft:basalt[axis=y]"));
        b.fill(-1, 1, -1, 1, 1, 1, "minecraft:waxed_oxidized_cut_copper");
        b.fill(0, 2, 0, 0, 8, 0, "minecraft:waxed_weathered_copper|minecraft:waxed_cut_copper|minecraft:waxed_oxidized_copper");
        b.set(0, 4, 0, "minecraft:waxed_copper_bulb[lit=true]");
        b.set(0, 7, 0, "minecraft:waxed_copper_bulb[lit=true]");
        b.set(0, 9, 0, "minecraft:lightning_rod[facing=up]");
        b.set(1, 2, 0, "minecraft:waxed_cut_copper_stairs[facing=west,half=bottom]");
        b.set(-1, 2, 0, "minecraft:waxed_cut_copper_stairs[facing=east,half=bottom]");
        b.set(0, 2, 1, "minecraft:waxed_cut_copper_stairs[facing=north,half=bottom]");
        b.set(0, 2, -1, "minecraft:waxed_cut_copper_stairs[facing=south,half=bottom]");
    }

    /** 대나무 회오리 (카마이타치): 가운데에서 감겨 나가는 대나무 기둥 (높이 점점 낮게) · 베인 대나무 · 바람 자국 (흰 양털 깔개) */
    static void bambooWhirl(Blueprint b, int seed) {
        b.air(-5, 1, -5, 5, 9, 5);
        for (int i = 0; i < 16; i++) {
            double a = i * 0.62;
            double r = 0.6 + i * 0.26;
            int x = (int) Math.round(Math.cos(a) * r);
            int z = (int) Math.round(Math.sin(a) * r);
            int hh = Math.max(1, 8 - i / 2);
            b.fill(x, 1, z, x, hh, z, "minecraft:bamboo_block[axis=y]");
            b.set(x, hh + 1, z, i % 3 == 0 ? "minecraft:stripped_bamboo_block[axis=x]" : "minecraft:bamboo_fence");
        }
        for (int i = 0; i < 10; i++) {
            double a = i * 0.62 + 0.3;
            double r = 1.2 + i * 0.3;
            b.set((int) Math.round(Math.cos(a) * r), 1, (int) Math.round(Math.sin(a) * r), "minecraft:white_carpet");
        }
    }

    /** 높이 뜬 큰 바위 (부유 가오리 — 광장 위): 높이 11 · 반지름 4 · 아래 자수정 · 바닥 선돌 넷 */
    static void floatingIsle(Blueprint b, int seed) {
        FieldLairParts.floatRock(b, seed, 12, 4.2);
        for (int[] p : new int[][] {{4, 0}, {-4, 0}, {0, 4}, {0, -4}}) {
            b.fill(p[0], 1, p[1], p[0], 2 + (int) (h(seed, p[0] + p[1] * 3) * 2), p[1], "minecraft:polished_tuff|minecraft:tuff_bricks");
            b.set(p[0], 0, p[1], "minecraft:calcite");
        }
        b.set(0, 1, 0, "minecraft:amethyst_block");
        b.set(0, 2, 0, "minecraft:amethyst_cluster[facing=up]");
    }

    /** 룬 바닥 (무게 골렘): 바닥에 새긴 둥근 룬 (깎은 응회암 · 응회암 벽돌 · 광택) · 룬 기둥 넷 (위 등) */
    static void runeFloor(Blueprint b, int seed) {
        b.air(-5, 1, -5, 5, 6, 5);
        FieldLairParts.disc(4.6, (x, z, d) -> {
            String s;
            if (d > 3.8) s = "minecraft:chiseled_tuff";
            else if (d > 2.8) s = "minecraft:tuff_bricks";
            else if (Math.abs(x) == Math.abs(z) || x == 0 || z == 0) s = "minecraft:chiseled_tuff_bricks";
            else s = "minecraft:polished_tuff";
            b.set(x, 0, z, s);
        });
        for (int[] p : new int[][] {{5, 0}, {-5, 0}, {0, 5}, {0, -5}}) {
            b.fill(p[0], 1, p[1], p[0], 4, p[1], "minecraft:polished_tuff");
            b.set(p[0], 3, p[1], "minecraft:chiseled_tuff");
            b.set(p[0], 5, p[1], "minecraft:lantern[hanging=false]");
        }
        b.set(0, 1, 0, "minecraft:heavy_core");
    }

    /** 깨진 원 (바실리스크): 금 간 돌 바닥 · 가운데 돌이 된 모험가 셋 (마주 봄) */
    static void petrifiedCircle(Blueprint b, int seed) {
        b.air(-5, 1, -5, 5, 6, 5);
        FieldLairParts.disc(4.6, (x, z, d) -> b.set(x, 0, z, h(seed, x * 7 + z * 3) < 0.5 ? "minecraft:cracked_stone_bricks" : "minecraft:stone_bricks|minecraft:mossy_stone_bricks"));
        for (int i = 0; i < 3; i++) {
            double a = Math.PI * 2 * i / 3;
            Blueprint s = b;
            int x = (int) Math.round(Math.cos(a) * 2.5);
            int z = (int) Math.round(Math.sin(a) * 2.5);
            s.set(x, 1, z, "minecraft:polished_andesite");
            s.set(x, 2, z, "minecraft:stone_brick_wall");
            s.set(x, 3, z, "minecraft:stone");
            s.set(x, 4, z, "minecraft:chiseled_stone_bricks");
        }
        b.set(0, 1, 0, "minecraft:verdant_froglight");
    }

    /** 오두막 마을 우물 겸 솥 (니세): 돌 화로 · 큰 솥 · 나무 의자 · 그릇 (화분) */
    static void porridge(Blueprint b, Mat m, int seed) {
        FieldLairs.firePit(b, m, true);
        b.set(-3, 1, -1, "minecraft:oak_stairs[facing=east,half=bottom]");
        b.set(3, 1, 1, "minecraft:oak_stairs[facing=west,half=bottom]");
        b.set(1, 1, -3, "minecraft:flower_pot");
        b.set(-1, 1, 3, "minecraft:barrel[facing=up]");
    }
}
