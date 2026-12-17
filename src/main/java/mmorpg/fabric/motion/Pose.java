package mmorpg.fabric.motion;

import org.joml.Quaternionf;

/**
 * 0.38.0 동작 한 순간의 자세 (MotionPoses.evaluate — 라디안 · 모델 좌표: 픽셀, +x 모델 왼쪽, +y 아래, +z 뒤).
 * 팔 회전 ra · la 는 뿌리 (사람이 보는 쪽) 기준 — 몸통 비틀기와 따로. 굽힘: 팔꿈치는 음수가 앞으로 굽힘, 무릎은 양수가 뒤로 굽힘 (로컬 x 축).
 */
public final class Pose {
    public static final int BODY = 1;
    public static final int RA = 2;
    public static final int LA = 4;
    public static final int LEGS = 8;
    public static final int HEAD = 16;
    public static final int ROOT = 32;

    public String motion = "";
    /** 0 ~ 1 */
    public float t;
    /** 바닐라 자세와 섞는 몫 (들어오고 나갈 때 0 → 1 → 0) */
    public float w;
    public int parts;
    /** 걷거나 뛰는 동안은 다리를 바닐라 걸음에 맡김 (평타) */
    public boolean softLegs;
    public float lean;
    public float twist;
    public float side;
    public float headX;
    public float headY;
    public final Quaternionf ra = new Quaternionf();
    public final Quaternionf la = new Quaternionf();
    public float raBend;
    public float laBend;
    /** 손목 (든 무기만 — 팔뚝 비틀기 뒤 로컬 x 축 회전, 라디안) */
    public float raWrist;
    public float laWrist;
    /** 팔뚝 비틀기 (든 무기만 — 팔꿈치 뒤 로컬 y 축 (팔뚝 가운데) 회전, 라디안) */
    public float raTwist;
    public float laTwist;
    /** 손목 옆 꺾기 (든 무기만 — 손목 뒤 로컬 z 축 회전, 라디안: 방패 겉면을 맞출 때) */
    public float raDev;
    public float laDev;
    public float rlX;
    public float rlY;
    public float rlZ;
    public float llX;
    public float llY;
    public float llZ;
    public float rk;
    public float lk;
    /** 뿌리: 위 · 앞 (칸) */
    public float up;
    public float fwd;
    /** 왼쪽으로 돎 · 앞구르기 (라디안 — 무게를 곱하지 않음: 열쇠가 0 · 360° 로 시작 · 끝남) */
    public float spin;
    public float flip;
    /** 든 무기를 숨김 (던지기 · 구르기) */
    public boolean hide;
    /** 0.44.0 주 손에 대신 드는 아이템 모델 (item_model id — 대장장이 망치, 없으면 null) */
    public String hold;
    /** 0.44.0 몸이 yaw 쪽으로 돌아섬 (무게만큼 — 대장장이 망치질: 모루 쪽) */
    public boolean faceYaw;
    /** 1인칭 무기: 오른쪽 · 위 · 뒤 (칸) · 회전 (바닐라 1인칭 자세에서) */
    public float fpX;
    public float fpY;
    public float fpZ;
    public final Quaternionf fpQ = new Quaternionf();
    /**
     * 2026-12-17 뒤로 잡는 무기 (단검 — {@link ReverseGrip}): 뒤로 잡은 채 하는 동작인지 (평타 dagger_x — 3인칭에서 앞으로 고쳐 잡지 않음),
     * 1인칭 회전 (쉬는 자세 = 뒤로 잡은 자세에서 — 끝 방향이 있는 열쇠는 fpQ · FP_C, 없는 열쇠는 그대로) · 앞으로 잡은 손잡이 자리까지 옮긴 몫 (0 ~ 1)
     */
    public boolean reverse;
    public final Quaternionf fpQr = new Quaternionf();
    public float fpFwd;
    /** 구르기 쪽 (도 — 마인크래프트 yaw) */
    public float yaw;
    /** 0.46.0 룬 동작의 손: 주 손 · 왼손 모습 (MotionPoses.WEAPON · FIST · PROP) */
    public int mainMode;
    public int offMode;
    /** 주 손 소품 (hold) 이 지금 보이는지 */
    public boolean holdNow;
    /** 왼손 소품 모델 (item_model id — 없으면 null) · 지금 보이는지 */
    public String holdOff;
    public boolean holdOffNow;
    /** 1인칭 왼손 (맨팔 · 소품): 오른쪽 · 위 · 뒤 (칸) · 회전 — 왼손 기준 (거울은 MotionRender 가 함) */
    public float fpoX;
    public float fpoY;
    public float fpoZ;
    public final Quaternionf fpoQ = new Quaternionf();

    /** 0.46.0 주 손을 맨손으로 그리는지 (주먹 · 소품 구간 밖 · 던진 무기가 손을 떠난 동안) */
    public boolean mainBare() {
        return mainMode == MotionPoses.FIST || mainMode == MotionPoses.PROP && !holdNow || mainMode == MotionPoses.THROWN && hide;
    }

    /** 0.46.0 주 손에 지금 소품을 드는지 (소품 · 바꿔 듦의 holdAt 구간) */
    public boolean propNow() {
        return (mainMode == MotionPoses.PROP || mainMode == MotionPoses.SWAP) && holdNow;
    }

    /** 0.46.0 왼손을 맨손으로 그리는지 */
    public boolean offBare() {
        return offMode == MotionPoses.FIST || offMode == MotionPoses.PROP && !holdOffNow;
    }

    public boolean has(int part) {
        return (parts & part) != 0;
    }

    /** 2026-12-17 뒤로 잡는 무기 (3인칭): 이 동작이 든 무기를 앞으로 고쳐 잡는 몫 (0 = 뒤로 잡은 채 · 1 = 앞으로) — 뒤로 잡은 채 하는 동작은 0, 아니면 무게 */
    public float turn() {
        return reverse ? 0F : w;
    }

    /** 왼손잡이 (주 손 = 왼손): 좌우를 뒤집음 */
    public void mirror() {
        Quaternionf r = new Quaternionf(ra);
        ra.set(-la.x, la.y, la.z, -la.w);
        la.set(-r.x, r.y, r.z, -r.w);
        // 위 두 줄: x → -x 거울 (모델 좌표) 은 사원수 (x, -y, -z, w) — 부호를 모두 바꾼 같은 회전으로 씀
        float b = raBend;
        raBend = laBend;
        laBend = b;
        float wr = raWrist;
        raWrist = laWrist;
        laWrist = wr;
        float tw = raTwist;
        raTwist = -laTwist;
        laTwist = -tw;
        float dv = raDev;
        raDev = -laDev;
        laDev = -dv;
        float x = rlX;
        float y = rlY;
        float z = rlZ;
        rlX = llX;
        rlY = -llY;
        rlZ = -llZ;
        llX = x;
        llY = -y;
        llZ = -z;
        float k = rk;
        rk = lk;
        lk = k;
        twist = -twist;
        side = -side;
        headY = -headY;
        spin = -spin;
        fpX = -fpX;
        fpQ.set(fpQ.x, -fpQ.y, -fpQ.z, fpQ.w);
        fpQr.set(fpQr.x, -fpQr.y, -fpQr.z, fpQr.w);
        fpoX = -fpoX;
        fpoQ.set(fpoQ.x, -fpoQ.y, -fpoQ.z, fpoQ.w);
        int p = parts;
        parts = p & ~(RA | LA);
        if ((p & RA) != 0) parts |= LA;
        if ((p & LA) != 0) parts |= RA;
    }
}
