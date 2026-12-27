package mmorpg.fabric.vanilla;

import eu.pb4.polymer.common.api.PolymerCommonUtils;
import eu.pb4.polymer.core.api.item.PolymerItem;
import eu.pb4.polymer.core.api.item.PolymerItemUtils;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.RpgWeaponItem;
import mmorpg.fabric.gear.RpgArmorItem;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.UseCooldown;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;

import java.util.List;
import java.util.Optional;

/**
 * RPG 아이템 (무기 · 갑옷 · 장신구 · 유물 · 재료 · 룬 · 뽑기권 · 동전 · 소환 알 · 제단 · 탈것 · 스탯 책 — 등록한 것 모두) 의 바닐라 대체.
 *
 * <p>모드 없는 클라이언트: 종이 + 우리 아이템 모델 (item_model = rpg:&lt;아이템&gt; — 리소스 팩의 assets/rpg/items 그대로, 3D 무기 모델 포함)
 * + 이름 · 설명 (서버가 만든 글자 — Polymer 가 getName · appendHoverText 를 서버에서 불러 이름 · lore 로) + 쌓기 · 장착 칸 (그대로 복사).
 * 누르고 있는 무기 (초월 스킬 — getUseDuration) 는 바닐라 클라이언트도 "쓰는 중" 이 되도록 consumable (끝나지 않는 시간 · 소리 없음).
 * 갑옷: 사람 (플레이어 · 마네킹) 이 입은 갑옷은 그리지 않음 (2026-11-08 사용자 "갑옷 아예 빼버려 안보이게를 기본으로 하자 보이게 하지 마" ·
 * "갑옷 효과만 들어가게" — VanillaCosmetics, 2026-11-11 갑옷 스킨도 뺌). 갑옷 거치대 · 몹이 든 것은 계열마다 바닐라 갑옷 그림 (힘 철 · 민첩 사슬 ·
 * 체력 네더라이트 · 힘체력 다이아 · 마력 금).
 *
 * <p>모드 클라이언트: 그대로 (아이템 · 구성 요소 · 태그).
 */
final class VanillaItems {
    private VanillaItems() {}

    /** 누르고 있는 무기: 바닐라 클라이언트가 놓을 때까지 "쓰는 중" (999999초 — 서버가 놓음 · 끝을 정함) */
    private static final Consumable HOLD = new Consumable(999999f, ItemUseAnimation.NONE, Holder.direct(SoundEvents.EMPTY), false, List.of());

