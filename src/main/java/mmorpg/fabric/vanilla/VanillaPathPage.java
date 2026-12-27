package mmorpg.fabric.vanilla;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Pathfinder;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.skill.SkillFx;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-12-27 길라잡이 창 (사용자 "길라잡이라는걸 추가할거임 … 무엇을 할지 모르는 뉴비들을 위한 것"): 줄 1 ~ 8 = 단계 한 줄씩 (칸 0 상태 — 받음 ✔ · 받을 수 있음 선물 ·
 * 지금 · 잠김, 칸 1 ~ 5 「n. 이름」 (글자 — 마우스를 올리면 어디서 · 어떻게 · 보상), 칸 6 ~ 7 보상 그림 (큰 것 둘 — 한정 · 상시 뽑기권 · 골드 · 실버), 칸 8 = 받기
 * (해낸 지금 단계) · 연출 보기 (지금 단계 — 튜토리얼 연출) · ✔). 줄 9: 앞 · 뒤 쪽 · 정보 · 모두 받기 (잇달아). 처음 열면 지금 단계가 있는 쪽. 바탕 tools/vanilla_gui.py menu_path.
 */
final class VanillaPathPage {
    private VanillaPathPage() {}

    static final int ROWS = 8;

    /** 줄 r (1 ~ 8) 의 글자 줄 */
    static int line(int r) {
        return r < 6 ? VanillaGui.rowLine(r) : VanillaGui.cellY(r);
    }

    static void render(VanillaMenu.MenuGui g, VanillaGui.Title t) {
        ServerPlayer sp = g.sp;
        // 2026-12-28 튜토리얼 걸음 「길라잡이」 (창을 열어 보면 끝 — quest.Guide)
        if (!sp.entityTags().contains(mmorpg.fabric.quest.Pathfinder.OPENED_TAG)) sp.addTag(mmorpg.fabric.quest.Pathfinder.OPENED_TAG);
        List<Pathfinder.Step> steps = Pathfinder.steps();
        int cur = mmorpg.fabric.quest.Pathfinder.currentIndex(sp);
        int pages = (steps.size() + ROWS - 1) / ROWS;
        if (g.pathPage < 0) g.pathPage = Math.min(pages - 1, Math.max(0, cur) / ROWS);
        g.pathPage = Math.max(0, Math.min(pages - 1, g.pathPage));
        g.set(0, 0, VanillaGui.blank("§f돌아가기", List.of("§7메뉴 홈으로")), VanillaMenu.MenuGui.left(() -> g.show(VanillaMenu.Page.HOME)));
        g.set(0, 8, VanillaGui.blank("§c닫기", List.of("§7Shift + F 로 다시 열기")), VanillaMenu.MenuGui.left(g::close));
        int done = Math.min(cur, steps.size());
        t.text(VanillaGui.cellX(1) + 2, 0, "길라잡이  " + done + " / " + steps.size(), VanillaGui.GOLD);
        for (int k = 0; k < ROWS; k++) {
            int i = g.pathPage * ROWS + k;
            if (i >= steps.size()) break;
            row(g, t, steps.get(i), i, cur, 1 + k);
        }
        int page = g.pathPage;
        g.set(9, 0, VanillaGui.blank(page > 0 ? "§f앞 쪽" : "§8앞 쪽", List.of("§7" + (page + 1) + " / " + pages + " 쪽")), VanillaMenu.MenuGui.left(() -> turn(g, -1)));
        g.set(9, 8, VanillaGui.blank(page < pages - 1 ? "§f뒤 쪽" : "§8뒤 쪽", List.of("§7" + (page + 1) + " / " + pages + " 쪽")), VanillaMenu.MenuGui.left(() -> turn(g, 1)));
        int[] tot = Pathfinder.totals();
        g.set(9, 4, VanillaGui.blank("§b길라잡이", List.of("§7무엇을 할지 모를 때 — 한 단계씩 따라 하면 보상!", "§7마지막은 §62차 전직 §7(Lv." + mmorpg.core.Jobs.advanceLevel() + ")",
                "", "§7모든 단계 보상: §6골드 " + tot[0] + " §8· §b상시 뽑기권 " + tot[1] + " §8· §d한정 뽑기권 " + tot[2] + " §8· §f실버",
                "§8해낸 일은 차례와 상관없이 기억 — 그 단계에 오면 바로 받기", "§8계정에 하나 (캐릭터를 바꿔도 같음)")), null);
        int ready = mmorpg.fabric.quest.Pathfinder.readyCount(sp);
        g.set(9, 6, VanillaGui.blank(ready > 0 ? "§e모두 받기 §6(" + ready + ")" : "§8모두 받기", List.of(ready > 0 ? "§7해낸 단계를 차례대로 모두 받음" : "§7지금 받을 보상이 없음")),
                VanillaMenu.MenuGui.left(() -> {
                    int n = mmorpg.fabric.quest.Pathfinder.claimAll(sp);
                    if (n == 0) Notify.notify(sp, "§7받을 수 있는 보상이 없습니다", 40);
                    g.pathPage = -1;
                    g.refresh();
                }));
        if (ready > 0) t.glyph(VanillaGui.cellX(6), 9, "ring", 0xFFE070);
    }

    static void turn(VanillaMenu.MenuGui g, int dir) {
        g.pathPage += dir;
        SkillFx.playFor(g.sp, "item.book.page_turn", 1.0, 0.6);
        g.refresh();
    }

