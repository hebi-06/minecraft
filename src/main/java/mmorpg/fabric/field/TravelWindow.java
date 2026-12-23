package mmorpg.fabric.field;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElement;
import eu.pb4.sgui.api.elements.SimpleGuiElement;
import eu.pb4.sgui.api.gui.SimpleGui;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.ui.Forms;
import mmorpg.fabric.vanilla.VanillaGui;
import mmorpg.fabric.vanilla.VanillaTalk;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-23 섬 안 이동 창 (사용자 "해당 섬에서 메뉴판에서 이동 UI에서도 기본적인 마크 UI말고 우리 UI로 세련되게 만들고 싶음"): 모드 없는 클라이언트의 메뉴 「이동」 ·
 * 이동 지점 돌을 바닐라 버튼 목록 대신 섬 지도 창으로 (tools/vanilla_travel.py — 섬마다 바탕).
 * <ul>
 * <li>위 판 = 그 섬을 위에서 본 지도: 갈 곳마다 핀 (칸 아이템 rpg:vui/pin_&lt;종류&gt; — 지도 위 자리에서 가장 가까운 빈 칸, 마우스를 올리면 이름 · 거리 · 방향,
 * 누르면 1초 모아 그 자리로) · 지금 내 자리 (흰 핀)</li>
 * <li>아래 빠른 줄 셋 = 지금 퀘스트 갈 곳 · 마을 · 항구 (없으면 작은 마을), 맨 아래 = 세계 지도 · 닫기</li>
 * </ul>
 * 바탕이 없는 섬 (travel.json 에 없음) 은 예전 버튼 목록 (IslandTravel).
 */
public final class TravelWindow {
    private TravelWindow() {}

    private static final Map<UUID, Gui> OPEN = new ConcurrentHashMap<>();
    /** 지도 자리 (월드 → 창: 창 x = mx + (x − wx) × f) */
    record MapMeta(double wx, double wz, int mx, int my, double f) {}

    private static Map<String, MapMeta> meta;
    /** 빠른 줄 (줄 6 ~ 8) 의 글자 줄 · 단추 글 가운데 */
    static final int[] QUICK_D = {138, 156, 174};
    static final int LABEL_X = 28, RIGHT = 164, MAP_X = 52, CLOSE_X = 132, BAR_D = 196;
    /** 핀이 제 자리에서 멀어도 되는 거리 (창 px — 더 멀면 빼고 빠른 줄 · 목록에만) */
    static final double PIN_REACH = 30;

