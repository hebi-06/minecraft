package mmorpg.fabric.test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mmorpg.core.ArmorGear;
import mmorpg.core.Jobs;
import mmorpg.core.Runes;
import mmorpg.core.StatRoles;
import mmorpg.core.Weapon;
import mmorpg.core.WeaponConcepts;
import mmorpg.core.Weapons;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgItems;
import mmorpg.fabric.RpgPlayers;
import mmorpg.fabric.gear.ArmorData;
import mmorpg.fabric.gear.ArmorSystem;
import mmorpg.fabric.gear.WeaponData;
import mmorpg.fabric.job.JobSkills;
import mmorpg.fabric.job.JobSystem;
import mmorpg.fabric.rune.RuneCast;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 2026-12-25 끝 장비 직업 밸런스 (사용자 "근접 애들은 치명타 빌드를 타면 쎄져서 마력을 저렇게 만든건데 … 치명세팅으로 맞춰 초월 방어구 초월 무기 기준으로"): 60렙에서
 * 모든 직업을 초월 장비로 — 무기 = 미스틸테인 60렙 (직업 무기 종류 · +0 · 부옵 넷 — 2026-12-30 레바테인이 내려가 새 초월로), 갑옷 = 초월 네 부위 (부옵 넷씩), 부옵 값은 모두 범위의 가운데 (50%).
 * <ul>
 * <li>물리 직업 (탱커 · 다크 나이트 포함) — 치명 세팅 둘 다 잼: <b>파괴</b> (공허 섬 「검은 별」 치명타 피해 + 부위마다 치명 확률 · 공격력 % · 깡 공격력 · 재사용) ·
 * <b>치명</b> (균열 곶 「균열 감시안」 치명 확률 + 부위마다 치명 피해 · 공격력 % · 깡 공격력 · 재사용). 무기 부옵: 치명 확률 · 치명 피해 · 직업 스킬 · 재사용</li>
 * <li>마력 직업 (매지션 · 사제 줄 · 워록) — <b>마력</b> (공허 섬 「공허 속삭임」 마력 % + 부위마다 공격력 % (= 마력 %) · 깡 공격력 · 재사용 · 룬 피해). 무기 부옵: 직업 스킬 ·
 * 재사용 · 룬 피해 · 평타 피해</li>
 * </ul>
 * 스탯은 {@link RpgJobBalanceProbe#B} 의 60렙 분배 (민첩 80 = 치명 24%), 스탯 트리 · 기억 다섯, 룬 넷 = 힘 · 민첩 계열 영웅 · 고귀 (치명이 터지는 계열 — 모두 같음).
 * 직업 스킬 · 룬 · 평타 치명은 실제로 굴림 (갑옷 능력 「처형」 · 「매의 눈」 · 「마력 해방」 이 함께 돎) — 그래서 300초. 자리 · 받은 피해 나누기는 RpgJobBalanceProbe 와 같음.
 * 한 줄씩 남김 ([balance-end] …).
 */
public final class RpgEndgameBalanceProbe {
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-balance");
    static final String ENV = "mmorpg:balance_end";

    static final int LV = 60;
    static final int FULL = 6000; // 300초 — 치명을 실제로 굴리므로 길게 (180초 두 번이 물리 직업마다 ±5 ~ 10% 흔들림 · 궁극기 다섯 번)
    static final int GAP = 48;
    static final int COLS = 5;
    static final int SKY = 40;
    static final double ROLL = 0.5;

    // 2026-12-25 수호기사 · 이그드라실 워든 → 팔라딘 · 썬더로드 (브루저 — 전사와 같게 맞춤)
    static final List<String> PHYS = List.of("swordsman", "warrior", "paladin", "archer", "assassin", "swordmaster", "bloodknight", "giantslayer", "frostraider",
            "arsenalking", "bladeranger", "trickster", "pierrot", "thunderlord", "darkknight");
    /** 2026-12-25 「매의 눈」 상향 (치명 피해 +15% × 부위) 을 재는 치명 세팅 — 1차 물리 다섯 */
    static final List<String> CRIT_JOBS = List.of("swordsman", "warrior", "paladin", "archer", "assassin");
    static final List<String> MAGIC = List.of("mage", "priest", "spiritist", "arcmage", "necromancer", "elementalist", "spiritbrawler", "saint", "warlock");
    /**
     * 2026-12-27 고점 · 저점 (사용자 "트릭스터는 고점을 보고 피에로는 저점이 높은 형태로"): 같은 직업을 과녁이 늘 등을 보이는 자리 (back — 늘 등 뒤에서 침) · 늘
     * 나를 보는 자리 (front — 늘 앞에서 침) 로 한 번씩 더 (보통 줄은 과녁이 처음 방향 그대로 — 순간 이동 스킬 뒤에는 앞뒤가 섞임)
     */
    static final List<String> POSED = List.of("trickster", "pierrot");
    /**
     * 2026-12-31 레바테인 (영웅 60렙 — 부옵 셋 · 특수 능력 없음) 을 든 같은 직업 (사용자 "레바테인 … 하향" · "영웅으로 바꿔": 새 초월 재료가 정해지기 전에는 이게 가장 센 무기 →
     * 초월 (미스틸테인) 줄과 견줌). 부옵 = 그 세팅의 앞 셋
     */
    static final List<String> LAE_JOBS = List.of("swordsman", "warrior", "paladin", "archer", "assassin", "mage", "priest", "warlock");

    /** 세팅: 갑옷 섬 · 컨셉 · 부위 부옵 · 무기 부옵 */
    record Build(String key, String island, String concept, List<String> armorSubs, List<String> weaponSubs) {}

    static final Build CRIT_DMG = new Build("파괴", "rift", "critDmg", List.of("crit", "atk", "atkFlat", "cdr"), List.of("crit", "critDmg", "skill", "cdr"));
    static final Build CRIT = new Build("치명", "cape", "crit", List.of("critDmg", "atk", "atkFlat", "cdr"), List.of("crit", "critDmg", "skill", "cdr"));
    static final Build MAGIC_B = new Build("마력", "rift", "int", List.of("atk", "atkFlat", "cdr", "rune"), List.of("skill", "cdr", "rune", "basic"));

    static final class Lane {
        String job;
        Build build;
        /** 2026-12-27 과녁 방향 ("" = 처음 그대로 · back = 늘 등을 보임 · front = 늘 나를 봄 · 2026-12-31 lae = 영웅 레바테인을 든 줄) */
        String pose = "";
        ServerPlayer sp;
        Husk z;
        Weapon w;
        Vec3 home;
        BlockPos floor;
        List<int[]> forced = new ArrayList<>();
        int[] pts;
        int[] casts = new int[5];
        int runeCasts;
        int basics;
        int nextBasic = 1;
        String error;
    }

    @GameTest(environment = ENV, maxTicks = 6300)
    public void endgame(GameTestHelper h) {
        run(h);
    }

    static void run(GameTestHelper h) {
        TestDummies.install();
        List<Lane> lanes = new ArrayList<>();
        List<String> bad = new ArrayList<>();
        int[] t = {0};
        h.onEachTick(() -> {
            int k = t[0]++;
            if (k == 0) {
                mmorpg.fabric.job.JobLeech.track(true); // 2026-12-26 직업 흡혈 (출처마다 상한 전 · 뒤 — [balance-steal])
                List<Object[]> todo = new ArrayList<>();
                // 치명 세팅 (CRIT) 은 파괴 세팅보다 늘 약했음 (CI 51775026501 · 51776465727 — 모든 물리 직업 0.6 ~ 0.7배) → 2026-12-25 「매의 눈」 상향 뒤 1차 다섯만 다시 잼
                for (String j : PHYS) todo.add(new Object[] {j, CRIT_DMG});
                for (String j : CRIT_JOBS) todo.add(new Object[] {j, CRIT});
                for (String j : MAGIC) todo.add(new Object[] {j, MAGIC_B});
                for (String j : POSED) for (String pose : List.of("back", "front")) todo.add(new Object[] {j, CRIT_DMG, pose});
                for (String j : LAE_JOBS) todo.add(new Object[] {j, MAGIC.contains(j) ? MAGIC_B : CRIT_DMG, "lae"});
                for (int i = 0; i < todo.size(); i++) {
                    String job = (String) todo.get(i)[0];
                    Build b = (Build) todo.get(i)[1];
                    try {
                        String pose = todo.get(i).length > 2 ? (String) todo.get(i)[2] : "";
                        Lane l = setup(h, i, job, b, pose.equals("lae") ? "laevateinn" : "mistilteinn");
                        l.pose = pose;
                        lanes.add(l);
                    } catch (RuntimeException e) {
                        LOG.warn("[balance-end] setup {} {} failed", job, b.key(), e);
                        bad.add(job + "/" + b.key() + " setup " + e);
                    }
                }
                return;
            }
            if (k <= FULL) {
                for (Lane l : lanes) act(l, k);
                return;
            }
            if (k == FULL + 20) {
                for (Lane l : lanes) {
                    String why = report(l);
                    if (why != null) bad.add(why);
                    cleanup(h, l);
                }
                lanes.clear();
                mmorpg.fabric.job.JobLeech.track(false);
                if (bad.isEmpty()) h.succeed();
                else h.fail("endgame balance: " + bad);
            }
        });
    }

    static double mid(double[] r) {
        return ArmorGear.round1(r[0] + (r[1] - r[0]) * ROLL);
    }

    static Lane setup(GameTestHelper h, int i, String job, Build b, String concept) {
        Lane l = new Lane();
        l.job = job;
        l.build = b;
        l.pts = RpgJobBalanceProbe.B.get(job)[5];
        int ox = (i % COLS) * GAP, oz = (i / COLS) * GAP;
        BlockPos c = h.absolutePos(new BlockPos(ox + 1, SKY + 2, oz + 3));
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            int cx = (c.getX() >> 4) + dx, cz = (c.getZ() >> 4) + dz;
            h.getLevel().setChunkForced(cx, cz, true);
            l.forced.add(new int[] {cx, cz});
        }
        for (int x = -8; x < 16; x++) for (int z = -8; z < 16; z++) h.setBlock(new BlockPos(ox + x, SKY + 1, oz + z), Blocks.STONE);
        l.floor = new BlockPos(ox, SKY + 1, oz);
        Map<String, Integer> stats = new LinkedHashMap<>();
        String[] keys = {"str", "dex", "int", "vit"};
        for (int s = 0; s < 4; s++) stats.put(keys[s], l.pts[s]);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, job, stats, LV);
        l.sp = sp;
        RpgPlayers.checkLevelUp(sp);
        TestSetup.treeOn(sp);
        TestSetup.skillCritOn(sp);
        mmorpg.fabric.quest.Memories.set(sp, 5);
        Jobs.Job j = Jobs.job(job);
        Jobs.Job base = j.advanced() ? Jobs.job(j.base()) : j;
        String type = !j.weapons().isEmpty() ? j.weapons().get(0) : base.weapons().get(0);
        l.w = Weapons.conceptWeapon(type, concept, LV);
        ItemStack ws = new ItemStack(RpgItems.byId(l.w.id()));
        List<ArmorGear.Sub> wsubs = new ArrayList<>();
        for (String kind : b.weaponSubs().subList(0, Math.min(b.weaponSubs().size(), WeaponConcepts.subCount(l.w.grade().id())))) {
            wsubs.add(new ArmorGear.Sub(kind, mid(WeaponConcepts.subRange(kind, LV))));
        }
        WeaponData.set(ws, wsubs);
        sp.setItemInHand(InteractionHand.MAIN_HAND, ws);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int p = 0; p < 4; p++) {
            ArmorGear.Def d = ArmorGear.def(b.island(), b.concept(), ArmorGear.PIECES.get(p));
            List<ArmorGear.Sub> subs = new ArrayList<>();
            for (String kind : b.armorSubs()) subs.add(new ArmorGear.Sub(kind, mid(ArmorGear.subRange(kind, d.level()))));
            sp.setItemSlot(slots[p], ArmorData.create(d, ArmorGear.gradeOf(d), subs, 0));
        }
        ArmorSystem.armorTick(sp);
        mmorpg.fabric.RpgHealth.healFull(sp);
        l.home = h.absoluteVec(new Vec3(ox + 1.5, SKY + 2, oz + 1.5));
        sp.snapTo(l.home.x, l.home.y, l.home.z, 0F, 0F);
        sp.setYHeadRot(0F);
        l.z = TestDummies.make(h.spawnWithNoFreeWill(EntityTypes.HUSK, (float) (ox + 1.5), (float) (SKY + 2), (float) (oz + 1.5 + 2.4)));
        return l;
    }

    static List<Runes.Rune> runes() {
        List<Runes.Rune> out = new ArrayList<>();
        for (String id : List.of("rpg:rune_str_hero", "rpg:rune_dex_hero", "rpg:rune_str_noble", "rpg:rune_dex_noble")) {
            Runes.Rune r = Runes.parseRune(id);
            if (r != null) out.add(r);
        }
        return out;
    }

    static final List<Runes.Rune> RUNES = runes();

    static void act(Lane l, int k) {
        if (l.error != null) return;
        ServerPlayer sp = l.sp;
        try {
            if (k % 20 == 10 && (sp.position().distanceTo(l.home) > 6 || sp.getY() < l.home.y - 3)) {
                sp.snapTo(l.home.x, l.home.y, l.home.z, 0F, 0F);
                sp.setDeltaMovement(Vec3.ZERO);
            }
            RpgBalanceProbe.face(sp, l.z);
            if (!l.pose.isEmpty() && !l.pose.equals("lae")) turn(l);
            if (k % 20 == 0) mmorpg.fabric.RpgHealth.healFull(sp);
            for (int i = 0; i < 5; i++) {
                var s = JobSystem.job(sp) == null ? null : JobSystem.job(sp).skill(i);
                if (s == null) continue;
                if (JobSkills.cooldownLeft(sp, s.id()) <= 0 && JobSkills.press(sp, i)) l.casts[i]++;
            }
            for (Runes.Rune r : RUNES) {
                if (RuneCast.cooldownLeft(sp, r) <= 0 && RuneCast.castRune(sp, r, false)) l.runeCasts++;
            }
            if (Weapons.isRangedType(l.w.type())) {
                RpgCombat.fireRanged(sp, sp.getMainHandItem(), l.w, l.z);
            } else if (k >= l.nextBasic) {
                sp.attack(l.z);
                l.basics++;
                l.nextBasic = k + mmorpg.core.Motions.attackInterval(RpgCombat.attackSpeed.applyAsDouble(sp));
            }
        } catch (RuntimeException e) {
            l.error = String.valueOf(e);
            LOG.warn("[balance-end] {} {} tick {}", l.job, l.build.key(), k, e);
        }
    }

    /** 과녁을 돌림 (back = 나에게서 먼 쪽을 봄 — 나는 늘 등 뒤 · front = 나를 봄) */
    static void turn(Lane l) {
        double dx = l.z.getX() - l.sp.getX(), dz = l.z.getZ() - l.sp.getZ();
        if (Math.hypot(dx, dz) < 1e-3) return;
        if (l.pose.equals("front")) {
            dx = -dx;
            dz = -dz;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)); // 바라보는 쪽 (−sin 각, cos 각) = (dx, dz)
        l.z.setYRot(yaw);
        l.z.setYBodyRot(yaw);
        l.z.setYHeadRot(yaw);
    }

    /** 줄 이름 (job · 방향을 바꾼 줄은 job_back · job_front) */
    static double r3(double v) {
        return Math.round(v * 1000) / 1000.0;
    }

    static double r4(double v) {
        return Math.round(v * 10000) / 10000.0;
    }

    static String label(Lane l) {
        return l.pose.isEmpty() ? l.job : l.job + "_" + l.pose;
    }

    static String report(Lane l) {
        ServerPlayer sp = l.sp;
        Jobs.Job j = Jobs.job(l.job);
        double secs = FULL / 20.0;
        double all = TestDummies.dealtFrom(l.z, sp) / secs;
        double rune = TestDummies.dealtByRuneFrom(l.z, sp) / secs;
        double job = TestDummies.dealtByJobFrom(l.z, sp) / secs;
        double other = Math.max(0, all - rune - job);
        boolean magicBasic = StatRoles.isMagicBasic(l.w, j);
        double crit = magicBasic ? 0 : RpgCombat.critChanceOf(sp, l.w, l.z);
        double critMult = magicBasic ? 1 : RpgCombat.critMultOf(sp, l.w);
        Map<String, Double> gear = ArmorSystem.totals(sp);
        LOG.info("[balance-end] lv={} job={} build={} weapon={} stats={}/{}/{}/{} crit={} critMult={} skillCrit={} atk={} matk={} basicDps={} jobDps={} runeDps={} total={} basics={} casts={} runeCasts={} maxHp={} growth={} error={}",
                LV, label(l), l.build.key(), l.w.id(), l.pts[0], l.pts[1], l.pts[2], l.pts[3], r1(crit * 100), r2(critMult), r2(RpgCombat.skillCritExpected(sp)),
                r1(gear.getOrDefault("atk", 0.0)), r1(gear.getOrDefault("matk", 0.0)), r1(other), r1(job), r1(rune), r1(all), l.basics, java.util.Arrays.toString(l.casts),
                l.runeCasts, r1(sp.getMaxHealth()), RpgJobBalanceProbe.r3(StatRoles.growth(j, LV)), l.error == null ? "-" : l.error);
        // 2026-12-28 스킬 바탕 맞춤 값 재기 (core SkillBase — 공격력 · 마력 바탕): 예전 위력 ÷ 바탕 (장착한 무기의 공격력 · 마력, 스탯 트리 % 전)
        double base = mmorpg.fabric.CombatPowers.skillBase(sp);
        double runeOld = mmorpg.fabric.rune.RuneCast.legacyPower(sp, "freyr");
        double jobOld = mmorpg.fabric.job.JobSystem.legacyPower(sp, j);
        LOG.info("[skill-base] lv={} job={} build={} base={} runeOld={} jobOld={} runeK={} jobK={} runeNow={} jobNow={}", LV, label(l), l.build.key(), r3(base), r3(runeOld),
                r3(jobOld), r4(runeOld / base), r4(jobOld / base), r3(mmorpg.fabric.rune.RuneCast.power(sp, "freyr")), r3(mmorpg.fabric.job.JobSystem.power(sp, j)));
        steal(l, secs);
        return all > 0 ? null : label(l) + "/" + l.build.key() + " no damage";
    }

    /**
     * 2026-12-26 직업 흡혈 (사용자 "모피흡 비중을 맞추자" · "낮춰" — JobLeech): 출처마다 준 피해 × 비율 (상한 전) · 1초 상한 뒤 (체력이 가득이어도 들어갔을 양 — 이 잼은 1초마다
     * 체력을 채움) · 켜진 1초 칸 수. 최대 체력 대비 % — 켜진 동안 (1초 칸마다) · 300초 평균. 예전 비율 (상한 없음) 은 상한 전 × 예전 ÷ 지금 비율
     */
    static void steal(Lane l, double secs) {
        Map<String, double[]> st = mmorpg.fabric.job.JobLeech.stats(l.sp.getUUID());
        double max = Math.max(1e-6, l.sp.getMaxHealth());
        for (Map.Entry<String, double[]> e : st.entrySet()) {
            double[] v = e.getValue();
            double on = Math.max(1, v[3]);
            LOG.info("[balance-steal] job={} build={} src={} raw={} capped={} got={} onSecs={} rawPerOnSec%={} cappedPerOnSec%={} avgRaw%={} avgCapped%={} maxHp={}", l.job,
                    l.build.key(), e.getKey(), r1(v[0]), r1(v[1]), r1(v[2]), (int) v[3], r2(v[0] / on / max * 100), r2(v[1] / on / max * 100), r2(v[0] / secs / max * 100),
                    r2(v[1] / secs / max * 100), r1(max));
        }
    }

    static void cleanup(GameTestHelper h, Lane l) {
        try {
            RpgJobTests.cleanup(l.sp);
        } catch (RuntimeException e) {
            LOG.warn("[balance-end] cleanup {}", l.job, e);
        }
        TestSetup.SKILL_CRIT_ON.remove(l.sp.getUUID());
        l.z.discard();
        h.getLevel().getServer().getPlayerList().remove(l.sp);
        for (int x = -8; x < 16; x++) for (int z = -8; z < 16; z++) h.setBlock(l.floor.offset(x, 0, z), Blocks.AIR);
        for (int[] f : l.forced) h.getLevel().setChunkForced(f[0], f[1], false);
    }

    static double r1(double v) {
        return Math.round(v * 10) / 10.0;
    }

    static double r2(double v) {
        return Math.round(v * 100) / 100.0;
    }
}
