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
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.skill.SkillFx;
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
 * 2026-12-24 의뢰 게시판 창 ({@link QuestBoard} — 시안 "어두운 판 + 그림 종이"): 위 = 나무 테 · 어두운 코르크판에 종이 여섯 (칸 3 × 3 마다 하나 — 가운데 위 칸 =
 * 그림 (그 몬스터 전리품 · 보스 재료), 아래 두 줄 = 대상 이름 · ×수 / 보스 / 진행 / 남은 시간), 종이 색 = 한 번 (크림) · 보스 (금 + 봉인) · 반복 (연두 + ↻) ·
 * 기다림 · 잠김 (회색 + 자물쇠), 진행 중은 금 테 · 보고는 ! 표. 아래 = 자세히 상자 (이름 · 이야기 · 목표 · 보상) · 단추 (◀ ▶ · 받기 / 보상 받기 · 길 안내 · 닫기).
 * 끝낸 한 번 의뢰는 게시판에서 사라짐 (휘발성), 반복 의뢰는 보고하고 10분 뒤 다시.
 */
public final class BoardWindow {
    private BoardWindow() {}

    private static final Map<UUID, Gui> OPEN = new ConcurrentHashMap<>();
    static final int PER_PAGE = 6;
    /** 자세히 상자 줄 · 단추 줄 (QuestWindow 와 같은 자리) */
    static final int[] DETAIL_D = {137, 149, 161, 173};
    static final int BAR_D = 196;
    static final int X = 10, RIGHT = 166;
    /** 종이 색 (흰 그림을 물들임) */
    /**
     * 2026-12-24 2판 — 고른 방향 (사용자 "색감은 어두운게 좋고" — 시안 Final-Board): 종이 카드 색 (한 번 · 보스 · 반복 · 기다림 · 잠김) · 위 띠 색 · 글자 색
     */
    static final int CARD = 0x2C3348, BOSS = 0xD9B25A, REPEAT = 0x22362A, WAIT = 0x1F2433, LOCKED = 0x1A1E2A;
    static final int TOP_ONCE = 0xD9B25A, TOP_BOSS = 0xF5D98E, TOP_REPEAT = 0x5FC06A, TOP_WAIT = 0x34503A, TOP_LOCKED = 0x3A3F52;
    static final int TEXT = 0xFFFFFF, TEXT_SUB = 0xB8C0D4, TEXT_DARK = 0x171B26, TEXT_DARK_SUB = 0x4A3A18, TEXT_LOCKED = 0x6A6C78;
    static final int CREAM = 0xEDE1C4, GOLD = 0xE6BA5C, GREEN = 0xA9D08E;
    static final int PIN_RED = 0xE05A4A, PIN_BLUE = 0x5FC06A, SEAL = 0xC0392B, RING = 0xFFD34A, BANG = 0x7FE09A;
    private static final Obj BOSS_MATERIALS = Rules.get().obj("BOSS_MATERIALS");
    private static final Obj MONSTER_DROPS = Rules.get().obj("MONSTER_DROPS");

    static void init() {
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> OPEN.remove(h.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> OPEN.clear());
    }

    /** 열기 (sel = 고를 퀘스트 ID — null 이면 처음 것) */
    public static void open(ServerPlayer sp, QuestBoard.Board b, String sel) {
        if (sp == null || sp.isRemoved() || b == null || Forms.HEADLESS.contains(sp.getUUID())) return;
        Gui g = OPEN.get(sp.getUUID());
        if (g == null || !g.isOpen() || g.board != b) {
            g = new Gui(sp, b);
            g.sel = sel;
            g.render();
            OPEN.put(sp.getUUID(), g);
            g.open();
            SkillFx.playFor(sp, "item.book.page_turn", 0.9, 0.7);
            return;
        }
        g.sel = sel;
        g.render();
    }

