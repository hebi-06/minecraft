package mmorpg.fabric.vanilla;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Leisure;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.leisure.Fisher;
import mmorpg.fabric.leisure.LeisureData;
import mmorpg.fabric.leisure.LeisureDex;
import mmorpg.fabric.leisure.LeisureItem;
import mmorpg.fabric.leisure.LeisureStats;
import mmorpg.fabric.skill.SkillFx;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-12-27 도감 창 (사용자 "낚시랑 채집 컨텐츠 만들고 싶음 도감 컨텐츠도" — 메뉴 홈의 도감 · /도감 · 어부): 탭 다섯 (물고기 · 채집 · 표류물 · 요리 · 보상).
 * 물고기 · 채집은 섬 줄 (칸 0 섬 표 · 항목 · 칸 8 섬 보상 — 물고기 여섯을 모으면 골드 + 실버) — 줄 1 ~ 8 (가방 자리까지) · 넘치면 쪽 (줄 9 화살표). 못 찾은 것은
 * 그림자 (rpg:leisure/dim_&lt;id&gt; — 이름 「???」 · 어디서 · 언제만). 요리는 누르면 그 자리에서 만듦 (재료가 있으면). 보상 탭은 분류마다 모은 수 칸 (받을 수 있으면 빛남 ·
 * 누르면 받음). 줄 9: 앞 · 뒤 쪽 · 정보 (숙련 · 음식 버프 · 영구 스탯) · 모두 받기. 바탕 그림 tools/vanilla_gui.py menu_dex.
 */
final class VanillaDexPage {
    private VanillaDexPage() {}

    static final String[] TABS = {"fish", "gather", "drift", "food", "reward"};
    static final int[] TAB_COL = {2, 3, 4, 5, 6};
    static final String[] TAB_NAME = {"물고기", "채집", "표류물", "요리", "보상"};
    /** 내용 줄 (줄 1 ~ 8 — 줄 6 ~ 8 은 가방 자리) */
    static final int ROWS = 8;

    static void render(VanillaMenu.MenuGui g, VanillaGui.Title t) {
        ServerPlayer sp = g.sp;
        LeisureData d = LeisureData.of(sp);
        String tab = g.dexTab == null ? "fish" : g.dexTab;
        g.set(0, 0, VanillaGui.blank("§f돌아가기", List.of("§7메뉴 홈으로")), VanillaMenu.MenuGui.left(() -> g.show(VanillaMenu.Page.HOME)));
        g.set(0, 8, VanillaGui.blank("§c닫기", List.of("§7Shift + F 로 다시 열기")), VanillaMenu.MenuGui.left(g::close));
        for (int i = 0; i < TABS.length; i++) {
            String key = TABS[i];
            int have = key.equals("reward") ? LeisureDex.claimable(sp).size() : Leisure.count(key, d.found.keySet());
            List<String> lore = new ArrayList<>();
            if (key.equals("reward")) lore.add(have > 0 ? "§e받을 수 있는 보상 " + have + "개" : "§7분류마다 모은 수 보상 · 섬 물고기 보상");
            else lore.add("§7모은 것 §f" + have + " / " + Leisure.entries(key).size());
            lore.add("");
            lore.add(key.equals(tab) ? "§a보는 중" : "§e눌러서 보기");
            ItemStack b = VanillaGui.blank((key.equals(tab) ? "§6" : "§f") + TAB_NAME[i], lore);
            g.set(0, TAB_COL[i], b, VanillaMenu.MenuGui.left(() -> {
                g.dexTab = key;
                g.dexPage = 0;
                SkillFx.playFor(sp, "ui.button.click", 1.3, 0.35);
                g.refresh();
            }));
            if (key.equals(tab)) t.glyph(VanillaGui.cellX(TAB_COL[i]), 0, "ring", VanillaGui.GOLD);
        }
        // 제목 줄 (도감 · 탭 · 모은 수)
        String head = TAB_NAME[indexOf(tab)];
        String got = tab.equals("reward") ? "" : "  " + Leisure.count(tab, d.found.keySet()) + " / " + Leisure.entries(tab).size();
        VanillaMenu.title(t, "도감 · " + head + got);
        int pages = switch (tab) {
            case "fish" -> (Leisure.regions().size() + 1 + ROWS - 1) / ROWS;
            case "gather" -> (Leisure.regions().size() + ROWS - 1) / ROWS;
            default -> 1;
        };
        g.dexPage = Math.max(0, Math.min(pages - 1, g.dexPage));
        switch (tab) {
            case "fish" -> regions(g, t, d, true);
            case "gather" -> regions(g, t, d, false);
            case "drift" -> grid(g, d, Leisure.entries("drift"), false);
            case "food" -> grid(g, d, Leisure.entries("food"), true);
            default -> rewards(g, d);
        }
        // 줄 9
        int page = g.dexPage;
        g.set(9, 0, VanillaGui.blank(page > 0 ? "§f앞 쪽" : "§8앞 쪽", List.of("§7" + (page + 1) + " / " + pages + " 쪽")),
                VanillaMenu.MenuGui.left(() -> turn(g, -1)));
        g.set(9, 8, VanillaGui.blank(page < pages - 1 ? "§f뒤 쪽" : "§8뒤 쪽", List.of("§7" + (page + 1) + " / " + pages + " 쪽")),
                VanillaMenu.MenuGui.left(() -> turn(g, 1)));
        g.set(9, 4, VanillaGui.blank("§b정보", info(sp, d)), null);
        int claim = LeisureDex.claimable(sp).size();
        g.set(9, 6, VanillaGui.blank(claim > 0 ? "§e모두 받기 §6(" + claim + ")" : "§8모두 받기", List.of(claim > 0 ? "§7받을 수 있는 도감 보상을 모두 받음" : "§7지금 받을 보상이 없음")),
                VanillaMenu.MenuGui.left(() -> {
                    int n = LeisureDex.claimAll(sp);
                    if (n == 0) Notify.notify(sp, "§7받을 수 있는 보상이 없습니다", 40);
                    g.refresh();
                }));
        if (claim > 0) t.glyph(VanillaGui.cellX(6), 9, "ring", 0xFFE070);
    }

