package mmorpg.fabric.test;

import java.util.List;
import mmorpg.core.ArmorGear;
import mmorpg.core.Enhance;
import mmorpg.core.Weapon;
import mmorpg.core.Weapons;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgItems;
import mmorpg.fabric.gear.GearItems;
import mmorpg.fabric.gear.WeaponEnhance;
import mmorpg.fabric.smith.EnhanceWindow;
import mmorpg.fabric.smith.Smith;
import mmorpg.fabric.smith.Salvage;
import mmorpg.fabric.ui.FormNet;
import mmorpg.fabric.ui.Forms;
import mmorpg.fabric.ui.Inv;
import mmorpg.fabric.ui.Slot;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 대장장이 게임 시험 (서버, 클라이언트 없이 창 흐름 — Forms.HEADLESS · Forms.answer): 무기 강화 (성공 · 실패 — +1~+5 그대로, +6 부터 한 단계 하락,
 * 수호 주문서는 실패했을 때만 사라지고 단계 유지 · 재료는 판정 때 소모), 재료가 모자라면 쓰지 않음, 망치질 도중 무기를 옮기면 취소 (재료 그대로),
 * 영웅 무기 레벨 올리기 (30 → 35 · 비용 · 강화 단계 · 모루 이름 유지), 보스 무기 제작 (재료 · 실버 · 별철 광석 소모, 모자라면 아무것도 쓰지 않음),
 * 0.36.0 초월 무기 레벨 올리기 (40 → 45 — 골드 + 공허 재료) · 2026-12-11 장비 분해 (제작 창 넷째 쪽 — 갑옷 · 장비 큐브 → 골드, 예전 갑옷 제작 자리) · 갑옷 강화 (상한 없음).
 * 강화 성공 여부는 EnhanceWindow.rand 로 정함 — 난수를 바꾸는 시험은 하나 (enhanceOutcomes) 에 모아 차례로 (함께 도는 시험끼리 섞이지 않게).
 */
public final class RpgSmithTests {
    private static final int ANIM = EnhanceWindow.ANIM_TICKS;
    /** 강화 창: 강화석 칸 (누르면 새로 그림) · 첫 무기 칸 */
    private static final int STONE_SLOT = 2;
    private static final int FIRST = 9;

    private static Item stone() {
        return GearItems.byId("rpg:enhance_stone");
    }

    private static Item bright() {
        return GearItems.byId("rpg:bright_stone");
    }

    private static Item scroll() {
        return GearItems.byId("rpg:guard_scroll");
    }

    private static Item ore() {
        return GearItems.byId("rpg:star_ore");
    }

    private static FormNet.ChestPayload chest(ServerPlayer sp) {
        return Forms.last(sp) instanceof FormNet.ChestPayload c ? c : null;
    }

    private static String body(ServerPlayer sp) {
        FormNet.ChestPayload c = chest(sp);
        return c == null ? "(창 없음)" : c.body();
    }

    private static void finish(GameTestHelper h, ServerPlayer sp) {
        Forms.answer(sp, -1, null);
        h.assertFalse(Forms.pending(sp), "closed");
        Forms.HEADLESS.remove(sp.getUUID());
        RpgGearTests.done(h, sp);
    }

    /**
     * 강화 한 번 (창으로): 칸 0 의 무기를 start 강으로 적고 창을 새로 그림 (강화석 칸) → 무기 칸 → 확인 창 → pick (11 강화 · 12 주문서 쓰고) →
     * 망치질 (창 없음 · 묶임 · 재료 그대로) → 끝난 뒤 then
     */
    private static void attempt(GameTestHelper h, ServerPlayer sp, int start, double roll, int pick, Runnable then) {
        WeaponEnhance.write(sp.getInventory().getItem(0), start);
        h.assertTrue(Forms.answer(sp, STONE_SLOT, null), "refresh +" + start);
        FormNet.ChestPayload c = chest(sp);
        h.assertTrue(c != null && c.title().contains("무기 강화") && c.slots().get(FIRST).name().contains("+" + start) == (start > 0), "list +" + start);
        h.assertTrue(Forms.answer(sp, FIRST, null), "pick weapon +" + start);
        c = chest(sp);
        h.assertTrue(c != null && c.title().contains("+" + start + " → +" + (start + 1)), "confirm window " + (c == null ? null : c.title()));
        Enhance.Cost cost = Enhance.enhanceCost(start, "common");
        h.assertTrue(c.slots().get(12).kind() == (cost.down() ? Slot.COUNT : Slot.DECO), "scroll choice only when a failure drops (+" + start + ")");
        int stones = RpgGearTests.countIn(sp, stone());
        EnhanceWindow.rand = () -> roll;
        h.assertTrue(Forms.answer(sp, pick, null), "enhance +" + start);
        h.assertTrue(Forms.last(sp) == null && !Forms.pending(sp) && Forms.isOpen(sp), "hammering: no window, busy (+" + start + ")");
        h.assertTrue(RpgGearTests.countIn(sp, stone()) == stones, "materials are taken only at the end (+" + start + ")");
        h.runAfterDelay(ANIM + 3, () -> {
            h.assertTrue(Forms.pending(sp) && chest(sp) != null && chest(sp).title().contains("무기 강화"), "window back after hammering (+" + start + ")");
            then.run();
        });
    }

    private static void expect(GameTestHelper h, ServerPlayer sp, int level, int stones, int brights, int scrolls, String text) {
        ItemStack w = sp.getInventory().getItem(0);
        h.assertTrue(WeaponEnhance.of(w) == level, "level " + WeaponEnhance.of(w) + " vs " + level + " — " + body(sp));
        h.assertTrue(RpgGearTests.countIn(sp, stone()) == stones, "stones " + RpgGearTests.countIn(sp, stone()) + " vs " + stones);
        h.assertTrue(RpgGearTests.countIn(sp, bright()) == brights, "bright " + RpgGearTests.countIn(sp, bright()) + " vs " + brights);
        h.assertTrue(RpgGearTests.countIn(sp, scroll()) == scrolls, "scrolls " + RpgGearTests.countIn(sp, scroll()) + " vs " + scrolls);
        h.assertTrue(body(sp).contains(text), "message '" + text + "' in " + body(sp));
    }

