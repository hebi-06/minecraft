package mmorpg.core.field;

import java.util.ArrayList;
import java.util.List;

/**
 * 균열 곶 (2026-12-19 6장 「맹세」 · 사용자 "전초기지부터 다" · "길목 돌다리 앞 새 싸움터" — claude/landmark-builds.md 4절 · claude/quest-story-ch5-7.md 6장).
 * <ul>
 * <li>균열 전초기지 ({@link #outpost} — void_camp 자리): 통나무 목책 (둥글게 · 남북 문) · 망루 셋 (북문 양옆 · 남동) · 보르길드의 지휘 천막 · 얼음 나라 · 바람의
 * 나라 · 북쪽 사람들의 천막 · 보급 수레 자리 (남문 안 — 6-4 하랄) · 깃대 셋 (얼음 나라 · 바람의 나라 깃발) · 가운데 화톳불. 가게 · 이동 지점 (waystone_void) 은
 * 그대로.</li>
 * <li>길목 ({@link #build} — 곶 북쪽 끝): 기사가 지키는 돌 싸움터 (반지름 PR · 바닥 FLOOR — 6-5 스토리 레이드 b_void_knight_pass) · 다리머리의 기사의 돌판
 * (칼을 꽂는 자리) · 깊은 바다 골 위 20칸 돌다리 · 건너편 바위섬 (돌무지 · 낡은 원정대 깃대 · 북쪽 절벽 — 대균열이 보이는 자리).</li>
 * </ul>
 * 좌표: 북쪽 = −z, 동쪽 = +x. 길목 조각은 섬 꾸밈 · 보스 영역 뒤에 놓아 그 칸을 덮음.
 */
public final class FieldCape {
    private FieldCape() {}

    /** 2026-12-24 섬을 옮긴 칸 (FieldPlan.moved — 처음 설계 자리 곶 (0, −3200) 에서): 아래 좌표는 처음 자리 + 이만큼 */
    static final int[] MOVED = FieldPlan.moved("cape");
    /** 길목 싸움터 가운데 · 반지름 · 바닥 블록 높이 */
    public static final int PX = 0 + MOVED[0];
    public static final int PZ = -3438 + MOVED[1];
    public static final int PR = 23;
    public static final int FLOOR = 84;
    /** 기사의 돌판 가운데 (다리머리 — 싸움터 북쪽 끝 안) */
    public static final int SLAB_Z = PZ - PR + 4;
    /** 다리 (남 → 북) · 반 너비 */
    public static final int BRIDGE_S = PZ - PR - 1;
    public static final int BRIDGE_N = BRIDGE_S - 21;
    static final int BRIDGE_HALF = 2;
    /** 건너편 바위섬 가운데 · 반지름 */
    public static final int STACK_Z = BRIDGE_N - 11;
    static final double STACK_R = 12.5;
    /** 깊은 바다 골: 이 높이까지 판 바다 바닥 */
    static final int GORGE_BED = 40;

    static double h(long a, long b, int salt) {
        return FieldNoise.hash(a, b, salt);
    }

    /** 부드러운 얼룩 (마당 눈 · 자갈 덩어리 — 칸마다 흩뿌리면 흰 점처럼 어지러움) */
    static final FieldNoise PATCH = new FieldNoise(6106);

    // ------------------------------------------------------------------ 균열 전초기지 (void_camp)

    /** 목책 반지름 · 높이 */
    static final int PAL_R = 27;
    static final int PAL_H = 5;

