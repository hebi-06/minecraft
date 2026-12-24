package mmorpg.fabric.test;

import java.util.List;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.AltarBlocks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.BossKit;
import mmorpg.fabric.boss.BossNidhogg;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.boss.Ticking;
import mmorpg.fabric.gear.GearItems;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.npc.NpcData;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Status;
import mmorpg.fabric.ui.Forms;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 5단계 게임 시험 (서버) — 니드호그 (boss_nidhogg.js): 소환 (하늘 14칸에서 2초 동안 내려앉음 · 체력 15000) · 걷기 (엔진 pose — 대상 쪽으로 걸음, rpg:gait),
 * 비상 (날아오름 → 12칸 위 원을 돎 (pose · rpg:fly) → 독의 비 세 번 → 급강하 → 내려앉음), 뿌리의 올가미 (뿌리 소품 · 속박 → 가라앉아 사라짐),
 * 독룡의 낙인 (겹친 사람 즉사, 혼자면 피해), 처치 보상 (보스 재료) · 날다가 쓰러지면 땅에.
 * 필드는 신전 없이 하늘 (y 150) 의 돌 바닥 + 제단 (특징 자리는 설계에서). 시험마다 멀리 (x -52_000 - 96 × 번호, z 52_000). 통과하면 [nidhogg-test] OK 줄.
 */
public final class RpgNidhoggTests {
    private static final String KEY = "nidhogg";
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-nidhogg-test");
    private static final int R = 33; // 2026-12-23 필드 넓히기 (22 → 33 — config.js WIDEN · rules_more.json)
    private static final long FAR = Long.MAX_VALUE / 4;
    /** 소환 (60틱) + 등장 (내려앉기 40틱 · 틀 44틱) 이 끝나는 때 */
    private static final int ARRIVED = 110;

    // ------------------------------------------------------------ 도우미

