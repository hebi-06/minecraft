package mmorpg.core.field;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Obj;
import mmorpg.core.Rules;

/**
 * 헬의 영역 (2026-11-28 사용자: "보스 이제 재단을 안만들고 필드형태로 … 필드형태는 해당 보스의 특성에 맞게 예시로 헬이면 헬의 지역 같이 생기고 신전이 있는
 * 느낌으로"): 공허 섬 북쪽. 남 → 북으로 걀라르 다리 (굘 강 협곡 위 · 금빛 둥근 지붕 — 북유럽 신화의 모습) → 망자의 길과 무덤 들 → 싸움 원 (게임 쪽
 * ArenaThemes helheim — 안에 들어가면 도전 창) → 두건 쓴 헬의 거상 둘 (서쪽 흰 · 동쪽 검은 — 반은 산 사람 반은 시체인 헬의 두 얼굴).
 * 2026-12-03 사용자 "헬도 같이 하자" · "없애자": 다른 보스 영역처럼 집 · 문 · 담 없이 — 엘류드니르 (궁전) · 헬그린드 (문 · 성벽) · 납골당 · 원 담장을 없애고
 * 원 바닥이 원 밖으로 이어지다 흩어짐.
 * <p>
 * 흐베르겔미르 (굘 강의 샘): 강 서쪽 끝 위에 뜬 바위의 샘에서 협곡으로 쏟아지는 폭포. 영역 둘레: 마른 창백한 나무 · 거인의 갈비뼈 · 영혼 불 · 눈.
 * 좌표: 보스 자리 S (dx, dz — 남쪽 +), 높이는 자리 땅 g (dy 0 = 땅 칸).
 */
public final class FieldHel {
    private FieldHel() {}

    static final String SOUL_LANTERN = "minecraft:soul_lantern[hanging=false]";
    static final String SOUL_HANG = "minecraft:soul_lantern[hanging=true]";
    static final String CHAIN = "minecraft:iron_chain[axis=y]";
    static final String SKULL = "minecraft:skeleton_skull[rotation=0]";

    /** 헬의 영역 모두 (보스 자리 b_hel 이 없으면 아무것도) */
    public static void build(FieldTerrain t, List<FieldBuild.Piece> pieces, List<Blueprint.Mark> marks) {
        FieldPlan.Site s = t.plan().site("b_hel");
        if (s == null) return;
        int sx = (int) Math.floor(s.x());
        int sz = (int) Math.floor(s.z());
        int g = FieldCamps.plotY(t, s.id(), t.plan().sea + 3);
        Obj ar = Rules.get().obj("BOSSES").obj("hel").obj("arena");
        int R = (int) ar.numOr("radius", 24);
        List<Blueprint> bps = new ArrayList<>();
        int F = (int) Math.round(s.r());
        // 2026-12-03 사용자 "헬도 같이 하자" (다른 보스 영역 2026-11-29 손질과 같이): 원 담장 · 문 · 뼈 첨탑은 게임 쪽 (FieldExtras) 에서 놓지 않고, 원 바닥 무늬가
        // 원 밖으로 이어지다 헬헤임 땅으로 흩어짐 (건물보다 앞 — 길 · 무덤이 덮음 · 원 가까이 섬 땅 덮개 눈은 걷음). 납골당 넷은 없앰.
        // 같은 날 사용자 "없애자": 궁전 (엘류드니르 — 기단 · 모서리 탑 · 영혼 불 기둥) · 헬그린드 (탑 · 아치 · 성벽 토막) 도 없앰 — 다른 보스 영역처럼 집 · 문 없이
        // 싸움 원 · 거상 · 열주 · 망자의 길 · 무덤 들 · 갈비뼈 · 마른 나무만 (7장 이야기의 "신전 문" · "신전 안" 무대는 다시 정할 것 — claude/boss-fields.md 7장).
        pieces.add(new FieldDomains.Blend(new FieldDomains.Dom(t, s, pieces, marks)));
        // 눈 (북쪽일수록 많이 · 원 밖 — 이음 바닥 뒤 · 건물보다 먼저: 건물이 덮음). 2026-12-03 안쪽 끝을 원 가장자리로 당기고 18칸에 걸쳐 드물어지게 (전에는 원 + 4 에서
        // 딱 끊겨 이음 바닥 둘레가 둥근 눈 테두리로 보임 — core 미리 보기)
        pieces.add(new Snow(sx, sz, g, R, F - 4));
        Blueprint main = new Blueprint(sx, g, sz, "south");
        avenue(main, R, F);
        statues(main);
        colonnade(main, R);
        // 2026-12-20 7장 대균열 틈 (사용자 "모두에게 늘" — 원 북쪽 · 거상 둘 사이): 갈라진 땅 · 자리표 (허공의 틈 · 붙잡는 손 · 헬은 게임 쪽 field.HelRift)
        rift(main);
        // 7장 시그리드 (NPC 30 — 망자의 길 끝 · 신전 문 앞: 7-3 뿔피리 · 7-4 이야기 헬 · 7-5)
        main.mark("npc_30", -3.5, 1, R + 7.5, "north");
        bps.add(main);
        graves(bps, sx, g, sz, R);
        // 마른 나무 · 갈비뼈 (영역 둘레 — 제 땅 높이)
        deadTrees(t, bps, sx, sz, R, F);
        Blueprint ribs = new Blueprint(sx - 52, ground(t, sx - 52, sz + 8), sz + 8, "south");
        ribcage(ribs);
        bps.add(ribs);
        // 영역 안쪽 띠 (궁전 · 헬그린드를 뺀 자리 · 원과 가장자리 사이 — 무덤 들 · 열주 · 갈비뼈 · 길은 비움) · 가장자리 띠 (고른 터 끝 — 섬 흩뿌림은 자리 + 4 밖부터)
        band(t, s, bps, R + 14, F - 3, 10, 0.5, 841);
        band(t, s, bps, F - 2, F + 7, 8, 0.62, 821);
        // 걀라르 다리 · 흐베르겔미르
        for (FieldTerrain.Crossing c : t.crossings()) {
            if (!c.river().equals("gjoll")) continue;
            int cx = (int) c.x();
            int cz = (int) c.z();
            int[] gnd = new int[2 * c.half() + 1];
            for (int k = -c.half(); k <= c.half(); k++) gnd[k + c.half()] = ground(t, c.alongZ() ? cx : cx + k, c.alongZ() ? cz + k : cz) - c.deck();
            double w = 5;
            for (FieldPlan.River r : t.plan().rivers) if (r.id().equals(c.river())) w = r.width();
            Blueprint br = new Blueprint(cx, c.deck(), cz, c.alongZ() ? "south" : "west");
            gjallar(br, c.half(), (int) Math.ceil(w), gnd);
            bps.add(br);
        }
        for (FieldPlan.River r : t.plan().rivers) {
            if (!r.id().equals("gjoll")) continue;
            double[] p0 = r.points().get(0);
            double[] p1 = r.points().get(1);
            spring(bps, marks, t, p0, p1);
        }
        for (Blueprint b : bps) {
            pieces.add(b.piece("hel"));
            marks.addAll(b.marks());
        }
    }

