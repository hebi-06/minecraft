package mmorpg.fabric.test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mmorpg.core.ArmorGear;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.ArenaBlocks;
import mmorpg.fabric.boss.ArenaThemes;
import mmorpg.fabric.boss.BaldrActs;
import mmorpg.fabric.boss.BaldrStory;
import mmorpg.fabric.boss.BossBaldr;
import mmorpg.fabric.boss.BossCooldowns;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.boss.Chunky;
import mmorpg.fabric.boss.LokiStage;
import mmorpg.fabric.boss.RaidWeekly;
import mmorpg.fabric.boss.StageLight;
import mmorpg.fabric.cosmetic.Cosmetics;
import mmorpg.fabric.gear.SubReroll;
import mmorpg.fabric.gear.WeaponData;
import mmorpg.fabric.party.Parties;
import mmorpg.fabric.smith.Smith;
import mmorpg.fabric.ui.Forms;
import mmorpg.fabric.ui.Icon;
import mmorpg.fabric.ui.Inv;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 2027-01-01 게임 시험 (서버) — 주간 레이드 발드르 (BossBaldr · BaldrActs · BaldrStory · 전당 테마 sun_hall · 부옵션 다시 뽑기 SubReroll):
 * <ul>
 * <li>규칙: 레이드 · 전당 자리 셋 · 도전 창 줄 · 칭호 · 재료 셋 · 미스틸테인 제작법 · 한정 룬은 로키만</li>
 * <li>싸움: 등장 → 패턴 일곱 · 일식 (60%) · 한밤 (25% — 칸이 꺼짐) · 마지막 일격은 체력 1 에서 멈춘 뒤 「새벽」 → 처치</li>
 * <li>협동 여섯: 맹세 (제 기둥만 · 모두 열리면 무릎) · 빛 잇기 (번호 차례) · 정오 (그림자) · 장례선 (밀기) · 회드 (보스를 꿰뚫음) · 금고리 (받기)</li>
 * <li>전당: 바닥 줄이 싸움의 6칸 바둑판과 맞음 · 모든 블록이 자바로 풀림</li>
 * </ul>
 * 통과하면 [baldr-test] OK 줄. 필드는 하늘 (y 150) 의 돌 바닥 + 제단 (x -80_000 − 140 × 번호, z 80_000).
 */
public final class RpgBaldrTests {
    private static final String KEY = "baldr";
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-baldr-test");
    private static final int R = 36;
    private static final long FAR = Long.MAX_VALUE / 4;

