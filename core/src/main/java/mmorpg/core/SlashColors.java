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
 * <li>몸통과 날 끝이 가까운 색이면 날 끝을 희게 ({@link #edgeOn} — 금빛 직업이 황금 칼을 들어도 날이 보이게)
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
     * @param edge 든 무기의 날 끝 색 그대로 — 평타 강화 모습이 몸통 색을 바꿔도 날 끝에 씀 (색이 없는 무기면 null)
     * @param job  몸통이 2차 직업 색인지
     */
    public record Tint(double[] body, double[] core, double[] edge, boolean job) {}

    private static final Obj CFG = Rules.get().root().objOrNull("SLASH_COLOR");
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

    private static Obj weapon(String concept) {
        return enabled() && concept != null ? CFG.obj("weapons").objOrNull(concept) : null;
    }

    /** 이 무기 컨셉의 몸통 색 (2차 전직 전 — 없으면 null) */
    public static double[] glow(String concept) {
        Obj w = weapon(concept);
        return w == null ? null : rgb(w, "glow");
    }

    /** 이 무기 컨셉의 날 끝 색 (2차 직업 · 평타 강화 모습 — 없으면 null) */
    public static double[] edge(String concept) {
        Obj w = weapon(concept);
        return w == null ? null : rgb(w, "edge");
    }

    /**
     * 몸통 body 위에 그릴 날 끝: edge 그대로, 두 색이 near 보다 가까우면 nearWhite 만큼부터 near 보다 떨어질 때까지 희게 (날이 몸통에 묻히지 않게). 몸통이 흰빛이라 희게 해도
     * 떨어지지 않으면 (명경지수) 그 가운데 가장 떨어진 색
     */
    public static double[] edgeOn(double[] body, double[] edge) {
        double near = CFG.num("near");
        double[] best = edge;
        double far = distance(body, edge);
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

    private static double distance(double[] a, double[] b) {
        double d = 0;
        for (int i = 0; i < 3; i++) d += (a[i] - b[i]) * (a[i] - b[i]);
        return Math.sqrt(d);
    }

    /** 무기 컨셉 concept (없으면 null) 를 든 직업 job (id — 없으면 null) 의 평타 색. 정할 색이 없으면 null (무기 종류의 색 그대로) */
    public static Tint of(String concept, String job) {
        if (!enabled()) return null;
        double[] j = job(job);
        return TINTS.computeIfAbsent(concept + "|" + (j == null ? "" : job), k -> Optional.ofNullable(make(concept, j))).orElse(null);
    }

    private static Tint make(String concept, double[] job) {
        double[] edge = edge(concept);
        if (job != null) return new Tint(job, edge == null ? whiten(job, CFG.num("white")) : edgeOn(job, edge), edge, true);
        double[] glow = glow(concept);
        if (glow == null) return null;
        Obj own = WeaponConcepts.slash(concept);
        double[] core = own == null ? null : rgb(own, "core");
        return new Tint(glow, core == null ? whiten(glow, CFG.num("white")) : core, edge, false);
    }

    /**
     * 무기 w 의 평타 모양 (Weapons.slashStyle — 무기 모양 · 종류) 에 {@link #of} 의 색을 입힌 것: glow 몸통 · core 날 끝 · edge 무기 색 (있으면),
     * 2차 직업이면 등급 기운 (aura) 도 직업 색. 색이 없으면 모양 그대로 (모양이 없는 종류 — 활 · 완드 — 는 null)
     */
    public static Obj style(Weapon w, String job) {
        String key = w.look() != null ? w.look() : w.type();
        Obj base = Weapons.slashStyle(key);
        Tint t = base == null ? null : of(w.concept(), job);
        if (t == null) return base;
        return STYLES.computeIfAbsent(key + "|" + w.concept() + "|" + (t.job() ? job : ""), k -> {
            Map<String, Object> m = new LinkedHashMap<>();
            for (String b : base.keys()) m.put(b, base.get(b));
            m.put("glow", list(t.body()));
            m.put("core", list(t.core()));
            if (t.edge() != null) m.put("edge", list(t.edge()));
            if (t.job() && m.containsKey("aura")) m.put("aura", list(t.body()));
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
