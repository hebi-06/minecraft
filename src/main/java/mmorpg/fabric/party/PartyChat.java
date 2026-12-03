package mmorpg.fabric.party;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.vanilla.VanillaPartyHud;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.objects.PlayerSprite;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * 2026-12-03 파티 채팅 (사용자 "파티 챗도 구현하고 싶음"): 접속한 파티원에게만 가는 채팅.
 * <ul>
 * <li>/p 메시지 · /ㅍ 메시지 · /파티챗 메시지 · /파티 말 메시지 — 한 줄</li>
 * <li>/p · /ㅍ (메시지 없이) · /파티 채팅 — 파티 채팅 켬 / 끔: 켜면 그냥 치는 채팅이 모두 파티원에게만 (ServerMessageEvents — 모두에게는 가지 않음).
 * 접속 중에만 기억 · 파티에서 빠지면 저절로 꺼짐</li>
 * <li>줄 모양: 파티 표시 (초록 말풍선) · 말한 사람 머리 (스킨) · 파티장 왕관 · 이름 (파티장 금빛 · 파티원 초록) : 말 (옅은 초록빛 흰색). 이름을 누르면 채팅 칸에 "/p "</li>
 * <li>파티 창 (VanillaPartyHud): 말한 파티원의 머리 틀 오른쪽 위에 말풍선 3초</li>
 * <li>서버 기록 (콘솔): [party-chat] #파티 이름: 말</li>
 * </ul>
 */
public final class PartyChat {
    private PartyChat() {}

    /** 한 줄 길이 (바닐라 채팅과 같음) · 말풍선 틱 */
    static final int MAX_LEN = 256;
    static final int TALK_TICKS = 60;
    static final int TAG = 0x6FE08A, LEADER = 0xFFCC52, NAME = 0x9FF2B5, COLON = 0x6F9A7C, TEXT = 0xE2F7E6;

    /** 파티 채팅을 켠 사람 (그냥 치는 채팅이 파티원에게만) */
    private static final Set<UUID> MODE = ConcurrentHashMap.newKeySet();
    /** 마지막으로 파티 채팅을 한 틱 (말풍선) */
    private static final Map<UUID, Long> LAST = new ConcurrentHashMap<>();

    /** 시험용: 마지막 배달 — 보낸 사람 · 받은 사람 · 말 */
    public record Delivery(UUID from, List<UUID> to, String text) {}

    private static volatile Delivery last;