    private static Arena.Altar field(ServerLevel level, int slot, String[] hold) {
        return RpgNidhoggTests.field(level, KEY, new BlockPos(-80_000 - slot * 140, 150, 80_000), R, hold);
    }

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        Forms.HEADLESS.add(sp.getUUID());
        RpgNidhoggTests.tough(sp, 4);
        return sp;
    }

    /** 스스로 패턴 · 협동 · 견제를 고르지 않게 */
    private static void freeze(Bosses.Enc enc) {
        BossBaldr.M m = BossBaldr.mem(enc);
        for (String id : BossBaldr.PATTERNS) m.next.put(id, FAR);
        m.acts.coopNext = FAR;
        m.nextAttack = FAR;
        enc.farAt = FAR;
    }

    /** 다음 것을 부르기 전에 지금 것을 모두 거둠 */
    private static void calm(Bosses.Enc enc) {
        BossBaldr.M m = BossBaldr.mem(enc);
        enc.cast = null;
        enc.immune = false;
        m.staggerUntil = 0;
        m.kneeling = false;
        m.shieldUntil = 0;
        freeze(enc);
    }

    private static void at(ServerPlayer p, Vec3 v) {
        p.snapTo(v.x, v.y, v.z, 0F, 0F);
        p.setOnGround(true);
    }

    @GameTest(environment = "mmorpg:baldr", maxTicks = 40)
    public void baldrRaidRules(GameTestHelper h) {
        Obj def = Arena.BOSSES.obj(KEY);
        h.assertTrue(Bosses.module(KEY) instanceof BossBaldr && RaidWeekly.isRaid(def), "module · raid");
        h.assertTrue(def.num("hp") > Arena.BOSSES.obj("loki").num("hp"), "a little harder than loki");
        h.assertTrue(LokiStage.spots(KEY).size() == 3 && LokiStage.spots().size() == 3 && LokiStage.halls().equals(List.of("loki", KEY)), "three halls each " + LokiStage.halls());
        Set<BlockPos> all = new HashSet<>(LokiStage.spots(KEY));
        all.addAll(LokiStage.spots());
        for (BlockPos p : all) for (BlockPos q : all) h.assertTrue(p == q || Math.sqrt(p.distSqr(q)) > 600, "halls far apart " + p + " " + q);
        String menu = RaidWeekly.menuLine(def);
        h.assertTrue(menu.contains("맹세 깨기") && menu.contains("드라우프니르") && !menu.contains("샹들리에") && !menu.contains("속이는 자"), "menu line " + menu);
        h.assertTrue(RaidWeekly.menuLine(Arena.BOSSES.obj("loki")).contains("샹들리에") && RaidWeekly.menuLine(Arena.BOSSES.obj("loki")).contains("속이는 자"), "loki's line stays");
        for (String id : List.of("rpg:baldr_twig", "rpg:sun_shard", "rpg:oath_thread")) h.assertTrue(Icon.itemById(id) != null, "material " + id);
        long mist = Smith.craftRecipes().stream().filter(e -> "mistilteinn".equals(e.w().concept())).count();
        h.assertTrue(mist == mmorpg.core.Jobs.weaponTypes().size(), "mistilteinn can be forged " + mist);
        for (Smith.Recipe e : Smith.craftRecipes()) {
            if (!"mistilteinn".equals(e.w().concept())) continue;
            h.assertTrue(e.mats().size() == 5 && e.mats().get(0).itemId().equals("rpg:baldr_twig") && e.mats().get(0).count() == mmorpg.core.SilverScale.mats(6), "recipe " + e.mats()); // 시험 서버는 배율 끔 (게임에서는 2배 = 12)
        }
        // 칭호: 처음 잡은 사람에게 한 번 · 한정 룬은 로키만
        ServerPlayer a = player(h);
        var roll0 = RaidWeekly.roll;
        RaidWeekly.roll = () -> 0;
        try {
            for (int i = 0; i < 2; i++) RaidWeekly.onKill(KEY, List.of(a));
            h.assertTrue(Cosmetics.owns(a, "title_dawn"), "title 새벽을 부른 자");
            h.assertTrue(Inv.count(a, Icon.itemById("rpg:rune_trick_transcend")) == 0, "no trick rune from baldr");
        } finally {
            RaidWeekly.roll = roll0;
        }
        LOG.info("[baldr-test] OK rules (halls · menu · materials · recipe {} types · title)", mist);
        Forms.HEADLESS.remove(a.getUUID());
        h.getLevel().getServer().getPlayerList().remove(a);
        h.succeed();
    }

    /** 부옵션 다시 뽑기: 한 줄만 (금실 1) · 모두 (금실 2) · 모자라면 그대로 · 고른 뒤에만 적힘 */
    @GameTest(environment = "mmorpg:baldr", maxTicks = 40)
    public void subReroll(GameTestHelper h) {
        ServerPlayer p = player(h);
        ItemStack w = new ItemStack(Icon.itemById("rpg:sword_mistilteinn_l60"));
        WeaponData.set(w, List.of(new ArmorGear.Sub("critDmg", 5), new ArmorGear.Sub("critDmg", 6), new ArmorGear.Sub("critDmg", 7), new ArmorGear.Sub("critDmg", 8)));
        Inv.set(p, 3, w);
        h.assertTrue(SubReroll.enabled(), "rule on");
        SubReroll.Entry e = SubReroll.entries(p).stream().filter(x -> x.loc() == 3).findFirst().orElse(null);
        h.assertTrue(e != null, "listed");
        h.assertTrue(SubReroll.reroll(p, e, 1) == null, "no thread → nothing");
        Inv.give(p, new ItemStack(SubReroll.mat(), 4));
        List<ArmorGear.Sub> one = SubReroll.reroll(p, e, 1);
        h.assertTrue(one != null && one.size() == 4 && one.get(0).value() == 5 && one.get(2).value() == 7 && one.get(3).value() == 8, "only line 2 changes " + one);
        h.assertTrue(Inv.count(p, SubReroll.mat()) == 3, "one thread used");
        h.assertTrue(WeaponData.subs(Inv.get(p, 3)).get(1).value() == 6, "not written before choosing");
        h.assertTrue(SubReroll.take(p, e, one) && WeaponData.subs(Inv.get(p, 3)).equals(one), "written after choosing");
        h.assertTrue(SubReroll.reroll(p, e, 1) == null, "stale entry (gear changed) is refused");
        SubReroll.Entry e2 = SubReroll.entries(p).stream().filter(x -> x.loc() == 3).findFirst().orElse(null);
        List<ArmorGear.Sub> all = SubReroll.reroll(p, e2, -1);
        h.assertTrue(all != null && all.size() == 4 && Inv.count(p, SubReroll.mat()) == 1, "all lines for two threads " + all);
        h.assertTrue(SubReroll.reroll(p, e2, -1) == null && Inv.count(p, SubReroll.mat()) == 1, "one thread is not enough for all");
        LOG.info("[baldr-test] OK sub re-roll (one line · all · refused when short or moved)");
        Forms.HEADLESS.remove(p.getUUID());
        h.getLevel().getServer().getPlayerList().remove(p);
        h.succeed();
    }

    /** 등장 · 패턴 일곱 · 일식 · 한밤 · 새벽 */
    @GameTest(environment = "mmorpg:baldr", maxTicks = 1900)
    public void baldrFight(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 0, hold);
        ServerPlayer p1 = player(h);
        RpgNidhoggTests.put(p1, a, 0, 14);
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.assertTrue(enc != null, "summoned");
        h.runAfterDelay(63, () -> {
            h.assertTrue("fight".equals(enc.state) && enc.boss != null && enc.immune && enc.cast != null && "arrive".equals(enc.cast.id), "rises (immune) " + enc.state);
            h.assertTrue(BossBaldr.mem(enc).raid && BossBaldr.timeLeft(enc, Tasks.now()) > 14000, "raid fight · 12 minutes");
        });
        int t0 = 60 + BossBaldr.ARRIVE + 6;
        h.runAfterDelay(t0, () -> {
            h.assertTrue(!enc.immune && enc.cast == null, "fight after arriving");
            calm(enc);
        });
        int[] t = {t0 + 2};
        for (String id : List.of("slam", "sweep", "tiles", "rays", "gaze")) {
            int from = t[0];
            h.runAfterDelay(from, () -> {
                calm(enc);
                Vec3 f = BossBaldr.feetOf(enc);
                at(p1, new Vec3(f.x, a.y, f.z + 14));
                BossBaldr.forceNext = id;
            });
            h.runAfterDelay(from + 3, () -> h.assertTrue(enc.cast != null && id.equals(enc.cast.id), id + " cast " + (enc.cast == null ? null : enc.cast.id)));
            if (id.equals("gaze")) h.runAfterDelay(from + 40, () -> {
                BossBaldr.M m = BossBaldr.mem(enc);
                h.assertTrue(m.gaze != null && m.gaze.beam != null && p1.getUUID().equals(m.gaze.who), "the eye follows the only fighter");
            });
            t[0] += id.equals("gaze") ? 96 : 66;
        }
        int ph2 = t[0];
        h.runAfterDelay(ph2, () -> {
            calm(enc);
            // 한 방이 아무리 커도 페이즈를 건너뛰지 않음
            Bosses.Hurt big = Bosses.module(KEY).hurt(enc, p1, enc.boss.getMaxHealth() * 2, null);
            h.assertTrue(big != null && enc.boss.getHealth() - big.amount() >= enc.boss.getMaxHealth() * 0.49, "one blow cannot skip a phase " + big);
            enc.boss.setHealth(enc.boss.getMaxHealth() * 0.59F);
            Bosses.module(KEY).afterHurt(enc, p1, 1, enc.boss.getHealth());
            h.assertTrue(BossBaldr.mem(enc).pending == 2, "60% → eclipse pending");
        });
        h.runAfterDelay(ph2 + 4, () -> h.assertTrue(enc.cast != null && "awaken".equals(enc.cast.id) && enc.immune, "eclipse " + (enc.cast == null ? null : enc.cast.id)));
        h.runAfterDelay(ph2 + 4 + 86, () -> {
            BossBaldr.M m = BossBaldr.mem(enc);
            h.assertTrue(m.phase == 2 && !enc.immune && enc.cdMult < 1, "phase 2 " + m.phase);
            calm(enc);
            BossBaldr.forceNext = "hands";
        });
        h.runAfterDelay(ph2 + 94, () -> {
            h.assertTrue(enc.cast != null && "hands".equals(enc.cast.id), "void hands");
            calm(enc);
            BossBaldr.forceNext = "pull";
        });
        h.runAfterDelay(ph2 + 140, () -> {
            h.assertTrue(enc.cast != null && "pull".equals(enc.cast.id) && BossBaldr.mem(enc).pullUntil > Tasks.now(), "swallowing sun pulls");
            calm(enc);
            enc.boss.setHealth(enc.boss.getMaxHealth() * 0.24F);
            Bosses.module(KEY).afterHurt(enc, p1, 1, enc.boss.getHealth());
            h.assertTrue(BossBaldr.mem(enc).pending == 3, "25% → midnight pending");
        });
        int ph3 = ph2 + 144;
        h.runAfterDelay(ph3, () -> h.assertTrue(enc.cast != null && "nightfall".equals(enc.cast.id), "midnight " + (enc.cast == null ? null : enc.cast.id)));
        h.runAfterDelay(ph3 + 78 + 30 + 52, () -> {
            BossBaldr.M m = BossBaldr.mem(enc);
            h.assertTrue(m.phase == 3 && !m.dark.isEmpty(), "floor tiles go dark " + m.dark.size());
            int cells = BossBaldr.cells(enc).size();
            h.assertTrue(m.dark.size() <= cells * 0.5, "half the floor at most " + m.dark.size() + "/" + cells);
            for (BossBaldr.Dark x : m.dark) for (BossBaldr.Dark y : m.dark) h.assertTrue(x == y || Math.abs(x.i() - y.i()) + Math.abs(x.j() - y.j()) != 1, "neighbours stay safe");
            calm(enc);
            m.darkNext = FAR;
            RpgNidhoggTests.put(p1, a, 0, 20);
            // 마지막 일격: 체력 1 에서 멈추고 「새벽」
            enc.boss.setHealth(500F);
            enc.boss.hurtServer(level, p1.damageSources().playerAttack(p1), 5000F);
        });
        int fin = ph3 + 163;
        h.runAfterDelay(fin, () -> {
            BossBaldr.M m = BossBaldr.mem(enc);
            h.assertTrue(m.ending && enc.alive && enc.boss.isAlive() && enc.boss.getHealth() >= 1 && enc.immune && "fight".equals(enc.state), "the last blow starts the dawn " + enc.boss.getHealth());
        });
        h.runAfterDelay(fin + BaldrStory.FINALE + 10, () -> {
            h.assertTrue(!enc.alive || !"fight".equals(enc.state), "dawn → defeated " + enc.state);
            h.assertTrue(BossCooldowns.leftSec(p1, KEY) > 0 && Cosmetics.owns(p1, "title_dawn"), "weekly lock · title after the scene");
            LOG.info("[baldr-test] OK fight (5 patterns · eclipse · hands · pull · midnight · dawn)");
            RpgNidhoggTests.finish(h, level, a, hold, p1);
        });
    }

    /** 협동 여섯 (두 사람) */
    @GameTest(environment = "mmorpg:baldr_more", maxTicks = 2400)
    public void baldrCoops(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] hold = new String[1];
        Arena.Altar a = field(level, 1, hold);
        ServerPlayer p1 = player(h);
        ServerPlayer p2 = player(h);
        RpgNidhoggTests.put(p1, a, 2, 14);
        RpgNidhoggTests.put(p2, a, -2, 14);
        Parties.testParty(p1, p2);
        Map<java.util.UUID, ServerPlayer> who = new HashMap<>(Map.of(p1.getUUID(), p1, p2.getUUID(), p2));
        Bosses.Enc enc = Bosses.summon(a, p1);
        h.assertTrue(enc != null, "summoned");
        Obj coop = Arena.BOSSES.obj(KEY).obj("coop");
        int t0 = 60 + BossBaldr.ARRIVE + 8;
        // 1) 맹세
        h.runAfterDelay(t0, () -> {
            calm(enc);
            BossBaldr.forceNext = "oath";
        });
        h.runAfterDelay(t0 + 3, () -> {
            BaldrActs.S s = BossBaldr.mem(enc).acts;
            h.assertTrue(s.oath != null && s.oath.posts.size() == 2 && enc.immune, "oath: a pillar each · invulnerable");
            BaldrActs.Post mine = s.oath.posts.stream().filter(q -> p1.getUUID().equals(q.who)).findFirst().orElseThrow();
            BaldrActs.propHit(enc, mine.prop, p2);
            h.assertTrue(mine.hits == 0, "someone else's pillar does not break");
        });
        int need = (int) coop.obj("oath").num("hits");
        for (int i = 0; i < need; i++) {
            h.runAfterDelay(t0 + 6 + i * 4, () -> {
                BaldrActs.S s = BossBaldr.mem(enc).acts;
                if (s.oath != null) for (BaldrActs.Post q : List.copyOf(s.oath.posts)) BaldrActs.propHit(enc, q.prop, who.get(q.who));
            });
        }
        int t1 = t0 + 6 + need * 4 + 4;
        h.runAfterDelay(t1, () -> {
            BossBaldr.M m = BossBaldr.mem(enc);
            h.assertTrue(m.acts.oath == null && !enc.immune && m.staggerUntil > Tasks.now() && m.acts.won == 1, "all pillars open → kneels · won " + m.acts.won);
            calm(enc);
            BossBaldr.forceNext = "mirror";
        });
        // 2) 빛 잇기: 번호 차례로 한 줄에
        int hold60 = (int) coop.obj("mirror").num("hold");
        for (int i = 3; i < hold60 + 20; i += 2) {
            h.runAfterDelay(t1 + i, () -> {
                BaldrActs.Mirror r = BossBaldr.mem(enc).acts.mirror;
                if (r == null) return;
                Vec3 f = BossBaldr.feetOf(enc);
                Vec3 d = new Vec3(r.seal.x - f.x, 0, r.seal.z - f.z);
                for (int k = 0; k < r.order.size(); k++) at(who.get(r.order.get(k)), new Vec3(f.x + d.x * (k + 1) / (r.order.size() + 1.0), a.y, f.z + d.z * (k + 1) / (r.order.size() + 1.0)));
            });
        }
        int t2 = t1 + hold60 + 40;
        h.runAfterDelay(t2, () -> {
            BossBaldr.M m = BossBaldr.mem(enc);
            h.assertTrue(m.acts.mirror == null && m.acts.won == 2, "light reached the seal · won " + m.acts.won);
            calm(enc);
            BossBaldr.forceNext = "noon";
        });
        // 3) 정오: 끝까지 서 있는 기둥의 그림자에
        int noon = (int) coop.obj("noon").num("time");
        h.runAfterDelay(t2 + 4, () -> h.assertTrue(BossBaldr.mem(enc).acts.noon != null && BossBaldr.mem(enc).acts.noon.shades.size() == 4, "four pillars"));
        h.runAfterDelay(t2 + noon - 16, () -> {
            BaldrActs.Noon o = BossBaldr.mem(enc).acts.noon;
            h.assertTrue(o != null && o.shades.size() == 2, "two crumbled " + (o == null ? null : o.shades.size()));
            at(p1, o.shades.get(0).mid);
            at(p2, o.shades.get(1).mid);
        });
        int t3 = t2 + noon + 12;
        h.runAfterDelay(t3, () -> {
            BossBaldr.M m = BossBaldr.mem(enc);
            h.assertTrue(m.acts.noon == null && m.acts.won == 3, "both in the shade · won " + m.acts.won);
            calm(enc);
            BossBaldr.forceNext = "ship";
        });
        // 4) 장례선: 둘이 밀면 다가옴
        double[] s0 = {0};
        h.runAfterDelay(t3 + 4, () -> {
            BaldrActs.Ship sh = BossBaldr.mem(enc).acts.ship;
            h.assertTrue(sh != null, "ship");
            s0[0] = sh.s;
            Vec3 z = BaldrActs.zoneAt(enc, sh, coop.obj("ship"));
            at(p1, z);
            at(p2, z);
        });
        h.runAfterDelay(t3 + 24, () -> {
            BaldrActs.Ship sh = BossBaldr.mem(enc).acts.ship;
            h.assertTrue(sh != null && sh.s < s0[0] - 1.2, "two push " + (sh == null ? null : sh.s));
            sh.s = coop.obj("ship").num("to") + 0.05;
            Vec3 z = BaldrActs.zoneAt(enc, sh, coop.obj("ship"));
            at(p1, z);
            at(p2, z);
        });
        int t4 = t3 + 34;
        h.runAfterDelay(t4, () -> {
            BossBaldr.M m = BossBaldr.mem(enc);
            h.assertTrue(m.acts.ship == null && m.acts.won == 4, "the ship rams him · won " + m.acts.won);
            calm(enc);
            BossBaldr.forceNext = "hodr";
        });
        // 5) 회드: 보스를 사이에 둔 사람을 노림 → 꿰뚫림
        int aim = 30 + (int) coop.obj("hodr").num("aim");
        for (int i = 3; i < aim; i += 2) {
            int k = i;
            h.runAfterDelay(t4 + i, () -> {
                BaldrActs.Hodr o = BossBaldr.mem(enc).acts.hodr;
                if (o == null) return;
                Vec3 f = BossBaldr.feetOf(enc);
                Vec3 d = new Vec3(f.x - o.at.x, 0, f.z - o.at.z).normalize();
                at(p1, new Vec3(f.x + d.x * 12, a.y, f.z + d.z * 12).add(0, 0, k % 4 == 1 ? 0.5 : 0));
                at(p2, new Vec3(f.x + d.x * 15, a.y, f.z + d.z * 15));
            });
        }
        int t5 = t4 + aim + 22;
        h.runAfterDelay(t5, () -> {
            BossBaldr.M m = BossBaldr.mem(enc);
            h.assertTrue(m.acts.hodr == null && m.acts.pierced == 1, "the branch pierces him " + m.acts.pierced);
            calm(enc);
            BossBaldr.forceNext = "rings";
        });
        // 6) 금고리: 첫 물결의 고리 둘을 한 사람씩
        h.runAfterDelay(t5 + 32, () -> {
            BaldrActs.Rings r = BossBaldr.mem(enc).acts.rings;
            h.assertTrue(r != null && r.rings.size() == 2, "two rings roll in " + (r == null ? null : r.rings.size()));
            Vec3 f = BossBaldr.feetOf(enc);
            ServerPlayer[] ps = {p1, p2};
            for (int i = 0; i < 2; i++) {
                BaldrActs.Ring g = r.rings.get(i);
                at(ps[i], new Vec3(f.x + g.dir.x * (g.r - 2), a.y, f.z + g.dir.z * (g.r - 2)));
            }
        });
        h.runAfterDelay(t5 + 60, () -> {
            BaldrActs.S s = BossBaldr.mem(enc).acts;
            h.assertTrue(s.caught == 2 && s.rings != null && s.rings.hot.size() == 2, "each caught one · both hot " + s.caught);
            BaldrActs.clear(enc);
            calm(enc);
            // 돌림: 하나씩
            s.coopNext = Tasks.now();
            s.bag.clear();
            h.assertTrue(BaldrActs.coopPick(enc, Tasks.now()) && BaldrActs.coopActive(enc) && !BaldrActs.coopPick(enc, Tasks.now()), "rotation: one at a time (" + s.last + ")");
            BaldrActs.clear(enc);
            LOG.info("[baldr-test] OK co-op (oath · mirror · noon · ship · hodr · rings · rotation)");
            Parties.testLeave(p1);
            Parties.testLeave(p2);
            RpgNidhoggTests.finish(h, level, a, hold, p1, p2);
        });
    }

    /** 전당: 네 단계 · 바닥 줄 = 6칸 바둑판 · 모든 블록이 자바로 풀림 · 해바닥의 이웃 칸은 번갈아 */
    @GameTest(environment = "mmorpg:baldr", maxTicks = 20)
    public void sunHallPlan(GameTestHelper h) {
        Obj ar = Arena.BOSSES.obj(KEY).obj("arena");
        int radius = (int) ar.num("radius");
        int margin = (int) ar.num("margin");
        ArenaThemes.Plan plan = ArenaThemes.arenaPlan(KEY, 123, 120, -456);
        h.assertTrue(plan != null && plan.stages().size() == 4, "four stages");
        Map<BlockPos, String> floor = new HashMap<>();
        Set<String> blocks = new HashSet<>();
        int far = 0;
        for (ArenaThemes.StageOps st : ArenaThemes.planOps(123, 120, -456, radius + margin, plan)) {
            for (ArenaThemes.Op op : st.ops()) {
                ArenaBlocks.state(op.block(), op.states());
                blocks.add(op.block());
                if (Math.hypot(op.x() - 123, op.z() + 456) > radius + 3) far++;
                if (op.y() == 119) for (int x = op.x(); x <= op.x2(); x++) for (int z = op.z(); z <= op.z2(); z++) floor.put(new BlockPos(x - 123, 0, z + 456), op.block());
            }
        }
        h.assertTrue(ArenaBlocks.problems().isEmpty(), "unmapped " + ArenaBlocks.problems());
        int tile = (int) Arena.BOSSES.obj(KEY).num("tile");
        int holes = 0;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (Math.hypot(dx, dz) > radius) continue;
                String b = floor.get(new BlockPos(dx, 0, dz));
                if (b == null) {
                    holes++;
                    continue;
                }
                boolean line = Math.floorMod(dx, tile) == 0 || Math.floorMod(dz, tile) == 0;
                boolean lineBlock = b.endsWith("yellow_terracotta") || b.endsWith("purple_concrete") || b.endsWith("froglight");
                h.assertTrue(!line || lineBlock, "a line every " + tile + " blocks " + dx + " " + dz + " " + b);
            }
        }
        h.assertTrue(holes == 0, "no holes inside the circle " + holes);
        h.assertTrue(far > 1000 && blocks.contains("minecraft:gold_block") && blocks.contains("minecraft:blue_terracotta"), "pillars · gate · eaten side " + far);
        for (int mode = 0; mode < 5; mode++) {
            int on = 0;
            for (int i = -6; i < 6; i++) for (int j = -6; j < 6; j++) {
                h.assertTrue(BossBaldr.burns(mode, 0, i, j) != BossBaldr.burns(mode, 1, i, j), "the next wave burns the other tiles");
                if (BossBaldr.burns(mode, 0, i, j)) on++;
            }
            h.assertTrue(on >= 60 && on <= 84, "about half the tiles " + mode + " " + on);
        }
        h.assertTrue(Chunky.inSquare(new Vec3(3, 0, 0), Vec3.ZERO, new Vec3(1, 0, 0), 6, 2, 0) && !Chunky.inSquare(new Vec3(0, 0, 3), Vec3.ZERO, new Vec3(1, 0, 0), 6, 2, 0), "square test");
        h.assertTrue(Rules.get().root().objOrNull("REROLL") != null, "re-roll rule");
        LOG.info("[baldr-test] OK sun hall ({} blocks beyond the circle · grid of {})", far, tile);
        h.succeed();
    }

    /** 무대의 빛: 빛 계산이 사라진 청크 (어두운 기둥) 를 찾아 다시 밝힘 */
    @GameTest(maxTicks = 1600)
    public void stageLightIsRepaired(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = new BlockPos(43_008 - 3, 200, 41_003); // 청크 경계 (43,008) 에서 서쪽으로 셋째 칸
        Vec3 c = Vec3.atCenterOf(at);
        String hold = mmorpg.fabric.boss.Ticking.holdArea(level, c, 20, "t");
        // 빛은 다른 스레드가 계산 — 시험 기계가 느리면 늦으므로 (2027-01-02 CI 53275628092) 정한 틱이 아니라 될 때까지 기다림
        int[] stage = new int[1];
        long[] mark = new long[1];
        net.minecraft.world.level.LightLayer block = net.minecraft.world.level.LightLayer.BLOCK;
        h.onEachTick(() -> {
            if (stage[0] > 3 || !mmorpg.fabric.boss.Ticking.areaLoaded(level, c, 20)) return;
            long now = h.getTick();
            long t = now - mark[0];
            if (stage[0] == 0) {
                stage[0] = 1;
                mark[0] = now;
                level.setBlock(at, net.minecraft.world.level.block.Blocks.SEA_LANTERN.defaultBlockState(), 2);
                return;
            }
            if (stage[0] == 1 && t >= 30 && t % 10 == 0) {
                boolean lit = StageLight.dark(level, c, 20, 180, 220).isEmpty() && level.getBrightness(block, at.east(5)) == 10;
                h.assertTrue(lit || t < 400, "lit " + level.getBrightness(block, at.east(5)));
                if (!lit) return;
                // 두 청크의 빛을 지움 (내려간 청크가 빛 계산을 잃은 것처럼)
                for (BlockPos p : List.of(at, at.east(8))) {
                    level.getChunkSource().getLightEngine().queueSectionData(block, net.minecraft.core.SectionPos.of(p), new net.minecraft.world.level.chunk.DataLayer());
                }
                stage[0] = 2;
                mark[0] = now;
                return;
            }
            if (stage[0] == 2 && t >= 40 && t % 10 == 0) {
                int near = level.getBrightness(block, at.east());
                int n = near < 14 ? StageLight.repair(level, c, 20, 180, 220) : 0;
                h.assertTrue(n > 0 || t < 400, "the lost light is found " + n + " · " + near);
                if (n <= 0) return;
                stage[0] = 3;
                mark[0] = now;
                return;
            }
            if (stage[0] == 3 && t % 10 == 0) {
                int left = StageLight.dark(level, c, 20, 180, 220).size();
                int near = level.getBrightness(block, at.east());
                int across = level.getBrightness(block, at.east(5));
                boolean back = left == 0 && near == 14 && across == 10;
                if (!back && t < 600) {
                    if (t % 40 == 0) StageLight.repair(level, c, 20, 180, 220);
                    return;
                }
                level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                mmorpg.fabric.boss.Ticking.releaseArea(hold);
                stage[0] = 4;
                h.assertTrue(back, "light is back: " + near + " · " + across + ", " + left + " dark spots left");
                LOG.info("[baldr-test] OK stage light repaired");
                h.succeed();
            }
        });
    }
}
