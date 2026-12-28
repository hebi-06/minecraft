package mmorpg.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

/**
 * 자바 판 룬 툴팁 (0.16.1 — 사용자 요청 "위력×32 대신 총 피해량 1000 처럼 구체적으로, 가독성 · 쓸모없는 줄 · 연출 줄 빼기, 돌파 · 주스탯 / 다른 스탯 계수는 남기기").
 * 대조 시험의 {@link Runes#runeLore} (애드온 runes.js 그대로) 는 바꾸지 않고, 가방 · 스킬 칸 창의 룬 툴팁만 이것을 씀.
 * <ul>
 * <li>숫자는 보는 사람의 지금 스탯 ({@link Viewer}): 피해 = 위력 P (레벨 기본값 × (1 + 적용 스탯 × 2%)) × 스탯 트리 (공격력 % + 룬 피해 %) × 돌파 계수 × 배율,
 * 회복 · 보호막 = 최대 체력 × 비율 (돌파 계수 포함) × (1 + 적용 스탯 × 1%). 적 하나 기준 (방어 · 언데드 · 콤보 보너스 전)</li>
 * <li>줄 순서: 재사용 (+ 한정 · 무기 전용) · 설명 · ⚔ 총 피해 (나눔) · 다른 피해 · ✚ 회복 / ◈ 보호막 · 룬별 흐름 · 효과 (불붙음 · 기절 …) · 계수 줄 · 돌파 줄
 * (초월은 3 · 6돌마다 그 단계의 총 피해 + 바뀌는 것) · 기준 · 조작</li>
 * <li>뺀 것: 용도 줄, 위력 공식 줄, 화면 색 · 각성 연출 줄, 6돌 보기 전용 연출 (finale), 돌파 안내 중복 줄, 총 피해 글자 안내, 한정 뽑기 안내</li>
 * </ul>
 * {@code viewer} 가 null 이면 (스탯을 모름) 피해는 "위력×N", 회복은 "최대 체력 N%+" 로.
 */
public final class RuneTip {
    private RuneTip() {}

    /**
     * 툴팁을 보는 사람.
     *
     * @param stats    실제 스탯 (찍은 스탯 + 장비 · 버프, lvmax 포함 — Stats.effectiveStats)
     * @param runeMult 스탯 트리 배수 (1 + (공격력 % + 룬 피해 %) / 100 — 서버 StatTrees.runeMult 와 같음)
     * @param maxHp    최대 체력 (회복 · 보호막 숫자 — 0 이하 · NaN 이면 비율로)
     */
    public record Viewer(Map<String, Double> stats, double runeMult, double maxHp, String job, double runeK) {
        public Viewer(Map<String, Double> stats, double runeMult, double maxHp) {
            this(stats, runeMult, maxHp, null, Double.NaN);
        }

        public Viewer(Map<String, Double> stats, double runeMult, double maxHp, String job) {
            this(stats, runeMult, maxHp, job, Double.NaN);
        }
    }

    private static final Rules R = Rules.get();
    private static final Obj RUNE = R.obj("RUNE");
    private static final Obj FAMILIES = R.obj("RUNE_FAMILIES");
    private static final Obj STRIKE = R.obj("RUNE_STRIKE");
    private static final Obj BODY = R.obj("RUNE_BODY");
    private static final Obj COMBO = R.obj("RUNE_COMBO");
    private static final Obj SPELLBLADE = R.obj("RUNE_SPELLBLADE");
    private static final Obj SPIRITS = R.obj("RUNE_SPIRITS");
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V"};
    /** 한 줄 최대 글자 수 (색 코드 빼고 — 넘으면 " · " 에서 나눔) */
    static final int LINE_MAX = 30;
    /** 총 피해 (Runes.runeTotalMult) 에 든 값: 돌파 줄의 "위력 ×a → ×b" 는 그 단계의 총 피해로 대신함 */
    private static final Set<String> TOTAL_KEYS = Set.of("mult", "crush", "dot", "dots", "elemMult", "burstMult");

    private static final String L = "§7";
    private static final String N = "§f";
    private static final String D = "§8";
    /** 조작 줄 (스킬 칸 창은 이 줄을 지우고 키 안내를 붙임) */
    public static final String CONTROL = "우클릭: 빈 스킬 칸에 올리기 · 칸의 키로 사용";
    /** 숫자 기준 줄 (피해가 있는 룬 · 회복 / 강화만 있는 룬) */
    public static final String BASIS = "숫자: 지금 내 스탯 · 적 하나 기준";
    public static final String BASIS_SELF = "숫자: 지금 내 스탯 기준";

    /** 계산에 쓰는 값: 룬 · 단계 · 단계의 정의 · 돌파 계수 전 위력 (스탯 트리 포함 — 모르면 NaN) · 최대 체력 · 회복 배율 · 적용 스탯 (가호 룬 — 모르면 NaN) */
    private record Ctx(Runes.Rune r, int lv, Obj d, String fn, double pBase, double maxHp, double scale, double applied, String job, double runeK) {
        boolean body() {
            return r.family().equals(BODY.str("family"));
        }

        boolean strike() {
            return r.family().equals(STRIKE.str("family"));
        }
    }

    /**
     * 툴팁 줄 (§ 색 코드 — 화면에 쓸 때 BedrockText.toJava). level = 돌파 단계.
     * 2026-12-22 사용자 "룬 피해 총 피해 숫자로 정확히 몇 … 위력 x 몇 이렇게 하니깐 가독성 하나도 없음" · "시간 보정 포함 이런것도 없애 룬에 유틸 -4% 이런것도 없애고
     * 간단한 설명하고 딜하고 돌파 표시만 해": 설명 한 줄 · 딜 (총 피해 / 평타마다 / 회복 · 보호막 · 버프 숫자 — 괄호 풀이 없음) · 돌파 별만.
     * 예전 자세한 줄은 {@link #detail}
     */
    public static List<String> lines(Runes.Rune r, int level, Viewer viewer) {
        return lines(r, level, viewer, false);
    }

    /** 2026-12-28 접은 · 펼친 줄 (Shift + 우클릭 — 서버가 보는 사람의 상태로 고름, fabric TipToggle) */
    public static final String MORE_CLOSED = "§8▶ 추가 옵션 §7쉬프트 우클릭으로 펼치기";
    public static final String MORE_OPEN = "§e▼ 추가 옵션 §8(쉬프트 우클릭으로 접기)";

    /**
     * 2026-12-28 새 형식 (사용자 스크린샷 "룬 스킬 설명란을 이런식으로" · "피해량: 95%×연타 수 + (마무리 딜은 +로)" · "공격력•마력 현재 기준 100%에서 조절해서 …
     * 돌파하면 높아지고" · "보스 추가 피해 있으면 설명에 있다고 하고 아래에 보스 추가피해량"): 분류 · 설명 (+ 속성 · 보스 추가 피해 문장) · 쿨타임 · 피해량 (공격력 · 마력
     * 100% 기준 — core SkillBase 맞춤 값 × 배율 × 피해 배율 × 돌파 계수, 치명타는 따로) · 보스 추가피해량 · 회복 · 보호막 · 추가 옵션 (펼치면 흐름 · 효과 · 돌파 단계) ·
     * 돌파 별
     */
    public static List<String> lines(Runes.Rune r, int level, Viewer viewer, boolean expanded) {
        Ctx c = ctx(r, level, viewer);
        List<String> out = new ArrayList<>();
        out.add("§r" + L + "분류: " + N + category(r));
        boolean dmg = dealsDamage(c);
        String boss = bossText(c);
        String desc = c.d().text("desc").strip();
        if (!desc.isEmpty() && !desc.endsWith(".") && !desc.endsWith("!") && !desc.endsWith("?")) desc += ".";
        List<String> sentence = new ArrayList<>(List.of(desc));
        if (dmg) sentence.add(elementWord(r) + L + " 피해를 입힌다." + (boss != null ? " 보스에게 추가 피해를 입힌다." : ""));
        for (String l : wrap(sentence, LINE_MAX)) out.add("§r" + L + l);
        out.add("");
        out.add("§r" + L + "쿨타임: " + N + Js.str(Math.round(r.cd() * 10) / 10.0) + "s");
        if (dmg) out.add("§r" + L + "피해량: " + N + damageText(c));
        if (boss != null) out.add("§r" + L + "보스 추가피해량: " + N + boss);
        for (String l : support(c)) out.add(stripNote(l));
        out.add("");
        if (expanded) {
            out.add("§r" + MORE_OPEN);
            out.addAll(more(c));
        } else out.add("§r" + MORE_CLOSED);
        out.add("");
        String on = activeTiers(c);
        if (on != null) out.add(on); // 2026-12-28 이룬 특성 · 각성 (돌파 별 줄 바로 위)
        out.add(breakLine(c.lv()));
        return out;
    }

