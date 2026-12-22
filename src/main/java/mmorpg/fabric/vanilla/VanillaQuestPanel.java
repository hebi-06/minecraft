package mmorpg.fabric.vanilla;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mmorpg.fabric.Mmorpg;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 2026-12-22 오른쪽 퀘스트 판 (사용자 "오른쪽 퀘스트 표시 좀 더 세련되게 하고 싶음 ui로" — 시안 quest panel mockup): 점수판 (sidebar — 바닐라 화면 오른쪽에 붙는
 * 유일한 것) 제목 글자에 그림 글꼴로 판 전체를 그림. 제목 · 줄 글자는 나아감 0 이라 바닐라 회색 바탕은 오른쪽 끝 4칸 띠만 남고 판의 오른쪽 테 (불투명) 가 덮음.
 * 빈 줄 (fillerLines) 로 판의 세로 자리 · 바탕 띠 길이만 맞춤.
 * <ul>
 * <li>머리 줄: 보석 · 「메인 퀘스트」 (금빛 — 그 밖 퀘스트는 초록) · 오른쪽 장 (서장 · 1장 …) · 금 선</li>
 * <li>줄 칸 (12px): 퀘스트 이름 · 목표 (체크 상자 — 두 줄까지 접음) · 진행 막대 (n/m) · 목표 달성 (체크) · 보고 (말풍선) · 방향 화살표 (보는 쪽 기준 여덟) · 거리 ·
 * 높이 (예전 화면 위 길 안내 막대 — 없앰) · 도착 · 다른 퀘스트 (점 · 이름 · n/m 또는 체크) · 외 N개</li>
 * </ul>
 * 그림 · 글꼴: tools/vanilla_quest_panel.py (assets/rpg — 모드 클라이언트도 같음). 점수판 글자는 그림자 없이 그려짐.
 */
public final class VanillaQuestPanel {
    private VanillaQuestPanel() {}

    public enum Kind { TITLE, OBJ, OBJ2, DONE, TALK, BAR, NAV, HERE, OTHER, MORE, GAP }

    /** 줄 하나: 글자 · 수 a · b (진행 n/m · 화살표 방향) · 덧붙임 (높이 · 오른쪽 숫자 · "✔") */
    public record Row(Kind kind, String text, int a, int b, String extra) {
        public static Row of(Kind k, String text) {
            return new Row(k, text, 0, 0, "");
        }
    }

    /** 판: 메인 이야기인지 · 머리 글자 · 오른쪽 장 · 줄 */
    public record Model(boolean main, String head, String tag, List<Row> rows) {}

    static final int GOLD = 0xF0C060;
    static final int GREEN = 0x7EE08A;
    static final int WHITE = 0xFFFFFF;
    static final int SOFT = 0xC8CEDB;
    static final int DIM = 0x8B93A5;
    static final int SKY = 0x8FD3FF;

    private static final class Meta {
        final Map<String, String[]> glyphs = new HashMap<>();
        int pw, pad, right, head, pitch, bottom, slots, barW;
        int[] strips;
    }

    private static Meta meta;
    private static boolean tried;

