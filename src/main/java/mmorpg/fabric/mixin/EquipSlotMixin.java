package mmorpg.fabric.mixin;

import mmorpg.fabric.gear.Equipment;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 2026-12-23 장비 칸 (gear.Equipment — 모드 없는 클라이언트 · 생존): 플레이어 가방의 무기 칸 (핫바 9번) 은 가방 화면 · 상자 창에서 놓거나 집을 수 없음 —
 * 놓기 · 집기 · Shift 누름 · 끌어 놓기 · 버리기가 모두 이 둘을 묻는다 (서버가 막으면 클라이언트의 미리 바꾼 칸은 다시 보냄). 무기는 메뉴 장비 쪽에서만 바꿈.
 */
@Mixin(Slot.class)
public abstract class EquipSlotMixin {
    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void mmorpg$lockPlace(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        Slot self = (Slot) (Object) this;
        if (Equipment.lockedSlot(self.container, self.getContainerSlot())) cir.setReturnValue(false);
    }

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void mmorpg$lockPickup(Player player, CallbackInfoReturnable<Boolean> cir) {
        Slot self = (Slot) (Object) this;
        if (Equipment.lockedSlot(self.container, self.getContainerSlot())) cir.setReturnValue(false);
    }
}
