package mmorpg.fabric.vanilla;

import com.google.gson.JsonElement;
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
import java.util.function.IntConsumer;
import mmorpg.core.Obj;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.ui.Forms;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * 2026-12-28 보스 도전 창 (사용자 "보스 진행 또는 포기 창도 바꾸자 UI 로" — 예전 대화창 「…에게 도전」 · 도전 / 취소 를 그림 창으로, 그림 많이 · 글 적게).
 * <ul>
 * <li>줄 0: [초월] · [레이드] 표 · 이름 (금) · 수식어 · 닫기 (칸 8)</li>
 * <li>왼쪽 초상 판 (칸 0 ~ 4 · 줄 1 ~ 5): 보스 그림 (글꼴 rpg:boss_pt — tools/vanilla_boss_gui.py 가 게임 모델을 그린 카드) — 마우스를 올리면 예전 창의 글 전부</li>
 * <li>오른쪽 (칸 5 ~ 8): 줄 1 그림 넷 (레벨 · 권장 인원 · 제한 시간 · 다시 도전) + 줄 2 값, 줄 3 ~ 4 보상 칸 (범위는 설명), 줄 5 함께 싸울 파티 (머리)</li>
 * <li>아래 (가방 자리): 큰 단추 「도전」 (칸 0 ~ 4 · 줄 6 ~ 7) · 「취소」 (칸 5 ~ 8) + 이름 띠 (줄 8)</li>
 * </ul>
 * 고르면 한 번만 onSel (0 도전 · 1 취소 · 닫으면 -1 — VanillaMenu.MenuGui.dropBoss). 바탕 그림 tools/vanilla_gui.py menu_boss.
 */
public final class VanillaBossPage {
    private VanillaBossPage() {}

    /** 열린 도전 하나 (고르면 한 번만) */
    static final class Ask {
        final Bosses.Challenge info;
        private IntConsumer onSel;

        Ask(Bosses.Challenge info, IntConsumer onSel) {
            this.info = info;
            this.onSel = onSel;
        }

        void fire(int sel) {
            IntConsumer c = onSel;
            onSel = null;
            if (c == null) return;
            try {
                c.accept(sel);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[vanilla] boss challenge pick", e);
            }
        }
    }

    record Glyph(Identifier font, String ch, int adv, int x) {}

    private static Map<String, Glyph> glyphs;

