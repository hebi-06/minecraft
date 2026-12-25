package mmorpg.fabric.field;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import mmorpg.core.field.Blueprint;
import mmorpg.core.field.FieldBuild;
import mmorpg.core.field.FieldPlan;
import mmorpg.core.field.FieldTerrain;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Props;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.mob.HuntZones;
import mmorpg.fabric.npc.Dummy;
import mmorpg.fabric.npc.NpcData;
import mmorpg.fabric.npc.NpcEditor;
import mmorpg.fabric.quest.MainQuests;
import mmorpg.fabric.quest.Quests;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.Vec3;

/**
 * 섬 맵을 열 때 섬마다 한 번 (2026-11-07): 보스 제단 (미리 지은 신전 — 보스 엔진 목록에 "지어짐") · 사냥터 (field.json zone — 몬스터마다 두 곳) ·
 * NPC (마을 · 거점의 자리표 — 메인 퀘스트 NPC 1 ~ 16 · 상인 · 직업 교관) · 훈련장 허수아비. 그 자리 청크를 불러와 세우므로 처음 열 때 몇 초 걸림.
 * 다 한 섬은 세계 속성 rpg:field_ready_&lt;섬&gt; = 판 — field.json 에 섬을 더하면 (사용자 "다음에 머 추가할때 편할거 같음") 다음에 열 때 새 섬만 준비함.
 * 이미 있는 것 (같은 번호의 메인 NPC · 같은 자리의 사냥터 · 제단) 은 그대로 둠.
 */
public final class FieldSetup {
    private FieldSetup() {}

    static final String READY_PREFIX = "rpg:field_ready_";
    static final String READY_VERSION = "1";
    /**
     * 준비한 섬에 나중에 더한 메인 NPC (세계 속성 키 → 번호 — 키마다 한 번만 세움): 2026-12-19 5장 23 가르둔 · 24 티아 · 25 술집 주인 · 26 교관 전사 ·
     * 6장 27 보르길드 · 28 하랄 · 29 시그리드 (균열 전초기지)
     */
    static final java.util.Map<String, java.util.Set<Integer>> NEW_NPCS = new java.util.LinkedHashMap<>();

    static {
        NEW_NPCS.put("rpg:field_npcs_ch5", java.util.Set.of(23, 24, 25, 26));
        NEW_NPCS.put("rpg:field_npcs_ch6", java.util.Set.of(27, 28, 29));
        NEW_NPCS.put("rpg:field_npcs_ch7", java.util.Set.of(30, 31, 32));
        // 2026-12-21 새 메인 이야기 서장 ~ 4장 (core FieldStory 자리표 — 한마당 · 밀밭 마을 · 사막 · 바다 · 눈꽃성 · 북쪽)
        java.util.Set<Integer> story = new java.util.HashSet<>();
        for (int n = 33; n <= 51; n++) story.add(n);
        NEW_NPCS.put("rpg:field_npcs_story", java.util.Set.copyOf(story));
    }

