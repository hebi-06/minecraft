package mmorpg.fabric.vanilla;

import mmorpg.core.Economy;
import mmorpg.core.Storage;
import mmorpg.fabric.Notify;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.storage.StorageData;
import mmorpg.fabric.storage.StorageWindow;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * 모드 없는 클라이언트의 창고 고르기 (2026-12-23 사용자 "창고 늘리는것도 안되고 있고" — 예전엔 메뉴의 창고 단추가 마지막 상자를 바로 열고, 다른 상자 ·
 * 다음 상자 사기는 명령어 (/창고 번호 · /창고 사기) 로만 했음).
 * 상자 다섯 (칸 0 · 2 · 4 · 6 · 8 — 줄 1 ~ 3 이 한 단추): 열린 상자 = 눌러서 그 상자 열기 (메뉴를 닫고 창고 창), 다음 상자 = 두 번 눌러 사기 (금 자물쇠 ·
 * 값은 아래 · 설명 상자), 그 뒤 상자 = 잠김 (회색 자물쇠). 줄 4 = 상자마다 상태 글자. 바탕 그림은 tools/vanilla_gui.py menu_storage (상자 다섯 —
 * 다섯이 아니면 앞 다섯만).
 */
final class VanillaStoragePage {
    private VanillaStoragePage() {}

    /** 상자 칸 (그림과 같게 — tools/vanilla_gui.py STORAGE_COLS) */
    static final int[] COLS = {0, 2, 4, 6, 8};
    /** 사기를 확인하는 시간 (두 번째 누름까지 — 틱) */
    static final int ARM_TICKS = 100;

    static void render(VanillaMenu.MenuGui g, VanillaGui.Title t) {
        ServerPlayer sp = g.sp;
        StorageData d = StorageData.of(sp);
        int open = Storage.clampUnlocked(d.unlocked());
        int next = Storage.next(open);
        long now = sp.level().getServer().getTickCount();
        if (g.storeArm != 0 && (now - g.storeArmAt > ARM_TICKS || g.storeArm != next)) g.storeArm = 0;

        // 줄 0: 돌아가기 · 제목 · 금화 · 닫기
        g.set(0, 0, VanillaGui.blank("§f돌아가기", List.of("§7메뉴 홈으로")), VanillaMenu.MenuGui.left(() -> g.show(VanillaMenu.Page.HOME)));
        g.set(0, 8, VanillaGui.blank("§c닫기", List.of("§7Shift + F 로 다시 열기")), VanillaMenu.MenuGui.left(g::close));
        t.text(VanillaGui.cellX(1) + 5, 17, "엔더 창고", VanillaGui.CREAM);
        String gold = VanillaGui.commas(Wallet.total(sp, Economy.Kind.GOLD));
        int right = VanillaGui.cellX(7) + 13;
        t.right(right, 17, gold, VanillaGui.GOLD);
        t.text(right - VanillaGui.width(gold) - VanillaGui.width(VanillaGui.COIN) - 2, 17, VanillaGui.COIN, VanillaGui.WHITE);
        List<String> head = List.of("§7열린 상자 §f" + open + "/" + Storage.chests(), "§7가진 골드 §6" + gold + " §7· 실버 §f" + VanillaGui.commas(Wallet.total(sp, Economy.Kind.SILVER)));
        for (int c = 1; c <= 7; c++) g.set(0, c, VanillaGui.blank("§d엔더 창고", head), null);

        for (int k = 0; k < Math.min(COLS.length, Storage.chests()); k++) {
            int chest = k + 1, col = COLS[k];
            boolean unlocked = chest <= open;
            boolean buy = chest == next;
            boolean armed = buy && g.storeArm == chest;
            Storage.Price price = Storage.price(chest);
            List<String> lore = new ArrayList<>();
            String name;
            if (unlocked) {
                name = "§a" + Storage.label(chest);
                lore.add("§7큰 상자 " + Storage.SIZE + "칸" + (chest - 1 == d.last() ? " §8(마지막으로 본 상자)" : ""));
                lore.add("");
                lore.add("§e눌러서 열기");
            } else if (buy) {
                name = (armed ? "§6" : "§e") + Storage.label(chest) + " 사기";
                lore.add("§7값 " + (price == null ? "§c설정 없음" : price.text()));
                lore.add("§7가진 " + (price == null ? "" : price.kind().label() + " " + Economy.amount(price.kind(), Wallet.total(sp, price.kind()))));
                lore.add("");
                lore.add(armed ? "§6한 번 더 누르면 삽니다" : "§e두 번 눌러 사기");
            } else {
                name = "§8" + Storage.label(chest) + " §7(잠김)";
                lore.add("§7" + Storage.label(chest - 1) + "를 먼저 사야 합니다");
                if (price != null) lore.add("§8값 " + price.text());
            }
            for (int r = 1; r <= 3; r++) {
                var icon = r == 2 && !unlocked ? VanillaGui.ui(buy ? "lock_buy" : "lock", name, lore) : VanillaGui.blank(name, lore);
                if (r == 2 && armed) icon.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                g.set(r, col, icon, VanillaMenu.MenuGui.left(() -> click(g, chest)));
            }
            // 줄 4: 상태 (열림 · 값 · 잠김)
            String state = unlocked ? "열림" : buy ? (price == null ? "-" : VanillaGui.commas(price.amount()) + (price.kind() == Economy.Kind.GOLD ? " 골드" : " 실버")) : "잠김";
            int color = unlocked ? VanillaGui.GREEN : buy ? (armed ? 0xFF8A50 : VanillaGui.GOLD) : VanillaGui.DIM;
            int w = VanillaGui.width(state);
            int x = Math.max(9, Math.min(167 - w, VanillaGui.cellMid(col) - (w - 1) / 2));
            t.text(x, VanillaGui.rowLine(4), state, color);
        }
        g.set(5, 4, VanillaGui.blank("§e도움말", List.of(
                "§7엔더 창고는 나만 쓰는 큰 상자 " + Storage.chests() + "개 §8(어디서나)",
                "§7열린 상자를 누르면 그 상자를 엽니다",
                "§7다음 상자는 §e두 번 §7눌러 삽니다 §8(앞 상자부터 차례로)",
                "§7놓인 엔더 상자를 열어도 같은 창고")), null);
    }

    private static void click(VanillaMenu.MenuGui g, int chest) {
        ServerPlayer sp = g.sp;
        StorageData d = StorageData.of(sp);
        int open = Storage.clampUnlocked(d.unlocked());
        if (chest <= open) {
            g.closeThen(p -> StorageWindow.open(p, chest - 1, null, null));
            return;
        }
        int next = Storage.next(open);
        if (chest != next) {
            Notify.notify(sp, "§7" + Storage.label(chest - 1) + "를 먼저 사야 합니다", 40);
            SkillFx.playFor(sp, "block.note_block.bass", 0.7, 0.8);
            return;
        }
        long now = sp.level().getServer().getTickCount();
        if (g.storeArm != chest || now - g.storeArmAt > ARM_TICKS) {
            g.storeArm = chest;
            g.storeArmAt = now;
            SkillFx.playFor(sp, "block.note_block.pling", 1.2, 0.5);
            g.refresh();
            return;
        }
        g.storeArm = 0;
        String msg = StorageWindow.buy(sp);
        if (msg != null && !msg.startsWith("§a")) Notify.notify(sp, msg, 60);
        g.refresh();
    }
}