    /** 열린 게시판 창 (시험 — 없으면 null) */
    public static Gui current(ServerPlayer sp) {
        Gui g = sp == null ? null : OPEN.get(sp.getUUID());
        return g != null && g.isOpen() ? g : null;
    }

    /** 게시판에 보일 의뢰 (진행 · 보고 → 받을 수 있는 한 번 → 반복 → 잠김 — 끝낸 한 번 의뢰는 빠짐) */
    public static List<Quest> visible(ServerPlayer sp, QuestBoard.Board b) {
        List<Quest> doing = new ArrayList<>(), open = new ArrayList<>(), rep = new ArrayList<>(), locked = new ArrayList<>();
        for (String id : b.quests()) {
            Quest q = Quests.getQuest(id);
            if (q == null) continue;
            String s = Quests.statusOf(sp, q);
            if (s.equals("done")) continue;
            if (s.equals("active") || s.equals("ready")) doing.add(q);
            else if (q.repeat) rep.add(q);
            else if (s.equals("available")) open.add(q);
            else locked.add(q);
        }
        List<Quest> out = new ArrayList<>(doing);
        out.addAll(open);
        out.addAll(rep);
        out.addAll(locked);
        return out;
    }

    /** 재료가 없는 보스의 그림 (그 보스가 부리는 몬스터의 전리품) */
    private static final Map<String, String> BOSS_ICON = Map.of("scarecrow_king", "rpg:loot_scarecrow", "scorpions", "rpg:loot_sand_scorpion",
            "jormungandr", "rpg:kraken_ink");

    /** 종이의 그림: 처치 · 가져오기 = 그 몬스터 전리품, 보스 = 그 보스 재료 (없으면 BOSS_ICON · 별철 광석) */
    static Icon iconOf(Quest q) {
        if (q.type.equals("boss")) {
            for (String k : BOSS_MATERIALS.keys()) {
                Obj m = BOSS_MATERIALS.objOrNull(k);
                if (m != null && q.target.equals(m.strOr("boss", ""))) return Icon.item(m.str("item"));
            }
            return Icon.item(BOSS_ICON.getOrDefault(q.target, "rpg:star_ore"));
        }
        if (q.type.equals("collect")) return Icon.item(q.target);
        String mob = q.target.startsWith("rpg:") ? q.target.substring(4) : q.target;
        Obj d = MONSTER_DROPS.objOrNull(mob);
        return Icon.item(d != null ? d.str("item") : "rpg:star_ore");
    }

    /** 종이 위 대상 이름 (짧게 — 몬스터 · 보스 이름, 가져오기는 전리품) */
    static String targetShort(Quest q) {
        String n = QuestText.targetLabel(q);
        int p = n.indexOf('(');
        return (p > 0 ? n.substring(0, p) : n).trim();
    }

    public static final class Gui extends SimpleGui {
        final ServerPlayer sp;
        final QuestBoard.Board board;
        int page;
        String sel;

        Gui(ServerPlayer sp, QuestBoard.Board board) {
            super(MenuType.GENERIC_9x6, sp, true);
            this.sp = sp;
            this.board = board;
            setLockPlayerInventory(true);
        }

        /** 시험: 이 쪽의 종이 (퀘스트 ID) · 고른 것 */
        public List<String> shownIds() {
            List<String> out = new ArrayList<>();
            List<Quest> list = visible(sp, board);
            for (int i = page * PER_PAGE; i < Math.min(list.size(), page * PER_PAGE + PER_PAGE); i++) out.add(list.get(i).id);
            return out;
        }

        public String selected() {
            return sel;
        }

