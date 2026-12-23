package mmorpg.fabric.vanilla;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElement;
import mmorpg.core.Relics;
import mmorpg.core.StatTree;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.gear.RelicItem;
import mmorpg.fabric.gear.WeaponEnhance;
import mmorpg.fabric.relic.RelicSystem;
import mmorpg.fabric.skill.SkillFx;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 모드 없는 클라이언트의 아티팩트 판 (2026-12-23 사용자 "아티팩트도 바꾸는게 안되고 있음" — 예전엔 메뉴의 「유물」 단추가 채팅 요약만 보여 줘서, 판이
 * 차면 바꿔 꽂을 길도 · 칸의 스탯 줄을 고를 길도 없었음).
 * <ul>
 * <li>가운데 3 × 3 판 (칸 3 ~ 5 · 줄 1 ~ 3): 좌클릭 = 칸 고르기 (금 고리) · Shift + 좌클릭 = 고른 칸과 자리 바꾸기 · 우클릭 = 가방으로 빼기.
 * 같은 계열로 이어져 단계가 켜진 칸은 계열 색 고리.</li>
 * <li>왼쪽 스탯 줄 여덟 (칸 0 ~ 1 · 줄 1 ~ 4): 고른 칸의 줄 (빈 칸도 — 다음에 꽂는 아티팩트가 씀).</li>
 * <li>오른쪽 패시브 (칸 7 ~ 8 · 줄 1 ~ 4): 판에 있는 종류마다 (켜진 단계 — 금 고리).</li>
 * <li>줄 5: 빼기 · 합계 · 도움말. 아래 가방: 아티팩트 (빛남) 를 누르면 고른 칸에 꽂음 (있던 것은 그 가방 칸으로 — RelicSystem.equip).</li>
 * </ul>
 * 바탕 그림은 tools/vanilla_gui.py menu_relic. 판 크기가 3 이 아니면 (규칙을 바꾸면) 앞 아홉 칸만.
 */
final class VanillaRelicPage {
    private VanillaRelicPage() {}

    /** 판 왼쪽 위 칸 · 줄 */
    static final int COL0 = 3, ROW0 = 1;
    /** 고른 칸 고리 */
    static final int SEL = VanillaGui.GOLD;

    /** 고른 칸 (없으면 첫 빈 칸 — 판이 차면 1번) */
    static int sel(VanillaMenu.MenuGui g) {
        if (g.relicSel >= 0 && g.relicSel < RelicSystem.SIZE) return g.relicSel;
        int e = RelicSystem.firstEmpty(g.sp);
        g.relicSel = Math.max(0, e);
        return g.relicSel;
    }

