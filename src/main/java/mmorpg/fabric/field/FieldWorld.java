package mmorpg.fabric.field;

import mmorpg.core.field.FieldPlan;
import mmorpg.core.field.FieldTerrain;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Props;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelData;

/**
 * 섬 맵 (2026-11-07 — 사용자 "필드 전체" → "섬형으로 할래 … 섬하나하나를 크게"; 2026-11-28 다리 없이 섬을 멀리 — 이동 지점 돌 · 바다 끝 안개):
 * 지형 생성기 · 바이옴 고르기를 등록하고,
 * 섬 맵으로 만든 세계를 처음 열 때 세계 경계 (field.json border) · 시작 자리 (마을 광장) 를 정함.
 * 새 세계 만들기의 "월드 유형 → 섬 맵 (MMO RPG)" 또는 서버 server.properties 의 level-type=mmorpg:field.
 */
public final class FieldWorld {
    private FieldWorld() {}

    /** 세계 속성 (Props) — 처음 준비를 마친 판 (판이 오르면 다시 준비) */
    static final String SETUP_KEY = "rpg:field_setup";
    static final String SETUP_VERSION = "1";

    private static volatile FieldTerrain terrain;

    public static void init() {
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Mmorpg.id("field"), FieldChunkGenerator.CODEC);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, Mmorpg.id("field"), FieldBiomeSource.CODEC);
        ServerLifecycleEvents.SERVER_STARTED.register(FieldWorld::onStarted);
        FieldRegen.init(); // 2026-12-23 한마당 (섬 전체가 마을): 이미 만든 세계의 시작 섬 청크를 다시 만들게
        FieldPieces.init();
        FieldWaystones.init();
        WorldMap.init(); // 2026-12-21 세계 지도: 섬은 레벨 + 전투력으로 열림 · 지도에서 누르면 이동
        FieldFog.init(); // 2026-11-28 다리 없음: 섬 사이는 이동 지점 돌로만 (먼 바다는 안개가 밀어냄)
        FieldLifts.init(); // 2026-11-28 나라 섬: 큰 저울 오르내림 발판
        FieldShrines.init(); // 2026-11-28 나라 섬: 벼락받이 사당의 밤 벼락
        FieldAmbient.init(); // 2026-11-28 공허 섬 시안: 폭포 물보라
        HelGate.init(); // 2026-12-04 사용자 "B로 하자": 7-2 헬헤임 신전 문 (그 사람에게만 보이는 문 · 봉인 · 뿔피리)
        HelRift.init(); // 2026-12-20 7장 대균열 틈 (사용자 "모두에게 늘") · 붙잡는 망자의 손 · 헬 · 걀라르 다리의 망자
        mmorpg.fabric.quest.Ch5Scenes.init(); // 2026-12-19 5장 자리 연출 (「방패 성벽」 · 「불의 밤」 — 그 사람이 성벽에 가면)
        mmorpg.fabric.quest.Ch6Scenes.init(); // 2026-12-19 6장 자리 연출 (「틈을 여는 헬」 · 「망자의 전갈」 — 망루 · 북문)
        mmorpg.fabric.quest.Ch7Scenes.init(); // 2026-12-20 7장 (걀라르 다리 물결 · 뿔피리 문 · 이야기 헬 갈래 · 등을 맞댐 · 30년 만의 인사)
        mmorpg.fabric.quest.Ch8Scenes.init(); // 2026-12-27 8장 아버지 (틈 너머 무대 · 막이 오른다 · 아는 얼굴들 · 이야기 로키 · 보는 이들 · 주간 레이드 열기)
        mmorpg.fabric.quest.Ch9Scenes.init(); // 2026-12-29 9장 빈 이삭 (산허리 논 · 사당의 밤 · 라라와 넘치는 벼락)
        mmorpg.fabric.quest.StoryFlow.init(); // 2026-12-21 새 메인 이야기 서장 ~ 4장 (처음 들어옴 · 저절로 끝 · 기억 · 자리 연출 — 6 · 7장 자리 훅을 이어 부름)
        FireShields.init(); // 2026-12-19 5-6 무너진 성벽 줄을 그 사람에게만 다시 채움
    }

    /** 지형 (field.json 한 벌 — 처음 쓸 때 만듦) */
    public static FieldTerrain terrain() {
        FieldTerrain t = terrain;
        if (t == null) {
            synchronized (FieldWorld.class) {
                t = terrain;
                if (t == null) terrain = t = new FieldTerrain(FieldPlan.get());
            }
        }
        return t;
    }

    public static boolean isField(ServerLevel level) {
        return level != null && level.getChunkSource().getGenerator() instanceof FieldChunkGenerator;
    }

    // ------------------------------------------------------------ 2026-12-23 마을 안 (사용자 "마을에서는 직업스킬만 안나가게 하고 싶음")

    /** 마을 자리 (마을 · 캠프 · 작은 마을 — field.json sites, 반지름 r 안) */
    private static volatile java.util.List<FieldPlan.Site> towns;

    static java.util.List<FieldPlan.Site> towns() {
        java.util.List<FieldPlan.Site> t = towns;
        if (t == null) {
            java.util.List<FieldPlan.Site> out = new java.util.ArrayList<>();
            FieldPlan plan = terrain().plan();
            for (String kind : new String[] {"town", "camp", "hamlet"}) out.addAll(plan.sites(kind));
            towns = t = java.util.List.copyOf(out);
        }
        return t;
    }

    /** 섬 맵 (오버월드) 의 마을 안에 서 있는지 */
    public static boolean inTown(net.minecraft.server.level.ServerPlayer sp) {
        return sp != null && sp.level() instanceof ServerLevel lv && isField(lv) && lv.dimension() == Level.OVERWORLD && inTown(sp.getX(), sp.getZ());
    }

    /** 그 자리 (x · z) 가 마을 · 캠프 · 작은 마을의 반지름 안인지 */
    public static boolean inTown(double x, double z) {
        for (FieldPlan.Site s : towns()) {
            double dx = x - s.x(), dz = z - s.z();
            if (dx * dx + dz * dz <= s.r() * s.r()) return true;
        }
        return false;
    }

    static int minBlockX(ChunkPos p) {
        return p.getMinBlockX();
    }

    static int minBlockZ(ChunkPos p) {
        return p.getMinBlockZ();
    }

    /** 세계 속성 — 마지막으로 맞춘 field.json 의 세계 경계 ("x z 크기") — 섬을 더하며 경계를 넓히면 다음에 열 때 맞춤 */
    static final String BORDER_KEY = "rpg:field_border";

    private static void onStarted(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (!isField(level)) return;
        FieldRegen.afterLoad(server, level);
        if (!SETUP_VERSION.equals(Props.world(server, SETUP_KEY))) spawn(server, level);
        border(server, level);
        noVanillaSpawns(server);
        FieldSetup.run(server, level);
    }

    /**
     * 2026-12-22 사용자 피드백 "자연 몬스터 나옴": 섬 맵의 바이옴에는 자연 스폰 목록이 없지만 바닐라의 다른 스폰 (밤의 적대 몹 · 팬텀 · 약탈대 · 워든 · 습격 ·
     * 떠돌이 상인) 을 게임 규칙으로 끔 — 우리 몬스터는 사냥터 · 이야기 자리가 코드로 부르므로 이 규칙과 상관없음
     */
    static void noVanillaSpawns(MinecraftServer server) {
        offSpawns(server.getGameRules(), server);
        for (ServerLevel l : server.getAllLevels()) if (l.getGameRules() != server.getGameRules()) offSpawns(l.getGameRules(), server);
        Mmorpg.LOG.info("[field] vanilla natural spawns off");
    }

    private static void offSpawns(net.minecraft.world.level.gamerules.GameRules g, MinecraftServer server) {
        g.set(net.minecraft.world.level.gamerules.GameRules.SPAWN_MONSTERS, false, server);
        g.set(net.minecraft.world.level.gamerules.GameRules.SPAWN_PHANTOMS, false, server);
        g.set(net.minecraft.world.level.gamerules.GameRules.SPAWN_PATROLS, false, server);
        g.set(net.minecraft.world.level.gamerules.GameRules.SPAWN_WARDENS, false, server);
        g.set(net.minecraft.world.level.gamerules.GameRules.SPAWN_WANDERING_TRADERS, false, server);
        g.set(net.minecraft.world.level.gamerules.GameRules.RAIDS, false, server);
    }

    /** 시작 자리 (마을 광장 남쪽) — 처음 한 번 */
    private static void spawn(MinecraftServer server, ServerLevel level) {
        FieldPlan plan = terrain().plan();
        BlockPos spawn = new BlockPos(plan.spawnX, terrain().surfaceAt(plan.spawnX, plan.spawnZ) + 1, plan.spawnZ);
        level.setRespawnData(LevelData.RespawnData.of(Level.OVERWORLD, spawn, 180F, 0F));
        Props.setWorld(server, SETUP_KEY, SETUP_VERSION);
        Mmorpg.LOG.info("[field] island map ready: spawn {}", spawn.toShortString());
    }

    /** 세계 경계 (field.json border) — 처음, 그리고 field.json 의 경계가 바뀌었을 때만 (관리자가 /worldborder 로 바꾼 것은 그대로 둠) */
    private static void border(MinecraftServer server, ServerLevel level) {
        FieldPlan plan = terrain().plan();
        String sig = plan.borderX + " " + plan.borderZ + " " + plan.borderSize;
        if (sig.equals(Props.world(server, BORDER_KEY))) return;
        level.getWorldBorder().setCenter(plan.borderX, plan.borderZ);
        level.getWorldBorder().setSize(plan.borderSize);
        Props.setWorld(server, BORDER_KEY, sig);
        Mmorpg.LOG.info("[field] world border {} at {} {}", plan.borderSize, plan.borderX, plan.borderZ);
    }
}
