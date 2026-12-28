package mmorpg.fabric.vanilla;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mmorpg.core.BossBarView;
import mmorpg.fabric.Mmorpg;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * 2026-12-22 보스 체력바 (사용자 "보스 체력바가 아티팩트에 있는대로 안나옴" — 클로드 디자인 「보스 몹 PC」 의 체력바 미리보기): 바닐라 보스 막대 (흰색 — 팩에서 막대 그림은
 * 투명) 의 이름 글자 자리에 그림 글꼴로 그림. 모드 클라이언트도 같은 팩을 받아 같은 모습.
 * <ul>
 * <li>막대 (title): 이름 (흰 글자 · 이름표의 [Lv] · 칭호는 뺌) → 굵은 막대 (어두운 테 · 회색 바깥 줄 · 아래 그림자) 안에 다음 줄 색 (아래) · 지금 줄 색 채움
 * (위 밝은 줄 · 아래 어두운 줄) · 왼쪽 해골 · 가운데 남은 체력 · 오른쪽 남은 줄 수 ×N. 줄 = 최대 체력 ÷ 줄 수 (보스마다 줄 수 · 두 색 — bossbar.json looks,
 * 디자인 pc-bosses.js 의 bar 그대로), 줄이 바뀌면 색이 번갈아 바뀜 (BossBarView)</li>
 * <li>아래 줄 (row — 막대 바로 뒤 보스 막대: 막대가 두 칸 높이라 다음 막대가 그 아래에 오게): 오른쪽에 모래시계 · 남은 시간 (제한 시간이 있는 보스만 —
 * 공허의 기사 · 헬, 마지막 1분은 붉게)</li>
 * </ul>
 * 그림 · 자리: tools/vanilla_bossbar.py (bossbar.json — 글꼴 rpg:boss 의 글자 · 나아감 · 조각 너비 · 자리). 글꼴: VanillaPack.bossBarFonts.
 */
public final class VanillaBossBar {
    private VanillaBossBar() {}

    static final int WHITE = 0xFFFFFF;
    /** 글자 그림자 (디자인 text-shadow #1d1d1d) — 그림 조각은 그림자 없음 */
    static final int TEXT_SHADOW = 0xFF1D1D1D;
    static final int URGENT = 0xFF5555;
    /** 막대 안 숫자의 테두리 (디자인 막대 테 #17181b) */
    static final int OUTLINE = 0x17181B;

    private record Look(int lines, int a, int b, boolean pct) {}

    private static final class Meta {
        final Map<String, String[]> glyphs = new HashMap<>();
        final Map<String, Look> looks = new HashMap<>();
        int[] strips;
        int innerX, innerW, frameX, frameW;
        Identifier bar, name, num, numUp, numDown, rowNum;
        Look fallback;
    }

    private static Meta meta;
    private static boolean tried;

