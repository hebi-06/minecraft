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
 * 2026-12-25 직업 밸런스 실측 (사용자 "수치 정상화랑 직업 밸런싱은 지금 스탯하고 직업 밸런스 보여줘봐"): {@link RpgBalanceProbe} (체력 다시 맞추기 · 직업 6 : 룬 4 를 정한 잼) 을
 * 모든 직업으로 — 레벨마다 (10 · 20 · 30 · 40 은 1차 일곱, 50 · 60 은 1차 + 2차 열넷) 한 사람씩을 같은 장비로 세움: 그 레벨의 희귀 컨셉 무기 (직업 무기 종류) · 그 레벨
 * 이하 가장 높은 섬의 희귀 공격 계열 네 부위 (마력 직업은 마력 %) · 스탯 = 직업마다 가장 센 분배 (세션 모델 BalanceBuilds — 장비 없이 찾은 것) · 스탯 트리 · 기억 다섯 ·
 * 룬 넷 (모두 같은 넷 — 룬은 레벨 비례라 직업과 상관없음).
 * <p>
 * 직업마다 자리를 48칸씩 떼어 (5 × 5 — 아군 버프 · 범위 · 겨눔 32칸이 닿지 않게) 하늘에 바닥을 깔고 동시에 60초: 직업 스킬 · 룬을 쓸 수 있을 때마다 누름 (봇 — 체력은 1초마다
 * 가득) + 평타도 실제로 (근접 = 평타 사이마다 sp.attack · 활 · 완드 = 쏠 수 있을 때마다 — 표식 · 투지 · 다음 평타 강화 · 몹 무적 시간이 함께 돎).
 * 직업 스킬 · 룬 치명은 끈 채 재고 (같은 수가 나오게) 직업 스킬은 치명 기대 배율 (RpgCombat.skillCritExpected — 물리 직업만) 을 곱함 (평타 치명은 실제로 굴림).
 * 받은 피해는 그 사람이 때린 것만 (TestDummies.dealtFrom) — 룬 (Tasks.rune) · 직업 스킬 (Tasks.paint) · 나머지 (평타 · 평타에 붙는 것). 계산한 평타 (basicCalc) 도 함께 적음.
 * 한 줄씩 남김 ([balance-job] …) — 시험은 모든 직업이 피해를 냈는지만 봄.
 */
public final class RpgJobBalanceProbe {
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-balance");
    static final String ENV = "mmorpg:balance";

    static final int FULL = 1200; // 60초 — 궁극기 (60 ~ 70초) 한 번
    static final int GAP = 48;
    static final int COLS = 5;
    static final int SKY = 40;
    static final int[] LEVELS = {10, 20, 30, 40, 50, 60};

    /** 직업 → 레벨 (10 · 20 · 30 · 40 · 50 · 60) 마다 {힘, 민첩, 마력, 체력} — 세션 모델 BalanceBuilds (2026-12-25 wip f5a07c4c 규칙) */
    static final Map<String, int[][]> B = new LinkedHashMap<>();

