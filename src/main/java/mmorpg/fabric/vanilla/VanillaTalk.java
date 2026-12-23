package mmorpg.fabric.vanilla;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElement;
import eu.pb4.sgui.api.elements.SimpleGuiElement;
import eu.pb4.sgui.api.gui.SimpleGui;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.ui.FormNet;
import mmorpg.fabric.ui.Forms;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 2026-12-23 NPC 대화창 (사용자 "npc 창도 이런 느낌이 아니라 네모난 창으로 되서 npc머리랑 글이 나오는걸로 하고 싶음"): 모드 없는 클라이언트의 대화창 (DialogForm) 을
 * 바닐라 대화창 (둥근 얼굴 판 · 회색 단추) 대신 상자 창 하나로 — 메뉴와 같은 남색 · 금테 그림 (tools/vanilla_gui.py talk_page).
 * 2판 (사용자 "저러면 너무 가독성이 떨어지지 않나"): 얼굴 옆 좁은 줄 없이 위 머리판 + 아래 넓은 말 상자, 큰 글자 (갈무리11 · 16px 줄), 문장 끝에서 장을 넘김.
 * <ul>
 * <li>머리판 = 왼쪽 64 × 64 얼굴 판 (칸 (0, 0) 의 판 없는 머리 — npc.Portraits.face, 모델이 판 가운데로) · 오른쪽 이름판 (직함 회색 · 굵은 이름 금빛 · 장 수).
 * 얼굴이 없는 사람 · 안내 창은 머리판 없이 제목 줄에 이름, 말 상자가 위까지 (짧은 글은 가운데로)</li>
 * <li>대사 = 제목 글자의 큰 글꼴 (rpg:gm&lt;y&gt;), § 색 · 줄바꿈 그대로, 낱말 사이에서 줄을 바꿈. 넘치면 「다음 ▼」 (서버 안에서 넘김 — 응답 아님) —
 * 장은 아래 절반 안의 문장 끝 (. ! ? …) 에서 끊음</li>
 * <li>아래 단추 1 ~ 4 줄 (줄 10 − n ~ 9 — 가방 · 핫바 자리, 칸 0 은 그림 홈). 선택지가 4 개를 넘으면 3 개씩 + 「다른 선택지 ▶」</li>
 * <li>Esc = 닫기 (-1). 대답 뒤 같은 사람의 다음 대화창은 이 창을 그대로 두고 그림만 바꿈 (깜빡이지 않음)</li>
 * </ul>
 * 바닐라 대화창의 앞 장 이어 붙이기 (VanillaForms.lead — 서버 왕복 없는 「다음」) 는 쓰지 않음: 상자 창은 "서버를 기다리는 중" 화면이 없어 한 장씩 보내도 바로 넘어감.
 */
public final class VanillaTalk {
    private VanillaTalk() {}

    /** 대화창을 이 상자 창으로 (false = 예전 바닐라 대화창 — VanillaForms.buttons) */
    public static final boolean ON = true;

    private static final Map<UUID, TalkGui> OPEN = new ConcurrentHashMap<>();
    /** 「다음」 · 「다른 선택지」 · 「닫기」 단추 그림 (DialogForm.NEXT · BYE 와 같은 창 그림) */
    static final FormNet.IconData NEXT_ICON = new FormNet.IconData(ItemStack.EMPTY, "icon_next"), BYE_ICON = new FormNet.IconData(ItemStack.EMPTY, "icon_cross");

