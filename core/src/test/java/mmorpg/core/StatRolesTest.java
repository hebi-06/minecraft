package mmorpg.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 2026-12-05 스탯 역할 (rules_more STAT_ROLES — core StatRoles). 1판: 무기 치명 확률 0 · 민첩 치명 곡선. 2판: 요구 스탯 없음 · 직업 계수 스탯 (탱커 체력 · 힐러 · 마법 마력 ·
 * 나머지 힘 — 반전 2차 딜러는 힘) · 1포인트당 힘 · 체력 1.5% · 마력 2% · 평타 = 직업 무기면 직업 계수 스탯 · 룬 = 레벨 비례 · 글자. 3판: 무기 치명타 배율이 모두 같음 ·
 * 민첩 치명타 피해.
 */
public final class StatRolesTest {
    private static int ok = 0;
    private static final List<String> BAD = new ArrayList<>();

    private static void check(boolean c, String what) {
        if (c) ok++;
        else BAD.add(what);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-9;
    }

    private static Map<String, Double> stats(double str, double dex, double in, double vit) {
        return stats(str, dex, in, vit, 40);
    }

    private static Map<String, Double> stats(double str, double dex, double in, double vit, double lv) {
        Map<String, Double> s = new HashMap<>();
        s.put("str", str);
        s.put("dex", dex);
        s.put("int", in);
        s.put("vit", vit);
        s.put("lvmax", lv);
        return s;
    }