    /** 5장 자리표 키 (직업 교관 job_fire 도 이때 함께) */
    static final String NEW_NPCS_KEY = "rpg:field_npcs_ch5";
    /** 준비한 섬에 나중에 더한 직업 교관 자리표 (묶음 키 → 자리표 — 2026-12-19 5장 5-7 성지 · 2026-12-21 1장 첫 전직 밀밭 마을) */
    static final java.util.Map<String, java.util.Set<String>> NEW_JOBS = java.util.Map.of(
            "rpg:field_npcs_ch5", java.util.Set.of("job_fire"),
            "rpg:field_npcs_story", java.util.Set.of("job_farm"));
    /** 2026-12-21 새 메인 이야기 NPC 의 스킨 (번호 → 그림 이름 — tools/story_skins.py · ch6_skins) · 가는 팔 */
    static final java.util.Map<Integer, String> STORY_SKINS = java.util.Map.ofEntries(
            java.util.Map.entry(33, "nopsae"), java.util.Map.entry(34, "ine"), java.util.Map.entry(35, "lara"), java.util.Map.entry(36, "hanui"),
            java.util.Map.entry(37, "sig"), java.util.Map.entry(38, "clerk"), java.util.Map.entry(39, "father"), java.util.Map.entry(44, "hanui"),
            java.util.Map.entry(48, "sigrid"), java.util.Map.entry(51, "sigrid"),
            // 2026-12-22 남은 이야기 NPC (대화창 얼굴 — tools/story_skins.py): 조교 · 룬술사 · 지역 넷 · 2 ~ 4장
            java.util.Map.entry(2, "bran"), java.util.Map.entry(12, "eivind"), java.util.Map.entry(40, "eivind"), java.util.Map.entry(13, "olaf"),
            java.util.Map.entry(14, "ragnar"), java.util.Map.entry(41, "ragnar"), java.util.Map.entry(15, "bjorn"), java.util.Map.entry(16, "skadi"),
            java.util.Map.entry(42, "vis"), java.util.Map.entry(20, "severin"), java.util.Map.entry(43, "severin"), java.util.Map.entry(45, "mare"),
            java.util.Map.entry(46, "nurit"), java.util.Map.entry(47, "yongwang"), java.util.Map.entry(49, "hallgrim"), java.util.Map.entry(50, "niva"),
            java.util.Map.entry(8, "volva"),
            // 2026-12-24 대장장이 군나르 (튜토리얼 연출 「대장간」의 배우와 같은 그림 — tools/story_skins.py gunnar)
            java.util.Map.entry(9, "gunnar"));
    static final java.util.Set<String> STORY_SLIM = java.util.Set.of("ine", "lara", "hanui", "sig", "sigrid", "skadi", "mare", "niva", "volva");
    /** 2026-12-21 이야기 사냥터 (자리표 → 몬스터) · 한 번만 놓은 표시 */
    static final java.util.Map<String, String> STORY_ZONES = java.util.Map.of("story_bandit_den", "bandit", "story_smugglers", "bandit_desert");
    static final String STORY_ZONES_KEY = "rpg:field_zones_story";
    /**
     * 사냥터마다 몬스터 수 (2026-12-22 사용자 "몬스터 스폰이 너무 느림" — 4 → 6 · 2026-12-25 "몬스터 더 늘려봐 사람들 몹 가지고 싸움" — 6 → 10, 둘레에 사람이 더 있으면
     * 한 사람마다 더 — HuntZones.wantOf · 같은 날 사냥터가 35칸 부락이 되며 (FieldLairs) → 14, 광장 · 길 · 집 사이에 퍼짐 — HuntZones.VILLAGE_SPREAD).
     * 이미 준비한 세계도 run 이 늘림
     */
    static final int ZONE_COUNT = 14;
    /** 이야기 사냥터 (부락이 아닌 이야기 자리 — 좁음) 의 몬스터 수 */
    static final int STORY_ZONE_COUNT = 11;