    /** 칸 (x, z) 의 땅 높이 */
    static int ground(FieldTerrain t, int x, int z) {
        return t.sample(x, z, new FieldTerrain.Column()).ground;
    }

    // ------------------------------------------------------------------ 거상 · 열주

    /**
     * 기단 앞 거상 둘 (2026-11-29): 두건 쓴 헬 — 서쪽 = 산 사람의 빛 (방해석 · 뼈), 동쪽 = 죽은 빛 (흑암 · 심층암). 받침 5 × 5 · 몸 높이 약 13 · 그림자 진
     * 얼굴 · 바깥 손에 든 지팡이 (꼭대기 영혼 랜턴).
     */
    static void statues(Blueprint b) {
        for (int side : new int[] {-1, 1}) {
            boolean pale = side < 0;
            int ox = side * 14;
            int oz = -27;
            String body = pale ? "minecraft:calcite" : "minecraft:polished_blackstone";
            String trim = pale ? "minecraft:bone_block[axis=y]" : "minecraft:deepslate_tiles";
            b.air(ox - 3, 1, oz - 1, ox + 3, 17, oz + 2);
            b.fill(ox - 2, 0, oz - 2, ox + 2, 2, oz + 2, "minecraft:polished_deepslate|minecraft:deepslate_tiles");
            b.walls(ox - 2, 2, oz - 2, ox + 2, 2, oz + 2, "minecraft:polished_blackstone_bricks");
            b.set(ox, 2, oz + 2, "minecraft:chiseled_polished_blackstone");
            // 옷자락 (아래가 넓음) · 몸 · 어깨
            b.fill(ox - 1, 3, oz - 1, ox + 1, 6, oz + 1, body);
            b.fill(ox - 1, 7, oz - 1, ox + 1, 10, oz, body);
            b.fill(ox, 3, oz + 1, ox, 8, oz + 1, trim);
            b.fill(ox - 2, 9, oz - 1, ox + 2, 10, oz, body);
            // 두건 · 얼굴 그늘 · 꼭지
            b.fill(ox - 1, 11, oz - 1, ox + 1, 13, oz + 1, body);
            b.set(ox, 11, oz + 1, "minecraft:black_concrete");
            b.set(ox, 12, oz + 1, "minecraft:black_concrete");
            b.set(ox, 14, oz, body);
            b.set(ox, 15, oz - 1, trim);
            // 바깥 손 · 지팡이 · 영혼 랜턴
            int sx = ox + side * 3;
            b.set(ox + side * 2, 8, oz + 1, body);
            b.fill(sx, 3, oz + 1, sx, 15, oz + 1, pale ? "minecraft:bone_block[axis=y]" : "minecraft:polished_blackstone_wall");
            b.set(sx, 16, oz + 1, "minecraft:iron_chain[axis=y]");
            b.set(sx, 17, oz + 1, SOUL_LANTERN);
            b.set(ox + side * 2, 7, oz + 1, body);
        }
    }

