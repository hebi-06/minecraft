package mmorpg.fabric.vanilla;

import eu.pb4.sgui.api.elements.GuiElement;
import eu.pb4.sgui.api.elements.SimpleGuiElement;
import eu.pb4.sgui.api.gui.SimpleGui;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.ui.FormNet;
import mmorpg.fabric.ui.Forms;
import mmorpg.fabric.ui.Slot;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.common.ClientboundClearDialogPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.Input;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.action.CustomAll;
import net.minecraft.server.dialog.action.StaticAction;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.dialog.body.ItemBody;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.dialog.input.BooleanInput;
import net.minecraft.server.dialog.input.InputControl;
import net.minecraft.server.dialog.input.NumberRangeInput;
import net.minecraft.server.dialog.input.SingleOptionInput;
import net.minecraft.server.dialog.input.TextInput;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 4단계: 모드 없는 클라이언트의 창 (Forms 의 네 가지 창 — 모드 클라이언트는 FormScreen 이 그림). 같은 흐름 (Forms.open · 받을 일) 을 바닐라 화면으로:
 * <ul>
 * <li>상자 창 (ChestPayload) → 바닐라 상자 메뉴 (sgui — 9 × 1 ~ 6, 칸 그림 · 이름 · 설명 · 보유 수 · 가격 줄, 장식 · 진열 칸은 누를 수 없음).
 * 본문 글은 빈 칸 하나에 책 그림 (마우스를 올리면 보임)</li>
 * <li>버튼 목록 · 대화창 (MenuPayload · DialogPayload) → 바닐라 대화창 (1.21.6+ dialog — 제목 · 본문 · 단추 · 닫기)</li>
 * <li>입력창 (ModalPayload) → 같은 대화창의 입력 칸 (글자 · 고르기 · 숫자 막대 · 켜고 끄기) + 확인 단추 (값을 모두 보냄)</li>
 * </ul>
 * 단추 · 확인은 ClickEvent.Custom (mmorpg:form — {id, sel}) 으로 오고 (VanillaDialogMixin), 대화창은 응답을 기다리는 동안 열려 있다가
 * 다음 창이 열리면 바뀌고 흐름이 끝나면 닫힘 (Forms.respond → close).
 */
public final class VanillaForms {
    private VanillaForms() {}

    /** 대화창 단추가 보내는 이름 */
    public static final Identifier CLICK = Mmorpg.id("form");
    /** 대화창 · 단추 너비 */
    private static final int WIDTH = 300;

    private static final Map<UUID, SimpleGui> CHESTS = new ConcurrentHashMap<>();
    private static final Set<UUID> DIALOGS = ConcurrentHashMap.newKeySet();

