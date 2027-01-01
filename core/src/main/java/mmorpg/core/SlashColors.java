package mmorpg.core;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 평타 색 (2027-01-01 — rules_more.json {@code SLASH_COLOR}, 자바 전용: 순수 규칙에는 없음 · {@link #enabled()} false).
 *
 * <p>사용자: "직업 평타색도 2차 전직으로 각성이나 반전의 컨셉 색에 맞게 수정해줘" · "아니면 착용한 무기에 따라 색이 비뀌게" → 카드 "섞기".
 *
 * <ul>
 * <li>2차 직업: 몸통 = 직업 색 (jobs) · 날 끝 = 든 무기의 색 (weapons.edge)
 * <li>2차 전직 전 (직업 없음 · 1차): 몸통 = 든 무기의 색 (weapons.glow) · 날 끝 = 그 색을 희게 (white — 컨셉의 slash 에 core 가 있으면 그것)
 * <li>몸통과 날 끝이 가까운 색이면 무기의 본색이나 흰 날로 ({@link #edgeOn} — 금빛 직업이 황금 칼을 들어도 날이 보이게)
 * <li>무기 스킨을 꼈으면 무기 색 = 보이는 스킨의 색 ({@link #skin} — 손에 보이는 무기와 날 끝이 다른 색이 되지 않게)
 * </ul>
 * 색만 정함 — 모양 · 크기는 무기 종류 그대로 ({@link Weapons#slashStyle}). 예전에는 무기 종류마다 한 색 (칼은 누구나 하늘색).
 */
public final class SlashColors {
    private SlashColors() {}

    /**
     * 평타 한 번의 색 (RGB 0 ~ 1)
     *
     * @param body 몸통 (참격 띠 · 빛줄기 · 마법진 · 땅 충격)
     * @param core 날 끝 (칼날의 밝은 줄 · 빛줄기의 심지)
     * @param arm  든 무기의 색 — 평타 강화 모습이 몸통 색을 바꿔도 날 끝에 씀 (색이 없는 무기면 null)
     * @param job  몸통이 2차 직업 색인지
     */
    public record Tint(double[] body, double[] core, Paint arm, boolean job) {}

    /**
     * 무기 (컨셉 · 스킨) 하나의 색
     *
     * @param key  컨셉 이름 · "skin:" + 스킨 이름
     * @param glow 몸통 (2차 전직 전)
     * @param edge 날 끝 (몸통이 직업 색 · 평타 강화 모습일 때)
     * @param core 날 끝 (몸통이 이 무기 색일 때)
     */
    public record Paint(String key, double[] glow, double[] edge, double[] core) {}

    private static final Obj CFG = Rules.get().root().objOrNull("SLASH_COLOR");
    private static final Map<String, Optional<Paint>> PAINTS = new ConcurrentHashMap<>();
    private static final Map<String, Optional<Tint>> TINTS = new ConcurrentHashMap<>();
    private static final Map<String, Obj> STYLES = new ConcurrentHashMap<>();

    /** 평타 색 규칙을 쓰는지 (끄면 예전대로 무기 종류의 색) */
    public static boolean enabled() {
        return CFG != null && CFG.truthy("enabled");
    }

    /** 색이 있는 2차 직업 (시험) */
    public static Set<String> jobs() {
        return enabled() ? CFG.obj("jobs").keys() : Set.of();
    }

    /** 색이 있는 무기 컨셉 (시험) */
    public static Set<String> weapons() {
        return enabled() ? CFG.obj("weapons").keys() : Set.of();
    }

    /** 이 직업의 몸통 색 (2차 직업만 — 직업 없음 · 1차면 null) */
    public static double[] job(String id) {
        return enabled() && id != null ? rgb(CFG.obj("jobs"), id) : null;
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
            return Optional.of(new Paint(k, glow, rgb(w, "edge"), core == null ? whiten(glow, CFG.num("white")) : core));
        }).orElse(null);
    }

    /**
     * 무기 스킨의 색: 예전 등급 디자인 스킨 (classic_&lt;종류&gt;_&lt;등급&gt;) 은 그 그림의 색 — 보통 ~ 고귀는 classic 표의 컨셉 (쇠 · 푸른 강철 · 황금), 영웅 · 초월은 그 무기의 모양 색
     * (LOOK → SLASH — 그람 · 발뭉 …), 나머지는 스킨의 목록 색 color (0 ~ 1)
     */
    public static Paint skin(String id, double[] color) {
        if (!enabled() || id == null) return null;
        return PAINTS.computeIfAbsent("skin:" + id, k -> {
            double[] glow = color;
            double[] core = null;
            String[] p = id.split("_");
            if (p.length == 3 && p[0].equals("classic")) {
                Paint same = weapon(CFG.obj("classic").strOrNull(p[2]));
                if (same != null) return Optional.of(new Paint(k, same.glow(), same.edge(), same.core()));
                Obj look = Rules.get().obj("LOOK").objOrNull(p[1] + "_" + p[2]);
                Obj style = look == null ? null : Weapons.slashStyle(look.strOrNull("slash"));
                if (style != null && style.has("glow")) {
                    glow = rgb(style, "glow");
                    core = rgb(style, "core");
                }
            }
            if (glow == null) return Optional.empty();
            double top = Math.max(0.01, Math.max(glow[0], Math.max(glow[1], glow[2])));
            double[] edge = whiten(new double[] {glow[0] / top, glow[1] / top, glow[2] / top}, 0.25);
            return Optional.of(new Paint(k, glow, edge, core == null ? whiten(glow, CFG.num("white")) : core));
        }).orElse(null);
    }

    /** 이 무기 컨셉의 몸통 색 (2차 전직 전 — 없으면 null) */
    public static double[] glow(String concept) {
        Paint p = weapon(concept);
        return p == null ? null : p.glow();
    }

    /** 이 무기 컨셉의 날 끝 색 (2차 직업 · 평타 강화 모습 — 없으면 null) */
    public static double[] edge(String concept) {
        Paint p = weapon(concept);
        return p == null ? null : p.edge();
    }

    /**
     * 몸통 body 위에 그릴 날 끝: 무기의 날 끝 색 edge 그대로. 두 색이 near 보다 가까우면 (날이 몸통에 묻힘) — 무기의 본색 glow 가 몸통과 다른 빛깔 (색상각 hue 도 넘게 ·
     * 밝기 bright 이상) 이면 그 색 (금빛 소드마스터 + 레바테인 = 붉은 날), 아니면 nearWhite 만큼부터 near 보다 떨어질 때까지 희게 (소드마스터 + 황금 = 흰 날). 몸통이
     * 흰빛이라 희게 해도 떨어지지 않으면 (명경지수) 그 가운데 가장 떨어진 색
     */
    public static double[] edgeOn(double[] body, Paint arm) {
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

    /** 무기 컨셉 concept (없으면 null) 를 든 직업 job (id — 없으면 null) 의 평타 색. 정할 색이 없으면 null (무기 종류의 색 그대로) */
    public static Tint of(String concept, String job) {
        return mix(weapon(concept), job);
    }

    /** 같은 것 — 무기 색 p ({@link #weapon} · {@link #skin} — 없으면 null) */
    public static Tint mix(Paint p, String job) {
        double[] j = job(job);
        if (p == null && j == null) return null;
        return TINTS.computeIfAbsent((p == null ? "" : p.key()) + "|" + (j == null ? "" : job), k -> Optional.of(make(p, j))).orElse(null);
    }

    private static Tint make(Paint p, double[] job) {
        if (job == null) return new Tint(p.glow(), p.core(), p, false);
        return p == null ? new Tint(job, whiten(job, CFG.num("white")), null, true) : new Tint(job, edgeOn(job, p), p, true);
    }

    /**
     * 무기 w 의 평타 모양 (Weapons.slashStyle — 무기 모양 · 종류) 에 {@link #mix} 의 색을 입힌 것: glow 몸통 · core 날 끝,
     * 2차 직업이면 등급 기운 (aura) 도 직업 색. 색이 없으면 모양 그대로 (모양이 없는 종류 — 활 · 완드 — 는 null)
     */
    public static Obj style(Weapon w, String job) {
        return style(w, weapon(w.concept()), job);
    }

    /** 같은 것 — 무기 색 p (스킨을 꼈으면 스킨의 색) */
    public static Obj style(Weapon w, Paint p, String job) {
        String key = w.look() != null ? w.look() : w.type();
        Obj base = Weapons.slashStyle(key);
        Tint t = base == null ? null : mix(p, job);
        if (t == null) return base;
        return STYLES.computeIfAbsent(key + "|" + (p == null ? "" : p.key()) + "|" + (t.job() ? job : ""), k -> {
            Map<String, Object> m = new LinkedHashMap<>();
            for (String b : base.keys()) m.put(b, base.get(b));
            m.put("glow", list(t.body()));
            m.put("core", list(t.core()));
            if (t.job() && m.containsKey("aura")) m.put("aura", list(t.body()));
            return new Obj(Collections.unmodifiableMap(m), "SLASH_COLOR." + k);
        });
    }

    /** 몸통 색만 body 로 바꾼 평타의 날 끝 (평타 강화 모습 — 무기 색이 없으면 null) */
    public static double[] edgeFor(Tint t, double[] body) {
        return t == null || t.arm() == null ? null : edgeOn(body, t.arm());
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