    static void init() {
        int n = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            if (!VanillaSupport.ours(BuiltInRegistries.ITEM.getKey(item))) continue;
            PolymerItem.registerOverlay(item, OVERLAY);
            n++;
        }
        Mmorpg.LOG.info("[vanilla] items {}", n);
    }

    private static final PolymerItem OVERLAY = new PolymerItem() {
        @Override
        public Item getPolymerItem(ItemStack stack, PacketContext ctx) {
            return Items.PAPER;
        }

        @Override
        public ItemStack getPolymerItemStack(ItemStack stack, TooltipFlag flag, PacketContext ctx, HolderLookup.Provider lookup) {
            if (VanillaClients.isModded(ctx)) return stack;
            // 2026-12-04 갑옷 설명의 단계 값: 받는 사람이 입은 같은 능력 부위 수만 밝게 (RpgArmorItem.seenBy — 바뀌면 ArmorSystem 이 가방을 다시 보냄)
            if (stack.getItem() instanceof RpgArmorItem) return RpgArmorItem.seenBy(receiver(ctx), () -> PolymerItemUtils.createItemStack(stack, flag, ctx, lookup));
            // 2026-12-22 룬 설명의 총 피해 숫자: 받는 사람의 스탯으로 (서버가 설명을 만듦 — 예전에는 "위력×N")
            if (stack.getItem() instanceof mmorpg.fabric.rune.RuneItem) return mmorpg.fabric.rune.RuneItem.seenBy(receiver(ctx), () -> PolymerItemUtils.createItemStack(stack, flag, ctx, lookup));
            return PolymerItemUtils.createItemStack(stack, flag, ctx, lookup);
        }

        @Override
        public void modifyBasePolymerItemStack(ItemStack out, ItemStack stack, PacketContext ctx, HolderLookup.Provider lookup) {
            Item item = stack.getItem();
            if (item instanceof RpgWeaponItem w && w.getUseDuration(stack, null) > 0) out.set(DataComponents.CONSUMABLE, HOLD);
            // 2026-12-27 요리 (leisure — 먹는 음식): 바닐라 클라이언트도 먹는 동작 · 소리 (먹기 끝은 서버가 정함 — 버프)
            if (item instanceof mmorpg.fabric.leisure.LeisureItem) {
                var cons = stack.get(DataComponents.CONSUMABLE);
                if (cons != null) out.set(DataComponents.CONSUMABLE, cons);
                var food = stack.get(DataComponents.FOOD);
                if (food != null) out.set(DataComponents.FOOD, food);
                Boolean glint = stack.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
                if (glint != null) out.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, glint);
            }
            // 쿨타임 묶음을 진짜 아이템의 것으로 (종이 묶음이 아니라 — 서버의 룬 · 무기 쿨타임 덮개가 이 아이템에 그려지게, 모드 클라이언트와 같음)
            UseCooldown real = stack.get(DataComponents.USE_COOLDOWN);
            out.set(DataComponents.USE_COOLDOWN, new UseCooldown(real != null ? real.seconds() : 0.01F,
                    Optional.of(real != null ? real.cooldownGroup().orElse(BuiltInRegistries.ITEM.getKey(item)) : BuiltInRegistries.ITEM.getKey(item))));
            if (item instanceof RpgArmorItem) {
                // 2026-12-04 갑옷 개편: 입은 모습 없음 (equippable 그림 없음 — 사람은 VanillaCosmetics 도 숨김) · 등급 그림 글자 (custom_model_data 글자 1번 — ArmorData) 를 그대로
                CustomModelData cmd = stack.get(DataComponents.CUSTOM_MODEL_DATA);
                if (cmd != null) out.set(DataComponents.CUSTOM_MODEL_DATA, cmd);
                Boolean glint = stack.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
                if (glint != null) out.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, glint);
            }
            // 2026-11-08 꾸미기: 무기 스킨 (손) · 갑옷 숨기기 · 스킨 · 머리 장식 (받는 사람의 모습 — 다른 사람의 장비는 그 사람의 모습)
            VanillaCosmetics.convert(out, stack, ctx, lookup);
        }

        @Override
        public Item getPolymerReplacement(Item item, PacketContext ctx) {
            return VanillaClients.isModded(ctx) ? item : Items.PAPER;
        }

        @Override
        public boolean canSyncRawToClient(PacketContext ctx) {
            return VanillaClients.isModded(ctx);
        }
    };

    /** 이 패킷을 받는 사람 (모르면 null) */
    private static net.minecraft.server.level.ServerPlayer receiver(PacketContext ctx) {
        if (ctx == null) return null;
        try {
            return PolymerCommonUtils.getPlayer(ctx);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * 계열 (str · dex · vit · strvit · int) → 입은 갑옷 그림: 직접 그린 장비 그림 rpg:armor_&lt;계열&gt; (tools/armor_layers.py — assets/rpg/equipment).
     * 2026-11-16 바닐라 갑옷 (철 · 사슬 · 다이아 · 금 · 네더라이트) 그림을 뺌 — 사용자 "바닐라 아이템은 다 빼버려 다 빼고 너가 직접 그려서 다른 걸로 넣어"
     */
    static Equippable armorLook(String type, Equippable eq) {
        String t = switch (type) {
            case "dex", "vit", "strvit", "int" -> type;
            default -> "str";
        };
        ResourceKey<EquipmentAsset> key = ResourceKey.create(EquipmentAssets.ROOT_ID, Mmorpg.rpg("armor_" + t));
        return Equippable.builder(eq.slot()).setEquipSound(eq.equipSound()).setAsset(key).build();
    }
}
