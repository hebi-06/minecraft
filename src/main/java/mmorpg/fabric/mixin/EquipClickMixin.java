package mmorpg.fabric.mixin;

import mmorpg.fabric.gear.Equipment;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 2026-12-23 장비 칸 (gear.Equipment — 모드 없는 클라이언트 · 생존): 칸 하나를 묻는 것 (EquipSlotMixin) 으로 못 막는 누름 — 숫자 키 9 로 핫바 9번 (무기 칸) 과
 * 바꾸기, 가방 화면 (E) 의 갑옷 칸 (투구 ~ 신발) 놓기 · 빼기 · 끌기, 가방 화면에서 갑옷을 Shift 로 누르기 (갑옷 칸으로 들어감). 막은 누름은 아무것도 하지 않고
 * 서버가 그 창을 다시 보냄 (바닐라 처리 — 클라이언트가 미리 바꾼 칸을 되돌림).
 */
@Mixin(AbstractContainerMenu.class)
public abstract class EquipClickMixin {
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void mmorpg$equipLock(int slotId, int button, ContainerInput input, Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer sp && Equipment.blocksClick((AbstractContainerMenu) (Object) this, sp, slotId, button, input)) ci.cancel();
    }

    /** 2026-12-28 스킬 설명 펼치기 (mmorpg.fabric.ui.TipToggle): 룬을 Shift + 우클릭 = 펼침 ↔ 접음 (옮기지 않음) */
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void mmorpg$tipToggle(int slotId, int button, ContainerInput input, Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer sp && mmorpg.fabric.ui.TipToggle.onClick((AbstractContainerMenu) (Object) this, sp, slotId, button, input)) ci.cancel();
    }

    /** 2026-12-24 창고 (캐릭터끼리 같이 씀): 다른 캐릭터의 룬을 꺼내면 거래 1회 (남은 거래가 없으면 막음 — character.Characters.storageClick) */
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void mmorpg$storageRune(int slotId, int button, ContainerInput input, Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer sp && mmorpg.fabric.character.Characters.storageClick((AbstractContainerMenu) (Object) this, sp, slotId)) ci.cancel();
    }
}
