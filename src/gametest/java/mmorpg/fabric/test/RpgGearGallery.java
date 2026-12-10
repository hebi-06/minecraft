package mmorpg.fabric.test;

import java.util.ArrayList;
import java.util.List;
import mmorpg.fabric.npc.Dummy;
import mmorpg.fabric.npc.TrainingDummy;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 4단계 사진첩 (화면 시험): 2026-12-04 섬 갑옷 (희귀 사막 · 초월 무스펠) 을 입은 모습 — 입어도 보이지 않아야 함 (3인칭 앞 · 뒤, 마네킹 둘), 가방 화면의 갑옷 설명
 * (주옵션 · 부옵션 · 특수 능력) · 재료 그림, 방패 성벽 섬 컨셉 넷 × 부위 넷 아이콘 (등급마다), 훈련용 허수아비 (맞기 전 · 흔들림 · 머리 위 기록).
 * 사진 이름 a_&lt;세트&gt;_front / _back · am_&lt;세트&gt; · a_inventory · a_inventory_more · d_dummy_* → ci-logs 의 shots/.
 */
@SuppressWarnings("UnstableApiUsage")
public final class RpgGearGallery implements FabricClientGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-gear-gallery");
    /** 2026-12-04 섬 갑옷: 사진 이름 → 입힐 갑옷 (섬 · 컨셉 · 등급) — 입어도 보이지 않아야 함 */
    private static final String[][] SETS = {
        {"sands_crit", "sands", "crit", "rare"},
        {"muspel_critDmg", "muspel", "critDmg", "transcend"},
    };
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] SLOT_ARGS = {"armor.head", "armor.chest", "armor.legs", "armor.feet"};

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (RpgProdSmoke.active() || !RpgProdSmoke.only("gear")) return; // 배포 환경 시험 (prodClient) 은 짧은 시험만 · 고른 시험만 (MMORPG_ONLY)
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder()
                .adjustSettings(c -> c.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL))
                .create()) {
            TestServerContext server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("time set 6000");
            server.runCommand("weather clear");
            server.runCommand("gamerule doDaylightCycle false");
            server.runCommand("tp @a 0.5 -60 0.5 0 0");
            server.runCommand("xp set @a 60 levels");
            for (String st : List.of("str", "dex", "int", "vit")) server.runCommand("execute as @a run rpg set " + st + " 200");
            ctx.runOnClient(mc -> mc.options.chatVisibility().set(ChatVisiblity.HIDDEN));
            ctx.waitTicks(20);
            armor(ctx, server);
            inventory(ctx, server);
            inventoryMore(ctx, server);
            dummy(ctx, server);
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        }
    }

    /** 그 세트의 한 부위 (등급 · 부옵션 굴림 — 서버에서) */
    private static ItemStack piece(String[] set, int piece) {
        return mmorpg.fabric.gear.ArmorData.roll(mmorpg.core.ArmorGear.def(set[1], set[2], mmorpg.core.ArmorGear.PIECES.get(piece)), set[3], () -> 0.5);
    }

    /** 플레이어에게 그 세트를 입힘 (서버) */
    private static void wear(TestServerContext server, String[] set) {
        server.runOnServer(s -> {
            var sp = s.getPlayerList().getPlayers().get(0);
            for (int i = 0; i < 4; i++) sp.setItemSlot(SLOTS[i], piece(set, i));
        });
    }

    /** 세트마다: 플레이어가 입고 3인칭 앞 · 뒤, 마네킹 둘 (옆 · 앞 — 플레이어는 1인칭으로 봄) */
    private static void armor(ClientGameTestContext ctx, TestServerContext server) {
        List<Mannequin> ms = mannequins(server, new float[][] {{-1.0F, -3.0F, -90F}, {1.6F, -3.0F, 0F}});
        for (String[] set : SETS) {
            wear(server, set);
            server.runOnServer(s -> {
                for (Mannequin m : ms) for (int i = 0; i < 4; i++) m.setItemSlot(SLOTS[i], piece(set, i));
            });
            ctx.getInput().lookAt(180F, 12F);
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
            ctx.waitTicks(6);
            ctx.takeScreenshot(TestScreenshotOptions.of("am_" + set[0]).withSize(960, 540));
            ctx.getInput().lookAt(0F, 0F);
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            ctx.waitTicks(4);
            ctx.takeScreenshot(TestScreenshotOptions.of("a_" + set[0] + "_front").withSize(960, 540));
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            ctx.waitTicks(4);
            ctx.takeScreenshot(TestScreenshotOptions.of("a_" + set[0] + "_back").withSize(960, 540));
            boolean worn = server.computeOnServer(s -> {
                var sp = s.getPlayerList().getPlayers().get(0);
                for (EquipmentSlot slot : SLOTS) if (sp.getItemBySlot(slot).isEmpty()) return false;
                return true;
            });
            LOG.info("[gear-gallery] armor {} worn={}", set[0], worn);
        }
        server.runOnServer(s -> ms.forEach(Mannequin::discard));
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        ctx.getInput().lookAt(0F, 0F);
    }

    private static List<Mannequin> mannequins(TestServerContext server, float[][] at) {
        return server.computeOnServer(s -> {
            ServerLevel level = s.getPlayerList().getPlayers().get(0).level();
            List<Mannequin> list = new ArrayList<>();
            for (float[] a : at) {
                Mannequin m = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.COMMAND);
                m.snapTo(a[0], -60, a[1], a[2], 0F);
                m.setYHeadRot(a[2]);
                m.setYBodyRot(a[2]);
                level.addFreshEntity(m);
                list.add(m);
            }
            return list;
        });
    }

    /** 가방 화면: 초월 무스펠 세트를 입고 핫바에 재료 몇 개, 투구 칸 위에 마우스 (설명 — 주옵션 · 부옵션 넷 · 특수 능력 · 방어력) */
    private static void inventory(ClientGameTestContext ctx, TestServerContext server) {
        wear(server, SETS[1]);
        String[] mats = {"rpg:star_ore", "rpg:enhance_stone", "rpg:kraken_eye", "rpg:muspel_heart", "rpg:loot_troll", "rpg:rune_shard", "rpg:npc_tool"};
        int slot = 0;
        for (String m : mats) {
            if (BuiltInRegistries.ITEM.containsKey(Identifier.parse(m))) server.runCommand("item replace entity @a hotbar." + slot++ + " with " + m + (m.equals("rpg:npc_tool") ? "" : " 5"));
            else LOG.warn("[gear-gallery] no material {}", m);
        }
        ctx.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        ctx.waitTicks(5);
        double[] at = ctx.computeOnClient(mc -> {
            var sc = mc.gui.screen();
            double k = (double) mc.getWindow().getScreenWidth() / sc.width;
            double left = (sc.width - 176) / 2.0;
            double top = (sc.height - 166) / 2.0;
            return new double[] {(left + 8 + 8) * k, (top + 8 + 18 + 8) * k};
        });
        ctx.getInput().setCursorPos(at[0], at[1]);
        ctx.waitTicks(5);
        ctx.takeScreenshot(TestScreenshotOptions.of("a_inventory").withSize(1280, 720));
        ctx.setScreen(() -> null);
        LOG.info("[gear-gallery] inventory");
    }

    /**
     * 2026-12-04 섬 갑옷 아이콘 · 설명: 방패 성벽 섬의 등급마다 첫 세트 × 부위 넷 (줄마다 등급 — 희귀 · 고귀 · 영웅 · 초월, 2026-12-10 등급마다 컨셉이 다름) 을 가방 줄에,
     * 첫 칸 (희귀 투구) 에 마우스 (a_inventory_more)
     */
    private static void inventoryMore(ClientGameTestContext ctx, TestServerContext server) {
        int slot = 16;
        server.runOnServer(s -> {
            var sp = s.getPlayerList().getPlayers().get(0);
            mmorpg.core.ArmorGear.Island isle = mmorpg.core.ArmorGear.island("shieldwall");
            String[] grades = {"rare", "noble", "hero", "transcend"};
            for (int c = 0; c < 4; c++) {
                for (int p = 0; p < 4; p++) {
                    mmorpg.core.ArmorGear.Def d = mmorpg.core.ArmorGear.def(isle.key(), mmorpg.core.ArmorGear.sets(isle.key(), grades[c]).get(0), mmorpg.core.ArmorGear.PIECES.get(p));
                    sp.getInventory().setItem(9 + c * 4 + p, mmorpg.fabric.gear.ArmorData.roll(d, grades[c], () -> 0.5));
                }
            }
        });
        ctx.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        ctx.waitTicks(5);
        double[] at = ctx.computeOnClient(mc -> {
            var sc = mc.gui.screen();
            double k = (double) mc.getWindow().getScreenWidth() / sc.width;
            double left = (sc.width - 176) / 2.0;
            double top = (sc.height - 166) / 2.0;
            return new double[] {(left + 8 + 8) * k, (top + 84 + 8) * k};
        });
        ctx.getInput().setCursorPos(at[0], at[1]);
        ctx.waitTicks(5);
        ctx.takeScreenshot(TestScreenshotOptions.of("a_inventory_more").withSize(1280, 720));
        ctx.setScreen(() -> null);
        for (int i = 0; i < slot; i++) server.runCommand("item replace entity @a inventory." + i + " with air");
        LOG.info("[gear-gallery] inventory more");
    }

    /** 플레이어 가까이의 훈련용 허수아비를 한 번 때림 (서버 — 피해 숫자 · 흔들림 · 머리 위 기록) */
    private static void hitDummy(TestServerContext server, float amount) {
        server.runOnServer(s -> {
            var sp = s.getPlayerList().getPlayers().get(0);
            for (TrainingDummy d : sp.level().getEntitiesOfClass(TrainingDummy.class, sp.getBoundingBox().inflate(16), e -> true)) {
                d.setInvulnerableTime(0);
                d.damageCooldownTime = 0;
                d.hurtServer(sp.level(), sp.damageSources().playerAttack(sp), amount);
            }
        });
    }

    /**
     * 훈련용 허수아비 (/dummy — 눈앞 3칸, 나를 봄): 맞기 전 (d_dummy_idle), 맞은 직후 흔들림 (d_dummy_hit_t2 · t5 · t9),
     * 여러 번 맞은 뒤 머리 위 기록 (d_dummy_label), 옆에서 맞은 직후 (d_dummy_side)
     */
    private static void dummy(ClientGameTestContext ctx, TestServerContext server) {
        server.runCommand("tp @a 0.5 -60 0.5 0 0");
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        ctx.getInput().lookAt(0F, -4F);
        server.runCommand("execute as @a at @a run dummy");
        ctx.waitTicks(15);
        ctx.takeScreenshot(TestScreenshotOptions.of("d_dummy_idle").withSize(960, 540));
        hitDummy(server, 37.5F);
        ctx.waitTicks(2);
        ctx.takeScreenshot(TestScreenshotOptions.of("d_dummy_hit_t2").withSize(960, 540));
        ctx.waitTicks(3);
        ctx.takeScreenshot(TestScreenshotOptions.of("d_dummy_hit_t5").withSize(960, 540));
        ctx.waitTicks(4);
        ctx.takeScreenshot(TestScreenshotOptions.of("d_dummy_hit_t9").withSize(960, 540));
        for (float amount : new float[] {120F, 8.4F, 1530F}) {
            ctx.waitTicks(12);
            hitDummy(server, amount);
        }
        ctx.waitTicks(25);
        ctx.takeScreenshot(TestScreenshotOptions.of("d_dummy_label").withSize(960, 540));
        String label = server.computeOnServer(s -> {
            var sp = s.getPlayerList().getPlayers().get(0);
            for (TrainingDummy d : sp.level().getEntitiesOfClass(TrainingDummy.class, sp.getBoundingBox().inflate(16), e -> true)) return Dummy.labelOf(d);
            return null;
        });
        LOG.info("[gear-gallery] dummy label {}", label == null ? null : label.replace('\n', '|'));
        server.runCommand("tp @a 3.5 -60 3.5 90 0");
        ctx.getInput().lookAt(90F, -4F);
        ctx.waitTicks(5);
        hitDummy(server, 64F);
        ctx.waitTicks(3);
        ctx.takeScreenshot(TestScreenshotOptions.of("d_dummy_side").withSize(960, 540));
        server.runCommand("execute as @a at @a run dummy clear");
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        ctx.getInput().lookAt(0F, 0F);
        LOG.info("[gear-gallery] dummy");
    }
}
