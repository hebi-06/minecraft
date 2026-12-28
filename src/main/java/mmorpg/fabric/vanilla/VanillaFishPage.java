package mmorpg.fabric.vanilla;

import eu.pb4.sgui.api.ClickType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mmorpg.core.Leisure;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.economy.Economy;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.leisure.Fisher;
import mmorpg.fabric.leisure.LeisureData;
import mmorpg.fabric.leisure.LeisureItem;
import mmorpg.fabric.leisure.LeisureItems;
import mmorpg.fabric.skill.SkillFx;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-12-28 낚시터 창 (사용자 "낚시터도 UI새로 만들고" — 어부를 누르면 · /요리): 그림 많이 · 글 적게 (시안 Final-Menu 모양).
 * 줄 0 = 돌아가기 · 탭 다섯 (낚싯대 · 팔기 · 요리 · 로키의 그물 · 도감) · 닫기. 줄 1 = 물결 띠 (칸 0 낚시 숙련 · 1 채집 숙련 · 2 물고기 도감 · 7 골드 · 8 실버 —
 * 그림 칸에 숫자). 줄 2 ~ 5 = 탭 내용 (낚싯대 그림 · 팔 것 · 요리 · 그물), 아래 판 = 진짜 가방 (팔기 탭에서 누르면 그 묶음을 팖).
 * 바탕 그림 tools/vanilla_gui.py menu_fish.
 */
final class VanillaFishPage {
    private VanillaFishPage() {}

    static final String[] TABS = {"rod", "sell", "cook", "net", "dex"};
    static final int[] TAB_COL = {2, 3, 4, 5, 6};
    static final String[] TAB_NAME = {"낚싯대", "팔기", "요리", "로키의 그물", "도감"};
    static final String[] TAB_TIP = {"더 좋은 낚싯대 사기", "물고기 · 채집물을 실버로", "재료로 버프 음식", "전설 연어를 잡는 그물", "모은 물고기 · 보상"};

    static void render(VanillaMenu.MenuGui g, VanillaGui.Title t) {
        ServerPlayer sp = g.sp;
        LeisureData d = LeisureData.of(sp);
        String tab = g.fishTab == null ? "rod" : g.fishTab;
        g.set(0, 0, VanillaGui.blank("§f돌아가기", List.of("§7메뉴 홈으로")), VanillaMenu.MenuGui.left(() -> g.show(VanillaMenu.Page.HOME)));
        g.set(0, 8, VanillaGui.blank("§c닫기", List.of()), VanillaMenu.MenuGui.left(g::close));
        for (int i = 0; i < TABS.length; i++) {
            String key = TABS[i];
            boolean locked = key.equals("net") && d.loki < 1;
            List<String> lore = new ArrayList<>();
            lore.add("§7" + TAB_TIP[i]);
            if (locked) lore.add("§8로키 연어를 한 번 놓쳐 본 뒤에 열림");
            ItemStack b = VanillaGui.blank((key.equals(tab) ? "§6" : locked ? "§8" : "§f") + TAB_NAME[i], lore);
            g.set(0, TAB_COL[i], b, VanillaMenu.MenuGui.left(() -> {
                if (key.equals("dex")) {
                    g.show(VanillaMenu.Page.DEX);
                    return;
                }
                if (locked) {
                    Notify.notify(sp, "§8아직 열리지 않았습니다", 40);
                    return;
                }
                g.fishTab = key;
                SkillFx.playFor(sp, "ui.button.click", 1.3, 0.35);
                g.refresh();
            }));
            if (key.equals(tab)) t.glyph(VanillaGui.cellX(TAB_COL[i]), 0, "ring", VanillaGui.GOLD);
        }
        VanillaMenu.title(t, "낚시터 · " + TAB_NAME[indexOf(tab)]);
        strip(g, sp, d);
        switch (tab) {
            case "sell" -> sell(g, sp);
            case "cook" -> cook(g, sp, d);
            case "net" -> net(g, sp);
            default -> rods(g, t, sp, d);
        }
    }

    static int indexOf(String tab) {
        for (int i = 0; i < TABS.length; i++) if (TABS[i].equals(tab)) return i;
        return 0;
    }