    static {
        B.put("swordsman", new int[][] {{30, 5, 0, 0}, {60, 5, 0, 0}, {90, 5, 0, 0}, {105, 20, 0, 0}, {100, 55, 0, 0}, {105, 80, 0, 0}});
        B.put("warrior", new int[][] {{35, 0, 0, 0}, {60, 5, 0, 0}, {90, 5, 0, 0}, {105, 20, 0, 0}, {100, 55, 0, 0}, {105, 80, 0, 0}});
        B.put("mage", new int[][] {{0, 0, 35, 0}, {0, 0, 65, 0}, {0, 0, 95, 0}, {0, 0, 125, 0}, {0, 0, 155, 0}, {0, 0, 185, 0}});
        B.put("archer", new int[][] {{35, 0, 0, 0}, {65, 0, 0, 0}, {95, 0, 0, 0}, {125, 0, 0, 0}, {155, 0, 0, 0}, {105, 80, 0, 0}});
        B.put("assassin", new int[][] {{30, 5, 0, 0}, {60, 5, 0, 0}, {90, 5, 0, 0}, {105, 20, 0, 0}, {100, 55, 0, 0}, {105, 80, 0, 0}});
        B.put("priest", new int[][] {{0, 5, 30, 0}, {0, 5, 60, 0}, {0, 5, 90, 0}, {0, 20, 105, 0}, {0, 55, 100, 0}, {0, 70, 115, 0}});
        // 2026-12-25 수호기사 → 팔라딘 (브루저 — 전사와 같은 힘 분배)
        B.put("paladin", new int[][] {{35, 0, 0, 0}, {60, 5, 0, 0}, {90, 5, 0, 0}, {105, 20, 0, 0}, {100, 55, 0, 0}, {105, 80, 0, 0}});
        B.put("swordmaster", new int[][] {{30, 5, 0, 0}, {60, 5, 0, 0}, {90, 5, 0, 0}, {105, 20, 0, 0}, {100, 55, 0, 0}, {105, 80, 0, 0}});
        B.put("bloodknight", new int[][] {{35, 0, 0, 0}, {60, 5, 0, 0}, {90, 5, 0, 0}, {105, 20, 0, 0}, {100, 55, 0, 0}, {105, 80, 0, 0}});
        B.put("giantslayer", new int[][] {{35, 0, 0, 0}, {65, 0, 0, 0}, {90, 5, 0, 0}, {120, 5, 0, 0}, {100, 55, 0, 0}, {105, 80, 0, 0}});
        B.put("frostraider", new int[][] {{35, 0, 0, 0}, {65, 0, 0, 0}, {90, 5, 0, 0}, {120, 5, 0, 0}, {100, 55, 0, 0}, {105, 80, 0, 0}});
        B.put("arcmage", new int[][] {{0, 0, 35, 0}, {0, 0, 65, 0}, {0, 0, 95, 0}, {0, 0, 125, 0}, {0, 0, 155, 0}, {0, 0, 185, 0}});
        for (String s : new String[] {"spiritist", "elementalist", "spiritbrawler"}) B.put(s, new int[][] {{0, 0, 35, 0}, {0, 0, 65, 0}, {0, 0, 95, 0}, {0, 0, 125, 0}, {0, 0, 155, 0}, {0, 0, 185, 0}}); // 2027-01-02 정령술사 줄
        B.put("necromancer", new int[][] {{0, 0, 35, 0}, {0, 0, 65, 0}, {0, 0, 95, 0}, {0, 0, 125, 0}, {0, 0, 155, 0}, {0, 0, 185, 0}});
        B.put("arsenalking", new int[][] {{35, 0, 0, 0}, {65, 0, 0, 0}, {95, 0, 0, 0}, {125, 0, 0, 0}, {155, 0, 0, 0}, {105, 80, 0, 0}});
        B.put("bladeranger", new int[][] {{35, 0, 0, 0}, {65, 0, 0, 0}, {95, 0, 0, 0}, {125, 0, 0, 0}, {155, 0, 0, 0}, {105, 80, 0, 0}});
        B.put("trickster", new int[][] {{35, 0, 0, 0}, {60, 5, 0, 0}, {90, 5, 0, 0}, {105, 20, 0, 0}, {100, 55, 0, 0}, {105, 80, 0, 0}});
        B.put("pierrot", new int[][] {{30, 5, 0, 0}, {60, 5, 0, 0}, {90, 5, 0, 0}, {120, 5, 0, 0}, {100, 55, 0, 0}, {105, 80, 0, 0}});
        B.put("saint", new int[][] {{0, 5, 30, 0}, {0, 5, 60, 0}, {0, 5, 90, 0}, {0, 20, 105, 0}, {0, 55, 100, 0}, {0, 70, 115, 0}});
        B.put("warlock", new int[][] {{0, 0, 35, 0}, {0, 0, 65, 0}, {0, 0, 95, 0}, {0, 0, 125, 0}, {0, 0, 155, 0}, {0, 0, 185, 0}});
        B.put("thunderlord", new int[][] {{35, 0, 0, 0}, {65, 0, 0, 0}, {90, 5, 0, 0}, {120, 5, 0, 0}, {100, 55, 0, 0}, {105, 80, 0, 0}});
        B.put("darkknight", new int[][] {{35, 0, 0, 0}, {65, 0, 0, 0}, {95, 0, 0, 0}, {125, 0, 0, 0}, {135, 0, 20, 0}, {105, 80, 0, 0}});
    }

    static final List<String> FIRST = List.of("swordsman", "warrior", "paladin", "mage", "spiritist", "archer", "assassin", "priest");

