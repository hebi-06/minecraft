package mmorpg.fabric.social;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.serialization.Codec;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.ui.DialogForm;
import mmorpg.fabric.ui.MenuForm;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 2026-12-24 친구 (사용자 피드백 "쉬프트 우클릭으로 상대 플레이어 정보 보고 친추 …"): 서로 수락한 친구 목록 (플레이어마다 저장 — 이름은 마지막으로 본 이름).
 * <ul>
 * <li>친구 신청: Shift + 우클릭 창 (PlayerMenu) · /친구 추가 이름 → 상대 화면에 수락 · 거절 (60초). 수락하면 둘 다 목록에 넣음</li>
 * <li>/친구: 친구 목록 (접속한 친구 먼저 — 누르면 그 친구 창: 결투 · 파티 · 거래 · 삭제). /친구 삭제 이름</li>
 * <li>친구가 들어오면 알림 · 들어올 때 접속한 친구 수</li>
 * </ul>
 */
public final class Friends {
    private Friends() {}

    /** 친구 수 상한 */
    static final int MAX = 50;
    static final int REQUEST_TICKS = 1200;

    /** 저장: "uuid|이름" 목록 */
    public static AttachmentType<List<String>> TYPE;
    /** 받은 신청: 받는 사람 → (보낸 사람, 끝나는 틱) */
    private static final Map<UUID, Object[]> PENDING = new ConcurrentHashMap<>();

