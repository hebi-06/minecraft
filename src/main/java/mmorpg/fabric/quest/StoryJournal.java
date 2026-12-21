package mmorpg.fabric.quest;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Js;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.ui.DialogForm;
import mmorpg.fabric.ui.Forms;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2026-12-22 이야기 일지 (사용자 피드백 "스토리 UI 없음" · 카드 "이야기 일지 창"): 메인 이야기의 장마다 지나온 단계 (✔) · 지금 단계 (▶ 목표) · 남은 수, 지난
 * 단계의 대사 다시 읽기 (받을 때 대사 → 마친 때 대사 — 말한 사람 얼굴과 함께, 앞 장들은 대화창 안에서 바로 넘김). 아직 닿지 않은 장 · 단계는 이름도 보이지 않음.
 * 퀘스트 목록 (/quest) 의 「이야기 일지」 · /journal 로 염.
 */
public final class StoryJournal {
    private StoryJournal() {}

    /** 장 하나 (서장 ~ 4장 StoryQuests · 5 ~ 7장 나라 의뢰 틀) */
    record Chap(String id, String name, List<Quest> steps) {}

    /** 장 하나의 이 사람 상태 */
    enum State {
        DONE, NOW, LOCKED
    }

    /** 이야기 장 모두 (이야기 차례) */
    static List<Chap> chapters() {
        List<Chap> out = new ArrayList<>();
        for (StoryQuests.Chapter c : StoryQuests.CHAPTERS) {
            List<Quest> qs = new ArrayList<>();
            for (String id : StoryQuests.chapterIds(c.id())) {
                Quest q = Quests.getQuest(id);
                if (q != null) qs.add(q);
            }
            if (!qs.isEmpty()) out.add(new Chap(c.id(), c.name(), qs));
        }
        List<Quest> later = Quests.storyNationChain();
        for (SideQuests.Nation n : SideQuests.NATIONS) {
            if (!SideQuests.isStory(n)) continue;
            List<Quest> qs = new ArrayList<>();
            for (Quest q : later) if (n.equals(SideQuests.nationOfQuest(q.id))) qs.add(q);
            if (!qs.isEmpty()) out.add(new Chap(n.id(), n.name(), qs));
        }
        return out;
    }

    static boolean done(ServerPlayer sp, Quest q) {
        return Quests.statusOf(sp, q).equals("done");
    }

    static State state(ServerPlayer sp, Chap c) {
        boolean all = true;
        boolean any = false;
        for (Quest q : c.steps()) {
            String s = Quests.statusOf(sp, q);
            if (!s.equals("done")) all = false;
            if (!s.equals("locked")) any = true;
        }
        if (all) return State.DONE;
        Quest nx = Quests.nextMain(sp);
        if (nx != null && c.steps().contains(nx)) return State.NOW;
        return any ? State.NOW : State.LOCKED;
    }

    /** 지금 단계 한 줄 묶음 (장 · 단계 이름 · 목표 — 다 마쳤으면 한 줄) */
    static List<String> nowLines(ServerPlayer sp) {
        List<String> out = new ArrayList<>();
        Quest nx = Quests.nextMain(sp);
        if (nx == null) {
            out.add("§a지금까지의 이야기를 모두 마쳤습니다.");
            out.add("§7다음 이야기를 기다려 주세요.");
            return out;
        }
        Chap c = chapterOf(nx);
        if (c != null) out.add("§6" + c.name());
        out.add("§e▶ §f§l" + nx.title);
        out.add("§7" + objective(sp, nx));
        return out;
    }

    /** 단계의 지금 할 일 (받기 전이면 누구에게 · 레벨이 모자라면 레벨) */
    static String objective(ServerPlayer sp, Quest q) {
        String s = Quests.statusOf(sp, q);
        if (s.equals("ready")) return "목표 달성! " + reporter(q) + "에게 보고";
        if (s.equals("active")) return strip(Quests.objectiveOf(sp, q));
        if (s.equals("locked") && Quests.lockReason(sp, q).equals("level")) {
            return "레벨 " + q.minLevel + "에 오르면 " + QuestText.giverName(q) + "에게 §8(지금 " + Js.str(Quests.questLevel(sp)) + ")";
        }
        return QuestText.giverName(q) + "에게 말 걸기";
    }

    static Chap chapterOf(Quest q) {
        for (Chap c : chapters()) if (c.steps().contains(q)) return c;
        return null;
    }

    /** 마친 대사를 하는 사람 (보고받는 NPC — 없으면 준 사람) */
    static String reporter(Quest q) {
        String to = Quests.reportTo(q);
        String who = Quests.npcNameByKey(to);
        if (who.isEmpty()) who = MainQuests.mainNpcCall(to);
        return who.isEmpty() ? QuestText.giverName(q) : who;
    }

    static String strip(String s) {
        return mmorpg.fabric.BedrockText.toJava(s == null ? "" : s).replaceAll("§.", "");
    }

