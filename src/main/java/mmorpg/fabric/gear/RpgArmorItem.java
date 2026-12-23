package mmorpg.fabric.gear;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import mmorpg.core.ArmorGear;
import mmorpg.fabric.BedrockText;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
    /**
     * 모드 클라이언트: 내가 입은 초월 부위 가운데 그 컨셉 (특수 능력) 수 (모르면 -1 — MmorpgClient). 설명의 단계 값 ("5/10/15/20%") 에서 그 단계만 밝게
     * (2026-12-04 사용자 "지금 입은 부위 수의 값만 밝은 색, 나머지 회색").
     */
    public static volatile ToIntFunction<String> viewer = concept -> -1;
    /** 모드 없는 클라이언트에게 보낼 때 받는 사람 (Polymer 가 이 안에서 appendHoverText 를 서버에서 부름 — VanillaItems) */
    private static final ThreadLocal<ServerPlayer> SENDING = new ThreadLocal<>();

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

    /** 2026-12-23 장비 칸 (모드 없는 클라이언트 · 생존): 우클릭으로 입지 않음 — 갑옷은 메뉴 장비 쪽에서만 (Equipment) */
    @Override
    public net.minecraft.world.InteractionResult use(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player,
            net.minecraft.world.InteractionHand hand) {
        if (player instanceof net.minecraft.server.level.ServerPlayer sp && Equipment.locked(sp)) {
            Equipment.armorHint(sp);
            return net.minecraft.world.InteractionResult.FAIL;
        }
        return super.use(level, player, hand);
    }

    @Override
    public Component getName(ItemStack stack) {
        ArmorData.Data d = ArmorData.of(stack);
        return Component.literal(BedrockText.toJava(ArmorGear.name(def, d.grade(), d.enh(), false)));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        for (String line : lore(stack)) tooltip.accept(Component.literal(BedrockText.toJava(line)));
    }

    /** 설명 글 (§ 색 글자) — 초월이면 보는 사람이 입은 같은 능력 부위 수로 단계 값을 밝힘 */
    public List<String> lore(ItemStack stack) {
        ArmorData.Data d = ArmorData.of(stack);
        List<String> out = ArmorGear.lore(def, d.grade(), d.subs(), d.enh(), "transcend".equals(d.grade()) ? wornBy(def.concept()) : -1, d.fixed());
        // 2026-12-11 장비 분해: 상점에서 산 것 · 예전 갑옷에서 바뀐 것은 골드 없음
        if (d.noGold()) {
            out = new java.util.ArrayList<>(out);
            out.add("§r§8분해 골드 없음");
        }
        return out;
    }

    /** sp 에게 보낼 아이템을 만드는 동안 설명의 "보는 사람" = sp (VanillaItems — 모드 없는 클라이언트) */
    public static <T> T seenBy(ServerPlayer sp, Supplier<T> make) {
        ServerPlayer prev = SENDING.get();
        SENDING.set(sp);
        try {
            return make.get();
        } finally {
            if (prev == null) SENDING.remove();
            else SENDING.set(prev);
        }
    }

    /** 보는 사람이 입은 초월 부위 가운데 그 컨셉 수 (서버가 보내는 중이면 받는 사람, 아니면 모드 클라이언트의 나 — 모르면 -1) */
    static int wornBy(String concept) {
        ServerPlayer sp = SENDING.get();
        if (sp != null) return ArmorSystem.abilityPieces(sp, concept);
        try {
            return viewer.applyAsInt(concept);
        } catch (RuntimeException e) {
            return -1;
        }
    }
}