    /**
     * 균열 전초기지 (가운데 x, z · 바닥 g): 목책 · 남북 문 · 망루 셋 · 지휘 천막 · 천막 일곱 · 보급 수레 · 깃대 셋 · 화톳불 · 가게 · 이동 지점. 자리표: npc_27 보르길드
     * (지휘 천막 앞) · npc_28 하랄 (보급 수레 곁) · npc_29 시그리드 (북문 안) · ch6_watch (북동 망루 위) · ch6_gate (북문 밖) · ch6_phantom (북문 앞 눈밭)
     */
    public static void outpost(List<Blueprint> bps, int x, int g, int z) {
        Blueprint pal = new Blueprint(x, g, z, "south");
        palisade(pal);
        bps.add(pal);
        // 북문 (길목 쪽) · 남문 (고개 쪽)
        Blueprint gn = new Blueprint(x, g, z - PAL_R, "south");
        gate(gn);
        bps.add(gn);
        Blueprint gs = new Blueprint(x, g, z + PAL_R, "north");
        gate(gs);
        bps.add(gs);
        // 망루 셋 (북문 양옆 — 6-2 밤 경계 · 남동)
        for (int[] p : new int[][] {{-11, -27}, {8, -27}, {15, 16}}) {
            Blueprint tw = new Blueprint(x + p[0], g, z + p[1], "south");
            FieldCamps.watchtower(tw, 9, "spruce");
            tw.set(1, 12, 1, "minecraft:soul_lantern[hanging=true]");
            tw.set(3, 10, 0, "minecraft:light_blue_wall_banner[facing=north]");
            bps.add(tw);
        }
        // 지휘 천막 (보르길드 — 서쪽, 앞이 동쪽 가운데를 봄)
        Blueprint cmd = new Blueprint(x - 9, g, z - 2, "west");
        commandTent(cmd);
        bps.add(cmd);
        // 천막: 얼음 나라 (하늘 · 흰) · 바람의 나라 (연두) · 북쪽 사람들 (갈 · 회)
        // (2026-12-19 사진 1차: 연두 천막이 눈밭에서 튐 → 짙은 초록)
        String[][] tents = {{"-20", "-14", "light_blue"}, {"-20", "8", "light_blue"}, {"-14", "15", "white"}, {"12", "-16", "green"}, {"17", "-6", "white"},
            {"18", "4", "brown"}, {"-5", "17", "gray"}};
        for (String[] t : tents) {
            Blueprint tb = new Blueprint(x + Integer.parseInt(t[0]), g, z + Integer.parseInt(t[1]), "south");
            FieldCamps.tent(tb, t[2]);
            bps.add(tb);
        }
        // 보급 수레 자리 (남문 안 동쪽 — 6-4 하랄이 타고 옴)
        Blueprint wag = new Blueprint(x + 5, g, z + 19, "west");
        wagon(wag);
        bps.add(wag);
        // 깃대 셋 (가운데 남쪽 — 얼음 나라 · 바람의 나라 · 얼음 나라)
        String[] flags = {"light_blue", "white", "green"};
        for (int i = 0; i < 3; i++) {
            Blueprint fp = new Blueprint(x - 4 + i * 4, g, z + 7, "south");
            flagpole(fp, flags[i], 7);
            bps.add(fp);
        }
        // 화톳불 (가운데 북쪽 — 둘레 통나무 걸상)
        Blueprint fire = new Blueprint(x, g, z - 8, "south");
        FieldCamps.campfire(fire, false);
        bps.add(fire);
        // 짐 더미 (상자 · 통 · 건초)
        for (int[] p : new int[][] {{-15, -20}, {21, -11}, {-22, 1}, {11, 21}}) {
            Blueprint cr = new Blueprint(x + p[0], g, z + p[1], "south");
            crates(cr, p[0] * 31 + p[1]);
            bps.add(cr);
        }
        // 가게 · 이동 지점 (예전 자리 그대로)
        Blueprint s1 = FieldTown.front(x + 8, g, z + 4, "west", 5, 4);
        FieldTown.stall(s1, "minecraft:light_blue_wool", "minecraft:packed_ice", "shop_40");
        bps.add(s1);
        Blueprint way = new Blueprint(x, g, z + 12, "south");
        FieldTown.waystone(way, "waystone_void");
        bps.add(way);
        // 자리표
        Blueprint m = new Blueprint(x, g, z, "south");
        m.mark("npc_27", -3.5, 1, -1.5, "east");
        m.mark("npc_28", 3.5, 1, 15.5, "north");
        m.mark("npc_29", -2.5, 1, -21.5, "north");
        m.mark("ch6_watch", 10, 10, -25, "north");
        m.mark("ch6_gate", 0.5, 1, -PAL_R - 3.5, "south");
        m.mark("ch6_phantom", 0.5, 1, -PAL_R - 18.5, "south");
        bps.add(m);
    }

