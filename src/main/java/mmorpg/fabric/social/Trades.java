package mmorpg.fabric.social;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElement;
import eu.pb4.sgui.api.elements.SimpleGuiElement;
import eu.pb4.sgui.api.gui.SimpleGui;
import mmorpg.core.Economy;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.ui.DialogForm;
import mmorpg.fabric.ui.UiIcons;
import mmorpg.fabric.vanilla.VanillaClients;
import mmorpg.fabric.vanilla.VanillaGui;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 2026-12-24 거래 (사용자 피드백 "/거래로 거래 할 수 있게 하기"): /거래 이름 (또는 Shift + 우클릭 창의 「거래 신청」) → 상대가 수락하면 둘에게 거래 창.
 * <pre>
 * [나의 제안 ][        ][        ][        ][ ⇄ ][상대 제안][        ][        ][ 취소 ]   줄 0
 * [ 내 칸 4 × 4 (가방의 아이템을 누르면 올림 · 올린 것을 누르면 돌려받음) ][ │ ][ 상대 칸 4 × 4 (보기만) ]           줄 1 ~ 4
 * [ 골드 ][        ][ 준비 ][        ][ 확정 ][        ][ 준비 ][        ][ 골드 ]   줄 5
 * </pre>
 * 아이템은 올리는 순간 가방에서 빠져 거래가 들고 있음 (취소 · 나감이면 돌려줌 — 가방이 차면 발밑). 무엇이든 바뀌면 둘의 준비가 풀림. 둘 다 준비하면 바로 맞바꿈
 * (골드는 그때 냄 — 모자라면 준비가 풀림). 장착한 무기 칸 (핫바 9번) 은 올리지 못함.
 */
public final class Trades {
    private Trades() {}

    static final int OFFER = 16;
    static final int REQUEST_TICKS = 600;

    static final class Session {
        final UUID[] who = new UUID[2];
        final String[] name = new String[2];
        @SuppressWarnings("unchecked")
        final List<ItemStack>[] offer = new List[] {new ArrayList<ItemStack>(), new ArrayList<ItemStack>()};
        final long[] gold = new long[2];
        final boolean[] ready = new boolean[2];
        final TradeGui[] gui = new TradeGui[2];
        net.minecraft.server.MinecraftServer srv;
        boolean over;

        int side(UUID id) {
            return who[0].equals(id) ? 0 : 1;
        }
    }

    private static final Map<UUID, Session> ACTIVE = new ConcurrentHashMap<>();
    /** 받은 신청: 받는 사람 → (보낸 사람, 끝나는 틱) */
    private static final Map<UUID, Object[]> PENDING = new ConcurrentHashMap<>();