    /** 한 직업의 자리 */
    static final class Lane {
        String job;
        int lv;
        ServerPlayer sp;
        Husk z;
        Weapon w;
        Vec3 home;
        BlockPos floor;
        String armor;
        List<int[]> forced = new ArrayList<>();
        int[] pts;
        double critSkill = 1;
        int[] casts = new int[5];
        int runeCasts;
        int basics;
        int nextBasic = 1;
        String error;
    }

    @GameTest(environment = ENV, maxTicks = 8400)
    public void jobs(GameTestHelper h) {
        TestDummies.install();
        int[] st = {0, 0}; // 레벨 차례 · 틱
        List<Lane> cur = new ArrayList<>();
        List<String> bad = new ArrayList<>();
        h.onEachTick(() -> {
            if (st[0] >= LEVELS.length) return;
            int k = st[1]++;
            int lv = LEVELS[st[0]];
            if (k == 0) {
                cur.clear();
                List<String> jobs = new ArrayList<>(FIRST);
                if (lv >= 50) for (String id : B.keySet()) if (!FIRST.contains(id)) jobs.add(id);
                for (int i = 0; i < jobs.size(); i++) {
                    try {
                        cur.add(setup(h, i, jobs.get(i), lv, st[0]));
                    } catch (RuntimeException e) {
                        LOG.warn("[balance-job] setup {} lv {} failed", jobs.get(i), lv, e);
                        bad.add(jobs.get(i) + "@" + lv + " setup " + e);
                    }
                }
                return;
            }
            if (k <= FULL) {
                for (Lane l : cur) act(l, k);
                return;
            }
            if (k == FULL + 20) {
                for (Lane l : cur) {
                    String why = report(l);
                    if (why != null) bad.add(why);
                    cleanup(h, l);
                }
                cur.clear();
                st[0]++;
                st[1] = 0;
                if (st[0] >= LEVELS.length) {
                    if (bad.isEmpty()) h.succeed();
                    else h.fail("no damage: " + bad);
                }
            }
        });
    }

    static String concept(int lv) {
        return lv >= 50 ? "void" : lv >= 40 ? "flame" : lv >= 30 ? "frost" : lv >= 20 ? "thunder" : "scorpion";
    }

    static int weaponLevel(int lv) {
        return lv >= 50 ? 50 : lv >= 40 ? 40 : lv >= 30 ? 30 : lv >= 20 ? 20 : 10;
    }

    /** 그 레벨의 희귀 컨셉 무기 (직업 무기 종류) — 없으면 예전 희귀 무기 */
    static Weapon weapon(String type, int lv) {
        Weapon w = Weapons.conceptWeapon(type, concept(lv), weaponLevel(lv));
        return w != null ? w : Weapons.weaponFrom(type, Math.min(40, weaponLevel(lv)), "rare");
    }

    /** 모든 직업이 같은 룬 넷 ({@link RpgBalanceProbe#runes}) */
    static List<Runes.Rune> runes(int lv) {
        return RpgBalanceProbe.runes(lv);
    }

