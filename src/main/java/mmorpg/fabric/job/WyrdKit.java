package mmorpg.fabric.job;

import java.util.function.Predicate;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.V;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-11-16 위르드식 바닐라 파티클 겹 (사용자 "위르드는 마크 기존 이펙트도 사용하고 도트 2d도 쓰고 3d 블록도 쓰는거임" → "다음 작업 시작해"): 칠한 직업 여덟
 * 묶음 (팬텀 아처 · 아스널 킹 · 소드 마스터 · 블레이드 레인저 · 검사 · 블러드 나이트 · 암살자 · 매지션 · 아크메이지 · 네크로맨서) 의 공용 연출에 묶음 색의 바닐라
 * 파티클을 겹침 — 도트 2D 그림 (그림판) 은 그대로, 이 겹은 그 둘레의 움직임 (튀는 불티 · 반짝임 · 펼쳐지는 고리 · 빨려 듦) 을 맡음.
 * <p>
 * 2판 (CI 43827713503 영상 50 개를 보고): 1판의 아무렇게나 뿌린 먼지 덩이 구름 · 짙은 빛 큰 덩이 (먼지 그림은 크면 얼룩진 네모로 보여 흙처럼 탁함 — 엑스칼리버 ·
 * 콘스텔레이션) · 큰 연기 · 용암 방울 (검은 부스러기가 하늘로 — 포지 브레이커 · 그레이브야드) · 먹물 · 폭발 연기 (칠한 폭발 가운데를 회색 원판이 덮음 — 팬텀 버스트) 를
 * 뺌. 남긴 것: 모양이 있는 먼지 (펼쳐지는 고리 · 날을 따라 도는 호 · 줄어드는 고리 — 가운데 · 밝은 빛, 크기 1.6 아래) · 튀는 불티 · 흰 반짝임 · 밝은 묶음의 흰 연기
 * 뭉치 (큰 터짐만) · 빨려 드는 알갱이.
 * <p>
 * 3판 (CI 43830855673): 해질녘 영상 (팬텀 아처) 에서 crit · poof · 먼지가 둘레 빛을 받아 검은 남색 X · 보랏빛 덩이로 보였음 → 불티 · 반짝임은 스스로 빛나는
 * 것 (end_rod · 불꽃놀이 · 토템 · 불꽃 · 밀랍 · 차원문) 으로, 연기 뭉치는 땅을 따라서만, 핏빛 · 녹색 소용돌이 (하늘로 솟아 나선 무늬) 는 뺌. 먼지는 모양 (고리 · 호) 에만.
 * <p>
 * 4판 (CI 43833722984): 땅 연기 (poof) 도 흰 솜 덩이 · 해질녘 보랏빛 덩이로 보여 모두 뺌 (puff 자리는 남김 — 지금 모두 null), 베기 호 · 한 바퀴 베기의 먼지는 작게
 * (크면 1 ~ 2초 머물러 칠한 베기가 사라진 뒤 부스러기 초승달) + 짧은 번쩍 불똥, 맞음은 번쩍 불똥 위주 (1인칭 돌진에서 불꽃놀이 불티가 화면을 덮음).
 * <p>
 * 5판 (CI 43836338087): 해질녘 영상에서 먼지 고리 · 점이 둘레 빛을 받아 검붉은 얼룩 네모 → 모양 (고리 · 호 · 테 · 모으는 고리) 의 점을 묶음의 스스로 빛나는 점 (dot — 밀랍 금빛 ·
 * 흰 빛 · 차원문 보랏빛 · 발광 초록) 으로. 피 묶음만 먼지 (붉게 빛나는 바닐라 파티클이 없음 — 밤에는 검붉음).
 * <p>
 * 블록 · 아이템 그림 부스러기 파티클 (block · item) 은 쓰지 않음 (바닐라 그림 금지). 화면 흔들림 없음. 한 틱에 겹이 많으면 (여러 마리 맞음) fxQuota 로 거름.
 */
final class WyrdKit {
    private WyrdKit() {}

    /** 켬 (끄면 도트 2D 만 — 비교 영상) */
    static boolean ON = true;

    /** 바닐라 파티클 하나 · 속도 1 (칸/틱) 로 날렸을 때 대략 가는 거리 reach 칸 (0 = 속도를 거의 안 따름 — 떠오름 · 맴돎) · in = 빨려 드는 것 (at + vel → at) */
    record Part(ParticleOptions o, double reach, boolean in) {
        Part(ParticleOptions o, double reach) {
            this(o, reach, false);
        }

        /** dist 칸 가는 속도 */
        double v(double dist) {
            return in ? dist : reach <= 0 ? 0 : dist / reach;
        }
    }

    /**
     * 묶음 하나의 겹: 먼지 두 빛 (가운데 · 밝은 — 짙은 빛은 크게 쓰면 탁해서 뺌) · spark (맞음 불티 — 밖으로 튐) · glint (반짝임) · puff (연기 뭉치 — 밝은 묶음만, 없으면
     * null) · mote (묶음 고유 알갱이) · pull (모을 때 빨려 듦) · dot (모양 — 고리 · 호 · 테 — 의 한 점: 5판 스스로 빛나는 점, null 이면 먼지 두 빛)
     */
    record Pal(int main, int light, Part spark, Part glint, Part puff, Part mote, Part pull, Part dot) {}

    // 파티클 (reach — 마찰 · 수명으로 어림: crit 0.7 마찰 · 0.4 배, 불꽃 0.96 · 짧은 수명, end_rod · 불꽃놀이 0.91, 토템 0.6, 보랏빛 솟음 마찰 없이 수명 60틱).
    // 3판: 밤 · 해질녘에도 빛나는 것 (end_rod · 불꽃놀이 · 토템 · 불꽃 · 밀랍 · 차원문 — 스스로 빛남) 위주. crit · poof · 먼지는 둘레 빛을 받아 해질녘 영상 (팬텀 아처) 에서
    // 검은 남색 X · 보랏빛 덩이로 보였음
    static final Part CRIT = new Part(ParticleTypes.CRIT, 1.4);
    static final Part END_ROD = new Part(ParticleTypes.END_ROD, 11);
    static final Part SPARKLE = new Part(ParticleTypes.FIREWORK, 11);
    /** 번쩍이는 짧은 불똥 (2 ~ 3틱 · 스스로 빛남) — 맞음마다 (end_rod 는 3초 머물러 1인칭 돌진에서 눈앞 흰 네모가 됐음) */
    static final Part ZAP = new Part(ParticleTypes.ELECTRIC_SPARK, 1.8);
    static final Part TOTEM = new Part(ParticleTypes.TOTEM_OF_UNDYING, 2.5);
    static final Part FLAME = new Part(ParticleTypes.FLAME, 10);
    static final Part SMALL_FLAME = new Part(ParticleTypes.SMALL_FLAME, 10);
    static final Part SOUL = new Part(ParticleTypes.SOUL, 10);
    /** 2026-11-16 푸른 불꽃 (혼불 불꽃 — 스스로 빛남) */
    static final Part SOUL_FLAME = new Part(ParticleTypes.SOUL_FIRE_FLAME, 10);
    static final Part WAX = new Part(ParticleTypes.WAX_ON, 0);
    /** 흰 빛 점 (밀랍 벗김 — 10 ~ 40틱 · 스스로 빛남 · 제자리) */
    static final Part WHITE_DOT = new Part(ParticleTypes.WAX_OFF, 0);
    /** 물빛 초록 빛 점 (발광 오징어) */
    static final Part GLOW = new Part(ParticleTypes.GLOW, 0);
    static final Part UNDER = new Part(ParticleTypes.REVERSE_PORTAL, 30);
    static final Part PORTAL = new Part(ParticleTypes.PORTAL, 1, true);
    static final Part ENCHANT = new Part(ParticleTypes.ENCHANT, 1, true);
    /** 2026-11-16 눈송이 (흰 · 천천히 떨어짐 — 프로스트 레이더의 눈보라 · 예전 rpg:snowfall 대신) */
    static final Part SNOW = new Part(ParticleTypes.SNOWFLAKE, 6);
    /** 2026-11-17 먹물 (오징어 먹물 — 검은 연기 뭉치, 심연의 낙인) */
    static final Part INK = new Part(ParticleTypes.SQUID_INK, 4);

