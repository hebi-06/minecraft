package mmorpg.fabric.quest;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import mmorpg.core.Economy;
import mmorpg.core.Js;
import mmorpg.core.Obj;
import mmorpg.core.Rules;

/**
 * 메인 이야기 밖의 들어 있는 퀘스트 (sidequest.js — ID "sq_…", 편집 창에서 고칠 수 없음):
 * - 반복 의뢰 (side "repeat", 여관 주인 잉그리드 main_10): 몬스터마다 하나 — 메인 이야기에서 그 몬스터 처치 단계를 끝내면 열림.
 *   전리품을 가져오면 실버 (0.21.0 — 예전 에메랄드) + 경험치 (큰 의뢰는 골드도) (포인트 — 최고 레벨이 그 몬스터의 xpUntil 이상이면 0). 보고하면 바로 다시 받을 수 있음
 * - 왕실 퀘스트 (side "royal", 왕녀 시그리드 main_11): 35렙부터, 무기의 길을 고른 사람만. 7단계, 마지막 (이미르) 을 마치면 무기의 길에 맞는 초월 갑옷 한 벌
 * - 전설 퀘스트 (side "legend", 그 길의 스승): 전설 무기 4개는 이 퀘스트로만. 메인의 그 보스 단계를 끝내면 열림, 목표 종류 "trial" (처치 · 보스 목표 여럿)
 * - 초월 보스 전설 퀘스트 (side "legend", 왕녀, 길과 무관): 왕실 퀘스트를 모두 마치고 40렙부터 초월 보스 (수르트) 를 잡음
 * - 나라 의뢰 (side "nation", 2026-11-28 사용자 "번개의 나라 … 거기 가서 퀘스트 받게"): 나라 섬마다 아홉 단계 — 번개 나라 (20 ~ 28렙 · 고헤이 · 히비키 · 도도로키 —
 *   빈 이삭) · 바위 나라 (55 ~ 59렙 · 세베린 · 오르도 · 리브라 — 무게 없는 곳). 2026-12-04 번개 나라는 갓파 · 가마이타치 · 라이주, 바위 나라는 부유 가오리 · 바실리스크 · 분동 골렘. 말 걸기 · 그 섬 몬스터 처치 · 전리품 · 보스 (나라의 몬스터 · 보스는 일반 몹을 만들 때)
 * 마인크래프트 클래스를 쓰지 않음 (규칙 코어 · Gson 만).
 */
public final class SideQuests {
    private SideQuests() {}

    private static final Rules R = Rules.get();
    private static final Obj BOSSES = R.obj("BOSSES");
    private static final Obj MONSTERS = R.obj("MONSTERS");
    private static final Obj MONSTER_DROPS = R.obj("MONSTER_DROPS");
    private static final Obj REPEAT_QUESTS = R.obj("REPEAT_QUESTS");

    public static final String SIDE_PREFIX = "sq_";
    public static final String REPEAT_GIVER = "main_10";
    public static final String ROYAL_GIVER = "main_11";
    /** 왕실 퀘스트를 받을 수 있는 레벨 */
    public static final int ROYAL_LEVEL = 35;
    /** 무기의 길 → 왕실 퀘스트 보상 갑옷 종류 (ARMOR_TYPES) */
    public static final Map<String, String> PATH_ARMOR = Map.of("sword", "str", "dagger", "dex", "axe", "strvit", "shield", "vit", "bow", "dex", "wand", "int");

    public static String repeatId(String mob) {
        return SIDE_PREFIX + "rep_" + mob;
    }

    public static String royalId(int step) {
        return SIDE_PREFIX + "royal_" + (step < 10 ? "0" : "") + step;
    }

    /** 초월 보스 전설 퀘스트 ID (왕녀가 줌, 무기의 길과 무관) */
    public static String transcendLegendId(String boss) {
        return SIDE_PREFIX + "legend_" + boss;
    }

    /** [제목, 줄 때, 진행 중, 완료] */
    private record T(String title, String offer, String progress, String done) {}