    static void render(VanillaMenu.MenuGui g, VanillaGui.Title t) {
        ServerPlayer sp = g.sp;
        Relics.Board b = RelicSystem.board(sp);
        int sel = sel(g);
        int side = Math.max(1, Relics.size());
        double lv = RpgCombat.reqLevelOf(sp);

        // 줄 0: 돌아가기 · 제목 · 꽂은 수 · 닫기
        g.set(0, 0, VanillaGui.blank("§f돌아가기", List.of("§7메뉴 홈으로")), VanillaMenu.MenuGui.left(() -> g.show(VanillaMenu.Page.HOME)));
        g.set(0, 8, VanillaGui.blank("§c닫기", List.of("§7Shift + F 로 다시 열기")), VanillaMenu.MenuGui.left(g::close));
        t.text(VanillaGui.cellX(1) + 5, 17, "아티팩트 판", VanillaGui.CREAM);
        String count = b.filled() + "/" + RelicSystem.SIZE;
        t.right(VanillaGui.cellX(7) + 13, 17, count, VanillaGui.GOLD);
        List<String> head = List.of("§7꽂은 칸 §f" + count + " §7· 켜진 패시브 §e" + b.active(), "§8같은 계열이 " + Relics.tiersText() + " 이어지면 1 · 2 · 3단계");
        for (int c = 1; c <= 7; c++) g.set(0, c, VanillaGui.blank("§6아티팩트 판", head), null);

        // 판
        for (int i = 0; i < RelicSystem.SIZE; i++) {
            int r = ROW0 + i / side, c = COL0 + i % side;
            if (r > ROW0 + 2 || c > COL0 + 2) continue;
            cell(g, t, b, i, r, c, i == sel, lv);
        }

        // 왼쪽: 고른 칸의 스탯 줄
        ItemStack selStack = RelicSystem.get(sp, sel);
        Relics.Relic selRelic = RelicItem.of(selStack);
        int selEn = WeaponEnhance.of(selStack);
        String cur = RelicSystem.stat(sp, sel);
        List<String> keys = Relics.lineKeys();
        for (int k = 0; k < Math.min(8, keys.size()); k++) {
            String key = keys.get(k);
            int r = 1 + k / 2, c = k % 2;
            boolean on = key.equals(cur);
            String name = selRelic == null ? Relics.lineName(key) : Relics.lineText(key, Relics.lineValue(key, selRelic.gradeIndex(), selEn));
            List<String> lore = new ArrayList<>();
            lore.add("§7" + (sel + 1) + "번 칸의 스탯 줄" + (selRelic == null ? " §8(다음에 꽂는 아티팩트가 씀)" : ""));
            lore.add("§8일반 ~ 초월: " + gradeValues(key));
            lore.add("");
            lore.add(on ? "§a지금 고른 줄" : "§e눌러서 이 줄로");
            ItemStack icon = VanillaGui.ui("kind_" + key, (on ? "§6" : "§f") + name, lore);
            if (on) {
                icon.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                t.glyph(VanillaGui.cellX(c), r, "ring", SEL);
            }
            g.set(r, c, icon, VanillaMenu.MenuGui.left(() -> {
                if (key.equals(RelicSystem.stat(sp, sel(g)))) return;
                RelicSystem.setStat(sp, sel(g), key);
                g.refresh();
            }));
        }

        // 오른쪽: 판에 있는 종류마다 패시브
        List<String> types = new ArrayList<>();
        List<ItemStack> looks = new ArrayList<>();
        for (String k : Relics.types()) {
            for (int i = 0; i < RelicSystem.SIZE; i++) {
                Relics.Relic a = RelicSystem.relic(sp, i);
                if (a != null && a.type().equals(k)) {
                    types.add(k);
                    looks.add(RelicSystem.get(sp, i));
                    break;
                }
            }
        }
        for (int k = 0; k < 8; k++) {
            int r = 1 + k / 2, c = 7 + k % 2;
            if (k >= types.size()) {
                if (k == 0) g.set(r, c, VanillaGui.blank("§7패시브", List.of("§8판에 꽂은 아티팩트의 패시브가 여기에", "§8같은 계열이 " + Relics.tiersText() + " 이어지면 켜짐")), null);
                continue;
            }
            Relics.Type ty = Relics.type(types.get(k));
            if (ty == null) continue;
            int tier = b.tier(ty.key());
            List<String> lore = new ArrayList<>();
            lore.add("§7계열: " + Relics.statsText(ty));
            lore.add((tier > 0 ? "§a" : "§7") + Relics.passiveText(ty, tier));
            if (tier == 0) lore.add("§8같은 계열이 " + Relics.tiersText() + " 이어지면 1 · 2 · 3단계");
            ItemStack icon = VanillaGui.icon(VanillaGacha.modelOf(looks.get(k)), (tier > 0 ? "§e" + ty.name() + " §f" + tier + "단계" : "§8" + ty.name() + " §7(꺼짐)"),
                    wrapLore(lore));
            if (tier > 0) t.glyph(VanillaGui.cellX(c), r, "ring", SEL);
            g.set(r, c, icon, null);
        }

        // 줄 5: 빼기 · 합계 · 도움말
        g.set(5, 3, VanillaGui.blank("§c빼기", List.of("§7고른 칸 (" + (sel + 1) + "번) 의 아티팩트를 가방으로", "§8판의 칸을 우클릭해도 뺍니다")),
                VanillaMenu.MenuGui.left(() -> {
                    if (RelicSystem.get(sp, sel(g)).isEmpty()) {
                        fail(sp, "§7고른 칸이 비어 있습니다");
                        return;
                    }
                    RelicSystem.unequip(sp, sel(g));
                    g.refresh();
                }));
        g.set(5, 4, VanillaGui.blank("§b합계", total(b)), null);
        g.set(5, 5, VanillaGui.blank("§e도움말", wrapLore(List.of(
                "§f판의 칸 §e좌클릭 §7고르기 (금 고리)",
                "§f가방의 아티팩트 §e좌클릭 §7고른 칸에 꽂기 §8(있던 것은 그 가방 칸으로)",
                "§f판의 칸 §eShift + 좌클릭 §7고른 칸과 자리 바꾸기",
                "§f판의 칸 §e우클릭 §7가방으로 빼기",
                "§f왼쪽 스탯 줄 §e좌클릭 §7고른 칸의 줄 바꾸기",
                "",
                "§7아티팩트마다 계열 (힘 · 민첩 · 체력 · 마력) 이 있고",
                "§7같은 계열이 위아래 · 옆으로 " + Relics.tiersText() + " 이어지면",
                "§7그 종류의 패시브가 1 · 2 · 3단계로 켜집니다"))), null);

        // 가방: 아티팩트를 빛나게 (누르면 꽂음)
        for (int s = 0; s < 36; s++) {
            if (RelicItem.of(sp.getInventory().getItem(s)) != null) g.markBag(s);
        }
    }