    /**
     * 통나무 목책 (둥글게 · 높이 PAL_H — 셋에 하나는 한 칸 높고 끝을 깎음 · 남북 문 자리 비움) · 안쪽 걷는 판 (높이 3 — 버팀 기둥) · 밑동 돌 · 안마당 바닥 (밟아 다진
     * 눈 · 자갈 · 거친 흙 — 남북 길은 자갈). 2026-12-19 사진 1차: 목책이 낮고 안이 맨 돌바닥이라 허전함 → 높이 5 · 걷는 판 · 마당 바닥
     */
    static void palisade(Blueprint b) {
        int R = PAL_R;
        for (int x = -R - 1; x <= R + 1; x++) {
            for (int z = -R - 1; z <= R + 1; z++) {
                double d = Math.hypot(x, z);
                // 안마당 바닥 (천막 · 수레 · 문은 제 바닥을 덮어씀)
                if (d < R - 1.5) {
                    double q = h(x, z, 6104);
                    double n = PATCH.noise(x * 0.11 + 0.37, z * 0.11 + 0.71) + (q - 0.5) * 0.12;
                    String ground;
                    if (Math.abs(x) <= 1) ground = q < 0.6 ? "minecraft:gravel" : q < 0.85 ? "minecraft:coarse_dirt" : "minecraft:packed_mud";
                    else if (n > 0.18) ground = "minecraft:snow_block";
                    else if (n < -0.32) ground = "minecraft:coarse_dirt";
                    else if (n < -0.22) ground = "minecraft:gravel";
                    else ground = null;
                    if (ground != null) b.set(x, 0, z, ground);
                    continue;
                }
                if (Math.abs(x) <= 2) continue;
                if (d >= R - 1.5 && d < R - 0.5) {
                    // 걷는 판 (안쪽 한 줄 · 높이 3) · 넷에 하나 버팀 기둥
                    b.set(x, 3, z, "minecraft:spruce_slab[type=top]");
                    if (h(x, z, 6105) < 0.22) b.fill(x, 1, z, x, 2, z, "minecraft:stripped_spruce_log[axis=y]");
                    continue;
                }
                if (d > R + 0.6) continue;
                int top = PAL_H + (h(x, z, 6101) < 0.34 ? 1 : 0);
                b.fill(x, -2, z, x, 0, z, "minecraft:cobbled_deepslate");
                b.fill(x, 1, z, x, top, z, "minecraft:spruce_log[axis=y]");
                b.set(x, top + 1, z, h(x, z, 6102) < 0.5 ? "minecraft:spruce_fence" : "minecraft:pointed_dripstone[thickness=tip,vertical_direction=up]");
                // 바깥 버팀 띠 (높이 2 — 가로 통나무)
                if (h(x, z, 6103) < 0.3) b.set(x, 2, z, "minecraft:stripped_spruce_log[axis=y]");
            }
        }
    }

    /** 문 (앞 = −z 쪽 바깥): 굵은 기둥 둘 · 들보 · 지붕 판 · 영혼 등불 · 깃발 */
    static void gate(Blueprint b) {
        b.air(-2, 1, -1, 2, 6, 1);
        for (int sx : new int[] {-3, 3}) {
            b.fill(sx, -1, 0, sx, 7, 0, "minecraft:dark_oak_log[axis=y]");
            b.set(sx, 8, 0, "minecraft:dark_oak_fence");
            b.set(sx, 5, -1, sx < 0 ? "minecraft:light_blue_wall_banner[facing=north]" : "minecraft:white_wall_banner[facing=north]");
        }
        b.fill(-4, 7, 0, 4, 7, 0, "minecraft:dark_oak_log[axis=x]");
        b.fill(-4, 8, -1, 4, 8, 1, "minecraft:spruce_slab[type=bottom]");
        b.set(-2, 6, 0, "minecraft:soul_lantern[hanging=true]");
        b.set(2, 6, 0, "minecraft:soul_lantern[hanging=true]");
        b.fill(-2, 0, -2, 2, 0, 2, "minecraft:gravel|minecraft:coarse_dirt|minecraft:packed_mud");
    }

