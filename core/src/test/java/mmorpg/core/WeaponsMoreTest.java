package mmorpg.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 12단계 시험 (JUnit 없이 main — check-core.sh): 새 무기 종류 4개 (자바 전용 덧붙임 — 창 · 낫 · 전투 망치 · 성스러운 홀).
 * <ul>
 * <li>있는 조합: 일반 · 희귀 0 ~ 40렙 (다른 무기와 같은 레벨 — 무기 상점), 고귀 10 · 20렙, 영웅 30 · 35 · 40렙, 초월 40렙 (그 밖의 조합 · 구버전 없음),
 *     이름 · 종류 글자, 일반 · 희귀는 스킬 없음 · 같은 레벨 칼과 같은 값 · 요구 스탯 2:1</li>
 * <li>요구 스탯 (두 스탯 2:1 — 40렙 초월 74 + 36), 피해 배율 (1포인트당 그 스탯의 다른 무기와 같은 비율), 근접 · 마법 피해</li>
 * <li>세기: 40렙 초월 · 스탯 125 (주 89 · 다른 36) 의 평균 평타가 칼 · 단검 쪽과 비슷 (망치 · 홀은 체력 몫만큼 낮게), 초월 스킬1 실효 피해가
 *     그람 화룡 돌진과 ±8%, 스킬2 = 스킬1 × 1.55~1.65, 영웅 = 초월 스킬1 의 0.7배 (HeroSkillsTest)</li>
 * <li>설명 줄 (기본 공격 특징 · 스킬 조작), 제작 (고귀는 전리품 + 에메랄드만, 영웅 · 초월은 보스 재료, 쪽마다 9칸 안), 스탯 창 글자, 정령왕 강림</li>
 * </ul>
 * 하나라도 틀리면 종료 코드 1.
 */
public final class WeaponsMoreTest {
    private WeaponsMoreTest() {}

    private static final List<String> BAD = new ArrayList<>();
    private static int ok;

    private static void check(boolean cond, String what) {
        if (cond) ok++;
        else BAD.add(what);
    }

    private static void near(double a, double b, double eps, String what) {
        check(Math.abs(a - b) <= eps, what + " (" + a + " vs " + b + ")");
    }

    private static final List<String> MORE = List.of("lance", "scythe", "hammer", "scepter", "tome"); // 2027-01-02 마법책 (정령술사)

    /** 40렙 초월 · 스탯 125 의 찍은 스탯 (주 스탯 89 · 다른 스탯 36, 한 스탯 무기는 그 스탯 125) */
    private static Map<String, Double> build(Weapon w) {
        Map<String, Double> s = new HashMap<>();
        for (String k : List.of("str", "dex", "int", "vit")) s.put(k, 0.0);
        if (StatRoles.enabled()) {
            // 2026-12-05 스탯 역할 2판: 요구 스탯 없음 — 직업 없이 무기 종류의 스탯 (마력이면 125, 아니면 105 + 민첩 20 — 처음 몇 포인트의 치명)
            String ws = StatRoles.weaponStat(w.type());
            if (StatRoles.isMagicType(w.type())) s.put(ws, 125.0);
            else {
                s.put(ws, 105.0);
                s.put("dex", 20.0);
            }
            return s;
        }
        if (w.reqs().size() == 1) s.put(w.stat(), 125.0);
        else {
            s.put(w.reqs().get(0).stat(), 89.0);
            s.put(w.reqs().get(1).stat(), 36.0);
        }
        return s;
    }

    /** 평균 평타 (치명타 평균 포함) */
    private static double avgHit(Weapon w) {
        Map<String, Double> b = build(w);
        // 2026-12-05 스탯 역할: 치명 = 민첩 (마법 평타 없음 · × magicMult)
        double crit = 1 + Combat.critChanceOf(w, b, 0) * (Combat.critMultOf(w, b, 0) - 1); // 3판: + 민첩 치명타 피해
        return w.damage() * Combat.statMultiplier(b, w) * crit * (StatRoles.isMagicBasic(w, null) ? StatRoles.magicMult() : 1);
    }

