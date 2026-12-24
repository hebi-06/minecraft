package mmorpg.core;

/**
 * 2026-12-24 레벨 계수 (사용자 "레벨별 체력 계수를 늘리고 무기를 레벨이 오를수록 더 공격력을 주면 됨" · 카드 "무기 레벨 따라"):
 * 보이는 숫자만 키우던 단위 ({@link Units} 레벨 단위) 를 없애고 속의 값을 그대로 키움. 계수 = top^((L − from) / (to − from)) — 1렙 ×1 · 10렙 ×2.3 ·
 * 20렙 ×5.9 · 30렙 ×15 · 40렙 ×38 · 50렙 ×98 · 60렙 ×250 (from 아래 ×1, to 위 ×top).
 * <ul>
 * <li>내 최대 체력 = 예전 식 × 계수 (내 최고 레벨) — 레벨별 체력 계수</li>
 * <li>무기 공격력 = 예전 식 × 계수 (그 무기의 레벨) — 평타 (물리 · 마법) 가 무기 레벨을 따름</li>
 * <li>룬 · 직업 스킬 · 아티팩트의 레벨 기본값 = 예전 값 × 계수 (내 최고 레벨), 깡 공격력 · 깡 체력도 내 최고 레벨</li>
 * <li>몬스터 · 보스 (소품 · 부위 · 게이지) 의 체력, 몬스터 · 보스 공격 = 예전 값 × 계수 (그 레벨) — {@link Rules} 가 읽을 때 바꿈 (보스 공격은 서버
 *     BossKit.bossHit)</li>
 * <li>원인 없는 피해 (떨어짐 · 불 · 용암 · 독 · 시듦 …) = 바닐라 값 × 계수 (맞는 사람의 레벨) — 예전처럼 체력의 같은 몫</li>
 * </ul>
 * 규칙 LEVEL_SCALE (자바 전용 rules_more — 대조 시험의 애드온 규칙에는 없어 늘 ×1).
 */
public final class LevelScale {
    private LevelScale() {}

    private static final Obj CFG = Rules.get().root().objOrNull("LEVEL_SCALE");

    /** 60렙 (to) 의 계수 (규칙이 없으면 1) */
    public static final double TOP = CFG == null ? 1 : Math.max(1, CFG.numOr("top", 1));
    public static final int FROM = CFG == null ? 1 : (int) CFG.numOr("fromLevel", 1);
    public static final int TO = CFG == null ? 60 : (int) CFG.numOr("toLevel", 60);
    /** 계수를 쓰는지 */
    public static final boolean ON = TOP > 1 && !Rules.levelScaleOff();

    /** 레벨 level 의 계수 (쓰지 않으면 1) */
    public static double of(double level) {
        if (!ON || Double.isNaN(level)) return 1;
        double l = Math.max(FROM, Math.min(TO, level));
        return Math.pow(TOP, (l - FROM) / Math.max(1, TO - FROM));
    }
}
