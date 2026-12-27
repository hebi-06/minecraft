package mmorpg.fabric.field;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.core.field.Blueprint;
import mmorpg.core.field.FieldPlan;
import mmorpg.core.field.FieldTerrain;
import mmorpg.fabric.CombatPowers;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Props;
import mmorpg.fabric.quest.Quests;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.ui.MenuForm;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-21 세계 지도 (사용자 "이동시스템을 지도에서 해당 섬을 누르면 이동되게 할건데 섬 열리는걸 최소 레벨 + 전투력이 되어야 열리게 하고
 * 최소 조건이 안되면 지도에서 검은색 실루엣만 보이게 할거임").
 *
 * <p>섬마다 열리는 조건: 레벨 · 전투력 (지금까지 가장 높았던 전투력 — rpg:cp_best, 무기를 바꿔 들어도 내려가지 않음). 한 번 열리면 늘 열림
 * (rpg:map_open). 섬의 이동 지점 돌에 가 본 적이 있어도 열린 것 (예전 레벨로 열린 돌 · 이야기 배로 간 곳). 이동은 그 섬의 이동 지점 돌 앞으로
 * ({@link FieldWaystones#travel}) — 1초 모음 (맞으면 멈춤) 뒤. 보스 싸움 · 연출 중 · 필드 밖 (헬 영역 등) 에서는 못 감.
 *
 * <p>창: 모드 없는 클라이언트 = 그림 지도 (VanillaWorldMap — 메뉴 빠른 단추 · 이동 지점 돌), 모드 클라이언트 = 목록 창 (MenuForm).
 */
public final class WorldMap {
    private WorldMap() {}

    /** 섬: 번호 (field.json islands) · 지도 이름 · 이동 지점 돌 (앞이 기본 — 우클릭은 둘째) · 열리는 레벨 · 전투력 */
    public record Island(String id, String name, List<String> stones, int level, long cp) {}

    /** 이야기 차례 (전투력 = 그 레벨 기본 무기 · 스탯을 모두 한 곳에 둔 값의 약 65% — /tmp/cpcalc CpTable) */
    public static final List<Island> ISLANDS = List.of(
            new Island("midgard", "한마당", List.of("waystone_midgard"), 0, 0),
            new Island("harvest", "농장 섬", List.of("waystone_farm"), 3, 700),
            new Island("sands", "사막 섬", List.of("waystone_desert"), 10, 1300),
            new Island("thunder", "번개 나라", List.of("waystone_thunder"), 20, 2200),
            new Island("tides", "바다 섬", List.of("waystone_sea"), 22, 2300),
            new Island("snowcrown", "눈꽃성", List.of("waystone_snow"), 30, 3100),
            new Island("frost", "북쪽 섬", List.of("waystone_north"), 30, 3100),
            new Island("shieldwall", "불 나라", List.of("waystone_shield", "waystone_fire"), 40, 4200),
            new Island("muspel", "무스펠", List.of("waystone_muspel"), 48, 4800),
            new Island("cape", "균열 곶", List.of("waystone_void"), 48, 4800),
            new Island("rift", "공허 섬", List.of("waystone_rift"), 54, 5200),
            new Island("sage", "바위 나라", List.of("waystone_sage"), 55, 5300));

    /** 시험 · 사진 (모드 없는 클라이언트 시험 — VanillaProbe): 모든 사람의 레벨 · 전투력을 이 값으로 봄 (null = 진짜) */
    public static volatile int[] preview;

    static final String OPEN = "rpg:map_open";
    static final String BEST = "rpg:cp_best";
    /** 묶음 섬 (지도에서 큰 섬과 함께 — 뱀의 섬 · 갈매기 바위 · 물개 바위는 바다 섬) */
    static final Map<String, String> PART_OF = Map.of("serpent", "tides", "gull", "tides", "seal", "tides");

    public static Island island(String id) {
        if (id == null) return null;
        String main = PART_OF.getOrDefault(id, id);
        for (Island i : ISLANDS) if (i.id().equals(main)) return i;
        return null;
    }

    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(WorldMap::tick);
        mmorpg.fabric.RpgNet.onStatAction("map", WorldMap::open);
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d, access, env) -> {
            for (String name : List.of("map", "지도")) {
                d.register(net.minecraft.commands.Commands.literal(name).executes(c -> {
                    open(c.getSource().getPlayerOrException());
                    return 1;
                }));
            }
        });
    }

    // ------------------------------------------------------------ 열림

    /** 지금까지 가장 높았던 전투력 (지금 값으로 올림) */
    public static long bestCp(ServerPlayer sp) {
        int[] pv = preview;
        if (pv != null) return pv[1];
        long best = 0;
        try {
            String raw = Props.get(sp, BEST);
            if (raw != null) best = Long.parseLong(raw.trim());
        } catch (NumberFormatException ignored) {
        }
        long now = 0;
        try {
            now = CombatPowers.of(sp).cp();
        } catch (RuntimeException ignored) {
        }
        if (now > best) {
            best = now;
            Props.set(sp, BEST, String.valueOf(best));
        }
        return best;
    }

    static List<String> opened(ServerPlayer sp) {
        List<String> out = new ArrayList<>();
        String raw = Props.get(sp, OPEN);
        if (raw != null) for (String s : raw.split(",")) if (!s.isBlank()) out.add(s.trim());
        return out;
    }

    /** 2026-12-24 섬에 드는 전투력 = 적은 값 × 그 섬 레벨의 계수 (core LevelScale — 전투력의 공격 · 체력이 레벨 계수만큼 커짐) */
    public static long needCp(Island i) {
        return Math.round(i.cp() * mmorpg.core.LevelScale.of(i.level()));
    }

    /** 조건을 채웠는지 (레벨 · 가장 높았던 전투력) */
    public static boolean meets(ServerPlayer sp, Island i, long best) {
        return i.level() <= 0 || level(sp) >= i.level() && best >= needCp(i);
    }

    /** 섬 열림에 쓰는 레벨 (지금까지 가장 높았던 레벨 — 퀘스트와 같음) */
    static int level(ServerPlayer sp) {
        int[] pv = preview;
        return pv != null ? pv[0] : (int) Quests.questLevel(sp);
    }

    /** 이 섬의 이동 지점 돌에 가 본 적이 있는지 (예전 레벨로 열린 돌 · 걸어서 · 이야기 배로 간 곳) */
    static boolean visited(ServerPlayer sp, Island i) {
        List<String> known = FieldWaystones.known(sp);
        for (String s : i.stones()) if (known.contains(s)) return true;
        return false;
    }

    /** 이 섬이 열렸는지 (늘 열린 한마당 · 기록 · 가 본 돌) */
    public static boolean unlocked(ServerPlayer sp, Island i) {
        if (i == null) return false;
        return i.level() <= 0 || opened(sp).contains(i.id()) || visited(sp, i);
    }

    /** 조건을 채운 섬을 연다 (알림 — 여럿이면 한 줄로). 조건으로 새로 열린 섬 수 (가 본 섬은 조용히 기록만) */
    public static int check(ServerPlayer sp) {
        long best = bestCp(sp);
        List<String> open = opened(sp);
        List<String> fresh = new ArrayList<>();
        boolean changed = false;
        for (Island i : ISLANDS) {
            if (i.level() <= 0 || open.contains(i.id())) continue;
            if (visited(sp, i)) {
                open.add(i.id());
                changed = true;
                continue;
            }
            if (!meets(sp, i, best)) continue;
            open.add(i.id());
            changed = true;
            fresh.add(i.name());
        }
        if (changed) Props.set(sp, OPEN, String.join(",", open));
        if (!fresh.isEmpty()) {
            Notify.notify(sp, "§b[지도] §f새 섬이 열렸습니다: §e" + String.join("§7 · §e", fresh) + " §7(Shift + F → 지도 · 이동 지점 돌)", 140);
            SkillFx.playFor(sp, "random.levelup", 1.2, 0.6);
        }
        return fresh.size();
    }

    /** 시험 · 운영: 열림 기록을 지움 */
    public static void reset(ServerPlayer sp) {
        Props.set(sp, OPEN, null);
        Props.set(sp, BEST, null);
    }

    /** 잠긴 섬의 조건 줄 (색: 채운 것 초록 · 모자란 것 빨강) */
    public static List<String> conditionLines(ServerPlayer sp, Island i) {
        long best = bestCp(sp);
        int lv = level(sp);
        List<String> out = new ArrayList<>();
        out.add((lv >= i.level() ? "§a" : "§c") + "레벨 " + i.level() + " §8(지금 " + lv + ")");
        out.add((best >= needCp(i) ? "§a" : "§c") + "전투력 " + String.format(java.util.Locale.ROOT, "%,d", needCp(i))
                + " §8(최고 " + String.format(java.util.Locale.ROOT, "%,d", best) + ")");
        return out;
    }

    // ------------------------------------------------------------ 지금 자리

    /** 이 사람이 있는 섬 (필드 밖 · 바다면 null) */
    public static Island here(ServerPlayer sp) {
        if (!(sp.level() instanceof ServerLevel level) || !FieldWorld.isField(level) || level != level.getServer().overworld()) return null;
        FieldTerrain t = FieldWorld.terrain();
        FieldTerrain.Column c = new FieldTerrain.Column();
        t.sample((int) Math.floor(sp.getX()), (int) Math.floor(sp.getZ()), c);
        FieldPlan.Island is = c.island;
        return is == null ? null : island(is.id());
    }

    // ------------------------------------------------------------ 이동

    /** 못 가는 까닭 (갈 수 있으면 null) */
    public static String blocked(ServerPlayer sp) {
        if (!(sp.level() instanceof ServerLevel level) || !FieldWorld.isField(level) || level != level.getServer().overworld()) {
            return "여기서는 지도로 이동할 수 없습니다";
        }
        if (mmorpg.fabric.boss.Bosses.fightOf(sp.getUUID()) != null) return "보스와 싸우는 중에는 이동할 수 없습니다";
        if (mmorpg.fabric.vanilla.Cutscene.watching(sp)) return "연출 중에는 이동할 수 없습니다";
        if (CASTING.containsKey(sp.getUUID())) return "이미 이동하는 중입니다";
        return null;
    }

    /** 모으는 중 (갈 자리 · 바라볼 쪽 · 그곳 이름 · 큰 글자 · 모으기 시작 자리 · 틱) */
    private record Cast(Vec3 dest, float yaw, String place, String title, Vec3 at, int start) {}

    private static final Map<UUID, Cast> CASTING = new ConcurrentHashMap<>();
    static final int CAST_TICKS = 20;

    /** 섬으로 이동 (second = 둘째 돌 — 불 나라의 족장 마을). 시작했으면 true */
    public static boolean travel(ServerPlayer sp, Island i, boolean second) {
        if (i == null) return false;
        if (!unlocked(sp, i)) {
            Notify.notify(sp, "§b[지도] §7아직 열리지 않은 섬입니다 §8— " + String.join(" §8· ", conditionLines(sp, i)), 100);
            SkillFx.playFor(sp, "note.bass", 0.6, 0.5);
            return false;
        }
        String why = blocked(sp);
        if (why != null) {
            Notify.notify(sp, "§b[지도] §c" + why, 80);
            SkillFx.playFor(sp, "note.bass", 0.6, 0.5);
            return false;
        }
        // 2026-12-22 배로 가면 그 섬의 항구에 내림 (항구가 없는 섬 · 둘째 돌은 이동 지점 돌 앞)
        Blueprint.Mark harbor = second ? null : mark("harbor_" + i.id());
        if (harbor != null) {
            Vec3 dest = new Vec3(harbor.x(), harbor.y(), harbor.z());
            if (dest.distanceToSqr(sp.position()) < 36) {
                Notify.notify(sp, "§b[지도] §7이미 " + i.name() + " 항구에 있습니다", 60);
                return false;
            }
            return cast(sp, dest, yawOf(harbor.facing()), i.name() + " 항구", i.name());
        }
        String id = i.stones().get(second && i.stones().size() > 1 ? 1 : 0);
        FieldWaystones.Stone to = null;
        for (FieldWaystones.Stone s : FieldWaystones.stones()) if (s.id().equals(id)) to = s;
        if (to == null) return false;
        if (to.pos().distSqr(sp.blockPosition()) < 36) {
            Notify.notify(sp, "§b[지도] §7이미 " + to.name() + " §7에 있습니다", 60);
            return false;
        }
        return cast(sp, new Vec3(to.pos().getX() + 0.5, to.pos().getY() - 1, to.pos().getZ() + 2.5), 180F, to.name(), i.name());
    }

    /** 1초 모은 뒤 그 자리로 (섬 안 이동도 — IslandTravel). 시작했으면 true */
    public static boolean cast(ServerPlayer sp, Vec3 dest, float yaw, String place, String title) {
        String why = blocked(sp);
        if (why != null) {
            Notify.notify(sp, "§b[이동] §c" + why, 80);
            SkillFx.playFor(sp, "note.bass", 0.6, 0.5);
            return false;
        }
        CASTING.put(sp.getUUID(), new Cast(dest, yaw, place, title, sp.position(), sp.level().getServer().getTickCount()));
        SkillFx.playFor(sp, "block.beacon.activate", 1.6, 0.6);
        Notify.bar(sp, "§b✦ §f" + place + " §7(으)로 이동하는 중…");
        return true;
    }

    /** 섬 맵 자리표 (없으면 null) */
    static Blueprint.Mark mark(String id) {
        for (Blueprint.Mark m : mmorpg.core.field.FieldBuild.build(FieldWorld.terrain()).marks()) if (m.id().equals(id)) return m;
        return null;
    }

    /** 자리표 방향 → 바라보는 각 (남 0 · 서 90 · 북 180 · 동 −90) */
    static float yawOf(String facing) {
        return switch (facing) {
            case "west" -> 90F;
            case "north" -> 180F;
            case "east" -> -90F;
            default -> 0F;
        };
    }

    private static int clock;

    private static void tick(MinecraftServer server) {
        clock++;
        if (!CASTING.isEmpty()) castTick(server);
        if (clock % 100 != 0) return;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp.isRemoved()) continue;
            check(sp);
        }
    }

    /** 1초 모음: 발밑에서 감아 오르는 빛 → 이동 (움직이거나 맞으면 멈춤) */
    private static void castTick(MinecraftServer server) {
        int now = server.getTickCount();
        for (Map.Entry<UUID, Cast> e : CASTING.entrySet()) {
            ServerPlayer sp = server.getPlayerList().getPlayer(e.getKey());
            Cast c = e.getValue();
            if (sp == null || sp.isRemoved()) {
                CASTING.remove(e.getKey());
                continue;
            }
            if (sp.hurtTime > 0 || sp.position().distanceToSqr(c.at()) > 2.25) {
                CASTING.remove(e.getKey());
                Notify.bar(sp, "§c이동이 멈췄습니다");
                SkillFx.playFor(sp, "note.bass", 0.6, 0.5);
                continue;
            }
            int t = now - c.start();
            ServerLevel level = sp.level();
            Vec3 p = sp.position();
            double k = Math.min(1, t / (double) CAST_TICKS);
            for (int j = 0; j < 3; j++) {
                double a = t * 0.55 + j * Math.PI * 2 / 3;
                double r = 1.1 - 0.5 * k;
                level.sendParticles(ParticleTypes.END_ROD, p.x + Math.cos(a) * r, p.y + 0.1 + k * 2.0, p.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
            }
            if (t % 5 == 0) level.sendParticles(ParticleTypes.REVERSE_PORTAL, p.x, p.y + 0.8, p.z, 8, 0.35, 0.6, 0.35, 0.02);
            if (t < CAST_TICKS) continue;
            CASTING.remove(e.getKey());
            String why = blocked(sp);
            if (why != null) {
                Notify.notify(sp, "§b[지도] §c" + why, 80);
                continue;
            }
            FieldWaystones.travelTo(sp, c.dest(), c.yaw(), c.place());
            mmorpg.fabric.quest.Pathfinder.mark(sp, "travel"); // 2026-12-27 길라잡이 「이동 지점 써보기」
            mmorpg.fabric.Tasks.later(6, () -> {
                if (!sp.isRemoved()) Notify.title(sp, "§f" + c.title(), "§7" + c.place(), 6, 40, 14);
            });
        }
    }

    // ------------------------------------------------------------ 창

    /** 지도 열기: 모드 없는 클라이언트 = 그림 지도, 모드 클라이언트 = 목록 */
    public static void open(ServerPlayer sp) {
        // 2026-12-24 (3) 처음 쓰는 이동 (뱃사공 등): 연출 「이동」 먼저 (quest.TheaterScenes — 끝나면 지도)
        if (mmorpg.fabric.quest.TheaterScenes.firstThen(sp, mmorpg.fabric.quest.TheaterScenes.TRAVEL, () -> open(sp))) return;
        check(sp);
        if (mmorpg.fabric.vanilla.VanillaClients.isVanilla(sp)) {
            mmorpg.fabric.vanilla.VanillaMenu.open(sp, mmorpg.fabric.vanilla.VanillaMenu.Page.MAP);
            return;
        }
        list(sp);
    }

    /** 목록 창 (모드 클라이언트): 이야기 차례 — 열린 섬은 고르면 이동, 잠긴 섬은 조건 */
    public static void list(ServerPlayer sp) {
        Island here = here(sp);
        List<String[]> rows = new ArrayList<>();
        MenuForm form = new MenuForm("§l세계 지도", "§f여기: §e" + (here == null ? "바다 · 필드 밖" : here.name())
                + "\n§7섬을 고르면 그 섬의 이동 지점으로 갑니다. 섬은 레벨 · 전투력이 되면 열립니다.");
        for (Island i : ISLANDS) {
            boolean open = unlocked(sp, i);
            for (int s = 0; s < (open ? i.stones().size() : 1); s++) {
                String stone = FieldWaystones.NAMES.getOrDefault(i.stones().get(s), i.name());
                form.button(open ? "§1" + i.name() + (i.stones().size() > 1 ? " §8· " + stone : "")
                        : "§8??? §7· 레벨 " + i.level() + " · 전투력 " + String.format(java.util.Locale.ROOT, "%,d", needCp(i)));
                rows.add(new String[]{i.id(), String.valueOf(s)});
            }
        }
        form.show(sp, sel -> {
            if (sel < 0 || sel >= rows.size()) return;
            travel(sp, island(rows.get(sel)[0]), "1".equals(rows.get(sel)[1]));
        });
    }
}
