package mmorpg.fabric.test;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Obj;
import mmorpg.fabric.RpgPlayers;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.BossMore;
import mmorpg.fabric.boss.BossJormungandr;
import mmorpg.fabric.boss.BossKraken;
import mmorpg.fabric.boss.BossNidhogg;
import mmorpg.fabric.boss.BossRain;
import mmorpg.fabric.boss.BossScarecrow;
import mmorpg.fabric.boss.BossSkoll;
import mmorpg.fabric.boss.BossSurtr;
import mmorpg.fabric.boss.BossVoidKnight;
import mmorpg.fabric.boss.BossScorpions;
import mmorpg.fabric.boss.BossWorm;
import mmorpg.fabric.boss.BossYmir;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.boss.MoreJormungandr;
import mmorpg.fabric.boss.MoreKraken;
import mmorpg.fabric.boss.MoreNidhogg;
import mmorpg.fabric.boss.MoreScarecrow;
import mmorpg.fabric.boss.MoreScorpions;
import mmorpg.fabric.boss.MoreSkoll;
import mmorpg.fabric.boss.MoreSurtr;
import mmorpg.fabric.boss.MoreVoidKnight;
import mmorpg.fabric.boss.MoreWorm;
import mmorpg.fabric.boss.MoreYmir;
import net.minecraft.core.BlockPos;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 2026-12-26 필드 보스 덧붙임 (BossMore — 사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘"): 보스마다 큰 광역기 · 규칙 있는 기믹 · 싸움터.
 * 시험은 돌 바닥 필드에서 기믹을 바로 부르고 (BossMore.force) 맞는 사람 · 피한 사람의 체력을 잼.
 */
public class RpgBossMoreTests {
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-test");
    private static final long FAR = Long.MAX_VALUE / 4;
    private static final int VIT = 3000;

    static Arena.Altar field(ServerLevel level, String key, int slot, int radius, String[] hold) {
        return RpgNidhoggTests.field(level, key, new BlockPos(-70_000 - slot * 112, 150, -70_000), radius, hold);
    }

    static ServerPlayer fighter(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        RpgPlayers.setStat(sp, "vit", VIT);
        sp.setHealth(sp.getMaxHealth());
        return sp;
    }

    /** 체력을 채우고 무적 시간 없이 · 그 자리에 */
    static float ready(ServerPlayer sp, Arena.Altar a, double dx, double dz) {
        RpgNidhoggTests.put(sp, a, dx, dz);
        sp.setDeltaMovement(Vec3.ZERO);
        sp.setHealth(sp.getMaxHealth());
        RpgMonsterTests.fresh(sp);
        return sp.getHealth();
    }

    static Obj more(String key) {
        return Arena.BOSSES.obj(key).obj("more");
    }

    // ------------------------------------------------------------ 허수아비 킹

    /** 허수아비 킹이 스스로 패턴 · 덧붙임을 고르지 않게 (시험이 부르는 것만) */
    static void quietScarecrow(Bosses.Enc enc) {
        BossScarecrow.M m = BossScarecrow.mem(enc);
        if (m != null) {
            m.next.replaceAll((k, v) -> FAR);
            m.reapAt = FAR;
            m.armyAt = FAR;
            m.decoyDone.add(0.6);
            m.decoyDone.add(0.25);
        }
        enc.farAt = FAR;
        enc.meleeAt = FAR;
        BossMore.hush(enc);
    }

    /** 달밤의 대수확: 낮은 낫 = 땅에 선 사람 맞음 · 뛴 사람 무사 → 높은 낫 = 웅크린 사람 무사 · 선 사람 맞음 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 360)
    public void scarecrowWhirlJumpCrouch(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "scarecrow_king", 0, 24, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        ServerPlayer p3 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2, p3);
        RpgNidhoggTests.put(p1, a, 0, 9);
        RpgNidhoggTests.put(p2, a, 7, -6);
        RpgNidhoggTests.put(p3, a, -9, 2);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("scarecrow_king").obj("whirl");
        int jump = (int) d.num("jump");
        int wu = (int) d.num("windup");
        int lead = (int) d.num("lead");
        int gap = (int) d.num("gap");
        List<Double> per = d.numbersOrNull("periods");
        int p0 = (int) Math.round(per.get(0));
        int pp1 = (int) Math.round(per.get(1));
        long[] t0 = new long[1];
        float[] hp = new float[3];
        boolean[] jumping = {false};
        boolean[] crouching = {false};
        double floorY = a.y;
        h.onEachTick(() -> {
            // p2 은 낮은 낫 동안 떠 있음 (뜀) · p3 은 높은 낫 동안 웅크림
            if (jumping[0]) {
                p2.setPos(p2.getX(), floorY + 1.0, p2.getZ());
                p2.setOnGround(false);
            }
            p3.setShiftKeyDown(crouching[0]);
        });
        h.runAfterDelay(70, () -> {
            h.assertTrue(BossMore.state(enc) != null, "add-on state started");
            quietScarecrow(enc);
            hp[0] = ready(p1, a, 0, 9);
            hp[1] = ready(p2, a, 7, -6);
            hp[2] = ready(p3, a, -9, 2);
            enc.cast = null;
            t0[0] = Tasks.now();
            int dur = BossMore.force(enc, "whirl");
            h.assertTrue(dur > 0 && "whirl".equals(MoreScarecrow.running(enc)), "whirl starts (" + dur + ")");
            jumping[0] = true;
        });
        int lowEnd = jump + wu + lead + p0 + 2;
        h.runAfterDelay(70 + lowEnd, () -> {
            RpgMonsterTests.near(h, hp[0] - p1.getHealth(), RpgMonsterTests.scaled(h, d.num("damage")), 1e-3, "low scythe hits the one on the ground");
            h.assertTrue(p2.getHealth() == hp[1], "jumping over the low scythe: safe (" + (hp[1] - p2.getHealth()) + ")");
            h.assertTrue(p3.getHealth() < hp[2], "the low scythe also hits the third (on the ground)");
            jumping[0] = false;
            RpgNidhoggTests.put(p2, a, 7, -6);
            hp[0] = ready(p1, a, 0, 9);
            hp[1] = ready(p2, a, 7, -6);
            hp[2] = ready(p3, a, -9, 2);
            crouching[0] = true;
        });
        int highEnd = lowEnd + gap + lead + pp1;
        h.runAfterDelay(70 + highEnd, () -> {
            h.assertTrue(p3.getHealth() == hp[2], "crouching under the high scythe: safe (" + (hp[2] - p3.getHealth()) + ")");
            RpgMonsterTests.near(h, hp[1] - p2.getHealth(), RpgMonsterTests.scaled(h, d.num("damage")), 1e-3, "the high scythe hits the one standing");
            crouching[0] = false;
            LOG.info("[more-test] OK scarecrow whirl: low = jump · high = crouch ({} each pass)", d.num("damage"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2, p3);
        });
    }

    /** 까마귀 배달: 토템 곁 사람의 까마귀는 토템으로 (토템이 불탐 — 곁에 남으면 다침) · 못 넘긴 사람의 까마귀는 터짐 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 340)
    public void scarecrowPostDeliver(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "scarecrow_king", 1, 24, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        RpgNidhoggTests.put(p1, a, 0, 9);
        RpgNidhoggTests.put(p2, a, 0, -3);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("scarecrow_king").obj("post");
        int call = (int) d.num("call");
        int time = (int) d.num("time");
        int fuse = (int) d.num("fuse");
        float[] hp = new float[2];
        Vec3 c = Arena.arenaCenter(a);
        double[] totem = new double[2];
        h.runAfterDelay(70, () -> {
            quietScarecrow(enc);
            List<Vec3> ts = new ArrayList<>(enc.feat.totems());
            h.assertTrue(!ts.isEmpty(), "totems " + ts.size());
            Vec3 t = ts.get(0);
            totem[0] = t.x - c.x;
            totem[1] = t.z - c.z;
            // p1 은 토템 곁 (넘길 수 있음) · p2 는 가운데 가까이 (토템에서 멂)
            hp[0] = ready(p1, a, totem[0] + 1.2, totem[1]);
            hp[1] = ready(p2, a, 0, -3);
            enc.cast = null;
            int dur = BossMore.force(enc, "post");
            h.assertTrue(dur > 0 && "post".equals(MoreScarecrow.running(enc)), "crow post starts");
        });
        // 부르기가 끝나면 왕을 붙잡아 둠 (까마귀는 따로 — 왕이 걸어와 때리지 않게)
        h.runAfterDelay(70 + call + 10, () -> {
            Bosses.hold(enc, true);
            Bosses.cast(enc, "pause", 1000);
        });
        h.runAfterDelay(70 + call + 3, () -> {
            h.assertTrue(MoreScarecrow.delivered(enc) == 1, "the crow by the totem hops onto it (" + MoreScarecrow.delivered(enc) + ")");
            h.assertTrue(MoreScarecrow.carried(enc) == 1, "the other still carries a crow");
            hp[0] = ready(p1, a, totem[0] + 1.2, totem[1]);
        });
        h.runAfterDelay(70 + call + 1 + 8 + fuse + 3, () -> {
            RpgMonsterTests.near(h, hp[0] - p1.getHealth(), RpgMonsterTests.scaled(h, d.num("burnDamage")), 1e-3, "staying by the burning totem hurts");
            RpgNidhoggTests.put(p1, a, 0, 12);
            hp[1] = ready(p2, a, 0, -3);
        });
        h.runAfterDelay(70 + call + time + 3, () -> {
            h.assertTrue(MoreScarecrow.carried(enc) == 0, "the undelivered crow is gone");
            RpgMonsterTests.near(h, hp[1] - p2.getHealth(), RpgMonsterTests.scaled(h, d.num("blastDamage")), 1e-3, "the undelivered crow explodes on its carrier");
            LOG.info("[more-test] OK scarecrow crow post: delivered → totem burns ({}) · undelivered → blast ({})", d.num("burnDamage"), d.num("blastDamage"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
        });
    }

    /** 싸움터: 수확의 달 (주황) → 체력 절반 아래 핏빛 달 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 220)
    public void scarecrowStageMoon(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "scarecrow_king", 2, 24, hold);
        ServerPlayer p1 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 9);
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.runAfterDelay(70, () -> {
            quietScarecrow(enc);
            double[] m = MoreScarecrow.moon(enc);
            h.assertTrue(m != null && m[0] > 0.9 && m[1] > 0.5, "harvest moon (orange) " + (m == null ? null : java.util.Arrays.toString(m)));
            enc.boss.setHealth(enc.boss.getMaxHealth() * 0.45F);
        });
        h.runAfterDelay(150, () -> {
            double[] m = MoreScarecrow.moon(enc);
            h.assertTrue(BossMore.state(enc).phase2, "stage phase 2 at half hp");
            h.assertTrue(m != null && m[1] < 0.2, "blood moon " + (m == null ? null : java.util.Arrays.toString(m)));
            LOG.info("[more-test] OK scarecrow stage: harvest moon → blood moon at half hp");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    // ------------------------------------------------------------ 전갈 둘

    static void quietScorpions(Bosses.Enc enc) {
        BossScorpions.M m = BossScorpions.mem(enc);
        if (m != null) m.next.replaceAll((k, v) -> FAR);
        enc.farAt = FAR;
        for (Bosses.Unit u : enc.units) {
            u.meleeAt = FAR;
            u.farAt = FAR;
            u.cast = null;
        }
        BossMore.hush(enc);
    }

    static void pauseAll(Bosses.Enc enc, int ticks) {
        for (Bosses.Unit u : enc.units) {
            Bosses.hold(u, true);
            Bosses.cast(u, "pause", ticks);
        }
    }

    /** 전갈자리 별비: 별 (안타레스) 위에 선 사람은 맞고 · 별 · 줄에서 먼 사람은 무사 · 해가 떠 있음 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 320)
    public void scorpionStarsStrike(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "scorpions", 3, 27, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        RpgNidhoggTests.put(p1, a, 0, 9);
        RpgNidhoggTests.put(p2, a, 0, -9);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("scorpions").obj("stars");
        int at = (int) (d.num("dusk") + d.num("show") + d.num("windup"));
        float[] hp = new float[2];
        Vec3 c = Arena.arenaCenter(a);
        h.runAfterDelay(70, () -> {
            h.assertTrue(MoreScorpions.sun(enc), "desert sun in the sky");
            quietScorpions(enc);
            int dur = BossMore.force(enc, "stars");
            h.assertTrue(dur > 0, "star rain starts");
            List<Vec3> st = MoreScorpions.firstStars(enc);
            h.assertTrue(st.size() == 14, "scorpius has 14 stars (" + st.size() + ")");
            Vec3 antares = st.get(4);
            double rad = d.num("radius");
            double wid = d.num("width");
            Vec3 safe = null;
            for (int gx = -20; gx <= 20 && safe == null; gx += 2) {
                for (int gz = -20; gz <= 20 && safe == null; gz += 2) {
                    Vec3 q = new Vec3(c.x + gx, c.y, c.z + gz);
                    if (Math.hypot(gx, gz) > 20 || Math.hypot(gx - 12, gz) < 5 || Math.hypot(gx + 12, gz) < 5) continue;
                    boolean ok = true;
                    for (Vec3 g : st) if (Math.hypot(q.x - g.x, q.z - g.z) < rad + 2) ok = false;
                    for (int[] l : MoreScorpions.lines()) if (mmorpg.fabric.boss.BossKit.nearSegment(q, st.get(l[0]), st.get(l[1]), wid / 2 + 2)) ok = false;
                    if (ok) safe = q;
                }
            }
            h.assertTrue(safe != null, "a clear spot exists");
            hp[0] = ready(p1, a, antares.x - c.x, antares.z - c.z);
            hp[1] = ready(p2, a, safe.x - c.x, safe.z - c.z);
        });
        h.runAfterDelay(70 + at + 3, () -> {
            RpgMonsterTests.near(h, hp[0] - p1.getHealth(), RpgMonsterTests.scaled(h, d.num("damage")), 1e-3, "the star falls on the one at Antares");
            h.assertTrue(p2.getHealth() == hp[1], "clear of stars and lines: safe (" + (hp[1] - p2.getHealth()) + ")");
            LOG.info("[more-test] OK scorpions star rain: on a star {} · clear spot safe · sun up", d.num("damage"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
        });
    }

    /** 두 독의 중화: 다른 색 둘이 붙으면 함께 풀림 · 홀로 남은 독은 터짐 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 320)
    public void scorpionVenomsCure(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "scorpions", 4, 27, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        ServerPlayer p3 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2, p3);
        RpgNidhoggTests.put(p1, a, 0, 10);
        RpgNidhoggTests.put(p2, a, 3, 10);
        RpgNidhoggTests.put(p3, a, 0, -10);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("scorpions").obj("venoms");
        int land = (int) (d.num("spray") + d.num("fly"));
        int time = (int) d.num("time");
        float[] hp = new float[3];
        h.runAfterDelay(70, () -> {
            quietScorpions(enc);
            hp[0] = ready(p1, a, 0, 10);
            hp[1] = ready(p2, a, 3, 10);
            hp[2] = ready(p3, a, 0, -10);
            int dur = BossMore.force(enc, "venoms");
            h.assertTrue(dur > 0, "venoms start");
        });
        h.runAfterDelay(70 + 30, () -> pauseAll(enc, 1000));
        h.runAfterDelay(70 + land + 2, () -> {
            h.assertTrue(MoreScorpions.marked(enc) == 3, "three marked (" + MoreScorpions.marked(enc) + ")");
            RpgNidhoggTests.put(p2, a, 1.0, 10);
        });
        h.runAfterDelay(70 + land + 6, () -> h.assertTrue(MoreScorpions.marked(enc) == 1, "the two colours together cure each other (" + MoreScorpions.marked(enc) + " left)"));
        h.runAfterDelay(70 + land + time + 3, () -> {
            h.assertTrue(MoreScorpions.marked(enc) == 0, "the lone venom is gone");
            RpgMonsterTests.near(h, hp[2] - p3.getHealth(), RpgMonsterTests.scaled(h, d.num("damage")), 1e-3, "the lone venom bursts");
            h.assertTrue(p1.getHealth() == hp[0] && p2.getHealth() == hp[1], "the cured pair is unhurt");
            LOG.info("[more-test] OK scorpions twin venoms: sand + rock cure each other · lone burst {}", d.num("damage"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2, p3);
        });
    }

    // ------------------------------------------------------------ 크라켄

    static void quietKraken(Bosses.Enc enc) {
        BossKraken.M m = BossKraken.mem(enc);
        if (m != null) {
            m.next.replaceAll((k, v) -> FAR);
            m.addsDone.add(0.8);
            m.addsDone.add(0.45);
            m.tideDone.add(0.6);
            m.tideDone.add(0.25);
        }
        enc.farAt = FAR;
        enc.meleeAt = FAR;
        enc.cast = null;
        BossMore.hush(enc);
    }

    /** 여덟 팔의 포옹: 들린 촉수 쪽 부채꼴 (가운데에서 멀리) 은 무사 · 반대쪽 · 크라켄 곁 (안쪽) 은 맞음 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 260)
    public void krakenEmbraceGap(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "kraken", 5, 30, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        ServerPlayer p3 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2, p3);
        RpgNidhoggTests.put(p1, a, 0, 12);
        RpgNidhoggTests.put(p2, a, 0, -12);
        RpgNidhoggTests.put(p3, a, 12, 0);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("kraken").obj("embrace");
        int lead = (int) d.num("lead");
        float[] hp = new float[3];
        h.runAfterDelay(70, () -> {
            quietKraken(enc);
            int dur = BossMore.force(enc, "embrace");
            h.assertTrue(dur > 0, "embrace starts (" + dur + ")");
            double ga = MoreKraken.gapAngle(enc, 0);
            h.assertTrue(!Double.isNaN(ga), "first safe side known");
            hp[0] = ready(p1, a, Math.cos(ga) * 15, Math.sin(ga) * 15);
            hp[1] = ready(p2, a, Math.cos(ga + Math.PI) * 15, Math.sin(ga + Math.PI) * 15);
            hp[2] = ready(p3, a, Math.cos(ga) * 3.0, Math.sin(ga) * 3.0);
        });
        h.runAfterDelay(70 + 20, () -> h.assertTrue(MoreKraken.arms(enc) == 8, "eight giant arms rise (" + MoreKraken.arms(enc) + ")"));
        h.runAfterDelay(70 + lead + 3, () -> {
            h.assertTrue(p1.getHealth() == hp[0], "under the raised arm (safe wedge): safe (" + (hp[0] - p1.getHealth()) + ")");
            RpgMonsterTests.near(h, hp[1] - p2.getHealth(), RpgMonsterTests.scaled(h, d.num("damage")), 1e-3, "the opposite wedge is slammed");
            RpgMonsterTests.near(h, hp[2] - p3.getHealth(), RpgMonsterTests.scaled(h, d.num("damage")), 1e-3, "close to the kraken (inside) is slammed too");
            double g0 = MoreKraken.gapAngle(enc, 0);
            double g1 = MoreKraken.gapAngle(enc, 1);
            double step = Math.abs(Math.IEEEremainder(g1 - g0, Math.PI * 2));
            h.assertTrue(Math.abs(step - Math.PI / 4) < 1e-6, "the safe side moves one arm per wave (" + step + ")");
            LOG.info("[more-test] OK kraken embrace: raised-arm wedge safe · others {} · safe side turns 45° a wave", d.num("damage"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2, p3);
        });
    }

    /** 숨 참기: 물속에서 숨이 줄고 (화면의 공기 방울) 다 떨어지면 피해 · 공기 방울 기둥에 들어가면 숨이 차고 기둥이 터짐 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 320)
    public void krakenDelugeBreath(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "kraken", 6, 30, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        RpgNidhoggTests.put(p1, a, 0, 12);
        RpgNidhoggTests.put(p2, a, 0, -12);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("kraken").obj("deluge");
        int rise = (int) d.num("rise");
        int max = (int) d.num("breath");
        float[] hp = new float[2];
        Vec3 c = Arena.arenaCenter(a);
        h.runAfterDelay(70, () -> {
            quietKraken(enc);
            hp[0] = ready(p1, a, 0, 12);
            hp[1] = ready(p2, a, 0, -12);
            int dur = BossMore.force(enc, "deluge");
            h.assertTrue(dur > 0, "deluge starts (" + dur + ")");
        });
        h.runAfterDelay(70 + rise + 14, () -> {
            h.assertTrue(MoreKraken.maxBreath(enc) == max, "breath " + MoreKraken.maxBreath(enc));
            int b = MoreKraken.breath(enc, p1);
            h.assertTrue(b > 0 && b < max, "under water the breath runs down (" + b + ")");
            h.assertTrue(p1.getAirSupply() < p1.getMaxAirSupply() - 40, "the air bubbles show (" + p1.getAirSupply() + ")");
            List<Vec3> cols = MoreKraken.columns(enc);
            h.assertTrue(!cols.isEmpty(), "air columns rise");
            Vec3 q = cols.get(0);
            RpgNidhoggTests.put(p2, a, q.x - c.x, q.z - c.z);
        });
        h.runAfterDelay(70 + rise + 17, () -> {
            h.assertTrue(MoreKraken.used(enc) == 1, "the column bursts once used (" + MoreKraken.used(enc) + ")");
            h.assertTrue(MoreKraken.breath(enc, p2) >= max - 3, "a full breath in the column (" + MoreKraken.breath(enc, p2) + ")");
        });
        h.runAfterDelay(70 + rise + max + 3, () -> {
            h.assertTrue(MoreKraken.breath(enc, p1) == 0, "out of breath");
            RpgMonsterTests.near(h, hp[0] - p1.getHealth(), RpgMonsterTests.scaled(h, d.num("drown")), 1e-3, "out of breath: drowning hurts");
            LOG.info("[more-test] OK kraken deluge: breath {} ticks · drown {} · air column refills and bursts", max, d.num("drown"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
        });
    }

    /** 싸움터: 폭풍 (싸우는 사람에게 비) · 유령선 → 체력 절반 아래 큰 폭풍 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 220)
    public void krakenStageStorm(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "kraken", 7, 30, hold);
        ServerPlayer p1 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 12);
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.runAfterDelay(70, () -> {
            quietKraken(enc);
            h.assertTrue(MoreKraken.ship(enc), "ghost ship on the horizon");
            h.assertTrue(MoreKraken.rained(enc) == 1 && BossRain.showing(p1), "rain only for the fighter (" + MoreKraken.rained(enc) + ")");
            h.assertTrue(!MoreKraken.storm(enc), "not the big storm yet");
            enc.boss.setHealth(enc.boss.getMaxHealth() * 0.45F);
        });
        h.runAfterDelay(150, () -> {
            h.assertTrue(BossMore.state(enc).phase2 && MoreKraken.storm(enc), "big storm at half hp");
            LOG.info("[more-test] OK kraken stage: storm for fighters · ghost ship · big storm at half hp");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    // ------------------------------------------------------------ 거대 웜

    static void quietWorm(Bosses.Enc enc) {
        BossWorm.M m = BossWorm.mem(enc);
        if (m != null) {
            m.next.replaceAll((k, v) -> FAR);
            m.tremorDone.add(0.7);
            m.tremorDone.add(0.45);
            m.tremorDone.add(0.2);
        }
        enc.farAt = FAR;
        enc.meleeAt = FAR;
        enc.cast = null;
        BossMore.hush(enc);
    }

    /** 지하 질주: 길 위에 선 사람은 맞고 · 길 · 굴에서 먼 사람은 무사 · 마지막 굴 둘레는 솟구침에 맞음 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 420)
    public void wormRunPath(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "great_worm", 8, 29, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        ServerPlayer p3 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2, p3);
        RpgNidhoggTests.put(p1, a, 0, 12);
        RpgNidhoggTests.put(p2, a, 0, -12);
        RpgNidhoggTests.put(p3, a, 12, 0);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("great_worm").obj("run");
        Vec3 c = Arena.arenaCenter(a);
        float[] hp = new float[3];
        long[] at = new long[3];
        h.runAfterDelay(70, () -> {
            quietWorm(enc);
            long t0 = Tasks.now();
            int dur = BossMore.force(enc, "run");
            h.assertTrue(dur > 0, "run starts (" + dur + ")");
            List<double[]> legs = MoreWorm.legs(enc);
            h.assertTrue(legs.size() == (int) d.num("segs"), "legs " + legs.size());
            double[] L0 = legs.get(0);
            Vec3 mid = new Vec3((L0[0] + L0[2]) / 2, c.y, (L0[1] + L0[3]) / 2);
            Vec3 burst = MoreWorm.burstSpot(enc);
            Vec3 safe = null;
            for (int gx = -22; gx <= 22 && safe == null; gx += 2) {
                for (int gz = -22; gz <= 22 && safe == null; gz += 2) {
                    Vec3 q = new Vec3(c.x + gx, c.y, c.z + gz);
                    if (Math.hypot(gx, gz) > 22 || Math.hypot(q.x - mid.x, q.z - mid.z) < 6 || Math.hypot(q.x - burst.x, q.z - burst.z) < d.num("burst") + 4) continue;
                    boolean ok = true;
                    for (double[] L : legs) {
                        if (mmorpg.fabric.boss.BossKit.nearSegment(q, new Vec3(L[0], c.y, L[1]), new Vec3(L[2], c.y, L[3]), d.num("width") + 3)) ok = false;
                    }
                    if (ok) safe = q;
                }
            }
            h.assertTrue(safe != null, "a spot away from the run exists");
            hp[0] = ready(p1, a, mid.x - c.x, mid.z - c.z);
            hp[1] = ready(p2, a, safe.x - c.x, safe.z - c.z);
            RpgNidhoggTests.put(p3, a, safe.x - c.x + 1.0, safe.z - c.z);
            at[0] = (long) L0[5] - t0;
            at[1] = MoreWorm.burstAt(enc) - t0;
            at[2] = (long) legs.get(legs.size() - 1)[5] - t0;
            // 길 0 이 끝난 뒤 · 마지막 굴 솟구침 뒤를 잼
            h.runAfterDelay((int) at[0] + 2, () -> {
                RpgMonsterTests.near(h, hp[0] - p1.getHealth(), RpgMonsterTests.scaled(h, d.num("damage")), 1e-3, "the head runs over the one on the path");
                h.assertTrue(p2.getHealth() == hp[1], "away from the run: safe (" + (hp[1] - p2.getHealth()) + ")");
            });
            h.runAfterDelay((int) at[2] + 1, () -> hp[2] = ready(p3, a, burst.x - c.x + 2.0, burst.z - c.z));
            h.runAfterDelay((int) at[1] + 9, () -> {
                RpgMonsterTests.near(h, hp[2] - p3.getHealth(), RpgMonsterTests.scaled(h, d.num("burstDamage")), 1e-3, "the worm bursts out of the last hole");
                h.assertTrue(p2.getHealth() == hp[1], "away from the run: still safe");
                LOG.info("[more-test] OK worm run: path {} · burst {} · away safe", d.num("damage"), d.num("burstDamage"));
                RpgNidhoggTests.finish(h, level, a, hold, p1, p2, p3);
            });
        });
    }

    /** 소리 돌: 돌 곁에 서면 돌이 울려 웜이 돌로 (표식이 풀리고 어지러워함 · 무적이 풀림) · 못 울리면 표식이 붙은 사람 발밑에서 솟구침 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 460)
    public void wormStonesLure(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "great_worm", 9, 29, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        RpgNidhoggTests.put(p1, a, 0, 12);
        RpgNidhoggTests.put(p2, a, 0, -12);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("great_worm").obj("stones");
        Vec3 c = Arena.arenaCenter(a);
        int sink = (int) d.num("sink");
        int charge = (int) d.num("charge");
        int lure = (int) d.num("lure");
        int daze = (int) d.num("daze");
        int gap = (int) d.num("gap");
        int time = (int) d.num("time");
        float[] hp = new float[2];
        ServerPlayer[] prey = new ServerPlayer[1];
        Vec3[] stone = new Vec3[1];
        h.runAfterDelay(70, () -> {
            quietWorm(enc);
            hp[0] = ready(p1, a, 0, 12);
            hp[1] = ready(p2, a, 0, -12);
            int dur = BossMore.force(enc, "stones");
            h.assertTrue(dur > 0, "stones start (" + dur + ")");
        });
        int r0 = sink + 16;
        h.runAfterDelay(70 + r0 + 2, () -> {
            h.assertTrue(MoreWorm.prey(enc) != null, "the worm hunts someone");
            List<Vec3> st = MoreWorm.stoneSpots(enc);
            h.assertTrue(st.size() == (int) d.num("stones"), "sound stones " + st.size());
            stone[0] = st.get(0);
            RpgNidhoggTests.put(p2, a, stone[0].x - c.x, stone[0].z - c.z);
        });
        h.runAfterDelay(70 + r0 + 2 + charge + 3, () -> {
            h.assertTrue(MoreWorm.lures(enc) == 1 && MoreWorm.prey(enc) == null, "standing by the stone rings it: the worm is lured (" + MoreWorm.lures(enc) + ")");
            Vec3 away = new Vec3(stone[0].x + (c.x - stone[0].x) * 0.5, c.y, stone[0].z + (c.z - stone[0].z) * 0.5);
            hp[1] = ready(p2, a, away.x - c.x, away.z - c.z);
        });
        int strike = r0 + 2 + charge + lure + 8;
        h.runAfterDelay(70 + strike + 4, () -> {
            h.assertTrue(p2.getHealth() == hp[1], "stepped away from the rung stone: safe (" + (hp[1] - p2.getHealth()) + ")");
            h.assertTrue(!enc.immune, "the dazed worm can be hit");
        });
        int r1 = strike + 40 + daze + gap + 4;
        h.runAfterDelay(70 + r1, () -> {
            prey[0] = MoreWorm.prey(enc);
            h.assertTrue(prey[0] != null, "second hunt");
            hp[0] = prey[0].getHealth();
        });
        h.runAfterDelay(70 + r1 + time + 8, () -> {
            h.assertTrue(MoreWorm.preyHits(enc) >= 1, "unlured: the worm bursts under the hunted one");
            RpgMonsterTests.near(h, hp[0] - prey[0].getHealth(), RpgMonsterTests.scaled(h, d.num("preyDamage")), 1e-3, "the hunted one is hit");
            LOG.info("[more-test] OK worm sound stones: rung stone lures the worm (dazed) · unlured bursts under the hunted ({})", d.num("preyDamage"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
        });
    }

    /** 싸움터: 흙먼지 하늘 · 먼 땅의 거대한 웜 → 체력 절반 아래 2단계 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 260)
    public void wormStageFar(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "great_worm", 10, 29, hold);
        ServerPlayer p1 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 12);
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.runAfterDelay(70, () -> {
            quietWorm(enc);
            h.assertTrue(mmorpg.fabric.boss.BossSky.showing(p1), "dusty sky for the fighter");
            enc.boss.setHealth(enc.boss.getMaxHealth() * 0.45F);
        });
        h.runAfterDelay(200, () -> {
            h.assertTrue(MoreWorm.bigStage(enc), "stage 2 at half hp");
            h.assertTrue(MoreWorm.farWorms(enc) >= 1, "giant worms breach far away (" + MoreWorm.farWorms(enc) + ")");
            LOG.info("[more-test] OK worm stage: dusty sky · far worms breach · stage 2 at half hp");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    // ------------------------------------------------------------ 요르문간드

    static void quietJorm(Bosses.Enc enc) {
        BossJormungandr.M m = BossJormungandr.mem(enc);
        if (m != null) {
            m.next.replaceAll((k, v) -> FAR);
            m.ringDone.add(0.5);
            m.ringDone.add(0.2);
        }
        enc.farAt = FAR;
        enc.meleeAt = FAR;
        enc.cast = null;
        BossMore.hush(enc);
    }

    /** 세계뱀의 낙하: 띠 위에 선 사람은 맞고 · 띠 밖은 무사 · 띠에 남은 독 웅덩이는 다치게 함 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 300)
    public void jormFallLane(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "jormungandr", 11, 30, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        ServerPlayer p3 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2, p3);
        RpgNidhoggTests.put(p1, a, 0, 6);
        RpgNidhoggTests.put(p2, a, 0, -6);
        RpgNidhoggTests.put(p3, a, 6, 0);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("jormungandr").obj("fall");
        Vec3 c = Arena.arenaCenter(a);
        float[] hp = new float[3];
        h.runAfterDelay(70, () -> {
            quietJorm(enc);
            long t0 = Tasks.now();
            int dur = BossMore.force(enc, "fall");
            h.assertTrue(dur > 0, "fall starts (" + dur + ")");
            List<double[]> lanes = MoreJormungandr.lanes(enc);
            h.assertTrue(lanes.size() == 1, "one lane (" + lanes.size() + ")");
            double[] L = lanes.get(0);
            double len = Math.hypot(L[2] - L[0], L[3] - L[1]);
            double ux = (L[2] - L[0]) / len;
            double uz = (L[3] - L[1]) / len;
            Vec3 mid = new Vec3(L[0] + ux * len * 0.5, c.y, L[1] + uz * len * 0.5);
            double off = d.num("width") / 2 + 4.5;
            hp[0] = ready(p1, a, mid.x - c.x, mid.z - c.z);
            hp[1] = ready(p2, a, mid.x - c.x - uz * off, mid.z - c.z + ux * off);
            RpgNidhoggTests.put(p3, a, mid.x - c.x + uz * off, mid.z - c.z - ux * off);
            long end = MoreJormungandr.fallEnd(enc) - t0;
            h.runAfterDelay((int) end - 1, () -> {
                RpgMonsterTests.near(h, hp[0] - p1.getHealth(), RpgMonsterTests.scaled(h, d.num("damage")), 1e-3, "the falling serpent hits the one on the lane");
                h.assertTrue(p2.getHealth() == hp[1], "off the lane: safe (" + (hp[1] - p2.getHealth()) + ")");
            });
            h.runAfterDelay((int) end + 1, () -> hp[2] = ready(p3, a, mid.x - c.x + ux * 3, mid.z - c.z + uz * 3));
            h.runAfterDelay((int) end + 13, () -> {
                h.assertTrue(hp[2] - p3.getHealth() >= RpgMonsterTests.scaled(h, d.num("poolDamage")) - 1e-3, "the venom pool on the lane hurts (" + (hp[2] - p3.getHealth()) + ")");
                h.assertTrue(p2.getHealth() == hp[1], "off the lane: still safe");
                LOG.info("[more-test] OK jormungandr fall: lane {} · off the lane safe · venom pool", d.num("damage"));
                RpgNidhoggTests.finish(h, level, a, hold, p1, p2, p3);
            });
        });
    }

    /** 독니의 사슬: 멀리 떨어지면 끊어짐 · 사슬을 가로지르면 다침 · 끊지 못한 사슬은 두 끝이 터짐 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 320)
    public void jormChainsSnap(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "jormungandr", 12, 30, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        ServerPlayer p3 = fighter(h);
        ServerPlayer p4 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2, p3, p4);
        RpgNidhoggTests.put(p1, a, 5, 0);
        RpgNidhoggTests.put(p2, a, 0, 5);
        RpgNidhoggTests.put(p3, a, -5, 0);
        RpgNidhoggTests.put(p4, a, 0, -5);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("jormungandr").obj("chains");
        int spit = (int) d.num("spit");
        int time = (int) d.num("time");
        float[] hp = new float[4];
        h.runAfterDelay(70, () -> {
            quietJorm(enc);
            hp[0] = ready(p1, a, 5, 0);
            hp[1] = ready(p2, a, 0, 5);
            hp[2] = ready(p3, a, -5, 0);
            hp[3] = ready(p4, a, 0, -5);
            int dur = BossMore.force(enc, "chains");
            h.assertTrue(dur > 0, "chains start (" + dur + ")");
        });
        h.runAfterDelay(70 + spit + 2, () -> {
            h.assertTrue(MoreJormungandr.links(enc) == 2, "two chains for four (" + MoreJormungandr.links(enc) + ")");
            // p1 · p3 (맞은편끼리) 는 멀리 떨어짐 — p2 · p4 는 그대로
            RpgNidhoggTests.put(p1, a, 11, 0);
            RpgNidhoggTests.put(p3, a, -11, 0);
        });
        h.runAfterDelay(70 + spit + 6, () -> {
            h.assertTrue(MoreJormungandr.breaks(enc) == 1, "far apart: the chain snaps (" + MoreJormungandr.breaks(enc) + ")");
            hp[0] = ready(p1, a, 0.3, 0);
        });
        h.runAfterDelay(70 + spit + 10, () -> h.assertTrue(hp[0] - p1.getHealth() >= RpgMonsterTests.scaled(h, d.num("cross")) - 1e-3,
                "crossing another chain hurts (" + (hp[0] - p1.getHealth()) + ")"));
        h.runAfterDelay(70 + spit + 12, () -> {
            RpgNidhoggTests.put(p1, a, 12, 12);
            hp[1] = p2.getHealth();
        });
        h.runAfterDelay(70 + spit + time + 3, () -> {
            h.assertTrue(MoreJormungandr.bursts(enc) == 1, "the unbroken chain bursts (" + MoreJormungandr.bursts(enc) + ")");
            h.assertTrue(hp[1] - p2.getHealth() >= RpgMonsterTests.scaled(h, d.num("burst")) - 1e-3, "its ends are hit (" + (hp[1] - p2.getHealth()) + ")");
            LOG.info("[more-test] OK jormungandr chains: far apart snaps · crossing hurts · unbroken bursts {}", d.num("burst"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2, p3, p4);
        });
    }

    /** 싸움터: 수평선의 똬리 → 체력 절반 아래 2단계 (입장 연출이 끝나야 싸움이 시작되므로 똬리가 솟을 때를 기다림 — CI 51925231082: 80틱엔 아직) */
    @GameTest(environment = "mmorpg:boss", maxTicks = 420)
    public void jormStageCoils(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "jormungandr", 13, 30, hold);
        ServerPlayer p1 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 6);
        Bosses.Enc enc = Bosses.summon(a, p1);
        boolean[] seen = {false, false};
        h.onEachTick(() -> {
            if (seen[0] || MoreJormungandr.coilsUp(enc) < 1) return;
            seen[0] = true;
            seen[1] = mmorpg.fabric.boss.BossSky.showing(p1);
            quietJorm(enc);
            enc.boss.setHealth(enc.boss.getMaxHealth() * 0.45F);
        });
        h.runAfterDelay(360, () -> {
            h.assertTrue(seen[0], "serpent coils rise on the horizon (" + MoreJormungandr.coilsUp(enc) + ")");
            h.assertTrue(seen[1], "sunset sky for the fighter");
            h.assertTrue(MoreJormungandr.bigStage(enc), "stage 2 at half hp");
            LOG.info("[more-test] OK jormungandr stage: coils on the horizon · sunset · stage 2 at half hp");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    // ------------------------------------------------------------ 니드호그

    static void quietNidhogg(Bosses.Enc enc) {
        BossNidhogg.M m = BossNidhogg.mem(enc);
        if (m != null) {
            m.next.replaceAll((k, v) -> FAR);
            m.flightDone.add(0.75);
            m.flightDone.add(0.4);
        }
        enc.farAt = FAR;
        enc.meleeAt = FAR;
        enc.cast = null;
        BossMore.hush(enc);
    }

    /** 부패의 꽃: 고리가 터질 때 그 고리에 선 사람은 맞고 · 니드호그 밑 (가운데 start 칸 안) 은 무사 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 320)
    public void nidhoggBloomWave(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "nidhogg", 14, 33, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        RpgNidhoggTests.put(p1, a, 0, 10);
        RpgNidhoggTests.put(p2, a, 0, -10);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("nidhogg").obj("bloom");
        Vec3 c = Arena.arenaCenter(a);
        float[] hp = new float[2];
        h.runAfterDelay(110, () -> {
            quietNidhogg(enc);
            long t0 = Tasks.now();
            int dur = BossMore.force(enc, "bloom");
            h.assertTrue(dur > 0, "bloom starts (" + dur + ")");
            List<double[]> rings = MoreNidhogg.rings(enc);
            h.assertTrue(rings.size() >= 5, "rings out to the edge (" + rings.size() + ")");
            Vec3 bc = MoreNidhogg.bloomCenter(enc);
            double[] g = rings.get(2);
            double mid = (g[0] + g[1]) / 2;
            hp[0] = ready(p1, a, bc.x - c.x + mid, bc.z - c.z);
            hp[1] = ready(p2, a, bc.x - c.x - d.num("start") * 0.4, bc.z - c.z);
            h.runAfterDelay((int) ((long) g[2] - t0) - 2, () -> h.assertTrue(p1.getHealth() == hp[0], "not yet: the ring has not burst"));
            h.runAfterDelay((int) ((long) g[2] - t0) + 2, () -> {
                RpgMonsterTests.near(h, hp[0] - p1.getHealth(), RpgMonsterTests.scaled(h, d.num("damage")), 1e-3, "the rotten flowers burst on the ring");
                h.assertTrue(p2.getHealth() == hp[1], "under the dragon (inside the first ring): safe (" + (hp[1] - p2.getHealth()) + ")");
                LOG.info("[more-test] OK nidhogg bloom: ring bursts outward ({}) · under the dragon safe", d.num("damage"));
                RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
            });
        });
    }

    /** 날개 그림자: 그림자 밑을 따라간 사람은 무사 · 밖은 독비에 맞음 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 360)
    public void nidhoggShadowSafe(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "nidhogg", 15, 33, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        RpgNidhoggTests.put(p1, a, 0, 10);
        RpgNidhoggTests.put(p2, a, 0, 20);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("nidhogg").obj("shadow");
        Vec3 c = Arena.arenaCenter(a);
        float[] hp = new float[2];
        boolean[] follow = {false};
        h.onEachTick(() -> {
            if (!follow[0]) return;
            Vec3 sh = MoreNidhogg.shade(enc);
            if (sh != null) RpgNidhoggTests.put(p1, a, sh.x - c.x, sh.z - c.z);
        });
        long[] fly = new long[2];
        h.runAfterDelay(110, () -> {
            quietNidhogg(enc);
            long t0 = Tasks.now();
            hp[0] = ready(p1, a, 0, 10);
            hp[1] = ready(p2, a, 0, 20);
            int dur = BossMore.force(enc, "shadow");
            h.assertTrue(dur > 0, "shadow starts (" + dur + ")");
            long[] f = MoreNidhogg.flying(enc);
            fly[0] = f[0] - t0;
            fly[1] = f[1] - t0;
            h.runAfterDelay((int) fly[0] + 1, () -> {
                h.assertTrue(MoreNidhogg.shade(enc) != null, "the wing shadow is on the ground");
                follow[0] = true;
            });
            h.runAfterDelay((int) fly[1] - 2, () -> {
                follow[0] = false;
                h.assertTrue(MoreNidhogg.safe(enc) > 0 && MoreNidhogg.rained(enc) > 0, "safe under the shadow · rained outside (" + MoreNidhogg.safe(enc) + " / "
                        + MoreNidhogg.rained(enc) + ")");
                h.assertTrue(p1.getHealth() == hp[0], "following the shadow: safe (" + (hp[0] - p1.getHealth()) + ")");
                h.assertTrue(hp[1] - p2.getHealth() >= RpgMonsterTests.scaled(h, d.num("damage")) - 1e-3, "outside the shadow: rained on (" + (hp[1] - p2.getHealth()) + ")");
                LOG.info("[more-test] OK nidhogg wing shadow: under the shadow safe · outside rained ({} each)", d.num("damage"));
                RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
            });
        });
    }

    /** 싸움터: 담장 둘레 썩은 꽃 → 체력 절반 아래 꽃이 늘어남 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 220)
    public void nidhoggStageFlowers(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "nidhogg", 16, 33, hold);
        ServerPlayer p1 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 10);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj st = more("nidhogg").obj("stage");
        h.runAfterDelay(80, () -> {
            quietNidhogg(enc);
            h.assertTrue(MoreNidhogg.flowers(enc) == (int) st.num("flowers"), "rotten flowers by the wall (" + MoreNidhogg.flowers(enc) + ")");
            enc.boss.setHealth(enc.boss.getMaxHealth() * 0.45F);
        });
        h.runAfterDelay(160, () -> {
            h.assertTrue(MoreNidhogg.bigStage(enc), "stage 2 at half hp");
            h.assertTrue(MoreNidhogg.flowers(enc) == (int) (st.num("flowers") + st.num("flowers2")), "more flowers (" + MoreNidhogg.flowers(enc) + ")");
            LOG.info("[more-test] OK nidhogg stage: rotten flowers · more at half hp");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    // ------------------------------------------------------------ 스콜과 하티

    static void quietSkoll(Bosses.Enc enc) {
        BossSkoll.M m = BossSkoll.mem(enc);
        if (m != null) {
            m.next.replaceAll((k, v) -> FAR);
            m.judgeDone.add(0.7);
            m.judgeDone.add(0.25);
            m.stance.next = FAR;
        }
        enc.farAt = FAR;
        enc.meleeAt = FAR;
        enc.cast = null;
        BossMore.hush(enc);
    }

    /** 해와 달의 궤도: 해 · 달에 닿으면 다침 · 멀리는 무사 · 끝에 가운데 일식 폭발 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 360)
    public void skollOrbitContact(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "skoll_hati", 17, 33, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        RpgNidhoggTests.put(p1, a, 0, 10);
        RpgNidhoggTests.put(p2, a, 0, -10);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("skoll_hati").obj("orbit");
        Vec3 c = Arena.arenaCenter(a);
        int rise = (int) d.num("rise");
        int time = (int) d.num("time");
        float[] hp = new float[2];
        h.runAfterDelay(70, () -> {
            quietSkoll(enc);
            hp[1] = ready(p2, a, 0, -10);
            int dur = BossMore.force(enc, "orbit");
            h.assertTrue(dur > 0, "orbit starts (" + dur + ")");
        });
        h.runAfterDelay(70 + rise + 30, () -> {
            List<Vec3> orbs = MoreSkoll.orbs(enc);
            h.assertTrue(orbs.size() == 2, "a sun and a moon (" + orbs.size() + ")");
            Vec3 o = orbs.get(0);
            hp[0] = ready(p1, a, o.x - c.x, o.z - c.z);
        });
        h.runAfterDelay(70 + rise + 33, () -> {
            h.assertTrue(MoreSkoll.contacts(enc) >= 1, "touched by the orb");
            h.assertTrue(hp[0] - p1.getHealth() >= RpgMonsterTests.scaled(h, d.num("damage")) - 1e-3, "the orb hurts (" + (hp[0] - p1.getHealth()) + ")");
            h.assertTrue(p2.getHealth() == hp[1], "far from the orbs: safe (" + (hp[1] - p2.getHealth()) + ")");
            RpgNidhoggTests.put(p1, a, 0, 30);
        });
        h.runAfterDelay(70 + rise + time - 4, () -> hp[1] = ready(p2, a, 0.5, 0));
        h.runAfterDelay(70 + rise + time + 13, () -> {
            h.assertTrue(hp[1] - p2.getHealth() >= RpgMonsterTests.scaled(h, d.num("blastDamage")) - 1e-3, "the eclipse blast at the middle (" + (hp[1] - p2.getHealth()) + ")");
            LOG.info("[more-test] OK skoll orbit: orb contact {} · far safe · eclipse blast {}", d.num("damage"), d.num("blastDamage"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
        });
    }

    /** 하늘의 시계: 해가 뜬 쪽 (또는 달 반대쪽) 은 무사 · 반대쪽은 맞음 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 300)
    public void skollClockSides(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "skoll_hati", 18, 33, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        RpgNidhoggTests.put(p1, a, 0, 10);
        RpgNidhoggTests.put(p2, a, 0, -10);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("skoll_hati").obj("clock");
        float[] hp = new float[2];
        h.runAfterDelay(70, () -> {
            quietSkoll(enc);
            long t0 = Tasks.now();
            int dur = BossMore.force(enc, "clock");
            h.assertTrue(dur > 0, "clock starts (" + dur + ")");
            double[] r = MoreSkoll.rounds(enc).get(0);
            double safe = r[0] > 0 ? r[2] : r[3] + Math.PI;
            hp[0] = ready(p1, a, Math.cos(safe) * 10, Math.sin(safe) * 10);
            hp[1] = ready(p2, a, -Math.cos(safe) * 10, -Math.sin(safe) * 10);
            h.runAfterDelay((int) ((long) r[4] - t0) + 2, () -> {
                h.assertTrue(p1.getHealth() == hp[0], (r[0] > 0 ? "on the sun's side" : "away from the moon") + ": safe (" + (hp[0] - p1.getHealth()) + ")");
                RpgMonsterTests.near(h, hp[1] - p2.getHealth(), RpgMonsterTests.scaled(h, d.num("damage")), 1e-3, "the other side is struck");
                LOG.info("[more-test] OK skoll sky clock: {} round · safe side · other side {}", r[0] > 0 ? "sun" : "moon", d.num("damage"));
                RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
            });
        });
    }

    /** 싸움터: 깨어난 머리대로의 하늘 → 체력 절반 아래 2단계 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 220)
    public void skollStageSky(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "skoll_hati", 19, 33, hold);
        ServerPlayer p1 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 10);
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.runAfterDelay(80, () -> {
            quietSkoll(enc);
            h.assertTrue(MoreSkoll.skyShown(enc) != null && mmorpg.fabric.boss.BossSky.showing(p1), "the sky follows the awake head (" + MoreSkoll.skyShown(enc) + ")");
            enc.boss.setHealth(enc.boss.getMaxHealth() * 0.45F);
        });
        h.runAfterDelay(160, () -> {
            h.assertTrue(MoreSkoll.bigStage(enc), "stage 2 at half hp");
            LOG.info("[more-test] OK skoll stage: day / night sky · stage 2 at half hp");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    // ------------------------------------------------------------ 이미르

    static void quietYmir(Bosses.Enc enc) {
        BossYmir.M m = BossYmir.mem(enc);
        if (m != null) {
            m.next.replaceAll((k, v) -> FAR);
            m.breathDone.add(0.65);
            m.breathDone.add(0.3);
        }
        enc.farAt = FAR;
        enc.meleeAt = FAR;
        enc.cast = null;
        BossMore.hush(enc);
    }

    /** 시험 필드 바닥을 두 겹으로 (빙하 붕괴는 밑이 빈 바닥을 물로 바꾸지 않음 — 물이 새지 않게) */
    static void thicken(ServerLevel level, Arena.Altar a, int radius) {
        net.minecraft.world.level.block.state.BlockState stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        BlockPos p = a.pos();
        for (int dx = -(radius + 6); dx <= radius + 6; dx++) {
            for (int dz = -(radius + 6); dz <= radius + 6; dz++) {
                for (int dy = 2; dy <= 3; dy++) level.setBlock(new BlockPos(p.getX() + dx, p.getY() - dy, p.getZ() + dz), stone, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
    }

    /** 빙하 붕괴: 가라앉은 조각 위의 사람은 얼음물에 빠져 다침 · 나중 조각은 아직 무사 · 다시 얼면 위로 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 420)
    public void ymirBreakSink(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "ymir", 20, 36, hold);
        thicken(level, a, 36);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        RpgNidhoggTests.put(p1, a, 0, 14);
        RpgNidhoggTests.put(p2, a, 0, -14);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("ymir").obj("break");
        Vec3 c = Arena.arenaCenter(a);
        float[] hp = new float[2];
        double[][] pick = new double[2][];
        h.runAfterDelay(160, () -> {
            quietYmir(enc);
            long t0 = Tasks.now();
            int dur = BossMore.force(enc, "break");
            h.assertTrue(dur > 0, "glacier break starts (" + dur + ")");
            List<double[]> ps = MoreYmir.pieces(enc);
            h.assertTrue(ps.size() >= 12, "the ice splits into pieces (" + ps.size() + ")");
            double[] first = null;
            double[] late = null;
            for (double[] q : ps) {
                if (q[0] == 1 && q[6] >= 6 && (first == null || q[2] < first[2])) first = q;
            }
            for (double[] q : ps) if (q[0] == 1 && q[6] >= 6 && q[2] > first[2] + 50 && (late == null || q[2] > late[2])) late = q;
            h.assertTrue(first != null && late != null, "a first and a late piece");
            pick[0] = first;
            pick[1] = late;
            hp[0] = ready(p1, a, first[4] - c.x, first[5] - c.z);
            hp[1] = ready(p2, a, late[4] - c.x, late[5] - c.z);
            h.runAfterDelay((int) ((long) first[2] - t0) + 14, () -> {
                h.assertTrue(MoreYmir.sinks(enc) >= 1, "pieces sink");
                h.assertTrue(MoreYmir.dunked(enc) >= 1 && hp[0] - p1.getHealth() >= RpgMonsterTests.scaled(h, d.num("damage")) - 1e-3,
                        "in the icy water: hurt (" + (hp[0] - p1.getHealth()) + ", dunked " + MoreYmir.dunked(enc) + ")");
                h.assertTrue(p2.getHealth() == hp[1], "the late piece has not sunk yet: safe (" + (hp[1] - p2.getHealth()) + ")");
            });
            h.runAfterDelay((int) ((long) first[3] - t0) + 2, () -> {
                h.assertTrue(p1.getY() >= c.y - 0.15, "refrozen: lifted onto the ice (" + (p1.getY() - c.y) + ")");
                BlockPos q = BlockPos.containing(pick[0][4], c.y - 1, pick[0][5]);
                h.assertTrue(level.getBlockState(q).getFluidState().isEmpty(), "the floor is solid again");
                LOG.info("[more-test] OK ymir glacier break: icy water {} · late piece safe · refreeze lifts", d.num("damage"));
                RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
            });
        });
    }

    /** 발 구르기 세기: 구른 수번째 고리는 무사 · 다른 고리는 얼음 가시 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 380)
    public void ymirCountRing(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "ymir", 21, 36, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        RpgNidhoggTests.put(p1, a, 0, 14);
        RpgNidhoggTests.put(p2, a, 0, -14);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("ymir").obj("count");
        int rings = (int) d.num("rings");
        float[] hp = new float[2];
        h.runAfterDelay(160, () -> {
            quietYmir(enc);
            long t0 = Tasks.now();
            int dur = BossMore.force(enc, "count");
            h.assertTrue(dur > 0, "stomp count starts (" + dur + ")");
            int n = MoreYmir.stomps(enc).get(0);
            double R = mmorpg.fabric.boss.Arena.arenaSize(a).radius() - 1;
            double safe = R * (n - 0.5) / rings;
            int other = n == 1 ? 2 : 1;
            double bad = R * (other - 0.5) / rings;
            hp[0] = ready(p1, a, safe, 0);
            hp[1] = ready(p2, a, -bad, 0);
            long at = MoreYmir.countHitAt(enc).get(0) - t0;
            h.runAfterDelay((int) at + 2, () -> {
                h.assertTrue(p1.getHealth() == hp[0], "in ring " + n + " (the stomp count): safe (" + (hp[0] - p1.getHealth()) + ")");
                RpgMonsterTests.near(h, hp[1] - p2.getHealth(), RpgMonsterTests.scaled(h, d.num("damage")), 1e-3, "the other rings get ice spikes");
                LOG.info("[more-test] OK ymir stomp count: {} stomps · ring {} safe · others {}", n, n, d.num("damage"));
                RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
            });
        });
    }

    /** 싸움터: 눈보라 너머 서리 거인 → 체력 절반 아래 더 많이 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 320)
    public void ymirStageGiants(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "ymir", 22, 36, hold);
        ServerPlayer p1 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 14);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj st = more("ymir").obj("stage");
        h.runAfterDelay(160, () -> {
            quietYmir(enc);
            h.assertTrue(MoreYmir.giants(enc) == (int) st.num("giants"), "frost giants beyond the blizzard (" + MoreYmir.giants(enc) + ")");
            enc.boss.setHealth(enc.boss.getMaxHealth() * 0.45F);
        });
        h.runAfterDelay(250, () -> {
            h.assertTrue(MoreYmir.bigStage(enc), "stage 2 at half hp");
            h.assertTrue(MoreYmir.giants(enc) == (int) (st.num("giants") + st.num("giants2")), "more giants (" + MoreYmir.giants(enc) + ")");
            LOG.info("[more-test] OK ymir stage: frost giants · more at half hp");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    // ------------------------------------------------------------ 수르트

    /** 수르트가 스스로 패턴 · 덧붙임을 고르지 않게 (등장도 건너뜀) */
    static void quietSurtr(Bosses.Enc enc) {
        BossSurtr.skipArrive(enc);
        BossSurtr.M m = BossSurtr.mem(enc);
        if (m != null) {
            m.next.replaceAll((k, v) -> FAR);
            m.bigUntil = FAR;
        }
        enc.farAt = FAR;
        enc.meleeAt = FAR;
        enc.cast = null;
        BossMore.hush(enc);
    }

    /** 세계를 가르는 칼: 첫 칼은 앞 반쪽 (앞에 선 사람 맞음 · 뒤는 무사) → 몸을 돌린 둘째 칼은 남은 반쪽 (뒤 맞음 · 앞은 무사) */
    @GameTest(environment = "mmorpg:boss", maxTicks = 380)
    public void surtrCleaveHalves(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "surtr", 23, 30, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        RpgNidhoggTests.put(p1, a, 0, 14);
        RpgNidhoggTests.put(p2, a, 0, -14);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("surtr").obj("cleave");
        Vec3 c = Arena.arenaCenter(a);
        float[] hp = new float[2];
        h.runAfterDelay(80, () -> {
            h.assertTrue(BossMore.state(enc) != null && BossSurtr.mem(enc) != null, "the fight has started");
            quietSurtr(enc);
            // 남쪽 (+z) 을 봄 → 첫 칼은 서쪽 (오른쪽) 에서 남쪽을 지나 동쪽으로
            BossSurtr.setBody(enc, c.x, c.z, Math.PI / 2);
            long t0 = Tasks.now();
            int dur = BossMore.force(enc, "cleave");
            h.assertTrue(dur > 0, "the world-splitting blade starts (" + dur + ")");
            List<double[]> cs = MoreSurtr.cuts(enc);
            h.assertTrue(cs.size() == 2, "two cuts (" + cs.size() + ")");
            h.assertTrue(MoreSurtr.bladeLen(enc) > mmorpg.fabric.boss.Arena.arenaSize(a).radius(), "the blade reaches the field's edge (" + MoreSurtr.bladeLen(enc) + ")");
            hp[0] = ready(p1, a, 0, 14);
            hp[1] = ready(p2, a, 0, -14);
            long end0 = (long) cs.get(0)[5] - t0;
            long end1 = (long) cs.get(1)[5] - t0;
            h.runAfterDelay((int) end0 + 2, () -> {
                h.assertTrue(hp[0] - p1.getHealth() >= RpgMonsterTests.scaled(h, d.num("damage")) - 1e-3, "the front half is swept by the first cut (" + (hp[0] - p1.getHealth()) + ")");
                h.assertTrue(p2.getHealth() == hp[1], "the back half is safe from the first cut (" + (hp[1] - p2.getHealth()) + ")");
                p1.clearFire();
                p2.clearFire();
                hp[0] = ready(p1, a, 0, 14);
                hp[1] = ready(p2, a, 0, -14);
            });
            h.runAfterDelay((int) end1 + 2, () -> {
                h.assertTrue(p1.getHealth() == hp[0], "the front (already swept) is safe from the second cut (" + (hp[0] - p1.getHealth()) + ")");
                h.assertTrue(hp[1] - p2.getHealth() >= RpgMonsterTests.scaled(h, d.num("damage")) - 1e-3, "the back half is swept by the second cut (" + (hp[1] - p2.getHealth()) + ")");
                h.assertTrue(MoreSurtr.cleaveHits(enc) == 2, "one hit per cut (" + MoreSurtr.cleaveHits(enc) + ")");
                LOG.info("[more-test] OK surtr cleave: front half then back half ({} each) · the other half safe", d.num("damage"));
                RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
            });
        });
    }

    /** 불씨 돌리기: 먼 두 사람이 불씨를 받음 → 얼음 조각에 닿으면 꺼짐 · 다른 사람에게 닿으면 옮겨붙음 (더 뜨거워짐) → 끄지 못한 불씨는 둘레를 태움 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 460)
    public void surtrKindleRelay(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "surtr", 24, 30, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        ServerPlayer p3 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2, p3);
        RpgNidhoggTests.put(p1, a, 0, 26);
        RpgNidhoggTests.put(p2, a, 22, 0);
        RpgNidhoggTests.put(p3, a, -8, 0);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("surtr").obj("kindle");
        Vec3 c = Arena.arenaCenter(a);
        float[] hp = new float[3];
        long[] until = new long[1];
        h.runAfterDelay(80, () -> {
            h.assertTrue(BossMore.state(enc) != null && BossSurtr.mem(enc) != null, "the fight has started");
            quietSurtr(enc);
            BossSurtr.setBody(enc, c.x, c.z, 0);
            RpgNidhoggTests.put(p1, a, 0, 26);
            RpgNidhoggTests.put(p2, a, 22, 0);
            RpgNidhoggTests.put(p3, a, -8, 0);
            int dur = BossMore.force(enc, "kindle");
            h.assertTrue(dur > 0, "kindle starts (" + dur + ")");
            int land = (int) (d.num("hit") + d.num("fly"));
            h.runAfterDelay(land + 2, () -> {
                List<ServerPlayer> cs = MoreSurtr.carriers(enc);
                h.assertTrue(cs.size() == 2 && cs.contains(p1) && cs.contains(p2), "the two far ones get embers (" + cs.size() + ")");
                List<double[]> sh = MoreSurtr.shards(enc);
                h.assertTrue(sh.size() == 3, "ice shards: embers + 1 (" + sh.size() + ")");
                // p1 → 얼음 조각 (꺼짐) · p2 → p3 에게 닿음 (옮겨붙음)
                double[] s0 = sh.get(0);
                hp[0] = ready(p1, a, s0[0] - c.x, s0[1] - c.z);
                hp[2] = ready(p3, a, -8, 0);
                hp[1] = ready(p2, a, -7, 0);
                until[0] = MoreSurtr.emberUntil(enc, p2);
            });
            h.runAfterDelay(land + 6, () -> {
                int[] k = MoreSurtr.kindleCounts(enc);
                h.assertTrue(k[0] == 1 && !MoreSurtr.carriers(enc).contains(p1), "the ice shard douses p1's ember (" + k[0] + ")");
                h.assertTrue(MoreSurtr.shards(enc).get(0)[2] == 1, "that shard melts");
                h.assertTrue(k[1] == 1 && MoreSurtr.carriers(enc).contains(p3) && !MoreSurtr.carriers(enc).contains(p2), "the ember passes to p3 (" + k[1] + ")");
                long u3 = MoreSurtr.emberUntil(enc, p3);
                h.assertTrue(u3 == Math.max(Tasks.now() + (long) d.num("minLeft") - 5, until[0] - (long) d.num("pass")) || u3 == until[0] - (long) d.num("pass"),
                        "it burns hotter (" + (until[0] - u3) + " ticks sooner)");
                // p3 은 얼음 조각 · 다른 사람에게서 떨어진 곳에서 터지게
                Vec3 spot = null;
                for (int i = 0; i < 24 && spot == null; i++) {
                    double ang = i * Math.PI / 12;
                    Vec3 q = new Vec3(c.x + Math.cos(ang) * 12, c.y, c.z + Math.sin(ang) * 12);
                    boolean ok = true;
                    for (double[] s1 : MoreSurtr.shards(enc)) if (Math.hypot(q.x - s1[0], q.z - s1[1]) < 6) ok = false;
                    if (ok) spot = q;
                }
                h.assertTrue(spot != null, "a spot away from the ice");
                hp[2] = ready(p3, a, spot.x - c.x, spot.z - c.z);
                hp[1] = ready(p2, a, -(spot.x - c.x), -(spot.z - c.z));
                hp[0] = ready(p1, a, 0, 26);
                long left = u3 - Tasks.now();
                h.runAfterDelay((int) left + 2, () -> {
                    int[] k2 = MoreSurtr.kindleCounts(enc);
                    h.assertTrue(k2[2] == 1, "the last ember bursts (" + k2[2] + ")");
                    h.assertTrue(hp[2] - p3.getHealth() >= RpgMonsterTests.scaled(h, d.num("damage")) - 1e-3, "its holder is burnt (" + (hp[2] - p3.getHealth()) + ")");
                    h.assertTrue(p2.getHealth() == hp[1] && p1.getHealth() == hp[0], "the others far away are safe");
                    LOG.info("[more-test] OK surtr kindle: ice douses · touching passes (hotter) · held ember bursts {}", d.num("damage"));
                    RpgNidhoggTests.finish(h, level, a, hold, p1, p2, p3);
                });
            });
        });
    }

    /** 싸움터: 아지랑이 너머 불의 거인 · 노을 → 체력 절반 아래 거인이 더 · 메테오 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 320)
    public void surtrStageGiants(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "surtr", 25, 30, hold);
        ServerPlayer p1 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 16);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj st = more("surtr").obj("stage");
        h.runAfterDelay(80, () -> {
            h.assertTrue(BossMore.state(enc) != null, "the fight has started");
            quietSurtr(enc);
            h.assertTrue(MoreSurtr.giants(enc) == (int) st.num("giants"), "fire giants beyond the haze (" + MoreSurtr.giants(enc) + ")");
            h.assertTrue(mmorpg.fabric.boss.BossSky.showing(p1), "sunset sky for the fighter");
            enc.boss.setHealth(enc.boss.getMaxHealth() * 0.45F);
        });
        h.runAfterDelay(240, () -> {
            h.assertTrue(MoreSurtr.bigStage(enc), "stage 2 at half hp");
            h.assertTrue(MoreSurtr.giants(enc) == (int) (st.num("giants") + st.num("giants2")), "more giants (" + MoreSurtr.giants(enc) + ")");
            h.assertTrue(MoreSurtr.meteors(enc) >= 1, "meteors fall beyond the wall (" + MoreSurtr.meteors(enc) + ")");
            LOG.info("[more-test] OK surtr stage: fire giants · sunset · more giants and meteors at half hp");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    // ------------------------------------------------------------ 공허의 기사

    static void quietVoid(Bosses.Enc enc) {
        BossVoidKnight.M m = BossVoidKnight.mem(enc);
        if (m != null) {
            m.next.replaceAll((k, v) -> FAR);
            m.nextAttack = FAR;
            m.crossAt = FAR;
            m.move = null;
        }
        enc.farAt = FAR;
        enc.meleeAt = FAR;
        enc.cast = null;
        BossMore.hush(enc);
    }

    /** 차원 붕괴: 바깥 고리부터 공허로 — 고리에 남은 사람은 다치고 섬으로 튕겨 나옴 · 섬은 무사 · 끝나면 바닥이 다시 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 420)
    public void voidCollapseRings(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "void_knight", 26, 36, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        ServerPlayer p3 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2, p3);
        RpgNidhoggTests.put(p1, a, 3, 0);
        RpgNidhoggTests.put(p2, a, 0, 21.5);
        RpgNidhoggTests.put(p3, a, -30, 0);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("void_knight").obj("void");
        Vec3 c = Arena.arenaCenter(a);
        float[] hp = new float[3];
        h.runAfterDelay(80, () -> {
            h.assertTrue(BossMore.state(enc) != null && BossVoidKnight.mem(enc) != null, "the fight has started");
            quietVoid(enc);
            long t0 = Tasks.now();
            int dur = BossMore.force(enc, "collapse");
            h.assertTrue(dur > 0, "dimension collapse starts (" + dur + ")");
            List<double[]> rs = MoreVoidKnight.rings(enc);
            h.assertTrue(rs.size() >= 6, "rings from the edge to the island (" + rs.size() + ")");
            double keep = MoreVoidKnight.keep(enc, 0);
            double[] r3 = null;
            double[] r2 = null;
            double[] lastBack = null;
            for (double[] g : rs) {
                if (30 >= g[1] && 30 < g[2] + 0.6) r3 = g;
                if (21.5 >= g[1] && 21.5 < g[2]) r2 = g;
                if (lastBack == null || g[5] > lastBack[5]) lastBack = g;
            }
            h.assertTrue(r3 != null && r2 != null && r3[4] < r2[4], "the outer ring falls before the inner one");
            hp[0] = ready(p1, a, 3, 0);
            hp[1] = ready(p2, a, 0, 21.5);
            hp[2] = ready(p3, a, -30, 0);
            double[] g3 = r3;
            double[] g2 = r2;
            h.runAfterDelay((int) ((long) g3[4] - t0) + 4, () -> {
                h.assertTrue(hp[2] - p3.getHealth() >= RpgMonsterTests.scaled(h, d.num("damage")) - 1e-3, "the outer one falls into the void (" + (hp[2] - p3.getHealth()) + ")");
                h.assertTrue(Math.hypot(p3.getX() - c.x, p3.getZ() - c.z) <= keep + 0.2, "thrown onto the island (" + Math.hypot(p3.getX() - c.x, p3.getZ() - c.z) + ")");
                h.assertTrue(p2.getHealth() == hp[1], "the inner ring has not fallen yet");
            });
            h.runAfterDelay((int) ((long) g2[4] - t0) + 4, () -> {
                h.assertTrue(hp[1] - p2.getHealth() >= RpgMonsterTests.scaled(h, d.num("damage")) - 1e-3, "then the inner ring (" + (hp[1] - p2.getHealth()) + ")");
            });
            double[] lb = lastBack;
            h.runAfterDelay((int) ((long) lb[5] - t0) + 3, () -> {
                h.assertTrue(p1.getHealth() == hp[0], "the island is safe (" + (hp[0] - p1.getHealth()) + ")");
                BlockPos q = BlockPos.containing(c.x - 30, c.y - 1, c.z);
                h.assertTrue(!level.getBlockState(q).isAir(), "the floor is back");
                h.assertTrue(MoreVoidKnight.falls(enc) == rs.size(), "every ring fell (" + MoreVoidKnight.falls(enc) + ")");
                LOG.info("[more-test] OK void knight collapse: rings fall from the edge ({} each) · island safe · floor comes back", d.num("damage"));
                RpgNidhoggTests.finish(h, level, a, hold, p1, p2, p3);
            });
        });
    }

    /** 공허의 발자국: 먼 사람에게 표식 → 지나간 길이 공허로 (다른 사람이 밟으면 다치고 튕겨 나옴) · 멈추면 자기도 빠짐 · 시간이 지나면 다시 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 460)
    public void voidFootprints(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "void_knight", 27, 36, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        RpgNidhoggTests.put(p1, a, -10, 16);
        RpgNidhoggTests.put(p2, a, 3, 0);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj d = more("void_knight").obj("footprints");
        Obj dv = more("void_knight").obj("void");
        Vec3 c = Arena.arenaCenter(a);
        float[] hp = new float[2];
        boolean[] walk = {false};
        double[] along = {0};
        h.onEachTick(() -> {
            if (!walk[0]) return;
            along[0] += 0.25;
            RpgNidhoggTests.put(p1, a, -10 + along[0], 16);
        });
        h.runAfterDelay(80, () -> {
            h.assertTrue(BossMore.state(enc) != null && BossVoidKnight.mem(enc) != null, "the fight has started");
            quietVoid(enc);
            BossVoidKnight.setBody(enc, c.x, c.z, 0);
            hp[0] = ready(p1, a, -10, 16);
            hp[1] = ready(p2, a, 3, 0);
            int dur = BossMore.force(enc, "footprints");
            h.assertTrue(dur > 0, "void footprints start (" + dur + ")");
            int land = (int) (d.num("launch") + d.num("fly"));
            int delay = (int) d.num("delay");
            h.runAfterDelay(land + 2, () -> {
                List<ServerPlayer> bs = MoreVoidKnight.branded(enc);
                h.assertTrue(bs.size() == 1 && bs.contains(p1), "the far one gets the eye (" + bs.size() + ")");
                walk[0] = true;
            });
            h.runAfterDelay(land + 2 + 40, () -> {
                walk[0] = false;
                h.assertTrue(MoreVoidKnight.pending(enc) >= 10 && MoreVoidKnight.holes(enc) >= 1, "the walked path crumbles (" + MoreVoidKnight.pending(enc) + " · " + MoreVoidKnight.holes(enc) + ")");
                h.assertTrue(p1.getHealth() == hp[0], "walking on: the trail falls behind (" + (hp[0] - p1.getHealth()) + ")");
                hp[1] = ready(p2, a, -9.5, 16);
            });
            h.runAfterDelay(land + 2 + 44, () -> {
                h.assertTrue(hp[1] - p2.getHealth() >= RpgMonsterTests.scaled(h, dv.num("damage")) - 1e-3, "stepping on the trail: into the void (" + (hp[1] - p2.getHealth()) + ")");
                h.assertTrue(p2.getY() >= c.y - 0.2, "thrown back onto solid floor");
                hp[0] = p1.getHealth();
            });
            h.runAfterDelay(land + 2 + 40 + delay + 6, () -> {
                h.assertTrue(hp[0] - p1.getHealth() >= RpgMonsterTests.scaled(h, dv.num("damage")) - 1e-3, "standing still: the branded one falls too (" + (hp[0] - p1.getHealth()) + ")");
            });
            h.runAfterDelay(land + 2 + delay + (int) d.num("hold") + 30, () -> {
                BlockPos q = BlockPos.containing(c.x - 9.5, c.y - 1, c.z + 16);
                h.assertTrue(!level.getBlockState(q).isAir(), "the trail comes back");
                LOG.info("[more-test] OK void knight footprints: branded path crumbles · others thrown out ({}) · standing still falls · floor comes back", dv.num("damage"));
                RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
            });
        });
    }

    /** 싸움터: 하늘의 균열 · 떠도는 조각 → 체력 절반 아래 더 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 320)
    public void voidStageRifts(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, "void_knight", 28, 36, hold);
        ServerPlayer p1 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 14);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj st = more("void_knight").obj("stage");
        h.runAfterDelay(80, () -> {
            h.assertTrue(BossMore.state(enc) != null, "the fight has started");
            quietVoid(enc);
            h.assertTrue(MoreVoidKnight.rifts(enc) == (int) st.num("rifts") && MoreVoidKnight.debris(enc) == (int) st.num("debris"),
                    "void rifts in the sky · floating debris (" + MoreVoidKnight.rifts(enc) + " · " + MoreVoidKnight.debris(enc) + ")");
            h.assertTrue(mmorpg.fabric.boss.BossSky.showing(p1), "night sky for the fighter");
            enc.boss.setHealth(enc.boss.getMaxHealth() * 0.45F);
        });
        h.runAfterDelay(200, () -> {
            h.assertTrue(MoreVoidKnight.bigStage(enc), "stage 2 at half hp");
            h.assertTrue(MoreVoidKnight.rifts(enc) == (int) (st.num("rifts") + st.num("rifts2")), "more rifts (" + MoreVoidKnight.rifts(enc) + ")");
            h.assertTrue(MoreVoidKnight.debris(enc) == (int) (st.num("debris") + st.num("debris2")), "more debris (" + MoreVoidKnight.debris(enc) + ")");
            LOG.info("[more-test] OK void knight stage: rifts · debris · night → more at half hp");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }
}
