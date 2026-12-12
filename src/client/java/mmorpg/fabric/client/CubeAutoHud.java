package mmorpg.fabric.client;

import mmorpg.core.ArmorGear;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.client.form.FormClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/**
 * 2026-12-12 큐브 자동분해 표시 (사용자 "인터페이스 하단에 큐브 자동분해 넣을거임 한번 누르면 일반등급이하 분해 한번 더 누르면 희귀 등급 이하 분해 이런식으로 쭉쭉" ·
 * 고른 자리: 평소 화면 아래 — 핫바 옆): 화면 왼쪽 아래 지갑 바로 위의 한 줄 — 큐브 그림 + "자동분해" + 지금 단계 (등급 색 — "희귀 이하" · 꺼짐은 회색) +
 * 바꾸는 키 ("[F7]"). 키를 누를 때마다 한 단계 (꺼짐 → 일반 이하 → 희귀 이하 → 고귀 이하 → 영웅 이하 → 꺼짐 — 서버 gear.CubeAuto), 바뀌면 줄이 그 등급 색으로
 * 잠깐 번쩍이고 단계 글자가 한 번 튐. 켜져 있으면 큐브 그림 옆에 작은 금화.
 * <p>자리: 지갑 판 (아래에서 30) 위 10칸 — 채팅 줄 (아래에서 40 위) · RPG HUD 의 체력 줄 (하트 그림이 가운데 − 124 부터) 과 겹치지 않음. 좁으면 글을 줄임
 * ("자동분해 희귀 이하 [F7]" → "자동분해 희귀 이하" → "희귀 이하 [F7]" → "희귀 이하" — 창 1280×720 · GUI 3 에서는 꺼짐일 때 "자동분해 꺼짐", 켜면 "희귀 이하 [F7]").
 * 지갑과 같은 때에만 (RPG HUD · 채팅 입력 · NPC 대화창이 아닐 때).
 */
public final class CubeAutoHud {
    private CubeAutoHud() {}

    private static final Identifier ICON = Mmorpg.id("hud/cube_auto");
    private static final Identifier COIN = Mmorpg.id("hud/coin_gold");
    /** 줄 높이 · 큐브 그림 크기 · 번쩍이는 시간 (밀리초) */
    static final int H = 10;
    static final int ICON_SIZE = 9;
    static final int FLASH_MS = 700;
    static final int OFF_TEXT = 0xFF9A9CA8;
    static final int HEAD_TEXT = 0xFFC8CAD6;
    static final int KEY_TEXT = 0xFF8E90A0;

    /** 그릴지: 이 서버에 자동분해가 있고 RPG HUD 이고, 채팅 입력 · NPC 대화창이 열려 있지 않을 때 (지갑과 같음) */
    public static boolean visible() {
        if (!ClientCubeAuto.available() || !RpgHud.active()) return false;
        Minecraft mc = Minecraft.getInstance();
        return !(mc.gui.screen() instanceof ChatScreen) && !FormClient.dialogOpen();
    }

    /** 단계 글자 ("희귀 이하" · "꺼짐") */
    public static String stepText(int step) {
        String g = ArmorGear.autoSalvageGrade(step);
        return g == null ? "꺼짐" : ArmorGear.gradeName(g) + " 이하";
    }

    /** 단계 색 (등급 색 — 꺼짐은 회색) */
    static int stepColor(int step) {
        String g = ArmorGear.autoSalvageGrade(step);
        return g == null ? OFF_TEXT : SkillBarHud.gradeColor(g);
    }

    /** 줄이 끝나야 하는 x (RPG HUD 의 체력 줄 — 하트 그림이 가운데 − 124 부터 — 앞) */
    static int rightLimit(int guiWidth) {
        return guiWidth / 2 - 124 - 2;
    }

