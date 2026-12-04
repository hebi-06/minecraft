package mmorpg.fabric.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.client.form.ChestFormScreen;
import mmorpg.fabric.gear.GearItems;
import mmorpg.fabric.mob.Monsters;
import mmorpg.fabric.mob.NationTraits;
import mmorpg.fabric.mob.RpgMonster;
import mmorpg.fabric.mob.VoidMonsters;
import mmorpg.fabric.shop.Shop;
import mmorpg.fabric.skill.Status;
import mmorpg.fabric.ui.FormNet;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 2026-12-04 나라 섬 몬스터 사진첩 (화면 시험, only=nation — 사용자 "몬스터가 섬마다 다 다르게 하고 싶은데 같은 경우가 좀 있는듯 몬스터 추가하자"):
 * 여섯이 한 줄로 선 모습 (낮 · 밤 — 빛나는 무늬) · 하나씩 가까이 (낮 · 밤), 특성마다 영상 (films/ — CI 가 mp4 로): 갓파 씨름 박치기 (물보라 돌진) ·
 * 가마이타치 칼바람 (바람 자국 → 꿰뚫고 지나감) · 라이주 벼락 타기 (금빛 원 → 벼락이 되어 사라짐 → 내리꽂힘) · 부유 가오리 거품 (모음 → 날아옴 → 터져 떠오름) ·
 * 바실리스크 석화 시선 (노려봄 → 굳음) · 분동 골렘 무게 더하기 (끌어당김 → 내려찍음), 1인칭 (금빛 원 · "눈을 돌리세요" · 굳음), 가마이타치 무리 울음,
 * 골렘 앞 내려찍기 충격파 (금빛), 전리품 팔기 창 (25종 — 5줄) · 가방의 나라 전리품. 확인 항목은 [nation-gallery] OK 줄, 실패가 있으면 끝에 AssertionError.
 */
