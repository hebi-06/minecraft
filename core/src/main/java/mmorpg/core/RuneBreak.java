package mmorpg.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 룬 돌파 (8단계 — 애드온에는 없는 자바 판 기능): 같은 룬 (계열 · 등급) 둘을 합치면 남는 룬의 돌파 단계 = 남는 룬 + 재료 + 1 ({@link #max()} 까지).
 * 1돌마다 계수 +{@link #perLevel()}: 피해는 위력 P × {@link #coef(int)}, 회복 · 보호막은 룬 정의의 scaleKeys × coef ({@link #def}).
 * 초월 룬은 {@link #tiers()} (3 · 6) 에 이르면 그 단계의 값으로 바뀌고 ({@link #changes}) 연출 단계 ({@link #fxTier}) 도 바뀜 — 0~2돌은 화면 색 연출 없음.
 * 데이터는 {@code /mmorpg/rune_break.json}. 순수 계산 (서버 · 클라이언트 · 코어 시험이 같이 씀).
 */
public final class RuneBreak {
    private RuneBreak() {}

    public static final String RESOURCE = "/mmorpg/rune_break.json";
    /** 돌파 별 (이룬 단계 · 남은 단계) */
    public static final String STAR = "★";
    public static final String STAR_EMPTY = "☆";
    /** 설명 한 줄의 최대 글자 수 (넘으면 " · " 에서 나눔) */
    private static final int LINE_MAX = 30;

    /**
     * 초월 룬 한 단계의 바뀌는 값 하나: 룬 정의의 key 를 to 로. 글자 (text — 없으면 줄 없음) 의 {from} · {to} = 앞 단계 값 · 바뀐 값 ÷ div
     * (틱 → 초는 20, 비율 → % 는 0.01). base = 룬 정의에 없는 값을 새로 붙일 때의 원래 값 (예: 기절 0 → 1초 · 연쇄 1 → 2명 — 없으면 null)
     */
    public record Change(String key, double to, double div, String text, Double base) {}

    /**
     * 연출 단계 (at 돌부터): 이름 · 풀이, 하늘빛 시간 배율 (skyTicks) · 하늘빛 거리 배율 (skyDist — 작을수록 짙음), 번쩍임 더 머묾 (flashHold 초) ·
     * 걷힘 배율 (flashOut), 화면 테두리 빛 (edge 0 ~ 1), 쓸 때 금빛 각성 연출 (awaken)
     */
    public record Fx(int at, String name, String text, double skyTicks, double skyDist, double flashHold, double flashOut, double edge, boolean awaken) {}

    /**
     * 초월 룬 하나의 단계 효과 (extra — 하나씩): type echo = at 돌부터, 룬이 나가고 after 틱 뒤 그 룬 효과가 한 번 더 나감 (지금 겨눈 곳 · 위력 × mult,
     * 룬 정의에 set 을 덮음 — 예고를 짧게). text 의 {mult} = mult × 100.
     * type finale (0.16.0 한정 초월 룬 — 사용자 요청 '6돌파하면 멋있는 연출 하나 더') = at 돌부터 그 룬 효과가 마지막에 전용 연출을 더함 (피해 없음 — mult · after 0,
     * 룬 효과가 {@link #extraFor} 로 봄)
     */
    public record Extra(int at, String type, double mult, int after, Map<String, Object> set, String text) {}

    /**
     * 2026-12-28 돌파 다양화 (사용자 "룬 돌파 한 애들이 너무 똑같은 패턴으로 쎄지고 있다 … 다양하게 쎄지게" — 카드: 룬마다 고유 돌파 · 영웅 · 초월 · 한정 ·
     * 6돌은 모양이 바뀌는 각성): 단계 (3 · 6돌) 의 모듈 하나. type = 하는 일 (서버 RuneAwaken), share = 그 단계 총 피해 중 이 모듈의 몫 (0 = 유틸 —
     * 돌파 보상, 피해 값에 셈하지 않음), at = 언제 (hit 맞을 때마다 · cast 쓸 때 · first 처음 맞힌 뒤 · end 룬이 끝날 때), delay = 그 뒤 틱, o = 나머지 값
     */
    public record Mod(String type, double share, String at, int delay, Obj o) {
        /** 맞을 때마다 (본 피해에 비례 — 화상 · 출혈 · 낙인 · 잔상 · 벼락, 유틸은 기절 · 둔화 …) */
        public boolean onHit() {
            return "hit".equals(at);
        }

        /** 한 적이 이 모듈에게 맞는 수 (맞을 때마다 비례하는 모듈은 1 — 피해는 본 타격에 비례) */
        public int hits() {
            return switch (type) {
                case "rain" -> Math.max(1, (int) o.numOr("count", 1));
                case "nova" -> Math.max(1, (int) o.numOr("waves", 1));
                case "orbit", "field" -> Math.max(1, (int) Math.floor(o.numOr("ticks", 20) / Math.max(1, o.numOr("every", 20))));
                case "cross", "clone" -> 2 * Math.max(1, (int) o.numOr("count", 1));
                default -> 1;
            };
        }
    }

    /** 단계 하나 (3 · 6돌): 이름 (「잔불」) · 풀이 · 모듈 */
    public record Tier(int at, String name, String text, List<Mod> mods) {}

    /** 룬 효과 fn 하나의 돌파: 그림 묶음 theme (서버 그림), 피해 성장 grow (단계 → 원래 피해 값의 배수 — 예전 범위 · 타수 · 마무리 강화를 갈음), 단계 */
    public record Awaken(String fn, String theme, Map<Integer, Double> grow, Map<Integer, Tier> tiers) {}

    private record Data(int max, double perLevel, List<String> scaleKeys, double grindPerLevel, List<Integer> tiers, Map<Integer, Fx> fx,
            Map<String, Map<Integer, List<Change>>> transcend, Map<String, Map<Integer, List<Change>>> family, Map<String, Extra> extras,
            Map<String, Awaken> awaken) {}

    private static final Data DATA = load();

    // ------------------------------------------------------------------ 데이터

    /** 가장 높은 돌파 단계 (6) */
    public static int max() {
        return DATA.max();
    }

    /** 1돌마다 계수 (0.1 = +10%) */
    public static double perLevel() {
        return DATA.perLevel();
    }

    /** 초월 룬이 바뀌는 단계 (3 · 6, 오름차순) */
    public static List<Integer> tiers() {
        return DATA.tiers();
    }

    /** 계수를 곱하는 룬 정의 값 (회복 · 보호막) */
    public static List<String> scaleKeys() {
        return DATA.scaleKeys();
    }

    /** 단계를 0 ~ max 로 */
    public static int clamp(int level) {
        return Math.max(0, Math.min(DATA.max(), level));
    }

    /** 계수: 1 + perLevel × 단계 (6돌 = 1.6) */
    public static double coef(int level) {
        return 1 + DATA.perLevel() * clamp(level);
    }

    /** 합칠 수 있는지: 남는 룬 target 돌 + 재료 material 돌 + 1 ≤ max */
    public static boolean canMerge(int target, int material) {
        return target >= 0 && material >= 0 && target + material + 1 <= DATA.max();
    }

    /** 합친 단계 (target + material + 1, max 까지) */
    public static int merged(int target, int material) {
        return clamp(Math.max(0, target) + Math.max(0, material) + 1);
    }

    /** 돌파한 룬을 갈면 나오는 조각: 룬 하나 값 × (1 + 단계 — 들어간 룬 수만큼) */
    public static double grindValue(Runes.Rune r, int level) {
        return Runes.grindValue(r) * (1 + DATA.grindPerLevel() * clamp(level));
    }

    /** 초월 룬이고 단계별 강화가 있는지 */
    public static boolean tiered(Runes.Rune r) {
        return r != null && "transcend".equals(r.grade()) && DATA.transcend().containsKey(r.def().strOrNull("fn"));
    }

    /** 단계별 강화가 있는 룬 효과 (fn) */
    public static List<String> tieredFns() {
        return List.copyOf(DATA.transcend().keySet());
    }

    /** 룬 효과 fn 의 tier 돌 강화 (없으면 빈 목록 — 계열의 덮어쓰기 전: 룬 하나는 {@link #changes(Runes.Rune, int)}) */
    public static List<Change> changes(String fn, int tier) {
        Map<Integer, List<Change>> m = DATA.transcend().get(fn);
        List<Change> l = m == null ? null : m.get(tier);
        return l == null ? List.of() : l;
    }

    /**
     * 이 룬의 tier 돌 강화: fn 의 것에 계열의 덮어쓰기 (rune_break.json transcendFamily — 2026-11-28 사용자 "너가 말한대로 하자": 같은 fn 을 쓰는 새 룬의
     * 단계 값이 옛 룬과 다를 때 — 쿨 32초 &lt; 초월 기준 36초인 이모탈 오스 · 버서커의 지키는 유틸 × 쿨 ÷ 기준). 같은 key 는 그 자리에서 덮고, 없는 key 는 뒤에 붙음
     */
    public static List<Change> changes(Runes.Rune r, int tier) {
        if (r == null) return List.of();
        List<Change> base = changes(r.def().strOrNull("fn"), tier);
        Map<Integer, List<Change>> fam = DATA.family().get(r.family());
        List<Change> over = fam == null ? null : fam.get(tier);
        if (over == null || over.isEmpty()) return base;
        Map<String, Change> byKey = new LinkedHashMap<>();
        for (Change c : base) byKey.put(c.key(), c);
        for (Change c : over) byKey.put(c.key(), c);
        return List.copyOf(byKey.values());
    }

    /** 단계 값을 덮어쓰는 계열 (transcendFamily) */
    public static List<String> familyOverrides() {
        return List.copyOf(DATA.family().keySet());
    }

    /** 룬 효과 fn 의 단계 효과 (없으면 null) */
    public static Extra extra(String fn) {
        return DATA.extras().get(fn);
    }

    /** 이 룬 · 단계에서 켜진 단계 효과 (초월이고 at 돌 이상 — 아니면 null) */
    public static Extra extraFor(Runes.Rune r, int level) {
        if (!tiered(r)) return null;
        Extra e = DATA.extras().get(r.def().str("fn"));
        return e != null && clamp(level) >= e.at() ? e : null;
    }

    /** 단계 효과 글자 ("검이 한 번 더 떨어짐 (… 위력 60%)") */
    public static String extraText(Extra e) {
        return e.text().replace("{mult}", Js.str(Math.round(e.mult() * 100)));
    }

    /** 한 번 더 (echo) 나갈 때의 룬 정의: 그 단계의 정의 + set */
    public static Obj echoDef(Runes.Rune r, int level) {
        Obj d = def(r, level);
        Extra e = extraFor(r, level);
        if (e == null || e.set().isEmpty()) return d;
        Map<String, Object> m = new LinkedHashMap<>();
        for (String k : d.keys()) m.put(k, d.get(k));
        m.putAll(e.set());
        return new Obj(Collections.unmodifiableMap(m), "RUNES." + r.family() + "." + r.grade() + "@" + clamp(level) + "+echo");
    }

    /** 이 단계의 연출 단계 (이른 tiers 중 가장 높은 것 — 없으면 0) */
    public static int fxTier(int level) {
        int t = 0;
        for (int at : DATA.tiers()) if (level >= at) t = at;
        return t;
    }

    /** 연출 단계 at 의 설정 (0 이나 없는 단계면 null) */
    public static Fx fx(int at) {
        return DATA.fx().get(at);
    }

    // ------------------------------------------------------------------ 단계별 룬

    /**
     * 돌파 단계의 룬 정의: 원래 정의 + (초월) 이른 단계의 강화 값 + 회복 · 보호막 × 계수. 0돌이면 원래 정의 그대로
     */
    public static Obj def(Runes.Rune r, int level) {
        return def(r, level, true);
    }

    /**
     * 같은 것 — split 이면 (쓸 때) 돌파 모듈의 몫 (share) 만큼 본 피해 값을 덜어냄 (모듈이 그만큼 따로 넣음 — 총 피해 = {@link #total} 그대로).
     * 순서: 원래 정의 → 피해 성장 grow (피해 값 × 배수) → 초월 단계 값 (그 값으로 — 한정 룬 6돌의 피해 값은 성장 위에 덮음) → 회복 · 보호막 × 계수 → 나눔
     */
    private static Obj def(Runes.Rune r, int level, boolean split) {
        int lv = clamp(level);
        Obj base = r.def();
        if (lv == 0) return base;
        Map<String, Object> m = new LinkedHashMap<>();
        for (String k : base.keys()) m.put(k, base.get(k));
        Awaken aw = awakenOf(r);
        double g = aw == null ? 1 : growAt(aw, lv);
        if (g != 1) for (String k : DAMAGE_KEYS) if (m.get(k) instanceof Number n) m.put(k, n.doubleValue() * g);
        if (tiered(r)) {
            for (int t : DATA.tiers()) {
                if (lv < t) break;
                for (Change c : changes(r, t)) m.put(c.key(), c.to());
            }
        }
        double coef = coef(lv);
        for (String k : DATA.scaleKeys()) if (m.get(k) instanceof Number n) m.put(k, n.doubleValue() * coef);
        double s = split ? share(r, lv) : 0;
        if (s > 0) for (String k : DAMAGE_KEYS) if (m.get(k) instanceof Number n) m.put(k, n.doubleValue() * (1 - s));
        return new Obj(Collections.unmodifiableMap(m), "RUNES." + r.family() + "." + r.grade() + "@" + lv + (split ? "" : "+all"));
    }

    // ------------------------------------------------------------------ 2026-12-28 돌파 다양화 (3돌 특성 · 6돌 각성)

    /** 피해 값 (Runes.runeTotalMult 가 세는 값): 성장 grow · 나눔 share 가 함께 곱함 */
    public static final List<String> DAMAGE_KEYS = List.of("mult", "crush", "dot", "elemMult", "burstMult", "bonus", "echo");

    /** 룬 효과 fn 의 돌파 (없으면 null) */
    public static Awaken awaken(String fn) {
        return fn == null ? null : DATA.awaken().get(fn);
    }

    /** 돌파 특성 · 각성이 있는 룬 효과 (데이터 순서) */
    public static List<String> awakenFns() {
        return List.copyOf(DATA.awaken().keySet());
    }

    /** 이 룬의 돌파 (영웅 · 초월 (한정 포함) 이고 그 fn 의 돌파가 있으면 — 아니면 null) */
    public static Awaken awakenOf(Runes.Rune r) {
        if (r == null || !("hero".equals(r.grade()) || "transcend".equals(r.grade()))) return null;
        return awaken(r.def().strOrNull("fn"));
    }

    /** 돌파 특성 · 각성이 있는 룬인지 */
    public static boolean awakened(Runes.Rune r) {
        return awakenOf(r) != null;
    }

    /** level 에서의 피해 성장 (이른 단계 중 가장 높은 것 — 없으면 1) */
    private static double growAt(Awaken aw, int level) {
        double g = 1;
        for (int t : DATA.tiers()) {
            if (level < t) break;
            Double v = aw.grow().get(t);
            if (v != null) g = v;
        }
        return g;
    }

    /** 이 룬의 단계 (3 · 6돌 — 없으면 빈 목록) */
    public static List<Tier> awakenTiers(Runes.Rune r) {
        Awaken aw = awakenOf(r);
        return aw == null ? List.of() : List.copyOf(aw.tiers().values());
    }

    /** level 에서 켜진 모듈 (낮은 단계부터) */
    public static List<Mod> mods(Runes.Rune r, int level) {
        Awaken aw = awakenOf(r);
        if (aw == null) return List.of();
        int lv = clamp(level);
        List<Mod> out = new ArrayList<>();
        for (Tier t : aw.tiers().values()) if (lv >= t.at()) out.addAll(t.mods());
        return out;
    }

    /** level 에서 모듈이 맡는 피해 몫의 합 (본 피해는 1 − 이만큼) */
    public static double share(Runes.Rune r, int level) {
        double s = 0;
        for (Mod m : mods(r, level)) s += m.share();
        return s;
    }

    /** level 의 총 피해 배율 (본 피해 + 모듈 — 나누기 전 정의의 Runes.runeTotalMult) */
    public static double total(Runes.Rune r, int level) {
        if (clamp(level) == 0) return Runes.runeTotalMult(r.def());
        return Runes.runeTotalMult(def(r, level, false));
    }

    /** 나누지 않은 단계의 정의 (총 피해 · 시험) */
    public static Obj defAll(Runes.Rune r, int level) {
        return clamp(level) == 0 ? r.def() : def(r, level, false);
    }

    /**
     * 모듈 한 타의 배율 (위력 P 에 곱함): 비례 모듈 (맞을 때마다) 은 본 타격 배율 × share ÷ (1 − 모든 share) — 본 타격마다 그만큼 더 (총 피해 그대로),
     * 나머지는 share × 총 피해 ÷ 한 적이 맞는 수
     */
    public static double modMult(Runes.Rune r, int level, Mod m, double hitMult) {
        if (m.share() <= 0) return 0;
        if (m.onHit()) {
            double rest = 1 - share(r, level);
            return rest > 1e-9 ? hitMult * m.share() / rest : 0;
        }
        return m.share() * total(r, level) / m.hits();
    }

    /** 모듈의 총 피해 배율 (한 적 — 툴팁: 비례 모듈도 share × 총 피해) */
    public static double modTotal(Runes.Rune r, int level, Mod m) {
        return m.share() * total(r, level);
    }

    /** 단계 t 의 피해 몫 합 (그 단계에서 새로 생긴 모듈만) */
    public static double tierShare(Tier t) {
        double s = 0;
        for (Mod m : t.mods()) s += m.share();
        return s;
    }

    /** 돌파 단계의 룬 (정의만 {@link #def} — 0돌이면 r 그대로) */
    public static Runes.Rune leveled(Runes.Rune r, int level) {
        if (r == null || clamp(level) == 0) return r;
        return new Runes.Rune(r.id(), r.family(), r.stat(), r.famName(), r.grade(), def(r, level), r.cd(), r.gradeName(), r.gradeColor());
    }

    // ------------------------------------------------------------------ 글자

    /** "★★★☆☆☆" */
    public static String stars(int level) {
        int lv = clamp(level);
        return STAR.repeat(lv) + STAR_EMPTY.repeat(DATA.max() - lv);
    }

    /** 이름 뒤에 붙는 단계 ("[3돌]" — 0돌이면 "") */
    public static String tag(int level) {
        int lv = clamp(level);
        return lv > 0 ? "[" + lv + "돌]" : "";
    }

    /** "×1.3" */
    public static String coefText(int level) {
        return "×" + Js.str(Math.round(coef(level) * 100) / 100.0);
    }

    private static String num(double v, double div) {
        return Js.str(Math.round(v / div * 100) / 100.0);
    }

    /** 초월 룬의 tier 돌 강화 글자 조각 ("운석 범위 6 → 7.5칸" …) — 앞 단계 값에서 바뀐 값으로 */
    public static List<String> changeTexts(Runes.Rune r, int tier) {
        if (!tiered(r)) return List.of();
        Map<String, Double> cur = new LinkedHashMap<>();
        for (int t : DATA.tiers()) {
            if (t >= tier) break;
            for (Change c : changes(r, t)) cur.put(c.key(), c.to());
        }
        List<String> out = new ArrayList<>();
        for (Change c : changes(r, tier)) {
            if (c.text() == null || c.text().isEmpty()) continue;
            Double from = cur.containsKey(c.key()) ? cur.get(c.key()) : r.def().numOrNull(c.key());
            if (from == null) from = c.base();
            out.add(c.text().replace("{from}", from == null ? "?" : num(from, c.div())).replace("{to}", num(c.to(), c.div())));
        }
        return out;
    }

    /** 조각들을 " · " 로 이어 줄로 (줄마다 LINE_MAX 글자까지) */
    private static List<String> wrap(List<String> parts) {
        List<String> lines = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String p : parts) {
            if (cur.length() > 0 && cur.length() + 3 + p.length() > LINE_MAX) {
                lines.add(cur.toString());
                cur.setLength(0);
            }
            if (cur.length() > 0) cur.append(" · ");
            cur.append(p);
        }
        if (cur.length() > 0) lines.add(cur.toString());
        return lines;
    }

    /** 돌파 줄: "돌파 ★★★☆☆☆ 3/6 · 계수 ×1.3" (0돌은 어둡게 — 합치는 법) */
    public static String summaryLine(int level, boolean dark) {
        int lv = clamp(level);
        String L = dark ? "§8" : "§7";
        if (lv == 0) return "§r§8돌파 " + stars(0) + " 0/" + DATA.max() + " · 같은 룬을 합치면 +" + Js.str(Math.round(DATA.perLevel() * 100)) + "%";
        return "§r" + (dark ? "§3" : "§b") + "돌파 §e" + stars(lv) + " " + (dark ? "§0" : "§f") + lv + L + "/" + DATA.max() + " · 계수 " + (dark ? "§0" : "§f")
                + coefText(lv);
    }

    /**
     * 단계 줄: 단계마다 "★3돌 특성 「이름」 · 풀이 · (초월) 바뀌는 값" + "+ 연출 이름 (풀이)". 이룬 단계는 밝게, 아직이면 어둡게.
     * 2026-12-28 돌파 다양화: 영웅 · 초월 · 한정 룬 모두 (돌파가 없는 룬은 빈 목록 — 초월이면 예전처럼 바뀌는 값만)
     */
    public static List<String> tierLines(Runes.Rune r, int level, boolean dark) {
        if (r == null) return List.of();
        Awaken aw = awakenOf(r);
        boolean trans = "transcend".equals(r.grade());
        if (aw == null && !trans) return List.of();
        int lv = clamp(level);
        List<String> out = new ArrayList<>();
        List<String> ts = new ArrayList<>();
        for (int t : DATA.tiers()) ts.add(t + "돌");
        out.add("§r§6" + (aw != null ? "돌파 특성 · 각성" : "초월 돌파 강화") + " §8(" + String.join(" · ", ts) + ")");
        for (int t : DATA.tiers()) {
            boolean on = lv >= t;
            String head = on ? "§r§6" + STAR + t + "돌 " + (dark ? "§0" : "§f") : "§r§8" + STAR_EMPTY + t + "돌 ";
            String cont = on ? "§r" + (dark ? "§0" : "§f") + "     " : "§r§8     ";
            List<String> parts = new ArrayList<>();
            Tier tier = aw == null ? null : aw.tiers().get(t);
            if (tier != null) parts.addAll(tierParts(tier, true));
            if (trans) parts.addAll(changeTexts(r, t));
            List<String> lines = wrap(parts);
            Extra ex = trans ? extra(r.def().str("fn")) : null;
            if (ex != null && ex.at() == t) lines.add("◆ " + extraText(ex)); // 단계 효과 (한 번 더 …)
            for (int i = 0; i < lines.size(); i++) {
                String l = lines.get(i);
                boolean special = l.startsWith("◆");
                out.add((i == 0 ? head : special ? (on ? "§r§e     " : "§r§8     ") : cont) + l);
            }
            Fx f = trans ? fx(t) : null;
            if (f != null) {
                String fl = (on ? "§r" + (dark ? "§5" : "§d") : "§r§8") + "     + " + f.name() + " (" + f.text() + ")";
                if (lines.isEmpty()) fl = head + "+ " + f.name() + " (" + f.text() + ")";
                out.add(fl);
            }
        }
        return out;
    }

    /** 단계 머리 ("특성 「잔불」" · "각성 「유성우」") */
    public static String tierTitle(Tier t) {
        return (t.at() >= DATA.max() ? "각성" : "특성") + " 「" + t.name() + "」";
    }

    /**
     * 단계 글자 조각: 머리 · 풀이 (+ share 가 있으면 "총 피해의 N%" — withShare). 풀이의 {pct} = 이 단계 모듈 몫 (%)
     */
    public static List<String> tierParts(Tier t, boolean withShare) {
        List<String> parts = new ArrayList<>();
        parts.add(tierTitle(t));
        double sh = tierShare(t);
        String text = t.text().replace("{pct}", Js.str(Math.round(sh * 100)));
        if (!text.isEmpty()) parts.add(text);
        if (withShare && sh > 0 && !t.text().contains("{pct}")) parts.add("총 피해의 " + Js.str(Math.round(sh * 100)) + "%");
        return parts;
    }

    /**
     * 돌파한 룬의 설명 (Runes.runeLore 를 단계별 정의로): 머리 줄 다음에 돌파 줄, 조작 줄 앞에 초월 단계 줄 + (6돌 전) 합치는 곳 안내
     */
    public static List<String> lore(Runes.Rune r, int level, boolean dark) {
        int lv = clamp(level);
        List<String> base = Runes.runeLore(leveled(r, lv), dark);
        List<String> out = new ArrayList<>();
        int ctl = base.size();
        for (int i = 0; i < base.size(); i++) {
            if (base.get(i).startsWith("§r§8터치:")) {
                ctl = i;
                break;
            }
        }
        for (int i = 0; i < ctl; i++) {
            out.add(base.get(i));
            if (i == 0) out.add(summaryLine(lv, dark));
        }
        out.addAll(tierLines(r, lv, dark));
        if (lv < DATA.max()) out.add("§r§8같은 룬 둘 → 룬술사 '돌파' (" + DATA.max() + "돌까지)");
        out.addAll(base.subList(ctl, base.size()));
        return out;
    }

    // ------------------------------------------------------------------ 읽기

    private static Data load() {
        Map<String, Object> json;
        try (InputStream in = RuneBreak.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IllegalStateException(RESOURCE + " is not on the classpath");
            json = Json.parseObject(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read " + RESOURCE, e);
        }
        Obj root = new Obj(json, "rune_break");
        List<String> scale = new ArrayList<>();
        for (Object o : root.list("scaleKeys")) scale.add((String) o);
        List<Integer> tiers = new ArrayList<>();
        for (double d : root.numbersOrNull("tiers")) tiers.add((int) d);
        Collections.sort(tiers);
        Map<Integer, Fx> fx = new TreeMap<>();
        Obj fo = root.obj("fx");
        for (String k : fo.keys()) {
            Obj o = fo.obj(k);
            int at = Integer.parseInt(k);
            fx.put(at, new Fx(at, o.str("name"), o.str("text"), o.numOr("skyTicks", 1), o.numOr("skyDist", 1), o.numOr("flashHold", 0), o.numOr("flashOut", 1),
                    o.numOr("edge", 0), o.truthy("awaken")));
        }
        Map<String, Map<Integer, List<Change>>> tr = new LinkedHashMap<>();
        Obj to = root.obj("transcend");
        for (String fn : to.keys()) tr.put(fn, tierChanges(to.obj(fn)));
        // 2026-11-28 계열의 덮어쓰기 (새 룬 — 옛 룬과 같은 fn · 다른 단계 값)
        Map<String, Map<Integer, List<Change>>> fam = new LinkedHashMap<>();
        Obj fo2 = root.objOrNull("transcendFamily");
        if (fo2 != null) {
            for (String f : fo2.keys()) if (!f.startsWith("_")) fam.put(f, tierChanges(fo2.obj(f)));
        }
        Map<String, Extra> extras = new LinkedHashMap<>();
        for (String fn : to.keys()) {
            Obj e = to.obj(fn).objOrNull("extra");
            if (e == null) continue;
            Map<String, Object> set = new LinkedHashMap<>();
            Obj so = e.objOrNull("set");
            if (so != null) for (String k : so.keys()) set.put(k, so.get(k));
            extras.put(fn, new Extra((int) e.num("at"), e.str("type"), e.numOr("mult", 0), (int) e.numOr("after", 0), Collections.unmodifiableMap(set), e.str("text")));
        }
        // 2026-12-28 돌파 다양화 (awaken.<fn> — theme · grow · 3 · 6)
        Map<String, Awaken> aw = new LinkedHashMap<>();
        Obj ao = root.objOrNull("awaken");
        if (ao != null) {
            for (String fn : ao.keys()) {
                if (fn.startsWith("_")) continue;
                Obj a = ao.obj(fn);
                Map<Integer, Double> grow = new TreeMap<>();
                Obj go = a.objOrNull("grow");
                if (go != null) for (String k : go.keys()) if (!k.startsWith("_")) grow.put(Integer.parseInt(k), go.num(k));
                Map<Integer, Tier> ts = new TreeMap<>();
                for (String k : a.keys()) {
                    if (k.isEmpty() || !k.chars().allMatch(Character::isDigit)) continue;
                    Obj t = a.obj(k);
                    List<Mod> mods = new ArrayList<>();
                    List<Obj> ml = t.objsOrNull("mods");
                    if (ml != null) {
                        for (Obj mo : ml) mods.add(new Mod(mo.str("type"), mo.numOr("share", 0), mo.strOr("at", "end"), (int) mo.numOr("delay", 0), mo));
                    }
                    int at = Integer.parseInt(k);
                    ts.put(at, new Tier(at, t.str("name"), t.strOr("text", ""), List.copyOf(mods)));
                }
                aw.put(fn, new Awaken(fn, a.strOr("theme", "lance"), Collections.unmodifiableMap(grow), Collections.unmodifiableMap(ts)));
            }
        }
        return new Data((int) root.num("max"), root.num("perLevel"), List.copyOf(scale), root.numOr("grindPerLevel", 1), List.copyOf(tiers),
                Collections.unmodifiableMap(fx), Collections.unmodifiableMap(tr), Collections.unmodifiableMap(fam), Collections.unmodifiableMap(extras),
                Collections.unmodifiableMap(aw));
    }

    /** 단계 → 바뀌는 값 ("3" · "6" — "extra" · "_note" 등 숫자가 아닌 키는 건넘) */
    private static Map<Integer, List<Change>> tierChanges(Obj byTier) {
        Map<Integer, List<Change>> m = new TreeMap<>();
        for (String t : byTier.keys()) {
            if (t.isEmpty() || !t.chars().allMatch(Character::isDigit)) continue; // "extra" 등
            List<Change> list = new ArrayList<>();
            for (Obj c : byTier.objsOrNull(t)) list.add(new Change(c.str("key"), c.num("to"), c.numOr("div", 1), c.strOr("text", ""), c.numOrNull("base")));
            m.put(Integer.parseInt(t), List.copyOf(list));
        }
        return Collections.unmodifiableMap(m);
    }
}
