package mmorpg.fabric.motion;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 2026-12-17 뒤로 잡는 무기 (역수 — 사용자 "모든 단검을 뒤로 들게 하자는가임"): 단검 — tools/weapon_models.py 가 만듦, 손으로 고치지 않음.
 * 무기 모델의 손 자세 (display) 가 뒤로 잡은 모습이라 쉴 때는 그대로 그리면 되고, 동작 중에만 여기 값으로 고쳐 잡음:
 * <ul>
 *   <li>3인칭: 동작이 뒤로 잡은 채 하는 것 (Motion.reverse — "tilt" 가 90° 를 넘음, 평타 dagger_x) 이 아니면 무게만큼 앞으로 돌려 잡음 — 손잡이 {@link #GRIP} 를
 *       지나는 축 {@link #AXIS} 둘레로 180° (오른팔 공간: 자바 모델 공간 칸 — x 왼쪽 · y 아래 · z 뒤, 팔 회전 전). 왼팔은 거울</li>
 *   <li>1인칭: 열쇠에 자세가 있으면 (blade · r · p) 앞으로 세워 든 자세 기준 그대로 — 쉬는 자세 (뒤로) 에서 거기까지 {@link #FP_C} 를 곱하고 손잡이를
 *       {@link #FP_SHIFT} 만큼 옮김 (MotionPoses.fpAt 이 열쇠마다 — Pose.fpQr · fpFwd). 아무것도 없는 열쇠 (동작의 처음 · 끝) 는 쉬는 자세 그대로</li>
 * </ul>
 */
public final class ReverseGrip {
    private ReverseGrip() {}

    /** 뒤로 잡는 무기 종류인지 */
    public static boolean is(String type) {
        return "dagger".equals(type);
    }

    /** 뒤로 잡은 무기 끝의 각 (도 — 팔을 내린 채 앞에서 위로, 앞으로 잡으면 30): 뒤로 잡은 채 하는 동작의 "tilt" */
    public static final float TILT = 130F;
    /** 3인칭 손잡이 · 돌리는 축 (오른팔 공간 — 왼팔은 x 를 뒤집음) */
    public static final Vector3f GRIP = new Vector3f(-0.0625F, 0.5625F, 0.0F);
    public static final Vector3f AXIS = new Vector3f(0.0F, -0.98481F, -0.17365F);
    /** 1인칭 손잡이 (손 자리 기준 — 화면 공간 칸 · 오른손): 쉴 때 (뒤로) · 앞으로 세워 든 자세 */
    public static final Vector3f FP_GRIP = new Vector3f(0.32F, 0.34F, -0.42F);
    public static final Vector3f FP_GRIP_FORWARD = new Vector3f(0.14335F, -0.00216F, -0.40516F);
    /** 1인칭: 앞으로 세워 든 자세의 손잡이 − 쉴 때의 손잡이 */
    public static final Vector3f FP_SHIFT = new Vector3f(FP_GRIP_FORWARD).sub(FP_GRIP);
    /** 1인칭: 쉬는 자세 (뒤로) → 앞으로 세워 든 자세 (오른손) */
    public static final Quaternionf FP_C = new Quaternionf(0.77615F, -0.18566F, -0.59425F, 0.09995F).normalize();

    /** 3인칭: 무게 u (0 = 뒤로 · 1 = 앞으로) 만큼 고쳐 잡는 회전 — 오른팔은 날이 몸 바깥 (오른쪽) 으로 돌아 나가고 왼팔은 거울 */
    public static Quaternionf turn(boolean right, float u, Quaternionf out) {
        float a = (float) Math.PI * Math.max(0F, Math.min(1F, u));
        return out.rotationAxis(right ? a : -a, right ? AXIS.x : -AXIS.x, AXIS.y, AXIS.z);
    }

    /** 3인칭: 팔 공간 행렬 (손 자리 — 굽힘 · 비틀기 · 손목 뒤, 아이템 자리로 옮기기 전) 에 고쳐 잡기를 더함 */
    public static void turn(Matrix4f m, boolean right, float u) {
        if (u <= 0F) return;
        float gx = right ? GRIP.x : -GRIP.x;
        m.translate(gx, GRIP.y, GRIP.z).rotate(turn(right, u, new Quaternionf())).translate(-gx, -GRIP.y, -GRIP.z);
    }

    /** 3인칭: 팔 공간의 점 (무기 위의 점 — 뒤로 잡은 자리) 을 무게 u 만큼 고쳐 잡은 자리로 */
    public static Vector3f turn(Vector3f p, boolean right, float u) {
        if (u <= 0F) return p;
        float gx = right ? GRIP.x : -GRIP.x;
        return turn(right, u, new Quaternionf()).transform(p.sub(gx, GRIP.y, GRIP.z)).add(gx, GRIP.y, GRIP.z);
    }

    /** 1인칭 열쇠의 회전: 자세가 있는 열쇠 (세워 든 자세 → 동작 q) 를 쉬는 자세 (뒤로) 기준으로 — q · FP_C */
    public static Quaternionf fpKey(Quaternionf q, Quaternionf out) {
        return out.set(q).mul(FP_C);
    }
}
