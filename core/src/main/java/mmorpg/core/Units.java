package mmorpg.core;

import java.util.Locale;

/**
 * 2026-12-23 보이는 숫자의 단위 (사용자 "종결 무기인데 공격력 53.2는 좀 아니라고 생각하긴 해 그냥 1XXXX 이렇게 해도 됨" · 카드 "내 체력까지 전부 ×250"):
 * 공격력 · 깡 공격력 · 피해 숫자 · 체력 (몹 · 보스 · 나) · 회복 · 보호막을 보일 때만 × {@link #HP}. 속의 셈 (피해 · 체력 · 회복) 은 그대로라 세기는 바뀌지 않음
 * (레바테인 +10 공격력 53.2 → 13,300 · 60렙 최대 체력 170 → 42,500).
 *
 * <p>규칙 UNITS.hp (자바 전용 rules_more — 대조 시험의 애드온 규칙에는 없어 1: 그때는 모든 글자가 예전 그대로).
 */
public final class Units {
    private Units() {}

    private static final Obj CFG = Rules.get().root().objOrNull("UNITS");

    /** 보이는 숫자 = 속 값 × HP (대조 시험 · 규칙이 없으면 1) — 레벨 단위 (BY_LEVEL) 면 가장 높은 레벨 (TO) 의 배율 */
    public static final double HP = CFG == null ? 1 : Math.max(1, CFG.numOr("hp", 1));

    /**
     * 2026-12-24 레벨에 따라 커지는 단위 (사용자 "초반 체력하고 공격력이 너무 높음, 수치를 다시 내리는데 초반은 옛날만큼 후반은 크게 늘어나도 됨" · 카드
     * "레벨 따라 커짐"): 배율 = HP^((L − FROM) / (TO − FROM)) — 1렙 ×1 · 10렙 ×2.3 · 20렙 ×5.9 · 30렙 ×15 · 40렙 ×38 · 50렙 ×98 · 60렙 ×250.
     * 누구의 레벨인가: 내 체력 · 공격력 · 내가 받은 피해 · 회복은 내 레벨, 몬스터 · 보스 (소품) 의 체력 · 그것이 받은 피해는 그 몬스터 레벨, 무기 · 갑옷 · 룬 설명은
     * 그 아이템 레벨 (룬은 가진 사람 레벨). 부르는 쪽이 {@link #at(int, java.util.function.Supplier)} 로 레벨을 정함 — 정하지 않았으면 TO
     */
    public static final boolean BY_LEVEL = CFG != null && CFG.truthy("byLevel");
    /**
     * 2026-12-24 글자 모양만 (UNITS.format — 사용자 "레벨별 체력 계수를 늘리고 무기를 레벨이 오를수록 더 공격력을" → 속의 값이 커짐: {@link LevelScale}):
     * 배율 없이 100 이상은 반올림 정수 · 세 자리 쉼표, 100 아래는 소수 첫째 자리. 깡 공격력 · 깡 체력 (아이템 · 스탯 트리에 적힌 레벨 계수 전 값) 만
     * {@link #flat} 으로 그 레벨의 계수를 곱해 보임
     */
    public static final boolean FORMAT = CFG != null && CFG.truthy("format");
    public static final int FROM = CFG == null ? 1 : (int) CFG.numOr("fromLevel", 1);
    public static final int TO = CFG == null ? 60 : (int) CFG.numOr("toLevel", 60);

    /** 지금 숫자를 그리는 레벨 (at 안 — 없으면 TO) */
    private static final ThreadLocal<int[]> LEVEL = new ThreadLocal<>();

    /** 단위를 쓰는지 (1 이 아님) */
    public static boolean on() {
        return HP != 1 || FORMAT;
    }

    /** 2026-12-24 깡 공격력 · 깡 체력의 보이는 값 (적힌 값 × 지금 정한 레벨의 계수 — {@link LevelScale}, 정하지 않았으면 to 레벨) */
    public static double flat(double v) {
        return Double.isFinite(v) ? v * LevelScale.of(level()) : v;
    }

    /** 깡 공격력 · 깡 체력의 보이는 글자 ({@link #flat} 을 {@link #text(double, String)} 로) */
    public static String flatText(double v, String old) {
        return text(flat(v), old);
    }

    /** 레벨 level 의 배율 (단위를 안 쓰면 1, 레벨 단위가 아니면 HP) */
    public static double mult(int level) {
        if (!on()) return 1;
        if (!BY_LEVEL) return HP;
        int l = Math.max(FROM, Math.min(TO, level));
        return Math.pow(HP, (l - FROM) / (double) Math.max(1, TO - FROM));
    }

    /** 지금 배율 (at 으로 정한 레벨 — 없으면 TO) */
    public static double mult() {
        int[] l = LEVEL.get();
        return mult(l == null ? TO : l[0]);
    }

    /** 지금 정한 레벨 (없으면 {@link #viewer} — 기본 TO) */
    public static int level() {
        int[] l = LEVEL.get();
        return l == null ? viewer.getAsInt() : l[0];
    }

    /** 2026-12-24 정하지 않았을 때의 레벨 (모드 클라이언트 = 내 최고 레벨 — 서버는 부르는 쪽이 at 으로) */
    public static volatile java.util.function.IntSupplier viewer = () -> TO;

    /** 레벨 level 로 숫자를 그림 (안에서 부르는 hp · round · text 가 이 레벨 — 겹쳐 부르면 안쪽이 이김) */
    public static <T> T at(int level, java.util.function.Supplier<T> f) {
        int[] prev = LEVEL.get();
        LEVEL.set(new int[] {level});
        try {
            return f.get();
        } finally {
            if (prev == null) LEVEL.remove();
            else LEVEL.set(prev);
        }
    }

    /** 보이는 값 (속 값 × 지금 배율) */
    public static double hp(double v) {
        return Double.isFinite(v) ? v * mult() : v;
    }

    /** 보이는 정수 (반올림) */
    public static long round(double v) {
        return Double.isFinite(v) ? Math.round(v * mult()) : 0;
    }

    /**
     * 보이는 글자 — 100 이상은 반올림 정수 · 세 자리마다 쉼표 (13,300), 100 아래는 소수 첫째 자리까지 (2.5 — 초반 작은 숫자는 옛 글자처럼). 단위가 없으면 old
     */
    public static String text(double v, String old) {
        if (!on()) return old;
        double s = hp(v);
        if (!Double.isFinite(s)) return old;
        if ((BY_LEVEL || FORMAT) && Math.abs(s) < 100) return Js.str(Js.round(s * 10) / 10);
        return group(Math.round(s));
    }

    /** 레벨 level 의 보이는 글자 */
    public static String text(double v, String old, int level) {
        return at(level, () -> text(v, old));
    }

    /** 보이는 글자 — 단위가 없으면 소수 첫째 자리까지 (Js.str — 53.2) */
    public static String text(double v) {
        return text(v, Js.str(Js.round(v * 10) / 10));
    }

    /** 세 자리마다 쉼표 (−1,250 · 13,300) */
    public static String group(long n) {
        return String.format(Locale.ROOT, "%,d", n);
    }
}
