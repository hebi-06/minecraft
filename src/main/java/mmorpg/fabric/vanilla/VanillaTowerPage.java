package mmorpg.fabric.vanilla;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Jobs;
import mmorpg.core.Tower;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.tower.TowerRun;
import mmorpg.fabric.tower.TowerSystem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * 2026-12-29 무한의 탑 창 (사용자 "무한의 탑 순위표 직업별로" · 카드 "전투력 순위 · 전체 순위" · "2차 직업별로도 또 나눠"): 줄 0 = 돌아가기 · 제목 · 닫기,
 * 줄 1 = 순위표 탭 아홉 (전체 · 전투력 · 1차 직업 일곱), 줄 2 = 고른 1차 직업의 탭 셋 (그 직업 전체 · 각성 · 반전 2차) · 순위표 이름 · 남은 시간,
 * 줄 3 ~ 8 = 순위 여섯 줄씩 (등 · 머리 · 이름 · 직업 · 층 · 그 층을 깬 시간 — 전투력 표는 전투력), 줄 9 = 앞 쪽 · 내 기록 · 도전 (탑 안이면 나가기) · 보상 · 뒤 쪽.
 * 바탕 tools/vanilla_gui.py menu_tower.
 */
final class VanillaTowerPage {
    private VanillaTowerPage() {}

    static final int ROWS = 6;

    static int line(int r) {
        return r < 6 ? VanillaGui.rowLine(r) : VanillaGui.cellY(r);
    }

    static ItemStack jobIcon(Jobs.Job j, String name, List<String> lore) {
        String icon = j == null || j.skills().isEmpty() ? null : VanillaInput.iconId(j.skills().get(0).id());
        return icon == null ? VanillaGui.blank(name, lore) : VanillaGui.icon(Mmorpg.rpg("vjob/" + icon), name, lore);
    }

