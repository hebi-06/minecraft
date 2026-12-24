package mmorpg.fabric.test;

import mmorpg.core.Obj;
import mmorpg.fabric.RpgPlayers;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.BossKit;
import mmorpg.fabric.boss.BossLaeta;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.mob.MobData;
import mmorpg.fabric.vanilla.Cutscene;
import mmorpg.fabric.vanilla.RigActor;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 2026-12-19 게임 시험 (서버) — 신의 시험 이나에 (BossLaeta, Lv.30): 등장 (벼락과 함께 — 무적 · 체력 7,600 · 뼈 몸 배우 · 북 여덟), 팔방 북 (울린 북 쪽 부채꼴에
 * lead 박 뒤 벼락 — 그 전에는 안 맞음 · 반대쪽은 무사), 넘침 (풍요 다섯 = 주는 피해 ×1.3 · 여섯째 알은 감전), 시험 통과 (체력 절반 → 거대한 형상 · 풍년가 문턱
 * 아래로는 깎이지 않음 → 풍년가 → 통과: 싸움 끝 · 재사용 대기 · 배우는 잠깐 남아 인사).
 * 필드는 신전 없이 하늘 (y 150) 의 돌 바닥 + 제단. 시험마다 멀리 (x -56_000 - 96 × 번호, z 64_000). 통과하면 [laeta-test] OK 줄.
 */
public final class RpgLaetaTests {
    private static final String KEY = "laeta";
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-laeta-test");
    private static final int R = 30; // 2026-12-23 필드 넓히기 (20 → 30 — config.js WIDEN · rules_more.json)
    private static final long FAR = Long.MAX_VALUE / 4;
    /** 소환 (60틱) + 등장 (ARRIVE 틱) 이 끝나는 때 */
    private static final int ARRIVED = 60 + BossLaeta.ARRIVE + 4;

    private static Arena.Altar field(ServerLevel level, int slot, String[] hold) {
        return RpgNidhoggTests.field(level, KEY, new BlockPos(-56_000 - slot * 96, 150, 64_000), R, hold);
    }

    private static ServerPlayer fighter(GameTestHelper h, int vit) {
        ServerPlayer sp = RpgGearTests.player(h);
        RpgPlayers.setStat(sp, "vit", vit);
        sp.setHealth(sp.getMaxHealth());
        return sp;
    }

    /** 스스로 패턴을 고르지 않게 */
    private static void freeze(Bosses.Enc enc) {
        BossLaeta.M m = BossLaeta.mem(enc);
        m.next.replaceAll((k, v) -> FAR);
        m.nextAttack = FAR;
        m.greatAt = FAR;
    }

    private static Obj def() {
        return Arena.BOSSES.obj(KEY);
    }