    /** 반복 의뢰 대사 (몬스터마다 — 9단계 새 몬스터 8종 포함) — {n} = 개수 */
    private static final Map<String, T> REPEAT_LINES = Map.ofEntries(
            Map.entry("scarecrow", new T("짚단 거두기", "여관 지붕을 새로 이으려는데 짚이 모자라요.||허수아비가 떨어뜨리는 낡은 짚단 {n}개만 가져다주실래요? 몇 번이든 좋아요!",
                    "낡은 짚단 {n}개요. 허수아비를 쓰러뜨리면 가끔 떨어져요.", "고마워요! 이걸로 지붕이 따뜻해지겠어요.||또 모이면 언제든 가져와 주세요!")),
            Map.entry("nisse", new T("빨간 털모자", "니세들이 쓰는 빨간 털모자 말이에요, 꼬마 손님들이 그렇게 좋아한대요.||{n}개만 구해 주실래요? 여관 아이들 선물로 주려고요!",
                    "니세의 빨간 모자 {n}개요. 농장의 니세가 떨어뜨려요.", "어머, 귀여워라! 아이들이 신나서 뛰어다니겠어요.||또 구하면 가져와 주세요!")),
            Map.entry("boar", new T("멧돼지 엄니 손잡이", "멧돼지 엄니로 만든 칼 손잡이가 잘 안 미끄러진대요. 부엌칼을 바꾸려고요.||엄니 {n}개만 부탁해요!",
                    "멧돼지 엄니 {n}개요. 광폭 멧돼지가 떨어뜨려요. 들이받히지 마세요!", "단단하네요! 이제 고기도 술술 썰리겠어요.||또 부탁해도 되죠?")),
            Map.entry("gulon", new T("털가죽 이불", "겨울 이불을 만들려고요. 굴론 털가죽이 그렇게 따뜻하대요.||{n}장만 가져다주실래요? 손님들이 정말 좋아할 거예요!",
                    "굴론 털가죽 {n}장이요. 사막의 굴론이 떨어뜨려요.", "푹신해라! 오늘 밤 손님들은 따뜻하게 자겠어요.||또 부탁해도 되죠?")),
            Map.entry("sand_scorpion", new T("해독약 재료", "사막에서 온 손님들이 전갈 독에 자주 당해서 와요.||전갈 독침 {n}개만 있으면 해독약을 넉넉히 만들어 둘 수 있대요!",
                    "전갈 독침 {n}개요. 모래 전갈이 떨어뜨려요. 찔리지 않게 조심하세요!", "이제 독에 당한 손님이 와도 걱정 없어요!||또 모이면 가져와 주세요.")),
            Map.entry("skeljaskrimsli", new T("껍질 그릇", "스켈야스크림슬리 껍질로 만든 그릇이 요즘 상인들 사이에서 인기래요.||단단한 껍질 {n}개만 구해 주시면 값을 넉넉히 쳐 드릴게요!",
                    "단단한 껍질 {n}개요. 해안의 껍질 괴물이 떨어뜨려요.", "정말 단단하네요! 상인들이 줄을 서겠어요.||또 구하면 가져와 주세요.")),
            Map.entry("crab", new T("집게발 요리", "어부들이 그러는데 집게 게 집게발을 구우면 그렇게 맛있대요!||{n}개만 구해 주시면 오늘 저녁 특식으로 낼게요.",
                    "게 집게발 {n}개요. 갯바위의 집게 게가 떨어뜨려요.", "냄새부터 다르네요! 손님들이 줄을 서겠어요.||또 부탁드려요!")),
            Map.entry("worm_larva", new T("허물 등갓", "웜 유충 허물에 불을 비추면 은은한 호박색 빛이 난대요.||여관 등갓으로 쓰려고요. 허물 {n}개만 부탁해요!",
                    "유충 허물 {n}개요. 사막의 웜 유충이 떨어뜨려요. 모래가 흘러내리는 곳을 조심하세요!", "와, 방이 노을빛이 됐어요!||또 모이면 가져와 주세요.")),
            Map.entry("nix", new T("물빛 등불", "닉스 비늘에 불을 비추면 물빛이 일렁여서 정말 예뻐요.||여관 등불로 쓰려고요. 비늘 {n}개만 부탁해요!",
                    "닉스 비늘 {n}개요. 물가에서는 조심하세요!", "와, 여관이 호수 속처럼 반짝여요!||또 모이면 가져와 주세요.")),
            Map.entry("grendel", new T("괴물 발톱 장식", "그렌델의 발톱을 문 위에 걸어 두면 나쁜 것이 못 들어온대요.||무섭지만… {n}개만 구해 주실래요?",
                    "그렌델의 발톱 {n}개요. 바닷가 동굴의 그렌델이 떨어뜨려요. 꼭 살아 돌아오세요!", "으, 걸어 두니 든든하네요. 고마워요!||또 부탁해도 될까요?")),
            Map.entry("draugr", new T("얼음 창고", "서리 뼛조각은 녹지 않는 얼음처럼 차갑대요.||창고에 넣어 두면 음식이 상하지 않는다나요? {n}개만 구해 주세요!",
                    "서리 뼛조각 {n}개요. 북쪽 무덤의 드라우그가 떨어뜨려요.", "창고가 얼음장처럼 차가워졌어요! 고마워요.||또 부탁드려요.")),
            Map.entry("frost_wolf", new T("은빛 털목도리", "서리 늑대 가죽으로 목도리를 지으면 은빛으로 반짝인대요.||북쪽에서 온 손님들한테 팔려고요. 가죽 {n}장만 부탁해요!",
                    "서리 늑대 가죽 {n}장이요. 북쪽의 서리 늑대가 떨어뜨려요. 무리를 조심하세요!", "부드러워라! 금방 다 팔리겠어요.||또 구하면 가져와 주세요.")),
            Map.entry("troll", new T("엄니 공예", "트롤 엄니로 깎은 장식은 귀족들도 탐내는 물건이래요.||{n}개만 구해 주시면 제가 상인들한테 잘 팔아 볼게요!",
                    "트롤 엄니 {n}개요. 북쪽 산길의 트롤이 떨어뜨려요. 조심하세요!", "이렇게 큰 엄니라니! 상인들이 깜짝 놀라겠어요.||또 구하면 꼭 가져와 주세요.")),
            Map.entry("frost_giant", new T("녹지 않는 얼음", "서리 거인의 핵은 한여름에도 녹지 않는대요.||여관 얼음 창고에 넣으면 일 년 내내 시원하겠죠? {n}개만 구해 주세요!",
                    "서리 거인의 핵 {n}개요. 빙원의 서리 거인이 떨어뜨려요. 정말 조심하세요!", "창고에서 푸른빛이 나요… 아름다워요!||또 부탁드려요.")),
            // 0.32.0 공허 몬스터 다섯 (메인 이야기 밖 — 레벨로 열림: REPEAT_QUESTS.minLevel)
            Map.entry("void_leaper", new T("균열의 벌레", "요즘 하늘에 금이 가고 그 틈에서 보랏빛 벌레가 기어 나온대요.||학자님이 그 독주머니를 연구하고 싶으시대요. {n}개만 구해 주실래요?",
                    "공허 독주머니 {n}개요. 균열 곁의 공허 도약충이 떨어뜨려요. 무리로 덮치니 조심하세요!", "어머, 주머니 속에서 뭔가 출렁여요…||학자님께 바로 전할게요. 또 부탁드려요!")),
            Map.entry("void_stalker", new T("등 뒤의 칼날", "균열 근처에서 돌아온 사냥꾼들이 뒤에서 베였대요. 아무도 없었는데 말이에요.||그 칼날 조각을 대장장이 군나르 님이 보고 싶대요. {n}개만 부탁해요.",
                    "균열 칼날 {n}개요. 공허 추적자가 떨어뜨려요. 바닥에 보랏빛 금이 열리면 바로 비키세요!", "공간이 일렁여 보이는 칼날이라니…||군나르 님이 밤새 들여다보시겠어요. 고마워요!")),
            Map.entry("void_jelly", new T("떠다니는 등불", "균열 위를 떠다니는 해파리 이야기 들으셨어요? 몸속에서 작은 공허가 맥동한대요.||그 핵 {n}개만 구해 주시면 여관 등불로 써 보려고요. 위험하면 말고요!",
                    "공허 핵 {n}개요. 공허 해파리가 떨어뜨려요. 날아오는 구체는 터지기 전에 피하세요!", "와… 등불 속에서 별이 도는 것 같아요.||또 구하면 가져와 주세요!")),
            Map.entry("void_borer", new T("발밑의 소리", "광산 사람들이 땅이 갈라지며 거대한 벌레가 솟았다고 벌벌 떨어요.||그 턱 조각 {n}개를 가져오면 광산 입구에 걸어 두고 경고하겠대요.",
                    "굴착자의 턱 {n}개요. 공허 굴착자가 떨어뜨려요. 발밑이 빛나면 바로 뛰세요!", "이렇게 단단한 턱이라니, 바위도 뚫겠어요.||광산 사람들이 한시름 놓겠어요. 또 부탁해요!")),
            Map.entry("void_behemoth", new T("공허의 수정", "거수의 등에서 자라는 수정은 빛을 먹는대요. 촛불 곁에 두면 촛불이 어두워진다나요?||그래도 왕실 학자들이 꼭 구해 달래요. {n}개만 부탁드려요.",
                    "공허 수정 {n}개요. 공허 거수가 떨어뜨려요. 땅에서 솟는 가시 줄을 조심하세요!", "정말 빛이 빨려 들어가요… 신기해요.||학자들이 기뻐할 거예요. 또 부탁드려요!")),
            // 2026-12-04 나라 섬 몬스터 여섯 (번개 나라 요괴 · 바위 나라 무게)
            Map.entry("kappa", new T("마르지 않는 물병", "번개 나라 갓파 접시는 물이 절대 마르지 않는대요.||여관 물독 밑에 하나 깔아 두면 우물 길러 갈 일이 없겠죠? 접시 {n}개만 부탁해요!",
                    "갓파의 접시 {n}개요. 번개 나라 논의 갓파가 떨어뜨려요. 들이받히면 멀리 날아가니 조심하세요!", "물독에서 맑은 물이 찰랑찰랑 솟아요!||또 구하면 가져와 주세요.")),
            Map.entry("kamaitachi", new T("바람 가위", "가마이타치 발톱으로 가위를 만들면 바람처럼 잘 든대요.||여관 커튼을 새로 지으려고요. 낫 발톱 {n}개만 구해 주실래요?",
                    "낫 발톱 {n}개요. 번개 나라 숲의 가마이타치가 떨어뜨려요. 무리로 덤비니 조심하세요!", "천이 사각사각, 바람이 지나간 것처럼 잘려요!||또 부탁해도 되죠?")),
            Map.entry("raiju", new T("찌릿한 등잔", "라이주 털을 등잔 심지로 쓰면 기름 없이도 금빛으로 빛난대요.||여관 복도가 어두워서요. 벼락 털 {n}뭉치만 부탁해요!",
                    "벼락 털 {n}뭉치요. 번개 나라 비탈의 라이주가 떨어뜨려요. 금빛 원이 보이면 바로 벗어나세요!", "와, 복도가 번쩍번쩍해요! 만지면 조금 찌릿하지만요.||또 모이면 가져와 주세요.")),
            Map.entry("float_ray", new T("가벼운 짐", "부유 가오리 부레를 짐에 매달면 무거운 짐도 깃털처럼 가벼워진대요.||짐꾼들이 꼭 구해 달래요. 부레 {n}개만 부탁드려요.",
                    "무게 없는 부레 {n}개요. 바위 나라 동북쪽의 부유 가오리가 떨어뜨려요. 거품에 맞으면 떠오르니 조심하세요!", "짐이 둥실 떠요! 짐꾼들이 춤을 추겠어요.||또 부탁드려요!")),
            Map.entry("basilisk", new T("굳은 눈동자", "바실리스크의 눈은 마지막으로 본 것을 담아 둔대요. 학자님들이 그걸 읽어 보고 싶으시대요.||무섭지만… 눈 {n}개만 구해 주실래요?",
                    "바실리스크의 눈 {n}개요. 바위 나라 남쪽 들의 바실리스크가 떨어뜨려요. 눈이 빛나면 꼭 등을 돌리세요!", "눈동자 속에 뭔가 비쳐요… 학자님들이 밤을 새우시겠어요.||또 부탁드려요!")),
            Map.entry("weight_golem", new T("가벼운 추", "분동 골렘의 심장추는 0보다 가볍대요. 저울에 올리면 저울이 위로 올라간다나요?||상인 조합이 신기하다고 꼭 보고 싶대요. {n}개만 부탁드려요.",
                    "심장추 {n}개요. 바위 나라 무게 없는 곳의 분동 골렘이 떨어뜨려요. 끌려가지 않게 조심하세요!", "정말 저울이 위로 올라가요! 상인들이 입을 못 다무네요.||또 구하면 가져와 주세요.")));

    /**
     * 왕실 퀘스트 한 단계. goal: talk (npc) · collect (drop 몬스터 키, count) · boss (boss) · kill (mob, count),
     * reward: items = [아이템 키, 개수] 쌍 (MainQuests.rewardItemId), armor = 무기의 길에 맞는 초월 갑옷 (마지막)
     */
    private record Royal(int lv, String goal, String what, int count, int emerald, Object[] items, String armor, boolean finale, T text) {}