        void render() {
            for (int i = 0; i < 90; i++) clearSlot(i);
            List<Quest> list = visible(sp, board);
            int pages = Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
            page = Math.floorMod(page, pages);
            Quest picked = null;
            if (sel != null) for (Quest q : list) if (q.id.equals(sel)) picked = q;
            if (picked != null) page = list.indexOf(picked) / PER_PAGE;
            else if (!list.isEmpty()) picked = list.get(Math.min(list.size() - 1, page * PER_PAGE));
            sel = picked == null ? null : picked.id;
            VanillaGui.Title t = new VanillaGui.Title().background(VanillaGui.Bg.BOARD);
            t.text(X, 0, board.name(), VanillaGui.GOLD);
            int open = 0;
            for (Quest q : list) if (Quests.statusOf(sp, q).equals("available")) open++;
            t.right(RIGHT, 0, (open > 0 ? "새 의뢰 " + open : "의뢰 " + list.size()) + (pages > 1 ? "  " + (page + 1) + "/" + pages : ""), VanillaGui.MUTED);
            // 종이 여섯
            for (int k = 0; k < PER_PAGE; k++) {
                int at = page * PER_PAGE + k;
                if (at >= list.size()) break;
                note(t, k, list.get(at), list.get(at) == picked);
            }
            if (list.isEmpty()) {
                t.center(88, VanillaGui.rowLine(2), "지금은 붙은 의뢰가 없어요", VanillaGui.CREAM);
                t.center(88, VanillaGui.rowLine(3), "다른 섬 게시판도 둘러보세요", VanillaGui.MUTED);
            }
            // 자세히 상자
            List<String> lines = picked == null ? List.of("§7의뢰를 눌러 고르세요") : detail(picked);
            for (int i = 0; i < lines.size() && i < DETAIL_D.length; i++) VanillaTalk.smallText(t, X, DETAIL_D[i], lines.get(i), VanillaGui.CREAM, RIGHT - X);
            // 단추
            boolean many = pages > 1;
            t.center(16, BAR_D, "◀", many ? VanillaGui.CREAM : VanillaGui.DIM);
            t.center(34, BAR_D, "▶", many ? VanillaGui.CREAM : VanillaGui.DIM);
            bar(0, 0, many ? "이전 쪽" : null, () -> turn(-1));
            bar(1, 1, many ? "다음 쪽" : null, () -> turn(1));
            Quest pq = picked;
            String act = actionLabel(pq);
            t.center(78, BAR_D, act.replaceAll("§.", ""), actionColor(pq));
            bar(2, 5, actionTip(pq), () -> act(pq));
            boolean navOk = pq != null && (Quests.statusOf(sp, pq).equals("active") || Quests.statusOf(sp, pq).equals("ready"));
            t.center(131, BAR_D, "길 안내", navOk ? VanillaGui.TEAL : VanillaGui.DIM);
            bar(6, 7, navOk ? "이 의뢰로 길 안내" : null, () -> nav(pq));
            t.center(158, BAR_D, "X", VanillaGui.RED);
            bar(8, 8, "닫기", this::close);
            setTitle(t.build());
        }

