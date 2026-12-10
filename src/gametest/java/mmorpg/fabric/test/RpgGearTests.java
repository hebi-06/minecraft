package mmorpg.fabric.test;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import mmorpg.core.Armor;
import mmorpg.core.ArmorGear;
import mmorpg.core.Enhance;
import mmorpg.core.Rules;
import mmorpg.core.Stats;
import mmorpg.core.Weapon;
import mmorpg.core.Weapons;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgItems;
import mmorpg.fabric.gear.WeaponEnhance;
import mmorpg.fabric.shop.Store;
import mmorpg.fabric.ui.FormNet;
import mmorpg.fabric.ui.Forms;
import mmorpg.fabric.ui.Inv;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.RpgPlayers;
import mmorpg.fabric.RpgStats;
import mmorpg.fabric.gear.ArmorData;
import mmorpg.fabric.gear.ArmorPowers;
import mmorpg.fabric.gear.ArmorSystem;
import mmorpg.fabric.gear.GearItems;
import mmorpg.fabric.gear.RpgArmorItem;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * 4단계 게임 시험 (서버): 갑옷 192 (2026-12-04 섬 갑옷 — 섬 12 × 컨셉 4 × 부위 4, 예전 280 은 등록만) · 재료 등록, 갑옷 주옵션 · 부옵션 · 방어력, 요구 레벨이 모자라면 벗겨 가방으로,
 * 초월 특수 능력 (한 부위부터), 예전 갑옷 → 새 갑옷,
 * 무기 강화 단계 (이름 · 피해 배율), 상점 창 흐름 (클라이언트 없이 — 무기 사기 · 전리품 팔기).
 */
public final class RpgGearTests {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    static ServerPlayer player(GameTestHelper h) {
        ServerPlayer sp = h.makeMockServerPlayerInLevel();
        try {
            Method m = ServerGamePacketListenerImpl.class.getDeclaredMethod("markClientLoaded");
            m.setAccessible(true);
            m.invoke(sp.connection);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cannot mark mock player loaded", e);
        }
        sp.setGameMode(GameType.SURVIVAL);
        Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
        sp.snapTo(at.x, at.y, at.z, 0F, 0F);
        RpgPlayers.onJoin(sp);
        return sp;
    }

    static void done(GameTestHelper h, ServerPlayer sp) {
        h.getLevel().getServer().getPlayerList().remove(sp);
        h.succeed();
    }

    /** 0.21.0 지갑의 실버 (보스 · 퀘스트 · 상점 판매로 받은 것) */
    static int silver(ServerPlayer sp) {
        return (int) mmorpg.fabric.economy.Wallet.get(sp, mmorpg.core.Economy.Kind.SILVER);
    }

    /** 0.21.0 지갑의 골드 */
    static int gold(ServerPlayer sp) {
        return (int) mmorpg.fabric.economy.Wallet.get(sp, mmorpg.core.Economy.Kind.GOLD);
    }

    /** 0.21.0 보스 골드가 그 보스의 범위 (ECONOMY.bossGold) 안인지 */
    static boolean bossGold(ServerPlayer sp, String boss) {
        int[] r = mmorpg.core.Economy.bossGold(boss);
        int g = gold(sp);
        return r[1] > 0 && g >= r[0] && g <= r[1];
    }

    /** 가방에서 이 아이템 수 */
    static int countIn(ServerPlayer sp, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
            ItemStack s = sp.getInventory().getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }

    /** 2026-12-04 섬 갑옷 하나 (등급 · 부옵션 · 강화) */
    private static ItemStack armor(String island, String concept, String piece, String grade, List<ArmorGear.Sub> subs) {
        return ArmorData.create(ArmorGear.def(island, concept, piece), grade, subs, 0);
    }

    /** 입은 칸의 바닐라 방어 점수 합 (새 갑옷은 0 — 방어는 RPG 방어력) */
    private static double vanillaArmor(ServerPlayer sp) {
        double[] prot = {0};
        for (EquipmentSlot slot : SLOTS) {
            sp.getItemBySlot(slot).forEachModifier(slot, (attr, mod) -> {
                if (attr.value() == Attributes.ARMOR.value()) prot[0] += mod.amount();
            });
        }
        return prot[0];
    }

