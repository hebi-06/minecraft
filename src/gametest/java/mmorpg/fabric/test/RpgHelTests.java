package mmorpg.fabric.test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import mmorpg.core.Armor;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.core.Stats;
import mmorpg.core.Weapon;
import mmorpg.core.Weapons;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgData;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.RpgItems;
import mmorpg.fabric.RpgPlayers;
import mmorpg.fabric.RpgStats;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.BossHel;
import mmorpg.fabric.boss.BossKit;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.gear.ArmorSystem;
import mmorpg.fabric.gear.GearItems;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.mob.MobData;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 0.35.0 게임 시험 (서버) — 헬 (BossHel, Lv.58): 등장 (제단 앞 안개에서 — 무적 · 체력 530,000 (2026-12-23 — 규칙 BOSSES.hel.hp) · 헬헤임의 문까지 막대), 움직임 (떠서 느리게 다가옴 · 붙으면 물러남),
 * 죽음의 손톱 (선딜레이 동안은 안 맞음 → 앞 부채꼴만), 망자의 손 (발밑 원 — 비키면 무사), 삶과 죽음의 경계 (검은 오른손 쪽 반쪽만), 굘 강의 물결 (띠 위를 물결이 쓸고 지나감 —
 * 앞에 선 사람부터), 헬의 시선 (가장 먼 사람을 따라가다 멈춤 → 멈춘 뒤 비키면 무사 · 줄 위 다른 사람은 맞음), 안개 걸음 (안 보임 · 무적 → 등 뒤 → 손톱),
 * 각성 (체력 절반 → 무적 울부짖음 → 선딜레이 ×0.85 · 재사용 ×0.8 · rpg:phase 1 · 걀라르 다리 예약), 걀라르 다리 (다리 위는 무사 · 밖은 피해),
 * 제한 시간 (막대 붉게 → 헬헤임의 문 즉사), 58렙 탱커 두 방 (0.36.0 기준 세팅 — 공허 갑옷 · 55렙 초월 무기: 방패 · 전투 망치는 첫 방을 버티고 둘째에 쓰러짐, 칼은 한 방 — 웅크려 막아도 막기 없음),
 * 처치 (보상 · 보스 재료 · 재사용 30분 · 막대 치움). 필드는 신전 없이 하늘 (y 150) 의 돌 바닥 + 제단. 시험마다 멀리 (x -60_000 - 112 × 번호, z 68_000).
 * 통과하면 [hel-test] OK 줄. 한 방 1,300 (0.36.0 — 0.35.0 은 1,200) 을 재려고 싸우는 사람은 체력 스탯 3000 (최대 체력 3,000 남짓).
 */
public final class RpgHelTests {
    private static final String KEY = "hel";
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-hel-test");
    private static final int R = 24;
    private static final long FAR = Long.MAX_VALUE / 4;
    /** 소환 (60틱) + 등장 (ARRIVE 틱) 이 끝나는 때 */
    private static final int ARRIVED = 60 + BossHel.ARRIVE + 4;
    private static final double SOUTH = Math.PI / 2;
    private static final int VIT = 3000;
    /** 0.36.0 기준 세팅의 갑옷 레벨 (예전 공허의 갑옷 50렙 — 2026-12-04 부터 그것이 바뀌는 섬 갑옷) */
    private static final int ARMOR_LEVEL = 50;
    /**
     * 2026-12-04 기준 세팅의 갑옷 등급: 일반 (50렙 섬 갑옷 일반 = 방어력 200 → 받는 피해 −80% — 예전 공허 갑옷 (방어 점수 상한 20 = −80%) 과 같음, 체력 갑옷 주옵션 +37.5 ≈ 예전 체력
     * +40). 초월은 방어력 +20% (−83%) · 생명 +67.5 · 「재생」 — CI 47310848191: 초월 생명 한 벌 방패는 둘째 손톱을 체력 55 남기고 버팀 (보스는 그대로 — 보고함)
     */
    private static final String ARMOR_GRADE = "common";
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static Arena.Altar field(ServerLevel level, int slot, String[] hold) {
        return RpgNidhoggTests.field(level, KEY, new BlockPos(-60_000 - slot * 112, 150, 68_000), R, hold);
    }

    /** 체력 스탯을 크게 (한 방 1,300 도 버팀 — 받은 피해를 잼) · 가득 채움 */
    private static ServerPlayer fighter(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        RpgPlayers.setStat(sp, "vit", VIT);
        sp.setHealth(sp.getMaxHealth());
        return sp;
    }

    /** 스스로 패턴 · 안개 걸음 · 걀라르 다리 · 원거리 견제를 고르지 않게 (pause = 틀 — 움직이지도 않음) */
    private static void freeze(Bosses.Enc enc, boolean pause) {
        BossHel.M m = BossHel.mem(enc);
        m.next.replaceAll((k, v) -> FAR);
        for (String id : BossHel.PATTERNS) m.next.put(id, FAR);
        m.nextAttack = FAR;
        m.blinkAt = FAR;
        m.bridgeAt = FAR;
        enc.farAt = FAR;
        if (pause) Bosses.cast(enc, "pause", 100000);
    }

    /** 틀을 비우고 패턴을 바로 부름 */
    private static void unpause(Bosses.Enc enc) {
        enc.cast = null;
    }

    private static void fresh(ServerPlayer sp) {
        RpgMonsterTests.fresh(sp);
    }

    private static void near(GameTestHelper h, double got, double want, double eps, String what) {
        RpgMonsterTests.near(h, got, want, eps, what);
    }

    /** 보스 쪽에서 오는 공격 (난이도 배율) */
    private static double scaled(GameTestHelper h, double a) {
        return RpgMonsterTests.scaled(h, a);
    }

    private static Obj def() {
        return Arena.BOSSES.obj(KEY);
    }

    /** 체력을 채우고 무적 시간 없이 · 그 자리에 (밀려난 것도 되돌림) */
    private static float ready(ServerPlayer sp, Arena.Altar a, double dx, double dz) {
        RpgNidhoggTests.put(sp, a, dx, dz);
        sp.setDeltaMovement(Vec3.ZERO);
        sp.setHealth(sp.getMaxHealth());
        fresh(sp);
        return sp.getHealth();
    }

    /**
     * 58렙 한 사람 (헬의 대상 레벨): 손에 무기 · 섬 갑옷 4부위 (예전 종류 armor 의 50렙이 바뀌는 것 — 등급 ARMOR_GRADE). 58렙까지 받은 스탯 포인트는 무기 요구 스탯을 채우고 남은 것을
     * dump 에 몰아줌
     */
    private static ServerPlayer level58(GameTestHelper h, String weapon, String armor, String dump) {
        return level58(h, weapon, armor, dump, null);
    }

    /** need = 먼저 찍을 스탯 (null 이면 무기의 요구 스탯 — 나머지는 dump 에) */
    private static ServerPlayer level58(GameTestHelper h, String weapon, String armor, String dump, Map<String, Integer> first) {
        ServerPlayer sp = RpgGearTests.player(h);
        sp.setExperienceLevels(58);
        RpgPlayers.checkLevelUp(sp);
        int points = RpgData.of(sp).point();
        ItemStack held = new ItemStack(RpgItems.byId(weapon));
        Weapon w = RpgCombat.weaponOf(held);
        Map<String, Integer> need = new HashMap<>();
        if (first != null) need.putAll(first);
        else for (Weapons.Req q : w.reqs()) need.merge(q.stat(), (int) Math.ceil(q.value()), Math::max);
        // 2026-12-04 갑옷 개편: 예전 공허의 갑옷 (종류 armor) 의 컨셉 (힘 → 공격력 · 체력 → 생명 · 체력+힘 → 수호) 인 50렙 섬 갑옷 한 벌 (ARMOR_GRADE — 요구는 레벨만).
        // 2026-12-10 세트마다 등급이 정해졌지만 이 기준 세팅은 수치를 그대로 두려고 그 컨셉의 무스펠 섬 (50렙) 아이템을 ARMOR_GRADE 로 직접 만듦 (보스 수치 기준 — 등급 배율 · 방어 200)
        List<ItemStack> worn = new ArrayList<>();
        mmorpg.core.ArmorGear.Island gearIsle = mmorpg.core.ArmorGear.islandAtMost(ARMOR_LEVEL);
        for (String piece : mmorpg.core.ArmorGear.PIECES) {
            worn.add(mmorpg.fabric.gear.ArmorData.create(mmorpg.core.ArmorGear.def(gearIsle.key(), mmorpg.core.ArmorGear.legacyConcept(armor), piece), ARMOR_GRADE, List.of(), 0));
        }
        int used = 0;
        for (Map.Entry<String, Integer> e : need.entrySet()) {
            if (e.getKey().equals(dump)) continue;
            RpgPlayers.setStat(sp, e.getKey(), e.getValue());
            used += e.getValue();
        }
        RpgPlayers.setStat(sp, dump, Math.max(need.getOrDefault(dump, 0), points - used));
        sp.setItemInHand(InteractionHand.MAIN_HAND, held);
        for (int i = 0; i < 4; i++) sp.setItemSlot(SLOTS[i], worn.get(i));
        ArmorSystem.armorTick(sp);
        RpgHealth.refreshMax(sp, false);
        sp.setHealth(sp.getMaxHealth());
        return sp;
    }