    /** 검사 — 강철 · 푸른 달빛 (흰 불꽃놀이 불티 · 흰 빛) */
    static final Pal STEEL = new Pal(0x9DB4E0, 0xE8F2FF, SPARKLE, END_ROD, null, null, END_ROD, WHITE_DOT);
    /** 블러드 나이트 — 피 (crit · 연기 · 반짝임 없음 — 핏빛 소용돌이는 하늘로 솟아 나선 무늬로 흩어졌음) */
    static final Pal BLOOD = new Pal(0xC8182F, 0xFF6A68, CRIT, null, null, null, CRIT, null);
    /** 아스널 킹 · 소드 마스터 — 금빛 (흰 불꽃놀이 불티 · 밀랍 금빛 반짝임 · 흰 빛 알갱이) */
    static final Pal GOLD = new Pal(0xF0B028, 0xFFE28A, SPARKLE, WAX, null, END_ROD, END_ROD, WAX);
    /** 블레이드 레인저 — 단조 불 (불꽃 · 밀랍 불빛 반짝임 · 작은 불꽃) */
    static final Pal FORGE = new Pal(0xF77A18, 0xFFD27A, FLAME, WAX, null, SMALL_FLAME, FLAME, WAX);
    /** 팬텀 아처 — 진홍 불 · 푸른 흰 투영 (불꽃 · 흰 빛 · 작은 불꽃) */
    static final Pal PHANTOM = new Pal(0xF2412F, 0xFF9E6E, FLAME, END_ROD, null, SMALL_FLAME, FLAME, WAX);
    /** 암살자 — 그림자 (빨려 드는 보랏빛 — 맞은 자리로 그림자가 모임 · 흰 빛 · 솟는 보랏빛) */
    static final Pal SHADOW = new Pal(0xA42A85, 0xCF55AC, PORTAL, END_ROD, null, UNDER, PORTAL, UNDER);
    /** 매지션 · 아크메이지 — 비전 (흰 불꽃놀이 별빛 · 흰 빛 · 마법 글자가 빨려 듦) */
    static final Pal ARCANE = new Pal(0x5D7CF2, 0xB5C8FF, SPARKLE, END_ROD, null, ENCHANT, ENCHANT, WHITE_DOT);
    /** 네크로맨서 — 혼 (토템 초록 불티 · 솟는 혼 · 연기 없음) */
    static final Pal SOUL_P = new Pal(0x35BC5E, 0xA0F2B4, TOTEM, null, null, SOUL, TOTEM, GLOW);
    /** 2026-11-16 환영 (트릭스터): 불꽃놀이 반짝임 · end_rod · 차원문 (자홍 빛이 빨려 듦) · 흰 빛 점 */
    static final Pal ILLUSION = new Pal(0xD23BA6, 0x6FE6F4, SPARKLE, END_ROD, null, PORTAL, PORTAL, WHITE_DOT);
    /** 2026-11-16 서커스 (피에로): 불꽃놀이 · 금빛 밀랍 반짝임 · end_rod · 금빛 점 */
    static final Pal CIRCUS = new Pal(0xE23A44, 0xFFE28A, SPARKLE, WAX, null, END_ROD, END_ROD, WAX);
    /** 2026-11-16 분노 (전사): 불꽃 불티 · 밀랍 불빛 반짝임 · 작은 불꽃 · 불빛 점 */
    static final Pal RAGE = new Pal(0xD8261E, 0xFF8F28, FLAME, WAX, null, SMALL_FLAME, FLAME, WAX);
    /** 2026-11-16 곰 (워로드): 작은 불꽃 불티 (호박빛) · 밀랍 반짝임 · 불빛 점 — 땅 · 흙은 칠한 그림 (흙먼지 · 갈라지는 땅) 과 3D 돌창 */
    static final Pal BEAR = new Pal(0xA85C24, 0xFFC266, SMALL_FLAME, WAX, null, WAX, SMALL_FLAME, WAX);
    /** 2026-11-16 서리 (프로스트 레이더): 흰 불꽃놀이 · end_rod 반짝임 · 눈송이 (떠도는 눈) · 흰 빛 점 */
    static final Pal FROST = new Pal(0x4CAEE6, 0xB4E8FF, SPARKLE, END_ROD, null, SNOW, END_ROD, WHITE_DOT);
    /** 2026-11-16 룬 (마검사 · 아케인 블레이드): 흰 불꽃놀이 · end_rod · 마법 글자 (enchant — 떠오르고 빨려 듦) · 청록 빛 점 (발광) */
    static final Pal RUNE = new Pal(0x9058F0, 0x57F5F2, SPARKLE, END_ROD, null, ENCHANT, ENCHANT, GLOW);
    /** 2026-11-16 원소의 칼 (엘리멘탈 블레이드): 흰 불꽃놀이 · 금빛 밀랍 반짝임 · end_rod · 금빛 점 */
    static final Pal ELEMENT = new Pal(0xF8A030, 0x8CE6FF, SPARKLE, WAX, null, END_ROD, END_ROD, WAX);
    /** 2026-11-16 성광 (사제 · 세인트): 흰 불꽃놀이 · 금빛 밀랍 반짝임 · 물빛 초록 빛 점 (회복 — 발광) · end_rod 가 빨려 듦 · 금빛 점 */
    static final Pal HOLY = new Pal(0xDDB54A, 0xFBE6A8, SPARKLE, WAX, null, GLOW, END_ROD, WAX);
    /** 2026-11-16 꽃잎 (세인트 PETAL 빛): 흰 불꽃놀이 · 금빛 밀랍 반짝임 · end_rod · 흰 빛 점 */
    static final Pal PETAL = new Pal(0xEE80AC, 0xFFC8DE, SPARKLE, WAX, null, END_ROD, END_ROD, WHITE_DOT);
    /** 2026-11-16 혈주 (워록): 작은 불꽃 불티 · 금빛 밀랍 반짝임 · 작은 불꽃 · 불꽃이 빨려 듦 · 금빛 점 (피 묶음의 crit 은 해질녘에 검게 보였음) */
    static final Pal HEX = new Pal(0xB8163A, 0xFF5A66, SMALL_FLAME, WAX, null, SMALL_FLAME, FLAME, WAX);
    /** 2026-11-16 수호 (수호기사): 흰 불꽃놀이 · end_rod 반짝임 · 흰 빛 점 · end_rod 가 빨려 듦 · 흰 빛 점 */
    static final Pal WARD = new Pal(0x6688CC, 0xE2ECFF, SPARKLE, END_ROD, null, WHITE_DOT, END_ROD, WHITE_DOT);
    /** 2026-11-16 아가리 (다크 나이트): 작은 불꽃 불티 · 밀랍 반짝임 · 솟는 보랏빛 (공허) · 작은 불꽃이 빨려 듦 · 불빛 점 */
    static final Pal MAW = new Pal(0xB01A2A, 0xFF8E8A, SMALL_FLAME, WAX, null, UNDER, SMALL_FLAME, WAX);
    /** 2026-11-16 뇌광 (성기사 · 썬더로드): 번쩍 불똥 (electric_spark) · 금빛 밀랍 반짝임 · end_rod · 금빛 점 */
    static final Pal THUNDER = new Pal(0xF4BC36, 0x9CDCFF, ZAP, WAX, null, END_ROD, END_ROD, WAX);
    /** 2026-11-16 폭군 (타이런트): 번쩍 불똥 · end_rod · 차원문 (보랏빛이 빨려 듦) · 흰 빛 점 */
    static final Pal TYRANT = new Pal(0xA050F0, 0xFF8080, ZAP, END_ROD, null, PORTAL, PORTAL, WHITE_DOT);
    /**
     * 2026-11-17 심연 (심연의 낙인 — 도감 메모 "좀 더 어두웠으면"): 흰 빛 (번쩍 불똥 · end_rod · 흰 빛 점) 없이 — 차원문 (보랏빛이 튀고 빨려 듦) · 먹물 연기 뭉치 ·
     * 솟는 보랏빛 · 먼지는 짙은 보라 · 검붉은 자홍
     */
    static final Pal ABYSS = new Pal(0x4A1066, 0x9A2058, PORTAL, null, INK, UNDER, PORTAL, null);
    /** 2026-11-16 사신 라인: 혼불 (soul) · end_rod · 발광 물빛 점 (사신 · 소울 리퍼) / 엑시큐셔너는 금빛 밀랍 · 차원문 (자줏빛) */
    static final Pal REAP = new Pal(0x2ECCB8, 0x9AF6F0, SOUL, END_ROD, null, SOUL, SOUL, GLOW);
    static final Pal SOULREAP = new Pal(0x3492E0, 0xA8E2FF, SOUL, END_ROD, null, SOUL, SOUL, WHITE_DOT);
    static final Pal EXEC = new Pal(0xE2B03A, 0xE07ADC, SPARKLE, WAX, null, PORTAL, PORTAL, WAX);
    /** 2026-11-16 창술사 라인: 창술사 (불꽃놀이 · 금빛 밀랍 · end_rod) · 스톰 랜서 (불꽃놀이 · end_rod · 흰 빛 점) · 드라군 (불꽃 · 밀랍 · 작은 불꽃) */
    static final Pal LANCE = new Pal(0xE4B23E, 0xFFFAEC, SPARKLE, WAX, null, END_ROD, END_ROD, WAX);
    static final Pal GALE = new Pal(0x40D8AA, 0xF2FFFA, SPARKLE, END_ROD, null, WHITE_DOT, END_ROD, WHITE_DOT);
    static final Pal DRAGON = new Pal(0xF24E16, 0xFFD060, FLAME, WAX, null, SMALL_FLAME, FLAME, WAX);
    /** 2026-11-16 푸른 불사조 (피닉스 가드): 푸른 불꽃 불티 · end_rod · 푸른 불꽃 · 흰 빛 점 */
    static final Pal PHOENIX = new Pal(0x3C8CF0, 0xC8ECFF, SOUL_FLAME, END_ROD, null, SOUL_FLAME, SOUL_FLAME, WHITE_DOT);
    /** 2026-11-28 거인 (자이언트 슬레이어 — 붉은 룬 · 서리 낀 강철): 불꽃 불티 · 흰 빛 (서리 강철) · 작은 불꽃 · 불빛 점 */
    static final Pal GIANT = new Pal(0xEE4626, 0xCCE4FF, FLAME, END_ROD, null, SMALL_FLAME, FLAME, WAX);
    /** 2026-11-28 세계수 (이그드라실 워든 — 이끼 · 꽃빛): 토템 초록 불티 · 흰 불꽃놀이 반짝임 · 물빛 초록 빛 점 (수액 — 발광) · 꽃빛 점 */
    static final Pal GROVE = new Pal(0x56B036, 0xFFC8DC, TOTEM, SPARKLE, null, GLOW, TOTEM, WHITE_DOT);

