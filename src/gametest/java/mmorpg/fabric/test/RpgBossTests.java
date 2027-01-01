package mmorpg.fabric.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import mmorpg.core.Rules;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.AltarBlocks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.BossClock;
import mmorpg.fabric.boss.BossCommands;
import mmorpg.fabric.boss.BossKit;
import mmorpg.fabric.boss.BossScarecrow;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.boss.Ticking;
import mmorpg.fabric.gear.GearItems;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.mob.MobData;
import mmorpg.fabric.npc.NpcData;
import mmorpg.fabric.rune.RuneItems;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.Status;
import mmorpg.fabric.ui.FormNet;
import mmorpg.fabric.ui.Forms;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 5단계 게임 시험 (서버) — 보스 엔진 (bosses.js · bosskit.js) · 허수아비 킹 (boss_scarecrow.js): 제단 누르기 → 도전 창 → 소환 (3초) · 체력 = 설정,
 * 플레이어마다 무적 시간 (둘이 같은 틱에 때리면 둘 다, 한 사람이 0.5초 안에 다시 때리면 막힘 · 더 세면 차이만큼, 평타 뒤 스킬은 따로), 근접 보너스 ×1.1,
 * 필드 밖 · 환경 피해 막기, 쓰러뜨리면 보상 (가방 · 경험치) · 처치 훅 (퀘스트) · 재사용 대기, 싸우는 사람이 없으면 10초 뒤 초기화,
 * 패턴: 짚단 감옥 (속박 → 감옥을 부수면 풀림) · 분신 (가짜 = 침묵, 진짜 = 비틀거림) · 수확의 낫 (토템 밖 즉사) · 원거리 견제 (불), 소리 이름 · /boss.
 * 필드는 신전 없이 하늘 (y 150) 의 돌 바닥 + 제단 (지었다고 표시 — 특징 자리는 설계에서). 시험마다 멀리 (x 44_000 + 80 × 번호). 통과하면 [boss-test] OK 줄.
 */
public final class RpgBossTests {
    private static final String KEY = "scarecrow_king";
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-boss-test");
    private static final int R = 24; // 2026-12-23 필드 넓히기 (16 → 24 — config.js WIDEN · rules_more.json)

    // ------------------------------------------------------------ 도우미

