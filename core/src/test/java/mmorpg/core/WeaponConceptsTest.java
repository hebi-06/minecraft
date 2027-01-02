package mmorpg.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * 2026-12-11 무기 컨셉 (rules_more.json WEAPON_CONCEPTS — {@link WeaponConcepts} · {@link Weapons} 의 컨셉 무기). JUnit 없이 main (check-core.sh).
 * 하나라도 틀리면 종료 코드 1.
 * <ul>
 * <li>컨셉 29 = 일반 14 · 희귀 8 · 고귀 3 · 영웅 3 (2026-12-31 레바테인이 초월에서 내려옴) · 초월 1 (미스틸테인) (사용자), 이름 · 키 겹침 없음, 깡공 (주옵션 없음) 다섯</li>
 * <li>아이템 ID 가 읽힘 · 종류 (마검은 레바테인 · 미스틸테인만) · 레벨 단계 · 이름 ("서리 검") · 예전 ID 와 겹치지 않음</li>
 * <li>기본 공격력 = 같은 종류 · 레벨 · 등급의 예전 조합과 같음 (깡공은 × 1.08), 치명타 배율 · 방패 값 · 평타 모양 그대로</li>
 * <li>주옵션: 스탯이 갑옷 스탯 표에 있음 · power 는 종류에 따라 공격력 % / 마력 % · 값이 레벨 · 등급으로 커짐</li>
 * <li>부옵션: 등급 수 (0 · 1 · 2 · 3 · 4) · 겹치지 않음 · 주옵션 갈래 없음 · 범위 안, 합 = 주옵션 + 부옵션</li>
 * <li>예전 조합 → 컨셉 (같은 종류 · 같은 등급 · 같은 레벨 — 지금 있는 모든 조합), 구버전 조합은 아래 단계로, 예전 조합 무기 자체는 그대로</li>
 * <li>레벨 올리기: 심해 30 → 35 → 40 · 레바테인 40 → … → 60 (값은 예전 조합 그대로), 나머지는 없음</li>
 * <li>설명 줄 (주옵션 · 깡공 · 부옵션 · 특수 능력), 값 (상점)</li>
 * </ul>
 */
public final class WeaponConceptsTest {
    private WeaponConceptsTest() {}

    private static final List<String> BAD = new ArrayList<>();
    private static int ok;

    private static void check(boolean cond, String what) {
        if (cond) ok++;
        else BAD.add(what);
    }

    private static boolean near(double a, double b, double eps) {
        return Math.abs(a - b) <= eps;
    }