    /**
     * 2026-12-04 갑옷 개편: 새 갑옷 480 (2026-12-10 섬 12 × 컨셉 10 × 부위 4 — 입는 칸 · 한 칸 1개 · 바닐라 방어 점수 없음 · 이름에 세트 이름), 예전 갑옷 280 은 등록만 (가진 것이 사라지지
     * 않게 — 눈에 띄면 새 갑옷으로), 재료
     */
    @GameTest(maxTicks = 20)
    public void gearItemsRegistered(GameTestHelper h) {
        h.assertTrue(GearItems.armor().size() == 480 && ArmorGear.all().size() == 480, "armor " + GearItems.armor().size() + " (섬 12 × 컨셉 10 × 부위 4)");
        h.assertTrue(GearItems.legacyArmor().size() == 280, "legacy armor " + GearItems.legacyArmor().size() + " (예전 280 — 공허 50렙 포함)");
        for (RpgArmorItem it : GearItems.armor()) {
            ArmorGear.Def d = it.def();
            ItemStack s = new ItemStack(it);
            Equippable eq = s.get(DataComponents.EQUIPPABLE);
            int pi = ArmorGear.PIECES.indexOf(d.piece());
            h.assertTrue(eq != null && eq.slot() == SLOTS[pi], "equippable slot " + d.id());
            h.assertTrue(s.getMaxStackSize() == 1, "stack 1 " + d.id());
            double[] prot = {0};
            s.forEachModifier(SLOTS[pi], (attr, mod) -> {
                if (attr.value() == Attributes.ARMOR.value()) prot[0] += mod.amount();
            });
            h.assertTrue(prot[0] == 0, "no vanilla armor points " + d.id() + " " + prot[0]);
            h.assertTrue(it.getName(s).getString().contains(ArmorGear.setName(d, "common") + " " + ArmorGear.pieceName(d.piece())), "name " + d.id() + ": " + it.getName(s).getString());
            // 2026-12-10 등급마다 다른 세트: 이름이 그 등급의 세트 이름
            ItemStack top = ArmorData.create(d, "transcend", List.of(), 0);
            h.assertTrue(it.getName(top).getString().contains(ArmorGear.setName(d, "transcend") + " " + ArmorGear.pieceName(d.piece()))
                    && !ArmorGear.setName(d, "transcend").equals(ArmorGear.setName(d, "common")), "transcend name " + d.id() + ": " + it.getName(top).getString());
            h.assertTrue(GearItems.armorItem(d) == it, "lookup " + d.id());
        }
        // 재료: 레이드 4 · 보스 · 전리품 · 룬 조각 · NPC 설정 도구
        for (String id : List.of("rpg:star_ore", "rpg:guard_scroll", "rpg:kraken_ink", "rpg:laevateinn_shard", "rpg:loot_troll", "rpg:rune_shard", "rpg:npc_tool")) {
            h.assertTrue(GearItems.byId(id) != null, "material " + id);
        }
        h.assertTrue(new ItemStack(GearItems.byId("rpg:star_ore")).getMaxStackSize() == 64 && new ItemStack(GearItems.NPC_TOOL).getMaxStackSize() == 1, "material stacks");
        h.succeed();
    }

