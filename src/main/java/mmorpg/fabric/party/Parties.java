package mmorpg.fabric.party;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.fabric.Tasks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * 2026-12-03 파티 상태 (사용자 "파티 시스템을 만들고 … 보스에서 같이 사냥할수 있다는 메리트만 두고 싶음 그리고 버프기나 힐링기는 파티한테만"):
 * 누가 어느 파티인지만 — 명령 · 창 · 초대는 {@link PartySystem}, 화면 왼쪽 파티 창은 VanillaPartyHud, 기여도는 {@link Contrib}.
 * <ul>
 * <li>파티 = 파티장 + 들어온 차례의 파티원 (최대 PARTY.max — 4). 둘 이상일 때만 있음 (초대를 처음 받아들이면 생김, 하나만 남으면 흩어짐)</li>
 * <li>나간 사람 (접속 끊김) 은 PARTY.offlineKeepTicks 동안 파티에 남음 (창에 "접속 끊김") — 그 안에 다시 들어오면 그대로, 지나면 빠짐.
 * 파티장이 나가면 접속한 다음 사람이 파티장</li>
 * <li>사냥 경험치는 나누지 않음 (사용자 "쩔이 생길수 있어서 패스") — 파티의 쓸모는 보스를 같이 잡는 것 · 회복 · 버프가 파티원에게만 들어가는 것</li>
 * </ul>
 */
public final class Parties {
    private Parties() {}

    /** 파티 설정 (rules_more.json PARTY) */
    public static final Obj PARTY = Rules.get().obj("PARTY");

    /** 파티 하나: 번호 · 파티장 · 파티원 (들어온 차례 — 파티장 포함) · 이름 · 접속이 끊긴 틱 */
    public static final class Party {
        public final int id;
        UUID leader;
        final List<UUID> members = new ArrayList<>();
        final Map<UUID, String> names = new HashMap<>();
        final Map<UUID, Long> offlineSince = new HashMap<>();

        Party(int id, UUID leader) {
            this.id = id;
            this.leader = leader;
        }

        public UUID leader() {
            return leader;
        }

        /** 파티원 (들어온 차례 — 파티장 포함, 접속이 끊긴 사람 포함) */
        public List<UUID> members() {
            return List.copyOf(members);
        }

        public int size() {
            return members.size();
        }

        public boolean has(UUID id) {
            return id != null && members.contains(id);
        }

        /** 이름 (마지막으로 본 이름) */
        public String name(UUID id) {
            return names.getOrDefault(id, "?");
        }

        /** 접속이 끊겨 기다리는 중인지 */
        public boolean offline(UUID id) {
            return offlineSince.containsKey(id);
        }

        /** 파티 창 · 알림 순서: 파티장 먼저, 그다음 들어온 차례 */
        public List<UUID> ordered() {
            List<UUID> out = new ArrayList<>();
            if (leader != null && members.contains(leader)) out.add(leader);
            for (UUID m : members) if (!m.equals(leader)) out.add(m);
            return out;
        }
    }

    private static final Map<UUID, Party> BY_PLAYER = new HashMap<>();
    private static int nextId = 1;
    /** 파티가 바뀜 (들어옴 · 나감 · 파티장 · 흩어짐 — 파티 창을 다시 그림). 흩어지면 그 파티 (빈 파티원) */
    static final List<Consumer<Party>> CHANGED = new ArrayList<>();

    public static int max() {
        return Math.max(2, (int) PARTY.numOr("max", 4));
    }

    /** 이 사람의 파티 (없으면 null) */
    public static Party of(UUID id) {
        return id == null ? null : BY_PLAYER.get(id);
    }

    public static Party of(Player p) {
        return p == null ? null : BY_PLAYER.get(p.getUUID());
    }

    public static boolean inParty(UUID id) {
        return BY_PLAYER.containsKey(id);
    }

    /** a 와 b 가 같은 사람이거나 같은 파티 */
    public static boolean same(Player a, Player b) {
        if (a == null || b == null) return false;
        if (a == b || a.getUUID().equals(b.getUUID())) return true;
        Party pa = BY_PLAYER.get(a.getUUID());
        return pa != null && pa == BY_PLAYER.get(b.getUUID());
    }

