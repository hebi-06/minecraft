package mmorpg.core;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 2026-12-28 직업 스킬 설명 새 형식 (사용자 "저런식으로 직업스킬도 설명 바꾸고 싶음" — 룬 RuneTip 과 같은 틀): 분류 · 설명 (+ 속성 문장) · 쿨타임 · 피해량 (공격력 · 마력
 * 100% 기준 % — core SkillBase 직업 맞춤 값 × 배율 × 피해 배율 × 강화 계수, 치명타는 따로) · 추가 옵션 (펼치면 지금 값 · 유틸) · 강화 별.
 * 피해량의 나눔 (연타 × 타 수 + 마무리) 은 스킬 정의에서 찾음 ({@link #parts}) — 합이 배율 합 (total) 과 맞지 않으면 한 덩이.
 */
public final class JobTip {
    private JobTip() {}

    private static final String L = "§7";
    private static final String N = "§f";
    private static final String D = "§8";
    static final int LINE_MAX = 30;

    /** 피해가 아닌 숫자 키 (틱 · 칸 · 비율 · 셈 …) — 나눔을 찾을 때 뺌 */
    private static final Set<String> NON = Set.of("cd", "t", "w", "slot", "total", "unlock", "gap", "every", "delay", "first", "after", "radius", "range", "width",
            "cone", "dist", "speed", "ticks", "hopTicks", "finalDelay", "plantAt", "eruptAt", "splitAt", "finalAt", "pull", "lift", "knock", "slowTicks", "stun", "root",
            "duration", "dur", "reduce", "heal", "shield", "scale", "time", "reach", "height", "size", "angle", "turns", "life", "charge", "hold", "cost", "hp",
            "window", "chain", "marks", "stacks", "max", "min", "rate", "chance", "crit", "buff", "share", "lead", "spacing", "steps", "leech", "leechMax", "targets",
            "landRadius", "finalRadius", "dashTicks", "leapTicks", "pierceWidth", "near", "len", "per", "drainRadius", "slow", "taunt", "armor", "regen");

    /** 피해 나눔 [{한 타 배율, 타 수}] (배율 합 = total — 못 찾으면 [{total, 1}], 피해가 없으면 빈 목록) */
    public static List<double[]> parts(Jobs.Skill k) {
        List<double[]> none = List.of();
        if (k == null || !(k.total() > 0)) return none;
        Obj d = k.def();
        double total = k.total();
        List<double[]> terms = new ArrayList<>();
        Set<String> paired = new LinkedHashSet<>();
        // 1) 값 · 셈 짝 (bolt · bolts, hit · hits, lap · laps, leap · leaps …) · mult × hits
        for (String key : d.keys()) {
            if (key.startsWith("_")) continue;
            Double v = numOf(d, key);
            if (v == null || !(v > 0)) continue;
            String countKey = numOf(d, key + "s") != null ? key + "s" : numOf(d, key + "es") != null ? key + "es"
                    : key.equals("mult") && numOf(d, "hits") != null ? "hits" : null;
            if (countKey == null) continue;
            double n = numOf(d, countKey);
            if (n >= 2 && n == Math.floor(n) && n <= 40) {
                terms.add(new double[] {v, n});
                // 2026-12-28 물결 · 차례 (thrust × thrusts × waves — 창술사 궁극기)
                for (String w : ROUNDS) {
                    Double r = numOf(d, w);
                    if (r != null && r >= 2 && r == Math.floor(r) && n * r <= 60) terms.add(new double[] {v, n * r});
                }
                paired.add(key);
                paired.add(countKey);
            }
        }
        // 1-2) 값 · 셈 낱말 짝 (venom × ticks · petal × volleys — 이름이 달라도 셈 낱말이면)
        for (String c : COUNTS) {
            Double n = numOf(d, c);
            if (n == null || n < 2 || n != Math.floor(n) || n > 40 || paired.contains(c)) continue;
            for (String key : d.keys()) {
                if (key.equals(c) || paired.contains(key) || !valueKey(d, key, false)) continue;
                Double v = numOf(d, key);
                if (v != null && v > 0 && v * n <= total + 1e-9) terms.add(new double[] {v, n});
            }
        }
        // 2) 숫자 목록 (hits · beats · slashes · beam …): 같은 값끼리 묶음
        for (String key : d.keys()) {
            if (key.startsWith("_") || paired.contains(key)) continue;
            List<Double> list = numbersOf(d, key);
            if (list == null || list.isEmpty() || list.size() > 40) continue;
            int i = 0;
            while (i < list.size()) {
                int j = i;
                while (j + 1 < list.size() && Math.abs(list.get(j + 1) - list.get(i)) < 1e-9) j++;
                if (list.get(i) > 0) terms.add(new double[] {list.get(i), j - i + 1});
                i = j + 1;
            }
            paired.add(key);
        }
        // 3) 남은 숫자 하나 (마무리 · 폭발 · 일섬 …) — 시각 · 거리 키 (…At · …Range …) 는 빼고, 제 시각 키 (pull · pullAt) 가 있으면 피해
        for (String key : d.keys()) {
            if (paired.contains(key) || !valueKey(d, key, false)) continue;
            Double v = numOf(d, key);
            if (v != null && v > 0 && v <= total + 1e-9) terms.add(new double[] {v, 1});
        }
        // 합이 total 과 맞는 묶음 (작은 것부터 — 다섯 항까지)
        List<double[]> hit = search(terms, total);
        if (hit != null) return tidy(hit);
        // 둘째 판: 보통 피해가 아닌 이름이어도 소수인 값 (arcmage_chain 의 first 1.4 — 첫 번개) 을 넣어 봄
        List<double[]> loose = new ArrayList<>(terms);
        for (String key : d.keys()) {
            if (paired.contains(key) || valueKey(d, key, false) || !valueKey(d, key, true)) continue;
            Double v = numOf(d, key);
            if (v != null && v > 0 && v <= total + 1e-9) loose.add(new double[] {v, 1});
        }
        hit = search(loose, total);
        if (hit != null) return tidy(hit);
        // 2026-12-28 한 값의 정수 배 (폭발 1.2 → 합 2.4 = 두 번)
        for (String key : d.keys()) {
            // 셈 낱말 (volleys · hits · slashes … — s 로 끝남) 은 값이 아님
            if (!valueKey(d, key, false) || key.endsWith("s")) continue;
            Double v = numOf(d, key);
            if (v == null || !(v > 0) || v >= total) continue;
            double times = total / v;
            if (Math.abs(times - Math.round(times)) < 1e-9 && Math.round(times) >= 2 && Math.round(times) <= 12) return List.of(new double[] {v, Math.round(times)});
        }
        return List.of(new double[] {total, 1});
    }

    /** 합이 total 과 맞는 묶음 (작은 것부터 — 다섯 항까지) */
    static List<double[]> search(List<double[]> terms, double total) {
        int n = Math.min(terms.size(), 18);
        for (int size = 1; size <= Math.min(5, n); size++) {
            List<double[]> hit = pick(terms.subList(0, n), size, 0, total, new ArrayList<>());
            if (hit != null) return hit;
        }
        return null;
    }

    /**
     * 피해 값이 될 수 있는 키인지: 시각 · 거리 · 시간 꼬리 (…At · …For · …Range · …Radius · …Ticks · …Width · …Delay · …Up · …Max · …Min) 는 아님,
     * 제 시각 키가 있으면 (pull + pullAt · after + afterAt) 피해, NON 이름은 loose 일 때만 소수 값 (틱 · 칸 셈은 보통 정수)
     */
    static boolean valueKey(Obj d, String key, boolean loose) {
        if (key.startsWith("_") || COUNTS.contains(key) || ROUNDS.contains(key) || NEVER.contains(key)) return false;
        for (String tail : TAILS) if (key.endsWith(tail) && key.length() > tail.length()) return false;
        if (d.has(key + "At")) return true;
        if (!NON.contains(key)) return true;
        Double v = numOf(d, key);
        return loose && v != null && v != Math.floor(v) && !key.equals("radius") && !key.equals("range") && !key.equals("width");
    }

    /** 피해 합 · 재사용 · 시간 · 칸 — 어느 판에서도 값이 아님 */
    static final Set<String> NEVER = Set.of("total", "cd", "t", "w", "unlock", "slot", "radius", "range", "width", "dist", "reach", "speed", "dur", "duration", "life");

    static final List<String> TAILS = List.of("At", "For", "Range", "Radius", "Ticks", "Width", "Delay", "Up", "Max", "Min", "Height", "Every");

    /** 같은 한 타 값끼리 합치고 (81%×4 + 81% + 81% → 81%×6) 연타 먼저 · 한 방 (마무리) 뒤 */
    static List<double[]> tidy(List<double[]> hit) {
        List<double[]> out = new ArrayList<>();
        for (double[] h : hit) {
            double[] same = null;
            for (double[] o : out) if (Math.abs(o[0] - h[0]) < 1e-9) same = o;
            if (same != null) same[1] += h[1];
            else out.add(new double[] {h[0], h[1]});
        }
        out.sort((a, b) -> Boolean.compare(a[1] <= 1, b[1] <= 1));
        return out;
    }

    /** 셈 낱말 (값 키와 이름이 달라도 몇 번인지) · 물결 · 차례 (짝 전체를 되풀이) */
    static final Set<String> COUNTS = Set.of("ticks", "volleys", "beats", "pulses");
    static final Set<String> ROUNDS = Set.of("waves", "rounds");

    /** 숫자면 그 값 (아니면 null — 글자 · 목록 · 참거짓) */
    static Double numOf(Obj d, String key) {
        return d.get(key) instanceof Number n && !(n instanceof Byte) ? n.doubleValue() : null;
    }

    /** 숫자만 든 목록이면 그 값들 (아니면 null) */
    static List<Double> numbersOf(Obj d, String key) {
        if (!(d.get(key) instanceof List<?> l) || l.isEmpty()) return null;
        List<Double> out = new ArrayList<>();
        for (Object o : l) {
            if (!(o instanceof Number n)) return null;
            out.add(n.doubleValue());
        }
        return out;
    }

    private static List<double[]> pick(List<double[]> terms, int size, int from, double left, List<double[]> cur) {
        if (size == 0) return Math.abs(left) < 1e-6 ? new ArrayList<>(cur) : null;
        for (int i = from; i < terms.size(); i++) {
            double[] t = terms.get(i);
            double v = t[0] * t[1];
            if (v > left + 1e-6) continue;
            cur.add(t);
            List<double[]> r = pick(terms, size - 1, i + 1, left - v, cur);
            cur.remove(cur.size() - 1);
            if (r != null) return r;
        }
        return null;
    }

    /** 배율 m → "N%" (공격력 · 마력 100% 기준 — 직업 맞춤 값 · 피해 배율 · 강화 계수까지) */
    static String pct(Jobs.Job j, Jobs.Skill k, int up, double m, double jobK) {
        // 0.51.9: 보는 사람의 맞춤 값 (예전 위력 ÷ 지금 바탕) 이 있으면 그것, 없으면 표 (기준 빌드)
        double kk = Double.isFinite(jobK) && jobK > 0 ? jobK : SkillBase.enabled() ? SkillBase.job(j == null ? null : j.id()) : 1;
        return SkillBase.pct(kk, m * Jobs.damageScale(k) * Jobs.upMult(up)) + "%";
    }

    /** 피해량 글 ("95%×8 + 300%") — 피해가 없으면 null */
    public static String damageText(Jobs.Job j, Jobs.Skill k, int up) {
        return damageText(j, k, up, Double.NaN);
    }

    /** jobK = 보는 사람의 맞춤 값 (NaN 이면 표) */
    public static String damageText(Jobs.Job j, Jobs.Skill k, int up, double jobK) {
        List<double[]> ps = parts(k);
        if (ps.isEmpty()) return null;
        StringBuilder b = new StringBuilder();
        for (double[] p : ps) {
            if (b.length() > 0) b.append(" + ");
            b.append(pct(j, k, up, p[0], jobK));
            if (p[1] > 1) b.append("×").append(Js.str(p[1]));
        }
        return b.toString();
    }

    /** 속성 낱말 (원소 스킬이면 "§c불 속성", 아니면 "§f무 속성") */
    static String elementWord(Jobs.Skill k) {
        String el = k.def().strOrNull("elem");
        if (el == null) el = k.def().strOrNull("element");
        String label = el == null ? null : Elements.label(el);
        return label == null ? N + "무 속성" : label + " 속성";
    }

    /**
     * 설명 줄 (§ 색 코드). up = 강화 단계, expanded = 펼침 (Shift + 우클릭 — fabric TipToggle), extra = 펼친 줄 끝에 덧붙일 줄 (잠김 · 재사용 대기 …).
     */
    public static List<String> lines(Jobs.Job j, Jobs.Skill k, int up, boolean expanded) {
        return lines(j, k, up, expanded, Double.NaN);
    }

    /** jobK = 보는 사람의 맞춤 값 (예전 위력 ÷ 지금 바탕 — fabric JobSystem.tipK, NaN 이면 표) */
    public static List<String> lines(Jobs.Job j, Jobs.Skill k, int up, boolean expanded, double jobK) {
        List<String> out = new ArrayList<>();
        if (k == null) return out;
        out.add(L + "분류: " + N + "직업 스킬 " + D + "· " + N + (j == null ? "" : j.name()) + D + " · " + L + Jobs.slotRole(k));
        String desc = k.desc() == null ? "" : k.desc().replaceAll("§.", "").strip();
        if (!desc.isEmpty() && !desc.endsWith(".") && !desc.endsWith("!") && !desc.endsWith("?")) desc += ".";
        List<String> sentence = new ArrayList<>();
        if (!desc.isEmpty()) sentence.add(desc);
        String dmg = damageText(j, k, up, jobK);
        if (dmg != null) sentence.add(elementWord(k) + L + " 피해를 입힌다.");
        for (String l : RuneTip.wrap(sentence, LINE_MAX)) out.add(L + l);
        out.add("");
        out.add(L + "쿨타임: " + N + Js.str(Math.round(k.cd() * 10) / 10.0) + "s");
        if (dmg != null) out.add(L + "피해량: " + N + dmg);
        out.add("");
        if (expanded) {
            out.add(RuneTip.MORE_OPEN);
            List<String> now = Jobs.upNow(k, up);
            if (!now.isEmpty()) out.add(L + "지금: " + N + String.join(D + " · " + N, now));
            List<String> utils = new ArrayList<>();
            for (String u : Jobs.utils(k)) utils.add(Jobs.utilName(u));
            if (!utils.isEmpty()) out.add(L + "효과: " + N + String.join(D + " · " + N, utils));
            if (now.isEmpty() && utils.isEmpty()) out.add(D + "(더 볼 것 없음)");
        } else out.add(RuneTip.MORE_CLOSED);
        out.add("");
        out.add("§6" + Jobs.upStars(up) + " §e+" + up + D + " / " + Jobs.upMax());
        return out;
    }
}
