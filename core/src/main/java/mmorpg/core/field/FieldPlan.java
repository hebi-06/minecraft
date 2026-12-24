package mmorpg.core.field;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mmorpg.core.Json;
import mmorpg.core.Obj;

/**
 * 섬 맵 설계 (field.json — 2026-11-07): 섬 · 다리 · 자리 (마을 · 거점 · 사냥터 · 보스 제단).
 * 섬 하나가 한 줄이라 새 섬은 줄을 더하면 됨 (사용자 "다음에 머 추가할때 편할거 같음").
 */
public final class FieldPlan {
    public static final String RESOURCE = "/mmorpg/field.json";

    /**
     * 섬: 가운데 (x, z) · 반지름 · 지형 종류 (village · farm · desert · sea · islet · north · void · muspel · snowcrown · cape · shieldwall) · 퀘스트 지역
     * (없으면 null) · 해안 들쭉날쭉함 · 레벨 (levelMin = 이동 지점 돌이 열리는 레벨). 2026-11-28 다리 없음 (사용자 "텔포로 이동시킬거여서 다리 없애고
     * 그냥 섬을 멀리 둬도 됨"): shapeAt (sx, sz) = 모양 무늬를 고른 자리 — 섬을 옮겨도 잡음은 그 자리에서 읽어 땅 모양이 그대로 (옮긴 칸 = dx · dz).
     * with = 붙은 섬 (작은 섬 · 곶 — 같은 무리로 셈: 바다 길 · 이동 지점 시험).
     */
    public record Island(int index, String id, String name, String terrain, String region, double x, double z, double radius, double coast,
            int levelMin, int levelMax, double sx, double sz, String with) {
        /** 세계 칸 x → 무늬 칸 (shapeAt 에서 읽음) 의 차이 */
        public int dx() {
            return (int) Math.round(sx - x);
        }

        public int dz() {
            return (int) Math.round(sz - z);
        }

        /** 무리의 으뜸 섬 (붙은 섬이면 붙은 곳, 아니면 자기) */
        public String group() {
            return with == null ? id : with;
        }
    }

    /**
     * 자리: kind = town · tree · camp · zone · boss · landmark · decor. 사냥터는 mob, 보스는 boss, 거점은 지역 NPC 번호 npc (없으면 0).
     * build = 꾸밈 자리 (decor) 에 지을 것 (FieldDecor — 오두막 · 옛 마을 터 · 초소 · 선돌 고리 …), 보스 자리 r = 보스 필드 (영역) 반지름.
     * y = 바닥 높이 (0 = 땅 — 2026-12-19 5장 성벽 위의 수르트: 큰 문 요새 테라스처럼 지은 것 위의 자리 — 땅을 고르지 않음)
     */
    public record Site(String id, String kind, String island, double x, double z, double r, String mob, String boss, int npc, String name, String build, int y) {}

    /** 다리: 두 섬의 가운데를 잇는 줄 위 (해안에서 해안까지) */
    public record Bridge(String from, String to) {}

    /**
     * 강 (바다 높이 물길) · 용암 강 (lava): 점들을 잇는 굽은 줄, 너비 = 가운데에서 물가까지. bank = 물가에서 둑 위까지 (없으면 −1 → 높이에 따라 넓게 —
     * 작으면 골짜기가 깎아지른 협곡), bridge = 길이 강을 건너는 곳마다 다리 (둑 위 두 끝을 같은 높이로 고름 — FieldTerrain.crossings)
     */
    public record River(String id, String island, boolean lava, double width, List<double[]> points, double bank, boolean bridge) {}

    /** 호수: 둘레 땅보다 낮은 둥근 웅덩이 (물 높이 = 둘레 땅 − 1) */
    public record Lake(String id, String island, double x, double z, double r) {}

    public final long seed;
    public final int sea;
    public final double borderX;
    public final double borderZ;
    public final double borderSize;
    public final int spawnX;
    public final int spawnZ;
    /** 바다 끝 안개 (2026-11-28): 가장 가까운 해안에서 push 칸 밖이면 밀어냄, back 칸 밖이면 마지막 땅으로 되돌림 — 섬 사이는 이동 지점 돌로만 */
    public final double fogPush;
    public final double fogBack;
    public final int bridgeWidth;
    public final int bridgeDeck;
    public final List<Island> islands;
    public final List<Bridge> bridges;
    public final List<Site> sites;
    public final List<River> rivers;
    public final List<Lake> lakes;
    private final Map<String, Island> byId;