    /** 같은 파티인지 (UUID — 접속하지 않은 사람 포함) */
    public static boolean same(UUID a, UUID b) {
        if (a == null || b == null) return false;
        if (a.equals(b)) return true;
        Party pa = BY_PLAYER.get(a);
        return pa != null && pa == BY_PLAYER.get(b);
    }

    /**
     * 회복 · 보호막 · 버프를 줄 수 있는지 (RuneKit.canAssist — 결투 규칙과 함께): 자기 자신, 또는 같은 파티원 (사용자 "버프기나 힐링기는 파티한테만").
     * 파티가 없으면 자기 자신에게만
     */
    public static boolean canAssist(ServerPlayer caster, ServerPlayer target) {
        return caster != null && target != null && same(caster, target);
    }

    /** 이 사람과 같은 편 (파티원 UUID 모두 — 파티가 없으면 자기만) */
    public static Set<UUID> circle(ServerPlayer p) {
        Set<UUID> out = new LinkedHashSet<>();
        if (p == null) return out;
        Party party = BY_PLAYER.get(p.getUUID());
        if (party == null) out.add(p.getUUID());
        else out.addAll(party.ordered());
        return out;
    }

    /** 접속해 있는 파티원 (파티장 먼저) */
    public static List<ServerPlayer> online(MinecraftServer s, Party party) {
        List<ServerPlayer> out = new ArrayList<>();
        if (s == null || party == null) return out;
        for (UUID id : party.ordered()) {
            ServerPlayer p = s.getPlayerList().getPlayer(id);
            if (p != null && !p.isRemoved()) out.add(p);
        }
        return out;
    }

    /**
     * 보스 필드 시작 규칙 (wip-map 의 BossFields.startRule 에 이을 것 — 합칠 때): 도전한 사람의 파티원 중 접속해 있는데 원 안 (inside) 에 없는 사람이 있으면
     * 알림 글자 ("파티원이 모두 원 안에 있어야 합니다: 이름 · 이름"), 모두 있으면 null. 접속이 끊긴 파티원은 기다리지 않음
     */
    public static String startRule(ServerPlayer by, List<ServerPlayer> inside) {
        Party party = by == null ? null : BY_PLAYER.get(by.getUUID());
        if (party == null) return null;
        java.util.Set<UUID> in = new java.util.HashSet<>();
        for (ServerPlayer p : inside) in.add(p.getUUID());
        List<String> missing = new ArrayList<>();
        for (ServerPlayer p : online(by.level().getServer(), party)) {
            if (party.offline(p.getUUID()) || in.contains(p.getUUID())) continue;
            missing.add(p.getPlainTextName());
        }
        return missing.isEmpty() ? null : "§c파티원이 모두 원 안에 있어야 합니다: §f" + String.join(" §7· §f", missing);
    }

    // ------------------------------------------------------------ 바꾸기 (PartySystem · 시험)

    /** 새 파티 (파티장 하나 — 바로 다음에 join 으로 둘째가 들어옴) */
    static Party create(ServerPlayer leader) {
        Party old = BY_PLAYER.get(leader.getUUID());
        if (old != null) return old;
        Party p = new Party(nextId++, leader.getUUID());
        p.members.add(leader.getUUID());
        p.names.put(leader.getUUID(), leader.getPlainTextName());
        BY_PLAYER.put(leader.getUUID(), p);
        return p;
    }

    /** 들어옴 (자리가 없거나 이미 다른 파티면 false) */
    static boolean join(Party party, ServerPlayer sp) {
        if (party == null || sp == null || BY_PLAYER.containsKey(sp.getUUID()) || party.members.size() >= max()) return false;
        party.members.add(sp.getUUID());
        party.names.put(sp.getUUID(), sp.getPlainTextName());
        BY_PLAYER.put(sp.getUUID(), party);
        fire(party);
        return true;
    }

    /**
     * 빠짐 (나가기 · 내보내기 · 접속을 오래 끊음). 파티장이면 접속한 다음 사람이 파티장. 하나만 남으면 흩어짐 (남은 사람도 빠짐).
     * 돌려줌: 빠진 파티 (없었으면 null)
     */
    static Party leave(UUID id, MinecraftServer s) {
        Party party = BY_PLAYER.remove(id);
        if (party == null) return null;
        party.members.remove(id);
        party.offlineSince.remove(id);
        if (party.members.size() <= 1) {
            for (UUID m : party.members) BY_PLAYER.remove(m);
            party.members.clear();
            party.offlineSince.clear();
            fire(party);
            return party;
        }
        if (id.equals(party.leader)) party.leader = nextLeader(party, s);
        fire(party);
        return party;
    }

