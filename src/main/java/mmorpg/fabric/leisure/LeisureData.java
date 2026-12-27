package mmorpg.fabric.leisure;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.fabric.Mmorpg;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2026-12-27 낚시 · 채집 · 도감 기록 (플레이어 데이터 mmorpg:leisure — JSON 글 하나, 캐릭터끼리 같이 씀: character.Characters 의 공유 — 꾸미기 · 창고처럼).
 * 모양: {found: {id: {n, best, t}}, claimed: [보상 열쇠 — "fish:10" · "island:midgard" · "legend:legend_andvari"], fx, gx (낚시 · 채집 숙련 경험치),
 * loki (0 = 아직 · 1 = 빠져나감 · 2 = 낚음), fish · gather · perfect · cooked (센 수)}. 읽은 것은 사람마다 들고 있고 바꿀 때마다 글로 다시 씀.
 */
public final class LeisureData {
    private static final Gson GSON = new Gson();
    public static AttachmentType<String> TYPE;
    private static final Map<UUID, LeisureData> CACHE = new ConcurrentHashMap<>();

    /** 도감 칸: 잡은 · 캔 · 만든 수 · 가장 큰 크기 (cm — 물고기만) · 처음 시각 (ms) */
    public static final class Entry {
        public int n;
        public double best;
        public long t;
    }

    public final Map<String, Entry> found = new LinkedHashMap<>();
    public final Set<String> claimed = new LinkedHashSet<>();
    public long fishXp;
    public long gatherXp;
    public int loki;
    public int fishCount;
    public int gatherCount;
    public int perfect;
    public int cooked;
    private String raw = "";

    static void init() {
        TYPE = AttachmentRegistry.create(Mmorpg.id("leisure"), b -> b.persistent(Codec.STRING).copyOnDeath().initializer(() -> "{}"));
        mmorpg.fabric.RpgLeave.register((handler, server) -> CACHE.remove(handler.player.getUUID()));
    }

    /** 이 사람의 기록 (글이 바뀌었으면 다시 읽음 — 캐릭터를 바꾸면 공유 글이 새 몸에 들어옴) */
    public static LeisureData of(ServerPlayer sp) {
        String s = sp.getAttachedOrElse(TYPE, "{}");
        LeisureData d = CACHE.get(sp.getUUID());
        if (d != null && d.raw.equals(s)) return d;
        d = parse(s);
        CACHE.put(sp.getUUID(), d);
        return d;
    }

    /** 바꾼 뒤 저장 */
    public void save(ServerPlayer sp) {
        raw = toJson();
        sp.setAttached(TYPE, raw);
    }

    /** 시험 · 운영자: 모두 지움 */
    public static void reset(ServerPlayer sp) {
        CACHE.remove(sp.getUUID());
        sp.setAttached(TYPE, "{}");
    }

    static LeisureData parse(String s) {
        LeisureData d = new LeisureData();
        d.raw = s == null ? "{}" : s;
        try {
            JsonObject o = JsonParser.parseString(d.raw).getAsJsonObject();
            if (o.has("found")) {
                for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("found").entrySet()) {
                    JsonObject v = e.getValue().getAsJsonObject();
                    Entry en = new Entry();
                    en.n = v.has("n") ? v.get("n").getAsInt() : 1;
                    en.best = v.has("best") ? v.get("best").getAsDouble() : 0;
                    en.t = v.has("t") ? v.get("t").getAsLong() : 0;
                    d.found.put(e.getKey(), en);
                }
            }
            if (o.has("claimed")) for (JsonElement e : o.getAsJsonArray("claimed")) d.claimed.add(e.getAsString());
            d.fishXp = o.has("fx") ? o.get("fx").getAsLong() : 0;
            d.gatherXp = o.has("gx") ? o.get("gx").getAsLong() : 0;
            d.loki = o.has("loki") ? o.get("loki").getAsInt() : 0;
            d.fishCount = o.has("fish") ? o.get("fish").getAsInt() : 0;
            d.gatherCount = o.has("gather") ? o.get("gather").getAsInt() : 0;
            d.perfect = o.has("perfect") ? o.get("perfect").getAsInt() : 0;
            d.cooked = o.has("cooked") ? o.get("cooked").getAsInt() : 0;
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[leisure] broken record kept aside: {}", e.toString());
        }
        return d;
    }

    String toJson() {
        JsonObject o = new JsonObject();
        JsonObject f = new JsonObject();
        for (Map.Entry<String, Entry> e : found.entrySet()) {
            JsonObject v = new JsonObject();
            v.addProperty("n", e.getValue().n);
            if (e.getValue().best > 0) v.addProperty("best", e.getValue().best);
            v.addProperty("t", e.getValue().t);
            f.add(e.getKey(), v);
        }
        o.add("found", f);
        JsonArray c = new JsonArray();
        for (String k : claimed) c.add(k);
        o.add("claimed", c);
        o.addProperty("fx", fishXp);
        o.addProperty("gx", gatherXp);
        o.addProperty("loki", loki);
        o.addProperty("fish", fishCount);
        o.addProperty("gather", gatherCount);
        o.addProperty("perfect", perfect);
        o.addProperty("cooked", cooked);
        return GSON.toJson(o);
    }

    // ------------------------------------------------------------ 기록

    /** 도감에 하나 더 (새로 들어갔으면 true) · 크기가 더 크면 기록 (size > 0 일 때) */
    public boolean record(String id, int n, double size) {
        Entry e = found.get(id);
        boolean fresh = e == null;
        if (fresh) {
            e = new Entry();
            e.t = System.currentTimeMillis();
            found.put(id, e);
        }
        e.n += Math.max(0, n);
        if (size > 0 && size > e.best) e.best = size;
        return fresh;
    }

    public boolean has(String id) {
        return found.containsKey(id);
    }

    public double best(String id) {
        Entry e = found.get(id);
        return e == null ? 0 : e.best;
    }

    public int count(String id) {
        Entry e = found.get(id);
        return e == null ? 0 : e.n;
    }

    public int fishLevel() {
        return mmorpg.core.Leisure.level(fishXp);
    }

    public int gatherLevel() {
        return mmorpg.core.Leisure.level(gatherXp);
    }
}
