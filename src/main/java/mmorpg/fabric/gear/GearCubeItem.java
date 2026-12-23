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
 *
 * <p>2026-12-23 등급 큐브 (rpg:gear_cube_&lt;섬&gt;_&lt;등급&gt; — 사용자 "일반 박스, 희귀 박스, 등등 초월 박스 이런식으로 나눠서 해당하는 등급의 박스를 열면 그 등급에 맞게
 * 나오게"): 등급은 떨어질 때 굴림 (ArmorGear.rollGrade — 일반 62 · 희귀 25 · 고귀 9 · 영웅 3.5 · 초월 0.5), 열면 그 등급의 갑옷. grade 가 null 인 큐브는 예전
 * 큐브 (가진 것이 사라지지 않게 — 열 때 등급을 굴림).
 */
public final class GearCubeItem extends Item {
    private final ArmorGear.Island island;
    private final String grade;

    public GearCubeItem(ArmorGear.Island island, Item.Properties properties) {
        this(island, null, properties);
    }

    public GearCubeItem(ArmorGear.Island island, String grade, Item.Properties properties) {
        super(properties);
        this.island = island;
        this.grade = grade;
    }

    public ArmorGear.Island island() {
        return island;
    }

    /** 2026-12-23 나오는 등급 (예전 큐브 — 열 때 굴림 — 는 null) */
    public String grade() {
        return grade;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.literal(BedrockText.toJava(ArmorGear.cubeTitle(island, grade, false) + "§r§7 [" + island.level() + "렙]"));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        for (String line : ArmorGear.cubeLore(island, grade)) tooltip.accept(Component.literal(BedrockText.toJava(line)));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) GearCubes.open(sp, hand, sp.isShiftKeyDown());
        return InteractionResult.CONSUME;
    }
}
