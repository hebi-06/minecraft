package mmorpg.fabric.leisure;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mmorpg.core.Leisure;
import mmorpg.fabric.Mmorpg;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/**
 * 2026-12-27 낚시 · 채집 · 도감 아이템: 물고기 74 · 채집물 48 · 표류물 12 · 요리 12 (rpg:leisure/&lt;id&gt;) · 로키의 그물. 낚싯대는 바닐라 낚싯대 (던지기 · 줄 · 찌는
 * 클라이언트가 그대로 그림) 에 그림 (item_model rpg:leisure/rod_&lt;등급&gt; — 던지면 cast 그림) · 이름 · 설명 · 등급 표 (custom_data rpg_rod).
 */
public final class LeisureItems {
    private LeisureItems() {}

    public static final String NET = "loki_net";
    public static final String ROD_TAG = "rpg_rod";
    static final Map<String, LeisureItem> BY_ID = new LinkedHashMap<>();

    static void init() {
        for (String cat : Leisure.CATEGORIES) {
            for (String id : Leisure.entries(cat)) register(id, cat.equals("food"));
        }
        register(NET, false);
        Mmorpg.LOG.info("[leisure] items {}", BY_ID.size());
    }

    private static void register(String id, boolean food) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Mmorpg.rpg("leisure/" + id));
        Item.Properties p = new Item.Properties().stacksTo(id.equals(NET) ? 1 : 64).setId(key);
        if (food) p = p.food(new FoodProperties(0, 0F, true));
        String grade = Leisure.entryGrade(id);
        if (Leisure.gradeIndex(grade) >= 4 || id.startsWith("legend_")) p = p.component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        BY_ID.put(id, Registry.register(BuiltInRegistries.ITEM, key, new LeisureItem(id, food, p)));
    }

    public static Item item(String id) {
        return BY_ID.get(id);
    }

    public static ItemStack stack(String id, int n) {
        Item it = BY_ID.get(id);
        return it == null ? ItemStack.EMPTY : new ItemStack(it, Math.max(1, n));
    }

    public static List<LeisureItem> all() {
        return new ArrayList<>(BY_ID.values());
    }

    // ------------------------------------------------------------ 낚싯대

    /** 낚싯대 아이템 (바닐라 낚싯대 + 그림 · 이름 · 설명 · 등급 표 · 부서지지 않음) */
    public static ItemStack rod(int tier) {
        Leisure.Rod r = Leisure.rod(tier);
        ItemStack st = new ItemStack(Items.FISHING_ROD);
        st.set(DataComponents.ITEM_MODEL, Mmorpg.rpg("leisure/" + r.id()));
        st.set(DataComponents.CUSTOM_NAME, Component.literal(Leisure.gradeCode(r.grade()) + r.name()));
        List<Component> lore = new ArrayList<>();
        lore.add(Component.literal("§7낚싯대 §8· " + Leisure.gradeCode(r.grade()) + Leisure.gradeName(r.grade())));
        lore.add(Component.literal("§7붙잡는 칸 §f×" + num(r.zone()) + " §8· §7기다림 §f×" + num(r.waitMult()) + (r.luck() > 0 ? " §8· §7운 §f+" + num(r.luck()) + "%" : "")));
        lore.add(Component.literal("§8우클릭으로 던지기 · 찌가 잠기면 우클릭"));
        lore.add(Component.literal("§8Shift 를 누르면 초록 칸이 →, 떼면 ← — 물고기를 칸 안에"));
        st.set(DataComponents.LORE, new ItemLore(lore));
        CompoundTag tag = new CompoundTag();
        tag.putInt(ROD_TAG, r.tier());
        st.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        st.set(DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE);
        st.set(DataComponents.REPAIR_COST, 0);
        return st;
    }

    /** 낚싯대 등급 (우리 낚싯대가 아니면 바닐라 낚싯대 = 0 · 낚싯대가 아니면 −1) */
    public static int rodTier(ItemStack st) {
        if (st == null || !st.is(Items.FISHING_ROD)) return -1;
        CustomData d = st.get(DataComponents.CUSTOM_DATA);
        return d == null ? 0 : Math.max(0, Math.min(Leisure.rods().size() - 1, d.copyTag().getIntOr(ROD_TAG, 0)));
    }

    static String num(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(Math.round(v * 100) / 100.0);
    }
}
