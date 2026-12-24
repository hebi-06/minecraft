package mmorpg.fabric.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.ArenaThemes;
import mmorpg.fabric.boss.BossJormungandr;
import mmorpg.fabric.boss.BossKit;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.gear.GearItems;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.skill.Kit;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 5단계 게임 시험 (서버) — 요르문간드 (boss_jormungandr.js): 소환 (체력 22000 · 엔진 평타 끔) · 헤엄 (엔진 pose — 목뿌리가 해자 가운데 원 15.75칸을
 * 한 틱에 0.18칸씩, 엔티티 = 머리 = 목뿌리 앞 3.94칸, 밀어도 다음 틱에 제자리, 속성 rpg:sink · rpg:curve · rpg:tail) ·
 * 독해 범람 (흰 고리 안 = 안 맞음, 밖 = 피해 + 독, 끝나면 모인 곳으로 돌진 예약) · 세계를 감는 고리 (틈으로 나간 사람은 살고, 담장 쪽으로 나간 사람은
 * 조이기 시작할 때 짓눌림, 고리 소품 rpg:radius 가 줄어듦) · 아홉 걸음의 독 (동료가 곁에 서면 독이 빠짐 · 9칸을 걸으면 즉사) · 처치 보상 (보스 재료 없음).
 * 필드는 신전 없이 하늘 (y 150) 의 돌 바닥 + 제단 (해자 치수는 설정). 시험마다 멀리 (x 60_000 + 80 × 번호, z 62_000). 통과하면 [jorm-test] OK 줄.
 */
public final class RpgJormungandrTests {
    private static final String KEY = "jormungandr";
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-jorm-test");
    private static final int R = 30; // 2026-12-23 필드 넓히기 (20 → 30 — config.js WIDEN · rules_more.json)
    private static final long FAR = Long.MAX_VALUE / 4;

    private static Arena.Altar field(ServerLevel level, int slot, String[] hold) {
        return RpgWormTests.field(level, KEY, new BlockPos(60_000 + slot * 80, 150, 62_000), R, hold);
    }

    /** 패턴 · 원거리 견제를 멈춤 (pause = 틀 "pause" 도 — 그동안 목만 돌림, 헤엄 시험은 틀 없이) */
    private static void quiet(Bosses.Enc enc, int pause) {
        BossJormungandr.M m = BossJormungandr.mem(enc);
        if (m != null) {
            m.next.replaceAll((k, v) -> FAR);
            m.ringDone.addAll(List.of(0.5, 0.2));
            m.bigUntil = FAR;
        }
        enc.meleeAt = FAR;
        enc.farAt = FAR;
        if (pause > 0) Bosses.cast(enc, "pause", pause);
    }

    private static double wrapPi(double a) {
        double t = Math.PI * 2;
        double w = ((a % t) + t) % t;
        return w > Math.PI ? w - t : w;
    }

    /** 몸 상태로 계산한 머리 자리 */
    private static Vec3 headOf(Bosses.Enc enc) {
        BossJormungandr.Swim sw = BossJormungandr.mem(enc).swim;
        double N = enc.def.obj("swim").num("neck");
        double y = sw.byaw + sw.nyaw;
        return new Vec3(sw.px + Math.cos(y) * N, enc.center.y, sw.pz + Math.sin(y) * N);
    }

    // ------------------------------------------------------------ 시험

