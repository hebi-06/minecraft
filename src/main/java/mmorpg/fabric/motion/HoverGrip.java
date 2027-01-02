package mmorpg.fabric.motion;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 2027-01-02 마법책은 쥐지 않고 손 앞에 떠 있음 (정령술사 — tools/weapon_tome_kit.py 의 손 자세): 쉴 때는 바닐라 그대로 (모델의 3인칭 display — 내린 손 앞에 펼친 책),
 * 동작 (poses.json) 중에는 팔을 어디로 뻗든 책이 손을 따라가기만 하고 몸 기준으로 곧게 떠 있음 (팔을 들어도 책이 뒤집히지 않음). 1인칭은 {@link FpPose#weapon} 이
 * 옮김 · 회전을 줄여 줌 ({@link #FP_MOVE} · {@link #FP_TURN})
 */
public final class HoverGrip {
    private HoverGrip() {}

    /** 1인칭: 동작의 옮김 · 회전 가운데 책이 따르는 몫 (나머지는 떠 있어 늦게 따라온 것처럼) */
    public static final float FP_MOVE = 0.42F;
    public static final float FP_TURN = 0.14F;
    /** 바닐라가 든 팔을 드는 각 (라디안 — HumanoidModel ArmPose.ITEM): 쉬는 자세의 책 각도 */
    private static final float REST = (float) (-Math.PI / 10.0);

    /** 손 앞에 떠 있는 무기인지 */
    public static boolean is(String type) {
        return "tome".equals(type);
    }

    /**
     * 3인칭 팔 공간 행렬 m (손 자리 — 굽힘 · 비틀기 · 손목 뒤, 아이템 자리로 옮기기 전) 을 무게 w 만큼 몸 기준 쉬는 각도로: 손 자리 ({@link HoldTilt#GRIP}) 는 그대로 두고
     * 회전만 몸 뿌리 root 의 것으로 (왼팔은 자리의 x 를 뒤집음)
     */
    public static void apply(Matrix4f m, Matrix4f root, boolean right, float w) {
        if (w <= 0F || root == null) return;
        Vector3f g = new Vector3f(right ? HoldTilt.GRIP.x : -HoldTilt.GRIP.x, HoldTilt.GRIP.y, HoldTilt.GRIP.z);
        Vector3f at = m.transformPosition(new Vector3f(g));
        float s = m.getScale(new Vector3f()).x;
        Quaternionf from = m.getUnnormalizedRotation(new Quaternionf()).normalize();
        Quaternionf to = root.getUnnormalizedRotation(new Quaternionf()).normalize().rotateX(REST);
        m.translation(at).rotate(from.slerp(to, Math.min(1F, w))).scale(s).translate(-g.x, -g.y, -g.z);
    }
}
