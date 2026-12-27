package mmorpg.fabric.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 2026-12-27 낚시 (leisure.Fishing): 입질 · 기다림 · 미끼 빠르기 · 찌가 잠김 (바닐라 낚시 찌의 칸) */
@Mixin(FishingHook.class)
public interface FishingHookAccessor {
    @Accessor("nibble")
    int mmorpg$nibble();

    @Accessor("nibble")
    void mmorpg$setNibble(int v);

    @Accessor("timeUntilHooked")
    int mmorpg$hooked();

    @Accessor("timeUntilHooked")
    void mmorpg$setHooked(int v);

    @Accessor("timeUntilLured")
    int mmorpg$lured();

    @Accessor("timeUntilLured")
    void mmorpg$setLured(int v);

    @Mutable
    @Accessor("lureSpeed")
    void mmorpg$setLureSpeed(int v);

    @Accessor("DATA_BITING")
    static EntityDataAccessor<Boolean> mmorpg$biting() {
        throw new AssertionError();
    }
}
