package mmorpg.fabric.vanilla;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import mmorpg.fabric.Mmorpg;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2026-12-27 낚시 손맛 게이지 · 채집 막대 · 입질 표시 (사용자 "낚시랑 채집 컨텐츠 만들고 싶음" · 카드 "게이지 붙잡기"): 모드 없는 클라이언트의 액션바 HUD 줄에 그리되
 * 가운데에서 아주 오른쪽 (+K + 자리) 에 두면 리소스 팩 셰이더 (core/text.vsh rpgFishGauge) 가 화면 가운데 조준점 바로 아래로 옮김. 그림은 tools/fish_hud.py
 * (글꼴 rpg:fish — 흰 그림을 글자 색으로 물들임), 글자는 rpg:fish_t&lt;d&gt; (줄 글꼴 — 글자 위 = 줄 위 − 3 + d).
 * <ul>
 * <li>GAUGE: 이름 (등급 색) · 게이지 판 · 붙잡는 칸 (초록 — 물고기가 안이면 밝게) · 물고기 (등급 색 · 전설은 가짜 물고기 하나 더) · 채움 막대 · 도움 글</li>
 * <li>GATHER: 이름 · 채집 막대</li>
 * <li>BITE: 큰 「!」 · 「우클릭!」</li>
 * </ul>
 */
public final class VanillaFishHud {
    private VanillaFishHud() {}

    /** 셰이더와 같은 값 (core/text.vsh rpgFishGauge — 가운데 + 6000) */
    static final int K = 6000;
    static final Identifier FONT = Mmorpg.rpg("fish");
    /** 글자 글꼴의 d: 이름 (y 0) · 우클릭 (y 24) · 도움 글 (y 38) */
    public static final int[] TEXT_D = {3, 27, 41};
    /** 게이지 판 (tools/fish_hud.py TRACK_W) · 안쪽 (테 둘 — 붙잡는 칸 · 물고기가 다니는 곳) */
    public static final int TRACK_W = 184, INNER_X = 3, INNER_W = 178;
    public static final int GBAR_W = 124;
    static final int NO_SHADOW = 0, TEXT_SHADOW = 0xC0101018;

    public enum Mode { GAUGE, GATHER, BITE }

    /**
     * 그릴 것 (자리는 모두 판 안쪽 픽셀): label · labelRgb (이름), zoneX · zoneW (붙잡는 칸 — 안쪽 0 ~ INNER_W), inside (물고기가 칸 안), fishX (물고기 가운데 — 안쪽),
     * fishRgb, ghostX (가짜 물고기 — 없으면 −1), prog · progRgb (채움 0 ~ INNER_W), hint · hintRgb (도움 글 — "" 이면 없음), spark (완벽 빛)
     */
    public record Frame(Mode mode, String label, int labelRgb, int zoneX, int zoneW, boolean inside, int fishX, int fishRgb, int ghostX, int prog, int progRgb,
                        String hint, int hintRgb, boolean spark) {
        public String key() {
            return mode + "," + label + "," + labelRgb + "," + zoneX + "," + zoneW + "," + inside + "," + fishX + "," + fishRgb + "," + ghostX + "," + prog + "," + progRgb
                    + "," + hint + "," + spark;
        }
    }

    /** 그릴 것을 주는 곳 (leisure.Fishing · Gathering 이 채움 — 없으면 null) */
    public static volatile java.util.function.Function<ServerPlayer, Frame> source = sp -> null;

