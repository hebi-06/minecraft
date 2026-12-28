package mmorpg.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import mmorpg.core.field.Blueprint;
import mmorpg.core.field.FieldBuild;
import mmorpg.core.field.FieldPlan;
import mmorpg.core.field.FieldTerrain;

/**
 * 2026-12-28 섬 맵 겹침 찾기 (사용자 "맵 겹쳐서 또 건물 뚫린거 몇개 있더라 그런거 패치 좀 해봐"): 조각 (건물 · 울타리 · 항구 · 부락 …) 의 실제 블록을
 * 칸마다 펼쳐, 뒤에 놓이는 조각이 앞 조각의 블록 (땅 위) 을 공기로 비우거나 (뚫림) 다른 블록으로 덮는 (섞임) 칸을 조각 쌍마다 셈.
 * 땅 덮개 · 숲 · 뜰 바닥 같은 넓은 조각 (칸마다 땅 위 한 칸) 은 뺌.
 * <p>
 * 쓰는 법: main (인자 없음) — 쌍마다 뚫림 · 섞임 칸 수 · 두 조각 이름 · 가운데. "--min N" = N 칸 넘는 것만.
 */
public final class FieldOverlapScan {
    private FieldOverlapScan() {}

    /** 넓은 바닥 조각 (겹쳐도 땅 위 한 칸 — 뺌) */
    static boolean groundLayer(FieldBuild.Piece p) {
        String n = p.getClass().getSimpleName();
        return n.equals("Wild") || n.equals("Cover") || n.equals("Cover2") || n.equals("TreeMeadow") || n.equals("Parterre") || n.equals("Blend")
                || n.equals("Ground") || n.equals("Snow");
    }

    static String label(FieldBuild.Piece p) {
        String n = p instanceof Blueprint.Ops o ? o.name() : p.getClass().getEnclosingClass() != null
                ? p.getClass().getEnclosingClass().getSimpleName() + "." + p.getClass().getSimpleName() : p.getClass().getSimpleName();
        return n + " @" + (p.minX() + p.maxX()) / 2 + "," + (p.minZ() + p.maxZ()) / 2;
    }

    static boolean isAir(String b) {
        return b.startsWith("minecraft:air") || b.startsWith("minecraft:cave_air") || b.startsWith("minecraft:void_air");
    }

    /** 땅 위 이 높이까지는 바닥 줄 (길 · 마당 · 바닥 · 받침) — 겹침으로 셈하지 않음 */
    static int LOW = 1;

    /** 한 조각의 한 칸: 땅 위 블록 높이 범위 · 공기 높이 범위 */
    record Cell(int piece, int solidLo, int solidHi, int airLo, int airHi) {}

