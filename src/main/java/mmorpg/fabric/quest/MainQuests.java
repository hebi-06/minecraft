package mmorpg.fabric.quest;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import mmorpg.core.Jobs;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.core.Weapons;

/**
 * 메인 퀘스트: 2026-12-21 새 메인 이야기 서장 ~ 4장 (StoryQuests — ID "mq_c&lt;장&gt;_&lt;NN&gt;", 길과 상관없는 한 줄) · NPC 정의 · 무기의 길 · 보상 도우미.
 * 예전 프로토타입 「무기의 길」 (길마다 46단계 "mq_&lt;길&gt;_sNN" · 31단계 rNN · 18단계 NN) 은 만들지 않고, 그 진행은 옮기기 (migrateMainState →
 * migrateRState → StoryMigrate) 에만 씀 — 끝낸 지역만큼 새 장을 끝낸 것으로.
 * - 무기의 길 (시작 무기 · 전설 · 왕실 갑옷) 은 서장 「무기 익히기 · 나의 무기」 에서 고름
 * - 정의는 여기와 StoryQuests 에만 있음 (세계에 저장하지 않음 → 고치면 바로 바뀜, 편집 창에서는 고칠 수 없음)
 * 마인크래프트 클래스를 쓰지 않음 (규칙 코어 · Gson 만).
 */
public final class MainQuests {
    private MainQuests() {}

    private static final Rules R = Rules.get();
    private static final Obj BOSSES = R.obj("BOSSES");
    private static final Obj BOSS_MATERIALS = R.obj("BOSS_MATERIALS");
    private static final Obj RAID_MATERIALS = R.obj("RAID_MATERIALS");
    private static final Obj MONSTER_DROPS = R.obj("MONSTER_DROPS");
    private static final Obj MONSTERS = R.obj("MONSTERS");
    private static final Obj RUNE = R.obj("RUNE");

    /** 메인 퀘스트 ID 앞머리 */
    public static final String MAIN_PREFIX = "mq_";
    /** 무기의 길 순서 (= 무기 종류 순서) */
    public static final List<String> PATH_ORDER = List.copyOf(R.strings("TYPE_ORDER"));
    /**
     * 서장 「무기 익히기」 에서 빌려주는 무기 = 지금 고를 수 있는 직업의 무기 (Jobs.weaponTypes — 칼 · 단검 · 도끼 · 활 · 완드 · 망치 · 홀). 2026-12-31 사용자 "초반에 무기
     * 체험하는거 아직 방패 들어가 있음 팔라딘 무기인 망치로 수정" → "홀도 넣어서 일곱 자루로 할까?" "ㅇㅇ 넣어". 직업 목록에서 저절로 나와서 직업을 숨기거나 되살리면 체험
     * 무기 · 조교의 대사 · 목표 수도 함께 바뀜 (0렙 무기가 없는 종류 — 마검 — 는 뺌)
     */
    public static final List<String> TRIAL_ORDER = Jobs.weaponTypes().stream().filter(t -> Weapons.current(t, 0, "common") != null).toList();

    /** 조교가 부르는 무기 이름 ("전투 망치" → "망치" · "성스러운 홀" → "홀") */
    static String trialName(String type) {
        String name = R.obj("TYPES").obj(type).str("name");
        return name.substring(name.lastIndexOf(' ') + 1);
    }

    // ------------------------------------------------------------ NPC

    /** 스승의 인사말: own (제 길의 제자) · other (다른 길) · none (아직 무기를 고르지 않음) · done (이야기를 끝냄) */
    public record Greet(String own, String other, String none, String done) {}

    /**
     * 메인 퀘스트 NPC (/mainnpc 번호). key = NPC 번호 (퀘스트의 giver · target), waitLine = 레벨이 모자라 다음 퀘스트를 못 받을 때 ({lv} = 필요한 레벨),
     * greet = 스승만 (나머지는 QuestTalk.mainGreeting), path = 스승의 길, region = 지역 NPC 의 지역
     */
    public record MainNpc(int n, String key, String name, String role, String path, String region, boolean smith, boolean runesmith, String waitLine, Greet greet) {}

    private static MainNpc npc(int n, String name, String role, String wait) {
        return new MainNpc(n, "main_" + n, name, role, null, null, false, false, wait, null);
    }

    private static MainNpc mentor(int n, String name, String role, String path, String wait, Greet greet) {
        return new MainNpc(n, "main_" + n, name, role, path, null, false, false, wait, greet);
    }

    private static MainNpc regional(int n, String name, String role, String region, String wait) {
        return new MainNpc(n, "main_" + n, name, role, null, region, false, false, wait, null);
    }

