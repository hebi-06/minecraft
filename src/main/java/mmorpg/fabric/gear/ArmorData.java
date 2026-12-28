package mmorpg.fabric.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.function.DoubleSupplier;
import mmorpg.core.ArmorGear;
import mmorpg.fabric.Mmorpg;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;

/**
 * 2026-12-04 갑옷 개편: 갑옷 한 개의 등급 · 부옵션 · 강화 단계 (아이템 구성 요소 mmorpg:armor_gear — 저장 · 모드 클라이언트에도). 아이템 (섬 × 컨셉 × 부위 — {@link RpgArmorItem})
 * 은 같아도 부옵션 · 강화가 아이템마다 다름. 2026-12-10 세트 (섬 · 컨셉) 마다 등급이 정해져 있음 (core ArmorGear.gradeOf — 드랍 · 제작 · 상점은 그 등급으로만 줌):
 * 구성 요소가 없는 갑옷 (명령어 /give 등) 은 그 세트의 등급 · 부옵션 없음 · +0, 구성 요소에 적힌 등급이 있으면 그 등급으로 셈 (운영 명령어 · 시험).
 * <p>그림: 세트마다 한 벌 (tools/armor_gear_icons.py — 등급 테는 그림에 구움). custom_model_data 글자 1번 = 등급 (그림은 고르지 않음 — 남겨 둠), 글자 0번은 투구의 머리
 * 장식 자리 (VanillaCosmetics), 초월은 반짝임.
 */
public final class ArmorData {
    private ArmorData() {}

    /**
     * 등급 · 부옵션 · 강화 단계 · 2026-12-11 noGold = 분해해도 골드를 주지 않는 갑옷 (상점에서 산 것 · 예전 갑옷에서 바뀐 것 — 실버로 산 갑옷을 골드로 바꾸는 길을
     * 막음, 저장 이름 nogold · 없으면 false) · 2026-12-23 fixed = 운영자가 부옵션을 정한 갑옷 (/부옵션 — 저장 이름 fixed · 없으면 false)
     */
    public record Data(String grade, List<ArmorGear.Sub> subs, int enh, boolean noGold, boolean fixed) {
        public Data(String grade, List<ArmorGear.Sub> subs, int enh, boolean noGold) {
            this(grade, subs, enh, noGold, false);
        }

        public Data(String grade, List<ArmorGear.Sub> subs, int enh) {
            this(grade, subs, enh, false);
        }

        public static final Data EMPTY = new Data("common", List.of(), 0);