    static {
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> OPEN.remove(h.player.getUUID()));
    }

    private static synchronized Map<String, MapMeta> meta() {
        if (meta != null) return meta;
        Map<String, MapMeta> m = new HashMap<>();
        try (InputStream in = TravelWindow.class.getResourceAsStream("/mmorpg/vanilla/gui/travel/travel.json")) {
            if (in != null) {
                JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (String k : o.keySet()) {
                    JsonObject e = o.getAsJsonObject(k);
                    m.put(k, new MapMeta(e.get("wx").getAsDouble(), e.get("wz").getAsDouble(), e.get("mx").getAsInt(), e.get("my").getAsInt(), e.get("f").getAsDouble()));
                }
            }
        } catch (Exception e) {
            Mmorpg.LOG.warn("[travel] map meta: {}", e.toString());
        }
        meta = m;
        return m;
    }

    /** 이 창으로 보여 줄 사람 (모드 없는 클라이언트) */
    public static boolean supports(ServerPlayer sp) {
        return sp != null && !Forms.HEADLESS.contains(sp.getUUID()) && !Forms.canShow(sp) && mmorpg.fabric.vanilla.VanillaForms.supports(sp);
    }

    /** 열기 (그 섬의 바탕이 없으면 false — 부르는 쪽이 예전 목록) */
    static boolean open(ServerPlayer sp, String island, String name, List<IslandTravel.Dest> dests) {
        MapMeta mm = meta().get(island);
        VanillaGui.Bg bg = VanillaGui.Bg.travel(island);
        if (mm == null || bg == null) return false;
        Gui g = new Gui(sp, island, name, dests, mm, bg);
        g.render();
        OPEN.put(sp.getUUID(), g);
        g.open();
        SkillFx.playFor(sp, "item.book.page_turn", 1.0, 0.6);
        return true;
    }

    /** 열린 이동 창 (시험 — 없으면 null) */
    public static Gui current(ServerPlayer sp) {
        Gui g = sp == null ? null : OPEN.get(sp.getUUID());
        return g != null && g.isOpen() ? g : null;
    }

    public static final class Gui extends SimpleGui {
        final ServerPlayer sp;
        final String island, name;
        final List<IslandTravel.Dest> dests;
        final MapMeta mm;
        final VanillaGui.Bg bg;
        /** 시험: 핀 칸 (칸 번호 → 갈 곳 이름) */
        final Map<Integer, String> pins = new HashMap<>();

        Gui(ServerPlayer sp, String island, String name, List<IslandTravel.Dest> dests, MapMeta mm, VanillaGui.Bg bg) {
            super(MenuType.GENERIC_9x6, sp, true);
            this.sp = sp;
            this.island = island;
            this.name = name;
            this.dests = dests;
            this.mm = mm;
            this.bg = bg;
            setLockPlayerInventory(true);
        }

        public Map<Integer, String> pins() {
            return pins;
        }

        /** 시험: 그 종류의 첫 핀 칸 (없으면 -1) */
        public int pinOf(String kind) {
            for (Map.Entry<Integer, String> e : pins.entrySet()) if (e.getValue().startsWith(kind + ":")) return e.getKey();
            return -1;
        }

        void render() {
            VanillaGui.Title t = new VanillaGui.Title().background(bg);
            t.text(10, 0, VanillaGui.fit("섬 안 이동 · " + name, 120), VanillaGui.GOLD);
            t.right(RIGHT + 2, 0, dests.size() + "곳", VanillaGui.MUTED);
            boolean[] used = new boolean[54];
            pins.clear();
            // 핀 (차례 = 목록 차례 — 퀘스트 · 마을 · 항구 · 작은 마을 · 사냥터 · 보스: 앞의 것이 제 자리에 가까움)
            for (IslandTravel.Dest d : dests) {
                int cell = nearestFree(used, px(d.at().x), py(d.at().z));
                if (cell < 0) continue;
                used[cell] = true;
                pins.put(cell, d.kind() + ":" + d.place());
                setSlot(cell, new SimpleGuiElement(pin(d), click(() -> go(d))));
            }
            // 지금 내 자리 (가까운 빈 칸이 있으면)
            int here = nearestFree(used, px(sp.getX()), py(sp.getZ()));
            if (here >= 0) {
                used[here] = true;
                setSlot(here, new SimpleGuiElement(VanillaGui.icon(Mmorpg.rpg("vui/pin_here"), "§f지금 여기", List.of("§7" + name)), GuiElement.EMPTY_CALLBACK));
            }
            // 빠른 줄 셋
            List<IslandTravel.Dest> quick = quick();
            for (int k = 0; k < 3; k++) {
                int r = 6 + k;
                if (k >= quick.size()) {
                    t.text(LABEL_X, QUICK_D[k], "", VanillaGui.DIM);
                    continue;
                }
                IslandTravel.Dest d = quick.get(k);
                String dist = distance(d);
                int dw = VanillaGui.width(dist);
                VanillaTalk.smallText(t, LABEL_X, QUICK_D[k], d.label(), VanillaGui.CREAM, RIGHT - LABEL_X - dw - 6);
                t.right(RIGHT, QUICK_D[k], dist, VanillaGui.MUTED);
                GuiElement.ClickCallback cb = click(() -> go(d));
                for (int c = 0; c < 9; c++) {
                    ItemStack st = c == 0 ? pin(d) : VanillaTalk.hidden(mmorpg.fabric.ui.UiIcons.blank());
                    setSlot(r * 9 + c, new SimpleGuiElement(st, cb));
                }
            }
            // 단추: 세계 지도 · 닫기
            t.center(MAP_X, BAR_D, "세계 지도", VanillaGui.TEAL);
            t.center(CLOSE_X, BAR_D, "닫기", VanillaGui.MUTED);
            for (int c = 0; c < 9; c++) {
                boolean map = c <= 4;
                ItemStack st = VanillaGui.named(mmorpg.fabric.ui.UiIcons.blank(), map ? "§b세계 지도" : "§7닫기",
                        map ? List.of("§7모든 섬 — 다른 섬으로는 항구의 뱃사공에게") : List.of());
                setSlot(81 + c, new SimpleGuiElement(st, click(map ? () -> {
                    close();
                    WorldMap.open(sp);
                } : this::close)));
            }
            setTitle(t.build());
        }

        /** 빠른 줄: 지금 퀘스트 · 마을 · 항구 (모자라면 작은 마을) */
        private List<IslandTravel.Dest> quick() {
            List<IslandTravel.Dest> out = new ArrayList<>();
            for (String kind : new String[] {"quest", "town", "harbor", "hamlet", "hamlet", "hamlet"}) {
                if (out.size() >= 3) break;
                for (IslandTravel.Dest d : dests) {
                    if (d.kind().equals(kind) && !out.contains(d)) {
                        out.add(d);
                        break;
                    }
                }
            }
            return out;
        }

        private GuiElement.ClickCallback click(Runnable run) {
            return (idx, type, action, g) -> {
                if (type.isLeft || type.isRight) run.run();
            };
        }

        private void go(IslandTravel.Dest d) {
            close();
            IslandTravel.go(sp, d, name);
        }

        /** 핀 아이템 (종류 그림 · 이름 · 거리 · 방향) */
        private ItemStack pin(IslandTravel.Dest d) {
            List<String> lore = new ArrayList<>();
            lore.add("§7" + distance(d) + " · " + IslandTravel.compass(d.at().x - sp.getX(), d.at().z - sp.getZ()) + "쪽");
            lore.add("");
            lore.add("§e눌러서 이동 §8(1초 — 맞거나 움직이면 멈춤)");
            return VanillaGui.icon(Mmorpg.rpg("vui/pin_" + d.kind()), d.label(), lore);
        }

        private String distance(IslandTravel.Dest d) {
            double dist = Math.hypot(d.at().x - sp.getX(), d.at().z - sp.getZ());
            return dist >= 1000 ? String.format(Locale.ROOT, "%.1fkm", dist / 1000) : Math.round(dist) + "m";
        }

        double px(double x) {
            return mm.mx() + (x - mm.wx()) * mm.f();
        }

        double py(double z) {
            return mm.my() + (z - mm.wz()) * mm.f();
        }

        /** 지도 위 자리 (창 px) 에서 가장 가까운 빈 칸 (줄 0 ~ 5) — PIN_REACH 안에 없으면 -1 */
        static int nearestFree(boolean[] used, double x, double y) {
            int best = -1;
            double bd = PIN_REACH * PIN_REACH;
            for (int r = 0; r < 6; r++) {
                for (int c = 0; c < 9; c++) {
                    int i = r * 9 + c;
                    if (used[i]) continue;
                    double cx = 16 + 18 * c, cy = 26 + 18 * r;
                    double dd = (cx - x) * (cx - x) + (cy - y) * (cy - y);
                    if (dd < bd) {
                        bd = dd;
                        best = i;
                    }
                }
            }
            return best;
        }

        @Override
        public boolean onAnyClick(int index, ClickType type, ContainerInput action) {
            return true;
        }

        @Override
        public void onPlayerClose(boolean success) {
            OPEN.remove(sp.getUUID(), this);
        }
    }
}