    /** 지휘 천막 (보르길드): 9 × 7 · 하늘 · 흰 줄 · 앞 (−z) 이 트임 · 안에 지도 탁자 · 상자 · 등불 · 무기 걸이 */
    static void commandTent(Blueprint b) {
        b.air(-5, 1, -4, 5, 7, 4);
        b.fill(-4, 0, -3, 4, 0, 3, "minecraft:spruce_planks");
        for (int z = -3; z <= 3; z++) {
            boolean stripe = (z & 1) == 0;
            String wool = "minecraft:" + (stripe ? "light_blue" : "white") + "_wool";
            b.set(-5, 1, z, wool);
            b.set(-4, 2, z, wool);
            b.set(-3, 3, z, wool);
            b.set(-2, 4, z, wool);
            b.set(-1, 5, z, wool);
            b.set(0, 6, z, "minecraft:white_wool");
            b.set(1, 5, z, wool);
            b.set(2, 4, z, wool);
            b.set(3, 3, z, wool);
            b.set(4, 2, z, wool);
            b.set(5, 1, z, wool);
        }
        // 뒷벽 (+z) · 기둥 · 들보
        for (int x = -4; x <= 4; x++) {
            int top = 6 - Math.abs(x);
            b.fill(x, 1, 3, x, Math.max(1, top - 1), 3, "minecraft:light_blue_wool");
        }
        b.fill(0, 1, -3, 0, 5, -3, "minecraft:spruce_log[axis=y]");
        b.fill(0, 1, 3, 0, 5, 3, "minecraft:spruce_log[axis=y]");
        b.fill(0, 6, -4, 0, 6, 4, "minecraft:spruce_log[axis=z]");
        // 안: 지도 탁자 · 의자 · 상자 · 무기 걸이 · 등불
        b.set(0, 1, 0, "minecraft:cartography_table");
        b.set(-1, 1, 0, "minecraft:spruce_stairs[facing=east]");
        b.set(1, 1, 0, "minecraft:spruce_stairs[facing=west]");
        b.set(-3, 1, 2, "minecraft:chest[facing=north]");
        b.set(3, 1, 2, "minecraft:barrel[facing=up]");
        b.set(2, 1, 2, "minecraft:grindstone[face=floor,facing=north]");
        b.set(-2, 1, 2, "minecraft:lectern[facing=north]");
        b.set(0, 5, 0, "minecraft:lantern[hanging=true]");
        // 앞 깃발 둘
        b.set(-4, 1, -4, "minecraft:spruce_fence");
        b.set(-4, 2, -4, "minecraft:light_blue_banner[rotation=8]");
        b.set(4, 1, -4, "minecraft:spruce_fence");
        b.set(4, 2, -4, "minecraft:light_blue_banner[rotation=8]");
    }

    /** 보급 수레 (앞 = −z): 판 바닥 3 × 5 · 바퀴 넷 · 흰 덮개 · 상자 · 건초 · 끌채 */
    static void wagon(Blueprint b) {
        b.air(-2, 1, -4, 2, 5, 3);
        b.fill(-1, 1, -2, 1, 1, 2, "minecraft:spruce_slab[type=top]");
        for (int[] w : new int[][] {{-2, -1}, {2, -1}, {-2, 2}, {2, 2}}) {
            b.set(w[0], 1, w[1], "minecraft:dark_oak_trapdoor[facing=" + (w[0] < 0 ? "west" : "east") + ",half=bottom,open=true]");
        }
        // 덮개 (흰 양털 반원)
        for (int z = -1; z <= 2; z++) {
            b.set(-1, 2, z, "minecraft:white_wool");
            b.set(1, 2, z, "minecraft:white_wool");
            b.set(-1, 3, z, "minecraft:white_wool");
            b.set(1, 3, z, "minecraft:white_wool");
            b.set(0, 4, z, "minecraft:white_wool");
        }
        b.set(0, 2, 2, "minecraft:barrel[facing=up]");
        b.set(0, 2, 1, "minecraft:hay_block[axis=z]");
        b.set(0, 3, 2, "minecraft:spruce_slab[type=bottom]");
        // 끌채
        b.set(-1, 1, -3, "minecraft:spruce_fence");
        b.set(1, 1, -3, "minecraft:spruce_fence");
        b.set(0, 1, -4, "minecraft:spruce_trapdoor[facing=north,half=top,open=false]");
        // 내린 짐
        b.set(2, 1, -3, "minecraft:barrel[facing=up]");
        b.set(3, 1, -2, "minecraft:chest[facing=west]");
    }

    /** 깃대 (높이 hgt · 꼭대기 색 깃발 둘 · 아래 돌 받침) */
    static void flagpole(Blueprint b, String color, int hgt) {
        b.fill(-1, 0, -1, 1, 0, 1, "minecraft:cobbled_deepslate|minecraft:polished_deepslate");
        b.fill(0, 1, 0, 0, hgt, 0, "minecraft:spruce_fence");
        b.set(0, hgt - 1, -1, "minecraft:" + color + "_wall_banner[facing=north]");
        b.set(0, hgt - 1, 1, "minecraft:" + color + "_wall_banner[facing=south]");
        b.set(0, hgt + 1, 0, "minecraft:lightning_rod[facing=up]");
    }