    /** 판 칸 하나 */
    private static void cell(VanillaMenu.MenuGui g, VanillaGui.Title t, Relics.Board b, int i, int r, int c, boolean selected, double lv) {
        ServerPlayer sp = g.sp;
        ItemStack st = RelicSystem.get(sp, i);
        Relics.Relic a = RelicItem.of(st);
        String line = RelicSystem.stat(sp, i);
        List<String> lore = new ArrayList<>();
        ItemStack icon;
        if (a == null) {
            lore.add("§7스탯 줄: §f" + Relics.lineName(line));
            lore.add(selected ? "§a가방의 아티팩트를 누르면 이 칸에 꽂힘" : "§e좌클릭 §7고르기");
            if (!selected) lore.add("§eShift + 좌클릭 §7고른 칸의 것을 여기로");
            icon = VanillaGui.blank((selected ? "§6" : "§7") + (i + 1) + "번 칸 §8(비어 있음)", wrapLore(lore));
        } else {
            int en = WeaponEnhance.of(st);
            boolean ok = b.usable()[i];
            lore.add(ok ? "§a" + Relics.lineText(line, Relics.lineValue(line, a.gradeIndex(), en)) : "§c" + a.level() + "렙부터 §7(지금 " + (int) Math.floor(lv) + ")");
            String group = groupText(b, i);
            if (!group.isEmpty()) lore.add(group);
            List<String> info = Relics.lore(a, en, lv);
            for (int k = 0; k < Math.min(5, info.size()); k++) lore.add(info.get(k));
            lore.add("");
            lore.add(selected ? "§a고른 칸 §7· 가방의 아티팩트를 누르면 바꿔 꽂음" : "§e좌클릭 §7고르기 · §eShift + 좌클릭 §7고른 칸과 바꾸기");
            lore.add("§e우클릭 §7가방으로 빼기");
            icon = VanillaGui.icon(VanillaGacha.modelOf(st), (i + 1) + "번 · " + a.coloredName(en), wrapLore(lore));
            if (selected || Relics.glint(a.grade())) icon.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
        int tierColor = tierColor(b, i);
        if (selected) t.glyph(VanillaGui.cellX(c), r, "ring", SEL);
        else if (tierColor >= 0) t.glyph(VanillaGui.cellX(c), r, "ring", tierColor);
        g.set(r, c, icon, click(g, i));
    }

    private static GuiElement.ClickCallback click(VanillaMenu.MenuGui g, int i) {
        return (ix, type, action, gui) -> {
            ServerPlayer sp = g.sp;
            int sel = sel(g);
            if (type.isRight) {
                if (!RelicSystem.get(sp, i).isEmpty()) RelicSystem.unequip(sp, i);
                g.relicSel = i;
                g.refresh();
                return;
            }
            if (!type.isLeft) return;
            if (type.shift && i != sel) {
                if (RelicSystem.get(sp, i).isEmpty() && RelicSystem.get(sp, sel).isEmpty()) {
                    fail(sp, "§7두 칸 모두 비어 있습니다");
                    return;
                }
                RelicSystem.move(sp, sel, i);
                g.relicSel = i;
                g.refresh();
                return;
            }
            if (i == sel) return;
            g.relicSel = i;
            SkillFx.playFor(sp, "ui.button.click", 1.6, 0.3);
            g.refresh();
        };
    }

    /** 가방 칸을 누름: 아티팩트면 고른 칸에 꽂음 (있던 것과 바꿈) */
    static void inventoryClick(VanillaMenu.MenuGui g, int slot, ClickType type) {
        if (!type.isLeft && !type.isRight) return;
        ServerPlayer sp = g.sp;
        ItemStack it = sp.getInventory().getItem(slot);
        if (it.isEmpty()) return;
        if (RelicItem.of(it) == null) {
            fail(sp, "§7아티팩트 (빛나는 것) 를 누르면 고른 칸에 꽂습니다");
            return;
        }
        RelicSystem.equip(sp, slot, sel(g));
        g.refresh();
    }

    /** 칸이 든 묶음 (단계가 켜진 것) 의 글 — 없으면 "" */
    private static String groupText(Relics.Board b, int i) {
        Relics.Group best = null;
        for (Relics.Group gr : b.groups()) {
            if (gr.cells().contains(i) && (best == null || gr.size() > best.size())) best = gr;
        }
        if (best == null || Relics.tierOf(best.size()) <= 0) return "";
        return Relics.statCode(best.stat()) + Relics.statName(best.stat()) + " 계열 " + best.size() + "칸 §7· §e" + Relics.tierOf(best.size()) + "단계";
    }

    /** 칸 고리 색 (단계가 켜진 묶음의 계열 색 — 없으면 -1) */
    private static int tierColor(Relics.Board b, int i) {
        if (i >= b.cellTier().length || b.cellTier()[i] <= 0) return -1;
        Relics.Group best = null;
        for (Relics.Group gr : b.groups()) {
            if (gr.cells().contains(i) && (best == null || gr.size() > best.size())) best = gr;
        }
        return best == null ? -1 : Relics.statColor(best.stat());
    }

    /** 등급마다 줄 값 ("0.4 · 0.6 · 0.9 · 1.2 · 1.5%") */
    private static String gradeValues(String key) {
        StringBuilder sb = new StringBuilder();
        for (int gi = 0; gi < 5; gi++) {
            String v = StatTree.gearBonusText(key, Relics.lineValue(key, gi, 0)).replace(Relics.lineName(key), "").trim(); // 2026-12-23 장비 이름 (공격력 · 마력)
            if (gi > 0) sb.append(" · ");
            sb.append(v);
        }
        return sb.toString();
    }

    /** 합계 단추 설명: 스탯 줄 합 · 켜진 패시브 */
    private static List<String> total(Relics.Board b) {
        List<String> out = new ArrayList<>();
        out.add("§7판의 스탯 줄 합 (착용 레벨이 된 칸만)");
        boolean any = false;
        for (Map.Entry<String, Double> e : b.totals().entrySet()) {
            if (e.getValue() == 0) continue;
            out.add("§a" + Relics.lineText(e.getKey(), e.getValue()));
            any = true;
        }
        if (!any) out.add("§8없음");
        out.add("");
        out.add("§7켜진 패시브 §e" + b.active());
        for (String k : Relics.types()) {
            int tier = b.tier(k);
            Relics.Type ty = Relics.type(k);
            if (tier > 0 && ty != null) out.add("§e" + tier + "단계 §f" + Relics.passiveText(ty, tier));
        }
        return wrapLore(out);
    }

    /** 설명 한 줄의 너비 (한글 한 자 = 1 · 그 밖 = 0.6 — 넘으면 낱말 사이에서 끊음. 한 줄이면 설명 상자가 화면 밖으로 나감 — 2026-12-23 사진첩) */
    static final double WRAP = 26;

    /** 긴 설명 줄을 여러 줄로 (이어지는 줄은 앞 줄 끝의 색 · 두 칸 들여 씀) */
    static List<String> wrapLore(List<String> in) {
        List<String> out = new ArrayList<>();
        for (String line : in) {
            List<String> parts = mmorpg.core.WeaponConcepts.wrap(line, WRAP);
            if (parts.size() <= 1) {
                out.add(line);
                continue;
            }
            String carry = "";
            for (int k = 0; k < parts.size(); k++) {
                String part = parts.get(k);
                out.add(k == 0 ? part : carry + "  " + part);
                carry = codes(carry, part);
            }
        }
        return out;
    }

    /** prev 뒤에 s 의 § 글자를 더한 지금의 꾸밈 (색 · §r 은 처음부터, 굵게 · 기울임은 덧붙임) */
    private static String codes(String prev, String s) {
        String cur = prev;
        for (int i = 0; i + 1 < s.length(); i++) {
            if (s.charAt(i) != '§') continue;
            char c = Character.toLowerCase(s.charAt(i + 1));
            if ((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || c == 'r') cur = "§" + c;
            else if ("klmno".indexOf(c) >= 0) cur = cur + "§" + c;
            i++;
        }
        return cur;
    }

    private static void fail(ServerPlayer sp, String text) {
        Notify.notify(sp, text, 40);
        SkillFx.playFor(sp, "block.note_block.bass", 0.7, 0.8);
    }
}
