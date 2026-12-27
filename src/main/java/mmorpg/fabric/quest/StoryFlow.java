package mmorpg.fabric.quest;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.field.FieldWorld;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.ui.DialogForm;
import mmorpg.fabric.ui.Forms;
import mmorpg.fabric.vanilla.Cutscene;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-21 새 메인 이야기 서장 ~ 4장의 흐름 (StoryQuests — claude/early-story-implementation.md): 처음 들어온 사람의 서장 「둥근 왕좌」 · 저절로 끝나는 단계
 * (auto — 끝 대사를 그 사람 화면에 바로 · 이어지는 단계를 받음) · 기억의 조각 · 룬을 써 보기 · 이야기 자리 (길 안내). 장마다의 연출은 StoryScenes 가 맡음
 * (단계를 받음 · 목표를 채움 · 끝냄 훅).
 */
public final class StoryFlow {
    private StoryFlow() {}

    /** 이 단계를 저절로 끝낸 뒤 다음 단계를 바로 받음 (대사 없이 이어지는 이야기 — 보스 → 빛 조각 · 전직 → 풀린 힘 · 세계뱀 → 밀물 · 서리 거인 → 다섯째 기억) */
    static final Set<String> CHAIN = new HashSet<>();
    /** 처음 들어온 뒤 서장을 시작하기까지 기다리는 틱 (땅 · 창이 생기게) */
    static final int START_DELAY = 60;
    /** 저절로 끝낸 대사를 연출이 끝날 때까지 기다리는 틱 (넘으면 그냥 띄움) */
    static final int WAIT_SCENE = 600;

    /** 기억 n 을 주는 단계 (끝낼 때) */
    static final Map<String, Integer> MEMORY = new HashMap<>();

    /** 장면 훅 (StoryScenes 가 채움): 단계를 받음 · 목표를 채움 (auto 의 기본 동작 전에 — true 면 그 훅이 맡음) · 끝냄 · 길 안내 자리 */
    public static BiConsumer<ServerPlayer, Quest> sceneAccepted = (p, q) -> {};
    public static BiFunction<ServerPlayer, Quest, Boolean> sceneReady = (p, q) -> false;
    public static BiConsumer<ServerPlayer, Quest> sceneFinished = (p, q) -> {};
    public static BiFunction<ServerPlayer, Quest, Vec3> scenePlace = (p, q) -> null;
    /** 서장 「둥근 왕좌」 연출 (StoryScenes — 끝나면 then) */
    public static BiConsumer<ServerPlayer, Runnable> opening = (p, then) -> then.run();

    static final Map<UUID, Long> JOINED = new HashMap<>();