        /** 종이 하나 (k = 0 ~ 5 — 줄 nr · 칸 nc): 그림 글자 (종이 · 표) + 그림 칸 + 두 줄 */
        private void note(VanillaGui.Title t, int k, Quest q, boolean selected) {
            int nr = k / 3, nc = k % 3;
            int row = 3 * nr, col = 3 * nc;
            int gx = VanillaGui.cellX(col) + 1;
            int cx = gx + 26;
            String s = Quests.statusOf(sp, q);
            String why = s.equals("locked") ? Quests.lockReason(sp, q) : "";
            boolean boss = q.type.equals("boss");
            boolean cooling = why.equals("cooldown");
            boolean locked = s.equals("locked");
            int paper = locked ? (cooling ? WAIT : LOCKED) : boss ? BOSS : q.repeat ? REPEAT : CARD;
            int top = locked ? (cooling ? TOP_WAIT : TOP_LOCKED) : boss ? TOP_BOSS : q.repeat ? TOP_REPEAT : TOP_ONCE;
            if (selected) t.glyph(gx, row, "note_sel", RING);
            t.glyph(gx, row, "note", paper);
            t.glyph(gx, row, "note_top", top);
            t.glyph(gx, row, "note_pin", q.repeat ? PIN_BLUE : PIN_RED);
            if (boss && !locked) t.glyph(gx, row, "note_seal", SEAL);
            if (s.equals("ready")) t.glyph(gx, row, "note_bang", BANG);
            else if (s.equals("active")) t.glyph(gx, row, "note_done", RING);
            else if (q.repeat && !locked) t.glyph(gx, row, "note_badge", PIN_BLUE);
            if (locked) t.glyph(gx, row, "note_lock", 0x8A93AD);
            // 두 줄: 대상 이름 · 수 / 상태
            String name = targetShort(q);
            boolean onGold = boss && !locked;
            int ink = locked ? TEXT_LOCKED : onGold ? TEXT_DARK : TEXT;
            String line1 = fit(name, 46);
            t.center(cx, VanillaGui.rowLine(row + 1), line1, ink);
            String line2;
            int c2 = locked ? TEXT_LOCKED : onGold ? TEXT_DARK_SUB : TEXT_SUB;
            if (s.equals("ready")) {
                line2 = "보고!";
                c2 = onGold ? 0x1E6A2E : 0x7FE09A;
            } else if (s.equals("active")) {
                double n = Quests.progressOf(sp, q);
                line2 = boss ? "진행 중" : Js.str(Math.min(n, q.count)) + "/" + q.count;
                c2 = onGold ? 0x5A3A00 : 0xFFD34A;
            } else if (cooling) line2 = QuestBoard.clock(QuestBoard.cooldownLeftSec(sp, q));
            else if (why.equals("level")) line2 = "Lv." + q.minLevel;
            else if (locked) line2 = "잠김";
            else line2 = boss ? "보스" : (q.repeat ? "반복 " : "") + "×" + q.count;
            t.center(cx, VanillaGui.rowLine(row + 2), line2, c2);
            // 칸: 가운데 위 = 그림, 나머지 = 보이지 않는 단추 (모두 같은 종이)
            List<String> lore = new ArrayList<>(detail(q));
            lore.add("");
            lore.add("§e눌러서 고르기");
            GuiElement.ClickCallback cb = (idx, type, action, g) -> {
                if (type.isLeft || type.isRight) {
                    sel = q.id;
                    SkillFx.playFor(sp, "ui.button.click", 1.6, 0.3);
                    render();
                }
            };
            for (int r = row; r < row + 3; r++) {
                for (int c = col; c < col + 3; c++) {
                    ItemStack st = r == row && c == col + 1 ? VanillaTalk.iconStack(iconOf(q)) : mmorpg.fabric.ui.UiIcons.blank();
                    st = VanillaGui.named(st, QuestText.titleOf(q, boss ? "§6" : "§f"), lore);
                    setSlot(r * 9 + c, new SimpleGuiElement(st, cb));
                }
            }
        }

        /** 글자 너비 max 안으로 (넘으면 …) */
        private static String fit(String s, int max) {
            if (VanillaGui.width(s) <= max) return s;
            String out = s;
            while (out.length() > 1 && VanillaGui.width(out + "…") > max) out = out.substring(0, out.length() - 1);
            return out + "…";
        }

        /** 자세히 상자 (네 줄 — 이름 · 이야기 · 목표 · 보상) */
        private List<String> detail(Quest q) {
            List<String> out = new ArrayList<>();
            String s = Quests.statusOf(sp, q);
            String kind = q.type.equals("boss") ? "§6보스 의뢰" : q.repeat ? "§b반복 의뢰 §8(10분)" : "§e한 번 의뢰";
            out.add(QuestText.titleOf(q, "§f") + " §8· " + kind);
            out.add("§7" + q.offer.replace("||", " ").replace("|", " "));
            String goal = q.type.equals("boss") ? "§7목표 §f" + targetShort(q) + " 처치 (보스 제단)" : "§7목표 §f" + Quests.objectiveOf(sp, q);
            if (s.equals("ready")) goal += " §a완료!";
            out.add(goal);
            out.add("§7보상 " + QuestBoard.rewardLine(sp, q));
            return out;
        }

