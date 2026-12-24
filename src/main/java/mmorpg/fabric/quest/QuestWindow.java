package mmorpg.fabric.quest;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElement;
import eu.pb4.sgui.api.elements.SimpleGuiElement;
import eu.pb4.sgui.api.gui.SimpleGui;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.core.Js;
import mmorpg.fabric.Notify;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.ui.DialogForm;
import mmorpg.fabric.ui.Forms;
import mmorpg.fabric.ui.Icon;
import mmorpg.fabric.vanilla.VanillaGui;
import mmorpg.fabric.vanilla.VanillaTalk;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-12-23 퀘스트 창 (사용자 "퀘스트 목록창도 우리 UI로 만들고 싶음"): 모드 없는 클라이언트의 /quest · 메뉴 퀘스트 단추를 바닐라 대화창 목록 대신 상자 창 하나로
 * (tools/vanilla_gui.py quest_page — 메뉴와 같은 남색 · 금테).
 * <ul>
 * <li>줄 0 = 메인 이야기 카드 (금빛 — 지금 메인 퀘스트 · 다음 이야기), 줄 1 ~ 5 = 진행 중인 퀘스트 (그림 · 이름 · 진행 — 누르면 고름, 고른 줄은 금 테).
 * 마우스를 올리면 그 퀘스트의 자세한 설명 전부</li>
 * <li>아래 자세히 상자 = 고른 퀘스트 (종류 · 의뢰 · 목표 · 보상 · 지금 할 일 — 네 줄)</li>
 * <li>맨 아래 단추: ◀ ▶ (쪽) · 길 안내 (켜기 / 이 퀘스트 안내 / 끄기) · 포기 (확인 대화창) · 일지 (이야기 일지)</li>
 * </ul>
 * Esc = 닫기 (부른 쪽의 done — 메뉴에서 열면 메뉴로). 모드 클라이언트는 그대로 QuestLog (대화창 목록).
 */
public final class QuestWindow {
    private QuestWindow() {}

    private static final Map<UUID, Gui> OPEN = new ConcurrentHashMap<>();
    /** 한 쪽의 퀘스트 줄 (줄 1 ~ 5) */
    static final int PER_PAGE = 5;
    /** 고른 것 = 메인 카드 (진행 중이 아닌 메인 이야기) */
    static final String MAIN = "#main";
    /** 글 x · 오른쪽 끝 (작은 글자 — 위 판 줄 · 자세히 상자) */
    static final int X = 10, LABEL_X = 28, RIGHT = 164;
    /** 자세히 상자 줄 (VanillaGui.LINES — 137 · 149 · 161 · 173) · 단추 줄 */
    static final int[] DETAIL_D = {137, 149, 161, 173};
    static final int BAR_D = 196;
    /** 단추 (핫바 자리 칸) — ◀ 0 · ▶ 1 · 길 안내 2 ~ 4 · 포기 5 ~ 6 · 일지 7 ~ 8, 글 가운데 x */
    static final int PREV = 0, NEXT = 1;
    static final int NAV_X = 70, GIVE_UP_X = 115, JOURNAL_X = 151;
    /** 메인 카드 그림 (아이템을 만드는 것은 서버가 켠 뒤 — 클래스를 불러올 때 만들면 "Components not bound yet", CI 51257657229) */
    static Icon mainIcon() {
        return Icon.of("textures/items/book_enchanted");
    }

    static void init() {
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> OPEN.remove(h.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> OPEN.clear());
    }

    /** 이 창으로 보여 줄 사람 (모드 없는 클라이언트 · 시험 몸 아님) */
    public static boolean supports(ServerPlayer sp) {
        return sp != null && !Forms.HEADLESS.contains(sp.getUUID()) && !Forms.canShow(sp) && mmorpg.fabric.vanilla.VanillaForms.supports(sp);
    }

    /** 열기 (done = 닫을 때 — 메뉴에서 열면 메뉴로) */
    public static void open(ServerPlayer sp, Runnable done) {
        open(sp, done, 0, null);
    }

