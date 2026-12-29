package mmorpg.fabric.tower;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mmorpg.core.Jobs;
import mmorpg.core.Json;
import mmorpg.core.Tower;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Props;
import net.minecraft.server.MinecraftServer;

/**
 * 2026-12-29 무한의 탑 기록 (세계 속성 {@link #KEY} — JSON 하나): 캐릭터마다 (열쇠 = 룬 주인 열쇠 · Characters.key) 이번 주 기록 (가장 높이 깬 층 · 그 층을 깬 시간 ·
 * 깬 때) · 직업마다 기록 (1차 · 2차 직업 id — 그 직업으로 깬 층) · 전투력 (마지막으로 잰 값 — 주마다 지우지 않음), 이번 주가 끝나는 때, 받을 보상 (나간 사람 — 들어오면 받음),
 * 지난주 위 셋 (게시판 · 창).
 */
final class TowerData {
    private TowerData() {}

    static final String KEY = "rpg:tower";

    /** 한 직업의 기록 (층 · 시간 · 깬 때) */
    static final class Best {
        int f;
        long t;
        long at;

        Best(int f, long t, long at) {
            this.f = f;
            this.t = t;
            this.at = at;
        }
    }

    /** 캐릭터 하나 */
    static final class Char {
        final String key;
        String uuid = "";
        String name = "";
        int slot = 1;
        String job1 = "";
        String job2 = "";
        int lv;
        /** 이번 주 (어느 직업이든) 가장 높이 깬 층 · 그 시간 · 깬 때 */
        int f;
        long t;
        long at;
        /** 직업 id → 그 직업으로 깬 기록 (1차 · 2차) */
        final Map<String, Best> by = new LinkedHashMap<>();
        long cp;
        long cpAt;

        Char(String key) {
            this.key = key;
        }

        /** 보이는 직업 (2차가 있으면 2차) */
        String jobShown() {
            return job2 == null || job2.isEmpty() ? job1 : job2;
        }
    }

    static final Map<String, Char> CHARS = new LinkedHashMap<>();
    /** 받을 보상 (캐릭터 열쇠 → 보상 줄) — 줄: why · gold · ticket · adv · cos (쉼표) */
    static final Map<String, List<Map<String, Object>>> PENDING = new LinkedHashMap<>();
    /** 지난주 위 셋 (순위표 키 → [이름, 직업, 층, 시간]) · 지난주가 끝난 때 */
    static final Map<String, List<List<Object>>> LAST = new LinkedHashMap<>();
    static long lastEnd;
    static long weekEnd;
    private static boolean loaded;
    private static boolean dirty;
    private static MinecraftServer server;

    // ------------------------------------------------------------ 읽기 · 쓰기

    static synchronized void load(MinecraftServer s) {
        server = s;
        loaded = true;
        CHARS.clear();
        PENDING.clear();
        LAST.clear();
        weekEnd = 0;
        lastEnd = 0;
        String raw = s == null ? null : Props.world(s, KEY);
        if (raw == null || raw.isEmpty()) return;
        try {
            Map<String, Object> o = Json.parseObject(raw);
            weekEnd = num(o.get("weekEnd"));
            lastEnd = num(o.get("lastEnd"));
            if (o.get("chars") instanceof Map<?, ?> cs) {
                for (Map.Entry<?, ?> e : cs.entrySet()) {
                    if (!(e.getValue() instanceof Map<?, ?> m)) continue;
                    Char c = new Char(String.valueOf(e.getKey()));
                    c.uuid = str(m.get("u"));
                    c.name = str(m.get("n"));
                    c.slot = (int) Math.max(1, num(m.get("s")));
                    c.job1 = str(m.get("j1"));
                    c.job2 = str(m.get("j2"));
                    c.lv = (int) num(m.get("lv"));
                    c.f = (int) num(m.get("f"));
                    c.t = num(m.get("t"));
                    c.at = num(m.get("at"));
                    c.cp = num(m.get("cp"));
                    c.cpAt = num(m.get("cpAt"));
                    if (m.get("by") instanceof Map<?, ?> by) {
                        for (Map.Entry<?, ?> b : by.entrySet()) {
                            if (b.getValue() instanceof List<?> l && l.size() >= 3) c.by.put(String.valueOf(b.getKey()), new Best((int) num(l.get(0)), num(l.get(1)), num(l.get(2))));
                        }
                    }
                    CHARS.put(c.key, c);
                }
            }
            if (o.get("pending") instanceof Map<?, ?> ps) {
                for (Map.Entry<?, ?> e : ps.entrySet()) {
                    if (!(e.getValue() instanceof List<?> l)) continue;
                    List<Map<String, Object>> rows = new ArrayList<>();
                    for (Object x : l) if (x instanceof Map<?, ?> r) rows.add(copy(r));
                    if (!rows.isEmpty()) PENDING.put(String.valueOf(e.getKey()), rows);
                }
            }
            if (o.get("last") instanceof Map<?, ?> ls) {
                for (Map.Entry<?, ?> e : ls.entrySet()) {
                    if (!(e.getValue() instanceof List<?> l)) continue;
                    List<List<Object>> rows = new ArrayList<>();
                    for (Object x : l) if (x instanceof List<?> r) rows.add(new ArrayList<>(r));
                    LAST.put(String.valueOf(e.getKey()), rows);
                }
            }
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[tower] load", e);
        }
    }