    // ------------------------------------------------------------ 창

    /** /journal · 퀘스트 목록의 「이야기 일지」 (창이 열려 있으면 무시) */
    public static void open(ServerPlayer sp) {
        if (Forms.isOpen(sp)) return;
        root(sp, null, 0);
    }

    /** 일지 첫 장 (back = 아래 단추로 돌아갈 곳 — null 이면 「닫기」. Esc 는 그냥 닫힘) */
    public static void root(ServerPlayer sp, Runnable back, int guard) {
        if (sp.isRemoved() || guard > 60) return;
        List<Chap> shown = new ArrayList<>();
        List<State> states = new ArrayList<>();
        int locked = 0;
        for (Chap c : chapters()) {
            State st = state(sp, c);
            if (st == State.LOCKED) locked++;
            else {
                shown.add(c);
                states.add(st);
            }
        }
        StringBuilder text = new StringBuilder("§7지금 이야기\n");
        text.append(String.join("\n", nowLines(sp)));
        if (locked > 0) text.append("\n\n§8아직 닿지 않은 장 ").append(locked).append("개");
        DialogForm form = new DialogForm("§6§l이야기 일지", text.toString());
        for (int i = 0; i < shown.size(); i++) {
            boolean fin = states.get(i) == State.DONE;
            form.choice((fin ? "§a✔ §f" : "§e▶ §f§l") + shown.get(i).name() + (fin ? "" : " §r§7(지금)"), fin ? DialogForm.OK : DialogForm.ACTIVE);
        }
        if (back != null) form.choice("§7◀ 퀘스트 목록", DialogForm.BYE); // 닫기는 창 아래 단추 (Esc)
        form.show(sp, sel -> {
            if (sel < 0) return;
            if (sel >= shown.size()) {
                if (back != null) back.run();
                return;
            }
            SkillFx.playFor(sp, "item.book.page_turn", 1.0, 0.8);
            chapter(sp, shown.get(sel), () -> root(sp, back, guard + 1), guard + 1);
        });
    }

    /** 장 하나: 지나온 단계 ✔ · 지금 단계 ▶ (목표) · 남은 수 + 다시 읽기 */
    static void chapter(ServerPlayer sp, Chap c, Runnable back, int guard) {
        if (sp.isRemoved() || guard > 60) return;
        List<String> lines = new ArrayList<>();
        List<Quest> past = new ArrayList<>();
        int left = 0;
        boolean cur = false;
        for (Quest q : c.steps()) {
            if (cur) {
                left++;
                continue;
            }
            if (done(sp, q)) {
                lines.add("§a✔ §f" + q.title);
                past.add(q);
            } else {
                lines.add("§e▶ §f§l" + q.title);
                lines.add("   §7" + objective(sp, q));
                cur = true;
            }
        }
        if (left > 0) lines.add("§8… 남은 이야기 " + left + "개");
        if (!past.isEmpty()) lines.add("\n§7지나온 단계를 누르면 그때의 대화를 다시 읽습니다.");
        DialogForm form = new DialogForm("§6" + c.name(), String.join("\n", lines));
        List<Quest> picks = new ArrayList<>();
        for (Quest q : past) {
            if (q.offer.isBlank() && q.done.isBlank()) continue;
            picks.add(q);
            form.choice("§f다시 읽기 §7· §f" + q.title, DialogForm.NEXT);
        }
        form.choice("§7◀ 일지 목록", DialogForm.BYE);
        form.show(sp, sel -> {
            if (sel < 0) return;
            if (sel >= picks.size()) {
                back.run();
                return;
            }
            SkillFx.playFor(sp, "item.book.page_turn", 1.0, 1.0);
            reread(sp, picks.get(sel), () -> chapter(sp, c, back, guard + 1));
        });
    }

    /** 지난 단계 다시 읽기: 받을 때 대사 (준 사람) → 마친 때 대사 (보고받은 사람) → 장으로. 중간에 닫으면 일지도 닫힘 */
    static void reread(ServerPlayer sp, Quest q, Runnable back) {
        String giver = QuestText.giverName(q);
        String to = reporter(q);
        Runnable doneText = () -> {
            if (q.done.isBlank()) {
                back.run();
                return;
            }
            DialogForm.showPages(sp, to, q.done, "", last -> {
                if (last == null) return;
                new DialogForm(to, last).choice("§7◀ 장으로", DialogForm.BYE).show(sp, s -> {
                    if (s >= 0) back.run();
                });
            });
        };
        if (q.offer.isBlank()) {
            doneText.run();
            return;
        }
        DialogForm.showPages(sp, giver, q.offer, "", last -> {
            if (last == null) return;
            new DialogForm(giver, last).choice(q.done.isBlank() ? "§7◀ 장으로" : "§f다음 ▶ §7(마친 때)", DialogForm.NEXT).show(sp, s -> {
                if (s >= 0) doneText.run();
            });
        });
    }

}