    public static void init() {
        // 2026-12-27 서장 튜토리얼 둘 (「모험가 수첩」 · 「섬과 섬 사이」) 은 끝나면 다음 단계를 바로 받음 (높새 앞 — 다시 말을 걸지 않게)
        CHAIN.add(StoryQuests.stepId("c0", 3));
        CHAIN.add(StoryQuests.stepId("c0", 4));
        CHAIN.add(StoryQuests.stepId("c1", 8));
        CHAIN.add(StoryQuests.stepId("c1", 9));
        CHAIN.add(StoryQuests.stepId("c3", 10));
        CHAIN.add(StoryQuests.stepId("c4", 14));
        MEMORY.put(StoryQuests.stepId("c1", 9), 1);
        MEMORY.put(StoryQuests.stepId("c2", 4), 2);
        MEMORY.put(StoryQuests.stepId("c2", 9), 3);
        MEMORY.put(StoryQuests.stepId("c3", 9), 4);
        MEMORY.put(StoryQuests.stepId("c4", 15), 5);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> JOINED.put(handler.player.getUUID(), Tasks.now()));
        mmorpg.fabric.RpgLeave.register((handler, server) -> JOINED.remove(handler.player.getUUID()));
        ServerTickEvents.END_SERVER_TICK.register(StoryFlow::tick);
        // 목표를 채움 · 받음 · 끝냄 (앞의 훅을 이어 부름)
        BiConsumer<ServerPlayer, Quest> prevReady = Quests.onReady;
        Quests.onReady = (p, q) -> {
            prevReady.accept(p, q);
            ready(p, q);
        };
        BiConsumer<ServerPlayer, Quest> prevAccepted = Quests.onAccepted;
        Quests.onAccepted = (p, q) -> {
            prevAccepted.accept(p, q);
            if (q.main) sceneAccepted.accept(p, q);
        };
        BiConsumer<ServerPlayer, Quest> prevFinished = Quests.onFinished;
        Quests.onFinished = (p, q) -> {
            prevFinished.accept(p, q);
            if (!q.main) return;
            Integer m = MEMORY.get(q.id);
            if (m != null) Memories.grant(p, m);
            sceneFinished.accept(p, q);
        };
        // 길 안내: 이야기 자리 (앞의 6 · 7장 자리를 이어 부름)
        var prevPlace = Quests.scenePlace;
        Quests.scenePlace = (p, q) -> {
            Vec3 v = q != null && q.main ? scenePlace.apply(p, q) : null;
            return v != null ? v : prevPlace.apply(p, q);
        };
        // 서장 「룬을 손에」: 룬이 나가면 (아무 룬이나 — 낀 칸에서)
        var prevCast = mmorpg.fabric.rune.RuneCast.onCast;
        mmorpg.fabric.rune.RuneCast.onCast = (p, r) -> {
            prevCast.accept(p, r);
            try {
                Quests.sceneStep(p, StoryQuests.stepId("c0", 6), 1);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[story] rune step", e);
            }
        };
        StoryScenes.init();
    }

    // ------------------------------------------------------------ 처음 · 틱

    static void tick(MinecraftServer server) {
        long now = Tasks.now();
        if (now % 20 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            try {
                Memories.levelCheck(p);
                Long joined = JOINED.get(p.getUUID());
                // 2026-12-24 캐릭터 고르는 책 (character.Characters) 이 펼쳐진 동안은 기다림 — 고른 뒤 서장
                if (joined != null && now - joined >= START_DELAY && !mmorpg.fabric.character.Characters.choosing(p)) {
                    JOINED.remove(p.getUUID());
                    startIfNew(p);
                }
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[story] tick {}", p.getName().getString(), e);
            }
        }
    }

    /** 이야기를 시작하지 않은 사람 (섬 맵 · 서장 첫 단계를 받을 수 있음): 「둥근 왕좌」 를 받고 연출 → 하랄에게 */
    public static boolean startIfNew(ServerPlayer p) {
        if (p == null || p.isRemoved() || !FieldWorld.isField(p.level()) || p.isSpectator()) return false;
        Quest first = Quests.getQuest(StoryQuests.id("c0", 1));
        if (first == null || Quests.stateOf(p).containsKey(first.id) || !Quests.statusOf(p, first).equals("available")) return false;
        Quests.accept(p, first);
        opening.accept(p, () -> {
            if (!p.isRemoved()) Quests.sceneStep(p, first.id, 1);
        });
        return true;
    }

    // ------------------------------------------------------------ 저절로 끝 (auto)

    static void ready(ServerPlayer p, Quest q) {
        if (!q.main) return;
        try {
            if (sceneReady.apply(p, q)) return; // 연출이 맡음 (빛 조각 · 회상 — 끝나면 finishNow)
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[story] scene ready {}", q.id, e);
        }
        if (q.auto) Tasks.later(10, () -> finishNow(p, q, 0));
    }

    /** 말하는 이 (보고받는 NPC 의 이름) */
    static String speaker(Quest q) {
        String to = Quests.reportTo(q);
        String n = Quests.npcNameByKey(to);
        if (n.isEmpty()) n = MainQuests.mainNpcCall(to);
        return n.isEmpty() ? q.title : n;
    }

    /**
     * 저절로 끝냄 (연출을 보는 중이면 끝날 때까지 — waited 틱): 보상 · 끝 대사를 그 사람 화면에 · CHAIN 이면 다음 단계를 받음 (받는 대사도 화면에).
     * 가방이 차면 그대로 두고 보고받는 NPC 에게 (손으로 보고)
     */
    public static void finishNow(ServerPlayer p, Quest q, int waited) {
        if (p == null || p.isRemoved()) return;
        if (!Quests.statusOf(p, q).equals("ready")) return;
        if ((Cutscene.watching(p) || Forms.isOpen(p)) && waited < WAIT_SCENE) {
            Tasks.later(20, () -> finishNow(p, q, waited + 20));
            return;
        }
        Quest.Reward reward = QuestRewards.rewardFor(p, q);
        int missing = QuestRewards.missingSlots(p, q, reward, false);
        if (missing > 0) {
            Notify.notify(p, "§c가방이 꽉 찼습니다 §7— 빈 칸 §f" + missing + "칸§7을 만들고 §f" + speaker(q) + "§7에게 보고하세요", 120);
            return;
        }
        if (!Quests.finish(p, q, reward)) return;
        String name = speaker(q);
        Runnable next = () -> {
            if (CHAIN.contains(q.id)) acceptNext(p);
        };
        if (q.done == null || q.done.isBlank()) {
            next.run();
            return;
        }
        DialogForm.showPages(p, name, q.done, "", text -> {
            if (text == null) {
                next.run();
                return;
            }
            new DialogForm(name, text + "\n\n§6§l퀘스트 완료!§r §f" + q.title + "\n§7받은 보상: §f" + QuestText.rewardText(q, reward) + QuestRewards.rewardLevelNote(p, reward))
                    .choice("§a확인", DialogForm.OK).show(p, sel -> next.run());
        });
    }

    /** 다음 메인 단계를 바로 받음 (받는 대사가 있으면 화면에 — 수락은 이미 함) */
    static void acceptNext(ServerPlayer p) {
        Quest nx = Quests.nextMain(p);
        if (nx == null || !nx.main || !Quests.statusOf(p, nx).equals("available")) return;
        Quests.accept(p, nx);
        if (nx.offer == null || nx.offer.isBlank()) return;
        String name = Quests.npcNameByKey(nx.giver);
        if (name.isEmpty()) name = MainQuests.mainNpcCall(nx.giver);
        String who = name;
        DialogForm.showPages(p, who, nx.offer, "", text -> {
            if (text == null) return;
            new DialogForm(who, text + "\n\n§e§l" + nx.title + "§r\n§7목표: §f" + QuestText.objectiveText(nx)).choice("§a알겠습니다", DialogForm.OK).show(p, sel -> {});
        });
        SkillFx.playFor(p, "random.orb", 0.9, 0.8);
    }
}
