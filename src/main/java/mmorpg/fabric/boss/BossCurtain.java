package mmorpg.fabric.boss;

import java.util.ArrayList;
import java.util.List;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import mmorpg.fabric.Mmorpg;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 2026-12-24 움직이는 둥근 벽 (사용자 "보스 패턴을 더 다양하게" — 헬헤임의 장막): 결계 벽 ({@link BossFields.Barrier}) 과 같은 빗금 판 (그림 rpg:vfx/boss_barrier,
 * 색으로 물들임 · 늘 밝음) 을 가운데 c 둘레 반지름 r0 에 세우고 ({@link #RISE} 틱 동안 땅에서 솟음), {@link #close} 로 반지름 r1 까지 조여 들고, {@link #drop} 으로
 * 땅으로 내려가 사라짐. 판은 모두 가운데에 두고 둘레 자리는 변환 (translation) 에 넣어 화면이 틱 사이를 이어 그림 (조여 드는 벽이 매끄러움). 바닐라 아이템 표시라
 * 모드 · 모드 없는 클라이언트가 같음. 버려져도 {@link #MAX_AGE} 틱 뒤 스스로 치움
 */
public final class BossCurtain extends ElementHolder {
    public static final int RISE = 12;
    public static final int FALL = 10;
    static final int MAX_AGE = 1200;
    final List<ItemDisplayElement> panels = new ArrayList<>();
    final double height;
    final int n;
    double radius;
    int age;
    int dropAge = -1;

    private BossCurtain(double r0, double height, int rgb) {
        this.height = height;
        this.radius = r0;
        // 판 하나 = 너비 : 높이 약 1 : 2.5 (처음 반지름에서) — 조여 들면 판이 좁아짐 (겹치지 않게 같은 수)
        this.n = Math.max(20, Math.min(72, (int) Math.ceil(2 * Math.PI * r0 / (height / 2.5))));
        ItemStack st = new ItemStack(Items.PAPER);
        st.set(DataComponents.ITEM_MODEL, Mmorpg.rpg("vfx/boss_barrier"));
        st.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), List.of(rgb)));
        st.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.empty());
        float view = (float) Math.max(1.2, (2 * r0 + 24) / 64.0);
        for (int i = 0; i < n; i++) {
            double th = 2 * Math.PI * (i + 0.5) / n;
            ItemDisplayElement e = new ItemDisplayElement(st.copy());
            e.setBillboardMode(Display.BillboardConstraints.FIXED);
            e.setBrightness(Brightness.FULL_BRIGHT);
            e.setViewRange(view);
            e.setShadowRadius(0F);
            // 판이 둘레에 있어도 가운데 엔티티의 거르는 상자 (너비 · 높이) 안 — 가운데가 화면 밖이어도 보임
            e.setDisplaySize((float) (2 * r0 + 4), (float) height + 2F);
            e.setLeftRotation(new Quaternionf().rotateY((float) -(th + Math.PI / 2)));
            e.setTranslation(spot(th, r0, 0.01F));
            e.setScale(new Vector3f(width(r0), 0.02F, 1F));
            e.setInterpolationDuration(RISE);
            panels.add(e);
            addElement(e);
        }
    }

    /** 반지름 r 에서 판 너비 (둘레를 빈틈없이) */
    float width(double r) {
        return (float) (2 * Math.max(0.3, r) * Math.tan(Math.PI / n) + 0.04);
    }

    static Vector3f spot(double th, double r, float y) {
        return new Vector3f((float) (Math.cos(th) * r), y, (float) (Math.sin(th) * r));
    }

    /** 세움: 가운데 c (바닥 높이) 둘레 반지름 r0 · 높이 height · 색 color (0 ~ 1) */
    public static BossCurtain raise(ServerLevel level, Vec3 c, double r0, double height, double[] color) {
        int rgb = 0;
        for (int k = 0; k < 3; k++) rgb = (rgb << 8) | (int) Math.round(255 * Math.max(0, Math.min(1, color[k])));
        BossCurtain b = new BossCurtain(r0, height, rgb);
        ChunkAttachment.ofTicking(b, level, c);
        return b;
    }

    @Override
    protected void onTick() {
        age++;
        if (age == 2 && dropAge < 0) {
            for (int i = 0; i < n; i++) {
                ItemDisplayElement e = panels.get(i);
                e.setScale(new Vector3f(width(radius), (float) height, 1F));
                e.setTranslation(spot(2 * Math.PI * (i + 0.5) / n, radius, (float) height / 2F));
                e.startInterpolationIfDirty();
            }
        }
        if ((dropAge >= 0 && age - dropAge >= FALL + 2) || age > MAX_AGE) destroy();
    }

    /** 반지름 r1 까지 ticks 틱 동안 조여 듦 (화면 보간 — 곧게) */
    public void close(double r1, int ticks) {
        if (dropAge >= 0) return;
        radius = r1;
        for (int i = 0; i < n; i++) {
            ItemDisplayElement e = panels.get(i);
            e.setInterpolationDuration(Math.max(1, ticks));
            e.setScale(new Vector3f(width(r1), (float) height, 1F));
            e.setTranslation(spot(2 * Math.PI * (i + 0.5) / n, r1, (float) height / 2F));
            e.startInterpolationIfDirty();
        }
    }

    /** 땅으로 내려가 사라짐 */
    public void drop() {
        if (dropAge >= 0) return;
        dropAge = age;
        for (int i = 0; i < n; i++) {
            ItemDisplayElement e = panels.get(i);
            e.setInterpolationDuration(FALL);
            e.setScale(new Vector3f(width(radius), 0.02F, 1F));
            e.setTranslation(spot(2 * Math.PI * (i + 0.5) / n, radius, 0.01F));
            e.startInterpolationIfDirty();
        }
    }

    /** 시험: 판 수 · 마지막으로 정한 반지름 · 내려가는 중인지 */
    public int panelCount() {
        return n;
    }

    public double radius() {
        return radius;
    }

    public boolean dropping() {
        return dropAge >= 0;
    }
}