    /**
     * 주옵션 · 부옵션 · 방어력: 북쪽 섬 (29렙) 생명 갑옷 희귀 네 부위 (투구에 부옵션 방어력 % +2) — 최대 체력 합 = 주옵션 합, 방어력 = 기본 합 × 1.02, 받는 피해 감소 =
     * D ÷ (D + 50), 바닐라 방어 점수 0, 최대 체력이 오름 · 하나를 벗으면 그만큼 빠짐
     */
    @GameTest(maxTicks = 20)
    public void armorOptionsAndDefense(GameTestHelper h) {
        ServerPlayer sp = player(h);
        sp.setExperienceLevels(40);
        double hpBefore = RpgHealth.maxHpOf(sp);
        List<ArmorGear.Def> set = mmorpg.fabric.shop.ArmorShop.pieces(ArmorGear.island("frost"), "hp");
        h.assertTrue(set.size() == 4, "frost hp set " + set);
        List<ArmorGear.Sub> subs = List.of(new ArmorGear.Sub("defPct", 2.0));
        for (int i = 0; i < 4; i++) sp.setItemSlot(SLOTS[i], ArmorData.create(set.get(i), "rare", i == 0 ? subs : List.of(), 0));
        ArmorSystem.armorTick(sp);
        for (int i = 0; i < 4; i++) h.assertFalse(sp.getItemBySlot(SLOTS[i]).isEmpty(), "kept " + SLOTS[i]);
        double main = 0;
        double base = 0;
        for (ArmorGear.Def d : set) {
            main += ArmorGear.mainValue(d, "rare", 0);
            base += ArmorGear.defense(d, "rare");
        }
        double hp = ArmorSystem.total(sp, "hp");
        h.assertTrue(main > 0 && Math.abs(hp - main) < 0.11, "main hp " + hp + " vs " + main);
        h.assertTrue(ArmorSystem.total(sp, "defPct") == 2.0, "sub defPct " + ArmorSystem.totals(sp));
        double def = ArmorSystem.defense(sp);
        h.assertTrue(Math.abs(def - base * 1.02) < 1e-6, "defense " + def + " vs " + base + " × 1.02");
        h.assertTrue(Math.abs(ArmorSystem.reduction(sp) - ArmorGear.reduction(def)) < 1e-9 && ArmorGear.reduction(def) < 0.9, "reduction " + ArmorSystem.reduction(sp));
        h.assertTrue(vanillaArmor(sp) == 0, "no vanilla armor points");
        double hpWorn = RpgHealth.maxHpOf(sp);
        h.assertTrue(hpWorn > hpBefore, "max hp " + hpBefore + " → " + hpWorn);
        // 갑옷 (가슴) 을 벗으면 그 주옵션만큼 빠짐
        sp.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        ArmorSystem.armorTick(sp);
        double chestMain = ArmorGear.mainValue(set.get(1), "rare", 0);
        h.assertTrue(Math.abs(ArmorSystem.total(sp, "hp") - (main - chestMain)) < 0.11, "chest off " + ArmorSystem.total(sp, "hp") + " vs " + (main - chestMain));
        h.assertTrue(RpgHealth.maxHpOf(sp) < hpWorn, "max hp falls " + RpgHealth.maxHpOf(sp));
        // 모두 벗으면 0
        for (EquipmentSlot slot : SLOTS) sp.setItemSlot(slot, ItemStack.EMPTY);
        ArmorSystem.armorTick(sp);
        h.assertTrue(ArmorSystem.totals(sp).isEmpty() && ArmorSystem.defense(sp) == 0, "all off " + ArmorSystem.totals(sp));
        done(h, sp);
    }

    /** 요구 레벨이 모자라면 벗겨 가방으로 (옵션 없음) · 크리에이티브는 그대로 — 무스펠 섬 갑옷 (50렙) 을 49렙이 입으면 벗겨짐, 50렙이면 입음 */
    @GameTest(maxTicks = 20)
    public void armorLackTakesOff(GameTestHelper h) {
        ServerPlayer sp = player(h);
        sp.setExperienceLevels(49);
        ItemStack chest = armor("muspel", "atk", "chest", "transcend", List.of());
        h.assertTrue(ArmorGear.def("muspel", "atk", "chest").level() == 50, "muspel 50");
        sp.setItemSlot(EquipmentSlot.CHEST, chest.copy());
        sp.setGameMode(GameType.CREATIVE);
        ArmorSystem.armorTick(sp);
        h.assertFalse(sp.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "creative keeps it");
        sp.setGameMode(GameType.SURVIVAL);
        ArmorSystem.armorTick(sp);
        h.assertTrue(sp.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "taken off");
        h.assertTrue(countIn(sp, chest.getItem()) == 1, "back in the bag");
        h.assertTrue(ArmorSystem.totals(sp).isEmpty() && ArmorPowers.pieces(sp, "atk") == 0, "no options");
        sp.getInventory().clearContent();
        sp.setExperienceLevels(50);
        sp.setItemSlot(EquipmentSlot.CHEST, chest.copy());
        ArmorSystem.armorTick(sp);
        h.assertFalse(sp.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "50렙: kept");
        h.assertTrue(ArmorSystem.total(sp, "atk") > 0, "atk " + ArmorSystem.totals(sp));
        done(h, sp);
    }

