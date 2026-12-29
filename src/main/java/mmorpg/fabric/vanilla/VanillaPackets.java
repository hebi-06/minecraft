package mmorpg.fabric.vanilla;

import mmorpg.fabric.mixin.LivingEntityAccessor;
import mmorpg.fabric.mixin.UpdateAttributesInvoker;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 모드 없는 클라이언트 한 사람에게 가는 패킷을 그 사람 화면에 맞게 바꿈 (ServerCommonPacketListenerImpl.send — VanillaSendMixin):
 * <ul>
 * <li>체력: RPG 최대 체력 (수백) 그대로면 바닐라는 하트를 여러 줄로 그림 → 자기 체력 · 최대 체력을 하트 10칸 (20) 비율로 (체력 패킷 · 자기 엔티티의 체력 데이터 ·
 * 최대 체력 속성). 서버의 체력은 그대로 — 보이는 것만</li>
 * <li>2026-11-08 액션바 글자 → HUD 와 합침 (VanillaHud — 체력 막대 · 배지 + 알림 줄)</li>
 * <li>스킬 모드 핫바 (VanillaInput): 핫바 1 ~ 8 칸으로 가는 아이템을 그 모드의 스킬 그림으로 (칸 하나 · 가방 전체 — 전체도 보내기 전에 그 칸을 바꿈 ({@link #content}), 보낸 뒤 한
 * 번 더 덮음)</li>
 * <li>2026-12-18 1인칭 맨팔 (FpArms): 스킬 동작 동안 왼손 칸으로 가는 아이템을 팔 아이템으로 (칸 하나 · 가방 전체 — 전체는 보낸 뒤 다시 덮음)</li>
 * </ul>
 * 다른 사람에게 가는 같은 패킷 객체는 고치지 않음 (새 패킷을 만듦).
 */
public final class VanillaPackets {
    private VanillaPackets() {}

    /** 바닐라 하트 줄 하나 (10칸) 의 체력 */
    static final float HEARTS = 20F;
    /** 인벤토리 메뉴에서 핫바 첫 칸의 번호 */
    private static final int MENU_HOTBAR = 36;

    /** 보내기 전 (HEAD): 바꿀 것이면 새 패킷, 아니면 그대로 */
    public static Packet<?> rewrite(ServerPlayer sp, Packet<?> packet) {
        if (sp == null || packet == null) return packet;
        // 2026-12-19 싸움터의 밤 하늘 (BossSky — 이 사람에게 가는 시각 패킷만)
        if (packet instanceof net.minecraft.network.protocol.game.ClientboundSetTimePacket) return mmorpg.fabric.boss.BossSky.rewrite(sp, packet);
        // 묶음 (엔티티를 처음 볼 때 — 생김 · 데이터 · 장비가 한 묶음) 은 안의 패킷마다 (2026-11-08 꾸미기: 장비)
        if (packet instanceof ClientboundBundlePacket b) {
            List<Packet<? super ClientGamePacketListener>> out = new ArrayList<>();
            boolean changed = false;
            for (Packet<? super ClientGamePacketListener> sub : b.subPackets()) {
                Packet<?> r = rewrite(sp, sub);
                changed |= r != sub;
                @SuppressWarnings("unchecked")
                Packet<? super ClientGamePacketListener> cast = (Packet<? super ClientGamePacketListener>) r;
                out.add(cast);
            }
            return changed ? new ClientboundBundlePacket(out) : packet;
        }
        // 2026-11-08 HUD: 액션바 글자 (알림 · 상태 줄 · 바닐라) 는 HUD 와 합쳐서 (VanillaHud — HUD 를 그리지 않는 사람이면 그대로)
        if (packet instanceof ClientboundSystemChatPacket p && p.overlay()) {
            Packet<?> hud = VanillaHud.overlay(sp, p.content());
            if (hud != null) return hud;
        }
        if (packet instanceof ClientboundSetActionBarTextPacket p) {
            // 2026-12-19 연출 (Cutscene) 을 보는 동안: 액션바 = 연출의 아래 띠만
            ClientboundSetActionBarTextPacket cut = Cutscene.guardActionBar(sp, p);
            if (cut != null) return cut;
            Packet<?> hud = VanillaHud.overlay(sp, p.text());
            if (hud != null) return hud;
        }
        // 2026-12-24 경험치 줄 (VanillaHud.expLine — 사용자 "바닐라 레벨 창 말고 인벤토리 아래에 줄로"): 바닐라 초록 레벨 숫자가 안 나오게 레벨 0 으로
        // (서버의 레벨 · 경험치는 그대로 — 화면 맨 아래 줄 · 레벨 배지가 보여 줌)
        if (packet instanceof net.minecraft.network.protocol.game.ClientboundSetExperiencePacket && VanillaClients.isVanilla(sp)) {
            return new net.minecraft.network.protocol.game.ClientboundSetExperiencePacket(0F, 0, 0);
        }
        // 2026-11-08 꾸미기: 다른 사람 · 마네킹의 장비 그림을 그 엔티티의 장식 모습으로 (VanillaCosmetics)
        if (packet instanceof ClientboundSetEquipmentPacket p) return VanillaCosmetics.equipment(sp, p);
        if (packet instanceof ClientboundSetHealthPacket p) {
            if (!VanillaClients.isVanilla(sp)) return packet;
            return new ClientboundSetHealthPacket(scale(sp, p.getHealth()), p.getFood(), p.getSaturation());
        }
        if (packet instanceof ClientboundSetEntityDataPacket p) {
            boolean self = p.id() == sp.getId();
            if (!self && !VanillaRig.any()) return packet;
            List<SynchedEntityData.DataValue<?>> list = p.packedItems();
            List<SynchedEntityData.DataValue<?>> out = null;
            // 2026-11-13 뼈 몸 (VanillaRig — 싸우는 동안 모션): 모드 없는 다른 사람 (내 모션 보기면 나도) 에게는 진짜 몸을 투명으로 (공유 상태 0번의 투명 칸)
            if (VanillaRig.any()) {
                net.minecraft.world.entity.Entity e = self ? sp : sp.level().getEntity(p.id());
                if (e != null && VanillaRig.hidesBodyFor(e, sp)) {
                    for (int i = 0; i < list.size(); i++) {
                        SynchedEntityData.DataValue<?> v = list.get(i);
                        if (v.id() == 0 && v.value() instanceof Byte b) {
                            out = new ArrayList<>(list);
                            out.set(i, new SynchedEntityData.DataValue<>(0, EntityDataSerializers.BYTE, (byte) (b | 0x20)));
                            break;
                        }
                    }
                }
            }
            if (self && VanillaClients.isVanilla(sp)) {
                int healthId = LivingEntityAccessor.mmorpg$healthId().id();
                List<SynchedEntityData.DataValue<?>> cur = out != null ? out : list;
                for (int i = 0; i < cur.size(); i++) {
                    SynchedEntityData.DataValue<?> v = cur.get(i);
                    if (v.id() == healthId && v.value() instanceof Float f) {
                        if (out == null) out = new ArrayList<>(list);
                        out.set(i, new SynchedEntityData.DataValue<>(healthId, EntityDataSerializers.FLOAT, scale(sp, f)));
                        break;
                    }
                }
            }
            return out == null ? packet : new ClientboundSetEntityDataPacket(p.id(), out);
        }
        if (packet instanceof ClientboundUpdateAttributesPacket p) {
            if (p.getEntityId() != sp.getId() || !VanillaClients.isVanilla(sp)) return packet;
            List<ClientboundUpdateAttributesPacket.AttributeSnapshot> list = p.getValues();
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).attribute().value() != Attributes.MAX_HEALTH.value()) continue;
                List<ClientboundUpdateAttributesPacket.AttributeSnapshot> out = new ArrayList<>(list);
                out.set(i, new ClientboundUpdateAttributesPacket.AttributeSnapshot(Attributes.MAX_HEALTH, HEARTS, List.of()));
                return UpdateAttributesInvoker.mmorpg$create(p.getEntityId(), out);
            }
            return packet;
        }
        if (packet instanceof ClientboundContainerSetContentPacket p) return content(sp, p);
        // 2026-12-19 연출 (Cutscene): 보는 동안 핫바 · 왼손 칸은 빈 그림 (1인칭 손이 화면 구석에 그려지지 않게)
        Packet<?> cutHand = Cutscene.guardHands(sp, packet);
        if (cutHand != null) return cutHand;
        // 2026-12-18 1인칭 맨팔 (FpArms): 팔이 보이는 동안 왼손 칸으로 가는 아이템은 팔 아이템으로
        Packet<?> arm = FpArms.rewrite(sp, packet);
        if (arm != null) return arm;
        if (packet instanceof ClientboundContainerSetSlotPacket p) {
            int i = p.getSlot() - MENU_HOTBAR;
            if (p.getContainerId() != 0 || i < 0 || i >= VanillaInput.HOTBAR) return VanillaCosmetics.markSlot(sp, packet); // 2026-12-27 스킨은 장착한 무기에만
            ItemStack fake = VanillaInput.fake(sp, i);
            return fake == null ? VanillaCosmetics.markSlot(sp, packet) : new ClientboundContainerSetSlotPacket(p.getContainerId(), p.getStateId(), p.getSlot(), fake);
        }
        if (packet instanceof ClientboundSetPlayerInventoryPacket p) {
            if (p.slot() < 0 || p.slot() >= VanillaInput.HOTBAR) return packet;
            ItemStack fake = VanillaInput.fake(sp, p.slot());
            return fake == null ? VanillaCosmetics.markSlot(sp, packet) : new ClientboundSetPlayerInventoryPacket(p.slot(), fake);
        }
        return packet;
    }

    /**
     * 2026-12-29 가방 · 창 전체: 칸 하나씩 보낼 때와 같은 그림을 처음부터 넣음 (장착한 무기의 스킨 표 · 스킬 모드 핫바 · 맨팔 · 연출의 손 가림). 전에는 전체를 보낸 뒤 그 칸만 다시
     * 덮어서, 두 패킷이 클라이언트의 두 장에 나뉘어 닿으면 한 장 동안 원래 무기가 번쩍였음 (스탯이 바뀔 때마다 가방 전체를 다시 보냄 — RuneSystem.tipTick)
     */
    private static Packet<?> content(ServerPlayer sp, ClientboundContainerSetContentPacket p) {
        List<ItemStack> items = p.items();
        List<ItemStack> out = null;
        if (p.containerId() == 0) {
            for (int i = MENU_HOTBAR; i < Math.min(items.size(), MENU_HOTBAR + VanillaInput.HOTBAR + 1); i++) { // 핫바 아홉 칸 + 왼손
                ClientboundContainerSetSlotPacket one = new ClientboundContainerSetSlotPacket(0, p.stateId(), i, items.get(i));
                if (!(rewrite(sp, one) instanceof ClientboundContainerSetSlotPacket q) || q == one) continue;
                if (out == null) out = new ArrayList<>(items);
                out.set(i, q.getItem());
            }
        } else {
            int i = VanillaCosmetics.equippedIn(sp, items);
            if (i >= 0) {
                out = new ArrayList<>(items);
                out.set(i, VanillaCosmetics.markEquipped(items.get(i)));
            }
        }
        return out == null ? p : new ClientboundContainerSetContentPacket(p.containerId(), p.stateId(), out, p.carriedItem());
    }

    /** 보낸 뒤 (TAIL): 가방 전체 내용이 갔으면 스킬 모드 핫바 그림을 다시 덮음 (인벤토리 메뉴일 때만 — 상자 등 창이 열리면 VanillaInput 이 일반으로) */
    public static void after(ServerPlayer sp, Packet<?> packet) {
        if (!(packet instanceof ClientboundContainerSetContentPacket) || sp == null) return;
        FpArms.after(sp, packet); // 2026-12-18 1인칭 맨팔: 가방 전체가 갔으면 왼손 칸의 팔 아이템을 다시 덮음
        Cutscene.afterHands(sp, packet); // 2026-12-19 연출: 손 칸을 다시 가림
        if (VanillaInput.mode(sp) == VanillaInput.Mode.NORMAL || sp.containerMenu != sp.inventoryMenu) return;
        VanillaInput.sendHotbar(sp);
    }

    /** 체력 → 하트 10칸 비율 (살아 있으면 반 칸 이상) */
    static float scale(ServerPlayer sp, float health) {
        if (health <= 0) return health;
        float max = sp.getMaxHealth();
        if (max <= 0) return health;
        return Math.max(0.5F, Math.min(HEARTS, health / max * HEARTS));
    }
}
