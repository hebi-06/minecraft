package mmorpg.fabric.gacha;

import com.mojang.brigadier.CommandDispatcher;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import mmorpg.core.Gacha;
import mmorpg.core.Js;
import mmorpg.core.Obj;
import mmorpg.core.Runes;
import mmorpg.fabric.ui.ChestForm;
import mmorpg.fabric.ui.Icon;
import mmorpg.fabric.ui.Inv;
import mmorpg.fabric.ui.ModalForm;
import mmorpg.fabric.ui.Slot;
import mmorpg.fabric.ui.UiIcons;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-12-28 룬 뽑기 관리 창 (사용자 "룬 뽑기 관리자가 설정하는거 op 있는 사람만 쓸수 있는 명령어로 /룬뽑기관리 하면 룬 뽑기 관리 쉽게 할 수 있게 UI로 만들어줘"):
 * {@code /룬뽑기관리} ({@code /gachaadmin} — 운영자만) — 상자 창 (6줄). 한정 뽑기의 지금 모습 · 초월 픽업 (룬 그림 칸 — 누르면 고름 · 한정 룬이 앞) · 영웅 픽업 ·
 * 이름 (입력창) · 수치 (입력창 — 픽업 몫 · 초월 · 영웅 확률 · 천장 · 값 · 기간) · 저장 (새로 열기 / 열린 것 고치기 — GachaSystem.saveLimited 그대로) ·
 * 지금 끝내기 · 한정 룬 뽑기권 받기. 예전의 운영자 명령어 (/뽑기 한정 …) · 모드 클라이언트 설정 단추는 그대로.
 */
public final class GachaAdmin {
    private GachaAdmin() {}

    static final int ROWS = 6;
    /** 고르는 쪽: 룬 칸 (위 다섯 줄) · 아래 줄 단추 */
    public static final int GRID = 45;
    public static final int BACK = 45;
    public static final int COUNT = 49;
    public static final int PREV = 51;
    public static final int NEXT = 53;
    /** 첫 쪽 단추 자리 */
    public static final int INFO = 4;
    public static final int PICK5 = 20;
    public static final int PICK4 = 22;
    public static final int NAME = 24;
    public static final int NUMBERS = 31;
    public static final int TICKETS = 38;
    public static final int RESET = 40;
    public static final int END = 42;
    public static final int SAVE = 49;
    public static final int CLOSE = 53;
    static final String LIMITED_TICKET = "rpg:limited_rune_ticket";

    enum Page { HOME, PICK5, PICK4 }

    /** 관리자마다 고치는 중인 한정 뽑기 (저장하기 전) */
    static final class Draft {
        String id = "";
        String name = "";
        final List<String> f5 = new ArrayList<>();
        final List<String> f4 = new ArrayList<>();
        double rate5;
        double rate4;
        double share;
        int hard;
        int softStart;
        int heroEvery;
        int price;
        int days;
        Page page = Page.HOME;
        int sub;
        String note = "";
    }

    static final Map<UUID, Draft> STATE = new HashMap<>();

    record Built(ChestForm form, Map<Integer, Runnable> act) {}

    static void init() {
        CommandRegistrationCallback.EVENT.register((d, access, env) -> register(d));
        mmorpg.fabric.RpgLeave.register((handler, server) -> STATE.remove(handler.player.getUUID()));
    }