    /**
     * 2026-12-24 넓은 대화창 (사용자 "퀘스트 대화 창(크기에 비해 폰트가 큼)" · "UI 크기 키우기"): 위 말 판이 상자 창 양옆으로 72 씩 (320 — 바탕 두 조각 WIDE_A · WIDE_B),
     * 얼굴 판은 왼쪽 날개 (머리 모델도 72 왼쪽 — tools/portrait_heads.py TALK_GUI), 말 상자 한 줄 ~24 글자. 아래 단추 판은 상자 창 너비 (누를 수 있는 칸)
     */
    static final boolean WIDE = true;
    static final int WIDE_A = -72, WIDE_B = 88, WIDE_HALF = 160;
    /** 말 상자 글 x · 오른쪽 끝, 얼굴 있는 말 상자의 첫 줄 (글자 위 y — VanillaGui.BIG_LINES) */
    static final int TEXT_X = WIDE ? -64 : 10, RIGHT = WIDE ? 240 : 166, FACE_FIRST = 84;
    /** 이름판: 직함 (작은 글자 줄 17) · 이름 (굵은 큰 글자 위 34) · 장 수 (작은 글자 줄 53) 의 x */
    static final int PLATE_X = WIDE ? 9 : 81, ROLE_D = 17, NAME_Y = 34, PAGE_D = 53;
    /** 단추 줄 6 ~ 9 의 글자 줄 (VanillaGui.LINES) · 단추 글 x · 너비 */
    static final int[] ROW_D = {138, 156, 174, 196};
    static final int LABEL_X = 28, LABEL_MAX = 164 - LABEL_X;
    /** 한 장에 보이는 단추 줄 · 선택지가 많을 때 한 장의 선택지 */
    static final int MAX_ROWS = 4, PER_PAGE = 3;
    /** 넘치는 글의 장 수 상한 (아주 긴 글 — 남은 글은 마지막 장 끝에 "…") */
    static final int MAX_SHEETS = 30;
    /** 대사 기본 색 (크림) · 이름 (금빛) · 직함 (회색) */
    static final int TEXT = VanillaGui.CREAM, NAME = VanillaGui.GOLD, ROLE = VanillaGui.MUTED;
    /** § 색 0 ~ f → 남색 판 위에서 읽히는 색 (검정 · 남색은 밝게, 흰색은 크림) */
    static final int[] NAVY = {0x8088B0, 0x7F8CFF, 0x5ED06A, 0x4FC8D0, 0xE86060, 0xC873E6, 0xFFB547, 0xB4B8D0, 0x7A7FA6, 0x7F8CFF, VanillaGui.GREEN,
            VanillaGui.TEAL, VanillaGui.RED, VanillaGui.PINK, VanillaGui.GOLD, TEXT};
    /** 문장 끝 글자 (장을 넘길 자리) */
    static final String ENDS = ".!?…~\"'」』)";

