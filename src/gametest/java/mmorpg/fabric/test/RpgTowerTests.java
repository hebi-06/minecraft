package mmorpg.fabric.test;

import java.util.List;
import java.util.Map;
import mmorpg.core.Tower;
import mmorpg.fabric.Props;
import mmorpg.fabric.cosmetic.Cosmetics;
import mmorpg.fabric.mob.Monsters;
import mmorpg.fabric.mob.RpgMonster;
import mmorpg.fabric.quest.MainQuests;
import mmorpg.fabric.tower.TowerRun;
import mmorpg.fabric.tower.TowerSystem;
import mmorpg.fabric.ui.Forms;
import mmorpg.fabric.ui.Icon;
import mmorpg.fabric.ui.Inv;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-29 무한의 탑 (사용자 "무한의 탑부터 하자 무한의 탑 순위표 직업별로" · 혼자 · 이어서 오르기 · 매주 · 전체 · 전투력 · 2차 직업별):
 * <ul>
 * <li>오르기: 도전 → 1층 (물결 둘 — 다 잡으면 다음) → 깸 (기록 · 시간) → 가운데 빛기둥 → 2층 → 쓰러짐 (죽지 않고 체력 1) → 실패 → 원래 자리 (기록은 1층 그대로) →
 * 다시 도전하면 2층부터. 탑 몬스터는 경험치 · 전리품 없음</li>
 * <li>수문장 층 (30층 — 큰 수문장): 크기 · 체력 (상한 위 배율 × 수문장 배율) · 공격 배율 · 「[수문장]」 이름표 · 나가기 = 실패</li>
 * <li>순위 · 정산: 전체 (층 → 시간) · 1차 · 2차 순위표, 주가 끝나면 순위 보상 (전체 1위 칭호 · 오라 · 한정 뽑기권, 직업 1위 칭호, 10층 아래 없음) · 기록 지움 ·
 * 지난주 위 셋 · 들어온 캐릭터에게 보상</li>
 * </ul>
 */
public final class RpgTowerTests {
    static BlockPos origin(GameTestHelper h) {
        return h.absolutePos(new BlockPos(0, 0, 0)).offset(3200, 90, 0);
    }

    static ServerPlayer player(GameTestHelper h, int level) {
        ServerPlayer sp = RpgJobTests.jobPlayer(h, "swordsman", Map.of("str", 40), level);
        Forms.HEADLESS.add(sp.getUUID());
        return sp;
    }

    static void bye(GameTestHelper h, ServerPlayer sp) {
        TowerSystem.testReset(h.getLevel().getServer());
        TowerSystem.testArena(null, null);
        TowerRun.quick = false;
        Forms.HEADLESS.remove(sp.getUUID());
        h.getLevel().getServer().getPlayerList().remove(sp);
    }

