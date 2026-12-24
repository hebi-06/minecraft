package mmorpg.fabric.mixin;

import io.netty.channel.ChannelFutureListener;
import mmorpg.fabric.character.Characters;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 2026-12-24 캐릭터 바꾸기 (character.Characters — 설정 단계로 되돌렸다 다시 들여보냄): 설정 단계로 돌아간 옛 놀이 연결로 가는 패킷은 버림 (남은 참조가 놀이 패킷을
 * 보내면 설정 단계 연결이 끊김) · 바꾸는 동안 자원 팩을 다시 보내지 않음 (클라이언트는 같은 팩을 쓰는 중).
 */
@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class CharacterSendMixin {
    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;)V", at = @At("HEAD"), cancellable = true)
    private void mmorpg$characterSwap(Packet<?> packet, ChannelFutureListener listener, CallbackInfo ci) {
        if (Characters.guardSend(this, packet)) ci.cancel();
    }
}