    static int indexOf(String tab) {
        for (int i = 0; i < TABS.length; i++) if (TABS[i].equals(tab)) return i;
        return 0;
    }

    static void turn(VanillaMenu.MenuGui g, int dir) {
        g.dexPage += dir;
        SkillFx.playFor(g.sp, "item.book.page_turn", 1.0, 0.6);
        g.refresh();
    }

    /** 정보 상자: 숙련 · 낚싯대 · 음식 버프 · 영구 스탯 · 센 수 */
    static List<String> info(ServerPlayer sp, LeisureData d) {
        List<String> out = new ArrayList<>();
        long[] fp = Leisure.progress(d.fishXp), gp = Leisure.progress(d.gatherXp);
        out.add("§b낚시 숙련 Lv." + d.fishLevel() + (fp[1] > 0 ? " §8(" + fp[0] + " / " + fp[1] + ")" : " §6MAX"));
        out.add("§a채집 숙련 Lv." + d.gatherLevel() + (gp[1] > 0 ? " §8(" + gp[0] + " / " + gp[1] + ")" : " §6MAX"));
        out.add("§7낚은 물고기 §f" + d.fishCount + " §8· §7완벽 §f" + d.perfect + " §8· §7캔 것 §f" + d.gatherCount + " §8· §7요리 §f" + d.cooked);
        Leisure.Food f = LeisureStats.food(sp);
        out.add(f == null ? "§8음식 버프 없음" : "§6음식 §f" + f.name() + " §7— §a" + Leisure.buffText(f.buff()) + " §8(" + LeisureStats.foodLeft(sp) / 60 + "분)");
        var st = Leisure.statTotals(d.claimed);
        out.add(st.isEmpty() ? "§8도감 영구 스탯 없음" : "§d도감 영구 §f" + Leisure.buffText(st));
        out.add("");
        out.add("§8낚싯대 · 팔기 · 요리 · 로키의 그물 — 항구의 어부");
        return out;
    }

    // ------------------------------------------------------------ 섬 줄 (물고기 · 채집)