    private static final List<Royal> ROYAL = List.of(
            new Royal(ROYAL_LEVEL, "talk", "main_1", 0, 20, new Object[] {"ticket", 1}, null, false, new T(
                    "왕녀의 편지",
                    "모험가님, 저는 이 나라의 왕녀 시그리드예요. 신분을 숨기고 영웅을 찾아왔어요.||북쪽에서 서리 거인이 깨어나면 왕국도 무사하지 못해요.||먼저 이 편지를 하랄 어르신께 전해 주세요. 선왕과 북쪽 원정을 떠났던 분이라 들었어요.",
                    "하랄 어르신께 왕실의 편지를 전해 주세요.",
                    "왕실의 봉인이로구나… 시그리드 왕녀님이 직접 오셨다고?||선왕 폐하와 북쪽 원정을 떠났던 게 엊그제 같구나. 그때도 서리가 문제였지.||얘야, 왕녀님을 잘 도와 드리거라. 이 할아비의 부탁이다.")),
            new Royal(ROYAL_LEVEL, "collect", "troll", 10, 30, new Object[] {"ticket", 1}, null, false, new T(
                    "산성의 창살",
                    "북쪽 국경의 산성이 트롤들에게 부서지고 있어요.||트롤 엄니는 쇠보다 단단해서 창살로 쓰기에 딱이래요. 엄니 열 개를 구해 주세요.",
                    "트롤 엄니 열 개예요. 북쪽 산길의 트롤이 떨어뜨려요.",
                    "이렇게 굵은 엄니라니… 이걸로 창살을 세우면 트롤도 못 넘어올 거예요.||고마워요. 왕실의 이름으로 감사드려요.")),
            new Royal(36, "talk", "main_9", 0, 20, new Object[] {"stone", 3}, null, false, new T(
                    "왕실 문장",
                    "대장장이 군나르 님께 이 왕실 문장을 보여 주세요.||당신에게 어울리는 갑옷을 맞추려면 치수부터 재야 하거든요. 후후, 아직은 비밀이에요.",
                    "군나르 님께 왕실 문장을 보여 주세요.",
                    "이건 왕실 문장 아닌가! 자네, 대체 무슨 일에 휘말린 겐가?||…황제 갑옷이라고? 전설 속 갑옷을 내 손으로 다시 맞추게 되다니!||자, 팔을 벌려 보게. 치수를 재야지. 왕녀님께 잘 전해 주게!")),
            new Royal(37, "boss", "nidhogg", 0, 40, new Object[] {"ticket", 1, "bright", 1}, null, false, new T(
                    "세계수의 성소",
                    "세계수 뿌리 곁에는 왕실의 오래된 성소가 있어요.||니드호그가 그곳까지 갉아 들어오고 있대요. 흑룡을 쓰러뜨려 성소를 지켜 주세요!",
                    "니드호그는 날아오르면 낙인을 찍어요. 낙인이 찍히면 동료와 떨어지세요.",
                    "성소가 무사하대요! 기도하던 사제들이 울면서 기뻐했어요.||당신 같은 사람이 왕국에 있어서 다행이에요.")),
            new Royal(37, "boss", "skoll_hati", 0, 40, new Object[] {"ticket", 1, "scroll", 1}, null, false, new T(
                    "하늘을 쫓는 늑대",
                    "해를 쫓는 스콜과 달을 쫓는 하티가 왕국의 하늘을 어지럽히고 있어요.||낮과 밤이 뒤섞이면 농사도 항해도 할 수 없어요. 늑대들을 쫓아 주세요!",
                    "낮에는 스콜이, 밤에는 하티가 거세진대요. 시간을 읽으세요.",
                    "하늘이 제자리를 찾았어요! 오늘 밤엔 달도 별도 제대로 떴네요.||이제 마지막 위협만 남았어요.")),
            new Royal(38, "kill", "troll", 15, 40, new Object[] {"ore", 2}, null, false, new T(
                    "국경 토벌",
                    "산성 창살 덕분에 국경이 버티고 있지만, 트롤 무리가 계속 몰려와요.||트롤 열다섯을 쓰러뜨려 국경을 정리해 주세요. 마지막 싸움 전에 길을 열어 둬야 해요.",
                    "트롤은 상처가 금방 아물어요. 쉬지 말고 몰아치세요. 열다섯이에요.",
                    "국경이 조용해졌어요. 병사들이 당신 이름을 외치고 있어요!||이제… 서리 거인만 남았어요.")),
            new Royal(40, "boss", "ymir", 0, 64, new Object[] {"ticket_adv", 1}, "path", true, new T(
                    "서리 거인의 왕관",
                    "선왕 폐하께서 북쪽 원정에서 끝내 쓰러뜨리지 못한 거인, 이미르.||이미르를 쓰러뜨려 주세요. 왕실은 왕국을 지킨 영웅에게 황제 갑옷을 바치기로 했어요.||군나르 님이 당신 치수에 맞춰 손질해 두셨어요. 꼭 살아 돌아와요.",
                    "이미르가 숨을 들이쉬면 불이 켜진 모닥불 곁으로 가세요. 꼭 살아 돌아와요!",
                    "…해냈군요. 왕국의 하늘에서 서리가 걷혔어요.||왕실의 이름으로 당신에게 황제 갑옷을 바칩니다. 오늘부터 당신은 왕실의 수호자예요.||고마워요, 영웅님. 이 은혜는 잊지 않을게요.")));

    /** 왕실 퀘스트 단계 수 */
    public static final int ROYAL_STEPS = ROYAL.size();

    // ------------------------------------------------------------ 나라 의뢰 (2026-11-28)

    public static final String NATION = "nation";

    public static String nationId(String nation, int step) {
        return SIDE_PREFIX + "nation_" + nation + "_" + (step < 10 ? "0" : "") + step;
    }

    /**
     * 나라 의뢰 한 단계: giver = NPC 키 (main_17 …), goal: talk (what = 찾아갈 NPC 키) · kill (what = 몬스터, count) · collect (what = 전리품 몬스터, count) · boss (what = 보스),
     * items = [아이템 키, 개수] 쌍 (MainQuests.rewardItemId), finale = 마지막 단계
     */
    public record NationStep(int lv, String giver, String goal, String what, int count, int emerald, Object[] items, boolean finale, String title, String offer,
            String progress, String done) {}

    /** 나라 의뢰 줄기: id (퀘스트 ID 의 나라 이름) · 이름 · 단계 · NPC 인사말 (키 → [평소, 줄기를 끝낸 뒤]) */
    public record Nation(String id, String name, List<NationStep> steps, Map<String, String[]> greet) {}

    private static NationStep ns(int lv, String giver, String goal, String what, int count, int emerald, Object[] items, String title, String offer, String progress,
            String done) {
        return new NationStep(lv, giver, goal, what, count, emerald, items, false, title, offer, progress, done);
    }