    /** 시험 필드: 둘레를 붙잡아 불러오고 돌 바닥 (반지름 R + 6) + 제단 블록, 목록에 넣고 지었다고 표시 */
    static Arena.Altar field(ServerLevel level, String key, BlockPos pos, int radius, String[] hold) {
        int half = radius + 8;
        hold[0] = Ticking.holdArea(level, Vec3.atCenterOf(pos), half, "t");
        for (int cx = Math.floorDiv(pos.getX() - half, 16); cx <= Math.floorDiv(pos.getX() + half, 16); cx++) {
            for (int cz = Math.floorDiv(pos.getZ() - half, 16); cz <= Math.floorDiv(pos.getZ() + half, 16); cz++) level.getChunk(cx, cz);
        }
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -(radius + 6); dx <= radius + 6; dx++) {
            for (int dz = -(radius + 6); dz <= radius + 6; dz++) {
                m.set(pos.getX() + dx, pos.getY() - 1, pos.getZ() + dz);
                level.setBlock(m, stone, Block.UPDATE_CLIENTS);
                for (int dy = 0; dy < 10; dy++) {
                    m.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    if (!level.getBlockState(m).isAir()) level.setBlock(m, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        level.setBlock(pos, AltarBlocks.block(key).defaultBlockState(), Block.UPDATE_ALL);
        Arena.Altar a = Arena.addAltar(key, NpcData.dimId(level), pos);
        a.built = true;
        a.cooldownUntil = 0;
        return a;
    }

    private static Arena.Altar field(ServerLevel level, int slot, String[] hold) {
        return field(level, KEY, new BlockPos(-52_000 - slot * 96, 150, 52_000), R, hold);
    }

    /** 끝: 싸움 정리 · 목록에서 빼기 · 붙잡은 땅 놓기 · 가짜 플레이어 빼기 */
    static void finish(GameTestHelper h, ServerLevel level, Arena.Altar a, String[] hold, ServerPlayer... players) {
        Bosses.Enc enc = Bosses.encounterAt(a);
        if (enc != null) Bosses.endEncounter(enc, "manual");
        Arena.removeAltar(a);
        level.setBlock(a.pos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        Ticking.releaseArea(hold[0]);
        for (ServerPlayer sp : players) {
            Forms.HEADLESS.remove(sp.getUUID());
            Status.clear(sp);
            level.getServer().getPlayerList().remove(sp);
        }
        h.succeed();
    }

    /** 플레이어를 제단 가운데에서 (dx, dz) 자리에 (바닥 위) */
    static void put(ServerPlayer sp, Arena.Altar a, double dx, double dz) {
        Vec3 c = Arena.arenaCenter(a);
        sp.snapTo(c.x + dx, a.y, c.z + dz, 0F, 0F);
        sp.setOnGround(true);
    }

    /** 사진을 찍는 동안 쓰러지지 않게 (저항 amp — 4 = 피해 없음) */
    static void tough(ServerPlayer sp, int amp) {
        sp.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 60, amp, false, false));
    }

    static boolean hit(ServerPlayer sp, Entity e, float amount) {
        return e.hurtServer((ServerLevel) e.level(), sp.damageSources().playerAttack(sp), amount);
    }

    /** 스스로 패턴 · 원거리 견제를 고르지 않게 (틀 pause — 걷지도 않음, 시험이 부르는 패턴은 틀을 바꿈) */
    private static void freeze(Bosses.Enc enc) {
        BossNidhogg.M m = BossNidhogg.mem(enc);
        m.next.replaceAll((k, v) -> FAR);
        m.bigUntil = FAR;
        m.flightDone.add(0.75);
        m.flightDone.add(0.4);
        enc.farAt = FAR;
        Bosses.cast(enc, "pause", 100000);
    }

    // ------------------------------------------------------------ 시험

    /** 모듈 등록 · 소환: 체력 15000 · 하늘 (14칸) 에서 2초 동안 내려앉음 (rpg:fly 1 → 0) · 엔진 평타 없음 → 걷기 (대상 쪽으로, rpg:gait · 몸 방향) */
    @GameTest(environment = "mmorpg:nidhogg", maxTicks = 300)
    public void nidhoggArrivesAndWalks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 0, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        tough(p1, 4);
        put(p1, a, 0, 14); // 남쪽 14칸 — 니드호그가 이쪽을 보며 내려앉고, 내려앉은 뒤 이쪽으로 걸어옴
        h.assertTrue(Bosses.module(KEY) instanceof BossNidhogg, "nidhogg module registered");
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.assertTrue(enc != null, "summoned");
        Vec3 c = Arena.arenaCenter(a);
        h.runAfterDelay(63, () -> {
            h.assertTrue("fight".equals(enc.state) && enc.boss != null, "fight " + enc.state);
            BedrockMob b = enc.boss;
            h.assertTrue(b.getMaxHealth() == TestScale.hp(enc, 15000) && b.getHealth() == TestScale.hp(enc, 15000), "hp " + b.getHealth() + "/" + b.getMaxHealth());
            BossNidhogg.M m = BossNidhogg.mem(enc);
            h.assertTrue(m != null && m.flight != null && "arrive".equals(m.flight.stage), "arriving from the sky");
            h.assertTrue(b.getY() - c.y > 9 && b.getY() - c.y < 14.01, "high in the sky " + (b.getY() - c.y));
            h.assertTrue(b.prop("rpg:fly") == 1.0, "flying pose rpg:fly " + b.prop("rpg:fly"));
            h.assertTrue(enc.meleeAt == Long.MAX_VALUE, "engine melee off");
            h.assertTrue(enc.cast != null && "arrive".equals(enc.cast.id), "no attacks while arriving");
            // 남쪽 (깨운 사람 쪽) 을 봄: 자바 각도 0
            h.assertTrue(Math.abs(Mth.wrapDegrees(b.getYRot())) < 1, "faces the starter " + b.getYRot());
        });
        double[] d0 = {0};
        h.runAfterDelay(ARRIVED, () -> {
            BedrockMob b = enc.boss;
            BossNidhogg.M m = BossNidhogg.mem(enc);
            h.assertTrue(m.flight == null, "landed " + (m.flight == null ? null : m.flight.stage));
            h.assertTrue(Math.abs(b.getY() - c.y) < 1e-6, "on the floor " + (b.getY() - c.y));
            // 등장 틀 (44틱) 이 끝나면 곧바로 걷기 시작 (가운데에서 남쪽으로 조금)
            h.assertTrue(BossKit.hdist(b.position(), c) < 1.0, "near the center " + BossKit.hdist(b.position(), c));
            // 패턴 · 물어뜯기 없이 걷기만
            m.next.replaceAll((k, v) -> FAR);
            enc.farAt = FAR;
            d0[0] = BossKit.hdist(b.position(), p1.position());
        });
        h.runAfterDelay(ARRIVED + 30, () -> {
            BedrockMob b = enc.boss;
            double d1 = BossKit.hdist(b.position(), p1.position());
            // 초당 2.6칸 (틱 0.13) — 30틱에 3.9칸 (5.5칸 안이면 멈춤)
            h.assertTrue(Math.abs((d0[0] - d1) - 3.9) < 0.3 && d1 > 5.5, "walks toward the player " + d0[0] + " → " + d1);
            h.assertTrue(b.prop("rpg:gait") >= 0.9, "stride rpg:gait " + b.prop("rpg:gait"));
            h.assertTrue(Math.abs(b.getY() - c.y) < 1e-6, "walks on the floor");
            h.assertTrue(BossKit.hdist(enc.home, b.position()) < 1e-6, "engine pose (home = body)");
            h.assertTrue(BossKit.hdist(BossNidhogg.bodyOf(enc), b.position()) < 1e-6, "entity = module body");
            LOG.info("[nidhogg-test] OK summon (hp 15000) → lands from 14 blocks (rpg:fly) → walks {} blocks toward the player (rpg:gait, pose)",
                    String.format("%.2f", d0[0] - d1));
            finish(h, level, a, hold, p1);
        });
    }

    /** 비상: 날아오름 (1.5초) → 12칸 위 반지름 12칸 원을 돎 (pose · rpg:fly 1) → 독의 비 세 번 → 검붉은 원 · 급강하 → 내려앉음 (rpg:fly 0, 틀 끝) */
    @GameTest(environment = "mmorpg:nidhogg", maxTicks = 500)
    public void nidhoggFlightRisesAndLands(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 1, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        ServerPlayer p2 = RpgGearTests.player(h);
        tough(p1, 4);
        tough(p2, 4);
        put(p1, a, 0, 9);
        put(p2, a, -8, -4);
        mmorpg.fabric.party.Parties.testParty(p1, p2); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        long[] t0 = {0};
        int rain = (int) enc.def.obj("flight").obj("rain").num("windup");
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            t0[0] = Tasks.now();
            BossNidhogg.takeoff(enc, t0[0]);
            BossNidhogg.Flight f = BossNidhogg.flightOf(enc);
            h.assertTrue(f != null && "rise".equals(f.stage), "takeoff");
            h.assertTrue(enc.cast != null && "flight".equals(enc.cast.id), "flight cast");
            h.assertFalse(enc.mod.farOk(enc, t0[0]), "no far shots while flying");
        });
        h.runAfterDelay(ARRIVED + 34, () -> {
            BedrockMob b = enc.boss;
            BossNidhogg.Flight f = BossNidhogg.flightOf(enc);
            h.assertTrue(f != null && "circle".equals(f.stage), "circling " + (f == null ? null : f.stage));
            h.assertTrue(Math.abs(b.getY() - c.y - 12) < 1e-6, "12 blocks up " + (b.getY() - c.y));
            // 2026-12-23 필드 넓히기 (22 → 33): 비행 원 12 → 18 · 빠르기 0.5 → 0.75 · 내려앉을 범위 keep 12 → 18 (설정)
            double circle = enc.def.obj("flight").num("circle");
            h.assertTrue(Math.abs(BossKit.hdist(b.position(), c) - circle) < 0.05, "circle radius " + circle + " " + BossKit.hdist(b.position(), c));
            h.assertTrue(b.prop("rpg:fly") == 1.0, "rpg:fly 1 " + b.prop("rpg:fly"));
            h.assertTrue(BossKit.hdist(enc.home, b.position()) < 1e-6 && Math.abs(enc.home.y - b.getY()) < 1e-6, "pose keeps home = body (no leash pull)");
        });
        Vec3[] prev = {null};
        h.runAfterDelay(ARRIVED + 44, () -> prev[0] = enc.boss.position());
        h.runAfterDelay(ARRIVED + 45, () -> {
            // 초당 10칸으로 돎 (틱 0.5칸)
            double step = BossKit.hdist(prev[0], enc.boss.position());
            double speed = enc.def.obj("flight").num("speed");
            h.assertTrue(Math.abs(step - speed) < 0.05, "circles at " + speed + " block/tick " + step);
            BossNidhogg.Flight f = BossNidhogg.flightOf(enc);
            h.assertTrue(f.volleys >= 1 && !f.rains.isEmpty(), "poison rain volley (" + f.volleys + ", " + f.rains.size() + " drops)");
        });
        h.runAfterDelay(ARRIVED + 40 + 2 * 40 + rain + 4, () -> {
            BossNidhogg.Flight f = BossNidhogg.flightOf(enc);
            h.assertTrue(f != null && f.volleys == 3 && f.target != null, "three volleys → dive target " + (f == null ? null : f.volleys));
            h.assertTrue(f.target.y == c.y && BossKit.hdist(f.target, c) <= enc.def.obj("drive").num("keep") + 1e-6, "dive spot on the floor inside keep");
        });
        h.runAfterDelay(ARRIVED + 210, () -> {
            BedrockMob b = enc.boss;
            h.assertTrue(BossNidhogg.flightOf(enc) == null, "flight over " + (BossNidhogg.flightOf(enc) == null ? null : BossNidhogg.flightOf(enc).stage));
            h.assertTrue(Math.abs(b.getY() - c.y) < 1e-6, "back on the floor " + (b.getY() - c.y));
            h.assertTrue(enc.cast == null || !"flight".equals(enc.cast.id), "flight cast ended");
            h.assertTrue(BossNidhogg.mem(enc).bigUntil < FAR, "big pattern rest set");
        });
        h.runAfterDelay(ARRIVED + 240, () -> {
            h.assertTrue(enc.boss.prop("rpg:fly") == 0.0, "rpg:fly back to 0 " + enc.boss.prop("rpg:fly"));
            LOG.info("[nidhogg-test] OK flight: rise → 12 up circle (0.5/tick, rpg:fly 1) → 3 poison rains → dive → land (rpg:fly 0)");
            finish(h, level, a, hold, p1, p2);
        });
    }

    /** 뿌리의 올가미: 멀리 있는 사람부터 발밑 원 (1.4초) → 뿌리 소품 + 피해 + 속박 2.5초 → 가라앉음 (rpg_roots) → 사라짐 */
    @GameTest(environment = "mmorpg:nidhogg", maxTicks = 300)
    public void nidhoggSnareRootsAndBinds(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 2, hold);
        ServerPlayer far = RpgGearTests.player(h);
        ServerPlayer near = RpgGearTests.player(h);
        tough(far, 4);
        tough(near, 4);
        put(far, a, 0, 11);
        put(near, a, -4, 0);
        mmorpg.fabric.party.Parties.testParty(far, near); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, far);
        int windup = (int) enc.def.obj("snare").num("windup");
        int root = (int) enc.def.obj("snare").num("root");
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            put(far, a, 0, 11);
            put(near, a, -4, 0);
            h.assertTrue(BossNidhogg.snare(enc, Tasks.now(), BossKit.fighters(enc)), "snare cast");
            h.assertTrue("snare".equals(enc.cast.id), "snare cast id");
        });
        h.runAfterDelay(ARRIVED + windup + 2, () -> {
            List<Entity> roots = enc.props.stream().filter(e -> Kit.isType(e, BossNidhogg.ROOTS_ID)).toList();
            h.assertTrue(roots.size() == 2, "two root props " + roots.size());
            h.assertTrue(Status.isRooted(far) && Status.isRooted(near), "both rooted (far first, then near — count 2)");
            h.assertTrue(BossNidhogg.mem(enc).roots.size() == 2, "roots remembered");
            for (Entity e : roots) h.assertFalse(e.isPickable(), "roots are not targetable");
        });
        h.runAfterDelay(ARRIVED + windup + root + 8, () -> {
            BossNidhogg.M m = BossNidhogg.mem(enc);
            h.assertTrue(!m.roots.isEmpty() && m.roots.get(0).sunk, "roots sink after the bind");
            Entity e = m.roots.get(0).e;
            boolean sinking = e instanceof BedrockMob bm && bm.syncedAnims().stream().anyMatch(p -> "rpg_roots".equals(p.controller())
                    && p.anim().endsWith("nid_roots.sink") && "0".equals(p.stop()));
            h.assertTrue(sinking, "sink animation held (rpg_roots, stop 0)");
            h.assertFalse(Status.isRooted(far), "bind over");
        });
        h.runAfterDelay(ARRIVED + windup + root + 20, () -> {
            h.assertTrue(BossNidhogg.mem(enc).roots.isEmpty() && enc.props.stream().noneMatch(e -> Kit.isType(e, BossNidhogg.ROOTS_ID)), "roots removed");
            LOG.info("[nidhogg-test] OK snare: 2 root props + root {} ticks → sink (rpg_roots) → removed", root);
            finish(h, level, a, hold, far, near);
        });
    }

    /** 독룡의 낙인: 6초 뒤 터짐 — 서로 원 안에 든 둘은 즉사, 혼자 떨어진 사람은 마법 피해만 */
    @GameTest(environment = "mmorpg:nidhogg", maxTicks = 400)
    public void nidhoggBrandKillsOverlaps(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 3, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        ServerPlayer p2 = RpgGearTests.player(h);
        ServerPlayer lone = RpgGearTests.player(h);
        tough(lone, 3); // 마법 피해 24 의 20%
        put(p1, a, 8, 8);
        put(p2, a, 8, 10);
        put(lone, a, -10, -6);
        mmorpg.fabric.party.Parties.testParty(lone, p1, p2); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, lone);
        int time = (int) enc.def.obj("brand").num("time");
        float[] hp = {0};
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            put(p1, a, 8, 8);
            put(p2, a, 8, 10);
            put(lone, a, -10, -6);
            hp[0] = lone.getHealth();
            h.assertTrue(BossNidhogg.brand(enc, Tasks.now(), BossKit.fighters(enc)), "brand");
            BossNidhogg.Brand b = BossNidhogg.brandOf(enc);
            h.assertTrue(b != null && b.marks.size() == 3, "three marks");
            h.assertFalse(enc.mod.farOk(enc, Tasks.now()), "no far shots during the brand");
        });
        h.runAfterDelay(ARRIVED + time + 3, () -> {
            h.assertTrue(BossNidhogg.brandOf(enc) == null, "brand exploded");
            h.assertTrue(p1.isDeadOrDying() && p2.isDeadOrDying(), "overlapping brands kill both");
            h.assertTrue(!lone.isDeadOrDying() && lone.getHealth() < hp[0], "lone player only hurt " + hp[0] + " → " + lone.getHealth());
            LOG.info("[nidhogg-test] OK brand: overlapping = instant death, lone = damage ({} → {})", hp[0], lone.getHealth());
            finish(h, level, a, hold, p1, p2, lone);
        });
    }

    /** 날다가 쓰러지면 땅에 내려놓음 (rpg:fly 0) → 보상 (실버 28~40 · 골드 · 경험치 90 · 세계수의 가지 · 타락한 세계수 뿌리) · 재사용 대기 15분 */
    @GameTest(environment = "mmorpg:nidhogg", maxTicks = 300)
    public void nidhoggKilledInFlightRewards(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 4, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        tough(p1, 4);
        put(p1, a, 0, 9);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            BossNidhogg.takeoff(enc, Tasks.now());
        });
        h.runAfterDelay(ARRIVED + 34, () -> {
            BedrockMob b = enc.boss;
            h.assertTrue(b.getY() - c.y > 11, "flying " + (b.getY() - c.y));
            int xp0 = p1.totalExperience;
            b.setHealth(10F);
            // 날아 있는 동안 근접은 닿지 않지만 활 · 완드는 닿음 (필드 안이면 피해는 들어감)
            h.assertTrue(hit(p1, b, 50F), "killing blow");
            h.assertTrue(Bosses.encounterAt(a) == null && "dead".equals(enc.state), "encounter over");
            h.assertTrue(Math.abs(b.getY() - c.y) < 1e-6, "put on the ground before dying " + (b.getY() - c.y));
            h.assertTrue(b.prop("rpg:fly") == 0.0, "wings folded (rpg:fly 0)");
            int em = RpgGearTests.silver(p1);
            int branch = RpgGearTests.countIn(p1, GearItems.byId("rpg:ygg_branch"));
            int rootN = RpgGearTests.countIn(p1, GearItems.byId("rpg:ygg_root"));
            h.assertTrue(em >= 28 && em <= 40, "silver " + em);
            h.assertTrue(RpgGearTests.bossGold(p1, KEY), "0.21.0 boss gold " + RpgGearTests.gold(p1) + " in " + java.util.Arrays.toString(mmorpg.core.Economy.bossGold(KEY)));
            h.assertTrue(branch >= 2 && branch <= 4 && rootN >= 2 && rootN <= 4, "boss materials " + branch + " / " + rootN);
            h.assertTrue(p1.totalExperience - xp0 == 90, "xp " + (p1.totalExperience - xp0));
            h.assertTrue(mmorpg.fabric.boss.BossCooldowns.leftSec(p1, a.key) > 890 && a.cooldownUntil == 0, "cooldown 15 min"); // 2026-12-24 재사용 대기는 사람마다
            LOG.info("[nidhogg-test] OK killed in flight → grounded, rewards (emerald {} · branch {} · root {} · xp 90) · cooldown", em, branch, rootN);
            finish(h, level, a, hold, p1);
        });
    }

    // ------------------------------------------------------------ 2026-12-04 새 패턴

    private static void vit(ServerPlayer... ps) {
        for (ServerPlayer p : ps) {
            mmorpg.fabric.RpgPlayers.setStat(p, "vit", 150);
            tough(p, 3);
            p.setHealth(p.getMaxHealth());
        }
    }

    /** 썩은 수액: 평소 수액 샘 위에서 시듦이 풀림 → 독을 토함 → 수액 줄기가 가운데부터 우는 흑요석으로 물듦 → 줄기 · 샘의 사람 피해 + 시듦, 줄기 밖은 안 맞음 → 싸움 끝에 되돌림 */
    @GameTest(environment = "mmorpg:nidhogg", maxTicks = 400)
    public void rotSapPoisonsTheStems(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 5, hold);
        ServerPlayer stem = RpgGearTests.player(h);
        ServerPlayer off = RpgGearTests.player(h);
        ServerPlayer spring = RpgGearTests.player(h);
        put(stem, a, 6, 6);
        put(off, a, 6, 0);
        put(spring, a, 1, 0);
        mmorpg.fabric.party.Parties.testParty(stem, off, spring);
        Bosses.Enc enc = Bosses.summon(a, stem);
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            vit(stem, off, spring);
            put(stem, a, 6, 6);
            put(off, a, 6, 0);
            put(spring, a, 1, 0);
            BossNidhogg.M m = BossNidhogg.mem(enc);
            h.assertTrue(enc.feat.groups("sap").size() == 1 && enc.feat.groups("root").size() == 4, "sap + four roots in the plan");
            h.assertTrue(BossNidhogg.onSwamp(enc, stem.position()) && !BossNidhogg.onSwamp(enc, off.position()) && BossNidhogg.onSpring(enc, spring), "stem / off / spring");
            spring.addEffect(new MobEffectInstance(MobEffects.WITHER, 400, 0, false, false));
            h.runAfterDelay(24, () -> {
                h.assertTrue(!spring.hasEffect(MobEffects.WITHER), "the spring cures wither");
                h.assertTrue(BossNidhogg.rot(enc, Tasks.now()), "rot starts");
                BossNidhogg.Rot R = m.rot;
                float s0 = stem.getHealth();
                float o0 = off.getHealth();
                float p0 = spring.getHealth();
                h.runAfterDelay((int) (R.fullAt - Tasks.now()) + 2, () -> {
                    Arena.Cell far = R.order.get(R.order.size() - 1);
                    h.assertTrue(level.getBlockState(new BlockPos(far.x(), far.y(), far.z())).is(Blocks.CRYING_OBSIDIAN) && R.dyed == R.order.size(), "dyed to the far end");
                    h.assertTrue(stem.getHealth() < s0 && stem.hasEffect(MobEffects.WITHER), "the stem poisons " + s0 + " → " + stem.getHealth());
                    h.assertTrue(spring.getHealth() < p0, "the spring is poison too");
                    h.assertTrue(off.getHealth() >= o0, "off the stem safe");
                    Arena.Cell near = R.order.get(0);
                    BlockPos np = new BlockPos(near.x(), near.y(), near.z());
                    Bosses.endEncounter(enc, "manual");
                    h.assertTrue(level.getBlockState(np).is(Blocks.SHROOMLIGHT), "restored at the end " + level.getBlockState(np));
                    LOG.info("[nidhogg-test] OK rot: spring cures · stems dye from the center · stem + spring poisoned · off safe · restored");
                    finish(h, level, a, hold, stem, off, spring);
                });
            });
        });
    }

    /** 뿌리 갉기: 가장 가까운 뿌리로 걸어가 갉음 (회복) → 3% 를 깎으면 멈추고 비틀거림 (받는 피해 ×1.3) → 다시 갉아 끝까지 → 아치 밑 붉은 네모 → 무너짐 (밑 피해) · 끊긴 뿌리 */
    @GameTest(environment = "mmorpg:nidhogg", maxTicks = 900)
    public void gnawStopsOrBreaksTheRoot(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 6, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        ServerPlayer p2 = RpgGearTests.player(h);
        put(p1, a, -3, 0);
        put(p2, a, -3, 2);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            vit(p1, p2);
            BossNidhogg.M m = BossNidhogg.mem(enc);
            enc.boss.setHealth(enc.boss.getMaxHealth() * 0.6F);
            h.assertTrue(BossNidhogg.gnaw(enc, Tasks.now()), "gnaw starts");
            BossNidhogg.Gnaw G = m.gnaw;
            int idx = G.idx;
            waitFor(h, () -> m.gnaw != null && "chew".equals(m.gnaw.stage), 140, () -> {
                h.assertTrue(BossKit.hdist(BossNidhogg.bodyOf(enc), G.stand) < 0.05, "stands by the root");
                float hp0 = enc.boss.getHealth();
                h.runAfterDelay(41, () -> {
                    float healed = enc.boss.getHealth() - hp0;
                    float max = enc.boss.getMaxHealth();
                    h.assertTrue(healed > max * 0.009F, "heals while gnawing " + healed);
                    // 3% 를 깎음 → 멈춤 · 비틀거림
                    h.assertTrue(hit(p1, enc.boss, max * 0.035F), "big hit");
                    h.runAfterDelay(2, () -> {
                        h.assertTrue(m.gnaw == null && m.staggerUntil > Tasks.now() && enc.staggerUntil > Tasks.now(), "stopped → stagger");
                        // 근접 보너스 (몸 곁에서 때림 ×1.1) 를 빼려고 몸에서 먼 쪽 (가운데 너머) 에서 때림
                        Vec3 bb = BossNidhogg.bodyOf(enc);
                        Vec3 cc = Arena.arenaCenter(a);
                        Vec3 away = new Vec3(cc.x - bb.x, 0, cc.z - bb.z).normalize();
                        p2.snapTo(cc.x + away.x * 10, a.y, cc.z + away.z * 10, 0F, 0F);
                        float h0 = enc.boss.getHealth();
                        h.assertTrue(hit(p2, enc.boss, 100F), "hit while staggered");
                        float got = h0 - enc.boss.getHealth();
                        h.assertTrue(Math.abs(got - 130F) < 1F, "+30% " + got);
                        h.assertTrue(!BossNidhogg.broken(enc, idx), "root safe");
                        m.staggerUntil = 0;
                        enc.staggerUntil = 0;
                        Bosses.cast(enc, "pause", 100000);
                        // 다시 → 끝까지
                        h.assertTrue(BossNidhogg.gnaw(enc, Tasks.now()), "gnaw again");
                        BossNidhogg.Gnaw G2 = m.gnaw;
                        waitFor(h, () -> m.gnaw != null && "fall".equals(m.gnaw.stage), 300, () -> {
                            List<int[]> foot = BossNidhogg.footprint(enc, G2.root);
                            h.assertTrue(!foot.isEmpty(), "footprint under the arch");
                            int[] col = foot.get(foot.size() / 2);
                            p2.snapTo(col[0] + 0.5, a.y, col[1] + 0.5, 0F, 0F);
                            float u0 = p2.getHealth();
                            waitFor(h, () -> m.gnaw == null, 60, () -> {
                                h.assertTrue(BossNidhogg.broken(enc, G2.idx), "root broken");
                                h.assertTrue(p2.getHealth() < u0, "hit under the arch " + u0 + " → " + p2.getHealth());
                                h.assertTrue(BossNidhogg.shadows(enc).size() == 3, "its shadow gone");
                                LOG.info("[nidhogg-test] OK gnaw: walks to the root · heals · 3% stops → stagger ×1.3 · full gnaw → collapse hits under the arch · shadow gone");
                                finish(h, level, a, hold, p1, p2);
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * cond 가 참이 될 때까지 (서버 틱마다, 최대 max 틱) 기다렸다가 then (넘으면 실패). 세는 것은 시험 틱 밖 (Kit.ticks — 모드의 틱 일) 에서:
     * 시험 콜백 안에서 runAfterDelay 를 틱마다 넣으면 GameTestInfo 가 돌던 표 (Object2LongOpenHashMap) 가 커지며 서버가 멈춤 (2026-12-04 CI), 같은 Runnable 은 지워짐
     */
    private static void waitFor(GameTestHelper h, java.util.function.BooleanSupplier cond, int max, Runnable then) {
        Kit.ticks(t -> {
            if (t == 0) return true;
            if (cond.getAsBoolean()) {
                h.runAfterDelay(1, then);
                return false;
            }
            if (t > max) {
                h.runAfterDelay(1, () -> h.fail("timed out waiting"));
                return false;
            }
            return true;
        });
    }

    /** 망자의 숨 들이켜기: 가운데로 날아와 앉음 → 들이켬 (그늘 밖의 사람은 입 쪽으로 끌려감, 그늘 안은 그대로) → 입 앞을 물어 삼킴 (피해 + 시듦) */
    @GameTest(environment = "mmorpg:nidhogg", maxTicks = 500)
    public void inhalePullsExceptTheShade(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 7, hold);
        ServerPlayer shade = RpgGearTests.player(h);
        ServerPlayer open = RpgGearTests.player(h);
        put(shade, a, 0, 10);
        put(open, a, 0, 16);
        mmorpg.fabric.party.Parties.testParty(shade, open);
        Bosses.Enc enc = Bosses.summon(a, shade);
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc);
            vit(shade, open);
            BossNidhogg.M m = BossNidhogg.mem(enc);
            List<Vec3> sh = BossNidhogg.shadows(enc);
            h.assertTrue(sh.size() == 4, "four shadows");
            Vec3 s0 = sh.get(0);
            shade.snapTo(s0.x, a.y, s0.z, 0F, 0F);
            put(open, a, 0, 14);
            h.assertTrue(BossNidhogg.inShadow(enc, shade.position()) && !BossNidhogg.inShadow(enc, open.position()), "one in the shade");
            h.assertTrue(BossNidhogg.inhale(enc, Tasks.now(), List.of(shade, open)), "inhale starts");
            BossNidhogg.Inhale I = m.inhale;
            h.runAfterDelay((int) (I.startAt - Tasks.now()) - 1, () -> {
                Vec3 c = Arena.arenaCenter(a);
                h.assertTrue(BossKit.hdist(BossNidhogg.bodyOf(enc), c) < 0.05 && m.body.h == 0, "landed at the center");
                Vec3 mo = BossNidhogg.mouth(enc);
                // 가짜 플레이어는 서버에서 움직이지 않음 → 끌어당기는 빠르기 (입 쪽) 를 틱마다 재어 가장 큰 값으로 확인
                open.setDeltaMovement(Vec3.ZERO);
                shade.setDeltaMovement(Vec3.ZERO);
                Vec3 to = new Vec3(mo.x - open.getX(), 0, mo.z - open.getZ()).normalize();
                double[] best = {0, 0};
                Kit.ticks(t -> {
                    if (t == 0) return true;
                    Vec3 v = open.getDeltaMovement();
                    best[0] = Math.max(best[0], v.x * to.x + v.z * to.z);
                    best[1] = Math.max(best[1], shade.getDeltaMovement().horizontalDistance());
                    return t < 50;
                });
                h.runAfterDelay(53, () -> {
                    h.assertTrue(best[0] > 0.2, "pulled toward the mouth (top speed " + best[0] + ")");
                    h.assertTrue(best[1] < 1e-6, "the shade holds (top speed " + best[1] + ")");
                    // 물어 삼킴: 입 앞에 세움
                    Vec3 fwd = new Vec3(Math.cos(I.yaw), 0, Math.sin(I.yaw));
                    h.runAfterDelay((int) (I.gulpAt - Tasks.now()), () -> {
                        open.snapTo(mo.x + fwd.x * 2, a.y, mo.z + fwd.z * 2, 0F, 0F);
                        float o0 = open.getHealth();
                        h.runAfterDelay(11, () -> {
                            h.assertTrue(open.getHealth() < o0 && open.hasEffect(MobEffects.WITHER), "gulped (hit + wither) " + o0 + " → " + open.getHealth());
                            LOG.info("[nidhogg-test] OK inhale: lands at the center · pulls toward the mouth · the root shade holds · gulp hits + wither");
                            finish(h, level, a, hold, shade, open);
                        });
                    });
                });
            });
        });
    }
}