    public static final List<MainNpc> MAIN_NPCS = List.of(
            npc(1, "할아버지 하랄", "이야기의 시작 — 30년 전 북쪽 원정의 생존자 (서장)", "조금 더 강해지면 다시 오거라. 레벨 {lv}에 오르면 말이다."),
            npc(2, "훈련 조교 브란", "서장 무기 익히기 · 무기 고르기 (곁에 /dummy 허수아비를 두면 좋음)", "아직 이르다! 레벨 {lv}에 오르면 다시 와라!"),
            mentor(3, "검술 스승 시그문드", "칼의 길", "sword", "아직 때가 아니다. 레벨 {lv}에 오르면 다시 오너라.", new Greet(
                    "검은 마음을 비추는 거울이다. 오늘도 수련하러 왔나?",
                    "다른 무기를 골랐군. 길은 달라도 지키려는 마음은 같을 게다.",
                    "아직 무기를 고르지 않았군. 훈련장의 브란에게 먼저 가 보게.",
                    "서리 거인을 쓰러뜨린 영웅이 왔군. 이제 내가 너에게 배울 차례다.")),
            mentor(4, "그림자 스승 헬가", "단검의 길", "dagger", "…아직 약해. 레벨 {lv}에 오르면 와.", new Greet(
                    "…왔어? 발소리가 아직 커. 더 조용히 걸어.",
                    "…내 제자는 아니군. 용건 없으면 가 봐.",
                    "…무기도 없이 뭐 하러 왔어. 브란한테 먼저 가.",
                    "…그림자의 영웅이군. 이제 내가 네 등 뒤를 지켜 줄게.")),
            mentor(5, "도끼 전사 토르발", "도끼의 길", "axe", "하하, 아직 근육이 모자라! 레벨 {lv}에 오르면 와라!", new Greet(
                    "하하하! 왔구나, 꼬마 전사! 오늘도 땀 좀 흘려 볼까?",
                    "하하! 도끼는 아니지만 눈빛이 좋구나! 언제든 놀러 와라!",
                    "무기도 없는 꼬마로군! 브란에게 가서 하나 골라 와라! 하하!",
                    "북쪽의 영웅이 왔구나! 오늘은 잔치다! 하하하!")),
            mentor(6, "수호 기사 하콘", "방패의 길", "shield", "서두르지 말게. 레벨 {lv}에 오르면 다시 오게.", new Greet(
                    "방패는 나를 위한 것이 아니라 뒤에 선 이들을 위한 것이네. 어서 오게.",
                    "다른 길을 걷는군. 그래도 위험할 땐 내 방패 뒤로 오게.",
                    "아직 무기가 없군. 훈련장의 브란을 먼저 찾아가게.",
                    "이 세상의 방패가 찾아왔군. 영광일세.")),
            mentor(7, "엘프 사냥꾼 엘린", "활의 길", "bow", "조금만 더 기다려요. 레벨 {lv}에 오르면 다시 와요.", new Greet(
                    "바람이 오늘은 동쪽에서 불어요. 활을 쏘기 좋은 날이네요.",
                    "당신은 다른 길을 걷는군요. 그래도 숲은 모두를 반겨요.",
                    "아직 무기를 고르지 않았군요. 브란 씨에게 먼저 가 봐요.",
                    "바람의 영웅이 왔네요. 숲이 노래하고 있어요.")),
            mentor(8, "마법사 볼바", "완드의 길", "wand", "룬이 아직 때가 아니라 하느니라. 레벨 {lv}에 오르면 오거라.", new Greet(
                    "기다리고 있었느니라. 룬이 네가 올 것을 말해 주었지.",
                    "네 운명은 다른 무기에 묶여 있구나. 그 길을 가거라.",
                    "무기를 고르지 않은 자의 운명은 아직 흐릿하구나. 브란에게 가거라.",
                    "예언을 이룬 아이로구나. 이제 룬도 네 앞에서 침묵하느니라.")),
            new MainNpc(9, "main_9", "군나르", "대장장이 (강화 · 무기 레벨 · 보스 무기 제작 · 장비 분해) · 심부름", null, null, true, false,
                    "자네에겐 아직 이른 일이야. 레벨 {lv}에 오르면 다시 오게.", null),
            npc(10, "여관 주인 잉그리드", "심부름 · 소문 · 반복 의뢰 (몬스터 전리품, v2.7.0)", "아직은 위험해요! 레벨 {lv}에 오르면 다시 와 주세요."),
            // 메인 이야기 밖의 NPC (왕실 퀘스트 · 룬술사)
            npc(11, "왕녀 시그리드", "왕실 퀘스트 (35렙부터, 끝까지 마치면 초월 갑옷)", "아직은 위험한 부탁이에요. 레벨 {lv}에 오르면 다시 찾아와 주세요."),
            new MainNpc(12, "main_12", "룬술사 에이빈드", "룬술사 (룬 갈기 → 룬 조각 → 룬 뽑기권 · 고급 룬 뽑기권)", null, null, false, true,
                    "룬은 서두르는 자를 싫어하지. 레벨 {lv}에 오르면 오게.", null),
            // 지역 NPC — 그 지역의 사냥터 · 보스 제단 곁에 세움 (REGIONS)
            regional(13, "농부 올라프", "농장 지역 (허수아비 · 니세 · 광폭 멧돼지 · 허수아비 킹)", "farm", "아직은 위험하구먼. 레벨 {lv}에 오르면 다시 오게."),
            regional(14, "대상 우두머리 라그나르", "사막 지역 (굴론 · 모래 전갈 · 웜 유충 · 전갈 · 거대 웜)", "desert", "그 실력으론 아직이다. 레벨 {lv}에 오르면 다시 와!"),
            regional(15, "늙은 선장 비요른", "바다 지역 (스켈야스크림슬리 · 집게 게 · 닉스 · 그렌델 · 크라켄 · 요르문간드)", "sea", "서두르지 말게. 레벨 {lv}에 오르면 다시 오게나."),
            regional(16, "서리 사냥꾼 스카디", "북쪽 지역 (드라우그 · 서리 늑대 · 트롤 · 서리 거인 · 니드호그 · 스콜과 하티 · 이미르)", "north", "아직 약해. 레벨 {lv}에 오르면 와."),
            // 2026-11-28 나라 섬의 NPC (사용자 "번개의 나라 … 거기 가서 퀘스트 받게") — 나라 의뢰 (SideQuests side "nation"), 섬의 건물 자리표에 섬
            npc(17, "촌장 고헤이", "번개 나라 이나에 마을 촌장 · 나라 의뢰 (20렙부터)", "아직은 논일을 맡기기 어렵구려. 레벨 {lv}쯤 되면 다시 오시오."),
            npc(18, "사당지기 히비키", "벼락받이 사당지기 · 나라 의뢰", "아직은 위험해요. 레벨 {lv}에 오르면 다시 와 주세요."),
            npc(19, "번개 왕 도도로키", "번개 나라의 왕 (벼락받이 사당 본전) · 나라 의뢰", "그대는 아직 이 나라의 일을 맡기에 이르다. 레벨 {lv}에 이르면 다시 오라."),
            npc(20, "현자 세베린", "바위 나라 현자 회의의 사절 (서쪽 접시) · 나라 의뢰 (55렙부터)", "측정값이 아직 모자랍니다. 레벨 {lv}에 이르면 다시 오십시오."),
            npc(21, "의장 오르도", "현자 회의 의장 (큰 저울 받침점 회의장) · 나라 의뢰", "안건을 맡기기에는 이릅니다. 레벨 {lv}에 이르면 다시 오십시오."),
            npc(22, "저울지기 리브라", "큰 저울의 저울지기 (동쪽 접시) · 나라 의뢰", "지금 당신을 재 보면… 아직 가벼워요. 레벨 {lv}에 오르면 다시 와요."),
            // 2026-12-19 5장 「물러서지 않는 불」 (메인 이야기 — 불 나라 섬 족장의 천막 마을 · SideQuests ch5)
            npc(23, "족장 가르둔", "불 나라 족장 (족장의 천막) · 5장 메인 이야기 (메인 이야기를 마친 뒤 40렙부터)", "아직 성벽에 이름을 걸 몸이 아니다. 레벨 {lv}에 오르면 다시 와라."),
            npc(24, "붉은 머리 티아", "술집의 붉은 머리 — 날마다 성벽 심장의 성지에 감 · 5장 메인 이야기", "…아직 작네. 레벨 {lv}쯤 되면 와."),
            npc(25, "술집 주인", "불 나라 술집 주인", "어서 오시오. 술은 레벨 {lv}부터라오."),
            npc(26, "교관 전사", "연병장 교관 — 크게 돌아 전진!", "크게 돌아— 레벨 {lv}에 오르면 전진!"),
            // 2026-12-19 6장 「맹세」 균열 전초기지 (FieldCape 자리표 npc_27 ~ 29 — 스킨 tools/ch6_skins.py)
            npc(27, "대장 보르길드", "균열 전초기지 대장 (얼음 나라 기사) · 6장 메인 이야기 (5장을 마친 뒤 50렙부터)", "아직은 길목 쪽이 위험하오. 레벨 {lv}에 이르면 다시 오시오."),
            npc(28, "할아버지 하랄", "보급 수레를 얻어 타고 북쪽에 온 하랄 · 6장 메인 이야기", "조금 더 강해지면 다시 오거라. 레벨 {lv}에 오르면 말이다."),
            npc(29, "왕녀 시그리드", "전초기지의 시그리드 (눈꽃성 왕좌의 칼집) · 6장 메인 이야기", "아직은 길목이 위험해. 레벨 {lv}에 오르면 같이 가자."),
            // 2026-12-20 7장 「망자의 여왕」 (사용자 "7-1 ~ 7-7 다" — 공허 섬 걀라르 다리 · 헬헤임 신전 (헬 싸움 원) · 대균열 틈)
            npc(30, "왕녀 시그리드", "걀라르 다리의 시그리드 (선왕의 얼음 칼) · 7장 메인 이야기 (6장을 마친 뒤 55렙부터)", "다리 너머는 아직 위험해. 레벨 {lv}에 오르면 건너자."),
            npc(31, "할아버지 하랄", "걀라르 다리 앞의 하랄 — 30년 전에도 여기서 발이 멈춤 · 7장 메인 이야기", "다리는 기다려 준다. 레벨 {lv}에 오르면 다시 오거라."),
            npc(32, "헬", "헬헤임의 주인 — 대균열 틈을 망자의 손으로 붙잡은 자 · 7장 메인 이야기", "…아직이다. 레벨 {lv}에 이르면 다시 오너라."),
            // 2026-12-21 새 메인 이야기 서장 ~ 4장 (StoryQuests — 섬 맵 자리표 npc_33 ~ 51 · 스킨 tools/story_skins.py)
            npc(33, "길드장 높새", "한마당 모험가 길드장 — 시민 회의 날엔 왕관을 쓰고 근엄 · 서장", "아직 이르다. 레벨 {lv}에 오르면 다시 와."),
            npc(34, "쌀 상인 이네", "번개 나라에서 온 쌀 상인 (장터) — 빈 이삭 · 서장", "아직은 일을 부탁드리기 어렵네요. 레벨 {lv}에 오르시면 다시 와 주세요."),
            npc(35, "떡장수 라라", "장터의 떡장수 — 떡을 넘치게 얹어 줌 · 서장", "아직이야! 레벨 {lv}쯤 되면 와. 떡은 그때도 넘치게 줄게!"),
            npc(36, "하늬", "뱃사람의 딸 · 소꿉친구 (동문 앞) — 바람에 말을 건넴 · 서장", "아직이야. 레벨 {lv}에 오르면 다시 와."),
            npc(37, "북쪽에서 온 소녀 시그", "후드를 깊이 쓴 북쪽 소녀 (동문) — 하랄을 찾아옴 · 서장", "…아직은요. 레벨 {lv}에 오르면 다시 와 주세요."),
            npc(38, "출장소 직원", "밀밭 마을 길드 출장소 — 1장", "아직은 위험해요. 레벨 {lv}에 오르면 다시 와 주세요."),
            npc(39, "도적의 아버지", "밀밭 북쪽 숲 굴의 굶은 가족 — 1장", "…아직은 아무것도 부탁할 수 없소. 레벨 {lv}쯤 되면…"),
            new MainNpc(40, "main_40", "룬술사 에이빈드", "밀밭 마을 어귀의 이동 공방 — 룬 갈기 · 1장", null, null, false, true,
                    "룬은 서두르는 자를 싫어하지. 레벨 {lv}에 오르면 오게.", null),
            npc(41, "대상 우두머리 라그나르", "밀수꾼 포구의 라그나르 (대상과 함께 샛길로) — 2장", "그 실력으론 아직이다. 레벨 {lv}에 오르면 다시 와!"),
            npc(42, "검문소 관리 비스", "붉은 모래 남쪽 나루의 국경 검문소 — 300년째 정하는 중 · 2장", "정하는 중이다. 레벨 {lv}에 오르면 다시 와라."),
            npc(43, "현자 세베린", "바위 나라 현자 회의의 사절 (모래에 묻힌 유적 앞) — 2장", "측정값이 아직 모자랍니다. 레벨 {lv}에 이르면 다시 오십시오."),
            npc(44, "하늬", "비요른의 항구 — 아버지의 배를 다시 띄우려는 하늬 · 3장", "아직이야. 레벨 {lv}에 오르면 다시 와."),
            npc(45, "나그네 마레", "항구 부두 끝의 나그네 — 일곱 번 작별함 · 3장", "이제 정말 간다. …레벨 {lv}에 오르면 다시 와. 그때도 여기 있을 테니까."),
            npc(46, "느릿", "용궁 문지기 거북 시종 — 3장", "아…직…이…십…니…다. 레…벨… {lv}…"),
            npc(47, "용왕", "바다 밑 용궁의 왕 (산호 옥좌) — 3장", "뭍의 손님이여, 아직 때가 아니다. 레벨 {lv}에 이르면 다시 오라."),
            npc(48, "왕녀 시그리드", "눈꽃성 성문의 시그리드 — 정체를 밝힘 · 4장", "아직은 위험해. 레벨 {lv}에 오르면 같이 가자."),
            npc(49, "섭정 할그림", "얼음 나라 섭정 (눈꽃성 두 옥좌의 방) — 국보 목록을 근엄하게 지킴 · 4장", "아직 맡길 일이 아니오. 레벨 {lv}에 이르면 다시 오시오."),
            npc(50, "고물상 니바", "얼음 서고 옆 고물상 — 무엇 하나 버리지 못함 · 4장", "그 질문, 보관해 둘게. 레벨 {lv}에 오르면 다시 와."),
            npc(51, "왕녀 시그리드", "빙원 원정대 진지의 시그리드 — 4장", "아직은 위험해. 레벨 {lv}에 오르면 같이 가자."));

