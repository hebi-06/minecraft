package mmorpg.fabric.leisure;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.InteractionElement;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.VirtualElement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.core.Leisure;
import mmorpg.core.field.FieldHarbor;
import mmorpg.core.field.FieldPlan;
import mmorpg.core.field.FieldTerrain;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.field.FieldWorld;
import mmorpg.fabric.field.IslandTravel;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vanilla.VanillaFishHud;
import mmorpg.fabric.vfx.Vfx;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * 2026-12-27 채집 (사용자 "낚시랑 채집 컨텐츠 만들고 싶음" · 카드 "셋 다 한 번에"): 섬마다 채집 지점 (Leisure.nodesPerIsland — 섬 맵에서 정해진 자리: 길 · 자리 ·
 * 사냥터 · 보스 제단 · 항구 둘레 빼고, 조개는 바닷가) — 그 섬 채집물 넷 가운데 하나 (등급 무게). 지점 = 반짝이는 도트 2D 그림 (tools/leisure_icons.py 의 node_&lt;id&gt; ·
 * 카메라를 보며 섬 · 둘레에 빛 알갱이) · 빛나는 변종 (등급 색 테두리 · 더 많이 · 다시 자랄 때마다 굴림). 우클릭을 누르고 있으면 캠 (진행 막대 — 화면 가운데 · 손을 떼거나
 * 멀어지면 멈춤) → 가방으로 날아 듦 · 도감 · 숙련. 캔 지점은 그 사람에게만 사라졌다가 다시 자람 (사람마다 — 다른 사람과 다투지 않음). 밤에만 · 낮에만 나는 것 (곤충 ·
 * 해바라기 씨) 은 그때만 보임.
 */
public final class Gathering {
    private Gathering() {}

    /** 지점 하나 (자리 x · z · 섬 묶음 · 채집물 · 바닷가) — y 는 보일 때 땅 높이로 */
    static final class Spot {
        final int index;
        final String region;
        final int x, z;
        final boolean shore;
        Leisure.Gather item;
        int y = Integer.MIN_VALUE;
        boolean bad;
        boolean glow;
        Node node;

        Spot(int index, String region, int x, int z, boolean shore) {
            this.index = index;
            this.region = region;
            this.x = x;
            this.z = z;
            this.shore = shore;
        }

        Vec3 feet() {
            return new Vec3(x + 0.5, y, z + 0.5);
        }
    }

    static final List<Spot> SPOTS = new ArrayList<>();
    /** 사람 → 지점 → 다시 자라는 틱 */
    static final Map<UUID, Map<Integer, Long>> DEPLETED = new ConcurrentHashMap<>();
    /** 캐는 중 (사람 → 하는 것) */
    static final Map<UUID, Work> WORK = new ConcurrentHashMap<>();
    static final double SHOW = 44, HIDE = 60;
    static final int RELEASE = 9;
    public static java.util.function.DoubleSupplier rand = Math::random;
    /** 시험: 캔 수 */
    public static int gathered;

    static final class Work {
        Spot spot;
        long start;
        long last;
        int need;
    }

