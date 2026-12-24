package mmorpg.fabric.test;

import mmorpg.fabric.character.Characters;
import mmorpg.fabric.rune.RuneItems;
import mmorpg.fabric.rune.RuneTrade;
import mmorpg.fabric.storage.StorageWindow;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-12-24 캐릭터 여러 개 게임 시험 (서버 — 바꾸기 자체는 진짜 클라이언트 시험 scene:chars): 룬 주인 열쇠 (1번 캐릭터 = UUID · 2번 = UUID#2 · 이름에 칸), 창고에서
 * 다른 캐릭터의 룬을 꺼내면 거래 1회 · 이 캐릭터의 것 (사용자 "엔더상자에서 다른 캐릭터로 룬 스킬을 움기면 거래 횟수가 하나 없어지게, 원래 캐릭터에서 꺼내면 거래 횟수
 * 안늘어남") · 거래가 없으면 창고 칸을 눌러도 꺼내지지 않음 · 다른 사람의 룬은 꺼낼 때 그대로 (스킬 칸에 올릴 때 — 예전 규칙) · 계정 파일.
 */
public final class RpgCharacterTests {
    private static ServerPlayer player(GameTestHelper h) {
        return RpgEconomyTests.player(h);
    }

    /** 2026-12-24 캐릭터 고르기 무대 (tools/char_lobby.py → mmorpg/lobby.json): 블록 이름 · 상태가 모두 26.3 에 있음 (이름이 바뀐 블록 — 사슬 · 풀) */
    @GameTest(maxTicks = 20)
    public void lobbyBlocks(GameTestHelper h) {
        int[] st = mmorpg.fabric.quest.CharSelectScene.lobbyStats();
        h.assertTrue(st[0] > 200, "lobby blocks " + st[0]);
        h.assertTrue(st[1] == 0, "unknown lobby blocks " + st[1] + " " + mmorpg.fabric.quest.CharSelectScene.lobbyUnknown());
        net.minecraft.world.level.block.state.BlockState stairs = mmorpg.fabric.quest.CharSelectScene.parseState("spruce_stairs[facing=west,half=bottom,shape=straight]");
        h.assertTrue(stairs != null && stairs.toString().contains("facing=west"), "state properties " + stairs);
        h.succeed();
    }

    @GameTest(maxTicks = 20)
    public void runeKeys(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Characters.testSlot(sp, 1);
        h.assertTrue(Characters.key(sp).equals(sp.getUUID().toString()), "character 1 key = UUID (old runes stay mine) " + Characters.key(sp));
        Characters.testSlot(sp, 2);
        h.assertTrue(Characters.key(sp).equals(sp.getUUID() + "#2"), "character 2 key = UUID#2");
        h.assertTrue(Characters.label(sp).contains("2번 캐릭터"), "label names the slot " + Characters.label(sp));
        Characters.testSlot(sp, 1);
        RpgGearTests.done(h, sp);
    }

    @GameTest(maxTicks = 20)
    public void storageRuneTrades(GameTestHelper h) {
        ServerPlayer sp = player(h);
        ItemStack r = RuneItems.stack("int", "hero");
        h.assertTrue(!r.isEmpty(), "rune");
        // 2번 캐릭터가 뽑은 룬 (거래 2회)
        Characters.testSlot(sp, 2);
        RuneTrade.fresh(r, sp);
        h.assertTrue((sp.getUUID() + "#2").equals(RuneTrade.ownerKey(r)) && RuneTrade.trades(r) == 2, "drawn by character 2");
        // 2번이 그대로 꺼냄: 거래 그대로
        h.assertTrue(RuneTrade.claimFromStorage(sp, r) == null && RuneTrade.trades(r) == 2, "own character takes it out: no trade used");
        // 1번 캐릭터가 꺼냄: 거래 1회 · 1번 것
        Characters.testSlot(sp, 1);
        h.assertTrue(RuneTrade.claimFromStorage(sp, r) == null, "character 1 takes it out");
        h.assertTrue(sp.getUUID().toString().equals(RuneTrade.ownerKey(r)) && RuneTrade.trades(r) == 1, "now character 1's · 1 trade left " + RuneTrade.trades(r));
        // 다시 2번으로: 마지막 거래
        Characters.testSlot(sp, 2);
        h.assertTrue(RuneTrade.claimFromStorage(sp, r) == null && RuneTrade.trades(r) == 0 && (sp.getUUID() + "#2").equals(RuneTrade.ownerKey(r)), "back to 2: 0 left");
        // 1번은 이제 못 꺼냄 (귀속)
        Characters.testSlot(sp, 1);
        String no = RuneTrade.claimFromStorage(sp, r);
        h.assertTrue(no != null && (sp.getUUID() + "#2").equals(RuneTrade.ownerKey(r)), "bound to character 2: " + no);
        // 다른 사람의 룬: 꺼낼 때는 그대로 (스킬 칸에 올릴 때 거래)
        ServerPlayer other = player(h);
        ItemStack o = RuneItems.stack("int", "hero");
        Characters.testSlot(other, 1);
        RuneTrade.fresh(o, other);
        h.assertTrue(RuneTrade.claimFromStorage(sp, o) == null && RuneTrade.trades(o) == 2 && other.getUUID().toString().equals(RuneTrade.ownerKey(o)),
                "another player's rune: unchanged when taken out");
        h.assertTrue(RuneTrade.claim(sp, o) == null && RuneTrade.trades(o) == 1 && sp.getUUID().toString().equals(RuneTrade.ownerKey(o)), "equipping uses a trade (old rule)");
        RpgGearTests.done(h, other);
        RpgGearTests.done(h, sp);
    }

    @GameTest(maxTicks = 20)
    public void storageClickBlocksBound(GameTestHelper h) {
        ServerPlayer sp = player(h);
        ItemStack r = RuneItems.stack("int", "hero");
        Characters.testSlot(sp, 2);
        RuneTrade.stamp(r, sp, 0);
        Characters.testSlot(sp, 1);
        StorageWindow.open(sp, -1, null, null);
        StorageWindow.StorageMenu m = StorageWindow.menu(sp);
        h.assertTrue(m != null, "storage open");
        m.getSlot(0).set(r);
        m.clicked(0, 0, ContainerInput.PICKUP, sp);
        h.assertTrue(!m.getSlot(0).getItem().isEmpty() && m.getCarried().isEmpty(), "bound rune of another character stays in storage");
        // 거래가 남은 룬은 꺼내짐 (거래 1회)
        ItemStack r2 = RuneItems.stack("int", "hero");
        Characters.testSlot(sp, 2);
        RuneTrade.stamp(r2, sp, 2);
        Characters.testSlot(sp, 1);
        m.getSlot(1).set(r2);
        m.clicked(1, 0, ContainerInput.PICKUP, sp);
        ItemStack held = m.getCarried();
        h.assertTrue(!held.isEmpty() && RuneTrade.trades(held) == 1 && sp.getUUID().toString().equals(RuneTrade.ownerKey(held)), "taken out with one trade used");
        m.setCarried(ItemStack.EMPTY);
        sp.closeContainer();
        RpgGearTests.done(h, sp);
    }

    @GameTest(maxTicks = 20)
    public void accountFile(GameTestHelper h) {
        ServerPlayer sp = player(h);
        mmorpg.core.CharacterFiles.Account a = Characters.ensureAccount(sp);
        h.assertTrue(a != null && a.slots == mmorpg.core.CharacterSlots.free(), "account made when the player arrived (" + (a == null ? "none" : a.slots + " slots") + ")");
        RpgGearTests.done(h, sp);
    }
}
