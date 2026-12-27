package mmorpg.fabric.quest;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.npc.NpcData;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/**
 * 2026-12-24 대장간 튜토리얼 퀘스트 (사용자 "초반에 금무기 주는거 이해가 안감 무기는 그냥 플레이어가 만들게 하셈 … 초반 메인 스토리때 거기에 대장간 있는것도 알려줘
 * 우리 대장간 있는거 몰라 사람들"): 메인 이야기 단계 번호를 바꾸지 않게 따로 붙는 「튜토리얼」 퀘스트 둘 (side guide — 길 안내 · 오른쪽 판 · 퀘스트 창은 퀘스트 그대로).
 * <ol>
 * <li>{@link #SMITHY} 「대장간 찾아가기」 (talk — 군나르): 서장 튜토리얼 (Guide) 이 끝나면 저절로 받음 (이미 끝낸 사람은 접속 뒤 · 창이 없을 때). 군나르에게 말을 걸면
 * 끝 → 그림 안내서 「대장간 · 무기 만들기」 쪽</li>
 * <li>{@link #FORGE} 「첫 무기 만들기」 (scene — 대장간에서 무기 하나): 1장 허수아비 킹을 쓰러뜨리면 (예전 황금 무기 보상 자리) 저절로 받음 → 대장간에서 무기를 만들면
 * 바로 끝 (보상 · 큰 글자) · 길 안내 = 군나르</li>
 * </ol>
 */
public final class GuideQuests {
    private GuideQuests() {}

    public static final String SMITHY = SideQuests.SIDE_PREFIX + "guide_smithy";
    public static final String FORGE = SideQuests.SIDE_PREFIX + "guide_forge";
    /** 대장장이 군나르 */
    static final String SMITH_NPC = "main_9";
    public static final String SIDE = "guide";

    /** 퀘스트 정의 (SideQuests.buildSideQuests 끝에) */
    static List<JsonObject> build() {
        List<JsonObject> out = new ArrayList<>();
        out.add(J.o("id", SMITHY, "side", SIDE, "ord", 590, "giver", SMITH_NPC, "title", "대장간 찾아가기", "type", "talk", "target", SMITH_NPC,
                "targetName", MainQuests.mainNpcCall(SMITH_NPC), "count", 1, "repeat", false, "requires", "", "minLevel", 0,
                "offer", "한마당에는 대장간이 있다. 무기는 거기서 만든다.",
                "progress", "한마당 대장간의 대장장이 §e군나르§f에게 가 보자. 길 안내를 따라가면 된다.",
                // 2026-12-24 (2) 사용자 "말로 하면 다 스킵을 때려서 … 애니메이션 같은 연출로": 긴 대사 대신 한 줄 → 연출 「대장간」 (TheaterScenes)
                "done", "어서 와라! 여기가 대장간이다. 어떻게 하는지 직접 보여 주지.",
                "reward", J.o("emerald", 5, "xp", 0, "points", 0, "weapon", "", "item", JsonNull.INSTANCE, "items", List.of())));
        out.add(J.o("id", FORGE, "side", SIDE, "ord", 591, "giver", SMITH_NPC, "title", "첫 무기 만들기", "type", "scene", "target", "",
                "targetName", "대장간에서 무기 하나 만들기", "count", 1, "repeat", false, "requires", "", "minLevel", 0,
                "offer", "허수아비 킹을 쓰러뜨렸다. 이제 무기를 직접 만들 차례다.",
                "progress", "모은 전리품을 들고 대장간 §e군나르§f에게. 「제작」 쪽에서 만들 무기를 고르고 만들기.",
                "done", "좋은 솜씨다! 이제 네 무기다.||더 좋은 전리품을 모으면 더 좋은 무기를 만들 수 있다. 강화도 잊지 말고.",
                "reward", J.o("emerald", 10, "xp", 0, "points", 0, "weapon", "", "item", JsonNull.INSTANCE, "items",
                        List.of(J.o("id", MainQuests.rewardItemId("ticket"), "amount", 1)))));
        return out;
    }

