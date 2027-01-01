package mmorpg.fabric.test;

import java.lang.reflect.Method;
import java.util.List;
import mmorpg.core.Motions;
import mmorpg.core.Runes;
import mmorpg.core.SlashColors;
import mmorpg.core.SwingLooks;
import mmorpg.core.Weapon;
import mmorpg.core.WeaponConcepts;
import mmorpg.core.Weapons;
import mmorpg.fabric.BasicSlash;
import mmorpg.fabric.Fx;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgItems;
import mmorpg.fabric.RpgPlayers;
import mmorpg.fabric.Slash;
import mmorpg.fabric.SwingArea;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.cosmetic.CosmeticDefs;
import mmorpg.fabric.cosmetic.Cosmetics;
import mmorpg.fabric.job.JobSystem;
import mmorpg.fabric.job.JobTraits;
import mmorpg.fabric.motion.MotionNet;
import mmorpg.fabric.motion.MotionSystem;
import mmorpg.fabric.motion.SwingLook;
import mmorpg.fabric.rune.RuneCast;
import mmorpg.fabric.rune.RuneStrike;
import mmorpg.fabric.vanilla.VanillaCosmetics;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * 0.38.0 동작 게임 시험 (서버): 평타 연타 단계 (칼 가로 → 세로 → 회전 → 다시 가로, comboWindow 를 넘기면 처음, 클라이언트가 보낸 단계를 씀 · 범위 밖 단계는 무시,
 * 원거리 무기는 없음), 구르기 (재사용 대기 · 날기 중 막힘 · 둘레에 알림), 스킬 동작 (무기 스킬 · 룬 → MOTION.skills 의 동작을 알림).
 * 0.39.0 참격 범위 피해 (가로 베기 = 앞 부채꼴 — 옆 · 뒤는 안 맞음, 회전 베기 = 둘레, 낫은 120°, 허공을 베어도 범위 안 적은 100%, 조준한 적은 한 번만),
 * 평타 사이 (네트워크 입력 — 8틱 안 두 번째는 받지 않음, 같은 누름의 공격 패킷 하나는 받음), 공격 대기 없음 (충전과 상관없이 · 바로 다시 쳐도 온전한 피해).
 * 0.40.0 참격 궤적: 범위 거리 = 무기 궤적이 닿는 곳 (칼 희귀 2.3칸 · 낫 고귀 3.3칸 — MOTION.area.reach), 가로 베기 160°.
 * 0.42.0 창 연타: 찌르기 (앞 줄 4칸) → 가로 휘두르기 (앞 160° · 궤적이 닿는 곳).
 * 0.41.0 평타 강화 모습: 평타 강화 룬 · 직업 평타 태세가 범위를 넓힘 (날 세우기 × 1.15 · 사신 현신 5칸), '평타 N번' 은 휘두를 때마다 1번 (마지막 번의 범위 적도),
 * 가르기 부채꼴은 같은 휘두르기에 맞은 적을 다시 베지 않음, 평타 알림에 모습, 활 · 완드 색은 평타 강화 룬만.
 * 2027-01-01 평타 색 (SlashColors): 2차 전직 전 = 든 무기의 색, 2차 직업 = 몸통 직업 색 · 날 끝 든 무기의 색, 평타 강화 모습 = 몸통만 그 색 — 참격 판 · 활 · 완드.
 */
