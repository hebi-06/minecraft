package mmorpg.fabric.quest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import mmorpg.core.Js;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.fabric.Notify;
import mmorpg.fabric.npc.NpcData;
import mmorpg.fabric.rune.RuneSmith;
import mmorpg.fabric.shop.Store;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.smith.Smith;
import mmorpg.fabric.ui.DialogForm;
import mmorpg.fabric.ui.Forms;
import mmorpg.fabric.ui.Icon;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * NPC 대화 (quest.js talkTo · talkLoop · offerFlow · progressFlow · waitFlow · chooseFlow · choosePath · confirmAbandon · turnInFlow · fullBag · mainGreeting):
 * 인사말 (여러 장) → 퀘스트 선택지 (한 장에 TALK_PAGE 개, 넘치면 "다른 퀘스트 보기") + 상점 · 대장장이 · 룬술사 · 안녕.
 * 애드온의 await 고리는 받을 일 (콜백) 되부름으로: 창을 닫아도 애드온처럼 흐름이 이어짐 (예: 진행 중 창을 닫으면 대화창으로 돌아옴),
 * 흐름이 끝나면 done (null 이면 없음).
 */
public final class QuestTalk {
    private QuestTalk() {}

    private static final Rules R = Rules.get();
    private static final Obj TYPES = R.obj("TYPES");
    /** NPC 대화창 한 장에 보이는 퀘스트 수 */
    static final int TALK_PAGE = 3;
    private static final Map<String, Integer> KIND_ORDER = Map.ofEntries(Map.entry("deliver", 0), Map.entry("turnin", 0), Map.entry("offer", 1), Map.entry("progress", 2),
            Map.entry("wait", 2), Map.entry("more", 3), Map.entry("smith", 4), Map.entry("enhance", 4), Map.entry("craft", 4), Map.entry("artifact", 4), Map.entry("salvage", 4), Map.entry("reroll", 4), Map.entry("shop", 4), Map.entry("armor", 4),
            Map.entry("runesmith", 4), Map.entry("job", 4), Map.entry("jobup", 4), Map.entry("bye", 5));
    /** 대화창의 일거리 칸 (퀘스트가 아닌 것 — 0.27.0 직업 교관 job) */
    private static final Set<String> SERVICE = Set.of("shop", "armor", "smith", "enhance", "craft", "artifact", "salvage", "reroll", "runesmith", "job", "jobup", "bye");

    /** 대화창 선택지 하나 (kind: deliver · turnin · offer · progress · wait · more · 일거리) */
    record Option(String kind, Quest q, String text, Icon icon) {}

    private static String status(ServerPlayer sp, Quest q) {
        return Quests.statusOf(sp, q);
    }

