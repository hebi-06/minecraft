package mmorpg.fabric.gear;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.core.Weapon;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.RpgWeaponItem;
import mmorpg.fabric.skill.SkillFx;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-12-23 장비 칸 (사용자 "무기도 방어구처럼 장착하는 형식으로 하고 싶음 쉬프트 f에서 장비 칸을 만들고 거기서에서만 방어구랑 무기 등을 착용할 수 있게" · 카드 답
 * "마지막 칸에 고정" · "장비 칸에서만"). 모드 없는 클라이언트 (메뉴 Shift + F 가 있는 쪽) · RPG 모드 (생존 · 모험) 에만 — 모드 클라이언트 · 창작은 예전 그대로.
 * <ul>
 * <li><b>무기 칸 = 핫바 마지막 칸 (9번 — {@link #SLOT})</b>: 메뉴 장비 쪽에서 가방의 무기를 누르면 그 무기가 9번 칸으로 (있던 무기는 그 가방 칸으로) · 9번 칸을 듦.
 * 9번 칸은 가방 화면 · 상자 창에서 옮기거나 바꿀 수 없음 ({@code EquipSlotMixin} · {@code EquipClickMixin}) · 주운 것이 9번 칸에 들어가지 않음
 * ({@code EquipFreeSlotMixin}).</li>
 * <li><b>장착한 무기만 씀</b>: 다른 칸에 든 무기는 피해 · 스킬 없음 ({@link RpgCombat#lackOf} — "장착하지 않은 무기" 알림). 총 스펙 · 전투력 · 무기 옵션 (주옵션 ·
 * 부옵션) 은 손에 든 것과 상관없이 장착한 무기로 ({@link #weaponStack}) — 예전에는 든 것으로 셈해 다른 칸을 들면 전투력이 1만씩 튀었음
 * (사용자 "그냥 무기 들면 갑자기 공격력이 1만씩 튀는데").</li>
 * <li><b>갑옷도 장비 쪽에서만</b>: 가방 화면 (E) 의 갑옷 칸에 놓기 · 빼기 · Shift 누름 · 우클릭으로 입기를 막음.</li>
 * <li>무기 칸이 비어 있으면 (메뉴에서 직접 뺀 게 아니면) 가진 무기 하나를 1초 안에 끼움 — 처음 받은 무기 · 이 판으로 바뀐 사람. 무기가 아닌 것이 9번 칸에 있으면
 * 가방으로.</li>
 * </ul>
 */
public final class Equipment {
    private Equipment() {}

    /** 무기 칸 (핫바 9번 — 가방 번호 8) */
    public static final int SLOT = 8;
    /** 장착하지 않은 무기를 들고 칠 때 */
    public static final String WARN = "§c장착하지 않은 무기 §7— Shift + F → 장비에서 장착 (핫바 9번 칸)";
    /** 메뉴에서 무기를 직접 뺌 (자동으로 끼지 않음 — 엔티티 태그, 저장됨) */
    static final String OFF_TAG = "mmorpg.weapon_off";
    /** 처음 안내를 본 사람 */
    static final String GUIDE_TAG = "mmorpg.equip_guide";
    /** 시험: 모드 클라이언트 (게임 시험의 가짜 플레이어) 에게도 장비 칸 규칙 */
    public static final Set<UUID> FORCE = ConcurrentHashMap.newKeySet();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Equipment::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> FORCE.remove(handler.player.getUUID()));
    }

    /** 장비 칸 규칙을 받는 사람: 모드 없는 클라이언트 (또는 시험) · 생존 · 모험 */
    public static boolean locked(ServerPlayer sp) {
        if (sp == null || !RpgHealth.isRpgMode(sp)) return false;
        return FORCE.contains(sp.getUUID()) || mmorpg.fabric.vanilla.VanillaClients.isVanilla(sp);
    }

    /** 장착한 무기 칸의 아이템 (규칙을 받지 않으면 손에 든 것 — 예전 그대로) */
    public static ItemStack weaponStack(ServerPlayer sp) {
        return locked(sp) ? sp.getInventory().getItem(SLOT) : sp.getMainHandItem();
    }

    /** 손에 든 것이 장착한 무기 칸인지 (규칙을 받지 않으면 늘 true) */
    public static boolean holdingEquipped(ServerPlayer sp) {
        return !locked(sp) || sp.getInventory().getSelectedSlot() == SLOT;
    }

    /** "장착한" / "든" (총 스펙 · 스탯 창의 글) */
    public static String word(ServerPlayer sp) {
        return locked(sp) ? "장착한" : "든";
    }

    // ------------------------------------------------------------ 잠금 (mixin 이 부름)

    /** 플레이어 가방 칸 index 가 잠긴 무기 칸인지 (서버의 플레이어 가방만) */
    public static boolean lockedSlot(Container c, int index) {
        return index == SLOT && c instanceof Inventory inv && inv.player instanceof ServerPlayer sp && locked(sp);
    }

    /** 갑옷 칸 (가방 화면의 투구 ~ 신발) 이 잠겼는지 */
    public static boolean lockedArmor(Container c) {
        return c instanceof Inventory inv && inv.player instanceof ServerPlayer sp && locked(sp);
    }

    /**
     * 칸 하나를 묻는 것 (EquipSlotMixin) 으로 못 막는 누름 (EquipClickMixin — 서버가 창의 누름을 처리하기 전): 숫자 키 9 로 무기 칸과 바꾸기, 가방 화면 (E) 의
     * 갑옷 칸 누름 · 끌기, 가방 화면에서 갑옷을 Shift 로 누르기. 막으면 true (바닐라가 그 창을 다시 보냄)
     */
    public static boolean blocksClick(net.minecraft.world.inventory.AbstractContainerMenu menu, ServerPlayer sp, int slotId, int button,
            net.minecraft.world.inventory.ContainerInput input) {
        if (!locked(sp)) return false;
        if (input == net.minecraft.world.inventory.ContainerInput.SWAP && button == SLOT) {
            Notify.notify(sp, "§7핫바 9번 칸은 §f무기 칸§7 — 무기는 §fShift + F → 장비§7에서 바꿉니다", 40);
            return true;
        }
        if (!(menu instanceof net.minecraft.world.inventory.InventoryMenu)) return false;
        boolean armorSlot = slotId >= net.minecraft.world.inventory.InventoryMenu.ARMOR_SLOT_START && slotId < net.minecraft.world.inventory.InventoryMenu.ARMOR_SLOT_END;
        boolean armorShift = false;
        if (input == net.minecraft.world.inventory.ContainerInput.QUICK_MOVE && slotId >= 0 && slotId < menu.slots.size()) {
            net.minecraft.world.item.equipment.Equippable eq = menu.slots.get(slotId).getItem().get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
            armorShift = eq != null && eq.slot().getType() == net.minecraft.world.entity.EquipmentSlot.Type.HUMANOID_ARMOR;
        }
        if (!armorSlot && !armorShift) return false;
        Notify.notify(sp, "§7갑옷은 §fShift + F → 장비§7에서 입고 벗습니다", 40);
        return true;
    }

    /** 잠긴 칸을 건드린 클릭을 막은 뒤: 클라이언트가 미리 바꾼 가방을 되돌림 */
    public static void resync(ServerPlayer sp) {
        if (sp == null || sp.connection == null) return;
        sp.containerMenu.sendAllDataToRemote();
        if (sp.containerMenu != sp.inventoryMenu) sp.inventoryMenu.sendAllDataToRemote();
    }

    /** 갑옷 우클릭 · 가방 화면에서 막힘 */
    public static void armorHint(ServerPlayer sp) {
        Notify.notify(sp, "§7갑옷은 §fShift + F → 장비§7에서 입고 벗습니다", 40);
        resync(sp);
    }

    // ------------------------------------------------------------ 끼기 · 빼기 (메뉴 장비 쪽)

    /** 가방 칸 from 의 무기를 낌 (있던 무기는 그 칸으로) · 9번 칸을 듦. 끼었으면 true */
    public static boolean equip(ServerPlayer sp, int from) {
        Inventory inv = sp.getInventory();
        if (from < 0 || from >= Inventory.INVENTORY_SIZE || from == SLOT) return false;
        ItemStack it = inv.getItem(from);
        Weapon w = RpgCombat.weaponOf(it);
        if (w == null) return false;
        // 2026-12-23 직업 무기만 (전직 전은 모든 무기)
        if (RpgHealth.isRpgMode(sp) && !mmorpg.fabric.job.JobSystem.weaponAllowed(sp, w)) {
            fail(sp, mmorpg.fabric.job.JobSystem.wrongWeaponText(sp));
            return false;
        }
        if (RpgHealth.isRpgMode(sp) && !RpgCombat.levelLackOf(sp, w).isEmpty()) {
            fail(sp, RpgCombat.levelReqText(sp, w));
            return false;
        }
        ItemStack cur = inv.getItem(SLOT).copy();
        inv.setItem(SLOT, it.copy());
        inv.setItem(from, cur);
        inv.setChanged();
        sp.removeTag(OFF_TAG);
        hold(sp);
        SkillFx.playFor(sp, "item.armor.equip_iron", 1.15, 0.9);
        SkillFx.playFor(sp, "block.anvil.place", 1.8, 0.25);
        return true;
    }

    /** 무기 칸을 비움 (가방 빈 칸으로 — 없으면 그대로). 뺐으면 true */
    public static boolean unequip(ServerPlayer sp) {
        Inventory inv = sp.getInventory();
        ItemStack cur = inv.getItem(SLOT);
        if (cur.isEmpty()) return false;
        int to = freeBag(inv);
        if (to < 0) {
            fail(sp, "§c가방에 빈 칸이 없습니다 §7(한 칸 비우고 다시)");
            return false;
        }
        inv.setItem(to, cur.copy());
        inv.setItem(SLOT, ItemStack.EMPTY);
        inv.setChanged();
        sp.addTag(OFF_TAG);
        SkillFx.playFor(sp, "item.armor.equip_generic", 0.8, 0.7);
        return true;
    }

    /** 9번 칸을 듦 (클라이언트에도) */
    static void hold(ServerPlayer sp) {
        sp.getInventory().setSelectedSlot(SLOT);
        if (sp.connection != null) sp.connection.send(new ClientboundSetHeldSlotPacket(SLOT));
    }

    /** 무기 칸 말고 빈 가방 칸 (가방 9 ~ 35 먼저, 그다음 핫바 1 ~ 8) — 없으면 −1 */
    static int freeBag(Inventory inv) {
        for (int i = Inventory.SELECTION_SIZE; i < Inventory.INVENTORY_SIZE; i++) if (inv.getItem(i).isEmpty()) return i;
        for (int i = 0; i < Inventory.SELECTION_SIZE; i++) if (i != SLOT && inv.getItem(i).isEmpty()) return i;
        return -1;
    }

    private static void fail(ServerPlayer sp, String text) {
        Notify.notify(sp, text, 40);
        SkillFx.playFor(sp, "block.note_block.bass", 0.7, 0.8);
    }

    // ------------------------------------------------------------ 1초마다

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 3) return;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            try {
                check(sp);
            } catch (RuntimeException e) {
                mmorpg.fabric.Mmorpg.LOG.warn("[equip] {}", e.toString());
            }
        }
    }

    /** 무기 칸 정리: 무기가 아닌 것은 가방으로 · 비었으면 (직접 뺀 게 아니면) 가진 무기 하나를 낌 · 처음 한 번 안내 */
    public static void check(ServerPlayer sp) {
        if (!locked(sp) || sp.isRemoved() || sp.isDeadOrDying() || mmorpg.fabric.vanilla.VanillaInput.mode(sp) != mmorpg.fabric.vanilla.VanillaInput.Mode.NORMAL)
            return;
        Inventory inv = sp.getInventory();
        ItemStack cur = inv.getItem(SLOT);
        if (!cur.isEmpty() && !(cur.getItem() instanceof RpgWeaponItem)) {
            int to = freeBag(inv);
            if (to >= 0) {
                inv.setItem(to, cur.copy());
                inv.setItem(SLOT, ItemStack.EMPTY);
                inv.setChanged();
                Notify.notify(sp, "§7핫바 9번 칸은 §f무기 칸§7이라 가방으로 옮겼습니다", 60);
                cur = ItemStack.EMPTY;
            }
        }
        if (cur.isEmpty() && !sp.entityTags().contains(OFF_TAG)) {
            int from = firstWeapon(sp, inv);
            if (from >= 0) {
                ItemStack w = inv.getItem(from).copy();
                boolean wasHeld = inv.getSelectedSlot() == from;
                inv.setItem(SLOT, w);
                inv.setItem(from, ItemStack.EMPTY);
                inv.setChanged();
                if (wasHeld) hold(sp); // 들고 있던 무기면 9번 칸을 들어 그대로 손에
                sp.sendSystemMessage(Component.literal(mmorpg.fabric.BedrockText.toJava("§6[장비] §f" + w.getHoverName().getString()
                        + "§7을(를) 장착했습니다 — §f핫바 9번 칸 §8(바꾸기: Shift + F → 장비)")));
                SkillFx.playFor(sp, "item.armor.equip_iron", 1.15, 0.8);
            }
        }
        if (!sp.entityTags().contains(GUIDE_TAG)) {
            sp.addTag(GUIDE_TAG);
            sp.sendSystemMessage(Component.literal(mmorpg.fabric.BedrockText.toJava("§6[장비] §f무기 · 갑옷은 이제 §eShift + F → 장비§f에서만 낍니다. "
                    + "§7장착한 무기는 핫바 §f9번 칸§7에 고정되고, 다른 칸에 든 무기로는 싸울 수 없습니다.")));
        }
    }

    /** 끼울 무기: 직업 무기 중 (2026-12-23) 쓸 수 있는 것 (레벨) 먼저 — 핫바 1 ~ 8, 그다음 가방 */
    static int firstWeapon(ServerPlayer sp, Inventory inv) {
        int any = -1;
        for (int pass = 0; pass < 2; pass++) {
            int from = pass == 0 ? 0 : Inventory.SELECTION_SIZE;
            int to = pass == 0 ? Inventory.SELECTION_SIZE : Inventory.INVENTORY_SIZE;
            for (int i = from; i < to; i++) {
                if (i == SLOT) continue;
                Weapon w = RpgCombat.weaponOf(inv.getItem(i));
                if (w == null || !mmorpg.fabric.job.JobSystem.weaponAllowed(sp, w)) continue;
                if (RpgCombat.levelLackOf(sp, w).isEmpty()) return i;
                if (any < 0) any = i;
            }
        }
        return any;
    }
}
