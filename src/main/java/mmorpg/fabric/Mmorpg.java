package mmorpg.fabric;

import mmorpg.core.Rules;
import mmorpg.fabric.rune.RuneSystem;
import mmorpg.fabric.skill.SkillCore;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * MMO RPG (자바 에디션 · Fabric). 베드락 애드온 "MMO RPG 시스템" 의 이식 — 1단계: 스탯 · 레벨 포인트 · RPG 체력 ·
 * 무기 (요구 스탯 · 피해 공식 · 활 · 완드) · 피해 숫자, 2단계: 무기 3D 모델 · 이펙트 그림 (활 · 완드 · 참격),
 * 3단계: 초월 무기 스킬 (mmorpg.fabric.skill) · 룬 80종 (mmorpg.fabric.rune), 4단계: 갑옷 · 재료 (mmorpg.fabric.gear) …
 * 밸런스 수치와 공식은 규칙 코어 (mmorpg.core, rules.json) 를 그대로 씀.
 */
public final class Mmorpg implements ModInitializer {
    /** 모드 id (fabric.mod.json) — 플레이어 데이터 · 패킷 · 화면 이름 */
    public static final String MOD_ID = "mmorpg";
    /** 아이템 · 그림 이름공간: 애드온과 같은 rpg (rpg:sword_l10_rare) */
    public static final String NS = "rpg";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        Rules.get(); // rules.json 을 처음에 읽음 (잘못되었으면 여기서 바로 실패)
        RpgData.init();
        Props.init(); // 베드락 동적 속성 (엔티티 · 플레이어 · 세계)
        RpgParticles.init();
        mmorpg.fabric.gear.WeaponEnhance.init(); // 무기 강화 단계 (아이템 구성 요소 — 아이템보다 먼저)
        mmorpg.fabric.gear.WeaponData.init(); // 2026-12-11 무기 컨셉: 부옵션 (아이템 구성 요소)
        mmorpg.fabric.rune.Breakthrough.initComponent(); // 룬 돌파 단계 (8단계 — 아이템 구성 요소)
        RpgItems.init();
        RpgNet.init();
        mmorpg.fabric.ui.Forms.init(); // 서버 창 (상자 창 · 대화창 · 버튼 목록 · 입력창)
        mmorpg.fabric.ui.EnderWindow.init(); // 스탯 창 아랫줄 엔더 상자 (어디서나 내 엔더 상자)
        Tasks.init();
        MemLog.init(); // 2026-12-25 게임 시험 서버의 메모리 기록 (-Dmmorpg.memlog)
        Notify.init();
        RpgStats.init();
        RpgHealth.init();
        RpgCombat.init();
        DamageNumbers.init();
        Fighting.init(); // 2027-01-02 싸우는 중인지 (플레이어 창 막기)
        FxDisplays.init(); // 0.18.0 연출용 표시 엔티티 (대지 가르기의 대검 · 들리는 땅)
        mmorpg.fabric.vfx.Vfx.init(); // 2026-11-11 3D 효과 엔진 (모드 없는 클라이언트도 보는 입체 소품 · 2D 그림 — 글꼴 rpg:vfx)
        mmorpg.fabric.vfx.PBridge.init(); // 2026-11-12 모드 없는 클라이언트의 파티클 다리 (애드온 파티클 · 2D 판 → 같은 계산의 글자 표시 — 글꼴 rpg:vfxp)
        SkillCore.init(); // 스킬 도구 (Kit · Guards · Status · 도발 — 직업 스킬 · 룬 · 보스). 2026-11-16 무기 스킬 (Transcend) 은 지움
        RuneSystem.init();
        mmorpg.fabric.job.JobSystem.init(); // 0.27.0 직업 (전직 · 직업 스킬 칸 다섯 · 특성 · /job — 직업 스킬 칸 패킷은 RuneSystem 의 SkillBar 가 등록)
        mmorpg.fabric.gear.ArmorSystem.init();
        mmorpg.fabric.gear.WeaponConvert.init(); // 2026-12-11 무기 컨셉: 접속 때 예전 조합 무기 → 컨셉 무기
        mmorpg.fabric.shop.ShopCommands.init();
        mmorpg.fabric.npc.Npcs.init();
        mmorpg.fabric.npc.NpcEditor.init(); // NPC · 퀘스트 설정 창 (Npcs 훅 · /npc)
        mmorpg.fabric.npc.GodNpcs.init(); // 2026-11-28 원소신 NPC 다섯 (스킨 패치 · 머리 · 손 · 둘레 소품 · 파티클 — /godnpc · /원소신)
        mmorpg.fabric.gear.NpcToolItem.onUse = mmorpg.fabric.npc.Npcs::onToolUse;
        mmorpg.fabric.npc.Dummy.init();
        mmorpg.fabric.mob.RpgEntities.init(); // 몬스터 6 · 보스 10 · 소품 10 · 탈것 (애드온 엔티티 그대로)
        mmorpg.fabric.mount.MountItems.init(); // 탈것 아이템 (mounts.json — 쓰면 내 탈것 목록에)
        mmorpg.fabric.mount.Mounts.init(); // 탈것 부르기 · 고르기 · 탄 동안 막기 · /mount
        mmorpg.fabric.duel.DuelSystem.init(); // 결투 (/pvp · /결투 — 신청 · 수락 · 피해 감소 · 쓰러지지 않음 · 연출)
        mmorpg.fabric.social.Social.init(); // 2026-12-24 친구 (/친구) · 플레이어 창 (Shift + 우클릭) · 거래 (/거래)
        mmorpg.fabric.character.Characters.init(); // 2026-12-24 캐릭터 여러 개 (접속하면 모험가의 서 · 2칸 + 골드 · 바꾸기 · 지우기 · 같이 쓰는 것)
        mmorpg.fabric.party.PartySystem.init(); // 2026-12-03 파티 (/파티 · /party — 초대 · 파티 창 · 회복 · 버프는 파티원에게만 (결투 다음 — RuneKit.canAssist 를 감쌈) · 보스 기여도)
        mmorpg.fabric.boss.Arena.init(); // 보스 제단 목록 · 필드
        mmorpg.fabric.boss.Ticking.init(); // 붙잡아 둘 땅 (큰 필드 · 세계수)
        mmorpg.fabric.mob.Monsters.init(); // 일반 몬스터 6종 (싸움 · 이름표 · 회복 · 경험치 · 전리품) · 사냥터 · /mob · /mobzone
        mmorpg.fabric.tree.WorldTree.init(); // 세계수 (/worldtree — 심기 · 자라기 · 되돌리기)
        mmorpg.fabric.field.FieldWorld.init(); // 2026-11-07 섬 맵 (월드 유형 mmorpg:field — 지형 생성기 · 섬 바이옴 · 세계 경계 · 시작 자리; 2026-11-28 다리 없음 — 이동 지점 돌 · 바다 끝 안개)
        mmorpg.fabric.boss.ArenaGuard.init(); // 제단 블록 9종 · 보스 필드 짓기 · 필드 보호
        mmorpg.fabric.boss.Bosses.init(); // 보스 엔진 (제단 누르기 · 소환 · 싸움 · 보상) · 보스 모듈 · /boss
        mmorpg.fabric.boss.RaidWeekly.init(); // 2026-12-27 주간 레이드 (파티 3명 이상 · 주 1회 보상 · 한정 룬)
        mmorpg.fabric.boss.LokiStage.init(); // 2026-12-27 로키의 공허 속 마술 무대 (엔드 · 대균열 틈으로 들어감 · 빛 문으로 돌아옴)
        mmorpg.fabric.tower.TowerSystem.init(); // 2026-12-29 무한의 탑 (혼자 · 이어서 오르기 · 매주 순위 · 전체 · 전투력 · 1차 · 2차 직업별 · 한마당 탑의 문 · 순위 게시판)
        mmorpg.fabric.smith.Smith.init();
        mmorpg.fabric.rune.RuneSmith.init();
        mmorpg.fabric.quest.QuestSystem.init();
        mmorpg.fabric.nav.Nav.init(); // 길 안내 (퀘스트의 다음 갈 곳 — 화면 화살표 · 바닥 빛)
        mmorpg.fabric.stattree.StatTrees.init(); // 스탯 트리 (7단계 — 스탯을 찍으면 자람 · 갈래 · 보너스 · 뽑기권 · /스탯트리)
        mmorpg.fabric.artifact.ArtifactSystem.init(); // 0.37.0 장신구 (예전 이름 아티팩트 — 반지 둘 · 목걸이 · 귀걸이 · 팔찌 칸, 보너스는 스탯 트리 합에 더함 · /장신구)
        mmorpg.fabric.motion.MotionSystem.init(); // 0.38.0 동작 (평타 연타 가로 · 세로 · 회전, 스킬 동작, 쉬프트 두 번 구르기 — 모습은 클라이언트)
        mmorpg.fabric.cosmetic.Cosmetics.init(); // 장식 (0.13.0 — 무기 · 갑옷 스킨 · 머리 · 등 장식 · 오라 · 칭호, 갑옷 숨기기 · /장식)
        mmorpg.fabric.gacha.GachaSystem.init(); // 룬 뽑기 (0.14.0 — 뽑기 창 · 1회 · 10회 · 원신식 천장 · 관리자 한정 뽑기 · /뽑기)
        mmorpg.fabric.economy.EconomySystem.init(); // 0.21.0 화폐 (골드 · 실버 지갑) · 유저 장터 · 쓰레기통 · 버린 아이템은 가방으로
        mmorpg.fabric.storage.StorageSystem.init(); // 0.22.0 엔더 창고 (큰 상자 54칸 × 상자 5개 — 2번 실버 · 3번부터 골드 · /창고)
        mmorpg.fabric.field.BlockUseGuard.init(); // 2026-12-24 바닐라 상자 · 작업대 · 화로 · 침대 등 누르기 막기 (크리에이티브 빼고)
        mmorpg.fabric.container.ContainerTools.init(); // 0.23.0 상자 정렬 · 모두 넣기 · 같은 종류 넣기 (상자 창 오른쪽 단추)
        // 0.43.0 아티팩트 판 (신화 유물 열 · 3 × 3 이웃 연결 · 패시브 — 다른 체계의 훅 (가호 · 낙인 · 직업) 을 감싸므로 맨 뒤)
        mmorpg.fabric.relic.RelicSystem.init();
        mmorpg.fabric.leisure.LeisureSystem.init(); // 2026-12-27 낚시 (게이지 손맛) · 채집 (반짝이는 지점) · 도감 (보상) · 전설 물고기 · 요리 · 어부 — VanillaSupport 보다 먼저 (아이템)
        RpgPlayers.init();
        RpgCommands.init();
        // 2026-11-07 1번: 모드 없는 클라이언트에 보내는 것만 바닐라 것으로 (Polymer — 모든 등록 뒤 · 레지스트리가 얼기 전)
        mmorpg.fabric.vanilla.VanillaSupport.init();
        LOG.info("MMO RPG: weapons {}, rules {}", RpgItems.WEAPONS.size(), Rules.RESOURCE);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    public static Identifier rpg(String path) {
        return Identifier.fromNamespaceAndPath(NS, path);
    }
}