    @GameTest(environment = "mmorpg:tower_climb", maxTicks = 700)
    public void towerClimbAndFail(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        TowerSystem.testReset(s);
        TowerSystem.testArena(x -> h.getLevel(), origin(h));
        TowerRun.quick = true;
        ServerPlayer sp = player(h, 30);
        Vec3 start = sp.position();
        String key = TowerSystem.myKey(sp);
        h.assertTrue(TowerRun.why(sp) == null, "can enter " + TowerRun.why(sp));
        String why = TowerRun.enter(sp);
        h.assertTrue(why == null && TowerRun.inRun(sp), "entered " + why);
        h.assertTrue(TowerRun.state(sp).startsWith("intro 1 "), "floor 1 " + TowerRun.state(sp));
        h.assertTrue(Props.get(sp, "rpg:tower_back") != null, "back position kept");
        h.assertTrue(sp.position().distanceTo(TowerSystem.testMid(0)) < 14, "moved to the floor " + sp.position());
        h.runAfterDelay(3, () -> {
            String st = TowerRun.state(sp);
            List<RpgMonster> mobs = TowerRun.mobs(sp);
            h.assertTrue(st.startsWith("fight 1 wave 0") && mobs.size() == Tower.floor(1).waves().get(0).stream().mapToInt(Tower.Spawn::count).sum(), "wave 0 " + st);
            for (RpgMonster m : mobs) {
                h.assertTrue(m.entityTags().contains("rpg_tower") && Monsters.noLoot.test(m), "tower mob · no loot");
                h.assertTrue(Math.abs(Monsters.hitMult.applyAsDouble(m) - 1) < 1e-6, "floor 1 attack ×1 " + Monsters.hitMult.applyAsDouble(m));
            }
            TowerSystem.testKillAll(sp);
            h.runAfterDelay(32, () -> {
                h.assertTrue(TowerRun.state(sp).startsWith("fight 1 wave 1") && !TowerRun.mobs(sp).isEmpty(), "second wave " + TowerRun.state(sp));
                TowerSystem.testKillAll(sp);
                h.runAfterDelay(8, () -> {
                    h.assertTrue(TowerRun.state(sp).startsWith("clear 1"), "cleared floor 1 " + TowerRun.state(sp));
                    h.assertTrue(TowerSystem.testFloor(key) == 1, "record floor 1 " + TowerSystem.testFloor(key));
                    List<Tower.Rec> all = TowerSystem.board("all");
                    h.assertTrue(all.size() == 1 && all.get(0).key().equals(key) && all.get(0).ms() > 0 && all.get(0).ms() < 20_000, "board all " + all);
                    h.assertTrue(TowerSystem.board("job:swordsman").size() == 1 && TowerSystem.board("job:mage").isEmpty(), "job boards");
                    // 빛기둥 → 2층
                    Vec3 mid = TowerSystem.testMid(0);
                    sp.teleportTo(mid.x, mid.y, mid.z);
                    h.runAfterDelay(60, () -> {
                        String st2 = TowerRun.state(sp);
                        h.assertTrue(st2.startsWith("fight 2 wave 0") || st2.startsWith("intro 2"), "floor 2 " + st2);
                        // 쓰러짐: 죽지 않고 실패
                        sp.setInvulnerableTime(0);
                        sp.hurtServer(h.getLevel(), h.getLevel().damageSources().generic(), 1.0E9F);
                        h.assertTrue(sp.isAlive() && sp.getHealth() >= 1F - 1e-4, "rescued at 1 hp " + sp.getHealth());
                        h.runAfterDelay(3, () -> {
                            h.assertTrue(TowerRun.state(sp).startsWith("fail 2"), "failed floor 2 " + TowerRun.state(sp));
                            h.assertTrue(TowerRun.mobs(sp).isEmpty(), "mobs cleared on fail");
                            h.runAfterDelay(TowerRun.FAIL_OUT_TICKS + 5, () -> {
                                h.assertTrue(!TowerRun.inRun(sp), "run over");
                                h.assertTrue(sp.position().distanceTo(start) < 3, "back at start " + sp.position() + " vs " + start);
                                h.assertTrue(Props.get(sp, "rpg:tower_back") == null, "back cleared");
                                h.assertTrue(TowerSystem.testFloor(key) == 1, "failed floor not recorded");
                                h.assertTrue(TowerRun.enter(sp) == null && TowerRun.state(sp).contains(" 2 "), "re-enter from floor 2 " + TowerRun.state(sp));
                                h.assertTrue(TowerRun.quit(sp), "quit");
                                h.runAfterDelay(TowerRun.FAIL_OUT_TICKS + 5, () -> {
                                    h.assertTrue(!TowerRun.inRun(sp) && sp.position().distanceTo(start) < 3, "quit → back");
                                    bye(h, sp);
                                    h.succeed();
                                });
                            });
                        });
                    });
                });
            });
        });
    }

