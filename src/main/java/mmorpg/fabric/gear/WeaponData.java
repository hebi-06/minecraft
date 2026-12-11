package mmorpg.fabric.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;
import mmorpg.core.ArmorGear;
import mmorpg.core.Weapon;
import mmorpg.core.WeaponConcepts;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.RpgWeaponItem;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-12-11 무기 컨셉: 무기 한 자루의 부옵션 (아이템 구성 요소 mmorpg:weapon_gear — 저장 · 모드 클라이언트에도). 주옵션 · 깡공 · 특수 능력은 컨셉이 정하고
 * (core WeaponConcepts — 아이템마다 같음), 부옵션만 아이템마다 다름: 등급 수만큼 (일반 0 · 희귀 1 · 고귀 2 · 영웅 3 · 초월 4) 얻을 때 굴림.
 * <ul>
 * <li>구성 요소가 없는 컨셉 무기 = 아직 굴리지 않은 것 (상점 · 제작 창의 견본, 명령어 /give) — 설명에 "얻을 때 N개 굴림". 가방에 줄 때 ({@link #fresh} —
 *     ui/Inv.give) · 처음 손에 들 때 (ArmorSystem) 굴림.
 * <li>예전 조합 무기 (rpg:&lt;종류&gt;_l&lt;레벨&gt;_&lt;등급&gt;) 는 부옵션이 없고 굴리지도 않음.
 * <li>레벨을 올린 무기 (심해 30 → 35, 레바테인 40 → 60) 는 부옵션을 그대로 가져감 ({@link #copy} — 값은 올린 레벨로 다시 굴리지 않음).
 * </ul>
 */
public final class WeaponData {
    private WeaponData() {}

    /** 부옵션 (굴린 뒤에는 빈 목록이어도 구성 요소가 있음 — 일반 등급) */
    public record Data(List<ArmorGear.Sub> subs) {
        static final Codec<ArmorGear.Sub> SUB = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("k").forGetter(ArmorGear.Sub::kind),
                Codec.DOUBLE.fieldOf("v").forGetter(ArmorGear.Sub::value)).apply(i, ArmorGear.Sub::new));
        public static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(SUB.listOf().optionalFieldOf("subs", List.of()).forGetter(Data::subs))
                .apply(i, Data::new));
    }

    public static DataComponentType<Data> TYPE;

    /** Mmorpg.onInitialize (아이템보다 먼저) */
    public static void init() {
        if (TYPE != null) return;
        TYPE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Mmorpg.id("weapon_gear"),
                DataComponentType.<Data>builder().persistent(Data.CODEC).networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(Data.CODEC)).build());
    }

    /** 컨셉 무기 아이템이면 그 무기 (예전 조합 무기 · 다른 아이템은 null) */
    public static Weapon concept(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof RpgWeaponItem item)) return null;
        return item.weapon().concept() == null ? null : item.weapon();
    }

    /** 부옵션을 굴린 아이템인지 (구성 요소가 있는지) */
    public static boolean rolled(ItemStack stack) {
        return stack != null && TYPE != null && stack.get(TYPE) != null;
    }

    /** 이 무기의 부옵션 (굴리지 않았으면 null — 설명의 "얻을 때 N개 굴림") */
    public static List<ArmorGear.Sub> subsOrNull(ItemStack stack) {
        Data d = stack == null || TYPE == null ? null : stack.get(TYPE);
        return d == null ? null : d.subs();
    }

    public static List<ArmorGear.Sub> subs(ItemStack stack) {
        List<ArmorGear.Sub> s = subsOrNull(stack);
        return s == null ? List.of() : s;
    }

    /** 부옵션을 적음 (컨셉 무기가 아니면 아무것도 하지 않음) */
    public static ItemStack set(ItemStack stack, List<ArmorGear.Sub> subs) {
        if (concept(stack) != null) stack.set(TYPE, new Data(List.copyOf(subs)));
        return stack;
    }

    /** 아직 굴리지 않은 컨셉 무기면 부옵션을 굴림 (그 자리에서 — 이미 굴렸거나 컨셉 무기가 아니면 그대로) */
    public static ItemStack roll(ItemStack stack, DoubleSupplier rng) {
        Weapon w = concept(stack);
        if (w != null && !rolled(stack)) stack.set(TYPE, new Data(List.copyOf(WeaponConcepts.rollSubs(w, rng))));
        return stack;
    }

    /** 가방에 주는 무기: 아직 굴리지 않았으면 굴림 (ArmorSystem.rand — 시험이 고정) */
    public static ItemStack fresh(ItemStack stack) {
        return roll(stack, () -> ArmorSystem.rand.getAsDouble());
    }

    /** 레벨을 올린 무기 · 예전 무기에서 바뀐 무기로 부옵션을 그대로 옮김 (from 이 굴리지 않은 것이면 to 도 굴리지 않은 채) */
    public static void copy(ItemStack from, ItemStack to) {
        List<ArmorGear.Sub> s = subsOrNull(from);
        if (s != null && concept(to) != null) to.set(TYPE, new Data(List.copyOf(s)));
    }

    /** 이 무기의 주옵션 + 부옵션 (스탯 → 값) — 컨셉 무기가 아니면 빈 묶음 */
    public static Map<String, Double> totals(ItemStack stack) {
        Weapon w = concept(stack);
        return w == null ? Map.of() : WeaponConcepts.totals(w, subs(stack));
    }
}
