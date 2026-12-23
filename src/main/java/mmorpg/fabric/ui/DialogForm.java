package mmorpg.fabric.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import mmorpg.core.Rules;
import mmorpg.fabric.BedrockText;
import net.minecraft.server.level.ServerPlayer;

/**
 * 대화창 (forms.js DialogForm): 화면 아래 금테 대화 상자 — 말하는 이름표 · 대사 · 선택지 (그림 + 글자, 한 줄에 넘치면 … — 클라이언트가 자름).
 * show 의 받을 일은 누른 선택지 번호 (닫으면 -1). 여러 장 대사 (showPages) · 저장 문자열 ↔ 장 (toPages · toEditText) 도 여기.
 */
public final class DialogForm {
    /** forms.js ICON */
    public static final Icon NEW = Icon.sprite("q_new");
    public static final Icon ACTIVE = Icon.sprite("q_active");
    public static final Icon READY = Icon.sprite("q_ready");
    public static final Icon NEXT = Icon.sprite("icon_next");
    public static final Icon OK = Icon.sprite("icon_check");
    public static final Icon BYE = Icon.sprite("icon_cross");
    /** 상점 선택지 그림 (0.21.0 — 은화: NPC 화폐) */
    public static final Icon SHOP = Icon.item(Rules.get().obj("CONFIG").str("CURRENCY_ITEM"));

    private final String name;
    private final String text;
    private final List<FormNet.ChoiceData> choices = new ArrayList<>();

    public DialogForm(String name, String text) {
        this.name = name == null ? "" : name;
        this.text = text == null ? "" : text;
    }

    public DialogForm choice(String text) {
        return choice(text, Icon.NONE);
    }

    public DialogForm choice(String text, Icon icon) {
        choices.add(new FormNet.ChoiceData(BedrockText.toJava(text == null ? "" : text), FormNet.IconData.of(icon)));
        return this;
    }

    public int size() {
        return choices.size();
    }

    /** 누른 선택지 번호를 onSelect 로 (닫으면 -1). 돌려주는 값 = 창 번호 (Forms.pendingId 로 아직 열려 있는지 확인) */
    public int show(ServerPlayer sp, IntConsumer onSelect) {
        int id = Forms.nextId();
        int n = choices.size();
        Forms.open(sp, id, new FormNet.DialogPayload(id, BedrockText.toJava(name), BedrockText.toJava(text), List.copyOf(choices)), r -> {
            int sel = r.selection();
            onSelect.accept(sel >= n ? -1 : sel);
        });
        return id;
    }

    /** 저장된 대사를 장으로 나눔 (forms.js toPages): "||" = 다음 장, "|" = 줄바꿈 */
    public static List<String> toPages(String text) {
        List<String> out = new ArrayList<>();
        for (String p : (text == null ? "" : text).split("\\|\\|", -1)) {
            String page = String.join("\n", Arrays.asList(p.split("\\|", -1))).trim();
            if (!page.isEmpty()) out.add(page);
        }
        return out;
    }

    /** 저장된 대사를 입력창에 넣을 때 (forms.js toEditText: 줄바꿈 → |) */
    public static String toEditText(String text) {
        return String.join("|", (text == null ? "" : text).split("\n", -1));
    }

