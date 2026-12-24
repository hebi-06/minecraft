package mmorpg.fabric.mob;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.gear.GearItems;
import mmorpg.fabric.mixin.RangedAttributeAccessor;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;

/**
 * 애드온 엔티티 27종 등록 (MobData 의 행동 팩 수치 그대로): 몬스터 6 (RpgMonster) · 보스 10 + 분신 (RpgBoss) · 소품 9 (RpgProp) · 탈것 1 (RpgMount — 6단계)
 * + 0.50.0 티르빙의 아군 전사 (TyrfingWarrior) · 0.51.0 나글파르의 망자 선원 · 2026-11-07 와일드 헌트의 늑대 정령 (같은 몹) · 피에로의 깜짝 상자 · 광대 인형 (PierrotSummon).
 * 크기 = 충돌 상자 (minecraft:collision_box) × 크기 속성 (minecraft:scale → 자바 SCALE 속성 — 그리기와 충돌 상자가 함께 커짐).
 * 최대 체력 상한을 1024 에서 1,000,000 으로 (보스 체력 90000 — 베드락은 상한이 없음).
 * 몬스터 소환 알 (rpg:<키>_spawn_egg — 이름 "<이름> 소환 (Lv.N)", 크리에이티브 RPG 장비 탭 · 소환 알 탭).
 */
public final class RpgEntities {
    private RpgEntities() {}

    /** 자바 최대 체력 상한 (베드락은 상한 없음). 0.35.0 헬 (1,400,000) 을 위해 100만 → 1000만 (float 체력 — 1000만에서도 1 단위가 정확함) */
    public static final double MAX_HEALTH_CAP = 2_000_000_000; // 2026-12-24 레벨 계수 (헬 53만 × 207 × 파티 몫) — 예전 1,000만

    private static final Map<String, EntityType<? extends BedrockMob>> TYPES = new LinkedHashMap<>();
    private static final Map<String, Item> EGGS = new LinkedHashMap<>();

