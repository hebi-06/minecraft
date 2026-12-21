package mmorpg.fabric.vanilla;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import eu.pb4.sgui.api.elements.GuiElement;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.field.WorldMap;
import mmorpg.fabric.quest.Quests;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 2026-12-21 세계 지도 쪽 (VanillaMenu.Page.MAP — 사용자 "지도에서 해당 섬을 누르면 이동 · 최소 조건이 안되면 지도에서 검은색 실루엣만"):
 * 바탕 (VanillaGui.Bg.MAP — 바다 · 금테 · 나침반) 위에 섬 그림 글자 (rpg:map_isl — 열린 섬 = 색 + 이름, 잠긴 섬 = 검은 실루엣) · 지금 있는 섬 핀
 * (rpg:map_here). 섬을 덮는 칸 (map.json islands.cells — 가방 자리 줄 6 ~ 9 까지) 에 보이지 않는 단추 (마우스를 올리면 이름 · 조건, 누르면 이동).
 * 그림 · 칸 자리는 tools/vanilla_map.py 가 만든 map.json.
 */
final class VanillaWorldMap {
    private VanillaWorldMap() {}

    /** 그림 글자: 글꼴 · 글자 · 너비 · 왼쪽 x (창 기준) */
    record Glyph(Identifier font, String ch, int adv, int x) {}

    /** 섬 자리: 누르는 칸 [줄, 칸] */
    record Spot(List<int[]> cells) {}

    private static Map<String, Glyph> glyphs;
    private static Map<String, Spot> spots;

    static synchronized void load() {
        if (glyphs != null) return;
        Map<String, Glyph> gl = new HashMap<>();
        Map<String, Spot> sp = new HashMap<>();
        try (InputStream in = VanillaWorldMap.class.getResourceAsStream("/mmorpg/vanilla/gui/map/map.json")) {
            if (in != null) {
                JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("glyphs").entrySet()) {
                    JsonObject g = e.getValue().getAsJsonObject();
                    gl.put(e.getKey(), new Glyph(Identifier.parse(g.get("font").getAsString()), g.get("char").getAsString(),
                            g.get("adv").getAsInt(), g.get("x").getAsInt()));
                }
                for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("islands").entrySet()) {
                    List<int[]> cells = new ArrayList<>();
                    for (JsonElement c : e.getValue().getAsJsonObject().getAsJsonArray("cells")) {
                        JsonArray a = c.getAsJsonArray();
                        cells.add(new int[]{a.get(0).getAsInt(), a.get(1).getAsInt()});
                    }
                    sp.put(e.getKey(), new Spot(cells));
                }
            }
        } catch (Exception e) {
            Mmorpg.LOG.warn("[vanilla] world map: {}", e.toString());
        }
        glyphs = gl;
        spots = sp;
    }

    /** 시험: 섬의 누르는 칸 */
    static List<int[]> cellsOf(String island) {
        load();
        Spot s = spots.get(island);
        return s == null ? List.of() : s.cells();
    }

    static boolean hasGlyph(String name) {
        load();
        return glyphs.containsKey(name);
    }

    private static void draw(VanillaGui.Title t, String name) {
        Glyph g = glyphs.get(name);
        if (g != null) t.raw(g.x(), g.font(), g.ch(), g.adv(), VanillaGui.WHITE);
    }

    static void render(VanillaMenu.MenuGui g, VanillaGui.Title t) {
        load();
        ServerPlayer sp = g.sp;
        WorldMap.check(sp);
        WorldMap.Island here = WorldMap.here(sp);
        long best = WorldMap.bestCp(sp);
        // 제목 줄: 세계 지도 · 레벨 · 가장 높았던 전투력
        t.text(10, 0, "세계 지도", VanillaGui.GOLD);
        String cp = VanillaGui.commas(best);
        t.right(166, 0, cp, VanillaGui.CREAM);
        t.text(166 - VanillaGui.width(cp) - VanillaGui.width(VanillaGui.POWER) - 2, 0, VanillaGui.POWER, VanillaGui.WHITE);
        String lv = "Lv." + (WorldMap.preview != null ? WorldMap.preview[0] : (int) Quests.questLevel(sp));
        t.right(166 - VanillaGui.width(cp) - VanillaGui.width(VanillaGui.POWER) - 8, 0, lv, VanillaGui.MUTED);
        for (WorldMap.Island i : WorldMap.ISLANDS) {
            boolean open = WorldMap.unlocked(sp, i);
            draw(t, "isl_" + i.id() + (open ? "" : "_dark"));
            Spot s = spots.get(i.id());
            if (s == null) continue;
            ItemStack icon = open ? openTip(i, here == i) : lockedTip(sp, i);
            GuiElement.ClickCallback cb = (ix, type, a, gui) -> click(g, i, type.isRight);
            for (int[] rc : s.cells()) g.set(rc[0], rc[1], icon, cb);
        }
        if (here != null) draw(t, "here_" + here.id());
    }

    private static ItemStack openTip(WorldMap.Island i, boolean here) {
        List<String> lore = new ArrayList<>();
        if (here) lore.add("§a◆ 지금 여기");
        if (i.stones().size() > 1) {
            lore.add("§e좌클릭 §7" + stoneName(i.stones().get(0)));
            lore.add("§e우클릭 §7" + stoneName(i.stones().get(1)));
        } else {
            lore.add("§7" + stoneName(i.stones().get(0)));
            lore.add("");
            lore.add("§e눌러서 이동");
        }
        return VanillaGui.blank("§e" + i.name(), lore);
    }

    private static ItemStack lockedTip(ServerPlayer sp, WorldMap.Island i) {
        List<String> lore = new ArrayList<>();
        lore.add("§7아직 열리지 않은 섬");
        lore.add("");
        lore.add("§f열리는 조건");
        for (String l : WorldMap.conditionLines(sp, i)) lore.add(" " + l);
        return VanillaGui.blank("§8???", lore);
    }

    private static String stoneName(String id) {
        for (mmorpg.fabric.field.FieldWaystones.Stone s : mmorpg.fabric.field.FieldWaystones.stones()) if (s.id().equals(id)) return s.name();
        return id;
    }

    private static void click(VanillaMenu.MenuGui g, WorldMap.Island i, boolean right) {
        ServerPlayer sp = g.sp;
        if (!WorldMap.unlocked(sp, i)) {
            mmorpg.fabric.skill.SkillFx.playFor(sp, "note.bass", 0.6, 0.5);
            return;
        }
        if (WorldMap.travel(sp, i, right)) g.close();
    }
}
