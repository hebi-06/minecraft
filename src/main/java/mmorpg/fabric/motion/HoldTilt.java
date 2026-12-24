package mmorpg.fabric.motion;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 2026-12-24 3인칭 손 자세 = 바닐라 (사용자 "3인칭을 바닐라 무기 드는 기울기로 바꿔 활도 활 시위가 뒤로 가게") — tools/weapon_models.py 가 만듦, 손으로 고치지 않음.
 * 쉴 때는 무기 모델의 3인칭 display (칼 · 도끼 · 마검 · 망치 · 창 · 낫 · 홀 · 완드 = 바닐라 칼처럼 팔을 내린 채 앞에서 10° 아래 · 날이 아래, 활 = 세워 들고 시위가 뒤)
 * 그대로. 동작 (poses.json — 팔 풀기의 "tilt" 는 예전 자세 기준: 칼은 앞에서 위로 30°) 중에는 무게만큼 예전 자세로 돌려 잡음 — 손잡이 {@link #GRIP} 를 축으로
 * {@link #of} (오른팔 공간: 자바 모델 공간 칸 — x 왼쪽 · y 아래 · z 뒤, 팔 회전 전 · 아이템 자리로 옮기기 전). 왼팔은 거울. 단검 (뒤로 잡기) · 방패는 그대로
 */
public final class HoldTilt {
    private HoldTilt() {}

    /** 손잡이 (오른팔 공간 — 왼팔은 x 를 뒤집음) */
    public static final Vector3f GRIP = new Vector3f(-0.0625F, 0.5625F, 0.0F);
    private static final Quaternionf Q0 = new Quaternionf(-0.34202F, 0.0F, 0.0F, 0.93969F).normalize(); // axe · greatsword · hammer · lance · scepter · scythe · sword
    private static final Quaternionf Q1 = new Quaternionf(-0.02608F, 0.08541F, -0.01737F, 0.99585F).normalize(); // bow
    private static final Quaternionf Q2 = new Quaternionf(-0.57358F, 0.0F, 0.0F, 0.81915F).normalize(); // wand

    /** 무기 종류의 예전 자세로 돌리는 회전 (오른팔 · 지금 쉬는 자세 → 예전) — 바꾸지 않은 종류는 null */
    public static Quaternionf of(String type) {
        return switch (type == null ? "" : type) {
            case "axe", "greatsword", "hammer", "lance", "scepter", "scythe", "sword" -> Q0;
            case "bow" -> Q1;
            case "wand" -> Q2;
            default -> null;
        };
    }

    /** 무게 w (0 = 쉬는 자세 · 1 = 예전 자세) 만큼의 회전 — 왼팔은 거울 (x 축 반사: y · z 뒤집음) */
    public static Quaternionf turn(String type, boolean right, float w, Quaternionf out) {
        Quaternionf q = of(type);
        if (q == null || w <= 0F) return out.identity();
        Quaternionf to = right ? q : new Quaternionf(q.x, -q.y, -q.z, q.w);
        return out.identity().slerp(to, Math.min(1F, w));
    }

    /** 3인칭: 팔 공간 행렬 (손 자리 — 굽힘 · 비틀기 · 손목 뒤, 아이템 자리로 옮기기 전) 에 더함 */
    public static void apply(Matrix4f m, boolean right, String type, float w) {
        if (w <= 0F || of(type) == null) return;
        float gx = right ? GRIP.x : -GRIP.x;
        m.translate(gx, GRIP.y, GRIP.z).rotate(turn(type, right, w, new Quaternionf())).translate(-gx, -GRIP.y, -GRIP.z);
    }
}