    static Frame frame(ServerPlayer sp) {
        try {
            return source.apply(sp);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Map<String, String[]> glyphs;
    private static int[] strips = {64, 32, 16, 8, 4, 2, 1};

    static Identifier textFont(int d) {
        return Mmorpg.rpg("fish_t" + d);
    }

    /** 줄에 그림 (base = 가운데 기준 자리 → 줄 자리) */
    static void draw(VanillaHud.Line l, int base, Frame f) {
        glyphs();
        int c = base + K;
        switch (f.mode()) {
            case BITE -> {
                glyph(l, c - 6, "bite", 0xFFFFFF);
                String t = f.label() == null || f.label().isEmpty() ? "우클릭!" : f.label();
                l.text(textFont(TEXT_D[1]), c - VanillaGui.width(t) / 2, t, 0xFFE070, TEXT_SHADOW);
            }
            case GATHER -> {
                label(l, c, f);
                int x0 = c - GBAR_W / 2;
                glyph(l, x0, "gbar_frame", 0xFFFFFF);
                strip(l, x0 + 2, Math.max(0, Math.min(GBAR_W - 4, f.prog())), "gbar", f.progRgb());
                hint(l, c, f);
            }
            default -> {
                label(l, c, f);
                int x0 = c - TRACK_W / 2;
                glyph(l, x0, "track", 0xFFFFFF);
                int zx = x0 + INNER_X + Math.max(0, Math.min(INNER_W - 1, f.zoneX()));
                int zw = Math.max(2, Math.min(INNER_W - f.zoneX(), f.zoneW()));
                int zoneRgb = f.inside() ? 0x7CFF9A : 0x3FA866;
                strip(l, zx, zw, "zone", zoneRgb);
                glyph(l, zx, "zone_cap", f.inside() ? 0xE8FFF0 : 0x9AE0B0);
                glyph(l, zx + zw - 1, "zone_cap", f.inside() ? 0xE8FFF0 : 0x9AE0B0);
                if (f.ghostX() >= 0) glyph(l, x0 + INNER_X + f.ghostX() - 6, "fish_ghost", f.fishRgb());
                glyph(l, x0 + INNER_X + Math.max(0, Math.min(INNER_W, f.fishX())) - 6, "fish", f.fishRgb());
                if (f.spark()) {
                    glyph(l, zx - 2, "spark", 0xFFF1A8);
                    glyph(l, zx + zw - 3, "spark", 0xFFF1A8);
                }
                glyph(l, x0, "prog_frame", 0xFFFFFF);
                strip(l, x0 + 2, Math.max(0, Math.min(TRACK_W - 4, f.prog())), "prog", f.progRgb());
                hint(l, c, f);
            }
        }
        l.move(0);
    }

    private static void label(VanillaHud.Line l, int c, Frame f) {
        if (f.label() == null || f.label().isEmpty()) return;
        String t = VanillaHud.drawableKeep(f.label());
        int w = VanillaGui.width(t);
        glyph(l, c - 75, "plate", 0xFFFFFF);
        l.text(textFont(TEXT_D[0]), c - w / 2, t, f.labelRgb(), TEXT_SHADOW);
    }

    private static void hint(VanillaHud.Line l, int c, Frame f) {
        if (f.hint() == null || f.hint().isEmpty()) return;
        String t = VanillaHud.drawableKeep(f.hint());
        l.text(textFont(TEXT_D[2]), c - VanillaGui.width(t) / 2, t, f.hintRgb(), TEXT_SHADOW);
    }

    private static void glyph(VanillaHud.Line l, int x, String name, int rgb) {
        String[] g = glyphs().get(name);
        if (g != null) l.raw(FONT, x, g[0], Integer.parseInt(g[1]), rgb, NO_SHADOW);
    }

    /** 흰 조각 (1 · 2 · 4 … 64) 으로 너비 w 를 채움 */
    private static void strip(VanillaHud.Line l, int x, int w, String kind, int rgb) {
        int at = x;
        int left = w;
        for (int s : strips) {
            while (left >= s) {
                glyph(l, at, kind + "_" + s, rgb);
                at += s;
                left -= s;
            }
        }
    }

    /** 시험용: 이 틀을 그린 줄이 처음 자리로 돌아왔는지 · 그림 수 */
    public static int[] testDraw(Frame f) {
        VanillaHud.Line l = new VanillaHud.Line();
        draw(l, 0, f);
        return new int[] {l.cursor == 0 ? 1 : 0, glyphs().size()};
    }

    /** 그림 글자 표 (fish.json glyphs — 이름 → {글자, 나아감}) */
    static synchronized Map<String, String[]> glyphs() {
        if (glyphs != null) return glyphs;
        Map<String, String[]> m = new HashMap<>();
        try (InputStream in = VanillaFishHud.class.getResourceAsStream("/mmorpg/vanilla/gui/fish/fish.json")) {
            if (in != null) {
                JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (Map.Entry<String, com.google.gson.JsonElement> e : o.getAsJsonObject("glyphs").entrySet()) {
                    com.google.gson.JsonArray a = e.getValue().getAsJsonArray();
                    m.put(e.getKey(), new String[] {a.get(0).getAsString(), a.get(1).getAsString()});
                }
                if (o.has("strips")) {
                    List<Integer> s = new ArrayList<>();
                    for (com.google.gson.JsonElement x : o.getAsJsonArray("strips")) s.add(x.getAsInt());
                    s.sort(java.util.Comparator.reverseOrder());
                    strips = s.stream().mapToInt(Integer::intValue).toArray();
                }
            }
        } catch (Exception e) {
            Mmorpg.LOG.warn("[vanilla] fish glyphs: {}", e.toString());
        }
        glyphs = m;
        return m;
    }
}
