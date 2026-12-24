package mmorpg.fabric.test;

import java.util.List;
import mmorpg.core.Obj;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.BossKit;
import mmorpg.fabric.boss.BossSkoll;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.gear.GearItems;
import mmorpg.fabric.mob.BedrockMob;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 5단계 게임 시험 (서버) — 스콜과 하티 (boss_skoll.js): 소환 (깨운 사람에게서 가장 먼 선돌 위 5칸 → 가운데로 뛰어내림 · 체력 15000),
 * 낮 → 밤 → 황혼 (속성 rpg:day · rpg:dusk · 텍스처 번호 rpg:phase, 깨어난 머리 · 약점 쪽 · 원거리 견제 모양), 약점 (잠든 머리 쪽 옆구리 ×1.3 · 노란 "약점") ·
 * 지침 (×1.25 · 하늘색 "지침", 둘 다면 곱함), 해와 달의 심판 (북쪽 가장자리로 물러나 무적 → 제 색 반원 밖은 즉사), 뛰다가 쓰러지면 땅에 · 보상 (보스 재료).
 * 필드는 신전 없이 하늘 (y 150) 의 돌 바닥 + 제단 (선돌 자리는 설계에서). 시험마다 멀리 (x -52_000 - 96 × 번호, z 56_000). 통과하면 [skoll-test] OK 줄.
 */
public final class RpgSkollTests {
    private static final String KEY = "skoll_hati";
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-skoll-test");
    private static final int R = 33; // 2026-12-23 필드 넓히기 (22 → 33 — config.js WIDEN · rules_more.json)
    private static final long FAR = Long.MAX_VALUE / 4;
    /** 소환 (60틱) + 등장 (울부짖음 20 · 뛰기 20 · 틀 56틱) 이 끝나는 때 */
    private static final int ARRIVED = 122;

    private static Arena.Altar field(ServerLevel level, int slot, String[] hold) {
        return RpgNidhoggTests.field(level, KEY, new BlockPos(-52_000 - slot * 96, 150, 56_000), R, hold);
    }

    /** 스스로 패턴 · 낮밤 바뀜 · 원거리 견제를 고르지 않게 (틀 pause — 걷지도 않음) */
    private static void freeze(Bosses.Enc enc) {
        BossSkoll.M m = BossSkoll.mem(enc);
        m.next.replaceAll((k, v) -> FAR);
        m.bigUntil = FAR;
        m.stance.next = FAR;
        m.judgeDone.add(0.7);
        m.judgeDone.add(0.25);
        enc.farAt = FAR;
        Bosses.cast(enc, "pause", 100000);
    }

