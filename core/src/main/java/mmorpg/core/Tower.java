package mmorpg.core;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 2026-12-29 무한의 탑 (사용자 "무한의 탑부터 하자 무한의 탑 순위표 직업별로" · 카드 "혼자만" · "이어서 오르는데 같은 층이면 … 시간으로 비교함" · "매주" ·
 * "전투력 순위 · 전체 순위" · "2차 직업별로도 또 나눠" · "보상으로 스킨이나 칭호 뽑기권을 줄거임") — 마인크래프트 없이 셈하는 것 (rules_more TOWER):
 * <ul>
 * <li>층 ({@link #floor}): 모두에게 같은 층 — 몬스터 레벨 · 종류 · 수 · 수문장 · 배율 · 제한 시간 · 무대 테마 (10층마다 바뀜)</li>
 * <li>순위 ({@link #ORDER}): 그 주 가장 높이 깬 층 → 그 층을 깬 시간 (짧을수록) → 먼저 깬 사람. 전투력 순위 ({@link #CP_ORDER})</li>
 * <li>초기화 ({@link #weekEnd}): 매주 reset 요일 · 시 (한국 시간 월요일 06:00 — 주간 레이드와 같음)</li>
 * <li>보상: 그 주 처음 깬 층 ({@link #floorReward}) · 초기화 때 순위 ({@link #rankReward} — 전체 · 1차 · 2차 직업, 겹쳐 받음)</li>
 * </ul>
 */
public final class Tower {
    private Tower() {}

    static Obj cfg() {
        return Rules.get().obj("TOWER");
    }

    // ------------------------------------------------------------ 테마 · 몬스터

    /** 무대 테마 (10층마다): 키 · 이름 · 빛 색 · 속 색 (0 ~ 1) */
    public record Theme(String key, String name, double[] glow, double[] core) {}

    private static List<Theme> themes;

    public static synchronized List<Theme> themes() {
        if (themes == null) {
            List<Theme> out = new ArrayList<>();
            for (Obj o : cfg().objsOrNull("themes")) out.add(new Theme(o.str("key"), o.str("name"), rgb(o.list("glow")), rgb(o.list("core"))));
            themes = List.copyOf(out);
        }
        return themes;
    }

    static double[] rgb(List<Object> l) {
        return new double[] {((Number) l.get(0)).doubleValue(), ((Number) l.get(1)).doubleValue(), ((Number) l.get(2)).doubleValue()};
    }

    /** 탑에 나오는 몬스터 (MONSTER_ORDER — exclude 빼고, 레벨 순): 키 · 레벨 · 정예 (공허 · eliteFrom 레벨 위) */
    public record Kind(String key, int level, boolean elite) {}

    private static List<Kind> kinds;

    public static synchronized List<Kind> kinds() {
        if (kinds == null) {
            Rules r = Rules.get();
            Obj m = r.obj("MONSTERS");
            Set<String> ex = new HashSet<>();
            for (Object o : cfg().list("exclude")) ex.add(String.valueOf(o));
            int eliteFrom = (int) cfg().num("eliteFrom");
            List<Kind> out = new ArrayList<>();
            for (String k : r.strings("MONSTER_ORDER")) {
                Obj o = m.objOrNull(k);
                if (o == null || ex.contains(k)) continue;
                int lv = (int) o.num("level");
                out.add(new Kind(k, lv, o.truthy("void") || lv >= eliteFrom));
            }
            out.sort(Comparator.comparingInt(Kind::level));
            kinds = List.copyOf(out);
        }
        return kinds;
    }

    static Kind kind(String key) {
        for (Kind k : kinds()) if (k.key().equals(key)) return k;
        return null;
    }

    // ------------------------------------------------------------ 층

    /** 몬스터 하나의 자리 (wave 의 종류 · 수) */
    public record Spawn(String key, int count) {}

    /**
     * 층 하나: 번호 · 테마 (번호 · 몇 바퀴째) · 몬스터 레벨 · 수문장 (있으면 키 · 큰 수문장) · 체력 · 공격 배율 (모든 몬스터) · 수문장 배율 · 크기 · 물결 (차례로 — 앞 물결을 다
     * 잡으면 다음) · 제한 시간 (틱)
     */
    public record Floor(int n, int theme, int cycle, int level, String guardKey, boolean big, double hpMult, double atkMult, double guardHp,
            double guardAtk, double guardScale, List<List<Spawn>> waves, int limitTicks) {
        public boolean guard() {
            return guardKey != null;
        }

        public Theme themeOf() {
            return themes().get(theme);
        }

        /** 테마 이름 (두 바퀴째부터 「새벽 회랑 II」) */
        public String themeName() {
            return themeOf().name() + (cycle > 0 ? " " + roman(cycle + 1) : "");
        }

        /** 몬스터 수 (수문장 포함) */
        public int total() {
            int n = guard() ? 1 : 0;
            for (List<Spawn> w : waves) for (Spawn s : w) n += s.count();
            return n;
        }

        /** 배율이 붙는 층 (레벨 상한 위)인지 */
        public boolean beyond() {
            return hpMult > 1.000001;
        }
    }

    /** 층 n 의 몬스터 레벨 (상한 cap) */
    public static int level(int n) {
        Obj l = cfg().obj("level");
        return (int) Math.min(l.num("cap"), Math.round(l.num("start") + l.num("step") * (Math.max(1, n) - 1)));
    }

    /** 레벨이 상한에 닿는 첫 층 (그 다음 층부터 배율) */
    public static int capFloor() {
        Obj l = cfg().obj("level");
        return (int) Math.ceil((l.num("cap") - l.num("start")) / l.num("step")) + 1;
    }

    /** 층 n (1 부터) — 같은 n 이면 늘 같은 층 */
    public static Floor floor(int n) {
        n = Math.max(1, n);
        Obj c = cfg();
        int tc = themes().size();
        int band = (n - 1) / 10;
        int theme = band % tc;
        int cycle = band / tc;
        int lv = level(n);
        int cap = capFloor();
        Obj beyond = c.obj("beyond");
        int extra = Math.max(0, n - cap);
        double hpMult = Math.pow(beyond.num("hp"), extra);
        double atkMult = Math.pow(beyond.num("atk"), extra);
        Obj g = c.obj("guard");
        int every = (int) g.num("every");
        boolean guard = n % every == 0;
        // 레벨 상한 위: 정예를 층마다 돌려 씀 (수문장 층은 수문장끼리 돌림 — 5층마다 같은 몬스터가 되지 않게)
        Kind[] pick = extra > 0 ? beyondPick(guard ? n / every : n, (int) beyond.num("from")) : nativePick(n, lv);
        Kind p = pick[0];
        Kind s = pick[1];
        boolean big = guard && n % (int) g.num("big") == 0;
        Obj tm = c.obj("time");
        int limit = (int) Math.round((guard ? tm.num("guard") : tm.num("floor")) * 20);
        List<List<Spawn>> waves = new ArrayList<>();
        String guardKey = null;
        double guardHp = 1;
        double guardAtk = 1;
        double guardScale = 1;
        if (guard) {
            guardKey = p.key();
            guardHp = (p.elite() ? g.num("eliteHp") : g.num("hp")) * (big ? g.num("bigHp") : 1);
            guardAtk = g.num("atk");
            guardScale = big ? g.num("bigScale") : g.num("scale");
            int adds = (int) g.num("adds") - (p.elite() ? 1 : 0) + (big ? 1 : 0);
            waves.add(spawns(s, Math.max(1, adds), null, 0));
        } else {
            List<Object> plan = extra > 0 ? beyond.list("waves") : p.elite() ? c.list("eliteWaves") : c.list("waves");
            for (Object w : plan) {
                List<?> pair = (List<?>) w;
                waves.add(spawns(p, ((Number) pair.get(0)).intValue(), s, ((Number) pair.get(1)).intValue()));
            }
        }
        return new Floor(n, theme, cycle, lv, guardKey, big, hpMult, atkMult, guardHp, guardAtk, guardScale, List.copyOf(waves), limit);
    }

    static List<Spawn> spawns(Kind a, int na, Kind b, int nb) {
        List<Spawn> w = new ArrayList<>();
        if (a != null && na > 0) w.add(new Spawn(a.key(), na));
        if (b != null && nb > 0) {
            if (a != null && a.key().equals(b.key()) && !w.isEmpty()) w.set(0, new Spawn(a.key(), na + nb));
            else w.add(new Spawn(b.key(), nb));
        }
        return List.copyOf(w);
    }

    /** 레벨 lv 까지의 몬스터 둘 (가장 높은 것 · 그 아래 다른 레벨 — 같은 레벨이 둘이면 층마다 번갈아) */
    static Kind[] nativePick(int n, int lv) {
        List<Kind> ks = kinds();
        List<Kind> under = new ArrayList<>();
        for (Kind k : ks) if (k.level() <= lv) under.add(k);
        if (under.isEmpty()) under.add(ks.get(0));
        int top = under.get(under.size() - 1).level();
        List<Kind> tops = new ArrayList<>();
        for (Kind k : under) if (k.level() == top) tops.add(k);
        Kind p = tops.get(Math.floorMod(n, tops.size()));
        Kind s = p;
        for (int i = under.size() - 1; i >= 0; i--) {
            if (under.get(i).level() < top) {
                s = under.get(i);
                break;
            }
        }
        if (s == p && tops.size() > 1) s = tops.get(Math.floorMod(n + 1, tops.size()));
        return new Kind[] {p, s};
    }

    /** 레벨 상한 위 층: from 레벨 위 정예를 층마다 돌려 씀 */
    static Kind[] beyondPick(int n, int from) {
        List<Kind> pool = new ArrayList<>();
        for (Kind k : kinds()) if (k.elite() && k.level() >= from) pool.add(k);
        if (pool.isEmpty()) pool.add(kinds().get(kinds().size() - 1));
        Kind p = pool.get(Math.floorMod(n, pool.size()));
        Kind s = pool.get(Math.floorMod(n + 2, pool.size()));
        if (s == p && pool.size() > 1) s = pool.get(Math.floorMod(n + 1, pool.size()));
        return new Kind[] {p, s};
    }

    // ------------------------------------------------------------ 순위

    /** 탑 기록 하나: 캐릭터 열쇠 · 이름 · 직업 id · 층 · 그 층을 깬 시간 (ms) · 깬 때 (ms) */
    public record Rec(String key, String name, String job, int floor, long ms, long at) {}

    /** 층 (높을수록) → 시간 (짧을수록) → 먼저 깬 사람 → 열쇠 */
    public static final Comparator<Rec> ORDER = Comparator.comparingInt((Rec r) -> -r.floor()).thenComparingLong(Rec::ms).thenComparingLong(Rec::at)
            .thenComparing(Rec::key);

    /** 전투력 기록: 캐릭터 열쇠 · 이름 · 직업 id · 전투력 · 잰 때 */
    public record CpRec(String key, String name, String job, long cp, long at) {}

    public static final Comparator<CpRec> CP_ORDER = Comparator.comparingLong((CpRec r) -> -r.cp()).thenComparingLong(CpRec::at).thenComparing(CpRec::key);

    /** 깬 층이 있는 기록만 순서대로 */
    public static List<Rec> rank(Collection<Rec> recs) {
        List<Rec> out = new ArrayList<>();
        for (Rec r : recs) if (r != null && r.floor() > 0) out.add(r);
        out.sort(ORDER);
        return out;
    }

    public static List<CpRec> rankCp(Collection<CpRec> recs) {
        List<CpRec> out = new ArrayList<>();
        for (CpRec r : recs) if (r != null && r.cp() > 0) out.add(r);
        out.sort(CP_ORDER);
        return out;
    }

    /** 순서대로 둔 목록에서 열쇠의 등 (1 부터 — 없으면 0) */
    public static int rankOf(List<Rec> sorted, String key) {
        for (int i = 0; i < sorted.size(); i++) if (sorted.get(i).key().equals(key)) return i + 1;
        return 0;
    }

    public static int rankOfCp(List<CpRec> sorted, String key) {
        for (int i = 0; i < sorted.size(); i++) if (sorted.get(i).key().equals(key)) return i + 1;
        return 0;
    }

    /** 이 기록이 앞 기록보다 좋은지 (더 높은 층 · 같은 층이면 더 짧은 시간) */
    public static boolean better(int floor, long ms, int oldFloor, long oldMs) {
        return floor > oldFloor || floor == oldFloor && ms < oldMs;
    }

    // ------------------------------------------------------------ 초기화

    /** 이 시각 (ms) 뒤 첫 초기화 시각 (ms): reset.day 요일 reset.hour 시 정각 (reset.zone) */
    public static long weekEnd(long nowMs) {
        Obj r = cfg().obj("reset");
        ZoneId zone = ZoneId.of(r.strOr("zone", "Asia/Seoul"));
        DayOfWeek day = DayOfWeek.valueOf(r.strOr("day", "MONDAY"));
        int hour = (int) r.numOr("hour", 6);
        ZonedDateTime now = Instant.ofEpochMilli(nowMs).atZone(zone);
        ZonedDateTime at = now.with(TemporalAdjusters.nextOrSame(day)).withHour(hour).withMinute(0).withSecond(0).withNano(0);
        if (!at.isAfter(now)) at = at.plusWeeks(1);
        return at.toInstant().toEpochMilli();
    }

    /** 초기화 글 ("월요일 06:00") */
    public static String resetText() {
        Obj r = cfg().obj("reset");
        String[] ko = {"월", "화", "수", "목", "금", "토", "일"};
        DayOfWeek day = DayOfWeek.valueOf(r.strOr("day", "MONDAY"));
        return ko[day.getValue() - 1] + "요일 " + String.format("%02d:00", (int) r.numOr("hour", 6));
    }

    /** 남은 시간 글 ("3일 4시간" · "5시간 12분" · "9분") */
    public static String leftText(long ms) {
        long m = Math.max(0, ms) / 60000;
        long d = m / 1440;
        long h = (m / 60) % 24;
        if (d > 0) return d + "일 " + h + "시간";
        if (h > 0) return h + "시간 " + (m % 60) + "분";
        return Math.max(1, m) + "분";
    }

    // ------------------------------------------------------------ 보상

    /** 보상: 골드 · 상시 뽑기권 · 한정 뽑기권 · 장식 id */
    public record Reward(int gold, int ticket, int adv, List<String> cosmetics) {
        public static final Reward NONE = new Reward(0, 0, 0, List.of());

        public boolean empty() {
            return gold <= 0 && ticket <= 0 && adv <= 0 && cosmetics.isEmpty();
        }

        public Reward plus(Reward o) {
            if (o == null || o.empty()) return this;
            List<String> cos = new ArrayList<>(cosmetics);
            for (String c : o.cosmetics()) if (!cos.contains(c)) cos.add(c);
            return new Reward(gold + o.gold(), ticket + o.ticket(), adv + o.adv(), List.copyOf(cos));
        }

        /** "골드 4 · 상시 뽑기권 1" (장식은 이름을 모르니 수만) */
        public String text() {
            List<String> p = new ArrayList<>();
            if (adv > 0) p.add("한정 뽑기권 " + adv);
            if (ticket > 0) p.add("상시 뽑기권 " + ticket);
            if (gold > 0) p.add("골드 " + gold);
            if (!cosmetics.isEmpty()) p.add("장식 " + cosmetics.size());
            return p.isEmpty() ? "없음" : String.join(" · ", p);
        }
    }

    static Reward reward(Obj o, String job) {
        List<String> cos = new ArrayList<>();
        List<Object> l = o.listOrNull("cos");
        if (l != null) for (Object x : l) cos.add(String.valueOf(x).replace("{job}", job == null ? "" : job));
        return new Reward((int) o.numOr("gold", 0), (int) o.numOr("ticket", 0), (int) o.numOr("adv", 0), List.copyOf(cos));
    }

    /** 그 주 처음 깬 층 n 의 보상 (every 층마다 — 위 줄 먼저, 없으면 NONE) */
    public static Reward floorReward(int n) {
        for (Obj o : cfg().objsOrNull("floorRewards")) {
            int every = (int) o.num("every");
            if (every > 0 && n > 0 && n % every == 0) return reward(o, null);
        }
        return Reward.NONE;
    }

    /** 순위 보상을 받는 가장 낮은 층 */
    public static int rewardMinFloor() {
        return (int) cfg().numOr("rewardMinFloor", 1);
    }

    /**
     * 초기화 때 순위 보상: kind = all (전체) · base (1차 직업) · adv (2차 직업), rank 등 (1 부터), floor = 그 사람의 그 주 층, job = 그 순위표의 직업 id
     * (칭호 이름 {job}). rewardMinFloor 아래 · 등이 표에 없으면 NONE
     */
    public static Reward rankReward(String kind, int rank, int floor, String job) {
        if (rank <= 0 || floor < rewardMinFloor()) return Reward.NONE;
        List<Obj> rows = cfg().obj("rankRewards").objsOrNull(kind);
        if (rows == null) return Reward.NONE;
        for (Obj o : rows) if (rank <= (int) o.num("to")) return reward(o, job);
        return Reward.NONE;
    }

    /** 순위 보상 표의 가장 낮은 등 (그 아래는 보상 없음 — 창의 보상 설명) */
    public static int rewardedRanks(String kind) {
        List<Obj> rows = cfg().obj("rankRewards").objsOrNull(kind);
        int max = 0;
        if (rows != null) for (Obj o : rows) max = Math.max(max, (int) o.num("to"));
        return max;
    }

    // ------------------------------------------------------------ 글

    /** 시간 "1:23.45" (분 : 초 . 백분의 일초) */
    public static String clock(long ms) {
        long cs = Math.max(0, Math.round(ms / 10.0));
        long m = cs / 6000;
        long s = (cs / 100) % 60;
        long c = cs % 100;
        return m + ":" + (s < 10 ? "0" : "") + s + "." + (c < 10 ? "0" : "") + c;
    }

    /** 로마 숫자 (2 ~ 10 — 테마 바퀴) */
    public static String roman(int n) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n >= 0 && n < r.length ? r[n] : String.valueOf(n);
    }

    // ------------------------------------------------------------ 설정

    public static int minLevel() {
        return (int) cfg().numOr("minLevel", 10);
    }

    public static int slots() {
        return (int) cfg().numOr("slots", 10);
    }

    public static int gap() {
        return (int) cfg().numOr("gap", 96);
    }

    public static String dim() {
        return cfg().strOr("dim", "minecraft:the_end");
    }

    /** 첫 무대 가운데 (x, y, z) */
    public static int[] origin() {
        List<Object> o = cfg().list("origin");
        return new int[] {((Number) o.get(0)).intValue(), ((Number) o.get(1)).intValue(), ((Number) o.get(2)).intValue()};
    }
}
