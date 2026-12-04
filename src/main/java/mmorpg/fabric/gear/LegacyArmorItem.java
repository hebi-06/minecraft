package mmorpg.fabric.gear;

import java.util.function.Consumer;
import mmorpg.core.Armor;
import mmorpg.fabric.BedrockText;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * 2026-12-04 예전 갑옷 (rpg:armor_&lt;계열&gt;_l&lt;레벨&gt;_&lt;등급&gt;_&lt;부위&gt; — 스탯 계열 · 스탯 보너스 · 스탯 요구, core.Armor): 등록만 남겨 둠 (가진 사람의 아이템이 사라지지 않게).
 * 눈에 띄면 (접속 · 가방 · 입은 칸 · 엔더 상자) {@link ArmorSystem} 이 새 갑옷 (core.ArmorGear.legacyDef — 계열 → 컨셉, 예전 레벨 이하의 섬, 일반 · 초월 그대로, 부옵션은 그때
 * 굴림) 으로 바꿈. 보너스는 없음. 크리에이티브 탭에는 없음.
 */
public final class LegacyArmorItem extends Item {
    private final Armor.Piece piece;

    public LegacyArmorItem(Armor.Piece piece, Item.Properties properties) {
        super(properties);
        this.piece = piece;
    }

    public Armor.Piece piece() {
        return piece;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.literal(BedrockText.toJava(piece.name() + "§r§8 (예전 갑옷)"));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.literal(BedrockText.toJava("§r§e갑옷 개편: 가방에 들어오면 새 갑옷으로 바뀝니다")));
        tooltip.accept(Component.literal(BedrockText.toJava("§r§8(계열에 맞는 컨셉 · 같은 등급 · 부옵션은 새로 굴림)")));
    }
}