    static void render(VanillaMenu.MenuGui g, VanillaGui.Title t) {
        ServerPlayer sp = g.sp;
        String board = g.towerBoard == null ? "all" : g.towerBoard;
        g.set(0, 0, VanillaGui.blank("§f돌아가기", List.of("§7메뉴 홈으로")), VanillaMenu.MenuGui.left(() -> g.show(VanillaMenu.Page.HOME)));
        g.set(0, 8, VanillaGui.blank("§c닫기", List.of("§7/탑 으로 다시 열기")), VanillaMenu.MenuGui.left(g::close));
        t.text(VanillaGui.cellX(1) + 2, 0, "무한의 탑 · 이번 주 순위", VanillaGui.GOLD);
        // 줄 1: 전체 · 전투력 · 1차 직업
        tab(g, t, 0, "all", VanillaGui.icon(Mmorpg.rpg("cosmetic_crown"), "§6전체 순위", List.of("§7모든 직업 — 이번 주 가장 높이 깬 층", "§7같은 층이면 그 층을 더 빨리 깬 사람이 위")));
        tab(g, t, 1, "cp", VanillaGui.icon(Mmorpg.rpg("sword_l60_transcend"), "§b전투력 순위", List.of("§7총 전투력 (지금 낀 장비 · 1분마다 잼)", "§8주마다 지우지 않음 · 보상 없음")));
        List<String> bases = Jobs.visibleOrder();
        String selBase = g.towerJob;
        if (selBase == null && board.startsWith("job:")) {
            Jobs.Job bj = Jobs.baseOf(Jobs.job(board.substring(4)));
            selBase = bj == null ? null : bj.id();
        }
        for (int i = 0; i < Math.min(7, bases.size()); i++) {
            Jobs.Job j = Jobs.job(bases.get(i));
            String key = "job:" + j.id();
            boolean sel = j.id().equals(selBase);
            ItemStack ic = jobIcon(j, "§f" + j.name(), List.of("§7" + j.name() + " 순위 (각성 · 반전 모두)", "§7아래 줄에서 2차 직업별로", "", "§e눌러서 보기"));
            String base = j.id();
            g.set(1, 2 + i, ic, VanillaMenu.MenuGui.left(() -> {
                g.towerBoard = key;
                g.towerJob = base;
                g.towerPage = 0;
                SkillFx.playFor(sp, "ui.button.click", 1.6, 0.3);
                g.refresh();
            }));
            if (sel) t.glyph(VanillaGui.cellX(2 + i), 1, "ring", 0xFFE070);
        }
        // 줄 2: 2차 직업 탭 (고른 1차 직업이 있으면) · 순위표 이름 · 남은 시간
        String title;
        if (board.equals("all")) title = "전체";
        else if (board.equals("cp")) title = "전투력";
        else title = TowerSystem.jobName(board.substring(4));
        if (selBase != null && board.startsWith("job:")) {
            Jobs.Job bj = Jobs.job(selBase);
            List<Jobs.Job> list = new ArrayList<>();
            list.add(bj);
            list.addAll(Jobs.visibleAdvancedOf(selBase));
            for (int i = 0; i < Math.min(3, list.size()); i++) {
                Jobs.Job j = list.get(i);
                String key = "job:" + j.id();
                ItemStack ic = jobIcon(j, (i == 0 ? "§f" : "§d") + j.name(), List.of(i == 0 ? "§7" + j.name() + " 전체 (1차 직업)" : "§72차 직업 " + j.name() + " 으로 깬 기록만",
                        "", "§e눌러서 보기"));
                g.set(2, 2 + i, ic, VanillaMenu.MenuGui.left(() -> {
                    g.towerBoard = key;
                    g.towerPage = 0;
                    SkillFx.playFor(sp, "ui.button.click", 1.8, 0.3);
                    g.refresh();
                }));
                if (key.equals(board)) t.glyph(VanillaGui.cellX(2 + i), 2, "ring", 0xFFE070);
            }
        }
        t.text(VanillaGui.cellX(0) + 3, line(2), VanillaGui.fit(title, 34), VanillaGui.WHITE);
        String left = board.equals("cp") ? "늘 (지우지 않음)" : Tower.resetText().substring(0, 3) + " " + Tower.leftText(TowerSystem.weekLeft()) + " 남음";
        t.text(VanillaGui.cellX(5) + 3, line(2), VanillaGui.fit(left, 4 * 18 - 6), VanillaGui.MUTED);
        // 줄 3 ~ 8: 순위
        String me = TowerSystem.myKey(sp);
        int myRank = 0;
        int count;
        if (board.equals("cp")) {
            List<Tower.CpRec> list = TowerSystem.cpBoard();
            count = list.size();
            myRank = Tower.rankOfCp(list, me);
            int pages = Math.max(1, (count + ROWS - 1) / ROWS);
            g.towerPage = Math.max(0, Math.min(pages - 1, g.towerPage));
            for (int k = 0; k < ROWS; k++) {
                int i = g.towerPage * ROWS + k;
                if (i >= count) break;
                Tower.CpRec r = list.get(i);
                row(g, t, 3 + k, i + 1, r.name(), r.job(), r.key().equals(me), null, VanillaGui.commas(r.cp()), List.of("§7전투력 §b" + VanillaGui.commas(r.cp())));
            }
        } else {
            List<Tower.Rec> list = TowerSystem.board(board);
            count = list.size();
            myRank = Tower.rankOf(list, me);
            int pages = Math.max(1, (count + ROWS - 1) / ROWS);
            g.towerPage = Math.max(0, Math.min(pages - 1, g.towerPage));
            for (int k = 0; k < ROWS; k++) {
                int i = g.towerPage * ROWS + k;
                if (i >= count) break;
                Tower.Rec r = list.get(i);
                row(g, t, 3 + k, i + 1, r.name(), r.job(), r.key().equals(me), r.floor() + "층", Tower.clock(r.ms()),
                        List.of("§e" + r.floor() + "층 §7— 그 층을 깬 시간 §f" + Tower.clock(r.ms())));
            }
            if (count == 0) {
                List<List<Object>> last = TowerSystem.lastTop(board);
                t.text(VanillaGui.cellX(2) + 3, line(3), "이번 주 아직 기록이 없어요", VanillaGui.MUTED);
                if (!last.isEmpty()) {
                    List<Object> l = last.get(0);
                    t.text(VanillaGui.cellX(2) + 3, line(4), VanillaGui.fit("지난주 1위 " + l.get(0) + " · " + num(l.get(2)) + "층", 7 * 18 - 6), VanillaGui.DIM);
                }
            }
        }
        int pages = Math.max(1, (count + ROWS - 1) / ROWS);
        int page = g.towerPage;
        // 줄 9: 앞 쪽 · 내 기록 · 도전 / 나가기 · 보상 · 뒤 쪽
        g.set(9, 0, VanillaGui.blank(page > 0 ? "§f앞 쪽" : "§8앞 쪽", List.of("§7" + (page + 1) + " / " + pages + " 쪽")), VanillaMenu.MenuGui.left(() -> turn(g, -1)));
        g.set(9, 8, VanillaGui.blank(page < pages - 1 ? "§f뒤 쪽" : "§8뒤 쪽", List.of("§7" + (page + 1) + " / " + pages + " 쪽")), VanillaMenu.MenuGui.left(() -> turn(g, 1)));
        int[] mine = TowerSystem.mine(sp);
        List<String> my = new ArrayList<>();
        my.add(mine[0] > 0 ? "§7이번 주 §e" + mine[0] + "층 §f" + Tower.clock(mine[1]) : "§7이번 주 기록 없음");
        my.add(myRank > 0 ? "§7이 순위표 §f" + myRank + "위" : "§8이 순위표에 없음");
        my.add("§7다음 도전 §f" + (mine[0] + 1) + "층");
        g.set(9, 2, VanillaGui.blank("§a내 기록", my), null);
        boolean inTower = TowerRun.inRun(sp);
        if (inTower) {
            g.set(9, 4, VanillaGui.blank("§c나가기", List.of("§7싸우는 중이면 그 층은 실패 (기록은 그대로)", "", "§e눌러서 나가기")),
                    VanillaMenu.MenuGui.left(() -> g.closeThen(TowerRun::quit)));
        } else {
            String why = TowerRun.why(sp);
            Tower.Floor f = Tower.floor(mine[0] + 1);
            List<String> lore = new ArrayList<>();
            lore.add("§f" + f.n() + "층 §7· " + f.themeName() + " §8· §7Lv." + f.level());
            lore.add(f.guard() ? "§c" + (f.big() ? "큰 수문장" : "수문장") + " 층" : "§7적 " + f.total() + " (물결 " + f.waves().size() + ")");
            lore.add("§7제한 " + Tower.clock(f.limitTicks() * 50L).replaceAll("\\.00$", "") + " §8· §7혼자 · 층마다 체력 · 재사용 대기 처음부터");
            if (f.beyond()) lore.add("§c적 체력 ×" + String.format("%.2f", f.hpMult()) + " · 공격 ×" + String.format("%.2f", f.atkMult()));
            lore.add("");
            lore.add(why == null ? "§e눌러서 도전" : why);
            ItemStack b = VanillaGui.blank(why == null ? "§6도전 §f— " + f.n() + "층" : "§8도전", lore);
            if (why == null) b.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            g.set(9, 4, b, VanillaMenu.MenuGui.left(() -> {
                String w = TowerRun.why(sp);
                if (w != null) {
                    Notify.notify(sp, w, 60);
                    return;
                }
                g.closeThen(p -> {
                    String w2 = TowerRun.enter(p);
                    if (w2 != null) Notify.say(p, w2);
                });
            }));
        }
        g.set(9, 6, VanillaGui.blank("§d보상", rewardLore(board)), null);
        // 내 기록 줄 (아래 판 가운데 위)
        String mineText = mine[0] > 0 ? "내 기록 " + mine[0] + "층 " + Tower.clock(mine[1]) + (myRank > 0 ? " · " + myRank + "위" : "") : "내 기록 없음 · 1층부터";
        g.set(0, 4, VanillaGui.blank("§d" + mineText, List.of("§7순위: 그 주 가장 높이 깬 층 → 같은 층이면 그 층을 깬 시간",
                "§7" + Tower.resetText() + " 초기화 (모두 1층부터) · 순위 보상", "§7층 보상: 5층마다 골드 · 10층마다 뽑기권 (그 주 처음)")), null);
    }

