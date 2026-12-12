package mmorpg.fabric.test;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.ArmorGear;
import mmorpg.core.Economy;
import mmorpg.core.Weapons;
import mmorpg.fabric.RpgItems;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.gear.ArmorData;
import mmorpg.fabric.gear.ArmorSystem;
import mmorpg.fabric.gear.GearCubes;
import mmorpg.fabric.smith.Salvage;
import mmorpg.fabric.smith.ArmorEnhance;
import mmorpg.fabric.smith.Smith;
import mmorpg.fabric.smith.SmithUi;
import mmorpg.fabric.ui.Forms;
import mmorpg.fabric.ui.Icon;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 2026-12-04 사진첩 (화면 시험, only=armorgear — 예전 voidarmor 자리): 갑옷 개편.
 * <ul>
 *   <li>입은 모습 — 갑옷이 보이지 않아야 함 (3인칭 앞 · 뒤, 마네킹 둘)</li>
 *   <li>가방: 방패 성벽 섬 컨셉 넷 × 부위 넷 (줄마다 등급) · 초월 설명 (주옵션 · 부옵션 넷 · 특수 능력)</li>
 *   <li>2026-12-11 장비 큐브: 가방의 섬마다 큐브 · 설명 → 큐브 열기 연출 (초월 — 떠오름 · 등급 색이 오름 · 터짐 · 갑옷이 빨려 듦, 1 · 3인칭) → 열 개 한 번에</li>
 *   <li>2026-12-11 장비 분해 (상자 창 — 예전 갑옷 제작 자리): 목록 · 바로 분해 · 확인 창 (영웅) · 큐브 묶음 (하나 / 모두) · 한꺼번에</li>
 *   <li>갑옷 강화 (상자 창 — 무기 강화 창의 갑옷 탭) → 확인 → 망치질 → +11</li>
 *   <li>대장장이 전용 창 (모드 클라이언트): 갑옷 강화 탭 · 제작 탭의 장비 분해 쪽</li>
 *   <li>갑옷 상점 · 핫바 (평타 직후 — 하얀 쿨다운 덮개가 없어야 함)</li>
 * </ul>
 * 사진 이름 ag_* → ci-logs 의 shots/.
 */