    private static synchronized Meta meta() {
        if (tried) return meta;
        tried = true;
        try (InputStream in = VanillaBossBar.class.getResourceAsStream("/mmorpg/vanilla/gui/bossbar/bossbar.json")) {
            if (in == null) return null;
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            Meta m = new Meta();
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("glyphs").entrySet()) {
                var a = e.getValue().getAsJsonArray();
                m.glyphs.put(e.getKey(), new String[]{a.get(0).getAsString(), a.get(1).getAsString()});
            }
            var st = o.getAsJsonArray("strips");
            m.strips = new int[st.size()];
            for (int i = 0; i < st.size(); i++) m.strips[i] = st.get(i).getAsInt();
            JsonObject lay = o.getAsJsonObject("layout");
            m.innerX = lay.get("inner_x").getAsInt();
            m.innerW = lay.get("inner_w").getAsInt();
            m.frameX = lay.get("frame_x").getAsInt();
            m.frameW = lay.get("frame_w").getAsInt();
            m.bar = Mmorpg.rpg("boss");
            m.name = Mmorpg.rpg("boss_t" + lay.get("text_d").getAsInt());
            m.num = Mmorpg.rpg("boss_n" + lay.get("num_d").getAsInt());
            m.numUp = Mmorpg.rpg("boss_n" + lay.get("num_up_d").getAsInt());
            m.numDown = Mmorpg.rpg("boss_n" + lay.get("num_down_d").getAsInt());
            m.rowNum = Mmorpg.rpg("boss_n" + lay.get("row_num_d").getAsInt());
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("looks").entrySet()) m.looks.put(e.getKey(), look(e.getValue().getAsJsonObject()));
            m.fallback = look(o.getAsJsonObject("default"));
            meta = m;
        } catch (Exception e) {
            Mmorpg.LOG.warn("[vanilla] boss bar glyphs: {}", e.toString());
        }
        return meta;
    }

    private static Look look(JsonObject o) {
        return new Look(o.get("lines").getAsInt(), rgb(o.get("a").getAsString()), rgb(o.get("b").getAsString()), o.has("pct") && o.get("pct").getAsBoolean());
    }

    private static int rgb(String hex) {
        return Integer.parseInt(hex.startsWith("#") ? hex.substring(1) : hex, 16);
    }

    private static Look lookOf(Meta m, String entityId) {
        Look l = entityId == null ? null : m.looks.get(entityId);
        return l != null ? l : m.fallback;
    }

    /** 이 종류의 줄 수 (시험 · 사진첩) */
    public static int lines(String entityId) {
        Meta m = meta();
        return m == null ? 1 : lookOf(m, entityId).lines();
    }

    /** 막대 위 이름 글자 (이름표 앞부분 → 이름, 덧붙임은 그대로 — BossBarView.title) */
    public static String name(String text, String label) {
        return BossBarView.title(text, label);
    }

    /** 보낼 것이 바뀌었는지 보는 열쇠 (이름 · 남은 줄 · 채움 너비 · 수치) */
    public static String key(String entityId, String text, String label, double hp, double max) {
        Meta m = meta();
        if (m == null) return text;
        Look l = lookOf(m, entityId);
        BossBarView.State s = BossBarView.of(hp, max, l.lines(), m.innerW);
        return name(text, label) + "|" + s.remaining() + "|" + s.fillPx() + "|" + (l.pct() ? BossBarView.percent(hp, max) : BossBarView.hp(mmorpg.core.Units.hp(hp)));
    }

    /** 막대 (이름 · 틀 · 채움 · 해골 · 체력 · ×줄) — 그림 글꼴이 없으면 글자만 */
    public static Component title(String entityId, String text, String label, double hp, double max) {
        Meta m = meta();
        String nm = name(text, label);
        if (m == null) return Component.literal(nm);
        Look l = lookOf(m, entityId);
        BossBarView.State s = BossBarView.of(hp, max, l.lines(), m.innerW);
        VanillaHud.Line line = new VanillaHud.Line();
        // 이름 (가운데)
        int w = VanillaGui.width(VanillaHud.drawableKeep(nm));
        line.text(m.name, -(w - 1) / 2, nm, WHITE, TEXT_SHADOW);
        // 틀 → 다음 줄 (아래) → 지금 줄 채움 → 윤기
        put(line, m, "frame", m.frameX, WHITE);
        if (s.underlay()) strips(line, m, "f", m.innerX, m.innerW, s.first() ? l.b() : l.a());
        if (s.fillPx() > 0) {
            strips(line, m, "f", m.innerX, s.fillPx(), s.first() ? l.a() : l.b());
            strips(line, m, "g", m.innerX, s.fillPx(), WHITE);
        }
        put(line, m, "skull", m.innerX + 3, WHITE);
        // 남은 체력 (가운데) · 남은 줄 수 (오른쪽) — 흰 숫자에 어두운 테두리 1칸 (좌우 · 위아래 — 헬처럼 밝은 줄 색에서도 보이게)
        String hpText = l.pct() ? BossBarView.percent(hp, max) : BossBarView.hp(mmorpg.core.Units.hp(hp)); // 2026-12-23 보이는 단위 ×250 (core Units)
        int hx = -(VanillaGui.numWidth(hpText) - 1) / 2;
        String xs = l.pct() || l.lines() <= 1 ? null : BossBarView.times(s.remaining()); // 2026-12-29 한 줄 막대 (결투 상대) 는 ×줄 없음
        int xx = xs == null ? 0 : m.innerX + m.innerW - 3 - (VanillaGui.numWidth(xs) - 1);
        for (int dx : new int[]{-1, 1}) {
            line.text(m.num, hx + dx, hpText, OUTLINE, 0);
            if (xs != null) line.text(m.num, xx + dx, xs, OUTLINE, 0);
        }
        for (Identifier f : new Identifier[]{m.numUp, m.numDown}) {
            line.text(f, hx, hpText, OUTLINE, 0);
            if (xs != null) line.text(f, xx, xs, OUTLINE, 0);
        }
        line.text(m.num, hx, hpText, WHITE, 0);
        if (xs != null) line.text(m.num, xx, xs, WHITE, 0);
        line.move(0);
        return line.build();
    }

    /** 아래 줄 (모래시계 · 남은 시간 — 막대 오른쪽 끝에 맞춤, 마지막 1분 붉게). ticks &lt; 0 = 시간 없음 (빈 줄 — 다음 막대 자리만 띄움) */
    public static Component row(long ticks, boolean urgent) {
        Meta m = meta();
        if (ticks < 0) return Component.empty();
        String ts = BossBarView.clock(ticks);
        if (m == null) return Component.literal(ts);
        int color = urgent ? URGENT : WHITE;
        int tw = VanillaGui.numWidth(ts);
        int start = m.frameX + m.frameW - tw;
        String[] hg = m.glyphs.get("hour");
        VanillaHud.Line line = new VanillaHud.Line();
        if (hg != null) put(line, m, "hour", start - 2 - (Integer.parseInt(hg[1]) - 1), color);
        line.text(m.rowNum, start, ts, color, TEXT_SHADOW);
        line.move(0);
        return line.build();
    }

    private static void put(VanillaHud.Line line, Meta m, String name, int x, int rgb) {
        String[] g = m.glyphs.get(name);
        if (g != null) line.raw(m.bar, x, g[0], Integer.parseInt(g[1]), rgb, 0);
    }

    /** 흰 조각 (1 · 2 · 4 … 128 — 나아감 = 너비 + 1 이라 줄이 알아서 1 씩 되돌림) 으로 너비 w 를 채움 */
    private static void strips(VanillaHud.Line line, Meta m, String kind, int x, int w, int rgb) {
        int at = x;
        int left = w;
        for (int s : m.strips) {
            while (left >= s) {
                put(line, m, kind + "_" + s, at, rgb);
                at += s;
                left -= s;
            }
        }
    }
}
