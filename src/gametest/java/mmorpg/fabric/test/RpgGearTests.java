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
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * 4단계 게임 시험 (서버): 갑옷 1,200 (2026-12-04 섬 갑옷 — 2026-12-10 섬 12 × 컨셉 25 × 부위 4 · 세트마다 등급이 정해져 있음, 예전 280 은 등록만) · 재료 등록, 갑옷 주옵션 · 부옵션 · 방어력 · 새 컨셉의 주옵션, 요구 레벨이 모자라면 벗겨 가방으로,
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
     * 2026-12-04 갑옷 개편: 새 갑옷 1,200 (2026-12-10 섬 12 × 컨셉 25 × 부위 4 — 입는 칸 · 한 칸 1개 · 바닐라 방어 점수 없음 · 이름에 세트 이름 · 세트마다 등급이 정해져 있음),
     * 예전 갑옷 280 은 등록만 (가진 것이 사라지지 않게 — 눈에 띄면 새 갑옷으로), 재료
     */
    @GameTest(maxTicks = 20)
    public void gearItemsRegistered(GameTestHelper h) {
        // 2026-12-11 깡 컨셉 「무쇠」 (26번째 — 섬마다 한 세트): 1,200 → 1,248
        h.assertTrue(GearItems.armor().size() == 1248 && ArmorGear.all().size() == 1248, "armor " + GearItems.armor().size() + " (섬 12 × 컨셉 26 × 부위 4)");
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
            h.assertTrue(it.getName(s).getString().contains(ArmorGear.setName(d) + " " + ArmorGear.pieceName(d.piece())), "name " + d.id() + ": " + it.getName(s).getString());
            // 2026-12-10 세트마다 등급이 정해져 있음: 구성 요소가 없는 갑옷 (/give) 은 그 세트의 등급 · 부옵션 없음
            String setGrade = ArmorGear.gradeOf(d.island(), d.concept());
            h.assertTrue(setGrade != null && ArmorData.of(s).grade().equals(setGrade) && ArmorData.of(s).subs().isEmpty() && ArmorGear.sets(d.island(), setGrade).contains(d.concept()),
                    "set grade " + d.id() + ": " + ArmorData.of(s).grade() + " vs " + setGrade);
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

    /**
     * 2026-12-11 깡 컨셉 「무쇠」 (사용자 "주옵션없고 깡공만 높은 무기나 방어구도 있으면 좋을듯"): 불 나라 섬 (40렙) 의 영웅 세트 「통짜 강철」 — 주옵션이 없고 (스탯 합이 빔)
     * 부위마다 기본 방어력 × 1.48, 강화하면 그 덤이 오름 (+10 = × 1.52). 같은 섬 · 같은 등급의 다른 세트보다 방어력이 높음. 마을 섬 (0렙) 상점은 일반 세트가
     * 여섯 (끝 칸 = 깡 세트 「대장간 무쇠」 — 설명에 "깡 방어 (주옵션 없음)")
     */
    /**
     * 2026-12-28 부옵션 판 3 (사용자 "치명타 피해가 하나 있으면 다른 부옵션에는 치명타 피해가 안나오는거 같던데 나오게 해줘 … 쪼개"): 저장된 예전 아이템은 읽을 때
     * 2판 ×0.5 · 1판 (sv 없음) ×1 (×2 → ×0.5), 3판은 그대로 · 다시 쓰면 sv 3. 굴림에는 같은 부옵션이 여러 줄 나옴
     */
    @GameTest(maxTicks = 20)
    public void subVersionSplit(GameTestHelper h) {
        com.mojang.serialization.JsonOps ops = com.mojang.serialization.JsonOps.INSTANCE;
        ArmorData.Data a2 = ArmorData.Data.CODEC.parse(ops, com.google.gson.JsonParser.parseString(
                "{\"grade\":\"hero\",\"subs\":[{\"k\":\"critDmg\",\"v\":4.0},{\"k\":\"aspd\",\"v\":0.1},{\"k\":\"crit\",\"v\":4.0}],\"sv\":2}")).getOrThrow();
        h.assertTrue(a2.subs().equals(List.of(new ArmorGear.Sub("critDmg", 2.0), new ArmorGear.Sub("aspd", 0.1), new ArmorGear.Sub("crit", 3.0))),
                "armor v2 halved (min 0.1 · crit x0.75) " + a2.subs());
        ArmorData.Data a1 = ArmorData.Data.CODEC.parse(ops, com.google.gson.JsonParser.parseString(
                "{\"grade\":\"hero\",\"subs\":[{\"k\":\"critDmg\",\"v\":2.0}]}")).getOrThrow();
        h.assertTrue(a1.subs().equals(List.of(new ArmorGear.Sub("critDmg", 2.0))), "armor v1 x2 x0.5 " + a1.subs());
        ArmorData.Data a3 = ArmorData.Data.CODEC.parse(ops, com.google.gson.JsonParser.parseString(
                "{\"grade\":\"hero\",\"subs\":[{\"k\":\"crit\",\"v\":3.3}],\"sv\":3}")).getOrThrow();
        h.assertTrue(a3.subs().equals(List.of(new ArmorGear.Sub("crit", 3.3))), "armor v3 kept " + a3.subs());
        int sv = ArmorData.Data.CODEC.encodeStart(ops, a2).getOrThrow().getAsJsonObject().get("sv").getAsInt();
        h.assertTrue(sv == 3 && ArmorData.SUB_VERSION == 3, "written as v3 " + sv);
        mmorpg.fabric.gear.WeaponData.Data w2 = mmorpg.fabric.gear.WeaponData.Data.CODEC.parse(ops, com.google.gson.JsonParser.parseString(
                "{\"subs\":[{\"k\":\"critDmg\",\"v\":6.0},{\"k\":\"critDmg\",\"v\":5.0}],\"sv\":2}")).getOrThrow();
        h.assertTrue(w2.subs().equals(List.of(new ArmorGear.Sub("critDmg", 3.0), new ArmorGear.Sub("critDmg", 2.5))), "weapon v2 halved " + w2.subs());
        java.util.Random rnd = new java.util.Random(7);
        ArmorGear.Def chest = mmorpg.fabric.shop.ArmorShop.pieces(ArmorGear.island("frost"), "hp").get(1);
        boolean dup = false;
        for (int n = 0; n < 400 && !dup; n++) {
            List<ArmorGear.Sub> subs = ArmorGear.rollSubs(chest, "transcend", rnd::nextDouble);
            dup = subs.stream().map(ArmorGear.Sub::kind).distinct().count() < subs.size();
        }
        h.assertTrue(dup, "same sub can roll twice");
        h.succeed();
    }

    @GameTest(maxTicks = 20)
    public void rawArmorSet(GameTestHelper h) {
        ServerPlayer sp = player(h);
        sp.setExperienceLevels(40);
        ArmorGear.Island isle = ArmorGear.island("shieldwall");
        List<ArmorGear.Def> raw = mmorpg.fabric.shop.ArmorShop.pieces(isle, "raw");
        List<ArmorGear.Def> other = mmorpg.fabric.shop.ArmorShop.pieces(isle, "basic");
        h.assertTrue(raw.size() == 4 && "hero".equals(ArmorGear.gradeOf(raw.get(0))) && GearItems.armorItem(raw.get(1)) != null, "shieldwall raw set " + raw);
        for (int i = 0; i < 4; i++) sp.setItemSlot(SLOTS[i], ArmorData.create(raw.get(i), "hero", List.of(), 0));
        ArmorSystem.armorTick(sp);
        double base = 0;
        double plain = 0;
        for (int i = 0; i < 4; i++) {
            h.assertFalse(sp.getItemBySlot(SLOTS[i]).isEmpty(), "kept " + SLOTS[i]);
            base += ArmorGear.defense(raw.get(i), "hero");
            plain += ArmorGear.defense(other.get(i), "hero");
        }
        h.assertTrue(ArmorSystem.totals(sp).isEmpty(), "no main option in the totals " + ArmorSystem.totals(sp));
        h.assertTrue(Math.abs(ArmorSystem.defense(sp) - base) < 1e-6 && Math.abs(base - plain * 1.48) < 2.1 && base > plain * 1.4, "raw defense " + ArmorSystem.defense(sp) + " vs " + plain + " × 1.48");
        String lore = String.join("\n", ArmorGear.lore(raw.get(1), "hero", List.of(), 0));
        h.assertTrue(lore.contains("깡 방어") && lore.contains("기본 방어력 +48%") && ArmorGear.name(raw.get(1), "hero", 0, false).contains("통짜 강철"), "raw lore " + lore);
        // 강화 +10: 가슴의 기본 방어력 덤 × 1.52
        int chest0 = ArmorGear.defense(raw.get(1), "hero");
        sp.setItemSlot(EquipmentSlot.CHEST, ArmorData.create(raw.get(1), "hero", List.of(), 10));
        ArmorSystem.armorTick(sp);
        int chest10 = ArmorGear.defense(raw.get(1), "hero", 10);
        h.assertTrue(chest10 > chest0 && Math.abs(ArmorSystem.defense(sp) - (base - chest0 + chest10)) < 1e-6, "+10 chest " + chest0 + " → " + chest10 + " · total " + ArmorSystem.defense(sp));
        for (EquipmentSlot slot : SLOTS) sp.setItemSlot(slot, ItemStack.EMPTY);
        ArmorSystem.armorTick(sp);
        // 마을 섬 상점: 일반 세트 여섯 (끝 = 깡 세트)
        Forms.HEADLESS.add(sp.getUUID());
        try {
            ArmorGear.Island town = mmorpg.fabric.shop.ArmorShop.island(0);
            List<String> sets = mmorpg.fabric.shop.ArmorShop.shopSets(town);
            h.assertTrue(town.key().equals("midgard") && sets.size() == 6 && sets.get(5).equals("raw"), "the town sells six common sets " + sets);
            Store.openStore(sp, 0, "armor");
            FormNet.ChestPayload c = chest(sp);
            FormNet.SlotData d = c == null ? null : c.slots().get(mmorpg.fabric.shop.ArmorShop.CONCEPT_SLOTS[5]);
            h.assertTrue(d != null && d.kind() == mmorpg.fabric.ui.Slot.PRICE && d.name().contains("대장간 무쇠 세트") && String.join(" ", d.lore()).contains("깡 방어")
                    && String.join(" ", d.lore()).contains("기본 방어력 +30%"), "raw set slot " + (d == null ? null : d.name() + " " + d.lore()));
            h.assertTrue(Forms.answer(sp, mmorpg.fabric.shop.ArmorShop.CONCEPT_SLOTS[5], null), "pick the raw set");
            c = chest(sp);
            h.assertTrue(c != null && c.title().contains("대장간 무쇠 세트"), "raw pieces window " + (c == null ? null : c.title()));
            Forms.answer(sp, -1, null);
        } finally {
            Forms.HEADLESS.remove(sp.getUUID());
        }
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

    /** 2026-12-10 그 세트 (섬 · 컨셉 — 세트의 등급 · 부옵션 없음) 네 부위를 입히고 다시 셈. 그 컨셉의 주옵션 합 (입은 합 = 부위 주옵션의 합인지도 확인) */
    private static double wearSet(GameTestHelper h, ServerPlayer sp, String island, String concept) {
        String grade = ArmorGear.gradeOf(island, concept);
        h.assertTrue(grade != null, "set " + island + " " + concept);
        double main = 0;
        for (int i = 0; i < SLOTS.length; i++) {
            ArmorGear.Def d = ArmorGear.def(island, concept, ArmorGear.PIECES.get(i));
            sp.setItemSlot(SLOTS[i], ArmorData.create(d, grade, List.of(), 0));
            main += ArmorGear.mainValue(d, grade, 0);
        }
        ArmorSystem.armorTick(sp);
        double total = ArmorSystem.total(sp, ArmorGear.concept(concept).stat());
        h.assertTrue(main > 0 && Math.abs(total - main) < 0.11, island + " " + concept + " main " + total + " vs " + main);
        return total;
    }

    private static void wearNothing(ServerPlayer sp) {
        for (EquipmentSlot slot : SLOTS) sp.setItemSlot(slot, ItemStack.EMPTY);
        ArmorSystem.armorTick(sp);
    }

    /**
     * 2026-12-10 새 컨셉 (사용자 "등급마다 이름하고 컨셉이 다 달라야" → 컨셉 25) 의 주옵션이 실제 능력에 걸림: 평타 피해 (RpgCombat.basicMult) · 직업 스킬 피해 + 「기세」
     * (Kit.skillMult) · 일반 몬스터 피해 (ArmorSystem.foeMult — 보스 피해는 몬스터에 안 걸림 · 플레이어에게는 둘 다 안 걸림) · 치유량 + 「구원」 (healMultFor) · 원소 반응 피해
     * (ElementSystem.reactMult) · 실버 획득량 + 「황금 손」 (Monsters.silverMult) · 회피 + 「잔상」 (RpgHealth.dodge — 몬스터가 준 피해만), 그리고 0.5초마다: 보호막 +
     * 「수정 갑주」 · 체력 재생 + 「불씨」
     */
    @GameTest(maxTicks = 80)
    public void newConceptOptions(GameTestHelper h) {
        ServerPlayer sp = player(h);
        sp.setExperienceLevels(60);
        RpgPlayers.checkLevelUp(sp); // (최고 레벨 · 최대 체력을 바로 — CI 48495765791: 보호막을 받은 뒤에 최대 체력이 20 → 140 으로 바뀌어 보호막 양이 어긋남)
        Weapon w = Weapons.weaponFrom("sword", 40, "transcend");
        Husk husk = TestDummies.make(h.spawnWithNoFreeWill(EntityTypes.HUSK, 3.5F, 2F, 3.5F));
        java.util.function.DoubleSupplier oldRand = ArmorPowers.rand;
        try {
            wearNothing(sp);
            sp.setHealth(sp.getMaxHealth());
            double b0 = RpgCombat.basicMult.applyAsDouble(sp, w);
            double k0 = mmorpg.fabric.skill.Kit.skillMult.applyAsDouble(sp);
            double r0 = mmorpg.fabric.job.ElementSystem.reactMult.applyAsDouble(sp);
            double s0 = mmorpg.fabric.mob.Monsters.silverMult.applyAsDouble(sp);
            double c0 = mmorpg.fabric.stattree.StatTrees.bonus(sp, "crit");
            h.assertTrue(ArmorSystem.foeMult(sp, husk) == 1 && ArmorSystem.healMultFor(sp) == 1 && !ArmorSystem.isBoss(husk), "no armor: x1");
            // 타격 (바위 나라 섬 초월 「규율의 검」): 평타 피해
            double basic = wearSet(h, sp, "sage", "basic");
            double b1 = RpgCombat.basicMult.applyAsDouble(sp, w);
            h.assertTrue(basic > 20 && Math.abs(b1 / b0 - (1 + basic / 100)) < 1e-9, "basic x" + b1 / b0 + " (+" + basic + "%)");
            // 기예 (눈꽃성 섬 초월 「겨울 왕의 검」): 직업 스킬 피해 + 「기세」 (체력이 70% 이상 — 네 부위)
            double skill = wearSet(h, sp, "snowcrown", "skill");
            sp.setHealth(sp.getMaxHealth());
            double k1 = mmorpg.fabric.skill.Kit.skillMult.applyAsDouble(sp);
            double zeal = ArmorGear.ability("skill", "skill") * 4;
            h.assertTrue(zeal > 0 && Math.abs(k1 / k0 - (1 + (skill + zeal) / 100)) < 1e-9, "skill x" + k1 / k0 + " (+" + skill + "% +" + zeal + "%)");
            sp.setHealth(sp.getMaxHealth() * 0.5F);
            double k2 = mmorpg.fabric.skill.Kit.skillMult.applyAsDouble(sp);
            h.assertTrue(Math.abs(k2 / k0 - (1 + skill / 100)) < 1e-9, "기세 off below 70% hp: x" + k2 / k0);
            sp.setHealth(sp.getMaxHealth());
            // 사냥 (눈꽃성 섬 초월 「겨울 사냥제」): 보스가 아닌 몬스터에게만 · 토벌 (균열 곶 초월 「균열 토벌자」) 은 몬스터에 안 걸림
            double mob = wearSet(h, sp, "snowcrown", "mob");
            h.assertTrue(mob > 5 && Math.abs(ArmorSystem.foeMult(sp, husk) - (1 + mob / 100)) < 1e-9 && ArmorSystem.foeMult(sp, sp) == 1, "mob x" + ArmorSystem.foeMult(sp, husk));
            double boss = wearSet(h, sp, "cape", "boss");
            h.assertTrue(boss > 5 && ArmorSystem.foeMult(sp, husk) == 1, "boss damage does not apply to a plain monster x" + ArmorSystem.foeMult(sp, husk));
            // 치유 (농장 섬 초월 「풍요의 달」): 주는 회복량 + 「구원」 (받는 사람 체력 40% 아래)
            double heal = wearSet(h, sp, "harvest", "heal");
            sp.setHealth(sp.getMaxHealth());
            h.assertTrue(heal > 0 && Math.abs(ArmorSystem.healMultFor(sp) - (1 + heal / 100)) < 1e-9, "heal x" + ArmorSystem.healMultFor(sp));
            sp.setHealth(sp.getMaxHealth() * 0.3F);
            double save = ArmorGear.ability("heal", "heal") * 4;
            h.assertTrue(save > 0 && Math.abs(ArmorSystem.healMultFor(sp) - (1 + (heal + save) / 100)) < 1e-9, "구원 x" + ArmorSystem.healMultFor(sp));
            float before = sp.getHealth();
            double got = RpgHealth.healBy(sp, 1);
            h.assertTrue(Math.abs(got - (1 + (heal + save) / 100)) < 1e-3 && sp.getHealth() > before, "healBy 1 → " + got);
            sp.setHealth(sp.getMaxHealth());
            // 원소 (무스펠 섬 초월 「태초의 불꽃」): 원소 반응 피해
            double elem = wearSet(h, sp, "muspel", "elem");
            double r1 = mmorpg.fabric.job.ElementSystem.reactMult.applyAsDouble(sp);
            h.assertTrue(elem > 20 && Math.abs(r1 / r0 - (1 + elem / 100)) < 1e-9, "react x" + r1 / r0);
            // 재물 (바위 나라 섬 초월 「황금 광맥」): 실버 획득량 · 「황금 손」 (확률로 두 배)
            double silver = wearSet(h, sp, "sage", "silver");
            ArmorPowers.rand = () -> 0.999;
            double s1 = mmorpg.fabric.mob.Monsters.silverMult.applyAsDouble(sp);
            ArmorPowers.rand = () -> 0.0;
            double s2 = mmorpg.fabric.mob.Monsters.silverMult.applyAsDouble(sp);
            h.assertTrue(silver > 20 && Math.abs(s1 / s0 - (1 + silver / 100)) < 1e-9 && Math.abs(s2 / s1 - 2) < 1e-9, "silver x" + s1 / s0 + " · 황금 손 x" + s2 / s1);
            // 회피 (바위 나라 섬 초월 「깃털 추」): 몬스터가 준 피해만 — 피하면 「잔상」 (치명타 확률 +)
            double dodge = wearSet(h, sp, "sage", "dodge");
            h.assertTrue(dodge > 0 && dodge <= ArmorGear.mechanic("dodgeCap", 35), "dodge " + dodge);
            ArmorPowers.rand = () -> 0.999;
            h.assertFalse(RpgHealth.dodge.dodge(sp, sp.damageSources().mobAttack(husk), 5F), "no dodge when the roll is high");
            ArmorPowers.rand = () -> 0.0;
            h.assertFalse(RpgHealth.dodge.dodge(sp, sp.damageSources().fall(), 5F), "falls are not dodged");
            h.assertTrue(Math.abs(mmorpg.fabric.stattree.StatTrees.bonus(sp, "crit") - c0) < 1e-9, "잔상 not on yet");
            h.assertTrue(RpgHealth.dodge.dodge(sp, sp.damageSources().mobAttack(husk), 5F), "a monster's hit is dodged");
            double blur = ArmorGear.ability("dodge", "crit") * 4;
            h.assertTrue(blur > 0 && Math.abs(mmorpg.fabric.stattree.StatTrees.bonus(sp, "crit") - c0 - blur) < 1e-9, "잔상 crit +" + (mmorpg.fabric.stattree.StatTrees.bonus(sp, "crit") - c0));
        } finally {
            ArmorPowers.rand = oldRand;
        }
        // 결계 (불 나라 섬 초월 「방패 성벽」): 0.5초마다 — 10초마다 보호막 (처음은 바로) · 「수정 갑주」 (보호막이 있는 동안 받는 피해 −)
        double shield = wearSet(h, sp, "shieldwall", "shield");
        sp.setHealth(sp.getMaxHealth());
        float maxWorn = sp.getMaxHealth();
        h.runAfterDelay(12, () -> {
            double want = maxWorn * shield / 100;
            double have = RpgHealth.shieldOf(sp);
            h.assertTrue(want > 0 && sp.getMaxHealth() == maxWorn && Math.abs(have - want) < 0.5, "shield " + have + " vs " + want + " (max " + maxWorn + " → " + sp.getMaxHealth() + ")");
            double base = ArmorGear.reduction(ArmorSystem.defense(sp));
            double cut = ArmorGear.ability("shield", "cut") * 4 / 100;
            h.assertTrue(cut > 0 && Math.abs(ArmorSystem.reduction(sp) - (1 - (1 - base) * (1 - cut))) < 1e-9, "수정 갑주 " + ArmorSystem.reduction(sp) + " vs base " + base);
            // 회복 (번개 나라 섬 초월 「이나에 축복」): 체력 재생 · 「불씨」 (체력 30% 아래로 떨어지면 최대 체력의 6% × 4 를 바로)
            double regen = wearSet(h, sp, "thunder", "regen");
            float max = sp.getMaxHealth();
            sp.setHealth(max * 0.2F);
            h.runAfterDelay(12, () -> {
                double ember = ArmorGear.ability("regen", "heal") * 4 / 100;
                h.assertTrue(regen > 0 && ember > 0 && sp.getHealth() >= max * (0.2 + ember) - 0.01, "불씨 + regen: " + sp.getHealth() + " of " + max + " (want ≥ " + max * (0.2 + ember) + ")");
                husk.discard();
                done(h, sp);
            });
        });
    }

    /**
     * 2026-12-23 마법 계열 10판 (사용자 "가하는 피해 증가, 룬 피해 증가, 마력 % 증가 이런식에 특수 효과가 여러개" · 고름 "마법 계열 다섯의 효과를 다르게"): 초월 네 부위 —
     * 마력 (바다 섬 「심해 진주」) 「마력 해방」 = 스킬을 쓰면 마력 % · 룬 (마을 섬 「세계수 예언」) 「룬 공명」 = 스킬마다 룬 피해 % 쌓임 (3번까지) · 원소 (무스펠 섬
     * 「태초의 불꽃」) 「원소 폭주」 = 원소 반응 뒤 가하는 피해 %
     */
    @GameTest(maxTicks = 40)
    public void magicSpecials(GameTestHelper h) {
        ServerPlayer sp = player(h);
        sp.setExperienceLevels(60);
        RpgPlayers.checkLevelUp(sp);
        wearSet(h, sp, "tides", "int");
        double m0 = mmorpg.fabric.stattree.StatTrees.bonus(sp, "matk");
        mmorpg.fabric.rune.SkillBarNet.skillHook.accept(sp, "0");
        double m1 = mmorpg.fabric.stattree.StatTrees.bonus(sp, "matk");
        h.assertTrue(Math.abs(m1 - m0 - ArmorGear.ability("int", "matk") * 4) < 1e-9 && ArmorGear.ability("int", "matk") > 0, "마력 해방 matk +" + (m1 - m0));
        wearSet(h, sp, "midgard", "rune");
        double r0 = mmorpg.fabric.stattree.StatTrees.bonus(sp, "rune");
        for (int i = 0; i < 4; i++) mmorpg.fabric.rune.SkillBarNet.skillHook.accept(sp, "1");
        double r1 = mmorpg.fabric.stattree.StatTrees.bonus(sp, "rune");
        h.assertTrue(Math.abs(r1 - r0 - ArmorGear.ability("rune", "rune") * 4 * 3) < 1e-9, "룬 공명 rune +" + (r1 - r0) + " (3 stacks at most)");
        wearSet(h, sp, "muspel", "elem");
        double d0 = mmorpg.fabric.RpgCombat.dealtMult.applyAsDouble(sp);
        mmorpg.fabric.job.ElementSystem.reactHook.accept(sp);
        double d1 = mmorpg.fabric.RpgCombat.dealtMult.applyAsDouble(sp);
        h.assertTrue(Math.abs(d1 / d0 - (1 + ArmorGear.ability("elem", "dealt") * 4 / 100)) < 1e-9, "원소 폭주 dealt x" + d1 / d0);
        wearNothing(sp);
        done(h, sp);
    }

    /**
     * 2026-12-10 새 주옵션이 실제 피해 · 회복 길에서 걸림 (과녁 허스크): 사냥 = 플레이어가 준 피해 × (1 + %) (LivingEntityMixin — RpgCombat.pairMult), 흡혈 = 적을 맞히면 최대 체력의 % 를
     * 회복 (DamageNumbers.hitHook → ArmorPowers — 처음 맞힘은 한 주기 몫 · 체력이 50% 이상이라 「피의 갈증」 은 꺼짐), 가시 = 몬스터에게 맞으면 다음 틱에 최대 체력의 % 를 그 몬스터에게
     * (RpgHealth.takenHook → 가시 피해)
     */
    @GameTest(maxTicks = 60)
    public void newConceptCombat(GameTestHelper h) {
        ServerPlayer sp = player(h);
        sp.setExperienceLevels(60);
        RpgPlayers.checkLevelUp(sp);
        Husk husk = TestDummies.make(h.spawnWithNoFreeWill(EntityTypes.HUSK, 3.5F, 2F, 3.5F));
        wearNothing(sp);
        sp.setHealth(sp.getMaxHealth());
        // 맨몸으로 준 피해 (바탕)
        double d0 = TestDummies.dealt(husk);
        husk.hurtServer(h.getLevel(), sp.damageSources().playerAttack(sp), 2F);
        double plain = TestDummies.dealt(husk) - d0;
        h.assertTrue(plain > 0, "plain hit " + plain);
        // 사냥 (눈꽃성 섬 초월): 같은 피해 × (1 + 일반 몬스터 피해 %)
        double mob = wearSet(h, sp, "snowcrown", "mob");
        double d1 = TestDummies.dealt(husk);
        husk.damageCooldownTime = 0;
        husk.hurtServer(h.getLevel(), sp.damageSources().playerAttack(sp), 2F);
        double hunted = TestDummies.dealt(husk) - d1;
        h.assertTrue(mob > 5 && Math.abs(hunted / plain - (1 + mob / 100)) < 1e-3, "mob hit x" + hunted / plain + " (+" + mob + "%)");
        // 흡혈 (공허 섬 초월): 맞히면 최대 체력 × 흡혈 % 회복 (처음은 한 주기 몫)
        double steal = wearSet(h, sp, "rift", "steal");
        float max = sp.getMaxHealth();
        sp.setHealth(max * 0.6F);
        float hp0 = sp.getHealth();
        husk.damageCooldownTime = 0;
        husk.hurtServer(h.getLevel(), sp.damageSources().playerAttack(sp), 2F);
        double healed = sp.getHealth() - hp0;
        h.assertTrue(steal > 5 && Math.abs(healed - max * steal / 100) < 0.05, "steal healed " + healed + " vs " + max * steal / 100);
        husk.damageCooldownTime = 0;
        husk.hurtServer(h.getLevel(), sp.damageSources().playerAttack(sp), 2F);
        h.assertTrue(Math.abs(sp.getHealth() - hp0 - healed) < 1e-3, "steal once a second (the next hit in the same tick heals nothing): " + (sp.getHealth() - hp0));
        // 가시 (공허 섬 초월): 허스크에게 맞으면 다음 틱에 최대 체력 × 가시 % 를 되돌려 줌
        double thorns = wearSet(h, sp, "rift", "thorns");
        sp.setHealth(sp.getMaxHealth());
        float full = sp.getMaxHealth();
        double t0 = TestDummies.dealtBy(husk);
        RpgMonsterTests.fresh(sp);
        boolean hurt = sp.hurtServer(h.getLevel(), sp.damageSources().mobAttack(husk), 4F);
        h.assertTrue(hurt && sp.getHealth() < full, "the husk's hit lands: " + sp.getHealth() + " / " + full);
        h.runAfterDelay(4, () -> {
            double back = TestDummies.dealtBy(husk) - t0;
            double want = full * thorns / 100;
            h.assertTrue(thorns > 20 && Math.abs(back - want) < Math.max(0.5, want * 0.01), "thorns " + back + " vs " + want);
            husk.discard();
            done(h, sp);
        });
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
        ArmorGear.Def want = ArmorGear.legacyDef("str", 40, "chest", "transcend"); // 2026-12-10 그 등급의 세트 (불 나라 섬 공격력 = 초월 「불꽃 군단」)
        h.assertTrue(want != null && want.concept().equals("atk") && "transcend".equals(ArmorGear.gradeOf(want)), "str → atk " + want);
        h.assertTrue(w != null && w.def().id().equals(want.id()) && w.grade().equals("transcend") && w.subs().size() == ArmorGear.subCount("transcend"),
                "worn converted " + (w == null ? null : w.def().id() + " " + w.grade() + " " + w.subs()));
        sp.getInventory().setItem(5, new ItemStack(GearItems.legacyItem(Armor.armorId("dex", 20, "common", "boots"))));
        sp.getInventory().setItem(6, new ItemStack(GearItems.legacyItem(Armor.armorId("int", 50, "transcend", "helmet"))));
        int n = ArmorSystem.convertLegacy(sp, sp.getInventory(), true);
        ArmorGear.Worn boots = ArmorData.worn(sp.getInventory().getItem(5));
        ArmorGear.Worn helm = ArmorData.worn(sp.getInventory().getItem(6));
        h.assertTrue(n == 2, "converted " + n);
        // 2026-12-10 등급을 지킴: 민첩 20렙 일반 → 번개 나라 섬 치명 · 속도 계열의 일반 세트, 공허 마력 50렙 초월 → 50렙 섬 마법 계열의 초월 세트 (컨셉은 그 계열 안에서)
        ArmorGear.Def bootsWant = ArmorGear.legacyDef("dex", 20, "boots", "common");
        h.assertTrue(boots != null && bootsWant != null && boots.def().id().equals(bootsWant.id()) && ArmorGear.line(boots.def().concept()).equals("swift")
                && boots.def().piece().equals("boots") && boots.grade().equals("common") && "common".equals(ArmorGear.gradeOf(boots.def())) && boots.subs().isEmpty(),
                "dex boots → swift common " + (boots == null ? null : boots.def().id()));
        ArmorGear.Def voidWant = ArmorGear.legacyDef("int", 50, "helmet", "transcend");
        h.assertTrue(helm != null && helm.def().id().equals(voidWant.id()) && ArmorGear.line(helm.def().concept()).equals("magic") && helm.grade().equals("transcend")
                && "transcend".equals(ArmorGear.gradeOf(helm.def())), "void int helmet → " + voidWant.id() + " " + (helm == null ? null : helm.def().id()));
        // 2026-12-11 예전 갑옷에서 바뀐 것은 분해해도 골드 없음 (설명에도 적힘)
        ItemStack conv = sp.getInventory().getItem(6);
        h.assertTrue(!ArmorData.givesGold(conv) && !ArmorData.givesGold(sp.getItemBySlot(EquipmentSlot.CHEST)) && mmorpg.fabric.smith.Salvage.goldOf(conv) == 0
                && String.join(" ", ((RpgArmorItem) conv.getItem()).lore(conv)).contains("분해 골드 없음"), "converted armor gives no gold");
        done(h, sp);
    }

    /** 갑옷 상점 (클라이언트 없이): 40렙 = 불 나라 섬 — 일반 세트 다섯 (2026-12-10 가운데 줄 ArmorShop.CONCEPT_SLOTS · 계열마다 하나, 세트 값) → 첫 세트 부위 창 → 세트 구매 (일반 · 부옵션 없음) → 돌아가기 */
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
            List<String> shopSets = mmorpg.fabric.shop.ArmorShop.shopSets(isle);
            // 칸은 여섯 (2026-12-11 그 섬의 깡 세트가 일반이면 여섯째 칸) — 불 나라 섬의 깡 세트는 영웅이라 일반은 다섯
            h.assertTrue(slots.length == 6 && shopSets.size() == 5 && shopSets.equals(ArmorGear.sets(isle.key(), "common")), "five common sets in the shop " + slots.length + " / " + shopSets);
            h.assertTrue(c.slots().get(slots[5]).kind() != mmorpg.fabric.ui.Slot.PRICE, "the sixth slot is empty here");
            for (int i = 0; i < shopSets.size(); i++) {
                FormNet.SlotData d = c.slots().get(slots[i]);
                h.assertTrue(d.kind() == mmorpg.fabric.ui.Slot.PRICE && d.num() == price && d.name().contains(ArmorGear.setName(isle.key(), shopSets.get(i)) + " 세트"),
                        "set price " + shopSets.get(i) + " " + d.num() + " vs " + price + " · " + d.name());
            }
            String concept = shopSets.get(0);
            h.assertTrue(Forms.answer(sp, 11, null), "pick " + concept);
            c = chest(sp);
            h.assertTrue(c != null && c.title().contains(ArmorGear.setName(isle.key(), concept) + " 세트"), "pieces window " + (c == null ? null : c.title()));
            int before = Inv.money(sp);
            Forms.answer(sp, 15, null);
            for (ArmorGear.Def d : mmorpg.fabric.shop.ArmorShop.pieces(isle, concept)) {
                h.assertTrue(countIn(sp, GearItems.armorItem(d)) == 1, "bought " + d.id());
            }
            for (int i = 0; i < Inv.SIZE; i++) {
                ArmorGear.Worn w = ArmorData.worn(sp.getInventory().getItem(i));
                if (w != null) h.assertTrue(w.grade().equals("common") && w.subs().isEmpty() && w.enh() == 0, "common, no subs " + w.def().id());
                // 2026-12-11 상점에서 산 갑옷은 분해해도 골드 없음 (실버 → 골드 길을 막음)
                if (w != null) h.assertTrue(!ArmorData.givesGold(sp.getInventory().getItem(i)) && mmorpg.fabric.smith.Salvage.goldOf(sp.getInventory().getItem(i)) == 0,
                        "bought armor gives no gold " + w.def().id());
            }
            h.assertTrue(mmorpg.fabric.smith.Salvage.entries(sp).isEmpty(), "nothing to salvage after shopping");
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

    /**
     * 2026-12-11 장비 큐브 (사용자 "갑옷은 몬스터를 잡으면 낮은 확률로 장비 큐브가 나오고 그 큐브를 까면 장비가 나오는 뽑기형식"): 섬마다 큐브 아이템 (쌓임 64 · 이름 · 설명),
     * 몬스터 처치 훅 → 난수가 확률 아래면 그 몬스터 레벨의 섬 큐브가 떨어져 (빨려 들어) 가방으로, 확률 위면 아무것도
     */
    @GameTest(maxTicks = 40)
    public void gearCubeDrops(GameTestHelper h) {
        h.assertTrue(GearItems.cubes().size() == 12 && ArmorGear.cubeIslands().size() == 12, "a cube item per island " + GearItems.cubes().size());
        for (ArmorGear.Island isle : ArmorGear.cubeIslands()) {
            mmorpg.fabric.gear.GearCubeItem it = GearItems.cubeItem(isle.key());
            ItemStack s = new ItemStack(it);
            h.assertTrue(it != null && it.island() == isle && GearItems.byId(ArmorGear.cubeId(isle.key())) == it && s.getMaxStackSize() == 64, "cube item " + isle.key());
            h.assertTrue(it.getName(s).getString().contains(isle.name() + " 장비 큐브") && mmorpg.fabric.smith.Salvage.goldOf(s) == ArmorGear.cubeGold(isle), "cube name · gold " + isle.key());
            // 2026-12-23 등급 큐브 (섬 × 등급 다섯 — 이름에 등급, 열지 않고 분해 = 그 등급 갑옷 값)
            for (String g : ArmorGear.cubeGrades()) {
                mmorpg.fabric.gear.GearCubeItem gi = GearItems.cubeItem(isle.key(), g);
                ItemStack gs = gi == null ? ItemStack.EMPTY : new ItemStack(gi);
                h.assertTrue(gi != null && gi.island() == isle && g.equals(gi.grade()) && GearItems.byId(ArmorGear.cubeId(isle.key(), g)) == gi && gs.getMaxStackSize() == 64
                        && gi.getName(gs).getString().contains(ArmorGear.gradeName(g) + " 장비 큐브") && mmorpg.fabric.smith.Salvage.goldOf(gs) == ArmorGear.cubeGold(isle, g),
                        "graded cube item " + isle.key() + " " + g);
            }
        }
        h.assertTrue(GearItems.gradedCubes().size() == 60 && GearItems.cubes().get(0).grade() == null, "graded cubes 12 × 5 " + GearItems.gradedCubes().size());
        ServerPlayer sp = player(h);
        Husk husk = TestDummies.make(h.spawnWithNoFreeWill(EntityTypes.HUSK, 3.5F, 2F, 3.5F));
        String key = "crab";
        ArmorGear.Island want = ArmorGear.dropIsland(null, mmorpg.fabric.mob.Monsters.kind(key).level());
        h.assertTrue(want != null && want.key().equals("tides"), "crab (18렙) → 바다 섬 큐브 " + (want == null ? null : want.key()));
        // 2026-12-23 등급은 떨어질 때 굴림 (난수 0 → 일반 등급 큐브)
        net.minecraft.world.item.Item cube = GearItems.cubeItem(want.key(), "common");
        // 확률 위: 아무것도
        mmorpg.fabric.gear.GearCubes.lastDrop = ItemStack.EMPTY;
        ArmorSystem.rand = () -> 0.5;
        mmorpg.fabric.quest.Loot.killHook.accept(sp, husk, key);
        ArmorSystem.rand = Math::random;
        h.assertTrue(mmorpg.fabric.gear.GearCubes.lastDrop.isEmpty(), "no cube above the chance");
        // 확률 아래 (ArmorGear.dropChance = 1%): 큐브 하나
        h.assertTrue(ArmorGear.dropChance() > 0.005 && ArmorGear.dropChance() < 0.5, "drop chance " + ArmorGear.dropChance());
        ArmorSystem.rand = () -> 0.0;
        mmorpg.fabric.quest.Loot.killHook.accept(sp, husk, key);
        ArmorSystem.rand = Math::random;
        ItemStack dropped = mmorpg.fabric.gear.GearCubes.lastDrop;
        h.assertTrue(dropped.is(cube) && dropped.getCount() == 1, "cube dropped: " + dropped);
        h.assertTrue(countIn(sp, cube) == 0, "the cube flies to the player first");
        h.runAfterDelay(mmorpg.fabric.quest.Loot.ABSORB_TICKS + 3, () -> {
            h.assertTrue(countIn(sp, cube) == 1, "cube absorbed into the bag " + countIn(sp, cube));
            for (int i = 0; i < Inv.SIZE; i++) h.assertTrue(ArmorData.worn(sp.getInventory().getItem(i)) == null, "no armor drops directly any more");
            husk.discard();
            done(h, sp);
        });
    }

    /**
     * 2026-12-11 큐브 열기: 손에 든 사막 섬 큐브 ×4 — 하나 열기 (난수를 정해 초월: 큐브는 바로 줄고, 갑옷은 연출 뒤에 · 여는 중에는 다시 못 엶) → 연출이 끝나면
     * 그 섬의 초월 세트 갑옷 하나 (부옵션 넷) 가 가방에 → 웅크리고 열기 = 남은 셋을 한 번에 → 연출 중에 나가면 (flush) 바로 가방으로 · 두 번 받지 않음
     */
    @GameTest(maxTicks = 140)
    public void gearCubeOpens(GameTestHelper h) {
        ServerPlayer sp = player(h);
        ArmorGear.Island isle = ArmorGear.island("sands");
        net.minecraft.world.item.Item cube = GearItems.cubeItem("sands");
        sp.getInventory().setItem(sp.getInventory().getSelectedSlot(), new ItemStack(cube, 4));
        h.assertTrue(sp.getMainHandItem().is(cube), "cube in hand");
        int ticks = ArmorGear.cubeOpenTicks();
        ArmorSystem.rand = () -> 0.9999;
        int n = mmorpg.fabric.gear.GearCubes.open(sp, InteractionHand.MAIN_HAND, false);
        ArmorSystem.rand = Math::random;
        h.assertTrue(n == 1 && sp.getMainHandItem().getCount() == 3 && mmorpg.fabric.gear.GearCubes.opening(sp), "one opened, the cube is used at once " + n);
        List<ItemStack> got = mmorpg.fabric.gear.GearCubes.lastOpened;
        ArmorGear.Worn top = got.size() == 1 ? ArmorData.worn(got.get(0)) : null;
        h.assertTrue(top != null && top.grade().equals("transcend") && top.def().island().equals("sands") && "transcend".equals(ArmorGear.gradeOf(top.def()))
                && top.subs().size() == ArmorGear.subCount("transcend") && top.enh() == 0 && ArmorData.givesGold(got.get(0)), "transcend sands piece rolled " + got);
        h.assertTrue(mmorpg.fabric.gear.GearCubes.open(sp, InteractionHand.MAIN_HAND, false) == 0 && sp.getMainHandItem().getCount() == 3, "cannot open another while opening");
        int armorNow = 0;
        for (int i = 0; i < Inv.SIZE; i++) if (ArmorData.worn(sp.getInventory().getItem(i)) != null) armorNow++;
        h.assertTrue(armorNow == 0, "the armor comes after the reveal");
        h.runAfterDelay(ticks + mmorpg.fabric.quest.Loot.ABSORB_TICKS + 6, () -> {
            int pieces = 0;
            ArmorGear.Worn inBag = null;
            for (int i = 0; i < Inv.SIZE; i++) {
                ArmorGear.Worn w = ArmorData.worn(sp.getInventory().getItem(i));
                if (w != null) {
                    pieces++;
                    inBag = w;
                }
            }
            h.assertTrue(pieces == 1 && inBag.def().id().equals(top.def().id()) && inBag.grade().equals("transcend") && inBag.subs().equals(top.subs())
                    && !mmorpg.fabric.gear.GearCubes.opening(sp), "the rolled piece arrived " + pieces);
            // 웅크리고 열기: 남은 셋을 한 번에 (cubeMulti 10 까지)
            int many = mmorpg.fabric.gear.GearCubes.open(sp, InteractionHand.MAIN_HAND, true);
            h.assertTrue(many == 3 && sp.getMainHandItem().isEmpty() && mmorpg.fabric.gear.GearCubes.lastOpened.size() == 3, "three at once " + many);
            for (ItemStack s : mmorpg.fabric.gear.GearCubes.lastOpened) {
                ArmorGear.Worn w = ArmorData.worn(s);
                h.assertTrue(w != null && w.def().island().equals(isle.key()) && w.grade().equals(ArmorGear.gradeOf(w.def())) && w.subs().size() == ArmorGear.subCount(w.grade()),
                        "piece of the island at its set grade " + s);
            }
            // 연출 중에 나감: 남은 것을 바로 가방으로 (가득이면 발밑) — 연출이 끝나도 두 번 받지 않음
            mmorpg.fabric.gear.GearCubes.flush(sp);
            int afterFlush = 0;
            for (int i = 0; i < Inv.SIZE; i++) if (ArmorData.worn(sp.getInventory().getItem(i)) != null) afterFlush++;
            h.assertTrue(afterFlush == 4 && !mmorpg.fabric.gear.GearCubes.opening(sp), "flush gives the three at once " + afterFlush);
            h.runAfterDelay(ticks + mmorpg.fabric.quest.Loot.ABSORB_TICKS + 12, () -> {
                int end = 0;
                for (int i = 0; i < Inv.SIZE; i++) if (ArmorData.worn(sp.getInventory().getItem(i)) != null) end++;
                h.assertTrue(end == 4, "nothing twice after the reveal " + end);
                done(h, sp);
            });
        });
    }

    /**
     * 2026-12-23 등급 큐브 (사용자 "해당하는 등급의 박스를 열면 그 등급에 맞게" · "보스는 상자를 많이 줌 %는 똑같이"): 사막 섬 영웅 큐브 ×2 — 난수가 0 이어도 (예전
     * 큐브면 일반) 영웅 갑옷 · 웅크리고 열면 남은 하나도 영웅 → 보스 보상 큐브 (Bosses.cubeGift → GearCubes.bossCubes): 난수 0 = 모두 일반, 6개가 보스 몸에서 빨려
     * 들어 가방에 한 묶음, 받은 것 글자에 수 · 등급
     */
    @GameTest(maxTicks = 160)
    public void gearCubeGraded(GameTestHelper h) {
        ServerPlayer sp = player(h);
        ArmorGear.Island isle = ArmorGear.island("sands");
        net.minecraft.world.item.Item hero = GearItems.cubeItem("sands", "hero");
        sp.getInventory().setItem(sp.getInventory().getSelectedSlot(), new ItemStack(hero, 2));
        int ticks = ArmorGear.cubeOpenTicks();
        ArmorSystem.rand = () -> 0.0;
        int n = mmorpg.fabric.gear.GearCubes.open(sp, InteractionHand.MAIN_HAND, false);
        ArmorSystem.rand = Math::random;
        List<ItemStack> got = mmorpg.fabric.gear.GearCubes.lastOpened;
        ArmorGear.Worn w = got.size() == 1 ? ArmorData.worn(got.get(0)) : null;
        h.assertTrue(n == 1 && sp.getMainHandItem().getCount() == 1 && w != null && "hero".equals(w.grade()) && w.def().island().equals("sands")
                && "hero".equals(ArmorGear.gradeOf(w.def())) && w.subs().size() == ArmorGear.subCount("hero"), "hero cube → hero piece even with the lowest roll " + got);
        h.runAfterDelay(ticks + mmorpg.fabric.quest.Loot.ABSORB_TICKS + 6, () -> {
            int many = mmorpg.fabric.gear.GearCubes.open(sp, InteractionHand.MAIN_HAND, true);
            List<ItemStack> more = mmorpg.fabric.gear.GearCubes.lastOpened;
            h.assertTrue(many == 1 && sp.getMainHandItem().isEmpty() && more.size() == 1 && "hero".equals(ArmorData.worn(more.get(0)).grade()), "the other one is hero too " + more);
            mmorpg.fabric.gear.GearCubes.flush(sp);
            // 보스 보상 큐브: 난수 0 → 모두 일반 (한 묶음) · 보스 자리 · 레벨의 섬
            net.minecraft.world.phys.Vec3 from = sp.position().add(2, 2, 0);
            ArmorGear.Island bossIsle = ArmorGear.dropIsland(ArmorSystem.fieldIslandAt(sp.level(), from), 20);
            net.minecraft.world.item.Item common = GearItems.cubeItem(bossIsle.key(), "common");
            int before = countIn(sp, common);
            ArmorSystem.rand = () -> 0.0;
            String line = mmorpg.fabric.boss.Bosses.cubeGift.give(sp, sp.level(), from, 20, 6);
            ArmorSystem.rand = Math::random;
            h.assertTrue(line != null && line.contains("6") && line.contains(ArmorGear.gradeName("common")) && mmorpg.fabric.gear.GearCubes.lastBossCubes == 6,
                    "boss cubes line " + line);
            h.assertTrue(mmorpg.fabric.boss.Bosses.cubeGift.give(sp, sp.level(), from, 20, 0) == null, "no cubes → no line");
            h.runAfterDelay(mmorpg.fabric.quest.Loot.ABSORB_TICKS + 4, () -> {
                h.assertTrue(countIn(sp, common) == before + 6, "six common cubes flew into the bag " + (countIn(sp, common) - before));
                done(h, sp);
            });
        });
    }

    /**
     * 2026-12-12 큐브 자동분해 (사용자 "한번 누르면 일반등급이하 분해 한번 더 누르면 희귀 등급 이하 분해 이런식으로 쭉쭉" · 영웅 이하까지): 단계는 꺼짐 → 일반 이하 →
     * 희귀 이하 → 고귀 이하 → 영웅 이하 → 꺼짐 (키 = 스탯 창 단추와 같은 통로 · 저장), 그 단계 이하 등급이 큐브에서 나오면 갑옷 대신 골드 (장비 분해와 같은 값 —
     * 연출 뒤 지갑으로), 그 위 등급은 가방으로. 연출 중에 나가면 골드도 바로 지갑으로. 초월은 가장 높은 단계에서도 가방으로. 여러 개를 한 번에 열어도 같음
     */
    @GameTest(maxTicks = 200)
    public void gearCubeAutoSalvage(GameTestHelper h) {
        ServerPlayer sp = player(h);
        h.assertTrue(mmorpg.fabric.gear.CubeAuto.enabled() && ArmorGear.autoSalvageMax() == 4 && mmorpg.fabric.gear.CubeAuto.step(sp) == 0, "auto salvage is off at first");
        h.assertTrue(mmorpg.fabric.RpgNet.statAction(sp, mmorpg.fabric.gear.CubeAuto.ACTION) && mmorpg.fabric.gear.CubeAuto.step(sp) == 1, "one key press → common and below");
        h.assertTrue(mmorpg.fabric.gear.CubeAuto.cycle(sp) == 2 && mmorpg.fabric.gear.CubeAuto.cycle(sp) == 3 && mmorpg.fabric.gear.CubeAuto.cycle(sp) == 4
                && mmorpg.fabric.gear.CubeAuto.cycle(sp) == 0, "each press one step up to hero, then off");
        h.assertTrue(mmorpg.fabric.Props.get(sp, mmorpg.fabric.gear.CubeAuto.PROP) == null, "off = nothing stored");
        mmorpg.fabric.gear.CubeAuto.set(sp, 99);
        h.assertTrue(mmorpg.fabric.gear.CubeAuto.step(sp) == 4, "clamped to the top step");
        mmorpg.fabric.gear.CubeAuto.set(sp, 2);
        h.assertTrue("2".equals(mmorpg.fabric.Props.get(sp, mmorpg.fabric.gear.CubeAuto.PROP)) && mmorpg.fabric.gear.CubeAuto.step(sp) == 2, "stored on the player");
        h.assertTrue(mmorpg.fabric.gear.CubeAuto.lore(2).stream().anyMatch(l -> l.contains("희귀 이하")) && mmorpg.fabric.gear.CubeAuto.lore(0).stream().anyMatch(l -> l.contains("모두 가방"))
                && mmorpg.fabric.gear.CubeAuto.lore(2).stream().anyMatch(l -> l.contains("초월 갑옷은 늘 가방")), "step lore " + mmorpg.fabric.gear.CubeAuto.lore(2));
        net.minecraft.world.item.Item cube = GearItems.cubeItem("sands");
        net.minecraft.world.item.Item goldCoin = mmorpg.fabric.economy.EconomyItems.coin(mmorpg.core.Economy.Kind.GOLD);
        sp.getInventory().setItem(sp.getInventory().getSelectedSlot(), new ItemStack(cube, 6));
        int ticks = ArmorGear.cubeOpenTicks();
        int wait = ticks + mmorpg.fabric.quest.Loot.ABSORB_TICKS + 6;
        int gCommon = ArmorGear.salvageGold(ArmorGear.def("sands", ArmorGear.sets("sands", "common").get(0), "helmet"), "common");
        int gHero = ArmorGear.salvageGold(ArmorGear.def("sands", ArmorGear.sets("sands", "hero").get(0), "helmet"), "hero");
        h.assertTrue(gCommon == 1 && gHero == 6 && gold(sp) == 0, "sands gold " + gCommon + " " + gHero);
        // 희귀 이하 단계 · 일반이 나옴 (난수 0): 갑옷 대신 골드 — 연출이 끝난 뒤 지갑으로
        ArmorSystem.rand = () -> 0.0;
        int n = mmorpg.fabric.gear.GearCubes.open(sp, InteractionHand.MAIN_HAND, false);
        ArmorSystem.rand = Math::random;
        h.assertTrue(n == 1 && sp.getMainHandItem().getCount() == 5 && mmorpg.fabric.gear.GearCubes.lastOpened.isEmpty() && mmorpg.fabric.gear.GearCubes.lastAutoCount == 1
                && mmorpg.fabric.gear.GearCubes.lastAutoGold == gCommon && gold(sp) == 0, "common piece → auto salvage (the gold comes after the reveal)");
        h.runAfterDelay(wait, () -> {
            h.assertTrue(armorIn(sp) == 0 && gold(sp) == gCommon && countIn(sp, goldCoin) == 0 && !mmorpg.fabric.gear.GearCubes.opening(sp),
                    "gold in the wallet, no armor · no coin item in the bag: " + gold(sp));
            // 희귀 이하 단계 · 영웅이 나옴 (난수 0.99): 가방으로
            ArmorSystem.rand = () -> 0.99;
            int m = mmorpg.fabric.gear.GearCubes.open(sp, InteractionHand.MAIN_HAND, false);
            ArmorSystem.rand = Math::random;
            List<ItemStack> kept = mmorpg.fabric.gear.GearCubes.lastOpened;
            h.assertTrue(m == 1 && kept.size() == 1 && "hero".equals(ArmorData.worn(kept.get(0)).grade()) && mmorpg.fabric.gear.GearCubes.lastAutoCount == 0,
                    "hero piece is above the step → kept " + kept);
            h.runAfterDelay(wait, () -> {
                h.assertTrue(armorIn(sp) == 1 && gold(sp) == gCommon, "the hero piece arrived, gold unchanged " + armorIn(sp) + " " + gold(sp));
                // 영웅 이하 단계: 영웅도 골드 — 연출 중에 나가면 (flush) 바로 지갑으로, 연출이 끝나도 두 번 받지 않음
                mmorpg.fabric.gear.CubeAuto.set(sp, 4);
                ArmorSystem.rand = () -> 0.99;
                mmorpg.fabric.gear.GearCubes.open(sp, InteractionHand.MAIN_HAND, false);
                ArmorSystem.rand = Math::random;
                h.assertTrue(mmorpg.fabric.gear.GearCubes.lastAutoCount == 1 && mmorpg.fabric.gear.GearCubes.lastAutoGold == gHero && gold(sp) == gCommon, "hero piece → auto salvage at the top step");
                mmorpg.fabric.gear.GearCubes.flush(sp);
                h.assertTrue(gold(sp) == gCommon + gHero && armorIn(sp) == 1 && !mmorpg.fabric.gear.GearCubes.opening(sp), "leaving during the reveal → gold at once " + gold(sp));
                // 초월 (난수 0.9999) 은 가장 높은 단계에서도 가방으로
                ArmorSystem.rand = () -> 0.9999;
                mmorpg.fabric.gear.GearCubes.open(sp, InteractionHand.MAIN_HAND, false);
                ArmorSystem.rand = Math::random;
                h.assertTrue(mmorpg.fabric.gear.GearCubes.lastAutoCount == 0 && mmorpg.fabric.gear.GearCubes.lastOpened.size() == 1
                        && "transcend".equals(ArmorData.worn(mmorpg.fabric.gear.GearCubes.lastOpened.get(0)).grade()), "transcend is never salvaged");
                mmorpg.fabric.gear.GearCubes.flush(sp);
                h.assertTrue(armorIn(sp) == 2 && gold(sp) == gCommon + gHero, "transcend piece in the bag " + armorIn(sp));
                // 웅크리고 열기 (남은 둘 — 둘 다 일반): 둘 다 골드
                ArmorSystem.rand = () -> 0.0;
                int many = mmorpg.fabric.gear.GearCubes.open(sp, InteractionHand.MAIN_HAND, true);
                ArmorSystem.rand = Math::random;
                h.assertTrue(many == 2 && sp.getMainHandItem().isEmpty() && mmorpg.fabric.gear.GearCubes.lastAutoCount == 2 && mmorpg.fabric.gear.GearCubes.lastAutoGold == 2L * gCommon
                        && mmorpg.fabric.gear.GearCubes.lastOpened.isEmpty(), "two at once → both salvaged " + many);
                h.runAfterDelay(wait + 4, () -> {
                    h.assertTrue(gold(sp) == gCommon * 3 + gHero && armorIn(sp) == 2 && countIn(sp, goldCoin) == 0, "end: gold " + gold(sp) + " armor " + armorIn(sp));
                    // 꺼짐: 다시 모두 가방으로
                    mmorpg.fabric.gear.CubeAuto.set(sp, 0);
                    h.assertTrue(mmorpg.fabric.gear.GearCubes.roll(ArmorGear.island("sands"), 3, mmorpg.fabric.gear.CubeAuto.step(sp)).stream().noneMatch(mmorpg.fabric.gear.GearCubes.Opened::auto),
                            "off → nothing is salvaged");
                    done(h, sp);
                });
            });
        });
    }

    /** 가방의 섬 갑옷 수 */
    private static int armorIn(ServerPlayer sp) {
        int n = 0;
        for (int i = 0; i < Inv.SIZE; i++) if (ArmorData.worn(sp.getInventory().getItem(i)) != null) n++;
        return n;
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
            Weapon w = Weapons.current("sword", 10, "common"); // (2026-12-11 상점 = 그 칸의 컨셉 무기 — 철 검)
            int price = (int) Weapons.shopPrice(w);
            int at = mmorpg.fabric.shop.Shop.firstSlot(0); // 2027-01-02 무기 종류 여덟 (한 줄 — 등급 그림 바로 옆부터)
            h.assertTrue(c.slots().get(at).num() == price && c.slots().get(at).kind() == mmorpg.fabric.ui.Slot.PRICE, "price shown " + c.slots().get(at).num());
            h.assertTrue(Forms.answer(sp, at, null), "pick sword");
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

    /**
     * 2026-12-11 무기 컨셉 (사용자 "현재있는 무기들 디자인은 스킨으로 넘기고 무기는 다 같은 컨셉으로"): 예전 조합 무기 → 컨셉 무기 (WeaponConvert — 접속 때 부름).
     * 같은 종류 · 등급 · 레벨, 강화 단계는 그대로, 부옵션은 등급 수만큼 굴림, 원래 디자인은 무기 스킨으로 받음. 컨셉 무기는 그대로 · 두 번 바뀌지 않음
     */
    @GameTest(maxTicks = 20)
    public void oldWeaponsBecomeConceptWeapons(GameTestHelper h) {
        ServerPlayer sp = player(h);
        h.assertTrue(RpgItems.CONCEPT_WEAPONS.size() == 567 && RpgItems.WEAPONS.size() == 299 && RpgItems.byId("rpg:sword_frost_l30") != null, "concept weapons registered "
                + RpgItems.CONCEPT_WEAPONS.size());
        ItemStack hero = new ItemStack(RpgItems.byId("rpg:sword_l40_hero"));
        WeaponEnhance.write(hero, 7);
        sp.getInventory().setItem(3, hero);
        sp.getInventory().setItem(4, new ItemStack(RpgItems.byId("rpg:wand_l55_transcend")));
        sp.getInventory().setItem(5, new ItemStack(RpgItems.byId("rpg:dagger_l10_common")));
        ItemStack frost = new ItemStack(RpgItems.byId("rpg:sword_frost_l30"));
        sp.getInventory().setItem(6, frost);
        h.assertTrue(mmorpg.fabric.gear.WeaponConvert.target(hero).id().equals("rpg:sword_abyss_l40") && mmorpg.fabric.gear.WeaponConvert.target(frost) == null, "targets");
        java.util.function.DoubleSupplier was = ArmorSystem.rand;
        ArmorSystem.rand = () -> 0.5;
        int n;
        try {
            n = mmorpg.fabric.gear.WeaponConvert.convertAll(sp, sp.getInventory());
        } finally {
            ArmorSystem.rand = was;
        }
        ItemStack a = sp.getInventory().getItem(3);
        ItemStack b = sp.getInventory().getItem(4);
        ItemStack c = sp.getInventory().getItem(5);
        h.assertTrue(n == 3, "three weapons changed " + n);
        h.assertTrue(a.is(RpgItems.byId("rpg:sword_abyss_l40")) && WeaponEnhance.of(a) == 7 && mmorpg.fabric.gear.WeaponData.subs(a).size() == 3, "hero sword → abyss +7 with three subs "
                + a + " " + mmorpg.fabric.gear.WeaponData.subs(a));
        // 2026-12-31 예전 초월 → 레바테인 (영웅 — 부옵션 셋)
        h.assertTrue(b.is(RpgItems.byId("rpg:wand_laevateinn_l55")) && mmorpg.fabric.gear.WeaponData.subs(b).size() == 3
                && mmorpg.fabric.gear.WeaponData.subs(b).stream().noneMatch(x -> x.kind().equals("atk") || x.kind().equals("matk")), "transcend wand → hero laevateinn (no power sub — the main option) "
                        + mmorpg.fabric.gear.WeaponData.subs(b));
        h.assertTrue(c.is(RpgItems.byId("rpg:dagger_iron_l10")) && mmorpg.fabric.gear.WeaponData.rolled(c) && mmorpg.fabric.gear.WeaponData.subs(c).isEmpty(), "common dagger → iron");
        h.assertTrue(sp.getInventory().getItem(6) == frost && !mmorpg.fabric.gear.WeaponData.rolled(frost), "concept weapon untouched");
        h.assertTrue(mmorpg.fabric.cosmetic.Cosmetics.owns(sp, "classic_sword_hero") && mmorpg.fabric.cosmetic.Cosmetics.owns(sp, "classic_wand_transcend")
                && mmorpg.fabric.cosmetic.Cosmetics.owns(sp, "classic_dagger_common") && !mmorpg.fabric.cosmetic.Cosmetics.owns(sp, "classic_sword_rare"), "old designs given as skins");
        h.assertTrue(mmorpg.fabric.gear.WeaponConvert.convertAll(sp, sp.getInventory()) == 0, "nothing left to change");
        // 창고 (/창고) 의 예전 무기도 접속 때 바뀜 (convertStorage) — 다른 아이템 · 컨셉 무기는 그대로
        mmorpg.fabric.storage.StorageData store = mmorpg.fabric.storage.StorageData.of(sp);
        store.page(0).set(7, new ItemStack(RpgItems.byId("rpg:axe_l30_hero")));
        store.page(1).set(0, new ItemStack(RpgItems.byId("rpg:lance_l20_noble")));
        store.page(1).set(1, new ItemStack(Items.DIRT, 3));
        int stored = mmorpg.fabric.gear.WeaponConvert.convertStorage(sp);
        h.assertTrue(stored == 2 && store.page(0).get(7).is(RpgItems.byId("rpg:axe_abyss_l30")) && mmorpg.fabric.gear.WeaponData.subs(store.page(0).get(7)).size() == 3
                && store.page(1).get(0).is(RpgItems.byId("rpg:lance_gold_l20")) && store.page(1).get(1).is(Items.DIRT) && mmorpg.fabric.gear.WeaponConvert.convertStorage(sp) == 0
                && mmorpg.fabric.cosmetic.Cosmetics.owns(sp, "classic_axe_hero"), "storage weapons change too: " + stored + " " + store.page(0).get(7) + " " + store.page(1).get(0));
        store.page(0).set(7, ItemStack.EMPTY);
        store.page(1).set(0, ItemStack.EMPTY);
        store.page(1).set(1, ItemStack.EMPTY);
        // 가방에 주면 부옵션을 굴림 (상점 · 제작 · 보상) — 예전 조합 무기는 굴리지 않음
        Inv.give(sp, new ItemStack(RpgItems.byId("rpg:bow_bluesteel_l20")));
        Inv.give(sp, new ItemStack(RpgItems.byId("rpg:bow_l20_rare")));
        ItemStack bought = ItemStack.EMPTY;
        ItemStack oldBow = ItemStack.EMPTY;
        for (int i = 0; i < 36; i++) {
            ItemStack x = sp.getInventory().getItem(i);
            if (x.is(RpgItems.byId("rpg:bow_bluesteel_l20"))) bought = x;
            if (x.is(RpgItems.byId("rpg:bow_l20_rare"))) oldBow = x;
        }
        h.assertTrue(!bought.isEmpty() && mmorpg.fabric.gear.WeaponData.subs(bought).size() == 1 && !oldBow.isEmpty() && !mmorpg.fabric.gear.WeaponData.rolled(oldBow),
                "given concept weapon rolls its sub option " + mmorpg.fabric.gear.WeaponData.subs(bought));
        done(h, sp);
    }

    /**
     * 2026-12-11 무기 컨셉 (사용자 "각 무기도 주옵션도 있음 … 주 옵션과 별개로 기본 공격력은 있음 … 주옵션없고 깡공만 높은 무기"): 오른손에 든 컨셉 무기의
     * 주옵션 · 부옵션이 갑옷의 스탯 합에 더해짐 (요구 레벨이 모자란 무기는 빼고), 내려놓으면 빠짐. 깡공 컨셉은 주옵션 없이 기본 공격력 +8%.
     * 예전 조합 무기는 아무것도 더하지 않음
     */
    @GameTest(maxTicks = 20)
    public void heldConceptWeaponAddsOptions(GameTestHelper h) {
        ServerPlayer sp = player(h);
        sp.setExperienceLevels(40);
        ItemStack frost = new ItemStack(RpgItems.byId("rpg:sword_frost_l30"));
        mmorpg.fabric.gear.WeaponData.set(frost, List.of(new ArmorGear.Sub("critDmg", 2.0)));
        sp.setItemInHand(InteractionHand.MAIN_HAND, frost);
        ArmorSystem.armorTick(sp);
        // 2026-12-23 주옵션 × 1.2 (서리 4 → 4.8 · 30렙 배율) — 값은 규칙에서
        double frostMain = mmorpg.core.WeaponConcepts.mainValue(mmorpg.core.WeaponConcepts.get("frost"), 30);
        h.assertTrue(Math.abs(ArmorSystem.total(sp, "cdr") - frostMain) < 1e-6 && Math.abs(ArmorSystem.total(sp, "critDmg") - 2.0) < 1e-6, "frost sword: cooldown "
                + frostMain + " · crit damage 2 " + ArmorSystem.totals(sp));
        // 요구 레벨이 모자란 무기 (레바테인 60렙) 는 더하지 않음
        ItemStack high = new ItemStack(RpgItems.byId("rpg:sword_laevateinn_l60"));
        mmorpg.fabric.gear.WeaponData.set(high, List.of());
        sp.setItemInHand(InteractionHand.MAIN_HAND, high);
        ArmorSystem.armorTick(sp);
        h.assertTrue(ArmorSystem.totals(sp).isEmpty(), "weapon above the level adds nothing " + ArmorSystem.totals(sp));
        // 쓸 수 있는 레바테인 (40렙): 공격력 % 주옵션 · 완드는 마력 %
        ItemStack lae = new ItemStack(RpgItems.byId("rpg:sword_laevateinn_l40"));
        mmorpg.fabric.gear.WeaponData.set(lae, List.of());
        sp.setItemInHand(InteractionHand.MAIN_HAND, lae);
        ArmorSystem.armorTick(sp);
        double laeMain = mmorpg.core.WeaponConcepts.mainValue(mmorpg.core.WeaponConcepts.get("laevateinn"), 40);
        h.assertTrue(laeMain > 12 && Math.abs(ArmorSystem.total(sp, "atk") - laeMain) < 1e-6 && ArmorSystem.total(sp, "matk") == 0, "laevateinn sword: attack "
                + laeMain + "% " + ArmorSystem.totals(sp));
        ItemStack wand = new ItemStack(RpgItems.byId("rpg:wand_laevateinn_l40"));
        mmorpg.fabric.gear.WeaponData.set(wand, List.of());
        sp.setItemInHand(InteractionHand.MAIN_HAND, wand);
        ArmorSystem.armorTick(sp);
        h.assertTrue(Math.abs(ArmorSystem.total(sp, "matk") - laeMain) < 1e-6 && ArmorSystem.total(sp, "atk") == 0, "laevateinn wand: magic " + laeMain + "% "
                + ArmorSystem.totals(sp));
        // 깡공 (강철 40렙): 주옵션 없음 · 기본 공격력은 예전 일반 40렙 칼 × 1.08, 예전 조합 무기는 아무것도 없음
        Weapon steel = Weapons.conceptWeapon("sword", "steel", 40);
        Weapon old = Weapons.weaponFrom("sword", 40, "common");
        sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RpgItems.byId(steel.id())));
        ArmorSystem.armorTick(sp);
        h.assertTrue(ArmorSystem.totals(sp).isEmpty() && Math.abs(steel.damage() - Weapons.round1(old.damage() * 1.08)) < 1e-9 && steel.damage() > old.damage(),
                "raw concept: no option, base attack " + old.damage() + " → " + steel.damage());
        ItemStack unrolled = new ItemStack(RpgItems.byId("rpg:sword_abyss_l40"));
        sp.setItemInHand(InteractionHand.MAIN_HAND, unrolled);
        ArmorSystem.armorTick(sp);
        h.assertTrue(mmorpg.fabric.gear.WeaponData.subs(sp.getMainHandItem()).size() == 3 && ArmorSystem.total(sp, "steal") > 0, "an unrolled weapon rolls when first held "
                + ArmorSystem.totals(sp));
        sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RpgItems.byId("rpg:sword_l40_hero")));
        ArmorSystem.armorTick(sp);
        h.assertTrue(ArmorSystem.totals(sp).isEmpty(), "old weapon adds nothing " + ArmorSystem.totals(sp));
        sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        ArmorSystem.armorTick(sp);
        done(h, sp);
    }

    /**
     * 2026-12-30 미스틸테인 「맹세하지 않은 가지」 (사용자 카드 "미스틸테인 — 하얀 가지 날에 금빛 열매, 방어를 뚫고 꿰뚫음" — WeaponPowers · rules_more
     * WEAPON_CONCEPTS.special): 미스틸테인을 들고 적을 맞히면 열매가 맺힘 (한 틱의 여러 타격은 하나 · 최대 5 · 등 뒤에 후광), 가득 찬 뒤의 타격이 흰 가지 창을 불러 맞은 적과
     * 그 뒤에 늘어선 적에게 그 타격 피해의 50% (무속성), 줄에서 벗어난 적은 그대로. 창의 피해는 열매를 맺지 않음 · 다른 무기 (특수 능력이 없어진 레바테인) · 요구 레벨이 모자란
     * 미스틸테인은 맺지 않음
     */
    @GameTest(maxTicks = 60)
    public void mistilteinnBranchPierces(GameTestHelper h) {
        ServerPlayer sp = player(h);
        sp.setExperienceLevels(55);
        wearNothing(sp);
        Husk a = TestDummies.make(h.spawnWithNoFreeWill(EntityTypes.HUSK, 1.5F, 2F, 3.5F));
        Husk b = TestDummies.make(h.spawnWithNoFreeWill(EntityTypes.HUSK, 1.5F, 2F, 6.5F));
        Husk side = TestDummies.make(h.spawnWithNoFreeWill(EntityTypes.HUSK, 5.5F, 2F, 4.5F));
        a.addTag(mmorpg.fabric.job.ElementSystem.TEST_ELEMENTS);
        // 영웅으로 내려간 레바테인 · 요구 레벨이 모자란 미스틸테인 (60렙): 맺히지 않음
        sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RpgItems.byId("rpg:sword_laevateinn_l50")));
        mmorpg.fabric.DamageNumbers.hitHook.hit(sp, a, 10, false);
        sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RpgItems.byId("rpg:sword_mistilteinn_l60")));
        mmorpg.fabric.DamageNumbers.hitHook.hit(sp, a, 10, false);
        h.assertTrue(mmorpg.fabric.gear.WeaponPowers.berries(sp) == 0 && !mmorpg.fabric.gear.WeaponPowers.haloOpen(sp), "no berries without a usable mistilteinn "
                + mmorpg.fabric.gear.WeaponPowers.berries(sp));
        // 미스틸테인 (60렙): 한 틱의 세 타격 = 열매 하나. 부옵션은 정해 둠 (일반 몬스터 피해 +10% — 2026-12-12 창에 공격 쪽 배율이 한 번 더 곱해지지 않는지:
        // 굴린 부옵션에 일반 몬스터 피해가 끼면 100 이 아니라 101.x 가 되어 이 시험이 가끔 실패했음)
        sp.setExperienceLevels(60);
        ItemStack mist = new ItemStack(RpgItems.byId("rpg:sword_mistilteinn_l60"));
        mmorpg.fabric.gear.WeaponData.set(mist, List.of(new ArmorGear.Sub("mob", 10.0)));
        sp.setItemInHand(InteractionHand.MAIN_HAND, mist);
        ArmorSystem.armorTick(sp);
        h.assertTrue(Math.abs(ArmorSystem.total(sp, "mob") - 10.0) < 1e-6 && Math.abs(ArmorSystem.foeMult(sp, a) - 1.1) < 1e-6, "held sword: monster damage +10% " + ArmorSystem.totals(sp));
        for (int i = 0; i < 3; i++) mmorpg.fabric.DamageNumbers.hitHook.hit(sp, a, 10, false);
        h.assertTrue(mmorpg.fabric.gear.WeaponPowers.berries(sp) == 1 && mmorpg.fabric.gear.WeaponPowers.haloOpen(sp), "three hits in one tick make one berry (halo open) "
                + mmorpg.fabric.gear.WeaponPowers.berries(sp));
        // 줄: 맞은 적 뒤로 12칸 · 눕힌 줄
        Vec3[] line = mmorpg.fabric.gear.WeaponPowers.pierceLine(sp, a, 12);
        h.assertTrue(Math.abs(line[3].y) < 1e-9 && Math.abs(line[2].distanceTo(line[1]) - 12) < 1e-6 && line[0].distanceTo(line[1]) < 2.1, "level line, 12 blocks behind the victim");
        h.runAfterDelay(2, () -> {
            mmorpg.fabric.DamageNumbers.hitHook.hit(sp, a, 10, false);
            h.assertTrue(mmorpg.fabric.gear.WeaponPowers.berries(sp) == 2, "the next tick's hit adds one " + mmorpg.fabric.gear.WeaponPowers.berries(sp));
            // 가득 참 (5) → 다음 타격 (피해 200) 이 창을 부름: 맞은 적 a 와 그 뒤 b 에 100 씩, 옆으로 4칸 벗어난 과녁은 그대로
            mmorpg.fabric.gear.WeaponPowers.setBerries(sp, 5, 200);
            double a0 = TestDummies.dealtBy(a);
            double b0 = TestDummies.dealtBy(b);
            double s0 = TestDummies.dealtBy(side);
            mmorpg.fabric.DamageNumbers.hitHook.hit(sp, a, 200, false);
            h.assertTrue(mmorpg.fabric.gear.WeaponPowers.berries(sp) == 0 && !mmorpg.fabric.gear.WeaponPowers.haloOpen(sp), "the spear spends the berries " + mmorpg.fabric.gear.WeaponPowers.berries(sp));
            h.runAfterDelay(9, () -> {
                double da = TestDummies.dealtBy(a) - a0;
                double db = TestDummies.dealtBy(b) - b0;
                double ds = TestDummies.dealtBy(side) - s0;
                h.assertTrue(Math.abs(da - 100) < 0.5 && Math.abs(db - 100) < 0.5 && ds == 0, "the spear deals half of the hit along the line (monster damage % not applied twice): "
                        + da + " · " + db + " · side " + ds);
                h.assertTrue(mmorpg.fabric.job.ElementSystem.auraOf(a) == null || mmorpg.fabric.job.ElementSystem.auraOf(a).isEmpty(), "no element: " + mmorpg.fabric.job.ElementSystem.auraOf(a));
                h.assertTrue(mmorpg.fabric.gear.WeaponPowers.berries(sp) == 0, "spear damage makes no berry " + mmorpg.fabric.gear.WeaponPowers.berries(sp));
                a.discard();
                b.discard();
                side.discard();
                sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                done(h, sp);
            });
        });
    }

    /**
     * 2026-12-31 레바테인 초월 → 영웅 (처음에는 고귀 — 사용자 "영웅으로 바꿔" · 사용자 "레바테인 너무 만들기 쉬운거 같음 고귀등급으로 하향시키고 초월등급은 다른걸로 만들거임" · 카드 "이미 가진 사람 건 → 같이
     * 고귀로 내림"): 접속 때 한 번 가방 · 엔더 상자 · 창고의 레바테인 부옵션을 좋은 세 줄만 (강화 · 분해 표시 그대로), 줄이 적은 것은 그대로, 두 번째부터는 하지 않음.
     * 장터에서 온 것은 가방에 들어올 때
     */
    @GameTest(maxTicks = 20)
    public void laevateinnBecomesHero(GameTestHelper h) {
        ServerPlayer sp = player(h);
        java.util.function.BiFunction<String, Double, ArmorGear.Sub> sub = (kind, k) -> new ArmorGear.Sub(kind, mmorpg.core.WeaponConcepts.subRange(kind, 60)[1] * k);
        List<ArmorGear.Sub> four = List.of(sub.apply("crit", 0.5), sub.apply("critDmg", 1.0), sub.apply("rune", 0.6), sub.apply("boss", 0.9));
        java.util.function.Supplier<ItemStack> make = () -> {
            ItemStack st = new ItemStack(RpgItems.byId("rpg:sword_laevateinn_l60"));
            WeaponEnhance.write(st, 7);
            mmorpg.fabric.gear.WeaponData.set(st, four);
            return st;
        };
        Weapon w = Weapons.conceptWeapon("sword", "laevateinn", 60);
        h.assertTrue(w.grade().id().equals("hero") && Weapons.conceptWeapon("sword", "mistilteinn", 60).grade().id().equals("transcend"), "grades: laevateinn hero · mistilteinn transcend");
        sp.getInventory().setItem(3, make.get());
        ItemStack one = new ItemStack(RpgItems.byId("rpg:bow_laevateinn_l40"));
        mmorpg.fabric.gear.WeaponData.set(one, List.of(sub.apply("aspd", 0.4)));
        sp.getInventory().setItem(4, one);
        ItemStack abyss = new ItemStack(RpgItems.byId("rpg:sword_abyss_l40"));
        mmorpg.fabric.gear.WeaponData.set(abyss, four.subList(0, 3));
        sp.getInventory().setItem(5, abyss);
        sp.getEnderChestInventory().setItem(0, make.get());
        mmorpg.fabric.storage.StorageData store = mmorpg.fabric.storage.StorageData.of(sp);
        store.page(0).set(8, make.get());
        sp.removeTag("mmorpg.lae_hero"); // (들어올 때 이미 한 번 정리한 것으로 적힘)
        int n = mmorpg.fabric.gear.WeaponConvert.demoteAll(sp);
        List<ArmorGear.Sub> best = List.of(four.get(1), four.get(2), four.get(3)); // 치명 확률 (0.5) 이 빠짐
        for (ItemStack st : List.of(sp.getInventory().getItem(3), sp.getEnderChestInventory().getItem(0), store.page(0).get(8))) {
            h.assertTrue(mmorpg.fabric.gear.WeaponData.subs(st).size() == 3 && mmorpg.fabric.gear.WeaponData.subs(st).get(0).kind().equals("critDmg")
                    && mmorpg.fabric.gear.WeaponData.subs(st).get(1).kind().equals("rune") && mmorpg.fabric.gear.WeaponData.subs(st).get(2).kind().equals("boss")
                    && WeaponEnhance.of(st) == 7, "the three best lines stay · +7: " + mmorpg.fabric.gear.WeaponData.subs(st)
                            + " want " + best);
        }
        h.assertTrue(n == 4 && mmorpg.fabric.gear.WeaponData.subs(sp.getInventory().getItem(4)).size() == 1 && mmorpg.fabric.gear.WeaponData.subs(sp.getInventory().getItem(5)).size() == 3,
                "one-line bow · hero sword untouched, four laevateinn found: " + n);
        sp.getInventory().setItem(6, make.get());
        h.assertTrue(mmorpg.fabric.gear.WeaponConvert.demoteAll(sp) == 0 && mmorpg.fabric.gear.WeaponData.subs(sp.getInventory().getItem(6)).size() == 4, "only once per character");
        sp.getInventory().setItem(6, ItemStack.EMPTY);
        sp.getInventory().setItem(3, ItemStack.EMPTY);
        Inv.give(sp, make.get());
        ItemStack got = ItemStack.EMPTY;
        for (int i = 0; i < 36; i++) if (sp.getInventory().getItem(i).is(RpgItems.byId("rpg:sword_laevateinn_l60"))) got = sp.getInventory().getItem(i);
        h.assertTrue(!got.isEmpty() && mmorpg.fabric.gear.WeaponData.subs(got).size() == 3, "a received one is trimmed too " + mmorpg.fabric.gear.WeaponData.subs(got));
        store.page(0).set(8, ItemStack.EMPTY);
        done(h, sp);
    }

    /**
     * 2026-12-23 장비 칸 (gear.Equipment — 모드 없는 클라이언트의 규칙을 가짜 플레이어에 FORCE): 빈 무기 칸 (핫바 9번) 에 가진 무기를 끼움 → 메뉴처럼 바꿔 끼기 (9번 칸 ·
     * 든 칸) → 다른 칸에 든 무기는 "장착하지 않은 무기" → 총 스펙은 든 칸과 상관없이 장착한 무기 → 가방 화면의 9번 칸 · 숫자 키 9 · 갑옷 칸 · 갑옷 Shift 누름 ·
     * 갑옷 우클릭 막힘 → 주운 것은 빈 무기 칸에 안 들어감 → 직접 뺀 뒤에는 다시 끼지 않음 → 무기가 아닌 것은 9번 칸에서 가방으로
     */
    @GameTest(maxTicks = 20)
    public void equipSlotRules(GameTestHelper h) {
        ServerPlayer sp = player(h);
        int S = mmorpg.fabric.gear.Equipment.SLOT;
        mmorpg.fabric.gear.Equipment.FORCE.add(sp.getUUID());
        try {
            net.minecraft.world.entity.player.Inventory inv = sp.getInventory();
            inv.clearContent();
            java.util.List<mmorpg.fabric.RpgWeaponItem> usable = new java.util.ArrayList<>();
            for (mmorpg.fabric.RpgWeaponItem w : RpgItems.WEAPONS) {
                if (usable.size() >= 2 || w.weapon().legacy() || !RpgCombat.levelLackOf(sp, w.weapon()).isEmpty()) continue;
                if (usable.isEmpty() || !usable.get(0).weapon().type().equals(w.weapon().type())) usable.add(w);
            }
            h.assertTrue(usable.size() == 2, "two usable weapons " + usable.size());
            Weapon w0 = usable.get(0).weapon();
            Weapon w1 = usable.get(1).weapon();
            inv.setItem(0, new ItemStack(usable.get(0)));
            inv.setItem(12, new ItemStack(usable.get(1)));
            sp.removeTag("mmorpg.weapon_off");
            mmorpg.fabric.gear.Equipment.check(sp);
            h.assertTrue(inv.getItem(S).getItem() == usable.get(0) && inv.getItem(0).isEmpty(), "empty weapon slot gets the first usable weapon " + inv.getItem(S));
            h.assertTrue(mmorpg.fabric.gear.Equipment.equip(sp, 12), "equip from the bag");
            h.assertTrue(inv.getItem(S).getItem() == usable.get(1) && inv.getItem(12).getItem() == usable.get(0) && inv.getSelectedSlot() == S,
                    "swapped into slot 9 (old weapon to the bag slot) · slot 9 held");
            // 다른 칸에 든 무기는 장착하지 않은 무기 · 총 스펙은 장착한 무기 (든 칸과 상관없이 같은 전투력)
            inv.setItem(3, new ItemStack(usable.get(0)));
            inv.setSelectedSlot(3);
            h.assertTrue(RpgCombat.lackOf(sp, w0).stream().anyMatch(Weapons.Lack::isEquip) && RpgCombat.levelLackOf(sp, w0).isEmpty(),
                    "unequipped weapon in hand: equip lack only " + RpgCombat.lackOf(sp, w0));
            h.assertTrue(mmorpg.fabric.gear.Equipment.WARN.equals(RpgCombat.reqText(sp, w0)), "warning text " + RpgCombat.reqText(sp, w0));
            mmorpg.fabric.CombatPowers.Sheet held3 = mmorpg.fabric.CombatPowers.of(sp);
            inv.setSelectedSlot(S);
            h.assertTrue(RpgCombat.lackOf(sp, w1).isEmpty(), "the equipped weapon is usable " + RpgCombat.lackOf(sp, w1));
            mmorpg.fabric.CombatPowers.Sheet held9 = mmorpg.fabric.CombatPowers.of(sp);
            h.assertTrue(held3.weapon() != null && held3.weapon().id().equals(w1.id()) && held3.cp() == held9.cp(),
                    "spec follows the equipped weapon whatever is held: " + held3.cp() + " / " + held9.cp());
            inv.setItem(3, ItemStack.EMPTY);
            // 가방 화면 (E — 메뉴 칸 36 + 8 = 핫바 9번): 집기 · 숫자 키 9 바꾸기 막힘
            ItemStack eq = inv.getItem(S).copy();
            sp.inventoryMenu.clicked(36 + S, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, sp);
            h.assertTrue(ItemStack.isSameItemSameComponents(inv.getItem(S), eq) && sp.inventoryMenu.getCarried().isEmpty(), "slot 9 pickup blocked");
            sp.inventoryMenu.clicked(12, S, net.minecraft.world.inventory.ContainerInput.SWAP, sp);
            h.assertTrue(ItemStack.isSameItemSameComponents(inv.getItem(S), eq) && inv.getItem(12).getItem() == usable.get(0), "number key 9 swap blocked");
            // 갑옷: 갑옷 칸 집기 · Shift 누름 · 우클릭 막힘
            RpgArmorItem helmItem = null;
            for (RpgArmorItem a : GearItems.armor()) {
                Equippable e = a.getDefaultInstance().get(DataComponents.EQUIPPABLE);
                if (e != null && e.slot() == EquipmentSlot.HEAD) {
                    helmItem = a;
                    break;
                }
            }
            h.assertTrue(helmItem != null, "a helmet item");
            sp.setItemSlot(EquipmentSlot.HEAD, new ItemStack(helmItem));
            sp.inventoryMenu.clicked(net.minecraft.world.inventory.InventoryMenu.ARMOR_SLOT_START, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, sp);
            h.assertTrue(!sp.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && sp.inventoryMenu.getCarried().isEmpty(), "armor slot pickup blocked");
            sp.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            inv.setItem(20, new ItemStack(helmItem));
            sp.inventoryMenu.clicked(20, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, sp);
            h.assertTrue(sp.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && inv.getItem(20).getItem() == helmItem, "shift-click armor blocked");
            inv.setItem(4, new ItemStack(helmItem));
            inv.setSelectedSlot(4);
            inv.getItem(4).use(sp.level(), sp, InteractionHand.MAIN_HAND);
            h.assertTrue(sp.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && inv.getItem(4).getItem() == helmItem, "right-click armor blocked");
            inv.setItem(4, ItemStack.EMPTY);
            inv.setSelectedSlot(S);
            // 직접 빼기 → 주운 것은 빈 무기 칸에 안 들어감 · 다시 끼지 않음
            h.assertTrue(mmorpg.fabric.gear.Equipment.unequip(sp) && inv.getItem(S).isEmpty() && sp.entityTags().contains("mmorpg.weapon_off"), "unequip to the bag");
            for (int i = 0; i < S; i++) if (inv.getItem(i).isEmpty()) inv.setItem(i, new ItemStack(Items.DIRT));
            h.assertTrue(inv.getFreeSlot() != S, "free slot search skips the weapon slot " + inv.getFreeSlot());
            mmorpg.fabric.gear.Equipment.check(sp);
            h.assertTrue(inv.getItem(S).isEmpty(), "a weapon taken off by hand is not put back");
            // 무기가 아닌 것은 9번 칸에서 가방으로
            inv.setItem(S, new ItemStack(Items.STICK));
            mmorpg.fabric.gear.Equipment.check(sp);
            h.assertTrue(inv.getItem(S).isEmpty(), "a non-weapon in slot 9 goes to the bag " + inv.getItem(S));
            mmorpg.fabric.Mmorpg.LOG.info("[gear-test] OK equip slot: auto-equip · swap · unequipped weapon lack · spec stable · inventory slot 9 · armor locks · free slot · manual unequip");
        } finally {
            mmorpg.fabric.gear.Equipment.FORCE.remove(sp.getUUID());
            sp.getInventory().clearContent();
        }
        done(h, sp);
    }

    /** 열린 상자 창 (클라이언트 없이 — Forms.HEADLESS 가 적어 둔 것) */
    private static FormNet.ChestPayload chestOf(ServerPlayer sp) {
        return Forms.last(sp) instanceof FormNet.ChestPayload c ? c : null;
    }

    private static String slotName(FormNet.ChestPayload c, int i) {
        return c == null || i < 0 || i >= c.slots().size() || c.slots().get(i).empty() ? "" : mmorpg.fabric.BedrockText.plain(c.slots().get(i).name());
    }

    /** 가방에서 그 아이템을 모두 (칸 번호 차례) */
    private static java.util.List<ItemStack> all(ServerPlayer sp, net.minecraft.world.item.Item item) {
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        for (int i = 0; i < sp.getInventory().getContainerSize(); i++) if (sp.getInventory().getItem(i).getItem() == item) out.add(sp.getInventory().getItem(i));
        return out;
    }

    /**
     * 2026-12-23 운영자 장비 도구 (사용자 "장비들을 운영자가 원하는걸 꺼낼수 있게 해주고 부옵션도 마음대로 설정 가능한 명령어도 만들어줘" · "장비 꺼내는거는 명령어
     * 치면 ui로"): /장비꺼내기 창 (무기 · 갑옷 · 아티팩트 · 유물 — 부옵션 무작위 · 최대치 · 없음, 강화) · /부옵션 (추가 · 바꾸기 · 값만 · 지우기 · 비우기 · 최대 · 굴리기 ·
     * 갑옷 · 영어 이름).
     */
    @GameTest(maxTicks = 20)
    public void gearAdminTools(GameTestHelper h) {
        ServerPlayer sp = player(h);
        Forms.HEADLESS.add(sp.getUUID());
        net.minecraft.world.entity.player.Inventory inv = sp.getInventory();
        try {
            inv.clearContent();
            mmorpg.fabric.gear.GearAdmin.State st = mmorpg.fabric.gear.GearAdmin.state(sp);
            st.page = mmorpg.fabric.gear.GearAdmin.Page.HOME;
            st.subs = mmorpg.fabric.gear.GearAdmin.Subs.RANDOM;
            st.enh = 0;
            net.minecraft.commands.Commands commands = h.getLevel().getServer().getCommands();
            var op = sp.createCommandSourceStack().withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.OWNER);
            commands.performPrefixedCommand(op, "장비꺼내기");
            FormNet.ChestPayload home = chestOf(sp);
            h.assertTrue(home != null && home.slots().size() == 54, "gear box opens a 6-row chest " + (home == null ? "none" : home.slots().size()));
            h.assertTrue(slotName(home, mmorpg.fabric.gear.GearAdmin.HOME_WEAPONS).contains("무기") && slotName(home, mmorpg.fabric.gear.GearAdmin.HOME_ARMOR).contains("갑옷")
                    && slotName(home, mmorpg.fabric.gear.GearAdmin.HOME_RUNES).contains("룬") && slotName(home, mmorpg.fabric.gear.GearAdmin.HOME_ACCESSORIES).contains("장신구")
                    && slotName(home, mmorpg.fabric.gear.GearAdmin.HOME_RELICS).contains("아티팩트"), "home tiles");
            h.assertTrue(slotName(home, mmorpg.fabric.gear.GearAdmin.MODE).contains("무작위") && slotName(home, mmorpg.fabric.gear.GearAdmin.ENH).contains("+0")
                    && slotName(home, mmorpg.fabric.gear.GearAdmin.BACK).contains("닫기"), "button column " + slotName(home, mmorpg.fabric.gear.GearAdmin.MODE));
            // 무기: 컨셉 판 → 레바테인 → 검 60
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.HOME_WEAPONS, null);
            FormNet.ChestPayload weapons = chestOf(sp);
            java.util.Set<Integer> used = new java.util.HashSet<>();
            for (mmorpg.core.WeaponConcepts.Concept c : mmorpg.core.WeaponConcepts.all()) {
                int at = mmorpg.fabric.gear.GearAdmin.conceptSlot(c.key());
                h.assertTrue(at >= 0 && at % 9 < 8 && used.add(at) && slotName(weapons, at).contains(c.name()), "concept tile " + c.key() + " at " + at + " " + slotName(weapons, at));
            }
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.conceptSlot("laevateinn"), null);
            h.assertTrue(st.level == 60, "a concept opens at its highest level " + st.level);
            int cell = mmorpg.fabric.gear.GearAdmin.weaponSlot("laevateinn", "sword");
            h.assertTrue(cell >= 0 && slotName(chestOf(sp), cell).contains("Lv.60") && slotName(chestOf(sp), cell).contains("검"),
                    "laevateinn sword 60 cell " + cell + " " + slotName(chestOf(sp), cell));
            // 레벨 단추로 다른 레벨 (55)
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.levelTabSlot("laevateinn", 55), null);
            h.assertTrue(st.level == 55 && slotName(chestOf(sp), cell).contains("Lv.55"), "level tab → 55 " + slotName(chestOf(sp), cell));
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.levelTabSlot("laevateinn", 60), null);
            // 모든 컨셉: 레벨 단추 (위 줄) · 종류 칸 (셋째 줄부터) 이 내용 칸 (0 ~ 7 열 · 6줄) 안에 서로 다른 칸으로 (보통 10종 · 레바테인 · 미스틸테인 11종 · 푸른 강철 7레벨)
            for (mmorpg.core.WeaponConcepts.Concept c : mmorpg.core.WeaponConcepts.all()) {
                java.util.Set<Integer> cells = new java.util.HashSet<>();
                for (int lv : c.levels()) {
                    int at = mmorpg.fabric.gear.GearAdmin.levelTabSlot(c.key(), lv);
                    h.assertTrue(at >= 0 && at < 9 && at % 9 < 8 && cells.add(at), "level tab " + c.key() + " " + lv + " at " + at);
                }
                int kinds = 0;
                for (String t : mmorpg.core.WeaponConcepts.types(c)) {
                    if (RpgItems.byId(mmorpg.core.WeaponConcepts.id(t, c.key(), c.minLevel())) == null) continue;
                    kinds++;
                    int at = mmorpg.fabric.gear.GearAdmin.weaponSlot(c.key(), t);
                    h.assertTrue(at >= 18 && at < 54 && at % 9 < 8 && cells.add(at), "weapon cell " + c.key() + " " + t + " at " + at);
                }
                h.assertTrue(kinds >= 6, "weapon kinds " + c.key() + " " + kinds);
            }
            mmorpg.fabric.RpgWeaponItem lae = RpgItems.byId(mmorpg.core.WeaponConcepts.id("sword", "laevateinn", 60));
            int rolls = mmorpg.core.WeaponConcepts.subCount(lae.weapon().grade().id()); // 그 등급의 부옵션 수 (레바테인 = 영웅 셋)
            Forms.answer(sp, cell, null);
            h.assertTrue(Forms.pending(sp) && chestOf(sp) != null, "the box stays open after taking");
            java.util.List<ItemStack> got = all(sp, lae);
            h.assertTrue(got.size() == 1 && mmorpg.fabric.gear.WeaponData.subs(got.get(0)).size() == rolls && rolls == 3 && WeaponEnhance.of(got.get(0)) == 0,
                    "random: a hero weapon rolls three subs " + got);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.MODE, null); // 최대치
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.ENH, null); // +5
            h.assertTrue(slotName(chestOf(sp), mmorpg.fabric.gear.GearAdmin.MODE).contains("최대치") && slotName(chestOf(sp), mmorpg.fabric.gear.GearAdmin.ENH).contains("+5"),
                    "mode · enhance buttons");
            Forms.answer(sp, cell, null);
            got = all(sp, lae);
            ItemStack maxed = got.size() == 2 ? got.get(1) : ItemStack.EMPTY;
            boolean allMax = mmorpg.fabric.gear.WeaponData.subs(maxed).size() == rolls;
            for (ArmorGear.Sub s : mmorpg.fabric.gear.WeaponData.subs(maxed)) allMax &= s.value() == mmorpg.core.WeaponConcepts.subRange(s.kind(), 60)[1];
            h.assertTrue(allMax && WeaponEnhance.of(maxed) == 5, "max: three subs at the level max · +5 " + mmorpg.fabric.gear.WeaponData.subs(maxed));
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.MODE, null); // 없음
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.ENH, null); // +10
            Forms.answer(sp, cell, null);
            got = all(sp, lae);
            ItemStack bare = got.size() == 3 ? got.get(2) : ItemStack.EMPTY;
            h.assertTrue(mmorpg.fabric.gear.WeaponData.subsOrNull(bare) != null && mmorpg.fabric.gear.WeaponData.subs(bare).isEmpty() && WeaponEnhance.of(bare) == 10,
                    "none: rolled with no subs · +10");
            h.assertTrue(mmorpg.fabric.gear.WeaponData.subs(mmorpg.fabric.gear.WeaponData.fresh(bare.copy())).isEmpty(), "a weapon with no subs is not re-rolled later");
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.MODE, null); // 무작위
            for (int i = 0; i < 3; i++) Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.ENH, null); // +15 · +20 (2027-01-02 강화 제한 없음) → +0
            h.assertTrue(st.subs == mmorpg.fabric.gear.GearAdmin.Subs.RANDOM && st.enh == 0, "buttons cycle back");
            // 갑옷: 처음 → 섬 → 북쪽 섬 → 초월 세트 → 세트 전부
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.BACK, null);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.BACK, null);
            h.assertTrue(st.page == mmorpg.fabric.gear.GearAdmin.Page.HOME, "back twice → home " + st.page);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.HOME_ARMOR, null);
            for (ArmorGear.Island is : ArmorGear.islands()) {
                int at = mmorpg.fabric.gear.GearAdmin.islandSlot(is.key());
                h.assertTrue(at >= 0 && at % 9 < 8 && slotName(chestOf(sp), at).contains(is.name()), "island tile " + is.key() + " " + slotName(chestOf(sp), at));
            }
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.islandSlot("frost"), null);
            for (String g : ArmorGear.grades()) {
                for (String c : ArmorGear.sets("frost", g)) {
                    int at = mmorpg.fabric.gear.GearAdmin.setSlot("frost", c);
                    h.assertTrue(at >= 0 && at % 9 < 8 && slotName(chestOf(sp), at).contains(ArmorGear.setName("frost", c)), "set tile " + c + " " + slotName(chestOf(sp), at));
                }
            }
            String set = ArmorGear.sets("frost", "transcend").get(0);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.setSlot("frost", set), null);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.SET_ALL, null);
            int pieces = 0;
            for (String piece : ArmorGear.PIECES) {
                ArmorGear.Def d = ArmorGear.def("frost", set, piece);
                for (ItemStack it : all(sp, GearItems.armorItem(d))) {
                    ArmorData.Data data = ArmorData.of(it);
                    h.assertTrue("transcend".equals(data.grade()) && data.subs().size() == 4, "set piece " + piece + " " + data);
                    pieces++;
                }
            }
            h.assertTrue(pieces == 4, "whole set = four pieces " + pieces);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.pieceSlot("helmet"), null);
            h.assertTrue(all(sp, GearItems.armorItem(ArmorGear.def("frost", set, "helmet"))).size() == 2, "one piece");
            // 아티팩트 · 유물 (두 쪽)
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.BACK, null);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.BACK, null);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.BACK, null);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.HOME_ACCESSORIES, null);
            mmorpg.core.Artifacts.Art art = mmorpg.core.Artifacts.all().get(mmorpg.core.Artifacts.all().size() - 1);
            for (mmorpg.core.Artifacts.Art a : mmorpg.core.Artifacts.all()) {
                int at = mmorpg.fabric.gear.GearAdmin.accessorySlot(a.id());
                h.assertTrue(at >= 0 && at % 9 < 8 && !slotName(chestOf(sp), at).isEmpty(), "accessory cell " + a.id());
            }
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.accessorySlot(art.id()), null);
            h.assertTrue(all(sp, GearItems.byId(art.id())).size() == 1, "accessory taken " + art.id());
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.BACK, null);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.HOME_RELICS, null);
            java.util.List<mmorpg.core.Relics.Relic> relics = mmorpg.core.Relics.all();
            int onFirst = 0, onSecond = 0;
            for (mmorpg.core.Relics.Relic r : relics) {
                int a = mmorpg.fabric.gear.GearAdmin.relicSlot(r.id(), 0), b = mmorpg.fabric.gear.GearAdmin.relicSlot(r.id(), 1);
                h.assertTrue((a >= 0) != (b >= 0) && Math.max(a, b) % 9 < 8, "relic on one page " + r.id() + " " + a + " " + b);
                if (a >= 0) onFirst++;
                else onSecond++;
            }
            h.assertTrue(onFirst == relics.size() / 2 && onSecond == relics.size() - relics.size() / 2, "relic pages " + onFirst + " / " + onSecond);
            mmorpg.core.Relics.Relic last = relics.get(relics.size() - 1);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.PAGE, null);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.relicSlot(last.id(), 1), null);
            h.assertTrue(all(sp, GearItems.byId(last.id())).size() == 1, "relic taken from page two " + last.id());
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.BACK, null);
            // 룬 (위 줄 갈래 단추 — 등급 다섯 · 한정): 모든 룬이 제 갈래 하나에만, 갈래 안에서 서로 다른 칸
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.HOME_RUNES, null);
            h.assertTrue(st.page == mmorpg.fabric.gear.GearAdmin.Page.RUNES, "runes page " + st.page);
            java.util.List<String> tabs = new java.util.ArrayList<>(mmorpg.core.Runes.GRADE_ORDER);
            tabs.add(mmorpg.fabric.gear.GearAdmin.LIMITED_TAB);
            java.util.Set<Integer> tabCells = new java.util.HashSet<>();
            int runeCount = 0;
            String commonFamily = null, limitedFamily = null, limitedGrade = null;
            for (String tab : tabs) {
                int t = mmorpg.fabric.gear.GearAdmin.runeTabSlot(tab);
                h.assertTrue(t >= 0 && t < 9 && t % 9 < 8 && tabCells.add(t), "rune tab " + tab + " at " + t);
                java.util.Set<Integer> cells = new java.util.HashSet<>();
                for (String fam : mmorpg.core.Runes.ACTIVE_FAMILIES) {
                    if (mmorpg.core.Runes.hidden(fam)) continue;
                    for (String g : mmorpg.core.Runes.GRADE_ORDER) {
                        if (mmorpg.fabric.rune.RuneItems.stack(fam, g).isEmpty()) continue;
                        boolean lim = mmorpg.core.Runes.limited(fam);
                        boolean belongs = lim ? tab.equals(mmorpg.fabric.gear.GearAdmin.LIMITED_TAB) : tab.equals(g);
                        int at = mmorpg.fabric.gear.GearAdmin.runeSlot(tab, fam, g);
                        h.assertTrue(belongs == (at >= 0), "rune " + fam + " " + g + " in tab " + tab + " → " + at);
                        if (at < 0) continue;
                        h.assertTrue(at >= 18 && at < 54 && at % 9 < 8 && cells.add(at), "rune cell " + fam + " " + g + " at " + at);
                        runeCount++;
                        if (commonFamily == null && "common".equals(g) && !lim) commonFamily = fam;
                        if (lim) {
                            limitedFamily = fam;
                            limitedGrade = g;
                        }
                    }
                }
            }
            h.assertTrue(runeCount >= 40 && commonFamily != null && limitedFamily != null, "runes listed " + runeCount);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.runeTabSlot("common"), null);
            h.assertTrue("common".equals(st.runeTab) && slotName(chestOf(sp), mmorpg.fabric.gear.GearAdmin.runeSlot("common", commonFamily, "common")).contains("일반"),
                    "common tab " + st.runeTab);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.runeSlot("common", commonFamily, "common"), null);
            h.assertTrue(all(sp, mmorpg.fabric.rune.RuneItems.byId(mmorpg.core.Runes.runeId(commonFamily, "common"))).size() == 1, "rune taken " + commonFamily);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.runeTabSlot(mmorpg.fabric.gear.GearAdmin.LIMITED_TAB), null);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.runeSlot(mmorpg.fabric.gear.GearAdmin.LIMITED_TAB, limitedFamily, limitedGrade), null);
            h.assertTrue(all(sp, mmorpg.fabric.rune.RuneItems.byId(mmorpg.core.Runes.runeId(limitedFamily, limitedGrade))).size() == 1, "limited rune taken " + limitedFamily);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.BACK, null);
            Forms.answer(sp, mmorpg.fabric.gear.GearAdmin.BACK, null); // 처음 쪽의 닫기
            h.assertTrue(!Forms.pending(sp), "close button closes the box");

            // /부옵션: 손에 든 레바테인 검
            ItemStack sword = got.get(0);
            int at = -1;
            for (int i = 0; i < inv.getContainerSize() && at < 0; i++) if (inv.getItem(i) == sword) at = i;
            ItemStack held = inv.getItem(at).copy();
            inv.setItem(at, ItemStack.EMPTY);
            inv.setItem(0, held);
            inv.setSelectedSlot(0);
            commands.performPrefixedCommand(op, "부옵션 비우기");
            String lore = String.join("\n", Weapons.weaponTip(lae.weapon(), false, 0, mmorpg.fabric.gear.WeaponData.subsOrNull(inv.getItem(0))));
            h.assertTrue(mmorpg.fabric.gear.WeaponData.subs(inv.getItem(0)).isEmpty() && !lore.contains("부옵션") && !lore.contains("굴림"), "clear: no subs, no sub section\n" + lore);
            commands.performPrefixedCommand(op, "부옵션 추가 치명타피해 50");
            commands.performPrefixedCommand(op, "부옵션 추가 atk 12.34");
            h.assertTrue(mmorpg.fabric.gear.WeaponData.subs(inv.getItem(0)).equals(java.util.List.of(new ArmorGear.Sub("critDmg", 50), new ArmorGear.Sub("atk", 12.3))),
                    "add (Korean name · English key · 0.1 step) " + mmorpg.fabric.gear.WeaponData.subs(inv.getItem(0)));
            commands.performPrefixedCommand(op, "부옵션 바꾸기 1 보스피해 30");
            commands.performPrefixedCommand(op, "부옵션 바꾸기 2 7");
            h.assertTrue(mmorpg.fabric.gear.WeaponData.subs(inv.getItem(0)).equals(java.util.List.of(new ArmorGear.Sub("boss", 30), new ArmorGear.Sub("atk", 7))),
                    "set line · value only " + mmorpg.fabric.gear.WeaponData.subs(inv.getItem(0)));
            h.assertTrue(mmorpg.fabric.gear.WeaponData.totals(inv.getItem(0)).getOrDefault("boss", 0.0) == 30, "a sub that weapons never roll still counts");
            commands.performPrefixedCommand(op, "subopt remove 1");
            commands.performPrefixedCommand(op, "부옵션 바꾸기 5 7"); // 없는 줄: 그대로
            h.assertTrue(mmorpg.fabric.gear.WeaponData.subs(inv.getItem(0)).equals(java.util.List.of(new ArmorGear.Sub("atk", 7))), "remove (English) · missing line ignored");
            commands.performPrefixedCommand(op, "부옵션 최대");
            h.assertTrue(mmorpg.fabric.gear.WeaponData.subs(inv.getItem(0)).get(0).value() == mmorpg.core.WeaponConcepts.subRange("atk", 60)[1], "max");
            for (int i = 0; i < 8; i++) commands.performPrefixedCommand(op, "부옵션 추가 공격력 1");
            h.assertTrue(mmorpg.fabric.gear.WeaponData.subs(inv.getItem(0)).size() == mmorpg.fabric.gear.GearAdmin.MAX_LINES, "at most eight lines");
            commands.performPrefixedCommand(op, "부옵션 굴리기");
            h.assertTrue(mmorpg.fabric.gear.WeaponData.subs(inv.getItem(0)).size() == rolls, "reroll by the grade count");
            // 권한 없는 사람은 못 씀
            commands.performPrefixedCommand(sp.createCommandSourceStack().withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.ALL), "부옵션 비우기");
            commands.performPrefixedCommand(sp.createCommandSourceStack().withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.ALL), "장비꺼내기");
            h.assertTrue(mmorpg.fabric.gear.WeaponData.subs(inv.getItem(0)).size() == rolls && !Forms.pending(sp), "players without permission cannot use either command");
            // 갑옷 (손) — 비우면 부옵션 칸 없음 (fixed) · % 이름
            ItemStack chest = all(sp, GearItems.armorItem(ArmorGear.def("frost", set, "chest"))).get(0).copy();
            inv.setItem(0, chest);
            commands.performPrefixedCommand(op, "부옵션 비우기");
            ArmorData.Data cleared = ArmorData.of(inv.getItem(0));
            String armorLore = String.join("\n", ((RpgArmorItem) inv.getItem(0).getItem()).lore(inv.getItem(0)));
            h.assertTrue(cleared.fixed() && cleared.subs().isEmpty() && "transcend".equals(cleared.grade()) && !armorLore.contains("굴림") && !armorLore.contains("부옵션"),
                    "armor cleared: no sub section\n" + armorLore);
            commands.performPrefixedCommand(op, "부옵션 추가 체력% 5");
            commands.performPrefixedCommand(op, "부옵션 추가 쿨감 3");
            h.assertTrue(ArmorData.of(inv.getItem(0)).subs().equals(java.util.List.of(new ArmorGear.Sub("hpPct", 5), new ArmorGear.Sub("cdr", 3))),
                    "armor add (% name · alias) " + ArmorData.of(inv.getItem(0)).subs());
            // 장신구: 바뀌는 것 없음
            inv.setItem(0, new ItemStack(GearItems.byId(art.id())));
            h.assertTrue(commands.getDispatcher().execute("부옵션 비우기", op) == 0, "accessories have no subs");
            // 한국어 이름은 서로 다르고 부옵션 풀은 모두 이름이 있음
            Map<String, String> names = mmorpg.fabric.gear.GearAdmin.kindNames();
            for (String k : ArmorGear.subKinds()) h.assertTrue(names.containsValue(k) && names.get(k).equals(k), "kind name " + k);
            for (String k : mmorpg.core.WeaponConcepts.subKinds("wand")) h.assertTrue(names.containsValue(k), "weapon kind name " + k);
            h.assertTrue("critDmg".equals(names.get("치명타피해")) && "hpPct".equals(names.get("체력%")) && "hp".equals(names.get("체력")) && "cdr".equals(names.get("쿨감")),
                    "Korean names " + names.keySet());
            mmorpg.fabric.Mmorpg.LOG.info("[gear-test] OK gear box: home · " + mmorpg.core.WeaponConcepts.all().size() + " concepts · weapon grid · random / max / none · +5 / +10 · islands · sets · whole set · accessories · artifact pages · runes (grade tabs · limited) · close; subopt: clear · add · set · value · remove · max · 8 lines · reroll · armor fixed · names");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        } finally {
            Forms.HEADLESS.remove(sp.getUUID());
            inv.clearContent();
        }
        done(h, sp);
    }
}