    static void init() {
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) -> onChat(message.signedContent(), sender));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, s) -> {
            MODE.remove(handler.player.getUUID());
            LAST.remove(handler.player.getUUID());
        });
        Parties.CHANGED.add(party -> {
            // 파티에서 빠진 사람 · 흩어진 파티: 파티 채팅을 끔 (다음 말이 모두에게 새지 않게 — 끈 것을 알림)
            for (UUID id : List.copyOf(MODE)) {
                if (Parties.of(id) != null) continue;
                MODE.remove(id);
                ServerPlayer p = PartySystem.player(PartySystem.serverOrNull(), id);
                PartySystem.say(p, "§7파티에서 빠져 파티 채팅을 껐습니다. §8(이제 채팅은 모두에게)");
            }
        });
    }

    /** 파티 채팅을 켰는지 */
    public static boolean mode(ServerPlayer sp) {
        return sp != null && MODE.contains(sp.getUUID());
    }

    /** 켬 / 끔 (파티가 없으면 켜지 않음) */
    public static void toggle(ServerPlayer sp) {
        if (MODE.remove(sp.getUUID())) {
            PartySystem.say(sp, "§7파티 채팅을 껐습니다. §8(이제 채팅은 모두에게 — 다시 켜기: /p)");
            Notify.notify(sp, "§7파티 채팅 끔", 40);
            return;
        }
        if (Parties.of(sp) == null) {
            PartySystem.say(sp, "§c파티에 있지 않습니다. §7(/파티 로 파티를 만들 수 있습니다)");
            return;
        }
        MODE.add(sp.getUUID());
        PartySystem.say(sp, "§a파티 채팅을 켰습니다. §7그냥 치는 채팅이 파티원에게만 갑니다 §8(끄기: /p · 한 줄만: /p 메시지)");
        Notify.notify(sp, "§a파티 채팅 켬 §7— 채팅이 파티원에게만", 50);
    }

    /** 일반 채팅 (ServerMessageEvents): 파티 채팅을 켰으면 파티원에게만 보내고 false (모두에게 보내지 않음) */
    public static boolean onChat(String text, ServerPlayer sender) {
        if (sender == null || !MODE.contains(sender.getUUID())) return true;
        if (Parties.of(sender) == null) {
            MODE.remove(sender.getUUID());
            PartySystem.say(sender, "§c파티가 없어 보내지 않았습니다. §7파티 채팅을 껐습니다 — 다시 치면 모두에게 갑니다.");
            return false;
        }
        send(sender, text);
        return false;
    }

    /** 파티원에게 한 줄 (보냈으면 true) */
    public static boolean send(ServerPlayer sender, String raw) {
        Parties.Party party = Parties.of(sender);
        if (party == null) {
            PartySystem.say(sender, "§c파티에 있지 않습니다. §7(/파티 로 파티를 만들 수 있습니다)");
            return false;
        }
        String text = clean(raw);
        if (text.isEmpty()) return false;
        Component line = line(sender.getUUID(), sender.getPlainTextName(), sender.getUUID().equals(party.leader()), text);
        List<UUID> to = new ArrayList<>();
        for (ServerPlayer p : Parties.online(sender.level().getServer(), party)) {
            p.sendSystemMessage(line);
            to.add(p.getUUID());
        }
        LAST.put(sender.getUUID(), Tasks.now());
        last = new Delivery(sender.getUUID(), List.copyOf(to), text);
        Mmorpg.LOG.info("[party-chat] #{} {}: {}", party.id, sender.getPlainTextName(), text);
        return true;
    }

    /** 말풍선 (파티 창): 이 사람이 TALK_TICKS 안에 파티 채팅을 했는지 */
    public static boolean talking(UUID id) {
        Long t = LAST.get(id);
        return t != null && Tasks.now() - t < TALK_TICKS;
    }

    /** 서식 (§ 와 뒤 한 글자) 을 빼고 앞뒤 빈칸을 자르고 길이를 줄임 */
    static String clean(String raw) {
        if (raw == null) return "";
        String s = raw.replaceAll("§.?", "").strip();
        return s.length() > MAX_LEN ? s.substring(0, MAX_LEN) : s;
    }

    /** 채팅 줄: 파티 표시 · 머리 · (파티장 왕관) · 이름 : 말 — 이름 · 표시를 누르면 채팅 칸에 "/p " */
    public static Component line(UUID id, String name, boolean leader, String text) {
        Style reply = Style.EMPTY.withClickEvent(new ClickEvent.SuggestCommand("/p "))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("§a파티 채팅 §7— 눌러서 답하기 (/p 메시지)")));
        MutableComponent c = Component.empty();
        String icon = VanillaPartyHud.glyph("chat_icon");
        Style font = Style.EMPTY.withFont(new FontDescription.Resource(Mmorpg.rpg("party"))).withColor(0xFFFFFF);
        if (!icon.isEmpty()) c.append(Component.literal(icon).withStyle(font.withClickEvent(reply.getClickEvent()).withHoverEvent(reply.getHoverEvent())));
        else c.append(Component.literal("[파티]").withStyle(reply.withColor(TAG)));
        c.append(Component.literal(" "));
        c.append(Component.object(new PlayerSprite(ResolvableProfile.createUnresolved(id), true)));
        c.append(Component.literal(" "));
        String crown = leader ? VanillaPartyHud.glyph("crown") : "";
        if (!crown.isEmpty()) c.append(Component.literal(crown).withStyle(font));
        c.append(Component.literal(name).withStyle(reply.withColor(leader ? LEADER : NAME)));
        c.append(Component.literal(": ").withStyle(Style.EMPTY.withColor(COLON)));
        c.append(Component.literal(text).withStyle(Style.EMPTY.withColor(TEXT)));
        return c;
    }

    // ------------------------------------------------------------ 명령

    static void register(CommandDispatcher<CommandSourceStack> d) {
        for (String name : List.of("p", "ㅍ", "파티챗")) {
            d.register(Commands.literal(name).executes(c -> run(c, ""))
                    .then(Commands.argument("message", StringArgumentType.greedyString()).executes(c -> run(c, StringArgumentType.getString(c, "message")))));
        }
    }

    private static int run(CommandContext<CommandSourceStack> c, String msg) throws CommandSyntaxException {
        ServerPlayer sp = c.getSource().getPlayerOrException();
        try {
            if (msg == null || msg.isBlank()) toggle(sp);
            else send(sp, msg);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] party chat", e);
            PartySystem.say(sp, "§c오류: " + e);
        }
        return 1;
    }

    // ------------------------------------------------------------ 시험용

    /** 시험용: 마지막 배달 */
    public static Delivery lastDelivery() {
        return last;
    }

    /** 시험용 · 사진: 정한 사람이 말한 줄을 to 에게만 (파티 없이 — VanillaProbe) */
    public static void testLine(ServerPlayer to, UUID from, String name, boolean leader, String text) {
        to.sendSystemMessage(line(from, name, leader, text));
        LAST.put(from, Tasks.now());
    }

    /** 시험용: 켬 / 끔 기록을 지움 */
    public static void testReset(ServerPlayer sp) {
        MODE.remove(sp.getUUID());
        LAST.remove(sp.getUUID());
    }
}