    public static final List<Nation> NATIONS = List.of(
            new Nation("thunder", "번개 나라", List.of(
                    ns(20, "main_17", "talk", "main_18", 0, 16, new Object[] {"ticket", 1}, "빈 이삭",
                            "어서 오시오, 바람의 나라 손님. 여기는 이나에 마을이오.||저 논을 보시오. 벼가 지붕보다 높이 자랐는데, 이삭을 까 보면 속이 비었소.|올해만 그런 게 아니라오. 해마다 더 비어 가오.||이 빈 이삭을 산꼭대기 벼락받이 사당의 히비키에게 갖다주겠소?|북쪽 큰 도리이를 지나 붉은 도리이 길을 따라 오르면 되오.",
                            "산꼭대기 사당의 히비키에게 빈 이삭을 전해 주시오. 붉은 도리이 길을 따라 오르면 되오.",
                            "고헤이 촌장님이 보내셨군요. 이삭을… 아, 또 비었네요.||이나에 님은 번개로 벼를 여물게 해 주시는 분이에요. 요즘은 오히려 넘치게 내려 주시는데,|벼는 크기만 하고 속이 차지 않아요. 무언가가 땅의 힘을 갉아 먹고 있는 것 같아요.||마침 잘 오셨어요. 손을 좀 빌려주실래요?"),
                    // 2026-12-04 번개 나라 몬스터를 일본 요괴로 (사용자 "몬스터가 섬마다 다 다르게 하고 싶은데 같은 경우가 좀 있는듯 몬스터 추가하자"):
                    // 웜 유충 → 갓파 (논물 도둑) · 닉스 → 가마이타치 (논을 베는 바람) · 그렌델 → 라이주 (길 잃은 벼락) — NPC · 레벨 · 보상 · 보스는 그대로
                    ns(20, "main_18", "kill", "kappa", 12, 20, new Object[] {"stone", 2}, "논물 도둑",
                            "요즘 논물이 밤새 사라져요. 아침에 가 보면 논바닥이 쩍쩍 갈라져 있어요.||범인은 갓파예요. 물꼬마다 들어앉아 머리 위 접시에 논물을 담아 가요.|원래 갓파는 산 아래 강에 사는데, 강물이 말라서 논까지 올라왔나 봐요.||산허리 논의 갓파 열두 마리만 쫓아 주세요.",
                            "산허리 논의 갓파 열두 마리예요. 발을 구르면 곧 몸통으로 들이받으니 옆으로 비키세요.",
                            "논에 물이 다시 고이기 시작했어요! 고마워요.||그런데 이상해요. 갓파 접시에 담긴 물이 번쩍번쩍 빛났어요. 벼락을 맞은 물처럼요.|강이 마른 것도, 갓파가 산으로 올라온 것도… 무언가가 땅의 힘을 빨아들이고 있는 것 같아요."),
                    ns(21, "main_18", "collect", "kappa", 8, 22, new Object[] {"ticket", 1}, "마르지 않는 접시",
                            "갓파 접시의 물은 절대 마르지 않는대요.||그 접시를 물꼬마다 묻어 두면 가뭄이 와도 논물이 마르지 않을 거예요.|갓파의 접시 여덟 개만 모아 주실래요?",
                            "갓파의 접시 여덟 개예요. 갓파가 떨어뜨려요.",
                            "물꼬마다 접시를 묻었더니 맑은 물이 졸졸 솟아요. 이제 논은 목마르지 않을 거예요.||아, 번개 왕 도도로키 님께서 당신을 보자고 하셨어요. 사당 본전에 계세요."),
                    ns(22, "main_19", "kill", "kamaitachi", 10, 24, new Object[] {"stone", 2}, "논을 베는 바람",
                            "그대가 바람의 나라에서 온 모험가인가. 짐은 이 나라의 왕, 도도로키다.||밤마다 바람이 논을 지나가면 벼가 줄줄이 베여 쓰러진다는 보고가 올라왔다. 낫을 든 자는 아무도 없는데 말이다.|가마이타치다. 바람을 타고 다니며 낫 같은 앞발로 베는 족제비 요괴.||서쪽과 동쪽 숲에서 무리 지어 내려온다. 가마이타치 열을 물리쳐라.",
                            "서쪽 · 동쪽 숲의 가마이타치 열이다. 하나를 치면 무리가 달려든다. 몸을 낮추면 바람이 되어 지나가니 옆으로 비켜라.",
                            "수고했다. 쓰러지는 벼가 줄었다는 보고가 왔다.||허나 숲의 요괴가 마을까지 내려온 것은 처음이다. 숲에서 무언가가 말라 가고 있겠지."),
                    ns(23, "main_19", "collect", "kamaitachi", 8, 26, new Object[] {"ticket", 1}, "바람의 낫",
                            "벼가 지붕보다 높이 자라니 낫이 들지 않는다. 줄기가 쇠처럼 질기다.||가마이타치의 앞발톱은 바람에 벼려져 무엇이든 벤다 들었다.|그 발톱으로 낫을 벼리면 이 벼도 베어지겠지. 낫 발톱 여덟을 가져오라.",
                            "낫 발톱 여덟이다. 가마이타치가 떨어뜨린다.",
                            "좋다. 대장간에 일러 낫을 벼리게 하겠다. 줄기가 쓱쓱 베인다 하더군.||…그대 덕에 논은 숨을 돌렸다. 허나 짐에게는 더 큰 걱정이 있다."),
                    ns(25, "main_19", "boss", "kraken", 0, 40, new Object[] {"ticket", 1, "kraken_ink", 1}, "쌀배의 뱃길",
                            "이 나라의 남는 쌀은 배에 실려 바람의 나라로 간다. 쌀이 오가야 여러 나라가 배를 곯지 않는다.||그런데 크라켄이 바다 섬 앞 뱃길에 자리를 잡고 쌀배를 끌어내리고 있다.|벌써 세 척이다. 뱃사람들이 바다에 나가기를 두려워한다.||크라켄을 쓰러뜨려 뱃길을 열어라. 바다 섬 서쪽 물목의 제단에서 불러낼 수 있다.",
                            "크라켄은 바다 섬 서쪽 물목의 보스 제단에서 불러낸다. 다리를 조심하라.",
                            "뱃길이 열렸다는 소식이 벌써 닿았다. 쌀배가 다시 돛을 올렸다.||짐이 그대에게 빚을 졌구나.|고헤이가 곳간 일로 그대를 찾더군. 마을에 내려가 보라."),
                    ns(26, "main_17", "kill", "raiju", 10, 28, new Object[] {"stone", 3}, "곳간에 떨어진 벼락",
                            "왕께 들었소. 쌀배를 지켜 주셨다지. 고맙소.||헌데 마을에도 일이 생겼소. 밤마다 벼락이 사당 기둥이 아니라 곳간 지붕에 떨어지오.|벼락과 함께 짐승이 떨어져 볏섬을 태우고 날뛰오. 라이주, 벼락을 타고 다니는 짐승이오.||북쪽 비탈의 라이주 열을 물리쳐 주시오.",
                            "북쪽 비탈의 라이주 열이오. 털을 곤두세우면 곧 벼락이 되어 떨어지니, 금빛 원에서 벗어나시오.",
                            "이제 곳간지기들이 발 뻗고 자겠소.||헌데 놈들 털이 아직도 찌릿찌릿하오. 벼락을 잔뜩 머금고 있는 게지."),
                    ns(27, "main_17", "collect", "raiju", 6, 30, new Object[] {"ticket", 1, "scroll", 1}, "벼락맞이 등롱",
                            "히비키가 그러는데, 요즘 벼락이 자꾸 길을 잃는 건 라이주가 벼락을 흩뜨리기 때문이라 하오.||도리이마다 등롱을 걸어 길을 밝히려는데, 라이주의 벼락 털을 심지로 쓰면 벼락이 그 빛을 따라 기둥으로 간다 하오.|벼락 털 여섯 뭉치를 구해 주시오.",
                            "벼락 털 여섯 뭉치요. 라이주가 떨어뜨리오.",
                            "허허, 등롱마다 금빛이 도는구려! 오늘 밤엔 벼락이 길을 잃지 않겠소.||…왕께서 사당에서 기다리신다 하오. 마지막으로 크게 부탁하실 일이 있으시다오."),
                    ns(28, "main_19", "boss", "great_worm", 0, 56, new Object[] {"ticket_adv", 1, "worm_heart", 1}, "땅의 힘을 먹는 것",
                            "히비키가 땅의 힘이 새는 곳을 찾았다. 벼락이 내린 힘이 땅 밑으로, 바다 밑으로 흘러 사막 섬 쪽으로 빠져나가고 있었다.||사막 섬의 거대 웜이 땅 밑 깊은 곳에서 그 힘을 빨아들이고 있다.|갓파가 강을 떠나고, 가마이타치와 라이주가 산을 내려온 것도 땅의 힘이 말라 가기 때문이다.||거대 웜을 쓰러뜨려라. 그대가 돌아오면 오늘 밤 벼락맞이를 함께 보리라.",
                            "거대 웜은 사막 섬 남서쪽 신전의 보스 제단에서 불러낸다. 땅이 울리면 바로 피하라.",
                            "…들리는가. 벼락이 기둥에 떨어지는 소리가.||오늘 밤 벼락은 길을 잃지 않았다. 등롱을 따라 곧장 기둥에 내려앉았다.|히비키가 그러더군. 벼락을 맞은 논에서 속이 찬 이삭이 몇 나왔다고. 아직 몇뿐이지만, 시작이다.||번개 왕의 이름으로 그대를 이 나라의 벗으로 삼는다. 이나에의 은혜가 그대와 함께하기를.||…헌데 히비키가 그대를 찾더군. 벼락맞이 터에 손님이 왔다던가."),
                    // 2026-12-19 10단계 「벼락맞이」 (사용자 "스토리 보스로 번개랑 불만 플레이어랑 싸우게" · 고른 것 "시험 맞짱" · 다음 작업 "번개 나라 10단계 퀘스트"):
                    // 신의 시험 이나에 (BossLaeta · 30렙) — 사당 북쪽 벼락맞이 터 (field.json b_laeta). 줄기의 마지막 단계
                    new NationStep(30, "main_18", "boss", "laeta", 0, 64, new Object[] {"ticket_adv", 1, "scroll", 1}, true, "벼락맞이",
                            "오셨군요! 오늘 밤이 벼락맞이예요. 이나에 님께 올해 벼를 여물게 해 달라고 비는 밤이요.||그런데 사당 북쪽 벼락맞이 터에 웬 떡장수가 와 있어요.|떡 광주리를 이고 하늘에 대고 \"내 탓 아니라니까! 더 줬다고!\" 하고 소리를 질러요.|벼락은 넘치게 내렸는데 땅이 다 받지 못해서 이삭이 비었다나요.||…그 떡장수가 당신을 찾아요. \"그럼 네가 받아 봐. 넘치게 줄 테니까.\"|어디서 본 얼굴 같지 않나요? 북쪽 도리이 길 끝이에요.",
                            "벼락맞이 터는 사당 북쪽 도리이 길 끝이에요. 북이 울리면 그쪽으로 박자 뒤 벼락이 떨어져요 — 박자를 읽으세요!",
                            "…다 받아 냈군요. 이나에 님의 벼락을요.||보세요, 산허리 논의 이삭이 고개를 숙였어요. 속이 꽉 찼어요!|넘치게 내린 벼락을 땅이 다 받지 못해서 비었던 거래요. 이제 받아 줄 사람이 생겼으니까요.||왕께서 이나에 님 앞에 무릎을 꿇으셨어요. 표정은 그대로신데… 귀가 빨개요.")),
                    Map.of("main_17", new String[] {"어서 오시오. 이나에 마을이오. 벼가 지붕보다 높다고 놀라지 마시오.", "우리 마을의 은인이 오셨구려! 햅쌀로 지은 밥 한 그릇 드시고 가오."},
                            "main_18", new String[] {"벼락받이 사당에 오신 걸 환영해요. 밤에 오시면 기둥에 벼락이 떨어지는 걸 볼 수 있어요.", "등롱 덕분에 요즘 벼락이 길을 잃지 않아요. 고마워요!"},
                            "main_19", new String[] {"짐은 번개 왕 도도로키다. 이나에의 은혜가 그대에게도 닿기를.", "이 나라의 벗이 왔구나. 오늘 밤 벼락맞이를 함께 보겠는가."})),
            new Nation("sage", "바위 나라", List.of(
                    ns(55, "main_20", "talk", "main_21", 0, 40, new Object[] {"ticket", 1}, "저울의 섬",
                            "바위 나라 현자 회의의 사절, 세베린입니다. 붉은 모래땅에서 징조를 재다 돌아왔지요.||저 위를 보십시오. 큰 저울입니다.|두 접시가 이 섬의 두 구역이고, 받침점에 현자 회의가 있습니다. 저울은 300년째 수평으로 멈춰 있지요.||의장께서 당신을 뵙고 싶어 하십니다. 받침점 아래 회의장으로 가 주십시오.",
                            "큰 저울 받침점 아래 회의장의 오르도 의장께 가 주십시오. 접시 계단을 내려가 동쪽 길을 따라가면 됩니다.",
                            "세베린이 보낸 분이군요. 현자 회의 의장, 오르도입니다.||본론을 말하겠습니다. 이 섬 동북쪽에 돌과 물건이 무게를 잃고 떠오르는 곳이 생겼습니다. 우리는 그곳을 '무게 없는 곳'이라 부릅니다.|회의는 까닭을 재고 있으나, 아직 아무것도 정하지 못했습니다."),
                    ns(55, "main_21", "talk", "main_22", 0, 40, new Object[] {"stone", 3}, "300년의 안건",
                            "이 섬의 모든 무게는 그라비스 님이 정하신 것입니다. 회의는 그 무게를 재고, 정해지지 않은 안건은 결코 넘기지 않습니다.|그래서 저울은 300년째 수평입니다.||무게 없는 곳은 새 안건입니다. 안건을 올리려면 먼저 무게를 재야 합니다.|동쪽 접시의 저울지기 리브라를 찾아가십시오. 이 나라에서 가장 정확한 저울을 가진 사람입니다.",
                            "동쪽 접시의 저울지기 리브라를 찾아가십시오.",
                            "의장님이 보내셨다고요? 잘됐어요, 일손이 모자랐거든요.||무게는 거짓말을 하지 않아요. 그런데 요즘 동북쪽에서 잰 것들은 하나같이 거짓말을 해요.|돌을 올리면 저울이 위로 올라가요. 아래가 아니라요."),
                    // 2026-12-04 바위 나라 몬스터를 무게 · 바위로 (공허 몬스터는 공허 섬들에만): 공허 해파리 → 부유 가오리 · 공허 굴착자 → 바실리스크 ·
                    // 공허 거수 → 분동 골렘 — NPC · 레벨 · 보상 · 보스는 그대로
                    ns(55, "main_22", "kill", "float_ray", 12, 44, new Object[] {"stone", 3}, "떠오르는 가오리",
                            "무게 없는 곳 위로 부유 가오리가 떠다녀요. 물도 없는 하늘을 헤엄쳐요.||가오리가 떠다니는 자리일수록 땅이 더 가벼워져요. 원인인지 결과인지는 아직 몰라요.|재려면 일단 치워야 해요. 열두 마리만 물리쳐 주세요.",
                            "동북쪽 무게 없는 곳의 부유 가오리 열둘이에요. 날아오는 거품에 맞으면 무게를 잃고 떠올라요.",
                            "가오리를 치우니 떠 있던 돌 몇 개가 내려앉았어요. 몇 개만요.||나머지는 여전히 떠 있어요. 가오리가 원인은 아니었네요. 기록해 둘게요."),
                    ns(56, "main_22", "collect", "float_ray", 8, 46, new Object[] {"ticket", 1}, "무게 없는 부레",
                            "가오리가 어떻게 하늘에 뜨는지 알아냈어요. 몸속 부레에 무게를 빼앗아 담아 두는 거예요.||그 부레를 재 보고 싶어요. 제 생각이 맞다면… 아니, 재기 전엔 말하지 않을래요. 재지 않은 말은 소문일 뿐이니까요.|무게 없는 부레 여덟 개를 가져다주세요.",
                            "무게 없는 부레 여덟 개예요. 부유 가오리가 떨어뜨려요.",
                            "재 봤어요. 부레 여덟 개를 접시에 올리니까… 저울이 빈 접시보다 더 위로 올라갔어요.||무게가 없는 게 아니라, 무게가 모자라요. 0보다 작아요.|이건 이 세상의 값이 아니에요. 세베린 님께 알려야겠어요."),
                    ns(56, "main_20", "kill", "basilisk", 10, 46, new Object[] {"stone", 3}, "돌이 되는 들",
                            "리브라의 측정을 들었습니다. 0보다 작은 무게라니, 기록에 없는 값입니다.||재 둔 것이 하나 더 있습니다. 남쪽 들에 나간 측량사들이 돌로 굳어 돌아오지 못하고 있습니다.|바실리스크입니다. 땅속 깊은 곳에서 잠자던 것들이 땅 위로 올라왔습니다.||바실리스크 열을 물리쳐 주십시오.",
                            "남쪽 들의 바실리스크 열입니다. 몸을 일으켜 눈이 빛나면 등을 돌리십시오. 그 눈을 보면 굳습니다.",
                            "굳었던 측량사들이 풀려났습니다. 수치로 확인했습니다.||그런데 측량사들이 이상한 것을 보았다 합니다. 바실리스크가 기어 나온 굴 벽에 글자 같은 무늬가 있었다고."),
                    ns(57, "main_20", "collect", "basilisk", 6, 48, new Object[] {"ticket", 1, "scroll", 1}, "눈에 굳은 글자",
                            "바실리스크의 눈은 마지막으로 본 것을 돌처럼 굳혀 담아 둔다고 합니다.||굴 벽의 무늬를 본 놈이 있을 것입니다. 그 무늬가 첫 말, 신들의 진명을 적는 글자와 닮았다면…|땅 밑에 왜 첫 말이 있는지 알아야 합니다. 바실리스크의 눈 여섯 개를 가져와 주십시오.",
                            "바실리스크의 눈 여섯 개입니다. 바실리스크가 떨어뜨립니다.",
                            "…틀림없습니다. 눈동자 속에 굴 벽의 무늬가 굳어 있습니다. 첫 말입니다. 아주 오래된 글자라 다 읽지는 못하겠습니다.||읽을 수 있는 것은 한 낱말뿐입니다. '받치다.'|땅 밑에 무언가를 받치라는 글이 있다는 뜻일까요. 의장께 보고하겠습니다."),
                    ns(58, "main_21", "kill", "weight_golem", 8, 52, new Object[] {"bright", 1}, "멈추지 않는 분동",
                            "세베린의 보고를 들었습니다. 회의는 이 안건을 서둘러 다루기로 했습니다. 300년 만의 일입니다.||무게 없는 곳 한가운데에 분동 골렘들이 모여들었습니다. 본래 큰 저울의 추를 지키던 것들입니다.|빠져나간 무게를 되채우려는지, 닥치는 대로 끌어당겨 짓누릅니다. 골렘이 있는 한 아무도 그곳을 잴 수 없습니다.||분동 골렘 여덟을 멈춰 주십시오.",
                            "무게 없는 곳 한가운데의 분동 골렘 여덟입니다. 두 추를 들어 올리면 끌려가지 않게 바깥으로 달리십시오.",
                            "골렘이 멈추자 리브라가 한가운데까지 들어가 쟀습니다.||그곳의 무게는 0보다 훨씬 작았습니다. 그리고 리브라가 그러더군요. 균열 곶 쪽을 향할수록 더 작아진다고."),
                    ns(58, "main_21", "boss", "void_knight", 0, 64, new Object[] {"ticket", 1, "rift_shard", 1}, "무거운 맹세",
                            "그런데 이상한 기록이 하나 있습니다. 균열 곶 끝, 공허의 기사가 선 자리만은 무게가 그대로라는 것입니다.||공허 바로 앞인데도 말입니다. 회의는 그것을 '맹세의 무게'라 부르기로 했습니다.|그 기사와 겨루어 주십시오. 그가 지키는 무게가 무엇인지, 칼끝으로 재어 와 주십시오.",
                            "공허의 기사는 균열 곶 끝 신전의 보스 제단에서 불러냅니다. 그의 칼은 무겁습니다.",
                            "…돌아오셨군요. 칼이 부딪칠 때마다 땅이 무거워졌다는 리브라의 기록이 먼저 닿았습니다.||맹세는 무게를 가집니다. 회의는 이것을 첫 번째 사실로 적었습니다.|이제 마지막 측정만 남았습니다. 리브라에게 가 주십시오."),
                    new NationStep(59, "main_22", "collect", "weight_golem", 6, 72, new Object[] {"ticket_adv", 1, "void_heart", 1}, true, "떨리는 저울",
                            "마지막 측정이에요. 큰 저울로 재야 해요.||한쪽 접시에 골렘의 심장추를, 다른 쪽에 이 섬의 돌을 올릴 거예요.|심장추는 원래 큰 저울의 추였어요. 그런데 지금은 0보다 가벼워요. 300년 동안 아무것도 저울을 움직이지 못했지만… 이거라면 움직일지도 몰라요.||심장추 여섯 개를 가져다주세요.",
                            "심장추 여섯 개예요. 분동 골렘이 떨어뜨려요.",
                            "올렸어요. 보세요…||…떨렸어요. 300년 동안 꿈쩍도 않던 큰 저울이, 아주 조금이지만 떨렸어요.|심장추 쪽이 위로요. 저울의 추마저 무게를 빼앗긴 거예요. 균열 곶 너머의 공허가 이 섬의 무게를 빼앗아 가고 있어요.||회의가 300년 만에 새 안건을 올렸대요. '무게 없는 곳의 무게를 되찾는다.'|기록 맨 앞에 당신 이름이 적힐 거예요. 고마워요, 정확한 사람.")),
                    Map.of("main_20", new String[] {"바위 나라에 오신 것을 환영합니다. 이곳에서는 모든 것을 잽니다. 말도, 걸음도.", "당신의 측정은 정확했습니다. 회의의 기록이 그것을 증명합니다."},
                            "main_21", new String[] {"현자 회의 의장 오르도입니다. 정해지지 않은 일은 정해지지 않은 채로 둡니다. 그것이 규칙입니다.", "300년 만에 안건을 올리게 해 준 분이군요. 회의는 당신을 기억할 것입니다."},
                            "main_22", new String[] {"저울지기 리브라예요. 무게는 거짓말을 하지 않아요. 요즘은 빼고요.", "저울이 떨리던 그날을 잊지 못할 거예요. 당신 덕분이에요."})),
            // 2026-12-19 5장 「물러서지 않는 불」 (메인 이야기 — 사용자 "5장 메인 퀘스트" · 고른 것 "메인 이야기 끝 + 40렙" · claude/quest-story-ch5-7.md):
            // 불 나라 섬 족장의 천막 마을 (가르둔 · 티아 · 술집 주인 · 교관 전사) → 검은 틈 들 → 큰 성벽 → 성벽 심장의 성지 (신의 시험 포르티아) → 2차 전직 → 수르트 → ㄳ.
            // 나라 의뢰와 같은 틀 (id ch5 — isStory 가 "메인 이야기" 로 보임) · 1단계는 메인 퀘스트 (내 길) 를 모두 마친 뒤
            new Nation("ch5", "5장 물러서지 않는 불", List.of(
                    ns(40, "main_23", "kill", "void_leaper", 12, 30, new Object[] {"ticket", 1}, "방패 성벽",
                            "(남쪽 큰 성벽. 수천 장의 방패가 쌓였고, 방패 틈마다 불씨가 빛난다)||이 성벽은 물러서지 않은 전사들의 방패로 쌓았다. 한 장 한 장이 이름이다.|얼음 나라 왕녀와 바람의 나라 모험가라. 싸움을 배우러 왔다면 잘 왔다.|이 나라에선 싸움이 곧 기도다.||(연병장. 북소리에 맞춰 전사들이 일제히 뒤로 돌아 근엄하게 멀어진다)|교관 전사: \"크게 돌아— 전진!\"|시그리드: \"…물러서는 법을 모른다며.\"||(표정 하나 바꾸지 않는다)|모른다. 저건 크게 돌아 전진이다.||요즘 땅이 벌어진다. 검은 틈에서 벌레 같은 것들이 튀어나온다. 그것부터 치워라.",
                            "서쪽 검은 틈 들의 공허 도약충 열둘이다. 몸을 웅크리면 뛰어든다 — 옆으로 비켜라.",
                            "치웠군. 허나 틈은 그대로다. 저것들은 틈에서 계속 기어 나온다."),
                    ns(42, "main_23", "collect", "void_leaper", 8, 34, new Object[] {"stone", 2}, "검은 틈",
                            "(전사 하나가 근엄하게 말한다)|검은 틈은 사람을 끌고 들어간다. 끌려간 전사의 방패는 돌아오지 않았다.|방패가 없으면 성벽에 이름을 걸 수 없다. 그게 가장 분하다.||틈 둘레에 방패 말뚝을 박겠다. 도약충의 독주머니를 말뚝에 바르면 틈이 움츠러든다.|여덟 개를 가져와라.||(시그리드가 틈 가장자리의 검보라 빛을 본다)|시그리드: \"북쪽에서 본 그 틈이랑 같은 빛이야.\"",
                            "공허 독주머니 여덟이다. 공허 도약충이 떨어뜨린다.",
                            "말뚝은 박았다. 막은 게 아니라 늦춘 거다.||오늘 밤 성벽에 올라라."),
                    ns(44, "main_23", "kill", "void_leaper", 15, 38, new Object[] {"ticket", 1}, "불의 밤",
                            "밤에는 틈이 넓어진다. 성벽으로 기어오르는 것들을 막아라. 도약충 열다섯이다.||(바다 건너 남쪽 하늘이 붉다. 북소리가 낮게 울린다)",
                            "도약충 열다섯이다. 큰 문 요새 북쪽 발판을 밟으면 성벽 위로 오른다.",
                            "(천막. 화톳불 곁에서 눈을 뜬다)||깨어났나. 너는 물러선 게 아니다. 우리가 크게 돌아 전진시켰을 뿐이다.||저 거인은 30년 전 저 섬과 함께 떨어진 뒤로 잠들어 있었다. 이제 칼을 들었군.|성벽이 무너진 건 처음이다.|시그리드: \"불의 거인이 칼을 들리라… 노래의 넷째 줄이야. 남은 건 마지막 줄뿐이야.\"||더 세지고 싶다면 성벽 심장의 성지로 가라.|길은 술집의 붉은 머리가 안다. 그 여자는 날마다 성지에 간다."),
                    ns(45, "main_23", "talk", "main_24", 0, 20, new Object[] {"stone", 2}, "물러서지 못하는 여자",
                            "술집으로 가라. 붉은 머리를 찾아라.||찾기는 쉽다. 누구와든 이마를 맞대고 있을 테니.",
                            "술집은 광장 서쪽이다.",
                            "(술집. 바닥에 술잔이 엎어져 있고, 붉은 머리의 여자가 덩치 큰 전사와 이마를 맞대고 있다)|전사: \"내 술 엎었잖아! 사과해!\"|티아: \"싫은데. 대신 네 자리, 내가 백 년 지켜 줄게.\"|전사: \"…그게 무슨 소리야.\"||술집 주인: \"저 양반은 내가 꼬마일 때도 저랬소. 얼굴도 그대로고. 물러서는 걸 본 사람이 없지.\"||(너를 보자 이마를 뗀다)|너구나. 어젯밤에 날아간 애.||(술잔을 내려놓는다)|저 거인을 네가 잡는다고? …좋아. 성벽 심장으로 와."),
                    ns(45, "main_24", "boss", "fortia", 0, 64, new Object[] {"ticket_adv", 1, "scroll", 1}, "성지의 맞짱",
                            "성벽 심장의 성지. 큰 문 서쪽, 큰 성벽 안쪽으로 내민 둥근 보루 속이야. 굴 하나로 들어와.||여기선 내가 좀 세.|물러서면 지는 거고, 버티면 이기는 거야.",
                            "성지는 큰 문 서쪽 보루야. 싸움 원에 들어서면 시작해 — 금빛으로 번쩍이면 정면에서 받아쳐.",
                            "안 물러섰네. 끝까지.|물러서는 법은 안 가르쳐 준다. 나도 몰라서.||대신 버티는 법은 알려 주지.|몸이 버틸 만큼 커질 때까지 싸워. 그게 다야."),
                    ns(46, "main_23", "collect", "void_stalker", 12, 48, new Object[] {"stone", 3, "ticket", 1}, "삼켜진 방패",
                            "티아가 그러더군. 너를 키워 보라고.||동쪽 검은 틈의 공허 추적자는 끌려간 전사들의 방패를 삼키고 다닌다.|놈들 뱃속에서 방패는 휘어진 칼날이 되어 나온다.|그 균열 칼날을 녹여 방패를 다시 두드리겠다.||방패 한 장이 이름 하나다. 되찾은 방패는 무너진 성벽 줄에 다시 건다.",
                            "균열 칼날 열둘이다. 공허 추적자가 떨어뜨린다. 무너진 줄은 큰 문 동쪽 바깥 면이다.",
                            "방패 한 장. 이름 하나.|또 하나. …또 하나.||…제법이다. 무너진 줄이 다시 찼다.||티아가 성지에서 기다린다. 몸이 커졌으면 가 봐라."),
                    ns(50, "main_24", "advance", "", 1, 60, new Object[] {"ticket_adv", 1}, "꺼지지 않는 불씨",
                            "(성지의 화로에서 불씨를 맨손으로 집어 건넨다)|가져가. 어차피 내 거 아냐. 30년 동안 맡아만 뒀어.||…누구 거냐고? 괜찮아.|괜찮다니까.||(불씨가 손에서 빛 조각으로 바뀐다. 성지에 교관이 와 있다)|교관: \"두 번째 전직 의식을 불 앞에서 하게 될 줄은. 어울리긴 하군.\"",
                            "성지 북쪽 굴 안의 직업 교관에게 두 번째 전직을 해. 각성 · 반전 둘 다 열려 있어.",
                            "(하늘을 올려다본다. 웃음기가 없다)|…역시 내 거 아니었네."),
                    ns(50, "main_23", "boss", "surtr", 0, 96, new Object[] {"ticket_adv", 1, "bright", 1}, "다시, 성벽 위에서",
                            "(성벽 위, 전사들 앞)|거인이 온다. 오늘은 크게 돌 일이 없다. 전진만 한다.|전사들: \"전진만 한다!\"|시그리드: \"이번엔 날아가지 마.\"",
                            "큰 문 요새 위 테라스다. 요새 북쪽 발판을 밟고 올라라. 칼이 금빛으로 번쩍이면 받아 내라.",
                            "(거인의 몸이 재로 무너진다. 전사들의 함성)||…전진했다. 한 걸음도 물러서지 않고."),
                    new NationStep(50, "main_24", "talk", "main_23", 0, 40, new Object[] {"scroll", 1}, true, "ㄳ",
                            "(언제 왔는지 성벽 끝에 걸터앉아 턱을 괴고 너를 본다)||그거 내가 하려고 했는데 네가 처리함?|ㄳ",
                            "족장한테 가 봐. 할 말이 있을 거야.",
                            "(무릎을 꿇었다가, 일어서며 표정 하나 바꾸지 않고)||…아무것도 못 본 거다. 알았나.||(시그리드가 성벽 위에서 북쪽을 본다)|시그리드: \"…이제 할아버지를 찾으러 가자.\"||§65장 끝 §7— 6장 맹세")),
                    Map.of("main_23", new String[] {"이 성벽은 물러서지 않은 전사들의 방패로 쌓았다. 한 장 한 장이 이름이다.", "거인을 쓰러뜨린 자군. …전진만 하는 자다."},
                            "main_24", new String[] {"뭐 마실래? …사과는 안 해.", "안 물러섰지. 끝까지. 그거면 됐어."},
                            "main_25", new String[] {"어서 오시오. 저 붉은 머리 근처엔 술잔을 두지 마시오.", "거인을 잡은 손님이구려! 오늘 술은 내가 사오."},
                            "main_26", new String[] {"크게 돌아— 전진!", "오늘은 크게 돌 일이 없다. 전진만 한다!"})));

