package mmorpg.core;

/**
 * 2026-12-26 실버 단위 (사용자 "실버 단위를 1만 단위로 올리거임 초반 말고 중반부터 그정도로 올리거고 그만큼 실버를 사용하게 할거임 레비아탄 제조시 30만 실버 소모
 * 라든지" · "장비 제작에 필요한 재료랑 실버를 늘려"): 실버가 오가는 값 (몬스터 · 보스 · 퀘스트가 주는 실버, 상점 · 제작 값, 전리품 파는 값) 을 그 레벨의 배율만큼.
 * 배율 = points 사이를 로그로 이음 (첫 점 아래는 첫 점 값, 끝 점 위는 끝 점 값) — 20렙 ×1 · 25렙 ×10 · 30렙 ×50 · 40렙 ×230 · 50렙 ×586 · 60렙 ×1,100.
 * 장비 제작 (무기 컨셉 · 예전 제작법 · 장신구) 은 실버 × craftSilver · 재료 × craftMats 를 더 곱함 (레바테인 256 × 586 × 2 ≈ 30만).
 * <ul>
 * <li>규칙을 읽을 때 바꾸는 것 ({@link Rules} applySilverScale): 몬스터 실버 · 전리품 파는 값 · 보스 실버 · 상점 기본 값 · 제작법 · 장신구 비용</li>
 * <li>서버가 곱하는 것: 들어 있는 퀘스트의 실버 보상 (Quest.normalizeBuiltin — 그 퀘스트의 레벨, 골드는 곱하기 전 실버로 셈)</li>
 * <li>그대로: 골드 · 창고 · 스탯 초기화 · 캐릭터 칸 · 전직 바꾸기 · 운영자 NPC 퀘스트</li>
 * </ul>
 * 서버 게임 시험은 끔 (레벨 계수와 같이 — mmorpg.levelScale=off: 설계 숫자로 봄). 규칙 SILVER_SCALE (자바 전용 rules_more — 대조 시험에는 없어 ×1).
 */
public final class SilverScale {
    private SilverScale() {}

    private static final Obj CFG = Rules.get().root().objOrNull("SILVER_SCALE");
    private static final double[][] POINTS = SilverCurve.points(CFG == null ? null : CFG.listOrNull("points"));

    /** 배율을 쓰는지 */
    public static final boolean ON = POINTS.length > 0 && !Rules.levelScaleOff();

    /** 레벨 level 의 배율 (쓰지 않으면 1) */
    public static double of(double level) {
        return ON ? SilverCurve.curve(POINTS, level) : 1;
    }

    /** 장비 제작 실버의 덤 배율 (쓰지 않으면 1) */
    public static double craftSilver() {
        return ON ? Math.max(0, CFG.numOr("craftSilver", 1)) : 1;
    }

    /** 장비 제작 재료의 배율 (쓰지 않으면 1) */
    public static double craftMats() {
        return ON ? Math.max(0, CFG.numOr("craftMats", 1)) : 1;
    }

    /** 기본 실버 base 를 그 레벨 단위로 (둥글게 — {@link #round}) */
    public static long amount(double base, double level) {
        return round(base * of(level));
    }

    /** 실버 숫자를 둥글게 ({@link SilverCurve#round}) */
    public static long round(double v) {
        return SilverCurve.round(v);
    }

    /** 제작 재료 수 × craftMats (올림 — 0 은 0) */
    public static int mats(double count) {
        return count <= 0 ? 0 : (int) Math.ceil(count * craftMats() - 1e-9);
    }
}
