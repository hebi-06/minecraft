package mmorpg.core;

/**
 * 2026-12-28 스킬 피해의 바탕 = 공격력 · 마력 (사용자 "룬 스킬 설명란을 이런식으로 하고 싶음 … 피해량: 95%×연타 수 + 마무리" · 카드 "딜 계산도 평타 기준으로" →
 * "아니다 공격력•마력 기준으로 하자 거기에 치명타는 부수적인걸로 공격력•마력 현재 기준 100%에서 조절해서 룬 딜 표시하는걸로 돌파하면 높아지고"):
 * 룬 · 직업 스킬의 위력 P = 바탕 (장착한 무기의 공격력 · 마력 — 총 스펙의 그 숫자에서 스탯 트리 % 를 뺀 것, fabric CombatPowers.skillBase) × 맞춤 값.
 * 맞춤 값 = 예전 위력 (룬 = 레벨 비례 · 직업 = 직업 계수 스탯) ÷ 바탕 을 60렙 기준 빌드에서 잰 것 (RpgEndgameBalanceProbe 의 [skill-base] 줄) — 그래서
 * 기준 빌드의 딜은 예전 그대로, 무기 · 강화 · 깡 공격력이 오르면 룬 · 직업 스킬도 같이 오름. 스탯 트리 공격력 · 마력 % 는 예전처럼 맞을 때 곱함.
 * 설명의 피해량 % = 맞춤 값 × 배율 × 피해 배율 (유틸 · 시간 보정 · 돌파 계수 · 강화) × 100 — 공격력 · 마력 100% 기준 (치명타는 따로).
 * 무기를 장착하지 않았거나 요구 조건이 모자라면 예전 위력 (맨손 — 레벨 비례). 값: rules_more.json SKILL_BASE (없으면 꺼짐 — 대조 시험 · 예전 그대로).
 */
public final class SkillBase {
    private SkillBase() {}

    private static final Obj CFG = Rules.get().root().objOrNull("SKILL_BASE");

    /** 켜졌는지 (맞춤 값이 들어간 뒤) */
    public static boolean enabled() {
        return CFG != null && CFG.truthy("enabled");
    }

    /**
     * 2026-12-28 0.51.9 피해도 이 바탕으로 낼지 (rules_more.json SKILL_BASE.damage — 기본 꺼짐). 0.51.8 은 피해까지 바탕 × 맞춤 값이었는데, 맞춤 값을 60렙
     * 최종 무기 (레바테인) 에서 재서 보통 장비로는 룬 · 직업 스킬이 예전의 20 ~ 60% 로 떨어졌음 (레벨별 잼 [balance-job]) → 사용자 "딜만 같으면 됐음
     * 밸런스만 맞으면 됨": 피해는 예전 위력 그대로, 설명의 % 만 그 사람의 지금 공격력 · 마력 기준 (보는 사람의 맞춤 값 = 예전 위력 ÷ 바탕 — fabric 이 넘김)
     */
    public static boolean damage() {
        return CFG != null && CFG.truthy("damage");
    }

    /** 룬 맞춤 값 (직업마다 — 마력 무기의 마력은 물리 공격력보다 훨씬 커서 한 값이면 매지션 룬이 2.5배, 직업이 없으면 default) */
    public static double rune(String jobId) {
        if (CFG == null) return 1;
        Obj runes = CFG.objOrNull("runes");
        double def = CFG.numOr("runeDefault", 1);
        return runes == null || jobId == null || jobId.isEmpty() ? def : runes.numOr(jobId, def);
    }

    /** 직업을 모를 때의 룬 맞춤 값 (설명 — 보는 사람이 없을 때) */
    public static double rune() {
        return rune(null);
    }

    /** 직업 스킬 맞춤 값 (직업마다 — 기준 빌드의 직업 스킬 딜이 예전 그대로) */
    public static double job(String jobId) {
        if (CFG == null || jobId == null) return 1;
        Obj jobs = CFG.objOrNull("jobs");
        return jobs == null ? CFG.numOr("jobDefault", 1) : jobs.numOr(jobId, CFG.numOr("jobDefault", 1));
    }

    /** 배율 m (위력 P 의 몇 배) → 설명의 % (공격력 · 마력 100% 기준 — 둥글게) */
    public static long pct(double k, double m) {
        return Math.round(k * m * 100);
    }
}