    /** 메인 이야기 (서장 ~ 4장) 에 나오는 NPC 번호. 3 ~ 7 무기 스승 (전설) · 9 대장장이 · 10 여관 (반복 의뢰) · 11 왕녀 (왕실) 는 이야기 밖 */
    public static final List<Integer> STORY_NPC_NUMBERS = List.of(1, 2, 8, 12, 13, 14, 15, 16, 33, 34, 35, 36, 37, 38, 39, 40, 41, 42, 43, 44, 45, 46, 47, 48, 49, 50, 51);

    /** 대사 속에서 부르는 이름 (이름표 이름과 다를 때) */
    private static final Map<String, String> CALL = Map.of("main_1", "할아버지 하랄", "main_2", "훈련 조교 브란", "main_9", "대장장이 군나르", "main_10", "여관 주인 잉그리드",
            "main_11", "왕녀 시그리드", "main_12", "룬술사 에이빈드");

    public static MainNpc mainNpcByKey(String key) {
        for (MainNpc d : MAIN_NPCS) if (d.key().equals(key)) return d;
        return null;
    }

    public static MainNpc mainNpcByNumber(int n) {
        for (MainNpc d : MAIN_NPCS) if (d.n() == n) return d;
        return null;
    }

    /** 퀘스트 목표 · 의뢰에 보이는 이름 (NPC 를 세우기 전에도 — 없으면 "") */
    public static String mainNpcCall(String key) {
        String c = CALL.get(key);
        if (c != null) return c;
        MainNpc d = mainNpcByKey(key);
        return d == null ? "" : d.name();
    }

