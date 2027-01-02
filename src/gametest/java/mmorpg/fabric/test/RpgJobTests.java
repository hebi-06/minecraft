package mmorpg.fabric.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import mmorpg.core.Economy;
import mmorpg.core.Jobs;
import mmorpg.core.Weapon;
import mmorpg.core.Weapons;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgData;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.RpgItems;
import mmorpg.fabric.RpgPlayers;
import mmorpg.fabric.RpgStats;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.job.JobSkills;
import mmorpg.fabric.job.JobSystem;
import mmorpg.fabric.job.JobTrainer;
import mmorpg.fabric.job.JobTraits;
import mmorpg.fabric.job.JobTraits3;
import mmorpg.fabric.job.JobTraits4;
import mmorpg.fabric.job.JobTraitsMore;
import mmorpg.fabric.job.JobUpgrades;
import mmorpg.fabric.skill.Guards;
import mmorpg.fabric.stattree.StatTrees;
import mmorpg.fabric.ui.FormNet;
import mmorpg.fabric.ui.Forms;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 0.27.0 직업 게임 시험 (서버):
 * <ul>
 * <li>틀 (환경 mmorpg:job): 규칙 · 효과가 들어간 스킬, 직업 바꾸기 (자원 · 재사용 대기 지움), 칸 잠김 (해금 레벨 · 직업 무기 · 요구 스탯), 마검사 「마력 검술」 (칼의 요구 힘
 * = 힘 + 마력 · 배율의 힘 = 힘 + 마력 × 0.5 — 티르빙은 그대로), 검세 (칼 평타 +1 · 4초 못 맞히면 하나씩), 전직 창 (Forms.HEADLESS — 10렙 전 대사 · 첫 전직 무료 ·
 * 바꾸기 300 은화 · 모자람 · 준비 중 · 같은 직업)</li>
 * <li>검사 (환경 mmorpg:job_sw) · 마검사 (mmorpg:job_sb): 스킬 다섯을 차례로 (칸의 키와 같은 길 — JobSkills.press) — 과녁 하나가 받은 피해 = 위력 P × 지속 보정 ×
 * 배율 합 × 스탯 트리 공격력 × 가호, 직업 색 그라데이션 숫자, 태세 (명경지수 두 번 베기 · 받는 피해 −15% / 마검 각성 잔상 · 사거리 +1), 섬보 뒤 평타 치명타,
 * 마력 각인 (스킬이 찍음 · 평타가 하나 터뜨림 · 비전 거검이 모두 터뜨림)</li>
 * </ul>
 * 범위 스킬이 다른 시험의 과녁을 맞히지 않게 직업마다 환경을 따로 둠 (같은 환경의 시험만 함께 돎).
 */
public final class RpgJobTests {
    static final String ENV = "mmorpg:job";
    static final String ENV_SW = "mmorpg:job_sw";
    static final String ENV_SB = "mmorpg:job_sb";
    static final String ENV_WA = "mmorpg:job_wa";
    static final String ENV_MG = "mmorpg:job_mg";
    static final String ENV_AR = "mmorpg:job_ar";
    static final String ENV_AS = "mmorpg:job_as";
    static final String ENV_LA = "mmorpg:job_la";
    static final String ENV_RE = "mmorpg:job_re";
    static final String ENV_PA = "mmorpg:job_pa";
    static final String ENV_PR = "mmorpg:job_pr";
    static final String ENV_GU = "mmorpg:job_gu";

    // ------------------------------------------------------------ 도구

    /** level 렙 · 직업 · 스탯 · 칼 (일반 0렙) 을 든 시험 플레이어 */
    static ServerPlayer jobPlayer(GameTestHelper h, String job, Map<String, Integer> stats, int level) {
        ServerPlayer sp = RpgGearTests.player(h);
        sp.setExperienceLevels(level);
        RpgPlayers.update(sp, RpgData.of(sp).withLvmax(level));
        for (var e : stats.entrySet()) RpgPlayers.setStat(sp, e.getKey(), e.getValue());
        hold(sp, Weapons.weaponFrom("sword", 0, "common"));
        JobSystem.setJob(sp, job);
        return sp;
    }

    static void hold(ServerPlayer sp, Weapon w) {
        sp.setItemInHand(InteractionHand.MAIN_HAND, w == null ? ItemStack.EMPTY : new ItemStack(RpgItems.byId(w.id())));
    }

    /** 돌 바닥 (8 × 8 — 섬보 · 마력 도약이 설 땅) */
    static void floor(GameTestHelper h) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    /** 시험 자리 (1.5, 2, 1.5) 에 남쪽 (+z) 을 보고 섬 */
    static void home(GameTestHelper h, ServerPlayer sp) {
        Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
        sp.snapTo(at.x, at.y, at.z, 0F, 0F);
        sp.setYHeadRot(0F);
    }

    /** 앞 (남쪽) ahead 칸의 과녁 (쓰러지지 않음 — 받은 피해는 TestDummies.dealt) */
    static Husk dummy(GameTestHelper h, double ahead) {
        return TestDummies.make(h.spawnWithNoFreeWill(EntityTypes.HUSK, 1.5F, 2F, (float) (1.5 + ahead)));
    }

    /** 스킬 하나의 기대 피해: 위력 P × 피해 배율 (0.50.0 유틸 · 시간 · 직업 맞춤) × 배율 × 스탯 트리 공격력 × 가호 */
    static double expected(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double mult) {
        return JobSystem.power(sp, j) * Jobs.damageScale(k) * mult * StatTrees.atkMult(sp) * RpgCombat.dealtMult.applyAsDouble(sp);
    }

    static boolean near(double a, double b) {
        return Math.abs(a - b) <= 1e-3 + Math.abs(b) * 2e-4;
    }

    /** 평타 한 번의 피해 (치명타 없이 — 0.39.0 공격 대기 충전과 상관없이 온전한 피해) */
    static double basic(ServerPlayer sp, Weapon w) {
        return w.damage() * RpgCombat.powerOf(sp, w);
    }

    /** 과녁 둘레의 피해 숫자 중 직업 색 그라데이션 (첫 글자 색이 직업 첫째 빛 · 굵게) 이 있는지 */
    /**
     * 직업 스킬 피해 숫자가 맞은 대상 둘레에 떴는지 (굵게 — 도트 숫자면 글꼴이 굵음). 2026-11-11 사용자 지침 피해 숫자 색: 직업 색 그라데이션 대신 흰색 · 노랑 (치명타) ·
     * 속성 피해는 그 원소 색 (치명타는 진한 쪽) — DamageNumbers.ruleColor. j 는 예전 호출 모양 그대로 (쓰지 않음)
     */
    static boolean ruleNumber(GameTestHelper h, Husk z, Jobs.Job j) {
        java.util.Set<Integer> ok = new java.util.HashSet<>(List.of(DamageNumbers.WHITE, DamageNumbers.YELLOW));
        for (String el : List.of("fire", "water", "thunder", "ice", "rock")) for (int c : DamageNumbers.elementColors(el)) ok.add(c);
        for (Display.TextDisplay d : h.getLevel().getEntitiesOfClass(Display.TextDisplay.class, new AABB(z.blockPosition()).inflate(4), e -> true)) {
            Component c = d.getText();
            for (Component part : c.getSiblings()) {
                TextColor col = part.getStyle().getColor();
                if (col == null) continue;
                // 2026-11-16 도트 숫자 (DamageNumbers.PIXEL_NUM — 글꼴 rpg:dmg 가 굵음) 는 굵게를 쓰지 않음
                if (ok.contains(col.getValue()) && (part.getStyle().isBold() || DamageNumbers.PIXEL_NUM)) return true;
                break;
            }
        }
        return false;
    }

    /** 차례로 할 일 (delay 틱 뒤 task) */
    record Step(int delay, Runnable task) {}

    static void chain(GameTestHelper h, List<Step> steps, int i, Runnable end) {
        if (i >= steps.size()) {
            end.run();
            return;
        }
        Step s = steps.get(i);
        h.runAfterDelay(Math.max(1, s.delay()), () -> {
            s.task().run();
            chain(h, steps, i + 1, end);
        });
    }

    /** 지금 자리에서 앞 (보는 쪽 수평) ahead 칸에 과녁 */
    static Husk dummyAhead(GameTestHelper h, ServerPlayer sp, double ahead) {
        Vec3 f = new Vec3(sp.getLookAngle().x, 0, sp.getLookAngle().z).normalize();
        Vec3 p = sp.position().add(f.scale(ahead));
        Husk m = EntityTypes.HUSK.create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        m.snapTo(p.x, p.y, p.z, 180F, 0F);
        TestDummies.make(m);
        h.getLevel().addFreshEntity(m);
        return m;
    }

