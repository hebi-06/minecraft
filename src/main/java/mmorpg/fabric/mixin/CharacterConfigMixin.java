package mmorpg.fabric.mixin;

import mmorpg.fabric.character.Characters;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 2026-12-24 캐릭터 바꾸기: 놀이 연결이 설정 단계로 돌아간 뒤 (설정 시작 패킷을 보낸 뒤) 그 연결을 표시 — 그 뒤 보내는 것은 CharacterSendMixin 이 버림 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class CharacterConfigMixin {
    @Inject(method = "switchToConfig", at = @At("TAIL"), require = 0)
    private void mmorpg$switched(CallbackInfo ci) {
        Characters.switched(this);
    }
}
