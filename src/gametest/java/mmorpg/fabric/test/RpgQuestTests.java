package mmorpg.fabric.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import mmorpg.core.Weapon;
import mmorpg.core.Weapons;
import mmorpg.fabric.BedrockText;
import mmorpg.fabric.Props;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgData;
import mmorpg.fabric.RpgItems;
import mmorpg.fabric.RpgPlayers;
import mmorpg.fabric.gear.GearItems;
import mmorpg.fabric.npc.NpcData;
import mmorpg.fabric.quest.BoardWindow;
import mmorpg.fabric.quest.Loot;
import mmorpg.fabric.quest.MainNpcs;
import mmorpg.fabric.quest.MainQuests;
import mmorpg.fabric.quest.Quest;
import mmorpg.fabric.quest.QuestBoard;
import mmorpg.fabric.quest.QuestRewards;
import mmorpg.fabric.quest.QuestSystem;
import mmorpg.fabric.quest.QuestTalk;
import mmorpg.fabric.quest.QuestText;
import mmorpg.fabric.quest.Quests;
import mmorpg.fabric.quest.SideQuests;
import mmorpg.fabric.quest.StoryMigrate;
import mmorpg.fabric.quest.StoryQuests;
import mmorpg.fabric.ui.FormNet;
import mmorpg.fabric.ui.Forms;
import mmorpg.fabric.ui.Inv;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * 4단계 퀘스트 시험 (서버, 클라이언트 없이 창 흐름 — Forms.HEADLESS): 만든 퀘스트 (처치 · 가져오기 · 말 걸기 · 레벨) 받기 → 진행 → 보고 → 보상,
 * 대화창의 "다른 퀘스트 보기" · 퀘스트 목록 (/quest), 메인 이야기 처음 단계 (시작 → 무기 시험 (실제 평타 · onWeaponHit) → 무기 고르기),
 * 반복 의뢰가 열리는 조건 · 예전 진행 옮기기 · 경험치 제한 · 반복 보고, 저장 (Props) 다시 읽기, 보스 처치 · 전설의 시련, /mainnpc 가 NPC 를 세움 · 옮김.
 */
public final class RpgQuestTests {
    // ------------------------------------------------------------ 도움

    private static ServerPlayer player(GameTestHelper h) {
        return RpgGearTests.player(h);
    }

    private static void done(GameTestHelper h, ServerPlayer sp) {
        RpgGearTests.done(h, sp);
    }

    /** 시험 자리 rel 에 RPG NPC (마네킹) 를 세움 */
    private static Mannequin npc(GameTestHelper h, Vec3 rel, String name) {
        Mannequin m = NpcData.spawnAt(h.getLevel(), h.absoluteVec(rel), null);
        NpcData.setName(m, name);
        NpcData.refresh(m, 0);
        return m;
    }

    /** 메인 퀘스트 NPC (번호를 정하고 세운 기록도 — 같은 번호의 예전 NPC 로 보고 치우지 않게) */
    private static Mannequin mainNpc(GameTestHelper h, String key, Vec3 rel) {
        Mannequin m = NpcData.spawnAt(h.getLevel(), h.absoluteVec(rel), null);
        NpcData.setKey(m, key);
        NpcData.setName(m, MainQuests.mainNpcByKey(key).name());
        NpcData.refresh(m, 0);
        NpcData.setMainRecord(key, m, null, null);
        return m;
    }

    private static Quest quest(String giver, String title, String type, String target, int count) {
        Quest q = new Quest();
        q.giver = giver;
        q.title = title;
        q.type = type;
        q.target = target;
        q.count = count;
        return q;
    }

    private static FormNet.DialogPayload dialog(ServerPlayer sp) {
        return Forms.last(sp) instanceof FormNet.DialogPayload d ? d : null;
    }

    private static String dialogText(ServerPlayer sp) {
        FormNet.DialogPayload d = dialog(sp);
        return d == null ? "(대화창 없음: " + Forms.last(sp) + ")" : BedrockText.plain(d.text());
    }

    private static List<String> choices(ServerPlayer sp) {
        FormNet.DialogPayload d = dialog(sp);
        List<String> out = new ArrayList<>();
        if (d != null) for (FormNet.ChoiceData c : d.choices()) out.add(BedrockText.plain(c.text()));
        return out;
    }

    /** 지금 대화창에서 글자가 들어간 선택지를 누름 */
    private static void pick(GameTestHelper h, ServerPlayer sp, String part) {
        List<String> cs = choices(sp);
        for (int i = 0; i < cs.size(); i++) {
            if (cs.get(i).contains(part)) {
                Forms.answer(sp, i, null);
                return;
            }
        }
        h.fail("선택지 없음: " + part + " — " + cs + " / " + dialogText(sp));
    }

    /** 선택지가 "다음" 하나뿐인 대사 장을 넘김 */
    private static void nextPages(ServerPlayer sp) {
        for (int i = 0; i < 12; i++) {
            List<String> cs = choices(sp);
            if (!Forms.pending(sp) || cs.size() != 1 || !cs.get(0).contains("다음")) return;
            Forms.answer(sp, 0, null);
        }
    }

    /** 2026-12-21 대사를 넘김: 고르는 말 (▶) 은 첫 것을 고름 · "다음" 하나면 넘김 — want 가 든 선택지가 나오면 그것을 누름 (못 찾으면 실패) */
    private static void advance(GameTestHelper h, ServerPlayer sp, String want) {
        for (int i = 0; i < 24; i++) {
            List<String> cs = choices(sp);
            if (!Forms.pending(sp)) break;
            for (int k = 0; k < cs.size(); k++) {
                if (cs.get(k).contains(want)) {
                    Forms.answer(sp, k, null);
                    return;
                }
            }
            int pickAt = -1;
            for (int k = 0; k < cs.size(); k++) if (cs.get(k).contains("▶")) pickAt = pickAt < 0 ? k : pickAt;
            if (pickAt < 0 && cs.size() == 1) pickAt = 0;
            if (pickAt < 0) break;
            Forms.answer(sp, pickAt, null);
        }
        h.fail("선택지 없음: " + want + " — " + choices(sp) + " / " + dialogText(sp));
    }

    /** 이야기 단계들을 끝낸 기록으로 (from ~ to — 같은 장) */
    private static void storyDone(ServerPlayer sp, String chapter, int from, int to) {
        for (int n = from; n <= to; n++) Quests.stateOf(sp).put(StoryQuests.stepId(chapter, n), new Quest.Entry("d", 0, 1));
    }

    /** 연속 피해 막기 없이 피해 */
    private static void hurt(GameTestHelper h, LivingEntity e, DamageSource src, float amount) {
        e.setInvulnerableTime(0);
        e.damageCooldownTime = 0;
        e.hurtServer(h.getLevel(), src, amount);
    }

