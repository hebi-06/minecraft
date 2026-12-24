package mmorpg.fabric;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.function.Predicate;
import mmorpg.core.Hp;
import mmorpg.core.Jobs;
import mmorpg.core.Js;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.core.StatRoles;
import mmorpg.core.Stats;
import mmorpg.core.Weapon;
import mmorpg.core.Weapons;
import net.minecraft.world.item.ItemStack;

/**
 * 스탯 창 글자 (statui.js statLine · vitBonusText · weaponLines). 서버 (채팅 스탯 창) 와 클라이언트 (스탯 창 화면) 가 같이 씀.
 * 글자는 베드락 서식 (§) — 화면에 쓸 때 BedrockText.toJava. dark = 밝은 바탕용 색 (애드온 상자 창), false = 어두운 바탕 (자바 창).
 *
 * @param base 찍은 스탯 {str, dex, int, vit, point, lvmax} (요구 스탯 확인)
 * @param eff  실제 스탯 (찍은 스탯 + 장비 보너스 · 룬 버프 — 피해 · 최대 체력 계산)
 * @param tree 스탯 트리 보너스 합 (7단계 — atk · crit · critDmg · hp …, 0.37.0 부터 아티팩트 합까지 — 상한 적용, 없으면 빈 지도)
 * @param job  0.27.0 직업 id (없으면 "") — 마검사 「마력 검술」: 칼의 요구 힘 = 힘 + 마력 · 칼 피해의 힘 = 힘 + 마력 × 0.5 (core.Jobs)
 * @param weaponInt 2026-12-23 eff 의 마력에 든 장착 무기 (완드 · 홀) 의 마력 (core MagicWeapons — 다른 무기의 줄을 셀 때 빼고 그 무기의 마력을 더함)
 */
public record StatSheet(Map<String, Double> base, Map<String, Double> eff, double reqLevel, Map<String, Double> tree, String job, double weaponInt) {
    private static final Obj CONFIG = Rules.get().obj("CONFIG");
    private static final Obj TYPES = Rules.get().obj("TYPES");
    private static final Obj SHIELD = Rules.get().obj("SHIELD");

    /** 찍은 스탯 · 최고 레벨 · 지금 경험치 레벨로 (장비 보너스 · 룬 버프 없음 → 실제 = 찍은 스탯) */
    public static StatSheet of(int str, int dex, int intel, int vit, int point, int lvmax, int level) {
        return of(str, dex, intel, vit, point, lvmax, level, Map.of(), 0);
    }

    /** 찍은 스탯 + 장비 보너스 {str, dex, int, vit} · 룬 버프 비율로 */
    public static StatSheet of(int str, int dex, int intel, int vit, int point, int lvmax, int level, Map<String, Double> bonus, double buff) {
        Map<String, Double> b = new LinkedHashMap<>();
        b.put("str", (double) str);
        b.put("dex", (double) dex);
        b.put("int", (double) intel);
        b.put("vit", (double) vit);
        b.put("point", (double) point);
        b.put("lvmax", (double) lvmax);
        return new StatSheet(b, Stats.effectiveStats(b, bonus, buff), Stats.reqLevelOf(lvmax, level), Map.of(), "", 0);
    }

    /** 스탯 트리 보너스 합을 넣은 것 (7단계 — 피해 · 치명타 · 최대 체력 줄에 반영) */
    public StatSheet withTree(Map<String, Double> t) {
        return new StatSheet(base, eff, reqLevel, t == null ? Map.of() : Map.copyOf(t), job, weaponInt);
    }

    /** 0.27.0 직업을 넣은 것 (마검사 「마력 검술」 — 요구 스탯 · 피해 줄에 반영) */
    public StatSheet withJob(String id) {
        return new StatSheet(base, eff, reqLevel, tree, id == null ? "" : id, weaponInt);
    }

    /** 2026-12-23 eff 에 든 장착 무기 마력을 적은 것 (서버 — RpgStats.weaponIntOf) */
    public StatSheet withWeaponInt(double n) {
        return new StatSheet(base, eff, reqLevel, tree, job, Math.max(0, n));
    }