    /** 묶음 → 겹 (그리지 않은 직업 · 묶음 없음 = null) */
    static Pal pal(PhantomFx.Lib L) {
        if (!ON || mute > 0 || L == null) return null;
        return switch (L.p()) {
            case "el_steel" -> STEEL;
            case "el_blood" -> BLOOD;
            case "ak" -> GOLD;
            case "br" -> FORGE;
            case "pa" -> PHANTOM;
            case "el_shadow" -> SHADOW;
            case "el_arcane" -> ARCANE;
            case "el_soul" -> SOUL_P;
            case "el_illusion" -> ILLUSION;
            case "el_circus" -> CIRCUS;
            case "el_rage" -> RAGE;
            case "el_bear" -> BEAR;
            case "el_frost" -> FROST;
            case "el_rune" -> RUNE;
            case "el_element" -> ELEMENT;
            case "el_holy" -> HOLY;
            case "el_petal" -> PETAL;
            case "el_hex" -> HEX;
            case "el_ward" -> WARD;
            case "el_maw" -> MAW;
            case "el_thunder" -> THUNDER;
            case "el_tyrant" -> TYRANT;
            case "el_abyss" -> ABYSS;
            case "el_reap" -> REAP;
            case "el_soulreap" -> SOULREAP;
            case "el_exec" -> EXEC;
            case "el_lance" -> LANCE;
            case "el_gale" -> GALE;
            case "el_dragon" -> DRAGON;
            case "el_phoenix" -> PHOENIX;
            case "el_giant" -> GIANT; // 2026-11-28
            case "el_grove" -> GROVE; // 2026-11-28
            default -> null;
        };
    }

    // ------------------------------------------------------------ 보내기

    private static boolean go(String key, int max) {
        return RuneKit.fxQuota("wyrd_" + key, max);
    }

    /**
     * 묶음 함수 (PhantomFx hit · burst · impact · boomSmall · boom · smash · glint · JobFx 모으기 끝) 가 안에서 부르는 작은 그림 (flash · embers · dust) 에는 겹을
     * 다시 얹지 않음 — 스킬이 직접 부를 때만 (팬텀 아처 줄기 · 소드 마스터 · 블러드 나이트 등의 섬광 · 불씨 · 흙먼지). 서버 틱 한 줄기에서만 불리므로 셈 하나로 충분
     */
    private static int depth;

    static void enter() {
        depth++;
    }

    static void leave() {
        if (depth > 0) depth--;
    }

    static boolean direct() {
        return depth == 0;
    }

    /**
     * 2026-11-26 바닐라 겹을 잠깐 끔 (평타 — 사용자 "마크 파티클은 최소한으로": BasicFx · 기본 참격 판의 땅 충격). mute 안에서는 묶음 겹 (pal) 이 없어 모든 겹 함수가
     * 그리지 않음 (도트 2D 그림판 · 3D 는 그대로). 서버 틱 한 줄기에서만 불림
     */
    private static int mute;

    static void muteIn() {
        mute++;
    }

    static void muteOut() {
        if (mute > 0) mute--;
    }

    /** 먼지 (크기 1.6 까지 — 더 크면 먼지 그림이 얼룩진 네모로 보임) */
    static DustParticleOptions dust(int rgb, double scale) {
        return new DustParticleOptions(rgb, (float) Math.max(0.1, Math.min(1.6, scale)));
    }

