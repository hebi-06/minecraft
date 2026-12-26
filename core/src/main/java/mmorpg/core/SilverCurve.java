package mmorpg.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 2026-12-26 실버 단위 곡선 ({@link SilverScale}) 의 셈만 — 규칙을 읽는 중 ({@link Rules} applySilverScale) 에도 쓰므로 규칙에 기대지 않음.
 */
final class SilverCurve {
    private SilverCurve() {}

    /** [[레벨, 배율], …] (레벨 순서 — 배율 0 이하인 점은 버림) */
    static double[][] points(Object raw) {
        if (!(raw instanceof List<?> l)) return new double[0][];
        List<double[]> out = new ArrayList<>();
        for (Object o : l) {
            if (!(o instanceof List<?> p) || p.size() < 2 || !(p.get(0) instanceof Number a) || !(p.get(1) instanceof Number b)) continue;
            if (b.doubleValue() > 0) out.add(new double[] {a.doubleValue(), b.doubleValue()});
        }
        out.sort((x, y) -> Double.compare(x[0], y[0]));
        return out.toArray(new double[0][]);
    }

    /** 점 사이를 로그로 이은 값 (첫 점 아래 = 첫 점 값 · 끝 점 위 = 끝 점 값 · 점이 없으면 1) */
    static double curve(double[][] pts, double level) {
        if (pts.length == 0 || Double.isNaN(level)) return 1;
        if (level <= pts[0][0]) return pts[0][1];
        for (int i = 1; i < pts.length; i++) {
            if (level <= pts[i][0]) {
                double[] a = pts[i - 1];
                double[] b = pts[i];
                double t = (level - a[0]) / Math.max(1e-9, b[0] - a[0]);
                return Math.exp(Math.log(a[1]) + (Math.log(b[1]) - Math.log(a[1])) * t);
            }
        }
        return pts[pts.length - 1][1];
    }

    /** 실버 숫자를 둥글게: 1,000 아래는 정수 (0 이 아니면 1 이상), 1,000 부터는 유효 숫자 셋 (58,880 → 58,900 · 300,032 → 300,000) */
    static long round(double v) {
        if (!(v > 0)) return 0;
        if (v < 1000) return Math.max(1, Math.round(v));
        double unit = Math.pow(10, Math.floor(Math.log10(v)) - 2);
        return Math.round(Math.round(v / unit) * unit);
    }
}