    static String num(Object o) {
        return o instanceof Number n ? String.valueOf(n.longValue()) : String.valueOf(o);
    }

    static List<String> rewardLore(String board) {
        String kind = board.equals("all") ? "all" : board.equals("cp") ? null : advanced(board) ? "adv" : "base";
        List<String> out = new ArrayList<>();
        if (kind == null) {
            out.add("§7전투력 순위는 보여주기용 (보상 없음)");
            out.add("");
            out.add("§7탑 순위 보상은 전체 · 직업별 표에서");
            return out;
        }
        out.add("§7매주 " + Tower.resetText() + " — 이 순위표 보상 §8(" + Tower.rewardMinFloor() + "층 이상)");
        String job = board.startsWith("job:") ? board.substring(4) : null;
        String prev = null;
        int from = 1;
        for (int r = 1; r <= Tower.rewardedRanks(kind); r++) {
            Tower.Reward rw = Tower.rankReward(kind, r, Math.max(Tower.rewardMinFloor(), 999), job);
            String txt = rewardText(rw);
            if (prev != null && !txt.equals(prev)) {
                out.add("§e" + (from == r - 1 ? from + "위" : from + "~" + (r - 1) + "위") + " §f" + prev);
                from = r;
            }
            prev = txt;
        }
        if (prev != null) out.add("§e" + (from == Tower.rewardedRanks(kind) ? from + "위" : from + "~" + Tower.rewardedRanks(kind) + "위") + " §f" + prev);
        out.add("");
        out.add("§8전체 · 1차 · 2차 순위표 보상을 모두 받음");
        return out;
    }