    private static Zombie zombie(GameTestHelper h, double x, double z, float hp) {
        Zombie zb = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, (float) x, 2F, (float) z);
        zb.setHealth(hp);
        return zb;
    }

    private static int trialCount(ServerPlayer sp) {
        int n = 0;
        for (int i = 0; i < Inv.SIZE; i++) if (QuestRewards.isTrial(Inv.get(sp, i))) n++;
        return n;
    }

    /** 그 종류의 시험용 무기가 있는 가방 칸 (없으면 -1) */
    private static int trialSlot(ServerPlayer sp, String type) {
        for (int i = 0; i < Inv.SIZE; i++) {
            Weapon w = QuestRewards.isTrial(Inv.get(sp, i)) ? RpgCombat.weaponOf(Inv.get(sp, i)) : null;
            if (w != null && w.type().equals(type)) return i;
        }
        return -1;
    }

    /** 가방에 있는 시험용 무기의 종류 */
    private static java.util.Set<String> trialTypes(ServerPlayer sp) {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (int i = 0; i < Inv.SIZE; i++) {
            Weapon w = QuestRewards.isTrial(Inv.get(sp, i)) ? RpgCombat.weaponOf(Inv.get(sp, i)) : null;
            if (w != null) out.add(w.type());
        }
        return out;
    }

    private static String status(ServerPlayer sp, String id) {
        return Quests.statusOf(sp, Quests.getQuest(id));
    }

    // ------------------------------------------------------------ 만든 퀘스트

    /** 처치 퀘스트: 대화창으로 받기 → 플레이어가 잡음 · 때린 뒤 다른 피해로 죽음 (10초 안) → 보고 → 실버 (지갑) · 경험치 (레벨 보상 → 바닐라 경험치, 9단계) · 스탯 포인트 */
    @GameTest(maxTicks = 40)
    public void customKillQuest(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Mannequin giver = npc(h, new Vec3(3.5, 2, 3.5), "사냥꾼");
        Forms.HEADLESS.add(sp.getUUID());
        try {
            String key = NpcData.key(giver);
            Quest q = quest(key, "좀비 사냥", "kill", "minecraft:zombie", 2);
            q.targetName = "좀비";
            q.reward.emerald = 5;
            q.reward.xp = 1;
            q.reward.points = 2;
            Quest saved = Quests.saveQuest(q);
            h.assertTrue(saved.id.matches("q\\d+") && Quests.getQuest(saved.id) != null, "saved " + saved.id);
            h.assertTrue(Quests.badgeCount(key) == 1 && Quests.hasQuestFor(key), "badge " + Quests.badgeCount(key));
            h.assertTrue("available".equals(Quests.questMark(sp, key)), "mark " + Quests.questMark(sp, key));

            QuestTalk.talkLoop(sp, giver, null);
            h.assertTrue(dialogText(sp).contains("안녕하신가"), "greeting " + dialogText(sp));
            pick(h, sp, "좀비 사냥");
            h.assertTrue(dialogText(sp).contains("부탁이 하나 있네") && dialogText(sp).contains("좀비 2마리 처치") && dialogText(sp).contains("실버 5"),
                    "offer " + dialogText(sp));
            pick(h, sp, "수락하기");
            h.assertFalse(Forms.pending(sp), "flow ended");
            h.assertTrue(status(sp, saved.id).equals("active"), "active");
            h.assertTrue(saved.id.equals(Quests.navOf(sp).q()), "nav pinned");

            // 플레이어가 잡음
            Zombie z1 = zombie(h, 1.5, 4.5, 1F);
            hurt(h, z1, sp.damageSources().playerAttack(sp), 50F);
            h.assertFalse(z1.isAlive(), "z1 dead");
            h.assertTrue(Quests.stateOf(sp).get(saved.id).n == 1, "one kill " + Quests.stateOf(sp).get(saved.id).n);
            // 때린 뒤 다른 피해로 죽음 → 10초 안에 마지막으로 때린 사람
            Zombie z2 = zombie(h, 2.5, 4.5, 10F);
            hurt(h, z2, sp.damageSources().playerAttack(sp), 1F);
            h.assertTrue(z2.isAlive(), "z2 alive after hit");
            hurt(h, z2, h.getLevel().damageSources().generic(), 100F);
            h.assertFalse(z2.isAlive(), "z2 dead");
            h.assertTrue(status(sp, saved.id).equals("ready"), "ready " + Quests.stateOf(sp).get(saved.id).n);
            h.assertTrue("ready".equals(Quests.questMark(sp, key)), "mark ready");
            h.assertTrue(Quests.navGoal(sp) != null && Quests.navGoal(sp).why().equals("turnin") && key.equals(Quests.navGoal(sp).npc()), "nav turnin");

            int money = Inv.money(sp);
            int lv = sp.experienceLevel;
            int xp0 = sp.totalExperience;
            int points = RpgData.of(sp).point();
            QuestTalk.talkLoop(sp, giver, null);
            pick(h, sp, "완료 보고");
            // 9단계 (레벨업 3배): 레벨 보상 1 = 지금 레벨의 바닐라 경험치 (완료 창에는 "경험치 N")
            int want = mmorpg.core.Leveling.pointsForLevels(lv, 1);
            h.assertTrue(dialogText(sp).contains("고맙네") && dialogText(sp).contains("퀘스트 완료") && dialogText(sp).contains("경험치 " + want),
                    "done " + dialogText(sp));
            pick(h, sp, "확인");
            h.assertFalse(Forms.pending(sp), "closed");
            h.assertTrue(Inv.money(sp) == money + 5, "emerald " + Inv.money(sp));
            h.assertTrue(sp.totalExperience - xp0 == want, "xp +" + want + " (got " + (sp.totalExperience - xp0) + ")");
            h.assertTrue(want < mmorpg.core.Leveling.need(lv), "1 quest level < 1 real level (×3 · 갈수록 더)");
            h.assertTrue(RpgData.of(sp).point() >= points + 2, "points " + RpgData.of(sp).point() + " vs " + points);
            h.assertTrue(status(sp, saved.id).equals("done"), "done");
            h.assertTrue(Quests.questMark(sp, key) == null, "no mark");
            Quests.deleteQuest(saved.id);
        } finally {
            Forms.HEADLESS.remove(sp.getUUID());
            giver.discard();
        }
        done(h, sp);
    }

    /** 가져오기 (반복 가능): 모으면 달성 알림 → 보고하면 아이템을 가져가고 실버 + 아이템 보상, 다시 받을 수 있음 */
    @GameTest(maxTicks = 40)
    public void customCollectQuest(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Mannequin giver = npc(h, new Vec3(3.5, 2, 3.5), "대장장이 견습생");
        Forms.HEADLESS.add(sp.getUUID());
        try {
            String key = NpcData.key(giver);
            Quest q = quest(key, "철 모으기", "collect", "minecraft:iron_ingot", 3);
            q.targetName = "철 주괴";
            q.repeat = true;
            q.reward.emerald = 4;
            q.reward.item = new Quest.RewardItem("minecraft:bread", 2, "빵", null);
            Quest saved = Quests.saveQuest(q);
            h.assertTrue(saved.repeat && saved.reward.item != null && saved.reward.item.amount == 2, "saved collect");
            QuestTalk.talkLoop(sp, giver, null);
            pick(h, sp, "철 모으기");
            h.assertTrue(dialogText(sp).contains("빵 ×2"), "reward text " + dialogText(sp));
            pick(h, sp, "수락하기");
            h.assertTrue(status(sp, saved.id).equals("active"), "active");
            Inv.give(sp, new ItemStack(Items.IRON_INGOT, 2));
            Quests.questTick(sp);
            h.assertTrue(status(sp, saved.id).equals("active") && Quests.stateOf(sp).get(saved.id).r == null, "2 of 3");
            h.assertTrue(Quests.objectiveOf(sp, saved).contains("(2/3)"), Quests.objectiveOf(sp, saved));
            Inv.give(sp, new ItemStack(Items.IRON_INGOT, 1));
            Quests.questTick(sp);
            h.assertTrue(status(sp, saved.id).equals("ready") && Integer.valueOf(1).equals(Quests.stateOf(sp).get(saved.id).r), "ready noted");
            int money = Inv.money(sp);
            QuestTalk.talkLoop(sp, giver, null);
            pick(h, sp, "완료 보고");
            pick(h, sp, "확인");
            // 반복 가능: 보고하면 바로 다시 받을 수 있어서 대화가 이어짐
            if (Forms.pending(sp)) pick(h, sp, "대화 끝내기");
            h.assertFalse(Forms.pending(sp), "closed");
            h.assertTrue(RpgGearTests.countIn(sp, Items.IRON_INGOT) == 0, "iron taken");
            h.assertTrue(RpgGearTests.countIn(sp, Items.BREAD) == 2, "bread given");
            h.assertTrue(Inv.money(sp) == money + 4, "emerald");
            h.assertTrue(status(sp, saved.id).equals("available") && Quests.stateOf(sp).get(saved.id).c == 1, "repeatable " + status(sp, saved.id));
            h.assertTrue("repeat".equals(Quests.questMark(sp, key)), "repeat mark " + Quests.questMark(sp, key));
            Quests.deleteQuest(saved.id);
        } finally {
            Forms.HEADLESS.remove(sp.getUUID());
            giver.discard();
        }
        done(h, sp);
    }

    /** 말 걸기 (다른 NPC 에게 전달) · 레벨 달성 */
    @GameTest(maxTicks = 40)
    public void customTalkAndLevelQuests(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Mannequin a = npc(h, new Vec3(3.5, 2, 3.5), "촌장");
        Mannequin b = npc(h, new Vec3(5.5, 2, 3.5), "약초꾼");
        Forms.HEADLESS.add(sp.getUUID());
        try {
            String ka = NpcData.key(a);
            String kb = NpcData.key(b);
            Quest talk = quest(ka, "약초꾼에게", "talk", kb, 1);
            talk.reward.emerald = 3;
            Quest level = quest(ka, "성장", "level", "", 3);
            level.reward.points = 1;
            Quest t = Quests.saveQuest(talk);
            Quest l = Quests.saveQuest(level);
            h.assertTrue(Quests.objectiveText(t).equals("약초꾼에게 말 걸기"), Quests.objectiveText(t));
            QuestTalk.talkLoop(sp, a, null);
            pick(h, sp, "약초꾼에게");
            pick(h, sp, "수락하기");
            QuestTalk.talkLoop(sp, a, null);
            pick(h, sp, "성장");
            pick(h, sp, "수락하기");
            h.assertTrue(status(sp, t.id).equals("active") && status(sp, l.id).equals("active"), "both active");
            h.assertTrue("ready".equals(Quests.questMark(sp, kb)), "target mark");
            h.assertTrue(Quests.objectiveOf(sp, l).contains("레벨 3 달성 (현재 0)"), Quests.objectiveOf(sp, l));
            sp.setExperienceLevels(3);
            RpgPlayers.checkLevelUp(sp);
            Quests.questTick(sp);
            h.assertTrue(status(sp, l.id).equals("ready"), "level ready");
            int money = Inv.money(sp);
            QuestTalk.talkLoop(sp, b, null);
            pick(h, sp, "전달");
            nextPages(sp);
            pick(h, sp, "확인");
            h.assertFalse(Forms.pending(sp), "closed after deliver");
            h.assertTrue(status(sp, t.id).equals("done") && Inv.money(sp) == money + 3, "delivered");
            QuestTalk.talkLoop(sp, a, null);
            pick(h, sp, "완료 보고");
            pick(h, sp, "확인");
            h.assertTrue(status(sp, l.id).equals("done"), "level done");
            Quests.deleteQuest(t.id);
            Quests.deleteQuest(l.id);
        } finally {
            Forms.HEADLESS.remove(sp.getUUID());
            a.discard();
            b.discard();
        }
        done(h, sp);
    }

    /** 대화창: 퀘스트가 한 장 (3개) 을 넘으면 "다른 퀘스트 보기", 퀘스트 목록 (/quest): 진행 · 길 안내 끄기 */
    @GameTest(maxTicks = 40)
    public void talkPagesAndQuestLog(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Mannequin giver = npc(h, new Vec3(3.5, 2, 3.5), "게시판");
        Forms.HEADLESS.add(sp.getUUID());
        List<String> ids = new ArrayList<>();
        try {
            String key = NpcData.key(giver);
            for (int i = 1; i <= 4; i++) {
                Quest q = quest(key, "부탁 " + i, "kill", "minecraft:skeleton", 5);
                q.targetName = "스켈레톤";
                ids.add(Quests.saveQuest(q).id);
            }
            QuestTalk.talkLoop(sp, giver, null);
            List<String> cs = choices(sp);
            h.assertTrue(cs.size() == 5 && cs.get(3).contains("다른 퀘스트 보기") && cs.get(3).contains("1/2") && cs.get(4).contains("대화 끝내기"), "page 1 " + cs);
            pick(h, sp, "다른 퀘스트 보기");
            cs = choices(sp);
            h.assertTrue(cs.size() == 3 && cs.get(0).contains("부탁 4") && cs.get(1).contains("2/2"), "page 2 " + cs);
            pick(h, sp, "부탁 4");
            pick(h, sp, "수락하기");
            h.assertFalse(Forms.pending(sp), "accepted");
            // /quest (명령어) → 퀘스트 목록
            h.getLevel().getServer().getCommands().performPrefixedCommand(sp.createCommandSourceStack(), "quest");
            FormNet.DialogPayload d = dialog(sp);
            h.assertTrue(d != null && BedrockText.plain(d.name()).equals("퀘스트 목록"), "quest log " + Forms.last(sp));
            h.assertTrue(dialogText(sp).contains("진행 중인 퀘스트") && dialogText(sp).contains("길 안내: 부탁 4"), "log text " + dialogText(sp));
            h.assertTrue(choices(sp).get(0).contains("부탁 4") && choices(sp).get(0).contains("(0/5)"), "log entry " + choices(sp));
            pick(h, sp, "길 안내 끄기");
            h.assertTrue(Quests.navOf(sp).off(), "nav off");
            h.assertTrue(choices(sp).stream().anyMatch(c -> c.contains("길 안내 켜기")), "toggle shown " + choices(sp));
            pick(h, sp, "길 안내 켜기");
            h.assertFalse(Quests.navOf(sp).off(), "nav on");
            // 2026-12-22 이야기 일지 (퀘스트 목록 → 일지 → 서장 → 일지 목록 → 퀘스트 목록)
            pick(h, sp, "이야기 일지");
            h.assertTrue(BedrockText.plain(dialog(sp).name()).equals("이야기 일지") && dialogText(sp).contains("지금 이야기"), "journal " + dialogText(sp));
            pick(h, sp, "서장");
            h.assertTrue(BedrockText.plain(dialog(sp).name()).contains("서장") && dialogText(sp).contains("▶"), "journal chapter " + dialogText(sp));
            pick(h, sp, "일지 목록");
            h.assertTrue(BedrockText.plain(dialog(sp).name()).equals("이야기 일지"), "journal again " + Forms.last(sp));
            pick(h, sp, "퀘스트 목록");
            h.assertTrue(BedrockText.plain(dialog(sp).name()).equals("퀘스트 목록"), "back to log " + Forms.last(sp));
            pick(h, sp, "부탁 4"); // 자세히
            h.assertTrue(dialogText(sp).contains("의뢰: 게시판") && dialogText(sp).contains("스켈레톤 5마리 처치 (0/5)"), "detail " + dialogText(sp));
            pick(h, sp, "퀘스트 포기");
            pick(h, sp, "포기하기");
            h.assertTrue(status(sp, ids.get(3)).equals("available") && !Quests.stateOf(sp).containsKey(ids.get(3)), "abandoned");
            pick(h, sp, "닫기");
            h.assertFalse(Forms.pending(sp), "log closed");
        } finally {
            Forms.HEADLESS.remove(sp.getUUID());
            for (String id : ids) Quests.deleteQuest(id);
            giver.discard();
        }
        done(h, sp);
    }

    // ------------------------------------------------------------ 메인 이야기

    /**
     * 2026-12-21 새 메인 이야기 서장: 「둥근 왕좌」 (연출이 채움 → 하랄에게 보고) → 「할아버지의 이야기」 (▶ 고르는 말 · 높새에게 전달) → 「장터 심부름」 받음,
     * 「무기 익히기」 (시험용 무기 7, 실제 평타 + onWeaponHit) → 「나의 무기」 (칼의 길 — 시작 무기) → 같은 조교의 다음 단계 (하늬에게) 를 바로 받음
     */
    @GameTest(maxTicks = 60)
    public void mainStoryStart(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Mannequin harald = mainNpc(h, "main_1", new Vec3(3.5, 2, 3.5));
        Mannequin nopsae = mainNpc(h, "main_33", new Vec3(5.5, 2, 3.5));
        Mannequin bran = mainNpc(h, "main_2", new Vec3(5.5, 2, 5.5));
        Husk target = TestDummies.make(h.spawnWithNoFreeWill(EntityTypes.HUSK, 1.5F, 2F, 3.5F));
        Forms.HEADLESS.add(sp.getUUID());
        sp.setExperienceLevels(2); // 서장 2단계부터 레벨 1
        RpgPlayers.checkLevelUp(sp);
        try {
            String s1 = StoryQuests.stepId("c0", 1);
            h.assertTrue(Quests.nextMain(sp) != null && Quests.nextMain(sp).id.equals(s1), "first main quest " + Quests.nextMain(sp));
            h.assertTrue(status(sp, s1).equals("available"), "c0_01 available " + status(sp, s1));
            // 1. 둥근 왕좌: 받음 (첫 접속에 StoryFlow 가 — 여기서는 기록) → 연출이 채움 → 하랄에게 보고
            Quests.stateOf(sp).put(s1, new Quest.Entry("a", 0, 0));
            h.assertTrue(Quests.sceneStep(sp, s1, 1) == 1 && status(sp, s1).equals("ready"), "scene filled");
            QuestTalk.talkLoop(sp, harald, null);
            advance(h, sp, "완료 보고");
            advance(h, sp, "확인");
            h.assertTrue(status(sp, s1).equals("done"), "c0_01 done");
            // 2. 할아버지의 이야기 (▶ 고르는 말) → 높새에게 전달
            String s2 = StoryQuests.stepId("c0", 2);
            advance(h, sp, "할아버지의 이야기");
            advance(h, sp, "수락하기");
            h.assertTrue(status(sp, s2).equals("active"), "c0_02 active " + status(sp, s2));
            Quests.NavGoal g = Quests.navGoal(sp);
            h.assertTrue(g != null && g.why().equals("talk") && "main_33".equals(g.npc()) && g.main(), "nav to Nopsae " + g);
            if (Forms.pending(sp)) pick(h, sp, "대화 끝내기");
            QuestTalk.talkLoop(sp, nopsae, null);
            advance(h, sp, "전달");
            advance(h, sp, "확인");
            h.assertTrue(status(sp, s2).equals("done"), "c0_02 done");
            String s3 = StoryQuests.stepId("c0", 3);
            advance(h, sp, "모험가 수첩"); // 2026-12-27 심부름 대신 튜토리얼 장면 (시험 플레이어는 장면 없이 2틱 뒤 채움)
            advance(h, sp, "수락하기");
            h.assertTrue(status(sp, s3).equals("active"), "c0_03 active");
            if (Forms.pending(sp)) pick(h, sp, "대화 끝내기");
            // 3. 무기 익히기 (3 ~ 7 은 끝낸 기록) — 시험용 무기 일곱 (2026-12-31 고를 수 있는 직업의 무기 — 방패 대신 망치 · 홀)
            storyDone(sp, "c0", 3, 7);
            sp.setExperienceLevels(4); // 「바람에 건네는 말」 (4렙) 을 조교가 바로 건넬 수 있게
            RpgPlayers.checkLevelUp(sp);
            String trial = StoryQuests.stepId("c0", 8);
            h.assertTrue(status(sp, trial).equals("available"), "trial available " + status(sp, trial));
            QuestTalk.talkLoop(sp, bran, null);
            advance(h, sp, "무기 익히기");
            advance(h, sp, "수락하기");
            h.assertTrue(status(sp, trial).equals("active") && trialCount(sp) == 7, "trial weapons " + trialCount(sp));
            if (Forms.pending(sp)) pick(h, sp, "대화 끝내기");
            int swordSlot = -1;
            for (int i = 0; i < 9; i++) {
                Weapon w = RpgCombat.weaponOf(Inv.get(sp, i));
                if (QuestRewards.isTrial(Inv.get(sp, i)) && w != null && w.type().equals("sword")) swordSlot = i;
            }
            h.assertTrue(swordSlot >= 0, "trial sword in hotbar");
            sp.getInventory().setSelectedSlot(swordSlot);
            Weapon sword = RpgCombat.weaponOf(sp.getMainHandItem());
            for (Weapons.Req r : sword.reqs()) RpgPlayers.setStat(sp, r.stat(), (int) Math.ceil(r.value()) + 1);
            RpgCombat.forceCrit = false;
            sp.attack(target);
            RpgCombat.forceCrit = null;
            Quest.Entry e = Quests.stateOf(sp).get(trial);
            h.assertTrue(e.t != null && e.t.contains("sword") && e.n == 1, "sword tried " + e.t + " dealt " + TestDummies.dealt(target));
            // 2026-12-31 빌려주는 무기 = 고를 수 있는 직업의 무기 (사용자 "방패 들어가 있음 팔라딘 무기인 망치로 수정" · 홀 "ㅇㅇ 넣어"), 조교의 말도 같은 목록
            // 2027-01-02 마법책 (정령술사) 까지 여덟
            java.util.Set<String> eight = java.util.Set.of("sword", "dagger", "axe", "bow", "wand", "hammer", "scepter", "tome");
            Quest tq = Quests.getQuest(trial);
            h.assertTrue(trialTypes(sp).equals(eight) && tq.count == 8 && java.util.Set.copyOf(tq.give).equals(eight), "trial weapon types " + trialTypes(sp) + " " + tq.give);
            h.assertTrue(tq.offer.contains("칼, 단검, 도끼, 활, 완드, 망치, 홀, 마법책. 여덟 자루를 빌려주마.") && tq.progress.contains("여덟 자루 모두"), "the trainer names them " + tq.offer);
            Quests.onWeaponHit(sp, target, Weapons.weaponFrom("shield", 0, "common"));
            h.assertTrue(e.t.size() == 1, "a shield does not count " + e.t);
            // 예전 여섯 자루로 받아 둔 사람 (방패 · 홀 없음): 시험용 방패는 그 자리에서 망치로 · 홀은 한 번 빌려줌 · 방패로 맞혀 둔 것은 망치로
            int hammerSlot = trialSlot(sp, "hammer");
            Inv.set(sp, hammerSlot, QuestRewards.trialItem("shield"));
            Inv.set(sp, trialSlot(sp, "scepter"), ItemStack.EMPTY);
            e.t.add("shield");
            sp.removeTag(Quests.TRIAL_TAG);
            Quests.questTick(sp);
            h.assertTrue(trialSlot(sp, "hammer") == hammerSlot && trialSlot(sp, "scepter") >= 0 && trialCount(sp) == 8 && e.t.equals(List.of("sword", "hammer")) && e.n == 2,
                    "old trial: shield → hammer, scepter lent " + trialTypes(sp) + " " + e.t);
            // 캐릭터마다 한 번: 빌린 홀을 치워도 또 주지 않음
            Inv.set(sp, trialSlot(sp, "scepter"), ItemStack.EMPTY);
            Quests.questTick(sp);
            h.assertTrue(trialCount(sp) == 7 && e.t.size() == 2, "lent only once " + trialTypes(sp));
            // 예전 여섯을 다 맞혀 둔 사람은 그대로 보고할 수 있음
            List<String> hits = new ArrayList<>(e.t);
            e.t.clear();
            e.t.addAll(List.of("sword", "dagger", "axe", "shield", "bow", "wand"));
            sp.removeTag(Quests.TRIAL_TAG);
            Quests.questTick(sp);
            h.assertTrue(e.t.size() == 8 && e.t.containsAll(eight) && status(sp, trial).equals("ready"), "six old hits stay enough " + e.t);
            e.t.clear();
            e.t.addAll(hits);
            for (String type : List.of("dagger", "axe", "hammer", "bow", "wand", "tome")) Quests.onWeaponHit(sp, target, Weapons.weaponFrom(type, 0, "common"));
            h.assertTrue(status(sp, trial).equals("active") && e.t.size() == 7, "the scepter is still missing " + e.t);
            Quests.onWeaponHit(sp, target, Weapons.weaponFrom("scepter", 0, "common"));
            h.assertTrue(status(sp, trial).equals("ready") && e.t.size() == 8, "trial ready " + e.t);
            // 4. 보고 → 나의 무기 (칼의 길) → 다음 단계 (하늬) 를 바로 받음
            QuestTalk.talkLoop(sp, bran, null);
            advance(h, sp, "완료 보고");
            advance(h, sp, "확인");
            h.assertTrue(status(sp, trial).equals("done"), "trial done");
            // 2026-12-24 「나의 직업」 (무기 대신 직업 — 사용자 "초반 스토리 중에 무기 고르는거 있던데 그거부터 직업을 고르게"): 첫 직업 = 검사 → 칼 · 칼의 길
            advance(h, sp, "나의 직업");
            int jobs = QuestTalk.pickableJobs().size();
            for (int i = 0; i < 12 && Forms.pending(sp) && choices(sp).size() != jobs; i++) Forms.answer(sp, 0, null);
            h.assertTrue(jobs >= 5 && choices(sp).size() == jobs && dialogText(sp).contains("어떤 직업의 길을 걷겠나"), "job choices " + choices(sp));
            Forms.answer(sp, 0, null);
            h.assertTrue(dialogText(sp).replaceAll("§.", "").contains(QuestTalk.pickableJobs().get(0).name().replaceAll("§.", "") + "의 길을 걷겠나"), "confirm " + dialogText(sp));
            pick(h, sp, "가겠습니다");
            // 2026-12-24 직업을 고른 뒤: 「좋다 … 의 길이다」 장들 → 퀘스트 완료 (알겠습니다) → 대화 끝 (확인 · 대화 끝내기가 있으면 그것)
            for (int i = 0; i < 30 && Forms.pending(sp); i++) {
                List<String> cs = choices(sp);
                int k = 0;
                for (int j = 0; j < cs.size(); j++) {
                    if (cs.get(j).contains("확인") || cs.get(j).contains("알겠습니다") || cs.get(j).contains("대화 끝내기")) {
                        k = j;
                        break;
                    }
                }
                Forms.answer(sp, k, null);
            }
            h.assertFalse(Forms.pending(sp), "story flow ended");
            h.assertTrue(mmorpg.fabric.job.JobSystem.job(sp) != null && mmorpg.fabric.job.JobSystem.job(sp).id().equals(QuestTalk.pickableJobs().get(0).id()),
                    "job chosen " + mmorpg.fabric.job.JobSystem.job(sp));
            h.assertTrue(Quests.pathOf(sp).equals("sword") && "sword".equals(Props.get(sp, "rpg:main_path")), "path sword");
            h.assertTrue(trialCount(sp) == 0, "trial weapons taken back " + trialCount(sp));
            h.assertTrue(RpgGearTests.countIn(sp, RpgItems.byId("rpg:sword_iron_l0")) >= 1, "got the sword");
            String hanui = StoryQuests.stepId("c0", 10);
            h.assertTrue(status(sp, hanui).equals("active"), "next step from the same trainer " + status(sp, hanui));
            g = Quests.navGoal(sp);
            h.assertTrue(g != null && g.why().equals("talk") && "main_36".equals(g.npc()), "nav to Hanui " + g);
        } finally {
            Forms.HEADLESS.remove(sp.getUUID());
            harald.discard();
            nopsae.discard();
            bran.discard();
        }
        done(h, sp);
    }

    /**
     * 2026-12-21 새 메인 이야기 모양: 서장 ~ 4장 (11 · 10 · 12 · 11 · 16 = 60 단계), 앞 단계를 이어받음 · 레벨이 줄지 않음 · 주는 NPC · 보고받는 NPC ·
     * 말 걸기 대상이 메인 NPC · 처치 · 가져오기 대상이 몬스터 표에 · 보스가 보스 표에 · 대사, 새 NPC 33 ~ 51, 반복 의뢰 · 전설이 여는 단계
     */
    @GameTest(maxTicks = 20)
    public void mainArcsWithNewMonsters(GameTestHelper h) {
        int[] sizes = {11, 10, 12, 11, 16};
        mmorpg.core.Obj monsters = mmorpg.core.Rules.get().obj("MONSTERS");
        mmorpg.core.Obj bosses = mmorpg.core.Rules.get().obj("BOSSES");
        String prev = "";
        int lv = 0;
        int total = 0;
        for (int c = 0; c < sizes.length; c++) {
            String ch = StoryQuests.CHAPTERS.get(c).id();
            h.assertTrue(StoryQuests.chapterIds(ch).size() == sizes[c], ch + " steps " + StoryQuests.chapterIds(ch).size());
            for (String id : StoryQuests.chapterIds(ch)) {
                Quest q = Quests.getQuest(id);
                h.assertTrue(q != null && q.main && q.path.isEmpty(), id + " exists");
                h.assertTrue(q.requires.equals(prev) && q.minLevel >= lv, id + " requires " + q.requires + " (want " + prev + ") · level " + q.minLevel);
                h.assertTrue(!q.title.isEmpty() && (q.type.equals("choose") || !q.done.isEmpty()), id + " text");
                h.assertTrue(MainQuests.mainNpcByKey(q.giver) != null, id + " giver " + q.giver);
                h.assertTrue(MainQuests.mainNpcByKey(Quests.reportTo(q)) != null, id + " report to " + Quests.reportTo(q));
                switch (q.type) {
                    case "talk" -> h.assertTrue(MainQuests.mainNpcByKey(q.target) != null && !q.target.equals(q.giver), id + " talk target " + q.target);
                    case "kill", "collect" -> {
                        String mob = q.type.equals("kill") ? q.target.replace("rpg:", "") : q.target.replace("rpg:loot_", "");
                        h.assertTrue(monsters.objOrNull(mob) != null && q.count > 0, id + " " + q.type + " " + q.target);
                    }
                    case "boss" -> h.assertTrue(bosses.objOrNull(q.target) != null, id + " boss " + q.target);
                    case "scene", "try", "choose", "runes", "job" -> h.assertTrue(q.count >= 1, id + " " + q.type + " count");
                    default -> h.fail(id + " type " + q.type);
                }
                prev = id;
                lv = q.minLevel;
                total++;
            }
        }
        h.assertTrue(total == 60 && StoryQuests.finalId().equals(StoryQuests.stepId("c4", 16)), "60 steps · final " + StoryQuests.finalId());
        h.assertTrue(StoryQuests.firstMobStep("bandit").equals(StoryQuests.stepId("c1", 3)) && StoryQuests.bossStep("ymir").equals(StoryQuests.stepId("c4", 14)),
                "bandit step · ymir step");
        for (int n = 33; n <= 51; n++) h.assertTrue(MainQuests.mainNpcByNumber(n) != null, "main NPC " + n);
        Quest rep = Quests.getQuest(SideQuests.repeatId("scarecrow"));
        if (mmorpg.fabric.quest.QuestBoard.retiresInn()) h.assertTrue(rep == null, "inn repeat quests retired (게시판)"); // 2026-12-24
        else h.assertTrue(rep != null && rep.requires.equals(StoryQuests.firstMobStep("scarecrow")), "scarecrow repeat after " + (rep == null ? null : rep.requires));
        h.succeed();
    }

    /**
     * 2026-12-24 대장간 튜토리얼 (사용자 "초반에 금무기 주는거 이해가 안감 무기는 그냥 플레이어가 만들게 하셈 … 대장간 있는것도 알려줘"): 허수아비 킹 · 쌍둥이 전갈 단계의
     * 황금 무기 보상을 뺌 · 「대장간 찾아가기」 (군나르와 이야기) · 「첫 무기 만들기」 (대장간에서 무기를 만들면 바로 끝 — 보상 · 뽑기권) · 그림 안내서 쪽 열둘
     */
    @GameTest(maxTicks = 60)
    public void guideSmithyQuests(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Forms.HEADLESS.add(sp.getUUID());
        Quest king = Quests.getQuest(StoryQuests.bossStep("scarecrow_king"));
        Quest twins = Quests.getQuest(StoryQuests.bossStep("scorpions"));
        h.assertTrue(king != null && king.reward.weapon.isEmpty() && twins != null && twins.reward.weapon.isEmpty(),
                "no gold weapon rewards " + (king == null ? null : king.reward.weapon) + " " + (twins == null ? null : twins.reward.weapon));
        Quest a = Quests.getQuest(mmorpg.fabric.quest.GuideQuests.SMITHY);
        Quest b = Quests.getQuest(mmorpg.fabric.quest.GuideQuests.FORGE);
        h.assertTrue(a != null && a.type.equals("talk") && a.target.equals("main_9") && b != null && b.type.equals("scene") && b.count == 1, "guide quest defs");
        h.assertTrue(QuestText.titleOf(a, "").contains("튜토리얼"), "tagged " + QuestText.titleOf(a, ""));
        // 2026-12-28 사용자 "대장장이한테 말거는 퀘스트 안깨짐": 군나르가 주고 군나르에게 가는 퀘스트 — 말을 걸면 완료 보고가 보이고 끝남 (예전에는 「진행 중」 만)
        mmorpg.fabric.quest.GuideQuests.startSmithy(sp);
        h.assertTrue(Quests.statusOf(sp, a).equals("active"), "smithy accepted " + Quests.statusOf(sp, a));
        Mannequin gunnar = mainNpc(h, "main_9", new Vec3(1.5, 2, 2.5));
        QuestTalk.talkLoop(sp, gunnar, null);
        nextPages(sp);
        h.assertTrue(choices(sp).stream().anyMatch(c -> c.contains("대장간 찾아가기") && c.contains("완료 보고")) && choices(sp).stream().noneMatch(c -> c.contains("진행 중")),
                "turn-in offered " + choices(sp));
        pick(h, sp, "대장간 찾아가기");
        h.assertTrue(Quests.statusOf(sp, a).equals("done"), "smithy done by talking " + Quests.statusOf(sp, a));
        Forms.close(sp);
        gunnar.discard();
        mmorpg.fabric.quest.GuideQuests.startForge(sp);
        h.assertTrue(Quests.statusOf(sp, b).equals("active"), "forge accepted " + Quests.statusOf(sp, b));
        int money = Inv.money(sp);
        mmorpg.fabric.smith.Smith.onCrafted.accept(sp, ItemStack.EMPTY);
        h.runAfterDelay(20, () -> {
            h.assertTrue(Quests.statusOf(sp, b).equals("done") && Inv.money(sp) == money + b.reward.emerald, "first weapon done · silver " + Quests.statusOf(sp, b));
            // 그림 안내서: 목록의 쪽 열둘 = 쪽 정의 열둘 (바탕 그림 book/book_<쪽>)
            h.assertTrue(mmorpg.fabric.quest.HelpBook.PAGES.size() == 12, "book pages " + mmorpg.fabric.quest.HelpBook.PAGES.size());
            for (mmorpg.fabric.quest.HelpBook.Page p : mmorpg.fabric.quest.HelpBook.PAGES) {
                h.assertTrue(p.bg().file.equals("book/book_" + p.id()) && !p.lines().isEmpty() && mmorpg.fabric.quest.HelpBook.page(p.id()) == p, "page " + p.id());
            }
            Forms.HEADLESS.remove(sp.getUUID());
            done(h, sp);
        });
    }

    /**
     * 2026-12-24 의뢰 게시판 (QuestBoard — 사용자 "반복퀘는 게시판에 2개씩만 … 나머지는 휘발성 … 반복퀘는 보상이 짜고 10분에 한번"): 게시판마다 반복 의뢰 둘,
     * 반복 의뢰는 한 번 의뢰보다 짬 · 받기 → 전리품 → 보고 → 10분 기다림 · 경험치 제한 (그 몬스터 xpUntil), 한 번 의뢰는 끝내면 게시판에서 빠짐, 보스 의뢰는 골드 · 룬 뽑기권.
     * (예전 여관 주인의 반복 의뢰는 거둠 — QuestBoard.retiresInn)
     */
    @GameTest(maxTicks = 60)
    public void repeatQuestUnlocks(GameTestHelper h) {
        ServerPlayer sp = player(h);
        try {
            h.assertTrue(QuestBoard.retiresInn() && Quests.getQuest(SideQuests.repeatId("scarecrow")) == null, "inn repeat quests retired");
            QuestBoard.Board b = QuestBoard.board("harvest");
            h.assertTrue(b != null && b.quests().size() == 6, "harvest board 6 quests " + (b == null ? null : b.quests()));
            for (QuestBoard.Board x : QuestBoard.boards()) {
                int reps = 0;
                for (String id : x.quests()) {
                    Quest q = Quests.getQuest(id);
                    h.assertTrue(q != null && QuestBoard.isBoard(q) && QuestText.giverName(q).equals(x.name()), "board quest " + id);
                    if (q.repeat) reps++;
                }
                h.assertTrue(reps == 2, x.island() + " two repeat quests " + reps);
            }
            Quest once = Quests.getQuest(QuestBoard.ID_PREFIX + "harvest_1");
            Quest rep = Quests.getQuest(QuestBoard.ID_PREFIX + "harvest_5");
            Quest boss = Quests.getQuest(QuestBoard.ID_PREFIX + "harvest_4");
            h.assertTrue(once != null && once.type.equals("kill") && once.target.equals("rpg:scarecrow") && !once.repeat, "once: scarecrow kill");
            h.assertTrue(rep != null && rep.type.equals("collect") && rep.target.equals("rpg:loot_scarecrow") && rep.repeat, "repeat: straw");
            h.assertTrue(boss != null && boss.type.equals("boss") && boss.target.equals("scarecrow_king") && boss.reward.gold > 0 && !boss.reward.items.isEmpty(),
                    "boss: gold · ticket");
            h.assertTrue(rep.reward.xpPoints < once.reward.xpPoints && rep.reward.emerald < once.reward.emerald && once.reward.xpPoints < boss.reward.xpPoints,
                    "repeat stingy " + rep.reward.xpPoints + " < " + once.reward.xpPoints + " < " + boss.reward.xpPoints);
            sp.setExperienceLevels(1);
            RpgPlayers.checkLevelUp(sp);
            h.assertTrue(Quests.statusOf(sp, once).equals("available") && Quests.statusOf(sp, rep).equals("available"), "available at 1");
            // 반복: 받기 → 전리품 → 보고 → 10분
            h.assertTrue(QuestBoard.accept(sp, rep), "accept repeat");
            Inv.give(sp, new ItemStack(GearItems.byId("rpg:loot_scarecrow"), rep.count));
            h.assertTrue(Quests.statusOf(sp, rep).equals("ready"), "repeat ready " + Quests.statusOf(sp, rep));
            int money = Inv.money(sp);
            h.assertTrue(QuestBoard.turnIn(sp, rep), "turn in repeat");
            h.assertTrue(RpgGearTests.countIn(sp, GearItems.byId("rpg:loot_scarecrow")) == 0 && Inv.money(sp) == money + rep.reward.emerald, "loot taken · silver");
            long left = QuestBoard.cooldownLeftSec(sp, rep);
            h.assertTrue(Quests.statusOf(sp, rep).equals("locked") && Quests.lockReason(sp, rep).equals("cooldown") && left > 590 && left <= 600, "10 min cooldown " + left);
            QuestBoard.clearCooldowns(sp);
            h.assertTrue(Quests.statusOf(sp, rep).equals("available"), "available again");
            // 한 번: 끝내면 게시판에서 빠짐
            h.assertTrue(QuestBoard.accept(sp, once), "accept once");
            Quests.stateOf(sp).get(once.id).n = once.count;
            Quests.saveState(sp);
            h.assertTrue(Quests.statusOf(sp, once).equals("ready"), "once ready " + Quests.statusOf(sp, once));
            h.assertTrue(QuestBoard.turnIn(sp, once) && Quests.statusOf(sp, once).equals("done") && !BoardWindow.visible(sp, b).contains(once), "once leaves the board");
            h.assertTrue(BoardWindow.visible(sp, b).contains(rep), "repeat stays");
            // 경험치 제한: 최고 레벨이 xpUntil (8) 이상이면 경험치 없음
            sp.setExperienceLevels(10);
            RpgPlayers.checkLevelUp(sp);
            Quest.Reward rw = QuestRewards.rewardFor(sp, rep);
            h.assertTrue(rw.xpPoints == 0 && rw.capped.equals("scarecrow"), "xp capped " + rw.xpPoints);
            // 세계의 게시판을 누르는 상자: Polymer 의 우클릭 메서드를 하나 이상 덮어야 열림 (26.3 판의 메서드 꼴을 기록에 남김)
            java.util.List<String> sigs = new java.util.ArrayList<>();
            boolean covered = false;
            for (java.lang.reflect.Method m : eu.pb4.polymer.virtualentity.api.elements.VirtualElement.InteractionHandler.class.getMethods()) {
                sigs.add(m.getName() + java.util.Arrays.toString(m.getParameterTypes()));
                if (!m.getName().startsWith("interact")) continue;
                try {
                    covered |= QuestBoard.Click.class.getMethod(m.getName(), m.getParameterTypes()).getDeclaringClass() == QuestBoard.Click.class;
                } catch (NoSuchMethodException e) {
                    // 없는 꼴
                }
            }
            mmorpg.fabric.Mmorpg.LOG.info("[test] InteractionHandler methods: {}", sigs);
            h.assertTrue(covered, "board click covers a right-click method " + sigs);
            mmorpg.fabric.Mmorpg.LOG.info("[test] quest board: {} boards · repeat cooldown {}s", QuestBoard.boards().size(), left);
        } finally {
            QuestBoard.clearCooldowns(sp);
        }
        done(h, sp);
    }

    /**
     * 큰 보상 · 연출: 전설 퀘스트 (비요른의 방패 — 전설 무기 · 렙제 알림), 왕실 마지막 (길에 맞는 초월 갑옷 한 벌 · 고급 뽑기권), 초월 보스 전설 (칭호 · 보스 재료).
     * (2026-12-21 예전 이야기의 끝 「영웅의 귀환」 은 새 이야기 4장 「고개 너머」 로 — mainArcsWithNewMonsters)
     */
    @GameTest(maxTicks = 40)
    public void finaleRewardsAndFx(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Mannequin hakon = mainNpc(h, "main_6", new Vec3(3.5, 2, 3.5));
        Mannequin sigrid = mainNpc(h, SideQuests.ROYAL_GIVER, new Vec3(5.5, 2, 3.5));
        Forms.HEADLESS.add(sp.getUUID());
        try {
            String legend = MainQuests.legendId("shield", "hero");
            String royal = SideQuests.royalId(SideQuests.ROYAL_STEPS);
            String surtr = SideQuests.transcendLegendId("surtr");
            Props.set(sp, "rpg:main_path", "shield");
            Props.set(sp, "rpg:qs", "{\"" + legend + "\":{\"s\":\"a\",\"n\":43,\"c\":0,\"o\":[40,3]},\"" + royal + "\":{\"s\":\"a\",\"n\":1,\"c\":0},\"" + surtr
                    + "\":{\"s\":\"a\",\"n\":1,\"c\":0}}");
            Quests.forgetQuestPlayer(sp.getUUID());
            h.assertTrue(status(sp, legend).equals("ready") && status(sp, royal).equals("ready") && status(sp, surtr).equals("ready"), "ready");
            // 1. 비요른의 방패 (수호 기사 하콘)
            QuestTalk.talkLoop(sp, hakon, null);
            h.assertTrue(dialogText(sp).contains("뒤에 선 이들을 위한 것"), "mentor greeting " + dialogText(sp));
            pick(h, sp, "비요른의 방패");
            nextPages(sp);
            h.assertTrue(dialogText(sp).contains("레벨 30부터 쓸 수 있음"), "level note " + dialogText(sp));
            pick(h, sp, "확인");
            h.assertFalse(Forms.pending(sp), "legend done");
            h.assertTrue(RpgGearTests.countIn(sp, RpgItems.byId("rpg:shield_abyss_l30")) == 1 && status(sp, legend).equals("done"), "legend weapon");
            // 2. 왕실 마지막 → 이어서 초월 보스 전설 (왕녀 시그리드)
            int money = Inv.money(sp);
            QuestTalk.talkLoop(sp, sigrid, null);
            pick(h, sp, "서리 거인의 왕관");
            nextPages(sp);
            // 2026-12-10 방패의 길 (체력 계열): 생명이 초월인 30 ~ 40렙 섬이 없어 불 나라 섬 생존 계열의 초월 세트 「방패 성벽」 (결계)
            h.assertTrue(dialogText(sp).contains(mmorpg.fabric.quest.QuestText.royalArmorName("vit")) && dialogText(sp).contains("결계"), "royal reward " + dialogText(sp));
            pick(h, sp, "확인");
            pick(h, sp, "무스펠의 불꽃 거인");
            nextPages(sp);
            h.assertTrue(dialogText(sp).contains("레바테인") || dialogText(sp).contains("퀘스트 완료"), "surtr done " + dialogText(sp));
            pick(h, sp, "확인");
            h.assertFalse(Forms.pending(sp), "royal flow ended " + choices(sp));
            for (String piece : mmorpg.core.ArmorGear.PIECES) {
                mmorpg.core.ArmorGear.Def d = mmorpg.core.ArmorGear.rewardDef("vit", 40, piece); // 2026-12-10 체력 계열 → 40렙 이하 가장 높은 섬의 생존 계열 초월 세트
                h.assertTrue(d != null && d.concept().equals("shield") && d.island().equals("shieldwall") && RpgGearTests.countIn(sp, GearItems.armorItem(d)) == 1, "royal vit → shield " + piece);
            }
            for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
                mmorpg.core.ArmorGear.Worn w = mmorpg.fabric.gear.ArmorData.worn(sp.getInventory().getItem(i));
                if (w != null) h.assertTrue(w.grade().equals("transcend") && w.subs().size() == 4, "royal armor transcend · 4 subs " + w.def().id());
            }
            h.assertTrue(Inv.money(sp) == money + 64 + 128, "emerald " + Inv.money(sp));
            h.assertTrue(RpgGearTests.countIn(sp, GearItems.byId("rpg:laevateinn_shard")) == 2 && RpgGearTests.countIn(sp, GearItems.byId("rpg:muspel_heart")) == 1,
                    "surtr materials");
            h.assertTrue(status(sp, royal).equals("done") && status(sp, surtr).equals("done"), "royal · surtr done");
        } finally {
            Forms.HEADLESS.remove(sp.getUUID());
            hakon.discard();
            sigrid.discard();
        }
        done(h, sp);
    }

    // ------------------------------------------------------------ 저장

    /** 퀘스트 정의 (세계 속성 — 애드온과 같은 JSON) · 플레이어 진행 · 길 안내 (플레이어 속성) 를 다시 읽어도 같음, 들어 있는 퀘스트는 저장 · 삭제로 안 바뀜 */
    @GameTest(maxTicks = 40)
    public void questSaveReload(GameTestHelper h) {
        ServerPlayer sp = player(h);
        MinecraftServer server = h.getLevel().getServer();
        Mannequin giver = npc(h, new Vec3(3.5, 2, 3.5), "기록관");
        Forms.HEADLESS.add(sp.getUUID());
        String id = null;
        try {
            String key = NpcData.key(giver);
            Quest q = quest(key, "저장 시험", "kill", "rpg:gulon", 3);
            q.targetName = "굴론";
            q.repeat = true;
            q.minLevel = 0;
            q.reward.weapon = "sword_l10_rare";
            q.reward.item = new Quest.RewardItem("minecraft:diamond", 2, "다이아몬드", "§b빛나는 돌");
            Quest saved = Quests.saveQuest(q);
            id = saved.id;
            String raw = Props.world(server, "rpg:quest:" + id);
            JsonObject j = JsonParser.parseString(raw).getAsJsonObject();
            h.assertTrue(j.get("id").getAsString().equals(id) && j.get("count").getAsInt() == 3 && j.get("repeat").getAsBoolean()
                    && j.getAsJsonObject("reward").getAsJsonObject("item").get("nameTag").getAsString().equals("§b빛나는 돌")
                    && j.getAsJsonObject("reward").get("weapon").getAsString().equals("sword_l10_rare"), "stored json " + raw);
            Quests.reload();
            Quest back = Quests.getQuest(id);
            h.assertTrue(back != null && back != saved && back.toJson().equals(saved.toJson()), "reloaded " + (back == null ? null : back.toJson()));
            // 편집: 복사본을 고쳐 저장 (수는 범위 안으로)
            Quest edit = back.copy();
            edit.title = "고친 이름";
            edit.count = 99999;
            Quest e2 = Quests.saveQuest(edit);
            h.assertTrue(e2.id.equals(id) && e2.count == 10000 && Quests.getQuest(id).title.equals("고친 이름"), "edited " + e2.toJson());
            // 들어 있는 퀘스트는 저장 · 삭제로 바뀌지 않음
            String first = StoryQuests.stepId("c0", 1);
            Quest mq = Quests.getQuest(first).copy();
            mq.title = "바꾸면 안 됨";
            Quests.saveQuest(mq);
            Quests.deleteQuest(first);
            h.assertTrue(Quests.getQuest(first) != null && Quests.getQuest(first).title.equals("둥근 왕좌"), "builtin unchanged");
            // 플레이어 진행 · 길 안내 저장 → 다시 읽기
            QuestTalk.talkLoop(sp, giver, null);
            pick(h, sp, "고친 이름");
            pick(h, sp, "수락하기");
            String qs = Props.get(sp, "rpg:qs");
            h.assertTrue(qs != null && qs.contains("\"" + id + "\":{\"s\":\"a\",\"n\":0,\"c\":0}"), "state json " + qs);
            Quests.setNavOff(sp, true);
            h.assertTrue(("{\"off\":1,\"q\":\"" + id + "\"}").equals(Props.get(sp, "rpg:nav")), "nav json " + Props.get(sp, "rpg:nav"));
            Quests.forgetQuestPlayer(sp.getUUID());
            h.assertTrue(Quests.stateOf(sp).get(id).active() && Quests.navOf(sp).off() && Quests.navOf(sp).q().equals(id), "state reloaded");
            h.assertTrue(Quests.navGoal(sp) == null, "nav off → no goal");
            Quests.setNavOff(sp, false);
            h.assertTrue(Quests.navGoal(sp) != null && Quests.navGoal(sp).why().equals("hunt") && "gulon".equals(Quests.navGoal(sp).mob()), "hunt gulon " + Quests.navGoal(sp));
            // 기록 초기화 (/questreset)
            Quests.resetQuests(sp);
            // 2026-12-21 옮긴 표시 (_mig_story) 만 남음 — 다시 읽어도 예전 기록을 다시 옮기지 않게
            h.assertTrue(Quests.stateOf(sp).keySet().equals(java.util.Set.of(StoryMigrate.KEY)) && Quests.pathOf(sp).isEmpty(), "reset " + Quests.stateOf(sp).keySet());
            Quests.deleteQuest(id);
            h.assertTrue(Quests.getQuest(id) == null && Props.world(server, "rpg:quest:" + id) == null, "deleted");
            id = null;
        } finally {
            Forms.HEADLESS.remove(sp.getUUID());
            if (id != null) Quests.deleteQuest(id);
            giver.discard();
        }
        done(h, sp);
    }

    // ------------------------------------------------------------ 보스 · 전설의 시련 · 전리품

    /** 보스 처치 (5단계 보스가 부름) → 보스 퀘스트 · 전설의 시련 보스 목표, RPG 몬스터 처치 (종류 ID 훅) → 시련의 처치 목표 */
    @GameTest(maxTicks = 40)
    public void bossKillAndTrial(GameTestHelper h) {
        ServerPlayer sp = player(h);
        String bossStep = StoryQuests.bossStep("scarecrow_king");
        String legend = MainQuests.legendId("sword", "transcend");
        Props.set(sp, "rpg:main_path", "sword");
        Props.set(sp, "rpg:qs", "{\"" + bossStep + "\":{\"s\":\"a\",\"n\":0,\"c\":0},\"" + legend + "\":{\"s\":\"a\",\"n\":0,\"c\":0,\"o\":[0,0,0,0,0,0,0,0,0]}}");
        Quests.forgetQuestPlayer(sp.getUUID());
        Quest boss = Quests.getQuest(bossStep);
        Quest trial = Quests.getQuest(legend);
        h.assertTrue(boss.type.equals("boss") && boss.target.equals("scarecrow_king") && trial.type.equals("trial") && trial.goals.size() == 9, "defs");
        h.assertTrue(Quests.statusOf(sp, boss).equals("active"), "boss active");
        Quests.NavGoal g = Quests.goalOf(sp, trial);
        h.assertTrue(g != null && g.why().equals("hunt") && g.mobs().equals(List.of("draugr", "frost_wolf", "troll", "frost_giant")) && g.count() == 40,
                "trial goal (9단계: 북쪽 새 몬스터도) " + g);
        QuestSystem.onBossKilled("scarecrow_king", List.of(sp));
        h.assertTrue(Quests.statusOf(sp, boss).equals("ready"), "boss ready");
        h.assertTrue(Quests.trialCounts(sp, trial).get(1) == 1, "trial boss goal " + Quests.trialCounts(sp, trial));
        h.assertTrue(Quests.objectiveOf(sp, trial).contains("보스 8종 각 1번 1/8"), Quests.objectiveOf(sp, trial));
        QuestSystem.onBossKilled("scarecrow_king", List.of(sp)); // 같은 보스는 한 번만 셈
        h.assertTrue(Quests.trialCounts(sp, trial).get(1) == 1 && Quests.stateOf(sp).get(boss.id).n == 1, "no double count");
        // RPG 몬스터 처치 (5단계 몬스터: 종류 ID 를 rpg:<키> 로 — 여기서는 좀비를 드라우그로 봄)
        Zombie z = zombie(h, 1.5, 4.5, 1F);
        Function<Entity, String> prev = Quests.entityType;
        Quests.entityType = e -> e == z ? "rpg:draugr" : prev.apply(e);
        try {
            hurt(h, z, sp.damageSources().playerAttack(sp), 50F);
        } finally {
            Quests.entityType = prev;
        }
        h.assertTrue(Quests.trialCounts(sp, trial).get(0) == 1, "trial kill goal " + Quests.trialCounts(sp, trial));
        h.assertTrue(Quests.stateOf(sp).get(trial.id).n == 2, "trial total " + Quests.stateOf(sp).get(trial.id).n);
        done(h, sp);
    }

    /**
     * 2026-11-28 나라 의뢰 (사용자 "번개의 나라 … 거기 가서 퀘스트 받게 하게 해도 됨"): 나라 둘 × 아홉 단계 — 앞 단계를 끝내야 열림 · 레벨이 줄지 않음 ·
     * 주는 NPC 와 말 걸기 대상이 메인 NPC (17 ~ 22) · 처치 · 전리품 대상이 몬스터 · 보스는 보스 표에 있음 · 마지막 단계 하나. 대화: 10렙이면 고헤이 대화창에 인사와
     * "(레벨 20)", 20렙에 받아 히비키에게 전하면 끝나고 둘째 단계가 열림.
     */
    /**
     * 2026-12-19 5장 「물러서지 않는 불」 (메인 이야기 — 사용자 "메인 이야기 끝 + 40렙"): 1단계는 내 길의 메인 퀘스트 마지막 단계 뒤 (길이 없는 새 사람은 잠김 —
     * 까닭 requires) · 머리표 [메인] · 5단계 = 신의 시험 포르티아 (이야기 잠금 글 "메인 이야기") · 7단계 = 2차 전직 (advance) · 9단계 = 끝 (ㄳ — 티아 → 가르둔)
     */
    @GameTest(maxTicks = 40)
    public void ch5StoryGate(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Quest q1 = Quests.getQuest(SideQuests.nationId("ch5", 1));
        h.assertTrue(q1 != null && q1.requires.equals(StoryQuests.finalId()) && q1.minLevel == 40 && q1.giver.equals("main_23"), "5-1 after the main story (4장 끝) · 40 · Gardun");
        h.assertTrue(status(sp, q1.id).equals("locked") && Quests.lockReason(sp, q1).equals("requires"), "fresh player: locked by the main story (" + status(sp, q1.id) + ")");
        h.assertTrue(QuestText.tagOf(q1).contains("[메인]"), "main tag " + QuestText.tagOf(q1));
        String[] t = SideQuests.trialStep("fortia");
        h.assertTrue(t != null && t[0].equals(SideQuests.nationId("ch5", 5)) && t[2].equals("성지의 맞짱"), "fortia trial step " + (t == null ? "none" : String.join(" · ", t)));
        h.assertTrue(SideQuests.trialLocked(sp, "fortia"), "fortia locked before 5-5");
        String why = mmorpg.fabric.boss.BossFields.storyLockText.apply("fortia");
        h.assertTrue(why != null && why.contains("메인 이야기") && why.contains("성지의 맞짱"), "lock text " + why);
        String[] w = SideQuests.trialStep("surtr_wall");
        String wwhy = mmorpg.fabric.boss.BossFields.storyLockText.apply("surtr_wall");
        h.assertTrue(w != null && w[0].equals(SideQuests.nationId("ch5", 8)) && SideQuests.trialLocked(sp, "surtr_wall") && SideQuests.trialStep("surtr") == null
                && wwhy != null && wwhy.contains("이 싸움은") && wwhy.contains("다시, 성벽 위에서"), "surtr_wall story lock (5-8) · " + wwhy);
        Quest q7 = Quests.getQuest(SideQuests.nationId("ch5", 7));
        h.assertTrue(q7 != null && q7.type.equals("advance") && Quests.progressOf(sp, q7) == 0, "5-7 advance (no job yet)");
        Quest q9 = Quests.getQuest(SideQuests.nationId("ch5", 9));
        h.assertTrue(q9 != null && q9.finale && q9.giver.equals("main_24") && q9.target.equals("main_23"), "5-9 ㄳ: Tia → Gardun");
        org.slf4j.LoggerFactory.getLogger("mmorpg-quest-test").info("[quest-test] OK ch5: after the main story · [메인] · fortia locked until 5-5 · advance · ㄳ");
        RpgGearTests.done(h, sp);
    }

    /**
     * 2026-12-19 6장 「맹세」 (메인 이야기 — 사용자 "전초기지부터 다"): 1단계는 5장 끝 (ㄳ) 뒤 · 50렙 · 보르길드 · 2 · 3단계는 이야기 자리 목표 (scene — 연출 코드가
     * Quests.sceneStep 으로 채움, 받지 않았으면 셈 없음 · 길 안내는 자리) · 5단계 = 길목의 공허 기사 (이야기 잠금) · 6단계 = 끝 (맹세 — 시그리드 → 하랄) · NPC 27 ~ 29
     */
    @GameTest(maxTicks = 40)
    public void ch6StoryGate(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Quest q1 = Quests.getQuest(SideQuests.nationId("ch6", 1));
        h.assertTrue(q1 != null && q1.requires.equals(SideQuests.nationId("ch5", 9)) && q1.minLevel == 50 && q1.giver.equals("main_27"), "6-1 after ㄳ · 50 · Borgild");
        h.assertTrue(status(sp, q1.id).equals("locked") && Quests.lockReason(sp, q1).equals("requires"), "fresh player: locked (" + status(sp, q1.id) + ")");
        h.assertTrue(QuestText.tagOf(q1).contains("[메인]"), "main tag " + QuestText.tagOf(q1));
        for (int n = 27; n <= 29; n++) h.assertTrue(MainQuests.mainNpcByNumber(n) != null, "main NPC " + n);
        Quest q2 = Quests.getQuest(SideQuests.nationId("ch6", 2));
        Quest q3 = Quests.getQuest(SideQuests.nationId("ch6", 3));
        h.assertTrue(q2 != null && q2.type.equals("scene") && q2.count == 8 && q3 != null && q3.type.equals("scene") && q3.count == 1, "6-2 · 6-3 scene goals");
        h.assertTrue(Quests.sceneStep(sp, q2.id, 1) == -1, "no count before taking 6-2");
        Quests.stateOf(sp).put(q2.id, new Quest.Entry("a", 0, 0));
        h.assertTrue(Quests.sceneStep(sp, q2.id, 1) == 1 && status(sp, q2.id).equals("active"), "6-2 one of eight");
        h.assertTrue(Quests.sceneStep(sp, q2.id, 9) == 8 && status(sp, q2.id).equals("ready"), "6-2 full (capped)");
        h.assertTrue(Quests.sceneStep(sp, q2.id, 1) == -1, "no count past full");
        h.assertTrue(QuestText.objectiveText(q2, 3.0).contains("3/8"), "objective " + QuestText.objectiveText(q2, 3.0));
        Quests.stateOf(sp).remove(q2.id);
        String[] t = SideQuests.trialStep("void_knight_pass");
        String why = mmorpg.fabric.boss.BossFields.storyLockText.apply("void_knight_pass");
        h.assertTrue(t != null && t[0].equals(SideQuests.nationId("ch6", 5)) && t[2].equals("다시, 그 길목") && SideQuests.trialLocked(sp, "void_knight_pass")
                && SideQuests.trialStep("void_knight") == null && why != null && why.contains("이 싸움은"), "void_knight_pass story lock (6-5) · " + why);
        Quest q6 = Quests.getQuest(SideQuests.nationId("ch6", 6));
        h.assertTrue(q6 != null && q6.finale && q6.giver.equals("main_29") && q6.target.equals("main_28"), "6-6 맹세: Sigrid → Haral");
        org.slf4j.LoggerFactory.getLogger("mmorpg-quest-test").info("[quest-test] OK ch6: after ㄳ · scene goals · knight story lock · 맹세");
        RpgGearTests.done(h, sp);
    }

    /**
     * 2026-12-20 7장 「망자의 여왕」 (사용자 "7-1 ~ 7-7 다"): 1단계는 6장 끝 (맹세) 뒤 · 55렙 · 하랄 (다리 앞) · 이야기 자리 목표 넷 (다리 물결 · 뿔 · 신전 문 · 등을 맞댐) ·
     * 4단계 = 이야기 헬 (hel_story — 필드 헬 제단의 갈래: 7-4 를 진행 중일 때만, 필드 헬은 잠기지 않음) · 7단계 = 끝 (헬 → 하랄) · NPC 30 ~ 32
     */
    @GameTest(maxTicks = 40)
    public void ch7StoryGate(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Quest q1 = Quests.getQuest(SideQuests.nationId("ch7", 1));
        h.assertTrue(q1 != null && q1.requires.equals(SideQuests.nationId("ch6", 6)) && q1.minLevel == 55 && q1.giver.equals("main_31"), "7-1 after 맹세 · 55 · Haral");
        h.assertTrue(status(sp, q1.id).equals("locked"), "fresh player: locked (" + status(sp, q1.id) + ")");
        for (int n = 30; n <= 32; n++) h.assertTrue(MainQuests.mainNpcByNumber(n) != null, "main NPC " + n);
        for (int s : new int[] {1, 2, 3, 6}) {
            Quest q = Quests.getQuest(SideQuests.nationId("ch7", s));
            h.assertTrue(q != null && q.type.equals("scene") && q.count >= 1, "7-" + s + " scene goal");
        }
        String[] t = SideQuests.trialStep("hel_story");
        h.assertTrue(t != null && t[0].equals(SideQuests.nationId("ch7", 4)) && t[2].equals("예언의 마지막 줄") && SideQuests.trialStep("hel") == null
                && !SideQuests.trialLocked(sp, "hel"), "hel_story step 7-4 · field hel open");
        mmorpg.core.Obj hs = mmorpg.fabric.boss.Arena.BOSSES.objOrNull("hel_story");
        h.assertTrue(hs != null && mmorpg.fabric.boss.Bosses.isStoryEnd(hs) && hs.num("hp") < 400000 && hs.obj("claw").num("damage") < 600
                && hs.obj("phase2").num("at") == 0.5 && mmorpg.fabric.boss.Bosses.module("hel_story") != null, "hel_story weaker · ends at phase 2");
        // 갈래: 7-4 를 진행 중일 때만 이야기 헬
        mmorpg.fabric.boss.Arena.Altar fake = new mmorpg.fabric.boss.Arena.Altar("hel", "minecraft:overworld", 0, 0, 0, true, 0);
        h.assertTrue(mmorpg.fabric.boss.Bosses.keyFor(sp, fake).equals("hel"), "variant: hel before 7-4");
        Quest q4 = Quests.getQuest(SideQuests.nationId("ch7", 4));
        Quests.stateOf(sp).put(q4.id, new Quest.Entry("a", 0, 0));
        h.assertTrue(mmorpg.fabric.boss.Bosses.keyFor(sp, fake).equals("hel_story"), "variant: hel_story while 7-4");
        Quests.stateOf(sp).remove(q4.id);
        Quest q7 = Quests.getQuest(SideQuests.nationId("ch7", 7));
        h.assertTrue(q7 != null && q7.finale && q7.giver.equals("main_32") && q7.target.equals("main_31"), "7-7 30년 만의 인사: Hel → Haral");
        org.slf4j.LoggerFactory.getLogger("mmorpg-quest-test").info("[quest-test] OK ch7: after 맹세 · scene goals · hel_story variant · 30년 만의 인사");
        RpgGearTests.done(h, sp);
    }

    /**
     * 2026-12-27 8장 「아버지」 (사용자 "우리 헬까지만 넣었으니깐 로키를 넣자 스토리도 넣고"): 1단계는 7장 끝 (30년 만의 인사) 뒤 · 58렙 · 헬 (틈 앞) · 거수 처치 · 공허 수정 ·
     * 이야기 자리 목표 둘 (막이 오른다 · 아는 얼굴들) · 5단계 = 이야기 로키 (loki_story — 무대 원의 갈래: 8-5 를 진행 중일 때만) · 보상 한정 룬 · 6단계 = 끝 (헬 → 하랄).
     * 무대 원 (loki) 의 도전 창은 8-3 · 8-4 를 진행 중이면 뜨지 않음 · 주간 레이드는 8장을 마친 사람만
     */
    @GameTest(maxTicks = 40)
    public void ch8StoryGate(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Quest q1 = Quests.getQuest(SideQuests.nationId("ch8", 1));
        h.assertTrue(q1 != null && q1.requires.equals(SideQuests.nationId("ch7", 7)) && q1.minLevel == 58 && q1.giver.equals("main_32") && q1.type.equals("kill"),
                "8-1 after 30년 만의 인사 · 58 · Hel · kill");
        h.assertTrue(status(sp, q1.id).equals("locked"), "fresh player: locked (" + status(sp, q1.id) + ")");
        Quest q2 = Quests.getQuest(SideQuests.nationId("ch8", 2));
        h.assertTrue(q2 != null && q2.type.equals("collect") && q2.target.equals("rpg:loot_void_behemoth"), "8-2 collect void crystals " + (q2 == null ? null : q2.target));
        for (int s : new int[] {3, 4}) {
            Quest q = Quests.getQuest(SideQuests.nationId("ch8", s));
            h.assertTrue(q != null && q.type.equals("scene") && q.count >= 1, "8-" + s + " scene goal");
        }
        Quest q5 = Quests.getQuest(SideQuests.nationId("ch8", 5));
        h.assertTrue(q5 != null && q5.type.equals("boss") && q5.target.equals("loki_story") && q5.minLevel == 60, "8-5 boss loki_story");
        boolean rune = false;
        for (Quest.RewardItem it : q5.reward.items) if ("rpg:rune_trick_transcend".equals(it.id)) rune = true;
        h.assertTrue(rune, "8-5 reward: 속이는 자의 기록");
        Quest q6 = Quests.getQuest(SideQuests.nationId("ch8", 6));
        h.assertTrue(q6 != null && q6.finale && q6.giver.equals("main_32") && q6.target.equals("main_31"), "8-6 보는 이들: Hel → Haral");
        mmorpg.core.Obj ls = mmorpg.fabric.boss.Arena.BOSSES.objOrNull("loki_story");
        h.assertTrue(ls != null && mmorpg.fabric.boss.Bosses.isStoryEnd(ls) && ls.num("hp") < 100000 && ls.objOrNull("coop") == null && ls.objOrNull("faces") == null
                && mmorpg.fabric.boss.Bosses.module("loki_story") != null, "loki_story weaker · no co-op · storyEnd");
        // 갈래: 8-5 를 진행 중일 때만 이야기 로키
        mmorpg.fabric.boss.Arena.Altar stage = new mmorpg.fabric.boss.Arena.Altar("loki", "minecraft:the_end", 0, 120, 720, true, 0);
        h.assertTrue(mmorpg.fabric.boss.Bosses.keyFor(sp, stage).equals("loki"), "variant: raid loki before 8-5");
        Quests.stateOf(sp).put(q5.id, new Quest.Entry("a", 0, 0));
        h.assertTrue(mmorpg.fabric.boss.Bosses.keyFor(sp, stage).equals("loki_story"), "variant: loki_story while 8-5");
        // 주간 레이드 잠금이 8-5 이야기 싸움을 막지 않음 (재사용 대기 키가 갈래 키)
        mmorpg.fabric.boss.BossCooldowns.start(sp, "loki", 3600);
        h.assertTrue(mmorpg.fabric.boss.Bosses.waitOf(sp, stage) == 0, "weekly raid lock does not block the story fight " + mmorpg.fabric.boss.Bosses.waitOf(sp, stage));
        Quests.stateOf(sp).remove(q5.id);
        h.assertTrue(mmorpg.fabric.boss.Bosses.waitOf(sp, stage) > 3000, "raid lock blocks the raid " + mmorpg.fabric.boss.Bosses.waitOf(sp, stage));
        mmorpg.fabric.boss.BossCooldowns.clear(sp, null);
        // 8-3 진행 중: 무대 원의 도전 창 없음 (꼭두각시 물결이 그 자리에서) · 틈에 들어갈 수 있음
        Quest q3 = Quests.getQuest(SideQuests.nationId("ch8", 3));
        h.assertTrue(!mmorpg.fabric.boss.BossFields.sealed.test(sp, stage) && !mmorpg.fabric.boss.LokiStage.canEnter.test(sp), "before 8-3: open circle · rift closed");
        Quests.stateOf(sp).put(q3.id, new Quest.Entry("a", 0, 0));
        h.assertTrue(mmorpg.fabric.boss.BossFields.sealed.test(sp, stage) && mmorpg.fabric.boss.LokiStage.canEnter.test(sp), "8-3: stage circle sealed · rift open");
        Quests.stateOf(sp).remove(q3.id);
        // 주간 레이드는 8장 끝 뒤
        h.assertTrue(!mmorpg.fabric.boss.RaidWeekly.unlocked.test(sp, stage), "raid locked before chapter 8 ends");
        for (int n = 30; n <= 32; n++) h.assertTrue(MainQuests.mainNpcByNumber(n) != null, "main NPC " + n);
        // 같은 NPC 의 인사: 8장을 시작하면 8장 인사
        h.assertTrue(SideQuests.nationOfNpc("main_32", sp).id().equals("ch7"), "Hel greets with chapter 7 lines before chapter 8");
        Quests.stateOf(sp).put(q1.id, new Quest.Entry("a", 0, 0));
        h.assertTrue(SideQuests.nationOfNpc("main_32", sp).id().equals("ch8"), "Hel greets with chapter 8 lines after 8-1");
        Quests.stateOf(sp).remove(q1.id);
        org.slf4j.LoggerFactory.getLogger("mmorpg-quest-test").info("[quest-test] OK ch8: after 30년 만의 인사 · scene goals · loki_story variant · raid lock separate · sealed stage");
        RpgGearTests.done(h, sp);
    }

    /**
     * 2026-12-29 9장 「빈 이삭」 (사용자 "간단하게 다음장 만들고 있자" · 카드 "번개 나라 빈 이삭"): 1단계는 8장 끝 (보는 이들) 뒤 · 60렙 · 장터의 이네 → 고헤이 (말 걸기) ·
     * 자리 목표 셋 (산허리 논 굴착자 6 → 사당의 히비키에게 보고 · 사당의 밤 해파리 6 · 라라와 거수 4 → 본전의 도도로키에게 보고) · 5단계 = 끝 (도도로키 → 이네).
     * 이네 · 라라의 장터 인사가 9장을 받은 뒤 바뀜 · 고헤이 · 히비키 · 도도로키는 9장을 시작하면 9장 인사
     */
    @GameTest(maxTicks = 40)
    public void ch9StoryGate(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Quest q1 = Quests.getQuest(SideQuests.nationId("ch9", 1));
        h.assertTrue(q1 != null && q1.requires.equals(SideQuests.nationId("ch8", 6)) && q1.minLevel == 60 && q1.giver.equals("main_34") && q1.type.equals("talk")
                && q1.target.equals("main_17"), "9-1 after 보는 이들 · 60 · 이네 → 고헤이");
        h.assertTrue(status(sp, q1.id).equals("locked"), "fresh player: locked (" + status(sp, q1.id) + ")");
        String[] turn = {null, "main_18", null, "main_19"};
        int[] counts = {6, 6, 4};
        for (int s = 2; s <= 4; s++) {
            Quest q = Quests.getQuest(SideQuests.nationId("ch9", s));
            h.assertTrue(q != null && q.type.equals("scene") && q.count == counts[s - 2] && !q.targetName.isEmpty(), "9-" + s + " scene goal " + (q == null ? null : q.count));
            String want = turn[s - 1];
            h.assertTrue(want == null ? q.turnTo.isEmpty() && Quests.reportTo(q).equals(q.giver) : Quests.reportTo(q).equals(want), "9-" + s + " report to " + Quests.reportTo(q));
        }
        Quest q5 = Quests.getQuest(SideQuests.nationId("ch9", 5));
        h.assertTrue(q5 != null && q5.finale && q5.giver.equals("main_19") && q5.target.equals("main_34") && q5.done.contains("9장 끝"), "9-5 도도로키 → 이네 · 끝");
        // 장터 인사: 9장을 받기 전 = 서장 인사 · 받은 뒤 = 9장 인사 · 9-4 를 마치면 라라가 다시 넘치게
        String ineBefore = QuestTalk.mainGreeting(sp, "main_34");
        String laraBefore = QuestTalk.mainGreeting(sp, "main_35");
        h.assertTrue(SideQuests.nationOfNpc("main_17", sp).id().equals("thunder"), "Kohei greets with nation lines before chapter 9");
        Quests.stateOf(sp).put(q1.id, new Quest.Entry("a", 0, 0));
        h.assertTrue(SideQuests.nationOfNpc("main_17", sp).id().equals("ch9") && SideQuests.nationOfNpc("main_19", sp).id().equals("ch9"), "thunder NPCs greet with chapter 9 lines after 9-1");
        String laraDuring = QuestTalk.mainGreeting(sp, "main_35");
        h.assertTrue(!laraDuring.equals(laraBefore) && laraDuring.contains("광주리") && !QuestTalk.mainGreeting(sp, "main_34").equals(ineBefore), "market greetings change in chapter 9 (" + laraDuring + ")");
        Quest q4 = Quests.getQuest(SideQuests.nationId("ch9", 4));
        Quests.stateOf(sp).put(q4.id, new Quest.Entry("d", 0, 1));
        h.assertTrue(QuestTalk.mainGreeting(sp, "main_35").contains("여섯 개"), "Lara overflows again after 9-4");
        Quests.stateOf(sp).remove(q4.id);
        Quests.stateOf(sp).remove(q1.id);
        // 섬 맵 밖 (시험 세계): 길 안내 자리 없음 · 물결 없음
        h.assertTrue(Quests.scenePlace.apply(sp, Quests.getQuest(SideQuests.nationId("ch9", 2))) == null, "no scene place outside the field world");
        org.slf4j.LoggerFactory.getLogger("mmorpg-quest-test").info("[quest-test] OK ch9: after 보는 이들 · talk 이네 → 고헤이 · scenes 6/6/4 · report to Hibiki / Dodoroki · market greetings");
        h.succeed();
    }

    @GameTest(maxTicks = 60)
    public void nationQuests(GameTestHelper h) {
        ServerPlayer sp = player(h);
        long count = Quests.sideQuests().stream().filter(q -> q.side.equals(SideQuests.NATION)).count();
        // 2026-12-19 번개 나라 10단계 「벼락맞이」 (신의 시험 이나에) — 번개 10 + 바위 9 + 5장 9 + 6장 6 (메인 이야기 — 같은 틀 · 6장 첫 단계는 5장 끝 뒤)
        // 2026-12-20 + 7장 7 (첫 단계는 6장 끝 뒤) · 2026-12-27 + 8장 6 (첫 단계는 7장 끝 뒤) · 2026-12-29 + 9장 5 (첫 단계는 8장 끝 뒤)
        h.assertTrue(count == 52 && SideQuests.NATIONS.size() == 7, "nation quests " + count);
        for (SideQuests.Nation n : SideQuests.NATIONS) {
            String prev = n.id().equals("ch5") ? StoryQuests.finalId() : n.id().equals("ch6") ? SideQuests.nationId("ch5", 9) : n.id().equals("ch7") ? SideQuests.nationId("ch6", 6)
                    : n.id().equals("ch8") ? SideQuests.nationId("ch7", 7) : n.id().equals("ch9") ? SideQuests.nationId("ch8", 6) : "";
            int lv = 0;
            int finales = 0;
            for (int i = 1; i <= n.steps().size(); i++) {
                Quest q = Quests.getQuest(SideQuests.nationId(n.id(), i));
                h.assertTrue(q != null, n.id() + " step " + i + " exists");
                h.assertTrue(q.requires.equals(prev) && q.minLevel >= lv && MainQuests.mainNpcByKey(q.giver) != null && q.reward.emerald > 0,
                        n.id() + " step " + i + ": requires " + q.requires + " · level " + q.minLevel + " · giver " + q.giver);
                switch (q.type) {
                    case "talk" -> h.assertTrue(MainQuests.mainNpcByKey(q.target) != null && !q.target.equals(q.giver), "talk target " + q.target);
                    case "kill", "collect" -> h.assertTrue(!q.targetName.isEmpty() && q.count > 0, q.id + " target " + q.target + " " + q.targetName);
                    case "boss" -> h.assertTrue(!q.targetName.equals(q.target), q.id + " boss " + q.target);
                    case "advance" -> h.assertTrue(SideQuests.isStory(n) && q.count == 6, q.id + " advance (5-7 — 직업 스킬 +5 다섯 + 2차 전직)");
                    case "scene" -> h.assertTrue(SideQuests.isStory(n) && q.count >= 1 && !q.targetName.isEmpty(), q.id + " scene (6-2 · 6-3 · 7-1 · 7-2 · 7-3 · 7-6)");
                    default -> h.fail(q.id + " type " + q.type);
                }
                if (q.finale) finales++;
                h.assertTrue(n.greet().containsKey(q.giver), q.id + " giver greets " + q.giver);
                prev = q.id;
                lv = q.minLevel;
            }
            h.assertTrue(finales == 1, n.id() + " one finale");
        }
        Mannequin kohei = mainNpc(h, "main_17", new Vec3(3.5, 2, 3.5));
        Mannequin hibiki = mainNpc(h, "main_18", new Vec3(5.5, 2, 3.5));
        Forms.HEADLESS.add(sp.getUUID());
        try {
            String first = SideQuests.nationId("thunder", 1);
            sp.setExperienceLevels(10);
            h.assertTrue(status(sp, first).equals("locked"), "level 10: locked (" + status(sp, first) + ")");
            QuestTalk.talkLoop(sp, kohei, null);
            String cs = String.join(" / ", choices(sp));
            h.assertTrue(dialogText(sp).contains("이나에 마을") && cs.contains("빈 이삭") && cs.contains("레벨 20"), "greeting · wait (" + dialogText(sp) + " — " + cs + ")");
            pick(h, sp, "대화 끝내기");
            sp.setExperienceLevels(20);
            h.assertTrue(status(sp, first).equals("available"), "level 20: available");
            QuestTalk.talkLoop(sp, kohei, null);
            pick(h, sp, "빈 이삭");
            nextPages(sp);
            pick(h, sp, "수락하기");
            h.assertTrue(status(sp, first).equals("active"), "accepted");
            QuestTalk.talkLoop(sp, hibiki, null);
            pick(h, sp, "전달");
            nextPages(sp);
            pick(h, sp, "확인");
            h.assertTrue(status(sp, first).equals("done") && status(sp, SideQuests.nationId("thunder", 2)).equals("available"), "delivered → step 2 ("
                    + status(sp, first) + " · " + status(sp, SideQuests.nationId("thunder", 2)) + ")");
        } finally {
            Forms.HEADLESS.remove(sp.getUUID());
            kohei.discard();
            hibiki.discard();
        }
        done(h, sp);
    }

    /**
     * 2026-12-19 번개 나라 10단계 「벼락맞이」 = 신의 시험 이나에: 단계를 받기 전에는 벼락맞이 터의 제단이 잠김 (BossFields.storyLock) →
     * 받으면 열림 → 시험을 통과하면 (보스 처치 훅) 보고만 남음
     */
    @GameTest(maxTicks = 20)
    public void laetaTrialStep(GameTestHelper h) {
        ServerPlayer sp = player(h);
        String[] t = SideQuests.trialStep("laeta");
        h.assertTrue(t != null && t[0].equals(SideQuests.nationId("thunder", 10)) && t[2].equals("벼락맞이"), "trial step " + (t == null ? "none" : String.join(" · ", t)));
        Quest q = Quests.getQuest(t[0]);
        h.assertTrue(q.type.equals("boss") && q.target.equals("laeta") && q.finale, "step 10 = boss laeta · finale");
        h.assertTrue(SideQuests.trialLocked(sp, "laeta"), "fresh player: locked (" + status(sp, t[0]) + ")");
        mmorpg.fabric.boss.Arena.Altar al = mmorpg.fabric.boss.Arena.addAltar("laeta", NpcData.dimId(sp.level()), h.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1)));
        try {
            h.assertTrue(mmorpg.fabric.boss.BossFields.storyLock.test(sp, al), "boss field altar locked for this player (BossFields.storyLock)");
            String why = mmorpg.fabric.boss.BossFields.storyLockText.apply("laeta");
            h.assertTrue(why != null && why.contains("벼락맞이"), "lock text " + why);
        } finally {
            mmorpg.fabric.boss.Arena.removeAltar(al);
        }
        h.assertTrue(!SideQuests.trialLocked(sp, "kraken"), "other bosses: never story-locked");
        Props.set(sp, "rpg:qs", "{\"" + t[0] + "\":{\"s\":\"a\",\"n\":0,\"c\":0}}");
        Quests.forgetQuestPlayer(sp.getUUID());
        h.assertTrue(status(sp, t[0]).equals("active") && !SideQuests.trialLocked(sp, "laeta"), "accepted: open (" + status(sp, t[0]) + ")");
        QuestSystem.onBossKilled("laeta", List.of(sp));
        h.assertTrue(status(sp, t[0]).equals("ready") && !SideQuests.trialLocked(sp, "laeta"), "trial passed → ready (" + status(sp, t[0]) + ")");
        done(h, sp);
    }

    /** 전리품 · 사냥 추천 (loot.js 의 일부 — 5단계 몬스터가 씀) */
    @GameTest(maxTicks = 20)
    public void lootHelpers(GameTestHelper h) {
        ServerPlayer sp = player(h);
        h.assertTrue("troll".equals(Loot.dropKeyOf("rpg:loot_troll")) && Loot.dropKeyOf("minecraft:dirt") == null, "drop key");
        ItemStack s = Loot.dropItem("troll", 3);
        h.assertTrue(s.is(GearItems.byId("rpg:loot_troll")) && s.getCount() == 3, "drop item");
        h.assertTrue(Loot.dropItemIds().size() == 27 && Loot.dropItemIds().contains("rpg:loot_bandit") && Loot.dropItemIds().contains("rpg:loot_frost_giant") && Loot.dropItemIds().contains("rpg:loot_void_behemoth")
                && Loot.dropItemIds().contains("rpg:loot_kappa") && Loot.dropItemIds().contains("rpg:loot_weight_golem"),
                "drop ids (9단계 14종 + 0.32.0 공허 5종 + 2026-12-04 나라 섬 6종 + 2026-12-21 도적 2종) " + Loot.dropItemIds());
        h.assertTrue(Loot.huntKind(0).equals("scarecrow") && Loot.huntKind(9).equals("gulon"), "hunt kind");
        h.assertTrue(Loot.monsterXp(sp, "scarecrow") > 0 && !Loot.xpCapped(sp, "scarecrow"), "xp at level 0");
        // 들어 있는 퀘스트 수 · 순서 (2026-12-21 새 메인 이야기 서장 ~ 4장 60, 반복 25 (0.32.0 공허 5 · 2026-12-04 나라 섬 6 포함) · 왕실 7 · 전설 5 · 2026-11-28 나라 의뢰 18 (나라 둘 × 9))
        h.assertTrue(Quests.allQuests().stream().filter(q -> q.main).count() == 60, "main count " + Quests.allQuests().stream().filter(q -> q.main).count());
        // 2026-12-24 의뢰 게시판 (QuestBoard — 섬 아홉 · 의뢰 54) 이 여관 주인의 반복 의뢰 (27) 를 대신함
        int boardN = 0;
        for (QuestBoard.Board b : QuestBoard.boards()) boardN += b.quests().size();
        long innN = Quests.sideQuests().stream().filter(q -> q.side.equals("repeat")).count();
        h.assertTrue(boardN == 54 && innN == 0 && Quests.sideQuests().size() == 80 - 27 + 54 + 2 + 6 + 5, // + 대장간 튜토리얼 둘 (GuideQuests) · 2026-12-27 8장 6단계 · 2026-12-29 9장 5단계
                "side count (2026-12-19 번개 나라 10단계 · 5장 9단계 · 6장 6단계 · 2026-12-20 7장 7단계 · 2026-12-27 8장 6단계 · 2026-12-29 9장 5단계 · 게시판 54 · 여관 반복 0) " + Quests.sideQuests().size()
                        + " board " + boardN + " inn " + innN);
        h.assertTrue(Quests.allQuests().get(0).id.equals(StoryQuests.stepId("c0", 1)), "order");
        // 9단계 새 몬스터도 레벨 순서로 추천 (2렙 → 니세 Lv.4, 37렙 → 서리 거인 Lv.39)
        h.assertTrue(Loot.huntKind(2).equals("nisse") && Loot.huntKind(37).equals("frost_giant"), "hunt kind (new monsters) " + Loot.huntKind(2) + " " + Loot.huntKind(37));
        // 0.32.0 공허 몬스터: 40렙 → 도약충 Lv.42 · 46렙 → 추적자 Lv.48 · 56렙 → 거수 Lv.58
        h.assertTrue(Loot.huntKind(40).equals("void_leaper") && Loot.huntKind(46).equals("void_stalker") && Loot.huntKind(56).equals("void_behemoth"),
                "hunt kind (void) " + Loot.huntKind(40) + " " + Loot.huntKind(46) + " " + Loot.huntKind(56));
        done(h, sp);
    }

    // ------------------------------------------------------------ 9단계: 레벨업 3배 · 지역 이야기의 새 몬스터 단계 · 31단계 → 46단계 옮기기

    /**
     * 레벨업에 필요한 경험치 = 바닐라 × 3 (사용자 요청 "약 3배") × 0.24.1 갈수록 더 (10렙까지 1 → 40렙 3): 0렙 7 → 21 · 10렙 27 → 81 (그대로) ·
     * 15렙 37 → 148 · 30렙 112 → 784 · 40렙 202 → 1,818, 21 포인트면 0 → 1렙
     */
    @GameTest(maxTicks = 20)
    public void levelingTripled(GameTestHelper h) {
        ServerPlayer sp = player(h);
        // 2026-12-24 사용자 "레벨업을 좀 더 힘들게" · 카드 "필요 경험치 ×3": needMult 3 → 9 (아래 수 × 3)
        h.assertTrue(mmorpg.core.Leveling.needMult() == 9, "needMult " + mmorpg.core.Leveling.needMult());
        for (int[] c : new int[][] {{0, 63}, {10, 243}, {11, 278}, {14, 399}, {15, 444}, {29, 2183}, {30, 2352}, {39, 5095}, {40, 5454}}) {
            sp.setExperienceLevels(c[0]);
            h.assertTrue(sp.getXpNeededForNextLevel() == c[1], "need at level " + c[0] + ": " + sp.getXpNeededForNextLevel() + " (want " + c[1] + ")");
        }
        sp.setExperienceLevels(0);
        sp.experienceProgress = 0F;
        sp.giveExperiencePoints(62);
        h.assertTrue(sp.experienceLevel == 0, "62 points: still level 0 (" + sp.experienceLevel + ")");
        sp.setExperienceLevels(0);
        sp.experienceProgress = 0F;
        sp.giveExperiencePoints(63);
        h.assertTrue(sp.experienceLevel == 1 && sp.experienceProgress < 0.01F, "63 points: level 1 (" + sp.experienceLevel + ", " + sp.experienceProgress + ")");
        // 퀘스트 레벨 보상 2 = 지금 레벨부터 바닐라 두 레벨의 경험치 (실제로는 2/3 레벨)
        h.assertTrue(mmorpg.core.Leveling.pointsForLevels(1, 2) == 9 + 11, "quest 2 levels at level 1 = " + mmorpg.core.Leveling.pointsForLevels(1, 2));
        done(h, sp);
    }

    /**
     * 0.24.2 최고 레벨 60 (사용자 "최고 레벨 60렙으로 고정 후 그 이후부터는 경험치가 안 올라가게"): 경험치로 60에 이르면 멈추고 남은 경험치는 버림 ·
     * 60에서는 경험치를 더 받지 않음 (막대 비움 · 모은 경험치도 그대로) · 레벨을 더하거나 (/xp add … levels) 정해도 (/xp set) 60 · 레벨을 쓰면 (인챈트 — 음수) 내려가고
     * 다시 받음 · 60이면 몬스터 · 퀘스트 경험치 0 (완료 창 "경험치 없음 (최고 레벨 60)") · 최고 레벨 기록 60
     */
    @GameTest(maxTicks = 20)
    public void levelCap60(GameTestHelper h) {
        ServerPlayer sp = player(h);
        h.assertTrue(mmorpg.core.Leveling.maxLevel() == 60, "max level " + mmorpg.core.Leveling.maxLevel());
        sp.setExperienceLevels(59);
        sp.experienceProgress = 0F;
        sp.giveExperiencePoints(mmorpg.core.Leveling.need(59) + 500);
        h.assertTrue(sp.experienceLevel == 60 && sp.experienceProgress == 0F, "59 → 60, rest dropped (" + sp.experienceLevel + ", " + sp.experienceProgress + ")");
        int total = sp.totalExperience;
        sp.giveExperiencePoints(1000);
        h.assertTrue(sp.experienceLevel == 60 && sp.experienceProgress == 0F && sp.totalExperience == total, "no xp at 60 (" + sp.experienceLevel + ", "
                + sp.experienceProgress + ", " + (sp.totalExperience - total) + ")");
        sp.giveExperienceLevels(5);
        h.assertTrue(sp.experienceLevel == 60, "add levels capped " + sp.experienceLevel);
        sp.setExperienceLevels(75);
        h.assertTrue(sp.experienceLevel == 60 && sp.experienceProgress == 0F, "set levels capped " + sp.experienceLevel);
        sp.giveExperienceLevels(-3);
        h.assertTrue(sp.experienceLevel == 57, "spend levels " + sp.experienceLevel);
        sp.experienceProgress = 0F;
        sp.giveExperiencePoints(10);
        h.assertTrue(sp.experienceLevel == 57 && sp.experienceProgress > 0F, "xp again below max (" + sp.experienceProgress + ")");
        sp.setExperienceLevels(60);
        h.assertTrue(Loot.monsterXp(sp, "frost_giant") == 0, "monster xp 0 at max");
        String trialId = StoryQuests.stepId("c0", 8); // 2026-12-21 새 이야기 「무기 익히기」 (레벨 보상 1)
        Quest trial = Quests.allQuests().stream().filter(q -> q.id.equals(trialId)).findFirst().orElse(null);
        h.assertTrue(trial != null && trial.reward.xp > 0, "trial quest has a level reward");
        Quest.Reward rw = QuestRewards.rewardFor(sp, trial);
        h.assertTrue(rw.xpPoints == 0 && rw.xp == 0 && QuestRewards.MAX_CAP.equals(rw.capped) && Quests.rewardText(trial, rw).contains("최고 레벨 60"),
                "quest reward at max: " + Quests.rewardText(trial, rw));
        sp.setExperienceLevels(30);
        Quest.Reward low = QuestRewards.rewardFor(sp, trial);
        h.assertTrue(low.xpPoints == mmorpg.core.Leveling.pointsForLevels(30, trial.reward.xp) && low.capped.isEmpty(), "quest reward below max " + low.xpPoints);
        sp.setExperienceLevels(60);
        RpgPlayers.checkLevelUp(sp);
        h.assertTrue(RpgData.of(sp).lvmax() == 60, "lvmax " + RpgData.of(sp).lvmax());
        done(h, sp);
    }

    private static String rid(String path, int n) {
        return MainQuests.MAIN_PREFIX + path + "_r" + (n < 10 ? "0" : "") + n;
    }

    /** 예전 31단계 기록: 1 ~ doneTo 끝, activeAt 진행 중 (n) */
    private static java.util.Map<String, Quest.Entry> rState(String path, int doneTo, int activeAt, int n) {
        java.util.Map<String, Quest.Entry> st = new java.util.LinkedHashMap<>();
        for (int i = 1; i <= doneTo; i++) st.put(rid(path, i), new Quest.Entry("d", 0, 1));
        if (activeAt > 0) st.put(rid(path, activeAt), new Quest.Entry("a", n, 0));
        return st;
    }

    private static boolean sDone(java.util.Map<String, Quest.Entry> st, String path, int s) {
        Quest.Entry e = st.get(MainQuests.mainId(path, s));
        return e != null && e.c > 0;
    }

    /**
     * 예전 31단계 (0.8.x 까지 "mq_&lt;길&gt;_rNN") 진행 → 9단계 46단계: 같은 일의 새 단계까지 끝 (사이에 생긴 새 몬스터 단계도), 잡고 보고 전인 보스는 보고만 남은 채로,
     * 진행 중이던 단계는 새 단계에서도 바로 다음이면 그대로 (아니면 버림 — 사이에 새 몬스터 단계), 다른 길 기록은 건드리지 않음, 한 번만. 저장된 진행도 처음 읽을 때 옮김
     */
    @GameTest(maxTicks = 20)
    public void migrate31To46(GameTestHelper h) {
        int[] map = {0, 1, 2, 3, 7, 8, 9, 10, 11, 14, 15, 16, 19, 20, 21, 24, 25, 26, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 43, 44, 45, 46};
        for (int r = 1; r <= 31; r++) h.assertTrue(MainQuests.rToStep(r) == map[r], "r" + r + " → s" + MainQuests.rToStep(r) + " (want " + map[r] + ")");
        // 1. 허수아비 킹을 잡고 보고함 (r05) → 새 보스 단계 (s08) 까지 끝 — 사이의 니세 · 멧돼지 단계도
        java.util.Map<String, Quest.Entry> st = rState("sword", 5, 0, 0);
        h.assertTrue(MainQuests.migrateRState(st, "sword") && st.containsKey(MainQuests.MIGRATED_S_KEY), "migrated once");
        for (int s = 1; s <= 8; s++) h.assertTrue(sDone(st, "sword", s), "s" + s + " done");
        h.assertTrue(!st.containsKey(MainQuests.mainId("sword", 9)), "s09 (travel) still to take");
        h.assertFalse(MainQuests.migrateRState(st, "sword"), "only once");
        // 2. 보스를 잡고 보고 전 (r05 진행 n=1) → s01 ~ s07 끝, s08 보고만 남음
        st = rState("sword", 4, 5, 1);
        MainQuests.migrateRState(st, "sword");
        Quest.Entry boss = st.get(MainQuests.mainId("sword", 8));
        h.assertTrue(sDone(st, "sword", 7) && boss != null && boss.active() && boss.n == 1 && boss.c == 0, "boss ready to report " + boss);
        // 3. 바다에 와서 (r13) 껍질 괴물 처치 중 (r14 n=5) → s20 까지 끝, s21 진행 그대로
        st = rState("dagger", 13, 14, 5);
        MainQuests.migrateRState(st, "dagger");
        Quest.Entry kill = st.get(MainQuests.mainId("dagger", 21));
        h.assertTrue(sDone(st, "dagger", 20) && kill != null && kill.active() && kill.n == 5, "active kill kept " + kill);
        // 4. 허수아비 처치 (r03) 뒤 짚단 모으는 중 (r04) → 새 단계로는 바로 다음이 아님 (니세 · 멧돼지가 먼저) → 버림
        st = rState("axe", 3, 4, 3);
        MainQuests.migrateRState(st, "axe");
        h.assertTrue(sDone(st, "axe", 3) && !st.containsKey(MainQuests.mainId("axe", 4)) && !st.containsKey(MainQuests.mainId("axe", 7)), "non-adjacent active dropped");
        // 5. 다른 길의 기록은 옮기지 않음 · 6. 끝까지 (r31) → 46단계 모두
        st = rState("sword", 5, 0, 0);
        MainQuests.migrateRState(st, "bow");
        h.assertTrue(st.containsKey(MainQuests.MIGRATED_S_KEY) && !st.containsKey(MainQuests.mainId("sword", 1)) && !st.containsKey(MainQuests.mainId("bow", 1)), "other path");
        st = rState("wand", 31, 0, 0);
        MainQuests.migrateRState(st, "wand");
        for (int s = 1; s <= MainQuests.PATH_STEPS; s++) h.assertTrue(sDone(st, "wand", s), "finished story: s" + s);
        h.assertFalse(MainQuests.migrateRState(new java.util.LinkedHashMap<>(), "wand"), "nothing to migrate");
        // 저장된 진행 (사막까지 끝 — r13 바다 도착) 을 처음 읽음 → 46단계로 옮긴 뒤 새 이야기로 (2026-12-21 StoryMigrate — 무기의 길 = 서장 · 허수아비 킹 = 1장 ·
        // 거대 웜 = 2장 끝): 3장 첫 단계가 다음, 반복 의뢰: 웜 유충 (2장) 열림 · 집게 게 (3장) 잠김, 기억 = 끝낸 이야기 (3) 와 레벨 30 으로 열린 칸 (4) 중 큰 것
        ServerPlayer sp = player(h);
        StringBuilder qs = new StringBuilder("{");
        for (int i = 1; i <= 13; i++) qs.append(i > 1 ? "," : "").append("\"").append(rid("shield", i)).append("\":{\"s\":\"d\",\"n\":0,\"c\":1}");
        Props.set(sp, "rpg:main_path", "shield");
        Props.set(sp, "rpg:qs", qs.append("}").toString());
        Quests.forgetQuestPlayer(sp.getUUID());
        sp.setExperienceLevels(30);
        RpgPlayers.checkLevelUp(sp);
        java.util.Map<String, Quest.Entry> now = Quests.stateOf(sp);
        h.assertTrue(sDone(now, "shield", 20) && now.containsKey(StoryMigrate.KEY), "saved progress migrated (46 steps → story)");
        for (String ch : List.of("c0", "c1", "c2")) {
            for (String id : StoryQuests.chapterIds(ch)) h.assertTrue(now.get(id) != null && now.get(id).c > 0, "chapter " + ch + " done: " + id);
        }
        String c3 = StoryQuests.stepId("c3", 1);
        h.assertTrue(!now.containsKey(c3) && Quests.nextMain(sp) != null && Quests.nextMain(sp).id.equals(c3), "next: chapter 3 " + Quests.nextMain(sp));
        h.assertTrue(status(sp, c3).equals("available"), "chapter 3 available " + status(sp, c3));
        h.assertTrue(Props.get(sp, "rpg:qs").contains(StoryMigrate.KEY), "migration saved");
        if (!mmorpg.fabric.quest.QuestBoard.retiresInn()) h.assertTrue(status(sp, SideQuests.repeatId("worm_larva")).equals("available") && status(sp, SideQuests.repeatId("crab")).equals("locked"),
                "repeat quests by chapter " + status(sp, SideQuests.repeatId("worm_larva")) + " " + status(sp, SideQuests.repeatId("crab")));
        h.assertTrue(mmorpg.fabric.quest.Memories.of(sp) == 4 && mmorpg.fabric.quest.Memories.has(sp, 3) && !mmorpg.fabric.quest.Memories.has(sp, 4),
                "memories " + mmorpg.fabric.quest.Memories.of(sp));
        done(h, sp);
    }

    /**
     * 2026-12-21 1장 「들판의 마수」: 서장 · 1장 앞 다섯 단계를 끝내면 출장소 직원이 니세 여덟을 줌 → 대사 · 길 안내 (니세 사냥) → 진짜 니세를 잡으면 셈 →
     * 보고 (대사 · 실버) → 대화가 이어져 다음 단계 (멧돼지 엄니) 를 받을 수 있음
     */
    @GameTest(maxTicks = 40)
    public void regionalNewMonsterStep(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Mannequin clerk = mainNpc(h, "main_38", new Vec3(3.5, 2, 3.5));
        Forms.HEADLESS.add(sp.getUUID());
        mmorpg.fabric.mob.RpgMonster nisse = null;
        try {
            String nisseStep = StoryQuests.stepId("c1", 6);
            String boarStep = StoryQuests.stepId("c1", 7);
            Props.set(sp, "rpg:qs", "{\"" + StoryMigrate.KEY + "\":{\"s\":\"d\",\"n\":0,\"c\":1}}");
            Quests.forgetQuestPlayer(sp.getUUID());
            storyDone(sp, "c0", 1, 11);
            storyDone(sp, "c1", 1, 5);
            sp.setExperienceLevels(8);
            RpgPlayers.checkLevelUp(sp);
            h.assertTrue(status(sp, nisseStep).equals("available") && status(sp, boarStep).equals("locked"), "nisse step available " + status(sp, nisseStep));
            QuestTalk.talkLoop(sp, clerk, null);
            advance(h, sp, "들판의 마수");
            h.assertTrue(dialogText(sp).contains("니세") || choices(sp).stream().anyMatch(c -> c.contains("수락하기")), "offer " + dialogText(sp));
            advance(h, sp, "수락하기");
            h.assertTrue(status(sp, nisseStep).equals("active"), "active");
            if (Forms.pending(sp)) pick(h, sp, "대화 끝내기");
            Quests.NavGoal g = Quests.navGoal(sp);
            h.assertTrue(g != null && g.why().equals("hunt") && "nisse".equals(g.mob()), "nav: hunt nisse " + g);
            Quest q = Quests.getQuest(nisseStep);
            Quests.stateOf(sp).get(nisseStep).n = q.count - 1;
            nisse = mmorpg.fabric.mob.Monsters.spawnAt(h.getLevel(), "nisse", h.absoluteVec(new Vec3(1.5, 2, 4.5)), 0F);
            hurt(h, nisse, sp.damageSources().playerAttack(sp), 1000F);
            h.assertTrue(nisse.isDeadOrDying() && status(sp, nisseStep).equals("ready"), "last nisse → ready " + Quests.stateOf(sp).get(nisseStep).n);
            QuestTalk.talkLoop(sp, clerk, null);
            advance(h, sp, "완료 보고");
            advance(h, sp, "확인");
            h.assertTrue(status(sp, nisseStep).equals("done"), "reported");
            h.assertTrue(choices(sp).stream().anyMatch(c -> c.contains("멧돼지 엄니")), "next step offered " + choices(sp));
            pick(h, sp, "대화 끝내기");
            h.assertFalse(Forms.pending(sp), "closed");
        } finally {
            Forms.HEADLESS.remove(sp.getUUID());
            clerk.discard();
            if (nisse != null) nisse.discard();
        }
        done(h, sp);
    }

    // ------------------------------------------------------------ /mainnpc

    /** /mainnpc 12: 룬술사 에이빈드를 내 앞에 세움 (이름 · 룬술사 · 세운 기록), 다시 치면 새로 만들지 않고 옮김. 번호 없이 치면 목록 */
    @GameTest(maxTicks = 20)
    public void mainNpcSpawnsAndMoves(GameTestHelper h) {
        ServerPlayer sp = player(h);
        MinecraftServer server = h.getLevel().getServer();
        h.assertTrue(server.getCommands().getDispatcher().getRoot().getChild("mainnpc") != null && server.getCommands().getDispatcher().getRoot().getChild("quest") != null,
                "commands registered");
        String list = MainNpcs.mainNpcCommand(sp, null);
        h.assertTrue(list.contains("[메인 퀘스트 NPC]") && list.contains("룬술사 에이빈드") && list.contains("농장"), "list");
        String made = MainNpcs.mainNpcCommand(sp, 12);
        h.assertTrue(made.contains("세웠습니다"), made);
        List<Mannequin> npcs = alive(NpcData.loaded(server).getOrDefault("main_12", List.of()));
        h.assertTrue(npcs.size() == 1, "one npc " + npcs.size());
        Mannequin npc = npcs.get(0);
        try {
            h.assertTrue(NpcData.isRunesmith(npc) && NpcData.name(npc).equals("룬술사 에이빈드") && NpcData.isRpgNpc(npc), "npc data");
            h.assertTrue(NpcData.mainRecord(server, "main_12").id().equals(npc.getUUID().toString()), "main record");
            h.assertTrue(NpcData.nameByKey(server, "main_12").equals("룬술사 에이빈드"), "name registry");
            Vec3 spot = NpcData.spotNear(sp);
            h.assertTrue(npc.position().distanceTo(spot) < 0.01, "in front " + npc.position() + " vs " + spot);
            // 다른 자리에서 다시: 옮김
            Vec3 at = h.absoluteVec(new Vec3(5.5, 2, 1.5));
            sp.snapTo(at.x, at.y, at.z, 0F, 0F);
            Vec3 spot2 = NpcData.spotNear(sp);
            String moved = MainNpcs.mainNpcCommand(sp, 12);
            h.assertTrue(moved.contains("옮겼습니다"), moved);
            List<Mannequin> after = alive(NpcData.loaded(server).getOrDefault("main_12", List.of()));
            h.assertTrue(after.size() == 1 && after.get(0).getUUID().equals(npc.getUUID()), "same npc " + after.size());
            h.assertTrue(after.get(0).position().distanceTo(spot2) < 0.01, "moved " + after.get(0).position() + " vs " + spot2);
            NpcData.Spot rec = NpcData.mainRecord(server, "main_12");
            h.assertTrue(rec.x() == Math.floor(spot2.x) && rec.z() == Math.floor(spot2.z), "record moved " + rec);
            h.assertTrue(MainNpcs.mainNpcCommand(sp, 99).contains("[메인 퀘스트 NPC]"), "unknown number → list");
        } finally {
            for (Mannequin m : NpcData.loaded(server).getOrDefault("main_12", List.of())) m.discard();
        }
        done(h, sp);
    }

    private static List<Mannequin> alive(List<Mannequin> list) {
        List<Mannequin> out = new ArrayList<>();
        for (Mannequin m : list) if (!m.isRemoved() && m.isAlive()) out.add(m);
        return out;
    }

    /**
     * 2026-12-11 대장장이 대화의 "장비 분해" 바로 가기는 일거리 칸 (퀘스트가 아님 — CI 48755715757: 일거리 목록에 없어 퀘스트로 세어져,
     * 퀘스트 없는 대장장이가 강화 창을 바로 열지 않고 대화창을 띄웠고 "대화 끝내기" 뒤에 놓였음):
     * 인사말 · 퀘스트 없는 대장장이 = 대화창 없이 바로 강화 창 → 인사말이 있으면 대화창 — 장비 분해가 무기 제작 뒤 · 대화 끝내기 앞 → 고르면 제작 창의 장비 분해 쪽
     */
    @GameTest(maxTicks = 40)
    public void smithSalvageIsService(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Mannequin smith = npc(h, new Vec3(3.5, 2, 3.5), "시험 대장장이");
        NpcData.setSmith(smith, true);
        Forms.HEADLESS.add(sp.getUUID());
        try {
            QuestTalk.talkLoop(sp, smith, null);
            h.assertTrue(dialog(sp) == null && Forms.last(sp) instanceof FormNet.ChestPayload c && c.title().contains("무기 강화"),
                    "a smith without quests opens the enhance window at once: " + Forms.last(sp));
            Forms.answer(sp, -1, null);
            h.assertFalse(Forms.pending(sp), "window closed");

            NpcData.setGreeting(smith, "어서 오게, 모험가.");
            QuestTalk.talkLoop(sp, smith, null);
            nextPages(sp);
            List<String> cs = choices(sp);
            int craft = -1;
            int salvage = -1;
            int bye = -1;
            for (int i = 0; i < cs.size(); i++) {
                if (cs.get(i).contains("보스 무기 제작")) craft = i;
                if (cs.get(i).contains("장비 분해")) salvage = i;
                if (cs.get(i).contains("대화 끝내기")) bye = i;
            }
            h.assertTrue(craft >= 0 && craft < salvage && salvage < bye && bye == cs.size() - 1, "salvage among the services: " + cs + " / " + dialogText(sp));
            pick(h, sp, "장비 분해");
            h.assertTrue(Forms.last(sp) instanceof FormNet.ChestPayload c && c.title().contains("장비 분해"), "salvage page: " + Forms.last(sp));
            Forms.answer(sp, -1, null);
            h.assertFalse(Forms.pending(sp), "flow ended");
        } finally {
            Forms.HEADLESS.remove(sp.getUUID());
            smith.discard();
        }
        done(h, sp);
    }
}