    static void open(ServerPlayer sp, Runnable done, int page, String sel) {
        if (sp == null || sp.isRemoved()) return;
        Gui g = OPEN.get(sp.getUUID());
        if (g == null || !g.isOpen()) {
            g = new Gui(sp, done);
            g.page = page;
            g.sel = sel;
            g.render();
            OPEN.put(sp.getUUID(), g);
            g.open();
            SkillFx.playFor(sp, "item.book.page_turn", 1.1, 0.6);
            return;
        }
        g.done = done;
        g.page = page;
        g.sel = sel;
        g.render();
    }

    /** 열린 퀘스트 창 (시험 — 없으면 null) */
    public static Gui current(ServerPlayer sp) {
        Gui g = sp == null ? null : OPEN.get(sp.getUUID());
        return g != null && g.isOpen() ? g : null;
    }

    /** 진행 중인 퀘스트 (QuestLog 와 같은 차례) */
    static List<Quest> active(ServerPlayer sp) {
        List<Quest> list = new ArrayList<>();
        for (Map.Entry<String, Quest.Entry> en : Quests.stateOf(sp).entrySet()) {
            Quest q = en.getValue().active() ? Quests.getQuest(en.getKey()) : null;
            if (q != null) list.add(q);
        }
        list.sort(Quests::questOrder);
        return list;
    }

    public static final class Gui extends SimpleGui {
        final ServerPlayer sp;
        Runnable done;
        int page;
        /** 고른 퀘스트 id (null = 저절로 — 길 안내 중인 것 · 첫 줄) */
        String sel;
        /** 다른 창으로 넘어감 (닫혀도 done 을 부르지 않음) */
        boolean leaving;

        Gui(ServerPlayer sp, Runnable done) {
            super(MenuType.GENERIC_9x6, sp, true);
            this.sp = sp;
            this.done = done;
            setLockPlayerInventory(true);
        }

        /** 시험: 보이는 퀘스트 이름 · 고른 것 */
        public List<String> titles() {
            List<String> out = new ArrayList<>();
            List<Quest> list = active(sp);
            for (int i = page * PER_PAGE; i < Math.min(list.size(), page * PER_PAGE + PER_PAGE); i++) out.add(list.get(i).title);
            return out;
        }

        public String selected() {
            return sel;
        }

