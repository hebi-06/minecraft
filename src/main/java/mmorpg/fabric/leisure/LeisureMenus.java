package mmorpg.fabric.leisure;

import mmorpg.fabric.vanilla.VanillaMenu;
import net.minecraft.server.level.ServerPlayer;

/** 2026-12-27 도감 창 열기 (메뉴의 도감 쪽 — 모드가 있는 클라이언트도 같은 상자 창) */
public final class LeisureMenus {
    private LeisureMenus() {}

    public static void openDex(ServerPlayer sp) {
        if (sp == null || sp.isRemoved()) return;
        VanillaMenu.open(sp, VanillaMenu.Page.DEX);
    }
}
