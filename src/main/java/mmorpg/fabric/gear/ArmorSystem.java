package mmorpg.fabric.gear;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.DoubleSupplier;
import mmorpg.core.ArmorGear;
import mmorpg.core.Armor;
import mmorpg.fabric.BedrockText;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.RpgStats;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.quest.Loot;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.stattree.StatTrees;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * 입은 갑옷 (0.5초마다 — 2026-12-04 갑옷 개편, core.ArmorGear): 요구 레벨 (섬 레벨) 이 모자란 부위는 벗겨 가방으로 (가득 차면 발밑), 나머지 부위의 주옵션 · 부옵션 합을
 * 실제 능력에. 크리에이티브 · 관전은 벗기지 않음 (보너스도 없음), 다른 부위 칸에 들어간 갑옷 (명령어로 넣은 것) 은 보너스 없음.
 * <ul>
 *   <li>공격력 % · 치명타 확률 · 치명타 피해 · 체력 · 이동 속도 · 재사용 대기 감소 · 룬 피해 → 스탯 트리 · 장신구 합에 더함 (StatTrees.extra — 같은 상한)</li>
 *   <li>마력 → 스탯 보너스 (RpgStats.setBonus — 예전 갑옷 스탯 보너스 자리), 체력 % → 최대 체력 배율 (RpgHealth.maxHpMult), 공격력 (깡) → 무기 공격력 (RpgCombat.flatAtk),
 *       공격 속도 → RpgCombat.attackSpeed, 드랍 확률 · 경험치 → Loot.dropMult · xpMult, 레이드 드랍 → Bosses.raidMult</li>
 *   <li>방어력 = 기본 방어력 합 + 방어력 (깡), × (1 + 방어력 %) → 받는 피해 감소 (LivingEntityMixin — 예전 바닐라 방어 점수 대신), HUD 의 방어 숫자</li>
 *   <li>2026-12-10 새 주옵션: 평타 피해 → RpgCombat.basicMult, 직업 스킬 피해 → Kit.skillMult, 보스 피해 · 일반 몬스터 피해 → RpgCombat.pairMult ({@link #foeMult}),
 *       치유량 → RpgHealth.healMult ({@link #healMultFor} — 주는 사람의 것), 원소 반응 피해 → ElementSystem.reactMult, 실버 획득량 → Monsters.silverMult,
 *       흡혈 · 체력 재생 · 보호막 · 가시 · 회피 → {@link ArmorPowers} (때를 재는 것)</li>
 *   <li>초월 특수 능력 → {@link ArmorPowers}</li>
 *   <li>예전 갑옷 ({@link LegacyArmorItem}) 은 눈에 띄면 새 갑옷으로 (접속 · 2초마다 가방 · 입은 칸 · 엔더 상자 — 2026-12-11 분해해도 골드 없음 표시)</li>
 *   <li>2026-12-11 몬스터 드랍 = 장비 큐브 ({@link GearCubes#drop} — 예전에는 갑옷이 바로 나옴), 큐브를 열면 갑옷 ({@link GearCubes#open})</li>
 * </ul>
 */
public final class ArmorSystem {
    private ArmorSystem() {}

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] PIECES = {"helmet", "chest", "legs", "boots"};
    /** 스탯 트리 · 장신구 합에 더하는 갑옷 스탯 (갑옷 스탯 → 스탯 트리 보너스 종류) */
    private static final Map<String, String> TREE_KINDS = Map.of("atk", "atk", "crit", "crit", "critDmg", "critDmg", "hp", "hp", "speed", "speed", "cdr", "cdr", "rune", "rune",
            "matk", "matk"); // 2026-12-05 스탯 역할 2판: 마력 컨셉 주옵션 = 마력 % (예전 마력 스탯)

    /** 사람마다 입은 갑옷의 합 */
    record State(List<ArmorGear.Worn> worn, Map<String, Double> totals, double defense, Map<String, Integer> abilities, String key) {
        static final State EMPTY = new State(List.of(), Map.of(), 0, Map.of(), "");

        double total(String kind) {
            Double v = totals.get(kind);
            return v == null ? 0 : v;
        }
    }

    private static final Map<UUID, State> STATE = new ConcurrentHashMap<>();
    /** 시험이 정할 수 있는 난수 (몬스터 갑옷 드랍 · 예전 갑옷 부옵션 — 0 이상 1 미만) */
    public static DoubleSupplier rand = Math::random;
    private static boolean hooked;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (Tasks.now() % 10 == 0) tick(server);
            if (Tasks.now() % 40 == 20) for (ServerPlayer sp : server.getPlayerList().getPlayers()) convertLegacy(sp, sp.getInventory(), false);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer sp = handler.player;
            convertLegacy(sp, sp.getInventory(), true);
            convertLegacy(sp, sp.getEnderChestInventory(), true);
            armorTick(sp);
        });
        mmorpg.fabric.RpgLeave.register((handler, server) -> {
            STATE.remove(handler.player.getUUID());
            ArmorPowers.forget(handler.player.getUUID());
        });
        // 다른 기능 (장신구 · 아티팩트 · 직업 · 룬) 이 훅을 다 단 뒤에 이어 붙임 (서버를 처음 켤 때 한 번)
        ServerLifecycleEvents.SERVER_STARTING.register(server -> hook());
        ArmorPowers.init();
        GearCubes.init();
        CubeAuto.init(); // 2026-12-12 큐브 자동분해 단계 (화면 아래 표시 + 키 · 장비 분해 창 · /자동분해)
        WeaponPowers.init(); // 2026-12-11 무기 컨셉: 초월 컨셉 무기의 특수 능력 (2026-12-30 미스틸테인 「맹세하지 않은 가지」)
        Equipment.init(); // 2026-12-23 장비 칸 (무기 = 핫바 9번 · 무기 · 갑옷은 메뉴 장비 쪽에서만 — 모드 없는 클라이언트)
        GearAdmin.init(); // 2026-12-23 운영자 장비 꺼내기 창 (/장비꺼내기) · 부옵션 명령어 (/부옵션)
    }

    /** 훅을 이어 붙임 (한 번만) */
    static synchronized void hook() {
        if (hooked || !ArmorGear.enabled()) return;
        hooked = true;
        java.util.function.Function<ServerPlayer, Map<String, Double>> prevExtra = StatTrees.extra;
        StatTrees.extra = sp -> {
            Map<String, Double> a = prevExtra.apply(sp);
            Map<String, Double> b = treeExtras(sp);
            if (b.isEmpty()) return a;
            Map<String, Double> out = new LinkedHashMap<>(a);
            for (Map.Entry<String, Double> e : b.entrySet()) out.merge(e.getKey(), e.getValue(), Double::sum);
            return out;
        };
        java.util.function.ToDoubleFunction<ServerPlayer> hp = RpgHealth.maxHpMult;
        RpgHealth.maxHpMult = sp -> hp.applyAsDouble(sp) * (1 + total(sp, "hpPct") / 100) * (1 - ArmorPowers.hpCut(sp) / 100);
        java.util.function.ToDoubleFunction<ServerPlayer> flat = RpgCombat.flatAtk;
        // 2026-12-24 깡 공격력 = 적힌 값 × 내 최고 레벨의 계수 (LevelScale — 무기 공격력과 같은 크기)
        RpgCombat.flatAtk = sp -> flat.applyAsDouble(sp) + total(sp, "atkFlat") * mmorpg.core.LevelScale.of(mmorpg.fabric.RpgData.of(sp).lvmax());
        java.util.function.ToDoubleFunction<ServerPlayer> as = RpgCombat.attackSpeed;
        RpgCombat.attackSpeed = sp -> as.applyAsDouble(sp) * (1 + (total(sp, "aspd") + ArmorPowers.aspd(sp)) / 100);
        java.util.function.ToDoubleFunction<ServerPlayer> drop = Loot.dropMult;
        Loot.dropMult = sp -> drop.applyAsDouble(sp) * (1 + total(sp, "drop") / 100);
        java.util.function.ToDoubleFunction<ServerPlayer> xp = Loot.xpMult;
        Loot.xpMult = sp -> xp.applyAsDouble(sp) * (1 + total(sp, "exp") / 100);
        java.util.function.ToDoubleFunction<ServerPlayer> raid = mmorpg.fabric.boss.Bosses.raidMult;
        mmorpg.fabric.boss.Bosses.raidMult = sp -> raid.applyAsDouble(sp) * (1 + total(sp, "raid") / 100);
        java.util.function.ToDoubleFunction<ServerPlayer> reroll = mmorpg.fabric.boss.Bosses.rerollChance;
        mmorpg.fabric.boss.Bosses.rerollChance = sp -> reroll.applyAsDouble(sp) + ArmorPowers.rerollChance(sp);
        mmorpg.fabric.boss.Bosses.cubeGift = GearCubes::bossCubes; // 2026-12-23 보스 처치 보상의 장비 큐브 (loot.cubes)
        Loot.KillHook kill = Loot.killHook;
        Loot.killHook = (sp, dead, key) -> {
            kill.accept(sp, dead, key);
            ArmorPowers.onKill(sp, dead, key);
            GearCubes.drop(sp, dead, key); // 2026-12-11 몬스터 드랍 = 그 섬의 장비 큐브
        };
        // 2026-12-10 새 주옵션 (컨셉 25 — 타격 · 기예 · 토벌 · 사냥 · 회피 · 치유 · 가시 · 원소 · 재물, 걸린 능력 값은 ArmorPowers)
        java.util.function.ToDoubleBiFunction<ServerPlayer, mmorpg.core.Weapon> basic = RpgCombat.basicMult;
        RpgCombat.basicMult = (sp, w) -> basic.applyAsDouble(sp, w) * (1 + (total(sp, "basic") + ArmorPowers.basic(sp)) / 100);
        java.util.function.ToDoubleFunction<ServerPlayer> skill = mmorpg.fabric.skill.Kit.skillMult;
        mmorpg.fabric.skill.Kit.skillMult = sp -> skill.applyAsDouble(sp) * (1 + (total(sp, "skill") + ArmorPowers.skill(sp)) / 100);
        java.util.function.ToDoubleBiFunction<ServerPlayer, LivingEntity> pair = RpgCombat.pairMult;
        RpgCombat.pairMult = (sp, e) -> pair.applyAsDouble(sp, e) * foeMult(sp, e);
        RpgHealth.Dodge dodge = RpgHealth.dodge;
        RpgHealth.dodge = (sp, src, amount) -> dodge.dodge(sp, src, amount) || ArmorPowers.dodge(sp, src, amount);
        java.util.function.ToDoubleFunction<ServerPlayer> heal = RpgHealth.healMult;
        RpgHealth.healMult = target -> heal.applyAsDouble(target) * healMultFor(target);
        RpgHealth.TakenHook taken = RpgHealth.takenHook;
        RpgHealth.takenHook = (sp, src, amount) -> {
            taken.taken(sp, src, amount);
            ArmorPowers.onTaken(sp, src, amount);
        };
        java.util.function.ToDoubleFunction<ServerPlayer> react = mmorpg.fabric.job.ElementSystem.reactMult;
        mmorpg.fabric.job.ElementSystem.reactMult = sp -> react.applyAsDouble(sp) * (1 + total(sp, "elem") / 100);
        java.util.function.Consumer<ServerPlayer> reacted = mmorpg.fabric.job.ElementSystem.reactHook;
        mmorpg.fabric.job.ElementSystem.reactHook = sp -> {
            reacted.accept(sp);
            ArmorPowers.onReact(sp);
        };
        java.util.function.ToDoubleFunction<ServerPlayer> silver = mmorpg.fabric.mob.Monsters.silverMult;
        mmorpg.fabric.mob.Monsters.silverMult = sp -> silver.applyAsDouble(sp) * silverMultFor(sp);
    }

    /** 보스 · 보스 소품인지 (「토벌」 — 아니면 일반 몬스터 「사냥」) */
    public static boolean isBoss(LivingEntity e) {
        return e != null && (mmorpg.fabric.job.JobKit.isBoss(e) || mmorpg.fabric.boss.Bosses.isBossEntity(e));
    }

    /**
     * 2026-12-10 맞는 쪽에 따른 피해 배율 (RpgCombat.pairMult): 보스 · 보스 소품 = 1 + (보스 피해 + 「거인 사냥」) %, 그 밖의 생명체 (플레이어 빼고) = 1 + (일반 몬스터 피해 +
     * 「학살」) %
     */
    public static double foeMult(ServerPlayer sp, LivingEntity e) {
        if (sp == null || e == null || e == sp || e instanceof net.minecraft.world.entity.player.Player) return 1;
        double pct = isBoss(e) ? total(sp, "boss") + ArmorPowers.boss(sp) : total(sp, "mob") + ArmorPowers.mob(sp);
        return pct > 0 ? 1 + pct / 100 : 1;
    }

    /**
     * 2026-12-10 회복량 배율 (RpgHealth.healMult — target 이 받는 회복): 주는 사람 (지금 효과를 주는 사람 Tasks.actor — 직업 스킬 · 룬을 쓰는 동안, 없으면 받는 사람 자신) 의
     * 1 + (치유량 + 「구원」) %
     */
    public static double healMultFor(ServerPlayer target) {
        if (target == null) return 1;
        ServerPlayer giver = target;
        int id = Tasks.actor();
        if (id > 0 && target.level() instanceof ServerLevel level && level.getEntity(id) instanceof ServerPlayer by) giver = by;
        double pct = total(giver, "heal") + ArmorPowers.healMore(giver, target);
        return pct > 0 ? 1 + pct / 100 : 1;
    }

    /** 2026-12-10 실버 수 배율 (Monsters.silverMult): 1 + 실버 획득량 %, × 「황금 손」 (확률로 2) */
    static double silverMultFor(ServerPlayer sp) {
        if (sp == null) return 1;
        return (1 + total(sp, "silver") / 100) * ArmorPowers.silverBonus(sp);
    }

    // ------------------------------------------------------------ 입은 것

    private static void tick(MinecraftServer server) {
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            armorTick(sp);
            ArmorPowers.tick(sp);
        }
    }

    /** 이 사람의 입은 갑옷을 확인 (요구 레벨 · 합) */
    public static void armorTick(ServerPlayer sp) {
        if (sp.isRemoved()) return;
        hook();
        boolean enforce = RpgHealth.isRpgMode(sp);
        List<ArmorGear.Worn> worn = new ArrayList<>();
        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack item = sp.getItemBySlot(SLOTS[i]);
            if (item.getItem() instanceof LegacyArmorItem) {
                ItemStack now = convert(item);
                if (!now.isEmpty()) {
                    sp.setItemSlot(SLOTS[i], now);
                    item = now;
                }
            }
            ArmorGear.Worn w = ArmorData.worn(item);
            if (w == null || !w.def().piece().equals(PIECES[i])) continue;
            List<String> lack = ArmorGear.lack(w.def(), RpgCombat.reqLevelOf(sp));
            if (!lack.isEmpty()) {
                if (enforce) takeOff(sp, SLOTS[i], item, w, lack);
                continue;
            }
            if (enforce) worn.add(w);
        }
        Map<String, Double> totals = ArmorGear.totals(worn);
        // 2026-12-11 무기 컨셉: 오른손에 든 컨셉 무기의 주옵션 · 부옵션을 같은 합에 (갑옷과 같은 스탯 이름 — 쓸 수 없는 무기 (요구 레벨) 는 빼고).
        // 아직 부옵션을 굴리지 않은 무기 (명령어로 준 것 등) 는 처음 들 때 굴림. 2026-12-23 장비 칸 (모드 없는 클라이언트): 손에 든 것 대신 장착한 무기 (핫바 9번 — Equipment)
        ItemStack held = Equipment.weaponStack(sp);
        mmorpg.core.Weapon heldWeapon = enforce ? WeaponData.concept(held) : null;
        // 2026-12-23 직업 무기가 아니면 (쓸 수 없음) 옵션도 없음
        if (heldWeapon != null && mmorpg.fabric.RpgCombat.levelLackOf(sp, heldWeapon).isEmpty() && mmorpg.fabric.job.JobSystem.weaponAllowed(sp, heldWeapon)) {
            WeaponData.fresh(held);
            for (Map.Entry<String, Double> e : WeaponData.totals(held).entrySet()) totals.merge(e.getKey(), e.getValue(), Double::sum);
            totals.replaceAll((k, v) -> ArmorGear.round1(v));
        }
        double defense = ArmorGear.defenseTotal(worn, totals);
        Map<String, Integer> abilities = ArmorGear.abilityPieces(worn);
        // 2026-12-23 완드 · 홀 = 마력 +N (core MagicWeapons — 사용자 "완드에 공격력 말고 마력 깡스탯으로 바꾸자 홀도 똑같이"): 장착한 무기 (레벨이 되는 것) 의 마력을
        // 스탯 보너스에 (스탯 창 마력 · 마법 평타) — 직업 스킬 위력에서는 뺌 (RpgStats.skillStats). 강화만 바꿔도 다시 셈 (key)
        mmorpg.core.Weapon magic = enforce ? mmorpg.fabric.RpgCombat.weaponOf(held) : null;
        int weaponInt = magic != null && mmorpg.fabric.RpgCombat.levelLackOf(sp, magic).isEmpty() && mmorpg.fabric.job.JobSystem.weaponAllowed(sp, magic)
                ? mmorpg.core.MagicWeapons.weaponInt(magic, WeaponEnhance.of(held)) : 0;
        String key = totals + "|" + Math.round(defense * 10) + "|" + abilities + "|" + weaponInt;
        State prev = STATE.getOrDefault(sp.getUUID(), State.EMPTY);
        if (key.equals(prev.key())) return;
        STATE.put(sp.getUUID(), new State(List.copyOf(worn), Map.copyOf(totals), defense, Map.copyOf(abilities), key));
        ArmorPowers.update(sp, abilities);
        if (!abilities.equals(prev.abilities()) && mmorpg.fabric.vanilla.VanillaClients.isVanilla(sp)) {
            // 설명의 단계 값 (지금 입은 같은 능력 부위 수만 밝게) 은 모드 없는 클라이언트에게 서버가 만든 글 — 가방을 다시 보내 새 글로
            sp.inventoryMenu.sendAllDataToRemote();
            if (sp.containerMenu != sp.inventoryMenu) sp.containerMenu.sendAllDataToRemote();
        }
        // 마력 → 스탯 보너스 (최대 체력 · 무기 피해 · 룬 위력에), 나머지 (스탯 트리 쪽 · 체력 % · 이동 속도) 는 다시 셈 — 갑옷을 바꿔 입어도 체력 비율 그대로
        Map<String, Double> stat = new HashMap<>();
        if (totals.getOrDefault("int", 0.0) > 0) stat.put("int", totals.get("int"));
        if (weaponInt > 0) stat.merge("int", (double) weaponInt, Double::sum);
        RpgStats.setWeaponInt(sp, weaponInt);
        RpgStats.setBonus(sp, stat);
        StatTrees.extraChanged(sp, true);
    }

    /** 벗겨서 가방으로 (가득 차면 발밑) */
    private static void takeOff(ServerPlayer sp, EquipmentSlot slot, ItemStack item, ArmorGear.Worn w, List<String> lack) {
        ItemStack copy = item.copy();
        sp.setItemSlot(slot, ItemStack.EMPTY);
        if (!sp.getItemBySlot(slot).isEmpty()) return;
        Notify.give(sp, copy);
        Notify.notify(sp, "§c" + ArmorGear.name(w.def(), w.grade(), w.enh(), false) + "§c: " + String.join(" · ", lack) + " 필요 §7- 벗겼습니다", 50);
        Notify.sound(sp, SoundEvents.VILLAGER_NO, 0.6F, 1F);
    }

    static State state(ServerPlayer sp) {
        return sp == null ? State.EMPTY : STATE.getOrDefault(sp.getUUID(), State.EMPTY);
    }

    /** 입은 갑옷의 그 스탯 합 (주옵션 + 부옵션 — 없으면 0) */
    public static double total(ServerPlayer sp, String kind) {
        return state(sp).total(kind);
    }

    /** 입은 갑옷의 스탯 합 모두 (스탯 창 · 시험) */
    public static Map<String, Double> totals(ServerPlayer sp) {
        return state(sp).totals();
    }

    /** 입은 초월 부위 가운데 그 컨셉 (특수 능력) 수 — 설명의 단계 값 (0.5초마다 고친 것 · 바뀌지 않는 묶음이라 보내는 스레드에서 읽어도 됨) */
    public static int abilityPieces(ServerPlayer sp, String concept) {
        Integer n = state(sp).abilities().get(concept);
        return n == null ? 0 : n;
    }

    /** 입은 갑옷 (0.5초마다 고친 것) */
    public static List<ArmorGear.Worn> worn(ServerPlayer sp) {
        return state(sp).worn();
    }

    /** 방어력 (HUD · 전투력) */
    public static double defense(ServerPlayer sp) {
        return state(sp).defense();
    }

    /** 받는 피해 감소 (0 ~ 1): 방어력 (ArmorGear.reduction) 과 초월 「철벽」 (· 2026-12-10 「바람막이」 · 「수정 갑주」 — ArmorPowers.defCut 의 합) 을 곱으로 */
    public static double reduction(ServerPlayer sp) {
        double r = ArmorGear.reduction(defense(sp));
        double wall = Math.min(0.9, ArmorPowers.defCut(sp) / 100);
        return 1 - (1 - r) * (1 - wall);
    }

    /** 스탯 트리 · 장신구 합에 더할 것 (갑옷 주옵션 · 부옵션 + 초월 특수 능력의 걸린 버프) */
    static Map<String, Double> treeExtras(ServerPlayer sp) {
        State st = state(sp);
        Map<String, Double> out = new LinkedHashMap<>();
        for (Map.Entry<String, Double> e : st.totals().entrySet()) {
            String k = TREE_KINDS.get(e.getKey());
            if (k != null && e.getValue() != 0) out.merge(k, e.getValue(), Double::sum);
        }
        for (Map.Entry<String, Double> e : ArmorPowers.extras(sp).entrySet()) out.merge(e.getKey(), e.getValue(), Double::sum);
        return out;
    }

    // ------------------------------------------------------------ 예전 갑옷 → 새 갑옷

    /** 예전 갑옷 하나를 새 갑옷으로 (예전 갑옷이 아니거나 바꿀 수 없으면 빈 아이템) */
    public static ItemStack convert(ItemStack old) {
        if (old == null || !(old.getItem() instanceof LegacyArmorItem l)) return ItemStack.EMPTY;
        Armor.Piece p = l.piece();
        String grade = p.grade().id();
        ArmorGear.Def d = ArmorGear.legacyDef(p.type(), p.level(), p.piece(), grade); // 2026-12-10 같은 계열의 그 등급 세트
        if (d == null) return ItemStack.EMPTY;
        return ArmorData.markNoGold(ArmorData.roll(d, grade, rand)); // 2026-12-11 예전 갑옷에서 바뀐 것은 분해 골드 없음
    }

    /** 이 칸들의 예전 갑옷을 새 갑옷으로 (바꾼 수 — 알림은 바꾼 것이 있을 때 한 번) */
    public static int convertLegacy(ServerPlayer sp, Container c, boolean quiet) {
        if (sp == null || c == null) return 0;
        int n = 0;
        List<String> names = new ArrayList<>();
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (!(s.getItem() instanceof LegacyArmorItem)) continue;
            ItemStack now = convert(s);
            if (now.isEmpty()) continue;
            c.setItem(i, now);
            n++;
            if (names.size() < 4) names.add(BedrockText.toJava(now.getHoverName().getString()));
        }
        if (n > 0) {
            c.setChanged();
            sp.sendSystemMessage(Component.literal(BedrockText.toJava("§e[갑옷 개편] §f예전 갑옷 " + n + "개를 새 갑옷으로 바꿨습니다 §7(" + String.join(", ", names)
                    + (n > names.size() ? " …" : "") + ")")));
            if (!quiet) Notify.sound(sp, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.7F, 1.2F);
        }
        return n;
    }

    // ------------------------------------------------------------ 섬 · 등급 색 (장비 큐브 GearCubes 가 씀)

    /** 섬 맵의 이 자리의 섬 ID (섬 맵 세계가 아니거나 섬 밖이면 null) */
    public static String fieldIslandAt(ServerLevel level, Vec3 at) {
        if (level == null || at == null || !mmorpg.fabric.field.FieldWorld.isField(level)) return null;
        mmorpg.core.field.FieldPlan plan = mmorpg.core.field.FieldPlan.get();
        String best = null;
        double bestR = 1.25;
        for (mmorpg.core.field.FieldPlan.Island i : plan.islands) {
            double dx = at.x - i.x();
            double dz = at.z - i.z();
            double r = Math.sqrt(dx * dx + dz * dz) / Math.max(1, i.radius());
            if (r < bestR) {
                bestR = r;
                best = i.id();
            }
        }
        return best;
    }

    /** 등급 색 빛기둥 (영웅 이상은 크게 · 소리) */
    static void dropFx(ServerLevel level, Vec3 at, String grade) {
        double[] rgb = gradeRgb(grade);
        boolean big = ArmorGear.announces(grade);
        double h = big ? 3.2 : 1.6;
        SkillFx.fx(level, "rpg:arrow_shot", V.up(at, h), mmorpg.fabric.skill.Opt.of("dir", V.UP, "speed", 0.0, "size", h, "thick", big ? 0.45 : 0.24, "life", big ? 1.6 : 1.0,
                "color", rgb, "alpha", 0.9));
        SkillFx.fx(level, "rpg:arrow_shot", V.up(at, h), mmorpg.fabric.skill.Opt.of("dir", V.UP, "speed", 0.0, "size", h * 0.96, "thick", 0.08, "life", big ? 1.4 : 0.9,
                "color", SkillFx.WHITE, "alpha", 0.95));
        SkillFx.sparks(level, V.up(at, 0.6), rgb, big ? 16 : 6, big ? 4 : 2.5);
        if (big) {
            SkillFx.burst(level, V.up(at, 0.8), rgb, 1.6, 0.5);
            SkillFx.play(level, "ui.toast.challenge_complete", at, 1.2, 0.8);
        } else {
            SkillFx.play(level, "block.amethyst_block.chime", at, 1.4, 0.9);
        }
    }

    /** 등급 색 (0 ~ 1 — 일반 흰 · 희귀 파랑 · 고귀 보라 · 영웅 주황 · 초월 빨강) */
    static double[] gradeRgb(String grade) {
        return switch (grade) {
            case "rare" -> new double[] {0.35, 0.6, 1.0};
            case "noble" -> new double[] {0.75, 0.4, 1.0};
            case "hero" -> new double[] {1.0, 0.62, 0.15};
            case "transcend" -> new double[] {1.0, 0.22, 0.22};
            default -> new double[] {0.95, 0.95, 0.95};
        };
    }

    /** 시험 · 명령어: 입은 갑옷을 바로 다시 셈 */
    public static void refresh(ServerPlayer sp) {
        STATE.remove(sp.getUUID());
        armorTick(sp);
    }

    /** 시험용: 기록을 지움 */
    public static void forget(UUID id) {
        STATE.remove(id);
        ArmorPowers.forget(id);
    }

    /** 시험 · 다른 기능용: 갑옷 이름 (자바 서식) */
    public static String nameOf(ArmorGear.Worn w) {
        return BedrockText.toJava(ArmorGear.name(w.def(), w.grade(), w.enh(), false));
    }
}