    /**
     * 초월 특수 능력은 한 부위만 입어도 걸림 (사용자 "한벌만 껴도 특수효과 작동함"), 같은 능력의 초월 부위끼리 더해짐: 방패 성벽 공격력 초월 투구 하나 = 「광전」 최대 체력 −5%,
     * 갑옷까지 둘 = −10%, 북쪽 섬 수호 초월 신발 하나 = 「철벽」 (맞으면 받는 피해 −2% 더) · 희귀는 능력 없음
     */
    @GameTest(maxTicks = 20)
    public void transcendAbilityOnePiece(GameTestHelper h) {
        ServerPlayer sp = player(h);
        sp.setExperienceLevels(60);
        double hp0 = RpgHealth.maxHpOf(sp);
        sp.setItemSlot(EquipmentSlot.HEAD, armor("shieldwall", "atk", "helmet", "rare", List.of()));
        ArmorSystem.armorTick(sp);
        h.assertTrue(ArmorPowers.pieces(sp, "atk") == 0, "rare: no ability");
        sp.setItemSlot(EquipmentSlot.HEAD, armor("shieldwall", "atk", "helmet", "transcend", List.of()));
        ArmorSystem.armorTick(sp);
        h.assertTrue(ArmorPowers.pieces(sp, "atk") == 1, "one transcend piece: ability on");
        double cut = ArmorGear.ability("atk", "hpCut");
        double hp1 = RpgHealth.maxHpOf(sp);
        h.assertTrue(cut > 0 && hp1 < hp0, "광전 one piece: max hp " + hp0 + " → " + hp1);
        sp.setItemSlot(EquipmentSlot.CHEST, armor("shieldwall", "atk", "chest", "transcend", List.of()));
        ArmorSystem.armorTick(sp);
        h.assertTrue(ArmorPowers.pieces(sp, "atk") == 2, "two pieces: × 2");
        h.assertTrue(RpgHealth.maxHpOf(sp) < hp1, "광전 two pieces cut more " + hp1 + " → " + RpgHealth.maxHpOf(sp));
        // 설명의 단계 값 (5/10/15/20%): 받는 사람이 두 부위 → 둘째 단계만 밝게 (모드 없는 클라이언트에게 보낼 때 — VanillaItems), 보는 사람을 모르면 모두 같은 색
        ItemStack helm = sp.getItemBySlot(EquipmentSlot.HEAD);
        RpgArmorItem helmItem = (RpgArmorItem) helm.getItem();
        String seen = String.join("\n", RpgArmorItem.seenBy(sp, () -> helmItem.lore(helm)));
        h.assertTrue(ArmorSystem.abilityPieces(sp, "atk") == 2 && seen.contains(ArmorGear.abilitySteps("atk", 2, "§f")) && seen.contains("§e§l"),
                "two pieces: step 2 bright\n" + seen);
        String unseen = String.join("\n", helmItem.lore(helm));
        h.assertTrue(unseen.contains(ArmorGear.abilitySteps("atk", -1, "§f")) && !unseen.contains("§e§l"), "no viewer: plain steps\n" + unseen);
        // 철벽: 한 부위 — 맞은 뒤 받는 피해 감소가 cut % 만큼 더
        for (EquipmentSlot slot : SLOTS) sp.setItemSlot(slot, ItemStack.EMPTY);
        sp.setItemSlot(EquipmentSlot.FEET, armor("frost", "def", "boots", "transcend", List.of()));
        ArmorSystem.armorTick(sp);
        h.assertTrue(ArmorPowers.pieces(sp, "def") == 1 && ArmorPowers.pieces(sp, "atk") == 0, "def one piece");
        double r0 = ArmorSystem.reduction(sp);
        ArmorPowers.onHurt(sp);
        double wall = ArmorGear.ability("def", "cut") / 100;
        double r1 = ArmorSystem.reduction(sp);
        h.assertTrue(wall > 0 && Math.abs(r1 - (1 - (1 - r0) * (1 - wall))) < 1e-9, "철벽 " + r0 + " → " + r1);
        done(h, sp);
    }