        private String actionLabel(Quest q) {
            if (q == null) return "—";
            String s = Quests.statusOf(sp, q);
            return switch (s) {
                case "available" -> "받기";
                case "ready" -> "보상 받기";
                case "active" -> "진행 중";
                default -> {
                    String why = Quests.lockReason(sp, q);
                    if (why.equals("cooldown")) yield "다시 받기 " + QuestBoard.clock(QuestBoard.cooldownLeftSec(sp, q));
                    if (why.equals("level")) yield "레벨 " + q.minLevel + "부터";
                    yield "잠김";
                }
            };
        }

        private int actionColor(Quest q) {
            if (q == null) return VanillaGui.DIM;
            String s = Quests.statusOf(sp, q);
            return s.equals("available") ? VanillaGui.WHITE : s.equals("ready") ? VanillaGui.GREEN : s.equals("active") ? VanillaGui.GOLD : VanillaGui.DIM;
        }

        private String actionTip(Quest q) {
            if (q == null) return null;
            String s = Quests.statusOf(sp, q);
            if (s.equals("available")) return "§f의뢰를 받습니다 §8(" + Quests.objectiveOf(sp, q) + ")";
            if (s.equals("ready")) return "§a보상을 받습니다";
            if (s.equals("active")) return "§7목표를 채우면 여기서 보상을 받아요";
            return "§7" + actionLabel(q);
        }

        private void act(Quest q) {
            if (q == null) return;
            String s = Quests.statusOf(sp, q);
            if (s.equals("available")) {
                QuestBoard.accept(sp, q);
                render();
                return;
            }
            if (s.equals("ready")) {
                if (!QuestBoard.turnIn(sp, q)) {
                    Notify.notify(sp, "§c가져올 것이 모자랍니다 §8(" + Quests.objectiveOf(sp, q) + ")");
                    SkillFx.playFor(sp, "note.bass", 0.8, 0.8);
                    render();
                    return;
                }
                // 한 번 의뢰는 게시판에서 사라짐 → 다음 종이를 고름
                sel = q.repeat ? q.id : null;
                Tasks.later(0, () -> {
                    if (isOpen()) render();
                });
                render();
                return;
            }
            SkillFx.playFor(sp, "note.bass", 0.7, 0.6);
        }

        private void nav(Quest q) {
            if (q == null) return;
            String s = Quests.statusOf(sp, q);
            if (!s.equals("active") && !s.equals("ready")) return;
            if (Quests.navOf(sp).off()) Quests.setNavOff(sp, false);
            Quests.pinQuest(sp, q.id);
            Notify.notify(sp, "§b§l길 안내 §r§f" + q.title);
            SkillFx.playFor(sp, "random.click", 1.3, 1);
            render();
        }

        private void turn(int by) {
            List<Quest> list = visible(sp, board);
            int pages = Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
            if (pages <= 1) return;
            page = Math.floorMod(page + by, pages);
            int at = page * PER_PAGE;
            sel = at < list.size() ? list.get(at).id : null;
            SkillFx.playFor(sp, "item.book.page_turn", 1.2, 0.6);
            render();
        }

        /** 맨 아래 단추 (핫바 자리 칸 from ~ to) */
        private void bar(int from, int to, String tip, Runnable run) {
            GuiElement.ClickCallback cb = (idx, type, action, g) -> {
                if (type.isLeft || type.isRight) run.run();
            };
            for (int c = from; c <= to; c++) {
                ItemStack st = mmorpg.fabric.ui.UiIcons.blank();
                st = tip == null ? VanillaTalk.hidden(st) : VanillaGui.named(st, tip, List.of());
                setSlot(81 + c, new SimpleGuiElement(st, cb));
            }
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
