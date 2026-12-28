package mmorpg.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 룬 돌파 계산 시험 (JUnit 없이 main — check-core.sh): rune_break.json 의 모양 (6돌 · +10% · 초월 16종 3 · 6돌), 계수, 합치기, 갈기 값,
 * 단계별 정의 (초월 강화 · 회복 · 보호막 × 계수, 보호막 상한은 그대로), 글자 (별 · 이름표 · 바뀌는 값 · 설명 줄). 하나라도 틀리면 종료 코드 1.
 */
public final class RuneBreakTest {
    private RuneBreakTest() {}

    private static final List<String> BAD = new ArrayList<>();
    private static int ok;

    private static void check(boolean cond, String what) {
        if (cond) ok++;
        else BAD.add(what);
    }

    private static void near(double a, double b, String what) {
        check(Math.abs(a - b) < 1e-9, what + " (" + a + " vs " + b + ")");
    }

    private static Runes.Rune rune(String family, String grade) {
        return Runes.parseRune(Runes.runeId(family, grade));
    }

    /** 색 코드를 뺀 글자 */
    private static String plain(String s) {
        return s.replaceAll("§.", "");
    }

    public static void main(String[] argv) {
        // 데이터
        check(RuneBreak.max() == 6, "max 6");
        near(RuneBreak.perLevel(), 0.1, "perLevel");
        check(RuneBreak.tiers().equals(List.of(3, 6)), "tiers " + RuneBreak.tiers());
        // 2026-11-28 지원 룬 다섯: 가하는 피해 buffUp · 받는 피해 buffCut · 공격 속도 haste 도 돌파 계수
        check(RuneBreak.scaleKeys().equals(List.of("heal", "shield", "graceUp", "graceCut", "gracePer", "graceCap", "brandUp", "brandCut", "brandPer", "brandCap", "buffUp",
                "buffCut", "haste")), "scale keys " + RuneBreak.scaleKeys());

        // 계수
        near(RuneBreak.coef(0), 1, "coef 0");
        near(RuneBreak.coef(3), 1.3, "coef 3");
        near(RuneBreak.coef(6), 1.6, "coef 6");
        near(RuneBreak.coef(9), 1.6, "coef clamps at 6");
        near(RuneBreak.coef(-2), 1, "coef clamps at 0");
        check(RuneBreak.coefText(3).equals("×1.3") && RuneBreak.coefText(0).equals("×1"), "coef text " + RuneBreak.coefText(3));

        // 합치기: 남는 룬 + 재료 + 1 ≤ 6
        check(RuneBreak.canMerge(0, 0) && RuneBreak.merged(0, 0) == 1, "0 + 0 → 1");
        check(RuneBreak.canMerge(3, 2) && RuneBreak.merged(3, 2) == 6, "3 + 2 → 6");
        check(RuneBreak.canMerge(5, 0) && RuneBreak.merged(5, 0) == 6, "5 + 0 → 6");
        check(!RuneBreak.canMerge(3, 3), "3 + 3 refused (7)");
        check(!RuneBreak.canMerge(6, 0), "6 + 0 refused");
        check(!RuneBreak.canMerge(-1, 0), "negative refused");

        // 갈기 값: 룬 하나 값 × (1 + 단계)
        Runes.Rune meteor = rune("int", "transcend");
        Runes.Rune common = rune("str", "common");
        near(RuneBreak.grindValue(meteor, 0), 50, "transcend 0 grind");
        near(RuneBreak.grindValue(meteor, 3), 200, "transcend 3 grind");
        near(RuneBreak.grindValue(common, 6), 7, "common 6 grind");

        // 연출 단계
        check(RuneBreak.fxTier(0) == 0 && RuneBreak.fxTier(2) == 0, "no fx below 3");
        check(RuneBreak.fxTier(3) == 3 && RuneBreak.fxTier(5) == 3, "fx 3 at 3..5");
        check(RuneBreak.fxTier(6) == 6, "fx 6 at 6");
        check(RuneBreak.fx(0) == null, "fx 0 = none");
        RuneBreak.Fx f3 = RuneBreak.fx(3);
        RuneBreak.Fx f6 = RuneBreak.fx(6);
        check(f3 != null && f3.edge() == 0 && !f3.awaken() && f3.skyTicks() == 1 && f3.skyDist() == 1, "fx 3 = the plain sky + flash");
        check(f6 != null && f6.edge() > 0 && f6.awaken() && f6.skyTicks() > 1 && f6.skyDist() < 1 && f6.flashHold() > 0, "fx 6 = deeper, edge glow, awaken");

        // 2026-12-28 돌파 다양화 (사용자 "룬 돌파 한 애들이 너무 똑같은 패턴으로 쎄지고 있다 … 다양하게 쎄지게" — 룬마다 고유 3돌 특성 · 6돌 각성):
        // 영웅 · 초월 · 한정 룬 모두 돌파가 있고, 단계의 총 피해는 예전 그대로 (모듈이 본 피해에서 덜어 넣음), 본 피해는 단계가 올라도 거의 줄지 않음
        Set<String> known = Set.of("dot", "brand", "after", "bolt", "stun", "slow", "root", "lift", "pull", "leech", "chain", "shatter", "guard", "haste", "cleanse",
                "regen", "heal", "bind", "rain", "nova", "vortex", "giant", "cross", "line", "orbit", "pillars", "field", "sky", "clone", "wave");
        Set<String> damageTypes = Set.of("dot", "brand", "after", "bolt", "rain", "nova", "vortex", "giant", "cross", "line", "orbit", "pillars", "field", "sky", "clone",
                "wave");
        Set<String> hitTypes = Set.of("dot", "brand", "after", "bolt", "stun", "slow", "root", "lift", "pull", "leech", "chain", "shatter");
        Set<String> fns = new HashSet<>();
        Set<String> traitTypes = new HashSet<>();
        Set<String> awakenTypes = new HashSet<>();
        Set<String> names6 = new HashSet<>();
        int inScope = 0;
        for (String fam : Runes.ALL_FAMILIES) {
            for (String g : List.of("hero", "transcend")) {
                Runes.Rune t = rune(fam, g);
                if (t == null) continue;
                inScope++;
                String fn = t.def().str("fn");
                check(RuneBreak.awakened(t), fam + " " + g + " " + fn + " has a breakthrough");
                if (!RuneBreak.awakened(t)) continue;
                List<RuneBreak.Tier> ts = RuneBreak.awakenTiers(t);
                check(ts.size() == 2 && ts.get(0).at() == 3 && ts.get(1).at() == 6, fn + " tiers 3 · 6");
                if (fns.add(fn)) {
                    for (RuneBreak.Tier tier : ts) {
                        check(!tier.name().isEmpty() && tier.name().length() <= 10, fn + " " + tier.at() + " name " + tier.name());
                        boolean said = !tier.text().isEmpty() || !RuneBreak.changeTexts(t, tier.at()).isEmpty()
                                || (RuneBreak.extra(fn) != null && RuneBreak.extra(fn).at() == tier.at());
                        check(said, fn + " " + tier.at() + " says what it does");
                        check(!tier.text().contains("{") || tier.text().contains("{pct}"), fn + " text " + tier.text());
                        if (tier.at() == 6) check(names6.add(tier.name()), fn + " awakening name unique " + tier.name());
                        for (RuneBreak.Mod m : tier.mods()) {
                            check(known.contains(m.type()), fn + " module type " + m.type());
                            check(m.share() >= 0 && m.share() <= 0.3 + 1e-9, fn + " share " + m.share());
                            check(m.share() == 0 || damageTypes.contains(m.type()), fn + " " + m.type() + ": share only for damage modules");
                            check(!m.onHit() || hitTypes.contains(m.type()), fn + " " + m.type() + " on hit");
                            check(Set.of("hit", "cast", "first", "end").contains(m.at()), fn + " at " + m.at());
                            check(m.hits() >= 1, fn + " hits");
                            (tier.at() == 3 ? traitTypes : awakenTypes).add(m.type());
                        }
                    }
                }
                // 총 피해: 0 ≤ 3 ≤ 6, 본 피해 + 모듈 = 총 피해, 본 피해는 단계가 올라도 거의 그대로 (모듈은 성장 몫에서)
                double t0 = RuneBreak.total(t, 0), t3 = RuneBreak.total(t, 3), t6 = RuneBreak.total(t, 6);
                check(t3 >= t0 - 1e-9 && t6 >= t3 - 1e-9, fn + " totals grow " + t0 + " " + t3 + " " + t6);
                for (int lv = 0; lv <= 6; lv++) {
                    double s = RuneBreak.share(t, lv);
                    check(s <= 0.35 + 1e-9, fn + " share " + lv + " " + s);
                    near(Runes.runeTotalMult(RuneBreak.def(t, lv)) + s * RuneBreak.total(t, lv), RuneBreak.total(t, lv), fn + " split " + lv);
                    for (RuneBreak.Mod m : RuneBreak.mods(t, lv)) {
                        if (m.share() > 0 && !m.onHit()) near(RuneBreak.modMult(t, lv, m, 0) * m.hits(), m.share() * RuneBreak.total(t, lv), fn + " module mult " + lv);
                    }
                }
                if (t0 > 0) {
                    double main2 = t0 * RuneBreak.coef(2), main3 = RuneBreak.total(t, 3) * (1 - RuneBreak.share(t, 3)) * RuneBreak.coef(3);
                    double main5 = RuneBreak.total(t, 5) * (1 - RuneBreak.share(t, 5)) * RuneBreak.coef(5);
                    double main6 = t6 * (1 - RuneBreak.share(t, 6)) * RuneBreak.coef(6);
                    check(main3 >= main2 - 1e-6, fn + " main 3 ≥ 2: " + main3 + " vs " + main2);
                    check(main6 >= main5 * 0.95, fn + " main 6 ≈≥ 5: " + main6 + " vs " + main5);
                }
                if ("hero".equals(g)) {
                    near(t3, t0, fn + " hero 3 total as before");
                    near(t6, t0, fn + " hero 6 total as before");
                    check(RuneBreak.share(t, 3) == 0, fn + " hero 3: utility trait");
                }
                check(RuneBreak.tierLines(t, 0, false).size() >= 3, fn + " tier lines");
                for (String l : RuneBreak.tierLines(t, 6, false)) check(plain(l).length() <= 40, fn + " line short: " + plain(l));
                for (int tier : RuneBreak.tiers()) {
                    for (String x : RuneBreak.changeTexts(t, tier)) check(!x.contains("{") && !x.contains("?"), fn + " text filled: " + x);
                    // 예전의 똑같은 강화 (범위 · 타수 · 마무리 · 사거리 · 폭 · 길이) 는 피해 성장으로 — 한정 룬 6돌 (전용 연출) · 지원 룬만 남음
                    boolean keep = Runes.LIMITED_ORDER.contains(fam) && tier == 6 || Set.of("undyingPact", "edenBloom", "archangel", "awakening", "worldTreeGrace",
                            "abyssBrand").contains(fn);
                    if (!keep) for (RuneBreak.Change c : RuneBreak.changes(t, tier)) {
                        check(!Set.of("mult", "radius", "range", "hits", "crush", "length", "width", "splash", "rainRadius").contains(c.key()),
                                fn + " " + tier + " no generic " + c.key());
                    }
                }
            }
        }
        check(inScope == 75, "75 hero · transcend · limited runes " + inScope);
        check(fns.equals(new HashSet<>(RuneBreak.awakenFns())), "awaken fns = the in-scope runes " + RuneBreak.awakenFns().size());
        check(traitTypes.size() >= 14, "3 tier: many kinds " + traitTypes);
        check(awakenTypes.size() >= 14, "6 tier: many shapes " + awakenTypes);
        check(!RuneBreak.awakened(common) && !RuneBreak.awakened(rune("str", "rare")) && !RuneBreak.awakened(rune("int", "noble")), "not below hero");
        check(!RuneBreak.tiered(common) && !RuneBreak.tiered(rune("int", "hero")), "only transcend is tiered (screen color)");
        for (String fam : Runes.ALL_FAMILIES) {
            Runes.Rune t = rune(fam, "transcend");
            if (t != null) check(RuneBreak.tiered(t), fam + " transcend tiered");
        }

        // 단계별 정의 — 메테오: 3돌 총 39 (예전 33 + 불바다 6) · 6돌 50 (44 + 6), 범위는 그대로 6칸, 불붙음 · 기절은 그대로
        check(RuneBreak.def(meteor, 0) == meteor.def() && RuneBreak.leveled(meteor, 0) == meteor, "0 = original");
        near(RuneBreak.total(meteor, 3), 39, "meteor 3 total 39");
        near(RuneBreak.total(meteor, 6), 50, "meteor 6 total 50");
        near(RuneBreak.def(meteor, 3).num("mult"), 39 * 0.9, "meteor 3 main 90% (잔불 10%)");
        near(RuneBreak.def(meteor, 6).num("mult"), 50 * 0.7, "meteor 6 main 70% (잔불 10% · 유성우 20%)");
        near(RuneBreak.def(meteor, 6).num("radius"), 6, "meteor 6: radius as before (no generic growth)");
        near(RuneBreak.def(meteor, 3).num("fire"), 8, "meteor 3: fire 8");
        near(RuneBreak.def(meteor, 6).num("fire"), 12, "meteor 6: fire 12");
        near(RuneBreak.def(meteor, 6).num("stun"), 20, "meteor 6 stun 20 ticks");
        check(RuneBreak.def(meteor, 5).numOrNull("stun") == null, "meteor 5: no stun");
        check(RuneBreak.def(meteor, 6).numOrNull("burnZone") == null, "meteor: burn zone became the 3 trait");
        near(RuneBreak.def(meteor, 5).num("lift"), 0.9, "meteor 5: lift 0.9");
        check(RuneBreak.def(meteor, 6).str("fn").equals("meteor") && RuneBreak.def(meteor, 6).str("name").equals("메테오"), "other keys kept");
        check(RuneBreak.changeTexts(meteor, 3).equals(List.of("불붙음 5 → 8초")), "meteor 3 text " + RuneBreak.changeTexts(meteor, 3));
        check(RuneBreak.changeTexts(meteor, 6).equals(List.of("불붙음 8 → 12초", "맞은 적 기절 1초")), "meteor 6 text " + RuneBreak.changeTexts(meteor, 6));
        RuneBreak.Tier m3 = RuneBreak.awakenTiers(meteor).get(0), m6 = RuneBreak.awakenTiers(meteor).get(1);
        check(m3.name().equals("잔불") && m3.mods().get(0).type().equals("dot") && m3.mods().get(0).onHit(), "meteor 3 = 잔불 (burn on hit)");
        check(m6.name().equals("유성우") && m6.mods().get(0).type().equals("rain") && m6.mods().get(0).hits() == 6, "meteor 6 = 유성우 (six meteors)");
        near(RuneBreak.modMult(meteor, 6, m6.mods().get(0), 0), 0.2 * 50 / 6, "meteor 6: each small meteor");
        near(RuneBreak.modMult(meteor, 6, m3.mods().get(0), 7), 7 * 0.1 / 0.7, "meteor 6: burn per hit = hit × 10% ÷ 70%");
        near(RuneBreak.modTotal(meteor, 6, m3.mods().get(0)), 5, "meteor 6: burn total 10% of 50");
        Runes.Rune angel = rune("holy", "transcend");
        near(RuneBreak.def(angel, 6).num("heal"), 0.03 * 1.6, "archangel 6 heal × 1.6");
        near(RuneBreak.def(angel, 6).num("shield"), 0.04 * 1.6, "archangel 6 shield × 1.6");
        near(RuneBreak.def(angel, 6).num("cap"), 0.35, "archangel 6 cap (not scaled)");
        near(RuneBreak.def(angel, 3).num("hits"), 10, "archangel 3 hits 10 (support keeps its steps)");
        Runes.Rune spring = rune("vit", "rare");
        near(RuneBreak.def(spring, 4).num("heal"), 0.14 * 1.4, "lifeSpring 4 heal × 1.4");
        Runes.Rune slam = rune("str", "rare");
        check(RuneBreak.def(slam, 6).keys().equals(slam.def().keys()), "non-awakened: same keys");
        for (String k : slam.def().keys()) {
            if (slam.def().get(k) instanceof Number n) near(RuneBreak.def(slam, 6).num(k), n.doubleValue(), "non-awakened " + k + " kept");
        }
        // 영웅: 3돌 유틸 (피해 그대로) · 6돌 각성 10% (본 피해 90%)
        Runes.Rune titan = rune("str", "hero");
        near(RuneBreak.def(titan, 3).num("mult"), titan.def().num("mult"), "hero 3: main as is");
        near(RuneBreak.def(titan, 6).num("mult"), titan.def().num("mult") * 0.9, "hero 6: main 90%");
        check(RuneBreak.awakenTiers(titan).get(1).name().equals("거신의 망치"), "titan 6 = 거신의 망치");
        Runes.Rune lv = RuneBreak.leveled(meteor, 3);
        check(lv != meteor && lv.id().equals(meteor.id()) && lv.grade().equals("transcend") && lv.cd() == meteor.cd(), "leveled keeps the id · grade · cd");
        near(RuneBreak.total(rune("vit", "transcend"), 3), 2.5 * 10, "undying 3: 10 pulses");

        // 천붕: 예전 6돌 한 번 더 (28%) 는 각성 「천검우」 (검 여섯 — 총 피해 39 × 1.28 그대로) 로
        Runes.Rune fall = rune("str", "transcend");
        Runes.Rune spear = rune("storm", "transcend");
        check(RuneBreak.extra("heavenFall") == null && RuneBreak.extraFor(fall, 6) == null, "heavenFall: no echo now");
        near(RuneBreak.total(fall, 3), 39, "heavenFall 3 total 39");
        near(RuneBreak.total(fall, 6), 39 * 1.28, "heavenFall 6 total 39 × 1.28");
        check(RuneBreak.awakenTiers(fall).get(1).name().equals("천검우"), "heavenFall 6 = 천검우");
        // 뇌신의 창: 6돌 한 번 더 (echo) 는 그대로 — 각성 「쌍뇌창」
        RuneBreak.Extra se = RuneBreak.extraFor(spear, 6);
        check(se != null && "echo".equals(se.type()) && Math.abs(se.mult() - 0.6) < 1e-9 && RuneBreak.extraFor(spear, 5) == null, "thunderSpear echo kept");
        near(RuneBreak.echoDef(spear, 6).num("charge"), 10, "thunderSpear echo charge 10");
        check(RuneBreak.awakenTiers(spear).get(1).name().equals("쌍뇌창"), "thunderSpear 6 = 쌍뇌창");
        near(RuneBreak.def(spear, 3).num("chainCount"), 2, "thunderSpear 3 chains 2");
        check(RuneBreak.changeTexts(spear, 3).contains("연쇄 1 → 2명"), "chain text " + RuneBreak.changeTexts(spear, 3));
        List<String> spearLines = RuneBreak.tierLines(spear, 6, false).stream().map(RuneBreakTest::plain).toList();
        check(spearLines.stream().anyMatch(x -> x.trim().startsWith("◆ ")), "echo line in the 6 tier " + spearLines);
        check(RuneBreak.echoDef(meteor, 6) == RuneBreak.def(meteor, 6) || RuneBreak.echoDef(meteor, 6).num("mult") == RuneBreak.def(meteor, 6).num("mult"),
                "no echo: plain def");
        // 한정 룬: 6돌 전용 연출 (finale) 그대로 — 그 이름이 각성 이름
        int finales = 0;
        for (String fam : Runes.LIMITED_ORDER) {
            Runes.Rune t = rune(fam, "transcend");
            RuneBreak.Extra ex = RuneBreak.extra(t.def().str("fn"));
            check(ex != null && "finale".equals(ex.type()), fam + " finale kept");
            if (ex == null) continue;
            finales++;
            check(ex.at() == 6 && ex.mult() == 0 && ex.after() == 0 && ex.set().isEmpty(), fam + " finale at 6 · no damage");
            check(ex.text().startsWith(RuneBreak.awakenTiers(t).get(1).name()), fam + " awakening name = finale name");
            near(RuneBreak.total(t, 3), Runes.runeTotalMult(t.def()) == 0 ? 0 : RuneBreak.total(t, 3), fam + " 3 total");
        }
        check(finales == Runes.LIMITED_ORDER.size(), "a finale for each limited rune " + finales);
        Runes.Rune endless = rune("endless", "transcend");
        near(RuneBreak.total(endless, 3), 42, "endless 3 total 42 (as before)");
        near(RuneBreak.total(endless, 6), 53, "endless 6 total 53 (as before)");
        near(RuneBreak.def(endless, 3).num("hits"), 10, "endless 3: hits as base (no generic growth)");
        near(RuneBreak.def(endless, 6).num("hits"), 14, "endless 6: the finale's own values");
        check(RuneBreak.extraFor(rune("str", "hero"), 6) == null, "no extra for hero");

        // 글자
        check(RuneBreak.stars(2).equals("★★☆☆☆☆") && RuneBreak.stars(6).equals("★★★★★★"), "stars " + RuneBreak.stars(2));
        check(RuneBreak.tag(0).isEmpty() && RuneBreak.tag(3).equals("[3돌]"), "tag " + RuneBreak.tag(3));
        // 3돌 새 효과 (base — 지원 룬은 예전 단계 그대로): 각성 · 광전사 밀려나지 않음, 맹약 즉시 회복, 블랙홀 짓눌림
        near(RuneBreak.def(rune("body", "transcend"), 3).num("steadfast"), 1, "awakening 3 steadfast");
        check(RuneBreak.def(rune("body", "transcend"), 2).numOrNull("steadfast") == null, "awakening 2 no steadfast");
        near(RuneBreak.def(rune("vit", "transcend"), 3).num("instantHeal"), 0.2, "undying 3 instant heal");
        check(RuneBreak.changeTexts(rune("vit", "transcend"), 3).contains("쓸 때 최대 체력 20% 회복"), "undying 3 text");
        near(RuneBreak.def(rune("gravity", "transcend"), 3).num("slowTicks"), 60, "blackHole 3 slow");
        check(Runes.runeLore(RuneBreak.leveled(rune("gravity", "transcend"), 3), false).stream().anyMatch(l -> plain(l).contains("짓눌림: 구속 III 3초")),
                "blackHole 3 lore shows the crush slow");
        check(Runes.runeLore(RuneBreak.leveled(rune("body", "transcend"), 3), false).stream().anyMatch(l -> plain(l).contains("밀려나지 않음")),
                "awakening 3 lore shows steadfast");
        near(RuneBreak.def(rune("strike", "transcend"), 6).num("cross"), 0.75, "swordGod 6 cross");
        check(RuneBreak.changeTexts(rune("axe", "transcend"), 3).contains("받는 피해 -25 → -30%"), "berserker % " + RuneBreak.changeTexts(rune("axe", "transcend"), 3));
        check(RuneBreak.changeTexts(rune("dex", "transcend"), 3).contains("멈춤 1.5 → 2초"), "shadowless sec " + RuneBreak.changeTexts(rune("dex", "transcend"), 3));
        // 정령왕 강림: 합 32 · 39 · 50 (기준선 그대로 — 예전 정령 공격 · 붕괴 강화는 피해 성장으로), 6돌 붕괴 기절은 그대로
        Runes.Rune king = rune("spirit", "transcend");
        check(king.def().str("fn").equals("spiritKing") && king.def().str("name").equals("정령왕 강림"), "spirit transcend = 정령왕 강림 " + king.def().str("name"));
        check(RuneBreak.changeTexts(king, 6).contains("원소 붕괴에 맞은 적 기절 1.5초"), "spirit king 6 stun " + RuneBreak.changeTexts(king, 6));
        near(Runes.runeTotalMult(king.def()), 32, "spirit king total 32");
        near(RuneBreak.total(king, 3), 39, "spirit king 3 total 39");
        near(RuneBreak.total(king, 6), 50, "spirit king 6 total 50");
        near(RuneBreak.def(king, 6).num("hits"), 4, "spirit king: one attack per spirit at every tier");
        Runes.Rune bers = rune("axe", "transcend");
        near(RuneBreak.total(bers, 3), 39, "berserker 3 total 39");
        near(RuneBreak.total(bers, 6), 50, "berserker 6 total 50");
        check(RuneBreak.changeTexts(bers, 3).stream().noneMatch(x -> x.contains("위력")), "berserker 3: no per-hit power text " + RuneBreak.changeTexts(bers, 3));
        Runes.Rune bersNew = rune("berserker", "transcend");
        near(Runes.runeTotalMult(bersNew.def()), 32, "new berserker 0 total 32 (one slam)");
        near(RuneBreak.total(bersNew, 3), 39, "new berserker 3 total 39");
        near(RuneBreak.total(bersNew, 6), 50, "new berserker 6 total 50");
        check(RuneBreak.changeTexts(bersNew, 3).equals(List.of("광폭화 6 → 8초", "받는 피해 -18 → -27%", "광폭화 동안 밀려나지 않음")),
                "new berserker 3 text " + RuneBreak.changeTexts(bersNew, 3));
        check(RuneBreak.changeTexts(bersNew, 6).equals(List.of("광폭화 8 → 10초", "받는 피해 -27 → -31%")), "new berserker 6 text " + RuneBreak.changeTexts(bersNew, 6));
        near(RuneBreak.total(rune("spiritking", "transcend"), 3), 39, "new spirit king 3 total 39");
        // 2026-11-28 계열의 덮어쓰기 (transcendFamily — 지원 룬 이모탈 오스는 예전 단계 그대로)
        check(RuneBreak.familyOverrides().equals(List.of("immortaloath")), "family overrides " + RuneBreak.familyOverrides());
        for (String f : RuneBreak.familyOverrides()) check(RuneBreak.tiered(rune(f, "transcend")) && Runes.isSet(f), f + ": a tiered set rune");
        Runes.Rune oath = rune("immortaloath", "transcend");
        near(RuneBreak.def(oath, 3).num("ticks"), 180, "immortal oath 3: 9s");
        near(RuneBreak.def(oath, 6).num("ticks"), 220, "immortal oath 6: 11s");
        near(RuneBreak.def(oath, 3).num("instantHeal"), 0.18, "immortal oath 3: instant heal 18%");
        near(RuneBreak.def(oath, 6).num("radius"), 5.5, "immortal oath 6: radius from the fn table");
        double oath0 = Runes.runeTotalMult(oath.def());
        near(oath0, 2.5 * 7, "immortal oath 0: 7 pulses");
        check(Math.abs(RuneBreak.total(oath, 3) / oath0 - 39 / 32.0) < 0.01, "immortal oath 3 on the line " + RuneBreak.total(oath, 3) / oath0);
        check(Math.abs(RuneBreak.total(oath, 6) / oath0 - 50 / 32.0) < 0.02, "immortal oath 6 on the line " + RuneBreak.total(oath, 6) / oath0);
        check(RuneBreak.changeTexts(oath, 3).equals(List.of("맹약 7 → 9초 (회복 · 반격도 더)", "쓸 때 최대 체력 18% 회복")), "immortal oath 3 text " + RuneBreak.changeTexts(oath, 3));
        check(RuneBreak.changeTexts(rune("vit", "transcend"), 3).contains("맹약 8 → 10초 (회복 · 반격도 더)"), "old undying 3 text kept " + RuneBreak.changeTexts(rune("vit", "transcend"), 3));
        near(RuneBreak.total(rune("vit", "transcend"), 6), 2.5 * 12, "old undying 6: 12 pulses");
        near(RuneBreak.def(bersNew, 3).num("reduce"), 0.27, "new berserker 3: −27%");
        near(RuneBreak.def(bersNew, 6).num("reduce"), 0.31, "new berserker 6: −31%");
        near(RuneBreak.def(bersNew, 6).num("ticks"), 200, "new berserker 6: rage 10s");
        near(RuneBreak.def(bersNew, 6).num("radius"), 4.5, "new berserker 6: slam radius as before");
        check(RuneBreak.def(bersNew, 6).numOrNull("hits") == null, "new berserker 6: still one slam");
        near(RuneBreak.def(bersNew, 6).num("heal"), 0.018 * 1.6, "new berserker 6: lifesteal 1.8% × coef");
        near(RuneBreak.def(bers, 6).num("reduce"), 0.35, "old berserker 6: −35% kept");
        check(plain(RuneBreak.summaryLine(3, false)).equals("돌파 ★★★☆☆☆ 3/6 · 계수 ×1.3"), "summary " + plain(RuneBreak.summaryLine(3, false)));
        check(plain(RuneBreak.summaryLine(0, false)).contains("0/6") && plain(RuneBreak.summaryLine(0, false)).contains("+10%"), "summary 0");

        List<String> lore = RuneBreak.lore(meteor, 3, false);
        List<String> plainLore = lore.stream().map(RuneBreakTest::plain).toList();
        check(plainLore.get(1).startsWith("돌파 ★★★☆☆☆ 3/6"), "summary right after the head: " + plainLore.get(1));
        check(plainLore.stream().anyMatch(x -> x.startsWith("★3돌 특성 「잔불」")), "3 line " + plainLore);
        check(plainLore.stream().anyMatch(x -> x.startsWith("돌파 특성 · 각성")), "tier head " + plainLore);
        check(lore.stream().anyMatch(x -> x.startsWith("§r§8☆6돌 각성 「유성우」")), "6 not reached: dark");
        check(plainLore.stream().anyMatch(x -> x.contains("+ 화면 색 연출")), "fx 3 line");
        check(plainLore.get(plainLore.size() - 1).startsWith("누르면 사용") && plainLore.get(plainLore.size() - 2).startsWith("터치:"), "control lines last");
        check(plainLore.stream().anyMatch(x -> x.contains("룬술사 '돌파'")), "where to merge");
        List<String> six = RuneBreak.lore(meteor, 6, false).stream().map(RuneBreakTest::plain).toList();
        check(six.stream().noneMatch(x -> x.contains("룬술사 '돌파'")), "6: no merge hint");
        check(six.stream().anyMatch(x -> x.startsWith("★6돌 각성 「유성우」")), "6 reached");
        List<String> heroLore = RuneBreak.lore(titan, 0, false).stream().map(RuneBreakTest::plain).toList();
        check(heroLore.stream().anyMatch(x -> x.startsWith("☆3돌 특성 「땅울림」")) && heroLore.stream().noneMatch(x -> x.contains("화면 색 연출")), "hero lore " + heroLore);
        List<String> c0 = RuneBreak.lore(common, 0, false).stream().map(RuneBreakTest::plain).toList();
        check(c0.get(1).startsWith("돌파 ☆☆☆☆☆☆ 0/6") && c0.stream().noneMatch(x -> x.contains("3돌")), "common 0 lore " + c0);
        List<String> spring4 = RuneBreak.lore(spring, 4, false).stream().map(RuneBreakTest::plain).toList();
        check(spring4.stream().anyMatch(x -> x.contains("회복 최대 체력 20%")), "lifeSpring 4 heal 14% × 1.4 ≈ 20% " + spring4);

        System.out.println("RuneBreakTest: " + ok + " ok, " + BAD.size() + " failed");
        for (String b : BAD) System.out.println("  FAIL " + b);
        if (!BAD.isEmpty()) System.exit(1);
    }
}
