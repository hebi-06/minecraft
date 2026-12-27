package mmorpg.fabric.test;

import java.util.List;
import mmorpg.core.Economy;
import mmorpg.core.Leisure;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.leisure.Gathering;
import mmorpg.fabric.leisure.LeisureData;
import mmorpg.fabric.leisure.LeisureDex;
import mmorpg.fabric.leisure.LeisureItem;
import mmorpg.fabric.leisure.LeisureItems;
import mmorpg.fabric.leisure.LeisureStats;
import mmorpg.fabric.quest.Pathfinder;
import mmorpg.fabric.rune.RuneItems;
import mmorpg.fabric.ui.Inv;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 2026-12-27 게임 시험 (서버) — 낚시 · 채집 · 도감 · 길라잡이: 아이템 (모든 물고기 · 채집물 · 표류물 · 요리 · 그물 · 낚싯대 다섯 · 그림 · 그림자 · 채집 지점 그림),
 * 도감 섬 보상 (골드 · 실버 · 두 번은 안 됨), 영구 스탯 (분류 보상을 받으면 스탯 트리 합에), 채집 (지점을 누르고 있으면 캐서 가방 · 도감 · 사람마다 사라짐),
 * 길라잡이 (차례 · 해낸 일은 차례와 상관없이 기억 · 보상 — 골드 · 실버 · 상시 뽑기권 · 모두 받기).
 */
public final class RpgLeisureTests {
    static final String ENV = "mmorpg:cosmetic";

    static boolean res(String path) {
        return RpgLeisureTests.class.getResource(path) != null;
    }

    @GameTest(environment = ENV, maxTicks = 20)
    public void leisureItems(GameTestHelper h) {
        int n = 0;
        for (String cat : Leisure.CATEGORIES) {
            for (String id : Leisure.entries(cat)) {
                ItemStack st = LeisureItems.stack(id, 1);
                h.assertTrue(!st.isEmpty() && id.equals(LeisureItem.idOf(st)), "item " + id);
                h.assertTrue(res("/assets/rpg/items/leisure/" + id + ".json") && res("/assets/rpg/textures/item/leisure/" + id + ".png"), "icon " + id);
                h.assertTrue(res("/assets/rpg/items/leisure/dim_" + id + ".json"), "silhouette " + id);
                n++;
            }
        }
        h.assertTrue(n >= 140, "entries " + n);
        for (String id : Leisure.entries("gather")) h.assertTrue(res("/assets/rpg/items/leisure/node_" + id + ".json"), "node sprite " + id);
        h.assertTrue(!LeisureItems.stack(LeisureItems.NET, 1).isEmpty(), "loki net");
        for (int t = 0; t < Leisure.rods().size(); t++) {
            ItemStack rod = LeisureItems.rod(t);
            h.assertTrue(rod.is(Items.FISHING_ROD) && LeisureItems.rodTier(rod) == t, "rod tier " + t);
            h.assertTrue(res("/assets/rpg/items/leisure/" + Leisure.rod(t).id() + ".json"), "rod model " + t);
        }
        h.assertTrue(LeisureItems.rodTier(new ItemStack(Items.STICK)) < 0, "stick is not a rod");
        for (Leisure.Region r : Leisure.regions()) h.assertTrue(res("/assets/rpg/items/leisure/region_" + r.id() + ".json"), "region badge " + r.id());
        h.succeed();
    }

    @GameTest(environment = ENV, maxTicks = 40)
    public void dexRewards(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        LeisureData.reset(sp);
        Wallet.set(sp, Economy.Kind.GOLD, 0);
        Wallet.set(sp, Economy.Kind.SILVER, 0);
        LeisureData d = LeisureData.of(sp);
        for (Leisure.Fish f : Leisure.fish()) if (f.region().equals("midgard")) d.record(f.id(), 1, f.maxSize());
        d.save(sp);
        List<String> c = LeisureDex.claimable(sp);
        String key = LeisureDex.ISLAND + "midgard";
        h.assertTrue(c.contains(key), "island reward claimable " + c);
        h.assertTrue(LeisureDex.claim(sp, key) == null, "claim island");
        h.assertTrue(Wallet.get(sp, Economy.Kind.GOLD) == Leisure.islandGold(), "island gold " + Wallet.get(sp, Economy.Kind.GOLD));
        h.assertTrue(Wallet.get(sp, Economy.Kind.SILVER) == Leisure.islandSilver("midgard"), "island silver " + Wallet.get(sp, Economy.Kind.SILVER));
        h.assertTrue(LeisureDex.claim(sp, key) != null, "no second claim");
        // 분류 보상 (물고기 첫 보상): 모자라면 못 받음 → 채우면 받고 영구 스탯이 합에
        Leisure.Milestone first = Leisure.milestones("fish").get(0);
        h.assertTrue(LeisureDex.claim(sp, first.key()) != null, "milestone locked");
        for (Leisure.Fish f : Leisure.fish()) if (!f.legend()) d.record(f.id(), 1, f.minSize());
        d.save(sp);
        h.assertTrue(LeisureDex.claim(sp, first.key()) == null, "milestone claim");
        if (!first.stats().isEmpty()) {
            String stat = first.stats().keySet().iterator().next();
            h.assertTrue(LeisureStats.extras(sp).getOrDefault(stat, 0.0) >= first.stats().get(stat) - 1e-9, "permanent stat " + stat + " " + LeisureStats.extras(sp));
        }
        LeisureDex.claimAll(sp);
        h.assertTrue(LeisureDex.claimable(sp).isEmpty(), "claim all leaves nothing " + LeisureDex.claimable(sp));
        h.succeed();
    }

