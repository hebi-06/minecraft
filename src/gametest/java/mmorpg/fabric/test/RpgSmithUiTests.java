package mmorpg.fabric.test;

import java.util.List;
import mmorpg.core.Artifacts;
import mmorpg.core.Enhance;
import mmorpg.core.Grade;
import mmorpg.core.Rules;
import mmorpg.core.Weapon;
import mmorpg.core.Weapons;
import mmorpg.fabric.RpgItems;
import mmorpg.fabric.gear.GearItems;
import mmorpg.fabric.gear.WeaponEnhance;
import mmorpg.fabric.npc.NpcData;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.smith.EnhanceWindow;
import mmorpg.fabric.smith.Smith;
import mmorpg.fabric.smith.SmithNet;
import mmorpg.fabric.smith.SmithUi;
import mmorpg.fabric.ui.Forms;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * 0.44.0 대장장이 전용 창 (서버 — 클라이언트 대신 SmithUi.FORCE: 보낸 패킷은 SmithUi.SENT 에): 강화 탭 칸 (성공 확률 · 재료 가진 수 / 필요) → 망치질
 * (WorkPayload · 재료는 끝에) → 판정 · 결과 · 바뀐 칸, 망치질 중 다시 누름 · 탭 바꿈 무시, 탭 · 제작 쪽 (2026-12-11 장비 분해 줄 · 장신구 묶음) · 갑옷 강화 탭, 모자라면 거절 알림,
 * NPC 와 모루 (모루 쪽 yaw · 모루가 없으면 잠깐 놓는 모루 — 망치질 뒤 사라짐), 망치질 중에 닫아도 끝나면 결과 · 창 닫힘 (done).
 * 강화 성공 여부는 EnhanceWindow.rand 를 바꾸지 않고 (RpgSmithTests 와 함께 돎) 결과에 맞는지 봄.
 */
public final class RpgSmithUiTests {
    private static Item stone() {
        return GearItems.byId("rpg:enhance_stone");
    }

    private static ServerPlayer forced(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        SmithUi.FORCE.add(sp.getUUID());
        SmithUi.SENT.remove(sp.getUUID());
        return sp;
    }

    private static void finish(GameTestHelper h, ServerPlayer sp) {
        SmithUi.action(sp, "close", "", 0, 0);
        SmithUi.FORCE.remove(sp.getUUID());
        SmithUi.SENT.remove(sp.getUUID());
        RpgGearTests.done(h, sp);
    }

    private static List<CustomPacketPayload> sent(ServerPlayer sp) {
        return SmithUi.SENT.getOrDefault(sp.getUUID(), List.of());
    }