    /**
     * 1인칭 눈 바로 앞에는 보내지 않음 (칸): 먼지 · 연기 하나가 눈에서 1칸 남짓이면 화면에서 수백 픽셀 덩이 (PBridge.DUST_NEAR_EYE 와 같은 까닭 — 1인칭 눈앞 섬광 · 모으는
     * 빛에 겹이 붙을 때). 2.2칸 — 1인칭 영상 (CI 43830855673 트리니티 엣지) 에서 1.4칸은 칼 닿는 거리의 맞음 반짝임이 눈앞 흰 네모로 보였음. 상자로 흩뿌리면 상자 크기만큼
     * 더 멀리. 3인칭은 카메라가 몸 뒤라 그대로
     */
    static final double NEAR_EYE = 2.2;

    /** count 개를 상자 (dx, dy, dz) 안에 · 속도 speed (count 0 = 한 알을 속도 (dx, dy, dz) × speed 로) — who 가 있으면 그 사람들에게만 */
    static void p(ServerLevel l, Predicate<ServerPlayer> who, ParticleOptions o, Vec3 at, int n, double dx, double dy, double dz, double speed) {
        if (o == null || n < 0 || mute > 0) return;
        double near = NEAR_EYE + (n > 0 ? Math.max(dx, Math.max(dy, dz)) * 1.5 : 0);
        for (ServerPlayer sp : l.players()) {
            if (who != null && !who.test(sp)) continue;
            if (sp.getEyePosition().distanceToSqr(at) < near * near && !mmorpg.fabric.vfx.PBridge.thirdPersonOf(sp)) continue;
            l.sendParticles(sp, o, true, true, at.x, at.y, at.z, n, dx, dy, dz, speed);
        }
    }

    /** 한 알을 속도 vel (칸/틱) 로 (portal · enchant 는 at + vel 에서 at 으로) */
    static void pv(ServerLevel l, Predicate<ServerPlayer> who, ParticleOptions o, Vec3 at, Vec3 vel) {
        p(l, who, o, at, 0, vel.x, vel.y, vel.z, 1.0);
    }

    /** n 개를 상자 안에 흩뿌림 · 사방으로 대략 dist 칸 (빨려 드는 것은 dist 칸 밖에서 들어옴 · 속도를 안 따르는 것은 dist 의 0.4 배 상자에 퍼뜨림) */
    static void spray(ServerLevel l, Predicate<ServerPlayer> who, Part P, Vec3 at, int n, double dx, double dy, double dz, double dist) {
        if (P == null || n <= 0) return;
        if (P.reach() <= 0 && !P.in()) {
            double b = dist * 0.4;
            p(l, who, P.o(), at, n, Math.max(dx, b), Math.max(dy, b), Math.max(dz, b), 0.01);
            return;
        }
        // 가우스 세 축 속도의 크기는 평균 약 1.6 배
        p(l, who, P.o(), at, n, dx, dy, dz, P.v(dist) / 1.6);
    }

    static void spray(ServerLevel l, Predicate<ServerPlayer> who, Part P, Vec3 at, int n, double d, double dist) {
        spray(l, who, P, at, n, d, d, d, dist);
    }

    /**
     * 모양의 한 점 (5판): 묶음의 스스로 빛나는 점 (밀랍 · 차원문 · 발광) — 없으면 (피) 먼지 (alt = 밝은 빛 · 크기 scale). 4판 영상 (해질녘 팬텀 버스트) 에서 먼지 고리가
     * 둘레 빛을 받아 검붉은 얼룩 네모로 보였음 — 빛나는 점은 밤 · 해질녘에도 같은 빛
     */
    private static ParticleOptions dotOf(Pal P, boolean alt, double scale) {
        return P.dot() != null ? P.dot().o() : dust(alt ? P.light() : P.main(), scale);
    }

    private static void dot(ServerLevel l, Predicate<ServerPlayer> who, Pal P, Vec3 q, boolean alt, double scale) {
        p(l, who, dotOf(P, alt, scale), q, 1, 0.02, 0.02, 0.02, 0);
    }

    /** 수평 고리 (가운데 c · 반지름 r · n 자리 · 처음 각 off) — 모양의 점 */
    private static void ring(ServerLevel l, Predicate<ServerPlayer> who, Vec3 c, double r, int n, double off, Pal P, boolean alt, double scale) {
        ParticleOptions o = dotOf(P, alt, scale);
        for (int i = 0; i < n; i++) {
            double a = off + i * Math.PI * 2 / n;
            p(l, who, o, new Vec3(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r), 1, 0.02, 0.02, 0.02, 0);
        }
    }

    // ------------------------------------------------------------ 맞음 · 터짐

    /** 맞음 (PhantomFx.hit · JobFx.hit 팬텀 아처 줄기): 몸 가운데 — 번쩍이는 짧은 불똥 · 불티 (· 피는 밝은 먼지 하나). power 1 = 보통 */
    static void hit(ServerLevel l, PhantomFx.Lib L, LivingEntity e, double power) {
        Pal P = pal(L);
        if (P == null || e == null || !go("hit", 4)) return;
        Vec3 b = Kit.bodyPoint(e);
        double pw = Math.max(0.5, Math.min(2.0, power));
        double s = (0.75 + Kit.bodyPad(e) * 0.6) * pw;
        int k = (int) Math.round(pw * 3);
        spray(l, null, ZAP, b, 3 + k, 0.15 * s, 0.7 * s);
        spray(l, null, P.spark(), b, 1 + k / 2, 0.1, 0.8 * s);
        if (P.dot() == null) p(l, null, dust(P.light(), 0.9), b, 1, 0.1 * s, 0.1 * s, 0.1 * s, 0);
    }

    /**
     * 터짐 (PhantomFx.burst · impact · boomSmall · boom): 가운데 at · 불덩이 지름 d 칸. 작으면 (1.2 아래) 불티 · 반짝임만, 보통 · 크면 두 틱에 펼쳐지는 수평 고리 (가운데 빛 →
     * 밝은 빛) · 불티 · 반짝임 · 고유 알갱이 · (크면 · 밝은 묶음만) 흰 연기 뭉치
     */
    static void burst(ServerLevel l, PhantomFx.Lib L, Vec3 at, double d, Predicate<ServerPlayer> who) {
        Pal P = pal(L);
        if (P == null || !go("burst", 4)) return;
        burst(l, P, at, d, who);
    }

    /** 섬광 (스킬이 직접 부른 PhantomFx.flash): 그림 크기 size 칸 → 지름 size × 0.6 의 터짐 (터짐과 따로 셈) */
    static void flash(ServerLevel l, PhantomFx.Lib L, Vec3 at, double size, Predicate<ServerPlayer> who) {
        Pal P = pal(L);
        if (P == null || !go("flash", 4)) return;
        burst(l, P, at, size * 0.6, who);
    }

    private static void burst(ServerLevel l, Pal P, Vec3 at, double d, Predicate<ServerPlayer> who) {
        double r = Math.max(0.3, d * 0.5);
        if (d < 1.2) {
            spray(l, who, P.spark(), at, 5, 0.08, r * 1.4);
            spray(l, who, P.glint(), at, 2, r * 0.3, r);
            p(l, who, dotOf(P, true, 0.9), at, 2, r * 0.2, r * 0.2, r * 0.2, 0);
            return;
        }
        boolean big = d >= 3.4;
        int n = big ? 20 : 12;
        double off = Kit.rand() * Math.PI * 2;
        ring(l, who, at, r * 0.55, n, off, P, false, big ? 1.6 : 1.3);
        RuneKit.later(2, () -> ring(l, who, at, r * 0.95, n, off + Math.PI / n, P, true, big ? 1.3 : 1.1));
        spray(l, who, P.spark(), at, big ? 12 : 7, r * 0.2, r * 1.2);
        spray(l, who, P.glint(), at, big ? 10 : 5, r * 0.35, r * 1.1);
        spray(l, who, P.mote(), at, big ? 6 : 3, r * 0.4, r * 0.5);
    }