    /** 소환: 깨운 사람에게서 가장 먼 선돌 위 (5칸) 에서 울부짖음 → 가운데로 뛰어내림 (포물선) · 체력 15000 · 낮 (rpg:phase 0 · rpg:day 1) */
    @GameTest(environment = "mmorpg:skoll", maxTicks = 300)
    public void skollArrivesFromStone(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 0, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        RpgNidhoggTests.tough(p1, 4);
        RpgNidhoggTests.put(p1, a, 0, 14);
        h.assertTrue(Bosses.module(KEY) instanceof BossSkoll, "skoll module registered");
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        List<Arena.Stone> stones = Arena.arenaFeatures(a).stones();
        h.assertTrue(stones.size() == 8, "eight standing stones in the plan " + stones.size());
        Vec3 st = stones.get(0).at();
        for (Arena.Stone s : stones) if (BossKit.hdist(s.at(), p1.position()) > BossKit.hdist(st, p1.position())) st = s.at();
        Vec3 stone = st;
        h.runAfterDelay(63, () -> {
            h.assertTrue("fight".equals(enc.state) && enc.boss != null, "fight " + enc.state);
            BedrockMob b = enc.boss;
            h.assertTrue(b.getMaxHealth() == TestScale.hp(enc, 15000) && b.getHealth() == TestScale.hp(enc, 15000), "hp " + b.getHealth());
            h.assertTrue(BossKit.hdist(b.position(), stone) < 1e-6 && Math.abs(b.getY() - c.y - 5) < 1e-6, "howls on top of the farthest stone "
                    + b.position() + " vs " + stone);
            h.assertTrue(enc.cast != null && "arrive".equals(enc.cast.id), "arrive cast");
            h.assertTrue(b.propInt("rpg:phase") == 0 && b.prop("rpg:day") == 1.0 && b.prop("rpg:dusk") == 0.0, "day look");
            h.assertTrue("sun".equals(BossSkoll.awake(enc)) && BossSkoll.weakSide(enc) == 1, "day: Skoll awake, weak = right (Hati) flank");
            h.assertFalse(enc.mod.farOk(enc, Tasks.now()), "no far shots while arriving");
        });
        h.runAfterDelay(ARRIVED, () -> {
            BedrockMob b = enc.boss;
            h.assertTrue(BossSkoll.leapOf(enc) == null, "landed");
            h.assertTrue(Math.abs(b.getY() - c.y) < 1e-6, "on the floor " + (b.getY() - c.y));
            h.assertTrue(BossKit.hdist(b.position(), c) < 1.5, "jumped down to the center disc " + BossKit.hdist(b.position(), c));
            h.assertTrue(enc.meleeAt == Long.MAX_VALUE, "engine melee off");
            h.assertTrue(BossKit.hdist(enc.home, b.position()) < 1e-6, "engine pose (home = body)");
            LOG.info("[skoll-test] OK summon (hp 15000) on the farthest stone (h 5) → leap to the center, day look");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    /** 낮 → 밤 → 황혼: 속성 rpg:day 1 → 0 · rpg:dusk 0 → 1, 텍스처 번호 rpg:phase 0 → 1 → 2, 깨어난 머리 · 약점 쪽 · 원거리 견제 모양 (태양 불씨 / 달 서리 / 번갈아) */
    @GameTest(environment = "mmorpg:skoll", maxTicks = 400)
    public void skollDayNightDusk(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 1, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        RpgNidhoggTests.tough(p1, 4);
        RpgNidhoggTests.put(p1, a, 0, 8);
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            Obj day = enc.mod.farStyle(enc);
            h.assertTrue("fire".equals(day.str("look")) && "태양 불씨".equals(day.str("name")) && day.num("burn") == 2, "day far = sun ember (fire) " + day);
            BossSkoll.swapStance(enc, Tasks.now());
            h.assertTrue("night".equals(BossSkoll.mem(enc).stance.mode) && "howl".equals(enc.cast.id), "night howl");
        });
        h.runAfterDelay(ARRIVED + 25, () -> {
            BedrockMob b = enc.boss;
            h.assertTrue(b.prop("rpg:day") == 0.0, "rpg:day 0 " + b.prop("rpg:day"));
            h.assertTrue(b.propInt("rpg:phase") == 1, "night texture (phase 1) " + b.propInt("rpg:phase"));
            h.assertTrue("moon".equals(BossSkoll.awake(enc)) && BossSkoll.weakSide(enc) == -1, "night: Hati awake, weak = left (Skoll) flank");
            Obj night = enc.mod.farStyle(enc);
            h.assertTrue("frost".equals(night.str("look")) && "달 서리".equals(night.str("name")) && night.num("burn") == 0
                    && night.obj("effect").str("id").equals("slowness") && night.obj("effect").num("amp") == 1, "night far = moon frost (slowness II) " + night);
            Vec3 from = enc.mod.farFrom(enc, night);
            h.assertTrue(BossKit.hdist(from, BossSkoll.headAt(enc, "moon")) < 1e-6, "frost from Hati's mouth");
            BossSkoll.startDusk(enc, Tasks.now());
            h.assertTrue(BossSkoll.mem(enc).dusk && Math.abs(enc.cdMult - 0.85) < 1e-9, "dusk (cooldowns x0.85)");
        });
        h.runAfterDelay(ARRIVED + 25 + 45, () -> {
            BedrockMob b = enc.boss;
            h.assertTrue(b.prop("rpg:dusk") == 1.0, "rpg:dusk 1 " + b.prop("rpg:dusk"));
            h.assertTrue(b.propInt("rpg:phase") == 2, "dusk texture (phase 2) " + b.propInt("rpg:phase"));
            h.assertTrue("both".equals(BossSkoll.awake(enc)) && BossSkoll.weakSide(enc) == 0, "dusk: both awake, no weak flank");
            String s1 = enc.mod.farStyle(enc).str("look");
            String s2 = enc.mod.farStyle(enc).str("look");
            h.assertTrue(!s1.equals(s2), "dusk far shots alternate " + s1 + " / " + s2);
            LOG.info("[skoll-test] OK day → night → dusk (rpg:day · rpg:dusk · texture phase 0 → 1 → 2, far shot ember / frost / alternating)");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    /** 약점: 잠든 머리 쪽 옆구리에서 ×1.3 (노란 "약점"), 지친 동안 ×1.25 (하늘색 "지침"), 둘 다 ×1.625 — 황혼에는 약점 없음 */
    @GameTest(environment = "mmorpg:skoll", maxTicks = 400)
    public void skollWeakFlankAndWinded(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 2, hold);
        ServerPlayer east = RpgGearTests.player(h);
        ServerPlayer west = RpgGearTests.player(h);
        ServerPlayer south = RpgGearTests.player(h);
        for (ServerPlayer p : List.of(east, west, south)) RpgNidhoggTests.tough(p, 4);
        RpgNidhoggTests.put(east, a, 8, 0);
        RpgNidhoggTests.put(west, a, -8, 0);
        RpgNidhoggTests.put(south, a, 0, 8);
        mmorpg.fabric.party.Parties.testParty(south, east, west); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, south);
        Vec3 c = Arena.arenaCenter(a);
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            // 몸 = 가운데, 북쪽을 봄 → 오른쪽 (하티) = 동쪽. 낮: 하티가 잠듦 → 동쪽 옆구리가 약점
            BossSkoll.setBody(enc, c.x, c.z, -Math.PI / 2);
            RpgNidhoggTests.put(east, a, 8, 0);
            RpgNidhoggTests.put(west, a, -8, 0);
            RpgNidhoggTests.put(south, a, 0, 8);
            BedrockMob b = enc.boss;
            h.assertTrue(BossKit.hdist(b.position(), c) < 1e-6, "body at the center");
            h.assertTrue(BossSkoll.onFlank(enc, east.position()) && !BossSkoll.onFlank(enc, west.position()) && !BossSkoll.onFlank(enc, south.position()),
                    "east = weak flank, west · south not");
            Bosses.Hurt r = enc.mod.hurt(enc, east, 100, null);
            h.assertTrue(Math.abs(r.amount() - 130) < 1e-9 && BossSkoll.WEAK_MARK.equals(r.mark()), "weak flank x1.3 + mark " + r);
            Bosses.Hurt r2 = enc.mod.hurt(enc, west, 100, null);
            h.assertTrue(Math.abs(r2.amount() - 100) < 1e-9 && r2.mark().isEmpty(), "other side plain " + r2);
            float hp0 = b.getHealth();
            h.assertTrue(RpgNidhoggTests.hit(east, b, 100F), "east hit lands");
            h.assertTrue(Math.abs(hp0 - b.getHealth() - 130) < 1e-3, "weak flank took 130 " + (hp0 - b.getHealth()));
            float hp1 = b.getHealth();
            h.assertTrue(RpgNidhoggTests.hit(west, b, 100F), "west hit lands");
            h.assertTrue(Math.abs(hp1 - b.getHealth() - 100) < 1e-3, "plain side took 100 " + (hp1 - b.getHealth()));
            // 숫자 앞 표시: 0.34.0 부터 숨김 (BOSS_HINTS.marks — 사용자 "빈틈, 약점 같은 것도 빼"), 받는 피해 ×1.3 과 모듈의 표시 (r.mark) 는 그대로.
            // 숫자는 서버 전체 상한 (동시에 도는 다른 시험의 숫자와 같이 셈) 등으로 뜨지 않을 수 있어 뜬 숫자만 봄 (2026-10-17 CI)
            List<String> nums = level.getEntitiesOfClass(Display.TextDisplay.class, b.getBoundingBox().inflate(6), d -> d.entityTags().contains(DamageNumbers.TAG))
                    .stream().map(d -> d.getText().getString()).toList();
            LOG.info("[skoll-test] damage numbers near the boss: {}", nums);
            h.assertTrue(nums.stream().noneMatch(t -> t.contains("약점")), "no weak mark on the numbers (hidden) " + nums);
            // 지침 (달빛 사냥이 끝난 뒤): ×1.25
            BossSkoll.mem(enc).windedUntil = Tasks.now() + 40;
            float hp2 = b.getHealth();
            h.assertTrue(RpgNidhoggTests.hit(south, b, 100F), "south hit lands");
            h.assertTrue(Math.abs(hp2 - b.getHealth() - 125) < 1e-3, "winded took 125 " + (hp2 - b.getHealth()));
            Bosses.Hurt r3 = enc.mod.hurt(enc, south, 100, null);
            h.assertTrue(BossSkoll.WINDED_MARK.equals(r3.mark()), "winded mark " + r3);
        });
        h.runAfterDelay(ARRIVED + 12, () -> {
            BedrockMob b = enc.boss;
            float hp = b.getHealth();
            h.assertTrue(RpgNidhoggTests.hit(east, b, 100F), "east hit again (after iframes)");
            h.assertTrue(Math.abs(hp - b.getHealth() - 162.5) < 1e-3, "weak x winded = 162.5 " + (hp - b.getHealth()));
            Bosses.Hurt r = enc.mod.hurt(enc, east, 100, null);
            h.assertTrue((BossSkoll.WEAK_MARK + BossSkoll.WINDED_MARK).equals(r.mark()), "both marks " + r);
            BossSkoll.mem(enc).windedUntil = 0;
            BossSkoll.startDusk(enc, Tasks.now());
            Bosses.Hurt r2 = enc.mod.hurt(enc, east, 100, null);
            h.assertTrue(Math.abs(r2.amount() - 100) < 1e-9 && r2.mark().isEmpty(), "dusk: no weak flank " + r2);
            LOG.info("[skoll-test] OK weak flank x1.3 (약점 — mark hidden on the number) · winded x1.25 (지침) · both x1.625 · none at dusk");
            RpgNidhoggTests.finish(h, level, a, hold, east, west, south);
        });
    }