    static void init() {
        VanillaTalk.init();
        mmorpg.fabric.boss.Bosses.challengeWindow = VanillaBossPage::open; // 2026-12-28 보스 도전 창 (그림 창)
        mmorpg.fabric.RpgLeave.register((handler, server) -> {
            CHESTS.remove(handler.player.getUUID());
            DIALOGS.remove(handler.player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            CHESTS.clear();
            DIALOGS.clear();
        });
    }

    /** 이 사람에게 바닐라 창으로 보여 줄 수 있는지 (모드 없는 클라이언트) */
    public static boolean supports(ServerPlayer sp) {
        return sp != null && VanillaClients.isVanilla(sp);
    }

    /** Forms.open: 창 하나를 바닐라 화면으로 */
    public static void show(ServerPlayer sp, CustomPacketPayload payload) {
        try {
            if (payload instanceof FormNet.ChestPayload c) chest(sp, c);
            else if (payload instanceof FormNet.MenuPayload m) buttons(sp, m.id(), m.title(), m.text(), m.buttons());
            else if (payload instanceof FormNet.DialogPayload d) {
                // 2026-12-23 네모난 NPC 대화창 (상자 창 — 얼굴 · 대사 · 단추, VanillaTalk)
                if (VanillaTalk.ON) VanillaTalk.show(sp, d);
                else buttons(sp, d.id(), d.name(), d.text(), d.choices());
            }
            else if (payload instanceof FormNet.ModalPayload m) modal(sp, m);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[vanilla] form {}", payload.type().id(), e);
        }
    }

    /** 흐름이 끝남 (Forms.respond · close): 열린 바닐라 창을 닫음 */
    public static void close(ServerPlayer sp) {
        closeChest(sp);
        VanillaTalk.close(sp);
        if (DIALOGS.remove(sp.getUUID()) && sp.connection != null) sp.connection.send(ClientboundClearDialogPacket.INSTANCE);
    }

    /** 기다리던 창을 버릴 때 (Forms.dropStaleVanilla — 클라이언트에는 이미 창이 없음): 적어 둔 것만 지움 */
    public static void forget(ServerPlayer sp) {
        DIALOGS.remove(sp.getUUID());
        LEADS.remove(sp.getUUID());
        SimpleGui gui = CHESTS.remove(sp.getUUID());
        if (gui != null && gui.isOpen()) gui.close();
        VanillaTalk.close(sp);
    }

    /** 창이 상자 화면으로 열려 있는지 (Forms 상자 창 · 네모난 대화창 — 닫으면 응답이 옴) */
    public static boolean hasContainer(ServerPlayer sp) {
        SimpleGui gui = CHESTS.get(sp.getUUID());
        return gui != null && gui.isOpen() || VanillaTalk.current(sp) != null;
    }

    /** 대화창 (VanillaTalk) 이 열림: 상자 창 · 바닐라 대화창은 그 창이 바꿈 (바닐라가 닫음 — 닫기 응답으로 치지 않게 적어 둔 것만 지움) */
    static void dropOthers(ServerPlayer sp) {
        CHESTS.remove(sp.getUUID());
        DIALOGS.remove(sp.getUUID());
    }

    private static void closeChest(ServerPlayer sp) {
        SimpleGui gui = CHESTS.remove(sp.getUUID());
        if (gui != null && gui.isOpen()) gui.close();
    }

    // ------------------------------------------------------------ 상자 창

    /** 열린 상자 메뉴 하나 (같은 줄 수의 다음 상자 창은 이 메뉴를 그대로 두고 칸 · 제목만 바꿈 — 다시 열지 않아 깜빡이지 않음) */
    private static final class ChestGui extends SimpleGui {
        final ServerPlayer sp;
        final int rows;
        /** 지금 보이는 창의 번호 (누름 · 닫기를 이 창의 응답으로) */
        volatile int formId;

        ChestGui(MenuType<?> type, ServerPlayer sp, int rows) {
            super(type, sp, false);
            this.sp = sp;
            this.rows = rows;
        }

        @Override
        public void onPlayerClose(boolean success) {
            if (CHESTS.get(sp.getUUID()) != this) return;
            CHESTS.remove(sp.getUUID());
            Forms.answerVanilla(sp, formId, -1, List.of());
        }
    }

    private static void chest(ServerPlayer sp, FormNet.ChestPayload c) {
        UUID uuid = sp.getUUID();
        DIALOGS.remove(uuid); // 상자 화면이 대화창 (응답 기다림) 을 바꿈
        VanillaTalk.drop(sp); // 네모난 대화창 (상자 창) 도 새 상자 창이 바꿈
        int size = Math.max(9, Math.min(54, c.slots().size()));
        int rows = (size + 8) / 9;
        MenuType<?> type = switch (rows) {
            case 1 -> MenuType.GENERIC_9x1;
            case 2 -> MenuType.GENERIC_9x2;
            case 3 -> MenuType.GENERIC_9x3;
            case 4 -> MenuType.GENERIC_9x4;
            case 5 -> MenuType.GENERIC_9x5;
            default -> MenuType.GENERIC_9x6;
        };
        SimpleGui open = CHESTS.get(uuid);
        boolean reuse = open instanceof ChestGui g && g.rows == rows && g.isOpen();
        ChestGui gui = reuse ? (ChestGui) open : new ChestGui(type, sp, rows);
        int id = c.id();
        gui.formId = id;
        // 2026-11-08 메뉴와 같은 남색 · 금테 바탕 (form_<줄> — 칸 틀 · 가방 판) + 제목 글자 (VanillaGui.containerTitle)
        Component title = VanillaGui.containerTitle(rows, c.title(), c.body()); // 2026-12-24 본문은 오른쪽 날개 (VanillaWings)
        if (!reuse || !title.equals(gui.getTitle())) gui.setTitle(title);
        int cells = rows * 9;
        for (int i = 0; i < cells; i++) gui.clearSlot(i);
        for (int i = 0; i < c.slots().size() && i < cells; i++) {
            FormNet.SlotData s = c.slots().get(i);
            if (s.empty()) continue;
            boolean clickable = s.kind() != Slot.DECO && s.kind() != Slot.BIG;
            int index = i;
            // 2026-12-28 펼친 줄이 든 설명 (스킬 설명 — mmorpg.fabric.ui.TipToggle): Shift + 우클릭 = 펼침 ↔ 접음 (다시 그림 — 고르지 않음)
            boolean more = mmorpg.fabric.ui.TipToggle.hasMore(s.lore());
            GuiElement.ClickCallback cb = clickable || more ? (idx, click, action, g) -> {
                if (CHESTS.get(uuid) != gui || gui.formId != id) return;
                if (more && click.shift && click.isRight) {
                    mmorpg.fabric.ui.TipToggle.toggle(sp);
                    chest(sp, c);
                    return;
                }
                if (clickable) Forms.answerVanilla(sp, id, index, List.of());
            } : GuiElement.EMPTY_CALLBACK;
            gui.setSlot(i, new SimpleGuiElement(icon(s, sp), cb));
        }
        if (!c.body().isEmpty()) {
            int at = -1;
            for (int i = cells - 1; i >= 0; i--) {
                if (i >= c.slots().size() || c.slots().get(i).empty()) {
                    at = i;
                    break;
                }
            }
            if (at >= 0) gui.setSlot(at, new SimpleGuiElement(info(c.body()), GuiElement.EMPTY_CALLBACK));
            else sp.sendSystemMessage(Component.literal(c.body()));
        }
        CHESTS.put(uuid, gui); // 줄 수가 다른 새 메뉴: 예전 메뉴는 새 메뉴가 열릴 때 바닐라가 닫음 (onPlayerClose 는 부르지 않음 — 응답으로 치지 않음)
        if (!reuse) gui.open();
    }

    /** 칸의 그림: 아이템 (Polymer 가 종이 + 모델로 바꿈) 또는 창 그림 (rpg:vui/&lt;그림&gt; 모델) + 이름 · 설명 · 수 */
    /** 칸 그림 — 보는 사람의 펼침 상태로 설명을 접음 (2026-12-28 TipToggle) */
    private static ItemStack icon(FormNet.SlotData s, ServerPlayer sp) {
        if (!mmorpg.fabric.ui.TipToggle.hasMore(s.lore())) return icon(s);
        List<String> lore = mmorpg.fabric.ui.TipToggle.view(s.lore(), mmorpg.fabric.ui.TipToggle.open(sp));
        return icon(new FormNet.SlotData(s.empty(), s.icon(), s.name(), lore, s.kind(), s.num()));
    }

    private static ItemStack icon(FormNet.SlotData s) {
        ItemStack st;
        if (!s.icon().item().isEmpty()) {
            st = s.icon().item().copy();
        } else if (!s.icon().sprite().isEmpty()) {
            st = new ItemStack(Items.PAPER);
            st.set(DataComponents.ITEM_MODEL, Mmorpg.rpg("vui/" + VanillaInput.iconId(s.icon().sprite())));
        } else {
            st = mmorpg.fabric.ui.UiIcons.blank(); // 2026-11-16 그림 없는 칸: 맨 종이 그림 대신 빈 모델
        }
        List<Component> lore = new ArrayList<>();
        if (s.kind() == Slot.PRICE) lore.add(plain("§a가격 §f" + s.num()));
        for (String l : s.lore()) lore.add(plain(l));
        if (!s.name().isEmpty()) st.set(DataComponents.CUSTOM_NAME, plain(s.name()));
        else st.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
        st.set(DataComponents.LORE, new ItemLore(lore));
        st.set(DataComponents.TOOLTIP_STYLE, VanillaGui.TOOLTIP); // 메뉴와 같은 남색 · 금테 설명 상자
        if (s.name().isEmpty() && s.lore().isEmpty() && s.kind() != Slot.PRICE) st.set(DataComponents.TOOLTIP_DISPLAY, // 빈 자리 채움 (PANE) 등: 설명 상자 없음 (sgui hideTooltip 과 같음)
                new net.minecraft.world.item.component.TooltipDisplay(true, it.unimi.dsi.fastutil.objects.ReferenceSortedSets.emptySet()));
        if (s.kind() == Slot.COUNT && s.num() > 1) {
            st.set(DataComponents.MAX_STACK_SIZE, 99);
            st.setCount(Math.min(99, s.num()));
        } else {
            st.setCount(1);
        }
        return st;
    }

    /** 본문 글 (상자 창 아래 글 — 줄마다 설명): 정보 단추 그림 (rpg:vui/info — 메뉴와 같음) · 남색 설명 상자 */
    private static ItemStack info(String body) {
        ItemStack st = VanillaGui.ui("info", "§e설명", List.of());
        List<Component> lore = new ArrayList<>();
        for (String l : body.split("\n")) lore.add(plain(l));
        st.set(DataComponents.LORE, new ItemLore(lore));
        return st;
    }

    /** 기울지 않은 글 (아이템 이름 · 설명의 기본 기울임을 끔) */
    private static Component plain(String text) {
        return Component.literal(text).withStyle(Style.EMPTY.withItalic(false));
    }

    // ------------------------------------------------------------ 대화창

    private static void buttons(ServerPlayer sp, int id, String title, String text, List<FormNet.ChoiceData> choices) {
        closeChest(sp);
        VanillaTalk.close(sp);
        List<DialogBody> body = new ArrayList<>();
        // 2026-12-22 말하는 사람 얼굴 (금테 판 + 머리) 왼쪽 · 대사 오른쪽, 제목은 이름판 (직함 회색 · 이름 금빛)
        ItemStack face = mmorpg.fabric.npc.Portraits.head(sp, title);
        if (face != null) {
            body.add(talk(face, text));
            title = mmorpg.fabric.npc.Portraits.nameplate(title);
        } else if (!text.isEmpty()) body.add(new PlainMessage(Component.literal(text), WIDTH));
        List<ActionButton> actions = new ArrayList<>(choices.size());
        for (int i = 0; i < choices.size(); i++) actions.add(button(choices.get(i).text(), id, i, WIDTH));
        open(sp, title, body, List.of(), actions, button("§7닫기", id, -1, 150));
    }

    /** 얼굴 판 크기 (GUI 픽셀 — 판 그림 64 × 64 를 1:1) · 얼굴 옆 대사 너비 (판 + 대사 = WIDTH) */
    static final int FACE = 64;
    static final int TALK_WIDTH = WIDTH - FACE - 4;

    /** 시험 (모드 없는 클라이언트 VanillaProbe — 2026-12-22): 이름마다 얼굴 + 이름판 한 줄씩 (얼굴 모델 여럿을 한 사진에) */
    public static void probeFaces(ServerPlayer sp, List<String> names) {
        closeChest(sp);
        List<DialogBody> body = new ArrayList<>();
        for (String n : names) {
            ItemStack face = mmorpg.fabric.npc.Portraits.head(sp, n);
            if (face != null) body.add(talk(face, mmorpg.fabric.npc.Portraits.nameplate(n)));
        }
        open(sp, "§e얼굴 시험", body, List.of(), List.of(button("§a확인", -7, 0, 150)), button("§7닫기", -7, -1, 150));
    }

    /** 얼굴 (왼쪽) + 대사 (오른쪽, 얼굴 높이 가운데) — 바닐라 대화창 아이템 본문 (아이템 + 설명) */
    private static DialogBody talk(ItemStack face, String text) {
        return new ItemBody(ItemStackTemplate.fromNonEmptyStack(face), Optional.of(new PlainMessage(Component.literal(text.isEmpty() ? " " : text), TALK_WIDTH)), false, false,
                FACE, FACE);
    }

    private static void modal(ServerPlayer sp, FormNet.ModalPayload m) {
        closeChest(sp);
        VanillaTalk.close(sp);
        List<DialogBody> body = new ArrayList<>();
        List<Input> inputs = new ArrayList<>();
        int k = 0;
        for (FormNet.ControlData c : m.controls()) {
            Component label = Component.literal(c.label());
            InputControl control = switch (c.type()) {
                case FormNet.ControlData.TEXT -> new TextInput(WIDTH, label, true, c.value(), 600, Optional.empty());
                case FormNet.ControlData.DROPDOWN -> {
                    List<SingleOptionInput.Entry> entries = new ArrayList<>();
                    int chosen = parseInt(c.value(), 0);
                    for (int j = 0; j < c.options().size(); j++) {
                        entries.add(new SingleOptionInput.Entry(String.valueOf(j), Optional.of(Component.literal(c.options().get(j))), j == chosen));
                    }
                    yield entries.isEmpty() ? null : new SingleOptionInput(WIDTH, entries, label, true);
                }
                case FormNet.ControlData.SLIDER -> new NumberRangeInput(WIDTH, label, "options.generic_value",
                        new NumberRangeInput.RangeInfo(c.min(), Math.max(c.min() + 1, c.max()), Optional.of((float) parseInt(c.value(), c.min())), Optional.of(1F)));
                case FormNet.ControlData.TOGGLE -> new BooleanInput(label, Boolean.parseBoolean(c.value()), "true", "false");
                default -> null;
            };
            if (c.isInput()) {
                if (control != null) inputs.add(new Input(key(k), control));
                k++;
            } else if (c.type() != FormNet.ControlData.DIVIDER && !c.label().isEmpty()) {
                body.add(new PlainMessage(Component.literal(c.label()), WIDTH));
            }
        }
        CompoundTag extra = new CompoundTag();
        extra.putInt("id", m.id());
        extra.putInt("sel", 0);
        extra.putInt("n", k);
        ActionButton submit = new ActionButton(new CommonButtonData(Component.literal(m.submit().isEmpty() ? "확인" : m.submit()), Optional.empty(), 150),
                Optional.of(new CustomAll(CLICK, Optional.of(extra))));
        open(sp, m.title(), body, inputs, List.of(submit), button("§7닫기", m.id(), -1, 150));
    }

    private static void open(ServerPlayer sp, String title, List<DialogBody> body, List<Input> inputs, List<ActionButton> actions, ActionButton exit) {
        // 2026-12-23 누른 뒤 할 일 = 그대로 (NONE — pause 가 false 라 쓸 수 있음): 예전 WAIT_FOR_RESPONSE 는 누를 때마다 "서버를 기다리는 중입니다" 화면 (뒤로 (3초)) 이
        // 끼었음 (사용자 "저거 서버를 기다리는중입니다 안뜨게 할 수 없음? 저거 때문에 흐름이 너무 끊김"). 이제 대화창이 그대로 있다가 서버가 다음 창을 열면 바뀌고, 흐름이
        // 끝나면 Forms.respond → close 가 ClientboundClearDialogPacket 으로 닫음. 두 번 눌러도 늦게 온 응답 (창 번호가 다름) 은 Forms 가 버림
        CommonDialogData common = new CommonDialogData(Component.literal(title), Optional.empty(), true, false, DialogAction.NONE, body, inputs);
        DIALOGS.add(sp.getUUID());
        Holder<net.minecraft.server.dialog.Dialog> last = Holder.direct(new MultiActionDialog(common, actions, Optional.of(exit), 1));
        Lead lead = LEADS.remove(sp.getUUID());
        if (lead == null || lead.tick() != mmorpg.fabric.Tasks.now()) {
            sp.openDialog(last);
            return;
        }
        // 앞 장도 얼굴 · 이름판 (앞 장의 이름으로 — 보통 마지막 장과 같은 사람)
        sp.openDialog(chain(lead, last, exit, mmorpg.fabric.npc.Portraits.head(sp, lead.name())));
    }

    // ------------------------------------------------------------ 앞 장 이어 붙이기

    /**
     * 2026-12-22 사용자 피드백 "퀘스트 다음장 넘길떄 서버 대기 있는거 흐름 끊김 (진심으로 개선이 필요해 보임)": 여러 장 대사 (DialogForm.showPages) 의 앞 장들을 걸어 두고,
     * 바로 이어서 열리는 마지막 장 (선택지가 있는 창) 앞에 붙여 한 번에 보냄 — 「다음」 은 대화창 안에서 바로 다음 장을 엶 (show_dialog — 서버 왕복 없음).
     * 고르기 장 (▶말»대답) 도 갈래마다 대답 장 → 다음 장을 미리 실음. 앞 장에서 닫거나 Esc = 마지막 장의 닫기 (같은 창 번호 · -1)
     */
    private record Lead(String name, List<String> pages, long tick) {}

    private static final Map<UUID, Lead> LEADS = new ConcurrentHashMap<>();
    /** 실리는 장 수 상한 (고르기 갈래마다 뒤 장이 다시 실림 — 패킷이 너무 커지지 않게, 넘으면 예전처럼 한 장씩) */
    static final int LEAD_MAX = 120;

    /** 앞 장들을 걺 (이번 틱에 열리는 다음 대화창 앞에 붙음). 걸었으면 true */
    public static boolean lead(ServerPlayer sp, String name, List<String> pages) {
        if (!supports(sp) || pages == null || pages.isEmpty() || weight(pages) > LEAD_MAX) return false;
        LEADS.put(sp.getUUID(), new Lead(name == null ? "" : name, List.copyOf(pages), mmorpg.fabric.Tasks.now()));
        return true;
    }

    /** 쓰지 않은 앞 장을 치움 (마지막 장을 열지 않은 흐름) */
    public static void dropLead(ServerPlayer sp) {
        if (sp != null) LEADS.remove(sp.getUUID());
    }

    /** 실릴 장 수 (뒤에서부터: 그냥 장 = 1 + 뒤, 고르기 장 = 1 + 갈래마다 (대답 장 + 뒤)) */
    static int weight(List<String> pages) {
        long w = 1;
        for (int i = pages.size() - 1; i >= 0; i--) {
            mmorpg.fabric.ui.DialogForm.Pick p = mmorpg.fabric.ui.DialogForm.pick(pages.get(i));
            if (p == null) w = 1 + w;
            else {
                long sum = 1;
                for (String[] o : p.opts()) sum += (o[1].isEmpty() ? 0 : 1) + w;
                w = sum;
            }
            if (w > 100_000) return Integer.MAX_VALUE;
        }
        return (int) w;
    }

    /** 앞 장들 → 마지막 장 (뒤에서부터 이어 붙임) */
    private static Holder<net.minecraft.server.dialog.Dialog> chain(Lead lead, Holder<net.minecraft.server.dialog.Dialog> last, ActionButton exit, ItemStack face) {
        Holder<net.minecraft.server.dialog.Dialog> next = last;
        String title = face != null ? mmorpg.fabric.npc.Portraits.nameplate(lead.name()) : lead.name();
        for (int i = lead.pages().size() - 1; i >= 0; i--) {
            String page = lead.pages().get(i);
            mmorpg.fabric.ui.DialogForm.Pick p = mmorpg.fabric.ui.DialogForm.pick(page);
            if (p == null) {
                next = page(title, page, List.of(goTo("§f다음 ▶", next)), exit, face);
                continue;
            }
            List<ActionButton> opts = new ArrayList<>();
            for (String[] o : p.opts()) {
                Holder<net.minecraft.server.dialog.Dialog> target = o[1].isEmpty() ? next : page(title, o[1], List.of(goTo("§f다음 ▶", next)), exit, face);
                opts.add(goTo("§e▶ §f" + o[0], target));
            }
            next = page(title, p.prompt(), opts, exit, face);
        }
        return next;
    }

    /**
     * 앞 장 하나: 누른 뒤 할 일 = 닫기 (CLOSE — show_dialog 는 "닫은 뒤 화면" 위에 다음 장을 엶, 앞 장이 뒤에 쌓이지 않음). 닫기 · Esc 는 마지막 장과 같은
     * 응답 (-1). (2026-12-22 CI 50862401153 의 "다음이 닫힘" 은 시험이 아래 닫기 단추를 누른 것 — 단추 차례가 닫기가 먼저, 이제 글자로 누름)
     */
    private static Holder<net.minecraft.server.dialog.Dialog> page(String title, String text, List<ActionButton> actions, ActionButton exit, ItemStack face) {
        List<DialogBody> body = new ArrayList<>();
        if (face != null) body.add(talk(face, mmorpg.fabric.BedrockText.toJava(text)));
        else if (!text.isEmpty()) body.add(new PlainMessage(Component.literal(mmorpg.fabric.BedrockText.toJava(text)), WIDTH));
        CommonDialogData common = new CommonDialogData(Component.literal(mmorpg.fabric.BedrockText.toJava(title)), Optional.empty(), true, false, DialogAction.CLOSE, body,
                List.of());
        return Holder.direct(new MultiActionDialog(common, actions, Optional.of(exit), 1));
    }

    /** 다음 장을 바로 여는 단추 (클라이언트 쪽 — 서버 왕복 없음) */
    private static ActionButton goTo(String label, Holder<net.minecraft.server.dialog.Dialog> target) {
        return new ActionButton(new CommonButtonData(Component.literal(mmorpg.fabric.BedrockText.toJava(label)), Optional.empty(), WIDTH),
                Optional.of(new StaticAction(new ClickEvent.ShowDialog(target))));
    }

    private static ActionButton button(String label, int id, int sel, int width) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("id", id);
        tag.putInt("sel", sel);
        return new ActionButton(new CommonButtonData(Component.literal(label), Optional.empty(), width),
                Optional.of(new StaticAction(new ClickEvent.Custom(CLICK, Optional.of(tag)))));
    }

