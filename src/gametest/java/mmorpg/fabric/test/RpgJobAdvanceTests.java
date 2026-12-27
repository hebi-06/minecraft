package mmorpg.fabric.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import mmorpg.core.Economy;
import mmorpg.core.Jobs;
import mmorpg.core.Weapon;
import mmorpg.core.Weapons;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgData;
import mmorpg.fabric.RpgPlayers;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.WeaponTraits;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.job.FrostraiderSkills;
import mmorpg.fabric.job.JobRecast;
import mmorpg.fabric.job.JobSkills;
import mmorpg.fabric.job.JobSystem;
import mmorpg.fabric.job.JobTrainer;
import mmorpg.fabric.job.JobTraits;
import mmorpg.fabric.job.JobTraits10;
import mmorpg.fabric.job.JobTraits11;
import mmorpg.fabric.job.JobTraits12;
import mmorpg.fabric.job.JobTraits13;
import mmorpg.fabric.job.JobTraits14;
import mmorpg.fabric.job.JobTraits15;
import mmorpg.fabric.job.ElementSystem;
import mmorpg.fabric.job.JobTraits16;
import mmorpg.fabric.job.JobTraits17;
import mmorpg.fabric.job.JobTraits3;
import mmorpg.fabric.job.JobTraits4;
import mmorpg.fabric.job.JobTraits5;
import mmorpg.fabric.job.JobTraits18;
import mmorpg.fabric.job.JobTraits8;
import mmorpg.fabric.job.NecroCrew;
import mmorpg.fabric.job.PierrotSummons;
import mmorpg.fabric.job.JobTraitsMore;
import mmorpg.fabric.job.JobUpgrades;
import mmorpg.fabric.mob.Monsters;
import mmorpg.fabric.mob.PierrotSummon;
import mmorpg.fabric.mob.RpgMonster;
import mmorpg.fabric.motion.SwingLook;
import mmorpg.fabric.skill.Guards;
import mmorpg.fabric.stattree.StatTrees;
import mmorpg.fabric.ui.FormNet;
import mmorpg.fabric.ui.Forms;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * 0.51.0 2차 전직 게임 시험 (jobs.json advance — 검사의 각성 소드마스터 · 반전 블러드 나이트):
 * <ul>
 * <li>2차 전직 창 (환경 mmorpg:job_adv — Forms.HEADLESS): 49렙 → 창은 열려 카드 미리 보기 · 고르면 50렙 안내, 50렙 → 각성 무료 · 반전으로 바꾸기 600 은화 (모자람 · 됨) ·
 * 직업 이름 표시 (이명 없음) · 1차 카드는 같은 계열 안내 · 강화 단계는 같은 칸으로 이어짐 · 다른 1차 직업으로 바꾸면 2차 풀림 (확인 창이 알림)</li>
 * <li>소드마스터 (mmorpg:job_sm — 재설계안 2판): 과녁 하나가 받은 피해 = 위력 × 피해 배율 × 배율 합 — 칼집 섬광 (투지 3 → 6칸 · 열 줄, 뽑는 6틱에 5) · 받아넘기기
 * (막는 동안 맞으면 깎이지 않고 받아침 3 · 투지 +3 / 막은 것이 없으면 내디뎌 벰 3) · 불의 울타리 (가로지르기 1.8 × 5) · 용의 피 (공격 속도 ×1.35 · 이동 +15% · −20% ·
 * 칼 평타 투지 +2) · 다시 벼린 칼 (충격 8 → 벼린 칼 사거리 +1.5 · +20% → 다시 누름 (14틱부터) 검풍 32 × 잃은 체력)</li>
 * <li>블러드 나이트 (mmorpg:job_bk — 재설계안 2판): 피의 갈증 (체력 4% → 위력 +10% · 체력 30% 에서 공격 속도 ×1.3) · 핏빛 대검 (세 번 다시 누름 — 10틱부터 · 칼끝 ×1.5) ·
 * 피의 돌진 (뛰어들어 3 · 기절 · 방어 깨짐) · 피의 사슬 (박음 3 → 끌어당김 6) · 칼을 뽑다 (칼날 10 · 내리꽂음 10 · X 베기 5 × 4) · 광란 (공격 속도 ×1.6 · 저절로 벰)</li>
 * <li>워로드 (mmorpg:job_wl — 재설계안 2판): 동면 (받는 피해 −60% · 맞으면 분노 · 깨어나며 3.9) · 분노 100 → 곰의 화신 (평타 +20% · −15% · 분노가 줄어듦) ·
 * 대지 가르기 (다시 누름 — 모은 몫만큼 6.5 × (0.5 → 1) · 끝까지 모으면 저절로 6.5) · 곰의 포옹 (양옆을 끌어와 11.7 · 양쪽이면 기절) · 마지막 휘두름 (안쪽 26 ·
 * 바깥 날 52 · 모으는 동안 −50%) · 거인의 무게 (공격 속도 ×0.75 · 도끼 평타 ×1.4 · 범위 모습)</li>
 * <li>프로스트 레이더 (mmorpg:job_fr — 2026-11-07 재설계안 3판, 글래디에이터 대신): 빙결 (도끼 평타 · 직업 스킬 서리 +1 · 서리 5 → 얼어붙음 · 얼린 적을 직업 스킬로
 * 치면 +30% 깨짐) · 프로스트 바이트 (던져 박음 2.5 · 다시 눌러 되부름 4) · 아이스 바운드 (날아가 내리찍음 3.9 · 보호막) · 샤터 (내려찍어 가둠 4.2 → 깨부숨 7.5 · 둔화) ·
 * 요툰 그립 (도끼 평타 + 60%) · 핌불윈터 (내리꽂힘 20 · 얼어붙음 → 깨짐 32)</li>
 * <li>아케인 블레이드 (mmorpg:job_ab — 룬 스미스 대신): 크레센트 엣지 (가로 검기 3.4 + 세로 검기 5.1 · 각인 1) → 평타가 각인을 터뜨림 (위력 × 1.0) · 둘레로 번짐
 * (× 0.5) · 각인 다섯이면 한꺼번에 (거대한 마력 대검 — 위력 × 5 · 번짐 × 5) · 팬텀 크로스 (과녁 바로 앞으로 순간 이동 · X 새김 2.55 + X 터짐 2.55) · 아케인 템페스트
 * (한 바퀴 6.1 + 폭풍 9.2) · 스펠 오버드라이브 (사거리 +1 · 칼이 커짐 · 평타마다 검기 — 맞힌 적 위력 × 0.9 · 길 위의 다른 적 × 0.45) · 월드 클리버 (내려침 24 + 솟구침 44)</li>
 * <li>엘리멘탈 블레이드 (mmorpg:job_eb — 2026-11-07 소드 콜러 대신): 원소의 칼 (무속성 평타 그대로 · 원소가 깃들면 평타 −5% · 맞은 적에 그 원소) · 플레어 엣지
 * (3.4 → 다시 누름 → 5.1) · 어스 서지 (내달려 5.1 · −30%) · 볼트 피어스 (6.1 + 3.07 × 3) · 프로스트타이드 (평타 + 40% · 물 → 얼음 = 빙결) · 엘리멘탈 칼라미티
 * (증발 · 초전도를 잇고 68 넘게)</li>
 * <li>아크메이지 (mmorpg:job_am — 재설계안 2판): 스타 체인 (과녁 셋에 튐 — 합 7) · 헤일로 배리어 (갈 때 · 올 때 2.1 + 2.1 · 보호막) · 스타 볼텍스 (6 × 1.5 + 3.6 ·
 * 밀 수 있는 적이 끌려옴) · 스펠 서지 (다른 직업 스킬이 스타 체인의 재사용 대기를 끝냄 · 연쇄가 4.5초 뒤에도) · 별자리 완성 (연쇄 5 — 별 다섯 × 2 + 선 1) · 완드 평타 →
 * 재사용 대기 −6틱 · 셀레스티얼 이글 (6 × 4 + 32)</li>
 * <li>네크로맨서 (mmorpg:job_nc — 재설계안 2판): 그레이브 콜 (7 · 표식 → 쓰러지면 무덤 없이 망자) · 무덤 셋 → 다시 눌러 망자 넷 · 소울 미스트 (6.3 + 2.1 × 3 · 표식 →
 * 망자 × 0.52) · 그레이브야드 (2.1 + 2.1) · 블라이트 (0.84 × 20 · 안에서 쓰러지면 망자) · 팬텀 갤리온 (14 + 18 + 24 · 선장 2.2배) · 직업을 바꾸면 망자 · 선장이 무너짐</li>
 * <li>스나이퍼 (mmorpg:job_sn — 재설계안 2판 · 2026-11-07 3판 심판 · 디바인 펀니시먼트): 저지먼트 (다시 누름 — 당긴 몫만큼 7.5 × (0.5 → 1) · 끝까지 당기면 저절로 ·
 * 교감 하나당 +6% · 교감 3 씀) · 급소 사격 (교감 8 → 치명타 확정 · 꿰뚫음 · 교감 3 씀) · 윙 스텝 (빛의 고리 화살 = 활 평타 × 1 · 둔화 · 반동으로 뒤로 뜀 → 교감 +3) ·
 * 헤븐즈 게이트 (3.5 → 옆 과녁 5 → 같은 과녁 다시 5) · 세라핌 (같은 과녁 세 번째 활 평타마다 심판의 화살 — 최대 체력 5% · 위력 × 1 ~ 3) · 디바인 펀니시먼트 (1초 뒤부터
 * 다시 누르면 한 발 45 → 10틱 뒤 정령빛 15 / 2초 지나면 저절로)</li>
 * <li>배틀 아처 (mmorpg:job_ba — 섀도 헌터 대신): 분신 (서서 쏜 평타 한 갈래 · 움직이며 쏘면 세 갈래 — 옆 둘 평타 × 0.5 · 3칸 안 +20%) · 섀도 볼리 (열둘이 둘에게
 * 나뉨 3.75 · 3.75) · 섀도 스위치 (분신이 뛰어든 자리와 자리를 바꿔 둘레마다 활 평타 · 둔화 · 쓰러뜨리면 재사용 대기가 돌아옴) · 섀도 트랩 (3칸 안 13.5 · 5.7칸 6조각) ·
 * 섀도 댄스 (이동 +25% · 서서도 세 갈래 — 옆 평타 × 1) · 섀도 레기온 (8 × 6 + 12)</li>
 * <li>트릭스터 (mmorpg:job_tr — 재설계안 2판): 표식 최대 7 · 표식 5 인 몹을 평타로 쓰러뜨리면 (+1) 옆 과녁에게 6 이 옮겨감 · 섀도 스와프 (환영이 꿰뚫음 0.35 · 표식 +1 →
 * 다시 눌러 과녁 등 뒤로 자리를 바꿔 찌름 0.2 + 0.6 × 7 · 과녁을 봄) · 미라주 대시 (6칸 뛰어듦 · 지나간 과녁 표식 +1 · 내려서며 2.85 · 표식 +1 → 다시 눌러 처음 자리로) ·
 * 트윈 리플렉션 (3판 — 거울 속 나와 앞뒤에서 2.0 × 3 · 표식 +2씩 → 엇갈려 꿰뚫고 등 뒤로 → X 2.55) · 팬텀 왈츠 (단검 평타 + 환영 베기 50% · 표식 +2) · 미러 월드
 * (6 + 1.5 × 4 → 표식 7 → 12 + 2 × 7 + 그동안 준 다른 피해 × 0.15)</li>
 * <li>피에로 (mmorpg:job_pi — 블레이드 댄서 대신): 핸드스프링 (5칸 재주넘기 → 2.85 · 도발 · 받는 피해 −30%) · 벌룬 퍼레이드 (과녁 둘 — 감음 2.55 · 둔화 → 펑 6.0) ·
 * 잭 인 더 박스 (과녁 앞 상자 — 체력 35% · 칼 0.95 × 5 · 플레이어 공격은 막힘) · 쇼타임 (받을 피해의 20% 를 상자가 · 몬스터가 상자를 노리고 때림 · 상자가 부서지면
 * 위력 × 0.8 · 기절) · 할루시네이트 (커다란 인형 — 체력 80% · 1.14 씩 뿅망치) · 그랜드 피날레 (상자 넷 · 2.5 × 8 + 18 → 상자가 사라짐)</li>
 * </ul>
 */
public final class RpgJobAdvanceTests {
    static final String ENV_ADV = "mmorpg:job_adv";
    static final String ENV_SM = "mmorpg:job_sm";
    static final String ENV_BK = "mmorpg:job_bk";
    static final String ENV_GS = "mmorpg:job_gs"; // 2026-11-28 자이언트 슬레이어 (워로드 자리)
    static final String ENV_FR = "mmorpg:job_fr";
    static final String ENV_AB = "mmorpg:job_ab";
    static final String ENV_EB = "mmorpg:job_eb"; // 2026-11-07 엘리멘탈 블레이드 (소드 콜러 대신)
    static final String ENV_AM = "mmorpg:job_am";
    static final String ENV_NC = "mmorpg:job_nc";
    static final String ENV_SN = "mmorpg:job_sn";
    static final String ENV_BA = "mmorpg:job_ba";
    static final String ENV_TR = "mmorpg:job_tr";
    static final String ENV_PI = "mmorpg:job_pi"; // 2026-11-06 피에로 (블레이드 댄서 대신 — job_pr 은 사제)
    static final String ENV_SL = "mmorpg:job_sl"; // 2026-11-06 스톰 랜서
    static final String ENV_DG = "mmorpg:job_dg"; // 2026-11-06 드라군
    static final String ENV_SR = "mmorpg:job_sr"; // 2026-11-06 소울 리퍼
    static final String ENV_EX = "mmorpg:job_ex"; // 2026-11-06 엑시큐셔너
    static final String ENV_TL = "mmorpg:job_tl"; // 2026-11-06 썬더로드
    static final String ENV_TY = "mmorpg:job_ty"; // 2026-11-06 타이런트
    static final String ENV_ST = "mmorpg:job_st"; // 2026-11-06 세인트
    static final String ENV_WK = "mmorpg:job_wk"; // 2026-11-06 워록
    static final String ENV_YW = "mmorpg:job_yw"; // 2026-11-28 이그드라실 워든 (피닉스 가드 자리)
    static final String ENV_DK = "mmorpg:job_dk"; // 2026-11-06 다크 나이트