    public static void main(String[] argv) {
        int min = 3;
        for (int i = 0; i < argv.length - 1; i++) if (argv[i].equals("--min")) min = Integer.parseInt(argv[i + 1]);
        for (int i = 0; i < argv.length - 1; i++) if (argv[i].equals("--low")) LOW = Integer.parseInt(argv[i + 1]);
        long t0 = System.currentTimeMillis();
        FieldPlan plan = FieldPlan.get();
        FieldTerrain t = new FieldTerrain(plan);
        List<FieldBuild.Piece> ps = FieldBuild.pieces(t);
        System.out.println("pieces " + ps.size() + " (" + (System.currentTimeMillis() - t0) + " ms)");
        Map<Long, List<Cell>> cols = new HashMap<>();
        Map<Long, Integer> groundY = new HashMap<>();
        FieldTerrain.Column c = new FieldTerrain.Column();
        int skipped = 0;
        for (int i = 0; i < ps.size(); i++) {
            FieldBuild.Piece p = ps.get(i);
            if (groundLayer(p)) {
                skipped++;
                continue;
            }
            long area = (long) (p.maxX() - p.minX() + 1) * (p.maxZ() - p.minZ() + 1);
            if (area > 400_000) {
                System.out.println("big piece skipped: " + label(p) + " area " + area);
                skipped++;
                continue;
            }
            final int pi = i;
            for (int x = p.minX(); x <= p.maxX(); x++) {
                for (int z = p.minZ(); z <= p.maxZ(); z++) {
                    long key = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
                    Integer gy = groundY.get(key);
                    if (gy == null) {
                        t.sample(x, z, c);
                        gy = c.ground;
                        groundY.put(key, gy);
                    }
                    final int g = gy;
                    int[] r = {Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE};
                    t.sample(x, z, c);
                    p.column(x, z, c, (y, block) -> {
                        if (y <= g + LOW) return; // 땅 속 · 바닥 줄 (길 · 마당 · 바닥 — 겹쳐도 보이는 탈이 없음) 은 뺌
                        if (isAir(block)) {
                            r[2] = Math.min(r[2], y);
                            r[3] = Math.max(r[3], y);
                        } else {
                            r[0] = Math.min(r[0], y);
                            r[1] = Math.max(r[1], y);
                        }
                    });
                    if (r[0] == Integer.MAX_VALUE && r[2] == Integer.MAX_VALUE) continue;
                    cols.computeIfAbsent(key, k -> new ArrayList<>(2)).add(new Cell(pi, r[0], r[1], r[2], r[3]));
                }
            }
        }
        System.out.println("columns " + cols.size() + ", skipped pieces " + skipped + " (" + (System.currentTimeMillis() - t0) + " ms)");
        // 넓은 조각 (숲 · 땅 덮개 · 뜰 …) 은 건물 칸에서만 봄: 땅 위 LOW 위에 무엇을 놓으면 그 칸에 더함
        if (java.util.Arrays.asList(argv).contains("--wide")) {
            int added = 0;
            for (int i = 0; i < ps.size(); i++) {
                FieldBuild.Piece p = ps.get(i);
                long area = (long) (p.maxX() - p.minX() + 1) * (p.maxZ() - p.minZ() + 1);
                if (!groundLayer(p) && area <= 400_000) continue;
                for (Map.Entry<Long, List<Cell>> ce : cols.entrySet()) {
                    int x = (int) (ce.getKey() >> 32);
                    int z = (int) (long) ce.getKey();
                    if (x < p.minX() || x > p.maxX() || z < p.minZ() || z > p.maxZ()) continue;
                    t.sample(x, z, c);
                    int g = c.ground;
                    int[] r = {Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE};
                    p.column(x, z, c, (y, block) -> {
                        if (y <= g + LOW) return;
                        if (isAir(block)) {
                            r[2] = Math.min(r[2], y);
                            r[3] = Math.max(r[3], y);
                        } else {
                            r[0] = Math.min(r[0], y);
                            r[1] = Math.max(r[1], y);
                        }
                    });
                    if (r[0] == Integer.MAX_VALUE && r[2] == Integer.MAX_VALUE) continue;
                    ce.getValue().add(new Cell(i, r[0], r[1], r[2], r[3]));
                    added++;
                }
            }
            System.out.println("wide pieces on structure columns: " + added + " (" + (System.currentTimeMillis() - t0) + " ms)");
        }
        // 쌍마다: 뒤 조각 b 가 앞 조각 a 의 블록 높이를 공기로 (뚫림) · 블록으로 (섞임)
        Map<Long, int[]> pairs = new HashMap<>();
        int[] cx = new int[2];
        for (Map.Entry<Long, List<Cell>> ce : cols.entrySet()) {
            List<Cell> list = ce.getValue();
            if (list.size() < 2) continue;
            cx[0] = (int) (ce.getKey() >> 32);
            cx[1] = (int) (long) ce.getKey();
            for (int i = 0; i < list.size(); i++) {
                Cell a = list.get(i);
                if (a.solidLo == Integer.MAX_VALUE) continue;
                for (int j = 0; j < list.size(); j++) {
                    if (i == j) continue;
                    Cell b = list.get(j);
                    if (b.piece <= a.piece) continue; // b 가 뒤에 놓임
                    boolean cut = b.airLo != Integer.MAX_VALUE && b.airLo <= a.solidHi && b.airHi >= a.solidLo;
                    boolean mash = b.solidLo != Integer.MAX_VALUE && b.solidLo <= a.solidHi && b.solidHi >= a.solidLo;
                    if (!cut && !mash) continue;
                    long k = ((long) a.piece << 32) | b.piece;
                    int[] v = pairs.computeIfAbsent(k, kk -> new int[] {0, 0, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE});
                    if (cut) v[0]++;
                    if (mash) v[1]++;
                    v[2] = Math.min(v[2], cx[0]);
                    v[3] = Math.max(v[3], cx[0]);
                    v[4] = Math.min(v[4], cx[1]);
                    v[5] = Math.max(v[5], cx[1]);
                }
            }
        }
        List<long[]> rows = new ArrayList<>();
        for (Map.Entry<Long, int[]> e : pairs.entrySet()) {
            int[] v = e.getValue();
            if (v[0] + v[1] < min) continue;
            rows.add(new long[] {e.getKey(), v[0], v[1], v[2], v[3], v[4], v[5]});
        }
        rows.sort((x, y) -> Long.compare(y[1] * 3 + y[2], x[1] * 3 + x[2]));
        System.out.println("pairs " + rows.size() + " (min " + min + ")");
        for (long[] r : rows) {
            FieldBuild.Piece a = ps.get((int) (r[0] >>> 32));
            FieldBuild.Piece b = ps.get((int) (r[0] & 0xFFFFFFFFL));
            System.out.println("cut " + r[1] + " mash " + r[2] + " | " + label(a) + "  <=  " + label(b) + "  [x " + r[3] + ".." + r[4] + " z " + r[5] + ".." + r[6] + "]");
        }
        if (java.util.Arrays.asList(argv).contains("--holes")) holes(t, ps, cols, min);
        System.out.println("done " + (System.currentTimeMillis() - t0) + " ms");
    }