    private static String key(int i) {
        return "v" + i;
    }

    /**
     * 대화창 단추 · 확인 (ServerboundCustomClickActionPacket — 서버 스레드): 우리 것이면 Forms 에 응답 (입력창은 입력 순서대로 값 — 글자 · 고른 번호 ·
     * 숫자 · "true"/"false"). 처리했으면 true
     */
    public static boolean onClick(ServerPlayer sp, Identifier id, Optional<Tag> payload) {
        if (!CLICK.equals(id) || sp == null) return false;
        CompoundTag tag = payload.filter(t -> t instanceof CompoundTag).map(t -> (CompoundTag) t).orElse(null);
        if (tag == null) return true;
        int form = tag.getIntOr("id", -1);
        int sel = tag.getIntOr("sel", -1);
        int n = Math.max(0, Math.min(64, tag.getIntOr("n", 0)));
        List<String> values = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            String k = key(i);
            Tag v = tag.get(k);
            if (v == null) values.add("");
            else if (v instanceof net.minecraft.nbt.StringTag) values.add(tag.getStringOr(k, ""));
            else if (v instanceof net.minecraft.nbt.ByteTag) values.add(String.valueOf(tag.getBooleanOr(k, false)));
            else values.add(number(tag.getDoubleOr(k, 0)));
        }
        // 받을 일이 다음 창을 열면 그 창이 기다리는 화면을 바꾸고, 열지 않으면 Forms 가 close 로 닫음
        boolean handled = Forms.answerVanilla(sp, form, sel, values);
        if (!handled && Forms.pendingId(sp) < 0) close(sp); // 늦게 온 응답 (기다리는 창 없음): 기다리는 화면을 닫음
        return true;
    }

    private static String number(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.format(Locale.ROOT, "%.3f", d);
    }

    private static int parseInt(String s, int def) {
        try {
            return (int) Math.round(Double.parseDouble(s.trim()));
        } catch (RuntimeException e) {
            return def;
        }
    }
}