    @GameTest(environment = ENV, maxTicks = 300)
    public void gatherNode(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        LeisureData.reset(sp);
        sp.getInventory().clearContent();
        BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
        int idx = Gathering.testSpot(h.getLevel(), at, "midgard_leaf", false);
        h.assertTrue(Gathering.testVisible(sp, idx), "node visible");
        for (int t = 1; t < 200; t++) {
            h.runAfterDelay(t, () -> {
                if (Gathering.testVisible(sp, idx)) Gathering.testPress(sp, idx);
            });
        }
        h.succeedWhen(() -> {
            int got = Inv.count(sp, LeisureItems.item("midgard_leaf"));
            h.assertTrue(got >= 1, "gathered " + got);
            h.assertTrue(!Gathering.testVisible(sp, idx), "node hidden for this player after gathering");
            h.assertTrue(LeisureData.of(sp).has("midgard_leaf") && LeisureData.of(sp).gatherCount >= 1, "dex recorded");
        });
    }

    /** 2026-12-28 튜토리얼 「채집」 걸음: 판의 길 안내 화살표가 가장 가까운 (보이는) 채집 지점을 가리킴 · 「낚시」 걸음은 필드 세계 밖이면 화살표 없음 */
    @GameTest(environment = ENV, maxTicks = 20)
    public void tutorialGatherPoints(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        LeisureData.reset(sp);
        Pathfinder.reset(sp);
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
        int idx = Gathering.testSpot(h.getLevel(), at, "midgard_leaf", false);
        h.assertTrue(Gathering.testVisible(sp, idx), "node visible");
        int was = mmorpg.fabric.quest.Guide.testState(sp, 10);
        h.assertTrue("gather".equals(mmorpg.fabric.quest.Guide.focus(sp)), "step 10 = gather " + mmorpg.fabric.quest.Guide.focus(sp));
        net.minecraft.world.phys.Vec3 to = mmorpg.fabric.quest.Guide.navTarget(sp);
        // 채집 지점은 필드 (기본 세계) 에만 — 시험 세계가 기본 세계일 때만 화살표를 봄
        if (h.getLevel() == h.getLevel().getServer().overworld()) {
            h.assertTrue(to != null, "gather step has a nav target");
            double mine = Math.hypot(at.getX() + 0.5 - sp.getX(), at.getZ() + 0.5 - sp.getZ());
            h.assertTrue(Math.hypot(to.x - sp.getX(), to.z - sp.getZ()) <= mine + 1e-6, "points to the nearest visible node");
            int dir = mmorpg.fabric.quest.Guide.dirTo(sp, to);
            h.assertTrue(dir >= 0 && dir < 8, "arrow 0..7 " + dir);
        }
        mmorpg.fabric.Mmorpg.LOG.info("[tutorial] gather nav {} (overworld {})", to, h.getLevel() == h.getLevel().getServer().overworld());
        mmorpg.fabric.quest.Guide.testState(sp, 9);
        h.assertTrue("fish".equals(mmorpg.fabric.quest.Guide.focus(sp)), "step 9 = fish");
        mmorpg.fabric.leisure.Fisher.nearestSpot(sp); // 필드 밖에서도 터지지 않음 (없으면 null)
        mmorpg.fabric.quest.Guide.testState(sp, was);
        h.getLevel().getServer().getPlayerList().remove(sp);
        h.succeed();
    }

    @GameTest(environment = ENV, maxTicks = 40)
    public void pathfinderSteps(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        Pathfinder.reset(sp);
        sp.getInventory().clearContent();
        Wallet.set(sp, Economy.Kind.GOLD, 0);
        Wallet.set(sp, Economy.Kind.SILVER, 0);
        h.assertTrue(Pathfinder.currentIndex(sp) == 0 && !Pathfinder.ready(sp), "start at menu");
        h.assertTrue(Pathfinder.claim(sp) != null, "cannot claim before doing it");
        Pathfinder.mark(sp, "menu");
        h.assertTrue(Pathfinder.ready(sp), "menu done");
        h.assertTrue(Pathfinder.claim(sp) == null, "claim menu");
        mmorpg.core.Pathfinder.Step menu = mmorpg.core.Pathfinder.step("menu");
        h.assertTrue(Wallet.get(sp, Economy.Kind.GOLD) == menu.reward().gold(), "menu gold " + Wallet.get(sp, Economy.Kind.GOLD));
        h.assertTrue(Wallet.get(sp, Economy.Kind.SILVER) == mmorpg.core.Pathfinder.silver(menu), "menu silver " + Wallet.get(sp, Economy.Kind.SILVER));
        h.assertTrue(Pathfinder.currentIndex(sp) == 1, "next = equip");
        // 차례보다 먼저 한 일 (탈것) 은 기억
        Pathfinder.mark(sp, "mount");
        h.assertTrue(!Pathfinder.ready(sp) && Pathfinder.did(sp, "mount"), "mount remembered, not claimable yet");
        Pathfinder.mark(sp, "equip");
        Pathfinder.mark(sp, "weapon");
        Pathfinder.mark(sp, "job");
        int before = Inv.count(sp, RuneItems.TICKET);
        int n = Pathfinder.claimAll(sp);
        h.assertTrue(n == 4, "claim run equip → mount: " + n);
        h.assertTrue(Inv.count(sp, RuneItems.TICKET) == before + mmorpg.core.Pathfinder.step("job").reward().ticket(), "standard ticket from 1st job step");
        h.assertTrue(Pathfinder.current(sp) != null && Pathfinder.current(sp).id().equals("socket"), "now socket");
        h.assertTrue(Pathfinder.claimAll(sp) == 0, "nothing more to claim");
        h.succeed();
    }
}