    static void init() {
        BiConsumer<ServerPlayer, Quest> prevFinished = Quests.onFinished;
        Quests.onFinished = (p, q) -> {
            prevFinished.accept(p, q);
            try {
                finished(p, q);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[guide-quest] finished", e);
            }
        };
        var prevPlace = Quests.scenePlace;
        Quests.scenePlace = (p, q) -> {
            if (q != null && q.id.equals(FORGE) && p.level().getServer() != null) {
                NpcData.Spot s = NpcData.pos(p.level().getServer(), SMITH_NPC);
                if (s != null) return s.vec();
            }
            return prevPlace.apply(p, q);
        };
        mmorpg.fabric.smith.Smith.onCrafted = (sp, item) -> crafted(sp);
        ServerTickEvents.END_SERVER_TICK.register(GuideQuests::tick);
    }

    /** 끝난 퀘스트: 서장 튜토리얼 · 허수아비 킹 · 대장간 찾아가기 */
    static void finished(ServerPlayer sp, Quest q) {
        // 2026-12-24 (2) 그림 안내서 대신 연출 (처음엔 끝까지) — 못 틀면 (다른 연출 중) 안내서
        if (q.id.equals(SMITHY)) whenFree(sp, 0, () -> {
            // 2026-12-24 (3) 그 사이 대장장이를 눌러 이미 봤으면 (TheaterScenes.firstThen) 다시 틀지 않음
            if (TheaterScenes.seen(sp, TheaterScenes.SMITH)) smithyAfter(sp);
            else if (!TheaterScenes.play(sp, TheaterScenes.SMITH, () -> smithyAfter(sp))) HelpBook.open(sp, "smith");
        });
        // 2026-12-24 (3) 서장 「첫 룬」 (에이빈드에게 첫 룬을 받음) 뒤: 연출 「룬 · 직업 스킬」 — 다음 걸음 「룬을 손에」 (스킬 칸에 끼우고 F → 숫자 키) 를 먼저 보여 줌
        // 2026-12-27 단계 번호 고침: id("c0", 2) 는 「할아버지의 이야기」 였음 (길드 등록 바로 뒤에 룬 장면이 먼저 나옴) — 「첫 룬」 은 5
        if (q.id.equals(StoryQuests.stepId("c0", 5))) whenFree(sp, 0, () -> {
            if (!TheaterScenes.seen(sp, TheaterScenes.RUNES) && TheaterScenes.auto(sp)) TheaterScenes.play(sp, TheaterScenes.RUNES, null);
        });
        String king = StoryQuests.bossStep("scarecrow_king");
        if (!king.isEmpty() && q.id.equals(king)) whenFree(sp, 0, () -> startForge(sp));
    }

    /** 연출 「대장간」 뒤: 한 줄 안내 (다시 보기 · 그림 안내서) */
    static void smithyAfter(ServerPlayer sp) {
        if (sp.isRemoved()) return;
        Notify.title(sp, "§6대장간", "§f군나르에게 말을 걸면 제작 · 강화 · 레벨 · 분해", 5, 60, 15);
        sp.sendSystemMessage(Component.literal("§6[튜토리얼] §f다시 보기: §e/연출 대장간 §7· ").append(HelpBook.link("smith")));
    }

    /** 서장 튜토리얼이 끝남 (Guide) */
    static void afterTutorial(ServerPlayer sp) {
        whenFree(sp, 0, () -> startSmithy(sp));
    }

