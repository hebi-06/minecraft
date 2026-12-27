package mmorpg.fabric.quest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import mmorpg.core.Js;
import mmorpg.fabric.BedrockText;
import mmorpg.fabric.vanilla.VanillaQuestPanel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.network.protocol.game.ClientboundResetScorePacket;
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

/**
 * 2026-12-22 오른쪽 퀘스트 알림판 (사용자 "스토리 UI가 없어서 보기 힘듬" · 카드 "오른쪽 퀘스트 알림판"): 모드 없는 클라이언트의 화면 오른쪽 (점수판 자리) 에 그 사람만의
 * 퀘스트 판. 2판 (사용자 "오른쪽 퀘스트 표시 좀 더 세련되게 하고 싶음 ui로"): 그림 글꼴로 그린 판 (VanillaQuestPanel — 점수판 제목 글자) — 머리 줄 (메인 퀘스트 · 장) ·
 * 퀘스트 이름 · 목표 (체크 상자 · 진행 막대) · 다 채웠으면 목표 달성 · "누구에게 보고" · 방향 화살표 · 거리 (예전 화면 위 길 안내 막대 — VanillaNav 가 셈) · 다른 진행 중
 * 퀘스트 둘. 빈 줄 몇 개로 판의 세로 자리만 잡음. 1초마다 · 길 안내가 바뀔 때 판이 바뀐 것만 보냄 · 연출 중 · 퀘스트가 없으면 치움. 서버 점수판에는 넣지 않음
 * (패킷만 — 다른 사람과 섞이지 않게).
 */
public final class QuestTracker {
    private QuestTracker() {}

    static final String NAME = "rpg_quest";

    private record Sent(String key, int filler, List<String> lines) {}

    /** 글자 판의 화살표 (보는 쪽 기준 — 위가 앞, 시계 방향 45°씩) */
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    /** 사람마다 보낸 판 (없으면 판 없음) */
    private static final Map<UUID, Sent> SENT = new HashMap<>();

    /** 시험용: 지금 판의 줄 (글자 — 없으면 null) */
    public static List<String> lines(ServerPlayer sp) {
        Sent s = SENT.get(sp.getUUID());
        return s == null ? null : s.lines();
    }

