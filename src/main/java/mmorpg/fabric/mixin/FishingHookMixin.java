package mmorpg.fabric.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 2026-12-27 낚시 (사용자 "낚시랑 채집 컨텐츠 만들고 싶음" — leisure.Fishing): 바닐라 낚시 찌의 기다림 · 입질은 그대로 쓰고, 입질 중 우클릭 (retrieve) 은 바닐라 전리품 대신 손맛 게이지,
 * 게이지 동안은 바닐라 기다림을 멈춤 (catchingFish), 몹 · 사람을 낚아 끌지 않음 (canHitEntity), 틱마다 미끼 빠르기 · 입질 표시 (tick).
 */
@Mixin(FishingHook.class)
public abstract class FishingHookMixin {
    @Inject(method = "catchingFish", at = @At("HEAD"), cancellable = true)
    private void mmorpg$catching(BlockPos pos, CallbackInfo ci) {
        if (mmorpg.fabric.leisure.Fishing.holdVanilla((FishingHook) (Object) this)) ci.cancel();
    }

    @Inject(method = "retrieve", at = @At("HEAD"), cancellable = true)
    private void mmorpg$retrieve(ItemStack rod, CallbackInfoReturnable<Integer> cir) {
        Integer r = mmorpg.fabric.leisure.Fishing.retrieve((FishingHook) (Object) this, rod);
        if (r != null) cir.setReturnValue(r);
    }

    @Inject(method = "canHitEntity", at = @At("HEAD"), cancellable = true)
    private void mmorpg$hit(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (mmorpg.fabric.leisure.Fishing.blocksHit((FishingHook) (Object) this, target)) cir.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void mmorpg$tick(CallbackInfo ci) {
        mmorpg.fabric.leisure.Fishing.hookTick((FishingHook) (Object) this);
    }
}