    static void regions(VanillaMenu.MenuGui g, VanillaGui.Title t, LeisureData d, boolean fish) {
        List<Leisure.Region> regions = Leisure.regions();
        int from = g.dexPage * ROWS;
        for (int k = 0; k < ROWS; k++) {
            int ri = from + k;
            int row = 1 + k;
            if (fish && ri == regions.size()) {
                legendRow(g, d, row);
                continue;
            }
            if (ri >= regions.size()) break;
            Leisure.Region r = regions.get(ri);
            List<String> ids = new ArrayList<>();
            if (fish) {
                for (Leisure.Fish f : Leisure.fish()) if (f.region().equals(r.id())) ids.add(f.id());
            } else {
                for (Leisure.Gather x : Leisure.gather()) if (x.region().equals(r.id())) ids.add(x.id());
            }
            int have = 0;
            for (String id : ids) if (d.has(id)) have++;
            g.set(row, 0, VanillaGui.icon(Mmorpg.rpg("leisure/region_" + r.id()), "§f" + r.name(),
                    List.of("§7" + (fish ? "물고기" : "채집물") + " §f" + have + " / " + ids.size(), "§8Lv." + r.level() + " 섬")), null);
            for (int i = 0; i < ids.size() && i < 7; i++) g.set(row, 1 + i, entry(d, ids.get(i)), null);
            if (fish) {
                String key = LeisureDex.ISLAND + r.id();
                boolean claimed = d.claimed.contains(key);
                boolean ready = !claimed && have == ids.size();
                List<String> lore = new ArrayList<>();
                lore.add("§7" + r.name() + " 물고기 여섯을 모두 낚으면");
                lore.add("§6골드 " + Leisure.islandGold() + " §8· §f실버 " + Leisure.islandSilver(r.id()));
                lore.add("");
                lore.add(claimed ? "§a받음" : ready ? "§e눌러서 받기" : "§8" + have + " / " + ids.size());
                ItemStack icon = VanillaGui.ui(claimed ? "icon_check" : "gift", (claimed ? "§a" : ready ? "§e" : "§8") + "섬 보상", lore);
                if (ready) icon.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                g.set(row, 8, icon, ready ? VanillaMenu.MenuGui.left(() -> {
                    String why = LeisureDex.claim(g.sp, key);
                    if (why != null) Notify.notify(g.sp, why, 40);
                    g.refresh();
                }) : null);
            }
        }
    }

    static void legendRow(VanillaMenu.MenuGui g, LeisureData d, int row) {
        g.set(row, 0, VanillaGui.icon(Mmorpg.rpg("leisure/region_legend"), "§6전설", List.of("§7폭포 밑 웅덩이 · 낚시 숙련 20", "§8낚으면 칭호 · 하늘의 눈")), null);
        int c = 1;
        for (Leisure.Fish f : Leisure.fish()) if (f.legend()) g.set(row, c++, entry(d, f.id()), null);
    }

    /** 항목 칸: 찾은 것 = 그림 · 이름 · 설명 · 센 수 · 최고 크기, 못 찾은 것 = 그림자 · ??? · 힌트 */
    static ItemStack entry(LeisureData d, String id) {
        boolean have = d.has(id);
        String grade = Leisure.entryGrade(id);
        List<String> lore = new ArrayList<>();
        if (have) {
            lore.addAll(LeisureItem.lore(id));
            lore.add("");
            Leisure.Fish f = Leisure.fishById(id);
            lore.add("§7" + (f != null ? "낚은 수" : Leisure.foodById(id) != null ? "만든 수" : "모은 수") + " §f" + d.count(id) + (d.best(id) > 0 ? " §8· §7최고 §f" + num(d.best(id)) + "cm" : ""));
            return VanillaGui.icon(Mmorpg.rpg("leisure/" + id), Leisure.gradeCode(grade) + Leisure.entryName(id), lore);
        }
        lore.add("§8" + Leisure.gradeName(grade) + " · 아직 못 찾음");
        Leisure.Fish f = Leisure.fishById(id);
        if (f != null) {
            Leisure.Region r = Leisure.region(f.region());
            lore.add("§7" + (f.legend() ? "폭포 밑" : r == null ? "" : r.name()) + " §8· §7" + Leisure.waterName(f.water()) + " · " + Leisure.timeName(f.time())
                    + (Leisure.weatherName(f.weather()).isEmpty() ? "" : " · " + Leisure.weatherName(f.weather())));
        }
        Leisure.Gather ga = Leisure.gatherById(id);
        if (ga != null) lore.add("§7" + Leisure.kindName(ga.kind()) + (ga.time().equals("any") ? "" : " · " + Leisure.timeName(ga.time()) + "에만"));
        Leisure.Food fd = Leisure.foodById(id);
        if (fd != null) {
            for (Leisure.Need n : fd.needs()) lore.add("§8· " + n.text());
            lore.add("§7" + Leisure.buffText(fd.buff()));
        }
        if (Leisure.driftById(id) != null) lore.add("§7낚시로 가끔 건짐 §8(바다가 더 잘)");
        return VanillaGui.icon(Mmorpg.rpg("leisure/dim_" + id), "§8???", lore);
    }

