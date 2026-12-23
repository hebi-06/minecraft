package mmorpg.fabric.vanilla;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * 2026-12-23 보스 입장 카드 (BossIntro 마지막 컷 — 사용자 "스토리에 나오는 연출처럼" · 스케치 "보스는 왼쪽, 오른쪽 상자에 위 수식어 / 아래 보스명" · 참고 그림
 * "큰 이름 뒤 둥근 문양"). 그림 · 글꼴은 tools/vanilla_gui_cine.py 의 card_sheets (cine.json cards — 보스마다 이름 · 수식어 · Lv 그림, 텍셀 1 = GUI 1px):
 * <ul>
 * <li>제목 (4배 — 처음 한 번, 바닐라 제목 시간으로 서서히 나타나고 사라짐): 어두운 판 · 위아래 가는 선 (보스 색)</li>
 * <li>부제 (2배 — 틱마다 다시): 돌아가는 둥근 문양 (보스 색 · 8장) · 이름 밑에서 자라는 가는 선 (◆ — 6장) · 왼쪽에서 들어오는 수식어 · 오른쪽에서 들어오는
 * 큰 이름 (굵은 갈무리11 × 2 · 테두리 · 보스 색 빛) · Lv 와 필드 / 월드 보스 · 이름 위를 지나가는 빛 줄기</li>
 * </ul>
 * 자리는 GUI px (화면 가운데 기준) 로 정해져 GUI 배율과 상관없이 같은 모양 (배율 4 · 1080p 에서 화면 오른쪽 절반 안). 그림이 없는 보스 (도구를 다시 돌리기 전의
 * 새 보스) 는 {@link #of} 가 null → 예전 가운데 글 카드.
 */
public final class BossCard implements Cutscene.Card {
    /** 문양 한 장의 틱 · 선이 자라기 시작 · 수식어 · Lv 가 들어오는 틱 · 빛 줄기 (시작 · 길이) · 미끄러지는 틱 */
    static final int EMBLEM_STEP = 2, DIV_AT = 3, EPI_AT = 1, LV_AT = 6, SHINE_AT = 9, SHINE_LEN = 10, NAME_IN = 7;

    private final String key;
    private final int rgb;
    private final GachaCinematic.CardInfo info;
    private final GachaCinematic.CardFrame frame;
    private Component title;

    private BossCard(String key, int rgb, GachaCinematic.CardInfo info, GachaCinematic.CardFrame frame) {
        this.key = key;
        this.rgb = rgb;
        this.info = info;
        this.frame = frame;
    }

    /** 이 보스의 카드 (그림이 없으면 null). color = 보스 색 (0 ~ 1 — 문양 · 선) */
    public static BossCard of(String key, double[] color) {
        GachaCinematic.CardInfo info = GachaCinematic.card(key);
        GachaCinematic.CardFrame f = GachaCinematic.cardFrame();
        if (info == null || f == null || !GachaCinematic.hasGlyph("bc_name_" + key)) return null;
        return new BossCard(key, rgb(color), info, f);
    }

    static int rgb(double[] c) {
        if (c == null || c.length < 3) return 0xFFFFFF;
        int r = (int) Math.round(Mth.clamp(c[0], 0, 1) * 255);
        int g = (int) Math.round(Mth.clamp(c[1], 0, 1) * 255);
        int b = (int) Math.round(Mth.clamp(c[2], 0, 1) * 255);
        return (r << 16) | (g << 8) | b;
    }

    /** 시험: 그림에 그린 이름 · 칭호 · 레벨이 설정과 다르면 그 차이 (같으면 null · 그림이 없으면 "없음") — 이름이 바뀌면 도구를 다시 */
    public static String mismatch(String key, String name, String title, int level) {
        GachaCinematic.CardInfo c = GachaCinematic.card(key);
        if (c == null || !GachaCinematic.hasGlyph("bc_name_" + key)) return key + ": 카드 그림 없음";
        if (!c.name().equals(name)) return key + ": 이름 " + c.name() + " ≠ " + name;
        if (!c.title().equals(title == null ? "" : title)) return key + ": 칭호 " + c.title() + " ≠ " + title;
        if (c.level() != level) return key + ": Lv " + c.level() + " ≠ " + level;
        return null;
    }

    /** 이름 줄 수 (1 · 2 — 넓은 이름은 " · " 에서 두 줄) */
    public int layout() {
        return info.layout();
    }

    @Override
    public Component title() {
        if (title == null) {
            GachaCinematic.Cine c = new GachaCinematic.Cine();
            int L = info.layout();
            int left = Math.floorDiv(frame.panelX(), 4);
            int right = Math.floorDiv(frame.panelX() + frame.panelW() / 2, 4);
            c.glyph("bc_panel" + L, left, 0xFFFFFF);
            c.glyph("bc_rt_l", left, rgb);
            c.glyph("bc_rt_r", right, rgb);
            c.glyph("bc_rb" + L + "_l", left, rgb);
            c.glyph("bc_rb" + L + "_r", right, rgb);
            title = c.build();
        }
        return title;
    }

    @Override
    public Component subtitle(int t) {
        GachaCinematic.Cine c = new GachaCinematic.Cine();
        int L = info.layout();
        int x0 = frame.x0() / 2;
        c.glyph("bc_emb" + L + "_" + Math.floorMod(t / EMBLEM_STEP, 8), Math.floorDiv(frame.emblemX(), 2), rgb);
        if (t >= DIV_AT) c.glyph("bc_div" + L + "_" + Math.min(5, t - DIV_AT), x0, rgb);
        if (t >= EPI_AT) c.glyph("bc_epi_" + key, x0 + 1 - slide(8, (t - EPI_AT) / 7.0), 0xFFFFFF);
        c.glyph("bc_name_" + key, x0 + slide(14, t / (double) NAME_IN), 0xFFFFFF);
        if (t >= LV_AT) c.glyph("bc_lv_" + key, x0 + 1 - slide(5, (t - LV_AT) / 6.0), 0xFFFFFF);
        if (t >= SHINE_AT && t <= SHINE_AT + SHINE_LEN) {
            c.glyph("bc_shine" + L, x0 - 12 + (int) Math.round((info.nameW() / 2.0 + 24) * (t - SHINE_AT) / SHINE_LEN), 0xFFFFFF);
        }
        return c.build();
    }

    /** 남은 미끄러짐 (글꼴 단위): from × (1 − 끝이 느린 0 → 1) */
    static int slide(int from, double u) {
        double k = Mth.clamp(u, 0, 1);
        double e = 1 - (1 - k) * (1 - k) * (1 - k);
        return (int) Math.round(from * (1 - e));
    }
}
