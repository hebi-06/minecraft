package mmorpg.fabric.motion;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 2026-12-18 1인칭 무기 자세 (서버 · 클라이언트 공통): 모드 클라이언트의 1인칭 그리기 (MotionRender.firstPerson) 와 같은 셈을 서버도 하게 한 곳에 둠 —
 * 모드 없는 클라이언트의 1인칭 프레임 (vanilla.FpFrames — 동작마다 제 fp 열쇠를 틱마다 아이템 모델의 transformation 으로) 이 같은 값을 씀.
 *
 * <p>손 공간 (바닐라가 손 자리 0.56, -0.52, -0.72 까지 옮긴 뒤 — +x 오른쪽 · +y 위 · -z 앞, 칸): 무기 모델의 1인칭 display 가 손잡이를 손 자리에서
 * {@link #grip} 만큼 떨어뜨려 두므로 회전은 그 점을 축으로 한다.
 */
public final class FpPose {
    private FpPose() {}

    /** 1인칭 무기 손잡이 자리 (손 자리 기준, 오른손 — tools/weapon_models.py 의 J_P − JAVA_FP_ARM): 칼 · 도끼 · 마검 · 창 · 낫 · 망치 · 홀 */
    public static final Vector3f GRIP = new Vector3f(0.266F, -0.099F, -0.655F);
    public static final Vector3f GRIP_SHIELD = new Vector3f(0.331F, 0.019F, -0.468F);
    public static final Vector3f GRIP_WAND = new Vector3f(0.491F, -0.282F, -0.780F);
    public static final Vector3f GRIP_BOW = new Vector3f(0.612F, 0.204F, -1.155F);

    /** 무기 종류 → 1인칭 손잡이 자리 (단검은 뒤로 잡은 쉬는 자세의 손잡이 — {@link ReverseGrip#FP_GRIP}) */
    public static Vector3f grip(String type) {
        return switch (type == null ? "" : type) {
            case "dagger" -> ReverseGrip.FP_GRIP;
            case "shield" -> GRIP_SHIELD;
            case "wand" -> GRIP_WAND;
            case "bow" -> GRIP_BOW;
            default -> GRIP;
        };
    }

    /** 이 자세에서 주 손에 무기가 보이는지 (맨손 · 던진 뒤 빈손 · 소품을 든 구간이 아님) */
    public static boolean weaponShown(Pose p) {
        return !(p.mainBare() || p.propNow());
    }

    /**
     * 오른손 1인칭 무기의 손 공간 변환 (무기 모델의 display 바깥에 곱함): fp 자리 × 무게만큼 옮기고, 손잡이를 축으로 fp 회전 × 무게.
     * 방패는 옮기기만 (겉면이 앞을 봄) · 활은 비틀기 없이 끝 방향만 (가장 작은 회전) · 뒤로 잡는 무기 (단검) 는 끝 방향이 있는 열쇠에서 앞으로 세워 든 자세로
     */
    public static Matrix4f weapon(Pose p, String type, Matrix4f out) {
        float w = p.w;
        out.identity().translate(p.fpX * w, p.fpY * w, p.fpZ * w);
        if ("shield".equals(type)) return out;
        Vector3f g = grip(type);
        Quaternionf q = p.fpQ;
        if (ReverseGrip.is(type)) {
            q = p.fpQr;
            float k = p.fpFwd * w;
            out.translate(ReverseGrip.FP_SHIFT.x * k, ReverseGrip.FP_SHIFT.y * k, ReverseGrip.FP_SHIFT.z * k);
        }
        if ("bow".equals(type)) {
            Vector3f b0 = new Vector3f(MotionPoses.FP_REST_BLADE).normalize();
            q = new Quaternionf().rotationTo(b0, p.fpQ.transform(new Vector3f(b0)));
        }
        return out.translate(g.x, g.y, g.z).rotate(new Quaternionf().slerp(q, w)).translate(-g.x, -g.y, -g.z);
    }
}
