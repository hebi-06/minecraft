package mmorpg.fabric.test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import mmorpg.core.field.Blueprint;
import mmorpg.core.field.FieldBuild;
import mmorpg.core.field.FieldPlan;
import mmorpg.core.field.FieldTerrain;
import mmorpg.core.field.HelGateDesign;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.boss.AltarBlocks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.field.FieldBlocks;
import mmorpg.fabric.field.FieldExtras;
import mmorpg.fabric.field.FieldPieces;
import mmorpg.fabric.field.FieldWorld;
import mmorpg.fabric.field.HelGate;
import mmorpg.fabric.mob.HuntZones;
import mmorpg.fabric.mob.RpgMonster;
import mmorpg.fabric.npc.NpcData;
import mmorpg.fabric.quest.MainQuests;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 2026-11-07 섬 맵 사진첩 (화면 시험): 새 세계를 "월드 유형 = 섬 맵 (mmorpg:field)" 으로 만들어 찍음.
 * only=field: 섬마다 땅 모양 (fd_*) + 확인 (생성기 · 세계 경계 · 시작 자리 · 실제 청크 = 계획 · 다리 없음 · 분수 · 제단 · 사냥터 · 메인 NPC · 이동 지점 돌).
 * 2026-11-28 다리 없이 섬을 멀리 옮김 (사진 자리도 섬과 같은 만큼) · 새 섬 셋 (눈꽃성 · 불 나라 · 균열 곶) · 도착 광장 (fc_12 ~ 14).
 * only=fieldb: 마을 (광장 · 분수 · 여신상 · 성당 · 마탑 · 길드 · 장터 · 무기소 — fb_*), only=fieldc: 거점 · 작은 마을 · 신전 · 세계수 (fc_*),
 * only=fieldr: 공허 섬 시안 (헬의 영역 · 섬 꾸밈 — fr_*, 세계 확인도).
 * 2026-11-29 only=fieldd: 보스 영역 열 곳 (fdm_*), only=fieldi: 섬마다 볼거리 가까이 (fi_*), only=fieldo: 섬마다 멀리서 (fo_*) — 자리는 자리표에서 셈.
 * 2026-12-04 only=fieldg: 헬헤임 신전 문 (7-2 를 진행 중인 사람에게만 보이는 문 — field.HelGate): 닫힌 문 · 뿔피리 뒤 여는 연출 프레임 (fg_*).
 * 사진마다 걸린 시간 · 서버 틱 · 스레드가 머문 곳을 기록. 사진 → ci-logs 의 shots/.
 */