    static boolean op(CommandSourceStack s) {
        return s.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    static void register(CommandDispatcher<CommandSourceStack> d) {
        for (String name : List.of("룬뽑기관리", "gachaadmin")) {
            d.register(Commands.literal(name).requires(GachaAdmin::op).executes(c -> open(c.getSource().getPlayerOrException())));
        }
    }

    /** 창을 엶: 열린 한정 뽑기가 있으면 그것을 고치는 판으로, 없으면 기본값 */
    public static int open(ServerPlayer sp) {
        Draft dr = new Draft();
        load(sp, dr);
        STATE.put(sp.getUUID(), dr);
        show(sp);
        return 1;
    }

    /** 지금 한정 뽑기 (열린 것 — 없으면 기본값) 를 판에 담음 */
    static void load(ServerPlayer sp, Draft dr) {
        long now = System.currentTimeMillis();
        Gacha.Spec cur = GachaSystem.activeLimited(sp.level().getServer());
        Gacha.Spec s = cur != null ? cur : Gacha.Spec.defaults("", "", List.of(), List.of(), now);
        dr.id = cur != null ? cur.id() : "";
        dr.name = s.name();
        dr.f5.clear();
        dr.f5.addAll(s.featured5());
        dr.f4.clear();
        dr.f4.addAll(s.featured4());
        dr.rate5 = s.rate5();
        dr.rate4 = s.rate4();
        dr.share = s.share();
        dr.hard = s.hard();
        dr.softStart = s.softStart();
        dr.heroEvery = s.heroEvery();
        dr.price = s.price();
        dr.days = cur != null && cur.end() > 0 ? (int) Math.max(1, Math.round((cur.end() - cur.start()) / 86_400_000.0)) : cur != null ? 0
                : (int) Gacha.limitedDefaults().num("days");
    }

    /** 그려 보여 주고, 누르면 그 일을 한 뒤 다시 그림 (닫기 · 창을 닫으면 끝) */
    static void show(ServerPlayer sp) {
        Draft dr = STATE.get(sp.getUUID());
        // 판 (Draft) 은 운영자 명령 (requires op) 으로만 생김 — 콘솔의 execute as 로 연 창도 열리게 플레이어 권한은 다시 보지 않음
        if (dr == null) return;
        Built b = build(sp, dr);
        b.form().show(sp, sel -> {
            Runnable r = sel < 0 ? null : b.act().get(sel);
            if (r == null) return;
            try {
                r.run();
            } catch (RuntimeException e) {
                mmorpg.fabric.Mmorpg.LOG.warn("[mmorpg] gacha admin", e);
            }
        });
    }

    static Built build(ServerPlayer sp, Draft dr) {
        Map<Integer, Runnable> act = new HashMap<>();
        ChestForm f = new ChestForm(dr.page == Page.HOME ? "룬 뽑기 관리 §8· 한정 뽑기" : dr.page == Page.PICK5 ? "룬 뽑기 관리 §8· 초월 픽업" : "룬 뽑기 관리 §8· 영웅 픽업", ROWS);
        if (dr.page == Page.HOME) home(sp, f, act, dr);
        else picks(sp, f, act, dr, dr.page == Page.PICK5 ? "transcend" : "hero");
        f.fillEmpty();
        if (!dr.note.isEmpty()) f.body(dr.note);
        return new Built(f, act);
    }

    // ------------------------------------------------------------------ 첫 쪽

    static void home(ServerPlayer sp, ChestForm f, Map<Integer, Runnable> act, Draft dr) {
        Obj lim = Gacha.limitedDefaults();
        int max5 = (int) lim.num("maxFeatured5");
        int max4 = (int) lim.num("maxFeatured4");
        Gacha.Spec cur = GachaSystem.activeLimited(sp.level().getServer());
        List<String> info = new ArrayList<>();
        if (cur == null) info.add("§7지금 열린 한정 뽑기가 없습니다");
        else {
            info.add("§f" + cur.name() + " §8(" + (cur.end() > 0 ? GachaSystem.endText(cur.end()) + " 까지" : "끝없음") + ")");
            info.add("§7초월 픽업 §c" + GachaSystem.names(cur.featured5(), "transcend"));
            if (!cur.featured4().isEmpty()) info.add("§7영웅 픽업 §6" + GachaSystem.names(cur.featured4(), "hero"));
            info.add("§7픽업 몫 §f" + Js.str(cur.share()) + "% §8· §7값 §f" + cur.price() + " 조각");
        }
        info.add("");
        info.add(dr.id.isEmpty() ? "§e저장하면 새 한정 뽑기가 열립니다" : "§e저장하면 열린 한정 뽑기를 고칩니다 (시작은 그대로)");
        f.set(INFO, Slot.of(Icon.item(UiIcons.of("spell_tome")), cur == null ? "§d한정 뽑기 §7(닫힘)" : "§d한정 뽑기 §a(열림)").lore(info).deco());

        f.set(PICK5, Slot.of(pickIcon(dr.f5, "transcend", "breakstar"), "§c초월 픽업 §f" + dr.f5.size() + "§7/" + max5)
                .lore(pickLore(dr.f5, "transcend", "§c")).count(Math.max(1, dr.f5.size())));
        act.put(PICK5, () -> go(sp, dr, Page.PICK5));
        f.set(PICK4, Slot.of(pickIcon(dr.f4, "hero", "gem"), "§6영웅 픽업 §f" + dr.f4.size() + "§7/" + max4)
                .lore(pickLore(dr.f4, "hero", "§6")).count(Math.max(1, dr.f4.size())));
        act.put(PICK4, () -> go(sp, dr, Page.PICK4));
        f.set(NAME, Slot.of(Icon.item(UiIcons.of("quill_scroll")), "§f이름 §e" + (dr.name.isEmpty() ? "§8(비어 있음)" : dr.name)).lore("§7뽑기 창 · 알림에 보이는 이름 (32자까지)", "",
                "§e누르면 입력창"));
        act.put(NAME, () -> askName(sp, dr));
        f.set(NUMBERS, Slot.of(Icon.item(UiIcons.of("hourglass")), "§b수치").lore(
                "§7픽업 몫 §f" + Js.str(dr.share) + "% §8(초월 · 영웅이 나올 때 픽업일 확률)",
                "§7초월 확률 §f" + Js.str(dr.rate5) + "% §8· §7영웅 확률 §f" + Js.str(dr.rate4) + "%",
                "§7천장 §f" + dr.hard + "회 §8(" + dr.softStart + "회부터 오름 · 영웅 " + dr.heroEvery + "회마다)",
                "§7룬술사 뽑기권 값 §f" + (dr.price > 0 ? dr.price + " 조각" : "안 팜"),
                "§7기간 §f" + (dr.days > 0 ? dr.days + "일" : "끝없음"), "", "§e누르면 입력창"));
        act.put(NUMBERS, () -> askNumbers(sp, dr));

        ItemStack ticket = mmorpg.fabric.rune.RuneItems.ticketById(LIMITED_TICKET, 10);
        f.set(TICKETS, Slot.of(ticket.isEmpty() ? Icon.item(UiIcons.of("price_tag")) : Icon.item(ticket), "§d한정 룬 뽑기권 §f×10 받기").lore("§7내 가방으로 (시험 · 보상용)"));
        act.put(TICKETS, () -> {
            ItemStack t = mmorpg.fabric.rune.RuneItems.ticketById(LIMITED_TICKET, 10);
            if (!t.isEmpty()) Inv.give(sp, t);
            dr.note = "§a한정 룬 뽑기권 10장을 받았습니다";
            show(sp);
        });
        f.set(RESET, Slot.of(Icon.item(UiIcons.of("sort")), "§7기본값으로").lore("§7픽업 · 이름은 그대로, 수치만 gacha.json 기본값", "", "§e누르면 되돌림"));
        act.put(RESET, () -> {
            Gacha.Spec d = Gacha.Spec.defaults("", "", List.of(), List.of(), System.currentTimeMillis());
            dr.rate5 = d.rate5();
            dr.rate4 = d.rate4();
            dr.share = d.share();
            dr.hard = d.hard();
            dr.softStart = d.softStart();
            dr.heroEvery = d.heroEvery();
            dr.price = d.price();
            dr.days = (int) Gacha.limitedDefaults().num("days");
            dr.note = "§7수치를 기본값으로 되돌렸습니다 (아직 저장 안 됨)";
            show(sp);
        });
        if (cur != null) {
            f.set(END, Slot.of(Icon.item(UiIcons.of("deny")), "§c지금 끝내기").lore("§7열린 한정 뽑기 §f" + cur.name() + "§7 를 바로 닫음", "§8(가진 한정 룬 뽑기권은 다음 한정 뽑기에 씀)",
                    "", "§c누르면 바로 끝남"));
            act.put(END, () -> {
                String why = GachaSystem.closeLimited(sp.level().getServer()); // 창 자체가 운영자 명령으로만 열림
                load(sp, dr);
                dr.note = why == null ? "§7한정 뽑기를 끝냈습니다" : why;
                show(sp);
            });
        }
        List<String> problems = spec(dr).problems();
        Slot save = Slot.of(Icon.item(UiIcons.of(problems.isEmpty() ? "breakstar" : "deny")), problems.isEmpty() ? (dr.id.isEmpty() ? "§a저장 · 새로 열기" : "§a저장 · 고치기")
                : "§7저장 §c(모자람)");
        if (problems.isEmpty()) save.lore("§7지금 판대로 " + (dr.id.isEmpty() ? "한정 뽑기를 엶 (모두에게 알림)" : "열린 한정 뽑기를 고침"), "", "§a누르면 저장");
        else {
            List<String> l = new ArrayList<>();
            for (String p : problems) l.add("§c· " + p);
            save.lore(l);
        }
        f.set(SAVE, save);
        act.put(SAVE, () -> {
            Map<String, Object> m = spec(dr).toMap();
            m.put("days", (double) dr.days);
            if (dr.id.isEmpty()) m.remove("id");
            String why = GachaSystem.saveLimited(sp.level().getServer(), m, sp);
            if (why == null) {
                load(sp, dr);
                dr.note = "§a저장했습니다";
            } else dr.note = why;
            show(sp);
        });
        f.set(CLOSE, Slot.of(Icon.sprite("icon_cross"), "§c닫기"));
        act.put(CLOSE, () -> sp.closeContainer());
    }

    /** 판 → 한정 뽑기 설정 (기간은 저장할 때 시작부터 셈 — 여기서는 확인용) */
    static Gacha.Spec spec(Draft dr) {
        return new Gacha.Spec(dr.id, dr.name, dr.f5, dr.f4, dr.rate5, dr.rate4, dr.hard, dr.softStart, dr.heroEvery, dr.share, 0, 0, dr.price);
    }

    static Icon pickIcon(List<String> picks, String grade, String fallback) {
        ItemStack st = picks.isEmpty() ? ItemStack.EMPTY : mmorpg.fabric.rune.RuneItems.stack(picks.get(0), grade);
        return st.isEmpty() ? Icon.item(UiIcons.of(fallback)) : Icon.item(st);
    }

    static List<String> pickLore(List<String> picks, String grade, String color) {
        List<String> l = new ArrayList<>();
        if (picks.isEmpty()) l.add("§8(고른 룬 없음)");
        for (String fam : picks) l.add(color + "· " + runeName(fam, grade));
        l.add("");
        l.add("§e누르면 고르기");
        return l;
    }

    static String runeName(String fam, String grade) {
        Runes.Rune r = Runes.parseRune(Runes.runeId(fam, grade));
        return r == null ? fam : r.def().str("name") + (Runes.limited(fam) ? " §d(한정)" : "");
    }

    static void go(ServerPlayer sp, Draft dr, Page p) {
        dr.page = p;
        dr.sub = 0;
        dr.note = "";
        show(sp);
    }

    // ------------------------------------------------------------------ 픽업 고르기

    /** 고를 수 있는 계열 (초월 = 한정 룬이 앞) */
    public static List<String> choices(String grade) {
        List<String> all = Runes.pickable(grade);
        if (!"transcend".equals(grade)) return all;
        List<String> out = new ArrayList<>();
        for (String f : all) if (Runes.limited(f)) out.add(f);
        for (String f : all) if (!Runes.limited(f)) out.add(f);
        return out;
    }

    static void picks(ServerPlayer sp, ChestForm f, Map<Integer, Runnable> act, Draft dr, String grade) {
        List<String> list = choices(grade);
        List<String> picked = "transcend".equals(grade) ? dr.f5 : dr.f4;
        int max = (int) Gacha.limitedDefaults().num("transcend".equals(grade) ? "maxFeatured5" : "maxFeatured4");
        int pages = Math.max(1, (list.size() + GRID - 1) / GRID);
        dr.sub = Math.max(0, Math.min(pages - 1, dr.sub));
        for (int i = 0; i < GRID; i++) {
            int at = dr.sub * GRID + i;
            if (at >= list.size()) break;
            String fam = list.get(at);
            ItemStack st = mmorpg.fabric.rune.RuneItems.stack(fam, grade);
            boolean on = picked.contains(fam);
            Slot s = Slot.of(st.isEmpty() ? Icon.item(UiIcons.of("unknown")) : Icon.item(st), (on ? "§a✔ " : "§f") + runeName(fam, grade))
                    .lore(on ? "§a픽업에 넣음" : "§7픽업 아님", "", on ? "§e누르면 뺌" : "§e누르면 넣음");
            if (on) s.count(picked.indexOf(fam) + 1);
            f.set(i, s);
            act.put(i, () -> {
                if (picked.contains(fam)) {
                    picked.remove(fam);
                    dr.note = "§7" + runeName(fam, grade) + " §7을(를) 픽업에서 뺐습니다";
                } else if (picked.size() >= max) dr.note = "§c픽업은 " + max + "개까지 — 먼저 하나를 빼세요";
                else {
                    picked.add(fam);
                    dr.note = "§a" + runeName(fam, grade) + " §a을(를) 픽업에 넣었습니다";
                }
                show(sp);
            });
        }
        f.set(BACK, Slot.of(Icon.sprite("icon_prev"), "§e뒤로").lore("§7한정 뽑기 설정으로 (고른 것은 판에 남음 — 저장은 첫 쪽에서)"));
        act.put(BACK, () -> go(sp, dr, Page.HOME));
        f.set(COUNT, Slot.of(Icon.item(UiIcons.of("transcend".equals(grade) ? "breakstar" : "gem")), "§f고른 것 " + picked.size() + "§7/" + max)
                .lore(pickLore(picked, grade, "transcend".equals(grade) ? "§c" : "§6").subList(0, Math.max(1, picked.size()))).deco());
        if (pages > 1) {
            f.set(PREV, Slot.of(Icon.sprite("icon_prev"), "§e이전 쪽").lore("§7" + (dr.sub + 1) + " / " + pages + "쪽"));
            act.put(PREV, () -> {
                dr.sub = (dr.sub + pages - 1) % pages;
                show(sp);
            });
            f.set(NEXT, Slot.of(Icon.sprite("icon_next"), "§e다음 쪽").lore("§7" + (dr.sub + 1) + " / " + pages + "쪽"));
            act.put(NEXT, () -> {
                dr.sub = (dr.sub + 1) % pages;
                show(sp);
            });
        }
    }

    // ------------------------------------------------------------------ 입력창

    static void askName(ServerPlayer sp, Draft dr) {
        new ModalForm("한정 뽑기 이름").text("name", "이름 (뽑기 창 · 알림)", "예: 여름의 검 픽업", dr.name).submit("확인").show(sp, m -> {
            if (m != null && m.get("name") instanceof String s) {
                dr.name = s.strip();
                dr.note = "§7이름: §f" + dr.name + " §8(아직 저장 안 됨)";
            }
            show(sp);
        });
    }

    static void askNumbers(ServerPlayer sp, Draft dr) {
        new ModalForm("한정 뽑기 수치")
                .slider("share", "픽업 몫 (%) — 초월 · 영웅이 나올 때 픽업일 확률", 0, 100, (int) Math.round(dr.share))
                .text("rate5", "초월 확률 (%)", "예: 0.6", Js.str(dr.rate5))
                .text("rate4", "영웅 확률 (%)", "예: 5.1", Js.str(dr.rate4))
                .slider("hard", "천장 (초월이 반드시 나오는 회수)", 10, 200, dr.hard)
                .slider("price", "룬술사 한정 뽑기권 값 (룬 조각 — 0 = 안 팜)", 0, 100, dr.price)
                .slider("days", "기간 (일 — 0 = 끝없음)", 0, 60, dr.days)
                .submit("확인").show(sp, m -> {
                    if (m != null) {
                        int oldHard = dr.hard;
                        dr.share = num(m.get("share"), dr.share);
                        dr.rate5 = clamp(num(m.get("rate5"), dr.rate5), 0, 100);
                        dr.rate4 = clamp(num(m.get("rate4"), dr.rate4), 0, 100);
                        dr.hard = (int) num(m.get("hard"), dr.hard);
                        // 천장을 바꾸면 오르기 시작하는 회수도 같은 간격으로
                        if (dr.hard != oldHard) dr.softStart = Math.max(1, Math.min(dr.hard - 1, dr.softStart + dr.hard - oldHard));
                        dr.price = (int) num(m.get("price"), dr.price);
                        dr.days = (int) num(m.get("days"), dr.days);
                        dr.note = "§7수치를 바꿨습니다 §8(아직 저장 안 됨)";
                    }
                    show(sp);
                });
    }

    static double num(Object o, double def) {
        if (o instanceof Number n) return n.doubleValue();
        if (o instanceof String s) {
            try {
                return Double.parseDouble(s.strip().replace("%", ""));
            } catch (NumberFormatException e) {
                return def;
            }
        }
        return def;
    }

    static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** 시험: 이 사람의 판 (없으면 null) */
    static Draft draft(ServerPlayer sp) {
        return STATE.get(sp.getUUID());
    }

    /** 시험: 판을 지도로 (저장 전 확인) */
    public static Map<String, Object> draftMap(ServerPlayer sp) {
        Draft dr = draft(sp);
        if (dr == null) return Map.of();
        Map<String, Object> m = new LinkedHashMap<>(spec(dr).toMap());
        m.put("days", dr.days);
        return m;
    }
}
