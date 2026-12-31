package mmorpg.fabric.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import mmorpg.core.Obj;
import mmorpg.core.Runes;
import mmorpg.core.Weapon;
import mmorpg.core.Weapons;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.client.MmorpgClient;
import mmorpg.fabric.rune.RuneCast;
import mmorpg.fabric.rune.RuneItems;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneSystem;
import mmorpg.fabric.rune.SkillBar;
import mmorpg.fabric.skill.Guards;
import mmorpg.fabric.smith.Smith;
import mmorpg.fabric.ui.Forms;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 12단계 새 무기 사진첩 (화면 시험, only=weapons12): 평평한 세계에서
 * <ol>
 *   <li>임시 디자인 20개 (일반 · 희귀 · 고귀 · 영웅 · 초월) 를 손에 든 모습 (1인칭 · 3인칭 앞) — wm_hold_&lt;종류&gt;_&lt;등급&gt;[_3p]</li>
 *   <li>가방 아이콘 · 설명 (궁니르 · 에이르의 홀) — wm_inventory · wm_tooltip_&lt;종류&gt;</li>
 *   <li>기본 공격 (고귀 20렙 — 창 찌르기 · 낫 넓게 베기 · 망치 내려찍기 · 홀 성스러운 일격, 옆 과녁에 번진 숫자) — wm_basic_&lt;종류&gt;[_3p]_t3 · t6</li>
 *   <li>정령왕 강림 (스킬 칸 1번의 키) — wm_king_&lt;틱&gt;[_3p]</li>
 *   <li>대장장이 제작 창 (고귀 · 영웅 · 초월 쪽) — wm_craft_&lt;등급&gt;, 무기 상점 (기본 쪽 → 새 무기 쪽) — wm_shop_page1 · 2</li>
 * </ol>
 * 정령왕 강림이 써졌는지 · 들어간 피해를 로그 (weapons12-gallery) 로, 써지지 않았거나 피해가 0 이면 마지막에 실패. (무기 스킬 사진은 2026-11-16 무기 스킬과 함께 지움)
 */