    /** 2026-12-28 이룬 돌파 특성 · 각성 이름 한 줄 ("§6특성 「잔불」 · 각성 「유성우」" — 3돌 전이면 null) */
    static String activeTiers(Ctx c) {
        List<String> names = new ArrayList<>();
        for (RuneBreak.Tier t : RuneBreak.awakenTiers(c.r())) if (c.lv() >= t.at()) names.add(RuneBreak.tierTitle(t));
        return names.isEmpty() ? null : "§r§6" + String.join(D + " · §6", names);
    }

    /** 분류 글: "룬 · 초월 · 한정" (계열 룬은 "사신 룬") */
    static String category(Runes.Rune r) {
        return Runes.kindLabel(r) + " §8· " + r.gradeColor() + r.gradeName() + (Runes.limited(r.family()) ? " §8· §d한정" : "");
    }

    /** 속성 낱말 ("§c불 속성" · 무속성이면 "§f무 속성") */
    static String elementWord(Runes.Rune r) {
        String label = Elements.label(Runes.element(r));
        return label == null ? N + "무 속성" : label + " 속성";
    }

    /** 이 사람 (직업) 의 룬 맞춤 값 — 공격력 · 마력 100% 기준의 % 로 바꾸는 값 (core SkillBase, 꺼졌으면 1) */
    static double pctK(Ctx c) {
        // 0.51.9: 보는 사람의 맞춤 값 (예전 위력 ÷ 지금 바탕 — 피해는 예전 그대로라 % × 지금 공격력 = 한 타) 이 있으면 그것, 없으면 표 (기준 빌드)
        if (Double.isFinite(c.runeK()) && c.runeK() > 0) return c.runeK();
        return SkillBase.enabled() ? SkillBase.rune(c.job()) : 1;
    }

    /** 배율 m → "N%" (공격력 · 마력 100% 기준 — 피해 배율 · 돌파 계수까지) */
    static String pctOf(Ctx c, double m) {
        return SkillBase.pct(pctK(c), m * Runes.damageScale(c.r()) * RuneBreak.coef(c.lv())) + "%";
    }

    /** 한 번에 N 타 ("140%×10") — 한 타면 "140%" */
    static String times(Ctx c, double m, double n) {
        return pctOf(c, m) + (n > 1 ? "×" + Js.str(n) : "");
    }

    /** 피해량 글: 연타 × 타 수 + 마무리 (+) — 지속 피해는 (지속), 평타 강화는 평타마다. 2026-12-28 돌파 특성 · 각성의 피해는 끝에 "+ N% (돌파)" */
    static String damageText(Ctx c) {
        String main = mainDamageText(c);
        double mod = modDamage(c);
        return mod > 0 ? main + " + " + pctOf(c, mod) + L + " (돌파)" + N : main;
    }

    /** 2026-12-28 돌파 특성 · 각성 모듈이 넣는 피해 배율 (한 적 — 지금 단계, 없으면 0) */
    static double modDamage(Ctx c) {
        double s = RuneBreak.share(c.r(), c.lv());
        return s > 0 ? s * RuneBreak.total(c.r(), c.lv()) : 0;
    }

    /** 2026-12-28 총 피해 배율 (본 피해 + 돌파 모듈) */
    static double fullTotal(Ctx c) {
        return Runes.runeTotalMult(c.d()) + modDamage(c);
    }

    private static String mainDamageText(Ctx c) {
        Obj d = c.d();
        String fn = c.fn() == null ? "" : c.fn();
        if (c.strike()) {
            if (d.truthy("bonus")) return "평타마다 +" + times(c, d.num("bonus"), d.numOr("hits", 1));
            if (d.truthy("echo")) return "근접 평타마다 +" + pctOf(c, d.num("echo"));
            return "평타마다";
        }
        if (c.body()) return "충격파 " + pctOf(c, Runes.runeTotalMult(d));
        if ("flurry".equals(fn)) return times(c, d.numOr("echo", 0), RUNE_STRIKE_ECHO);
        if (!d.truthy("mult")) return pctOf(c, Runes.runeTotalMult(d));
        double mult = d.num("mult");
        StringBuilder b = new StringBuilder();
        if ("bulwark".equals(fn) || "undyingPact".equals(fn)) {
            b.append(times(c, mult, Math.floor(d.numOr("ticks", 0) / Math.max(1, d.numOr("pulse", 20)))));
            return b.toString();
        }
        b.append(times(c, mult, d.numOr("hits", 1)));
        if ("spiritKing".equals(fn)) {
            if (d.truthy("elemMult")) b.append(" + ").append(times(c, d.num("elemMult"), 4));
            if (d.truthy("burstMult")) b.append(" + ").append(pctOf(c, d.num("burstMult")));
            return b.toString();
        }
        if (d.truthy("dot")) b.append(" + ").append(times(c, d.num("dot"), d.numOr("dots", 0))).append(L).append(" (지속)").append(N);
        if (d.truthy("crush")) b.append(" + ").append(pctOf(c, d.num("crush")));
        return b.toString();
    }

    private static final double RUNE_STRIKE_ECHO = R.root().has("RUNE_STRIKE") ? R.obj("RUNE_STRIKE").numOr("echoHits", 1) : 1;

    /** 보스 추가피해량 (보스는 끌려가지 · 얼지 않는 대신 — 헬헤임의 문 모든 타격 +N% · 만년빙하 빙결 차례마다 +N%), 없으면 null */
    static String bossText(Ctx c) {
        Obj d = c.d();
        double util = Runes.utilCost(c.r());
        double bm = Runes.bossUtilMult(d, util);
        if (bm > 1 + 1e-9) return "+" + Math.round((bm - 1) * 100) + "% " + L + "(모든 타격)";
        double sh = Runes.bossShatter(d, util);
        if (sh > 0) return "+" + pctOf(c, sh) + " " + L + "(빙결 차례마다)";
        return null;
    }

    /** 펼친 줄: 흐름 · 효과 · 돌파 단계 (초월 3 · 6돌 — 바뀌는 것) */
    static List<String> more(Ctx c) {
        List<String> out = new ArrayList<>();
        for (String l : flow(c)) out.add(stripNote(l));
        for (String l : effects(c)) out.add(stripNote(l));
        List<String> tiers = RuneBreak.tierLines(c.r(), c.lv(), false);
        if (!tiers.isEmpty()) {
            out.add("");
            out.addAll(tiers);
        }
        if (out.isEmpty()) out.add("§r" + D + "(더 볼 것 없음)");
        return out;
    }

    /** 돌파 표시 한 줄: "돌파 ★★★☆☆☆ 3/6" (0돌은 어둡게) */
    static String breakLine(int lv) {
        if (lv <= 0) return "§r" + D + "돌파 " + RuneBreak.stars(0) + " 0/" + RuneBreak.max();
        return "§r§b돌파 §e" + RuneBreak.stars(lv) + " " + N + lv + L + "/" + RuneBreak.max();
    }

    /** 딜 줄 (간단): 피해 룬 = 총 피해, 평타 강화 = 평타마다, 신체 강화 = 충격파 · 회복, 지원 = 회복 · 보호막 · 버프 숫자 (괄호 풀이 없음) */
    private static List<String> compact(Ctx c) {
        Obj d = c.d();
        List<String> out = new ArrayList<>();
        if (c.strike()) {
            if (d.truthy("bonus")) {
                double hits = d.numOr("hits", 1);
                out.add("§r§c⚔ " + L + "평타마다 " + N + "§l+" + dmg(c, d.num("bonus")) + (hits > 1 ? "§r" + L + " · " + n(hits) + "번" : ""));
            }
            if (d.truthy("echo")) out.add("§r§c⚔ " + L + "근접 평타 " + N + "§l+" + dmg(c, d.num("echo")));
            if (d.truthy("heal")) out.add("§r§a✚ " + L + "맞히면 회복 " + N + "§l" + hp(c, d.num("heal")));
            return out;
        }
        double total = fullTotal(c);
        if (c.body()) {
            if (total > 0) out.add("§r§c⚔ " + L + "충격파 " + N + "§l" + dmg(c, total));
            if (d.truthy("heal")) out.add("§r§a✚ " + L + "회복 " + N + "§l" + hp(c, d.num("heal")) + "§r" + L + " · " + sec(d.numOr("pulse", 20)) + "마다");
            return out;
        }
        if (total > 0) out.add("§r§c⚔ " + L + "총 피해 " + N + "§l" + dmg(c, total));
        for (String l : support(c)) out.add(stripNote(l));
        return out;
    }