    /** 이 NPC 와의 대화 선택지 (순서: 보고 · 전달 → 메인 → 왕실 · 전설 → 만든 퀘스트 → 반복 의뢰 → 일거리) */
    static List<Option> dialogOptions(ServerPlayer sp, String key, int lv, boolean smith, boolean runesmith) {
        List<Option> opts = new ArrayList<>();
        // 2026-12-28 주는 NPC 와 찾아갈 NPC 가 같은 이야기 퀘스트 (튜토리얼 「대장간 찾아가기」 — 군나르가 주고 군나르에게 감, 멀리서 저절로 받음) 도 완료 보고
        // (사용자 "대장장이한테 말거는 퀘스트 안깨짐" — 예전에는 주는 NPC 가 같으면 빼서 「진행 중」 만 보였음)
        for (Quest q : Quests.talkTargetsOf(key)) {
            Quest.Entry e = Quests.stateOf(sp).get(q.id);
            if (e == null || !e.active()) continue;
            boolean own = q.giver.equals(key);
            opts.add(new Option("deliver", q, QuestText.titleOf(q, "§a") + (own ? " §7(완료 보고)" : " §7(전달)"), DialogForm.READY));
        }
        // 2026-12-21 이 NPC 에게 보고하는 퀘스트 (주는 NPC 가 아닌 — turnTo)
        for (Quest q : Quests.turnTosOf(key)) {
            if (status(sp, q).equals("ready")) opts.add(new Option("turnin", q, QuestText.titleOf(q, "§a") + " §7(완료 보고)", DialogForm.READY));
        }
        for (Quest q : Quests.questsOf(key)) {
            String s = status(sp, q);
            if (s.equals("ready") && !Quests.reportTo(q).equals(key)) opts.add(new Option("progress", q, QuestText.titleOf(q, "§f") + " §7(진행 중)", DialogForm.ACTIVE));
            else if (s.equals("ready")) opts.add(new Option("turnin", q, QuestText.titleOf(q, "§a") + " §7(완료 보고)", DialogForm.READY));
            else if (s.equals("available")) opts.add(new Option("offer", q, QuestText.titleOf(q, "§e"), DialogForm.NEW));
            else if (s.equals("active") && !(q.type.equals("talk") && q.target.equals(key))) opts.add(new Option("progress", q, QuestText.titleOf(q, "§f") + " §7(진행 중)", DialogForm.ACTIVE));
            // 메인 · 왕실 · 전설 · 나라 의뢰: 레벨만 모자란 다음 이야기는 필요한 레벨과 함께 보여 줌
            else if (s.equals("locked") && (q.main || q.side.equals("royal") || q.side.equals("legend") || q.side.equals(SideQuests.NATION))
                    && Quests.lockReason(sp, q).equals("level")) {
                opts.add(new Option("wait", q, QuestText.titleOf(q, "§7") + " §8(레벨 " + q.minLevel + ")", Icon.of(Quest.TYPES.get("level").icon())));
            }
        }
        if (smith) opts.add(new Option("enhance", null, "§6무기 강화 §7(+1 부터 끝없이)", Icon.of("textures/items/nether_star")));
        if (smith) opts.add(new Option("smith", null, "§6무기 레벨 올리기 §7(영웅 · 초월)", Icon.of("textures/items/iron_ingot")));
        // 0.36.0 제작 창 바로 가기 (보스 무기 — 창 안에서도 레벨 올리기 창과 오감)
        if (smith) opts.add(new Option("craft", null, "§6보스 무기 제작 §7(영웅 · 초월 · 고귀)", Icon.of("textures/items/iron_sword")));
        // 0.37.0 아티팩트 제작 바로 가기 (제작 창의 아티팩트 쪽)
        if (smith && Smith.artifactPageIndex() >= 0) {
            opts.add(new Option("artifact", null, "§d장신구 제작 §7(반지 · 목걸이 · 귀걸이 · 팔찌)", Icon.item(mmorpg.core.Artifacts.id("ring", "hero"))));
        }
        // 2026-12-11 장비 분해 바로 가기 (제작 창의 장비 분해 쪽 — 안 쓰는 갑옷 · 장비 큐브를 골드로)
        if (smith && Smith.salvagePageIndex() >= 0) opts.add(new Option("salvage", null, "§6장비 분해 §7(갑옷 · 큐브 → 골드)", Icon.item(mmorpg.fabric.economy.EconomyItems.GOLD_COIN)));
        // 2027-01-01 부옵션 다시 뽑기 (맹세의 금실을 가진 사람에게만 — 창은 무기 강화 창의 칸으로도)
        if (smith && mmorpg.fabric.gear.SubReroll.enabled() && mmorpg.fabric.ui.Inv.count(sp, mmorpg.fabric.gear.SubReroll.mat()) > 0) {
            opts.add(new Option("reroll", null, "§6부옵션 다시 뽑기 §7(맹세의 금실)", Icon.item(mmorpg.fabric.gear.SubReroll.mat())));
        }
        if (lv >= 0) opts.add(new Option("shop", null, "§b무기 상점 보기", DialogForm.SHOP));
        if (lv >= 0) opts.add(new Option("armor", null, "§b갑옷 상점 보기", Icon.of("textures/items/iron_chestplate")));
        if (runesmith) opts.add(new Option("runesmith", null, "§d룬 갈기 · 돌파 · 뽑기권", Icon.of(R.obj("RUNE_SMITH").str("shardIcon"))));
        opts.add(new Option("bye", null, "§7대화 끝내기", DialogForm.BYE));
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < opts.size(); i++) idx.add(i);
        idx.sort(Comparator.<Integer>comparingInt(i -> first(opts.get(i))).thenComparingInt(i -> group(opts.get(i)))
                .thenComparingInt(i -> KIND_ORDER.getOrDefault(opts.get(i).kind(), 9)).thenComparingInt(i -> i));
        List<Option> out = new ArrayList<>();
        for (int i : idx) out.add(opts.get(i));
        return out;
    }

    private static int first(Option o) {
        return o.kind().equals("deliver") || o.kind().equals("turnin") ? 0 : 1;
    }

    private static int group(Option o) {
        Quest q = o.q();
        if (q == null) return 9;
        if (q.main) return 0;
        if (q.side.equals("royal") || q.side.equals("legend") || q.side.equals(SideQuests.NATION)) return 1;
        return q.side.equals("repeat") ? 3 : 2;
    }

    /** 보고 · 전달하거나 받을 퀘스트가 남았는지 (완료 보고 뒤 대화를 이어 갈지) */
    static boolean hasMoreToDo(ServerPlayer sp, String key) {
        for (Option o : dialogOptions(sp, key, -1, false, false)) {
            if (o.kind().equals("deliver") || o.kind().equals("turnin") || o.kind().equals("offer")) return true;
        }
        return false;
    }

    /** NPC 를 누름 (창이 열려 있으면 무시 — chestui.js withFormLock) */
    public static void talkTo(ServerPlayer sp, Entity npc) {
        if (Forms.isOpen(sp)) return;
        talkLoop(sp, npc, null);
    }

    /** 대화 하나의 흐름 상태 (애드온 talkLoop 의 지역 변수) */
    private static final class Talk {
        final ServerPlayer sp;
        final Entity npc;
        final String key;
        final String name;
        final Runnable done;
        boolean first = true;
        int page;
        int guard;

        Talk(ServerPlayer sp, Entity npc, Runnable done) {
            this.sp = sp;
            this.npc = npc;
            this.key = NpcData.key(npc, true);
            this.name = NpcData.name(npc);
            this.done = done;
        }

        void end() {
            if (done != null) done.run();
        }
    }

    /** NPC 대화 (창 흐름 — 편집 창의 "대화 미리보기" 도). 끝나면 done (null 이면 없음) */
    public static void talkLoop(ServerPlayer sp, Entity npc, Runnable done) {
        step(new Talk(sp, npc, done));
    }

    private static void step(Talk t) {
        if (t.guard++ >= 50) {
            t.end();
            return;
        }
        ServerPlayer sp = t.sp;
        if (t.npc.isRemoved() || !t.npc.isAlive() || sp.isRemoved()) {
            t.end();
            return;
        }
        int lv = NpcData.shopLevel(t.npc);
        boolean smith = NpcData.isSmith(t.npc);
        boolean runesmith = NpcData.isRunesmith(t.npc);
        String greet = NpcData.greeting(t.npc);
        if (greet.isEmpty()) greet = mainGreeting(sp, t.key);
        List<Option> all = dialogOptions(sp, t.key, lv, smith, runesmith);
        // 0.27.0 직업 교관: "직업 고르기 · 바꾸기" (대화 끝내기 바로 앞)
        boolean job = NpcData.isJobTrainer(t.npc);
        if (job) {
            int bye = all.size();
            for (int i = 0; i < all.size(); i++) if (all.get(i).kind().equals("bye")) bye = i;
            all.add(bye, new Option("job", null, mmorpg.fabric.job.JobTrainer.optionText(sp), mmorpg.fabric.ui.Icon.of("textures/items/book_enchanted")));
            // 0.31.0 직업 스킬 강화 (직업이 있을 때 — 직업 바꾸기 다음)
            String up = mmorpg.fabric.job.JobTrainer.upOptionText(sp);
            if (up != null) all.add(bye + 1, new Option("jobup", null, up, mmorpg.fabric.ui.Icon.item(mmorpg.fabric.ui.UiIcons.of("breakstar"))));
        }
        List<Option> questOpts = new ArrayList<>();
        for (Option o : all) if (!SERVICE.contains(o.kind())) questOpts.add(o);
        boolean hasQuest = !questOpts.isEmpty();
        // 휴대폰 화면 높이에 맞게 퀘스트는 한 장에 TALK_PAGE 개까지, 넘치면 "다른 퀘스트" 버튼
        int pages = Math.max(1, (questOpts.size() + TALK_PAGE - 1) / TALK_PAGE);
        t.page = t.page % pages;
        List<Option> opts = new ArrayList<>(questOpts.subList(t.page * TALK_PAGE, Math.min(questOpts.size(), t.page * TALK_PAGE + TALK_PAGE)));
        if (pages > 1) opts.add(new Option("more", null, "§f다른 퀘스트 보기 §7(" + (t.page + 1) + "/" + pages + ")", DialogForm.NEXT));
        for (Option o : all) if (SERVICE.contains(o.kind())) opts.add(o);
        // 인사말도 퀘스트도 없는 상점 · 대장장이 · 룬술사 NPC 는 바로 그 창을 엶 (둘 이상이면 대화창에서 고름)
        int services = (lv >= 0 ? 1 : 0) + (smith ? 1 : 0) + (runesmith ? 1 : 0) + (job ? 1 : 0);
        if (t.first && greet.isEmpty() && !hasQuest && services == 1) {
            if (smith) Smith.smithLoop(sp, t.npc, "enhance", t.done); // 대장장이는 강화 창부터
            else if (runesmith) RuneSmith.runesmithLoop(sp, t.npc, "grind", t.done);
            else if (job) mmorpg.fabric.job.JobTrainer.open(sp, t.done); // 0.27.0 직업 교관: 전직 창부터
            else Store.storeLoop(sp, t.npc, lv, "weapons", t.done);
            return;
        }
        String fallback = smith ? "무기를 벼려 주지. 강화석이나 별철 광석은 챙겨 왔나?"
                : runesmith ? "룬은 돌고 도는 법이지. 쓰지 않는 룬이 있으면 가져오게."
                : job ? "길을 정할 때가 되었군. 손에 맞는 무기를 따라 직업을 고르게."
                : lv >= 0 ? "어서 오게. 좋은 무기와 갑옷이 많다네." : "안녕하신가, 모험가.";
        if (t.first) {
            t.first = false;
            DialogForm.showPages(sp, t.name, greet, fallback, text -> {
                if (text == null) t.end();
                else choose(t, text, opts, lv);
            });
        } else choose(t, QuestText.lastPage(greet, fallback), opts, lv);
    }

    private static void choose(Talk t, String text, List<Option> opts, int lv) {
        ServerPlayer sp = t.sp;
        DialogForm form = new DialogForm(t.name, text);
        for (Option o : opts) form.choice(o.text(), o.icon());
        form.show(sp, sel -> {
            Option o = sel >= 0 && sel < opts.size() ? opts.get(sel) : null;
            if (o == null || o.kind().equals("bye")) {
                t.end();
                return;
            }
            Quest q = o.q();
            switch (o.kind()) {
                case "more" -> {
                    t.page++;
                    step(t);
                }
                case "shop", "armor" -> Store.storeLoop(sp, t.npc, lv, o.kind().equals("armor") ? "armor" : "weapons", t.done);
                case "smith", "enhance", "craft", "artifact", "salvage", "reroll" -> Smith.smithLoop(sp, t.npc, o.kind(), t.done);
                case "runesmith" -> RuneSmith.runesmithLoop(sp, t.npc, "grind", t.done);
                case "job" -> mmorpg.fabric.job.JobTrainer.open(sp, t.done); // 0.27.0 전직 · 직업 바꾸기 창
                case "jobup" -> mmorpg.fabric.job.JobUpgrades.open(sp, t.done); // 0.31.0 직업 스킬 강화 창
                // 받자마자 끝낼 수 있으면 (전리품을 이미 모아 온 반복 의뢰 등) 대화를 이어 가 바로 보고
                case "offer" -> offerFlow(sp, t.name, q, ok -> {
                    if (!ok || status(sp, q).equals("ready")) step(t);
                    else t.end();
                });
                case "progress" -> progressFlow(sp, t.name, q, () -> step(t));
                case "wait" -> waitFlow(sp, t.name, t.key, q, () -> step(t));
                // 완료 보고 · 전달: 이 NPC 에게 이어서 할 일 (다음 이야기 등) 이 있으면 대화를 이어 감
                default -> turnInFlow(sp, t.name, q, ok -> {
                    if (ok && !t.npc.isRemoved() && !sp.isRemoved() && hasMoreToDo(sp, t.key)) step(t);
                    else t.end();
                });
            }
        });
    }

    /** 퀘스트 제안. 수락하면 true */
    static void offerFlow(ServerPlayer sp, String name, Quest q, Consumer<Boolean> then) {
        if (q.type.equals("choose")) {
            chooseFlow(sp, name, q, then);
            return;
        }
        DialogForm.showPages(sp, name, q.offer, "부탁이 하나 있네.", text -> {
            if (text == null) {
                then.accept(false);
                return;
            }
            String body = text + "\n\n§e§l" + q.title + "§r\n§7목표: §f" + QuestText.objectiveText(q) + "\n§7보상: §f" + QuestText.rewardText(q, QuestRewards.rewardFor(sp, q));
            new DialogForm(name, body).choice("§a수락하기", DialogForm.OK).choice("§7다음에 할게요", DialogForm.BYE).show(sp, sel -> {
                if (sel != 0 || !status(sp, q).equals("available")) {
                    then.accept(false);
                    return;
                }
                Quests.accept(sp, q);
                then.accept(true);
            });
        });
    }

    static void progressFlow(ServerPlayer sp, String name, Quest q, Runnable then) {
        List<String> extra = new ArrayList<>();
        if (q.type.equals("trial")) {
            List<String> left = QuestText.trialBossesLeft(q, Quests.trialCounts(sp, q));
            if (!left.isEmpty() && left.size() <= 8) extra.add("§7남은 보스: §f" + String.join(", ", left));
        }
        if (q.type.equals("try")) {
            Quest.Entry e = Quests.stateOf(sp).get(q.id);
            List<String> tried = e != null && e.t != null ? e.t : List.of();
            List<String> left = new ArrayList<>();
            for (String t : MainQuests.TRIAL_ORDER) if (!tried.contains(t)) left.add(MainQuests.trialName(t));
            if (!left.isEmpty()) extra.add("§7남은 무기: §f" + String.join(", ", left));
        }
        if (q.type.equals("boss")) extra.add("§7보스 제단을 눌러 불러냅니다");
        String body = QuestText.lastPage(q.progress, "아직 끝나지 않은 모양이군.") + "\n\n§e§l" + q.title + "§r\n§7목표: §f" + Quests.objectiveOf(sp, q)
                + (extra.isEmpty() ? "" : "\n" + String.join("\n", extra));
        new DialogForm(name, body).choice("§f알겠습니다", DialogForm.OK).choice("§c퀘스트 포기", DialogForm.BYE).show(sp, sel -> {
            if (sel == 1) confirmAbandon(sp, name, q, ok -> then.run());
            else then.run();
        });
    }

    /** 메인 · 왕실 · 전설: 레벨이 모자람 (필요한 레벨과 사냥터) */
    static void waitFlow(ServerPlayer sp, String name, String key, Quest q, Runnable then) {
        MainQuests.MainNpc def = MainQuests.mainNpcByKey(key);
        String line = (def != null ? def.waitLine() : "레벨 {lv}에 오르면 다시 오게.").replace("{lv}", String.valueOf(q.minLevel));
        double lv = Quests.questLevel(sp);
        String body = line + "\n\n§e§l" + q.title + "§r\n§7필요 레벨: §f" + q.minLevel + " §7(지금 " + Js.str(lv) + ")\n§7추천 사냥: §f" + QuestText.huntHint(lv);
        new DialogForm(name, body).choice("§f알겠습니다", DialogForm.OK).show(sp, sel -> then.run());
    }

    /**
     * 메인 퀘스트: 무기의 길 고르기. 고르면 true. 휴대폰 화면 높이 때문에 대사는 모두 앞 장으로 넘기고, 고르는 창은 물음 한 줄 + 무기 여섯 (창을 닫으면 다음에)
     */
    static void chooseFlow(ServerPlayer sp, String name, Quest q, Consumer<Boolean> then) {
        choosePages(sp, name, q, QuestText.toPages(q.offer), 0, then);
    }

    private static void choosePages(ServerPlayer sp, String name, Quest q, List<String> pages, int i, Consumer<Boolean> then) {
        if (i >= pages.size()) {
            choosePick(sp, name, q, 0, then);
            return;
        }
        new DialogForm(name, pages.get(i)).choice("§f다음", DialogForm.NEXT).show(sp, sel -> {
            if (sel != 0) then.accept(false);
            else choosePages(sp, name, q, pages, i + 1, then);
        });
    }

    /**
     * 2026-12-24 서장 「나의 직업」 (사용자 "초반 스토리 중에 무기 고르는거 있던데 그거부터 직업을 고르게 할거임"): 무기 대신 직업 (직업 교관에 나오는 1차 직업 —
     * 숨긴 직업 빼고). 고르면 그 직업 · 그 직업 무기의 0렙 일반 · 무기의 길 (전설 · 왕실 퀘스트 — 직업 무기, 홀은 완드의 길). 예전 1장 「첫 기억」 의 전직은 없앰
     * (직업이 있으면 바로 끝남). 그림은 직업 궁극기 그림 (예전 무기 그림 대신 — 사용자 "옛날에 만든 무기 텍스처 말고 다른 텍스처")
     */
    private static void choosePick(ServerPlayer sp, String name, Quest q, int guard, Consumer<Boolean> then) {
        if (guard >= 20) {
            then.accept(false);
            return;
        }
        List<mmorpg.core.Jobs.Job> jobs = pickableJobs();
        // 2026-12-24 서재의 큰 책 (사용자 "직업 선택은 해당 사진처럼 하고 싶음" — JobBook): 진짜 접속이면 책 · 시험 · 머리 없는 창은 아래 대화창
        if (JobBook.usable(sp) && JobBook.open(sp, jobs, job -> picked(sp, name, q, job, then), () -> then.accept(false))) return;
        DialogForm form = new DialogForm(name, "§l어떤 직업의 길을 걷겠나?§r\n§7창을 닫으면 다음에 고릅니다");
        for (mmorpg.core.Jobs.Job j : jobs) {
            String wt = jobWeapon(j);
            String wn = wt == null ? "" : TYPES.obj(wt).strOr("name", wt);
            form.choice("§e" + j.name() + " §7· " + wn + " · " + j.role(), jobIcon(j));
        }
        form.show(sp, sel -> {
            mmorpg.core.Jobs.Job job = sel >= 0 && sel < jobs.size() ? jobs.get(sel) : null;
            if (job == null) {
                then.accept(false);
                return;
            }
            String wt = jobWeapon(job);
            new DialogForm(name, "§e§l" + job.name() + "§r의 길을 걷겠나?\n§7무기: §f" + (wt == null ? "-" : TYPES.obj(wt).strOr("name", wt)) + "\n§7역할: §f" + job.role()
                    + (job.line() == null || job.line().isEmpty() ? "" : "\n§7" + job.line()) + "\n§c한 번 고르면 바꿀 수 없다!")
                    .choice("§a" + job.name() + "(으)로 가겠습니다", DialogForm.OK).choice("§7다시 고르기", DialogForm.NEXT).show(sp, sure -> {
                        if (sure < 0) {
                            then.accept(false);
                            return;
                        }
                        if (sure != 0) {
                            choosePick(sp, name, q, guard + 1, then);
                            return;
                        }
                        picked(sp, name, q, job, then);
                    });
        });
    }

    /** 직업을 골랐음 (책 · 대화창): 아직 받을 수 있는지 · 가방 칸 → 직업을 정함 */
    private static void picked(ServerPlayer sp, String name, Quest q, mmorpg.core.Jobs.Job job, Consumer<Boolean> then) {
        if (sp.isRemoved() || !status(sp, q).equals("available")) {
            then.accept(false);
            return;
        }
        String wt = jobWeapon(job);
        Quest.Reward rw = q.reward.copy();
        if (wt != null) rw.weapon = wt + "_l0_common";
        int missing = QuestRewards.missingSlots(sp, q, rw, true);
        if (missing > 0) {
            fullBag(sp, name, missing, () -> then.accept(false));
            return;
        }
        chooseJob(sp, name, q, job, () -> then.accept(true));
    }

    /** 고를 수 있는 직업 (직업 교관에 나오는 1차 직업 순서) */
    public static List<mmorpg.core.Jobs.Job> pickableJobs() {
        List<mmorpg.core.Jobs.Job> out = new ArrayList<>();
        for (String id : mmorpg.core.Jobs.visibleOrder()) {
            mmorpg.core.Jobs.Job j = mmorpg.core.Jobs.job(id);
            if (j != null && !j.advanced()) out.add(j);
        }
        return out;
    }

    /** 무기 종류 이름 ("sword" → "검") */
    public static String weaponName(String wt) {
        return wt == null ? "" : TYPES.obj(wt).strOr("name", wt);
    }

    /** 직업의 무기 (첫 무기 종류 — 없으면 null) */
    public static String jobWeapon(mmorpg.core.Jobs.Job j) {
        return j == null || j.weapons().isEmpty() ? null : j.weapons().get(0);
    }

    /** 직업 무기 → 무기의 길 (길 여섯에 없는 무기는 가까운 길 — 홀 · 마법책 = 완드 · 2026-12-25 망치 (팔라딘 — 전사 같은 브루저) = 도끼 · 나머지 = 칼) */
    public static String pathForJob(mmorpg.core.Jobs.Job j) {
        String wt = jobWeapon(j);
        if (wt != null && MainQuests.isPath(wt)) return wt;
        return "scepter".equals(wt) || "tome".equals(wt) ? "wand" : "hammer".equals(wt) ? "axe" : "sword";
    }

    /** 고르는 창의 직업 그림 (직업 궁극기 그림) */
    static Icon jobIcon(mmorpg.core.Jobs.Job j) {
        try {
            return mmorpg.fabric.job.JobUpgrades.skillIcon(j.skill(mmorpg.core.Jobs.SLOTS - 1));
        } catch (RuntimeException e) {
            return Icon.of("textures/items/book_enchanted");
        }
    }

    /** 직업을 정함: 시험용 무기를 돌려받고 그 직업 · 직업 무기 (0렙 일반) · 무기의 길 + 보상, 다음 단계를 바로 받음 */
    static void chooseJob(ServerPlayer sp, String name, Quest q, mmorpg.core.Jobs.Job job, Runnable then) {
        String wt = jobWeapon(job);
        mmorpg.fabric.job.JobSystem.setJob(sp, job.id());
        Quests.setPath(sp, pathForJob(job));
        QuestRewards.takeBackTrials(sp);
        Quest.Reward reward = q.reward.copy();
        if (wt != null) reward.weapon = wt + "_l0_common";
        Quests.finish(sp, q, reward);
        QuestFx.jobFx(sp, job);
        Guide.start(sp); // 2026-12-24 처음 안내 (장비 · 장신구 · 아티팩트 — 사용자 "듀토리얼 퀘스트로")
        Quest after = Quests.nextMain(sp);
        boolean take = after != null && after.giver.equals(q.giver) && status(sp, after).equals("available");
        if (take) Quests.accept(sp, after);
        Quest nx = take ? after : null;
        String doneText = "좋다. " + job.name() + "의 길이다.||직업 스킬은 지금은 잠들어 있다. 레벨이 오르고 잃은 기억을 되찾으면 하나씩 깨어난다.";
        DialogForm.showPages(sp, name, doneText, "이제 들판이다.", text -> {
            if (text == null) {
                then.run();
                return;
            }
            String next = nx != null ? "\n§6새 퀘스트: §f" + nx.title + " §7- " + QuestText.objectiveText(nx) : "";
            new DialogForm(name, text + "\n\n§6§l퀘스트 완료!§r §f" + q.title + "\n§7받은 보상: §f" + QuestText.rewardText(q, reward) + QuestRewards.rewardLevelNote(sp, reward) + next)
                    .choice("§f알겠습니다", DialogForm.OK).show(sp, sel -> then.run());
        });
    }

    /** 길을 정함: 시험용 무기를 돌려받고 고른 무기 (0렙 일반) + 보상, 스승에게 가는 퀘스트를 바로 받음 */
    static void choosePath(ServerPlayer sp, String name, Quest q, String type, Runnable then) {
        Quests.setPath(sp, type);
        QuestRewards.takeBackTrials(sp);
        Quest.Reward reward = q.reward.copy();
        reward.weapon = type + "_l0_common";
        Quests.finish(sp, q, reward);
        QuestFx.pathFx(sp, type);
        // 2026-12-21 새 메인 이야기: 다음 단계 (같은 조교가 주면 바로 받음)
        Quest after = Quests.nextMain(sp);
        boolean take = after != null && after.giver.equals(q.giver) && status(sp, after).equals("available");
        if (take) Quests.accept(sp, after);
        Quest nx = take ? after : null;
        String doneText = q.doneBy != null ? q.doneBy.getOrDefault(type, "") : "";
        DialogForm.showPages(sp, name, doneText, "이제 들판이다.", text -> {
            if (text == null) {
                then.run();
                return;
            }
            String next = nx != null ? "\n§6새 퀘스트: §f" + nx.title + " §7- " + QuestText.objectiveText(nx) : "";
            new DialogForm(name, text + "\n\n§6§l퀘스트 완료!§r §f" + q.title + "\n§7받은 보상: §f" + QuestText.rewardText(q, reward) + QuestRewards.rewardLevelNote(sp, reward) + next)
                    .choice("§a확인", DialogForm.OK).show(sp, sel -> then.run());
        });
    }

    /** 포기 확인. 포기했으면 true */
    static void confirmAbandon(ServerPlayer sp, String name, Quest q, Consumer<Boolean> then) {
        new DialogForm(name, "§e" + q.title + "§r 퀘스트를 포기할까요?\n§7지금까지의 진행 상황이 사라집니다.").choice("§c포기하기", DialogForm.BYE).choice("§f취소", DialogForm.OK)
                .show(sp, sel -> {
                    if (sel != 0) {
                        then.accept(false);
                        return;
                    }
                    Quests.abandon(sp, q);
                    Notify.notify(sp, "§7퀘스트 포기: " + q.title);
                    SkillFx.playFor(sp, "note.bass", 0.6, 1);
                    then.accept(true);
                });
    }

    /** 완료 보고 · 전달. 끝냈으면 true */
    static void turnInFlow(ServerPlayer sp, String name, Quest q, Consumer<Boolean> then) {
        if (q.type.equals("talk")) {
            Quest.Entry e = Quests.stateOf(sp).get(q.id);
            if (e == null || !e.active()) {
                then.accept(false);
                return;
            }
        } else if (!status(sp, q).equals("ready")) {
            then.accept(false);
            return;
        }
        Quest.Reward reward = QuestRewards.rewardFor(sp, q); // 경험치 제한 · 왕실 갑옷 종류
        int missing = QuestRewards.missingSlots(sp, q, reward, false);
        if (missing > 0) {
            fullBag(sp, name, missing, () -> then.accept(false));
            return;
        }
        if (!Quests.finish(sp, q, reward)) {
            new DialogForm(name, "§c" + QuestText.targetLabel(q) + "이(가) 모자라군.\n§7필요: " + q.count + "개").choice("§f확인", DialogForm.OK).show(sp, sel -> then.accept(false));
            return;
        }
        // 보상은 이미 지급됨. 아래는 완료 대사
        DialogForm.showPages(sp, name, q.done, "고맙네! 약속한 보상일세.", text -> {
            if (text == null) {
                then.accept(true);
                return;
            }
            new DialogForm(name, text + "\n\n§6§l퀘스트 완료!§r §f" + q.title + "\n§7받은 보상: §f" + QuestText.rewardText(q, reward) + QuestRewards.rewardLevelNote(sp, reward))
                    .choice("§a확인", DialogForm.OK).show(sp, sel -> then.accept(true));
        });
    }

    /** 가방이 모자랄 때 대화 */
    static void fullBag(ServerPlayer sp, String name, int missing, Runnable then) {
        SkillFx.playFor(sp, "note.bass", 0.7, 1);
        new DialogForm(name, "§c가방이 꽉 찼군. 보상을 넣을 자리가 없어.\n§7빈 칸 §f" + missing + "칸§7을 만들고 다시 말을 걸어 주세요.").choice("§f확인", DialogForm.OK)
                .show(sp, sel -> then.run());
    }

    // ------------------------------------------------------------ 메인 퀘스트 NPC 인사말

    /** 메인 퀘스트 NPC 의 인사말 (NPC 설정 창에서 인사말을 넣으면 그것을 씀 — 아니면 ""). 2026-12-21 새 메인 이야기의 사람은 STORY_GREET (그 사람의 단계를 끝냈는지) */
    public static String mainGreeting(ServerPlayer sp, String key) {
        MainQuests.MainNpc def = MainQuests.mainNpcByKey(key);
        if (def == null) return "";
        String path = Quests.pathOf(sp);
        boolean ended = Quests.mainFinished(sp);
        if (def.greet() != null) {
            if (path.isEmpty()) return def.greet().none();
            if (!path.equals(def.path())) return def.greet().other();
            return ended ? def.greet().done() : def.greet().own();
        }
        String story = storyGreeting(sp, key);
        if (story != null) return story;
        switch (key) {
            case "main_9" -> {
                return "무기를 벼려 주지. 강화석이나 별철 광석은 챙겨 왔나?";
            }
            case "main_10" -> {
                // 반복 의뢰: 열린 것이 있으면 의뢰 이야기
                for (Quest q : Quests.sideQuests()) {
                    if (q.side.equals("repeat") && !status(sp, q).equals("locked")) return "어서 오세요! 몬스터 전리품을 가져오셨나요? 의뢰가 잔뜩 쌓여 있어요!";
                }
                return "어서 오세요! 따뜻한 수프가 있어요. 소문이 궁금하면 언제든지요!";
            }
            case "main_11" -> {
                if (Quests.royalFinished(sp)) {
                    // 초월 보스 전설 퀘스트 (왕실 퀘스트를 마친 뒤): 진행 중 → 받을 수 있음 → 가장 나중에 잡은 것 순서
                    String[] s = new String[SideQuests.TRANSCEND_LEGENDS.size()];
                    for (int i = 0; i < s.length; i++) {
                        Quest lq = Quests.getQuest(SideQuests.transcendLegendId(SideQuests.TRANSCEND_LEGENDS.get(i).boss()));
                        s[i] = lq != null ? status(sp, lq) : "locked";
                    }
                    for (int i = 0; i < s.length; i++) if (s[i].equals("active")) return SideQuests.TRANSCEND_LEGENDS.get(i).greet().active();
                    for (int i = 0; i < s.length; i++) if (s[i].equals("available")) return SideQuests.TRANSCEND_LEGENDS.get(i).greet().offer();
                    for (int i = s.length - 1; i >= 0; i--) {
                        if (s[i].equals("ready") || s[i].equals("done")) return SideQuests.TRANSCEND_LEGENDS.get(i).greet().done();
                    }
                    return "왕실의 수호자님! 황제 갑옷이 정말 잘 어울려요.";
                }
                if (path.isEmpty()) return "모험가님, 반가워요. 아직 무기를 고르지 않으셨군요. 훈련장의 브란 님께 먼저 가 보세요.";
                Quest nr = Quests.nextRoyal(sp);
                if (Quests.questLevel(sp) < (nr != null ? nr.minLevel : 0)) return "북쪽의 위협에 맞설 영웅을 찾고 있어요. 조금 더 강해지면 다시 와 주세요.";
                return "와 주셨군요, 모험가님. 왕국을 위해 힘을 빌려주세요.";
            }
            case "main_12" -> {
                return "룬은 돌고 도는 법이지. 겹친 룬이나 쓰지 않는 룬이 있으면 가져오게. 갈아서 조각으로 만들어 주지.";
            }
            default -> {
                // 2026-11-28 나라 섬의 NPC: 나라 의뢰를 끝까지 마쳤으면 끝낸 뒤 인사, 아니면 평소 인사
                SideQuests.Nation nat = SideQuests.nationOfNpc(key, sp);
                if (nat == null) return "";
                String[] g = nat.greet().get(key);
                Quest last = Quests.getQuest(SideQuests.nationId(nat.id(), nat.steps().size()));
                return last != null && status(sp, last).equals("done") ? g[1] : g[0];
            }
        }
    }

    // ------------------------------------------------------------ 2026-12-21 새 메인 이야기 사람들의 인사말

    /** 키 → {이야기 중, 끝낸 뒤, 끝냈는지 볼 단계 (StoryQuests 장 · 단계 — "c1:10" · 비면 그 사람이 주는 마지막 단계)} */
    static final Map<String, String[]> STORY_GREET = Map.ofEntries(
            Map.entry("main_1", new String[] {"회의는 잘 봤냐? 그 잎… 이 철에 떨어질 잎이 아닌데.", "들판은 어떠냐? 끼니는 거르지 말거라.", "c0:1"}),
            Map.entry("main_2", new String[] {"훈련장에 온 걸 환영한다! 허수아비는 맞아도 안 운다. 실컷 쳐라.", "들판은 어떠냐? 기본을 잊지 마라!", "c0:9"}),
            Map.entry("main_13", new String[] {"밭이 바깥부터 자꾸 말라 들어와요…", "자네 덕분에 다시 밭을 갈고 있구먼. 고맙네!", "c1:10"}),
            Map.entry("main_14", new String[] {"표류물 장사가 요즘 바빠. 길만 트이면 말이지.", "하! 우리 호위가 왔군! 덕분에 대상이 다시 움직인다.", "c2:12"}),
            Map.entry("main_15", new String[] {"물이 나가기만 하고 돌아오질 않아…", "허허, 물이 돌아온 뒤로 바다가 살았네.", "c3:11"}),
            Map.entry("main_16", new String[] {"왔어? 몸은 녹였어?", "…불 나라로 간다고? 살아서 와.", "c4:16"}),
            Map.entry("main_33", new String[] {"의뢰판 봤어? 다들 불안해해. 밭이 마르고, 마수가 늘고.", "허수아비 왕을 잡았다며? 길드가 시끄러워. 왕관도 없는 게 대단해.", "c1:10"}),
            Map.entry("main_34", new String[] {"고향 논의 이삭이… 언젠가 꽉 찼으면 좋겠어요.", "고향 논의 이삭이… 언젠가 꽉 찼으면 좋겠어요.", ""}),
            Map.entry("main_35", new String[] {"떡 사! 넘치게 얹어 줄게! …칭찬해 줘!", "떡 사! 넘치게 얹어 줄게! …칭찬해 줘!", ""}),
            Map.entry("main_36", new String[] {"바람한테 부탁했어. 오늘은 배가 덜 흔들릴 거야.", "바람한테 부탁했어. 오늘은 배가 덜 흔들릴 거야.", ""}),
            Map.entry("main_37", new String[] {"…하랄이라는 분을 찾고 있어요.", "(후드 아래로 눈이 잠깐 보인다)|…길 잃지 마세요.", "c0:11"}),
            Map.entry("main_38", new String[] {"밀밭 마을 길드 출장소예요. 요즘 일거리가 많아요!", "그 가족요? 요즘 올라프 씨 밭에서 제일 부지런해요.", "c1:4"}),
            Map.entry("main_39", new String[] {"…더 오지 마시오. 애들이 있소.", "밭일이 이렇게 고마운 건 줄 몰랐소.", "c1:4"}),
            Map.entry("main_40", new String[] {"수레가 무거워도 이 짚은 봐야 했다.", "…아무에게도 말하지 마라. 기억하지?", "c1:5"}),
            Map.entry("main_41", new String[] {"샛길이 늘 우리 길이지.", "샛길이 늘 우리 길이지. …그 조각은 잘 갖고 있냐?", "c2:7"}),
            Map.entry("main_42", new String[] {"정하는 중이다.", "정하는 중이다.", ""}),
            Map.entry("main_43", new String[] {"모든 것은 잴 수 있소. …거의.", "당신은 재 볼 수가 없소. 기록에 그렇게 적었소.", "c2:9"}),
            Map.entry("main_44", new String[] {"아빠 배야. 물만 돌아오면 돼.", "배가 떴어! 다음엔 내가 태워 줄게. 안개 끝까지는 말고.", "c3:11"}),
            Map.entry("main_46", new String[] {"어…서…오…십…시…오.", "정…원…이… 고…마…워…합…니…다.", "c3:8"}),
            Map.entry("main_47", new String[] {"뭍의 손님이여. 바다는 그대를 기억한다.", "여신께서 다시 일곱 번 떠나신다. 이보다 좋은 징조는 없다.", "c3:11"}),
            Map.entry("main_48", new String[] {"섭정 기다리고 있어. 같이 가.", "칼집이 가벼워질 날이 올까.", "c4:16"}),
            Map.entry("main_49", new String[] {"국보 제1호, 300년 된 재채기. …무엇이 궁금하시오?", "국보 목록에 하나를 더했소. '30년 만의 해돋이.'", "c4:15"}),
            Map.entry("main_50", new String[] {"버리지 마! …아, 손님이구나.", "네 질문, 아직 잘 보관하고 있어.", "c4:4"}),
            Map.entry("main_51", new String[] {"할아버지 깃발이야.", "불 나라로 가자. …강해지려고.", "c4:16"}));

    /** 나그네 마레의 일곱 번의 작별 (말을 걸 때마다 다음 — 사람마다) */
    static final String[] MARE_FAREWELLS = {"이제 정말 간다.", "아, 그런데 말이야… 아냐. 이제 정말 간다.", "바람이 좋네. 이제 정말 간다.", "잠깐, 신발 끈. …이제 정말 간다.",
            "너 얼굴 좋아졌다. 이제 정말 간다.", "마지막으로 하나만. …아냐, 간다.", "(손을 흔든다) 이제 정말, 정말 간다."};
    static final Map<java.util.UUID, Integer> MARE = new java.util.HashMap<>();

    /** 새 메인 이야기 사람의 인사말 (아니면 null) */
    static String storyGreeting(ServerPlayer sp, String key) {
        if (key.equals("main_45")) {
            int i = MARE.merge(sp.getUUID(), 1, Integer::sum) - 1;
            return MARE_FAREWELLS[Math.floorMod(i, MARE_FAREWELLS.length)];
        }
        // 올라프: 4장 「뿌리」 (니드호그) 뒤 — 마른 밭 한가운데 새싹
        if (key.equals("main_13") && done(sp, StoryQuests.stepId("c4", 8))) return "밭 한가운데 새싹이 돋았소! 내 눈으로 봤소. 그날 세계수 잎도 멈췄다더군.";
        if (key.equals("main_1") && Quests.mainFinished(sp)) return "북쪽 바람이 네 얼굴에 묻었구나. …시그리드 왕녀님은 잘 계시냐?";
        // 2026-12-29 9장 「빈 이삭」: 장터의 이네 · 라라 (9장을 받은 뒤 · 마친 뒤)
        String ch9 = Ch9Scenes.storyGreet(sp, key);
        if (ch9 != null) return ch9;
        String[] g = STORY_GREET.get(key);
        if (g == null) return null;
        if (g[2].isEmpty()) return g[0];
        String[] cs = g[2].split(":");
        return done(sp, StoryQuests.stepId(cs[0], Integer.parseInt(cs[1]))) ? g[1] : g[0];
    }

    static boolean done(ServerPlayer sp, String id) {
        Quest.Entry e = id == null || id.isEmpty() ? null : Quests.stateOf(sp).get(id);
        return e != null && e.c > 0;
    }
}
