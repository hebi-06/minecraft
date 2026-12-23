package mmorpg.fabric.field;

import java.util.Set;
import mmorpg.fabric.Notify;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 2026-12-24 바닐라 쓰는 블록 막기 (사용자 "상자나 작업대 화로 등 상호작용 안되게 하기"): 크리에이티브가 아닌 사람은 마을 · 필드의 상자 · 통 · 화로 · 작업대 ·
 * 모루 · 양조기 · 침대 같은 바닐라 블록을 누르지 못함 (창이 열리지 않고 블록이 바뀌지 않음 — 화분 · 케이크 · 음 블록 · 비교기 등 지은 것을 바꾸는 것도).
 * 문 · 다락문 · 울타리 문 · 단추 · 레버 · 종은 그대로. 우리 블록 (rpg:) · 엔더 상자 (창고 — StorageSystem) · 자석석 (이동 지점 돌 — FieldWaystones) 은 막지 않음.
 */
public final class BlockUseGuard {
    private BlockUseGuard() {}

    /** 창이 없는데 막는 바닐라 블록 (작업대 종류 · 지은 것을 바꾸는 블록) */
    static final Set<Block> BLOCKED = Set.of(
            Blocks.CRAFTING_TABLE, Blocks.ANVIL, Blocks.CHIPPED_ANVIL, Blocks.DAMAGED_ANVIL, Blocks.GRINDSTONE, Blocks.SMITHING_TABLE,
            Blocks.STONECUTTER, Blocks.LOOM, Blocks.CARTOGRAPHY_TABLE, Blocks.FLETCHING_TABLE, Blocks.COMPOSTER, Blocks.CAULDRON,
            Blocks.WATER_CAULDRON, Blocks.LAVA_CAULDRON, Blocks.POWDER_SNOW_CAULDRON, Blocks.NOTE_BLOCK, Blocks.REPEATER, Blocks.COMPARATOR,
            Blocks.DAYLIGHT_DETECTOR, Blocks.CAKE, Blocks.RESPAWN_ANCHOR, Blocks.DRAGON_EGG, Blocks.REDSTONE_WIRE, Blocks.ENCHANTING_TABLE);

    public static void init() {
        UseBlockCallback.EVENT.register(BlockUseGuard::onUse);
    }

    static InteractionResult onUse(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        return guard(sp, level, hand, hit, sp.isCreative() || sp.isSpectator());
    }

    /** 막을지 (free = 크리에이티브 · 관전 — 막지 않음). 시험은 이것을 바로 부름 (시험 플레이어는 늘 크리에이티브) */
    public static InteractionResult guard(ServerPlayer sp, Level level, InteractionHand hand, BlockHitResult hit, boolean free) {
        if (free) return InteractionResult.PASS;
        BlockPos pos = hit.getBlockPos();
        BlockState st = level.getBlockState(pos);
        if (!blocked(st, level.getBlockEntity(pos))) return InteractionResult.PASS;
        if (hand == InteractionHand.MAIN_HAND) Notify.notify(sp, "§7이 블록은 쓸 수 없습니다", 30);
        return InteractionResult.FAIL;
    }

    /** 막는 블록인가 (바닐라 블록만 — 창이 있는 블록 · 담는 블록 · 침대 · 화분 · 초 · 표지판 · 모닥불 · 위 목록) */
    public static boolean blocked(BlockState st, BlockEntity be) {
        Block b = st.getBlock();
        if (!"minecraft".equals(BuiltInRegistries.BLOCK.getKey(b).getNamespace())) return false;
        if (st.is(Blocks.ENDER_CHEST) || st.is(Blocks.LODESTONE)) return false;
        if (BLOCKED.contains(b)) return true;
        if (be instanceof Container || be instanceof MenuProvider) return true; // 상자 · 통 · 셜커 상자 · 화로 · 양조기 · 호퍼 · 발사기 · 신호기 · 마법 부여대 · 독서대 …
        String path = BuiltInRegistries.BLOCK.getKey(b).getPath();
        return path.endsWith("_bed") || path.startsWith("potted_") || path.endsWith("candle_cake") || path.endsWith("_sign")
                || path.endsWith("campfire") || path.equals("jukebox") || path.equals("chiseled_bookshelf") || path.equals("decorated_pot")
                || path.equals("lectern") || path.endsWith("candle");
    }
}
