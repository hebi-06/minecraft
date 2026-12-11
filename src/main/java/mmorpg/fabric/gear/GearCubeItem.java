package mmorpg.fabric.gear;

import java.util.function.Consumer;
import mmorpg.core.ArmorGear;
import mmorpg.fabric.BedrockText;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * 2026-12-11 장비 큐브 (rpg:gear_cube_&lt;섬&gt; — 사용자 "갑옷은 몬스터를 잡으면 낮은 확률로 장비 큐브가 나오고 그 큐브를 까면 장비가 나오는 뽑기형식으로 할거임"):
 * 몬스터가 그 섬의 큐브를 떨어뜨림 ({@link GearCubes#drop}), 들고 우클릭하면 열림 — 그 섬의 갑옷 하나 (등급 → 그 등급의 세트 다섯 가운데 하나 → 부위 → 부옵션,
 * core ArmorGear.rollCube · 열기 연출 {@link GearCubes#open}). 웅크리고 우클릭하면 든 묶음에서 여러 개 (ArmorGear.cubeMulti) 를 한 번에.
 * 쌓임 (무엇이 나올지는 열 때 정해짐). 안 쓰는 큐브는 대장장이 장비 분해에서 골드로 (smith.Salvage).
 */
public final class GearCubeItem extends Item {
    private final ArmorGear.Island island;

    public GearCubeItem(ArmorGear.Island island, Item.Properties properties) {
        super(properties);
        this.island = island;
    }

    public ArmorGear.Island island() {
        return island;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.literal(BedrockText.toJava("§e" + ArmorGear.cubeName(island) + "§r§7 [" + island.level() + "렙]"));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        for (String line : ArmorGear.cubeLore(island)) tooltip.accept(Component.literal(BedrockText.toJava(line)));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) GearCubes.open(sp, hand, sp.isShiftKeyDown());
        return InteractionResult.CONSUME;
    }
}