    /** 줄 끝의 괄호 풀이 " (…)" 를 뺌 (간단 툴팁) */
    static String stripNote(String line) {
        int i = line.lastIndexOf(" (");
        if (i < 0 || !line.endsWith(")")) {
            // 색 코드 사이의 괄호 (§7 (…)) 도
            int j = line.lastIndexOf("§r" + L + " (");
            return j >= 0 && line.endsWith(")") ? line.substring(0, j) : line;
        }
        String head = line.substring(0, i);
        return head.endsWith("§r" + L) ? head.substring(0, head.length() - 4) : head;
    }

    /** 계산에 쓰는 값 (lines · detail) */
    private static Ctx ctx(Runes.Rune r, int level, Viewer viewer) {
        int lv = RuneBreak.clamp(level);
        Obj d = RuneBreak.def(r, lv);
        double pBase = Double.NaN;
        double maxHp = Double.NaN;
        double scale = Double.NaN;
        double applied = Double.NaN;
        if (viewer != null && viewer.stats() != null) {
            pBase = Runes.runePower(viewer.stats(), r.family()) * (viewer.runeMult() > 0 ? viewer.runeMult() : 1) * Runes.damageScale(r);
            scale = Runes.supportScale(viewer.stats(), r.family());
            applied = Runes.runeStat(viewer.stats(), r.family()).value();
            if (viewer.maxHp() > 0) maxHp = viewer.maxHp();
        }
        return new Ctx(r, lv, d, d.strOrNull("fn"), pBase, maxHp, scale, applied, viewer == null ? null : viewer.job(), viewer == null ? Double.NaN : viewer.runeK());
    }

    /** 예전 자세한 툴팁 (재사용 · 나눔 · 보정 · 흐름 · 효과 · 계수 · 초월 단계 · 기준 · 조작 — 시험이 계산을 확인하는 데 씀) */
    public static List<String> detail(Runes.Rune r, int level, Viewer viewer) {
        int lv = RuneBreak.clamp(level);
        Obj d = RuneBreak.def(r, lv);
        double pBase = Double.NaN;
        double maxHp = Double.NaN;
        double scale = Double.NaN;
        double applied = Double.NaN;
        if (viewer != null && viewer.stats() != null) {
            // 0.49.0 유틸 값 · 시간 보정 (쓸 때 위력에 곱하는 것과 같음 — Runes.damageScale)
            // 2026-12-05 스탯 역할 2판: 룬 위력은 레벨 비례 (Runes.runePower), runeMult = 보는 사람의 직업 % (공격력 · 마력) + 룬 피해 %
            pBase = Runes.runePower(viewer.stats(), r.family()) * (viewer.runeMult() > 0 ? viewer.runeMult() : 1) * Runes.damageScale(r);
            scale = Runes.supportScale(viewer.stats(), r.family());
            applied = Runes.runeStat(viewer.stats(), r.family()).value();
            if (viewer.maxHp() > 0) maxHp = viewer.maxHp();
        }
        Ctx c = new Ctx(r, lv, d, d.strOrNull("fn"), pBase, maxHp, scale, applied, viewer == null ? null : viewer.job(), viewer == null ? Double.NaN : viewer.runeK());
        List<String> out = new ArrayList<>();
        out.addAll(head(r));
        out.add("§r" + L + d.text("desc"));
        out.addAll(damage(c));
        if (!c.strike()) out.addAll(scaleLines(c));
        out.addAll(support(c));
        out.addAll(flow(c));
        if (c.strike()) out.addAll(scaleLines(c)); // 평타 강화: 평타마다 피해 줄 다음
        for (String l : wrap(effects(c), LINE_MAX)) out.add("§r" + L + l);
        // 2026-12-05 스탯 역할 2판: 룬은 레벨 비례 — 계수 줄 대신 "피해 = 레벨 비례" (새 룬은 예전처럼 줄 없음 — 사용자 "표시를 없애")
        if (StatRoles.runeLevel()) {
            Obj fam = FAMILIES.objOrNull(r.family());
            if (fam == null || !fam.truthy("set")) out.add(LEVEL_LINE);
        } else out.addAll(coefLines(r));
        String summary = RuneBreak.summaryLine(lv, false);
        out.add(lv == 0 ? "§r" + L + plain(summary) : summary);
        out.addAll(tiers(c));
        if (viewer != null) out.add("§r" + D + (dealsDamage(c) ? BASIS : BASIS_SELF));
        out.add("§r" + D + CONTROL);
        return out;
    }

    /** 피해 숫자가 있는 룬인지 (총 피해 · 평타 강화 · 충격파) */
    private static boolean dealsDamage(Ctx c) {
        return c.strike() || fullTotal(c) > 0;
    }

    // ------------------------------------------------------------------ 머리 · 숫자

    /** 머리 줄 — 길면 (36자 넘게) 원거리 시전을 다음 줄로 (2026-11-17 블리자드 재사용 34.5초 · 원소 얼음 · 원거리 · 시전 0.8초) */
    private static List<String> head(Runes.Rune r) {
        String h = headLine(r);
        double cast = Runes.castSeconds(r);
        if (!(cast > 0)) return List.of(h);
        String c = "시전 " + N + Js.str(Math.round(cast * 100) / 100.0) + "초";
        String one = h + D + " · " + L + c;
        return plain(one).length() <= 36 ? List.of(one) : List.of(h, "§r" + L + c);
    }

    private static String headLine(Runes.Rune r) {
        StringBuilder sb = new StringBuilder("§r" + L + "재사용 " + N + Js.str(r.cd()) + "초");
        if (Runes.limited(r.family())) sb.append(D + " · §6한정");
        String only = Runes.weaponOnly(r.family());
        if (only != null) sb.append(D + " · §c" + Runes.weaponName(only) + " 전용");
        // 2026-11-07 원소 룬 ("원소 불 −5%" — 맞은 적에 원소를 묻힘 · 피해는 무속성보다 5% 낮음 · 위의 총 피해에 듦)
        String el = Elements.note(Runes.element(r), L);
        if (el != null) sb.append(D + " · " + L + el);
        // 2026-11-17 새 룬: 거리 (근 · 중 · 원) · 원거리 시전
        String rn = Runes.rangeName(r);
        if (rn != null) sb.append(D + " · " + L + rn);
        return sb.toString();
    }

    /** 값 → 글자: 100 이상은 쉼표 · 정수 ("1,344"), 아래는 소수 한 자리까지 ("8.4") */
    public static String fmt(double v) {
        // 2026-12-23 피해 · 회복 · 보호막 = 보이는 단위 (Units ×250)
        return num(Units.hp(v > 0 ? v : 0));
    }

    /** 숫자 글자 (100 이상 정수 · 쉼표, 아래는 소수 첫째 자리 — 단위 없이) */
    public static String num(double v) {
        double x = v > 0 ? v : 0;
        if (x >= 100) return String.format(Locale.ROOT, "%,d", Math.round(x));
        return Js.str(Math.round(x * 10) / 10.0);
    }

    /** 피해: 단계 lv 의 위력 × mult (스탯을 모르면 "위력×mult") */
    private static String dmg(Ctx c, double mult, int lv) {
        if (Double.isNaN(c.pBase())) return "위력×" + Js.str(Math.round(mult * Runes.damageScale(c.r()) * 100) / 100.0);
        return fmt(c.pBase() * RuneBreak.coef(lv) * mult * SkillShare.RUNE); // 2026-12-24 직업 6 : 룬 4 (룬 피해 × SkillShare.RUNE — 실제 피해와 같게)
    }

    private static String dmg(Ctx c, double mult) {
        return dmg(c, mult, c.lv());
    }

    /** 회복 · 보호막: 최대 체력 × frac × 회복 배율 (모르면 "최대 체력 N%+") */
    private static String hp(Ctx c, double frac) {
        if (Double.isNaN(c.maxHp()) || Double.isNaN(c.scale())) return "최대 체력 " + Js.str(Math.round(frac * 1000) / 10.0) + "%+";
        return fmt(c.maxHp() * frac * c.scale());
    }

