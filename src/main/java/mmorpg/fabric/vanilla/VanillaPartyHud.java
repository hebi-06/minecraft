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
import java.util.UUID;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.RpgData;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.party.Parties;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.objects.PlayerSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * 2026-12-03 파티 창 (사용자 "파티는 왼쪽에 체력하고 닉네임 플레이어 머리 스킨이 보이게" → 고른 자리 "왼쪽 가장자리 가운데"): 나를 뺀 파티원 (최대 셋) 의 틀 —
 * 머리 (글자 속 플레이어 머리 — 스킨 그대로) · 이름 · Lv · 체력 막대 (초록 · 노랑 · 빨강) · 보호막 줄 · 체력 % · 파티장 왕관 · 쓰러짐 · 접속 끊김.
 * <p>
 * 액션바에는 화면 가운데 기준으로만 그릴 수 있어서, 틀을 가운데에서 아주 왼쪽 (−K …) 에 그리고 리소스 팩 셰이더 (assets/minecraft/shaders/core/text.vsh) 가
 * 그 글자들을 화면 왼쪽 가장자리 · 세로 가운데로 옮김: 가운데 기준 x = −(K + 칸 × S + (틀 수 − 1) × C + 머리 × H) + 틀 안 x. 세로 자리는 글꼴의 ascent
 * (틀 위 = 액션바 글자 줄 위 — tools/party_hud.py). 액션바 전체 나아감은 그대로 (VanillaHud.Line 이 처음 자리로 돌아옴).
 */
public final class VanillaPartyHud {
    private VanillaPartyHud() {}

    /** 셰이더와 같은 값 (core/text.vsh rpgPartyFrame) */
    static final int K = 4000, S = 2000, C = 400, H = 200;
    /** 틀 너비 · 체력 막대 (tools/party_hud.py) */
    static final int FRAME_W = 120, BAR_X = 24, BAR_W = 66, RIGHT = 117;
    /** 글자 글꼴의 d (글자 칸 위 = 틀 위 − 3 + d): 이름 · Lv 줄, 쓰러짐 · 접속 끊김 줄 (CI 47095553412 사진: 14 는 이름 줄에 붙어 16 으로) / 숫자 글꼴: 체력 % */
    public static final int[] TEXT_D = {4, 16};
    public static final int[] NUM_D = {14};
    /** 글자 속 머리의 나아감 (26.3 PlayerGlyphProvider GLYPH_INFO = GlyphInfo.simple(8.0F) — CI 셰이더 시험 47092909568) */
    static final int HEAD_ADV = 8;
    static final Identifier FONT = Mmorpg.rpg("party");
    static final int WHITE = 0xFFFFFF, GOLD = 0xFFCC52, MEMBER = 0x7FE0A0, DEAD = 0xFF5050, OFF = 0x808080, LV = 0x9AA2C0, GRAY = 0xB0B0B0,
            SHIELD = 0xFFE9A0, HP_HI = 0x4CE06A, HP_MID = 0xFFD24A, HP_LO = 0xFF4A4A;
    /** 글자 그림자 (이름 · 숫자 — 그림 조각은 그림자 없음) */
    static final int TEXT_SHADOW = 0xC0101018, NO_SHADOW = 0;

    /** 파티원 하나 (나 빼고): 그릴 것 */
    record Frame(UUID id, String name, boolean leader, boolean dead, boolean offline, int fill, int shield, int pct, int level, boolean talking) {
        String key() {
            return id + "," + name + "," + leader + "," + dead + "," + offline + "," + fill + "," + shield + "," + pct + "," + level + "," + talking;
        }
    }

    private static Map<String, String[]> glyphs;
    private static int[] strips = {64, 32, 16, 8, 4, 2, 1};

    /** 사진 시험 (VanillaProbe party:hud): 정한 틀 (null = 파티 그대로) */
    static java.util.function.Function<ServerPlayer, List<Frame>> testFrames;

    /** 이 사람이 볼 파티 틀 (나를 뺀 파티원 — 파티장 먼저, 최대 셋) */
    static List<Frame> frames(ServerPlayer sp) {
        if (testFrames != null) return testFrames.apply(sp);
        Parties.Party party = Parties.of(sp);
        if (party == null) return List.of();
        MinecraftServer s = sp.level().getServer();
        List<Frame> out = new ArrayList<>();
        for (UUID id : party.ordered()) {
            if (id.equals(sp.getUUID())) continue;
            if (out.size() >= 3) break;
            ServerPlayer p = s.getPlayerList().getPlayer(id);
            boolean off = p == null || p.isRemoved() || party.offline(id);
            boolean dead = !off && (p.isDeadOrDying() || !p.isAlive() || mmorpg.fabric.boss.BossGraves.isDown(p)); // 2027-01-02 보스전에서 쓰러져 관전 중
            float max = off ? 1 : Math.max(1F, p.getMaxHealth());
            double ratio = off || dead ? 0 : Math.max(0, Math.min(1, p.getHealth() / max));
            double shield = off || dead ? 0 : Math.max(0, Math.min(1, RpgHealth.shieldOf(p) / max));
            int pct = (int) Math.floor(ratio * 100);
            if (ratio > 0 && pct == 0) pct = 1;
            int fill = (int) Math.round(BAR_W * ratio);
            if (ratio > 0 && fill == 0) fill = 1;
            int level = off ? 0 : Math.min(999, Math.max(RpgData.of(p).lvmax(), p.experienceLevel));
            out.add(new Frame(id, off ? party.name(id) : p.getPlainTextName(), id.equals(party.leader()), dead, off, fill, (int) Math.round(BAR_W * shield), pct, level,
                    mmorpg.fabric.party.PartyChat.talking(id)));
        }
        return out;
    }