    /** 2026-12-23 무기 w (강화 enh) 를 들었을 때의 마력 합 (장착 무기 마력을 빼고 w 의 마력을 더함 — 완드 · 홀 마법 평타) */
    public double intWith(Weapon w, int enh) {
        return Math.max(0, Stats.get(eff, "int") - weaponInt) + mmorpg.core.MagicWeapons.weaponInt(w, enh);
    }

    /** 2026-12-23 평타 피해 (스탯 트리 % 전 · 강화 enh): 완드 · 홀 = 마력 합 × 마력 1 의 피해, 나머지 = 무기 공격력 × (1 + 스탯 몫) */
    public double basicNow(Weapon w, int enh) {
        if (magicBasic(w) && mmorpg.core.MagicWeapons.is(w)) return mmorpg.core.MagicWeapons.damage(w, intWith(w, enh));
        return w.damage() * (1 + mmorpg.core.Enhance.enhanceBonus(enh)) * (1 + scaleSum(w, eff));
    }

    /** 요구 스탯을 따질 때의 찍은 스탯 (마검사 · 칼: 힘 = 힘 + 마력) */
    Map<String, Double> reqBase(Weapon w) {
        Jobs.Job j = Jobs.job(job);
        return j == null || w == null ? base : Jobs.reqStats(j, w.type(), base);
    }

    /** 무기 피해를 셀 때의 스탯 (마검사 · 칼: 힘 = 힘 + 마력 × 0.5) */
    Map<String, Double> dmgEff(Weapon w) {
        Jobs.Job j = Jobs.job(job);
        return j == null || w == null ? eff : Jobs.damageStats(j, w.type(), eff);
    }

    /** 무기 w 의 스탯 배율 몫 Σ (피해 스탯 × 1포인트당) — e 는 실제 스탯 (마검사 · 칼은 힘 = 힘 + 마력 × 0.5) */
    double scaleSum(Weapon w, Map<String, Double> e) {
        Jobs.Job j = Jobs.job(job);
        Map<String, Double> de = j == null || w == null ? e : Jobs.damageStats(j, w.type(), e);
        // 2026-11-14 민첩 = 공속 (core.AttackSpeed — 민첩 계수는 요구 민첩 + 상한을 넘은 몫). 2026-12-05 스탯 역할 2판: 직업 무기면 직업 계수 스탯
        if (w == null) return 0;
        return ROLES ? mmorpg.core.Combat.statMultiplier(de, w, j) - 1 : mmorpg.core.AttackSpeed.statSum(de, w);
    }

    /** 무기 공격력 (강화 포함 — 대장장이 창 · 무기 설명의 "공격력" 과 같은 값, 반올림 없이) */
    public static double baseAttack(Weapon w, int enh) {
        return w == null ? 0 : w.damage() * (1 + mmorpg.core.Enhance.enhanceBonus(enh));
    }

    /**
     * 2026-11-08 스탯 key 가 무기 w (강화 enh) 에 더하는 공격력 — 무기 공격력과 같은 단위 (스탯 트리 공격력 % · 치명타 없이), 이 무기에 붙지 않는 스탯이면 0.
     * 사용자 "힘이랑 민첩, 마력 공격력 + n으로 바꿔" (피해 % 대신 — 0.44.1 강화 표시와 같은 까닭)
     */
    public double statAttack(Weapon w, int enh, String key) {
        if (w == null) return 0;
        Map<String, Double> without = new LinkedHashMap<>(eff);
        without.put(key, 0.0);
        return baseAttack(w, enh) * (scaleSum(w, eff) - scaleSum(w, without));
    }

    /** 스탯 key 를 1 더 찍으면 무기 w 에 더해지는 공격력 */
    public double statAttackPer(Weapon w, int enh, String key) {
        if (w == null) return 0;
        Map<String, Double> plus = new LinkedHashMap<>(eff);
        plus.put(key, Stats.get(eff, key) + 1);
        return baseAttack(w, enh) * (scaleSum(w, plus) - scaleSum(w, eff));
    }

    /** 이 무기에 「마력 검술」 이 걸리는지 */
    boolean magicSword(Weapon w) {
        Jobs.Job j = Jobs.job(job);
        return j != null && w != null && Jobs.magicSword(j, w.type());
    }