    /** 최대 체력 × frac (배율 없음 — 보호막 상한) */
    private static String hpRaw(Ctx c, double frac) {
        if (Double.isNaN(c.maxHp())) return "최대 체력 " + Js.str(Math.round(frac * 100)) + "%";
        return fmt(c.maxHp() * frac);
    }

    private static String n(double v) {
        return Js.str(Math.round(v * 100) / 100.0);
    }

    /** 틱 → "1.5초" */
    private static String sec(double ticks) {
        return Js.str(Math.round(ticks / 20 * 10) / 10.0) + "초";
    }

    private static String pct(double frac) {
        return Js.str(Math.round(frac * 100));
    }

    /** 2026-11-18 소수 한 자리까지의 백분율 (낙인 19.5% — 가호 · 낙인 세기) */
    private static String pct1(double frac) {
        return Js.str(Math.round(frac * 1000) / 10.0);
    }

    private static String roman(double i) {
        return i >= 0 && i < ROMAN.length && i == Math.rint(i) ? ROMAN[(int) i] : n(i + 1);
    }

    // ------------------------------------------------------------------ 피해

    private static List<String> damage(Ctx c) {
        Obj d = c.d();
        List<String> out = new ArrayList<>();
        double total = c.strike() ? 0 : fullTotal(c);
        if (c.body()) {
            // 신체 강화 초월: 쓸 때 충격파
            if (total > 0) out.add("§r§c⚔ " + L + "쓸 때 충격파 " + N + "§l" + dmg(c, total) + "§r" + L + " (반지름 " + d.text("radius") + "칸)");
        } else if (total > 0) {
            List<String> parts = new ArrayList<>(breakdown(c));
            double mod = modDamage(c);
            if (mod > 0) {
                if (parts.isEmpty()) parts.add("본 피해 " + dmg(c, total - mod));
                parts.add("돌파 " + dmg(c, mod));
            }
            String line = "§r§c⚔ " + L + "총 피해 " + N + "§l" + dmg(c, total);
            String inline = line + "§r" + L + " (" + String.join(" + ", parts) + ")";
            if (parts.isEmpty()) {
                out.add(line);
            } else if (plain(inline).length() <= LINE_MAX + 4) {
                out.add(inline);
            } else {
                // 길면 나눔을 다음 줄로 (" + " 에서 나눔 — 이어지는 줄은 "+ " 로 시작)
                out.add(line);
                for (String l : wrapSum(parts, LINE_MAX - 2)) out.add("§r" + L + "  " + l);
            }
        }
        if (d.truthy("splashMult")) out.add("§r" + L + "주위 " + d.text("splash") + "칸 " + N + dmg(c, d.num("splashMult")));
        if ("thunderSpear".equals(c.fn()) && d.truthy("chainMult")) {
            out.add("§r" + L + "연쇄 번개 " + N + dmg(c, d.num("chainMult")) + L + " (맞은 적마다 " + d.text("chainRange") + "칸 안 하나)");
        }
        if (d.truthy("reflect")) out.add("§r" + L + "때린 몹에게 반사 " + N + dmg(c, d.num("reflect")));
        if (total > 0 && c.r().family().equals("holy")) out.add("§r" + L + "신성 피해 · 언데드 " + N + "×" + RUNE.text("undeadBonus"));
        return out;
    }

    /**
     * 0.49.0 피해 보정 줄 (위의 총 피해에 든 것): 유틸 값 ("유틸 −20% 포함 (도약 · 기절 1초)") · 시간 보정 ("시간 보정 +24% 포함 (선딜 1.2초)" — 0.26.0 지속 보정 +
     * 선딜). 둘 다면 한 줄 ("유틸 −5% · 시간 보정 +30% 포함" — 유틸 · 선딜 · 장판은 흐름 · 효과 줄에 있음). 0.50.0 범위 보정 ("범위 보정 +15% 포함 (단일)" —
     * 다른 보정과 함께면 한 줄 "유틸 −5% · 시간 보정 +17% · 단일 +15% 포함"). 피해 없는 룬 · 보정 없는 룬은 없음. 평타 강화는 유틸 · 범위 줄만
     */
    private static List<String> scaleLines(Ctx c) {
        List<String> out = modLines(c);
        // 2026-11-28 등급 상한 (사용자 "다음 등급을 못 넘게 상한" — Runes.gradeCap): 위 보정을 곱한 값이 다음 등급 초당 값을 넘은 몫을 깎음
        double cut = dealsDamage(c) && !c.strike() ? Runes.gradeCapCut(c.r()) : 0;
        if (!(cut > 0.005)) return out;
        List<String> all = new ArrayList<>(out);
        // 2026-11-28 다섯째: 초월은 한정 룬 기준까지 (Runes.gradeCap)
        all.addAll(noteLine("등급 상한 ", "−" + pct(cut) + "%", "transcend".equals(c.r().grade()) ? "한정 룬 초당 피해까지" : "다음 등급 초당 피해까지"));
        return all;
    }

    private static List<String> modLines(Ctx c) {
        if (!dealsDamage(c)) return List.of();
        Runes.Rune r = c.r();
        double cost = Runes.utilCost(r);
        double time = c.strike() ? 1 : Runes.timeMult(r);
        double area = Runes.areaMult(r);
        boolean util = cost > 1e-9;
        boolean timed = time > 1 + 1e-9;
        boolean wide = !(area > 1 + 1e-9);
        String areaName = wide ? null : Runes.areaName(Runes.areaKind(r));
        // 0.50.0 범위 보정 (단일 +15% · 좁은 범위 +8%): 다른 보정과 함께면 한 줄 ("유틸 −10% · 시간 보정 +24% · 좁은 범위 +8% 포함" — 35자),
        // 혼자면 "범위 보정 +15% 포함 (단일)"
        if (!wide && (util || timed)) {
            StringBuilder b = new StringBuilder("§r" + L);
            if (util) b.append("유틸 ").append(N).append("−").append(pct(cost)).append("%").append(L).append(" · ");
            if (timed) b.append("시간 보정 ").append(N).append("+").append(pct(time - 1)).append("%").append(L).append(" · ");
            b.append(areaName).append(" ").append(N).append("+").append(pct(area - 1)).append("%").append(L).append(" 포함");
            return List.of(b.toString());
        }
        if (!wide) return noteLine("범위 보정 ", "+" + pct(area - 1) + "%", areaName);
        if (util && timed) return List.of("§r" + L + "유틸 " + N + "−" + pct(cost) + "%" + L + " · 시간 보정 " + N + "+" + pct(time - 1) + "%" + L + " 포함");
        if (util) {
            List<String> names = new ArrayList<>();
            for (String k : Runes.utils(r)) names.add(Runes.utilName(k));
            return noteLine("유틸 ", "−" + pct(cost) + "%", String.join(" · ", names));
        }
        if (!timed) return List.of();
        List<String> why = new ArrayList<>();
        int w = Runes.windupTicks(r);
        if (w > 0) why.add("선딜 " + sec(w));
        String k = Runes.spreadKind(r);
        if (k != null) {
            why.add(switch (k) {
                case "short" -> "다 맞는 데 2초 안";
                case "long" -> "다 맞는 데 2초 넘게";
                case "zone" -> "장판";
                default -> "장판 · 4초 넘게";
            });
        }
        if (Runes.timeCapped(r)) why.add("최대");
        return noteLine("시간 보정 ", "+" + pct(time - 1) + "%", String.join(" · ", why));
    }

    /** "이름 값 포함 (까닭)" — 길면 까닭을 다음 줄로 */
    private static List<String> noteLine(String name, String value, String why) {
        String head = "§r" + L + name + N + value + L + " 포함";
        if (why.isEmpty()) return List.of(head);
        String one = head + D + " (" + why + ")";
        if (plain(one).length() <= LINE_MAX + 4) return List.of(one);
        return List.of(head, "§r" + D + "  (" + why + ")");
    }