    // ------------------------------------------------------------ 시험

    /** 등장: 소환 → 제단 앞 안개에서 솟아오름 (무적 · 틀 arrive) · 체력 1,400,000 · 엔진 평타 없음 · 헬헤임의 문까지 막대 (10분) · 보스 막대 이름 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 300)
    public void helArrives(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 0, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        RpgNidhoggTests.tough(p1, 4);
        RpgNidhoggTests.put(p1, a, 0, 10);
        h.assertTrue(Bosses.module(KEY) instanceof BossHel, "hel module registered");
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.assertTrue(enc != null, "summoned");
        Vec3 c = Arena.arenaCenter(a);
        h.runAfterDelay(63, () -> {
            h.assertTrue("fight".equals(enc.state) && enc.boss != null, "fight " + enc.state);
            BedrockMob b = enc.boss;
            // 2026-12-24 파티 수 체력 (BOSS_PARTY — 헬은 6명 기준, 혼자면 1/6)
            float hp = (float) (def().num("hp") * Bosses.partyMult(def(), KEY, 1));
            h.assertTrue(def().num("hp") == 530000 && Math.abs(b.getMaxHealth() - hp) < 1 && Math.abs(b.getHealth() - hp) < 1,
                    "hp " + b.getHealth() + " / " + b.getMaxHealth() + " (rules × party " + hp + ")");
            h.assertTrue(enc.cast != null && "arrive".equals(enc.cast.id) && enc.immune, "rises from the mist (immune)");
            // 제단 앞 (부른 사람 쪽으로 ALTAR_OFF 칸 — 가운데 제단 블록에 묻히지 않게)
            Vec3 front = new Vec3(c.x, c.y, c.z + BossHel.ALTAR_OFF);
            h.assertTrue(BossKit.hdist(b.position(), front) < 1e-6 && Math.abs(b.getY() - c.y) < 1e-6, "in front of the altar " + b.position());
            h.assertTrue(enc.meleeAt == Long.MAX_VALUE, "engine melee off");
            long left = BossHel.timeLeft(enc, Tasks.now());
            h.assertTrue(left > 12000 - 10 && left <= 12000, "10 minute limit " + left);
            h.assertTrue(BossHel.timerOf(enc) != null, "gate timer bar");
            String label = BossKit.bossLabel(58, "헬헤임의 주인", "헬");
            h.assertTrue(label.equals(MobData.get("rpg:boss_hel").bossName()), "boss bar name " + MobData.get("rpg:boss_hel").bossName());
        });
        h.runAfterDelay(ARRIVED + 2, () -> {
            h.assertTrue(!enc.immune, "hittable after arriving");
            ServerBossEvent bar = BossHel.timerOf(enc);
            h.assertTrue(bar.getPlayers().contains(p1), "timer bar shown to the fighter");
            // 2026-12-22 보스 체력바 아래 줄 (모래시계 · 남은 시간 — 클로드 디자인 「보스 몹 PC」)
            h.assertTrue(enc.boss.barTime() > 0 && !enc.boss.barUrgent() && bar.getName().getString().contains(mmorpg.core.BossBarView.clock(enc.boss.barTime())),
                    "timer " + bar.getName().getString() + " / " + enc.boss.barTime());
            LOG.info("[hel-test] OK summon (hp {}) rises in front of the altar (immune) → fight, gate timer bar 10:00", (long) def().num("hp"));
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    /** 움직임: 떠서 느리게 다가옴 (틱마다 glide 칸 · rpg:gait) → 너무 붙으면 조금 물러남 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 400)
    public void helGlidesSlowly(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 1, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        RpgNidhoggTests.tough(p1, 4);
        RpgNidhoggTests.put(p1, a, 0, 14);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj D = def().obj("drive");
        double[] d0 = new double[1];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, false);
            BossHel.setBody(enc, c.x, c.z, SOUTH);
            RpgNidhoggTests.put(p1, a, 0, 14);
            d0[0] = BossKit.hdist(enc.boss.position(), p1.position());
        });
        h.runAfterDelay(ARRIVED + 40, () -> {
            double d = BossKit.hdist(enc.boss.position(), p1.position());
            double moved = d0[0] - d;
            double most = D.num("glide") * 41;
            h.assertTrue(moved > most * 0.6 && moved <= most + 1e-6, String.format(Locale.ROOT, "glides slowly toward the player %.2f → %.2f (at most %.2f)", d0[0], d, most));
            h.assertTrue(enc.boss.prop("rpg:gait") > 0.5, "gait " + enc.boss.prop("rpg:gait"));
            Vec3 b = enc.boss.position();
            p1.snapTo(b.x, a.y, b.z + 2.0, 0F, 0F);
        });
        h.runAfterDelay(ARRIVED + 72, () -> {
            double d = BossKit.hdist(enc.boss.position(), p1.position());
            h.assertTrue(d > 2.5, "backs off when crowded " + d);
            LOG.info("[hel-test] OK glides {} blocks per tick toward the far player → backs off when crowded ({})", D.num("glide"), String.format(Locale.ROOT, "%.2f", d));
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    /** 죽음의 손톱: 선딜레이 (40틱) 동안은 안 맞음 → 앞 부채꼴만 1,300 (뒤는 무사) */
    @GameTest(environment = "mmorpg:hel", maxTicks = 400)
    public void helClawFan(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 2, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 4);
        RpgNidhoggTests.put(p2, a, 0, -5);
        mmorpg.fabric.party.Parties.testParty(p1, p2); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = def().obj("claw");
        int wu = (int) d.num("windup");
        float[] hp = new float[2];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x, c.z, SOUTH);
            hp[0] = ready(p1, a, 0, 4);
            hp[1] = ready(p2, a, 0, -5);
            unpause(enc);
            h.assertTrue(BossHel.claw(enc, Tasks.now(), BossKit.fighters(enc)), "claw starts");
            h.assertTrue(BossHel.windup(enc, d.num("windup")) == wu, "windup " + wu);
        });
        h.runAfterDelay(ARRIVED + wu - 1, () -> h.assertTrue(p1.getHealth() == hp[0], "not hit during the windup"));
        h.runAfterDelay(ARRIVED + wu + 1, () -> {
            near(h, hp[0] - p1.getHealth(), scaled(h, d.num("damage")), 1e-3, "claw hits the fan");
            h.assertTrue(p2.getHealth() == hp[1], "behind Hel is safe");
            LOG.info("[hel-test] OK death claw: windup {} ticks safe → fan {} (behind safe)", wu, d.num("damage"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
        });
    }

    /** 망자의 손: 싸우는 사람 모두의 발밑에 원 → 원을 벗어난 사람은 무사, 남은 사람은 1,300 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 400)
    public void helDeadHands(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 3, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        RpgNidhoggTests.put(p1, a, 3, 3);
        RpgNidhoggTests.put(p2, a, -4, 6);
        mmorpg.fabric.party.Parties.testParty(p1, p2); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = def().obj("hands");
        int wu = (int) d.num("windup");
        float[] hp = new float[2];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x, c.z - 6, SOUTH);
            hp[0] = ready(p1, a, 3, 3);
            hp[1] = ready(p2, a, -4, 6);
            unpause(enc);
            h.assertTrue(BossHel.hands(enc, Tasks.now(), BossKit.fighters(enc)), "dead hands start");
        });
        // p2 는 원 밖으로 (6칸)
        h.runAfterDelay(ARRIVED + wu - 12, () -> RpgNidhoggTests.put(p2, a, -4, 12));
        h.runAfterDelay(ARRIVED + wu + 1, () -> {
            near(h, hp[0] - p1.getHealth(), scaled(h, d.num("damage")), 1e-3, "the hand rises under the one who stayed");
            h.assertTrue(p2.getHealth() == hp[1], "stepped out of the circle: safe");
            LOG.info("[hel-test] OK dead hands: a circle under everyone → stayed {} · stepped out safe", d.num("damage"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
        });
    }

    /** 삶과 죽음의 경계: 가운데를 가르는 선 → 검은 오른손이 가리키는 반쪽 (+z) 만 1,300, 반대쪽은 무사 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 400)
    public void helDivideHalf(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 4, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        RpgNidhoggTests.put(p1, a, 2, 6);
        RpgNidhoggTests.put(p2, a, -2, -6);
        mmorpg.fabric.party.Parties.testParty(p1, p2); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = def().obj("divide");
        int wu = (int) d.num("windup");
        float[] hp = new float[2];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x + 3, c.z, SOUTH);
            hp[0] = ready(p1, a, 2, 6);
            hp[1] = ready(p2, a, -2, -6);
            unpause(enc);
            h.assertTrue(BossHel.divideAt(enc, SOUTH), "divide starts (+z half)");
            BossHel.M m = BossHel.mem(enc);
            // 몸의 오른쪽 (검은 손) 이 죽음 쪽을 봄
            Vec3 right = BossHel.rightOf(m.body.want);
            h.assertTrue(right.z > 0.99, "the dark right hand points at the deadly half " + right);
            h.assertTrue(BossHel.deathSide(enc, p1.position()) && !BossHel.deathSide(enc, p2.position()), "sides");
        });
        h.runAfterDelay(ARRIVED + wu - 1, () -> h.assertTrue(p1.getHealth() == hp[0], "not hit before the line closes"));
        h.runAfterDelay(ARRIVED + wu + 1, () -> {
            near(h, hp[0] - p1.getHealth(), scaled(h, d.num("damage")), 1e-3, "the deadly half is struck");
            h.assertTrue(p2.getHealth() == hp[1], "the pale half is safe");
            LOG.info("[hel-test] OK life and death: the dark hand's half {} · the pale half safe", d.num("damage"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
        });
    }

    /** 굘 강의 물결: 가로지르는 띠 (폭 7) → 물결이 띠를 따라 흘러 앞에 선 사람부터 1,300 (한 번씩) · 띠 밖은 무사 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 400)
    public void helRiverFlows(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 5, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        ServerPlayer p3 = fighter(h);
        RpgNidhoggTests.put(p1, a, 5, 1);
        RpgNidhoggTests.put(p2, a, 0, 6);
        RpgNidhoggTests.put(p3, a, -8, -2);
        mmorpg.fabric.party.Parties.testParty(p1, p2, p3); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = def().obj("river");
        int wu = (int) d.num("windup");
        int flow = (int) d.num("flow");
        float[] hp = new float[3];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x, c.z - 10, SOUTH);
            hp[0] = ready(p1, a, 5, 1);
            hp[1] = ready(p2, a, 0, 6);
            hp[2] = ready(p3, a, -8, -2);
            unpause(enc);
            h.assertTrue(BossHel.riverAt(enc, 0, 0, 1), "river starts (band along +x, flowing +x)");
        });
        // 물결은 -x 끝에서 +x 로: x = -8 이 먼저, x = 5 는 나중
        h.runAfterDelay(ARRIVED + wu + 7, () -> {
            near(h, hp[2] - p3.getHealth(), scaled(h, d.num("damage")), 1e-3, "the wave reaches x -8 first");
            h.assertTrue(p1.getHealth() == hp[0], "not yet at x 5");
        });
        h.runAfterDelay(ARRIVED + wu + flow + 2, () -> {
            near(h, hp[0] - p1.getHealth(), scaled(h, d.num("damage")), 1e-3, "then x 5 (once)");
            near(h, hp[2] - p3.getHealth(), scaled(h, d.num("damage")), 1e-3, "x -8 only once");
            h.assertTrue(p2.getHealth() == hp[1], "outside the band is safe");
            LOG.info("[hel-test] OK river of Gjoll: the wave sweeps along the band (front first, once each) · outside safe");
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2, p3);
        });
    }

    /** 헬의 시선: 가장 먼 사람을 따라가다 멈춤 (windup - lock) → 멈춘 뒤 비킨 그 사람은 무사 · 줄 위에 남은 다른 사람은 1,300 · 줄 밖은 무사 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 400)
    public void helGazeLocks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 6, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        ServerPlayer p3 = fighter(h);
        RpgNidhoggTests.put(p1, a, 3, 2);
        RpgNidhoggTests.put(p2, a, 0, 14);
        RpgNidhoggTests.put(p3, a, 0, 9);
        mmorpg.fabric.party.Parties.testParty(p1, p2, p3); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = def().obj("gaze");
        int wu = (int) d.num("windup");
        int lock = (int) d.num("lock");
        float[] hp = new float[3];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x, c.z, SOUTH);
            hp[0] = ready(p1, a, 3, 2);
            hp[1] = ready(p2, a, 0, 14);
            hp[2] = ready(p3, a, 0, 9);
            unpause(enc);
            h.assertTrue(BossHel.gaze(enc, Tasks.now(), BossKit.fighters(enc)), "gaze starts (the farthest)");
        });
        // 멈춘 뒤 대상이 옆으로 비킴
        h.runAfterDelay(ARRIVED + wu - lock + 3, () -> {
            Vec3 g = BossHel.mem(enc).lastGaze;
            h.assertTrue(g != null && g.z > 0.99, "locked on the farthest " + g);
            RpgNidhoggTests.put(p2, a, 5, 14);
        });
        h.runAfterDelay(ARRIVED + wu + 1, () -> {
            h.assertTrue(p2.getHealth() == hp[1], "the target stepped aside after the lock: safe");
            near(h, hp[2] - p3.getHealth(), scaled(h, d.num("damage")), 1e-3, "the beam hits whoever stays on the line");
            h.assertTrue(p1.getHealth() == hp[0], "off the line is safe");
            LOG.info("[hel-test] OK gaze: follows the farthest → locks {} ticks before → the beam ({}) misses the one who moved, hits the line", lock, d.num("damage"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2, p3);
        });
    }

    /**
     * 2026-12-24 망자의 사슬 (사용자 "보스 패턴을 더 다양하게"): 남쪽 줄 → 줄 위의 사람은 사슬에 묶여 (속박) 헬 쪽으로 끌려감 · 줄 밖은 묶이지 않음 → 헬 둘레 원 (radius) 안을
     * 영혼 폭발 1,300 (끌려온 사람 · 원 안에 있던 사람), 원 밖은 무사. 시험 플레이어는 속도로 움직이지 않아 끌려감은 속도 방향으로 보고 자리를 옮겨 줌
     */
    @GameTest(environment = "mmorpg:hel", maxTicks = 400)
    public void helDeadChain(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 13, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        ServerPlayer p3 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 10);
        RpgNidhoggTests.put(p2, a, 7, 10);
        RpgNidhoggTests.put(p3, a, 2, 1);
        mmorpg.fabric.party.Parties.testParty(p1, p2, p3);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = def().obj("chain");
        int wu = (int) d.num("windup");
        int pull = (int) d.num("pull");
        float[] hp = new float[3];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x, c.z, SOUTH);
            hp[0] = ready(p1, a, 0, 10);
            hp[1] = ready(p2, a, 7, 10);
            hp[2] = ready(p3, a, 2, 1);
            unpause(enc);
            h.assertTrue(BossHel.chainAt(enc, List.of(new Vec3(0, 0, 1))), "dead chain starts (south line)");
            h.assertTrue(BossHel.mem(enc).lastChain != null && BossHel.mem(enc).lastChain.size() == 1, "one line");
        });
        h.runAfterDelay(ARRIVED + wu - 3, () -> h.assertTrue(!mmorpg.fabric.skill.Status.isRooted(p1) && p1.getHealth() == hp[0], "nothing before the chain reaches"));
        h.runAfterDelay(ARRIVED + wu + 2, () -> {
            h.assertTrue(mmorpg.fabric.skill.Status.isRooted(p1), "the one on the line is chained (rooted)");
            h.assertTrue(!mmorpg.fabric.skill.Status.isRooted(p2) && !mmorpg.fabric.skill.Status.isRooted(p3), "off the line · inside the circle: not chained");
            h.assertTrue(p1.getDeltaMovement().z < -0.1, "dragged toward Hel: " + p1.getDeltaMovement());
        });
        // 끌려와 발밑 원 안으로 (진짜 클라이언트는 속도로 옴)
        h.runAfterDelay(ARRIVED + wu + 4, () -> RpgNidhoggTests.put(p1, a, 0, 2));
        h.runAfterDelay(ARRIVED + wu + pull + 4, () -> {
            near(h, hp[0] - p1.getHealth(), scaled(h, d.num("damage")), 1e-3, "the chained one blows up at Hel's feet");
            near(h, hp[2] - p3.getHealth(), scaled(h, d.num("damage")), 1e-3, "inside the circle is struck");
            h.assertTrue(p2.getHealth() == hp[1], "off the line · out of the circle: safe");
            LOG.info("[hel-test] OK dead chain: the line chains · drags · the circle blasts {} · off the line safe", d.num("damage"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2, p3);
        });
    }

    /**
     * 2026-12-24 헬헤임의 장막: 헬이 가운데 옆으로 → 필드 가장자리 장막 (BossCurtain) → 카운트 뒤 time 틱 동안 가운데 금빛 원 (safe) 까지 조여 듦 — 장막이 지나간 사람은 1,300
     * (한 번), 원 안은 무사 · 끝나면 장막이 내려감
     */
    @GameTest(environment = "mmorpg:hel", maxTicks = 500)
    public void helVeilCloses(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 14, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 15);
        RpgNidhoggTests.put(p2, a, 0, -3);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = def().obj("veil");
        int total = (int) d.num("jump") + (int) d.num("windup");
        int time = (int) d.num("time");
        float[] hp = new float[2];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x, c.z - 6, SOUTH);
            hp[0] = ready(p1, a, 0, 15);
            hp[1] = ready(p2, a, 0, -3);
            unpause(enc);
            h.assertTrue(BossHel.veilAt(enc, 0.0), "veil starts");
        });
        h.runAfterDelay(ARRIVED + 10, () -> h.assertTrue(BossHel.mem(enc).curtain != null && BossHel.mem(enc).lastVeil != null, "the curtain rises at the edge"));
        h.runAfterDelay(ARRIVED + total - 1, () -> h.assertTrue(p1.getHealth() == hp[0], "not hit before the curtain closes in"));
        h.runAfterDelay(ARRIVED + total + time + 3, () -> {
            near(h, hp[0] - p1.getHealth(), scaled(h, d.num("damage")), 1e-3, "the closing curtain passes over the one outside (once)");
            h.assertTrue(p2.getHealth() == hp[1], "inside the golden circle: safe");
        });
        h.runAfterDelay(ARRIVED + total + time + 10, () -> {
            h.assertTrue(BossHel.mem(enc).curtain == null, "the curtain drops");
            LOG.info("[hel-test] OK veil: the curtain closes {} ticks to the golden circle {} · {} once outside · inside safe", time, d.num("safe"), d.num("damage"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
        });
    }

    // ------------------------------------------------------------ 2026-12-26 덧붙인 패턴 (BossHelMore — 사용자 "너무 밋밋한데 더 추가하자")

    /** 덧붙인 기억 */
    private static mmorpg.fabric.boss.BossHelMore.State more(Bosses.Enc enc) {
        return BossHel.mem(enc).more;
    }

    /**
     * 망자의 저울: 산 자 쪽 = +x · 표식 (시험이 정함) — 산 자 접시의 죽은 자 (틀림) = 1,300 · 원 밖 = 1,300 · 같은 접시의 맞는 사람 = 1,300 × crush · 다른 표식이 없는
     * 접시의 맞는 사람 = 무사 → 저울이 가라앉음
     */
    @GameTest(environment = "mmorpg:hel", maxTicks = 500)
    public void helScalesJudge(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 15, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        ServerPlayer p3 = fighter(h);
        ServerPlayer p4 = fighter(h);
        RpgNidhoggTests.put(p1, a, 6, 0);
        RpgNidhoggTests.put(p2, a, 6, 3);
        RpgNidhoggTests.put(p3, a, 0, 17);
        RpgNidhoggTests.put(p4, a, -6, 0);
        mmorpg.fabric.party.Parties.testParty(p1, p2, p3, p4);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = def().obj("scales");
        int jump = (int) d.num("jump");
        int wu = (int) d.num("windup");
        float[] hp = new float[4];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x, c.z - 3, SOUTH);
            hp[0] = ready(p1, a, 6, 0);
            hp[1] = ready(p2, a, 6, 3);
            hp[2] = ready(p3, a, 0, 17);
            hp[3] = ready(p4, a, -6, 0);
            unpause(enc);
            h.assertTrue(mmorpg.fabric.boss.BossHelMore.scalesAt(enc, 0.0), "scales starts (life side = +x)");
            h.assertTrue(more(enc).scales != null, "the scale rises");
        });
        h.runAfterDelay(ARRIVED + jump + 2, () -> {
            mmorpg.fabric.boss.BossHelMore.Scales G = more(enc).scales;
            h.assertTrue(G != null && G.marks.size() == 4, "everyone gets a mark: " + (G == null ? null : G.marks.size()));
            G.marks.put(p1.getUUID(), true);
            G.marks.put(p2.getUUID(), false);
            G.marks.put(p3.getUUID(), true);
            G.marks.put(p4.getUUID(), false);
        });
        h.runAfterDelay(ARRIVED + jump + wu - 4, () -> h.assertTrue(p1.getHealth() == hp[0] && p2.getHealth() == hp[1] && p3.getHealth() == hp[2]
                && p4.getHealth() == hp[3], "nothing before the pans fall"));
        h.runAfterDelay(ARRIVED + jump + wu + 3, () -> {
            double full = scaled(h, d.num("damage"));
            near(h, hp[1] - p2.getHealth(), full, 1e-3, "death mark on the life pan");
            near(h, hp[2] - p3.getHealth(), full, 1e-3, "outside the golden ring");
            near(h, hp[0] - p1.getHealth(), scaled(h, d.num("damage") * d.num("crush")), 1e-3, "right pan shared with an intruder (crush)");
            h.assertTrue(p4.getHealth() == hp[3], "right pan without intruders: safe");
        });
        h.runAfterDelay(ARRIVED + jump + wu + 36, () -> {
            h.assertTrue(more(enc).scales == null, "the scale sinks away");
            LOG.info("[hel-test] OK scales: wrong pan · outside {} · shared pan × {} · clean pan safe → sinks", d.num("damage"), d.num("crush"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2, p3, p4);
        });
    }

    /** 망자의 창 비: 첫 차례는 모두의 자리 (원 — 서 있으면 1,300) → 둘째 · 셋째 차례 → 꽂힌 창이 남음 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 400)
    public void helSpearsRain(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 16, hold);
        ServerPlayer p1 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 9);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = def().obj("spears");
        int fall = (int) d.num("fall");
        int gap = (int) d.num("gap");
        float[] hp = new float[1];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x, c.z, SOUTH);
            hp[0] = ready(p1, a, 0, 9);
            unpause(enc);
            h.assertTrue(mmorpg.fabric.boss.BossHelMore.spearsAt(enc, false), "spear rain starts");
        });
        h.runAfterDelay(ARRIVED + fall - 3, () -> h.assertTrue(p1.getHealth() == hp[0], "not hit before the spear lands"));
        h.runAfterDelay(ARRIVED + fall + 2, () -> {
            near(h, hp[0] - p1.getHealth(), scaled(h, d.num("damage")), 1e-3, "the spear lands where you stood");
            hp[0] = ready(p1, a, 0, 9);
        });
        h.runAfterDelay(ARRIVED + 2 * gap + fall + 3, () -> {
            long planted = more(enc).spears.stream().filter(sp -> sp.landed && !sp.broken).count();
            h.assertTrue(planted >= 1 + d.num("ringCount"), "spears stay planted: " + planted);
            LOG.info("[hel-test] OK spear rain: your spot {} · {} planted spears stay", d.num("damage"), planted);
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    /** 꽂힌 창이 헬의 시선을 막음: 창 뒤 (먼 사람) 는 무사 · 창 앞 줄 위는 1,300 · 막은 창은 부서짐 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 300)
    public void helSpearCover(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 17, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 9);
        RpgNidhoggTests.put(p2, a, 0, 4);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = def().obj("gaze");
        int wu = (int) d.num("windup");
        float[] hp = new float[2];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x, c.z, SOUTH);
            hp[0] = ready(p1, a, 0, 9);
            hp[1] = ready(p2, a, 0, 4);
            unpause(enc);
            mmorpg.fabric.boss.BossHelMore.plantSpear(enc, new Vec3(c.x, c.y, c.z + 6.5));
            h.assertTrue(BossHel.gazeAt(enc, p1), "gaze at the far one");
        });
        h.runAfterDelay(ARRIVED + wu + 2, () -> {
            h.assertTrue(p1.getHealth() == hp[0], "behind the planted spear: safe");
            near(h, hp[1] - p2.getHealth(), scaled(h, d.num("damage")), 1e-3, "in front of the spear on the line");
            h.assertTrue(more(enc).spears.isEmpty(), "the spear that blocked the gaze breaks");
            LOG.info("[hel-test] OK spear cover: the planted spear blocks the gaze (behind safe · in front {}) · breaks", d.num("damage"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
        });
    }

    /** 헬헤임의 문: 열리면 문 쪽으로 끌림 (속도) · 문지방 = 1,300 한 번 · 두 사람이 봉인 둘을 밟으면 일찍 닫힘 → 헬이 멈춤 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 400)
    public void helDoorSeal(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 18, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        ServerPlayer p3 = fighter(h);
        ServerPlayer p4 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 8);
        RpgNidhoggTests.put(p2, a, 0, 18.5);
        RpgNidhoggTests.put(p3, a, 5.8, 14.5);
        RpgNidhoggTests.put(p4, a, -5.8, 14.5);
        mmorpg.fabric.party.Parties.testParty(p1, p2, p3, p4);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = def().obj("door");
        int open0 = (int) d.num("rise") + (int) d.num("open");
        int need = (int) d.num("sealNeed");
        float[] hp = new float[4];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x, c.z - 4, SOUTH);
            hp[0] = ready(p1, a, 0, 8);
            hp[1] = ready(p2, a, 0, 18.5);
            hp[2] = ready(p3, a, 5.8, 14.5);
            hp[3] = ready(p4, a, -5.8, 14.5);
            unpause(enc);
            h.assertTrue(mmorpg.fabric.boss.BossHelMore.doorAt(enc, new Vec3(0, 0, 1)), "the gate of Helheim rises (south edge)");
        });
        h.runAfterDelay(ARRIVED + open0 - 2, () -> h.assertTrue(p2.getHealth() == hp[1], "nothing before the doors open"));
        h.runAfterDelay(ARRIVED + open0 + 1, () -> {
            h.assertTrue(p1.getDeltaMovement().z > 0.05, "pulled toward the gate: " + p1.getDeltaMovement());
            near(h, hp[1] - p2.getHealth(), scaled(h, d.num("damage")), 1e-3, "the threshold drags you in");
        });
        h.runAfterDelay(ARRIVED + open0 + 6, () -> near(h, hp[1] - p2.getHealth(), scaled(h, d.num("damage")), 1e-3, "only once"));
        h.runAfterDelay(ARRIVED + open0 + need + 3, () -> {
            mmorpg.fabric.boss.BossHelMore.Door D = more(enc).door;
            h.assertTrue(D != null && D.sealedShut, "two seals held together close the gate early");
            h.assertTrue(enc.staggerUntil > Tasks.now(), "Hel is stunned");
            LOG.info("[hel-test] OK gate of Helheim: pull · threshold {} once · two seals {} ticks → shut · Hel stunned", d.num("damage"), need);
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2, p3, p4);
        });
    }

    /** 망자의 행렬: 성문에서 등불을 든 길잡이 → 헬 쪽으로 걸음 → 닿으면 헬이 최대 체력 × guideHeal 회복 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 500)
    public void helMarchHeals(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 19, hold);
        ServerPlayer p1 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, -12);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = def().obj("march");
        int open = (int) d.num("open");
        double travel = (R + 0.8 - 14 - d.num("reach")) / d.num("speed");
        float[] start = new float[1];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x + 14, c.z, 0);
            enc.boss.setHealth(enc.boss.getMaxHealth() * 0.5F);
            start[0] = enc.boss.getHealth();
            unpause(enc);
            h.assertTrue(mmorpg.fabric.boss.BossHelMore.marchAt(enc, 1), "the procession starts (east gate)");
        });
        h.runAfterDelay(ARRIVED + open + 14, () -> Bosses.cast(enc, "pause", 100000));
        h.runAfterDelay(ARRIVED + open + 3, () -> {
            List<mmorpg.fabric.boss.BossHelMore.Column> cols = more(enc).columns;
            h.assertTrue(cols.size() == 1 && cols.get(0).walkers.size() == 1 && cols.get(0).walkers.get(0).guide, "the lantern guide comes out first");
            h.assertTrue(Bosses.propInfoOf(cols.get(0).walkers.get(0).e) != null, "the guide can be hit (prop with hp)");
        });
        h.runAfterDelay(ARRIVED + open + (int) Math.ceil(travel) + 10, () -> {
            double gain = enc.boss.getHealth() - start[0];
            h.assertTrue(gain >= enc.boss.getMaxHealth() * d.num("guideHeal") - 1, "the guide reached Hel and healed her: +" + gain);
            LOG.info("[hel-test] OK procession: the guide walks to Hel and heals {} of max", d.num("guideHeal"));
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    /** 망자의 행렬: 길잡이를 쓰러뜨리면 그 성문이 닫히고 따르던 망자가 흩어짐 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 400)
    public void helMarchGuideDown(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 20, hold);
        ServerPlayer p1 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, -12);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = def().obj("march");
        int open = (int) d.num("open");
        int spawn = (int) d.num("spawn");
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x, c.z, 0);
            unpause(enc);
            h.assertTrue(mmorpg.fabric.boss.BossHelMore.marchAt(enc, 1), "the procession starts");
        });
        h.runAfterDelay(ARRIVED + open + 14, () -> Bosses.cast(enc, "pause", 100000));
        h.runAfterDelay(ARRIVED + open + spawn + 4, () -> {
            mmorpg.fabric.boss.BossHelMore.Column col = more(enc).columns.get(0);
            h.assertTrue(col.walkers.size() == 2, "guide + one follower: " + col.walkers.size());
            enc.mod.propDied(enc, col.walkers.get(0).e, p1);
            h.assertTrue(col.guideDown && col.closed, "the gate closes when the guide falls");
        });
        h.runAfterDelay(ARRIVED + open + spawn + 20, () -> {
            List<mmorpg.fabric.boss.BossHelMore.Column> cols = more(enc).columns;
            boolean left = false;
            for (mmorpg.fabric.boss.BossHelMore.Column col : cols) for (mmorpg.fabric.boss.BossHelMore.Walker w : col.walkers) if (!w.gone) left = true;
            h.assertTrue(!left, "the followers scatter");
        });
        h.runAfterDelay(ARRIVED + open + spawn * 3 + 10, () -> {
            h.assertTrue(more(enc).columns.isEmpty(), "no more walkers from that gate");
            LOG.info("[hel-test] OK procession: the guide falls → the gate closes · followers scatter");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    /** 거대한 헬의 환영: 선율 (홀수 줄 → 짝수 줄) — 첫 음은 홀수 줄만 · 둘째 음은 짝수 줄만 (줄 너비 2R/lanes) */
    @GameTest(environment = "mmorpg:hel", maxTicks = 400)
    public void helGiantLanes(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 21, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        Obj d = def().obj("giant");
        int lanes = (int) d.num("lanes");
        double w = 2 * (R - 0.3) / lanes;
        // 환영 = 북쪽 (−z) · 줄 = 남북 · 옆 = −x: i 줄 가운데 x = −(i − (lanes − 1) / 2) × w
        double x1 = -(1 - (lanes - 1) / 2.0) * w;
        double x2 = -(2 - (lanes - 1) / 2.0) * w;
        RpgNidhoggTests.put(p1, a, x1, 0);
        RpgNidhoggTests.put(p2, a, x2, 0);
        mmorpg.fabric.party.Parties.testParty(p1, p2);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        int beats = 4;
        int tPerf = (int) d.num("rise") + 4 + beats * (int) d.num("preview") + 6 + 22;
        int slam0 = tPerf + (int) d.num("lead");
        int slam1 = slam0 + (int) d.num("beat");
        float[] hp = new float[2];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x, c.z - 4, SOUTH);
            hp[0] = ready(p1, a, x1, 0);
            hp[1] = ready(p2, a, x2, 0);
            unpause(enc);
            h.assertTrue(mmorpg.fabric.boss.BossHelMore.giantAt(enc, new Vec3(0, 0, -1), 3), "the giant apparition rises (north)");
        });
        h.runAfterDelay(ARRIVED + 4, () -> h.assertTrue(more(enc).giant != null, "giant state"));
        h.runAfterDelay(ARRIVED + slam0 - 2, () -> h.assertTrue(p1.getHealth() == hp[0] && p2.getHealth() == hp[1], "the melody is only a song (no hit)"));
        h.runAfterDelay(ARRIVED + slam0 + 2, () -> {
            near(h, hp[0] - p1.getHealth(), scaled(h, d.num("damage")), 1e-3, "first note: odd lane 1 is struck");
            h.assertTrue(p2.getHealth() == hp[1], "first note: even lane 2 safe");
            hp[0] = ready(p1, a, x1, 0);
            hp[1] = ready(p2, a, x2, 0);
        });
        h.runAfterDelay(ARRIVED + slam1 + 2, () -> {
            near(h, hp[1] - p2.getHealth(), scaled(h, d.num("damage")), 1e-3, "second note: even lane 2 is struck");
            h.assertTrue(p1.getHealth() == hp[0], "second note: odd lane 1 safe");
            LOG.info("[hel-test] OK giant apparition: the song first → odd lanes · even lanes in turn ({} lanes of {})", lanes, String.format(Locale.ROOT, "%.2f", w));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
        });
    }

    /** 죽음의 춤: 등 뒤 손톱 셋 (잔상이 하나씩 남음) → 마지막에 잔상 · 발밑 손이 함께 (한 사람은 한 번만) → 잔상이 흩어짐 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 400)
    public void helDanceEchoes(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 22, hold);
        ServerPlayer p1 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 6);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = def().obj("dance");
        int vanish = (int) d.num("vanish");
        int wu = (int) d.num("windup");
        int gap = (int) d.num("gap");
        int count = (int) d.num("count");
        int tF = vanish + count * (wu + gap) + 2;
        int echo = (int) d.num("echo");
        double full = scaled(h, d.num("damage"));
        float[] hp = new float[1];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x, c.z - 6, SOUTH);
            hp[0] = ready(p1, a, 0, 6);
            unpause(enc);
            h.assertTrue(mmorpg.fabric.boss.BossHelMore.danceAt(enc, List.of(p1)), "dance of death starts");
        });
        for (int i = 0; i < count; i++) {
            int ii = i;
            int at = vanish + i * (wu + gap) + wu;
            h.runAfterDelay(ARRIVED + at + 1, () -> {
                near(h, hp[0] - p1.getHealth(), full, 1e-3, "claw " + (ii + 1) + " from behind");
                h.assertTrue(more(enc).echoes.size() == ii + 1, "an echo stays where she clawed: " + more(enc).echoes.size());
                hp[0] = ready(p1, a, 0, 6);
            });
        }
        h.runAfterDelay(ARRIVED + tF + echo + 1, () -> near(h, hp[0] - p1.getHealth(), full, 1e-3, "echoes + dead hands together (once)"));
        h.runAfterDelay(ARRIVED + tF + echo + 8, () -> {
            h.assertTrue(more(enc).echoes.isEmpty(), "the echoes scatter");
            LOG.info("[hel-test] OK dance of death: {} claws from behind leave echoes → echoes + hands strike once {}", count, d.num("damage"));
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    /** 연계 사슬 → 손톱: 사슬이 끝나면 (틀이 비면) 바로 죽음의 손톱 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 400)
    public void helComboChainClaw(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 23, hold);
        ServerPlayer p1 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 12);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, false);
            BossHel.setBody(enc, c.x, c.z, SOUTH);
            ready(p1, a, 0, 12);
            h.assertTrue(mmorpg.fabric.boss.BossHelMore.comboAt(enc, "chainClaw", Tasks.now(), BossHel.targets(enc)), "combo chain → claw starts");
            h.assertTrue("claw".equals(more(enc).queued), "claw is queued after the chain");
        });
        String[] seen = new String[1];
        for (int t = 2; t < 200; t += 2) {
            h.runAfterDelay(ARRIVED + t, () -> {
                if (enc.cast != null && "claw".equals(enc.cast.id)) seen[0] = "claw";
            });
        }
        h.runAfterDelay(ARRIVED + 202, () -> {
            h.assertTrue("claw".equals(seen[0]) && more(enc).queued == null, "the claw followed the chain right away");
            LOG.info("[hel-test] OK combo: chain → claw");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    /** 싸움터: 시작하면 하늘의 두 눈 · 지켜보는 망자 → 각성하면 얼음 금이 번짐 → 싸움이 끝나면 블록이 되돌아가고 모두 치움 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 400)
    public void helStageVeins(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 24, hold);
        ServerPlayer p1 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 8);
        Bosses.Enc enc = Bosses.summon(a, p1);
        int roar = (int) def().obj("phase2").num("roar");
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            mmorpg.fabric.boss.BossHelMore.Stage G = more(enc).stage;
            h.assertTrue(G != null && G.eyesUp(), "the two eyes in the sky");
            h.assertTrue(G.crowd.size() >= 8, "the dead watch from the bank: " + G.crowd.size());
            unpause(enc);
            BossHel.awaken(enc, Tasks.now());
        });
        h.runAfterDelay(ARRIVED + roar + 30, () -> {
            h.assertTrue(more(enc).edits.changed.size() >= 16, "ice veins spread across the yard: " + more(enc).edits.changed.size());
            Bosses.endEncounter(enc, "manual");
            h.assertTrue(more(enc).edits.changed.isEmpty() && more(enc).stage == null, "blocks restored · stage cleared");
            LOG.info("[hel-test] OK stage: eyes · watching dead · ice veins at the queen → restored at the end");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    /** 안개 걸음: 사라짐 (안 보임 · 무적) → 대상 (가장 가까운 사람이 아닌 쪽) 의 등 뒤 3칸 → 죽음의 손톱 1,300 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 500)
    public void helMistStep(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 7, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 8);
        RpgNidhoggTests.put(p2, a, 2, -2);
        mmorpg.fabric.party.Parties.testParty(p1, p2); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj b = def().obj("blink");
        int vanish = (int) b.num("vanish");
        int hidden = (int) b.num("hidden");
        int wu = (int) def().obj("claw").num("windup");
        float[] hp = new float[1];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x, c.z, SOUTH);
            // p1 은 북쪽 (-z) 을 봄 → 등 뒤 = +z. 바라보는 쪽은 머리 방향 (snapTo 는 몸 방향만)
            p1.snapTo(c.x, a.y, c.z + 8, 180F, 0F);
            p1.setYHeadRot(180F);
            p1.setHealth(p1.getMaxHealth());
            fresh(p1);
            hp[0] = p1.getHealth();
            RpgNidhoggTests.put(p2, a, 2, -2);
            unpause(enc);
            h.assertTrue(BossHel.blink(enc, Tasks.now(), BossKit.fighters(enc)), "mist step starts");
        });
        h.runAfterDelay(ARRIVED + vanish + 2, () -> {
            h.assertTrue(enc.boss.isInvisible() && enc.immune && BossHel.mem(enc).vanished, "in the mist: invisible + immune");
            float hp0 = enc.boss.getHealth();
            RpgNidhoggTests.hit(p2, enc.boss, 50F);
            h.assertTrue(enc.boss.getHealth() == hp0, "cannot be hit in the mist");
        });
        h.runAfterDelay(ARRIVED + vanish + hidden + 1, () -> {
            Vec3 behind = new Vec3(c.x, c.y, c.z + 8 + b.num("behind"));
            h.assertTrue(!enc.boss.isInvisible() && !enc.immune, "out of the mist");
            h.assertTrue(BossKit.hdist(enc.boss.position(), behind) < 0.3, "behind the target " + enc.boss.position() + " vs " + behind);
        });
        h.runAfterDelay(ARRIVED + vanish + hidden + 6 + wu + 1, () -> {
            near(h, hp[0] - p1.getHealth(), scaled(h, def().obj("claw").num("damage")), 1e-3, "claw from behind");
            LOG.info("[hel-test] OK mist step (invisible + immune → {} behind the target → death claw)", b.num("behind"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
        });
    }

    /** 각성 「망자의 여왕」: 체력 절반 아래 → 울부짖음 (무적) → 선딜레이 ×0.85 (40 → 34) · 재사용 ×0.8 · rpg:phase 1 · 걀라르 다리 예약 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 400)
    public void helAwakens(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 8, hold);
        ServerPlayer p1 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 5);
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj P = def().obj("phase2");
        int roar = (int) P.num("roar");
        int wu = (int) Math.round(40 * P.num("windup"));
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x, c.z, SOUTH);
            BedrockMob b = enc.boss;
            b.setHealth(b.getMaxHealth() * 0.5F + 10);
            RpgNidhoggTests.hit(p1, b, 100F);
            h.assertTrue(BossHel.mem(enc).awakenPending, "half hp → awakening next");
            unpause(enc);
        });
        h.runAfterDelay(ARRIVED + 3, () -> h.assertTrue(enc.cast != null && "awaken".equals(enc.cast.id) && enc.immune, "roars (immune)"));
        h.runAfterDelay(ARRIVED + 2 + roar + 2, () -> {
            BossHel.M m = BossHel.mem(enc);
            h.assertTrue(m.phase2 && !enc.immune && Math.abs(enc.cdMult - P.num("cd")) < 1e-9, "awakened (cooldowns x" + enc.cdMult + ")");
            h.assertTrue(enc.boss.propInt("rpg:phase") == 1, "queen of the dead texture");
            h.assertTrue(BossHel.windup(enc, 40) == wu, "shorter windup " + BossHel.windup(enc, 40));
            h.assertTrue(m.bridgeAt < FAR && m.bridgeAt > Tasks.now(), "gjallar bridge scheduled");
            LOG.info("[hel-test] OK awaken at half hp (immune roar) → windup {} · cd x{} · phase texture · bridge scheduled", wu, P.num("cd"));
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    /** 걀라르 다리 (각성 뒤): 가운데 곁으로 떠 감 → 필드를 가로지르는 금빛 다리 위는 무사, 밖은 1,300 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 500)
    public void helGjallarBridge(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 9, hold);
        ServerPlayer p1 = fighter(h);
        ServerPlayer p2 = fighter(h);
        RpgNidhoggTests.put(p1, a, 8, 0.5);
        RpgNidhoggTests.put(p2, a, 0, 8);
        mmorpg.fabric.party.Parties.testParty(p1, p2); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, p1);
        Vec3 c = Arena.arenaCenter(a);
        Obj B = def().obj("bridge");
        int jump = (int) B.num("jump");
        int wu = (int) B.num("windup");
        float[] hp = new float[2];
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.mem(enc).phase2 = true;
            BossHel.setBody(enc, c.x + 6, c.z + 4, SOUTH);
            hp[0] = ready(p1, a, 8, 0.5);
            hp[1] = ready(p2, a, 0, 8);
            unpause(enc);
            h.assertTrue(BossHel.bridgeAt(enc, 0), "gjallar bridge starts (along +x)");
        });
        // 다리 위 · 가운데에서 -x 로 ALTAR_OFF 칸
        h.runAfterDelay(ARRIVED + jump + 2, () -> h.assertTrue(BossKit.hdist(enc.boss.position(), new Vec3(c.x - BossHel.ALTAR_OFF, c.y, c.z)) < 0.3,
                "floated next to the center " + enc.boss.position()));
        h.runAfterDelay(ARRIVED + jump + wu - 1, () -> h.assertTrue(p2.getHealth() == hp[1], "not hit before the count ends"));
        h.runAfterDelay(ARRIVED + jump + wu + 1, () -> {
            h.assertTrue(p1.getHealth() == hp[0], "on the bridge: untouched");
            near(h, hp[1] - p2.getHealth(), scaled(h, B.num("damage")), 1e-3, "off the bridge: struck");
            LOG.info("[hel-test] OK gjallar bridge: floats next to the center → on the bridge safe · off the bridge {}", B.num("damage"));
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
        });
    }

    /** 제한 시간: 1분 아래면 막대가 붉게 → 넘기면 헬헤임의 문 (무적 · 가운데) → windup 틱 뒤 필드 안 모두 즉사 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 400)
    public void helGateKillsAll(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 10, hold);
        ServerPlayer p1 = fighter(h);
        RpgNidhoggTests.put(p1, a, 0, 6);
        Bosses.Enc enc = Bosses.summon(a, p1);
        int wu = (int) def().obj("enrage").num("windup");
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.shiftClock(enc, BossHel.timeLeft(enc, Tasks.now()) - 30);
        });
        h.runAfterDelay(ARRIVED + 10, () -> {
            ServerBossEvent bar = BossHel.timerOf(enc);
            h.assertTrue(enc.boss.barUrgent() && bar.getName().getString().contains("00:0"), "red timer in the last minute " + bar.getName().getString());
            h.assertTrue(!p1.isDeadOrDying(), "alive before the limit");
        });
        h.runAfterDelay(ARRIVED + 32, () -> {
            h.assertTrue(enc.cast != null && "gate".equals(enc.cast.id) && enc.immune, "the gate of helheim (immune)");
            h.assertTrue(BossHel.timerOf(enc).getName().getString().contains("00:00"), "timer ran out: " + BossHel.timerOf(enc).getName().getString());
        });
        h.runAfterDelay(ARRIVED + 31 + wu + 3, () -> {
            h.assertTrue(p1.isDeadOrDying(), "everyone in the field dies");
            LOG.info("[hel-test] OK 10 minute limit: red timer → the gate of helheim → instant death");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    /**
     * 58렙 탱커 두 방 (사용자 "탱커 같은 애들은 2방에 죽을 정도" — 0.36.0 기준 세팅: 공허 갑옷 (초월 50렙) · 55렙 초월 무기 → 2026-12-04 같은 방어의 50렙 섬 갑옷
     * 일반 (ARMOR_GRADE)): 방패 (체력 몰빵 · 생명 갑옷 · 웅크려 막아도 막기 없음 — 한 방 195) 와 전투 망치 (체력 몰빵 · 수호 갑옷) 는 첫 손톱을 버티고 둘째에 쓰러짐,
     * 칼 (힘 몰빵 · 공격력 갑옷) 은 첫 손톱에 쓰러짐. 방패의 깎임 = 1,300 × (1 − RPG 방어 감소) × (1 − 방패 지속 감소)
     */
    @GameTest(environment = "mmorpg:hel", maxTicks = 500)
    public void helTanksTakeTwoHits(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 11, hold);
        ServerPlayer tank = level58(h, "rpg:shield_l55_transcend", "vit", "vit");
        // 2026-12-25 망치가 도끼 같은 힘 무기 (팔라딘 브루저) 가 되어 — 예전 체력 탱커 분배 그대로 (힘 = 요구의 작은 몫 · 나머지 체력 — 서버는 요구 스탯을 보지 않음)
        int small = Integer.MAX_VALUE;
        for (Weapons.Req q : Weapons.parseWeapon("rpg:hammer_l55_transcend").reqs()) small = Math.min(small, (int) Math.ceil(q.value()));
        ServerPlayer hammer = level58(h, "rpg:hammer_l55_transcend", "vitstr", "vit", Map.of("str", small));
        ServerPlayer sword = level58(h, "rpg:sword_l55_transcend", "str", "str");
        RpgNidhoggTests.put(tank, a, -1.5, 4);
        RpgNidhoggTests.put(hammer, a, 0, 4.5);
        RpgNidhoggTests.put(sword, a, 1.5, 4);
        mmorpg.fabric.party.Parties.testParty(tank, hammer, sword); // 2026-12-03 도전한 파티만 — 시험의 여럿을 한 파티로
        Bosses.Enc enc = Bosses.summon(a, tank);
        Vec3 c = Arena.arenaCenter(a);
        Obj d = def().obj("claw");
        int wu = (int) d.num("windup");
        float[] hp = new float[3];
        double[] want = new double[1];
        Vec3 south = new Vec3(0, 0, 1);
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x, c.z, SOUTH);
            hp[0] = ready(tank, a, -1.5, 4);
            hp[1] = ready(hammer, a, 0, 4.5);
            hp[2] = ready(sword, a, 1.5, 4);
            // 방패는 헬 쪽 (북쪽) 을 보고 웅크림 — 막기가 되면 덜 깎임
            tank.snapTo(tank.getX(), tank.getY(), tank.getZ(), 180F, 0F);
            tank.setYHeadRot(180F);
            tank.setShiftKeyDown(true);
            h.assertTrue(ArmorSystem.reduction(tank) >= 0.799 && ArmorSystem.reduction(hammer) >= 0.799 && ArmorSystem.reduction(sword) >= 0.799,
                    "level 50 island armor (reduction " + ArmorSystem.reduction(tank) + " · " + ArmorSystem.reduction(hammer) + " · " + ArmorSystem.reduction(sword) + ")");
            Weapon w = RpgCombat.weaponOf(tank.getMainHandItem());
            h.assertTrue(w != null && "shield".equals(w.type()) && RpgCombat.lackOf(tank, w).isEmpty(), "tank holds a usable shield");
            Obj S = Rules.get().obj("SHIELD");
            double vit = Stats.get(RpgStats.effective(tank), "vit");
            double passive = Math.min(S.num("passiveCap"), w.passive() + vit * S.num("passivePerVit"));
            want[0] = scaled(h, d.num("damage")) * (1 - ArmorSystem.reduction(tank)) * (1 - passive);
            LOG.info("[hel-test] lv58 hp: shield {} · hammer {} · sword {} (shield passive {})", hp[0], hp[1], hp[2], passive);
            unpause(enc);
            h.assertTrue(BossHel.clawAt(enc, south), "first claw");
        });
        float[] after = new float[2];
        h.runAfterDelay(ARRIVED + wu + 1, () -> {
            after[0] = tank.getHealth();
            after[1] = hammer.getHealth();
            near(h, hp[0] - after[0], want[0], 1e-2, "shield: armor (RPG defense) · shield passive, no block");
            h.assertTrue(!tank.isDeadOrDying() && !hammer.isDeadOrDying(), "tanks survive the first claw (shield " + after[0] + " · hammer " + after[1] + ")");
            h.assertTrue(sword.isDeadOrDying(), "the sword dies at once");
        });
        int T2 = ARRIVED + wu + 30;
        h.runAfterDelay(T2, () -> {
            freeze(enc, true);
            BossHel.setBody(enc, c.x, c.z, SOUTH);
            RpgNidhoggTests.put(tank, a, -1.5, 4);
            RpgNidhoggTests.put(hammer, a, 0, 4.5);
            tank.setDeltaMovement(Vec3.ZERO);
            hammer.setDeltaMovement(Vec3.ZERO);
            fresh(tank);
            fresh(hammer);
            unpause(enc);
            h.assertTrue(BossHel.clawAt(enc, south), "second claw");
        });
        h.runAfterDelay(T2 + wu + 1, () -> {
            h.assertTrue(tank.isDeadOrDying() && hammer.isDeadOrDying(), "the second claw kills the tanks (shield " + tank.getHealth() + " · hammer " + hammer.getHealth() + ")");
            LOG.info("[hel-test] OK lv58: shield {} → {} → dead · hammer {} → {} → dead · sword dead at once (one claw {})", hp[0], after[0], hp[1], after[1],
                    String.format(Locale.ROOT, "%.0f", scaled(h, d.num("damage"))));
            tank.setShiftKeyDown(false);
            RpgNidhoggTests.finish(h, level, a, hold, tank, hammer, sword);
        });
    }

    /** 처치: 보상 (실버 64~80 · 골드 · 경험치 300 · 헬의 손톱 · 망자의 안개) · 재사용 대기 30분 · 헬헤임의 문 막대 치움 */
    @GameTest(environment = "mmorpg:hel", maxTicks = 300)
    public void helKilledRewards(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 12, hold);
        ServerPlayer p1 = RpgGearTests.player(h);
        RpgNidhoggTests.tough(p1, 4);
        RpgNidhoggTests.put(p1, a, 0, 6);
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.runAfterDelay(ARRIVED, () -> {
            freeze(enc, true);
            BedrockMob b = enc.boss;
            ServerBossEvent bar = BossHel.timerOf(enc);
            int xp0 = p1.totalExperience;
            b.setHealth(10F);
            h.assertTrue(RpgNidhoggTests.hit(p1, b, 50F), "killing blow");
            h.assertTrue(Bosses.encounterAt(a) == null && "dead".equals(enc.state), "encounter over");
            Obj L = def().obj("loot");
            int em = RpgGearTests.silver(p1);
            int claw = RpgGearTests.countIn(p1, GearItems.byId("rpg:hel_claw"));
            int mist = RpgGearTests.countIn(p1, GearItems.byId("rpg:dead_mist"));
            h.assertTrue(em >= L.numbersOrNull("emerald").get(0) && em <= L.numbersOrNull("emerald").get(1), "silver " + em);
            h.assertTrue(RpgGearTests.bossGold(p1, KEY), "boss gold " + RpgGearTests.gold(p1) + " in " + java.util.Arrays.toString(mmorpg.core.Economy.bossGold(KEY)));
            h.assertTrue(claw >= 2 && claw <= 4 && mist >= 2 && mist <= 4, "boss materials " + claw + " / " + mist);
            h.assertTrue(p1.totalExperience - xp0 == (int) L.num("xp"), "xp " + (p1.totalExperience - xp0));
            h.assertTrue(mmorpg.fabric.boss.BossCooldowns.leftSec(p1, a.key) > 1790 && a.cooldownUntil == 0, "cooldown 30 min"); // 2026-12-24 재사용 대기는 사람마다
            h.assertTrue(bar.getPlayers().isEmpty(), "gate timer bar removed");
            LOG.info("[hel-test] OK kill → silver {} · hel claw {} · dead mist {} · xp · 30 min cooldown · timer removed", em, claw, mist);
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }
}
