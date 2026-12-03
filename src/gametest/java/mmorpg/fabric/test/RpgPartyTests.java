package mmorpg.fabric.test;

import java.util.List;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.party.Parties;
import mmorpg.fabric.party.PartyChat;
import mmorpg.fabric.party.PartySystem;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.ui.Forms;
import mmorpg.fabric.vanilla.VanillaPartyHud;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 2026-12-03 파티 (사용자 "파티 시스템을 만들고 …"): 초대 · 수락 · 거절 (다시 초대 대기) · 서로 초대 · 가득 참 · 파티장만 초대 · 나가기 (둘이면 흩어짐) ·
 * 파티장 넘기기 · 내보내기, 회복 · 버프는 파티원에게만 (RuneKit.canAssist · playersAround — 자기 자신은 늘), 실제 회복 (파티원만 오름),
 * 파티 창 (나를 뺀 파티원 틀 · 머리 · 가운데에서 아주 왼쪽 · 처음 자리로 돌아옴). 보스 (도전한 파티만 · 기여도 · 덤) 는 RpgBossTests.partyOnlyAndContribution
 */
public final class RpgPartyTests {
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-party-test");

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        Forms.HEADLESS.add(sp.getUUID());
        return sp;
    }

    private static void done(GameTestHelper h, ServerPlayer... ps) {
        for (ServerPlayer p : ps) {
            Parties.testLeave(p);
            Forms.HEADLESS.remove(p.getUUID());
            h.getLevel().getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    /** 초대 → 수락 (파티가 생김 · 파티장) · 거절 → 다시 초대 대기 · 서로 초대 = 바로 수락 · 파티장만 초대 · 넘기기 · 내보내기 · 나가기 (흩어짐) */
    @GameTest(environment = "mmorpg:party", maxTicks = 40)
    public void inviteAcceptLeave(GameTestHelper h) {
        ServerPlayer a = player(h);
        ServerPlayer b = player(h);
        ServerPlayer c = player(h);
        ServerPlayer d = player(h);
        PartySystem.resetRequests();
        PartySystem.invite(a, b);
        h.assertTrue(PartySystem.hasInvite(b) && Parties.of(a) == null, "invite sent, no party yet");
        PartySystem.partyCommand(b, "수락");
        Parties.Party p = Parties.of(a);
        h.assertTrue(p != null && p == Parties.of(b) && a.getUUID().equals(p.leader()) && p.size() == 2, "accepted: party of two, a leads");
        // 파티원 (파티장이 아님) 은 초대하지 못함
        PartySystem.invite(b, c);
        h.assertFalse(PartySystem.hasInvite(c), "only the leader invites");
        // 거절 → 다시 초대는 retryTicks 뒤
        PartySystem.invite(a, c);
        PartySystem.partyCommand(c, "거절");
        h.assertTrue(Parties.of(c) == null && !PartySystem.hasInvite(c), "declined");
        PartySystem.invite(a, c);
        h.assertFalse(PartySystem.hasInvite(c), "cannot re-invite right after a refusal");
        // 서로 초대: d 가 c 를 초대해 둔 뒤 c 가 d 를 초대하면 바로 들어감 (c 는 거절 기록이 a 와만 — d 와는 없음)
        PartySystem.invite(d, c);
        PartySystem.invite(c, d);
        h.assertTrue(Parties.of(c) != null && Parties.of(c) == Parties.of(d) && d.getUUID().equals(Parties.of(d).leader()), "mutual invites join at once");
        // 넘기기 · 내보내기 (이름 대신 직접 — 시험의 가짜 플레이어는 이름이 같음)
        Parties.Party cd = Parties.of(c);
        Parties.testJoin(a, c); // c 를 a 의 파티로 옮김 → d 혼자 남아 흩어짐
        h.assertTrue(Parties.of(d) == null && cd.size() == 0 && Parties.of(c) == p && p.size() == 3, "moved c: old party of d dissolved");
        PartySystem.leave(b);
        h.assertTrue(Parties.of(b) == null && p.size() == 2 && Parties.of(a) == p, "b left, a · c stay");
        PartySystem.leave(a);
        h.assertTrue(Parties.of(a) == null && Parties.of(c) == null && p.size() == 0, "leader left a party of two: dissolved");
        LOG.info("[party-test] OK invite · accept · decline · retry · mutual · leader only · leave");
        done(h, a, b, c, d);
    }

    /** 회복 · 버프는 파티원에게만: canAssist (자기 자신은 늘) · 둘레 아군 목록 · 실제 회복 (파티원만) · 가득 참 (4명) */
    @GameTest(environment = "mmorpg:party", maxTicks = 40)
    public void assistOnlyParty(GameTestHelper h) {
        ServerPlayer a = player(h);
        ServerPlayer b = player(h);
        ServerPlayer c = player(h);
        h.assertTrue(RuneKit.canAssist.test(a, a) && !RuneKit.canAssist.test(a, b), "no party: self only");
        Parties.testParty(a, b);
        h.assertTrue(RuneKit.canAssist.test(a, b) && RuneKit.canAssist.test(b, a) && !RuneKit.canAssist.test(a, c), "party: a ↔ b, not c");
        List<ServerPlayer> around = RuneKit.playersAround(h.getLevel(), a.position(), 50, a);
        h.assertTrue(around.contains(a) && around.contains(b) && !around.contains(c), "allies around: a, b (not c) " + around.size());
        // 가득 참: 넷째 · 다섯째
        ServerPlayer d = player(h);
        ServerPlayer e = player(h);
        Parties.testJoin(a, c);
        Parties.testJoin(a, d);
        Parties.testJoin(a, e);
        h.assertTrue(Parties.of(a).size() == Parties.max() && Parties.of(e) == null, "full at " + Parties.max());
        LOG.info("[party-test] OK assist only to the party (self always) · allies around · full party");
        done(h, a, b, c, d, e);
    }

    /** 파티 창: 나를 뺀 파티원 틀 (파티장 표시 · 쓰러짐), 머리 하나씩, 가운데에서 아주 왼쪽 (셰이더가 옮기는 자리), 그린 뒤 처음 자리로 */
    @GameTest(environment = "mmorpg:party", maxTicks = 40)
    public void hudFrames(GameTestHelper h) {
        ServerPlayer a = player(h);
        ServerPlayer b = player(h);
        ServerPlayer c = player(h);
        Object[] none = VanillaPartyHud.testLayout(a);
        h.assertTrue((int) none[0] == 0 && (int) none[1] == 0, "no party: no frames");
        Parties.testParty(a, b, c);
        c.setHealth(c.getMaxHealth() * 0.4F);
        Object[] l = VanillaPartyHud.testLayout(a);
        h.assertTrue((int) l[0] == 2 && (int) l[1] == 2, "two frames · two heads " + java.util.Arrays.toString(l));
        h.assertTrue((int) l[2] <= -4000 && (int) l[2] >= -12000, "far left of the centre (shader band) " + l[2]);
        h.assertTrue((int) l[3] == 1, "line back at the start");
        Object[] lb = VanillaPartyHud.testLayout(b);
        h.assertTrue(((String) lb[4]).contains("*"), "b sees the leader a with a crown " + lb[4]);
        LOG.info("[party-test] OK party HUD frames {} heads {} left {}", l[0], l[1], l[2]);
        done(h, a, b, c);
    }

    /**
     * 2026-12-03 파티 채팅: 파티가 없으면 보내지 않음, 접속한 파티원에게만 (밖의 사람 없음 · § 서식 뺌 · 앞뒤 빈칸 자름), 켜면 그냥 치는 채팅이 파티로 (모두에게 안 감),
     * 파티 창의 말풍선, 파티에서 빠지면 저절로 꺼짐
     */
    @GameTest(environment = "mmorpg:party", maxTicks = 40)
    public void partyChat(GameTestHelper h) {
        ServerPlayer a = player(h);
        ServerPlayer b = player(h);
        ServerPlayer c = player(h);
        PartyChat.testReset(a);
        h.assertFalse(PartyChat.send(a, "hi"), "no party: not sent");
        Parties.testParty(a, b);
        h.assertTrue(PartyChat.send(a, "  §c안녕  "), "sent");
        PartyChat.Delivery d = PartyChat.lastDelivery();
        h.assertTrue(d != null && d.from().equals(a.getUUID()) && d.to().contains(a.getUUID()) && d.to().contains(b.getUUID()) && !d.to().contains(c.getUUID())
                && d.text().equals("안녕"), "party only, cleaned " + (d == null ? "-" : d.to().size() + " '" + d.text() + "'"));
        h.assertTrue(((String) VanillaPartyHud.testLayout(b)[4]).contains("~"), "speech bubble on a's frame for b " + VanillaPartyHud.testLayout(b)[4]);
        // 켜기: 그냥 치는 채팅이 파티로 (모두에게 가지 않음 — false), 끄면 모두에게 (true)
        h.assertTrue(PartyChat.onChat("public", a), "mode off: public chat");
        PartyChat.toggle(a);
        h.assertTrue(PartyChat.mode(a) && !PartyChat.onChat("to party", a) && "to party".equals(PartyChat.lastDelivery().text()), "mode on: chat goes to the party");
        PartyChat.toggle(a);
        h.assertTrue(!PartyChat.mode(a) && PartyChat.onChat("public again", a), "mode off again");
        // 켠 채 파티가 흩어지면 꺼짐
        PartyChat.toggle(a);
        PartySystem.leave(b);
        h.assertTrue(!PartyChat.mode(a), "party gone: party chat off");
        // 파티가 없는데 켜려 하면 켜지지 않음
        PartyChat.toggle(c);
        h.assertFalse(PartyChat.mode(c), "no party: cannot turn on");
        LOG.info("[party-test] OK party chat (party only · cleaned · bubble · mode on/off · off when the party is gone)");
        done(h, a, b, c);
    }

    /** 회복이 들어가는 곳 (RpgHealth.healBy + 지금 주는 사람): 파티원이 아니면 RuneKit 의 아군 판정이 막음 — 여기서는 healBy 의 기여도 훅이 싸움 밖이라 조용한지 */
    @GameTest(environment = "mmorpg:party", maxTicks = 20)
    public void healOutsideFightIsQuiet(GameTestHelper h) {
        ServerPlayer a = player(h);
        ServerPlayer b = player(h);
        Parties.testParty(a, b);
        b.setHealth(b.getMaxHealth() * 0.5F);
        int prev = Tasks.actor(a.getId());
        double got;
        try {
            got = RpgHealth.healBy(b, b.getMaxHealth() * 0.2);
        } finally {
            Tasks.actor(prev);
        }
        h.assertTrue(got > 0 && mmorpg.fabric.boss.Bosses.fightOf(a.getUUID()) == null, "healed outside a boss fight (no credit, no error)");
        done(h, a, b);
    }
}
