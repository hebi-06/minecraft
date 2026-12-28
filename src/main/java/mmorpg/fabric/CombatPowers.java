package mmorpg.fabric;

import mmorpg.core.Combat;
import mmorpg.core.CombatPower;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.core.Stats;
import mmorpg.core.Weapon;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-11-08 총 스펙 · 총 전투력 (사용자 "총 스펙 표기할때 잘 만 표시해주고 공격력으로 바꾸고 … 총전투력을 만들어줘 해당 전투력은 그냥 보여주기용임
 * 랭킹에 뜰거임"): 플레이어에게서 core.CombatPower 의 값을 모음. 보여주기 · 순위용 — 피해 · 판정에는 쓰지 않음.
 * <ul>
 * <li>스탯: 찍은 스탯 + 갑옷 보너스. 잠깐 걸리는 룬 버프 (신체 강화 — RpgStats.buffOf) 는 뺌 (순위가 버프로 흔들리지 않게)</li>
 * <li>스탯 트리 · 아티팩트 (상한 적용 — StatSheet.tree): 공격력 % · 치명타 확률 · 치명타 피해 · 최대 체력 · 받는 피해 · 룬 피해 · 재사용 대기 · 이동 속도</li>
 * <li>지금 낀 것만 (사용자 "무기를 지금 낀걸로 해야지 갑옷도 악세도" — 뒤에 갑옷 · 장신구에 부옵션 · 갑옷 여러 벌이 들어올 예정): 무기 = 오른손에 든 RPG 무기
 *     (강화는 그 아이템의 단계 · 요구 조건이 모자라면 게임처럼 공격력 0), 갑옷 = 입은 것 (보너스 스탯 · 방어 점수), 장신구 = 낀 아티팩트 (스탯 트리 합에 들어감).
 *     방패를 들면 방패 상시 감소 (RpgCombat.shieldReduction 과 같은 식 — 오른손 방패)</li>
 * <li>방어 = 입은 갑옷의 방어 점수 (바닐라 ARMOR — RPG 갑옷이 줌)</li>
 * </ul>
 */
public final class CombatPowers {
    private CombatPowers() {}

    private static final Obj SHIELD = Rules.get().obj("SHIELD");

    /**
     * 총 스펙.
     *
     * @param cp           전투력
     * @param spec         전투력을 셀 값 (공격력 · 치명타 · 최대 체력 · 감소 · 방어 …)
     * @param weapon       든 RPG 무기 (없으면 null)
     * @param enh          든 무기의 강화 단계
     * @param usable       든 무기를 지금 쓸 수 있는지 (레벨 · 요구 스탯 — 모자라면 공격력 0)
     * @param weaponAttack 무기 공격력 (강화 포함)
     * @param statAttack   스탯이 더한 공격력
     * @param atkPct       스탯 트리 · 아티팩트 공격력 %
     * @param stats        스탯 시트 (룬 버프 없이 — 최대 체력 · 스탯 트리 값)
     * @param flatAttack   2026-12-23 깡 공격력 (갑옷 · 무기 부옵션 — 무기 공격력에 더해 강화 · 스탯이 곱해지는 몫. 평타의 RpgCombat.powerOf 와 같은 셈)
     */
    public record Sheet(long cp, CombatPower.Spec spec, Weapon weapon, int enh, boolean usable, double weaponAttack, double statAttack, double atkPct,
                        StatSheet stats, double flatAttack) {}

    /**
     * 이 플레이어의 총 스펙 (장착한 무기 · 입은 갑옷 · 낀 아티팩트). 2026-12-23 장비 칸 (모드 없는 클라이언트): 손에 든 것이 아니라 장착한 무기 (핫바 9번 — Equipment) 로
     * 셈 — 예전에는 든 것으로 셈해 다른 칸을 들면 전투력이 1만씩 튀었음 (사용자 "그냥 무기 들면 갑자기 공격력이 1만씩 튀는데")
     */
    public static Sheet of(ServerPlayer sp) {
        RpgData d = RpgData.of(sp);
        // 2026-12-23 무기 마력 (완드 · 홀) 은 빼고 — 무기 몫은 sheet 가 따로 (종류와 상관없이 같게), 보이는 마법 공격력은 sheet 가 다시 더함
        StatSheet s = StatSheet.of(d.str(), d.dex(), d.intel(), d.vit(), d.point(), d.lvmax(), sp.experienceLevel, RpgStats.bonusNoWeapon(sp), 0)
                .withTree(mmorpg.fabric.stattree.StatTrees.allTotals(sp)).withJob(mmorpg.fabric.job.JobSystem.jobOf(sp));
        ItemStack main = mmorpg.fabric.gear.Equipment.weaponStack(sp);
        Weapon w = RpgCombat.weaponOf(main);
        // 2026-12-04 갑옷 개편: 방어 = RPG 방어력의 감소를 예전 방어 점수로 (4% = 1 — 전투력의 방어 몫 크기 그대로)
        double armor = mmorpg.core.ArmorGear.enabled() ? mmorpg.core.ArmorGear.reduction(mmorpg.fabric.gear.ArmorSystem.defense(sp)) / 0.04 : sp.getAttributeValue(Attributes.ARMOR);
        return sheet(s, w, w == null ? 0 : mmorpg.fabric.gear.WeaponEnhance.of(main), armor, Math.max(0, RpgCombat.flatAtk.applyAsDouble(sp)));
    }

    /** 무기 w (강화 enh — null 이면 맨손) 를 든 총 스펙 (요구 조건이 모자라면 공격력 0 — 게임의 "지금은 피해 0" 과 같음) */
    static Sheet sheet(StatSheet s, Weapon w, int enh, double armor, double flat) {
        boolean usable = w != null && s.usable(w);
        // 2026-12-05 스탯 역할 (core StatRoles): 마법 평타 (마력 계수 직업 · 직업 없이 완드 · 홀 · 마검) = 마력 % · × magicMult (치명타 없음), 물리 = 공격력 % · 민첩 치명
        mmorpg.core.Jobs.Job job = mmorpg.core.Jobs.job(s.job());
        boolean magic = mmorpg.core.StatRoles.isMagicBasic(w, job);
        double atkPct = magic ? s.tree("matk") : s.tree("atk");
        double weaponAttack = StatSheet.baseAttack(w, enh);
        // 2026-12-23 깡 공격력: 평타 (RpgCombat.powerOf) 와 같이 무기 공격력 × (1 + 깡 ÷ 기본 공격력) — 마법 평타에도 (2026-12-23 부옵션 "공격력 · 마력")
        double flatAttack = w == null || !(flat > 0) ? 0 : weaponAttack * flat / Math.max(1, w.damage());
        double statAttack = w == null ? 0 : (weaponAttack + flatAttack) * s.scaleSum(w, s.eff());
        double critChance = usable ? Combat.critChanceOf(w, s.eff(), s.tree("crit") / 100, job) : 0;
        double critMult = usable ? mmorpg.core.Combat.critMultOf(w, s.eff(), s.tree("critDmg") / 100) : 1; // 2026-12-05 스탯 역할 3판: + 민첩 치명타 피해
        double shield = usable && w.type().equals("shield")
                ? Math.min(SHIELD.num("passiveCap"), w.passive() + Stats.get(s.eff(), "vit") * SHIELD.num("passivePerVit")) : 0;
        // 2026-12-05 스탯 역할 5판: × 직업 줄의 성장 곡선 (레벨에 따른 나가는 피해 배율)
        double attack = usable ? (weaponAttack + flatAttack + statAttack) * (1 + atkPct / 100) * (magic ? mmorpg.core.StatRoles.magicMult() : 1)
                * mmorpg.core.StatRoles.growth(job, s.lvmax()) : 0;
        // 2026-12-23 완드 · 홀 (core MagicWeapons): 마법 평타 = 마력 합 (s 는 무기 마력을 뺀 것 — 여기서 더함) × 마력 1 의 피해
        if (usable && magic && mmorpg.core.MagicWeapons.is(w)) {
            double intTotal = Stats.get(s.eff(), "int") + mmorpg.core.MagicWeapons.weaponInt(w, enh);
            attack = mmorpg.core.MagicWeapons.damage(w, intTotal) * (1 + Math.max(0, flat) / Math.max(1, w.damage())) * (1 + atkPct / 100) * mmorpg.core.StatRoles.magicMult()
                    * mmorpg.core.StatRoles.growth(job, s.lvmax());
        }
        double reduction = CombatPower.combineReduction(s.tree("def") / 100, shield);
        CombatPower.Spec spec = new CombatPower.Spec(attack, critChance, critMult, s.tree("rune"), s.tree("cdr"), s.maxHp(), reduction, armor, s.tree("speed"));
        // 2026-11-14 민첩 = 공속: 전투력의 공격에 공속을 반만 (평타가 공격의 일부 — ATTACK_SPEED.cpWeight). 보이는 공격력 (spec) 은 그대로
        double spd = 1 + (mmorpg.core.AttackSpeed.speed(s.eff()) - 1) * mmorpg.core.AttackSpeed.cpWeight();
        // 2026-12-23 전투력의 공격 (사용자 "무기를 끼면 갑자기 전투력이 확 높아짐" · "모든 무기들은 같은 부옵션과 강화가 같다는 기준하에 비슷하게 전투력이 올라가게"):
        // 맨손 몫 (레벨 기본 피해 + 깡 공격력 — 룬 · 직업 스킬은 무기 없이도 싸움) + 무기 몫 (종류 계수를 뺀 무기 공격력 — 같은 등급 · 레벨 · 강화면 어느 종류든 같음).
        // 둘 다 내 스탯에 가장 잘 맞는 종류의 배율 (스탯 · 공격력 % · 치명 기대) — 그래서 무기를 끼면 무기만큼만 오름. 방패 상시 감소는 넣지 않음 (종류마다 같게)
        Best best = best(s, job, flat);
        double growth = mmorpg.core.StatRoles.growth(job, s.lvmax());
        double armed = usable ? normalAttack(w, enh) * best.mult() * growth : 0;
        CombatPower.Spec base = new CombatPower.Spec(0, 0, 1, s.tree("rune"), s.tree("cdr"), s.maxHp(), s.tree("def") / 100, armor, s.tree("speed"));
        CombatPower.Spec forCp = CombatPower.armed(best.bare() * growth * spd, armed * spd, base);
        return new Sheet(CombatPower.of(forCp), spec, w, enh, usable, weaponAttack, statAttack, atkPct, s, flatAttack);
    }

    /**
     * 2026-12-28 스킬 피해의 바탕 (core SkillBase — 사용자 "공격력•마력 기준으로 하자"): 장착한 무기 (핫바 9번 — 총 스펙과 같음) 의 공격력 · 마력 (마법 직업 · 마법
     * 평타) 에서 스탯 트리 공격력 · 마력 % 를 뺀 것 (그 % 는 룬 · 직업 스킬이 맞을 때 예전처럼 곱함 — 두 번 곱하지 않게). 총 스펙의 공격력과 같은 식 (sheet) —
     * 무기 · 강화 · 깡 공격력 · 스탯 · 성장 곡선. 무기가 없거나 요구 조건이 모자라면 NaN (예전 위력 — 맨손)
     */
    public static double skillBase(ServerPlayer sp) {
        RpgData d = RpgData.of(sp);
        ItemStack main = mmorpg.fabric.gear.Equipment.weaponStack(sp);
        Weapon w = RpgCombat.weaponOf(main);
        if (w == null) return Double.NaN;
        StatSheet s = StatSheet.of(d.str(), d.dex(), d.intel(), d.vit(), d.point(), d.lvmax(), sp.experienceLevel, RpgStats.bonusNoWeapon(sp), 0)
                .withTree(mmorpg.fabric.stattree.StatTrees.allTotals(sp)).withJob(mmorpg.fabric.job.JobSystem.jobOf(sp));
        if (!s.usable(w)) return Double.NaN;
        int enh = mmorpg.fabric.gear.WeaponEnhance.of(main);
        double flat = Math.max(0, RpgCombat.flatAtk.applyAsDouble(sp));
        mmorpg.core.Jobs.Job job = mmorpg.core.Jobs.job(s.job());
        boolean magic = mmorpg.core.StatRoles.isMagicBasic(w, job);
        double growth = mmorpg.core.StatRoles.growth(job, s.lvmax());
        if (magic && mmorpg.core.MagicWeapons.is(w)) {
            double intTotal = Stats.get(s.eff(), "int") + mmorpg.core.MagicWeapons.weaponInt(w, enh);
            return mmorpg.core.MagicWeapons.damage(w, intTotal) * (1 + flat / Math.max(1, w.damage())) * mmorpg.core.StatRoles.magicMult() * growth;
        }
        double weaponAttack = StatSheet.baseAttack(w, enh);
        double flatAttack = flat > 0 ? weaponAttack * flat / Math.max(1, w.damage()) : 0;
        double statAttack = (weaponAttack + flatAttack) * s.scaleSum(w, s.eff());
        return (weaponAttack + flatAttack + statAttack) * (magic ? mmorpg.core.StatRoles.magicMult() : 1) * growth;
    }

    /** 맨손 몫 (치명 기대까지 — 성장 곡선 전) 과 그때의 배율 (스탯 · 공격력 % · 치명 기대) */
    record Best(double bare, double mult) {}

    /** 내 스탯에 가장 잘 맞는 종류의 맨손 몫 (레벨 기본 피해 + 깡 공격력 flat — 2026-12-23 마법 평타에도) */
    static Best best(StatSheet s, mmorpg.core.Jobs.Job job, double flat) {
        double base = CombatPower.bareBase(s.lvmax());
        Best out = new Best(base, 1);
        for (Weapon r : refs()) {
            boolean m = mmorpg.core.StatRoles.isMagicBasic(r, job);
            double mult = (1 + s.scaleSum(r, s.eff())) * (1 + (m ? s.tree("matk") : s.tree("atk")) / 100) * (m ? mmorpg.core.StatRoles.magicMult() : 1)
                    * CombatPower.critFactor(Combat.critChanceOf(r, s.eff(), s.tree("crit") / 100, job), Combat.critMultOf(r, s.eff(), s.tree("critDmg") / 100));
            double bare = (base + Math.max(0, flat)) * mult;
            if (bare > out.bare()) out = new Best(bare, mult);
        }
        return out;
    }

    private static final double SWORD_DAMAGE = Rules.get().obj("TYPES").obj("sword").num("damage");

    /** 종류 계수를 뺀 무기 공격력 (강화 포함 — 칼의 계수로 맞춤: 방패 · 활 · 홀도 같은 등급 · 레벨 · 강화면 칼과 같음) */
    static double normalAttack(Weapon w, int enh) {
        double own = mmorpg.core.StatRoles.typeDamage(w.type(), w.typeDef() == null ? SWORD_DAMAGE : w.typeDef().numOr("damage", SWORD_DAMAGE));
        double sword = mmorpg.core.StatRoles.typeDamage("sword", SWORD_DAMAGE);
        return StatSheet.baseAttack(w, enh) * (own > 0 ? sword / own : 1);
    }

    private static volatile java.util.List<Weapon> refs;

    /** 종류마다 하나 (스탯 배율 · 치명 · 마법 여부만 씀 — 피해는 쓰지 않음) */
    static java.util.List<Weapon> refs() {
        java.util.List<Weapon> r = refs;
        if (r != null) return r;
        java.util.List<Weapon> out = new java.util.ArrayList<>();
        java.util.Set<String> types = new java.util.LinkedHashSet<>(mmorpg.core.Weapons.allTypes());
        types.addAll(mmorpg.core.Weapons.moreTypes());
        for (String t : types) {
            Weapon w = null;
            for (String g : mmorpg.core.Runes.GRADE_ORDER) {
                for (int lv : new int[] {40, 30, 20, 10, 0, 50, 60}) {
                    w = mmorpg.core.Weapons.current(t, lv, g);
                    if (w != null) break;
                }
                if (w != null) break;
            }
            if (w != null) out.add(w);
        }
        return refs = java.util.List.copyOf(out);
    }
}