@SuppressWarnings("UnstableApiUsage")
public final class RpgNationGallery implements FabricClientGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-nation-gallery");
    private static final double FLOOR = -60;
    /** 플레이어가 서는 자리 (북쪽 -z 를 봄) */
    private static final double PX = 0.5;
    private static final double PZ = 0.5;
    private static final List<String> NATION = RpgNationMonsterTests.NATION;

    private final List<String> failures = new ArrayList<>();

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (RpgProdSmoke.active() || !RpgProdSmoke.only("nation")) return;
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder()
                .adjustSettings(c -> c.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL))
                .create()) {
            TestServerContext server = world.getServer();
            TestServerConnection conn = world.getConnection();
            conn.waitForChunksRender();
            server.runCommand("time set 6000");
            server.runCommand("weather clear");
            server.runCommand("gamerule doDaylightCycle false");
            server.runCommand("gamerule doWeatherCycle false");
            server.runCommand("gamerule doMobSpawning false");
            server.runCommand("difficulty normal");
            server.runCommand("xp set @a 55 levels");
            ctx.waitTicks(10);
            server.runCommand("execute as @a run rpg set vit 900");
            server.runCommand("execute as @a run rpg set str 20");
            server.runCommand("item replace entity @a hotbar.0 with rpg:sword_l0_common");
            ctx.getInput().pressKey(options -> options.keyHotbarSlots[0]);
            ctx.runOnClient(mc -> {
                mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
            });
            floor(server);
            teleport(ctx, server, PX, FLOOR, PZ, 180F, 0F);
            ctx.waitTicks(70); // 접속 직후 무적 (3초) 이 지나게
            part(ctx, server, "lineup", () -> lineup(ctx, server));
            part(ctx, server, "close", () -> closeups(ctx, server));
            part(ctx, server, "react", () -> react(ctx, server));
            part(ctx, server, "die", () -> deaths(ctx, server));
            part(ctx, server, "kappa", () -> kappa(ctx, server));
            part(ctx, server, "gust", () -> gust(ctx, server));
            part(ctx, server, "pack", () -> pack(ctx, server));
            part(ctx, server, "strike", () -> strike(ctx, server));
            part(ctx, server, "bubble", () -> bubble(ctx, server));
            part(ctx, server, "gaze", () -> gaze(ctx, server));
            part(ctx, server, "well", () -> well(ctx, server));
            part(ctx, server, "shock", () -> shock(ctx, server));
            part(ctx, server, "sell", () -> sell(ctx, server));
        }
        LOG.info("[nation-gallery] done, {} failed checks{}", failures.size(), failures.isEmpty() ? "" : ": " + String.join(" / ", failures));
        if (!failures.isEmpty()) throw new AssertionError("nation gallery failed: " + String.join(" / ", failures));
    }

    // ------------------------------------------------------------ 도움

    private void check(boolean ok, String what) {
        LOG.info("[nation-gallery] {} {}", ok ? "OK  " : "FAIL", what);
        if (!ok) failures.add(what);
    }

    private static void floor(TestServerContext server) {
        server.runCommand("fill -16 -61 -22 16 -61 10 minecraft:polished_andesite");
        server.runCommand("fill -16 -60 -22 16 -50 10 minecraft:air");
    }

    /** 장면 하나 (실패해도 다음 장면으로): 끝나면 몬스터 · 효과 · 카메라 · 창 · 바닥을 되돌림 */
    private void part(ClientGameTestContext ctx, TestServerContext server, String name, Runnable run) {
        try {
            run.run();
            LOG.info("[nation-gallery] part {} finished", name);
        } catch (AssertionError | RuntimeException e) {
            check(false, "part " + name + " threw " + e);
            LOG.warn("[nation-gallery] part " + name, e);
        }
        try {
            ctx.setScreen(() -> null);
            server.runOnServer(s -> {
                for (RpgMonster m : level(s).getEntitiesOfClass(RpgMonster.class, new AABB(PX, FLOOR, PZ, PX, FLOOR, PZ).inflate(48))) m.discard();
                Monsters.clearState();
                Status.unroot(player(s));
                RpgHealth.healFull(player(s));
            });
            server.runCommand("effect clear @a");
            server.runCommand("time set 6000");
            floor(server);
            ctx.runOnClient(mc -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                mc.options.fov().set(70);
            });
            ctx.getInput().pressKey(options -> options.keyHotbarSlots[0]);
            teleport(ctx, server, PX, FLOOR, PZ, 180F, 0F);
            ctx.waitTicks(6);
        } catch (AssertionError | RuntimeException e) {
            LOG.warn("[nation-gallery] reset after " + name, e);
        }
    }

    private static ServerPlayer player(MinecraftServer s) {
        return s.getPlayerList().getPlayers().get(0);
    }

    private static ServerLevel level(MinecraftServer s) {
        return player(s).level();
    }

    private static void shot(ClientGameTestContext ctx, String name) {
        ctx.takeScreenshot(TestScreenshotOptions.of(name).withSize(960, 540));
    }

    /** 창이 열린 장면은 창 크기 그대로 */
    private static void shotFull(ClientGameTestContext ctx, String name) {
        ctx.takeScreenshot(name);
    }

    private static void teleport(ClientGameTestContext ctx, TestServerContext server, double x, double y, double z, float yaw, float pitch) {
        server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
        ctx.waitTicks(3);
    }

    /** 몬스터를 세움 (yaw 쪽을 봄, ai = false 면 제자리) — 엔티티 번호 */
    private static int spawn(TestServerContext server, String key, double x, double y, double z, float yaw, boolean ai) {
        return server.computeOnServer(s -> {
            RpgMonster m = Monsters.spawnAt(level(s), key, new Vec3(x, y, z), yaw);
            if (m == null) return -1;
            m.setNoAi(!ai);
            return m.getId();
        });
    }

    private static RpgMonster monster(MinecraftServer s, int id) {
        Entity e = level(s).getEntity(id);
        return e instanceof RpgMonster m ? m : null;
    }

    private static Monsters.Fight fight(MinecraftServer s, int id) {
        RpgMonster m = monster(s, id);
        return m == null ? null : Monsters.fightOf(m);
    }

    private static String phase(MinecraftServer s, int id) {
        return VoidMonsters.runPhase(fight(s, id));
    }

    private static boolean resolved(MinecraftServer s, int id, String kind) {
        Monsters.Fight f = fight(s, id);
        return f != null && kind.equals(f.lastKind()) && VoidMonsters.runKind(f) == null;
    }

    /** 서버에서 싸움을 검 (플레이어가 1 만큼 때린 것처럼) · 특성을 바로 쓰게 · ai 면 몸이 움직이게 */
    private static void provoke(MinecraftServer s, int id, boolean ready, boolean ai) {
        RpgMonster m = monster(s, id);
        if (m == null) return;
        m.hurtServer(level(s), player(s).damageSources().playerAttack(player(s)), 1F);
        Monsters.Fight f = Monsters.fightOf(m);
        if (ready && f != null) VoidMonsters.readyTrait(f);
        if (ai) {
            m.setDeltaMovement(Vec3.ZERO);
            m.setNoAi(false);
        }
    }

    /** 조건이 맞을 때까지 한 틱씩 (최대 max 틱). 맞았으면 true */
    private static boolean waitFor(ClientGameTestContext ctx, TestServerContext server, int max, Predicate<MinecraftServer> cond) {
        for (int i = 0; i < max; i++) {
            if (server.computeOnServer(cond::test)) return true;
            ctx.waitTicks(1);
        }
        return server.computeOnServer(cond::test);
    }

    private static void lookAtPoint(ClientGameTestContext ctx, Vec3 at) {
        ctx.runOnClient(mc -> mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, at));
    }

    private static void lookAt(ClientGameTestContext ctx, int id, double h) {
        ctx.runOnClient(mc -> {
            Entity e = mc.level.getEntity(id);
            if (e != null) mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(e.getX(), e.getY() + h, e.getZ()));
        });
    }

    private static void hideGui(ClientGameTestContext ctx, boolean hide) {
        ctx.runOnClient(mc -> {
            if (mc.gui.hud.isHidden() != hide) mc.gui.hud.toggle();
        });
    }

    private static void fov(ClientGameTestContext ctx, int deg) {
        ctx.runOnClient(mc -> mc.options.fov().set(deg));
    }

    /** 클라이언트의 이름표 (그 몬스터에 탄 글자 표시 엔티티의 글, 없으면 null) */
    private static String clientLabel(ClientGameTestContext ctx, int id) {
        return ctx.computeOnClient(mc -> {
            Entity e = mc.level.getEntity(id);
            if (e == null) return null;
            for (Entity p : e.getPassengers()) if (p instanceof Display.TextDisplay t) return t.getText().getString();
            return null;
        });
    }

    private static float hp(TestServerContext server) {
        return server.computeOnServer(s -> player(s).getHealth());
    }

    /**
     * 영상 하나 (films/ — CI 가 mp4 로): 영화 카메라 (몸 왼쪽 뒤에서 몸과 몬스터를 함께) → start (서버) → done 이 맞을 때까지 (최대 max 틱) → 뒤 tail 틱.
     * 끝나면 RpgFilm 이 남은 몬스터를 치움. done 이 맞았으면 true
     */
    private boolean film(ClientGameTestContext ctx, TestServerContext server, String id, String title, String sub, double ahead, double dist, double height,
            double lookY, int max, int tail, Consumer<MinecraftServer> start, Predicate<MinecraftServer> done) {
        RpgFilm f = new RpgFilm(ctx).view(dist, height, lookY).angle(118);
        f.begin(server, id, title, sub, ahead);
        f.frames(4);
        server.runOnServer(start::accept);
        f.cast();
        boolean ok = false;
        for (int i = 0; i < max; i++) {
            f.frame();
            if (server.computeOnServer(done::test)) {
                ok = true;
                break;
            }
        }
        f.frames(tail);
        f.end(0);
        return ok;
    }

    /** 서버: 몬스터를 쓰러뜨림 (플레이어가 때린 것처럼) — 제 죽음 동작 (die) 을 틀었는지 */
    private static boolean kill(MinecraftServer s, int id) {
        RpgMonster m = monster(s, id);
        if (m == null) return false;
        m.hurtServer(level(s), player(s).damageSources().playerAttack(player(s)), 1.0e7F);
        return m.isDeadOrDying() && m.syncedAnims().stream().anyMatch(p -> p.anim().endsWith(".die"));
    }

    // ------------------------------------------------------------ 모습

    /** 여섯이 한 줄 (레벨 순서 — 이름표 · 크기 비교) 낮 · 밤 (빛나는 무늬) — 손 · HUD 없이 */
    private void lineup(ClientGameTestContext ctx, TestServerContext server) {
        hideGui(ctx, true);
        teleport(ctx, server, PX, FLOOR, PZ, 180F, -6F);
        List<Integer> ids = new ArrayList<>();
        double[] xs = {-8.6, -5.6, -2.6, 1.0, 5.0, 9.6};
        for (int i = 0; i < NATION.size(); i++) ids.add(spawn(server, NATION.get(i), PX + xs[i], FLOOR, PZ - 13.5, 0F, false));
        check(ids.stream().allMatch(i -> i >= 0), "6 nation monsters spawned " + ids);
        ctx.waitTicks(30);
        shot(ctx, "n_lineup");
        for (int i = 0; i < ids.size(); i++) {
            String label = clientLabel(ctx, ids.get(i));
            Monsters.Kind k = Monsters.kind(NATION.get(i));
            check(label != null && label.contains("Lv." + k.level()) && label.contains(k.name()), k.key() + ": label on client " + label);
        }
        server.runCommand("time set 18000");
        ctx.waitTicks(20);
        shot(ctx, "n_lineup_night");
        server.runCommand("time set 6000");
        hideGui(ctx, false);
    }

    /** 2026-12-04 다듬기: 하나씩 가까이 — 맞은 순간 (움찔 · q.hurt_time) · 죽음 (die — 0.3 · 0.7초) — 손 · HUD 없이 */
    private void react(ClientGameTestContext ctx, TestServerContext server) {
        hideGui(ctx, true);
        fov(ctx, 45);
        for (String key : NATION) {
            Monsters.Kind k = Monsters.kind(key);
            double d = Math.max(3.6, k.height() * 1.25 + k.half() + 1.4);
            teleport(ctx, server, PX, FLOOR, PZ, 180F, 0F);
            int id = spawn(server, key, PX, FLOOR, PZ - d, -28F, false);
            ctx.waitTicks(16);
            lookAtPoint(ctx, new Vec3(PX, FLOOR + Math.max(0.5, k.height() * 0.45), PZ - d));
            ctx.waitTicks(2);
            server.runOnServer(s -> {
                RpgMonster m = monster(s, id);
                if (m != null) m.hurtServer(level(s), player(s).damageSources().playerAttack(player(s)), 1F);
            });
            ctx.waitTicks(1);
            shot(ctx, "n_" + key + "_hurt");
            ctx.waitTicks(12);
            boolean die = server.computeOnServer(s -> kill(s, id));
            ctx.waitTicks(6);
            shot(ctx, "n_" + key + "_die1");
            ctx.waitTicks(8);
            shot(ctx, "n_" + key + "_die2");
            check(die, key + ": die animation on death");
            ctx.waitTicks(12);
        }
        fov(ctx, 70);
        hideGui(ctx, false);
    }

    /** 2026-12-04 다듬기: 여섯이 한 줄 → 왼쪽부터 차례로 쓰러짐 (영상 — 제 죽음 동작: 갓파 벌렁 · 가마이타치 바람 · 라이주 벼락 · 가오리 떨어짐 · 바실리스크 털썩 · 골렘 무너짐) */
    private void deaths(ClientGameTestContext ctx, TestServerContext server) {
        teleport(ctx, server, PX, FLOOR, PZ, 180F, 0F);
        List<Integer> ids = new ArrayList<>();
        double[] xs = {-8.6, -5.6, -2.6, 1.0, 5.0, 9.6};
        for (int i = 0; i < NATION.size(); i++) ids.add(spawn(server, NATION.get(i), PX + xs[i], FLOOR, PZ - 11.5, 0F, false));
        ctx.waitTicks(20);
        RpgFilm f = new RpgFilm(ctx).view(1.0, 4.0, 1.0).angle(180);
        f.begin(server, "nation_die", "나라 몬스터 · 죽음", "갓파 벌렁 · 가마이타치 바람 · 라이주 벼락 · 가오리 떨어짐 · 바실리스크 털썩 · 골렘 무너짐", 11.5);
        f.frames(6);
        int ok = 0;
        for (int id : ids) {
            if (server.computeOnServer(s -> kill(s, id))) ok++;
            f.frames(9);
        }
        f.frames(24);
        f.end(0);
        check(ok == ids.size(), "death film: die played " + ok + "/" + ids.size());
    }

    /** 하나씩 가까이 (비스듬히 서서 카메라를 봄 · 3/4) 낮 · 밤 — 손 · HUD 없이 */
    private void closeups(ClientGameTestContext ctx, TestServerContext server) {
        hideGui(ctx, true);
        fov(ctx, 45); // 좁은 시야 — 몸이 화면에 크게 (장면이 끝나면 70 으로)
        for (String key : NATION) {
            Monsters.Kind k = Monsters.kind(key);
            double d = Math.max(3.6, k.height() * 1.25 + k.half() + 1.4);
            teleport(ctx, server, PX, FLOOR, PZ, 180F, 0F);
            int id = spawn(server, key, PX, FLOOR, PZ - d, -28F, false);
            ctx.waitTicks(16);
            lookAtPoint(ctx, new Vec3(PX, FLOOR + Math.max(0.5, k.height() * 0.45), PZ - d));
            ctx.waitTicks(4);
            shot(ctx, "n_" + key);
            server.runCommand("time set 18000");
            ctx.waitTicks(6);
            shot(ctx, "n_" + key + "_night");
            server.runCommand("time set 6000");
            server.runOnServer(s -> {
                RpgMonster m = monster(s, id);
                if (m != null) m.discard();
            });
            ctx.waitTicks(3);
        }
        fov(ctx, 70);
        hideGui(ctx, false);
    }

    // ------------------------------------------------------------ 특성 (영상)

    /** 갓파 씨름 박치기: 발을 구름 (붉은 줄 · 물보라) → 들이받음 (물보라 자국) → 맞으면 큰 물보라 · 젖음 */
    private void kappa(ClientGameTestContext ctx, TestServerContext server) {
        Monsters.Kind k = Monsters.kind("kappa");
        teleport(ctx, server, PX, FLOOR, PZ, 180F, 0F);
        int id = spawn(server, "kappa", PX, FLOOR, PZ - (k.half() + 0.3 + 6.0), 0F, false);
        ctx.waitTicks(10);
        float hp0 = hp(server);
        boolean ok = film(ctx, server, "nation_kappa", "갓파 · 씨름 박치기", "발을 굴러 땅을 울린 뒤 몸통으로 들이받음 (물보라) — 1.3배 · 젖음", 3.5, 8.0, 3.0, 0.9, 90, 26,
                s -> provoke(s, id, false, true), s -> fight(s, id) != null && "charge".equals(fight(s, id).lastKind()));
        boolean wet = server.computeOnServer(s -> player(s).hasEffect(MobEffects.SLOWNESS));
        check(ok && hp(server) < hp0 && wet, "kappa: stomp → water ram → hit (wet " + wet + ")");
    }

    /** 가마이타치 칼바람: 몸을 낮춤 (바람 자국 줄) → 바람이 되어 꿰뚫고 지나감 (초승달 · 벚꽃잎) → 베임 */
    private void gust(ClientGameTestContext ctx, TestServerContext server) {
        teleport(ctx, server, PX, FLOOR, PZ, 180F, 0F);
        int id = spawn(server, "kamaitachi", PX + 0.4, FLOOR, PZ - 7.0, 0F, false);
        ctx.waitTicks(10);
        float hp0 = hp(server);
        int hits0 = server.computeOnServer(s -> NationTraits.lastGustHits);
        boolean ok = film(ctx, server, "nation_gust", "가마이타치 · 칼바람", "몸을 낮췄다가 바람이 되어 꿰뚫고 지나감 — 길 위를 모두 벰 (1.3배 · 베임)", 3.5, 8.5, 3.2, 0.8, 80, 24,
                s -> provoke(s, id, true, true), s -> resolved(s, id, "gust"));
        int hits = server.computeOnServer(s -> NationTraits.lastGustHits) - hits0;
        check(ok && hits == 1 && hp(server) < hp0, "kamaitachi: crouch → wind dash through → slash (hits " + hits + ")");
    }

    /** 가마이타치 무리: 하나를 치면 울고 (바람 고리 · 벚꽃잎) 둘레 가마이타치가 덤빔 — 3인칭 비스듬히 */
    private void pack(ClientGameTestContext ctx, TestServerContext server) {
        teleport(ctx, server, PX, FLOOR, PZ, 180F, 0F);
        int a = spawn(server, "kamaitachi", PX, FLOOR, PZ - 5.5, 0F, false);
        int b = spawn(server, "kamaitachi", PX - 3.0, FLOOR, PZ - 7.5, 10F, false);
        int c = spawn(server, "kamaitachi", PX + 3.0, FLOOR, PZ - 8.0, -10F, false);
        ctx.waitTicks(10);
        ctx.runOnClient(mc -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.player.setYRot(mc.player.getYRot() - 26F);
            mc.player.setXRot(18F);
        });
        server.runOnServer(s -> provoke(s, a, false, false));
        ctx.waitTicks(3);
        shot(ctx, "n_pack_screech");
        ctx.waitTicks(8);
        shot(ctx, "n_pack_join");
        int called = server.computeOnServer(s -> fight(s, a) == null ? -1 : fight(s, a).packCalled());
        boolean joined = server.computeOnServer(s -> fight(s, b) != null && fight(s, c) != null);
        check(called >= 2 && joined, "kamaitachi pack: screech called " + called);
    }

    /** 라이주 벼락 타기: 털을 곤두세움 (금빛 원 · 불꽃) → 벼락이 되어 솟음 (사라짐 · 하늘의 번쩍임) → 내리꽂힘 (큰 벼락 · 금 · 감전) — 영상 · 1인칭 */
    private void strike(ClientGameTestContext ctx, TestServerContext server) {
        teleport(ctx, server, PX, FLOOR, PZ, 180F, 0F);
        int id = spawn(server, "raiju", PX, FLOOR, PZ - 8.0, 0F, false);
        ctx.waitTicks(10);
        float hp0 = hp(server);
        int stun0 = server.computeOnServer(s -> NationTraits.lastStunned);
        boolean[] hidden = {false};
        RpgFilm f = new RpgFilm(ctx).view(9.0, 4.2, 2.4).angle(118);
        f.begin(server, "nation_strike", "라이주 · 벼락 타기", "털을 곤두세웠다가 벼락이 되어 솟구친 뒤 경고 원에 내리꽂힘 — 1.3배 · 감전 0.5초", 3.5);
        f.frames(4);
        server.runOnServer(s -> provoke(s, id, true, false));
        f.cast();
        boolean ok = false;
        for (int i = 0; i < 80; i++) {
            f.frame();
            if ("air".equals(server.computeOnServer(s -> phase(s, id))) && !hidden[0]) {
                hidden[0] = ctx.computeOnClient(mc -> mc.level.getEntity(id) != null && mc.level.getEntity(id).isInvisible());
            }
            if (server.computeOnServer(s -> resolved(s, id, "strike"))) {
                ok = true;
                break;
            }
        }
        f.frames(26);
        f.end(0);
        int stunned = server.computeOnServer(s -> NationTraits.lastStunned) - stun0;
        check(ok && hidden[0] && stunned >= 1 && hp(server) < hp0, "raiju: bristle → lightning (invisible on client " + hidden[0] + ") → land (stunned " + stunned + ")");
        // 1인칭: 발밑 금빛 원 · 하늘의 벼락
        server.runOnServer(s -> {
            Status.unroot(player(s));
            RpgHealth.healFull(player(s));
        });
        teleport(ctx, server, PX, FLOOR, PZ, 180F, 0F);
        int id2 = spawn(server, "raiju", PX, FLOOR, PZ - 8.0, 0F, false);
        ctx.waitTicks(8);
        server.runOnServer(s -> provoke(s, id2, true, false));
        lookAt(ctx, id2, 0.2);
        boolean prep = waitFor(ctx, server, 20, s -> "prep".equals(phase(s, id2)));
        ctx.waitTicks(8);
        ctx.runOnClient(mc -> mc.player.setXRot(38F));
        ctx.waitTicks(1);
        shot(ctx, "n_strike_fp_circle");
        boolean air = waitFor(ctx, server, 20, s -> "air".equals(phase(s, id2)));
        ctx.runOnClient(mc -> mc.player.setXRot(-30F));
        ctx.waitTicks(4);
        shot(ctx, "n_strike_fp_sky");
        boolean landed = waitFor(ctx, server, 30, s -> resolved(s, id2, "strike"));
        ctx.runOnClient(mc -> mc.player.setXRot(20F));
        ctx.waitTicks(1);
        shot(ctx, "n_strike_fp_land");
        check(prep && air && landed, "raiju first person: circle → sky → land");
    }

    /** 부유 가오리 거품: 배를 빛냄 (모음) → 무게 없는 거품이 날아옴 → 터짐 (빛 고리 · 떠오름 · "무게를 잃음!") — 영상 · 1인칭 */
    private void bubble(ClientGameTestContext ctx, TestServerContext server) {
        teleport(ctx, server, PX, FLOOR, PZ, 180F, 0F);
        int id = spawn(server, "float_ray", PX, FLOOR, PZ - 8.5, 0F, false);
        ctx.waitTicks(10);
        float hp0 = hp(server);
        int burst0 = server.computeOnServer(s -> NationTraits.bubblesBurst);
        boolean ok = film(ctx, server, "nation_bubble", "부유 가오리 · 무게 빼앗기", "배를 빛내 무게 없는 거품을 쏨 — 터지면 피해 · 무게를 잃고 떠올랐다 천천히 내려옴", 4.0, 9.0, 3.4,
                1.6, 90, 40, s -> provoke(s, id, true, false), s -> NationTraits.bubblesBurst > burst0);
        boolean floated = server.computeOnServer(s -> player(s).hasEffect(MobEffects.SLOW_FALLING));
        check(ok && hp(server) < hp0 && floated, "float ray: glow → bubble → burst (weightless " + floated + ")");
        // 1인칭: 날아오는 거품
        server.runOnServer(s -> RpgHealth.healFull(player(s)));
        teleport(ctx, server, PX, FLOOR, PZ, 180F, 0F);
        int id2 = spawn(server, "float_ray", PX, FLOOR, PZ - 8.5, 0F, false);
        ctx.waitTicks(8);
        server.runOnServer(s -> provoke(s, id2, true, false));
        lookAt(ctx, id2, 1.0);
        boolean fly = waitFor(ctx, server, 40, s -> NationTraits.bubbleCount() > 0);
        ctx.waitTicks(10);
        shot(ctx, "n_bubble_fp");
        int burst1 = server.computeOnServer(s -> NationTraits.bubblesBurst);
        boolean hit = waitFor(ctx, server, 40, s -> NationTraits.bubblesBurst > burst1);
        ctx.waitTicks(6);
        shot(ctx, "n_bubble_fp_float");
        check(fly && hit, "float ray first person: bubble → lifted");
    }

    /** 바실리스크 석화 시선: 몸을 일으켜 눈을 빛냄 (부채꼴 경고) → 노려봄 (호박빛 줄기) → 보고 있던 사람은 굳음 (잿빛 금 · 돌 먼지) — 영상 · 1인칭 */
    private void gaze(ClientGameTestContext ctx, TestServerContext server) {
        teleport(ctx, server, PX, FLOOR, PZ, 180F, 0F);
        int id = spawn(server, "basilisk", PX, FLOOR, PZ - 7.5, 0F, false);
        ctx.waitTicks(10);
        lookAt(ctx, id, 1.0);
        ctx.waitTicks(2);
        boolean ok = film(ctx, server, "nation_gaze", "바실리스크 · 석화 시선", "눈을 빛낸 뒤 노려봄 — 그 순간 바실리스크를 보고 있으면 돌로 굳음 (2.5초)", 3.5, 8.0, 3.0, 1.0, 80,
                30, s -> provoke(s, id, true, false), s -> resolved(s, id, "gaze"));
        int stone = server.computeOnServer(s -> NationTraits.lastPetrified);
        check(ok && stone == 1, "basilisk: glare → petrified the player who looked (" + stone + ")");
        // 1인칭: "눈을 돌리세요" · 빛나는 눈 → 굳음
        server.runOnServer(s -> {
            Status.unroot(player(s));
            RpgHealth.healFull(player(s));
        });
        teleport(ctx, server, PX, FLOOR, PZ, 180F, 0F);
        int id2 = spawn(server, "basilisk", PX, FLOOR, PZ - 6.0, 0F, false);
        ctx.waitTicks(8);
        lookAt(ctx, id2, 1.0);
        server.runOnServer(s -> provoke(s, id2, true, false));
        boolean prep = waitFor(ctx, server, 20, s -> "prep".equals(phase(s, id2)));
        ctx.waitTicks(10);
        lookAt(ctx, id2, 1.0);
        shot(ctx, "n_gaze_fp_warn");
        boolean done = waitFor(ctx, server, 30, s -> resolved(s, id2, "gaze"));
        ctx.waitTicks(4);
        shot(ctx, "n_gaze_fp_stone");
        boolean rooted = server.computeOnServer(s -> Status.isRooted(player(s)));
        check(prep && done && rooted, "basilisk first person: warning → stone (rooted " + rooted + ")");
    }

    /** 분동 골렘 무게 더하기: 두 추를 들어 올림 (금빛 · 남빛 경고 원 · 빨려 드는 알갱이) → 끌어당김 → 내려찍음 (금빛 고리 · 금 · 모래 먼지 · 무거워짐) — 영상 */
    private void well(ClientGameTestContext ctx, TestServerContext server) {
        Monsters.Kind k = Monsters.kind("weight_golem");
        teleport(ctx, server, PX, FLOOR, PZ, 180F, 0F);
        int id = spawn(server, "weight_golem", PX, FLOOR, PZ - 6.5, 0F, false);
        ctx.waitTicks(10);
        float hp0 = hp(server);
        int pulled0 = server.computeOnServer(s -> NationTraits.lastPulled);
        boolean ok = film(ctx, server, "nation_well", "분동 골렘 · 무게 더하기", "두 추를 들어 올려 둘레를 끌어당긴 뒤 내려찍음 — 1.5배 · 무거워짐 (구속 III)", 3.0, 9.5, 4.4,
                1.6, 90, 30, s -> provoke(s, id, true, false), s -> resolved(s, id, "well"));
        int pulled = server.computeOnServer(s -> NationTraits.lastPulled) - pulled0;
        check(ok && pulled >= 1 && k.traits().well() != null, "weight golem: lift → pull (" + pulled + ") → slam (hp " + hp0 + " → " + hp(server) + ")");
    }

    /** 골렘 앞 내려찍기 (근접): 금빛 충격파 (고리 · 빛나는 금 · 모래 먼지) — 3인칭 */
    private void shock(ClientGameTestContext ctx, TestServerContext server) {
        Monsters.Kind k = Monsters.kind("weight_golem");
        double dist = k.half() + 0.3 + k.reach() - 0.3;
        teleport(ctx, server, PX, FLOOR, PZ, 180F, 0F);
        int id = spawn(server, "weight_golem", PX, FLOOR, PZ - dist, 0F, false);
        ctx.waitTicks(8);
        lookAt(ctx, id, 2.0);
        server.runOnServer(s -> provoke(s, id, false, false));
        boolean wind = waitFor(ctx, server, 12, s -> fight(s, id) != null && fight(s, id).windupKind() != null);
        ctx.runOnClient(mc -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.player.setYRot(mc.player.getYRot() - 40F);
            mc.player.setXRot(24F);
        });
        ctx.waitTicks(Math.max(1, k.windup() / 2));
        shot(ctx, "n_golem_windup");
        boolean hit = waitFor(ctx, server, 24, s -> fight(s, id) != null && fight(s, id).hits() >= 1);
        ctx.waitTicks(1);
        shot(ctx, "n_golem_shock");
        ctx.waitTicks(5);
        shot(ctx, "n_golem_shock2");
        check(wind && hit, "weight golem: stomp with golden shock");
    }

    // ------------------------------------------------------------ 전리품

    /** 전리품 팔기 창 (25종 — 5줄 · 갓파의 접시 셋째 줄) · 가방의 나라 전리품 */
    private void sell(ClientGameTestContext ctx, TestServerContext server) {
        server.runOnServer(s -> {
            ServerPlayer sp = player(s);
            int i = 0;
            for (String key : NATION) sp.getInventory().setItem(9 + i++, new ItemStack(GearItems.byId("rpg:loot_" + key), 6 + i * 3));
            Shop.sellLoop(sp, r -> {
            });
        });
        boolean open;
        try {
            ctx.waitFor(mc -> mc.gui.screen() instanceof ChestFormScreen c && c.form().title().contains("전리품 팔기"), 100);
            open = true;
        } catch (AssertionError | RuntimeException e) {
            open = false;
        }
        ctx.waitTicks(4);
        FormNet.ChestPayload form = ctx.computeOnClient(mc -> mc.gui.screen() instanceof ChestFormScreen c ? c.form() : null);
        int kappaAt = Shop.sellSlot(mmorpg.core.Rules.get().strings("MONSTER_ORDER").indexOf("kappa"));
        boolean rows = form != null && form.slots().size() == 45 && form.slots().get(kappaAt).name().contains("갓파의 접시");
        ctx.getInput().setCursorPos(0, 0);
        shotFull(ctx, "n_sell");
        check(open && rows, "sell window: 5 rows · kappa dish at slot " + kappaAt + " (" + (form == null ? null : form.slots().size()) + ")");
        ctx.setScreen(() -> null);
        ctx.waitTicks(4);
        ctx.getInput().pressKey(options -> options.keyInventory);
        ctx.waitTicks(8);
        shotFull(ctx, "n_loot_inventory");
        ctx.setScreen(() -> null);
    }
}