    static void row(VanillaMenu.MenuGui g, VanillaGui.Title t, Pathfinder.Step s, int i, int cur, int r) {
        ServerPlayer sp = g.sp;
        boolean claimed = mmorpg.fabric.quest.Pathfinder.claimed(sp, s.id());
        boolean did = mmorpg.fabric.quest.Pathfinder.did(sp, s.id());
        boolean now = i == cur;
        boolean ready = now && did;
        int rgb = claimed ? 0x8CF096 : now ? (ready ? 0xFFE070 : VanillaGui.WHITE) : did ? 0xB8C0D8 : VanillaGui.DIM;
        // 단계 번호는 칸 0 그림의 숫자로 (이름 줄 자리를 아낌 — "2. 장비 착용 해보기" · "12. 의뢰 하나 끝내기" 가 「…」 로 잘렸음)
        String label = s.name();
        t.text(VanillaGui.cellX(1) + 3, line(r), VanillaGui.fit(label, 5 * 18 - 6), rgb);
        // 설명 (칸 1 ~ 5 모두 같은 설명)
        List<String> lore = new ArrayList<>();
        lore.add("§7어디서 §f" + s.where());
        lore.add("§7어떻게 §f" + s.how());
        lore.add("");
        lore.add("§7보상 §f" + Pathfinder.rewardText(s));
        lore.add("");
        lore.add(claimed ? "§a받음" : ready ? "§e받을 수 있음 — 오른쪽 선물을 누르세요" : now ? "§f지금 할 일" : did ? "§8해냄 — 앞 단계를 먼저 받으세요" : "§8앞 단계를 마치면 열림");
        ItemStack info = VanillaGui.blank((claimed ? "§a" : now ? "§e" : "§7") + (i + 1) + ". " + s.name(), lore);
        for (int c = 1; c <= 5; c++) g.set(r, c, info, null);
        // 칸 0: 상태
        ItemStack st = claimed ? VanillaGui.ui("icon_check", "§a받음", List.of()) : ready ? VanillaGui.ui("gift", "§e받을 수 있음", List.of())
                : now ? VanillaGui.ui("icon_point", "§f지금 할 일", List.of("§7" + s.where())) : VanillaGui.ui("lock", "§8잠김", List.of("§8앞 단계를 마치면 열림"));
        if (ready) st.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        g.set(r, 0, count(st, i + 1), null);
        if (now) t.glyph(VanillaGui.cellX(0), r, "ring", ready ? 0xFFE070 : 0xFFFFFF);
        // 칸 6 ~ 7: 보상 그림 (큰 것 먼저 — 둘)
        List<ItemStack> rw = rewards(s);
        for (int k = 0; k < Math.min(2, rw.size()); k++) g.set(r, 6 + k, rw.get(k), null);
        // 칸 8: 받기 · 연출 보기 · ✔
        if (claimed) {
            g.set(r, 8, VanillaGui.ui("icon_check", "§a받음", List.of("§7" + Pathfinder.rewardText(s))), null);
        } else if (ready) {
            ItemStack b = VanillaGui.ui("gift", "§e보상 받기", List.of("§f" + Pathfinder.rewardText(s), "", "§e눌러서 받기"));
            b.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            g.set(r, 8, b, VanillaMenu.MenuGui.left(() -> {
                String why = mmorpg.fabric.quest.Pathfinder.claim(sp);
                if (why != null) Notify.notify(sp, why, 60);
                g.pathPage = -1;
                g.refresh();
            }));
        } else if (now && !s.scene().isEmpty() && mmorpg.fabric.quest.TheaterScenes.has(s.scene())) {
            g.set(r, 8, VanillaGui.ui("icon_next", "§d연출 보기", List.of("§7이 단계를 그림으로 보여 줘요", "", "§e눌러서 보기")),
                    VanillaMenu.MenuGui.left(() -> g.closeThen(p -> mmorpg.fabric.quest.Pathfinder.watch(p, s))));
        } else {
            g.set(r, 8, VanillaGui.blank(" ", List.of()), null);
        }
    }

    /** 보상 그림 (한정 → 상시 → 골드 → 실버) — 수는 칸 숫자 (실버는 이름에) */
    static List<ItemStack> rewards(Pathfinder.Step s) {
        List<ItemStack> out = new ArrayList<>();
        if (s.reward().limited() > 0) out.add(count(VanillaGui.icon(Mmorpg.rpg("limited_rune_ticket"), "§d한정 뽑기권 ×" + s.reward().limited(), List.of()), s.reward().limited()));
        if (s.reward().ticket() > 0) out.add(count(VanillaGui.icon(Mmorpg.rpg("rune_ticket"), "§b상시 뽑기권 ×" + s.reward().ticket(), List.of()), s.reward().ticket()));
        if (s.reward().gold() > 0) out.add(count(VanillaGui.icon(Mmorpg.rpg("gold_coin"), "§6골드 " + s.reward().gold(), List.of()), s.reward().gold()));
        long sv = Pathfinder.silver(s);
        if (sv > 0) out.add(VanillaGui.icon(Mmorpg.rpg("silver_coin"), "§f실버 " + VanillaGui.commas(sv), List.of()));
        return out;
    }

    static ItemStack count(ItemStack st, int n) {
        st.setCount(Math.max(1, Math.min(64, n)));
        return st;
    }
}
