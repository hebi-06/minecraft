package mmorpg.core.field;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 2026-12-28 같은 마을 · 거점 건물끼리 뚫지 않게 (사용자 "맵 겹쳐서 또 건물 뚫린거 몇개 있더라 그런거 패치 좀 해봐").
 * <p>
 * 조각은 차례대로 놓여 뒤 조각이 앞 조각 칸을 덮음. 같은 무리 (한마당 「town」 · 거점 「…_camp」 · 작은 마을 「hamlet_…」) 의 집이 서로 한두 칸
 * 걸치면 — 위층이 길 쪽으로 1칸 나오는 줄집 · 덧창 · 처마 · 집을 비우는 공기 상자 — 뒤 집이 앞 집의 벽 · 지붕을 공기로 지워 구멍이 났음
 * (core FieldOverlapScan --holes: 한마당 (37, −83) 벽 63칸 · 거점 줄집 수십 곳). 그래서 같은 무리 안에서는 앞 집이 땅 위 두 칸부터 차지한 블록 자리를
 * 뒤 집이 놓지 않음 ({@link Blueprint.Ops#mask}) — 앞 집은 그대로, 뒤 집은 겹친 몇 칸만 빠짐 (앞 집 벽 뒤에 가려짐).
 * 다른 무리끼리 (성채 둘레 · 사냥터 · 불 나라 성벽 · 보스 영역 …) 일부러 덮는 것은 그대로.
 */
public final class FieldResolve {
    private FieldResolve() {}

    /** 땅 위 이만큼까지는 바닥 줄 (길 · 마당 · 바닥 · 받침) — 덮어도 됨 */
    static final int LOW = 1;
    /** 칸 찾기 격자 (블록) */
    static final int CELL = 32;

    /** 서로 뚫지 않는 무리 (이름) — 없으면 null */
    static String family(FieldBuild.Piece p) {
        if (!(p instanceof Blueprint.Ops o)) return null;
        String n = o.name();
        if (n.equals("town") || n.endsWith("_camp") || n.startsWith("hamlet_")) return n;
        return null;
    }

    /** 결과 (시험 · 기록): 손본 조각 수 · 빼는 칸 수 */
    public record Result(int pieces, int voxels) {}

    /** pieces 를 그 자리에서 바꿈 (뒤 집을 빼는 칸이 있는 같은 조각으로) */
    public static Result resolve(FieldTerrain t, List<FieldBuild.Piece> pieces) {
        Map<String, List<Integer>> fam = new HashMap<>();
        for (int i = 0; i < pieces.size(); i++) {
            String f = family(pieces.get(i));
            if (f != null) fam.computeIfAbsent(f, k -> new ArrayList<>()).add(i);
        }
        FieldTerrain.Column col = new FieldTerrain.Column();
        Map<Integer, Set<Long>> masks = new HashMap<>();
        for (List<Integer> idx : fam.values()) {
            // 격자: 칸마다 그 칸에 걸친 조각 (앞 차례대로)
            Map<Long, List<Integer>> grid = new HashMap<>();
            for (int i : idx) {
                FieldBuild.Piece p = pieces.get(i);
                for (int gx = Math.floorDiv(p.minX(), CELL); gx <= Math.floorDiv(p.maxX(), CELL); gx++) {
                    for (int gz = Math.floorDiv(p.minZ(), CELL); gz <= Math.floorDiv(p.maxZ(), CELL); gz++) {
                        grid.computeIfAbsent(((long) gx << 32) ^ (gz & 0xFFFFFFFFL), k -> new ArrayList<>()).add(i);
                    }
                }
            }
            Set<Long> seen = new HashSet<>();
            for (List<Integer> cell : grid.values()) {
                for (int ai = 0; ai < cell.size(); ai++) {
                    for (int bi = ai + 1; bi < cell.size(); bi++) {
                        int a = Math.min(cell.get(ai), cell.get(bi));
                        int b = Math.max(cell.get(ai), cell.get(bi));
                        if (!seen.add(((long) a << 32) | b)) continue;
                        guard(t, col, pieces.get(a), pieces.get(b), masks.computeIfAbsent(b, k -> new HashSet<>()));
                    }
                }
            }
        }
        // 성채 마을 성벽 (FieldBurg.Ring — 먼저 놓고 거점 설계가 덮음): 성벽 안쪽 집 (가운데가 성벽에서 6칸 넘게 안) 이 성벽을 뚫지 않게 — 성벽에 걸쳐 선
        // 본성 · 문 (가운데가 성벽 줄 ±6) 은 일부러 덮으므로 그대로 (거점 집의 비우는 상자가 성벽에 2 ~ 6칸 구멍을 냈음)
        for (int ri = 0; ri < pieces.size(); ri++) {
            if (!(pieces.get(ri) instanceof FieldBurg.Ring ring)) continue;
            int cx = ring.p.cx();
            int cz = ring.p.cz();
            int R = ring.p.R();
            for (List<Integer> idx : fam.values()) {
                for (int i : idx) {
                    if (i <= ri) continue;
                    FieldBuild.Piece p = pieces.get(i);
                    if (p.maxX() < ring.minX() || p.minX() > ring.maxX() || p.maxZ() < ring.minZ() || p.minZ() > ring.maxZ()) continue;
                    double d = Math.hypot((p.minX() + p.maxX()) / 2.0 - cx, (p.minZ() + p.maxZ()) / 2.0 - cz);
                    if (d >= R - 6) continue;
                    guard(t, col, ring, p, masks.computeIfAbsent(i, k -> new HashSet<>()));
                }
            }
        }
        // 강 다리 (맨 앞 조각) 도 뒤에 오는 마을 집이 뚫지 않게 (작은 마을 hamlet_farm 집이 다리 끝 문 기둥을 지웠음)
        for (int bi = 0; bi < pieces.size(); bi++) {
            if (!(pieces.get(bi) instanceof FieldBuild.Bridge br)) continue;
            for (List<Integer> idx : fam.values()) {
                for (int i : idx) {
                    if (i <= bi) continue;
                    FieldBuild.Piece p = pieces.get(i);
                    if (p.maxX() < br.minX() || p.minX() > br.maxX() || p.maxZ() < br.minZ() || p.minZ() > br.maxZ()) continue;
                    guard(t, col, br, p, masks.computeIfAbsent(i, k -> new HashSet<>()));
                }
            }
        }
        int n = 0;
        int v = 0;
        for (Map.Entry<Integer, Set<Long>> e : masks.entrySet()) {
            if (e.getValue().isEmpty()) continue;
            Blueprint.Ops o = (Blueprint.Ops) pieces.get(e.getKey());
            pieces.set(e.getKey(), o.withMask(e.getValue()));
            n++;
            v += e.getValue().size();
        }
        return new Result(n, v);
    }

    /**
     * 시험: 고친 뒤에도 같은 무리 (· 다리) 의 뒤 조각이 앞 조각의 블록 자리 (땅 위 LOW 위) 를 쓰는 칸 수 — 0 이어야 함 (core FieldTest).
     * 칸마다 실제로 쓰는 것 (빼는 칸을 뺀) 으로 셈
     */
    public static int leftover(FieldTerrain t, List<FieldBuild.Piece> pieces) {
        List<FieldBuild.Piece> copy = new ArrayList<>(pieces);
        Map<String, List<Integer>> fam = new HashMap<>();
        for (int i = 0; i < copy.size(); i++) {
            String f = family(copy.get(i));
            if (f != null) fam.computeIfAbsent(f, k -> new ArrayList<>()).add(i);
        }
        FieldTerrain.Column col = new FieldTerrain.Column();
        int bad = 0;
        for (List<Integer> idx : fam.values()) {
            for (int ai = 0; ai < idx.size(); ai++) {
                FieldBuild.Piece a = copy.get(idx.get(ai));
                for (int bi = ai + 1; bi < idx.size(); bi++) {
                    FieldBuild.Piece b = copy.get(idx.get(bi));
                    if (b.maxX() < a.minX() || b.minX() > a.maxX() || b.maxZ() < a.minZ() || b.minZ() > a.maxZ()) continue;
                    Set<Long> hit = new HashSet<>();
                    guard(t, col, a, b, hit);
                    bad += hit.size();
                }
            }
        }
        // 성벽 · 다리 (위와 같은 규칙)
        for (int ri = 0; ri < copy.size(); ri++) {
            FieldBuild.Piece r = copy.get(ri);
            boolean ring = r instanceof FieldBurg.Ring;
            if (!ring && !(r instanceof FieldBuild.Bridge)) continue;
            for (List<Integer> idx : fam.values()) {
                for (int i : idx) {
                    if (i <= ri) continue;
                    FieldBuild.Piece p = copy.get(i);
                    if (p.maxX() < r.minX() || p.minX() > r.maxX() || p.maxZ() < r.minZ() || p.minZ() > r.maxZ()) continue;
                    if (ring) {
                        FieldBurg.Ring rg = (FieldBurg.Ring) r;
                        double d = Math.hypot((p.minX() + p.maxX()) / 2.0 - rg.p.cx(), (p.minZ() + p.maxZ()) / 2.0 - rg.p.cz());
                        if (d >= rg.p.R() - 6) continue;
                    }
                    Set<Long> hit = new HashSet<>();
                    guard(t, col, r, p, hit);
                    bad += hit.size();
                }
            }
        }
        return bad;
    }

    /** 앞 조각 a 가 땅 위 LOW 위에 블록을 둔 칸 중 뒤 조각 b 도 쓰는 칸 → mask */
    static void guard(FieldTerrain t, FieldTerrain.Column col, FieldBuild.Piece a, FieldBuild.Piece b, Set<Long> mask) {
        int x0 = Math.max(a.minX(), b.minX());
        int x1 = Math.min(a.maxX(), b.maxX());
        int z0 = Math.max(a.minZ(), b.minZ());
        int z1 = Math.min(a.maxZ(), b.maxZ());
        if (x0 > x1 || z0 > z1) return;
        Set<Integer> solid = new HashSet<>();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                t.sample(x, z, col);
                int floor = col.ground + LOW;
                solid.clear();
                a.column(x, z, col, (y, blk) -> {
                    if (y <= floor) return;
                    if (isAir(blk)) solid.remove(y);
                    else solid.add(y);
                });
                if (solid.isEmpty()) continue;
                final int fx = x;
                final int fz = z;
                b.column(x, z, col, (y, blk) -> {
                    if (solid.contains(y)) mask.add(Blueprint.Ops.voxel(fx, y, fz));
                });
            }
        }
    }

    static boolean isAir(String b) {
        return b.startsWith("minecraft:air") || b.startsWith("minecraft:cave_air") || b.startsWith("minecraft:void_air");
    }
}