    static void init() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> OPEN.remove(handler.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> OPEN.clear());
    }

    // ------------------------------------------------------------ 열기 · 닫기

    /** VanillaForms.show: 대화창 (DialogPayload) 하나를 이 창으로 */
    static void show(ServerPlayer sp, FormNet.DialogPayload d) {
        UUID uuid = sp.getUUID();
        VanillaForms.dropOthers(sp); // 상자 창 · 바닐라 대화창 (응답 기다림) 은 이 창이 바꿈
        TalkGui open = OPEN.get(uuid);
        boolean reuse = open != null && open.isOpen();
        TalkGui gui = reuse ? open : new TalkGui(sp);
        String name = d.name() == null ? "" : d.name();
        ItemStack face = mmorpg.fabric.npc.Portraits.face(sp, name);
        boolean sameSpeaker = reuse && name.equals(gui.name);
        gui.formId = d.id();
        gui.answered = false;
        gui.name = name;
        gui.face = face;
        gui.choices = d.choices() == null ? List.of() : List.copyOf(d.choices());
        gui.sheets = paginate(parse(d.text() == null ? "" : d.text(), TEXT), face != null, lastRows(gui.choices.size()));
        gui.sheet = 0;
        gui.choicePage = 0;
        gui.render();
        OPEN.put(uuid, gui);
        if (!reuse) {
            gui.open();
            SkillFx.playFor(sp, "item.book.page_turn", 1.25, 0.55);
        } else if (!sameSpeaker) {
            SkillFx.playFor(sp, "item.book.page_turn", 1.1, 0.45);
        }
    }

    /** 흐름이 끝남 (VanillaForms.close): 열린 대화창을 닫음 (응답으로 치지 않음) */
    static void close(ServerPlayer sp) {
        TalkGui gui = OPEN.remove(sp.getUUID());
        if (gui != null && gui.isOpen()) gui.close();
    }

    /** 다른 창이 이 창을 바꿈 (상자 창 — 바닐라가 닫음): 적어 둔 것만 지움 (닫기 응답 없음) */
    static void drop(ServerPlayer sp) {
        OPEN.remove(sp.getUUID());
    }

    /** 열린 대화창 (시험 — 없으면 null) */
    public static TalkGui current(ServerPlayer sp) {
        TalkGui g = sp == null ? null : OPEN.get(sp.getUUID());
        return g != null && g.isOpen() ? g : null;
    }

    // ------------------------------------------------------------ 창

    /** 대화창 하나 (같은 사람에게 이어지는 대화창은 이 창의 그림만 바꿈) */
    public static final class TalkGui extends SimpleGui {
        final ServerPlayer sp;
        volatile int formId;
        /** 대답을 보냈음 (다음 창이 올 때까지 두 번 누름을 버림) */
        boolean answered;
        String name = "";
        ItemStack face;
        List<FormNet.ChoiceData> choices = List.of();
        List<Sheet> sheets = List.of();
        int sheet;
        int choicePage;

        TalkGui(ServerPlayer sp) {
            super(MenuType.GENERIC_9x6, sp, true);
            this.sp = sp;
            setLockPlayerInventory(true);
        }

        /** 시험: 지금 장 · 장 수 · 얼굴이 있는지 · 보이는 단추 글 */
        public int sheet() {
            return sheet;
        }

        public int sheets() {
            return sheets.size();
        }

        public boolean hasFace() {
            return face != null;
        }

        public List<String> buttons() {
            List<String> out = new ArrayList<>();
            for (Btn b : buttonsNow()) out.add(b.label());
            return out;
        }

        /** 지금 장의 줄 (시험 — 글자만) */
        public List<String> lines() {
            List<String> out = new ArrayList<>();
            if (sheets.isEmpty()) return out;
            for (List<Ch> l : sheets.get(sheet).lines()) out.add(plainOf(l));
            return out;
        }

        /** 지금 보이는 단추 (위에서 아래로) */
        List<Btn> buttonsNow() {
            List<Btn> out = new ArrayList<>();
            if (sheets.isEmpty()) return out;
            if (!sheets.get(sheet).last()) {
                out.add(new Btn("§f다음 §7▼", NEXT_ICON, () -> turn(sheet + 1)));
                return out;
            }
            int n = choices.size();
            if (n == 0) {
                out.add(new Btn("§7닫기", BYE_ICON, () -> answer(-1)));
                return out;
            }
            if (n <= MAX_ROWS) {
                for (int i = 0; i < n; i++) {
                    int sel = i;
                    out.add(new Btn(choices.get(i).text(), choices.get(i).icon(), () -> answer(sel)));
                }
                return out;
            }
            int pages = (n + PER_PAGE - 1) / PER_PAGE;
            int from = Math.floorMod(choicePage, pages) * PER_PAGE;
            for (int i = from; i < Math.min(n, from + PER_PAGE); i++) {
                int sel = i;
                out.add(new Btn(choices.get(i).text(), choices.get(i).icon(), () -> answer(sel)));
            }
            int page = Math.floorMod(choicePage, pages);
            out.add(new Btn("§7다른 선택지 ▶ §8" + (page + 1) + "/" + pages, NEXT_ICON, () -> {
                choicePage = page + 1;
                SkillFx.playFor(sp, "ui.button.click", 1.7, 0.3);
                render();
            }));
            return out;
        }

        private void turn(int to) {
            if (to < 0 || to >= sheets.size()) return;
            sheet = to;
            SkillFx.playFor(sp, "item.book.page_turn", 1.2, 0.6);
            render();
        }

        private void answer(int sel) {
            if (answered) return;
            answered = true;
            SkillFx.playFor(sp, "ui.button.click", 1.7, 0.3);
            Forms.answerVanilla(sp, formId, sel, List.of());
        }

        /** 지금 장을 다시 그림 (칸 · 제목 글자) */
        void render() {
            for (int i = 0; i < 90; i++) clearSlot(i);
            List<Btn> btns = buttonsNow();
            int rows = Math.max(1, Math.min(MAX_ROWS, btns.size()));
            boolean hasFace = face != null;
            VanillaGui.Title t = new VanillaGui.Title();
            if (WIDE) {
                VanillaGui.Bg[] w = wideBackground(hasFace, rows);
                t.background(w[0], WIDE_A, WIDE_HALF).background(w[1], WIDE_B, WIDE_HALF);
            } else t.background(background(hasFace, rows));
            String pageText = sheets.size() > 1 ? (sheet + 1) + "/" + sheets.size() : "";
            if (hasFace) plate(t, pageText);
            else {
                t.parts(TEXT_X, 0, segments(fitColored(parse(name, NAME), RIGHT - 30 - TEXT_X, true)));
                if (!pageText.isEmpty()) t.right(RIGHT, 0, pageText, ROLE);
            }
            // 대사 (얼굴 없는 짧은 글은 말 상자 가운데로)
            List<Integer> ys = slots(hasFace, rows);
            List<List<Ch>> lines = sheets.isEmpty() ? List.of() : sheets.get(sheet).lines();
            int from = hasFace || sheets.size() > 1 ? 0 : Math.max(0, (ys.size() - lines.size()) / 2);
            for (int i = 0; i < lines.size() && from + i < ys.size(); i++) {
                int x = TEXT_X;
                for (Object[] seg : segments(lines.get(i))) {
                    t.big(x, ys.get(from + i), (String) seg[0], (Integer) seg[1], false);
                    x += VanillaGui.bigWidth((String) seg[0], false);
                }
            }
            // 얼굴 (칸 0, 0 — 모델이 판 가운데로)
            if (hasFace) setSlot(0, new SimpleGuiElement(hidden(face.copy()), GuiElement.EMPTY_CALLBACK));
            // 단추
            for (int k = 0; k < rows && k < btns.size(); k++) {
                Btn b = btns.get(k);
                int r = 10 - rows + k;
                int d = ROW_D[r - 6];
                List<Ch> label = parse(b.label(), TEXT);
                List<Ch> shown = fitColored(label, LABEL_MAX, true);
                boolean cut = shown.size() != label.size();
                t.parts(LABEL_X, d, segments(shown));
                GuiElement.ClickCallback cb = (idx, type, action, g) -> {
                    if (type.isLeft || type.isRight) b.run().run();
                };
                for (int c = 0; c < 9; c++) {
                    ItemStack st = c == 0 ? icon(b.icon()) : mmorpg.fabric.ui.UiIcons.blank();
                    st = cut ? tip(st, b.label()) : hidden(st);
                    setSlot(r * 9 + c, new SimpleGuiElement(st, cb));
                }
            }
            setTitle(t.build());
        }

        /** 이름판 (얼굴 오른쪽): "직함 이름" → 직함 (작은 회색) · 이름 (굵은 금빛), 장 수 (오른쪽 아래) */
        private void plate(VanillaGui.Title t, String pageText) {
            String plain = name.replaceAll("§.", "").strip();
            int k = plain.lastIndexOf(' ');
            String role = k > 0 ? plain.substring(0, k) : "";
            String who = k > 0 ? plain.substring(k + 1) : plain;
            int max = RIGHT - PLATE_X;
            if (!role.isEmpty()) t.text(PLATE_X, ROLE_D, VanillaGui.fit(role, max), ROLE);
            t.big(PLATE_X, NAME_Y, fitBig(who, max, true), NAME, true);
            if (!pageText.isEmpty()) t.right(RIGHT, PAGE_D, pageText, ROLE);
        }

        @Override
        public boolean onAnyClick(int index, ClickType type, ContainerInput action) {
            return true;
        }

        @Override
        public void onPlayerClose(boolean success) {
            if (OPEN.get(sp.getUUID()) != this) return;
            OPEN.remove(sp.getUUID());
            if (!answered) Forms.answerVanilla(sp, formId, -1, List.of());
        }
    }

    /** 단추 하나 (글 · 그림 · 누르면) */
    record Btn(String label, FormNet.IconData icon, Runnable run) {}

    /** 바탕 그림 (얼굴 판 · 단추 줄 수) */
    static VanillaGui.Bg background(boolean face, int rows) {
        return switch (Math.max(1, Math.min(MAX_ROWS, rows))) {
            case 1 -> face ? VanillaGui.Bg.TALK_F1 : VanillaGui.Bg.TALK_N1;
            case 2 -> face ? VanillaGui.Bg.TALK_F2 : VanillaGui.Bg.TALK_N2;
            case 3 -> face ? VanillaGui.Bg.TALK_F3 : VanillaGui.Bg.TALK_N3;
            default -> face ? VanillaGui.Bg.TALK_F4 : VanillaGui.Bg.TALK_N4;
        };
    }

    /** 2026-12-24 넓은 대화창 바탕 두 조각 (얼굴 판 · 단추 줄 수) */
    static VanillaGui.Bg[] wideBackground(boolean face, int rows) {
        return switch (Math.max(1, Math.min(MAX_ROWS, rows))) {
            case 1 -> face ? new VanillaGui.Bg[] {VanillaGui.Bg.TALK_WF1_A, VanillaGui.Bg.TALK_WF1_B} : new VanillaGui.Bg[] {VanillaGui.Bg.TALK_WN1_A, VanillaGui.Bg.TALK_WN1_B};
            case 2 -> face ? new VanillaGui.Bg[] {VanillaGui.Bg.TALK_WF2_A, VanillaGui.Bg.TALK_WF2_B} : new VanillaGui.Bg[] {VanillaGui.Bg.TALK_WN2_A, VanillaGui.Bg.TALK_WN2_B};
            case 3 -> face ? new VanillaGui.Bg[] {VanillaGui.Bg.TALK_WF3_A, VanillaGui.Bg.TALK_WF3_B} : new VanillaGui.Bg[] {VanillaGui.Bg.TALK_WN3_A, VanillaGui.Bg.TALK_WN3_B};
            default -> face ? new VanillaGui.Bg[] {VanillaGui.Bg.TALK_WF4_A, VanillaGui.Bg.TALK_WF4_B} : new VanillaGui.Bg[] {VanillaGui.Bg.TALK_WN4_A, VanillaGui.Bg.TALK_WN4_B};
        };
    }

    /** 마지막 장의 단추 줄 수 (선택지 0 = 닫기 한 줄, 4 개 넘으면 3 + 다른 선택지) */
    static int lastRows(int choices) {
        return choices <= 0 ? 1 : Math.min(MAX_ROWS, choices);
    }

    /** 첫 단추 줄의 틀 y (줄 r — 0 ~ 5 상자, 6 ~ 8 가방, 9 핫바) */
    static int rowY(int r) {
        return r < 6 ? 17 + 18 * r : r < 9 ? 138 + 18 * (r - 6) : 196;
    }

    /** 말 상자의 글 줄 (글자 위 y — 큰 글자 11px + 아래 여유 4, 단추 위 4px 까지) */
    static List<Integer> slots(boolean face, int rows) {
        int bottom = rowY(10 - Math.max(1, Math.min(MAX_ROWS, rows))) - 4;
        List<Integer> out = new ArrayList<>();
        for (int y : VanillaGui.BIG_LINES) if (y >= (face ? FACE_FIRST : 0) && y + 11 <= bottom - 4) out.add(y);
        return out;
    }

    // ------------------------------------------------------------ 글 (§ 색 · 줄바꿈 · 줄 나눔)

    /** 글자 하나 (코드 포인트 · 색) — '\n' 은 줄바꿈 */
    record Ch(int cp, int rgb) {}

    /** 한 장 (줄들 · 마지막 장인지 — 아니면 단추는 「다음」 하나) */
    record Sheet(List<List<Ch>> lines, boolean last) {}

    /** § 색 글 → 글자들 (§0 ~ f 색 · §r 기본 · 굵게 같은 서식은 뺌, 굽은 따옴표 → 곧은 따옴표) */
    static List<Ch> parse(String text, int base) {
        List<Ch> out = new ArrayList<>();
        int rgb = base;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == '§') {
                if (i < text.length()) {
                    char k = Character.toLowerCase(text.charAt(i++));
                    int v = Character.digit(k, 16);
                    if (v >= 0) rgb = v == 15 && base != TEXT ? base : NAVY[v];
                    else if (k == 'r') rgb = base;
                }
                continue;
            }
            switch (cp) {
                case '\r' -> {
                    continue;
                }
                case '\t' -> cp = ' ';
                case '\u201C', '\u201D' -> cp = '"';
                case '\u2018', '\u2019' -> cp = '\'';
                case '\u266A' -> cp = '~';
                default -> {
                }
            }
            out.add(new Ch(cp, rgb));
        }
        return out;
    }

    static int width(int cp) {
        return VanillaGui.bigWidth(cp, false);
    }

    /** 한 줄 채움 (낱말 사이에서 끊고, 한 낱말이 줄보다 길면 글자에서) — 다음 글자 자리. ends 에 이 줄이 문장 · 문단 끝인지 */
    static int line(List<Ch> t, int pos, int max, List<List<Ch>> lines, List<Boolean> ends) {
        while (pos < t.size() && t.get(pos).cp() == ' ') pos++;
        if (pos >= t.size()) return pos;
        int w = 0, end = pos, lastSpace = -1;
        boolean newline = false;
        while (end < t.size()) {
            int cp = t.get(end).cp();
            if (cp == '\n') {
                newline = true;
                break;
            }
            int cw = width(cp);
            if (w + cw > max && end > pos) break;
            if (cp == ' ') lastSpace = end;
            w += cw;
            end++;
        }
        int cut = end;
        if (!newline && end < t.size() && t.get(end).cp() != ' ' && lastSpace > pos) cut = lastSpace;
        List<Ch> l = new ArrayList<>(t.subList(pos, cut));
        lines.add(l);
        int last = l.size() - 1;
        while (last >= 0 && l.get(last).cp() == ' ') last--;
        ends.add(newline || cut >= t.size() || last >= 0 && ENDS.indexOf(l.get(last).cp()) >= 0);
        if (cut < t.size() && t.get(cut).cp() == '\n') cut++;
        return cut;
    }

    /** 장 앞의 빈칸 · 빈 줄 건너뜀 */
    static int skipBreaks(List<Ch> t, int pos) {
        while (pos < t.size() && (t.get(pos).cp() == ' ' || t.get(pos).cp() == '\n')) pos++;
        return pos;
    }

    /** 한 장 (줄 n 개까지): 글이 남으면 아래 절반 안의 마지막 문장 끝에서 끊음 — {줄들, 다음 자리} */
    static Object[] page(List<Ch> t, int pos, int n) {
        List<List<Ch>> lines = new ArrayList<>();
        List<Boolean> ends = new ArrayList<>();
        List<Integer> next = new ArrayList<>();
        int p = pos;
        while (lines.size() < n) {
            int before = lines.size();
            int q = line(t, p, RIGHT - TEXT_X, lines, ends);
            p = q;
            if (lines.size() == before) break;
            next.add(q);
            if (skipBreaks(t, p) >= t.size()) break;
        }
        if (skipBreaks(t, p) < t.size() && lines.size() >= 3 && !ends.get(lines.size() - 1)) {
            for (int k = lines.size() - 2; k >= lines.size() / 2; k--) {
                if (ends.get(k)) return new Object[] {new ArrayList<>(lines.subList(0, k + 1)), next.get(k)};
            }
        }
        return new Object[] {lines, p};
    }

    /** 글을 장으로 (마지막 장 = 선택지 줄 수 lastRows 의 자리, 앞 장 = 「다음」 한 줄의 자리) */
    @SuppressWarnings("unchecked")
    static List<Sheet> paginate(List<Ch> text, boolean face, int lastRows) {
        List<Sheet> out = new ArrayList<>();
        int pos = skipBreaks(text, 0);
        int nLast = Math.max(1, slots(face, lastRows).size());
        int nMore = Math.max(1, slots(face, 1).size());
        while (true) {
            Object[] pg = page(text, pos, nLast);
            if (skipBreaks(text, (Integer) pg[1]) >= text.size()) {
                List<List<Ch>> lines = (List<List<Ch>>) pg[0];
                trimTail(lines);
                out.add(new Sheet(lines, true));
                return out;
            }
            if (out.size() >= MAX_SHEETS - 1) { // 너무 긴 글: 마지막 장 끝에 "…"
                List<List<Ch>> lines = (List<List<Ch>>) pg[0];
                if (!lines.isEmpty()) lines.get(lines.size() - 1).add(new Ch('…', ROLE));
                out.add(new Sheet(lines, true));
                return out;
            }
            pg = page(text, pos, nMore);
            List<List<Ch>> lines = (List<List<Ch>>) pg[0];
            trimTail(lines);
            out.add(new Sheet(lines, false));
            pos = skipBreaks(text, (Integer) pg[1]);
        }
    }

    /** 장 끝의 빈 줄을 뺌 */
    private static void trimTail(List<List<Ch>> lines) {
        while (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) lines.remove(lines.size() - 1);
    }

    /** 너비 max 를 넘으면 뒤를 자르고 "…" (색 그대로) — small = 작은 글자판 (단추 · 제목 줄) */
    static List<Ch> fitColored(List<Ch> t, int max, boolean small) {
        int w = 0;
        List<Ch> out = new ArrayList<>();
        for (Ch c : t) {
            if (c.cp() == '\n') break;
            w += small ? VanillaGui.width(new String(Character.toChars(c.cp()))) : width(c.cp());
            out.add(c);
        }
        if (w <= max) return out;
        int dots = small ? VanillaGui.width("…") : width('…');
        while (!out.isEmpty() && w + dots > max) {
            Ch c = out.remove(out.size() - 1);
            w -= small ? VanillaGui.width(new String(Character.toChars(c.cp()))) : width(c.cp());
        }
        out.add(new Ch('…', out.isEmpty() ? TEXT : out.get(out.size() - 1).rgb()));
        return out;
    }

    /** 큰 글자 (굵게) 를 너비 max 에 맞춤 */
    static String fitBig(String s, int max, boolean bold) {
        if (VanillaGui.bigWidth(s, bold) <= max) return s;
        StringBuilder out = new StringBuilder();
        int w = 0, dots = VanillaGui.bigWidth('…', bold);
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            int cw = VanillaGui.bigWidth(cp, bold);
            if (w + cw + dots > max) break;
            out.appendCodePoint(cp);
            w += cw;
        }
        return out + "…";
    }

    /** 같은 색끼리 묶은 조각 {글자, 색} (VanillaGui.Title.parts) */
    static List<Object[]> segments(List<Ch> line) {
        List<Object[]> out = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        int rgb = -1;
        for (Ch c : line) {
            if (c.rgb() != rgb && sb.length() > 0) {
                out.add(new Object[] {sb.toString(), rgb});
                sb.setLength(0);
            }
            rgb = c.rgb();
            sb.appendCodePoint(c.cp());
        }
        if (sb.length() > 0) out.add(new Object[] {sb.toString(), rgb});
        return out;
    }

    static String plainOf(List<Ch> line) {
        StringBuilder sb = new StringBuilder();
        for (Ch c : line) sb.appendCodePoint(c.cp());
        return sb.toString();
    }

    // ------------------------------------------------------------ 칸 그림

    /** 선택지 그림 (아이템 — Polymer 가 종이 + 모델로 · 창 그림 rpg:vui/&lt;그림&gt; · 없으면 「▶」) */
    static ItemStack icon(FormNet.IconData icon) {
        if (icon != null && !icon.item().isEmpty()) {
            ItemStack st = icon.item().copy();
            st.setCount(1);
            return st;
        }
        String sprite = icon == null || icon.sprite().isEmpty() ? "icon_next" : icon.sprite();
        ItemStack st = new ItemStack(Items.PAPER);
        st.set(DataComponents.ITEM_MODEL, Mmorpg.rpg("vui/" + VanillaInput.iconId(sprite)));
        return st;
    }

    /** 창 그림 (ui.Icon — 아이템 또는 창 그림) → 칸 아이템 (다른 창 — 퀘스트 창 · 이동 창) */
    public static ItemStack iconStack(mmorpg.fabric.ui.Icon icon) {
        return icon == null ? icon(null) : icon(new FormNet.IconData(icon.item(), icon.sprite()));
    }

    /** § 색 글을 작은 글자 줄 d 에 (기본 색 base · 너비 max 넘으면 "…") — 다른 창이 씀 */
    public static void smallText(VanillaGui.Title t, int x, int d, String text, int base, int max) {
        t.parts(x, d, segments(fitColored(parse(text == null ? "" : text, base), max, true)));
    }

    /** § 색 글의 작은 글자 너비 */
    public static int smallWidth(String text) {
        return VanillaGui.width((text == null ? "" : text).replaceAll("§.", ""));
    }

    /** 설명 상자 없음 */
    public static ItemStack hidden(ItemStack st) {
        st.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
        st.set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(true, it.unimi.dsi.fastutil.objects.ReferenceSortedSets.emptySet()));
        return st;
    }

    /** 잘린 단추 글: 설명 상자에 다 보임 */
    public static ItemStack tip(ItemStack st, String label) {
        st.set(DataComponents.CUSTOM_NAME, Component.literal(label).withStyle(Style.EMPTY.withItalic(false)));
        st.set(DataComponents.LORE, new ItemLore(List.of()));
        st.set(DataComponents.TOOLTIP_STYLE, VanillaGui.TOOLTIP);
        return st;
    }
}