    /**
     * 줄의 글 {머리 ("자동분해 " — 좁으면 ""), 단계, 키 (" [F7]" — 좁으면 "")} — 쓸 수 있는 너비 (화면 왼쪽 끝 ~ 체력 줄의 하트 앞) 에 맞춰 줄임:
     * "자동분해 희귀 이하 [F7]" → "자동분해 희귀 이하" → "희귀 이하 [F7]" → "희귀 이하"
     */
    static String[] texts(int guiWidth) {
        Font font = Minecraft.getInstance().font;
        String step = stepText(ClientCubeAuto.step());
        String key = MmorpgClient.cubeAutoKey == null ? "" : ClientSkillBar.shortKey(MmorpgClient.cubeAutoKey);
        String keyPart = key.isEmpty() ? "" : " [" + key + "]";
        int room = rightLimit(guiWidth) - 2 - 2 - (ICON_SIZE + 3) - 3;
        if (font.width("자동분해 " + step + keyPart) <= room) return new String[] {"자동분해 ", step, keyPart};
        if (font.width("자동분해 " + step) <= room) return new String[] {"자동분해 ", step, ""};
        if (font.width(step + keyPart) <= room) return new String[] {"", step, keyPart};
        return new String[] {"", step, ""};
    }

    /** 줄의 자리 (시험용 — {x, y, 너비, 높이}): 지갑 판 바로 위 */
    public static int[] box(int guiWidth, int guiHeight) {
        Font font = Minecraft.getInstance().font;
        String[] t = texts(guiWidth);
        int w = 2 + ICON_SIZE + 3 + font.width(t[0] + t[1] + t[2]) + 3;
        return new int[] {2, guiHeight - 4 - WalletHud.ROW * 2 - 2 - H, w, H};
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        if (!visible()) return;
        Font font = Minecraft.getInstance().font;
        int step = ClientCubeAuto.step();
        int[] b = box(g.guiWidth(), g.guiHeight());
        String[] t = texts(g.guiWidth());
        int x0 = b[0];
        int y0 = b[1];
        int color = stepColor(step);
        long age = ClientCubeAuto.changedAt() <= 0 ? Long.MAX_VALUE : Util.getMillis() - ClientCubeAuto.changedAt();
        g.fill(x0, y0, x0 + b[2], y0 + H, 0x58000000);
        g.fill(x0, y0, x0 + b[2], y0 + 1, 0x30FFFFFF);
        if (age < FLASH_MS) {
            // 바뀐 직후: 줄이 그 단계 색으로 번쩍였다 사그라짐
            float k = 1 - age / (float) FLASH_MS;
            int a = Math.round(0x70 * k * k);
            if (a > 0) g.fill(x0, y0, x0 + b[2], y0 + H, (a << 24) | (color & 0xFFFFFF));
        }
        // 큐브 그림 (꺼짐이면 어둡게) · 켜져 있으면 오른쪽 아래에 작은 금화
        int ix = x0 + 2;
        int iy = y0 + (H - ICON_SIZE) / 2;
        g.blitSprite(RenderPipelines.GUI_TEXTURED, ICON, ix, iy, ICON_SIZE, ICON_SIZE, step > 0 ? 0xFFFFFFFF : 0xFF8C8C96);
        if (step > 0) RpgHud.sprite(g, COIN, ix + ICON_SIZE - 5, iy + ICON_SIZE - 5, 6, 6);
        int tx = ix + ICON_SIZE + 3;
        int ty = y0 + 1;
        if (!t[0].isEmpty()) g.text(font, t[0], tx, ty, HEAD_TEXT, true);
        int sx = tx + font.width(t[0]);
        int sw = font.width(t[1]);
        if (age < 320 && sw > 0) {
            // 단계 글자가 한 번 튐 — 왼쪽 끝을 기준으로 커졌다 돌아옴 (가운데 기준이면 큐브 그림 · 키 글자를 덮음 — CI 48945144896 의 사진).
            // 그동안 키 글자는 숨기고, 그 자리 (없으면 줄 끝의 여백) 까지만 커짐
            float max = Math.min(1.16F, (sw + font.width(t[2]) + 2F) / sw);
            float s = 1 + (max - 1) * (float) Math.sin(Math.PI * age / 320.0);
            g.pose().pushMatrix();
            g.pose().translate(sx, ty + 4F);
            g.pose().scale(s, s);
            g.text(font, t[1], 0, -4, color, true);
            g.pose().popMatrix();
        } else {
            g.text(font, t[1], sx, ty, color, true);
            if (!t[2].isEmpty()) g.text(font, t[2], sx + sw, ty, KEY_TEXT, true);
        }
    }
}