@SuppressWarnings("UnstableApiUsage")
public final class RpgWeaponsMoreGallery implements FabricClientGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-weapons12-gallery");
    /** 먼 과녁: 앞쪽 무리 넷 (6~9칸) + 옆 둘 — 평평한 세계 땅 y = -60 */
    private static final Vec3[] FAR = {
        new Vec3(0.5, -60, 6.5), new Vec3(-1.0, -60, 7.5), new Vec3(2.0, -60, 7.0), new Vec3(0.5, -60, 9.0), new Vec3(-3.5, -60, 4.5), new Vec3(4.0, -60, 5.0)
    };
    /** 가까운 과녁: 앞 · 양옆 앞 (2.5~4칸) + 양옆 */
    private static final Vec3[] NEAR = {
        new Vec3(0.5, -60, 3.5), new Vec3(-1.8, -60, 3.0), new Vec3(2.8, -60, 3.0), new Vec3(0.5, -60, 5.5), new Vec3(-3.2, -60, 1.0), new Vec3(4.2, -60, 1.0)
    };
    private static final String[] TYPES = {"lance", "scythe", "hammer", "scepter"};

    private final List<String> failures = new ArrayList<>();
    private int lives;

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (RpgProdSmoke.active()) return; // 배포 환경 시험 (prodClient) 은 짧은 시험만
        if (RpgFilm.on() || !RpgProdSmoke.only("weapons12")) return; // 고른 시험만 (MMORPG_ONLY) — 2026-11-16 무기 스킬 영상 (filmw12) 은 무기 스킬과 함께 지움
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder()
                .adjustSettings(c -> c.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL))
                .create()) {
            TestServerContext server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("time set 6000");
            server.runCommand("weather clear");
            server.runCommand("gamerule spawn_mobs false"); // (26.3 의 규칙 이름 — 예전 이름 doMobSpawning 은 "Incorrect argument" 로 먹지 않았다)
            server.runCommand("xp set @a 40 levels");
            ctx.runOnClient(mc -> {
                mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
            });
            ctx.waitTicks(10);
            for (String s : List.of("str", "dex", "int", "vit")) server.runCommand("execute as @a run rpg set " + s + " 150");
            holds(ctx, server);
            mistilteinn(ctx, server);
            inventory(ctx, server);
            basics(ctx, server);
            king(ctx, server, false);
            king(ctx, server, true);
            craft(ctx, server);
            shop(ctx, server);
        }
        LOG.info("[weapons12-gallery] done, {} failed", failures.size());
        if (!failures.isEmpty()) throw new AssertionError("weapons12 gallery: " + String.join(" / ", failures));
    }

    // ------------------------------------------------------------ 손에 든 모습 · 가방

    private void holds(ClientGameTestContext ctx, TestServerContext server) {
        server.runCommand("tp @a 0.5 -60 0.5 0 10");
        ctx.getInput().pressKey(options -> options.keyHotbarSlots[0]);
        for (String type : TYPES) {
            for (String grade : new String[] {"common", "rare", "noble", "hero", "transcend"}) {
                String id = type + "_l" + (grade.equals("hero") || grade.equals("transcend") ? 40 : 20) + "_" + grade;
                String design = type + "_" + grade;
                server.runCommand("item replace entity @a hotbar.0 with rpg:" + id);
                ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
                ctx.waitTicks(10);
                ctx.takeScreenshot(TestScreenshotOptions.of("wm_hold_" + design).withSize(960, 540));
                ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
                ctx.waitTicks(10);
                ctx.takeScreenshot(TestScreenshotOptions.of("wm_hold_" + design + "_3p").withSize(960, 540));
            }
        }
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
    }

    /**
     * 초월 무기의 모습 (2026-12-12 레바테인 → 2026-12-30 새 초월 미스틸테인 — 흰 가지 · 금빛 피 · 부서진 후광): 종류 열하나를 손에 든 모습 (1인칭 · 3인칭 앞 · 뒤 · 거치대가 든 옆모습) →
     * 밤에 든 모습 → 가방 아이콘 · 설명 → 「맹세하지 않은 가지」 (열매를 가득 채우고 한 대 — 등 뒤의 후광 · 흰 가지 창이 줄지은 적을 꿰뚫음, 1인칭 · 3인칭)
     */
    private void mistilteinn(ClientGameTestContext ctx, TestServerContext server) {
        server.runCommand("xp set @a 60 levels"); // (요구 레벨 60 — 특수 능력)
        String[] types = {"sword", "greatsword", "dagger", "axe", "lance", "scythe", "hammer", "bow", "shield", "wand", "scepter"};
        server.runCommand("tp @a 0.5 -60 0.5 0 10");
        ctx.getInput().pressKey(options -> options.keyHotbarSlots[0]);
        for (String type : types) {
            server.runCommand("item replace entity @a hotbar.0 with rpg:" + type + "_mistilteinn_l60");
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
            ctx.waitTicks(18); // (바꿔 든 손이 다 올라온 뒤 — 10틱이면 가끔 올라오는 중에 찍힘: CI 48957094931 의 단검)
            ctx.takeScreenshot(TestScreenshotOptions.of("wm_mist_" + type).withSize(960, 540));
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            ctx.waitTicks(10);
            ctx.takeScreenshot(TestScreenshotOptions.of("wm_mist_" + type + "_3p").withSize(960, 540));
            // 뒤에서 (3인칭으로 놀 때 보이는 쪽)
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            ctx.waitTicks(6);
            ctx.takeScreenshot(TestScreenshotOptions.of("wm_mist_" + type + "_back").withSize(960, 540));
        }
        // 옆에서 본 모습 (2026-12-13 사용자가 준 다른 서버의 3인칭 사진처럼 — 남이 든 무기의 넓은 면): 팔 달린 갑옷 거치대가 들고, 여섯 칸 앞에서 옆을 봄
        server.runCommand("item replace entity @a hotbar.0 with minecraft:air");
        server.runCommand("tp @a 0.5 -60 0.5 0 -5");
        server.runCommand("summon minecraft:armor_stand 0.5 -60 6.5 {ShowArms:1b,NoGravity:1b,NoBasePlate:1b,Rotation:[90f,0f],Tags:[\"wm_mist_stand\"]}");
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        for (String type : types) {
            server.runCommand("item replace entity @e[tag=wm_mist_stand,limit=1] weapon.mainhand with rpg:" + type + "_mistilteinn_l60");
            ctx.waitTicks(8);
            ctx.takeScreenshot(TestScreenshotOptions.of("wm_mist_" + type + "_side").withSize(960, 540));
        }
        // 2026-12-17 모든 단검을 뒤로 잡음 (사용자 "뒤로 들게 하자는거는 모든 단검을 뒤로 들게 하자는가임"): 다른 등급의 단검 (컨셉 자리표 · 예전 디자인) 도
        // 거치대가 든 옆모습 → 내가 든 1인칭 · 3인칭 뒤
        String[] daggers = {"dagger_iron_l10", "dagger_bluesteel_l20", "dagger_gold_l20", "dagger_abyss_l40", "dagger_l40_transcend"};
        for (String id : daggers) {
            server.runCommand("item replace entity @e[tag=wm_mist_stand,limit=1] weapon.mainhand with rpg:" + id);
            ctx.waitTicks(8);
            ctx.takeScreenshot(TestScreenshotOptions.of("wm_dagger_" + id + "_side").withSize(960, 540));
        }
        server.runCommand("kill @e[tag=wm_mist_stand]");
        server.runCommand("tp @a 0.5 -60 0.5 0 10");
        for (String id : daggers) {
            server.runCommand("item replace entity @a hotbar.0 with rpg:" + id);
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
            ctx.waitTicks(18);
            ctx.takeScreenshot(TestScreenshotOptions.of("wm_dagger_" + id).withSize(960, 540));
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            ctx.waitTicks(6);
            ctx.takeScreenshot(TestScreenshotOptions.of("wm_dagger_" + id + "_back").withSize(960, 540));
        }
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        // 밤: 검 · 마검 (결이 빛남)
        server.runCommand("time set 18000");
        for (String type : new String[] {"sword", "greatsword"}) {
            server.runCommand("item replace entity @a hotbar.0 with rpg:" + type + "_mistilteinn_l60");
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
            ctx.waitTicks(20);
            ctx.takeScreenshot(TestScreenshotOptions.of("wm_mist_night_" + type).withSize(960, 540));
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            ctx.waitTicks(10);
            ctx.takeScreenshot(TestScreenshotOptions.of("wm_mist_night_" + type + "_3p").withSize(960, 540));
        }
        server.runCommand("time set 6000");
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        // 가방: 열하나의 아이콘 (핫바 아홉 + 가방 둘) · 검의 설명
        for (int i = 0; i < types.length; i++) {
            String target = i < 9 ? "hotbar." + i : "inventory." + (i - 9);
            server.runCommand("item replace entity @a " + target + " with rpg:" + types[i] + "_mistilteinn_l60");
        }
        ctx.waitTicks(10);
        ctx.getInput().pressKey(options -> options.keyInventory);
        try {
            ctx.waitFor(mc -> mc.gui.screen() instanceof InventoryScreen, 40);
            ctx.waitTicks(5);
            ctx.takeScreenshot("wm_mist_inventory");
            hover(ctx, sc -> new int[] {(sc.width - 176) / 2 + 8 + 8, (sc.height - 166) / 2 + 142 + 8});
            ctx.takeScreenshot("wm_mist_tooltip");
        } catch (AssertionError | RuntimeException e) {
            failures.add("inventory did not open (mistilteinn)");
        }
        ctx.setScreen(() -> null);
        ctx.waitTicks(5);
        server.runCommand("clear @a");
        // 「맹세하지 않은 가지」: 열매를 가득 채우고 한 대 → 흰 가지 창 (맞은 적 뒤에 늘어선 적도 꿰뚫음)
        for (boolean third : new boolean[] {false, true}) {
            server.runCommand("tp @a 0.5 -60 0.5 0 10");
            server.runCommand("item replace entity @a hotbar.0 with rpg:sword_mistilteinn_l60");
            server.runOnServer(s -> {
                ServerPlayer sp = player(s);
                clearHusks(sp);
                RpgHealth.healFull(sp);
                spawnHusks(sp.level(), new Vec3[] {new Vec3(0.5, -60, 3.1), new Vec3(0.9, -60, 6.6), new Vec3(0.1, -60, 9.8)});
                RpgCombat.forceCrit = false;
            });
            ctx.getInput().pressKey(options -> options.keyHotbarSlots[0]);
            ctx.runOnClient(mc -> mc.options.setCameraType(third ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON));
            ctx.waitTicks(25); // 공격 쿨타임이 다 참
            server.runOnServer(s -> mmorpg.fabric.gear.WeaponPowers.setBerries(player(s), 5, 200));
            ctx.runOnClient(mc -> mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(0.5, -60 + 1.3, 3.1)));
            ctx.waitTicks(2);
            long t0 = serverNow(server);
            ctx.getInput().pressKey(options -> options.keyAttack);
            String tag = "wm_mist_pierce" + (third ? "_3p" : "");
            waitServer(ctx, server, t0 + 3);
            ctx.takeScreenshot(TestScreenshotOptions.of(tag + "_t3").withSize(1280, 720));
            waitServer(ctx, server, t0 + 6);
            ctx.takeScreenshot(TestScreenshotOptions.of(tag + "_t6").withSize(1280, 720));
            waitServer(ctx, server, t0 + 14);
            ctx.takeScreenshot(TestScreenshotOptions.of(tag + "_t14").withSize(1280, 720));
            double[] dealt = server.computeOnServer(s -> {
                ServerPlayer sp = player(s);
                double main = 0;
                double side = 0;
                for (Husk h : sp.level().getEntitiesOfClass(Husk.class, sp.getBoundingBox().inflate(16), h -> true)) {
                    if (Math.abs(h.getZ() - 3.1) < 0.2) main += TestDummies.dealt(h);
                    else side += TestDummies.dealt(h);
                }
                RpgCombat.forceCrit = null;
                return new double[] {main, side, mmorpg.fabric.gear.WeaponPowers.berries(sp)};
            });
            LOG.info("[weapons12-gallery] mistilteinn spear {} main={} behind={} berries={}", third ? "3p" : "1p", fmt(dealt[0]), fmt(dealt[1]), fmt(dealt[2]));
            if (!(dealt[0] > 0)) failures.add("mistilteinn hit did not land" + (third ? " (3p)" : ""));
            if (!(dealt[1] > 0)) failures.add("mistilteinn spear did not reach the husks behind" + (third ? " (3p)" : ""));
            // (열매는 여기서 0 인지 보지 않음 — 검의 한 번 휘두름이 과녁을 틱을 나눠 맞히면 창 뒤의 타격이 다음 열매 하나를 맺음: 서버 시험 mistilteinnBranchPierces 가 봄)
            if (dealt[2] > 1) failures.add("more than one berry right after the spear: " + dealt[2]);
        }
        server.runOnServer(s -> clearHusks(player(s)));
        server.runCommand("clear @a");
        server.runCommand("xp set @a 40 levels");
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
    }

    private void inventory(ClientGameTestContext ctx, TestServerContext server) {
        int slot = 0;
        for (String type : TYPES) {
            for (String id : new String[] {type + "_l10_noble", type + "_l20_noble", type + "_l30_hero", type + "_l40_hero", type + "_l40_transcend"}) {
                String target = slot < 9 ? "hotbar." + slot : "inventory." + (slot - 9);
                server.runCommand("item replace entity @a " + target + " with rpg:" + id);
                slot++;
            }
        }
        ctx.waitTicks(5);
        ctx.getInput().pressKey(options -> options.keyInventory);
        try {
            ctx.waitFor(mc -> mc.gui.screen() instanceof InventoryScreen, 40);
        } catch (AssertionError | RuntimeException e) {
            failures.add("inventory did not open");
            return;
        }
        ctx.waitTicks(5);
        ctx.takeScreenshot("wm_inventory");
        // 설명: 궁니르 (핫바 4 — 창 초월) · 에이르의 홀 (가방 — 홀 영웅 40)
        hover(ctx, sc -> new int[] {(sc.width - 176) / 2 + 8 + 18 * 4 + 8, (sc.height - 166) / 2 + 142 + 8});
        ctx.takeScreenshot("wm_tooltip_lance");
        int inv = 15 + 3 - 9; // 홀 영웅 40 = 18번째 (0부터) → 가방 칸 9
        hover(ctx, sc -> new int[] {(sc.width - 176) / 2 + 8 + 18 * (inv % 9) + 8, (sc.height - 166) / 2 + 84 + 18 * (inv / 9) + 8});
        ctx.takeScreenshot("wm_tooltip_scepter");
        // 2026-12-11 무기 컨셉의 설명 (가방 마지막 줄 — 주옵션 · 부옵션 · 특수 능력 / 깡공): 레바테인 검 (영웅 40 — 부옵션 셋) · 서리 검 (희귀 30 — 하나) · 강철 검 (일반 40 — 깡공)
        server.runOnServer(s -> {
            ServerPlayer sp = player(s);
            net.minecraft.world.item.ItemStack lae = new net.minecraft.world.item.ItemStack(mmorpg.fabric.RpgItems.byId("rpg:sword_laevateinn_l40"));
            mmorpg.fabric.gear.WeaponData.set(lae, List.of(new mmorpg.core.ArmorGear.Sub("crit", 4.8), new mmorpg.core.ArmorGear.Sub("critDmg", 2.6), new mmorpg.core.ArmorGear.Sub("boss", 1.2)));
            net.minecraft.world.item.ItemStack frost = new net.minecraft.world.item.ItemStack(mmorpg.fabric.RpgItems.byId("rpg:sword_frost_l30"));
            mmorpg.fabric.gear.WeaponData.set(frost, List.of(new mmorpg.core.ArmorGear.Sub("rune", 1.4)));
            net.minecraft.world.item.ItemStack steel = new net.minecraft.world.item.ItemStack(mmorpg.fabric.RpgItems.byId("rpg:sword_steel_l40"));
            mmorpg.fabric.gear.WeaponData.set(steel, List.of());
            sp.getInventory().setItem(27 + 6, lae);
            sp.getInventory().setItem(27 + 7, frost);
            sp.getInventory().setItem(27 + 8, steel);
        });
        ctx.waitTicks(6);
        String[] conceptShots = {"wm_tooltip_laevateinn", "wm_tooltip_frost", "wm_tooltip_steel"};
        for (int k = 0; k < 3; k++) {
            int col = 6 + k;
            hover(ctx, sc -> new int[] {(sc.width - 176) / 2 + 8 + 18 * col + 8, (sc.height - 166) / 2 + 84 + 18 * 2 + 8});
            ctx.takeScreenshot(conceptShots[k]);
        }
        ctx.setScreen(() -> null);
        ctx.waitTicks(5);
        server.runCommand("clear @a");
    }

    private static void hover(ClientGameTestContext ctx, Function<Screen, int[]> where) {
        double[] p = ctx.computeOnClient(mc -> {
            Screen sc = mc.gui.screen();
            int[] q = sc == null ? null : where.apply(sc);
            if (q == null) throw new AssertionError("no point on screen");
            double k = (double) mc.getWindow().getScreenWidth() / sc.width;
            return new double[] {(q[0] + 0.5) * k, (q[1] + 0.5) * k};
        });
        ctx.getInput().setCursorPos(p[0], p[1]);
        ctx.waitTicks(3);
    }

    // ------------------------------------------------------------ 기본 공격

    private void basics(ClientGameTestContext ctx, TestServerContext server) {
        for (String type : TYPES) {
            for (boolean third : new boolean[] {false, true}) {
                server.runCommand("tp @a 0.5 -60 0.5 0 10");
                server.runCommand("item replace entity @a hotbar.0 with rpg:" + type + "_l20_noble");
                server.runOnServer(s -> {
                    ServerPlayer sp = player(s);
                    clearHusks(sp);
                    RpgHealth.healFull(sp);
                    if (type.equals("scepter")) sp.setHealth(sp.getMaxHealth() * 0.6F);
                    // 맞힐 과녁 (앞 2.6칸 — 창은 3.7칸) + 옆 · 뒤
                    double front = type.equals("lance") ? 3.7 : 2.6;
                    spawnHusks(sp.level(), new Vec3[] {new Vec3(0.5, -60, 0.5 + front), new Vec3(2.0, -60, 2.9), new Vec3(-1.2, -60, 3.4)});
                    RpgCombat.forceCrit = false;
                });
                ctx.getInput().pressKey(options -> options.keyHotbarSlots[0]);
                ctx.runOnClient(mc -> mc.options.setCameraType(third ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON));
                ctx.waitTicks(25); // 공격 쿨타임이 다 참
                double front = type.equals("lance") ? 3.7 : 2.6;
                // 과녁을 바라본 뒤 (조준점이 과녁에 놓이게 2틱) 실제 공격 키 — 휘두르는 손 · 조준점의 몹을 침. 사진은 서버 틱에 맞춤 (참격은 서버가 보냄)
                ctx.runOnClient(mc -> mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(0.5, -60 + 1.3, 0.5 + front)));
                ctx.waitTicks(2);
                long t0 = serverNow(server);
                ctx.getInput().pressKey(options -> options.keyAttack);
                String tag = "wm_basic_" + type + (third ? "_3p" : "");
                waitServer(ctx, server, t0 + 3);
                ctx.takeScreenshot(TestScreenshotOptions.of(tag + "_t3").withSize(1280, 720));
                waitServer(ctx, server, t0 + 6);
                ctx.takeScreenshot(TestScreenshotOptions.of(tag + "_t6").withSize(1280, 720));
                double[] dealt = server.computeOnServer(s -> {
                    ServerPlayer sp = player(s);
                    List<Husk> hs = sp.level().getEntitiesOfClass(Husk.class, sp.getBoundingBox().inflate(12), h -> true);
                    double main = 0;
                    double side = 0;
                    for (Husk h : hs) {
                        if (Math.abs(h.getZ() - (0.5 + front)) < 0.2) main += TestDummies.dealt(h);
                        else side += TestDummies.dealt(h);
                    }
                    RpgCombat.forceCrit = null;
                    return new double[] {main, side, sp.getHealth() / sp.getMaxHealth()};
                });
                LOG.info("[weapons12-gallery] basic {} {} main={} side={} hp={}", type, third ? "3p" : "1p", fmt(dealt[0]), fmt(dealt[1]), fmt(dealt[2]));
                if (!(dealt[0] > 0)) failures.add("basic " + type + " did not hit");
                if ((type.equals("scythe") || type.equals("hammer")) && !(dealt[1] > 0)) failures.add("basic " + type + " did not splash");
            }
        }
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
    }

    // ------------------------------------------------------------ 정령왕 강림

    private void king(ClientGameTestContext ctx, TestServerContext server, boolean third) {
        Runes.Rune r = Runes.parseRune(Runes.runeId("spirit", "transcend"));
        server.runCommand("time set 6000");
        server.runCommand("item replace entity @a hotbar.0 with air");
        server.runCommand("tp @a 0.5 -60 0.5 0 -4");
        server.runOnServer(s -> {
            ServerPlayer sp = player(s);
            clearHusks(sp);
            RuneCast.resetCooldowns(sp);
            RuneSystem.forget(sp.getUUID());
            lives++;
            for (int i = 0; i < lives; i++) RuneKit.lifeEnded(sp.getUUID());
            RpgHealth.healFull(sp);
            spawnHusks(sp.level(), FAR);
            SkillBar.set(sp, 0, RuneItems.stack(r.family(), r.grade()));
        });
        ctx.runOnClient(mc -> mc.options.setCameraType(third ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON));
        ctx.waitTicks(12);
        long t0 = serverNow(server) + 1; // 키 → 스킬 칸 패킷을 서버가 받는 틱
        ctx.getInput().pressKey(MmorpgClient.skillKeys[0]);
        // 정령 (0~) → 합체 (34) → 정령왕 (42~) → 불 (48) · 물 (58) · 바람 (68) · 땅 (78) → 붕괴 (94 · 97)
        int[] shots = third ? new int[] {20, 46, 62, 84, 100} : new int[] {8, 22, 38, 44, 50, 60, 70, 80, 98, 102};
        for (int shot : shots) {
            waitServer(ctx, server, t0 + shot);
            ctx.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, "wm_king_%03d%s", shot, third ? "_3p" : "")).withSize(1280, 720));
        }
        waitServer(ctx, server, t0 + 125);
        boolean cast = server.computeOnServer(s -> RuneCast.cooldownLeft(player(s), r) > 0);
        double dealt = dealtAll(server);
        LOG.info("[weapons12-gallery] spirit king {} cast={} dealt={}", third ? "3p" : "1p", cast, fmt(dealt));
        if (!cast) failures.add("spirit king not cast" + (third ? " (3p)" : ""));
        else if (!(dealt > 0)) failures.add("spirit king dealt no damage" + (third ? " (3p)" : ""));
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
    }

    // ------------------------------------------------------------ 대장장이 제작 창

    private void craft(ClientGameTestContext ctx, TestServerContext server) {
        server.runOnServer(s -> clearHusks(player(s)));
        // 2026-12-11 무기 컨셉: 일반 · 희귀 · 고귀 · 영웅 · 초월 (컨셉 칸) · 장비 분해 · 장신구
        String[] names = {"common", "rare", "noble", "hero", "transcend", "salvage", "artifact"};
        for (int page = 0; page < Math.min(names.length, Smith.CRAFT_PAGES.size()); page++) {
            int p = page;
            server.runOnServer(s -> {
                ServerPlayer sp = player(s);
                Forms.close(sp);
                Smith.openCraftPage(sp, p);
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("wm_craft_" + names[page]);
        }
        // 종류 고르기 (희귀 쪽의 첫 컨셉 — 전갈) · 확인 창
        server.runOnServer(s -> {
            ServerPlayer sp = player(s);
            Forms.close(sp);
            Smith.openCraftPage(sp, 1);
        });
        ctx.waitTicks(8);
        server.runOnServer(s -> Forms.answer(player(s), 9, null));
        ctx.waitTicks(10);
        ctx.takeScreenshot("wm_craft_types");
        server.runOnServer(s -> Forms.answer(player(s), 9, null));
        ctx.waitTicks(10);
        ctx.takeScreenshot("wm_craft_confirm");
        // 영웅 쪽의 레바테인 (셋째 칸 — 종류 열하나 · 아랫글에 주옵션 · 부옵션). 초월 쪽은 자물쇠 칸뿐 (미스틸테인 — 재료 미정)
        server.runOnServer(s -> {
            ServerPlayer sp = player(s);
            Forms.close(sp);
            Smith.openCraftPage(sp, 3);
        });
        ctx.waitTicks(8);
        server.runOnServer(s -> Forms.answer(player(s), 11, null));
        ctx.waitTicks(10);
        ctx.takeScreenshot("wm_craft_types_laevateinn");
        server.runOnServer(s -> Forms.close(player(s)));
        ctx.setScreen(() -> null);
        ctx.waitTicks(5);
    }

    // ------------------------------------------------------------ 무기 상점 (기본 쪽 → 새 무기 쪽)

    private void shop(ClientGameTestContext ctx, TestServerContext server) {
        server.runCommand("give @a minecraft:emerald 64");
        mmorpg.fabric.shop.ShopUi.legacy = true; // 0.45.0: 예전 상자 창의 새 무기 쪽을 찍음
        server.runOnServer(s -> {
            ServerPlayer sp = player(s);
            Forms.close(sp);
            mmorpg.fabric.shop.Store.openStore(sp, 20, "weapons");
        });
        if (!waitShop(ctx, false)) failures.add("shop did not open");
        ctx.takeScreenshot("wm_shop_page1");
        // 쪽 넘김 칸을 실제 마우스로 누름 (윗줄 왼쪽 셋째 칸)
        clickSlot(ctx, mmorpg.fabric.shop.Shop.PAGE_TAB);
        if (!waitShop(ctx, true)) failures.add("shop page 2 not shown");
        ctx.takeScreenshot("wm_shop_page2");
        // 새 무기 칸 하나 (희귀 전투 망치) 에 마우스를 올려 설명
        hoverSlot(ctx, mmorpg.fabric.shop.Shop.firstSlot(1, 1) + 2);
        ctx.takeScreenshot("wm_shop_page2_tooltip");
        mmorpg.fabric.shop.ShopUi.legacy = false;
        server.runOnServer(s -> Forms.close(player(s)));
        ctx.setScreen(() -> null);
        ctx.waitTicks(5);
    }

    /** 무기 상점 창 (newPage = 새 무기 쪽) 이 열릴 때까지 */
    private static boolean waitShop(ClientGameTestContext ctx, boolean newPage) {
        try {
            ctx.waitFor(mc -> mc.gui.screen() instanceof mmorpg.fabric.client.form.ChestFormScreen c && c.form().title().contains("무기 상점")
                    && c.form().title().contains("새 무기") == newPage, 100);
            ctx.waitTicks(3);
            return true;
        } catch (AssertionError | RuntimeException e) {
            return false;
        }
    }

    /** 상자 창의 칸을 실제 마우스로 누름 (칸 자리는 ChestFormScreen.slotCenter — 창 픽셀로 바꿈) */
    private static void clickSlot(ClientGameTestContext ctx, int slot) {
        if (slot < 0) return;
        double[] p = slotPixel(ctx, slot);
        if (p == null) return;
        ctx.getInput().setCursorPos(p[0], p[1]);
        ctx.waitTicks(2);
        ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitTicks(3);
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

    // ------------------------------------------------------------ 도움

    private static long serverNow(TestServerContext server) {
        return server.computeOnServer(s -> Tasks.now());
    }

    /** 서버 틱 (Tasks.now) 이 at 이 될 때까지 클라이언트 틱을 넘김 (사진을 찍는 동안에도 서버가 돌아 클라이언트 틱으로 세면 연출보다 늦어짐) */
    private static void waitServer(ClientGameTestContext ctx, TestServerContext server, long at) {
        for (int i = 0; i < 400 && serverNow(server) < at; i++) ctx.waitTick();
    }

    private static String fmt(double v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    private static double dealtAll(TestServerContext server) {
        return server.computeOnServer(s -> {
            double sum = 0;
            ServerLevel level = player(s).level();
            for (Husk h : level.getEntitiesOfClass(Husk.class, new AABB(0.5, -60, 5, 0.5, -60, 5).inflate(40), h -> true)) sum += TestDummies.dealt(h);
            return sum;
        });
    }

    private static ServerPlayer player(MinecraftServer s) {
        return s.getPlayerList().getPlayers().get(0);
    }

    private static void clearHusks(ServerPlayer sp) {
        for (Husk h : sp.level().getEntitiesOfClass(Husk.class, sp.getBoundingBox().inflate(48), h -> true)) h.discard();
    }

    /** 쓰러지지 않는 과녁 허스크 (받은 피해는 TestDummies.dealt) — 나를 봄 */
    private static void spawnHusks(ServerLevel level, Vec3[] spots) {
        TestDummies.reset();
        for (Vec3 at : spots) {
            Husk h = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
            if (h == null) continue;
            TestDummies.make(h);
            h.snapTo(at.x, at.y, at.z, 180F, 0F);
            h.setYHeadRot(180F);
            h.setYBodyRot(180F);
            level.addFreshEntity(h);
        }
    }
}
