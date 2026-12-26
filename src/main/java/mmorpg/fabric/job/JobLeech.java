package mmorpg.fabric.job;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.Tasks;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2026-12-26 직업 흡혈 한 길 (사용자 "일반 모피흡 있는 애들 모피흡 비중을 맞추자 이거 너무 피흡이 잘됨 특히 워록" · "모피흡 비중을 낮춰"): 준 피해에 비례하는 직업 흡혈
 * 모두 — 워록 블러드 체인 · 피의 창세록, 다크 나이트 헬하임 아머, 팔라딘 크루세이드, 사제 홀리 스티그마 (때린 아군), 블러드 나이트 피의 갈증, 사신 줄기 혼, 타이런트 킹스
 * 그립 — 를 여기로: 준 피해 × 비율을 회복하되 1초 (20틱) 칸마다 최대 체력 × 상한까지 (모든 직업 흡혈을 합해서 — 칸은 사람마다 하나).
 * <p>까닭: 60렙 초월 장비의 초당 피해가 최대 체력의 11 ~ 15배 (RpgEndgameBalanceProbe — 최대 체력 150 · 초당 1,700 ~ 2,250) 라 % 만으로는 1% 흡혈도 초당 체력
 * 10% 넘게 차오름 (워록 피의 창세록 10% → 창세록 동안 초당 최대 체력의 몇 배). 룬 버서커 광폭화 (준 피해 5% · 1초 최대 체력 몇 % 까지 — RuneAxe.rageLeech) 와 같은 방식.
 * <ul>
 * <li>상한 = rules_more {@code JOB_LEECH.cap} (모든 직업 흡혈 — 1초에 최대 체력 3%), 늘 켜진 특성 흡혈은 제 상한 (블러드 나이트 {@code trait.leechCap} 2% ·
 * 사신 줄기 {@code trait.leechCapPer} 혼 하나당 0.1% — 피의 갈증 · 광란 · 하베스트 배수를 같이 받음).</li>
 * <li>체력이 가득이면 칸을 쓰지 않음 (나중에 체력을 내면 그 칸에서 다시 흡혈). 칸은 정한 양 (회복 배율 전) 으로 셈 — 룬 버서커와 같음.</li>
 * <li>숫자: {@code number} 면 회복마다 (초록 + 숫자), 아니면 부르는 쪽이 모아서.</li>
 * </ul>
 * 홀 평타 흡혈 (사제 · 세인트 — 한 번 휘두를 때 최대 체력 1% 까지, WeaponTraits · 워록은 없음) 도 같은 칸 (흡혈 모두 합 3%). 룬 (버서커 — 제 칸) · 갑옷 흡혈 (최대 체력
 * % — ArmorPowers) 은 따로.
 */
public final class JobLeech {
    private JobLeech() {}

    /** 1초 칸 */
    static final int WINDOW = 20;

    private static final class Win {
        long start = Long.MIN_VALUE / 4;
        /** 이 칸에서 흡혈로 정한 양 (실제로 회복한 몫) */
        double used;
        /** 시험 · 잼: 체력이 가득이어도 들어갔을 양 (칸 몫 따로) */
        double pot;
    }

    private static final Map<UUID, Win> WINS = new HashMap<>();

    /** 시험 · 잼: 흡혈 출처마다 [준 피해 × 비율 (상한 전), 상한 뒤 (체력이 가득이어도), 실제로 오른 양, 켜진 1초 칸 수, 마지막 칸 시작] */
    private static final Map<UUID, Map<String, double[]>> STATS = new HashMap<>();
    private static boolean track;

    /** rules_more JOB_LEECH.cap — 1초에 최대 체력의 몫 (없으면 3%) */
    public static double cap() {
        try {
            Obj o = Rules.get().root().objOrNull("JOB_LEECH");
            return o == null ? 0.03 : o.numOr("cap", 0.03);
        } catch (RuntimeException e) {
            return 0.03;
        }
    }