    /** 짐 더미 (상자 · 통 · 건초 — seed 마다 다름) */
    static void crates(Blueprint b, int seed) {
        b.set(0, 1, 0, "minecraft:barrel[facing=up]");
        b.set(1, 1, 0, h(seed, 1, 6110) < 0.5 ? "minecraft:chest[facing=south]" : "minecraft:barrel[facing=up]");
        b.set(0, 1, 1, "minecraft:hay_block[axis=y]");
        if (h(seed, 2, 6111) < 0.6) b.set(0, 2, 0, "minecraft:barrel[facing=up]");
        if (h(seed, 3, 6112) < 0.5) b.set(1, 1, 1, "minecraft:spruce_slab[type=bottom]");
    }

    // ------------------------------------------------------------------ 길목 (곶 북쪽 끝)

    /** 길목: 싸움터 · 돌판 · 돌다리 · 깊은 바다 골 · 바위섬 (field.json b_void_knight_pass 가 있을 때만) */
    public static void build(FieldTerrain t, List<FieldBuild.Piece> pieces, List<Blueprint.Mark> marks) {
        if (t.plan().site("b_void_knight_pass") == null) return;
        pieces.add(new Gorge());
        pieces.add(new Stack());
        pieces.add(new Arena());
        pieces.add(new Bridge());
        List<Blueprint> bps = new ArrayList<>();
        Blueprint slab = new Blueprint(PX, FLOOR, SLAB_Z, "south");
        knightSlab(slab);
        bps.add(slab);
        // 싸움터 둘레 영혼 화로 넷 (남동 · 남서 · 북동 · 북서 — 문 자리 비킴)
        for (double deg : new double[] {40, 140, 220, 320}) {
            double a = Math.toRadians(deg);
            Blueprint br = new Blueprint((int) Math.round(PX + Math.sin(a) * (PR - 3)), FLOOR, (int) Math.round(PZ + Math.cos(a) * (PR - 3)), "south");
            soulBrazier(br);
            bps.add(br);
        }
        // 쓰러진 원정대 깃발 · 얼음 속 부러진 칼 (싸움터 가장자리)
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(60 + i * 48 + h(i, 3, 6120) * 14);
            Blueprint rel = new Blueprint((int) Math.round(PX + Math.sin(a) * (PR - 1.5)), FLOOR, (int) Math.round(PZ + Math.cos(a) * (PR - 1.5)), "south");
            relic(rel, i);
            bps.add(rel);
        }
        // 건너편 바위섬: 돌무지 · 낡은 원정대 깃대
        Blueprint cairn = new Blueprint(PX, FLOOR, STACK_Z - 7, "south");
        cairn(cairn);
        bps.add(cairn);
        for (Blueprint b : bps) {
            pieces.add(b.piece("cape_pass"));
            marks.addAll(b.marks());
        }
        marks.add(new Blueprint.Mark("pass_arena", PX + 0.5, FLOOR + 1, PZ + 0.5, "north"));
        marks.add(new Blueprint.Mark("knight_slab", PX + 0.5, FLOOR + 1, SLAB_Z + 0.5, "south"));
        marks.add(new Blueprint.Mark("pass_bridge_far", PX + 0.5, FLOOR + 1, BRIDGE_N - 1.5, "south"));
        marks.add(new Blueprint.Mark("ch6_haral_pass", PX - 2.5, FLOOR + 1, PZ + PR - 1.5, "north"));
        marks.add(new Blueprint.Mark("ch6_cliff", PX + 0.5, FLOOR + 1, STACK_Z - 9.5, "north"));
    }

    /** 기사의 돌판 (3 × 3 + 테 · 가운데 칼 꽂는 홈 — 금 간 심층암 · 쇠창살) */
    static void knightSlab(Blueprint b) {
        b.fill(-2, 0, -2, 2, 0, 2, "minecraft:deepslate_tiles|minecraft:cracked_deepslate_tiles");
        b.fill(-1, 0, -1, 1, 0, 1, "minecraft:polished_deepslate");
        b.set(0, 0, 0, "minecraft:chiseled_deepslate");
        b.set(0, 0, -1, "minecraft:cracked_deepslate_tiles");
        b.set(0, 0, 1, "minecraft:cracked_deepslate_tiles");
        for (int[] c : new int[][] {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) b.set(c[0], 1, c[1], "minecraft:deepslate_tile_slab[type=bottom]");
    }

    /** 영혼 화로 (심층암 받침 · 벽 · 영혼 모닥불) */
    static void soulBrazier(Blueprint b) {
        b.fill(-1, 0, -1, 1, 0, 1, "minecraft:polished_deepslate");
        b.set(0, 1, 0, "minecraft:deepslate_brick_wall");
        b.set(0, 2, 0, "minecraft:soul_campfire[lit=true,signal_fire=false]");
    }

    /** 원정대의 흔적 (i 마다): 쓰러진 깃발 · 얼음 속 부러진 칼 · 눈 덮인 방패 */
    static void relic(Blueprint b, int i) {
        switch (i % 3) {
            case 0 -> {
                b.fill(0, 1, 0, 0, 1, 3, "minecraft:spruce_fence");
                b.set(0, 1, 4, "minecraft:light_blue_wool");
                b.set(1, 1, 4, "minecraft:light_blue_carpet");
            }
            case 1 -> {
                b.set(0, 1, 0, "minecraft:packed_ice");
                b.set(0, 2, 0, "minecraft:iron_bars");
                b.set(1, 1, 0, "minecraft:snow[layers=3]");
            }
            default -> {
                b.set(0, 1, 0, "minecraft:snow_block");
                b.set(0, 1, 1, "minecraft:spruce_trapdoor[facing=south,half=bottom,open=true]");
                b.set(1, 1, 0, "minecraft:snow[layers=2]");
            }
        }
    }

    /** 돌무지 (건너편 바위섬 북쪽 — 쌓은 돌 · 낡은 깃대 · 해진 깃발) */
    static void cairn(Blueprint b) {
        b.fill(-1, 1, -1, 1, 1, 1, "minecraft:cobblestone|minecraft:mossy_cobblestone|minecraft:cobbled_deepslate");
        b.fill(0, 2, -1, 1, 2, 0, "minecraft:cobblestone|minecraft:mossy_cobblestone");
        b.set(0, 3, 0, "minecraft:cobblestone_wall");
        b.fill(3, 1, 1, 3, 7, 1, "minecraft:spruce_fence");
        b.set(3, 6, 0, "minecraft:gray_wall_banner[facing=north]");
        b.set(2, 1, 2, "minecraft:snow[layers=4]");
    }

    /** 싸움터 판 (둥근 돌 바닥 · 위를 비움 · 둘레 낮은 담 · 깨진 기둥 — 남쪽 길 · 북쪽 다리 자리는 트임) */
    static final class Arena implements FieldBuild.Piece {
        @Override
        public int minX() {
            return PX - PR - 2;
        }

        @Override
        public int maxX() {
            return PX + PR + 2;
        }

        @Override
        public int minZ() {
            return PZ - PR - 2;
        }

        @Override
        public int maxZ() {
            return PZ + PR + 2;
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            double dx = x + 0.5 - PX;
            double dz = z + 0.5 - PZ;
            double d = Math.hypot(dx, dz);
            if (d > PR + 1.5) return;
            boolean southPath = dz > 0 && Math.abs(dx) <= 3;
            boolean northWay = dz < 0 && Math.abs(dx) <= 3;
            int base = Math.min(ground.ground, FLOOR) - 4;
            for (int y = base; y < FLOOR; y++) out.set(y, h(x * 7 + y, z, 6130) < 0.5 ? "minecraft:stone" : "minecraft:tuff");
            for (int y = FLOOR + 1; y <= FLOOR + 16; y++) out.set(y, "minecraft:air");
            if (d > PR + 0.5) {
                // 판 바깥 한 칸: 눈 덮인 돌 턱
                out.set(FLOOR, "minecraft:snow_block");
                return;
            }
            // 바닥 (2026-12-19 사진 1차: 눈 블록이 흰 점처럼 흩뿌려져 어지러움 → 무늬로): 가운데 깎은 심층암 · 바퀴살 여덟 (다듬은 심층암) · 고리 셋 (심층암 벽돌)
            // · 심층암 타일 (금 간 타일 · 조약돌 조금) · 가장자리로 갈수록 쌓인 눈 · 돌판 쪽 북쪽 길에 얼음 줄
            double q = h(x, z, 6131);
            double deg0 = Math.toDegrees(Math.atan2(dx, dz));
            boolean spoke = d >= 3.4 && d < PR - 1.5 && Math.abs(Math.IEEEremainder(deg0, 45)) * Math.PI / 180 * d < 0.55;
            double ringD = Math.min(Math.abs(d - 9), Math.min(Math.abs(d - 15.5), Math.abs(d - 21)));
            String floor;
            if (d < 2.6) floor = "minecraft:chiseled_deepslate";
            else if (d < 3.4) floor = "minecraft:polished_deepslate";
            else if (spoke) floor = "minecraft:polished_deepslate";
            else if (ringD < 0.5) floor = "minecraft:deepslate_bricks";
            else if (q < 0.16) floor = "minecraft:cracked_deepslate_tiles";
            else if (q < 0.25) floor = "minecraft:cobbled_deepslate";
            else floor = "minecraft:deepslate_tiles";
            double edge = (d - (PR - 4.5)) / 4.0;
            if (edge > 0 && h(x, z, 6137) < edge * 0.7) floor = "minecraft:snow_block";
            if (northWay && dz < -PR + 9 && h(x, z, 6132) < 0.35) floor = "minecraft:packed_ice";
            out.set(FLOOR, floor);
            if (edge > 0.3 && !southPath && !northWay && h(x, z, 6138) < edge * 0.5) out.set(FLOOR + 1, "minecraft:snow[layers=" + (1 + (int) (h(x, z, 6139) * 2)) + "]");
            // 둘레 낮은 담 (간간이 끊김) · 깨진 기둥 (30° 마다 — 높이 2 ~ 5)
            if (d >= PR - 0.5 && !southPath && !northWay) {
                double deg = Math.toDegrees(Math.atan2(dx, dz));
                boolean pillar = Math.abs(Math.IEEEremainder(deg, 30)) * Math.PI / 180 * d < 0.8;
                if (pillar) {
                    int ph = 2 + (int) (h(Math.round(deg / 30), 7, 6133) * 4);
                    for (int y = FLOOR + 1; y <= FLOOR + ph; y++) out.set(y, h(x, y, 6134) < 0.3 ? "minecraft:cracked_deepslate_bricks" : "minecraft:deepslate_bricks");
                    if (h(Math.round(deg / 30), 9, 6135) < 0.5) out.set(FLOOR + ph + 1, "minecraft:deepslate_brick_slab[type=bottom]");
                } else if (h(x, z, 6136) < 0.7) {
                    out.set(FLOOR + 1, "minecraft:deepslate_brick_wall");
                }
            }
        }
    }

    /** 돌다리 (BRIDGE_S → BRIDGE_N · 너비 5 · 아래 아치 · 난간 · 영혼 등불 기둥 셋) */
    static final class Bridge implements FieldBuild.Piece {
        @Override
        public int minX() {
            return PX - BRIDGE_HALF - 2;
        }

        @Override
        public int maxX() {
            return PX + BRIDGE_HALF + 2;
        }

        @Override
        public int minZ() {
            return BRIDGE_N - 1;
        }

        @Override
        public int maxZ() {
            return BRIDGE_S + 1;
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            int ax = Math.abs(x - PX);
            if (ax > BRIDGE_HALF + 1) return;
            double t = (BRIDGE_S - z) / (double) (BRIDGE_S - BRIDGE_N);
            if (t < -0.05 || t > 1.05) return;
            for (int y = FLOOR + 1; y <= FLOOR + 6; y++) out.set(y, "minecraft:air");
            // 아치: 양 끝은 바다 바닥까지 기둥, 가운데로 갈수록 아치 아랫면이 올라감
            boolean pier = t < 0.12 || t > 0.88;
            int soffit = pier ? GORGE_BED : FLOOR - 3 - (int) Math.round((1 - Math.sin(Math.PI * Math.min(1, Math.max(0, (t - 0.1) / 0.8)))) * 16);
            for (int y = soffit; y < FLOOR; y++) {
                out.set(y, ax > BRIDGE_HALF ? "minecraft:polished_deepslate" : h(x * 5 + y, z, 6140) < 0.25 ? "minecraft:cracked_deepslate_bricks" : "minecraft:deepslate_bricks");
            }
            if (ax <= BRIDGE_HALF) {
                out.set(FLOOR, h(x, z, 6141) < 0.2 ? "minecraft:cracked_deepslate_tiles" : h(x, z, 6142) < 0.6 ? "minecraft:deepslate_tiles" : "minecraft:polished_deepslate");
                if (h(x, z, 6143) < 0.08) out.set(FLOOR + 1, "minecraft:snow[layers=1]");
            } else {
                // 난간 · 등불 기둥 (양 끝 · 가운데)
                out.set(FLOOR, "minecraft:polished_deepslate");
                boolean post = Math.abs(z - BRIDGE_S) <= 0 || Math.abs(z - BRIDGE_N) <= 0 || Math.abs(z - (BRIDGE_S + BRIDGE_N) / 2) <= 0;
                if (post) {
                    out.set(FLOOR + 1, "minecraft:deepslate_brick_wall");
                    out.set(FLOOR + 2, "minecraft:deepslate_brick_wall");
                    out.set(FLOOR + 3, "minecraft:soul_lantern[hanging=false]");
                } else {
                    out.set(FLOOR + 1, "minecraft:deepslate_brick_wall");
                }
            }
        }
    }

    /** 깊은 바다 골 (곶 끝 ↔ 바위섬 사이 바다를 GORGE_BED 까지 팜 — 짙은 물) */
    static final class Gorge implements FieldBuild.Piece {
        @Override
        public int minX() {
            return PX - 22;
        }

        @Override
        public int maxX() {
            return PX + 22;
        }

        @Override
        public int minZ() {
            return BRIDGE_N - 4;
        }

        @Override
        public int maxZ() {
            return BRIDGE_S - 2;
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            if (!ground.hasWater()) return;
            double w = 1 - Math.abs(x - PX) / 22.0;
            if (w <= 0) return;
            int bed = (int) Math.round(ground.ground - (ground.ground - GORGE_BED) * Math.min(1, w * 1.6));
            for (int y = bed + 1; y <= ground.ground; y++) out.set(y, "minecraft:water");
            out.set(bed, "minecraft:deepslate");
        }
    }

    /** 건너편 바위섬 (STACK_Z · 반지름 STACK_R — 바다 바닥에서 FLOOR 까지 돌기둥 · 위는 눈 · 다리에서 북쪽 끝까지 자갈 길) */
    static final class Stack implements FieldBuild.Piece {
        @Override
        public int minX() {
            return (int) Math.floor(PX - STACK_R - 3);
        }

        @Override
        public int maxX() {
            return (int) Math.ceil(PX + STACK_R + 3);
        }

        @Override
        public int minZ() {
            return (int) Math.floor(STACK_Z - STACK_R - 3);
        }

        @Override
        public int maxZ() {
            return (int) Math.ceil(STACK_Z + STACK_R + 3);
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            double dx = x + 0.5 - PX;
            double dz = z + 0.5 - STACK_Z;
            double a = Math.atan2(dx, dz);
            double R = STACK_R + 2.2 * Math.sin(a * 3 + 0.7) + 1.4 * Math.sin(a * 5 + 2.1);
            double d = Math.hypot(dx, dz);
            if (d > R) return;
            double k = d / R;
            int top = FLOOR - (int) Math.round(Math.pow(k, 3) * 7) + (k < 0.6 ? (int) Math.round(h(x, z, 6150) * 1.2) : 0);
            int bottom = Math.min(ground.ground, GORGE_BED);
            for (int y = bottom; y <= top; y++) {
                double q = h(x * 3 + y, z, 6151);
                out.set(y, q < 0.4 ? "minecraft:stone" : q < 0.7 ? "minecraft:tuff" : q < 0.88 ? "minecraft:deepslate" : "minecraft:andesite");
            }
            for (int y = top + 1; y <= FLOOR + 8; y++) out.set(y, "minecraft:air");
            boolean path = Math.abs(dx) <= 1.2 && dz > -R + 3;
            out.set(top, path ? "minecraft:gravel" : k > 0.85 ? "minecraft:stone" : "minecraft:snow_block");
            if (!path && k < 0.8 && h(x, z, 6152) < 0.3) out.set(top + 1, "minecraft:snow[layers=" + (1 + (int) (h(x, z, 6153) * 3)) + "]");
        }
    }
}
