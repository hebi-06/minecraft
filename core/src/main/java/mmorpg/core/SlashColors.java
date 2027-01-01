package mmorpg.core;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 평타 색 = 든 무기의 색 (2027-01-01 — rules_more.json {@code SLASH_COLOR}, 자바 전용: 순수 규칙에는 없음 · {@link #enabled()} false).
 *
 * <p>사용자: "아니면 착용한 무기에 따라 색이 비뀌게" → 직업 색과 섞은 판 (몸통 직업 색 · 날 끝 무기 색) 을 보고 "그냥 무기 색에 따라서 바뀌게 해야겠다". 직업은 색을 바꾸지 않음.
 *
 * <ul>
 * <li>몸통 = 든 무기의 색 (weapons.glow) · 날 끝 = 그 색을 희게 (white — 컨셉의 slash 에 core 가 있으면 그것)
 * <li>무기 스킨을 꼈으면 무기 색 = 보이는 스킨의 색 ({@link #skin} — 손에 보이는 무기와 참격이 다른 색이 되지 않게)
 * <li>평타 강화 모습 (SwingLook) 이 몸통 색을 바꾸는 동안에도 날 끝은 무기의 색 ({@link #edgeOn} — 몸통에 묻히는 색이면 무기의 본색이나 흰 날로)
 * </ul>
 * 색만 정함 — 모양 · 크기는 무기 종류 그대로 ({@link Weapons#slashStyle}). 예전에는 무기 종류마다 한 색 (칼은 누구나 하늘색).
 */
public final class SlashColors {
    private SlashColors() {}

    /**
     * 무기 (컨셉 · 스킨) 하나의 색 (RGB 0 ~ 1)
     *
     * @param key  컨셉 이름 · "skin:" + 스킨 이름
     * @param glow 몸통 (참격 띠 · 빛줄기 · 마법진 · 땅 충격)
     * @param core 날 끝 (칼날의 밝은 줄 · 빛줄기의 심지)
     * @param edge 평타 강화 모습이 몸통 색을 바꿨을 때의 날 끝 ({@link #edgeOn} 이 씀)
     */
    public record Paint(String key, double[] glow, double[] core, double[] edge) {}

    private static final Obj CFG = Rules.get().root().objOrNull("SLASH_COLOR");
    private static final Map<String, Optional<Paint>> PAINTS = new ConcurrentHashMap<>();
    private static final Map<String, Obj> STYLES = new ConcurrentHashMap<>();

    /** 평타 색 규칙을 쓰는지 (끄면 예전대로 무기 종류의 색) */
    public static boolean enabled() {
        return CFG != null && CFG.truthy("enabled");
    }

    /** 색이 있는 무기 컨셉 (시험) */
    public static Set<String> weapons() {
        return enabled() ? CFG.obj("weapons").keys() : Set.of();
    }

    /** 이 무기 컨셉의 색 (예전 조합 무기 = null · 색이 없는 컨셉이면 null) */
    public static Paint weapon(String concept) {
        if (!enabled() || concept == null) return null;
        return PAINTS.computeIfAbsent(concept, k -> {
            Obj w = CFG.obj("weapons").objOrNull(k);
            if (w == null) return Optional.empty();
            double[] glow = rgb(w, "glow");
            Obj own = WeaponConcepts.slash(k);
            double[] core = own == null ? null : rgb(own, "core");
            return Optional.of(new Paint(k, glow, core == null ? whiten(glow, CFG.num("white")) : core, rgb(w, "edge")));
        }).orElse(null);
    }

    /**
     * 무기 스킨의 색: 예전 등급 디자인 스킨 (classic_&lt;종류&gt;_&lt;등급&gt;) 은 그 그림의 색 — 보통 ~ 고귀는 classic 표의 컨셉 (쇠 · 푸른 강철 · 황금), 영웅 · 초월은 그 무기의 모양 색
     * (LOOK → SLASH — 그람 · 발뭉 …), 나머지는 스킨의 목록 색 color (0 ~ 1)
     */
    public static Paint skin(String id, double[] color) {
        if (!enabled() || id == null) return null;
        String key = "skin:" + id;
        Optional<Paint> p = PAINTS.get(key);
        if (p == null) PAINTS.put(key, p = Optional.ofNullable(skinPaint(key, id, color))); // computeIfAbsent 안에서는 weapon() 이 같은 표를 고칠 수 없음
        return p.orElse(null);
    }

    private static Paint skinPaint(String key, String id, double[] color) {
        double[] glow = color;
        double[] core = null;
        String[] p = id.split("_");
        if (p.length == 3 && p[0].equals("classic")) {
            Paint same = weapon(CFG.obj("classic").strOrNull(p[2]));
            if (same != null) return new Paint(key, same.glow(), same.core(), same.edge());
            Obj look = Rules.get().obj("LOOK").objOrNull(p[1] + "_" + p[2]);
            Obj style = look == null ? null : Weapons.slashStyle(look.strOrNull("slash"));
            if (style != null && style.has("glow")) {
                glow = rgb(style, "glow");
                core = rgb(style, "core");
            }
        }
        if (glow == null) return null;
        double top = Math.max(0.01, Math.max(glow[0], Math.max(glow[1], glow[2])));
        double[] edge = whiten(new double[] {glow[0] / top, glow[1] / top, glow[2] / top}, 0.25);
        return new Paint(key, glow, core == null ? whiten(glow, CFG.num("white")) : core, edge);
    }

    /**
     * 무기 색이 아닌 몸통 body (평타 강화 모습의 색) 위에 그릴 날 끝: 무기의 날 끝 색 edge 그대로 (무기 색 arm 이 없으면 null). 두 색이 near 보다 가까우면 (날이 몸통에
     * 묻힘) — 무기의 본색 glow 가 몸통과 다른 빛깔 (색상각 hue 도 넘게 · 밝기 bright 이상) 이면 그 색, 아니면 nearWhite 만큼부터 near 보다 떨어질 때까지 희게.
     * 몸통이 흰빛이라 희게 해도 떨어지지 않으면 (명경지수) 그 가운데 가장 떨어진 색
     */
    public static double[] edgeOn(double[] body, Paint arm) {
        if (arm == null) return null;
        double near = CFG.num("near");
        double[] edge = arm.edge();
        double far = distance(body, edge);
        if (far >= near) return edge;
        double[] deep = arm.glow();
        double turn = Math.abs(hue(body) - hue(deep));
        if (distance(body, deep) >= near && Math.min(turn, 360 - turn) > CFG.num("hue") && Math.max(deep[0], Math.max(deep[1], deep[2])) >= CFG.num("bright")) return deep;
        double[] best = edge;
        for (double t = CFG.num("nearWhite"); far < near && t < 0.95; t += 0.1) {
            double[] c = whiten(edge, t);
            double d = distance(body, c);
            if (d > far) {
                best = c;
                far = d;
            }
        }
        return best;
    }

    /** 색상각 (0 ~ 360 — 회색은 0) */
    private static double hue(double[] c) {
        double max = Math.max(c[0], Math.max(c[1], c[2]));
        double d = max - Math.min(c[0], Math.min(c[1], c[2]));
        if (d < 1e-6) return 0;
        double h = max == c[0] ? (c[1] - c[2]) / d : max == c[1] ? 2 + (c[2] - c[0]) / d : 4 + (c[0] - c[1]) / d;
        return (h * 60 + 360) % 360;
    }

    private static double distance(double[] a, double[] b) {
        double d = 0;
        for (int i = 0; i < 3; i++) d += (a[i] - b[i]) * (a[i] - b[i]);
        return Math.sqrt(d);
    }

    /** 무기 w 의 평타 모양 (Weapons.slashStyle — 무기 모양 · 종류) 에 그 무기의 색을 입힌 것 ({@link #style(Weapon, Paint)}) */
    public static Obj style(Weapon w) {
        return style(w, weapon(w.concept()));
    }

    /** 같은 것 — 색 p (스킨을 꼈으면 스킨의 색): glow 몸통 · core 날 끝. 색이 없으면 모양 그대로 (모양이 없는 종류 — 활 · 완드 — 는 null) */
    public static Obj style(Weapon w, Paint p) {
        String key = w.look() != null ? w.look() : w.type();
        Obj base = Weapons.slashStyle(key);
        if (base == null || p == null) return base;
        return STYLES.computeIfAbsent(key + "|" + p.key(), k -> {
            Map<String, Object> m = new LinkedHashMap<>();
            for (String b : base.keys()) m.put(b, base.get(b));
            m.put("glow", list(p.glow()));
            m.put("core", list(p.core()));
            return new Obj(Collections.unmodifiableMap(m), "SLASH_COLOR." + k);
        });
    }

    /** 색 c 를 흰색 쪽으로 t (0 ~ 1) 만큼 */
    public static double[] whiten(double[] c, double t) {
        return new double[] {c[0] + (1 - c[0]) * t, c[1] + (1 - c[1]) * t, c[2] + (1 - c[2]) * t};
    }

    private static double[] rgb(Obj o, String key) {
        List<Object> l = o.has(key) ? o.list(key) : null;
        if (l == null || l.size() < 3) return null;
        double[] c = new double[3];
        for (int i = 0; i < 3; i++) c[i] = Math.max(0, Math.min(1, ((Number) l.get(i)).doubleValue()));
        return c;
    }

    private static List<Object> list(double[] c) {
        return List.of(c[0], c[1], c[2]);
    }
}