    /** 1초마다 (StoryFlow 틱) */
    public static void tick(MinecraftServer server) {
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            try {
                update(sp);
            } catch (RuntimeException e) {
                mmorpg.fabric.Mmorpg.LOG.warn("[quest-tracker] {}", e.toString());
            }
        }
        SENT.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
    }

    public static void update(ServerPlayer sp) {
        boolean show = mmorpg.fabric.vanilla.VanillaClients.isVanilla(sp) && !mmorpg.fabric.vanilla.Cutscene.watching(sp);
        VanillaQuestPanel.Model model = show ? build(sp) : null;
        if (model != null && model.rows().isEmpty()) model = null;
        Sent had = SENT.get(sp.getUUID());
        if (model == null) {
            if (had != null) {
                sp.connection.send(new ClientboundSetObjectivePacket(objective(sp, Component.empty()), ClientboundSetObjectivePacket.METHOD_REMOVE));
                SENT.remove(sp.getUUID());
            }
            return;
        }
        String key = model.toString();
        int filler = VanillaQuestPanel.fillerLines(model);
        if (had != null && had.key().equals(key) && had.filler() == filler) return;
        Objective obj = objective(sp, VanillaQuestPanel.title(model));
        if (had == null) {
            sp.connection.send(new ClientboundSetObjectivePacket(obj, ClientboundSetObjectivePacket.METHOD_ADD));
            sp.connection.send(new ClientboundSetDisplayObjectivePacket(DisplaySlot.SIDEBAR, obj));
        } else if (!had.key().equals(key)) {
            sp.connection.send(new ClientboundSetObjectivePacket(obj, ClientboundSetObjectivePacket.METHOD_CHANGE));
        }
        int was = had == null ? 0 : had.filler();
        // 빈 줄 (판의 세로 자리 · 바닐라 바탕 띠 길이 — 글자 없음 · 점수 숫자 없음)
        for (int i = was; i < filler; i++) {
            sp.connection.send(new ClientboundSetScorePacket("e" + i, NAME, filler - i, Optional.of(Component.empty()), Optional.of(BlankFormat.INSTANCE)));
        }
        for (int i = filler; i < was; i++) sp.connection.send(new ClientboundResetScorePacket("e" + i, NAME));
        SENT.put(sp.getUUID(), new Sent(key, filler, linesOf(model)));
    }

    static Objective objective(ServerPlayer sp, Component title) {
        return new Objective(sp.level().getServer().getScoreboard(), NAME, ObjectiveCriteria.DUMMY, title, ObjectiveCriteria.RenderType.INTEGER, false,
                BlankFormat.INSTANCE);
    }

    /** 판의 줄 (글자 — 시험 · 기록) */
    static List<String> linesOf(VanillaQuestPanel.Model m) {
        List<String> out = new ArrayList<>();
        out.add(m.head() + (m.tag().isEmpty() ? "" : " · " + m.tag()));
        for (VanillaQuestPanel.Row r : m.rows()) {
            switch (r.kind()) {
                case GAP -> out.add("");
                case BAR -> out.add(r.a() + "/" + r.b());
                case NAV -> out.add(ARROWS[Math.floorMod(r.a(), 8)] + " " + r.text() + (r.extra().isEmpty() ? "" : " " + r.extra()));
                case OTHER -> out.add("· " + r.text() + (r.extra().isEmpty() ? "" : " " + r.extra()));
                default -> out.add(r.text());
            }
        }
        return out;
    }

    /** 판 (없으면 null) */
    static VanillaQuestPanel.Model build(ServerPlayer sp) {
        List<VanillaQuestPanel.Row> rows = new ArrayList<>();
        Quests.NavGoal g = Quests.navGoal(sp);
        Quest top = g == null ? null : g.q();
        String head = "퀘스트";
        String tag = "";
        boolean main = false;
        int tw = VanillaQuestPanel.titleWidth();
        int aw = VanillaQuestPanel.afterIconWidth();
        if (top != null) {
            String ch = StoryQuests.chapterOf(top.id);
            main = top.main || !ch.isEmpty();
            if (main) head = "메인 퀘스트";
            if (!ch.isEmpty()) {
                String name = StoryQuests.chapterName(ch);
                int sp1 = name.indexOf(' ');
                tag = sp1 > 0 ? name.substring(0, sp1) : name;
            }
            rows.add(VanillaQuestPanel.Row.of(VanillaQuestPanel.Kind.TITLE, VanillaQuestPanel.fit(BedrockText.toJava(top.title), tw)));
            boolean ready = !top.type.equals("talk") && Quests.isReady(sp, top);
            if (ready) {
                String to = Quests.reportTo(top);
                String who = Quests.npcNameByKey(to);
                if (who.isEmpty()) who = MainQuests.mainNpcCall(to);
                if (who.isEmpty()) who = Quests.giverName(top);
                rows.add(VanillaQuestPanel.Row.of(VanillaQuestPanel.Kind.DONE, "목표 달성!"));
                rows.add(VanillaQuestPanel.Row.of(VanillaQuestPanel.Kind.TALK, VanillaQuestPanel.fit(who + "에게 보고", aw - 1)));
            } else if ("offer".equals(g.why())) {
                String who = Quests.npcNameByKey(g.npc());
                if (who.isEmpty()) who = MainQuests.mainNpcCall(g.npc());
                rows.add(VanillaQuestPanel.Row.of(VanillaQuestPanel.Kind.TALK, VanillaQuestPanel.fit((who.isEmpty() ? "NPC" : who) + "에게 말 걸기", aw - 1)));
            } else {
                String obj = BedrockText.toJava(QuestText.objectiveText(top, null)).replaceAll("§.", "");
                List<String> wrapped = VanillaQuestPanel.wrap(obj, aw, 2);
                for (int i = 0; i < wrapped.size(); i++) {
                    rows.add(VanillaQuestPanel.Row.of(i == 0 ? VanillaQuestPanel.Kind.OBJ : VanillaQuestPanel.Kind.OBJ2, wrapped.get(i)));
                }
                Double n = top.type.equals("talk") ? null : Quests.progressOf(sp, top);
                if (n != null && top.count > 1 && !List.of("trial", "choose", "job").contains(top.type)) {
                    rows.add(new VanillaQuestPanel.Row(VanillaQuestPanel.Kind.BAR, "", (int) Math.min(Math.floor(n), top.count), top.count, ""));
                }
                if (g.lv() > 0 && "level".equals(g.why())) rows.add(VanillaQuestPanel.Row.of(VanillaQuestPanel.Kind.OBJ2, "레벨 " + g.lv() + " 까지"));
            }
            // 방향 · 거리 (예전 화면 위 길 안내 막대 — VanillaNav)
            mmorpg.fabric.nav.VanillaNav.Hint h = mmorpg.fabric.nav.VanillaNav.hint(sp);
            if (h != null) {
                if (h.here()) rows.add(VanillaQuestPanel.Row.of(VanillaQuestPanel.Kind.HERE, VanillaQuestPanel.fit(h.tail().isEmpty() ? "도착" : "도착 · " + h.tail(), aw)));
                else if (h.dir() >= 0) rows.add(new VanillaQuestPanel.Row(VanillaQuestPanel.Kind.NAV, h.dist(), h.dir(), 0, h.height()));
                else if (!h.tail().isEmpty()) rows.add(VanillaQuestPanel.Row.of(VanillaQuestPanel.Kind.OBJ2, VanillaQuestPanel.fit(h.tail(), aw)));
            }
        }
        // 그 밖의 진행 중 퀘스트 (둘)
        List<Quest> others = new ArrayList<>();
        for (Map.Entry<String, Quest.Entry> en : Quests.stateOf(sp).entrySet()) {
            Quest q = en.getValue().active() ? Quests.getQuest(en.getKey()) : null;
            if (q != null && q != top) others.add(q);
        }
        others.sort(Quests::questOrder);
        if (!others.isEmpty()) {
            if (!rows.isEmpty()) rows.add(VanillaQuestPanel.Row.of(VanillaQuestPanel.Kind.GAP, ""));
            for (int i = 0; i < Math.min(2, others.size()); i++) {
                Quest q = others.get(i);
                boolean ready = !q.type.equals("talk") && Quests.isReady(sp, q);
                String prog = ready ? "✔" : q.type.equals("talk") ? "" : Js.str(Math.min(Quests.progressOf(sp, q), q.count)) + "/" + q.count;
                rows.add(new VanillaQuestPanel.Row(VanillaQuestPanel.Kind.OTHER, VanillaQuestPanel.fit(BedrockText.toJava(q.title), VanillaQuestPanel.otherWidth()), 0, 0, prog));
            }
            if (others.size() > 2) rows.add(VanillaQuestPanel.Row.of(VanillaQuestPanel.Kind.MORE, "외 " + (others.size() - 2) + "개 · 퀘스트 목록"));
        }
        // 2026-12-27 길라잡이 (뉴비 단계 — 맨 아래 줄 · 늘 보이게 자리를 남김): 「길라잡이 · 단계 이름」 · 오른쪽 n/21 또는 「받기!」
        String[] pf = Pathfinder.panel(sp);
        if (pf != null) {
            int max0 = VanillaQuestPanel.slots();
            while (!rows.isEmpty() && rows.size() > max0 - 2) rows.remove(rows.size() - 1);
            if (rows.isEmpty()) head = "길라잡이";
            else rows.add(VanillaQuestPanel.Row.of(VanillaQuestPanel.Kind.GAP, ""));
            rows.add(new VanillaQuestPanel.Row(VanillaQuestPanel.Kind.OTHER, VanillaQuestPanel.fit(pf[0], VanillaQuestPanel.otherWidth()), 0, 0, pf[1]));
        }
        // 2026-12-24 처음 안내 (Guide — 장비 · 장신구 · 아티팩트): 맨 위에 「튜토리얼 n/3 · 이름」 · 어디서 · 무엇을 (판 머리도 「튜토리얼」)
        List<String> guide = Guide.panel(sp);
        if (!guide.isEmpty()) {
            List<VanillaQuestPanel.Row> gr = new ArrayList<>();
            gr.add(VanillaQuestPanel.Row.of(VanillaQuestPanel.Kind.TITLE, VanillaQuestPanel.fit(guide.get(0), tw)));
            gr.add(VanillaQuestPanel.Row.of(VanillaQuestPanel.Kind.OBJ, VanillaQuestPanel.fit(guide.get(1), aw)));
            gr.add(VanillaQuestPanel.Row.of(VanillaQuestPanel.Kind.OBJ2, VanillaQuestPanel.fit(guide.get(2), aw)));
            // 2026-12-28 튜토리얼 낚시 · 채집: 가장 가까운 항구 어부 · 채집 지점 쪽 화살표 · 거리 (퀘스트 길 안내 줄과 같은 그림)
            net.minecraft.world.phys.Vec3 to = Guide.navTarget(sp);
            if (to != null) {
                double d = Math.hypot(to.x - sp.getX(), to.z - sp.getZ());
                if (d < 4) gr.add(VanillaQuestPanel.Row.of(VanillaQuestPanel.Kind.HERE, "도착"));
                else gr.add(new VanillaQuestPanel.Row(VanillaQuestPanel.Kind.NAV, Guide.distText(d), Guide.dirTo(sp, to), 0, ""));
            }
            if (top != null) {
                gr.add(VanillaQuestPanel.Row.of(VanillaQuestPanel.Kind.GAP, ""));
                gr.add(new VanillaQuestPanel.Row(VanillaQuestPanel.Kind.OTHER, VanillaQuestPanel.fit(BedrockText.toJava(top.title), VanillaQuestPanel.otherWidth()), 0, 0, ""));
            }
            rows = gr;
            head = "튜토리얼";
            tag = "";
            main = false;
        }
        int max = VanillaQuestPanel.slots();
        while (rows.size() > max) rows.remove(rows.size() - 1);
        if (rows.isEmpty()) return null;
        return new VanillaQuestPanel.Model(main, head, tag, rows);
    }

    /** 시험 (모드 없는 클라이언트 시험 VanillaProbe): 다음 메인 이야기를 받음 — 오른쪽 판이 뜨게 */
    public static boolean probeStart(ServerPlayer sp) {
        Quest nx = Quests.nextMain(sp);
        if (nx == null) return false;
        Quests.accept(sp, nx);
        mmorpg.fabric.nav.Nav.refreshNav(sp);
        return true;
    }
}