    // ------------------------------------------------------------ 무기의 길

    /** 무기의 길: mentor = 스승 NPC 번호, desc = 고르는 창의 한 줄 설명, tint = 글자 색, color = 연출 색 */
    public record MainPath(String name, String mentor, String desc, String tint, double[] color) {}

    public static final Map<String, MainPath> MAIN_PATHS;

    static {
        Map<String, MainPath> m = new LinkedHashMap<>();
        m.put("sword", new MainPath("칼의 길", "main_3", "힘 · 균형 잡힌 근접 딜러", "§c", new double[] {1.0, 0.42, 0.36}));
        m.put("dagger", new MainPath("단검의 길", "main_4", "민첩 · 치명타가 잦은 근접", "§a", new double[] {0.4, 1.0, 0.55}));
        m.put("axe", new MainPath("도끼의 길", "main_5", "힘+체력 · 튼튼한 딜탱", "§6", new double[] {1.0, 0.6, 0.25}));
        m.put("shield", new MainPath("방패의 길", "main_6", "체력 · 동료를 지키는 탱커", "§d", new double[] {0.62, 0.8, 1.0}));
        m.put("bow", new MainPath("활의 길", "main_7", "민첩 · 멀리서 쏘는 사냥꾼", "§2", new double[] {0.75, 1.0, 0.5}));
        m.put("wand", new MainPath("완드의 길", "main_8", "마력 · 방어를 꿰뚫는 마법", "§9", new double[] {0.45, 0.62, 1.0}));
        MAIN_PATHS = Collections.unmodifiableMap(m);
    }

    /** 길 이름 ("sword" …) 인지 */
    public static boolean isPath(String type) {
        return type != null && MAIN_PATHS.containsKey(type);
    }

    // ------------------------------------------------------------ 지역

    /** 지역 인사말: none 무기 전 · before 아직 오지 않음 · here 이 지역 진행 중 · after 이 지역을 마침 */
    public record RegionGreet(String none, String before, String here, String after) {}

    /** 지역마다 NPC 한 명 (그 지역의 사냥터 · 보스 제단 곁에 세움). mobs · bosses = /mainnpc 목록에 보이는 "그 지역에 둘 것" */
    public record Region(String npc, String name, List<String> mobs, List<String> bosses, RegionGreet greet) {}

    public static final Map<String, Region> REGIONS;

    static {
        Map<String, Region> m = new LinkedHashMap<>();
        m.put("farm", new Region("main_13", "농장", List.of("scarecrow", "nisse", "boar"), List.of("scarecrow_king"), new RegionGreet(
                "모험가인가? 무기도 없이 밭에 나오면 위험하구먼. 마을 훈련장에 먼저 가 보게.",
                "허수아비들 때문에 큰일이구먼. 누가 좀 도와주면 좋으련만…",
                "어서 오게! 밭일은 잘 되어 가는가?",
                "자네 덕분에 다시 밭을 갈고 있구먼. 고맙네!")));
        m.put("desert", new Region("main_14", "사막", List.of("gulon", "sand_scorpion", "worm_larva"), List.of("scorpions", "great_worm"), new RegionGreet(
                "무기도 없이 사막에 오다니, 겁도 없군. 마을로 돌아가 무기부터 골라 와.",
                "길목이 막혀서 장사를 못 하고 있다. 쓸 만한 모험가가 없나…",
                "왔군! 사막 일은 어떻게 돼 가나?",
                "하! 사막의 영웅이 왔군! 덕분에 대상이 다시 움직인다.")));
        m.put("sea", new Region("main_15", "바다", List.of("skeljaskrimsli", "crab", "nix", "grendel"), List.of("kraken", "jormungandr"), new RegionGreet(
                "무기도 없이 바다에 나오면 큰일 나네. 마을에서 무기부터 고르게.",
                "요즘 바다가 심상치 않네. 배들이 자꾸 가라앉아…",
                "왔군. 바다 일은 잘 되어 가나?",
                "허허, 바다를 구한 영웅이 왔군! 언제든 배에 태워 주지.")));
        m.put("north", new Region("main_16", "북쪽", List.of("draugr", "frost_wolf", "troll", "frost_giant"), List.of("nidhogg", "skoll_hati", "ymir"), new RegionGreet(
                "…무기도 없이 여기까지? 돌아가. 여긴 얼어 죽기 딱 좋아.",
                "북쪽은 위험해. 아직 네가 올 곳이 아니야.",
                "왔어? 몸은 녹였어?",
                "…북쪽의 영웅이네. 여기선 언제든 환영이야.")));
        REGIONS = Collections.unmodifiableMap(m);
    }