    /** 2026-12-05 스탯 역할 규칙 (core StatRoles) 이 있는지 */
    static final boolean ROLES = StatRoles.enabled();

    /** 평타 피해의 % 배율: 물리 = 1 + 공격력 %, 마법 (스탯 역할 — 마력 계수 직업의 무기 · 직업 없이 완드 · 홀 · 마검) = (1 + 마력 %) × magicMult */
    double atkMult(Weapon w) {
        if (magicBasic(w)) return (1 + tree("matk") / 100) * StatRoles.magicMult();
        return 1 + tree("atk") / 100;
    }

    /** 2026-12-05 스탯 역할 2판: 이 사람의 이 무기 평타가 마법인지 (직업 계수) */
    boolean magicBasic(Weapon w) {
        return ROLES && StatRoles.isMagicBasic(w, Jobs.job(job));
    }

    /** 2026-12-05 스탯 역할 2판: 스탯 key 의 1포인트당 피해 % (계수 — 규칙이 없으면 STAT_INFO perPoint) */
    static double perOf(String key) {
        return ROLES ? StatRoles.rate(key) : Stats.damagePerPoint(key);
    }

    /** 스탯 트리 보너스 (없으면 0) */
    public double tree(String kind) {
        Double v = tree.get(kind);
        return v == null ? 0 : v;
    }

    public static StatSheet of(RpgData d, int level) {
        return of(d.str(), d.dex(), d.intel(), d.vit(), d.point(), d.lvmax(), level);
    }

    /** 서버: 이 플레이어의 지금 스탯 (장비 보너스 · 룬 버프 포함) */
    public static StatSheet of(net.minecraft.server.level.ServerPlayer sp) {
        RpgData d = RpgData.of(sp);
        return of(d.str(), d.dex(), d.intel(), d.vit(), d.point(), d.lvmax(), sp.experienceLevel, RpgStats.bonusOf(sp), RpgStats.buffOf(sp))
                .withTree(mmorpg.fabric.stattree.StatTrees.allTotals(sp)).withJob(mmorpg.fabric.job.JobSystem.jobOf(sp)).withWeaponInt(RpgStats.weaponIntOf(sp));
    }

    /** 소수 둘째 자리까지 (끝의 0은 뺌) */
    static String num(double n) {
        return Js.str(Js.round(n * 100) / 100);
    }

    /** 2026-12-23 피해 · 공격력 숫자 (보이는 단위 core Units ×250 — 단위가 없으면 num) */
    static String dmg(double n) {
        return mmorpg.core.Units.text(n, num(n));
    }

    /** 2026-12-23 체력 숫자 (보이는 단위 core Units ×250 — 단위가 없으면 Js.str) */
    static String hp(double n) {
        return mmorpg.core.Units.text(n, Js.str(n));
    }

    /** 스탯 key 를 v 만큼 찍었을 때 무기 피해가 몇 % 오르는지 */
    static String bonusPct(String key, double v) {
        return num(v * perOf(key) * 100);
    }

    public int point() {
        return (int) Stats.get(base, "point");
    }

    public double lvmax() {
        return Stats.get(base, "lvmax");
    }

    public int stat(String key) {
        return (int) Stats.get(base, key);
    }

    /** 최대 체력 (실제 체력 스탯 + 스탯 트리) */
    public double maxHp() {
        // 2026-12-23 아티팩트 · 장신구 체력 % (스탯 트리 hpPct — RpgHealth.maxHpOf 와 같게)
        // 2026-12-24 레벨별 체력 계수 (LevelScale — RpgHealth.maxHpOf 와 같게)
        return (Hp.maxHpOf(lvmax(), Stats.get(eff, "vit")) + tree("hp")) * hpScale() * (1 + tree("hpPct") / 100);
    }

    /** 2026-12-24 최고 레벨의 체력 계수 (LevelScale) */
    double hpScale() {
        return mmorpg.core.LevelScale.of(lvmax());
    }

    /** 갑옷 · 버프 보너스 글자 (없으면 "") */
    String plusText(String key, boolean dark) {
        double b = Stats.get(eff, key) - Stats.get(base, key);
        return b > 0 ? (dark ? "§2" : "§a") + "+" + Js.str(b) : "";
    }

