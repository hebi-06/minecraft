package mmorpg.fabric.quest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import mmorpg.core.Jobs;
import mmorpg.fabric.quest.BookScene.Key;
import mmorpg.fabric.quest.BookScene.Spread;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2026-12-24 직업의 서 (사용자 "직업 선택은 해당 사진처럼 하고 싶음" · "책은 3D로 아이콘은 그 위에 2D로 뛰우라고" · 카드 "좌·우클릭 넘김 · Shift 고름" ·
 * "Claude가 직업마다 그림"): 서장 「나의 직업」 의 고르는 창 (예전 대화창 목록) 대신 서재의 큰 책 ({@link BookScene}). 직업마다 한 쪽 — 책 위에 그 직업의 도트
 * 아이콘 (tools/book_assets.py — 검 · 도끼 · 지팡이 · 활 · 쌍단검 · 홀 · 방패) · 아래에 이름 · 역할 · 무기. Shift → 아이콘이 빛나고 "한 번 고르면 바꿀 수
 * 없어요" → Shift 한 번 더 = 고름 (책이 직업 색으로 빛남) · F = 덮기 (다음에 고름).
 */
public final class JobBook {
    private JobBook() {}

    static final String HINT = "좌클릭 앞 쪽 · 우클릭 다음 쪽 · Shift 고르기 · F 덮기";
    /** 시험: 마지막에 연 책의 직업 차례 */
    public static List<String> lastOrder = List.of();

    /** 책을 쓸 수 있는지 (진짜 접속 — 시험 서버 · 가짜 · 머리 없는 창이면 예전 대화창) */
    public static boolean usable(ServerPlayer sp) {
        return TheaterScenes.auto(sp);
    }

    /** 직업의 서를 폄: chosen = 고른 직업 (책이 닫힌 뒤), later = 덮음 · 끊김 (고르지 않음). 펼 수 없으면 false */
    public static boolean open(ServerPlayer sp, List<Jobs.Job> jobs, Consumer<Jobs.Job> chosen, Runnable later) {
        return openAt(sp, jobs, 0, chosen, later) != null;
    }

    /** 같은 것 — start 쪽에서 (시험 · 영상) */
    public static BookScene openAt(ServerPlayer sp, List<Jobs.Job> jobs, int start, Consumer<Jobs.Job> chosen, Runnable later) {
        List<Spread> spreads = new ArrayList<>();
        List<String> order = new ArrayList<>();
        for (Jobs.Job j : jobs) {
            order.add(j.id());
            spreads.add(new Spread() {
                @Override
                public String icon() {
                    return j.id();
                }

                @Override
                public String name() {
                    return j.name();
                }

                @Override
                public String sub() {
                    String wt = QuestTalk.jobWeapon(j);
                    String wn = wt == null ? "" : QuestTalk.weaponName(wt);
                    String role = j.role() == null ? "" : j.role().split("\\(")[0].trim();
                    return role + (wn.isEmpty() ? "" : " · " + wn);
                }

                @Override
                public int color() {
                    return glow(j);
                }
            });
        }
        lastOrder = List.copyOf(order);
        BookScene.Keys keys = (b, k) -> {
            if (k == Key.F) {
                b.close(0, later);
                return;
            }
            if (k != Key.PICK) return;
            Jobs.Job j = jobs.get(b.index());
            b.ask(Key.PICK, "한 번 고르면 바꿀 수 없어요 — Shift 한 번 더: " + j.name() + " · 클릭: 그만두기", () -> b.close(glow(j), () -> chosen.accept(j)));
        };
        return BookScene.open(sp, spreads, start, HINT, keys, later);
    }

    /** 직업 색 (밝은 쪽 — 빛 · 테두리) */
    static int glow(Jobs.Job j) {
        double[][] c = j.color();
        if (c == null || c.length == 0) return 0xF5D98E;
        double[] a = c[0];
        double[] b = c.length > 1 ? c[1] : c[0];
        double[] pick = (b[0] + b[1] + b[2]) > (a[0] + a[1] + a[2]) ? b : a;
        if ("mage".equals(j.id()) || "archer".equals(j.id())) pick = a;
        return rgb(pick);
    }

    static int accent(Jobs.Job j) {
        double[][] c = j.color();
        if (c == null || c.length == 0) return 0xF5D98E;
        return rgb(c.length > 1 ? c[1] : c[0]);
    }

    static int rgb(double[] c) {
        return ((int) Math.round(c[0] * 255) << 16) | ((int) Math.round(c[1] * 255) << 8) | (int) Math.round(c[2] * 255);
    }

}