    /** 총 피해 나눔 조각 ("칼날 126 × 6번", "달 추락 588") — 한 번에 다 들어가면 빈 목록 */
    private static List<String> breakdown(Ctx c) {
        Obj d = c.d();
        String fn = c.fn();
        double m = d.numOr("mult", 0);
        double h = d.numOr("hits", 1);
        if ("spiritKing".equals(fn)) {
            return List.of("정령 " + dmg(c, m) + " × " + n(h) + "번", "원소 " + dmg(c, d.numOr("elemMult", 0)) + " × 4", "붕괴 " + dmg(c, d.numOr("burstMult", 0)));
        }
        if ("bulwark".equals(fn) || "undyingPact".equals(fn)) {
            double times = Math.floor(d.numOr("ticks", 0) / d.numOr("pulse", 20));
            return List.of(sec(d.numOr("pulse", 20)) + "마다 " + dmg(c, m) + " × " + n(times) + "번");
        }
        boolean dot = d.truthy("dot") && d.numOr("dots", 0) > 0;
        boolean crush = d.truthy("crush");
        if (!(h > 1) && !dot && !crush) return List.of();
        List<String> out = new ArrayList<>();
        // 2026-11-17 무간참역 (도감 메모 "모든 틱 데미지가 같은 데미지로"): 마무리도 같은 배율 — 한 줄 (베기 × (hits + 1)번 · 마무리까지)
        if (crush && Runes.evenFinish(d)) {
            out.add((d.truthy("multName") ? d.text("multName") : multLabel(fn)) + dmg(c, m) + " × " + n(h + 1) + "번 · " + crushLabel(fn, d) + "까지");
            if (dot) out.add(Runes.dotName(c.r().family(), d) + " " + dmg(c, d.num("dot")) + " × " + n(d.num("dots")) + "번");
            return out;
        }
        // 0.18.0 대지 가르기: 대검 내려치기 (crush) 가 먼저, 그 뒤 갈라진 땅 여진 (mult × hits)
        boolean crushFirst = "earthSplitter".equals(fn);
        // 2026-11-29 6돌 한 번 더 (again — 마무리를 둘로: 첫째 · 둘째 = 첫째 × again) · 쌍둥이 문 (twin — 손을 두 문이 번갈아: 맞은편 = 기존 × twin)
        double[] split = Runes.againSplit(d);
        double[] twin = Runes.twinMults(d);
        if (crush && crushFirst) out.add(crushLabel(fn, d) + " " + dmg(c, split[0]));
        // 0.25.0: 조각 이름을 룬 정의에서 (multName · dotName — 없으면 함수마다 · 출혈 / 중독)
        String ml = d.truthy("multName") ? d.text("multName") : multLabel(fn);
        if (m > 0 && twin[1] > 0) {
            out.add(ml + dmg(c, twin[0]) + " · " + dmg(c, twin[1]) + " × " + n(h) + "번 " + TWIN_NOTE);
        } else if (m > 0) {
            out.add(ml + dmg(c, m) + (h > 1 ? " × " + n(h) + "번" : ""));
        }
        if (dot) out.add(Runes.dotName(c.r().family(), d) + " " + dmg(c, d.num("dot")) + " × " + n(d.num("dots")) + "번");
        if (crush && !crushFirst) out.add(crushLabel(fn, d) + " " + dmg(c, split[0]));
        if (crush && split[1] > 0) out.add(againLabel(fn) + " " + dmg(c, split[1]));
        return out;
    }

    /** 2026-11-29 쌍둥이 문: 손 조각 끝 (기존 문 · 맞은편 문이 번갈아 — 툴팁 줄 수를 늘리지 않게 한 줄) */
    static final String TWIN_NOTE = "(두 문 번갈아)";

    /** 2026-11-29 6돌 한 번 더 (again) 의 둘째 조각 이름 */
    private static String againLabel(String fn) {
        if (fn == null) return "한 번 더";
        return switch (fn) {
            case "earthSplitter" -> "다시 내려찍기";
            case "glacierField" -> "얼음 여왕의 창"; // 2026-12-20 무너지는 왕관 → 얼음 여왕의 창
            default -> "한 번 더";
        };
    }

    private static String multLabel(String fn) {
        if (fn == null) return "";
        return switch (fn) {
            case "crimsonMoon" -> "칼날 ";
            case "gravityReverse" -> "띄우기 ";
            case "blackHole" -> "띄워 치기 ";
            case "endlessSlash" -> "베기 ";
            case "earthSplitter" -> "여진 ";
            case "glacierField" -> "얼음 ";
            default -> "";
        };
    }

    private static String crushLabel(String fn, Obj d) {
        if (d.truthy("crushName")) return d.text("crushName");
        if (fn == null) return "마무리";
        return switch (fn) {
            case "crimsonMoon" -> "달 추락";
            case "endlessSlash" -> "마무리 일섬";
            case "earthSplitter" -> "대검";
            case "glacierField" -> "빙하 붕괴";
            default -> "마무리";
        };
    }

    // ------------------------------------------------------------------ 회복 · 보호막

    private static List<String> support(Ctx c) {
        Obj d = c.d();
        List<String> out = new ArrayList<>();
        if (c.body() || c.strike()) return out; // 강화 룬은 flow 에서
        if (Runes.isGrace(d)) {
            // 0.19.0 세계수의 가호: 가하는 피해 + · 받는 피해 − (보는 사람의 스탯 합 · 돌파 계수 — 모르면 기본 값 + 스탯 비례)
            if (Double.isNaN(c.applied())) {
                out.add("§r§6✦ " + L + "가하는 피해 " + N + "+" + pct(d.num("graceUp")) + "%" + L + " + 스탯 비례");
                out.add("§r§b◈ " + L + "받는 피해 " + N + "-" + pct(d.num("graceCut")) + "%" + L + " + 스탯 비례");
            } else {
                out.add("§r§6✦ " + L + "가하는 피해 " + N + "§l+" + pct(Runes.graceUp(d, c.applied())) + "%");
                out.add("§r§b◈ " + L + "받는 피해 " + N + "§l-" + pct(Runes.graceCut(d, c.applied())) + "%");
            }
            return out;
        }
        if (Runes.isBrand(d)) {
            // 0.20.0 심연의 낙인: 적이 받는 피해 + · 적이 주는 피해 − (보는 사람의 스탯 합 · 돌파 계수)
            if (Double.isNaN(c.applied())) {
                out.add("§r§d✦ " + L + "적이 받는 피해 " + N + "+" + pct1(d.num("brandUp") * Runes.brandUpMul(d)) + "%" + L + " + 스탯 비례");
                out.add("§r§5◈ " + L + "적이 주는 피해 " + N + "-" + pct1(d.num("brandCut")) + "%" + L + " + 스탯 비례");
            } else {
                out.add("§r§d✦ " + L + "적이 받는 피해 " + N + "§l+" + pct1(Runes.brandUp(d, c.applied())) + "%");
                out.add("§r§5◈ " + L + "적이 주는 피해 " + N + "§l-" + pct1(Runes.brandCut(d, c.applied())) + "%");
            }
            return out;
        }
        if (d.truthy("leech") && d.truthy("heal")) {
            // 2026-11-28 새 버서커 (rageSlam): 광폭화 동안 모든 공격 흡혈 — 준 피해의 leech, 1초에 최대 체력 × heal × 회복 배율까지
            out.add("§r§a✚ " + L + "흡혈 " + N + "준 피해의 " + pct(d.num("leech")) + "%" + L + " (1초에 " + hp(c, d.num("heal")) + "까지)");
        } else if (d.truthy("heal") && d.truthy("healMax")) {
            out.add("§r§a✚ " + L + "흡혈 " + N + "적마다 " + hp(c, d.num("heal")) + L + " (" + d.text("healMax") + "명까지)");
        } else if (d.truthy("heal")) {
            boolean pact = "undyingPact".equals(c.fn());
            double times = pact ? Math.floor(d.numOr("ticks", 0) / d.numOr("pulse", 20)) : d.numOr("hits", 1);
            String detail = "";
            if (pact) detail = sec(d.numOr("pulse", 20)) + "마다 " + hp(c, d.num("heal")) + " × " + n(times) + "번";
            else if (d.truthy("pulses")) detail = sec(d.numOr("gap", 10)) + "마다 " + d.text("pulses") + "번 나눠";
            else if (times > 1) detail = hp(c, d.num("heal")) + " × " + n(times) + "번";
            out.add("§r§a✚ " + L + "회복 " + N + "§l" + hp(c, d.num("heal") * times) + (detail.isEmpty() ? "" : "§r" + L + " (" + detail + ")"));
            // 2026-11-28 둘레 아군 몫 (share — 그로브 블레싱 · 지원 룬): 같은 회복 × share
            if (d.truthy("share")) out.add("§r§a✚ " + L + "아군 회복 " + N + hp(c, d.num("heal") * times * d.num("share")));
        }
        // 2026-11-28 지원 룬 (피해 없음): 나와 둘레 아군에게 같은 세기의 버프 — 가하는 피해 · 받는 피해 · 공격 속도 · 이동 속도 (돌파 계수는 이동 속도 빼고)
        if (d.truthy("buffUp")) out.add("§r§6✦ " + L + "가하는 피해 " + N + "§l+" + pct(d.num("buffUp")) + "%");
        if (d.truthy("buffCut")) out.add("§r§b◈ " + L + "받는 피해 " + N + "§l-" + pct(d.num("buffCut")) + "%");
        if (d.truthy("haste")) out.add("§r§e» " + L + "공격 속도 " + N + "§l+" + pct(d.num("haste")) + "%");
        if (d.has("speedAmp")) out.add("§r§f» " + L + "이동 속도 " + N + "+" + Js.str(Math.round((d.num("speedAmp") + 1) * 20)) + "%" + L + " (신속 " + roman(d.num("speedAmp")) + ")");
        if (d.truthy("shield") && d.truthy("cap")) {
            out.add("§r§b◈ " + L + "보호막 " + N + hp(c, d.num("shield")) + "씩" + L + " (최대 " + hpRaw(c, d.num("cap")) + ")");
        } else if (d.truthy("shield")) {
            out.add("§r§b◈ " + L + "보호막 " + N + "§l" + hp(c, d.num("shield")));
            // 2026-12-03 워터 베일: 둘레 아군 몫 (share) · 끝날 때 남은 보호막의 endHeal 만큼 회복
            if (d.truthy("share")) out.add("§r§b◈ " + L + "아군 보호막 " + N + hp(c, d.num("shield") * d.num("share")));
            if (d.truthy("endHeal")) out.add("§r§a✚ " + L + "끝날 때 남은 보호막의 " + N + pct(d.num("endHeal")) + "%" + L + " 회복");
        }
        return out;
    }