    public static final List<String> REGION_ORDER = List.of("farm", "desert", "sea", "north");

    /** 이 NPC 가 맡은 지역 ("" = 지역 NPC 아님) */
    public static String regionOfNpc(String key) {
        for (String r : REGION_ORDER) if (REGIONS.get(r).npc().equals(key)) return r;
        return "";
    }

    // ------------------------------------------------------------ 보스마다 [처치 → 모으기 → 보스] (모든 길 같은 순서)

    /** 보상 표 (rewardOf 의 입력 — items = [키, 수] 쌍) */
    private record Spec(int emerald, int xp, int points, String weapon, Object[] items) {}

    private static Spec spec(int emerald, int xp, String weapon, Object... items) {
        return new Spec(emerald, xp, 0, weapon, items);
    }

    /** 보스 앞의 일 하나: kind kill (그 몬스터 처치) · collect (그 몬스터의 전리품 모으기), n 수, xp 보상 레벨 (받을 때 바닐라 경험치로 — 9단계), emerald */
    private record Task(String kind, String mob, int n, int xp, int emerald) {}

    private static Task kill(String mob, int n, int xp, int emerald) {
        return new Task("kill", mob, n, xp, emerald);
    }

    private static Task collect(String mob, int n, int xp, int emerald) {
        return new Task("collect", mob, n, xp, emerald);
    }

    /**
     * 보스 하나의 이야기: tasks (차례로 — 대사는 ARC_TEXT 의 같은 번호, 마지막 대사가 보스), lv: 보스 단계의 최소 레벨 (보스 레벨 -1, 이미르 40),
     * reward: 보스 보상 (grade 가 있으면 길마다 — bossReward).
     * 9단계: 지역마다 새 몬스터 둘의 처치 · 전리품 단계를 넣고, 처치 · 모으기 수를 늘림 (사용자 요청 — 퀘스트를 깨는 시간)
     */
    private record Arc(String boss, String region, List<Task> tasks, int lv, Spec reward, String grade) {}

    private static final List<Arc> ARCS = List.of(
            new Arc("scarecrow_king", "farm", List.of(kill("scarecrow", 12, 2, 5), kill("nisse", 10, 2, 5), kill("boar", 10, 2, 6), collect("boar", 6, 2, 6),
                    collect("scarecrow", 8, 2, 6)), 9, spec(12, 2, "l10_noble", "ticket", 1), null),
            new Arc("scorpions", "desert", List.of(kill("gulon", 14, 2, 10), collect("gulon", 10, 2, 12), kill("sand_scorpion", 12, 2, 12),
                    collect("sand_scorpion", 8, 2, 12)), 17, spec(18, 3, "l20_noble", "ticket", 1), null),
            new Arc("great_worm", "desert", List.of(kill("gulon", 12, 1, 14), collect("gulon", 8, 2, 16), kill("worm_larva", 12, 1, 16),
                    collect("worm_larva", 8, 2, 16)), 24, spec(24, 2, null, "stone", 4, "ore", 1, "ticket", 1), null),
            new Arc("kraken", "sea", List.of(kill("skeljaskrimsli", 14, 1, 14), kill("crab", 12, 1, 16), collect("crab", 8, 1, 16),
                    collect("skeljaskrimsli", 10, 1, 16)), 24, spec(24, 1, null, "stone", 2, "ore", 1, "ticket", 1), null),
            new Arc("jormungandr", "sea", List.of(kill("nix", 14, 1, 18), kill("grendel", 10, 1, 20), collect("grendel", 6, 1, 20),
                    collect("nix", 10, 2, 20)), 31, null, "hero"),
            new Arc("nidhogg", "north", List.of(kill("draugr", 14, 1, 24), collect("draugr", 10, 1, 24)), 37, spec(40, 1, null, "ticket", 1, "scroll", 1), null),
            new Arc("skoll_hati", "north", List.of(kill("frost_wolf", 12, 1, 26), collect("frost_wolf", 8, 1, 26), kill("troll", 10, 0, 28),
                    collect("troll", 8, 0, 28)), 37, spec(40, 0, null, "ticket", 1, "bright", 1), null),
            new Arc("ymir", "north", List.of(kill("draugr", 12, 0, 30), kill("frost_giant", 10, 1, 32), collect("frost_giant", 6, 1, 32),
                    collect("troll", 8, 0, 30)), 40, null, "transcend"));


    /**
     * 길의 단계 (정의만 — 모든 길 같은 뼈대). kind: intro (조교 → 스승) · depart (스승 → 농장) · travel (지역 → 다음 지역) · kill · collect · boss ·
     * home (북쪽 → 스승) · outro (스승 → 할아버지). giver · to = NPC 번호 ("@mentor" = 그 길의 스승), task = 보스 이야기 안의 번호 (kill · collect)
     */
    record Step(String kind, String giver, String to, String region, Arc arc, String mob, int count, String boss, int lv, int task) {}

