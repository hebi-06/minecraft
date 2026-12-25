package mmorpg.fabric.field;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import mmorpg.core.field.Blueprint;
import mmorpg.core.field.FieldBuild;
import mmorpg.core.field.FieldTerrain;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Props;
import mmorpg.fabric.npc.NpcData;
import mmorpg.fabric.quest.MainQuests;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * 2026-12-24 4판 (플레이 피드백 "일반 몬스터 사냥터 늘리기 and 평지 사냥터로" · 카드 "세계 다시 만들기"): 늘린 사냥터 · 평지 사냥터 (field.json r 21) 는 새로 만드는
 * 청크에만 생기므로 3판과 같이 섬 모두를 다시 만듦. 레벨 · 아이템 · 퀘스트는 그대로. 2026-12-25 같은 4판에 사냥터 부락 (35칸 — FieldLairs · field.json r 39 ·
 * 43곳 옮김) 도 들어감 (4판은 0.51.6 에서 처음 나감 — 아직 4판으로 켠 서버 없음).
 * <p>
 * 2026-12-23 3판 (사용자 "섬 위치도 너무 직선으로 되어 있음 약간 퍼져 있어도 될듯" · 카드 "이대로 옮김" — field.json 섬 자리를 흩음): 모든 섬이 옮겨져 옛 청크가
 * 맞지 않으므로 겉 세계의 지역 파일을 모두 지워 섬 모두를 새로 만듦 · 모든 섬의 준비 표시 · 제단 · 사냥터 · 세계수 기록 · 메인 NPC 기록을 지움 · 들어오는 사람은
 * 모두 시작 자리로 (한 번). 레벨 · 아이템 · 퀘스트 (플레이어 속성) 는 그대로.
 * <p>
 * 2026-12-23 2판 — 한마당을 다시 만듦 (시작 섬 전체가 마을 — core FieldCapital · 섬 반지름 357 → 186): 이미 만든 세계는 시작 섬의 청크가 옛 지형 · 옛 마을이라, 서버를 켤 때
 * (세계를 불러오기 전 — SERVER_STARTING) 그 자리의 지역 파일 넷 (r.-1.-1 · r.-1.0 · r.0.-1 · r.0.0 — 섬 가운데 ±512, 다른 섬은 1,900칸 넘게 떨어짐) 을 지워
 * 새로 만들게 함 (region · entities · poi). 표시: 세계 폴더의 rpg_midgard_gen.txt = {@link #GEN} (새 세계도 처음 켤 때 적음 — 다시 지우지 않음).
 * 지운 판은 서버가 켜진 뒤 시작 섬 준비 표시 (rpg:field_ready_midgard) · 시작 자리 표시 · 시작 섬 메인 NPC 기록을 지워 NPC · 상인 · 뱃사공 · 허수아비를 새 자리에 다시
 * 세움 (FieldSetup). 다시 들어오는 사람이 옛 섬 자리 (가운데 470칸 안) 에 있으면 시작 자리로 옮김.
 */
public final class FieldRegen {
    private FieldRegen() {}

    /** 섬 맵 판 (1 = 옛 마을 · 2 = 한마당 — 섬 전체가 마을 · 3 = 섬 자리를 흩음 — 모든 섬을 다시 만듦 · 4 = 평지 사냥터 — 모든 섬을 다시 만듦) */
    static final String GEN = "4";
    static final String MARK_FILE = "rpg_midgard_gen.txt";
    static final String PLAYER_KEY = "rpg:midgard_gen";
    static final String[] REGIONS = {"r.-1.-1.mca", "r.-1.0.mca", "r.0.-1.mca", "r.0.0.mca"};
    /** 이번에 켜면서 지역 파일을 지웠는지 */
    static volatile boolean regenerated;
    /** 시험: 지운 파일 수 */
    public static int deleted;

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTING.register(FieldRegen::beforeLoad);
        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> s.execute(() -> onJoin(h.player)));
    }

    /** 세계 폴더에서 표시를 보고, 옛 판이면 시작 섬 자리의 지역 파일을 지움 */
    private static void beforeLoad(MinecraftServer server) {
        Path root;
        try {
            root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[field] midgard regen: no world folder ({})", e.toString());
            return;
        }
        Path mark = root.resolve(MARK_FILE);
        try {
            String have = Files.isRegularFile(mark) ? Files.readString(mark, StandardCharsets.UTF_8).trim() : "";
            if (GEN.equals(have)) return;
            // 섬 맵 세계 (월드 프리셋 mmorpg:field) 만 — 겉 세계 폴더가 없으면 새 세계 (지울 것 없음)
            Path dim = overworldFolder(root);
            int n = 0;
            if (dim != null && Files.isRegularFile(root.resolve("level.dat")) && isFieldWorld(root)) {
                for (String sub : new String[] {"region", "entities", "poi"}) {
                    Path dir = dim.resolve(sub);
                    if (!Files.isDirectory(dir)) continue;
                    // 3 · 4판: 섬 모두 (r.*.mca 모두) — 2판은 시작 섬 넷 (REGIONS)
                    try (java.util.stream.Stream<Path> files = Files.list(dir)) {
                        for (Path f : files.filter(q -> q.getFileName().toString().matches("r\\.-?\\d+\\.-?\\d+\\.mca")).toList()) {
                            if (Files.deleteIfExists(f)) n++;
                        }
                    }
                }
            }
            Files.writeString(mark, GEN + "\n", StandardCharsets.UTF_8);
            deleted = n;
            regenerated = n > 0;
            Mmorpg.LOG.info("[field] world regen ({} → {}): {} region files removed in {}", have.isEmpty() ? "none" : have, GEN, n, dim == null ? root : dim);
        } catch (IOException | RuntimeException e) {
            Mmorpg.LOG.warn("[field] midgard regen failed: {}", e.toString());
        }
    }

    /** 섬 맵 세계인지 (세계 설정 파일 — level.dat · data/*.dat — 에 생성기 이름 mmorpg:field 가 있음) — 다른 세계의 청크는 지우지 않게 */
    static boolean isFieldWorld(Path root) {
        java.util.List<Path> files = new java.util.ArrayList<>();
        files.add(root.resolve("level.dat"));
        Path data = root.resolve("data");
        if (Files.isDirectory(data)) {
            try (java.util.stream.Stream<Path> w = Files.walk(data, 3)) {
                w.filter(f -> f.toString().endsWith(".dat")).limit(64).forEach(files::add);
            } catch (IOException e) {
                Mmorpg.LOG.warn("[field] midgard regen: {}", e.toString());
            }
        }
        byte[] want = "mmorpg:field".getBytes(StandardCharsets.UTF_8);
        for (Path f : files) {
            if (!Files.isRegularFile(f)) continue;
            byte[] raw;
            try {
                raw = Files.readAllBytes(f);
            } catch (IOException e) {
                continue;
            }
            byte[] text = raw;
            try (java.util.zip.GZIPInputStream in = new java.util.zip.GZIPInputStream(new java.io.ByteArrayInputStream(raw))) {
                text = in.readAllBytes();
            } catch (IOException e) {
                // 압축하지 않은 파일
            }
            if (indexOf(text, want) >= 0) return true;
        }
        return false;
    }

    private static int indexOf(byte[] hay, byte[] needle) {
        outer:
        for (int i = 0; i + needle.length <= hay.length; i++) {
            for (int j = 0; j < needle.length; j++) if (hay[i + j] != needle[j]) continue outer;
            return i;
        }
        return -1;
    }

    /** 겉 세계 (overworld) 의 청크 폴더: 새 판은 dimensions/minecraft/overworld, 옛 판은 세계 폴더 그대로 (region 이 있는 쪽) */
    static Path overworldFolder(Path root) {
        for (Path p : new Path[] {root.resolve("dimensions").resolve("minecraft").resolve("overworld"), root}) {
            if (Files.isDirectory(p.resolve("region"))) return p;
        }
        return null;
    }

    /**
     * 서버가 켜진 뒤 (FieldWorld.onStarted — 섬 준비 전): 지웠으면 모든 섬 준비 · 시작 자리 · 경계 · 이야기 사냥터 · 새 NPC 묶음 표시, 제단 · 사냥터 · 세계수 기록,
     * 메인 NPC 기록을 비움 (섬 준비가 새 자리에 모두 다시 놓음)
     */
    static void afterLoad(MinecraftServer server, ServerLevel level) {
        if (!regenerated) return;
        regenerated = false;
        FieldTerrain t = FieldWorld.terrain();
        for (mmorpg.core.field.FieldPlan.Island is : t.plan().islands) Props.setWorld(server, FieldSetup.READY_PREFIX + is.id(), null);
        Props.setWorld(server, FieldWorld.SETUP_KEY, null);
        Props.setWorld(server, FieldWorld.BORDER_KEY, null);
        Props.setWorld(server, FieldSetup.STORY_ZONES_KEY, null);
        for (String k : FieldSetup.NEW_NPCS.keySet()) Props.setWorld(server, k, null);
        mmorpg.fabric.boss.Arena.clearAll(server);
        mmorpg.fabric.mob.HuntZones.clearAll(server);
        Props.setWorld(server, mmorpg.fabric.tree.TreeLog.LIST_KEY, null);
        int forgot = 0;
        for (Blueprint.Mark m : FieldBuild.build(t).marks()) {
            if (!m.id().startsWith("npc_")) continue;
            int n;
            try {
                n = Integer.parseInt(m.id().substring(4));
            } catch (NumberFormatException e) {
                continue;
            }
            MainQuests.MainNpc def = MainQuests.mainNpcByNumber(n);
            if (def == null || NpcData.mainRecord(server, def.key()) == null) continue;
            NpcData.forgetMainRecord(server, def.key());
            forgot++;
        }
        Mmorpg.LOG.info("[field] world regen: all islands reset (setup · altars · hunt zones · world trees), {} main NPC records forgotten", forgot);
    }

    /** 다시 들어온 사람: 시작 자리로 (한 번 — 3 · 4판은 섬 모두를 다시 만들어 어디에 있었든) */
    private static void onJoin(ServerPlayer sp) {
        if (sp == null || sp.isRemoved()) return;
        if (GEN.equals(Props.get(sp, PLAYER_KEY))) return;
        Props.set(sp, PLAYER_KEY, GEN);
        if (!(sp.level() instanceof ServerLevel level) || !FieldWorld.isField(level)) return;
        BlockPos spawn = level.getRespawnData().pos();
        // 처음 들어온 사람 (시작 자리 곁) 은 그대로 — 서장 첫 장면
        if (Math.hypot(sp.getX() - spawn.getX(), sp.getZ() - spawn.getZ()) < 12) return;
        int y = FieldWorld.terrain().surfaceAt(spawn.getX(), spawn.getZ()) + 1;
        sp.teleportTo(level, spawn.getX() + 0.5, y, spawn.getZ() + 0.5, java.util.Set.of(), 180F, 0F, true);
        Mmorpg.LOG.info("[field] midgard regen: {} moved to the new spawn", sp.getGameProfile().name());
    }
}