    /** 불씨 (스킬이 직접 부른 PhantomFx.embers): 그림 n 개 → 불티 · 반짝임 (대략 dist 칸) */
    static void embers(ServerLevel l, PhantomFx.Lib L, Vec3 c, int n, double dist) {
        Pal P = pal(L);
        if (P == null || n <= 0 || !go("embers", 6)) return;
        spray(l, null, P.spark(), c, Math.max(2, n / 2), 0.15, dist);
        spray(l, null, P.glint(), c, Math.max(1, n / 3), 0.2, dist * 0.8);
    }

    /**
     * 2026-11-17 퍼지는 불꽃 고리 한 차례 (예전 rpg:fire_wave — 땅 둘레 반지름 r 에 불꽃이 늘어섬, 2틱 몫): 둘레 n 점에 묶음의 솟는 알갱이 (mote — 없으면 spark) 를
     * 땅 위 0.2 ~ h 높이에 · 조금 위로
     */
    static void ringRise(ServerLevel l, PhantomFx.Lib L, Vec3 c, double r, int n, double h, Predicate<ServerPlayer> who) {
        Pal P = pal(L);
        if (P == null || n <= 0 || !go("ringRise", 6)) return;
        Part m = P.mote() != null ? P.mote() : P.spark();
        if (m == null) return;
        double off = Kit.rand() * Math.PI * 2;
        for (int i = 0; i < n; i++) {
            double a = off + i * Math.PI * 2 / n;
            Vec3 p = new Vec3(c.x + Math.cos(a) * r, c.y + 0.2 + Kit.rand() * Math.max(0.1, h - 0.2), c.z + Math.sin(a) * r);
            pv(l, who, m.o(), p, new Vec3(0, 0.03 + Kit.rand() * 0.04, 0));
        }
        if (P.glint() != null) for (int i = 0; i < Math.max(1, n / 6); i++) {
            double a = Kit.rand() * Math.PI * 2;
            pv(l, who, P.glint().o(), new Vec3(c.x + Math.cos(a) * r, c.y + 0.3, c.z + Math.sin(a) * r), new Vec3(0, 0.05, 0));
        }
    }

    /**
     * 2026-11-17 날리는 알갱이 한 차례 (예전 rpg:snowfall 발생기 — 상자에서 바람 쪽으로 날리는 눈, 4틱 몫): 상자 (가운데 at · 반 너비 hw · 반 높이 hh) 안에서 묶음의
     * 솟는 알갱이 (mote — 서리 묶음은 눈송이) n 개가 vel (칸/틱) × 0.7 ~ 1.3 으로
     */
    static void drift(ServerLevel l, PhantomFx.Lib L, Vec3 at, double hw, double hh, int n, Vec3 vel, Predicate<ServerPlayer> who) {
        Pal P = pal(L);
        if (P == null || n <= 0 || !go("drift", 6)) return;
        Part m = P.mote() != null ? P.mote() : P.spark();
        if (m == null) return;
        for (int i = 0; i < n; i++) {
            Vec3 p = new Vec3(at.x + (Kit.rand() * 2 - 1) * hw, at.y + (Kit.rand() * 2 - 1) * hh, at.z + (Kit.rand() * 2 - 1) * hw);
            pv(l, who, m.o(), p, V.scale(vel, 0.7 + Kit.rand() * 0.6));
        }
    }

    /**
     * 2026-11-17 솟는 불씨 한 차례 (예전 rpg:ember 발생기 — 상자에서 위로 솟는 불씨, 4틱 몫): 상자 (가운데 at · 반 너비 hw · 높이 ±0.5) 안에서 묶음의 솟는 알갱이
     * (mote — 없으면 spark) n 개가 위로 (예전 빠르기 speed 칸/초 × 0.6 ~ 1.2 · 옆으로 ±0.35 몫)
     */
    static void rise(ServerLevel l, PhantomFx.Lib L, Vec3 at, double hw, int n, double speed, Predicate<ServerPlayer> who) {
        Pal P = pal(L);
        if (P == null || n <= 0 || !go("rise", 8)) return;
        Part m = P.mote() != null ? P.mote() : P.spark();
        if (m == null) return;
        for (int i = 0; i < n; i++) {
            Vec3 p = new Vec3(at.x + (Kit.rand() * 2 - 1) * hw, at.y + (Kit.rand() - 0.5), at.z + (Kit.rand() * 2 - 1) * hw);
            double v = Math.max(0.5, speed) * (0.6 + Kit.rand() * 0.6) / 20.0;
            pv(l, who, m.o(), p, new Vec3((Kit.rand() - 0.5) * 0.7 * v, v, (Kit.rand() - 0.5) * 0.7 * v));
        }
    }

    /**
     * 2026-11-16 예전 색 먼지 불티 한 무리 (SkillFx.sparks — 다리 PhantomFx.oldFx): 묶음의 스스로 빛나는 불티 · 반짝임 (그림판 없이 — 불티는 스킬 하나에 수백 개라 표시
     * 엔티티 대신 파티클). n 개 (예전 수의 절반쯤) · speed 칸/초 (예전 값 — 날아가는 거리 ≈ speed × 0.3)
     */
    static void sparks(ServerLevel l, PhantomFx.Lib L, Vec3 at, int n, double speed, Predicate<ServerPlayer> who) {
        Pal P = pal(L);
        if (P == null || n <= 0 || !go("sparks", 10)) return;
        double dist = Math.max(0.3, speed * 0.3);
        spray(l, who, P.spark(), at, Math.max(1, (n + 1) / 2), 0.08, dist);
        if (n >= 4) spray(l, who, P.glint(), at, Math.max(1, n / 5), 0.12, dist * 0.8);
    }

    /**
     * 2026-11-16 예전 빛줄기 조각 하나 (rpg:arrow_trail — SkillFx.beam · bolt 의 선 조각, 모드 없는 클라이언트에서 먼지 줄): 조각 (가운데 mid · 방향 dir · 반 길이 half)
     * 을 따라 묶음의 스스로 빛나는 점 (0.3칸마다 · 하나 걸러 밝은 빛)
     */
    static void trail(ServerLevel l, PhantomFx.Lib L, Vec3 mid, Vec3 dir, double half, Predicate<ServerPlayer> who) {
        Pal P = pal(L);
        if (P == null || !go("trail", 24)) return;
        double dl = V.len(dir);
        Vec3 d = dl > 1e-6 ? V.scale(dir, 1 / dl) : V.UP;
        int n = Math.max(1, Math.min(6, (int) Math.round(half * 2 / 0.3)));
        for (int i = 0; i < n; i++) {
            double t = n == 1 ? 0 : (i / (double) (n - 1) - 0.5) * 2 * half;
            dot(l, who, P, V.add(mid, d, t), i % 2 == 0, 1.0);
        }
    }

