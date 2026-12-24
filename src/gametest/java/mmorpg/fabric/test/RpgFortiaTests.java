package mmorpg.fabric.test;

import mmorpg.core.Obj;
import mmorpg.fabric.RpgPlayers;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.BossFortia;
import mmorpg.fabric.boss.BossKit;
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
 * 2026-12-19 게임 시험 (서버) — 신의 시험 포르티아 (BossFortia, Lv.45 — 5장 5-5 「성지의 맞짱」): 등장 (티아 — 맨주먹 변장 · 무적 · 체력 21,000 · 3인칭 연출),
 * 받아치기 (금빛 번쩍임 동안 정면에서 치면 돌진이 멎고 빈틈 — 뒤에서 치면 안 됨), 발 박기 (반격 자세 — 친 사람이 반격당하고 받는 피해 × cut), 타는 테 (가장자리에
 * 선 사람은 타고 포르티아 회복), 시험 통과 (체력 60% → 변장이 타오르고 포르티아 → 마지막 문턱 아래로는 깎이지 않음 → 물러서지 않는 불: 해일 동안 그녀 곁에 버티면
 * 통과 · 싸움 끝 · 재사용 대기).
 * 필드는 신전 없이 하늘 (y 150) 의 돌 바닥 + 제단. 시험마다 멀리 (x -60_000 - 96 × 번호, z 64_000). 통과하면 [fortia-test] OK 줄.
 */
public final class RpgFortiaTests {
    private static final String KEY = "fortia";
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-fortia-test");
    private static final int R = 16;
    private static final long FAR = Long.MAX_VALUE / 4;
    /** 소환 (60틱) + 등장 (ARRIVE 틱) 이 끝나는 때 */
    private static final int ARRIVED = 60 + BossFortia.ARRIVE + 4;

    private static Arena.Altar field(ServerLevel level, int slot, String[] hold) {
        return RpgNidhoggTests.field(level, KEY, new BlockPos(-60_000 - slot * 96, 150, 64_000), R, hold);
    }

    private static ServerPlayer fighter(GameTestHelper h, int vit) {
        ServerPlayer sp = RpgGearTests.player(h);
        RpgPlayers.setStat(sp, "vit", vit);
        sp.setHealth(sp.getMaxHealth());
        return sp;
    }

    /** 스스로 패턴을 고르지 않게 */
    private static void freeze(Bosses.Enc enc) {
        BossFortia.M m = BossFortia.mem(enc);
        m.next.replaceAll((k, v) -> FAR);
        m.nextAttack = FAR;
        m.wallAt = FAR;
    }

    private static Obj def() {
        return Arena.BOSSES.obj(KEY);
    }