    static void init() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            PENDING.remove(handler.player.getUUID());
            Session s = ACTIVE.get(handler.player.getUUID());
            if (s != null) cancel(s, handler.player.getUUID(), "§7" + Social.nameOf(handler.player) + " 님이 나가서 거래가 취소되었습니다.");
        });
    }

    public static boolean trading(ServerPlayer sp) {
        return ACTIVE.containsKey(sp.getUUID());
    }

    // ------------------------------------------------------------ 신청

    public static void request(ServerPlayer from, ServerPlayer to) {
        if (from == to) return;
        if (trading(from) || trading(to)) {
            Notify.say(from, "§c" + (trading(from) ? "이미 거래 중입니다." : Social.nameOf(to) + " 님은 다른 사람과 거래 중입니다."));
            return;
        }
        if (!mmorpg.fabric.RpgHealth.isRpgMode(from) || !mmorpg.fabric.RpgHealth.isRpgMode(to)) {
            Notify.say(from, "§c생존 · 모험 모드에서만 거래할 수 있습니다.");
            return;
        }
        Object[] mine = PENDING.get(from.getUUID());
        if (mine != null && mine[0].equals(to.getUUID()) && (long) mine[1] > Tasks.now()) { // 서로 신청 → 바로
            PENDING.remove(from.getUUID());
            start(to, from);
            return;
        }
        Object[] p = PENDING.get(to.getUUID());
        if (p != null && (long) p[1] > Tasks.now() && !p[0].equals(from.getUUID())) {
            Notify.say(from, "§7" + Social.nameOf(to) + " 님이 다른 거래 신청에 답하는 중입니다.");
            return;
        }
        PENDING.put(to.getUUID(), new Object[] {from.getUUID(), Tasks.now() + REQUEST_TICKS});
        Notify.say(from, "§6⇄ " + Social.nameOf(to) + " 님에게 거래를 신청했습니다. §7(30초)");
        Notify.sound(to, SoundEvents.NOTE_BLOCK_BELL.value(), 0.8F, 1.2F);
        String fromName = Social.nameOf(from);
        UUID fromId = from.getUUID();
        Social.ask(to, () -> new DialogForm("§6⇄ §f" + fromName, "§f거래를 신청했습니다.\n§7수락하면 둘에게 거래 창이 열립니다 (둘 다 준비하면 맞바꿈).")
                .choice("§2⇄ 거래 수락", DialogForm.OK).choice("§4거절", DialogForm.BYE), sel -> {
            Object[] q = PENDING.get(to.getUUID());
            if (q == null || !q[0].equals(fromId) || (long) q[1] < Tasks.now()) return;
            PENDING.remove(to.getUUID());
            ServerPlayer f = to.level().getServer().getPlayerList().getPlayer(fromId);
            if (sel != 0) {
                if (sel >= 1 && f != null) Notify.say(f, "§7" + Social.nameOf(to) + " 님이 거래를 거절했습니다.");
                return;
            }
            if (f == null) {
                Notify.say(to, "§7" + fromName + " 님이 나가서 거래하지 못했습니다.");
                return;
            }
            if (trading(f) || trading(to)) {
                Notify.say(to, "§c이미 다른 거래 중입니다.");
                return;
            }
            start(f, to);
        });
    }

    static void start(ServerPlayer a, ServerPlayer b) {
        Session s = new Session();
        s.srv = a.level().getServer();
        s.who[0] = a.getUUID();
        s.who[1] = b.getUUID();
        s.name[0] = Social.nameOf(a);
        s.name[1] = Social.nameOf(b);
        ACTIVE.put(a.getUUID(), s);
        ACTIVE.put(b.getUUID(), s);
        for (ServerPlayer p : List.of(a, b)) {
            mmorpg.fabric.ui.Forms.close(p);
            p.closeContainer();
        }
        s.gui[0] = new TradeGui(a, s, 0);
        s.gui[1] = new TradeGui(b, s, 1);
        s.gui[0].open();
        s.gui[1].open();
        for (ServerPlayer p : List.of(a, b)) Notify.sound(p, SoundEvents.CHEST_OPEN, 0.5F, 1.3F);
    }

    // ------------------------------------------------------------ 바꾸기 · 끝

    static ServerPlayer player(Session s, int side) {
        return s.srv == null ? null : s.srv.getPlayerList().getPlayer(s.who[side]);
    }

    static void changed(Session s) {
        s.ready[0] = s.ready[1] = false;
        refresh(s);
    }

    static void refresh(Session s) {
        for (TradeGui g : s.gui) if (g != null && g.isOpen()) g.draw();
    }

    /** 취소: 올린 것을 돌려주고 두 창을 닫음 */
    static void cancel(Session s, UUID by, String why) {
        if (s.over) return;
        s.over = true;
        for (int i = 0; i < 2; i++) {
            ACTIVE.remove(s.who[i]);
            ServerPlayer p = player(s, i);
            for (ItemStack st : s.offer[i]) giveBack(p, st);
            s.offer[i].clear();
            if (p != null) {
                if (s.gui[i] != null && s.gui[i].isOpen()) s.gui[i].close();
                Notify.say(p, why);
            }
        }
    }

    private static void giveBack(ServerPlayer p, ItemStack st) {
        if (p == null || st.isEmpty()) {
            if (!st.isEmpty()) Mmorpg.LOG.warn("[mmorpg] trade: owner offline, item lost {}", st);
            return;
        }
        p.getInventory().placeItemBackInInventory(st);
    }

    /** 둘 다 준비: 골드 · 빈 칸을 보고 맞바꿈 */
    static void complete(Session s) {
        if (s.over) return;
        ServerPlayer a = player(s, 0), b = player(s, 1);
        if (a == null || b == null) {
            cancel(s, null, "§7상대가 없어 거래가 취소되었습니다.");
            return;
        }
        for (int i = 0; i < 2; i++) {
            ServerPlayer p = i == 0 ? a : b;
            if (Wallet.total(p, Economy.Kind.GOLD) < s.gold[i]) {
                s.ready[0] = s.ready[1] = false;
                for (ServerPlayer q : List.of(a, b)) Notify.say(q, "§c" + s.name[i] + " 님의 골드가 모자랍니다 §7(" + s.gold[i] + " 골드)");
                refresh(s);
                return;
            }
            ServerPlayer other = i == 0 ? b : a;
            if (free(other) < s.offer[i].size()) {
                s.ready[0] = s.ready[1] = false;
                for (ServerPlayer q : List.of(a, b)) Notify.say(q, "§c" + Social.nameOf(other) + " 님의 가방에 빈 칸이 모자랍니다 §7(" + s.offer[i].size() + "칸)");
                refresh(s);
                return;
            }
        }
        if (!Wallet.pay(a, Economy.Kind.GOLD, s.gold[0])) return;
        if (!Wallet.pay(b, Economy.Kind.GOLD, s.gold[1])) {
            Wallet.give(a, Economy.Kind.GOLD, s.gold[0]);
            return;
        }
        s.over = true;
        Wallet.give(b, Economy.Kind.GOLD, s.gold[0]);
        Wallet.give(a, Economy.Kind.GOLD, s.gold[1]);
        StringBuilder log = new StringBuilder();
        for (int i = 0; i < 2; i++) {
            ServerPlayer to = i == 0 ? b : a;
            for (ItemStack st : s.offer[i]) {
                log.append(s.name[i]).append("→").append(Social.nameOf(to)).append(' ').append(st.getCount()).append('x').append(st.getHoverName().getString()).append("; ");
                to.getInventory().placeItemBackInInventory(st);
            }
            s.offer[i].clear();
        }
        Mmorpg.LOG.info("[mmorpg] trade {} <-> {}: gold {} / {}; {}", s.name[0], s.name[1], s.gold[0], s.gold[1], log);
        for (int i = 0; i < 2; i++) {
            ACTIVE.remove(s.who[i]);
            ServerPlayer p = i == 0 ? a : b;
            if (s.gui[i] != null && s.gui[i].isOpen()) s.gui[i].close();
            Notify.say(p, "§6⇄ " + s.name[1 - i] + " 님과 거래했습니다!");
            Notify.sound(p, SoundEvents.PLAYER_LEVELUP, 0.5F, 1.8F);
            if (p.level() instanceof net.minecraft.server.level.ServerLevel lv) {
                lv.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1.2, p.getZ(), 14, 0.4, 0.5, 0.4, 0.02);
            }
        }
    }

    /** 시험: 창 없이 a 의 아이템 · b 의 골드를 올리고 둘 다 준비 → 맞바꿈 (끝났으면 true) */
    public static boolean testSwap(ServerPlayer a, ServerPlayer b, int slotA, long goldB) {
        Session s = new Session();
        s.srv = a.level().getServer();
        s.who[0] = a.getUUID();
        s.who[1] = b.getUUID();
        s.name[0] = Social.nameOf(a);
        s.name[1] = Social.nameOf(b);
        ItemStack st = a.getInventory().getItem(slotA);
        if (!st.isEmpty()) {
            s.offer[0].add(st.copy());
            a.getInventory().setItem(slotA, ItemStack.EMPTY);
        }
        s.gold[1] = goldB;
        s.ready[0] = s.ready[1] = true;
        complete(s);
        if (!s.over) cancel(s, null, "§7시험 취소");
        return s.over && s.offer[0].isEmpty();
    }

    /** 가방 (36칸) 의 빈 칸 수 */
    static int free(ServerPlayer p) {
        int n = 0;
        Inventory inv = p.getInventory();
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) if (inv.getItem(i).isEmpty()) n++;
        return n;
    }

    // ------------------------------------------------------------ 창

    static final class TradeGui extends SimpleGui {
        final ServerPlayer sp;
        final Session s;
        final int side;
        private final ItemStack[] mirrored = new ItemStack[36];
        private int ticks;

        TradeGui(ServerPlayer sp, Session s, int side) {
            super(MenuType.GENERIC_9x6, sp, true);
            this.sp = sp;
            this.s = s;
            this.side = side;
            setLockPlayerInventory(true);
            String title = "거래 ⇄ " + s.name[1 - side];
            setTitle(VanillaClients.isVanilla(sp) ? VanillaGui.containerTitle(6, title) : Component.literal(title));
            draw();
        }

        static int invIndex(int slot) {
            return slot < 9 ? 54 + 27 + slot : 54 + slot - 9;
        }

        void draw() {
            for (int i = 0; i < 54; i++) clearSlot(i);
            int me = side, you = 1 - side;
            set(0, 0, VanillaGui.named(UiIcons.of("person"), "§e나의 제안", List.of("§7가방의 아이템을 누르면 올림", "§7올린 것을 누르면 돌려받음")), null);
            set(0, 5, VanillaGui.named(UiIcons.of("person"), "§b" + s.name[you] + " 님의 제안", List.of("§7보기만 (상대가 올림)")), null);
            set(0, 8, VanillaGui.named(UiIcons.of("deny"), "§c거래 취소", List.of("§7올린 것은 돌려받음")), left(() -> cancel(s, sp.getUUID(), "§7거래가 취소되었습니다.")));
            for (int r = 1; r <= 4; r++) set(r, 4, VanillaGui.ui("pane", " ", List.of()), null);
            for (int i = 0; i < OFFER; i++) {
                int r = 1 + i / 4, c = i % 4;
                int idx = i;
                if (i < s.offer[me].size()) {
                    set(r, c, s.offer[me].get(i).copy(), left(() -> take(idx)));
                }
                if (i < s.offer[you].size()) set(r, 5 + c, s.offer[you].get(i).copy(), null);
            }
            // 줄 5: 골드 · 준비 · 확정
            set(5, 0, VanillaGui.named(UiIcons.of("price_tag"), "§6내 골드 §f" + s.gold[me], List.of("§7좌클릭 +10 · 우클릭 +1", "§7Shift + 좌클릭 +100 · Shift + 우클릭 0으로",
                    "§8가진 골드 " + Wallet.total(sp, Economy.Kind.GOLD))), (ix, type, a, g) -> gold(type));
            set(5, 8, VanillaGui.named(UiIcons.of("price_tag"), "§6" + s.name[you] + " 님 골드 §f" + s.gold[you], List.of("§7보기만")), null);
            set(5, 2, readyIcon(s.ready[me], "나"), left(() -> {
                s.ready[me] = !s.ready[me];
                Notify.sound(sp, SoundEvents.UI_BUTTON_CLICK.value(), 0.6F, s.ready[me] ? 1.6F : 1.0F);
                if (s.ready[0] && s.ready[1]) complete(s);
                else refresh(s);
            }));
            set(5, 6, readyIcon(s.ready[you], s.name[you]), null);
            set(5, 4, VanillaGui.named(UiIcons.of("strongbox"), s.ready[0] && s.ready[1] ? "§a거래!" : "§f둘 다 준비하면 맞바꿈",
                    List.of("§7나: " + (s.ready[me] ? "§a준비" : "§7아직"), "§7" + s.name[you] + ": " + (s.ready[you] ? "§a준비" : "§7아직"),
                            "§8무엇이든 바뀌면 준비가 풀립니다")), null);
            mirrorBag();
        }

        private ItemStack readyIcon(boolean on, String who) {
            ItemStack st = VanillaGui.ui(on ? "lock" : "gift", (on ? "§a✔ 준비됨 " : "§7준비 ") + "§8(" + who + ")",
                    List.of(on ? "§7다시 누르면 풂" : "§e누르면 준비 (둘 다 준비하면 맞바꿈)"));
            if (on) st.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            return st;
        }

        private void set(int r, int c, ItemStack icon, GuiElement.ClickCallback cb) {
            setSlot(r * 9 + c, new SimpleGuiElement(icon, cb == null ? GuiElement.EMPTY_CALLBACK : cb));
        }

        private static GuiElement.ClickCallback left(Runnable run) {
            return (ix, type, a, g) -> {
                if (type.isLeft) run.run();
            };
        }

        private void gold(ClickType type) {
            long have = Wallet.total(sp, Economy.Kind.GOLD);
            long cur = s.gold[side];
            long next = type.shift && type.isRight ? 0 : cur + (type.shift ? 100 : type.isRight ? 1 : 10);
            next = Math.max(0, Math.min(have, next));
            if (next == cur) return;
            s.gold[side] = next;
            changed(s);
        }

        /** 가방 칸을 누름: 그 아이템 (한 무더기) 을 올림 */
        private void offer(int slot) {
            if (s.over) return;
            if (slot == mmorpg.fabric.gear.Equipment.SLOT && mmorpg.fabric.gear.Equipment.locked(sp)) {
                Notify.notify(sp, "§7장착한 무기는 장비 칸에서 먼저 빼세요", 50);
                return;
            }
            if (s.offer[side].size() >= OFFER) {
                Notify.notify(sp, "§7한 번에 " + OFFER + "칸까지", 40);
                return;
            }
            ItemStack st = sp.getInventory().getItem(slot);
            if (st.isEmpty()) return;
            s.offer[side].add(st.copy());
            sp.getInventory().setItem(slot, ItemStack.EMPTY);
            sp.getInventory().setChanged();
            Notify.sound(sp, SoundEvents.ITEM_PICKUP, 0.4F, 1.4F);
            changed(s);
        }

        /** 올린 것을 돌려받음 */
        private void take(int i) {
            if (s.over || i >= s.offer[side].size()) return;
            ItemStack st = s.offer[side].get(i);
            if (free(sp) == 0) {
                Notify.notify(sp, "§7가방에 빈 칸이 없습니다", 40);
                return;
            }
            s.offer[side].remove(i);
            sp.getInventory().placeItemBackInInventory(st);
            changed(s);
        }

        private void mirrorBag() {
            Inventory inv = sp.getInventory();
            for (int i = 0; i < 36; i++) mirror(inv, i);
        }

        private void mirror(Inventory inv, int i) {
            ItemStack st = inv.getItem(i);
            mirrored[i] = st.copy();
            int slot = i;
            setSlot(invIndex(i), new SimpleGuiElement(st.copy(), (ix, type, a, g) -> {
                if (type.isLeft || type.isRight) offer(slot);
            }));
        }

        @Override
        public void onTick() {
            if (++ticks % 5 != 0) return;
            Inventory inv = sp.getInventory();
            for (int i = 0; i < 36; i++) if (mirrored[i] == null || !ItemStack.matches(inv.getItem(i), mirrored[i])) mirror(inv, i);
        }

        @Override
        public void onClose() {
            if (!s.over) cancel(s, sp.getUUID(), "§7" + Social.nameOf(sp) + " 님이 창을 닫아 거래가 취소되었습니다.");
        }
    }

    // ------------------------------------------------------------ 명령

    static void register(CommandDispatcher<CommandSourceStack> d) {
        for (String name : List.of("거래", "trade")) {
            d.register(Commands.literal(name).executes(c -> {
                Notify.say(c.getSource().getPlayerOrException(), "§7/거래 이름 §8— §7또는 그 사람을 §fShift + 우클릭 §7→ 거래 신청");
                return 1;
            }).then(Commands.argument("name", StringArgumentType.greedyString()).executes(c -> {
                ServerPlayer sp = c.getSource().getPlayerOrException();
                ServerPlayer to = Social.find(sp, StringArgumentType.getString(c, "name"));
                if (to != null) request(sp, to);
                return 1;
            })));
        }
    }
}