    static synchronized Map<String, Glyph> glyphs() {
        if (glyphs != null) return glyphs;
        Map<String, Glyph> gl = new HashMap<>();
        try (InputStream in = VanillaBossPage.class.getResourceAsStream("/mmorpg/vanilla/gui/boss/boss.json")) {
            if (in != null) {
                JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("glyphs").entrySet()) {
                    JsonObject g = e.getValue().getAsJsonObject();
                    gl.put(e.getKey(), new Glyph(Identifier.parse(g.get("font").getAsString()), g.get("char").getAsString(), g.get("adv").getAsInt(),
                            g.get("x").getAsInt()));
                }
            }
        } catch (Exception e) {
            Mmorpg.LOG.warn("[vanilla] boss portraits: {}", e.toString());
        }
        glyphs = gl;
        return gl;
    }

    /** 그림이 있는 보스인지 (시험) */
    public static boolean hasPortrait(String key) {
        return portrait(key, key) != null;
    }

    /** 그림: 그 키 → 제단 키 → 갈래 이름을 뗀 키 (surtr_wall → surtr) */
    static Glyph portrait(String key, String altarKey) {
        Map<String, Glyph> gl = glyphs();
        if (key != null && gl.containsKey(key)) return gl.get(key);
        if (altarKey != null && gl.containsKey(altarKey)) return gl.get(altarKey);
        for (String k : new String[] {key, altarKey}) {
            if (k == null) continue;
            int i = k.lastIndexOf('_');
            if (i > 0 && gl.containsKey(k.substring(0, i))) return gl.get(k.substring(0, i));
        }
        return null;
    }

    /** Bosses.challengeWindow: 모드 없는 클라이언트면 그림 창을 열고 true (모드 클라이언트 · 시험 HEADLESS 는 예전 글 창) */
    public static boolean open(ServerPlayer sp, Arena.Altar a, Obj def, IntConsumer onSel) {
        if (sp == null || sp.isRemoved() || a == null || def == null) return false;
        if (Forms.HEADLESS.contains(sp.getUUID()) || Forms.canShow(sp) || !VanillaForms.supports(sp)) return false;
        VanillaMenu.openBoss(sp, new Ask(Bosses.challengeInfo(sp, a, def), onSel));
        return true;
    }

    static void render(VanillaMenu.MenuGui g, VanillaGui.Title t) {
        ServerPlayer sp = g.sp;
        g.set(0, 8, VanillaGui.blank("§c닫기", List.of("§7도전하지 않음")), VanillaMenu.MenuGui.left(g::close));
        Ask ask = g.bossAsk;
        if (ask == null) {
            VanillaMenu.title(t, "보스");
            return;
        }
        Bosses.Challenge c = ask.info;
        // 제목: 표 · 이름 · 수식어 (닫기 칸 앞까지)
        int x = 10;
        if (c.transcend()) {
            t.text(x, 0, "[초월]", 0xFF5A4A);
            x += VanillaGui.width("[초월]") + 4;
        } else if (c.raid()) {
            t.text(x, 0, "[레이드]", 0xFF7AD0);
            x += VanillaGui.width("[레이드]") + 4;
        }
        t.text(x, 0, c.name(), VanillaGui.GOLD);
        x += VanillaGui.width(c.name()) + 5;
        if (!c.title().isEmpty() && x < 140) t.text(x, 0, VanillaGui.fit(c.title(), VanillaGui.cellX(8) - 4 - x), VanillaGui.MUTED);
        // 초상 (그림 글자) · 칸 0 ~ 4 · 줄 1 ~ 5 = 예전 창의 글 (마우스를 올리면)
        Glyph pg = portrait(c.key(), c.altarKey());
        if (pg != null) t.raw(pg.x(), pg.font(), pg.ch(), pg.adv(), VanillaGui.WHITE);
        List<String> detail = new ArrayList<>();
        for (String line : c.detail()) if (!line.isBlank()) detail.add("§7" + line);
        ItemStack info = VanillaGui.blank("§6§l" + c.name() + " §r§eLv." + c.level(), detail);
        for (int r = 1; r <= 5; r++) for (int col = 0; col <= 4; col++) g.set(r, col, info, null);
        // 줄 1 그림 넷 (바탕에 그려짐 — 설명만) · 줄 2 값
        String lim = c.limitMin() > 0 ? c.limitMin() + "분" : "-";
        String[] value = {String.valueOf(c.level()), c.recommendShort(), lim, c.againShort()};
        String[] name = {"§e레벨 " + c.level(), "§a권장: §f" + c.recommend(),
                c.limitMin() > 0 ? "§c제한 시간 " + c.limitMin() + "분" + (c.world() ? " §8(월드 보스)" : "") : "§7제한 시간 없음", "§b다시 도전 §f" + c.again()};
        List<List<String>> lore = List.of(List.of("§7보스 레벨"), List.of(partyLine(sp)),
                c.limitMin() > 0 ? List.of("§7넘기면 필드 안 모두 즉사") : List.of(), List.of(c.raid() ? "§7보상을 받은 주에는 돕기만 (보상 없음)" : "§7재사용 대기는 사람마다"));
        int[] rgb = {0xFFD678, 0x8CE6A0, 0xFF8A7A, 0x8CDCF0};
        for (int i = 0; i < 4; i++) {
            g.set(1, 5 + i, VanillaGui.blank(name[i], lore.get(i)), null);
            // 작은 숫자판 (갈무리7 — 3~4 · 10분 · 주1회 도 칸 너비 18 안에: 갈무리9 로는 넓어 옆 값과 붙음 — CI 52266017362 영상)
            t.numCenter(VanillaGui.cellX(5 + i) + 9, VanillaGui.rowLine(2), value[i], rgb[i]);
        }
        // 보상 (줄 3 ~ 4 · 여덟 칸 — 넘치면 마지막 칸에 나머지를 모아)
        List<ItemStack> loot = lootIcons(sp, c);
        for (int i = 0; i < loot.size() && i < 8; i++) g.set(3 + i / 4, 5 + i % 4, loot.get(i), null);
        // 함께 싸울 파티 (줄 5 · 머리 넷)
        partyHeads(g, sp);
        // 아래 큰 단추: 도전 (칸 0 ~ 4) · 취소 (칸 5 ~ 8) + 이름 띠
        List<String> goLore = new ArrayList<>();
        goLore.add(c.field() ? "§7결계가 닫힐 때 원 안에 있는 " + (mmorpg.fabric.party.Parties.of(sp) == null ? "사람" : "파티원") + "만 싸움" : "§7소환진이 열리고 3초 뒤 싸움");
        goLore.add("§7끝날 때까지 나가면 다시 들어오지 못함");
        ItemStack go = VanillaGui.blank("§c§l도전", goLore);
        ItemStack no = VanillaGui.blank("§f취소", List.of("§7도전하지 않음"));
        for (int r = 6; r <= 7; r++) {
            for (int col = 0; col <= 4; col++) g.set(r, col, go, VanillaMenu.MenuGui.left(() -> choose(g, 0)));
            for (int col = 5; col <= 8; col++) g.set(r, col, no, VanillaMenu.MenuGui.left(() -> choose(g, 1)));
        }
        label(t, 0, 4, "도전", 0xFF8A7A);
        label(t, 5, 8, "취소", VanillaGui.CREAM);
    }

    private static void label(VanillaGui.Title t, int c0, int c1, String s, int rgb) {
        int w = VanillaGui.width(s);
        int left = VanillaGui.cellX(c0) + 1, right = VanillaGui.cellX(c1) + 16;
        t.text(left + (right - left + 1 - w) / 2, VanillaGui.cellY(8), s, rgb);
    }

    /** 고름: 창을 닫고 한 번만 */
    static void choose(VanillaMenu.MenuGui g, int sel) {
        Ask a = g.bossAsk;
        g.bossAsk = null;
        SkillFx.playFor(g.sp, sel == 0 ? "entity.ender_dragon.growl" : "ui.button.click", sel == 0 ? 1.4 : 1.2, sel == 0 ? 0.35 : 0.3);
        g.closeThen(p -> {
            if (a != null) a.fire(sel);
        });
    }

    private static String partyLine(ServerPlayer sp) {
        mmorpg.fabric.party.Parties.Party party = mmorpg.fabric.party.Parties.of(sp);
        return party == null ? "§7파티 없음 — 혼자 싸움 §8(/파티)" : "§7파티 " + party.size() + "명이 함께 싸움";
    }

    /** 줄 5: 파티원 머리 (없으면 내 머리 하나 — 혼자) */
    private static void partyHeads(VanillaMenu.MenuGui g, ServerPlayer sp) {
        mmorpg.fabric.party.Parties.Party party = mmorpg.fabric.party.Parties.of(sp);
        List<UUID> ids = party == null ? List.of(sp.getUUID()) : party.ordered();
        for (int i = 0; i < ids.size() && i < 4; i++) {
            UUID id = ids.get(i);
            String n = party == null ? sp.getGameProfile().name() : party.name(id);
            ItemStack head = new ItemStack(Items.PLAYER_HEAD);
            if (n != null && !n.isEmpty()) head.set(DataComponents.PROFILE, ResolvableProfile.createUnresolved(n));
            boolean me = id.equals(sp.getUUID());
            g.set(5, 5 + i, VanillaGui.named(head, (me ? "§a" : "§f") + n, List.of(party == null ? "§7파티 없음 — 혼자 싸움 §8(/파티)" : me ? "§7나" : "§7파티원")), null);
        }
    }

    /** 보상 칸 그림 (범위는 설명) — 여덟 칸이 넘으면 마지막 칸에 나머지 이름 */
    static List<ItemStack> lootIcons(ServerPlayer sp, Bosses.Challenge c) {
        List<ItemStack> out = new ArrayList<>();
        List<String> rest = new ArrayList<>();
        for (Bosses.ChallengeLoot l : c.loot()) {
            String amount = l.lo() == l.hi() ? String.valueOf(l.hi()) : l.lo() + "~" + l.hi();
            String title = color(l.kind()) + l.name() + " §f" + amount + (l.kind().equals("cube") || l.kind().startsWith("ticket") || l.kind().equals("item") ? "개" : "");
            ItemStack icon = icon(sp, l, c.level());
            if (icon.isEmpty()) continue;
            if (out.size() >= 7 && c.loot().size() > 8) {
                rest.add(title);
                continue;
            }
            out.add(VanillaGui.named(icon, title, lootLore(l)));
        }
        if (!rest.isEmpty()) {
            out.add(VanillaGui.named(VanillaGui.icon(Mmorpg.rpg("icon/loot_sack"), "", List.of()), "§e그 밖의 보상", rest));
        }
        return out;
    }

    private static String color(String kind) {
        return switch (kind) {
            case "gold" -> "§6";
            case "silver" -> "§f";
            case "xp" -> "§a";
            case "ticket" -> "§b";
            case "ticket_adv" -> "§d";
            case "cube" -> "§e";
            default -> "§7";
        };
    }

    private static List<String> lootLore(Bosses.ChallengeLoot l) {
        return switch (l.kind()) {
            case "cube" -> List.of("§7열면 등급이 정해지는 장비 상자", "§7등급 확률은 몬스터 드랍과 같음");
            case "xp" -> List.of("§7최고 레벨이면 없음");
            case "gold" -> List.of("§7장터 · 꾸미기 화폐");
            default -> List.of("§7잡은 사람마다");
        };
    }

    private static ItemStack icon(ServerPlayer sp, Bosses.ChallengeLoot l, int level) {
        try {
            return switch (l.kind()) {
                case "gold" -> VanillaGui.icon(Mmorpg.rpg("gold_coin"), "", List.of());
                case "silver" -> VanillaGui.icon(Mmorpg.rpg("silver_coin"), "", List.of());
                case "xp" -> VanillaGui.icon(Mmorpg.rpg("icon/level_badge"), "", List.of());
                case "ticket" -> mmorpg.fabric.rune.RuneItems.ticket(1, false);
                case "ticket_adv" -> mmorpg.fabric.rune.RuneItems.ticket(1, true);
                case "cube" -> cube(sp, level);
                default -> {
                    Item it = l.item() == null ? null : mmorpg.fabric.gear.GearItems.byId(l.item());
                    yield it == null ? ItemStack.EMPTY : new ItemStack(it);
                }
            };
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[vanilla] boss loot icon {}", l.kind(), e);
            return ItemStack.EMPTY;
        }
    }

    /** 그 자리 섬의 장비 큐브 그림 (없으면 아무 섬 — 미드가르드 그림) */
    private static ItemStack cube(ServerPlayer sp, int level) {
        ItemStack st = ItemStack.EMPTY;
        if (mmorpg.core.ArmorGear.enabled() && sp.level() instanceof ServerLevel lv) {
            mmorpg.core.ArmorGear.Island isle = mmorpg.core.ArmorGear.dropIsland(mmorpg.fabric.gear.ArmorSystem.fieldIslandAt(lv, sp.position()), level);
            st = mmorpg.fabric.gear.GearCubes.stack(isle, 1);
        }
        return st.isEmpty() ? VanillaGui.icon(Mmorpg.rpg("gear_cube_midgard"), "", List.of()) : st;
    }
}