    private static synchronized Meta meta() {
        if (tried) return meta;
        tried = true;
        try (InputStream in = VanillaQuestPanel.class.getResourceAsStream("/mmorpg/vanilla/gui/questpanel/quest.json")) {
            if (in == null) return null;
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            Meta m = new Meta();
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("glyphs").entrySet()) {
                var a = e.getValue().getAsJsonArray();
                m.glyphs.put(e.getKey(), new String[]{a.get(0).getAsString(), a.get(1).getAsString()});
            }
            JsonObject l = o.getAsJsonObject("layout");
            m.pw = l.get("pw").getAsInt();
            m.pad = l.get("pad").getAsInt();
            m.right = l.get("right").getAsInt();
            m.head = l.get("head").getAsInt();
            m.pitch = l.get("pitch").getAsInt();
            m.bottom = l.get("bottom").getAsInt();
            m.slots = l.get("slots").getAsInt();
            m.barW = l.get("bar_w").getAsInt();
            var st = l.getAsJsonArray("strips");
            m.strips = new int[st.size()];
            for (int i = 0; i < st.size(); i++) m.strips[i] = st.get(i).getAsInt();
            meta = m;
        } catch (Exception e) {
            Mmorpg.LOG.warn("[vanilla] quest panel glyphs: {}", e.toString());
        }
        return meta;
    }

    static final Identifier FONT = Mmorpg.rpg("quest");
    static final Identifier HEAD = Mmorpg.rpg("quest_h");

    static Identifier text(int s) {
        return Mmorpg.rpg("quest_t" + s);
    }

    static Identifier num(int s) {
        return Mmorpg.rpg("quest_n" + s);
    }

    /** 줄 칸 수 (그림이 없으면 9) */
    public static int slots() {
        Meta m = meta();
        return m == null ? 9 : m.slots;
    }

    /** 목표 · 이름 글자가 들어갈 너비 (px) — 퀘스트 이름 · 그림 뒤 글자 · 다른 퀘스트 이름 */
    public static int titleWidth() {
        Meta m = meta();
        return m == null ? 130 : m.pw - m.pad - m.right;
    }

    public static int afterIconWidth() {
        return titleWidth() - 11;
    }

    public static int otherWidth() {
        return titleWidth() - 9 - 30;
    }

    /** 판 높이 (px) */
    public static int height(Model model) {
        Meta m = meta();
        if (m == null) return 0;
        return m.head + m.pitch * Math.min(model.rows().size(), m.slots) + m.bottom;
    }

    /** 판의 세로 자리 · 바닐라 바탕 띠 길이를 맞추는 빈 줄 수 (띠 = 9 × 줄 + 10 ≤ 판 높이) */
    public static int fillerLines(Model model) {
        return Math.max(1, (height(model) - 10) / 9);
    }

    /** 글자 너비 (갈무리9 글자판) */
    public static int width(String s) {
        return VanillaGui.width(VanillaHud.drawableKeep(s));
    }

    /** 너비 px 안으로 (넘으면 …) */
    public static String fit(String s, int px) {
        if (s == null) return "";
        String t = s.replaceAll("§.", "");
        if (width(t) <= px) return t;
        int dots = width("…");
        StringBuilder b = new StringBuilder();
        int w = 0;
        for (int i = 0; i < t.length(); ) {
            int cp = t.codePointAt(i);
            String c = new String(Character.toChars(cp));
            int cw = width(c);
            if (w + cw + dots > px) break;
            b.append(c);
            w += cw;
            i += Character.charCount(cp);
        }
        return b.toString().stripTrailing() + "…";
    }

    /** 너비 px 로 줄 바꿈 (빈칸 자리에서 — 빈칸이 없으면 글자에서), 많아야 max 줄 (마지막 줄은 … 로 자름) */
    public static List<String> wrap(String s, int px, int max) {
        List<String> out = new ArrayList<>();
        String rest = s == null ? "" : s.replaceAll("§.", "").trim();
        while (!rest.isEmpty() && out.size() < max) {
            if (width(rest) <= px || out.size() == max - 1) {
                out.add(fit(rest, px));
                break;
            }
            int cut = -1;
            int w = 0;
            int lastSpace = -1;
            for (int i = 0; i < rest.length(); ) {
                int cp = rest.codePointAt(i);
                int cw = width(new String(Character.toChars(cp)));
                if (w + cw > px) {
                    cut = i;
                    break;
                }
                if (cp == ' ') lastSpace = i;
                w += cw;
                i += Character.charCount(cp);
            }
            if (cut < 0) cut = rest.length();
            int at = lastSpace > 0 ? lastSpace : cut;
            out.add(rest.substring(0, at).trim());
            rest = rest.substring(at).trim();
        }
        return out;
    }

    /** 판 (점수판 제목 글자) — 그림 글꼴이 없으면 머리 글자만 */
    public static Component title(Model model) {
        Meta m = meta();
        if (m == null) return Component.literal(model.head());
        int accent = model.main() ? GOLD : GREEN;
        int left = -(m.pw - 2);
        int right = 1 - m.right;          // 글자 오른쪽 끝 (그다음 칸이 테)
        VanillaHud.Line line = new VanillaHud.Line();
        put(line, m, "head_bg", left, WHITE);
        put(line, m, "head_accent", left, accent);
        put(line, m, "gem", left + m.pad, accent);
        line.text(HEAD, left + m.pad + 10, model.head(), accent, 0);
        if (model.tag() != null && !model.tag().isEmpty()) line.text(HEAD, right - (width(model.tag()) - 1), model.tag(), DIM, 0);
        int s = 0;
        for (Row r : model.rows()) {
            if (s >= m.slots) break;
            put(line, m, "mid" + s, left, WHITE);
            put(line, m, "accent_mid" + s, left, accent);
            row(line, m, r, s, left, right);
            s++;
        }
        put(line, m, "bot" + s, left, WHITE);
        put(line, m, "accent_bot" + s, left, accent);
        line.move(0);
        return line.build();
    }

    private static void row(VanillaHud.Line line, Meta m, Row r, int s, int left, int right) {
        int x = left + m.pad;
        switch (r.kind()) {
            case TITLE -> line.text(text(s), x, r.text(), WHITE, 0);
            case OBJ -> {
                put(line, m, "box_" + s, x, SOFT);
                line.text(text(s), x + 11, r.text(), SOFT, 0);
            }
            case OBJ2 -> line.text(text(s), x + 11, r.text(), SOFT, 0);
            case DONE -> {
                put(line, m, "check_" + s, x, GREEN);
                line.text(text(s), x + 11, r.text(), GREEN, 0);
            }
            case TALK -> {
                put(line, m, "talk_" + s, x, GOLD);
                line.text(text(s), x + 12, r.text(), WHITE, 0);
            }
            case BAR -> {
                int bx = x + 11;
                put(line, m, "bar_bg_" + s, bx, WHITE);
                int w = r.b() > 0 ? (int) Math.round(m.barW * Math.max(0, Math.min(1, r.a() / (double) r.b()))) : 0;
                if (r.a() > 0) w = Math.max(1, w);
                strips(line, m, "fill", s, bx, w, GOLD);
                strips(line, m, "shine", s, bx, w, WHITE);
                String t = r.a() + "/" + r.b();
                line.text(num(s), right - (VanillaGui.numWidth(t) - 1), t, WHITE, 0);
            }
            case NAV -> {
                put(line, m, "arrow" + Math.floorMod(r.a(), 8) + "_" + s, x - 1, GOLD);
                line.text(text(s), x + 11, r.text(), WHITE, 0);
                if (r.extra() != null && !r.extra().isEmpty()) line.text(text(s), x + 11 + width(r.text()) + 3, r.extra(), SKY, 0);
            }
            case HERE -> {
                put(line, m, "pin_" + s, x, GOLD);
                line.text(text(s), x + 11, r.text(), GOLD, 0);
            }
            case OTHER -> {
                line.text(text(s), x + 2, "·", DIM, 0);
                line.text(text(s), x + 9, r.text(), DIM, 0);
                if ("✔".equals(r.extra())) put(line, m, "check_" + s, right - 8, GREEN);
                else if (r.extra() != null && !r.extra().isEmpty()) line.text(num(s), right - (VanillaGui.numWidth(r.extra()) - 1), r.extra(), DIM, 0);
            }
            case MORE -> line.text(text(s), x + 9, r.text(), DIM, 0);
            case GAP -> {
            }
        }
    }

    private static void put(VanillaHud.Line line, Meta m, String name, int x, int rgb) {
        String[] g = m.glyphs.get(name);
        if (g != null) line.raw(FONT, x, g[0], Integer.parseInt(g[1]), rgb, 0);
    }

    private static void strips(VanillaHud.Line line, Meta m, String kind, int s, int x, int w, int rgb) {
        int at = x;
        int left = w;
        for (int k : m.strips) {
            while (left >= k) {
                put(line, m, kind + "_" + k + "_" + s, at, rgb);
                at += k;
                left -= k;
            }
        }
    }
}