    /** 받게 함 (받을 수 있을 때만 — 시험도) */
    public static void startSmithy(ServerPlayer sp) {
        Quest q = Quests.getQuest(SMITHY);
        if (q == null || !Quests.statusOf(sp, q).equals("available")) return;
        Quests.accept(sp, q);
        Notify.title(sp, "§e튜토리얼 · 대장간", "§f무기는 대장간에서 만들어요 §7— 길 안내를 따라 §e군나르§7에게", 8, 90, 20);
        sp.sendSystemMessage(Component.literal("§6[튜토리얼] §f무기는 §e대장간§f에서 직접 만들어요 (몬스터 전리품 + 실버). 한마당 대장간의 §e군나르§f에게 가 보세요. ")
                .append(HelpBook.link("smith")));
    }

    /** 받게 함 (받을 수 있을 때만 — 시험도) */
    public static void startForge(ServerPlayer sp) {
        Quest q = Quests.getQuest(FORGE);
        if (q == null || !Quests.statusOf(sp, q).equals("available")) return;
        Quests.accept(sp, q);
        Notify.title(sp, "§e튜토리얼 · 첫 무기", "§f모은 전리품으로 대장간에서 무기를 만들어 보세요", 8, 90, 20);
        sp.sendSystemMessage(Component.literal("§6[튜토리얼] §f이제 무기를 직접 만들 차례예요. 전리품을 들고 §e군나르§f에게 → 「제작」. ")
                .append(HelpBook.link("smith")));
    }

    /** 대장간에서 무기를 만듦 (Smith.craft) */
    static void crafted(ServerPlayer sp) {
        Quest q = Quests.getQuest(FORGE);
        if (q == null || !Quests.statusOf(sp, q).equals("active")) return;
        if (Quests.sceneStep(sp, FORGE, 1) < q.count) return;
        Tasks.later(10, () -> {
            if (sp.isRemoved() || !Quests.statusOf(sp, q).equals("ready")) return;
            if (!Quests.finish(sp, q, QuestRewards.rewardFor(sp, q))) return;
            Notify.title(sp, "§6§l첫 무기 완성!", "§f더 좋은 전리품 → 더 좋은 무기 §7· 강화도 대장간에서", 5, 70, 20);
            Notify.sound(sp, SoundEvents.PLAYER_LEVELUP, 0.8F, 1.2F);
            sp.sendSystemMessage(Component.literal("§6[튜토리얼] §f군나르: §7\"" + q.done.replace("||", " ").replace("|", " ") + "\" ")
                    .append(HelpBook.link("smith_more")));
        });
    }

    /** 5초마다: 서장 튜토리얼을 이미 끝낸 사람 (예전에 끝냄) 에게도 대장간 찾아가기 */
    static void tick(MinecraftServer server) {
        if (server.getTickCount() % 100 != 37) return;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            try {
                if (Guide.state(sp) != Guide.DONE || busy(sp)) continue;
                Quest q = Quests.getQuest(SMITHY);
                if (q != null && Quests.statusOf(sp, q).equals("available")) startSmithy(sp);
                // 허수아비 킹을 이미 잡은 사람
                String king = StoryQuests.bossStep("scarecrow_king");
                Quest k = king.isEmpty() ? null : Quests.getQuest(king);
                Quest f = Quests.getQuest(FORGE);
                if (k != null && f != null && Quests.statusOf(sp, k).equals("done") && Quests.statusOf(sp, f).equals("available")) startForge(sp);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[guide-quest] tick {}", sp.getName().getString(), e);
            }
        }
    }

    static boolean busy(ServerPlayer sp) {
        return mmorpg.fabric.ui.Forms.isOpen(sp) || sp.containerMenu != sp.inventoryMenu || mmorpg.fabric.vanilla.Cutscene.watching(sp);
    }

    /** 대화창 · 창 · 연출이 끝나면 (1분까지 기다림) */
    static void whenFree(ServerPlayer sp, int tries, Runnable run) {
        Tasks.later(tries == 0 ? 20 : 10, () -> {
            if (sp.isRemoved()) return;
            if (busy(sp) && tries < 360) {
                whenFree(sp, tries + 1, run);
                return;
            }
            run.run();
        });
    }
}