    // 2026-12-19 신의 시험 보스 필드 (BossFields.storyLock): 그 보스를 잡는 나라 의뢰 단계를 받은 사람 (진행 · 보고 · 끝) 부터 도전 — 끝낸 뒤에는 다시 도전
    static {
        mmorpg.fabric.boss.BossFields.storyLock = (p, a) -> trialLocked(p, a.key);
        mmorpg.fabric.boss.BossFields.storyLockText = k -> {
            String[] t = trialStep(k);
            if (t == null) return null;
            Nation n = nationOfQuest(t[0]);
            return isStory(n) ? "§7이 시험은 §f메인 이야기 " + t[1] + " 「" + t[2] + "」§7 을 받으면 열립니다" : "§7이 시험은 §f" + t[1] + " 의뢰 「" + t[2] + "」§7 를 받으면 열립니다";
        };
    }

    /** 신의 시험 보스 boss 를 잡는 나라 의뢰 단계 {퀘스트 id, 나라 이름, 단계 이름} (시험 보스가 아니거나 없으면 null) */
    public static String[] trialStep(String boss) {
        if (boss == null || !mmorpg.fabric.boss.Bosses.isTrial(mmorpg.fabric.boss.Arena.BOSSES.objOrNull(boss))) return null;
        for (Nation n : NATIONS) {
            for (int i = 0; i < n.steps().size(); i++) {
                NationStep st = n.steps().get(i);
                if (st.goal().equals("boss") && boss.equals(st.what())) return new String[] {nationId(n.id(), i + 1), n.name(), st.title()};
            }
        }
        return null;
    }

