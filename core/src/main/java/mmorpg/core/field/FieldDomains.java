package mmorpg.core.field;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Obj;
import mmorpg.core.Rules;

/**
 * 보스 영역 (2026-11-29 사용자: "이런 느낌으로 다른 섬도 하자" — 헬의 영역 (FieldHel) 처럼 보스마다 그 보스다운 땅). 보스 자리 (field.json r) 를 평평하게
 * 고른 터에: 싸움 원 (게임 쪽 ArenaThemes 바닥 · 싸움 구조물 — 반지름 R − 1 까지만, FieldExtras) · 원 밖으로 이어지다 섬 땅에 묻히는 같은 무늬의 바닥
 * ({@link Blend}) · 어귀에서 원까지 길 · 보스다운 조형물 (거대 허수아비 · 전갈 상 · 촉수 · 뿌리 · 해골 · 불꽃 검 …).
 * <p>
 * 같은 날 사용자 "보스쪽에 집 같은거 지우고 경계가 잘 안보이게 울타리 없애고 … 울타리 안에 있는 지형을 더 크게 경계가 오묘하게 띡하고 나오는게 아니라 자연스럽게
 * 연결되게" → 신전 건물 (헛간 · 저장탑 · 지구라트 · 둥근 신전 · 전당 · 해 · 달 탑 · 요새 · 대장간) · 문 · 길가 기둥 · 밭 울타리 · 원의 담장 · 울타리 ·
 * 가장자리를 없앰, 둘레에 고리처럼 늘어선 것은 흩뜨림.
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
                case "laeta" -> laeta(d);
                case "fortia" -> fortia(d);
                default -> {
                    continue;
                }
            }
            // 영역 가장자리 낱 꾸밈 (2026-12-03 — 고른 터 끝과 섬 흩뿌림 사이 빈 띠)
            fringe(t, s, d.bps);
            // 영역 바닥 (원 밖으로 이어짐) — 영역 조각보다 앞 (길 · 조형물이 덮음)
            pieces.add(new Blend(d));
            for (Blueprint b : d.bps) {
                pieces.add(b.piece("domain_" + s.boss()));
                marks.addAll(b.marks());
            }
            // 사진첩 자리표: 어귀 쪽 위 (view_*) 에서 원 가운데 조금 뒤 (look_*) 쪽 — 원 · 이어지는 바닥 · 조형물이 함께 보이게
            Blueprint v = new Blueprint(d.sx, d.g, d.sz, d.facing);
            v.mark("view_" + s.boss(), 0.5, 32, d.R + 24.5, "north"); // 사진첩 눈 자리 — 보이는 청크 (눈에서 약 5청크) 안에 원 뒤 조형물까지
            v.mark("look_" + s.boss(), 0.5, 0, -6.5, "north");
            marks.addAll(v.marks());
        }
    }

    static double h(int a, int b, int salt) {
        return FieldNoise.hash(a, b, salt);
    }

    /**
     * 섬 꾸밈 (FieldDecor · FieldIsles) 이 비워 둘 보스 자리 반지름: 2026-11-29 영역에서 건물 · 문을 뺀 뒤 자리 + 16 (영역 밖 숲 · 바위 · 흩뿌림이 가까이 와서
     * 영역이 섬 땅과 이어지게). 헬은 영역 둘레 건물 (헬그린드 성벽 · 열주 · 납골당) 때문에 자리 + 50 이었다가 2026-12-03 (사용자 "헬도 같이 하자") 납골당 ·
     * 긴 성벽을 빼고 같은 값.
     */
    public static double keepRadius(FieldPlan.Site s) {
        return s.r() <= 0 ? Math.max(40, s.r() + 50) : s.r() + 16;
    }

    /**
     * 섬 흩뿌림 · 바위 봉우리 · 숲이 비워 둘 반지름 (볼거리 자리 고르기는 {@link #keepRadius} 그대로 — 볼거리가 옮겨지지 않게). 2026-12-03 빈 곳 점검 (사용자 "채워"):
     * 자리 + 16 이면 고른 터 끝 (자리 r) 과 그 사이 띠가 비었음 (전갈 어귀 1,000칸² · 대지렁이 어귀 530칸²) → 자리 + 4 (빈터 바이옴이 자리 + 6 이라 흩뿌림은 그 밖부터),
     * 그 안쪽 띠는 {@link #fringe} 가 채움 (헬은 FieldHel.fringe — 헬헤임 흩뿌림과 같은 것).
     */
    public static double decorKeep(FieldPlan.Site s) {
        return s.r() <= 0 ? keepRadius(s) : s.r() + 4;
    }

    /** 영역 가장자리 낱 꾸밈 표 (보스마다 — 울타리 · 담 줄 · 기둥 줄처럼 경계로 보일 것은 없음) */
    static final java.util.Map<String, FieldIsles.Table> FRINGE = java.util.Map.ofEntries(
            java.util.Map.entry("scarecrow_king", new FieldIsles.Table("hay:18 pumpkins:16 scarecrow:10 bush_oak:16 rocks_moss:12 cart:6 log_oak:10 stump_oak:8 shrine:4")),
            java.util.Map.entry("scorpions", new FieldIsles.Table("bones_sand:20 deadbush_sand:20 rocks_sand:18 cactus:14 skull_sand:10 pillar_sand:10 ruin_sand:8")),
            java.util.Map.entry("great_worm", new FieldIsles.Table("rocks_red:22 bones_red:18 deadbush_red:18 cactus_red:12 hoodoo:10 pillar_red:10 ruin_red:10")),
            java.util.Map.entry("kraken", new FieldIsles.Table("driftwood:24 bones_sea:18 rocks_moss:22 cairn_cobble:12 log_spruce:12 bush_spruce:12")),
            java.util.Map.entry("jormungandr", new FieldIsles.Table("rocks_moss:26 driftwood:20 bones_sea:16 cairn_cobble:14 bush_spruce:12 log_spruce:12")),
            java.util.Map.entry("nidhogg", new FieldIsles.Table("rocks_snow:22 frozenbones:20 log_spruce:14 stump_spruce:14 cairn_cobble:14 iceshard:8 bush_spruce:8")),
            java.util.Map.entry("skoll_hati", new FieldIsles.Table("rocks_snow:24 frozenbones:18 iceshard:14 cairn_cobble:14 stump_spruce:12 log_spruce:10 shrine_soul:8")),
            java.util.Map.entry("ymir", new FieldIsles.Table("iceshard:26 rocks_snow:24 frozenbones:22 cairn_cobble:14 log_spruce:8 frostlamp:6")),
            java.util.Map.entry("void_knight", new FieldIsles.Table("boulder:22 crystal:18 vpillar:16 vspire:12 obsidian:14 vcrack:10 copse:8")),
            java.util.Map.entry("surtr", new FieldIsles.Table("lavavent:16 charred:20 rocks_basalt:24 obsidian:16 bones_soul:12 ruin_black:12")),
            // 2026-12-19 벼락맞이 터 (번개 나라 — 볏섬 · 작은 사당 · 이끼 바위 · 참나무 덤불)
            java.util.Map.entry("laeta", new FieldIsles.Table("hay:22 shrine:12 rocks_moss:18 bush_oak:18 stump_oak:10 log_oak:8")),
            // 2026-12-19 성벽 심장의 성지 (불 나라 — 붉은 바위 · 그을린 것 · 무너진 붉은 담 · 흑요석)
            java.util.Map.entry("fortia", new FieldIsles.Table("rocks_red:22 charred:18 ruin_red:14 obsidian:12 bones_red:10 deadbush_red:12")));

    /**
     * 영역 가장자리 (2026-12-03 빈 곳 점검 — 사용자 "채워"): 고른 터 끝 (자리 r − 2 ~ r + 7 — 조형물 · 밀밭 · 뿌리 아치는 r − 3 안쪽) 에 8칸 격자마다 (0.62) 보스다운 낱 꾸밈.
     * 길 · 강 · 물가는 비움. 빈터 바이옴 안이라 섬 흩뿌림이 들어오지 못하는 띠를 메움.
     */
    static void fringe(FieldTerrain t, FieldPlan.Site s, List<Blueprint> out) {
        FieldIsles.Table tb = FRINGE.get(s.boss());
        FieldPlan.Island is = t.plan().island(s.island());
        if (tb == null || is == null) return;
        FieldIsles.Ctx k = new FieldIsles.Ctx(t, out);
        double F = s.r();
        int cell = 8;
        int R = (int) Math.ceil(F + 8);
        for (int gx = (int) Math.floor((s.x() - R) / cell); gx <= (int) Math.floor((s.x() + R) / cell); gx++) {
            for (int gz = (int) Math.floor((s.z() - R) / cell); gz <= (int) Math.floor((s.z() + R) / cell); gz++) {
                double roll = h(gx, gz, 811);
                if (roll > 0.62) continue;
                int x = gx * cell + 2 + (int) (h(gx, gz, 812) * (cell - 4));
                int z = gz * cell + 2 + (int) (h(gx, gz, 813) * (cell - 4));
                double r = Math.hypot(x - s.x(), z - s.z());
                if (r < F - 2 || r > F + 7) continue;
                FieldTerrain.Column c = t.sample(x, z, k.c);
                if (c.island == null || !c.island.id().equals(is.id()) || !c.land() || c.hasWater() || c.coast < 6 || c.floatTop > c.floatBottom) continue;
                if ((c.flags & (FieldTerrain.ROAD | FieldTerrain.ROAD_EDGE | FieldTerrain.RIVER | FieldTerrain.LANDING)) != 0) continue;
                if (t.roadDistance(x, z) < 4) continue;
                int g = FieldIsles.foot(k, x, z, 1, 3);
                if (g < 0) continue;
                String face = FieldIsles.FACES[(int) (h(gx, gz, 814) * 4)];
                FieldIsles.place(k, is, tb.pick(roll / 0.62), x, g, z, face, gx * 7919 + gz * 31 + 17);
            }
        }
    }

    // ================================================================== 공통

    /** 원에서 어귀까지 길 (설계 z0 → z1 · 폭 2w+1 · 바깥 줄은 군데군데) — 위는 비움 */
    static void avenue(Blueprint b, int z0, int z1, int w, String floor) {
        b.air(-w, 1, z0, w, 5, z1);
        b.fill(-w + 1, 0, z0, w - 1, 0, z1, floor);
        // 가장자리 줄은 군데군데 (곧은 테 없이 — 2026-11-29 "경계가 잘 안보이게")
        for (int z = z0; z <= z1; z++) {
            for (int x : new int[] {-w, w}) if (h(x, z, 209) < 0.62) b.set(x, 0, z, floor);
        }
    }

    // ================================================================== 영역 바닥 (원 밖으로 이어짐)

    /** 원 밖 바닥 너비 (원 가장자리 R − 1 에서 — 둘레에 따라 0.78 ± 0.22 배) */
    static int blendWidth(int R, int F) {
        return Math.max(14, Math.min(30, F - R - 4));
    }

    /**
     * 영역 바닥 (2026-11-29 사용자 "울타리 없애고 … 지금 울타리 안에 있는 지형을 더 크게 경계가 오묘하게 띡하고 나오는게 아니라 자연스럽게 연결되게"): 싸움 원
     * 바닥 (게임 쪽 ArenaThemes — 반지름 R − 1 까지만 놓음, FieldExtras.Temple) 과 같은 재료 · 같은 무늬 식 ({@link #floor}) 의 땅이 원 밖으로 이어지다가
     * 둘레마다 다른 너비 · 잡음 덩이를 따라 섬 땅 (풀 · 모래 · 눈 …) 에 묻힘 — 원 가장자리 3 ~ 4칸은 빈틈 없이 (원이 보이지 않게), 바깥은 덩이 · 낱 블록.
     * 그 위 드문 보스다운 작은 것 ({@link #deco}). 칸마다 계산 (상자 없음) · 영역 조각보다 앞 (길 · 조형물이 덮음).
     */
    static final class Blend implements FieldBuild.Piece {
        final String boss;
        final int cx;
        final int cz;
        final int R;
        final int W;
        final double ph1;
        final double ph2;

        Blend(Dom d) {
            boss = d.s.boss();
            cx = d.sx;
            cz = d.sz;
            R = d.R;
            // 헬: 원 둘레가 무덤 들 (원 + 8 부터) · 열주 · 궁전 기단이라 좁게 (넓으면 무덤 들까지 돌판 광장이 됨)
            W = "hel".equals(boss) ? 16 : blendWidth(d.R, d.F);
            ph1 = h(cx, cz, 771) * 6.283;
            ph2 = h(cz, cx, 772) * 6.283;
        }

        @Override
        public int minX() {
            return cx - R - W - 2;
        }

        @Override
        public int maxX() {
            return cx + R + W + 2;
        }

        @Override
        public int minZ() {
            return cz - R - W - 2;
        }

        @Override
        public int maxZ() {
            return cz + R + W + 2;
        }

        /** 칸 (x, z) 의 바닥 무늬 세기 (1 = 빈틈 없음 · 0.5 아래 = 섬 땅) — 원 가장자리에서 멀수록 · 잡음 덩이를 따라 줄어듦 */
        double strength(int x, int z) {
            int dx = x - cx;
            int dz = z - cz;
            double r = Math.hypot(dx, dz);
            double e = R - 1;
            if (r <= e) return 1;
            double a = Math.atan2(dz, dx);
            double w = W * (0.78 + 0.13 * Math.sin(3 * a + ph1) + 0.09 * Math.sin(5 * a + ph2));
            double t = (r - e) / w;
            double n = FieldDecor.NOISE.fbm(x / 8.0 + cx * 0.013, z / 8.0 - cz * 0.017, 2);
            return 1 - t + 0.75 * n * Math.min(1, t / 0.3);
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            int dx = x - cx;
            int dz = z - cz;
            double r = Math.hypot(dx, dz);
            if (r <= R - 1 || r > R + W + 2) return;
            if (!ground.land() || ground.hasWater() || (ground.flags & (FieldTerrain.ROAD | FieldTerrain.RIVER | FieldTerrain.LANDING)) != 0) return;
            double v = strength(x, z);
            double p = h(x, z, 773);
            // 헬 (2026-12-03): 헬헤임 땅의 눈 (겉면 눈 블록 덩이) 은 바닥 띠 안에도 큰 잡음 덩이로 남김 — 검은 바닥이 원 둘레에 둥근 판으로 보이지 않게
            if ("hel".equals(boss) && ground.top == FieldTerrain.Surface.SNOW && !bare(x, z, v)) return;
            String f = floor(boss, dx, dz, x, z);
            if (v < 0.5) {
                // 덩이 밖: 드문 낱 블록 (흩어진 돌판 · 흙) — 바깥으로 갈수록 드묾
                if (v > 0.05 && p < 0.06 * (v - 0.05)) out.set(ground.ground, f);
                return;
            }
            if (r > R + 3 && p < 0.05 * (1 - v)) return; // 덩이 안 군데군데 섬 땅
            out.set(ground.ground, f);
            String d = r > R + 1.5 && h(x, z, 774) < 0.02 ? deco(boss, f, x, z) : null;
            if (d != null) out.set(ground.ground + 1, d);
            // 위에 얹힌 것 (2026-11-29 CI 46224880507 사진: 북쪽 섬은 바닐라 눈 한 겹이 이어 깐 바닥을 덮어 원만 둥글게 드러남 · 눈 가장자리가 원 테두리처럼 보임):
            // 원 가까이 (세기가 큰 곳) 는 눈 · 풀을 걷어 바닥이 보이고, 바깥으로 갈수록 잡음 덩이 · 낱칸으로 눈 · 풀이 남아 섬 땅과 섞임
            if (bare(x, z, v)) {
                if (d == null) out.set(ground.ground + 1, "minecraft:air");
                out.set(ground.ground + 2, "minecraft:air"); // 두 칸 풀 윗동
            }
        }

        /** 바닥 위 눈 · 풀을 걷을 칸 */
        boolean bare(int x, int z, double v) {
            if ("hel".equals(boss)) {
                // 헬 (2026-12-03): 땅 덮개 눈 (흰 덩이) 과 검은 바닥의 대비가 커서 다른 보스처럼 걷으면 원 둘레가 둥근 검은 띠로 보임 (core 미리 보기) →
                // 큰 잡음 덩이로 걷음 (원 가까이도 눈 덩이가 군데군데 남고, 멀리도 걷힌 곳이 군데군데)
                return v + 0.5 * FieldDecor.NOISE.fbm(x / 7.0 + 5.3, z / 7.0 - 2.9, 2) >= 0.75;
            }
            double s = v + 0.2 * FieldDecor.NOISE.fbm(x / 6.0 + 5.3, z / 6.0 - 2.9, 2);
            if (s < 0.54) return false;
            return h(x, z, 775) >= 0.3 * Math.max(0, Math.min(1, (0.85 - v) / 0.35));
        }
    }

    /** 사암 · 바위 무늬 (ArenaThemes.desertPatch 와 같은 식 — 원 안 무늬가 밖으로 이어지게) */
    static double desertPatch(double dx, double dz, double k) {
        return Math.sin(dx * 0.62 + k) + Math.sin(dz * 0.55 + k * 2.1) + Math.sin((dx - dz) * 0.37 + k * 0.7);
    }

    static double sunkenPatch(double dx, double dz, double k) {
        return Math.sin(dx * 0.58 + k) + Math.sin(dz * 0.51 + k * 2.1) + Math.sin((dx + dz) * 0.33 + k * 0.7);
    }

    static double islePatch(double dx, double dz, double k) {
        return Math.sin(dx * 0.61 + k) + Math.sin(dz * 0.47 + k * 2.3) + Math.sin((dx - dz) * 0.37 + k * 0.9);
    }

    static double rootsPatch(double dx, double dz, double k) {
        return Math.sin(dx * 0.53 + k) + Math.sin(dz * 0.49 + k * 2.1) + Math.sin((dx + dz) * 0.31 + k * 0.7);
    }

    static double snowPatch(double dx, double dz, double k) {
        return Math.sin(dx * 0.47 + k) + Math.sin(dz * 0.53 + k * 2.3) + Math.sin((dx - dz) * 0.29 + k * 0.9);
    }

    static double muspelPatch(double dx, double dz, double k) {
        return Math.sin(dx * 0.31 + k) + Math.sin(dz * 0.37 + k * 2.3) + Math.sin((dx + dz) * 0.21 + k * 0.9);
    }

    /**
     * 영역 바닥 블록 (원 중심 기준 dx · dz — 게임 쪽 ArenaThemes 의 그 보스 바닥 칠하기 가운데 "들판" 갈래와 같은 재료 · 같은 무늬 식, 원 안의 길 · 고리 · 단 같은
     * 그린 무늬는 빼고). x · z = 세계 칸 (낱칸 굴림).
     */
    static String floor(String boss, int dx, int dz, int x, int z) {
        double q = h(x, z, 761);
        return switch (boss) {
            // 갈아엎은 밭 (회백토 · 거친 흙 — z 네 칸마다 두 줄씩)
            case "scarecrow_king" -> q < 0.05 ? "minecraft:rooted_dirt" : Math.floorMod(dz, 4) < 2 ? "minecraft:podzol" : "minecraft:coarse_dirt";
            // 서쪽 모래 (사암 조각) · 동쪽 바위 (안산암 · 자갈 · 조약돌), 가운데 줄 둘레는 섞임
            case "scorpions" -> {
                boolean west = dx < 0;
                if (h(x, z, 762) < Math.max(0, (6 - Math.abs(dx)) / 12.0)) yield west ? (q < 0.5 ? "minecraft:cobblestone" : "minecraft:gravel") : "minecraft:sand";
                if (west) {
                    if (desertPatch(dx, dz, 1.3) > 1.5) yield "minecraft:sandstone";
                    yield q < 0.02 ? "minecraft:red_sand" : "minecraft:sand";
                }
                if (desertPatch(dx, dz, 2.7) > 1.2) yield "minecraft:andesite";
                if (desertPatch(dx, dz, 4.1) < -1.6) yield "minecraft:gravel";
                yield q < 0.08 ? "minecraft:cobblestone" : "minecraft:stone";
            }
            // 프리즈머린 · 모래 · 자갈 퇴적
            case "kraken" -> {
                if (sunkenPatch(dx, dz, 1.7) > 1.45) yield q < 0.3 ? "minecraft:gravel" : "minecraft:sand";
                yield q < 0.06 ? "minecraft:dark_prismarine" : q < 0.1 ? "minecraft:prismarine_bricks" : "minecraft:prismarine";
            }
            // 체크무늬 돌판 (3칸 — ArenaThemes.deepTile)
            case "great_worm" -> {
                int i = Math.floorDiv(dx + 1, 3);
                int j = Math.floorDiv(dz + 1, 3);
                boolean dark = Math.floorMod(i + j, 2) == 0;
                yield q < 0.06 ? "minecraft:cracked_deepslate_tiles" : dark ? "minecraft:deepslate_tiles" : "minecraft:polished_tuff";
            }
            // 윤나는 안산암 · 이끼 낀 돌 조각
            case "jormungandr" -> {
                if (islePatch(dx, dz, 2.1) > 1.5) yield q < 0.5 ? "minecraft:andesite" : "minecraft:mossy_stone_bricks";
                yield q < 0.08 ? "minecraft:cracked_stone_bricks" : q < 0.16 ? "minecraft:mossy_cobblestone" : "minecraft:polished_andesite";
            }
            // 뿌리 흙 · 이끼 · 진흙 · 회백토
            case "nidhogg" -> {
                if (rootsPatch(dx, dz, 1.3) > 1.4) yield q < 0.55 ? "minecraft:moss_block" : "minecraft:pale_moss_block";
                if (rootsPatch(dx, dz, 4.1) > 1.5) yield "minecraft:mud";
                if (rootsPatch(dx, dz, 4.1) < -1.6) yield "minecraft:podzol";
                yield q < 0.12 ? "minecraft:coarse_dirt" : "minecraft:rooted_dirt";
            }
            // 눈 · 방해석 · 안산암
            case "skoll_hati" -> {
                if (snowPatch(dx, dz, 1.7) > 1.5) yield q < 0.6 ? "minecraft:calcite" : "minecraft:snow_block";
                if (snowPatch(dx, dz, 5.3) > 1.7) yield q < 0.5 ? "minecraft:andesite" : "minecraft:stone";
                yield q < 0.05 ? "minecraft:tuff" : "minecraft:snow_block";
            }
            // 눈 · 방해석 · 섬록암 · 드문 단단한 얼음
            case "ymir" -> {
                if (snowPatch(dx, dz, 1.7) > 1.5) yield q < 0.6 ? "minecraft:calcite" : "minecraft:snow_block";
                if (snowPatch(dx, dz, 5.3) > 1.7) yield q < 0.5 ? "minecraft:diorite" : "minecraft:polished_diorite";
                yield q < 0.04 ? "minecraft:packed_ice" : "minecraft:snow_block";
            }
            // 흑암 · 현무암 · 금 간 흑암 벽돌 · 드문 마그마
            case "surtr" -> {
                if (q < 0.025) yield "minecraft:magma_block";
                if (muspelPatch(dx, dz, 1.7) > 1.5) yield q < 0.5 ? "minecraft:basalt[axis=y]" : "minecraft:smooth_basalt";
                if (muspelPatch(dx, dz, 5.3) > 1.6) yield q < 0.6 ? "minecraft:cracked_polished_blackstone_bricks" : "minecraft:polished_blackstone";
                yield "minecraft:blackstone";
            }
            // 헬 (ArenaThemes.helheim 의 강둑 밖 바닥과 같은 식): 영혼 흙 얼룩 · 3.2칸마다 윤나는 심층암 줄 · 심층암 타일 (금 간 것 7%)
            case "hel" -> {
                double soul = Math.sin(dx * 0.37 + 1.3) + Math.sin(dz * 0.41 + 2.1) + Math.sin((dx - dz) * 0.23 + 0.7);
                if (soul > 1.9) yield "minecraft:soul_soil";
                double band = (Math.hypot(dx, dz) - 13.5) / 3.2;
                if (band - Math.floor(band) < 0.25) yield "minecraft:polished_deepslate";
                yield q < 0.07 ? "minecraft:cracked_deepslate_tiles" : "minecraft:deepslate_tiles";
            }
            // 심층암 타일 · 흑암 띠 (잡음 덩이) · 흑요석 조각
            case "void_knight" -> {
                if (q < 0.04) yield q < 0.012 ? "minecraft:crying_obsidian" : "minecraft:obsidian";
                double n = FieldDecor.NOISE.noise(x / 6.0 + 11.3, z / 6.0 - 7.1);
                if (n > 0.18) yield q < 0.11 ? "minecraft:cracked_deepslate_tiles" : "minecraft:deepslate_tiles";
                if (n < -0.18) yield q < 0.11 ? "minecraft:cracked_polished_blackstone_bricks" : "minecraft:polished_blackstone";
                yield "minecraft:polished_deepslate";
            }
            // 2026-12-19 벼락맞이 터: 자갈 · 갈퀴 결 (안산암 고리 — 원 가운데에서 3.2칸마다, ArenaThemes inae 와 같은 식) · 다듬은 안산암 조각
            case "laeta" -> {
                double r = Math.hypot(dx, dz);
                double band = (r - 3.5) / 3.2;
                if (band - Math.floor(band) < 0.2) yield "minecraft:andesite";
                yield q < 0.05 ? "minecraft:polished_andesite" : q < 0.15 ? "minecraft:andesite" : "minecraft:gravel";
            }
            // 2026-12-19 성벽 심장의 성지: 붉은 사암 (다듬은 것 · 매끈한 것) · 흑암 얼룩 (그을린 자리)
            case "fortia" -> {
                if (muspelPatch(dx, dz, 3.1) > 1.55) yield q < 0.35 ? "minecraft:polished_blackstone" : "minecraft:blackstone";
                yield q < 0.22 ? "minecraft:smooth_red_sandstone" : q < 0.32 ? "minecraft:cut_red_sandstone" : "minecraft:red_sandstone";
            }
            default -> "minecraft:coarse_dirt";
        };
    }

    /** 영역 바닥 위 드문 작은 것 (원 안 장식과 같은 것 — 짚단 · 호박 / 뼈 · 마른 덤불 / 죽은 산호 …). floor = 그 칸 바닥 블록 · null = 없음 */
    static String deco(String boss, String floor, int x, int z) {
        double q = h(x, z, 775);
        int rot = (int) (h(x, z, 776) * 16);
        return switch (boss) {
            case "scarecrow_king" -> q < 0.45 ? "minecraft:hay_block[axis=y]" : q < 0.8 ? "minecraft:pumpkin" : "minecraft:carved_pumpkin[facing=" + new String[] {"north", "east", "south", "west"}[rot % 4] + "]";
            case "scorpions" -> floor.endsWith("sand") ? (q < 0.6 ? "minecraft:dead_bush" : q < 0.8 ? "minecraft:bone_block[axis=x]" : "minecraft:skeleton_skull[rotation=" + rot + "]")
                    : q < 0.6 ? "minecraft:mossy_cobblestone" : "minecraft:andesite";
            case "kraken" -> q < 0.3 ? "minecraft:dead_brain_coral_fan[waterlogged=false]" : q < 0.55 ? "minecraft:dead_tube_coral_block" : q < 0.75 ? "minecraft:sea_pickle[pickles=2,waterlogged=false]"
                    : "minecraft:wet_sponge";
            case "great_worm" -> q < 0.5 ? "minecraft:cobbled_deepslate" : q < 0.8 ? "minecraft:bone_block[axis=z]" : "minecraft:skeleton_skull[rotation=" + rot + "]";
            case "jormungandr" -> q < 0.5 ? "minecraft:moss_carpet" : q < 0.8 ? "minecraft:mossy_cobblestone" : "minecraft:bone_block[axis=x]";
            case "nidhogg" -> q < 0.45 ? "minecraft:bone_block[axis=z]" : q < 0.7 ? "minecraft:skeleton_skull[rotation=" + rot + "]" : "minecraft:pale_moss_carpet";
            case "skoll_hati", "ymir" -> q < 0.5 ? "minecraft:snow[layers=2]" : q < 0.75 ? "minecraft:bone_block[axis=x]" : "minecraft:skeleton_skull[rotation=" + rot + "]";
            case "surtr" -> q < 0.4 ? "minecraft:basalt[axis=y]" : q < 0.7 ? "minecraft:gilded_blackstone" : "minecraft:wither_skeleton_skull[rotation=" + rot + "]";
            case "void_knight" -> q < 0.45 ? "minecraft:amethyst_cluster[facing=up,waterlogged=false]" : q < 0.75 ? "minecraft:black_candle[candles=2,lit=true,waterlogged=false]"
                    : "minecraft:wither_skeleton_skull[rotation=" + rot + "]";
            case "hel" -> q < 0.35 ? "minecraft:skeleton_skull[rotation=" + rot + "]" : q < 0.7 ? "minecraft:white_candle[candles=" + (1 + rot % 3) + ",lit=true,waterlogged=false]"
                    : q < 0.85 ? "minecraft:soul_lantern[hanging=false,waterlogged=false]" : "minecraft:bone_block[axis=x]";
            case "laeta" -> q < 0.5 ? "minecraft:hay_block[axis=y]" : q < 0.75 ? "minecraft:lantern[hanging=false,waterlogged=false]" : "minecraft:short_grass";
            case "fortia" -> q < 0.4 ? "minecraft:dead_bush" : q < 0.7 ? "minecraft:gilded_blackstone"
                    : "minecraft:red_candle[candles=" + (1 + rot % 3) + ",lit=true,waterlogged=false]";
            default -> null;
        };
    }

    // ================================================================== 허수아비 왕 (농장 섬)

    /**
     * 허수아비 왕의 들 (농장 섬 2760, −10 · 어귀 서쪽): 원 밖으로 이어지는 갈아엎은 밭 (회백토 · 거친 흙 줄 — Blend) · 황금 밀밭 (물길로 젖은 밭 · 가장자리가
     * 흩어짐) · 허수아비 군대 · 호박 밭 덩이 · 건초 더미 · 길가 짚단과 호박 · 거대 허수아비 (원 옆) · 사과나무.
     */
    static void scarecrow(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        avenue(b, R + 2, F - 9, 2, "minecraft:dirt_path|minecraft:dirt_path|minecraft:coarse_dirt|minecraft:dirt_path");
        // 길가: 짚단 · 호박 (드문드문 — 기둥 줄 없이)
        for (int z = R + 6; z <= F - 12; z += 3) {
            for (int x : new int[] {-4, 4}) {
                double p = h(x, z, 208);
                if (p < 0.18) b.set(x + (int) ((h(x, z, 210) - 0.5) * 3), 1, z, "minecraft:hay_block[axis=y]");
                else if (p < 0.26) b.set(x, 1, z, "minecraft:pumpkin");
            }
        }
        // 밀밭 (길 양쪽 · 원 앞에서 영역 끝까지) — 9칸마다 물길 · 가장자리는 둥글게 흩어짐
        for (int side : new int[] {-1, 1}) {
            for (int x = 7; x <= 34; x++) {
                int wx = side * x;
                for (int z = R + 4; z <= F - 8; z++) {
                    double rr = Math.hypot(wx, z);
                    if (rr > F - 3 - h(wx, z, 211) * 7 || x < 7 + h(z, side, 212) * 2.5) continue;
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
        }
        // 허수아비 군대 (밭 가운데 · 줄지어)
        for (int side : new int[] {-1, 1}) {
            for (int z = R + 8; z <= F - 16; z += 9) {
                for (int x : new int[] {12, 21, 30}) {
                    int wx = side * x + (int) ((h(x, z, 203) - 0.5) * 3);
                    if (Math.hypot(wx, z) > F - 8) continue;
                    smallScarecrow(b, wx, z, side < 0 ? "east" : "west", (int) (h(wx, z, 204) * 4));
                }
            }
        }
        // 원 양옆 · 뒤: 호박 밭 · 건초 더미 (가장자리가 흩어진 덩이)
        for (int x = -(R + 22); x <= R + 22; x++) {
            for (int z = -(R + 22); z <= R - 2; z++) {
                double rr = Math.hypot(x, z);
                if (rr < R + 5 || rr > R + 22) continue;
                if (Math.abs(x) < 5 && z < 0 && rr < R + 10) continue;
                double v = FieldDecor.NOISE.noise(x / 9.0 + 3.1, z / 9.0 - 1.7);
                if (v < 0.12) continue;
                double p = h(x, z, 205);
                if (p < 0.13) b.set(x, 1, z, "minecraft:pumpkin");
                else if (p < 0.16) b.set(x, 1, z, "minecraft:carved_pumpkin[facing=" + (x < 0 ? "east" : "west") + "]");
                else if (p < 0.2) b.set(x, 1, z, "minecraft:melon");
                if (p < 0.32) b.set(x, 0, z, "minecraft:coarse_dirt|minecraft:podzol|minecraft:coarse_dirt");
            }
        }
        for (int side : new int[] {-1, 1}) {
            hayStack(b, side * (R + 9), R - 2);
            hayStack(b, side * (R + 13), -R + 4);
            hayStack(b, side * (R / 2 + 3), -(R + 12));
        }
        // 거대 허수아비 (원 북쪽 · 서쪽 옆 — 원을 내려다봄)
        giantScarecrow(b, -(R + 12), -6);
        // 영역 둘레 — 사과나무 (둘레를 따라 고르지 않게)
        for (int k = 0; k < 14; k++) {
            double a = Math.PI * 2 * k / 14 + h(k, 1, 206) * 0.4;
            int r = F - 4 - (int) (h(k, 2, 207) * 18);
            int x = (int) Math.round(Math.cos(a) * r);
            int z = (int) Math.round(Math.sin(a) * r);
            if (Math.abs(x) < 10 && z > 0) continue; // 길
            if (Math.abs(x) <= 36 && z >= R + 4 && z <= F - 8) continue; // 밭
            if (Math.hypot(x + R + 12, z + 6) < 12) continue; // 거대 허수아비
            orchardTree(b, x, z, k);
        }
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

    // ================================================================== 공통 (2): 오벨리스크 · 뼈 아치

    /** 오벨리스크 (받침 3 × 3 · 기둥 · 끝) */
    static void obelisk(Blueprint b, int x, int z, int hgt, String base, String shaft, String tip) {
        b.fill(x - 1, 0, z - 1, x + 1, 1, z + 1, base);
        b.fill(x, 2, z, x, hgt, z, shaft);
        b.set(x, hgt + 1, z, tip);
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
     * 전갈의 모래 (사막 섬 360, 2490 · 어귀 북쪽): 원 밖으로 이어지는 반은 모래 · 반은 바위 땅 (Blend) · 원 옆 거대 전갈 상 (집게 · 들어 올린 꼬리 · 흑요석
     * 독침) · 모래 위 뼈 · 선인장 · 무너진 기둥 · 반쯤 묻힌 오벨리스크.
     */
    static void scorpions(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        avenue(b, R + 2, F - 9, 2, "minecraft:smooth_sandstone|minecraft:cut_sandstone|minecraft:smooth_sandstone|minecraft:sand");
        scorpionStatue(b, -(R + 14), -2);
        // 모래 위: 뼈 · 선인장 · 무너진 기둥 · 반쯤 묻힌 오벨리스크 (영역 곳곳 — 고르지 않게)
        for (int k = 0; k < 22; k++) {
            double a = Math.PI * 2 * k / 22 + h(k, 1, 221) * 0.5;
            int r = R + 8 + (int) (h(k, 2, 222) * (F - R - 12));
            int x = (int) Math.round(Math.cos(a) * r);
            int z = (int) Math.round(Math.sin(a) * r);
            if (Math.abs(x) < 9 && z > 0) continue;
            if (Math.abs(x + R + 14) < 10 && Math.abs(z + 2) < 12) continue;
            int kind = k % 4;
            if (kind == 0) {
                b.fill(x, 1, z, x, 2 + (int) (h(k, 3, 223) * 2), z, "minecraft:cactus");
                b.set(x, 0, z, "minecraft:sand");
            } else if (kind == 1) {
                b.set(x, 1, z, "minecraft:bone_block[axis=x]");
                b.set(x + 1, 1, z, "minecraft:bone_block[axis=y]");
                b.set(x + 1, 2, z, "minecraft:skeleton_skull[rotation=4]");
            } else if (kind == 2) {
                b.fill(x, 1, z, x, 2 + (int) (h(k, 4, 224) * 3), z, "minecraft:cut_sandstone|minecraft:chiseled_sandstone");
                b.set(x + 1, 1, z, "minecraft:sandstone_slab[type=bottom]");
            } else {
                obelisk(b, x, z, 4 + (int) (h(k, 5, 225) * 4), "minecraft:cut_sandstone", "minecraft:chiseled_sandstone|minecraft:sandstone", "minecraft:gold_block");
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
     * 웜의 구덩이 (사막 섬 −320, 2780 · 어귀 북쪽): 원 밖으로 이어지는 체크무늬 돌판이 모래에 묻혀 감 (Blend) · 원 옆에서 모래를 꿰뚫고 오르내리는 거대 웜의 등뼈
     * (뼈 아치 여섯 · 머리뼈와 이빨) · 깊은 구덩이 넷 · 붉은 바위 기둥.
     */
    static void worm(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        avenue(b, R + 2, F - 9, 2, "minecraft:smooth_red_sandstone|minecraft:cut_red_sandstone|minecraft:red_sand|minecraft:sand");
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
        // 구덩이 넷 (모래 비탈 · 가운데 어두운 구멍)
        for (int[] p : new int[][] {{R + 16, 10}, {R + 12, -18}, {-(R + 6), R + 14}, {6, -(R + 15)}}) sinkhole(b, p[0], p[1], 5);
        // 붉은 바위 기둥 (영역 곳곳 — 거리 · 각도 고르지 않게)
        for (int k = 0; k < 9; k++) {
            double a = Math.PI * 2 * k / 9 + 0.3 + h(k, 6, 234) * 0.5;
            int r = R + 14 + (int) (h(k, 8, 235) * (F - R - 20));
            int x = (int) Math.round(Math.cos(a) * r);
            int z = (int) Math.round(Math.sin(a) * r);
            if (Math.abs(x) < 10 && z > 0 || Math.abs(x - wx) < 10 && z > -28 && z < 22) continue;
            int hh = 5 + (int) (h(k, 7, 232) * 9);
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
     * 크라켄의 물가 (바다 섬 −2790, −170 · 어귀 동쪽): 원 밖으로 이어지는 프리즈머린 바닥 · 모래 · 자갈 퇴적 (Blend) · 원을 둘러 땅에서 솟은 촉수 일곱 (굽은 기둥 ·
     * 빨판) · 부서진 배 (돛대 · 찢긴 돛) · 죽은 산호.
     */
    static void kraken(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        avenue(b, R + 2, F - 9, 2, "minecraft:prismarine_bricks|minecraft:dark_prismarine|minecraft:prismarine_bricks|minecraft:sand");
        for (int k = 0; k < 7; k++) {
            double a = Math.PI * 2 * (k + 0.5) / 7 + h(k, 3, 246) * 0.35;
            int rr = R + 7 + (int) (h(k, 4, 247) * 9);
            int x = (int) Math.round(Math.cos(a) * rr);
            int z = (int) Math.round(Math.sin(a) * rr);
            if (z > R && Math.abs(x) < 9) continue;
            tentacle(b, x, z, -Math.cos(a), -Math.sin(a), 13 + (int) (h(k, 1, 241) * 8), k);
        }
        wreck(b, R + 14, -6);
        for (int k = 0; k < 26; k++) {
            int x = (int) ((h(k, 1, 242) - 0.5) * 2 * (F - 8));
            int z = (int) ((h(k, 2, 243) - 0.5) * 2 * (F - 8));
            if (Math.hypot(x, z) < R + 4 || Math.hypot(x, z) > F - 4 || Math.abs(x) < 7 && z > 0) continue;
            String[] coral = {"minecraft:dead_brain_coral_block", "minecraft:dead_tube_coral_block", "minecraft:dead_fire_coral_block", "minecraft:dead_horn_coral_block"};
            b.set(x, 1, z, coral[k % 4]);
            if (k % 2 == 0) b.set(x + 1, 1, z, coral[(k + 1) % 4]);
            b.set(x, 2, z, k % 3 == 0 ? "minecraft:dead_brain_coral" : "minecraft:dead_tube_coral");
        }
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
     * 세계 뱀의 섬 (뱀의 섬 −3090, 300 · 어귀 동쪽): 원 밖으로 이어지는 이끼 낀 돌바닥 (Blend) · 원 뒤 우로보로스 (제 꼬리를 문 뱀 — 선 고리 · 비늘 · 금 눈) ·
     * 땅에서 솟았다 들어가는 뱀 등뼈 (이끼 낀 돌 아치) · 룬 선돌 (곳곳 · 하나는 쓰러짐).
     */
    static void jormungandr(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        ouroboros(b, -(R + 12), 13);
        avenue(b, R + 2, F - 8, 2, "minecraft:mossy_stone_bricks|minecraft:stone_bricks|minecraft:mossy_cobblestone|minecraft:moss_block");
        // 뱀 등뼈 (원 둘레 반 바퀴 — 남서쪽)
        for (int k = 0; k < 9; k++) {
            double a = Math.PI * (0.55 + k * 0.11);
            int x = (int) Math.round(Math.cos(a) * (R + 14));
            int z = (int) Math.round(Math.sin(a) * (R + 14));
            int rad = 3 + (k % 3);
            boneArch(b, x, z, rad, Math.abs(Math.sin(a)) > 0.7, k % 2 == 0 ? "minecraft:mossy_stone_bricks" : "minecraft:prismarine_bricks");
        }
        // 룬 선돌 (원 둘레 곳곳 — 거리 · 각도 고르지 않게 · 하나는 쓰러짐)
        for (int k = 0; k < 7; k++) {
            double a = Math.PI * 2 * (k + 0.5) / 7 + (h(k, 2, 252) - 0.5) * 0.6;
            int r = R + 6 + (int) (h(k, 3, 253) * 10);
            int x = (int) Math.round(Math.cos(a) * r);
            int z = (int) Math.round(Math.sin(a) * r);
            if (Math.abs(x) < 6 && z > 0 || z < -(R + 4) && Math.abs(x) < 16) continue;
            int hh = 3 + (int) (h(k, 1, 251) * 3);
            if (k == 3) {
                b.fill(x, 1, z, x + hh, 1, z, "minecraft:mossy_cobblestone|minecraft:mossy_stone_bricks|minecraft:cobblestone");
                continue;
            }
            b.fill(x, 0, z, x, hh, z, "minecraft:mossy_cobblestone|minecraft:mossy_stone_bricks|minecraft:cobblestone");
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

    // ================================================================== 니드호그 (북쪽 섬)

    /**
     * 뿌리 갉는 용 (북쪽 섬 −420, −2370 · 어귀 동쪽): 원 밖으로 이어지는 뿌리 흙 · 이끼 · 진흙 (Blend) · 영역 위를 아치로 솟은 세계수의 거대한 뿌리 셋 (갉아
     * 먹힌 자국 · 늘어진 뿌리 · 이끼) · 용의 뼈 (머리뼈 · 날개뼈) · 길가 뼈 무더기.
     */
    static void nidhogg(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        avenue(b, R + 2, F - 9, 2, "minecraft:rooted_dirt|minecraft:coarse_dirt|minecraft:podzol|minecraft:mud");
        // 길가 뼈 무더기 (드문드문)
        for (int z = R + 6; z <= F - 12; z += 4) {
            for (int x : new int[] {-4, 4}) {
                double p = h(x, z, 261);
                if (p < 0.2) b.set(x, 1, z, "minecraft:bone_block[axis=" + (p < 0.1 ? "x" : "z") + "]");
                else if (p < 0.28) b.set(x, 1, z, "minecraft:skeleton_skull[rotation=" + (x < 0 ? 12 : 4) + "]");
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
     * 해와 달의 쫓김 (북쪽 섬 420, −2390 · 어귀 남쪽): 원 밖으로 이어지는 눈 · 방해석 · 응회암 땅 (Blend) · 길 어귀의 두 늑대 상 (해를 쫓는 스콜 — 잿빛, 달을
     * 쫓는 하티 — 흰빛) · 꼭대기에 해 (금) · 달 (석영) 을 얹은 선돌 (곳곳).
     */
    static void skollHati(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        avenue(b, R + 2, F - 9, 2, "minecraft:polished_andesite|minecraft:stone_bricks|minecraft:andesite|minecraft:snow_block");
        // 두 늑대 (어귀 쪽 · 원을 봄)
        wolf(b, -9, F - 10, "minecraft:gray_wool|minecraft:light_gray_wool", "minecraft:gold_block");
        wolf(b, 9, F - 10, "minecraft:white_wool|minecraft:light_gray_wool", "minecraft:quartz_block");
        // 해 · 달 선돌 (원 둘레 곳곳 — 거리 · 각도 고르지 않게, 꼭대기 금 (해) / 석영 (달))
        for (int k = 0; k < 9; k++) {
            double a = Math.PI * 2 * k / 9 + (h(k, 2, 272) - 0.5) * 0.5;
            int r = R + 6 + (int) (h(k, 3, 273) * 14);
            int x = (int) Math.round(Math.cos(a) * r);
            int z = (int) Math.round(Math.sin(a) * r);
            if (Math.abs(x) < 6 && z > 0) continue;
            int hh = 4 + (int) (h(k, 1, 271) * 4);
            b.fill(x, 0, z, x, hh, z, "minecraft:stone|minecraft:andesite|minecraft:mossy_cobblestone");
            b.set(x, hh + 1, z, k % 2 == 0 ? "minecraft:gold_block" : "minecraft:quartz_block");
            if (h(k, 4, 274) < 0.5) b.set(x + 1, 1, z, "minecraft:snow[layers=3]");
        }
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
     * 서리 거인의 시신 (북쪽 섬 0, −2860 · 어귀 남쪽): 원 밖으로 이어지는 눈 · 방해석 · 섬록암 땅 (Blend) · 원 옆 얼음에 반쯤 묻힌 거인의 해골 (머리뼈 지름 11 ·
     * 갈비 · 팔뼈) · 얼음 봉우리 (곳곳) · 모닥불 (따뜻한 자리).
     */
    static void ymir(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        avenue(b, R + 2, F - 9, 2, "minecraft:packed_ice|minecraft:snow_block|minecraft:polished_diorite|minecraft:snow_block");
        giantSkull(b, -(R + 14), -4);
        // 갈비 (머리뼈 남쪽으로 · 얼음에 반쯤)
        for (int k = 0; k < 6; k++) boneArch(b, -(R + 14), 10 + k * 4, 6 - k / 2, true, "minecraft:bone_block[axis=y]");
        // 팔뼈 (원 동쪽) · 얼음 봉우리 (영역 곳곳 — 거리 고르지 않게)
        for (int k = 0; k <= 22; k++) b.fill(R + 10 + k / 2, 1 + (k > 11 ? 1 : 0), -12 + k, R + 11 + k / 2, 2, -12 + k, "minecraft:bone_block[axis=z]");
        for (int k = 0; k < 7; k++) {
            double a = Math.PI * 2 * k / 7 + 0.4 + h(k, 2, 282) * 0.5;
            int r = R + 12 + (int) (h(k, 3, 283) * (F - R - 16));
            int x = (int) Math.round(Math.cos(a) * r);
            int z = (int) Math.round(Math.sin(a) * r);
            if (Math.abs(x) < 10 && z > 0 || Math.hypot(x + R + 14, z - 6) < 16 || x > R + 6 && x < R + 26 && z > -16 && z < 14) continue;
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
     * 공허 기사의 땅 (균열 곶 0, −3360 · 어귀 남쪽): 원 밖으로 이어지는 심층암 · 흑암 · 흑요석 바닥 (Blend) · 어귀에 대검을 땅에 꽂은 거대 기사 상 · 비스듬히
     * 솟은 흑요석 가시 · 자수정 (곳곳).
     */
    static void voidKnight(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        avenue(b, R + 2, F - 9, 2, "minecraft:polished_deepslate|minecraft:deepslate_tiles|minecraft:cracked_deepslate_tiles|minecraft:tuff");
        knightStatue(b, 0, F - 14);
        // 흑요석 가시 · 자수정 (영역 곳곳 — 거리 · 각도 고르지 않게)
        for (int k = 0; k < 11; k++) {
            double a = Math.PI * 2 * k / 11 + 0.2 + h(k, 2, 294) * 0.45;
            int r = R + 8 + (int) (h(k, 3, 295) * (F - R - 12));
            int x = (int) Math.round(Math.cos(a) * r);
            int z = (int) Math.round(Math.sin(a) * r);
            if (Math.abs(x) < 12 && z > 0) continue;
            int hh = 7 + (int) (h(k, 1, 293) * 11);
            double lean = (h(k, 4, 296) - 0.5) * 0.6;
            for (int y = 0; y <= hh; y++) {
                int rr = y < hh / 2 ? 1 : 0;
                int ox = (int) Math.round(lean * y);
                b.fill(x + ox - rr, y, z - rr, x + ox + rr, y, z + rr, "minecraft:obsidian|minecraft:crying_obsidian|minecraft:obsidian");
            }
            b.set(x + 2, 1, z, "minecraft:amethyst_cluster[facing=up,waterlogged=false]");
            if (k % 3 == 0) b.set(x - 2, 1, z + 1, "minecraft:amethyst_block");
        }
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

    // ================================================================== 이나에 (번개 나라 섬)

    /**
     * 2026-12-19 벼락맞이 터 (번개 나라 섬 4800, −300 · 어귀 = 사당 쪽): 원 밖으로 이어지는 자갈 마당 (갈퀴 결 — Blend) · 사당에서 오는 도리이 길 (붉은 도리이
     * 셋 — 원 쪽으로 갈수록 높게) · 길 양쪽 계단 논 (물꼬 · 익은 벼 — 이삭이 고개를 숙임) · 볏섬 · 석등 · 작은 벼락받이 (구리 기둥 · 피뢰침 — 원 둘레 곳곳).
     * 원 안 (게임 쪽 ArenaThemes inae — 벼락 기둥 · 북 받침 여덟) 과 같은 재료.
     */
    static void laeta(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        avenue(b, R + 2, F - 9, 2, "minecraft:polished_andesite|minecraft:andesite|minecraft:polished_andesite|minecraft:stone_bricks");
        // 도리이 셋 (어귀 → 원: 높이 6 · 7 · 8)
        int[] at = {F - 12, (R + 2 + F - 12) / 2, R + 5};
        for (int i = 0; i < at.length; i++) torii(b, at[i], 6 + i);
        // 길가 석등 (도리이 사이 — 고르지 않게)
        for (int z = R + 7; z <= F - 14; z += 5) {
            for (int x : new int[] {-4, 4}) {
                if (h(x, z, 314) < 0.45) continue;
                b.set(x, 1, z, "minecraft:stone_bricks");
                b.set(x, 2, z, "minecraft:polished_andesite");
                b.set(x, 3, z, "minecraft:lantern[hanging=false,waterlogged=false]");
            }
        }
        // 계단 논 (길 양쪽 · 원 앞에서 영역 끝까지): 7칸마다 물꼬, 익은 벼 (밀 — 고개 숙인 이삭), 가장자리는 둥글게 흩어짐
        for (int side : new int[] {-1, 1}) {
            for (int x = 7; x <= 32; x++) {
                int wx = side * x;
                for (int z = R + 4; z <= F - 8; z++) {
                    double rr = Math.hypot(wx, z);
                    if (rr > F - 3 - h(wx, z, 311) * 7 || x < 7 + h(z, side, 312) * 2.5) continue;
                    if (x % 7 == 0 || Math.floorMod(z, 11) == 0) {
                        b.set(wx, 0, z, "minecraft:water");
                        b.set(wx, 1, z, "minecraft:air");
                        continue;
                    }
                    b.set(wx, 0, z, "minecraft:farmland[moisture=7]");
                    double p = h(wx, z, 313);
                    b.set(wx, 1, z, p < 0.05 ? "minecraft:air" : p < 0.14 ? "minecraft:wheat[age=5]" : "minecraft:wheat[age=7]");
                }
            }
        }
        // 볏섬 (원 양옆 · 뒤)
        for (int side : new int[] {-1, 1}) {
            hayStack(b, side * (R + 8), R - 3);
            hayStack(b, side * (R + 12), -R + 6);
            hayStack(b, side * (R / 2 + 4), -(R + 10));
        }
        // 작은 벼락받이 (원 둘레 곳곳 — 거리 · 각도 고르지 않게): 돌 받침 · 구리 기둥 · 볏짚 금줄 · 피뢰침
        for (int k = 0; k < 9; k++) {
            double a = Math.PI * 2 * k / 9 + 0.3 + h(k, 2, 316) * 0.4;
            int r = R + 7 + (int) (h(k, 3, 317) * (F - R - 14));
            int x = (int) Math.round(Math.cos(a) * r);
            int z = (int) Math.round(Math.sin(a) * r);
            if (Math.abs(x) <= 36 && z >= R + 2) continue; // 길 · 논
            int hh = 4 + (int) (h(k, 1, 315) * 4);
            b.fill(x - 1, 0, z - 1, x + 1, 0, z + 1, "minecraft:chiseled_stone_bricks");
            b.fill(x, 1, z, x, hh, z, "minecraft:waxed_cut_copper");
            b.set(x, hh + 1, z, "minecraft:lightning_rod[facing=up,powered=false,waterlogged=false]");
            b.set(x, 2 + hh / 3, z + 1, "minecraft:hay_block[axis=x]");
        }
    }

    /** 도리이 (설계 z · 높이 hgt): 붉은 기둥 둘 (x ±3) · 가로대 (hgt − 2) · 윗가로대 (hgt + 1 — 양쪽 한 칸 더) · 검은 지붕돌 (hgt + 2 — 두 칸 더) · 매단 등 */
    static void torii(Blueprint b, int z, int hgt) {
        for (int x : new int[] {-3, 3}) b.fill(x, 1, z, x, hgt, z, "minecraft:mangrove_log[axis=y]");
        b.fill(-2, hgt - 2, z, 2, hgt - 2, z, "minecraft:mangrove_planks");
        b.fill(-4, hgt + 1, z, 4, hgt + 1, z, "minecraft:mangrove_planks");
        b.fill(-5, hgt + 2, z, 5, hgt + 2, z, "minecraft:polished_blackstone");
        b.set(0, hgt - 3, z, "minecraft:lantern[hanging=true,waterlogged=false]");
    }

    // ================================================================== 포르티아 (불 나라 섬)

    /**
     * 2026-12-19 성벽 심장의 성지 (불 나라 섬 0, 4640 · 어귀 = 북문 쪽): 원 밖으로 이어지는 붉은 사암 · 그을린 흑암 바닥 (Blend) · 북문에서 오는 흑암 길 · 길가에
     * 꽂힌 방패 (검은 참나무 기둥 + 붉은 · 주황 · 검은 깃발 — 퀘스트 대본 "방패 한 장. 이름 하나.") · 화톳불 화로 · 붉은 사암 기둥 (위에 화톳불) · 부서진 방패
     * 더미. 원 안 (게임 쪽 ArenaThemes fortia — 방패 담장 · 가운데 화로 · 타는 테) 과 같은 재료.
     */
    static void fortia(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        avenue(b, R + 2, F - 9, 2, "minecraft:polished_blackstone_bricks|minecraft:blackstone|minecraft:polished_blackstone_bricks|minecraft:cut_red_sandstone");
        String[] cols = {"red", "orange", "black"};
        // 길가에 꽂힌 방패 (4칸마다 양쪽 — 몇은 비움)
        for (int z = R + 5; z <= F - 12; z += 4) {
            for (int x : new int[] {-4, 4}) {
                if (h(x, z, 321) < 0.25) continue;
                b.fill(x, 1, z, x, 2, z, "minecraft:dark_oak_fence[east=false,north=false,south=false,waterlogged=false,west=false]");
                String col = cols[(int) Math.min(2, h(x, z, 322) * 3)];
                b.set(x + (x < 0 ? 1 : -1), 2, z, "minecraft:" + col + "_wall_banner[facing=" + (x < 0 ? "east" : "west") + "]");
            }
        }
        // 화톳불 화로 (길가 — 흑암 받침)
        for (int z = R + 8; z <= F - 14; z += 9) {
            for (int x : new int[] {-7, 7}) {
                b.set(x, 1, z, "minecraft:polished_blackstone");
                b.set(x, 2, z, "minecraft:campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]");
            }
        }
        // 원 둘레 곳곳 (거리 · 각도 고르지 않게): 붉은 사암 기둥 (위에 화톳불) · 부서진 방패 더미
        for (int k = 0; k < 10; k++) {
            double a = Math.PI * 2 * k / 10 + 0.2 + h(k, 2, 323) * 0.4;
            int r = R + 7 + (int) (h(k, 3, 324) * (F - R - 14));
            int x = (int) Math.round(Math.cos(a) * r);
            int z = (int) Math.round(Math.sin(a) * r);
            if (Math.abs(x) <= 10 && z >= R + 2) continue; // 길
            if (k % 2 == 0) {
                int hh = 4 + (int) (h(k, 1, 325) * 5);
                b.fill(x, 1, z, x, hh, z, "minecraft:cut_red_sandstone");
                b.set(x, hh + 1, z, "minecraft:chiseled_red_sandstone");
                b.set(x, hh + 2, z, "minecraft:campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]");
            } else {
                b.set(x, 1, z, "minecraft:dark_oak_slab[type=bottom,waterlogged=false]");
                b.set(x + 1, 1, z, "minecraft:dark_oak_trapdoor[facing=north,half=bottom,open=false,powered=false,waterlogged=false]");
                b.set(x, 1, z + 1, "minecraft:spruce_slab[type=bottom,waterlogged=false]");
                b.set(x - 1, 1, z, "minecraft:" + cols[k % 3] + "_banner[rotation=" + (int) (h(k, 4, 326) * 16) + "]");
            }
        }
    }

    // ================================================================== 수르트 (무스펠 섬)

    /**
     * 수르트의 불꽃 땅 (무스펠 섬 0, 6680 · 어귀 북쪽): 원 밖으로 이어지는 흑암 · 현무암 바닥과 마그마 (Blend) · 원 옆 땅에 꽂힌 불꽃 검 (높이 약 30 · 칼날 =
     * 버섯불 · 주황 유리 · 칼자루 금 · 둘레 불길) · 용암 웅덩이 · 현무암 기둥 (곳곳).
     */
    static void surtr(Dom d) {
        int R = d.R;
        int F = d.F;
        Blueprint b = d.main();
        avenue(b, R + 2, F - 9, 3, "minecraft:polished_blackstone_bricks|minecraft:blackstone|minecraft:cracked_polished_blackstone_bricks|minecraft:basalt[axis=y]");
        flameSword(b, -(R + 14), 4);
        // 용암 웅덩이 · 현무암 기둥 (영역 곳곳 — 거리 · 각도 고르지 않게)
        for (int k = 0; k < 12; k++) {
            double a = Math.PI * 2 * k / 12 + 0.15 + h(k, 2, 302) * 0.4;
            int r = R + 8 + (int) (h(k, 3, 303) * (F - R - 14));
            int x = (int) Math.round(Math.cos(a) * r);
            int z = (int) Math.round(Math.sin(a) * r);
            if (Math.abs(x) < 12 && z > 0 || Math.hypot(x + R + 14, z - 4) < 12) continue;
            if (k % 2 == 0) {
                int pr = 2 + (int) (h(k, 4, 304) * 2);
                for (int dx = -pr - 1; dx <= pr + 1; dx++) {
                    for (int dz = -pr - 1; dz <= pr + 1; dz++) {
                        double q = Math.hypot(dx, dz) + (h(x + dx, z + dz, 305) - 0.5) * 0.8;
                        if (q < pr) b.set(x + dx, 0, z + dz, "minecraft:lava");
                        else if (q < pr + 1.2) b.set(x + dx, 0, z + dz, "minecraft:magma_block|minecraft:blackstone");
                    }
                }
            } else {
                int hh = 6 + (int) (h(k, 1, 301) * 10);
                for (int y = 0; y <= hh; y++) b.fill(x, y, z, x + (y < hh / 2 ? 1 : 0), y, z + (y < hh / 2 ? 1 : 0), "minecraft:basalt[axis=y]|minecraft:polished_basalt[axis=y]");
            }
        }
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
