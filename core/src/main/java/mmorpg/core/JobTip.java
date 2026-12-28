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
            String countKey = numOf(d, key + "s") != null ? key + "s" : key.equals("mult") && numOf(d, "hits") != null ? "hits" : null;
            if (countKey == null) continue;
            double n = numOf(d, countKey);
            if (n >= 2 && n == Math.floor(n) && n <= 40) {
                terms.add(new double[] {v, n});
                paired.add(key);
                paired.add(countKey);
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
        // 3) 남은 숫자 하나 (마무리 · 폭발 · 일섬 …)
        for (String key : d.keys()) {
            if (key.startsWith("_") || paired.contains(key) || NON.contains(key)) continue;
            Double v = numOf(d, key);
            if (v != null && v > 0 && v <= total + 1e-9) terms.add(new double[] {v, 1});
        }
        // 합이 total 과 맞는 묶음 (작은 것부터 — 다섯 항까지)
        int n = Math.min(terms.size(), 14);
        for (int size = 1; size <= Math.min(5, n); size++) {
            List<double[]> hit = pick(terms.subList(0, n), size, 0, total, new ArrayList<>());
            if (hit != null) {
                List<double[]> out = new ArrayList<>(hit);
                out.sort((a, b) -> Boolean.compare(a[1] <= 1, b[1] <= 1)); // 연타 먼저 · 한 방 (마무리) 뒤
                return out;
            }
        }
        return List.of(new double[] {total, 1});
    }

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
    static String pct(Jobs.Job j, Jobs.Skill k, int up, double m) {
        double kk = SkillBase.enabled() ? SkillBase.job(j == null ? null : j.id()) : 1;
        return SkillBase.pct(kk, m * Jobs.damageScale(k) * Jobs.upMult(up)) + "%";
    }

    /** 피해량 글 ("95%×8 + 300%") — 피해가 없으면 null */
    public static String damageText(Jobs.Job j, Jobs.Skill k, int up) {
        List<double[]> ps = parts(k);
        if (ps.isEmpty()) return null;
        StringBuilder b = new StringBuilder();
        for (double[] p : ps) {
            if (b.length() > 0) b.append(" + ");
            b.append(pct(j, k, up, p[0]));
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
        List<String> out = new ArrayList<>();
        if (k == null) return out;
        out.add(L + "분류: " + N + "직업 스킬 " + D + "· " + N + (j == null ? "" : j.name()) + D + " · " + L + Jobs.slotRole(k));
        String desc = k.desc() == null ? "" : k.desc().replaceAll("§.", "").strip();
        if (!desc.isEmpty() && !desc.endsWith(".") && !desc.endsWith("!") && !desc.endsWith("?")) desc += ".";
        List<String> sentence = new ArrayList<>();
        if (!desc.isEmpty()) sentence.add(desc);
        String dmg = damageText(j, k, up);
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