    /** 스탯 이름과 값 ("§c§l힘 §r§f12") */
    public String title(String key) {
        Obj info = Stats.info(key);
        return info.str("color") + "§l" + info.str("name") + " §r§f" + stat(key) + plusText(key, false);
    }

    /** 효과 한 줄 ("칼·도끼·마검 피해 +24% (1당 2%)" · 체력은 최대 체력) */
    public String effect(String key) {
        Obj info = Stats.info(key);
        // 2026-12-05 스탯 역할 (core StatRoles): 민첩 = 치명타 확률 (물리) · 공속
        if (ROLES && key.equals(StatRoles.critStat())) {
            // 2026-12-05 스탯 역할 3판: 민첩 = 치명타 확률 + 치명타 피해 (물리). 2026-12-23 9판: 치명타 피해는 없음 (0 이면 글자도 뺌)
            return "§7치명타 확률 §f+" + num(StatRoles.critOf(eff) * 100) + "%" + (StatRoles.critDmgPer() > 0 ? "§7 · 피해 §f+" + num(StatRoles.critDmgOf(eff) * 100) + "%" : "")
                    + "§7 (물리 · 확률 최대 " + num(StatRoles.critMax() * 100) + "%)";
        }
        if (key.equals("vit")) {
            String hp = "§7최대 체력 §f" + hp(maxHp()) + "§7 (1당 +" + hp(CONFIG.num("HP_PER_VIT") * hpScale()) + " · 레벨 보너스 +" + hp(Hp.levelHpOf(lvmax()) * hpScale()) + ")";
            return ROLES && key.equals(coefKey()) ? hp + " §7· 체력 계수 §f+" + bonusPct(key, Stats.get(eff, key)) + "%" : hp;
        }
        if (ROLES) return "§7" + info.str("weapons") + " §f+" + bonusPct(key, Stats.get(eff, key)) + "%§7 (1당 " + bonusPct(key, 1) + "%)" + coefMark(key);
        return "§7" + info.str("weapons") + " 피해 §f+" + bonusPct(key, Stats.get(eff, key)) + "%§7 (1당 " + bonusPct(key, 1) + "%)";
    }

    /** 2026-12-05 스탯 역할 2판: 이 사람의 직업 계수 스탯 (직업이 없으면 힘) */
    String coefKey() {
        Jobs.Job j = Jobs.job(job);
        return j == null ? StatRoles.physStat() : StatRoles.coefStat(j);
    }

    /** 직업 계수 스탯이면 " (내 직업)" */
    String coefMark(String key) {
        return ROLES && key.equals(coefKey()) ? " §e내 직업" : "";
    }

    /** statui.js statLine (한 줄 요약) */
    public String statLine(String key, boolean dark) {
        Obj info = Stats.info(key);
        String L = dark ? "§8" : "§7";
        String V = dark ? "§0" : "§f";
        String head = (dark ? info.str("dark") : info.str("color")) + info.str("name") + " " + stat(key) + plusText(key, dark);
        if (key.equals("vit")) return head + L + " · 최대 체력 " + V + hp(maxHp()) + L + " (1당 +" + hp(CONFIG.num("HP_PER_VIT") * hpScale()) + ")";
        if (ROLES && key.equals(StatRoles.critStat()))
            return head + L + " · 치명 " + V + "+" + num(StatRoles.critOf(eff) * 100) + "%"
                    + (StatRoles.critDmgPer() > 0 ? L + " · 치명 피해 " + V + "+" + num(StatRoles.critDmgOf(eff) * 100) + "%" : "") + L
                    + " · 공속 " + V + "×" + num(mmorpg.core.AttackSpeed.speed(eff));
        return head + L + " · " + info.str("weapons") + " " + V + "+" + bonusPct(key, Stats.get(eff, key)) + "%" + L + " (1당 " + bonusPct(key, 1) + "%)" + coefMark(key);
    }