    // ------------------------------------------------------------------ 룬별 흐름 (피해 숫자는 구체적으로)

    private static List<String> flow(Ctx c) {
        Obj d = c.d();
        String fn = c.fn();
        String fam = c.r().family();
        List<String> out = new ArrayList<>();
        if (c.body()) {
            // 지속 · 이동 속도 · 모든 스탯 · 받는 피해는 효과 줄 (effects)
            if (d.truthy("heal")) out.add("§r§a✚ " + L + "회복 " + sec(d.numOr("pulse", 20)) + "마다 " + N + "§l" + hp(c, d.num("heal")));
            return out;
        }
        if (c.strike()) {
            out.add("§r" + L + (d.truthy("hits") ? "평타 " + d.text("hits") + "번 · " : "") + sec(d.numOr("ticks", 0)) + " 동안");
            if (d.truthy("bonus")) {
                double hits = d.numOr("hits", 1);
                out.add("§r§c⚔ " + L + "평타마다 " + N + "§l+" + dmg(c, d.num("bonus")) + (hits > 1 ? "§r" + L + " (" + n(hits) + "번 합 +" + dmg(c, d.num("bonus") * hits) + ")" : ""));
            }
            if (d.truthy("rangedCd")) out.add("§r" + L + "활·완드 재사용 " + N + "-" + pct(1 - d.num("rangedCd")) + "%");
            if (d.truthy("echo")) out.add("§r§c⚔ " + L + "근접 " + N + "+" + dmg(c, d.num("echo")) + L + " · 옆의 적도");
            if (d.truthy("cleave")) out.add("§r" + L + "근접: 앞 부채꼴 " + d.text("cleave") + "칸 · 활·완드: 맞은 적 뒤 " + d.text("splash") + "칸");
            if (d.truthy("heal")) out.add("§r§a✚ " + L + "맞히면 " + N + hp(c, d.num("heal")));
            if (d.truthy("wave")) out.add("§r" + L + "평타마다 검기 " + d.text("wave") + "칸 관통");
            if (d.truthy("crit")) out.add("§r" + L + "평타 치명타 " + N + "+" + pct(d.num("crit")) + "%p");
            return out;
        }
        Obj f = FAMILIES.objOrNull(fam);
        if (f != null && f.truthy("mix") && d.truthy("imbue")) {
            Obj imbue = SPELLBLADE.obj("imbue");
            out.add("§r§9마검 부여" + L + ": 평타 " + imbue.text("hits") + "번 (룬 뒤 " + Js.str(imbue.num("ticks") / 20) + "초)");
            out.add("§r" + L + "평타 " + N + "+" + dmg(c, d.num("imbue")) + L + " · 관통 " + imbue.text("pierce") + "칸");
        }
        if (d.truthy("el")) out.addAll(element(c));
        if (d.truthy("spirits")) out.addAll(spirits(c));
        if ("gravity".equals(fam)) out.addAll(gravity(c));
        if (Runes.REAPER.equals(fam)) {
            if ("bloodHarvest".equals(fn)) out.add("§r" + L + "두 번 휘두름 (" + sec(d.numOr("gap", 0)) + " 사이)");
            if ("bloodBrand".equals(fn)) out.add("§r" + L + "낙인 " + d.text("targets") + "명 → " + sec(d.numOr("delay", 0)) + " 뒤 폭발");
            if ("crimsonMoon".equals(fn)) out.add("§r" + L + "칼날 " + sec(d.numOr("gap", 0)) + "마다 (반지름 " + d.text("radius") + "칸)");
        }
        // 0.25.0 두 스탯 계열: 흐름 줄 (def.flow — {key} · {t:key})
        for (String l : Runes.flowLines(d)) out.add("§r" + L + l);
        if ("endlessSlash".equals(fn)) out.add("§r" + L + "영역 반지름 " + d.text("radius") + "칸 · " + sec(d.numOr("gap", 10)) + "마다 영역 안 모든 적");
        if ("earthSplitter".equals(fn)) {
            out.add("§r" + L + "앞으로 " + d.text("length") + "칸 균열 (폭 " + n(d.numOr("width", 0) * 2) + "칸) 안 모든 적");
            out.add("§r" + L + "대검이 내려친 뒤 " + sec(d.numOr("gap", 10)) + "마다 여진");
        }
        if ("glacierField".equals(fn)) {
            // 0.24.0 만년빙하: 얼음 필드 · 거대한 얼음 · 빙결 (같은 적이 chill 번 맞으면 frost 틱)
            out.add("§r" + L + "조준한 곳 반지름 " + d.text("radius") + "칸 얼음 필드 · " + sec(d.numOr("gap", 14)) + "마다");
            out.add("§r" + L + "필드 안 적마다 발밑에서 거대한 얼음이 솟음");
            out.add("§r§b빙결" + L + ": 같은 적 " + d.text("chill") + "번 → " + sec(d.numOr("frost", 0)) + (d.truthy("shatterBoss") ? "" : " (보스는 얼지 않음)"));
            // 2026-11-18 보스는 얼지 않는 대신 빙결 차례의 얼음이 그 값만큼 더 셈 (Runes.bossShatter — 사용자 "파쇄 피해 넣기")
            double shatter = Runes.bossShatter(d, Runes.utilCost(c.r()));
            if (shatter > 0) out.add("§r§b파쇄" + L + ": 보스는 얼지 않고 " + N + "+" + dmg(c, shatter) + L + " × " + Runes.bossShatterTurns(d) + "번");
        }
        // 2026-11-28 헬헤임의 문: 보스는 끌려가지도 붙잡히지도 않는 대신 모든 타격 × 1 ÷ (1 − 유틸) (Runes.bossUtilMult — 보스에게 준 피해 = 가치 그대로)
        double bossUtil = Runes.bossUtilMult(d, Runes.utilCost(c.r()));
        if (bossUtil > 1) out.add("§r§5보스" + L + ": 끌려가지 않는 대신 피해 " + N + "+" + pct(bossUtil - 1) + "%");
        if (Runes.isGrace(d)) {
            out.add("§r" + L + "쓴 자리 반지름 " + d.text("radius") + "칸 안 아군 (나 포함) · " + sec(d.numOr("ticks", 0)));
            out.add("§r" + L + Runes.graceFormula(d));
            out.add("§r" + L + "받는 피해 감소는 다른 감소와 겹치지 않음");
        }
        if (Runes.isBrand(d)) {
            out.add("§r" + L + "조준한 곳 반지름 " + d.text("radius") + "칸 안 적 · " + sec(d.numOr("ticks", 0)) + " (보스 포함)");
            out.add("§r" + L + Runes.brandFormula(d));
            if (Math.abs(Runes.brandUpMul(d) - 1) > 1e-9) out.add("§r" + L + "적이 받는 피해는 세기 × " + Js.str(Runes.brandUpMul(d))); // 2026-11-18
            out.add("§r" + L + "모든 플레이어의 피해에 · 가호와 곱");
        }
        if (fam.equals(COMBO.str("family"))) {
            out.add("§r§d콤보" + L + ": " + Js.str(Math.round(COMBO.num("window") / 20)) + "초 안에 다른 암살자 룬 → +" + pct(COMBO.num("step")) + "%씩");
            out.add("§r" + L + "(" + COMBO.text("minOwned") + "종부터) · 5종을 모두 이으면 §5" + COMBO.obj("finisher").text("name"));
        }
        return out;
    }