    static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(Gathering::plan);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            for (Spot s : SPOTS) if (s.node != null) s.node.destroy();
            SPOTS.clear();
            DEPLETED.clear();
            WORK.clear();
        });
        ServerTickEvents.END_SERVER_TICK.register(Gathering::tick);
        mmorpg.fabric.RpgLeave.register((handler, server) -> WORK.remove(handler.player.getUUID()));
    }

    // ------------------------------------------------------------ 자리 정하기 (서버를 켤 때 한 번 — 섬 맵에서, 같은 답)

    static void plan(MinecraftServer server) {
        SPOTS.clear();
        ServerLevel level = server.overworld();
        if (!FieldWorld.isField(level)) return;
        long t0 = System.nanoTime();
        try {
            FieldTerrain t = FieldWorld.terrain();
            FieldPlan plan = t.plan();
            List<double[]> keep = new ArrayList<>();
            for (FieldPlan.Site s : plan.sites) keep.add(new double[] {s.x(), s.z(), Math.max(10, s.r() + 8)});
            for (FieldHarbor.Harbor h : FieldHarbor.harbors(t)) keep.add(new double[] {h.x(), h.z(), 26});
            Map<String, Double> groupArea = new HashMap<>();
            for (FieldPlan.Island is : plan.islands) groupArea.merge(IslandTravel.groupOf(is.id()), is.radius() * is.radius(), Double::sum);
            FieldTerrain.Column col = new FieldTerrain.Column();
            for (FieldPlan.Island is : plan.islands) {
                String region = IslandTravel.groupOf(is.id());
                if (Leisure.region(region) == null) continue;
                double share = is.radius() * is.radius() / groupArea.getOrDefault(region, is.radius() * is.radius());
                int want = (int) Math.round(Leisure.nodesPerIsland() * share);
                if (want <= 0) continue;
                Random rnd = new Random(is.id().hashCode() * 31L + 1227);
                List<Spot> mine = new ArrayList<>();
                double reach = is.radius() * 1.5;
                for (int a = 0; a < 9000 && mine.size() < want; a++) {
                    double ang = rnd.nextDouble() * Math.PI * 2, r = Math.sqrt(rnd.nextDouble()) * reach;
                    int x = (int) Math.floor(is.x() + Math.cos(ang) * r), z = (int) Math.floor(is.z() + Math.sin(ang) * r);
                    t.sample(x, z, col);
                    if (col.island == null || !col.island.id().equals(is.id()) || !col.land()) continue;
                    if ((col.flags & (FieldTerrain.ROAD | FieldTerrain.PLOT | FieldTerrain.LANDING | FieldTerrain.ROAD_EDGE)) != 0) continue;
                    if (col.hasWater() && col.water >= col.ground) continue;
                    if (col.terrace == 1 || col.terrace == 2) continue;
                    boolean blocked = false;
                    for (double[] k : keep) {
                        if (Math.hypot(k[0] - x, k[1] - z) < k[2]) {
                            blocked = true;
                            break;
                        }
                    }
                    if (blocked) continue;
                    for (Spot o : mine) {
                        if (Math.hypot(o.x - x, o.z - z) < 14) {
                            blocked = true;
                            break;
                        }
                    }
                    if (blocked) continue;
                    mine.add(new Spot(SPOTS.size() + mine.size(), region, x, z, col.coast < 7));
                }
                for (Spot s : mine) s.item = pick(region, s.shore, rnd);
                SPOTS.addAll(mine);
            }
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[leisure] gather spots", e);
        }
        Mmorpg.LOG.info("[leisure] {} gather spots in {} ms", SPOTS.size(), (System.nanoTime() - t0) / 1_000_000);
    }

    /** 지점의 채집물: 바닷가면 조개 (그 섬에 있으면), 아니면 조개 말고 (등급 무게) */
    static Leisure.Gather pick(String region, boolean shore, Random rnd) {
        List<Leisure.Gather> mine = new ArrayList<>();
        for (Leisure.Gather g : Leisure.gather()) {
            if (!g.region().equals(region)) continue;
            boolean shell = g.kind().equals("shell");
            if (shore ? shell : !shell) mine.add(g);
        }
        if (mine.isEmpty()) for (Leisure.Gather g : Leisure.gather()) if (g.region().equals(region)) mine.add(g);
        if (mine.isEmpty()) return null;
        double total = 0;
        for (Leisure.Gather g : mine) total += weight(g);
        double at = rnd.nextDouble() * total;
        for (Leisure.Gather g : mine) {
            at -= weight(g);
            if (at < 0) return g;
        }
        return mine.get(mine.size() - 1);
    }

    static double weight(Leisure.Gather g) {
        return switch (g.grade()) {
            case "rare" -> 22;
            case "noble" -> 8;
            default -> 70;
        };
    }

    /** 시험 · 사진: 지점 수 · 섬마다 */
    public static Map<String, Integer> census() {
        Map<String, Integer> out = new java.util.TreeMap<>();
        for (Spot s : SPOTS) out.merge(s.region, 1, Integer::sum);
        return out;
    }

    // ------------------------------------------------------------ 보이기

    static boolean timeFits(Leisure.Gather g, ServerLevel level) {
        if (g == null) return false;
        return switch (g.time()) {
            case "night" -> Fishing.night(level);
            case "day" -> !Fishing.night(level);
            default -> true;
        };
    }

    static boolean depleted(ServerPlayer p, Spot s) {
        Map<Integer, Long> m = DEPLETED.get(p.getUUID());
        Long until = m == null ? null : m.get(s.index);
        return until != null && Tasks.now() < until;
    }

    static boolean visibleTo(ServerPlayer p, Spot s, ServerLevel level) {
        return s.item != null && !s.bad && !depleted(p, s) && timeFits(s.item, level) && !p.isSpectator();
    }

    private static void tick(MinecraftServer server) {
        long now = Tasks.now();
        if (now % 20 == 7 && !SPOTS.isEmpty()) {
            ServerLevel level = server.overworld();
            List<ServerPlayer> players = level.players();
            for (Spot s : SPOTS) {
                if (s.bad || s.item == null) continue;
                double near = Double.MAX_VALUE;
                for (ServerPlayer p : players) near = Math.min(near, Math.hypot(p.getX() - s.x, p.getZ() - s.z));
                if (s.node != null && (near > HIDE || s.node.getAttachment() == null)) {
                    s.node.destroy();
                    s.node = null;
                }
                if (s.node == null && near <= SHOW && level.isLoaded(new BlockPos(s.x, 64, s.z))) attach(level, s);
                if (s.node != null) s.node.refresh(level, players);
            }
        }
        if (!WORK.isEmpty()) workTick(server);
    }

    static void attach(ServerLevel level, Spot s) {
        if (s.y == Integer.MIN_VALUE) {
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, s.x, s.z);
            BlockPos below = new BlockPos(s.x, y - 1, s.z);
            if (!level.getFluidState(below).isEmpty() || !level.getFluidState(below.above()).isEmpty()) {
                s.bad = true;
                return;
            }
            s.y = y;
            s.glow = rand.getAsDouble() * 100 < Leisure.glowChance(1);
        }
        s.node = new Node(s);
        ChunkAttachment.ofTicking(s.node, level, s.feet());
    }

    /** 지점의 모습 (반짝이는 그림 · 누르는 상자) */
    static final class Node extends ElementHolder {
        final Spot spot;
        final ItemDisplayElement model;
        final InteractionElement hit;

        Node(Spot spot) {
            this.spot = spot;
            ItemStack st = new ItemStack(Items.PAPER);
            st.set(DataComponents.ITEM_MODEL, Mmorpg.rpg("leisure/node_" + spot.item.id()));
            model = new ItemDisplayElement(st);
            model.setItemDisplayContext(ItemDisplayContext.NONE);
            model.setBillboardMode(Display.BillboardConstraints.VERTICAL);
            model.setTranslation(new Vector3f(0, 0.7F, 0));
            model.setScale(new Vector3f(1.4F, 1.4F, 1.4F));
            model.setViewRange(0.8F);
            model.setShadowRadius(0.35F);
            model.setShadowStrength(0.5F);
            if (spot.glow) {
                model.setGlowing(true);
                model.setGlowColorOverride(Leisure.gradeColor(boosted(spot.item.grade())));
                model.setBrightness(new net.minecraft.util.Brightness(15, 15));
            }
            addElement(model);
            hit = new InteractionElement(new Press(this));
            hit.setSize(1.1F, 1.3F);
            addElement(hit);
        }

        @Override
        public boolean startWatching(ServerGamePacketListenerImpl c) {
            if (c.player.level() instanceof ServerLevel level && !visibleTo(c.player, spot, level)) return false;
            return super.startWatching(c);
        }

        /** 보는 사람 맞추기 (캔 사람 · 때가 아님 → 거둠, 다시 자람 → 보임) · 빛 알갱이 */
        void refresh(ServerLevel level, List<ServerPlayer> players) {
            for (ServerPlayer p : players) {
                double d = Math.hypot(p.getX() - spot.x, p.getZ() - spot.z);
                boolean watching = getWatchingPlayers().contains(p.connection);
                boolean should = d <= HIDE && visibleTo(p, spot, level);
                if (watching && !should) stopWatching(p.connection);
                else if (!watching && should && d <= SHOW) startWatching(p.connection);
            }
        }

        @Override
        protected void onTick() {
            if (!(getAttachment() != null && getAttachment().getWorld() instanceof ServerLevel level)) return;
            long t = Tasks.now();
            int every = spot.glow ? 6 : 14;
            if ((t + spot.index) % every != 0) return;
            Vec3 c = spot.feet().add(0, 0.7, 0);
            ParticleOptions glint = spot.glow ? ParticleTypes.END_ROD : ParticleTypes.WAX_ON;
            for (ServerGamePacketListenerImpl w : getWatchingPlayers()) {
                level.sendParticles(w.player, glint, false, false, c.x, c.y + 0.35, c.z, spot.glow ? 2 : 1, 0.35, 0.4, 0.35, 0.01);
                if (spot.item.kind().equals("bug")) level.sendParticles(w.player, ParticleTypes.GLOW, false, false, c.x, c.y, c.z, 2, 0.6, 0.5, 0.6, 0.01);
            }
        }
    }

    /** 빛나는 변종은 한 등급 위 색 */
    static String boosted(String grade) {
        return switch (grade) {
            case "common" -> "rare";
            case "rare" -> "noble";
            case "noble" -> "hero";
            default -> "transcend";
        };
    }

    static final class Press implements VirtualElement.InteractionHandler {
        final Node node;

        Press(Node node) {
            this.node = node;
        }

        @Override
        public void interact(ServerPlayer player, InteractionHand hand, Vec3 pos, boolean sneaking) {
            if (hand == InteractionHand.MAIN_HAND) press(player, node.spot);
        }

        @Override
        public void attack(ServerPlayer player) {
            press(player, node.spot);
        }
    }

    // ------------------------------------------------------------ 캐기

    static void press(ServerPlayer sp, Spot s) {
        if (!(sp.level() instanceof ServerLevel level) || !visibleTo(sp, s, level)) return;
        if (Fishing.reeling(sp)) return;
        // 2026-12-27 처음 누름: 채집 튜토리얼 연출 먼저 (끝나면 다시 누르면 됨)
        if (!WORK.containsKey(sp.getUUID()) && LeisureTutorial.firstGather(sp, null)) return;
        long now = Tasks.now();
        Work w = WORK.get(sp.getUUID());
        if (w != null && w.spot == s) {
            w.last = now;
            return;
        }
        w = new Work();
        w.spot = s;
        w.start = now;
        w.last = now;
        w.need = Leisure.gatherTicks(s.item.grade(), LeisureData.of(sp).gatherLevel());
        WORK.put(sp.getUUID(), w);
        SkillFx.playFor(sp, sound(s.item.kind()), 1.1, 0.6);
    }

    static String sound(String kind) {
        return switch (kind) {
            case "ore" -> "block.stone.hit";
            case "crystal" -> "block.amethyst_block.hit";
            case "shell" -> "block.sand.hit";
            case "bug" -> "entity.bee.pollinate";
            case "mushroom" -> "block.fungus.hit";
            case "flower" -> "block.azalea_leaves.hit";
            default -> "block.grass.hit";
        };
    }

    private static void workTick(MinecraftServer server) {
        long now = Tasks.now();
        for (Map.Entry<UUID, Work> e : new ArrayList<>(WORK.entrySet())) {
            ServerPlayer sp = server.getPlayerList().getPlayer(e.getKey());
            Work w = e.getValue();
            if (sp == null || sp.isRemoved() || !sp.isAlive()) {
                WORK.remove(e.getKey());
                continue;
            }
            Spot s = w.spot;
            boolean far = sp.position().distanceTo(s.feet()) > 4.5;
            if (far || now - w.last > RELEASE || !(sp.level() instanceof ServerLevel level) || !visibleTo(sp, s, level)) {
                WORK.remove(e.getKey());
                if (now - w.start > 8) Notify.notify(sp, "§7채집을 멈췄다 §8(우클릭을 누르고 있어야 캠)", 30);
                continue;
            }
            int done = (int) (now - w.start);
            Vec3 c = s.feet().add(0, 0.6, 0);
            if (done % 5 == 0) {
                level.sendParticles(new DustParticleOptions(rgbOf(s.item), 0.8F), c.x, c.y, c.z, 3, 0.3, 0.3, 0.3, 0.02);
                if (done % 10 == 0) SkillFx.play(level, sound(s.item.kind()), c, 1.0 + done * 0.01, 0.5);
            }
            if (done >= w.need) {
                WORK.remove(e.getKey());
                complete(sp, level, s);
            }
        }
    }

    static int rgbOf(Leisure.Gather g) {
        try {
            return Integer.parseInt(g.colors().get(0), 16);
        } catch (RuntimeException e) {
            return 0xFFFFFF;
        }
    }

    static void complete(ServerPlayer sp, ServerLevel level, Spot s) {
        LeisureData d = LeisureData.of(sp);
        int lv0 = d.gatherLevel();
        int n = 1;
        if (s.glow) n = Leisure.glowYield();
        if (rand.getAsDouble() * 100 < Leisure.gatherDouble(lv0)) n++;
        Leisure.Gather g = s.item;
        boolean fresh = d.record(g.id(), n, 0);
        d.gatherXp += (long) Leisure.gatherXp(g.grade()) * (s.glow ? 2 : 1);
        d.gatherCount += n;
        d.save(sp);
        gathered++;
        mmorpg.fabric.ui.Inv.give(sp, LeisureItems.stack(g.id(), n));
        DEPLETED.computeIfAbsent(sp.getUUID(), k -> new ConcurrentHashMap<>()).put(s.index, Tasks.now() + Leisure.gatherRespawn());
        if (s.node != null) s.node.stopWatching(sp.connection);
        // 다시 자랄 때 빛나는 변종 다시 굴림 (모두에게 같은 지점 — 빛남은 다음에 보일 때)
        s.glow = rand.getAsDouble() * 100 < Leisure.glowChance(d.gatherLevel());
        if (s.node != null) {
            s.node.destroy();
            s.node = null;
        }
        Vec3 c = s.feet().add(0, 0.7, 0);
        level.sendParticles(ParticleTypes.WAX_ON, c.x, c.y, c.z, 10, 0.35, 0.35, 0.35, 0.2);
        level.sendParticles(new DustParticleOptions(rgbOf(g), 1.0F), c.x, c.y, c.z, 8, 0.4, 0.3, 0.4, 0.05);
        fly(sp, level, c, g.id());
        SkillFx.playFor(sp, fresh ? "entity.player.levelup" : "entity.item.pickup", fresh ? 1.6 : 1.2, 0.6);
        Notify.notify(sp, "§a+" + n + " " + Leisure.gradeCode(g.grade()) + g.name() + (fresh ? " §e✦ 새 도감!" : "") + (n > 1 && s.glow ? " §6(빛나는 지점)" : ""), 50);
        int lv1 = d.gatherLevel();
        if (lv1 > lv0) LeisureDex.levelUp(sp, "채집", lv1);
        LeisureDex.afterRecord(sp, g.id(), fresh);
    }

    /** 캔 것이 가방으로 날아 듦 (작게 · 8틱) */
    static void fly(ServerPlayer sp, ServerLevel level, Vec3 from, String id) {
        Vfx.Fx fx = Vfx.at(level, from, 12);
        Vfx.Prop p = fx.prop("rpg:leisure/" + id, from, q -> q.bright());
        p.size(0.6, 0);
        fx.each(0, 8, 2, age -> {
            double u = Math.min(1, (age + 2) / 8.0);
            Vec3 chest = sp.position().add(0, 1.0, 0);
            Vec3 at = from.lerp(chest, u).add(0, 0.8 * 4 * u * (1 - u), 0);
            p.to(at, null, 0.6 - 0.45 * u, 2);
        });
    }

    // ------------------------------------------------------------ 화면 (VanillaFishHud)

    static VanillaFishHud.Frame frame(ServerPlayer sp) {
        Work w = WORK.get(sp.getUUID());
        if (w == null) return null;
        long done = Tasks.now() - w.start;
        int prog = (int) Math.round(Math.min(1.0, done / (double) Math.max(1, w.need)) * (VanillaFishHud.GBAR_W - 4));
        Leisure.Gather g = w.spot.item;
        int col = Leisure.gradeColor(w.spot.glow ? boosted(g.grade()) : g.grade());
        return new VanillaFishHud.Frame(VanillaFishHud.Mode.GATHER, g.name() + " 채집 중", col, 0, 0, false, 0, 0, -1, prog, col, done < 30 ? "우클릭을 누르고 있으세요" : "", 0xB8C0D8,
                false);
    }

    // ------------------------------------------------------------ 시험 · 사진

    /** 이 사람에게 가장 가까운 지점 (없으면 null) — {x, y, z, index} */
    public static int[] nearest(ServerPlayer sp) {
        Spot best = null;
        double bd = Double.MAX_VALUE;
        for (Spot s : SPOTS) {
            if (s.bad || s.item == null) continue;
            double d = Math.hypot(sp.getX() - s.x, sp.getZ() - s.z);
            if (d < bd) {
                bd = d;
                best = s;
            }
        }
        return best == null ? null : new int[] {best.x, best.y, best.z, best.index};
    }

    /** 2026-12-28 튜토리얼 「채집」 길 안내: 이 사람에게 지금 보이는 (안 캔 · 때가 맞는) 가장 가까운 지점 (없으면 null) */
    public static Vec3 nearestFor(ServerPlayer sp) {
        if (!(sp.level() instanceof ServerLevel level) || level != level.getServer().overworld()) return null;
        Spot best = null;
        double bd = Double.MAX_VALUE;
        for (Spot s : SPOTS) {
            if (!visibleTo(sp, s, level)) continue;
            double d = Math.hypot(sp.getX() - s.x, sp.getZ() - s.z);
            if (d < bd) {
                bd = d;
                best = s;
            }
        }
        return best == null ? null : new Vec3(best.x + 0.5, best.y, best.z + 0.5);
    }

    /** 시험 · 사진: 이 자리에 지점 하나 (채집물 id) — 지점 번호 */
    public static int testSpot(ServerLevel level, BlockPos at, String gatherId, boolean glow) {
        Leisure.Gather g = Leisure.gatherById(gatherId);
        Spot s = new Spot(SPOTS.size(), g == null ? "midgard" : g.region(), at.getX(), at.getZ(), false);
        s.item = g;
        s.y = at.getY();
        s.glow = glow;
        SPOTS.add(s);
        attach(level, s);
        return s.index;
    }

    /** 시험: 지점 누름 (손을 누르고 있는 것처럼 — 부르는 쪽이 틱마다) */
    public static void testPress(ServerPlayer sp, int index) {
        if (index >= 0 && index < SPOTS.size()) press(sp, SPOTS.get(index));
    }

    /** 시험: 그 사람에게 지점이 보이는지 (캔 뒤 사라짐) */
    public static boolean testVisible(ServerPlayer sp, int index) {
        if (index < 0 || index >= SPOTS.size() || !(sp.level() instanceof ServerLevel level)) return false;
        return visibleTo(sp, SPOTS.get(index), level);
    }

    /** 시험: 캐는 중인지 */
    public static boolean working(ServerPlayer sp) {
        return WORK.containsKey(sp.getUUID());
    }

    static Component unused() {
        return Component.empty();
    }
}
