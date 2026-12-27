package mmorpg.fabric.test;

import mmorpg.core.Economy;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.social.Friends;
import mmorpg.fabric.social.Trades;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** 2026-12-24 사람 사이: 친구 (서로 목록) · 거래 (아이템 ↔ 골드 맞바꿈 · 골드가 모자라면 그대로) */
public final class RpgSocialTests {
    @GameTest(maxTicks = 20)
    public void friendsBothWays(GameTestHelper h) {
        ServerPlayer a = RpgEconomyTests.player(h);
        ServerPlayer b = RpgEconomyTests.player(h);
        Friends.testBefriend(a, b);
        h.assertTrue(Friends.isFriend(a, b.getUUID()) && Friends.isFriend(b, a.getUUID()), "friends both ways");
        Friends.remove(h.getLevel().getServer(), a, b.getUUID());
        h.assertTrue(!Friends.isFriend(a, b.getUUID()) && !Friends.isFriend(b, a.getUUID()), "removed both ways (online)");
        h.getLevel().getServer().getPlayerList().remove(a);
        h.getLevel().getServer().getPlayerList().remove(b);
        h.succeed();
    }

    /**
     * 2026-12-24 처음 안내: 네 걸음 (갑옷 · 반지 · 아티팩트 — 연습용 아이템 · 2026-12-24 (2) 다른 사람과 = Shift + 우클릭 사람 창) · 오른쪽 판 줄.
     * 2026-12-28 마지막 걸음 「길라잡이」 (사용자 "길라잡이가 있다는 정도만 하는 퀘스트로 넣어" — 창을 열어 보면 끝)
     */
    @GameTest(maxTicks = 20)
    public void guideGivesPracticeItems(GameTestHelper h) {
        ServerPlayer sp = RpgEconomyTests.player(h);
        h.assertTrue(mmorpg.fabric.quest.Guide.STEPS.size() == 5, "five steps " + mmorpg.fabric.quest.Guide.STEPS.size());
        h.assertTrue(mmorpg.fabric.quest.Guide.STEPS.get(3).id().equals("people"), "fourth step = people (Shift + right click)");
        h.assertTrue(mmorpg.fabric.quest.Guide.STEPS.get(4).id().equals("pathfinder"), "last step = pathfinder (open the guide)");
        String[] ids = {"armor", "accessory", "relic"};
        for (int n = 1; n <= 3; n++) {
            mmorpg.fabric.quest.Guide.testGo(sp, n);
            h.assertTrue(mmorpg.fabric.quest.Guide.focus(sp).equals(ids[n - 1]), "focus " + mmorpg.fabric.quest.Guide.focus(sp));
            boolean has = false;
            for (int i = 0; i < 36; i++) has |= mmorpg.fabric.quest.Guide.matches(ids[n - 1], sp.getInventory().getItem(i));
            h.assertTrue(has, ids[n - 1] + " practice item in the bag");
        }
        mmorpg.fabric.quest.Guide.testState(sp, 5);
        h.assertTrue(mmorpg.fabric.quest.Guide.focus(sp).equals("pathfinder"), "focus pathfinder");
        h.getLevel().getServer().getPlayerList().remove(sp);
        h.succeed();
    }

    @GameTest(maxTicks = 20)
    public void tradeSwapsItemsAndGold(GameTestHelper h) {
        ServerPlayer a = RpgEconomyTests.player(h);
        ServerPlayer b = RpgEconomyTests.player(h);
        a.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 5));
        Wallet.set(b, Economy.Kind.GOLD, 40);
        // 골드가 모자라면 (50 > 40) 맞바꾸지 않고 아이템은 돌려받음
        h.assertTrue(!Trades.testSwap(a, b, 3, 50), "not enough gold → no trade");
        h.assertTrue(RpgEconomyTests.count(a, Items.DIAMOND) == 5 && Wallet.get(b, Economy.Kind.GOLD) == 40, "nothing moved");
        int slot = -1;
        for (int i = 0; i < 36; i++) if (a.getInventory().getItem(i).is(Items.DIAMOND)) slot = i;
        h.assertTrue(Trades.testSwap(a, b, slot, 30), "trade done");
        h.assertTrue(RpgEconomyTests.count(a, Items.DIAMOND) == 0 && RpgEconomyTests.count(b, Items.DIAMOND) == 5, "diamonds moved");
        h.assertTrue(Wallet.get(a, Economy.Kind.GOLD) == 30 && Wallet.get(b, Economy.Kind.GOLD) == 10, "gold moved " + Wallet.get(a, Economy.Kind.GOLD));
        h.getLevel().getServer().getPlayerList().remove(a);
        h.getLevel().getServer().getPlayerList().remove(b);
        h.succeed();
    }
}