    /** 줄 1: 숙련 · 도감 · 돈 (그림 칸 + 숫자) */
    static void strip(VanillaMenu.MenuGui g, ServerPlayer sp, LeisureData d) {
        int fish = Leisure.count("fish", d.found.keySet());
        g.set(1, 0, count(VanillaGui.named(LeisureItems.rod(1), "§b낚시 숙련 Lv." + d.fishLevel(), List.of("§7낚을수록 오름 — 좋은 물고기가 잘 묾")), d.fishLevel()), null);
        String gatherIcon = Leisure.gather().isEmpty() ? null : Leisure.gather().get(0).id();
        if (gatherIcon != null) {
            g.set(1, 1, count(VanillaGui.named(LeisureItems.stack(gatherIcon, 1), "§a채집 숙련 Lv." + d.gatherLevel(), List.of("§7빛나는 채집 지점을 캐면 오름")),
                    d.gatherLevel()), null);
        }
        String fishIcon = Leisure.fish().isEmpty() ? null : Leisure.fish().get(0).id();
        if (fishIcon != null) {
            g.set(1, 2, count(VanillaGui.named(LeisureItems.stack(fishIcon, 1), "§e물고기 도감 " + fish + " / " + Leisure.entries("fish").size(),
                    List.of("§7도감 탭에서 섬마다 보기")), Math.max(1, fish)), null);
        }
        g.set(1, 7, VanillaGui.icon(Mmorpg.rpg("gold_coin"), "§6골드 " + VanillaGui.commas(Wallet.total(sp, Economy.Kind.GOLD)), List.of()), null);
        g.set(1, 8, VanillaGui.icon(Mmorpg.rpg("silver_coin"), "§f실버 " + VanillaGui.commas(Wallet.total(sp, Economy.Kind.SILVER)), List.of()), null);
    }

    /** 낚싯대 탭: 낚싯대 그림 (등급 · 값 · 잠김) — 처음이면 첫 칸이 「무료로 받기」 */
    static void rods(VanillaMenu.MenuGui g, VanillaGui.Title t, ServerPlayer sp, LeisureData d) {
        int fish = Leisure.count("fish", d.found.keySet());
        int k = 0;
        if (Fisher.freeRodAvailable(sp)) {
            ItemStack free = VanillaGui.named(LeisureItems.rod(0), "§a나무 낚싯대 — 무료", List.of("§7처음 한 번 그냥 줌", "", "§e눌러서 받기"));
            free.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            g.set(2, 0, free, VanillaMenu.MenuGui.left(() -> {
                Fisher.giveFreeRod(sp);
                g.refresh();
            }));
            k = 1;
        }
        for (Leisure.Rod r : Leisure.rods()) {
            int row = 2 + k / 9;
            int col = k % 9;
            if (row > 5) break;
            boolean locked = r.dex() > fish;
            String price = r.gold() > 0 ? "§6골드 " + r.gold() : r.silver() > 0 ? "§f" + VanillaGui.commas(Leisure.rodSilver(r)) + " 실버" : "§a무료";
            List<String> lore = new ArrayList<>();
            lore.add(price);
            lore.add("§7초록 칸 ×" + one(r.zone()) + " · 입질 ×" + one(1 / Math.max(0.01, r.waitMult())) + (r.luck() > 0 ? " · 행운 +" + Math.round(r.luck() * 100) + "%" : ""));
            if (locked) lore.add("§c물고기 도감 " + r.dex() + "종 필요 §7(지금 " + fish + ")");
            lore.add("");
            lore.add(locked ? "§8잠김" : "§e눌러서 사기");
            ItemStack st = VanillaGui.named(LeisureItems.rod(r.tier()), (locked ? "§8" : Leisure.gradeCode(r.grade())) + r.name(), lore);
            g.set(row, col, st, VanillaMenu.MenuGui.left(() -> {
                String why = Fisher.buyRod(sp, r);
                if (why == null) g.refresh();
            }));
            k++;
        }
    }

    /** 팔기 탭: 가방의 팔 것 (종류마다 한 칸 — 수 · 값) · 줄 5 가운데 「모두 팔기」 · 아래 가방을 누르면 그 묶음 */
    static void sell(VanillaMenu.MenuGui g, ServerPlayer sp) {
        Map<String, long[]> kinds = new LinkedHashMap<>();
        Map<String, ItemStack> look = new LinkedHashMap<>();
        for (int i = 0; i < 36; i++) {
            ItemStack st = sp.getInventory().getItem(i);
            long p = Fisher.price(st);
            String id = LeisureItem.idOf(st);
            if (p <= 0 || id == null) continue;
            long[] a = kinds.computeIfAbsent(id, x -> new long[2]);
            a[0] += st.getCount();
            a[1] += p;
            look.putIfAbsent(id, st);
        }
        int k = 0;
        for (Map.Entry<String, long[]> e : kinds.entrySet()) {
            if (k >= 27) break;
            String id = e.getKey();
            long[] a = e.getValue();
            ItemStack st = VanillaGui.named(look.get(id), "§f" + Leisure.entryName(id) + " §7×" + a[0], List.of("§f+" + VanillaGui.commas(a[1]) + " 실버", "", "§e눌러서 이 종류 모두 팔기"));
            st.setCount((int) Math.max(1, Math.min(64, a[0])));
            g.set(2 + k / 9, k % 9, st, VanillaMenu.MenuGui.left(() -> {
                Fisher.sellKind(sp, id);
                g.refresh();
            }));
            k++;
        }
        long total = Fisher.sellValue(sp);
        ItemStack all = VanillaGui.icon(Mmorpg.rpg("silver_coin"), total > 0 ? "§e모두 팔기 §f+" + VanillaGui.commas(total) + " 실버" : "§8팔 것이 없음",
                List.of("§7물고기 · 채집물 · 표류물", "§8전설 물고기 · 요리 · 그물은 팔지 않음", "", total > 0 ? "§e눌러서 팔기" : "§8낚시 · 채집을 해 오세요",
                        "§7아래 가방의 물고기를 누르면 그 묶음만"));
        if (total > 0) all.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        g.set(5, 4, all, VanillaMenu.MenuGui.left(() -> {
            if (Fisher.sellAll(sp) > 0) g.refresh();
        }));
    }