    /** 등장: 소환 → 화로가 타오르며 티아가 섬 (무적 · 틀 arrive · 3인칭 연출) · 체력 21,000 · 몸은 티아 모습의 뼈 몸 배우 · 해 질 녘 하늘 · 보스 막대 이름 · 시험 보스 */
    @GameTest(environment = "mmorpg:fortia", maxTicks = 320)
    public void fortiaArrives(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 0, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        RpgNidhoggTests.tough(p1, 4);
        RpgNidhoggTests.put(p1, a, 0, 9);
        h.assertTrue(Bosses.module(KEY) instanceof BossFortia, "fortia module registered");
        h.assertTrue(Bosses.isTrial(def()), "trial boss");
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.assertTrue(enc != null, "summoned");
        h.runAfterDelay(63, () -> {
            h.assertTrue("fight".equals(enc.state) && enc.boss != null, "fight " + enc.state);
            BedrockMob b = enc.boss;
            h.assertTrue(b.getMaxHealth() == TestScale.hp(enc, 21000) && b.getHealth() == TestScale.hp(enc, 21000), "hp " + b.getHealth());
            h.assertTrue(enc.cast != null && "arrive".equals(enc.cast.id) && enc.immune, "arrival scene (immune)");
            h.assertTrue(enc.meleeAt == Long.MAX_VALUE, "engine melee off");
            Cutscene.Run run = Cutscene.runOf(p1);
            h.assertTrue(run != null && Cutscene.camOf(run) != null, "watching the arrival scene");
        });
        h.runAfterDelay(60 + 40, () -> {
            RigActor actor = BossFortia.actorOf(enc);
            h.assertTrue(actor != null && actor.alive() && "tia".equals(BossFortia.actorKind(enc)), "Tia (disguise) actor " + BossFortia.actorKind(enc));
            String label = BossKit.bossLabel(45, "물러서지 않는 불", "포르티아");
            h.assertTrue(label.equals(MobData.get("rpg:boss_fortia").bossName()), "boss bar name " + MobData.get("rpg:boss_fortia").bossName());
        });
        h.runAfterDelay(ARRIVED + 2, () -> {
            h.assertTrue(!enc.immune, "hittable after arriving");
            h.assertTrue(!Cutscene.watching(p1), "scene over — camera back");
            h.assertTrue(mmorpg.fabric.boss.BossSky.showing(p1), "sunset sky for the arena");
            LOG.info("[fortia-test] OK summon (hp 21000) → arrival scene (camera · immune) → Tia actor (disguise) → fight");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    /** 받아치기: 박치기 돌진의 금빛 번쩍임 동안 뒤에서 치면 그대로 · 정면에서 치면 돌진이 멎고 (틀 없음) 빈틈 */
    @GameTest(environment = "mmorpg:fortia", maxTicks = 400)
    public void fortiaParry(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 1, hold);
        ServerPlayer front = fighter(h, 900);
        ServerPlayer back = fighter(h, 900);
        mmorpg.fabric.party.Parties.testParty(front, back);
        RpgNidhoggTests.put(front, a, 6, 0);
        RpgNidhoggTests.put(back, a, -6, 0);
        Bosses.Enc enc = Bosses.summon(a, front);
        Obj X = def().obj("headbutt");
        int wu = (int) X.num("windup");
        int flash = (int) X.num("flash");
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            enc.cast = null;
            Vec3 c = Arena.arenaCenter(a);
            // 화로 (가운데) 를 비켜: 포르티아는 가운데에서 3칸 남쪽 · 앞 (+x) 을 봄
            BossFortia.setBody(enc, c.x, c.z + 3, 0);
            RpgNidhoggTests.put(front, a, 4, 3);
            RpgNidhoggTests.put(back, a, -4, 3);
            h.assertTrue(BossFortia.dashAt(enc, "headbutt", new Vec3(1, 0, 0)), "headbutt starts");
        });
        // 번쩍임 동안: 뒤에서 치면 받아치기 아님
        h.runAfterDelay(ARRIVED + wu - flash + 2, () -> {
            long now = Tasks.now();
            h.assertTrue(BossFortia.flashing(enc, now), "golden flash window");
            RpgMonsterTests.fresh(back);
            enc.mod.hurt(enc, back, 50, null);
            h.assertTrue(BossFortia.countsOf(enc)[0] == 0 && enc.cast != null && "headbutt".equals(enc.cast.id), "a hit from behind is no parry");
            enc.mod.hurt(enc, front, 50, null);
            h.assertTrue(BossFortia.countsOf(enc)[0] == 1, "parried from the front");
            h.assertTrue(enc.cast == null && BossFortia.mem(enc).move == null, "dash stopped");
            h.assertTrue(BossFortia.opened(enc, Tasks.now()), "opening after the parry");
            Bosses.Hurt r = enc.mod.hurt(enc, front, 100, null);
            h.assertTrue(r != null && Math.abs(r.amount() - 100 * (1 + def().obj("opening").num("bonus"))) < 1e-6, "opening bonus " + r);
            LOG.info("[fortia-test] OK golden flash: hit from behind → nothing, from the front → parried (dash stopped · opening)");
            RpgNidhoggTests.finish(h, level, a, hold, front, back);
        });
    }