@SuppressWarnings("UnstableApiUsage")
public final class RpgArmorGearGallery implements FabricClientGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-armorgear-gallery");
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private final List<String> failures = new ArrayList<>();

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (RpgProdSmoke.active() || !RpgProdSmoke.only("armorgear")) return; // 배포 환경 시험 (prodClient) 은 짧은 시험만 · 고른 시험만 (MMORPG_ONLY)
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder()
                .adjustSettings(c -> c.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL))
                .create()) {
            TestServerContext server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("time set 6000");
            server.runCommand("weather clear");
            server.runCommand("gamerule doDaylightCycle false");
            server.runCommand("gamerule doMobSpawning false");
            server.runCommand("tp @a 0.5 -60 0.5 0 0");
            server.runCommand("xp set @a 50 levels");
            for (String st : List.of("str", "dex", "int", "vit")) server.runCommand("execute as @a run rpg set " + st + " 200");
            ctx.runOnClient(mc -> mc.options.chatVisibility().set(ChatVisiblity.HIDDEN));
            ctx.waitTicks(20);
            worn(ctx, server);
            inventory(ctx, server);
            cubes(ctx, server);
            autoSalvage(ctx, server);
            salvage(ctx, server);
            salvageWeapons(ctx, server);
            enhance(ctx, server);
            smithUi(ctx, server);
            shop(ctx, server);
            hotbar(ctx, server);
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        }
        LOG.info("[armorgear-gallery] done, {} failed", failures.size());
        if (!failures.isEmpty()) throw new AssertionError("armorgear gallery: " + String.join(" / ", failures));
    }

    private static ServerPlayer player(MinecraftServer s) {
        return s.getPlayerList().getPlayers().get(0);
    }

    /** 그 섬 · 컨셉의 부위 (등급 · 부옵션은 가운데 값으로 굴림) */
    private static ItemStack piece(String island, String concept, int piece, String grade) {
        return ArmorData.roll(ArmorGear.def(island, concept, ArmorGear.PIECES.get(piece)), grade, () -> 0.5);
    }

    private static void wear(TestServerContext server, String island, String concept, String grade) {
        server.runOnServer(s -> {
            ServerPlayer sp = player(s);
            for (int i = 0; i < 4; i++) sp.setItemSlot(SLOTS[i], piece(island, concept, i, grade));
        });
    }

    private static List<Mannequin> mannequins(TestServerContext server, float[][] at) {
        return server.computeOnServer(s -> {
            ServerLevel level = player(s).level();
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

    /** 입은 모습: 초월 무스펠 세트 (보이지 않아야 함) — 마네킹 둘 (옆 · 앞), 3인칭 앞 · 뒤 */
    private void worn(ClientGameTestContext ctx, TestServerContext server) {
        wear(server, "muspel", "atk", "transcend");
        List<Mannequin> ms = mannequins(server, new float[][] {{-1.0F, -3.0F, -90F}, {1.6F, -3.0F, 0F}});
        server.runOnServer(s -> {
            for (Mannequin m : ms) for (int i = 0; i < 4; i++) m.setItemSlot(SLOTS[i], piece("cape", "def", i, "transcend"));
        });
        ctx.getInput().lookAt(180F, 12F);
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        ctx.waitTicks(8);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_mannequins").withSize(960, 540));
        ctx.getInput().lookAt(0F, 0F);
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        ctx.waitTicks(5);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_front").withSize(960, 540));
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        ctx.waitTicks(5);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_back").withSize(960, 540));
        boolean kept = server.computeOnServer(s -> {
            for (EquipmentSlot slot : SLOTS) if (player(s).getItemBySlot(slot).isEmpty()) return false;
            return true;
        });
        if (!kept) failures.add("transcend set taken off");
        double red = server.computeOnServer(s -> mmorpg.fabric.gear.ArmorSystem.reduction(player(s)));
        LOG.info("[armorgear-gallery] worn kept={} reduction={}", kept, red);
        server.runOnServer(s -> ms.forEach(Mannequin::discard));
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        ctx.getInput().lookAt(0F, 0F);
    }

    /** 가방: 방패 성벽 섬의 등급마다 첫 세트 × 부위 넷 (줄마다 등급 — 희귀 · 고귀 · 영웅 · 초월, 2026-12-10 등급마다 컨셉이 다름) + 섬마다 갑옷 (핫바), 초월 투구 (입은 칸) 에 마우스 */
    private void inventory(ClientGameTestContext ctx, TestServerContext server) {
        server.runOnServer(s -> {
            ServerPlayer sp = player(s);
            sp.getInventory().clearContent(); // (갑옷 칸도 비움 — 아래에서 다시 입힘)
            for (int i = 0; i < 4; i++) sp.setItemSlot(SLOTS[i], piece("muspel", "atk", i, "transcend"));
            ArmorGear.Island isle = ArmorGear.island("shieldwall");
            String[] grades = {"rare", "noble", "hero", "transcend"};
            for (int c = 0; c < 4; c++) {
                for (int p = 0; p < 4; p++) sp.getInventory().setItem(9 + c * 4 + p, piece(isle.key(), ArmorGear.sets(isle.key(), grades[c]).get(0), p, grades[c]));
            }
            List<ArmorGear.Island> all = ArmorGear.islands();
            for (int i = 0; i < 9 && i < all.size(); i++) sp.getInventory().setItem(i, piece(all.get(i).key(), all.get(i).concepts().get(0), 1, "common"));
            for (int i = 9; i < all.size() && 16 + i < 36; i++) sp.getInventory().setItem(16 + i, piece(all.get(i).key(), all.get(i).concepts().get(0), 1, "common"));
        });
        ctx.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        ctx.waitTicks(5);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_inventory").withSize(1280, 720));
        double[] helmet = ctx.computeOnClient(mc -> {
            var sc = mc.gui.screen();
            double k = (double) mc.getWindow().getScreenWidth() / sc.width;
            double left = (sc.width - 176) / 2.0;
            double top = (sc.height - 166) / 2.0;
            return new double[] {(left + 8 + 8) * k, (top + 8 + 8) * k, (left + 8 + 3 * 18 + 8) * k, (top + 84 + 18 + 8) * k}; // 입은 투구 · 가방 21 (초월 투구)
        });
        ctx.getInput().setCursorPos(helmet[0], helmet[1]);
        ctx.waitTicks(5);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_inventory_worn_tooltip").withSize(1280, 720));
        ctx.getInput().setCursorPos(helmet[2], helmet[3]);
        ctx.waitTicks(5);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_inventory_transcend_tooltip").withSize(1280, 720));
        ctx.setScreen(() -> null);
        server.runCommand("clear @a");
        LOG.info("[armorgear-gallery] inventory");
    }

    // ------------------------------------------------------------ 큐브 자동분해 (2026-12-12)

    /**
     * 2026-12-12 큐브 자동분해 (사용자 "인터페이스 하단에 큐브 자동분해 넣을거임 한번 누르면 일반등급이하 분해 한번 더 누르면 희귀 등급 이하 분해 이런식으로 쭉쭉"):
     * 화면 왼쪽 아래 표시 (꺼짐) → 키 한 번 (일반 이하 — 번쩍임) → 한 번 더 (희귀 이하) → 큐브 하나 (일반이 나옴 → 금화가 튀어나와 지갑으로) →
     * 열 개 한 번에 (섞여 나옴 — 채팅 요약에 분해된 수 · 골드) → 가방 (남은 갑옷만). 키가 바닐라 키와 겹치지 않는지도 봄
     */
    private void autoSalvage(ClientGameTestContext ctx, TestServerContext server) {
        server.runOnServer(s -> {
            ServerPlayer sp = player(s);
            sp.getInventory().clearContent();
            Wallet.set(sp, Economy.Kind.GOLD, 0);
            mmorpg.fabric.gear.CubeAuto.set(sp, 0);
            sp.getInventory().setItem(2, GearCubes.stack(ArmorGear.island("sands"), 11));
        });
        ctx.setScreen(() -> null);
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        ctx.getInput().pressKey(options -> options.keyHotbarSlots[2]);
        ctx.getInput().lookAt(0F, -8F);
        ctx.waitTicks(10);
        // 키: 기본 키가 다른 키 (디버그 — F3 과 함께 — 는 빼고) 와 겹치지 않음
        String[] keys = ctx.computeOnClient(mc -> {
            net.minecraft.client.KeyMapping mine = mmorpg.fabric.client.MmorpgClient.cubeAutoKey;
            StringBuilder table = new StringBuilder();
            List<String> same = new ArrayList<>();
            for (net.minecraft.client.KeyMapping k : mc.options.keyMappings) {
                table.append(k.getName()).append('=').append(k.getDefaultKey().getName()).append(' ');
                if (k != mine && !k.getCategory().equals(net.minecraft.client.KeyMapping.Category.DEBUG) && k.getDefaultKey().equals(mine.getDefaultKey())) same.add(k.getName());
            }
            return new String[] {table.toString(), String.join(", ", same), mmorpg.fabric.client.ClientSkillBar.shortKey(mine)};
        });
        LOG.info("[armorgear-gallery] default keys: {}", keys[0]);
        LOG.info("[armorgear-gallery] auto salvage key label '{}' shared with '{}'", keys[2], keys[1]);
        if (!keys[1].isEmpty()) failures.add("auto salvage key shares its default key with " + keys[1]);
        if (!"F7".equals(keys[2])) failures.add("auto salvage key label '" + keys[2] + "' (want F7)");
        // 표시: 지갑 바로 위 · 체력 줄의 하트 앞에서 끝남 · 채팅 줄 아래
        String fit = ctx.computeOnClient(mc -> {
            int w = mc.getWindow().getGuiScaledWidth();
            int h = mc.getWindow().getGuiScaledHeight();
            if (!mmorpg.fabric.client.ClientCubeAuto.available() || mmorpg.fabric.client.ClientCubeAuto.step() != 0 || !mmorpg.fabric.client.CubeAutoHud.visible()) {
                return "not shown: available " + mmorpg.fabric.client.ClientCubeAuto.available() + " step " + mmorpg.fabric.client.ClientCubeAuto.step();
            }
            int[] b = mmorpg.fabric.client.CubeAutoHud.box(w, h);
            int[] wb = mmorpg.fabric.client.WalletHud.box(w, h);
            boolean ok = b[1] + b[3] <= wb[1] + 1 && b[1] >= h - 40 && b[0] >= 0 && b[0] + b[2] <= w / 2 - 124 - 1 && b[3] == 10;
            return ok ? "" : "box " + java.util.Arrays.toString(b) + " wallet " + java.util.Arrays.toString(wb) + " gui " + w + "x" + h;
        });
        if (!fit.isEmpty()) failures.add("auto salvage hud: " + fit);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_auto_hud_off").withSize(1280, 720));
        // 키 한 번: 일반 이하 (번쩍이는 중) → 한 번 더: 희귀 이하
        ctx.getInput().pressKey(mmorpg.fabric.client.MmorpgClient.cubeAutoKey);
        ctx.waitTicks(4);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_auto_hud_common_flash").withSize(1280, 720));
        int c1 = ctx.computeOnClient(mc -> mmorpg.fabric.client.ClientCubeAuto.step());
        int s1 = server.computeOnServer(s -> mmorpg.fabric.gear.CubeAuto.step(player(s)));
        if (c1 != 1 || s1 != 1) failures.add("one key press → step 1: client " + c1 + " server " + s1);
        ctx.getInput().pressKey(mmorpg.fabric.client.MmorpgClient.cubeAutoKey);
        ctx.waitTicks(25);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_auto_hud_rare").withSize(1280, 720));
        int c2 = ctx.computeOnClient(mc -> mmorpg.fabric.client.ClientCubeAuto.step());
        int s2 = server.computeOnServer(s -> mmorpg.fabric.gear.CubeAuto.step(player(s)));
        String label = ctx.computeOnClient(mc -> mmorpg.fabric.client.CubeAutoHud.stepText(mmorpg.fabric.client.ClientCubeAuto.step()));
        if (c2 != 2 || s2 != 2 || !"희귀 이하".equals(label)) failures.add("two key presses → step 2: client " + c2 + " server " + s2 + " '" + label + "'");
        String fit2 = ctx.computeOnClient(mc -> {
            int w = mc.getWindow().getGuiScaledWidth();
            int h = mc.getWindow().getGuiScaledHeight();
            int[] b = mmorpg.fabric.client.CubeAutoHud.box(w, h);
            return b[0] + b[2] <= w / 2 - 124 - 1 ? "" : "box " + java.util.Arrays.toString(b) + " gui " + w + "x" + h;
        });
        if (!fit2.isEmpty()) failures.add("auto salvage hud runs into the health bar when on: " + fit2);
        // 큐브 하나: 일반이 나옴 → 갑옷 대신 금화가 튀어나와 지갑으로
        int opened = server.computeOnServer(s -> {
            ArmorSystem.rand = () -> 0.0;
            int n = GearCubes.open(player(s), net.minecraft.world.InteractionHand.MAIN_HAND, false);
            ArmorSystem.rand = Math::random;
            return n;
        });
        if (opened != 1 || GearCubes.lastAutoCount != 1) failures.add("auto salvage open: " + opened + " auto " + GearCubes.lastAutoCount);
        ctx.waitTicks(28);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_auto_cube_burst").withSize(1280, 720));
        ctx.waitTicks(4);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_auto_cube_coin").withSize(1280, 720));
        ctx.waitTicks(16);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_auto_cube_after").withSize(1280, 720));
        long gold1 = server.computeOnServer(s -> Wallet.get(player(s), Economy.Kind.GOLD));
        int armor1 = server.computeOnServer(s -> armorCount(s, null));
        if (gold1 != 1 || armor1 != 0) failures.add("one common piece → gold 1, no armor: gold " + gold1 + " armor " + armor1);
        // 열 개 한 번에 (정해진 난수 — 섞여 나옴): 희귀 이하는 골드, 그 위는 가방 — 채팅 요약을 보이게
        ctx.runOnClient(mc -> mc.options.chatVisibility().set(ChatVisiblity.FULL));
        int[] multi = server.computeOnServer(s -> {
            long[] seed = {20261212L};
            ArmorSystem.rand = () -> {
                seed[0] = seed[0] * 6364136223846793005L + 1442695040888963407L;
                return ((seed[0] >>> 11) & ((1L << 53) - 1)) / (double) (1L << 53);
            };
            int n = GearCubes.open(player(s), net.minecraft.world.InteractionHand.MAIN_HAND, true);
            ArmorSystem.rand = Math::random;
            return new int[] {n, GearCubes.lastAutoCount, GearCubes.lastOpened.size(), (int) GearCubes.lastAutoGold};
        });
        if (multi[0] != 10 || multi[1] + multi[2] != 10) failures.add("ten at once with auto salvage: " + java.util.Arrays.toString(multi));
        ctx.waitTicks(29);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_auto_multi_burst").withSize(1280, 720));
        ctx.waitTicks(10);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_auto_multi_coins").withSize(1280, 720));
        ctx.waitTicks(40);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_auto_multi_after").withSize(1280, 720));
        long gold2 = server.computeOnServer(s -> Wallet.get(player(s), Economy.Kind.GOLD));
        int armor2 = server.computeOnServer(s -> armorCount(s, null));
        int coins = server.computeOnServer(s -> RpgGearTests.countIn(player(s), mmorpg.fabric.economy.EconomyItems.coin(Economy.Kind.GOLD)));
        LOG.info("[armorgear-gallery] auto salvage ten: salvaged {} kept {} gold {} (wallet {} armor {} coin items {})", multi[1], multi[2], multi[3], gold2, armor2, coins);
        if (gold2 != 1 + multi[3] || armor2 != multi[2] || coins != 0) failures.add("after ten: gold " + gold2 + " (want " + (1 + multi[3]) + ") armor " + armor2 + " (want " + multi[2] + ") coins " + coins);
        ctx.runOnClient(mc -> mc.options.chatVisibility().set(ChatVisiblity.HIDDEN));
        // 가방: 남은 갑옷만 (가방 창 아래로 표시가 보임)
        ctx.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        ctx.waitTicks(5);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_auto_inventory").withSize(1280, 720));
        ctx.setScreen(() -> null);
        // 끝까지: 고귀 이하 → 영웅 이하 → 꺼짐
        ctx.getInput().pressKey(mmorpg.fabric.client.MmorpgClient.cubeAutoKey);
        ctx.waitTicks(4);
        ctx.getInput().pressKey(mmorpg.fabric.client.MmorpgClient.cubeAutoKey);
        ctx.waitTicks(4);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_auto_hud_hero_flash").withSize(1280, 720));
        int s4 = server.computeOnServer(s -> mmorpg.fabric.gear.CubeAuto.step(player(s)));
        ctx.getInput().pressKey(mmorpg.fabric.client.MmorpgClient.cubeAutoKey);
        ctx.waitTicks(6);
        int s0 = server.computeOnServer(s -> mmorpg.fabric.gear.CubeAuto.step(player(s)));
        int c0 = ctx.computeOnClient(mc -> mmorpg.fabric.client.ClientCubeAuto.step());
        if (s4 != 4 || s0 != 0 || c0 != 0) failures.add("up to hero, then off: " + s4 + " → " + s0 + " (client " + c0 + ")");
        server.runCommand("clear @a");
        ctx.getInput().lookAt(0F, 0F);
        LOG.info("[armorgear-gallery] auto salvage: one → gold {}, ten → {} salvaged · {} kept", gold1, multi[1], multi[2]);
    }

    /**
     * 2026-12-12 무기 분해 (사용자 "골드 벌리게 해도 상관 없음 오히려 바라던거임") — 장비 분해 쪽: 핫바의 서리 검 (확인 창) · 가방의 대나무 단검 (바로) · 강화한
     * 별철 도끼 · 레바테인 마검 + 갑옷 · 큐브, 상점에서 산 강철 검은 목록에 없음. 윗줄에 큐브 자동분해 단계 칸 (누르면 한 단계)
     */
    private void salvageWeapons(ClientGameTestContext ctx, TestServerContext server) {
        server.runOnServer(s -> {
            ServerPlayer sp = player(s);
            sp.getInventory().clearContent();
            Wallet.set(sp, Economy.Kind.GOLD, 0);
            mmorpg.fabric.gear.CubeAuto.set(sp, 0);
            sp.getInventory().setItem(0, weapon("sword", "frost", 30, 0));
            sp.getInventory().setItem(9, weapon("dagger", "bamboo", 20, 0));
            sp.getInventory().setItem(10, weapon("axe", "starsteel", 40, 3));
            sp.getInventory().setItem(11, weapon("greatsword", "laevateinn", 50, 0));
            sp.getInventory().setItem(12, mmorpg.fabric.gear.WeaponData.markNoGold(weapon("sword", "steel", 20, 0)));
            sp.getInventory().setItem(13, piece("sands", ArmorGear.sets("sands", "rare").get(0), 1, "rare"));
            sp.getInventory().setItem(14, GearCubes.stack(ArmorGear.island("sands"), 3));
            Forms.close(sp);
            Smith.openCraftPage(sp, Smith.salvagePageIndex());
        });
        if (!waitChest(ctx, "장비 분해")) {
            failures.add("salvage page (weapons) did not open");
            return;
        }
        int listed = server.computeOnServer(s -> Salvage.entries(player(s)).size());
        if (listed != 6) failures.add("salvage list with weapons: " + listed);
        hoverSlot(ctx, 26);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_salvage_weapons").withSize(1280, 720));
        hoverSlot(ctx, Salvage.FIRST);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_salvage_weapon_tooltip").withSize(1280, 720));
        hoverSlot(ctx, Salvage.FIRST + 3);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_salvage_weapon_tooltip_laevateinn").withSize(1280, 720));
        hoverSlot(ctx, Salvage.AUTO_SLOT);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_salvage_auto_slot").withSize(1280, 720));
        // 자동분해 단계 칸: 누르면 일반 이하
        clickSlot(ctx, Salvage.AUTO_SLOT);
        ctx.waitTicks(8);
        hoverSlot(ctx, Salvage.AUTO_SLOT);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_salvage_auto_slot_common").withSize(1280, 720));
        int step = server.computeOnServer(s -> mmorpg.fabric.gear.CubeAuto.step(player(s)));
        if (step != 1) failures.add("auto slot click → step " + step);
        // 가방의 일반 무기: 바로 분해
        clickSlot(ctx, Salvage.FIRST + 1);
        ctx.waitTicks(8);
        long g1 = server.computeOnServer(s -> Wallet.get(player(s), Economy.Kind.GOLD));
        if (g1 != 1) failures.add("common dagger → gold 1: " + g1);
        // 핫바의 희귀 무기: 확인 창 → 분해
        clickSlot(ctx, Salvage.FIRST);
        ctx.waitTicks(8);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_salvage_weapon_confirm").withSize(1280, 720));
        clickSlot(ctx, 11);
        ctx.waitTicks(8);
        long g2 = server.computeOnServer(s -> Wallet.get(player(s), Economy.Kind.GOLD));
        if (g2 != 3) failures.add("rare sword in the hotbar → gold 3 after the confirm: " + g2);
        hoverSlot(ctx, 26);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_salvage_weapons_after").withSize(1280, 720));
        boolean keptShop = server.computeOnServer(s -> !player(s).getInventory().getItem(12).isEmpty() && Salvage.entryAt(player(s), 12) == null);
        if (!keptShop) failures.add("shop weapon must stay out of the list");
        ctx.setScreen(() -> null);
        server.runOnServer(s -> {
            mmorpg.fabric.gear.CubeAuto.set(player(s), 0);
            Forms.close(player(s));
        });
        server.runCommand("clear @a");
        LOG.info("[armorgear-gallery] weapon salvage: gold {} → {}", g1, g2);
    }

    /** 컨셉 무기 (부옵션은 가운데 값으로 굴림 · 강화 enh) */
    private static ItemStack weapon(String type, String concept, int level, int enh) {
        ItemStack st = mmorpg.fabric.gear.WeaponData.roll(mmorpg.fabric.shop.Shop.weaponItem(Weapons.conceptWeapon(type, concept, level)), () -> 0.5);
        if (enh > 0) mmorpg.fabric.gear.WeaponEnhance.write(st, enh);
        return st;
    }

    // ------------------------------------------------------------ 대장장이

    /** 가방의 갑옷 수 (등급 grade 만 — null 이면 모두) */
    private static int armorCount(MinecraftServer s, String grade) {
        int n = 0;
        ServerPlayer sp = player(s);
        for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
            ArmorGear.Worn w = ArmorData.worn(sp.getInventory().getItem(i));
            if (w != null && (grade == null || grade.equals(w.grade()))) n++;
        }
        return n;
    }

    /**
     * 2026-12-11 장비 큐브: 가방의 섬마다 큐브 (핫바 2 = 사막 섬 ×12) · 설명 → 손에 든 사막 섬 큐브를 엶 (난수를 정해 초월 — 등급 색이 끝까지 오름: 떠오름 · 오르는 중 ·
     * 터지기 직전 · 터짐 · 갑옷이 빨려 듦) → 3인칭 뒤에서 한 번 더 → 웅크리고 열 개 한 번에 (난수 그대로)
     */
    private void cubes(ClientGameTestContext ctx, TestServerContext server) {
        server.runOnServer(s -> {
            ServerPlayer sp = player(s);
            sp.getInventory().clearContent();
            List<ArmorGear.Island> all = ArmorGear.cubeIslands();
            for (int i = 0; i < all.size(); i++) sp.getInventory().setItem(i < 9 ? i : 18 + i, GearCubes.stack(all.get(i), all.get(i).key().equals("sands") ? 12 : 1 + i));
        });
        ctx.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        ctx.waitTicks(5);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_cubes_inventory").withSize(1280, 720));
        double[] at = ctx.computeOnClient(mc -> {
            var sc = mc.gui.screen();
            double k = (double) mc.getWindow().getScreenWidth() / sc.width;
            double left = (sc.width - 176) / 2.0;
            double top = (sc.height - 166) / 2.0;
            return new double[] {(left + 8 + 2 * 18 + 8) * k, (top + 142 + 8) * k}; // 핫바 2 (사막 섬 큐브)
        });
        ctx.getInput().setCursorPos(at[0], at[1]);
        ctx.waitTicks(5);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_cube_tooltip").withSize(1280, 720));
        ctx.setScreen(() -> null);
        ctx.getInput().pressKey(options -> options.keyHotbarSlots[2]);
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        ctx.getInput().lookAt(0F, -8F); // (큐브는 몸 앞 2칸 · 머리 위에 뜸 — 화면 위쪽 가운데)
        ctx.waitTicks(10);
        boolean held = server.computeOnServer(s -> player(s).getMainHandItem().getItem() instanceof mmorpg.fabric.gear.GearCubeItem);
        if (!held) failures.add("sands cube not in hand");
        // 초월이 나오게 (등급 색이 흰빛 → 파랑 → 보라 → 주황 → 빨강으로 오름)
        int opened = server.computeOnServer(s -> {
            ArmorSystem.rand = () -> 0.9999;
            int n = GearCubes.open(player(s), net.minecraft.world.InteractionHand.MAIN_HAND, false);
            ArmorSystem.rand = Math::random;
            return n;
        });
        if (opened != 1) failures.add("cube did not open: " + opened);
        boolean busy = server.computeOnServer(s -> GearCubes.opening(player(s)));
        if (!busy) failures.add("not opening after the use");
        ctx.waitTicks(5);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_cube_open_1_rise").withSize(1280, 720));
        ctx.waitTicks(8);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_cube_open_2_climb").withSize(1280, 720));
        ctx.waitTicks(10);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_cube_open_3_peak").withSize(1280, 720));
        ctx.waitTicks(5);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_cube_open_4_burst").withSize(1280, 720));
        ctx.waitTicks(4);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_cube_open_5_item").withSize(1280, 720));
        ctx.waitTicks(20);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_cube_open_6_after").withSize(1280, 720));
        int top = server.computeOnServer(s -> armorCount(s, "transcend"));
        int left = server.computeOnServer(s -> RpgGearTests.countIn(player(s), mmorpg.fabric.gear.GearItems.cubeItem("sands")));
        if (top != 1 || left != 11) failures.add("transcend piece " + top + " · cubes left " + left);
        // 3인칭 뒤에서 한 번 더 (영웅 — 주황)
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        ctx.waitTicks(5);
        server.runOnServer(s -> {
            ArmorSystem.rand = () -> 0.97;
            GearCubes.open(player(s), net.minecraft.world.InteractionHand.MAIN_HAND, false);
            ArmorSystem.rand = Math::random;
        });
        ctx.waitTicks(20);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_cube_open_back_climb").withSize(1280, 720));
        ctx.waitTicks(8);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_cube_open_back_burst").withSize(1280, 720));
        ctx.waitTicks(30);
        // 열 개 한 번에 (웅크림 — 난수 그대로)
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        int many = server.computeOnServer(s -> GearCubes.open(player(s), net.minecraft.world.InteractionHand.MAIN_HAND, true));
        if (many != 10) failures.add("ten at once: " + many);
        ctx.waitTicks(29);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_cube_open_multi_burst").withSize(1280, 720));
        ctx.waitTicks(12);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_cube_open_multi_items").withSize(1280, 720));
        ctx.waitTicks(40);
        int total = server.computeOnServer(s -> armorCount(s, null));
        // (든 칸이 비면 나온 갑옷이 그 칸으로 들어오므로 손의 수가 아니라 큐브 수를 셈 — CI 48753739404)
        int rest = server.computeOnServer(s -> RpgGearTests.countIn(player(s), mmorpg.fabric.gear.GearItems.cubeItem("sands")));
        if (total != 12 || rest != 0) failures.add("twelve pieces from twelve cubes: " + total + " · cubes left " + rest);
        ctx.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        ctx.waitTicks(5);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_cubes_opened_inventory").withSize(1280, 720));
        ctx.setScreen(() -> null);
        server.runCommand("clear @a");
        LOG.info("[armorgear-gallery] cubes opened={} many={} pieces={}", opened, many, total);
    }

    /**
     * 2026-12-11 장비 분해 (상자 창 — 제작 창의 넷째 쪽, 예전 갑옷 제작 자리): 목록 (일반 · 희귀 · 영웅 · 초월 · +3 강화 · 큐브 ×7 — 상점에서 산 갑옷은 없음) → 일반 = 바로 →
     * 영웅 = 확인 창 → 큐브 묶음 = 하나 / 모두 → 한꺼번에 (희귀)
     */
    private void salvage(ClientGameTestContext ctx, TestServerContext server) {
        server.runOnServer(s -> {
            ServerPlayer sp = player(s);
            sp.getInventory().clearContent();
            Wallet.set(sp, Economy.Kind.GOLD, 0);
            sp.getInventory().setItem(9, piece("sands", ArmorGear.sets("sands", "common").get(0), 1, "common"));
            sp.getInventory().setItem(10, piece("sands", ArmorGear.sets("sands", "rare").get(0), 0, "rare"));
            sp.getInventory().setItem(11, piece("shieldwall", ArmorGear.sets("shieldwall", "hero").get(0), 1, "hero"));
            sp.getInventory().setItem(12, piece("rift", ArmorGear.sets("rift", "transcend").get(0), 2, "transcend"));
            ItemStack plus = piece("frost", ArmorGear.sets("frost", "common").get(0), 3, "common");
            ArmorData.setEnh(plus, 3);
            sp.getInventory().setItem(13, plus);
            sp.getInventory().setItem(14, GearCubes.stack(ArmorGear.island("muspel"), 7));
            sp.getInventory().setItem(15, ArmorData.markNoGold(piece("midgard", ArmorGear.sets("midgard", "common").get(0), 1, "common"))); // 상점 갑옷 — 목록에 없어야 함
            Forms.close(sp);
            Smith.openCraftPage(sp, Smith.salvagePageIndex());
        });
        if (!waitChest(ctx, "장비 분해")) failures.add("salvage page did not open");
        hoverSlot(ctx, 26); // (마우스를 빈 칸으로)
        ctx.takeScreenshot("ag_salvage_page");
        hoverSlot(ctx, Salvage.FIRST + 3);
        ctx.takeScreenshot("ag_salvage_tooltip_transcend");
        hoverSlot(ctx, Salvage.FIRST + 5);
        ctx.takeScreenshot("ag_salvage_tooltip_cube");
        hoverSlot(ctx, Salvage.ALL_SLOT);
        ctx.takeScreenshot("ag_salvage_tooltip_bulk");
        // 일반 갑옷: 바로 분해
        clickSlot(ctx, Salvage.FIRST);
        ctx.waitTicks(6);
        hoverSlot(ctx, 26);
        ctx.takeScreenshot("ag_salvage_done");
        long g1 = server.computeOnServer(s -> Wallet.get(player(s), Economy.Kind.GOLD));
        if (g1 != 1) failures.add("common chest → 1 gold: " + g1);
        // 영웅 갑옷 (이제 둘째 칸): 확인 창 → 분해
        clickSlot(ctx, Salvage.FIRST + 1);
        ctx.waitTicks(6);
        ctx.takeScreenshot("ag_salvage_confirm");
        clickSlot(ctx, 11);
        ctx.waitTicks(6);
        long g2 = server.computeOnServer(s -> Wallet.get(player(s), Economy.Kind.GOLD));
        if (g2 != 11) failures.add("hero chest → +10 gold: " + g2);
        // 큐브 묶음 (희귀 · 초월 · +3 다음 — 넷째 칸): 하나 / 모두 → 모두
        clickSlot(ctx, Salvage.FIRST + 3);
        ctx.waitTicks(6);
        ctx.takeScreenshot("ag_salvage_cubes");
        clickSlot(ctx, 13);
        ctx.waitTicks(6);
        long g3 = server.computeOnServer(s -> Wallet.get(player(s), Economy.Kind.GOLD));
        if (g3 != 18) failures.add("seven cubes → +7 gold: " + g3);
        // 한꺼번에 (희귀 투구만 — 초월 · 강화한 것은 남음)
        clickSlot(ctx, Salvage.ALL_SLOT);
        ctx.waitTicks(6);
        ctx.takeScreenshot("ag_salvage_bulk_confirm");
        clickSlot(ctx, 11);
        ctx.waitTicks(6);
        hoverSlot(ctx, 26);
        ctx.takeScreenshot("ag_salvage_end");
        long g4 = server.computeOnServer(s -> Wallet.get(player(s), Economy.Kind.GOLD));
        int kept = server.computeOnServer(s -> armorCount(s, null));
        if (g4 != 19 || kept != 3) failures.add("bulk → +1 gold, three pieces kept (transcend · +3 · bought): " + g4 + " / " + kept);
        server.runOnServer(s -> Forms.close(player(s)));
        ctx.setScreen(() -> null);
        ctx.waitTicks(5);
        LOG.info("[armorgear-gallery] salvage gold={} kept={}", g4, kept);
    }

    /** 갑옷 강화 (상자 창): 영웅 방패 성벽 갑옷 +10 을 입고 무기 강화 창 → 갑옷 탭 → 입은 갑옷 → 확인 → 망치질 (성공으로 정함) → +11 */
    private void enhance(ClientGameTestContext ctx, TestServerContext server) {
        ArmorGear.Def d = ArmorGear.def("shieldwall", "critDmg", "chest");
        ArmorGear.EnhCost c = ArmorGear.enhanceCost(10, "hero");
        server.runOnServer(s -> {
            ServerPlayer sp = player(s);
            sp.getInventory().clearContent();
            sp.setItemSlot(EquipmentSlot.CHEST, ArmorData.create(d, "hero", List.of(new ArmorGear.Sub("atk", 1.2), new ArmorGear.Sub("hp", 2.5), new ArmorGear.Sub("crit", 0.5)), 10));
            sp.getInventory().setItem(9, new ItemStack(Icon.itemById("rpg:enhance_stone"), c.stone() + 6));
            sp.getInventory().setItem(10, new ItemStack(Icon.itemById("rpg:bright_stone"), c.bright() + 2));
            sp.getInventory().setItem(0, new ItemStack(RpgItems.byId(Weapons.weaponFrom("sword", 40, "transcend").id())));
            ArmorEnhance.rand = () -> 0.0;
            Forms.close(sp);
            SmithUi.legacy = true; // 예전 상자 창 (모드가 없는 클라이언트의 흐름) 을 찍음
            Smith.smithLoop(sp, "enhance", null);
        });
        if (!waitChest(ctx, "무기 강화")) failures.add("weapon enhance window did not open");
        hoverSlot(ctx, 7);
        ctx.takeScreenshot("ag_enhance_tab_tooltip");
        clickSlot(ctx, 7);
        if (!waitChest(ctx, "갑옷 강화")) failures.add("armor enhance window did not open");
        ctx.takeScreenshot("ag_enhance");
        hoverSlot(ctx, ArmorEnhance.WORN_FIRST + 1);
        ctx.takeScreenshot("ag_enhance_tooltip");
        clickSlot(ctx, ArmorEnhance.WORN_FIRST + 1);
        if (!waitChest(ctx, "+10 → +11")) failures.add("armor enhance confirm");
        ctx.takeScreenshot("ag_enhance_confirm");
        clickSlot(ctx, 11);
        ctx.waitTicks(12);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_enhance_hammer").withSize(960, 540));
        if (!waitChest(ctx, "갑옷 강화")) failures.add("back to the armor window");
        ctx.takeScreenshot("ag_enhance_done");
        int enh = server.computeOnServer(s -> {
            ArmorGear.Worn w = ArmorData.worn(player(s).getItemBySlot(EquipmentSlot.CHEST));
            return w == null ? -1 : w.enh();
        });
        if (enh != 11) failures.add("chest not +11: " + enh);
        server.runOnServer(s -> {
            ArmorEnhance.rand = Math::random;
            SmithUi.legacy = false;
            Forms.close(player(s));
        });
        ctx.setScreen(() -> null);
        ctx.waitTicks(5);
        LOG.info("[armorgear-gallery] enhance +{}", enh);
    }

    /** 대장장이 전용 창 (모드 클라이언트): 갑옷 강화 탭 · 제작 탭의 장비 분해 쪽 (2026-12-11 — 예전 갑옷 제작 쪽) */
    private void smithUi(ClientGameTestContext ctx, TestServerContext server) {
        server.runOnServer(s -> {
            ServerPlayer sp = player(s);
            sp.getInventory().setItem(11, piece("frost", "def", 0, "noble"));
            sp.getInventory().setItem(12, new ItemStack(Icon.itemById("rpg:loot_frost_wolf"), 20));
            Wallet.set(sp, Economy.Kind.SILVER, 500);
            Forms.close(sp);
            Smith.smithLoop(sp, null, SmithUi.ARMOR, null);
        });
        ctx.waitTicks(15);
        ctx.takeScreenshot("ag_smithui_armor");
        server.runOnServer(s -> {
            SmithUi.action(player(s), "tab", SmithUi.CRAFT, 0, 0);
            SmithUi.action(player(s), "page", "", Smith.salvagePageIndex(), 0);
        });
        ctx.waitTicks(10);
        ctx.takeScreenshot("ag_smithui_salvage"); // 2026-12-11 제작 탭의 장비 분해 쪽 (가방의 고귀 투구)
        server.runOnServer(s -> SmithUi.action(player(s), "close", "", 0, 0));
        ctx.setScreen(() -> null);
        ctx.waitTicks(5);
        LOG.info("[armorgear-gallery] smith ui");
    }

    /** 갑옷 상점 (40렙 — 방패 성벽 세트, 모드 클라이언트는 상인 창) */
    private void shop(ClientGameTestContext ctx, TestServerContext server) {
        server.runOnServer(s -> {
            ServerPlayer sp = player(s);
            Wallet.set(sp, Economy.Kind.SILVER, 5000);
            Forms.close(sp);
            mmorpg.fabric.shop.Store.openStore(sp, 40, "armor");
        });
        ctx.waitTicks(15);
        ctx.takeScreenshot("ag_shop");
        server.runOnServer(s -> Forms.close(player(s)));
        ctx.setScreen(() -> null);
        ctx.waitTicks(5);
        LOG.info("[armorgear-gallery] shop");
    }

    /** 핫바: 칼을 들고 허공에 평타 → 바로 찍음 (예전 하얀 쿨다운 덮개 · 조준점 게이지가 없어야 함) */
    private void hotbar(ClientGameTestContext ctx, TestServerContext server) {
        server.runCommand("clear @a");
        server.runCommand("item replace entity @a hotbar.0 with " + Weapons.weaponFrom("sword", 40, "transcend").id());
        server.runCommand("item replace entity @a hotbar.1 with " + Weapons.weaponFrom("axe", 40, "hero").id());
        ctx.getInput().pressKey(options -> options.keyHotbarSlots[0]);
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        ctx.getInput().lookAt(0F, 0F);
        ctx.waitTicks(10);
        ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitTicks(2);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_hotbar_swing_t2").withSize(1280, 720));
        ctx.waitTicks(4);
        ctx.takeScreenshot(TestScreenshotOptions.of("ag_hotbar_swing_t6").withSize(1280, 720));
        LOG.info("[armorgear-gallery] hotbar");
    }

    // ------------------------------------------------------------ 도움

    /** 제목에 word 가 든 상자 창이 열릴 때까지 */
    private static boolean waitChest(ClientGameTestContext ctx, String word) {
        try {
            ctx.waitFor(mc -> mc.gui.screen() instanceof mmorpg.fabric.client.form.ChestFormScreen c && c.form().title().contains(word), 100);
            ctx.waitTicks(3);
            return true;
        } catch (AssertionError | RuntimeException e) {
            return false;
        }
    }

    /** 상자 창의 칸을 실제 마우스로 누름 (칸 자리는 ChestFormScreen.slotCenter — 창 픽셀로 바꿈) */
    private static void clickSlot(ClientGameTestContext ctx, int slot) {
        double[] p = slotPixel(ctx, slot);
        if (p == null) return;
        ctx.getInput().setCursorPos(p[0], p[1]);
        ctx.waitTicks(2);
        ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitTicks(4);
    }

    private static void hoverSlot(ClientGameTestContext ctx, int slot) {
        double[] p = slotPixel(ctx, slot);
        if (p == null) return;
        ctx.getInput().setCursorPos(p[0], p[1]);
        ctx.waitTicks(4);
    }

    private static double[] slotPixel(ClientGameTestContext ctx, int slot) {
        return ctx.computeOnClient(mc -> {
            if (!(mc.gui.screen() instanceof mmorpg.fabric.client.form.ChestFormScreen c)) return null;
            int[] q = c.slotCenter(slot);
            if (q == null) return null;
            double k = (double) mc.getWindow().getScreenWidth() / c.width;
            return new double[] {(q[0] + 0.5) * k, (q[1] + 0.5) * k};
        });
    }
}
