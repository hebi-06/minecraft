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

    /**
     * 부옵션 (굴린 뒤에는 빈 목록이어도 구성 요소가 있음 — 일반 등급) · 2026-12-12 noGold = 분해해도 골드를 주지 않는 무기 (상점에서 산 것 · 예전 무기에서
     * 바뀐 것 — 실버로 산 무기를 골드로 바꾸는 길을 막음, 저장 이름 nogold · 없으면 false — 갑옷의 ArmorData noGold 와 같음)
     */
    public record Data(List<ArmorGear.Sub> subs, boolean noGold, double quality) {
        public Data(List<ArmorGear.Sub> subs) {
            this(subs, false, NO_QUALITY);
        }

        public Data(List<ArmorGear.Sub> subs, boolean noGold) {
            this(subs, noGold, NO_QUALITY);
        }

        static final Codec<ArmorGear.Sub> SUB = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("k").forGetter(ArmorGear.Sub::kind),
                Codec.DOUBLE.fieldOf("v").forGetter(ArmorGear.Sub::value)).apply(i, ArmorGear.Sub::new));
        /**
         * 부옵션 판 (sv — ArmorData.SUB_VERSION): 읽을 때 예전 판의 부옵션 값 × ArmorData.subScale (2판 ×0.5 · 치명타 확률 ×0.75 — 2026-12-28 같은 부옵션 여러 줄 · 값 쪼갬),
         * 쓸 때는 늘 지금 판
         */
        public static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(SUB.listOf().optionalFieldOf("subs", List.of()).forGetter(Data::subs),
                Codec.BOOL.optionalFieldOf("nogold", false).forGetter(Data::noGold), Codec.INT.optionalFieldOf("sv", 1).forGetter(d -> ArmorData.SUB_VERSION),
                Codec.DOUBLE.optionalFieldOf("q", NO_QUALITY).forGetter(Data::quality))
                .apply(i, (sb, ng, sv, q) -> new Data(ArmorData.upgradeSubs(sb, sv), ng, q)));
    }

    /** 2026-12-23 제작 품질이 없는 무기 (상점 · 보상 · 예전 무기 — 주옵션 그대로) */
    public static final double NO_QUALITY = -1;

    /** 제작 품질 (0 ~ 1 — 품질이 없는 무기는 null) */
    public static Double qualityOrNull(ItemStack stack) {
        Data d = stack == null || TYPE == null ? null : stack.get(TYPE);
        return d == null || d.quality() < 0 ? null : Math.max(0, Math.min(1, d.quality()));
    }

    /** 주옵션에 곱하는 품질 (없으면 1) */
    public static double quality(ItemStack stack) {
        Double q = qualityOrNull(stack);
        return q == null ? 1 : q;
    }

    /**
     * 2026-12-23 제작 품질을 적음 (사용자 "무기 제작시 품질에 따라 주옵션의 % 나 스탯이 달라짐 품질은 0% ~ 100% 까지 완전 랜덤" · 카드 "0% = 0%, 100% = 100%"):
     * 주옵션 = 최대 × 품질. 1% 단위. 아직 굴리지 않았으면 부옵션도 굴림
     */
    public static ItemStack setQuality(ItemStack stack, double q) {
        if (concept(stack) == null) return stack;
        fresh(stack);
        Data d = stack.get(TYPE);
        stack.set(TYPE, new Data(d == null ? List.of() : d.subs(), d != null && d.noGold(), Math.round(Math.max(0, Math.min(1, q)) * 100) / 100.0));
        return stack;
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

    /** 부옵션을 적음 (컨셉 무기가 아니면 아무것도 하지 않음 — 골드 없음 표시는 그대로) */
    public static ItemStack set(ItemStack stack, List<ArmorGear.Sub> subs) {
        if (concept(stack) != null) stack.set(TYPE, new Data(List.copyOf(subs), noGold(stack), rawQuality(stack)));
        return stack;
    }

    private static double rawQuality(ItemStack stack) {
        Data d = stack == null || TYPE == null ? null : stack.get(TYPE);
        return d == null ? NO_QUALITY : d.quality();
    }

    /** 분해해도 골드를 주지 않는 무기인지 (표시가 있는지) */
    public static boolean noGold(ItemStack stack) {
        Data d = stack == null || TYPE == null ? null : stack.get(TYPE);
        return d != null && d.noGold();
    }

    /**
     * 2026-12-12 분해해도 골드를 주지 않는 무기로 표시 (상점에서 산 것 · 예전 무기에서 바뀐 것) — 아직 굴리지 않았으면 부옵션을 먼저 굴림 (표시가 구성 요소라
     * 굴린 것으로 보이므로). 컨셉 무기가 아니면 그대로
     */
    public static ItemStack markNoGold(ItemStack stack) {
        if (concept(stack) == null) return stack;
        fresh(stack);
        stack.set(TYPE, new Data(List.copyOf(subs(stack)), true, rawQuality(stack)));
        return stack;
    }

    /** 분해하면 골드를 주는 무기인지 (컨셉 무기이고 표시가 없음 — 골드가 몇인지는 core WeaponConcepts.salvageGold) */
    public static boolean givesGold(ItemStack stack) {
        return concept(stack) != null && !noGold(stack);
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

    /** 레벨을 올린 무기 · 예전 무기에서 바뀐 무기로 부옵션 · 골드 없음 표시를 그대로 옮김 (from 이 굴리지 않은 것이면 to 도 굴리지 않은 채) */
    public static void copy(ItemStack from, ItemStack to) {
        List<ArmorGear.Sub> s = subsOrNull(from);
        if (s != null && concept(to) != null) to.set(TYPE, new Data(List.copyOf(s), noGold(from), rawQuality(from)));
    }

    /** 이 무기의 주옵션 + 부옵션 (스탯 → 값) — 컨셉 무기가 아니면 빈 묶음 */
    public static Map<String, Double> totals(ItemStack stack) {
        Weapon w = concept(stack);
        return w == null ? Map.of() : WeaponConcepts.totals(w, subs(stack), quality(stack));
    }
}