    /** 요리 탭: 요리 그림 (재료가 다 있으면 빛남 — 마우스를 올리면 재료 ✔ ✘ · 버프), 누르면 만듦 */
    static void cook(VanillaMenu.MenuGui g, ServerPlayer sp, LeisureData d) {
        Map<String, Integer> have = Fisher.stock(sp);
        int k = 0;
        for (Leisure.Food f : Leisure.foods()) {
            if (k >= 36) break;
            List<String> miss = new ArrayList<>();
            boolean ok = Leisure.plan(f, have, miss) != null;
            List<String> lore = new ArrayList<>();
            lore.add("§b" + Leisure.buffText(f.buff()));
            lore.add("");
            for (Leisure.Need n : f.needs()) lore.add((miss.stream().anyMatch(m -> m.contains(n.text())) ? "§c✘ " : "§a✔ ") + "§7" + n.text());
            lore.add("");
            lore.add(ok ? "§e눌러서 만들기" : "§8재료가 모자람");
            ItemStack st = VanillaGui.named(LeisureItems.stack(f.id(), 1), Leisure.gradeCode(f.grade()) + f.name() + (d.has(f.id()) ? "" : " §e(새)"), lore);
            if (ok) st.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            g.set(2 + k / 9, k % 9, st, VanillaMenu.MenuGui.left(() -> {
                String why = Fisher.cookOne(sp, f);
                if (why != null) Notify.notify(sp, why, 80);
                g.refresh();
            }));
            k++;
        }
    }

    /** 로키의 그물 탭: 재료 둘 · 실버 → 그물 (가운데 큰 칸) */
    static void net(VanillaMenu.MenuGui g, ServerPlayer sp) {
        Map<String, Integer> have = Fisher.stock(sp);
        boolean ok = true;
        int col = 2;
        for (String[] c : Fisher.NET_COST) {
            int need = Integer.parseInt(c[1]);
            int got = have.getOrDefault(c[0], 0);
            ok &= got >= need;
            ItemStack st = VanillaGui.named(LeisureItems.stack(c[0], 1), (got >= need ? "§a" : "§c") + Leisure.entryName(c[0]) + " " + got + " / " + need, List.of());
            st.setCount(Math.max(1, Math.min(64, need)));
            g.set(3, col, st, null);
            col += 1;
        }
        long silver = Fisher.netSilver();
        boolean money = Wallet.total(sp, Economy.Kind.SILVER) >= silver;
        g.set(3, col, VanillaGui.icon(Mmorpg.rpg("silver_coin"), (money ? "§f" : "§c") + VanillaGui.commas(silver) + " 실버", List.of()), null);
        ItemStack netItem = VanillaGui.named(LeisureItems.stack(LeisureItems.NET, 1), "§2로키의 그물 만들기",
                List.of("§7폭포 밑 · 밤 — 장난꾸러기 연어를 잡는 그물", "", ok && money ? "§e눌러서 만들기" : "§8재료 · 실버가 모자람"));
        if (ok && money) netItem.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        g.set(3, 6, netItem, VanillaMenu.MenuGui.left(() -> {
            if (Fisher.makeNet(sp)) g.refresh();
        }));
    }

    /** 가방 칸 누름: 팔기 탭이면 그 묶음을 팖 */
    static void inventoryClick(VanillaMenu.MenuGui g, int slot, ClickType type) {
        String tab = g.fishTab == null ? "rod" : g.fishTab;
        if (!tab.equals("sell") || !type.isLeft) return;
        if (Fisher.sellSlot(g.sp, slot) > 0) g.refresh();
    }

    static ItemStack count(ItemStack st, int n) {
        st.setCount(Math.max(1, Math.min(64, n)));
        return st;
    }

    static String one(double v) {
        return String.valueOf(Math.round(v * 10) / 10.0);
    }
}