    /**
     * 헤엄 (엔진 pose): 목뿌리가 해자 가운데 원 (15.75칸) 위, 20틱에 0.18 × 20 / 15.75 라디안 돎, 엔티티 = 머리 (목뿌리 앞 3.94칸) = home,
     * 엔진 평타는 꺼짐, 밀어도 다음 틱에 머리 자리로, 속성 rpg:sink 1 (해자 위) · rpg:curve (원을 따라 굽음) · rpg:tail 0
     */
    @GameTest(environment = "mmorpg:jorm", maxTicks = 200)
    public void jormSwimsAroundTheMoat(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 0, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        RpgWormTests.put(p1, a, 0, 8);
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.assertTrue(enc != null, "summoned");
        h.runAfterDelay(64, () -> {
            h.assertTrue("fight".equals(enc.state), "fight " + enc.state);
            BedrockMob b = enc.boss;
            h.assertTrue(b.getMaxHealth() == TestScale.hp(enc, 9000) && b.getHealth() == TestScale.hp(enc, 9000), "hp " + b.getHealth());
            BossJormungandr.M m = BossJormungandr.mem(enc);
            h.assertTrue(m != null && enc.meleeAt >= FAR / 2, "module started, engine melee off");
            quiet(enc, 0);
            RpgWormTests.put(p1, a, 0, 0);
            Vec3 c = Arena.arenaCenter(a);
            double radius = enc.def.obj("swim").num("radius");
            BossJormungandr.Swim sw = m.swim;
            h.assertTrue(sw.onCircle && Math.abs(BossKit.hdist(BossJormungandr.pivotOf(enc), c) - radius) < 1e-6, "pivot on the moat circle");
            h.assertTrue(BossKit.hdist(b.position(), headOf(enc)) < 1e-3 && BossKit.hdist(enc.home, b.position()) < 1e-3, "entity = head = home");
            double ang0 = sw.ang;
            int dir = sw.dir;
            h.runAfterDelay(20, () -> {
                double want = ang0 + dir * enc.def.obj("swim").num("speed") * 20 / radius;
                h.assertTrue(enc.cast == null && Math.abs(wrapPi(sw.ang - want)) < 1e-6, "swam 20 ticks along the circle " + sw.ang + " vs " + want);
                h.assertTrue(BossKit.hdist(b.position(), headOf(enc)) < 1e-3, "pose moved the entity to the head " + b.position() + " " + headOf(enc));
                h.assertTrue(Math.abs(Math.hypot(b.getX() - c.x, b.getZ() - c.z) - Math.hypot(radius, enc.def.obj("swim").num("neck"))) < 1e-3, "head ahead of the pivot");
                h.assertTrue(b.prop("rpg:sink") == 1.0, "sunk over the moat " + b.prop("rpg:sink"));
                double curve = BossJormungandr.curveFor(enc, radius, dir);
                h.assertTrue(Math.abs(b.prop("rpg:curve") - Math.round(curve * 100) / 100.0) < 0.011, "curve along the circle " + b.prop("rpg:curve") + " vs " + curve);
                h.assertTrue(Math.abs(b.prop("rpg:tail")) < 0.06, "tail straight behind " + b.prop("rpg:tail"));
                // 밀어도 다음 틱에 머리 자리로 (모듈이 매 틱 pose)
                BossKit.teleport(b, new Vec3(b.getX() + 3, b.getY(), b.getZ() - 2));
                h.runAfterDelay(2, () -> {
                    h.assertTrue(BossKit.hdist(b.position(), headOf(enc)) < 1e-3, "pushed snake is posed back " + b.position());
                    LOG.info("[jorm-test] OK swim: pivot on the 15.75 circle, 0.18/tick, entity = head = home, sink 1 · curve {} · tail 0, pushed → posed back",
                            b.prop("rpg:curve"));
                    RpgWormTests.finish(h, level, a, hold, p1);
                });
            });
        });
    }