    @GameTest(environment = "mmorpg:tower_guard", maxTicks = 300)
    public void towerGuardFloor(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        TowerSystem.testReset(s);
        TowerSystem.testArena(x -> h.getLevel(), origin(h));
        TowerRun.quick = true;
        ServerPlayer sp = player(h, 60);
        String key = TowerSystem.myKey(sp);
        TowerSystem.testRecord(key, sp.getGameProfile().name(), "swordsman", "", 29, 100_000, 1);
        h.assertTrue(TowerRun.enter(sp) == null && TowerRun.state(sp).startsWith("intro 30 "), "floor 30 " + TowerRun.state(sp));
        Tower.Floor f = Tower.floor(30);
        h.assertTrue(f.guard() && f.big() && f.beyond(), "30 = big guard beyond cap");
        h.runAfterDelay(3, () -> {
            List<RpgMonster> mobs = TowerRun.mobs(sp);
            RpgMonster guard = TowerRun.guard(sp);
            h.assertTrue(guard != null && mobs.contains(guard) && mobs.size() == 1 + f.waves().get(0).stream().mapToInt(Tower.Spawn::count).sum(),
                    "guard + adds " + mobs.size() + " guard " + guard);
            Monsters.Kind k = Monsters.kindOf(guard);
            h.assertTrue(k != null && k.key().equals(f.guardKey()), "guard kind " + (k == null ? null : k.key()) + " want " + f.guardKey());
            double want = k.hp() * f.hpMult() * f.guardHp();
            h.assertTrue(Math.abs(guard.getMaxHealth() - want) / want < 0.01, "guard hp " + guard.getMaxHealth() + " want " + want);
            // 크기: 제 크기 × 배율 — 같은 종류 졸개보다 큼
            double sc = guard.getAttribute(Attributes.SCALE).getBaseValue();
            h.assertTrue(Math.abs(sc - TowerRun.guardScale(k.scale(), f.guardScale())) < 1e-6 && sc > k.scale() * 1.2, "guard scale " + sc + " own " + k.scale());
            for (RpgMonster m : mobs) {
                if (m == guard) continue;
                Monsters.Kind mk = Monsters.kindOf(m);
                double ms = m.getAttribute(Attributes.SCALE).getBaseValue();
                h.assertTrue(mk != null && ms < sc && m.getMaxHealth() < guard.getMaxHealth(),
                        "add " + (mk == null ? null : mk.key()) + " smaller (" + ms + ") · weaker than the guard");
            }
            double atk = Monsters.hitMult.applyAsDouble(guard);
            h.assertTrue(Math.abs(atk - f.atkMult() * f.guardAtk()) < 1e-6, "guard attack mult " + atk);
            RpgMonster g = guard;
            h.runAfterDelay(4, () -> {
                h.assertTrue(Monsters.labelOf(g) != null && Monsters.labelOf(g).contains("수문장"), "guard label " + Monsters.labelOf(g));
                h.assertTrue(TowerRun.quit(sp) && TowerRun.state(sp).startsWith("fail 30"), "quit while fighting = fail");
                h.assertTrue(TowerSystem.testFloor(key) == 29, "record unchanged");
                h.runAfterDelay(TowerRun.FAIL_OUT_TICKS + 5, () -> {
                    h.assertTrue(!TowerRun.inRun(sp) && g.isRemoved(), "out · guard removed");
                    bye(h, sp);
                    h.succeed();
                });
            });
        });
    }

