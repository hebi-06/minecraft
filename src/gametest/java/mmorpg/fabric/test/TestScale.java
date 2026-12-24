package mmorpg.fabric.test;

import mmorpg.core.LevelScale;
import mmorpg.fabric.boss.Bosses;

/**
 * 2026-12-24 레벨 계수 (core LevelScale — 사용자 "레벨별 체력 계수를 늘리고 …"): 보스 · 소품 체력은 규칙의 설계 값 × 보스 레벨의 계수 (Rules.applyLevelScale — 소수 첫째 자리).
 * 시험에 적힌 설계 값을 지금 값으로
 */
final class TestScale {
    private TestScale() {}

    /** 보스 레벨의 계수 */
    static double g(Bosses.Enc enc) {
        return enc == null ? 1 : LevelScale.of(enc.def.numOr("level", 1));
    }

    /** 설계 체력 → 그 보스의 지금 체력 (float — 엔티티 체력과 같게) */
    static float hp(Bosses.Enc enc, double design) {
        return (float) (Math.round(design * g(enc) * 10) / 10.0);
    }
}