        void render() {
            for (int i = 0; i < 90; i++) clearSlot(i);
            List<Quest> list = active(sp);
            int pages = Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
            page = Math.floorMod(page, pages);
            Quest main = Quests.nextMain(sp);
            boolean mainActive = main != null && list.contains(main);
            // 고른 것: 없으면 길 안내 중인 퀘스트 · 이 쪽의 첫 줄 · 메인 카드
            Quest picked = null;
            if (sel != null && !sel.equals(MAIN)) for (Quest q : list) if (q.id.equals(sel)) picked = q;
            if (picked == null && !MAIN.equals(sel)) {
                Quests.NavGoal goal = Quests.navGoal(sp);
                if (goal != null && list.contains(goal.q())) picked = goal.q();
                else if (!list.isEmpty()) picked = list.get(Math.min(list.size() - 1, page * PER_PAGE));
                if (picked != null) {
                    int at = list.indexOf(picked);
                    page = at / PER_PAGE;
                }
            }
            sel = picked != null ? picked.id : MAIN;
            VanillaGui.Title t = new VanillaGui.Title().background(VanillaGui.Bg.QUEST);
            t.text(X, 0, "퀘스트", VanillaGui.GOLD);
            String count = list.isEmpty() ? "진행 없음" : "진행 " + list.size() + (pages > 1 ? "  " + (page + 1) + "/" + pages : "");
            t.right(RIGHT + 2, 0, count, VanillaGui.MUTED);
            // 고른 줄 테 (글보다 먼저)
            int selRow = -1;
            if (picked == null || mainActive && picked == main && rowOf(list, picked) < 0) selRow = 0;
            else if (rowOf(list, picked) >= 0) selRow = rowOf(list, picked);
            if (selRow >= 0) t.glyph(6, selRow, "row_sel", VanillaGui.GOLD);
            // 줄 0: 메인 이야기 카드
            String mainText = QuestLog.mainLine(sp).replace("§6[메인] ", "");
            // 2026-12-23 메인 NPC 를 세운 적 없는 세계 (시험 세계 등) 에서도 하고 있는 메인 퀘스트는 보임 (CI 사진 11e2 — 「메인 이야기 없음」 아래에 [메인] 줄)
            if (mainText.isEmpty() && mainActive) mainText = "§f" + main.title + " §7진행 중";
            if (mainText.isEmpty()) mainText = "§7메인 이야기 없음";
            VanillaTalk.smallText(t, LABEL_X, 17, "§6메인 §8· " + mainText, VanillaGui.CREAM, RIGHT - LABEL_X);
            setRow(0, VanillaTalk.iconStack(mainIcon()), detailLore(main, mainActive), () -> {
                sel = mainActive ? main.id : MAIN;
                click();
            });
            // 줄 1 ~ 5: 퀘스트
            for (int i = 0; i < PER_PAGE; i++) {
                int at = page * PER_PAGE + i;
                if (at >= list.size()) break;
                Quest q = list.get(at);
                int row = 1 + i;
                int d = 17 + 18 * row;
                boolean ready = !q.type.equals("talk") && Quests.isReady(sp, q);
                Double n = q.type.equals("talk") ? null : Quests.progressOf(sp, q);
                String prog = ready ? "§a완료 가능" : n == null ? "" : "§7" + Js.str(Math.min(n, q.count)) + "/" + q.count;
                int progW = VanillaTalk.smallWidth(prog);
                VanillaTalk.smallText(t, LABEL_X, d, QuestText.titleOf(q, ready ? "§a" : q.main ? "§e" : "§f"), VanillaGui.CREAM, RIGHT - LABEL_X - progW - 6);
                if (!prog.isEmpty()) VanillaTalk.smallText(t, RIGHT - progW, d, prog, VanillaGui.MUTED, progW + 2);
                Icon icon = ready ? DialogForm.READY : Icon.of(Quest.TYPES.get(q.type).icon());
                setRow(row, VanillaTalk.iconStack(icon), detailLore(q, true), () -> {
                    sel = q.id;
                    click();
                });
            }
            // 자세히 상자
            List<String> lines = picked != null ? detail(picked) : mainDetail(main);
            for (int i = 0; i < lines.size() && i < DETAIL_D.length; i++) VanillaTalk.smallText(t, X, DETAIL_D[i], lines.get(i), VanillaGui.CREAM, RIGHT - X + 2);
            // 단추
            boolean many = pages > 1;
            t.center(16, BAR_D, "◀", many ? VanillaGui.CREAM : VanillaGui.DIM);
            t.center(34, BAR_D, "▶", many ? VanillaGui.CREAM : VanillaGui.DIM);
            bar(PREV, PREV, many ? "이전 쪽" : null, () -> turn(-1));
            bar(NEXT, NEXT, many ? "다음 쪽" : null, () -> turn(1));
            Quest pq = picked;
            String nav = navLabel(pq);
            VanillaTalk.smallText(t, NAV_X - VanillaTalk.smallWidth(nav) / 2, BAR_D, nav, VanillaGui.CREAM, 52);
            bar(2, 4, nav.contains("켜기") ? "길 안내를 켭니다" : nav.contains("이걸") ? "고른 퀘스트로 길 안내" : "길 안내를 끕니다 (/nav 로 다시 켜기)", () -> nav(pq));
            String giveUp = pq != null ? "§c포기" : "§8포기";
            VanillaTalk.smallText(t, GIVE_UP_X - VanillaTalk.smallWidth(giveUp) / 2, BAR_D, giveUp, VanillaGui.CREAM, 34);
            bar(5, 6, pq != null ? "고른 퀘스트 포기 (확인을 한 번 더 받음)" : null, () -> giveUp(pq));
            VanillaTalk.smallText(t, JOURNAL_X - VanillaTalk.smallWidth("§6일지") / 2, BAR_D, "§6일지", VanillaGui.CREAM, 34);
            bar(7, 8, "지나온 이야기 · 대화 다시 읽기", this::journal);
            setTitle(t.build());
        }