    static Map<String, Object> copy(Map<?, ?> r) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : r.entrySet()) out.put(String.valueOf(e.getKey()), e.getValue());
        return out;
    }

    static synchronized void ensure(MinecraftServer s) {
        if (!loaded || server != s) load(s);
    }

    static synchronized void markDirty() {
        dirty = true;
    }

    /** 바뀌었으면 세계에 씀 (Tower 틱 — 5초마다 · 끌 때) */
    static synchronized void flush(MinecraftServer s) {
        if (!dirty || s == null) return;
        dirty = false;
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("v", 1);
        o.put("weekEnd", weekEnd);
        o.put("lastEnd", lastEnd);
        Map<String, Object> cs = new LinkedHashMap<>();
        for (Char c : CHARS.values()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("u", c.uuid);
            m.put("n", c.name);
            m.put("s", c.slot);
            m.put("j1", c.job1);
            m.put("j2", c.job2);
            m.put("lv", c.lv);
            m.put("f", c.f);
            m.put("t", c.t);
            m.put("at", c.at);
            m.put("cp", c.cp);
            m.put("cpAt", c.cpAt);
            Map<String, Object> by = new LinkedHashMap<>();
            for (Map.Entry<String, Best> b : c.by.entrySet()) by.put(b.getKey(), List.of(b.getValue().f, b.getValue().t, b.getValue().at));
            m.put("by", by);
            cs.put(c.key, m);
        }
        o.put("chars", cs);
        o.put("pending", new LinkedHashMap<>(PENDING));
        o.put("last", new LinkedHashMap<>(LAST));
        try {
            Props.setWorld(s, KEY, Json.stringify(o));
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[tower] save", e);
        }
    }

    static long num(Object o) {
        return o instanceof Number n ? Math.round(n.doubleValue()) : 0;
    }

    static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    // ------------------------------------------------------------ 기록

    static synchronized Char of(String key) {
        return CHARS.computeIfAbsent(key, Char::new);
    }

    static synchronized Char peek(String key) {
        return CHARS.get(key);
    }

    /**
     * 층을 깸: 이번 주 기록 (더 높은 층 · 같은 층이면 더 짧은 시간) · 그 직업 (1차 · 2차) 기록을 고침. 이번 주 처음 깬 층 (다음 층으로 오름) 이면 true
     */
    static synchronized boolean record(Char c, int floor, long ms, long at) {
        boolean first = floor > c.f;
        if (Tower.better(floor, ms, c.f, c.t)) {
            c.f = floor;
            c.t = ms;
            c.at = at;
        }
        for (String job : new String[] {c.job1, c.job2}) {
            if (job == null || job.isEmpty()) continue;
            Best b = c.by.get(job);
            if (b == null) c.by.put(job, new Best(floor, ms, at));
            else if (Tower.better(floor, ms, b.f, b.t)) {
                b.f = floor;
                b.t = ms;
                b.at = at;
            }
        }
        markDirty();
        return first;
    }

    // ------------------------------------------------------------ 순위표

    /** 순위표 키: all (전체) · cp (전투력) · job:&lt;직업 id&gt; (1차 · 2차) */
    static List<Tower.Rec> board(String key) {
        List<Tower.Rec> recs = new ArrayList<>();
        synchronized (TowerData.class) {
            if (key.equals("all")) {
                for (Char c : CHARS.values()) if (c.f > 0) recs.add(new Tower.Rec(c.key, label(c), c.jobShown(), c.f, c.t, c.at));
            } else if (key.startsWith("job:")) {
                String job = key.substring(4);
                for (Char c : CHARS.values()) {
                    Best b = c.by.get(job);
                    if (b != null && b.f > 0) recs.add(new Tower.Rec(c.key, label(c), job, b.f, b.t, b.at));
                }
            }
        }
        return Tower.rank(recs);
    }

    static List<Tower.CpRec> cpBoard() {
        List<Tower.CpRec> recs = new ArrayList<>();
        synchronized (TowerData.class) {
            for (Char c : CHARS.values()) if (c.cp > 0) recs.add(new Tower.CpRec(c.key, label(c), c.jobShown(), c.cp, c.cpAt));
        }
        return Tower.rankCp(recs);
    }

    /** 보이는 이름 ("홍길동" · 둘째 캐릭터부터 "홍길동 #2") */
    static String label(Char c) {
        return c.slot <= 1 ? c.name : c.name + " #" + c.slot;
    }

    // ------------------------------------------------------------ 주간 정산

    /**
     * 이번 주가 끝났으면 (지금 ≥ weekEnd): 순위표마다 보상을 받을 보상에 넣고, 위 셋을 지난주로 적고, 이번 주 기록 (층 · 직업 기록) 을 지움. 전투력은 그대로.
     * 처음 (weekEnd 0) 이면 끝나는 때만 정함. 정산했으면 보상 줄 수 (아니면 -1)
     */
    static synchronized int settle(long now) {
        if (weekEnd <= 0) {
            weekEnd = Tower.weekEnd(now);
            markDirty();
            return -1;
        }
        if (now < weekEnd) return -1;
        int rows = 0;
        Map<String, Tower.Reward> gain = new LinkedHashMap<>();
        Map<String, List<String>> why = new HashMap<>();
        LAST.clear();
        List<String> keys = new ArrayList<>();
        keys.add("all");
        for (String base : Jobs.visibleOrder()) {
            keys.add("job:" + base);
            for (Jobs.Job a : Jobs.visibleAdvancedOf(base)) keys.add("job:" + a.id());
        }
        for (String k : keys) {
            List<Tower.Rec> b = board(k);
            List<List<Object>> top = new ArrayList<>();
            for (int i = 0; i < Math.min(3, b.size()); i++) {
                Tower.Rec r = b.get(i);
                top.add(new ArrayList<>(List.of(r.name(), r.job(), r.floor(), r.ms())));
            }
            if (!top.isEmpty()) LAST.put(k, top);
            String job = k.startsWith("job:") ? k.substring(4) : null;
            Jobs.Job j = job == null ? null : Jobs.job(job);
            String kind = job == null ? "all" : j != null && j.advanced() ? "adv" : "base";
            String boardName = job == null ? "전체" : j != null ? j.name() : job;
            for (int i = 0; i < b.size(); i++) {
                Tower.Rec r = b.get(i);
                Tower.Reward rw = Tower.rankReward(kind, i + 1, r.floor(), job);
                if (rw.empty()) continue;
                gain.merge(r.key(), rw, Tower.Reward::plus);
                why.computeIfAbsent(r.key(), x -> new ArrayList<>()).add(boardName + " " + (i + 1) + "위");
            }
        }
        for (Map.Entry<String, Tower.Reward> e : gain.entrySet()) {
            Tower.Reward rw = e.getValue();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("why", "지난주 무한의 탑 " + String.join(" · ", why.getOrDefault(e.getKey(), List.of())));
            row.put("gold", rw.gold());
            row.put("ticket", rw.ticket());
            row.put("adv", rw.adv());
            row.put("cos", String.join(",", rw.cosmetics()));
            PENDING.computeIfAbsent(e.getKey(), x -> new ArrayList<>()).add(row);
            rows++;
        }
        for (Char c : CHARS.values()) {
            c.f = 0;
            c.t = 0;
            c.at = 0;
            c.by.clear();
        }
        lastEnd = weekEnd;
        weekEnd = Tower.weekEnd(Math.max(now, weekEnd));
        markDirty();
        return rows;
    }

    /** 받을 보상을 꺼냄 (그 캐릭터 — 없으면 빈 목록) */
    static synchronized List<Map<String, Object>> takePending(String key) {
        List<Map<String, Object>> rows = PENDING.remove(key);
        if (rows != null) markDirty();
        return rows == null ? List.of() : rows;
    }

    /** 시험: 모두 지움 (세계 속성은 그대로 — 다음 flush 가 덮음) */
    static synchronized void testReset() {
        CHARS.clear();
        PENDING.clear();
        LAST.clear();
        weekEnd = 0;
        lastEnd = 0;
        loaded = true;
        markDirty();
    }
}
