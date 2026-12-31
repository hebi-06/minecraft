package mmorpg.fabric.quest;

import java.util.ArrayList;
import java.util.List;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.quest.Theater.Ease;
import mmorpg.fabric.quest.Theater.Prop;
import mmorpg.fabric.quest.Theater.Stage;
import mmorpg.fabric.vanilla.Cutscene;
import mmorpg.fabric.vanilla.RigActor;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-24 튜토리얼 연출 (사용자 "이게 사람들이 말로 하면 다 스킵을 때려서 스킵 하지 말락ㅎ 애니메이션 같은 연출로 보여둬야 함"): 글 대신 보여 주는 짧은 장면.
 * <ul>
 * <li>{@link #SMITH} 「대장간」 — 군나르가 전리품 · 실버를 받아 망치질 → 무기가 솟아오름 (품질 %) → 내 손에 · 강화 +1 · 레벨 올리기 · 분해 (골드)</li>
 * <li>{@link #EQUIP} 「장비 입기」 — 큰 화면 (메뉴 창 그림) 에서 Shift + F → 「장비」 → 가방의 갑옷 · 반지를 누르면 그 칸으로 날아가 낌</li>
 * <li>2026-12-24 (3) 사용자 "ㅇㅇ 다른것도 같은 방식으로 하자": 룬 · 룬술사 · 스탯 · 게시판 · 이동 · 보스 · 장터 ({@link TheaterScenesMore}) — 그 기능을 처음 만날 때
 * ({@link #firstThen}: 메뉴 쪽 · 게시판 · 이동 지점 돌 · 뱃사공 · 룬술사 · 대장장이 · 보스 제단 원) 먼저 틂</li>
 * </ul>
 * 처음 볼 때는 끝까지 (건너뛸 수 없음 — Cutscene.Run#lockSkip), 다시 볼 때 (그림 안내서 · /연출) 는 Shift 로 건너뜀. 본 것은 엔티티 태그 {@link #TAG} + id.
 */
public final class TheaterScenes {
    private TheaterScenes() {}

    public static final String SMITH = "smith";
    public static final String EQUIP = "equip";
    public static final String RELIC = "relic";
    public static final String PEOPLE = "people";
    public static final String RUNES = "runes";
    public static final String RUNESMITH = "runesmith";
    public static final String STATS = "stats";
    public static final String BOARD = "board";
    public static final String TRAVEL = "travel";
    public static final String BOSS = "boss";
    public static final String MARKET = "market";
    // 2026-12-27 (사용자 "탈거 튜토리얼하고 꾸미기랑 3인칭 모습 보이게 하는법, 룬 갈기 룬 끼우기 튜토리얼도 … 낚시랑 채집 튜토리얼도" · "룬 뽑기도 넣어") — TheaterScenesGuide
    public static final String MOUNT = "mount";
    public static final String COSMETIC = "cosmetic";
    public static final String GRIND = "grind";
    public static final String SOCKET = "socket";
    public static final String GACHA = "gacha";
    public static final String FISHING = "fishing";
    public static final String GATHER = "gather";
    public static final List<String> ALL = List.of(SMITH, EQUIP, RELIC, PEOPLE, RUNES, RUNESMITH, STATS, BOARD, TRAVEL, BOSS, MARKET, MOUNT, COSMETIC, GRIND, SOCKET,
            GACHA, FISHING, GATHER);
    /** /연출 이름 (한글 · 영어 id) */
    static final String[][] NAMES = {{"대장간", SMITH}, {"장비", EQUIP}, {"아티팩트", RELIC}, {"사람", PEOPLE}, {"룬", RUNES}, {"룬술사", RUNESMITH}, {"스탯", STATS},
            {"게시판", BOARD}, {"이동", TRAVEL}, {"보스", BOSS}, {"장터", MARKET}, {"탈것", MOUNT}, {"꾸미기", COSMETIC}, {"룬갈기", GRIND}, {"룬끼우기", SOCKET},
            {"룬뽑기", GACHA}, {"낚시", FISHING}, {"채집", GATHER}};
    /** 시험 서버 (게임 시험 · 클라이언트 화면 시험) 에서는 처음 만난 기능에 저절로 틀지 않음 */
    static final boolean TESTS = System.getProperty("fabric-api.gametest") != null || System.getProperty("fabric.client.gametest") != null;
    /** 본 장면 (엔티티 태그 — 저장됨) */
    public static final String TAG = "rpg_seen_tut_";
    /** 무대가 스스로 치워지는 틱 (장면이 끝나면 먼저 치움) */
    static final int LIFE = 1200;
    /** 시험: 튼 장면 수 · 마지막 장면 · 마지막 장면의 길이 · 처음이었는지 */
    public static int played;
    public static String last = "";
    public static int lastTicks;
    public static boolean lastLocked;

    static final String SKIN = "/assets/rpg/textures/entity/god/";
    static final RigActor.Look GUNNAR = new RigActor.Look(SKIN + "gunnar.png", false, null, "rpg:smith_hammer", null);
    static final RigActor.Look BRAN = new RigActor.Look(SKIN + "bran.png", false, null, null, null);
    static final RigActor.Look FRIEND = new RigActor.Look(SKIN + "citizen_b.png", false, null, null, null);

    /** 장면 하나를 무대에 세우는 일 (컷 · 자막을 채우고 길이를 돌려줌) */
    interface Script {
        int build(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines);
    }

    public static boolean has(String id) {
        return id != null && ALL.contains(id);
    }

    /** 장면 길이 (틱 — 없으면 0) */
    public static int length(String id) {
        return switch (id == null ? "" : id) {
            case SMITH -> 468;
            case EQUIP -> 290;
            case RELIC -> 344;
            case PEOPLE -> 260;
            case RUNES -> 406;
            case RUNESMITH -> 256;
            case STATS -> 302;
            case BOARD -> 350;
            case TRAVEL -> 352;
            case BOSS -> 386;
            case MARKET -> 408;
            case MOUNT -> TheaterScenesGuide.MOUNT_LEN;
            case COSMETIC -> TheaterScenesGuide.COSMETIC_LEN;
            case GRIND -> TheaterScenesGuide.GRIND_LEN;
            case SOCKET -> TheaterScenesGuide.SOCKET_LEN;
            case GACHA -> TheaterScenesGuide.GACHA_LEN;
            case FISHING -> TheaterScenesGuide.FISHING_LEN;
            case GATHER -> TheaterScenesGuide.GATHER_LEN;
            default -> 0;
        };
    }

    /** /연출 [대장간 · 장비] — 다시 보기 (Shift 로 건너뜀) */
    static void init() {
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d, access, env) -> {
            for (String name : List.of("연출", "tutorialscene")) {
                var root = net.minecraft.commands.Commands.literal(name).executes(c -> {
                    StringBuilder b = new StringBuilder("§6[연출] §f/연출");
                    for (int i = 0; i < NAMES.length; i++) b.append(i == 0 ? " §f" : " §7· §f").append(NAMES[i][0]);
                    c.getSource().sendSystemMessage(net.minecraft.network.chat.Component.literal(b.toString()));
                    return 1;
                });
                List<String[]> all = new ArrayList<>(List.of(NAMES));
                for (String id : ALL) all.add(new String[] {id, id});
                for (String[] k : all) {
                    root.then(net.minecraft.commands.Commands.literal(k[0]).executes(c -> {
                        ServerPlayer sp = c.getSource().getPlayerOrException();
                        if (!calm(sp)) sp.sendSystemMessage(net.minecraft.network.chat.Component.literal("§c싸우는 중에는 연출을 볼 수 없습니다"));
                        else if (!play(sp, k[1], null)) sp.sendSystemMessage(net.minecraft.network.chat.Component.literal("§c지금은 연출을 볼 수 없습니다 (다른 연출 · 창이 열려 있음)"));
                        return 1;
                    }));
                }
                // 2026-12-24 서재의 큰 책 미리보기 (직업은 바뀌지 않음 — 고르면 알림만)
                root.then(net.minecraft.commands.Commands.literal("직업의서").executes(c -> {
                    ServerPlayer sp = c.getSource().getPlayerOrException();
                    if (!calm(sp)) sp.sendSystemMessage(net.minecraft.network.chat.Component.literal("§c싸우는 중에는 볼 수 없습니다"));
                    else if (JobBook.openAt(sp, QuestTalk.pickableJobs(), 0, j -> sp.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                            "§6[직업의 서] §f미리보기 — §e" + j.name() + " §7(직업은 바뀌지 않아요)")), null) == null)
                        sp.sendSystemMessage(net.minecraft.network.chat.Component.literal("§c지금은 책을 펼 수 없습니다"));
                    return 1;
                }));
                d.register(root);
            }
        });
    }

    public static boolean seen(ServerPlayer sp, String id) {
        return sp.entityTags().contains(TAG + id);
    }

    /** 그 장면을 틂 (처음이면 끝까지 — after 는 끝난 뒤 · 건너뛰어도). 틀 수 없으면 (다른 연출 중 등) false */
    public static boolean play(ServerPlayer sp, String id, Runnable after) {
        if (sp == null || sp.isRemoved() || !sp.isAlive() || Cutscene.watching(sp) || Theater.playing(sp)) return false;
        Script sc = switch (id == null ? "" : id) {
            case SMITH -> TheaterScenes::smith;
            case EQUIP -> TheaterScenes::equip;
            case RELIC -> TheaterScenes::relic;
            case PEOPLE -> TheaterScenes::people;
            case RUNES -> TheaterScenesMore::runes;
            case RUNESMITH -> TheaterScenesMore::runesmith;
            case STATS -> TheaterScenesMore::stats;
            case BOARD -> TheaterScenesMore::board;
            case TRAVEL -> TheaterScenesMore::travel;
            case BOSS -> TheaterScenesMore::boss;
            case MARKET -> TheaterScenesMore::market;
            case MOUNT -> TheaterScenesGuide::mount;
            case COSMETIC -> TheaterScenesGuide::cosmetic;
            case GRIND -> TheaterScenesGuide::grind;
            case SOCKET -> TheaterScenesGuide::socket;
            case GACHA -> TheaterScenesGuide::gacha;
            case FISHING -> TheaterScenesGuide::fishing;
            case GATHER -> TheaterScenesGuide::gather;
            default -> null;
        };
        if (sc == null) return false;
        boolean first = !seen(sp, id);
        mmorpg.fabric.ui.Forms.close(sp);
        if (sp.containerMenu != sp.inventoryMenu) sp.closeContainer();
        Stage st = Theater.open(sp, LIFE);
        List<Cutscene.Shot> shots = new ArrayList<>();
        List<Cutscene.Line> lines = new ArrayList<>();
        int total;
        try {
            total = sc.build(st, shots, lines);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[theater] build {}", id, e);
            st.end();
            return false;
        }
        Cutscene.Run run = Cutscene.playWithoutSelf(sp.level(), List.of(sp), shots, lines, () -> {
            st.end();
            if (!sp.isRemoved()) sp.addTag(TAG + id);
            if (after != null) after.run();
        });
        if (run == null) {
            st.end();
            return false;
        }
        if (first) run.lockSkip(total);
        if (total != length(id)) Mmorpg.LOG.warn("[theater] {} built {} ticks but length() says {}", id, total, length(id));
        played++;
        last = id;
        lastTicks = total;
        lastLocked = first;
        Mmorpg.LOG.info("[theater] {} for {} · {} ticks · first {}", id, sp.getName().getString(), total, first);
        return true;
    }

    /**
     * 2026-12-24 (3) 처음 만난 기능 (사용자 "ㅇㅇ 다른것도 같은 방식으로 하자"): 아직 안 본 장면이면 먼저 틀고 (처음엔 끝까지) 끝나면 then — 틀었으면 true.
     * 이미 봤거나 · 싸우는 중 · 시험의 가짜 플레이어면 false (then 은 부르지 않음 — 부른 쪽이 그대로 이어 감). 다른 장면을 보는 중이면 true (그 창은 열지 않음 — 다시 누르면 됨)
     */
    public static boolean firstThen(ServerPlayer sp, String id, Runnable then) {
        if (sp == null || !has(id) || seen(sp, id) || !auto(sp)) return false;
        if (Cutscene.watching(sp) || Theater.playing(sp)) return true;
        return play(sp, id, then == null ? null : () -> mmorpg.fabric.Tasks.later(4, () -> {
            if (!sp.isRemoved() && sp.isAlive()) then.run();
        }));
    }

    /** 같은 것 — 장면을 틀지 않으면 바로 next */
    public static void firstOr(ServerPlayer sp, String id, Runnable next) {
        if (!firstThen(sp, id, next)) next.run();
    }

    /** 저절로 틀어도 되는지: 진짜 접속 (시험 서버 · 가짜 플레이어 · 머리 없는 창 빼고) · 싸우는 중이 아님 ({@link #calm}) */
    static boolean auto(ServerPlayer sp) {
        if (TESTS || sp.isRemoved() || !sp.isAlive() || sp.isSpectator()) return false;
        if (mmorpg.fabric.ui.Forms.HEADLESS.contains(sp.getUUID()) || "test-mock-player".equals(sp.getName().getString())) return false;
        return calm(sp);
    }

    /**
     * 싸우는 중이 아님: 10초 안에 몹에게 맞지 않았고 · 보스 싸움에 들지 않았고 · 나를 노리는 몹이 없음. 2026-12-24 (3) 장면을 보는 사람은 맞지 않으므로
     * (Cutscene — 사용자 "보스 … 연츌 되는데 … 플레이어 때림") 다시 보기 (/연출 · 그림 안내서) 도 싸우는 중에는 막음 (피하는 데 쓰지 않게)
     */
    public static boolean calm(ServerPlayer sp) {
        if (sp.getLastHurtByMob() != null && sp.tickCount - sp.getLastHurtByMobTimestamp() < 200) return false;
        if (mmorpg.fabric.boss.Bosses.fightOf(sp.getUUID()) != null) return false;
        return sp.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(16), m -> m.isAlive() && m.getTarget() == sp).isEmpty();
    }

    /** 시험 (사진첩 · 화면 시험): 모든 장면을 본 것으로 (창을 여는 시험이 장면에 막히지 않게) */
    public static void seeAll(ServerPlayer sp) {
        for (String id : ALL) sp.addTag(TAG + id);
    }

    // ------------------------------------------------------------ 도움

    /** (fx, fz) 에서 (tx, tz) 를 보는 몸 방향 (마크 yaw — 0 남 · 90 서) */
    static float yawTo(double fx, double fz, double tx, double tz) {
        return (float) Math.toDegrees(Math.atan2(-(tx - fx), tz - fz));
    }

    static Cutscene.Shot shot(Stage st, double[] e0, double[] e1, double[] l0, double[] l1, int ticks) {
        return new Cutscene.Shot(st.at(e0[0], e0[1], e0[2]), st.at(e1[0], e1[1], e1[2]), st.at(l0[0], l0[1], l0[2]), st.at(l1[0], l1[1], l1[2]), ticks);
    }

    static double[] v(double x, double y, double z) {
        return new double[] {x, y, z};
    }

    /** 망치가 닿음: 불티 · 불꽃 · 모루 소리 (보는 사람에게만) */
    static void strike(Stage st, double x, double y, double z, int rgb) {
        st.fx(ParticleTypes.CRIT, x, y + 0.05, z, 12, 0.12, 0.05, 0.12, 0.45);
        st.fx(ParticleTypes.ELECTRIC_SPARK, x, y + 0.08, z, 8, 0.18, 0.06, 0.18, 0.35);
        st.fx(ParticleTypes.LAVA, x, y + 0.05, z, 3, 0.1, 0.02, 0.1, 0);
        st.fx(ParticleTypes.SMALL_FLAME, x, y + 0.05, z, 4, 0.12, 0.02, 0.12, 0.03);
        st.fx(new DustParticleOptions(rgb, 1.1F), x, y + 0.12, z, 8, 0.25, 0.12, 0.25, 0);
        st.sound("block.anvil.use", x, y, z, 0.8, 0.92 + Math.random() * 0.2);
        st.sound("block.anvil.land", x, y, z, 0.18, 1.7);
    }

    /** 반짝 (완성 · 낌) */
    static void flash(Stage st, double x, double y, double z) {
        st.fx(ParticleTypes.END_ROD, x, y, z, 16, 0.25, 0.25, 0.25, 0.08);
        st.fx(ParticleTypes.TOTEM_OF_UNDYING, x, y, z, 24, 0.2, 0.25, 0.2, 0.35);
    }

    /** 글자가 커졌다 돌아옴 */
    static void pulse(Prop p, int at, double k) {
        p.scale(at, 3, k * 1.3, Ease.OUT).scale(at + 3, 5, k, Ease.SMOOTH);
    }

    /** 숫자를 세며 차오르는 품질 (0 → q %) */
    static String quality(int q, boolean done) {
        String col = q < 40 ? "§c" : q < 70 ? "§f" : "§6";
        int cells = Math.round(q / 10F);
        StringBuilder bar = new StringBuilder(col);
        for (int i = 0; i < 10; i++) {
            if (i == cells) bar.append("§8");
            bar.append("■");
        }
        return (done ? "§6§l" : "§7") + "품질 " + col + (done ? "§l" : "") + q + "%\n" + bar;
    }

    // ------------------------------------------------------------ 대장간

    /** 모루 윗면 가운데 (망치가 닿는 곳) */
    static final double HIT_Y = 1.02;

    static int smith(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.STONE_BRICKS.defaultBlockState(), -4, 4, -4, 4, 2);
        st.wall(Blocks.DEEPSLATE_BRICKS.defaultBlockState(), -4, 4, -4.25, 4, 2);
        // 화덕 · 숯불 위 모닥불 · 숫돌 · 대장 작업대 · 통
        st.block(Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH).setValue(BlockStateProperties.LIT, true),
                -3.1, 0, -3.3, 1.2, 1.2, 1.2);
        st.block(Blocks.MAGMA_BLOCK.defaultBlockState(), -1.75, 0, -3.45, 1.1, 0.35, 1.1);
        st.block(Blocks.CAMPFIRE.defaultBlockState(), -1.75, 0.35, -3.45, 0.9, 0.9, 0.9);
        st.block(Blocks.SMITHING_TABLE.defaultBlockState(), 2.5, 0, -3.4, 1, 1, 1);
        st.block(Blocks.GRINDSTONE.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), 3.4, 0, -2.2, 0.9, 0.9, 0.9);
        st.block(Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), 3.5, 0, -3.45, 0.95, 0.95, 0.95);
        // 벽에 건 무기 (여기서 만드는 것)
        String[] rack = {"rpg:axe_gold_l10", "rpg:sword_gold_l10", "rpg:bow_gold_l10", "rpg:hammer_gold_l10"}; // 2026-12-31 방패 → 망치
        for (int i = 0; i < rack.length; i++) st.item(rack[i], -0.9 + i * 0.75, 2.55, -3.92, 0.75).light(Theater.SET_LIGHT);
        // 모루 (긴 쪽이 카메라와 나란히)
        st.block(Blocks.ANVIL.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST), 0, 0, 0, 1, 1, 1);

        RigActor gunnar = st.actor(GUNNAR, -1.15, 0, 0, -90F);
        double mx = 2.3, mz = 1.5;
        RigActor me = st.me(null, mx, 0, mz, yawTo(mx, mz, 0, 0));
        // 화덕의 연기 · 불똥 · 소리
        st.every(0, 460, 8, k -> st.fx(ParticleTypes.SMOKE, -3.1, 1.3, -3.3, 2, 0.15, 0.05, 0.15, 0.02));
        st.every(5, 460, 22, k -> st.fx(ParticleTypes.LAVA, -1.75, 0.5, -3.45, 1, 0.25, 0.05, 0.25, 0));
        st.every(10, 460, 45, k -> st.sound("block.fire.ambient", -2.2, 0.8, -3.4, 0.5, 1.0));
        st.every(30, 460, 55, k -> st.sound("block.furnace.fire_crackle", -3.1, 0.8, -3.3, 0.6, 1.0));

        // ---- 1. 전리품 · 실버 (52 ~ 118)
        String[] loot = {"rpg:loot_scarecrow", "rpg:loot_boar", "rpg:loot_nisse", "rpg:silver_coin", "rpg:silver_coin"};
        double[][] spot = {{-0.34, 1.52, 0.02}, {-0.12, 1.66, -0.04}, {0.12, 1.54, 0.04}, {0.32, 1.64, 0}, {0.02, 1.82, 0}};
        List<Prop> lootProps = new ArrayList<>();
        for (int i = 0; i < loot.length; i++) {
            int t0 = 56 + i * 6;
            Prop p = st.item(loot[i], 2.0, 1.15, 1.25, 0).billboard();
            p.show(t0, 5, 0.42).toss(t0 + 4, 16, spot[i][0], spot[i][1], spot[i][2], 0.55).spin(t0, 9);
            st.on(t0, () -> st.sound("entity.item.pickup", 2.0, 1.2, 1.2, 0.5, 1.1 + Math.random() * 0.3));
            lootProps.add(p);
        }
        // 모루로 빨려 듦 → 달군 쇠막대
        for (int i = 0; i < lootProps.size(); i++) lootProps.get(i).move(100 + i, 8, 0, 1.08, 0, Ease.IN).scale(100 + i, 8, 0, Ease.IN);
        st.on(108, () -> {
            st.fx(ParticleTypes.END_ROD, 0, 1.15, 0, 18, 0.2, 0.1, 0.2, 0.06);
            st.sound("block.amethyst_block.chime", 0, 1.1, 0, 0.9, 1.3);
            st.sound("block.fire.extinguish", 0, 1.1, 0, 0.35, 1.6);
        });
        Prop bar = st.block(Blocks.MAGMA_BLOCK.defaultBlockState(), 0, HIT_Y, 0, 0, 0, 0).light(net.minecraft.util.Brightness.FULL_BRIGHT);
        bar.scale3(108, 6, 0.6, 0.06, 0.17, Ease.BACK).outline(0xFF8A2A);

        // ---- 2. 망치질 (120 ~ 176)
        st.on(124, () -> gunnar.play("smith_hammer", 1F));
        for (int k : new int[] {133, 142, 151}) {
            st.on(k, () -> strike(st, 0, HIT_Y, 0, 0xFFB040));
            bar.scale3(k, 1, 0.66, 0.045, 0.19, Ease.OUT).scale3(k + 1, 4, 0.6, 0.06, 0.17, Ease.SMOOTH);
        }

        // ---- 3. 무기가 솟음 · 품질 (176 ~ 244)
        bar.scale3(178, 4, 0, 0, 0, Ease.IN);
        st.on(178, () -> {
            flash(st, 0, 1.3, 0);
            st.sound("entity.player.levelup", 0, 1.3, 0, 0.7, 1.4);
            st.sound("block.anvil.use", 0, 1.1, 0, 0.6, 1.6);
        });
        Prop sword = st.item("rpg:sword_gold_l10", 0, 1.05, 0, 0);
        sword.show(180, 8, 1.0).move(180, 22, 0, 1.88, 0, Ease.OUT).spin(180, 244, 9).outline(0xFFD45C);
        Prop q = st.text(quality(0, false), 0, 2.6, 0, 0);
        q.show(200, 6, 0.9);
        int target = 87;
        st.every(202, 230, 2, k -> {
            double f = Math.min(1, k / 14.0);
            int val = (int) Math.round(target * (1 - Math.pow(1 - f, 2.2)));
            q.text(quality(val, false));
            if (k % 2 == 0) st.sound("entity.experience_orb.pickup", 0, 2.4, 0, 0.25, 0.8 + f * 0.9);
        });
        st.on(232, () -> {
            q.text(quality(target, true));
            st.sound("entity.player.levelup", 0, 2.4, 0, 0.55, 1.8);
            st.fx(ParticleTypes.WAX_ON, 0, 2.5, 0, 14, 0.4, 0.15, 0.1, 0.5);
        });
        pulse(q, 232, 0.9);

        // ---- 4. 내 손에 (244 ~ 284)
        q.hide(246, 5);
        sword.toss(248, 14, mx - 0.32, 1.12, mz - 0.25, 0.5);
        st.on(250, () -> gunnar.moveTo(st.at(-1.15, 0, 0), yawTo(-1.15, 0, mx, mz)));
        sword.scale(262, 0, 0, Ease.LINEAR);
        st.on(262, () -> {
            sword.noOutline();
            me.holdMain("rpg:sword_gold_l10");
            me.play("st_cheer", 1F);
            st.fx(ParticleTypes.HAPPY_VILLAGER, mx, 1.4, mz, 12, 0.4, 0.5, 0.4, 0);
            st.sound("entity.player.levelup", mx, 1.4, mz, 0.6, 1.2);
            st.sound("item.armor.equip_iron", mx, 1.2, mz, 0.7, 1.0);
        });

        // ---- 5. 강화 (284 ~ 330) · 레벨 (331 ~ 375) · 분해 (376 ~ 418)
        st.on(286, () -> {
            me.play("st_stand", 1F);
            gunnar.moveTo(st.at(-1.15, 0, 0), -90F);
        });
        Prop flat = st.item("rpg:sword_gold_l10", 0, 1.06, 0, 0);
        flat.turn(0, 0, 0, -90, 0, Ease.LINEAR).show(286, 6, 0.85);
        Prop tag = st.text("§f+0", 0, 1.78, 0, 0);
        tag.show(288, 5, 1.1);
        st.on(290, () -> gunnar.play("smith_hammer", 1F));
        for (int k : new int[] {299, 308, 317}) st.on(k, () -> strike(st, 0, HIT_Y, 0, 0x8FD8FF));
        st.on(308, () -> {
            tag.text("§a§l+1");
            flat.outline(0x7FE09A);
            st.sound("entity.player.levelup", 0, 1.5, 0, 0.45, 1.6);
        });
        pulse(tag, 308, 1.1);
        st.on(317, () -> {
            tag.text("§a§l+2");
            st.sound("entity.player.levelup", 0, 1.5, 0, 0.45, 1.8);
        });
        pulse(tag, 317, 1.1);
        st.on(331, () -> tag.text("§fLv.10"));
        st.on(335, () -> gunnar.play("smith_hammer", 1F));
        for (int k : new int[] {344, 353, 362}) st.on(k, () -> strike(st, 0, HIT_Y, 0, 0x9CFF8A));
        st.on(353, () -> {
            tag.text("§fLv.10 §a▶ §a§lLv.15");
            st.fx(ParticleTypes.HAPPY_VILLAGER, 0, 1.3, 0, 14, 0.35, 0.3, 0.35, 0);
            st.sound("entity.player.levelup", 0, 1.5, 0, 0.6, 1.0);
        });
        pulse(tag, 353, 1.1);
        flat.hide(376, 4);
        tag.hide(374, 4);
        Prop armor = st.item("rpg:armor_harvest_basic_chest", 0, 2.7, 0, 0);
        armor.show(378, 3, 0.8).move(378, 8, 0, 1.32, 0, Ease.IN);
        st.on(386, () -> {
            st.sound("block.anvil.land", 0, 1.2, 0, 0.35, 1.3);
            st.fx(ParticleTypes.POOF, 0, 1.05, 0, 6, 0.25, 0.02, 0.25, 0.02);
        });
        st.on(388, () -> gunnar.play("smith_hammer", 1F));
        st.on(397, () -> strike(st, 0, HIT_Y, 0, 0xFFD45C));
        armor.turn(397, 2, 0, 0, 14, Ease.OUT).turn(399, 3, 0, 0, -8, Ease.SMOOTH).turn(402, 3, 0, 0, 0, Ease.SMOOTH);
        armor.scale(406, 0, 0, Ease.LINEAR);
        Prop gold = st.text("§6§l+ 골드", 0, 2.2, 0, 0);
        List<Prop> coins = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2 * i / 6 + 0.3;
            Prop c = st.item("rpg:gold_coin", 0, 1.3, 0, 0).billboard();
            c.show(406, 4, 0.4).move(406, 10, Math.cos(a) * 0.75, 1.35 + 0.08 * (i % 3), Math.sin(a) * 0.45, Ease.OUT).spin(406, 14);
            coins.add(c);
        }
        st.on(406, () -> {
            strike(st, 0, HIT_Y, 0, 0xFFD45C);
            st.fx(ParticleTypes.POOF, 0, 1.3, 0, 18, 0.3, 0.25, 0.3, 0.04);
            st.sound("entity.item.break", 0, 1.3, 0, 0.8, 0.8);
            for (int i = 0; i < 3; i++) {
                int d = i * 3;
                st.on(408 + d, () -> st.sound("entity.experience_orb.pickup", 0, 1.4, 0, 0.5, 1.0 + Math.random() * 0.4));
            }
        });
        gold.show(408, 6, 1.1);
        // ---- 6. 끝 (418 ~ 468): 동전이 내게 · 군나르가 돌아봄
        for (int i = 0; i < coins.size(); i++) {
            int t0 = 420 + i * 2;
            coins.get(i).toss(t0, 10, mx - 0.3, 1.2, mz - 0.25, 0.35).scale(t0 + 9, 1, 0, Ease.LINEAR);
            st.on(t0 + 10, () -> st.sound("entity.experience_orb.pickup", mx, 1.2, mz, 0.4, 1.3 + Math.random() * 0.3));
        }
        gold.hide(426, 5);
        st.on(426, () -> {
            gunnar.moveTo(st.at(-1.15, 0, 0), 0F);
            gunnar.play("st_offer", 1F);
        });

        shots.add(shot(st, v(5.2, 3.1, 7.0), v(3.6, 2.4, 5.4), v(0.3, 1.0, -0.8), v(0.0, 1.05, -0.5), 50));
        // (내 모습 배우 뒤 머리가 화면을 가리지 않게 — CI 51531309073 영상: 배우 옆을 지나 앞에서)
        shots.add(shot(st, v(1.0, 2.2, 3.9), v(0.6, 1.95, 3.1), v(1.1, 1.3, 0.6), v(0.2, 1.4, 0.0), 70));
        shots.add(shot(st, v(0.9, 0.9, 2.3), v(0.3, 1.0, 2.1), v(-0.4, 1.3, 0.0), v(-0.25, 1.25, 0.0), 56));
        shots.add(shot(st, v(0.0, 1.75, 2.9), v(0.0, 2.05, 2.35), v(0, 1.55, 0), v(0, 1.95, 0), 68));
        shots.add(shot(st, v(-1.9, 2.0, 2.4), v(-1.4, 1.85, 2.9), v(1.4, 1.4, 1.0), v(2.1, 1.4, 1.3), 40));
        shots.add(Cutscene.Shot.linear(st.at(0.35, 1.8, 3.0), st.at(-0.35, 1.75, 2.8), st.at(0, 1.4, 0), st.at(0, 1.4, 0), 134));
        shots.add(shot(st, v(1.4, 2.1, 4.2), v(3.2, 2.9, 6.6), v(-0.3, 1.3, 0.2), v(-0.4, 1.4, 0.0), 50));

        lines.add(new Cutscene.Line(4, 48, null, "§6§l대장간\n§f무기는 여기서 직접 만들어요"));
        lines.add(new Cutscene.Line(52, 118, "군나르", "몬스터 전리품하고 실버를 가져오면"));
        lines.add(new Cutscene.Line(120, 174, "군나르", "망치로 두드려서"));
        lines.add(new Cutscene.Line(176, 242, "군나르", "무기를 만든다! 품질은 그때그때 달라"));
        lines.add(new Cutscene.Line(244, 282, "군나르", "자, 이제 네 무기다!"));
        lines.add(new Cutscene.Line(284, 330, "군나르", "강화 — 실버로 더 세게"));
        lines.add(new Cutscene.Line(331, 375, "군나르", "레벨 올리기 — 더 높은 레벨로"));
        lines.add(new Cutscene.Line(376, 416, "군나르", "분해 — 안 쓰는 장비는 골드로"));
        lines.add(new Cutscene.Line(418, 468, "군나르", "필요하면 언제든 말을 걸어라!"));
        return 468;
    }

    // ------------------------------------------------------------ 장비 입기 (큰 화면)

    /** 화면 그림 (216 × 236) 의 높이 (칸) · 가운데 · 1칸 크기 값 */
    static final double SCREEN_H = 3.0, SCREEN_Y = 1.95, SCREEN_Z = -0.6;
    static final double SCREEN_K = SCREEN_H / 236 / Theater.PX;
    static final double P = SCREEN_H / 236;

    /** 화면 그림의 칸 (ix, iy) → 무대 자리 (앞으로 dz) */
    static double[] px(double ix, double iy, double dz) {
        return new double[] {(ix - 108) * P, SCREEN_Y + (118 - iy) * P, SCREEN_Z + dz};
    }

    /** 창 칸 (r, c) 의 가운데 (그림 칸) — 0 ~ 5 줄은 창 · 6 ~ 8 가방 · 9 핫바 */
    static double[] slot(int r, int c) {
        double x = 36 + 18 * c;
        double y = r <= 5 ? 40 + 18 * r : r <= 8 ? 161 + 18 * (r - 6) : 219;
        return new double[] {x, y};
    }

    /** 화살표 끝이 (ix, iy) 에 오는 화살표 판의 가운데 */
    static double[] tip(double ix, double iy) {
        return px(ix + 7, iy + 7.5, 0.09);
    }

    static int equip(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.POLISHED_DEEPSLATE.defaultBlockState(), -4, 4, -3, 3, 2);
        RigActor bran = st.actor(BRAN, -2.25, 0, 0.35, yawTo(-2.25, 0.35, 0.5, 4));
        double k = SCREEN_K;
        // 키 (Shift + F) — 가운데에서 눌린 뒤 화면 위로 · 화면 (메뉴 → 장비)
        Prop screen = openMenu(st, bran);
        // 화살표: 「장비」 칸 → 누름
        double[] c0 = tip(190, 200);
        Prop cur = st.panel("cursor", c0[0], c0[1], c0[2], 0);
        cur.show(58, 4, k);
        // 「장비」 타일 (칸 둘 × 줄 셋 — 2026-12-24 (2) 새 메뉴 홈: 줄 2 ~ 4 · 칸 0 ~ 1)
        double[] tile = {45, 94};
        double[] c1 = tip(tile[0], tile[1]);
        cur.move(62, 26, c1[0], c1[1], c1[2], Ease.SMOOTH);
        click(st, cur, 92, tile[0], tile[1], k);
        st.on(96, () -> {
            screen.model(Mmorpg.NS + ":theater/screen_equip");
            st.sound("item.book.page_turn", 0, 2, -0.5, 0.8, 1.0);
        });
        // 가방의 갑옷 · 반지 · 단검 (화면 칸 그림)
        double m = 16 * P;
        double[] sa = slot(6, 2), sr = slot(6, 6), sd = slot(7, 1);
        Prop armor = icon(st, "rpg:armor_harvest_basic_chest", sa, m, 96);
        Prop ring = icon(st, "rpg:artifact_ring_common", sr, m, 96);
        icon(st, "rpg:dagger_gold_l10", sd, m, 96);
        // 갑옷 → 가슴 칸 (2, 0)
        double[] c2 = tip(sa[0] + 2, sa[1] + 2);
        cur.move(104, 24, c2[0], c2[1], c2[2], Ease.SMOOTH);
        Prop hover = st.panel("hover", px(sa[0], sa[1], 0.05)[0], px(sa[0], sa[1], 0.05)[1], px(sa[0], sa[1], 0.05)[2], 0);
        hover.scale(128, 0, k, Ease.LINEAR).scale(138, 0, 0, Ease.LINEAR);
        click(st, cur, 136, sa[0] + 2, sa[1] + 2, k);
        double[] chest = slot(2, 0);
        double[] to = px(chest[0], chest[1], 0.03);
        armor.toss(138, 14, to[0], to[1], to[2], 0.3);
        Prop glow1 = st.panel("glow", to[0], to[1], SCREEN_Z + 0.04, 0);
        glow1.show(152, 6, k);
        st.on(152, () -> {
            st.sound("item.armor.equip_iron", to[0], to[1], 0, 0.9, 1.0);
            st.sound("entity.experience_orb.pickup", to[0], to[1], 0, 0.4, 1.4);
        });
        double[] tx = px(108, 96, 0.12);
        Prop def = st.text("§a§l방어력 +18", tx[0], tx[1], tx[2], 0);
        def.show(154, 6, 0.75).move(170, 16, tx[0], tx[1] + 0.25, tx[2], Ease.SMOOTH).hide(184, 4);
        // 반지 → 장신구 칸 (1, 8)
        double[] c3 = tip(sr[0] + 2, sr[1] + 2);
        cur.move(188, 18, c3[0], c3[1], c3[2], Ease.SMOOTH);
        Prop hover2 = st.panel("hover", px(sr[0], sr[1], 0.05)[0], px(sr[0], sr[1], 0.05)[1], px(sr[0], sr[1], 0.05)[2], 0);
        hover2.scale(206, 0, k, Ease.LINEAR).scale(214, 0, 0, Ease.LINEAR);
        click(st, cur, 212, sr[0] + 2, sr[1] + 2, k);
        double[] acc = slot(1, 8);
        double[] to2 = px(acc[0], acc[1], 0.03);
        ring.toss(214, 14, to2[0], to2[1], to2[2], 0.3);
        Prop glow2 = st.panel("glow", to2[0], to2[1], SCREEN_Z + 0.04, 0);
        glow2.show(228, 6, k);
        st.on(228, () -> {
            st.sound("item.armor.equip_gold", to2[0], to2[1], 0, 0.9, 1.2);
            st.sound("entity.experience_orb.pickup", to2[0], to2[1], 0, 0.4, 1.6);
        });
        double[] tx2 = px(150, 96, 0.12);
        Prop stat = st.text("§b§l스탯 +12", tx2[0], tx2[1], tx2[2], 0);
        stat.show(230, 6, 0.75).move(246, 14, tx2[0], tx2[1] + 0.25, tx2[2], Ease.SMOOTH).hide(258, 4);
        cur.hide(240, 4);
        st.on(244, () -> {
            bran.moveTo(st.at(-2.25, 0, 0.35), yawTo(-2.25, 0.35, 0.5, 5));
            bran.play("st_salute", 1F);
        });

        shots.add(shot(st, v(0.9, 2.4, 6.2), v(0.3, 2.15, 4.6), v(0, 2.05, 0), v(0, 2.1, -0.3), 44));
        shots.add(shot(st, v(0.2, 2.15, 4.4), v(0, 2.0, 3.35), v(0, 2.3, -0.6), v(0, 1.95, -0.6), 56));
        shots.add(shot(st, v(-0.3, 1.85, 3.0), v(-0.45, 1.8, 2.7), v(-0.25, 1.85, -0.6), v(-0.4, 1.8, -0.6), 86));
        shots.add(shot(st, v(0.3, 1.85, 2.8), v(0.5, 1.9, 2.6), v(0.35, 1.85, -0.6), v(0.5, 1.9, -0.6), 54));
        shots.add(shot(st, v(0.2, 2.1, 3.3), v(0.5, 2.4, 5.6), v(-0.6, 1.7, -0.4), v(-0.8, 1.7, -0.4), 50));

        lines.add(new Cutscene.Line(2, 42, null, "§b§l장비 입기\n§f갑옷 · 장신구"));
        lines.add(new Cutscene.Line(44, 100, "브란", "Shift + F 로 메뉴를 열고 「장비」"));
        lines.add(new Cutscene.Line(102, 184, "브란", "가방의 갑옷을 누르면 바로 입는다"));
        lines.add(new Cutscene.Line(186, 238, "브란", "반지 · 목걸이도 똑같이!"));
        lines.add(new Cutscene.Line(240, 290, "브란", "자, 직접 해 봐라!"));
        return 290;
    }

    /** 키 둘 (Shift + F) 이 가운데에 나와 눌리고 화면 위로 · 화면이 열림 (메뉴 홈) — 화면 소품 */
    static Prop openMenu(Stage st, RigActor guide) {
        Prop shift = st.panel("key_shift", -0.62, 2.05, 0.0, 0);
        Prop f = st.panel("key_f", 0.62, 2.05, 0.0, 0);
        Prop plus = st.text("§f§l+", 0.0, 1.98, 0.05, 0);
        shift.show(8, 6, 3.6);
        plus.show(12, 6, 1.6);
        f.show(14, 6, 3.6);
        shift.scale(28, 2, 3.0, Ease.OUT).scale(30, 4, 3.6, Ease.SMOOTH);
        f.scale(36, 2, 3.0, Ease.OUT).scale(38, 4, 3.6, Ease.SMOOTH);
        st.on(28, () -> st.sound("ui.button.click", -0.6, 2.0, 0, 0.6, 1.5));
        st.on(36, () -> st.sound("ui.button.click", 0.6, 2.0, 0, 0.6, 1.5));
        shift.move(44, 10, -0.62, 3.78, -0.5, Ease.SMOOTH).scale(44, 10, 2.2, Ease.SMOOTH);
        f.move(44, 10, 0.5, 3.78, -0.5, Ease.SMOOTH).scale(44, 10, 2.2, Ease.SMOOTH);
        plus.move(44, 10, -0.06, 3.72, -0.45, Ease.SMOOTH).scale(44, 10, 1.0, Ease.SMOOTH);
        shift.hide(100, 5);
        f.hide(100, 5);
        plus.hide(100, 5);
        Prop screen = st.panel("screen_home", 0, SCREEN_Y, SCREEN_Z, 0);
        screen.show(44, 8, SCREEN_K);
        st.on(44, () -> {
            st.sound("item.book.page_turn", 0, 2, -0.5, 0.8, 1.2);
            st.sound("ui.button.click", 0, 2, -0.5, 0.4, 1.0);
            if (guide != null) {
                guide.moveTo(st.at(-2.25, 0, 0.35), yawTo(-2.25, 0.35, 0.2, -0.6));
                guide.play("st_offer", 1F);
            }
        });
        return screen;
    }

    // ------------------------------------------------------------ 아티팩트 판 (큰 화면)

    static int relic(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.POLISHED_DEEPSLATE.defaultBlockState(), -4, 4, -3, 3, 2);
        RigActor bran = st.actor(BRAN, -2.25, 0, 0.35, yawTo(-2.25, 0.35, 0.5, 4));
        double k = SCREEN_K;
        double m = 16 * P;
        Prop screen = openMenu(st, bran);
        // 화살표: 아래 줄 「아티팩트 판」 (5, 4) → 누름 → 판 쪽
        double[] c0 = tip(190, 200);
        Prop cur = st.panel("cursor", c0[0], c0[1], c0[2], 0);
        cur.show(58, 4, k);
        double[] q = slot(5, 4);
        double[] c1 = tip(q[0] + 2, q[1] + 2);
        cur.move(62, 24, c1[0], c1[1], c1[2], Ease.SMOOTH);
        click(st, cur, 90, q[0] + 2, q[1] + 2, k);
        st.on(96, () -> {
            screen.model(Mmorpg.NS + ":theater/screen_relic");
            st.sound("item.book.page_turn", 0, 2, -0.5, 0.8, 1.0);
        });
        // 가방의 같은 계열 돌 셋 (+ 다른 것 하나)
        String stone = "rpg:relic_draupnir_common";
        int[][] bag = {{6, 1}, {6, 2}, {6, 3}};
        List<Prop> stones = new ArrayList<>();
        for (int[] b : bag) stones.add(icon(st, stone, slot(b[0], b[1]), m, 96));
        icon(st, "rpg:relic_brisingamen_common", slot(6, 6), m, 96);
        // 왼쪽: 고른 칸의 스탯 줄 여덟 (공격력 · 치명 · 치명 피해 · 룬 · 재사용 · 체력 % · 방어 · 속도 — 칸 (1 + k / 2, k % 2))
        String[] lineIcons = {"kind_atk", "kind_crit", "kind_critdmg", "kind_rune", "kind_cdr", "kind_hppct", "kind_def", "kind_speed"};
        for (int k2 = 0; k2 < lineIcons.length; k2++) icon(st, Mmorpg.NS + ":vui/" + lineIcons[k2], slot(1 + k2 / 2, k2 % 2), m, 96);
        double[] l0 = px(slot(1, 0)[0], slot(1, 0)[1], 0.04);
        Prop lineSel = st.panel("glow", l0[0], l0[1], SCREEN_Z + 0.04, 0);
        lineSel.scale(96, 0, k, Ease.LINEAR);
        int t = 104;
        for (int i = 0; i < 3; i++) {
            double[] sl = slot(bag[i][0], bag[i][1]);
            double[] ct = tip(sl[0] + 2, sl[1] + 2);
            cur.move(t, 16, ct[0], ct[1], ct[2], Ease.SMOOTH);
            Prop hv = st.panel("hover", px(sl[0], sl[1], 0.05)[0], px(sl[0], sl[1], 0.05)[1], px(sl[0], sl[1], 0.05)[2], 0);
            hv.scale(t + 16, 0, k, Ease.LINEAR).scale(t + 24, 0, 0, Ease.LINEAR);
            click(st, cur, t + 22, sl[0] + 2, sl[1] + 2, k);
            double[] cell = slot(1, 3 + i);
            double[] to = px(cell[0], cell[1], 0.03);
            stones.get(i).toss(t + 24, 12, to[0], to[1], to[2], 0.25);
            Prop g = st.panel("glow", to[0], to[1], SCREEN_Z + 0.04, 0);
            g.show(t + 36, 5, k);
            int tt = t + 36;
            st.on(tt, () -> {
                st.sound("block.amethyst_block.place", to[0], to[1], 0, 0.9, 1.1);
                st.sound("entity.experience_orb.pickup", to[0], to[1], 0, 0.35, 1.2);
            });
            t += 40;
        }
        // 셋이 이어짐 → 1단계 (t = 224)
        int on = t;
        // 제목 줄 자리 (판 위 — 판의 칸을 가리지 않게)
        double[] lt = px(108, 25, 0.14);
        Prop step = st.text("§e§l1단계 켜짐!", lt[0], lt[1], lt[2], 0);
        step.show(on, 6, 0.85);
        pulse(step, on + 8, 0.85);
        st.on(on, () -> {
            st.sound("entity.player.levelup", 0, 2.2, -0.5, 0.7, 1.3);
            st.sound("block.beacon.power_select", 0, 2.2, -0.5, 0.5, 1.4);
        });
        for (int i = 0; i < 3; i++) stones.get(i).scale(on + i * 2, 3, m * 1.3, Ease.OUT).scale(on + i * 2 + 3, 4, m, Ease.SMOOTH);
        // 오른쪽 패시브 칸에 그 계열 그림
        double[] ps = px(slot(1, 7)[0], slot(1, 7)[1], 0.03);
        Prop passive = st.item(Theater.model(stone), ItemDisplayContext.GUI, ps[0], ps[1], ps[2], 0);
        passive.show(on + 6, 6, m);
        Prop pg = st.panel("glow", ps[0], ps[1], SCREEN_Z + 0.04, 0);
        pg.show(on + 8, 5, k);
        // 2026-12-24 (2) 사용자 "아티팩트 스탯 고르는것도 알려줘": 판의 칸을 누름 → 왼쪽에서 그 칸의 스탯 줄을 고름 (체력 %)
        int pick = on + 26;
        double[] cell2 = slot(1, 4);
        double[] cc = tip(cell2[0] + 2, cell2[1] + 2);
        cur.move(pick, 16, cc[0], cc[1], cc[2], Ease.SMOOTH);
        click(st, cur, pick + 20, cell2[0] + 2, cell2[1] + 2, k);
        double[] c2w = px(cell2[0], cell2[1], 0.04);
        Prop cellSel = st.panel("glow", c2w[0], c2w[1], SCREEN_Z + 0.045, 0);
        cellSel.show(pick + 22, 5, k);
        pulse(cellSel, pick + 30, k);
        st.on(pick + 22, () -> st.sound("block.amethyst_block.chime", c2w[0], c2w[1], 0, 0.6, 1.5));
        double[] hp = slot(3, 1);
        double[] ch = tip(hp[0] + 2, hp[1] + 2);
        int pick2 = pick + 34;
        cur.move(pick2, 18, ch[0], ch[1], ch[2], Ease.SMOOTH);
        click(st, cur, pick2 + 22, hp[0] + 2, hp[1] + 2, k);
        double[] hw = px(hp[0], hp[1], 0.04);
        // 고른 줄 테가 체력 % 칸으로 옮겨 감 (예전 줄 → 새 줄)
        lineSel.move(pick2 + 22, 4, hw[0], hw[1], SCREEN_Z + 0.04, Ease.OUT);
        pulse(lineSel, pick2 + 26, k);
        double[] sw = px(hp[0] + 40, hp[1] - 4, 0.14);
        Prop statTxt = st.text("§a§l체력 % 줄", sw[0], sw[1], sw[2], 0);
        statTxt.show(pick2 + 24, 6, 0.8);
        st.on(pick2 + 22, () -> {
            st.sound("entity.experience_orb.pickup", hw[0], hw[1], 0, 0.6, 1.3);
            st.sound("block.note_block.chime", hw[0], hw[1], 0, 0.5, 1.6);
        });
        int end = pick2 + 60;
        statTxt.hide(end - 10, 5);
        cur.hide(end - 8, 4);
        st.on(end - 30, () -> {
            bran.moveTo(st.at(-2.25, 0, 0.35), yawTo(-2.25, 0.35, 0.5, 5));
            bran.play("st_salute", 1F);
        });

        shots.add(shot(st, v(0.9, 2.4, 6.2), v(0.3, 2.15, 4.6), v(0, 2.05, 0), v(0, 2.1, -0.3), 44));
        shots.add(shot(st, v(0.2, 2.15, 4.4), v(0, 2.0, 3.35), v(0, 2.3, -0.6), v(0, 1.95, -0.6), 56));
        shots.add(shot(st, v(0, 1.9, 3.3), v(0, 1.85, 3.0), v(0, 1.85, -0.6), v(0, 1.8, -0.6), on - 100));
        shots.add(shot(st, v(0, 2.2, 2.8), v(-0.3, 2.25, 2.6), v(0.05, 2.35, -0.6), v(-0.3, 2.3, -0.6), pick - on));
        shots.add(shot(st, v(-0.3, 2.25, 2.6), v(-0.45, 2.2, 2.5), v(-0.3, 2.3, -0.6), v(-0.45, 2.25, -0.6), end - 30 - pick));
        shots.add(shot(st, v(0.2, 2.1, 3.3), v(0.5, 2.4, 5.6), v(-0.6, 1.8, -0.4), v(-0.8, 1.8, -0.4), 30));

        lines.add(new Cutscene.Line(2, 42, null, "§6§l아티팩트 판\n§f3 × 3 판에 꽂는 돌"));
        lines.add(new Cutscene.Line(44, 100, "브란", "Shift + F → 아래 줄 「아티팩트 판」"));
        lines.add(new Cutscene.Line(102, on, "브란", "가방의 돌을 누르면 판에 꽂힌다"));
        lines.add(new Cutscene.Line(on, pick, "브란", "같은 계열을 이으면 단계가 켜진다!"));
        lines.add(new Cutscene.Line(pick, pick2 + 20, "브란", "판의 칸을 누르고"));
        lines.add(new Cutscene.Line(pick2 + 20, end - 30, "브란", "왼쪽에서 그 칸의 스탯 줄을 고른다"));
        lines.add(new Cutscene.Line(end - 30, end, "브란", "칸마다 원하는 스탯 하나!"));
        return end;
    }

    // ------------------------------------------------------------ 다른 사람과 (Shift + 우클릭)

    static int people(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.GRASS_BLOCK.defaultBlockState(), -4, 4, -3, 3, 2);
        st.floor(Blocks.DIRT_PATH.defaultBlockState(), -4, 4, -1, 1, 2);
        double mx = -1.25, fx = 1.25, z = 0.2;
        RigActor me = st.me(null, mx, 0, z, -90F);
        RigActor friend = st.actor(FRIEND, fx, 0, z, 90F);
        // 키: Shift + 우클릭 (내 머리 위)
        Prop shift = st.panel("key_shift", mx - 0.42, 2.55, z, 0);
        Prop plus = st.text("§f§l+", mx + 0.12, 2.5, z + 0.05, 0);
        Prop mouse = st.panel("mouse_r", mx + 0.55, 2.55, z, 0);
        shift.show(40, 6, 2.6);
        plus.show(44, 6, 1.3);
        mouse.show(46, 6, 2.6);
        shift.scale(60, 2, 2.2, Ease.OUT).scale(62, 4, 2.6, Ease.SMOOTH);
        mouse.scale(66, 2, 2.2, Ease.OUT).scale(68, 4, 2.6, Ease.SMOOTH);
        st.on(60, () -> st.sound("ui.button.click", mx, 2.5, z, 0.6, 1.4));
        st.on(66, () -> {
            st.sound("ui.button.click", mx, 2.5, z, 0.6, 1.6);
            me.play("st_reach", 1F);
        });
        // 누른 사람 둘레 고리
        Prop ring = st.panel("ring", fx, 1.2, z + 0.4, 0).billboard();
        ring.scale(68, 0, 0.8, Ease.LINEAR).scale(68, 8, 3.4, Ease.OUT).scale(76, 0, 0, Ease.LINEAR);
        shift.hide(96, 4);
        plus.hide(96, 4);
        mouse.hide(96, 4);
        // 사람 창: 이름 판 · 그림 넷 (친구 · 파티 · 결투 · 거래)
        Prop card = st.text("§f§l모험가 미르\n§7Lv.12 · 전사", fx, 3.0, z, 0);
        if (card.e instanceof eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement td) td.setBackground(0xC0141824);
        card.show(76, 6, 0.9);
        String[][] icons = {{"person", "§b친구"}, {"shield_emblem", "§a파티"}, {"sword_emblem", "§c결투"}, {"price_tag", "§6거래"}};
        List<Prop> ic = new ArrayList<>();
        for (int i = 0; i < icons.length; i++) {
            double ix = fx - 0.9 + i * 0.6;
            Prop p = st.item(Mmorpg.NS + ":icon/" + icons[i][0], fx, 2.3, z + 0.3, 0).billboard();
            p.show(84 + i * 6, 6, 0.45).move(84 + i * 6, 8, ix, 2.4, z + 0.3, Ease.OUT);
            Prop label = st.text(icons[i][1], ix, 2.12, z + 0.3, 0);
            label.show(88 + i * 6, 5, 0.8);
            int ti = 84 + i * 6;
            st.on(ti, () -> st.sound("entity.item.pickup", fx, 2, z, 0.5, 1.2 + Math.random() * 0.4));
            ic.add(p);
        }
        // 하나씩 짚어 봄: 친구 (♥) · 파티 (둘이 빛남) · 거래 (물건이 오감)
        pulse(ic.get(0), 130, 0.45);
        st.on(130, () -> {
            st.fx(ParticleTypes.HEART, 0, 2.2, z, 6, 0.6, 0.2, 0.2, 0);
            st.sound("entity.experience_orb.pickup", 0, 2, z, 0.5, 1.4);
        });
        pulse(ic.get(1), 160, 0.45);
        st.on(160, () -> {
            me.outline(0x5FC06A);
            friend.outline(0x5FC06A);
            st.sound("block.note_block.chime", 0, 2, z, 0.7, 1.2);
            st.fx(ParticleTypes.HAPPY_VILLAGER, 0, 1.2, z, 16, 1.4, 0.6, 0.3, 0);
        });
        pulse(ic.get(3), 190, 0.45);
        Prop coin = st.item("rpg:gold_coin", mx + 0.3, 1.2, z, 0).billboard();
        coin.show(192, 4, 0.4).toss(194, 14, fx - 0.3, 1.2, z, 0.5).scale(208, 3, 0, Ease.IN);
        Prop blade = st.item("rpg:sword_gold_l10", fx - 0.3, 1.25, z, 0);
        blade.show(196, 4, 0.6).toss(198, 14, mx + 0.3, 1.25, z, 0.6).scale(212, 3, 0, Ease.IN).spin(196, 12);
        st.on(206, () -> st.sound("entity.experience_orb.pickup", fx, 1.2, z, 0.6, 1.1));
        st.on(210, () -> st.sound("item.armor.equip_gold", mx, 1.2, z, 0.6, 1.2));
        st.on(220, () -> {
            me.play("st_cheer", 1F);
            friend.play("st_salute", 1F);
        });

        shots.add(shot(st, v(0.6, 2.2, 6.0), v(0.2, 1.9, 4.6), v(0, 1.2, 0), v(0, 1.3, 0.1), 40));
        shots.add(shot(st, v(-2.6, 2.0, 3.2), v(-2.2, 1.9, 2.9), v(-0.4, 1.9, 0.2), v(0.2, 1.8, 0.2), 36));
        shots.add(shot(st, v(0.2, 2.1, 3.6), v(0.6, 2.2, 3.2), v(0.9, 2.1, 0.2), v(1.1, 2.1, 0.2), 54));
        shots.add(shot(st, v(0.4, 1.9, 4.2), v(0.0, 1.8, 3.8), v(0.4, 1.8, 0.2), v(0, 1.6, 0.2), 90));
        shots.add(shot(st, v(0.0, 1.9, 4.0), v(0.6, 2.4, 5.6), v(0, 1.4, 0.2), v(0, 1.5, 0.2), 40));

        lines.add(new Cutscene.Line(2, 38, null, "§b§l다른 사람과\n§f친구 · 파티 · 결투 · 거래"));
        lines.add(new Cutscene.Line(40, 76, "브란", "다른 사람을 Shift + 우클릭!"));
        lines.add(new Cutscene.Line(76, 128, "브란", "그 사람 창이 열린다"));
        lines.add(new Cutscene.Line(128, 186, "브란", "친구 · 파티를 맺고"));
        lines.add(new Cutscene.Line(186, 222, "브란", "거래도 여기서"));
        lines.add(new Cutscene.Line(222, 260, "브란", "룬 모드 (F) 가 아닐 때만 열린다"));
        return 260;
    }

    /** 화면 칸의 아이템 그림 (가방 칸 그림처럼 — at 틱에 나타남) */
    static Prop icon(Stage st, String model, double[] slot, double m, int at) {
        double[] w = px(slot[0], slot[1], 0.03);
        return st.item(Theater.model(model), ItemDisplayContext.GUI, w[0], w[1], w[2], 0).scale(at, 0, m, Ease.LINEAR);
    }

    /** 화살표로 누름: 살짝 작아졌다 돌아옴 · 고리가 퍼짐 · 딸깍 */
    static void click(Stage st, Prop cur, int at, double ix, double iy, double k) {
        cur.scale(at, 2, k * 0.85, Ease.OUT).scale(at + 2, 3, k, Ease.SMOOTH);
        double[] w = px(ix, iy, 0.1);
        Prop ring = st.panel("ring", w[0], w[1], w[2], 0);
        ring.scale(at, 0, k * 0.25, Ease.LINEAR).scale(at, 7, k * 0.9, Ease.OUT).scale(at + 7, 0, 0, Ease.LINEAR);
        st.on(at, () -> st.sound("ui.button.click", w[0], w[1], 0, 0.7, 1.25));
    }

    // ------------------------------------------------------------ 시험 · 사진첩

    /** 사진첩: 그 장면을 바로 (처음처럼 — 본 표시를 지움) · 길이 (틱 — 못 틀면 0) */
    public static int film(ServerPlayer sp, String which) {
        sp.removeTag(TAG + which);
        return play(sp, which, null) ? lastTicks : 0;
    }

    /** 시험: 본 표시를 지움 (다음엔 처음처럼 — 건너뛸 수 없음) */
    public static void forget(ServerPlayer sp, String which) {
        sp.removeTag(TAG + which);
    }

    /** 무대 소품 수 (시험) */
    public static int props(ServerPlayer sp) {
        Stage s = Theater.of(sp);
        return s == null ? 0 : s.props.size();
    }

    /** 무대 바닥 가운데 (시험 — 없으면 null) */
    public static Vec3 origin(ServerPlayer sp) {
        Stage s = Theater.of(sp);
        return s == null ? null : s.origin;
    }

}
