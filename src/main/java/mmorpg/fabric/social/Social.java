package mmorpg.fabric.social;

import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.ui.DialogForm;
import mmorpg.fabric.ui.Forms;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * 2026-12-24 사람 사이 (사용자 피드백 "쉬프트 우클릭으로 상대 플레이어 정보 보고 친추 및 pvp 신청 파티 신청 가능하게" · "/거래로 거래 할 수 있게"):
 * 친구 ({@link Friends}) · 플레이어 창 ({@link PlayerMenu} — Shift + 우클릭) · 거래 ({@link Trades} — /거래).
 */
public final class Social {
    private Social() {}

    public static void init() {
        Friends.init();
        PlayerMenu.init();
        Trades.init();
        CommandRegistrationCallback.EVENT.register((d, access, env) -> {
            Friends.register(d);
            Trades.register(d);
        });
    }

    public static String nameOf(ServerPlayer p) {
        return p.getPlainTextName();
    }

    /** 이름으로 접속한 사람 (똑같은 이름 → 그 이름으로 시작하는 사람이 하나). 못 찾으면 알리고 null */
    static ServerPlayer find(ServerPlayer self, String name) {
        String low = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        List<ServerPlayer> pre = new ArrayList<>();
        for (ServerPlayer p : self.level().getServer().getPlayerList().getPlayers()) {
            String n = nameOf(p).toLowerCase(Locale.ROOT);
            if (n.equals(low)) return p == self ? none(self, "§c자기 자신입니다.") : p;
            if (!low.isEmpty() && n.startsWith(low) && p != self) pre.add(p);
        }
        if (pre.size() == 1) return pre.get(0);
        return none(self, pre.isEmpty() ? "§c'" + name + "' 님을 찾을 수 없습니다." : "§c'" + name + "' 로 시작하는 사람이 여럿입니다.");
    }

    private static ServerPlayer none(ServerPlayer self, String why) {
        Notify.say(self, why);
        return null;
    }

    /** 받는 사람 화면에 묻는 창 (다른 창이 열려 있으면 닫힐 때까지 기다림 — 30초까지) */
    static void ask(ServerPlayer to, Supplier<DialogForm> form, IntConsumer answer) {
        ask(to, form, answer, 0);
    }

    private static void ask(ServerPlayer to, Supplier<DialogForm> form, IntConsumer answer, int tries) {
        if (to.isRemoved()) return;
        if (Forms.isOpen(to) || to.containerMenu != to.inventoryMenu) {
            if (tries > 120) return;
            Tasks.later(5, () -> {
                ServerPlayer t = to.level().getServer().getPlayerList().getPlayer(to.getUUID());
                if (t != null) ask(t, form, answer, tries + 1);
            });
            return;
        }
        form.get().show(to, answer);
    }
}
