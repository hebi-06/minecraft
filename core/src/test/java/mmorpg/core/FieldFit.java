package mmorpg.core;

import mmorpg.core.field.FieldPlan;
import mmorpg.core.field.FieldTerrain;

/**
 * 2026-12-22 섬을 줄인 뒤 자리 맞추기 (개발 도구 — 시험 아님): FieldTest 의 평평한 자리 · 해안 거리에 걸리는 자리를 둘레 (4 ~ 160칸) 에서 다시 찾아 알려 줌 —
 * 평평한 반지름 + 4 둘레가 모두 마른 땅 (강 · 호수 · 바다 아님) · 가운데 해안 거리 need + 4 · 다른 자리와 떨어짐. 바깥 (해안 쪽) 으로 옮기는 곳은 덜 고름.
 * 쓰는 법: java … mmorpg.core.FieldFit
 */
public final class FieldFit {
    private FieldFit() {}

    static boolean flat(FieldTerrain t, double x, double z, double r, FieldTerrain.Column c) {
        int lo = Integer.MAX_VALUE;
        int hi = Integer.MIN_VALUE;
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * 2 * i / 16;
            t.sample((int) Math.floor(x + Math.cos(a) * r * 0.8), (int) Math.floor(z + Math.sin(a) * r * 0.8), c);
            lo = Math.min(lo, c.ground);
            hi = Math.max(hi, c.ground);
        }
        return hi - lo <= 1;
    }

    public static void main(String[] argv) {
        FieldPlan plan = FieldPlan.get();
        FieldTerrain t = new FieldTerrain(plan);
        FieldTerrain.Column c = new FieldTerrain.Column();
        for (FieldPlan.Site s : plan.sites) {
            FieldTerrain.Plot own = null;
            for (FieldTerrain.Plot p : t.plots()) if (p.id().equals(s.id())) own = p;
            double fl = own == null ? 12 : own.flat();
            double need = own == null ? 15 : own.flat() + 8;
            t.sample((int) Math.floor(s.x()), (int) Math.floor(s.z()), c);
            boolean coastOk = c.land() && c.coast >= need;
            boolean flatOk = own == null || own.kind().equals("tree") || flat(t, s.x(), s.z(), fl, c);
            if (coastOk && flatOk) continue;
            FieldPlan.Island is = plan.island(s.island());
            double ox = s.x() - is.x();
            double oz = s.z() - is.z();
            double ol = Math.max(1, Math.hypot(ox, oz));
            double best = 1e9;
            String found = "none";
            for (int dist = 4; dist <= 160; dist += 4) {
                for (int k = 0; k < 24; k++) {
                    double a = Math.PI * 2 * k / 24;
                    double x = s.x() + Math.cos(a) * dist;
                    double z = s.z() + Math.sin(a) * dist;
                    double outward = (Math.cos(a) * ox + Math.sin(a) * oz) / ol;
                    double score = dist + Math.max(0, outward) * dist * 0.8;
                    if (score >= best) continue;
                    t.sample((int) Math.floor(x), (int) Math.floor(z), c);
                    if (!c.land() || c.coast < need + 4 || c.island == null || !c.island.id().equals(s.island())) continue;
                    boolean good = true;
                    for (double rr : new double[] {fl * 0.4, fl * 0.8, fl + 4}) {
                        for (int i = 0; i < 16 && good; i++) {
                            double b = Math.PI * 2 * i / 16;
                            t.sample((int) Math.floor(x + Math.cos(b) * rr), (int) Math.floor(z + Math.sin(b) * rr), c);
                            good = c.land() && !c.hasWater() && (c.flags & FieldTerrain.RIVER) == 0 && c.coast >= 6;
                        }
                    }
                    for (FieldPlan.Site o : plan.sites) {
                        if (!good) break;
                        if (o == s || !o.island().equals(s.island())) continue;
                        double or = o.kind().equals("zone") ? 22 : Math.max(10, o.r());
                        for (FieldTerrain.Plot p : t.plots()) if (p.id().equals(o.id())) or = Math.max(or, p.blend() - fl * 0.2);
                        good = Math.hypot(o.x() - x, o.z() - z) >= fl * 0.8 + or + 2;
                    }
                    if (!good) continue;
                    best = score;
                    found = Math.round(x) + " " + Math.round(z) + " (moved " + dist + ")";
                }
            }
            System.out.println("FIT " + s.id() + " " + (coastOk ? "" : "coast ") + (flatOk ? "" : "flat ") + "-> " + found);
        }
    }
}
