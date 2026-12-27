package mmorpg.fabric.leisure;

import java.util.function.Consumer;
import mmorpg.core.Leisure;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * 2026-12-27 낚시 · 채집 · 표류물 · 요리 아이템 (rpg:leisure/&lt;id&gt; — 그림 tools/leisure_icons.py). 이름은 등급 색, 설명은 분류 · 등급 · 섬 · 물 · 때 · 크기 · 한 줄 ·
 * 파는 값. 요리는 먹으면 버프 (LeisureStats — 하나만 · 20분). 로키의 그물 (loki_net) 은 로키 연어를 붙잡는 열쇠 아이템.
 */
public final class LeisureItem extends Item {
    public final String id;
    public final boolean food;

    public LeisureItem(String id, boolean food, Item.Properties properties) {
        super(properties);
        this.id = id;
        this.food = food;
    }

    /** 이 스택의 도감 id (우리 아이템이 아니면 null) */
    public static String idOf(ItemStack st) {
        return st != null && st.getItem() instanceof LeisureItem li ? li.id : null;
    }

    @Override
    public Component getName(ItemStack stack) {
        if (id.equals(LeisureItems.NET)) return Component.literal("§d로키의 그물");
        return Component.literal(Leisure.gradeCode(Leisure.entryGrade(id)) + Leisure.entryName(id));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        for (String line : lore(id)) tooltip.accept(Component.literal(line));
    }

    /** 설명 줄 (도감 창도 씀) */
    public static java.util.List<String> lore(String id) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (id.equals(LeisureItems.NET)) {
            out.add("§7로키가 만들었다는 그물을 흉내 낸 것.");
            out.add("§7가방에 있으면 §2로키 연어§7가 빠져나가지 못한다 §8(낚으면 그물이 찢어짐)");
            return out;
        }
        String grade = Leisure.entryGrade(id);
        String g = Leisure.gradeCode(grade) + Leisure.gradeName(grade);
        Leisure.Fish f = Leisure.fishById(id);
        if (f != null) {
            Leisure.Region r = Leisure.region(f.region());
            out.add("§7" + (f.legend() ? "§6전설 물고기" : "물고기") + " §8· " + g + " §8· §7" + (f.legend() ? "폭포 밑" : r == null ? "" : r.name()));
            String when = Leisure.waterName(f.water()) + " · " + Leisure.timeName(f.time()) + (Leisure.weatherName(f.weather()).isEmpty() ? "" : " · " + Leisure.weatherName(f.weather()));
            out.add("§8" + when + " · " + num(f.minSize()) + " ~ " + num(f.maxSize()) + "cm");
            out.add("§7§o" + f.lore());
            if (!f.legend()) out.add("§8어부에게 팔면 " + Leisure.fishPrice(f, (f.minSize() + f.maxSize()) / 2) + " 실버 · 요리 재료");
            return out;
        }
        Leisure.Gather ga = Leisure.gatherById(id);
        if (ga != null) {
            Leisure.Region r = Leisure.region(ga.region());
            out.add("§7채집물 · " + Leisure.kindName(ga.kind()) + " §8· " + g + " §8· §7" + (r == null ? "" : r.name()));
            if (!ga.time().equals("any")) out.add("§8" + Leisure.timeName(ga.time()) + "에만");
            out.add("§7§o" + ga.lore());
            out.add("§8어부에게 팔면 " + Leisure.gatherPrice(ga) + " 실버 · 요리 재료");
            return out;
        }
        Leisure.Drift d = Leisure.driftById(id);
        if (d != null) {
            out.add("§7표류물 §8· " + g + " §8· §7바다가 가져온 것");
            out.add("§7§o" + d.lore());
            out.add("§8어부에게 팔면 " + Leisure.driftPrice(d) + " 실버");
            return out;
        }
        Leisure.Food fd = Leisure.foodById(id);
        if (fd != null) {
            out.add("§7요리 §8· " + g);
            out.add("§a" + Leisure.buffText(fd.buff()) + " §7(" + Leisure.foodDuration() / 1200 + "분)");
            out.add("§7§o" + fd.lore());
            out.add("§8음식 버프는 하나만 — 새로 먹으면 바뀜");
            out.add("§e우클릭 §7길게 — 먹기");
        }
        return out;
    }

    static String num(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(Math.round(v * 10) / 10.0);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (food && !level.isClientSide() && entity instanceof ServerPlayer sp) LeisureStats.eat(sp, id);
        return super.finishUsingItem(stack, level, entity);
    }
}
