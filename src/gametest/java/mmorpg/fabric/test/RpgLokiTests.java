package mmorpg.fabric.test;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import mmorpg.core.Obj;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.ArenaBlocks;
import mmorpg.fabric.boss.ArenaThemes;
import mmorpg.fabric.boss.BossCooldowns;
import mmorpg.fabric.boss.BossLoki;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.boss.LokiActs;
import mmorpg.fabric.boss.LokiFaces;
import mmorpg.fabric.boss.RaidWeekly;
import mmorpg.fabric.party.Parties;
import mmorpg.fabric.ui.Forms;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 2026-12-27 게임 시험 (서버) — 주간 레이드 로키 (BossLoki · RaidWeekly · LokiFaces · 신전 테마 void_stage — 사용자 "주에 한번씩만 돌수 있는 레이드 보스" ·
 * "혼자서 절대 못깨고 같이 해야" · "여러 사람이 들어가는 만큼 더 어렵게 협동해야하는 기믹"):
 * <ul>
 * <li>규칙: 레이드 보스 · 이야기 갈래 · 다음 초기화 (월요일 06:00 한국 시간) · 혼자 · 둘은 도전 불가 · 셋이면 됨 · 잠긴 사람 알림 · 도전 창 줄</li>
 * <li>싸움: 등장 (무적 → 싸움) · 협동 기믹 (레이드) · 거짓 예언 · 가면 무도회 (거울 분신 셋) · 무대 조명 (사람 수만큼 원) · 막간극 (줄 셋 → 끊으면 멈칫 → 깨진 가면)</li>
 * <li>아는 얼굴들 (싸움 밖 — 8-4): 넷 중 하나가 진짜 · 맞으면 피해 없이 그 얼굴 기록</li>
 * <li>무대 테마: 다섯 단계 · 원 밖까지 (객석 · 아치 · 막 · 조명탑) · 모든 블록이 자바로 풀림</li>
 * </ul>
 * 통과하면 [loki-test] OK 줄. 필드는 하늘 (y 150) 의 돌 바닥 + 제단 (x -70_000 − 120 × 번호, z 70_000).
 */
public final class RpgLokiTests {
    private static final String KEY = "loki";
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-loki-test");
    private static final int R = 22;
    private static final long FAR = Long.MAX_VALUE / 4;