    /**
     * 섬 맵 신전 자리의 제단 = 보스 필드 (2026-11-28 — 전에 준비한 세계도: 제단 블록 확인에서 빠지고, 싸움 원에 들어가면 도전 창). 이미 놓인 제단 블록은
     * 불러온 곳이면 걷어 냄.
     */
    static void markFields(ServerLevel level) {
        String dim = NpcData.dimId(level);
        boolean changed = false;
        for (FieldExtras.AltarSpot s : FieldExtras.altars()) {
            Arena.Altar a = Arena.altarAt(dim, s.pos());
            if (a == null || a.field) continue;
            a.field = true;
            changed = true;
            if (level.isLoaded(s.pos()) && level.getBlockState(s.pos()).getBlock() == mmorpg.fabric.boss.AltarBlocks.block(s.key())) {
                level.setBlock(s.pos(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
            }
        }
        if (changed) Arena.saveAltars();
    }

    /** 준비를 마친 섬인지 */
    public static boolean ready(MinecraftServer server, String island) {
        return READY_VERSION.equals(Props.world(server, READY_PREFIX + island));
    }

    /** 자리 (x, z) 가 속한 섬 (바다면 가장 가까운 섬) */
    static String islandOf(FieldTerrain t, double x, double z) {
        FieldTerrain.Column c = t.sample((int) Math.floor(x), (int) Math.floor(z), new FieldTerrain.Column());
        return c.island == null ? "" : c.island.id();
    }

    static void run(MinecraftServer server, ServerLevel level) {
        FieldTerrain t = FieldWorld.terrain();
        markFields(level);
        // 2026-12-04 사냥터 종류가 바뀐 자리 (번개 · 바위 나라 섬의 새 몬스터 — field.json): 이미 준비한 섬의 기록도 맞춤
        List<HuntZones.Want> want = new ArrayList<>();
        for (FieldPlan.Site s : t.plan().sites("zone")) want.add(new HuntZones.Want((int) Math.floor(s.x()), (int) Math.floor(s.z()), s.mob()));
        int retyped = HuntZones.syncKinds(server, level, want);
        if (retyped > 0) Mmorpg.LOG.info("[field] {} hunt zones changed kind (field.json)", retyped);
        // 2026-12-22 사냥터 수 4 → 6 (이야기 사냥터 5 → 7) · 2026-12-25 → 10 (이야기 11): 이미 준비한 세계의 기록도 늘림
        List<int[]> fieldSpots = new ArrayList<>();
        for (HuntZones.Want w : want) fieldSpots.add(new int[] {w.x(), w.z()});
        List<int[]> storySpots = new ArrayList<>();
        for (Blueprint.Mark m : FieldBuild.build(t).marks()) if (STORY_ZONES.containsKey(m.id())) storySpots.add(new int[] {(int) Math.floor(m.x()), (int) Math.floor(m.z())});
        int raised = HuntZones.raiseCounts(server, level, fieldSpots, ZONE_COUNT, HuntZones.VILLAGE_SPREAD) + HuntZones.raiseCounts(server, level, storySpots, STORY_ZONE_COUNT);
        if (raised > 0) Mmorpg.LOG.info("[field] {} hunt zones raised to {} monsters", raised, ZONE_COUNT);
        Set<String> todo = new HashSet<>();
        for (FieldPlan.Island is : t.plan().islands) if (!ready(server, is.id())) todo.add(is.id());
        // 2026-12-19 이미 준비한 섬에 새로 생긴 보스 자리 (field.json — 번개 나라 섬 벼락맞이 터): 그 자리의 보스 필드만 더함 (섬을 다시 준비하지 않음)
        String dim0 = NpcData.dimId(level);
        int added = 0;
        for (FieldExtras.AltarSpot s : FieldExtras.altars()) {
            if (todo.contains(islandOf(t, s.pos().getX(), s.pos().getZ())) || Arena.altarAt(dim0, s.pos()) != null) continue;
            Arena.Altar a = Arena.addAltar(s.key(), dim0, s.pos());
            a.field = true;
            a.built = true;
            added++;
        }
        if (added > 0) {
            Arena.saveAltars();
            Mmorpg.LOG.info("[field] {} new boss fields on prepared islands", added);
        }
        // 2026-12-19 이미 준비한 섬에 새로 생긴 메인 NPC 자리표 (불 나라 섬 족장의 천막 마을 23 ~ 26 — 5장 · 균열 전초기지 27 ~ 29 — 6장):
        // 키마다 한 번만 (세계 속성 — 지운 NPC 를 되살리지 않게)
        for (java.util.Map.Entry<String, java.util.Set<Integer>> batch : NEW_NPCS.entrySet()) {
            if ("1".equals(Props.world(server, batch.getKey()))) continue;
            java.util.Set<String> jobs = NEW_JOBS.getOrDefault(batch.getKey(), java.util.Set.of());
            int made = 0;
            for (Blueprint.Mark m : FieldBuild.build(t).marks()) {
                boolean trainer = jobs.contains(m.id());
                if (!trainer && !m.id().startsWith("npc_") || todo.contains(islandOf(t, m.x(), m.z()))) continue;
                int n = trainer ? 0 : Integer.parseInt(m.id().substring(4));
                if (!trainer && !batch.getValue().contains(n)) continue;
                Vec3 at = new Vec3(m.x(), m.y(), m.z());
                level.getChunk(BlockPos.containing(at));
                Vec3 face = at.add(dir(m.facing()).scale(5)).add(0, 1.6, 0);
                if (trainer) {
                    NpcEditor.applyRole(NpcData.spawnAt(level, at, face), "job", "");
                    made++;
                } else if (mainNpc(server, level, n, at, face, dim0)) made++;
            }
            Props.setWorld(server, batch.getKey(), "1");
            if (made > 0) Mmorpg.LOG.info("[field] {} new main NPCs on prepared islands ({})", made, batch.getKey());
        }
        // 2026-12-21 새 메인 이야기의 사냥터 (도적 굴 · 밀수꾼 포구 — core FieldStory 자리표): field.json 의 zone 을 더하면 섬의 길이 바뀌어
        // 이미 만든 땅과 어긋나므로 자리표로 한 번 (세계 속성 — 새 세계도 같음)
        if (!"1".equals(Props.world(server, STORY_ZONES_KEY))) {
            int z = 0;
            for (Blueprint.Mark m : FieldBuild.build(t).marks()) {
                String mob = STORY_ZONES.get(m.id());
                if (mob == null) continue;
                if (HuntZones.addZoneAt(server, level, mob, STORY_ZONE_COUNT, (int) Math.floor(m.x()), (int) Math.floor(m.y()), (int) Math.floor(m.z())) != null) z++;
            }
            Props.setWorld(server, STORY_ZONES_KEY, "1");
            Mmorpg.LOG.info("[field] {} story hunt zones", z);
        }
        if (todo.isEmpty()) return;
        long t0 = System.nanoTime();
        String dim = NpcData.dimId(level);
        // 보스 제단 (신전은 지형과 함께 지어짐)
        int altars = 0;
        for (FieldExtras.AltarSpot s : FieldExtras.altars()) {
            if (!todo.contains(islandOf(t, s.pos().getX(), s.pos().getZ()))) continue;
            Arena.Altar a = Arena.addAltar(s.key(), dim, s.pos());
            a.field = true;
            if (!a.built) {
                a.built = true;
                altars++;
            }
        }
        Arena.saveAltars();
        // 사냥터 (땅 위 — 몬스터는 사람이 가까이 오면 채워짐)
        int zones = 0;
        // 2026-12-24 사냥터 늘림 (사용자 "일반 몬스터 사냥터 늘리기" — field.json 44 → 70곳): 이미 준비한 섬에도 새 자리를 기록 (같은 자리 · 종류면 그대로)
        int before = HuntZones.zoneList().size();
        for (FieldPlan.Site s : t.plan().sites("zone")) {
            int x = (int) Math.floor(s.x());
            int z = (int) Math.floor(s.z());
            int y = t.surfaceAt(x, z) + 1;
            if (HuntZones.addZoneAt(server, level, s.mob(), ZONE_COUNT, x, y, z, HuntZones.VILLAGE_SPREAD) != null && todo.contains(islandOf(t, s.x(), s.z()))) zones++;
        }
        int addedZones = HuntZones.zoneList().size() - before;
        if (addedZones > 0) Mmorpg.LOG.info("[field] {} hunt zones added (field.json)", addedZones);
        // NPC · 허수아비
        int npcs = 0;
        int dummies = 0;
        List<Blueprint.Mark> marks = FieldBuild.build(t).marks();
        for (Blueprint.Mark m : marks) {
            Vec3 at = new Vec3(m.x(), m.y(), m.z());
            // 세우는 자리표만 (이동 지점 · 오르내림 발판 · 벼락 자리는 다른 곳이 씀)
            boolean place = m.id().equals("dummy") || m.id().startsWith("npc_") || m.id().startsWith("shop_") || m.id().equals("job") || m.id().startsWith("job_")
                    || m.id().startsWith("ferry_");
            if (!place || !todo.contains(islandOf(t, m.x(), m.z()))) continue;
            level.getChunk(BlockPos.containing(at));
            Vec3 face = at.add(dir(m.facing()).scale(5)).add(0, 1.6, 0);
            if (m.id().equals("dummy")) {
                float yaw = (float) Math.toDegrees(Math.atan2(-(face.x - at.x), face.z - at.z));
                if (Dummy.spawnDummyAt(level, at, yaw) != null) dummies++;
                continue;
            }
            if (m.id().startsWith("npc_")) {
                int n = Integer.parseInt(m.id().substring(4));
                if (mainNpc(server, level, n, at, face, dim)) npcs++;
                continue;
            }
            if (m.id().startsWith("shop_")) {
                Mannequin npc = NpcData.spawnAt(level, at, face);
                NpcEditor.applyRole(npc, "shop", m.id().substring(5));
                npcs++;
                continue;
            }
            // 2026-12-22 항구 뱃사공 (누르면 세계 지도 — 다른 섬으로는 항구에서)
            if (m.id().startsWith("ferry_")) {
                Mannequin npc = NpcData.spawnAt(level, at, face);
                NpcData.setKey(npc, m.id());
                NpcData.setName(npc, "뱃사공");
                NpcData.refresh(npc, 0); // 2026-12-23 RPG NPC 표 (태그 · 이름표) — 없으면 누름이 그냥 지나감
                npcs++;
                continue;
            }
            if (m.id().equals("job") || m.id().startsWith("job_")) {
                Mannequin npc = NpcData.spawnAt(level, at, face);
                NpcEditor.applyRole(npc, "job", "");
                npcs++;
            }
        }
        for (String id : todo) Props.setWorld(server, READY_PREFIX + id, READY_VERSION);
        Mmorpg.LOG.info("[field] setup of {} islands {}: {} altars built, {} hunt zones, {} NPCs, {} dummies in {} ms", todo.size(), new TreeSet<>(todo), altars, zones,
                npcs, dummies, (System.nanoTime() - t0) / 1_000_000);
    }

    /** 2026-12-20 NPC 32 (헬): 보이지 않음 · 크기 2.6 (보스 헬 모델 배우의 몸을 덮는 맞는 칸 — 누르면 대화) */
    public static void helBody(Mannequin npc) {
        npc.setInvisible(true);
        var a = npc.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
        if (a != null) a.setBaseValue(2.6);
        npc.refreshDimensions();
    }

    /**
     * 메인 NPC n 의 스킨 {그림, "slim" | "wide"} (없으면 null) — 마네킹을 세울 때 · 대화창 얼굴 (npc.Portraits). 2026-12-22: 서장의 하랄 (1) · 왕실의 시그리드
     * (11) 도 6 · 7장과 같은 그림 (같은 사람)
     */
    public static String[] mainSkin(int n) {
        // 2026-12-21 새 메인 이야기 서장 ~ 4장 (tools/story_skins.py · 시그리드는 ch6_skins)
        String story = STORY_SKINS.get(n);
        if (story != null) return new String[] {"rpg:entity/god/" + story, STORY_SLIM.contains(story) ? "slim" : "wide"};
        return switch (n) {
            // 6장 균열 전초기지 · 7장 걀라르 다리 (tools/ch6_skins.py — 시그리드만 가는 팔)
            case 1, 28, 31 -> new String[] {"rpg:entity/god/haral", "wide"};
            case 11, 29, 30 -> new String[] {"rpg:entity/god/sigrid", "slim"};
            case 27 -> new String[] {"rpg:entity/god/borgild", "wide"};
            // 5장 족장 가르둔 (tools/god_skins.py gardun) · 티아 (포르티아의 분신 — 신의 시험 배우와 같은 그림)
            case 23 -> new String[] {"rpg:entity/god/gardun", "wide"};
            case 24 -> new String[] {"rpg:entity/god/tia", "wide"};
            default -> null;
        };
    }

    /** 메인 퀘스트 NPC n 을 세움 (MainNpcs.mainNpcCommand 와 같은 기록 — 이미 세운 것이 기록에 있으면 건너뜀) */
    static boolean mainNpc(MinecraftServer server, ServerLevel level, int n, Vec3 at, Vec3 face, String dim) {
        MainQuests.MainNpc def = MainQuests.mainNpcByNumber(n);
        if (def == null) return false;
        if (NpcData.mainRecord(server, def.key()) != null) return false;
        Mannequin npc = NpcData.spawnAt(level, at, face);
        NpcData.setKey(npc, def.key());
        NpcData.setName(npc, def.name());
        if (def.smith()) NpcData.setSmith(npc, true);
        if (def.runesmith()) NpcData.setRunesmith(npc, true);
        String[] skin = mainSkin(n);
        if (skin != null) mmorpg.fabric.npc.GodNpcs.dressSkin(npc, skin[0], skin[1].equals("slim"));
        // 7장 헬 (2026-12-20 — 몸은 보스 헬 모델 배우 field.HelRift: 마네킹은 보이지 않는 큰 맞는 칸 · 누르면 대화)
        if (n == 32) helBody(npc);
        NpcData.refresh(npc, Quests.badgeCount(def.key()));
        NpcData.setMainRecord(def.key(), npc, at, dim);
        NpcData.notePos(npc, def.key(), at, dim);
        return true;
    }

    static Vec3 dir(String facing) {
        return switch (facing) {
            case "north" -> new Vec3(0, 0, -1);
            case "east" -> new Vec3(1, 0, 0);
            case "west" -> new Vec3(-1, 0, 0);
            default -> new Vec3(0, 0, 1);
        };
    }

    /** 시험: 세울 자리표 수 (이동 지점 빼고) */
    static List<String> markIds() {
        List<String> out = new ArrayList<>();
        for (Blueprint.Mark m : FieldBuild.build(FieldWorld.terrain()).marks()) if (!m.id().startsWith("waystone")) out.add(m.id());
        return out;
    }
}
