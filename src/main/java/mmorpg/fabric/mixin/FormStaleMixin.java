package mmorpg.fabric.mixin;

import mmorpg.fabric.ui.Forms;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 2026-12-23 모드 없는 클라이언트의 우클릭 (엔티티 · 블록 · 아이템): 화면이 열려 있으면 오지 않는 패킷이라, 그때 서버가 아직 기다리는 창은 응답 없이 닫힌 것 — 버림
 * ({@link Forms#dropStaleVanilla}). 서버 스레드에서만 (GachaCinematicMixin 과 같은 자리 — ensureRunningOnSameThread 뒤, NPC 누름 (UseEntityCallback) 보다 먼저).
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class FormStaleMixin {
    private static final String SAME_THREAD = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V";

    @Shadow
    public ServerPlayer player;

    @Inject(method = "handleInteract", at = @At(value = "INVOKE", target = SAME_THREAD, shift = At.Shift.AFTER))
    private void mmorpg$staleInteract(ServerboundInteractPacket packet, CallbackInfo ci) {
        Forms.dropStaleVanilla(this.player);
    }

    @Inject(method = "handleUseItem", at = @At(value = "INVOKE", target = SAME_THREAD, shift = At.Shift.AFTER))
    private void mmorpg$staleUseItem(ServerboundUseItemPacket packet, CallbackInfo ci) {
        Forms.dropStaleVanilla(this.player);
    }

    @Inject(method = "handleUseItemOn", at = @At(value = "INVOKE", target = SAME_THREAD, shift = At.Shift.AFTER))
    private void mmorpg$staleUseItemOn(ServerboundUseItemOnPacket packet, CallbackInfo ci) {
        Forms.dropStaleVanilla(this.player);
    }
}