    /**
     * 여러 장 대사를 "다음" 으로 넘겨 보여 주고 마지막 장을 then 으로 (forms.js showPages — 중간에 닫으면 null). 대사가 비면 fallback 한 장.
     * 마지막 장은 보여 주지 않고 돌려줌 (부르는 쪽이 선택지와 함께 보여 줌)
     */
    public static void showPages(ServerPlayer sp, String name, String text, String fallback, Consumer<String> then) {
        List<String> pages = toPages(names(sp, text));
        if (pages.isEmpty()) pages.add(names(sp, fallback == null ? "" : fallback));
        // 2026-12-22 사용자 "퀘스트 다음장 넘길떄 서버 대기 있는거 흐름 끊김": 모드 없는 클라이언트는 앞 장들을 대화창 안에서 바로 넘김 (VanillaForms.lead —
        // 이어서 열리는 마지막 장 앞에 붙임). 마지막 장이 고르기면 고르기 장까지 한 번에 보내고 고른 대답을 then 으로 (고른 뒤 한 번만 서버에)
        // 2026-12-23 네모난 대화창 (VanillaTalk — 상자 창) 은 한 장씩 (기다리는 화면 없이 바로 바뀜): 이어 붙이기는 예전 바닐라 대화창에서만
        if (!mmorpg.fabric.vanilla.VanillaTalk.ON && pages.size() > 1 && !Forms.HEADLESS.contains(sp.getUUID()) && !Forms.canShow(sp)
                && mmorpg.fabric.vanilla.VanillaForms.supports(sp)) {
            String last = pages.get(pages.size() - 1);
            Pick lp = pick(last);
            if (mmorpg.fabric.vanilla.VanillaForms.lead(sp, name, pages.subList(0, pages.size() - 1))) {
                try {
                    if (lp == null) then.accept(last);
                    else {
                        DialogForm f = new DialogForm(name, lp.prompt());
                        for (String[] o : lp.opts()) f.choice("§e▶ §f" + o[0], NEXT);
                        f.show(sp, sel -> {
                            if (sel < 0 || sel >= lp.opts().size()) {
                                then.accept(null);
                                return;
                            }
                            String reply = lp.opts().get(sel)[1];
                            then.accept(reply.isEmpty() ? lp.prompt() : reply);
                        });
                    }
                } finally {
                    mmorpg.fabric.vanilla.VanillaForms.dropLead(sp);
                }
                return;
            }
        }
        page(sp, name, pages, 0, then);
    }

    /** 2026-12-21 대사 속 {이름} = 플레이어 이름 */
    public static String names(ServerPlayer sp, String text) {
        if (text == null || sp == null || !text.contains("{이름}")) return text;
        return text.replace("{이름}", sp.getName().getString());
    }

    /**
     * 2026-12-21 고르기 장: 줄이 "▶말»대답" 이면 그 줄들이 선택지 (나머지 줄 = 물음). 대답의 "¶" = 줄바꿈. 고른 대답은 다음 장으로 보여 줌 (마지막 장이면 대답이 마지막 장 —
     * 부르는 쪽이 선택지와 함께). 고르기가 없으면 null
     */
    public record Pick(String prompt, List<String[]> opts) {}

    public static Pick pick(String page) {
        List<String> lines = new ArrayList<>();
        List<String[]> opts = new ArrayList<>();
        for (String l : page.split("\n", -1)) {
            String t = l.strip();
            if (t.startsWith("▶")) {
                int k = t.indexOf('»');
                String label = (k < 0 ? t.substring(1) : t.substring(1, k)).strip();
                String reply = k < 0 ? "" : t.substring(k + 1).replace("¶", "\n").strip();
                opts.add(new String[] {label, reply});
            } else lines.add(l);
        }
        if (opts.isEmpty()) return null;
        return new Pick(String.join("\n", lines).strip(), opts);
    }

    private static void page(ServerPlayer sp, String name, List<String> pages, int i, Consumer<String> then) {
        boolean last = i >= pages.size() - 1;
        Pick p = pick(pages.get(i));
        if (p != null) {
            DialogForm f = new DialogForm(name, p.prompt());
            for (String[] o : p.opts()) f.choice("§e▶ §f" + o[0], NEXT);
            f.show(sp, sel -> {
                if (sel < 0 || sel >= p.opts().size()) {
                    then.accept(null);
                    return;
                }
                String reply = p.opts().get(sel)[1];
                if (reply.isEmpty()) {
                    if (last) then.accept(p.prompt());
                    else page(sp, name, pages, i + 1, then);
                    return;
                }
                if (last) {
                    then.accept(reply);
                    return;
                }
                new DialogForm(name, reply).choice("§f다음", NEXT).show(sp, s2 -> {
                    if (s2 != 0) then.accept(null);
                    else page(sp, name, pages, i + 1, then);
                });
            });
            return;
        }
        if (last) {
            then.accept(pages.get(pages.size() - 1));
            return;
        }
        new DialogForm(name, pages.get(i)).choice("§f다음", NEXT).show(sp, sel -> {
            if (sel != 0) then.accept(null);
            else page(sp, name, pages, i + 1, then);
        });
    }
}