public final class RpgMotionTests {
    static final String ENV = "mmorpg:motion";

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer sp = h.makeMockServerPlayerInLevel();
        try {
            Method m = ServerGamePacketListenerImpl.class.getDeclaredMethod("markClientLoaded");
            m.setAccessible(true);
            m.invoke(sp.connection);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cannot mark mock player loaded", e);
        }
        sp.setGameMode(GameType.SURVIVAL);
        Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
        sp.snapTo(at.x, at.y, at.z, 0F, 0F);
        sp.setYHeadRot(0F);
        RpgPlayers.onJoin(sp);
        MotionSystem.forget(sp.getUUID());
        return sp;
    }

    private static void done(GameTestHelper h, ServerPlayer sp) {
        RpgCombat.forceCrit = null;
        MotionSystem.forget(sp.getUUID());
        h.getLevel().getServer().getPlayerList().remove(sp);
        h.succeed();
    }

    private static void floor(GameTestHelper h) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    private static Husk dummy(GameTestHelper h, double x, double y, double z) {
        Husk m = TestDummies.make(h.spawnWithNoFreeWill(EntityTypes.HUSK, (float) x, (float) y, (float) z));
        m.setYRot(180F);
        m.setYHeadRot(180F);
        m.setYBodyRot(180F);
        m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 60, 0, false, false));
        return m;
    }

    private static void hold(ServerPlayer sp, Weapon w) {
        if (sp.experienceLevel < w.level()) {
            sp.setExperienceLevels(w.level());
            RpgPlayers.checkLevelUp(sp);
        }
        for (String s : List.of("str", "dex", "int", "vit")) RpgPlayers.setStat(sp, s, 150);
        sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RpgItems.byId(w.id())));
    }

    // ------------------------------------------------------------ 연타 단계

    @GameTest(environment = ENV, maxTicks = 80)
    public void comboSteps(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        Weapon sword = Weapons.weaponFrom("sword", 20, "rare");
        Weapon lance = Weapons.weaponFrom("lance", 20, "rare");
        Weapon bow = Weapons.weaponFrom("bow", 20, "rare");
        hold(sp, lance);
        // 연타 단계는 창 (찌르기 → 가로 휘두르기 — 회전 없음). 2026-11-14 칼은 왼쪽 → 오른쪽 가로 베기 하나 (사용자 "검사 평타 그냥 왼쪽에서 오른쪽으로 베는 걸로")
        String[] want = {"thrust", "lance_sweep", "thrust", "lance_sweep"};
        for (int i = 0; i < want.length; i++) {
            int n = i;
            h.runAfterDelay(2 + i * 3, () -> {
                MotionSystem.Swing s = MotionSystem.swung(sp, lance);
                h.assertTrue(s != null && s.motion().equals(want[n]) && s.step() == n % 2 + 1, "swing " + n + " " + s);
                h.assertTrue(want[n].equals(MotionSystem.lastSent(sp)), "sent " + MotionSystem.lastSent(sp));
                h.assertFalse(MotionSystem.spinNow(sp), "no spin " + n);
                // 공속 (민첩 150 → ×2) 만큼 몸 동작도 빠르게 (Motions.playSpeed — ×1.5)
                float ps = MotionSystem.lastSentSpeed(sp);
                h.assertTrue(Math.abs(ps - Motions.playSpeed(2.0)) < 1e-4, "swing play speed " + ps);
            });
        }
        // 2단 뒤에는 1단 · comboWindow 를 넘기면 처음
        h.runAfterDelay(15, () -> h.assertTrue(MotionSystem.swung(sp, lance).step() == 1, "after step 2 → 1"));
        h.runAfterDelay(15 + Motions.comboWindow() + 1, () -> {
            h.assertTrue(MotionSystem.swung(sp, lance).step() == 1, "window passed → 1");
            h.assertFalse(MotionSystem.spinNow(sp), "no spin");
        });
        // 클라이언트가 보낸 단계 (공격보다 먼저 옴) — 범위 밖은 무시
        h.runAfterDelay(45, () -> {
            MotionSystem.testRequest(sp, "basic", 2, 0);
            MotionSystem.Swing s = MotionSystem.swung(sp, lance);
            h.assertTrue(s.motion().equals("lance_sweep") && s.step() == 2, "client step 2 → lance_sweep " + s);
            MotionSystem.testRequest(sp, "basic", 3, 0);
            h.assertTrue(MotionSystem.swung(sp, lance).step() == 1, "bad client step ignored (2 → 1)");
        });
        // 칼: 오른쪽 → 왼쪽 (1단) · 왼쪽 → 오른쪽 (2단) 가로 베기 · 세로 베기 (3단 — 2026-11-26 사용자 "검 가로 우에서부터 베기 가로 좌에서부터 베기 세로 베기 순으로")
        h.runAfterDelay(48, () -> {
            hold(sp, sword);
            String[] sw = {"slash_h", "slash_hb", "slash_v", "slash_h"};
            for (int i = 0; i < sw.length; i++) {
                MotionSystem.Swing s = MotionSystem.swung(sp, sword);
                h.assertTrue(s != null && s.motion().equals(sw[i]) && s.step() == i % 3 + 1, "sword swing " + i + " = " + sw[i] + " " + s);
            }
            MotionSystem.testRequest(sp, "basic", 2, 0);
            h.assertTrue(MotionSystem.swung(sp, sword).motion().equals("slash_hb"), "sword: client step 2 → slash_hb");
            MotionSystem.testRequest(sp, "basic", 3, 0);
            h.assertTrue(MotionSystem.swung(sp, sword).motion().equals("slash_v"), "sword: client step 3 → slash_v");
        });
        h.runAfterDelay(52, () -> {
            h.assertTrue(MotionSystem.swung(sp, bow) == null, "bow: no combo");
            h.assertTrue(MotionSystem.swung(sp, null) == null, "bare hand: no combo");
            done(h, sp);
        });
    }

    // ------------------------------------------------------------ 0.39.0 참격 범위 피해

    /** 평타 한 번의 온전한 피해 (치명타 없이 · 직업 없음) */
    private static double full(ServerPlayer sp, Weapon w) {
        return w.damage() * RpgCombat.powerOf(sp, w);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) <= 1e-3 + Math.abs(b) * 1e-4;
    }

    /** 평타 한 번 (치명타면 × 치명타 배율 — 함께 도는 다른 시험이 RpgCombat.forceCrit 를 풀 수 있어 둘 다 맞는 것으로) */
    private static boolean oneHit(double v, ServerPlayer sp, Weapon w) {
        double f = full(sp, w);
        return near(v, f) || near(v, f * RpgCombat.critMultOf(sp, w)); // 2026-12-05 3판: + 민첩 치명타 피해
    }

    @GameTest(environment = ENV, maxTicks = 60)
    public void slashAreaFrontArcBothWays(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        Weapon w = Weapons.weaponFrom("sword", 20, "rare");
        hold(sp, w);
        Husk a = dummy(h, 1.5, 2, 3.5); // 앞 2칸 (조준한 적)
        Husk e = dummy(h, 3.0, 2, 3.5); // 앞 왼쪽 비스듬히 (약 37° · 2.5칸) — 가로 베기 부채꼴 안
        Husk b = dummy(h, 1.5, 2, 0.6); // 뒤 0.9칸
        Husk c = dummy(h, 3.6, 2, 1.5); // 옆 2.1칸 (90°)
        Husk d = dummy(h, 6.4, 2, 5.6); // 6.4칸 — 밖
        RpgCombat.forceCrit = false;
        double[] main = new double[2];
        double[] eHit = new double[1];
        h.runAfterDelay(2, () -> {
            MotionSystem.testRequest(sp, "basic", 1, 0);
            sp.attack(a);
            main[0] = TestDummies.dealt(a);
            h.assertTrue(oneHit(main[0], sp, w), "slash_h aimed hit full " + main[0] + " vs " + full(sp, w));
            h.assertTrue("slash_h".equals(MotionSystem.lastSent(sp)), "sword step 1 = slash_h (right → left) " + MotionSystem.lastSent(sp));
            h.assertTrue(TestDummies.dealt(e) == 0, "area lands one tick later (after the aimed hit)");
        });
        h.runAfterDelay(4, () -> {
            eHit[0] = TestDummies.dealt(e);
            h.assertTrue(oneHit(eHit[0], sp, w), "slash_h arc: front-left 100% " + eHit[0] + " vs " + full(sp, w));
            h.assertTrue(near(TestDummies.dealt(a), main[0]), "aimed target hit once " + TestDummies.dealt(a));
            h.assertTrue(TestDummies.dealt(b) == 0 && TestDummies.dealt(c) == 0 && TestDummies.dealt(d) == 0,
                    "slash_h: behind · side · far not hit " + TestDummies.dealt(b) + " " + TestDummies.dealt(c) + " " + TestDummies.dealt(d));
            h.assertTrue(SwingArea.lastCount(sp) == 1, "one area victim " + SwingArea.lastCount(sp));
        });
        // 칼 2타 = 왼쪽 → 오른쪽 가로 베기 (2026-11-26 차례: 오른쪽 → 왼쪽 · 왼쪽 → 오른쪽 · 세로): 같은 앞 부채꼴 — 앞 왼쪽은 다시 100%,
        // 뒤 · 옆 · 먼 적은 그대로 0
        h.runAfterDelay(16, () -> {
            MotionSystem.testRequest(sp, "basic", 2, 0);
            sp.attack(a);
            main[1] = TestDummies.dealt(a) - main[0];
            h.assertTrue(oneHit(main[1], sp, w), "slash_hb aimed hit full " + main[1] + " vs " + full(sp, w));
            h.assertTrue("slash_hb".equals(MotionSystem.lastSent(sp)), "step 2 = slash_hb (left → right) " + MotionSystem.lastSent(sp));
        });
        h.runAfterDelay(18, () -> {
            h.assertTrue(oneHit(TestDummies.dealt(e) - eHit[0], sp, w), "slash_hb arc: front-left again " + (TestDummies.dealt(e) - eHit[0]));
            h.assertTrue(TestDummies.dealt(b) == 0 && TestDummies.dealt(c) == 0 && TestDummies.dealt(d) == 0,
                    "slash_hb: behind · side · far not hit " + TestDummies.dealt(b) + " " + TestDummies.dealt(c) + " " + TestDummies.dealt(d));
            done(h, sp);
        });
    }

    @GameTest(environment = ENV, maxTicks = 60)
    public void scytheAreaIsWide(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        Weapon w = Weapons.weaponFrom("scythe", 20, "noble");
        hold(sp, w);
        Husk a = dummy(h, 1.5, 2, 3.5);
        // 앞 왼쪽 45° · 3.96칸 — 칼 범위 (희귀 2.3 × 1.35 = 3.1칸 + 몸 반폭 0.3) 밖, 낫 범위 (고귀 3.3 × 1.35 = 4.46칸 + 0.3) 안 (2026-11-27 평타 범위 × 1.35)
        Husk b = dummy(h, 4.3, 2, 4.3);
        Husk c = dummy(h, 1.5, 2, 0.6); // 뒤
        RpgCombat.forceCrit = false;
        double[] main = new double[1];
        h.runAfterDelay(2, () -> {
            MotionSystem.testRequest(sp, "basic", 1, 0);
            sp.attack(a);
            main[0] = TestDummies.dealt(a);
            h.assertTrue(main[0] > 0, "scythe aimed hit " + main[0]);
        });
        h.runAfterDelay(4, () -> {
            h.assertTrue(oneHit(TestDummies.dealt(b), sp, w), "scythe reach 4.46: far side 100% " + TestDummies.dealt(b) + " vs " + full(sp, w));
            h.assertTrue(TestDummies.dealt(c) == 0, "scythe: behind not hit");
            // 같은 자리의 적은 칼 (희귀 — 3.1칸) 로는 범위 밖
            hold(sp, Weapons.weaponFrom("sword", 20, "rare"));
            h.assertTrue(SwingArea.testTargets(sp, "slash_h").stream().noneMatch(x -> x == b), "sword (3.1) does not reach it");
            h.assertTrue(SwingArea.testTargets(sp, "slash_h").stream().anyMatch(x -> x == a), "sword reaches the front one");
            done(h, sp);
        });
    }

    @GameTest(environment = ENV, maxTicks = 60)
    public void airSwingHitsAreaAndGate(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        Weapon w = Weapons.weaponFrom("sword", 20, "rare");
        hold(sp, w);
        Husk a = dummy(h, 1.5, 2, 3.5); // 앞 2칸
        Husk e = dummy(h, 3.0, 2, 3.5); // 앞 왼쪽
        Husk b = dummy(h, 1.5, 2, 0.6); // 뒤
        RpgCombat.forceCrit = false;
        long[] t0 = new long[1];
        h.runAfterDelay(2, () -> {
            h.assertTrue(Slash.admit(sp, false), "first swing admitted");
            Slash.onPunch(sp); // 허공 휘두르기 (조준한 몹 없음)
            t0[0] = Tasks.now();
            MotionSystem.Swing s = MotionSystem.last(sp);
            h.assertTrue(s != null && s.tick() == t0[0] && s.motion().equals("slash_h"), "air swing registered (2026-11-26 sword step 1 = slash_h) " + s);
            // 같은 틱 (같은 누름) 의 공격 패킷 하나는 받음 → 그 적은 범위에서 빠지고 바닐라 공격으로 한 번
            h.assertTrue(Slash.admit(sp, true), "same press: one attack packet admitted");
            sp.attack(a);
            h.assertFalse(Slash.admit(sp, true), "second attack packet in the same press refused");
            h.assertFalse(Slash.admit(sp, false), "punch again in the same tick ignored");
        });
        h.runAfterDelay(4, () -> {
            double main = TestDummies.dealt(a);
            h.assertTrue(oneHit(main, sp, w), "aimed (after the punch) hit once, full " + main + " vs " + full(sp, w));
            h.assertTrue(oneHit(TestDummies.dealt(e), sp, w), "air swing area: front-left 100% " + TestDummies.dealt(e));
            h.assertTrue(TestDummies.dealt(b) == 0, "behind not hit");
            h.assertFalse(Slash.admit(sp, true) || Slash.admit(sp, false), "2 ticks later: too early");
        });
        // 2026-11-14 평타 사이 = 공속 (민첩 150 → ×2: 16 → 8틱, 서버 여유 2틱)
        int gap = Motions.serverInterval(RpgCombat.attackSpeed.applyAsDouble(sp));
        h.assertTrue(gap == Motions.serverInterval(2.0), "server interval at dex 150 " + gap);
        h.runAfterDelay(2 + gap - 1, () -> h.assertFalse(Slash.admit(sp, true), "interval − 1: too early"));
        h.runAfterDelay(2 + gap, () -> {
            h.assertTrue(Slash.admit(sp, true) && Slash.admit(sp, false), "after the interval: admitted");
            done(h, sp);
        });
    }

    // ------------------------------------------------------------ 2026-11-14 민첩 = 공속 · 기본 평타 참격 판

    @GameTest(environment = ENV, maxTicks = 60)
    public void dexAttackSpeed(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        Weapon sword = Weapons.weaponFrom("sword", 20, "rare");
        Weapon bow = Weapons.weaponFrom("bow", 20, "rare");
        hold(sp, sword);
        h.runAfterDelay(2, () -> {
            for (int[] c : new int[][] {{0, 16}, {50, 11}, {100, 8}, {150, 8}}) {
                RpgPlayers.setStat(sp, "dex", c[0]);
                double spd = RpgCombat.attackSpeed.applyAsDouble(sp);
                h.assertTrue(Math.abs(spd - mmorpg.core.AttackSpeed.speedOf(c[0])) < 1e-9, "dex " + c[0] + " speed " + spd);
                h.assertTrue(Motions.attackInterval(spd) == c[1], "dex " + c[0] + " interval " + Motions.attackInterval(spd));
            }
            // 활 (희귀 20렙 — 요구 민첩 53): 재사용 대기 = 20 × 1.6 ÷ 공속 (민첩 80 → ×1.8 → 18틱)
            RpgPlayers.setStat(sp, "dex", 80);
            sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RpgItems.byId(bow.id())));
        });
        h.runAfterDelay(4, () -> {
            ItemStack st = sp.getMainHandItem();
            RpgCombat.fireRanged(sp, st, bow, null);
            h.assertTrue(RpgCombat.rangedCooldownLeft(sp, bow) > 0 && !sp.getCooldowns().isOnCooldown(st),
                    "bow cooldown started (server RANGED_READY — item cooldown only on the client, so right click still reaches the server)");
            // 재사용 18틱 (예전 바탕 20틱 · 민첩 0 이면 32틱) — 시험 사람은 아이템 재사용 대기가 흐르지 않아 서버가 정한 값을 봄
            h.assertTrue(RpgCombat.lastRangedCd == 18, "bow cooldown 18 ticks at dex 80 " + RpgCombat.lastRangedCd);
            RpgPlayers.setStat(sp, "dex", 60); // 공속 ×1.6 → 32 ÷ 1.6 = 20 (예전과 같음)
        });
        h.runAfterDelay(4 + 22, () -> {
            RpgCombat.fireRanged(sp, sp.getMainHandItem(), bow, null);
            h.assertTrue(RpgCombat.lastRangedCd == 20, "bow cooldown 20 ticks at dex 60 " + RpgCombat.lastRangedCd);
            done(h, sp);
        });
    }

    /**
     * 2026-11-27 활 · 완드 평타의 3인칭 몸 동작 (사용자 "활하고 완드는 알아서 만들어봐"): 활 = bow_basic (공속 빠르기 — 쏠 때마다), 완드 = wand_basic (시전 틱이
     * 정해져 빠르기 1 — 시전을 시작할 때 한 번, 시전 중에 다시 눌러도 다시 보내지 않음). 1인칭 무기 프레임은 VanillaFirstPerson.basic 이 따로
     */
    @GameTest(environment = ENV, maxTicks = 40)
    public void rangedBasicMotions(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        Weapon bow = Weapons.weaponFrom("bow", 20, "rare");
        Weapon wand = Weapons.weaponFrom("wand", 20, "rare");
        hold(sp, bow); // 레벨 20 · 스탯 150 (요구 레벨 · 스탯 — 모자라면 쏘지 않음)
        h.runAfterDelay(2, () -> {
            RpgCombat.fireRanged(sp, sp.getMainHandItem(), bow, null);
            float want = (float) Motions.playSpeed(RpgCombat.attackSpeed.applyAsDouble(sp));
            h.assertTrue("bow_basic".equals(MotionSystem.lastSent(sp)) && Math.abs(MotionSystem.lastSentSpeed(sp) - want) < 1e-6,
                    "bow → bow_basic at the attack speed " + MotionSystem.lastSent(sp) + " " + MotionSystem.lastSentSpeed(sp) + " vs " + want);
            hold(sp, wand);
        });
        h.runAfterDelay(4, () -> {
            RpgCombat.fireRanged(sp, sp.getMainHandItem(), wand, null);
            h.assertTrue("wand_basic".equals(MotionSystem.lastSent(sp)) && MotionSystem.lastSentSpeed(sp) == 1F,
                    "wand → wand_basic at speed 1 " + MotionSystem.lastSent(sp) + " " + MotionSystem.lastSentSpeed(sp));
        });
        h.runAfterDelay(4 + 12, () -> done(h, sp));
    }

    @GameTest(environment = ENV, maxTicks = 80)
    public void basicSlashCards(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        Weapon sword = Weapons.weaponFrom("sword", 20, "rare");
        Weapon gs = Weapons.weaponFrom("greatsword", 40, "transcend"); // 마검은 초월만
        hold(sp, sword);
        int[] n0 = new int[1];
        int gap = Motions.attackInterval(2.0) + 1;
        h.runAfterDelay(2, () -> {
            n0[0] = mmorpg.fabric.BasicSlash.spawned;
            Slash.onPunch(sp); // 2026-11-26 칼 1타 = 오른쪽 → 왼쪽 가로 베기 (허공 — 거울이 아닌 그림)
            // 땅과 나란한 판 (둘레 사람 · 3인칭) + 위아래 옅은 겹 둘 + 1인칭 판 (사용자 "가로로 평행하게 베는 걸로 하자 대각선 별로다")
            h.assertTrue(mmorpg.fabric.BasicSlash.lastCards == 4 && mmorpg.fabric.BasicSlash.spawned == n0[0] + 4
                    && mmorpg.fabric.BasicSlash.lastModel.equals("slash_basic"),
                    "slash_h → a flat card + 2 layers (others · 3rd person) + a flat card (1st person) " + mmorpg.fabric.BasicSlash.lastModel + " "
                    + mmorpg.fabric.BasicSlash.lastCards);
            Double reach = Motions.reach("sword", sword.gradeIndex());
            // 2026-11-26 사용자 "참격은 더 크게": 휘두름 판 반지름 = 궤적 거리 × BASIC_SLASH.scale
            double sc = slashScale();
            h.assertTrue(sc > 1 && reach != null && Math.abs(mmorpg.fabric.BasicSlash.lastRadius - reach * sc) < 1e-6, "radius = sword reach × scale "
                    + mmorpg.fabric.BasicSlash.lastRadius);
            // 공속 ×2 → 동작 ×1.5: 휘두름 구간 (0.3 ~ 0.74 × 6틱 — 2026-11-26 휘두름 끝을 늦춤) ÷ sweepShare 0.3 (2026-11-15 잔상 조금 천천히 — 예전 0.4)
            int ticks = Motions.playTicks(9, Motions.playSpeed(2.0));
            double life = Math.max(0.42, (0.74 - 0.3) * ticks / 20.0 / 0.3); // 2026-11-15 minLife 0.42초
            h.assertTrue(Math.abs(mmorpg.fabric.BasicSlash.lastLife - life) < 1e-3, "life follows the play speed " + mmorpg.fabric.BasicSlash.lastLife + " vs " + life);
            // 2026-11-18 축복의 길: 평타마다 스킬급 연출 (BasicFx) — 칼 1타는 마무리가 아님
            h.assertTrue(Boolean.FALSE.equals(mmorpg.fabric.job.BasicFx.lastFinisher(sp)), "sword step 1 → skill-grade fx, not a finisher");
        });
        h.runAfterDelay(2 + gap, () -> {
            // 2026-11-26 사용자 "모든 평타 때릴때마다 왜 세로 베기 파란색 나오냐 없애고": 평타 연출에 직업 묶음 눈앞 베기 (1인칭 초승달 · 남에게 세운 반달 판) 없음
            h.assertTrue(mmorpg.fabric.job.CommonSkills.eyeSlashesOf(sp) == 0, "no job eye slash on a basic attack " + mmorpg.fabric.job.CommonSkills.eyeSlashesOf(sp));
            n0[0] = mmorpg.fabric.BasicSlash.spawned;
            Slash.onPunch(sp); // 2타 = 왼쪽 → 오른쪽 (거울 그림 · 같은 누운 판 + 겹 둘)
            h.assertTrue(mmorpg.fabric.BasicSlash.spawned == n0[0] + 4 && mmorpg.fabric.BasicSlash.lastModel.equals("slash_basic_l"),
                    "slash_hb → the mirrored (left → right) card " + mmorpg.fabric.BasicSlash.lastModel);
            h.assertTrue(Boolean.FALSE.equals(mmorpg.fabric.job.BasicFx.lastFinisher(sp)), "sword step 2 → not a finisher (3 steps now)");
        });
        h.runAfterDelay(2 + 2 * gap, () -> {
            n0[0] = mmorpg.fabric.BasicSlash.spawned;
            Slash.onPunch(sp); // 3타 = 세로 베기
            // 2026-11-27 사용자 "세로 베기들 다 전방 일자로 베는거 맞음? 왜 1인칭은 왼쪽으로 가 있지?": 둘레 사람 · 3인칭 = 몸 앞뒤로 선 판 (면이 옆을 봄) + 옆 겹 둘,
            // 1인칭 = 볼록한 왼쪽을 메우게 판 가운데를 오른쪽으로 (반달 가운데가 눈앞 가운데 줄)
            h.assertTrue(mmorpg.fabric.BasicSlash.spawned == n0[0] + 4 && mmorpg.fabric.BasicSlash.lastCards == 4
                    && mmorpg.fabric.BasicSlash.lastModel.equals("slash_basic") && "slash_v".equals(MotionSystem.lastSent(sp)),
                    "slash_v → a side card + 2 side layers (others) + a 1st person card " + mmorpg.fabric.BasicSlash.lastModel + " "
                    + mmorpg.fabric.BasicSlash.lastCards + " " + MotionSystem.lastSent(sp));
            double yaw = Math.toRadians(sp.getYRot());
            net.minecraft.world.phys.Vec3 right = new net.minecraft.world.phys.Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
            h.assertTrue(Math.abs(Math.abs(mmorpg.fabric.BasicSlash.lastFace.dot(right)) - 1) < 1e-6, "vertical slash card stands front-to-back (faces sideways) "
                    + mmorpg.fabric.BasicSlash.lastFace);
            double want = mmorpg.fabric.BasicSlash.lastRadius * 0.3 * 0.85;
            h.assertTrue(Math.abs(mmorpg.fabric.BasicSlash.lastFpCenterSide - want) < 1e-6, "1st person card shifted right so the arc runs down the middle "
                    + mmorpg.fabric.BasicSlash.lastFpCenterSide + " vs " + want);
            h.assertTrue(Boolean.TRUE.equals(mmorpg.fabric.job.BasicFx.lastFinisher(sp)), "sword step 3 (last of the combo) → finisher fx");
            hold(sp, gs);
        });
        h.runAfterDelay(4 + 3 * gap + Motions.comboWindow(), () -> {
            h.assertTrue(mmorpg.fabric.job.CommonSkills.eyeSlashesOf(sp) == 0, "still no job eye slash " + mmorpg.fabric.job.CommonSkills.eyeSlashesOf(sp));
            n0[0] = mmorpg.fabric.BasicSlash.spawned;
            Slash.onPunch(sp); // 마검 가로 베기 — 광역 (두꺼운 띠 · 4.1칸)
            h.assertTrue(mmorpg.fabric.BasicSlash.lastModel.equals("slash_basic_w") && Math.abs(mmorpg.fabric.BasicSlash.lastRadius - 4.1 * slashScale()) < 1e-6,
                    "greatsword → thick wide card " + mmorpg.fabric.BasicSlash.lastModel + " " + mmorpg.fabric.BasicSlash.lastRadius);
            done(h, sp);
        });
    }

    /**
     * 2026-11-14 2판: 궤적이 없는 창 찌르기 · 방패 밀치기도 판 (slash_thrust 4칸 · slash_bash 2.6칸 — 예전 빛줄기 · 흰 고리 대신), 판이 나간 휘두르기가 맞힌 적에 맞은 자리 섬광
     */
    @GameTest(environment = ENV, maxTicks = 60)
    public void thrustBashCardsAndSpark(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        Weapon lance = Weapons.weaponFrom("lance", 20, "rare");
        Weapon shield = Weapons.weaponFrom("shield", 20, "rare");
        hold(sp, lance);
        Husk a = dummy(h, 1.5, 2, 3.5);
        int[] n0 = new int[2];
        int[] muted = new int[1];
        h.runAfterDelay(2, () -> {
            n0[0] = mmorpg.fabric.BasicSlash.spawned;
            n0[1] = mmorpg.fabric.BasicSlash.sparks;
            muted[0] = mmorpg.fabric.AttackMute.muted;
            MotionSystem.testRequest(sp, "basic", 1, 0);
            sp.attack(a); // 창 1타 = 찌르기
            h.assertTrue(mmorpg.fabric.BasicSlash.spawned == n0[0] + 2 && mmorpg.fabric.BasicSlash.lastModel.equals("slash_thrust")
                    && Math.abs(mmorpg.fabric.BasicSlash.lastRadius - 4.0 * slashScale()) < 1e-6, "lance thrust → slash_thrust 4 × scale (2026-11-27) " + mmorpg.fabric.BasicSlash.lastModel + " "
                    + mmorpg.fabric.BasicSlash.lastRadius);
            // 2026-11-26 사용자 "피격시 나오는 이펙트를 지워" (평타): 맞은 자리 섬광 없음 · "마크 파티클은 최소한으로": 바닐라 피해 하트 (Player.attack) 를 막음
            h.assertTrue(TestDummies.dealt(a) > 0 && mmorpg.fabric.BasicSlash.sparks == n0[1], "no hit spark on the thrust hit " + mmorpg.fabric.BasicSlash.sparks);
            h.assertTrue(!mmorpg.fabric.AttackMute.active(), "attack mute ends with the attack");
            // 바닐라 피해 하트는 깎인 체력만큼이라 체력을 채우는 시험 과녁 (TestDummies) 에는 나오지 않음 → 근접 공격 안처럼 begin 뒤 바닐라와 같은 호출로 막히는지
            net.minecraft.server.level.ServerLevel lv = h.getLevel();
            int m0 = mmorpg.fabric.AttackMute.muted;
            int p0 = mmorpg.fabric.AttackMute.mutedPackets;
            mmorpg.fabric.AttackMute.begin();
            try {
                lv.sendParticles(net.minecraft.core.particles.ParticleTypes.DAMAGE_INDICATOR, a.getX(), a.getY(0.5), a.getZ(), 6, 0.1, 0.0, 0.1, 0.2);
                lv.sendParticles(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK, a.getX(), a.getY(0.5), a.getZ(), 0, 0.0, 0.0, 0.0, 0.0);
            } finally {
                mmorpg.fabric.AttackMute.end();
            }
            int m1 = mmorpg.fabric.AttackMute.muted;
            mmorpg.fabric.Mmorpg.LOG.info("[attack-mute] muted {} (packets {}) by the attack {}", m1 - m0, mmorpg.fabric.AttackMute.mutedPackets - p0, m0 - muted[0]);
            h.assertTrue(m1 >= m0 + 2, "vanilla damage-indicator · sweep particles inside a melee attack are muted " + (m1 - m0));
            // 2026-12-04 사용자 "마크 때릴때 어두운 하트 나오는거 없앨거임": 피해 하트는 근접 공격 밖에서도 늘 막음, 다른 바닐라 파티클은 공격 밖이면 그대로
            lv.sendParticles(net.minecraft.core.particles.ParticleTypes.DAMAGE_INDICATOR, a.getX(), a.getY(0.5), a.getZ(), 1, 0.1, 0.0, 0.1, 0.2);
            h.assertTrue(mmorpg.fabric.AttackMute.muted == m1 + 1, "damage indicator muted even outside an attack " + (mmorpg.fabric.AttackMute.muted - m1));
            int m2 = mmorpg.fabric.AttackMute.muted;
            lv.sendParticles(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK, a.getX(), a.getY(0.5), a.getZ(), 0, 0.0, 0.0, 0.0, 0.0);
            h.assertTrue(mmorpg.fabric.AttackMute.muted == m2, "other vanilla particles outside an attack are not muted");
            hold(sp, shield);
        });
        h.runAfterDelay(4 + Motions.attackInterval(1.0) + Motions.comboWindow(), () -> {
            n0[0] = mmorpg.fabric.BasicSlash.spawned;
            Slash.onPunch(sp); // 방패 밀치기 (허공 — 누운 판이라 위아래 겹 둘도)
            h.assertTrue(mmorpg.fabric.BasicSlash.spawned == n0[0] + 4 && mmorpg.fabric.BasicSlash.lastModel.equals("slash_bash")
                    && Math.abs(mmorpg.fabric.BasicSlash.lastRadius - 2.6 * slashScale()) < 1e-6, "shield bash → slash_bash 2.6 × scale " + mmorpg.fabric.BasicSlash.lastModel + " "
                    + mmorpg.fabric.BasicSlash.lastRadius);
            done(h, sp);
        });
    }

    @GameTest(environment = ENV, maxTicks = 40)
    public void noAttackCooldownFullDamage(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        Weapon w = Weapons.weaponFrom("sword", 20, "rare");
        hold(sp, w);
        Husk a = dummy(h, 1.5, 2, 3.5);
        RpgCombat.forceCrit = false;
        double[] first = new double[1];
        h.runAfterDelay(2, () -> {
            ItemStack held = sp.getMainHandItem();
            h.assertTrue(held.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers().stream()
                    .anyMatch(m -> m.attribute().equals(Attributes.ATTACK_SPEED) && m.modifier().amount() >= 90), "weapon attack speed +96 (no vanilla cooldown)");
            sp.resetAttackStrengthTicker(); // 바로 앞에 친 것처럼 (예전에는 충전 0 → 20%)
            sp.attack(a);
            first[0] = TestDummies.dealt(a);
            h.assertTrue(oneHit(first[0], sp, w), "full damage right after a reset " + first[0] + " vs " + full(sp, w));
        });
        h.runAfterDelay(3, () -> {
            // 1틱 뒤 다시 (몹의 연속 피해 막기 시간 안) — 예전에는 막히거나 차이만
            sp.attack(a);
            h.assertTrue(oneHit(TestDummies.dealt(a) - first[0], sp, w), "second hit 1 tick later also full " + (TestDummies.dealt(a) - first[0]));
            done(h, sp);
        });
    }

    // ------------------------------------------------------------ 0.42.0 창: 찌르기 → 가로 휘두르기

    /**
     * 창 연타 = 찌르기 → 가로 휘두르기 (2타 번갈아). 찌르기는 앞 줄 5.4칸 (4 × 1.35 — 옆 적은 못 맞힘 · 5.3칸 앞 적은 맞음), 가로 휘두르기는 앞 160° · 궤적이 닿는
     * 3.55 × 1.35 = 4.79칸 (희귀 — 옆 3칸 적은 맞음 · 5.3칸 앞 적은 못 맞힘)
     */
    @GameTest(environment = ENV, maxTicks = 60)
    public void lanceThrustThenSweep(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        Weapon w = Weapons.weaponFrom("lance", 20, "rare");
        hold(sp, w);
        Husk a = dummy(h, 1.5, 2, 3.5); // 앞 2칸 (조준)
        Husk side = dummy(h, 4.5, 2, 2.5); // 앞 1칸 · 왼쪽 3칸 — 휘두르기만
        Husk far = dummy(h, 1.5, 2, 6.8); // 앞 5.3칸 — 찌르기만 (2026-11-27 × 1.35: 찌르기 줄 5.4칸 안, 휘두르기 3.55 × 1.35 = 4.79 + 0.3 밖)
        RpgCombat.forceCrit = false;
        double[] seen = new double[2];
        h.runAfterDelay(2, () -> {
            h.assertTrue(Motions.combo("lance").equals(List.of("thrust", "lance_sweep")), "lance combo " + Motions.combo("lance"));
            List<net.minecraft.world.entity.LivingEntity> th = SwingArea.testTargets(sp, "thrust");
            List<net.minecraft.world.entity.LivingEntity> sw = SwingArea.testTargets(sp, "lance_sweep");
            h.assertTrue(th.contains(far) && !th.contains(side), "thrust: the line ahead (far yes · side no)");
            h.assertTrue(sw.contains(side) && !sw.contains(far), "sweep: the arc (side yes · far no)");
            MotionSystem.testRequest(sp, "basic", 1, 0);
            sp.attack(a);
            h.assertTrue("thrust".equals(MotionSystem.lastSent(sp)), "1st = thrust " + MotionSystem.lastSent(sp));
        });
        h.runAfterDelay(4, () -> {
            h.assertTrue(oneHit(TestDummies.dealt(far), sp, w) && TestDummies.dealt(side) == 0, "thrust: far 100% · side 0 — " + TestDummies.dealt(far) + " / "
                    + TestDummies.dealt(side));
            seen[0] = TestDummies.dealt(far);
            seen[1] = TestDummies.dealt(side);
            // 다음 평타 (연타 안) = 가로 휘두르기 (서버가 정함 — 클라이언트 단계 없이)
            MotionSystem.Swing s2 = MotionSystem.swung(sp, w);
            h.assertTrue(s2 != null && s2.motion().equals("lance_sweep") && s2.step() == 2, "2nd = sweep " + s2);
            MotionSystem.Swing s3 = MotionSystem.swung(sp, w);
            h.assertTrue(s3 != null && s3.motion().equals("thrust") && s3.step() == 1, "3rd = thrust again " + s3);
            MotionSystem.testRequest(sp, "basic", 2, 0);
            sp.attack(a);
            h.assertTrue("lance_sweep".equals(MotionSystem.lastSent(sp)), "sweep sent " + MotionSystem.lastSent(sp));
        });
        h.runAfterDelay(6, () -> {
            h.assertTrue(oneHit(TestDummies.dealt(side) - seen[1], sp, w), "sweep: side 100% " + (TestDummies.dealt(side) - seen[1]));
            h.assertTrue(TestDummies.dealt(far) == seen[0], "sweep: far untouched " + (TestDummies.dealt(far) - seen[0]));
            done(h, sp);
        });
    }

    // ------------------------------------------------------------ 0.41.0 평타 강화 모습 (범위 · 휘두를 때마다 1번 · 둘레에 알림)

    /** 평타 한 번 + 더한 피해 add (치명타면 평타만 × 치명타 배율 — 더한 피해는 치명타 뒤에 더함) */
    private static boolean oneHitPlus(double v, ServerPlayer sp, Weapon w, double add) {
        double f = full(sp, w);
        return near(v, f + add) || near(v, f * RpgCombat.critMultOf(sp, w) + add);
    }

    /**
     * 날 세우기 (평타 강화 — 범위 × 1.15 · 평타 3번): 걸기 전에는 3.65칸 적이 범위 밖 → 걸면 안, 한 번 휘둘러 셋을 맞혀도 1번만 씀 (더한 피해는 셋 모두),
     * 마지막 번의 휘두르기는 범위 적 (1틱 뒤) 도 더한 피해, 다 쓰면 모습 · 범위가 돌아옴. 평타 동작 알림에 모습 (빛 색 · 배율) 이 실림
     */
    @GameTest(environment = ENV, maxTicks = 100)
    public void strikeLookWidensAndCountsPerSwing(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        Weapon w = Weapons.weaponFrom("sword", 20, "rare");
        hold(sp, w);
        Husk a = dummy(h, 1.5, 2, 3.5); // 앞 2칸 (조준)
        Husk e = dummy(h, 3.0, 2, 3.5); // 앞 왼쪽 2.5칸 — 보통 범위 안
        Husk g = dummy(h, 1.5, 2, 5.15); // 앞 3.65칸 — 보통 (2.3 × 1.35 = 3.105 + 몸 반폭 0.3) 밖, × 1.15 (3.57 + 0.3) 안 (2026-11-27 평타 범위 × 1.35)
        List<Husk> all = List.of(a, e, g);
        RpgCombat.forceCrit = false;
        Runes.Rune r = Runes.parseRune("rpg:rune_strike_common");
        double[] bonus = new double[1];
        double[] seen = new double[3];
        Runnable mark = () -> {
            for (int i = 0; i < 3; i++) seen[i] = TestDummies.dealt(all.get(i));
        };
        java.util.function.IntToDoubleFunction got = i -> TestDummies.dealt(all.get(i)) - seen[i];
        h.runAfterDelay(2, () -> {
            h.assertTrue(SwingArea.testTargets(sp, "slash_h").stream().noneMatch(x -> x == g), "no buff: 3.65 out of reach");
            h.assertTrue(SwingLook.testKey(sp) == null, "no look yet");
            h.assertTrue(RuneCast.castRune(sp, r, false), "cast 날 세우기");
            bonus[0] = RuneCast.power(sp, "strike") * r.def().num("bonus") * Runes.damageScale(r); // 0.50.0 범위 보정 (평타에 덧붙임 — 날 세우기 단일 +15% · 가르기 좁은 범위 +8%)
            h.assertTrue("edgeHone".equals(SwingLook.testKey(sp)), "look " + SwingLook.testKey(sp));
            h.assertTrue(SwingArea.testTargets(sp, "slash_h").stream().anyMatch(x -> x == g), "buff: 3.65 within x1.15");
            h.assertTrue(RuneStrike.testLeft(sp, "common") == 3, "3 left " + RuneStrike.testLeft(sp, "common"));
            MotionSystem.testRequest(sp, "basic", 1, 0);
            sp.attack(a);
            MotionNet.Look sent = MotionSystem.lastSentLook(sp);
            h.assertTrue(sent.glow() == SwingLooks.pack(SwingLooks.of("edgeHone").glow()) && Math.abs(sent.scale() - 1.15F) < 1e-6,
                    "look sent with the swing " + sent);
            // 2026-11-27 사용자 "평타강화도 배율로 키우자": 참격 판도 범위와 같은 × 1.15
            Double rch = Motions.reach("sword", w.gradeIndex());
            h.assertTrue(rch != null && Math.abs(mmorpg.fabric.BasicSlash.lastLookScale - 1.15) < 1e-6
                    && Math.abs(mmorpg.fabric.BasicSlash.lastRadius - rch * slashScale() * 1.15) < 1e-6,
                    "card × look 1.15 " + mmorpg.fabric.BasicSlash.lastRadius + " look " + mmorpg.fabric.BasicSlash.lastLookScale);
        });
        h.runAfterDelay(4, () -> {
            for (int i = 0; i < 3; i++) {
                h.assertTrue(oneHitPlus(got.applyAsDouble(i), sp, w, bonus[0]), "swing 1: basic + strike on each (" + i + ") " + got.applyAsDouble(i) + " vs "
                        + (full(sp, w) + bonus[0]));
            }
            h.assertTrue(SwingArea.lastCount(sp) == 2, "two area victims " + SwingArea.lastCount(sp));
            h.assertTrue(RuneStrike.testLeft(sp, "common") == 2, "one swing (3 enemies) = one use → 2 left: " + RuneStrike.testLeft(sp, "common"));
            mark.run();
            MotionSystem.testRequest(sp, "basic", 1, 0);
            sp.attack(a);
        });
        h.runAfterDelay(6, () -> {
            h.assertTrue(RuneStrike.testLeft(sp, "common") == 1, "swing 2 → 1 left: " + RuneStrike.testLeft(sp, "common"));
            h.assertTrue(oneHitPlus(got.applyAsDouble(2), sp, w, bonus[0]), "swing 2: far one still in reach " + got.applyAsDouble(2));
            mark.run();
        });
        h.runAfterDelay(14, () -> {
            MotionSystem.testRequest(sp, "basic", 1, 0);
            sp.attack(a); // 마지막 번
            h.assertTrue(RuneStrike.testLeft(sp, "common") == 0, "last use: 0 (kept until the swing's area lands) " + RuneStrike.testLeft(sp, "common"));
        });
        h.runAfterDelay(16, () -> {
            for (int i = 0; i < 3; i++) {
                h.assertTrue(oneHitPlus(got.applyAsDouble(i), sp, w, bonus[0]), "last swing: area victims get the strike too (" + i + ") " + got.applyAsDouble(i));
            }
            mark.run();
        });
        h.runAfterDelay(20, () -> {
            h.assertTrue(RuneStrike.testLeft(sp, "common") == -1 && SwingLook.testKey(sp) == null, "used up → gone " + RuneStrike.testLeft(sp, "common"));
            h.assertTrue(SwingArea.testTargets(sp, "slash_h").stream().noneMatch(x -> x == g), "reach back to normal");
            MotionSystem.testRequest(sp, "basic", 1, 0);
            sp.attack(a);
            h.assertTrue(MotionSystem.lastSentLook(sp).none(), "no look on a plain swing " + MotionSystem.lastSentLook(sp));
            Double rch = Motions.reach("sword", w.gradeIndex());
            h.assertTrue(rch != null && mmorpg.fabric.BasicSlash.lastLookScale == 1 && Math.abs(mmorpg.fabric.BasicSlash.lastRadius - rch * slashScale()) < 1e-6,
                    "plain swing: card back to reach × scale " + mmorpg.fabric.BasicSlash.lastRadius);
        });
        h.runAfterDelay(22, () -> {
            h.assertTrue(oneHit(got.applyAsDouble(0), sp, w) && oneHit(got.applyAsDouble(1), sp, w) && got.applyAsDouble(2) == 0,
                    "plain swing: no strike, far one untouched " + got.applyAsDouble(0) + " " + got.applyAsDouble(1) + " " + got.applyAsDouble(2));
            done(h, sp);
        });
    }

    /** 가르기 (범위 × 1.4 · 부채꼴 반지름 5.4): 같은 휘두르기에 맞은 적 (조준 · 범위) 은 부채꼴이 다시 베지 않음, 범위 밖 부채꼴 안의 적만 부채꼴 피해 */
    @GameTest(environment = ENV, maxTicks = 60)
    public void cleaveConeSkipsSwingVictims(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        Weapon w = Weapons.weaponFrom("sword", 20, "rare");
        hold(sp, w);
        Husk a = dummy(h, 1.5, 2, 3.5); // 조준
        Husk e = dummy(h, 3.0, 2, 3.5); // 범위
        Husk f = dummy(h, 1.5, 2, 6.6); // 앞 5.1칸 — 범위 (2.3 × 1.35 × 1.4 = 4.35 + 0.3) 밖, 가르기 부채꼴 (반지름 5.4 — 2026-11-27 4 × 1.35) 안
        RpgCombat.forceCrit = false;
        Runes.Rune r = Runes.parseRune("rpg:rune_strike_noble");
        double[] bonus = new double[1];
        h.runAfterDelay(2, () -> {
            h.assertTrue(RuneCast.castRune(sp, r, false), "cast 가르기");
            bonus[0] = RuneCast.power(sp, "strike") * r.def().num("bonus") * Runes.damageScale(r); // 0.50.0 범위 보정 (평타에 덧붙임 — 날 세우기 단일 +15% · 가르기 좁은 범위 +8%)
            h.assertTrue(SwingArea.testTargets(sp, "slash_h").stream().noneMatch(x -> x == f), "5.1 beyond the widened reach");
            MotionSystem.testRequest(sp, "basic", 1, 0);
            sp.attack(a);
        });
        h.runAfterDelay(6, () -> {
            h.assertTrue(oneHitPlus(TestDummies.dealt(a), sp, w, bonus[0]), "aimed: one hit + strike (no cone) " + TestDummies.dealt(a) + " vs " + (full(sp, w) + bonus[0]));
            h.assertTrue(oneHitPlus(TestDummies.dealt(e), sp, w, bonus[0]), "area: one hit + strike (no cone) " + TestDummies.dealt(e));
            h.assertTrue(TestDummies.dealt(f) > 0 && !oneHitPlus(TestDummies.dealt(f), sp, w, bonus[0]), "cone only beyond the area " + TestDummies.dealt(f) + " (cleave "
                    + r.def().num("cleave") + " · dist " + String.format(java.util.Locale.ROOT, "%.2f", Math.hypot(f.getX() - sp.getX(), f.getZ() - sp.getZ()))
                    + " · in cone now " + mmorpg.fabric.rune.RuneKit.coneAround(sp, sp.position(), mmorpg.fabric.skill.Kit.facingOf(sp), r.def().num("cleave"),
                            r.def().num("cone")).contains(f) + " · last cone " + RuneStrike.lastCone + ")");
            h.assertTrue(RuneStrike.testLeft(sp, "noble") == r.def().num("hits") - 1, "one swing = one use " + RuneStrike.testLeft(sp, "noble"));
            RuneStrike.testClear(sp);
            done(h, sp);
        });
    }

    /** 직업 평타 태세: 사신 현신 (낫 — 범위 6.75칸), 명경지수 (칼만), 활 · 완드 색은 평타 강화 룬만 */
    @GameTest(environment = ENV, maxTicks = 40)
    public void jobStanceLooks(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        Weapon scythe = Weapons.weaponFrom("scythe", 20, "noble");
        hold(sp, scythe);
        Husk far = dummy(h, 1.5, 2, 6.6); // 앞 5.1칸 — 낫 고귀 (3.3 × 1.35 = 4.46 + 0.3) 밖, 사신 현신 6.75칸 안 (2026-11-27 × 1.35)
        h.runAfterDelay(2, () -> {
            h.assertTrue(SwingArea.testTargets(sp, "slash_h").stream().noneMatch(x -> x == far), "scythe 4.46: 5.1 out of reach");
            h.assertTrue(JobTraits.testStance(sp, "reaper", "reaper_avatar", 100), "reaper avatar on");
            h.assertTrue("reaper_avatar".equals(SwingLook.testKey(sp)), "look " + SwingLook.testKey(sp));
            h.assertTrue(SwingArea.testTargets(sp, "slash_h").stream().anyMatch(x -> x == far), "reaper avatar: 6.75 blocks");
            Slash.onPunch(sp); // 2026-11-27 사용자 "평타강화도 배율로 키우자": 낫 가로 베기 판도 6.75칸
            h.assertTrue(Math.abs(mmorpg.fabric.BasicSlash.lastRadius - 6.75) < 1e-6, "reaper avatar card 6.75 " + mmorpg.fabric.BasicSlash.lastRadius);
            h.assertTrue(SwingLook.shotColors(sp, scythe) == null, "job looks: melee only");
            hold(sp, Weapons.weaponFrom("sword", 20, "rare"));
            h.assertTrue(SwingLook.testKey(sp) == null, "reaper look: scythe only");
            h.assertTrue(JobTraits.testStance(sp, "swordsman", "swordsman_mirror", 100) && "swordsman_mirror".equals(SwingLook.testKey(sp)),
                    "mirror look " + SwingLook.testKey(sp));
            Weapon bow = Weapons.weaponFrom("bow", 20, "rare");
            hold(sp, bow);
            h.assertTrue(SwingLook.testKey(sp) == null && SwingLook.shotColors(sp, bow) == null, "mirror: not on a bow");
            h.assertTrue(RuneCast.castRune(sp, Runes.parseRune("rpg:rune_strike_noble"), false), "cast 가르기 (bow)");
            double[][] cs = SwingLook.shotColors(sp, bow);
            h.assertTrue(cs != null && SwingLooks.pack(cs[0]) == SwingLooks.pack(SwingLooks.of("cleave").glow()), "strike rune colors the bow shot");
            JobTraits.testEndStance(sp);
            RuneStrike.testClear(sp);
            h.assertTrue(SwingLook.testKey(sp) == null, "cleared");
            done(h, sp);
        });
    }

    // ------------------------------------------------------------ 2027-01-01 평타 색 (SlashColors — 카드 "섞기")

    /** 그 컨셉 무기 (가장 높은 단계) 를 든 직업 job ("" = 없음) */
    private static Weapon wear(ServerPlayer sp, String job, String type, String concept) {
        JobSystem.setJob(sp, job);
        Weapon w = Weapons.conceptWeapon(type, concept, WeaponConcepts.get(concept).maxLevel());
        hold(sp, w);
        return w;
    }

    private static boolean same(double[] a, double[] b) {
        return a != null && b != null && java.util.Arrays.equals(a, b);
    }

    private static String rgb(double[] c) {
        return java.util.Arrays.toString(c);
    }

    /**
     * 참격 판의 색: 전직 전 · 1차 검사 = 든 무기의 색 (무기를 바꾸면 바뀜), 소드마스터 = 몸통 소드마스터 색 · 날 끝 든 무기의 색 (무기를 바꾸면 날 끝만), 블러드 나이트 = 몸통이
     * 다른 색, 날 세우기 (평타 강화 룬) 동안 = 몸통만 그 색 · 날 끝은 무기 색, 도끼 (땅 충격까지) · 망치도. 무기 스킨을 꼈으면 무기 색 = 스킨의 색
     */
    @GameTest(environment = ENV, maxTicks = 100)
    public void slashColorsFollowJobAndWeapon(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        Husk a = dummy(h, 1.5, 2, 3.5);
        // {직업, 무기 종류, 컨셉}
        List<String[]> looks = List.of(new String[] {"", "sword", "bamboo"}, new String[] {"swordsman", "sword", "flame"}, new String[] {"swordmaster", "sword", "bamboo"},
                new String[] {"swordmaster", "sword", "tide"}, new String[] {"bloodknight", "sword", "tide"}, new String[] {"frostraider", "axe", "laevateinn"},
                new String[] {"darkknight", "hammer", "mistilteinn"}, new String[] {"trickster", "dagger", "rune"});
        double[][] glow = new double[looks.size()][];
        double[][] core = new double[looks.size()][];
        for (int i = 0; i < looks.size(); i++) {
            int k = i;
            String[] l = looks.get(i);
            h.runAfterDelay(2 + 4L * i, () -> {
                wear(sp, l[0], l[1], l[2]);
                int n0 = BasicSlash.spawned;
                sp.attack(a);
                glow[k] = BasicSlash.lastGlow;
                core[k] = BasicSlash.lastCore;
                h.assertTrue(BasicSlash.spawned > n0, String.join(" ", l) + " swing drew a card");
                boolean second = SlashColors.job(l[0]) != null;
                h.assertTrue(same(glow[k], second ? SlashColors.job(l[0]) : SlashColors.glow(l[2])), String.join(" ", l) + " body " + rgb(glow[k]));
                h.assertTrue(same(core[k], SlashColors.of(l[2], l[0]).core()), String.join(" ", l) + " edge " + rgb(core[k]));
                if (second) h.assertTrue(same(core[k], SlashColors.edge(l[2])), String.join(" ", l) + " edge = the weapon's color " + rgb(core[k]));
            });
        }
        int after = 2 + 4 * looks.size();
        h.runAfterDelay(after, () -> {
            h.assertTrue(!same(glow[0], glow[1]), "no second job: another weapon → another color");
            h.assertTrue(same(glow[2], glow[3]) && !same(core[2], core[3]), "sword master: same body, the edge follows the weapon");
            h.assertTrue(same(core[3], core[4]) && !same(glow[3], glow[4]), "same weapon: same edge, the body follows the job");
            // 평타 강화 룬: 몸통만 그 색
            wear(sp, "swordmaster", "sword", "tide");
            h.assertTrue(RuneCast.castRune(sp, Runes.parseRune("rpg:rune_strike_common"), false), "cast 날 세우기");
            sp.attack(a);
            h.assertTrue(same(BasicSlash.lastGlow, SwingLooks.of("edgeHone").glow()) && same(BasicSlash.lastCore, SlashColors.edge("tide")),
                    "strike rune: body = the rune's color, edge = the weapon's " + rgb(BasicSlash.lastGlow) + " " + rgb(BasicSlash.lastCore));
            RuneStrike.testClear(sp);
        });
        h.runAfterDelay(after + 4L, () -> {
            // 예전 조합 무기 (컨셉 없음): 1차까지는 무기 종류의 색 그대로
            JobSystem.setJob(sp, "swordsman");
            hold(sp, Weapons.weaponFrom("sword", 20, "rare"));
            sp.attack(a);
            List<Object> plain = Weapons.slashStyle("sword").list("glow");
            h.assertTrue(BasicSlash.lastGlow[0] == ((Number) plain.get(0)).doubleValue() && BasicSlash.lastGlow[1] == ((Number) plain.get(1)).doubleValue(),
                    "legacy weapon keeps the type's color " + rgb(BasicSlash.lastGlow));
        });
        // 무기 스킨을 꼈으면 보이는 스킨의 색 (2차 직업이면 날 끝에)
        h.runAfterDelay(after + 8L, () -> {
            for (var d : CosmeticDefs.of("weapon", null)) {
                SlashColors.Paint p = SlashColors.skin(d.id(), d.color());
                h.assertTrue(p != null && Math.max(p.edge()[0], Math.max(p.edge()[1], p.edge()[2])) > 0.95, "skin " + d.id() + " has a color with a bright edge");
            }
            wear(sp, "swordsman", "sword", "bamboo");
            Cosmetics.give(sp, "sakura_sword");
            h.assertTrue(Cosmetics.equip(sp, "sakura_sword") == null, "skin on");
            sp.attack(a);
            h.assertTrue(same(BasicSlash.lastGlow, CosmeticDefs.get("sakura_sword").color()), "skin: the visible weapon's color " + rgb(BasicSlash.lastGlow));
            // 싸우는 동안 남에게 보이는 몸 (뼈 몸) 의 주 손도 스킨을 든 모습 — 왼손은 원래 무기
            String main = VanillaCosmetics.testHandModel(sp, sp.getMainHandItem(), true);
            String off = VanillaCosmetics.testHandModel(sp, sp.getMainHandItem(), false);
            h.assertTrue(main.endsWith("/sword_skin_sakura") && !off.equals(main), "the fighting body holds the skin: main " + main + " · off " + off);
        });
        h.runAfterDelay(after + 12L, () -> {
            wear(sp, "darkknight", "hammer", "gold");
            sp.attack(a);
            SlashColors.Paint p = SlashColors.skin("sakura_sword", CosmeticDefs.get("sakura_sword").color());
            h.assertTrue(same(BasicSlash.lastGlow, SlashColors.job("darkknight")) && same(BasicSlash.lastCore, p.edge()), "skin + second job: the edge follows the skin "
                    + rgb(BasicSlash.lastCore));
            Cosmetics.clear(sp, "weapon", null);
            JobSystem.setJob(sp, "");
            done(h, sp);
        });
    }

    /** 활 · 완드 평타의 색: 전직 전 = 든 무기의 색, 아스널 킹 · 네크로맨서 = 빛줄기 (광선) 직업 색 · 심지 든 무기의 색, 평타 강화 룬이면 빛줄기만 그 색 */
    @GameTest(environment = ENV, maxTicks = 120)
    public void shotColorsFollowJobAndWeapon(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        Husk a = dummy(h, 1.5, 2, 6.0);
        h.runAfterDelay(2, () -> {
            Weapon w = wear(sp, "archer", "bow", "frost");
            RpgCombat.fireRanged(sp, sp.getMainHandItem(), w, a);
            h.assertTrue(same(Fx.lastShotGlow, SlashColors.glow("frost")) && same(Fx.lastShotCore, SlashColors.of("frost", null).core()), "bow, first job: the weapon's color "
                    + rgb(Fx.lastShotGlow));
        });
        h.runAfterDelay(28, () -> {
            Weapon w = wear(sp, "arsenalking", "bow", "frost");
            RpgCombat.fireRanged(sp, sp.getMainHandItem(), w, a);
            h.assertTrue(same(Fx.lastShotGlow, SlashColors.job("arsenalking")) && same(Fx.lastShotCore, SlashColors.edge("frost")), "bow, second job: job color with the weapon's core "
                    + rgb(Fx.lastShotGlow) + " " + rgb(Fx.lastShotCore));
        });
        h.runAfterDelay(54, () -> {
            Weapon w = wear(sp, "necromancer", "wand", "void");
            Fx.lastShotGlow = null;
            RpgCombat.fireRanged(sp, sp.getMainHandItem(), w, a);
            h.assertTrue(Fx.lastShotGlow == null, "the wand casts first");
        });
        h.runAfterDelay(74, () -> {
            h.assertTrue(same(Fx.lastShotGlow, SlashColors.job("necromancer")) && same(Fx.lastShotCore, SlashColors.edge("void")), "wand beam: job color with the weapon's core "
                    + rgb(Fx.lastShotGlow) + " " + rgb(Fx.lastShotCore));
            Weapon w = wear(sp, "arsenalking", "bow", "frost");
            h.assertTrue(RuneCast.castRune(sp, Runes.parseRune("rpg:rune_strike_noble"), false), "cast 가르기 (bow)");
            RpgCombat.fireRanged(sp, sp.getMainHandItem(), w, a);
            h.assertTrue(same(Fx.lastShotGlow, SwingLooks.of("cleave").glow()) && same(Fx.lastShotCore, SlashColors.edgeOn(SwingLooks.of("cleave").glow(), SlashColors.edge("frost"))),
                    "strike rune: the shot's body only " + rgb(Fx.lastShotGlow) + " " + rgb(Fx.lastShotCore));
            RuneStrike.testClear(sp);
            JobSystem.setJob(sp, "");
            done(h, sp);
        });
    }

    // ------------------------------------------------------------ 구르기

    @GameTest(environment = ENV, maxTicks = 60)
    public void rollRules(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        long[] t0 = new long[1];
        h.runAfterDelay(2, () -> {
            h.assertTrue(MotionSystem.canRoll(sp), "can roll");
            MotionSystem.testRequest(sp, "roll", 0, 90F);
            t0[0] = MotionSystem.lastRoll(sp);
            h.assertTrue(t0[0] == Tasks.now() && "roll".equals(MotionSystem.lastSent(sp)), "rolled " + t0[0]);
            h.assertFalse(MotionSystem.canRoll(sp), "cooldown");
        });
        h.runAfterDelay(8, () -> {
            MotionSystem.testRequest(sp, "roll", 0, 90F);
            h.assertTrue(MotionSystem.lastRoll(sp) == t0[0], "second roll in cooldown ignored");
        });
        h.runAfterDelay(2 + Motions.rollCooldown(), () -> {
            sp.getAbilities().flying = true;
            h.assertFalse(MotionSystem.canRoll(sp), "flying: no roll");
            sp.getAbilities().flying = false;
            h.assertTrue(MotionSystem.canRoll(sp), "cooldown over");
            MotionSystem.testRequest(sp, "roll", 0, -90F);
            h.assertTrue(MotionSystem.lastRoll(sp) > t0[0], "rolled again");
            done(h, sp);
        });
    }

    // ------------------------------------------------------------ 스킬 동작

    @GameTest(environment = ENV, maxTicks = 40)
    public void skillMotionsSent(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        Weapon w = Weapons.weaponFrom("sword", 40, "hero");
        hold(sp, w);
        dummy(h, 1.5, 2, 6.5);
        // 2026-11-16 무기 스킬은 지움 — 룬 동작만
        h.runAfterDelay(6, () -> {
            Runes.Rune r = Runes.parseRune("rpg:rune_str_common"); // 대지 강타 — slam
            h.assertTrue(r != null, "rune");
            h.assertTrue(RuneCast.castRune(sp, r, false, 0), "rune cast");
            h.assertTrue(Motions.skillMotion("rune:" + r.def().str("fn")).equals(MotionSystem.lastSent(sp)), "rune motion " + MotionSystem.lastSent(sp));
            h.assertTrue("rn_ground_slam".equals(MotionSystem.lastSent(sp)), "0.46.0 rune's own motion " + MotionSystem.lastSent(sp));
            done(h, sp);
        });
    }

    /**
     * 0.46.0 룬마다 그 룬만의 동작 (사용자 "룬 쓸때 권왕 같은 애들은 실제로 펀치 모션 … 연막탄이면 실제로 연막 날리는거 같은 모션으로 … 나머지 룬 전부"):
     * 주먹 (연환권) · 소품 (연막 · 사슬 갈고리) · 등급마다 다른 정령 (물의 정령) · 두 손 내려찍기 (마검 해방) — 룬을 쓰면 그 동작이 나감
     */
    @GameTest(environment = ENV, maxTicks = 80)
    public void runeMotionsPerRune(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        hold(sp, Weapons.weaponFrom("sword", 40, "hero"));
        dummy(h, 1.5, 2, 4.5);
        String[][] cases = {{"rpg:rune_monk_common", "rn_chain_fist"}, {"rpg:rune_assassin_noble", "rn_smoke_bomb"}, {"rpg:rune_spirit_rare", "rn_spirit_water"},
            {"rpg:rune_spellblade_transcend", "rn_spellblade_release"}, {"rpg:rune_gladiator_common", "rn_chain_hook"}, {"rpg:rune_int_common", "rn_fireball"}};
        for (int i = 0; i < cases.length; i++) {
            String[] c = cases[i];
            h.runAfterDelay(2 + i * 8, () -> {
                Runes.Rune r = Runes.parseRune(c[0]);
                h.assertTrue(r != null, "rune " + c[0]);
                h.assertTrue(c[1].equals(Motions.runeSkillMotion(r.def().str("fn"), r.grade())), c[0] + " table " + Motions.runeSkillMotion(r.def().str("fn"), r.grade()));
                h.assertTrue(RuneCast.castRune(sp, r, false, 0), "cast " + c[0]);
                h.assertTrue(c[1].equals(MotionSystem.lastSent(sp)), c[0] + " motion " + MotionSystem.lastSent(sp));
            });
        }
        h.runAfterDelay(4 + cases.length * 8, () -> done(h, sp));
    }

    /**
     * 0.47.0 직업 스킬마다 그 스킬만의 동작 (jb_ — 사용자 "직업 스킬부터"): 파쇄격을 쓰면 jb_warrior_crush, 돌격은 jb_warrior_charge 로 달리다가 들이받은 뒤
     * 내려찍는 틱에 서버가 단계 동작 (warrior_charge:slam → jb_warrior_charge_slam) 을 다시 보냄
     */
    @GameTest(environment = ENV, maxTicks = 80)
    public void jobMotionsPerSkill(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        sp.setExperienceLevels(40);
        RpgPlayers.update(sp, mmorpg.fabric.RpgData.of(sp).withLvmax(40));
        RpgPlayers.setStat(sp, "str", 50);
        hold(sp, Weapons.weaponFrom("axe", 0, "common"));
        mmorpg.fabric.job.JobSystem.setJob(sp, "warrior");
        h.runAfterDelay(2, () -> {
            h.assertTrue("jb_warrior_crush".equals(Motions.skillMotion("warrior_crush")), "table " + Motions.skillMotion("warrior_crush"));
            int sent0 = mmorpg.fabric.Fx3d.sent;
            h.assertTrue(mmorpg.fabric.job.JobSkills.press(sp, 0), "crush cast");
            h.assertTrue("jb_warrior_crush".equals(MotionSystem.lastSent(sp)), "crush motion " + MotionSystem.lastSent(sp));
            // 0.47.0 효과 물체: 내리찍는 환영 도끼 (자루 끝을 쥐고 휘둘러 박혀 있음 — 한 몸) — 0.50.0 부터 같은 자리의 2D 도끼 판 (card_axe)
            h.assertTrue(mmorpg.fabric.Fx3d.sent >= sent0 + 1 && "card_axe".equals(mmorpg.fabric.Fx3d.lastModel), "crush 2d axe card " + (mmorpg.fabric.Fx3d.sent
                    - sent0) + " " + mmorpg.fabric.Fx3d.lastModel);
        });
        h.runAfterDelay(24, () -> {
            Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
            sp.snapTo(at.x, at.y, at.z, 0F, 0F);
            sp.setYHeadRot(0F);
            dummy(h, 1.5, 2, 5.0);
        });
        h.runAfterDelay(26, () -> {
            mmorpg.fabric.job.JobKit.PHASES.clear();
            h.assertTrue(mmorpg.fabric.job.JobSkills.press(sp, 1), "charge cast");
            h.assertTrue("jb_warrior_charge".equals(MotionSystem.lastSent(sp)), "charge motion " + MotionSystem.lastSent(sp));
        });
        h.runAfterDelay(46, () -> {
            h.assertTrue(mmorpg.fabric.job.JobKit.PHASES.contains("warrior_charge:slam"), "charge slam phase " + mmorpg.fabric.job.JobKit.PHASES);
            h.assertTrue("jb_warrior_charge_slam".equals(MotionSystem.lastSent(sp)), "charge slam motion " + MotionSystem.lastSent(sp));
            mmorpg.fabric.job.JobSystem.setJob(sp, null);
            done(h, sp);
        });
    }

    /** 2026-11-26 BASIC_SLASH.scale (휘두름 판 반지름 배율) */
    private static double slashScale() {
        mmorpg.core.Obj c = mmorpg.core.Rules.get().root().objOrNull("BASIC_SLASH");
        return c == null ? 1 : c.numOr("scale", 1);
    }
}