    @GameTest(environment = "mmorpg:tower_settle", maxTicks = 60)
    public void towerBoardsAndSettle(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        TowerSystem.testReset(s);
        ServerPlayer sp = player(h, 60);
        String me = TowerSystem.myKey(sp);
        long now = System.currentTimeMillis();
        TowerSystem.testRecord("a", "A", "swordsman", "swordmaster", 25, 90_000, now - 5000);
        TowerSystem.testRecord("b", "B", "swordsman", "bloodknight", 25, 80_000, now - 4000);
        TowerSystem.testRecord(me, "Me", "priest", "warlock", 30, 200_000, now - 3000);
        TowerSystem.testRecord("d", "D", "mage", "", 5, 10_000, now - 2000);
        // 같은 층이면 더 짧은 시간만 기록 고침 · 낮은 층은 고치지 않음
        h.assertTrue(!TowerSystem.testRecord("a", "A", "swordsman", "swordmaster", 25, 95_000, now) && TowerSystem.board("all").stream()
                .filter(r -> r.key().equals("a")).findFirst().get().ms() == 90_000, "slower same floor ignored");
        h.assertTrue(!TowerSystem.testRecord("a", "A", "swordsman", "swordmaster", 25, 85_000, now - 5000), "faster same floor (not first)");
        List<Tower.Rec> all = TowerSystem.board("all");
        h.assertTrue(all.size() == 4 && all.get(0).key().equals(me) && all.get(1).key().equals("b") && all.get(2).key().equals("a") && all.get(3).key().equals("d"),
                "overall order " + all);
        h.assertTrue(TowerSystem.board("job:swordsman").size() == 2 && TowerSystem.board("job:swordmaster").size() == 1
                && TowerSystem.board("job:bloodknight").get(0).key().equals("b") && TowerSystem.board("job:warlock").get(0).key().equals(me), "job · advance boards");
        // 정산 (들어와 있는 캐릭터는 바로 받음 — 나간 캐릭터는 받을 보상)
        var adv = Icon.itemById(MainQuests.rewardItemId("ticket_adv"));
        var tk = Icon.itemById(MainQuests.rewardItemId("ticket"));
        int adv0 = Inv.count(sp, adv), tk0 = Inv.count(sp, tk);
        TowerSystem.testWeekEnd(now - 1);
        h.assertTrue(TowerSystem.settleNow(s), "settled");
        h.assertTrue(Cosmetics.owns(sp, "title_tower_peak") && Cosmetics.owns(sp, "aura_tower") && Cosmetics.owns(sp, "title_tower_priest")
                && Cosmetics.owns(sp, "title_tower_warlock") && Cosmetics.owns(sp, "skin_warlock") && !Cosmetics.owns(sp, "title_tower_conqueror"), "my cosmetics (online → given)");
        h.assertTrue(Inv.count(sp, adv) - adv0 == 3 + 1 && Inv.count(sp, tk) - tk0 == 2, "my tickets " + (Inv.count(sp, adv) - adv0) + " " + (Inv.count(sp, tk) - tk0));
        h.assertTrue(TowerSystem.testPending(me).isEmpty(), "nothing left pending for me");
        List<Map<String, Object>> bp = TowerSystem.testPending("b");
        String bc = bp.isEmpty() ? "" : String.valueOf(bp.get(0).get("cos"));
        h.assertTrue(bp.size() == 1 && bc.contains("title_tower_conqueror") && bc.contains("title_tower_swordsman") && bc.contains("title_tower_bloodknight")
                && ((Number) bp.get(0).get("adv")).intValue() == 2 + 1 && ((Number) bp.get(0).get("ticket")).intValue() == 2, "B rewards (offline → pending) " + bp);
        String ac = String.valueOf(TowerSystem.testPending("a").get(0).get("cos"));
        h.assertTrue(ac.contains("title_tower_conqueror") && ac.contains("title_tower_swordmaster") && !ac.contains("title_tower_swordsman"), "A rewards " + ac);
        h.assertTrue(TowerSystem.testPending("d").isEmpty(), "below min floor → nothing");
        h.assertTrue(TowerSystem.board("all").isEmpty() && TowerSystem.testFloor(me) == 0, "week cleared");
        h.assertTrue(!TowerSystem.lastTop("all").isEmpty() && "Me".equals(TowerSystem.lastTop("all").get(0).get(0)), "last week top " + TowerSystem.lastTop("all"));
        h.assertTrue(TowerSystem.testWeekEndNow() > now, "next week end ahead");
        // 층 보상 (10층 · 5층)
        h.assertTrue(Tower.floorReward(10).ticket() == 1 && Tower.floorReward(5).gold() == 2, "floor rewards");
        bye(h, sp);
        h.succeed();
    }
}