    /** 몫 → % 글자 (0.03 → "3", 0.015 → "1.5") */
    public static String pct(double frac) {
        double v = Math.round(frac * 1000) / 10.0;
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    /**
     * 흡혈: raw (= 준 피해 × 비율) 만큼 회복 — 이 1초 칸에 직업 흡혈로 정한 양이 최대 체력 × capFrac 을 넘지 않게. 실제로 오른 양.
     * @param capFrac 1초 상한 (최대 체력의 몫 — 보통 {@link #cap()}, 특성 흡혈은 제 값 × 배수)
     * @param src 출처 (시험 · 잼 기록)
     * @param number 회복마다 숫자 (아니면 부르는 쪽이 모음)
     */
    public static double heal(ServerPlayer sp, double raw, double capFrac, String src, boolean number) {
        return healParts(sp, raw, capFrac, src, number)[0];
    }

    /**
     * {@link #heal} 과 같고 [실제로 오른 양, 칸이 허락한 양] — 체력이 가득이면 칸을 쓰지 않아 허락한 양 = raw (홀 평타 흡혈: 허락한 양 − 오른 양 = 체력이 가득이라 못 받은
     * 몫만 넘침 — 사제 「신앙」, 칸에 막힌 몫은 넘치지 않음)
     */
    public static double[] healParts(ServerPlayer sp, double raw, double capFrac, String src, boolean number) {
        if (sp == null || !(raw > 0) || !(capFrac > 0) || sp.isDeadOrDying()) return new double[] {0, 0};
        long now = Tasks.now();
        Win w = WINS.computeIfAbsent(sp.getUUID(), k -> new Win());
        if (now - w.start >= WINDOW || now < w.start) {
            w.start = now;
            w.used = 0;
            w.pot = 0;
        }
        double capAmt = RpgHealth.maxOf(sp) * capFrac;
        double pot = Math.min(raw, Math.max(0, capAmt - w.pot));
        w.pot += pot;
        double got = 0;
        double allowed;
        if (sp.getHealth() >= sp.getMaxHealth()) {
            allowed = raw;
        } else {
            allowed = Math.min(raw, Math.max(0, capAmt - w.used));
            if (allowed > 0) {
                w.used += allowed;
                got = RpgHealth.healBy(sp, allowed);
                if (number && got >= 0.05) DamageNumbers.show(sp, got, DamageNumbers.Style.HEAL, "", 0);
            }
        }
        if (track) record(sp, src, raw, pot, got, w.start);
        return new double[] {got, allowed};
    }

    private static void record(ServerPlayer sp, String src, double raw, double pot, double got, long win) {
        double[] s = STATS.computeIfAbsent(sp.getUUID(), k -> new LinkedHashMap<>()).computeIfAbsent(src, k -> new double[] {0, 0, 0, 0, Double.NaN});
        s[0] += raw;
        s[1] += pot;
        s[2] += got;
        if (s[4] != win) {
            s[3]++;
            s[4] = win;
        }
    }

    /** 이 사람의 흡혈 칸을 비움 (시험 — 앞 단계의 흡혈이 상한을 먹지 않게) */
    public static void testClear(ServerPlayer sp) {
        if (sp != null) WINS.remove(sp.getUUID());
    }

    /** 시험 · 잼: 흡혈 기록을 켬 (끄면 지움) */
    public static void track(boolean on) {
        track = on;
        if (!on) STATS.clear();
    }

    /** 시험 · 잼: 출처마다 [준 피해 × 비율, 상한 뒤 (체력이 가득이어도), 실제로 오른 양, 켜진 1초 칸 수] (없으면 빈 것) */
    public static Map<String, double[]> stats(UUID id) {
        Map<String, double[]> m = STATS.get(id);
        Map<String, double[]> out = new LinkedHashMap<>();
        if (m != null) for (Map.Entry<String, double[]> e : m.entrySet()) out.put(e.getKey(), java.util.Arrays.copyOf(e.getValue(), 4));
        return out;
    }

    static void forget(UUID id) {
        WINS.remove(id);
        STATS.remove(id);
    }
}
