package mmorpg.core.field;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 섬마다 꾸밈 (2026-11-29 사용자: "이런 느낌으로 다른 섬도 하자" — 공허 섬 시안 (FieldDecor) 의 들판 채우기를 다른 섬에도). 섬 지형 (island.terrain) ·
 * 바이옴마다 표 하나.
 * <ul>
 * <li>볼거리 (섬마다 차례 — 자리는 자동: 섬 땅 · 길에서 알맞게 떨어짐 · 해안 · 강 · 자리 밖 · 평평함 · 서로 110칸 · 앞이 가까운 길 쪽): 폭포 바위산 (물 · 사막
 * 오아시스 · 언 폭포 · 용암 폭포) · 오두막 (섬마다 재료 — 북쪽은 가문비 산장, 번개 나라는 흰 회벽 집) · 선돌 고리 · 옛 예배당 터 · 천막 야영지 · 과수원 ·
 * 기둥 위 어부 집 · 바닷가 난파선 · 무덤 언덕 · 오벨리스크 고리.</li>
 * <li>바위 봉우리 (48칸 격자): 이끼 바위 · 사암 · 붉은 층 바위 (후두) · 바다 기둥 · 눈 덮인 바위 · 현무암.</li>
 * <li>흩뿌림 (섬마다 칸 격자 · 확률): 바위 · 작은 숲 (참나무 · 자작 · 가문비 · 눈 가문비 · 벚나무 · 야자 · 마른 나무 — 나무마다 제 땅 높이) · 쓰러진 통나무 ·
 * 그루터기 · 덤불 · 돌담 · 길가 사당 · 돌무더기 · 섬다운 것 (농장 = 건초 · 허수아비 · 호박 · 수레, 사막 = 선인장 · 뼈 · 사암 폐허 · 작은 오벨리스크 ·
 * 부러진 기둥, 바다 = 떠밀려 온 나무, 북쪽 = 얼음 가시 · 언 뼈 · 얼음 등, 불 = 그을린 나무 · 용암 구멍 · 흑요석 조각, 번개 나라 = 석등 · 작은 사당 · 벚꽃잎 ·
 * 대숲). 숲 바이옴 (바닐라 나무가 이미 빽빽) 은 0.4 배 · 낮은 것만, 빈터 바이옴 (거점 · 영역) · 마을은 비움.</li>
 * <li>땅 덮개: 무스펠 = 재 (응회암 · 자갈) 얼룩 · 드문 마그마, 균열 곶 = 빛 이끼 · 자수정 싹.</li>
 * </ul>
 * 공허 섬 (rift) 은 FieldDecor. 모든 자리는 무늬 (FieldNoise.hash) — 같은 세계는 늘 같은 모습. 볼거리마다 자리표 poi_종류 (사진첩이 씀).
 */
public final class FieldIsles {
    private FieldIsles() {}