    public static void main(String[] argv) {
        check(Rules.hasMore(), "overlay present");
        check(Weapons.moreTypes().equals(MORE), "more types " + Weapons.moreTypes());
        List<String> all = new ArrayList<>(Rules.get().strings("TYPE_ORDER"));
        all.add("greatsword");
        all.addAll(MORE);
        check(Weapons.allTypes().equals(all), "all types " + Weapons.allTypes());

        Map<String, String[]> names = Map.of("lance", new String[] {"황금 기사창", "브륀힐드의 창", "궁니르", "창"}, "scythe",
                new String[] {"황금 초승달낫", "프레이르의 낫", "노른의 낫", "낫"}, "hammer", new String[] {"황금 전투망치", "마그니의 망치", "묠니르", "전투 망치"}, "scepter",
                new String[] {"황금 성광홀", "에이르의 홀", "다그의 태양홀", "성스러운 홀"}, "tome", new String[] {"황금 비전서", "미미르의 비망록", "무녀의 예언서", "마법책"});
        Map<String, String[]> basics = Map.of("lance", new String[] {"철 장창", "푸른 강철창"}, "scythe", new String[] {"철 전투낫", "청강 전투낫"}, "hammer",
                new String[] {"철 전투망치", "푸른 강철 망치"}, "scepter", new String[] {"견습 사제의 홀", "청수정 성홀"}, "tome",
                new String[] {"견습 마법책", "청수정 마법책"});
        Map<String, String[]> stats = Map.of("lance", new String[] {"str", "dex"}, "scythe", new String[] {"dex", "int"}, "hammer", new String[] {"str", "vit"},
                "scepter", new String[] {"int", "vit"});
        Weapon gram = Weapons.weaponFrom("sword", 40, "transcend");
        for (String type : MORE) {
            // 조합
            for (Grade g : Rules.get().grades()) {
                for (double lv : Rules.get().numbers("ALL_LEVELS")) {
                    boolean basic = (g.id().equals("common") || g.id().equals("rare")) && Rules.get().numbers("LEVELS").contains(lv);
                    boolean want = basic || (g.id().equals("noble") && (lv == 10 || lv == 20)) || (g.id().equals("hero") && lv >= 30 && lv <= 40)
                            || (g.id().equals("transcend") && lv >= 40 && lv <= 60); // 0.36.0 초월 45 ~ 60렙 (레벨 올리기)
                    Weapon w = Weapons.weaponFrom(type, lv, g.id());
                    check(Weapons.isValidWeapon(lv, g.id(), type) == want, type + " " + g.id() + " " + lv + " valid " + want);
                    check((w != null) == want, type + " " + g.id() + " " + lv + " parses " + want);
                    if (w != null) check(!w.legacy(), type + " " + g.id() + " " + lv + " not legacy");
                }
            }
            check(Weapons.parseWeapon("rpg:" + type + "_l5_noble") == null && Weapons.parseWeapon("rpg:" + type + "_l20_hero") == null
                    && Weapons.parseWeapon("rpg:" + type + "_l35_common") == null && Weapons.parseWeapon("rpg:" + type + "_l35_rare") == null, type + " no other combos");
            // 일반 · 희귀 (0 ~ 40렙 — 다른 무기와 같은 레벨 · 무기 상점): 이름 · 스킬 없음 · 같은 레벨 칼과 같은 값 · 요구 스탯 2:1
            String[] basicNames = basics.get(type);
            for (double lv : Rules.get().numbers("LEVELS")) {
                Weapon c = Weapons.weaponFrom(type, lv, "common");
                Weapon r = Weapons.weaponFrom(type, lv, "rare");
                if (c == null || r == null) continue;
                check(c.title().equals(basicNames[0]) && r.title().equals(basicNames[1]), type + " common · rare names " + c.title() + " " + r.title());
                check(c.skills() == null && r.skills() == null, type + " " + lv + " common · rare no skills");
                check(Weapons.shopPrice(c) == Weapons.shopPrice(Weapons.weaponFrom("sword", lv, "common"))
                        && Weapons.shopPrice(r) == Weapons.shopPrice(Weapons.weaponFrom("sword", lv, "rare")), type + " " + lv + " shop price = sword");
                double unit = (lv + 1) * 2.5; // 희귀 (등급 번호 1)
                if (type.equals("tome")) check(r.reqs().size() == 1 && r.reqs().get(0).stat().equals("int"), "tome " + lv + " one stat (int) " + r.reqs());
                else check(r.reqs().size() == 2 && Math.abs(r.reqs().get(0).value() + r.reqs().get(1).value() - Math.round(unit)) <= 1
                        && r.reqs().get(0).value() >= r.reqs().get(1).value() * 1.8, type + " " + lv + " rare reqs 2:1 " + r.reqs());
                check(c.damage() < r.damage(), type + " " + lv + " common < rare damage");
            }
            Weapon n10 = Weapons.weaponFrom(type, 10, "noble");
            Weapon h30 = Weapons.weaponFrom(type, 30, "hero");
            Weapon t40 = Weapons.weaponFrom(type, 40, "transcend");
            if (n10 == null || h30 == null || t40 == null) continue;
            String[] nm = names.get(type);
            check(n10.title().equals(nm[0]) && h30.title().equals(nm[1]) && t40.title().equals(nm[2]), type + " names " + n10.title() + " " + h30.title() + " " + t40.title());
            check(t40.typeLabel().equals(nm[3]), type + " label " + t40.typeLabel());
            check(t40.id().equals("rpg:" + type + "_l40_transcend"), type + " id " + t40.id());
            // 요구 스탯 · 피해 배율
            String[] st = type.equals("tome") ? null : stats.get(type); // 2027-01-02 마법책은 마력 하나 (완드처럼)
            if (st == null) check(t40.reqs().size() == 1 && t40.reqs().get(0).stat().equals("int"), type + " req stats " + t40.reqs());
            if (st != null) check(t40.reqs().size() == 2 && t40.reqs().get(0).stat().equals(st[0]) && t40.reqs().get(1).stat().equals(st[1]), type + " req stats " + t40.reqs());
            if (st != null) check(t40.reqs().get(0).value() == 74 && t40.reqs().get(1).value() == 36, type + " 40 transcend reqs 74 + 36 " + t40.reqs());
            if (StatRoles.enabled()) {
                // 2026-12-05 스탯 역할 2판: 직업 없이 든 평타 = 무기 종류의 스탯 하나 (홀 마력 · 망치 체력 · 창 · 낫 힘) — 1포인트당 무기 종류의 perPoint 또는 계수
                String ws = StatRoles.weaponStat(type);
                check(t40.scaling().size() == 1 && t40.scaling().get(0).stat().equals(ws), type + " scaling stat " + t40.scaling());
                near(t40.scaling().get(0).per(), StatRoles.typePer(type, t40.typeDef(), ws), 1e-12, type + " per point");
                near(t40.scaling().get(0).per(), type.equals("scepter") ? 0.015 : StatRoles.rate(ws), 1e-12, type + " per point value");
            } else {
                check(t40.scaling().size() == 2 && t40.scaling().get(0).stat().equals(st[0]) && t40.scaling().get(1).stat().equals(st[1]), type + " scaling stats");
                for (Weapons.Scaling sc : t40.scaling()) {
                    double want = sc.stat().equals("vit") ? 0.005 : Stats.damagePerPoint(sc.stat());
                    near(sc.per(), want, 1e-12, type + " " + sc.stat() + " per point");
                }
            }
            check(Combat.isMeleeWeapon(t40) && Combat.isMeleeWeapon(n10), type + " melee");
            check(!Weapons.isRangedType(type), type + " not ranged");
            check(Weapons.isMagicType(type) == List.of("scepter", "tome").contains(type), type + " magic only for the scepter and the tome");
            // 2026-11-16 무기 스킬 지움 (사용자 "무기 스킬도 빼고 대신 무기 디자인을 늘리건데"): 자바 판은 어느 등급도 스킬이 없음
            check(n10.skills() == null && Weapons.weaponFrom(type, 20, "noble").skills() == null && h30.skills() == null && t40.skills() == null,
                    type + " no weapon skills");
            // 설명 줄
            List<String> lore = Weapons.weaponInfo(t40);
            check(lore.stream().noneMatch(l -> l.contains("버튼: 스킬") || l.contains("웅크리면: 스킬") || l.contains("스킬:")), type + " no skill lines " + lore);
            String trait = switch (type) {
                case "lance" -> "찌르기: 사거리";
                case "scythe" -> "넓게 베기";
                case "hammer" -> "내려찍기";
                case "tome" -> "정령 탄";
                default -> "성스러운 일격";
            };
            check(lore.stream().anyMatch(l -> l.contains(trait)), type + " trait line " + trait);
            check(lore.stream().noneMatch(l -> l.contains("마법 피해")), type + " no weapon-skill magic line");
        }
        // 0.44.1 강화 줄 (자바 전용): 피해 % 대신 더해진 공격력 — "공격력 26.4 (기본 20.6)" · "강화 +7 · 공격력 +5.8"
        if (Rules.hasMore()) {
            Weapon hs = Weapons.weaponFrom("sword", 35, "hero");
            List<String> enhLore = Weapons.weaponInfo(hs, false, 7);
            double eff = Weapons.round1(hs.damage() * (1 + Enhance.enhanceBonus(7)));
            // 2026-12-23 보이는 단위 (Units ×250 — 사용자 "공격력 53.2는 좀 아니라고 … 그냥 1XXXX")
            String plus = Units.text(eff - hs.damage(), Js.str(Weapons.round1(eff - hs.damage())), hs.level()); // 2026-12-24 무기 레벨의 단위
            check(enhLore.stream().anyMatch(l -> l.contains("공격력 §f" + Units.text(eff, Js.str(eff), hs.level()))), "enhanced attack line " + enhLore);
            check(enhLore.stream().anyMatch(l -> l.contains("강화 +7") && l.contains("공격력 +" + plus) && !l.contains("%")), "enhance line shows attack +" + plus + " " + enhLore);
            // 2026-11-08 (사용자 "무기 공격력만으로 표시 … %로 쎄지는게 아니라" · "깡딜로 하자"): 모든 무기가 "공격력", 스탯 줄은 1 포인트가 더하는 공격력 (강화 반영)
            double per7raw = hs.damage() * (1 + Enhance.enhanceBonus(7)) * hs.scaling().get(0).per(); // 2026-12-05 스탯 역할 2판: 힘 1.5%
            String per7 = Units.text(per7raw, Js.str(Weapons.flatPer(per7raw)), hs.level());
            check(enhLore.stream().anyMatch(l -> l.contains("힘 1당 공격력 §f+" + per7)) && enhLore.stream().noneMatch(l -> l.contains("1포인트당 피해")),
                    "stat line is flat attack per point +" + per7 + " " + enhLore);
            for (String t : List.of("bow", "dagger", "shield")) {
                List<String> l2 = Weapons.weaponInfo(Weapons.weaponFrom(t, 40, t.equals("shield") ? "hero" : "transcend"));
                check(l2.stream().anyMatch(l -> l.contains("공격력 §f")) && l2.stream().noneMatch(l -> l.contains("화살 피해") || l.contains("피해 §f+")),
                        t + " lore uses attack " + l2);
            }
            // 2026-12-23 완드 · 홀 = 마력 +N (MagicWeapons — 사용자 "완드에 공격력 말고 마력 깡스탯으로 바꾸자 홀도 똑같이"): 공격력 줄 없음 · 마력 1당 피해
            for (String t : List.of("wand", "scepter", "tome")) {
                Weapon mw = Weapons.current(t, 40, "transcend") != null ? Weapons.current(t, 40, "transcend") : Weapons.weaponFrom(t, 40, "transcend");
                List<String> l3 = Weapons.weaponInfo(mw);
                check(l3.stream().anyMatch(l -> l.contains("마력 §f+" + MagicWeapons.weaponInt(mw, 0))) && l3.stream().noneMatch(l -> l.contains("공격력"))
                        && l3.stream().anyMatch(l -> l.contains("마력 1당 피해")), t + " lore uses magic +N " + l3);
            }
            check(Weapons.weaponInfo(Weapons.weaponFrom("wand", 40, "transcend")).stream().anyMatch(l -> l.contains("마력") && l.contains("마법 피해 (방어 무시)")),
                    "wand keeps magic note");
        }
        // 평균 평타: 창 · 낫은 칼 · 단검과 ±8%, 망치는 방패와 도끼 사이, 홀은 완드의 0.7배 이상
        double sword = avgHit(gram);
        double dagger = avgHit(Weapons.weaponFrom("dagger", 40, "transcend"));
        double shield = avgHit(Weapons.weaponFrom("shield", 40, "transcend"));
        double axe = avgHit(Weapons.weaponFrom("axe", 40, "transcend"));
        double wand = avgHit(Weapons.weaponFrom("wand", 40, "transcend"));
        double lance = avgHit(Weapons.weaponFrom("lance", 40, "transcend"));
        double scythe = avgHit(Weapons.weaponFrom("scythe", 40, "transcend"));
        double hammer = avgHit(Weapons.weaponFrom("hammer", 40, "transcend"));
        double scepter = avgHit(Weapons.weaponFrom("scepter", 40, "transcend"));
        if (!Double.isNaN(StatRoles.weaponCritMult(0))) {
            // 2026-12-05 스탯 역할 3판 (사용자 "치명타 피해 비율도 검과 도끼 단검 활 다 같게"): 치명 배율이 모두 같아 같은 스탯의 평균 평타 비 = 기본 공격력 비 (창 1.12 · 칼 1.25 —
            // 예전 창의 높은 치명 배율 몫이 빠짐)
            Weapon lanceW = Weapons.weaponFrom("lance", 40, "transcend");
            near(lance / sword, lanceW.damage() / gram.damage(), 1e-9, "lance avg vs sword = base damage ratio (same crit)");
        } else check(Math.abs(lance / sword - 1) <= 0.08, "lance avg vs sword " + lance / sword);
        check(Math.abs(scythe / dagger - 1) <= 0.08, "scythe avg vs dagger " + scythe / dagger);
        // 2026-12-25 팔라딘 (브루저 — 사용자 "전사랑 비슷한 포지션"): 망치는 도끼처럼 힘 무기 (힘 2 : 체력 1 · 피해 1.25) — 평균 평타가 도끼와 같음
        check(hammer > shield && Math.abs(hammer / axe - 1) < 1e-9, "hammer = axe (above shield) " + shield + " < " + hammer + " = " + axe);
        check(scepter >= 0.7 * wand && scepter < wand, "scepter vs wand " + scepter / wand);

        // 제작: 새 무기마다 고귀 10 · 20, 영웅 30, 초월 40 한 줄씩
        int more = 0;
        Map<String, Integer> perGrade = new HashMap<>();
        Obj bossMats = Rules.get().obj("BOSS_MATERIALS");
        Obj drops = Rules.get().obj("MONSTER_DROPS");
        for (Obj r : Crafting.RECIPES) {
            perGrade.merge(r.str("grade"), 1, Integer::sum);
            if (!MORE.contains(r.str("type"))) continue;
            more++;
            Weapon w = Weapons.weaponFrom(r.str("type"), r.num("level"), r.str("grade"));
            check(w != null && !w.legacy(), "recipe weapon " + r.str("type") + " " + r.str("grade"));
            for (Crafting.Material m : Crafting.craftMaterials(r)) {
                check(m.kind().equals("boss") ? bossMats.objOrNull(m.key()) != null : drops.objOrNull(m.key()) != null, "material exists " + m.key());
                check(m.count() > 0, "material count " + m.key());
            }
            if (r.str("grade").equals("noble")) {
                check(!r.has("mat") && r.num("ore") == 0 && Crafting.craftMaterials(r).stream().allMatch(m -> m.kind().equals("drop")), "noble: drops only");
            } else {
                check(Crafting.craftMaterials(r).get(0).kind().equals("boss") && r.num("ore") > 0, "hero / transcend: boss material first + ore");
            }
        }
        check(more == 20, "20 new recipes (2027-01-02 마법책 넷), got " + more);
        check(perGrade.get("noble") == 10 && perGrade.get("hero") == 9 && perGrade.get("transcend") == 10, "recipes per grade: " + perGrade);
        // 2026-12-26 제작 재료 × craftMats (SilverScale — 8 → 16)
        // 2026-12-31 재료 설명에도 고를 수 있는 직업의 무기만 (망치 · 활 … — 창 · 낫 · 방패 는 없음)
        List<String> fang = Crafting.craftUseLines("boss", "worm_fang");
        check(fang.contains("§r§f심해 망치 §7영웅 " + SilverScale.mats(4)), "worm fang lore " + fang);
        check(fang.contains("§r§f세계수 활 §7영웅 " + SilverScale.mats(4)), "worm fang transcend lore " + fang);
        List<String> tusk = Crafting.craftUseLines("drop", "boar");
        check(tusk.contains("§r§f황금 망치 §7고귀 " + SilverScale.mats(6)), "boar noble lore " + tusk);
        check(fang.stream().noneMatch(l -> l.contains(" 창 ") || l.contains(" 낫 ") || l.contains(" 방패 ")) && tusk.stream().noneMatch(l -> l.contains(" 창 ") || l.contains(" 낫 ")
                || l.contains(" 방패 ")), "no hidden job's weapon in the material tips " + fang + " " + tusk);

        // 스탯 창 글자
        // 2026-12-05 스탯 역할: 힘 = 물리 · 마력 = 마법 (민첩은 치명타 — 요구하는 무기 단검 · 활 · 창 · 낫)
        check(Stats.info("str").str("weapons").equals("공격력 계수") && Stats.info("int").str("weapons").equals("마력 계수")
                && Stats.info("vit").str("weapons").equals("체력 계수"), "str · int · vit coefficient text");
        check(Stats.info("dex").str("effect").contains("치명타"), "dex text");

        // 정령왕 강림
        Runes.Rune king = Runes.parseRune(Runes.runeId("spirit", "transcend"));
        check(king != null && king.def().str("fn").equals("spiritKing"), "spirit transcend fn");
        if (king != null) near(Runes.runeTotalMult(king.def()), 32, 1e-9, "spirit king total = other transcend runes");
        for (String g : List.of("common", "rare", "noble", "hero")) {
            Runes.Rune r = Runes.parseRune(Runes.runeId("spirit", g));
            check(r != null && r.def().str("fn").equals("summonSpirits"), "spirit " + g + " unchanged");
        }

        // 도끼 초월: 궁니르 (창 모양) → 반고의 도끼 (0.12.2) → 세계수의 도끼 (0.12.4 — 사용자가 고른 새 컨셉). 종류 글자 · 평타는 도끼 (잎빛) — 무기 스킬은 2026-11-16 지움
        Weapon axeT = Weapons.parseWeapon("rpg:axe_l40_transcend");
        check(axeT != null && axeT.title().equals("세계수의 도끼"), "axe transcend name " + (axeT == null ? null : axeT.title()));
        if (axeT != null) {
            check(axeT.typeLabel().equals("도끼") && "ygg_axe".equals(axeT.look()), "axe transcend label · look " + axeT.typeLabel() + " " + axeT.look());
            Obj yggSlash = Weapons.slashStyle("ygg_axe");
            check(yggSlash != null && "heavy".equals(yggSlash.strOrNull("shape")) && yggSlash.has("aura") && yggSlash.num("size") == Weapons.slashStyle("axe").num("size"),
                    "axe transcend slash = axe heavy (base) · jade glow · sprout aura");
            check(Weapons.weaponInfo(axeT).get(0).contains("도끼 · 레벨 40"), "axe transcend info " + Weapons.weaponInfo(axeT).get(0));
            check(axeT.skills() == null, "axe transcend: no weapon skills (2026-11-16)");
        }
        // 방패 초월: 아이기스의 방패 → 스발린 (0.12.4 — 이름). 무기 스킬은 2026-11-16 지움
        Weapon shieldT = Weapons.parseWeapon("rpg:shield_l40_transcend");
        check(shieldT != null && shieldT.title().equals("스발린"), "shield transcend name " + (shieldT == null ? null : shieldT.title()));
        if (shieldT != null) {
            check(shieldT.typeLabel().equals("방패"), "shield transcend label " + shieldT.typeLabel());
            check(shieldT.skills() == null, "shield transcend: no weapon skills (2026-11-16)");
        }
        for (String g : List.of("common", "rare", "noble", "hero")) {
            Weapon sh = Weapons.weaponFrom("shield", g.equals("hero") ? 30 : 10, g);
            check(sh != null && !sh.title().equals("스발린"), "shield " + g + " name unchanged " + (sh == null ? null : sh.title()));
        }
        check(Weapons.weaponFrom("shield", 30, "hero").title().equals("비요른의 방패"), "shield hero name (0.50.0 북유럽)");
        check(Weapons.weaponFrom("axe", 40, "hero").title().equals("대지의 심판"), "axe hero name unchanged");

        // 창 초월: 브류나크 → 궁니르 (0.12.3 — 예전 도끼 초월의 궁니르를 옮김). 종류 글자 '창', 평타는 애드온 궁니르의 찌르기 (SLASH.spear) 를 바탕으로 디자인 색 (0.12.8 — SLASH.gungnir 청록빛).
        // 무기 스킬 (신창 귀환 · 신창 강림) 은 2026-11-16 지움
        Weapon lanceT = Weapons.parseWeapon("rpg:lance_l40_transcend");
        check(lanceT != null && lanceT.title().equals("궁니르"), "lance transcend name " + (lanceT == null ? null : lanceT.title()));
        if (lanceT != null) {
            check(lanceT.typeLabel().equals("창") && "gungnir".equals(lanceT.look()), "lance transcend label · look " + lanceT.typeLabel() + " " + lanceT.look());
            Obj gn = Weapons.slashStyle("gungnir");
            check(gn != null && gn.truthy("thrust") && gn.num("length") == Weapons.slashStyle("spear").num("length"), "gungnir look = add-on spear thrust (base) · cyan");
            check(Weapons.weaponInfo(lanceT).get(0).contains("창 · 레벨 40"), "lance transcend info " + Weapons.weaponInfo(lanceT).get(0));
            check(lanceT.skills() == null, "lance transcend: no weapon skills (2026-11-16)");
        }
        check(Weapons.weaponFrom("lance", 40, "hero").title().equals("브륀힐드의 창"), "lance hero name (0.50.0 북유럽)");
        check(Crafting.craftUseLines("boss", "ygg_branch").stream().anyMatch(l -> l.contains("세계수 도끼")), "boss material lore uses the new name");

        // 0.12.8: 영웅 · 초월 무기 21종 — 무기마다 디자인 색의 평타 모양 (LOOK → SLASH, base 를 따라 바탕 모양의 값을 받음)
        for (String type : List.of("sword", "dagger", "axe", "shield", "bow", "wand", "greatsword", "lance", "scythe", "hammer", "scepter")) {
            for (String g : List.of("hero", "transcend")) {
                Weapon w = Weapons.weaponFrom(type, 40, g);
                if (w == null) continue; // 마검 영웅은 없음
                Obj st = Weapons.slashStyle(w.look());
                check(w.look() != null && st != null && st.has("glow") && !st.has("base"), type + " " + g + " look " + w.look());
                if (st == null) continue;
                boolean ranged = type.equals("bow") || type.equals("wand");
                Obj plain = Weapons.slashStyle(type.equals("lance") && g.equals("transcend") ? "spear" : type);
                if (ranged) check(st.has("core"), type + " " + g + " look has core (arrow · trail)");
                else check(plain != null && st.truthy("thrust") == plain.truthy("thrust") && st.truthy("bash") == plain.truthy("bash")
                        && java.util.Objects.equals(st.strOrNull("shape"), plain.strOrNull("shape")) && st.numOr("size", 0) == plain.numOr("size", 0),
                        type + " " + g + " look keeps the type's shape · size");
                if (st.has("crit")) check(st.list("crit").size() == 2, type + " " + g + " crit [glow, core]");
            }
        }
        check(Weapons.weaponFrom("sword", 40, "rare").look() == null, "below hero: type look");
        check(Weapons.slashStyle("nope") == null && Weapons.slashStyle(null) == null, "unknown look");

        // 0.36.0 초월 무기 레벨 올리기 (WEAPON_LEVEL_UP): 40 → 45 → 50 → 55 → 60렙 — 기본 피해 12 → 16 · 요구 스탯 (레벨 + 4) × 2.5 · 치명타는 40렙 값,
        // 값은 골드 + 재료 (40 → 45 공허 몬스터 전리품 … 55 → 60 헬 재료), 영웅은 그대로 (30 → 35 → 40 · 실버 + 별철 광석), 룬 · 직업 스킬 레벨 기본값은 40렙에서 멈춤
        check(Weapons.transcendLevelUp(), "transcend level-up rules");
        double[] lvs = {40, 45, 50, 55, 60};
        double[] base = {12, 13, 14, 15, 16};
        for (String type : List.of("sword", "dagger", "axe", "shield", "bow", "wand", "greatsword", "lance", "scythe", "hammer", "scepter")) {
            Weapon w40 = Weapons.weaponFrom(type, 40, "transcend");
            for (int i = 0; i < lvs.length; i++) {
                Weapon w = Weapons.weaponFrom(type, lvs[i], "transcend");
                check(w != null && !w.legacy() && w.level() == lvs[i], type + " transcend " + lvs[i]);
                if (w == null || w40 == null) continue;
                // 2026-12-24 × 레벨 계수 (LevelScale — 그 무기 레벨)
                double want = w40.damage() * base[i] / 12 * LevelScale.of(lvs[i]) / LevelScale.of(40);
                check(Math.abs(w.damage() - want) <= 0.1 + want * 1e-3, type + " " + lvs[i] + " damage " + w.damage() + " (40렙 " + w40.damage() + " · 바람 " + want + ")");
                check(w.critChance() == w40.critChance() && w.critMult() == w40.critMult() && w.passive() == w40.passive() && w.block() == w40.block(),
                        type + " " + lvs[i] + " crit · shield = 40렙");
                double sum = 0;
                double sum40 = 0;
                for (Weapons.Req r : w.reqs()) sum += r.value();
                for (Weapons.Req r : w40.reqs()) sum40 += r.value();
                check(lvs[i] == 40 ? sum == sum40 : sum > sum40, type + " " + lvs[i] + " reqs grow " + w.reqs());
                check(w.skills() == null && w.title().equals(w40.title()), type + " " + lvs[i] + " no skills · name = 40렙");
                Weapons.SmithStep n = Weapons.nextLevelOf(w);
                if (lvs[i] == 60) {
                    check(n == null, type + " 60 is the last level");
                    continue;
                }
                check(n != null && n.to().level() == lvs[i] + 5 && n.emerald() == 0 && n.ore() == 0 && n.gold() > 0 && !n.items().isEmpty(),
                        type + " " + lvs[i] + " next " + (n == null ? null : n.to().id() + " gold " + n.gold() + " " + n.items()));
            }
        }
        Weapons.SmithStep s40 = Weapons.nextLevelOf(Weapons.weaponFrom("sword", 40, "transcend"));
        Weapons.SmithStep s55 = Weapons.nextLevelOf(Weapons.weaponFrom("sword", 55, "transcend"));
        check(s40 != null && s40.gold() == 15 && s40.items().equals(Map.of("rpg:loot_void_leaper", 40, "rpg:loot_void_stalker", 20)), "40 → 45 cost " + (s40 == null ? null : s40.items()));
        check(s55 != null && s55.gold() == 60 && s55.items().get("rpg:hel_claw") == 10 && s55.items().get("rpg:dead_mist") == 10, "55 → 60 cost (Hel materials)");
        int goldSum = 0;
        for (double lv = 40; lv < 60; lv += 5) goldSum += (int) Weapons.nextLevelOf(Weapons.weaponFrom("sword", lv, "transcend")).gold();
        check(goldSum == 140, "transcend level-up gold total " + goldSum);
        // 영웅은 그대로, 영웅 40 · 일반 40 은 더 못 올림
        Weapons.SmithStep h30 = Weapons.nextLevelOf(Weapons.weaponFrom("sword", 30, "hero"));
        check(h30 != null && h30.to().level() == 35 && h30.emerald() == 64 && h30.ore() == 4 && h30.gold() == 0 && h30.items().isEmpty(), "hero 30 → 35 unchanged");
        check(Weapons.nextLevelOf(Weapons.weaponFrom("sword", 40, "hero")) == null && Weapons.nextLevelOf(Weapons.weaponFrom("sword", 40, "common")) == null,
                "hero 40 · common 40 stay");
        check(Weapons.parseWeapon("rpg:sword_l45_hero") == null || Weapons.parseWeapon("rpg:sword_l45_hero").legacy(), "hero 45 is not a weapon");
        // 룬 · 직업 스킬의 레벨 기본값은 40렙 값 (12) 에서 멈춤 — 올린 무기의 기본 피해 표 (LEVEL_DAMAGE 45 ~ 60) 를 쓰지 않음
        check(Runes.runeLevelBaseRaw(40) == 12 && Runes.runeLevelBaseRaw(45) == 12 && Runes.runeLevelBaseRaw(60) == 12 && Runes.runeLevelBaseRaw(37.5) == 11.5,
                "rune level base stops at 40 " + Runes.runeLevelBaseRaw(60));
        // 2026-12-24 레벨 계수: 룬 · 직업 스킬의 레벨 기본값 = 그 값 × 내 레벨의 계수 (60렙 12 × 250)
        check(Math.abs(Runes.runeLevelBase(60) - 12 * LevelScale.of(60)) < 1e-6 && Math.abs(Runes.runeLevelBase(1) - Runes.runeLevelBaseRaw(1)) < 1e-9,
                "rune level base × level scale " + Runes.runeLevelBase(60));
        // 60렙 초월 칼 (힘 185) 의 평타 한 번 = 40렙 × 16 / 12
        Weapon s60 = Weapons.weaponFrom("sword", 60, "transcend");
        check(s60 != null && s60.reqs().size() == 1 && s60.reqs().get(0).value() == 160, "sword 60 reqs " + (s60 == null ? null : s60.reqs()));

        System.out.println("WeaponsMoreTest: " + ok + " ok, " + BAD.size() + " failed");
        for (String b : BAD) System.out.println("  FAIL " + b);
        if (!BAD.isEmpty()) System.exit(1);
    }
}