    /** 스탯 칸 설명 (statui.js buildForm 의 lore) */
    public List<String> tooltip(String key) {
        Obj info = Stats.info(key);
        List<String> lore = new ArrayList<>();
        lore.add(statLine(key, false));
        if (key.equals("vit")) {
            String extra = vitBonusText();
            lore.add("§71포인트: 최대 체력 +" + hp(CONFIG.num("HP_PER_VIT") * hpScale()) + (extra.isEmpty() ? "" : " · " + extra));
            lore.add("§7레벨 보너스 +" + hp(Hp.levelHpOf(lvmax()) * hpScale()) + " (레벨당 +" + hp(CONFIG.num("HP_PER_LEVEL") * hpScale()) + ")");
            if (tree("hp") > 0) lore.add("§7스탯 트리 최대 체력 +" + hp(tree("hp")));
            if (tree("hpPct") > 0) lore.add("§7아티팩트 · 장신구 최대 체력 +" + num(tree("hpPct")) + "%"); // 2026-12-23 체력 %
        } else if (ROLES && key.equals(StatRoles.critStat())) {
            double dex = Stats.get(eff, key);
            // 2026-12-05 스탯 역할 4판: 곧은 선 (후반 지향) — 확률 1당 critPer (최대 critMax) · 치명 피해 1당 critDmgPer
            lore.add("§71포인트: 치명타 +" + num((StatRoles.critOfDex(dex + 1) - StatRoles.critOfDex(dex)) * 100) + "%p"
                    + (StatRoles.critDmgPer() > 0 ? " · 치명 피해 +" + num(StatRoles.critDmgPer() * 100) + "%" : "") + " §8(확률 최대 " + num(StatRoles.critMax() * 100) + "%)");
            if (mmorpg.core.AttackSpeed.enabled()) lore.add("§7공속 +" + num(mmorpg.core.AttackSpeed.perPoint() * 100) + "% §8(" + Js.str(mmorpg.core.AttackSpeed.cap())
                    + "까지 ×" + Js.str(mmorpg.core.AttackSpeed.maxSpeed()) + ")");
        } else {
            lore.add("§71포인트: " + info.str("effect") + " +" + bonusPct(key, 1) + "%");
            if (ROLES && key.equals(StatRoles.magicStat())) lore.add("§7마법은 치명타 없이 피해 ×" + Js.str(StatRoles.magicMult()));
        }
        lore.add(point() > 0 ? "§a눌러서 +1 §7(Shift: +5)" : "§8포인트 없음");
        return lore;
    }

    /** 체력 스탯이 피해를 올려 주는 무기 ("도끼·방패 피해 +0.5%") */
    static String vitBonusText() {
        if (ROLES) return "탱커 직업은 체력 계수 (1당 " + num(StatRoles.rate("vit") * 100) + "%)";
        Map<String, List<String>> by = new LinkedHashMap<>();
        for (String k : TYPES.keys()) {
            Obj t = TYPES.obj(k);
            Obj bonus = t.objOrNull("bonus");
            double per = (bonus == null ? 0 : bonus.numOr("vit", 0)) + ("vit".equals(t.strOr("stat", "")) ? t.numOr("perPoint", 0) : 0);
            if (per <= 0) continue;
            by.computeIfAbsent(num(per * 100), x -> new ArrayList<>()).add(t.str("name"));
        }
        StringJoiner j = new StringJoiner(", ");
        by.forEach((pct, names) -> j.add(String.join("·", names) + " 피해 +" + pct + "%"));
        return j.toString();
    }

    static double shieldCut(Weapon w, double vit) {
        return Math.min(SHIELD.num("passiveCap"), w.passive() + vit * SHIELD.num("passivePerVit"));
    }

    /** 무기를 지금 쓸 수 있는지 (레벨 · 찍은 스탯) */
    public boolean usable(Weapon w) {
        return Weapons.weaponLack(w, reqLevel, reqBase(w)).isEmpty();
    }