    /** 등장: 소환 → 벼락과 함께 내려섬 (무적 · 틀 arrive) · 체력 7,600 · 엔진 평타 없음 · 몸은 뼈 몸 배우 · 받침 위 북 여덟 · 보스 막대 이름 · 시험 보스 */
    @GameTest(environment = "mmorpg:laeta", maxTicks = 300)
    public void laetaArrives(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 0, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        RpgNidhoggTests.tough(p1, 4);
        RpgNidhoggTests.put(p1, a, 0, 10);
        h.assertTrue(Bosses.module(KEY) instanceof BossLaeta, "laeta module registered");
        h.assertTrue(Bosses.isTrial(def()), "trial boss");
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.assertTrue(enc != null, "summoned");
        h.runAfterDelay(63, () -> {
            h.assertTrue("fight".equals(enc.state) && enc.boss != null, "fight " + enc.state);
            BedrockMob b = enc.boss;
            h.assertTrue(b.getMaxHealth() == TestScale.hp(enc, 7600) && b.getHealth() == TestScale.hp(enc, 7600), "hp " + b.getHealth());
            h.assertTrue(enc.cast != null && "arrive".equals(enc.cast.id) && enc.immune, "arrival scene (immune)");
            h.assertTrue(enc.meleeAt == Long.MAX_VALUE, "engine melee off");
            // 2026-12-19 3인칭 연출: 부른 사람이 등장 장면을 봄 (카메라 거치대 · 띠 · 자막)
            Cutscene.Run run = Cutscene.runOf(p1);
            h.assertTrue(run != null && Cutscene.camOf(run) != null && Cutscene.camOf(run).isInvisible(), "watching the arrival scene");
            h.assertTrue(Cutscene.bandOf(run) != null && Cutscene.bandOf(run).getPlayers().contains(p1), "top band (boss bar) shown");
        });
        h.runAfterDelay(60 + 16, () -> {
            BedrockMob b = enc.boss;
            RigActor actor = BossLaeta.actorOf(enc);
            h.assertTrue(actor != null && actor.alive(), "bone body actor");
            h.assertTrue(actor.props() == 9, "ring + eight drums on her back " + actor.props());
            h.assertTrue(BossKit.hdist(actor.position(), b.position()) < 1e-6, "actor stands on the boss " + actor.position() + " " + b.position());
            h.assertTrue(BossLaeta.drumsOf(enc) != null, "eight drums over the stands");
            Cutscene.Run run = Cutscene.runOf(p1);
            String sub = run == null || Cutscene.barOf(run) == null ? "-" : Cutscene.barOf(run).getString();
            h.assertTrue(sub.contains("이나에") && sub.contains("받아 봐"), "bottom band subtitle (speaker + line) " + sub);
            String label = BossKit.bossLabel(30, "넘치는 벼락", "이나에");
            h.assertTrue(label.equals(MobData.get("rpg:boss_laeta").bossName()), "boss bar name " + MobData.get("rpg:boss_laeta").bossName());
        });
        h.runAfterDelay(ARRIVED + 2, () -> {
            h.assertTrue(!enc.immune, "hittable after arriving");
            h.assertTrue(!Cutscene.watching(p1), "scene over — camera back");
            h.assertTrue(mmorpg.fabric.boss.BossSky.showing(p1), "night sky for the arena");
            LOG.info("[laeta-test] sky: available {} · seen {} · rewritten {} · pushed {}", mmorpg.fabric.boss.BossSky.available(), mmorpg.fabric.boss.BossSky.seen,
                    mmorpg.fabric.boss.BossSky.rewritten, mmorpg.fabric.boss.BossSky.pushed);
            LOG.info("[laeta-test] OK summon (hp 7600) → arrival scene (camera · immune) → bolt body actor + 8 drums → fight");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    /** 팔방 북: 첫 북 (0번 — 22.5°) 이 울리면 그쪽 부채꼴에 lead 박 뒤 벼락 — 그 전에는 안 맞음, 반대쪽 (4번 북 쪽) 사람은 그때 무사 */
    @GameTest(environment = "mmorpg:laeta", maxTicks = 400)
    public void laetaDrumWedge(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 1, hold);
        ServerPlayer p1 = fighter(h, 900);
        ServerPlayer p2 = fighter(h, 900);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        double ang = Math.toRadians(22.5);
        RpgNidhoggTests.put(p1, a, Math.cos(ang) * 10, Math.sin(ang) * 10);
        RpgNidhoggTests.put(p2, a, -Math.cos(ang) * 10, -Math.sin(ang) * 10);
        Bosses.Enc enc = Bosses.summon(a, p1);
        int beat = (int) def().num("beat");
        int lead = (int) def().num("lead");
        int strikeAt = 8 + lead * beat;
        float[] hp = new float[2];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            enc.cast = null;
            Vec3 c = Arena.arenaCenter(a);
            BossLaeta.setBody(enc, c.x - 4, c.z + 4, 0);
            RpgNidhoggTests.put(p1, a, Math.cos(ang) * 10, Math.sin(ang) * 10);
            RpgNidhoggTests.put(p2, a, -Math.cos(ang) * 10, -Math.sin(ang) * 10);
            p1.setHealth(p1.getMaxHealth());
            p2.setHealth(p2.getMaxHealth());
            RpgMonsterTests.fresh(p1);
            RpgMonsterTests.fresh(p2);
            hp[0] = p1.getHealth();
            hp[1] = p2.getHealth();
            h.assertTrue(BossLaeta.drumsFrom(enc, 0, 1), "drums start");
        });
        h.runAfterDelay(ARRIVED + strikeAt - 2, () -> h.assertTrue(p1.getHealth() == hp[0], "not hit before the beat"));
        h.runAfterDelay(ARRIVED + strikeAt + 2, () -> {
            h.assertTrue(p1.getHealth() < hp[0], "struck in the drum's wedge " + hp[0] + " → " + p1.getHealth());
            h.assertTrue(p2.getHealth() == hp[1], "the opposite side is safe for now");
            LOG.info("[laeta-test] OK drum 0 sounds → its wedge struck {} ticks later, opposite side safe", lead * beat);
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
        });
    }

