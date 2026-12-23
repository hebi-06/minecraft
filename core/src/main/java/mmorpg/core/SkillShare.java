package mmorpg.core;

/**
 * 2026-12-24 직업 스킬 : 룬 몫 (사용자 피드백 "룬 너프" · "룬을 비중을 내리고 직업 스킬의 비중을 늘리기" · 카드 "직업 6 : 룬 4" — 보스 처치 시간은 그대로):
 * 직업 위력 × {@link #JOB} (fabric JobSystem.power) · 룬 위력 × {@link #RUNE} (fabric RuneCast.power · 툴팁 RuneTip). 회복 · 보호막은 최대 체력 비례라 그대로,
 * 공통 스킬 (스탯 트리) · 무기 능력은 배율 없는 위력 (basePower). 값은 균형 측정 (RpgBalanceProbe — CI 51441783514: 직업 몫 20 ~ 60렙 합 44%) 에서 6 : 4 이 되고
 * 합이 같게 (rules_more SKILL_SHARE).
 */
public final class SkillShare {
    private SkillShare() {}

    private static final Obj CFG = Rules.get().root().objOrNull("SKILL_SHARE");

    /** 직업 스킬 피해 배율 */
    public static final double JOB = CFG == null ? 1 : CFG.numOr("job", 1);
    /** 룬 피해 배율 */
    public static final double RUNE = CFG == null ? 1 : CFG.numOr("rune", 1);
}