        static final Codec<ArmorGear.Sub> SUB = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("k").forGetter(ArmorGear.Sub::kind),
                Codec.DOUBLE.fieldOf("v").forGetter(ArmorGear.Sub::value)).apply(i, ArmorGear.Sub::new));
        /** 부옵션 판 sv (WeaponData 와 같음 — 예전 아이템은 읽을 때 부옵션 값 × {@link #subScale}: 2판 ×0.5 · 치명타 확률 ×0.75) */
        public static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.optionalFieldOf("grade", "common").forGetter(Data::grade),
                SUB.listOf().optionalFieldOf("subs", List.of()).forGetter(Data::subs), Codec.INT.optionalFieldOf("enh", 0).forGetter(Data::enh),
                Codec.BOOL.optionalFieldOf("nogold", false).forGetter(Data::noGold), Codec.BOOL.optionalFieldOf("fixed", false).forGetter(Data::fixed),
                Codec.INT.optionalFieldOf("sv", 1).forGetter(d -> SUB_VERSION))
                .apply(i, (g, sb, e, ng, fx, sv) -> new Data(g, upgradeSubs(sb, sv), e, ng, fx)));

        public Data withEnh(int n) {
            return new Data(grade, subs, Math.max(0, n), noGold, fixed);
        }

        public Data withNoGold(boolean b) {
            return new Data(grade, subs, enh, b, fixed);
        }

        /** 2026-12-23 운영자가 정한 부옵션 (fixed — 빈 목록이어도 "얻을 때 N개 굴림" 이 아니라 부옵션 없음) */
        public Data withSubs(List<ArmorGear.Sub> s) {
            return new Data(grade, List.copyOf(s), enh, noGold, true);
        }
    }

    public static DataComponentType<Data> TYPE;

    /**
     * 부옵션 판: 2 = 2026-12-23 부옵션 ×2 뒤 (사용자 "부옵션에 있는 수치도 더 줘도 될듯" · 카드 부옵 ×2 · 주옵 ×1.2), 3 = 2026-12-28 같은 부옵션이 여러 줄 나오게 하며
     * 값을 반으로 쪼갬 (사용자 "그러면 너무 높아지잖아 쪼개 … 살짝 약해졌으니깐 그거는 어쩔수 없다 그냥 받아들이자" — rules_more subs 범위 ×0.5)
     */
    public static final int SUB_VERSION = 3;

    /**
     * 그 판의 부옵션 값을 지금 판으로 옮기는 배수: 1판 ×2 (12-23), 3판으로 ×0.5 — 치명타 확률만 ×0.75 (12-28 끝 장비 잼에서 파괴 세팅만 크게 깎여서 —
     * rules_more ARMOR_GEAR · WEAPON_CONCEPTS subs 와 같은 배수)
     */
    public static double subScale(int sv, String kind) {
        double k = 1;
        if (sv < 2) k *= 2;
        if (sv < 3) k *= "crit".equals(kind) ? 0.75 : 0.5;
        return k;
    }

    /** 예전 판의 부옵션을 지금 판으로 (값 × {@link #subScale} — 0.1 단위 · 최소 0.1). 지금 판이면 그대로 */
    public static List<ArmorGear.Sub> upgradeSubs(List<ArmorGear.Sub> subs, int sv) {
        if (sv >= SUB_VERSION || subs == null || subs.isEmpty()) return subs;
        List<ArmorGear.Sub> out = new java.util.ArrayList<>(subs.size());
        for (ArmorGear.Sub s : subs) {
            double k = subScale(sv, s.kind());
            out.add(k == 1 ? s : new ArmorGear.Sub(s.kind(), Math.max(0.1, ArmorGear.round1(s.value() * k))));
        }
        return List.copyOf(out);
    }

    /** GearItems.init (아이템보다 먼저) */
    static void init() {
        if (TYPE != null) return;
        TYPE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Mmorpg.id("armor_gear"),
                DataComponentType.<Data>builder().persistent(Data.CODEC).networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(Data.CODEC)).build());
    }

    private static final net.minecraft.world.entity.EquipmentSlot[] WORN_SLOTS = {net.minecraft.world.entity.EquipmentSlot.HEAD,
        net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};

    /**
     * 입은 갑옷의 방어력 (모드 클라이언트 표시용 — HUD · 캐릭터 창: 바닐라 방어 점수는 0). 서버의 값은 ArmorSystem.defense (요구 레벨이 모자란 것은 서버가 벗김 —
     * 여기서는 입은 것을 모두 셈)
     */
    public static double defenseOf(net.minecraft.world.entity.LivingEntity e) {
        if (e == null || TYPE == null) return 0;
        java.util.List<ArmorGear.Worn> worn = new java.util.ArrayList<>();
        for (int i = 0; i < WORN_SLOTS.length; i++) {
            ArmorGear.Worn w = worn(e.getItemBySlot(WORN_SLOTS[i]));
            if (w != null && w.def().piece().equals(ArmorGear.PIECES.get(i))) worn.add(w);
        }
        return worn.isEmpty() ? 0 : ArmorGear.defenseTotal(worn, ArmorGear.totals(worn));
    }

    /** 이 갑옷의 값 (구성 요소가 없으면 그 세트의 등급 — 2026-12-10 세트마다 등급이 정해져 있음 · 부옵션 없음 · +0, 갑옷이 아니면 일반) */
    public static Data of(ItemStack stack) {
        Data d = stack == null || TYPE == null ? null : stack.get(TYPE);
        if (d != null) return d;
        if (stack != null && stack.getItem() instanceof RpgArmorItem a) return new Data(ArmorGear.gradeOf(a.def()), List.of(), 0);
        return Data.EMPTY;
    }

    /** 새 갑옷이면 그 아이템 · 값 (아니면 null) */
    public static ArmorGear.Worn worn(ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof RpgArmorItem a)) return null;
        Data d = of(stack);
        return new ArmorGear.Worn(a.def(), d.grade(), d.subs(), d.enh());
    }

    /** 값을 넣음 (그림 고르는 글자 · 초월 반짝임도) */
    public static void set(ItemStack stack, Data d) {
        stack.set(TYPE, d);
        look(stack, d);
    }

    /** 그림: custom_model_data 글자 [0 = 머리 장식 자리 (빈 글자), 1 = 등급] · 초월 반짝임 */
    static void look(ItemStack stack, Data d) {
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of("", d.grade()), List.of()));
        if ("transcend".equals(d.grade())) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        else stack.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
    }

    /** 갑옷 하나 (정한 등급 · 부옵션 · 강화) */
    public static ItemStack create(ArmorGear.Def def, String grade, List<ArmorGear.Sub> subs, int enh) {
        RpgArmorItem item = GearItems.armorItem(def);
        if (item == null) return ItemStack.EMPTY;
        ItemStack s = new ItemStack(item);
        set(s, new Data(grade, List.copyOf(subs), Math.max(0, enh)));
        return s;
    }

    /** 갑옷 하나 (부옵션은 굴림 — 등급 수만큼) */
    public static ItemStack roll(ArmorGear.Def def, String grade, DoubleSupplier rng) {
        return create(def, grade, ArmorGear.rollSubs(def, grade, rng), 0); // (그 부위의 주옵션과 같은 갈래는 부옵션으로 나오지 않음 — ArmorGear.family)
    }

    /** 강화 단계를 바꿈 (그 자리에서) */
    public static void setEnh(ItemStack stack, int n) {
        set(stack, of(stack).withEnh(n));
    }

    /** 2026-12-11 분해해도 골드를 주지 않는 갑옷으로 표시 (상점에서 산 것 · 예전 갑옷에서 바뀐 것) — 갑옷이 아니면 그대로 */
    public static ItemStack markNoGold(ItemStack stack) {
        if (stack != null && !stack.isEmpty() && stack.getItem() instanceof RpgArmorItem) set(stack, of(stack).withNoGold(true));
        return stack;
    }

    /** 분해하면 골드를 주는 갑옷인지 (갑옷이 아니거나 표시가 있으면 false) */
    public static boolean givesGold(ItemStack stack) {
        return stack != null && stack.getItem() instanceof RpgArmorItem && !of(stack).noGold();
    }
}