    /** 흩어짐 (파티장이 해산) */
    static void disband(Party party) {
        if (party == null) return;
        for (UUID m : party.members) BY_PLAYER.remove(m);
        party.members.clear();
        party.offlineSince.clear();
        fire(party);
    }

    /** 파티장을 넘김 */
    static boolean promote(Party party, UUID to) {
        if (party == null || !party.members.contains(to) || to.equals(party.leader)) return false;
        party.leader = to;
        fire(party);
        return true;
    }

    /** 접속이 끊김: 기다리는 중으로 (파티장이면 접속한 다음 사람에게 넘김) */
    static void markOffline(UUID id, MinecraftServer s) {
        Party party = BY_PLAYER.get(id);
        if (party == null) return;
        party.offlineSince.put(id, Tasks.now());
        if (id.equals(party.leader)) {
            UUID next = nextLeader(party, s);
            if (next != null) party.leader = next;
        }
        fire(party);
    }

    /** 다시 들어옴: 기다리던 파티 그대로 (이름도 새로) */
    static Party markOnline(ServerPlayer sp) {
        Party party = BY_PLAYER.get(sp.getUUID());
        if (party == null) return null;
        party.offlineSince.remove(sp.getUUID());
        party.names.put(sp.getUUID(), sp.getPlainTextName());
        fire(party);
        return party;
    }

    /** 오래 접속을 끊은 사람들 (PARTY.offlineKeepTicks 가 지남) */
    static List<UUID> expiredOffline(long now) {
        long keep = (long) PARTY.numOr("offlineKeepTicks", 6000);
        List<UUID> out = new ArrayList<>();
        Set<Party> seen = new LinkedHashSet<>(BY_PLAYER.values());
        for (Party p : seen) for (Map.Entry<UUID, Long> e : p.offlineSince.entrySet()) if (now - e.getValue() >= keep) out.add(e.getKey());
        return out;
    }

    /** 다음 파티장: 접속해 있는 파티원 중 들어온 차례로 첫 사람 (아무도 없으면 지금 그대로) */
    private static UUID nextLeader(Party party, MinecraftServer s) {
        for (UUID m : party.members) {
            if (m.equals(party.leader) || party.offlineSince.containsKey(m)) continue;
            if (s == null || s.getPlayerList().getPlayer(m) != null) return m;
        }
        for (UUID m : party.members) if (!m.equals(party.leader)) return m;
        return party.leader;
    }

    private static void fire(Party party) {
        for (Consumer<Party> c : CHANGED) {
            try {
                c.accept(party);
            } catch (RuntimeException e) {
                mmorpg.fabric.Mmorpg.LOG.warn("[mmorpg] party change", e);
            }
        }
    }

    /** 파티에 든 모든 사람 (접속이 끊긴 사람 포함) */
    static List<UUID> knownMembers() {
        return new ArrayList<>(BY_PLAYER.keySet());
    }

    /** 모든 파티 (서버가 멈춤 · 시험) */
    static void clearAll() {
        BY_PLAYER.clear();
    }

    /** 시험용: 이 사람들로 파티 (첫 사람이 파티장 — 이미 있던 파티에서는 빠짐) */
    public static Party testParty(ServerPlayer... ps) {
        for (ServerPlayer p : ps) leave(p.getUUID(), p.level().getServer());
        Party party = create(ps[0]);
        for (int i = 1; i < ps.length; i++) join(party, ps[i]);
        return party;
    }

    /** 시험용: other 를 leader 의 파티에 넣음 (파티가 없으면 leader 가 파티장인 새 파티 — 이미 다른 파티면 빠지고) */
    public static Party testJoin(ServerPlayer leader, ServerPlayer other) {
        if (same(leader, other)) return of(leader);
        leave(other.getUUID(), other.level().getServer());
        Party party = of(leader);
        if (party == null) party = create(leader);
        join(party, other);
        return party;
    }

    /** 시험용: 파티에서 빠짐 */
    public static void testLeave(ServerPlayer p) {
        leave(p.getUUID(), p.level().getServer());
    }
}