        /** 이 쪽에서 그 퀘스트의 줄 (1 ~ 5 — 없으면 -1) */
        private int rowOf(List<Quest> list, Quest q) {
            int at = q == null ? -1 : list.indexOf(q);
            if (at < 0 || at / PER_PAGE != page) return -1;
            return 1 + at % PER_PAGE;
        }

        /** 줄 하나 (칸 0 = 그림 · 칸 1 ~ 8 = 보이지 않는 단추) — 마우스를 올리면 자세한 설명 */
        private void setRow(int row, ItemStack icon, List<String> lore, Runnable run) {
            GuiElement.ClickCallback cb = (idx, type, action, g) -> {
                if (type.isLeft || type.isRight) run.run();
            };
            for (int c = 0; c < 9; c++) {
                ItemStack st = c == 0 ? icon : mmorpg.fabric.ui.UiIcons.blank();
                st = lore.isEmpty() ? VanillaTalk.hidden(st) : VanillaGui.named(st, lore.get(0), lore.subList(1, lore.size()));
                setSlot(row * 9 + c, new SimpleGuiElement(st, cb));
            }
        }

        /** 맨 아래 단추 (핫바 자리 칸 from ~ to) */
        private void bar(int from, int to, String tip, Runnable run) {
            GuiElement.ClickCallback cb = (idx, type, action, g) -> {
                if (type.isLeft || type.isRight) run.run();
            };
            for (int c = from; c <= to; c++) {
                ItemStack st = mmorpg.fabric.ui.UiIcons.blank();
                st = tip == null ? VanillaTalk.hidden(st) : VanillaGui.named(st, "§f" + tip, List.of());
                setSlot(81 + c, new SimpleGuiElement(st, cb));
            }
        }

        private void click() {
            SkillFx.playFor(sp, "ui.button.click", 1.7, 0.3);
            render();
        }

        private void turn(int by) {
            List<Quest> list = active(sp);
            int pages = Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
            if (pages <= 1) return;
            page = Math.floorMod(page + by, pages);
            int at = page * PER_PAGE;
            sel = at < list.size() ? list.get(at).id : MAIN;
            SkillFx.playFor(sp, "item.book.page_turn", 1.2, 0.6);
            render();
        }

        /** 길 안내 단추의 글 */
        private String navLabel(Quest q) {
            if (Quests.navOf(sp).off()) return "§b안내 켜기";
            Quests.NavGoal cur = Quests.navGoal(sp);
            boolean pinned = q != null && cur != null && cur.q().id.equals(q.id);
            if (q != null && !pinned && Quests.goalOf(sp, q) != null) return "§b이걸 안내";
            return "§7안내 끄기";
        }

        private void nav(Quest q) {
            if (Quests.navOf(sp).off()) {
                Quests.setNavOff(sp, false);
                Notify.notify(sp, "§b§l길 안내 §r§f켰습니다");
                SkillFx.playFor(sp, "random.click", 1.3, 1);
            } else {
                Quests.NavGoal cur = Quests.navGoal(sp);
                boolean pinned = q != null && cur != null && cur.q().id.equals(q.id);
                if (q != null && !pinned && Quests.goalOf(sp, q) != null) {
                    Quests.pinQuest(sp, q.id);
                    Notify.notify(sp, "§b§l길 안내 §r§f" + q.title);
                    SkillFx.playFor(sp, "random.click", 1.3, 1);
                } else {
                    Quests.setNavOff(sp, true);
                    Notify.notify(sp, "§7길 안내를 껐습니다 §8(/nav 로 다시 켜기)");
                    SkillFx.playFor(sp, "random.click", 0.8, 1);
                }
            }
            render();
        }

        private void giveUp(Quest q) {
            if (q == null) return;
            leave();
            Runnable d = done;
            int pg = page;
            QuestTalk.confirmAbandon(sp, q.title, q, ok -> QuestWindow.open(sp, d, pg, ok != null && ok ? null : q.id));
        }