    private static List<String> element(Ctx c) {
        Obj d = c.d();
        String fire = "§r§6불" + L + ": 불붙음 " + d.text("fire") + "초";
        String ice = "§r§b얼음" + L + ": 구속 " + roman(d.numOr("slowAmp", 0)) + " " + sec(d.numOr("slowTicks", 0));
        String thunder = "§r§e번개" + L + ": " + d.text("chain") + "칸 안 한 명에 " + N + dmg(c, d.numOr("chainMult", 0));
        String el = d.strOrNull("el");
        if ("fire".equals(el)) return List.of(fire);
        if ("ice".equals(el)) return List.of(ice);
        if ("thunder".equals(el)) return List.of(thunder);
        List<String> out = new ArrayList<>();
        out.add("§r" + L + ("elementRelease".equals(c.fn()) ? "검기 셋 (적마다 먼저 닿은 하나)" : "불 → 얼음 → 번개 (" + sec(d.numOr("gap", 10)) + "마다)"));
        out.add(fire);
        out.add(ice);
        out.add(thunder);
        return out;
    }

    private static List<String> spirits(Ctx c) {
        Obj d = c.d();
        String secs = Js.str(d.numOr("ticks", 0) / 20);
        List<Object> list = d.list("spirits");
        if (list.size() > 1) {
            StringJoiner names = new StringJoiner("·");
            for (Object k : list) names.add(SPIRITS.obj((String) k).text("name"));
            return List.of("§r§a정령" + L + " 넷 " + secs + "초 · 보는 적부터 노림", "§r" + L + names);
        }
        String key = (String) list.get(0);
        Obj s = SPIRITS.obj(key);
        String how = switch (key) {
            case "salamander" -> "불덩이 폭발 " + s.text("radius") + "칸 · 불붙음 " + s.text("fire") + "초";
            case "undine" -> "물줄기 " + s.text("radius") + "칸 · 밀침 · 구속 " + Js.str(s.numOr("slowTicks", 0) / 20) + "초";
            case "sylph" -> "꿰뚫고 " + s.text("pierce") + "칸 너머까지 돌진 · 띄움";
            case "gnome" -> Js.str(s.numOr("warn", 0) / 20) + "초 뒤 가시 " + s.text("radius") + "칸 · 구속 II";
            default -> "";
        };
        return List.of("§r§a정령" + L + ": " + s.text("name") + " " + secs + "초 · 보는 적부터 노림", "§r" + L + how);
    }

    private static List<String> gravity(Ctx c) {
        Obj d = c.d();
        String fn = c.fn();
        List<String> out = new ArrayList<>();
        if ("gravityOrb".equals(fn)) out.add("§r" + L + "끌어당김 " + d.text("pull") + "칸 (" + sec(d.numOr("pullTicks", 0)) + ") → 폭발 " + d.text("radius") + "칸");
        if ("gravityWell".equals(fn)) out.add("§r" + L + "끌어당김 " + d.text("pull") + "칸 (" + sec(d.numOr("hits", 0) * d.numOr("gap", 0)) + ") · 구속 " + roman(d.numOr("slowAmp", 0)));
        if ("blackHole".equals(fn)) out.add("§r" + L + "빨아들여 띄움 " + d.text("pull") + "칸 (" + sec(d.numOr("hits", 0) * d.numOr("gap", 0)) + ")");
        if (d.truthy("lift")) out.add("§r" + L + "띄움 " + sec(d.numOr("gap", 0)) + " (그 동안 공격 못 함)");
        if (d.truthy("slowTicks")) out.add("§r" + L + "짓눌림: 구속 " + roman(d.numOr("slowAmp", 0)) + " " + sec(d.num("slowTicks")));
        out.add("§r" + L + "보스는 끌리거나 뜨지 않음");
        return out;
    }

    // ------------------------------------------------------------------ 효과 (불붙음 · 기절 · 구속 …)

    private static List<String> effects(Ctx c) {
        Obj d = c.d();
        String fam = c.r().family();
        boolean element = d.truthy("el");
        boolean gravity = "gravity".equals(fam);
        boolean spirit = d.truthy("spirits") && d.list("spirits").size() == 1; // 정령 하나는 정령 줄에
        boolean buff = c.body() || c.strike();
        List<String> e = new ArrayList<>();
        if (c.body()) {
            e.add("지속 " + sec(d.numOr("ticks", 0)));
            if (d.has("speed")) e.add("이동 속도 " + roman(d.numOr("speed", 0)));
            if (d.truthy("statUp")) e.add("모든 스탯 +" + pct(d.num("statUp")) + "%");
            if (d.truthy("steadfast")) e.add("보스 기술에 밀려나지 않음");
        }
        if (d.truthy("air")) e.add("도약 " + sec(d.num("air"))); // 0.49.0 도약 (나는 시간 = 선딜)
        if (!element && !spirit && d.truthy("fire")) e.add("불붙음 " + d.text("fire") + "초");
        if (d.truthy("stun")) e.add("기절 " + sec(d.num("stun")));
        if (!element && !gravity && !spirit && d.truthy("slowTicks")) e.add("구속 " + roman(d.numOr("slowAmp", 0)) + " " + sec(d.num("slowTicks")));
        if (d.truthy("root")) e.add("묶음 " + sec(d.num("root")));
        if (d.truthy("freeze")) e.add("멈춤 " + sec(d.num("freeze")));
        if (!gravity && !spirit && d.truthy("lift")) e.add("띄움");
        if (!gravity && !spirit && d.truthy("pull")) e.add("끌어당김");
        if (d.truthy("knock") || d.truthy("push")) e.add("밀쳐냄");
        if (d.truthy("hide")) e.add("은신 " + sec(d.num("hide")));
        if (d.truthy("speedTicks")) e.add("빨라짐 " + sec(d.num("speedTicks")));
        if (!buff && d.truthy("below") && d.truthy("bonus")) e.add("체력 " + pct(d.num("below")) + "% 이하 적 ×" + d.text("bonus"));
        double targets = d.numOr("maxTargets", d.numOr("targets", 0));
        if (targets > 0 && !"bloodBrand".equals(c.fn())) e.add("최대 " + n(targets) + "명");
        if (d.truthy("reduce")) e.add("받는 피해 -" + pct(d.num("reduce")) + "%" + (!buff && d.truthy("ticks") ? " (" + sec(d.num("ticks")) + ")" : ""));
        // 0.49.0 유틸: 받는 피해 증가 표식 · 가하는 피해 증가 · 끌어모음
        if (d.truthy("vuln")) e.add("적 받는 피해 +" + pct(d.num("vuln")) + "% (" + sec(d.numOr("vulnTicks", 0)) + ")");
        if (d.truthy("buff")) e.add("가하는 피해 +" + pct(d.num("buff")) + "% (" + sec(d.numOr("buffTicks", 0)) + ")");
        if (d.truthy("taunt")) e.add("둘레 " + d.text("taunt") + "칸 끌어모음");
        return e;
    }

    // ------------------------------------------------------------------ 계수 (그대로)

    /** 2026-12-05 스탯 역할 2판: 룬 위력 줄 (계수 줄 대신 — 새 룬은 줄 없음) */
    public static final String LEVEL_LINE = "§r" + L + "피해 = 레벨 비례 (스탯과 상관없음)";

