package mmorpg.fabric.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import mmorpg.core.ArmorGear;
import mmorpg.core.Runes;
import mmorpg.core.Weapon;
import mmorpg.core.Weapons;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgItems;
import mmorpg.fabric.RpgPlayers;
import mmorpg.fabric.gear.ArmorData;
import mmorpg.fabric.gear.ArmorSystem;
import mmorpg.fabric.job.JobSkills;
import mmorpg.fabric.job.JobSystem;
import mmorpg.fabric.rune.RuneCast;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 2026-12-23 체력 재배치의 바탕 (사용자 "이대로 보스 체력하고 몬스터 체력 재배치 해보자" · 고름 "보통" — 일반 몹 3~4방 · 정예 10초 · 필드 보스 1~2분 · 월드 보스 5분
 * (파티), 그 레벨에 맞는 장비 · 혼자): 레벨마다 (10 · 20 · 30 · 40 · 50 · 60) 검사 계열 한 사람 (50렙부터 소드마스터) 을 그 레벨의 장비로 세움 — 무기 = 그 레벨 이하
 * 희귀 컨셉 칼, 갑옷 = 그 레벨 이하 가장 높은 섬의 희귀 공격 계열 네 부위, 스탯 = 레벨 포인트를 힘 45 · 민첩 55, 스탯 트리 · 직업 스킬 · 룬 치명 켬, 기억 다섯,
 * 룬 넷 (검사 · 힘 계열 — 레벨에 맞는 등급 둘씩). 과녁 하나 (쓰러지지 않음) 앞에서 ① 평타만 10초 → ② 평타 · 직업 스킬 · 룬을 쓸 수 있을 때마다 20초 (봇) 를 재고
 * 한 줄로 남김 ([balance] …) — 시험은 피해가 났는지만 봄 (수치는 CI 기록에서 읽어 체력을 정함).
 */
public final class RpgBalanceProbe {
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-balance");

    /** 평타만 · 모두 재는 틱 */
    static final int BASIC_TICKS = 200;
    static final int FULL_TICKS = 400;

    @GameTest(maxTicks = 700)
    public void balance10(GameTestHelper h) {
        run(h, 10);
    }

    @GameTest(maxTicks = 700)
    public void balance20(GameTestHelper h) {
        run(h, 20);
    }

    @GameTest(maxTicks = 700)
    public void balance30(GameTestHelper h) {
        run(h, 30);
    }

    @GameTest(maxTicks = 700)
    public void balance40(GameTestHelper h) {
        run(h, 40);
    }

    @GameTest(maxTicks = 700)
    public void balance50(GameTestHelper h) {
        run(h, 50);
    }

    @GameTest(maxTicks = 700)
    public void balance60(GameTestHelper h) {
        run(h, 60);
    }

    /** 그 레벨의 희귀 컨셉 칼 */
    static Weapon weapon(int lv) {
        String c = lv >= 50 ? "void" : lv >= 40 ? "flame" : lv >= 30 ? "frost" : lv >= 20 ? "thunder" : "scorpion";
        int at = lv >= 50 ? 50 : lv >= 40 ? 40 : lv >= 30 ? 30 : lv >= 20 ? 20 : 10;
        Weapon w = Weapons.conceptWeapon("sword", c, at);
        return w != null ? w : Weapons.weaponFrom("sword", Math.min(40, at), "rare");
    }

    /** 그 레벨의 룬 넷 (검사 · 힘 — 높은 등급 둘 · 낮은 등급 둘) */
    static List<Runes.Rune> runes(int lv) {
        String hi = lv >= 50 ? "hero" : lv >= 40 ? "noble" : lv >= 20 ? "rare" : "rare";
        String lo = lv >= 50 ? "noble" : lv >= 40 ? "rare" : lv >= 20 ? "common" : "common";
        List<Runes.Rune> out = new ArrayList<>();
        for (String id : List.of("rpg:rune_blade_" + hi, "rpg:rune_str_" + hi, "rpg:rune_blade_" + lo, "rpg:rune_str_" + lo)) {
            Runes.Rune r = Runes.parseRune(id);
            if (r != null) out.add(r);
        }
        return out;
    }