        private void journal() {
            leave();
            Runnable d = done;
            int pg = page;
            String s = sel;
            SkillFx.playFor(sp, "item.book.page_turn", 1.0, 0.8);
            StoryJournal.root(sp, () -> QuestWindow.open(sp, d, pg, s), 1);
        }

        /** 다른 창으로 넘어감 (이 창은 그 창이 바꿈 — 닫기로 치지 않음) */
        private void leave() {
            leaving = true;
            OPEN.remove(sp.getUUID(), this);
        }

        /** 자세히 상자 (고른 퀘스트 — 네 줄) */
        private List<String> detail(Quest q) {
            List<String> out = new ArrayList<>();
            boolean ready = !q.type.equals("talk") && Quests.isReady(sp, q);
            String kind = kindOf(q);
            out.add((kind.isEmpty() ? "§f퀘스트" : kind) + " §8· §7의뢰 §f" + QuestText.giverName(q));
            out.add("§7목표 §f" + Quests.objectiveOf(sp, q));
            out.add("§7보상 §f" + QuestText.rewardText(q, QuestRewards.rewardFor(sp, q)));
            if (ready) out.add("§a목표 달성! §f" + QuestText.giverName(q) + "§a에게 돌아가세요");
            else if (q.type.equals("trial")) {
                List<String> left = QuestText.trialBossesLeft(q, Quests.trialCounts(sp, q));
                out.add(left.isEmpty() ? "" : "§7남은 보스 §f" + String.join(", ", left));
            } else if (q.type.equals("boss")) out.add("§7보스 제단을 눌러 불러냅니다");
            else out.add(QuestLog.navLine(sp));
            return out;
        }

        /** 메인 카드를 골랐을 때 (메인 이야기가 진행 중이 아님) */
        private List<String> mainDetail(Quest main) {
            List<String> out = new ArrayList<>();
            String line = QuestLog.mainLine(sp);
            out.add("§6메인 이야기");
            out.add(line.isEmpty() ? "§7아직 이야기가 없습니다" : line.replace("§6[메인] ", ""));
            if (active(sp).isEmpty()) {
                out.add("§f진행 중인 퀘스트가 없습니다.");
                out.add("§7이름 앞에 §e[!]§7 가 붙은 NPC에게 말을 걸어 보세요");
            } else out.add(QuestLog.navLine(sp));
            return out;
        }

        /** 마우스를 올렸을 때의 설명 (이름 + 자세한 줄 — 자르지 않음) */
        private List<String> detailLore(Quest q, boolean isActive) {
            if (q == null) return List.of("§6메인 이야기", "§7" + QuestLog.mainLine(sp).replaceAll("§.", ""));
            List<String> out = new ArrayList<>();
            out.add(QuestText.titleOf(q, "§f"));
            if (!isActive) {
                out.add("§7" + QuestLog.mainLine(sp).replaceAll("§.", ""));
                return out;
            }
            out.addAll(detail(q));
            out.add("");
            out.add("§e눌러서 고르기");
            return out;
        }

        private static String kindOf(Quest q) {
            if (q.main) return "§6메인" + (q.path.isEmpty() || MainQuests.MAIN_PATHS.get(q.path) == null ? "" : " · " + MainQuests.MAIN_PATHS.get(q.path).name());
            if (q.side.equals("repeat")) return "§b반복 의뢰";
            if (QuestBoard.isBoard(q)) return q.repeat ? "§b게시판 반복 의뢰" : "§a게시판 의뢰";
            if (q.side.equals("royal")) return "§d왕실";
            if (q.side.equals(SideQuests.NATION)) {
                SideQuests.Nation n = SideQuests.nationOfQuest(q.id);
                return (SideQuests.isStory(n) ? "§6메인 이야기" : "§6나라 의뢰") + (n != null ? " · " + n.name() : "");
            }
            if (q.side.equals("legend")) return "§c전설";
            return "";
        }

        @Override
        public boolean onAnyClick(int index, ClickType type, ContainerInput action) {
            return true;
        }

        @Override
        public void onPlayerClose(boolean success) {
            if (!OPEN.remove(sp.getUUID(), this) || leaving) return;
            if (done != null) done.run();
        }
    }
}