    /** 강화 결과 (일반 10렙 칼 — 등급 배수 1): 성공 · 실패 그대로 (+4) · 실패 하락 (+6, +7) · 주문서 (실패면 사라지고 단계 유지, 성공이면 그대로) · 재료 소모 */
    @GameTest(maxTicks = 300)
    public void enhanceOutcomes(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        Forms.HEADLESS.add(sp.getUUID());
        Weapon w = Weapons.weaponFrom("sword", 10, "common");
        sp.getInventory().setItem(0, new ItemStack(RpgItems.byId(w.id())));
        sp.getInventory().setItem(20, new ItemStack(stone(), 64));
        sp.getInventory().setItem(21, new ItemStack(bright(), 10));
        sp.getInventory().setItem(22, new ItemStack(scroll(), 2));
        Smith.smithLoop(sp, "enhance", null);
        FormNet.ChestPayload c = chest(sp);
        h.assertTrue(c != null && c.title().contains("무기 강화"), "enhance window");
        h.assertTrue(c.slots().get(STONE_SLOT).num() == 64 && c.slots().get(FIRST).icon().item().is(RpgItems.byId(w.id())), "stones · weapon shown");
        // +0 → +1 성공 (강화석 1)
        attempt(h, sp, 0, 0.0, 11, () -> {
            expect(h, sp, 1, 63, 10, 2, "성공");
            // +3 → +4 실패: 그대로 (강화석 2)
            attempt(h, sp, 3, 0.99, 11, () -> {
                expect(h, sp, 3, 61, 10, 2, "그대로");
                // +5 → +6 실패: 한 단계 하락 (강화석 3 · 빛나는 강화석 1, 주문서 안 씀)
                attempt(h, sp, 5, 0.99, 11, () -> {
                    expect(h, sp, 4, 58, 9, 2, "떨어졌습니다");
                    // +6 → +7 실패 + 주문서: 단계 유지, 주문서 사라짐 (강화석 4 · 빛나는 1)
                    attempt(h, sp, 6, 0.99, 12, () -> {
                        expect(h, sp, 6, 54, 8, 1, "지켜");
                        // +7 → +8 성공 + 주문서: 주문서는 그대로 (강화석 4 · 빛나는 2), 서버 알림 (7강 이상)
                        attempt(h, sp, 7, 0.0, 12, () -> {
                            expect(h, sp, 8, 50, 6, 1, "주문서는 쓰지 않았습니다");
                            h.assertTrue(sp.getInventory().getItem(0).getHoverName().getString().contains("+8"), "name +8");
                            EnhanceWindow.rand = Math::random;
                            finish(h, sp);
                        });
                    });
                });
            });
        });
    }

    /** 명령어 /smith · /enhance 등록 (Smith.init) */
    @GameTest(maxTicks = 20)
    public void smithCommandsRegistered(GameTestHelper h) {
        var root = h.getLevel().getServer().getCommands().getDispatcher().getRoot();
        h.assertTrue(root.getChild("smith") != null && root.getChild("enhance") != null, "commands /smith · /enhance");
        h.succeed();
    }

    /** 재료가 모자라면 망치질 없이 바로 창으로 (아무것도 쓰지 않음) · 창이 열려 있으면 명령어 창은 열리지 않음 */
    @GameTest(maxTicks = 40)
    public void enhanceNeedsMaterials(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        Forms.HEADLESS.add(sp.getUUID());
        Weapon w = Weapons.weaponFrom("dagger", 10, "rare");
        ItemStack stack = new ItemStack(RpgItems.byId(w.id()));
        WeaponEnhance.write(stack, 5); // +5 → +6: 강화석 3 · 빛나는 강화석 1
        sp.getInventory().setItem(3, stack);
        sp.getInventory().setItem(20, new ItemStack(stone(), 64));
        Smith.smithLoop(sp, "enhance", null);
        Smith.openSmith(sp, "smith"); // 이미 창이 열려 있음 → 무시
        h.assertTrue(chest(sp) != null && chest(sp).title().contains("무기 강화"), "command ignored while a window is open");
        h.assertTrue(Forms.answer(sp, FIRST, null), "pick weapon");
        h.assertTrue(Forms.answer(sp, 11, null), "enhance");
        h.assertTrue(Forms.pending(sp) && body(sp).contains("재료 부족") && body(sp).contains("빛나는 강화석 1"), "lack message: " + body(sp));
        h.assertTrue(RpgGearTests.countIn(sp, stone()) == 64 && WeaponEnhance.of(sp.getInventory().getItem(3)) == 5, "nothing used");
        finish(h, sp);
    }

    /** 망치질 도중 무기를 옮기면 취소 (재료 그대로 · 단계 그대로) */
    @GameTest(maxTicks = 80)
    public void enhanceCancelsWhenWeaponMoved(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        Forms.HEADLESS.add(sp.getUUID());
        Weapon w = Weapons.weaponFrom("axe", 20, "noble");
        ItemStack stack = new ItemStack(RpgItems.byId(w.id()));
        WeaponEnhance.write(stack, 2);
        sp.getInventory().setItem(0, stack);
        sp.getInventory().setItem(20, new ItemStack(stone(), 64));
        Smith.smithLoop(sp, "enhance", null);
        Forms.answer(sp, FIRST, null);
        h.assertTrue(Forms.answer(sp, 11, null), "enhance");
        h.assertTrue(Forms.last(sp) == null && Forms.isOpen(sp), "hammering");
        h.runAfterDelay(5, () -> {
            ItemStack wpn = sp.getInventory().getItem(0);
            sp.getInventory().setItem(0, ItemStack.EMPTY);
            sp.getInventory().setItem(4, wpn);
            h.runAfterDelay(ANIM, () -> {
                h.assertTrue(body(sp).contains("옮겨서 취소"), "cancel message: " + body(sp));
                h.assertTrue(RpgGearTests.countIn(sp, stone()) == 64, "no materials used");
                h.assertTrue(WeaponEnhance.of(sp.getInventory().getItem(4)) == 2, "level kept");
                finish(h, sp);
            });
        });
    }

