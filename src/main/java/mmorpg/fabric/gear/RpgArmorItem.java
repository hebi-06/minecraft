package mmorpg.fabric.gear;

import java.util.function.Consumer;
import mmorpg.core.ArmorGear;
import mmorpg.fabric.BedrockText;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * 2026-12-04 갑옷 한 부위 (섬 × 컨셉 × 부위 — rpg:armor_&lt;섬&gt;_&lt;컨셉&gt;_&lt;부위&gt;, core.ArmorGear): 이름 · 설명은 아이템마다의 등급 · 부옵션 · 강화
 * ({@link ArmorData}) 로. 주옵션 · 부옵션 · 방어력 · 요구 레벨 · 초월 특수 능력은 {@link ArmorSystem} 이 0.5초마다. 입어도 보이지 않음 (equippable 에 그림 없음 ·
 * 모드 없는 클라이언트는 VanillaCosmetics). 한 칸 1개 · 내구도 없음.
 */
public final class RpgArmorItem extends Item {
    private final ArmorGear.Def def;

    public RpgArmorItem(ArmorGear.Def def, Item.Properties properties) {
        super(properties);
        this.def = def;
    }

    public ArmorGear.Def def() {
        return def;
    }

    /** 입는 칸 */
    public EquipmentSlot slot() {
        return slotOf(def.piece());
    }

    public static EquipmentSlot slotOf(String piece) {
        return switch (piece) {
            case "helmet" -> EquipmentSlot.HEAD;
            case "chest" -> EquipmentSlot.CHEST;
            case "legs" -> EquipmentSlot.LEGS;
            default -> EquipmentSlot.FEET;
        };
    }

    @Override
    public Component getName(ItemStack stack) {
        ArmorData.Data d = ArmorData.of(stack);
        return Component.literal(BedrockText.toJava(ArmorGear.name(def, d.grade(), d.enh(), false)));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        ArmorData.Data d = ArmorData.of(stack);
        for (String line : ArmorGear.lore(def, d.grade(), d.subs(), d.enh())) tooltip.accept(Component.literal(BedrockText.toJava(line)));
    }
}