    public static void main(String[] args) {
        check(WeaponConcepts.enabled(), "WEAPON_CONCEPTS rules present");
        List<WeaponConcepts.Concept> all = WeaponConcepts.all();
        check(all.size() == 29 && WeaponConcepts.keys().size() == 29, "29 concepts " + all.size());
        Map<String, Integer> want = Map.of("common", 14, "rare", 8, "noble", 3, "hero", 3, "transcend", 1);
        for (Map.Entry<String, Integer> e : want.entrySet()) {
            check(WeaponConcepts.ofGrade(e.getKey()).size() == e.getValue(), e.getKey() + " concepts " + WeaponConcepts.ofGrade(e.getKey()).size());
        }
        Set<String> names = new HashSet<>();
        int raws = 0;
        Rules r = Rules.get();
        Obj stats = r.obj("ARMOR_GEAR").obj("stats");
        Obj levelDamage = r.obj("LEVEL_DAMAGE");
        for (WeaponConcepts.Concept c : all) {
            names.add(c.name());
            check(r.grade(c.grade()) != null, c.key() + " grade " + c.grade());
            check(!c.levels().isEmpty() && c.minLevel() <= c.maxLevel(), c.key() + " levels " + c.levels());
            for (int l : c.levels()) check(levelDamage.has(Js.str((double) l)), c.key() + " level " + l + " has a base damage");
            check(c.raw() == (c.stat() == null), c.key() + " is either raw or has a main option");
            if (c.raw()) raws++;
            else check(c.value() > 0 && (c.stat().equals("power") || stats.has(c.stat())), c.key() + " main stat " + c.stat() + " is an armor stat");
            check(c.rgb().length == 3 && !c.desc().isEmpty(), c.key() + " colour · description");
        }
        check(names.size() == 29, "concept names differ " + names.size());
        check(raws == 5, "five raw concepts (iron · steel · granite · bluesteel · starsteel) " + raws);
        check(WeaponConcepts.get("laevateinn").grade().equals("hero") && WeaponConcepts.get("frost").name().equals("서리"), "user's examples: 레바테인 (2026-12-31 영웅) · 서리");
        check(WeaponConcepts.get("mistilteinn").grade().equals("transcend") && WeaponConcepts.get("mistilteinn").levels().equals(List.of(60)), "the new transcend concept: 미스틸테인 60");

        // 아이템 ID · 종류 · 이름
        List<String> ids = WeaponConcepts.allIds();
        check(new HashSet<>(ids).size() == ids.size() && ids.size() == 567, "567 unique concept weapon ids " + ids.size());
        int greatswords = 0;
        for (String id : ids) {
            Weapon w = Weapons.parseWeapon(id);
            check(w != null && id.equals(w.id()) && w.concept() != null && !w.legacy() && w.skills() == null, id + " parses to a concept weapon");
            if (w == null) continue;
            WeaponConcepts.Concept c = WeaponConcepts.of(w);
            check(c != null && c.levels().contains(w.level()) && c.grade().equals(w.grade().id()), id + " concept · level · grade");
            if (w.type().equals("greatsword")) {
                greatswords++;
                check("laevateinn".equals(w.concept()) || "mistilteinn".equals(w.concept()), "greatsword only as laevateinn · mistilteinn " + id);
            }
            // 기본 공격력 = 예전 조합과 같음 (깡공은 × 1.08) — 구버전 조합 (지금 없는 레벨) 도 같은 식
            Weapon old = Weapons.weaponFrom(w.type(), w.level(), w.grade().id());
            if (old != null) {
                double base = c != null && c.raw() ? Weapons.round1(old.damage() * 1.08) : old.damage();
                check(near(w.damage(), base, 1e-9) && w.critMult() == old.critMult() && w.passive() == old.passive() && w.block() == old.block()
                        && java.util.Objects.equals(w.look(), WeaponConcepts.slash(w.concept()) == null ? old.look() : w.type() + "@" + w.concept()) && w.typeLabel().equals(old.typeLabel()), id + " base numbers as the old combination");
                check(old.concept() == null, "old combination has no concept " + old.id());
            }
            check(w.title().equals(c == null ? "" : c.name() + " " + WeaponConcepts.typeName(w.type())) && w.name().contains(w.title())
                    && w.name().contains("[" + w.level() + "렙]") && w.darkName().contains(w.title()), id + " name " + w.title());
        }
        check(greatswords == 6, "greatsword laevateinn tiers + mistilteinn " + greatswords);
        check(Weapons.conceptWeapon("sword", "frost", 30).title().equals("서리 검") && Weapons.conceptWeapon("dagger", "frost", 30).title().equals("서리 단검")
                && Weapons.conceptWeapon("bow", "laevateinn", 50).title().equals("레바테인 활"), "names: 서리 검 · 서리 단검 · 레바테인 활");
        check(Weapons.parseWeapon("rpg:sword_frost_l40") == null && Weapons.parseWeapon("rpg:greatsword_frost_l30") == null
                && Weapons.parseWeapon("rpg:sword_nothing_l30") == null && Weapons.conceptWeapon("sword", "frost", 35) == null, "unknown tier · type · concept do not parse");
        check(WeaponConcepts.parse("rpg:sword_l30_rare") == null && Weapons.parseWeapon("rpg:sword_l30_rare").concept() == null, "old ids stay old weapons");

        // 주옵션
        check("atk".equals(WeaponConcepts.mainStat(WeaponConcepts.get("flame"), "sword")) && "matk".equals(WeaponConcepts.mainStat(WeaponConcepts.get("flame"), "wand"))
                && "matk".equals(WeaponConcepts.mainStat(WeaponConcepts.get("laevateinn"), "greatsword")) && "matk".equals(WeaponConcepts.mainStat(
                        WeaponConcepts.get("laevateinn"), "scepter")) && "atk".equals(WeaponConcepts.mainStat(WeaponConcepts.get("laevateinn"), "hammer")),
                "power = attack % for physical types, magic % for the int types");
        check(WeaponConcepts.mainStat(WeaponConcepts.get("iron"), "sword") == null && WeaponConcepts.mainValue(WeaponConcepts.get("iron"), 10) == 0
                && near(WeaponConcepts.rawBonus(WeaponConcepts.get("iron")), 0.08, 1e-9) && WeaponConcepts.rawBonus(WeaponConcepts.get("frost")) == 0, "raw concept: no main option, +8% base");
        check(near(WeaponConcepts.mainValue(WeaponConcepts.get("volcanic"), 40), 9.6, 1e-9), "common 40 main = the base value (2026-12-23 ×1.2) " + WeaponConcepts.mainValue(WeaponConcepts.get("volcanic"), 40));
        check(near(WeaponConcepts.mainValue(WeaponConcepts.get("flame"), 40), 11.0, 1e-9), "rare 40 main × 1.15 " + WeaponConcepts.mainValue(WeaponConcepts.get("flame"), 40));
        WeaponConcepts.Concept lae = WeaponConcepts.get("laevateinn");
        WeaponConcepts.Concept mist = WeaponConcepts.get("mistilteinn");
        check(near(WeaponConcepts.mainValue(mist, 60), 21.8, 1e-9), "transcend 60 main " + WeaponConcepts.mainValue(mist, 60));
        check(near(WeaponConcepts.mainValue(lae, 40), 14.4, 1e-9) && near(WeaponConcepts.mainValue(lae, 60), 18.7, 1e-9)
                && WeaponConcepts.mainValue(lae, 50) > WeaponConcepts.mainValue(lae, 45), "hero laevateinn main grows with the level " + WeaponConcepts.mainValue(lae, 40) + " → "
                        + WeaponConcepts.mainValue(lae, 60));
        check(near(WeaponConcepts.levelMult(0), 0.5, 1e-9) && near(WeaponConcepts.levelMult(30), 0.85, 1e-9) && near(WeaponConcepts.levelMult(60), 1.3, 1e-9), "level curve");
        // 2027-01-01 레바테인 한 자루를 분해한 조각 = 미스틸테인 한 자루에 드는 조각 (영웅으로 내릴 때 한 약속)
        int need = 0;
        for (Obj rec : Crafting.conceptRecipes()) {
            if (!"mistilteinn".equals(rec.strOr("concept", "")) || !"sword".equals(rec.str("type"))) continue;
            for (Crafting.Material m : Crafting.craftMaterials(rec)) if (m.key().equals("laevateinn_shard")) need += (int) m.count();
        }
        WeaponConcepts.Back back = WeaponConcepts.salvageBack(Weapons.conceptWeapon("sword", "laevateinn", 60));
        check(back != null && back.mat().equals("laevateinn_shard") && need > 0 && back.count() == need, "one laevateinn breaks into the shards one mistilteinn needs: " + back + " / " + need);
        check(WeaponConcepts.salvageBack(Weapons.conceptWeapon("sword", "frost", 30)) == null, "other weapons give no material back");

        // 부옵션
        Random rnd = new Random(7);
        int[] counts = {0, 1, 2, 3, 4};
        String[] grades = {"common", "rare", "noble", "hero", "transcend"};
        for (int g = 0; g < grades.length; g++) check(WeaponConcepts.subCount(grades[g]) == counts[g], grades[g] + " sub count");
        Set<String> seenKinds = new HashSet<>();
        for (String id : ids) {
            Weapon w = Weapons.parseWeapon(id);
            WeaponConcepts.Concept c = WeaponConcepts.of(w);
            for (int n = 0; n < 6; n++) {
                List<ArmorGear.Sub> subs = WeaponConcepts.rollSubs(w, rnd::nextDouble);
                Set<String> kinds = new HashSet<>();
                boolean in = true;
                boolean fam = false;
                for (ArmorGear.Sub s : subs) {
                    kinds.add(s.kind());
                    seenKinds.add(s.kind());
                    double[] range = WeaponConcepts.subRange(s.kind(), w.level());
                    in &= s.value() >= Math.max(0.1, range[0]) - 1e-9 && s.value() <= Math.max(0.1, range[1]) + 1e-9 && stats.has(s.kind());
                    fam |= ArmorGear.family(WeaponConcepts.mainStat(c, w.type())).contains(s.kind());
                }
                if (subs.size() != WeaponConcepts.subCount(c.grade()) || !in || fam) { // 2026-12-28 같은 부옵션이 여러 줄 나올 수 있음
                    check(false, id + " sub roll " + subs);
                    break;
                }
            }
        }
        ok++;
        check(seenKinds.contains("atk") && seenKinds.contains("matk") && !seenKinds.contains("power") && seenKinds.contains("critDmg"), "sub kinds resolve power " + seenKinds);
        Weapon wand = Weapons.conceptWeapon("wand", "laevateinn", 50);
        check(!WeaponConcepts.subKinds("wand").contains("atk") && WeaponConcepts.subKinds("wand").contains("matk") && WeaponConcepts.subKinds("sword").contains("atk"),
                "sub pool by type");
        Map<String, Double> totals = WeaponConcepts.totals(wand, List.of(new ArmorGear.Sub("critDmg", 2.5), new ArmorGear.Sub("rune", 1.5)));
        check(near(totals.get("matk"), WeaponConcepts.mainValue(lae, 50), 1e-9) && near(totals.get("critDmg"), 2.5, 1e-9) && near(totals.get("rune"), 1.5, 1e-9)
                && totals.size() == 3, "totals = main + subs " + totals);
        check(WeaponConcepts.totals(Weapons.weaponFrom("sword", 40, "hero"), List.of(new ArmorGear.Sub("atk", 1))).isEmpty()
                && WeaponConcepts.rollSubs(Weapons.weaponFrom("sword", 40, "transcend"), rnd::nextDouble).isEmpty(), "old weapons have no options");
        check(WeaponConcepts.totals(Weapons.conceptWeapon("sword", "steel", 40), null).isEmpty(), "raw common weapon: nothing to add");

        // 예전 조합 → 컨셉 (같은 종류 · 등급 · 레벨)
        Map<String, Integer> mapped = new HashMap<>();
        for (String type : Weapons.allTypes()) {
            for (Grade g : r.grades()) {
                for (double lv : Weapons.levelsOf(type, g.id())) {
                    Weapon old = Weapons.weaponFrom(type, lv, g.id());
                    Weapon now = Weapons.currentWeapon(old);
                    if (g.id().equals("transcend")) {
                        // 2026-12-30 예전 초월은 새 초월이 아니라 레바테인 (영웅 — 같은 레벨) 으로, 그 칸의 지금 무기 (명령어 · 견본) 는 미스틸테인 60
                        check(now != null && "laevateinn".equals(now.concept()) && now.type().equals(type) && now.level() == old.level() && now.grade().id().equals("hero"),
                                old.id() + " → hero laevateinn " + (now == null ? null : now.id()));
                        check(Weapons.current(type, lv, "transcend") != null && Weapons.current(type, lv, "transcend").id().equals("rpg:" + type + "_mistilteinn_l60"),
                                "the transcend cell is mistilteinn " + type + " " + lv);
                        if (now != null) mapped.merge(now.concept(), 1, Integer::sum);
                        check(!old.legacy() && old.concept() == null && Weapons.parseWeapon(old.id()) == old, "old weapon itself unchanged " + old.id());
                        continue;
                    }
                    boolean same = now != null && now.concept() != null && now.type().equals(type) && now.level() == old.level() && now.grade().id().equals(g.id())
                            && now.damage() >= old.damage();
                    check(same, old.id() + " → " + (now == null ? null : now.id()));
                    if (now != null && now.concept() != null) mapped.merge(now.concept(), 1, Integer::sum);
                    check(now == Weapons.current(type, lv, g.id()) || (now != null && now.equals(Weapons.current(type, lv, g.id()))), "current = currentWeapon " + old.id());
                    check(!old.legacy() && old.concept() == null && Weapons.parseWeapon(old.id()) == old, "old weapon itself unchanged " + old.id());
                }
            }
        }
        check(mapped.keySet().equals(Set.of("iron", "steel", "bluesteel", "gold", "rune", "starsteel", "abyss", "laevateinn")), "concepts old weapons turn into " + mapped);
        check(Weapons.currentWeapon(Weapons.weaponFrom("sword", 0, "common")).id().equals("rpg:sword_iron_l0")
                && Weapons.currentWeapon(Weapons.weaponFrom("bow", 30, "common")).id().equals("rpg:bow_steel_l30")
                && Weapons.currentWeapon(Weapons.weaponFrom("wand", 20, "rare")).id().equals("rpg:wand_bluesteel_l20")
                && Weapons.currentWeapon(Weapons.weaponFrom("lance", 10, "noble")).id().equals("rpg:lance_gold_l10")
                && Weapons.currentWeapon(Weapons.weaponFrom("axe", 40, "noble")).id().equals("rpg:axe_starsteel_l40")
                && Weapons.currentWeapon(Weapons.weaponFrom("dagger", 35, "hero")).id().equals("rpg:dagger_abyss_l35")
                && Weapons.currentWeapon(Weapons.weaponFrom("greatsword", 55, "transcend")).id().equals("rpg:greatsword_laevateinn_l55"), "known mappings");
        // 구버전 조합 (지금 없는 레벨) 은 아래 단계로 — 요구 레벨이 오르지 않음
        Weapon legacy = Weapons.weaponFrom("sword", 45, "hero");
        check(legacy != null && legacy.legacy() && Weapons.currentWeapon(legacy).id().equals("rpg:sword_abyss_l40"), "legacy hero 45 → abyss 40");
        check(Weapons.currentWeapon(Weapons.weaponFrom("sword", 50, "common")).id().equals("rpg:sword_granite_l50")
                && Weapons.currentWeapon(Weapons.weaponFrom("sword", 35, "common")).id().equals("rpg:sword_steel_l30"), "legacy commons");
        Weapon frost = Weapons.conceptWeapon("sword", "frost", 30);
        check(Weapons.currentWeapon(frost) == frost && Weapons.currentWeapon(null) == null, "concept weapons are current");
        check(Weapons.current("sword", 50, "common").id().equals("rpg:sword_granite_l50") && Weapons.current("lance", 55, "common").id().equals("rpg:lance_granite_l55")
                && Weapons.current("greatsword", 0, "common") == null && Weapons.current("sword", 50, "rare").id().equals("rpg:sword_bluesteel_l40")
                && Weapons.current("sword", 20, "hero").id().equals("rpg:sword_abyss_l30"), "current cells (shop)");

        // 레벨 올리기
        Weapons.SmithStep s30 = Weapons.nextLevelOf(Weapons.conceptWeapon("sword", "abyss", 30));
        Weapons.SmithStep o30 = Weapons.nextLevelOf(Weapons.weaponFrom("sword", 30, "hero"));
        check(s30 != null && o30 != null && s30.to().id().equals("rpg:sword_abyss_l35") && s30.emerald() == o30.emerald() && s30.ore() == o30.ore(), "abyss 30 → 35 as hero 30 → 35");
        check(Weapons.nextLevelOf(Weapons.conceptWeapon("sword", "abyss", 35)).to().id().equals("rpg:sword_abyss_l40")
                && Weapons.nextLevelOf(Weapons.conceptWeapon("sword", "abyss", 40)) == null, "abyss 35 → 40 → end");
        int lv = 40;
        Weapon cur = Weapons.conceptWeapon("greatsword", "laevateinn", 40);
        while (true) {
            Weapons.SmithStep s = Weapons.nextLevelOf(cur);
            Weapons.SmithStep o = Weapons.nextLevelOf(Weapons.weaponFrom("greatsword", lv, "transcend"));
            if (s == null) break;
            check(o != null && s.to().level() == lv + 5 && "laevateinn".equals(s.to().concept()) && s.gold() == o.gold() && s.items().equals(o.items()), "laevateinn " + lv + " → " + (lv + 5));
            cur = s.to();
            lv += 5;
        }
        check(lv == 60, "laevateinn rises to 60 " + lv);
        check(Weapons.levelUpConcept("laevateinn") && !Weapons.levelUpConcept("mistilteinn") && Weapons.levelUpName().equals("레바테인")
                && Weapons.nextLevelOf(Weapons.conceptWeapon("sword", "mistilteinn", 60)) == null, "level-ups by concept: laevateinn only");
        check(Weapons.nextLevelOf(Weapons.conceptWeapon("sword", "worldtree", 40)) == null && Weapons.nextLevelOf(frost) == null
                && Weapons.nextLevelOf(Weapons.conceptWeapon("sword", "steel", 30)) == null, "other concepts do not level up");

        // 설명 · 값
        List<String> info = Weapons.weaponInfo(frost);
        check(String.join("\n", info).contains("주옵션") && String.join("\n", info).contains("재사용 대기 감소 +4.7%") && String.join("\n", info).contains("얻을 때 1개 굴림"),
                "frost lore " + info);
        List<String> rolled = Weapons.weaponInfo(frost, false, 0, List.of(new ArmorGear.Sub("critDmg", 2.1)));
        check(String.join("\n", rolled).contains("치명타 피해 §f+2.1%") && !String.join("\n", rolled).contains("굴림"), "rolled sub line " + rolled);
        // 2026-12-23 운영자 부옵션 명령어 (/부옵션 비우기): 굴린 뒤 빈 목록 = 부옵션 없음 (칸 없음) · 견본 (null) 만 "얻을 때 N개 굴림"
        String cleared = String.join("\n", Weapons.weaponInfo(frost, false, 0, List.of()));
        String clearedDark = String.join("\n", Weapons.weaponInfo(frost, true, 0, List.of()));
        check(!cleared.contains("부옵션") && !cleared.contains("굴림") && !clearedDark.contains("부옵션") && cleared.contains("주옵션"), "cleared subs\n" + cleared);
        for (String k : WeaponConcepts.subKinds("sword")) check(ArmorGear.statKinds().contains(k), "weapon sub kind is a stat kind " + k);
        String steel = String.join("\n", Weapons.weaponInfo(Weapons.conceptWeapon("sword", "steel", 40)));
        check(steel.contains("깡공") && steel.contains("기본 공격력 +8%") && !steel.contains("부옵션"), "raw common lore " + steel);
        String lore = String.join("\n", Weapons.weaponInfo(Weapons.conceptWeapon("sword", "mistilteinn", 60)));
        check(lore.contains("특수 능력") && lore.contains("맹세하지 않은 가지") && lore.contains("12칸") && lore.contains("50%") && lore.contains("공격력 · 마력 +21.8%")
                && lore.contains("얻을 때 4개 굴림"), "mistilteinn lore " + lore);
        String laeInfo = String.join("\n", Weapons.weaponInfo(Weapons.conceptWeapon("sword", "laevateinn", 60)));
        check(!laeInfo.contains("특수 능력") && laeInfo.contains("공격력 · 마력 +18.7%") && laeInfo.contains("얻을 때 3개 굴림"), "hero laevateinn lore: three subs, no ability " + laeInfo);
        String dark = String.join("\n", Weapons.weaponInfo(frost, true, 0));
        check(dark.contains("§r§8주옵션: §0재사용 대기 감소 +4.7%") && !dark.contains("§e") && !dark.contains("§f"), "dark lore " + dark);
        check(String.join("\n", Weapons.weaponInfo(Weapons.weaponFrom("sword", 30, "rare"))).contains("주옵션") == false, "old weapon lore has no concept lines");
        check(Weapons.shopPrice(Weapons.conceptWeapon("sword", "steel", 30)) == Weapons.shopPrice(Weapons.weaponFrom("sword", 30, "common"))
                && Weapons.shopPrice(Weapons.conceptWeapon("sword", "granite", 55)) == SilverScale.round(44 * SilverScale.of(55)), "shop prices (2026-12-26 실버 단위) " + Weapons.shopPrice(Weapons.conceptWeapon("sword", "granite", 55)));
        check(WeaponConcepts.special(mist) != null && WeaponConcepts.special(lae) == null && WeaponConcepts.special(WeaponConcepts.get("frost")) == null
                && WeaponConcepts.special(mist, "stacks", 0) == 5, "special ability rules: transcend only");

        // 제작법 (컨셉 무기 하나마다 하나)
        List<Obj> recipes = Crafting.conceptRecipes();
        Map<String, Integer> per = new HashMap<>();
        Set<String> made = new HashSet<>();
        for (Obj rc : recipes) {
            Weapon w = Weapons.conceptWeapon(rc.str("type"), rc.str("concept"), (int) rc.num("level"));
            check(w != null && w.grade().id().equals(rc.str("grade")) && !Crafting.craftMaterials(rc).isEmpty() && rc.num("emerald") > 0, "recipe of a concept weapon " + rc);
            if (w != null) check(made.add(w.id()), "one recipe per weapon " + w.id());
            per.merge(rc.str("concept"), 1, Integer::sum);
        }
        int oldHero = 0;
        int oldTranscend = 0;
        int oldNoble = 0;
        for (Obj rc : Crafting.RECIPES) {
            if (rc.str("grade").equals("hero")) oldHero++;
            if (rc.str("grade").equals("transcend") && !rc.str("type").equals("greatsword")) oldTranscend++;
            if (rc.str("grade").equals("noble")) oldNoble++;
        }
        // 예전 제작법 (영웅 8 · 초월 8 · 고귀 8 — 황금 10 · 20렙) + 예전에 없던 종류를 채운 제작법 (심해 활, 세계수 검, 황금 여섯 종류 …)
        // 2026-12-31 제작은 고를 수 있는 직업의 무기 일곱만 (Jobs.weaponTypes — 숨긴 직업의 방패 · 마검 · 창 · 낫 은 없음)
        List<String> use = Jobs.weaponTypes();
        int n = use.size();
        check(n == 8 && per.getOrDefault("abyss", 0) == n && per.getOrDefault("worldtree", 0) == n && per.getOrDefault("gold", 0) == n * 2 && oldHero == 9
                && oldTranscend == 9 && oldNoble == 10, "old recipes make abyss · worldtree · gold " + per);
        for (String t : use) {
            check(made.contains("rpg:" + t + "_abyss_l30") && made.contains("rpg:" + t + "_worldtree_l40"), "abyss · worldtree can be crafted as " + t);
        }
        for (Obj rc : recipes) check(use.contains(rc.str("type")), "no recipe for a hidden job's weapon " + rc.str("type"));
        check(WeaponConcepts.shownTypes(WeaponConcepts.get("mistilteinn")).equals(use) && WeaponConcepts.types(WeaponConcepts.get("mistilteinn")).size() == 12,
                "shown types are the ones in use, the items of all types stay");
        for (Obj rc : recipes) check(!rc.has("types") && !rc.has("_types"), "recipe carries no rule-only keys " + rc);
        check(per.getOrDefault("laevateinn", 0) == n && per.getOrDefault("frost", 0) == n && per.getOrDefault("starsteel", 0) == n, "concept recipes cover every type in use " + per);
        for (WeaponConcepts.Concept c : all) {
            // 깡공 가운데 상점 레벨 (0 ~ 40) 의 일반 · 희귀 (철 · 강철 · 푸른 강철) 만 상점 — 별철 (고귀) · 화강암 (50 · 55렙: 상점이 없는 레벨) 은 제작
            boolean shop = c.raw() && !c.key().equals("starsteel") && !c.key().equals("granite");
            // 2026-12-30 재료가 아직 정해지지 않은 컨셉 (미스틸테인) 은 제작법도 상점도 없고 대장장이 창에 자물쇠 칸으로만
            boolean soon = WeaponConcepts.soon(c.grade()).stream().anyMatch(x -> x.concept().key().equals(c.key()));
            check(!soon, c.key() + " not craftable yet"); // 2027-01-01 미스틸테인도 발드르 재료로 열림
            check((shop || soon) == !per.containsKey(c.key()), c.key() + (soon ? " has no recipe yet" : shop ? " is sold (no recipe)" : " can be crafted"));
        }
        // 2026-12-11 얻을 곳이 없는 컨셉 무기가 없음: 상점 (상점 레벨의 일반 · 희귀 칸) · 제작 · 레벨 올리기로 닿지 않는 것은 예전 무기가 바뀐 것 · 퀘스트 보상뿐
        // (황금 0 · 5 · 15 = 예전 고귀, 레바테인 40 · 45렙 = 예전 초월 — 2026-12-24 황금 10 · 20 은 제작)
        // 2026-12-31 숨긴 직업의 무기 (방패 · 마검 · 창 · 낫) 는 상점에도 제작에도 없음 — 여기서는 쓰는 종류만 봄
        Set<String> reach = new HashSet<>(made);
        for (String type : use) {
            for (double shopLv : new double[] {0, 5, 10, 15, 20, 30, 40}) {
                for (String g : List.of("common", "rare")) {
                    Weapon sw = Weapons.isValidWeapon(shopLv, g, type) ? Weapons.current(type, shopLv, g) : null;
                    if (sw != null) reach.add(sw.id());
                }
            }
        }
        boolean grew = true;
        while (grew) {
            grew = false;
            for (String id : new ArrayList<>(reach)) {
                Weapon from = Weapons.parseWeapon(id);
                Weapons.SmithStep step = from == null ? null : Weapons.nextLevelOf(from);
                if (step != null && step.to() != null && reach.add(step.to().id())) grew = true;
            }
        }
        Set<String> noSource = new java.util.TreeSet<>();
        for (String id : WeaponConcepts.allIds()) {
            WeaponConcepts.Parsed pp = WeaponConcepts.parse(id);
            if (use.contains(pp.type()) && !reach.contains(id)) noSource.add(pp.concept() + "@" + pp.level());
        }
        check(noSource.equals(Set.of("gold@0", "gold@5", "gold@15", "laevateinn@40", "laevateinn@45")),
                "only converted · quest weapons have no shop / craft / raise source " + noSource);
        check(WeaponConcepts.craftTarget("axe", "transcend", 40).id().equals("rpg:axe_worldtree_l40") && WeaponConcepts.craftTarget("sword", "hero", 30).id().equals(
                "rpg:sword_abyss_l30") && WeaponConcepts.craftTarget("greatsword", "transcend", 40) == null
                && WeaponConcepts.craftTarget("lance", "noble", 20).id().equals("rpg:lance_gold_l20"), "old recipe targets");
        check(Crafting.craftUseLines("boss", "laevateinn_shard").equals(List.of("§r§f레바테인 무기 §7영웅 " + SilverScale.mats(10), "§r§f미스틸테인 무기 §7초월 "
                + SilverScale.mats(10))) && Crafting.craftUseLines("boss", "baldr_twig").equals(List.of("§r§f미스틸테인 무기 §7초월 12")), "shard use line " + Crafting.craftUseLines("boss", "laevateinn_shard"));
        List<String> wolf = Crafting.craftUseLines("drop", "frost_wolf");
        check(wolf.contains("§r§f서리 무기 §7희귀 " + SilverScale.mats(12)) && wolf.contains("§r§f늑대뼈 무기 §7일반 " + SilverScale.mats(8)) && wolf.stream().noneMatch(l -> l.contains(" 창 ")), "frost wolf loot uses " + wolf);
        List<String> ink = Crafting.craftUseLines("boss", "kraken_ink");
        check(ink.contains("§r§f심해 단검 §7영웅 " + SilverScale.mats(8)) && ink.stream().noneMatch(l -> l.contains("무기 §7")), "kraken ink uses (per weapon) " + ink);

        // 특수 능력 글은 여러 줄 (한 줄 너비 24 — 설명 창이 화면을 넘지 않게) · 끊어도 글자는 그대로
        List<String> laeLore = WeaponConcepts.lore(Weapons.conceptWeapon("sword", "mistilteinn", 60), List.of(), false);
        int headAt = -1;
        for (int i = 0; i < laeLore.size(); i++) if (laeLore.get(i).contains("특수 능력")) headAt = i;
        List<String> body = headAt < 0 ? List.of() : laeLore.subList(headAt + 1, laeLore.size());
        StringBuilder joined = new StringBuilder();
        boolean narrow = body.size() >= 3;
        for (String l : body) {
            String plain = l.replaceAll("§.", "").trim();
            double wdt = 0;
            for (int i = 0; i < plain.length(); i++) wdt += plain.charAt(i) >= 0x1100 ? 1 : 0.6;
            narrow &= wdt <= 24 + 1e-9 && l.startsWith("§r§f  ");
            joined.append(joined.length() > 0 ? " " : "").append(plain);
        }
        check(narrow && joined.toString().equals(WeaponConcepts.specialText(mist)) && joined.toString().endsWith("줍니다."), "special text wraps into short lines " + body);
        check(WeaponConcepts.wrap("", 10).isEmpty() && WeaponConcepts.wrap("가나다 라마바", 3).equals(List.of("가나다", "라마바"))
                && WeaponConcepts.wrap("가나다라마바사 아", 3).equals(List.of("가나다라마바사", "아")) && WeaponConcepts.wrap("ab cd", 10).equals(List.of("ab cd")), "wrap");

        // 2026-12-12 무기 분해 골드: 등급 값 × 레벨 배율 (반올림 — 0 이면 분해할 수 없음), 예전 조합 무기는 0
        // 2026-12-30 제 참격 색이 있는 컨셉 (레바테인 · 미스틸테인): 종류의 모양 (폭 · 길이) 은 그대로, 색만 컨셉의 것 — 활 · 완드는 화살 · 빛줄기 색
        for (String key : List.of("laevateinn", "mistilteinn")) {
            WeaponConcepts.Concept c = WeaponConcepts.get(key);
            for (String type : WeaponConcepts.types(c)) {
                Weapon w = Weapons.conceptWeapon(type, key, 60);
                Obj st = Weapons.slashStyle(w.look());
                Obj plain = Weapons.slashStyle(type);
                check(st != null && st.list("glow").equals(WeaponConcepts.slash(key).list("glow")) && st.has("core") && !st.has("base")
                        && (plain == null || java.util.Objects.equals(st.get("size"), plain.get("size")) && java.util.Objects.equals(st.get("shape"), plain.get("shape"))),
                        w.id() + " slash colors " + (st == null ? null : st.keys()));
            }
        }
        check(Weapons.slashStyle("sword@frost") == null && Weapons.conceptWeapon("sword", "frost", 30).look() == null, "other concepts keep the type style");
        check(WeaponConcepts.salvageEnabled(), "weapon salvage rules present");
        Map<String, Integer> gold = new java.util.LinkedHashMap<>();
        for (String id : WeaponConcepts.allIds()) {
            Weapon w = Weapons.parseWeapon(id);
            int g = WeaponConcepts.salvageGold(w);
            WeaponConcepts.Parsed pp = WeaponConcepts.parse(id);
            Integer prev = gold.put(w.grade().id() + "@" + pp.level(), g);
            check(prev == null || prev == g, id + " gold depends only on grade · level " + g);
            check(g >= 0 && g <= 45, id + " gold " + g);
        }
        check(gold.get("common@0") == 0 && gold.get("common@5") == 0 && gold.get("common@10") == 0 && gold.get("common@15") == 0 && gold.get("common@20") == 1
                && gold.get("common@40") == 1 && gold.get("common@55") == 1, "common gold: none under level 20, then 1 " + gold);
        check(gold.get("rare@0") == 0 && gold.get("rare@5") == 1 && gold.get("rare@10") == 1 && gold.get("rare@20") == 1 && gold.get("rare@30") == 2 && gold.get("rare@40") == 2
                && gold.get("rare@50") == 3, "rare gold 0 ~ 3 " + gold);
        check(gold.get("noble@0") == 1 && gold.get("noble@10") == 1 && gold.get("noble@15") == 2 && gold.get("noble@20") == 2 && gold.get("noble@30") == 3
                && gold.get("noble@40") == 4, "noble gold 1 ~ 4 " + gold);
        check(gold.get("hero@30") == 8 && gold.get("hero@35") == 9 && gold.get("hero@40") == 10, "hero gold 8 ~ 10 " + gold);
        check(gold.get("hero@50") == 13 && gold.get("hero@60") == 15 && !gold.containsKey("noble@50"), "hero laevateinn gold 10 ~ 15 " + gold);
        check(gold.get("transcend@60") == 45, "transcend gold 45 " + gold);
        check(WeaponConcepts.salvageGold(Weapons.parseWeapon("rpg:sword_l40_transcend")) == 0 && WeaponConcepts.salvageGold(null) == 0, "old combination weapons give no gold");
        // 가장 싼 골드 길: 전리품만으로 만드는 무기 (보스 재료 없음) 마다 재료 값 (전리품 판매가 + 실버) ÷ 골드 — 퀘스트가 주는 골드 비율 (실버 40 ~ 50 당 1) 보다
        // 싸게 골드가 되는 제작법이 없어야 함
        Obj dropRules = r.obj("MONSTER_DROPS");
        double cheapest = Double.MAX_VALUE;
        String cheapestId = "";
        int goldRecipes = 0;
        for (Obj rc : Crafting.conceptRecipes()) {
            Weapon w = Weapons.conceptWeapon(rc.str("type"), rc.str("concept"), (int) rc.num("level"));
            int g = WeaponConcepts.salvageGold(w);
            if (g <= 0) continue;
            double value = rc.num("emerald");
            boolean boss = false;
            for (Crafting.Material mt : Crafting.craftMaterials(rc)) {
                if (mt.kind().equals("drop")) value += mt.count() * dropRules.obj(mt.key()).num("price");
                else boss = true;
            }
            if (boss) continue; // 보스 재료가 드는 무기 (영웅 · 초월) 는 보스를 잡아야 만듦
            goldRecipes++;
            if (value / g < cheapest) {
                cheapest = value / g;
                cheapestId = w.id();
            }
        }
        check(goldRecipes > 100 && cheapest >= 40, "no loot-only recipe makes 1 gold out of less than 40 silver worth of materials — cheapest " + cheapestId + " " + cheapest);
        System.out.println("  cheapest loot → gold: " + cheapestId + " " + cheapest + " silver worth per gold (" + goldRecipes + " recipes give gold)");

        System.out.println("WeaponConceptsTest: " + ok + " ok, " + BAD.size() + " bad");
        for (String b : BAD) System.out.println("  BAD " + b);
        if (!BAD.isEmpty()) System.exit(1);
    }
}