    static Lane setup(GameTestHelper h, int i, String job, int lv, int li) {
        Lane l = new Lane();
        l.job = job;
        l.lv = lv;
        l.pts = B.get(job)[li];
        int ox = (i % COLS) * GAP, oz = (i / COLS) * GAP;
        // 시험 구조물에서 먼 자리 — 청크를 붙들어 둠 (과녁 · 바닥이 내려가지 않게)
        BlockPos c = h.absolutePos(new BlockPos(ox + 1, SKY + 2, oz + 3));
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            int cx = (c.getX() >> 4) + dx, cz = (c.getZ() >> 4) + dz;
            h.getLevel().setChunkForced(cx, cz, true);
            l.forced.add(new int[] {cx, cz});
        }
        // 하늘 바닥 (24 × 24 — 돌진 · 도약이 떨어지지 않게)
        for (int x = -8; x < 16; x++) for (int z = -8; z < 16; z++) h.setBlock(new BlockPos(ox + x, SKY + 1, oz + z), Blocks.STONE);
        l.floor = new BlockPos(ox, SKY + 1, oz);
        Map<String, Integer> stats = new LinkedHashMap<>();
        String[] keys = {"str", "dex", "int", "vit"};
        for (int s = 0; s < 4; s++) stats.put(keys[s], l.pts[s]);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, job, stats, lv);
        l.sp = sp;
        RpgPlayers.checkLevelUp(sp);
        TestSetup.treeOn(sp);
        mmorpg.fabric.quest.Memories.set(sp, 5);
        Jobs.Job j = Jobs.job(job);
        Jobs.Job base = j.advanced() ? Jobs.job(j.base()) : j;
        String type = !j.weapons().isEmpty() ? j.weapons().get(0) : base.weapons().get(0);
        l.w = weapon(type, lv);
        sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RpgItems.byId(l.w.id())));
        ArmorGear.Island isle = ArmorGear.islandAtMost(lv);
        String c0 = isle == null ? null : ArmorGear.lineConcept(isle.key(), "attack", "rare");
        String concept = isle != null && c0 == null && !isle.concepts().isEmpty() ? isle.concepts().get(0) : c0;
        l.armor = (isle == null ? "-" : isle.key()) + ":" + concept;
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        if (isle != null && concept != null) {
            for (int p = 0; p < 4; p++) {
                ArmorGear.Def d = ArmorGear.def(isle.key(), concept, ArmorGear.PIECES.get(p));
                if (d != null) sp.setItemSlot(slots[p], ArmorData.create(d, ArmorGear.gradeOf(d), List.of(), 0));
            }
        }
        ArmorSystem.armorTick(sp);
        mmorpg.fabric.RpgHealth.healFull(sp);
        l.home = h.absoluteVec(new Vec3(ox + 1.5, SKY + 2, oz + 1.5));
        sp.snapTo(l.home.x, l.home.y, l.home.z, 0F, 0F);
        sp.setYHeadRot(0F);
        l.z = TestDummies.make(h.spawnWithNoFreeWill(EntityTypes.HUSK, (float) (ox + 1.5), (float) (SKY + 2), (float) (oz + 1.5 + 2.4)));
        // 직업 스킬 치명 기대 (물리 직업 — 잴 때는 꺼 둠)
        if (!StatRoles.isMagicJob(j)) {
            TestSetup.SKILL_CRIT_ON.add(sp.getUUID());
            try {
                l.critSkill = RpgCombat.skillCritExpected(sp);
            } finally {
                TestSetup.SKILL_CRIT_ON.remove(sp.getUUID());
            }
        }
        return l;
    }

    static void act(Lane l, int k) {
        if (l.error != null) return;
        ServerPlayer sp = l.sp;
        try {
            // 돌진 · 도약으로 멀어지면 (바닥 밖 · 과녁에서 6칸 넘게) 제자리로 — 1초마다
            if (k % 20 == 10 && (sp.position().distanceTo(l.home) > 6 || sp.getY() < l.home.y - 3)) {
                sp.snapTo(l.home.x, l.home.y, l.home.z, 0F, 0F);
                sp.setDeltaMovement(Vec3.ZERO);
            }
            RpgBalanceProbe.face(sp, l.z);
            if (k % 20 == 0) mmorpg.fabric.RpgHealth.healFull(sp);
            for (int i = 0; i < 5; i++) {
                var s = JobSystem.job(sp) == null ? null : JobSystem.job(sp).skill(i);
                if (s == null) continue;
                if (JobSkills.cooldownLeft(sp, s.id()) <= 0 && JobSkills.press(sp, i)) l.casts[i]++;
            }
            for (Runes.Rune r : runes(l.lv)) {
                if (RuneCast.cooldownLeft(sp, r) <= 0 && RuneCast.castRune(sp, r, false)) l.runeCasts++;
            }
            // 평타도 실제로 (표식 · 투지 · 다음 평타 강화 · 무적 시간이 함께 돎): 근접 = 평타 사이마다 (지금 공속 — 태세 · 버프 포함), 활 · 완드 = 쏠 수 있을 때마다
            if (Weapons.isRangedType(l.w.type())) {
                RpgCombat.fireRanged(sp, sp.getMainHandItem(), l.w, l.z); // 재사용 대기는 fireRanged 가 지킴
            } else if (k >= l.nextBasic) {
                sp.attack(l.z);
                l.basics++;
                l.nextBasic = k + mmorpg.core.Motions.attackInterval(RpgCombat.attackSpeed.applyAsDouble(sp));
            }
        } catch (RuntimeException e) {
            l.error = String.valueOf(e);
            LOG.warn("[balance-job] {} lv {} tick {}", l.job, l.lv, k, e);
        }
    }

    /** 한 줄 남김 — 피해가 없으면 까닭 */
    static String report(Lane l) {
        ServerPlayer sp = l.sp;
        Weapon w = l.w;
        Jobs.Job j = Jobs.job(l.job);
        boolean magicBasic = StatRoles.isMagicBasic(w, j);
        double hit = RpgJobTests.basic(sp, w);
        double crit = magicBasic ? 0 : Math.max(0, Math.min(1, RpgCombat.critChanceOf(sp, w, l.z)));
        double critMult = magicBasic ? 1 : RpgCombat.critMultOf(sp, w);
        double hitAvg = hit * (1 + crit * (critMult - 1));
        double speed = RpgCombat.attackSpeed.applyAsDouble(sp);
        int interval;
        if (Weapons.isRangedType(w.type())) {
            var cfg = mmorpg.core.Rules.get().obj(w.type().equals("bow") ? "BOW" : "WAND");
            interval = (int) Math.max(w.type().equals("wand") ? cfg.num("castTicks") + 1 : 2,
                    Math.round(cfg.num("cooldownTicks") * mmorpg.core.AttackSpeed.rangedSlow() / Math.max(0.25, speed)));
        } else interval = mmorpg.core.Motions.attackInterval(speed);
        double basicDps = hitAvg * 20.0 / interval;
        double secs = FULL / 20.0;
        double all = TestDummies.dealtFrom(l.z, sp) / secs;
        double rune = TestDummies.dealtByRuneFrom(l.z, sp) / secs;
        double jobRaw = TestDummies.dealtByJobFrom(l.z, sp) / secs;
        double other = Math.max(0, all - rune - jobRaw); // 평타 (실제) · 평타에 붙는 특성 · 장비 능력
        double job = jobRaw * l.critSkill;
        double total = other + job + rune;
        LOG.info("[balance-job] lv={} job={} weapon={} armor={} stats={}/{}/{}/{} hit={} crit={} critMult={} hitAvg={} speed={} interval={} basicCalc={} basicDps={} basics={} jobDps={} jobRaw={} critSkill={} runeDps={} total={} casts={} runeCasts={} maxHp={} growth={} error={}",
                l.lv, l.job, w.id(), l.armor, l.pts[0], l.pts[1], l.pts[2], l.pts[3], r1(hit), r1(crit * 100), r1(critMult), r1(hitAvg), r1(speed), interval, r1(basicDps),
                r1(other), l.basics, r1(job), r1(jobRaw), r3(l.critSkill), r1(rune), r1(total), java.util.Arrays.toString(l.casts), l.runeCasts, r1(sp.getMaxHealth()),
                r3(StatRoles.growth(j, l.lv)), l.error == null ? "-" : l.error);
        // 2026-12-27 워록은 홀 평타가 없음 (사용자 "워록 평타는 없애고 스킬 1 … 평타 대용으로" — job.PriestLine BASIC_NONE): 평타 피해 0 이 맞음
        boolean noBasic = RpgCombat.basicKindOf(sp, w) == RpgCombat.BASIC_NONE;
        return total > 0 && (other > 0 || noBasic) ? null : l.job + "@" + l.lv + " basic " + r1(other) + " job " + r1(jobRaw) + " casts " + java.util.Arrays.toString(l.casts);
    }

    static void cleanup(GameTestHelper h, Lane l) {
        try {
            RpgJobTests.cleanup(l.sp);
        } catch (RuntimeException e) {
            LOG.warn("[balance-job] cleanup {}", l.job, e);
        }
        l.z.discard();
        h.getLevel().getServer().getPlayerList().remove(l.sp);
        for (int x = -8; x < 16; x++) for (int z = -8; z < 16; z++) h.setBlock(l.floor.offset(x, 0, z), Blocks.AIR);
        for (int[] f : l.forced) h.getLevel().setChunkForced(f[0], f[1], false);
    }

    static double r1(double v) {
        return Math.round(v * 10) / 10.0;
    }

    static double r3(double v) {
        return Math.round(v * 1000) / 1000.0;
    }
}
