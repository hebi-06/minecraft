package mmorpg.fabric.party;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import mmorpg.fabric.BedrockText;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Props;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.ui.DialogForm;
import mmorpg.fabric.ui.Forms;
import mmorpg.fabric.ui.MenuForm;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-03 파티 (사용자 "파티 시스템을 만들고 … 파티는 왼쪽에 체력하고 닉네임 플레이어 머리 스킨이 보이게"): 명령 · 초대 · 파티 창.
 * <ul>
 * <li>/파티 닉네임 (/party): 초대 → 받은 사람 화면 아래 대화창에 수락 · 거절 (PARTY.inviteTicks 안에 답이 없으면 취소). /파티 수락 · /파티 거절 로도 답함.
 * 파티가 없으면 초대한 사람이 파티장, 파티가 있으면 파티장만 초대 (자리는 PARTY.max — 4)</li>
 * <li>/파티 만 치면 파티 창 (파티원 · 체력, 초대하기 · 파티장 넘기기 · 내보내기 · 나가기 · 해산, 받은 초대 · 초대 받지 않기)</li>
 * <li>/파티 나가기 · 추방 닉네임 · 위임 닉네임 · 해산 · 차단 (초대 받지 않기 — 다시 치면 받기) · 목록</li>
 * <li>/파티 채팅 (켬 / 끔) · /파티 말 메시지 — 파티 채팅 ({@link PartyChat} — /p · /ㅍ · /파티챗)</li>
 * <li>회복 · 보호막 · 버프는 자기 자신과 파티원에게만 (RuneKit.canAssist — 결투 규칙과 함께). 사냥 경험치는 나누지 않음.
 * 보스는 도전한 사람의 파티만 함께 싸움 (Bosses — 피해 · 대상 · 보상 · 기여도)</li>
 * </ul>
 */
public final class PartySystem {
    private PartySystem() {}

    static final int INVITE = (int) Parties.PARTY.numOr("inviteTicks", 600);
    static final int RETRY = (int) Parties.PARTY.numOr("retryTicks", 200);
    static final String BLOCK_KEY = "rpg:party_block";

    static final Set<String> ACCEPT_WORDS = Set.of("수락", "accept", "yes");
    static final Set<String> DECLINE_WORDS = Set.of("거절", "decline", "no");
    static final Set<String> LEAVE_WORDS = Set.of("나가기", "leave", "탈퇴", "나감");
    static final Set<String> KICK_WORDS = Set.of("추방", "kick", "내보내기");
    static final Set<String> PROMOTE_WORDS = Set.of("위임", "leader", "파티장");
    static final Set<String> DISBAND_WORDS = Set.of("해산", "disband");
    static final Set<String> BLOCK_WORDS = Set.of("차단", "block");
    static final Set<String> LIST_WORDS = Set.of("목록", "list", "정보", "info");
    static final Set<String> INVITE_WORDS = Set.of("초대", "invite");
    static final Set<String> CHAT_WORDS = Set.of("채팅", "chat", "챗");
    static final Set<String> SAY_WORDS = Set.of("말", "say");

    /** 파티 색 (연출 — 초록빛 금색) */
    static final double[] JOIN_COLOR = {0.45, 1.0, 0.55};
    static final double[] LEAD_COLOR = {1.0, 0.82, 0.35};

    /** 받은 초대 (받는 사람 하나에 하나) */
    static final class Req {
        final UUID from;
        final String fromName;
        final UUID to;
        final String toName;
        final long until;
        int formId = -1;

        Req(UUID from, String fromName, UUID to, String toName, long until) {
            this.from = from;
            this.fromName = fromName;
            this.to = to;
            this.toName = toName;
            this.until = until;
        }
    }

    private static final Map<UUID, Req> REQUESTS = new HashMap<>();
    /** 거절 · 시간 지남: 보낸 사람|받은 사람 → 틱 (PARTY.retryTicks 동안 다시 보내지 못함) */
    private static final Map<String, Long> REFUSED = new HashMap<>();
    private static MinecraftServer server;