    /** 2026-11-16 예전 색 먼지 불티 하나 (rpg:arrow_spark — 손 · 칼끝의 불티): dir 쪽으로 speed 칸/초 (예전 값) */
    static void spark(ServerLevel l, PhantomFx.Lib L, Vec3 at, Vec3 dir, double speed, Predicate<ServerPlayer> who) {
        Pal P = pal(L);
        if (P == null || P.spark() == null || !go("spark1", 14)) return;
        double dl = V.len(dir);
        Vec3 d = dl > 1e-6 ? V.scale(dir, 1 / dl) : V.UP;
        Part S = P.spark();
        if (S.reach() <= 0 && !S.in()) p(l, who, S.o(), at, 1, 0.04, 0.04, 0.04, 0.01);
        else pv(l, who, S.o(), at, V.scale(d, S.v(Math.max(0.2, speed * 0.3))));
    }

    // ------------------------------------------------------------ 땅

    /** 흙먼지 (스킬이 직접 부른 PhantomFx.dust — 땅에 꽂힘 · 내려앉음): 땅 g · 그림 크기 size — 땅 고리 하나 · (밝은 묶음) 땅을 따라 밀려나는 흰 연기 뭉치 */
    static void groundPuff(ServerLevel l, PhantomFx.Lib L, Vec3 g, double size) {
        Pal P = pal(L);
        if (P == null || !go("ground", 6)) return;
        double r = Math.max(0.4, size * 0.5);
        ring(l, null, V.up(g, 0.12), r * 0.8, 10, Kit.rand() * Math.PI * 2, P, false, 1.2);
        if (P.puff() == null) return;
        int m = 5 + (int) Math.round(size);
        double off = Kit.rand() * Math.PI * 2;
        for (int i = 0; i < m; i++) {
            double a = off + i * Math.PI * 2 / m;
            Vec3 d = new Vec3(Math.cos(a), 0.08, Math.sin(a));
            pv(l, null, P.puff().o(), new Vec3(g.x + d.x * r * 0.3, g.y + 0.12, g.z + d.z * r * 0.3), V.scale(d, P.puff().v(r)));
        }
    }

    /** 땅 충격파 (PhantomFx.shock · boom · boomSmall · smash): 땅 g · 지름 size — 세 번 (2틱마다) 커지는 땅 먼지 고리 · (밝은 묶음) 땅을 따라 밀려나는 흰 연기 */
    static void shock(ServerLevel l, PhantomFx.Lib L, Vec3 g, double size, Predicate<ServerPlayer> who) {
        Pal P = pal(L);
        if (P == null || size < 0.8 || !go("shock", 3)) return;
        double R = size * 0.45;
        int per = Math.max(10, Math.min(28, (int) Math.round(R * 4.5)));
        double off = Kit.rand() * Math.PI * 2;
        for (int t = 0; t < 3; t++) {
            int tt = t;
            RuneKit.later(t * 2, () -> ring(l, who, V.up(g, 0.12), R * (0.45 + 0.275 * tt), per, off + tt * Math.PI / per, P, tt == 0, 1.4));
        }
        if (P.puff() == null) return;
        int m = Math.max(6, Math.min(12, (int) Math.round(R * 2)));
        double off2 = Kit.rand() * Math.PI * 2;
        for (int i = 0; i < m; i++) {
            double a = off2 + i * Math.PI * 2 / m;
            Vec3 d = new Vec3(Math.cos(a), 0.06, Math.sin(a));
            pv(l, who, P.puff().o(), new Vec3(g.x + d.x * R * 0.3, g.y + 0.15, g.z + d.z * R * 0.3), V.scale(d, P.puff().v(R * 0.7)));
        }
    }

    /** 땅 내려찍기 (PhantomFx.smash): 땅 g · 반지름 radius — 충격파 + 솟는 불티 · 반짝임 */
    static void smash(ServerLevel l, PhantomFx.Lib L, Vec3 g, double radius, Predicate<ServerPlayer> who) {
        Pal P = pal(L);
        if (P == null) return;
        shock(l, L, g, radius * 2.3, who);
        if (!go("smash", 3)) return;
        double r = Math.max(0.5, radius);
        spray(l, who, P.spark(), V.up(g, 0.3), 10, r * 0.3, 0.1, r * 0.3, r * 1.1);
        spray(l, who, P.glint(), V.up(g, 0.4), 6, r * 0.3, 0.2, r * 0.3, r);
    }

    // ------------------------------------------------------------ 고리 · 베기

    /**
     * 한 바퀴 베기 · 범위 고리 (JobFx.ring): 가운데 c · 반지름 r · reverse = 반시계 · hold 틱. 짧으면 (12틱 이하) 네 틱에 걸쳐 날을 따라 도는 빛 점 · 번쩍 불똥 (반반) ·
     * 날 끝에서 밖으로 (도는 쪽으로) 튀는 불티 · 끝에 반짝임 한 번, 오래 머물면 8틱마다 땅 고리 점 (빛 점 · 번쩍 불똥 번갈아 — 반 칸씩 엇갈려 도는 듯) · 고유 알갱이.
     * 2026-11-16 밀도 반 (영상 CI 43865007580 — 문라이트 서클 · 미러 블레이드: 고리마다 빛 점 56 · 불꽃놀이 18 · end_rod 8 이 1 ~ 3초 머물러 땅에 흰 반짝임이 깔렸음):
     * 빛 점의 반은 2 ~ 3틱에 꺼지는 번쩍 불똥 (electric_spark), 불티는 넷에 하나, 반짝임은 끝에 한 번
     */
    static void ring(ServerLevel l, PhantomFx.Lib L, Vec3 c, double r, boolean reverse, int hold, Predicate<ServerPlayer> who) {
        Pal P = pal(L);
        if (P == null || r < 0.4 || !go("ring", 3)) return;
        double a0 = Kit.rand() * Math.PI * 2;
        double dir = reverse ? -1 : 1;
        if (hold <= 12) {
            int per = Math.max(4, Math.min(9, (int) Math.round(r * 1.8)));
            for (int t = 0; t < 4; t++) {
                int tt = t;
                RuneKit.later(t, () -> {
                    for (int i = 0; i < per; i++) {
                        double a = a0 + dir * (tt + (i + 0.5) / per) * Math.PI / 2;
                        Vec3 q = new Vec3(c.x + Math.cos(a) * r, c.y + 0.12, c.z + Math.sin(a) * r);
                        if (i % 2 == 0) {
                            boolean hi = i % 4 == 0;
                            dot(l, who, P, q, hi, hi ? 0.8 : 1.0);
                        } else p(l, who, ZAP.o(), q, 1, 0.04, 0.03, 0.04, 0.02);
                        if (i == per - 1) p(l, who, ZAP.o(), q, 2, 0.08, 0.05, 0.08, 0.05);
                        if (i % 4 == 1 && P.spark() != null) {
                            Vec3 out = new Vec3(Math.cos(a), 0.2, Math.sin(a));
                            Vec3 tan = new Vec3(-Math.sin(a) * dir, 0, Math.cos(a) * dir);
                            pv(l, who, P.spark().o(), q, V.scale(V.unit(V.add(out, tan)), P.spark().v(0.9)));
                        }
                    }
                    if (tt == 3) {
                        double e = a0 + dir * 4 * Math.PI / 2;
                        spray(l, who, P.glint(), new Vec3(c.x + Math.cos(e) * r, c.y + 0.2, c.z + Math.sin(e) * r), 2, 0.1, 0.4);
                    }
                });
            }
            return;
        }
        int passes = Math.max(1, Math.min(7, hold / 8 + 1));
        int per = Math.max(6, Math.min(20, (int) Math.round(r * 2.6)));
        for (int k = 0; k < passes; k++) {
            int kk = k;
            RuneKit.later(k * 8, () -> {
                for (int i = 0; i < per; i++) {
                    double a = a0 + dir * ((i + (kk % 2) * 0.5) * Math.PI * 2 / per + kk * 0.08);
                    Vec3 q = new Vec3(c.x + Math.cos(a) * r, c.y + 0.1, c.z + Math.sin(a) * r);
                    if ((i + kk) % 2 == 0) dot(l, who, P, q, i % 4 == 1, 1.1);
                    else p(l, who, ZAP.o(), q, 1, 0.04, 0.03, 0.04, 0.02);
                }
                if (kk % 2 == 0) spray(l, who, P.mote(), V.up(c, 0.25), 1, r * 0.5, 0.15, r * 0.5, 0.6);
            });
        }
    }