    /**
     * 블록 하나하나로: 여러 조각이 쓰는 칸 (땅 위 LOW 위) 을 차례대로 놓아 보고, 조각 A 의 블록이 뒤 조각 B 의 공기로 지워진 수 (뚫림) ·
     * 다른 블록으로 바뀐 수 (덮임) 를 A 마다 · 가장 많이 지운 B 와 함께
     */
    static void holes(FieldTerrain t, List<FieldBuild.Piece> ps, Map<Long, List<Cell>> cols, int min) {
        FieldTerrain.Column c = new FieldTerrain.Column();
        Map<Integer, int[]> lost = new HashMap<>(); // A → {지워짐, 덮임, minX, maxX, minZ, maxZ}
        Map<Long, Integer> byPair = new HashMap<>();
        String[] owner = new String[512];
        int[] who = new int[512];
        for (Map.Entry<Long, List<Cell>> ce : cols.entrySet()) {
            List<Cell> list = ce.getValue();
            if (list.size() < 2) continue;
            int x = (int) (ce.getKey() >> 32);
            int z = (int) (long) ce.getKey();
            t.sample(x, z, c);
            int g = c.ground;
            java.util.Arrays.fill(who, -1);
            List<Cell> sorted = new ArrayList<>(list);
            sorted.sort((a, b) -> Integer.compare(a.piece, b.piece));
            for (Cell cell : sorted) {
                final int pi = cell.piece;
                ps.get(pi).column(x, z, c, (y, block) -> {
                    if (y <= g + LOW || y - g >= 400 || y < 0 || y >= 512) return;
                    int prev = who[y];
                    boolean air = isAir(block);
                    if (prev >= 0 && prev != pi && owner[y] != null && !isAir(owner[y])) {
                        int[] v = lost.computeIfAbsent(prev, k -> new int[] {0, 0, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE});
                        if (air) v[0]++;
                        else v[1]++;
                        v[2] = Math.min(v[2], x);
                        v[3] = Math.max(v[3], x);
                        v[4] = Math.min(v[4], z);
                        v[5] = Math.max(v[5], z);
                        if (air || Boolean.getBoolean("scan.covered")) byPair.merge(((long) prev << 32) | pi, 1, Integer::sum);
                    }
                    who[y] = pi;
                    owner[y] = block;
                });
            }
        }
        List<Map.Entry<Integer, int[]>> rows = new ArrayList<>(lost.entrySet());
        boolean both = Boolean.getBoolean("scan.covered");
        rows.removeIf(e -> (both ? e.getValue()[0] + e.getValue()[1] : e.getValue()[0]) < min);
        rows.sort((a, b) -> Integer.compare(b.getValue()[0], a.getValue()[0]));
        System.out.println("holes: pieces whose blocks were erased by later pieces (>= " + min + ")");
        for (Map.Entry<Integer, int[]> e : rows) {
            int a = e.getKey();
            int[] v = e.getValue();
            int best = -1;
            int bestN = 0;
            for (Map.Entry<Long, Integer> pe : byPair.entrySet()) {
                if ((int) (pe.getKey() >>> 32) == a && pe.getValue() > bestN) {
                    bestN = pe.getValue();
                    best = (int) (pe.getKey() & 0xFFFFFFFFL);
                }
            }
            System.out.println("erased " + v[0] + " covered " + v[1] + " | " + label(ps.get(a)) + "  by " + (best < 0 ? "-" : label(ps.get(best)) + " (" + bestN + ")")
                    + "  [x " + v[2] + ".." + v[3] + " z " + v[4] + ".." + v[5] + "]");
        }
    }
}
