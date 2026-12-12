package mmorpg.fabric.client;

import mmorpg.fabric.gear.CubeAuto;
import net.minecraft.util.Util;

/**
 * 2026-12-12 서버가 보낸 큐브 자동분해 단계 (gear.CubeAuto.StepPayload — 접속할 때 · 바뀔 때) — 화면 아래 표시 ({@link CubeAutoHud}) 가 읽음.
 * 단계가 바뀌면 그 시각을 적어 둠 (표시가 잠깐 번쩍임).
 */
public final class ClientCubeAuto {
    private ClientCubeAuto() {}

    private static boolean received;
    private static int step;
    private static int max;
    private static long changedAt;

    static void update(CubeAuto.StepPayload p) {
        if (received && p.step() != step) changedAt = Util.getMillis();
        step = Math.max(0, p.step());
        max = Math.max(0, p.max());
        received = true;
    }

    static void clear() {
        received = false;
        step = 0;
        max = 0;
        changedAt = 0;
    }

    /** 이 서버에 자동분해가 있는지 (단계를 받았고 가장 높은 단계가 1 이상) */
    public static boolean available() {
        return received && max > 0;
    }

    /** 지금 단계 (0 = 꺼짐) */
    public static int step() {
        return step;
    }

    /** 가장 높은 단계 */
    public static int max() {
        return max;
    }

    /** 단계가 마지막으로 바뀐 시각 (밀리초 — 바뀐 적이 없으면 0) */
    static long changedAt() {
        return changedAt;
    }
}