    /** 발 박기: 반격 자세 동안 친 사람은 반격당함 (피해) · 받는 피해 × cut. 타는 테: 가장자리에 선 사람은 타고 포르티아가 회복 */
    @GameTest(environment = "mmorpg:fortia", maxTicks = 400)
    public void fortiaStanceAndEdge(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 2, hold);
        ServerPlayer p1 = fighter(h, 900);
        ServerPlayer p2 = fighter(h, 900);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        RpgNidhoggTests.put(p1, a, 3, 3);
        RpgNidhoggTests.put(p2, a, -8, 3);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Obj S = def().obj("stance");
        Obj E = def().obj("edge");
        float[] hp = new float[3];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            enc.cast = null;
            Vec3 c = Arena.arenaCenter(a);
            BossFortia.setBody(enc, c.x + 1, c.z + 3, 0);
            RpgNidhoggTests.put(p1, a, 3, 3);
            p1.setHealth(p1.getMaxHealth());
            RpgMonsterTests.fresh(p1);
            hp[0] = p1.getHealth();
            h.assertTrue(BossFortia.stance(enc, Tasks.now(), java.util.List.of(p1)), "stance starts");
            Bosses.Hurt r = enc.mod.hurt(enc, p1, 100, null);
            h.assertTrue(r != null && Math.abs(r.amount() - 100 * S.num("cut")) < 1e-6 && r.mark().contains("반격"), "stance cuts damage " + r);
            // 타는 테: p2 를 가장자리 (반지름 − band/2) 에 · 포르티아 체력을 조금 깎아 둠
            BedrockMob b = enc.boss;
            b.setHealth(b.getMaxHealth() * 0.9F);
            hp[2] = b.getHealth();
            double rr = R - E.num("band") / 2;
            RpgNidhoggTests.put(p2, a, -rr, 0);
            p2.setHealth(p2.getMaxHealth());
            RpgMonsterTests.fresh(p2);
            hp[1] = p2.getHealth();
        });
        h.runAfterDelay(ARRIVED + 6, () -> {
            h.assertTrue(p1.getHealth() < hp[0], "countered " + hp[0] + " → " + p1.getHealth());
            h.assertTrue(BossFortia.countsOf(enc)[1] >= 1, "counter count");
        });
        h.runAfterDelay(ARRIVED + 14, () -> {
            h.assertTrue(p2.getHealth() < hp[1], "burned on the edge " + hp[1] + " → " + p2.getHealth());
            h.assertTrue(enc.boss.getHealth() > hp[2] && BossFortia.countsOf(enc)[2] >= 1, "she heals " + hp[2] + " → " + enc.boss.getHealth());
            LOG.info("[fortia-test] OK stance: hit → counter + damage ×{} · edge: burned, she heals", S.num("cut"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
        });
    }

    /**
     * 시험 통과: 체력 60% 아래 → 변장이 타오르고 포르티아 (창 · 방패 모습) → 마지막 문턱 아래로는 깎이지 않음 → 물러서지 않는 불 (무적 · 거대한 불의 여신) → 해일 동안
     * 그녀 곁에 버팀 → 통과 장면 → 싸움 끝 · 재사용 대기
     */
    @GameTest(environment = "mmorpg:fortia", maxTicks = 1000)
    public void fortiaTrialPassed(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 3, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        RpgNidhoggTests.tough(p1, 4);
        RpgNidhoggTests.put(p1, a, 0, 7);
        Bosses.Enc enc = Bosses.summon(a, p1);
        double p2at = def().obj("phase2").num("at");
        double fin = def().obj("finale").num("at");
        int roar = (int) def().obj("phase2").num("roar");
        int ticks = (int) def().obj("finale").num("ticks");
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            enc.cast = null;
            BedrockMob b = enc.boss;
            b.setHealth((float) (b.getMaxHealth() * (p2at + 0.01)));
            RpgMonsterTests.fresh(p1);
            h.assertTrue(RpgNidhoggTests.hit(p1, b, 2000F), "hit");
            h.assertTrue(BossFortia.mem(enc).phase2Pending, "phase 2 pending below " + p2at);
        });
        h.runAfterDelay(ARRIVED + 6, () -> {
            BossFortia.M m = BossFortia.mem(enc);
            h.assertTrue(m.phase2 && enc.immune && enc.cast != null && "awaken".equals(enc.cast.id), "awakening (immune)");
        });
        h.runAfterDelay(ARRIVED + roar + 4, () -> {
            freeze(enc);
            h.assertTrue("fortia".equals(BossFortia.actorKind(enc)), "the disguise burned away → Fortia " + BossFortia.actorKind(enc));
            h.assertTrue(BossFortia.actorOf(enc).props() == 2, "red cape + arrows on her back " + BossFortia.actorOf(enc).props());
            BedrockMob b = enc.boss;
            h.assertTrue(!enc.immune, "hittable after the roar");
            b.setHealth((float) (b.getMaxHealth() * (fin + 0.02)));
            RpgMonsterTests.fresh(p1);
            h.assertTrue(RpgNidhoggTests.hit(p1, b, 9000F), "big hit");
            double floor = b.getMaxHealth() * fin;
            h.assertTrue(Math.abs(b.getHealth() - floor) < 1.5 && enc.alive, "stops at the finale floor " + b.getHealth() + " / " + floor);
            h.assertTrue(BossFortia.mem(enc).finalePending, "finale pending");
        });
        h.runAfterDelay(ARRIVED + roar + 10, () -> {
            BossFortia.M m = BossFortia.mem(enc);
            h.assertTrue(m.finale && enc.immune && enc.cast != null && "finale".equals(enc.cast.id), "finale (immune)");
            h.assertTrue(BossFortia.giantOf(enc) != null && BossFortia.giantOf(enc).alive(), "the giant fire goddess rises");
        });
        // 해일 동안: 그녀 곁에 버팀 (틱마다 곁에 둠 — 밀려도)
        for (int t = 12; t < ticks; t += 4) {
            h.runAfterDelay(ARRIVED + roar + 10 + t, () -> {
                Vec3 f = BossFortia.feetOf(enc);
                p1.teleportTo(f.x + 1.5, f.y, f.z);
                p1.setHealth(p1.getMaxHealth());
            });
        }
        h.runAfterDelay(ARRIVED + roar + 10 + ticks + 6, () -> {
            h.assertTrue(BossFortia.mem(enc).finaleDone && BossFortia.finaleTriesOf(enc) == 0, "held her side to the end → passed (tries " + BossFortia.finaleTriesOf(enc) + ")");
        });
        // 통과 장면 (58틱) 뒤
        h.runAfterDelay(ARRIVED + roar + 10 + ticks + 80, () -> {
            h.assertTrue("dead".equals(enc.state) && Bosses.encounterAt(a) == null, "trial passed → fight over (" + enc.state + ")");
            h.assertTrue(mmorpg.fabric.boss.BossCooldowns.leftSec(p1, a.key) > 0 && a.cooldownUntil == 0, "cooldown (per player)"); // 2026-12-24 사람마다
            LOG.info("[fortia-test] OK 60% → Fortia, finale floor holds, held her side through the tide → trial passed (cooldown)");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }
}
