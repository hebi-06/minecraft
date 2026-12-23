package mmorpg.fabric.mixin;

import mmorpg.fabric.gear.Equipment;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 2026-12-23 장비 칸 (gear.Equipment — 모드 없는 클라이언트 · 생존): 주운 것 · 받은 것이 빈 무기 칸 (핫바 9번) 에 들어가지 않게 — 빈 칸 찾기에서 9번을 뺌.
 */
@Mixin(Inventory.class)
public abstract class EquipFreeSlotMixin {
    @Inject(method = "getFreeSlot", at = @At("HEAD"), cancellable = true)
    private void mmorpg$skipWeaponSlot(CallbackInfoReturnable<Integer> cir) {
        Inventory self = (Inventory) (Object) this;
        if (!(self.player instanceof ServerPlayer sp) || !Equipment.locked(sp)) return;
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            if (i != Equipment.SLOT && self.getItem(i).isEmpty()) {
                cir.setReturnValue(i);
                return;
            }
        }
        cir.setReturnValue(-1);
    }
}
