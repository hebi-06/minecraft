package mmorpg.fabric.field;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.core.field.Blueprint;
import mmorpg.core.field.FieldBuild;
import mmorpg.core.field.FieldPlan;
import mmorpg.core.field.FieldTerrain;
import mmorpg.fabric.Notify;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.ui.MenuForm;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-22 섬 안 이동 (사용자 "섬이 ㅈㄴ 넓어서 해당 섬 내에서 할 수 있는 이동수단이 필요 — 항구를 만들어서 항구에서는 섬끼리 움직이고 메뉴창에서 하는 TP는
 * 해당 섬 위치 이동으로" · 카드 "주요 장소 모두"): 메뉴의 이동 단추 · 이동 지점 돌을 누르면 지금 섬의 주요 장소 목록 — 지금 퀘스트 갈 곳 · 마을 (이동 지점 돌) ·
 * 항구 (뱃사공 — 다른 섬으로) · 작은 마을 · 사냥터 (몬스터마다) · 보스 제단 (싸움터 바깥). 처음부터 모두 열림. 고르면 1초 모아 그 자리로 (WorldMap.cast — 맞거나
 * 움직이면 멈춤 · 보스 싸움 · 연출 중에는 못 감).
 */
public final class IslandTravel {
    private IslandTravel() {}

    /**
     * 갈 곳: 종류 (quest · town · harbor · hamlet · zone · boss — 2026-12-23 이동 창 핀) · 단추 글자 · 자리 (발 — ground 면 고를 때 땅 높이를 잼, 메뉴를 열 때
     * 청크를 많이 불러오지 않게) · 바라볼 쪽 · 도착 이름
     */
    record Dest(String kind, String label, Vec3 at, boolean ground, float yaw, String place) {}

    /** 묶음 섬 (뱀의 섬 · 갈매기 바위 · 물개 바위 = 바다 섬) */
    static final Map<String, String> PART_OF = Map.of("serpent", "tides", "gull", "tides", "seal", "tides");

    static String group(String island) {
        return PART_OF.getOrDefault(island, island);
    }

    /** 묶음 섬 id (바다 섬 셋 = tides — 길 안내의 "다른 섬") */
    public static String groupOf(String island) {
        return group(island);
    }

    /** 그 자리의 섬 (필드 밖 · 바다 · 다른 차원이면 null) */
    public static FieldPlan.Island islandAt(net.minecraft.world.level.Level lv, double x, double z) {
        if (!(lv instanceof ServerLevel level) || !FieldWorld.isField(level) || level != level.getServer().overworld()) return null;
        return FieldWorld.terrain().sample((int) Math.floor(x), (int) Math.floor(z), new FieldTerrain.Column()).island;
    }

    /** 지금 섬 (필드 밖 · 바다면 null) */
    static String islandOf(ServerPlayer sp) {
        if (!(sp.level() instanceof ServerLevel level) || !FieldWorld.isField(level) || level != level.getServer().overworld()) return null;
        FieldPlan.Island is = FieldWorld.terrain().sample((int) Math.floor(sp.getX()), (int) Math.floor(sp.getZ()), new FieldTerrain.Column()).island;
        return is == null ? null : group(is.id());
    }

    public static void open(ServerPlayer sp) {
        String island = islandOf(sp);
        if (island == null) {
            Notify.notify(sp, "§b[이동] §7섬 위에서만 쓸 수 있습니다", 60);
            return;
        }
        // 2026-12-24 (3) 처음 쓰는 이동: 연출 「이동」 먼저 (quest.TheaterScenes — 끝나면 이 창)
        if (mmorpg.fabric.quest.TheaterScenes.firstThen(sp, mmorpg.fabric.quest.TheaterScenes.TRAVEL, () -> open(sp))) return;
        List<Dest> list = dests(sp, island);
        WorldMap.Island wi = WorldMap.island(island);
        String name = wi == null ? island : wi.name();
        // 2026-12-23 모드 없는 클라이언트: 섬 지도 창 (TravelWindow — 사용자 "이동 UI에서도 기본적인 마크 UI말고 우리 UI로 세련되게")
        if (TravelWindow.supports(sp) && TravelWindow.open(sp, island, name, list)) return;
        MenuForm form = new MenuForm("§l섬 안 이동 §8· §r" + name, "§7고르면 1초 뒤 그 자리로 갑니다 (맞거나 움직이면 멈춤).\n§7다른 섬으로는 §b항구의 뱃사공§7에게.");
        for (Dest d : list) form.button(d.label());
        form.show(sp, sel -> {
            if (sel < 0 || sel >= list.size()) return;
            go(sp, list.get(sel), name);
        });
    }

    /** 고른 곳으로 (1초 모아 — 이미 거기면 알림만) */
    static void go(ServerPlayer sp, Dest d, String islandName) {
        // 2026-12-24 퀘스트 갈 곳은 NPC 발 높이를 먼저 (집 안 NPC 곁 — 사용자 "퀘스트 지역으로 tp시 지붕위로 tp 되는 경우가 있음")
        double hint = d.kind().equals("quest") && d.at().y != 0 ? d.at().y : Double.NaN;
        Vec3 at = d.ground() ? ground(sp.level(), d.at().x, hint, d.at().z) : d.at();
        if (at.distanceToSqr(sp.position()) < 16) {
            Notify.notify(sp, "§b[이동] §7이미 " + d.place() + " §7에 있습니다", 60);
            return;
        }
        SkillFx.playFor(sp, "random.click", 1.2, 0.8);
        WorldMap.cast(sp, at, d.yaw(), d.place(), islandName);
    }

    /** 이 섬의 갈 곳 (차례: 지금 퀘스트 · 마을 · 항구 · 작은 마을 · 사냥터 · 보스) */
    static List<Dest> dests(ServerPlayer sp, String island) {
        FieldTerrain t = FieldWorld.terrain();
        FieldPlan plan = t.plan();
        FieldTerrain.Column c = new FieldTerrain.Column();
        List<Dest> out = new ArrayList<>();
        FieldPlan.Island is = plan.island(island);
        // 지금 퀘스트 갈 곳 (이 섬이면)
        mmorpg.fabric.nav.Nav.Target nt = mmorpg.fabric.nav.Nav.target(sp);
        if (nt != null && nt.at() != null && "minecraft:overworld".equals(nt.dim())) {
            FieldPlan.Island ti = t.sample((int) Math.floor(nt.at().x), (int) Math.floor(nt.at().z), c).island;
            if (ti != null && group(ti.id()).equals(island)) {
                String label = mmorpg.fabric.nav.Nav.hud(sp) == null ? "" : mmorpg.fabric.nav.Nav.hud(sp).label();
                Vec3 at = new Vec3(nt.at().x + (nt.kind().equals("npc") ? 2.5 : 0), nt.kind().equals("npc") ? nt.at().y : 0, nt.at().z + (nt.kind().equals("npc") ? 1.5 : 0));
                out.add(new Dest("quest", "§6▶ 지금 퀘스트 §r" + (label.isEmpty() ? "갈 곳" : label), at, true, 0F, "퀘스트 갈 곳"));
            }
        }
        // 마을 (이동 지점 돌)
        for (FieldWaystones.Stone s : FieldWaystones.stones()) {
            FieldPlan.Island si = t.sample(s.pos().getX(), s.pos().getZ(), c).island;
            if (si == null || !group(si.id()).equals(island)) continue;
            String nm = s.name().replaceAll(" \\(.*\\)$", "");
            out.add(new Dest("town", "§e마을 §7· §f" + nm, new Vec3(s.pos().getX() + 0.5, s.pos().getY() - 1, s.pos().getZ() + 2.5), false, 180F, nm));
        }
        // 항구
        for (Blueprint.Mark m : FieldBuild.build(t).marks()) {
            if (!m.id().equals("harbor_" + island)) continue;
            out.add(new Dest("harbor", "§b항구 §7· §f뱃사공 (다른 섬으로)", new Vec3(m.x(), m.y(), m.z()), false, WorldMap.yawOf(m.facing()), "항구"));
        }
        // 작은 마을
        for (FieldPlan.Site s : plan.sites("hamlet")) {
            if (!group(s.island()).equals(island)) continue;
            out.add(new Dest("hamlet", "§a작은 마을 §7· §f" + s.name(), new Vec3(s.x(), 0, s.z() + 8), true, 180F, s.name()));
        }
        // 사냥터 (몬스터마다 · 방위)
        Obj monsters = Rules.get().obj("MONSTERS");
        for (FieldPlan.Site s : plan.sites("zone")) {
            if (!group(s.island()).equals(island)) continue;
            Obj m = s.mob() == null ? null : monsters.objOrNull(s.mob());
            String mn = m == null ? s.mob() : m.strOr("name", s.mob());
            String side = is == null ? "" : " §7(" + compass(s.x() - is.x(), s.z() - is.z()) + ")";
            out.add(new Dest("zone", "§c사냥터 §7· §f" + mn + side, new Vec3(s.x(), 0, s.z()), true, 0F, mn + " 사냥터"));
        }
        // 보스 제단 (싸움터 바깥 — 섬 가운데 쪽으로 반지름 + 8)
        Obj bosses = Rules.get().obj("BOSSES");
        for (FieldPlan.Site s : plan.sites("boss")) {
            if (!group(s.island()).equals(island) || s.boss() == null || s.y() > 0) continue;
            Obj b = bosses.objOrNull(s.boss());
            if (b == null) continue;
            double cx = is == null ? s.x() : is.x();
            double cz = is == null ? s.z() : is.z();
            double len = Math.max(1, Math.hypot(cx - s.x(), cz - s.z()));
            double r = Math.max(24, s.r()) + 8;
            double x = s.x() + (cx - s.x()) / len * r;
            double z = s.z() + (cz - s.z()) / len * r;
            float yaw = (float) Math.toDegrees(Math.atan2(-(s.x() - x), s.z() - z));
            out.add(new Dest("boss", "§d보스 §7· §f" + b.strOr("name", s.boss()), new Vec3(x, 0, z), true, yaw, b.strOr("name", s.boss()) + " 제단"));
        }
        return out;
    }

    /** 방위 (북 · 북동 …) */
    static String compass(double dx, double dz) {
        String[] n = {"동", "남동", "남", "남서", "서", "북서", "북", "북동"};
        int k = (int) Math.floorMod(Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8);
        return n[k];
    }

    /** 그 칸의 땅 위 (청크를 불러옴) */
    static Vec3 ground(ServerLevel level, double x, double z) {
        return ground(level, x, Double.NaN, z);
    }

    /**
     * 그 칸 둘레에서 설 수 있는 땅 (2026-12-24 사용자 "퀘스트 지역으로 tp시 지붕위로 tp 되는 경우가 있음" — 예전엔 맨 위 블록 위라 집 · 성벽 · 탑 지붕에 섰음).
     * ① 높이를 알면 (NPC 발) 그 높이 둘레 3칸 (집 안이어도 NPC 곁) ② 꼭대기가 지형 땅 (FieldTerrain — 집을 짓기 전 땅) 에 가까운 칸 — 지붕 · 나무 · 물이면 둘레로 12칸까지
     * ③ 못 찾으면 예전대로 맨 위.
     */
    static Vec3 ground(ServerLevel level, double x, double hintY, double z) {
        BlockPos p = BlockPos.containing(x, 0, z);
        level.getChunk(p);
        if (!Double.isNaN(hintY)) {
            BlockPos at = standNear(level, BlockPos.containing(x, hintY, z), 3);
            if (at != null) return Vec3.atBottomCenterOf(at);
        }
        FieldTerrain t = FieldWorld.isField(level) ? FieldWorld.terrain() : null;
        FieldTerrain.Column c = new FieldTerrain.Column();
        for (int r = 0; r <= 12; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int cx = p.getX() + dx;
                    int cz = p.getZ() + dz;
                    level.getChunk(cx >> 4, cz >> 4);
                    int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
                    if (t != null) {
                        t.sample(cx, cz, c);
                        if (top > c.ground + 4) continue; // 지형보다 4칸 넘게 위 = 지붕 · 성벽 · 탑 · 나무
                    }
                    BlockPos feet = new BlockPos(cx, top, cz);
                    if (standable(level, feet)) return Vec3.atBottomCenterOf(feet);
                }
            }
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
        return new Vec3(p.getX() + 0.5, y, p.getZ() + 0.5);
    }

    /** 그 자리 둘레 (가로 r칸 · 위아래 2칸) 에서 가장 가까운 설 자리 */
    static BlockPos standNear(ServerLevel level, BlockPos c, int r) {
        int[] dys = {0, 1, -1, 2, -2};
        for (int k = 0; k <= r; k++) {
            for (int dy : dys) {
                for (int dx = -k; dx <= k; dx++) {
                    for (int dz = -k; dz <= k; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != k) continue;
                        BlockPos q = c.offset(dx, dy, dz);
                        if (standable(level, q)) return q;
                    }
                }
            }
        }
        return null;
    }

    /** 발밑이 단단하고 (물 · 용암 아님) 발 · 머리 칸이 비었음 */
    static boolean standable(ServerLevel level, BlockPos feet) {
        BlockPos down = feet.below();
        net.minecraft.world.level.block.state.BlockState below = level.getBlockState(down);
        if (below.getCollisionShape(level, down).isEmpty() || !below.getFluidState().isEmpty()) return false;
        for (int k = 0; k < 2; k++) {
            BlockPos q = feet.above(k);
            net.minecraft.world.level.block.state.BlockState st = level.getBlockState(q);
            if (!st.getCollisionShape(level, q).isEmpty() || !st.getFluidState().isEmpty()) return false;
        }
        return true;
    }
}