    static final String[] FACES = {"south", "west", "north", "east"};
    static final int[][] DIRS = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};

    /** 섬 표: 흩뿌림 칸 · 확률 · 바위 봉우리 확률 · 볼거리 차례 */
    record Style(int cell, double roll, double crag, String[] pois) {}

    static Style style(FieldPlan.Island is) {
        return switch (is.terrain()) {
            case "village" -> new Style(15, 0.5, 0.2, new String[] {"waterfall", "hut", "stones", "hut"});
            case "farm" -> new Style(14, 0.55, 0.16, new String[] {"waterfall", "orchard", "hut", "stones", "camp", "orchard", "hut", "ruins"});
            case "desert" -> new Style(11, 0.72, 0.62, new String[] {"oasisfall", "ruins", "camp", "obelisks", "ruins", "camp", "obelisks"});
            case "sea" -> new Style(15, 0.55, 0.35, new String[] {"waterfall", "stilts", "wreck", "hut", "stones", "wreck", "waterfall", "barrow"});
            case "islet" -> new Style(14, 0.45, 0.45, is.radius() >= 80 ? new String[] {"wreck"} : new String[] {});
            case "north" -> new Style(14, 0.55, 0.45, new String[] {"frozenfall", "lodge", "barrow", "stones", "lodge", "frozenfall", "barrow", "camp"});
            case "snowcrown" -> new Style(14, 0.55, 0.45, new String[] {"frozenfall", "lodge", "stones", "barrow"});
            case "cape" -> new Style(11, 0.72, 0.62, new String[] {"ruins", "stones"});
            case "shieldwall" -> new Style(11, 0.72, 0.62, new String[] {"lavafall", "ruins", "camp", "stones"});
            case "muspel" -> new Style(13, 0.62, 0.55, new String[] {"lavafall", "ruins", "lavafall", "ruins"});
            case "thunder" -> new Style(14, 0.5, 0.18, new String[] {"waterfall", "hut", "waterfall", "stones"});
            case "sage" -> new Style(12, 0.68, 0.5, new String[] {"ruins", "stones", "camp", "oasisfall"});
            default -> null;
        };
    }

    static double h(int a, int b, int salt) {
        return FieldNoise.hash(a, b, salt);
    }

    /**
     * 꾸밈이 도는 반지름 (흩뿌림 · 바위 봉우리 · 숲 · 땅 덮개 · 섬 끝 볼거리): 섬 땅은 기준 반지름의 1.06 ~ 1.45배까지 나감 (FieldTerrain.edgeOf — 해안 잡음 · 늘림 · 비틀림).
     * 2026-12-03 빈 곳 점검 (사용자 "땅 끝까지 늘려"): 전에는 반지름 (+ 20) 까지만 돌아 섬 끝 (사막 남북 끝 · 농장 북쪽 들 · 불 나라 남북 끝 …) 이 비었음.
     */
    static int reach(FieldPlan.Island is) {
        return (int) Math.ceil(is.radius() * 1.6) + 24;
    }

    /** 숲 바이옴 (바닐라 나무가 이미 빽빽 — 흩뿌림을 줄이고 낮은 것만 · 볼거리는 안 둠) */
    static boolean forested(String biome) {
        return switch (biome) {
            case "mmorpg:midgard_grove", "mmorpg:harvest_woods", "mmorpg:fjord_coast", "mmorpg:frost_taiga", "mmorpg:mire", "mmorpg:inae_grove" -> true;
            default -> false;
        };
    }

    /** 비워 둘 바이옴 (거점 · 영역 빈터 · 마을) */
    static boolean cleared(String biome) {
        return biome.endsWith("_clearing") || biome.equals("mmorpg:midgard_town");
    }

    /** 볼거리 하나: 섬 · 종류 · 자리 (x, z) · 땅 높이 g · 앞 (문 · 폭포 — 가까운 길 쪽) */
    public record Poi(String island, String kind, int x, int g, int z, String face) {}

    /** 볼거리 둘레 빈터 반지름 (FieldTerrain — 이 안은 같은 지역의 빈터 바이옴: 바닐라 나무 · 선인장 · 현무암 기둥이 나지 않음) */
    static double clearRadius(String kind) {
        return kind.endsWith("fall") ? 22 : kind.equals("orchard") ? 18 : 15;
    }

    /** 꾸밈이 피할 둥근 자리 (보스 영역 · 자리 · 건널목 · 큰 저울 · 세계수) — FieldDecor.build 의 것 + 큰 것 둘 */
    static List<double[]> baseKeep(FieldTerrain t) {
        List<double[]> keep = new ArrayList<>();
        for (FieldPlan.Site s : t.plan().sites) {
            if (s.kind().equals("boss")) keep.add(new double[] {s.x(), s.z(), FieldDomains.keepRadius(s)});
            // 2026-12-22 사냥터 울타리 · 2026-12-25 (사용자 "트롤 사냥터에 나무 없애고") A + 4 → 빈터 바이옴과 같은 A + 12 (숲 나무가 21칸에 서면 잎이 울타리에 닿았음)
            else if (s.kind().equals("zone")) keep.add(new double[] {s.x(), s.z(), FieldHunt.A + FieldTerrain.ZONE_CLEAR});
            else if (s.r() > 0) keep.add(new double[] {s.x(), s.z(), s.r() + 8});
        }
        for (FieldTerrain.Crossing c : t.crossings()) keep.add(new double[] {c.x(), c.z(), c.half() + 8});
        for (FieldHarbor.Harbor h : FieldHarbor.harbors(t)) keep.add(new double[] {h.x(), h.z(), 22}); // 2026-12-22 항구
        bigKeep(t, keep);
        return keep;
    }

    /**
     * 2026-12-23 항구 앞 (사용자 "항구 앞이 벽으로 막혀있거나 지형이 뒤틀렸음 이런거는 해결해야 할"): 배다리 둘레 22칸 · 한마당 (섬 전체 마을) 은 동문에서 배다리까지 큰길 둘레 —
     * 숲 · 흩뿌림 · 바위가 길을 막지 않게 (예전에는 볼거리 고르기에만 넣어 숲이 항구 길 위에 났음)
     */
    static void harborKeep(FieldTerrain t, List<double[]> keep) {
        for (FieldHarbor.Harbor h : FieldHarbor.harbors(t)) {
            keep.add(new double[] {h.x(), h.z(), 22});
            FieldPlan.Site s = t.plan().site(h.home());
            if (s == null || !FieldTerrain.treeInTown(t.plan()) || !s.kind().equals("town") || !h.facing().equals("east")) continue;
            for (double x = s.x() + FieldCapital.WALL; x < h.x(); x += 6) keep.add(new double[] {x, h.z(), 7});
        }
    }

    /** 큰 저울 (저울대 좌우 80칸 · 끝마다 접시) · 세계수 (뿌리 · 가지) */
    static void bigKeep(FieldTerrain t, List<double[]> keep) {
        FieldPlan.Site scale = t.plan().site("sage_scale");
        if (scale != null) keep.add(new double[] {scale.x(), scale.z(), 105});
        FieldPlan.Site tree = t.plan().site("tree");
        if (tree != null) keep.add(new double[] {tree.x(), tree.z(), tree.r() * 1.8});
    }

    static List<double[]> near(List<double[]> keep, FieldPlan.Island is) {
        List<double[]> mine = new ArrayList<>();
        for (double[] q : keep) if (Math.hypot(q[0] - is.x(), q[1] - is.z()) < reach(is) + q[2] + 40) mine.add(q);
        return mine;
    }

    /** 볼거리 자리 고르기 (FieldTerrain 을 만들 때 한 번 — 볼거리 둘레를 빈터 바이옴으로 하려고) */
    static List<Poi> choose(FieldTerrain t) {
        List<double[]> keep = baseKeep(t);
        Ctx k = new Ctx(t, new ArrayList<>());
        List<Poi> out = new ArrayList<>();
        for (FieldPlan.Island is : t.plan().islands) {
            if (is.terrain().equals("void")) continue;
            Style st = style(is);
            if (st == null) continue;
            k.island(is);
            autoPois(k, near(keep, is), is, st, out);
        }
        return out;
    }

    public static void build(FieldTerrain t, List<FieldBuild.Piece> pieces, List<Blueprint> bps, List<double[]> keep0) {
        List<double[]> keep = new ArrayList<>(keep0);
        bigKeep(t, keep);
        harborKeep(t, keep);
        Ctx k = new Ctx(t, bps);
        for (FieldPlan.Island is : t.plan().islands) {
            if (is.terrain().equals("void")) continue; // 공허 섬은 FieldDecor (시안)
            Style st = style(is);
            if (st == null) continue;
            k.island(is);
            // 이 섬 둘레의 피할 자리만
            List<double[]> mine = near(keep, is);
            for (Poi p : t.pois()) {
                if (!p.island().equals(is.id())) continue;
                Blueprint b = k.add(p.x(), p.g(), p.z(), p.face());
                poi(k, b, p.kind(), is.terrain(), p.x(), p.g(), p.z(), p.face(), p.x() * 31 + p.z() * 17);
                b.mark("poi_" + p.kind(), 0.5, 0, 0.5, "south");
                mine.add(new double[] {p.x(), p.z(), p.kind().endsWith("fall") ? 22 : p.kind().equals("orchard") ? 16 : 13});
            }
            crags(k, mine, is, st);
            // 2026-12-03 성긴 섬 (사막 · 불 나라 · 균열 곶 · 바위 나라) 의 큰 무리 — 흩뿌림보다 먼저 (흩뿌림이 비켜 감)
            FieldClusters.place(k, mine, is);
            scatter(k, mine, is, st);
            // 숲 · 땅 덮개 (맨 앞 조각 — 모든 건물이 덮음 · 볼거리 · 봉우리 둘레는 비움)
            pieces.add(0, new Wild(t, is, List.copyOf(mine)));
        }
    }

    /** 짓는 곳 (지형 · 조각 목록 · 칸 둘) */
    static final class Ctx {
        final FieldTerrain t;
        final List<Blueprint> bps;
        final FieldTerrain.Column c = new FieldTerrain.Column();
        final FieldTerrain.Column c2 = new FieldTerrain.Column();
        /** 이 섬 둘레의 길 조각 (FieldTerrain.roadDistance 는 길 곁 몇 칸만 셈 — 멀리까지 재려고) */
        List<FieldTerrain.Segment> segs = List.of();

        Ctx(FieldTerrain t, List<Blueprint> bps) {
            this.t = t;
            this.bps = bps;
        }

        void island(FieldPlan.Island is) {
            List<FieldTerrain.Segment> out = new ArrayList<>();
            double pad = reach(is) + 200;
            for (FieldTerrain.Segment s : t.roads()) {
                if (Math.max(s.ax(), s.bx()) < is.x() - pad || Math.min(s.ax(), s.bx()) > is.x() + pad) continue;
                if (Math.max(s.az(), s.bz()) < is.z() - pad || Math.min(s.az(), s.bz()) > is.z() + pad) continue;
                out.add(s);
            }
            segs = out;
        }

        /** 가장 가까운 길까지 거리 (이 섬 둘레 길 · 길이 없으면 큰 수) */
        double road(double x, double z) {
            double best = 1e9;
            for (FieldTerrain.Segment s : segs) {
                double dx = s.bx() - s.ax();
                double dz = s.bz() - s.az();
                double l2 = dx * dx + dz * dz;
                double u = l2 <= 0 ? 0 : Math.max(0, Math.min(1, ((x - s.ax()) * dx + (z - s.az()) * dz) / l2));
                best = Math.min(best, Math.hypot(x - (s.ax() + u * dx), z - (s.az() + u * dz)));
            }
            return best;
        }

        int ground(int x, int z) {
            return t.sample(x, z, c2).ground;
        }

        Blueprint add(int x, int y, int z, String face) {
            Blueprint b = new Blueprint(x, y, z, face);
            bps.add(b);
            return b;
        }
    }

    static boolean near(List<double[]> keep, int x, int z, double pad) {
        for (double[] q : keep) if (Math.hypot(x - q[0], z - q[1]) < q[2] + pad) return true;
        return false;
    }

    /** 칸 (x, z) 이 꾸밈을 놓을 만한지 (자기 섬 땅 · 물 · 길 · 강 · 자리 · 다리 끝 · 논 · 떠 있는 바위 · 빈터 밖 · 해안에서 coast 칸 · 길에서 road 칸) */
    static boolean free(FieldTerrain t, FieldTerrain.Column c, FieldPlan.Island is, int x, int z, int coast, int road) {
        t.sample(x, z, c);
        if (c.island == null || !c.island.id().equals(is.id()) || !c.land() || c.hasWater() || c.coast < coast || c.floatTop > c.floatBottom) return false;
        if ((c.flags & (FieldTerrain.ROAD | FieldTerrain.ROAD_EDGE | FieldTerrain.RIVER | FieldTerrain.PLOT | FieldTerrain.LANDING)) != 0) return false;
        if (c.terrace != 0 || c.paddyTop != Integer.MIN_VALUE || cleared(c.biome)) return false;
        return t.roadDistance(x, z) >= road;
    }

    /** 발밑 높이 (가운데와 둘레 넷 중 가장 낮은 땅 — 높은 쪽은 묻힘) · 높낮이가 steep 넘으면 −1 */
    static int foot(Ctx k, int x, int z, int reach, int steep) {
        int g = k.ground(x, z);
        int lo = g;
        int hi = g;
        for (int[] d : DIRS) {
            int gg = k.ground(x + d[0] * reach, z + d[1] * reach);
            lo = Math.min(lo, gg);
            hi = Math.max(hi, gg);
        }
        return hi - lo > steep ? -1 : lo;
    }

    // ================================================================== 볼거리

    /** 볼거리가 바라는 땅: 둘레 반지름 · 높낮이 · 해안 거리 (최소 · 최대) · 길 거리 (최소) · 다른 자리에서 더 떨어질 칸 */
    record Need(int reach, int steep, int coastMin, int coastMax, int roadMin, int pad) {}

    static Need need(String kind) {
        return switch (kind) {
            case "waterfall", "oasisfall", "frozenfall", "lavafall" -> new Need(11, 5, 32, 100000, 26, 30);
            case "stilts" -> new Need(6, 3, 6, 30, 10, 18);
            case "wreck" -> new Need(7, 3, 4, 24, 10, 18);
            case "orchard" -> new Need(11, 3, 20, 100000, 12, 24);
            case "hut", "lodge" -> new Need(7, 3, 18, 100000, 12, 20);
            case "camp" -> new Need(8, 3, 16, 100000, 12, 20);
            default -> new Need(9, 4, 16, 100000, 14, 22);
        };
    }

    /** 앞 (문 · 폭포) 이 볼 쪽: 네 방향 24칸 앞 가운데 길이 가장 가까운 쪽 */
    static String faceRoad(Ctx k, int x, int z) {
        int best = 0;
        double bd = Double.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            double d = k.road(x + DIRS[i][0] * 24, z + DIRS[i][1] * 24);
            if (d < bd) {
                bd = d;
                best = i;
            }
        }
        return FACES[best];
    }

    /** 둘레 (반지름 r · r/2 의 여덟 방향) 가 모두 같은 섬 마른 땅 · 길 · 강 · 자리 밖인지 */
    static boolean roomy(Ctx k, FieldPlan.Island is, int x, int z, int r) {
        for (int ring = 1; ring <= 2; ring++) {
            int rr = ring == 1 ? r : r / 2;
            for (int i = 0; i < 8; i++) {
                double a = Math.PI / 4 * i;
                int px = x + (int) Math.round(Math.cos(a) * rr);
                int pz = z + (int) Math.round(Math.sin(a) * rr);
                FieldTerrain.Column c = k.t.sample(px, pz, k.c2);
                if (c.island == null || !c.island.id().equals(is.id()) || !c.land() || c.hasWater() || c.floatTop > c.floatBottom) return false;
                if ((c.flags & (FieldTerrain.ROAD | FieldTerrain.RIVER | FieldTerrain.PLOT | FieldTerrain.LANDING)) != 0 || c.terrace != 0) return false;
            }
        }
        return true;
    }

    static void autoPois(Ctx k, List<double[]> keep, FieldPlan.Island is, Style st, List<Poi> out) {
        if (st.pois().length == 0) return;
        int R = (int) is.radius();
        int cell = 36;
        List<int[]> cand = new ArrayList<>();
        for (int gx = (int) Math.floor((is.x() - R) / cell); gx <= (int) Math.floor((is.x() + R) / cell); gx++) {
            for (int gz = (int) Math.floor((is.z() - R) / cell); gz <= (int) Math.floor((is.z() + R) / cell); gz++) {
                int x = gx * cell + 6 + (int) (h(gx, gz, 401) * (cell - 12));
                int z = gz * cell + 6 + (int) (h(gx, gz, 402) * (cell - 12));
                if (Math.hypot(x - is.x(), z - is.z()) > R) continue;
                cand.add(new int[] {x, z, (int) (h(gx, gz, 403) * 1_000_000)});
            }
        }
        cand.sort((a, b) -> Integer.compare(a[2], b[2]));
        boolean[] used = new boolean[cand.size()];
        List<int[]> placed = new ArrayList<>();
        for (String kind : st.pois()) {
            Need n = need(kind);
            // 처음엔 길에서 150칸 안 (길에서 보이게), 없으면 어디든
            for (int pass = 0; pass < 2; pass++) {
                if (tryPoi(k, keep, is, kind, n, cand, used, placed, pass == 0 ? 150 : 1e9, out)) break;
            }
        }
        // 2026-12-03 섬 끝 (기준 반지름 밖 — 사용자 "땅 끝까지 늘려"): 안쪽 볼거리는 그대로 (후보 · 차례 그대로) 두고 바깥 후보로만 몇 곳 더
        String[] outer = outerPois(is.terrain());
        if (outer.length == 0) return;
        int RR = reach(is);
        List<int[]> oc = new ArrayList<>();
        for (int gx = (int) Math.floor((is.x() - RR) / cell); gx <= (int) Math.floor((is.x() + RR) / cell); gx++) {
            for (int gz = (int) Math.floor((is.z() - RR) / cell); gz <= (int) Math.floor((is.z() + RR) / cell); gz++) {
                int x = gx * cell + 6 + (int) (h(gx, gz, 401) * (cell - 12));
                int z = gz * cell + 6 + (int) (h(gx, gz, 402) * (cell - 12));
                double d = Math.hypot(x - is.x(), z - is.z());
                if (d <= R || d > RR) continue;
                oc.add(new int[] {x, z, (int) (h(gx, gz, 403) * 1_000_000)});
            }
        }
        oc.sort((a, b) -> Integer.compare(a[2], b[2]));
        boolean[] ou = new boolean[oc.size()];
        for (String kind : outer) tryPoi(k, keep, is, kind, need(kind), oc, ou, placed, 1e9, out);
    }

    /** 섬 끝 (기준 반지름 밖) 볼거리 — 해안 가까운 땅이 많아 어부 집 · 난파선 · 무덤 언덕 · 터 위주 */
    static String[] outerPois(String terrain) {
        return switch (terrain) {
            case "village" -> new String[] {"stilts", "wreck"};
            case "farm" -> new String[] {"stilts", "wreck", "hut"};
            case "desert" -> new String[] {"ruins", "camp", "obelisks", "wreck"};
            case "sea" -> new String[] {"stilts", "wreck"};
            case "north" -> new String[] {"barrow", "lodge"};
            case "snowcrown" -> new String[] {"barrow", "lodge", "stones"};
            case "cape", "muspel" -> new String[] {"ruins"};
            case "shieldwall" -> new String[] {"ruins", "camp", "wreck"};
            case "thunder" -> new String[] {"stilts", "stones", "wreck"};
            case "sage" -> new String[] {"ruins", "stones", "camp"};
            default -> new String[] {};
        };
    }

    static boolean tryPoi(Ctx k, List<double[]> keep, FieldPlan.Island is, String kind, Need n, List<int[]> cand, boolean[] used, List<int[]> placed, double roadMax,
            List<Poi> out) {
        for (int i = 0; i < cand.size(); i++) {
            if (used[i]) continue;
            int x = cand.get(i)[0];
            int z = cand.get(i)[1];
            boolean close = false;
            for (int[] p : placed) close |= Math.hypot(x - p[0], z - p[1]) < 110;
            if (close || near(keep, x, z, n.pad())) continue;
            FieldTerrain.Column c = k.c;
            if (!free(k.t, c, is, x, z, n.coastMin(), n.roadMin()) || c.coast > n.coastMax()) continue;
            double rd = k.road(x, z);
            if (rd > roadMax || rd < n.roadMin()) continue;
            int g = foot(k, x, z, n.reach(), n.steep());
            if (g < 0 || !roomy(k, is, x, z, n.reach() + 2)) continue;
            used[i] = true;
            placed.add(new int[] {x, z});
            out.add(new Poi(is.id(), kind, x, g, z, faceRoad(k, x, z)));
            keep.add(new double[] {x, z, kind.endsWith("fall") ? 22 : kind.equals("orchard") ? 16 : 13});
            return true;
        }
        return false;
    }

    static void poi(Ctx k, Blueprint b, String kind, String terrain, int x, int g, int z, String face, int seed) {
        switch (kind) {
            case "waterfall" -> massif(k, b, x, g, z, face, seed, terrain.equals("sea") ? "minecraft:stone|minecraft:andesite|minecraft:mossy_cobblestone|minecraft:stone|minecraft:tuff"
                    : "minecraft:stone|minecraft:mossy_cobblestone|minecraft:andesite|minecraft:stone|minecraft:cobblestone", "minecraft:moss_block|minecraft:grass_block|minecraft:grass_block", "water",
                    terrain.equals("thunder") ? "cherry" : terrain.equals("sea") ? "spruce" : "oak");
            case "oasisfall" -> massif(k, b, x, g, z, face, seed, "minecraft:sandstone|minecraft:smooth_sandstone|minecraft:sandstone|minecraft:cut_sandstone",
                    "minecraft:sandstone|minecraft:grass_block", "water", "palm");
            case "frozenfall" -> massif(k, b, x, g, z, face, seed, "minecraft:stone|minecraft:andesite|minecraft:stone|minecraft:packed_ice|minecraft:cobblestone", "minecraft:snow_block", "ice",
                    "snowspruce");
            case "lavafall" -> massif(k, b, x, g, z, face, seed, "minecraft:basalt[axis=y]|minecraft:blackstone|minecraft:polished_basalt[axis=y]|minecraft:blackstone",
                    "minecraft:blackstone|minecraft:basalt[axis=y]|minecraft:magma_block", "lava", "dead");
            case "hut", "lodge" -> {
                grade(k, b, x, g, z, face, 0, 1.5, 7.5, 11.5, 14);
                cabin(b, seed, kind.equals("lodge") ? LODGE : cabinPal(terrain));
            }
            case "stones" -> {
                grade(k, b, x, g, z, face, 0, 0, 9.5, 13, 9);
                stoneRing(b, seed, terrain);
            }
            case "ruins" -> {
                grade(k, b, x, g, z, face, 0, -1, 10, 14, 12);
                ruins(b, seed, ruinPal(terrain));
            }
            case "camp" -> {
                grade(k, b, x, g, z, face, 0, 0, 9.5, 13, 8);
                camp(k, b, x, g, z, face, terrain);
            }
            case "orchard" -> {
                grade(k, b, x, g, z, face, 0, 0, 12, 15.5, 11);
                orchard(b, seed);
            }
            case "stilts" -> {
                grade(k, b, x, g, z, face, 0, 1, 9.5, 12.5, 14);
                stilts(b, seed);
            }
            case "wreck" -> {
                grade(k, b, x, g, z, face, 0, 0, 9.5, 12.5, 13);
                FieldDomains.wreck(b, 0, 0);
                b.fill(-4, 0, 8, 4, 0, 9, "minecraft:sand|minecraft:gravel");
                b.set(-4, 1, -3, "minecraft:stripped_spruce_log[axis=z]");
                b.set(4, 1, 2, "minecraft:barrel[facing=east,open=false]");
            }
            case "barrow" -> {
                grade(k, b, x, g, z, face, 0, 0, 11, 14, 9);
                barrow(b, seed, terrain.equals("north") || terrain.equals("snowcrown"));
            }
            case "obelisks" -> {
                grade(k, b, x, g, z, face, 0, 0, 10, 13.5, 13);
                obeliskRing(b, seed);
            }
            default -> {
            }
        }
    }

    /** 메사 띠 (게임 쪽 FieldBlocks.BANDS 와 같은 차례 — 높이 두 칸마다) */
    static final String[] BANDS = {"minecraft:terracotta", "minecraft:orange_terracotta", "minecraft:yellow_terracotta", "minecraft:terracotta", "minecraft:red_terracotta",
        "minecraft:white_terracotta", "minecraft:light_gray_terracotta", "minecraft:orange_terracotta", "minecraft:brown_terracotta", "minecraft:terracotta"};

    /** 땅 겉흙 → 블록 (세계 높이 y — 메사 띠) */
    static String surf(FieldTerrain.Surface s, int y) {
        if (s == FieldTerrain.Surface.TERRACOTTA) return BANDS[Math.floorMod(Math.floorDiv(y, 2), BANDS.length)];
        return surf(s);
    }

    /** 땅 겉흙 → 블록 */
    static String surf(FieldTerrain.Surface s) {
        if (s == null) return "minecraft:dirt";
        return switch (s) {
            case GRASS -> "minecraft:grass_block";
            case SAND -> "minecraft:sand";
            case SANDSTONE -> "minecraft:sandstone";
            case RED_SAND -> "minecraft:red_sand";
            case TERRACOTTA -> "minecraft:terracotta";
            case GRAVEL -> "minecraft:gravel";
            case STONE -> "minecraft:stone";
            case SNOW -> "minecraft:snow_block";
            case PACKED_ICE -> "minecraft:packed_ice";
            case BLUE_ICE -> "minecraft:blue_ice";
            case PODZOL -> "minecraft:podzol";
            case MUD -> "minecraft:mud";
            case COARSE -> "minecraft:coarse_dirt";
            case CLAY -> "minecraft:clay";
            case VOID -> "minecraft:cobbled_deepslate";
            case VOID_DARK -> "minecraft:tuff";
            case SCULK -> "minecraft:sculk";
            case OBSIDIAN -> "minecraft:obsidian";
            case SOUL -> "minecraft:soul_soil";
            case BONE -> "minecraft:bone_block[axis=y]";
            case BASALT -> "minecraft:basalt[axis=y]";
            case BLACKSTONE -> "minecraft:blackstone";
            case MAGMA -> "minecraft:magma_block";
            case PATH -> "minecraft:dirt_path";
            case DIRT -> "minecraft:dirt";
            case DEEPSLATE -> "minecraft:deepslate";
            case CALCITE -> "minecraft:calcite";
        };
    }

    /**
     * 터 고르기 (볼거리 밑): 설계 (cx, cz) 둘레 반지름 core 안은 높이 0 (땅이 높으면 깎고 · 낮으면 채움 — 그 위 high 칸은 비움: 바닐라 나무 · 풀), core ~ outer 는
     * 0 에서 제 땅 높이로 부드럽게 (깎인 벽 · 드러난 돌 없이). 새 겉면은 그 칸 땅의 겉흙 (풀 · 모래 · 눈 …), 채운 곳은 그 아래 흙. 물 칸은 그대로.
     */
    static void grade(Ctx k, Blueprint b, int x0, int g, int z0, String face, double cx, double cz, double core, double outer, int high) {
        int tr = turns(face);
        int R = (int) Math.ceil(outer);
        for (int dx = (int) Math.floor(cx) - R; dx <= (int) Math.ceil(cx) + R; dx++) {
            for (int dz = (int) Math.floor(cz) - R; dz <= (int) Math.ceil(cz) + R; dz++) {
                double d = Math.hypot(dx - cx, dz - cz);
                if (d > outer) continue;
                FieldTerrain.Column c = k.t.sample(wx(x0, tr, dx, dz), wz(z0, tr, dx, dz), k.c2);
                if (!c.land() || c.hasWater()) continue;
                int tg = c.ground - g;
                int target;
                if (d <= core) target = 0;
                else {
                    double u = (d - core) / (outer - core);
                    target = (int) Math.round(tg * u * u * (3 - 2 * u));
                }
                if (target < tg) b.air(dx, target + 1, dz, dx, tg + 8, dz);
                else if (target - 1 >= tg + 1) b.fill(dx, tg + 1, dz, dx, target - 1, dz, surf(c.under, g + target - 1));
                if (target != tg || d <= core) b.set(dx, target, dz, surf(c.top, g + target));
                if (d <= core) b.air(dx, Math.max(target, tg) + 1, dz, dx, Math.max(target, tg) + high, dz);
            }
        }
    }

    // ------------------------------------------------------------------ 폭포 바위산

    /** 설계 방향 face 의 돌림 수 (south 0 · west 1 · north 2 · east 3) */
    static int turns(String face) {
        return switch (face) {
            case "west" -> 1;
            case "north" -> 2;
            case "east" -> 3;
            default -> 0;
        };
    }

    /** 바탕 (x0, z0, 돌림 tr) 의 설계 좌표 (dx, dz) → 세계 (x, z) */
    static int wx(int x0, int tr, int dx, int dz) {
        return x0 + switch (tr) {
            case 1 -> -dz;
            case 2 -> -dx;
            case 3 -> dz;
            default -> dx;
        };
    }

    static int wz(int z0, int tr, int dx, int dz) {
        return z0 + switch (tr) {
            case 1 -> dx;
            case 2 -> -dz;
            case 3 -> -dx;
            default -> dz;
        };
    }

    /**
     * 폭포 바위산: 둥근 바위 언덕 (가운데 z −4 · 반지름 약 10 · 높이 15 ~ 20) 을 앞 (z 2) 에서 깎은 벼랑 · 꼭대기 샘 웅덩이 → 협곡 물길 → 벼랑 끝에서 떨어지는
     * 폭 3 물줄기 (넘치는 물 1 · 떨어지는 물 8 — 물 칸을 그대로 놓음) → 밑 웅덩이 (가운데 z 6 · 반지름 4.2) · 꼭대기 나무 · 벼랑 덩굴 · 물가 풀. 언덕 칸마다 땅보다
     * 낮아지지 않고 (땅이 더 높으면 땅 높이), 그 위는 비움 (바닐라 나무 · 잎) — 언덕 밖 땅은 그대로. fluid = water (물) · lava (용암 — 무스펠 · 불 나라) · ice
     * (언 폭포 — 푸른 얼음 기둥 · 얼음 웅덩이). 자리표 mist · mist_top (물) / ember · ember_top (용암) / frost (얼음).
     */
    static void massif(Ctx k, Blueprint b, int x0, int g, int z0, String face, int seed, String rock, String top, String fluid, String tree) {
        int tr = turns(face);
        int R = 10;
        int cz = -4;
        int H = 15 + (int) (h(seed, 1, 411) * 6);
        String rock0 = rock.split("\\|")[0];
        double ph = h(seed, 2, 411) * 6.28;
        int N = 2 * R + 5;
        int[][] hh = new int[N][N];
        int sy = -1;
        for (int x = -R - 1; x <= R + 1; x++) {
            for (int z = cz - R - 1; z <= 2; z++) {
                double a = Math.atan2(z - cz, x);
                double rr = R * (0.88 + 0.08 * Math.sin(3 * a + ph) + 0.05 * Math.sin(5 * a + ph * 2));
                double q = Math.hypot(x, (z - cz) * 1.05) / rr;
                if (q > 1 || z > cut(seed, x)) continue;
                int v = (int) Math.round(H * Math.pow(1 - q * q, 0.62)) + (h(seed + x, z, 413) < 0.25 ? 1 : 0);
                if (v < 1) continue;
                hh[x + R + 2][z - cz + R + 2] = v;
                if (x == 0 && z == 2) sy = v - 1;
            }
        }
        if (sy < 6) sy = 6;
        // 꼭대기 샘 둘레를 낮춤 (반지름 4.6 — 웅덩이 둘레가 sy + 1 에서 천천히 오름) · 물길 양옆 벽은 sy + 1 이상 · 칸마다 땅보다 낮지 않게
        for (int x = -R - 1; x <= R + 1; x++) {
            for (int z = cz - R - 1; z <= 2; z++) {
                int v = hh[x + R + 2][z - cz + R + 2];
                if (v == 0) continue;
                double d = Math.hypot(x, z - cz);
                if (d < 4.6) v = Math.min(v, sy + 1 + Math.max(0, (int) Math.round((d - 2.7) * 1.6)));
                if (Math.abs(x) == 2 && z >= cz) v = Math.max(v, sy + 1);
                if (Math.abs(x) <= 1 && z >= cz) v = Math.max(v, sy);
                int tg = k.ground(wx(x0, tr, x, z), wz(z0, tr, x, z)) - g;
                if (Math.abs(x) > 2 || z < cz - 3) v = Math.max(v, tg);
                hh[x + R + 2][z - cz + R + 2] = v;
                b.fill(x, -3, z, x, v, z, rock);
                b.set(x, v, z, top);
                b.air(x, v + 1, z, x, Math.max(v, tg) + 12, z);
            }
        }
        String src = fluid.equals("lava") ? "minecraft:lava" : fluid.equals("ice") ? "minecraft:blue_ice" : "minecraft:water";
        // 샘 웅덩이 (반지름 2.7) · 물길 (폭 3 — 샘에서 벼랑 끝 z 2 까지)
        for (int x = -3; x <= 3; x++) {
            for (int z = cz - 3; z <= 2; z++) {
                boolean pool = Math.hypot(x, z - cz) <= 2.7;
                boolean channel = Math.abs(x) <= 1 && z >= cz;
                if (!pool && !channel) continue;
                b.air(x, sy + 1, z, x, H + 4, z);
                b.set(x, sy, z, fluid.equals("ice") ? (channel ? "minecraft:blue_ice" : "minecraft:ice") : src);
                b.set(x, sy - 1, z, rock0);
            }
        }
        // 밑 웅덩이 (가운데 z fz + 3 · 물 4.2 · 둘레 5.3 — 물 칸은 땅을 0 까지 깎음, 둘레는 땅 높이에 돌 · 이끼 돌)
        int fz = 3;
        for (int x = -6; x <= 6; x++) {
            for (int z = fz; z <= fz + 9; z++) {
                double q = Math.hypot(x, z - fz - 3);
                if (q > 5.3) continue;
                int tg = Math.max(0, k.ground(wx(x0, tr, x, z), wz(z0, tr, x, z)) - g);
                if (q > 4.2) {
                    b.set(x, tg, z, rock0);
                    if (h(seed + x, z, 414) < 0.35) b.set(x, tg + 1, z, fluid.equals("water") ? "minecraft:mossy_cobblestone" : rock0);
                    continue;
                }
                b.air(x, 1, z, x, tg + 8, z);
                if (fluid.equals("ice")) {
                    b.set(x, 0, z, "minecraft:ice|minecraft:packed_ice|minecraft:ice|minecraft:blue_ice");
                } else {
                    b.set(x, 0, z, src);
                    b.set(x, -1, z, q < 2.6 ? src : rock0);
                    b.set(x, -2, z, rock0);
                }
            }
        }
        // 넘치는 물 (z 3, sy) · 떨어지는 물 기둥 (z 3, 1 ~ sy − 1) — 웅덩이 다음에 (웅덩이가 덮지 않게)
        for (int x = -1; x <= 1; x++) {
            b.air(x, 1, fz, x, sy + 3, fz);
            if (fluid.equals("ice")) {
                b.fill(x, 1, fz, x, sy, fz, x == 0 ? "minecraft:blue_ice" : "minecraft:packed_ice|minecraft:blue_ice|minecraft:packed_ice");
                b.set(x, sy, fz + 1, "minecraft:packed_ice");
            } else {
                String fl = fluid.equals("lava") ? "minecraft:lava" : "minecraft:water";
                b.set(x, sy, fz, fl + "[level=1]");
                b.fill(x, 1, fz, x, sy - 1, fz, fl + "[level=8]");
            }
        }
        // 벼랑 덩굴 (물) · 얼음 고드름 (얼음) · 마그마 줄 (용암) — 벼랑 앞 칸의 땅 위만
        for (int x = -7; x <= 7; x++) {
            if (Math.abs(x) <= 1) continue;
            int c = cut(seed, x);
            int v = hh[x + R + 2][c - cz + R + 2];
            int tg = Math.max(0, k.ground(wx(x0, tr, x, c + 1), wz(z0, tr, x, c + 1)) - g);
            if (v < tg + 4) continue;
            double p = h(seed, x, 415);
            if (fluid.equals("water") && p < 0.55) {
                int len = 2 + (int) (h(seed, x, 416) * Math.min(6, v - tg - 2));
                for (int y = v - 1; y >= Math.max(tg + 1, v - len); y--) b.set(x, y, c + 1, "minecraft:vine[north=true,east=false,south=false,west=false,up=false]");
            } else if (fluid.equals("ice") && p < 0.5) {
                b.set(x, v - 1, c + 1, "minecraft:packed_ice");
                if (p < 0.25) b.set(x, v - 2, c + 1, "minecraft:packed_ice");
            } else if (fluid.equals("lava") && p < 0.3) {
                b.fill(x, tg + 1, c, x, Math.max(tg + 1, v - 2), c, "minecraft:magma_block|minecraft:blackstone");
            }
        }
        // 꼭대기 나무 둘
        for (int i = 0; i < 2; i++) {
            double a = ph + i * 2.6;
            int tx = (int) Math.round(Math.cos(a) * 6);
            int tz = cz + (int) Math.round(Math.sin(a) * 5) - 1;
            if (tz > 0 || Math.hypot(tx, tz - cz) < 4.5) continue;
            int v = hh[tx + R + 2][tz - cz + R + 2];
            if (v < 4) continue;
            tree(b, tx, v, tz, tree, seed + i * 7);
        }
        // 물가 (야자 둘 · 풀) · 자리표
        if (fluid.equals("water")) {
            int t1 = Math.max(0, k.ground(wx(x0, tr, -6, fz + 6), wz(z0, tr, -6, fz + 6)) - g);
            int t2 = Math.max(0, k.ground(wx(x0, tr, 6, fz + 2), wz(z0, tr, 6, fz + 2)) - g);
            if (tree.equals("palm")) {
                tree(b, -7, t1, fz + 6, "palm", seed + 11);
                tree(b, 7, t2, fz + 2, "palm", seed + 13);
            } else {
                b.set(-6, t1 + 1, fz + 6, "minecraft:fern");
                b.set(6, t2 + 1, fz + 2, "minecraft:large_fern[half=lower]");
                b.set(6, t2 + 2, fz + 2, "minecraft:large_fern[half=upper]");
            }
            b.mark("mist", 0.5, 0.2, fz + 1.5, "south");
            b.mark("mist_top", 0.5, sy + 0.6, fz + 0.5, "south");
        } else if (fluid.equals("lava")) {
            b.mark("ember", 0.5, 0.4, fz + 1.5, "south");
            b.mark("ember_top", 0.5, sy + 0.6, fz + 0.5, "south");
        } else {
            b.mark("frost", 0.5, sy * 0.5, fz + 1.5, "south");
        }
    }

    /** 벼랑 면 (설계 z) — 물줄기 둘레 (|x| ≤ 2) 는 z 2, 둘레는 한 칸씩 들쭉날쭉 */
    static int cut(int seed, int x) {
        return Math.abs(x) <= 2 ? 2 : 2 - (h(seed + x, 7, 412) < 0.4 ? 1 : 0) - (Math.abs(x) > 6 ? 1 : 0);
    }

    // ------------------------------------------------------------------ 오두막

    /** 오두막 재료: 기둥 · 벽 · 지붕 계단 · 지붕 반 블록 · 나무 (문 · 울타리) · 기초 · 밭 (true = 텃밭 · false = 눈) */
    record Pal(String log, String wall, String roof, String slab, String wood, String base, boolean garden) {}

    static final Pal OAK = new Pal("minecraft:oak_log[axis=y]", "minecraft:oak_planks", "minecraft:dark_oak_stairs", "minecraft:dark_oak_slab[type=bottom]", "oak",
            "minecraft:cobblestone|minecraft:mossy_cobblestone", true);
    static final Pal FISHER = new Pal("minecraft:stripped_spruce_log[axis=y]", "minecraft:spruce_planks", "minecraft:deepslate_tile_stairs",
            "minecraft:deepslate_tile_slab[type=bottom]", "spruce", "minecraft:cobblestone|minecraft:mossy_cobblestone", true);
    static final Pal LODGE = new Pal("minecraft:spruce_log[axis=y]", "minecraft:spruce_planks", "minecraft:spruce_stairs", "minecraft:spruce_slab[type=bottom]", "spruce",
            "minecraft:cobblestone|minecraft:stone_bricks", false);
    static final Pal MINKA = new Pal("minecraft:stripped_dark_oak_log[axis=y]", "minecraft:calcite", "minecraft:deepslate_tile_stairs",
            "minecraft:deepslate_tile_slab[type=bottom]", "spruce", "minecraft:polished_andesite|minecraft:andesite", true);

    static Pal cabinPal(String terrain) {
        return switch (terrain) {
            case "sea", "islet" -> FISHER;
            case "north", "snowcrown" -> LODGE;
            case "thunder" -> MINKA;
            default -> OAK;
        };
    }

    /** 오두막 (7 × 5 · 문 = +z): 돌 기초 · 모서리 기둥 · 판자 벽 · 창 · 맞배지붕 (처마 한 칸) · 굴뚝 (꼭대기 모닥불 연기) · 장작 · 안 화덕 · 통 · 마당 울타리 · 텃밭 */
    static void cabin(Blueprint b, int seed, Pal p) {
        b.fill(-4, -1, -3, 4, 0, 3, p.base());
        b.fill(-3, 1, -2, 3, 3, 2, p.wall());
        for (int[] c : new int[][] {{-3, -2}, {3, -2}, {-3, 2}, {3, 2}}) b.fill(c[0], 1, c[1], c[0], 3, c[1], p.log());
        b.air(-2, 1, -1, 2, 3, 1);
        b.fill(-2, 0, -1, 2, 0, 1, "minecraft:" + p.wood() + "_planks");
        b.set(0, 1, 2, "minecraft:" + p.wood() + "_door[facing=south,half=lower,hinge=left,open=false,powered=false]");
        b.set(0, 2, 2, "minecraft:" + p.wood() + "_door[facing=south,half=upper,hinge=left,open=false,powered=false]");
        for (int[] w : new int[][] {{-2, 2}, {2, 2}, {-3, 0}, {3, 0}, {0, -2}}) b.set(w[0], 2, w[1], "minecraft:glass_pane");
        // 지붕: 처마 x ±4 (높이 4) → x ±1 (높이 7) · 꼭대기 들보 (x 0) · 앞뒤 박공 (높이 y 에서 x ±(7 − y)) · 벽 위 한 줄
        for (int k = 0; k <= 3; k++) {
            for (int zz = -3; zz <= 3; zz++) {
                b.set(-4 + k, 4 + k, zz, p.roof() + "[facing=east,half=bottom]");
                b.set(4 - k, 4 + k, zz, p.roof() + "[facing=west,half=bottom]");
            }
            if (k < 3) {
                b.fill(-(3 - k), 4 + k, -2, 3 - k, 4 + k, -2, p.wall());
                b.fill(-(3 - k), 4 + k, 2, 3 - k, 4 + k, 2, p.wall());
            }
        }
        b.fill(-3, 4, -2, -3, 4, 2, p.wall());
        b.fill(3, 4, -2, 3, 4, 2, p.wall());
        b.fill(0, 7, -3, 0, 7, 3, p.log().replace("axis=y", "axis=z"));
        b.fill(0, 8, -3, 0, 8, 3, p.slab());
        b.set(0, 5, 2, "minecraft:glass_pane");
        // 굴뚝 · 연기
        b.fill(-2, 1, -3, -2, 8, -3, "minecraft:cobblestone|minecraft:mossy_cobblestone|minecraft:stone_bricks");
        b.set(-2, 9, -3, "minecraft:campfire[lit=true,signal_fire=true,facing=north]");
        // 안: 화덕 · 통 · 침대 대신 양털 · 등
        b.set(-2, 1, -1, "minecraft:furnace[facing=east,lit=true]");
        b.set(2, 1, -1, "minecraft:barrel[facing=up,open=false]");
        b.set(2, 1, 0, "minecraft:crafting_table");
        b.set(-2, 1, 1, "minecraft:red_wool");
        b.set(1, 3, 0, "minecraft:lantern[hanging=true]");
        b.set(-1, 2, 3, "minecraft:wall_torch[facing=south]");
        b.set(1, 2, 3, "minecraft:wall_torch[facing=south]");
        // 장작 (옆 벽) · 도끼 대신 그루터기
        String wood = p.wood().equals("oak") ? "minecraft:oak_log" : "minecraft:spruce_log";
        b.fill(4, 1, -2, 4, 2, 0, wood + "[axis=z]");
        b.set(4, 1, 2, wood + "[axis=y]");
        // 마당 울타리 (앞 z 6 · 문 자리 x 0 비움) · 텃밭 / 눈 더미
        String fence = "minecraft:" + p.wood() + "_fence";
        for (int xx = -4; xx <= 4; xx++) if (xx != 0 && h(seed, xx, 416) < 0.85) b.set(xx, 1, 6, fence);
        b.fill(-4, 1, 3, -4, 1, 6, fence);
        b.fill(4, 1, 4, 4, 1, 6, fence);
        b.fill(0, 0, 3, 0, 0, 7, "minecraft:dirt_path");
        if (p.garden()) {
            b.fill(-3, 0, 4, -1, 0, 5, "minecraft:farmland[moisture=7]");
            b.set(-2, 0, 4, "minecraft:water");
            b.set(-3, 1, 4, "minecraft:carrots[age=7]");
            b.set(-1, 1, 4, "minecraft:potatoes[age=7]");
            b.set(-3, 1, 5, "minecraft:carrots[age=7]");
            b.set(-2, 1, 5, "minecraft:wheat[age=7]");
            b.set(-1, 1, 5, "minecraft:beetroots[age=3]");
            b.set(2, 1, 5, "minecraft:composter[level=3]");
        } else {
            b.set(2, 1, 4, "minecraft:snow[layers=3]");
            b.set(-2, 1, 5, "minecraft:snow[layers=2]");
            b.set(-3, 1, 4, "minecraft:spruce_log[axis=x]");
            b.set(-2, 1, 4, "minecraft:spruce_log[axis=x]");
        }
    }

    // ------------------------------------------------------------------ 선돌 · 폐허 · 야영지

    /** 선돌 고리 (반지름 7.5 · 여덟 — 하나는 쓰러짐) · 가운데 제단 · 빛 (섬마다 재료) */
    static void stoneRing(Blueprint b, int seed, String terrain) {
        String[] m = switch (terrain) {
            case "desert", "sage" -> new String[] {"minecraft:sandstone|minecraft:cut_sandstone|minecraft:smooth_sandstone", "minecraft:chiseled_sandstone", "minecraft:lantern[hanging=false]",
                    "minecraft:smooth_sandstone"};
            case "shieldwall" -> new String[] {"minecraft:red_sandstone|minecraft:cut_red_sandstone|minecraft:smooth_red_sandstone", "minecraft:chiseled_red_sandstone",
                    "minecraft:lantern[hanging=false]", "minecraft:smooth_red_sandstone"};
            case "north", "snowcrown" -> new String[] {"minecraft:stone|minecraft:andesite|minecraft:cobblestone|minecraft:stone", "minecraft:blue_ice", "minecraft:soul_lantern[hanging=false]",
                    "minecraft:polished_andesite"};
            case "cape" -> new String[] {"minecraft:deepslate_tiles|minecraft:polished_deepslate|minecraft:deepslate_bricks", "minecraft:crying_obsidian",
                    "minecraft:soul_lantern[hanging=false]", "minecraft:polished_deepslate"};
            case "thunder" -> new String[] {"minecraft:stone|minecraft:mossy_cobblestone|minecraft:andesite", "minecraft:waxed_oxidized_cut_copper", "minecraft:lantern[hanging=false]",
                    "minecraft:polished_andesite"};
            default -> new String[] {"minecraft:mossy_cobblestone|minecraft:stone|minecraft:mossy_stone_bricks|minecraft:andesite", "minecraft:chiseled_stone_bricks",
                    "minecraft:lantern[hanging=false]", "minecraft:mossy_stone_bricks|minecraft:stone_bricks"};
        };
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if (Math.hypot(dx, dz) <= 3.2) b.set(dx, 0, dz, m[3]);
        int n = 8;
        int fallen = (int) (h(seed, 0, 417) * n);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n + h(seed, i, 417) * 0.2;
            int x = (int) Math.round(Math.cos(a) * 7.5);
            int z = (int) Math.round(Math.sin(a) * 7.5);
            int hgt = 3 + (int) (h(seed, i, 418) * 3) + (i % 2 == 0 ? 1 : 0);
            if (i == fallen) {
                int ox = (int) Math.round(Math.cos(a + 1.2));
                int oz = (int) Math.round(Math.sin(a + 1.2));
                for (int q = 0; q < hgt; q++) b.set(x + ox * q, 1, z + oz * q, m[0]);
                continue;
            }
            b.fill(x, -1, z, x, hgt, z, m[0]);
            b.set(x, 1 + hgt / 2, z, m[1]);
            // 받침 돌 · 이끼
            if (h(seed, i, 419) < 0.5) b.set(x + (x > 0 ? 1 : -1), 1, z, m[0]);
        }
        b.fill(-1, 1, -1, 1, 1, 1, m[3]);
        b.set(0, 2, 0, m[1]);
        b.set(0, 3, 0, m[2]);
        // 제단 둘레 꽃 · 초 (마을 · 농장 · 바다)
        if (!terrain.equals("north") && !terrain.equals("snowcrown") && !terrain.equals("cape") && !terrain.equals("desert") && !terrain.equals("shieldwall")) {
            b.set(2, 1, 1, "minecraft:poppy");
            b.set(-2, 1, -1, "minecraft:oxeye_daisy");
            b.set(1, 1, -2, "minecraft:cornflower");
        }
    }

    /** 폐허 재료: 벽 · 계단 · 반 블록 · 장식 · 빛 · 이끼 끼는지 */
    record Ruin(String wall, String stairs, String slab, String accent, String light, boolean moss) {}

    static Ruin ruinPal(String terrain) {
        return switch (terrain) {
            case "desert", "sage" -> new Ruin("minecraft:sandstone|minecraft:cut_sandstone|minecraft:smooth_sandstone|minecraft:sandstone", "minecraft:sandstone_stairs",
                    "minecraft:sandstone_slab", "minecraft:chiseled_sandstone", "minecraft:lantern[hanging=false]", false);
            case "shieldwall" -> new Ruin("minecraft:red_sandstone|minecraft:cut_red_sandstone|minecraft:smooth_red_sandstone", "minecraft:red_sandstone_stairs",
                    "minecraft:red_sandstone_slab", "minecraft:chiseled_red_sandstone", "minecraft:lantern[hanging=false]", false);
            case "muspel" -> new Ruin("minecraft:polished_blackstone_bricks|minecraft:cracked_polished_blackstone_bricks|minecraft:blackstone|minecraft:polished_blackstone_bricks",
                    "minecraft:polished_blackstone_brick_stairs", "minecraft:polished_blackstone_brick_slab", "minecraft:gilded_blackstone", "minecraft:magma_block", false);
            case "cape" -> new Ruin("minecraft:deepslate_bricks|minecraft:cracked_deepslate_bricks|minecraft:tuff_bricks|minecraft:deepslate_bricks", "minecraft:deepslate_brick_stairs",
                    "minecraft:deepslate_brick_slab", "minecraft:chiseled_deepslate", "minecraft:soul_lantern[hanging=false]", false);
            default -> new Ruin("minecraft:stone_bricks|minecraft:mossy_stone_bricks|minecraft:cracked_stone_bricks|minecraft:cobblestone", "minecraft:stone_brick_stairs",
                    "minecraft:stone_brick_slab", "minecraft:chiseled_stone_bricks", "minecraft:lantern[hanging=false]", true);
        };
    }

    /**
     * 옛 예배당 터 (11 × 10 · 문 = +z): 깨진 바닥 · 높이가 고르지 않은 벽 (모서리는 높게) · 아치 문 (거꾸로 계단) · 옆벽 창 · 안쪽 제단과 빛 · 앞의 부러진 기둥 둘 · 쓰러진
     * 기둥 토막 · 흩어진 돌 · (돌이면) 이끼 · 덩굴.
     */
    static void ruins(Blueprint b, int seed, Ruin p) {
        String w0 = p.wall().split("\\|")[0];
        for (int x = -5; x <= 5; x++) for (int z = -7; z <= 3; z++) if (h(seed + x, z, 420) < 0.75) b.set(x, 0, z, p.wall());
        // 벽 (x ±5 · 뒤 z −7 · 앞 z 3)
        for (int x = -5; x <= 5; x++) {
            for (int z = -7; z <= 3; z++) {
                boolean edge = Math.abs(x) == 5 || z == -7 || z == 3;
                if (!edge) continue;
                boolean corner = Math.abs(x) == 5 && (z == -7 || z == 3);
                int hgt = corner ? 6 + (int) (h(seed, x * 7 + z, 421) * 3) : 1 + (int) (h(seed + x, z * 3, 422) * 5);
                if (z == 3 && Math.abs(x) <= 2) hgt = Math.abs(x) == 2 ? 5 : 0; // 문
                if (hgt <= 0) continue;
                b.fill(x, -1, z, x, hgt, z, p.wall());
                if (corner) b.set(x, hgt + 1, z, p.slab() + "[type=bottom]");
            }
        }
        // 아치 문 (x −1 ~ 1, 높이 1 ~ 3) · 위 장식
        b.set(-1, 4, 3, p.stairs() + "[facing=west,half=top]");
        b.set(1, 4, 3, p.stairs() + "[facing=east,half=top]");
        b.set(0, 4, 3, p.wall());
        b.set(0, 5, 3, p.accent());
        // 옆벽 창 (높이 2 ~ 3 — 벽이 그만큼 남은 곳만 보이게 공기)
        b.air(-5, 2, -2, -5, 3, -2);
        b.air(5, 2, -4, 5, 3, -4);
        // 제단 · 빛
        b.fill(-1, 1, -6, 1, 1, -5, p.wall());
        b.set(0, 2, -6, p.accent());
        b.set(0, 3, -6, p.light());
        b.set(-1, 2, -5, p.stairs() + "[facing=north,half=bottom]");
        b.set(1, 2, -5, p.stairs() + "[facing=north,half=bottom]");
        // 앞 부러진 기둥 둘 · 쓰러진 토막
        for (int sd : new int[] {-1, 1}) {
            int hgt = 2 + (int) (h(seed, sd, 423) * 5);
            b.fill(sd * 4, -1, 6, sd * 4, hgt, 6, w0);
            b.set(sd * 4, 1, 6, p.accent());
        }
        for (int q = 0; q < 4; q++) b.set(-6 + q, 1, 8, w0);
        b.set(-2, 1, 8, p.slab() + "[type=bottom]");
        // 흩어진 돌 · 이끼 · 덩굴
        for (int q = 0; q < 10; q++) {
            int x = (int) ((h(seed, q, 424) - 0.5) * 16);
            int z = (int) ((h(seed, q, 425) - 0.5) * 16) - 2;
            if (Math.abs(x) < 5 && z > -7 && z < 3) b.set(x, 1, z, p.slab() + "[type=bottom]");
            else b.set(x, 1, z, p.wall());
        }
        if (p.moss()) {
            for (int q = 0; q < 8; q++) {
                int x = (int) ((h(seed, q, 426) - 0.5) * 9);
                int z = -6 + (int) (h(seed, q, 427) * 8);
                b.set(x, 1, z, "minecraft:moss_carpet");
            }
            b.set(-5, 3, 4, "minecraft:vine[north=true,east=false,south=false,west=false,up=false]");
            b.set(-5, 2, 4, "minecraft:vine[north=true,east=false,south=false,west=false,up=false]");
            b.set(5, 2, -8, "minecraft:vine[south=true,east=false,north=false,west=false,up=false]");
        }
    }

    /** 천막 야영지: 천막 둘 (섬마다 색) · 모닥불과 통나무 의자 · 짐 (통 · 상자 · 건초) · 장대 등 */
    static void camp(Ctx k, Blueprint b, int x, int g, int z, String face, String terrain) {
        String[] colors = switch (terrain) {
            case "desert" -> new String[] {"orange", "yellow"};
            case "shieldwall" -> new String[] {"red", "brown"};
            case "sage" -> new String[] {"light_blue", "white"};
            case "north", "snowcrown" -> new String[] {"white", "light_gray"};
            default -> new String[] {"brown", "green"};
        };
        FieldCamps.tent(child(k, x, g, z, face, -7, -6), colors[0]);
        FieldCamps.tent(child(k, x, g, z, face, 2, -7), colors[1]);
        FieldCamps.campfire(child(k, x, g, z, face, 0, 3), false);
        b.set(-6, 1, 4, "minecraft:barrel[facing=up,open=false]");
        b.set(-6, 2, 4, "minecraft:barrel[facing=up,open=false]");
        b.set(-5, 1, 5, "minecraft:chest[facing=north,type=single,waterlogged=false]");
        b.set(6, 1, 5, "minecraft:hay_block[axis=x]");
        b.set(7, 1, 5, "minecraft:hay_block[axis=x]");
        b.set(6, 2, 5, "minecraft:hay_block[axis=x]");
        b.fill(5, 1, 1, 5, 3, 1, "minecraft:spruce_fence");
        b.set(5, 4, 1, "minecraft:lantern[hanging=false]");
        b.fill(-5, 0, -1, 5, 0, 1, "minecraft:coarse_dirt|minecraft:dirt_path|minecraft:coarse_dirt");
    }

    /** 바탕 설계 (x, g, z, face) 의 설계 좌표 (dx, dz) 에 선, 같은 방향의 작은 설계 (FieldCamps 함수가 (0, 0) 기준) */
    static Blueprint child(Ctx k, int x, int g, int z, String face, int dx, int dz) {
        int tr = turns(face);
        return k.add(wx(x, tr, dx, dz), g, wz(z, tr, dx, dz), face);
    }

    /** 과수원 (사과나무 세 줄 · 울타리 · 건초 · 퇴비통) */
    static void orchard(Blueprint b, int seed) {
        for (int x = -8; x <= 8; x += 4) {
            for (int z = -7; z <= 7; z += 7) {
                if (x == 0 || h(seed + x, z, 428) < 0.12) continue;
                FieldDomains.orchardTree(b, x, z, seed + x * 3 + z);
            }
        }
        for (int x = -10; x <= 10; x++) {
            if (Math.abs(x) > 1) b.set(x, 1, 10, "minecraft:oak_fence");
            b.set(x, 1, -10, "minecraft:oak_fence");
        }
        for (int z = -10; z <= 10; z++) {
            b.set(-10, 1, z, "minecraft:oak_fence");
            b.set(10, 1, z, "minecraft:oak_fence");
        }
        b.set(-10, 2, 10, "minecraft:lantern[hanging=false]");
        b.set(10, 2, 10, "minecraft:lantern[hanging=false]");
        b.fill(-1, 0, -9, 1, 0, 10, "minecraft:dirt_path|minecraft:coarse_dirt|minecraft:dirt_path");
        FieldDomains.hayStack(b, 6, 9 - 1);
        b.set(-6, 1, 8, "minecraft:composter[level=4]");
        b.set(-7, 1, 8, "minecraft:barrel[facing=up,open=false]");
    }

    /** 기둥 위 어부 집 둘 · 그물 말리는 대 · 통 · 작은 배 (뒤집힌 판자) */
    static void stilts(Blueprint b, int seed) {
        for (int k = 0; k < 2; k++) {
            int x = k == 0 ? -5 : 5;
            int z = k == 0 ? -2 : 2;
            for (int[] c : new int[][] {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) b.fill(x + c[0], -2, z + c[1], x + c[0], 3, z + c[1], "minecraft:stripped_spruce_log[axis=y]");
            b.fill(x - 2, 4, z - 2, x + 2, 4, z + 2, "minecraft:spruce_planks");
            b.fill(x - 2, 5, z - 2, x + 2, 7, z + 2, "minecraft:spruce_planks");
            b.air(x - 1, 5, z - 1, x + 1, 7, z + 1);
            b.air(x, 5, z + 2, x, 6, z + 2);
            b.set(x + 2, 6, z, "minecraft:glass_pane");
            b.set(x - 2, 6, z, "minecraft:glass_pane");
            for (int q = 0; q <= 2; q++) {
                for (int zz = z - 3; zz <= z + 3; zz++) {
                    b.set(x - 3 + q, 8 + q, zz, "minecraft:spruce_stairs[facing=east,half=bottom]");
                    b.set(x + 3 - q, 8 + q, zz, "minecraft:spruce_stairs[facing=west,half=bottom]");
                }
            }
            b.fill(x, 10, z - 3, x, 10, z + 3, "minecraft:stripped_spruce_log[axis=z]");
            b.fill(x, 11, z - 3, x, 11, z + 3, "minecraft:spruce_slab[type=bottom]");
            b.fill(x - 2, 8, z - 2, x + 2, 8, z + 2, "minecraft:spruce_planks");
            b.air(x - 1, 8, z - 1, x + 1, 8, z + 1);
            b.fill(x - 1, 9, z - 2, x + 1, 9, z - 2, "minecraft:spruce_planks");
            b.fill(x - 1, 9, z + 2, x + 1, 9, z + 2, "minecraft:spruce_planks");
            // 사다리 (뒤에 받침 기둥)
            b.fill(x, -1, z + 3, x, 3, z + 3, "minecraft:stripped_spruce_log[axis=y]");
            for (int y = 1; y <= 4; y++) b.set(x, y, z + 4, "minecraft:ladder[facing=south]");
            b.set(x, 4, z + 3, "minecraft:spruce_planks");
            b.set(x + 1, 7, z + 3, "minecraft:lantern[hanging=true]");
            b.fill(x + 1, 8, z + 3, x + 1, 9, z + 3, "minecraft:iron_chain[axis=y]");
            b.set(x - 1, 5, z - 1, "minecraft:barrel[facing=up,open=false]");
        }
        // 그물 말리는 대 (울타리 두 기둥 · 거미줄) · 통 · 뒤집힌 작은 배
        b.fill(-2, 1, 6, -2, 2, 6, "minecraft:spruce_fence");
        b.fill(2, 1, 6, 2, 2, 6, "minecraft:spruce_fence");
        b.fill(-1, 2, 6, 1, 2, 6, "minecraft:cobweb");
        b.set(-1, 3, 6, "minecraft:spruce_slab[type=bottom]");
        b.set(0, 3, 6, "minecraft:spruce_slab[type=bottom]");
        b.set(1, 3, 6, "minecraft:spruce_slab[type=bottom]");
        b.set(3, 1, -5, "minecraft:barrel[facing=up,open=false]");
        b.set(4, 1, -5, "minecraft:barrel[facing=up,open=true]");
        b.fill(-1, 1, -5, 1, 1, -5, "minecraft:spruce_stairs[facing=north,half=top]");
        b.fill(-1, 1, -4, 1, 1, -4, "minecraft:spruce_slab[type=top]");
    }

    /** 무덤 언덕 (풀 · 눈 덮인 둔덕 · 돌 입구와 쇠창살 · 해골 · 둘레 선돌 여섯) */
    static void barrow(Blueprint b, int seed, boolean snow) {
        String top = snow ? "minecraft:snow_block|minecraft:snow_block|minecraft:podzol" : "minecraft:grass_block|minecraft:grass_block|minecraft:moss_block";
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                double r = Math.hypot(x, z * 1.15);
                if (r > 7) continue;
                int hh = (int) Math.round(Math.sqrt(49 - r * r) * 0.72);
                if (hh <= 0) continue;
                b.fill(x, 0, z, x, hh, z, "minecraft:dirt");
                b.set(x, hh, z, top);
            }
        }
        b.fill(-2, 0, 4, 2, 4, 7, "minecraft:stone_bricks|minecraft:mossy_stone_bricks|minecraft:cracked_stone_bricks");
        b.air(-1, 1, 4, 1, 3, 7);
        b.set(-1, 3, 7, "minecraft:stone_brick_stairs[facing=west,half=top]");
        b.set(1, 3, 7, "minecraft:stone_brick_stairs[facing=east,half=top]");
        b.fill(-1, 1, 7, 1, 2, 7, "minecraft:iron_bars");
        b.set(0, 3, 7, "minecraft:iron_bars");
        b.set(0, 5, 7, "minecraft:skeleton_skull[rotation=0]");
        b.set(0, 1, 5, "minecraft:soul_lantern[hanging=false]");
        b.fill(-1, 0, 8, 1, 0, 10, "minecraft:gravel|minecraft:cobblestone");
        for (int q = 0; q < 6; q++) {
            double a = Math.PI * 2 * q / 6 + 0.5;
            int x = (int) Math.round(Math.cos(a) * 10);
            int z = (int) Math.round(Math.sin(a) * 10);
            b.fill(x, -1, z, x, 2 + q % 3, z, "minecraft:mossy_cobblestone|minecraft:stone|minecraft:cobblestone");
        }
    }

    /** 오벨리스크 고리 (사막) — 다섯 · 가운데 제단 · 금 끝 · 모래 바닥 */
    static void obeliskRing(Blueprint b, int seed) {
        for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) if (Math.hypot(x, z) <= 9.5 && h(seed + x, z, 429) < 0.4) b.set(x, 0, z, "minecraft:smooth_sandstone|minecraft:cut_sandstone");
        for (int q = 0; q < 5; q++) {
            double a = Math.PI * 2 * q / 5 + Math.PI / 2;
            int x = (int) Math.round(Math.cos(a) * 8);
            int z = (int) Math.round(Math.sin(a) * 8);
            FieldDomains.obelisk(b, x, z, 7 + (q % 2) * 3, "minecraft:cut_sandstone", "minecraft:chiseled_sandstone|minecraft:sandstone|minecraft:smooth_sandstone", "minecraft:gold_block");
        }
        b.fill(-2, 0, -2, 2, 1, 2, "minecraft:smooth_sandstone");
        b.set(0, 2, 0, "minecraft:chiseled_sandstone");
        b.set(0, 3, 0, "minecraft:lantern[hanging=false]");
        b.set(2, 2, 0, "minecraft:sandstone_slab[type=bottom]");
        b.set(-2, 2, 0, "minecraft:sandstone_slab[type=bottom]");
    }

    // ================================================================== 바위 봉우리

    static void crags(Ctx k, List<double[]> keep, FieldPlan.Island is, Style st) {
        int R = reach(is);
        int cell = 48;
        for (int gx = (int) Math.floor((is.x() - R) / cell); gx <= (int) Math.floor((is.x() + R) / cell); gx++) {
            for (int gz = (int) Math.floor((is.z() - R) / cell); gz <= (int) Math.floor((is.z() + R) / cell); gz++) {
                if (h(gx, gz, 431) > st.crag()) continue;
                int x = gx * cell + 8 + (int) (h(gx, gz, 432) * (cell - 16));
                int z = gz * cell + 8 + (int) (h(gx, gz, 433) * (cell - 16));
                if (near(keep, x, z, 8)) continue;
                FieldTerrain.Column c = k.c;
                if (!free(k.t, c, is, x, z, 8, 12)) continue;
                if (forested(c.biome) && h(gx, gz, 434) < 0.6) continue;
                int g = foot(k, x, z, 3, 6);
                if (g < 0) continue;
                String biome = c.biome;
                double coast = c.coast;
                Blueprint b = k.add(x, g, z, "south");
                int seed = gx * 977 + gz * 13 + is.index();
                switch (is.terrain()) {
                    case "desert" -> {
                        if (biome.contains("mesa")) hoodoo(b, seed, 7, 9);
                        else FieldClusters.butte(b, seed, FieldClusters.DUNE_BANDS, 0.85); // 2026-12-03 띠 무늬 뷰트 (사암 첨탑은 모래와 같은 빛이라 멀리서 안 보였음)
                    }
                    case "shieldwall" -> {
                        if (biome.contains("fissure")) FieldDecor.crag(b, seed, false);
                        else hoodoo(b, seed, 7, 8);
                    }
                    case "sea", "islet" -> spire(b, seed, "minecraft:stone|minecraft:andesite|minecraft:cobblestone|minecraft:mossy_cobblestone|minecraft:tuff", "minecraft:moss_block",
                            coast < 40 ? 1.3 : 0.8);
                    case "north", "snowcrown" -> spire(b, seed, "minecraft:stone|minecraft:andesite|minecraft:deepslate|minecraft:stone|minecraft:cobblestone", "minecraft:snow_block", 1.0);
                    case "cape" -> FieldDecor.crag(b, seed, false);
                    case "muspel" -> spire(b, seed, "minecraft:basalt[axis=y]|minecraft:blackstone|minecraft:polished_basalt[axis=y]|minecraft:blackstone", "minecraft:magma_block", 1.1);
                    case "sage" -> spire(b, seed, "minecraft:sandstone|minecraft:calcite|minecraft:smooth_sandstone|minecraft:sandstone", null, 0.85);
                    default -> spire(b, seed, "minecraft:stone|minecraft:mossy_cobblestone|minecraft:andesite|minecraft:stone", "minecraft:moss_block", 0.65);
                }
                keep.add(new double[] {x, z, 6});
            }
        }
    }

    /** 바위 봉우리 (가운데 큰 바위 + 작은 바위 둘셋 · 위로 가늘어짐 · 모자 cap) — scale = 높이 배수 */
    static void spire(Blueprint b, int seed, String mat, String cap, double scale) {
        int n = 2 + (int) (h(seed, 1, 441) * 3);
        for (int k = 0; k < n; k++) {
            int ox = k == 0 ? 0 : (int) Math.round((h(seed, k, 442) - 0.5) * 9);
            int oz = k == 0 ? 0 : (int) Math.round((h(seed, k, 443) - 0.5) * 9);
            int H = (int) Math.round(((k == 0 ? 8 : 3) + h(seed, k, 444) * (k == 0 ? 9 : 5)) * scale);
            double r0 = (k == 0 ? 2.4 : 1.4) + h(seed, k, 445) * 0.9;
            double lx = (h(seed, k, 447) - 0.5) * 0.5;
            double lz = (h(seed, k, 448) - 0.5) * 0.5;
            for (int y = -3; y <= H; y++) {
                double f = (double) Math.max(0, y) / (H + 1);
                double r = r0 * (1 - f * 0.85) + 0.35;
                double cx = ox + lx * Math.max(0, y);
                double czz = oz + lz * Math.max(0, y);
                for (int x = (int) Math.floor(cx - r); x <= (int) Math.ceil(cx + r); x++) {
                    for (int z = (int) Math.floor(czz - r); z <= (int) Math.ceil(czz + r); z++) {
                        if (Math.hypot(x - cx, z - czz) > r) continue;
                        b.set(x, y, z, cap != null && y >= H - 1 && h(seed + x, z + y, 446) < 0.7 ? cap : mat);
                    }
                }
            }
        }
    }

    /** 붉은 층 바위 (후두 — 테라코타 띠 · 위가 넓은 모자) */
    static void hoodoo(Blueprint b, int seed, int base, int var) {
        int H = base + (int) (h(seed, 1, 447) * var);
        String[] bands = {"minecraft:red_sandstone", "minecraft:terracotta", "minecraft:orange_terracotta", "minecraft:red_sandstone", "minecraft:white_terracotta",
            "minecraft:brown_terracotta", "minecraft:red_terracotta"};
        int off = (int) (h(seed, 2, 447) * bands.length);
        for (int y = -2; y <= H; y++) {
            double r = y > H - 2 ? 2.3 : 1.25 + 0.55 * Math.sin(y * 0.9 + seed % 5);
            if (y < 2) r += 0.7;
            String m = bands[Math.floorMod(y / 2 + off, bands.length)];
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (Math.hypot(x, z) <= r) b.set(x, y, z, m);
        }
        b.set(0, H + 1, 0, "minecraft:red_sandstone_slab[type=bottom]");
    }

    // ================================================================== 흩뿌림

    /** 무게 있는 종류 표 */
    static final class Table {
        final String[] names;
        final double[] cum;

        Table(String spec) {
            String[] parts = spec.split(" ");
            names = new String[parts.length];
            cum = new double[parts.length];
            double s = 0;
            for (int i = 0; i < parts.length; i++) {
                int c = parts[i].lastIndexOf(':');
                names[i] = parts[i].substring(0, c);
                s += Double.parseDouble(parts[i].substring(c + 1));
                cum[i] = s;
            }
            for (int i = 0; i < cum.length; i++) cum[i] /= s;
        }

        String pick(double k) {
            for (int i = 0; i < cum.length; i++) if (k < cum[i]) return names[i];
            return names[names.length - 1];
        }
    }

    static final Map<String, Table> TABLES = new HashMap<>();

    static {
        // 숲 (낮은 것만)
        TABLES.put("forest_oak", new Table("rocks_moss:35 log_oak:30 stump_oak:20 bush_azalea:15"));
        TABLES.put("forest_spruce", new Table("rocks_moss:35 log_spruce:25 stump_spruce:20 cairn_cobble:20"));
        TABLES.put("forest_snow", new Table("rocks_snow:35 log_spruce:25 stump_spruce:20 cairn_cobble:20"));
        TABLES.put("forest_mire", new Table("log_mangrove:30 stump_mangrove:20 bush_mangrove:25 rocks_moss:15 deadbush_mud:10"));
        TABLES.put("forest_cherry", new Table("rocks_moss:25 petals:35 log_cherry:15 lantern:15 bamboo:10"));
        // 마을 섬 · 농장 섬
        TABLES.put("village", new Table("grove_oak:9 grove_birch:4 rocks_moss:16 bush_azalea:13 wall_cobble:11 log_oak:9 shrine:6 stump_oak:6 cairn_cobble:4 hay:4 cart:3"));
        TABLES.put("farm", new Table("hay:13 scarecrow:9 grove_oak:6 wall_cobble:13 pumpkins:8 rocks_moss:10 bush_oak:8 cart:6 log_oak:6 shrine:4 grove_birch:2 stump_oak:3"));
        // 사막 섬
        TABLES.put("dunes", new Table("cactus:20 bones_sand:12 ruin_sand:12 rocks_sand:14 deadbush_sand:14 obelisk:6 pillar_sand:10 skull_sand:4 grove_dead:4"));
        TABLES.put("mesa", new Table("rocks_red:22 hoodoo:16 bones_red:10 deadbush_red:16 cactus_red:10 ruin_red:10 pillar_red:6 grove_dead:3"));
        TABLES.put("oasis", new Table("grove_palm:18 bush_jungle:20 rocks_sand:16 ruin_sand:10 pillar_sand:10 deadbush_sand:10"));
        // 바다 섬 · 작은 섬
        TABLES.put("shore", new Table("driftwood:40 rocks_moss:30 cairn_cobble:15 bones_sea:15"));
        TABLES.put("sea", new Table("rocks_moss:25 grove_spruce:10 cairn_cobble:15 shrine:10 bush_spruce:15 log_spruce:15"));
        // 북쪽 · 눈꽃성
        TABLES.put("peaks", new Table("rocks_snow:26 grove_snowspruce:6 iceshard:14 cairn_cobble:14 frozenbones:8 shrine_soul:8 log_spruce:6 stump_spruce:6"));
        TABLES.put("glacier", new Table("iceshard:40 rocks_snow:22 frozenbones:18 cairn_cobble:10 grove_snowspruce:3"));
        TABLES.put("snowcrown", new Table("rocks_snow:22 grove_snowspruce:6 iceshard:16 cairn_cobble:10 frozenbones:8 frostlamp:14 stump_spruce:8"));
        // 균열 곶 (공허)
        TABLES.put("cape", new Table("boulder:20 crystal:16 vpillar:14 copse:12 vspire:12 vcrack:12 vwall:14"));
        // 불 나라 · 무스펠
        TABLES.put("shieldwall", new Table("rocks_red:20 charred:18 deadbush_red:12 bones_red:10 obsidian:12 ruin_red:12 hoodoo:16"));
        TABLES.put("fissures", new Table("crystal:20 boulder:20 vcrack:20 obsidian:20 charred:20"));
        TABLES.put("muspel", new Table("lavavent:20 charred:20 rocks_basalt:20 obsidian:16 bones_soul:10 ruin_black:14"));
        // 번개 나라
        TABLES.put("inae", new Table("lantern:14 hokora:10 rocks_moss:12 bush_cherry:14 petals:14 grove_cherry:7 log_cherry:6 bamboo:14"));
        TABLES.put("inae_peak", new Table("rocks_moss:40 cairn_cobble:20 lantern:20 shrine:20"));
        // 바위 나라
        TABLES.put("sage", new Table("rocks_sand:22 grove_birch:5 deadbush_sand:8 cairn_sand:12 bush_oak:12 ruin_sand:10 pillar_sand:12 obelisk:10"));
        TABLES.put("weightless", new Table("crystal:40 rocks_sand:30 pillar_quartz:30"));
    }

    /** 섬 지형 · 바이옴 · 해안 거리 → 표 이름 (null = 비움) */
    static String table(String terrain, String biome, double coast, boolean forest) {
        if (forest) {
            return switch (biome) {
                case "mmorpg:fjord_coast" -> "forest_spruce";
                case "mmorpg:frost_taiga" -> "forest_snow";
                case "mmorpg:mire" -> "forest_mire";
                case "mmorpg:inae_grove" -> "forest_cherry";
                default -> "forest_oak";
            };
        }
        return switch (terrain) {
            case "village" -> "village";
            case "farm" -> "farm";
            case "desert" -> biome.contains("mesa") ? "mesa" : biome.contains("oasis") ? "oasis" : "dunes";
            case "sea", "islet" -> coast < 26 ? "shore" : "sea";
            case "north" -> biome.contains("glacier") ? "glacier" : "peaks";
            case "snowcrown" -> "snowcrown";
            case "cape" -> "cape";
            case "shieldwall" -> biome.contains("fissure") ? "fissures" : "shieldwall";
            case "muspel" -> "muspel";
            case "thunder" -> biome.contains("peak") ? "inae_peak" : "inae";
            case "sage" -> biome.contains("weightless") ? "weightless" : "sage";
            default -> null;
        };
    }

    static void scatter(Ctx k, List<double[]> keep, FieldPlan.Island is, Style st) {
        int R = reach(is);
        int cell = st.cell();
        for (int gx = (int) Math.floor((is.x() - R) / cell); gx <= (int) Math.floor((is.x() + R) / cell); gx++) {
            for (int gz = (int) Math.floor((is.z() - R) / cell); gz <= (int) Math.floor((is.z() + R) / cell); gz++) {
                double roll = h(gx, gz, 451);
                if (roll > st.roll()) continue;
                int x = gx * cell + 3 + (int) (h(gx, gz, 452) * (cell - 6));
                int z = gz * cell + 3 + (int) (h(gx, gz, 453) * (cell - 6));
                if (Math.hypot(x - is.x(), z - is.z()) > R || near(keep, x, z, 0)) continue;
                FieldTerrain.Column c = k.c;
                if (!free(k.t, c, is, x, z, 8, 7)) continue;
                boolean forest = forested(c.biome);
                double lim = forest ? st.roll() * 0.4 : st.roll();
                if (roll > lim) continue;
                String tb = table(is.terrain(), c.biome, c.coast, forest);
                if (tb == null) continue;
                String item = TABLES.get(tb).pick(roll / lim);
                int g = foot(k, x, z, 2, 3);
                if (g < 0) continue;
                // 긴 것 (돌담 · 작은 숲 · 폐허) 은 더 넓게 평평해야
                if ((item.startsWith("wall") || item.startsWith("ruin") || item.startsWith("vwall")) && foot(k, x, z, 6, 2) < 0) continue;
                String face = FACES[(int) (h(gx, gz, 454) * 4)];
                int seed = gx * 7919 + gz * 31 + is.index() * 104729;
                place(k, is, item, x, g, z, face, seed);
            }
        }
    }

    static void place(Ctx k, FieldPlan.Island is, String item, int x, int g, int z, String face, int seed) {
        if (item.startsWith("grove_")) {
            grove(k, is, x, z, item.substring(6), seed);
            return;
        }
        Blueprint b = k.add(x, g, z, face);
        switch (item) {
            case "rocks_moss" -> rocks(b, seed, "minecraft:stone|minecraft:mossy_cobblestone|minecraft:andesite|minecraft:cobblestone", "minecraft:moss_block");
            case "rocks_snow" -> rocks(b, seed, "minecraft:stone|minecraft:andesite|minecraft:cobblestone|minecraft:stone", "minecraft:snow_block");
            case "rocks_sand" -> rocks(b, seed, "minecraft:sandstone|minecraft:smooth_sandstone|minecraft:sandstone|minecraft:cut_sandstone", null);
            case "rocks_red" -> rocks(b, seed, "minecraft:red_sandstone|minecraft:terracotta|minecraft:orange_terracotta|minecraft:red_sandstone", null);
            case "rocks_basalt" -> rocks(b, seed, "minecraft:basalt[axis=y]|minecraft:blackstone|minecraft:polished_basalt[axis=y]", h(seed, 9, 470) < 0.4 ? "minecraft:magma_block" : null);
            case "log_oak" -> fallenLog(b, seed, "oak");
            case "log_spruce" -> fallenLog(b, seed, "spruce");
            case "log_mangrove" -> fallenLog(b, seed, "mangrove");
            case "log_cherry" -> fallenLog(b, seed, "cherry");
            case "stump_oak" -> stump(b, seed, "oak");
            case "stump_spruce" -> stump(b, seed, "spruce");
            case "stump_mangrove" -> stump(b, seed, "mangrove");
            case "bush_azalea" -> bushes(b, seed, "minecraft:azalea_leaves[persistent=true]|minecraft:flowering_azalea_leaves[persistent=true]|minecraft:oak_leaves[persistent=true]");
            case "bush_oak" -> bushes(b, seed, "minecraft:oak_leaves[persistent=true]|minecraft:azalea_leaves[persistent=true]|minecraft:oak_leaves[persistent=true]");
            case "bush_spruce" -> bushes(b, seed, "minecraft:spruce_leaves[persistent=true]|minecraft:azalea_leaves[persistent=true]");
            case "bush_mangrove" -> bushes(b, seed, "minecraft:mangrove_leaves[persistent=true]|minecraft:azalea_leaves[persistent=true]");
            case "bush_jungle" -> bushes(b, seed, "minecraft:jungle_leaves[persistent=true]|minecraft:azalea_leaves[persistent=true]|minecraft:jungle_leaves[persistent=true]");
            case "bush_cherry" -> bushes(b, seed, "minecraft:cherry_leaves[persistent=true]|minecraft:azalea_leaves[persistent=true]|minecraft:flowering_azalea_leaves[persistent=true]");
            case "wall_cobble" -> dryWall(b, seed, "minecraft:mossy_cobblestone|minecraft:cobblestone|minecraft:stone|minecraft:mossy_cobblestone");
            case "shrine" -> shrine(b, seed, "minecraft:stone_bricks|minecraft:mossy_stone_bricks", "minecraft:lantern[hanging=false]");
            case "shrine_soul" -> shrine(b, seed, "minecraft:stone_bricks|minecraft:cobblestone", "minecraft:soul_lantern[hanging=false]");
            case "cairn_cobble" -> cairn(b, seed, "minecraft:cobblestone|minecraft:mossy_cobblestone|minecraft:stone", "minecraft:cobblestone_wall");
            case "cairn_sand" -> cairn(b, seed, "minecraft:sandstone|minecraft:cut_sandstone", "minecraft:sandstone_wall");
            case "hay" -> FieldDomains.hayStack(b, 0, 0);
            case "scarecrow" -> FieldDomains.smallScarecrow(b, 0, 0, "south", (int) (h(seed, 2, 462) * 4));
            case "pumpkins" -> pumpkins(b, seed);
            case "cart" -> cart(b, seed);
            case "cactus" -> cactus(b, seed, "minecraft:sand");
            case "cactus_red" -> cactus(b, seed, "minecraft:red_sand");
            case "bones_sand" -> bones(b, seed, "minecraft:sand");
            case "bones_red" -> bones(b, seed, "minecraft:red_sand");
            case "bones_sea" -> bones(b, seed, "minecraft:gravel|minecraft:sand");
            case "bones_soul" -> bones(b, seed, "minecraft:soul_soil");
            case "skull_sand" -> {
                b.set(0, 0, 0, "minecraft:sand");
                b.set(0, 1, 0, "minecraft:skeleton_skull[rotation=" + (int) (h(seed, 3, 463) * 16) + "]");
                b.set(1, 1, 1, "minecraft:dead_bush");
            }
            case "ruin_sand" -> ruinWall(b, seed, ruinPal("desert"));
            case "ruin_red" -> ruinWall(b, seed, ruinPal("shieldwall"));
            case "ruin_black" -> ruinWall(b, seed, ruinPal("muspel"));
            case "deadbush_sand" -> deadBush(b, seed, "minecraft:sand");
            case "deadbush_red" -> deadBush(b, seed, "minecraft:red_sand|minecraft:coarse_dirt");
            case "deadbush_mud" -> deadBush(b, seed, "minecraft:mud|minecraft:coarse_dirt");
            case "obelisk" -> FieldDomains.obelisk(b, 0, 0, 4 + (int) (h(seed, 3, 463) * 3), "minecraft:cut_sandstone", "minecraft:sandstone|minecraft:smooth_sandstone",
                    "minecraft:chiseled_sandstone");
            case "pillar_sand" -> pillar(b, seed, "minecraft:cut_sandstone|minecraft:smooth_sandstone", "minecraft:chiseled_sandstone", "minecraft:sandstone_slab[type=bottom]");
            case "pillar_red" -> pillar(b, seed, "minecraft:cut_red_sandstone|minecraft:smooth_red_sandstone", "minecraft:chiseled_red_sandstone", "minecraft:red_sandstone_slab[type=bottom]");
            case "pillar_quartz" -> pillar(b, seed, "minecraft:quartz_pillar[axis=y]", "minecraft:chiseled_quartz_block", "minecraft:quartz_slab[type=bottom]");
            case "hoodoo" -> hoodoo(b, seed, 3, 4);
            case "driftwood" -> driftwood(b, seed);
            case "iceshard" -> FieldDecor.iceShard(b, seed);
            case "frozenbones" -> frozenBones(b, seed);
            case "frostlamp" -> frostLamp(b);
            case "charred" -> charredTree(b, seed);
            case "lavavent" -> lavaVent(b, seed);
            case "obsidian" -> obsidianShard(b, seed);
            case "lantern" -> FieldNations.stoneLantern(b);
            case "hokora" -> hokora(b, seed);
            case "petals" -> petals(b, seed);
            case "bamboo" -> bamboo(b, seed);
            case "boulder" -> FieldDecor.boulder(b, seed);
            case "crystal" -> FieldDecor.crystal(b, seed);
            case "vpillar" -> FieldDecor.brokenPillar(b, seed);
            case "copse" -> FieldDecor.copse(b, seed);
            case "vspire" -> FieldDecor.crystalSpire(b, seed);
            case "vcrack" -> FieldDecor.voidCrack(b, seed);
            case "vwall" -> FieldDecor.ruinedWall(b, seed);
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ 나무 · 작은 숲

    /** 작은 숲: 나무 둘 ~ 넷 (반지름 6 안 · 서로 3칸 · 나무마다 제 땅 높이 — 가파르거나 길 곁이면 그 나무는 뺌) · 밑 덤불 */
    static void grove(Ctx k, FieldPlan.Island is, int x, int z, String type, int seed) {
        int n = 2 + (int) (h(seed, 1, 481) * 3);
        List<int[]> at = new ArrayList<>();
        FieldTerrain.Column c = new FieldTerrain.Column();
        for (int i = 0; i < n * 3 && at.size() < n; i++) {
            int ox = i == 0 ? 0 : (int) Math.round((h(seed, i, 482) - 0.5) * 12);
            int oz = i == 0 ? 0 : (int) Math.round((h(seed, i, 483) - 0.5) * 12);
            boolean ok = true;
            for (int[] p : at) ok &= Math.hypot(ox - p[0], oz - p[1]) >= 3;
            if (!ok || !free(k.t, c, is, x + ox, z + oz, 6, 3)) continue;
            int g = foot(k, x + ox, z + oz, 1, 2);
            if (g < 0) continue;
            at.add(new int[] {ox, oz});
            Blueprint b = k.add(x + ox, g, z + oz, "south");
            tree(b, 0, 0, 0, type, seed + i * 7);
            if (i > 0 && h(seed, i, 484) < 0.5 && !type.equals("palm") && !type.equals("dead")) {
                String leaf = switch (type) {
                    case "spruce", "snowspruce" -> "minecraft:spruce_leaves[persistent=true]";
                    case "cherry" -> "minecraft:cherry_leaves[persistent=true]";
                    case "birch" -> "minecraft:birch_leaves[persistent=true]";
                    default -> "minecraft:oak_leaves[persistent=true]|minecraft:azalea_leaves[persistent=true]";
                };
                b.set(2, 1, 1, leaf);
                b.set(1, 1, 2, leaf);
            }
        }
    }

    /** 나무 하나 (밑동 (x, y0 위, z)) — oak · birch · spruce · snowspruce · cherry · palm · dead */
    static void tree(Blueprint b, int x, int y0, int z, String type, int seed) {
        switch (type) {
            case "birch" -> roundTree(b, x, y0, z, 6 + (int) (h(seed, 1, 485) * 3), seed, "minecraft:birch_log[axis=y]", "minecraft:birch_leaves[persistent=true]", 1.9, false);
            case "spruce" -> spruce(b, x, y0, z, 8 + (int) (h(seed, 1, 485) * 5), seed, false);
            case "snowspruce" -> spruce(b, x, y0, z, 7 + (int) (h(seed, 1, 485) * 5), seed, true);
            case "cherry" -> cherry(b, x, y0, z, 4 + (int) (h(seed, 1, 485) * 2), seed);
            case "palm" -> palm(b, x, y0, z, 6 + (int) (h(seed, 1, 485) * 4), seed);
            case "dead" -> dead(b, x, y0, z, 4 + (int) (h(seed, 1, 485) * 4), seed);
            default -> roundTree(b, x, y0, z, 4 + (int) (h(seed, 1, 485) * 3), seed, "minecraft:oak_log[axis=y]",
                    "minecraft:oak_leaves[persistent=true]|minecraft:oak_leaves[persistent=true]|minecraft:azalea_leaves[persistent=true]", 2.6, true);
        }
    }

    /** 둥근 나무 (줄기 · 꼭대기 둘레 잎 덩이 — 아래 넓고 위 좁게) · 가끔 벌집 */
    static void roundTree(Blueprint b, int x, int y0, int z, int hgt, int seed, String log, String leaf, double rad, boolean nest) {
        b.fill(x, y0 - 1, z, x, y0 + hgt, z, log);
        int top = y0 + hgt;
        for (int dy = -2; dy <= 1; dy++) {
            double r = dy == 1 ? rad * 0.5 : dy == 0 ? rad * 0.85 : rad;
            int ir = (int) Math.ceil(r);
            for (int dx = -ir; dx <= ir; dx++) {
                for (int dz = -ir; dz <= ir; dz++) {
                    double d = Math.hypot(dx, dz);
                    if (d > r + 0.2 || (d > r - 0.6 && h(seed + dx * 5 + dy, dz, 486) < 0.4)) continue;
                    if (dx == 0 && dz == 0 && dy <= 0) continue;
                    b.set(x + dx, top + dy, z + dz, leaf);
                }
            }
        }
        if (nest && h(seed, 2, 487) < 0.22) b.set(x + 1, top - 3, z, "minecraft:bee_nest[facing=east,honey_level=0]");
    }

    /** 가문비 (원뿔 — 층마다 번갈아 좁게 · 눈이면 층 윗면마다 눈 한 겹) */
    static void spruce(Blueprint b, int x, int y0, int z, int hgt, int seed, boolean snow) {
        b.fill(x, y0 - 1, z, x, y0 + hgt - 1, z, "minecraft:spruce_log[axis=y]");
        String leaf = "minecraft:spruce_leaves[persistent=true]";
        int from = y0 + 2 + (int) (h(seed, 3, 488) * 2);
        int top = y0 + hgt + 1;
        double[] rr = new double[top - from + 2];
        for (int y = from; y <= top; y++) {
            double f = (double) (top - y) / (top - from);
            double r = 0.4 + f * 2.9;
            if ((top - y) % 2 == 1) r *= 0.72;
            rr[y - from] = r;
        }
        for (int y = from; y <= top; y++) {
            double r = rr[y - from];
            double above = y + 1 <= top ? rr[y + 1 - from] : -1;
            int ir = (int) Math.ceil(r);
            for (int dx = -ir; dx <= ir; dx++) {
                for (int dz = -ir; dz <= ir; dz++) {
                    if (Math.hypot(dx, dz) > r + 0.15 || dx == 0 && dz == 0 && y < top) continue;
                    b.set(x + dx, y, z + dz, leaf);
                }
            }
            if (!snow) continue;
            // 층 윗면 눈 (위층 잎이 덮지 않는 칸 — 잎 다음에 모아서: 상자가 이어 붙음)
            for (int dx = -ir; dx <= ir; dx++) {
                for (int dz = -ir; dz <= ir; dz++) {
                    double d = Math.hypot(dx, dz);
                    if (d > r + 0.15 || d <= above - 0.15 || dx == 0 && dz == 0 && y < top) continue;
                    b.set(x + dx, y + 1, z + dz, "minecraft:snow[layers=1]");
                }
            }
        }
        b.set(x, top, z, leaf);
        if (snow) b.set(x, top + 1, z, "minecraft:snow[layers=2]");
    }

    /** 벚나무 (휘는 줄기 · 넓고 납작한 분홍 잎 · 밑 꽃잎) */
    static void cherry(Blueprint b, int x, int y0, int z, int hgt, int seed) {
        int lean = h(seed, 4, 489) < 0.5 ? 1 : -1;
        int tx = x;
        b.set(x, y0 - 1, z, "minecraft:cherry_log[axis=y]");
        for (int y = 1; y <= hgt; y++) {
            if (y == hgt - 1) tx += lean;
            b.set(tx, y0 + y, z, "minecraft:cherry_log[axis=y]");
        }
        int top = y0 + hgt;
        String leaf = "minecraft:cherry_leaves[persistent=true]";
        for (int dy = -1; dy <= 1; dy++) {
            double r = dy == 1 ? 2.2 : dy == 0 ? 3.4 : 2.8;
            int ir = (int) Math.ceil(r);
            for (int dx = -ir; dx <= ir; dx++) {
                for (int dz = -ir; dz <= ir; dz++) {
                    double d = Math.hypot(dx, dz);
                    if (d > r || (d > r - 0.8 && h(seed + dx, dz + dy * 9, 490) < 0.45)) continue;
                    if (dx == 0 && dz == 0 && dy <= 0) continue;
                    b.set(tx + dx, top + dy + 1, z + dz, leaf);
                }
            }
        }
        // 늘어진 잎
        for (int q = 0; q < 4; q++) {
            int dx = (int) Math.round((h(seed, q, 491) - 0.5) * 6);
            int dz = (int) Math.round((h(seed, q, 492) - 0.5) * 6);
            b.set(tx + dx, top, z + dz, leaf);
        }
        String[] f = {"north", "east", "south", "west"};
        for (int q = 0; q < 3; q++) {
            int dx = (int) Math.round((h(seed, q, 493) - 0.5) * 6);
            int dz = (int) Math.round((h(seed, q, 494) - 0.5) * 6);
            if (dx == 0 && dz == 0) continue;
            b.set(x + dx, y0 + 1, z + dz, "minecraft:pink_petals[facing=" + f[q % 4] + ",flower_amount=" + (2 + q % 3) + "]");
        }
    }

    /** 야자 (정글 통나무가 한쪽으로 휨 · 별 모양 잎 · 코코아 대신 잎 끝 늘어짐) */
    static void palm(Blueprint b, int x, int y0, int z, int hgt, int seed) {
        int[] d = DIRS[(int) (h(seed, 5, 495) * 4)];
        int px = x;
        int pz = z;
        b.set(x, y0 - 1, z, "minecraft:jungle_log[axis=y]");
        for (int y = 1; y <= hgt; y++) {
            if (y > hgt / 2 && y % 2 == 0) {
                px += d[0];
                pz += d[1];
            }
            b.set(px, y0 + y, pz, "minecraft:jungle_log[axis=y]");
        }
        int top = y0 + hgt + 1;
        String leaf = "minecraft:jungle_leaves[persistent=true]";
        b.set(px, top, pz, leaf);
        for (int[] q : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}}) {
            boolean diag = q[0] != 0 && q[1] != 0;
            b.set(px + q[0], top, pz + q[1], leaf);
            if (!diag) {
                b.set(px + q[0] * 2, top, pz + q[1] * 2, leaf);
                b.set(px + q[0] * 3, top - 1, pz + q[1] * 3, leaf);
                b.set(px + q[0] * 3, top - 2, pz + q[1] * 3, leaf);
            } else b.set(px + q[0] * 2, top - 1, pz + q[1] * 2, leaf);
        }
    }

    /** 마른 나무 (가지 셋 · 잎 없음) */
    static void dead(Blueprint b, int x, int y0, int z, int hgt, int seed) {
        String log = h(seed, 6, 496) < 0.5 ? "minecraft:dark_oak_log" : "minecraft:spruce_log";
        b.fill(x, y0 - 1, z, x, y0 + hgt, z, log + "[axis=y]");
        for (int q = 0; q < 3; q++) {
            int[] d = DIRS[(int) (h(seed, q, 497) * 4)];
            int y = y0 + hgt - 1 - q * 2;
            if (y <= y0 + 1) break;
            b.set(x + d[0], y, z + d[1], log + "[axis=" + (d[0] != 0 ? "x" : "z") + "]");
            b.set(x + d[0] * 2, y + 1, z + d[1] * 2, log + "[axis=y]");
        }
    }

    // ------------------------------------------------------------------ 작은 꾸밈

    /** 바위 무더기 (둘셋 · 이끼/눈 모자) */
    static void rocks(Blueprint b, int seed, String mat, String cap) {
        int n = 1 + (int) (h(seed, 1, 471) * 3);
        for (int k = 0; k < n; k++) {
            int ox = k == 0 ? 0 : (int) Math.round((h(seed, k, 472) - 0.5) * 5);
            int oz = k == 0 ? 0 : (int) Math.round((h(seed, k, 473) - 0.5) * 5);
            int r = k == 0 ? 1 + (int) (h(seed, k, 474) * 2) : 1;
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    double d = Math.hypot(x, z);
                    if (d > r + 0.3) continue;
                    int hh = (int) Math.round((r + 0.6 - d) * 1.2 + h(seed + x, z + k, 475));
                    if (hh <= 0) continue;
                    b.fill(ox + x, -1, oz + z, ox + x, hh, oz + z, mat);
                    if (cap != null && h(seed - x, z + k, 476) < 0.55) b.set(ox + x, hh, oz + z, cap);
                }
            }
        }
    }

    /** 쓰러진 통나무 (길이 4 ~ 7 · 위 이끼 깔개 · 끝 둥치) */
    static void fallenLog(Blueprint b, int seed, String wood) {
        int len = 4 + (int) (h(seed, 1, 477) * 4);
        for (int q = 0; q < len; q++) {
            b.set(q, 1, 0, "minecraft:" + wood + "_log[axis=x]");
            if (h(seed, q, 479) < 0.4 && !wood.equals("cherry")) b.set(q, 2, 0, "minecraft:moss_carpet");
        }
        b.set(-1, 1, 0, "minecraft:" + wood + "_wood");
        b.set(-1, 2, 0, "minecraft:" + wood + "_log[axis=y]");
        if (h(seed, 2, 478) < 0.5) b.set(len / 2, 1, 1, "minecraft:" + wood + "_log[axis=z]");
    }

    /** 그루터기 (짧은 통나무 · 뿌리 · 이끼) */
    static void stump(Blueprint b, int seed, String wood) {
        b.fill(0, 0, 0, 0, 1 + (int) (h(seed, 1, 480) * 2), 0, "minecraft:" + wood + "_log[axis=y]");
        b.set(1, 1, 0, "minecraft:" + wood + "_wood");
        b.set(0, 1, -1, "minecraft:" + wood + "_wood");
        b.set(-1, 1, 0, "minecraft:moss_carpet");
        b.set(0, 1, 1, "minecraft:moss_carpet");
    }

    /** 덤불 (잎 덩이 둘셋) */
    static void bushes(Blueprint b, int seed, String leaves) {
        int n = 2 + (int) (h(seed, 1, 481) * 2);
        for (int k = 0; k < n; k++) {
            int ox = (int) Math.round((h(seed, k, 482) - 0.5) * 5);
            int oz = (int) Math.round((h(seed, k, 483) - 0.5) * 5);
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    for (int y = 1; y <= 2; y++) {
                        if (Math.abs(x) + Math.abs(z) + (y - 1) * 1.5 > 2.2 || h(seed + x, z + k * 3 + y, 484) < 0.2) continue;
                        b.set(ox + x, y, oz + z, leaves);
                    }
                }
            }
        }
    }

    /** 돌담 (밭 둘레 — 길이 6 ~ 12 · 군데군데 끊김 · 높이 1 ~ 2) */
    static void dryWall(Blueprint b, int seed, String mat) {
        int len = 6 + (int) (h(seed, 1, 485) * 7);
        for (int q = 0; q < len; q++) {
            if (h(seed, q, 486) < 0.15) continue;
            b.fill(q, -1, 0, q, 1, 0, mat);
            if (h(seed, q, 487) < 0.4) b.set(q, 2, 0, mat);
        }
    }

    /** 길가 작은 사당 (돌 받침 · 지붕 · 등 · 꽃) */
    static void shrine(Blueprint b, int seed, String mat, String light) {
        b.fill(-1, 0, 0, 1, 1, 0, mat);
        b.set(0, 2, 0, mat);
        b.set(0, 3, 0, light);
        b.set(-1, 2, 0, "minecraft:stone_brick_slab[type=bottom]");
        b.set(1, 2, 0, "minecraft:stone_brick_slab[type=bottom]");
        b.set(0, 4, 0, "minecraft:stone_brick_slab[type=bottom]");
        b.set(-1, 1, 1, h(seed, 1, 488) < 0.5 ? "minecraft:poppy" : "minecraft:cornflower");
        b.set(1, 1, 1, "minecraft:dandelion");
    }

    /** 돌무더기 (쌓은 돌 · 꼭대기 담 하나) */
    static void cairn(Blueprint b, int seed, String mat, String wall) {
        b.fill(-1, 0, -1, 1, 1, 1, mat);
        b.set(0, 2, 0, mat);
        if (h(seed, 1, 489) < 0.5) b.set(1, 2, 0, mat);
        b.set(0, 3, 0, wall);
    }

    /** 호박 밭 (호박 · 넝쿨 대신 잎 · 조각 호박 하나) */
    static void pumpkins(Blueprint b, int seed) {
        for (int q = 0; q < 5; q++) {
            int x = (int) Math.round((h(seed, q, 488) - 0.5) * 6);
            int z = (int) Math.round((h(seed, q, 489) - 0.5) * 6);
            b.set(x, 1, z, q == 0 ? "minecraft:carved_pumpkin[facing=south]" : "minecraft:pumpkin");
            b.set(x + 1, 1, z, "minecraft:oak_leaves[persistent=true]");
        }
    }

    /** 수레 (반 블록 짐칸 · 다락문 바퀴 · 끌채 · 통 · 건초 · 호박) */
    static void cart(Blueprint b, int seed) {
        b.fill(0, 1, 0, 2, 1, 1, "minecraft:spruce_slab[type=top]");
        for (int x : new int[] {0, 2}) {
            b.set(x, 1, -1, "minecraft:spruce_trapdoor[facing=north,half=bottom,open=true,powered=false,waterlogged=false]");
            b.set(x, 1, 2, "minecraft:spruce_trapdoor[facing=south,half=bottom,open=true,powered=false,waterlogged=false]");
        }
        b.set(-1, 1, 0, "minecraft:spruce_fence");
        b.set(-2, 1, 0, "minecraft:spruce_fence");
        b.set(1, 2, 0, "minecraft:barrel[facing=up,open=false]");
        b.set(2, 2, 1, "minecraft:hay_block[axis=x]");
        if (h(seed, 1, 490) < 0.5) b.set(0, 2, 1, "minecraft:pumpkin");
    }

    /** 선인장 무리 (모래 위 — 서로 두 칸) */
    static void cactus(Blueprint b, int seed, String sand) {
        int n = 1 + (int) (h(seed, 1, 490) * 3);
        for (int q = 0; q < n; q++) {
            int x = q * 2 - 1;
            int z = (int) Math.round((h(seed, q, 491) - 0.5) * 4);
            b.set(x, 0, z, sand);
            b.fill(x, 1, z, x, 1 + (int) (h(seed, q, 492) * 3), z, "minecraft:cactus");
        }
        b.set(0, 0, 3, sand);
        b.set(0, 1, 3, "minecraft:dead_bush");
    }

    /** 뼈 (모래 위 갈비 · 해골) */
    static void bones(Blueprint b, int seed, String ground) {
        b.fill(-2, 0, -1, 2, 0, 1, ground);
        for (int q = -2; q <= 2; q += 2) {
            b.set(q, 1, -1, "minecraft:bone_block[axis=y]");
            b.set(q, 2, 0, "minecraft:bone_block[axis=z]");
            b.set(q, 1, 1, "minecraft:bone_block[axis=y]");
        }
        b.fill(-3, 1, 0, 3, 1, 0, "minecraft:bone_block[axis=x]");
        b.set(4, 1, 0, "minecraft:skeleton_skull[rotation=" + (int) (h(seed, 1, 493) * 16) + "]");
    }

    /** 무너진 벽 (섬 재료 — 길이 5 ~ 9 · 높이가 고르지 않음 · 아치 창 · 둘레 돌) */
    static void ruinWall(Blueprint b, int seed, Ruin p) {
        int len = 5 + (int) (h(seed, 1, 175) * 5);
        for (int x = 0; x < len; x++) {
            int hh = 1 + (int) (h(seed, x, 176) * 4);
            if (x == 0 || x == len - 1) hh = Math.max(hh, 4);
            b.fill(x, -1, 0, x, hh, 0, p.wall());
            if (h(seed, x, 177) < 0.3) b.set(x, 1, 1 + (int) (h(seed, x, 178) * 2), p.slab() + "[type=bottom]");
        }
        int w = len / 2;
        b.set(w, 2, 0, "minecraft:air");
        b.set(w, 3, 0, p.stairs() + "[facing=east,half=top]");
        b.set(0, 5, 0, p.accent());
    }

    /** 마른 덤불 (땅 얼룩 · 마른 덤불 둘) */
    static void deadBush(Blueprint b, int seed, String ground) {
        b.set(0, 0, 0, ground);
        b.set(0, 1, 0, "minecraft:dead_bush");
        b.set(1, 0, 0, ground);
        if (h(seed, 1, 125) < 0.6) {
            b.set(-1, 0, 1, ground);
            b.set(-1, 1, 1, "minecraft:dead_bush");
        }
    }

    /** 부러진 기둥 (받침 · 기둥 · 깨진 머리 · 옆에 쓰러진 토막) */
    static void pillar(Blueprint b, int seed, String shaft, String capital, String slab) {
        int hh = 2 + (int) (h(seed, 1, 124) * 4);
        b.fill(-1, 0, -1, 1, 0, 1, shaft);
        b.fill(0, 1, 0, 0, hh, 0, shaft);
        if (hh >= 4) b.set(0, hh + 1, 0, capital);
        else b.set(0, hh + 1, 0, slab);
        b.set(2, 1, 0, shaft);
        b.set(3, 1, 0, shaft);
        b.set(2, 1, 1, slab);
    }

    /** 떠밀려 온 나무 (벗긴 통나무 둘 · 바닷가) */
    static void driftwood(Blueprint b, int seed) {
        int len = 3 + (int) (h(seed, 1, 494) * 3);
        b.fill(0, 1, 0, len, 1, 0, "minecraft:stripped_oak_log[axis=x]");
        b.fill(1, 1, 1, 1, 1, 3, "minecraft:stripped_birch_log[axis=z]");
        b.set(len + 1, 1, 0, "minecraft:stripped_oak_wood");
        if (h(seed, 2, 494) < 0.5) b.set(2, 1, -1, "minecraft:sea_pickle[pickles=2,waterlogged=false]");
    }

    /** 언 뼈 (얼음에 갇힌 갈비 · 눈) */
    static void frozenBones(Blueprint b, int seed) {
        for (int q = 0; q < 4; q++) {
            b.set(q, 1, 0, "minecraft:bone_block[axis=y]");
            b.set(q, 2, 0, "minecraft:bone_block[axis=z]");
            b.set(q, 1, 1, "minecraft:packed_ice");
        }
        b.set(-1, 1, 0, "minecraft:skeleton_skull[rotation=" + (int) (h(seed, 1, 495) * 16) + "]");
        b.set(-1, 1, 1, "minecraft:snow[layers=3]");
        b.set(4, 1, 0, "minecraft:snow[layers=2]");
    }

    /** 얼음 등 (눈꽃성 길가 — 돌 받침 · 섬록암 담 · 영혼 등) */
    static void frostLamp(Blueprint b) {
        b.set(0, 0, 0, "minecraft:polished_diorite");
        b.fill(0, 1, 0, 0, 2, 0, "minecraft:diorite_wall");
        b.set(0, 3, 0, "minecraft:packed_ice");
        b.set(0, 4, 0, "minecraft:soul_lantern[hanging=false]");
    }

    /** 그을린 나무 (벗긴 짙은 참나무 · 숯 가지 · 밑동 꺼진 모닥불) */
    static void charredTree(Blueprint b, int seed) {
        int hh = 4 + (int) (h(seed, 1, 494) * 4);
        b.fill(0, -1, 0, 0, hh, 0, "minecraft:stripped_dark_oak_log[axis=y]|minecraft:dark_oak_log[axis=y]");
        b.set(1, hh - 1, 0, "minecraft:dark_oak_log[axis=x]");
        b.set(2, hh, 0, "minecraft:dark_oak_fence");
        b.set(-1, hh - 2, 0, "minecraft:dark_oak_log[axis=x]");
        b.set(0, hh - 1, 1, "minecraft:dark_oak_log[axis=z]");
        b.set(0, 0, 1, "minecraft:coal_block");
        b.set(1, 1, 1, "minecraft:campfire[lit=false,signal_fire=false,facing=north]");
    }

    /** 용암 구멍 (마그마 테 · 가운데 용암) */
    static void lavaVent(Blueprint b, int seed) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                double q = Math.hypot(x, z);
                if (q > 2.4) continue;
                b.set(x, 0, z, q < 1.2 ? "minecraft:lava" : "minecraft:magma_block|minecraft:blackstone");
                if (q < 1.2) b.set(x, -1, z, "minecraft:magma_block");
            }
        }
        if (h(seed, 1, 495) < 0.5) b.set(2, 1, 1, "minecraft:blackstone");
    }

    /** 흑요석 조각 (비스듬히 솟은 판) */
    static void obsidianShard(Blueprint b, int seed) {
        int hh = 2 + (int) (h(seed, 1, 495) * 4);
        for (int y = 0; y <= hh; y++) b.set(y / 2, y, 0, "minecraft:obsidian|minecraft:crying_obsidian|minecraft:obsidian");
        b.set(1, 1, 1, "minecraft:obsidian");
    }

    /** 작은 사당 (호코라 — 돌 받침 · 짙은 나무 함 · 붉은 맹그로브 지붕 · 등 · 꽃) */
    static void hokora(Blueprint b, int seed) {
        b.fill(-1, 0, -1, 1, 1, 1, "minecraft:stone_bricks|minecraft:mossy_stone_bricks");
        b.fill(-1, 2, -1, 1, 3, 0, "minecraft:dark_oak_planks");
        b.set(0, 2, 1, "minecraft:lantern[hanging=false]");
        b.fill(-2, 4, -2, 2, 4, 1, "minecraft:mangrove_slab[type=bottom]");
        b.set(0, 4, -1, "minecraft:mangrove_planks");
        b.set(2, 1, 2, "minecraft:poppy");
    }

    /** 벚꽃잎 깔개 (여러 칸 · 네 방향) */
    static void petals(Blueprint b, int seed) {
        String[] f = {"north", "east", "south", "west"};
        for (int q = 0; q < 7; q++) {
            int x = (int) Math.round((h(seed, q, 496) - 0.5) * 6);
            int z = (int) Math.round((h(seed, q, 497) - 0.5) * 6);
            b.set(x, 1, z, "minecraft:pink_petals[facing=" + f[q % 4] + ",flower_amount=" + (1 + q % 4) + "]");
        }
    }

    /** 대숲 (대나무 셋 ~ 다섯 · 높이 6 ~ 11 — 꼭대기 큰 잎) */
    static void bamboo(Blueprint b, int seed) {
        int n = 3 + (int) (h(seed, 1, 498) * 3);
        for (int q = 0; q < n; q++) {
            int x = (int) Math.round((h(seed, q, 499) - 0.5) * 5);
            int z = (int) Math.round((h(seed, q, 500) - 0.5) * 5);
            int hh = 6 + (int) (h(seed, q, 501) * 6);
            b.fill(x, 1, z, x, hh - 2, z, "minecraft:bamboo[age=1,leaves=none,stage=0]");
            b.set(x, hh - 1, z, "minecraft:bamboo[age=1,leaves=small,stage=0]");
            b.fill(x, hh, z, x, hh + 1, z, "minecraft:bamboo[age=1,leaves=large,stage=1]");
        }
    }

    // ================================================================== 숲 (무늬 · 칸마다 계산 — 상자를 들고 있지 않음)

    /** 숲 무늬 문턱 · 채움 (섬마다) — 무늬가 문턱을 넘는 곳에 7칸 격자로 나무 */
    static double[] woods(String terrain) {
        return switch (terrain) {
            case "village" -> new double[] {0.58, 0.8};
            case "farm" -> new double[] {0.62, 0.75};
            case "desert" -> new double[] {0.64, 0.5};
            case "sea", "islet" -> new double[] {0.6, 0.7};
            case "north" -> new double[] {0.56, 0.75};
            case "snowcrown" -> new double[] {0.56, 0.7};
            case "shieldwall" -> new double[] {0.58, 0.55};
            case "muspel" -> new double[] {0.6, 0.5};
            case "thunder" -> new double[] {0.6, 0.75};
            case "sage" -> new double[] {0.55, 0.75};
            default -> null;
        };
    }

    /** 숲 나무 종류 (섬 · 바이옴 · 굴림 r) — null = 이 바이옴엔 숲 없음 (바닐라 숲 · 빈터 · 사막 모래 · 빙하 · 공허 …) */
    static String woodsTree(String terrain, String biome, double r) {
        if (forested(biome) || cleared(biome)) return null;
        return switch (terrain) {
            case "village" -> r < 0.6 ? "oak" : "birch";
            case "farm" -> r < 0.8 ? "oak" : "birch";
            case "desert" -> biome.contains("mesa") ? "dead" : biome.contains("oasis") ? "palm" : r < 0.45 ? "dead" : null; // 2026-12-03 모래 언덕에도 드문 마른 나무 무리
            case "sea", "islet" -> "spruce";
            case "north" -> biome.contains("glacier") ? null : "snowspruce";
            case "snowcrown" -> "snowspruce";
            case "shieldwall" -> biome.contains("fissure") ? null : "dead";
            case "muspel" -> "dead";
            case "thunder" -> biome.contains("peak") ? null : r < 0.7 ? "cherry" : "oak";
            case "sage" -> biome.contains("weightless") ? null : r < 0.5 ? "birch" : "oak";
            default -> null;
        };
    }

    static final String[] TREE_TYPES = {"oak", "birch", "spruce", "snowspruce", "cherry", "palm", "dead"};
    static final int VARIANTS = 6;

    /** 나무 본: 밑동 (0, 0) 둘레 칸 (ox, oz) 마다 (높이, 블록) — 나무 함수를 한 번 그려 둠 */
    static final class Shape {
        final int r;
        final int[][] ys;
        final String[][] blocks;

        Shape(String type, int variant) {
            Blueprint b = new Blueprint(0, 0, 0, "south");
            tree(b, 0, 0, 0, type, variant * 977 + type.hashCode());
            int rr = 0;
            for (Blueprint.Box x : b.boxes()) rr = Math.max(rr, Math.max(Math.max(-x.x1(), x.x2()), Math.max(-x.z1(), x.z2())));
            r = rr;
            int n = 2 * r + 1;
            List<List<int[]>> cols = new ArrayList<>();
            List<List<String>> names = new ArrayList<>();
            for (int i = 0; i < n * n; i++) {
                cols.add(new ArrayList<>());
                names.add(new ArrayList<>());
            }
            for (Blueprint.Box x : b.boxes()) {
                for (int bx = x.x1(); bx <= x.x2(); bx++) {
                    for (int bz = x.z1(); bz <= x.z2(); bz++) {
                        int i = (bx + r) * n + (bz + r);
                        for (int y = x.y1(); y <= x.y2(); y++) {
                            cols.get(i).add(new int[] {y});
                            names.get(i).add(x.block());
                        }
                    }
                }
            }
            ys = new int[n * n][];
            blocks = new String[n * n][];
            for (int i = 0; i < n * n; i++) {
                ys[i] = new int[cols.get(i).size()];
                for (int j = 0; j < ys[i].length; j++) ys[i][j] = cols.get(i).get(j)[0];
                blocks[i] = names.get(i).toArray(new String[0]);
            }
        }
    }

    static final Shape[][] SHAPES = new Shape[TREE_TYPES.length][VARIANTS];

    static {
        for (int i = 0; i < TREE_TYPES.length; i++) for (int v = 0; v < VARIANTS; v++) SHAPES[i][v] = new Shape(TREE_TYPES[i], v);
    }

    static int typeIndex(String type) {
        for (int i = 0; i < TREE_TYPES.length; i++) if (TREE_TYPES[i].equals(type)) return i;
        return -1;
    }

    /**
     * 섬 하나의 숲 · 땅 덮개 (맨 앞 조각): 숲 무늬 (섬마다 문턱 · 채움) 가 넘는 곳의 7칸 격자 칸마다 나무 하나 (섬 · 바이옴의 종류 · 본 여섯 가운데 하나 — 칸 가운데가
     * 섬 마른 땅 · 길 · 강 · 자리 · 빈터 · 바닐라 숲 · 볼거리 · 봉우리 밖이고 평평할 때). 칸마다 처음 한 번 셈 (그 뒤 기억). 무스펠 = 재 (응회암 · 자갈) 얼룩 · 드문
     * 마그마, 균열 곶 = 빛 이끼 · 자수정 싹.
     */
    static final class Wild implements FieldBuild.Piece {
        static final int CELL = 7;
        final FieldTerrain t;
        final FieldPlan.Island is;
        final List<double[]> keep;
        final double[] woods;
        final int minX;
        final int maxX;
        final int minZ;
        final int maxZ;
        final java.util.concurrent.ConcurrentHashMap<Long, Integer> cells = new java.util.concurrent.ConcurrentHashMap<>();
        static final ThreadLocal<FieldTerrain.Column> COL = ThreadLocal.withInitial(FieldTerrain.Column::new);

        Wild(FieldTerrain t, FieldPlan.Island is, List<double[]> keep) {
            this.t = t;
            this.is = is;
            this.keep = keep;
            this.woods = woods(is.terrain());
            int R = reach(is) + 8;
            minX = (int) is.x() - R;
            maxX = (int) is.x() + R;
            minZ = (int) is.z() - R;
            maxZ = (int) is.z() + R;
        }

        @Override
        public int minX() {
            return minX;
        }

        @Override
        public int maxX() {
            return maxX;
        }

        @Override
        public int minZ() {
            return minZ;
        }

        @Override
        public int maxZ() {
            return maxZ;
        }

        /** 숲 무늬 (0 ~ 1) */
        double mask(double x, double z) {
            return 0.5 + 0.5 * FieldDecor.NOISE.noise(x / 75.0 + is.index() * 31.7, z / 75.0 - is.index() * 17.3);
        }

        /** 칸 (gx, gz) 의 나무: −1 = 없음, 아니면 (밑동 높이 + 1024) << 12 | 종류 << 4 | 본 */
        int cell(int gx, int gz) {
            if (woods == null) return -1;
            // 무늬 · 채움은 싸니 늘 셈 (기억은 무늬 안 칸만 — 메모리)
            int cx = gx * CELL + 1 + (int) (h(gx, gz, 461) * (CELL - 2));
            int cz = gz * CELL + 1 + (int) (h(gx, gz, 462) * (CELL - 2));
            double m = mask(cx, cz);
            double thr = woods[0];
            if (m < thr || h(gx, gz, 463) > woods[1] * Math.min(1, (m - thr) / 0.06)) return -1;
            long key = ((long) gx << 32) ^ (gz & 0xffffffffL);
            Integer v = cells.get(key);
            if (v == null) {
                v = compute(gx, gz, cx, cz);
                cells.put(key, v);
            }
            return v;
        }

        int compute(int gx, int gz, int cx, int cz) {
            FieldTerrain.Column c = t.sample(cx, cz, COL.get());
            if (c.island == null || !c.island.id().equals(is.id()) || !c.land() || c.hasWater() || c.coast < 8 || c.floatTop > c.floatBottom) return -1;
            if ((c.flags & (FieldTerrain.ROAD | FieldTerrain.ROAD_EDGE | FieldTerrain.RIVER | FieldTerrain.PLOT | FieldTerrain.LANDING)) != 0) return -1;
            if (c.terrace != 0 || c.paddyTop != Integer.MIN_VALUE) return -1;
            String type = woodsTree(is.terrain(), c.biome, h(gx, gz, 464));
            if (type == null || t.roadDistance(cx, cz) < 5 || near(keep, cx, cz, 4)) return -1;
            int g = c.ground;
            int lo = g;
            int hi = g;
            for (int[] d : DIRS) {
                int gg = t.sample(cx + d[0] * 2, cz + d[1] * 2, c).ground;
                lo = Math.min(lo, gg);
                hi = Math.max(hi, gg);
            }
            if (hi - lo > 3) return -1;
            int ti = typeIndex(type);
            int variant = (int) (h(gx, gz, 465) * VARIANTS);
            return (lo + 1024) << 12 | ti << 4 | variant;
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            if (ground.island == null || !ground.island.id().equals(is.id())) return;
            // 땅 덮개
            if (ground.land() && !ground.hasWater() && ground.coast >= 4 && (ground.flags & (FieldTerrain.ROAD | FieldTerrain.ROAD_EDGE | FieldTerrain.RIVER | FieldTerrain.LANDING
                    | FieldTerrain.PLOT)) == 0 && !cleared(ground.biome)) {
                double p = FieldNoise.hash(x, z, 498);
                if (is.terrain().equals("cape")) {
                    if (p < 0.01) out.set(ground.ground + 1, "minecraft:glow_lichen" + FieldDecor.Cover2.VEIN);
                    else if (p < 0.016) out.set(ground.ground + 1, "minecraft:small_amethyst_bud[facing=up,waterlogged=false]");
                } else if (is.terrain().equals("muspel")) {
                    double v = 0.5 + 0.5 * FieldDecor.NOISE.noise(x / 13.0 + 7, z / 13.0 - 3);
                    if (v > 0.74) out.set(ground.ground, p < 0.5 ? "minecraft:tuff" : "minecraft:gravel");
                    else if (p < 0.005) out.set(ground.ground, "minecraft:magma_block");
                }
            }
            // 숲
            if (woods == null) return;
            for (int gx = Math.floorDiv(x - 4, CELL); gx <= Math.floorDiv(x + 4, CELL); gx++) {
                for (int gz = Math.floorDiv(z - 4, CELL); gz <= Math.floorDiv(z + 4, CELL); gz++) {
                    int v = cell(gx, gz);
                    if (v < 0) continue;
                    int base = (v >> 12) - 1024;
                    Shape s = SHAPES[(v >> 4) & 0xff][v & 15];
                    int cx = gx * CELL + 1 + (int) (h(gx, gz, 461) * (CELL - 2));
                    int cz = gz * CELL + 1 + (int) (h(gx, gz, 462) * (CELL - 2));
                    int ox = x - cx;
                    int oz = z - cz;
                    if (Math.abs(ox) > s.r || Math.abs(oz) > s.r) continue;
                    int i = (ox + s.r) * (2 * s.r + 1) + (oz + s.r);
                    int[] ys = s.ys[i];
                    String[] bl = s.blocks[i];
                    for (int j = 0; j < ys.length; j++) {
                        int y = base + ys[j];
                        String b = bl[j];
                        if (b.indexOf('|') >= 0) {
                            String[] parts = b.split("\\|");
                            b = parts[(int) (FieldNoise.hash(x, y * 31L + z, 11) * parts.length)];
                        }
                        out.set(y, b);
                    }
                }
            }
        }
    }
}