    /**
     * 스탯 창의 기준 무기 (weapons.js referenceWeapon): 손에 든 RPG 무기 → 가진 무기 중 쓸 수 있는 것 먼저, 같으면 공격력이 높은 것
     * → 왼손.
     */
    public static Weapon referenceWeapon(ItemStack main, ItemStack off, Iterable<ItemStack> inventory, Predicate<Weapon> usable) {
        Weapon m = RpgCombat.weaponOf(main);
        if (m != null) return m;
        Weapon best = null;
        for (ItemStack s : inventory) {
            Weapon w = RpgCombat.weaponOf(s);
            if (w == null) continue;
            if (best == null) {
                best = w;
                continue;
            }
            boolean a = usable.test(w);
            boolean b = usable.test(best);
            if (a != b ? a : w.damage() > best.damage()) best = w;
        }
        return best != null ? best : RpgCombat.weaponOf(off);
    }

    /**
     * 0.23.0 인벤토리 캐릭터 패널: 기준 무기의 지금 수치 {피해 (요구 조건이 모자라면 0), 치명타 확률, 치명타 배율, 쓸 수 있음 1 · 없음 0} —
     * weaponLines 의 "피해 · 치명타" 줄과 같은 식 (강화 enh 단계). 무기가 없으면 null
     */
    public double[] weaponNow(Weapon w, int enh) {
        if (w == null) return null;
        double atk = atkMult(w);
        double critChance = mmorpg.core.Combat.critChanceOf(w, eff, tree("crit") / 100, Jobs.job(job)); // 2026-12-05 스탯 역할: 민첩 치명 · 마법 0
        double critMult = mmorpg.core.Combat.critMultOf(w, eff, tree("critDmg") / 100); // 2026-12-05 스탯 역할 3판: + 민첩 치명타 피해
        boolean ok = Weapons.weaponLack(w, reqLevel, reqBase(w)).isEmpty();
        // 2026-12-23 완드 · 홀 = 마력 합 × 마력 1 의 피해 (basicNow)
        return new double[] {ok ? basicNow(w, enh) * atk : 0, critChance, critMult, ok ? 1 : 0};
    }

    /** 가진 무기 기준 실제 수치 (statui.js weaponLines) — 강화 없이 */
    public List<String> weaponLines(Weapon w, boolean dark) {
        return weaponLines(w, 0, dark);
    }