    /**
     * 원 동서의 무너진 열주 (2026-11-29): 10° 마다 (동서 문 앞은 비움) · 기둥 높이 8 ~ 11 (부러진 것 · 굴러 떨어진 토막) · 머리 · 이웃한 기둥끼리 들보 · 들보
     * 가운데 매단 영혼 랜턴. 원에서 열주 사이로 나가는 길.
     * 2026-12-03 사용자 "헬도 같이 하자" (다른 보스 영역의 "원 둘레에 고리처럼 늘어서 경계로 보이던 것은 거리 · 각도를 흩뜨림" 과 같이): 반지름 36 한 줄 고리 →
     * 기둥마다 반지름 34 ~ 44 · 각도 ±3° 로 흩뜨림, 다섯에 하나는 빠지고 다섯에 둘은 부러짐, 들보는 이웃이 비슷한 반지름일 때 몇 칸만, 길 끝은 흩어짐.
     */
    static void colonnade(Blueprint b, int R) {
        for (int side : new int[] {-1, 1}) {
            int[][] tops = new int[9][];
            double[] rads = new double[9];
            for (int i = -4; i <= 4; i++) {
                if (i == 0) continue;
                int key = side * 7 + i;
                if (FieldNoise.hash(key, 5, 133) < 0.2) continue; // 빠진 기둥
                double rad = R + 10 + FieldNoise.hash(key, 6, 134) * 10;
                double a = Math.toRadians(i * 10 + (FieldNoise.hash(key, 7, 135) - 0.5) * 6);
                rads[i + 4] = rad;
                int x = (int) Math.round(side * Math.cos(a) * rad);
                int z = (int) Math.round(Math.sin(a) * rad);
                double h = FieldNoise.hash(key, 3, 131);
                boolean broken = h < 0.4;
                int hp = broken ? 2 + (int) (h * 9) : 8 + (int) (FieldNoise.hash(i, side, 132) * 4);
                b.set(x, 1, z, "minecraft:chiseled_deepslate");
                b.fill(x, 2, z, x, hp, z, "minecraft:deepslate_tiles|minecraft:polished_deepslate|minecraft:deepslate_tiles");
                for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) b.set(x + d[0], 1, z + d[1], "minecraft:polished_deepslate_slab[type=bottom]");
                if (broken) {
                    // 굴러 떨어진 토막 (바깥쪽)
                    int fx = x + side * 2;
                    b.set(fx, 1, z, "minecraft:deepslate_tiles");
                    b.set(fx + side, 1, z, "minecraft:cracked_deepslate_tiles");
                    b.set(fx, 1, z + 1, "minecraft:polished_deepslate_slab[type=bottom]");
                } else {
                    b.set(x, hp + 1, z, "minecraft:polished_blackstone_bricks");
                    tops[i + 4] = new int[] {x, hp + 1, z};
                }
            }
            for (int i = 0; i < 8; i++) {
                int[] p = tops[i];
                int[] q = tops[i + 1];
                if (i == 3) q = null; // 문 앞 틈
                if (p == null || q == null) continue;
                // 들보는 이웃 기둥이 비슷한 반지름일 때 몇 칸만 (고리처럼 이어지지 않게)
                if (Math.abs(rads[i] - rads[i + 1]) > 3.5 || FieldNoise.hash(side, i, 136) > 0.6) continue;
                int y = Math.min(p[1], q[1]) + 1;
                int n = Math.max(Math.abs(q[0] - p[0]), Math.abs(q[2] - p[2]));
                for (int k = 0; k <= n; k++) {
                    int x = p[0] + Math.round((float) (q[0] - p[0]) * k / n);
                    int z = p[2] + Math.round((float) (q[2] - p[2]) * k / n);
                    b.set(x, y, z, "minecraft:polished_blackstone_bricks");
                    if (k == n / 2) {
                        b.set(x, y - 1, z, CHAIN);
                        b.set(x, y - 2, z, SOUL_HANG);
                    }
                }
                // 들보 아래를 기둥 높이까지 메움 (높이가 다른 기둥)
                b.fill(p[0], p[1], p[2], p[0], y, p[2], "minecraft:polished_blackstone_bricks");
                b.fill(q[0], q[1], q[2], q[0], y, q[2], "minecraft:polished_blackstone_bricks");
            }
            // 원에서 열주 사이로 나가는 길 (끝 여섯 칸은 흩어지며 땅으로 — 곧은 끝 없이)
            for (int k = R + 2; k <= R + 16; k++) {
                int x = side * k;
                for (int z = -2; z <= 2; z++) {
                    double fade = Math.max(0, (k - (R + 10)) / 7.0) + (Math.abs(z) == 2 ? 0.25 : 0);
                    if (FieldNoise.hash(x, z, 137) < fade) continue;
                    b.set(x, 0, z, "minecraft:polished_deepslate|minecraft:deepslate_tiles|minecraft:cracked_deepslate_tiles");
                }
                b.air(x, 1, -2, x, 4, 2);
            }
        }
    }

    /**
     * 영역 띠 꾸밈 (2026-12-03 사용자 "헬도 같이 하자" — 다른 보스 영역의 FieldDomains.fringe 와 같은 띠): 반지름 r0 ~ r1 띠에 cell 칸 격자마다 (확률 p)
     * 헬헤임 흩뿌림과 같은 것 (마른 창백한 나무 · 뼈 무더기 · 무덤 무리 · 얼음 가시 · 바위 · 드문 얼어붙은 못). 두 번 부름:
     * 고른 터 끝 (r − 2 ~ r + 7 — 섬 흩뿌림은 자리 + 4 밖부터) 과, 같은 날 사용자 "없애자" 로 궁전 · 헬그린드를 뺀 뒤 비는 안쪽 (원 + 14 ~ r − 3).
     * 길 · 강 · 물가 · 망자의 길 · 무덤 들 · 열주 · 갈비뼈 · 거상은 비움. (2026-11-29 납골당 넷 — 박공 지붕 집 — 은 이 손질에서 없앰.)
     */
    static void band(FieldTerrain t, FieldPlan.Site s, List<Blueprint> out, double r0, double r1, int cell, double p, int salt) {
        FieldTerrain.Column c = new FieldTerrain.Column();
        int sx = (int) Math.floor(s.x());
        int sz = (int) Math.floor(s.z());
        int reach = (int) Math.ceil(r1 + 1);
        for (int gx = Math.floorDiv(sx - reach, cell); gx <= Math.floorDiv(sx + reach, cell); gx++) {
            for (int gz = Math.floorDiv(sz - reach, cell); gz <= Math.floorDiv(sz + reach, cell); gz++) {
                double roll = FieldNoise.hash(gx, gz, salt);
                if (roll > p) continue;
                int x = gx * cell + 2 + (int) (FieldNoise.hash(gx, gz, salt + 1) * (cell - 4));
                int z = gz * cell + 2 + (int) (FieldNoise.hash(gx, gz, salt + 2) * (cell - 4));
                int dx = x - sx;
                int dz = z - sz;
                double r = Math.hypot(dx, dz);
                if (r < r0 || r > r1) continue;
                if (Math.abs(dx) < 7 && dz > 0) continue; // 망자의 길 (원 남쪽 → 어귀 · 섬 길)
                if (dz > 26 && dz < 66 && Math.abs(dx) < 54) continue; // 무덤 들
                if (Math.abs(dz) < 30 && Math.abs(dx) > 27 && Math.abs(dx) < 50) continue; // 열주 · 동서 길
                if (Math.abs(dx + 52) < 14 && Math.abs(dz - 8) < 12) continue; // 갈비뼈
                if (Math.abs(Math.abs(dx) - 14) < 7 && Math.abs(dz + 27) < 7) continue; // 거상 둘
                if (Math.abs(dx) < 13 && dz < -24 && dz > RIFT_Z - 26) continue; // 2026-12-20 대균열 틈 (7장 — 틈 · 붙잡는 손 · 헬이 가려지지 않게)
                t.sample(x, z, c);
                if (c.island == null || !c.land() || c.hasWater() || c.coast < 6 || c.floatTop > c.floatBottom) continue;
                if ((c.flags & (FieldTerrain.ROAD | FieldTerrain.ROAD_EDGE | FieldTerrain.RIVER | FieldTerrain.LANDING)) != 0) continue;
                if (t.roadDistance(x, z) < 4) continue;
                // 발밑: 둘레 네 칸 중 가장 낮은 땅 (FieldDecor.scatter 와 같음 — 높은 쪽은 묻힘)
                int g = c.ground;
                boolean steep = false;
                for (int[] d : new int[][] {{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
                    int gg = ground(t, x + d[0], z + d[1]);
                    steep |= Math.abs(gg - c.ground) > 3;
                    g = Math.min(g, gg);
                }
                if (steep) continue;
                Blueprint b = new Blueprint(x, g, z, FieldIsles.FACES[(int) (FieldNoise.hash(gx, gz, salt + 3) * 4)]);
                double k = roll / p;
                int seed = gx * 7919 + gz * 31 + salt;
                if (k < 0.3) paleTree(b, 5 + (int) (FieldNoise.hash(gx, gz, salt + 4) * 4), seed, FieldNoise.hash(gx, gz, salt + 5) < 0.35);
                else if (k < 0.5) FieldDecor.bones(b, seed);
                else if (k < 0.68) FieldDecor.graveCluster(b, seed);
                else if (k < 0.8) FieldDecor.iceShard(b, seed);
                else if (k < 0.92) FieldDecor.boulder(b, seed);
                else FieldDecor.pond(b, seed);
                out.add(b);
            }
        }
    }

    // ------------------------------------------------------------------ 망자의 길

    /**
     * 망자의 길: 원 남쪽에서 영역 어귀 (섬 길이 끝나는 자리 r − 6) 까지 (폭 5 · 6칸마다 뼈 기둥과 등이 번갈아). 2026-12-03 헬그린드를 없애 길이 어귀까지 이어지고,
     * 가장자리 흑암 벽돌 줄은 군데군데 (다른 보스 영역의 길처럼 곧은 테 없이).
     */
    static void avenue(Blueprint b, int R, int F) {
        int z0 = R + 2;
        int z1 = F - 6;
        b.air(-3, 1, z0, 3, 4, z1);
        b.fill(-2, 0, z0, 2, 0, z1, "minecraft:polished_deepslate|minecraft:deepslate_tiles|minecraft:cracked_deepslate_tiles|minecraft:deepslate_tiles");
        for (int z = z0; z <= z1; z++) {
            for (int x : new int[] {-3, 3}) if (FieldNoise.hash(x, z, 209) < 0.62) b.set(x, 0, z, "minecraft:polished_blackstone_bricks");
        }
        int i = 0;
        for (int z = z0 + 3; z <= z1 - 2; z += 6, i++) {
            for (int x : new int[] {-4, 4}) {
                if (i % 2 == 0) {
                    b.fill(x, 1, z, x, 4, z, "minecraft:bone_block[axis=y]");
                    b.set(x, 5, z, SKULL);
                } else {
                    b.fill(x, 1, z, x, 2, z, "minecraft:polished_blackstone_wall");
                    b.set(x, 3, z, SOUL_LANTERN);
                }
            }
        }
    }

    // ------------------------------------------------------------------ 무덤 들

    /** 망자의 길 양쪽 무덤 (줄마다 조금씩 어긋남 · 비석 셋 가지 · 무덤 앞 흙 · 켠 양초 · 영혼 불) */
    static void graves(List<Blueprint> bps, int sx, int g, int sz, int R) {
        Blueprint b = new Blueprint(sx, g, sz, "south");
        for (int row = 0, z = R + 8; z <= 62; z += 4, row++) {
            for (int side : new int[] {-1, 1}) {
                for (int k = 0; k < 14; k++) {
                    int x = side * (8 + k * 3 + (row % 2));
                    if (Math.hypot(x, z) > 72) continue;
                    double h = FieldNoise.hash(sx + x, sz + z, 61);
                    if (h < 0.28) continue;
                    int kind = (int) (FieldNoise.hash(sx + x, sz + z, 62) * 5);
                    switch (kind) {
                        case 0 -> {
                            b.set(x, 1, z, "minecraft:cobbled_deepslate_wall");
                            b.set(x, 2, z, "minecraft:deepslate_tile_slab[type=bottom]");
                        }
                        case 1 -> {
                            b.set(x, 1, z, "minecraft:deepslate_brick_wall");
                            b.set(x, 2, z, "minecraft:deepslate_brick_wall");
                            b.set(x - 1, 2, z, "minecraft:deepslate_brick_wall");
                            b.set(x + 1, 2, z, "minecraft:deepslate_brick_wall");
                            b.set(x, 3, z, "minecraft:deepslate_brick_wall");
                        }
                        case 2 -> b.set(x, 1, z, "minecraft:polished_blackstone_wall");
                        case 3 -> {
                            b.set(x, 1, z, "minecraft:mossy_stone_brick_wall");
                            b.set(x, 2, z, "minecraft:mossy_stone_brick_slab[type=bottom]");
                        }
                        default -> b.set(x, 1, z, "minecraft:cobbled_deepslate_stairs[facing=south,half=bottom]");
                    }
                    // 무덤 흙 (비석 남쪽 두 칸)
                    b.set(x, 0, z + 1, h > 0.8 ? "minecraft:soul_soil" : "minecraft:coarse_dirt");
                    b.set(x, 0, z + 2, h > 0.8 ? "minecraft:soul_soil" : "minecraft:rooted_dirt");
                    double c = FieldNoise.hash(sx + x, sz + z, 63);
                    if (c < 0.16) b.set(x, 1, z + 1, "minecraft:white_candle[candles=" + (1 + (int) (c * 18)) + ",lit=true]");
                    else if (c > 0.93 && h > 0.8) b.set(x, 1, z + 2, "minecraft:soul_fire");
                    else if (c > 0.86) b.set(x, 1, z + 2, "minecraft:skeleton_skull[rotation=" + (int) (c * 97 % 16) + "]");
                }
            }
        }
        bps.add(b);
    }

    // ------------------------------------------------------------------ 마른 나무 · 갈비뼈

    /** 영역 둘레의 마른 창백한 나무 (원 · 길 · 무덤 · 거상 · 열주 · 갈비뼈를 피해 — 제 땅 높이) */
    static void deadTrees(FieldTerrain t, List<Blueprint> bps, int sx, int sz, int R, int field) {
        FieldTerrain.Column c = new FieldTerrain.Column();
        int made = 0;
        for (int i = 0; i < 600 && made < 80; i++) {
            double a = FieldNoise.hash(i, 11, 71) * Math.PI * 2;
            double r = R + 14 + FieldNoise.hash(i, 12, 72) * (field + 40 - R - 14);
            int x = sx + (int) Math.round(Math.cos(a) * r);
            int z = sz + (int) Math.round(Math.sin(a) * r);
            int dx = x - sx;
            int dz = z - sz;
            // (2026-12-03 궁전 · 헬그린드를 없앰 — 그 자리도 나무가 이어짐)
            if (Math.abs(dx) < 12 && dz > 0) continue; // 망자의 길 · 섬 길
            if (dz > R + 4 && dz < 64 && Math.abs(dx) < 50) continue; // 무덤 들 (따로 몇 그루)
            if (Math.abs(Math.abs(dx) - 14) < 7 && Math.abs(dz + 27) < 8) continue; // 거상 둘
            if (Math.abs(dx) < 15 && dz < -24 && dz > RIFT_Z - 28) continue; // 2026-12-20 대균열 틈 (7장)
            if (Math.abs(dx + 52) < 12 && Math.abs(dz - 8) < 12) continue; // 갈비뼈
            if (Math.abs(dz) < 24 && Math.abs(dx) > 30 && Math.abs(dx) < 54) continue; // 열주 · 동서 길
            t.sample(x, z, c);
            if (!c.land() || c.hasWater() || (c.flags & (FieldTerrain.ROAD | FieldTerrain.RIVER | FieldTerrain.LANDING)) != 0 || c.coast < 10) continue;
            Blueprint b = new Blueprint(x, c.ground, z, "south");
            paleTree(b, 7 + (int) (FieldNoise.hash(i, 13, 73) * 6), i);
            bps.add(b);
            made++;
        }
        // 무덤 들 사이 몇 그루
        for (int[] p : new int[][] {{-48, 42}, {47, 44}, {-14, 52}, {15, 60}, {-52, 62}, {54, 60}}) {
            Blueprint b = new Blueprint(sx + p[0], ground(t, sx + p[0], sz + p[1]), sz + p[1], "south");
            paleTree(b, 8 + Math.abs(p[0]) % 4, p[0] * 7 + p[1]);
            bps.add(b);
        }
    }

    /**
     * 마른 창백한 나무: 줄기 (창백한 참나무 — 위 1/3 에서 한 번 꺾임) · 비스듬히 위로 뻗는 굵은 가지 셋 ~ 넷 (나무 껍질 블록으로 이어짐) · 가지 끝 잔가지 ·
     * 늘어진 창백한 이끼 · 드문 잎 (CI 46155552968: 가지가 수평이라 십자가처럼 보였음)
     */
    static void paleTree(Blueprint b, int h, int seed) {
        paleTree(b, h, seed, false);
    }

    /** leafy = 2026-11-29 숲의 반쯤: 가지 끝마다 창백한 참나무 잎 무리 (구멍 숭숭 · 밑에 늘어진 이끼) — 마른 나무만이면 숲이 막대기 밭처럼 보임 */
    static void paleTree(Blueprint b, int h, int seed, boolean leafy) {
        String log = "minecraft:pale_oak_log[axis=y]";
        String wood = "minecraft:pale_oak_wood";
        double lean = FieldNoise.hash(seed, 3, 70) * Math.PI * 2;
        int kink = Math.max(3, h * 2 / 3);
        int tx = 0;
        int tz = 0;
        for (int y = 0; y <= h; y++) {
            if (y == kink) {
                tx = (int) Math.round(Math.cos(lean));
                tz = (int) Math.round(Math.sin(lean));
                b.set(tx, y - 1, tz, wood);
            }
            b.set(tx, y, tz, y < kink ? log : wood);
        }
        b.set(0, 0, 0, "minecraft:pale_moss_block");
        for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) if (FieldNoise.hash(seed, d[0] * 3 + d[1], 69) < 0.6) b.set(d[0], 1, d[1], wood);
        int arms = 3 + (int) (FieldNoise.hash(seed, 1, 74) * 2);
        for (int k = 0; k < arms; k++) {
            double a = (k + FieldNoise.hash(seed, k, 75) * 0.7) * Math.PI * 2 / arms;
            double ux = Math.cos(a);
            double uz = Math.sin(a);
            int y0 = h / 2 + (int) Math.round((double) k * (h - h / 2) / arms);
            boolean upper = y0 >= kink;
            double px = upper ? tx : 0;
            double pz = upper ? tz : 0;
            double py = y0;
            int len = 3 + (int) (FieldNoise.hash(seed, k, 76) * 3);
            double rise = 0.55 + FieldNoise.hash(seed, k, 77) * 0.5;
            int lx = (int) Math.round(px);
            int ly = y0;
            int lz = (int) Math.round(pz);
            for (int s = 1; s <= len; s++) {
                px += ux;
                pz += uz;
                py += rise;
                int cx = (int) Math.round(px);
                int cy = (int) Math.round(py);
                int cz = (int) Math.round(pz);
                if (cy > ly) b.set(cx, ly, cz, wood); // 비스듬한 이음
                b.set(cx, cy, cz, wood);
                lx = cx;
                ly = cy;
                lz = cz;
                if (!leafy && s == len / 2 + 1 && FieldNoise.hash(seed, k * 5 + s, 78) < 0.5) b.set(cx, cy + 1, cz, "minecraft:pale_oak_fence");
            }
            // 끝: 잔가지 (위로 — 잎 무리 단 나무는 없음: 흰 막대가 잎 위로 솟아 양초처럼 보였음) · 늘어진 이끼 · 드문 잎
            if (!leafy) {
                b.set(lx, ly + 1, lz, "minecraft:pale_oak_fence");
                if (FieldNoise.hash(seed, k, 79) < 0.5) b.set(lx, ly + 2, lz, "minecraft:pale_oak_fence");
            }
            if (FieldNoise.hash(seed, k, 80) < 0.7) {
                b.set(lx, ly - 1, lz, "minecraft:pale_hanging_moss[tip=false]");
                b.set(lx, ly - 2, lz, "minecraft:pale_hanging_moss[tip=true]");
            }
            if (leafy) {
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        for (int dy = 0; dy <= 2; dy++) {
                            double rr = Math.hypot(dx, dz) + Math.abs(dy - 1) * 0.9;
                            if (rr > 2.3 || FieldNoise.hash(seed + dx * 7 + dy, k * 11 + dz, 83) < 0.22) continue;
                            if (dx == 0 && dz == 0 && dy == 0) continue;
                            b.set(lx + dx, ly + dy, lz + dz, "minecraft:pale_oak_leaves[persistent=true]");
                        }
                        if (Math.hypot(dx, dz) >= 1.5 && FieldNoise.hash(seed - dx, k + dz * 5, 84) < 0.2) {
                            b.set(lx + dx, ly - 1, lz + dz, "minecraft:pale_hanging_moss[tip=true]");
                        }
                    }
                }
            } else if (FieldNoise.hash(seed, k, 81) < 0.3) {
                b.set(lx, ly + 1, lz, "minecraft:pale_oak_leaves[persistent=true]");
                b.set(lx + (ux > 0 ? 1 : -1), ly + 1, lz, "minecraft:pale_oak_leaves[persistent=true]");
            }
        }
        if (!leafy) b.set(tx, h + 1, tz, "minecraft:pale_oak_fence");
    }

    /** 거인의 갈비뼈: 등뼈 (동서) · 양쪽 갈비 여덟 쌍 (반원) · 머리뼈 (동쪽 끝 — 눈구멍) */
    static void ribcage(Blueprint b) {
        b.air(-10, 1, -8, 12, 10, 8);
        b.fill(-9, 1, 0, 8, 1, 0, "minecraft:bone_block[axis=x]");
        for (int i = 0; i < 8; i++) {
            int x = -8 + i * 2;
            double rad = 5.5 - Math.abs(i - 3.5) * 0.45;
            for (int side : new int[] {-1, 1}) {
                for (int s = 0; s <= 12; s++) {
                    double a = Math.PI * s / 12;
                    int z = side * (int) Math.round(Math.sin(a) * rad * 0.9 + 0.4);
                    int y = 1 + (int) Math.round((1 - Math.cos(a)) * rad * 0.62);
                    if (s > 10 && FieldNoise.hash(i, side, 79) < 0.5) break; // 부러진 끝
                    b.set(x, y, z, "minecraft:bone_block[axis=y]");
                }
            }
        }
        // 머리뼈
        b.fill(9, 1, -2, 12, 4, 2, "minecraft:bone_block[axis=y]");
        b.fill(13, 1, -1, 14, 2, 1, "minecraft:bone_block[axis=x]");
        b.set(12, 3, -1, "minecraft:black_concrete");
        b.set(12, 3, 1, "minecraft:black_concrete");
        b.set(13, 3, -1, "minecraft:air");
        b.set(13, 3, 1, "minecraft:air");
        b.fill(14, 1, -1, 14, 1, 1, "minecraft:bone_block[axis=z]");
        b.set(11, 5, -2, "minecraft:bone_block[axis=y]");
        b.set(11, 6, -3, "minecraft:bone_block[axis=y]");
        b.set(11, 5, 2, "minecraft:bone_block[axis=y]");
        b.set(11, 6, 3, "minecraft:bone_block[axis=y]");
        b.set(0, 0, 2, "minecraft:soul_soil");
        b.set(0, 1, 2, "minecraft:soul_fire");
        b.set(-3, 1, -2, "minecraft:skeleton_skull[rotation=5]");
    }

    // ------------------------------------------------------------------ 대균열 틈 (7장)

    /** 틈 가운데 줄 (원 가운데에서 z — 북쪽 = −) · 헬이 서는 자리 (틈을 등지고 남쪽을 봄) */
    public static final int RIFT_Z = -35;
    public static final double HEL_Z = -28.5;

    /**
     * 2026-12-20 7장 「망자의 여왕」 대균열 틈 (사용자 카드 "모두에게 늘 (Recommended)" — 헬이 30년 동안 망자의 손으로 붙잡은 틈): 원 북쪽 거상 둘 사이 땅이
     * 남북으로 꺾이며 갈라짐 — 금 안은 한 칸 아래 우는 흑요석 (보랏빛 눈물) · 가장자리 흑요석 · 검은 콘크리트 · 깨진 심층암 타일, 둘레 흩어진 뼈 · 해골 · 영혼 흙.
     * 허공의 찢어진 틈 (표시 엔티티) · 틈 가장자리를 쥔 거대한 망자의 손 (3D 배우) · 헬 (NPC 32 의 몸) 은 게임 쪽 (field.HelRift — 자리표 hel_rift).
     */
    static void rift(Blueprint b) {
        int cz = RIFT_Z;
        for (int z = cz + 5; z >= cz - 13; z--) {
            double t = z - cz;
            double mid = Math.sin(z * 0.55) * 0.9 + Math.sin(z * 1.3) * 0.35;
            double half = Math.max(0.35, 1.75 - Math.abs(t + 1) * 0.11);
            for (int x = -5; x <= 5; x++) {
                double d = Math.abs(x - mid);
                double n = FieldNoise.hash(x, z, 1207);
                // 금 둘레는 눈 (Snow 조각 — 땅 위 한 겹) 을 걷음: 금이 눈에 덮이지 않게
                if (d <= half + 2.6) b.set(x, 1, z, "minecraft:air");
                if (d <= half) {
                    b.set(x, 0, z, "minecraft:air");
                    b.set(x, -1, z, n < 0.62 ? "minecraft:crying_obsidian" : "minecraft:obsidian");
                    b.set(x, -2, z, "minecraft:obsidian");
                } else if (d <= half + 1.3) {
                    b.set(x, 0, z, n < 0.35 ? "minecraft:obsidian" : n < 0.7 ? "minecraft:black_concrete" : "minecraft:cracked_deepslate_tiles");
                } else if (d <= half + 2.4 && n < 0.45) {
                    b.set(x, 0, z, n < 0.2 ? "minecraft:soul_soil" : "minecraft:cracked_deepslate_tiles");
                }
            }
        }
        // 틈 둘레: 흩어진 뼈 · 해골 · 꺼진 양초
        int[][] bones = {{-6, cz + 3}, {5, cz + 1}, {-7, cz - 4}, {6, cz - 6}, {-4, cz - 10}, {4, cz - 11}, {-8, cz + 1}};
        for (int i = 0; i < bones.length; i++) {
            int x = bones[i][0];
            int z = bones[i][1];
            b.set(x, 1, z, i % 3 == 0 ? "minecraft:skeleton_skull[rotation=" + (i * 5 % 16) + "]" : i % 3 == 1 ? "minecraft:bone_block[axis=x]" : "minecraft:bone_block[axis=z]");
        }
        b.mark("hel_rift", 0.5, 1, cz + 0.5, "south");
        b.mark("npc_32", 0.5, 1, HEL_Z, "south");
    }

    // ------------------------------------------------------------------ 걀라르 다리

    /**
     * 걀라르 다리 (남북 — Blueprint 가 돌림): 갑판 폭 7 (가운데 금박 흑암 줄 · 가장자리 금 띠) · 둥근 금빛 지붕 (4칸마다 검은 갈비 — 갈비 사이 옆은 열려
     * 협곡과 폭포가 보임) · 두 끝의 문. 밑: 협곡 바닥에서 선 기둥 (물가 바로 밖 · 8칸마다) 과 기둥 사이 둥근 아치 (gnd = 축을 따라 갑판에서 땅까지 높이 차,
     * 칸 −half … half).
     */
    static void gjallar(Blueprint b, int half, int w, int[] gnd) {
        String gold = "minecraft:gold_block|minecraft:gold_block|minecraft:gold_block|minecraft:raw_gold_block";
        String dark = "minecraft:polished_blackstone_bricks";
        b.air(-4, 1, -half, 4, 9, half);
        // 칸 나누기: 기둥 (P) · 땅에 닿음 (S) · 빈 곳 (O — 아치)
        char[] kind = new char[2 * half + 1];
        for (int z = -half; z <= half; z++) kind[z + half] = gnd[z + half] >= -4 ? 'S' : 'O';
        for (int sgn : new int[] {-1, 1}) {
            for (int p = w + 2; p < half - 1; p += 8) {
                if (gnd[sgn * p + half] >= -4) break;
                for (int d = -1; d <= 1; d++) kind[sgn * p + d + half] = 'P';
            }
        }
        int z0 = -half;
        while (z0 <= half) {
            char k = kind[z0 + half];
            int z1 = z0;
            while (z1 + 1 <= half && kind[z1 + 1 + half] == k) z1++;
            for (int z = z0; z <= z1; z++) {
                int gy = gnd[z + half];
                if (k == 'P') {
                    b.fill(-3, gy - 2, z, 3, -2, z, "minecraft:polished_deepslate|minecraft:deepslate_tiles|minecraft:deepslate_tiles");
                    b.fill(-4, gy - 2, z, -4, -4, z, "minecraft:deepslate_bricks");
                    b.fill(4, gy - 2, z, 4, -4, z, "minecraft:deepslate_bricks");
                    b.fill(-5, -2, z, 5, -2, z, dark);
                } else if (k == 'S') {
                    if (gy < -1) b.fill(-3, gy, z, 3, -2, z, "minecraft:deepslate_bricks|minecraft:deepslate_tiles");
                } else {
                    double m = (z0 + z1) / 2.0;
                    double ra = (z1 - z0 + 1) / 2.0;
                    double tt = z - m;
                    int under = -3 - (int) Math.round(ra - Math.sqrt(Math.max(0, ra * ra - tt * tt)));
                    b.fill(-3, under, z, 3, -2, z, "minecraft:deepslate_bricks|minecraft:deepslate_tiles|minecraft:deepslate_bricks");
                    b.set(-3, under, z, dark);
                    b.set(3, under, z, dark);
                    b.fill(-2, under, z, 2, under, z, dark);
                }
            }
            // 기둥 위 발코니 등
            if (k == 'P') {
                int mz = (z0 + z1) / 2;
                for (int x : new int[] {-5, 5}) {
                    b.set(x, -1, mz, dark);
                    b.set(x, 0, mz, "minecraft:polished_blackstone_wall");
                    b.set(x, 1, mz, SOUL_LANTERN);
                }
            }
            z0 = z1 + 1;
        }
        for (int z = -half; z <= half; z++) {
            boolean rib = Math.floorMod(z, 4) == 0 || Math.abs(z) >= half - 1;
            // 갑판 (두께 2) · 금 띠 (가장자리)
            b.fill(-3, -1, z, 3, 0, z, dark);
            b.set(0, 0, z, "minecraft:gilded_blackstone");
            b.set(-1, 0, z, "minecraft:polished_blackstone");
            b.set(1, 0, z, "minecraft:polished_blackstone");
            b.set(-4, -1, z, "minecraft:gold_block");
            b.set(4, -1, z, "minecraft:gold_block");
            b.set(-4, 0, z, "minecraft:polished_blackstone_brick_slab[type=bottom]");
            b.set(4, 0, z, "minecraft:polished_blackstone_brick_slab[type=bottom]");
            String shell = rib ? dark : gold;
            if (rib) {
                b.fill(-4, 1, z, -4, 3, z, dark);
                b.fill(4, 1, z, 4, 3, z, dark);
            } else b.set(-4, 1, z, "minecraft:polished_blackstone_wall");
            if (!rib) b.set(4, 1, z, "minecraft:polished_blackstone_wall");
            // 둥근 지붕: (±4, 4 · 5) → (±3, 6) → (−2 … 2, 7) → 마루 (0, 8)
            b.set(-4, 4, z, shell);
            b.set(4, 4, z, shell);
            b.set(-4, 5, z, shell);
            b.set(4, 5, z, shell);
            b.set(-3, 6, z, shell);
            b.set(3, 6, z, shell);
            b.fill(-2, 7, z, 2, 7, z, shell);
            b.set(0, 8, z, rib ? "minecraft:polished_blackstone_brick_slab[type=bottom]" : "minecraft:gold_block");
            if (rib) {
                b.set(-3, 5, z, "minecraft:polished_blackstone_brick_stairs[facing=west,half=top]");
                b.set(3, 5, z, "minecraft:polished_blackstone_brick_stairs[facing=east,half=top]");
                b.set(-2, 6, z, "minecraft:polished_blackstone_brick_stairs[facing=west,half=top]");
                b.set(2, 6, z, "minecraft:polished_blackstone_brick_stairs[facing=east,half=top]");
            } else if (Math.floorMod(z, 8) == 2) {
                b.set(0, 6, z, CHAIN);
                b.set(0, 5, z, SOUL_HANG);
            }
        }
        // 2026-12-20 7장 자리표: 두 끝 (갑판 위) · 남쪽 어귀 안의 하랄 (31 — 30년 전에도 여기서 발이 멈춤) · 다리 양옆에 늘어선 망자
        // (공격하지 않고 너를 봄 — 게임 쪽 field.HelRift 가 뼈 몸 배우로 세움)
        b.mark("ch7_bridge_s", 0.5, 1, half - 0.5, "north");
        b.mark("ch7_bridge_n", 0.5, 1, -half + 0.5, "south");
        b.mark("npc_31", -1.5, 1, half - 1.5, "north");
        for (int z = half - 6; z >= -half + 3; z -= 4) {
            b.mark("ch7_dead", -2.5, 1, z + 0.5, "east");
            b.mark("ch7_dead", 3.5, 1, z + 0.5, "west");
        }
        // 두 끝의 문: 굵은 기둥 · 금 · 뼈 뿔 · 영혼 랜턴
        for (int side : new int[] {-1, 1}) {
            int z = side * half;
            for (int x : new int[] {-5, 5}) {
                b.fill(x, -1, z, x, 9, z, dark);
                b.set(x, 10, z, "minecraft:gold_block");
                b.set(x, 11, z, "minecraft:bone_block[axis=y]");
                b.set(x + (x < 0 ? -1 : 1), 12, z, "minecraft:bone_block[axis=y]");
                b.set(x, 4, z + side, SOUL_LANTERN);
                b.set(x, 3, z + side, "minecraft:polished_blackstone_wall");
            }
            b.fill(-4, 9, z, 4, 9, z, dark);
            b.set(0, 9, z, "minecraft:chiseled_polished_blackstone");
            b.set(0, 10, z, "minecraft:gold_block");
        }
    }

    // ------------------------------------------------------------------ 흐베르겔미르 (굘 강의 샘 · 폭포)

    /**
     * 강 첫 점 위의 떠 있는 바위: 위는 샘 (물 고인 웅덩이 · 얼음 · 창백한 이끼), 강 쪽 (p1 방향) 가장자리에서 물이 협곡 강으로 떨어짐 (폭 5 — 떨어지는 물
     * 칸을 그대로 놓음: 물 블록이 흐름을 다시 셈해도 같은 모양). 밑은 뾰족한 덩이 · 얼음 고드름. 폭포 밑에 물보라 자리 (mist).
     */
    static void spring(List<Blueprint> bps, List<Blueprint.Mark> marks, FieldTerrain t, double[] p0, double[] p1) {
        int sea = t.plan().sea;
        double len = Math.hypot(p1[0] - p0[0], p1[1] - p0[1]);
        double ux = (p1[0] - p0[0]) / len;
        double uz = (p1[1] - p0[1]) / len;
        boolean alongX = Math.abs(ux) >= Math.abs(uz);
        // 바위 가운데: 첫 점에서 강 반대쪽으로 9칸, 반지름 11 → 폭포 (가장자리 바깥 한 칸) 가 첫 점 곁 물 위
        int rad = 11;
        int cx = (int) Math.round(p0[0] - ux * 9);
        int cz = (int) Math.round(p0[1] - uz * 9);
        int top = sea + 50;
        Blueprint b = new Blueprint(cx, top, cz, alongX ? (ux > 0 ? "south" : "north") : (uz > 0 ? "west" : "east"));
        // 설계 좌표: +x = 강 쪽 (south 돌림이면 동쪽)
        for (int x = -rad - 1; x <= rad + 1; x++) {
            for (int z = -rad - 1; z <= rad + 1; z++) {
                double wob = rad * (0.86 + 0.18 * FieldNoise.hash(cx + x * 3, cz + z * 3, 81));
                double r = Math.hypot(x, z);
                if (r > wob) continue;
                double k = 1 - (r / wob) * (r / wob);
                int bottom = -2 - (int) Math.round(rad * 1.35 * Math.pow(k, 1.5) + 3 * FieldNoise.hash(cx + x, cz + z, 82));
                b.fill(x, bottom, z, x, -1, z, "minecraft:deepslate|minecraft:tuff|minecraft:cobbled_deepslate|minecraft:deepslate|minecraft:calcite");
                b.set(x, 0, z, r > wob - 1.3 ? "minecraft:cobbled_deepslate|minecraft:tuff" : "minecraft:pale_moss_block|minecraft:moss_block|minecraft:pale_moss_block");
                if (r > wob - 1.2 && FieldNoise.hash(cx + x, cz + z, 83) < 0.3) b.set(x, 1, z, "minecraft:pale_moss_carpet[bottom=true]");
                // 밑 고드름 (얼음 기둥)
                if (k > 0.2 && FieldNoise.hash(cx + x, cz + z, 84) < 0.06) {
                    int ice = 2 + (int) (FieldNoise.hash(cx + x, cz + z, 85) * 5);
                    b.fill(x, bottom - ice, z, x, bottom - 1, z, "minecraft:packed_ice");
                }
                // 가장자리에서 늘어진 창백한 이끼
                if (r > wob - 1.5 && FieldNoise.hash(cx + x, cz + z, 86) < 0.22) {
                    b.set(x, bottom - 1, z, "minecraft:pale_hanging_moss[tip=false]");
                    b.set(x, bottom - 2, z, "minecraft:pale_hanging_moss[tip=true]");
                }
            }
        }
        // 샘 웅덩이 (가운데 반지름 4) · 둘레 푸른 얼음 · 물길 (강 쪽 가장자리까지 폭 5)
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                double r = Math.hypot(x, z);
                if (r <= 3.8) {
                    b.set(x, 0, z, "minecraft:water");
                    b.set(x, -1, z, "minecraft:water");
                    b.set(x, -2, z, "minecraft:blue_ice");
                } else if (r <= 4.9 && FieldNoise.hash(cx + x, cz + z, 87) < 0.5) b.set(x, 1, z, "minecraft:blue_ice|minecraft:packed_ice");
            }
        }
        int lip = rad - 1;
        for (int x = 3; x <= lip; x++) {
            for (int z = -2; z <= 2; z++) {
                b.set(x, 0, z, "minecraft:water");
                b.set(x, -1, z, "minecraft:deepslate");
                b.set(x, 1, z, "minecraft:air");
            }
            b.set(x, 1, -3, "minecraft:cobbled_deepslate_wall");
            b.set(x, 1, 3, "minecraft:cobbled_deepslate_wall");
        }
        // 가장자리 바깥: 넘치는 물 (흐르는 1) · 떨어지는 물 기둥 (강 물 높이 바로 위까지)
        int fallX = lip + 1;
        int bottomY = sea + 1 - top;
        for (int z = -2; z <= 2; z++) {
            b.air(fallX, bottomY, z, fallX + 1, 1, z);
            b.set(fallX, 0, z, "minecraft:water[level=1]");
            b.fill(fallX, bottomY, z, fallX, -1, z, "minecraft:water[level=8]");
        }
        // 바위 아래 가장자리 (폭포 뒤 — 떨어지는 물과 바위 사이가 비지 않게 한 겹)
        for (int z = -2; z <= 2; z++) b.fill(lip, -6, z, lip, -1, z, "minecraft:deepslate|minecraft:tuff");
        b.mark("mist", fallX + 0.5, bottomY + 0.2, 0.5, "south");
        b.mark("mist_top", fallX + 0.5, 0.6, 0.5, "south");
        bps.add(b);
    }

    // ------------------------------------------------------------------ 눈

    /** 얇은 눈 (원 밖 · 반지름 from ~ to · 북쪽일수록 많이 — 땅 바로 위 한 겹). 건물 조각이 뒤에 덮음 */
    static final class Snow implements FieldBuild.Piece {
        final int sx;
        final int sz;
        final int g;
        final int from;
        final int to;

        Snow(int sx, int sz, int g, int from, int to) {
            this.sx = sx;
            this.sz = sz;
            this.g = g;
            this.from = from;
            this.to = to;
        }

        @Override
        public int minX() {
            return sx - to;
        }

        @Override
        public int maxX() {
            return sx + to;
        }

        @Override
        public int minZ() {
            return sz - to;
        }

        @Override
        public int maxZ() {
            return sz + to;
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            double r = Math.hypot(x - sx, z - sz);
            if (r < from || r > to || !ground.land() || ground.hasWater()) return;
            if ((ground.flags & (FieldTerrain.ROAD | FieldTerrain.RIVER)) != 0) return;
            double north = Math.max(0, Math.min(1, (sz + 10 - z) / 60.0));
            // 덩이진 눈 (2026-11-29: 낱칸 점이 소금처럼 보였음) — 가장자리만 조금 흩어짐
            double n = 0.5 + 0.5 * FieldDecor.NOISE.noise(x / 10.0 - 5, z / 10.0 + 3);
            double cut = 0.66 - north * 0.26;
            cut += 0.3 * (1 - Math.max(0, Math.min(1, (r - from) / 18.0))); // 원 가까이는 드문 덩이만
            if (n < cut - 0.03 || n < cut + 0.03 && FieldNoise.hash(x, z, 88) < 0.5) return;
            out.set(ground.ground + 1, n > 0.95 ? "minecraft:snow[layers=2]" : "minecraft:snow[layers=1]");
        }
    }
}
