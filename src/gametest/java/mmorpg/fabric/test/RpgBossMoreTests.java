package mmorpg.fabric.test;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Obj;
import mmorpg.fabric.RpgPlayers;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.BossMore;
import mmorpg.fabric.boss.BossKraken;
import mmorpg.fabric.boss.BossRain;
import mmorpg.fabric.boss.BossScarecrow;
import mmorpg.fabric.boss.BossScorpions;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.boss.MoreKraken;
import mmorpg.fabric.boss.MoreScarecrow;
import mmorpg.fabric.boss.MoreScorpions;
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
}
