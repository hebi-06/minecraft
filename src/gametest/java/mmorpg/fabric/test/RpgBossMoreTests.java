package mmorpg.fabric.test;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Obj;
import mmorpg.fabric.RpgPlayers;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.BossMore;
import mmorpg.fabric.boss.BossScarecrow;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.boss.MoreScarecrow;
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
}