    public static void init() {
        // 회복 · 보호막 · 버프: 결투 규칙 (DuelSystem 이 먼저 넣음) + 파티원에게만
        BiPredicate<ServerPlayer, ServerPlayer> duel = RuneKit.canAssist;
        RuneKit.canAssist = (a, b) -> duel.test(a, b) && Parties.canAssist(a, b);
        Contrib.init();
        PartyChat.init(); // 2026-12-03 파티 채팅 (/p · /ㅍ · /파티챗 — 켜면 그냥 치는 채팅도 파티원에게만)
        ServerPlayConnectionEvents.JOIN.register((handler, sender, s) -> onJoin(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, s) -> onLeave(handler.player, s));
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            server = s;
            if (Tasks.now() % 10 == 0) tick(s);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
            REQUESTS.clear();
            REFUSED.clear();
            Parties.clearAll();
            server = null;
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            register(dispatcher);
            PartyChat.register(dispatcher);
        });
    }

    static MinecraftServer serverOrNull() {
        return server;
    }

    // ------------------------------------------------------------ 찾기 · 말하기

    private static MinecraftServer server(ServerPlayer p) {
        return p != null ? p.level().getServer() : server;
    }

    static ServerPlayer player(MinecraftServer s, UUID id) {
        if (s == null || id == null) return null;
        ServerPlayer p = s.getPlayerList().getPlayer(id);
        return p != null && !p.isRemoved() ? p : null;
    }

    static String nameOf(ServerPlayer p) {
        return p.getPlainTextName();
    }

    static void say(ServerPlayer p, String text) {
        if (p != null && !p.isRemoved()) p.sendSystemMessage(Component.literal(BedrockText.toJava(text)));
    }

    /** 접속한 파티원 모두에게 (파티 말머리) */
    static void tell(MinecraftServer s, Parties.Party party, String text) {
        for (ServerPlayer p : Parties.online(s, party)) say(p, "§a[파티] §f" + text);
    }

    private static void sound(ServerPlayer p, String id, double pitch, double volume) {
        if (p != null && !p.isRemoved()) SkillFx.playFor(p, id, pitch, volume);
    }

    /** 이름으로 접속한 플레이어 찾기 (결투와 같은 규칙 — 똑같은 이름 · 그 이름으로 시작하는 사람이 하나뿐) */
    static Object[] findPlayer(ServerPlayer self, String name) {
        String want = name == null ? "" : name.trim();
        if (want.startsWith("@")) return new Object[] {null, "§c선택자 (@p · @a 등) 는 쓸 수 없습니다. 이름을 쓰거나 /파티 만 쳐서 목록에서 고르세요."};
        String low = want.toLowerCase(Locale.ROOT);
        MinecraftServer s = server(self);
        List<ServerPlayer> list = s == null ? List.of() : new ArrayList<>(s.getPlayerList().getPlayers());
        List<ServerPlayer> exact = new ArrayList<>();
        List<ServerPlayer> pre = new ArrayList<>();
        for (ServerPlayer p : list) {
            String n = nameOf(p).toLowerCase(Locale.ROOT);
            if (n.equals(low)) exact.add(p);
            if (n.startsWith(low)) pre.add(p);
        }
        if (exact.size() == 1) return new Object[] {exact.get(0), null};
        if (!low.isEmpty() && pre.size() == 1) return new Object[] {pre.get(0), null};
        if (!low.isEmpty() && pre.size() > 1) {
            return new Object[] {null, "§c'" + want + "' 로 시작하는 사람이 여럿입니다: §f" + String.join(", ", pre.stream().map(PartySystem::nameOf).toList())};
        }
        return new Object[] {null, "§c'" + want + "' 님을 찾을 수 없습니다."};
    }

    /** 초대를 받지 않는지 (/파티 차단) */
    public static boolean blocksInvites(ServerPlayer p) {
        return "true".equals(Props.get(p, BLOCK_KEY));
    }

    static void setBlock(ServerPlayer p, boolean on) {
        Props.set(p, BLOCK_KEY, on ? "true" : null);
        say(p, on ? "§7이제 파티 초대를 받지 않습니다. §f(다시 받기: /파티 차단)" : "§7이제 파티 초대를 받습니다.");
    }

    private static boolean live(Req req) {
        return req != null && REQUESTS.get(req.to) == req && Tasks.now() < req.until;
    }

    // ------------------------------------------------------------ 초대

    /** 초대 (찾은 사람에게 — 창 · 명령 · 시험) */
    public static void invite(ServerPlayer from, ServerPlayer to) {
        MinecraftServer s = server(from);
        if (to == from) {
            say(from, "§c자기 자신은 초대할 수 없습니다.");
            return;
        }
        Parties.Party mine = Parties.of(from);
        if (mine != null && !from.getUUID().equals(mine.leader())) {
            say(from, "§c파티장 (" + mine.name(mine.leader()) + ") 만 초대할 수 있습니다.");
            return;
        }
        if (mine != null && mine.size() >= Parties.max()) {
            say(from, "§c파티가 가득 찼습니다 (최대 " + Parties.max() + "명).");
            return;
        }
        Parties.Party theirs = Parties.of(to);
        if (theirs != null) {
            say(from, "§c" + nameOf(to) + " 님은 " + (theirs == mine ? "이미 같은 파티입니다." : "다른 파티에 있습니다."));
            return;
        }
        if (blocksInvites(to)) {
            say(from, "§7" + nameOf(to) + " 님은 지금 파티 초대를 받지 않습니다.");
            return;
        }
        Long refused = REFUSED.get(from.getUUID() + "|" + to.getUUID());
        if (refused != null && Tasks.now() - refused < RETRY) {
            say(from, "§7조금 뒤에 다시 초대할 수 있습니다 (" + (long) Math.ceil((RETRY - (Tasks.now() - refused)) / 20.0) + "초).");
            return;
        }
        Req old = REQUESTS.get(to.getUUID());
        if (live(old)) {
            say(from, old.from.equals(from.getUUID()) ? "§7이미 초대를 보냈습니다. 답을 기다리는 중입니다." : "§7" + nameOf(to) + " 님이 다른 초대에 답하는 중입니다.");
            return;
        }
        // 서로 초대하면 바로 받아들임 (받은 초대가 바로 그 사람의 것)
        Req back = REQUESTS.get(from.getUUID());
        if (live(back) && back.from.equals(to.getUUID())) {
            answer(s, back, true);
            return;
        }
        Req req = new Req(from.getUUID(), nameOf(from), to.getUUID(), nameOf(to), Tasks.now() + INVITE);
        REQUESTS.put(to.getUUID(), req);
        say(from, "§a✚ §f" + nameOf(to) + " §7님에게 파티 초대를 보냈습니다. §8(" + Math.round(INVITE / 20F) + "초)");
        sound(from, "random.orb", 1.4, 0.5);
        if (Forms.HEADLESS.contains(to.getUUID())) return; // 시험: 창 없이 명령으로 답함
        ask(to, req, 0);
    }

    /** 초대 창 (받는 사람 화면 아래 대화창). 다른 창이 열려 있으면 닫힐 때까지 기다림 */
    private static void ask(ServerPlayer target, Req req, int tries) {
        if (!live(req) || target.isRemoved()) return;
        if (Forms.isOpen(target) || target.containerMenu != target.inventoryMenu) {
            if (tries == 2) mmorpg.fabric.Notify.bar(target, "§a✚ " + req.fromName + " 님의 파티 초대 §7— 창을 닫으면 초대 창이 열립니다 (/파티 수락 · /파티 거절)");
            Tasks.later(5, () -> {
                ServerPlayer t = player(server(target), req.to);
                if (t != null) ask(t, req, tries + 1);
            });
            return;
        }
        Parties.Party party = Parties.of(req.from);
        int n = party == null ? 1 : party.size();
        String body = "§f" + req.fromName + " 님이 파티에 초대했습니다! §7(지금 " + n + "명 · 최대 " + Parties.max() + "명)\n"
                + "§7· 회복 · 보호막 · 버프는 파티원에게만 들어갑니다\n"
                + "§7· 보스는 도전한 파티만 함께 싸우고 기여도로 보상을 더 받습니다\n"
                + "§7· 사냥 경험치는 나누지 않습니다\n"
                + "§7· " + Math.round(INVITE / 20F) + "초 안에 답하세요";
        sound(target, "random.orb", 1.2, 0.7);
        req.formId = new DialogForm("§a✚ §f파티 초대", body).choice("§2✚ 파티 수락", DialogForm.OK).choice("§4거절", DialogForm.BYE).show(target, sel -> {
            req.formId = -1;
            if (!live(req)) {
                if (sel >= 0) say(target, "§7이미 끝난 파티 초대입니다.");
                return;
            }
            if (sel < 0) {
                say(target, "§7창을 닫았습니다. §f/파티 수락 · /파티 거절 §7로 답할 수 있습니다 (" + (long) Math.ceil((req.until - Tasks.now()) / 20.0) + "초 안).");
                return;
            }
            answer(server(target), req, sel == 0);
        });
    }

    private static void closeIfShown(MinecraftServer s, Req req) {
        if (req.formId < 0) return;
        ServerPlayer t = player(s, req.to);
        if (t != null && Forms.pendingId(t) == req.formId) Forms.close(t);
        req.formId = -1;
    }

    /** 초대에 답함 (창 · /파티 수락 · /파티 거절 · 파티 창) */
    static void answer(MinecraftServer s, Req req, boolean yes) {
        if (!live(req)) return;
        REQUESTS.remove(req.to);
        closeIfShown(s, req);
        ServerPlayer from = player(s, req.from);
        ServerPlayer to = player(s, req.to);
        if (to == null) return;
        if (!yes) {
            REFUSED.put(req.from + "|" + req.to, Tasks.now());
            say(from, "§c✚ " + req.toName + " 님이 파티 초대를 거절했습니다.");
            say(to, "§7" + req.fromName + " 님의 파티 초대를 거절했습니다.");
            sound(from, "note.bass", 0.8, 0.6);
            return;
        }
        if (from == null) {
            say(to, "§7" + req.fromName + " 님이 나가서 파티 초대가 취소되었습니다.");
            return;
        }
        if (Parties.of(to) != null) {
            say(to, "§c이미 파티에 있습니다. 먼저 파티를 나가세요 (/파티 나가기).");
            return;
        }
        Parties.Party party = Parties.of(from);
        if (party != null && !from.getUUID().equals(party.leader())) {
            say(to, "§c" + req.fromName + " 님이 이제 파티장이 아니라 초대가 취소되었습니다.");
            return;
        }
        if (party != null && party.size() >= Parties.max()) {
            say(to, "§c" + req.fromName + " 님의 파티가 가득 찼습니다.");
            return;
        }
        boolean fresh = party == null;
        if (fresh) party = Parties.create(from);
        if (!Parties.join(party, to)) {
            if (fresh) Parties.disband(party);
            say(to, "§c파티에 들어가지 못했습니다.");
            return;
        }
        if (fresh) say(from, "§a✚ 파티를 만들었습니다! §7당신이 파티장입니다 (/파티 로 파티 창).");
        tell(s, party, "§e" + nameOf(to) + " §f님이 파티에 들어왔습니다. §7(" + party.size() + " / " + Parties.max() + ")");
        joinFx(to);
        for (ServerPlayer p : Parties.online(s, party)) sound(p, "random.levelup", 1.6, 0.35);
    }

    /** 들어온 사람 발밑에 초록빛 고리 · 빛 (모두 보임) */
    static void joinFx(ServerPlayer p) {
        Vec3 at = p.position();
        SkillFx.fx(p.level(), "rpg:shock_ring", new Vec3(at.x, at.y + 0.08, at.z), Opt.of("dir", Vec3.ZERO, "size", 1.6, "life", 0.7, "color", JOIN_COLOR, "alpha", 0.85));
        SkillFx.fx(p.level(), "rpg:bash_burst", new Vec3(at.x, at.y + 1.1, at.z), Opt.of("dir", new Vec3(0, 1, 0), "size", 0.9, "life", 0.45, "color", LEAD_COLOR, "alpha", 0.6));
    }

    /** 받은 초대에 글로 답함 (/파티 수락 · 거절) */
    static void answerTyped(ServerPlayer p, boolean yes) {
        Req req = REQUESTS.get(p.getUUID());
        if (!live(req)) {
            say(p, "§7받은 파티 초대가 없습니다.");
            return;
        }
        answer(server(p), req, yes);
    }

    // ------------------------------------------------------------ 나가기 · 내보내기 · 넘기기 · 해산

    public static void leave(ServerPlayer p) {
        MinecraftServer s = server(p);
        Parties.Party party = Parties.of(p);
        if (party == null) {
            say(p, "§7파티에 있지 않습니다.");
            return;
        }
        boolean wasLeader = p.getUUID().equals(party.leader());
        List<UUID> before = party.members();
        Parties.leave(p.getUUID(), s);
        say(p, "§7파티를 나갔습니다.");
        if (party.size() == 0) {
            for (UUID m : before) if (!m.equals(p.getUUID())) say(player(s, m), "§7" + nameOf(p) + " 님이 나가서 파티가 흩어졌습니다.");
            return;
        }
        tell(s, party, "§7" + nameOf(p) + " 님이 파티를 나갔습니다." + (wasLeader ? " §e파티장: " + party.name(party.leader()) : ""));
    }

    static void kick(ServerPlayer leader, String name) {
        MinecraftServer s = server(leader);
        Parties.Party party = Parties.of(leader);
        if (party == null || !leader.getUUID().equals(party.leader())) {
            say(leader, "§c파티장만 내보낼 수 있습니다.");
            return;
        }
        UUID id = memberByName(party, name);
        if (id == null || id.equals(leader.getUUID())) {
            say(leader, "§c파티원 '" + name + "' 님을 찾을 수 없습니다.");
            return;
        }
        String n = party.name(id);
        Parties.leave(id, s);
        ServerPlayer o = player(s, id);
        say(o, "§c파티에서 내보내졌습니다.");
        if (party.size() == 0) say(leader, "§7" + n + " 님을 내보내 파티가 흩어졌습니다.");
        else tell(s, party, "§7" + n + " 님을 파티에서 내보냈습니다.");
    }

    static void promote(ServerPlayer leader, String name) {
        MinecraftServer s = server(leader);
        Parties.Party party = Parties.of(leader);
        if (party == null || !leader.getUUID().equals(party.leader())) {
            say(leader, "§c파티장만 넘길 수 있습니다.");
            return;
        }
        UUID id = memberByName(party, name);
        if (id == null || id.equals(leader.getUUID())) {
            say(leader, "§c파티원 '" + name + "' 님을 찾을 수 없습니다.");
            return;
        }
        Parties.promote(party, id);
        tell(s, party, "§e" + party.name(id) + " §f님이 이제 파티장입니다.");
        ServerPlayer o = player(s, id);
        if (o != null) joinFx(o);
    }

    static void disband(ServerPlayer leader) {
        MinecraftServer s = server(leader);
        Parties.Party party = Parties.of(leader);
        if (party == null || !leader.getUUID().equals(party.leader())) {
            say(leader, "§c파티장만 해산할 수 있습니다.");
            return;
        }
        List<ServerPlayer> was = Parties.online(s, party);
        Parties.disband(party);
        for (ServerPlayer p : was) say(p, "§7파티가 해산되었습니다.");
    }

    /** 파티원 이름 (똑같거나 그 이름으로 시작하는 사람이 하나뿐) */
    private static UUID memberByName(Parties.Party party, String name) {
        String low = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        if (low.isEmpty()) return null;
        UUID pre = null;
        int preN = 0;
        for (UUID m : party.members()) {
            String n = party.name(m).toLowerCase(Locale.ROOT);
            if (n.equals(low)) return m;
            if (n.startsWith(low)) {
                pre = m;
                preN++;
            }
        }
        return preN == 1 ? pre : null;
    }

    // ------------------------------------------------------------ 파티 창 (/파티)

    static String hpText(ServerPlayer p) {
        if (p == null) return "§8접속 끊김";
        if (p.isDeadOrDying()) return "§c쓰러짐";
        long pct = Math.max(0, Math.round(p.getHealth() / Math.max(1F, p.getMaxHealth()) * 100));
        String c = pct > 50 ? "§a" : pct > 25 ? "§e" : "§c";
        return c + "체력 " + pct + "%";
    }

    static String roster(MinecraftServer s, Parties.Party party) {
        StringBuilder sb = new StringBuilder();
        for (UUID m : party.ordered()) {
            ServerPlayer p = player(s, m);
            if (sb.length() > 0) sb.append('\n');
            sb.append(m.equals(party.leader()) ? "§6♛ " : "§7· ").append("§f").append(party.name(m)).append(" §8— ").append(hpText(p));
        }
        return sb.toString();
    }

    public static void openMenu(ServerPlayer player) {
        MinecraftServer s = server(player);
        Req inc = REQUESTS.get(player.getUUID());
        Parties.Party party = Parties.of(player);
        if (party == null) {
            if (live(inc)) {
                new MenuForm("§a✚ 파티 초대", "§f" + inc.fromName + " §7님이 파티에 초대했습니다.").button("§2✚ 파티 수락", DialogForm.OK).button("§4거절", DialogForm.BYE)
                        .button("§7닫기").show(player, sel -> {
                            if (sel == 0 || sel == 1) answer(s, inc, sel == 0);
                        });
                return;
            }
            inviteMenu(player, "§7파티가 없습니다. §f함께할 사람을 고르면 초대가 갑니다 §7(최대 " + Parties.max() + "명).\n"
                    + "§7파티원끼리만 회복 · 보호막 · 버프가 들어가고, 보스는 도전한 파티만 함께 싸웁니다.", true);
            return;
        }
        boolean lead = player.getUUID().equals(party.leader());
        MenuForm menu = new MenuForm("§a✚ 파티 §7(" + party.size() + " / " + Parties.max() + ")", roster(s, party));
        List<Runnable> acts = new ArrayList<>();
        if (lead && party.size() < Parties.max()) {
            menu.button("§a✚ 초대하기");
            acts.add(() -> inviteMenu(player, "§f초대할 사람을 고르세요.", false));
        }
        if (lead && party.size() > 1) {
            menu.button("§e♛ 파티장 넘기기");
            acts.add(() -> pickMember(player, "§e♛ 파티장 넘기기", n -> promote(player, n)));
            menu.button("§c내보내기");
            acts.add(() -> pickMember(player, "§c내보내기", n -> kick(player, n)));
        }
        menu.button("§7파티 나가기");
        acts.add(() -> leave(player));
        if (lead) {
            menu.button("§4파티 해산");
            acts.add(() -> disband(player));
        }
        menu.button("§7닫기");
        menu.show(player, sel -> {
            if (sel >= 0 && sel < acts.size() && !player.isRemoved()) acts.get(sel).run();
        });
    }

    /** 초대할 사람 고르기 (접속한 사람 — 파티가 있는 사람 · 초대를 받지 않는 사람은 표시) */
    private static void inviteMenu(ServerPlayer player, String text, boolean withBlock) {
        MinecraftServer s = server(player);
        List<ServerPlayer> others = new ArrayList<>();
        if (s != null) for (ServerPlayer p : s.getPlayerList().getPlayers()) if (p != player && others.size() < 30) others.add(p);
        boolean blocked = blocksInvites(player);
        MenuForm menu = new MenuForm("§a✚ 파티 초대", others.isEmpty() ? "§7다른 접속자가 없습니다." : text);
        List<UUID> ids = new ArrayList<>();
        for (ServerPlayer p : others) {
            Parties.Party pp = Parties.of(p);
            String busy = pp != null ? (pp == Parties.of(player) ? " §7(같은 파티)" : " §7(파티 있음)") : blocksInvites(p) ? " §7(초대 받지 않음)" : "";
            menu.button("§f" + nameOf(p) + busy);
            ids.add(p.getUUID());
        }
        if (withBlock) menu.button(blocked ? "§2파티 초대 받기" : "§7파티 초대 받지 않기");
        menu.button("§7닫기");
        menu.show(player, sel -> {
            if (sel < 0 || player.isRemoved()) return;
            if (sel < ids.size()) {
                ServerPlayer t = player(s, ids.get(sel));
                if (t == null) say(player, "§7그 사람이 나갔습니다.");
                else invite(player, t);
                return;
            }
            if (withBlock && sel == ids.size()) setBlock(player, !blocked);
        });
    }

    private static void pickMember(ServerPlayer leader, String title, java.util.function.Consumer<String> then) {
        Parties.Party party = Parties.of(leader);
        if (party == null) return;
        MenuForm menu = new MenuForm(title, "§f파티원을 고르세요.");
        List<String> names = new ArrayList<>();
        for (UUID m : party.ordered()) {
            if (m.equals(leader.getUUID())) continue;
            names.add(party.name(m));
            menu.button("§f" + party.name(m) + (party.offline(m) ? " §8(접속 끊김)" : ""));
        }
        menu.button("§7닫기");
        menu.show(leader, sel -> {
            if (sel >= 0 && sel < names.size() && !leader.isRemoved()) then.accept(names.get(sel));
        });
    }

    // ------------------------------------------------------------ 명령

    /** /파티 [닉네임 | 초대 닉네임 | 수락 | 거절 | 나가기 | 추방 닉네임 | 위임 닉네임 | 해산 | 차단 | 목록] */
    public static void partyCommand(ServerPlayer player, String arg) {
        server = player.level().getServer();
        String a = arg == null ? "" : arg.trim();
        if (a.isEmpty()) {
            openMenu(player);
            return;
        }
        String[] w = a.split("\\s+", 2);
        String head = w[0].toLowerCase(Locale.ROOT);
        String rest = w.length > 1 ? w[1].trim() : "";
        if (ACCEPT_WORDS.contains(head)) answerTyped(player, true);
        else if (DECLINE_WORDS.contains(head)) answerTyped(player, false);
        else if (LEAVE_WORDS.contains(head)) leave(player);
        else if (KICK_WORDS.contains(head)) kick(player, rest);
        else if (PROMOTE_WORDS.contains(head)) promote(player, rest);
        else if (DISBAND_WORDS.contains(head)) disband(player);
        else if (BLOCK_WORDS.contains(head)) setBlock(player, !blocksInvites(player));
        else if (CHAT_WORDS.contains(head) && rest.isEmpty()) PartyChat.toggle(player);
        else if (SAY_WORDS.contains(head) || CHAT_WORDS.contains(head)) PartyChat.send(player, rest);
        else if (LIST_WORDS.contains(head)) {
            Parties.Party party = Parties.of(player);
            say(player, party == null ? "§7파티에 있지 않습니다." : "§a[파티] §7(" + party.size() + " / " + Parties.max() + ")\n" + roster(server, party));
        } else {
            String name = INVITE_WORDS.contains(head) ? rest : a;
            Object[] found = findPlayer(player, name);
            if (found[0] == null) say(player, (String) found[1]);
            else invite(player, (ServerPlayer) found[0]);
        }
    }

    private static final SuggestionProvider<CommandSourceStack> ARGS = (c, b) -> {
        List<String> l = new ArrayList<>(List.of("수락", "거절", "나가기", "추방", "위임", "해산", "차단", "목록", "채팅", "말"));
        for (ServerPlayer p : c.getSource().getServer().getPlayerList().getPlayers()) if (p != c.getSource().getPlayer()) l.add(nameOf(p));
        return SharedSuggestionProvider.suggest(l, b);
    };

    static void register(CommandDispatcher<CommandSourceStack> d) {
        for (String name : List.of("party", "파티")) {
            d.register(Commands.literal(name).executes(c -> run(c, ""))
                    .then(Commands.argument("arg", StringArgumentType.greedyString()).suggests(ARGS).executes(c -> run(c, StringArgumentType.getString(c, "arg")))));
        }
    }

    private static int run(CommandContext<CommandSourceStack> c, String arg) throws CommandSyntaxException {
        ServerPlayer sp = c.getSource().getPlayerOrException();
        try {
            partyCommand(sp, arg);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] party", e);
            say(sp, "§c오류: " + e);
        }
        return 1;
    }

    // ------------------------------------------------------------ 들어옴 · 나감 · 틱

    private static void onJoin(ServerPlayer sp) {
        Parties.Party party = Parties.markOnline(sp);
        if (party == null) return;
        Tasks.later(20, () -> {
            MinecraftServer s = server(sp);
            if (sp.isRemoved() || Parties.of(sp) != party) return;
            tell(s, party, "§e" + nameOf(sp) + " §f님이 다시 들어왔습니다.");
        });
    }

    private static void onLeave(ServerPlayer sp, MinecraftServer s) {
        UUID id = sp.getUUID();
        // 받은 · 보낸 초대는 취소
        Req mine = REQUESTS.remove(id);
        if (mine != null) say(player(s, mine.from), "§7" + mine.toName + " 님이 나가서 파티 초대가 취소되었습니다.");
        for (Req r : new ArrayList<>(REQUESTS.values())) {
            if (!r.from.equals(id)) continue;
            REQUESTS.remove(r.to);
            closeIfShown(s, r);
            say(player(s, r.to), "§7" + r.fromName + " 님이 나가서 파티 초대가 취소되었습니다.");
        }
        Parties.Party party = Parties.of(id);
        if (party == null) return;
        Parties.markOffline(id, s);
        long keepMin = Math.round(Parties.PARTY.numOr("offlineKeepTicks", 6000) / 1200.0);
        for (ServerPlayer p : Parties.online(s, party)) {
            if (p.getUUID().equals(id)) continue;
            say(p, "§a[파티] §7" + nameOf(sp) + " 님의 접속이 끊겼습니다. §8(" + keepMin + "분 안에 돌아오면 그대로)");
        }
    }

    private static void tick(MinecraftServer s) {
        long now = Tasks.now();
        for (Req req : new ArrayList<>(REQUESTS.values())) {
            if (now < req.until) continue;
            REQUESTS.remove(req.to);
            closeIfShown(s, req);
            REFUSED.put(req.from + "|" + req.to, now);
            say(player(s, req.from), "§7" + req.toName + " 님이 답하지 않아 파티 초대가 취소되었습니다.");
            say(player(s, req.to), "§7" + req.fromName + " 님의 파티 초대가 시간이 지나 취소되었습니다.");
        }
        REFUSED.values().removeIf(t -> now - t >= RETRY);
        // 나간 알림을 놓친 사람 (시험의 가짜 플레이어 등): 접속 목록에 없으면 기다리는 중으로
        if (now % 40 == 0) {
            for (UUID id : Parties.knownMembers()) {
                Parties.Party party = Parties.of(id);
                if (party != null && !party.offline(id) && player(s, id) == null) Parties.markOffline(id, s);
            }
        }
        for (UUID id : Parties.expiredOffline(now)) {
            Parties.Party party = Parties.of(id);
            if (party == null) continue;
            String n = party.name(id);
            List<UUID> before = party.members();
            Parties.leave(id, s);
            if (party.size() > 0) tell(s, party, "§7" + n + " 님이 오래 돌아오지 않아 파티에서 빠졌습니다.");
            else for (UUID m : before) if (!m.equals(id)) say(player(s, m), "§7" + n + " 님이 오래 돌아오지 않아 파티가 흩어졌습니다.");
        }
    }

    // ------------------------------------------------------------ 시험용

    /** 시험용: 받은 초대가 있는지 */
    public static boolean hasInvite(ServerPlayer to) {
        return live(REQUESTS.get(to.getUUID()));
    }

    /** 시험용: 초대 기록을 지움 */
    public static void resetRequests() {
        REQUESTS.clear();
        REFUSED.clear();
    }

    /** RpgHealth 가 쓰는 체력 비율 (창 · HUD) */
    static double hpRatio(ServerPlayer p) {
        return p == null ? 0 : Math.max(0, Math.min(1, p.getHealth() / Math.max(1F, p.getMaxHealth())));
    }

    static double shieldRatio(ServerPlayer p) {
        return p == null ? 0 : Math.max(0, Math.min(1, RpgHealth.shieldOf(p) / Math.max(1F, p.getMaxHealth())));
    }
}
