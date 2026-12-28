package mmorpg.fabric.duel;

import mmorpg.core.field.FieldTerrain;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.field.FieldWorld;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 2026-12-24 하늘 결투장 (사용자 피드백 "pvp 장 만들기" · 카드 답 "신청하면 둘이 PvP 장으로 이동"): 결투를 수락하면 두 사람을 바다 위 하늘 (y {@link #Y}) 의
 * 둥근 결투장으로 옮기고, 결투가 끝나면 3초 뒤 원래 자리로 돌려보냄.
 * <ul>
 * <li>결투장 {@link #SLOTS} 곳 (동시에 결투 넷 — 빈 곳이 없으면 그 자리에서 결투). 처음 쓸 때 지음 (블록 — 세계에 남음, 밑에 표식 블록)</li>
 * <li>모양: 흰 대리석 (석영) 바닥 · 금 · 검은 고리 · 붉은 가운데 문장 · 검은 테 · 기둥 여덟 (등불) · 아래로 좁아지는 심층암 받침 · 사슬 등불 ·
 * 보이지 않는 벽과 지붕 (방벽 블록 — 떨어지거나 도약으로 나가지 않게) · 보이지 않는 빛</li>
 * <li>필드 세계 (섬 맵의 오버월드) 에서만 — 시험 세계 · 다른 차원이면 예전처럼 그 자리에서 결투</li>
 * <li>결투 없이 결투장에 남은 사람 (나갔다 들어옴 · 서버를 다시 켬) 은 원래 자리 (없으면 세계 시작 자리) 로</li>
 * </ul>
 */
public final class DuelArena {
    private DuelArena() {}

    /** 결투장 수 · 반지름 · 바닥 높이 · 결투장 사이 */
    static final int SLOTS = 4, R = 15, Y = 228, GAP = 80;
    /** 두 사람이 서는 자리 (가운데에서 ± x) */
    static final int START = 9;
    /** 끝난 뒤 돌려보내기까지 (틱) */
    static final int BACK_DELAY = 60;
    /** 시험 · 운영: 끄면 그 자리에서 결투 */
    public static boolean enabled = true;

    record Back(ResourceKey<Level> dim, Vec3 pos, float yRot, float xRot) {}

    private static final Map<UUID, Back> BACK = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> SLOT_OF = new ConcurrentHashMap<>();
    private static final UUID[][] USE = new UUID[SLOTS][];
    private static BlockPos base;
    private static boolean searched;

    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(DuelArena::tick);
    }

    // ------------------------------------------------------------ 자리

    /** 첫 결투장 가운데 (바다 위 — 섬이 없는 곳, 세계 경계 안). 찾지 못하면 null */
    static synchronized BlockPos base(ServerLevel level) {
        if (searched) return base;
        searched = true;
        int[][] cands = {{6600, 7400}, {-6600, 7400}, {6600, -6000}, {-6600, -6000}, {0, 7600}, {0, -6200}};
        for (int[] c : cands) {
            int dir = c[0] > 0 ? -1 : 1;
            boolean sea = true;
            for (int k = 0; k < SLOTS && sea; k++) {
                int x = c[0] + dir * k * GAP;
                for (int[] o : new int[][] {{0, 0}, {R + 8, 0}, {-R - 8, 0}, {0, R + 8}, {0, -R - 8}}) {
                    try {
                        if (FieldWorld.terrain().sample(x + o[0], c[1] + o[1], new FieldTerrain.Column()).island != null) sea = false;
                    } catch (RuntimeException e) {
                        sea = false;
                    }
                }
            }
            if (sea && level.getWorldBorder().isWithinBounds(new BlockPos(c[0], Y, c[1]))) {
                base = new BlockPos(c[0], Y, c[1]);
                return base;
            }
        }
        return null;
    }

    static BlockPos center(ServerLevel level, int k) {
        BlockPos b = base(level);
        if (b == null) return null;
        int dir = b.getX() > 0 ? -1 : 1;
        return b.offset(dir * k * GAP, 0, 0);
    }

    static boolean usable(ServerPlayer a, ServerPlayer b) {
        return enabled && a.level() instanceof ServerLevel la && la == b.level() && la == la.getServer().overworld() && FieldWorld.isField(la);
    }

    private static synchronized int freeSlot() {
        for (int k = 0; k < SLOTS; k++) if (USE[k] == null) return k;
        return -1;
    }

    // ------------------------------------------------------------ 들어가기 · 나오기

    /** 결투 시작 (DuelSystem.startDuel): 두 사람을 빈 결투장으로 — 옮겼으면 true */
    static boolean enter(ServerPlayer a, ServerPlayer b) {
        if (!usable(a, b)) return false;
        ServerLevel level = (ServerLevel) a.level();
        int k;
        synchronized (DuelArena.class) {
            k = freeSlot();
            if (k < 0) return false;
            USE[k] = new UUID[] {a.getUUID(), b.getUUID()};
        }
        BlockPos c = center(level, k);
        if (c == null) {
            USE[k] = null;
            return false;
        }
        try {
            build(level, c);
        } catch (RuntimeException e) {
            mmorpg.fabric.Mmorpg.LOG.warn("[mmorpg] duel arena build", e);
            USE[k] = null;
            return false;
        }
        int side = -1;
        for (ServerPlayer p : List.of(a, b)) {
            if (!inArena(p)) BACK.put(p.getUUID(), new Back(p.level().dimension(), p.position(), p.getYRot(), p.getXRot()));
            SLOT_OF.put(p.getUUID(), k);
            double x = c.getX() + 0.5 + side * START;
            float yaw = side < 0 ? -90F : 90F;
            p.stopRiding();
            p.teleportTo(level, x, c.getY() + 1, c.getZ() + 0.5, java.util.Set.of(), yaw, 0F, false);
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance = 0;
            Notify.sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.7F, 1.2F);
            level.sendParticles(ParticleTypes.END_ROD, x, c.getY() + 1.2, c.getZ() + 0.5, 30, 0.4, 0.8, 0.4, 0.05);
            Notify.say(p, "§6⚔ 하늘 결투장 §7— 체력 · 재사용 대기 초기화 · 결투가 끝나면 원래 자리 · 결투 전 체력으로 돌아갑니다");
            side = 1;
        }
        return true;
    }

    /**
     * 결투 끝 (DuelSystem.endDuel): 두 사람을 BACK_DELAY 뒤 원래 자리로 (2026-12-29 그때 결투 전 체력 · 재사용 대기로 — DuelPrep.restore), 결투장 비움.
     * 결투장에서 한 결투면 true (아니면 부른 쪽이 바로 되돌림)
     */
    static boolean leave(MinecraftServer s, UUID a, UUID b) {
        Integer k = SLOT_OF.get(a);
        if (k == null) k = SLOT_OF.get(b);
        if (k == null) return false;
        int slot = k;
        Tasks.later(BACK_DELAY, () -> {
            for (UUID id : new UUID[] {a, b}) {
                ServerPlayer p = s == null ? null : s.getPlayerList().getPlayer(id);
                if (p != null && !Duels.inDuel(id)) {
                    sendBack(p);
                    DuelPrep.restore(p);
                }
            }
            synchronized (DuelArena.class) {
                UUID[] use = USE[slot];
                if (use != null && (use[0].equals(a) || use[0].equals(b))) USE[slot] = null;
            }
        });
        return true;
    }

    /** 원래 자리로 (없으면 세계 시작 자리) */
    static void sendBack(ServerPlayer p) {
        SLOT_OF.remove(p.getUUID());
        if (!inArena(p)) {
            BACK.remove(p.getUUID());
            return;
        }
        Back back = BACK.remove(p.getUUID());
        MinecraftServer s = p.level().getServer();
        ServerLevel to = back == null ? s.overworld() : s.getLevel(back.dim());
        if (to == null) to = s.overworld();
        Vec3 at;
        float yRot = p.getYRot(), xRot = p.getXRot();
        if (back != null) {
            at = back.pos();
            yRot = back.yRot();
            xRot = back.xRot();
        } else {
            BlockPos sp = to.getRespawnData().pos();
            at = Vec3.atBottomCenterOf(sp);
        }
        p.teleportTo(to, at.x, at.y, at.z, java.util.Set.of(), yRot, xRot, false);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        Notify.sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.6F, 1.0F);
    }

    /** 결투장 하늘 (어느 결투장이든 — 바닥 위 · 테 안) 에 있는지 */
    public static boolean inArena(ServerPlayer p) {
        if (!(p.level() instanceof ServerLevel level) || base == null || level != level.getServer().overworld()) return false;
        if (p.getY() < Y - 20 || p.getY() > Y + 24) return false;
        for (int k = 0; k < SLOTS; k++) {
            BlockPos c = center(level, k);
            if (c != null && Math.hypot(p.getX() - c.getX() - 0.5, p.getZ() - c.getZ() - 0.5) <= R + 6) return true;
        }
        return false;
    }

    /** 2초마다: 결투 없이 결투장에 있는 사람은 돌려보냄 */
    private static void tick(MinecraftServer s) {
        if (base == null || s.getTickCount() % 40 != 7) return;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (!Duels.inDuel(p.getUUID()) && inArena(p) && !p.isCreative() && !p.isSpectator() && !SLOT_OF.containsKey(p.getUUID())) sendBack(p);
        }
    }

    // ------------------------------------------------------------ 짓기

    /** 지었는지 (가운데 아래 표식) — 아니면 지음 */
    static void build(ServerLevel level, BlockPos c) {
        BlockPos mark = c.below(2);
        int reach = R + 4;
        for (int cx = (c.getX() - reach) >> 4; cx <= (c.getX() + reach) >> 4; cx++) {
            for (int cz = (c.getZ() - reach) >> 4; cz <= (c.getZ() + reach) >> 4; cz++) level.getChunk(cx, cz);
        }
        if (level.getBlockState(mark).is(Blocks.REINFORCED_DEEPSLATE)) return;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double d = Math.hypot(dx, dz);
                double ang = Math.toDegrees(Math.atan2(dz, dx));
                int x = c.getX() + dx, z = c.getZ() + dz, y = c.getY();
                if (d <= R + 0.5) {
                    set(level, m, x, y, z, floor(d, ang, dx, dz));
                } else if (d <= R + 1.5) {
                    set(level, m, x, y, z, Math.floorMod(Math.round(ang / 7.5), 3) == 0 ? Blocks.GILDED_BLACKSTONE.defaultBlockState()
                            : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
                    set(level, m, x, y + 1, z, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB.defaultBlockState());
                }
                // 받침 (아래로 좁아지는 심층암)
                if (d <= R + 1.5) {
                    int depth = 1 + (int) ((R + 1.5 - d) * 0.55);
                    for (int k = 1; k <= depth; k++) {
                        BlockState st = k == 1 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState()
                                : k == depth ? Blocks.COBBLED_DEEPSLATE.defaultBlockState()
                                : (Math.floorMod(dx * 7 + dz * 13 + k * 5, 9) == 0 ? Blocks.CRACKED_DEEPSLATE_BRICKS : Blocks.DEEPSLATE_BRICKS).defaultBlockState();
                        set(level, m, x, y - k, z, st);
                    }
                }
                // 보이지 않는 벽 · 지붕
                if (d > R + 1.5 && d <= R + 2.5) {
                    for (int k = 1; k <= 8; k++) set(level, m, x, y + k, z, Blocks.BARRIER.defaultBlockState());
                }
                if (d <= R + 2.5) set(level, m, x, y + 9, z, Blocks.BARRIER.defaultBlockState());
            }
        }
        // 기둥 여덟 (테 위 · 금 점 사이) — 석영 기둥 · 깎은 석영 · 등불
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(22.5 + i * 45);
            int x = c.getX() + (int) Math.round(Math.cos(a) * (R + 1));
            int z = c.getZ() + (int) Math.round(Math.sin(a) * (R + 1));
            for (int k = 1; k <= 4; k++) set(level, m, x, c.getY() + k, z, Blocks.QUARTZ_PILLAR.defaultBlockState());
            set(level, m, x, c.getY() + 5, z, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
            set(level, m, x, c.getY() + 6, z, Blocks.LANTERN.defaultBlockState());
            // 아래로 늘어진 사슬 등불
            int hx = c.getX() + (int) Math.round(Math.cos(a) * (R - 1));
            int hz = c.getZ() + (int) Math.round(Math.sin(a) * (R - 1));
            int depth = 1 + (int) ((R + 1.5 - (R - 1)) * 0.55);
            for (int k = 1; k <= 3; k++) set(level, m, hx, c.getY() - depth - k, hz, Blocks.IRON_CHAIN.defaultBlockState());
            set(level, m, hx, c.getY() - depth - 4, hz, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        // 보이지 않는 빛 (밤에도 밝게)
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(i * 45);
            set(level, m, c.getX() + (int) Math.round(Math.cos(a) * 8), c.getY() + 4, c.getZ() + (int) Math.round(Math.sin(a) * 8), Blocks.LIGHT.defaultBlockState());
        }
        set(level, m, c.getX(), c.getY() + 5, c.getZ(), Blocks.LIGHT.defaultBlockState());
        set(level, m, mark.getX(), mark.getY(), mark.getZ(), Blocks.REINFORCED_DEEPSLATE.defaultBlockState());
    }

    /** 바닥 무늬: 금 가운데 · 붉은 문장 · 깎은 석영 고리 · 바퀴살 · 검은 고리 (금 점 여덟) · 바깥 띠 · 시작 자리 (붉은 줄) */
    static BlockState floor(double d, double ang, int dx, int dz) {
        if (Math.abs(Math.abs(dx) - START) <= 0 && Math.abs(dz) <= 1) return Blocks.RED_NETHER_BRICKS.defaultBlockState();
        if (d < 1.5) return Blocks.GOLD_BLOCK.defaultBlockState();
        if (d < 3.0) return Blocks.RED_NETHER_BRICKS.defaultBlockState();
        if (d < 4.0) return Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState();
        double spoke = Math.abs(((ang % 45) + 45) % 45 - 22.5); // 45° 마다의 바퀴살에서 먼 정도 (22.5 = 바퀴살 위)
        if (d < 9.5) return spoke > 22.5 - Math.toDegrees(0.55 / Math.max(1, d)) ? Blocks.QUARTZ_BRICKS.defaultBlockState() : Blocks.SMOOTH_QUARTZ.defaultBlockState();
        if (d < 10.5) return spoke > 22.5 - Math.toDegrees(0.7 / d) ? Blocks.GOLD_BLOCK.defaultBlockState() : Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        if (d < 13.5) return Blocks.SMOOTH_QUARTZ.defaultBlockState();
        return Blocks.QUARTZ_BRICKS.defaultBlockState();
    }

    private static void set(ServerLevel level, BlockPos.MutableBlockPos m, int x, int y, int z, BlockState st) {
        m.set(x, y, z);
        level.setBlock(m, st, 2);
    }
}