    /** 독해 범람: 흰 고리 (안전 7.7칸) 안의 사람은 안 맞고, 밖의 사람은 독 물결 (피해 + 독) → 독이 빠지면 모인 곳으로 돌진 예약 */
    @GameTest(environment = "mmorpg:jorm", maxTicks = 300)
    public void floodSparesTheWhiteRing(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 1, hold);
        ServerPlayer in = RpgGearTests.player(h);
        ServerPlayer out = RpgGearTests.player(h);
        RpgWormTests.put(in, a, 3, 0);
        RpgWormTests.put(out, a, 15, 0); // 2026-12-23 필드 넓히기: 흰 고리 7.7 → 11.2 — 밖 사람 10 → 15
        mmorpg.fabric.party.Parties.testParty(in, out); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, in);
        h.runAfterDelay(64, () -> {
            quiet(enc, 1000);
            RpgWormTests.put(in, a, 3, 0);
            RpgWormTests.put(out, a, 15, 0);
            double safe = ArenaThemes.isleSize(KEY).safe();
            h.assertTrue(BossJormungandr.safeEdge(safe) > 11 && BossJormungandr.safeEdge(safe) < 11.5, "safe edge " + BossJormungandr.safeEdge(safe));
            float hin = in.getHealth();
            float hout = out.getHealth();
            BossJormungandr.flood(enc, Tasks.now());
            BossJormungandr.M m = BossJormungandr.mem(enc);
            h.assertTrue(m.flood != null && enc.cast != null && "flood".equals(enc.cast.id), "flood cast");
            int windup = (int) enc.def.obj("flood").num("windup");
            int floodHold = (int) enc.def.obj("flood").num("hold");
            h.runAfterDelay(windup + 1, () -> {
                h.assertTrue(out.getHealth() < hout && out.hasEffect(MobEffects.POISON), "outside the white ring: wave + poison " + hout + " → " + out.getHealth());
                h.assertTrue(in.getHealth() == hin && !in.hasEffect(MobEffects.POISON), "inside the white ring: untouched " + in.getHealth());
            });
            h.runAfterDelay(windup + floodHold + 2, () -> {
                h.assertTrue(m.flood == null && m.floodDash && m.next.get("dash") <= Tasks.now() + 4, "poison drains → dash across the gathered ring");
                h.assertTrue(in.getHealth() == hin, "inside never hit");
                LOG.info("[jorm-test] OK flood: inside the white ring safe, outside hit + poison, dash queued");
                RpgWormTests.finish(h, level, a, hold, in, out);
            });
        });
    }

    /**
     * 세계를 감는 고리: 머리 앞 틈 (60°) — 예고 동안 틈으로 고리 밖에 나간 사람은 살고, 틈이 아닌 쪽 (담장 쪽) 으로 나간 사람은 조이기 시작할 때 짓눌림 (즉사).
     * 고리 소품 (rpg:prop_jorm_ring) 의 rpg:radius 는 21.5 에서 줄어듦
     */
    @GameTest(environment = "mmorpg:jorm", maxTicks = 300)
    public void ringSparesOnlyTheGap(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 2, hold);
        ServerPlayer gap = RpgGearTests.player(h);
        ServerPlayer wall = RpgGearTests.player(h);
        RpgWormTests.put(gap, a, 0, 5);
        RpgWormTests.put(wall, a, 0, -5);
        mmorpg.fabric.party.Parties.testParty(gap, wall); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, gap);
        h.runAfterDelay(64, () -> {
            quiet(enc, 1000);
            BossJormungandr.M m = BossJormungandr.mem(enc);
            m.swim.dir = 1;
            BossJormungandr.setOnCircle(enc, 0);
            BossJormungandr.ring(enc, Tasks.now(), 0.5);
            BossJormungandr.Ring rg = m.ring;
            h.assertTrue(rg != null && enc.cast != null && "ring".equals(enc.cast.id), "ring cast");
            // 2026-12-23 필드 넓히기 (20 → 30): 고리 시작 21.5 → 32.25 (설정 ring.start) · 몸 안쪽 15 → 22.5 · 담장 너머 24 → 34
            double start = enc.def.obj("ring").num("start");
            h.assertTrue(rg.prop != null && Kit.isType(rg.prop, BossJormungandr.RING_ID) && Math.abs(rg.prop.prop("rpg:radius") - start) < 1e-6, "ring prop at " + start);
            h.assertTrue(rg.roster.containsKey(gap.getUUID()) && rg.roster.containsKey(wall.getUUID()), "both on the roster");
            double g = rg.g;
            // 몸 안쪽 (15칸) 에 세움 → 예고 동안 하나는 틈 쪽으로, 하나는 반대쪽 담장 너머로 나감 (24칸)
            RpgWormTests.put(gap, a, Math.cos(g) * 22.5, Math.sin(g) * 22.5);
            RpgWormTests.put(wall, a, Math.cos(g + Math.PI) * 22.5, Math.sin(g + Math.PI) * 22.5);
            h.runAfterDelay(5, () -> {
                RpgWormTests.put(gap, a, Math.cos(g) * 34, Math.sin(g) * 34);
                RpgWormTests.put(wall, a, Math.cos(g + Math.PI) * 34, Math.sin(g + Math.PI) * 34);
            });
            h.runAfterDelay(8, () -> {
                h.assertTrue(rg.roster.get(gap.getUUID()).passed, "left through the gap");
                h.assertFalse(rg.roster.get(wall.getUUID()).passed, "left over the wall (not the gap)");
                h.assertTrue(wall.isAlive() && !wall.isDeadOrDying(), "nobody dies during the warning");
            });
            long startAt = rg.startAt - Tasks.now();
            h.runAfterDelay((int) startAt + 3, () -> {
                h.assertTrue(wall.isDeadOrDying() || !wall.isAlive(), "left outside the gap → crushed when the ring tightens");
                h.assertTrue(gap.isAlive() && !gap.isDeadOrDying(), "left through the gap → alive");
                h.assertTrue(rg.prop.prop("rpg:radius") < start, "ring tightening " + rg.prop.prop("rpg:radius"));
                LOG.info("[jorm-test] OK ring: gap exit survives, wall exit crushed at the squeeze, ring radius {}", rg.prop.prop("rpg:radius"));
                RpgWormTests.finish(h, level, a, hold, gap, wall);
            });
        });
    }

    /** 아홉 걸음의 독: 표식이 없는 동료가 곁 (2.2칸) 에 1.5초 서 있으면 독이 빠짐 (도운 사람 조금 다침) · 다시 걸린 뒤 스스로 9칸을 걸으면 즉사 */
    @GameTest(environment = "mmorpg:jorm", maxTicks = 300)
    public void venomNineSteps(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 3, hold);
        ServerPlayer marked = RpgGearTests.player(h);
        ServerPlayer friend = RpgGearTests.player(h);
        RpgWormTests.put(marked, a, 0, 4);
        RpgWormTests.put(friend, a, 1.5, 4);
        mmorpg.fabric.party.Parties.testParty(marked, friend); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, marked);
        h.runAfterDelay(64, () -> {
            quiet(enc, 1000);
            RpgWormTests.put(marked, a, 0, 4);
            RpgWormTests.put(friend, a, 1.5, 4);
            BossJormungandr.M m = BossJormungandr.mem(enc);
            float hf = friend.getHealth();
            h.assertTrue(BossJormungandr.venomMark(enc, Tasks.now(), List.of(marked)), "marked");
            h.assertTrue(m.venom != null && m.venom.marks().size() == 1 && m.venom.marks().get(0).p == marked, "one mark on the target");
            int need = (int) enc.def.obj("venom").num("need");
            h.runAfterDelay(need + 3, () -> {
                h.assertTrue(m.venom == null, "friend drained the poison");
                h.assertTrue(friend.getHealth() < hf, "helper takes a little " + hf + " → " + friend.getHealth());
                h.assertTrue(marked.isAlive(), "marked lives");
                // 다시: 동료는 멀리, 표식이 붙은 사람이 스스로 걸음 (0.5초 뒤부터 셈) → 9칸
                RpgWormTests.put(friend, a, -12, 0);
                h.assertTrue(BossJormungandr.venomMark(enc, Tasks.now(), List.of(marked)), "marked again");
                BossJormungandr.Mark mk = m.venom.marks().get(0);
                for (int i = 1; i <= 5; i++) {
                    int k = i;
                    h.runAfterDelay(12 + k, () -> RpgWormTests.put(marked, a, 2.2 * k, 4));
                }
                h.runAfterDelay(20, () -> {
                    h.assertTrue(mk.done && mk.used >= 9, "nine steps used " + mk.used);
                    h.assertTrue(marked.isDeadOrDying() || !marked.isAlive(), "walked nine steps → instant death");
                    LOG.info("[jorm-test] OK nine steps: friend drains, walking 9 kills (used {})", mk.used);
                    RpgWormTests.finish(h, level, a, hold, marked, friend);
                });
            });
        });
    }

    /** 처치 보상: 실버 · 골드 · 22~32 · 경험치 70 · 빛나는 강화석 1~2 · 보스 재료 없음 · 처치 훅 · 재사용 대기 15분 */
    @GameTest(environment = "mmorpg:jorm", maxTicks = 200)
    public void jormKillRewards(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 4, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        RpgWormTests.put(p1, a, 0, 6);
        List<String> killed = new ArrayList<>();
        // 훅은 서버 전체 (같이 도는 다른 시험의 처치도 옴) — 이 시험의 플레이어가 받은 처치만
        BiConsumer<String, List<ServerPlayer>> hook = (k, list) -> {
            if (list.contains(p1)) killed.add(k);
        };
        Bosses.addBossKillHook(hook);
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.runAfterDelay(64, () -> {
            try {
                quiet(enc, 1000);
                Entity b = enc.boss;
                RpgWormTests.put(p1, a, (b.getX() - Arena.arenaCenter(a).x) * 0.6, (b.getZ() - Arena.arenaCenter(a).z) * 0.6);
                int xp0 = p1.totalExperience;
                enc.boss.setHealth(50F);
                h.assertTrue(RpgWormTests.hit(p1, enc.boss, 100F), "killing blow");
                h.assertTrue(Bosses.encounterAt(a) == null && "dead".equals(enc.state), "dead");
                int em = RpgGearTests.silver(p1);
                int bright = RpgGearTests.countIn(p1, GearItems.byId("rpg:bright_stone"));
                h.assertTrue(em >= 22 && em <= 32, "silver " + em);
                h.assertTrue(RpgGearTests.bossGold(p1, KEY), "0.21.0 boss gold " + RpgGearTests.gold(p1) + " in " + java.util.Arrays.toString(mmorpg.core.Economy.bossGold(KEY)));
                h.assertTrue(bright >= 1 && bright <= 2, "bright stones " + bright);
                h.assertTrue(RpgGearTests.countIn(p1, GearItems.byId("rpg:worm_fang")) == 0 && RpgGearTests.countIn(p1, GearItems.byId("rpg:kraken_ink")) == 0,
                        "no boss materials");
                h.assertTrue(p1.totalExperience - xp0 == 70, "xp " + (p1.totalExperience - xp0));
                h.assertTrue(killed.contains(KEY), "kill hook");
                h.assertTrue(mmorpg.fabric.boss.BossCooldowns.leftSec(p1, a.key) > 890 && a.cooldownUntil == 0, "cooldown 15 min"); // 2026-12-24 재사용 대기는 사람마다
                h.assertTrue(BossJormungandr.mem(enc).ring == null && enc.props.isEmpty(), "cleaned up");
                LOG.info("[jorm-test] OK kill → emerald {} · bright {} · xp 70 · no boss materials · cooldown 15 min", em, bright);
            } finally {
                Bosses.removeBossKillHook(hook);
            }
            RpgWormTests.finish(h, level, a, hold, p1);
        });
    }

    // ------------------------------------------------------------ 2026-12-04 새 패턴

    private static void tough(ServerPlayer... ps) {
        for (ServerPlayer p : ps) {
            mmorpg.fabric.RpgPlayers.setStat(p, "vit", 150);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.RESISTANCE, 2000, 3, false, false));
            p.setHealth(p.getMaxHealth());
        }
    }

    /** 독 간헐천: 우물 넷이 차례로 (거품 원 1초 → 독 물기둥) — 돌판 위에 선 사람이 있는 우물은 막히고, 다른 우물 곁의 사람은 맞음 (피해 + 독) */
    @GameTest(environment = "mmorpg:jorm", maxTicks = 300)
    public void geyserBlockedByThePlate(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 5, hold);
        ServerPlayer blocker = RpgGearTests.player(h);
        ServerPlayer near = RpgGearTests.player(h);
        RpgWormTests.put(blocker, a, 2, 0);
        RpgWormTests.put(near, a, -2, 0);
        mmorpg.fabric.party.Parties.testParty(blocker, near);
        Bosses.Enc enc = Bosses.summon(a, blocker);
        h.runAfterDelay(64, () -> {
            quiet(enc, 1);
            tough(blocker, near);
            BossJormungandr.M m = BossJormungandr.mem(enc);
            h.assertTrue(enc.feat.groups("well").size() == 4, "four wells in the plan " + enc.feat.groups("well").size());
            h.assertTrue(BossJormungandr.geyser(enc, Tasks.now()), "geyser starts");
            BossJormungandr.Geyser G = m.geyser;
            Vec3 w0 = G.wells.get(0).at();
            Vec3 w1 = G.wells.get(1).at();
            blocker.snapTo(w0.x + 2.4, a.y, w0.z, 0F, 0F);
            near.snapTo(w1.x + 0.5, a.y, w1.z + 0.5, 0F, 0F);
            h.assertTrue(BossJormungandr.onPlate(enc, G.wells.get(0), blocker) && !BossJormungandr.onPlate(enc, G.wells.get(1), near), "blocker on the plate, the other at the well");
            float hb = blocker.getHealth();
            float hn = near.getHealth();
            h.runAfterDelay((int) (G.at[1] - Tasks.now()) + 2, () -> {
                h.assertTrue(G.done[0] && G.done[1] && G.blocked[0] && !G.blocked[1], "well 0 blocked, well 1 erupted");
                h.assertTrue(near.getHealth() < hn && near.hasEffect(MobEffects.POISON), "the one at the well hit + poisoned " + hn + " → " + near.getHealth());
                h.assertTrue(blocker.getHealth() >= hb, "the blocker safe");
                h.runAfterDelay((int) (G.at[3] - Tasks.now()) + 2, () -> {
                    h.assertTrue(m.geyser == null, "all four done");
                    LOG.info("[jorm-test] OK geyser: four wells in turn · plate blocks its well · the other erupts (hit + poison)");
                    RpgWormTests.finish(h, level, a, hold, blocker, near);
                });
            });
        });
    }

    /** 허물 벗기: 허물 (맞는 소품 · 이름표) 이 해자 위를 떠다니고, 남아 있는 동안 받는 피해 −30%, 독 구름 → 부수면 줄임이 풀림 */
    @GameTest(environment = "mmorpg:jorm", maxTicks = 300)
    public void shedSkinShieldsTheSnake(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 6, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        RpgWormTests.put(p1, a, 0, 6);
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.runAfterDelay(64, () -> {
            quiet(enc, 1);
            tough(p1);
            BossJormungandr.M m = BossJormungandr.mem(enc);
            h.assertTrue(BossJormungandr.shed(enc, Tasks.now()), "shed starts");
            int at = (int) enc.def.obj("shed").num("windup");
            h.runAfterDelay(at + 2, () -> {
                h.assertTrue(m.skins.size() == 1, "a skin " + m.skins.size());
                BossJormungandr.Skin k = m.skins.get(0);
                Entity e = k.e;
                h.assertTrue(Kit.isType(e, BossJormungandr.SKIN) && enc.props.contains(e) && e instanceof BedrockMob bm && bm.getMaxHealth() == TestScale.hp(enc, 245), "hit prop (hp 245)");
                h.assertTrue(BossJormungandr.labelOf(enc, e) != null && BossJormungandr.labelOf(enc, e).getText().getString().contains("허물"), "label");
                double r = BossKit.hdist(e.position(), Arena.arenaCenter(a));
                h.assertTrue(Math.abs(r - enc.def.obj("swim").num("radius")) < 0.05, "floats on the moat circle " + r);
                Bosses.Hurt cut = new BossJormungandr().hurt(enc, p1, 100, null);
                h.assertTrue(cut != null && Math.abs(cut.amount() - 70) < 1e-6, "damage −30% while the skin lives " + (cut == null ? null : cut.amount()));
                Vec3 e0 = e.position();
                // 독 구름: 허물 곁
                p1.snapTo(e.getX() + 1, a.y, e.getZ(), 0F, 0F);
                float hp = p1.getHealth();
                k.cloudAt = Tasks.now() + 1;
                h.runAfterDelay(4, () -> {
                    h.assertTrue(BossKit.hdist(e.position(), e0) > 0.1, "drifted along the moat");
                    h.assertTrue(p1.getHealth() < hp && p1.hasEffect(MobEffects.POISON), "poison cloud " + hp + " → " + p1.getHealth());
                    h.assertTrue(RpgWormTests.hit(p1, e, 1000F), "break the skin");
                    h.assertTrue(m.skins.isEmpty() && e.isRemoved() && BossJormungandr.labelOf(enc, e) == null, "skin gone with its label");
                    h.assertTrue(new BossJormungandr().hurt(enc, p1, 100, null) == null, "no cut after it broke");
                    LOG.info("[jorm-test] OK shed: skin prop (hp 245, label) floats on the moat · −30% · poison cloud · broken → cut gone");
                    RpgWormTests.finish(h, level, a, hold, p1);
                });
            });
        });
    }

    /**
     * 갈비뼈 다리: 사람이 있는 다리 곁 해자로 옮겨 독을 토함 → 바닥의 사람만 독 (다리 · 가로대 위는 안전) → 그 다리 위 붉은 줄 → 꼬리 내려치기 (다리 위 사람 맞음)
     * → 꼬리 맞는 자리: 때린 피해 × 1.3 이 요르문간드에게 → 꼬리를 거둠
     */
    @GameTest(environment = "mmorpg:jorm", maxTicks = 400)
    public void bridgeSlamAndTail(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 7, hold);
        ServerPlayer onRib = RpgGearTests.player(h);
        ServerPlayer onBar = RpgGearTests.player(h);
        ServerPlayer floor = RpgGearTests.player(h);
        RpgWormTests.put(onRib, a, 2, 0);
        RpgWormTests.put(onBar, a, -2, 0);
        RpgWormTests.put(floor, a, 0, 4);
        mmorpg.fabric.party.Parties.testParty(onRib, onBar, floor);
        Bosses.Enc enc = Bosses.summon(a, onRib);
        h.runAfterDelay(64, () -> {
            quiet(enc, 1);
            tough(onRib, onBar, floor);
            BossJormungandr.M m = BossJormungandr.mem(enc);
            // 시험 필드는 짓지 않음 → 다리 · 가로대 블록만 설계대로
            List<Arena.Group> ribs = enc.feat.groups("rib");
            h.assertTrue(ribs.size() == 2 && enc.feat.groups("bar").size() == 1, "two ribs + a bar in the plan");
            for (Arena.Group g : ribs) mmorpg.fabric.boss.ArenaEdits.placePlan(level, g);
            mmorpg.fabric.boss.ArenaEdits.placePlan(level, enc.feat.groups("bar").get(0));
            Arena.Group rib = ribs.get(0);
            Arena.Group bar = enc.feat.groups("bar").get(0);
            onRib.snapTo(rib.at().x, a.y + 2, rib.at().z, 0F, 0F);
            onBar.snapTo(bar.at().x, a.y + 2, bar.at().z, 0F, 0F);
            RpgWormTests.put(floor, a, 0, 4);
            h.assertTrue(BossJormungandr.onRib(enc, rib, onRib) && BossJormungandr.onDeck(enc, onRib) && BossJormungandr.onDeck(enc, onBar) && !BossJormungandr.onDeck(enc, floor),
                    "on the rib / the bar / the floor");
            h.assertTrue(BossJormungandr.bridge(enc, Tasks.now(), List.of(onRib, onBar, floor)), "bridge starts");
            BossJormungandr.Bridge B = m.bridge;
            h.assertTrue(B.rib == rib, "targets the rib with a player");
            h.assertTrue(Math.abs(BossKit.hdist(BossJormungandr.pivotOf(enc), Arena.arenaCenter(a)) - enc.def.obj("swim").num("radius")) < 1e-6, "rose on the moat circle by the ribs");
            float r0 = onRib.getHealth();
            float b0 = onBar.getHealth();
            float f0 = floor.getHealth();
            h.runAfterDelay((int) (B.poisonAt - Tasks.now()) + 2, () -> {
                h.assertTrue(floor.getHealth() < f0 && floor.hasEffect(MobEffects.POISON), "the floor is poisoned " + f0 + " → " + floor.getHealth());
                h.assertTrue(onRib.getHealth() >= r0 && onBar.getHealth() >= b0, "the decks are safe");
                h.runAfterDelay((int) (B.slamAt - Tasks.now()) + 2, () -> {
                    h.assertTrue(onRib.getHealth() < r0, "the tail slams the rib " + r0 + " → " + onRib.getHealth());
                    h.assertTrue(onBar.getHealth() >= b0, "the bar is spared");
                    h.assertTrue(B.tail != null && Kit.isType(B.tail, BossJormungandr.TAIL) && enc.props.contains(B.tail) && m.swim.surface, "tail hit spot (surfaced body)");
                    float hp0 = enc.boss.getHealth();
                    h.assertTrue(RpgWormTests.hit(onBar, B.tail, 100F), "hit the tail");
                    float got = hp0 - enc.boss.getHealth();
                    h.assertTrue(Math.abs(got - 130F) < 1F, "×1.3 to the snake " + got);
                    Entity tail = B.tail;
                    h.runAfterDelay((int) (B.liftAt - Tasks.now()) + 2, () -> {
                        h.assertTrue(tail.isRemoved() && !m.swim.surface, "tail lifted");
                        h.runAfterDelay((int) (B.endAt - Tasks.now()) + 2, () -> {
                            h.assertTrue(m.bridge == null, "done");
                            LOG.info("[jorm-test] OK bridge: rises by the ribs · floor poisoned, decks safe · slam on the crowded rib · tail ×1.3 · lifted");
                            RpgWormTests.finish(h, level, a, hold, onRib, onBar, floor);
                        });
                    });
                });
            });
        });
    }

    /**
     * 2026-12-23 보스 입장 연출 (BossIntro — 사용자 "모든 보스들 입장했을때 보스 입장 연출이 나왔으면 좋겠음 신들처럼" · "들어갈 때마다 전체" · "스킵할 수 있게"):
     * 연출을 켠 사람 (BossIntro.FORCE) 이 부르면 소환진이 끝나 보스가 나타날 때 싸움 상태 "intro" (보스 무적 · 연출을 봄 · 제한 시간 아직) → Shift (건너뛰기) 로 모두
     * 건너뛰면 싸움 시작 (모듈 시작 · 무적 풀림 · 제한 시간). 연출 중에는 보스를 때려도 피해 없음
     */
    @GameTest(environment = "mmorpg:jorm", maxTicks = 300)
    public void jormIntro(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 8, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        RpgWormTests.put(p1, a, 0, 6);
        mmorpg.fabric.boss.BossIntro.FORCE.add(p1.getUUID());
        int played = mmorpg.fabric.boss.BossIntro.played;
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.assertTrue(enc != null && mmorpg.fabric.boss.BossIntro.enabled(enc), "intro on for this summon");
        h.runAfterDelay(64, () -> {
            h.assertTrue("intro".equals(enc.state) && enc.immune && mmorpg.fabric.boss.BossIntro.played == played + 1 && KEY.equals(mmorpg.fabric.boss.BossIntro.lastKey),
                    "boss appeared → intro: " + enc.state + " immune " + enc.immune);
            h.assertTrue(mmorpg.fabric.vanilla.Cutscene.watching(p1) && mmorpg.fabric.boss.BossIntro.runOf(enc) != null, "the fighter watches the intro");
            h.assertTrue(mmorpg.fabric.boss.BossIntro.card(enc.def).startsWith(enc.def.str("name") + "\n") && mmorpg.fabric.boss.BossIntro.card(enc.def).contains("Lv."),
                    "title card " + mmorpg.fabric.boss.BossIntro.card(enc.def));
            // 2026-12-23 움직이는 보스 카드 (BossCard — tools/vanilla_gui_cine.py 그림): 입장 연출을 쓰는 보스마다 그림이 있고 이름 · 칭호 · 레벨이 설정과 같음
            h.assertTrue(mmorpg.fabric.vanilla.BossCard.of(KEY, new double[] {0.3, 0.86, 0.62}) != null, "jormungandr has card art");
            int cards = 0;
            for (String k : Arena.BOSSES.keys()) {
                mmorpg.core.Obj d = k.startsWith("_") ? null : Arena.BOSSES.objOrNull(k);
                if (d == null || !mmorpg.fabric.boss.BossIntro.applies(d)) continue;
                String bad = mmorpg.fabric.vanilla.BossCard.mismatch(k, d.str("name"), d.strOr("title", ""), (int) d.numOr("level", 1));
                h.assertTrue(bad == null, "boss card art = rules (run tools/vanilla_gui_cine.py): " + bad);
                cards++;
            }
            h.assertTrue(cards >= 11, "intro bosses with cards " + cards);
            float hp = enc.boss.getHealth();
            h.assertTrue(!RpgWormTests.hit(p1, enc.boss, 100F) || enc.boss.getHealth() >= hp, "no damage during the intro " + hp + " → " + enc.boss.getHealth());
            // 2026-12-24 (3) 사용자 "보스 들어갔을때 연츌 되는데 그때 보스가 움직이면서 플레이어 때림": 연출 동안 보스는 제자리 (묶임 · 쫓는 사람 없음),
            // 장면을 보는 사람은 맞지 않고 패턴 · 평타의 대상도 아님
            h.assertTrue(enc.held, "boss held in place during the intro");
            float php = p1.getHealth();
            h.assertTrue(!mmorpg.fabric.boss.BossKit.bossHit(enc, p1, 50) && p1.getHealth() >= php, "a watching player takes no boss hit " + php + " → " + p1.getHealth());
            mmorpg.fabric.vanilla.Cutscene.skip(p1);
            h.runAfterDelay(6, () -> {
                try {
                    h.assertTrue("fight".equals(enc.state) && !enc.immune && !mmorpg.fabric.vanilla.Cutscene.watching(p1) && mmorpg.fabric.boss.BossIntro.runOf(enc) == null,
                            "skipped → fight starts: " + enc.state + " immune " + enc.immune);
                    h.assertTrue(!enc.held, "boss released when the fight starts");
                    LOG.info("[jorm-test] OK intro → skip → fight");
                } finally {
                    mmorpg.fabric.boss.BossIntro.FORCE.remove(p1.getUUID());
                }
                RpgWormTests.finish(h, level, a, hold, p1);
            });
        });
    }
}
