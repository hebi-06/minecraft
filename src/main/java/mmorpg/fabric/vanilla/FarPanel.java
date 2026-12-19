package mmorpg.fabric.vanilla;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import java.util.UUID;
import mmorpg.fabric.Mmorpg;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Brightness;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 2026-12-19 먼 풍경 판 (claude/landmark-builds.md "남쪽 바다 건너 무스펠 화산 불빛 (먼 풍경 판)" · 사용자 "바다 쪽 컷: 주황 하늘과 바다만 — 밋밋함"): 그림 한 장
 * (아이템 모델 — 평평한 판, tools/scenery_panels.py) 을 그 사람에게만 · 보는 쪽을 향해 세움. 무스펠은 방패 성벽에서 1200칸 밖이라 클라이언트가 불러오지 않으므로
 * 시야 거리 안 (약 100칸) 에 크게 세워 수평선 위의 섬처럼 보이게 함. 늘 밝게 (밤에도 화산 불빛) · 가려짐 판정 없음 · 멀리서도 (보는 거리 512칸).
 * <p>
 * 모델 (32 × 10 단위 판 · 아이템 NONE 자리 — 가운데가 원점, 반 칸 내림) 을 판 아래 가운데가 bottom 에 오게 · 폭 width 칸으로 늘림. {@link #at} = 그림 자리 (u 왼쪽
 * 0 → 오른쪽 1 · v 위 0 → 아래 1) 의 세계 자리 (분화구에 불을 터뜨릴 때).
 */
public final class FarPanel extends ElementHolder {
    /** 판 높이 / 폭 (모델 10 / 32) */
    static final double ASPECT = 10.0 / 32.0;

    final UUID who;
    final Vec3 bottom;
    final Vec3 right;
    final double width;

    private FarPanel(UUID who, String model, Vec3 bottom, Vec3 toViewer, double width) {
        this.who = who;
        this.bottom = bottom;
        this.width = width;
        Vec3 n = new Vec3(toViewer.x, 0, toViewer.z).normalize();
        // 앞면 (south · +z) 이 보는 쪽을 보게: rotateY(t) 는 +z → (sin t, 0, cos t)
        float t = (float) Math.atan2(n.x, n.z);
        // 보는 사람에게 그림의 오른쪽 = rotateY(t) 의 +x → (cos t, 0, −sin t)
        this.right = new Vec3(Math.cos(t), 0, -Math.sin(t));
        float s = (float) (width / 2);
        ItemDisplayElement e = new ItemDisplayElement(ItemStack.EMPTY);
        ItemStack st = new ItemStack(Items.PAPER);
        st.set(DataComponents.ITEM_MODEL, Mmorpg.rpg(model));
        e.setItem(st);
        e.setItemDisplayContext(ItemDisplayContext.NONE);
        e.setBrightness(Brightness.FULL_BRIGHT);
        e.setDisplaySize(0F, 0F);
        e.setViewRange(8F);
        e.setShadowRadius(0F);
        // 판 아래 가운데 = 원점: 아이템 NONE 은 모델을 반 칸 내려 그리므로 (늘인 뒤) s/2 올림
        e.setTransformation(new Matrix4f().translate(0, s * 0.5F, 0).rotateY(t).scale(s));
        addElement(e);
    }

    /** 그 사람에게만 보이는 판 하나 (bottom = 판 아래 가운데 · toViewer = 판에서 보는 사람 쪽 · width = 폭 칸). 치울 때 {@link #remove} */
    public static FarPanel show(ServerPlayer p, String model, Vec3 bottom, Vec3 toViewer, double width) {
        FarPanel f = new FarPanel(p.getUUID(), model, bottom, toViewer, width);
        ChunkAttachment.ofTicking(f, p.level(), bottom);
        return f;
    }

    /** 그림 자리 (u 왼쪽 0 → 오른쪽 1 · v 위 0 → 아래 1) 의 세계 자리 (판 위 — 보는 쪽으로 front 칸 앞) */
    public Vec3 at(double u, double v, Vec3 toViewer, double front) {
        Vec3 n = new Vec3(toViewer.x, 0, toViewer.z).normalize();
        return bottom.add(right.scale((u - 0.5) * width)).add(0, (1 - v) * width * ASPECT, 0).add(n.scale(front));
    }

    public void remove() {
        destroy();
    }

    @Override
    public boolean startWatching(ServerGamePacketListenerImpl player) {
        if (!who.equals(player.getPlayer().getUUID())) return false;
        return super.startWatching(player);
    }
}