    /**
     * 눈앞 큰 베기 (JobFx.slash): 판 가운데 at · 보는 쪽 look · 기울기 tilt (eyeSlash 와 같은 뜻 — 불룩한 날 = 화면 아래를 tilt 도 반시계) · 가로 반 칸 size. 세 틱에 걸쳐
     * 호를 따라 먼지 (가운데 · 밝은 빛) · 앞서가는 날 끝 불티 · 끝에 반짝임 — 몸과 같이 움직임. 주인 1인칭에는 눈앞 먼지 대신 작은 불티만
     */
    static void slash(ServerPlayer sp, PhantomFx.Lib L, Vec3 at, Vec3 look, double tilt, double size) {
        slash(sp, L, at, look, tilt, size, null);
    }

    /**
     * 같은 것 — 3인칭 · 다른 사람의 호는 반달 moon 을 따라 (2026-11-16 앞을 보는 반달 — null 이면 예전처럼 눈앞 화면의 호). 주인 1인칭의 불똥은 늘 눈앞 화면의 호 (눈앞 베기)
     */
    static void slash(ServerPlayer sp, PhantomFx.Lib L, Vec3 at, Vec3 look, double tilt, double size, PhantomFx.Moon moon) {
        Pal P = pal(L);
        if (P == null || sp == null || !go("slash", 3)) return;
        ServerLevel l = sp.level();
        Vec3 up = JobFx.screenUp(look);
        Vec3 right = V.unit(V.cross(look, up));
        double th = Math.toRadians(tilt);
        Vec3 e1 = V.add(V.scale(right, Math.cos(th)), V.scale(up, Math.sin(th))); // 휘두르는 쪽 (tilt 0 = 왼쪽 → 오른쪽)
        Vec3 e2 = V.add(V.scale(right, Math.sin(th)), V.scale(up, -Math.cos(th))); // 불룩한 쪽 (tilt 0 = 아래)
        double hw = size * 0.85, hh = size * 0.5;
        Vec3 vel = RuneKit.bodyVel(sp);
        Predicate<ServerPlayer> others = PhantomFx.hide1p(sp), own = PhantomFx.only1p(sp);
        int per = Math.max(4, Math.min(9, (int) Math.round(size * 4)));
        for (int t = 0; t < 3; t++) {
            int tt = t;
            RuneKit.later(t, () -> {
                Vec3 base = V.add(at, vel, tt / 20.0);
                Vec3 drift = V.scale(vel, tt / 20.0);
                for (int i = 0; i < per; i++) {
                    double s = (tt * per + i + 0.5) / (3.0 * per);
                    double ph = -Math.PI / 2 + Math.PI * s;
                    Vec3 qEye = V.add(V.add(base, e1, hw * Math.sin(ph)), e2, hh * (Math.cos(ph) - 0.35));
                    // 반달: 바깥 날 (칼빛의 흰 줄) 을 따라 — 그림의 휘두르는 차례와 같은 쪽
                    Vec3 q = moon != null ? V.add(moon.at(s, -0.04), drift) : qEye;
                    // 4판: 먼지는 작게 (크면 1 ~ 2초 머물러 칠한 베기가 사라진 뒤 하늘에 부스러기 초승달로 남았음 — 블러드 클레이브) · 날을 따라 짧은 번쩍 불똥
                    // 5판: 빛나는 점은 10 ~ 40틱 머물러 호가 남으므로 피 (먼지) 만 · 나머지는 번쩍 불똥만
                    if (i % 2 == 0 && P.dot() == null) p(l, others, dust(P.main(), 0.8), q, 1, 0.02, 0.02, 0.02, 0);
                    else p(l, others, ZAP.o(), q, 1, 0.03, 0.03, 0.03, 0.02);
                    if (i == per - 1 && P.spark() != null) {
                        Vec3 tanEye = V.unit(V.add(V.scale(e1, Math.cos(ph)), V.scale(e2, -Math.sin(ph) * hh / hw)));
                        Vec3 tan = moon != null ? moon.tangent(s) : tanEye;
                        for (int k = 0; k < 2; k++) {
                            Vec3 jit = new Vec3((Kit.rand() - 0.5) * 0.6, (Kit.rand() - 0.3) * 0.6, (Kit.rand() - 0.5) * 0.6);
                            pv(l, others, P.spark().o(), q, V.scale(V.unit(V.add(tan, jit)), P.spark().v(0.8)));
                            pv(l, own, P.spark().o(), qEye, V.scale(V.unit(V.add(tanEye, jit)), P.spark().v(0.8) * 0.6));
                        }
                    }
                }
                if (tt == 2) {
                    Vec3 tip = moon != null ? V.add(moon.at(1, 0), drift) : V.add(V.add(base, e1, hw), e2, -hh * 0.35);
                    spray(l, others, P.glint(), tip, 3, 0.1, 0.5);
                }
            });
        }
    }

    // ------------------------------------------------------------ 2026-11-16 날아가는 것의 꼬리 · 광선 (사용자 위르드식 — 스킬마다 다듬기)

    /**
     * 날아가는 것의 꼬리 (JobFx bolt · arrow · wave · bigWave): from → to 를 ticks 틱 동안 머리를 따라 2틱마다 빛 점 (남는 꼬리 — 피 묶음은 작은 먼지) · 번쩍 불똥 ·
     * 4틱마다 뒤로 튀는 불티. 40틱 넘게는 줄임 (점이 너무 많아지지 않게)
     */
    static void trail(ServerLevel l, PhantomFx.Lib L, Vec3 from, Vec3 to, int ticks, double size, Predicate<ServerPlayer> who) {
        Pal P = pal(L);
        if (P == null || !go("trail", 6)) return;
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        if (len < 0.6) return;
        Vec3 u = V.scale(d, 1 / len);
        int T = Math.max(2, Math.min(40, ticks));
        double sc = Math.max(0.7, Math.min(1.2, 0.7 + size * 0.25));
        for (int t = 0; t <= T; t += 2) {
            int tt = t;
            RuneKit.later(t, () -> {
                Vec3 h = V.add(from, d, Math.min(1, tt / (double) T));
                dot(l, who, P, h, tt % 4 == 0, sc);
                p(l, who, ZAP.o(), h, 1, 0.05, 0.05, 0.05, 0.02);
                if (tt % 4 == 2 && P.spark() != null) {
                    Vec3 j = new Vec3((Kit.rand() - 0.5) * 0.7, (Kit.rand() - 0.3) * 0.7, (Kit.rand() - 0.5) * 0.7);
                    pv(l, who, P.spark().o(), h, V.scale(V.unit(V.add(V.scale(u, -1), j)), P.spark().v(0.6)));
                }
            });
        }
    }