    /** 이 사람에게 시험 보스 boss 가 아직 잠겨 있는지 (그 단계가 잠김 · 받을 수 있음 — 받기 전) */
    public static boolean trialLocked(net.minecraft.server.level.ServerPlayer p, String boss) {
        String[] t = trialStep(boss);
        if (t == null || p == null) return false;
        Quest q = Quests.getQuest(t[0]);
        if (q == null) return false;
        String st = Quests.statusOf(p, q);
        return st.equals("locked") || st.equals("available");
    }

    /** 메인 이야기의 장 (나라 의뢰 틀을 쓰는 줄기 — 2026-12-19 5장 ch5) 인지 */
    public static boolean isStory(Nation n) {
        return n != null && n.id().startsWith("ch");
    }

    /** 이 NPC 가 나오는 나라 (없으면 null) */
    public static Nation nationOfNpc(String key) {
        for (Nation n : NATIONS) if (n.greet().containsKey(key)) return n;
        return null;
    }

    /** 퀘스트 ID 의 나라 (나라 의뢰가 아니면 null) */
    public static Nation nationOfQuest(String questId) {
        for (Nation n : NATIONS) if (questId.startsWith(SIDE_PREFIX + "nation_" + n.id() + "_")) return n;
        return null;
    }

    /** 전설 퀘스트 목표 (kind: kill = mobs 중 어느 것이든 · boss = 그 보스) */
    private static JsonObject goalKill(int count, String label, String... mobs) {
        return J.o("kind", "kill", "mobs", List.of(mobs), "count", count, "label", label);
    }