    private static Arena.Altar field(ServerLevel level, int slot, String[] hold) {
        return RpgNidhoggTests.field(level, KEY, new BlockPos(-70_000 - slot * 120, 150, 70_000), R, hold);
    }

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        Forms.HEADLESS.add(sp.getUUID());
        RpgNidhoggTests.tough(sp, 4);
        return sp;
    }

    /** 스스로 패턴 · 협동 기믹 · 원거리 견제를 고르지 않게 */
    private static void freeze(Bosses.Enc enc) {
        BossLoki.M m = BossLoki.mem(enc);
        m.next.replaceAll((k, v) -> FAR);
        for (String id : BossLoki.PATTERNS) m.next.put(id, FAR);
        m.coopNext.replaceAll((k, v) -> FAR);
        m.acts.coopNext = FAR;
        m.nextAttack = FAR;
        enc.farAt = FAR;
    }

    /** 규칙: 레이드 보스 · 다음 초기화 · 도전 (파티 셋 이상) · 잠긴 사람 알림 · 도전 창 줄 · 처치 보상 잠금 = 다음 초기화까지 */
    @GameTest(environment = "mmorpg:loki", maxTicks = 40)
    public void lokiRaidRules(GameTestHelper h) {
        Obj def = Arena.BOSSES.obj(KEY);
        Obj story = Arena.BOSSES.obj("loki_story");
        h.assertTrue(Bosses.module(KEY) instanceof BossLoki && Bosses.module("loki_story") instanceof BossLoki, "loki modules registered");
        h.assertTrue(RaidWeekly.isRaid(def) && !RaidWeekly.isRaid(story) && def.objOrNull("coop") != null && story.objOrNull("coop") == null, "raid · story variant");
        h.assertTrue(def.num("hp") > story.num("hp") * 10 && Bosses.isStoryEnd(story) && def.obj("enrage").num("limit") > 0, "raid much stronger · story ends quietly");
        // 다음 초기화: 수요일 12:00 → 다음 월요일 06:00 · 월요일 05:59 → 그날 06:00 · 월요일 06:00 → 다음 주
        ZoneId kst = ZoneId.of("Asia/Seoul");
        long wed = ZonedDateTime.of(2026, 12, 30, 12, 0, 0, 0, kst).toInstant().toEpochMilli();
        long mon6 = ZonedDateTime.of(2027, 1, 4, 6, 0, 0, 0, kst).toInstant().toEpochMilli();
        long mon559 = ZonedDateTime.of(2027, 1, 4, 5, 59, 0, 0, kst).toInstant().toEpochMilli();
        h.assertTrue(RaidWeekly.nextReset(wed) == mon6, "wednesday → monday 06:00 " + RaidWeekly.nextReset(wed));
        h.assertTrue(RaidWeekly.nextReset(mon559) == mon6, "monday 05:59 → same day 06:00");
        h.assertTrue(RaidWeekly.nextReset(mon6) == mon6 + 7L * 24 * 3600 * 1000, "monday 06:00 → next week");
        var clock0 = RaidWeekly.clock;
        RaidWeekly.clock = () -> wed;
        double lock = RaidWeekly.lockSeconds();
        RaidWeekly.clock = clock0;
        h.assertTrue(Math.abs(lock - (mon6 - wed) / 1000.0) < 1, "lock until the reset " + lock);
        // 도전: 혼자 · 둘은 막힘 · 셋이면 됨 (레이드를 연 사람 — 시험은 열어 둠)
        ServerPlayer a = player(h);
        ServerPlayer b = player(h);
        ServerPlayer c = player(h);
        Arena.Altar stage = new Arena.Altar(KEY, "minecraft:the_end", 0, 120, 720, true, 0);
        var open0 = RaidWeekly.unlocked;
        RaidWeekly.unlocked = (p, al) -> true;
        try {
            String solo = RaidWeekly.check(a, stage, List.of(a));
            h.assertTrue(solo != null && solo.contains("파티"), "solo blocked: " + solo);
            Parties.testParty(a, b);
            String duo = RaidWeekly.check(a, stage, List.of(a, b));
            h.assertTrue(duo != null && duo.contains("3"), "duo blocked: " + duo);
            Parties.testJoin(a, c);
            h.assertTrue(RaidWeekly.check(a, stage, List.of(a, b, c)) == null, "party of three inside → challenge");
            h.assertTrue(RaidWeekly.check(a, stage, List.of(a, b)) != null, "third member outside the circle → blocked");
            h.assertTrue(RaidWeekly.check(null, stage, List.of()) == null, "command / film summon not blocked");
            Arena.Altar field = new Arena.Altar("hel", "minecraft:overworld", 0, 0, 0, true, 0);
            h.assertTrue(RaidWeekly.check(a, field, List.of(a)) == null, "other bosses unaffected");
        } finally {
            RaidWeekly.unlocked = open0;
        }
        h.assertTrue(RaidWeekly.check(a, stage, List.of(a, b, c)) != null, "raid closed before chapter 8 ends (mock survivor)");
        // 잠긴 사람 알림 · 도전 창 줄
        String locked = RaidWeekly.lockedText(def, 3600);
        h.assertTrue(locked != null && locked.contains("주간 레이드") && locked.contains("월요일 06:00") && RaidWeekly.lockedText(Arena.BOSSES.obj("hel"), 60) == null, "locked note " + locked);
        String menu = RaidWeekly.menuLine(def);
        h.assertTrue(menu.contains("주간 레이드") && menu.contains("3~4명") && menu.contains("협동") && RaidWeekly.menuLine(story).isEmpty(), "menu line " + menu);
        // 보상 잠금 (처치 = BossCooldowns 끝이 초기화 때): 기다리는 동안 도전 창 대신 알림
        BossCooldowns.start(a, KEY, 3600);
        h.assertTrue(Bosses.waitOf(a, stage) > 3500 && Bosses.waitOf(b, stage) == 0, "lock is per player");
        BossCooldowns.clear(a, null);
        LOG.info("[loki-test] OK raid rules (next reset · party of three · lock per player · notes)");
        for (ServerPlayer p : new ServerPlayer[] {a, b, c}) {
            Parties.testLeave(p);
            Forms.HEADLESS.remove(p.getUUID());
            h.getLevel().getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    /** 싸움: 등장 (무적 → 싸움 · 레이드 · 제한 시간) · 거짓 예언 · 가면 무도회 (거울 분신 셋) · 무대 조명 (사람 수만큼) · 막간극 (줄을 끊으면 멈칫 → 깨진 가면) */
    @GameTest(environment = "mmorpg:loki", maxTicks = 900)
    public void lokiFightGimmicks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 0, hold);
        ServerPlayer p1 = player(h);
        RpgNidhoggTests.put(p1, a, 0, 12);
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.assertTrue(enc != null, "summoned");
        int arrived = 60 + BossLoki.ARRIVE + 6;
        h.runAfterDelay(63, () -> {
            h.assertTrue("fight".equals(enc.state) && enc.boss != null && enc.immune && enc.cast != null && "arrive".equals(enc.cast.id), "rises (immune) " + enc.state);
            h.assertTrue(BossLoki.mem(enc).raid && enc.meleeAt == Long.MAX_VALUE, "raid fight · engine melee off");
            long left = BossLoki.timeLeft(enc, Tasks.now());
            h.assertTrue(left > 14000 && left <= 14400, "12 minute limit " + left);
        });
        h.runAfterDelay(arrived, () -> {
            h.assertTrue(!enc.immune && enc.cast == null, "fight after arriving");
            freeze(enc);
            BossLoki.forceNext = "prophecy";
        });
        h.runAfterDelay(arrived + 4, () -> {
            h.assertTrue(enc.cast != null && "prophecy".equals(enc.cast.id), "false prophecy " + (enc.cast == null ? null : enc.cast.id));
            enc.cast = null;
            BossLoki.forceNext = "masque";
        });
        int masqueAt = arrived + 4 + 40;
        h.runAfterDelay(masqueAt, () -> {
            BossLoki.M m = BossLoki.mem(enc);
            h.assertTrue(m.masque != null && m.masque.fakes.size() == 3 && m.masque.seers != null && m.masque.seers.contains(p1.getUUID()),
                    "masque: three mirrors · the only fighter sees the real one " + (m.masque == null ? null : m.masque.fakes.size()));
            for (var e : m.masque.fakes) h.assertTrue(e.isAlive() && "rpg:prop_loki_mirror".equals(mmorpg.fabric.skill.Kit.typeId(e)), "mirror prop " + e);
            // 진짜를 침 → 멈칫 (가짜는 거둠)
            enc.boss.hurtServer(level, p1.damageSources().playerAttack(p1), 10F);
        });
        h.runAfterDelay(masqueAt + 3, () -> {
            BossLoki.M m = BossLoki.mem(enc);
            h.assertTrue(m.masque == null && BossLoki.staggered(enc, Tasks.now()), "real one hit → masque ends · stagger");
            m.staggerUntil = 0;
            enc.cast = null;
            freeze(enc);
            BossLoki.forceNext = "spot";
        });
        int spotAt = masqueAt + 6;
        h.runAfterDelay(spotAt, () -> {
            BossLoki.M m = BossLoki.mem(enc);
            h.assertTrue(m.spot != null && m.spot.circles.size() == 1, "spotlights = fighters (1) " + (m.spot == null ? null : m.spot.circles.size()));
            // 원 안으로 → 끝나면 멈칫
            Vec3 cc = m.spot.circles.get(0);
            p1.snapTo(cc.x, a.y, cc.z, 0F, 0F);
            m.spot.until = Tasks.now() + 2;
        });
        h.runAfterDelay(spotAt + 6, () -> {
            BossLoki.M m = BossLoki.mem(enc);
            h.assertTrue(m.spot == null && BossLoki.staggered(enc, Tasks.now()), "stood in the light → stagger");
            m.staggerUntil = 0;
            enc.cast = null;
            freeze(enc);
            RpgNidhoggTests.put(p1, a, 0, 12);
            BossLoki.forceNext = "interlude";
        });
        int interAt = spotAt + 10;
        h.runAfterDelay(interAt, () -> {
            BossLoki.M m = BossLoki.mem(enc);
            h.assertTrue(m.inter != null && m.inter.strings.size() == 3 && m.inter.back.contains(p1.getUUID()) && m.interludeDone, "interlude: three strings · fighter behind the curtain");
            for (var e : m.inter.strings) {
                Bosses.PropInfo pi = Bosses.propInfoOf(e);
                h.assertTrue(pi != null && pi.max > 1, "string is a hittable prop " + (pi == null ? null : pi.max));
                e.discard();
            }
        });
        h.runAfterDelay(interAt + 4, () -> {
            BossLoki.M m = BossLoki.mem(enc);
            h.assertTrue(m.inter == null && m.awakenPending && BossLoki.staggered(enc, Tasks.now()), "strings cut → collapse (stagger) · awaken next");
            m.staggerUntil = 0;
        });
        h.runAfterDelay(interAt + 12, () -> {
            BossLoki.M m = BossLoki.mem(enc);
            h.assertTrue(m.phase2 && enc.cast != null && "awaken".equals(enc.cast.id) && enc.cdMult < 1, "broken mask: phase 2 " + (enc.cast == null ? null : enc.cast.id));
            LOG.info("[loki-test] OK arrive · prophecy · masque (3 mirrors · seer) · spotlight · interlude → awaken");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    /**
     * 2026-12-27 3판 새 패턴 · 새 협동 · 3페이즈 (사용자 "더 어렵고 더 많은 패턴"): 칼날 카드 (펼침 → 날아감 → 뒤집혀 터짐) · 겨우살이 (든 사람만 × 2, 나머지 무적 · 맞히면
     * 넘어감) · 상자 톱질 (갇힌 사람의 공격은 안 통함 · 동료가 부수면 풀림) · 그물 (걸린 사람만 묶임 · 밖의 사람이 매듭을 끊음) · 시긴의 그릇 · 슬레이프니르 · 나글파르 ·
     * 라그나로크 (체력 20% → 무대가 불타 좁아짐) · 협동 돌림 (하나씩)
     */
    // 환경을 따로 (mmorpg:loki_more): 같은 환경의 시험은 함께 돌아 BossLoki.forceNext (정적) 를 lokiFightGimmicks 와 서로 빼앗았음 (CI 52031896872)
    @GameTest(environment = "mmorpg:loki_more", maxTicks = 1200)
    public void lokiNewPatterns(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 1, hold);
        ServerPlayer p1 = player(h);
        ServerPlayer p2 = player(h);
        RpgNidhoggTests.put(p1, a, 0, 12);
        RpgNidhoggTests.put(p2, a, 5, 12);
        // 보스는 도전한 파티만 노림 (Bosses.allowed = 부른 사람의 파티) — 둘을 한 파티로 (아니면 협동 기믹이 사람 수 하나로 셈 · CI 52035879230)
        Parties.testParty(p1, p2);
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.assertTrue(enc != null, "summoned");
        int t0 = 60 + BossLoki.ARRIVE + 6;
        Obj def = Arena.BOSSES.obj(KEY);
        h.assertTrue(def.obj("arena").num("radius") == 36 && def.objOrNull("phase3") != null && def.obj("coop").objOrNull("saw") != null, "3rd edition rules (stage 36 · phase 3 · new co-op)");
        // 1) 칼날 카드
        h.runAfterDelay(t0, () -> {
            freeze(enc);
            BossLoki.forceNext = "cards";
        });
        h.runAfterDelay(t0 + 3, () -> {
            LokiActs.S s = BossLoki.mem(enc).acts;
            h.assertTrue(s.cards.size() >= 3 && enc.cast != null && "cards".equals(enc.cast.id) && s.eventUntil > Tasks.now(), "cards fanned " + s.cards.size());
        });
        int cardsEnd = t0 + 3 + 26 + 14 + 26 + 6;
        h.runAfterDelay(cardsEnd, () -> {
            LokiActs.S s = BossLoki.mem(enc).acts;
            h.assertTrue(s.cards.isEmpty(), "cards flew · flipped · burst " + s.cards.size());
            enc.cast = null;
            freeze(enc);
            BossLoki.forceNext = "mistletoe";
        });
        // 2) 겨우살이
        h.runAfterDelay(cardsEnd + 3, () -> {
            LokiActs.S s = BossLoki.mem(enc).acts;
            h.assertTrue(s.mist != null && s.mist.need >= 4, "mistletoe on " + (s.mist == null ? null : s.mist.need));
            java.util.UUID holder = s.mist.holder;
            ServerPlayer hp = holder.equals(p1.getUUID()) ? p1 : p2;
            ServerPlayer other = hp == p1 ? p2 : p1;
            Bosses.Hurt no = LokiActs.hurt(enc, other, 100);
            h.assertTrue(no != null && no.amount() == 0, "non-holder: immune");
            Bosses.Hurt yes = LokiActs.hurt(enc, hp, 100);
            h.assertTrue(yes != null && Math.abs(yes.amount() - 200) < 1e-6 && s.mist.hits == 1 && s.mist.holder.equals(other.getUUID()), "holder × 2 · passes on");
            s.mist.until = Tasks.now() + 1;
        });
        // 3) 상자 톱질
        h.runAfterDelay(cardsEnd + 10, () -> {
            LokiActs.S s = BossLoki.mem(enc).acts;
            h.assertTrue(s.mist == null, "mistletoe over");
            enc.cast = null;
            enc.boss.setHealth(enc.boss.getMaxHealth());
            BossLoki.mem(enc).staggerUntil = 0;
            freeze(enc);
            BossLoki.forceNext = "saw";
        });
        h.runAfterDelay(cardsEnd + 13, () -> {
            LokiActs.S s = BossLoki.mem(enc).acts;
            h.assertTrue(s.boxes.size() == 1 && s.boxes.get(0).prop != null && s.boxes.get(0).prop.isAlive(), "one box (two fighters) " + s.boxes.size());
            LokiActs.Box b = s.boxes.get(0);
            ServerPlayer in = b.who.equals(p1.getUUID()) ? p1 : p2;
            ServerPlayer out = in == p1 ? p2 : p1;
            h.assertTrue(mmorpg.fabric.skill.Status.isRooted(in), "trapped one is rooted");
            double hp0 = b.hp;
            LokiActs.propHit(enc, b.prop, in, 5000);
            h.assertTrue(b.hp == hp0, "trapped one cannot break the box");
            LokiActs.propHit(enc, b.prop, out, 100);
            h.assertTrue(b.hp < hp0, "friend breaks the box");
            LokiActs.propHit(enc, b.prop, out, b.hp + 10);
        });
        h.runAfterDelay(cardsEnd + 16, () -> {
            LokiActs.S s = BossLoki.mem(enc).acts;
            h.assertTrue(s.boxes.isEmpty() && s.sawFreed == 1 && !mmorpg.fabric.skill.Status.isRooted(p1) && !mmorpg.fabric.skill.Status.isRooted(p2), "box broken → freed");
            enc.cast = null;
            BossLoki.mem(enc).staggerUntil = 0;
            freeze(enc);
            RpgNidhoggTests.put(p1, a, 0, 12);
            RpgNidhoggTests.put(p2, a, 0, -14);
            BossLoki.forceNext = "net";
        });
        // 4) 그물 (한 사람만 걸림 — 밖의 사람이 매듭을 끊음)
        int netLand = cardsEnd + 19 + 40;
        h.runAfterDelay(netLand, () -> {
            LokiActs.S s = BossLoki.mem(enc).acts;
            h.assertTrue(s.net != null && s.net.caught.size() == 1 && s.net.knots.size() == 3, "net: one caught · three knots " + (s.net == null ? null : s.net.caught.size()));
            java.util.UUID caught = s.net.caught.iterator().next();
            ServerPlayer in = caught.equals(p1.getUUID()) ? p1 : p2;
            ServerPlayer out = in == p1 ? p2 : p1;
            var k0 = s.net.knots.get(0);
            LokiActs.propHit(enc, k0, in, 1e9);
            h.assertTrue(k0.isAlive(), "caught one cannot cut");
            for (var k : new java.util.ArrayList<>(s.net.knots)) LokiActs.propHit(enc, k, out, 1e9);
            h.assertTrue(s.netCut == 3, "three knots cut " + s.netCut);
        });
        h.runAfterDelay(netLand + 3, () -> {
            LokiActs.S s = BossLoki.mem(enc).acts;
            h.assertTrue(s.net == null && !mmorpg.fabric.skill.Status.isRooted(p1) && !mmorpg.fabric.skill.Status.isRooted(p2), "net falls apart → free");
            enc.cast = null;
            BossLoki.mem(enc).staggerUntil = 0;
            freeze(enc);
            BossLoki.forceNext = "bowl";
        });
        // 5) 시긴의 그릇 · 슬레이프니르 · 나글파르
        h.runAfterDelay(netLand + 6, () -> {
            LokiActs.S s = BossLoki.mem(enc).acts;
            h.assertTrue(s.bowl != null && s.bowl.holder != null, "bowl handed out");
            s.bowl.until = Tasks.now();
            enc.cast = null;
            freeze(enc);
            BossLoki.forceNext = "sleipnir";
        });
        h.runAfterDelay(netLand + 9, () -> {
            h.assertTrue(enc.cast != null && "sleipnir".equals(enc.cast.id) && BossLoki.mem(enc).acts.eventUntil > Tasks.now(), "sleipnir summoned");
            enc.cast = null;
            freeze(enc);
            BossLoki.forceNext = "naglfar";
        });
        h.runAfterDelay(netLand + 12, () -> {
            h.assertTrue(enc.cast != null && "naglfar".equals(enc.cast.id), "naglfar called");
            enc.cast = null;
            freeze(enc);
        });
        // 6) 3페이즈 라그나로크 (2페이즈 뒤 체력 20%)
        int p3 = netLand + 140;
        h.runAfterDelay(p3, () -> {
            BossLoki.M m = BossLoki.mem(enc);
            h.assertTrue(m.acts.bowl == null, "bowl over");
            enc.cast = null;
            m.staggerUntil = 0;
            BossLoki.phase2Now(enc, Tasks.now());
            freeze(enc);
            enc.boss.setHealth(enc.boss.getMaxHealth() * 0.19F);
            ((BossLoki) Bosses.module(KEY)).afterHurt(enc, p1, 1, enc.boss.getHealth());
            h.assertTrue(m.acts.phase3Pending, "20% → ragnarok pending");
        });
        h.runAfterDelay(p3 + 4, () -> {
            h.assertTrue(enc.cast != null && "ragnarok".equals(enc.cast.id) && BossLoki.mem(enc).acts.phase3, "ragnarok " + (enc.cast == null ? null : enc.cast.id));
        });
        h.runAfterDelay(p3 + 4 + 90 + 60, () -> {
            BossLoki.M m = BossLoki.mem(enc);
            double R = def.obj("arena").num("radius");
            h.assertTrue(m.acts.safeR > 0 && m.acts.safeR < R && enc.cdMult <= 0.66, "burning stage shrinks " + m.acts.safeR);
            // 협동 돌림: 하나씩
            m.acts.coopNext = Tasks.now();
            m.acts.bag.clear();
            m.staggerUntil = 0;
            boolean started = LokiActs.coopPick(enc, Tasks.now());
            h.assertTrue(started && LokiActs.coopActive(enc) && !LokiActs.coopPick(enc, Tasks.now()), "co-op rotation: one at a time (" + m.acts.last + ")");
            LOG.info("[loki-test] OK new patterns (cards · mistletoe · saw · net · bowl · sleipnir · naglfar) · ragnarok · co-op rotation ({})", m.acts.last);
            Parties.testLeave(p1);
            Parties.testLeave(p2);
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
        });
    }

    /** 아는 얼굴들 (싸움 밖 — 8-4): 넷 · 진짜 하나 · 맞은 얼굴은 피해 없이 기록 · 시간이 다 되면 짐 · 닫으면 모두 거둠 */
    @GameTest(environment = "mmorpg:loki", maxTicks = 200)
    public void lokiFacesLoose(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p1 = player(h);
        Vec3 c = p1.position().add(0, 0, 8);
        LokiFaces.Run r = LokiFaces.start(level, c, 6, 60, null, null);
        h.assertTrue(r.faces.size() == 4, "four faces");
        int real = 0;
        for (LokiFaces.Face f : r.faces) if (f.real) real++;
        h.assertTrue(real == 1 && r.real() != null, "one real face");
        h.runAfterDelay(5, () -> {
            for (int t = 0; t < 5; t++) LokiFaces.tick(r, Tasks.now());
            LokiFaces.Face f = r.faces.get(0);
            h.assertTrue(f.hit != null && f.hit.isAlive(), "hit box follows the face");
            float hp = f.hit.getHealth();
            f.hit.hurtServer(level, p1.damageSources().playerAttack(p1), 5F);
            h.assertTrue(r.hitFace == f && r.hitBy == p1 && f.hit.getHealth() >= hp, "hit recorded without damage");
            r.hitFace = null;
        });
        h.runAfterDelay(80, () -> {
            h.assertTrue(!LokiFaces.tick(r, Tasks.now()), "reached the middle → lost");
            LokiFaces.close(r, false);
            for (LokiFaces.Face f : r.faces) h.assertTrue(f.gone && (f.hit == null || f.hit.isRemoved()), "closed: bodies removed");
            LOG.info("[loki-test] OK faces (4 · one real · hit recorded · time out · cleanup)");
            Forms.HEADLESS.remove(p1.getUUID());
            level.getServer().getPlayerList().remove(p1);
            h.succeed();
        });
    }

    /** 공허 속 마술 무대: 다섯 단계 · 원 밖까지 (객석 계단 · 붉은 막 · 진주빛 조명) · 모든 블록이 자바로 풀림 */
    @GameTest(environment = "mmorpg:loki", maxTicks = 20)
    public void voidStagePlan(GameTestHelper h) {
        Obj ar = Arena.BOSSES.obj(KEY).obj("arena");
        int radius = (int) ar.num("radius");
        int margin = (int) ar.num("margin");
        ArenaThemes.Plan plan = ArenaThemes.arenaPlan(KEY, 123, 120, -456);
        h.assertTrue(plan != null && plan.stages().size() == 5, "five stages " + (plan == null ? null : plan.stages().size()));
        List<ArenaThemes.StageOps> ops = ArenaThemes.planOps(123, 120, -456, radius + margin, plan);
        Set<String> blocks = new HashSet<>();
        int far = 0;
        int n = 0;
        for (ArenaThemes.StageOps st : ops) {
            for (ArenaThemes.Op op : st.ops()) {
                ArenaBlocks.state(op.block(), op.states());
                blocks.add(op.block());
                if (Math.hypot(op.x() - 123, op.z() + 456) > radius + 3) far++;
                n++;
            }
        }
        h.assertTrue(ArenaBlocks.problems().isEmpty(), "unmapped " + ArenaBlocks.problems());
        h.assertTrue(blocks.contains("minecraft:crimson_stairs") && blocks.contains("minecraft:red_wool") && blocks.contains("minecraft:pearlescent_froglight")
                && blocks.contains("minecraft:shroomlight") && blocks.contains("minecraft:dark_oak_planks"), "theater blocks " + blocks);
        h.assertTrue(far > 1000 && n > 3000, "built beyond the circle (audience · arch) " + far + " / " + n);
        var seat = ArenaBlocks.state("minecraft:crimson_stairs", java.util.Map.of("facing", "south", "half", "bottom"));
        h.assertTrue(seat.toString().contains("facing=south") && seat.toString().contains("half=bottom"), "seat state " + seat);
        LOG.info("[loki-test] OK void stage plan ({} ops · {} beyond the circle)", n, far);
        h.succeed();
    }
}