    /** 가진 무기 기준 실제 수치 (statui.js weaponLines): 강화 enh 단계면 기본 공격력 × (1 + 강화 보너스) */
    public List<String> weaponLines(Weapon w, int enh, boolean dark) {
        String L = dark ? "§8" : "§7";
        String V = dark ? "§0" : "§f";
        String RED = dark ? "§4" : "§c";
        List<String> lines = new ArrayList<>();
        if (w == null) {
            lines.add(L + "RPG 무기를 가지고 있으면 실제 피해가 나옵니다.");
            return lines;
        }
        double base0 = w.damage() * (1 + mmorpg.core.Enhance.enhanceBonus(enh));
        lines.add(L + "기준 무기: " + (enh > 0 ? "§6+" + enh + " " : "") + (dark ? w.darkName() : w.name()));
        List<Weapons.Lack> lack = Weapons.weaponLack(w, reqLevel, reqBase(w));
        Map<String, Double> de = dmgEff(w);
        // 스탯 트리 (7단계): 공격력 · 치명타 확률 (평타 상한 RUNE_STRIKE.critCap) · 치명타 피해
        double atk = atkMult(w);
        double critChance = mmorpg.core.Combat.critChanceOf(w, eff, tree("crit") / 100, Jobs.job(job)); // 2026-12-05 스탯 역할: 민첩 치명 · 마법 0
        double critMult = mmorpg.core.Combat.critMultOf(w, eff, tree("critDmg") / 100); // 2026-12-05 스탯 역할 3판: + 민첩 치명타 피해
        double critAvg = 1 + critChance * (critMult - 1);
        // 2026-12-23 완드 · 홀 = 마력 합 × 마력 1 의 피해 (basicNow) · 피해 숫자는 보이는 단위 (core Units ×250)
        double now = basicNow(w, enh) * atk;
        boolean magicWeapon = magicBasic(w) && mmorpg.core.MagicWeapons.is(w);
        if (magicBasic(w)) lines.add(L + "피해 " + V + dmg(now) + L + " · 마법 (치명타 없음)");
        else lines.add(L + "피해 " + V + dmg(now) + L + " · 치명타 " + V + num(critChance * 100) + "%" + L + " ×" + num(critMult));
        Weapons.Scaling main = w.scaling().get(0);
        if (ROLES) {
            // 2026-12-05 스탯 역할 2판: 평타 스탯 = 직업 무기면 직업 계수 스탯
            String st = StatRoles.basicStat(w, Jobs.job(job));
            main = new Weapons.Scaling(st, StatRoles.basicPer(w, st));
        }
        // 2026-11-14 민첩 = 공속: 민첩 계수 무기의 민첩 1 은 상한 (max(100, 요구)) 을 넘은 뒤에만 공격력 — 그 전에는 공속
        boolean dexNow = mmorpg.core.AttackSpeed.enabled() && main.stat().equals(mmorpg.core.AttackSpeed.stat())
                && mmorpg.core.AttackSpeed.overflow(Stats.get(de, main.stat()), w) <= 0;
        double perPoint = magicWeapon ? mmorpg.core.MagicWeapons.perPoint(w) * atk : base0 * main.per() * atk * critAvg;
        lines.add(L + "평균 " + V + dmg(now * critAvg) + L + " · " + Stats.info(main.stat()).str("name") + " 1당 " + V + (dexNow ? "공속 +" + num(
                mmorpg.core.AttackSpeed.perPoint() * 100) + "%" : "+" + dmg(perPoint)));
        if (mmorpg.core.AttackSpeed.enabled()) {
            double spd = mmorpg.core.AttackSpeed.speed(eff);
            lines.add(L + "공속 " + V + "×" + num(spd) + L + " · 평타 " + V + num(mmorpg.core.Motions.attackInterval(spd) / 20.0) + "초" + L + " (민첩 " + Js.str(
                    mmorpg.core.AttackSpeed.cap()) + "까지 ×" + Js.str(mmorpg.core.AttackSpeed.maxSpeed()) + ")");
        }
        for (int i = 1; i < w.scaling().size(); i++) {
            Weapons.Scaling b = w.scaling().get(i);
            String hp = b.stat().equals("vit") ? L + " · 최대 체력 " + V + "+" + hp(CONFIG.num("HP_PER_VIT") * hpScale()) : "";
            lines.add(L + Stats.info(b.stat()).str("name") + " 1당 피해 " + V + "+" + dmg(base0 * b.per() * atk * critAvg) + hp);
        }
        if (!ROLES && magicSword(w)) {
            // 0.27.0 마검사 「마력 검술」: 마력 1 이 늘 때 피해 배율 스탯이 얼마나 느는지 (core.Jobs.damageStats)
            Jobs.Job j = Jobs.job(job);
            Map<String, Double> plus = new LinkedHashMap<>(eff);
            plus.put("int", Stats.get(eff, "int") + 1);
            Map<String, Double> dp = Jobs.damageStats(j, w.type(), plus);
            double per = mmorpg.core.AttackSpeed.statSum(dp, w) - mmorpg.core.AttackSpeed.statSum(de, w);
            lines.add(L + "「마력 검술」 마력 1당 피해 " + V + "+" + dmg(base0 * per * atk * critAvg) + L + " · 요구 힘 = 힘 + 마력");
        }
        if (w.type().equals("shield")) {
            double vit = Stats.get(eff, "vit");
            double per = shieldCut(w, vit + 1) - shieldCut(w, vit);
            lines.add(L + "피해 감소 " + V + num(shieldCut(w, vit) * 100) + "%" + L + " · 체력 1당 " + V + "+" + num(per * 100) + "%p");
        }
        if (!lack.isEmpty()) {
            String zero = "지금은 " + (w.type().equals("shield") ? "피해·방어" : "피해") + " 0";
            if (lack.stream().anyMatch(Weapons.Lack::isLevel)) {
                lines.add(RED + "레벨 " + w.level() + "부터 - " + zero);
            } else {
                StringJoiner req = new StringJoiner(" · ");
                for (Weapons.Req r : w.reqs()) req.add(Stats.info(r.stat()).str("name") + " " + Js.str(r.value()));
                lines.add(RED + req + " 필요" + (magicSword(w) ? " (힘 = 힘 + 마력)" : "") + " - " + zero);
            }
        }
        return lines;
    }
}
