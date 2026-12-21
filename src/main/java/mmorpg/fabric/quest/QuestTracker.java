package mmorpg.fabric.quest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import mmorpg.core.Js;
import mmorpg.fabric.BedrockText;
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
 * 퀘스트 판 — 지금 할 일 (메인 이야기면 장 이름) · 퀘스트 이름 · 목표 (진행) · 다 채웠으면 "→ 누구에게 보고" · 그 밖의 진행 중 퀘스트 둘. 점수 숫자는 숨김 (빈 숫자 서식).
 * 1초마다 줄이 바뀐 것만 보냄 · 연출 중 · 퀘스트가 없으면 치움. 서버 점수판에는 넣지 않음 (패킷만 — 다른 사람과 섞이지 않게).
 */
public final class QuestTracker {
    private QuestTracker() {}

    static final String NAME = "rpg_quest";
    static final int MAX_LINES = 9;

    /** 사람마다 보낸 줄 (null = 판 없음) */
    private static final Map<UUID, List<String>> SENT = new HashMap<>();

    /** 시험용: 지금 판의 줄 (없으면 null) */
    public static List<String> lines(ServerPlayer sp) {
        return SENT.get(sp.getUUID());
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

    static void update(ServerPlayer sp) {
        boolean show = mmorpg.fabric.vanilla.VanillaClients.isVanilla(sp) && !mmorpg.fabric.vanilla.Cutscene.watching(sp);
        List<String> want = show ? build(sp) : null;
        if (want != null && want.isEmpty()) want = null;
        List<String> had = SENT.get(sp.getUUID());
        if (want == null) {
            if (had != null) {
                sp.connection.send(new ClientboundSetObjectivePacket(objective(sp), ClientboundSetObjectivePacket.METHOD_REMOVE));
                SENT.remove(sp.getUUID());
            }
            return;
        }
        Objective obj = objective(sp);
        if (had == null) {
            sp.connection.send(new ClientboundSetObjectivePacket(obj, ClientboundSetObjectivePacket.METHOD_ADD));
            sp.connection.send(new ClientboundSetDisplayObjectivePacket(DisplaySlot.SIDEBAR, obj));
            had = List.of();
        }
        for (int i = 0; i < want.size(); i++) {
            if (i < had.size() && had.get(i).equals(want.get(i))) continue;
            sp.connection.send(new ClientboundSetScorePacket("l" + i, NAME, MAX_LINES - i, Optional.of(Component.literal(BedrockText.toJava(want.get(i)))),
                    Optional.of(BlankFormat.INSTANCE)));
        }
        for (int i = want.size(); i < had.size(); i++) sp.connection.send(new ClientboundResetScorePacket("l" + i, NAME));
        SENT.put(sp.getUUID(), List.copyOf(want));
    }

    static Objective objective(ServerPlayer sp) {
        return new Objective(sp.level().getServer().getScoreboard(), NAME, ObjectiveCriteria.DUMMY, Component.literal(BedrockText.toJava("§6§l◆ 퀘스트 ◆")),
                ObjectiveCriteria.RenderType.INTEGER, false, BlankFormat.INSTANCE);
    }

    /** 판의 줄 (위에서 아래로 — 없으면 빈 목록) */
    static List<String> build(ServerPlayer sp) {
        List<String> out = new ArrayList<>();
        Quests.NavGoal g = Quests.navGoal(sp);
        Quest top = g == null ? null : g.q();
        if (top != null) {
            String ch = StoryQuests.chapterOf(top.id);
            if (!ch.isEmpty()) out.add("§6" + StoryQuests.chapterName(ch));
            else if (top.main) out.add("§6메인 퀘스트");
            out.add("§f§l" + cut(top.title, 16));
            boolean ready = !top.type.equals("talk") && Quests.isReady(sp, top);
            if (ready) {
                String to = Quests.reportTo(top);
                String who = Quests.npcNameByKey(to);
                if (who.isEmpty()) who = MainQuests.mainNpcCall(to);
                if (who.isEmpty()) who = Quests.giverName(top);
                out.add("§a✔ 목표 달성!");
                out.add("§e→ " + cut(who, 10) + "§f에게 보고");
            } else if ("offer".equals(g.why())) {
                String who = Quests.npcNameByKey(g.npc());
                if (who.isEmpty()) who = MainQuests.mainNpcCall(g.npc());
                out.add("§e→ " + cut(who.isEmpty() ? "NPC" : who, 10) + "§f에게 말 걸기");
            } else {
                Double n = top.type.equals("talk") ? null : Quests.progressOf(sp, top);
                out.add("§7· §f" + cut(BedrockText.toJava(QuestText.objectiveText(top, n)).replaceAll("§.", ""), 20));
                if (g.lv() > 0 && "level".equals(g.why())) out.add("§7· 레벨 " + g.lv() + " 까지");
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
            if (!out.isEmpty()) out.add("§r ");
            for (int i = 0; i < Math.min(2, others.size()); i++) {
                Quest q = others.get(i);
                boolean ready = !q.type.equals("talk") && Quests.isReady(sp, q);
                String prog = ready ? " §a✔" : q.type.equals("talk") ? "" : " §8" + Js.str(Math.min(Quests.progressOf(sp, q), q.count)) + "/" + q.count;
                out.add("§7· " + cut(q.title, 13) + prog);
            }
            if (others.size() > 2) out.add("§8 외 " + (others.size() - 2) + "개 §7(퀘스트 목록)");
        }
        while (out.size() > MAX_LINES) out.remove(out.size() - 1);
        return out;
    }

    /** 시험 (모드 없는 클라이언트 시험 VanillaProbe): 다음 메인 이야기를 받음 — 길 안내 막대 · 알림판이 뜨게 */
    public static boolean probeStart(ServerPlayer sp) {
        Quest nx = Quests.nextMain(sp);
        if (nx == null) return false;
        Quests.accept(sp, nx);
        mmorpg.fabric.nav.Nav.refreshNav(sp);
        return true;
    }

    /** 글자를 n 자로 (넘으면 …) */
    static String cut(String s, int n) {
        if (s == null) return "";
        String plain = s.replaceAll("§.", "");
        if (plain.length() <= n) return s;
        return plain.substring(0, n - 1) + "…";
    }
}