    /** 영웅 무기 레벨 올리기 30 → 35: 비용이 모자라면 그대로, 있으면 실버 64 (가방의 은화 + 지갑) · 별철 광석 4, 강화 단계 · 모루 이름은 새 무기로 */
    @GameTest(maxTicks = 40)
    public void raiseHeroWeapon(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        Forms.HEADLESS.add(sp.getUUID());
        Weapon w30 = Weapons.weaponFrom("sword", 30, "hero");
        Weapons.SmithStep step = Weapons.nextLevelOf(w30);
        h.assertTrue(step != null && step.to().level() == 35 && step.emerald() == 64 && step.ore() == 4, "smith step");
        ItemStack stack = new ItemStack(RpgItems.byId(w30.id()));
        WeaponEnhance.write(stack, 4);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("내 검"));
        sp.getInventory().setItem(2, stack);
        sp.getInventory().setItem(20, new ItemStack(mmorpg.fabric.economy.EconomyItems.SILVER_COIN, 50));
        sp.getInventory().setItem(21, new ItemStack(ore(), 10));
        Smith.smithLoop(sp, "smith", null);
        FormNet.ChestPayload c = chest(sp);
        h.assertTrue(c != null && c.title().contains("레벨 올리기") && c.slots().get(FIRST).icon().item().is(RpgItems.byId(w30.id())), "raise window");
        // 실버 50 < 64: 그대로
        Forms.answer(sp, FIRST, null);
        h.assertTrue(chest(sp) != null && chest(sp).title().contains("레벨 제한 올리기"), "confirm window");
        Forms.answer(sp, 11, null);
        h.assertTrue(body(sp).contains("재료 부족") && body(sp).contains("실버 14"), "lack: " + body(sp));
        h.assertTrue(Inv.money(sp) == 50 && RpgGearTests.countIn(sp, ore()) == 10 && sp.getInventory().getItem(2).is(RpgItems.byId(w30.id())), "nothing changed");
        // 실버를 더 주고 다시 (0.21.0: 지갑에 50 — 지갑 먼저, 모자란 14 는 가방의 은화)
        mmorpg.fabric.economy.Wallet.set(sp, mmorpg.core.Economy.Kind.SILVER, 50);
        Forms.answer(sp, FIRST, null);
        Forms.answer(sp, 11, null);
        ItemStack now = sp.getInventory().getItem(2);
        h.assertTrue(now.is(RpgItems.byId(step.to().id())), "raised to 35: " + now);
        h.assertTrue(WeaponEnhance.of(now) == 4, "enhance kept " + WeaponEnhance.of(now));
        h.assertTrue(now.get(DataComponents.CUSTOM_NAME) != null && now.get(DataComponents.CUSTOM_NAME).getString().equals("내 검"), "anvil name kept");
        h.assertTrue(Inv.money(sp) == 100 - 64 && RpgGearTests.countIn(sp, ore()) == 6, "paid: " + Inv.money(sp) + " / " + RpgGearTests.countIn(sp, ore()));
        h.assertTrue(body(sp).contains("완료"), "done message: " + body(sp));
        finish(h, sp);
    }

    /**
     * 2026-12-11 무기 컨셉: 컨셉 무기의 레벨 올리기 (심해 검 30 → 35 — 같은 컨셉의 다음 단계 아이템): 비용은 예전 영웅과 같고 (실버 64 · 별철 광석 4),
     * 굴려진 부옵션 · 강화 단계가 그대로 따라감. 확인 창의 무기 설명에 그 부옵션이 보임
     */
    @GameTest(maxTicks = 40)
    public void raiseConceptWeaponKeepsSubs(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        Forms.HEADLESS.add(sp.getUUID());
        Weapon w30 = Weapons.conceptWeapon("sword", "abyss", 30);
        Weapons.SmithStep step = Weapons.nextLevelOf(w30);
        h.assertTrue(step != null && step.to().id().equals("rpg:sword_abyss_l35") && step.emerald() == 64 && step.ore() == 4, "concept smith step " + step);
        ItemStack stack = new ItemStack(RpgItems.byId(w30.id()));
        WeaponEnhance.write(stack, 3);
        List<mmorpg.core.ArmorGear.Sub> subs = List.of(new mmorpg.core.ArmorGear.Sub("crit", 0.7), new mmorpg.core.ArmorGear.Sub("boss", 1.1),
                new mmorpg.core.ArmorGear.Sub("aspd", 0.9));
        mmorpg.fabric.gear.WeaponData.set(stack, subs);
        sp.getInventory().setItem(2, stack);
        mmorpg.fabric.economy.Wallet.set(sp, mmorpg.core.Economy.Kind.SILVER, 100);
        sp.getInventory().setItem(21, new ItemStack(ore(), 10));
        Smith.smithLoop(sp, "smith", null);
        FormNet.ChestPayload c = chest(sp);
        h.assertTrue(c != null && c.title().contains("레벨 올리기") && c.slots().get(FIRST).icon().item().is(RpgItems.byId(w30.id())), "raise window lists the concept weapon");
        Forms.answer(sp, FIRST, null);
        c = chest(sp);
        String shown = c == null ? "" : String.join(" ", c.slots().get(13).lore());
        h.assertTrue(c != null && c.title().contains("레벨 제한 올리기") && c.slots().get(13).icon().item().is(RpgItems.byId("rpg:sword_abyss_l35")) && shown.contains("치명타 확률")
                && shown.contains("보스 피해") && !shown.contains("얻을 때"), "confirm shows the next tier with the kept sub options: " + shown);
        Forms.answer(sp, 11, null);
        ItemStack now = sp.getInventory().getItem(2);
        h.assertTrue(now.is(RpgItems.byId("rpg:sword_abyss_l35")) && WeaponEnhance.of(now) == 3 && mmorpg.fabric.gear.WeaponData.subs(now).equals(subs),
                "raised with the same enhance · subs: " + now + " " + mmorpg.fabric.gear.WeaponData.subs(now));
        h.assertTrue(Inv.money(sp) == 100 - 64 && RpgGearTests.countIn(sp, ore()) == 6 && body(sp).contains("완료"), "paid: " + Inv.money(sp) + " · " + body(sp));
        finish(h, sp);
    }

    /**
     * 0.36.0 초월 무기 레벨 올리기 40 → 45: 골드 15 + 공허 독주머니 40 · 균열 칼날 20 — 하나라도 모자라면 그대로, 채우면 내고 45렙 무기 (강화 단계 그대로).
     * 60렙 초월 무기는 목록에 없음
     */
    @GameTest(maxTicks = 40)
    public void raiseTranscendWeapon(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        Forms.HEADLESS.add(sp.getUUID());
        Weapon w40 = Weapons.weaponFrom("sword", 40, "transcend");
        Weapons.SmithStep step = Weapons.nextLevelOf(w40);
        h.assertTrue(step != null && step.to().level() == 45 && step.gold() == 15 && step.items().size() == 2, "smith step " + (step == null ? null : step.items()));
        Item leaper = mmorpg.fabric.ui.Icon.itemById("rpg:loot_void_leaper");
        Item stalker = mmorpg.fabric.ui.Icon.itemById("rpg:loot_void_stalker");
        h.assertTrue(leaper != null && stalker != null, "void loot items");
        ItemStack stack = new ItemStack(RpgItems.byId(w40.id()));
        WeaponEnhance.write(stack, 3);
        sp.getInventory().setItem(2, stack);
        sp.getInventory().setItem(5, new ItemStack(RpgItems.byId(Weapons.weaponFrom("sword", 60, "transcend").id())));
        sp.getInventory().setItem(20, new ItemStack(leaper, 40));
        sp.getInventory().setItem(21, new ItemStack(stalker, 19));
        mmorpg.fabric.economy.Wallet.set(sp, mmorpg.core.Economy.Kind.GOLD, 20);
        List<Smith.Raise> list = Smith.raisable(sp);
        h.assertTrue(list.size() == 1 && list.get(0).slot() == 2 && list.get(0).goldStep() && list.get(0).gold() == 15, "only the 40렙 sword is raisable: " + list.size());
        Smith.smithLoop(sp, "smith", null);
        FormNet.ChestPayload c = chest(sp);
        h.assertTrue(c != null && c.title().contains("레벨 올리기") && c.slots().get(FIRST).icon().item().is(RpgItems.byId(w40.id())), "raise window");
        // 균열 칼날 19 < 20: 그대로
        Forms.answer(sp, FIRST, null);
        h.assertTrue(chest(sp) != null && chest(sp).title().contains("레벨 제한 올리기"), "confirm window");
        Forms.answer(sp, 11, null);
        h.assertTrue(body(sp).contains("재료 부족") && body(sp).contains("균열 칼날 1"), "lack: " + body(sp));
        h.assertTrue(RpgGearTests.countIn(sp, leaper) == 40 && RpgGearTests.countIn(sp, stalker) == 19
                && mmorpg.fabric.economy.Wallet.total(sp, mmorpg.core.Economy.Kind.GOLD) == 20 && sp.getInventory().getItem(2).is(RpgItems.byId(w40.id())), "nothing changed");
        // 하나를 더 주고 다시
        sp.getInventory().setItem(22, new ItemStack(stalker, 1));
        Forms.answer(sp, FIRST, null);
        Forms.answer(sp, 11, null);
        ItemStack now = sp.getInventory().getItem(2);
        h.assertTrue(now.is(RpgItems.byId(step.to().id())), "raised to 45: " + now);
        h.assertTrue(WeaponEnhance.of(now) == 3, "enhance kept " + WeaponEnhance.of(now));
        h.assertTrue(RpgGearTests.countIn(sp, leaper) == 0 && RpgGearTests.countIn(sp, stalker) == 0
                && mmorpg.fabric.economy.Wallet.total(sp, mmorpg.core.Economy.Kind.GOLD) == 5, "paid gold 15 + materials");
        h.assertTrue(body(sp).contains("완료"), "done message: " + body(sp));
        Weapon w45 = RpgCombat.weaponOf(now);
        h.assertTrue(w45 != null && w45.level() == 45 && w45.damage() > w40.damage() && w45.critChance() == w40.critChance(), "45렙: damage up, crit same");
        finish(h, sp);
    }

    /** 제작 창의 장비 분해 쪽으로 (윗줄 가운데 칸 = 다음 쪽 — 처음 여는 쪽은 가진 재료로 정해짐) */
    private static boolean toSalvagePage(ServerPlayer sp) {
        for (int i = 0; i < 6; i++) {
            FormNet.ChestPayload c = chest(sp);
            if (c != null && c.title().contains("장비 분해")) return true;
            Forms.answer(sp, 4, null);
        }
        return chest(sp) != null && chest(sp).title().contains("장비 분해");
    }

    /**
     * 2026-12-11 장비 분해 (대장장이 제작 창 넷째 쪽 — 예전 갑옷 제작 자리, 사용자 "제작은 안하고 … 안쓰는 장비나 큐브는 장비분해로 골드로"): 가방의 갑옷 · 장비 큐브가 목록에
     * (입은 갑옷 · 상점에서 산 갑옷은 아님) → 일반 갑옷 칸 = 바로 분해 (골드 = ArmorGear.salvageGold) → 영웅 갑옷 칸 = 확인 창 (취소면 그대로 · 분해면 골드) →
     * 큐브 묶음 = 하나 / 모두 (ArmorGear.cubeGold) → 한꺼번에 (일반 · 희귀 — 강화한 것은 빼고) → 강화한 갑옷 = 확인 창 → 빈 목록 → 윗줄 가운데 칸: 장신구 쪽 → 일반 쪽
     */
    @GameTest(maxTicks = 40)
    public void salvageGear(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        Forms.HEADLESS.add(sp.getUUID());
        h.assertTrue(Salvage.enabled() && Smith.CRAFT_PAGES.size() == 7 && Smith.salvagePage(5) && Smith.salvagePageIndex() == 5 && Smith.artifactPage(6),
                "salvage page " + Smith.CRAFT_PAGES);
        ArmorGear.Island isle = ArmorGear.island("sands");
        ArmorGear.Def commonChest = ArmorGear.def("sands", ArmorGear.sets("sands", "common").get(0), "chest");
        ArmorGear.Def heroChest = ArmorGear.def("sands", ArmorGear.sets("sands", "hero").get(0), "chest");
        ArmorGear.Def rareHelm = ArmorGear.def("sands", ArmorGear.sets("sands", "rare").get(0), "helmet");
        ArmorGear.Def commonBoots = ArmorGear.def("sands", ArmorGear.sets("sands", "common").get(1), "boots");
        ArmorGear.Def topHelm = ArmorGear.def("sands", ArmorGear.sets("sands", "transcend").get(0), "helmet");
        int gCommon = ArmorGear.salvageGold(commonChest, "common");
        int gHero = ArmorGear.salvageGold(heroChest, "hero");
        int gRare = ArmorGear.salvageGold(rareHelm, "rare");
        int gCube = ArmorGear.cubeGold(isle);
        h.assertTrue(gCommon == 1 && gRare == 1 && gHero == 6 && gCube == 1, "sands (8렙) gold " + gCommon + " " + gRare + " " + gHero + " " + gCube);
        Item cube = GearItems.cubeItem("sands");
        h.assertTrue(cube != null && new ItemStack(cube).getMaxStackSize() == 64 && GearItems.cubes().size() == 12, "cube items " + GearItems.cubes().size());
        // 가방: 0 일반 갑옷 · 1 영웅 갑옷 · 2 큐브 ×3 · 3 상점에서 산 갑옷 (골드 없음) · 4 희귀 투구 · 5 일반 신발 +2 / 입은 것: 초월 투구
        sp.getInventory().setItem(0, mmorpg.fabric.gear.ArmorData.create(commonChest, "common", List.of(), 0));
        sp.getInventory().setItem(1, mmorpg.fabric.gear.ArmorData.create(heroChest, "hero", List.of(new ArmorGear.Sub("hp", 1.0)), 0));
        sp.getInventory().setItem(2, new ItemStack(cube, 3));
        ItemStack bought = mmorpg.fabric.gear.ArmorData.markNoGold(mmorpg.fabric.gear.ArmorData.create(commonChest, "common", List.of(), 0));
        sp.getInventory().setItem(3, bought);
        sp.getInventory().setItem(4, mmorpg.fabric.gear.ArmorData.create(rareHelm, "rare", List.of(new ArmorGear.Sub("def", 1.5)), 0));
        sp.getInventory().setItem(5, mmorpg.fabric.gear.ArmorData.create(commonBoots, "common", List.of(), 2));
        sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, mmorpg.fabric.gear.ArmorData.create(topHelm, "transcend", List.of(), 0));
        h.assertTrue(Salvage.goldOf(bought) == 0 && !mmorpg.fabric.gear.ArmorData.givesGold(bought) && Salvage.goldOf(sp.getInventory().getItem(0)) == gCommon
                && Salvage.goldOf(new ItemStack(Items.DIRT)) == 0 && Salvage.goldOf(new ItemStack(cube)) == gCube, "gold of items");
        h.assertTrue(Salvage.entries(sp).size() == 5 && Salvage.bulk(sp).size() == 2, "five to salvage (not the bought one · not the worn one), two in bulk: " + Salvage.entries(sp).size());
        Smith.smithLoop(sp, "salvage", null);
        h.assertTrue(chest(sp) != null && chest(sp).title().contains("장비 분해"), "opens on the salvage page: " + (chest(sp) == null ? null : chest(sp).title()));
        Forms.answer(sp, -1, null);
        Smith.smithLoop(sp, "craft", null);
        h.assertTrue(toSalvagePage(sp), "salvage page from the craft pages: " + (chest(sp) == null ? null : chest(sp).title()));
        FormNet.ChestPayload c = chest(sp);
        h.assertTrue(c.slots().get(Salvage.FIRST).icon().item().is(GearItems.armorItem(commonChest)) && c.slots().get(Salvage.FIRST + 2).icon().item().is(cube)
                && c.slots().get(Salvage.FIRST + 2).num() == 3 && !c.slots().get(Salvage.FIRST + 4).name().isEmpty() && c.slots().get(Salvage.FIRST + 5).name().isEmpty(),
                "list: " + c.slots().get(Salvage.FIRST).name() + " / " + c.slots().get(Salvage.FIRST + 2).name());
        h.assertTrue(String.join(" ", c.slots().get(Salvage.FIRST + 1).lore()).contains("골드 +" + gHero) && c.slots().get(Salvage.ALL_SLOT).name().contains("2개"),
                "hero lore · bulk slot: " + c.slots().get(Salvage.FIRST + 1).lore() + " / " + c.slots().get(Salvage.ALL_SLOT).name());
        // 일반 갑옷: 바로 분해
        Forms.answer(sp, Salvage.FIRST, null);
        h.assertTrue(body(sp).contains("완료") && RpgGearTests.gold(sp) == gCommon && sp.getInventory().getItem(0).isEmpty(), "common chest → gold: " + body(sp) + " " + RpgGearTests.gold(sp));
        // 영웅 갑옷: 확인 창 — 취소면 그대로, 분해면 골드
        Forms.answer(sp, Salvage.FIRST, null);
        h.assertTrue(chest(sp) != null && chest(sp).title().equals("장비 분해") && chest(sp).slots().get(13).icon().item().is(GearItems.armorItem(heroChest)), "hero confirm window");
        Forms.answer(sp, 15, null);
        h.assertTrue(RpgGearTests.gold(sp) == gCommon && !sp.getInventory().getItem(1).isEmpty(), "cancel keeps the hero chest");
        Forms.answer(sp, Salvage.FIRST, null);
        Forms.answer(sp, 11, null);
        h.assertTrue(body(sp).contains("완료") && RpgGearTests.gold(sp) == gCommon + gHero && sp.getInventory().getItem(1).isEmpty(), "hero chest → gold " + RpgGearTests.gold(sp));
        // 큐브 묶음: 하나 → 모두
        Forms.answer(sp, Salvage.FIRST, null);
        h.assertTrue(chest(sp) != null && chest(sp).slots().get(4).icon().item().is(cube) && chest(sp).slots().get(13).name().contains("모두"), "cube window (one / all)");
        Forms.answer(sp, 11, null);
        h.assertTrue(RpgGearTests.gold(sp) == gCommon + gHero + gCube && sp.getInventory().getItem(2).getCount() == 2, "one cube → gold · two left " + sp.getInventory().getItem(2).getCount());
        Forms.answer(sp, Salvage.FIRST, null);
        Forms.answer(sp, 13, null);
        h.assertTrue(RpgGearTests.gold(sp) == gCommon + gHero + gCube * 3 && sp.getInventory().getItem(2).isEmpty(), "all cubes → gold " + RpgGearTests.gold(sp));
        // 한꺼번에 (일반 · 희귀 — 강화한 신발은 빼고): 희귀 투구만
        Forms.answer(sp, Salvage.ALL_SLOT, null);
        h.assertTrue(chest(sp) != null && chest(sp).body().contains("1개"), "bulk confirm: " + body(sp));
        Forms.answer(sp, 11, null);
        h.assertTrue(body(sp).contains("완료") && RpgGearTests.gold(sp) == gCommon + gHero + gCube * 3 + gRare && sp.getInventory().getItem(4).isEmpty()
                && !sp.getInventory().getItem(5).isEmpty(), "bulk took the rare helmet only " + RpgGearTests.gold(sp));
        // 강화한 일반 신발: 확인 창
        Forms.answer(sp, Salvage.FIRST, null);
        h.assertTrue(chest(sp) != null && chest(sp).body().contains("강화 +2"), "enhanced confirm: " + body(sp));
        Forms.answer(sp, 11, null);
        int total = gCommon + gHero + gCube * 3 + gRare + gCommon;
        h.assertTrue(RpgGearTests.gold(sp) == total && Salvage.entries(sp).isEmpty() && body(sp).contains("완료"), "all gone, gold " + RpgGearTests.gold(sp) + " = " + total);
        // 남은 것: 상점에서 산 갑옷 · 입은 초월 투구
        h.assertTrue(ItemStack.isSameItemSameComponents(sp.getInventory().getItem(3), bought)
                && sp.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(GearItems.armorItem(topHelm)), "bought · worn armor untouched");
        // 한꺼번에 칸: 분해할 것이 없으면 그대로 · 윗줄 가운데 칸: 장신구 쪽 → 일반 쪽
        Forms.answer(sp, Salvage.ALL_SLOT, null);
        h.assertTrue(chest(sp) != null && chest(sp).title().contains("장비 분해") && RpgGearTests.gold(sp) == total, "nothing in bulk: " + (chest(sp) == null ? null : chest(sp).title()));
        Forms.answer(sp, 4, null);
        h.assertTrue(chest(sp) != null && chest(sp).title().contains("장신구"), "next page: " + (chest(sp) == null ? null : chest(sp).title()));
        Forms.answer(sp, 4, null);
        // 2026-12-11 무기 컨셉: 무기 제작 쪽이 등급 다섯 (일반 → 초월) 이라 마지막 쪽 다음은 일반 쪽
        h.assertTrue(chest(sp) != null && chest(sp).title().contains("일반"), "then: " + (chest(sp) == null ? null : chest(sp).title()));
        finish(h, sp);
    }

    /**
     * 2026-12-12 무기 분해 (사용자 "골드 벌리게 해도 상관 없음 오히려 바라던거임"): 가방의 컨셉 무기가 장비 분해 목록에 (골드 = WeaponConcepts.salvageGold) —
     * 상점에서 산 무기 · 예전 무기에서 바뀐 무기 · 시험용 무기 · 낮은 레벨의 일반 무기는 아님, 한꺼번에 분해에는 들지 않음. 가방의 일반 무기 = 바로 분해 →
     * 핫바에 둔 희귀 무기 = 확인 창 (취소면 그대로) → 강화한 고귀 무기 = 확인 창 (강화 +3) → 레바테인 (영웅) = 확인 창. 큐브 자동분해 단계 칸: 누를 때마다 한 단계
     */
    @GameTest(maxTicks = 40)
    public void salvageWeapons(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        Forms.HEADLESS.add(sp.getUUID());
        Weapon frost = Weapons.conceptWeapon("sword", "frost", 30);
        Weapon bamboo = Weapons.conceptWeapon("dagger", "bamboo", 20);
        Weapon star = Weapons.conceptWeapon("axe", "starsteel", 40);
        Weapon lae = Weapons.conceptWeapon("greatsword", "laevateinn", 50);
        Weapon trainee = Weapons.conceptWeapon("sword", "trainee", 0);
        Weapon steel = Weapons.conceptWeapon("sword", "steel", 20);
        h.assertTrue(mmorpg.core.WeaponConcepts.salvageGold(frost) == 2 && mmorpg.core.WeaponConcepts.salvageGold(bamboo) == 1 && mmorpg.core.WeaponConcepts.salvageGold(star) == 4
                && mmorpg.core.WeaponConcepts.salvageGold(lae) == 13 && mmorpg.core.WeaponConcepts.salvageGold(trainee) == 0, "weapon gold by grade · level");
        // 가방: 0 (핫바) 서리 검 · 9 대나무 단검 · 10 별철 도끼 +3 · 11 상점에서 산 강철 검 · 12 예전 초월 검에서 바뀐 레바테인 · 13 시험용 검 · 14 수련생 검 (0렙) · 15 레바테인 마검
        ItemStack frostItem = mmorpg.fabric.gear.WeaponData.fresh(mmorpg.fabric.shop.Shop.weaponItem(frost));
        sp.getInventory().setItem(0, frostItem);
        sp.getInventory().setItem(9, mmorpg.fabric.gear.WeaponData.fresh(mmorpg.fabric.shop.Shop.weaponItem(bamboo)));
        ItemStack starItem = mmorpg.fabric.gear.WeaponData.fresh(mmorpg.fabric.shop.Shop.weaponItem(star));
        WeaponEnhance.write(starItem, 3);
        sp.getInventory().setItem(10, starItem);
        ItemStack bought = mmorpg.fabric.gear.WeaponData.markNoGold(mmorpg.fabric.shop.Shop.weaponItem(steel));
        sp.getInventory().setItem(11, bought);
        ItemStack converted = mmorpg.fabric.gear.WeaponConvert.convert(new ItemStack(RpgItems.byId("rpg:sword_l40_transcend")));
        sp.getInventory().setItem(12, converted);
        ItemStack trial = mmorpg.fabric.quest.QuestRewards.trialItem("sword");
        sp.getInventory().setItem(13, trial);
        sp.getInventory().setItem(14, mmorpg.fabric.gear.WeaponData.fresh(mmorpg.fabric.shop.Shop.weaponItem(trainee)));
        sp.getInventory().setItem(15, mmorpg.fabric.gear.WeaponData.fresh(mmorpg.fabric.shop.Shop.weaponItem(lae)));
        h.assertTrue(mmorpg.fabric.gear.WeaponData.subs(frostItem).size() == 1 && mmorpg.fabric.gear.WeaponData.givesGold(frostItem) && !mmorpg.fabric.gear.WeaponData.noGold(frostItem),
                "a made weapon gives gold");
        h.assertTrue(mmorpg.fabric.gear.WeaponData.noGold(bought) && mmorpg.fabric.gear.WeaponData.rolled(bought) && Salvage.goldOf(bought) == 0, "a shop weapon gives no gold");
        h.assertTrue(converted != null && mmorpg.fabric.gear.WeaponData.concept(converted) != null && "laevateinn".equals(mmorpg.fabric.gear.WeaponData.concept(converted).concept())
                && mmorpg.fabric.gear.WeaponData.noGold(converted) && mmorpg.fabric.gear.WeaponData.subs(converted).size() == 3 && Salvage.goldOf(converted) == 0,
                "a converted old weapon gives no gold");
        h.assertTrue(!trial.isEmpty() && Salvage.goldOf(trial) == 0 && Salvage.goldOf(sp.getInventory().getItem(14)) == 0, "trial · low level common weapons give no gold");
        String boughtTip = tooltip(bought);
        h.assertTrue(boughtTip.contains("분해 골드 없음") && !tooltip(frostItem).contains("골드 없음"), "tooltip says no gold: " + boughtTip);
        // 레벨을 올린 무기 · 다시 적은 부옵션도 표시를 그대로 가져감
        ItemStack raisedTo = mmorpg.fabric.shop.Shop.weaponItem(Weapons.conceptWeapon("sword", "laevateinn", 45));
        mmorpg.fabric.gear.WeaponData.copy(converted, raisedTo);
        h.assertTrue(mmorpg.fabric.gear.WeaponData.noGold(raisedTo) && mmorpg.fabric.gear.WeaponData.subs(raisedTo).equals(mmorpg.fabric.gear.WeaponData.subs(converted)), "raise keeps the mark");
        mmorpg.fabric.gear.WeaponData.set(raisedTo, List.of());
        h.assertTrue(mmorpg.fabric.gear.WeaponData.noGold(raisedTo), "set keeps the mark");
        // 상점에서 산 무기 (진짜 사는 길): 골드 없음 표시
        mmorpg.fabric.economy.Wallet.set(sp, mmorpg.core.Economy.Kind.SILVER, 5000);
        Weapon blue = Weapons.current("sword", 40, "rare");
        h.assertTrue(blue != null && blue.concept() != null && mmorpg.core.WeaponConcepts.salvageGold(blue) == 2, "shop sells the rare 40 raw sword " + (blue == null ? null : blue.id()));
        String err = mmorpg.fabric.shop.Shop.purchaseQuiet(sp, blue);
        int boughtAt = -1;
        for (int i = 0; i < Inv.SIZE; i++) if (sp.getInventory().getItem(i).is(RpgItems.byId(blue.id()))) boughtAt = i;
        h.assertTrue(err == null && boughtAt >= 0 && mmorpg.fabric.gear.WeaponData.noGold(sp.getInventory().getItem(boughtAt)) && Salvage.entryAt(sp, boughtAt) == null,
                "bought in the shop → no gold: " + err + " @" + boughtAt);
        sp.getInventory().setItem(boughtAt, ItemStack.EMPTY);

        List<Salvage.Entry> list = Salvage.entries(sp);
        // 2027-01-01 레바테인은 골드가 없어도 (예전 무기에서 바뀐 것) 조각을 돌려줌 — 미스틸테인 재료
        h.assertTrue(list.size() == 5 && list.get(0).slot() == 0 && list.get(1).slot() == 9 && list.get(2).slot() == 10 && list.get(3).slot() == 12 && list.get(4).slot() == 15
                && Salvage.bulk(sp).isEmpty(), "five weapons to salvage, none in bulk: " + list.size());
        net.minecraft.world.item.Item shard = mmorpg.fabric.ui.Icon.itemById("rpg:laevateinn_shard");
        int per = mmorpg.core.SilverScale.mats(10);
        h.assertTrue(shard != null && list.get(3).gold() == 0 && list.get(3).back() != null && list.get(3).back().count() == per && list.get(0).back() == null, "a converted laevateinn gives shards only");
        h.assertTrue(list.get(0).precious() && list.get(0).preciousWhy().contains("핫바") && !list.get(1).precious() && list.get(2).preciousWhy().contains("강화 +3")
                && list.get(4).preciousWhy().contains("영웅") && list.get(0).isWeapon() && list.get(2).enh() == 3 && list.get(4).gold() == 13, "which ones ask first");
        Smith.smithLoop(sp, "salvage", null);
        FormNet.ChestPayload c = chest(sp);
        h.assertTrue(c != null && c.title().contains("장비 분해") && c.slots().get(Salvage.FIRST).icon().item().is(RpgItems.byId(frost.id()))
                && c.slots().get(Salvage.FIRST + 4).icon().item().is(RpgItems.byId(lae.id())) && c.slots().get(Salvage.FIRST + 5).name().isEmpty(), "weapon list on the salvage page");
        String oldLore = String.join(" ", c.slots().get(Salvage.FIRST + 3).lore());
        String laeLore = String.join(" ", c.slots().get(Salvage.FIRST + 4).lore());
        h.assertTrue(oldLore.contains("레바테인 조각 +" + per) && !oldLore.contains("골드 +") && laeLore.contains("골드 +13") && laeLore.contains("레바테인 조각 +" + per),
                "laevateinn lore: " + oldLore + " / " + laeLore);
        String frostLore = String.join(" ", c.slots().get(Salvage.FIRST).lore());
        String bambooLore = String.join(" ", c.slots().get(Salvage.FIRST + 1).lore());
        h.assertTrue(frostLore.contains("골드 +2") && frostLore.contains("확인 창") && frostLore.contains("핫바") && bambooLore.contains("골드 +1") && bambooLore.contains("바로 분해"),
                "weapon lore: " + frostLore + " / " + bambooLore);
        h.assertTrue(c.slots().get(Salvage.AUTO_SLOT).name().contains("큐브 자동분해") && c.slots().get(Salvage.AUTO_SLOT).name().contains("꺼짐"),
                "auto salvage slot: " + c.slots().get(Salvage.AUTO_SLOT).name());
        // 가방의 일반 무기: 바로 분해
        Forms.answer(sp, Salvage.FIRST + 1, null);
        h.assertTrue(body(sp).contains("완료") && RpgGearTests.gold(sp) == 1 && sp.getInventory().getItem(9).isEmpty(), "common dagger → gold: " + body(sp));
        // 핫바에 둔 희귀 무기: 확인 창 — 취소면 그대로, 분해면 골드
        Forms.answer(sp, Salvage.FIRST, null);
        h.assertTrue(chest(sp) != null && chest(sp).title().equals("장비 분해") && chest(sp).body().contains("핫바"), "hotbar weapon asks first: " + body(sp));
        Forms.answer(sp, 15, null);
        h.assertTrue(RpgGearTests.gold(sp) == 1 && !sp.getInventory().getItem(0).isEmpty(), "cancel keeps the sword");
        Forms.answer(sp, Salvage.FIRST, null);
        Forms.answer(sp, 11, null);
        h.assertTrue(body(sp).contains("완료") && RpgGearTests.gold(sp) == 3 && sp.getInventory().getItem(0).isEmpty(), "rare sword → gold " + RpgGearTests.gold(sp));
        // 강화한 고귀 무기: 확인 창 (강화 +3)
        Forms.answer(sp, Salvage.FIRST, null);
        h.assertTrue(chest(sp) != null && chest(sp).body().contains("강화 +3") && chest(sp).body().contains("무기"), "enhanced weapon confirm: " + body(sp));
        Forms.answer(sp, 11, null);
        h.assertTrue(RpgGearTests.gold(sp) == 7 && sp.getInventory().getItem(10).isEmpty(), "noble axe → gold " + RpgGearTests.gold(sp));
        // 2027-01-01 예전 무기에서 바뀐 레바테인: 확인 창 → 골드 없이 조각만
        Forms.answer(sp, Salvage.FIRST, null);
        h.assertTrue(chest(sp) != null && chest(sp).body().contains("레바테인 조각 +" + per) && !chest(sp).body().contains("골드"), "converted laevateinn confirm: " + body(sp));
        Forms.answer(sp, 11, null);
        h.assertTrue(body(sp).contains("완료") && RpgGearTests.gold(sp) == 7 && sp.getInventory().getItem(12).isEmpty() && Inv.count(sp, shard) == per,
                "converted laevateinn → shards " + Inv.count(sp, shard) + ": " + body(sp));
        // 레바테인 (2026-12-31 영웅): 강화하지 않았어도 고귀 이상은 확인 창
        Forms.answer(sp, Salvage.FIRST, null);
        h.assertTrue(chest(sp) != null && chest(sp).title().equals("장비 분해") && chest(sp).slots().get(13).icon().item().is(RpgItems.byId(lae.id())), "laevateinn (hero) confirm window");
        Forms.answer(sp, 11, null);
        h.assertTrue(body(sp).contains("완료") && RpgGearTests.gold(sp) == 20 && Salvage.entries(sp).isEmpty() && Inv.count(sp, shard) == per * 2,
                "laevateinn → gold · shards " + RpgGearTests.gold(sp) + " · " + Inv.count(sp, shard));
        // 남은 것: 상점 · 시험용 · 수련생
        h.assertTrue(!sp.getInventory().getItem(11).isEmpty() && !sp.getInventory().getItem(13).isEmpty()
                && !sp.getInventory().getItem(14).isEmpty(), "no-gold weapons untouched");
        // 큐브 자동분해 단계 칸: 누를 때마다 한 단계 (꺼짐 → 일반 이하 → … → 영웅 이하 → 꺼짐)
        Forms.answer(sp, Salvage.AUTO_SLOT, null);
        h.assertTrue(mmorpg.fabric.gear.CubeAuto.step(sp) == 1 && body(sp).contains("큐브 자동분해") && body(sp).contains("일반 이하")
                && chest(sp).slots().get(Salvage.AUTO_SLOT).name().contains("일반 이하"), "auto salvage step 1: " + body(sp));
        for (int i = 0; i < 3; i++) Forms.answer(sp, Salvage.AUTO_SLOT, null);
        h.assertTrue(mmorpg.fabric.gear.CubeAuto.step(sp) == 4 && chest(sp).slots().get(Salvage.AUTO_SLOT).name().contains("영웅 이하"), "auto salvage step 4: " + body(sp));
        Forms.answer(sp, Salvage.AUTO_SLOT, null);
        h.assertTrue(mmorpg.fabric.gear.CubeAuto.step(sp) == 0 && chest(sp).slots().get(Salvage.AUTO_SLOT).name().contains("꺼짐") && chest(sp).title().contains("장비 분해"),
                "auto salvage off again: " + body(sp));
        finish(h, sp);
    }

    /** 아이템 설명 글 (이름 빼고 — 한 줄로) */
    private static String tooltip(ItemStack stack) {
        StringBuilder sb = new StringBuilder();
        stack.getItem().appendHoverText(stack, net.minecraft.world.item.Item.TooltipContext.EMPTY, net.minecraft.world.item.component.TooltipDisplay.DEFAULT,
                line -> sb.append(line.getString()).append(' '), net.minecraft.world.item.TooltipFlag.NORMAL);
        return sb.toString();
    }

    /**
     * 2026-12-04 갑옷 강화 (무기 강화 창의 갑옷 탭 → 입은 갑옷 · 가방): 입은 갑옷 (가슴) +10 → 성공이면 그 자리에서 +11 (주옵션 × 1.6 · 벗지 않음), 실패면 재료만 쓰고 그대로 (단계
     * 하락 없음), 강화석 · 빛나는 강화석 소모 — 상한 없음
     */
    @GameTest(maxTicks = 120)
    public void enhanceArmor(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        sp.setExperienceLevels(45);
        Forms.HEADLESS.add(sp.getUUID());
        ArmorGear.Def d = ArmorGear.def("shieldwall", "critDmg", "chest");
        ItemStack chestItem = mmorpg.fabric.gear.ArmorData.create(d, "hero", List.of(new ArmorGear.Sub("atk", 1.0)), 10);
        sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, chestItem);
        mmorpg.fabric.gear.ArmorSystem.armorTick(sp);
        double main10 = mmorpg.fabric.gear.ArmorSystem.total(sp, "critDmg");
        ArmorGear.EnhCost c = ArmorGear.enhanceCost(10, "hero");
        h.assertTrue(c.rate() > 0 && c.rate() < 0.2 && c.stone() > 0 && c.bright() > 0, "+10 → +11 cost " + c);
        sp.getInventory().setItem(20, new ItemStack(stone(), c.stone() * 2));
        sp.getInventory().setItem(21, new ItemStack(bright(), c.bright() * 2));
        mmorpg.fabric.smith.ArmorEnhance.rand = () -> 0.0; // (갑옷 강화만의 난수 — 무기 강화 시험의 EnhanceWindow.rand 와 섞이지 않음)
        Smith.smithLoop(sp, "enhance", null);
        FormNet.ChestPayload w = chest(sp);
        h.assertTrue(w != null && w.title().contains("무기 강화") && w.slots().get(7).name().contains("갑옷 강화"), "armor tab on the weapon window");
        Forms.answer(sp, 7, null);
        h.assertTrue(chest(sp) != null && chest(sp).title().contains("갑옷 강화"), "armor window: " + (chest(sp) == null ? null : chest(sp).title()));
        int chestSlot = mmorpg.fabric.smith.ArmorEnhance.WORN_FIRST + 1;
        h.assertTrue(chest(sp).slots().get(chestSlot).name().contains("+10"), "worn chest +10: " + chest(sp).slots().get(chestSlot).name());
        Forms.answer(sp, chestSlot, null);
        h.assertTrue(chest(sp) != null && chest(sp).title().contains("+10 → +11"), "confirm: " + (chest(sp) == null ? null : chest(sp).title()));
        Forms.answer(sp, 11, null);
        h.assertTrue(RpgGearTests.countIn(sp, stone()) == c.stone() * 2, "materials taken only at the end");
        h.runAfterDelay(ANIM + 3, () -> {
            ItemStack now = sp.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
            ArmorGear.Worn worn = mmorpg.fabric.gear.ArmorData.worn(now);
            h.assertTrue(worn != null && worn.enh() == 11 && worn.subs().size() == 1 && worn.grade().equals("hero"), "worn +11 " + (worn == null ? null : worn.enh()));
            h.assertTrue(RpgGearTests.countIn(sp, stone()) == c.stone() && RpgGearTests.countIn(sp, bright()) == c.bright(), "paid once");
            mmorpg.fabric.gear.ArmorSystem.armorTick(sp);
            double main11 = mmorpg.fabric.gear.ArmorSystem.total(sp, "critDmg");
            double want = ArmorGear.mainValue(d, "hero", 11);
            h.assertTrue(main11 > main10 && Math.abs(main11 - want) < 0.11, "main " + main10 + " → " + main11 + " (want " + want + ")");
            h.assertTrue(body(sp).contains("성공"), "success text: " + body(sp));
            // 실패: 단계 그대로 · 재료만
            ArmorGear.EnhCost c11 = ArmorGear.enhanceCost(11, "hero");
            sp.getInventory().setItem(20, new ItemStack(stone(), c11.stone()));
            sp.getInventory().setItem(21, new ItemStack(bright(), c11.bright()));
            mmorpg.fabric.smith.ArmorEnhance.rand = () -> 0.999;
            Forms.answer(sp, chestSlot, null);
            Forms.answer(sp, 11, null);
            h.runAfterDelay(ANIM + 3, () -> {
                ArmorGear.Worn w2 = mmorpg.fabric.gear.ArmorData.worn(sp.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST));
                h.assertTrue(w2 != null && w2.enh() == 11, "fail keeps +11 " + (w2 == null ? null : w2.enh()));
                h.assertTrue(RpgGearTests.countIn(sp, stone()) == 0 && RpgGearTests.countIn(sp, bright()) == 0, "materials used on failure");
                h.assertTrue(body(sp).contains("그대로"), "fail text: " + body(sp));
                mmorpg.fabric.smith.ArmorEnhance.rand = Math::random;
                finish(h, sp);
            });
        });
    }

    /**
     * 2026-12-11 무기 제작 (무기 컨셉 — 영웅 쪽의 심해): 컨셉 칸 → 종류 고르기 → 확인 창. 별철 광석이 하나 모자라면 아무것도 쓰지 않음, 채우면 재료 · 실버 ·
     * 별철 광석을 내고 컨셉 무기 (부옵션 셋을 굴림). 윗줄 왼쪽 = 컨셉 창으로, 윗줄 가운데 = 다음 쪽 (초월)
     */
    @GameTest(maxTicks = 40)
    public void craftBossWeapon(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        Forms.HEADLESS.add(sp.getUUID());
        int page = -1;
        for (int p = 0; p < Smith.CRAFT_PAGES.size(); p++) if (Smith.CRAFT_PAGES.get(p).grade().equals("hero")) page = p;
        List<Smith.Group> groups = Smith.craftGroups(Smith.craftRecipes(), page);
        h.assertTrue(page == 3 && groups.size() == 3 && groups.get(2).concept().equals("laevateinn") && groups.get(2).level() == 50 && groups.get(0).concept().equals("abyss") && groups.get(0).level() == 30 && groups.get(1).concept().equals("worldtree")
                && groups.get(1).level() == 40 && !groups.get(0).sameMats(), "hero page: abyss 30 · worldtree 40 · laevateinn 50 (" + groups.size() + ")");
        Smith.Recipe r = groups.get(0).recipes().get(0);
        for (Smith.Mat m : r.mats()) sp.getInventory().add(new ItemStack(m.item(), m.count()));
        mmorpg.fabric.economy.Wallet.set(sp, mmorpg.core.Economy.Kind.SILVER, r.emerald() + 5);
        sp.getInventory().setItem(31, new ItemStack(ore(), r.ore() - 1));
        Item weapon = RpgItems.byId(r.w().id());
        h.assertTrue(weapon != null && "abyss".equals(r.w().concept()) && r.ore() > 0, "abyss weapon " + r.w().id());
        Smith.openCraftPage(sp, page);
        FormNet.ChestPayload c = chest(sp);
        h.assertTrue(c != null && c.title().contains("무기 제작") && c.title().contains("영웅"), "craft window (hero page): " + (c == null ? null : c.title()));
        h.assertTrue(c.slots().get(9).icon().item().is(weapon) && c.slots().get(9).name().contains("심해 무기"), "abyss group at slot 9 " + c.slots().get(9).name());
        Forms.answer(sp, 9, null);
        c = chest(sp);
        h.assertTrue(c != null && c.title().contains("심해") && c.slots().get(9).icon().item().is(weapon), "type window: " + (c == null ? null : c.title()));
        Forms.answer(sp, 9, null);
        h.assertTrue(chest(sp) != null && chest(sp).title().contains("보스 무기 제작"), "confirm window");
        Forms.answer(sp, 11, null);
        h.assertTrue(body(sp).contains("재료 부족") && body(sp).contains("별철 광석 1") && chest(sp).title().contains("심해"), "lack (back on the type window): " + body(sp));
        for (Smith.Mat m : r.mats()) h.assertTrue(RpgGearTests.countIn(sp, m.item()) == m.count(), "kept " + m.name());
        h.assertTrue(Inv.money(sp) == r.emerald() + 5 && RpgGearTests.countIn(sp, weapon) == 0, "nothing used");
        // 별철 광석을 채우고 다시
        sp.getInventory().setItem(32, new ItemStack(ore(), 1));
        Forms.answer(sp, 9, null);
        Forms.answer(sp, 11, null);
        h.assertTrue(body(sp).contains("완료"), "done: " + body(sp));
        for (Smith.Mat m : r.mats()) h.assertTrue(RpgGearTests.countIn(sp, m.item()) == 0, "used " + m.name());
        h.assertTrue(Inv.money(sp) == 5 && RpgGearTests.countIn(sp, ore()) == 0, "paid: " + Inv.money(sp));
        h.assertTrue(RpgGearTests.countIn(sp, weapon) == 1, "got " + r.w().id());
        ItemStack made = ItemStack.EMPTY;
        for (int i = 0; i < 36; i++) if (sp.getInventory().getItem(i).is(weapon)) made = sp.getInventory().getItem(i);
        h.assertTrue(mmorpg.fabric.gear.WeaponData.rolled(made) && mmorpg.fabric.gear.WeaponData.subs(made).size() == 3, "three sub options rolled "
                + mmorpg.fabric.gear.WeaponData.subs(made));
        // 윗줄 왼쪽 칸: 컨셉 창으로 → 윗줄 가운데 칸: 초월 쪽
        Forms.answer(sp, 0, null);
        h.assertTrue(chest(sp) != null && chest(sp).title().contains("영웅"), "back on the hero page: " + (chest(sp) == null ? null : chest(sp).title()));
        Forms.answer(sp, 4, null);
        h.assertTrue(chest(sp) != null && chest(sp).title().contains("초월"), "other page: " + (chest(sp) == null ? null : chest(sp).title()));
        finish(h, sp);
    }
}