    /**
     * 2026-12-04 직업 스킬 · 룬도 치명 (사용자 "치명 전부 스킬·룬에도" — RpgCombat.skillCrit): 칼을 든 사람은 갑옷 치명이 없으면 스킬 · 룬의 평균 배율 1
     * (바탕 = 든 무기 + 스탯 트리로 나눔 — 직업 밸런스 그대로), 번개 나라 섬 치명타 초월 네 부위를 입으면 주옵션만큼 오름. 한 번의 배율 = 치명이면
     * 무기 배율 ÷ 바탕, 아니면 1 ÷ 바탕
     */
    @GameTest(maxTicks = 20)
    public void skillCritFromArmor(GameTestHelper h) {
        ServerPlayer sp = player(h);
        sp.setExperienceLevels(60);
        TestSetup.skillCritOn(sp);
        Weapon w = Weapons.weaponFrom("sword", 40, "transcend");
        sp.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(RpgItems.byId(w.id())));
        ArmorSystem.armorTick(sp);
        double e0 = RpgCombat.skillCritExpected(sp);
        h.assertTrue(Math.abs(e0 - 1) < 1e-9, "no armor crit: skills x1 on average (" + e0 + ")");
        for (int i = 0; i < SLOTS.length; i++) sp.setItemSlot(SLOTS[i], armor("thunder", "crit", ArmorGear.PIECES.get(i), "transcend", List.of()));
        ArmorSystem.armorTick(sp);
        double add = ArmorSystem.total(sp, "crit") / 100;
        double eb = mmorpg.core.Combat.critExpect(w.critChance(), w.critMult());
        double want = mmorpg.core.Combat.critExpect(w.critChance() + add, w.critMult()) / eb;
        double e1 = RpgCombat.skillCritExpected(sp);
        h.assertTrue(add > 0.05 && Math.abs(e1 - want) < 1e-9, "crit armor raises skills x" + e1 + " (want " + want + ", crit +" + add + ")"); // 2026-12-05 치명타 컨셉 9
        RpgCombat.SkillCrit sc = RpgCombat.skillCrit(sp);
        double hi = w.critMult() / eb, lo = 1 / eb;
        h.assertTrue(Math.abs(sc.mult() - (sc.crit() ? hi : lo)) < 1e-9, "one hit x" + sc.mult() + " crit " + sc.crit());
        done(h, sp);
    }

    /** 예전 갑옷 → 새 갑옷: 입은 칸 (armorTick) · 가방 (convertLegacy) — 종류 → 컨셉 (힘 → 공격력 …), 등급 그대로 · 부옵션은 굴림, 공허 50렙도 */
    @GameTest(maxTicks = 20)
    public void legacyArmorConverts(GameTestHelper h) {
        ServerPlayer sp = player(h);
        sp.setExperienceLevels(60);
        mmorpg.fabric.gear.LegacyArmorItem old = GearItems.legacyItem(Armor.armorId("str", 40, "transcend", "chest"));
        h.assertTrue(old != null, "legacy str 40 transcend chest registered");
        sp.setItemSlot(EquipmentSlot.CHEST, new ItemStack(old));
        ArmorSystem.armorTick(sp);
        ArmorGear.Worn w = ArmorData.worn(sp.getItemBySlot(EquipmentSlot.CHEST));
        ArmorGear.Def want = ArmorGear.legacyDef("str", 40, "chest");
        h.assertTrue(want != null && want.concept().equals("atk"), "str → atk " + want);
        h.assertTrue(w != null && w.def().id().equals(want.id()) && w.grade().equals("transcend") && w.subs().size() == ArmorGear.subCount("transcend"),
                "worn converted " + (w == null ? null : w.def().id() + " " + w.grade() + " " + w.subs()));
        sp.getInventory().setItem(5, new ItemStack(GearItems.legacyItem(Armor.armorId("dex", 20, "common", "boots"))));
        sp.getInventory().setItem(6, new ItemStack(GearItems.legacyItem(Armor.armorId("int", 50, "transcend", "helmet"))));
        int n = ArmorSystem.convertLegacy(sp, sp.getInventory(), true);
        ArmorGear.Worn boots = ArmorData.worn(sp.getInventory().getItem(5));
        ArmorGear.Worn helm = ArmorData.worn(sp.getInventory().getItem(6));
        h.assertTrue(n == 2, "converted " + n);
        h.assertTrue(boots != null && boots.def().concept().equals("crit") && boots.def().piece().equals("boots") && boots.grade().equals("common") && boots.subs().isEmpty(),
                "dex boots → crit " + (boots == null ? null : boots.def().id()));
        ArmorGear.Def voidWant = ArmorGear.legacyDef("int", 50, "helmet");
        h.assertTrue(helm != null && helm.def().id().equals(voidWant.id()) && helm.def().concept().equals("int") && helm.grade().equals("transcend"),
                "void int helmet → " + voidWant.id() + " " + (helm == null ? null : helm.def().id()));
        done(h, sp);
    }

    /** 갑옷 상점 (클라이언트 없이): 40렙 = 불 나라 섬 — 일반 세트 열 (2026-12-10 가운데 두 줄 ArmorShop.CONCEPT_SLOTS, 세트 값) → 첫 컨셉 부위 창 → 세트 구매 (일반 · 부옵션 없음) → 돌아가기 */
    @GameTest(maxTicks = 20)
    public void armorShopIsland(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Forms.HEADLESS.add(sp.getUUID());
        try {
            mmorpg.fabric.economy.Wallet.set(sp, mmorpg.core.Economy.Kind.SILVER, 100000);
            ArmorGear.Island isle = mmorpg.fabric.shop.ArmorShop.island(40);
            h.assertTrue(isle != null && isle.key().equals("shieldwall"), "shop island at 40 " + (isle == null ? null : isle.key()));
            Store.openStore(sp, 40, "armor");
            FormNet.ChestPayload c = chest(sp);
            h.assertTrue(c != null && c.title().contains("갑옷 상점") && c.title().contains(isle.name()), "armor shop opened " + (c == null ? null : c.title()));
            int price = mmorpg.fabric.shop.ArmorShop.setPrice(isle);
            int[] slots = mmorpg.fabric.shop.ArmorShop.CONCEPT_SLOTS;
            h.assertTrue(slots.length == 10 && isle.concepts().size() == 10, "ten sets in the shop " + slots.length + " / " + isle.concepts().size());
            for (int i = 0; i < slots.length; i++) {
                FormNet.SlotData d = c.slots().get(slots[i]);
                h.assertTrue(d.kind() == mmorpg.fabric.ui.Slot.PRICE && d.num() == price, "set price " + isle.concepts().get(i) + " " + d.num() + " vs " + price);
            }
            String concept = isle.concepts().get(0);
            h.assertTrue(Forms.answer(sp, 11, null), "pick " + concept);
            c = chest(sp);
            h.assertTrue(c != null && c.title().contains(ArmorGear.setName(isle.key(), concept, "common") + " 세트"), "pieces window " + (c == null ? null : c.title()));
            int before = Inv.money(sp);
            Forms.answer(sp, 15, null);
            for (ArmorGear.Def d : mmorpg.fabric.shop.ArmorShop.pieces(isle, concept)) {
                h.assertTrue(countIn(sp, GearItems.armorItem(d)) == 1, "bought " + d.id());
            }
            for (int i = 0; i < Inv.SIZE; i++) {
                ArmorGear.Worn w = ArmorData.worn(sp.getInventory().getItem(i));
                if (w != null) h.assertTrue(w.grade().equals("common") && w.subs().isEmpty() && w.enh() == 0, "common, no subs " + w.def().id());
            }
            h.assertTrue(Inv.money(sp) == before - price, "paid " + Inv.money(sp) + " (set " + price + ")");
            Forms.answer(sp, 22, null); // 돌아가기
            c = chest(sp);
            h.assertTrue(c != null && c.title().contains("갑옷 상점"), "back to the shop");
            Forms.answer(sp, -1, null);
            h.assertFalse(Forms.pending(sp), "closed");
        } finally {
            Forms.HEADLESS.remove(sp.getUUID());
        }
        done(h, sp);
    }

    /** 강화 단계: 이름 "+N", 피해 배율 × (1 + 강화 보너스) — 손에 든 그 무기만 */
    @GameTest(maxTicks = 20)
    public void enhanceRaisesWeaponPower(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Weapon w = Weapons.weaponFrom("sword", 10, "common");
        for (Weapons.Req q : w.reqs()) RpgPlayers.setStat(sp, q.stat(), (int) Math.ceil(q.value()) + 5);
        ItemStack stack = new ItemStack(RpgItems.byId(w.id()));
        sp.setItemInHand(InteractionHand.MAIN_HAND, stack);
        double p0 = RpgCombat.powerOf(sp, w);
        WeaponEnhance.write(sp.getMainHandItem(), 5);
        double p5 = RpgCombat.powerOf(sp, w);
        h.assertTrue(WeaponEnhance.of(sp.getMainHandItem()) == 5, "stored");
        h.assertTrue(Math.abs(p5 - p0 * (1 + Enhance.enhanceBonus(5))) < 1e-9, "power " + p0 + " -> " + p5);
        h.assertTrue(sp.getMainHandItem().getHoverName().getString().contains("+5"), "name " + sp.getMainHandItem().getHoverName().getString());
        WeaponEnhance.write(sp.getMainHandItem(), 0);
        h.assertTrue(WeaponEnhance.of(sp.getMainHandItem()) == 0 && !sp.getMainHandItem().has(WeaponEnhance.ENHANCE), "cleared");
        done(h, sp);
    }

    private static FormNet.ChestPayload chest(ServerPlayer sp) {
        return Forms.last(sp) instanceof FormNet.ChestPayload c ? c : null;
    }

    /** 상점 (클라이언트 없이 창 흐름): 10렙 일반 칼 칸 → 구매 확인 → 사기 (가방의 은화 빠지고 칼 — 0.21.0), 닫으면 흐름 끝 */
    @GameTest(maxTicks = 20)
    public void shopBuysWeapon(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Forms.HEADLESS.add(sp.getUUID());
        try {
            sp.getInventory().setItem(9, new ItemStack(mmorpg.fabric.economy.EconomyItems.SILVER_COIN, 64));
            Store.openStore(sp, 10, "weapons");
            FormNet.ChestPayload c = chest(sp);
            h.assertTrue(c != null && c.title().contains("무기 상점") && c.slots().size() == 27, "shop opened");
            Weapon w = Weapons.weaponFrom("sword", 10, "common");
            int price = (int) Weapons.shopPrice(w);
            h.assertTrue(c.slots().get(11).num() == price && c.slots().get(11).kind() == mmorpg.fabric.ui.Slot.PRICE, "price shown " + c.slots().get(11).num());
            h.assertTrue(Forms.answer(sp, 11, null), "pick sword");
            c = chest(sp);
            h.assertTrue(c != null && c.title().contains("구매 확인"), "confirm window");
            Forms.answer(sp, 11, null);
            h.assertTrue(countIn(sp, RpgItems.byId(w.id())) == 1, "got the sword");
            h.assertTrue(Inv.money(sp) == 64 - price, "paid " + Inv.money(sp));
            c = chest(sp);
            h.assertTrue(c != null && c.body().contains("구매 완료"), "back to shop with message");
            Forms.answer(sp, -1, null);
            h.assertFalse(Forms.pending(sp), "closed");
        } finally {
            Forms.HEADLESS.remove(sp.getUUID());
        }
        done(h, sp);
    }

    /** 전리품 팔기: 트롤 엄니 10개 → 모두 팔기 → 1개 값 × 10 실버 (지갑으로) */
    @GameTest(maxTicks = 20)
    public void shopSellsLoot(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Forms.HEADLESS.add(sp.getUUID());
        try {
            net.minecraft.world.item.Item troll = GearItems.byId("rpg:loot_troll");
            sp.getInventory().setItem(5, new ItemStack(troll, 10));
            int price = (int) Rules.get().obj("MONSTER_DROPS").obj("troll").num("price");
            int index = Rules.get().strings("MONSTER_ORDER").indexOf("troll");
            Store.openStore(sp, 0, "sell");
            FormNet.ChestPayload c = chest(sp);
            h.assertTrue(c != null && c.title().contains("전리품 팔기"), "sell window");
            int slot = mmorpg.fabric.shop.Shop.sellSlot(index); // 9단계: 전리품 14종 — 가운데 · 아랫줄 1 ~ 7 칸
            h.assertTrue(c.slots().get(slot).num() == 10, "count shown");
            Forms.answer(sp, slot, null); // 그 전리품 → 개수 고르기
            h.assertTrue(chest(sp) != null && chest(sp).title().contains("팔기"), "amount window");
            Forms.answer(sp, 13, null); // 모두
            h.assertTrue(countIn(sp, troll) == 0, "loot taken");
            h.assertTrue(Inv.money(sp) == price * 10, "paid " + Inv.money(sp) + " vs " + price * 10);
            h.assertTrue(mmorpg.fabric.economy.Wallet.get(sp, mmorpg.core.Economy.Kind.SILVER) == price * 10 && countIn(sp, mmorpg.fabric.economy.EconomyItems.SILVER_COIN) == 0,
                    "0.21.0: paid into the wallet (no coins in the bag)");
            Forms.answer(sp, -1, null);
        } finally {
            Forms.HEADLESS.remove(sp.getUUID());
        }
        done(h, sp);
    }
}