    static void run(GameTestHelper h, int lv) {
        TestDummies.install();
        RpgJobTests.floor(h);
        String job = lv >= 50 ? "swordmaster" : "swordsman";
        int pts = (int) mmorpg.core.StatRoles.levelPoints(lv);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, job, Map.of("str", (int) Math.round(pts * 0.45), "dex", pts - (int) Math.round(pts * 0.45)), lv);
        RpgPlayers.checkLevelUp(sp);
        TestSetup.treeOn(sp);
        TestSetup.skillCritOn(sp);
        mmorpg.fabric.quest.Memories.set(sp, 5);
        Weapon w = weapon(lv);
        sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RpgItems.byId(w.id())));
        // 갑옷: 그 레벨 이하 가장 높은 섬의 희귀 공격 계열 (없으면 그 섬의 희귀 아무 세트)
        ArmorGear.Island isle = ArmorGear.islandAtMost(lv);
        String c0 = isle == null ? null : ArmorGear.lineConcept(isle.key(), "attack", "rare");
        final String concept = isle != null && c0 == null && !isle.concepts().isEmpty() ? isle.concepts().get(0) : c0;
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        if (isle != null && concept != null) {
            for (int i = 0; i < 4; i++) {
                ArmorGear.Def d = ArmorGear.def(isle.key(), concept, ArmorGear.PIECES.get(i));
                if (d != null) sp.setItemSlot(slots[i], ArmorData.create(d, ArmorGear.gradeOf(d), List.of(), 0));
            }
        }
        ArmorSystem.armorTick(sp);
        mmorpg.fabric.RpgHealth.healFull(sp);
        RpgJobTests.home(h, sp);
        Husk z = RpgJobTests.dummy(h, 2.4);
        List<Runes.Rune> rs = runes(lv);
        double crit = RpgCombat.critChanceOf(sp, w, z);
        double critMult = RpgCombat.critMultOf(sp, w);
        double hit = RpgJobTests.basic(sp, w);
        double hitAvg = hit * (1 + Math.max(0, Math.min(1, crit)) * (critMult - 1));
        double[] basicDealt = {0};
        int[] t = {0};
        // ① 평타만 (10초) → ② 모두 (20초)
        h.onEachTick(() -> {
            int k = t[0]++;
            if (k > BASIC_TICKS + FULL_TICKS + 5) return;
            face(sp, z);
            if (k % 20 == 0) mmorpg.fabric.RpgHealth.healFull(sp);
            sp.resetAttackStrengthTicker();
            sp.attack(z);
            if (k == BASIC_TICKS) basicDealt[0] = TestDummies.dealt(z);
            if (k > BASIC_TICKS) {
                for (int i = 0; i < 5; i++) if (JobSkills.cooldownLeft(sp, JobSystem.job(sp).skill(i).id()) <= 0) JobSkills.press(sp, i);
                for (Runes.Rune r : rs) if (RuneCast.cooldownLeft(sp, r) <= 0) RuneCast.castRune(sp, r, false);
            }
        });
        h.runAfterDelay(BASIC_TICKS + FULL_TICKS + 20, () -> {
            double all = TestDummies.dealt(z);
            double basicDps = basicDealt[0] / (BASIC_TICKS / 20.0);
            double fullDps = (all - basicDealt[0]) / (FULL_TICKS / 20.0);
            ArmorGear.Island i = ArmorGear.islandAtMost(lv);
            LOG.info("[balance] lv={} job={} weapon={} armor={}:{} stats=str{}/dex{} hit={} crit={} critMult={} hitAvg={} basicDps={} fullDps={} runes={} maxHp={}", lv, job,
                    w.id(), i == null ? "-" : i.key(), concept, (int) Math.round(pts * 0.45), pts - (int) Math.round(pts * 0.45), r1(hit), r1(crit * 100), r1(critMult), r1(hitAvg),
                    r1(basicDps), r1(fullDps), rs.size(), r1(sp.getMaxHealth()));
            h.assertTrue(basicDps > 0 && fullDps > basicDps, "dealt damage: basic " + basicDps + " · full " + fullDps);
            RpgJobTests.cleanup(sp);
            z.discard();
            RpgGearTests.done(h, sp);
        });
    }

    /** 과녁을 봄 (몸 · 머리 · 눈높이) */
    static void face(ServerPlayer sp, Husk z) {
        Vec3 d = z.position().add(0, 1.0, 0).subtract(sp.getEyePosition());
        float yaw = (float) (Math.toDegrees(Math.atan2(-d.x, d.z)));
        float pitch = (float) (-Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
        sp.setYRot(yaw);
        sp.setYHeadRot(yaw);
        sp.setXRot(pitch);
    }

    static double r1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