    /** 해와 달의 심판: 북쪽 가장자리로 물러나 무적 → 표식 → 7초 뒤 제 색 반원 위는 살고, 반대 반원은 즉사 → 무적 풀림 */
    @GameTest(environment = "mmorpg:skoll", maxTicks = 400)
    public void skollJudgeKillsWrongHalf(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 3, hold);
        ServerPlayer good = RpgGearTests.player(h);
        ServerPlayer bad = RpgGearTests.player(h);
        RpgNidhoggTests.tough(good, 4);
        RpgNidhoggTests.put(good, a, 3, 9);
        RpgNidhoggTests.put(bad, a, -3, 9);
        mmorpg.fabric.party.Parties.testParty(good, bad); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, good);
        Vec3 c = Arena.arenaCenter(a);
        Obj J = enc.def.obj("judge");
        int leap = (int) J.num("leap");
        int windup = (int) J.num("windup");
        double keep = enc.def.obj("drive").num("keep");
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            BossSkoll.judge(enc, Tasks.now(), BossKit.fighters(enc), false);
            h.assertTrue(enc.immune && BossSkoll.judgeOf(enc) != null && "judge".equals(enc.cast.id), "judge: immune");
            h.assertFalse(enc.mod.farOk(enc, Tasks.now()), "no far shots during the judgement");
        });
        h.runAfterDelay(ARRIVED + leap + 8, () -> {
            BedrockMob b = enc.boss;
            BossSkoll.Judge G = BossSkoll.judgeOf(enc);
            h.assertTrue(G != null && "mark".equals(G.stage) && G.marks.size() == 2, "marked");
            h.assertTrue(Math.abs(b.getX() - c.x) < 1e-6 && Math.abs(b.getZ() - (c.z - keep)) < 1e-6 && Math.abs(b.getY() - c.y) < 1e-6, "retreated to the north edge "
                    + b.position());
            // 무적 동안 때리면 "무적"
            float hp = b.getHealth();
            RpgNidhoggTests.hit(good, b, 100F);
            h.assertTrue(b.getHealth() == hp, "immune during the judgement");
            for (BossSkoll.JudgeMark mk : G.marks) {
                boolean sun = mk.side.equals("sun");
                // good = 제 반원 (해 = 동쪽, 달 = 서쪽), bad = 반대
                boolean right = mk.p == good;
                double dx = (sun == right) ? 4 : -4;
                RpgNidhoggTests.put(mk.p, a, dx, 1);
            }
        });
        h.runAfterDelay(ARRIVED + leap + 6 + windup + 3, () -> {
            h.assertTrue(BossSkoll.judgeOf(enc) == null && !enc.immune, "verdict → not immune");
            h.assertTrue(!good.isDeadOrDying(), "on its own half survives");
            h.assertTrue(bad.isDeadOrDying(), "on the other half dies");
            LOG.info("[skoll-test] OK judgement: retreat north (immune) → marks → own half survives, other half dies");
            RpgNidhoggTests.finish(h, level, a, hold, good, bad);
        });
    }

    /** 뛰다가 쓰러지면 땅에 내려놓음 → 보상 (실버 28~40 · 골드 · 경험치 90 · 스콜의 불꽃 송곳니 · 하티의 달빛 갈기) · 재사용 대기 15분 */
    @GameTest(environment = "mmorpg:skoll", maxTicks = 300)
    public void skollKilledMidLeapRewards(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 4, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        RpgNidhoggTests.tough(p1, 4);
        RpgNidhoggTests.put(p1, a, 0, 15);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        int windup = (int) enc.def.obj("pounce").num("windup");
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            RpgNidhoggTests.put(p1, a, 0, 15);
            h.assertTrue(BossSkoll.pounce(enc, Tasks.now(), BossKit.fighters(enc)), "pounce on the far player");
        });
        h.runAfterDelay(ARRIVED + windup + 6, () -> {
            BedrockMob b = enc.boss;
            h.assertTrue(BossSkoll.leapOf(enc) != null && b.getY() - c.y > 1, "mid-leap " + (b.getY() - c.y));
            int xp0 = p1.totalExperience;
            b.setHealth(10F);
            h.assertTrue(RpgNidhoggTests.hit(p1, b, 50F), "killing blow");
            h.assertTrue(Bosses.encounterAt(a) == null && "dead".equals(enc.state), "encounter over");
            h.assertTrue(Math.abs(b.getY() - c.y) < 1e-6, "put on the ground before dying " + (b.getY() - c.y));
            int em = RpgGearTests.silver(p1);
            int fang = RpgGearTests.countIn(p1, GearItems.byId("rpg:skoll_fang"));
            int mane = RpgGearTests.countIn(p1, GearItems.byId("rpg:hati_mane"));
            h.assertTrue(em >= 28 && em <= 40, "silver " + em);
            h.assertTrue(RpgGearTests.bossGold(p1, KEY), "0.21.0 boss gold " + RpgGearTests.gold(p1) + " in " + java.util.Arrays.toString(mmorpg.core.Economy.bossGold(KEY)));
            h.assertTrue(fang >= 2 && fang <= 4 && mane >= 2 && mane <= 4, "boss materials " + fang + " / " + mane);
            h.assertTrue(p1.totalExperience - xp0 == 90, "xp " + (p1.totalExperience - xp0));
            h.assertTrue(mmorpg.fabric.boss.BossCooldowns.leftSec(p1, a.key) > 890 && a.cooldownUntil == 0, "cooldown 15 min (per player)"); // 2026-12-24 사람마다
            LOG.info("[skoll-test] OK killed mid-leap → grounded, rewards (emerald {} · fang {} · mane {} · xp 90) · cooldown", em, fang, mane);
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    // ------------------------------------------------------------ 2026-12-04 새 패턴

    private static void vit(ServerPlayer... ps) {
        for (ServerPlayer p : ps) {
            mmorpg.fabric.RpgPlayers.setStat(p, "vit", 150);
            RpgNidhoggTests.tough(p, 0);
            p.setHealth(p.getMaxHealth());
            p.clearFire();
        }
    }

    /** 가운데 c 에서 선돌 i 쪽으로 (가운데에서 r 칸) — 월드 자리 */
    private static Vec3 along(Bosses.Unit u, Vec3 from, Vec3 to, double k) {
        return new Vec3(from.x + (to.x - from.x) * k, from.y, from.z + (to.z - from.z) * k);
    }

    /** 선돌 튕기기 질주: 선돌 셋을 차례로 (같은 선돌 없음, 줄 14칸 넘게) → 노려봄 1초 → 줄을 따라 달려 줄 위 사람을 침 → 선돌 앞에 멈춰 참 → 지나간 줄에 불 자국 (줄 위 사람 피해 + 불) → 숨 고르기 → 끝 */
    @GameTest(environment = "mmorpg:skoll", maxTicks = 500)
    public void skollDashBouncesOffStones(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 5, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        ServerPlayer p2 = RpgGearTests.player(h);
        RpgNidhoggTests.put(p1, a, 0, 8);
        RpgNidhoggTests.put(p2, a, 0, -8);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = enc.def.obj("dash");
        int aim = (int) d.num("aim");
        int run = (int) d.num("run");
        int kick = (int) d.num("kick");
        int rest = (int) d.num("rest");
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            vit(p1, p2);
            BossSkoll.setBody(enc, c.x, c.z, Math.PI / 2);
            RpgNidhoggTests.put(p2, a, 0, -14);
            h.assertTrue(BossSkoll.dash(enc, Tasks.now(), List.of(p1)), "dash starts");
            BossSkoll.Dash D = BossSkoll.dashOf(enc);
            h.assertTrue(D.order.size() == 3 && D.order.stream().distinct().count() == 3, "three different stones " + D.order);
            h.assertTrue(BossKit.hdist(c, D.stops.get(0)) >= d.num("min") - 1e-6, "first line long enough");
            for (int k = 1; k < 3; k++) h.assertTrue(BossKit.hdist(D.stops.get(k - 1), D.stops.get(k)) >= d.num("min") - 1e-6, "line " + k + " long enough");
            // p1 을 첫 줄 가운데에
            Vec3 mid = along(enc, c, D.stops.get(0), 0.5);
            p1.snapTo(mid.x, c.y, mid.z, 0F, 0F);
            float h1 = p1.getHealth();
            h.runAfterDelay(aim + run + 1, () -> {
                h.assertTrue(BossKit.hdist(BossSkoll.bodyOf(enc), D.stops.get(0)) < 0.05, "stopped by the first stone " + BossKit.hdist(BossSkoll.bodyOf(enc), D.stops.get(0)));
                h.assertTrue("kick".equals(D.stage) && BossSkoll.trailsOf(enc).size() == 1, "kick + trail");
                h.assertTrue(p1.getHealth() < h1, "the dash hit the player on the line " + h1 + " → " + p1.getHealth());
                // p2 를 불 자국 위 (첫 줄 1/4) 에
                BossSkoll.Trail t = BossSkoll.trailsOf(enc).get(0);
                h.assertTrue(t.fire(), "day → fire trail");
                Vec3 q = along(enc, t.a(), t.b(), 0.25);
                p2.snapTo(q.x, c.y, q.z, 0F, 0F);
                float h2 = p2.getHealth();
                h.runAfterDelay(22, () -> {
                    h.assertTrue(p2.getHealth() < h2 && p2.getRemainingFireTicks() > 0, "fire trail burns " + h2 + " → " + p2.getHealth());
                });
            });
            int total = aim + 3 * (run + kick) + rest;
            h.runAfterDelay(total + 3, () -> {
                h.assertTrue(BossSkoll.dashOf(enc) == null, "dash over");
                h.assertTrue(BossKit.hdist(BossSkoll.bodyOf(enc), D.stops.get(2)) < 0.05, "ends by the third stone");
                h.assertTrue(BossSkoll.trailsOf(enc).size() == 3, "three trails");
                LOG.info("[skoll-test] OK dash: three stones · line hit · stops by each stone · fire trails burn · rest");
                RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
            });
        });
    }

    /** 해와 달의 사슬: 낮 = 해 선돌 넷의 소품 · 이름표 → 하나를 깨면 그 줄은 없고 눈빛이 꺼짐 → 벽이 서면 소품이 치워지고 벽 위 사람은 불 · 피해, 깬 줄 위는 안전 → 끝 */
    @GameTest(environment = "mmorpg:skoll", maxTicks = 400)
    public void skollChainsWallsAndBrokenStone(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 6, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        ServerPlayer p2 = RpgGearTests.player(h);
        RpgNidhoggTests.put(p1, a, -6, 3);
        RpgNidhoggTests.put(p2, a, -6, -3);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = enc.def.obj("chains");
        int windup = (int) d.num("windup");
        int last = (int) d.num("last");
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            vit(p1, p2);
            BossSkoll.setBody(enc, c.x - 8, c.z, Math.PI);
            h.assertTrue(BossSkoll.chains(enc, Tasks.now()), "chains start");
            BossSkoll.Chains C = BossSkoll.chainsOf(enc);
            List<Arena.Stone> st = enc.feat.stones();
            h.assertTrue(C.stones.size() == 4 && C.stones.stream().allMatch(i -> st.get(i).sun()), "day: the four sun stones " + C.stones);
            h.assertTrue(C.props.size() == 4, "four stone props");
            int broken = C.stones.get(0);
            int live = C.stones.get(2);
            net.minecraft.world.entity.Entity prop = C.props.get(broken);
            h.assertTrue(BossSkoll.labelOf(enc, prop) != null, "stone label");
            h.assertTrue(RpgNidhoggTests.hit(p1, prop, (float) d.num("hp") + 50F), "hit the stone");
            h.assertTrue(C.broken.contains(broken) && !C.props.containsKey(broken) && BossSkoll.mem(enc).darkUntil.containsKey(broken), "stone broken → dark");
            Arena.Cell eye = enc.feat.groups("eye").get(broken).cells().get(0);
            h.assertTrue(level.getBlockState(new BlockPos(eye.x(), eye.y(), eye.z())).is(net.minecraft.world.level.block.Blocks.POLISHED_TUFF), "eye light out");
            h.runAfterDelay(windup + 2, () -> {
                h.assertTrue(C.props.isEmpty(), "props gone when the walls rise");
                Vec3 on = along(enc, BossSkoll.wallFrom(enc, live), c, 0.5);
                Vec3 off = along(enc, BossSkoll.wallFrom(enc, broken), c, 0.5);
                h.assertTrue(BossSkoll.onWall(enc, on) && !BossSkoll.onWall(enc, off), "live wall / broken line");
                p1.snapTo(on.x, c.y, on.z, 0F, 0F);
                p2.snapTo(off.x, c.y, off.z, 0F, 0F);
                float h1 = p1.getHealth();
                float h2 = p2.getHealth();
                h.runAfterDelay(12, () -> {
                    h.assertTrue(p1.getHealth() < h1 && p1.getRemainingFireTicks() > 0, "sun wall burns " + h1 + " → " + p1.getHealth());
                    h.assertTrue(p2.getHealth() >= h2, "broken line safe " + h2 + " → " + p2.getHealth());
                });
            });
            h.runAfterDelay(windup + last + 3, () -> {
                h.assertTrue(BossSkoll.chainsOf(enc) == null, "chains over");
                Bosses.endEncounter(enc, "manual");
                h.assertTrue(level.getBlockState(new BlockPos(eye.x(), eye.y(), eye.z())).is(net.minecraft.world.level.block.Blocks.SHROOMLIGHT), "eye restored at the end");
                LOG.info("[skoll-test] OK chains: four sun stones · break one → no wall, eye dark · live wall burns · broken line safe · restored");
                RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
            });
        });
    }

    /** 일식: 원판이 가장자리부터 먹힘 → 최대 체력 4% 를 깎으면 멈춤 (원판 되돌림 · 지침 ×1.3) → 다시 일식 → 폭발: 선돌 뒤는 피해 절반 */
    @GameTest(environment = "mmorpg:skoll", maxTicks = 600)
    public void skollEclipseStopOrBlast(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 7, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        ServerPlayer p2 = RpgGearTests.player(h);
        RpgNidhoggTests.put(p1, a, 3, 6);
        RpgNidhoggTests.put(p2, a, -3, 6);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = enc.def.obj("eclipse");
        int time = (int) d.num("time");
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            vit(p1, p2);
            BossSkoll.startDusk(enc, Tasks.now());
            Bosses.cast(enc, "pause", 100000);
            h.assertTrue(BossSkoll.eclipse(enc, Tasks.now()), "eclipse starts");
            BossSkoll.Eclipse E = BossSkoll.eclipseOf(enc);
            Arena.Cell edge = E.order.get(0);
            BlockPos ep = new BlockPos(edge.x(), edge.y(), edge.z());
            net.minecraft.world.level.block.state.BlockState before = level.getBlockState(ep);
            h.runAfterDelay(40, () -> {
                h.assertTrue(E.eaten > 0 && level.getBlockState(ep).is(mmorpg.fabric.boss.ArenaBlocks.state("minecraft:black_concrete", null).getBlock()), "the edge is eaten first " + E.eaten);
                // 4% 를 깎음 → 멈춤
                h.assertTrue(RpgNidhoggTests.hit(p1, enc.boss, enc.boss.getMaxHealth() * 0.045F), "big hit");
                h.runAfterDelay(2, () -> {
                    BossSkoll.M m = BossSkoll.mem(enc);
                    h.assertTrue(BossSkoll.eclipseOf(enc) == null && m.tiredUntil > Tasks.now(), "stopped → tired");
                    h.assertTrue(level.getBlockState(ep).equals(before), "disc restored " + level.getBlockState(ep));
                    float hp = enc.boss.getHealth();
                    h.assertTrue(RpgNidhoggTests.hit(p2, enc.boss, 100F), "hit while tired");
                    h.assertTrue(Math.abs(hp - enc.boss.getHealth() - 130F) < 1F, "tired x1.3 " + (hp - enc.boss.getHealth()));
                    m.tiredUntil = 0;
                    enc.staggerUntil = 0;
                    Bosses.cast(enc, "pause", 100000);
                    // 다시 → 폭발: p1 은 선돌 0 뒤, p2 는 트인 곳
                    h.assertTrue(BossSkoll.eclipse(enc, Tasks.now()), "eclipse again");
                    BossSkoll.Eclipse E2 = BossSkoll.eclipseOf(enc);
                    Vec3 sm = BossSkoll.stoneMid(enc, 0);
                    Vec3 out = new Vec3(sm.x + (sm.x - c.x) / BossKit.hdist(sm, c) * 1.4, c.y, sm.z + (sm.z - c.z) / BossKit.hdist(sm, c) * 1.4);
                    p1.snapTo(out.x, c.y, out.z, 0F, 0F);
                    RpgNidhoggTests.put(p2, a, 0, 9);
                    vit(p1, p2);
                    h.assertTrue(BossSkoll.behindStone(enc, p1.position()) && !BossSkoll.behindStone(enc, p2.position()), "p1 behind a stone, p2 in the open");
                    h.runAfterDelay((int) (E2.blastAt - Tasks.now()) + 2, () -> {
                        float l1 = p1.getMaxHealth() - p1.getHealth();
                        float l2 = p2.getMaxHealth() - p2.getHealth();
                        h.assertTrue(BossSkoll.eclipseOf(enc) == null, "blast done");
                        h.assertTrue(l2 > 0 && l1 > 0 && l1 < l2 * 0.75F, "behind the stone halves the blast " + l1 + " vs " + l2);
                        h.assertTrue(level.getBlockState(ep).equals(before), "disc restored after the blast");
                        LOG.info("[skoll-test] OK eclipse: edge eaten first · 4% stops it (tired x1.3, disc restored) · blast halved behind a stone");
                        RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
                    });
                });
            });
        });
    }
}