    /** 넘침: 쌀알 다섯 = 풍요 5 (이나에에게 주는 피해 ×(1 + atk × 5)) · 여섯째 알은 넘쳐서 감전 (피해 · 풍요 0) */
    @GameTest(environment = "mmorpg:laeta", maxTicks = 300)
    public void laetaRiceOverflow(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 2, hold);
        ServerPlayer p1 = fighter(h, 900);
        RpgNidhoggTests.put(p1, a, 0, 9);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj O = def().obj("overflow");
        int max = (int) O.num("max");
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            enc.cast = null;
            long now = Tasks.now();
            for (int i = 0; i < max; i++) BossLaeta.takeRice(enc, p1, now);
            h.assertTrue(BossLaeta.riceOf(enc, p1) == max, "rice " + BossLaeta.riceOf(enc, p1));
            Bosses.Hurt r = enc.mod.hurt(enc, p1, 100, null);
            double want = 100 * (1 + O.num("atk") * max);
            h.assertTrue(r != null && Math.abs(r.amount() - want) < 1e-6 && r.mark().contains("풍요"), "rice x" + (want / 100) + " " + r);
            p1.setHealth(p1.getMaxHealth());
            RpgMonsterTests.fresh(p1);
            float before = p1.getHealth();
            BossLaeta.takeRice(enc, p1, now);
            h.assertTrue(BossLaeta.riceOf(enc, p1) == 0, "overflowed → rice 0");
            h.assertTrue(p1.getHealth() < before, "shocked " + before + " → " + p1.getHealth());
            LOG.info("[laeta-test] OK rice {} → x{} damage, one more → shock", max, want / 100);
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    /**
     * 시험 통과: 체력 절반 아래 → 2페이즈 (거대한 형상) → 풍년가 문턱 아래로는 깎이지 않음 (문턱에서 멈춤) → 풍년가 (무적 · 기둥 위) → 통과 (싸움 끝 · 재사용 대기 ·
     * 배우는 잠깐 남아 인사)
     */
    @GameTest(environment = "mmorpg:laeta", maxTicks = 1000)
    public void laetaTrialPassed(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 3, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        RpgNidhoggTests.tough(p1, 4);
        RpgNidhoggTests.put(p1, a, 0, 9);
        Bosses.Enc enc = Bosses.summon(a, p1);
        double p2at = def().obj("phase2").num("at");
        double fin = def().obj("finale").num("at");
        int roar = (int) def().obj("phase2").num("roar");
        RigActor[] actor = new RigActor[1];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            enc.cast = null;
            BedrockMob b = enc.boss;
            b.setHealth((float) (b.getMaxHealth() * (p2at + 0.01)));
            RpgMonsterTests.fresh(p1);
            h.assertTrue(RpgNidhoggTests.hit(p1, b, 2000F), "hit");
            h.assertTrue(BossLaeta.mem(enc).phase2Pending, "phase 2 pending below " + p2at);
        });
        h.runAfterDelay(ARRIVED + 6, () -> {
            BossLaeta.M m = BossLaeta.mem(enc);
            h.assertTrue(m.phase2 && enc.immune && enc.cast != null && "awaken".equals(enc.cast.id), "awakening (immune)");
            h.assertTrue(BossLaeta.giantOf(enc) != null && BossLaeta.giantOf(enc).alive(), "giant light form rises");
        });
        h.runAfterDelay(ARRIVED + roar + 4, () -> {
            freeze(enc);
            BedrockMob b = enc.boss;
            h.assertTrue(!enc.immune, "hittable after the roar");
            b.setHealth((float) (b.getMaxHealth() * (fin + 0.02)));
            RpgMonsterTests.fresh(p1);
            h.assertTrue(RpgNidhoggTests.hit(p1, b, 5000F), "big hit");
            double floor = b.getMaxHealth() * fin;
            h.assertTrue(Math.abs(b.getHealth() - floor) < 1.5 && enc.alive, "stops at the finale floor " + b.getHealth() + " / " + floor);
            h.assertTrue(BossLaeta.mem(enc).finalePending, "finale pending");
        });
        h.runAfterDelay(ARRIVED + roar + 10, () -> {
            BossLaeta.M m = BossLaeta.mem(enc);
            h.assertTrue(m.finale && enc.immune && enc.cast != null && "finale".equals(enc.cast.id), "finale (immune)");
            actor[0] = BossLaeta.actorOf(enc);
        });
        h.runAfterDelay(ARRIVED + roar + 40, () -> h.assertTrue(BossLaeta.heightOf(enc) > 8, "on top of the lightning pillar " + BossLaeta.heightOf(enc)));
        // 풍년가 (pick — 문턱 다음 틱) 시작 뒤 passed 까지: 기둥 오름 22 + 박 20 × 8 + 마지막 두 박 16 + 50 = 248 틱, 배우는 그 뒤 70틱 남음
        h.runAfterDelay(ARRIVED + roar + 285, () -> {
            h.assertTrue("dead".equals(enc.state) && Bosses.encounterAt(a) == null, "trial passed → fight over (" + enc.state + ")");
            h.assertTrue(mmorpg.fabric.boss.BossCooldowns.leftSec(p1, a.key) > 0 && a.cooldownUntil == 0, "cooldown"); // 2026-12-24 재사용 대기는 사람마다
            h.assertTrue(actor[0] != null && actor[0].alive(), "she stays a moment to greet");
            LOG.info("[laeta-test] OK half → giant form, finale floor holds, finale → trial passed (cooldown, greeting actor)");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }
}