    private static SmithNet.ViewPayload lastView(ServerPlayer sp) {
        List<CustomPacketPayload> l = sent(sp);
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i) instanceof SmithNet.ViewPayload v) return v;
        return null;
    }

    private static SmithNet.WorkPayload lastWork(ServerPlayer sp) {
        List<CustomPacketPayload> l = sent(sp);
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i) instanceof SmithNet.WorkPayload w) return w;
        return null;
    }

    private static int works(ServerPlayer sp) {
        int n = 0;
        for (CustomPacketPayload p : sent(sp)) if (p instanceof SmithNet.WorkPayload) n++;
        return n;
    }

    private static SmithNet.Entry entry(SmithNet.ViewPayload v, String key) {
        if (v == null) return null;
        for (SmithNet.Entry e : v.entries()) if (e.key().equals(key)) return e;
        return null;
    }

    /** 강화 탭: 칸 → 망치질 (재료는 끝에 · 다시 누름 · 탭 바꿈 무시) → TICKS 뒤 판정 (성공이면 +1 · 실패면 그대로 — +0 은 떨어지지 않음) · 강화석 1 · 결과 · 바뀐 칸 → 닫으면 done */
    @GameTest(maxTicks = 100)
    public void enhanceInWindow(GameTestHelper h) {
        ServerPlayer sp = forced(h);
        Weapon w = Weapons.weaponFrom("sword", 10, "common");
        sp.getInventory().setItem(0, new ItemStack(RpgItems.byId(w.id())));
        sp.getInventory().setItem(20, new ItemStack(stone(), 64));
        boolean[] closed = {false};
        Smith.smithLoop(sp, null, "enhance", () -> closed[0] = true);
        SmithNet.ViewPayload v = lastView(sp);
        h.assertTrue(v != null && v.open() && v.tab().equals(SmithUi.ENHANCE) && v.tabs().containsAll(List.of(SmithUi.RAISE, SmithUi.CRAFT)), "window opened " + v);
        h.assertTrue(Forms.last(sp) == null, "no chest window for a modded client");
        SmithNet.Entry e = entry(v, "w:0");
        Enhance.Cost c = Enhance.enhanceCost(0, "common");
        h.assertTrue(e != null && e.can() && e.state() == 0 && e.from().equals("+0") && e.to().equals("+1") && Math.abs(e.rate() - c.rate()) < 1e-9, "weapon row " + e);
        h.assertTrue(e.costs().size() == 1 && e.costs().get(0).have() == 64 && e.costs().get(0).need() == 1 && e.scroll() == -1, "stone 64 / 1 · no scroll at +0");
        // 0.44.1 강화 효과는 피해 % 대신 강화가 반영된 공격력 (지금 → 성공하면)
        String atk = String.join(" ", e.lines());
        h.assertTrue(atk.contains("공격력") && atk.contains(EnhanceWindow.attackShown(w, 0)) && atk.contains(EnhanceWindow.attackShown(w, 1)) && !atk.contains("%"), // 2026-12-23 보이는 단위
                "attack line " + atk);
        h.assertTrue(v.res().size() == 3 && v.res().get(0).count() == 64, "resources row (stones)");
        SmithUi.action(sp, "do", "w:0", 0, 0);
        SmithNet.WorkPayload work = lastWork(sp);
        h.assertTrue(work != null && work.key().equals("w:0") && work.ticks() == SmithUi.TICKS && work.impacts().equals(SmithUi.IMPACTS) && work.npc() == -1,
                "work started " + work);
        h.assertTrue(work.item().is(RpgItems.byId(w.id())) && work.grade() == 0, "anvil item = the weapon");
        h.assertTrue(SmithUi.busy(sp) && lastView(sp).busy(), "busy view");
        h.assertTrue(RpgGearTests.countIn(sp, stone()) == 64, "materials are taken only at the end");
        int n = works(sp);
        SmithUi.action(sp, "do", "w:0", 0, 0);
        SmithUi.action(sp, "tab", SmithUi.RAISE, 0, 0);
        h.assertTrue(works(sp) == n && SmithUi.ENHANCE.equals(SmithUi.testTab(sp)), "ignored while hammering");
        h.runAfterDelay(SmithUi.TICKS + 2, () -> {
            SmithNet.Result r = SmithUi.testResult(sp);
            int lv = WeaponEnhance.of(sp.getInventory().getItem(0));
            h.assertTrue(r.seq() == 1 && (r.kind().equals("success") && lv == 1 || r.kind().equals("keep") && lv == 0), "result " + r.kind() + " level " + lv);
            h.assertTrue(r.item().is(RpgItems.byId(w.id())) && WeaponEnhance.of(r.item()) == lv, "result item = the weapon now");
            h.assertTrue(r.text().contains("공격력 ") && r.text().contains(EnhanceWindow.attackShown(w, lv)) && !r.text().contains("%"), "result text " + r.text()); // 2026-12-23 보이는 단위
            h.assertTrue(RpgGearTests.countIn(sp, stone()) == 63, "one stone used: " + RpgGearTests.countIn(sp, stone()));
            SmithNet.ViewPayload after = lastView(sp);
            h.assertTrue(!after.busy() && after.result().seq() == 1 && !after.open() && !SmithUi.busy(sp), "view after");
            SmithNet.Entry e2 = entry(after, "w:0");
            h.assertTrue(e2 != null && e2.from().equals("+" + lv) && e2.costs().get(0).have() == 63, "row updated " + e2);
            SmithUi.action(sp, "close", "", 0, 0);
            h.assertTrue(closed[0] && !SmithUi.isOpen(sp), "close runs done");
            finish(h, sp);
        });
    }

    /** 탭 · 쪽: 레벨 올리기 (영웅 30렙 칼 — 모자라면 거절 알림) · 제작 (쪽 목록 · 영웅 무기 · 섬 갑옷 부위 다섯 · 장신구 묶음) · 장신구 · 아티팩트 · 갑옷 강화 (빈 글) */
    @GameTest(maxTicks = 40)
    public void tabsAndPages(GameTestHelper h) {
        ServerPlayer sp = forced(h);
        Weapon w30 = Weapons.weaponFrom("sword", 30, "hero");
        sp.getInventory().setItem(2, new ItemStack(RpgItems.byId(w30.id())));
        sp.getInventory().setItem(10, new ItemStack(GearItems.cubeItem("sands"), 3)); // 2026-12-11 장비 분해 쪽의 큐브 묶음
        Smith.smithLoop(sp, null, "smith", null);
        SmithNet.ViewPayload v = lastView(sp);
        h.assertTrue(v != null && v.tab().equals(SmithUi.RAISE), "smith → raise tab");
        SmithNet.Entry e = entry(v, "r:2");
        h.assertTrue(e != null && !e.can() && e.state() == 1 && e.note().contains("더 필요") && e.from().equals("30렙") && e.to().equals("35렙"), "raise row " + e);
        SmithUi.action(sp, "do", "r:2", 0, 0);
        h.assertTrue(lastWork(sp) == null && SmithUi.testMessage(sp).contains("더 필요"), "lack refused: " + SmithUi.testMessage(sp));
        SmithUi.action(sp, "tab", SmithUi.CRAFT, 0, 0);
        v = lastView(sp);
        h.assertTrue(v.tab().equals(SmithUi.CRAFT) && v.pages().size() == Smith.CRAFT_PAGES.size() && v.message().isEmpty(), "craft pages " + v.pages());
        SmithUi.action(sp, "page", "", 0, 0);
        v = lastView(sp);
        h.assertTrue(v.page() == 0 && !v.entries().isEmpty() && v.entries().get(0).key().startsWith("c:") && v.entries().get(0).action().equals("만들기"),
                "first weapon page (common concepts) " + v.entries().size());
        // 2026-12-11 무기 컨셉: 한 줄 = 컨셉 · 레벨, 고를 것 = 무기 종류 (수련생 — 2026-12-31 고를 수 있는 직업의 무기 · 2027-01-02 마법책까지 여덟)
        h.assertTrue(v.entries().get(0).key().equals("c:0:0") && v.entries().get(0).variants().size() == 8 && v.entries().get(0).variants().get(0).label().equals("검")
                && v.entries().get(0).name().contains("수련생"), "concept row with type variants " + v.entries().get(0).name() + " / " + v.entries().get(0).variants().size());
        // 고를 것은 모두 클라이언트로 감 (보내는 상한 SmithNet.MAX_VARIANTS — 예전 8 은 망치 · 홀을 잘랐음: 사진첩에서 봄). 2026-12-31 모두 일곱
        int most = 0;
        for (int pg = 0; pg < Smith.CRAFT_PAGES.size(); pg++) {
            if (Smith.salvagePage(pg) || Smith.artifactPage(pg)) continue;
            for (Smith.Group g : Smith.craftGroups(Smith.craftRecipes(), pg)) most = Math.max(most, g.recipes().size());
        }
        h.assertTrue(most == 7 && most <= mmorpg.fabric.smith.SmithNet.MAX_VARIANTS, "every weapon type reaches the client: " + most + " ≤ " + mmorpg.fabric.smith.SmithNet.MAX_VARIANTS);
        int salvage = Smith.salvagePageIndex();
        SmithUi.action(sp, "page", "", salvage, 0);
        v = lastView(sp);
        // 2026-12-11 장비 분해 쪽 (예전 갑옷 제작 자리): 가방의 큐브 묶음 한 줄 — 고를 것 = 하나 · 모두, 묶음 = 장비 큐브 (갑옷이 없어 한꺼번에 줄은 없음)
        int cubeGold = mmorpg.core.ArmorGear.cubeGold(mmorpg.core.ArmorGear.island("sands"));
        h.assertTrue(salvage == 5 && v.pages().get(salvage).equals("장비 분해") && v.entries().size() == 1 && v.entries().get(0).key().equals("s:10")
                && v.entries().get(0).variants().size() == 2 && v.entries().get(0).variants().get(1).label().equals("모두 3개") && v.entries().get(0).group().equals("장비 큐브")
                && v.entries().get(0).action().equals("분해") && v.entries().get(0).can() && v.entries().get(0).badge().equals("+" + cubeGold),
                "salvage rows: the cube stack (" + v.entries().size() + ")");
        SmithUi.action(sp, "page", "", Smith.artifactPageIndex(), 0);
        v = lastView(sp);
        int arts = 0;
        for (String t : Artifacts.types()) for (Grade g : Rules.get().grades()) if (Artifacts.art(t, g.id()) != null) arts++;
        h.assertTrue(Smith.artifactPage(6) && v.entries().size() == arts && !v.entries().get(0).group().isEmpty() && v.entries().get(1).group().isEmpty(),
                "artifact rows grouped by type (" + v.entries().size() + " / " + arts + ")");
        if (Enhance.gearEnabled()) {
            SmithUi.action(sp, "tab", SmithUi.GEAR, 0, 0);
            v = lastView(sp);
            h.assertTrue(v.tab().equals(SmithUi.GEAR) && v.entries().isEmpty() && !v.empty().isEmpty(), "gear tab: empty text");
        }
        if (mmorpg.fabric.smith.ArmorEnhance.enabled()) {
            SmithUi.action(sp, "tab", SmithUi.ARMOR, 0, 0);
            v = lastView(sp);
            h.assertTrue(v.tab().equals(SmithUi.ARMOR) && v.entries().isEmpty() && !v.empty().isEmpty() && v.tabNames().contains("갑옷 강화"), "armor tab: empty text");
        }
        SmithUi.action(sp, "tab", "nothing", 0, 0);
        h.assertTrue(SmithUi.testTab(sp).equals(mmorpg.fabric.smith.ArmorEnhance.enabled() ? SmithUi.ARMOR : Enhance.gearEnabled() ? SmithUi.GEAR : SmithUi.CRAFT),
                "unknown tab ignored");
        finish(h, sp);
    }

    /** NPC 와 모루: 둘레 모루 쪽을 봄 (yaw) · 잠깐 모루 없음 → 모루를 치우면 옆으로 돌아서서 (90°) 그 앞에 잠깐 모루 (망치질 뒤 사라짐) */
    @GameTest(maxTicks = 200)
    public void npcAndAnvil(GameTestHelper h) {
        ServerPlayer sp = forced(h);
        ServerLevel level = h.getLevel();
        Vec3 at = h.absoluteVec(new Vec3(2.5, 2, 2.5));
        Mannequin npc = NpcData.spawnAt(level, at, at.add(0, 0, 3)); // 남쪽 (+z) 을 봄
        BlockPos anvil = h.absolutePos(new BlockPos(3, 2, 2)); // 바로 동쪽 (가운데끼리 1칸)
        level.setBlockAndUpdate(anvil, Blocks.ANVIL.defaultBlockState());
        Weapon w = Weapons.weaponFrom("dagger", 10, "rare");
        sp.getInventory().setItem(0, new ItemStack(RpgItems.byId(w.id())));
        sp.getInventory().setItem(20, new ItemStack(stone(), 64));
        Smith.smithLoop(sp, npc, "enhance", null);
        SmithNet.ViewPayload v = lastView(sp);
        h.assertTrue(v != null && v.npc() == npc.getId(), "npc in the view");
        SmithUi.action(sp, "do", "w:0", 0, 0);
        SmithNet.WorkPayload w1 = lastWork(sp);
        float want = Kit.lookRotation(npc.position(), new Vec3(anvil.getX() + 0.5, npc.getY(), anvil.getZ() + 0.5))[0];
        h.assertTrue(w1 != null && w1.npc() == npc.getId() && Math.abs(Mth.wrapDegrees(w1.yaw() - want)) < 0.5F, "faces the anvil " + (w1 == null ? null : w1.yaw()) + " vs " + want);
        h.assertTrue(SmithUi.npcWorkTick(npc) >= 0 && SmithUi.tempAnvil(npc) == null, "real anvil: no temporary anvil");
        h.runAfterDelay(SmithUi.TICKS + 3, () -> {
            level.setBlockAndUpdate(anvil, Blocks.AIR.defaultBlockState());
            SmithUi.action(sp, "do", "w:0", 0, 0);
            SmithNet.WorkPayload w2 = lastWork(sp);
            // 모루가 없으면 옆으로 돌아섬 (보던 사람에게 옆모습 — 오른쪽 · 막혔으면 왼쪽)
            h.assertTrue(w2 != null && w2 != w1 && Math.abs(Math.abs(Mth.wrapDegrees(w2.yaw() - npc.getYRot())) - 90F) < 0.5F,
                    "no anvil: turns sideways " + (w2 == null ? null : w2.yaw()) + " vs body " + npc.getYRot());
            h.assertTrue(SmithUi.tempAnvil(npc) != null, "temporary anvil placed");
            h.runAfterDelay(SmithUi.TICKS + 40, () -> {
                h.assertTrue(SmithUi.tempAnvil(npc) == null, "temporary anvil removed after the hammering");
                npc.discard();
                finish(h, sp);
            });
        });
    }

    /**
     * 2026-12-11 장비 분해 (제작 탭의 장비 분해 쪽 — 예전 섬 갑옷 제작 자리): 한꺼번에 줄 · 큐브 · 갑옷 줄 (영웅은 두 번 눌러야 함 — confirm), 큐브 묶음 모두 → 골드,
     * 일반 갑옷을 누르고 망치질 중에 창을 닫아도 끝나면 분해되고 그때 창 닫힘 (done)
     */
    @GameTest(maxTicks = 120)
    public void salvageAndCloseWhileHammering(GameTestHelper h) {
        ServerPlayer sp = forced(h);
        mmorpg.core.ArmorGear.Island isle = mmorpg.core.ArmorGear.island("sands");
        mmorpg.core.ArmorGear.Def common = mmorpg.core.ArmorGear.def("sands", mmorpg.core.ArmorGear.sets("sands", "common").get(0), "chest");
        mmorpg.core.ArmorGear.Def hero = mmorpg.core.ArmorGear.def("sands", mmorpg.core.ArmorGear.sets("sands", "hero").get(0), "chest");
        Item chest = GearItems.armorItem(common);
        Item cube = GearItems.cubeItem("sands");
        sp.getInventory().setItem(5, mmorpg.fabric.gear.ArmorData.create(common, "common", List.of(), 0));
        sp.getInventory().setItem(6, mmorpg.fabric.gear.ArmorData.create(hero, "hero", List.of(), 0));
        sp.getInventory().setItem(7, new ItemStack(cube, 4));
        // 상점에서 산 갑옷은 목록에 없음
        sp.getInventory().setItem(8, mmorpg.fabric.gear.ArmorData.markNoGold(mmorpg.fabric.gear.ArmorData.create(common, "common", List.of(), 0)));
        int gCommon = mmorpg.core.ArmorGear.salvageGold(common, "common");
        int gHero = mmorpg.core.ArmorGear.salvageGold(hero, "hero");
        int gCube = mmorpg.core.ArmorGear.cubeGold(isle);
        boolean[] closed = {false};
        Smith.smithLoop(sp, null, "salvage", () -> closed[0] = true);
        SmithNet.ViewPayload v = lastView(sp);
        h.assertTrue(v != null && v.tab().equals(SmithUi.CRAFT) && v.page() == Smith.salvagePageIndex() && v.entries().size() == 4, "opens on the salvage page: " + (v == null ? null : v.page()
                + " / " + v.entries().size()));
        SmithNet.Entry all = entry(v, "s:all");
        SmithNet.Entry eCube = entry(v, "s:7");
        SmithNet.Entry eCommon = entry(v, "s:5");
        SmithNet.Entry eHero = entry(v, "s:6");
        h.assertTrue(all != null && v.entries().get(0) == all && !all.confirm().isEmpty() && all.badge().equals("+" + gCommon), "bulk row first (confirm) " + all);
        h.assertTrue(eCube != null && v.entries().get(1) == eCube && eCube.variants().size() == 2 && eCube.variants().get(1).info().contains("골드 +" + gCube * 4), "cube row " + eCube);
        h.assertTrue(eCommon != null && eCommon.can() && eCommon.confirm().isEmpty() && eCommon.badge().equals("+" + gCommon) && eCommon.group().equals("갑옷"), "common row " + eCommon);
        h.assertTrue(eHero != null && !eHero.confirm().isEmpty() && eHero.state() == 3 && eHero.badge().equals("+" + gHero) && entry(v, "s:8") == null, "hero row asks twice " + eHero);
        // 큐브 묶음 모두 (variant 1)
        SmithUi.action(sp, "do", "s:7", 1, 0);
        SmithNet.WorkPayload w0 = lastWork(sp);
        h.assertTrue(w0 != null && w0.item().is(cube), "cubes on the anvil " + w0);
        h.runAfterDelay(SmithUi.TICKS + 2, () -> {
            h.assertTrue(RpgGearTests.gold(sp) == gCube * 4 && sp.getInventory().getItem(7).isEmpty() && SmithUi.testResult(sp) != null
                    && SmithUi.testResult(sp).kind().equals("done"), "all four cubes → gold " + RpgGearTests.gold(sp));
            h.assertTrue(entry(lastView(sp), "s:7") == null && entry(lastView(sp), "s:5") != null, "list redrawn without the cubes");
            // 일반 갑옷: 망치질 중에 창을 닫아도 끝나면 분해
            SmithUi.action(sp, "do", "s:5", 0, 0);
            SmithNet.WorkPayload w = lastWork(sp);
            h.assertTrue(w != null && w != w0 && w.item().is(chest) && w.grade() == 0, "common chest on the anvil " + w);
            SmithUi.action(sp, "close", "", 0, 0);
            h.assertTrue(!closed[0] && SmithUi.busy(sp), "closing while hammering waits for the result");
            h.runAfterDelay(SmithUi.TICKS + 2, () -> {
                h.assertTrue(closed[0] && !SmithUi.isOpen(sp), "done after the hammering");
                h.assertTrue(RpgGearTests.gold(sp) == gCube * 4 + gCommon && sp.getInventory().getItem(5).isEmpty() && !sp.getInventory().getItem(6).isEmpty()
                        && !sp.getInventory().getItem(8).isEmpty(), "common chest salvaged · hero · bought kept, gold " + RpgGearTests.gold(sp));
                finish(h, sp);
            });
        });
    }

    /**
     * 2026-12-12 무기 분해 — 모드 대장장이 창의 장비 분해 쪽 (RpgSmithTests.salvageWeapons 는 상자 창): 가방의 무기가 갑옷 뒤 "무기" 묶음으로 (골드 · 주옵션 · 부옵션 줄),
     * 핫바에 둔 무기 · 강화한 고귀 무기는 두 번 눌러야 함, 상점에서 산 무기 · 낮은 레벨의 일반 무기는 줄이 없음, 한꺼번에 줄은 갑옷만.
     * 가방의 희귀 무기를 누르면 망치질 뒤 골드 · 줄이 사라지고 나머지는 그대로
     */
    @GameTest(maxTicks = 80)
    public void salvageWeaponRows(GameTestHelper h) {
        ServerPlayer sp = forced(h);
        Weapon frost = Weapons.conceptWeapon("sword", "frost", 30);
        Weapon bamboo = Weapons.conceptWeapon("dagger", "bamboo", 20);
        Weapon star = Weapons.conceptWeapon("axe", "starsteel", 40);
        Weapon steel = Weapons.conceptWeapon("sword", "steel", 20);
        Weapon trainee = Weapons.conceptWeapon("sword", "trainee", 0);
        mmorpg.core.ArmorGear.Def common = mmorpg.core.ArmorGear.def("sands", mmorpg.core.ArmorGear.sets("sands", "common").get(0), "chest");
        int gArmor = mmorpg.core.ArmorGear.salvageGold(common, "common");
        // 가방: 2 (핫바) 대나무 단검 · 12 서리 검 · 13 별철 도끼 +3 · 14 상점에서 산 강철 검 · 15 수련생 검 (0렙) · 20 사막 일반 갑옷
        sp.getInventory().setItem(2, mmorpg.fabric.gear.WeaponData.fresh(mmorpg.fabric.shop.Shop.weaponItem(bamboo)));
        ItemStack frostItem = mmorpg.fabric.gear.WeaponData.fresh(mmorpg.fabric.shop.Shop.weaponItem(frost));
        sp.getInventory().setItem(12, frostItem);
        ItemStack starItem = mmorpg.fabric.gear.WeaponData.fresh(mmorpg.fabric.shop.Shop.weaponItem(star));
        WeaponEnhance.write(starItem, 3);
        sp.getInventory().setItem(13, starItem);
        sp.getInventory().setItem(14, mmorpg.fabric.gear.WeaponData.markNoGold(mmorpg.fabric.shop.Shop.weaponItem(steel)));
        sp.getInventory().setItem(15, mmorpg.fabric.gear.WeaponData.fresh(mmorpg.fabric.shop.Shop.weaponItem(trainee)));
        sp.getInventory().setItem(20, mmorpg.fabric.gear.ArmorData.create(common, "common", List.of(), 0));
        Smith.smithLoop(sp, null, "salvage", () -> { });
        SmithNet.ViewPayload v = lastView(sp);
        h.assertTrue(v != null && v.page() == Smith.salvagePageIndex() && v.entries().size() == 5, "salvage page rows: bulk · armor · three weapons (" + (v == null ? null : v.entries().size()) + ")");
        SmithNet.Entry all = entry(v, "s:all");
        SmithNet.Entry eArmor = entry(v, "s:20");
        SmithNet.Entry eBamboo = entry(v, "s:2");
        SmithNet.Entry eFrost = entry(v, "s:12");
        SmithNet.Entry eStar = entry(v, "s:13");
        h.assertTrue(all != null && v.entries().get(0) == all && all.badge().equals("+" + gArmor) && all.sub().contains("1개"), "bulk row counts armor only " + all);
        h.assertTrue(eArmor != null && v.entries().get(1) == eArmor && eArmor.group().equals("갑옷"), "armor row before the weapons " + eArmor);
        h.assertTrue(eBamboo != null && v.entries().get(2) == eBamboo && eBamboo.group().equals("무기") && eBamboo.badge().equals("+1") && eBamboo.state() == 3
                && eBamboo.confirm().contains("핫바") && eBamboo.note().contains("핫바"), "hotbar weapon asks twice " + eBamboo);
        h.assertTrue(eFrost != null && v.entries().get(3) == eFrost && eFrost.group().isEmpty() && eFrost.badge().equals("+2") && eFrost.state() == 0 && eFrost.confirm().isEmpty()
                && eFrost.can() && eFrost.lines().size() == 3 && eFrost.lines().get(0).contains("골드 +2") && eFrost.lines().get(1).contains("◆")
                && eFrost.sub().contains("희귀") && eFrost.sub().contains("30렙"), "rare bag weapon: gold · main option · one sub " + eFrost);
        h.assertTrue(eStar != null && v.entries().get(4) == eStar && eStar.badge().equals("+4") && eStar.state() == 3 && eStar.confirm().contains("강화 +3") && eStar.confirm().contains("고귀")
                && eStar.sub().contains("강화 +3") && eStar.lines().get(1).contains("깡공"), "enhanced noble weapon asks twice " + eStar);
        h.assertTrue(entry(v, "s:14") == null && entry(v, "s:15") == null, "shop weapon · low level common weapon have no row");
        // 가방의 희귀 무기: 망치질 뒤 골드
        SmithUi.action(sp, "do", "s:12", 0, 0);
        SmithNet.WorkPayload w = lastWork(sp);
        h.assertTrue(w != null && w.item().is(RpgItems.byId(frost.id())) && w.grade() == 1, "frost sword on the anvil " + w);
        h.runAfterDelay(SmithUi.TICKS + 2, () -> {
            h.assertTrue(RpgGearTests.gold(sp) == 2 && sp.getInventory().getItem(12).isEmpty() && SmithUi.testResult(sp) != null && SmithUi.testResult(sp).kind().equals("done"),
                    "frost sword → gold 2 (" + RpgGearTests.gold(sp) + ")");
            SmithNet.ViewPayload v2 = lastView(sp);
            h.assertTrue(entry(v2, "s:12") == null && entry(v2, "s:13") != null && entry(v2, "s:2") != null && entry(v2, "s:2").group().equals("무기") && v2.entries().size() == 4,
                    "list redrawn without the sword");
            h.assertTrue(!sp.getInventory().getItem(2).isEmpty() && !sp.getInventory().getItem(13).isEmpty() && !sp.getInventory().getItem(14).isEmpty()
                    && !sp.getInventory().getItem(15).isEmpty() && !sp.getInventory().getItem(20).isEmpty(), "everything else kept");
            finish(h, sp);
        });
    }
}
