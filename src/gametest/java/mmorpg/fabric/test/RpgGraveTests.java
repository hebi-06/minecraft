package mmorpg.fabric.test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import mmorpg.fabric.RpgLeave;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.BossFields;
import mmorpg.fabric.boss.BossGraves;
import mmorpg.fabric.boss.BossKit;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.boss.Ticking;
import mmorpg.fabric.npc.NpcData;
import mmorpg.fabric.party.Parties;
import mmorpg.fabric.skill.Status;
import mmorpg.fabric.ui.Forms;
import mmorpg.fabric.vanilla.Cutscene;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 2027-01-02 보스전 묘비 · 관전 · 부활 (boss.BossGraves — 사용자 "보스전에서 죽으면 관전하게 … 죽은 위치에 묘비 뜨고 거기에 10초 서 있으면 부활되게 부활 횟수는
 * 파티당 2회" · "다 죽고 실패하면 죽은 위치 그대로 있게"): 결계가 닫힌 필드 (하늘의 돌 바닥) 에서 진짜 순서대로 — 쓰러짐 → 관전 · 묘비 → 동료가 서서 부활 (벗어나면 줄어듦) →
 * 두 번 뒤에는 못 살림 → 모두 쓰러지면 제자리에서 일어남 · 혼자 (용암 위에서 쓰러짐) · 쓰러진 채 이김 (보상) · 나가기 · 접속 끊김. 통과하면 [grave-test] OK …
 */
public final class RpgGraveTests {
    private static final String KEY = "scarecrow_king";
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-grave-test");
    private static final int R = 24;
    private static final String ENV = "mmorpg:graves";

    private static Arena.Altar field(ServerLevel level, int slot, String[] hold) {
        BlockPos pos = new BlockPos(46_000 + slot * 90, 150, 46_500);
        int half = R + 12;
        hold[0] = Ticking.holdArea(level, Vec3.atCenterOf(pos), half, "t");
        for (int cx = Math.floorDiv(pos.getX() - half, 16); cx <= Math.floorDiv(pos.getX() + half, 16); cx++) {
            for (int cz = Math.floorDiv(pos.getZ() - half, 16); cz <= Math.floorDiv(pos.getZ() + half, 16); cz++) level.getChunk(cx, cz);
        }
        for (int dx = -(R + 8); dx <= R + 8; dx++) {
            for (int dz = -(R + 8); dz <= R + 8; dz++) level.setBlock(pos.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        Arena.Altar a = Arena.addAltar(KEY, NpcData.dimId(level), pos);
        a.field = true;
        a.built = true;
        a.cooldownUntil = 0;
        return a;
    }

    private static void finish(GameTestHelper h, ServerLevel level, Arena.Altar a, String[] hold, ServerPlayer... players) {
        Bosses.Enc enc = Bosses.encounterAt(a);
        if (enc != null) Bosses.endEncounter(enc, "manual");
        Arena.removeAltar(a);
        Ticking.releaseArea(hold[0]);
        for (ServerPlayer sp : players) {
            Forms.HEADLESS.remove(sp.getUUID());
            Parties.testLeave(sp);
            Status.clear(sp);
            level.getServer().getPlayerList().remove(sp);
        }
        h.succeed();
    }

    private static ServerPlayer player(GameTestHelper h, Arena.Altar a, double dx, double dz) {
        ServerPlayer sp = RpgGearTests.player(h);
        Forms.HEADLESS.add(sp.getUUID());
        put(sp, a, dx, dz);
        return sp;
    }

    private static void put(ServerPlayer sp, Arena.Altar a, double dx, double dz) {
        Vec3 c = Arena.arenaCenter(a);
        at(sp, new Vec3(c.x + dx, a.y, c.z + dz));
    }

    private static void at(ServerPlayer sp, Vec3 v) {
        sp.snapTo(v.x, v.y, v.z, 0F, 0F);
        sp.setOnGround(true);
    }

    private static void freeze(Bosses.Enc enc) {
        Bosses.hold(enc, true);
        Bosses.cast(enc, "pause", 100_000);
        enc.farAt = Long.MAX_VALUE / 4;
    }

    private static GameType mode(ServerPlayer sp) {
        return sp.gameMode.getGameModeForPlayer();
    }

    private static boolean up(ServerPlayer sp) {
        return mode(sp) == GameType.SURVIVAL && !BossGraves.isDown(sp) && sp.isAlive() && !sp.isDeadOrDying();
    }

    /** 쓰러짐 → 관전 · 묘비 → 10초 서서 부활 (벗어나면 줄어듦) · 맞지 않는 3초 → 두 번째 부활 → 세 번째는 못 살림 · 동료 따라보기 → 모두 쓰러짐 → 제자리에서 일어남 */
    @GameTest(environment = ENV, maxTicks = 1500)
    public void graveRevivesTwiceThenWipe(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 0, hold);
        ServerPlayer p1 = player(h, a, 4, 15);
        ServerPlayer p2 = player(h, a, -8, 12);
        Parties.testParty(p1, p2);
        Bosses.Enc enc = BossFields.start(p1, a);
        h.assertTrue(enc != null, "fight started");
        long start = (long) Arena.BOSS.num("summonDelay") + 8;
        h.runAfterDelay(start, () -> {
            h.assertTrue("fight".equals(enc.state) && BossFields.locked(enc) && enc.locked.size() == 2, "both locked in (" + enc.state + ")");
            freeze(enc);
            p2.addEffect(new MobEffectInstance(MobEffects.SPEED, 600));
            Vec3 died = p2.position();
            BlockPos crop = BlockPos.containing(died.x + 1, a.y + 0.1, died.z + 1);
            level.setBlock(crop, Blocks.WHEAT.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            Status.kill(p2, enc.boss);
            BossGraves.Down d = BossGraves.of(p2.getUUID());
            h.assertTrue(d != null && mode(p2) == GameType.SPECTATOR && !p2.isDeadOrDying() && p2.isAlive(), "no death screen · spectating (" + mode(p2) + ")");
            h.assertTrue(p2.getActiveEffects().isEmpty(), "effects gone like a real death");
            h.assertTrue(BossKit.hdist(d.at(), died) < 0.3 && Math.abs(d.at().y - a.y) < 0.01, "grave where he fell " + d.at() + " / " + died);
            h.assertTrue(d.stone() != null && d.stone().standing() && !d.closed() && BossGraves.left(enc) == 2, "grave up · two revives left");
            h.assertTrue(d.stone().mownCount() > 0 && level.getBlockState(crop).isAir(), "wheat around the grave cleared while it stands");
            h.assertTrue(Cutscene.watching(p2), "grave scene plays");
            h.assertTrue(BossKit.fighters(enc).contains(p1) && !BossKit.fighters(enc).contains(p2) && enc.wipeAt == 0, "the boss only sees the one standing");
            at(p1, d.at().add(1.6, 0, 0));
            h.runAfterDelay(121, () -> {
                double k = d.progress();
                h.assertTrue(k > 0.42 && k < 0.56 && d.stone().lit() == (int) Math.floor(k * 10 + 1e-6), "five seconds → half (" + k + " · lit " + d.stone().lit() + ")");
                h.assertTrue(enc.locked.contains(p2.getUUID()) && BossGraves.isDown(p2), "seat kept while spectating");
                at(p1, d.at().add(9, 0, 0));
                h.runAfterDelay(40, () -> {
                    double less = d.progress();
                    h.assertTrue(less < k - 0.15 && less > k - 0.25, "leaving the ring drains (" + k + " → " + less + ")");
                    at(p1, d.at().add(0, 0, 2));
                    h.runAfterDelay(Math.round((1 - less) * 200) + 4, () -> {
                        h.assertTrue(up(p2), "revived (" + mode(p2) + ")");
                        h.assertTrue(level.getBlockState(crop).is(Blocks.WHEAT), "wheat back after the grave is gone");
                        h.assertTrue(BossKit.hdist(p2.position(), died) < 0.5, "at the grave " + p2.position());
                        double hp = p2.getHealth() / p2.getMaxHealth();
                        h.assertTrue(hp > 0.45 && hp < 0.6, "half health " + hp);
                        h.assertTrue(enc.revives == 1 && BossGraves.left(enc) == 1 && BossKit.fighters(enc).contains(p2), "one revive used · fighting again");
                        h.assertTrue(BossGraves.safe(p2) && !Status.kill(p2, enc.boss) && up(p2), "protected right after (even from an instant kill)");
                        h.runAfterDelay(66, () -> second(h, level, a, hold, enc, p1, p2));
                    });
                });
            });
        });
    }

    private static void second(GameTestHelper h, ServerLevel level, Arena.Altar a, String[] hold, Bosses.Enc enc, ServerPlayer p1, ServerPlayer p2) {
        h.assertTrue(!BossGraves.safe(p2), "protection over");
        Status.kill(p2, enc.boss);
        BossGraves.Down d2 = BossGraves.of(p2.getUUID());
        h.assertTrue(d2 != null && !d2.closed(), "second grave can still be raised");
        at(p1, d2.at().add(-1.5, 0, 0));
        h.runAfterDelay(226, () -> {
            h.assertTrue(up(p2) && enc.revives == 2 && BossGraves.left(enc) == 0, "second revive (" + enc.revives + ")");
            h.runAfterDelay(66, () -> {
                Vec3 died2 = p2.position();
                Status.kill(p2, enc.boss);
                BossGraves.Down d3 = BossGraves.of(p2.getUUID());
                h.assertTrue(d3 != null && d3.closed() && d3.stone().closed(), "no revives left → dark grave");
                at(p1, d3.at().add(1.2, 0, 0));
                h.runAfterDelay(70, () -> {
                    h.assertTrue(d3.progress() == 0 && BossGraves.isDown(p2), "standing there does nothing now");
                    // 연출 (46틱) 이 끝나 자유롭게 보는 중: 좌클릭 = 동료를 따라감 · 다시 = 자유
                    h.assertTrue(!Cutscene.watching(p2) && BossGraves.click(p2), "free camera");
                    h.assertTrue(p1.getUUID().equals(BossGraves.watching(p2)) && p2.getCamera() instanceof ArmorStand, "follows the teammate " + p2.getCamera());
                    h.assertTrue(!BossGraves.click(p1), "a standing fighter's click is an attack");
                    h.runAfterDelay(12, () -> {
                        h.assertTrue(p2.getCamera() instanceof ArmorStand s && s.position().distanceTo(p1.position()) < 9, "chase camera near the teammate");
                        BossGraves.click(p2);
                        h.assertTrue(BossGraves.watching(p2) == null && p2.getCamera() == p2, "back to the free camera");
                        Vec3 died1 = p1.position();
                        Status.kill(p1, enc.boss);
                        h.assertTrue(BossGraves.isDown(p1) && enc.wipeAt > Tasks.now() && Bosses.encounterAt(a) == enc, "wipe: three seconds left");
                        // 동료의 묘비 1.2칸 곁에서 쓰러짐: 묘비끼리 겹치지 않게 한 걸음 옆에
                        Vec3 own = BossGraves.of(p1.getUUID()).at();
                        h.assertTrue(BossKit.hdist(own, d3.at()) > 1.25 && BossKit.hdist(own, died1) < 2.2, "graves side by side " + own + " / " + d3.at());
                        h.runAfterDelay(66, () -> {
                            h.assertTrue(Bosses.encounterAt(a) == null, "the fight is over");
                            h.assertTrue(up(p1) && up(p2), "everyone up again " + mode(p1) + " " + mode(p2));
                            h.assertTrue(BossKit.hdist(p1.position(), own) < 0.3 && BossKit.hdist(p2.position(), died2) < 0.6,
                                    "where they fell, not at the spawn: " + p1.position() + " / " + died1 + " · " + p2.position() + " / " + died2);
                            h.assertTrue(p1.getHealth() > p1.getMaxHealth() * 0.98 && p2.getHealth() > p2.getMaxHealth() * 0.98, "full health");
                            h.runAfterDelay(20, () -> {
                                h.assertTrue(!Forms.isOpen(p1) && !Forms.isOpen(p2) && Bosses.encounterAt(a) == null, "no challenge window pops up by itself");
                                LOG.info("[grave-test] OK fall → spectate · grave · 10 s (drains when left) → 50% at the grave · protected 3 s · 2 revives · third dark · chase camera · wipe → up where they fell");
                                finish(h, level, a, hold, p1, p2);
                            });
                        });
                    });
                });
            });
        });
    }

    /** 혼자: 용암 위에서 쓰러짐 → 묘비는 곁의 단단한 바닥에 → 3초 뒤 싸움이 끝나고 그 자리에서 일어남 (스폰이 아니라) */
    @GameTest(environment = ENV, maxTicks = 300)
    public void soloStaysWhereHeFell(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 1, hold);
        Vec3 c = Arena.arenaCenter(a);
        ServerPlayer sp = player(h, a, 2, 14);
        Bosses.Enc enc = BossFields.start(sp, a);
        h.assertTrue(enc != null, "fight started");
        h.runAfterDelay((long) Arena.BOSS.num("summonDelay") + 8, () -> {
            h.assertTrue("fight".equals(enc.state) && enc.locked.size() == 1, "alone in the fight");
            freeze(enc);
            for (int dx = -1; dx <= 1; dx++) { // 밀밭 바닥이 깔린 뒤에 (싸움이 시작될 때 모듈이 바닥을 다시 놓음)
                for (int dz = -1; dz <= 1; dz++) level.setBlock(BlockPos.containing(c.x + 9 + dx, a.y - 1, c.z + 9 + dz), Blocks.LAVA.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            at(sp, new Vec3(c.x + 9, a.y + 2, c.z + 9));
            Vec3 died = sp.position();
            Status.kill(sp, enc.boss);
            BossGraves.Down d = BossGraves.of(sp.getUUID());
            h.assertTrue(d != null && enc.wipeAt > Tasks.now(), "alone = a wipe at once");
            BlockPos under = BlockPos.containing(d.at().x, d.at().y - 0.5, d.at().z);
            h.assertTrue(level.getBlockState(under).getFluidState().isEmpty() && !level.getBlockState(under).isAir() && BossKit.hdist(d.at(), died) > 1.3
                    && BossKit.hdist(d.at(), died) < 4.6, "grave on solid ground beside the lava: " + d.at() + " on "
                    + level.getBlockState(under));
            h.runAfterDelay(66, () -> {
                h.assertTrue(Bosses.encounterAt(a) == null && up(sp), "fight over · up again (" + mode(sp) + ")");
                h.assertTrue(BossKit.hdist(sp.position(), d.at()) < 0.4 && sp.level() == level && sp.getHealth() > sp.getMaxHealth() * 0.98, "at the grave, full health "
                        + sp.position());
                LOG.info("[grave-test] OK solo: fell over lava at {} → up at {} after 3 s", died, sp.position());
                finish(h, level, a, hold, sp);
            });
        });
    }

    /** 쓰러진 채 이김: 일어나 보상 · 처치에 함께 */
    @GameTest(environment = ENV, maxTicks = 300)
    public void winWhileDownIsShared(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 2, hold);
        ServerPlayer p1 = player(h, a, 3, 10);
        ServerPlayer p2 = player(h, a, -9, 9);
        Parties.testParty(p1, p2);
        Bosses.Enc enc = BossFields.start(p1, a);
        List<UUID> got = new ArrayList<>();
        BiConsumer<String, List<ServerPlayer>> hook = (k, ps) -> {
            for (ServerPlayer p : ps) if (p == p1 || p == p2) got.add(p.getUUID());
        };
        h.runAfterDelay((long) Arena.BOSS.num("summonDelay") + 8, () -> {
            freeze(enc);
            Status.kill(p2, enc.boss);
            h.assertTrue(BossGraves.isDown(p2), "one down");
            Bosses.addBossKillHook(hook);
            h.runAfterDelay(60, () -> {
                at(p1, enc.boss.position().add(0, 0, 3));
                enc.immune = false;
                enc.boss.setHealth(1F);
                enc.boss.hurtServer(level, p1.damageSources().playerAttack(p1), 5000F);
                h.runAfterDelay(2, () -> {
                    Bosses.removeBossKillHook(hook);
                    h.assertTrue(Bosses.encounterAt(a) == null && "dead".equals(enc.state), "boss down (" + enc.state + ")");
                    h.assertTrue(got.contains(p1.getUUID()) && got.contains(p2.getUUID()), "both share the kill and the rewards " + got.size());
                    h.assertTrue(up(p2) && enc.revives == 0, "the one who was down stands up for the win (" + mode(p2) + ")");
                    LOG.info("[grave-test] OK won while one was down: up again · rewards for both");
                    finish(h, level, a, hold, p1, p2);
                });
            });
        });
    }

    /** 접속이 끊기면 살아 있는 몸으로 저장 (묘비 자리) · 돌아오면 다시 관전 · /관전 나가기 = 싸움에서 빠져 스폰으로 */
    @GameTest(environment = ENV, maxTicks = 300)
    public void leavingAndComingBack(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 3, hold);
        ServerPlayer p1 = player(h, a, 3, 12);
        ServerPlayer p2 = player(h, a, -9, 11);
        Parties.testParty(p1, p2);
        Bosses.Enc enc = BossFields.start(p1, a);
        h.runAfterDelay((long) Arena.BOSS.num("summonDelay") + 8, () -> {
            freeze(enc);
            Status.kill(p2, enc.boss);
            BossGraves.Down d = BossGraves.of(p2.getUUID());
            RpgLeave.fire(p2.connection, level.getServer());
            h.assertTrue(mode(p2) == GameType.SURVIVAL && BossKit.hdist(p2.position(), d.at()) < 0.1, "saved as a living body at the grave (" + mode(p2) + ")");
            h.assertTrue(enc.locked.contains(p2.getUUID()) && BossGraves.of(p2.getUUID()) == d, "seat and grave stay");
            h.runAfterDelay(15, () -> {
                h.assertTrue(mode(p2) == GameType.SPECTATOR && BossGraves.isDown(p2), "back in the fight → spectating again");
                h.assertTrue(BossGraves.leave(p2), "leave");
                h.assertTrue(up(p2) && !enc.locked.contains(p2.getUUID()) && !d.stone().standing(), "out of the fight · grave gone");
                h.assertTrue(p2.level() != level || BossKit.hdist(p2.position(), Arena.arenaCenter(a)) > R, "away from the arena " + p2.position());
                h.assertTrue(!BossGraves.leave(p1), "nothing to leave for a standing fighter");
                LOG.info("[grave-test] OK disconnect keeps the seat · comes back as a spectator · leaving gives the seat up");
                finish(h, level, a, hold, p1, p2);
            });
        });
    }
}