    /** 넓은 돌 바닥 (그라니의 질주가 비스듬히 내달릴 땅) */
    static void floor(GameTestHelper h) {
        for (int x = -2; x < 12; x++) for (int z = -2; z < 14; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    /** 시험 자리 (4.5, 2, 1.5) 에 남쪽 (+z) 을 보고 섬 */
    static void home(GameTestHelper h, ServerPlayer sp) {
        Vec3 at = h.absoluteVec(new Vec3(4.5, 2, 1.5));
        sp.snapTo(at.x, at.y, at.z, 0F, 0F);
        sp.setYHeadRot(0F);
        sp.setDeltaMovement(Vec3.ZERO);
    }

    /** 시험 자리 (4.5, 2, z) 에 남쪽 (+z) 을 보고 섬 (뒤로 순간 이동하는 스킬 — 뒤에 바닥이 있게) */
    static void homeAt(GameTestHelper h, ServerPlayer sp, double z) {
        Vec3 at = h.absoluteVec(new Vec3(4.5, 2, z));
        sp.snapTo(at.x, at.y, at.z, 0F, 0F);
        sp.setYHeadRot(0F);
        sp.setDeltaMovement(Vec3.ZERO);
    }

    /** 시험 자리에서 (dx, dz) 의 과녁 (밀려나지 않음) */
    static Husk dummy(GameTestHelper h, double dx, double dz) {
        Husk m = TestDummies.make(h.spawnWithNoFreeWill(EntityTypes.HUSK, (float) (4.5 + dx), 2F, (float) (1.5 + dz)));
        m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        return m;
    }

    /** 밀 수 있는 과녁 (끌어오기 · 밀어내기 — 넉백 저항 0. 2026-11-28 워로드 시험과 함께 지웠던 것을 되살림 — 아케인 블레이드 · 엘리멘탈 블레이드 시험이 씀) */
    static Husk loose(GameTestHelper h, double dx, double dz) {
        Husk m = dummy(h, dx, dz);
        m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0);
        return m;
    }

    static ServerPlayer player(GameTestHelper h, String job, int level) {
        ServerPlayer sp = RpgJobTests.jobPlayer(h, job, Map.of("str", 50), level);
        return sp;
    }

    static FormNet.ChestPayload chest(ServerPlayer sp) {
        return Forms.last(sp) instanceof FormNet.ChestPayload c ? c : null;
    }

    /** 2026-12-27 처음 2차 전직은 1차 직업 스킬 다섯 모두 +5 (JobTrainer.advanceBlock) — 시험은 그 직업의 강화를 채움 */
    static void maxUp(ServerPlayer sp, String job) {
        for (Jobs.Skill k : Jobs.job(job).skills()) JobUpgrades.set(sp, k.id(), Jobs.upMax());
    }

    // ------------------------------------------------------------ 2차 전직 창

    @GameTest(environment = ENV_ADV, maxTicks = 20)
    public void advanceFlow(GameTestHelper h) {
        ServerPlayer sp = player(h, "swordsman", 49);
        Forms.HEADLESS.add(sp.getUUID());
        try {
            Wallet.set(sp, Economy.Kind.SILVER, 0);
            int[] done = {0};
            JobTrainer.open(sp, () -> done[0]++);
            FormNet.ChestPayload list = chest(sp);
            h.assertTrue(list != null && list.slots().get(JobTrainer.ADV_SLOT).name().contains("2차 전직"), "trainer: 2차 전직 button");
            // 49렙: 창은 열림 (미리 보기) · 카드를 고르면 50렙 안내
            Forms.answer(sp, JobTrainer.ADV_SLOT, null);
            FormNet.ChestPayload adv = chest(sp);
            h.assertTrue(adv != null && adv.title().contains("2차 전직") && adv.slots().get(JobTrainer.AWAKEN_SLOT).name().contains("소드마스터")
                    && adv.slots().get(JobTrainer.INVERT_SLOT).name().contains("블러드 나이트"), "advance window: 각성 · 반전 cards");
            Forms.answer(sp, JobTrainer.AWAKEN_SLOT, null);
            h.assertTrue(chest(sp) != null && chest(sp).body().contains("50렙") && "swordsman".equals(JobSystem.jobOf(sp)), "below 50: blocked");
            // 50렙 → 각성 (처음 2차 전직 — 무료)
            sp.setExperienceLevels(50);
            RpgPlayers.update(sp, RpgData.of(sp).withLvmax(50));
            JobUpgrades.set(sp, "swordsman_moon", 2); // 셋째 칸 (원월참) → 2차의 셋째 칸 (블레이드 에코 · 피의 사슬)
            // 2026-12-27 직업 스킬 다섯 모두 +5 가 아니면 막힘 (지금 0/5) → 다섯을 채우면 됨
            Forms.answer(sp, JobTrainer.AWAKEN_SLOT, null);
            h.assertTrue(chest(sp) != null && chest(sp).body().contains("+5") && chest(sp).body().contains("0/5") && "swordsman".equals(JobSystem.jobOf(sp)),
                    "skills not +5: blocked " + (chest(sp) == null ? "" : chest(sp).body()));
            maxUp(sp, "swordsman");
            Forms.answer(sp, JobTrainer.AWAKEN_SLOT, null);
            h.assertTrue(chest(sp) != null && chest(sp).title().contains("2차 전직 확인"), "advance confirm");
            Forms.answer(sp, 11, null);
            h.assertTrue("swordmaster".equals(JobSystem.jobOf(sp)) && Wallet.get(sp, Economy.Kind.SILVER) == 0 && done[0] == 1, "awaken free: " + JobSystem.jobOf(sp));
            h.assertTrue(JobTrainer.optionText(sp).contains("소드마스터") && JobSystem.job(sp).display().equals("소드마스터"), "display 이명(직업명)");
            h.assertTrue(JobUpgrades.level(sp, "swordmaster_echo") == 5, "upgrade carries to the same slot: " + JobUpgrades.level(sp, "swordmaster_echo"));
            // 1차 카드 (검사) → 같은 계열 안내
            JobTrainer.open(sp, () -> done[0]++);
            Forms.answer(sp, JobTrainer.slotOf("swordsman"), null);
            h.assertTrue(chest(sp) != null && chest(sp).body().contains("2차 직업"), "same line (first-job card)");
            // 반전으로 바꾸기: 은화 0 → 모자람 · 650 → 600 내고 바꿈
            Forms.answer(sp, JobTrainer.ADV_SLOT, null);
            Forms.answer(sp, JobTrainer.INVERT_SLOT, null);
            h.assertTrue(chest(sp) != null && chest(sp).title().contains("바꾸기"), "switch confirm");
            Forms.answer(sp, 11, null);
            h.assertTrue("swordmaster".equals(JobSystem.jobOf(sp)) && chest(sp) != null && chest(sp).body().contains("부족"), "switch: not enough silver");
            Wallet.set(sp, Economy.Kind.SILVER, 650);
            Forms.answer(sp, JobTrainer.INVERT_SLOT, null);
            Forms.answer(sp, 11, null);
            h.assertTrue("bloodknight".equals(JobSystem.jobOf(sp)) && Wallet.get(sp, Economy.Kind.SILVER) == 50, "switched to invert for 600: " + JobSystem.jobOf(sp) + " · "
                    + Wallet.get(sp, Economy.Kind.SILVER));
            h.assertTrue(JobUpgrades.level(sp, "bloodknight_chains") == 5, "upgrade carries (invert)");
            // 같은 2차 직업 → 안내
            JobTrainer.open(sp, () -> done[0]++);
            Forms.answer(sp, JobTrainer.ADV_SLOT, null);
            Forms.answer(sp, JobTrainer.INVERT_SLOT, null);
            h.assertTrue(chest(sp) != null && chest(sp).body().contains("이미"), "same advanced job");
            // 다른 1차 직업 (전사 — 300) → 2차 풀림 (확인 창이 알림)
            Wallet.set(sp, Economy.Kind.SILVER, 300);
            Forms.answer(sp, JobTrainer.BACK_SLOT, null);
            Forms.answer(sp, JobTrainer.slotOf("warrior"), null);
            h.assertTrue(chest(sp) != null && chest(sp).body().contains("풀립니다"), "change confirm warns the second job is cleared");
            Forms.answer(sp, 11, null);
            h.assertTrue("warrior".equals(JobSystem.jobOf(sp)) && Wallet.get(sp, Economy.Kind.SILVER) == 0, "changed first job → second job cleared: " + JobSystem.jobOf(sp));
            maxUp(sp, "warrior");
            // 0.51.0 전사의 2차 전직 (워로드 · 2026-11-07 재설계안 3판 프로스트 레이더) — 1차 직업에서 처음이라 무료
            JobTrainer.open(sp, () -> done[0]++);
            FormNet.ChestPayload wa = chest(sp);
            h.assertTrue(wa != null && wa.slots().get(JobTrainer.ADV_SLOT).kind() != 3, "warrior: 2차 전직 open");
            Forms.answer(sp, JobTrainer.ADV_SLOT, null);
            FormNet.ChestPayload wadv = chest(sp);
            // 2026-11-28 전사 각성 자이언트 슬레이어 (워로드 자리 — 숨기지 않음)
            h.assertTrue(wadv != null && wadv.slots().get(JobTrainer.AWAKEN_SLOT).name().contains("자이언트 슬레이어")
                    && wadv.slots().get(JobTrainer.INVERT_SLOT).name().contains("프로스트 레이더"), "warrior advance cards (giant slayer · frost raider)");
            Forms.answer(sp, JobTrainer.INVERT_SLOT, null);
            h.assertTrue(chest(sp) != null && chest(sp).title().contains("2차 전직 확인"), "warrior advance confirm");
            Forms.answer(sp, 11, null);
            h.assertTrue("frostraider".equals(JobSystem.jobOf(sp)) && Wallet.get(sp, Economy.Kind.SILVER) == 0
                    && JobSystem.job(sp).display().equals("프로스트 레이더"), "frostraider free from the first job: " + JobSystem.jobOf(sp));
            // 2026-11-14 마검사는 숨김 (jobs.json hidden — 직업 교관에 카드 없음)
            h.assertTrue(JobTrainer.slotOf("spellblade") == -1, "spellblade hidden: no card");
            // 0.51.0 매지션의 2차 전직 (아크메이지 · 네크로맨서) — 다른 1차 직업 (300) 으로 바꾼 뒤 처음이라 무료
            Wallet.set(sp, Economy.Kind.SILVER, 300);
            JobTrainer.open(sp, () -> done[0]++);
            Forms.answer(sp, JobTrainer.slotOf("mage"), null);
            Forms.answer(sp, 11, null);
            h.assertTrue("mage".equals(JobSystem.jobOf(sp)), "changed to mage: " + JobSystem.jobOf(sp));
            maxUp(sp, "mage");
            JobTrainer.open(sp, () -> done[0]++);
            FormNet.ChestPayload mg = chest(sp);
            h.assertTrue(mg != null && mg.slots().get(JobTrainer.ADV_SLOT).kind() != 3, "mage: 2차 전직 open");
            Forms.answer(sp, JobTrainer.ADV_SLOT, null);
            FormNet.ChestPayload madv = chest(sp);
            h.assertTrue(madv != null && madv.slots().get(JobTrainer.AWAKEN_SLOT).name().contains("아크메이지")
                    && madv.slots().get(JobTrainer.INVERT_SLOT).name().contains("네크로맨서"), "mage advance cards");
            Forms.answer(sp, JobTrainer.INVERT_SLOT, null);
            h.assertTrue(chest(sp) != null && chest(sp).title().contains("2차 전직 확인"), "mage advance confirm");
            Forms.answer(sp, 11, null);
            h.assertTrue("necromancer".equals(JobSystem.jobOf(sp)) && Wallet.get(sp, Economy.Kind.SILVER) == 0 && JobSystem.job(sp).display().equals("네크로맨서"),
                    "necromancer free from the first job: " + JobSystem.jobOf(sp));
            // 2026-11-15 궁수는 팬텀 아처로 다시 보임 (카드 있음 — 매지션 다음) · 옛 2차 (스나이퍼 · 배틀 아처) 만 숨김
            h.assertTrue(JobTrainer.slotOf("archer") != -1 && Jobs.visibleAdvancedOf("archer").size() == 2, "archer shown with 2nd jobs (아스널 킹 · 블레이드 레인저)");
            // 0.51.0 암살자의 2차 전직 (트릭스터 · 피에로 — 2026-11-06 블레이드 댄서 대신) — 다른 1차 직업 (300) 으로 바꾼 뒤 처음이라 무료
            Wallet.set(sp, Economy.Kind.SILVER, 300);
            JobTrainer.open(sp, () -> done[0]++);
            Forms.answer(sp, JobTrainer.slotOf("assassin"), null);
            Forms.answer(sp, 11, null);
            h.assertTrue("assassin".equals(JobSystem.jobOf(sp)), "changed to assassin: " + JobSystem.jobOf(sp));
            maxUp(sp, "assassin");
            JobTrainer.open(sp, () -> done[0]++);
            FormNet.ChestPayload as = chest(sp);
            h.assertTrue(as != null && as.slots().get(JobTrainer.ADV_SLOT).kind() != 3, "assassin: 2차 전직 open");
            Forms.answer(sp, JobTrainer.ADV_SLOT, null);
            FormNet.ChestPayload asadv = chest(sp);
            h.assertTrue(asadv != null && asadv.slots().get(JobTrainer.AWAKEN_SLOT).name().contains("트릭스터")
                    && asadv.slots().get(JobTrainer.INVERT_SLOT).name().contains("피에로"), "assassin advance cards");
            Forms.answer(sp, JobTrainer.INVERT_SLOT, null);
            h.assertTrue(chest(sp) != null && chest(sp).title().contains("2차 전직 확인"), "assassin advance confirm");
            Forms.answer(sp, 11, null);
            h.assertTrue("pierrot".equals(JobSystem.jobOf(sp)) && Wallet.get(sp, Economy.Kind.SILVER) == 0
                    && JobSystem.job(sp).display().equals("피에로"), "pierrot free from the first job: " + JobSystem.jobOf(sp));
            // 2026-11-14 창술사 · 사신은 숨김 — 카드 없음 (2026-12-25 수호기사도 숨김 · 팔라딘이 보임)
            for (String hid : List.of("lancer", "reaper", "guardian")) h.assertTrue(JobTrainer.slotOf(hid) == -1, hid + " hidden: no card");
            h.assertTrue(JobTrainer.slotOf("paladin") >= 0, "paladin card");
            // 2026-11-06 사제의 2차 전직 (세인트 · 워록) — 다른 1차 직업 (300) 으로 바꾼 뒤 처음이라 무료
            Wallet.set(sp, Economy.Kind.SILVER, 300);
            JobTrainer.open(sp, () -> done[0]++);
            Forms.answer(sp, JobTrainer.slotOf("priest"), null);
            Forms.answer(sp, 11, null);
            h.assertTrue("priest".equals(JobSystem.jobOf(sp)), "changed to priest: " + JobSystem.jobOf(sp));
            maxUp(sp, "priest");
            JobTrainer.open(sp, () -> done[0]++);
            FormNet.ChestPayload pr = chest(sp);
            h.assertTrue(pr != null && pr.slots().get(JobTrainer.ADV_SLOT).kind() != 3, "priest: 2차 전직 open");
            Forms.answer(sp, JobTrainer.ADV_SLOT, null);
            FormNet.ChestPayload pradv = chest(sp);
            h.assertTrue(pradv != null && pradv.slots().get(JobTrainer.AWAKEN_SLOT).name().contains("세인트")
                    && pradv.slots().get(JobTrainer.INVERT_SLOT).name().contains("워록"), "priest advance cards");
            Forms.answer(sp, JobTrainer.AWAKEN_SLOT, null);
            h.assertTrue(chest(sp) != null && chest(sp).title().contains("2차 전직 확인"), "priest advance confirm");
            Forms.answer(sp, 11, null);
            h.assertTrue("saint".equals(JobSystem.jobOf(sp)) && Wallet.get(sp, Economy.Kind.SILVER) == 0
                    && JobSystem.job(sp).display().equals("세인트"), "saint free from the first job: " + JobSystem.jobOf(sp));
            // 2026-12-25 팔라딘의 2차 전직 (각성 썬더로드 · 반전 다크 나이트 — 수호기사에서 옮겨 옴) — 다른 1차 직업 (300) 으로 바꾼 뒤 처음이라 무료
            Wallet.set(sp, Economy.Kind.SILVER, 300);
            JobTrainer.open(sp, () -> done[0]++);
            Forms.answer(sp, JobTrainer.slotOf("paladin"), null);
            Forms.answer(sp, 11, null);
            h.assertTrue("paladin".equals(JobSystem.jobOf(sp)), "changed to paladin: " + JobSystem.jobOf(sp));
            maxUp(sp, "paladin");
            JobTrainer.open(sp, () -> done[0]++);
            FormNet.ChestPayload gu = chest(sp);
            h.assertTrue(gu != null && gu.slots().get(JobTrainer.ADV_SLOT).kind() != 3, "paladin: 2차 전직 open");
            Forms.answer(sp, JobTrainer.ADV_SLOT, null);
            FormNet.ChestPayload guadv = chest(sp);
            h.assertTrue(guadv != null && guadv.slots().get(JobTrainer.AWAKEN_SLOT).name().contains("썬더로드")
                    && guadv.slots().get(JobTrainer.INVERT_SLOT).name().contains("다크 나이트"), "paladin advance cards (thunderlord · darkknight)");
            Forms.answer(sp, JobTrainer.INVERT_SLOT, null);
            h.assertTrue(chest(sp) != null && chest(sp).title().contains("2차 전직 확인"), "paladin advance confirm");
            Forms.answer(sp, 11, null);
            h.assertTrue("darkknight".equals(JobSystem.jobOf(sp)) && Wallet.get(sp, Economy.Kind.SILVER) == 0
                    && JobSystem.job(sp).display().equals("다크 나이트"), "darkknight free from the first job: " + JobSystem.jobOf(sp));
            Forms.answer(sp, -1, null);
        } finally {
            for (String j : List.of("swordsman", "warrior", "mage", "assassin", "priest", "paladin")) for (Jobs.Skill k : Jobs.job(j).skills()) JobUpgrades.set(sp, k.id(), 0);
            RpgJobTests.cleanup(sp);
        }
        RpgGearTests.done(h, sp);
    }

    // ------------------------------------------------------------ 소드마스터 — 0.51.0 재설계안 2판

    @GameTest(environment = ENV_SM, maxTicks = 520)
    public void swordmasterSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h, "swordmaster", 50);
        Jobs.Job j = Jobs.job("swordmaster");
        Weapon w = Weapons.weaponFrom("sword", 0, "common");
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 0, 2.5)));
        Vec3[] pos0 = {null};
        List<RpgJobTests.Step> steps = new ArrayList<>();
        // 칼집 섬광: 투지 3 → 6칸 · 열 줄 (투지 셋 씀) — 칼집에 넣은 6틱 동안은 피해 없음 → 뽑는 틱에 5 (한 번에 · 숫자만 여러 줄)
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            JobTraits.setStacks(sp, 3);
            h.assertTrue(JobSkills.press(sp, 0), "칼집 섬광 cast");
            h.assertTrue(JobTraits.stacks(sp) == 0, "wave used 3 stacks: " + JobTraits.stacks(sp));
        }));
        steps.add(new RpgJobTests.Step(4, () -> h.assertTrue(TestDummies.dealt(z.get(0)) == 0, "칼집 섬광: no damage while sheathed")));
        steps.add(new RpgJobTests.Step(10, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 5);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "칼집 섬광 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "swordmaster rule-colored number");
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2));
            JobTraits.setStacks(sp, 0);
            // 받아넘기기: 막는 동안 맞음 (받는 피해 처리 — RpgHealth.onLoss) → 깎이지 않음 · 다음 틱 받아침
            h.assertTrue(JobSkills.press(sp, 1), "받아넘기기 cast");
            float hp = sp.getHealth();
            float left = mmorpg.fabric.RpgHealth.onLoss(sp, sp.damageSources().mobAttack(z.get(0)), hp, hp - 4F);
            h.assertTrue(Math.abs(left - hp) < 1e-4, "받아넘기기 blocks the hit: " + left + " vs " + hp);
        }));
        // 받아치기: 막은 다음 틱 → +6 에 3 (숫자 세 줄) · 투지 +3, 막았으니 0.5초의 내디뎌 베기는 없음 (16틱 뒤에도 3 그대로)
        steps.add(new RpgJobTests.Step(16, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 3);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "받아치기 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits.stacks(sp) == 3, "riposte stacks +3: " + JobTraits.stacks(sp));
            JobSkills.resetCooldowns(sp);
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2));
            h.assertTrue(JobSkills.press(sp, 1), "받아넘기기 cast (nothing comes)");
        }));
        steps.add(new RpgJobTests.Step(14, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 3);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "받아넘기기 step cut " + TestDummies.dealt(z.get(0)) + " vs " + want);
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2.5));
            JobTraits.setStacks(sp, 0);
            pos0[0] = sp.position();
            h.assertTrue(JobSkills.press(sp, 2), "블레이드 에코 cast");
        }));
        // 블레이드 에코 (2026-11-07 3판 — 인페르노 링 대신): 6 ~ 18 과녁 곁을 옮겨 다니며 칼자국만 (피해 없음) → 20 처음 자리 → 26 칼집에 넣는 순간 9 (한 번에 ·
        // 숫자 아홉 줄)
        double[] speed0 = {0, 0};
        steps.add(new RpgJobTests.Step(14, () -> h.assertTrue(TestDummies.dealt(z.get(0)) == 0, "블레이드 에코: no damage before the sheath "
                + TestDummies.dealt(z.get(0)))));
        steps.add(new RpgJobTests.Step(16, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 9);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "블레이드 에코 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.position().distanceTo(pos0[0]) < 0.6, "블레이드 에코 back home: " + sp.position().distanceTo(pos0[0]));
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2));
            speed0[0] = RpgCombat.attackSpeed.applyAsDouble(sp);
            speed0[1] = sp.getAttributeValue(Attributes.MOVEMENT_SPEED);
            h.assertTrue(JobSkills.press(sp, 3), "용의 피 cast");
            double after = RpgCombat.attackSpeed.applyAsDouble(sp);
            h.assertTrue(JobTraits.stanceOn(sp, "swordmaster_blood") && Math.abs(Guards.of(sp).reduce() - 0.2) < 1e-9, "용의 피 stance on, guard 20%");
            h.assertTrue(Math.abs(after / speed0[0] - 1.35) < 1e-6, "용의 피 attack speed ×1.35: " + speed0[0] + " → " + after);
        }));
        // 용의 피: 이동 속도 + 기본 × 15% · 칼 평타가 투지 +2
        steps.add(new RpgJobTests.Step(4, () -> {
            var ms = sp.getAttribute(Attributes.MOVEMENT_SPEED);
            double gain = sp.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed0[1];
            h.assertTrue(ms != null && Math.abs(gain - ms.getBaseValue() * 0.15) < 1e-6, "용의 피 move speed +15%: " + gain);
            JobTraits.setStacks(sp, 0);
            sp.attack(z.get(0));
            h.assertTrue(JobTraits.stacks(sp) == 2, "용의 피 basic +2 stacks: " + JobTraits.stacks(sp));
        }));
        // 엑스칼리버 (2026-11-07 3판 — 스타폴 블레이드 대신 · 사용자 "엑스칼리버 같은 느낌으로 내리꽂는 커다란 검격"): 0 ~ 22 치켜듦 (빛의 대검 — 피해 없음 · 제자리) →
        // 26 검격 28 (큰 숫자) → 37 빛의 검 12 (= 40)
        steps.add(new RpgJobTests.Step(12, () -> {
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2.5));
            JobTraits.setStacks(sp, 0);
            pos0[0] = sp.position();
            h.assertTrue(JobSkills.press(sp, 4), "엑스칼리버 cast");
            h.assertTrue(JobSkills.cooldownLeft(sp, "swordmaster_ult") > 0 && !JobRecast.pending(sp, "swordmaster_ult"), "one press · cooldown");
        }));
        steps.add(new RpgJobTests.Step(20, () -> {
            h.assertTrue(TestDummies.dealt(z.get(0)) == 0, "엑스칼리버: no damage while raising " + TestDummies.dealt(z.get(0)));
            h.assertTrue(sp.position().distanceTo(pos0[0]) < 0.3, "엑스칼리버 stays: " + sp.position().distanceTo(pos0[0]));
        }));
        steps.add(new RpgJobTests.Step(10, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 28);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "엑스칼리버 검격 " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 40);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "엑스칼리버 " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgJobTests.cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 블러드 나이트 — 0.51.0 재설계안 2판

    @GameTest(environment = ENV_BK, maxTicks = 480)
    public void bloodknightSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h, "bloodknight", 50);
        Jobs.Job j = Jobs.job("bloodknight");
        double bonus = 1 + j.trait().def().numOr("bonus", 0.1);
        double cost = j.trait().def().numOr("cost", 0.04);
        double sweet = j.skill(0).num("sweet", 1.5);
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 0, 3.6)));
        List<RpgJobTests.Step> steps = new ArrayList<>();
        // 핏빛 대검: 세 번 (다시 누름은 10틱부터 — 그 전은 버림) · 과녁이 칼끝 (3.2칸 너머 · 내리찍은 가운데) 이라 × 1.5 · 단계마다 체력 4% 를 바쳐 위력 +10%
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            sp.setHealth(sp.getMaxHealth());
            h.assertTrue(JobSkills.press(sp, 0), "핏빛 대검 1 cast");
            h.assertTrue(Math.abs(sp.getHealth() - sp.getMaxHealth() * (1 - cost)) < sp.getMaxHealth() * 0.01, "paid 10% hp: " + sp.getHealth() + " / " + sp.getMaxHealth());
            h.assertTrue(JobRecast.pending(sp, "bloodknight_cleave") && JobSkills.cooldownLeft(sp, "bloodknight_cleave") == 0, "cleave recast window · no cooldown yet");
        }));
        steps.add(new RpgJobTests.Step(6, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 1.4 * sweet * bonus);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "핏빛 대검 1 (칼끝) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "bloodknight rule-colored number");
            h.assertTrue(!JobSkills.press(sp, 0), "recast before the gap (10) is ignored");
        }));
        steps.add(new RpgJobTests.Step(4, () -> h.assertTrue(JobSkills.press(sp, 0), "핏빛 대검 2 cast")));
        steps.add(new RpgJobTests.Step(10, () -> h.assertTrue(JobSkills.press(sp, 0), "핏빛 대검 3 cast")));
        double[] start = {0};
        steps.add(new RpgJobTests.Step(12, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 5 * sweet * bonus);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "핏빛 대검 3단 (칼끝) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(!JobRecast.pending(sp, "bloodknight_cleave") && JobSkills.cooldownLeft(sp, "bloodknight_cleave") > 0, "cleave done → cooldown");
            // 피의 돌진: 5칸 앞 과녁에게 뛰어듦
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 5));
            sp.setHealth(sp.getMaxHealth());
            start[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "피의 돌진 cast");
        }));
        // 피의 돌진: 6 에 내려 박음 3 (+10%) · 기절 (느림 10) · 방어 깨짐 +10%
        steps.add(new RpgJobTests.Step(9, () -> {
            double moved = sp.position().z - start[0];
            h.assertTrue(moved > 2.5 && moved < 4.5, "피의 돌진 leapt to the target: " + moved);
            double want = RpgJobTests.expected(sp, j, j.skill(1), 3 * bonus);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "피의 돌진 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            var slow = z.get(0).getEffect(MobEffects.SLOWNESS);
            // 2026-11-17 받는 피해 증가 없음 (딜러)
            h.assertTrue(slow != null && slow.getAmplifier() >= 10 && Math.abs(mmorpg.fabric.rune.RuneMarks.vulnMult(z.get(0)) - 1) < 1e-6,
                    "stunned · no vuln: " + mmorpg.fabric.rune.RuneMarks.vulnMult(z.get(0)));
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 3));
            sp.setHealth(sp.getMaxHealth());
            h.assertTrue(JobSkills.press(sp, 2), "피의 사슬 cast");
        }));
        // 피의 사슬: 4 에 박음 3 → 34 에 끌어당겨 2틱 뒤 6 (모두 +10%)
        steps.add(new RpgJobTests.Step(12, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 3 * bonus);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "피의 사슬 bind " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        steps.add(new RpgJobTests.Step(30, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 9 * bonus);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "피의 사슬 pull " + TestDummies.dealt(z.get(0)) + " vs " + want);
            // 블러드 문: 2.5칸 앞 과녁
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2.5));
            sp.setHealth(sp.getMaxHealth());
            start[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 4), "블러드 문 cast");
        }));
        // 블러드 문 (0.51.0 — 칼을 뽑다 대신 · 사용자 "검사 궁 2개 다른걸로 바꾸자 멋이 안난다"): 10 에 빨아들임 8 (18 에 회복) → 31 에 1칸 앞에 내리꽂음 ·
        // 초승달 검기 20 → 41 부터 피의 기둥 12 (= 40, +10%)
        double[] hp = {0};
        steps.add(new RpgJobTests.Step(2, () -> hp[0] = sp.getHealth()));
        steps.add(new RpgJobTests.Step(20, () -> {
            h.assertTrue(TestDummies.dealt(z.get(0)) > 0 && sp.getHealth() > hp[0], "블러드 문 drain heals: " + hp[0] + " → " + sp.getHealth());
        }));
        steps.add(new RpgJobTests.Step(24, () -> {
            double moved = sp.position().z - start[0];
            h.assertTrue(Math.abs(moved - 1.0) < 0.6, "블러드 문 landed one block ahead: " + moved);
            double want = RpgJobTests.expected(sp, j, j.skill(4), 40 * bonus);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "블러드 문 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            // 광란 (마지막 — 끝날 때까지 둘레를 저절로 벰)
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2));
            sp.setHealth(sp.getMaxHealth());
            double before = RpgCombat.attackSpeed.applyAsDouble(sp);
            h.assertTrue(JobSkills.press(sp, 3), "광란 cast");
            // 2026-12-23 광란은 지금 체력 50% 를 바침 (최대 체력 20% 바닥) — 공격 속도는 체력을 채운 뒤 잼 (피의 갈증의 낮은 체력 덤 빼고)
            h.assertTrue(Math.abs(sp.getHealth() - sp.getMaxHealth() * 0.5) < sp.getMaxHealth() * 0.01, "광란 paid 50% hp: " + sp.getHealth() + " / " + sp.getMaxHealth());
            sp.setHealth(sp.getMaxHealth());
            double after = RpgCombat.attackSpeed.applyAsDouble(sp);
            h.assertTrue(JobTraits.stanceOn(sp, "bloodknight_frenzy") && Math.abs(after / before - 1.6) < 1e-6, "광란 attack speed ×1.6: " + before + " → " + after);
        }));
        // 광란: 둘레 3.6칸의 과녁을 저절로 벰 (누르지 않음) · 피의 갈증: 체력 30% 에서 공격 속도 × 1.3 (광란과 곱)
        steps.add(new RpgJobTests.Step(16, () -> {
            h.assertTrue(TestDummies.dealt(z.get(0)) > 0, "광란 auto attack: " + TestDummies.dealt(z.get(0)));
            double full = RpgCombat.attackSpeed.applyAsDouble(sp);
            sp.setHealth(sp.getMaxHealth() * 0.3F);
            double low = RpgCombat.attackSpeed.applyAsDouble(sp);
            h.assertTrue(Math.abs(low / full - 1.3) < 1e-3, "피의 갈증 attack speed ×1.3 at 30% hp: " + full + " → " + low);
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgJobTests.cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }


    // ------------------------------------------------------------ 워로드 — 0.51.0 재설계안 2판

    /**
     * 2026-11-28 전사 각성 자이언트 슬레이어 (워로드 자리): 거대화 (도끼 평타 +1 · 직업 스킬 +2 — 10틱에 한 번 · 하나당 직업 스킬 +2% · 평타 참격 범위 모습) · 자이언트 폴
     * (8 에 6.5) · 퀘이크 리프 (4칸 과녁으로 뛰어 12 에 3.9) · 타이탄 스윕 (14 에 11.7 · 둔화) · 자이언트 하트 (거대화 10 · 평타 + 50% · 밀려나지 않음) · 헤븐 클리버
     * (30 에 30 → 44 에 22 — 두 과녁)
     */
    @GameTest(environment = ENV_GS, maxTicks = 460)
    public void giantslayerSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h, "giantslayer", 50);
        Weapon w = Weapons.weaponFrom("axe", 0, "common");
        RpgJobTests.hold(sp, w);
        Jobs.Job j = Jobs.job("giantslayer");
        double dmg = j.trait().def().numOr("dmg", 0.02);
        double cleave = j.skill(3).num("cleave", 0.5);
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 0, 2.5)));
        List<RpgJobTests.Step> steps = new ArrayList<>();
        double[] mark = {0};
        // 거대화: 도끼 평타가 맞으면 +1 (평타 그대로) → 평타 참격 범위 모습 (giantslayer_giant)
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            JobTraits18.setStacks(sp, 0);
            double base = RpgJobTests.basic(sp, w);
            sp.attack(z.get(0));
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), base), "basic × 1: " + TestDummies.dealt(z.get(0)) + " vs " + base);
            h.assertTrue(JobTraits18.stacks(sp) == 1, "giant +1 on an axe hit: " + JobTraits18.stacks(sp));
            h.assertTrue("giantslayer_giant".equals(mmorpg.fabric.motion.SwingLook.testKey(sp)), "giant swing look: " + mmorpg.fabric.motion.SwingLook.testKey(sp));
        }));
        // 자이언트 폴: 거대화 5 → 8 에 내려찍음 6.5 × (1 + 2% × 5) · 직업 스킬이 맞혀 +2
        steps.add(new RpgJobTests.Step(12, () -> {
            JobTraits18.setStacks(sp, 5);
            mark[0] = TestDummies.dealt(z.get(0));
            h.assertTrue(JobSkills.press(sp, 0), "자이언트 폴 cast");
        }));
        steps.add(new RpgJobTests.Step(6, () -> h.assertTrue(TestDummies.dealt(z.get(0)) == mark[0], "no damage before the chop (8)")));
        steps.add(new RpgJobTests.Step(5, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 6.5) * (1 + dmg * 5);
            double got = TestDummies.dealt(z.get(0)) - mark[0];
            h.assertTrue(RpgJobTests.near(got, want), "자이언트 폴 × 1.1 (giant 5) " + got + " vs " + want);
            h.assertTrue(JobTraits18.stacks(sp) == 7, "a job skill hit +2: " + JobTraits18.stacks(sp));
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "giantslayer rule-colored number");
            // 퀘이크 리프: 거대화 0 · 4칸 앞 과녁으로 뛰어 12 에 내려찍음 3.9
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 4));
            JobTraits18.setStacks(sp, 0);
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 1), "퀘이크 리프 cast");
        }));
        steps.add(new RpgJobTests.Step(15, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 3.9);
            double d = Math.hypot(sp.getX() - z.get(0).getX(), sp.getZ() - z.get(0).getZ());
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "퀘이크 리프 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(d < 2.6, "leapt to the target: " + d);
            // 타이탄 스윕: 거대화 0 · 14 에 둘레 휩쓸기 11.7 · 둔화
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2.5));
            JobTraits18.setStacks(sp, 0);
            h.assertTrue(JobSkills.press(sp, 2), "타이탄 스윕 cast");
        }));
        steps.add(new RpgJobTests.Step(17, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 11.7);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "타이탄 스윕 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(z.get(0).hasEffect(MobEffects.SLOWNESS), "swept · slowed");
            // 자이언트 하트: 태세 — 거대화 10 (줄지 않음) · 도끼 평타 + 50% · 밀려나지 않음
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2.5));
            JobTraits18.setStacks(sp, 0);
            h.assertTrue(JobSkills.press(sp, 3), "자이언트 하트 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "giantslayer_heart") && JobTraits18.stacks(sp) == 10 && RpgCombat.isSteadfast(sp),
                    "heart stance · giant 10 at once · steadfast: " + JobTraits18.stacks(sp));
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            double base = RpgJobTests.basic(sp, w);
            sp.attack(z.get(0));
            RpgCombat.forceCrit = null;
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), base * (1 + cleave)), "giant's swing +50%: " + TestDummies.dealt(z.get(0)) + " vs " + base * (1 + cleave));
            h.assertTrue(JobTraits18.stacks(sp) == 10, "giant stays at 10 in the heart");
            // 헤븐 클리버: 태세를 끝내고 거대화 0 · 4칸 앞 과녁 (옆 1.2칸에 하나 더) — 30 에 내려찍음 30 → 44 에 쪼개짐 22 (그사이 직업 스킬 +2 → × 1.04)
            JobTraits.testEndStance(sp);
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 0, 4));
            z.add(dummy(h, 1.2, 4));
            JobTraits18.setStacks(sp, 0);
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 4), "헤븐 클리버 cast");
        }));
        steps.add(new RpgJobTests.Step(28, () -> {
            for (Husk x : z) h.assertTrue(TestDummies.dealt(x) == 0, "no damage before the cleave (30)");
        }));
        steps.add(new RpgJobTests.Step(4, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 30);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), want), "헤븐 클리버 slam " + TestDummies.dealt(x) + " vs " + want);
            h.assertTrue(JobTraits18.stacks(sp) == 2, "one +2 for the slam (two targets — 10틱에 한 번): " + JobTraits18.stacks(sp));
        }));
        steps.add(new RpgJobTests.Step(16, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 30) + RpgJobTests.expected(sp, j, j.skill(4), 22) * (1 + dmg * 2);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), want), "헤븐 클리버 " + TestDummies.dealt(x) + " vs " + want);
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgJobTests.cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    @GameTest(environment = ENV_FR, maxTicks = 480)
    public void frostraiderSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h, "frostraider", 50);
        Weapon w = Weapons.weaponFrom("axe", 0, "common");
        RpgJobTests.hold(sp, w);
        Jobs.Job j = Jobs.job("frostraider");
        double shatter = j.trait().def().numOr("shatter", 0.3);
        double echo = j.skill(3).num("echo", 0.6);
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 0, 2.5)));
        List<RpgJobTests.Step> steps = new ArrayList<>();
        double[] mark = {0};
        // 빙결: 도끼 평타가 맞힌 적에 서리 +1 (평타 그대로)
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            double base = RpgJobTests.basic(sp, w);
            sp.attack(z.get(0));
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), base), "basic × 1: " + TestDummies.dealt(z.get(0)) + " vs " + base);
            h.assertTrue(JobTraits16.frost(sp, z.get(0)) == 1 && !JobTraits16.frozen(z.get(0)), "frost +1 on an axe hit: " + JobTraits16.frost(sp, z.get(0)));
        }));
        // 서리 5 → 얼어붙음 (묶임) → 얼린 적을 프로스트 바이트로 침: 2.5 × 1.3 · 깨짐 (풀림) · 박힌 도끼 · 서리 +1
        steps.add(new RpgJobTests.Step(14, () -> {
            JobTraits16.setFrost(sp, z.get(0), 4);
            sp.attack(z.get(0));
            var slow = z.get(0).getEffect(MobEffects.SLOWNESS);
            h.assertTrue(JobTraits16.frozen(z.get(0)) && slow != null && slow.getAmplifier() >= 10, "frost 5 → frozen (rooted)");
        }));
        // 평타의 무적 시간 (10틱) 이 지난 뒤 던짐 (얼어붙음 30틱 안 — 6 에 박힘)
        steps.add(new RpgJobTests.Step(11, () -> {
            mark[0] = TestDummies.dealt(z.get(0));
            h.assertTrue(JobTraits16.frozen(z.get(0)), "still frozen");
            h.assertTrue(JobSkills.press(sp, 0), "프로스트 바이트 cast");
        }));
        steps.add(new RpgJobTests.Step(8, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 2.5) * (1 + shatter);
            double got = TestDummies.dealt(z.get(0)) - mark[0];
            h.assertTrue(RpgJobTests.near(got, want), "프로스트 바이트 on frozen +30% " + got + " vs " + want);
            h.assertTrue(!JobTraits16.frozen(z.get(0)) && JobTraits16.frost(sp, z.get(0)) == 1, "shattered (thawed) · frost 1: " + JobTraits16.frost(sp, z.get(0)));
            h.assertTrue(FrostraiderSkills.embedded(sp) == z.get(0) && JobRecast.pending(sp, "frostraider_throw"), "axe stuck · recall window open");
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "frostraider rule-colored number");
        }));
        // 다시 누름 (14 — gap 10 뒤): 5틱 비틀다 뽑혀 4 → 손으로
        steps.add(new RpgJobTests.Step(6, () -> {
            mark[0] = TestDummies.dealt(z.get(0));
            h.assertTrue(JobSkills.press(sp, 0), "프로스트 바이트 recall");
            h.assertTrue(!JobRecast.pending(sp, "frostraider_throw"), "recall closes the window");
        }));
        steps.add(new RpgJobTests.Step(4, () -> h.assertTrue(TestDummies.dealt(z.get(0)) == mark[0], "the axe twists before it tears out")));
        steps.add(new RpgJobTests.Step(6, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 4.0);
            double got = TestDummies.dealt(z.get(0)) - mark[0];
            h.assertTrue(RpgJobTests.near(got, want), "되부름 " + got + " vs " + want);
            h.assertTrue(FrostraiderSkills.embedded(sp) == null && JobTraits16.frost(sp, z.get(0)) == 2, "axe back · frost 2");
            // 아이스 바운드: 박힌 도끼가 없으면 겨눈 적 (4칸) 앞으로 날아가 10 에 내리찍음 3.9 · 보호막
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 4));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 1), "아이스 바운드 cast");
        }));
        steps.add(new RpgJobTests.Step(14, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 3.9);
            double d = Math.hypot(sp.getX() - z.get(0).getX(), sp.getZ() - z.get(0).getZ());
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "아이스 바운드 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(d < 2.6 && RpgHealth.shieldOf(sp) > 0, "leapt to the target · frost armor: " + d + " · " + RpgHealth.shieldOf(sp));
            // 샤터: 8 에 내려찍어 가둠 4.2 (얼어붙음) → 28 에 깨부숨 7.5 (풀고 침 — 덤 없음) · 둔화
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2.5));
            h.assertTrue(JobSkills.press(sp, 2), "샤터 cast");
        }));
        steps.add(new RpgJobTests.Step(11, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 4.2);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "샤터 slam " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits16.frozen(z.get(0)), "caged in ice");
        }));
        steps.add(new RpgJobTests.Step(20, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 11.7);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "샤터 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(!JobTraits16.frozen(z.get(0)) && z.get(0).hasEffect(MobEffects.SLOWNESS), "shattered · chilled");
            // 요툰 그립: 태세 — 도끼 평타 + 60% (서리 거인의 일격) · 서리 +2
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2.5));
            h.assertTrue(JobSkills.press(sp, 3), "요툰 그립 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "frostraider_jotunn"), "jotunn stance on");
        }));
        steps.add(new RpgJobTests.Step(14, () -> {
            double base = RpgJobTests.basic(sp, w);
            sp.attack(z.get(0));
            RpgCombat.forceCrit = null;
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), base * (1 + echo)), "giant's echo +60%: " + TestDummies.dealt(z.get(0)) + " vs " + base * (1 + echo));
            h.assertTrue(JobTraits16.frost(sp, z.get(0)) == 2, "giant's hit frost +2: " + JobTraits16.frost(sp, z.get(0)));
            // 핌불윈터: 4칸 앞 과녁 (옆 1.5칸에 하나 더) — 26 에 내리꽂힘 20 (얼어붙음) → 46 에 깨짐 32
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 0, 4));
            z.add(dummy(h, 1.5, 4));
            h.assertTrue(JobSkills.press(sp, 4), "핌불윈터 cast");
        }));
        steps.add(new RpgJobTests.Step(28, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 20);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), want) && JobTraits16.frozen(x), "핌불윈터 drop " + TestDummies.dealt(x) + " vs " + want);
        }));
        steps.add(new RpgJobTests.Step(20, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 52);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), want) && !JobTraits16.frozen(x), "핌불윈터 " + TestDummies.dealt(x) + " vs " + want);
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgJobTests.cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 아케인 블레이드 (룬 스미스 대신)

    @GameTest(environment = ENV_AB, maxTicks = 640)
    public void arcanebladeSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "arcaneblade", Map.of("int", 30, "str", 20), 50);
        Jobs.Job j = Jobs.job("arcaneblade");
        Weapon w = Weapons.weaponFrom("sword", 0, "common");
        double spread = j.trait().def().numOr("markBurst", 1.0) * j.trait().def().numOr("spread", 0.5);
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 0, 3)));
        List<RpgJobTests.Step> steps = new ArrayList<>();
        double[] mark = {0, 0, 0};
        // 크레센트 엣지: 6 에 가로 검기 → 3칸 과녁 (3.4 — 8틱) → 16 에 세로 검기 (5.1 — 18틱) = 8.5 · 각인 1 (스킬마다 적마다 한 번)
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            h.assertTrue(JobSkills.press(sp, 0), "크레센트 엣지 cast");
        }));
        steps.add(new RpgJobTests.Step(26, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 8.5);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "크레센트 엣지 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits.marks(sp, z.get(0)) == 1, "one mark per cast: " + JobTraits.marks(sp, z.get(0)));
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "arcane blade rule-colored number");
            // 과녁 곁 (1.5칸 앞) 에 서고 · 각인 찍힌 과녁 뒤 2.2칸에 다른 과녁 (번짐을 받음 — 평타는 닿지 않는 거리)
            homeAt(h, sp, 3.0);
            z.add(dummy(h, 0, 5.2));
        }));
        // 평타가 각인 하나를 터뜨림 (위력 × 1.0) → 둘레 3칸의 다른 적에게 마력 폭발이 번짐 (위력 × 1.0 × 0.5)
        steps.add(new RpgJobTests.Step(4, () -> {
            RpgCombat.forceCrit = false;
            mark[0] = TestDummies.dealt(z.get(0));
            mark[1] = RpgJobTests.basic(sp, w);
            sp.attack(z.get(0));
            RpgCombat.forceCrit = null;
        }));
        steps.add(new RpgJobTests.Step(3, () -> {
            double unit = raw(sp, j, 1.0);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)) - mark[0], mark[1] + unit), "basic + mark burst " + (TestDummies.dealt(z.get(0)) - mark[0])
                    + " vs " + (mark[1] + unit));
            h.assertTrue(JobTraits.marks(sp, z.get(0)) == 0, "mark used");
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(1)), unit * spread), "mark burst spreads " + TestDummies.dealt(z.get(1)) + " vs " + unit * spread);
            // 각인 다섯 — 한꺼번에 터짐 (하늘에서 거대한 마력 대검: 평타 + 위력 × 다섯 · 둘레로 다섯 몫이 번짐)
            JobTraits.setMarks(sp, z.get(0), 5);
            mark[0] = TestDummies.dealt(z.get(0));
            mark[2] = TestDummies.dealt(z.get(1));
            RpgCombat.forceCrit = false;
            sp.attack(z.get(0));
            RpgCombat.forceCrit = null;
            double got = TestDummies.dealt(z.get(0)) - mark[0];
            h.assertTrue(RpgJobTests.near(got, mark[1] + unit * 5), "full burst (five marks) " + got + " vs " + (mark[1] + unit * 5));
            h.assertTrue(JobTraits.marks(sp, z.get(0)) == 0, "all five marks used: " + JobTraits.marks(sp, z.get(0)));
        }));
        // 번진 과녁은 3틱 전 번짐에 맞아 무적 시간 (10틱) — 그 뒤로 미뤄져 들어감
        steps.add(new RpgJobTests.Step(12, () -> {
            double unit = raw(sp, j, 1.0);
            double got = TestDummies.dealt(z.get(1)) - mark[2];
            h.assertTrue(RpgJobTests.near(got, unit * spread * 5), "full burst spreads five shares " + got + " vs " + unit * spread * 5);
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 0, 5));
            mark[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "팬텀 크로스 cast");
        }));
        // 팬텀 크로스: 5칸 과녁 앞 (1.6칸 + 몸) 으로 순간 이동 → 1 에 X 새김 (2.55) → 12 에 X 검기로 터짐 (2.55) = 5.1
        steps.add(new RpgJobTests.Step(16, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 5.1);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "팬텀 크로스 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            double moved = sp.position().z - mark[0];
            h.assertTrue(moved > 2.0 && sp.position().z < z.get(0).position().z - 1.2, "blinked to just before the target: moved " + moved);
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2.5));
            h.assertTrue(JobSkills.press(sp, 2), "아케인 템페스트 cast");
        }));
        // 아케인 템페스트: 8 에 한 바퀴 (6.1) → 20 에 폭풍이 터짐 (9.2) = 15.3
        steps.add(new RpgJobTests.Step(24, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 15.3);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "아케인 템페스트 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2));
            z.add(loose(h, -3.0, -1.0));
            h.assertTrue(JobSkills.press(sp, 3), "디멘션 슬래시 cast");
            h.assertTrue(!JobTraits.stanceOn(sp, "arcaneblade_rift") && JobTraits.reachBonus(sp) == 0, "rift is not a stance");
        }));
        // 디멘션 슬래시 (0.51.0 — 스펠 오버드라이브 대신 · 사용자 "직업 중에 구지 강화 시키면 어색한 애들은 빼자"): 6 에 가르기 6.4 (앞 0.5 ~ 6.5칸) → 틈이 9칸 안의 적을
        // 빨아들임 (왼쪽 뒤 1칸의 밀 수 있는 적 — 가르기 상자 밖 · 시험 자리 벽 안 (z 8 부터 벽: CI 42043623116 의 7.5칸 앞 적은 벽 속이었음) 이 틈 쪽으로 끌려와 상자 안으로)
        // → 22 에 닫히며 폭발 14 (= 20.4 — 태세 칸 몫 12 × 1.7) · 각인 1
        steps.add(new RpgJobTests.Step(26, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(3), 20.4);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "디멘션 슬래시 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits.marks(sp, z.get(0)) == 1, "rift mark 1: " + JobTraits.marks(sp, z.get(0)));
            double pulled = z.get(1).position().z - h.absoluteVec(new Vec3(4.5, 2, 1.5)).z;
            double close = RpgJobTests.expected(sp, j, j.skill(3), 14);
            h.assertTrue(pulled > 0.5 && RpgJobTests.near(TestDummies.dealt(z.get(1)), close), "the enemy behind was pulled in and hit by the close only: z " + pulled + " · "
                    + TestDummies.dealt(z.get(1)) + " vs " + close);
            JobSkills.resetCooldowns(sp);
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 0, 3));
            h.assertTrue(JobSkills.press(sp, 4), "월드 클리버 cast");
        }));
        // 월드 클리버: 21 에 앞 14칸을 내려쳐 가름 (24) → 30 부터 갈라진 땅이 솟구침 (44 — 3칸 과녁은 31) = 68 · 각인 1
        steps.add(new RpgJobTests.Step(40, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 68);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "월드 클리버 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits.marks(sp, z.get(0)) == 1, "one mark per cast: " + JobTraits.marks(sp, z.get(0)));
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgJobTests.cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 엘리멘탈 블레이드 — 2026-11-07 (소드 콜러 대신 · 원소 반응)

    /**
     * 2026-11-07 엘리멘탈 블레이드: 원소의 칼 (무속성이면 평타 그대로 · 원소가 깃들면 평타 −5% · 맞은 적에 그 원소) · 플레어 엣지 (5 가로 3.4 → 다시 누름 → 회오리 5.1 ·
     * 칼에 불) · 어스 서지 (앞으로 내달려 7 에 바위 가시 5.1 · 받는 피해 −30% · 칼에 바위) · 볼트 피어스 (8 찌름 6.1 → 18 · 28 · 38 번개 · 칼에 전기) · 프로스트타이드
     * (평타 + 40% · 물 → 얼음 번갈아 — 물이 묻은 과녁에 얼음 = 빙결 · 평타 모습) · 엘리멘탈 칼라미티 (원소를 받는 과녁 — 불 → 물 증발 · 전기 → 얼음 초전도 → 바위 ·
     * 반응 몫만큼 68 넘게 · 칼에 바위)
     */
    @GameTest(environment = ENV_EB, maxTicks = 760)
    public void elementalbladeSkills(GameTestHelper h) {
        floor(h);
        ElementSystem.testClear();
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "elementalblade", Map.of("int", 30, "str", 20), 50);
        Jobs.Job j = Jobs.job("elementalblade");
        Weapon w = Weapons.weaponFrom("sword", 0, "common");
        double tax = 1 - mmorpg.core.Elements.tax();
        double echo = j.skill(3).num("echo", 0.4);
        List<Husk> z = new ArrayList<>(List.of(elemDummy(h, 2.0)));
        List<RpgJobTests.Step> steps = new ArrayList<>();
        double[] mark = {0, 0};
        // 원소의 칼: 아직 원소가 없으면 평타 그대로 (무속성 — 묻지 않음 · 게이지 0)
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            h.assertTrue(JobTraits17.blade(sp) == null && JobTraits17.gaugeOf(sp) == 0, "no element yet");
            RpgCombat.forceCrit = false;
            sp.attack(z.get(0));
            RpgCombat.forceCrit = null;
            double want = RpgJobTests.basic(sp, w);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "plain basic " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(ElementSystem.auraOf(z.get(0)) == null, "plain basic attaches nothing");
            JobTraits17.testBlade(sp, "fire");
            h.assertTrue(JobTraits17.gaugeOf(sp) == 1, "gauge 1 = fire");
            mark[0] = TestDummies.dealt(z.get(0));
        }));
        // 칼에 불이 깃듦: 평타 −5% · 맞은 과녁에 불
        steps.add(new RpgJobTests.Step(16, () -> {
            RpgCombat.forceCrit = false;
            sp.attack(z.get(0));
            RpgCombat.forceCrit = null;
            double want = RpgJobTests.basic(sp, w) * tax;
            double got = TestDummies.dealt(z.get(0)) - mark[0];
            h.assertTrue(RpgJobTests.near(got, want), "fire blade basic −5% " + got + " vs " + want);
            h.assertTrue("fire".equals(ElementSystem.auraOf(z.get(0))), "fire blade attaches fire: " + ElementSystem.auraOf(z.get(0)));
            // 스킬 합은 원소가 묻지 않는 과녁으로 (반응 피해 없이 — 배율 합)
            z.get(0).discard();
            z.set(0, dummy(h, 0, 2.5));
            home(h, sp);
            h.assertTrue(JobSkills.press(sp, 0), "플레어 엣지 cast");
            h.assertTrue("fire".equals(JobTraits17.blade(sp)), "flare → fire blade");
        }));
        // 플레어 엣지: 5 가로 불꽃 베기 (3.4) → 12 다시 누름 → 16 불꽃 회오리 (5.1) = 8.5
        steps.add(new RpgJobTests.Step(12, () -> h.assertTrue(JobRecast.pending(sp, "elementalblade_flare") && JobSkills.press(sp, 0), "플레어 엣지 recast")));
        steps.add(new RpgJobTests.Step(10, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 8.5);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "플레어 엣지 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), JobTraits17.tintOf(j, "fire")), "fire rule-colored number");
            z.get(0).discard();
            z.set(0, dummy(h, 0, 2.5));
            home(h, sp);
            mark[1] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "어스 서지 cast");
        }));
        // 어스 서지: 앞 7칸을 내달려 (지나간 과녁) 7 에 바위 가시 5.1 · 받는 피해 −30% · 칼에 바위
        steps.add(new RpgJobTests.Step(10, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 5.1);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "어스 서지 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.position().z - mark[1] > 4, "dashed ahead: " + (sp.position().z - mark[1]));
            Guards.Guard g = Guards.of(sp);
            h.assertTrue(g != null && Math.abs(g.reduce() - 0.3) < 1e-9, "rock armor −30%: " + g);
            h.assertTrue("rock".equals(JobTraits17.blade(sp)) && JobTraits17.gaugeOf(sp) == 5, "surge → rock blade");
            z.get(0).discard();
            z.set(0, dummy(h, 0, 2.5));
            home(h, sp);
            h.assertTrue(JobSkills.press(sp, 2), "볼트 피어스 cast");
        }));
        // 볼트 피어스: 8 찌름 (6.1) → 18 · 28 · 38 남은 번개 (3.07 · 3.07 · 3.06) = 15.3 · 칼에 전기
        steps.add(new RpgJobTests.Step(42, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 15.3);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "볼트 피어스 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue("thunder".equals(JobTraits17.blade(sp)), "bolt → thunder blade");
            z.get(0).discard();
            z.set(0, elemDummy(h, 2.0));
            home(h, sp);
            h.assertTrue(JobSkills.press(sp, 3), "프로스트타이드 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "elementalblade_tide") && "elementalblade_tide".equals(SwingLook.testKey(sp)), "tide stance · look: " + SwingLook.testKey(sp));
            h.assertTrue(JobTraits17.gaugeOf(sp) == 2, "tide: water first");
        }));
        // 프로스트타이드: 칼 평타 = 평타 × 0.95 + 물결 검기 (× 0.4) · 물 → 얼음 번갈아 (물이 묻은 과녁에 얼음 = 빙결 — 기절)
        steps.add(new RpgJobTests.Step(14, () -> {
            RpgCombat.forceCrit = false;
            sp.attack(z.get(0));
            RpgCombat.forceCrit = null;
            double want = RpgJobTests.basic(sp, w) * tax * (1 + echo);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "tide basic + wave " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue("water".equals(ElementSystem.auraOf(z.get(0))) && JobTraits17.gaugeOf(sp) == 4, "tide: water, then ice next");
        }));
        steps.add(new RpgJobTests.Step(16, () -> {
            RpgCombat.forceCrit = false;
            sp.attack(z.get(0));
            RpgCombat.forceCrit = null;
            h.assertTrue(ElementSystem.LOG.contains("freeze@" + z.get(0).getId()) && z.get(0).hasEffect(MobEffects.WEAKNESS), "water + ice = freeze (stunned): "
                    + ElementSystem.LOG);
            h.assertTrue(ElementSystem.auraOf(z.get(0)) == null && JobTraits17.gaugeOf(sp) == 2, "freeze used both · water next");
            JobTraits.testEndStance(sp);
            z.get(0).discard();
            z.set(0, elemDummy(h, 2.5));
            home(h, sp);
            ElementSystem.testClear();
            h.assertTrue(JobSkills.press(sp, 4), "엘리멘탈 칼라미티 cast");
        }));
        // 엘리멘탈 칼라미티: 18 불 · 28 물 (증발) · 38 전기 · 48 얼음 (초전도) · 58 바위 (8 × 5) → 70 합쳐진 대검 (28) — 반응 몫만큼 68 넘게 · 칼에 바위
        steps.add(new RpgJobTests.Step(80, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 68);
            int id = z.get(0).getId();
            h.assertTrue(TestDummies.dealt(z.get(0)) > want * 1.02, "칼라미티 with reactions " + TestDummies.dealt(z.get(0)) + " > " + want);
            h.assertTrue(ElementSystem.LOG.contains("vaporize@" + id) && ElementSystem.LOG.contains("superconduct@" + id), "chain: vaporize · superconduct " + ElementSystem.LOG);
            h.assertTrue("rock".equals(ElementSystem.auraOf(z.get(0))) && "rock".equals(JobTraits17.blade(sp)), "rock left on the target · rock blade");
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgJobTests.cleanup(sp);
            h.assertTrue(JobTraits17.blade(sp) == null, "blade element cleared on job change");
            for (Husk x : z) x.discard();
            ElementSystem.testClear();
            RpgGearTests.done(h, sp);
        });
    }

    /** 원소가 묻는 과녁 (시험 자리 앞 dz 칸 — mmorpg_elements 꼬리표) */
    static Husk elemDummy(GameTestHelper h, double dz) {
        Husk m = dummy(h, 0, dz);
        m.addTag(ElementSystem.TEST_ELEMENTS);
        return m;
    }

    // ------------------------------------------------------------ 아크메이지

    /** 직업 스킬이 아닌 특성 피해 (별자리 · 별똥 — 피해 배율 없이 위력 × 배율 × 스탯 트리 공격력 × 가호) */
    static double raw(ServerPlayer sp, Jobs.Job j, double mult) {
        return JobSystem.power(sp, j) * mult * StatTrees.atkMult(sp) * RpgCombat.dealtMult.applyAsDouble(sp);
    }

    /**
     * 0.51.0 재설계안 2판 아크메이지 (2026-11-06): 스타 체인 (과녁 셋 사이를 튐 — 합 7) · 헤일로 배리어 (갈 때 · 올 때 4.2 · 돌려 받은 나에게 보호막) · 스타 볼텍스 (12.6 ·
     * 밀 수 있는 적을 끌어당김) · 2026-11-07 3판 셀레스티얼 오빗 (1초마다 별 — 1.68 × 10) · 별자리 · 완드 평타 −0.3초 · 콘스텔레이션 (일곱 별빛 4 × 7 + 터짐 28)
     */
    @GameTest(environment = ENV_AM, maxTicks = 720)
    public void arcmageSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "arcmage", Map.of("int", 50), 50);
        Weapon w = Weapons.weaponFrom("wand", 0, "common");
        RpgJobTests.hold(sp, w);
        Jobs.Job j = Jobs.job("arcmage");
        List<Husk> z = new ArrayList<>();
        List<RpgJobTests.Step> steps = new ArrayList<>();
        double[] mark = {0, 0};
        // 스타 체인: 겨눈 과녁 (첫 1.4) → 둘레의 과녁 둘로 튐 (1.12 × 5 — 같은 과녁은 두 번까지, 무적 시간 뒤) — 셋의 합 7
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            z.add(dummy(h, 0, 3));
            z.add(dummy(h, 2, 5));
            z.add(dummy(h, -2.5, 5));
            RpgJobTests.clearStrays(h, z.toArray(new net.minecraft.world.entity.Entity[0]));
            JobTraitsMore.setChain(sp, 0);
            h.assertTrue(JobSkills.press(sp, 0), "스타 체인 cast");
        }));
        steps.add(new RpgJobTests.Step(30, () -> {
            double sum = 0;
            for (Husk x : z) sum += TestDummies.dealt(x);
            double want = RpgJobTests.expected(sp, j, j.skill(0), 7);
            h.assertTrue(RpgJobTests.near(sum, want), "스타 체인 sum " + sum + " vs " + want);
            for (Husk x : z) h.assertTrue(TestDummies.dealt(x) > 0, "chain reached every dummy: " + TestDummies.dealt(x));
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "arcmage rule-colored number");
            // 헤일로 배리어: 앞 3칸 과녁 — 갈 때 2.1 · 올 때 2.1 (벽을 지나 10칸까지 갔다가 돌아옴) · 돌려 받으면 보호막
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 0, 3));
            JobTraitsMore.setChain(sp, 0);
            h.assertTrue(JobSkills.press(sp, 1), "헤일로 배리어 cast");
        }));
        steps.add(new RpgJobTests.Step(34, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 4.2);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "헤일로 배리어 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(mmorpg.fabric.RpgHealth.shieldOf(sp) > 0, "halo caught: shield " + mmorpg.fabric.RpgHealth.shieldOf(sp));
            // 스타 볼텍스: 과녁 발밑의 소용돌이 — 1.5 × 6 + 3.6 = 12.6, 3칸 옆의 밀 수 있는 적은 가운데로 끌려옴 (함께 맞음 — 시험 자리 안쪽: x 8 은 barrier 벽 속이라
            // 숨막힘 1 이 더해졌음, CI 42063990423)
            z.get(0).discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 0, 4));
            z.add(loose(h, -3.0, 4));
            JobSkills.resetCooldowns(sp);
            JobTraitsMore.setChain(sp, 0);
            h.assertTrue(JobSkills.press(sp, 2), "스타 볼텍스 cast");
        }));
        steps.add(new RpgJobTests.Step(80, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 12.6);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "스타 볼텍스 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            double d = Math.hypot(z.get(1).getX() - z.get(0).getX(), z.get(1).getZ() - z.get(0).getZ());
            h.assertTrue(d < 2.2 && RpgJobTests.near(TestDummies.dealt(z.get(1)), want), "vortex pulled the loose enemy in: " + d + " · " + TestDummies.dealt(z.get(1)));
            // 셀레스티얼 오빗: 별 다섯이 둘레를 돎 — 10 부터 1초마다 가장 가까운 과녁에 별이 떨어져 터짐 (1.68 × 10)
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 0, 3));
            RpgJobTests.clearStrays(h, z.get(0));
            JobSkills.resetCooldowns(sp);
            JobTraitsMore.setChain(sp, 0);
            h.assertTrue(JobSkills.press(sp, 3), "셀레스티얼 오빗 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "arcmage_orbit"), "orbit shown as a stance line");
        }));
        steps.add(new RpgJobTests.Step(100, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(3), 1.68 * 5);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "셀레스티얼 오빗 five stars " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        steps.add(new RpgJobTests.Step(100, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(3), 16.8);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "셀레스티얼 오빗 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(!JobTraits.stanceOn(sp, "arcmage_orbit"), "orbit over");
            // 별자리 완성: 연쇄 4 · 별 넷 (과녁 둘레) → 다섯째 (스타 체인 — 연쇄 5 +60%) → 0.5초 뒤 별 다섯 × 2 + 선 × 1 → 연쇄 · 별은 처음부터
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 3));
            RpgJobTests.clearStrays(h, z.get(0));
            JobSkills.resetCooldowns(sp);
            JobTraitsMore.setChain(sp, 4);
            JobTraits8.testStars(sp, 4);
            h.assertTrue(JobTraits8.stars(sp) == 4, "four stars: " + JobTraits8.stars(sp));
            h.assertTrue(JobSkills.press(sp, 0), "스타 체인 (chain 5) cast");
            h.assertTrue(JobTraitsMore.chain(sp) == 0 && JobTraits8.stars(sp) == 0, "constellation → chain reset: chain " + JobTraitsMore.chain(sp) + " stars "
                    + JobTraits8.stars(sp));
        }));
        steps.add(new RpgJobTests.Step(40, () -> {
            // 과녁 하나 — 스타 체인은 첫 1.4 + 다시 1.12 (같은 과녁 두 번까지)
            double want = RpgJobTests.expected(sp, j, j.skill(0), 1.4 + 1.12) * 1.6 + raw(sp, j, 2.0 * 5 + 1.0);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "chain (chain 5) + constellation " + TestDummies.dealt(z.get(0)) + " vs " + want);
            // 완드 평타가 맞으면 직업 스킬 재사용 대기 −6틱 (매지션과 같음)
            home(h, sp);
            mark[0] = JobSkills.cooldownLeft(sp, "arcmage_chain");
            mark[1] = mmorpg.fabric.Tasks.now();
            RpgCombat.forceCrit = false;
            RpgCombat.fireRanged(sp, sp.getMainHandItem(), w, z.get(0));
        }));
        steps.add(new RpgJobTests.Step(16, () -> {
            RpgCombat.forceCrit = null;
            long left = JobSkills.cooldownLeft(sp, "arcmage_chain");
            long el = mmorpg.fabric.Tasks.now() - (long) mark[1];
            h.assertTrue(left <= (long) mark[0] - el - 6 + 1, "wand hit cuts job cooldowns: " + mark[0] + " - " + el + " -> " + left);
            // 콘스텔레이션: 과녁 위 하늘에 일곱 별 — 과녁 하나면 일곱 별빛이 다 그 과녁 (4 × 7 — 첫 별빛에 한 번) → 56 에 무너져 터짐 28
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 5));
            RpgJobTests.clearStrays(h, z.get(0));
            JobSkills.resetCooldowns(sp);
            JobTraitsMore.setChain(sp, 0);
            h.assertTrue(JobSkills.press(sp, 4), "콘스텔레이션 cast");
        }));
        steps.add(new RpgJobTests.Step(14, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 28);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "콘스텔레이션 starlight (all seven on the lone dummy) " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        steps.add(new RpgJobTests.Step(48, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 56);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "콘스텔레이션 " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgJobTests.cleanup(sp);
            h.assertTrue(JobTraits8.stars(sp) == 0, "stars cleared on job change");
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 네크로맨서

    /**
     * 0.51.0 재설계안 2판 네크로맨서 (2026-11-06): 그레이브 콜 (7 · 표식 — 쓰러지면 바로 망자) · 무덤 셋 → 다시 눌러 망자 셋 · 소울 미스트 (12.6 · 표식 — 망자가 몰려들어
     * +30%) · 그레이브야드 (4.2) · 블라이트 (16.8 · 안에서 쓰러지면 바로 망자) · 팬텀 갤리온 (56 · 거대한 선장)
     */
    @GameTest(environment = ENV_NC, maxTicks = 940)
    public void necromancerSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "necromancer", Map.of("int", 50), 50);
        Weapon w = Weapons.weaponFrom("wand", 0, "common");
        RpgJobTests.hold(sp, w);
        Jobs.Job j = Jobs.job("necromancer");
        NecroCrew.PASSIVE.add(sp.getUUID());
        JobTraits8.clearGraves();
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 0, 3)));
        RpgJobTests.clearStrays(h, z.get(0)); // 망자가 노리는 적이 앞 시험이 남긴 몹이 되지 않게
        List<RpgJobTests.Step> steps = new ArrayList<>();
        double[] mark = {0, 0, 0};
        Husk[] victim = {null};
        // 그레이브 콜: 내리꽂는 뼈 창 7 (6틱) · 맞은 적에 표식 (3초)
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            h.assertTrue(JobSkills.press(sp, 0), "그레이브 콜 cast");
            h.assertTrue(!mmorpg.fabric.job.JobRecast.pending(sp, "necromancer_call"), "no graves → no recast window");
        }));
        steps.add(new RpgJobTests.Step(14, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 7);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "그레이브 콜 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits8.marked(sp, z.get(0)) && !JobTraits8.mistMarked(sp, z.get(0)), "grave call mark");
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "necromancer rule-colored number");
            // 표식 → 바로 망자: 쓰러질 몹 (체력 1) 을 그레이브 콜로 쓰러뜨림 → 무덤 없이 그 자리에서 망자 선원
            z.get(0).discard();
            Husk v = h.spawnWithNoFreeWill(EntityTypes.HUSK, 4.5F, 2F, 4.5F);
            v.setHealth(1F);
            victim[0] = v;
            JobSkills.resetCooldowns(sp);
            home(h, sp);
            h.assertTrue(JobSkills.press(sp, 0), "그레이브 콜 (kill) cast");
        }));
        steps.add(new RpgJobTests.Step(30, () -> {
            h.assertTrue(victim[0].isRemoved() || !victim[0].isAlive(), "victim fell");
            h.assertTrue(NecroCrew.count(sp) == 1 && NecroCrew.bodies(sp).size() == 1 && JobTraits8.graves() == 0, "marked kill → a crew, no grave: " + NecroCrew.count(sp)
                    + " · graves " + JobTraits8.graves());
            var x = NecroCrew.bodies(sp).get(0);
            h.assertTrue(x.entityTags().contains(mmorpg.fabric.mob.TyrfingWarrior.TAG) && x.entityTags().contains("naglfar_crew")
                    && !mmorpg.fabric.skill.Kit.canHit(sp, x), "crew: ally tags · not a skill target " + x.entityTags());
            // 무덤 셋 (둘 이상) → 그레이브 콜 (과녁) 뒤 다시 눌러 무덤마다 망자 (최대 넷)
            z.set(0, dummy(h, 0, 3));
            RpgJobTests.clearStrays(h, z.get(0));
            for (double[] g : new double[][] {{-2.5, 1.0}, {2.5, 1.0}, {0, 5.5}}) JobTraits8.testGrave(h.getLevel(), h.absoluteVec(new Vec3(4.5 + g[0], 2, 1.5 + g[1])), 200);
            h.assertTrue(JobTraits8.graves() == 3, "three graves: " + JobTraits8.graves());
            JobSkills.resetCooldowns(sp);
            home(h, sp);
            h.assertTrue(JobSkills.press(sp, 0), "그레이브 콜 (graves) cast");
            h.assertTrue(mmorpg.fabric.job.JobRecast.pending(sp, "necromancer_call"), "recast window with graves");
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            h.assertTrue(JobSkills.press(sp, 0), "그레이브 콜 recast (raise)");
            h.assertTrue(JobTraits8.graves() == 0 && !mmorpg.fabric.job.JobRecast.pending(sp, "necromancer_call"), "graves used: " + JobTraits8.graves());
        }));
        steps.add(new RpgJobTests.Step(24, () -> {
            h.assertTrue(NecroCrew.count(sp) == 4, "a crew rose from each grave: " + NecroCrew.count(sp));
            // 소울 미스트: 과녁 발밑 — 터짐 6.3 + 안개 2.1 × 3 · 가운데 과녁에 표식 (망자 +30%)
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 4));
            RpgJobTests.clearStrays(h, z.get(0));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 2), "소울 미스트 cast");
        }));
        steps.add(new RpgJobTests.Step(44, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 12.6);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "소울 미스트 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits8.mistMarked(sp, z.get(0)), "soul mist mark");
            h.assertTrue(Math.abs(JobTraits8.crewMultOn(sp, z.get(0)) - 0.4 * 1.3) < 1e-9, "crew +30% on the mist mark: " + JobTraits8.crewMultOn(sp, z.get(0)));
            // 망자가 표식 남은 과녁에 몰려들어 침 (1.5초마다 위력 × 0.4 × 1.3 — 내 직업 스킬 피해)
            mark[0] = TestDummies.dealt(z.get(0));
            NecroCrew.PASSIVE.remove(sp.getUUID());
        }));
        steps.add(new RpgJobTests.Step(50, () -> {
            NecroCrew.PASSIVE.add(sp.getUUID());
            double one = raw(sp, j, 0.4 * 1.3);
            double got = TestDummies.dealt(z.get(0)) - mark[0];
            double n = got / one;
            h.assertTrue(got > 1e-6 && Math.abs(n - Math.round(n)) < 1e-3 && Math.round(n) >= 1, "crew hits on the mist mark " + got + " = " + n + " × " + one + " · "
                    + NecroCrew.testState(sp));
            // 그레이브야드: 과녁 발밑 둘레 3.5칸 — 솟음 2.1 · 3초 뒤 무너짐 2.1
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 4));
            RpgJobTests.clearStrays(h, z.get(0));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 1), "그레이브야드 cast");
        }));
        steps.add(new RpgJobTests.Step(76, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 4.2);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "그레이브야드 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            // 블라이트: 내 둘레 4칸 — 0.84 × 20 (10초) · 그 안에서 쓰러진 적은 무덤 없이 바로 망자
            z.get(0).discard();
            NecroCrew.testClear(sp);
            JobTraits8.clearGraves();
            home(h, sp);
            z.set(0, dummy(h, 0, 2.5));
            RpgJobTests.clearStrays(h, z.get(0));
            Husk v = h.spawnWithNoFreeWill(EntityTypes.HUSK, 6.0F, 2F, 3.0F);
            v.setHealth(1F);
            victim[0] = v;
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 3), "블라이트 cast");
            h.assertTrue(JobTraits8.blightOn(sp), "blight on");
        }));
        steps.add(new RpgJobTests.Step(30, () -> {
            h.assertTrue(victim[0].isRemoved() || !victim[0].isAlive(), "blight victim fell");
            h.assertTrue(NecroCrew.count(sp) == 1 && JobTraits8.graves() == 0, "killed in the blight → a crew, no grave: " + NecroCrew.count(sp) + " · graves "
                    + JobTraits8.graves());
        }));
        steps.add(new RpgJobTests.Step(180, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(3), 16.8);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "블라이트 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(!JobTraits8.blightOn(sp), "blight ended");
            // 팬텀 갤리온: 앞 2.5칸 과녁 — 솟는 배 밑 14 · 선장이 내려앉음 18 · 갈라진 땅 24 = 56, 선장 (크게) 은 15초 더
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2.5));
            RpgJobTests.clearStrays(h, z.get(0));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 4), "팬텀 갤리온 cast");
        }));
        steps.add(new RpgJobTests.Step(66, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 56);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "팬텀 갤리온 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            var cap = NecroCrew.captain(sp);
            h.assertTrue(cap != null && cap.getScale() > 2.0, "a giant captain stays: " + (cap == null ? "none" : cap.getScale()));
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            NecroCrew.PASSIVE.remove(sp.getUUID());
            RpgJobTests.cleanup(sp);
            h.assertTrue(NecroCrew.countAll(sp) == 0, "crew disbanded on job change: " + NecroCrew.countAll(sp));
            JobTraits8.clearGraves();
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 2026-11-15 아스널 킹 (궁수 2차 각성 — 옛 스나이퍼 대신)

    /**
     * 아스널 킹: 평타 한 발 = 평타 그대로 · 칼 + 보물 둘이 꽂힘 → 넷째 발 (여덟째) 에 0.5초 뒤 터짐 (평타 × 1.2 · 둘레 2.5칸) → 골든 볼리 (7 · 꽂힘 넷) · 킹스 체인 (2.8 +
     * 1.4 · 뒤로 물러남) · 트레저 레인 (12.6 넘게) · 킹스 저지먼트 (5.6 + 11.2 × 1.1) · 아스널 게이트 (56 넘게)
     */
    @GameTest(environment = ENV_SN, maxTicks = 640)
    public void arsenalkingSkills(GameTestHelper h) {
        RpgJobTests.floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "arsenalking", Map.of("dex", 50), 50);
        Weapon w = Weapons.weaponFrom("bow", 0, "common");
        RpgJobTests.hold(sp, w);
        Jobs.Job j = Jobs.job("arsenalking");
        mmorpg.fabric.job.PhantomArcher.testReset(sp);
        List<Husk> z = new ArrayList<>(List.of(RpgJobTests.dummy(h, 4)));
        List<RpgJobTests.Step> steps = new ArrayList<>();
        double[] basic = {0};
        steps.add(new RpgJobTests.Step(1, () -> {
            RpgJobTests.home(h, sp);
            RpgCombat.forceCrit = false;
            basic[0] = w.damage() * RpgCombat.powerOf(sp, w) * RpgCombat.basicMult.applyAsDouble(sp, w);
            z.add(RpgJobTests.dummy(h, 5.2)); // 둘레 2.5칸 안의 두 번째 과녁 (쏘지 않음 — 터짐만 맞음)
            RpgCombat.fireRanged(sp, sp.getMainHandItem(), w, z.get(0));
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), basic[0]), "bow shot = basic: " + TestDummies.dealt(z.get(0)) + " vs " + basic[0]);
            h.assertTrue(mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)) == 2, "sword + treasure lodged: " + mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)));
        }));
        for (int q = 0; q < 3; q++) steps.add(new RpgJobTests.Step(24, () -> RpgCombat.fireRanged(sp, sp.getMainHandItem(), w, z.get(0))));
        steps.add(new RpgJobTests.Step(24, () -> {
            RpgCombat.forceCrit = null;
            h.assertTrue(mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)) == 0, "eight treasures burst: " + mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)));
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(1)), basic[0] * j.trait().def().num("burst")), "burst hits the neighbour (basic × 1.2): "
                    + TestDummies.dealt(z.get(1)) + " vs " + basic[0] * 1.2);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), basic[0] * (4 + 1.2)), "target: four shots + burst: " + TestDummies.dealt(z.get(0)));
            for (Husk x : z) x.discard();
            z.clear();
            RpgJobTests.home(h, sp);
            z.add(RpgJobTests.dummy(h, 4));
            h.assertTrue(JobSkills.press(sp, 0), "골든 볼리 cast");
        }));
        steps.add(new RpgJobTests.Step(22, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 7);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "골든 볼리 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)) == 4, "four treasures lodged: " + mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)));
            // 직업 스킬은 일곱까지만 꽂음 (여덟째 · 터짐은 활 평타로)
            mmorpg.fabric.job.PhantomArcher.lodge(sp, j, z.get(0), 6, sp.getEyePosition());
            h.assertTrue(mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)) == 7, "skills stop at seven: " + mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)));
            z.get(0).discard();
            RpgJobTests.home(h, sp);
            z.set(0, RpgJobTests.dummy(h, 4));
            h.assertTrue(JobSkills.press(sp, 1), "킹스 체인 cast");
        }));
        steps.add(new RpgJobTests.Step(26, () -> {
            double all = RpgJobTests.expected(sp, j, j.skill(1), 4.2);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), all), "킹스 체인 " + TestDummies.dealt(z.get(0)) + " vs " + all);
            Vec3 start = h.absoluteVec(new Vec3(1.5, 2, 1.5));
            h.assertTrue(sp.position().distanceTo(start) >= 0.5, "leapt back: " + sp.position().distanceTo(start));
            z.get(0).discard();
            RpgJobTests.home(h, sp);
            z.set(0, RpgJobTests.dummy(h, 5));
            h.assertTrue(JobSkills.press(sp, 2), "트레저 레인 cast");
        }));
        steps.add(new RpgJobTests.Step(66, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 12.6);
            h.assertTrue(TestDummies.dealt(z.get(0)) >= want * 0.999, "트레저 레인 " + TestDummies.dealt(z.get(0)) + " ≥ " + want);
            z.get(0).discard();
            mmorpg.fabric.job.PhantomArcher.testReset(sp);
            RpgJobTests.home(h, sp);
            z.set(0, RpgJobTests.dummy(h, 6));
            h.assertTrue(JobSkills.press(sp, 3), "킹스 저지먼트 cast");
        }));
        steps.add(new RpgJobTests.Step(40, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(3), 5.6) + RpgJobTests.expected(sp, j, j.skill(3), 11.2 * 1.1);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "킹스 저지먼트 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(mmorpg.fabric.job.PhantomArcher.count(sp, z.get(0)) == 0, "lodged treasures detonated");
            z.get(0).discard();
            RpgJobTests.home(h, sp);
            z.set(0, RpgJobTests.dummy(h, 6));
            h.assertTrue(JobSkills.press(sp, 4), "아스널 게이트 cast");
        }));
        steps.add(new RpgJobTests.Step(104, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 56);
            h.assertTrue(TestDummies.dealt(z.get(0)) >= want * 0.999, "아스널 게이트 " + TestDummies.dealt(z.get(0)) + " ≥ " + want);
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgCombat.forceCrit = null;
            RpgJobTests.cleanup(sp);
            mmorpg.fabric.job.PhantomArcher.testReset(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 2026-11-15 블레이드 레인저 (궁수 2차 반전 — 옛 배틀 아처 대신)

    /**
     * 블레이드 레인저: 4칸 안 평타 = 평타 × 1.2 (쌍검 — 앞 부채꼴 다른 적도 × 0.5 × 1.2) · 10칸 밖 × 0.7 → 트윈 슬래시 (7) · 블레이드 부메랑 (2.8 + 1.4) · 라이징
     * 엣지 (2.1 + 2.1 × 4 + 2.1 — 2026-11-16 옛 블레이드 스톰 대신) · 포지 브레이커 (5.6 + 11.2) · 블레이드 이클립스 (7 × 6 + 14 — 옛 아이언 템페스트 대신, 56 넘게) —
     * 가까운 과녁이라 직업 스킬도 × 1.2
     */
    @GameTest(environment = ENV_BA, maxTicks = 560)
    public void bladerangerSkills(GameTestHelper h) {
        RpgJobTests.floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "bladeranger", Map.of("dex", 50), 50);
        Weapon w = Weapons.weaponFrom("bow", 0, "common");
        RpgJobTests.hold(sp, w);
        Jobs.Job j = Jobs.job("bladeranger");
        double near = 1 + j.trait().def().num("nearBonus");
        List<Husk> z = new ArrayList<>(List.of(RpgJobTests.dummy(h, 2.5)));
        List<RpgJobTests.Step> steps = new ArrayList<>();
        double[] basic = {0};
        steps.add(new RpgJobTests.Step(1, () -> {
            RpgJobTests.home(h, sp);
            RpgCombat.forceCrit = false;
            basic[0] = w.damage() * RpgCombat.powerOf(sp, w) * RpgCombat.basicMult.applyAsDouble(sp, w);
            z.add(RpgJobTests.dummy(h, 3.6)); // 바로 뒤 과녁 (쌍검 베기의 앞 부채꼴 2.5칸 안)
            RpgCombat.fireRanged(sp, sp.getMainHandItem(), w, z.get(0));
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            RpgCombat.forceCrit = null;
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), basic[0] * near), "close bow shot × 1.2: " + TestDummies.dealt(z.get(0)) + " vs " + basic[0] * near);
            double cl = TestDummies.dealt(z.get(1));
            h.assertTrue(RpgJobTests.near(cl, basic[0] * 0.5 * near) || RpgJobTests.near(cl, basic[0] * 0.5), "twin cleave × 0.5 (× 1.2 near): " + cl + " vs " + basic[0] * 0.5);
            for (Husk x : z) x.discard();
            z.clear();
            RpgJobTests.home(h, sp);
            z.add(RpgJobTests.dummy(h, 2.5));
            h.assertTrue(JobSkills.press(sp, 0), "트윈 슬래시 cast");
        }));
        steps.add(new RpgJobTests.Step(20, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 7) * near;
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "트윈 슬래시 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            z.get(0).discard();
            RpgJobTests.home(h, sp);
            z.set(0, RpgJobTests.dummy(h, 4));
            h.assertTrue(JobSkills.press(sp, 1), "블레이드 부메랑 cast");
        }));
        // 부메랑: 교차 (4칸 — 가까움 × 1.2) · 끌려가 돌며 벰 (가까움 × 1.2)
        steps.add(new RpgJobTests.Step(28, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 4.2) * near;
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "블레이드 부메랑 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            z.get(0).discard();
            RpgJobTests.home(h, sp);
            z.set(0, RpgJobTests.dummy(h, 2.5));
            h.assertTrue(JobSkills.press(sp, 2), "라이징 엣지 cast");
        }));
        steps.add(new RpgJobTests.Step(64, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 12.6) * near;
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "라이징 엣지 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            z.get(0).discard();
            RpgJobTests.home(h, sp);
            z.set(0, RpgJobTests.dummy(h, 4));
            h.assertTrue(JobSkills.press(sp, 3), "포지 브레이커 cast");
        }));
        steps.add(new RpgJobTests.Step(40, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(3), 16.8) * near;
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "포지 브레이커 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            z.get(0).discard();
            RpgJobTests.home(h, sp);
            z.set(0, RpgJobTests.dummy(h, 4));
            h.assertTrue(JobSkills.press(sp, 4), "블레이드 이클립스 cast");
        }));
        steps.add(new RpgJobTests.Step(100, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 56) * near;
            h.assertTrue(TestDummies.dealt(z.get(0)) >= want * 0.999, "블레이드 이클립스 " + TestDummies.dealt(z.get(0)) + " ≥ " + want);
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgCombat.forceCrit = null;
            RpgJobTests.cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 트릭스터

    /** 시험 자리에서 (dx, dz) 의 체력 1 몹 (과녁이 아님 — 쓰러짐) */
    static Husk weak(GameTestHelper h, double dx, double dz) {
        Husk m = h.spawnWithNoFreeWill(EntityTypes.HUSK, (float) (4.5 + dx), 2F, (float) (1.5 + dz));
        m.setHealth(1F);
        return m;
    }

    @GameTest(environment = ENV_TR, maxTicks = 600)
    public void tricksterSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "trickster", Map.of("dex", 50), 50);
        Weapon w = Weapons.weaponFrom("dagger", 0, "common");
        RpgJobTests.hold(sp, w);
        Jobs.Job j = Jobs.job("trickster");
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 0, 2.0)));
        List<RpgJobTests.Step> steps = new ArrayList<>();
        double[] mark = {0, 0};
        Husk[] victim = {null};
        // 표식 (2026-12-27 4판): 단검 평타 +1 · 등 뒤에서 +2 (최대 15 — 1차는 5) · 표식 하나당 단검 평타 +1% (이번 평타가 더하기 전의 수)
        steps.add(new RpgJobTests.Step(1, () -> {
            // 앞에서 (과녁은 남쪽을 봄 — 그 남쪽 2칸에서 북쪽을 보고 침): +1 · 표식 0 이라 평타 그대로
            Vec3 front = h.absoluteVec(new Vec3(4.5, 2, 1.5 + 4.0));
            sp.snapTo(front.x, front.y, front.z, 180F, 0F);
            sp.setYHeadRot(180F);
            sp.setDeltaMovement(Vec3.ZERO);
            RpgJobTests.clearStrays(h, z.get(0));
            RpgCombat.forceCrit = false;
            h.assertTrue(!JobTraits3.behind(sp, z.get(0), 120), "in front of the target");
            double base = RpgJobTests.basic(sp, w);
            sp.attack(z.get(0));
            h.assertTrue(JobTraits3.marks(sp, z.get(0)) == 1, "front dagger hit → 1 mark: " + JobTraits3.marks(sp, z.get(0)));
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), base), "no marks → plain basic " + TestDummies.dealt(z.get(0)) + " vs " + base);
            mark[0] = TestDummies.dealt(z.get(0));
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            // 등 뒤에서 (과녁 북쪽 — 시험 자리): 표식 12 → 14 · 평타 × 1.12
            home(h, sp);
            h.assertTrue(JobTraits3.behind(sp, z.get(0), 120), "behind the target");
            JobTraits3.setMarks(sp, z.get(0), 12);
            double base = RpgJobTests.basic(sp, w);
            sp.attack(z.get(0));
            h.assertTrue(JobTraits3.marks(sp, z.get(0)) == 14, "back dagger hit → marks 12 → 14: " + JobTraits3.marks(sp, z.get(0)));
            double got = TestDummies.dealt(z.get(0)) - mark[0];
            h.assertTrue(RpgJobTests.near(got, base * 1.12), "12 marks → basic +12% " + got + " vs " + base * 1.12);
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            sp.attack(z.get(0));
            h.assertTrue(JobTraits3.marks(sp, z.get(0)) == 15, "marks capped at 15: " + JobTraits3.marks(sp, z.get(0)));
            // 표식 옮겨감: 표식 5 인 몹을 단검 평타로 쓰러뜨리면 (쓰러뜨린 평타도 표식 +1 — 맞힘 훅이 쓰러짐보다 먼저) 둘레 6칸의 가장 가까운 과녁에게 6
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 2.0, 3.5));
            victim[0] = weak(h, 0, 2.0);
            RpgJobTests.clearStrays(h, z.get(0), victim[0]);
            JobTraits3.setMarks(sp, victim[0], 5);
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            sp.attack(victim[0]);
            h.assertTrue(victim[0].isRemoved() || !victim[0].isAlive(), "marked mob fell");
        }));
        steps.add(new RpgJobTests.Step(8, () -> {
            h.assertTrue(JobTraits3.marks(sp, z.get(0)) == 7, "marks shifted to the nearest (5 + the killing blow from behind +2): " + JobTraits3.marks(sp, z.get(0)));
            // 섀도 스와프: 표식 14 → 던진 환영이 4틱에 과녁을 꿰뚫음 0.35 (표식 15 — 가득) → 다시 누르면 과녁 등 뒤의 환영과 자리를 바꿔 찌름 (0.2 + 0.6 × 15) × 1.2
            // (= 11.39 · 표식 0) · 과녁을 봄
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2.5));
            RpgJobTests.clearStrays(h, z.get(0));
            JobTraits3.setMarks(sp, z.get(0), 14);
            h.assertTrue(JobSkills.press(sp, 0), "섀도 스와프 cast");
            h.assertTrue(JobRecast.pending(sp, "trickster_swap") && JobSkills.cooldownLeft(sp, "trickster_swap") == 0, "swap recast window · no cooldown yet");
        }));
        steps.add(new RpgJobTests.Step(6, () -> {
            double cut = RpgJobTests.expected(sp, j, j.skill(0), 0.35);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), cut), "섀도 스와프 (환영이 꿰뚫음) " + TestDummies.dealt(z.get(0)) + " vs " + cut);
            h.assertTrue(JobTraits3.marks(sp, z.get(0)) == 15, "swap cut marks +1 (full 15): " + JobTraits3.marks(sp, z.get(0)));
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "trickster rule-colored number");
            h.assertTrue(sp.position().z < z.get(0).getZ(), "still in front before the recast");
        }));
        steps.add(new RpgJobTests.Step(6, () -> {
            h.assertTrue(JobSkills.press(sp, 0), "섀도 스와프 recast (swap)");
            h.assertTrue(sp.position().z > z.get(0).getZ() + 0.6, "swapped behind the target: " + sp.position().z + " vs target " + z.get(0).getZ());
            h.assertTrue(!JobRecast.pending(sp, "trickster_swap") && JobSkills.cooldownLeft(sp, "trickster_swap") > 0, "swap done → cooldown");
        }));
        steps.add(new RpgJobTests.Step(6, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 11.39);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "섀도 스와프 (찌름 — 표식 15 가득 × 1.2) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits3.marks(sp, z.get(0)) == 0, "the stab takes the marks");
            h.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(sp.getYRot() - 180F)) < 45F, "faces the target from behind: " + sp.getYRot());
            // 미라주 대시: 앞 6칸으로 뛰어듦 (지나간 과녁 표식 +1) → 4틱 내려서며 둘레 2.5칸 2.85 (표식 +1) → 다시 누르면 처음 자리로 (시험 자리 둘레 barrier 벽 안 —
            // 0.5 에서 6.5 로)
            z.get(0).discard();
            homeAt(h, sp, 0.5);
            z.set(0, dummy(h, 0, 5.5));
            RpgJobTests.clearStrays(h, z.get(0));
            mark[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "미라주 대시 cast");
        }));
        steps.add(new RpgJobTests.Step(8, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 2.85);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "미라주 대시 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits3.marks(sp, z.get(0)) == 2, "dash marks: passed +1 · landing +1: " + JobTraits3.marks(sp, z.get(0)));
            h.assertTrue(sp.position().z - mark[0] > 5, "dashed ahead: " + (sp.position().z - mark[0]));
            h.assertTrue(JobSkills.press(sp, 1), "미라주 대시 recast (back)");
            h.assertTrue(Math.abs(sp.position().z - mark[0]) < 0.3, "back to the start: " + (sp.position().z - mark[0]));
            // 트윈 리플렉션 (3판): 과녁 앞으로 순간 이동 · 등 뒤 거울에서 거울 속 내가 나옴 — 4 · 14 · 24틱에 앞뒤에서 동시에 벰 (2.0 × 3 · 표식 +2씩) → 28틱 엇갈려 꿰뚫고
            // 나는 등 뒤로 → 34틱 거대한 X 2.55 (= 8.55)
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 3.0));
            RpgJobTests.clearStrays(h, z.get(0));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 2), "트윈 리플렉션 cast");
        }));
        steps.add(new RpgJobTests.Step(26, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 6.0);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "트윈 리플렉션 앞뒤 베기 셋 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits3.marks(sp, z.get(0)) == 6, "twin marks +2 × 3: " + JobTraits3.marks(sp, z.get(0)));
        }));
        steps.add(new RpgJobTests.Step(4, () -> h.assertTrue(sp.position().z > z.get(0).getZ() + 0.6, "passed through to behind the target (28): " + sp.position().z + " vs "
                + z.get(0).getZ())));
        steps.add(new RpgJobTests.Step(6, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 8.55);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "트윈 리플렉션 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            // 팬텀 왈츠 (3판): 태세 — 단검 평타에 환영 베기 50% (치명타 없이 × 1.5) · 표식 +2 (평타 · 환영)
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2.0));
            RpgJobTests.clearStrays(h, z.get(0));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 3), "팬텀 왈츠 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "trickster_waltz"), "waltz stance");
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            double base = RpgJobTests.basic(sp, w);
            sp.attack(z.get(0));
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), base * 1.5), "waltz basic + phantom 50% " + TestDummies.dealt(z.get(0)) + " vs " + base * 1.5);
            h.assertTrue(JobTraits3.marks(sp, z.get(0)) == 3, "waltz basic marks +3 (어느 쪽이든 등 뒤 +2 · 환영 +1): " + JobTraits3.marks(sp, z.get(0)));
        }));
        steps.add(new RpgJobTests.Step(8, () -> {
            // 미러 월드 (3판 — 와일드파이어 피스트와 같은 매커니즘): 표식 11 → 과녁 앞으로 순간 이동해 2틱 벰 6 → 12 · 22 · 32 · 42틱 거울에서 나온 환영 1.5 × 4 (표식 +1씩
            // → 15 가득) → 그동안 평타 한 번 (거울 세계가 쌓음)
            // → 62틱 터짐 (12 + 2 × 15) × 1.2 (= 62.4) + 쌓인 피해 × 0.15 (숫자 따로 — 10틱 뒤)
            JobTraits.testEndStance(sp);
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 3.0));
            RpgJobTests.clearStrays(h, z.get(0));
            JobTraits3.setMarks(sp, z.get(0), 11);
            JobSkills.resetCooldowns(sp);
            mark[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 4), "미러 월드 cast");
            h.assertTrue(sp.position().z - mark[0] > 1.0 && sp.position().z < z.get(0).getZ(), "blinked in front of the target: " + (sp.position().z - mark[0]));
            h.assertTrue(JobTraits10.mirrorStored(z.get(0)) == 0, "mirror world on (nothing stored)");
        }));
        steps.add(new RpgJobTests.Step(4, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 6);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "미러 월드 베기 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits10.mirrorStored(z.get(0)) == 0, "the ult's own slash is not stored: " + JobTraits10.mirrorStored(z.get(0)));
        }));
        steps.add(new RpgJobTests.Step(42, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 12);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "거울 환영 넷 (6 + 1.5 × 4) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits3.marks(sp, z.get(0)) == 15, "mirror clones fill marks 15: " + JobTraits3.marks(sp, z.get(0)));
            h.assertTrue(JobTraits10.mirrorStored(z.get(0)) == 0, "the clones are not stored: " + JobTraits10.mirrorStored(z.get(0)));
        }));
        steps.add(new RpgJobTests.Step(9, () -> {
            // 몹 무적 시간 (마지막 환영 42) 이 지난 55틱에 평타 한 번 — 거울 세계가 그 피해를 쌓음
            mark[1] = TestDummies.dealt(z.get(0));
            sp.attack(z.get(0));
            mark[1] = TestDummies.dealt(z.get(0)) - mark[1];
            h.assertTrue(mark[1] > 0 && Math.abs(JobTraits10.mirrorStored(z.get(0)) - mark[1]) < 1e-3, "basic hit stored: " + JobTraits10.mirrorStored(z.get(0)) + " vs "
                    + mark[1]);
        }));
        steps.add(new RpgJobTests.Step(25, () -> {
            double extra = mark[1] * 0.15 * StatTrees.atkMult(sp) * RpgCombat.dealtMult.applyAsDouble(sp);
            double want = RpgJobTests.expected(sp, j, j.skill(4), 62.4) + mark[1] + extra;
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "미러 월드 (62.4 — 가득 + 평타 + 쌓인 × 0.15) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits3.marks(sp, z.get(0)) == 0, "the burst takes the marks");
            h.assertTrue(JobTraits10.mirrorStored(z.get(0)) == -1, "mirror world gone");
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgCombat.forceCrit = null;
            RpgJobTests.cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 피에로

    /** 시험 자리에서 (dx, dz) 의 허수아비 몬스터 (제자리 — 스크립트 공격은 그대로 · 상자의 칼에 쓰러지지 않게 체력 1000) */
    static RpgMonster scarecrow(GameTestHelper h, double dx, double dz) {
        RpgMonster m = Monsters.spawnAt(h.getLevel(), "scarecrow", h.absoluteVec(new Vec3(4.5 + dx, 2, 1.5 + dz)), 180F);
        h.assertTrue(m != null, "spawn scarecrow");
        m.setNoAi(true);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        m.setHealth(1000F);
        return m;
    }

    @GameTest(environment = ENV_PI, maxTicks = 600)
    public void pierrotSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "pierrot", Map.of("dex", 50, "vit", 50), 50);
        Weapon w = Weapons.weaponFrom("dagger", 0, "common");
        RpgJobTests.hold(sp, w);
        Jobs.Job j = Jobs.job("pierrot");
        List<Husk> z = new ArrayList<>(List.of(dummy(h, 0, 5.5)));
        List<RpgJobTests.Step> steps = new ArrayList<>();
        double[] mark = {0, 0};
        RpgMonster[] mob = {null};
        int[] pops0 = {0};
        // 2026-12-27 쇼타임 (스킬 딜러): 피에로의 단검 평타 ×0.6 — 뺀 몫은 직업 스킬 · 소환물 (jobs.json dps 2.1)
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            Husk t = dummy(h, 0, 2.0);
            RpgJobTests.clearStrays(h, z.get(0), t);
            RpgCombat.forceCrit = false;
            double base = RpgJobTests.basic(sp, w) * 0.6;
            sp.attack(t);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(t), base), "pierrot dagger basic ×0.6 " + TestDummies.dealt(t) + " vs " + base);
            t.discard();
        }));
        // 핸드스프링: 앞 5칸 재주넘기 → 8틱 내려서며 둘레 3칸 2.85 · 맞은 몬스터 도발 (허수아비가 나를 노림). 2026-11-28 받는 피해 −30% 대신 쇼타임의 펑!
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            mob[0] = scarecrow(h, 1.2, 5.0);
            RpgJobTests.clearStrays(h, z.get(0), mob[0]);
            RpgCombat.forceCrit = false;
            mark[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "핸드스프링 cast");
        }));
        steps.add(new RpgJobTests.Step(10, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 2.85);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "핸드스프링 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "pierrot rule-colored number");
            h.assertTrue(sp.position().z - mark[0] > 3.5, "flipped ahead: " + (sp.position().z - mark[0]));
            Monsters.Fight tf = Monsters.fightOf(mob[0]);
            h.assertTrue(tf != null && sp.getUUID().equals(tf.tauntId()), "the landing taunts the monster (it targets me)");
            // 펑!: 몬스터의 공격이 닿으려는 순간 막음 (체력 그대로 · 넉백 없음) → 30틱 투명 · 그동안 오는 공격도 피함
            net.minecraft.world.damagesource.DamageSource src = sp.damageSources().mobAttack(z.get(0));
            JobTraits10.popReset(sp);
            String why = JobTraits10.popBlock(sp, src, 4F);
            h.assertTrue(why == null, "pop can fire on this hit: " + why);
            pops0[0] = JobTraits10.pops(sp); // 도발된 허수아비가 먼저 쳤으면 이미 하나 (그 뒤 popReset 으로 다시 준비)
            RpgMonsterTests.fresh(sp);
            float hp = sp.getHealth();
            boolean hurt = sp.hurtServer(h.getLevel(), src, 4F);
            h.assertTrue(!hurt && sp.getHealth() == hp && JobTraits10.pops(sp) == pops0[0] + 1 && JobTraits10.popped(sp) && sp.hasEffect(MobEffects.INVISIBILITY),
                    "pop dodges the hit: hurt " + hurt + " · hp " + sp.getHealth() + " / " + hp + " · pops " + JobTraits10.pops(sp) + " (was " + pops0[0] + ")");
            h.assertTrue(mmorpg.fabric.vanilla.VanillaCosmetics.handsHidden(sp), "the held dagger vanishes too (hideHands)");
            RpgMonsterTests.fresh(sp);
            h.assertTrue(!sp.hurtServer(h.getLevel(), src, 4F) && sp.getHealth() == hp && JobTraits10.pops(sp) == pops0[0] + 1,
                    "hidden: the next hit misses too (no second pop)");
            h.assertTrue(JobTraits10.popLeft(sp) > 200 && JobTraits10.popLeft(sp) <= 240, "pop again in 12s: " + JobTraits10.popLeft(sp));
            mark[1] = hp;
        }));
        steps.add(new RpgJobTests.Step(40, () -> {
            h.assertTrue(!JobTraits10.popped(sp) && !sp.hasEffect(MobEffects.INVISIBILITY) && !mmorpg.fabric.vanilla.VanillaCosmetics.handsHidden(sp),
                    "reappears after 1.5s (with the dagger)");
            RpgMonsterTests.fresh(sp);
            float hp = sp.getHealth();
            boolean hurt = sp.hurtServer(h.getLevel(), sp.damageSources().mobAttack(z.get(0)), 4F);
            h.assertTrue(hurt && sp.getHealth() < hp && JobTraits10.pops(sp) == pops0[0] + 1, "on cooldown: the hit lands: " + sp.getHealth() + " / " + hp);
            // 벌룬 퍼레이드: 둘레 7칸 과녁 둘 · 허수아비 (풍선 여섯이 나눠 붙음) — 14틱 감음 2.55 (둔화) → 24틱 펑 6.0 (= 8.55) · 도발
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 3.0));
            z.add(dummy(h, 2.5, 3.5));
            mob[0].discard();
            mob[0] = scarecrow(h, -2.0, 3.0);
            RpgJobTests.clearStrays(h, z.get(0), z.get(1), mob[0]);
            h.assertTrue(JobSkills.press(sp, 2), "벌룬 퍼레이드 cast");
        }));
        steps.add(new RpgJobTests.Step(16, () -> {
            double e = RpgJobTests.expected(sp, j, j.skill(2), 1);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), e * 2.55), "balloon tangle " + TestDummies.dealt(x) + " vs " + e * 2.55);
            h.assertTrue(z.get(0).hasEffect(MobEffects.SLOWNESS) && z.get(1).hasEffect(MobEffects.SLOWNESS), "tangled: slowed");
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            double e = RpgJobTests.expected(sp, j, j.skill(2), 1);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), e * 8.55), "벌룬 퍼레이드 " + TestDummies.dealt(x) + " vs " + e * 8.55);
            Monsters.Fight tf = Monsters.fightOf(mob[0]);
            h.assertTrue(tf != null && sp.getUUID().equals(tf.tauntId()), "the pop taunts the monster (it targets me)");
            mob[0].discard();
            // 잭 인 더 박스: 과녁 앞에 상자 (4틱 — 체력 = 내 최대 체력 35%) → 6틱 열림 → 10틱부터 10틱마다 칼 0.95 × 5 (= 4.75)
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 0, 4.5));
            RpgJobTests.clearStrays(h, z.get(0));
            h.assertTrue(JobSkills.press(sp, 0), "잭 인 더 박스 cast");
        }));
        steps.add(new RpgJobTests.Step(8, () -> {
            List<PierrotSummon> boxes = PierrotSummons.bodies(sp, PierrotSummons.BOX);
            h.assertTrue(boxes.size() == 1 && JobTraits10.summons(sp) == 1, "one box: " + PierrotSummons.testState(sp));
            PierrotSummon b = boxes.get(0);
            h.assertTrue(b.getZ() < z.get(0).getZ() && b.distanceTo(z.get(0)) < 2.4, "the box lands in front of the target: " + PierrotSummons.testState(sp));
            h.assertTrue(Math.abs(b.getMaxHealth() - Math.max(10, RpgHealth.maxOf(sp) * 0.35)) < 0.01, "box hp = 35% of my max: " + b.getMaxHealth() + " / "
                    + RpgHealth.maxOf(sp));
            h.assertTrue(b.entityTags().contains("rpg_ally") && b.entityTags().contains(PierrotSummon.TAG), "box tags (ally · summon)");
        }));
        steps.add(new RpgJobTests.Step(46, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 4.75);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "잭 인 더 박스 (칼 다섯) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "pierrot rule-colored number (box knives)");
            PierrotSummon b = PierrotSummons.bodies(sp, PierrotSummons.BOX).get(0);
            // 플레이어의 공격은 막힘
            float bh = b.getHealth();
            b.hurtServer(h.getLevel(), sp.damageSources().playerAttack(sp), 5F);
            h.assertTrue(b.getHealth() == bh, "players cannot hurt the box");
            // 2026-11-28 쇼타임 나눠 받기 (받을 피해의 20% 를 상자가) 는 뺌 (사용자 "받피증을 없애고") → 상자가 서 있어도 내가 다 받고 상자는 그대로 (다음 틱에 봄)
            float hp = sp.getHealth();
            mark[0] = hp - RpgHealth.onLoss(sp, sp.damageSources().mobAttack(z.get(0)), hp, hp - 4F);
            mark[1] = bh;
        }));
        steps.add(new RpgJobTests.Step(2, () -> {
            PierrotSummon b = PierrotSummons.bodies(sp, PierrotSummons.BOX).get(0);
            h.assertTrue(b.getHealth() == mark[1], "no share — the box takes nothing: " + b.getHealth() + " vs " + mark[1]);
            b.discard();
        }));
        steps.add(new RpgJobTests.Step(2, () -> {
            h.assertTrue(JobTraits10.summons(sp) == 0, "box gone: " + PierrotSummons.testState(sp));
            float hp = sp.getHealth();
            double loss = hp - RpgHealth.onLoss(sp, sp.damageSources().mobAttack(z.get(0)), hp, hp - 4F);
            h.assertTrue(loss > 0 && Math.abs(mark[0] - loss) < 1e-3, "no share — the same loss with or without a box: " + mark[0] + " vs " + loss);
            // 몬스터가 상자를 노림: 허수아비 앞에 상자 → 열린 뒤 10틱마다 끌어들임 → 허수아비가 걸음 없이 (제자리) 상자를 침 · 나는 맞지 않음
            z.get(0).discard();
            z.clear();
            home(h, sp);
            mob[0] = scarecrow(h, 0, 4.0);
            RpgJobTests.clearStrays(h, mob[0]);
            JobSkills.resetCooldowns(sp);
            RpgHealth.healFull(sp);
            h.assertTrue(JobSkills.press(sp, 0), "잭 인 더 박스 (허수아비) cast");
        }));
        steps.add(new RpgJobTests.Step(50, () -> {
            List<PierrotSummon> boxes = PierrotSummons.bodies(sp, PierrotSummons.BOX);
            h.assertTrue(boxes.size() == 1, "box: " + PierrotSummons.testState(sp));
            PierrotSummon b = boxes.get(0);
            Monsters.Fight f = Monsters.fightOf(mob[0]);
            h.assertTrue(f != null && f.lure() == b, "the scarecrow is lured to the box: " + (f == null ? "no fight" : String.valueOf(f.lure())));
            h.assertTrue(b.getHealth() < b.getMaxHealth(), "the scarecrow hit the box: " + b.getHealth() + " / " + b.getMaxHealth());
            h.assertTrue(sp.getHealth() >= sp.getMaxHealth() - 1e-3, "not me: " + sp.getHealth() + " / " + sp.getMaxHealth());
            // 상자가 부서짐 (체력이 다함): 색종이 폭죽 — 둘레 3칸 위력 × 0.8 · 보스 아닌 적 기절 (나약함)
            z.add(dummy(h, 1.2, 2.4));
            b.hurtServer(h.getLevel(), mob[0].damageSources().mobAttack(mob[0]), 1000F);
        }));
        steps.add(new RpgJobTests.Step(3, () -> {
            h.assertTrue(PierrotSummons.bodies(sp, PierrotSummons.BOX).isEmpty() && JobTraits10.summons(sp) == 0, "the box broke: " + PierrotSummons.testState(sp));
            double burst = JobSystem.power(sp, j) * 0.8 * StatTrees.atkMult(sp) * RpgCombat.dealtMult.applyAsDouble(sp);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), burst), "box burst " + TestDummies.dealt(z.get(0)) + " vs " + burst);
            h.assertTrue(z.get(0).hasEffect(MobEffects.WEAKNESS), "the burst stuns (not a boss)");
            Monsters.Fight f = Monsters.fightOf(mob[0]);
            h.assertTrue(f == null || f.lure() == null, "the lure ends with the box");
            // 할루시네이트: 커다란 광대 인형 (크기 2 · 체력 80% — 화면 가운데를 가리지 않게 오른쪽으로 · 10틱 내려섬) → 20틱부터 20틱마다 뿅망치 1.14
            for (Husk x : z) x.discard();
            z.clear();
            mob[0].discard();
            home(h, sp);
            z.add(dummy(h, 0, 4.5));
            RpgJobTests.clearStrays(h, z.get(0));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 3), "할루시네이트 cast");
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            List<PierrotSummon> dolls = PierrotSummons.bodies(sp, PierrotSummons.DOLL);
            h.assertTrue(dolls.size() == 1 && JobTraits10.summons(sp) == 1, "one doll: " + PierrotSummons.testState(sp));
            PierrotSummon d = dolls.get(0);
            h.assertTrue(Math.abs(d.getScale() - 2.0) < 1e-3 && Math.abs(d.getMaxHealth() - Math.max(10, RpgHealth.maxOf(sp) * 0.8)) < 0.01, "doll size 2 · hp 80%: "
                    + d.getScale() + " · " + d.getMaxHealth());
            h.assertTrue(Math.abs(d.getX() - sp.getX()) > 0.5, "the doll stands to the side: " + PierrotSummons.testState(sp));
        }));
        steps.add(new RpgJobTests.Step(10, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(3), 1.14);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "할루시네이트 (첫 뿅망치) " + TestDummies.dealt(z.get(0)) + " vs " + want + " "
                    + PierrotSummons.testState(sp));
        }));
        steps.add(new RpgJobTests.Step(20, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(3), 1.14 * 2);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "할루시네이트 (둘째 뿅망치) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            // 직업을 다시 정하면 소환물이 사라짐 → 그랜드 피날레: 둘레 3.5칸에 거대한 상자 넷 (4틱 — 시험 자리 가운데에서 써 barrier 벽 안) → 10틱부터 10틱마다 불꽃
            // 2.5 × 8 → 90틱 대폭죽 18 (= 38) · 상자가 사라짐
            JobSystem.setJob(sp, "pierrot");
            h.assertTrue(JobTraits10.summons(sp) == 0, "job reset clears the summons");
            for (Husk x : z) x.discard();
            z.clear();
            homeAt(h, sp, 4.0);
            z.add(dummy(h, 0, 5.5));
            z.add(dummy(h, -3.0, 2.0));
            RpgJobTests.clearStrays(h, z.toArray(new net.minecraft.world.entity.Entity[0]));
            h.assertTrue(JobSkills.press(sp, 4), "그랜드 피날레 cast");
        }));
        steps.add(new RpgJobTests.Step(8, () -> {
            List<PierrotSummon> boxes = PierrotSummons.bodies(sp, PierrotSummons.FINALE);
            h.assertTrue(boxes.size() == 4 && JobTraits10.summons(sp) == 4, "four giant boxes: " + PierrotSummons.testState(sp));
            for (PierrotSummon b : boxes) h.assertTrue(Math.abs(b.getScale() - 2.2) < 1e-3, "giant box size 2.2: " + b.getScale());
        }));
        steps.add(new RpgJobTests.Step(76, () -> {
            double e = RpgJobTests.expected(sp, j, j.skill(4), 1);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), e * 20), "fireworks 2.5 × 8 " + TestDummies.dealt(x) + " vs " + e * 20);
        }));
        steps.add(new RpgJobTests.Step(10, () -> {
            double e = RpgJobTests.expected(sp, j, j.skill(4), 1);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), e * 38), "그랜드 피날레 " + TestDummies.dealt(x) + " vs " + e * 38);
            h.assertTrue(JobTraits10.summons(sp) == 0, "the boxes are gone after the finale: " + PierrotSummons.testState(sp));
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgCombat.forceCrit = null;
            RpgJobTests.cleanup(sp);
            h.assertTrue(JobTraits10.summons(sp) == 0, "summons cleared on job change");
            for (Husk x : z) x.discard();
            if (mob[0] != null) mob[0].discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 스톰 랜서 — 2026-11-06

    @GameTest(environment = ENV_SL, maxTicks = 640)
    public void stormlancerSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "stormlancer", Map.of("str", 50, "dex", 30), 50);
        Weapon w = Weapons.weaponFrom("lance", 0, "common");
        RpgJobTests.hold(sp, w);
        Jobs.Job j = Jobs.job("stormlancer");
        List<Husk> z = new ArrayList<>();
        List<RpgJobTests.Step> steps = new ArrayList<>();
        double[] mark = {0, 0};
        // 창끝 + 바람: 끝자락 평타 +15% · 바람 +1 → 바람 4 에서 평타를 맞히면 질풍 창 (앞 8칸 — 뒤의 과녁은 날아가 닿는 틱 · 맞은 과녁은 10틱 뒤 · 위력 × 0.6) · 바람 0
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            double r = sp.entityInteractionRange();
            z.add(dummy(h, 0, Math.min(5.6, r - 0.5)));
            z.add(dummy(h, 0, 6.0));
            RpgJobTests.clearStrays(h, z.get(0), z.get(1));
            JobTraits11.setWind(sp, 0);
            h.assertTrue(JobTraits3.edgeHit(sp, z.get(0), 1.0), "edge distance (reach " + r + ")");
            double base = RpgJobTests.basic(sp, w);
            sp.attack(z.get(0));
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), base * 1.15), "storm lancer edge +15% " + TestDummies.dealt(z.get(0)) + " vs " + base * 1.15);
            h.assertTrue(JobTraits11.wind(sp) == 1, "edge hit wind +1: " + JobTraits11.wind(sp));
            mark[0] = TestDummies.dealt(z.get(0));
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            JobTraits11.setWind(sp, 4);
            double base = RpgJobTests.basic(sp, w);
            sp.attack(z.get(0));
            h.assertTrue(JobTraits11.wind(sp) == 0, "full wind → the gust uses it all: " + JobTraits11.wind(sp));
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)) - mark[0], base * 1.15), "gust swing (edge basic) " + (TestDummies.dealt(z.get(0)) - mark[0]));
            mark[0] = TestDummies.dealt(z.get(0));
        }));
        steps.add(new RpgJobTests.Step(13, () -> {
            double g = JobSystem.power(sp, j) * 0.6 * StatTrees.atkMult(sp) * RpgCombat.dealtMult.applyAsDouble(sp);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(1)), g), "질풍 창 (뒤의 과녁) " + TestDummies.dealt(z.get(1)) + " vs " + g);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)) - mark[0], g), "질풍 창 (맞은 과녁 — 10틱 뒤) " + (TestDummies.dealt(z.get(0)) - mark[0]) + " vs " + g);
            RpgCombat.forceCrit = null;
            for (Husk x : z) x.discard();
            z.clear();
            // 크로스 게일: 두 바람 창이 엇갈리는 창끝 (6칸 앞 — 벽 앞) 의 과녁은 셋 다 맞음 (2 · 2 → 26 엇갈림 3.25)
            home(h, sp);
            z.add(dummy(h, 0, 6.0));
            RpgJobTests.clearStrays(h, z.get(0));
            JobTraits3.setMomentum(sp, false);
            h.assertTrue(JobSkills.press(sp, 0), "크로스 게일 cast");
        }));
        steps.add(new RpgJobTests.Step(18, () -> {
            double two = RpgJobTests.expected(sp, j, j.skill(0), 4.0);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), two), "크로스 게일 바람 창 둘 " + TestDummies.dealt(z.get(0)) + " vs " + two);
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 7.25);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "크로스 게일 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "storm lancer rule-colored number");
            // 게일 드라이브: 0.5 에서 앞 6칸을 꿰뚫고 지나감 (2.5칸 과녁 — 지나갈 때 1.45) → 다시 누르면 돌아서 바람 창 2.9 (과녁을 봄)
            z.get(0).discard();
            homeAt(h, sp, 0.5);
            z.set(0, dummy(h, 0, 2.5));
            RpgJobTests.clearStrays(h, z.get(0));
            JobTraits3.setMomentum(sp, false);
            mark[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "게일 드라이브 cast");
        }));
        steps.add(new RpgJobTests.Step(11, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 1.45);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "게일 드라이브 (지나감) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.position().z - mark[0] > 4.5, "drove through: " + (sp.position().z - mark[0]));
            h.assertTrue(JobRecast.pending(sp, "stormlancer_drive") && JobSkills.cooldownLeft(sp, "stormlancer_drive") == 0, "drive recast window · no cooldown yet");
            h.assertTrue(JobSkills.press(sp, 1), "게일 드라이브 recast (lance back)");
        }));
        steps.add(new RpgJobTests.Step(8, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 4.35);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "게일 드라이브 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(sp.getYRot() - 180F)) < 45F, "turned back to the passed target: " + sp.getYRot());
            h.assertTrue(!JobRecast.pending(sp, "stormlancer_drive") && JobSkills.cooldownLeft(sp, "stormlancer_drive") > 0, "drive done → cooldown");
            // 템페스트 드릴: 앞 3칸 과녁 — 6 · 16 · 26 갈아냄 3.0 × 3 → 36 터짐 4.05 (= 13.05) · 그동안 느려짐
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 3.0));
            RpgJobTests.clearStrays(h, z.get(0));
            JobTraits3.setMomentum(sp, false);
            h.assertTrue(JobSkills.press(sp, 2), "템페스트 드릴 cast");
        }));
        steps.add(new RpgJobTests.Step(10, () -> h.assertTrue(sp.hasEffect(MobEffects.SLOWNESS), "drilling slows the lancer")));
        steps.add(new RpgJobTests.Step(30, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 13.05);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "템페스트 드릴 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(!sp.hasEffect(MobEffects.SLOWNESS), "the slow ends with the burst");
            // 렌딩 게일: 앞 2.5칸 과녁에 바람 창 둘 (2틱) → 평타 하나 (+1 = 셋) → 다시 누르면 뽑아 찢음 (2.175 × 3)
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2.5));
            RpgJobTests.clearStrays(h, z.get(0));
            h.assertTrue(JobSkills.press(sp, 3), "렌딩 게일 cast");
            h.assertTrue(JobTraits11.rendOn(sp) && JobRecast.pending(sp, "stormlancer_rend"), "rend open (recast window)");
        }));
        steps.add(new RpgJobTests.Step(4, () -> h.assertTrue(JobTraits11.spears(sp, z.get(0)) == 2, "two wind spears stuck: " + JobTraits11.spears(sp, z.get(0)))));
        steps.add(new RpgJobTests.Step(8, () -> {
            RpgCombat.forceCrit = false;
            mark[0] = RpgJobTests.basic(sp, w);
            sp.attack(z.get(0));
            RpgCombat.forceCrit = null;
            h.assertTrue(JobTraits11.spears(sp, z.get(0)) == 3, "a lance basic adds a spear: " + JobTraits11.spears(sp, z.get(0)));
            h.assertTrue(JobSkills.press(sp, 3), "렌딩 게일 recast (rip)");
        }));
        // 뽑음은 2틱 뒤지만 같은 틱의 평타가 남긴 무적 시간 (10틱) 뒤에 들어감 (Kit.reserveHit)
        steps.add(new RpgJobTests.Step(12, () -> {
            double want = mark[0] + RpgJobTests.expected(sp, j, j.skill(3), 2.175 * 3);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "렌딩 게일 (평타 + 창 셋) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits11.spears(sp, z.get(0)) == 0 && !JobTraits11.rendOn(sp), "spears ripped out · rend closed");
            // 아이 오브 더 스톰: 앞 4칸 과녁 (겨눈 적) 에 폭풍의 눈 — 14 · 24 · 34 · 44 · 54 찌름 6 × 5 → 70 터짐 28 (= 58) · 밀 수 있는 과녁은 띄워 돌림
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 4.0));
            Husk loose = dummy(h, 1.5, 4.5);
            loose.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
            z.add(loose);
            RpgJobTests.clearStrays(h, z.get(0), loose);
            JobTraits3.setMomentum(sp, false);
            mark[1] = loose.getY();
            h.assertTrue(JobSkills.press(sp, 4), "아이 오브 더 스톰 cast");
        }));
        steps.add(new RpgJobTests.Step(40, () -> h.assertTrue(z.get(1).getY() > mark[1] + 0.8, "the storm lifts a loose target: " + (z.get(1).getY() - mark[1]))));
        steps.add(new RpgJobTests.Step(36, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 58);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "아이 오브 더 스톰 " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgCombat.forceCrit = null;
            RpgJobTests.cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 드라군 — 2026-11-06

    @GameTest(environment = ENV_DG, maxTicks = 640)
    public void dragoonSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "dragoon", Map.of("str", 50, "dex", 30), 50);
        Weapon w = Weapons.weaponFrom("lance", 0, "common");
        RpgJobTests.hold(sp, w);
        Jobs.Job j = Jobs.job("dragoon");
        List<Husk> z = new ArrayList<>();
        List<RpgJobTests.Step> steps = new ArrayList<>();
        double[] mark = {0, 0};
        // 비상: 높이 1칸당 +5% (6칸까지 +30%) · 직업 스킬로 떠 있는 동안 받는 피해 −30% · 드래곤폴로 하늘에 있는 동안 받지 않음
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            z.add(dummy(h, 0, 2.5));
            RpgJobTests.clearStrays(h, z.get(0));
            h.assertTrue(Math.abs(JobTraits11.heightMult(j, 4) - 1.2) < 1e-9 && Math.abs(JobTraits11.heightMult(j, 10) - 1.3) < 1e-9
                    && JobTraits11.heightMult(Jobs.job("lancer"), 5) == 1, "비상 height bonus +5% per block · cap 6 blocks");
            double none = RpgHealth.sourceReduce.applyAsDouble(sp, sp.damageSources().mobAttack(z.get(0)));
            JobTraits11.airFor(sp, 20);
            double air = RpgHealth.sourceReduce.applyAsDouble(sp, sp.damageSources().mobAttack(z.get(0)));
            JobTraits11.immuneFor(sp, 20);
            double sky = RpgHealth.sourceReduce.applyAsDouble(sp, sp.damageSources().mobAttack(z.get(0)));
            h.assertTrue(none == 0 && Math.abs(air - 0.3) < 1e-9 && Math.abs(sky - 1) < 1e-9, "비상 guard: ground 0 · air 0.3 · sky 1: " + none + " / " + air + " / " + sky);
            JobSystem.setJob(sp, "dragoon");
            h.assertTrue(RpgHealth.sourceReduce.applyAsDouble(sp, sp.damageSources().mobAttack(z.get(0))) == 0 && JobTraits11.gaugeOf(sp) == 0, "job reset clears 비상");
            // 웜테일: 2.5칸 과녁 — 6 휩쓸기 2.9 → 따라 뛰어 18 내리꽂기 4.35 × 높이 덤
            h.assertTrue(JobSkills.press(sp, 0), "웜테일 cast");
        }));
        steps.add(new RpgJobTests.Step(10, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 2.9);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "웜테일 휩쓸기 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits11.airborne(sp), "hopping after the sweep (비상)");
            // 2026-11-13 변신: 스킬을 쓰는 동안 사람은 사라지고 용이 함 (DragonForm)
            h.assertTrue(mmorpg.fabric.job.DragonForm.active(sp) && sp.hasEffect(MobEffects.INVISIBILITY), "웜테일: the dragoon turned into the dragon (invisible)");
        }));
        steps.add(new RpgJobTests.Step(14, () -> {
            double hm = JobTraits11.lastHeightMult(sp);
            double want = RpgJobTests.expected(sp, j, j.skill(0), 2.9 + 4.35 * hm);
            h.assertTrue(hm > 1.0, "the slam has a height bonus: " + hm);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "웜테일 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            // 하이 점프: 곧장 솟구침 (천장 아래까지) · 떠 있음 (비상) → 다시 누르면 겨눈 과녁 앞으로 내리꽂음 4.35 × 높이 덤
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 3.5));
            RpgJobTests.clearStrays(h, z.get(0));
            mark[0] = sp.getY();
            mark[1] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "하이 점프 cast");
        }));
        steps.add(new RpgJobTests.Step(14, () -> {
            h.assertTrue(sp.getY() - mark[0] > 0.8 && JobTraits11.airborne(sp) && JobRecast.pending(sp, "dragoon_jump"), "rose and hovers: " + (sp.getY() - mark[0]));
            h.assertTrue(TestDummies.dealt(z.get(0)) == 0, "no damage while hovering");
            sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, z.get(0).position());
            h.assertTrue(JobSkills.press(sp, 1), "하이 점프 recast (dive)");
        }));
        steps.add(new RpgJobTests.Step(9, () -> {
            double hm = JobTraits11.lastHeightMult(sp);
            double want = RpgJobTests.expected(sp, j, j.skill(1), 4.35 * hm);
            h.assertTrue(hm > 1.0, "the dive has a height bonus: " + hm);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "하이 점프 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.getY() - mark[0] < 0.4 && sp.position().z - mark[1] > 1.0, "dove down toward the target: " + (sp.getY() - mark[0]) + " / "
                    + (sp.position().z - mark[1]));
            // 임페일: 밀 수 있는 과녁 — 6 꿰뚫음 2.6 → 머리 위로 들어 올림 → 20 앞 땅에 내리꽂음 10.45 (= 13.05)
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2.5));
            z.get(0).getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
            RpgJobTests.clearStrays(h, z.get(0));
            mark[1] = z.get(0).getY();
            h.assertTrue(JobSkills.press(sp, 2), "임페일 cast");
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 2.6);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "임페일 꿰뚫음 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(z.get(0).getY() > mark[1] + 1.0, "the skewered target is lifted: " + (z.get(0).getY() - mark[1]));
        }));
        steps.add(new RpgJobTests.Step(11, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 13.05);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "임페일 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(z.get(0).getY() - mark[1] < 1.0, "slammed down: " + (z.get(0).getY() - mark[1]));
            // 드래곤 브레스: 14 앞 부채꼴 (9칸 · 70°) 17.4 — 뒤의 과녁은 맞지 않음
            z.get(0).discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 0, 3.0));
            z.add(dummy(h, 2.5, 5.0));
            z.add(dummy(h, 0, -1.0));
            RpgJobTests.clearStrays(h, z.toArray(new net.minecraft.world.entity.Entity[0]));
            h.assertTrue(JobSkills.press(sp, 3), "드래곤 브레스 cast");
        }));
        steps.add(new RpgJobTests.Step(24, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(3), 17.4);
            for (int i = 0; i < 2; i++) {
                h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(i)), want), "드래곤 브레스 (부채꼴 " + i + ") " + TestDummies.dealt(z.get(i)) + " vs " + want);
            }
            h.assertTrue(TestDummies.dealt(z.get(2)) == 0, "behind the dragoon: no breath");
            // 드래곤폴: 하늘로 솟구쳐 (그동안 받는 피해 없음) 4칸 앞 과녁 앞으로 내리꽂음 — 46 둘레 4칸 40 · 그 밖 24 (× 높이 덤) → 56 불기둥 18
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 0, 4.0));
            z.add(dummy(h, -4.0, -1.0));
            RpgJobTests.clearStrays(h, z.toArray(new net.minecraft.world.entity.Entity[0]));
            h.assertTrue(JobSkills.press(sp, 4), "드래곤폴 cast");
        }));
        steps.add(new RpgJobTests.Step(26, () -> h.assertTrue(JobTraits11.immune(sp), "untouchable in the sky")));
        steps.add(new RpgJobTests.Step(36, () -> {
            double hm = JobTraits11.lastHeightMult(sp);
            double inner = RpgJobTests.expected(sp, j, j.skill(4), 40 * hm + 18);
            double outer = RpgJobTests.expected(sp, j, j.skill(4), 24 * hm + 18);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), inner), "드래곤폴 (안쪽) " + TestDummies.dealt(z.get(0)) + " vs " + inner);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(1)), outer), "드래곤폴 (바깥) " + TestDummies.dealt(z.get(1)) + " vs " + outer);
            h.assertTrue(!JobTraits11.immune(sp), "landed (no longer untouchable)");
            h.assertTrue(mmorpg.fabric.job.DragonForm.active(sp), "드래곤폴: still the dragon while the pillars rise");
        }));
        // 변신이 끝남: 불기둥 뒤 (끝 + 남는 틈) 사람으로 · 투명이 걷힘
        steps.add(new RpgJobTests.Step(30, () -> h.assertTrue(!mmorpg.fabric.job.DragonForm.active(sp) && !sp.hasEffect(MobEffects.INVISIBILITY),
                "back to the person after the skill (visible)")));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgCombat.forceCrit = null;
            RpgJobTests.cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 소울 리퍼 — 2026-11-06

    @GameTest(environment = ENV_SR, maxTicks = 900)
    public void soulreaperSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "soulreaper", Map.of("dex", 50, "int", 30), 50);
        Weapon w = Weapons.weaponFrom("scythe", 0, "common");
        RpgJobTests.hold(sp, w);
        Jobs.Job j = Jobs.job("soulreaper");
        List<Husk> z = new ArrayList<>();
        List<RpgJobTests.Step> steps = new ArrayList<>();
        double[] mark = {0, 0};
        // 리핑 크레센트: 앞 3.5칸을 내달려 4 · 14 둘레 3.4칸을 벰 (3.125 × 2) — 맞힌 적마다 영혼 +1
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            z.add(dummy(h, 0, 2.5));
            RpgJobTests.clearStrays(h, z.get(0));
            JobTraits3.setSouls(sp, 0);
            mark[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 0), "리핑 크레센트 cast");
        }));
        steps.add(new RpgJobTests.Step(8, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 3.125);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "리핑 크레센트 첫 바퀴 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.position().z - mark[0] > 2.5, "dashed forward: " + (sp.position().z - mark[0]));
            h.assertTrue(JobTraits3.souls(sp) == 1, "job hit → soul +1: " + JobTraits3.souls(sp));
        }));
        steps.add(new RpgJobTests.Step(10, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 6.25);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "리핑 크레센트 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits3.souls(sp) == 2, "two job hits → 2 souls: " + JobTraits3.souls(sp));
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "soul reaper rule-colored number");
            // 영혼 해방: 영혼 14 에서 직업 스킬이 맞으면 15 → 망령 여섯이 둘레 8칸 적 (가까운 순) 에게 나눠 박힘 (위력 × 0.6 씩) · 체력 10% 회복 · 영혼 0
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 2.5));
            z.add(dummy(h, -6.0, 0.0));
            RpgJobTests.clearStrays(h, z.get(0), z.get(1));
            JobSkills.resetCooldowns(sp);
            JobTraits3.setSouls(sp, 14);
            sp.setHealth(sp.getMaxHealth() * 0.5F);
            mark[1] = sp.getHealth();
            h.assertTrue(JobSkills.press(sp, 0), "리핑 크레센트 (영혼 14) cast");
        }));
        steps.add(new RpgJobTests.Step(8, () -> {
            h.assertTrue(JobTraits3.souls(sp) == 0, "15 souls → released (0): " + JobTraits3.souls(sp));
            h.assertTrue(sp.getHealth() - mark[1] >= sp.getMaxHealth() * 0.1 - 0.01, "release heals 10%: " + (sp.getHealth() - mark[1]));
        }));
        steps.add(new RpgJobTests.Step(20, () -> {
            double g = JobSystem.power(sp, j) * 0.6 * 3 * StatTrees.atkMult(sp) * RpgCombat.dealtMult.applyAsDouble(sp);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(1)), g), "망령 셋 (먼 과녁) " + TestDummies.dealt(z.get(1)) + " vs " + g);
            for (Husk x : z) x.discard();
            z.clear();
            // 엄브럴 트레스패스: 4칸 앞 과녁에 스며들어 (2틱) 몸속에 숨음 (받는 피해 없음 · 보이지 않음 · 따라 붙음) → 18 건너편으로 찢고 나오며 3.75 · 체력 6% 회복
            home(h, sp);
            z.add(dummy(h, 0, 4.0));
            RpgJobTests.clearStrays(h, z.get(0));
            JobTraits3.setSouls(sp, 0);
            sp.setHealth(sp.getMaxHealth() * 0.5F);
            mark[1] = sp.getHealth();
            h.assertTrue(JobSkills.press(sp, 1), "엄브럴 트레스패스 cast");
        }));
        steps.add(new RpgJobTests.Step(8, () -> {
            h.assertTrue(sp.hasEffect(MobEffects.INVISIBILITY) && JobTraits3.ghost(sp), "inside the target: invisible · no damage taken");
            h.assertTrue(RpgHealth.sourceReduce.applyAsDouble(sp, sp.damageSources().mobAttack(z.get(0))) == 1, "inside: damage blocked");
            h.assertTrue(sp.position().distanceTo(z.get(0).position()) < 1.2, "rides inside the target: " + sp.position().distanceTo(z.get(0).position()));
            h.assertTrue(TestDummies.dealt(z.get(0)) == 0, "no damage before bursting out");
        }));
        steps.add(new RpgJobTests.Step(14, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 3.75);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "엄브럴 트레스패스 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.position().z - z.get(0).position().z > 0.8, "burst out on the far side: " + (sp.position().z - z.get(0).position().z));
            h.assertTrue(!sp.hasEffect(MobEffects.INVISIBILITY), "visible again");
            h.assertTrue(sp.getHealth() - mark[1] >= sp.getMaxHealth() * 0.06 - 0.01, "trespass heals 6%: " + (sp.getHealth() - mark[1]));
            z.get(0).discard();
            z.clear();
            // 바운티풀 하베스트: 둘레 6칸 과녁 둘에 영혼 줄 — 10 · 20 · 30 · 40 빨아들임 1.0 → 50 뜯어냄 4.0 (= 8) · 그동안 흡혈 두 배 · 느려짐
            home(h, sp);
            z.add(dummy(h, 0, 3.0));
            z.add(dummy(h, 3.0, 1.5));
            RpgJobTests.clearStrays(h, z.get(0), z.get(1));
            JobTraits3.setSouls(sp, 0);
            mark[0] = sp.getAttribute(Attributes.MOVEMENT_SPEED).getValue();
            h.assertTrue(JobSkills.press(sp, 2), "바운티풀 하베스트 cast");
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            h.assertTrue(JobTraits12.harvesting(sp), "harvesting (channel)");
            double now = sp.getAttribute(Attributes.MOVEMENT_SPEED).getValue();
            h.assertTrue(now < mark[0] * 0.6, "slowed while harvesting: " + now + " vs " + mark[0]);
            double want = RpgJobTests.expected(sp, j, j.skill(2), 1.0);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), want), "하베스트 첫 빨아들임 " + TestDummies.dealt(x) + " vs " + want);
        }));
        steps.add(new RpgJobTests.Step(42, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 8.0);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), want), "바운티풀 하베스트 " + TestDummies.dealt(x) + " vs " + want);
            h.assertTrue(!JobTraits12.harvesting(sp), "harvest over");
            double now = sp.getAttribute(Attributes.MOVEMENT_SPEED).getValue();
            h.assertTrue(now > mark[0] * 0.95, "speed back: " + now + " vs " + mark[0]);
            for (Husk x : z) x.discard();
            z.clear();
            // 스펙트럴 사이스 (2026-11-07 3판 — 랜턴 오브 소울즈 대신): 8초 평타 사거리 +1.5 · 낫 넓게 베기 6.75칸 (2026-11-27 평타 범위 × 1.35) · 50% · 영혼 낫 모습 (평타 범위 6.75칸) · 처치마다 +1초
            // (최대 4초)
            home(h, sp);
            z.add(dummy(h, 0, 2.0));
            z.add(dummy(h, 0, 4.5));
            RpgJobTests.clearStrays(h, z.get(0), z.get(1));
            JobTraits3.setSouls(sp, 0);
            h.assertTrue(JobSkills.press(sp, 3), "스펙트럴 사이스 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "soulreaper_scythe") && JobTraits.stanceTotal(sp) == 160, "scythe stance 8 s: " + JobTraits.stanceTotal(sp));
            h.assertTrue(Math.abs(JobTraits.reachBonus(sp) - 1.5) < 1e-9, "reach +1.5: " + JobTraits.reachBonus(sp));
            double[] sw = WeaponTraits.sweepMod.mod(sp, w);
            h.assertTrue(sw != null && Math.abs(sw[0] - 6.75) < 1e-9 && Math.abs(sw[1] - 0.5) < 1e-9, "sweep 6.75 blocks (2026-11-27 × 1.35) · 50%: " + java.util.Arrays.toString(sw));
            h.assertTrue("soulreaper_scythe".equals(SwingLook.testKey(sp)), "spectral scythe look " + SwingLook.testKey(sp));
            RpgCombat.forceCrit = false;
            sp.attack(z.get(0));
            h.assertTrue(TestDummies.dealt(z.get(0)) > 0, "scythe swing hits");
        }));
        steps.add(new RpgJobTests.Step(3, () -> {
            h.assertTrue(TestDummies.dealt(z.get(1)) > 0, "spectral scythe reaches 4.5 blocks: " + TestDummies.dealt(z.get(1)));
            for (Husk x : z) x.discard();
            z.clear();
            // 처치마다 +1초 (다섯을 쓰러뜨려도 4초까지)
            for (int i = 0; i < 5; i++) {
                Husk m = mortal(h, -2.0 + i, 3.0, 5F);
                m.hurtServer(h.getLevel(), sp.damageSources().playerAttack(sp), 50F);
                h.assertTrue(!m.isAlive(), "kill " + i);
                m.discard();
            }
            h.assertTrue(JobTraits12.scytheExtra(sp) == 80 && JobTraits.stanceTotal(sp) == 240, "kills extend +4 s at most: " + JobTraits12.scytheExtra(sp) + " · "
                    + JobTraits.stanceTotal(sp));
            JobSystem.setJob(sp, "soulreaper");
            h.assertTrue(!JobTraits.stanceOn(sp, "soulreaper_scythe") && JobTraits.reachBonus(sp) == 0 && WeaponTraits.sweepMod.mod(sp, w) == null,
                    "job reset ends the spectral scythe");
            // 페일 하베스트: 20 · 30 둘레 9칸 휩쓸기 14 (적 하나당 체력 2% 회복) → 46 둘레 6칸 내리꽂기 22 — 바깥 과녁은 7.1칸 (시험 자리 안: 7.5칸 앞 z 9 는
            // barrier 벽 속이라 숨막힘 1 × 2 가 더해졌음, CI 42163433947)
            homeAt(h, sp, 0.5);
            z.add(dummy(h, 0, 2.0));
            z.add(dummy(h, 0, 6.1));
            RpgJobTests.clearStrays(h, z.get(0), z.get(1));
            JobTraits3.setSouls(sp, 0);
            sp.setHealth(sp.getMaxHealth() * 0.5F);
            mark[1] = sp.getHealth();
            h.assertTrue(JobSkills.press(sp, 4), "페일 하베스트 cast");
        }));
        steps.add(new RpgJobTests.Step(24, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 14);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), want), "페일 하베스트 첫 휩쓸기 " + TestDummies.dealt(x) + " vs " + want);
        }));
        steps.add(new RpgJobTests.Step(10, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 28);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), want), "페일 하베스트 휩쓸기 둘 " + TestDummies.dealt(x) + " vs " + want);
            h.assertTrue(sp.getHealth() - mark[1] >= sp.getMaxHealth() * 0.08 - 0.05, "sweeps heal 2% per target: " + (sp.getHealth() - mark[1]));
        }));
        steps.add(new RpgJobTests.Step(16, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 50);
            double outer = RpgJobTests.expected(sp, j, j.skill(4), 28);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "페일 하베스트 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(1)), outer), "outside the slam (7.1) " + TestDummies.dealt(z.get(1)) + " vs " + outer);
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgCombat.forceCrit = null;
            RpgJobTests.cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 엑시큐셔너 — 2026-11-06

    /** 쓰러질 수 있는 과녁 (최대 체력 1024 · 체력 hp · 방어 0 · 밀려나지 않음) */
    static Husk mortal(GameTestHelper h, double dx, double dz, float hp) {
        Husk m = h.spawnWithNoFreeWill(EntityTypes.HUSK, (float) (4.5 + dx), 2F, (float) (1.5 + dz));
        m.setNoAi(true);
        m.setSilent(true);
        m.getAttribute(Attributes.ARMOR).setBaseValue(0);
        m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
        m.setHealth(hp);
        return m;
    }

    @GameTest(environment = ENV_EX, maxTicks = 900)
    public void executionerSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "executioner", Map.of("dex", 50, "int", 30), 50);
        Weapon w = Weapons.weaponFrom("scythe", 0, "common");
        RpgJobTests.hold(sp, w);
        Jobs.Job j = Jobs.job("executioner");
        List<Husk> z = new ArrayList<>();
        Husk[] mob = {null};
        List<RpgJobTests.Step> steps = new ArrayList<>();
        double[] mark = {0, 0, 0};
        int[] execs = {0, 0, 0};
        // 헤드헌트 (2026-11-07 3판): 6 앞 4.5칸 적 하나를 가로로 벰 (4.0) — 잃은 체력 10% 마다 +5% (처형 덤) → 14틱 뒤부터 다시 누르면 X (+3 — 2.25) · 선고 표식
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            z.add(dummy(h, 0, 2.5));
            RpgJobTests.clearStrays(h, z.get(0));
            h.assertTrue(Math.abs(JobTraits12.thresholdOf(sp) - 0.15) < 1e-9, "처형 기준 15%: " + JobTraits12.thresholdOf(sp));
            h.assertTrue(JobSkills.press(sp, 0), "헤드헌트 cast");
        }));
        steps.add(new RpgJobTests.Step(4, () -> z.get(0).setHealth(512F))); // 잃은 체력 50% → 처형 덤 +25%
        steps.add(new RpgJobTests.Step(6, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 4.0 * 1.25);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "헤드헌트 (잃은 체력 50%) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobRecast.pending(sp, "executioner_headhunt") && !JobTraits12.condemned(sp, z.get(0)), "X window open · no mark yet");
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "executioner rule-colored number");
            mark[0] = TestDummies.dealt(z.get(0));
        }));
        steps.add(new RpgJobTests.Step(5, () -> {
            z.get(0).setHealth(512F);
            h.assertTrue(JobSkills.press(sp, 0), "헤드헌트 X (다시 누름)");
        }));
        steps.add(new RpgJobTests.Step(4, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 2.25 * 1.25);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)) - mark[0], want), "헤드헌트 X " + (TestDummies.dealt(z.get(0)) - mark[0]) + " vs " + want);
            h.assertTrue(JobTraits12.condemned(sp, z.get(0)), "condemned (skull mark)");
            h.assertTrue(!JobRecast.pending(sp, "executioner_headhunt") && JobSkills.cooldownLeft(sp, "executioner_headhunt") > 0, "X closes the window → cooldown");
            // 선고 표식 +10% (과녁은 체력 가득 — 처형 덤 없음)
            mark[0] = TestDummies.dealt(z.get(0));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 0), "헤드헌트 (선고) cast");
        }));
        steps.add(new RpgJobTests.Step(10, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 4.0 * 1.1);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)) - mark[0], want), "헤드헌트 (선고 +10%) " + (TestDummies.dealt(z.get(0)) - mark[0]) + " vs " + want);
            for (Husk x : z) x.discard();
            z.clear();
            JobRecast.clear(sp);
            // 처형: 체력 15% 아래 (보스 아님) 는 한 방에 쓰러짐 → 그 스킬의 재사용 대기 초기화 · X 창은 닫힘
            home(h, sp);
            mob[0] = mortal(h, 0, 2.5, 140F);
            RpgJobTests.clearStrays(h, mob[0]);
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 0), "헤드헌트 (처형) cast");
        }));
        steps.add(new RpgJobTests.Step(10, () -> {
            h.assertTrue(!mob[0].isAlive(), "executed");
            h.assertTrue(JobSkills.cooldownLeft(sp, "executioner_headhunt") == 0 && !JobRecast.pending(sp, "executioner_headhunt"), "kill → headhunt reset · X window closed: "
                    + JobSkills.cooldownLeft(sp, "executioner_headhunt"));
            mob[0].discard();
            // 레이븐 시프트: 4칸 앞 과녁의 건너편으로 까마귀 떼가 되어 날아감 (보이지 않음 · 피해 받지 않음) → 8 베어 올림 3.75 → 다음 직업 스킬 +20%
            home(h, sp);
            z.add(dummy(h, 0, 4.0));
            RpgJobTests.clearStrays(h, z.get(0));
            JobSkills.resetCooldowns(sp);
            mark[0] = z.get(0).position().z;
            h.assertTrue(JobSkills.press(sp, 1), "레이븐 시프트 cast");
        }));
        steps.add(new RpgJobTests.Step(4, () -> {
            h.assertTrue(JobTraits12.ravenFlying(sp) && sp.hasEffect(MobEffects.INVISIBILITY), "flying as ravens (invisible)");
            h.assertTrue(RpgHealth.sourceReduce.applyAsDouble(sp, sp.damageSources().mobAttack(z.get(0))) == 1, "no damage while flying");
            h.assertTrue(TestDummies.dealt(z.get(0)) == 0, "no damage before landing");
        }));
        steps.add(new RpgJobTests.Step(7, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 3.75);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "레이븐 시프트 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.position().z - mark[0] > 0.8, "landed behind the target: " + (sp.position().z - mark[0]));
            h.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(sp.getYRot() - 180F)) < 45F, "turned toward the target: " + sp.getYRot());
            h.assertTrue(!JobTraits12.ravenFlying(sp) && !sp.hasEffect(MobEffects.INVISIBILITY), "visible again");
            h.assertTrue(JobTraits12.stalkPending(sp), "next job skill +20% waiting");
            mark[1] = TestDummies.dealt(z.get(0));
            h.assertTrue(JobSkills.press(sp, 0), "헤드헌트 (레이븐 시프트 뒤) cast");
        }));
        steps.add(new RpgJobTests.Step(9, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 4.0 * 1.2);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)) - mark[1], want), "헤드헌트 (+20%) " + (TestDummies.dealt(z.get(0)) - mark[1]) + " vs " + want);
            h.assertTrue(!JobTraits12.stalkPending(sp), "raven bonus used");
            z.get(0).discard();
            z.clear();
            JobRecast.clear(sp);
            // 체인 오브 저지먼트: 5칸 앞 과녁을 땅의 사슬 넷이 묶음 (4 — 1초) → 땅을 타고 달려온 세로 검기가 22 목을 벰 8 × (1 + 잃은 체력 × 0.5) × 처형 덤
            home(h, sp);
            z.add(dummy(h, 0, 5.0));
            RpgJobTests.clearStrays(h, z.get(0));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 2), "체인 오브 저지먼트 cast");
        }));
        steps.add(new RpgJobTests.Step(8, () -> {
            MobEffectInstance slow = z.get(0).getEffect(MobEffects.SLOWNESS);
            h.assertTrue(slow != null && slow.getAmplifier() >= 10, "bound by the chains: " + slow);
            h.assertTrue(TestDummies.dealt(z.get(0)) == 0, "no damage while bound");
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            h.assertTrue(TestDummies.dealt(z.get(0)) == 0, "no damage before the cleave");
            z.get(0).setHealth(512F);
        }));
        steps.add(new RpgJobTests.Step(4, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 8 * 1.25 * 1.25);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "체인 오브 저지먼트 (잃은 체력 50%) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            z.get(0).discard();
            z.clear();
            // 데스 넬: 10초 처형 기준 25% · 처형마다 종이 울려 둘레 8칸 적 공포 (기절 1초) · 3초 이동 속도 +20% · 다른 직업 스킬 재사용 대기 2초 (자기는 그대로)
            home(h, sp);
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 3), "데스 넬 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "executioner_knell") && Math.abs(JobTraits12.thresholdOf(sp) - 0.25) < 1e-9, "처형 기준 25%: "
                    + JobTraits12.thresholdOf(sp));
            z.add(dummy(h, 0, 2.5));
            RpgJobTests.clearStrays(h, z.get(0));
            h.assertTrue(JobSkills.press(sp, 2), "체인 오브 저지먼트 (재사용 대기를 걸어 둠) cast");
        }));
        steps.add(new RpgJobTests.Step(26, () -> {
            z.get(0).discard();
            z.clear();
            mob[0] = mortal(h, 0, 4.0, 240F);
            z.add(dummy(h, 1.5, 5.0)); // 처형한 자리 곁의 적 — 공포에 질림
            RpgJobTests.clearStrays(h, mob[0], z.get(0));
            home(h, sp);
            mark[0] = JobSkills.cooldownLeft(sp, "executioner_chains");
            mark[1] = JobSkills.cooldownLeft(sp, "executioner_knell");
            mark[2] = sp.getAttribute(Attributes.MOVEMENT_SPEED).getValue();
            execs[0] = JobTraits12.executions;
            execs[1] = JobTraits12.knells;
            execs[2] = JobTraits12.feared;
            h.assertTrue(JobSkills.press(sp, 1), "레이븐 시프트 (처형 23%) cast");
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            h.assertTrue(!mob[0].isAlive(), "executed under 25%: hp " + mob[0].getHealth() + " / " + mob[0].getMaxHealth() + " · 기준 " + JobTraits12.thresholdOf(sp)
                    + " · 태세 " + JobTraits.stanceOn(sp, "executioner_knell") + " · 처형 " + JobTraits12.executions + " (전 " + execs[0] + ")");
            double c = JobSkills.cooldownLeft(sp, "executioner_chains");
            double l = JobSkills.cooldownLeft(sp, "executioner_knell");
            h.assertTrue(c <= mark[0] - 12 - 40 + 2, "other cooldowns −2 s: " + c + " (was " + mark[0] + ")");
            h.assertTrue(l >= mark[1] - 12 - 2, "not its own: " + l + " (was " + mark[1] + ")");
            h.assertTrue(JobSkills.cooldownLeft(sp, "executioner_raven") == 0, "kill → raven cooldown reset");
            h.assertTrue(sp.getAttribute(Attributes.MOVEMENT_SPEED).getValue() > mark[2] * 1.1, "haste after the execution");
            h.assertTrue(JobTraits12.knells == execs[1] + 1 && JobTraits12.feared > execs[2] && z.get(0).hasEffect(MobEffects.WEAKNESS),
                    "the knell tolls · the bystander is feared: " + JobTraits12.knells + " · " + JobTraits12.feared);
            mob[0].discard();
            z.get(0).discard();
            z.clear();
            JobSystem.setJob(sp, "executioner");
            h.assertTrue(!JobTraits.stanceOn(sp, "executioner_knell") && Math.abs(JobTraits12.thresholdOf(sp) - 0.15) < 1e-9, "job reset ends the knell");
            // 길로틴 오브 헤븐: 6칸 앞 과녁 위 하늘에서 단두대가 내려와 10 박히며 가둠 → 16 · 28 칼날이 떨어짐 (둘레 2.5칸 25 × 2) — 몸은 그 자리 · 쓰러뜨리지 않으면 재사용 대기
            home(h, sp);
            z.add(dummy(h, 0, 6.0));
            RpgJobTests.clearStrays(h, z.get(0));
            JobSkills.resetCooldowns(sp);
            mark[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 4), "길로틴 오브 헤븐 cast");
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            h.assertTrue(z.get(0).hasEffect(MobEffects.SLOWNESS), "trapped under the gallows");
            h.assertTrue(TestDummies.dealt(z.get(0)) == 0, "no stroke yet");
        }));
        steps.add(new RpgJobTests.Step(6, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 25);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "길로틴 오브 헤븐 첫 칼날 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(Math.abs(sp.position().z - mark[0]) < 0.5, "the executioner stays (the blade falls from the sky): " + (sp.position().z - mark[0]));
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 50);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "길로틴 오브 헤븐 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(!JobRecast.pending(sp, "executioner_ult") && JobSkills.cooldownLeft(sp, "executioner_ult") > 0, "no kill → cooldown");
            z.get(0).discard();
            z.clear();
            // 쓰러뜨리면 10초 안에 다시 쓸 수 있음
            home(h, sp);
            mob[0] = mortal(h, 0, 6.0, 100F);
            RpgJobTests.clearStrays(h, mob[0]);
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 4), "길로틴 오브 헤븐 (처형) cast");
        }));
        steps.add(new RpgJobTests.Step(20, () -> {
            h.assertTrue(!mob[0].isAlive(), "executed by the blade");
            h.assertTrue(JobRecast.pending(sp, "executioner_ult") && JobSkills.cooldownLeft(sp, "executioner_ult") == 0, "kill → recast window");
            mob[0].discard();
        }));
        // 다시 쓰기는 창이 열리고 6틱 뒤부터 (JobRecast.MIN_GAP — 16 에 쓰러뜨림 → 17 에 열림) · 첫 시전의 둘째 칼날 (28) 이 지난 뒤에 새 과녁
        steps.add(new RpgJobTests.Step(12, () -> {
            h.assertTrue(JobRecast.ready(sp, "executioner_ult"), "recast ready");
            home(h, sp);
            z.add(dummy(h, 0, 5.0));
            RpgJobTests.clearStrays(h, z.get(0));
            h.assertTrue(JobSkills.press(sp, 4), "길로틴 오브 헤븐 recast");
        }));
        steps.add(new RpgJobTests.Step(32, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 50);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "길로틴 오브 헤븐 (다시) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(!JobRecast.pending(sp, "executioner_ult") && JobSkills.cooldownLeft(sp, "executioner_ult") > 0, "recast without a kill → cooldown");
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgCombat.forceCrit = null;
            RpgJobTests.cleanup(sp);
            for (Husk x : z) x.discard();
            if (mob[0] != null) mob[0].discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 썬더로드 — 2026-11-06

    @GameTest(environment = ENV_TL, maxTicks = 700)
    public void thunderlordSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "thunderlord", Map.of("vit", 50, "str", 30), 50);
        Weapon w = Weapons.weaponFrom("hammer", 0, "common");
        RpgJobTests.hold(sp, w);
        Jobs.Job j = Jobs.job("thunderlord");
        List<Husk> z = new ArrayList<>();
        ServerPlayer[] ally = {null};
        List<RpgJobTests.Step> steps = new ArrayList<>();
        double[] mark = {0, 0};
        // 심판의 벼락: 다섯째 심판 → 기절 · 둘레 6칸의 다른 적에게 갈라져 튐 (위력 × 0.8 · 기절) · 나 (와 둘레 아군) 보호막 4% — 수호 오라 −8% (성기사 −5%)
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            z.add(dummy(h, 0, 2.0));
            z.add(dummy(h, 2.5, 3.5));
            RpgJobTests.clearStrays(h, z.get(0), z.get(1));
            h.assertTrue(Math.abs(JobTraits4.auraFor(sp) - 0.08) < 1e-9, "guard aura 8%: " + JobTraits4.auraFor(sp));
            JobTraits4.setJudges(sp, z.get(0), 4);
            sp.attack(z.get(0));
            h.assertTrue(JobTraits4.judges(sp, z.get(0)) == 0 && z.get(0).hasEffect(MobEffects.SLOWNESS), "5th judgement → verdict (stunned): "
                    + JobTraits4.judges(sp, z.get(0)));
            h.assertTrue(Math.abs(RpgHealth.shieldOf(sp) - RpgHealth.maxOf(sp) * 0.04) < 1e-6, "verdict shield 4%: " + RpgHealth.shieldOf(sp));
        }));
        steps.add(new RpgJobTests.Step(4, () -> {
            double want = JobSystem.power(sp, j) * 0.8 * StatTrees.atkMult(sp) * RpgCombat.dealtMult.applyAsDouble(sp);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(1)), want), "verdict fork (other foe) " + TestDummies.dealt(z.get(1)) + " vs " + want);
            h.assertTrue(z.get(1).hasEffect(MobEffects.SLOWNESS), "the fork stuns");
            for (Husk x : z) x.discard();
            z.clear();
            // 아크 스매시: 6 앞 3.5칸 (120°) 휩쓸기 2.5 (가까운 과녁 기절) → 16 맞은 과녁마다 다른 과녁에게 갈라져 튐 3.0 (적마다 하나) — 과녁마다 심판 +2
            home(h, sp);
            z.add(dummy(h, 0, 2.0));
            z.add(dummy(h, 1.6, 2.4));
            RpgJobTests.clearStrays(h, z.get(0), z.get(1));
            h.assertTrue(JobSkills.press(sp, 0), "아크 스매시 cast");
        }));
        steps.add(new RpgJobTests.Step(9, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 2.5);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), want), "아크 스매시 휩쓸기 " + TestDummies.dealt(x) + " vs " + want);
            h.assertTrue(z.get(0).hasEffect(MobEffects.SLOWNESS), "the nearest swept foe is stunned");
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "thunderlord rule-colored number");
        }));
        steps.add(new RpgJobTests.Step(9, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 5.5);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), want), "아크 스매시 (갈래) " + TestDummies.dealt(x) + " vs " + want);
            for (Husk x : z) h.assertTrue(JobTraits4.judges(sp, x) == 2, "sweep + fork → 2 judgements: " + JobTraits4.judges(sp, x));
            for (Husk x : z) x.discard();
            z.clear();
            // 썬더스텝: 6칸 앞 과녁 — 3틱 웅크렸다 번개가 되어 사라짐 (6틱까지 받는 피해 없음 · 보이지 않음) → 그 과녁 앞에 내리꽂힘 3.3 (narrow) · 기절 · 보호막 10%
            home(h, sp);
            z.add(dummy(h, 0, 6.0));
            RpgJobTests.clearStrays(h, z.get(0));
            mark[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "썬더스텝 cast");
        }));
        steps.add(new RpgJobTests.Step(4, () -> { // 3틱 웅크린 뒤 보이지 않게 됨
            h.assertTrue(JobTraits13.guarded(sp) && sp.hasEffect(MobEffects.INVISIBILITY), "vanished as lightning: no damage taken · invisible");
            h.assertTrue(RpgHealth.sourceReduce.applyAsDouble(sp, sp.damageSources().mobAttack(z.get(0))) == 1, "lightning body: damage blocked");
            h.assertTrue(Math.abs(sp.position().z - mark[0]) < 0.3, "held in place while vanished: " + (sp.position().z - mark[0]));
        }));
        steps.add(new RpgJobTests.Step(5, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 3.3);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "썬더스텝 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.position().z - mark[0] > 3.0 && z.get(0).position().z - sp.position().z < 2.6, "struck down in front of the target: "
                    + (sp.position().z - mark[0]) + " · " + (z.get(0).position().z - sp.position().z));
            h.assertTrue(!sp.hasEffect(MobEffects.INVISIBILITY), "visible again");
            h.assertTrue(z.get(0).hasEffect(MobEffects.SLOWNESS), "the strike stuns");
            h.assertTrue(RpgHealth.shieldOf(sp) >= RpgHealth.maxOf(sp) * 0.1 - 1e-6, "step shield 10%: " + RpgHealth.shieldOf(sp));
            z.get(0).discard();
            z.clear();
            // 스톰 스파이어: 5칸 앞 과녁의 발밑 — 16 번개 기둥 (둘레 3.5칸 6.6 · 기절 · 심판 +2) → 26 번개 물결 (둘레 6칸 3.3) — 기둥 밖 (4.2칸) 과녁은 물결만
            // (시험 자리 안: x 8 부터 barrier 벽 — 4칸 옆 x 8.5 과녁은 숨막힘 1 × 2 가 더해졌음, CI 42174923540)
            home(h, sp);
            z.add(dummy(h, 0, 5.0));
            z.add(dummy(h, -3.0, 2.0));
            RpgJobTests.clearStrays(h, z.get(0), z.get(1));
            h.assertTrue(JobSkills.press(sp, 2), "스톰 스파이어 cast");
        }));
        steps.add(new RpgJobTests.Step(18, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 6.6);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "스톰 스파이어 기둥 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(TestDummies.dealt(z.get(1)) == 0, "outside the pillar (4.2): " + TestDummies.dealt(z.get(1)));
            h.assertTrue(z.get(0).hasEffect(MobEffects.SLOWNESS), "the pillar stuns");
            h.assertTrue(JobTraits4.judges(sp, z.get(0)) == 2, "pillar → 2 judgements: " + JobTraits4.judges(sp, z.get(0)));
        }));
        steps.add(new RpgJobTests.Step(10, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 9.9);
            double wave = RpgJobTests.expected(sp, j, j.skill(2), 3.3);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "스톰 스파이어 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(1)), wave), "번개 물결 (4.2칸) " + TestDummies.dealt(z.get(1)) + " vs " + wave);
            for (Husk x : z) x.discard();
            z.clear();
            // 썬더헤드: 10초 태세 (밀려나지 않음) — 망치 평타마다 먹구름 벼락 (평타 × 0.5 더 · 심판 +1 더) · 맞으면 둘레 아군 보호막 3% · 네 번째 평타마다 번개 고리 (기절)
            home(h, sp);
            z.add(dummy(h, 0, 2.0));
            z.add(dummy(h, 2.0, 2.0));
            RpgJobTests.clearStrays(h, z.get(0), z.get(1));
            ally[0] = RpgJobTests.allyAt(h, sp, 2, -1);
            h.assertTrue(JobSkills.press(sp, 3), "썬더헤드 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "thunderlord_head") && RpgCombat.isSteadfast(sp), "thunderhead: stance · steadfast");
            mark[1] = RpgJobTests.basic(sp, w);
            sp.attack(z.get(0));
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), mark[1] * 1.5), "cloud bolt adds 50%: " + TestDummies.dealt(z.get(0)) + " vs " + mark[1] * 1.5);
            h.assertTrue(JobTraits4.judges(sp, z.get(0)) == 2, "hammer hit under the cloud → 2 judgements: " + JobTraits4.judges(sp, z.get(0)));
            // 맞음 (받는 피해 처리 — 다른 시험처럼 RpgHealth.onLoss). 썬더스텝의 보호막 (10% · 3초) 이 아직 있어 작은 피해는 보호막이 다 먹고 체력이 깎이지 않아
            // 맞음으로 셈하지 않았음 (CI 42176585569 · 42177612016) → 보호막보다 크게
            float hp = sp.getHealth();
            float raw = (float) (RpgHealth.shieldOf(sp) * 2 + 6);
            sp.setHealth(RpgHealth.onLoss(sp, sp.damageSources().mobAttack(z.get(0)), hp, hp - raw));
        }));
        steps.add(new RpgJobTests.Step(3, () -> h.assertTrue(Math.abs(RpgHealth.shieldOf(ally[0]) - RpgHealth.maxOf(ally[0]) * 0.03) < 1e-6,
                "hit under the cloud → allies shield 3%: " + RpgHealth.shieldOf(ally[0]))));
        steps.add(new RpgJobTests.Step(11, () -> sp.attack(z.get(0))));
        // 셋째 평타 전에 심판을 비움 (다섯째 심판의 갈래 벼락이 곁의 과녁을 기절시키면 번개 고리를 가를 수 없음 — AI 없는 과녁의 기절이 14틱 뒤에도 남았음, CI 42178510773)
        steps.add(new RpgJobTests.Step(14, () -> {
            JobTraits4.setJudges(sp, z.get(0), 0);
            sp.attack(z.get(0));
        }));
        steps.add(new RpgJobTests.Step(14, () -> {
            h.assertTrue(!z.get(1).hasEffect(MobEffects.SLOWNESS), "the one beside is not stunned before the 4th hit");
            sp.attack(z.get(0));
            h.assertTrue(z.get(1).hasEffect(MobEffects.SLOWNESS), "4th hit → lightning ring stuns the one beside");
            JobSystem.setJob(sp, "thunderlord");
            h.assertTrue(!JobTraits.stanceOn(sp, "thunderlord_head"), "job reset ends the thunderhead");
            for (Husk x : z) x.discard();
            z.clear();
            // 던브레이커: 10 번개 사슬 (둘레 10칸 8 · 묶음) → 30 새벽 (12 · 돌로 굳음 · 나와 아군 2초 받는 피해 없음) → 46 돌이 깨짐 (24)
            home(h, sp);
            z.add(dummy(h, 0, 3.0));
            z.add(dummy(h, -3.0, 4.0));
            RpgJobTests.clearStrays(h, z.get(0), z.get(1));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 4), "던브레이커 cast");
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 8);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), want), "던브레이커 사슬 " + TestDummies.dealt(x) + " vs " + want);
            h.assertTrue(z.get(0).hasEffect(MobEffects.SLOWNESS), "chained (rooted)");
        }));
        steps.add(new RpgJobTests.Step(20, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 20);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), want), "던브레이커 새벽 " + TestDummies.dealt(x) + " vs " + want);
            h.assertTrue(JobTraits13.guarded(sp) && JobTraits13.guarded(ally[0]), "light's grace on me and the ally");
            h.assertTrue(RpgHealth.sourceReduce.applyAsDouble(sp, sp.damageSources().mobAttack(z.get(0))) == 1, "grace: damage blocked");
        }));
        steps.add(new RpgJobTests.Step(16, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 44);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), want), "던브레이커 " + TestDummies.dealt(x) + " vs " + want);
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgCombat.forceCrit = null;
            RpgJobTests.cleanup(sp);
            for (Husk x : z) x.discard();
            RpgJobTests.bye(h, ally[0]);
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 타이런트 — 2026-11-06

    /** 타이런트: 빼앗은 힘 p 일 때의 스킬 피해 (지금 힘의 배율을 빼고 p 의 배율 — 힘은 맞힌 뒤에 늘어남) */
    static double tyrantHit(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double mult, int p) {
        return RpgJobTests.expected(sp, j, k, mult) / JobTraits13.powerMult(sp) * (1 + p * 0.03);
    }

    @GameTest(environment = ENV_TY, maxTicks = 900)
    public void tyrantSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "tyrant", Map.of("vit", 50, "str", 30), 50);
        Weapon w = Weapons.weaponFrom("hammer", 0, "common");
        RpgJobTests.hold(sp, w);
        Jobs.Job j = Jobs.job("tyrant");
        List<Husk> z = new ArrayList<>();
        List<RpgJobTests.Step> steps = new ArrayList<>();
        double[] mark = {0, 0, 0};
        // 강탈: 망치 평타가 힘 1 을 빼앗음 — 주는 피해 +3% · 받는 피해 −2% · 몸 크기 +2% · 빼앗긴 적은 주는 피해 −3% · 수호 오라 없음 (1차와 거꾸로)
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            z.add(dummy(h, 0, 2.0));
            RpgJobTests.clearStrays(h, z.get(0));
            h.assertTrue(JobTraits4.auraFor(sp) == 0, "tyrant: no guard aura");
            sp.attack(z.get(0));
            h.assertTrue(JobTraits13.power(sp) == 1, "hammer hit steals 1: " + JobTraits13.power(sp));
            h.assertTrue(Math.abs(JobTraits13.powerMult(sp) - 1.03) < 1e-9, "dealt +3%: " + JobTraits13.powerMult(sp));
            h.assertTrue(Math.abs(JobTraits13.scaleOf(sp) - 1.02) < 1e-6, "body +2%: " + JobTraits13.scaleOf(sp));
            h.assertTrue(Math.abs(JobTraits13.robbedOf(z.get(0)) - 0.03) < 1e-9, "robbed foe deals −3%: " + JobTraits13.robbedOf(z.get(0)));
            h.assertTrue(Math.abs(RpgHealth.sourceReduce.applyAsDouble(sp, sp.damageSources().mobAttack(z.get(0))) - 0.02) < 1e-9, "taken −2%: "
                    + RpgHealth.sourceReduce.applyAsDouble(sp, sp.damageSources().mobAttack(z.get(0))));
            z.get(0).discard();
            z.clear();
            // 필리지: 8 앞 4.5칸 적 하나를 내려침 5.5 (single) → 힘 2
            home(h, sp);
            z.add(dummy(h, 0, 2.5));
            RpgJobTests.clearStrays(h, z.get(0));
            JobTraits13.setPower(sp, 0);
            h.assertTrue(JobSkills.press(sp, 0), "필리지 cast");
        }));
        steps.add(new RpgJobTests.Step(10, () -> {
            double want = tyrantHit(sp, j, j.skill(0), 5.5, 0);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "필리지 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits13.power(sp) == 2, "pillage steals 2: " + JobTraits13.power(sp));
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "tyrant rule-colored number");
            z.get(0).discard();
            z.clear();
            // 섀클 볼트: 6칸 앞 과녁에 사슬 (4 감음) → 끌려가 10 어깨로 들이받음 3.3 (힘 2 — × 1.06) · 기절 → 힘 3
            home(h, sp);
            z.add(dummy(h, 0, 6.0));
            RpgJobTests.clearStrays(h, z.get(0));
            mark[0] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "섀클 볼트 cast");
        }));
        steps.add(new RpgJobTests.Step(3, () -> h.assertTrue(Math.abs(sp.position().z - mark[0]) < 0.3, "held until the chain latches: " + (sp.position().z - mark[0]))));
        steps.add(new RpgJobTests.Step(9, () -> {
            double want = tyrantHit(sp, j, j.skill(1), 3.3, 2);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "섀클 볼트 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.position().distanceTo(z.get(0).position()) < 2.6, "dragged to the target: " + sp.position().distanceTo(z.get(0).position()));
            h.assertTrue(z.get(0).hasEffect(MobEffects.SLOWNESS), "the ram stuns");
            h.assertTrue(JobTraits13.power(sp) == 3, "shackle steals 1: " + JobTraits13.power(sp));
            z.get(0).discard();
            z.clear();
            // 킹스 그립: 4칸 앞 (밀 수 있는) 과녁을 움켜쥐어 들어 올림 (6) → 10 · 20 · 30 쥐어짬 1.65 (힘 +1씩 · 준 피해의 5% 회복 — 1초에 최대 체력 3% 까지) → 40 내 앞
            // 땅에 내리꽂음 4.95
            home(h, sp);
            Husk loose = dummy(h, 0, 4.0);
            loose.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
            z.add(loose);
            RpgJobTests.clearStrays(h, loose);
            JobTraits13.setPower(sp, 0);
            sp.setHealth(sp.getMaxHealth() * 0.5F);
            mark[0] = loose.getY();
            mark[1] = sp.getHealth();
            mmorpg.fabric.job.JobLeech.testClear(sp);
            h.assertTrue(JobSkills.press(sp, 2), "킹스 그립 cast");
        }));
        steps.add(new RpgJobTests.Step(16, () -> {
            h.assertTrue(z.get(0).getY() - mark[0] > 0.9, "lifted in the giant hand: " + (z.get(0).getY() - mark[0]));
            h.assertTrue(z.get(0).hasEffect(MobEffects.SLOWNESS), "gripped (rooted)");
        }));
        steps.add(new RpgJobTests.Step(26, () -> {
            double sq = tyrantHit(sp, j, j.skill(2), 1.65, 0) + tyrantHit(sp, j, j.skill(2), 1.65, 1) + tyrantHit(sp, j, j.skill(2), 1.65, 2);
            double want = sq + tyrantHit(sp, j, j.skill(2), 4.95, 3);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "킹스 그립 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits13.power(sp) == 3, "three squeezes steal 3: " + JobTraits13.power(sp));
            h.assertTrue(z.get(0).getY() - mark[0] < 0.3 && sp.position().distanceTo(z.get(0).position()) < 3.2, "slammed down in front of me: "
                    + (z.get(0).getY() - mark[0]) + " · " + sp.position().distanceTo(z.get(0).position()));
            // 2026-12-26 직업 흡혈 한 길: 쥐어짬마다 준 피해 × 5% · 1초 칸마다 최대 체력 3% 까지 (10 · 20 은 한 칸, 30 은 다음 칸 — 두 칸)
            double cap = mmorpg.fabric.RpgHealth.maxOf(sp) * mmorpg.fabric.job.JobLeech.cap(), healed = sp.getHealth() - mark[1];
            h.assertTrue(Math.abs(j.skill(2).num("leech", 0) - 0.05) < 1e-9 && healed > 0 && healed <= sq * 0.05 + 0.05 && healed <= 2 * cap + 0.05
                    && healed >= Math.min(sq * 0.05, cap) - 0.05, "squeezes heal 5% (cap 3%/s): " + healed + " vs " + sq * 0.05 + " (cap " + cap + ")");
            z.get(0).discard();
            z.clear();
            // 콜로서스: 10초 태세 — 몸 +30% · 받는 피해 −10% (힘 몫에 더함) · 빼앗는 힘 두 배 · 밀려나지 않음 · 손이 닿는 거리 +1
            home(h, sp);
            z.add(dummy(h, 0, 2.0));
            RpgJobTests.clearStrays(h, z.get(0));
            JobTraits13.setPower(sp, 2);
            h.assertTrue(JobSkills.press(sp, 3), "콜로서스 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "tyrant_colossus") && RpgCombat.isSteadfast(sp), "colossus: stance · steadfast");
            h.assertTrue(Math.abs(JobTraits13.scaleOf(sp) - 1.34) < 1e-6, "body 1 + 0.04 + 0.3: " + JobTraits13.scaleOf(sp));
            h.assertTrue(Math.abs(RpgHealth.sourceReduce.applyAsDouble(sp, sp.damageSources().mobAttack(z.get(0))) - 0.14) < 1e-9, "taken −(4% + 10%): "
                    + RpgHealth.sourceReduce.applyAsDouble(sp, sp.damageSources().mobAttack(z.get(0))));
            h.assertTrue(Math.abs(JobTraits.reachBonus(sp) - 1.0) < 1e-9, "reach +1: " + JobTraits.reachBonus(sp));
            sp.attack(z.get(0));
            h.assertTrue(JobTraits13.power(sp) == 4, "colossus doubles the steal (2 → 4): " + JobTraits13.power(sp));
            JobSystem.setJob(sp, "tyrant");
            h.assertTrue(!JobTraits.stanceOn(sp, "tyrant_colossus") && JobTraits13.power(sp) == 0 && Math.abs(JobTraits13.scaleOf(sp) - 1.0) < 1e-6
                    && JobTraits.reachBonus(sp) == 0, "job reset: stance off · power 0 · size and reach back");
            z.get(0).discard();
            z.clear();
            // 스톨른 썬더: 둘레 10칸 적의 힘을 빨아들임 (10 · 20 · 30 — 4 · 힘 +1 · 최대 체력 1% 회복 · 몸이 자라남) → 32 겨눈 적 앞으로 뛰어올라 44 내려침 (둘레 3칸 32)
            home(h, sp);
            z.add(dummy(h, 0, 6.0));
            RpgJobTests.clearStrays(h, z.get(0));
            JobSkills.resetCooldowns(sp);
            sp.setHealth(sp.getMaxHealth() * 0.5F);
            mark[1] = sp.getHealth();
            h.assertTrue(JobSkills.press(sp, 4), "스톨른 썬더 cast");
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            double want = tyrantHit(sp, j, j.skill(4), 4, 0);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "스톨른 썬더 첫 빨아들임 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits13.power(sp) == 1, "drain steals 1: " + JobTraits13.power(sp));
        }));
        steps.add(new RpgJobTests.Step(20, () -> {
            double want = tyrantHit(sp, j, j.skill(4), 4, 0) + tyrantHit(sp, j, j.skill(4), 4, 1) + tyrantHit(sp, j, j.skill(4), 4, 2);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "스톨른 썬더 빨아들임 셋 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits13.power(sp) == 3, "three drains steal 3: " + JobTraits13.power(sp));
            h.assertTrue(JobTraits13.scaleOf(sp) > 1.5, "the giant grows while draining: " + JobTraits13.scaleOf(sp));
            h.assertTrue(sp.getHealth() - mark[1] >= sp.getMaxHealth() * 0.03 - 0.05, "drains heal 1% each: " + (sp.getHealth() - mark[1]));
        }));
        steps.add(new RpgJobTests.Step(14, () -> {
            double want = tyrantHit(sp, j, j.skill(4), 4, 0) + tyrantHit(sp, j, j.skill(4), 4, 1) + tyrantHit(sp, j, j.skill(4), 4, 2)
                    + tyrantHit(sp, j, j.skill(4), 32, 3);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "스톨른 썬더 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.position().distanceTo(z.get(0).position()) < 2.6, "leapt to the target: " + sp.position().distanceTo(z.get(0).position()));
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            h.assertTrue(Math.abs(JobTraits13.scaleOf(sp) - 1.06) < 1e-6, "after the slam: body back to the stolen power (1 + 3 × 0.02): " + JobTraits13.scaleOf(sp));
            // 빼앗은 힘은 8초 동안 늘지 않으면 1초에 하나씩 사라짐
            JobTraits13.setPower(sp, 3);
        }));
        steps.add(new RpgJobTests.Step(172, () -> h.assertTrue(JobTraits13.power(sp) == 2, "power fades after 8 s (one per second): " + JobTraits13.power(sp))));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgCombat.forceCrit = null;
            RpgJobTests.cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 세인트 — 2026-11-06

    /** 체력 비율 */
    static double ratio(ServerPlayer p) {
        return p.getHealth() / Math.max(1e-6, p.getMaxHealth());
    }

    /**
     * 2026-12-27 꽃의 성녀 — 1차 사제 배틀 힐러 (사용자 "세인트랑 사제 1차 리메이크" · 같은 날 "1차를 꽃의 성녀로 하고 2차를 빛의 성녀로" — 세인트에서 옮김): 홀 평타 = 꽃잎 탄 (평타 한 번 · 꽃씨 +1 · 은총 1%) · 페탈 블레이드 (2 × 2 · 꽃씨 +2 ·
     * 은총 6% · 신앙 +1) · 블로섬 블링크 (7칸 · 떠난 자리 1.2 · 닿은 자리 아군 보호막 12%) · 꽃씨 다섯 → 개화 (위력 × 1.5 · 아군 3%) · 로즈 가든 (0.9 × 8 · 둔화 ·
     * 끝에 남은 꽃씨 하나당 0.6) · 버터플라이 댄스 (맞으면 나비가 한 번 더 — 평타 50% · 꽃씨 +1) · 엘리시움 블룸 (정화 · 쓰러지지 않음 · 2.5 × 8 → 꽃씨 다섯 2.4 × 5 · 25%)
     */
    @GameTest(environment = ENV_ST, maxTicks = 700)
    public void priestFlowerSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "priest", Map.of("int", 50, "vit", 20), 40);
        Weapon w = Weapons.weaponFrom("scepter", 0, "common");
        RpgJobTests.hold(sp, w);
        Jobs.Job j = Jobs.job("priest");
        List<Husk> z = new ArrayList<>();
        ServerPlayer[] ally = {null};
        double[] mark = {0, 0, 0};
        List<RpgJobTests.Step> steps = new ArrayList<>();
        // 꽃잎 탄: 평타 한 번 · 꽃씨 +1 · 은총 1%
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            z.add(dummy(h, 0, 3));
            ally[0] = RpgJobTests.allyAt(h, sp, 2, 0);
            ally[0].setHealth(ally[0].getMaxHealth() * 0.5F);
            mark[0] = ally[0].getHealth();
            JobTraits4.setFaith(sp, 0);
            // 홀의 무기 마력 (마법 평타에만 — 장비를 다시 셀 때 들어감): 처음 틱에는 아직 없음 (CI 52055367621 — 꽃잎 탄이 무기 마력 없이 3.3 vs 7.722)
            mmorpg.fabric.gear.ArmorSystem.refresh(sp);
            sp.attack(z.get(0));
        }));
        steps.add(new RpgJobTests.Step(8, () -> {
            double want = RpgJobTests.basic(sp, w) * RpgCombat.basicMult.applyAsDouble(sp, w);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "petal bolt = one basic " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(mmorpg.fabric.job.PriestLine.seeds(sp, z.get(0)) == 1, "seed 1: " + mmorpg.fabric.job.PriestLine.seeds(sp, z.get(0)));
            h.assertTrue(RpgJobTests.close(ally[0].getHealth() - mark[0], RpgHealth.maxOf(ally[0]) * 0.01, 0.02), "basic grace 1%: " + (ally[0].getHealth() - mark[0]));
            mark[1] = TestDummies.dealt(z.get(0));
            ally[0].setHealth(ally[0].getMaxHealth() * 0.5F);
            mark[0] = ally[0].getHealth();
            h.assertTrue(JobSkills.press(sp, 0), "페탈 블레이드 cast");
        }));
        // 페탈 블레이드: 4 · 14 에 2 × 2 (꿰뚫음) · 꽃씨 +2 · 은총 6% (칼날마다 3%) · 신앙 +1
        steps.add(new RpgJobTests.Step(24, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 4.0);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)) - mark[1], want), "페탈 블레이드 " + (TestDummies.dealt(z.get(0)) - mark[1]) + " vs " + want);
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "priest rule-colored number");
            h.assertTrue(mmorpg.fabric.job.PriestLine.seeds(sp, z.get(0)) == 3, "seeds 3: " + mmorpg.fabric.job.PriestLine.seeds(sp, z.get(0)));
            h.assertTrue(RpgJobTests.close(ally[0].getHealth() - mark[0], RpgHealth.maxOf(ally[0]) * 0.06, 0.03), "blade grace 6%: " + (ally[0].getHealth() - mark[0]));
            h.assertTrue(JobTraits4.faith(sp) == 1, "faith 1: " + JobTraits4.faith(sp));
            // 블로섬 블링크: 앞으로 7칸 — 떠난 자리 꽃 (과녁 — 1.2 · 꽃씨 +1) · 닿은 자리 둘레 3칸 아군 보호막 12%. 과녁은 떠난 자리 옆 2칸으로 옮김 (CI 52057917000: 앞 3칸
            // 과녁은 닿은 자리 꽃에도 맞아 꽃씨 다섯 → 개화까지 — 1.2 + 1.2 + 개화)
            Vec3 aside = h.absoluteVec(new Vec3(2.5, 2, 1.5));
            z.get(0).snapTo(aside.x, aside.y, aside.z, 0F, 0F);
            mark[1] = TestDummies.dealt(z.get(0));
            RpgJobTests.moveAlly(ally[0], sp, 1, 7);
            mark[2] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "블로섬 블링크 cast");
        }));
        steps.add(new RpgJobTests.Step(14, () -> {
            h.assertTrue(sp.position().z - mark[2] > 4.5, "blinked ahead: " + (sp.position().z - mark[2]));
            h.assertTrue(RpgJobTests.close(RpgHealth.shieldOf(ally[0]), RpgHealth.maxOf(ally[0]) * 0.12, 1e-6), "arrival shield 12%: " + RpgHealth.shieldOf(ally[0]));
            double want = RpgJobTests.expected(sp, j, j.skill(1), 1.2);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)) - mark[1], want), "departure flower 1.2 " + (TestDummies.dealt(z.get(0)) - mark[1]) + " vs " + want);
            h.assertTrue(mmorpg.fabric.job.PriestLine.seeds(sp, z.get(0)) == 4, "seeds 4: " + mmorpg.fabric.job.PriestLine.seeds(sp, z.get(0)));
            // 다섯째 꽃씨 (꽃잎 탄) → 개화: 위력 × 1.5 (마법) · 둘레 10칸 아군 3%
            home(h, sp);
            RpgJobTests.moveAlly(ally[0], sp, 2, 0);
            ally[0].setHealth(ally[0].getMaxHealth() * 0.5F);
            mark[0] = ally[0].getHealth();
            mark[1] = TestDummies.dealt(z.get(0));
            sp.attack(z.get(0));
        }));
        steps.add(new RpgJobTests.Step(14, () -> {
            double want = RpgJobTests.basic(sp, w) * RpgCombat.basicMult.applyAsDouble(sp, w) + RpgJobTests.raw(sp, j, 1.5);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)) - mark[1], want), "fifth seed blooms (basic + power × 1.5) " + (TestDummies.dealt(z.get(0)) - mark[1])
                    + " vs " + want);
            h.assertTrue(mmorpg.fabric.job.PriestLine.seeds(sp, z.get(0)) == 0, "seeds reset after the bloom");
            h.assertTrue(ally[0].getHealth() - mark[0] >= RpgHealth.maxOf(ally[0]) * 0.04 - 0.02, "bloom 3% + basic grace 1%: " + (ally[0].getHealth() - mark[0]));
            // 로즈 가든: 0.9 × 8 (다섯째에 꽃씨가 핌 — 위력 × 1.5) → 90 에 남은 꽃씨 셋 × 0.6 · 둔화
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 3));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 2), "로즈 가든 cast");
        }));
        steps.add(new RpgJobTests.Step(14, () -> h.assertTrue(z.get(0).hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "garden thorns slow")));
        steps.add(new RpgJobTests.Step(84, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 7.2 + 0.6 * 3) + RpgJobTests.raw(sp, j, 1.5);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "로즈 가든 (0.9 × 8 + bloom + 3 seeds × 0.6) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(mmorpg.fabric.job.PriestLine.seeds(sp, z.get(0)) == 0, "garden bloom takes the seeds");
            // 버터플라이 댄스: 나비 셋 — 꽃잎 탄이 맞으면 쉬는 나비 하나가 그 적을 한 번 더 (평타 50% · 꽃씨 +1)
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 3));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 3), "버터플라이 댄스 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "priest_stigma") && mmorpg.fabric.job.PriestLine.restingFlies(sp) == 3, "dance: three butterflies rest");
            sp.attack(z.get(0));
        }));
        steps.add(new RpgJobTests.Step(24, () -> {
            double one = RpgJobTests.basic(sp, w) * RpgCombat.basicMult.applyAsDouble(sp, w);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), one * 1.5), "bolt + butterfly 50% " + TestDummies.dealt(z.get(0)) + " vs " + one * 1.5);
            h.assertTrue(mmorpg.fabric.job.PriestLine.seeds(sp, z.get(0)) == 2, "bolt + butterfly seeds 2: " + mmorpg.fabric.job.PriestLine.seeds(sp, z.get(0)));
            h.assertTrue(mmorpg.fabric.job.PriestLine.restingFlies(sp) == 2, "one butterfly is away: " + mmorpg.fabric.job.PriestLine.restingFlies(sp));
            JobTraits.testEndStance(sp);
            RpgCombat.forceCrit = null;
            // 엘리시움 블룸: 정화 · 쓰러지지 않음 → 20 ~ 90 꽃비 2.5 × 8 (꽃씨가 피지 않고 다섯까지) → 102 꽃씨 다섯 × 2.4 · 아군 25%
            z.get(0).discard();
            home(h, sp);
            z.set(0, dummy(h, 0, 3));
            RpgJobTests.moveAlly(ally[0], sp, 2, 1);
            ally[0].setHealth(ally[0].getMaxHealth() * 0.5F);
            ally[0].addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200, 0));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 4), "엘리시움 블룸 cast");
            h.assertTrue(!ally[0].hasEffect(net.minecraft.world.effect.MobEffects.POISON), "elysium cleanses");
            h.assertTrue(JobTraits14.bloomOn(ally[0]) && JobTraits14.bloomOn(sp), "elysium: undying on the ally and me");
            ally[0].setHealth(ally[0].getMaxHealth() * 0.5F);
            mark[0] = ally[0].getHealth();
        }));
        steps.add(new RpgJobTests.Step(70, () -> h.assertTrue(mmorpg.fabric.job.PriestLine.seeds(sp, z.get(0)) == 5, "seeds gather to five without blooming: "
                + mmorpg.fabric.job.PriestLine.seeds(sp, z.get(0)))));
        steps.add(new RpgJobTests.Step(42, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 32);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "엘리시움 블룸 (2.5 × 8 + 2.4 × 5) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(ally[0].getHealth() - mark[0] >= RpgHealth.maxOf(ally[0]) * 0.25 - 0.01, "elysium heals ≥ 25%: " + (ally[0].getHealth() - mark[0]));
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgCombat.forceCrit = null;
            RpgJobTests.cleanup(sp);
            for (Husk x : z) x.discard();
            RpgJobTests.bye(h, ally[0]);
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 워록 — 2026-12-23 리메이크

    /**
     * 워록 (2026-12-23 리메이크 — 사용자 "진짜 하이리턴 하이 리스크로 할거고 본인 체력만 갈가 먹어"): 체력 소모 = 지금 체력의 몫 (최대 체력 20% 바닥 — 바닥이면 소모 없이
     * 나감) · 크림슨 크로스 (15% → 10 에 4 × 2) · 블러드 윙 (50% · 태세 — 가하는 피해 × 1.6) · 「피의 갈망」 (체력 10% 미만에 스킬 → 최대 체력 15% 회복 · 35초) ·
     * 블러드 체인 (25% → 10 ~ 120 0.6 × 12 · 둔화 · 준 피해 5% 흡혈 — 1초에 최대 체력 3% 까지) · 생귄 레인 (소모 없음 → 10 ~ 200 0.7 × 2 씩 20번 — 2026-12-27 평타 대신) · 피의 창세록 (24 에 24 → 흡혈 5% ·
     * 소모 × 1.5 · 크로스 두 번 교차 · 레인 지금 체력 10%) · 피의 대가 (잃은 체력 1%당 +0.2% · 최대 +15%)
     */
    @GameTest(environment = ENV_WK, maxTicks = 900)
    public void warlockSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "warlock", Map.of("int", 50, "vit", 20), 50);
        RpgJobTests.hold(sp, Weapons.weaponFrom("scepter", 0, "common"));
        Jobs.Job j = Jobs.job("warlock");
        List<Husk> z = new ArrayList<>();
        double[] mark = {0, 0, 0};
        List<RpgJobTests.Step> steps = new ArrayList<>();
        // 크림슨 크로스: 지금 체력 15% → 10 에 X 자 교차 4 × 2 (피의 대가 — 맞을 때 체력 85%)
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            z.add(dummy(h, 0, 4.0));
            RpgJobTests.clearStrays(h, z.get(0));
            sp.setHealth(sp.getMaxHealth());
            mark[0] = sp.getHealth();
            h.assertTrue(JobSkills.press(sp, 1), "크림슨 크로스 cast");
            h.assertTrue(RpgJobTests.close(mark[0] - sp.getHealth(), mark[0] * 0.15, 0.05), "cross: paid 15% of my HP: " + (mark[0] - sp.getHealth()));
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 8.0);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "크림슨 크로스 (4 × 2) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "warlock rule-colored number");
            // 블러드 윙: 지금 체력 50% → 태세 · 가하는 피해 × 1.6 → 그 위에 크로스 (남은 체력의 15%)
            home(h, sp);
            for (Husk x : z) x.discard();
            z.clear();
            z.add(dummy(h, 0, 4.0));
            RpgJobTests.clearStrays(h, z.get(0));
            sp.setHealth(sp.getMaxHealth());
            JobSkills.resetCooldowns(sp);
            double before = RpgCombat.dealtMult.applyAsDouble(sp);
            mark[0] = sp.getHealth();
            h.assertTrue(JobSkills.press(sp, 2), "블러드 윙 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "warlock_wings"), "blood wings: stance");
            h.assertTrue(RpgJobTests.close(mark[0] - sp.getHealth(), mark[0] * 0.5, 0.05), "wings: paid 50%: " + (mark[0] - sp.getHealth()));
            double amp = RpgCombat.dealtMult.applyAsDouble(sp) / JobTraits14.bloodPrice(sp) / before;
            h.assertTrue(Math.abs(amp - 1.6) < 1e-6, "wings: dealt × 1.6 " + amp);
            mark[1] = sp.getHealth();
            h.assertTrue(JobSkills.press(sp, 1), "크림슨 크로스 cast (wings)");
            h.assertTrue(RpgJobTests.close(mark[1] - sp.getHealth(), mark[1] * 0.15, 0.05), "cross (wings): 15% of what is left: " + (mark[1] - sp.getHealth()));
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 8.0); // 날개 × 1.6 · 피의 대가 (체력 42.5%) 가 dealtMult 에 들어 있음
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "크림슨 크로스 (블러드 윙 × 1.6) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            for (Husk x : z) x.discard();
            z.clear();
            JobSystem.setJob(sp, "warlock");
            h.assertTrue(!JobTraits.stanceOn(sp, "warlock_wings"), "job reset ends the blood wings");
            // 바닥 (최대 체력 20%): 25% → 15% 를 다 냄 · 21% → 20% 에서 멈춤 · 20% → 소모 없이 나감 (앞에 과녁 없음 — 피해는 보지 않음)
            double m = RpgHealth.maxOf(sp);
            sp.setHealth((float) (m * 0.25));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 1), "cross at 25%");
            h.assertTrue(RpgJobTests.close(m * 0.25 - sp.getHealth(), m * 0.25 * 0.15, 0.05), "25%: pays 15% of it: " + (m * 0.25 - sp.getHealth()));
            sp.setHealth((float) (m * 0.21));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 1), "cross at 21%");
            h.assertTrue(RpgJobTests.close(sp.getHealth(), m * 0.2, 0.05), "21%: stops at the floor (20%): " + sp.getHealth() / m);
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 1), "cross at the floor still casts");
            h.assertTrue(RpgJobTests.close(sp.getHealth(), m * 0.2, 0.05), "at the floor: no cost " + sp.getHealth() / m);
            // 피의 갈망: 체력 10% 미만에 스킬을 쓰면 최대 체력 15% 회복 (스킬이 나간 뒤 — 8% → 23%) · 35초에 한 번
            sp.setHealth((float) (m * 0.08));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 1), "cross at 8%");
            h.assertTrue(RpgJobTests.close(sp.getHealth(), m * 0.23, m * 0.005), "below 10%: +15% (8% → 23%): " + sp.getHealth() / m);
            h.assertTrue(JobTraits14.healReady(sp) - mmorpg.fabric.Tasks.now() > 600, "the heal waits 35 s");
            sp.setHealth((float) (m * 0.08));
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 1), "cross at 8% again");
            h.assertTrue(RpgJobTests.close(sp.getHealth(), m * 0.08, m * 0.005), "the heal is on its cooldown: " + sp.getHealth() / m);
        }));
        // 블러드 체인: 지금 체력 25% → 4칸 앞 과녁 둘레 6칸 바닥 → 10 ~ 120 0.6 × 12 · 둔화 · 준 피해 5% 흡혈 (1초에 최대 체력 3% 까지)
        steps.add(new RpgJobTests.Step(14, () -> {
            home(h, sp);
            z.add(dummy(h, 0, 4.0));
            RpgJobTests.clearStrays(h, z.get(0));
            sp.setHealth(sp.getMaxHealth() * 0.6F);
            JobSkills.resetCooldowns(sp);
            mark[0] = sp.getHealth();
            h.assertTrue(JobSkills.press(sp, 3), "블러드 체인 cast");
            h.assertTrue(RpgJobTests.close(mark[0] - sp.getHealth(), mark[0] * 0.25, 0.05), "chain: paid 25%: " + (mark[0] - sp.getHealth()));
            mark[1] = sp.getHealth();
        }));
        steps.add(new RpgJobTests.Step(14, () -> {
            h.assertTrue(z.get(0).hasEffect(MobEffects.SLOWNESS), "the chains slow");
            h.assertTrue(sp.getHealth() > mark[1], "the chains drink: +" + (sp.getHealth() - mark[1]));
        }));
        steps.add(new RpgJobTests.Step(110, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(3), 7.2);
            h.assertTrue(RpgJobTests.close(TestDummies.dealt(z.get(0)), want, want * 0.06), "블러드 체인 (0.6 × 12 — 흡혈로 피의 대가가 조금씩 바뀜) "
                    + TestDummies.dealt(z.get(0)) + " vs " + want);
            // 생귄 레인: 체력 소모 없음 → 10 부터 10틱마다 두 발 (0.7 × 2 — 2026-12-27 평타 대신 0.5 → 0.7) — 200 까지 40발 = 28
            home(h, sp);
            for (Husk x : z) x.discard();
            z.clear();
            z.add(dummy(h, 0, 4.0));
            RpgJobTests.clearStrays(h, z.get(0));
            sp.setHealth(sp.getMaxHealth());
            JobSkills.resetCooldowns(sp);
            mark[0] = sp.getHealth();
            h.assertTrue(JobSkills.press(sp, 0), "생귄 레인 cast");
            h.assertTrue(Math.abs(mark[0] - sp.getHealth()) < 1e-3, "rain: no HP cost");
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 1.4);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "생귄 레인 first pair (0.7 × 2) " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        steps.add(new RpgJobTests.Step(192, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 28.0);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "생귄 레인 (0.7 × 40) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            // 피의 창세록: 소모 없음 → 24 에 둘레 7칸 24 → 15초 동안 흡혈 5% (1초에 최대 체력 3% 까지 — 2026-12-26) · 체력 소모 × 1.5
            home(h, sp);
            for (Husk x : z) x.discard();
            z.clear();
            z.add(dummy(h, 0, 3.0));
            RpgJobTests.clearStrays(h, z.get(0));
            sp.setHealth(sp.getMaxHealth());
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 4), "피의 창세록 cast");
        }));
        steps.add(new RpgJobTests.Step(26, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 24.0);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "피의 창세록 (24) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(JobTraits14.revelOn(sp), "the revelation is on (crown worn)");
            // 창세록 동안: 크로스 소모 × 1.5 (22.5%) · 되돌아오며 한 번 더 교차 (4 × 4 — 10 · 20) · 들어간 피해 5% 흡혈
            for (Husk x : z) x.discard();
            z.clear();
            z.add(dummy(h, 0, 4.0));
            RpgJobTests.clearStrays(h, z.get(0));
            JobSkills.resetCooldowns(sp);
            mark[0] = sp.getHealth();
            h.assertTrue(JobSkills.press(sp, 1), "크림슨 크로스 cast (revelation)");
            h.assertTrue(RpgJobTests.close(mark[0] - sp.getHealth(), mark[0] * 0.225, 0.05), "revelation: cost × 1.5 (22.5%): " + (mark[0] - sp.getHealth()));
            mark[1] = sp.getHealth();
        }));
        steps.add(new RpgJobTests.Step(22, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 16.0);
            h.assertTrue(RpgJobTests.close(TestDummies.dealt(z.get(0)), want, want * 0.04), "크림슨 크로스 (창세록 — 4 × 4) " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.getHealth() > mark[1], "lifesteal while the crown is on: +" + (sp.getHealth() - mark[1]));
            // 생귄 레인 (창세록): 지금 체력 10% (× 1.5 아님)
            mark[0] = sp.getHealth();
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 0), "생귄 레인 cast (revelation)");
            h.assertTrue(RpgJobTests.close(mark[0] - sp.getHealth(), mark[0] * 0.1, 0.05), "revelation: the rain costs 10%: " + (mark[0] - sp.getHealth()));
            for (Husk x : z) x.discard();
            z.clear();
            JobSystem.setJob(sp, "warlock");
            h.assertTrue(!JobTraits14.revelOn(sp), "job reset ends the revelation (crown · rain)");
            // 피의 대가: 잃은 체력 1%당 주는 피해 + (평타 · 직업 스킬 · 룬 — RpgCombat.dealtMult) — 1%당 +0.2% · 체력 25% 아래는 같음 (최대 +15%)
            sp.setHealth(sp.getMaxHealth());
            h.assertTrue(Math.abs(JobTraits14.bloodPrice(sp) - 1) < 1e-9, "full HP: no price " + JobTraits14.bloodPrice(sp));
            double full = RpgCombat.dealtMult.applyAsDouble(sp);
            sp.setHealth(sp.getMaxHealth() * 0.5F);
            h.assertTrue(Math.abs(JobTraits14.bloodPrice(sp) - 1.1) < 1e-4 && Math.abs(RpgCombat.dealtMult.applyAsDouble(sp) / full - 1.1) < 1e-4,
                    "half HP: dealt × 1.1 " + JobTraits14.bloodPrice(sp));
            sp.setHealth(sp.getMaxHealth() * 0.25F);
            h.assertTrue(Math.abs(JobTraits14.bloodPrice(sp) - 1.15) < 1e-4, "25% HP: 75% lost → × 1.15 (the cap) " + JobTraits14.bloodPrice(sp));
            sp.setHealth(sp.getMaxHealth() * 0.05F);
            h.assertTrue(Math.abs(JobTraits14.bloodPrice(sp) - 1.15) < 1e-4, "5% HP: capped at 75% lost → × 1.15 " + JobTraits14.bloodPrice(sp));
            sp.setHealth(sp.getMaxHealth());
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgCombat.forceCrit = null;
            RpgJobTests.cleanup(sp);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 피닉스 가드 — 2026-11-06 (다시 — 푸른 불사조)

    /**
     * 2026-11-28 수호기사 각성 이그드라실 워든 (피닉스 가드 자리): 뿌리 내림 (막으면 반격 + 밀려나지 않음 + 다음 틱 수액 — 막은 피해 25% 로 가장 위험한 아군 회복) · 루트 그래스프
     * (8 에 4 · 끌어옴) · 오크 램 (닿은 과녁 2.4) · 쏜 바인드 (10 에 4.8 · 묶음 → 36 에 2.4) · 바크 아머 (−25% · 수액 두 배 · 막으면 가시) · 월드 트리 포트리스 (10 에 8 → 요새
     * 안의 아군 회복 → 170 에 24)
     */
    @GameTest(environment = ENV_YW, maxTicks = 560)
    public void wardenSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "yggwarden", Map.of("vit", 70), 50);
        RpgJobTests.hold(sp, Weapons.weaponFrom("shield", 0, "common"));
        Jobs.Job j = Jobs.job("yggwarden");
        double sap = j.trait().def().numOr("sap", 0.25);
        List<Husk> z = new ArrayList<>();
        ServerPlayer[] ally = {null};
        double[] mark = {0, 0, 0};
        List<RpgJobTests.Step> steps = new ArrayList<>();
        // 루트 그래스프: 3칸 앞 과녁 — 8 에 4 (반격 0) · 끌어옴은 허스크 (밀 수 있음) 를 내 앞으로
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            JobTraits4.setCounter(sp, 0);
            z.add(dummy(h, 0, 3.5));
            RpgJobTests.clearStrays(h, z.get(0));
            sp.setHealth(sp.getMaxHealth());
            mark[1] = Math.hypot(z.get(0).getX() - sp.getX(), z.get(0).getZ() - sp.getZ());
            h.assertTrue(JobSkills.press(sp, 0), "루트 그래스프 cast");
        }));
        steps.add(new RpgJobTests.Step(6, () -> h.assertTrue(TestDummies.dealt(z.get(0)) == 0, "no damage before the roots (8)")));
        steps.add(new RpgJobTests.Step(10, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 4);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "루트 그래스프 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "yggwarden rule-colored number");
        }));
        // 뿌리 내림: 왼쪽 2칸 아군 (체력 50%) · 앞 과녁의 평타를 웅크려 막음 → 반격 c (막은 양 × 30%) · 밀려나지 않음 → 다음 틱에 그 아군 회복 c ÷ 0.3 × 0.25
        steps.add(new RpgJobTests.Step(4, () -> {
            home(h, sp);
            JobTraits4.setCounter(sp, 0);
            JobTraits15.testClear(sp);
            ally[0] = RpgJobTests.allyAt(h, sp, -2, 0);
            ally[0].setHealth(ally[0].getMaxHealth() * 0.5F);
            sp.setHealth(sp.getMaxHealth());
            mark[2] = ally[0].getHealth();
            float hp = sp.getHealth();
            sp.setShiftKeyDown(true);
            float next = RpgHealth.onLoss(sp, sp.damageSources().mobAttack(z.get(0)), hp, hp - 10F);
            sp.setShiftKeyDown(false);
            sp.setHealth(next);
            mark[0] = JobTraits4.counter(sp);
            h.assertTrue(mark[0] > 0, "blocked → counter " + mark[0]);
            h.assertTrue(RpgCombat.isSteadfast(sp), "rooted: steadfast while blocking");
            h.assertTrue(JobTraits15.sapGiven(sp) == 0, "the sap comes the next tick");
        }));
        steps.add(new RpgJobTests.Step(2, () -> {
            double want = mark[0] / 0.3 * sap;
            h.assertTrue(RpgJobTests.close(JobTraits15.sapGiven(sp), want, 1e-3 + want * 1e-3) && RpgJobTests.close(ally[0].getHealth() - mark[2], want, 0.05 + want * 1e-3),
                    "root sap: 25% of the blocked hit heals the most endangered ally: " + JobTraits15.sapGiven(sp) + " / " + (ally[0].getHealth() - mark[2]) + " vs " + want);
        }));
        // 오크 램: 앞 3칸 과녁 — 닿으면 2.4
        steps.add(new RpgJobTests.Step(4, () -> {
            for (Husk x : z) x.discard();
            z.clear();
            JobTraits4.setCounter(sp, 0);
            home(h, sp);
            RpgJobTests.moveAlly(ally[0], sp, -4, -3);
            z.add(dummy(h, 0, 3.0));
            RpgJobTests.clearStrays(h, z.get(0));
            mark[1] = sp.position().z;
            h.assertTrue(JobSkills.press(sp, 1), "오크 램 cast");
        }));
        steps.add(new RpgJobTests.Step(10, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 2.4);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "오크 램 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(sp.position().z - mark[1] > 0.4, "rammed forward: " + (sp.position().z - mark[1]));
        }));
        // 쏜 바인드: 2.5칸 앞 과녁 — 10 에 4.8 · 묶음 → 36 에 2.4
        steps.add(new RpgJobTests.Step(4, () -> {
            for (Husk x : z) x.discard();
            z.clear();
            JobTraits4.setCounter(sp, 0);
            home(h, sp);
            z.add(dummy(h, 0, 2.5));
            RpgJobTests.clearStrays(h, z.get(0));
            h.assertTrue(JobSkills.press(sp, 2), "쏜 바인드 cast");
        }));
        steps.add(new RpgJobTests.Step(13, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 4.8);
            var slow = z.get(0).getEffect(MobEffects.SLOWNESS);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "쏜 바인드 rise " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(slow != null && slow.getAmplifier() >= 10, "rooted by the thorn vines");
        }));
        steps.add(new RpgJobTests.Step(26, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 7.2);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "쏜 바인드 " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        // 바크 아머: 태세 — 받는 피해 −25% · 막으면 수액 두 배 · 가시 (2.5칸 과녁에 위력 × 0.4)
        steps.add(new RpgJobTests.Step(4, () -> {
            JobTraits4.setCounter(sp, 0);
            JobTraits15.testClear(sp);
            // 쏜 바인드 찢음 (36) 의 연속 피해 막기가 7틱 남아 가시 (무적 시간이면 버림) 가 버려졌음 — CI 46149108920
            z.get(0).setInvulnerableTime(0);
            z.get(0).damageCooldownTime = 0;
            mark[0] = TestDummies.dealt(z.get(0));
            h.assertTrue(JobSkills.press(sp, 3), "바크 아머 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "yggwarden_bark") && RpgCombat.isSteadfast(sp), "bark stance · steadfast");
            RpgJobTests.moveAlly(ally[0], sp, -2, 0);
            ally[0].setHealth(ally[0].getMaxHealth() * 0.5F);
            mark[2] = ally[0].getHealth();
            sp.setHealth(sp.getMaxHealth());
            float hp = sp.getHealth();
            sp.setShiftKeyDown(true);
            float next = RpgHealth.onLoss(sp, sp.damageSources().mobAttack(z.get(0)), hp, hp - 10F);
            sp.setShiftKeyDown(false);
            sp.setHealth(next);
            mark[1] = JobTraits4.counter(sp);
        }));
        steps.add(new RpgJobTests.Step(2, () -> {
            double want = mark[1] / 0.3 * sap * 2;
            h.assertTrue(RpgJobTests.close(JobTraits15.sapGiven(sp), want, 1e-3 + want * 1e-3), "bark doubles the sap: " + JobTraits15.sapGiven(sp) + " vs " + want);
            h.assertTrue(TestDummies.dealt(z.get(0)) > mark[0], "bark thorns hit the near target: " + (TestDummies.dealt(z.get(0)) - mark[0]));
            // 월드 트리 포트리스: 태세를 끝내고 · 3칸 앞 과녁 · 아군 (체력 50%) 은 요새 안 — 10 에 8 → 30 에 회복 (2%) → 170 에 24
            JobTraits.testEndStance(sp);
            for (Husk x : z) x.discard();
            z.clear();
            JobTraits4.setCounter(sp, 0);
            home(h, sp);
            z.add(dummy(h, 0, 3.0));
            RpgJobTests.clearStrays(h, z.get(0));
            RpgJobTests.moveAlly(ally[0], sp, -2, 1);
            ally[0].setHealth(ally[0].getMaxHealth() * 0.5F);
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 4), "월드 트리 포트리스 cast");
        }));
        steps.add(new RpgJobTests.Step(13, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 8);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "포트리스 rise " + TestDummies.dealt(z.get(0)) + " vs " + want);
            mark[2] = ally[0].getHealth();
        }));
        steps.add(new RpgJobTests.Step(24, () -> h.assertTrue(ally[0].getHealth() > mark[2] + 0.01, "the fortress heals the ally inside: " + (ally[0].getHealth() - mark[2]))));
        steps.add(new RpgJobTests.Step(140, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 32);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "월드 트리 포트리스 " + TestDummies.dealt(z.get(0)) + " vs " + want);
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgJobTests.cleanup(sp);
            if (ally[0] != null) h.getLevel().getServer().getPlayerList().remove(ally[0]);
            for (Husk x : z) x.discard();
            RpgGearTests.done(h, sp);
        });
    }

    /**
     * 2026-12-26 다크 나이트 명계불 집행관 (사용자 "다크나이트 먼가 스킬셋이 너무 촌티나는데 재 설계하자" · 카드 명계불 집행관 — 망치 · 체력 소모 그대로): 고스트플레임 크래시
     * (지금 체력 10% → 4 에 앞 1.6 · 낙인 +2 → 16 에 땅을 타는 혼불 셋이 가까운 적에게 0.8 씩) · 데스 마치 (겨눈 과녁 앞까지 내달림 → 8 에 2.4 · 묶음 · 낙인 +1) · 헬 그립
     * (15% → 6 · 16 · 26 에 둘레 5칸 0.8 → 28 에 뛰어올라 38 에 가운데 3칸 4.8) · 헬하임 아머 (50% → 망치 평타 + 위력 × 0.8 · 흡혈 5% (1초 최대 체력 3%) · 낙인 +1) · 라스트 벨 (10 · 20 ·
     * 30 에 둘레 9칸 2 → 46 에 처형대 둘레 4.5칸 26 · 기절 → 체력 10% + 낙인 하나당 5% 아래면 처형). 특성 낙인: 낙인 하나당 그 적이 잃은 체력 1% 마다 받는 피해 +0.08%
     */
    @GameTest(environment = ENV_DK, maxTicks = 560)
    public void darkknightSkills(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "darkknight", Map.of("vit", 70, "str", 20), 50);
        Weapon w = Weapons.weaponFrom("hammer", 0, "common");
        RpgJobTests.hold(sp, w);
        Jobs.Job j = Jobs.job("darkknight");
        List<Husk> z = new ArrayList<>();
        Husk[] mob = new Husk[2];
        double[] mark = {0, 0, 0, 0};
        List<RpgJobTests.Step> steps = new ArrayList<>();
        // 낙인 배율: 체력 50% 과녁에 낙인 3 → × 1.12 (낙인 없는 같은 과녁과 평타를 견줌), 낙인은 3 까지 · 8초
        steps.add(new RpgJobTests.Step(1, () -> {
            home(h, sp);
            RpgCombat.forceCrit = false;
            JobTraits15.testClear(sp);
            for (int i = 0; i < 2; i++) {
                mob[i] = mortal(h, i == 0 ? -1.0 : 1.0, 2.0, 1024F); // 체력 1024 의 50% (float 칸이 고움 — 1천만이면 0.5 칸이라 평타 몇 점이 뭉개짐)
                mob[i].setHealth(512F);
            }
            RpgJobTests.clearStrays(h, mob[0], mob[1]);
            JobTraits15.setBrands(sp, mob[0], 5);
            h.assertTrue(JobTraits15.brands(sp, mob[0]) == 3 && JobTraits15.brands(sp, mob[1]) == 0, "brands cap at 3: " + JobTraits15.brands(sp, mob[0]));
            double want = 1 + j.trait().def().numOr("exec", 0) * 3 * 0.5;
            h.assertTrue(Math.abs(want - 1.12) < 1e-9 && Math.abs(JobTraits15.brandMultOf(sp, mob[0]) - want) < 1e-4, "3 brands at 50% HP → × 1.12: "
                    + JobTraits15.brandMultOf(sp, mob[0]));
            h.assertTrue(JobTraits15.brandMultOf(sp, mob[1]) == 1, "no brand → × 1");
            mark[0] = mob[0].getHealth();
            mark[1] = mob[1].getHealth();
            sp.attack(mob[0]);
            sp.attack(mob[1]);
            double a = mark[0] - mob[0].getHealth();
            double b = mark[1] - mob[1].getHealth();
            h.assertTrue(b > 0 && Math.abs(a / b - want) < 0.01, "a branded hit lands × 1.12: " + a + " / " + b);
            for (Husk x : mob) x.discard();
        }));
        // 고스트플레임 크래시: 2.5칸 앞 과녁 (내려찍기 — 혼불 둘) · 왼쪽 멀리 과녁 (앞 3.5칸 밖 · 내려찍은 곳 8칸 안 — 혼불 하나) — 지금 체력 10% → 4 에 1.6 → 16 에 혼불
        steps.add(new RpgJobTests.Step(4, () -> {
            home(h, sp);
            JobTraits15.testClear(sp);
            z.add(dummy(h, 0, 2.5));
            z.add(dummy(h, -3.0, 6.0));
            RpgJobTests.clearStrays(h, z.get(0), z.get(1));
            sp.setHealth(sp.getMaxHealth());
            mark[0] = sp.getHealth();
            h.assertTrue(JobSkills.press(sp, 0), "고스트플레임 크래시 cast");
            h.assertTrue(RpgJobTests.close(mark[0] - sp.getHealth(), mark[0] * 0.1, 0.05), "crash feeds 10% of my HP: " + (mark[0] - sp.getHealth()));
        }));
        steps.add(new RpgJobTests.Step(6, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(0), 1.6);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "고스트플레임 크래시 내려찍기 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(TestDummies.dealt(z.get(1)) == 0 && JobTraits15.brands(sp, z.get(0)) == 2, "the far one waits for a wisp · paid smash brands 2: "
                    + JobTraits15.brands(sp, z.get(0)));
            h.assertTrue(RpgJobTests.ruleNumber(h, z.get(0), j), "darkknight rule-colored number");
        }));
        steps.add(new RpgJobTests.Step(13, () -> {
            double near = RpgJobTests.expected(sp, j, j.skill(0), 3.2);
            double far = RpgJobTests.expected(sp, j, j.skill(0), 0.8);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), near), "고스트플레임 크래시 (1.6 + 혼불 둘 1.6) " + TestDummies.dealt(z.get(0)) + " vs " + near);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(1)), far), "a wisp hunts the far one (0.8) " + TestDummies.dealt(z.get(1)) + " vs " + far);
            h.assertTrue(JobTraits15.brands(sp, z.get(0)) == 3 && JobTraits15.brands(sp, z.get(1)) == 2, "brands 3 · 2: " + JobTraits15.brands(sp, z.get(0)) + " · "
                    + JobTraits15.brands(sp, z.get(1)));
        }));
        // 데스 마치: 5칸 앞 과녁 (겨눔) — 2 ~ 6 그 앞까지 내달림 → 8 에 내려찍기 2.4 · 묶음 · 낙인 +1 (체력은 바치지 않음)
        steps.add(new RpgJobTests.Step(4, () -> {
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 0, 5.0));
            RpgJobTests.clearStrays(h, z.get(0));
            JobTraits15.testClear(sp);
            sp.setHealth(sp.getMaxHealth());
            mark[0] = sp.getHealth();
            mark[1] = sp.getZ();
            h.assertTrue(JobSkills.press(sp, 1), "데스 마치 cast");
        }));
        steps.add(new RpgJobTests.Step(10, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(1), 2.4);
            h.assertTrue(sp.getZ() - mark[1] > 2.0 && sp.distanceTo(z.get(0)) < 2.6 && sp.getZ() < z.get(0).getZ(), "marched up to it: " + (sp.getZ() - mark[1]) + " · "
                    + sp.distanceTo(z.get(0)) + " · me " + sp.position() + " · it " + z.get(0).position());
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want), "데스 마치 " + TestDummies.dealt(z.get(0)) + " vs " + want);
            h.assertTrue(z.get(0).hasEffect(MobEffects.SLOWNESS) && sp.getHealth() >= mark[0] - 1e-3 && JobTraits15.brands(sp, z.get(0)) == 1, "rooted · no HP paid · brand 1");
        }));
        // 헬 그립: 앞 3칸 (겨눔 — 가운데) · 왼쪽 앞 (가운데에서 1.8칸) · 왼쪽 멀리 (4.7칸 — 둘레 5칸 안 · 가운데 3칸 (+ 몸 여유) 밖) 과녁 — 지금 체력 15% → 6 · 16 · 26 에
        // 셋 다 0.8 → 28 에 뛰어올라 38 에 가까운 둘 4.8 (큰 숫자). 시험 자리는 x 8 · z 8 칸부터 벽 (z 8 에 세운 과녁은 벽 속 — 숨막힘 무적 시간에 움켜쥠 하나가 막힘)
        steps.add(new RpgJobTests.Step(4, () -> {
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 0, 3.0));
            z.add(dummy(h, -1.5, 4.0));
            z.add(dummy(h, -4.0, 5.5));
            RpgJobTests.clearStrays(h, z.get(0), z.get(1), z.get(2));
            JobTraits15.testClear(sp);
            sp.setHealth(sp.getMaxHealth());
            mark[0] = sp.getHealth();
            h.assertTrue(JobSkills.press(sp, 2), "헬 그립 cast");
            h.assertTrue(RpgJobTests.close(mark[0] - sp.getHealth(), mark[0] * 0.15, 0.05), "grip feeds 15% of my HP: " + (mark[0] - sp.getHealth()));
        }));
        // 움켜쥠은 10틱 사이 (무적 시간과 같음) 라 무적 시간이 한 틱 늦게 풀리면 한 틱씩 밀림 (6 · 17 · 28) — 30 에 셈
        steps.add(new RpgJobTests.Step(30, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 2.4);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), want), "헬 그립 움켜쥠 0.8 × 3 " + TestDummies.dealt(z.get(0)) + " / "
                    + TestDummies.dealt(z.get(1)) + " / " + TestDummies.dealt(z.get(2)) + " vs " + want);
            for (Husk x : z) h.assertTrue(JobTraits15.brands(sp, x) == 3, "grabbed → brands 3: " + JobTraits15.brands(sp, x));
        }));
        steps.add(new RpgJobTests.Step(12, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(2), 7.2);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want) && RpgJobTests.near(TestDummies.dealt(z.get(1)), want), "헬 그립 (2.4 + 처형 4.8) "
                    + TestDummies.dealt(z.get(0)) + " / " + TestDummies.dealt(z.get(1)) + " vs " + want);
            double far = RpgJobTests.expected(sp, j, j.skill(2), 2.4);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(2)), far), "the far one is not crushed " + TestDummies.dealt(z.get(2)));
            h.assertTrue(sp.distanceTo(z.get(0)) < 2.2, "leapt onto the grip: " + sp.distanceTo(z.get(0)));
        }));
        // 헬하임 아머: 지금 체력 50% (최대 체력 20% 바닥) → 태세 — 망치 평타 = 평타 + 위력 × 0.8 (명계불) · 준 피해 5% 흡혈 (2026-12-26 — 1초에 최대 체력 3% 까지 · 전 12%)
        // · 낙인 +1 · 공격 속도 그대로
        steps.add(new RpgJobTests.Step(4, () -> {
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 0, 2.0));
            RpgJobTests.clearStrays(h, z.get(0));
            JobTraits15.testClear(sp);
            mark[1] = RpgCombat.attackSpeed.applyAsDouble(sp);
            sp.setHealth(sp.getMaxHealth());
            mark[0] = sp.getHealth();
            h.assertTrue(JobSkills.press(sp, 3), "헬하임 아머 cast");
            h.assertTrue(JobTraits.stanceOn(sp, "darkknight_frenzy") && RpgCombat.isSteadfast(sp), "helheim armor: stance · steadfast");
            h.assertTrue(RpgJobTests.close(mark[0] - sp.getHealth(), mark[0] * 0.5, 0.05), "armor feeds 50% of my HP: " + (mark[0] - sp.getHealth()));
            h.assertTrue(Math.abs(RpgCombat.attackSpeed.applyAsDouble(sp) / mark[1] - 1) < 1e-6, "attack speed unchanged");
        }));
        steps.add(new RpgJobTests.Step(4, () -> {
            RpgCombat.forceCrit = false;
            mark[2] = TestDummies.dealt(z.get(0));
            mark[0] = sp.getHealth();
            mmorpg.fabric.job.JobLeech.testClear(sp);
            double want = RpgJobTests.basic(sp, w) + raw(sp, j, 0.8);
            sp.attack(z.get(0));
            double got = TestDummies.dealt(z.get(0)) - mark[2];
            h.assertTrue(RpgJobTests.near(got, want), "ghostflame: basic + power × 0.8 " + got + " vs " + want);
            // 2026-12-26 직업 흡혈 한 길: 준 피해 × 5% · 1초에 최대 체력 3% 까지 (JobLeech)
            double steal = j.skill(3).num("steal", 0);
            double leech = Math.min(got * steal, mmorpg.fabric.RpgHealth.maxOf(sp) * mmorpg.fabric.job.JobLeech.cap());
            h.assertTrue(Math.abs(steal - 0.05) < 1e-9 && Math.abs(sp.getHealth() - mark[0] - leech) < 0.02 + leech * 0.01,
                    "lifesteal 5% (cap 3%/s): " + (sp.getHealth() - mark[0]) + " vs " + leech + " of " + got);
            h.assertTrue(JobTraits15.brands(sp, z.get(0)) == 1, "an armored basic brands 1: " + JobTraits15.brands(sp, z.get(0)));
            // 헬하임 아머에 낸 피 50% 만큼 피의 대가 (2026-12-19 7판 price 0.2 → 50% 를 잃으면 ×1.1)
            h.assertTrue(JobTraits14.bloodPrice(sp) > 1 + j.trait().def().numOr("price", 0) * 0.1, "the paid blood raises the price: " + JobTraits14.bloodPrice(sp));
        }));
        // 라스트 벨: 처형대 (앞 3.5칸) 가운데 과녁 · 그 왼쪽 앞 (2.2칸) · 왼쪽 뒤 (처형대에서 6칸 — 둘레 9칸 안 · 처형대 4.5칸 밖) + 처형대의 쓰러지는 과녁 둘 (체력 20% → 처형 ·
        // 40% → 기절) — 10 · 20 · 30 에 다섯 다 2 → 46 에 처형대 넷 26 · 기절 → 체력 10% + 낙인 셋 15% = 25% 아래는 처형
        steps.add(new RpgJobTests.Step(4, () -> {
            JobSystem.setJob(sp, "darkknight");
            for (Husk x : z) x.discard();
            z.clear();
            home(h, sp);
            z.add(dummy(h, 0, 3.5));
            z.add(dummy(h, -2.0, 4.5));
            z.add(dummy(h, -4.0, -1.0));
            for (int i = 0; i < 2; i++) {
                mob[i] = mortal(h, i == 0 ? 1.5 : 2.5, i == 0 ? 3.0 : 4.5, 1024F);
                mob[i].getAttribute(Attributes.MAX_HEALTH).setBaseValue(1.0e7);
                mob[i].setHealth(i == 0 ? 2.0e6F : 4.0e6F);
            }
            RpgJobTests.clearStrays(h, z.get(0), z.get(1), z.get(2), mob[0], mob[1]);
            JobTraits15.testClear(sp);
            mark[3] = JobTraits15.executions;
            sp.setHealth(sp.getMaxHealth());
            JobSkills.resetCooldowns(sp);
            h.assertTrue(JobSkills.press(sp, 4), "라스트 벨 cast");
        }));
        steps.add(new RpgJobTests.Step(8, () -> h.assertTrue(TestDummies.dealt(z.get(0)) == 0, "nothing before the first toll (10)")));
        steps.add(new RpgJobTests.Step(26, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 6);
            for (Husk x : z) h.assertTrue(RpgJobTests.near(TestDummies.dealt(x), want), "라스트 벨 종 2 × 3 " + TestDummies.dealt(x) + " vs " + want);
            h.assertTrue(JobTraits15.brands(sp, mob[0]) == 3 && mob[0].isAlive(), "three tolls → brands 3: " + JobTraits15.brands(sp, mob[0]));
        }));
        steps.add(new RpgJobTests.Step(16, () -> {
            double want = RpgJobTests.expected(sp, j, j.skill(4), 32);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(0)), want) && RpgJobTests.near(TestDummies.dealt(z.get(1)), want), "라스트 벨 (6 + 단두대 26) "
                    + TestDummies.dealt(z.get(0)) + " / " + TestDummies.dealt(z.get(1)) + " vs " + want);
            double far = RpgJobTests.expected(sp, j, j.skill(4), 6);
            h.assertTrue(RpgJobTests.near(TestDummies.dealt(z.get(2)), far), "outside the block: tolls only " + TestDummies.dealt(z.get(2)) + " vs " + far);
            h.assertTrue(z.get(0).hasEffect(MobEffects.SLOWNESS), "the chopped are stunned");
            h.assertTrue(!mob[0].isAlive() && JobTraits15.executions == mark[3] + 1, "20% HP · 3 brands (line 25%) → executed: " + mob[0].isAlive() + " · "
                    + (JobTraits15.executions - mark[3]));
            h.assertTrue(mob[1].isAlive() && mob[1].hasEffect(MobEffects.SLOWNESS), "40% HP survives the line · stunned: " + mob[1].getHealth() / mob[1].getMaxHealth());
        }));
        RpgJobTests.chain(h, steps, 0, () -> {
            RpgCombat.forceCrit = null;
            RpgJobTests.cleanup(sp);
            for (Husk x : z) x.discard();
            for (Husk x : mob) if (x != null) x.discard();
            RpgGearTests.done(h, sp);
        });
    }
}