    private FieldPlan(Obj o) {
        seed = (long) o.num("seed");
        sea = (int) o.numOr("seaLevel", 63);
        Obj b = o.obj("border");
        borderX = b.num("x");
        borderZ = b.num("z");
        borderSize = b.num("size");
        List<Double> sp = o.numbersOrNull("spawn");
        spawnX = sp == null ? 0 : sp.get(0).intValue();
        spawnZ = sp == null ? 0 : sp.get(1).intValue();
        Obj fog = o.objOrNull("fog");
        fogPush = fog == null ? 280 : fog.numOr("push", 280);
        fogBack = fog == null ? 340 : fog.numOr("back", 340);
        Obj br = o.objOrNull("bridge");
        bridgeWidth = br == null ? 5 : (int) br.numOr("width", 5);
        bridgeDeck = br == null ? sea + 7 : (int) br.numOr("deck", sea + 7);
        List<Island> is = new ArrayList<>();
        Map<String, Island> ids = new LinkedHashMap<>();
        for (Obj i : o.objsOrNull("islands")) {
            List<Double> lv = i.numbersOrNull("level");
            List<Double> sh = i.numbersOrNull("shapeAt");
            Island isl = new Island(is.size(), i.str("id"), i.str("name"), i.str("terrain"), i.strOrNull("region"), i.num("x"), i.num("z"), i.num("radius"),
                    i.numOr("coast", 0.15), lv == null ? 1 : lv.get(0).intValue(), lv == null ? 60 : lv.get(1).intValue(),
                    sh == null ? i.num("x") : sh.get(0), sh == null ? i.num("z") : sh.get(1), i.strOrNull("with"));
            if (ids.put(isl.id(), isl) != null) throw new IllegalStateException("field.json: island " + isl.id() + " twice");
            is.add(isl);
        }
        islands = List.copyOf(is);
        byId = Collections.unmodifiableMap(ids);
        for (Island isl : islands) if (isl.with() != null && !byId.containsKey(isl.with())) throw new IllegalStateException("field.json: island " + isl.id() + " with unknown " + isl.with());
        List<Bridge> bs = new ArrayList<>();
        for (Obj x : o.objsOrNull("bridges")) {
            Bridge bridge = new Bridge(x.str("from"), x.str("to"));
            if (!byId.containsKey(bridge.from()) || !byId.containsKey(bridge.to())) throw new IllegalStateException("field.json: bridge " + bridge);
            bs.add(bridge);
        }
        bridges = List.copyOf(bs);
        List<Site> ss = new ArrayList<>();
        for (Obj s : o.objsOrNull("sites")) {
            Site site = new Site(s.str("id"), s.str("kind"), s.str("island"), s.num("x"), s.num("z"), s.numOr("r", 0), s.strOrNull("mob"), s.strOrNull("boss"),
                    (int) s.numOr("npc", 0), s.strOrNull("name"), s.strOrNull("build"), (int) s.numOr("y", 0));
            if (!byId.containsKey(site.island())) throw new IllegalStateException("field.json: site " + site.id() + " on unknown island " + site.island());
            ss.add(site);
        }
        sites = List.copyOf(ss);
        List<River> rs = new ArrayList<>();
        List<Obj> rl = o.objsOrNull("rivers");
        if (rl != null) {
            for (Obj r : rl) {
                List<double[]> pts = new ArrayList<>();
                for (Object p : r.list("points")) {
                    List<?> xy = (List<?>) p;
                    pts.add(new double[] {((Number) xy.get(0)).doubleValue(), ((Number) xy.get(1)).doubleValue()});
                }
                if (pts.size() < 2) throw new IllegalStateException("field.json: river " + r.str("id") + " needs two points");
                rs.add(new River(r.str("id"), r.str("island"), r.truthy("lava"), r.numOr("width", 6), List.copyOf(pts), r.numOr("bank", -1), r.truthy("bridge")));
            }
        }
        rivers = List.copyOf(rs);
        List<Lake> ls = new ArrayList<>();
        List<Obj> ll = o.objsOrNull("lakes");
        if (ll != null) for (Obj l : ll) ls.add(new Lake(l.str("id"), l.str("island"), l.num("x"), l.num("z"), l.num("r")));
        lakes = List.copyOf(ls);
    }

    public Island island(String id) {
        return byId.get(id);
    }

    /**
     * 2026-12-24 섬을 옮긴 칸 (field.json 의 자리 − shapeAt — 처음 설계 자리에서 지금 자리까지, 없으면 0 · 0): 처음 자리 좌표로 적은 랜드마크
     * (불 나라 섬 방패 성벽 FieldFire · 균열 곶 길목 FieldCape) 가 섬을 따라가게. 2026-12-23 섬 배치를 넓힐 때 이것들이 따라가지 않아 5장 5-8 수르트가
     * 테라스가 아닌 들판 위 허공에서 나왔음 (사용자 "성벽 위가 아니라 어디 들판 위에서 발판도 없이 소환")
     */
    public static int[] moved(String islandId) {
        Island i = get().island(islandId);
        return i == null ? new int[] {0, 0} : new int[] {-i.dx(), -i.dz()};
    }

    /** 이 종류의 자리 모두 (적힌 차례) */
    public List<Site> sites(String kind) {
        List<Site> out = new ArrayList<>();
        for (Site s : sites) if (s.kind().equals(kind)) out.add(s);
        return out;
    }

    public Site site(String id) {
        for (Site s : sites) if (s.id().equals(id)) return s;
        return null;
    }

    public static FieldPlan parse(String json) {
        return new FieldPlan(Obj.of(Json.parseObject(json), "field"));
    }

    public static FieldPlan get() {
        return Holder.PLAN;
    }

    private static final class Holder {
        private static final FieldPlan PLAN = load();
    }

    private static FieldPlan load() {
        try (InputStream in = FieldPlan.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IllegalStateException(RESOURCE + " is not on the classpath");
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read " + RESOURCE, e);
        }
    }
}