    public static void main(String[] args) {
        check(StatRoles.enabled() && StatRoles.runeLevel(), "STAT_ROLES present (Java rules) · runes by level");
        check(near(StatRoles.rate("str"), 0.015) && near(StatRoles.rate("vit"), 0.015) && near(StatRoles.rate("int"), 0.02) && near(StatRoles.magicMult(), 1),
                "rates str · vit 1.5% · int 2% · magic ×1");

        // 4판 (사용자 "치명타를 후반 지향 스탯으로"): 민첩 치명 = 1포인트당 곧은 선. 2026-12-23 9판 (사용자 "치명타 확률을 높이는게 너무 쉬움"): 1당 0.3% · 최대 24%
        // (80 에서 다 참) · 치명 피해 없음
        check(near(StatRoles.critOfDex(0), 0) && near(StatRoles.critOfDex(30), 0.09) && near(StatRoles.critOfDex(-5), 0) && near(StatRoles.critOfDex(70), 0.21),
                "dex crit 0 · 30 → 9% · 70 → 21%");
        check(near(StatRoles.critOfDex(80), 0.24) && near(StatRoles.critOfDex(120), 0.24) && near(StatRoles.critOfDex(10000), 0.24), "dex crit cap 24%");
        check(near(StatRoles.critOfDex(10) - StatRoles.critOfDex(0), StatRoles.critOfDex(60) - StatRoles.critOfDex(50)), "same per point (no early rush)");

        // 무기: 치명 확률 0 (배율 그대로) · 요구 스탯 없음 (요구 레벨만 — 요구 값 자료는 그대로)
        check(!Weapons.requirementOn(), "no stat requirement (CONFIG.REQUIREMENT_ENABLED false)");
        for (String t : Weapons.allTypes()) {
            for (Grade g : Rules.get().grades()) {
                for (double lv : new double[] {0, 10, 20, 30, 40}) {
                    Weapon w = Weapons.weaponFrom(t, lv, g.id());
                    if (w == null) continue;
                    String id = t + " " + g.id() + " " + lv;
                    check(w.critChance() == 0, id + " crit 0");
                    // 3판 (사용자 "치명타 피해 비율도 검과 도끼 단검 활 다 같게"): 모든 무기 = 칼과 같은 1.5 + 등급 번호 × perGrade (2026-12-23 9판 — 0: 모두 1.5)
                    check(near(w.critMult(), 1.5), id + " crit mult uniform " + w.critMult());
                    check(Weapons.weaponLack(w, lv, Map.of()).isEmpty(), id + " usable with no stats");
                    check(!Weapons.needsLevel(w) || Weapons.weaponLack(w, lv - 1, Map.of()).stream().allMatch(Weapons.Lack::isLevel)
                            && !Weapons.weaponLack(w, lv - 1, Map.of()).isEmpty(), id + " level still required");
                    check(!String.join("\n", Weapons.weaponInfo(w)).contains("요구 스탯"), id + " no requirement line");
                }
            }
            check(StatRoles.isMagicType(t) == List.of("wand", "scepter", "tome", "greatsword").contains(t), t + " magic type (no job)");
        }
        Weapon sword = Weapons.weaponFrom("sword", 40, "transcend");
        Weapon dagger = Weapons.weaponFrom("dagger", 40, "transcend");
        Weapon bow = Weapons.weaponFrom("bow", 40, "transcend");
        Weapon wand = Weapons.weaponFrom("wand", 40, "transcend");
        Weapon shield = Weapons.weaponFrom("shield", 40, "transcend");
        Weapon axe = Weapons.weaponFrom("axe", 40, "transcend");
        Weapon scepter = Weapons.weaponFrom("scepter", 40, "transcend");
        Weapon hammer = Weapons.weaponFrom("hammer", 40, "transcend");
        check(near(sword.critMult(), 1.5) && near(dagger.critMult(), 1.5) && near(bow.critMult(), 1.5) && near(axe.critMult(), 1.5) && near(hammer.critMult(), 1.5),
                "transcend crit mults all 1.5 (9판)");
        // 민첩 치명타 피해: 2026-12-23 9판 — 없음 (치명타 피해는 갑옷 · 부옵션)
        check(near(StatRoles.critDmgPer(), 0) && near(StatRoles.critDmgOfDex(40), 0) && near(StatRoles.critDmgOfDex(0), 0) && near(StatRoles.critDmgOfDex(-3), 0),
                "dex crit damage 0 (9판)");
        check(near(Combat.critMultOf(dagger, stats(85, 40, 0, 0), 0.1), 1.5 + 0.1) && near(Combat.critMultOf(sword, stats(125, 0, 0, 0), 0), 1.5),
                "basic crit mult = weapon + tree");
        // 4판: 근접 딜러 무기의 피해 = 칼과 같음 (단검 · 도끼 · 창 · 낫 1.25), 방패 · 홀 · 활 · 완드는 그대로
        Weapon lance = Weapons.weaponFrom("lance", 40, "transcend"), scythe = Weapons.weaponFrom("scythe", 40, "transcend");
        check(near(dagger.damage(), sword.damage()) && near(axe.damage(), sword.damage()) && near(lance.damage(), sword.damage()) && near(scythe.damage(), sword.damage())
                && near(hammer.damage(), sword.damage()), "melee dealer weapons same damage " + sword.damage() + " / " + dagger.damage() + " / " + axe.damage());
        check(shield.damage() < sword.damage() * 0.7 && scepter.damage() < sword.damage() && !near(bow.damage(), sword.damage()), "shield · scepter · bow unchanged");
        for (String t : List.of("sword", "dagger", "axe", "lance", "scythe")) {
            for (Grade g : Rules.get().grades()) {
                for (double lv : new double[] {0, 10, 20, 30, 40}) {
                    Weapon w = Weapons.weaponFrom(t, lv, g.id()), sw = Weapons.weaponFrom("sword", lv, g.id());
                    if (w != null && sw != null) check(near(w.damage(), sw.damage()), t + " " + g.id() + " " + lv + " damage = sword");
                }
            }
        }
        check(sword.reqs().size() == 1 && sword.reqs().get(0).value() == 110 && dagger.reqs().get(0).stat().equals("dex"), "requirement data unchanged " + dagger.reqs());
        check(Weapons.reqLine(sword, false).equals("요구 레벨 §f40") && Weapons.reqLine(sword, true).equals("요구 레벨 §040"), "smith requirement line = level");

        // 직업 계수 스탯: 탱커 = 체력, 힐러 · 마법 = 마력, 나머지 = 힘 (반전 2차 딜러 — 다크 나이트 · 타이런트 — 도 힘). 2026-12-23 워록 = 마력 (사용자 "워록을 마력기반
        // 직업으로 변경하고 치명타가 안터지게"). 2026-12-25 팔라딘 · 썬더로드 = 힘 (탱커 성기사 → 브루저 — 사용자 "전사랑 비슷한 포지션")
        Set<String> vit = Set.of("guardian", "yggwarden");
        Set<String> in = Set.of("mage", "arcmage", "necromancer", "spiritist", "elementalist", "spiritbrawler", "priest", "saint", "spellblade", "arcaneblade", "elementalblade", "warlock");
        List<Jobs.Job> every = new ArrayList<>(Jobs.all());
        every.addAll(Jobs.allAdvanced());
        check(every.size() == 36, "36 jobs (2027-01-02 정령술사 줄 셋) " + every.size());
        for (Jobs.Job j : every) {
            String want = vit.contains(j.id()) ? "vit" : in.contains(j.id()) ? "int" : "str";
            check(StatRoles.coefStat(j).equals(want), j.id() + " coef " + StatRoles.coefStat(j) + " (want " + want + ")");
            check(StatRoles.isMagicJob(j) == want.equals("int"), j.id() + " magic job");
        }
        check(StatRoles.coefStat(null) == null && !StatRoles.isMagicJob(null), "no job → no coefficient");
        Jobs.Job sw = Jobs.job("swordsman"), mg = Jobs.job("mage"), gu = Jobs.job("guardian"), pr = Jobs.job("priest"), as = Jobs.job("assassin");
        Jobs.Job sb = Jobs.job("spellblade"), pa = Jobs.job("paladin"), dk = Jobs.job("darkknight"), ty = Jobs.job("tyrant"), wl = Jobs.job("warlock");
        check(gu.statText().equals("체력 (물리)") && dk.statText().equals("힘 (물리)") && pr.statText().equals("마력 (마법)") && wl.statText().equals("마력 (마법)")
                && as.statText().equals("힘 (물리)"), "stat text " + gu.statText() + " / " + dk.statText() + " / " + pr.statText() + " / " + wl.statText());

        // 5판 성장 곡선 (사용자 "메지션도 후반 지향으로 … 전사는 현제 궁수정도로 맞추고 궁수도 후반지향으로 후반에 0.96정당도만"): 나가는 피해 배율
        Jobs.Job wa = Jobs.job("warrior"), ar = Jobs.job("archer");
        // 6판 (2026-12-18 사용자 "전사랑 전사 2차들이랑 워록 다크나이트가 너무 낮은데 워록이랑 다크나이트는 피를 쓰는 직업인데 다른 애들보다 조금은 더 쎄도 되지 않낲"):
        // 전사 줄 = 0.97 → 0.95 (검사와 같은 세기 — 5판의 0.86 · 0.80 이 너무 낮았음 · "초반 지향" 말 없음), 2차 직업 id 의 표 = 그 2차만 (워록 · 다크 나이트 — 1차 사제 ·
        // 수호기사 줄 · 다른 2차는 그대로)
        check(near(StatRoles.baseGrowth(wa, 20), 0.97) && near(StatRoles.baseGrowth(wa, 40), 0.95) && near(StatRoles.baseGrowth(wa, 60), 0.95)
                && near(StatRoles.baseGrowth(wa, 30), 0.96) && near(StatRoles.baseGrowth(wa, 1), 0.97) && near(StatRoles.baseGrowth(wa, 99), 0.95), "warrior growth (6판)");
        // 2026-12-29 13판 (사용자 "약한 애들 살짝식 버프"): 궁수 줄 60렙 1.14 → 1.25 (50렙 1.085 그대로 — 점을 더함) · 아스널 킹은 줄을 물려받음 ·
        // 블레이드 레인저 제 표 1.18 · 자이언트 슬레이어 제 표 0.976 (40렙 아래는 줄과 같은 0.95)
        check(near(StatRoles.baseGrowth(ar, 50), 1.085) && near(StatRoles.baseGrowth(Jobs.job("arsenalking"), 60), 1.25) && near(StatRoles.baseGrowth(Jobs.job("bladeranger"), 60), 1.28)
                && near(StatRoles.baseGrowth(Jobs.job("bladeranger"), 50), 1.085) && near(StatRoles.baseGrowth(Jobs.job("giantslayer"), 60), 0.995)
                && near(StatRoles.baseGrowth(Jobs.job("giantslayer"), 50), 0.95) && near(StatRoles.baseGrowth(Jobs.job("assassin"), 60), 1.025)
                && near(StatRoles.baseGrowth(Jobs.job("assassin"), 50), 1) && near(StatRoles.baseGrowth(Jobs.job("trickster"), 60), 1), "13판 archer line · blade ranger · giant slayer · assassin (trickster kept)");
        check(near(StatRoles.baseGrowth(ar, 60), 1.25) && near(StatRoles.baseGrowth(mg, 20), 0.87) && near(StatRoles.baseGrowth(mg, 60), 1.39)
                && near(StatRoles.baseGrowth(Jobs.job("necromancer"), 50), (1.01 + 1.39) / 2) && near(StatRoles.baseGrowth(Jobs.job("giantslayer"), 40), 0.95)
                && near(StatRoles.baseGrowth(Jobs.job("frostraider"), 60), 0.95), "archer · mage growth (2nd = 1st line)");
        // 10판 (2026-12-25 사용자 "치명세팅으로 맞춰 초월 방어구 초월 무기 기준으로" — 60렙 초월 장비 잼): 워록 ×0.78 · 다크 나이트 ×1.5 · 아크메이지 제 표 ×0.83.
        // 2026-12-25 다크 나이트 일식 기사 (망치 평타 — 힘 1.5% · 모든 피해가 치명을 받음): 50렙 0.98 · 60렙 0.95 (초월 잼 워록의 0.95). 2026-12-26 명계불 집행관 (일식의
        // 주는 피해 +10% 가 빠지고 낙인 — 과녁 체력이 가득한 잼에는 들지 않음): 50렙 0.94 · 60렙 0.91 (초월 잼 워록의 0.85 — 보스 싸움의 낙인 셋 평균 +12% 로 0.95)
        // 12판 (2026-12-27 사용자 "블러드 나이트 … 소드 마스터 보다 5% 정도 더 쎼게 · 다크나이트도 썬더로드보다 5%정도 더 쎼게 · 워록이 한 5% 더 쎼게" — 워록은 아크메이지와):
        // 워록 0.78 · 0.895 · 다크 나이트 1.22 · 1.14 · 블러드 나이트 새 표 1.14 · 1.13 · 사제 60렙 1.03 · 세인트 0.97 (평균이 올라 0.80 · 0.94 에 다시 맞춤)
        check(near(StatRoles.baseGrowth(wl, 50), 0.78) && near(StatRoles.baseGrowth(wl, 60), 0.895) && near(StatRoles.baseGrowth(wl, 55), (0.78 + 0.895) / 2) && near(StatRoles.baseGrowth(wl, 40), 0.78)
                && near(StatRoles.baseGrowth(dk, 50), 1.22) && near(StatRoles.baseGrowth(dk, 60), 1.2) && near(StatRoles.baseGrowth(dk, 99), 1.2)
                && near(StatRoles.baseGrowth(Jobs.job("bloodknight"), 50), 1.14) && near(StatRoles.baseGrowth(Jobs.job("bloodknight"), 60), 1.13)
                && near(StatRoles.baseGrowth(Jobs.job("swordsman"), 60), 1.025) && near(StatRoles.baseGrowth(Jobs.job("swordsman"), 50), 1)
                && near(StatRoles.baseGrowth(Jobs.job("arcmage"), 50), 1.0) && near(StatRoles.baseGrowth(Jobs.job("arcmage"), 60), 1.15), "warlock · darkknight · arcmage growth (10판 — own table)");
        // 6판은 올리기만 함: 전사 줄은 어느 레벨에서도 5판 (0.97 · 0.86 · 0.80) 아래가 아님 (워록은 10판에서 내림 — 초월 장비 잼)
        for (int lv = 1; lv <= 60; lv++) {
            double old5 = lv <= 20 ? 0.97 : lv <= 40 ? 0.97 + (0.86 - 0.97) * (lv - 20) / 20.0 : 0.86 + (0.8 - 0.86) * (lv - 40) / 20.0;
            // 2026-12-25 다크 나이트는 망치 (일식 기사) 라 6판의 "1 넘게" 는 뺌 (방패 평타 · 고정 물기로 처지던 몫이 없어짐)
            check(StatRoles.baseGrowth(wa, lv) >= old5 - 1e-9, "6판 never lowers (lv " + lv + ")");
        }
        check(near(StatRoles.baseGrowth(pr, 60), 1.03) && near(StatRoles.baseGrowth(pr, 50), 1) && near(StatRoles.baseGrowth(pr, 10), 1) && near(StatRoles.baseGrowth(Jobs.job("saint"), 60), 0.97)
                && near(StatRoles.baseGrowth(Jobs.job("saint"), 50), 0.97) && near(StatRoles.baseGrowth(gu, 60), 1) && near(StatRoles.baseGrowth(Jobs.job("yggwarden"), 60), 1),
                "priest 60 × 1.03 · saint × 0.97 (12판 — healers back to 0.80 · 0.94 of the raised dealer average) · guardian line keeps no growth");
        // 2026-12-25 팔라딘 (브루저 — 전사와 같게): 제 표 (20렙 0.85 → 40렙 1.04 → 60렙 0.99 · 후반 지향 — 새 스킬셋 초월 잼 전사의 1.09 → 0.98) · 썬더로드는 제 표 (60렙 0.93 — 팔라딘 표를 물려받지 않음) · 타이런트 (숨김) 는 팔라딘 표
        Jobs.Job pal = Jobs.job("paladin");
        check(near(StatRoles.baseGrowth(pal, 10), 0.85) && near(StatRoles.baseGrowth(pal, 25), 0.9) && near(StatRoles.baseGrowth(pal, 40), 1.04) && near(StatRoles.baseGrowth(pal, 50), 1.015)
                && near(StatRoles.baseGrowth(pal, 60), 0.99) && near(StatRoles.baseGrowth(Jobs.job("thunderlord"), 60), 0.975) && near(StatRoles.baseGrowth(Jobs.job("thunderlord"), 50), 1.0)
                && near(StatRoles.baseGrowth(Jobs.job("tyrant"), 60), 0.99) && near(StatRoles.baseGrowth(dk, 60), 1.2) && "후반 지향".equals(StatRoles.growthText(pal)), "paladin · thunderlord growth");
        for (Jobs.Job j : every) {
            String line = j.advanced() ? j.base() : j.id();
            if (List.of("warlock", "darkknight", "swordmaster", "pierrot", "arcmage", "thunderlord", "bloodknight", "saint", "priest", "swordsman", "assassin", "trickster").contains(j.id())) {
                check(StatRoles.growthText(j) == null, j.id() + " growth has no text (6판 · 8판 · 2026-12-25 썬더로드 · 12판 · 13판 검사)");
                continue;
            }
            if (List.of("elementalist", "spiritbrawler").contains(j.id())) { // 2027-01-02 정령술사 2차: 제 표 (14판 — 브롤러는 잼에서 세어 낮춤)
                check(near(StatRoles.baseGrowth(j, 50), j.id().equals("elementalist") ? 1 : 0.87) && near(StatRoles.baseGrowth(j, 60), j.id().equals("elementalist") ? 1.15 : 0.96), j.id() + " own growth");
                continue;
            }
            if (!List.of("warrior", "archer", "mage", "spiritist", "paladin").contains(line)) check(near(StatRoles.baseGrowth(j, 40), 1) && near(StatRoles.baseGrowth(j, 60), 1) && StatRoles.growthText(j) == null,
                    j.id() + " no growth");
        }
        check(StatRoles.baseGrowth(null, 40) == 1, "no job → 1");
        // 2026-12-27 1차 레벨대 맞춤 (사용자 "60레벨 기준으로 하면 안되지 … 50레벨 되면 다 넘어가는데 다 비슷하게"): 1차만 · 50렙부터 1 · 2차는 1 · growth = 곡선 × 맞춤
        Jobs.Job swd = Jobs.job("swordsman"), asn = Jobs.job("assassin");
        check(near(StatRoles.levelFix(wa, 10), 0.74) && near(StatRoles.levelFix(mg, 10), 1.25) && near(StatRoles.levelFix(pr, 10), 0.55) && near(StatRoles.levelFix(asn, 40), 1.22)
                && near(StatRoles.levelFix(pr, 45), (0.75 + 1) / 2) && near(StatRoles.levelFix(wa, 50), 1) && near(StatRoles.levelFix(mg, 60), 1) && near(StatRoles.levelFix(wa, 1), 0.74)
                && near(StatRoles.levelFix(Jobs.job("arcmage"), 40), 1) && near(StatRoles.levelFix(Jobs.job("saint"), 10), 1) && near(StatRoles.levelFix(gu, 30), 1),
                "levelFix: first jobs only · 1 from lv 50 · straight lines between");
        for (Jobs.Job j : every) for (int lv : new int[] {1, 10, 25, 40, 50, 60}) check(near(StatRoles.growth(j, lv), StatRoles.baseGrowth(j, lv) * StatRoles.levelFix(j, lv)),
                j.id() + " growth = curve × levelFix (lv " + lv + ")");
        check(near(StatRoles.growth(swd, 40), 1.06) && near(StatRoles.growth(wa, 10), 0.97 * 0.74) && near(StatRoles.growth(Jobs.job("bloodknight"), 50), 1.14),
                "growth with levelFix (swordsman 40 · warrior 10 · 2nd jobs untouched)");
        // 8판 (2026-12-23 사용자 딜량표 "피에로 소드마스터 3등까지는 올리기"): 2차 직업 표 — 소드마스터 × 1.2 · 피에로 × 1.3 (같은 줄 다른 2차는 그대로)
        // 10판 (2026-12-25 초월 치명 세팅 잼): 소드마스터 1.2 → 1.16 · 피에로 1.3 → 1.27 (2차 딜러 평균의 +13 · +11% → +9 · +8%)
        check(near(StatRoles.baseGrowth(Jobs.job("swordmaster"), 30), 1.16) && near(StatRoles.baseGrowth(Jobs.job("swordmaster"), 60), 1.16)
                && near(StatRoles.baseGrowth(Jobs.job("pierrot"), 45), 1.27) && near(StatRoles.baseGrowth(Jobs.job("bloodknight"), 60), 1.13)
                && near(StatRoles.baseGrowth(Jobs.job("trickster"), 60), 1), "swordmaster · pierrot growth (8판 — 블러드 나이트는 12판 제 표)");
        check("후반 지향".equals(StatRoles.growthText(mg)) && "후반 지향".equals(StatRoles.growthText(ar)) && StatRoles.growthText(wa) == null
                && StatRoles.growthText(Jobs.job("giantslayer")) == null && "후반 지향".equals(StatRoles.growthText(Jobs.job("necromancer"))), "growth text");
        check(mg.statText().equals("마력 (마법) · 후반 지향") && wa.statText().equals("힘 (물리)") && ar.statText().equals("힘 (물리) · 후반 지향")
                && sw.statText().equals("힘 (물리)"), "stat text with growth " + mg.statText() + " / " + wa.statText());

        // 직업 위력 P = 레벨 기본값 × (1 + 계수 스탯 × rate) — 다른 스탯 (민첩 포함) 은 위력에 안 셈
        check(near(rawJob(sw, stats(125, 0, 0, 0)), 12 * (1 + 125 * 0.015)) && near(rawJob(sw, stats(0, 125, 125, 125)), 12), "swordsman str only");
        check(near(rawJob(as, stats(105, 20, 0, 0)), 12 * (1 + 105 * 0.015)) && near(rawJob(as, stats(0, 125, 0, 0)), 12), "assassin: dex adds no power");
        check(near(rawJob(gu, stats(0, 0, 0, 125)), 12 * (1 + 125 * 0.015)) && near(rawJob(gu, stats(125, 0, 0, 0)), 12), "guardian vit");
        check(near(rawJob(dk, stats(125, 0, 0, 0)), 12 * (1 + 125 * 0.015)) && near(rawJob(dk, stats(0, 0, 0, 125)), 12), "darkknight (invert) str");
        check(near(rawJob(pa, stats(125, 0, 0, 0)), 12 * (1 + 125 * 0.015)) && near(rawJob(pa, stats(0, 0, 0, 125)), 12)
                && near(rawJob(ty, stats(125, 0, 0, 0)), 12 * (1 + 125 * 0.015)), "paladin str (2026-12-25 브루저) · tyrant str");
        check(near(rawJob(pr, stats(0, 0, 125, 0)), 42) && near(rawJob(wl, stats(0, 0, 125, 0)), 42)
                && near(rawJob(wl, stats(125, 0, 0, 0)), 12), "priest int · warlock int (2026-12-23 마력 직업)");
        check(near(rawJob(mg, stats(0, 0, 125, 0)), 42) && near(rawJob(sb, stats(0, 0, 125, 0)), 42), "mage · spellblade int 2%");

        // 평타의 스탯: 직업 무기면 직업 계수 스탯, 아니면 무기 종류의 스탯 (완드 · 홀 · 마검 마력, 방패 체력, 나머지 힘 — 2026-12-25 망치는 힘)
        // 2026-12-25 다크 나이트는 망치 (팔라딘의 반전 — 사용자 카드 "망치"): 방패는 직업 무기가 아니라 무기 종류의 체력
        check(StatRoles.basicStat(shield, gu).equals("vit") && StatRoles.basicStat(shield, dk).equals("vit") && StatRoles.basicStat(hammer, dk).equals("str")
                && StatRoles.basicStat(shield, null).equals("vit") && StatRoles.basicStat(shield, sw).equals("vit"), "shield basic stat");
        check(StatRoles.basicStat(scepter, pr).equals("int") && StatRoles.basicStat(scepter, wl).equals("int") && StatRoles.basicStat(scepter, null).equals("int"), "scepter basic stat");
        check(StatRoles.basicStat(sword, sb).equals("int") && StatRoles.basicStat(sword, sw).equals("str") && StatRoles.basicStat(sword, null).equals("str")
                && StatRoles.basicStat(sword, mg).equals("str"), "sword basic stat");
        check(StatRoles.basicStat(hammer, pa).equals("str") && StatRoles.basicStat(hammer, ty).equals("str") && StatRoles.basicStat(hammer, null).equals("str")
                && StatRoles.basicStat(wand, sw).equals("int"), "hammer · wand");
        // 배율: 1포인트당 = 무기 종류의 perPoint (방패 · 망치 0.5% — 예전 체력 계수 그대로) 또는 계수 (힘 · 체력 1.5%, 마력 2%)
        double sh = shield.typeDef().num("perPoint");
        check(near(sh, 0.005) && near(Combat.statMultiplier(stats(0, 0, 0, 125), shield, gu), 1 + 125 * sh)
                && near(Combat.statMultiplier(stats(125, 0, 0, 0), hammer, dk), 1 + 125 * 0.015) && near(Combat.statMultiplier(stats(0, 0, 0, 125), hammer, dk), 1),
                "shield: guardian vit × 0.5% · darkknight hammer str 1.5%");
        check(near(Combat.statMultiplier(stats(0, 0, 125, 0), sword, sb), 3.5) && near(Combat.statMultiplier(stats(125, 0, 0, 0), sword, sb), 1)
                && near(Combat.statMultiplier(stats(125, 0, 0, 0), sword, sw), 1 + 125 * 0.015), "sword: spellblade int 2% · swordsman str 1.5%");
        check(near(Combat.statMultiplier(stats(105, 20, 0, 0), dagger, as), 1 + 105 * 0.015) && near(Combat.statMultiplier(stats(0, 125, 0, 0), dagger, as), 1),
                "dagger: str only (dex = crit · speed)");
        check(near(Combat.statMultiplier(stats(0, 0, 125, 0), wand), 3.5) && near(Combat.statMultiplier(stats(125, 0, 0, 0), wand), 1), "wand without job = int");
        check(near(Combat.statMultiplier(stats(89, 0, 0, 36), axe), 1 + 89 * 0.015), "axe without job = str (vit = max hp only)");
        // 홀 평타 1.5% (basicPer — 사제 · 세인트 마력, 워록 힘): 직업 스킬 · 룬은 그대로
        check(near(StatRoles.basicPer(scepter, "int"), 0.015) && near(Combat.statMultiplier(stats(0, 0, 125, 0), scepter, pr), 1 + 125 * 0.015)
                && near(Combat.statMultiplier(stats(0, 0, 125, 0), scepter, wl), 1 + 125 * 0.015) && near(rawJob(pr, stats(0, 0, 125, 0)), 42), "scepter basic 1.5% · priest P 42");
        check(near(StatRoles.basicPer(hammer, "str"), 0.015) && near(StatRoles.basicPer(sword, "str"), 0.015) && near(StatRoles.basicPer(wand, "int"), 0.02)
                && near(Combat.statMultiplier(stats(89, 0, 0, 36), hammer, pa), 1 + 89 * 0.015) && near(Combat.statMultiplier(stats(89, 0, 0, 36), axe, Jobs.job("warrior")),
                        Combat.statMultiplier(stats(89, 0, 0, 36), hammer, pa)), "basic per point (2026-12-25 팔라딘 망치 = 전사 도끼)");

        // 치명 확률: 물리 평타 = add + 민첩, 마법 평타 (마력 계수 직업의 무기 · 직업 없이 든 완드 · 홀 · 마검) = 0
        check(near(Combat.critChanceOf(dagger, stats(105, 20, 0, 0), 0.05, as), 0.05 + StatRoles.critOfDex(20)), "dagger crit = tree + dex");
        check(Combat.critChanceOf(sword, stats(0, 125, 125, 0), 0.5, sb) == 0 && Combat.critChanceOf(wand, stats(0, 125, 125, 0), 0.5) == 0, "magic basics never crit");
        check(Combat.critChanceOf(scepter, stats(125, 30, 0, 0), 0, wl) == 0 && StatRoles.isMagicBasic(scepter, pr) && StatRoles.isMagicBasic(scepter, wl),
                "warlock scepter = magic (2026-12-23 — no crit) · priest = magic");

        // 룬 · 공용 스킬: 레벨 비례 — 40렙 = 12 × (1 + 125 × 2%) = 42 (스탯과 상관없음 · 예전에 한 스탯만 찍은 위력), 10렙 = 6 × (1 + 35 × 2%)
        check(near(StatRoles.levelPoints(40), 125) && near(StatRoles.levelPoints(10), 35) && near(StatRoles.levelPoints(0), 5), "level points 5 + 3 × lv");
        int fams = 0;
        for (String fam : Runes.FAMILY_ORDER) {
            fams++;
            check(near(rawRune(stats(125, 0, 0, 0), fam), 42) && near(rawRune(stats(0, 0, 125, 0), fam), 42)
                    && near(rawRune(stats(0, 0, 0, 0), fam), 42) && near(rawRune(stats(31, 31, 31, 32), fam, sword), 42), fam + " rune power 42 at 40");
            check(near(rawRune(stats(30, 5, 0, 0, 10), fam), 6 * 1.7), fam + " rune power at 10");
            check(near(Runes.supportScale(stats(0, 125, 0, 0), fam), 1 + 125 * 0.02 * 0.5) && near(Runes.supportScale(stats(0, 0, 0, 0), fam), 1 + 125 * 0.02 * 0.5),
                    fam + " support scale by level");
        }
        check(fams >= 20, "rune families " + fams);

        // 글자: 무기 설명 (치명 배율 + 민첩 (확률 — 2026-12-23 치명타 피해는 장비) · 마법 평타는 치명타 없음 — 숨긴 직업은 말하지 않음), 1당 공격력 (직업이 있으면 직업 계수)
        String sl = String.join("\n", Weapons.weaponInfo(sword));
        String wl2 = String.join("\n", Weapons.weaponInfo(wand));
        String hl = String.join("\n", Weapons.weaponInfo(shield));
        check(sl.contains("치명타 배율") && sl.contains("+ 민첩 (확률)") && sl.contains("힘 1당 공격력") && sl.contains("직업이 있으면 직업 계수")
                && sl.contains("마력 계수 직업은 치명타 없음") == !Jobs.hidden("spellblade")
                && !sl.contains("민첩 1당 공격력"), "sword lore " + sl);
        // 2026-12-23 완드 = 마력 +N (MagicWeapons): 마력 1당 공격력 → 마력 1당 피해
        check(wl2.contains(MagicWeapons.enabled() ? "마력 1당 피해" : "마력 1당 공격력") && wl2.contains("마법 평타 (마력 · 치명타 없음)") && !wl2.contains("치명타 배율") && !wl2.contains("계수 직업은"), "wand lore " + wl2);
        String scl = String.join("\n", Weapons.weaponInfo(scepter)).replaceAll("§.", "");
        check(scl.contains("마법 평타 (마력 · 치명타 없음)") && !scl.contains("계수 직업은 치명타"), "scepter lore (warlock magic — 2026-12-23) " + scl);
        check(!StatRoles.visibleJobUses("scepter", false) && StatRoles.visibleJobUses("scepter", true) && !StatRoles.visibleJobUses("wand", false)
                && StatRoles.visibleJobUses("sword", false) == true, "jobs by weapon");
        check(hl.contains("체력 1당 공격력") && !hl.contains("요구 110까지"), "shield lore " + hl);
        check(StatRoles.statLabel(stats(70, 55, 0, 0), "str").equals("힘 70") && StatRoles.statLabel(stats(0, 0, 89, 36), "int").equals("마력 89"), "stat labels");
        check(Stats.info("str").str("effect").contains("공격력 계수") && Stats.info("vit").str("effect").contains("체력 계수")
                && Stats.info("int").str("effect").contains("마력 계수") && Stats.info("dex").str("effect").contains("치명타 확률") && !Stats.info("dex").str("effect").contains("치명타 피해"), "stat effect texts");

        // 2026-12-23 완드 · 홀 = 마력 +N (MagicWeapons): 기준 마력 (레벨 × 3) 을 찍은 사람에게는 예전 피해와 같음, 등급 · 강화가 오르면 N 이 오름
        if (MagicWeapons.enabled()) {
            for (String type : List.of("wand", "scepter")) {
                int prev = -1;
                for (Object[] c : new Object[][] {{0, "common", 0}, {20, "rare", 0}, {40, "noble", 0}, {60, "transcend", 0}, {60, "transcend", 10}}) {
                    Weapon w = Weapons.current(type, (Integer) c[0], (String) c[1]);
                    if (w == null) w = Weapons.weaponFrom(type, (Integer) c[0], (String) c[1]);
                    check(w != null, "magic weapon " + type + " " + c[0] + " " + c[1]);
                    if (w == null) continue;
                    int enh = (Integer) c[2];
                    int n = MagicWeapons.weaponInt(w, enh);
                    double ref = w.level() * 3.0;
                    double p = StatRoles.basicPer(w, "int");
                    double old = w.damage() * (1 + Enhance.enhanceBonus(enh)) * (1 + ref * p);
                    double now = MagicWeapons.damage(w, ref + n);
                    check(n > 0, type + " " + w.id() + " +" + enh + " int " + n);
                    check(Math.abs(now - old) <= old * 0.02 + 0.2, type + " " + w.id() + " +" + enh + " damage at reference " + now + " vs old " + old);
                    check(n >= prev, type + " int grows with grade " + prev + " → " + n);
                    prev = n;
                    System.out.printf(java.util.Locale.ROOT, "  %-8s %-26s +%-2d 마력 +%d · 기준 마력 %.0f 피해 %.1f (예전 %.1f)%n", type, w.id(), enh, n, ref, now, old);
                }
            }
            Weapon lae = Weapons.current("wand", 60, "transcend");
            check(lae != null && MagicWeapons.weaponInt(lae, 0) >= 180 && MagicWeapons.weaponInt(lae, 0) <= 260, "laevateinn wand +0 int ~222");
            check(lae != null && MagicWeapons.weaponInt(lae, 10) >= 380 && MagicWeapons.weaponInt(lae, 10) <= 480, "laevateinn wand +10 int ~432");
            check(!MagicWeapons.is(Weapons.current("sword", 60, "transcend")), "sword is not a magic weapon");
        }

        System.out.println("StatRolesTest: " + ok + " ok, " + BAD.size() + " bad");
        for (String b : BAD) System.out.println("  BAD " + b);
        if (!BAD.isEmpty()) System.exit(1);
    }

    /** 2026-12-24 레벨 계수 (LevelScale) 를 뺀 직업 위력 — 예전 기댓값 (40렙 12 × …) 과 견줌 */
    private static double rawJob(Jobs.Job j, Map<String, Double> s) {
        return Jobs.power(j, s) / LevelScale.of(s.getOrDefault("lvmax", 0.0));
    }

    /** 2026-12-24 레벨 계수를 뺀 룬 위력 */
    private static double rawRune(Map<String, Double> s, String fam) {
        return Runes.runePower(s, fam) / LevelScale.of(s.getOrDefault("lvmax", 0.0));
    }

    /** 2026-12-24 레벨 계수를 뺀 룬 위력 (무기 w) */
    private static double rawRune(Map<String, Double> s, String fam, Weapon w) {
        return Runes.runePower(s, fam, w) / LevelScale.of(s.getOrDefault("lvmax", 0.0));
    }
}