    private static List<JsonObject> seaGoals() {
        return List.of(goalKill(40, "바다 몬스터", "skeljaskrimsli", "crab", "nix", "grendel"), J.o("kind", "boss", "boss", "jormungandr", "count", 3));
    }

    private static List<JsonObject> northGoals() {
        List<JsonObject> out = new ArrayList<>();
        out.add(goalKill(40, "북쪽 몬스터", "draugr", "frost_wolf", "troll", "frost_giant"));
        for (String boss : R.strings("BOSS_ORDER")) out.add(J.o("kind", "boss", "boss", boss, "count", 1));
        return out;
    }

    /** 전설 퀘스트 하나: path 의 스승이 줌. after = 메인 이야기에서 이 보스를 잡는 단계를 끝내면 열림, lv = 최소 레벨, weapon = 보상 (전설 무기) */
    public record Legend(String path, String grade, String weapon, String after, int lv, List<JsonObject> goals, String title, String offer, String progress, String done) {}

    /** 전설 퀘스트 4개 */
    public static final List<Legend> LEGENDS = List.of(
            new Legend("shield", "hero", "shield_l30_hero", "jormungandr", 30, seaGoals(), "비요른의 방패",
                    "요르문간드를 쓰러뜨렸다니 장하네. 하지만 스승님의 방패는 아직 그 뱀의 뱃속 깊은 곳에 있을 걸세.||뱀은 쓰러져도 다시 일어나지. 세 번 쓰러뜨려 그 방패를 토해 내게 하게.||그리고 바다 몬스터 마흔을 물리쳐 바닷길을 지키게. 그것이 비요른 경의 방패를 들 자격일세.",
                    "바다 몬스터 마흔, 요르문간드 세 번일세. 스승님의 방패를 부탁하네.",
                    "이 방패는… 틀림없이 스승님의 방패일세!||비요른의 방패, 자네가 가지게. 스승님도 그것을 바라실 걸세."),
            new Legend("bow", "hero", "bow_l30_hero", "jormungandr", 30, seaGoals(), "잃어버린 엘프의 활",
                    "요르문간드를 쓰러뜨렸다고요? 정말 대단해요!||하지만 엘프의 활은 아직 뱀의 뱃속 깊은 곳에 있을 거예요. 세 번은 쓰러뜨려야 토해 낼 거예요.||바다 몬스터 마흔도 물리쳐 줘요. 제 숲을 삼킨 바다를 깨끗하게 해 주고 싶어요.",
                    "바다 몬스터 마흔, 요르문간드 세 번이에요. 부탁해요.",
                    "이 활… 정말 엘프의 활이에요! 다시 볼 수 있을 줄은 몰랐어요.||당신이 가져요. 이 활은 당신 손에서 다시 노래할 거예요."),
            new Legend("sword", "transcend", "sword_l40_transcend", "ymir", 40, northGoals(), "그람의 부활",
                    "이미르를 쓰러뜨렸다니… 네가 해냈구나.||하지만 그람을 되살리려면 이 세상 모든 괴수를 이겨 낸 칼끝이 필요하다.||보스 여덟을 종류마다 한 번씩, 그리고 북쪽 몬스터 마흔을 베어라. 그때 그람이 깨어날 게다.",
                    "보스 여덟 종류를 하나씩, 북쪽 몬스터 마흔이다. 그람이 기다린다.",
                    "…보아라, 이 붉은 불꽃을. 그람이 다시 숨을 쉰다.||삼십 년 전 내가 잃은 검이 네 손에서 다시 살아났다. 너야말로 이 검의 주인이다."),
            new Legend("shield", "transcend", "shield_l40_transcend", "ymir", 40, northGoals(), "스발린",
                    "이미르의 얼음이 녹은 자리에서 태양을 막는 방패, 스발린의 기운이 느껴진다네.||하지만 그 방패는 모든 괴수를 이겨 낸 자에게만 모습을 드러낸다고 하지.||보스 여덟을 종류마다 한 번씩, 그리고 북쪽 몬스터 마흔을 물리치게. 그때 스발린이 자네를 고를 걸세.",
                    "보스 여덟 종류를 하나씩, 북쪽 몬스터 마흔일세.",
                    "얼음 속에서 이것이 나왔네… 스발린!||해 앞에 서서 세상이 불타지 않게 막는다는 방패가 자네를 주인으로 골랐군. 받게. 자네가 가질 자격이 있네."));

    /** 초월 보스 전설 퀘스트 인사말 (왕녀): offer 받을 수 있음 · active 진행 중 · done 잡음 */
    public record LegendGreet(String offer, String active, String done) {}

    /**
     * 초월 보스 전설 퀘스트 (왕녀가 줌): boss = 잡을 초월 보스, lv = 최소 레벨, 왕실 퀘스트 마지막 단계를 끝내면 열림.
     * items = [아이템 키, 개수] 쌍, honor = 끝냈을 때 큰 글자 (무기 보상이 없으므로 칭호로 축하)
     */
    public record TranscendLegend(String boss, int lv, int emerald, Object[] items, String honor, LegendGreet greet, String title, String offer, String progress, String done) {}

    public static final List<TranscendLegend> TRANSCEND_LEGENDS = List.of(
            new TranscendLegend("surtr", 40, 128, new Object[] {"ticket_adv", 2, "laevateinn_shard", 2, "muspel_heart", 1}, "무스펠의 불을 끈 자",
                    new LegendGreet("왕실의 수호자님, 남쪽 하늘이 밤마다 붉게 타고 있어요. 드릴 말씀이 있어요.",
                            "수르트의 불꽃은 신전째로 녹여요. 꼭 살아 돌아와요, 영웅님.",
                            "무스펠의 불을 끈 영웅님! 왕국 어디를 가도 당신 이야기뿐이에요."),
                    "무스펠의 불꽃 거인",
                    "왕실의 수호자님, 남쪽 하늘이 밤마다 붉게 타고 있어요.||무스펠헤임의 불의 거인, 수르트가 깨어났대요.|옛 신전째로 세상을 태우려 한대요.||선왕 폐하의 기록에 따르면 그 거인은 쉽게 쓰러지지 않는대요.|칼이 땅에 박힌 틈을 노리고, 신전의 사슬과 얼음을 쓰래요.||이건 왕국만의 일이 아니에요. 부탁드려요, 영웅님.",
                    "칼이 금빛으로 번쩍이면 스킬로 반격하고, 업화가 타오르면 모두 함께 쳐서 꺼뜨리세요!",
                    "…남쪽 하늘이 다시 파랗게 돌아왔어요.||무스펠의 불꽃을 끈 영웅이라니, 왕국의 노래가 하나 더 생기겠어요.||거인이 남긴 불씨는 대장장이들이 탐낼 거예요.|언젠가 쓸 곳이 생길 거예요. 잘 간직해 두세요."));