    static String num(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(Math.round(v * 10) / 10.0);
    }

    // ------------------------------------------------------------ 표류물 · 요리 (격자)

    static void grid(VanillaMenu.MenuGui g, LeisureData d, List<String> ids, boolean food) {
        for (int i = 0; i < ids.size(); i++) {
            int row = 1 + i / 6, col = 1 + i % 6;
            String id = ids.get(i);
            ItemStack icon = entry(d, id);
            if (food) {
                Leisure.Food f = Leisure.foodById(id);
                List<String> lore = new ArrayList<>();
                net.minecraft.world.item.component.ItemLore old = icon.get(DataComponents.LORE);
                if (old != null) for (var c : old.lines()) lore.add(c.getString());
                lore.add("");
                lore.add("§e눌러서 요리하기 §8(재료가 다 있으면)");
                icon = VanillaGui.icon(Mmorpg.rpg(d.has(id) ? "leisure/" + id : "leisure/dim_" + id), (d.has(id) ? Leisure.gradeCode(f.grade()) + f.name() : "§8" + f.name()), lore);
                g.set(row, col, icon, VanillaMenu.MenuGui.left(() -> {
                    String why = Fisher.cookOne(g.sp, f);
                    if (why != null) Notify.notify(g.sp, why, 80);
                    g.refresh();
                }));
            } else {
                g.set(row, col, icon, null);
            }
        }
    }

    // ------------------------------------------------------------ 보상

    static void rewards(VanillaMenu.MenuGui g, LeisureData d) {
        List<String> ready = LeisureDex.claimable(g.sp);
        int row = 1;
        for (String cat : Leisure.CATEGORIES) {
            int have = Leisure.count(cat, d.found.keySet());
            g.set(row, 0, VanillaGui.ui("info", "§f" + TAB_NAME[indexOf(cat)], List.of("§7모은 것 §f" + have + " / " + Leisure.entries(cat).size())), null);
            int col = 1;
            for (Leisure.Milestone m : Leisure.milestones(cat)) {
                boolean claimed = d.claimed.contains(m.key());
                boolean can = ready.contains(m.key());
                List<String> lore = new ArrayList<>();
                lore.add("§7" + TAB_NAME[indexOf(cat)] + " §f" + m.at() + "§7개 모으면");
                if (m.title() != null) lore.add("§e칭호 " + cos(m.title()));
                if (m.aura() != null) lore.add("§d오라 " + cos(m.aura()));
                for (var e : m.stats().entrySet()) lore.add("§a영구 " + Leisure.statText(e.getKey(), e.getValue()));
                if (m.gold() > 0) lore.add("§6골드 " + m.gold());
                for (Object[] it : m.items()) lore.add("§f" + it[0].toString().replace("rpg:", "") + " ×" + it[1]);
                lore.add("");
                lore.add(claimed ? "§a받음" : can ? "§e눌러서 받기" : "§8" + have + " / " + m.at());
                ItemStack icon = VanillaGui.ui(claimed ? "icon_check" : "gift", (claimed ? "§a" : can ? "§e" : "§7") + m.at() + "개", lore);
                if (can) icon.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                g.set(row, col++, icon, can ? VanillaMenu.MenuGui.left(() -> {
                    String why = LeisureDex.claim(g.sp, m.key());
                    if (why != null) Notify.notify(g.sp, why, 40);
                    g.refresh();
                }) : null);
            }
            row++;
        }
    }

    static String cos(String id) {
        var c = mmorpg.fabric.cosmetic.CosmeticDefs.get(id);
        return c == null ? id : c.name();
    }
}