    /**
     * 0.51.0 앞 시험이 남긴 몹을 치움: 시험 묶음 (환경) 은 차례로 돌아 지금 둘레의 남의 몹은 끝난 시험이 남긴 것 — 범위 스킬 (금서 개방 · 별의 비 · 튀는 별빛 · 망자가 노리는
     * 적) 이 그 몹에게 나뉘지 않게. 과녁 keep · 아군 몹 (rpg_ally — 망자 선원) 은 둠 (시험 하나뿐인 환경에서만 부름)
     */
    static void clearStrays(GameTestHelper h, net.minecraft.world.entity.Entity... keep) {
        var box = new net.minecraft.world.phys.AABB(h.absoluteVec(new Vec3(-14, -4, -14)), h.absoluteVec(new Vec3(30, 12, 30)));
        java.util.Set<net.minecraft.world.entity.Entity> own = new java.util.HashSet<>(java.util.Arrays.asList(keep));
        for (net.minecraft.world.entity.Mob m : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, box,
                e -> !own.contains(e) && !e.entityTags().contains("rpg_ally"))) {
            m.discard();
        }
    }

    static void cleanup(ServerPlayer sp) {
        RpgCombat.forceCrit = null;
        JobSkills.resetCooldowns(sp);
        JobSystem.setJob(sp, null);
        Forms.HEADLESS.remove(sp.getUUID());
    }

    // ------------------------------------------------------------ 틀

    /** 규칙 · 효과 · 칸 · 직업 바꾸기 */
    @GameTest(environment = ENV, maxTicks = 20)
    public void rulesAndSlots(GameTestHelper h) {
        ServerPlayer sp = jobPlayer(h, null, Map.of("str", 50), 40);
        try {
            h.assertTrue(Jobs.all().size() == 12, "12 jobs");
            for (Jobs.Job j : Jobs.all()) {
                if (!j.ready()) continue;
                for (Jobs.Skill k : j.skills()) h.assertTrue(JobSystem.implemented(k.id()), "implemented " + k.id());
            }
            h.assertTrue(JobSkills.skill(sp, 0) == null && JobSystem.job(sp) == null, "no job: empty slots");
            // 0.30.0 열한 직업 모두 스킬이 들어감. 2026-12-23 직업 스킬은 무기를 들지 않아도 씀 (사용자 "무기를 안들고 있어도 되게") — 칼을 든 성기사도 칸이 열림
            JobSystem.setJob(sp, "paladin");
            h.assertTrue(JobSystem.job(sp) != null && JobSkills.skill(sp, 0) != null && JobSkills.skill(sp, 0).lock(sp).isEmpty(),
                    "paladin with a sword: slot open (no weapon lock) — " + (JobSkills.skill(sp, 0) == null ? "null" : JobSkills.skill(sp, 0).lock(sp)));
            // 2026-12-23 직업 무기만: 성기사는 칼을 쓸 수 없음 (평타 · 장착) · 망치는 됨, 직업이 없으면 모든 무기
            h.assertTrue(!JobSystem.weaponAllowed(sp, Weapons.weaponFrom("sword", 0, "common")) && JobSystem.weaponAllowed(sp, Weapons.weaponFrom("hammer", 0, "common")),
                    "paladin: hammer only");
            h.assertTrue(RpgCombat.lackOf(sp, Weapons.weaponFrom("sword", 0, "common")).stream().anyMatch(mmorpg.core.Weapons.Lack::isJob)
                    && RpgCombat.reqText(sp, Weapons.weaponFrom("sword", 0, "common")).contains("해당하는 무기가 아닙니다"), "wrong weapon text");
            JobSystem.setJob(sp, "swordsman");
            JobSkills.Skill s0 = JobSkills.skill(sp, 0);
            h.assertTrue(s0 != null && s0.name().equals("트리니티 엣지") && s0.lock(sp).isEmpty(), "swordsman slot 1 = 은빛 연격, usable");
            h.assertTrue(s0.cooldown() == JobSystem.cooldownTicks(sp, Jobs.job("swordsman").skill(0)), "cooldown from rules (× stat tree)");
            h.assertTrue(JobSkills.payload(sp).job().equals("swordsman") && JobSkills.payload(sp).colorA() == Jobs.rgb(Jobs.job("swordsman").color()[0]),
                    "bar payload carries the job and its color");
            // 해금 레벨: 12렙이면 칸 2 (15렙) 부터 잠김
            sp.setExperienceLevels(12);
            RpgPlayers.update(sp, RpgData.of(sp).withLvmax(12));
            h.assertTrue(JobSkills.skill(sp, 0).lock(sp).isEmpty() && JobSkills.skill(sp, 1).lock(sp).equals("15렙") && JobSkills.skill(sp, 4).lock(sp).equals("40렙"),
                    "unlock levels: " + JobSkills.skill(sp, 1).lock(sp) + " / " + JobSkills.skill(sp, 4).lock(sp));
            h.assertFalse(JobSkills.press(sp, 1), "locked slot does not cast");
            h.assertTrue(JobSkills.cooldownLeft(sp, "swordsman_flash") == 0, "no cooldown when locked");
            sp.setExperienceLevels(40);
            RpgPlayers.update(sp, RpgData.of(sp).withLvmax(40));
            // 2026-12-27 사용자 "무기를 들어야 직업 스킬이 사용되게 다시 수정하고": 맨손은 잠김 ("무기") · 도끼 (장착 무기) 는 칸이 열림 (도끼 평타는 막힘 — 해당하는 무기가 아님)
            hold(sp, null);
            h.assertTrue(JobSkills.skill(sp, 0).lock(sp).equals(JobSystem.WEAPON), "bare hand: locked " + JobSkills.skill(sp, 0).lock(sp));
            h.assertFalse(JobSkills.press(sp, 0), "bare hand: no cast");
            hold(sp, Weapons.weaponFrom("axe", 0, "common"));
            h.assertTrue(JobSkills.skill(sp, 0).lock(sp).isEmpty(), "axe: skill open " + JobSkills.skill(sp, 0).lock(sp));
            h.assertTrue(!RpgCombat.lackOf(sp, Weapons.weaponFrom("axe", 0, "common")).isEmpty(), "axe: swordsman cannot attack with it");
            // 2026-12-05 스탯 역할 2판: 요구 스탯 없음 — 힘이 적어도 40렙 초월 칼로 씀 (요구 레벨만)
            hold(sp, Weapons.weaponFrom("sword", 40, "transcend"));
            h.assertTrue(JobSkills.skill(sp, 0).lock(sp).isEmpty(), "no stat lock: " + JobSkills.skill(sp, 0).lock(sp));
            hold(sp, Weapons.weaponFrom("sword", 0, "common"));
            // 직업 바꾸기: 검세 · 재사용 대기가 지워짐
            JobTraits.setStacks(sp, 4);
            h.assertTrue(JobSkills.press(sp, 3) && JobSkills.cooldownLeft(sp, "swordsman_mirror") > 0 && JobTraits.stanceOn(sp, "swordsman_mirror"), "mirror cast");
            JobSystem.setJob(sp, "spellblade");
            h.assertTrue(JobTraits.stacks(sp) == 0 && JobSkills.cooldownLeft(sp, "swordsman_mirror") == 0 && !JobTraits.stanceOn(sp, "swordsman_mirror"),
                    "job change clears stacks, stance, cooldowns");
            h.assertTrue(JobSkills.skill(sp, 0).name().equals("아케인 슬래시"), "spellblade slot 1");
        } finally {
            cleanup(sp);
        }
        RpgGearTests.done(h, sp);
    }

    /**
     * 마검사 (2026-12-05 스탯 역할 2판): 요구 스탯 없음 · 칼 · 마검 모두 마력 계수 (마법 — 치명타 없음 · 마력 %), 다른 직업의 칼은 그 직업의 계수 (검사 힘), 직업이 없으면
     * 무기 종류의 스탯 (칼 힘 · 마검 마력)
     */
    @GameTest(environment = ENV, maxTicks = 20)
    public void magicSword(GameTestHelper h) {
        ServerPlayer sp = jobPlayer(h, null, Map.of("str", 50, "int", 60), 40);
        try {
            Weapon sword = Weapons.weaponFrom("sword", 40, "transcend");
            Weapon tyr = Weapons.weaponFrom("greatsword", 40, "transcend");
            h.assertTrue(RpgCombat.lackOf(sp, sword).isEmpty() && RpgCombat.lackOf(sp, tyr).isEmpty(), "no stat requirement (level 40 is enough)");
            Map<String, Double> eff = RpgStats.effective(sp);
            double dealt = RpgCombat.dealtMult.applyAsDouble(sp);
            double phys = (1 + eff.get("str") * mmorpg.core.StatRoles.rate("str")) * StatTrees.atkMult(sp) * dealt;
            double magic = (1 + eff.get("int") * mmorpg.core.StatRoles.rate("int")) * StatTrees.matkMult(sp) * mmorpg.core.StatRoles.magicMult() * dealt;
            h.assertTrue(near(RpgCombat.powerOf(sp, sword), phys) && near(RpgCombat.powerOf(sp, tyr), magic),
                    "no job: sword = str " + RpgCombat.powerOf(sp, sword) + " vs " + phys + " · tyrfing = int " + RpgCombat.powerOf(sp, tyr) + " vs " + magic);
            JobSystem.setJob(sp, "swordsman");
            // 2026-12-27 1차 레벨대 맞춤 (StatRoles.levelFix — 검사 40렙 ×1.06) 이 가하는 피해 배율에 들어감
            double physJob = phys / dealt * RpgCombat.dealtMult.applyAsDouble(sp);
            h.assertTrue(near(RpgCombat.powerOf(sp, sword), physJob), "swordsman: sword = str " + RpgCombat.powerOf(sp, sword) + " vs " + physJob);
            JobSystem.setJob(sp, "spellblade");
            h.assertTrue(near(RpgCombat.powerOf(sp, sword), magic) && near(RpgCombat.powerOf(sp, tyr), magic),
                    "spellblade: sword · tyrfing = int (magic) " + RpgCombat.powerOf(sp, sword) + " / " + RpgCombat.powerOf(sp, tyr) + " vs " + magic);
            h.assertTrue(RpgCombat.critChanceOf(sp, sword, null) == 0, "spellblade sword never crits");
            h.assertTrue(mmorpg.fabric.StatSheet.of(sp).usable(sword), "stat sheet: usable");
        } finally {
            cleanup(sp);
        }
        RpgGearTests.done(h, sp);
    }

    /** 검세: 칼 평타가 맞으면 +1 (최대 5), 80틱 못 맞히면 하나씩 사라짐 */
    @GameTest(environment = ENV, maxTicks = 140)
    public void swordStacks(GameTestHelper h) {
        ServerPlayer sp = jobPlayer(h, "swordsman", Map.of("str", 50), 40);
        Husk z = dummy(h, 2);
        RpgCombat.forceCrit = false;
        sp.attack(z);
        h.assertTrue(JobTraits.stacks(sp) == 1, "one hit → 1 stack: " + JobTraits.stacks(sp));
        h.runAfterDelay(12, () -> {
            sp.attack(z);
            h.assertTrue(JobTraits.stacks(sp) == 2, "second hit → 2: " + JobTraits.stacks(sp));
            JobTraits.setStacks(sp, 2);
            h.runAfterDelay(92, () -> {
                h.assertTrue(JobTraits.stacks(sp) == 1, "decay one after 4 s: " + JobTraits.stacks(sp));
                cleanup(sp);
                RpgGearTests.done(h, sp);
            });
        });
    }

    /**
     * 2026-11-14 숨긴 직업 (jobs.json hidden): 들어올 때 (JobSystem.dropHidden) 숨긴 1차 직업 (창술사) 이나 숨긴 1차의 2차 (드라군) 는 직업 없음, 보이는 직업 (블러드 나이트) 은
     * 그대로. 2026-11-28 지운 2차 직업 (워로드 · 피닉스 가드 — 새 각성 자리) 이 남아 있으면 1차로 (워로드 → 전사 · 피닉스 가드 → 수호기사), 모르는 직업은 비움
     */
    @GameTest(environment = ENV, maxTicks = 20)
    public void hiddenJobsDropped(GameTestHelper h) {
        ServerPlayer sp = jobPlayer(h, "warrior", Map.of("str", 20), 50);
        try {
            JobSystem.testSetRaw(sp, "warlord");
            h.assertTrue(JobSystem.dropHidden(sp) && "warrior".equals(JobSystem.jobOf(sp)), "removed warlord → warrior: " + JobSystem.jobOf(sp));
            // 2026-12-25 피닉스 가드 → 수호기사 → 팔라딘 (수호기사를 숨기고 팔라딘으로 바꿈)
            JobSystem.testSetRaw(sp, "phoenix");
            h.assertTrue(JobSystem.dropHidden(sp) && "paladin".equals(JobSystem.jobOf(sp)), "removed phoenix → guardian → paladin: " + JobSystem.jobOf(sp));
            JobSystem.testSetRaw(sp, "nope_job");
            h.assertTrue(JobSystem.dropHidden(sp) && JobSystem.jobOf(sp).isEmpty(), "unknown job → no job: " + JobSystem.jobOf(sp));
            for (String id : List.of("lancer", "dragoon")) {
                JobSystem.setJob(sp, id);
                h.assertTrue(JobSystem.dropHidden(sp) && JobSystem.jobOf(sp).isEmpty(), id + " → no job: " + JobSystem.jobOf(sp));
            }
            for (String id : List.of("bloodknight", "giantslayer", "paladin", "thunderlord", "darkknight")) {
                JobSystem.setJob(sp, id);
                h.assertTrue(!JobSystem.dropHidden(sp) && id.equals(JobSystem.jobOf(sp)), "shown job stays " + id);
            }
        } finally {
            cleanup(sp);
        }
        RpgGearTests.done(h, sp);
    }

    /**
     * 2026-12-25 수호기사 → 팔라딘 (사용자 "수호기사 없애고 팔라딘이라는 직업 넣을건데" · 카드 "팔라딘으로 자동 변경"): 들어올 때 (JobSystem.dropHidden) 직업이 바뀌고 찍은 스탯을
     * 돌려받고 가방 · 엔더 상자의 방패가 같은 컨셉 · 레벨의 망치로 (부옵션 그대로) · 직업 스킬 강화 단계를 이어받음 (carryUpgrades). 이그드라실 워든 → 썬더로드, 다크
     * 나이트는 그대로 (1차 = 팔라딘 — 강화 기록만 이어받음). 캐릭터 고르기 글 · 아이콘도 새 직업 (JobSystem.replacement)
     */
    @GameTest(environment = ENV, maxTicks = 20)
    public void guardianBecomesPaladin(GameTestHelper h) {
        ServerPlayer sp = jobPlayer(h, "guardian", Map.of("vit", 60, "str", 10), 50);
        try {
            int before = RpgData.of(sp).point();
            Weapon shield = Weapons.conceptWeapon("shield", "laevateinn", 60);
            h.assertTrue(shield != null && RpgItems.byId(shield.id()) != null, "laevateinn shield exists");
            ItemStack st = new ItemStack(RpgItems.byId(shield.id()));
            mmorpg.fabric.gear.WeaponData.set(st, List.of(new mmorpg.core.ArmorGear.Sub("crit", 6.0), new mmorpg.core.ArmorGear.Sub("critDmg", 5.0)));
            sp.getInventory().setItem(8, st);
            sp.getEnderChestInventory().setItem(0, new ItemStack(RpgItems.byId(Weapons.conceptWeapon("shield", "bluesteel", 20).id())));
            sp.getInventory().setItem(3, new ItemStack(RpgItems.byId(Weapons.conceptWeapon("sword", "laevateinn", 60).id())));
            JobUpgrades.set(sp, "guardian_bash", 3);
            JobUpgrades.set(sp, "guardian_ult", 2);
            h.assertTrue(JobSystem.dropHidden(sp) && "paladin".equals(JobSystem.jobOf(sp)), "guardian → paladin: " + JobSystem.jobOf(sp));
            JobSystem.carryUpgrades(sp);
            RpgData d = RpgData.of(sp);
            h.assertTrue(d.vit() == 0 && d.str() == 0 && d.point() == before + 70, "stats refunded: vit " + d.vit() + " str " + d.str() + " points " + before + " → " + d.point());
            ItemStack now = sp.getInventory().getItem(8);
            h.assertTrue(now.getItem() instanceof mmorpg.fabric.RpgWeaponItem w && w.weapon().id().equals(Weapons.conceptWeapon("hammer", "laevateinn", 60).id())
                    && mmorpg.fabric.gear.WeaponData.subs(now).size() == 2, "shield → laevateinn hammer 60 (subs kept): " + now);
            ItemStack ender = sp.getEnderChestInventory().getItem(0);
            h.assertTrue(ender.getItem() instanceof mmorpg.fabric.RpgWeaponItem w2 && w2.weapon().type().equals("hammer") && "bluesteel".equals(w2.weapon().concept()),
                    "ender chest shield → bluesteel hammer: " + ender);
            ItemStack sword = sp.getInventory().getItem(3);
            h.assertTrue(sword.getItem() instanceof mmorpg.fabric.RpgWeaponItem w3 && w3.weapon().type().equals("sword"), "other weapons stay: " + sword);
            h.assertTrue(JobUpgrades.level(sp, "paladin_smite") == 3 && JobUpgrades.level(sp, "paladin_ult") == 2 && JobUpgrades.level(sp, "darkknight_crunch") == 3,
                    "upgrades carried: smite " + JobUpgrades.level(sp, "paladin_smite") + " ult " + JobUpgrades.level(sp, "paladin_ult"));
            h.assertTrue(JobSystem.carryUpgrades(sp) == 0 && JobUpgrades.level(sp, "paladin_smite") == 3, "carry again: same");
            // 이그드라실 워든 → 썬더로드 · 다크 나이트는 그대로 · 캐릭터 고르기
            JobSystem.setJob(sp, "yggwarden");
            h.assertTrue(JobSystem.dropHidden(sp) && "thunderlord".equals(JobSystem.jobOf(sp)), "yggwarden → thunderlord: " + JobSystem.jobOf(sp));
            JobSystem.setJob(sp, "darkknight");
            h.assertTrue(!JobSystem.dropHidden(sp) && "darkknight".equals(JobSystem.jobOf(sp)) && Jobs.baseOf(JobSystem.job(sp)) == Jobs.job("paladin"), "darkknight stays (base paladin)");
            // 2026-12-25 일식 기사: 다크 나이트의 방패는 한 번 망치로 (들어올 때)
            mmorpg.fabric.Props.set(sp, "rpg_dk_hammer", null);
            sp.getInventory().setItem(7, new ItemStack(RpgItems.byId(Weapons.conceptWeapon("shield", "bluesteel", 20).id())));
            h.assertTrue(JobSystem.darkknightHammers(sp) == 1 && sp.getInventory().getItem(7).getItem() instanceof mmorpg.fabric.RpgWeaponItem w4
                    && w4.weapon().type().equals("hammer"), "darkknight shield → hammer: " + sp.getInventory().getItem(7));
            sp.getInventory().setItem(7, new ItemStack(RpgItems.byId(Weapons.conceptWeapon("shield", "bluesteel", 20).id())));
            h.assertTrue(JobSystem.darkknightHammers(sp) == 0 && sp.getInventory().getItem(7).getItem() instanceof mmorpg.fabric.RpgWeaponItem w5
                    && w5.weapon().type().equals("shield"), "only once");
            sp.getInventory().setItem(7, ItemStack.EMPTY);
            mmorpg.fabric.Props.set(sp, "rpg_dk_hammer", null);
            h.assertTrue("paladin".equals(JobSystem.replacement("guardian")) && "thunderlord".equals(JobSystem.replacement("yggwarden"))
                    && "paladin".equals(JobSystem.replacement("phoenix")) && "warrior".equals(JobSystem.replacement("warlord")) && "darkknight".equals(JobSystem.replacement("darkknight"))
                    && "nope".equals(JobSystem.replacement("nope")) && JobSystem.replacement("").isEmpty(), "replacement ids");
        } finally {
            JobUpgrades.set(sp, "paladin_smite", 0);
            JobUpgrades.set(sp, "paladin_ult", 0);
            JobUpgrades.set(sp, "guardian_bash", 0);
            JobUpgrades.set(sp, "guardian_ult", 0);
            sp.getEnderChestInventory().setItem(0, ItemStack.EMPTY);
            cleanup(sp);
        }
        RpgGearTests.done(h, sp);
    }

    /** 전직 창 (Forms.HEADLESS): 10렙 전 대사 → 카드 창 → 확인 → 첫 전직 무료 · 같은 직업 · 준비 중 · 은화 부족 · 바꾸기 300 */
    @GameTest(environment = ENV, maxTicks = 20)
    public void trainerFlow(GameTestHelper h) {
        ServerPlayer sp = jobPlayer(h, null, Map.of("str", 20), 5);
        Forms.HEADLESS.add(sp.getUUID());
        try {
            Wallet.set(sp, Economy.Kind.SILVER, 0);
            int[] done = {0};
            JobTrainer.open(sp, () -> done[0]++);
            h.assertTrue(Forms.last(sp) instanceof FormNet.DialogPayload, "below level 10: dialog");
            Forms.answer(sp, 0, null);
            h.assertTrue(done[0] == 1 && JobSystem.job(sp) == null, "dialog closes the flow, no job");
            sp.setExperienceLevels(10);
            RpgPlayers.update(sp, RpgData.of(sp).withLvmax(10));
            JobTrainer.open(sp, () -> done[0]++);
            FormNet.ChestPayload list = Forms.last(sp) instanceof FormNet.ChestPayload c ? c : null;
            h.assertTrue(list != null && list.slots().size() == 27, "card window");
            int sw = JobTrainer.slotOf("swordsman");
            boolean allReady = true;
            for (String id : Jobs.visibleOrder()) allReady &= list.slots().get(JobTrainer.slotOf(id)).kind() != 3;
            // 2026-11-14 숨긴 직업 (jobs.json hidden) 은 카드가 없음 — 2026-11-15 팬텀 아처가 다시 보여 일곱 직업
            boolean noHidden = Jobs.visibleOrder().size() == 8; // 2027-01-02 정령술사
            for (String id : Jobs.hiddenIds()) noHidden &= JobTrainer.slotOf(id) == -1;
            h.assertTrue(list.slots().get(sw).name().contains("검사") && allReady && noHidden, "cards: 8 shown jobs ready, hidden jobs have no card");
            // 검사 → 확인 → 전직 (무료)
            Forms.answer(sp, sw, null);
            h.assertTrue(Forms.last(sp) instanceof FormNet.ChestPayload c3 && c3.title().contains("전직 확인"), "confirm window");
            Forms.answer(sp, 11, null);
            h.assertTrue("swordsman".equals(JobSystem.jobOf(sp)) && done[0] == 2 && !Forms.pending(sp), "first job free: " + JobSystem.jobOf(sp));
            // 같은 직업 → 안내
            JobTrainer.open(sp, () -> done[0]++);
            Forms.answer(sp, sw, null);
            h.assertTrue(Forms.last(sp) instanceof FormNet.ChestPayload c4 && c4.body().contains("이미"), "same job");
            // 전사 (은화 0) → 확인 → 모자람 → 창 그대로 (2026-11-14 마검사는 숨김 — 전사로)
            int sb = JobTrainer.slotOf("warrior");
            Forms.answer(sp, sb, null);
            h.assertTrue(Forms.last(sp) instanceof FormNet.ChestPayload c5 && c5.title().contains("바꾸기"), "change confirm");
            Forms.answer(sp, 11, null);
            h.assertTrue("swordsman".equals(JobSystem.jobOf(sp)) && Forms.last(sp) instanceof FormNet.ChestPayload c6 && c6.body().contains("부족"), "not enough silver");
            // 은화 300 → 바꿈
            Wallet.set(sp, Economy.Kind.SILVER, 350);
            Forms.answer(sp, sb, null);
            Forms.answer(sp, 11, null);
            h.assertTrue("warrior".equals(JobSystem.jobOf(sp)) && Wallet.get(sp, Economy.Kind.SILVER) == 50, "changed for 300: silver " + Wallet.get(sp,
                    Economy.Kind.SILVER));
            // 닫기 → done
            JobTrainer.open(sp, () -> done[0] += 10);
            Forms.answer(sp, -1, null);
            h.assertTrue(done[0] >= 12 && !Forms.pending(sp), "close ends the flow");
        } finally {
            cleanup(sp);
        }
        RpgGearTests.done(h, sp);
    }

    // ------------------------------------------------------------ 검사

    /**
     * 검사 스킬 다섯 (차례로 — 과녁 하나씩): 연참 (검세 3 → 검기) · 섬보 (지나가며 · 다음 평타 치명타) · 원월참 (검세 하나 +8%) · 명경지수 (두 번 베기 · −15%) ·
     * 라그나로크 (0.50.0 — 과녁 앞으로 돌진해 네 베기 · 내리꽂음 5 × 4 + 20)
     */
    @GameTest(environment = ENV_SW, maxTicks = 420)
    public void swordsmanSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = jobPlayer(h, "swordsman", Map.of("str", 50), 40);
        Jobs.Job j = Jobs.job("swordsman");
        Weapon w = Weapons.weaponFrom("sword", 0, "common");
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 3)));
        List<Step> steps = new ArrayList<>();
        // 연참: 검세 3 → 마지막 베기가 검기 (검세 셋 씀)
        steps.add(new Step(1, () -> {
            home(h, sp);
            JobTraits.setStacks(sp, 3);
            h.assertTrue(JobSkills.press(sp, 0), "연참 cast");
            h.assertTrue(JobTraits.stacks(sp) == 0, "검기 used 3 stacks: " + JobTraits.stacks(sp));
        }));
        steps.add(new Step(32, () -> {
            double want = expected(sp, j, j.skill(0), 5);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "연참 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2));
            h.assertTrue(JobSkills.press(sp, 1), "섬보 cast");
        }));
        // 섬보: 지나가며 벰 · 숫자 그라데이션 · 다음 평타 치명타 (검세 +1)
        steps.add(new Step(5, () -> {
            double want = expected(sp, j, j.skill(1), 3);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "섬보 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(ruleNumber(h, z.get(0), j), "rule-colored job number (white · yellow · element)");
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2));
            double base = basic(sp, w);
            sp.attack(z.get(0));
            double crit = base * RpgCombat.critMultOf(sp, w);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), crit), "basic after 섬보 is a crit " + TestDummies.dealt(z.get(0)) + " vs " + crit);
            h.assertTrue(JobTraits.stacks(sp) == 1, "sword hit → 1 stack");
        }));
        // 만월 베기 (0.50.0 ← 원월참): 투지 1 → +8%, 마지막 바퀴 뒤 발키리의 가호 (가하는 피해 +10% · 4초 — 만월 베기 자신에는 안 걸림)
        double[] moonWant = {0, 1};
        steps.add(new Step(12, () -> {
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2.5));
            moonWant[0] = expected(sp, j, j.skill(2), 9 * (1 + 0.08));
            moonWant[1] = RpgCombat.dealtMult.applyAsDouble(sp);
            h.assertTrue(JobSkills.press(sp, 2), "만월 베기 cast");
            h.assertTrue(JobTraits.stacks(sp) == 0, "만월 베기 used the stack");
        }));
        steps.add(new Step(16, () -> {
            double want = moonWant[0];
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "만월 베기 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(mmorpg.fabric.rune.RuneMarks.empowerLeft(sp) > 0 && Math.abs(RpgCombat.dealtMult.applyAsDouble(sp) - moonWant[1] * 1.1) < 1e-6,
                    "발키리의 가호: dealt +10% " + RpgCombat.dealtMult.applyAsDouble(sp));
            mmorpg.fabric.rune.RuneMarks.testClear(); // 가호를 지움 (다음 단계의 기대 피해가 가호 없이)
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2));
            h.assertTrue(JobSkills.press(sp, 3), "명경지수 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "swordsman_mirror") && Math.abs(Guards.of(sp).reduce() - 0.15) < 1e-9, "stance on, guard 15%");
        }));
        // 명경지수: 칼 평타 = 평타 × 1.35
        steps.add(new Step(12, () -> {
            RpgCombat.forceCrit = false;
            double base = basic(sp, w);
            sp.attack(z.get(0));
            RpgCombat.forceCrit = null;
            h.assertTrue(near(TestDummies.dealt(z.get(0)), base * 1.35), "mirror echo " + TestDummies.dealt(z.get(0)) + " vs " + base * 1.35);
        }));
        // 라그나로크: 앞 과녁 쪽으로 돌진 (1.5칸 앞에서 멈춤) → 네 베기 5 × 4 → 내리꽂음 20
        double[] start = {0};
        steps.add(new Step(12, () -> {
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 3));
            start[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 4), "라그나로크 cast");
        }));
        steps.add(new Step(8, () -> {
            double moved = sp.position().z - start[0];
            h.assertTrue(moved > 0.5 && moved < 1.8, "라그나로크 rushed to the target: " + moved);
        }));
        steps.add(new Step(60, () -> {
            double want = expected(sp, j, j.skill(4), 40);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "라그나로크 " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        chain(h, steps, 0, () -> {
            cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 마검사

    /** 마검사 스킬 다섯: 비전 참격 (각인 → 평타가 터뜨림) · 마력 도약 (길 + 폭발) · 룬 검무 · 마검 각성 (잔상 · 사거리 +1) · 비전 거검 (각인을 모두 터뜨림) */
    @GameTest(environment = ENV_SB, maxTicks = 360)
    public void spellbladeSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = jobPlayer(h, "spellblade", Map.of("int", 30, "str", 20), 40);
        Jobs.Job j = Jobs.job("spellblade");
        Weapon w = Weapons.weaponFrom("sword", 0, "common");
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 2.5)));
        List<Step> steps = new ArrayList<>();
        steps.add(new Step(1, () -> {
            home(h, sp);
            h.assertTrue(JobSkills.press(sp, 0), "비전 참격 cast");
        }));
        // 비전 참격: 3.8 + 4.7, 각인 1 → 평타가 각인을 터뜨림 (위력 × 1.0)
        steps.add(new Step(14, () -> {
            double want = expected(sp, j, j.skill(0), 8.5);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "비전 참격 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits.marks(sp, z.get(0)) == 1, "one mark per cast: " + JobTraits.marks(sp, z.get(0)));
            h.assertTrue(ruleNumber(h, z.get(0), j), "rule-colored job number (white · yellow · element)");
        }));
        // 폭발의 무적 시간 (10틱) 이 지난 뒤 평타: 각인 하나가 터짐
        steps.add(new Step(10, () -> {
            RpgCombat.forceCrit = false;
            double before = TestDummies.dealt(z.get(0));
            double base = basic(sp, w);
            sp.attack(z.get(0));
            RpgCombat.forceCrit = null;
            double burst = JobSystem.power(sp, j) * 1.0 * StatTrees.atkMult(sp) * RpgCombat.dealtMult.applyAsDouble(sp);
            h.assertTrue(near(TestDummies.dealt(z.get(0)) - before, base + burst), "basic + mark burst " + (TestDummies.dealt(z.get(0)) - before) + " vs " + (base + burst));
            h.assertTrue(JobTraits.marks(sp, z.get(0)) == 0, "mark used");
        }));
        // 마력 도약: 길 2.55 + 닿은 자리 폭발 2.55 (과녁 5칸 앞 · 7칸 이동)
        steps.add(new Step(12, () -> {
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 5));
            h.assertTrue(JobSkills.press(sp, 1), "마력 도약 cast");
            h.assertTrue(sp.position().distanceTo(h.absoluteVec(new Vec3(1.5, 2, 1.5))) > 5, "moved ahead");
        }));
        steps.add(new Step(14, () -> {
            double want = expected(sp, j, j.skill(1), 5.1);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "마력 도약 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2));
            h.assertTrue(JobSkills.press(sp, 2), "룬 검무 cast");
        }));
        // 룬 검무: 5.1 × 3 (장판 보정)
        steps.add(new Step(36, () -> {
            double want = expected(sp, j, j.skill(2), 15.3);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "룬 검무 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2));
            // 0.51.0 스펠 가이저 (마검 각성 태세 대신 — 사용자 "직업 중에 구지 강화 시키면 어색한 애들은 빼자"): 태세가 아님 · 사거리 그대로
            double r0 = sp.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
            h.assertTrue(JobSkills.press(sp, 3), "스펠 가이저 cast");
            h.assertTrue(!JobTraits.stanceOn(sp, "spellblade_awaken") && JobTraits.reachBonus(sp) == 0
                    && Math.abs(sp.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) - r0) < 1e-9, "geyser is not a stance");
        }));
        // 스펠 가이저: 룬 원 6 + 마력 기둥 14.4 (태세 칸 몫 12 × 1.7) · 각인 하나
        steps.add(new Step(24, () -> {
            double want = expected(sp, j, j.skill(3), 20.4);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "스펠 가이저 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits.marks(sp, z.get(0)) == 1, "geyser mark 1: " + JobTraits.marks(sp, z.get(0)));
        }));
        // 비전 거검: 11 × 3 + 35 + 각인 하나 (거검 첫 베기가 찍은 것) 터짐
        steps.add(new Step(12, () -> {
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 4));
            h.assertTrue(JobSkills.press(sp, 4), "비전 거검 cast");
        }));
        steps.add(new Step(72, () -> {
            double want = expected(sp, j, j.skill(4), 68 + 1.0);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "비전 거검 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits.marks(sp, z.get(0)) == 0, "all marks detonated");
        }));
        chain(h, steps, 0, () -> {
            cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 0.28.0 전사

    /**
     * 전사: 분노 (도끼 평타 +8 · 50 이상이면 평타 +10% · 맞으면 +5) → 파쇄격 (분노 30 → +30% · 방어 깨짐 +10%) · 돌격 (밀고 가며 1.9 + 끝 2.0) · 대회전 (2.34 × 5) ·
     * 투혼 (분노 100 · 받는 피해 −20%) · 격노 도약 (7 × 4 + 24)
     */
    @GameTest(environment = ENV_WA, maxTicks = 420)
    public void warriorSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = jobPlayer(h, "warrior", Map.of("str", 50, "vit", 20), 40);
        Weapon w = Weapons.weaponFrom("axe", 0, "common");
        hold(sp, w);
        Jobs.Job j = Jobs.job("warrior");
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 2)));
        List<Step> steps = new ArrayList<>();
        double[] mark = {0};
        // 분노: 도끼 평타 +8, 50 이상이면 평타 × 1.1
        steps.add(new Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            JobTraitsMore.setRage(sp, 0);
            double base = basic(sp, w);
            sp.attack(z.get(0));
            h.assertTrue(near(TestDummies.dealt(z.get(0)), base), "axe basic " + TestDummies.dealt(z.get(0)) + " vs " + base);
            h.assertTrue(JobTraitsMore.rage(sp) == 8, "axe hit → rage 8: " + JobTraitsMore.rage(sp));
        }));
        steps.add(new Step(14, () -> {
            JobTraitsMore.setRage(sp, 50);
            double before = TestDummies.dealt(z.get(0));
            double base = basic(sp, w);
            sp.attack(z.get(0));
            h.assertTrue(near(TestDummies.dealt(z.get(0)) - before, base * 1.1), "rage 50 → basic × 1.1: " + (TestDummies.dealt(z.get(0)) - before) + " vs " + base * 1.1);
            RpgCombat.forceCrit = null;
            // 맞으면 +5 (RPG 체력의 받은 피해 훅 — 몹에게 맞음)
            int r0 = JobTraitsMore.rage(sp);
            mmorpg.fabric.RpgHealth.lossHook.lost(sp, sp.damageSources().mobAttack(z.get(0)), 2, 100, 98);
            h.assertTrue(JobTraitsMore.rage(sp) == r0 + 5, "hurt → rage +5: " + r0 + " -> " + JobTraitsMore.rage(sp));
        }));
        // 파쇄격: 분노 40 → 30 을 써서 6.5 × 1.3, 맞은 적 방어 깨짐 (받는 피해 × 1.1)
        steps.add(new Step(12, () -> {
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2.2));
            JobTraitsMore.setRage(sp, 40);
            h.assertTrue(JobSkills.press(sp, 0), "파쇄격 cast");
            h.assertTrue(JobTraitsMore.rage(sp) == 10, "파쇄격 used 30 rage: " + JobTraitsMore.rage(sp));
        }));
        steps.add(new Step(14, () -> {
            double want = expected(sp, j, j.skill(0), 6.5 * 1.3);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "파쇄격 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            // 2026-11-17 방어 깨짐 (받는 피해 증가) 없음 — 딜러 (사용자 "받피증은 딜러들한테 안넣어주고")
            h.assertTrue(Math.abs(mmorpg.fabric.rune.RuneMarks.vulnMult(z.get(0)) - 1) < 1e-9, "no armor break: " + mmorpg.fabric.rune.RuneMarks.vulnMult(z.get(0)));
            h.assertTrue(ruleNumber(h, z.get(0), j), "rule-colored job number (white · yellow · element)");
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 6));
            mark[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "돌격 cast");
        }));
        // 돌격: 달려가 처음 닿은 적 앞에서 멈춰 들이받음 (1.9) + 내려찍기 (2.0)
        steps.add(new Step(30, () -> {
            double want = expected(sp, j, j.skill(1), 3.9);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "돌격 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.position().z - mark[0] > 3 && z.get(0).position().z - sp.position().z < 2.6, "charged forward, stopped in front of the target: "
                    + (sp.position().z - mark[0]) + " / gap " + (z.get(0).position().z - sp.position().z));
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2));
            JobTraitsMore.setRage(sp, 0);
            h.assertTrue(JobSkills.press(sp, 2), "대회전 cast");
        }));
        // 대회전: 2.34 × 5 (지속 보정 short)
        steps.add(new Step(52, () -> {
            double want = expected(sp, j, j.skill(2), 11.7);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "대회전 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobSkills.press(sp, 3), "투혼 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "warrior_spirit") && JobTraitsMore.rage(sp) == 100 && Math.abs(Guards.of(sp).reduce() - 0.2) < 1e-9,
                    "투혼: stance, rage 100, guard 20%");
        }));
        // 격노 도약: 7 × 4 + 24 (과녁 하나 — 그 둘레를 돌아가며 뜀)
        steps.add(new Step(6, () -> {
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 3));
            h.assertTrue(JobSkills.press(sp, 4), "격노 도약 cast");
        }));
        steps.add(new Step(80, () -> {
            double want = expected(sp, j, j.skill(4), 52);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "격노 도약 " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        chain(h, steps, 0, () -> {
            cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 0.28.0 매지션

    /**
     * 매지션: 마탄 연사 (1.4 × 5 — 한 번에 · 숫자 다섯 줄) → 4초 안에 비전 구체 (연쇄 1 — +12%, 1.4 × 6 + 4.2) · 위상 전환 (뒤로 · 원래 자리 폭발 4.2) · 마나 과부하
     * (관통 · 사거리 +4 · 완드 평타가 맞으면 직업 스킬 재사용 대기 −0.3초) · 금서 개방 (3 × 12 + 20)
     */
    @GameTest(environment = ENV_MG, maxTicks = 420)
    public void mageSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = jobPlayer(h, "mage", Map.of("int", 50), 40);
        Weapon w = Weapons.weaponFrom("wand", 0, "common");
        hold(sp, w);
        Jobs.Job j = Jobs.job("mage");
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 4)));
        List<Step> steps = new ArrayList<>();
        long[] t0 = {0, 0};
        steps.add(new Step(1, () -> {
            home(h, sp);
            JobTraitsMore.setChain(sp, 0);
            h.assertTrue(JobSkills.press(sp, 0), "마탄 연사 cast");
        }));
        steps.add(new Step(16, () -> {
            double want = expected(sp, j, j.skill(0), 7);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "마탄 연사 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(ruleNumber(h, z.get(0), j), "rule-colored job number (white · yellow · element)");
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 4));
            // 4초 안에 다른 스킬 → 연쇄 1 (+12%)
            h.assertTrue(JobSkills.press(sp, 2), "비전 구체 cast");
            h.assertTrue(JobTraitsMore.chain(sp) == 1, "chain 1: " + JobTraitsMore.chain(sp));
        }));
        steps.add(new Step(76, () -> {
            double want = expected(sp, j, j.skill(2), 12.6) * 1.12;
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "비전 구체 (연쇄 1) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            z.get(0).discard();
            home(h, sp);
            // 북쪽을 보고 서서 뒤 (남쪽 — 돌 바닥 위) 로 물러남 (시험 자리 북쪽은 틀 밖이라 막힘)
            sp.snapTo(sp.getX(), sp.getY(), sp.getZ(), 180F, 0F);
            sp.setYHeadRot(180F);
            z.set(0, dummy(h, 1.5));
            JobTraitsMore.setChain(sp, 0);
            h.assertTrue(JobSkills.press(sp, 1), "위상 전환 cast");
            h.assertTrue(sp.position().distanceTo(h.absoluteVec(new Vec3(1.5, 2, 1.5))) > 4, "moved back");
        }));
        steps.add(new Step(14, () -> {
            double want = expected(sp, j, j.skill(1), 4.2);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "위상 전환 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2));
            z.add(dummy(h, 4.5));
            JobTraitsMore.setChain(sp, 0);
            // 0.51.0 프리즘 레이 (마나 오버로드 태세 대신 — 사용자 "직업 중에 구지 강화 시키면 어색한 애들은 빼자"): 태세가 아님 · 완드 평타 그대로
            h.assertTrue(JobSkills.press(sp, 3), "프리즘 레이 cast");
            h.assertTrue(!JobTraits.stanceOn(sp, "mage_overload") && RpgCombat.rangedMod.range(sp, w) == 0 && RpgCombat.rangedMod.pierce(sp, w) == 0,
                    "prism is not a stance (wand unchanged)");
        }));
        // 프리즘 레이: 광선 2.4 × 4 + 다섯 갈래 7.2 (태세 칸 몫 12 × 1.4) — 광선 · 가운데 갈래가 앞의 과녁 둘을 다 꿰뚫음
        steps.add(new Step(54, () -> {
            double want = expected(sp, j, j.skill(3), 16.8);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want) && near(TestDummies.dealt(z.get(1)), want), "프리즘 레이 " + TestDummies.dealt(z.get(0)) + " / "
                    + TestDummies.dealt(z.get(1)) + " vs " + want);
            t0[0] = JobSkills.cooldownLeft(sp, "mage_overload");
            t0[1] = mmorpg.fabric.Tasks.now();
            RpgCombat.forceCrit = false;
            RpgCombat.fireRanged(sp, sp.getMainHandItem(), w, null);
        }));
        // 완드가 맞으면 재사용 대기 −6틱
        steps.add(new Step(16, () -> {
            RpgCombat.forceCrit = null;
            long left = JobSkills.cooldownLeft(sp, "mage_overload");
            long el = mmorpg.fabric.Tasks.now() - t0[1];
            h.assertTrue(left <= t0[0] - el - 6 + 1, "wand hit cuts job cooldowns by 6: " + t0[0] + " - " + el + " -> " + left);
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 6));
            clearStrays(h, z.get(0)); // 0.51.0 금서의 책장은 둘레 8칸의 적에게 나뉨 — 앞 시험이 남긴 몹이 반을 받았음 (CI 41370960108)
            JobTraitsMore.setChain(sp, 0);
            h.assertTrue(JobSkills.press(sp, 4), "금서 개방 cast");
        }));
        steps.add(new Step(84, () -> {
            double want = expected(sp, j, j.skill(4), 56);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "금서 개방 " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        chain(h, steps, 0, () -> {
            cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 0.28.0 궁수

    /**
     * 2026-11-15 팬텀 아처 (궁수 리메이크): 환영 무기 (활 평타 · 직업 스킬로 맞힌 적에게 칼이 꽂힘 — 다섯째에 0.5초 뒤 터짐: 둘레 2칸의 적마다 활 평타의 100%) →
     * 소드 볼트 (2 + 2 + 3 · 셋 다 꽂힘) · 크로스 팽 (뒤로 공중제비 · 교차 2.8 + 돌아옴 1.4) · 블레이드 레인 (2.0 × 5 + 2.6) · 팬텀 버스트 (5.6 + 11.2 — 꽂힌 칼을 터뜨림) ·
     * 소드 생추어리 (7 × 6 + 14)
     */
    @GameTest(environment = ENV_AR, maxTicks = 620)
    public void archerSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = jobPlayer(h, "archer", Map.of("dex", 50), 40);
        Weapon w = Weapons.weaponFrom("bow", 0, "common");
        hold(sp, w);
        Jobs.Job j = Jobs.job("archer");
        mmorpg.fabric.job.PhantomArcher.testReset(sp);
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 4)));
        List<Step> steps = new ArrayList<>();
        double[] basic = {0};
        steps.add(new Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            basic[0] = w.damage() * RpgCombat.powerOf(sp, w) * RpgCombat.basicMult.applyAsDouble(sp, w);
            z.add(dummy(h, 5.2)); // 둘레 2칸 안의 두 번째 과녁 (쏘지 않음 — 터짐만 맞음)
            RpgCombat.fireRanged(sp, sp.getMainHandItem(), w, z.get(0));
        }));
        // 평타 한 발 = 평타 그대로 · 칼 하나가 꽂힘
        steps.add(new Step(12, () -> {
            h.assertTrue(near(TestDummies.dealt(z.get(0)), basic[0]), "bow shot = basic: " + TestDummies.dealt(z.get(0)) + " vs " + basic[0]);
            h.assertTrue(mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)) == 1, "one sword lodged: " + mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)));
        }));
        // 네 발 더 (활 평타 재사용 대기 · 무적 시간 넘게 24틱마다 — CI 43619048420: 12틱마다는 재사용 대기에 걸려 두 발이 나가지 않았음) → 다섯째에 0.5초 뒤 터짐
        for (int q = 0; q < 4; q++) steps.add(new Step(24, () -> RpgCombat.fireRanged(sp, sp.getMainHandItem(), w, z.get(0))));
        steps.add(new Step(24, () -> {
            RpgCombat.forceCrit = null;
            h.assertTrue(mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)) == 0, "five swords burst: " + mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)));
            h.assertTrue(near(TestDummies.dealt(z.get(1)), basic[0] * j.trait().def().num("burst")), "burst hits the neighbour (basic × 1): "
                    + TestDummies.dealt(z.get(1)) + " vs " + basic[0]);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), basic[0] * 6), "target: five shots + burst: " + TestDummies.dealt(z.get(0)) + " vs " + basic[0] * 6);
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 4));
            h.assertTrue(JobSkills.press(sp, 0), "팬텀 볼리 cast");
        }));
        steps.add(new Step(18, () -> {
            double want = expected(sp, j, j.skill(0), 7);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "팬텀 볼리 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)) == 3, "three swords lodged: " + mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)));
            // 직업 스킬은 넷까지만 꽂음 (다섯째 · 터짐은 활 평타로)
            mmorpg.fabric.job.PhantomArcher.lodge(sp, j, z.get(0), 3, sp.getEyePosition());
            h.assertTrue(mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)) == 4, "skills stop at four: " + mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)));
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 4));
            h.assertTrue(JobSkills.press(sp, 1), "크로스 팽 cast");
        }));
        // 크로스 팽: 뒤로 물러남 · 교차 (2.8) 는 꼭 · 돌아오는 칼 (1.4) 은 길 위면
        steps.add(new Step(26, () -> {
            double cross = expected(sp, j, j.skill(1), 2.8);
            double all = expected(sp, j, j.skill(1), 4.2);
            double d = TestDummies.dealt(z.get(0));
            h.assertTrue(d >= cross * 0.99 && d <= all * 1.01, "크로스 팽 " + d + " in [" + cross + ", " + all + "]");
            Vec3 start = h.absoluteVec(new Vec3(1.5, 2, 1.5));
            // 시험 자리 뒤는 1칸 남짓에서 막힘 (barrier 벽 — CI 43620184906: 0.9칸) — 막힌 데까지 물러났는지만
            h.assertTrue(sp.position().distanceTo(start) >= 0.5, "leapt back: " + sp.position().distanceTo(start));
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 5));
            h.assertTrue(JobSkills.press(sp, 2), "애로우 레인 cast");
        }));
        // 블레이드 레인: 2.0 × 5 + 2.6 (물결마다 꽂혀 다섯째 물결 뒤 환영 무기도 터짐 — 더 들어감)
        steps.add(new Step(64, () -> {
            double want = expected(sp, j, j.skill(2), 12.6);
            h.assertTrue(TestDummies.dealt(z.get(0)) >= want * 0.999, "애로우 레인 " + TestDummies.dealt(z.get(0)) + " ≥ " + want);
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 6));
            h.assertTrue(JobSkills.press(sp, 3), "팬텀 버스트 cast");
        }));
        // 팬텀 버스트: 꽂힘 5.6 + 터짐 11.2 (꽂힌 칼 하나 +10%) → 꽂힌 칼 없음
        steps.add(new Step(40, () -> {
            double want = expected(sp, j, j.skill(3), 5.6) + expected(sp, j, j.skill(3), 11.2 * 1.1);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "팬텀 버스트 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)) == 0, "lodged swords detonated");
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 6));
            h.assertTrue(JobSkills.press(sp, 4), "애로우 생추어리 cast");
        }));
        steps.add(new Step(104, () -> {
            double want = expected(sp, j, j.skill(4), 56);
            h.assertTrue(TestDummies.dealt(z.get(0)) >= want * 0.999, "애로우 생추어리 " + TestDummies.dealt(z.get(0)) + " ≥ " + want);
        }));
        chain(h, steps, 0, () -> {
            RpgCombat.forceCrit = null;
            cleanup(sp);
            mmorpg.fabric.job.PhantomArcher.testReset(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 0.29.0 암살자

    /** 과녁의 몸이 향한 쪽 (yaw — 0 = 남쪽) 을 정함 */
    static void face(Husk z, float yaw) {
        z.setYRot(yaw);
        z.setYHeadRot(yaw);
        z.setYBodyRot(yaw);
    }

    /**
     * 암살자: 표식 (단검 평타 +1 · 등 뒤 치명타 +25%p) → 낙화 (표식 5 → 0.5 + 0.85 × 5) · 잔영 (분신이 닿으면 터짐 2.85) · 요르문간드의 독니 (0.50.0 — S 자로 지나가며
     * 벰 4.55 · 표식 +2 → 독 1 × 4) · 암영
     * (투명 · 첫 단검 평타 치명타 확정 × 2.5 · 풀리면 이동 +30% / 직업 스킬 첫 타 × 2.5) · 흑야 (3 × 6 + 20)
     */
    @GameTest(environment = ENV_AS, maxTicks = 460)
    public void assassinSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = jobPlayer(h, "assassin", Map.of("dex", 50), 40);
        Weapon w = Weapons.weaponFrom("dagger", 0, "common");
        hold(sp, w);
        Jobs.Job j = Jobs.job("assassin");
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 2)));
        List<Step> steps = new ArrayList<>();
        double[] want0 = {0, 0};
        // 표식: 단검 평타 +1 · 등 뒤 (과녁이 남쪽을 봄 — 나는 북쪽) 면 치명타 +25%p
        steps.add(new Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            double base = basic(sp, w);
            sp.attack(z.get(0));
            h.assertTrue(near(TestDummies.dealt(z.get(0)), base), "dagger basic " + TestDummies.dealt(z.get(0)) + " vs " + base);
            h.assertTrue(JobTraits3.marks(sp, z.get(0)) == 1, "dagger hit → 1 mark: " + JobTraits3.marks(sp, z.get(0)));
            face(z.get(0), 180F);
            double c0 = RpgCombat.critChanceOf(sp, w, z.get(0));
            face(z.get(0), 0F);
            double c1 = RpgCombat.critChanceOf(sp, w, z.get(0));
            h.assertTrue(Math.abs(c1 - c0 - 0.25) < 1e-9 && JobTraits3.behind(sp, z.get(0), 120), "back crit +0.25: " + c0 + " -> " + c1);
        }));
        // 낙화: 표식 5 → 4.75 (숫자 여섯 줄), 표식이 사라짐
        steps.add(new Step(12, () -> {
            RpgCombat.forceCrit = null;
            z.get(0).discard();
            z.set(0, dummy(h, 2));
            JobTraits3.setMarks(sp, z.get(0), 5);
            h.assertTrue(JobSkills.press(sp, 0), "낙화 cast");
            h.assertTrue(JobTraits3.marks(sp, z.get(0)) == 0, "marks used");
        }));
        steps.add(new Step(14, () -> {
            double want = expected(sp, j, j.skill(0), 4.75);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "낙화 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(ruleNumber(h, z.get(0), j), "rule-colored job number (white · yellow · element)");
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 1.2));
            want0[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "잔영 cast");
        }));
        // 잔영: 앞으로 옮겨 감 · 원래 자리 분신에 닿은 과녁 → 터짐 2.85 (지속 보정 short)
        steps.add(new Step(10, () -> {
            double want = expected(sp, j, j.skill(1), 2.85);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "잔영 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.position().z - want0[0] > 4, "teleported ahead: " + (sp.position().z - want0[0]));
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 3));
            want0[1] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 2), "요르문간드의 독니 cast");
        }));
        // 요르문간드의 독니: 지나가며 한 번 벰 (표식 +2) → 0.5초마다 독 넷
        steps.add(new Step(9, () -> {
            double cut = expected(sp, j, j.skill(2), 4.55);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), cut), "독니 cut " + TestDummies.dealt(z.get(0)) + " vs " + cut);
            h.assertTrue(JobTraits3.marks(sp, z.get(0)) == 2, "독니 marks +2: " + JobTraits3.marks(sp, z.get(0)));
            h.assertTrue(sp.position().z - want0[1] > 3, "slithered past the target: " + (sp.position().z - want0[1]));
        }));
        steps.add(new Step(43, () -> {
            double want = expected(sp, j, j.skill(2), 8.55);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "요르문간드의 독니 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2));
            h.assertTrue(JobSkills.press(sp, 3), "암영 cast");
            h.assertTrue(JobTraits3.veilOn(sp) && JobTraits.stanceOn(sp, "assassin_veil") && sp.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY),
                    "veil: stealth stance, invisible");
        }));
        // 암영 중 첫 단검 평타: 치명타 확정 × 2.5 → 풀림 · 이동 +30%
        steps.add(new Step(4, () -> {
            double base = basic(sp, w);
            sp.attack(z.get(0));
            double want = base * 2.5 * RpgCombat.critMultOf(sp, w);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "veil first hit " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(!JobTraits3.veilOn(sp) && !JobTraits.stanceOn(sp, "assassin_veil") && !sp.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY),
                    "attack breaks the veil");
            h.assertTrue(Math.abs(JobTraits3.speedBonus(sp, false) - 0.3) < 1e-9, "speed +30% after veil: " + JobTraits3.speedBonus(sp, false));
        }));
        // 암영 중 직업 스킬: 첫 타 × 2.5 (낙화 — 표식 0 → 0.5)
        steps.add(new Step(4, () -> {
            z.get(0).discard();
            z.set(0, dummy(h, 2));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 3) && JobTraits3.veilOn(sp), "암영 again");
            h.assertTrue(JobSkills.press(sp, 0), "낙화 from stealth");
            h.assertTrue(!JobTraits3.veilOn(sp), "job skill breaks the veil");
        }));
        steps.add(new Step(6, () -> {
            double want = expected(sp, j, j.skill(0), 0.5 * 2.5);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "낙화 from stealth × 2.5 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 3));
            h.assertTrue(JobSkills.press(sp, 4), "흑야 cast");
        }));
        steps.add(new Step(60, () -> {
            double want = expected(sp, j, j.skill(4), 38);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "흑야 " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        chain(h, steps, 0, () -> {
            cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 0.29.0 창술사

    /**
     * 창술사: 창끝 (사거리 끝 1칸 안 평타 +15% · 기세 → 다음 직업 스킬 +10%) → 삼연창 (2 + 2 + 3.25) · 장대 도약 (4.35) · 선회창 (6.525 × 2) · 창벽 (0.5초마다 1.1 ·
     * 정면 −30%) · 흐레스벨그의 발톱 (1.75 × 4 × 4 + 30 — 그 자리에서 찌르기 폭풍 → 뒤로 뛰었다가 과녁 앞까지 돌진해 꿰뚫음)
     */
    @GameTest(environment = ENV_LA, maxTicks = 440)
    public void lancerSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = jobPlayer(h, "lancer", Map.of("str", 50, "dex", 20), 40);
        Weapon w = Weapons.weaponFrom("lance", 0, "common");
        hold(sp, w);
        Jobs.Job j = Jobs.job("lancer");
        List<Husk> z = new ArrayList<>();
        List<Step> steps = new ArrayList<>();
        double[] mark = {0};
        // 창끝: 사거리 끝 (몸 상자까지 사거리 − 0.8 — 끝 1칸 안) 은 평타 × 1.15, 가까우면 그대로
        steps.add(new Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            double r = sp.entityInteractionRange();
            z.add(dummy(h, Math.min(6.2, r - 0.5)));
            h.assertTrue(JobTraits3.edgeHit(sp, z.get(0), 1.0), "edge distance (reach " + r + ")");
            double base = basic(sp, w);
            sp.attack(z.get(0));
            h.assertTrue(near(TestDummies.dealt(z.get(0)), base * 1.15), "edge +15% " + TestDummies.dealt(z.get(0)) + " vs " + base * 1.15);
        }));
        steps.add(new Step(14, () -> {
            z.get(0).discard();
            z.set(0, dummy(h, 2));
            h.assertFalse(JobTraits3.edgeHit(sp, z.get(0), 1.0), "near is not the edge");
            double base = basic(sp, w);
            sp.attack(z.get(0));
            h.assertTrue(near(TestDummies.dealt(z.get(0)), base), "near basic " + TestDummies.dealt(z.get(0)) + " vs " + base);
            RpgCombat.forceCrit = null;
            // 기세 → 삼연창 +10%
            z.get(0).discard();
            z.set(0, dummy(h, 3));
            JobTraits3.setMomentum(sp, true);
            h.assertTrue(JobSkills.press(sp, 0), "삼연창 cast");
            h.assertFalse(JobTraits3.momentum(sp), "momentum used");
        }));
        steps.add(new Step(16, () -> {
            double want = expected(sp, j, j.skill(0), 7.25) * 1.1;
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "삼연창 (기세 +10%) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(ruleNumber(h, z.get(0), j), "rule-colored job number (white · yellow · element)");
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 5));
            mark[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "장대 도약 cast");
        }));
        // 장대 도약: 앞으로 뛰어 넘어 내려찍음 4.35
        steps.add(new Step(16, () -> {
            double want = expected(sp, j, j.skill(1), 4.35);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "장대 도약 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.position().z - mark[0] > 4, "vaulted ahead: " + (sp.position().z - mark[0]));
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2));
            h.assertTrue(JobSkills.press(sp, 2), "선회창 cast");
        }));
        // 선회창: 6.525 × 2 (한방 — t 10)
        steps.add(new Step(16, () -> {
            double want = expected(sp, j, j.skill(2), 13.05);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "선회창 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2));
            z.add(dummy(h, -1));
            h.assertTrue(JobSkills.press(sp, 3), "창벽 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "lancer_wall") && sp.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "wall stance, slowed");
            double front = mmorpg.fabric.RpgHealth.sourceReduce.applyAsDouble(sp, sp.damageSources().mobAttack(z.get(0)));
            double back = mmorpg.fabric.RpgHealth.sourceReduce.applyAsDouble(sp, sp.damageSources().mobAttack(z.get(1)));
            h.assertTrue(Math.abs(front - 0.3) < 1e-9 && back == 0, "front −30%, back none: " + front + " / " + back);
        }));
        // 창벽: 10 · 20틱에 자동 찌르기 (1.1 × 2) — 뒤의 과녁은 맞지 않음
        steps.add(new Step(25, () -> {
            double want = expected(sp, j, j.skill(3), 2.2);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "창벽 2 thrusts " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(TestDummies.dealt(z.get(1)) == 0, "behind not thrust");
            JobSystem.setJob(sp, "lancer"); // 태세 · 재사용 대기 지움 (남은 찌르기는 멈춤)
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 5));
            mark[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 4), "흐레스벨그의 발톱 cast");
        }));
        // 흐레스벨그의 발톱: 찌르기 폭풍 동안 그 자리에 버팀 → 뒤로 뛰었다가 과녁 1.7칸 앞 (몸 가장자리 기준) 까지 돌진 (50틱에 꿰뚫음)
        steps.add(new Step(30, () -> {
            double moved = Math.abs(sp.position().z - mark[0]);
            h.assertTrue(moved < 0.3, "흐레스벨그의 발톱 held in place during the storm: " + moved);
        }));
        steps.add(new Step(22, () -> {
            double moved = sp.position().z - mark[0];
            h.assertTrue(moved > 2 && moved < 4.2, "흐레스벨그의 발톱 charged to the target: " + moved);
        }));
        steps.add(new Step(28, () -> {
            double want = expected(sp, j, j.skill(4), 58);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "흐레스벨그의 발톱 " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        chain(h, steps, 0, () -> {
            cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 0.29.0 사신

    /**
     * 사신: 혼 (낫 평타 +1 · 하나당 이동 +1%) → 갈퀴 베기 (3.125 × 2 · 혼 +2) · 망령 걸음 (받는 피해 없음 · 지나가며 3.75) · 혼백 폭발 (혼 8 → 8 × 1.4) · 사신 현신
     * (넓게 베기 5칸 · 60%) · 황천문 (3 × 6 + 32 — 장판)
     */
    @GameTest(environment = ENV_RE, maxTicks = 460)
    public void reaperSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = jobPlayer(h, "reaper", Map.of("dex", 50, "int", 20), 40);
        Weapon w = Weapons.weaponFrom("scythe", 0, "common");
        hold(sp, w);
        Jobs.Job j = Jobs.job("reaper");
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 2)));
        List<Step> steps = new ArrayList<>();
        double[] mark = {0, 0};
        steps.add(new Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            JobTraits3.setSouls(sp, 0);
            double base = basic(sp, w);
            sp.attack(z.get(0));
            h.assertTrue(near(TestDummies.dealt(z.get(0)), base), "scythe basic " + TestDummies.dealt(z.get(0)) + " vs " + base);
            h.assertTrue(JobTraits3.souls(sp) == 1, "scythe hit → 1 soul: " + JobTraits3.souls(sp));
            JobTraits3.setSouls(sp, 10);
            h.assertTrue(Math.abs(JobTraits3.speedBonus(sp, true) - 0.1) < 1e-9, "10 souls → speed +10%: " + JobTraits3.speedBonus(sp, true));
            RpgCombat.forceCrit = null;
            JobTraits3.setSouls(sp, 0);
            z.get(0).discard();
            z.set(0, dummy(h, 2.5));
            h.assertTrue(JobSkills.press(sp, 0), "갈퀴 베기 cast");
        }));
        // 갈퀴 베기: 3.125 × 2 · 혼 +2
        steps.add(new Step(16, () -> {
            double want = expected(sp, j, j.skill(0), 6.25);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "갈퀴 베기 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits3.souls(sp) == 2, "two hits → 2 souls: " + JobTraits3.souls(sp));
            h.assertTrue(ruleNumber(h, z.get(0), j), "rule-colored job number (white · yellow · element)");
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 3));
            mark[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "망령 걸음 cast");
            h.assertTrue(JobTraits3.ghost(sp) && mmorpg.fabric.RpgHealth.sourceReduce.applyAsDouble(sp, sp.damageSources().mobAttack(z.get(0))) == 1,
                    "wraith: no damage taken");
        }));
        // 망령 걸음: 지나가며 3.75 · 앞으로
        steps.add(new Step(12, () -> {
            double want = expected(sp, j, j.skill(1), 3.75);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "망령 걸음 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.position().z - mark[0] > 4, "walked through: " + (sp.position().z - mark[0]));
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2));
            JobTraits3.setSouls(sp, 8);
            h.assertTrue(JobSkills.press(sp, 2), "혼백 폭발 cast");
            h.assertTrue(JobTraits3.souls(sp) == 0, "souls used");
        }));
        // 망자의 비명 (0.50.0 ← 혼백 폭발): 영혼 8 → 8 × 1.4 — 떠올랐다 내려찍는 틱 (slamAt 9) 에 터짐
        steps.add(new Step(14, () -> {
            double want = expected(sp, j, j.skill(2), 8 * 1.4);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "망자의 비명 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2));
            z.add(dummy(h, 5.0)); // 2026-11-27 평타 범위 × 1.35: 보통 낫 3.05 × 1.35 = 4.12칸 (+ 몸 반폭 0.3) 밖, 사신 현신 6.75칸 안
            RpgCombat.forceCrit = false;
            sp.attack(z.get(0));
            h.assertTrue(TestDummies.dealt(z.get(1)) == 0, "no avatar: 5 blocks is outside the 4.12-block scythe area");
        }));
        // 사신 현신: 낫 범위 6.75칸 (0.39.0 — 참격 범위 피해라 100%, 1틱 뒤 · 2026-11-27 5 → 6.75)
        double[] avatarMain = new double[1];
        steps.add(new Step(14, () -> {
            h.assertTrue(JobSkills.press(sp, 3), "사신 현신 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "reaper_avatar"), "avatar stance");
            mark[1] = TestDummies.dealt(z.get(0));
            sp.attack(z.get(0));
            avatarMain[0] = TestDummies.dealt(z.get(0)) - mark[1];
            h.assertTrue(avatarMain[0] > 0, "avatar main hit " + avatarMain[0]);
        }));
        steps.add(new Step(2, () -> {
            double main = avatarMain[0];
            double far = TestDummies.dealt(z.get(1));
            double cm = RpgCombat.critMultOf(sp, w); // 함께 도는 시험이 forceCrit 를 풀 수 있어 치명타 차이는 둘 다 맞는 것으로 (3판: + 민첩 치명타 피해)
            h.assertTrue(near(far, main) || near(far, main * cm) || near(far * cm, main), "avatar area 100% at 5 blocks: " + far + " vs " + main);
            RpgCombat.forceCrit = null;
            JobSystem.setJob(sp, "reaper");
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 5));
            h.assertTrue(JobSkills.press(sp, 4), "황천문 cast");
        }));
        steps.add(new Step(90, () -> {
            double want = expected(sp, j, j.skill(4), 50);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "황천문 " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        chain(h, steps, 0, () -> {
            cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }
    // ------------------------------------------------------------ 0.30.0 도구

    /** 시험 플레이어 sp 의 지금 자리에서 (dx, dz) 칸에 선 아군 (시험 플레이어 — 끝나면 bye 로 지움) */
    static ServerPlayer allyAt(GameTestHelper h, ServerPlayer sp, double dx, double dz) {
        ServerPlayer o = RpgGearTests.player(h);
        o.snapTo(sp.getX() + dx, sp.getY(), sp.getZ() + dz, 180F, 0F);
        mmorpg.fabric.party.Parties.testJoin(sp, o); // 2026-12-03 회복 · 버프는 파티원에게만 — 시험의 아군은 sp 의 파티원
        return o;
    }

    /** 아군을 (sp 기준 dx, dz) 로 옮김 */
    static void moveAlly(ServerPlayer o, ServerPlayer sp, double dx, double dz) {
        o.snapTo(sp.getX() + dx, sp.getY(), sp.getZ() + dz, 180F, 0F);
    }

    static void bye(GameTestHelper h, ServerPlayer o) {
        if (o != null) h.getLevel().getServer().getPlayerList().remove(o);
    }

    /** 시험 자리 기준 (dx, dz) 칸의 과녁 */
    static Husk dummyAt(GameTestHelper h, double dx, double dz) {
        return TestDummies.make(h.spawnWithNoFreeWill(EntityTypes.HUSK, (float) (1.5 + dx), 2F, (float) (1.5 + dz)));
    }

    static boolean close(double a, double b, double eps) {
        return Math.abs(a - b) <= eps;
    }

    // ------------------------------------------------------------ 0.30.0 성기사

    /**
     * 2026-12-25 팔라딘 (성뢰 심판관 — 사용자 "팔라딘 게존 스킬셋도 비꿀거임"): 심판 (망치 평타 +1 · 다섯이면 낙뢰 — 위력 × 1 · 기절 · 「심판의 힘」 · 0) · 오라 없음 →
     * 썬더 콤보 (1.5 + 1.5 + 2.5 · 심판의 힘 +20% 를 씀 · 심판 +3) · 라이트닝 러시 (5칸 앞 과녁 — 부딪힘 1.3 → 14 에 내려찍기 2.0) · 썬더 크로스 (찍기 3.3 → 균열의
     * 성뢰 6.6 · 심판 +2) · 크루세이드 (망치 평타 + 벼락 50% · 심판 +2 · 흡혈) · 성뢰의 십자가 (4 × 4 → 62 에 터짐 28 · 기절)
     */
    @GameTest(environment = ENV_PA, maxTicks = 460)
    public void paladinSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = jobPlayer(h, "paladin", Map.of("vit", 50, "str", 20), 40);
        Weapon w = Weapons.weaponFrom("hammer", 0, "common");
        hold(sp, w);
        Jobs.Job j = Jobs.job("paladin");
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 2)));
        List<Step> steps = new ArrayList<>();
        double[] mark = {0, 0};
        steps.add(new Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            sp.attack(z.get(0));
            h.assertTrue(JobTraits4.judges(sp, z.get(0)) == 1, "hammer hit → 1 judgement: " + JobTraits4.judges(sp, z.get(0)));
            h.assertTrue(JobTraits4.auraFor(sp) == 0, "2026-12-25 no aura (brawler)");
            JobTraits4.setJudges(sp, z.get(0), 4);
        }));
        steps.add(new Step(14, () -> {
            mark[0] = TestDummies.dealt(z.get(0));
            sp.attack(z.get(0));
            h.assertTrue(JobTraits4.judges(sp, z.get(0)) == 0 && z.get(0).hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS),
                    "5th judgement → verdict (stunned), back to 0: " + JobTraits4.judges(sp, z.get(0)));
            h.assertTrue(JobTraits4.empowered(sp), "verdict → 심판의 힘");
            mark[1] = TestDummies.dealt(z.get(0));
        }));
        // 낙뢰: 방금 맞은 적의 무적 시간이 끝나면 위력 × 1 (마법)
        steps.add(new Step(12, () -> {
            double bolt = TestDummies.dealt(z.get(0)) - mark[1];
            double want = raw(sp, j, 1.0);
            h.assertTrue(near(bolt, want), "verdict bolt power × 1: " + bolt + " vs " + want);
            RpgCombat.forceCrit = null;
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2.5));
            h.assertTrue(JobSkills.press(sp, 0), "썬더 콤보 cast");
            h.assertTrue(!JobTraits4.empowered(sp), "썬더 콤보 used 심판의 힘");
        }));
        // 썬더 콤보: 3 · 14 · 25 에 1.5 · 1.5 · 2.5 (× 심판의 힘 1.2) · 맞을 때마다 심판 +1
        steps.add(new Step(27, () -> {
            double want = expected(sp, j, j.skill(0), 5.5) * (1 + j.trait().def().num("empower"));
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "썬더 콤보 (+20%) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits4.judges(sp, z.get(0)) == 3, "combo → 3 judgements: " + JobTraits4.judges(sp, z.get(0)));
            h.assertTrue(ruleNumber(h, z.get(0), j), "rule-colored job number (white · yellow · element)");
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 5));
            mark[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "라이트닝 러시 cast");
        }));
        // 라이트닝 러시: 내달려 부딪힘 1.3 → 14 에 뛰어올라 내려찍기 2.0
        steps.add(new Step(5, () -> {
            double want = expected(sp, j, j.skill(1), 1.3);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "라이트닝 러시 부딪힘 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.position().z - mark[0] > 1.5, "rushed ahead: " + (sp.position().z - mark[0]));
        }));
        steps.add(new Step(12, () -> {
            double want = expected(sp, j, j.skill(1), 3.3);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "라이트닝 러시 (1.3 + 2.0) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits4.judges(sp, z.get(0)) == 2, "rush → 2 judgements: " + JobTraits4.judges(sp, z.get(0)));
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2.5));
            h.assertTrue(JobSkills.press(sp, 2), "썬더 크로스 cast");
        }));
        // 썬더 크로스: 6 에 찍기 3.3 → 18 에 균열의 성뢰 6.6 (지속 보정 short) · 맞을 때마다 심판 +1
        steps.add(new Step(10, () -> {
            double want = expected(sp, j, j.skill(2), 3.3);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "썬더 크로스 찍기 " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        steps.add(new Step(11, () -> {
            double want = expected(sp, j, j.skill(2), 9.9);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "썬더 크로스 (3.3 + 6.6) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits4.judges(sp, z.get(0)) == 2, "cross → 2 judgements: " + JobTraits4.judges(sp, z.get(0)));
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2));
            h.assertTrue(JobSkills.press(sp, 3), "크루세이드 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "paladin_oath") && RpgCombat.isSteadfast(sp), "crusade: stance · steadfast");
        }));
        // 크루세이드: 망치 평타 = 평타 + 그 평타의 50% (하늘의 벼락) · 심판 +2 · 준 피해 5% 흡혈 (2026-12-26 — 1초에 최대 체력 3% 까지 · 전 10%)
        steps.add(new Step(4, () -> {
            RpgCombat.forceCrit = false;
            sp.setHealth(sp.getMaxHealth() * 0.5F);
            mark[1] = sp.getHealth();
            mmorpg.fabric.job.JobLeech.testClear(sp);
            double want = basic(sp, w) * (1 + j.skill(3).num("bolt", 0));
            sp.attack(z.get(0));
            double got = TestDummies.dealt(z.get(0));
            h.assertTrue(near(got, want), "crusade basic + bolt 50%: " + got + " vs " + want);
            h.assertTrue(JobTraits4.judges(sp, z.get(0)) == 2, "crusade basic → 2 judgements: " + JobTraits4.judges(sp, z.get(0)));
            double leech = Math.min(got * j.skill(3).num("steal", 0), RpgHealth.maxOf(sp) * mmorpg.fabric.job.JobLeech.cap());
            h.assertTrue(Math.abs(j.skill(3).num("steal", 0) - 0.05) < 1e-9 && Math.abs(sp.getHealth() - mark[1] - leech) < 0.02 + leech * 0.01,
                    "crusade lifesteal 5% (cap 3%/s): " + (sp.getHealth() - mark[1]) + " vs " + leech + " of " + got);
            RpgCombat.forceCrit = null;
            JobSystem.setJob(sp, "paladin");
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 3));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 4), "성뢰의 십자가 cast");
        }));
        // 성뢰의 십자가: 22 · 32 · 42 · 52 에 4 (지속 보정 long — 앞 3칸 둘레 8칸) → 62 에 터짐 28 · 기절
        steps.add(new Step(54, () -> {
            double want = expected(sp, j, j.skill(4), 16);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "성뢰의 십자가 번개 4 × 4 " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        steps.add(new Step(10, () -> {
            double want = expected(sp, j, j.skill(4), 44);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "성뢰의 십자가 (16 + 28) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(z.get(0).hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "the blast stuns");
        }));
        chain(h, steps, 0, () -> {
            cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    /** 위력 P × 배율 × 스탯 트리 공격력 × 가하는 피해 (직업 스킬 배율 없이 — 특성 피해) */
    static double raw(ServerPlayer sp, Jobs.Job j, double mult) {
        return JobSystem.power(sp, j) * mult * StatTrees.atkMult(sp) * RpgCombat.dealtMult.applyAsDouble(sp);
    }

    // ------------------------------------------------------------ 2026-12-27 세인트 — 빛의 성녀 (배틀 힐러 · 같은 날 1차 사제에서 옮김)

    /**
     * 2026-12-27 빛의 성녀 — 2차 세인트 배틀 힐러 (사용자 "세인트랑 사제 1차 리메이크" · "사제랑 각성 둘다 마력챔 … 평타는 중거리" · "1차를 꽃의 성녀로 하고 2차를
     * 빛의 성녀로"): 홀 평타 = 빛 탄 (같은 틱에는 근접 피해 없음 · 1틱 뒤 쏨 →
     * 닿으면 평타 한 번 · 은총 1% · 홀 흡혈 없음) · 홀리 스마이트 (1.2 + 2.8 · 은총 6% · 신앙 +1) · 세라핌 차지 (7칸 · 지나간 아군 · 나 보호막 12% · 길 위 적 2.4) ·
     * 디바인 서클 (0.6 × 8 + 2.4 · 원 안 아군 1.5% × 8) · 축복 (신앙 5 → 아군 모두 · 주는 피해 +5%) · 배틀 프레이어 (빛의 창 셋 · 평타 +40% · 세 번째마다 빛 기둥 100%)
     * · 아크엔젤 디센트 (쓰러지지 않음 · 정화 · 2.5 × 8 + 12 · 아군 25%) · 워록은 홀 평타 없음
     */
    @GameTest(environment = ENV_PR, maxTicks = 700)
    public void saintLightSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = jobPlayer(h, "saint", Map.of("int", 50, "vit", 20), 50);
        Weapon w = Weapons.weaponFrom("scepter", 0, "common");
        hold(sp, w);
        Jobs.Job j = Jobs.job("saint");
        mmorpg.fabric.job.PriestLine.holdBlooms(sp, true); // 성흔은 끝에서 따로 (다섯이 모여도 이 동안은 터지지 않음 — 스킬 피해 셈에 섞이지 않게)
        List<Husk> z = new ArrayList<>();
        List<Step> steps = new ArrayList<>();
        ServerPlayer[] ally = {null};
        double[] mark = {0, 0, 0};
        // 빛 탄: 같은 틱에는 피해 없음 (근접 아님) → 1틱 뒤 쏨 · 3칸이면 2틱에 닿음 — 평타 한 번 · 은총 1% (가장 다친 아군) · 홀 흡혈 없음
        steps.add(new Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            z.add(dummy(h, 3));
            ally[0] = allyAt(h, sp, 2, 0);
            ally[0].setHealth(ally[0].getMaxHealth() * 0.5F);
            mark[0] = ally[0].getHealth();
            sp.setHealth(sp.getMaxHealth() * 0.8F); // 가장 다친 이 = 아군 (CI 52057917000: 둘 다 50% 면 은총이 나에게 갔음)
            mark[1] = sp.getHealth();
            h.assertTrue(RpgCombat.basicKindOf(sp, w) == RpgCombat.BASIC_CAST, "saint scepter basic = cast");
            // 홀의 무기 마력 (마법 평타에만 — 장비를 다시 셀 때 들어감): 처음 틱에는 아직 없음 (CI 52055367621 — 빛 탄이 무기 마력 없이 3.3 vs 7.722)
            mmorpg.fabric.gear.ArmorSystem.refresh(sp);
            sp.attack(z.get(0));
            h.assertTrue(TestDummies.dealt(z.get(0)) == 0, "no melee hit on the attack tick: " + TestDummies.dealt(z.get(0)));
        }));
        steps.add(new Step(8, () -> {
            double want = basic(sp, w) * RpgCombat.basicMult.applyAsDouble(sp, w);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "light bolt = one basic " + TestDummies.dealt(z.get(0)) + " vs " + want);
            double got = ally[0].getHealth() - mark[0];
            h.assertTrue(close(got, RpgHealth.maxOf(ally[0]) * 0.01, 0.02), "basic grace 1% to the hurt ally: " + got);
            h.assertTrue(close(sp.getHealth(), mark[1], 1e-6), "no scepter lifesteal: " + (sp.getHealth() - mark[1]));
            RpgCombat.forceCrit = null;
            sp.setHealth(sp.getMaxHealth());
            ally[0].setHealth(ally[0].getMaxHealth() * 0.5F);
            mark[0] = ally[0].getHealth();
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 3));
            JobTraits4.setFaith(sp, 0);
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 0), "홀리 스마이트 cast");
        }));
        // 홀리 스마이트: 6틱 기둥 1.2 → 16틱 터짐 2.8 · 튄 빛 = 은총 6% · 신앙 +1
        steps.add(new Step(30, () -> {
            double want = expected(sp, j, j.skill(0), 4.0);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "홀리 스마이트 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(ruleNumber(h, z.get(0), j), "rule-colored job number (white · yellow · element)");
            double got = ally[0].getHealth() - mark[0];
            h.assertTrue(close(got, RpgHealth.maxOf(ally[0]) * 0.06, 0.03), "smite grace 6%: " + got);
            h.assertTrue(JobTraits4.faith(sp) == 1, "faith 1: " + JobTraits4.faith(sp));
            // 세라핌 차지: 앞으로 7칸 · 지나간 아군 · 나 보호막 12% · 길 위 과녁 2.4
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 3));
            moveAlly(ally[0], sp, 1.0, 4);
            ally[0].setHealth(ally[0].getMaxHealth() * 0.5F);
            mark[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "세라핌 차지 cast");
        }));
        steps.add(new Step(12, () -> {
            h.assertTrue(sp.position().z - mark[0] > 3.5, "flew ahead: " + (sp.position().z - mark[0]));
            h.assertTrue(close(RpgHealth.shieldOf(ally[0]), RpgHealth.maxOf(ally[0]) * 0.12, 1e-6) && close(RpgHealth.shieldOf(sp), RpgHealth.maxOf(sp) * 0.12, 1e-6),
                    "shield 12%: " + RpgHealth.shieldOf(ally[0]) + " / " + RpgHealth.shieldOf(sp));
            double want = expected(sp, j, j.skill(1), 2.4);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "세라핌 차지 path " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits4.faith(sp) == 2, "faith 2: " + JobTraits4.faith(sp));
            // 디바인 서클: 과녁 발밑 6칸 원 · 원 안 아군 0.5초마다 1.5%
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 3));
            moveAlly(ally[0], sp, 1.5, 2);
            ally[0].setHealth(ally[0].getMaxHealth() * 0.3F);
            mark[0] = ally[0].getHealth();
            h.assertTrue(JobSkills.press(sp, 2), "디바인 서클 cast");
        }));
        steps.add(new Step(96, () -> {
            double want = expected(sp, j, j.skill(2), 7.2);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "디바인 서클 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(ally[0].getHealth() - mark[0] >= RpgHealth.maxOf(ally[0]) * 0.12 - 0.01, "circle healed the ally ≥ 12%: " + (ally[0].getHealth() - mark[0]));
            h.assertTrue(JobTraits4.faith(sp) == 3, "faith 3: " + JobTraits4.faith(sp));
            // 축복: 신앙 5 에서 쓴 공격 스킬 — 은총이 아군 모두 · 주는 피해 +5% · 신앙을 씀 (그 스킬이 맞혀 다시 1)
            JobTraits4.setFaith(sp, 5);
            JobSkills.resetCooldowns(sp);
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 3));
            h.assertTrue(JobSkills.press(sp, 0), "blessed smite cast");
            h.assertTrue(JobTraits4.faith(sp) == 0, "bless uses all faith: " + JobTraits4.faith(sp));
        }));
        steps.add(new Step(24, () -> {
            h.assertTrue(mmorpg.fabric.job.PriestLine.blessed(sp) && mmorpg.fabric.job.PriestLine.blessed(ally[0]), "blessed: me and the ally");
            h.assertTrue(JobTraits4.faith(sp) == 1, "faith 1 again: " + JobTraits4.faith(sp));
            // 배틀 프레이어: 홀 평타가 빛의 창 셋 · +60%
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 3));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 3), "배틀 프레이어 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "saint_bond"), "prayer stance");
            RpgCombat.forceCrit = false;
            sp.attack(z.get(0));
        }));
        steps.add(new Step(10, () -> {
            double bm = RpgCombat.basicMult.applyAsDouble(sp, w);
            double one = basic(sp, w) * bm;
            double boost = j.skill("saint_bond").num("boost", 0); // 2026-12-27 잼: +40%
            h.assertTrue(bm >= 1 + boost - 1e-9 && near(TestDummies.dealt(z.get(0)), one), "prayer spear = basic × " + (1 + boost) + " " + TestDummies.dealt(z.get(0)) + " vs " + one + " (×" + bm + ")");
            mark[2] = TestDummies.dealt(z.get(0));
            sp.attack(z.get(0));
        }));
        steps.add(new Step(12, () -> sp.attack(z.get(0))));
        // 세 번째 평타: 맞은 적에게 작은 빛 기둥 (평타의 100% — 3틱 뒤 · 몹 무적 시간이 끝날 때까지 미뤄짐)
        steps.add(new Step(22, () -> {
            double one = basic(sp, w) * RpgCombat.basicMult.applyAsDouble(sp, w);
            double want = one * 3 + one * j.skill("saint_bond").num("pillar", 1); // 2026-12-27 잼: 기둥 100%
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "three spears + pillar " + TestDummies.dealt(z.get(0)) + " vs " + want);
            RpgCombat.forceCrit = null;
            JobTraits.testEndStance(sp);
            // 아크엔젤 디센트: 쓰러지지 않음 · 정화 → 2.5 × 8 + 12 · 아군 25%
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 3));
            JobTraits4.setFaith(sp, 0);
            // 앞 단계 (축복 스마이트) 의 축복 5초를 걷음 (CI 52058953516: 창 비 첫 세 번만 +5% — 2008.4 vs 1985.1)
            mmorpg.fabric.job.PriestLine.testUnbless(sp);
            mmorpg.fabric.job.PriestLine.testUnbless(ally[0]);
            moveAlly(ally[0], sp, 2, 1);
            ally[0].setHealth(ally[0].getMaxHealth() * 0.5F);
            mark[0] = ally[0].getHealth();
            ally[0].addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200, 0));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 4), "아크엔젤 디센트 cast");
        }));
        steps.add(new Step(16, () -> {
            h.assertTrue(!ally[0].hasEffect(net.minecraft.world.effect.MobEffects.POISON), "descent cleanses");
            h.assertTrue(JobTraits4.dawnOn(ally[0]) && JobTraits4.dawnOn(sp), "undying on the ally and me");
            float hp = ally[0].getHealth();
            float next = RpgHealth.onLoss(ally[0], ally[0].damageSources().magic(), hp, hp - 10000F);
            h.assertTrue(close(next, Math.min(hp, 1F), 1e-6), "undying: a lethal hit leaves 1 HP (" + next + ")");
            ally[0].setHealth(ally[0].getMaxHealth() * 0.5F);
            mark[0] = ally[0].getHealth();
        }));
        steps.add(new Step(100, () -> {
            double want = expected(sp, j, j.skill(4), 32);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "아크엔젤 디센트 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(ally[0].getHealth() - mark[0] >= RpgHealth.maxOf(ally[0]) * 0.25 - 0.01, "descent heals ≥ 25%: " + (ally[0].getHealth() - mark[0]));
            // 성흔: 빛 탄 다섯 → 다섯째 낙인에 하늘에서 빛의 창 (위력 × 1.5 · 둘레 10칸 아군 3%)
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 3));
            mmorpg.fabric.job.PriestLine.holdBlooms(sp, false);
            ally[0].setHealth(ally[0].getMaxHealth() * 0.5F);
            mark[0] = ally[0].getHealth();
            mark[1] = TestDummies.dealt(z.get(0));
            sp.attack(z.get(0));
        }));
        for (int i = 0; i < 4; i++) steps.add(new Step(3, () -> sp.attack(z.get(0))));
        steps.add(new Step(10, () -> {
            double want = basic(sp, w) * RpgCombat.basicMult.applyAsDouble(sp, w) * 5 + raw(sp, j, 1.5);
            h.assertTrue(near(TestDummies.dealt(z.get(0)) - mark[1], want), "stigma: five bolts + light spear (power × 1.5) " + (TestDummies.dealt(z.get(0)) - mark[1]) + " vs "
                    + want);
            h.assertTrue(mmorpg.fabric.job.PriestLine.seeds(sp, z.get(0)) == 0, "stigma reset after the spear");
            h.assertTrue(ally[0].getHealth() - mark[0] >= RpgHealth.maxOf(ally[0]) * 0.03 - 0.02, "stigma heals allies 3%: " + (ally[0].getHealth() - mark[0]));
            // 워록: 홀 평타 없음 (같은 과녁 — 5틱 뒤에도 0)
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 3));
            JobSystem.setJob(sp, "warlock");
            h.assertTrue(RpgCombat.basicKindOf(sp, w) == RpgCombat.BASIC_NONE, "warlock scepter basic = none");
            sp.attack(z.get(0));
        }));
        steps.add(new Step(6, () -> {
            h.assertTrue(TestDummies.dealt(z.get(0)) == 0, "warlock: no scepter basic " + TestDummies.dealt(z.get(0)));
            JobSystem.setJob(sp, "saint");
        }));
        chain(h, steps, 0, () -> {
            RpgCombat.forceCrit = null;
            cleanup(sp);
            for (Husk x : z) x.discard();
            bye(h, ally[0]);
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 0.30.0 수호기사

    /**
     * 수호기사: 반격 (웅크려 막은 양 × 30% · 최대 체력 50% 까지 → 다음 공격 직업 스킬 첫 타에 더함) · 방패 치기 (4 + 반격 · 기절) · 철옹성 (막기 정면 100% · 옆 60%
     * · 이동 −40%) · 수호 돌입 (겨눈 아군에게 · 2.4 · 아군 피해의 40% 를 내가 × 0.7) · 방패 투척 (적마다 7.2) · 성채 (안의 아군 −35% → 32)
     */
    @GameTest(environment = ENV_GU, maxTicks = 460)
    public void guardianSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = jobPlayer(h, "guardian", Map.of("vit", 70), 40);
        Weapon w = Weapons.weaponFrom("shield", 0, "common");
        hold(sp, w);
        Jobs.Job j = Jobs.job("guardian");
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 2)));
        List<Step> steps = new ArrayList<>();
        ServerPlayer[] ally = {null};
        double[] mark = {0, 0};
        steps.add(new Step(1, () -> {
            home(h, sp);
            JobTraits4.setCounter(sp, 0);
            // 받은 피해 (RpgHealth.onLoss — 바닐라의 연속 피해 막기 · 접속 직후 무적 없이): 웅크려 앞에서
            float hp = sp.getHealth();
            sp.setShiftKeyDown(true);
            RpgHealth.onLoss(sp, sp.damageSources().mobAttack(z.get(0)), hp, hp - 10F);
            sp.setShiftKeyDown(false);
            double c = JobTraits4.counter(sp);
            h.assertTrue(c > 0 && c <= JobTraits4.counterCap(sp, j) + 1e-9, "blocked hit → counter " + c);
            JobTraits4.setCounter(sp, 1e9);
            h.assertTrue(close(JobTraits4.counter(sp), RpgHealth.maxOf(sp) * 0.5, 1e-6), "counter cap 50% max HP: " + JobTraits4.counter(sp));
            JobTraits4.setCounter(sp, 20);
            sp.setHealth(sp.getMaxHealth());
            h.assertTrue(JobSkills.press(sp, 0), "방패 치기 cast");
        }));
        // 방패 치기: 4 + 반격 20 (첫 타) · 기절
        steps.add(new Step(6, () -> {
            double want = expected(sp, j, j.skill(0), 4) + 20;
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "방패 치기 + 반격 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits4.counter(sp) == 0, "counter used");
            h.assertTrue(z.get(0).hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "bash stuns");
            h.assertTrue(ruleNumber(h, z.get(0), j), "rule-colored job number (white · yellow · element)");
            // 철옹성: 정면 100% · 옆 60% · 뒤 없음 · 이동 −40% · 밀려나지 않음
            h.assertTrue(JobSkills.press(sp, 3), "철옹성 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "guardian_bulwark") && close(JobTraits4.slowBonus(sp), -0.4, 1e-9) && RpgCombat.isSteadfast(sp),
                    "bulwark stance, −40% speed, steadfast");
            h.assertTrue(close(RpgCombat.blockMod.block(sp, w, 0.9), 1.0, 1e-9) && close(RpgCombat.blockMod.block(sp, w, 0.0), 0.6, 1e-9)
                    && RpgCombat.blockMod.block(sp, w, -0.8) == 0, "bulwark block: front 1.0 · side 0.6 · back 0");
            home(h, sp); // 0.50.0 방패 일격이 앞으로 1.5칸 내디딤 → 옆 과녁이 뒤쪽이 되지 않게 제자리로
            z.add(dummyAt(h, 2, 0));
            sp.setShiftKeyDown(true);
            double side = RpgCombat.shieldReduction(sp, sp.damageSources().mobAttack(z.get(1)));
            sp.setShiftKeyDown(false);
            h.assertTrue(side >= 0.6 - 1e-9 && side < 1, "side attack blocked 60%: " + side);
        }));
        // 수호 돌입: 겨눈 아군 (앞 5.5칸 — 바닥 8×8 안: 7칸은 시험 자리 둘레 barrier 벽 너머라 시선이 막혀 겨누지 못했음) 앞까지 → 둘레 2.5칸 적 2.4 → 아군이 받을 피해의 40% 를
        // 내가 × 0.7
        steps.add(new Step(4, () -> {
            JobSystem.setJob(sp, "guardian");
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            ally[0] = allyAt(h, sp, 0, 5.5);
            z.add(dummyAt(h, 1.3, 4.3));
            h.assertTrue(JobSkills.press(sp, 1), "수호 돌입 cast");
        }));
        steps.add(new Step(8, () -> {
            h.assertTrue(sp.distanceTo(ally[0]) < 2.5, "rushed to the ally: " + sp.distanceTo(ally[0]));
            double want = expected(sp, j, j.skill(1), 2.4);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "수호 돌입 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.getUUID().equals(JobTraits4.guardOf(ally[0])), "ally guarded (guard " + JobTraits4.guardOf(ally[0]) + ", me " + sp.position() + ", ally "
                    + ally[0].position() + ")");
            sp.setHealth(sp.getMaxHealth());
            ally[0].setHealth(ally[0].getMaxHealth());
            mark[0] = ally[0].getHealth();
            mark[1] = sp.getHealth();
            float next = RpgHealth.onLoss(ally[0], ally[0].damageSources().mobAttack(z.get(0)), (float) mark[0], (float) mark[0] - 10F);
            double lossA = mark[0] - next;
            double lossG = mark[1] - sp.getHealth();
            h.assertTrue(lossA > 0 && close(lossG, lossA * (0.4 * 0.7 / 0.6), 0.02 + lossA * 0.002), "shared: guardian " + lossG + " vs ally " + lossA);
        }));
        // 아군 없이 앞으로: 길 앞에 처음 닿은 적 (4칸) 앞에서 멈춰 닿음 (지나치지 않음)
        steps.add(new Step(4, () -> {
            JobTraits4.setCounter(sp, 0);
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            moveAlly(ally[0], sp, -3, -3);
            z.add(dummy(h, 4));
            JobSkills.resetCooldowns(sp);
            mark[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "수호 돌입 cast (no ally)");
        }));
        steps.add(new Step(8, () -> {
            double moved = sp.position().z - mark[0];
            h.assertTrue(moved > 1.0 && moved < 3.2, "stopped before the first enemy: moved " + moved);
            double want = expected(sp, j, j.skill(1), 2.4);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "수호 돌입 (no ally) " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        // 방패 투척: 3 · 6 · 9칸 (6칸 안으로 튕김) 적마다 한 번 7.2 (지속 보정 short)
        steps.add(new Step(4, () -> {
            JobTraits4.setCounter(sp, 0);
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            moveAlly(ally[0], sp, -3, -3);
            for (double d : new double[] {3, 6, 9}) z.add(dummy(h, d));
            h.assertTrue(JobSkills.press(sp, 2), "방패 투척 cast");
        }));
        steps.add(new Step(30, () -> {
            double want = expected(sp, j, j.skill(2), 7.2);
            for (int i = 0; i < 3; i++) h.assertTrue(near(TestDummies.dealt(z.get(i)), want), "방패 투척 " + i + ": " + TestDummies.dealt(z.get(i)) + " vs " + want);
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 3));
            moveAlly(ally[0], sp, 2, 2);
            mark[0] = mmorpg.fabric.FxDisplays.activeCount();
            h.assertTrue(JobSkills.press(sp, 4), "성채 cast");
        }));
        // 성채: 안의 아군 · 나 받는 피해 −35%, 성벽 (블록 표시)
        steps.add(new Step(12, () -> {
            h.assertTrue(close(JobTraits4.fortFor(sp), 0.35, 1e-9) && close(JobTraits4.fortFor(ally[0]), 0.35, 1e-9), "inside the fortress −35%");
            h.assertTrue(close(RpgHealth.sourceReduce.applyAsDouble(ally[0], ally[0].damageSources().mobAttack(z.get(0))), 0.35, 1e-9), "fortress in sourceReduce");
            h.assertTrue(mmorpg.fabric.FxDisplays.activeCount() - mark[0] >= 30, "walls: " + (mmorpg.fabric.FxDisplays.activeCount() - mark[0]) + " block displays");
        }));
        // 무너짐 (160틱): 둘레 9칸 32 (지속 보정 zoneLong)
        steps.add(new Step(156, () -> {
            double want = expected(sp, j, j.skill(4), 32);
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "성채 무너짐 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits4.fortFor(sp) == 0, "fortress over");
        }));
        chain(h, steps, 0, () -> {
            cleanup(sp);
            for (Husk x : z) x.discard();
            bye(h, ally[0]);
            RpgGearTests.done(h, sp);
        });
    }
    // ------------------------------------------------------------ 0.31.0 직업 스킬 강화

    static final String ENV_UP = "mmorpg:job_up";
    static final String ENV_UP2 = "mmorpg:job_up2";

    /** 아이템 id 의 아이템 (시험 — 없으면 null) */
    static net.minecraft.world.item.Item item(String id) {
        return mmorpg.fabric.ui.Icon.itemById(id);
    }

    /**
     * 0.31.0 강화 흐름 (창 — Forms.HEADLESS): 교관 창의 강화 단추 → 강화 창 (스킬 다섯) → 확인 창 (43렙 — 강화 칸 흐림 · 까닭) → 재료가 모자라면 안 됨 →
     * 다 맞추면 모이는 동안 창 없이 묶임 (단계 그대로) → GATHER 틱에 골드 5 · 드라우그 30 · 늑대 30 을 꼭 그만큼 받고 +1 · 화면 연출 · 칸 배지 →
     * SHOW 틱 뒤 창이 다시 열림 (결과 문구) → +2 는 44렙부터 · 5단계 막힘 · 직업을 바꿔도 남음 (2026-12-27 강화 레벨 42 · 44 · 46 · 48 · 50)
     */
    @GameTest(environment = ENV_UP, maxTicks = 160)
    public void upgradeFlow(GameTestHelper h) {
        ServerPlayer sp = jobPlayer(h, "swordsman", Map.of("str", 50), 41);
        Forms.HEADLESS.add(sp.getUUID());
        Jobs.Job j = Jobs.job("swordsman");
        Jobs.Skill flurry = j.skill(0);
        net.minecraft.world.item.Item draugr = item("rpg:loot_draugr");
        net.minecraft.world.item.Item wolf = item("rpg:loot_frost_wolf");
        h.assertTrue(draugr != null && wolf != null, "loot items exist");
        Wallet.set(sp, Economy.Kind.GOLD, 0);
        JobUpgrades.set(sp, flurry.id(), 0);
        // 교관 창: 오른쪽 위 강화 단추
        JobTrainer.open(sp, null);
        FormNet.ChestPayload cards = (FormNet.ChestPayload) Forms.last(sp);
        h.assertTrue(cards.slots().get(8).name().contains("직업 스킬 강화"), "upgrade button on the trainer window: " + cards.slots().get(8).name());
        Forms.answer(sp, 8, null);
        FormNet.ChestPayload list = Forms.last(sp) instanceof FormNet.ChestPayload c ? c : null;
        h.assertTrue(list != null && list.title().contains("직업 스킬 강화") && list.slots().size() == 27, "upgrade window");
        for (int i = 0; i < 5; i++) h.assertTrue(list.slots().get(11 + i).name().contains(j.skill(i).name()), "skill slot " + i);
        // 41렙: 확인 창의 강화 칸 흐림 · 본문에 42렙
        Forms.answer(sp, 11, null);
        FormNet.ChestPayload conf = (FormNet.ChestPayload) Forms.last(sp);
        h.assertTrue(conf.title().contains("스킬 강화 확인") && conf.slots().get(10).kind() == 3, "confirm: OK dim below level 42");
        h.assertTrue(conf.body().contains("42렙"), "body tells the level: " + conf.body());
        Forms.answer(sp, 16, null);
        h.assertTrue(Forms.last(sp) instanceof FormNet.ChestPayload c2 && c2.title().contains("직업 스킬 강화"), "cancel → upgrade window");
        // 42렙 · 골드 7 · 드라우그 30 · 늑대 29 → 늑대가 모자람 (아무것도 쓰지 않음)
        sp.setExperienceLevels(42);
        RpgPlayers.update(sp, RpgData.of(sp).withLvmax(42));
        Wallet.set(sp, Economy.Kind.GOLD, 7);
        sp.getInventory().add(new ItemStack(draugr, 30));
        sp.getInventory().add(new ItemStack(wolf, 29));
        JobUpgrades.Need n = JobUpgrades.need(sp, flurry);
        h.assertTrue(n.levelOk() && n.goldOk() && !n.itemsOk() && JobUpgrades.why(n).contains("서리 늑대 가죽"), "wolf pelts short: " + JobUpgrades.why(n));
        Forms.answer(sp, 11, null);
        Forms.answer(sp, 10, null);
        h.assertTrue(JobUpgrades.level(sp, flurry.id()) == 0 && Wallet.get(sp, Economy.Kind.GOLD) == 7 && mmorpg.fabric.ui.Inv.count(sp, draugr) == 30,
                "short: nothing paid");
        h.assertTrue(Forms.last(sp) instanceof FormNet.ChestPayload c3 && c3.body().contains("서리 늑대 가죽"), "short: reason in the window");
        // 늑대 +3 → 됨: 모이는 동안 창 없이 묶임 · 단계 그대로
        sp.getInventory().add(new ItemStack(wolf, 3));
        h.assertTrue(JobUpgrades.need(sp, flurry).ok(), "all ready");
        Forms.answer(sp, 11, null);
        Forms.answer(sp, 10, null);
        h.assertTrue(Forms.isOpen(sp) && !Forms.pending(sp) && JobUpgrades.level(sp, flurry.id()) == 0, "gathering: busy, no window, still +0");
        h.runAfterDelay(JobUpgrades.GATHER + 3, () -> {
            h.assertTrue(JobUpgrades.level(sp, flurry.id()) == 1, "+1 after gathering: " + JobUpgrades.level(sp, flurry.id()));
            h.assertTrue(Wallet.get(sp, Economy.Kind.GOLD) == 2, "paid 5 gold: " + Wallet.get(sp, Economy.Kind.GOLD));
            h.assertTrue(mmorpg.fabric.ui.Inv.count(sp, draugr) == 0 && mmorpg.fabric.ui.Inv.count(sp, wolf) == 2, "paid 30 draugr bones + 30 wolf pelts: "
                    + mmorpg.fabric.ui.Inv.count(sp, draugr) + " / " + mmorpg.fabric.ui.Inv.count(sp, wolf));
            JobUpgrades.FxPayload fx = JobUpgrades.lastFx(sp);
            h.assertTrue(fx != null && fx.level() == 1 && fx.max() == 5 && fx.skill().equals(flurry.id()) && fx.lines().get(0).equals("위력 ×1 → ×1.1"),
                    "screen effect payload: " + fx);
            h.assertTrue(JobSkills.payload(sp).ups().get(0) == 1, "slot badge +1");
            h.assertTrue(!Forms.pending(sp) && Forms.isOpen(sp), "showing: window not back yet");
        });
        h.runAfterDelay(JobUpgrades.GATHER + JobUpgrades.SHOW + 6, () -> {
            FormNet.ChestPayload back = Forms.last(sp) instanceof FormNet.ChestPayload c4 ? c4 : null;
            h.assertTrue(back != null && back.body().contains("강화: ") && back.slots().get(11).name().contains("+1"), "window back with the result: "
                    + (back == null ? "none" : back.body()));
            // +2 는 44렙부터
            h.assertTrue(JobUpgrades.why(JobUpgrades.need(sp, flurry)).contains("44렙"), "+2 needs 44: " + JobUpgrades.why(JobUpgrades.need(sp, flurry)));
            // 5단계 막힘 · 창에서 누르면 안내
            JobUpgrades.set(sp, flurry.id(), 5);
            h.assertTrue(JobUpgrades.need(sp, flurry).max() && JobUpgrades.why(JobUpgrades.need(sp, flurry)).contains("최대"), "+5 is the max");
            Forms.answer(sp, 11, null);
            h.assertTrue(Forms.last(sp) instanceof FormNet.ChestPayload c5 && c5.body().contains("최대"), "max: no confirm window");
            Forms.answer(sp, -1, null);
            // 직업을 바꿔도 스킬마다 남음
            JobSystem.setJob(sp, "warrior");
            h.assertTrue(JobUpgrades.level(sp, flurry.id()) == 5 && JobSkills.payload(sp).ups().get(0) == 0, "kept after job change (warrior slots +0)");
            JobSystem.setJob(sp, "swordsman");
            h.assertTrue(JobSkills.payload(sp).ups().get(0) == 5, "back to swordsman: +5 badge");
            JobUpgrades.set(sp, flurry.id(), 0);
            cleanup(sp);
            RpgGearTests.done(h, sp);
        });
    }

    /** 0.31.0 강화 피해: 연참 +3 → 위력 ×1.3 (과녁 하나 = P × 지속 보정 × 5 × 1.3), 명경지수 +2 → 두 번째 베기 35% → 42% (평타 × 1.42) */
    @GameTest(environment = ENV_UP2, maxTicks = 160)
    public void upgradeDamage(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = jobPlayer(h, "swordsman", Map.of("str", 50), 44);
        Jobs.Job j = Jobs.job("swordsman");
        Weapon w = Weapons.weaponFrom("sword", 0, "common");
        JobUpgrades.set(sp, "swordsman_flurry", 3);
        JobUpgrades.set(sp, "swordsman_mirror", 2);
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 2.5)));
        List<Step> steps = new ArrayList<>();
        steps.add(new Step(1, () -> {
            home(h, sp);
            JobTraits.setStacks(sp, 0);
            h.assertTrue(JobSkills.press(sp, 0), "연참 +3 cast");
        }));
        steps.add(new Step(32, () -> {
            double want = expected(sp, j, j.skill(0), 5) * 1.3;
            h.assertTrue(near(TestDummies.dealt(z.get(0)), want), "연참 +3 = ×1.3: " + TestDummies.dealt(z.get(0)) + " vs " + want);
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2));
            h.assertTrue(JobSkills.press(sp, 3), "명경지수 +2 cast");
        }));
        steps.add(new Step(12, () -> {
            RpgCombat.forceCrit = false;
            double base = basic(sp, w);
            sp.attack(z.get(0));
            RpgCombat.forceCrit = null;
            h.assertTrue(near(TestDummies.dealt(z.get(0)), base * 1.42), "mirror +2 echo 42%: " + TestDummies.dealt(z.get(0)) + " vs " + base * 1.42);
        }));
        chain(h, steps, 0, () -> {
            JobUpgrades.set(sp, "swordsman_flurry", 0);
            JobUpgrades.set(sp, "swordsman_mirror", 0);
            cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    /**
     * 0.31.0 강화 회복 · 지속 · 값: 2026-12-27 배틀 프레이어 +5 → 태세 315틱 (210 × 1.5 — 예전 치유의 손길 +5 회복 18% 자리) · 홀리 스마이트 +5 은총 9% (6 × 1.5),
     * 수호의 맹세 +5 → 태세 300틱 (200 × 1.5), 암영 +5 첫 공격 ×3.25 (1 을 넘는 몫만 ×1.5), 바람 타기 +3 덧쏘기 130%, 강화가 곱하지 않는 값 (맹세 오라) 은 그대로
     */
    @GameTest(environment = ENV_UP2, maxTicks = 60)
    public void upgradeSupport(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = jobPlayer(h, "priest", Map.of("int", 50, "vit", 20), 44);
        hold(sp, Weapons.weaponFrom("scepter", 0, "common"));
        JobUpgrades.set(sp, "priest_stigma", 5);
        JobUpgrades.set(sp, "priest_heal", 5);
        home(h, sp);
        h.assertTrue(JobSkills.press(sp, 3), "버터플라이 댄스 +5 cast");
        h.assertTrue(JobTraits.stanceOn(sp, "priest_stigma") && JobTraits.stanceTotal(sp) == 315, "dance +5 lasts 315 ticks: " + JobTraits.stanceTotal(sp));
        h.assertTrue(close(JobUpgrades.num(sp, Jobs.job("priest").skill("priest_heal"), "grace", 0.06), 0.09, 1e-9), "petal blade +5 grace 9%");
        JobTraits.testEndStance(sp);
        // 성기사: 수호의 맹세 +5 → 태세 300틱 (0.51.0 매지션 마나 오버로드가 피해 스킬 (프리즘 레이) 이 되어 성기사로)
        JobSystem.setJob(sp, "paladin");
        hold(sp, Weapons.weaponFrom("hammer", 0, "common"));
        JobUpgrades.set(sp, "paladin_oath", 5);
        h.assertTrue(JobSkills.press(sp, 3), "수호의 맹세 +5 cast");
        h.assertTrue(JobTraits.stanceOn(sp, "paladin_oath") && JobTraits.stanceTotal(sp) == 300, "oath +5 lasts 300 ticks: " + JobTraits.stanceTotal(sp));
        // 값: 암영 첫 공격 (1 을 넘는 몫) · 바람 타기 덧쏘기 · 맹세 오라 (up 키 아님)
        Jobs.Skill veil = Jobs.job("assassin").skill("assassin_veil");
        Jobs.Skill wind = Jobs.job("swordsman").skill("swordsman_mirror"); // 2026-11-15 궁수 썬더 스텝이 빠짐 (팬텀 아처) — 미러 블레이드 두 번째 베기 (35%)
        Jobs.Skill oath = Jobs.job("paladin").skill("paladin_oath");
        JobUpgrades.set(sp, veil.id(), 5);
        JobUpgrades.set(sp, wind.id(), 3);
        JobUpgrades.set(sp, oath.id(), 5);
        h.assertTrue(close(JobUpgrades.num(sp, veil, "first", 2.5), 3.25, 1e-9), "veil +5 first ×3.25");
        h.assertTrue(close(JobUpgrades.num(sp, wind, "echo", 0.35), 0.455, 1e-9), "mirror +3 echo 45.5%");
        h.assertTrue(JobUpgrades.ticks(sp, oath, "dur", 200) == 300 && close(JobUpgrades.num(sp, oath, "aura", 0.15), 0.15, 1e-9), "oath +5: 300 ticks, aura unchanged");
        for (String id : List.of("priest_heal", "priest_stigma", veil.id(), wind.id(), oath.id())) JobUpgrades.set(sp, id, 0);
        cleanup(sp);
        RpgGearTests.done(h, sp);
    }
}