@SuppressWarnings("UnstableApiUsage")
public final class RpgFieldGallery implements FabricClientGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-field-gallery");
    private static final ResourceKey<WorldPreset> PRESET = ResourceKey.create(Registries.WORLD_PRESET, Mmorpg.id("field"));

    private final List<String> failures = new ArrayList<>();

    /** 사진 자리: 이름 · 눈 자리 (x, y, z) · 보는 곳 (x, y, z) */
    private record Shot(String name, double px, double py, double pz, double tx, double ty, double tz) {}

    /**
     * only=field: 섬의 땅 모양 (과녁에서 100칸 안팎) + 실제 청크 · 처음 준비 확인. 자리는 지형 + 짓는 것의 높이로 고름 (시야 막힘 확인 — 2026-11-07).
     * 하늘 높이에서 섬 전체를 찍던 것 (CI 42356359483) 은 보이는 거리 밖이라 빈 하늘만 나와 뺌 — 섬 전체는 배치도 (FieldPreview) 로.
     */
    private static final List<Shot> SHOTS = List.of(
            new Shot("fd_01_town_south", 0, 90, 214, 0, 85, 164),
            new Shot("fd_02_town_roofs", 67, 111, -7, 0, 75, 60),
            new Shot("fd_03_world_tree", 87, 114, -165, 0, 110, -215),
            new Shot("fd_04_snowcrown", -1640, 96, -1060, -1740, 88, -1240),
            new Shot("fd_05_shieldwall", 750, 95, 3330, 930, 72, 3330),
            new Shot("fd_06_farm_woods", 1393, 96, -743, 1451, 76, -674),
            new Shot("fd_07_dunes", -435, 99, 1462, -535, 80, 1462),
            new Shot("fd_08_red_mesa", -541, 111, 1975, -541, 101, 1865),
            new Shot("fd_09_fjords", -2554, 101, 72, -2444, 97, 72),
            new Shot("fd_10_mire", -2264, 82, 530, -2313, 66, 481),
            new Shot("fd_11_frost_peaks", 20, 145, -2114, -40, 140, -2218),
            new Shot("fd_12_glacier", 220, 160, -2368, 220, 115, -2468),
            new Shot("fd_13_void_rift", -1719, 107, -3826, -1719, 86, -3926),
            new Shot("fd_14_helheim", -1611, 107, -4303, -1611, 83, -4403),
            new Shot("fd_15_volcano", -1223, 140, 4287, -1323, 100, 4229),
            new Shot("fd_16_muspel", -1081, 100, 4212, -1081, 77, 4312),
            new Shot("fd_17_cape_pass", 360, 112, -2540, 360, 78, -2730),
            new Shot("fd_18_cape_tip", 420, 114, -2790, 360, 80, -2990));

    /**
     * only=fieldb: 다시 지은 마을 (2026-11-07 — 사용자 "건물들이 촘촘히 있는 변화한 곳과 성당, 마탑, 여신상, 커다란 분수" ·
     * "모험가 길드 · 장터 · 대장장이 무기소"): 광장 · 분수 · 여신상 · 성당 · 마탑 · 길드 · 훈련장 · 장터 · 무기소 · 큰길 · 전당 · 하늘에서.
     */
    private static final List<Shot> SHOTS_B = List.of(
            new Shot("fb_01_plaza_view", 0, 74, 82, 0, 92, 12),
            new Shot("fb_02_fountain", 10, 75, 76, 0, 78, 60),
            new Shot("fb_03_statue", 14, 78, 50, 0, 90, 27),
            new Shot("fb_04_cathedral_front", 24, 84, 48, 0, 92, 15),
            new Shot("fb_05_cathedral_aerial", 48, 108, -8, 0, 85, -4),
            new Shot("fb_06_mage_tower", -16, 94, 64, -42, 100, 32),
            new Shot("fb_07_guild", 12, 76, 54, 34, 80, 47),
            new Shot("fb_08_training", 76, 100, 46, 50, 73, 22),
            new Shot("fb_09_market", 46, 100, 114, 46, 72, 86),
            new Shot("fb_10_weaponsmith", -2, 76, 108, 12, 78, 94),
            new Shot("fb_11_west_avenue", -27, 75, 60, -90, 77, 60),
            new Shot("fb_12_south_avenue", 0, 75, 112, 0, 77, 160),
            new Shot("fb_13_town_aerial", 0, 130, 190, 0, 75, 40),
            new Shot("fb_14_royal_hall", -19, 81, -4, -34, 78, -6));

    /**
     * only=fieldf: 2026-12-19 불 나라 섬 방패 성벽 (5장 — 사용자 "성벽부터 다"): 큰 성벽 바다 쪽 면 · 동쪽 끝에서 길게 · 큰 문 · 굴 · 테라스 · 망루 (티아의 자리) ·
     * 안쪽 면 · 성지 보루 (북쪽 · 방 안) · 족장의 천막 마을 (하늘 · 천막 · 술집 · 연병장) · 섬 남쪽 하늘에서
     */
    private static final List<Shot> SHOTS_F = List.of(
            new Shot("ff_01_wall_sea", 1150, 104, 3815, 1090, 112, 3742),
            new Shot("ff_02_wall_east", 1316, 132, 3765, 1140, 112, 3740),
            new Shot("ff_03_gate_out", 1080, 93, 3812, 1080, 99, 3775),
            new Shot("ff_04_tunnel", 1080, 88, 3790, 1080, 92, 3720),
            new Shot("ff_05_terrace", 1050, 142, 3698, 1090, 124, 3750),
            new Shot("ff_06_turret_seat", 1080, 132, 3755, 1080, 138, 3782),
            new Shot("ff_07_wall_inner", 1160, 100, 3630, 1080, 108, 3700),
            new Shot("ff_08_bastion_north", 968, 97, 3635, 968, 95, 3685),
            new Shot("ff_09_bastion_room", 968, 112, 3672, 968, 86, 3698),
            new Shot("ff_10_village_aerial", 1080, 108, 3445, 1080, 78, 3520),
            new Shot("ff_11_chief_tent", 1080, 94, 3510, 1080, 96, 3538),
            new Shot("ff_12_tavern", 1079, 98, 3500, 1054, 94, 3512),
            new Shot("ff_15_tavern_hall", 1043, 93, 3511, 1062, 92, 3511),
            new Shot("ff_13_drill_ground", 1107, 98, 3485, 1107, 91, 3503),
            new Shot("ff_14_island_aerial", 1010, 170, 3605, 1080, 112, 3725));

    /**
     * only=fieldk: 2026-12-19 균열 곶 (6장 — 사용자 "전초기지부터 다" · "길목 돌다리 앞 새 싸움터"): 전초기지 (위 · 북문 안 · 지휘 천막 · 북동 망루에서 북쪽 눈밭 — 6-2) ·
     * 길목 (위 · 싸움터에서 돌판 · 다리 · 옆에서 다리 · 바위섬 북쪽 절벽) · 옮긴 공허의 결투장
     */
    private static final List<Shot> SHOTS_K = List.of(
            new Shot("fk_01_outpost_air", 360, 112, -2630, 360, 77, -2690),
            new Shot("fk_02_outpost_north_gate", 360, 80, -2688, 360, 80, -2720),
            new Shot("fk_03_command_tent", 362, 80, -2682, 350, 78, -2692),
            new Shot("fk_04_watchtower_view", 372, 88, -2720, 360, 78, -2745),
            new Shot("fk_05_pass_air", 360, 118, -2960, 360, 84, -3025),
            new Shot("fk_06_pass_arena", 360, 88, -2992, 360, 86, -3040),
            new Shot("fk_07_bridge_side", 334, 82, -3040, 360, 80, -3043),
            new Shot("fk_08_stack_cliff", 360, 88, -3064, 360, 78, -3130),
            new Shot("fk_09_knight_temple", 360, 96, -2860, 360, 84, -2900));

    /** only=fieldc: 거점 · 작은 마을 · 신전 · 세계수 (빈터 바이옴 — 나무 · 현무암 기둥에 묻히지 않는지) */
    private static final List<Shot> SHOTS_C = List.of(
            new Shot("fc_01_hamlet", 243, 89, -153, 255, 74, -120),
            new Shot("fc_02_farm_camp", 1168, 82, -598, 1140, 72, -570),
            new Shot("fc_03_desert_camp", -465, 88, 1150, -500, 74, 1150),
            new Shot("fc_04_harbor", -1481, 83, 246, -1530, 70, 255),
            new Shot("fc_05_lodge", 380, 86, -1500, 380, 75, -1540),
            new Shot("fc_06_void_outpost", 360, 90, -2650, 360, 77, -2690),
            new Shot("fc_07_ember_outpost", -1080, 92, 3900, -1080, 76, 3940),
            new Shot("fc_08_scarecrow_temple", 1899, 86, -571, 1860, 80, -610),
            new Shot("fc_09_surtr_arena", -1080, 92, 4460, -1080, 85, 4400),
            new Shot("fc_10_nidhogg_arena", 0, 124, -1940, -60, 118, -1940),
            new Shot("fc_11_world_tree_base", 25, 91, -172, 0, 90, -215),
            new Shot("fc_12_snow_gate", -1740, 105, -1302, -1740, 94, -1330),
            new Shot("fc_13_shield_gate", 1080, 86, 3138, 1080, 75, 3110),
            new Shot("fc_14_rift_gate", -1680, 94, -3642, -1680, 83, -3670),
            new Shot("fc_15_knight_temple", 360, 96, -2860, 360, 84, -2900),
            // 2026-11-28 나라 섬 둘: 이나에 마을 · 도리이 길 · 벼락받이 사당 · 계단식 논 / 큰 저울 · 서쪽 접시 · 무게 없는 곳
            new Shot("fc_16_inae_village", 2160, 90, 1838, 2160, 76, 1785),
            new Shot("fc_17_torii_path", 2190, 120, 1520, 2155, 112, 1470),
            new Shot("fc_18_bolt_shrine", 2194, 132, 1466, 2160, 128, 1432),
            new Shot("fc_19_terraces", 2060, 112, 1600, 2120, 100, 1520),
            new Shot("fc_20_great_scale", 3600, 138, -292, 3600, 152, -360),
            new Shot("fc_21_sage_pan", 3548, 116, -330, 3520, 112, -360),
            new Shot("fc_22_weightless", 3740, 120, -460, 3790, 125, -510),
            new Shot("fc_23_scale_deck", 3602, 169, -356, 3540, 150, -360));

    /**
     * only=fieldr: 2026-11-28 공허 섬 시안 (사용자 "한 섬 시안 먼저") — 헬의 영역 (원 북쪽 · 위에서 · 어귀 · 걀라르 다리 · 흐베르겔미르 폭포 — 2026-12-03 궁전 · 헬그린드를 없앰) ·
     * 섬 꾸밈 (옛 마을 터 · 공허 버섯나무 · 수정 버섯 숲 · 감시 초소)
     */
    private static final List<Shot> SHOTS_R = List.of(
            new Shot("fr_01_hel_north", -1680, 90, -4446, -1680, 92, -4495), // 2026-12-03 궁전을 없앤 원 북쪽 (거상 둘) — 전 fr_01_hel_hall
            new Shot("fr_02_hel_aerial", -1635, 130, -4410, -1680, 92, -4490),
            // 2026-12-03 헬그린드를 없앤 영역 어귀 · 망자의 길 — 전 fr_03_helgrind. 눈은 섬 길 가운데 (x 6) 위 10칸: x 0 은 길에서 6칸이라
            // 다리 앞 비움을 뺀 뒤 창백한 숲 잎 무리 속이었음 (CI 47099263255)
            new Shot("fr_03_hel_entrance", -1674, 92, -4348, -1680, 86, -4425),
            new Shot("fr_04_gjallar", -1632, 96, -4282, -1671, 80, -4312),
            new Shot("fr_05_hvergelmir", -1760, 98, -4298, -1808, 90, -4322),
            new Shot("fr_06_ruins", -1863, 93, -3963, -1890, 81, -3990),
            new Shot("fr_07_great_fungus", -1710, 92, -3770, -1760, 100, -3820),
            new Shot("fr_08_grove", -1930, 96, -3810, -1965, 90, -3838),
            new Shot("fr_09_outpost", -1580, 93, -3892, -1605, 82, -3920),
            new Shot("fr_10_from_north", -1680, 93, -4492, -1680, 84, -4400), // 전 fr_10_from_throne (궁전 앞 자리)
            new Shot("fr_11_hut", -1800, 92, -3742, -1820, 85, -3760),
            new Shot("fr_12_stones", -1490, 95, -4110, -1510, 84, -4130),
            // 2026-11-29 "아직 너무 들판인거 같음 … 신전 같은거는 디테일을 좀 만 더": 궁전 정면 (탑 · 거상) · 헬헤임 창백한 숲 · 열주와 납골당 · 공허 들
            new Shot("fr_13_colossi", -1650, 91, -4456, -1682, 93, -4487), // 2026-12-03 헬의 거상 둘 — 전 fr_13_hall_facade
            new Shot("fr_14_pale_forest", -1840, 102, -4310, -1910, 86, -4370),
            new Shot("fr_15_graves", -1750, 98, -4395, -1708, 85, -4442), // 2026-12-03 납골당을 뺀 무덤 들 (전 fr_15_crypts)
            new Shot("fr_16_void_field", -1510, 108, -3875, -1590, 80, -3960),
            // 2026-12-03 사용자 "헬도 같이 하자": 원 담장을 뺀 원 가장자리 · 이음 바닥 · 흩뜨린 열주 (서쪽 · 동남쪽에서)
            new Shot("fr_17_hel_edge_west", -1742, 98, -4476, -1676, 83, -4458),
            new Shot("fr_18_hel_edge_southeast", -1624, 97, -4420, -1686, 83, -4464),
            // 2026-12-20 7장: 대균열 틈 (원 북쪽 · 거상 둘 사이 — 땅의 금 · 허공의 틈 · 붙잡는 망자의 손 · 틈 앞의 헬) · 걀라르 다리 양옆의 망자
            new Shot("fr_19_rift", -1680, 88, -4454, -1680, 94, -4495),
            new Shot("fr_20_rift_side", -1656, 93, -4478, -1680, 92, -4495),
            new Shot("fr_21_bridge_dead", -1670.5, 82, -4298, -1670.5, 81.5, -4326));

    /**
     * only=fieldd: 2026-11-29 보스 영역 열 곳 (사용자 "이런 느낌으로 다른 섬도 하자") — 어귀 위 (자리표 view_보스) 에서 원 뒤 신전 (look_보스) 쪽.
     * 눈 자리가 땅에 묻히지 않게 그 칸 땅 + 6 이상.
     */
    private static List<Shot> domainShots() {
        FieldTerrain t = FieldWorld.terrain();
        Map<String, Blueprint.Mark> look = new HashMap<>();
        List<Blueprint.Mark> view = new ArrayList<>();
        for (Blueprint.Mark m : FieldBuild.build(t).marks()) {
            if (m.id().startsWith("view_")) view.add(m);
            if (m.id().startsWith("look_")) look.put(m.id().substring(5), m);
        }
        List<Shot> out = new ArrayList<>();
        for (Blueprint.Mark v : view) {
            String boss = v.id().substring(5);
            Blueprint.Mark l = look.get(boss);
            if (l == null) continue;
            double y = Math.max(v.y(), t.surfaceAt((int) Math.floor(v.x()), (int) Math.floor(v.z())) + 6);
            out.add(new Shot(String.format(Locale.ROOT, "fdm_%02d_%s", out.size() + 1, boss), v.x(), y, v.z(), l.x(), l.y(), l.z()));
        }
        return out;
    }

    /** 볼거리 차례 (사진마다 하나 — 섬마다 꾸밈 FieldIsles 의 자리표 poi_종류) */
    static final List<String> POI_KINDS = List.of("waterfall", "oasisfall", "frozenfall", "lavafall", "hut", "lodge", "stones", "ruins", "camp", "orchard", "stilts", "wreck",
            "barrow", "obelisks");

    static double[] front(String facing) {
        return switch (facing) {
            case "north" -> new double[] {0, -1};
            case "east" -> new double[] {1, 0};
            case "west" -> new double[] {-1, 0};
            default -> new double[] {0, 1};
        };
    }

    /** only=fieldi: 볼거리 가까이 (종류마다 하나 — 아직 안 찍은 섬의 것 먼저 · 앞 13 ~ 18칸 · 옆 5 ~ 6칸 · 위 8 ~ 11칸에서) */
    private static List<Shot> poiShots() {
        FieldTerrain t = FieldWorld.terrain();
        List<Shot> out = new ArrayList<>();
        java.util.Set<String> used = new java.util.HashSet<>();
        for (String kind : POI_KINDS) {
            Blueprint.Mark pick = null;
            for (Blueprint.Mark m : FieldBuild.build(t).marks()) {
                if (!m.id().equals("poi_" + kind)) continue;
                if (pick == null) pick = m;
                if (!used.contains(islandOf(t, m.x(), m.z()))) {
                    pick = m;
                    break;
                }
            }
            if (pick == null) continue;
            Blueprint.Mark m = pick;
            String island = islandOf(t, m.x(), m.z());
            used.add(island);
            // 눈 자리는 볼거리 둘레 빈터 안 (숲 섬에서 바닐라 나무가 가리지 않게 — CI 46213562596)
            double[] f = front(m.facing());
            boolean fall = kind.endsWith("fall");
            double d = fall ? 18 : 13;
            double side = fall ? 6 : 5;
            double px = m.x() + f[0] * d + f[1] * side;
            double pz = m.z() + f[1] * d - f[0] * side;
            double py = Math.max(m.y() + (fall ? 11 : 8), t.surfaceAt((int) Math.floor(px), (int) Math.floor(pz)) + 4);
            double tx = m.x() + (fall ? f[0] : 0);
            double tz = m.z() + (fall ? f[1] : 0);
            out.add(new Shot(String.format(Locale.ROOT, "fi_%02d_%s_%s", out.size() + 1, kind, island), px, py, pz, tx, m.y() + (fall ? 8 : 3), tz));
        }
        return out;
    }

    /** only=fieldo: 섬마다 멀리서 (첫 볼거리 앞 70칸 · 옆 25칸 · 위 40칸 — 숲 · 바위 봉우리 · 흩뿌림이 함께 보이게) */
    private static List<Shot> overviewShots() {
        FieldTerrain t = FieldWorld.terrain();
        List<Shot> out = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Blueprint.Mark m : FieldBuild.build(t).marks()) {
            if (!m.id().startsWith("poi_")) continue;
            String island = islandOf(t, m.x(), m.z());
            if (island.equals("gull") || island.equals("seal") || island.equals("serpent") || !seen.add(island)) continue;
            double[] f = front(m.facing());
            double px = m.x() + f[0] * 70 + f[1] * 25;
            double pz = m.z() + f[1] * 70 - f[0] * 25;
            double py = Math.max(m.y() + 40, t.surfaceAt((int) Math.floor(px), (int) Math.floor(pz)) + 25);
            out.add(new Shot(String.format(Locale.ROOT, "fo_%02d_%s", out.size() + 1, island), px, py, pz, m.x() + f[0] * 5, m.y() + 2, m.z() + f[1] * 5));
        }
        return out;
    }

    /**
     * only=fieldt: 2026-12-22 키운 마을 · 거점 · 사냥터 (사용자 "마을이나 성이 개작네" · "사냥터같은 곳도 없고") — 한마당 북쪽 왕성 · 마을 위 · 거점 넷 위 · 거점 길 ·
     * 작은 마을 · 사냥터 둘 · 한마당 랜드마크 (길드 · 마탑 · 시전). 자리는 field.json (섬을 줄여 옮긴 자리) 에서.
     */
    private static List<Shot> townShots() {
        FieldTerrain t = FieldWorld.terrain();
        FieldPlan plan = t.plan();
        List<Shot> out = new ArrayList<>();
        FieldPlan.Site town = plan.site("town");
        if (town != null && mmorpg.core.field.FieldTerrain.treeInTown(plan)) {
            // 2026-12-23 한마당 (섬 전체가 마을 · 세계수 한가운데 — core FieldCapital): 세계수 광장 · 위 · 큰 건물 · 성벽 · 바깥 마을 · 항구
            double x = town.x();
            double z = town.z();
            double g = plan.sea + 9;
            out.add(new Shot("ft_20_tree_plaza", x + 3, g + 3.2, z + 45, x, g + 30, z));
            out.add(new Shot("ft_21_aerial_south", x + 60, g + 120, z + 215, x, g, z - 10));
            out.add(new Shot("ft_22_aerial_north_west", x - 170, g + 95, z - 150, x, g, z));
            out.add(new Shot("ft_23_castle_avenue", x + 2, g + 5, z - 47, x, g + 16, z - 100));
            out.add(new Shot("ft_24_temple_square", x + 8, g + 5, z - 51, x + 36, g + 18, z - 57));
            out.add(new Shot("ft_25_guild_avenue", x + 70, g + 5, z - 2, x + 84, g + 12, z + 18));
            out.add(new Shot("ft_26_tower_road", x - 30, g + 3, z - 30, x - 59, g + 40, z - 59));
            out.add(new Shot("ft_27_market_street", x - 1, g + 4, z + 66, x + 20, g + 5, z + 86));
            out.add(new Shot("ft_28_inn", x - 46, g + 5, z + 44, x - 56, g + 8, z + 64));
            out.add(new Shot("ft_29_rune_hall", x + 48, g + 5, z + 46, x + 56, g + 7, z + 63));
            out.add(new Shot("ft_30_training", x - 68, g + 12, z + 4, x - 86, g + 1, z - 24));
            out.add(new Shot("ft_31_ring_street", x + 50, g + 3, z + 42, x + 66, g + 3, z + 10));
            out.add(new Shot("ft_32_south_gate_outside", x + 6, g + 6, z + 140, x, g + 7, z + 112));
            out.add(new Shot("ft_33_outer_town", x + 150, g + 30, z - 110, x + 110, g, z - 60));
            out.add(new Shot("ft_34_harbor", x + 175, g + 14, z + 24, x + 205, g - 4, z));
            out.add(new Shot("ft_35_stream_mills", x - 105, g + 22, z + 40, x - 140, g, z + 60));
        } else if (town != null) {
            double x = town.x();
            double z = town.z();
            double g = plan.sea + 9;
            out.add(new Shot("ft_01_castle_from_town", x + 4, g + 4, z - 96, x, g + 16, z - 150));
            out.add(new Shot("ft_02_town_aerial", x + 40, g + 95, z + 210, x, g, z - 40));
            // 2026-12-22 랜드마크 (사용자 "마탑이나 시전이나 길드나 — 특별히 힘을 더 써서"): 길드 앞 · 마탑 멀리 · 마탑 문 · 시전 들머리 · 시전 위
            out.add(new Shot("ft_10_guild_front", x + 10, g + 7, z - 34, x + 34, g + 13, z - 14));
            out.add(new Shot("ft_11_tower_far", x + 10, g + 35, z + 40, x - 42, g + 55, z - 31));
            out.add(new Shot("ft_12_tower_gate", x - 21, g + 5, z - 25, x - 42, g + 9, z - 31));
            out.add(new Shot("ft_13_market_gate", x + 19, g + 7, z + 28, x + 46, g + 5, z + 28));
            out.add(new Shot("ft_14_market_above", x + 30, g + 24, z + 62, x + 46, g + 3, z + 28));
            out.add(new Shot("ft_15_tower_street", x - 12, g + 3, z - 8, x - 42, g + 40, z - 31));
            // 둘째 묶음 (사용자 카드 "왕성 · 훈련장 · 룬 공방 · 여관"): 여관 앞 · 룬 공방 · 훈련장 (왕성은 ft_01)
            out.add(new Shot("ft_16_inn", x + 2, g + 4, z + 64, x - 10, g + 7, z + 46));
            out.add(new Shot("ft_17_rune_hall", x - 33, g + 12, z + 3, x - 42, g + 8, z - 9));
            out.add(new Shot("ft_18_training_yard", x + 22, g + 10, z - 24, x + 46, g + 1, z - 37));
            // 왕성 (마을이 커져 ft_01 은 줄집에 가림): 동쪽 밖 들에서 비스듬히
            out.add(new Shot("ft_19_castle_side", x + 56, g + 20, z - 128, x, g + 12, z - 156));
        }
        String[][] camps = {{"farm_camp", "ft_03_farm_town"}, {"desert_camp", "ft_04_desert_town"}, {"sea_camp", "ft_05_harbor_town"},
                {"north_camp", "ft_06_north_town"}, {"hamlet_farm", "ft_08_hamlet_farm"}};
        for (String[] cmp : camps) {
            FieldPlan.Site s = plan.site(cmp[0]);
            if (s == null) continue;
            double g = t.surfaceAt((int) Math.floor(s.x()), (int) Math.floor(s.z()));
            double r = s.r();
            out.add(new Shot(cmp[1], s.x() + r * 0.7, g + r * 0.75, s.z() + r * 1.25, s.x(), g + 4, s.z()));
            if (cmp[0].equals("farm_camp")) out.add(new Shot("ft_07_farm_street", s.x() + 2, g + 2.6, s.z() + 36, s.x() + 2, g + 7, s.z() + 80));
        }
        // 2026-12-28 집끼리 뚫렸던 곳 (사용자 "맵 겹쳐서 또 건물 뚫린거 몇개 있더라" — core FieldResolve): 한마당 줄집 둘 · 농장 거점 줄집 · 북쪽 거점 긴 집
        int[][] fix = {{40, -82, 14, 10, 12}, {-72, 44, 13, -12, 12}, {1191, -590, 13, 12, 12}, {327, -1816, 14, 12, 14}};
        String[] fixName = {"ft_36_fix_capital_east", "ft_37_fix_capital_west", "ft_38_fix_farm_rows", "ft_39_fix_north_rows"};
        for (int i = 0; i < fix.length; i++) {
            int[] f = fix[i];
            double g = t.surfaceAt(f[0], f[1]);
            out.add(new Shot(fixName[i], f[0] + f[2], g + f[4], f[1] + f[3], f[0], g + 5, f[1]));
        }
        // 사냥터 사진은 only=fieldh (부락 — huntShots)
        return out;
    }

    static String islandOf(FieldTerrain t, double x, double z) {
        FieldPlan.Island is = t.sample((int) Math.floor(x), (int) Math.floor(z), new FieldTerrain.Column()).island;
        return is == null ? "sea" : is.id();
    }

    /** 보이는 거리 (청크) — 12 는 CI 의 소프트웨어 그리기에서 사진마다 45초 안에 다 못 그림 (CI 42356359483) */
    private static final int VIEW = 8;
    /** 사진마다 청크를 기다리는 최대 틱 (다 그렸다는 신호는 CI 에서 끝내 오지 않음 — 45초면 사진은 다 차 있음, CI 42364178888) */
    private static final int CHUNK_WAIT = 900;

    @Override
    public void runTest(ClientGameTestContext ctx) {
        boolean a = RpgProdSmoke.only("field");
        boolean b2 = RpgProdSmoke.only("fieldb");
        boolean c3 = RpgProdSmoke.only("fieldc");
        boolean r4 = RpgProdSmoke.only("fieldr");
        boolean d5 = RpgProdSmoke.only("fieldd");
        boolean i6 = RpgProdSmoke.only("fieldi");
        boolean o7 = RpgProdSmoke.only("fieldo");
        boolean g8 = RpgProdSmoke.only("fieldg");
        boolean f9 = RpgProdSmoke.only("fieldf");
        boolean k10 = RpgProdSmoke.only("fieldk");
        boolean t11 = RpgProdSmoke.only("fieldt");
        boolean h12 = RpgProdSmoke.only("fieldh");
        if (RpgProdSmoke.active() || !a && !b2 && !c3 && !r4 && !d5 && !i6 && !o7 && !g8 && !f9 && !k10 && !t11 && !h12) return;
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(c -> {
                    c.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
                    for (WorldCreationUiState.WorldTypeEntry e : c.getNormalPresetList()) if (e.preset().is(PRESET)) c.setWorldType(e);
                })
                .create()) {
            TestServerContext server = world.getServer();
            world.getConnection().waitForChunksRender();
            if (a || r4) server.runOnServer(s -> checkWorld(s));
            // 26.3 의 놀이 규칙 이름 (doDaylightCycle → advance_time, doWeatherCycle → advance_weather — 옛 이름은 "Incorrect argument" 로 무시돼 밤이 됨)
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule advance_weather false");
            server.runCommand("time set 6000");
            server.runCommand("weather clear");
            server.runCommand("gamemode spectator @a");
            ctx.runOnClient(mc -> {
                mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.renderDistance().set(VIEW);
                if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); // 손 · 화면 칸 없이 (F1)
                noAfkLimit(mc);
            });
            ctx.waitTicks(20);
            Sampler sampler = new Sampler();
            sampler.watch("server", server.computeOnServer(s -> Thread.currentThread()));
            sampler.watch("render", ctx.computeOnClient(mc -> Thread.currentThread()));
            sampler.start();
            try {
                if (a) for (Shot s : SHOTS) shot(ctx, server, world, s, sampler);
                if (b2) for (Shot s : SHOTS_B) shot(ctx, server, world, s, sampler);
                if (c3) for (Shot s : SHOTS_C) shot(ctx, server, world, s, sampler);
                if (r4) for (Shot s : SHOTS_R) shot(ctx, server, world, s, sampler);
                if (d5) for (Shot s : domainShots()) shot(ctx, server, world, s, sampler);
                if (i6) for (Shot s : poiShots()) shot(ctx, server, world, s, sampler);
                if (o7) for (Shot s : overviewShots()) shot(ctx, server, world, s, sampler);
                if (g8) gateShots(ctx, server, world, sampler);
                if (f9) for (Shot s : SHOTS_F) shot(ctx, server, world, s, sampler);
                if (k10) for (Shot s : SHOTS_K) shot(ctx, server, world, s, sampler);
                if (t11) for (Shot s : townShots()) shot(ctx, server, world, s, sampler);
                if (h12) {
                    for (Shot s : huntShots()) {
                        shot(ctx, server, world, s, sampler);
                        huntCheck(server, s);
                    }
                }
            } finally {
                sampler.stop();
            }
        }
        LOG.info("[field-gallery] done, {} failed checks{}", failures.size(), failures.isEmpty() ? "" : ": " + String.join(" / ", failures));
        if (!failures.isEmpty()) throw new AssertionError("field gallery failed: " + String.join(" / ", failures));
    }

    /** 사진첩 세계의 플레이어 (한 사람) */
    private static ServerPlayer you(MinecraftServer s) {
        return s.getPlayerList().getPlayers().get(0);
    }

    /**
     * only=fieldg: 2026-12-04 헬헤임 신전 문 (사용자 "B로 하자" — 궁전 · 헬그린드를 없앤 뒤 7-2 "굳게 닫힌 신전 문" 을 그 사람에게만 보이는 문으로): 닫힌 문 (망자의 길 ·
     * 앞 · 옆 · 뿔 자국 가까이 · 봉인 고리 위에서) → 뿔피리 (HelGate.open) 뒤 연출 프레임 (뿔 자국 빛 · 틈 · 봉인 풀림 · 문이 안쪽으로 열림 · 위에서부터 흩어짐 ·
     * 사라진 뒤). 관전 모드라 밀어냄 없음.
     */
    private void gateShots(ClientGameTestContext ctx, TestServerContext server, TestSingleplayerContext world, Sampler sampler) {
        double[] o = server.computeOnServer(s -> {
            ServerPlayer sp = you(s);
            HelGate.close(sp);
            HelGate.Spot spot = HelGate.spot(sp);
            return spot == null ? null : new double[] {spot.origin().x, spot.origin().y, spot.origin().z, spot.radius()};
        });
        check(o != null, "hel gate spot (hel field altar in the overworld)");
        if (o == null) return;
        double x = o[0] + HelGateDesign.SEAM_X;
        double y = o[1];
        double z = o[2];
        // 눈 자리 y 는 발 (눈 = 발 + 1.62)
        List<Shot> closed = List.of(
                new Shot("fg_01_gate_road", x, y + 3.5, z + 32, x, y + 8, z + 1),
                new Shot("fg_02_gate_front", x, y - 0.2, z + 11, x, y + 5.5, z + 0.5),
                new Shot("fg_03_gate_side", x + 15, y + 4.5, z + 14, x, y + 8, z + 1),
                new Shot("fg_04_gate_marks", x - 1.5, y + 2.0, z + 5, x - 0.5, y + 4.5, z + 0.5),
                new Shot("fg_05_gate_seal", x + 28, y + 22, z + 26, x, y, z - o[3]));
        for (Shot s : closed) shot(ctx, server, world, s, sampler);
        int pieces = server.computeOnServer(s -> {
            HelGate.View v = HelGate.view(you(s));
            return v == null ? -1 : v.pieces();
        });
        check(pieces == HelGateDesign.parts().size(), "hel gate shown to the player (" + pieces + "/" + HelGateDesign.parts().size() + " pieces)");
        // 연출: 문 앞 17칸에서 (뿔 · 꼭대기까지 보이게)
        shot(ctx, server, world, new Shot("fg_06_open_t000", x, y + 1.0, z + 17, x, y + 7, z + 0.5), sampler);
        boolean opened = server.computeOnServer(s -> HelGate.open(you(s)));
        check(opened, "hel gate opens (horn)");
        int[] at = {28, 52, 62, 84, 106, 128, 150, 172, 214};
        int now = 0;
        for (int t : at) {
            ctx.waitTicks(t - now);
            now = t;
            ctx.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, "fg_07_open_t%03d", t)).withSize(1280, 720));
        }
        boolean gone = server.computeOnServer(s -> HelGate.view(you(s)) == null && HelGate.OPENED.equals(HelGate.state(you(s))));
        check(gone, "hel gate gone after opening · state opened");
        server.runOnServer(s -> HelGate.clear(you(s)));
    }

    private void check(boolean ok, String what) {
        if (ok) LOG.info("[field-gallery] OK   {}", what);
        else {
            LOG.warn("[field-gallery] FAIL {}", what);
            failures.add(what);
        }
    }

    private void checkWorld(MinecraftServer s) {
        ServerLevel level = s.overworld();
        FieldTerrain t = FieldWorld.terrain();
        FieldPlan plan = t.plan();
        check(FieldWorld.isField(level), "overworld uses the island map generator");
        check(Math.abs(level.getWorldBorder().getSize() - plan.borderSize) < 1, "world border " + level.getWorldBorder().getSize());
        var spawn = level.getRespawnData().pos();
        check(spawn.getX() == plan.spawnX && spawn.getZ() == plan.spawnZ, "spawn at the village square " + spawn.toShortString());
        // 실제 청크: 섬 가운데 · 바다 · 거점의 땅 블록 (나무 밑 흙 · 눈 덮임 허용) · 바이옴 칸
        FieldTerrain.Column c = new FieldTerrain.Column();
        List<int[]> probes = new ArrayList<>();
        // 짓는 것이 덮지 않은 칸만 (CI 42359496849: 항구 건물 칸 · CI 42364178888: 마을 섬 칸이 새 마을 줄집 자리)
        for (FieldPlan.Island is : plan.islands) {
            probe(probes, (int) is.x(), (int) is.z(), new int[][] {{37, -23}, {-160, 40}, {120, -180}, {-60, 200}, {200, 160}});
            probes.add(new int[] {(int) (is.x() + is.radius() * 1.6), (int) is.z()});
        }
        for (FieldPlan.Site site : plan.sites("camp")) probe(probes, (int) site.x(), (int) site.z(), new int[][] {{5, 5}, {-6, 7}, {8, -6}, {-9, -9}, {12, 0}});
        List<String> bad = new ArrayList<>();
        for (int[] p : probes) {
            level.getChunk(p[0] >> 4, p[1] >> 4);
            t.sample(p[0], p[1], c);
            BlockState got = level.getBlockState(new BlockPos(p[0], c.ground, p[1]));
            BlockState want = FieldBlocks.of(c.top, p[0], c.ground, p[1]);
            boolean ground = sameGround(got, want, c.hasWater() && c.water > c.ground);
            String biome = level.getNoiseBiome(p[0] >> 2, (c.ground + 1) >> 2, p[1] >> 2).unwrapKey().map(k -> k.identifier().toString()).orElse("?");
            String wantBiome = t.biomeAt(((p[0] >> 2) << 2) + 2, ((p[1] >> 2) << 2) + 2);
            if (!ground || !biome.equals(wantBiome)) bad.add(p[0] + " " + p[1] + ": " + got + " want " + want + " · " + biome + " want " + wantBiome);
        }
        check(bad.isEmpty(), "real chunks = plan (" + (probes.size() - bad.size()) + "/" + probes.size() + ") " + String.join(" / ", bad));
        // 2026-11-28 다리 없음 (이동 지점 돌로만)
        check(t.spans().isEmpty(), "no bridges");
        // 마을: 광장 분수 · 이동 지점 돌
        FieldPlan.Site town = plan.site("town");
        int g = plan.sea + 9;
        level.getChunk((int) town.x() >> 4, (int) town.z() >> 4);
        if (mmorpg.core.field.FieldTerrain.treeInTown(plan)) {
            // 2026-12-23 한마당: 세계수 광장 남쪽 불의 돌길 (가운데 줄 붉은 네더 벽돌) · 광장 돌 바닥 고리
            level.getChunk((int) town.x() >> 4, ((int) town.z() + 42) >> 4);
            check(level.getBlockState(new BlockPos((int) town.x(), g, (int) town.z() + 33)).is(Blocks.RED_NETHER_BRICKS), "fire path at the tree plaza");
        } else {
            check(level.getBlockState(new BlockPos((int) town.x(), g, (int) town.z())).is(Blocks.CHISELED_QUARTZ_BLOCK), "fountain at the square");
        }
        // 처음 준비: 보스 제단 (지어짐) · 사냥터 · 메인 NPC 1 ~ 16 기록
        int built = 0;
        for (FieldExtras.AltarSpot a : FieldExtras.altars()) {
            Arena.Altar found = Arena.altarAt(NpcData.dimId(level), a.pos());
            if (found != null && found.built) built++;
            level.getChunk(a.pos().getX() >> 4, a.pos().getZ() >> 4);
            // 2026-11-28 보스 필드: 제단 블록 없음 · 목록의 제단은 field (싸움 원에 들어가면 도전 창)
            if (a.key().equals("scarecrow_king") || a.key().equals("hel")) {
                check(found != null && found.field, "field altar of " + a.key());
                check(level.getBlockState(a.pos()).getBlock() != AltarBlocks.block(a.key()), "no altar block at " + a.key());
            }
        }
        check(built == FieldExtras.altars().size() && built == plan.sites("boss").size(), "temples registered as built " + built + "/" + plan.sites("boss").size());
        check(HuntZones.zoneList().size() >= plan.sites("zone").size(), "hunt zones " + HuntZones.zoneList().size() + "/" + plan.sites("zone").size());
        // 메인 NPC 모두 (2026-11-28 나라 섬 17 ~ 22 포함)
        int recorded = 0;
        List<Integer> missing = new ArrayList<>();
        for (MainQuests.MainNpc def : MainQuests.MAIN_NPCS) {
            if (NpcData.mainRecord(s, def.key()) != null) recorded++;
            else missing.add(def.n());
        }
        check(recorded == MainQuests.MAIN_NPCS.size(), "main quest NPCs placed (" + recorded + "/" + MainQuests.MAIN_NPCS.size() + ", missing " + missing + ")");
        for (Blueprint.Mark m : FieldBuild.build(t).marks()) {
            if (!m.id().startsWith("waystone")) continue;
            BlockPos at = BlockPos.containing(m.x(), m.y(), m.z());
            level.getChunk(at.getX() >> 4, at.getZ() >> 4);
            check(level.getBlockState(at).is(Blocks.LODESTONE), "waystone stone at " + at.toShortString() + " = " + level.getBlockState(at));
        }
    }

    /** (x, z) + 어긋남 가운데 짓는 것이 덮지 않은 첫 칸을 확인 목록에 */
    static void probe(List<int[]> probes, int x, int z, int[][] offsets) {
        for (int[] o : offsets) {
            if (!covered(x + o[0], z + o[1])) {
                probes.add(new int[] {x + o[0], z + o[1]});
                return;
            }
        }
    }

    /**
     * (x, z) 칸을 짓는 것 (다리 말고) 이 덮는지 — 2026-11-29 섬마다 숲 · 땅 덮개 조각 (FieldIsles.Wild) 이 섬 전체 네모를 차지해 네모로만 보면 모든 칸이 덮임
     * → 그 칸에 실제로 블록을 놓는 조각만 셈 (조각의 column 을 돌려 봄).
     */
    static boolean covered(int x, int z) {
        FieldTerrain t = FieldWorld.terrain();
        FieldTerrain.Column c = new FieldTerrain.Column();
        boolean[] hit = new boolean[1];
        for (FieldBuild.Piece p : FieldPieces.pieces()) {
            if (p instanceof FieldBuild.Bridge) continue; // 2026-11-28 꾸밈 (숲 바닥 · 눈) 도 땅을 바꿈 — 다리만 빼고 모두
            if (x < p.minX() || x > p.maxX() || z < p.minZ() || z > p.maxZ()) continue;
            t.sample(x, z, c);
            p.column(x, z, c, (y, b) -> hit[0] = true);
            if (hit[0]) return true;
        }
        return false;
    }

    /**
     * 화면 시험이 오래 돌면 (입력 없이 10분) 클라이언트가 "자리 비움" 으로 화면을 초당 10장으로 줄이고, 시험은 서버 틱을 화면에 맞춰 돌려
     * 서버도 초당 10틱이 됨 (CI 42359496849: 11분째부터 사진마다 157초). 26.3 옵션 inactivityFpsLimit → MINIMIZED (최소화했을 때만 줄임).
     * 이름이 바뀌었으면 기록만 남김 (반사로 찾음 — 컴파일은 늘 됨).
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void noAfkLimit(net.minecraft.client.Minecraft mc) {
        try {
            Object opt = mc.options.getClass().getMethod("inactivityFpsLimit").invoke(mc.options);
            Class<?> type = Class.forName("net.minecraft.client.InactivityFpsLimit");
            Object minimized = Enum.valueOf((Class) type, "MINIMIZED");
            opt.getClass().getMethod("set", Object.class).invoke(opt, minimized);
            LOG.info("[field-gallery] inactivity fps limit → {}", minimized);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.warn("[field-gallery] inactivity fps limit not changed: {}", e.toString());
        }
    }

    /**
     * 땅 블록이 계획과 같은지: 같은 블록, 풀 → 흙 · 고사리흙 · 이끼 · 눈 (나무 밑 · 눈 덮임), 돌 겉 → 다른 돌 · 광석 (바이옴 장식의 광석 덩이 —
     * CI 42356359483: 바다 밑 심층암 자리에 안산암), 물 밑 바닥 → 굳은 블록이면 됨 (자갈 · 점토 덩이).
     */
    static boolean sameGround(BlockState got, BlockState want, boolean underWater) {
        if (got.getBlock() == want.getBlock()) return true;
        // 이끼 낀 조약돌 = 바닐라 장식 forest_rock 의 바위 (CI 46121652796: 갈매기 바위 확인 칸에 바위가 앉음)
        if (want.is(Blocks.GRASS_BLOCK) && (got.is(Blocks.DIRT) || got.is(Blocks.PODZOL) || got.is(Blocks.MOSS_BLOCK) || got.is(Blocks.SNOW_BLOCK)
                || got.is(Blocks.MOSSY_COBBLESTONE))) return true;
        boolean solid = !got.isAir() && got.getFluidState().isEmpty();
        if (underWater) return solid;
        return want.is(BlockTags.BASE_STONE_OVERWORLD) && solid && (got.is(BlockTags.BASE_STONE_OVERWORLD) || got.getBlock().getDescriptionId().contains("ore"));
    }

    private static void shot(ClientGameTestContext ctx, TestServerContext server, TestSingleplayerContext world, Shot s, Sampler sampler) {
        shot(ctx, server, world, s, sampler, CHUNK_WAIT);
    }

    /** wait = 청크가 다 그려지길 기다리는 최대 틱 */
    private static void shot(ClientGameTestContext ctx, TestServerContext server, TestSingleplayerContext world, Shot s, Sampler sampler, int wait) {
        double dx = s.tx() - s.px();
        double dz = s.tz() - s.pz();
        double dy = s.ty() - (s.py() + 1.62);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(Math.atan2(-dy, Math.hypot(dx, dz)));
        long t0 = System.nanoTime();
        int k0 = server.computeOnServer(MinecraftServer::getTickCount);
        sampler.reset();
        server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", s.px(), s.py(), s.pz(), yaw, pitch));
        ctx.waitTicks(3);
        ctx.getInput().lookAt(yaw, pitch);
        ctx.waitTicks(60);
        boolean all = true;
        try {
            world.getConnection().waitForChunksRender(true, wait);
        } catch (AssertionError e) {
            all = false;
        }
        ctx.waitTicks(4);
        ctx.takeScreenshot(TestScreenshotOptions.of(s.name()).withSize(1280, 720));
        double sec = (System.nanoTime() - t0) / 1e9;
        int k1 = server.computeOnServer(MinecraftServer::getTickCount);
        int entities = server.computeOnServer(sv -> {
            int n = 0;
            for (Entity e : sv.overworld().getAllEntities()) if (e != null) n++;
            return n;
        });
        LOG.info("[field-gallery] shot {} in {} s{} · server {} tps · {} entities · {}", s.name(), String.format(Locale.ROOT, "%.0f", sec),
                all ? "" : " (chunks not all rendered)", String.format(Locale.ROOT, "%.1f", (k1 - k0) / sec), entities, sampler.report());
    }

    private static final String HUNT_SHOT = "fh_";

    /**
     * only=fieldh: 2026-12-25 사냥터 = 부락 (사용자 "사냥터도 더 크게 오크 부락 같은걸로 만들어서 사냥터라는걸 알게 해" · "35칸으로") — 몬스터마다 첫 사냥터 하나 (25곳),
     * 담 밖 남동쪽 위에서 부락 전체 (fh_&lt;몬스터&gt;) · 찍은 뒤 몬스터가 다 찼는지 · 담 (35칸) 안에 있는지
     */
    private static List<Shot> huntShots() {
        FieldTerrain t = FieldWorld.terrain();
        List<Shot> out = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (FieldPlan.Site s : t.plan().sites("zone")) {
            if (s.mob() == null || !seen.add(s.mob())) continue;
            double g = t.surfaceAt((int) Math.floor(s.x()), (int) Math.floor(s.z()));
            out.add(new Shot(HUNT_SHOT + s.mob(), s.x() + 34, g + 34, s.z() + 44, s.x(), g + 2, s.z() + 2));
        }
        return out;
    }

    /** 2026-12-25 사용자 "몬스터 더 늘려봐": 사냥터 사진을 찍은 때 다 찼는지 · 몬스터가 울타리 안에 있는지 (관전자는 사람 수에 안 듦 → 기본 수) */
    private void huntCheck(TestServerContext server, Shot s) {
        if (!s.name().startsWith(HUNT_SHOT)) return;
        int[] c = server.computeOnServer(sv -> zoneCount(sv, s.tx(), s.tz()));
        String id = s.name().substring(HUNT_SHOT.length());
        if (c == null) check(false, "hunt zone " + id + " found");
        else check(c[0] >= c[2] && c[1] >= c[2] - 1, "hunt zone " + id + " full: " + c[0] + "/" + c[2] + " alive · " + c[1] + " inside the wall");
    }

    /** 가장 가까운 사냥터 (가운데 4칸 안): 살아 있는 몬스터 · 담 (35칸) 안 · 사냥터 수. 없으면 null */
    private static int[] zoneCount(MinecraftServer sv, double x, double z) {
        ServerLevel level = sv.overworld();
        HuntZones.Zone best = null;
        double bd = 4;
        for (HuntZones.Zone zn : HuntZones.zoneList()) {
            double d = Math.hypot(zn.x() + 0.5 - x, zn.z() + 0.5 - z);
            if (d < bd) {
                bd = d;
                best = zn;
            }
        }
        if (best == null) return null;
        HuntZones.Zone zn = best;
        double cx = zn.x() + 0.5;
        double cz = zn.z() + 0.5;
        int inside = level.getEntitiesOfClass(RpgMonster.class, new AABB(cx - 36, zn.y() - 12, cz - 36, cx + 36, zn.y() + 12, cz + 36),
                m -> m.isAlive() && m.entityTags().contains(zn.tag()) && Math.hypot(m.getX() - cx, m.getZ() - cz) <= 34).size();
        return new int[] {HuntZones.aliveIn(level, zn), inside, zn.count()};
    }

    /**
     * 서버 · 화면 스레드가 어디서 시간을 쓰는지 (25 ms 마다 스택을 봄 — 사진마다 많이 걸린 곳 다섯). CI 42356359483 에서 바다 쪽 사진부터 서버가
     * 15초씩 밀려 (Can't keep up) 청크가 늦게 옴 — 원인을 보려고.
     */
    private static final class Sampler {
        private final List<Thread> threads = new ArrayList<>();
        private final List<String> names = new ArrayList<>();
        private final List<Map<String, Integer>> counts = new ArrayList<>();
        private int samples;
        private volatile boolean running = true;

        void watch(String name, Thread t) {
            names.add(name);
            threads.add(t);
            counts.add(new HashMap<>());
        }

        void start() {
            Thread th = new Thread(() -> {
                while (running) {
                    sample();
                    try {
                        Thread.sleep(25);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
            }, "field-gallery-sampler");
            th.setDaemon(true);
            th.start();
        }

        void stop() {
            running = false;
        }

        private synchronized void sample() {
            samples++;
            for (int i = 0; i < threads.size(); i++) {
                Thread t = threads.get(i);
                Thread.State st = t.getState();
                String key = st == Thread.State.RUNNABLE ? key(t.getStackTrace()) : "idle";
                counts.get(i).merge(key, 1, Integer::sum);
            }
        }

        /** 맨 위 칸 ← 처음 게임 칸 ← 처음 모드 칸 */
        static String key(StackTraceElement[] st) {
            if (st.length == 0) return "?";
            StringBuilder b = new StringBuilder(shortName(st[0]));
            String game = null;
            String mod = null;
            for (StackTraceElement e : st) {
                String c = e.getClassName();
                if (game == null && (c.startsWith("net.minecraft.") || c.startsWith("com.mojang."))) game = shortName(e);
                if (mod == null && c.startsWith("mmorpg.")) mod = shortName(e);
            }
            if (game != null && !game.equals(b.toString())) b.append(" < ").append(game);
            if (mod != null) b.append(" < ").append(mod);
            return b.toString();
        }

        static String shortName(StackTraceElement e) {
            String c = e.getClassName();
            return c.substring(c.lastIndexOf('.') + 1) + "." + e.getMethodName();
        }

        synchronized void reset() {
            samples = 0;
            for (Map<String, Integer> m : counts) m.clear();
        }

        synchronized String report() {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < threads.size(); i++) {
                List<Map.Entry<String, Integer>> list = new ArrayList<>(counts.get(i).entrySet());
                list.sort((x, y) -> y.getValue() - x.getValue());
                b.append(names.get(i)).append(" [");
                for (int k = 0; k < Math.min(5, list.size()); k++) {
                    if (k > 0) b.append(" | ");
                    b.append(Math.round(100.0 * list.get(k).getValue() / Math.max(1, samples))).append("% ").append(list.get(k).getKey());
                }
                b.append("] ");
            }
            return b.toString().trim();
        }
    }
}