    private static JsonObject reward(int emerald, String weapon, Object[] items) {
        return J.o("emerald", emerald, "xp", 0, "points", 0, "weapon", weapon, "item", JsonNull.INSTANCE, "items", MainQuests.items(items));
    }

    /** 0.21.0 골드 보상 (메인 퀘스트와 같은 식 — 실버 ÷ mainGoldPer, 보스면 + bossStepGold) */
    private static JsonObject withGold(JsonObject reward, boolean boss) {
        int gold = Economy.mainGold(reward.get("emerald").getAsInt(), boss);
        if (gold > 0) reward.addProperty("gold", gold);
        return reward;
    }

    /**
     * 들어 있는 퀘스트 전체 (반복 의뢰 19 + 왕실 7 + 전설 4 + 나라 의뢰 18 (2026-11-28 — 나라마다 9) + 초월 보스 전설 1 — 정의 그대로, Quest.normalizeBuiltin 이 다듬어 씀).
     * 추가 필드: side, ord (순서), afterStep (이 메인 단계를 끝내면 열림), xpMob (경험치 제한 몬스터), reward.xpPoints, reward.armor ("path"),
     * finale (왕실 마지막), honor (초월 보스 전설: 끝낼 때 큰 글자)
     */
    public static List<JsonObject> buildSideQuests() {
        List<JsonObject> out = new ArrayList<>();
        List<String> order = R.strings("MONSTER_ORDER");
        for (int i = 0; i < order.size(); i++) {
            String mob = order.get(i);
            Obj rq = REPEAT_QUESTS.objOrNull(mob);
            Obj d = MONSTER_DROPS.objOrNull(mob);
            T l = REPEAT_LINES.get(mob);
            if (rq == null || d == null || l == null) continue;
            String n = Js.str(rq.num("count"));
            JsonObject reward = J.o("emerald", rq.num("emerald"), "xp", 0, "points", 0, "weapon", "", "item", JsonNull.INSTANCE, "items", List.of(), "xpPoints", rq.num("xp"));
            int gold = Economy.repeatGold((int) rq.num("emerald")); // 0.21.0 큰 의뢰만 골드
            if (gold > 0) reward.addProperty("gold", gold);
            out.add(J.o("id", repeatId(mob), "side", "repeat", "ord", 100 + i, "giver", REPEAT_GIVER, "type", "collect", "target", d.str("item"), "targetName", d.str("name"),
                    "count", rq.num("count"), "title", l.title(), "offer", l.offer().replace("{n}", n), "progress", l.progress().replace("{n}", n),
                    "done", l.done().replace("{n}", n), "reward", reward, "repeat", true, "requires", "", "afterStep", MainQuests.mainKillStep(mob), "xpMob", mob,
                    "minLevel", rq.numOr("minLevel", 0))); // 0.32.0 공허 몬스터: 메인 처치 단계가 없어 레벨로 열림
        }
        String prev = MainQuests.MAIN_CHOOSE;
        for (int i = 0; i < ROYAL.size(); i++) {
            Royal r = ROYAL.get(i);
            int step = i + 1;
            JsonObject reward = withGold(J.o("emerald", r.emerald(), "xp", 0, "points", 0, "weapon", "", "item", JsonNull.INSTANCE, "items", MainQuests.items(r.items()),
                    "armor", r.armor() == null ? "" : r.armor()), !List.of("talk", "collect", "kill").contains(r.goal()));
            JsonObject q = J.o("id", royalId(step), "side", "royal", "ord", 200 + step, "step", step, "giver", ROYAL_GIVER, "title", r.text().title(), "offer", r.text().offer(),
                    "progress", r.text().progress(), "done", r.text().done(), "count", 1, "target", "", "targetName", "", "reward", reward, "repeat", false,
                    "requires", prev, "minLevel", r.lv(), "finale", r.finale());
            switch (r.goal()) {
                case "talk" -> J.put(q, "type", "talk", "target", r.what(), "targetName", MainQuests.mainNpcCall(r.what()));
                case "collect" -> J.put(q, "type", "collect", "target", MONSTER_DROPS.obj(r.what()).str("item"), "targetName", MONSTER_DROPS.obj(r.what()).str("name"),
                        "count", r.count());
                case "kill" -> J.put(q, "type", "kill", "target", "rpg:" + r.what(), "targetName",
                        MONSTERS.obj(r.what()).str("name") + "(Lv." + Js.str(MONSTERS.obj(r.what()).num("level")) + ")", "count", r.count());
                default -> {
                    Obj b = BOSSES.objOrNull(r.what());
                    J.put(q, "type", "boss", "target", r.what(), "targetName", b != null ? b.str("name") : r.what());
                }
            }
            out.add(q);
            prev = royalId(step);
        }
        // 전설 퀘스트 (그 무기의 길의 스승, 메인의 그 보스 단계 뒤)
        for (int i = 0; i < LEGENDS.size(); i++) {
            Legend l = LEGENDS.get(i);
            int count = 0;
            for (JsonObject g : l.goals()) count += g.get("count").getAsInt();
            out.add(J.o("id", MainQuests.legendId(l.path(), l.grade()), "side", "legend", "ord", 300 + i, "path", l.path(), "giver", MainQuests.MAIN_PATHS.get(l.path()).mentor(),
                    "type", "trial", "target", "", "targetName", l.title(), "goals", l.goals(), "count", count, "title", l.title(), "offer", l.offer(), "progress", l.progress(),
                    "done", l.done(), "reward", withGold(reward(0, l.weapon(), new Object[0]), true), "legend", true, "repeat", false, "requires", "",
                    "afterStep", MainQuests.mainBossStep(l.after()), "minLevel", l.lv()));
        }
        // 나라 의뢰 (나라마다 아홉 단계 — 차례대로)
        for (int ni = 0; ni < NATIONS.size(); ni++) {
            Nation nat = NATIONS.get(ni);
            String before = "";
            for (int i = 0; i < nat.steps().size(); i++) {
                NationStep st = nat.steps().get(i);
                int step = i + 1;
                JsonObject reward = withGold(J.o("emerald", st.emerald(), "xp", 0, "points", 0, "weapon", "", "item", JsonNull.INSTANCE, "items", MainQuests.items(st.items())),
                        st.goal().equals("boss"));
                JsonObject q = J.o("id", nationId(nat.id(), step), "side", NATION, "ord", 400 + ni * 20 + step, "step", step, "giver", st.giver(), "title", st.title(),
                        "offer", st.offer(), "progress", st.progress(), "done", st.done(), "count", 1, "target", "", "targetName", "", "reward", reward, "repeat", false,
                        "requires", before, "minLevel", st.lv(), "finale", st.finale());
                // 2026-12-19 메인 이야기의 장 (5장): 첫 단계는 내 길의 메인 퀘스트 마지막 단계를 끝낸 뒤
                if (isStory(nat) && step == 1) J.put(q, "afterStep", MainQuests.PATH_STEPS);
                switch (st.goal()) {
                    case "advance" -> J.put(q, "type", "advance", "target", "", "targetName", "2차 전직", "count", 1);
                    case "talk" -> J.put(q, "type", "talk", "target", st.what(), "targetName", MainQuests.mainNpcCall(st.what()));
                    case "collect" -> J.put(q, "type", "collect", "target", MONSTER_DROPS.obj(st.what()).str("item"), "targetName", MONSTER_DROPS.obj(st.what()).str("name"),
                            "count", st.count());
                    case "kill" -> J.put(q, "type", "kill", "target", "rpg:" + st.what(), "targetName",
                            MONSTERS.obj(st.what()).str("name") + "(Lv." + Js.str(MONSTERS.obj(st.what()).num("level")) + ")", "count", st.count());
                    default -> {
                        Obj b = BOSSES.objOrNull(st.what());
                        J.put(q, "type", "boss", "target", st.what(), "targetName", b != null ? b.str("name") : st.what());
                    }
                }
                out.add(q);
                before = nationId(nat.id(), step);
            }
        }
        // 초월 보스 전설 퀘스트 (왕녀, 왕실 퀘스트 마지막 단계 뒤)
        for (int i = 0; i < TRANSCEND_LEGENDS.size(); i++) {
            TranscendLegend l = TRANSCEND_LEGENDS.get(i);
            Obj b = BOSSES.objOrNull(l.boss());
            out.add(J.o("id", transcendLegendId(l.boss()), "side", "legend", "ord", 320 + i, "giver", ROYAL_GIVER, "type", "boss", "target", l.boss(),
                    "targetName", b != null ? b.str("name") : l.boss(), "count", 1, "title", l.title(), "offer", l.offer(), "progress", l.progress(), "done", l.done(),
                    "reward", withGold(reward(l.emerald(), "", l.items()), true), "legend", true, "honor", l.honor(), "repeat", false, "requires", royalId(ROYAL_STEPS),
                    "minLevel", l.lv()));
        }
        return out;
    }
}