    private static List<String> coefLines(Runes.Rune r) {
        Obj f = FAMILIES.objOrNull(r.family());
        List<String> out = new ArrayList<>();
        if (f != null && f.truthy("set")) return out; // 2026-11-17 새 룬: 스탯 줄 없음 (사용자 "표시를 없애")
        if (f != null && f.truthy("mix")) {
            out.add("§r" + L + "적용 = 마력 + 힘·민첩 × " + Js.str(f.obj("coef").numOr("str", 1)));
            out.add("§r" + L + "마력 " + Js.str(f.numOr("ratio", 1)) + " : 힘·민첩 1 → 최대 " + N + "+" + pct(f.num("mix")) + "%");
            String kind = r.def().strOrNull("kind");
            out.add("§r" + L + "피해 종류: " + ("magic".equals(kind) ? "마력(마법)" : "sword".equals(kind) ? "검(공격)" : "검(공격) + 마력(마법)"));
        } else if (f != null && f.truthy("best")) {
            out.add("§r" + L + "적용 = 가장 높은 스탯 × 1.0");
        } else if (f != null && f.truthy("sum")) {
            out.add("§r" + L + "적용 = 네 스탯의 합 × " + Js.toFixed(f.obj("coef").numOr("int", 1), 1));
        } else {
            out.add("§r" + L + Runes.coefText(r.family()) + " · 다른 스탯 " + RUNE.text("offStat"));
        }
        return out;
    }

    // ------------------------------------------------------------------ 초월 돌파 (3 · 6돌)

    private static List<String> tiers(Ctx c) {
        Runes.Rune r = c.r();
        boolean trans = RuneBreak.tiered(r);
        RuneBreak.Awaken aw = RuneBreak.awakenOf(r);
        if (!trans && aw == null) return List.of();
        String fn = r.def().str("fn");
        List<String> out = new ArrayList<>();
        StringJoiner ts = new StringJoiner(" · ");
        for (int t : RuneBreak.tiers()) ts.add(t + "돌");
        out.add("§r§6" + (aw != null ? "돌파 특성 · 각성 " : "초월 돌파 ") + D + "(" + ts + ")");
        Map<String, Double> cur = new LinkedHashMap<>();
        for (int t : RuneBreak.tiers()) {
            boolean on = c.lv() >= t;
            String body = on ? N : L;
            String num = on ? "§e" : N;
            Obj dt = RuneBreak.defAll(r, t);
            double tot = c.strike() || c.body() ? 0 : Runes.runeTotalMult(dt);
            List<String> parts = new ArrayList<>();
            // 2026-12-28 돌파 다양화: 단계 이름 · 풀이 · 모듈 피해 (그 단계 총 피해의 몫)
            RuneBreak.Tier tier = aw == null ? null : aw.tiers().get(t);
            if (tier != null) {
                // 이름 · 모듈 피해만 (풀이는 게임의 펼친 줄 — RuneBreak.tierLines: 이 자세한 줄은 계산 확인용이라 22줄 안)
                parts.add((on ? "§6" : "") + RuneBreak.tierTitle(tier) + body);
                double sh = RuneBreak.tierShare(tier);
                double base = c.strike() ? strikeTotal(dt) : Runes.runeTotalMult(dt);
                if (sh > 0 && base > 0) parts.add("피해 " + num + dmg(c, sh * base, t) + body);
            }
            if (tot > 0 && trans) parts.add("총 피해 " + num + dmg(c, tot, t) + body);
            if (Runes.isGrace(dt)) parts.add("가호 " + num + graceText(dt, c.applied(), t) + body);
            if (Runes.isBrand(dt)) parts.add("낙인 " + num + brandText(dt, c.applied(), t) + body);
            for (RuneBreak.Change ch : trans ? RuneBreak.changes(r, t) : List.<RuneBreak.Change>of()) {
                String txt = ch.text();
                if (txt == null || txt.isEmpty()) continue;
                Double from = cur.containsKey(ch.key()) ? cur.get(ch.key()) : r.def().numOrNull(ch.key());
                if (from == null) from = ch.base();
                boolean upgrade = txt.contains("위력 ×{from} → ×{to}");
                if (upgrade && TOTAL_KEYS.contains(ch.key()) && tot > 0) continue; // 그 단계의 총 피해로
                if (upgrade) txt = txt.replace("위력 ×{from} → ×{to}", dmg(c, from == null ? 0 : from, t) + " → " + dmg(c, ch.to(), t));
                txt = txt.replace("위력 ×{to}", dmg(c, ch.to(), t));
                txt = txt.replace("{from}", from == null ? "?" : n(from / ch.div())).replace("{to}", n(ch.to() / ch.div())).replace("위력", "피해");
                parts.add(txt);
            }
            if (trans) for (RuneBreak.Change ch : RuneBreak.changes(r, t)) cur.put(ch.key(), ch.to());
            RuneBreak.Extra ex = trans ? RuneBreak.extra(fn) : null;
            if (ex != null && ex.at() == t && "echo".equals(ex.type())) {
                parts.add("◆ " + ex.text().replace("위력 {mult}%", num + dmg(c, tot * ex.mult(), t) + body));
            }
            // 2026-11-29 피해를 나누는 6돌 전용 연출 (쌍둥이 문 twin · 한 번 더 again — 총 피해는 그대로) 은 보기 전용이 아니라 툴팁에도 한 줄
            // (그 단계에 이르면 나눔 줄이 같은 조각 이름을 보여 줌 — 이르기 전 단계 줄에만)
            if (ex != null && ex.at() == t && !on && "finale".equals(ex.type()) && (dt.numOr("twin", 0) > 0 || dt.numOr("again", 0) > 0)) {
                String name = ex.text();
                int cut = name.indexOf(" — ");
                parts.add("◆ " + (cut > 0 ? name.substring(0, cut) : name)); // 이름만 (풀이는 나눔 줄 · 돌파 단계 줄 — 툴팁 20줄 안)
            }
            List<String> lines = wrap(parts, LINE_MAX);
            for (int i = 0; i < lines.size(); i++) {
                String head = i == 0 ? (on ? "§6" + RuneBreak.STAR : L + RuneBreak.STAR_EMPTY) + t + "돌 " : "     ";
                out.add("§r" + (on ? "§6" : L) + head + body + lines.get(i));
            }
        }
        return out;
    }

    /** 평타 강화 룬의 총 배율 (평타마다 bonus × hits) */
    private static double strikeTotal(Obj d) {
        return d.numOr("bonus", 0) * d.numOr("hits", 1);
    }

    /** 단계의 가호 세기 ("26%" — 가하는 피해 · 받는 피해가 다르면 "+26% · -24%", 스탯을 모르면 돌파 계수 "×1.3") */
    private static String graceText(Obj dt, double applied, int t) {
        if (Double.isNaN(applied)) return RuneBreak.coefText(t);
        String up = pct(Runes.graceUp(dt, applied));
        String cut = pct(Runes.graceCut(dt, applied));
        return up.equals(cut) ? up + "%" : "+" + up + "% · -" + cut + "%";
    }

    /** 단계의 낙인 세기 (가호와 같은 모양) */
    private static String brandText(Obj dt, double applied, int t) {
        if (Double.isNaN(applied)) return RuneBreak.coefText(t);
        String up = pct1(Runes.brandUp(dt, applied));
        String cut = pct1(Runes.brandCut(dt, applied));
        return up.equals(cut) ? up + "%" : "+" + up + "% · -" + cut + "%";
    }

    // ------------------------------------------------------------------ 줄 나누기

    /** 조각들을 " · " 로 이어 줄로 (색 코드를 뺀 글자 수 max 까지) */
    static List<String> wrap(List<String> parts, int max) {
        List<String> lines = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        int len = 0;
        for (String p : parts) {
            int pl = plain(p).length();
            if (len > 0 && len + 3 + pl > max) {
                lines.add(cur.toString());
                cur.setLength(0);
                len = 0;
            }
            if (len > 0) {
                cur.append(" · ");
                len += 3;
            }
            cur.append(p);
            len += pl;
        }
        if (len > 0) lines.add(cur.toString());
        return lines;
    }

    /** 합 조각들을 " + " 로 이어 줄로 (이어지는 줄은 "+ " 로 시작) */
    static List<String> wrapSum(List<String> parts, int max) {
        List<String> lines = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String p : parts) {
            if (cur.length() == 0) {
                cur.append(lines.isEmpty() ? p : "+ " + p);
            } else if (plain(cur.toString()).length() + 3 + plain(p).length() > max) {
                lines.add(cur.toString());
                cur.setLength(0);
                cur.append("+ ").append(p);
            } else {
                cur.append(" + ").append(p);
            }
        }
        if (cur.length() > 0) lines.add(cur.toString());
        return lines;
    }

    /** 색 코드 (§x) 를 뺀 글자 */
    public static String plain(String s) {
        return s.replaceAll("§.", "");
    }
}