    /** Mmorpg.onInitialize (레지스트리가 얼기 전) */
    public static void init() {
        ((RangedAttributeAccessor) Attributes.MAX_HEALTH.value()).mmorpg$setMaxValue(MAX_HEALTH_CAP);
        for (MobData.Def d : MobData.all().values()) register(d);
        Obj monsters = Rules.get().obj("MONSTERS");
        for (String key : Rules.get().strings("MONSTER_ORDER")) {
            EntityType<? extends BedrockMob> type = TYPES.get(Mmorpg.NS + ":" + key);
            Obj m = monsters.objOrNull(key);
            if (type == null || m == null) continue;
            String name = m.str("name") + " 소환 (Lv." + (int) m.num("level") + ")";
            ResourceKey<Item> eggKey = ResourceKey.create(Registries.ITEM, Mmorpg.rpg(key + "_spawn_egg"));
            Item egg = Registry.register(BuiltInRegistries.ITEM, eggKey, new EggItem(new Item.Properties().spawnEgg(type).setId(eggKey), name));
            EGGS.put(key, egg);
        }
        CreativeModeTabEvents.modifyOutputEvent(GearItems.TAB).register(output -> EGGS.values().forEach(output::accept));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output -> EGGS.values().forEach(output::accept));
    }

    private static void register(MobData.Def d) {
        Identifier id = Identifier.parse(d.id());
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id);
        EntityType.Builder<? extends BedrockMob> b;
        // 0.50.0 티르빙 망자의 각성의 아군 전사 (드라우그 모델 · 보랏빛 — 스킬이 움직임)
        // 0.51.0 네크로맨서 의 망자 선원도 같은 몹 (독초록 · 뼈색 — job.NecroCrew 가 움직임)
        // 2026-11-07 정령 궁수 와일드 헌트의 늑대 정령도 같은 몹 (서리 늑대 모델 · 정령빛 — job.SpiritWolves 가 움직임)
        // 2026-11-11 불의 정령 샐러맨더도 같은 몹 (rune.RuneSpirit 가 움직임)
        // 2026-11-12 룬 스킬의 3D 몹 (매 · 야수왕 · 운디네 · 실프 · 노움 · 정령왕 — rune.RuneMob)
        if (TyrfingWarrior.isAllyId(d.id()))
            b = EntityType.Builder.<TyrfingWarrior>of(TyrfingWarrior::new, MobCategory.MISC);
        // 2026-11-06 피에로의 소환물 (깜짝 상자 · 광대 인형 — 몬스터가 노리고 때림, job.PierrotSummons 가 움직임)
        else if (PierrotSummon.BOX.equals(d.id()) || PierrotSummon.DOLL.equals(d.id())) b = EntityType.Builder.<PierrotSummon>of(PierrotSummon::new, MobCategory.MISC);
        else if (d.monster()) b = EntityType.Builder.<RpgMonster>of(RpgMonster::new, MobCategory.MONSTER);
        else if (d.mount()) b = EntityType.Builder.<RpgMount>of(RpgMount::new, MobCategory.MISC);
        else if (d.family("rpg_boss") || d.id().contains("decoy_")) b = EntityType.Builder.<RpgBoss>of(RpgBoss::new, MobCategory.MONSTER);
        else b = EntityType.Builder.<RpgProp>of(RpgProp::new, MobCategory.MISC);
        b.sized(Math.max(0.01F, d.width()), Math.max(0.01F, d.height())).noLootTable();
        if (d.monster()) b.clientTrackingRange(8);
        else if (d.mount()) {
            // 탈것: 탄 사람 자리 = 행동 팩 자리 + 자바 높이 보정 (mounts.json seatLift). 청크에는 저장하지 않음 (RpgMount.shouldBeSaved —
            // noSave 로 하면 서버가 탈 수 없는 엔티티로 봄: Entity.startRiding 이 "저장할 수 없는 탈것" 을 거절)
            double[] seat = d.seat();
            b.clientTrackingRange(10).updateInterval(2)
                    .passengerAttachments(new net.minecraft.world.phys.Vec3(seat[0], seat[1] + seatLift(d.id()), seat[2]));
        } else b.clientTrackingRange(10).updateInterval(1); // 보스 · 소품은 스크립트가 틱마다 옮기기도 함 (헤엄 · 날기 · 촉수)
        if (d.fireImmune()) b.fireImmune();
        EntityType<? extends BedrockMob> type = Registry.register(BuiltInRegistries.ENTITY_TYPE, key, b.build(key));
        FabricDefaultAttributeRegistry.register(type, attributes(d));
        TYPES.put(d.id(), type);
    }

    /** 탈것 자리의 자바 높이 보정 (탄 사람의 엉덩이가 안장 위에 오게 — mounts.json 의 그 엔티티 seatLift, 없으면 {@link #SEAT_LIFT}) */
    static double seatLift(String entityId) {
        mmorpg.fabric.mount.MountDefs.Def m = mmorpg.fabric.mount.MountDefs.byEntity(entityId);
        return m != null && m.seatLift() != null ? m.seatLift() : SEAT_LIFT;
    }

    /**
     * 베드락 자리 → 자바 자리 높이 보정 (칸): 베드락은 자리 (seats position) 에 탄 사람의 몸 중심을 두고, 자바는 플레이어 발 + 0.6 을 둠
     * (플레이어 vehicle 붙는 점). 다이어울프: 안장 윗면 1.75칸 = 자리 1.52 + 0.13 + 자바 엉덩이 (발 위 0.7 − 0.6 = 0.1)
     */
    public static final double SEAT_LIFT = 0.13;

    /**
     * 2026-12-24 처음 최대 체력: 몬스터는 규칙 MONSTERS 의 hp (레벨 계수 · 일반 몬스터 ×1.5 — core Rules 가 바꾼 값, 엔티티 정의와 예전 값이 같음),
     * 그 밖은 엔티티 정의 그대로 (보스 · 소품은 Bosses 가 나올 때 맞춤)
     */
    static double healthOf(MobData.Def d) {
        if (d.id() != null && d.id().startsWith("rpg:")) {
            mmorpg.core.Obj mons = mmorpg.core.Rules.get().root().objOrNull("MONSTERS");
            mmorpg.core.Obj m = mons == null ? null : mons.objOrNull(d.id().substring(4));
            if (m != null && m.has("hp") && m.has("level")) return m.num("hp");
        }
        return d.health();
    }

    /** 기본 속성 (최대 체력 · 이동 · 따라오는 거리 · 밀치기 저항 · 크기, 탈것은 뛰는 힘 · 걸어 오르는 높이) */
    static AttributeSupplier.Builder attributes(MobData.Def d) {
        AttributeSupplier.Builder b = Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, Math.min(MAX_HEALTH_CAP, Math.max(1, healthOf(d))))
                .add(Attributes.MOVEMENT_SPEED, d.movement())
                .add(Attributes.FOLLOW_RANGE, d.follow())
                .add(Attributes.KNOCKBACK_RESISTANCE, d.knockback())
                .add(Attributes.ATTACK_DAMAGE, 1)
                .add(Attributes.SCALE, Math.max(0.0625, Math.min(16, d.scale())));
        if (d.mount()) {
            if (d.jumpStrength() > 0) b.add(Attributes.JUMP_STRENGTH, d.jumpStrength());
            b.add(Attributes.STEP_HEIGHT, d.stepHeight());
        }
        return b;
    }

    /** ID (rpg:troll) → 엔티티 종류 (없으면 null) */
    public static EntityType<? extends BedrockMob> type(String id) {
        return TYPES.get(id.indexOf(':') < 0 ? Mmorpg.NS + ":" + id : id);
    }

    /** 모든 종류 (ID → 종류) */
    public static Map<String, EntityType<? extends BedrockMob>> types() {
        return Collections.unmodifiableMap(TYPES);
    }

    /** 몬스터 소환 알 (키 → 아이템) */
    public static Map<String, Item> eggs() {
        return Collections.unmodifiableMap(EGGS);
    }

    /** 소환 알 (이름은 애드온 그대로) */
    static final class EggItem extends SpawnEggItem {
        private final String name;

        EggItem(Item.Properties properties, String name) {
            super(properties);
            this.name = name;
        }

        @Override
        public Component getName(ItemStack stack) {
            return Component.literal(name);
        }
    }
}