    static void init() {
        TYPE = AttachmentRegistry.create(Mmorpg.id("friends"), b -> b.persistent(Codec.STRING.listOf()).copyOnDeath().initializer(List::of));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> Tasks.later(40, () -> joined(handler.player)));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> PENDING.remove(handler.player.getUUID()));
    }

    // ------------------------------------------------------------ 목록

    /** 친구 (uuid → 이름, 넣은 차례) */
    public static Map<UUID, String> of(ServerPlayer sp) {
        Map<UUID, String> out = new LinkedHashMap<>();
        List<String> raw = sp.getAttachedOrElse(TYPE, List.of());
        for (String s : raw) {
            int i = s.indexOf('|');
            if (i <= 0) continue;
            try {
                out.put(UUID.fromString(s.substring(0, i)), s.substring(i + 1));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return out;
    }

    private static void save(ServerPlayer sp, Map<UUID, String> m) {
        List<String> raw = new ArrayList<>();
        for (Map.Entry<UUID, String> e : m.entrySet()) raw.add(e.getKey() + "|" + e.getValue());
        sp.setAttached(TYPE, List.copyOf(raw));
    }

    public static boolean isFriend(ServerPlayer sp, UUID other) {
        return of(sp).containsKey(other);
    }

    static void add(ServerPlayer sp, ServerPlayer other) {
        Map<UUID, String> m = of(sp);
        m.put(other.getUUID(), Social.nameOf(other));
        save(sp, m);
    }

    /** 둘 사이 친구를 지움 (상대가 접속해 있으면 상대 목록에서도) */
    public static void remove(MinecraftServer s, ServerPlayer sp, UUID other) {
        Map<UUID, String> m = of(sp);
        String name = m.remove(other);
        save(sp, m);
        ServerPlayer o = s.getPlayerList().getPlayer(other);
        if (o != null) {
            Map<UUID, String> om = of(o);
            if (om.remove(sp.getUUID()) != null) save(o, om);
        }
        Notify.say(sp, "§7" + (name == null ? "그 사람" : name) + " 님을 친구에서 지웠습니다.");
    }

    // ------------------------------------------------------------ 신청

    /** 친구 신청 (Shift + 우클릭 창 · /친구 추가) */
    public static void request(ServerPlayer from, ServerPlayer to) {
        if (from == to) return;
        if (isFriend(from, to.getUUID())) {
            Notify.say(from, "§7" + Social.nameOf(to) + " 님은 이미 친구입니다.");
            return;
        }
        if (of(from).size() >= MAX) {
            Notify.say(from, "§c친구는 " + MAX + "명까지입니다.");
            return;
        }
        Object[] p = PENDING.get(to.getUUID());
        if (p != null && (long) p[1] > Tasks.now() && !p[0].equals(from.getUUID())) {
            Notify.say(from, "§7" + Social.nameOf(to) + " 님이 다른 친구 신청에 답하는 중입니다. 잠시 뒤에 다시.");
            return;
        }
        // 상대가 먼저 나에게 신청했으면 바로 맺음
        Object[] mine = PENDING.get(from.getUUID());
        if (mine != null && mine[0].equals(to.getUUID()) && (long) mine[1] > Tasks.now()) {
            PENDING.remove(from.getUUID());
            befriend(from, to);
            return;
        }
        PENDING.put(to.getUUID(), new Object[] {from.getUUID(), Tasks.now() + REQUEST_TICKS});
        Notify.say(from, "§a♥ " + Social.nameOf(to) + " 님에게 친구 신청을 보냈습니다.");
        Notify.sound(to, SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8F, 1.4F);
        String fromName = Social.nameOf(from);
        UUID fromId = from.getUUID();
        Social.ask(to, () -> new DialogForm("§a♥ §f" + fromName, "§f친구 신청이 왔습니다.\n§7수락하면 서로 친구 목록에 들어갑니다 (/친구).")
                .choice("§2♥ 친구 수락", DialogForm.OK).choice("§4거절", DialogForm.BYE), sel -> {
            Object[] q = PENDING.get(to.getUUID());
            if (q == null || !q[0].equals(fromId)) return;
            PENDING.remove(to.getUUID());
            ServerPlayer f = to.level().getServer().getPlayerList().getPlayer(fromId);
            if (sel != 0) {
                if (sel >= 1 && f != null) Notify.say(f, "§7" + Social.nameOf(to) + " 님이 친구 신청을 거절했습니다.");
                return;
            }
            if (f == null) {
                Notify.say(to, "§7" + fromName + " 님이 나가서 친구를 맺지 못했습니다.");
                return;
            }
            befriend(f, to);
        });
    }

    /** 시험: 바로 친구로 */
    public static void testBefriend(ServerPlayer a, ServerPlayer b) {
        befriend(a, b);
    }

    private static void befriend(ServerPlayer a, ServerPlayer b) {
        add(a, b);
        add(b, a);
        for (ServerPlayer[] po : new ServerPlayer[][] {{a, b}, {b, a}}) {
            Notify.say(po[0], "§a♥ " + Social.nameOf(po[1]) + " 님과 친구가 되었습니다! §7(/친구)");
            Notify.sound(po[0], SoundEvents.PLAYER_LEVELUP, 0.5F, 1.6F);
        }
    }

    // ------------------------------------------------------------ 접속 알림

    private static void joined(ServerPlayer sp) {
        if (sp.isRemoved()) return;
        MinecraftServer s = sp.level().getServer();
        int online = 0;
        Map<UUID, String> mine = of(sp);
        boolean renamed = false;
        for (Map.Entry<UUID, String> e : mine.entrySet()) {
            ServerPlayer f = s.getPlayerList().getPlayer(e.getKey());
            if (f == null) continue;
            online++;
            if (isFriend(f, sp.getUUID())) Notify.say(f, "§a♥ 친구 " + Social.nameOf(sp) + " 님이 들어왔습니다.");
            if (!Social.nameOf(f).equals(e.getValue())) {
                e.setValue(Social.nameOf(f));
                renamed = true;
            }
        }
        if (renamed) save(sp, mine);
        if (online > 0) Notify.say(sp, "§a♥ 접속한 친구 " + online + "명 §7(/친구)");
    }

    // ------------------------------------------------------------ 창 · 명령

    /** /친구 — 친구 목록 (접속한 친구 먼저) */
    public static void openList(ServerPlayer sp) {
        MinecraftServer s = sp.level().getServer();
        Map<UUID, String> m = of(sp);
        List<UUID> ids = new ArrayList<>(m.keySet());
        ids.sort((x, y) -> Boolean.compare(s.getPlayerList().getPlayer(y) != null, s.getPlayerList().getPlayer(x) != null));
        StringBuilder body = new StringBuilder(m.isEmpty() ? "§7아직 친구가 없습니다.\n§f다른 플레이어를 Shift + 우클릭 §7→ 친구 신청" : "§7누르면 그 친구에게 할 일");
        MenuForm form = new MenuForm("§a♥ 친구 §7(" + m.size() + "/" + MAX + ")", body.toString());
        for (UUID id : ids) {
            ServerPlayer f = s.getPlayerList().getPlayer(id);
            form.button((f != null ? "§a● §f" : "§8○ §7") + m.get(id) + (f != null ? " §8· §7Lv." + f.experienceLevel : " §8(접속 안 함)"));
        }
        form.button("§7닫기", DialogForm.BYE);
        form.show(sp, sel -> {
            if (sel < 0 || sel >= ids.size()) return;
            UUID id = ids.get(sel);
            ServerPlayer f = s.getPlayerList().getPlayer(id);
            if (f == null) {
                new MenuForm("§a♥ " + m.get(id), "§7지금 접속하지 않았습니다.").button("§4친구 삭제", DialogForm.BYE).button("§7돌아가기").show(sp, k -> {
                    if (k == 0) remove(s, sp, id);
                    else if (k == 1) openList(sp);
                });
                return;
            }
            PlayerMenu.open(sp, f);
        });
    }

    static void register(CommandDispatcher<CommandSourceStack> d) {
        for (String name : List.of("친구", "friend")) {
            d.register(Commands.literal(name).executes(c -> {
                openList(c.getSource().getPlayerOrException());
                return 1;
            }).then(Commands.literal("추가").then(Commands.argument("name", StringArgumentType.greedyString()).executes(c -> {
                ServerPlayer sp = c.getSource().getPlayerOrException();
                ServerPlayer to = Social.find(sp, StringArgumentType.getString(c, "name"));
                if (to != null) request(sp, to);
                return 1;
            }))).then(Commands.literal("삭제").then(Commands.argument("name", StringArgumentType.greedyString()).executes(c -> {
                ServerPlayer sp = c.getSource().getPlayerOrException();
                String want = StringArgumentType.getString(c, "name").trim();
                for (Map.Entry<UUID, String> e : of(sp).entrySet()) {
                    if (e.getValue().equalsIgnoreCase(want)) {
                        remove(sp.level().getServer(), sp, e.getKey());
                        return 1;
                    }
                }
                Notify.say(sp, "§c친구 목록에 '" + want + "' 님이 없습니다.");
                return 1;
            }))));
        }
    }
}