    /** 시험 필드: 둘레를 붙잡아 불러오고 돌 바닥 (반지름 R + 6) + 제단 블록, 목록에 넣고 지었다고 표시 */
    private static Arena.Altar field(ServerLevel level, int slot, String[] hold) {
        BlockPos pos = new BlockPos(44_000 + slot * 80, 150, 44_000);
        int half = R + 8;
        hold[0] = Ticking.holdArea(level, Vec3.atCenterOf(pos), half, "t");
        for (int cx = Math.floorDiv(pos.getX() - half, 16); cx <= Math.floorDiv(pos.getX() + half, 16); cx++) {
            for (int cz = Math.floorDiv(pos.getZ() - half, 16); cz <= Math.floorDiv(pos.getZ() + half, 16); cz++) level.getChunk(cx, cz);
        }
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -(R + 6); dx <= R + 6; dx++) {
            for (int dz = -(R + 6); dz <= R + 6; dz++) {
                m.set(pos.getX() + dx, pos.getY() - 1, pos.getZ() + dz);
                level.setBlock(m, stone, Block.UPDATE_CLIENTS);
                for (int dy = 0; dy < 10; dy++) {
                    m.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    if (!level.getBlockState(m).isAir()) level.setBlock(m, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        level.setBlock(pos, AltarBlocks.block(KEY).defaultBlockState(), Block.UPDATE_ALL);
        Arena.Altar a = Arena.addAltar(KEY, NpcData.dimId(level), pos);
        a.built = true;
        a.cooldownUntil = 0;
        return a;
    }

    /** 끝: 싸움 정리 · 목록에서 빼기 · 붙잡은 땅 놓기 · 가짜 플레이어 빼기 */
    private static void finish(GameTestHelper h, ServerLevel level, Arena.Altar a, String[] hold, ServerPlayer... players) {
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
    private static void put(ServerPlayer sp, Arena.Altar a, double dx, double dz) {
        Vec3 c = Arena.arenaCenter(a);
        sp.snapTo(c.x + dx, a.y, c.z + dz, 0F, 0F);
        sp.setOnGround(true);
    }

    /** 플레이어를 보스에게서 (dx, dz) 자리에 */
    private static void near(ServerPlayer sp, Entity boss, Arena.Altar a, double dx, double dz) {
        sp.snapTo(boss.getX() + dx, a.y, boss.getZ() + dz, 0F, 0F);
        sp.setOnGround(true);
    }

    /** 보스를 멈춤 (걷지 않고, 틀 "pause" 동안 패턴 · 평타 없음 — 시험이 부르는 패턴은 틀을 바꿈) */
    private static void freeze(Bosses.Enc enc, int ticks) {
        Bosses.hold(enc, true);
        Bosses.cast(enc, "pause", ticks);
        enc.farAt = Long.MAX_VALUE / 4;
    }

    /** 2026-12-04 시험이 부른 패턴이 끝나 보스가 풀려도 다른 패턴 · 평타가 끼어들지 않게 (다음 패턴 틱 · 평타 틱을 멀리) */
    private static void quiet(Bosses.Enc enc) {
        BossScarecrow.M m = BossScarecrow.mem(enc);
        if (m != null) {
            for (String k : new ArrayList<>(m.next.keySet())) m.next.put(k, Long.MAX_VALUE / 4);
            m.reapAt = Long.MAX_VALUE / 4;
            m.armyAt = Long.MAX_VALUE / 4;
            m.decoyDone.add(0.6);
            m.decoyDone.add(0.25);
        }
        enc.meleeAt = Long.MAX_VALUE / 4;
        enc.farAt = Long.MAX_VALUE / 4;
    }

    private static boolean hit(ServerPlayer sp, Entity e, float amount) {
        return e.hurtServer((ServerLevel) e.level(), sp.damageSources().playerAttack(sp), amount);
    }

    private static int count(ServerPlayer sp, net.minecraft.world.item.Item item) {
        return RpgGearTests.countIn(sp, item);
    }

    // ------------------------------------------------------------ 시험

    /** 소리 이름: 보스 10종 · 엔진 · 상태가 쓰는 베드락 소리 모두 자바 소리로 풀림, 맞는 상자 (감옥 1.6×2.6), 모듈 등록, /boss altar · list */
    /** 2026-12-24 파티별 보스 체력 (사용자 "파티별 보스 체력 개선" · 카드 "한 명마다 +100%"): 필드 보스 × 인원 · 월드 보스는 설정 인원 몫 · 시험 · 이야기는 그대로 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 20)
    public void partyHpScales(GameTestHelper h) {
        mmorpg.core.Obj sc = Arena.BOSSES.obj("scarecrow_king");
        h.assertTrue(Math.abs(Bosses.partyMult(sc, "scarecrow_king", 1) - 1) < 1e-9 && Math.abs(Bosses.partyMult(sc, "scarecrow_king", 4) - 4) < 1e-9,
                "field boss × n (" + Bosses.partyMult(sc, "scarecrow_king", 4) + ")");
        h.assertTrue(Math.abs(Bosses.partyMult(sc, "scarecrow_king", 20) - 8) < 1e-9, "capped at 8 players");
        mmorpg.core.Obj vk = Arena.BOSSES.obj("void_knight");
        h.assertTrue(Math.abs(Bosses.partyMult(vk, "void_knight", 4) - 1) < 1e-9 && Math.abs(Bosses.partyMult(vk, "void_knight", 1) - 0.25) < 1e-9,
                "world boss = share of 4 (" + Bosses.partyMult(vk, "void_knight", 1) + ")");
        for (String k : Arena.BOSSES.keys()) {
            mmorpg.core.Obj d = Arena.BOSSES.obj(k);
            if (d.truthy("trial") || d.truthy("story") || Bosses.isStoryEnd(d)) h.assertTrue(Bosses.partyMult(d, k, 4) == 1, k + " (trial / story) unchanged");
        }
        h.succeed();
    }

    @GameTest(environment = "mmorpg:boss", maxTicks = 20)
    public void soundsHitboxesAndCommand(GameTestHelper h) {
        List<String> missing = new ArrayList<>();
        for (String s : BossKit.soundNames()) if (BossKit.sound(s) == null) missing.add(s);
        h.assertTrue(missing.isEmpty(), "unmapped boss sounds " + missing);
        float[] cage = MobData.hitbox(BossScarecrow.CAGE);
        h.assertTrue(cage != null && Math.abs(cage[0] - 1.6) < 1e-4 && Math.abs(cage[1] - 2.6) < 1e-4, "cage hitbox");
        h.assertTrue(MobData.hitbox("rpg:prop_label") == null && MobData.hitbox(BossScarecrow.BOMB) == null, "no hitbox for label · bomb");
        h.assertTrue(Bosses.module(KEY) instanceof BossScarecrow, "scarecrow module registered");
        h.assertTrue(BossKit.bossLabel(10, "수확의 왕", "허수아비 킹").equals("§e[Lv.10] §6수확의 왕 §c허수아비 킹"), "label");
        h.assertTrue(MobData.get("rpg:boss_scarecrow_king").bossName().equals(BossKit.bossLabel(10, "수확의 왕", "허수아비 킹")), "label = boss bar name");
        ServerPlayer op = RpgGearTests.player(h);
        BossCommands.boss(op, "altar", "kraken");
        h.assertTrue(count(op, AltarBlocks.block("kraken").asItem()) == 1, "/boss altar kraken");
        h.assertTrue(BossCommands.boss(op, "list", null), "/boss list");
        LOG.info("[boss-test] OK sounds {} resolve, cage hitbox 1.6x2.6, module, /boss altar", BossKit.soundNames().size());
        RpgGearTests.done(h, op);
    }

    /**
     * 2026-12-28 그림 도전 창 (VanillaBossPage) 의 내용: 보스 필드가 있는 보스 모두 (갈래 포함) — 이름 · 레벨 · 권장 인원 (짧게) · 다시 도전 ·
     * 보상 칸 (골드 · 룬 뽑기권 …) · 예전 창의 글 · 보스 그림 (갈래는 기본 키 그림)
     */
    @GameTest(environment = "mmorpg:boss", maxTicks = 40)
    public void challengeWindowInfo(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer sp = RpgGearTests.player(h);
        List<Arena.Altar> made = new ArrayList<>();
        try {
            int i = 0;
            for (String key : List.of("scarecrow_king", "scorpions", "kraken", "great_worm", "laeta", "jormungandr", "nidhogg", "skoll_hati", "ymir",
                    "fortia", "surtr", "surtr_wall", "void_knight", "void_knight_pass", "hel", "loki", "baldr")) {
                Arena.Altar a = Arena.addAltar(key, NpcData.dimId(level), new BlockPos(-70_000 + 40 * i++, 120, 70_000));
                made.add(a);
                a.built = true;
                Bosses.Challenge c = Bosses.challengeInfo(sp, a, Arena.BOSSES.obj(key));
                h.assertTrue(c.name() != null && !c.name().isEmpty() && c.level() > 0, key + " name/level " + c.name() + " " + c.level());
                h.assertTrue(!c.recommendShort().equals("?") && !c.againShort().isEmpty(), key + " short " + c.recommendShort() + " " + c.againShort());
                h.assertTrue(c.loot().stream().anyMatch(l -> l.kind().equals("ticket") || l.kind().equals("ticket_adv")), key + " loot " + c.loot());
                h.assertTrue(c.detail().size() > 2 && String.join("\n", c.detail()).contains("보상"), key + " detail " + c.detail());
                h.assertTrue(mmorpg.fabric.vanilla.VanillaBossPage.hasPortrait(c.key()) || mmorpg.fabric.vanilla.VanillaBossPage.hasPortrait(c.altarKey()),
                        key + " portrait");
            }
            Bosses.Challenge s = Bosses.challengeInfo(sp, made.get(10), Arena.BOSSES.obj("surtr"));
            h.assertTrue(s.transcend() && !s.raid() && s.recommendShort().equals("4"), "surtr transcend 4 " + s.recommendShort());
            Bosses.Challenge l = Bosses.challengeInfo(sp, made.get(15), Arena.BOSSES.obj("loki"));
            h.assertTrue(l.raid() && l.againShort().equals("주1회"), "loki raid weekly " + l.againShort());
            LOG.info("[boss-test] OK challenge window info for 16 bosses (portraits · loot · short values)");
        } finally {
            for (Arena.Altar a : made) Arena.removeAltar(a);
        }
        RpgGearTests.done(h, sp);
    }

    /** 제단 누르기 → 도전 창 → 도전 → 소환진 3초 → 보스 (체력 = 설정 2500 · 이름 · 무리 태그) · 싸우는 중 누르면 체력 알림 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 200)
    public void altarChallengeSummons(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 0, hold);
        ServerPlayer sp = RpgGearTests.player(h);
        Forms.HEADLESS.add(sp.getUUID());
        put(sp, a, 0, 8);
        Arena.onAltarUse.accept(sp, a);
        h.assertTrue(Forms.last(sp) instanceof FormNet.MenuPayload m && m.title().contains("허수아비 킹에게 도전") && m.buttons().size() == 2
                && m.text().contains("근접 보너스") && !m.text().contains("원거리 견제") && !m.text().contains("불붙은 짚단") && m.text().contains("제한 시간 5분"),
                "challenge form (0.34.0 no far-shot hint · 2026-12-22 5 minute limit) " + Forms.last(sp));
        Forms.answer(sp, 0, null);
        Bosses.Enc enc = Bosses.encounterAt(a);
        h.assertTrue(enc != null && "summon".equals(enc.state) && enc.starter == sp, "summoning " + enc);
        long t0 = Tasks.now();
        boolean[] told = {false};
        h.succeedWhen(() -> {
            if (!"fight".equals(enc.state)) throw h.assertionException("still " + enc.state);
            BedrockMob b = enc.boss;
            h.assertTrue(Tasks.now() - t0 >= 60, "summon delay " + (Tasks.now() - t0));
            h.assertTrue(b != null && !b.isRemoved() && b.isAlive(), "boss spawned");
            h.assertTrue(b.getMaxHealth() == TestScale.hp(enc, 2500) && b.getHealth() == TestScale.hp(enc, 2500), "hp " + b.getHealth() + "/" + b.getMaxHealth());
            h.assertTrue(Bosses.encounterOf(b) == enc && Bosses.unitOf(b) == enc && enc.units.size() == 1, "registered");
            h.assertTrue(b.getCustomName() != null && b.getCustomName().getString().contains("허수아비 킹"), "name " + b.getCustomName());
            h.assertTrue(b.entityTags().contains("rpg_boss") && Kit.hasFamily(b, "rpg_boss"), "family tag " + b.entityTags());
            h.assertTrue(BossScarecrow.mem(enc) != null, "module started");
            if (!told[0]) {
                told[0] = true;
                Forms.HEADLESS.add(sp.getUUID());
                Arena.onAltarUse.accept(sp, a); // 싸우는 중: 창 없이 체력
                h.assertTrue(Forms.last(sp) == null, "no form while fighting " + Forms.last(sp));
            }
            LOG.info("[boss-test] OK altar → challenge form → summon (60 ticks) → boss hp 2500");
            finish(h, level, a, hold, sp);
        });
    }

    /**
     * 2026-12-22 제한 시간 (사용자 "일반 보스는 5분 · 월드보스는 10분" — BossClock): 보스마다 5분 · 10분 (갈래는 바탕을 따름) · 막대 아래 모래시계 → 1분 아래 빨강 →
     * 0초 시간 초과 (피해 막힘) → windup 틱 뒤 필드 안 모두 즉사 · 끝나면 줄을 치움
     */
    @GameTest(environment = "mmorpg:boss", maxTicks = 300)
    public void bossClockTimesOut(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 23, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        put(p1, a, 0, 8);
        mmorpg.core.Obj T = Arena.BOSS.obj("timeLimit");
        long normal = (long) T.num("boss");
        long world = (long) T.num("world");
        h.assertTrue(normal == 6000 && world == 12000, "5 min · 10 min " + normal + " / " + world);
        for (String k : List.of("scarecrow_king", "scorpions", "kraken", "great_worm", "jormungandr", "nidhogg", "skoll_hati", "ymir")) {
            h.assertTrue(BossClock.limitOf(Arena.BOSSES.obj(k)) == normal, k + " 5 min " + BossClock.limitOf(Arena.BOSSES.obj(k)));
        }
        for (String k : List.of("surtr", "surtr_wall", "void_knight", "void_knight_pass", "hel", "hel_story", "laeta", "fortia")) {
            h.assertTrue(BossClock.limitOf(Arena.BOSSES.obj(k)) == world, k + " 10 min " + BossClock.limitOf(Arena.BOSSES.obj(k)));
        }
        Bosses.Enc enc = Bosses.summon(a, p1);
        int wu = (int) T.num("windup");
        h.runAfterDelay(70, () -> {
            h.assertTrue("fight".equals(enc.state) && enc.boss != null, "fight " + enc.state);
            freeze(enc, 100000);
            quiet(enc);
            long left = BossClock.left(enc, Tasks.now());
            h.assertTrue(left > normal - 20 && left <= normal, "5 minute clock " + left);
            String row = enc.boss.bossRow().getName().getString();
            h.assertTrue(enc.boss.barTime() > 0 && !enc.boss.barUrgent() && row.contains(mmorpg.core.BossBarView.clock(enc.boss.barTime())), "hourglass row " + row);
            enc.immune = false;
            BossClock.setLeft(enc, Tasks.now(), 30);
        });
        h.runAfterDelay(80, () -> {
            String row = enc.boss.bossRow().getName().getString();
            h.assertTrue(enc.boss.barUrgent() && row.contains("00:0"), "red in the last minute " + row);
            h.assertTrue(!p1.isDeadOrDying(), "alive before the limit");
        });
        h.runAfterDelay(104, () -> {
            String row = enc.boss.bossRow().getName().getString();
            h.assertTrue(BossClock.over(enc, Tasks.now()) && enc.doomAt > 0, "time up → doom " + BossClock.left(enc, Tasks.now()));
            h.assertTrue(row.contains("00:00"), "00:00 " + row);
            float hp = enc.boss.getHealth();
            hit(p1, enc.boss, 50F);
            h.assertTrue(enc.boss.getHealth() == hp, "no damage after the limit " + enc.boss.getHealth());
            h.assertTrue(!p1.isDeadOrDying(), "doom winds up first");
        });
        h.runAfterDelay(100 + wu + 6, () -> {
            h.assertTrue(p1.isDeadOrDying(), "everyone in the field dies");
            BedrockMob b = enc.boss;
            Bosses.endEncounter(enc, "manual");
            h.assertTrue(b.barTime() < 0, "clock row cleared");
            LOG.info("[boss-test] OK clock: 5 min (world 10 min) → red last minute → 00:00 no damage → doom → everyone in the field dies");
            finish(h, level, a, hold, p1);
        });
    }

    /** 플레이어마다 무적 시간 · 평타와 스킬은 따로 · 근접 보너스 · 필드 밖 · 환경 피해 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 200)
    public void perPlayerIframes(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 1, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        ServerPlayer p2 = RpgGearTests.player(h);
        ServerPlayer p3 = RpgGearTests.player(h);
        ServerPlayer out = RpgGearTests.player(h);
        put(p1, a, 0, 10);
        put(p2, a, 0, -10);
        put(p3, a, 10, 0);
        put(out, a, 0, R + 4);
        mmorpg.fabric.party.Parties.testParty(p1, p2, p3, out); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.assertTrue(enc != null, "summoned");
        h.runAfterDelay(64, () -> {
            h.assertTrue("fight".equals(enc.state), "fight " + enc.state);
            freeze(enc, 1000);
            BedrockMob b = enc.boss;
            near(p1, b, a, 0, 8);
            near(p2, b, a, 0, -8);
            near(p3, b, a, 2.4, 0); // 몸 겉면에서 1.1칸 (근접 보너스)
            put(out, a, 0, R + 4); // 필드 + 2.5칸 밖
            float hp0 = b.getHealth();
            // 같은 틱에 둘이 때림 → 둘 다 들어감
            h.assertTrue(hit(p1, b, 100F), "p1 lands");
            h.assertTrue(hit(p2, b, 100F), "p2 lands in the same tick");
            h.assertTrue(Math.abs(b.getHealth() - (hp0 - 200)) < 1e-3, "both counted " + b.getHealth());
            // 한 사람이 0.5초 안에 다시 (같은 세기) → 막힘
            h.assertFalse(hit(p1, b, 100F), "p1 again within iframes is blocked");
            h.assertTrue(Math.abs(b.getHealth() - (hp0 - 200)) < 1e-3, "blocked hit took nothing " + b.getHealth());
            // 더 센 공격 → 차이만큼
            h.assertTrue(hit(p1, b, 150F), "stronger hit lands");
            h.assertTrue(Math.abs(b.getHealth() - (hp0 - 250)) < 1e-3, "difference only " + b.getHealth());
            // 평타 뒤 스킬 → 따로 셈 (들어감)
            h.assertTrue(Kit.applySkillDamage(p1, b, 100, false, Kit.Cause.ATTACK, null), "skill after melee lands");
            h.assertTrue(Math.abs(b.getHealth() - (hp0 - 350)) < 1e-3, "skill counted " + b.getHealth());
            h.assertFalse(Kit.applySkillDamage(p1, b, 100, false, Kit.Cause.ATTACK, null), "second skill within iframes blocked");
            // 근접 보너스 ×1.1
            h.assertTrue(Bosses.isClose(b, enc.def, p3, 3) && hit(p3, b, 100F), "close hit lands");
            h.assertTrue(Math.abs(b.getHealth() - (hp0 - 460)) < 1e-2, "close bonus x1.1 " + b.getHealth());
            // 피해 숫자 자리: 가슴 높이, 몸 (반폭 1.3칸) 안이 아니라 때린 사람 쪽 겉면 (자바 글자 엔티티는 몸에 가려짐) — p3 (동쪽 2.4칸) 쪽 1.6칸
            Vec3 anchor = Bosses.textAnchor(b, p3);
            h.assertTrue(anchor != null && Math.abs(anchor.x - b.getX() - 1.6) < 1e-6 && Math.abs(anchor.z - b.getZ()) < 1e-6, "number anchor toward p3 " + anchor);
            // 2026-12-04 PC 모델 (크기 1.4 · 몸 상자 1.85 × 5.4): 높이 · 반폭은 설정에서
            BossKit.Size bs = BossKit.bossSize(enc.def);
            h.assertTrue(Math.abs(anchor.y - b.getY() - Math.min(bs.height() * 0.45, 3.2)) < 1e-6, "number anchor at chest height " + (anchor.y - b.getY()));
            Vec3 far1 = Bosses.textAnchor(b, p1);
            h.assertTrue(far1 != null && Math.abs(far1.z - b.getZ() - (bs.half() + 0.5)) < 1e-6, "number anchor toward p1 (body + 0.5) " + far1);
            // 떠 있는 숫자 (다른 시험이 숫자 상한을 채웠으면 없을 수 있음) 는 모두 몸 밖
            for (Display.TextDisplay num : level.getEntitiesOfClass(Display.TextDisplay.class, b.getBoundingBox().inflate(4), d -> d.entityTags().contains(DamageNumbers.TAG))) {
                h.assertTrue(BossKit.hdist(num.position(), b.position()) >= 1.0, "number outside the body " + BossKit.hdist(num.position(), b.position()));
            }
            // 필드 밖 · 환경 피해 → 막힘
            h.assertFalse(hit(out, b, 100F), "outside the field is blocked");
            h.assertFalse(b.hurtServer(level, level.damageSources().generic(), 100F), "environment damage blocked");
            h.assertTrue(Math.abs(b.getHealth() - (hp0 - 460)) < 1e-2, "nothing from outside " + b.getHealth());
            h.assertTrue(enc.parts.containsKey(p1.getUUID()) && enc.parts.containsKey(p2.getUUID()) && !enc.parts.containsKey(out.getUUID()), "participants");
            float hp1 = b.getHealth();
            h.runAfterDelay(11, () -> {
                // 0.5초 뒤 → 다시 들어감
                h.assertTrue(hit(p1, b, 100F), "p1 lands again after the iframes");
                h.assertTrue(Math.abs(b.getHealth() - (hp1 - 100)) < 1e-2, "after iframes " + b.getHealth());
                LOG.info("[boss-test] OK per-player iframes (same tick both · re-hit blocked · stronger = difference · skill separate · close x1.1 · outside blocked)");
                finish(h, level, a, hold, p1, p2, p3, out);
            });
        });
    }

    /** 쓰러뜨리면 보상 (필드 안 모두 — 가방 · 경험치) · 처치 훅 (퀘스트) · 재사용 대기 (누르면 남은 시간, 창 없음) */
    @GameTest(environment = "mmorpg:boss", maxTicks = 200)
    public void killRewardsAndCooldown(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 2, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        ServerPlayer p2 = RpgGearTests.player(h);
        Forms.HEADLESS.add(p1.getUUID());
        put(p1, a, 0, 10);
        put(p2, a, 0, -10);
        List<Object[]> killed = new ArrayList<>();
        // 훅은 서버 전체 (같이 도는 다른 시험의 처치도 옴) — 이 시험의 플레이어가 받은 처치만
        BiConsumer<String, List<ServerPlayer>> hook = (k, list) -> {
            if (list.contains(p1)) killed.add(new Object[] {k, List.copyOf(list)});
        };
        Bosses.addBossKillHook(hook);
        mmorpg.fabric.party.Parties.testParty(p1, p2); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.runAfterDelay(64, () -> {
            try {
                freeze(enc, 1000);
                BedrockMob b = enc.boss;
                near(p1, b, a, 0, 8);
                int xp0 = p1.totalExperience;
                b.setHealth(50F);
                h.assertTrue(hit(p1, b, 100F), "killing blow lands");
                h.assertTrue(Bosses.encounterAt(a) == null && "dead".equals(enc.state), "encounter over " + enc.state);
                h.assertTrue(!b.isAlive(), "boss dies");
                int em = RpgGearTests.silver(p1);
                h.assertTrue(em >= 8 && em <= 12, "silver " + em);
                h.assertTrue(RpgGearTests.bossGold(p1, KEY), "0.21.0 boss gold " + RpgGearTests.gold(p1) + " in " + java.util.Arrays.toString(mmorpg.core.Economy.bossGold(KEY)));
                int tickets = count(p1, RuneItems.ticket(1, false).getItem());
                h.assertTrue(tickets >= 1 && tickets <= 2, "rune tickets " + tickets);
                int stone = count(p1, GearItems.byId("rpg:enhance_stone"));
                h.assertTrue(stone >= 3 && stone <= 5, "enhance stones " + stone);
                int ore = count(p1, GearItems.byId("rpg:star_ore"));
                h.assertTrue(ore >= 1 && ore <= 2, "star ore " + ore);
                h.assertTrue(p1.totalExperience - xp0 == 20, "xp " + (p1.totalExperience - xp0));
                h.assertTrue(RpgGearTests.silver(p2) >= 8, "p2 in the field is rewarded too");
                h.assertTrue(killed.size() == 1 && KEY.equals(killed.get(0)[0]) && ((List<?>) killed.get(0)[1]).containsAll(List.of(p1, p2)), "kill hook (quests)");
                h.assertTrue(mmorpg.fabric.boss.BossCooldowns.leftSec(p1, a.key) > 590 && a.cooldownUntil == 0, "cooldown 10 min " + mmorpg.fabric.boss.BossCooldowns.leftSec(p1, a.key)); // 2026-12-24 재사용 대기는 사람마다
                Arena.onAltarUse.accept(p1, a);
                h.assertTrue(Forms.last(p1) == null && Bosses.encounterAt(a) == null, "no challenge during the cooldown");
                LOG.info("[boss-test] OK kill → rewards (emerald {} · ticket {} · stone {} · ore {} · xp 20) · kill hook · cooldown", em, tickets, stone, ore);
            } finally {
                Bosses.removeBossKillHook(hook);
            }
            finish(h, level, a, hold, p1, p2);
        });
    }

    /** 싸우는 사람이 필드에 없으면 10초 (resetAfter) 뒤 초기화 — 보스는 사라지고 재사용 대기 없음 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 420)
    public void emptyFieldResets(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 3, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        put(p1, a, 0, 10);
        Bosses.Enc enc = Bosses.summon(a, p1);
        long[] left = {-1};
        h.runAfterDelay(64, () -> {
            h.assertTrue("fight".equals(enc.state), "fighting");
            put(p1, a, 0, R + 5); // 필드 (+ 2.5칸) 밖으로
            left[0] = Tasks.now();
        });
        int reset = (int) Rules.get().obj("BOSS").num("resetAfter");
        h.succeedWhen(() -> {
            if (left[0] < 0 || Bosses.encounterAt(a) != null) throw h.assertionException("waiting for the reset");
            h.assertTrue(Tasks.now() - left[0] > reset, "reset after " + (Tasks.now() - left[0]) + " ticks (> " + reset + ")");
            h.assertTrue(enc.boss.isRemoved(), "boss gone");
            h.assertTrue(a.cooldownUntil == 0, "no cooldown after a reset");
            LOG.info("[boss-test] OK empty field resets after {} ticks", Tasks.now() - left[0]);
            finish(h, level, a, hold, p1);
        });
    }

    /** 짚단 감옥: 가장 먼 사람 → 1초 뒤 감옥 + 속박 → 감옥을 부수면 (바닐라 피해) 풀림 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 200)
    public void prisonCagesAndFrees(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 4, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        ServerPlayer p2 = RpgGearTests.player(h);
        put(p1, a, 0, 12);
        put(p2, a, 0, 7);
        mmorpg.fabric.party.Parties.testParty(p1, p2); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.runAfterDelay(64, () -> {
            freeze(enc, 1000);
            near(p1, enc.boss, a, 0, 12);
            near(p2, enc.boss, a, 0, 7);
            BossScarecrow.prison(enc, Tasks.now(), BossKit.fighters(enc));
            h.assertTrue(enc.cast != null && "prison".equals(enc.cast.id), "prison cast");
            h.runAfterDelay(22, () -> {
                BossScarecrow.M m = BossScarecrow.mem(enc);
                h.assertTrue(m.cage != null && m.cage.p == p1, "farthest player caged " + (m.cage == null ? null : m.cage.p));
                Entity cage = m.cage.e;
                h.assertTrue(Kit.isType(cage, BossScarecrow.CAGE) && !cage.isRemoved(), "cage entity");
                h.assertTrue(Math.abs(cage.getBbWidth() - 1.6) < 1e-3 && Math.abs(cage.getBbHeight() - 2.6) < 1e-3, "cage hit box " + cage.getBbWidth() + "x" + cage.getBbHeight());
                h.assertTrue(Status.isRooted(p1), "caged player is rooted");
                h.assertTrue(hit(p2, cage, 100F), "a friend breaks the cage (vanilla damage)");
                h.runAfterDelay(2, () -> {
                    h.assertTrue(BossScarecrow.mem(enc).cage == null, "cage gone");
                    h.assertFalse(Status.isRooted(p1), "freed");
                    LOG.info("[boss-test] OK straw cage: farthest player rooted, cage 1.6x2.6, breaking it frees");
                    finish(h, level, a, hold, p1, p2);
                });
            });
        });
    }

    /** 분신: 넷 사이로 숨음 → 가짜를 때리면 침묵 · 가짜는 흩어짐, 진짜를 때리면 분신이 사라지고 비틀거림 (받는 피해 +50%) */
    @GameTest(environment = "mmorpg:boss", maxTicks = 200)
    public void decoysSilenceAndStagger(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 5, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        put(p1, a, 3, 3);
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.runAfterDelay(64, () -> {
            freeze(enc, 1000);
            enc.boss.setHealth(enc.boss.getMaxHealth() * 0.59F);
            BossScarecrow.decoys(enc, Tasks.now());
            h.assertTrue(BossScarecrow.mem(enc).decoys != null && enc.boss.entityTags().contains("rpg_no_auto"), "hidden");
            h.runAfterDelay(14, () -> {
                BossScarecrow.Decoys dm = BossScarecrow.mem(enc).decoys;
                h.assertTrue(dm != null && dm.shown && dm.props.size() == 3 && enc.props.size() == 3, "three decoys " + (dm == null ? null : dm.props.size()));
                Vec3 real = dm.spots.get(dm.real);
                h.assertTrue(BossKit.hdist(enc.boss.position(), real) < 0.6, "real one moved to its spot");
                Entity fake = dm.props.get(0);
                put(p1, a, fake.getX() - Arena.arenaCenter(a).x + 2, fake.getZ() - Arena.arenaCenter(a).z);
                h.assertTrue(hit(p1, fake, 10F), "hitting a decoy is taken");
                h.assertTrue(Status.isSilenced(p1) && fake.isRemoved() && dm.props.size() == 2, "wrong one: silenced, decoy gone");
                float hp = enc.boss.getHealth();
                near(p1, enc.boss, a, 0, 8);
                h.assertTrue(hit(p1, enc.boss, 100F), "real one hit");
                h.assertTrue(BossScarecrow.mem(enc).decoys == null && enc.props.isEmpty(), "decoys cleared");
                h.assertTrue(enc.staggerUntil > Tasks.now() && BossScarecrow.mem(enc).staggering, "staggered");
                h.assertTrue(Math.abs(enc.boss.getHealth() - (hp - 150)) < 1e-2, "found hit +50% " + (hp - enc.boss.getHealth()));
                h.assertFalse(enc.boss.entityTags().contains("rpg_no_auto"), "visible to spirits again");
                LOG.info("[boss-test] OK decoys: wrong = silence, real = stagger (+50%)");
                finish(h, level, a, hold, p1);
            });
        });
    }

    /** 수확의 낫: 토템 금빛 원 안의 사람은 살고, 밖은 즉사 (Status.kill) */
    @GameTest(environment = "mmorpg:boss", maxTicks = 300)
    public void reapingKillsOutsideTotems(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 6, hold);
        ServerPlayer safe = RpgGearTests.player(h);
        ServerPlayer doomed = RpgGearTests.player(h);
        put(safe, a, 0, 10);
        put(doomed, a, 0, -11);
        mmorpg.fabric.party.Parties.testParty(safe, doomed); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, safe);
        h.runAfterDelay(64, () -> {
            freeze(enc, 1000);
            Vec3 t = enc.feat.totems().get(0);
            Vec3 c = Arena.arenaCenter(a);
            put(safe, a, t.x - c.x + 1.2, t.z - c.z);
            BossScarecrow.reaping(enc, Tasks.now());
            h.assertTrue("reaping".equals(enc.cast.id), "reaping cast");
            int count = (int) enc.def.obj("reaping").num("count");
            h.runAfterDelay(count + 3, () -> {
                h.assertTrue(safe.isAlive() && !safe.isDeadOrDying(), "player at a totem survives");
                h.assertTrue(doomed.isDeadOrDying() || !doomed.isAlive(), "player outside the gold circles is killed");
                LOG.info("[boss-test] OK reaping: totem circle safe, outside = instant death");
                finish(h, level, a, hold, safe, doomed);
            });
        });
    }

    /** 원거리 견제: 10칸 넘게 떨어진 사람 발밑에 원 → 1.5초 뒤 불붙은 짚단 (피해 + 불) */
    @GameTest(environment = "mmorpg:boss", maxTicks = 200)
    public void farShotLands(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 7, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        put(p1, a, 0, 19); // 2026-12-23 필드 넓히기: 먼 사람 기준 far.from 10 → 15 — 13 → 19
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.runAfterDelay(64, () -> {
            freeze(enc, 1000);
            near(p1, enc.boss, a, 0, 19);
            List<ServerPlayer> far = Bosses.farTargets(enc, BossKit.fighters(enc), p -> true);
            h.assertTrue(far.contains(p1), "far target " + far);
            float hp = p1.getHealth();
            Bosses.farThrow(enc, enc, Tasks.now(), far);
            h.assertTrue(enc.farShots.size() == 1 && enc.farTold, "shot in flight + rule told once");
            int windup = (int) enc.def.obj("far").num("windup");
            h.runAfterDelay(windup + 2, () -> {
                h.assertTrue(enc.farShots.isEmpty(), "landed");
                h.assertTrue(p1.getHealth() < hp, "hit " + hp + " → " + p1.getHealth());
                h.assertTrue(p1.getRemainingFireTicks() > 0, "burning");
                LOG.info("[boss-test] OK far shot (fire): disc → lob → hit + burn");
                finish(h, level, a, hold, p1);
            });
        });
    }

    // ------------------------------------------------------------ 2026-12-04 새 패턴 (PC 모델 · 밀밭 필드)

    /** 불붙은 밀밭: 사람이 선 밀 이랑이 바깥 끝부터 탐 (밀 → 공기 · 회백토 → 영혼 흙) · 그 사람은 피해 + 불, 싸움이 끝나면 이랑이 처음 모습으로 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 260)
    public void wheatfireBurnsRow(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 20, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        put(p1, a, 0, 12);
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.runAfterDelay(64, () -> {
            freeze(enc, 2000);
            quiet(enc);
            List<Arena.Group> rows = enc.feat.groups("row");
            h.assertTrue(rows.size() >= 8, "wheat rows " + rows.size());
            h.assertTrue(enc.feat.groups("stake").size() == 8, "stakes " + enc.feat.groups("stake").size());
            h.assertTrue(mmorpg.fabric.boss.ArenaBlocks.problems().isEmpty(), "every arena block resolves " + mmorpg.fabric.boss.ArenaBlocks.problems());
            Arena.Group row = rows.get(0);
            for (Arena.Group g : rows) if (g.cells().size() > row.cells().size()) row = g;
            Arena.Cell crop = null;
            for (Arena.Cell c : row.cells()) {
                if (!c.block().equals("minecraft:wheat")) continue;
                double dc = Math.hypot(c.x() + 0.5 - row.at().x, c.z() + 0.5 - row.at().z);
                if (crop == null || dc < Math.hypot(crop.x() + 0.5 - row.at().x, crop.z() + 0.5 - row.at().z)) crop = c;
            }
            h.assertTrue(crop != null, "row has wheat");
            BlockPos cropPos = new BlockPos(crop.x(), crop.y(), crop.z());
            h.assertTrue(level.getBlockState(cropPos).is(Blocks.WHEAT) && level.getBlockState(cropPos.below()).is(Blocks.PODZOL),
                    "wheat on podzol at the fight start " + level.getBlockState(cropPos) + " / " + level.getBlockState(cropPos.below()));
            p1.snapTo(crop.x() + 0.5, a.y, crop.z() + 0.5, 0F, 0F);
            p1.setOnGround(true);
            float hp = p1.getHealth();
            BossScarecrow.wheatfire(enc, Tasks.now(), BossKit.fighters(enc));
            h.assertTrue(enc.cast != null && "wheatfire".equals(enc.cast.id), "wheatfire cast");
            int windup = (int) enc.def.obj("wheatfire").num("windup");
            h.runAfterDelay(windup + 4, () -> {
                h.assertTrue(level.getBlockState(cropPos).isAir(), "row burnt " + level.getBlockState(cropPos));
                h.assertTrue(level.getBlockState(cropPos.below()).is(Blocks.SOUL_SOIL), "ash soil " + level.getBlockState(cropPos.below()));
                h.assertTrue(p1.getHealth() < hp, "hit " + hp + " → " + p1.getHealth());
                h.assertTrue(p1.getRemainingFireTicks() > 0, "burning");
                BossScarecrow.M m = BossScarecrow.mem(enc);
                h.assertTrue(m != null && !m.ash.isEmpty() && !m.edits.changed.isEmpty(), "ash rows remembered");
                Bosses.endEncounter(enc, "manual");
                h.assertTrue(level.getBlockState(cropPos).is(Blocks.WHEAT) && level.getBlockState(cropPos.below()).is(Blocks.PODZOL), "row restored after the fight");
                LOG.info("[boss-test] OK wheatfire: row burns from its outer end (wheat → air, podzol → soul soil), hit + burn, restored at the end");
                finish(h, level, a, hold, p1);
            });
        });
    }

    /** 굴러오는 큰 호박: 줄 위의 사람은 피해, 건초 더미 뒤의 사람은 안전 (호박이 건초에 부딪혀 깨짐) */
    @GameTest(environment = "mmorpg:boss", maxTicks = 320)
    public void pumpkinRollsAndHayStops(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 21, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        ServerPlayer p2 = RpgGearTests.player(h);
        put(p1, a, 0, 9);
        put(p2, a, 0, -9);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        Bosses.Enc enc = Bosses.summon(a, p1);
        int windup = (int) Rules.get().obj("BOSSES").obj("scarecrow_king").obj("pumpkin").num("windup");
        h.runAfterDelay(64, () -> {
            freeze(enc, 2000);
            quiet(enc);
            near(p1, enc.boss, a, 0, 9);
            near(p2, enc.boss, a, 0, -9);
            // p2 앞 (보스와 사이) 건초 더미 5칸 · 높이 2
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = 0; dy <= 1; dy++) {
                    level.setBlock(BlockPos.containing(enc.boss.getX() + dx, a.y + dy, enc.boss.getZ() - 5), Blocks.HAY_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            float hp1 = p1.getHealth();
            BossScarecrow.pumpkin(enc, Tasks.now(), List.of(p1));
            h.assertTrue(enc.cast != null && "pumpkin".equals(enc.cast.id), "pumpkin cast");
            h.runAfterDelay(windup + 18, () -> {
                h.assertTrue(p1.getHealth() < hp1, "pumpkin hit p1 " + hp1 + " → " + p1.getHealth());
                // 2026-12-23 필드 넓히기 (16 → 24): 필드 끝까지 굴러가는 시간이 늘어남 (약 31 → 47틱) — 20 → 34틱 더 기다림
                h.runAfterDelay(34, () -> {
                    BossScarecrow.M m = BossScarecrow.mem(enc);
                    h.assertTrue(m.rollers.isEmpty(), "first pumpkin broke at the edge");
                    freeze(enc, 2000);
                    near(p2, enc.boss, a, 0, -9);
                    float hp2 = p2.getHealth();
                    BossScarecrow.pumpkin(enc, Tasks.now(), List.of(p2));
                    h.runAfterDelay(windup + 30, () -> {
                        h.assertTrue(p2.getHealth() >= hp2, "hay wall saved p2 " + hp2 + " → " + p2.getHealth());
                        h.assertTrue(BossScarecrow.mem(enc).rollers.isEmpty(), "second pumpkin broke on the hay");
                        LOG.info("[boss-test] OK great pumpkin: hits on its line, breaks on a hay wall (player behind safe)");
                        finish(h, level, a, hold, p1, p2);
                    });
                });
            });
        });
    }

    /** 허수아비 군대: 말뚝 셋이 살아나 (블록이 빔) 가운데로 → 하나를 부수면 사라짐, 가운데에 닿으면 짚 폭발 (모두 피해), 끝나면 말뚝이 처음 모습으로 */
    @GameTest(environment = "mmorpg:boss", maxTicks = 260)
    public void armyMarchesAndBursts(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 22, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        put(p1, a, 3, 3);
        Bosses.Enc enc = Bosses.summon(a, p1);
        int windup = (int) Rules.get().obj("BOSSES").obj("scarecrow_king").obj("army").num("windup");
        h.runAfterDelay(64, () -> {
            freeze(enc, 3000);
            quiet(enc);
            BossScarecrow.army(enc, Tasks.now());
            h.assertTrue(enc.cast != null && "army".equals(enc.cast.id), "army cast");
            h.runAfterDelay(windup + 2, () -> {
                freeze(enc, 3000);
                BossScarecrow.M m = BossScarecrow.mem(enc);
                h.assertTrue(m.soldiers.size() == 3 && m.stakesGone.size() == 3, "three soldiers " + m.soldiers.size() + " stakes gone " + m.stakesGone);
                Arena.Group g = enc.feat.groups("stake").get(m.soldiers.get(0).stake());
                for (Arena.Cell c : g.cells()) h.assertTrue(level.getBlockState(new BlockPos(c.x(), c.y(), c.z())).isAir(), "stake cleared at " + c);
                Entity s0 = m.soldiers.get(0).e();
                h.assertTrue(Kit.isType(s0, BossScarecrow.SOLDIER), "soldier entity");
                hit(p1, s0, 500F);
                h.runAfterDelay(3, () -> {
                    h.assertTrue(s0.isRemoved() && m.soldiers.size() == 2, "broken soldier gone " + m.soldiers.size());
                    Entity s1 = m.soldiers.get(0).e();
                    s1.snapTo(enc.center.x + 1.5, a.y, enc.center.z, 0F, 0F);
                    p1.setInvulnerableTime(0);
                    float hp = p1.getHealth();
                    h.runAfterDelay(3, () -> {
                        h.assertTrue(m.soldiers.size() == 1 && s1.isRemoved(), "soldier at the king burst " + m.soldiers.size());
                        h.assertTrue(p1.getHealth() < hp, "straw burst hits everyone " + hp + " → " + p1.getHealth());
                        Bosses.endEncounter(enc, "manual");
                        for (Arena.Cell c : g.cells()) {
                            h.assertTrue(!level.getBlockState(new BlockPos(c.x(), c.y(), c.z())).isAir(), "stake restored at " + c);
                        }
                        LOG.info("[boss-test] OK scarecrow army: stakes come alive, a broken soldier vanishes, one at the king bursts, stakes restored");
                        finish(h, level, a, hold, p1);
                    });
                });
            });
        });
    }

    /** 플레이어 둘레 (5칸) 에 떠 있는 글자 (피해 숫자 · 눈앞 글자) */
    private static List<String> textsNear(ServerLevel level, ServerPlayer sp) {
        List<String> out = new ArrayList<>();
        for (Display.TextDisplay td : level.getEntitiesOfClass(Display.TextDisplay.class, sp.getBoundingBox().inflate(5), d -> d.entityTags().contains(DamageNumbers.TAG))) {
            out.add(td.getText().getString());
        }
        return out;
    }

    /** 한글이 든 글자가 있는지 (상태 이름 "속박!" · "침묵!" 은 뺌 — 상태 표시라 늘 보임, 0.34.0 보스가 건 속박도 패턴 이름 대신 "속박") */
    private static boolean hangul(List<String> texts) {
        for (String t : texts) {
            String plain = t.replaceAll("§.", "");
            if (plain.equals("속박!") || plain.equals("침묵!")) continue;
            if (plain.codePoints().anyMatch(c -> c >= 0xAC00 && c <= 0xD7A3)) return true;
        }
        return false;
    }

    /**
     * 0.34.0 패턴 안내 숨김 (설정 BOSS_HINTS — 사용자 "패턴을 알려주는 채팅이나 타이틀을 없애고 카운트만 텍스트로"): 다섯 종류 모두 꺼짐,
     * hint* 는 보내지 않고 (숨긴 수가 늘어남), 원거리 견제 · 짚단 감옥을 겪어도 눈앞에 안내 글자가 뜨지 않음 — 감옥 카운트는 숫자만, 속박 글자는 "짚단 감옥!" 대신 "속박!"
     */
    @GameTest(environment = "mmorpg:boss", maxTicks = 200)
    public void patternHintsHidden(GameTestHelper h) {
        for (String k : List.of("chat", "title", "face", "notes", "marks")) h.assertFalse(BossKit.hints(k), "BOSS_HINTS." + k + " is off");
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 8, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        put(p1, a, 0, 19); // 2026-12-23 필드 넓히기: 먼 사람 기준 far.from 10 → 15 — 12 → 19
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.runAfterDelay(64, () -> {
            freeze(enc, 1000);
            near(p1, enc.boss, a, 0, 19);
            int hidden0 = BossKit.hiddenHints;
            BossKit.hintFace(p1, "§6§l시험 안내", Opt.of("dist", 2.2, "up", 0.3));
            BossKit.hintFaceAll(enc, "§6§l시험 안내", Opt.of("dist", 2.4, "up", 0.45), List.of(p1));
            BossKit.hintSay(enc, "§6[보스] 시험 안내");
            BossKit.hintTitle(enc, "§6§l시험", "§f안내");
            BossKit.hintNotify(p1, "§6시험 안내", 20);
            h.assertTrue(BossKit.hiddenHints - hidden0 >= 5, "five hints held back " + (BossKit.hiddenHints - hidden0));
            h.assertFalse(hangul(textsNear(level, p1)), "no hint text in front of the player " + textsNear(level, p1));
            // 원거리 견제: 안내 채팅 · 눈앞 글자 ("불붙은 짚단! 발밑 원 밖으로") 없이 날아옴 (한 번 알렸다는 표시는 그대로)
            List<ServerPlayer> far = Bosses.farTargets(enc, BossKit.fighters(enc), p -> true);
            h.assertTrue(far.contains(p1), "far target " + far);
            Bosses.farThrow(enc, enc, Tasks.now(), far);
            h.assertTrue(enc.farShots.size() == 1 && enc.farTold, "shot in flight, far rule marked told");
            h.assertFalse(hangul(textsNear(level, p1)), "far shot: no hint text " + textsNear(level, p1));
            // 짚단 감옥: "노립니다!" · 갇힘 채팅 없이, 갇힌 사람에게 숫자만 (3 2 1)
            BossScarecrow.prison(enc, Tasks.now(), BossKit.fighters(enc));
            h.assertFalse(hangul(textsNear(level, p1)), "prison aim: no hint text " + textsNear(level, p1));
            h.runAfterDelay(22, () -> {
                BossScarecrow.M m = BossScarecrow.mem(enc);
                h.assertTrue(m.cage != null && m.cage.p == p1 && Status.isRooted(p1), "caged as before (the pattern still works)");
                h.assertFalse(hangul(textsNear(level, p1)), "caged: numbers only " + textsNear(level, p1));
                LOG.info("[boss-test] OK pattern hints hidden (BOSS_HINTS all off): hint* held back, far shot · prison show no text, counts are numbers");
                finish(h, level, a, hold, p1);
            });
        });
    }

    /**
     * 2026-12-03 도전한 파티만 (사용자 "도전한 파티만") · 기여도 (회복 · 보호막 · 버프 · 탱 → 피해 같은 값) · 덤 (1등 · 몫): 파티 밖 사람은 필드 안이어도 피해가 막히고
     * 보스가 노리지 않고 보상이 없음. 회복 = 오른 양 + 넘친 양 × 0.5, 보호막 = 줄 때 절반 + 흡수할 때 절반, 남이 건 Guards = 버프, 내 Guards = 탱
     */
    @GameTest(environment = "mmorpg:boss", maxTicks = 220)
    public void partyOnlyAndContribution(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 9, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        ServerPlayer p2 = RpgGearTests.player(h);
        ServerPlayer out = RpgGearTests.player(h);
        Forms.HEADLESS.add(p1.getUUID());
        put(p1, a, 0, 10);
        put(p2, a, 0, -10);
        put(out, a, 10, 0);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.runAfterDelay(64, () -> {
            h.assertTrue("fight".equals(enc.state), "fight " + enc.state);
            freeze(enc, 1000);
            BedrockMob b = enc.boss;
            near(p1, b, a, 0, 8);
            h.assertTrue(enc.allowed != null && enc.allowed.contains(p1.getUUID()) && enc.allowed.contains(p2.getUUID()) && !enc.allowed.contains(out.getUUID()),
                    "allowed = the challenging party");
            List<ServerPlayer> f = BossKit.fighters(enc);
            h.assertTrue(f.contains(p1) && f.contains(p2) && !f.contains(out), "boss targets the party only " + f.size());
            float hp0 = b.getHealth();
            h.assertFalse(hit(out, b, 100F), "outsider blocked");
            h.assertTrue(b.getHealth() == hp0, "outsider took nothing");
            h.assertTrue(hit(p1, b, 1000F), "p1 lands");
            // 회복 (p2 → p1): 빠진 만큼 + 넘친 만큼 × overheal 0.5
            p1.setHealth(p1.getMaxHealth() * 0.5F);
            double missing = p1.getMaxHealth() - p1.getHealth();
            int prev = Tasks.actor(p2.getId());
            double got;
            try {
                got = mmorpg.fabric.RpgHealth.healBy(p1, missing + 10);
            } finally {
                Tasks.actor(prev);
            }
            Bosses.Part c2 = enc.parts.get(p2.getUUID());
            double want = mmorpg.fabric.party.Contrib.hpToDamage(p2.getUUID(), p2, p1, got + 10 * 0.5);
            h.assertTrue(c2 != null && want > 0 && Math.abs(c2.heal - want) <= 1e-6 * Math.max(1, want), "heal credit " + (c2 == null ? -1 : c2.heal) + " want " + want);
            // 보호막 (p2 → p1): 줄 때 절반 · 흡수할 때 절반
            prev = Tasks.actor(p2.getId());
            double added;
            try {
                added = mmorpg.fabric.RpgHealth.addShield(p1, 20, 200, 1000);
            } finally {
                Tasks.actor(prev);
            }
            double sh0 = c2.shield;
            double wantGrant = mmorpg.fabric.party.Contrib.hpToDamage(p2.getUUID(), p2, p1, added * 0.5);
            h.assertTrue(added > 0 && Math.abs(sh0 - wantGrant) <= 1e-6 * Math.max(1, wantGrant), "shield grant credit " + sh0 + " want " + wantGrant);
            p1.setInvulnerableTime(0);
            double shBefore = mmorpg.fabric.RpgHealth.shieldOf(p1);
            p1.hurtServer(level, level.damageSources().generic(), 8F);
            double absorbed = shBefore - mmorpg.fabric.RpgHealth.shieldOf(p1);
            h.assertTrue(absorbed > 0 && c2.shield > sh0, "shield absorb credit " + absorbed + " → " + c2.shield);
            // 막아 준 피해: p2 가 건 Guards → p2 버프, p1 이 스스로 건 Guards → p1 탱
            mmorpg.fabric.RpgHealth.clearShield(p1);
            prev = Tasks.actor(p2.getId());
            try {
                mmorpg.fabric.skill.Guards.set(p1, 100, 0.4, null, null);
            } finally {
                Tasks.actor(prev);
            }
            p1.setInvulnerableTime(0);
            p1.hurtServer(level, level.damageSources().generic(), 10F);
            h.assertTrue(c2.buff > 0, "guard from p2 → p2 buff " + c2.buff);
            mmorpg.fabric.skill.Guards.clear(p1.getUUID());
            mmorpg.fabric.skill.Guards.set(p1, 100, 0.5, null, null);
            p1.setInvulnerableTime(0);
            p1.hurtServer(level, level.damageSources().generic(), 14F); // 앞 피해 (10) 보다 세게 — 같은 틱의 같은 세기는 막힘
            Bosses.Part c1 = enc.parts.get(p1.getUUID());
            h.assertTrue(c1 != null && c1.tank > 0, "own guard → p1 tank " + (c1 == null ? -1 : c1.tank));
            mmorpg.fabric.skill.Guards.clear(p1.getUUID());
            int outSilver = RpgGearTests.silver(out);
            b.setHealth(50F);
            h.runAfterDelay(11, () -> {
                h.assertTrue(hit(p1, b, 100F), "killing blow");
                h.assertTrue("dead".equals(enc.state), "down " + enc.state);
                Bosses.Part k1 = enc.parts.get(p1.getUUID());
                Bosses.Part k2 = enc.parts.get(p2.getUUID());
                h.assertTrue(k1.mvp && !k2.mvp && k1.bonusSilver > 0 && k1.bonusSilver > k2.bonusSilver, "mvp p1 " + k1.bonusSilver + " · p2 " + k2.bonusSilver);
                h.assertTrue(RpgGearTests.silver(p2) >= 8, "p2 (party, in the field) rewarded");
                h.assertTrue(RpgGearTests.silver(out) == outSilver, "outsider not rewarded");
                List<String> board = Bosses.contribBoard(enc);
                h.assertTrue(board.size() == 3 && board.get(0).contains("[기여도 순위]") && board.get(1).contains("♛") && board.get(2).contains("회복")
                        && board.get(2).contains("보호") && board.get(2).contains("버프"), "board " + board);
                LOG.info("[boss-test] OK party only (outsider blocked · not targeted · no reward) · contribution heal {} shield {} buff {} tank {} · mvp bonus {}",
                        Math.round(k2.heal), Math.round(k2.shield), Math.round(k2.buff), Math.round(k1.tank), k1.bonusSilver);
                finish(h, level, a, hold, p1, p2, out);
            });
        });
    }
}