    static boolean advanced(String board) {
        Jobs.Job j = board.startsWith("job:") ? Jobs.job(board.substring(4)) : null;
        return j != null && j.advanced();
    }

    static String rewardText(Tower.Reward rw) {
        List<String> p = new ArrayList<>();
        for (String c : rw.cosmetics()) {
            var d = mmorpg.fabric.cosmetic.CosmeticDefs.get(c);
            if (d != null) p.add((d.slot().equals("title") ? "칭호 「" : d.slot().equals("weapon") ? "무기 스킨 「" : "오라 「") + d.name() + "」");
        }
        if (rw.adv() > 0) p.add("한정 뽑기권 " + rw.adv());
        if (rw.ticket() > 0) p.add("상시 뽑기권 " + rw.ticket());
        if (rw.gold() > 0) p.add("골드 " + rw.gold());
        return p.isEmpty() ? "-" : String.join(" · ", p);
    }

    static void tab(VanillaMenu.MenuGui g, VanillaGui.Title t, int c, String key, ItemStack icon) {
        String board = g.towerBoard == null ? "all" : g.towerBoard;
        g.set(1, c, icon, VanillaMenu.MenuGui.left(() -> {
            g.towerBoard = key;
            g.towerJob = null;
            g.towerPage = 0;
            SkillFx.playFor(g.sp, "ui.button.click", 1.6, 0.3);
            g.refresh();
        }));
        if (key.equals(board)) t.glyph(VanillaGui.cellX(c), 1, "ring", 0xFFE070);
    }

    /** 순위 줄 r: 등 (칸 0) · 머리 (칸 1) · 이름 · 직업 · 층 · 시간 (또는 전투력) */
    static void row(VanillaMenu.MenuGui g, VanillaGui.Title t, int r, int rank, String name, String job, boolean me, String floor, String value, List<String> more) {
        int y = line(r);
        int rankRgb = rank == 1 ? 0xFFD678 : rank == 2 ? 0xE6E9F2 : rank == 3 ? 0xE0905A : VanillaGui.MUTED;
        List<String> lore = new ArrayList<>();
        lore.add("§7" + TowerSystem.jobName(job));
        lore.addAll(more);
        if (me) lore.add("§a나");
        ItemStack badge = VanillaGui.blank("§f" + rank + "위 §7" + name, lore);
        g.set(r, 0, badge, null);
        t.numCenter(VanillaGui.cellMid(0), y, String.valueOf(rank), rankRgb);
        if (rank <= 3) t.glyph(VanillaGui.cellX(0), r, "ring", rankRgb);
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        String profile = name.contains(" #") ? name.substring(0, name.indexOf(" #")) : name;
        if (!profile.isEmpty()) head.set(DataComponents.PROFILE, ResolvableProfile.createUnresolved(profile));
        g.set(r, 1, VanillaGui.named(head, (me ? "§a" : "§f") + name, lore), null);
        ItemStack info = VanillaGui.blank((me ? "§a" : "§f") + rank + "위 " + name, lore);
        for (int c = 2; c <= 8; c++) g.set(r, c, info, null);
        int nameRgb = me ? 0x8CF096 : VanillaGui.WHITE;
        t.text(VanillaGui.cellX(2) + 3, y, VanillaGui.fit(name, 50), nameRgb);
        t.text(VanillaGui.cellX(5) - 4, y, VanillaGui.fit(TowerSystem.jobName(job), 34), VanillaGui.MUTED);
        if (floor != null) t.text(VanillaGui.cellX(7) - 9, y, floor, VanillaGui.GOLD);
        int vx = VanillaGui.cellX(8) + 17 - VanillaGui.numWidth(value);
        t.num(vx, y, value, floor == null ? 0x8ADCFF : VanillaGui.WHITE);
    }

    static void turn(VanillaMenu.MenuGui g, int dir) {
        g.towerPage += dir;
        SkillFx.playFor(g.sp, "item.book.page_turn", 1.0, 0.6);
        g.refresh();
    }
}