    private static List<Step> skeleton() {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("intro", "main_2", "@mentor", null, null, null, 0, null, 0, -1));
        String at = "";
        int lv = 0;
        for (Arc arc : ARCS) {
            String npc = REGIONS.get(arc.region()).npc();
            if (!arc.region().equals(at)) {
                steps.add(new Step(at.isEmpty() ? "depart" : "travel", at.isEmpty() ? "@mentor" : REGIONS.get(at).npc(), npc, arc.region(), null, null, 0, null, lv, -1));
                at = arc.region();
            }
            for (int i = 0; i < arc.tasks().size(); i++) {
                Task t = arc.tasks().get(i);
                steps.add(new Step(t.kind(), npc, null, null, arc, t.mob(), t.n(), null, lv, i));
            }
            steps.add(new Step("boss", npc, null, null, arc, null, 0, arc.boss(), arc.lv(), -1));
            lv = arc.lv();
        }
        steps.add(new Step("home", REGIONS.get(at).npc(), "@mentor", null, null, null, 0, null, lv, -1));
        steps.add(new Step("outro", "@mentor", "main_1", null, null, null, 0, null, lv, -1));
        return List.copyOf(steps);
    }

    /** 단계의 표지 (옮기기용 — 같은 일이면 같은 글자): intro · depart · travel:지역 · kill:보스:몬스터 · collect:보스:몬스터 · boss:보스 · home · outro */
    static String signature(Step s) {
        return switch (s.kind()) {
            case "travel" -> "travel:" + s.region();
            case "kill", "collect" -> s.kind() + ":" + s.arc().boss() + ":" + s.mob();
            case "boss" -> "boss:" + s.boss();
            default -> s.kind();
        };
    }

    private static final List<Step> SKELETON = skeleton();
    /** 단계 수 (길마다 같음) */
    public static final int PATH_STEPS = SKELETON.size();

    /** 예전 (46단계) 에서 그 몬스터를 처음 잡던 단계 (모든 길 같은 단계, 없으면 0) — 옮기기용 */
    public static int mainKillStep(String mob) {
        for (int i = 0; i < SKELETON.size(); i++) if (SKELETON.get(i).kind().equals("kill") && SKELETON.get(i).mob().equals(mob)) return i + 1;
        return 0;
    }

    /** 예전 (46단계) 에서 그 보스를 잡던 단계 (없으면 0) — 옮기기용 */
    public static int mainBossStep(String boss) {
        for (int i = 0; i < SKELETON.size(); i++) if (SKELETON.get(i).kind().equals("boss") && SKELETON.get(i).boss().equals(boss)) return i + 1;
        return 0;
    }

    /** 그 길 · 등급의 보스 무기 제작법 (없으면 null — 전설 무기는 만들 수 없음) */
    private static Obj craftOf(String type, String grade) {
        for (Obj r : R.root().objsOrNull("BOSS_CRAFT")) if (r.str("type").equals(type) && r.str("grade").equals(grade)) return r;
        return null;
    }

    // ------------------------------------------------------------ 퀘스트 만들기

    /** 보상 아이템 키 → 아이템 ID (레이드 재료 · 보스 재료 · ticket · ticket_adv · 전리품 몬스터 키) */
    public static String rewardItemId(String k) {
        Obj m = RAID_MATERIALS.objOrNull(k);
        if (m != null) return m.str("item");
        m = BOSS_MATERIALS.objOrNull(k);
        if (m != null) return m.str("item");
        if (k.equals("ticket")) return RUNE.str("ticketItem");
        if (k.equals("ticket_adv")) return RUNE.str("advTicketItem");
        m = MONSTER_DROPS.objOrNull(k);
        if (m != null) return m.str("item");
        return k;
    }

    /** 아이템 ID → 보이는 이름 */
    public static String rewardItemName(String id) {
        for (String k : RAID_MATERIALS.keys()) if (RAID_MATERIALS.obj(k).str("item").equals(id)) return RAID_MATERIALS.obj(k).str("name");
        for (String k : BOSS_MATERIALS.keys()) if (BOSS_MATERIALS.obj(k).str("item").equals(id)) return BOSS_MATERIALS.obj(k).str("name");
        for (String k : MONSTER_DROPS.keys()) if (MONSTER_DROPS.obj(k).str("item").equals(id)) return MONSTER_DROPS.obj(k).str("name");
        if (id.equals(RUNE.str("ticketItem"))) return RUNE.str("ticketName");
        if (id.equals(RUNE.str("advTicketItem"))) return RUNE.str("advTicketName");
        String n = Names.ITEM_NAMES.get(id);
        return n != null ? n : id.replaceFirst("^minecraft:", "");
    }

    /** [[키, 수], …] → [{id, amount}, …] */
    static List<JsonObject> items(Object... pairs) {
        List<JsonObject> out = new ArrayList<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) out.add(J.o("id", rewardItemId((String) pairs[i]), "amount", pairs[i + 1]));
        return out;
    }

    /** rewardOf: { emerald, xp, points, weapon, item: null, items } */
    static JsonObject rewardOf(int emerald, int xp, int points, String weapon, Object... items) {
        return J.o("emerald", emerald, "xp", xp, "points", points, "weapon", weapon == null ? "" : weapon, "item", JsonNull.INSTANCE, "items", items(items));
    }


    /** bossReward 결과: reward = 보상, mat = 준 주재료 키 ("" = 없음) */
    public record BossReward(JsonObject reward, String mat) {}

    /**
     * 요르문간드 (hero) · 이미르 (transcend) 보상: 그 길 · 등급의 무기를 만들 수 있으면 주재료 절반 + 제작 실버 · 별철 광석,
     * 전설 무기 길이면 (만들 수 없음 — 전설 퀘스트) 같은 실버 · 별철 광석만. 룬 뽑기권 1 · 2장, 경험치 2 · 3레벨
     */
    public static BossReward bossReward(String type, String grade) {
        boolean big = grade.equals("transcend");
        int ticket = big ? 2 : 1;
        Obj craft = craftOf(type, grade);
        int emerald = big ? 128 : 64;
        int ore = big ? 4 : 2;
        if (craft == null) return new BossReward(rewardOf(emerald, big ? 3 : 2, 0, "", "ore", ore, "ticket", ticket), "");
        // 2026-12-26 실버 단위: 제작법의 곱하기 전 값 (emeraldBase · countBase — Rules.applySilverScale), 실버는 보상을 다듬을 때 단계 레벨로 곱함
        return new BossReward(rewardOf((int) craft.numOr("emeraldBase", craft.num("emerald")), big ? 3 : 2, 0, "", craft.str("mat"),
                (int) Math.floor(craft.numOr("countBase", craft.num("count")) / 2), "ore", (int) craft.num("ore"), "ticket", ticket), craft.str("mat"));
    }

    /** 단계 ID: "mq_&lt;길&gt;_sNN" (9단계 46단계 — 예전 31단계 "mq_&lt;길&gt;_rNN" · 18단계 "mq_&lt;길&gt;_NN" 과 겹치지 않게) */
    public static String mainId(String type, int step) {
        return MAIN_PREFIX + type + "_s" + (step < 10 ? "0" : "") + step;
    }

    /** 예전 (v2.9.0 ~ 0.8.x) 31단계 ID "mq_&lt;길&gt;_rNN" */
    static String rId(String type, int step) {
        return MAIN_PREFIX + type + "_r" + (step < 10 ? "0" : "") + step;
    }

    /** 전설 퀘스트 ID (SideQuests) — grade: "hero" · "transcend" */
    public static String legendId(String type, String grade) {
        return "sq_legend_" + type + "_" + grade;
    }

    /** 예전 프롤로그 ID (옮기기용 — 새 이야기의 시작은 StoryQuests 의 mq_c0_01) */
    public static final String MAIN_START = MAIN_PREFIX + "start";
    public static final String MAIN_TRIAL = MAIN_PREFIX + "trial";
    public static final String MAIN_CHOOSE = MAIN_PREFIX + "choose";

    /** 메인 퀘스트 전체 (2026-12-21 새 메인 이야기 서장 ~ 4장 — StoryQuests, Quest.normalizeBuiltin 이 다듬어 씀) */
    public static List<JsonObject> buildMainQuests() {
        return StoryQuests.build();
    }

    // ------------------------------------------------------------ 예전 (18단계) 진행 옮기기 (v2.9.0)

    /**
     * 예전 (v2.6.0~2.8.x) 18단계 진행 → 지역 퀘스트 단계. 예전에 끝낸 마지막 단계 (인덱스) → 지역 퀘스트에서 끝낸 것으로 볼 마지막 단계.
     * 같은 레벨의 두 보스 중 하나를 잡았으면 둘 다 끝낸 것으로. 17 이미르는 스승에게 보고했으므로 마을 → 30 (스승에게) 까지
     */
    private static final int[] OLD_TO_NEW = {0, 1, 3, 4, 4, 5, 6, 6, 9, 9, 9, 16, 16, 19, 20, 20, 26, 30, 31};
    /** 예전 보스 단계 → 새 보스 단계: 잡았는데 아직 보고하지 않았으면 새 보스 단계를 보고만 남은 채로 */
    private static final Map<Integer, Integer> OLD_BOSS = Map.of(5, 5, 8, 9, 11, 16, 13, 19, 16, 26, 17, 29);
    /** 받아 둔 예전 말 걸기 단계 → 같은 새 단계 (진행 중 그대로): 1 스승 찾아가기 · 18 영웅의 귀환 */
    private static final Map<Integer, Integer> OLD_TALK = Map.of(1, 1, 18, 31);
    private static final Pattern OLD_ID = Pattern.compile("^mq_(sword|dagger|axe|shield|bow|wand)_(\\d\\d)$");
    /** 예전 (18단계) 에서 그 몬스터를 잡던 단계 — 옮긴 사람의 반복 의뢰가 다시 잠기지 않게 */
    private static final Map<String, Integer> OLD_KILL_STEP = Map.of("scarecrow", 2, "gulon", 4, "skeljaskrimsli", 7, "nix", 9, "draugr", 12, "troll", 15);
    /** 옮긴 기록 표시 (한 번만 옮김). 예전 기록은 지우지 않음 */
    public static final String MIGRATED_KEY = "_mig290";
    /** 전설 퀘스트를 "모두 채움" 으로 둘 때의 목표별 수 */
    private static final int FULL = 9999;

    private static String two(int n) {
        return (n < 10 ? "0" : "") + n;
    }

    /** 예전 기록에서 그 몬스터의 처치 단계를 끝냈는지 */
    public static boolean oldKillDone(Map<String, Quest.Entry> st, String path, String mob) {
        Integer n = OLD_KILL_STEP.get(mob);
        if (n == null || !isPath(path)) return false;
        Quest.Entry e = st.get(MAIN_PREFIX + path + "_" + two(n));
        return e != null && e.c > 0;
    }

    /**
     * 플레이어 진행 ("rpg:qs") 에 예전 메인 단계가 있으면 (처음 한 번) 지역 퀘스트 단계로 옮김. 바꿨으면 true
     * - 끝낸 마지막 단계까지를 끝낸 것으로 (보상은 다시 주지 않음)
     * - 진행 중이던 단계: 보스를 잡고 보고 전이면 그 새 보스 단계를 보고만 남은 채로, 스승 찾아가기 · 영웅의 귀환은 그대로 진행 중, 나머지는 버림
     * - 전설 무기: 예전 요르문간드 (13 — 활 · 방패) · 이미르 (17 — 칼 · 방패) 단계를 끝냈으면 그 전설 퀘스트도 끝,
     *   잡았는데 보고 전이면 그 전설 퀘스트를 모두 채운 채로
     */
    public static boolean migrateMainState(Map<String, Quest.Entry> st, String path) {
        if (st.containsKey(MIGRATED_KEY)) return false;
        int last = 0;
        int ready = 0;
        int talk = 0;
        boolean found = false;
        for (Map.Entry<String, Quest.Entry> en : st.entrySet()) {
            Matcher m = OLD_ID.matcher(en.getKey());
            if (!m.matches()) continue;
            found = true;
            if (!m.group(1).equals(path)) continue;
            Quest.Entry e = en.getValue();
            int n = Integer.parseInt(m.group(2));
            if (e != null && e.c > 0) last = Math.max(last, n);
            else if (e != null && e.active()) {
                if (OLD_TALK.containsKey(n)) talk = n;
                else if (OLD_BOSS.containsKey(n) && e.n >= 1) ready = n;
            }
        }
        if (!found) return false;
        st.put(MIGRATED_KEY, new Quest.Entry("d", 0, 1));
        if (!isPath(path)) return true;
        int to = OLD_TO_NEW[Math.min(OLD_TO_NEW.length - 1, last)];
        int readyAt = ready > last ? OLD_BOSS.get(ready) : 0;
        if (readyAt > 0) to = Math.max(to, readyAt - 1);
        // 31단계 (rNN) 로 적음 — 바로 뒤 migrateRState 가 9단계 46단계 (sNN) 로 옮김
        for (int s = 1; s <= to; s++) done(st, rId(path, s));
        Quest.Entry atReady = readyAt > 0 ? st.get(rId(path, readyAt)) : null;
        Integer talkTo = OLD_TALK.get(talk);
        if (readyAt > 0 && !(atReady != null && atReady.c > 0)) st.put(rId(path, readyAt), new Quest.Entry("a", 1, 0));
        else if (talk > last && talkTo != null && talkTo == to + 1) st.put(rId(path, talkTo), new Quest.Entry("a", 0, 0));
        legend(st, path, "hero", 13, List.of("bow", "shield"), last, ready);
        legend(st, path, "transcend", 17, List.of("sword", "shield"), last, ready);
        return true;
    }

    // ------------------------------------------------------------ 31단계 (rNN) → 9단계 46단계 (sNN) 옮기기

    /** 예전 31단계 (v2.9.0 ~ 0.8.x) 의 단계 표지 (1 ~ 31 — 그때 skeleton 의 차례) */
    private static final List<String> R_SIGS = List.of("intro", "depart",
            "kill:scarecrow_king:scarecrow", "collect:scarecrow_king:scarecrow", "boss:scarecrow_king",
            "travel:desert", "kill:scorpions:gulon", "collect:scorpions:gulon", "boss:scorpions",
            "kill:great_worm:gulon", "collect:great_worm:gulon", "boss:great_worm",
            "travel:sea", "kill:kraken:skeljaskrimsli", "collect:kraken:skeljaskrimsli", "boss:kraken",
            "kill:jormungandr:nix", "collect:jormungandr:nix", "boss:jormungandr",
            "travel:north", "kill:nidhogg:draugr", "collect:nidhogg:draugr", "boss:nidhogg",
            "kill:skoll_hati:troll", "collect:skoll_hati:troll", "boss:skoll_hati",
            "kill:ymir:draugr", "collect:ymir:troll", "boss:ymir", "home", "outro");
    /** 31단계 → 46단계 옮긴 기록 표시 (한 번만). 예전 기록 (rNN) 은 지우지 않음 */
    public static final String MIGRATED_S_KEY = "_mig090";
    private static final Pattern R_ID = Pattern.compile("^mq_(sword|dagger|axe|shield|bow|wand)_r(\\d\\d)$");

    /** 그 표지의 새 단계 번호 (1 ~ PATH_STEPS, 없으면 0) */
    static int stepOfSignature(String sig) {
        for (int i = 0; i < SKELETON.size(); i++) if (signature(SKELETON.get(i)).equals(sig)) return i + 1;
        return 0;
    }

    /** 예전 31단계의 그 단계 (1 ~ 31) 가 옮겨 가는 새 단계 번호 (시험용) */
    public static int rToStep(int r) {
        return r < 1 || r > R_SIGS.size() ? 0 : stepOfSignature(R_SIGS.get(r - 1));
    }

    /**
     * 예전 31단계 진행 → 9단계 46단계 (처음 한 번, 바꿨으면 true):
     * - 끝낸 마지막 단계와 같은 일의 새 단계까지 끝낸 것으로 (그 앞에 새로 생긴 단계도 — 보상은 다시 주지 않음)
     * - 보스를 잡고 보고 전이면 그 새 보스 단계를 보고만 남은 채로 (그 앞은 모두 끝)
     * - 진행 중이던 단계는 새 단계에서도 바로 다음이면 진행 그대로, 아니면 버림 (NPC 에게 다시 받음 — 사이에 새 몬스터 단계가 생김)
     */
    public static boolean migrateRState(Map<String, Quest.Entry> st, String path) {
        if (st.containsKey(MIGRATED_S_KEY)) return false;
        boolean found = false;
        int last = 0;
        int ready = 0;
        int active = 0;
        Quest.Entry activeE = null;
        for (Map.Entry<String, Quest.Entry> en : st.entrySet()) {
            Matcher m = R_ID.matcher(en.getKey());
            if (!m.matches()) continue;
            found = true;
            if (!m.group(1).equals(path)) continue;
            int n = Integer.parseInt(m.group(2));
            Quest.Entry e = en.getValue();
            if (n < 1 || n > R_SIGS.size() || e == null) continue;
            if (e.c > 0) last = Math.max(last, n);
            else if (e.active()) {
                if (R_SIGS.get(n - 1).startsWith("boss:") && e.n >= 1) ready = Math.max(ready, n);
                else if (n > active) {
                    active = n;
                    activeE = e;
                }
            }
        }
        if (!found) return false;
        st.put(MIGRATED_S_KEY, new Quest.Entry("d", 0, 1));
        if (!isPath(path)) return true;
        int to = rToStep(last);
        int readyAt = ready > last ? rToStep(ready) : 0;
        if (readyAt > 0) to = Math.max(to, readyAt - 1);
        for (int s = 1; s <= to; s++) done(st, mainId(path, s));
        if (readyAt > 0) {
            Quest.Entry at = st.get(mainId(path, readyAt));
            if (!(at != null && at.c > 0)) st.put(mainId(path, readyAt), new Quest.Entry("a", 1, 0));
        } else if (active > last && activeE != null) {
            int s = rToStep(active);
            if (s == to + 1) st.put(mainId(path, s), activeE.copy());
        }
        return true;
    }

    private static void done(Map<String, Quest.Entry> st, String id) {
        Quest.Entry e = st.get(id);
        if (!(e != null && e.c > 0)) st.put(id, new Quest.Entry("d", 0, 1));
    }

    private static void legend(Map<String, Quest.Entry> st, String path, String grade, int oldStep, List<String> paths, int last, int ready) {
        if (!paths.contains(path)) return;
        String id = legendId(path, grade);
        if (last >= oldStep) done(st, id);
        else if (ready == oldStep) {
            Quest.Entry e = st.get(id);
            if (!(e != null && e.c > 0)) {
                Quest.Entry n = new Quest.Entry("a", 0, 0);
                n.o = new ArrayList<>(Collections.nCopies(16, FULL));
                st.put(id, n);
            }
        }
    }
}