    /** 광선 (JobFx.beam): from → to 를 따라 0.7칸마다 빛 점 · 1.4칸마다 번쩍 불똥 · 끝에 반짝임 (한 번에) */
    static void beam(ServerLevel l, PhantomFx.Lib L, Vec3 from, Vec3 to, Predicate<ServerPlayer> who) {
        Pal P = pal(L);
        if (P == null || !go("beam", 4)) return;
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        if (len < 0.6) return;
        int n = Math.max(2, Math.min(40, (int) Math.round(len / 0.7)));
        for (int i = 0; i <= n; i++) {
            Vec3 q = V.add(from, d, i / (double) n);
            dot(l, who, P, q, i % 3 == 0, 0.9);
            if (i % 2 == 1) p(l, who, ZAP.o(), q, 1, 0.06, 0.06, 0.06, 0.03);
        }
        spray(l, who, P.glint(), to, 3, 0.15, 0.6);
        spray(l, who, P.spark(), to, 4, 0.1, 0.9);
    }

    // ------------------------------------------------------------ 모으기 · 반짝임 · 문

    /** 힘 모으기 한 걸음 (JobFx.chargeLib — 2틱마다): 모으는 자리 p · 차오름 q (0 ~ 1) · 크기 size — 둘레에서 빨려 드는 묶음 알갱이 셋 · 돌며 줄어드는 먼지 고리 */
    static void chargeTick(ServerLevel l, PhantomFx.Lib L, Vec3 p, double q, double size, Predicate<ServerPlayer> who) {
        Pal P = pal(L);
        if (P == null || P.pull() == null || !go("charge", 4)) return;
        double R = 1.5 - q * 0.6;
        for (int i = 0; i < 3; i++) {
            Vec3 r = V.unit(new Vec3(Kit.rand() - 0.5, (Kit.rand() - 0.4) * 0.8, Kit.rand() - 0.5));
            if (P.pull().in()) pv(l, who, P.pull().o(), p, V.scale(r, R));
            else pv(l, who, P.pull().o(), V.add(p, r, R), V.scale(r, -P.pull().v(R)));
        }
        double rr = Math.max(0.25, size * (1.0 - q * 0.7));
        double off = q * Math.PI * 3;
        for (int i = 0; i < 6; i++) {
            double a = off + i * Math.PI / 3;
            dot(l, who, P, new Vec3(p.x + Math.cos(a) * rr, p.y + Math.sin(a * 2) * 0.08, p.z + Math.sin(a) * rr), i % 2 == 1, 0.9 + q * 0.5);
        }
    }

    /**
     * 2026-11-16 둘레에서 가운데로 빨려 듦 (워로드 마지막 휘두름 — 예전 색 먼지 불티 대신): 가운데 c 둘레 R 칸 (땅 가까이 수평) 에서 n 개가 가운데로. 묶음의 pull
     * (빨려 드는 것은 가운데에서 뿌림 · 아닌 것은 바깥에서 가운데 쪽 빠르기)
     */
    static void pull(ServerLevel l, PhantomFx.Lib L, Vec3 c, double R, int n, Predicate<ServerPlayer> who) {
        Pal P = pal(L);
        if (P == null || P.pull() == null || !go("pull", 4)) return;
        for (int i = 0; i < n; i++) {
            double a = Kit.rand() * Math.PI * 2;
            Vec3 r = new Vec3(Math.cos(a), (Kit.rand() - 0.3) * 0.25, Math.sin(a));
            if (P.pull().in()) pv(l, who, P.pull().o(), c, V.scale(r, R));
            else pv(l, who, P.pull().o(), V.add(c, r, R), V.scale(r, -P.pull().v(R)));
        }
    }

    /**
     * 2026-11-16 눈보라 한 줌 (예전 rpg:snowfall — 모드 없는 클라이언트에서 작은 알갱이 수백이 회색 먼지로 바뀌어 하늘에 잿빛 점 구름 · 핌불윈터 먼지 3830): at 둘레 spread 칸에
     * n 개의 눈송이 (바닐라 snowflake — 천천히 떨어짐)
     */
    static void snow(ServerLevel l, Vec3 at, int n, double spread, Predicate<ServerPlayer> who) {
        if (!ON || mute > 0 || !go("snow", 6)) return;
        p(l, who, ParticleTypes.SNOWFLAKE, at, n, spread, spread * 0.6, spread, 0.02);
    }

    /**
     * 2026-11-16 원소 알갱이 (엘리멘탈 블레이드 칼날 빛 — 예전 색 먼지 rpg:arrow_spark 대신 원소마다 스스로 빛나는 바닐라): 불 = 불꽃 · 물 = 발광 물빛 · 전기 = 번쩍 불똥 ·
     * 얼음 = 눈송이 · 바위 = 밀랍 금빛 점. n 개 · 퍼짐 spread 칸
     */
    static void elementMote(ServerLevel l, String el, Vec3 at, int n, double spread, Predicate<ServerPlayer> who) {
        if (!ON || mute > 0 || !go("emote", 6)) return;
        ParticleOptions o = switch (el == null ? "" : el) {
            case "fire" -> ParticleTypes.SMALL_FLAME;
            case "water" -> ParticleTypes.GLOW;
            case "thunder" -> ParticleTypes.ELECTRIC_SPARK;
            case "ice" -> ParticleTypes.SNOWFLAKE;
            default -> ParticleTypes.WAX_ON;
        };
        p(l, who, o, at, n, spread, spread, spread, "fire".equals(el) ? 0.02 : 0.01);
    }

    /** 힘 모으기 끝 (번쩍): 작은 터짐 · 반짝임 */
    static void chargeEnd(ServerLevel l, PhantomFx.Lib L, Vec3 p, double size, Predicate<ServerPlayer> who) {
        Pal P = pal(L);
        if (P == null) return;
        burst(l, L, p, Math.min(1.1, size * 1.6), who);
        spray(l, who, P.glint(), p, 4, 0.15, 0.8);
    }

    /** 칼끝 반짝임 (PhantomFx.glint): 반짝임 둘 · 밝은 먼지 */
    static void glint(ServerLevel l, PhantomFx.Lib L, Vec3 at, double size, Predicate<ServerPlayer> who) {
        Pal P = pal(L);
        if (P == null || !go("glint", 4)) return;
        spray(l, who, P.glint(), at, 2, 0.05, 0.25);
        dot(l, who, P, at, true, Math.max(0.6, Math.min(1.1, size * 2)));
    }

    /** 금빛 문 (PhantomFx.gate): 가운데 c · 앞 f · 테 반지름 r · life 틱 — 3틱마다 테에 먼지 · 고유 알갱이, 6틱마다 문 앞 반짝임 */
    static void gate(ServerLevel l, PhantomFx.Lib L, Vec3 c, Vec3 f, double r, int life) {
        Pal P = pal(L);
        if (P == null || !go("gate", 6)) return;
        Vec3 fu = V.len(f) < 1e-6 ? new Vec3(0, 0, 1) : V.unit(f);
        Vec3 ax = V.unit(V.cross(fu, Math.abs(fu.y) > 0.9 ? new Vec3(1, 0, 0) : V.UP));
        Vec3 ay = V.unit(V.cross(ax, fu));
        for (int t = 0; t < life; t += 3) {
            int tt = t;
            RuneKit.later(t, () -> {
                for (int i = 0; i < 3; i++) {
                    double a = Kit.rand() * Math.PI * 2;
                    Vec3 q = V.add(V.add(c, ax, Math.cos(a) * r), ay, Math.sin(a) * r);
                    dot(l, null, P, q, i == 0, 1.0);
                    if (i == 0) spray(l, null, P.mote(), q, 1, 0.05, 0.1);
                }
                if (tt % 6 == 0) spray(l, null, P.glint(), V.add(c, fu, 0.1), 1, r * 0.4, 0.3);
            });
        }
    }
}