    /** 틀들을 액션바 줄에 그림 (base = 가운데 기준 자리 → 줄 자리) */
    static void draw(VanillaHud.Line l, int base, List<Frame> frames) {
        if (frames.isEmpty()) return;
        glyphs();
        int c = frames.size() - 1;
        for (int i = 0; i < frames.size(); i++) {
            Frame f = frames.get(i);
            int x0 = base - (K + i * S + c * C);
            int state = f.dead() ? DEAD : f.offline() ? OFF : f.leader() ? GOLD : MEMBER;
            glyph(l, x0, "panel", f.dead() ? 0xFFB4B4 : f.offline() ? 0xA8A8A8 : WHITE);
            glyph(l, x0 + 1, "accent", state);
            glyph(l, x0 + 3, "head_frame", WHITE);
            l.object(x0 - H + 4, head(f.id()), HEAD_ADV, f.dead() || f.offline() ? 0x707070 : WHITE, NO_SHADOW);
            if (f.dead()) glyph(l, x0 + 4, "head_cover", 0x8A1818);
            if (f.leader()) glyph(l, x0 + 8, "crown", WHITE);
            if (f.talking()) glyph(l, x0 + 15, "bubble", WHITE); // 2026-12-03 파티 채팅 말풍선 (3초)
            String name = fit(f.name(), RIGHT - BAR_X - 3 - (f.level() > 0 ? VanillaGui.width("Lv" + f.level()) : 0));
            if (f.dead() || f.offline()) {
                String t = f.dead() ? "쓰러짐" : "접속 끊김";
                l.text(textFont(TEXT_D[1]), x0 + BAR_X, t, f.dead() ? 0xFF6A6A : 0xA0A0A0, TEXT_SHADOW);
            } else {
                glyph(l, x0 + BAR_X - 1, "bar_frame", WHITE);
                strip(l, x0 + BAR_X, f.fill(), "fill", f.pct() > 60 ? HP_HI : f.pct() > 30 ? HP_MID : HP_LO);
                if (f.shield() > 0) strip(l, x0 + BAR_X, Math.min(BAR_W, f.shield()), "shield", SHIELD);
                String pct = f.pct() + "%";
                l.text(numFont(NUM_D[0]), x0 + RIGHT + 1 - VanillaGui.numWidth(pct), pct, WHITE, TEXT_SHADOW);
            }
            l.text(textFont(TEXT_D[0]), x0 + BAR_X, name, f.dead() || f.offline() ? GRAY : WHITE, TEXT_SHADOW);
            if (f.level() > 0) {
                String lv = "Lv" + f.level();
                l.text(textFont(TEXT_D[0]), x0 + RIGHT - VanillaGui.width(lv), lv, LV, TEXT_SHADOW);
            }
        }
    }

    /**
     * 시험용: 이 사람의 파티 틀을 그린 액션바 조각 — {틀 수, 머리 수, 가장 왼쪽 자리 (가운데 기준), 그린 뒤 처음 자리로 돌아왔는지 (1/0), 틀 이름들 (쉼표 —
     * 파티장 *, 쓰러짐 !, 말풍선 ~)}
     */
    public static Object[] testLayout(ServerPlayer sp) {
        List<Frame> fr = frames(sp);
        VanillaHud.Line l = new VanillaHud.Line();
        draw(l, 0, fr);
        l.move(0);
        int heads = 0;
        for (Component c : l.build().getSiblings()) if (c.getContents() instanceof net.minecraft.network.chat.contents.ObjectContents) heads++;
        int c = Math.max(0, fr.size() - 1);
        int minX = fr.isEmpty() ? 0 : -(K + (fr.size() - 1) * S + c * C + H);
        StringBuilder names = new StringBuilder();
        for (Frame f : fr) names.append(names.length() > 0 ? "," : "").append(f.name()).append(f.leader() ? "*" : "").append(f.dead() ? "!" : "").append(f.talking() ? "~" : "");
        return new Object[] {fr.size(), heads, minX, l.cursor == 0 ? 1 : 0, names.toString()};
    }

    /** 2026-12-03 파티 글꼴 (rpg:party) 의 그림 글자 하나 (파티 채팅 줄의 파티 표시 · 왕관 — 없으면 빈 글자) */
    public static String glyph(String name) {
        String[] g = glyphs().get(name);
        return g == null ? "" : g[0];
    }

    /** 이름을 너비 w 안으로 (넘치면 잘라 ".." ) */
    static String fit(String name, int w) {
        String s = VanillaHud.drawableKeep(name == null ? "" : name);
        if (VanillaGui.width(s) <= w) return s;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            String ch = new String(Character.toChars(cp));
            if (VanillaGui.width(b + ch + "..") > w) break;
            b.append(ch);
            i += Character.charCount(cp);
        }
        return b + "..";
    }

    /** 글자 속 플레이어 머리 (스킨 그대로 · 모자 층 포함 — 클라이언트가 UUID 로 스킨을 찾음) */
    static Component head(UUID id) {
        return Component.object(new PlayerSprite(ResolvableProfile.createUnresolved(id), true));
    }

    static Identifier textFont(int d) {
        return Mmorpg.rpg("party_t" + d);
    }

    static Identifier numFont(int d) {
        return Mmorpg.rpg("party_n" + d);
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

    /** 그림 글자 표 (party.json glyphs — 이름 → {글자, 나아감}) */
    static synchronized Map<String, String[]> glyphs() {
        if (glyphs != null) return glyphs;
        Map<String, String[]> m = new HashMap<>();
        try (InputStream in = VanillaPartyHud.class.getResourceAsStream("/mmorpg/vanilla/gui/party/party.json")) {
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
            Mmorpg.LOG.warn("[vanilla] party glyphs: {}", e.toString());
        }
        glyphs = m;
        return m;
    }
}
