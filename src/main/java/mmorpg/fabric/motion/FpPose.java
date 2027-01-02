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

    /** 바닐라 1인칭 맨팔의 어깨 자리 (renderPlayerArm 의 옮김 · 회전을 따라간 팔 위 끝 — 오른팔 기준, tools/hands_preview.py) — 맨팔 회전의 축 */
    public static final Vector3f ARM_BASE = new Vector3f(0.49F, -0.83F, -0.53F);
    /** 동작에 들어오고 나갈 때 맨팔이 화면 아래에서 올라오는 몫 (칸) */
    public static final float ARM_RISE = 0.55F;
    /** 바닐라가 1인칭 맨팔을 그릴 때 주는 기울기 (라디안 — 오른팔 +, 왼팔 −: AvatarRenderer.renderHand) */
    public static final float ARM_ZROT = 0.1F;

    /**
     * 1인칭 맨팔의 동작 변환 (모드 MotionRender.firstPersonHands 와 같은 셈 — 바닐라 맨팔 그리기 앞에 곱함, 오른손잡이): main = 주 손 (fp 열쇠 · 오른팔),
     * 아니면 왼손 (fpo 열쇠 · 왼팔). 자리 × 무게만큼 옮기고 (무게가 덜 찬 동안은 화면 아래에서 올라옴) 어깨를 축으로 회전 × 무게
     */
    public static Matrix4f arm(Pose p, boolean main, Matrix4f out) {
        float side = main ? 1F : -1F;
        float w = p.w;
        float x = main ? p.fpX : p.fpoX;
        float y = main ? p.fpY : p.fpoY;
        float z = main ? p.fpZ : p.fpoZ;
        Quaternionf q = main ? p.fpQ : p.fpoQ;
        return out.identity().translate(x * w, y * w - ARM_RISE * (1F - w), z * w).translate(side * ARM_BASE.x, ARM_BASE.y, ARM_BASE.z)
                .rotate(new Quaternionf().slerp(q, w)).translate(-side * ARM_BASE.x, -ARM_BASE.y, -ARM_BASE.z);
    }

    /**
     * 바닐라 1인칭 맨팔 (FirstPersonHandsAndItemsRenderer.renderPlayerArm — 다시 들기 0 · 휘두르기 0) 을 out 뒤에 곱함: 카메라 공간 → 팔 부위 좌표
     * (칸 — 픽셀 ÷ 16, 축 (∓5, 2 | 가는 팔 2.5, 0) · 기울기 ±{@link #ARM_ZROT}). 모드 없는 클라이언트의 팔 아이템 (vanilla.FpArms) 이 같은 자리에 그리려고
     */
    public static Matrix4f vanillaArm(boolean right, boolean slim, Matrix4f out) {
        float f = right ? 1F : -1F;
        float deg = (float) (Math.PI / 180.0);
        return out.translate(f * 0.64000005F, -0.6F, -0.71999997F).rotateY(f * 45F * deg).translate(f * -1F, 3.6F, 3.5F).rotateZ(f * 120F * deg).rotateX(200F * deg)
                .rotateY(f * -135F * deg).translate(f * 5.6F, 0F, 0F).translate(-5F * f / 16F, (slim ? 2.5F : 2F) / 16F, 0F).rotateZ(f * ARM_ZROT);
    }

    /**
     * 2026-12-22 단검 (뒤로 잡기) 손잡이 자리 (손 자리 기준 — 오른손): 쉬는 자세 {@link ReverseGrip#FP_GRIP} 에 동작의 옮김 (fp × 무게) · 앞으로 고쳐 잡은 몫
     * ({@link ReverseGrip#FP_SHIFT} × fpFwd × 무게) — {@link #weapon} 이 손잡이를 옮기는 것과 같음 (회전은 손잡이가 축이라 자리를 바꾸지 않음). p = null 이면 쉬는 자세.
     * 1인칭 단검을 쥔 팔 (vanilla.FpArms) 의 손바닥 자리
     */
    public static Vector3f daggerGrip(Pose p, Vector3f out) {
        out.set(ReverseGrip.FP_GRIP);
        if (p == null) return out;
        float w = p.w;
        float k = p.fpFwd * w;
        return out.add(p.fpX * w + ReverseGrip.FP_SHIFT.x * k, p.fpY * w + ReverseGrip.FP_SHIFT.y * k, p.fpZ * w + ReverseGrip.FP_SHIFT.z * k);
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
        if (HoverGrip.is(type)) { // 2027-01-02 마법책: 떠 있는 책은 동작의 일부만 따라옴 (크게 돌지 않아 책장이 늘 나를 봄)
            float m = HoverGrip.FP_MOVE * w;
            return out.identity().translate(p.fpX * m, p.fpY * m, p.fpZ * m).translate(GRIP.x, GRIP.y, GRIP.z)
                    .rotate(new Quaternionf().slerp(p.fpQ, HoverGrip.FP_TURN * w)).translate(-GRIP.x, -GRIP.y, -GRIP.z);
        }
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
