package mmorpg.fabric.quest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.fabric.BedrockText;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.gear.GearItems;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * 몬스터 전리품 · 경험치 · 잡은 사람 (loot.js — 몬스터가 죽으면 5단계 몬스터 (mob.Monsters) 가 lootOnDeath 를 부름).
 * 경험치: 구슬 대신 잡은 사람에게 바로 (몸 자리에 "+N 경험치" · 플레이어 쪽으로 날아가는 연두 빛 · 구슬 소리), 최고 레벨이 xpUntil 이상이면 0 —
 * 몬스터마다 채팅으로 한 번 알림 (10분에 한 번, 추천 사냥과 함께). 전리품: MONSTER_DROPS 의 확률로 1개가 몸 자리에 (짧은 빛기둥 · 반짝이 · 소리).
 * 잡은 플레이어 (killCredit): 마지막 피해를 준 것이 플레이어면 그 사람, 불에 타거나 떨어져 죽거나 다른 몹이 마무리하면 CREDIT_TICKS (10초) 안에
 * 마지막으로 때린 플레이어 (noteHit — 자바는 모든 생명체의 피해에서 적음). 퀘스트 처치 수도 같은 사람에게.
 * 자바는 다시 태어나면 플레이어 객체가 바뀌어서 때린 사람을 UUID 로 적고 그때의 플레이어를 찾음.
 */
public final class Loot {
    private Loot() {}

    private static final Rules R = Rules.get();
    private static final Obj MONSTERS = R.obj("MONSTERS");
    private static final Obj MONSTER_DROPS = R.obj("MONSTER_DROPS");

    /** 때린 엔티티가 없는 죽음 (불 · 떨어짐) 을 마지막으로 때린 플레이어가 잡은 것으로 치는 시간 (10초) */
    public static final int CREDIT_TICKS = 200;
    /** 확률 (시험이 바꿈 — loot.js setLootRandom) */
    public static DoubleSupplier rand = Math::random;
    /** 탈것에 탄 동안은 잡을 수 없음 (riding.js isMounted — 6단계 탈것이 채움) */
    public static Predicate<ServerPlayer> mounted = sp -> false;

    private record Hit(UUID player, long tick) {}

    /** 몬스터 UUID → 마지막으로 때린 플레이어 · 틱 */
    private static final Map<UUID, Hit> LAST_HIT = new HashMap<>();

    /** 전리품 아이템 ID → 몬스터 키 (몬스터 순서) */
    private static final Map<String, String> BY_ITEM;

    static {
        Map<String, String> m = new LinkedHashMap<>();
        for (String k : R.strings("MONSTER_ORDER")) {
            Obj d = MONSTER_DROPS.objOrNull(k);
            if (d != null) m.put(d.str("item"), k);
        }
        BY_ITEM = m;
    }

    /** 플레이어가 몬스터를 때림 (monsters.js 의 entityHurt — 자바는 QuestSystem 이 피해 뒤 이벤트에서) */
    public static void noteHit(Entity entity, ServerPlayer player) {
        if (entity == null || player == null) return;
        long now = Tasks.now();
        LAST_HIT.put(entity.getUUID(), new Hit(player.getUUID(), now));
        if (LAST_HIT.size() > 256) LAST_HIT.values().removeIf(h -> now - h.tick() > CREDIT_TICKS);
    }

    /**
     * 이 죽음을 누가 잡았는지 (경험치 · 전리품 · 퀘스트 처치 수): 마지막 피해를 준 플레이어, 아니면 CREDIT_TICKS 안에 마지막으로 때린 플레이어.
     * 탈것에 탄 동안은 없음. 없으면 null
     */
    public static ServerPlayer killCredit(Entity dead, DamageSource source) {
        Entity k = source == null ? null : source.getEntity();
        if (k instanceof Player) return k instanceof ServerPlayer sp && !sp.isRemoved() && !mounted.test(sp) ? sp : null;
        if (dead == null) return null;
        Hit h = LAST_HIT.get(dead.getUUID());
        if (h == null || Tasks.now() - h.tick() > CREDIT_TICKS) return null;
        MinecraftServer server = dead.level().getServer();
        ServerPlayer p = server == null ? null : server.getPlayerList().getPlayer(h.player());
        return p != null && !p.isRemoved() && !mounted.test(p) ? p : null;
    }

    /** 전리품 아이템 ID 의 몬스터 키 (전리품이 아니면 null) */
    public static String dropKeyOf(String itemId) {
        return itemId == null ? null : BY_ITEM.get(itemId);
    }

    /** 전리품 아이템 ID 목록 (몬스터 순서) */
    public static List<String> dropItemIds() {
        return new ArrayList<>(BY_ITEM.keySet());
    }

    /** 전리품 (몬스터가 떨어뜨린 것 · 퀘스트 · 명령어 모두 이것 — 설명은 아이템이 그림, 1 ~ 64개) */
    public static ItemStack dropItem(String key, int amount) {
        Obj d = MONSTER_DROPS.objOrNull(key);
        Item it = d == null ? null : GearItems.byId(d.str("item"));
        return it == null ? ItemStack.EMPTY : new ItemStack(it, Math.max(1, Math.min(64, amount)));
    }

    /** 이 플레이어는 그 몬스터에게서 경험치를 못 받는지 (최고 레벨 ≥ xpUntil) */
    public static boolean xpCapped(ServerPlayer sp, String key) {
        Obj m = key == null ? null : MONSTERS.objOrNull(key);
        return m != null && m.num("xpUntil") > 0 && RpgCombat.reqLevelOf(sp) >= m.num("xpUntil");
    }

    /** 그 몬스터를 잡으면 받는 경험치 (못 받으면 0 — 0.24.2 최고 레벨이어도) */
    public static int monsterXp(ServerPlayer sp, String key) {
        Obj m = key == null ? null : MONSTERS.objOrNull(key);
        return m == null || xpCapped(sp, key) || mmorpg.core.Leveling.atMax(sp.experienceLevel) ? 0 : (int) m.num("xp");
    }

    /** 레벨에 맞는 몬스터 (몬스터 레벨 ≤ 내 레벨 + 2 중 가장 높은 것) — 추천 사냥 */
    public static String huntKind(double lv) {
        return QuestText.huntKind(lv);
    }

    // ------------------------------------------------------------ 죽음 (lootOnDeath)

    private static final double[] XP_COLOR = {0.65, 1.0, 0.32};
    /** 경험치 없음 알림: 같은 몬스터는 이 틱에 한 번 (10분) */
    private static final int NOTE_GAP = 12000;
    /** "플레이어|몬스터" → 마지막으로 알린 틱 */
    private static final Map<String, Long> NOTED = new HashMap<>();

    /**
     * 몬스터가 죽음 (monsters.js 의 entityDie): 잡은 플레이어 (killCredit) 가 있으면 경험치 + 전리품.
     * @param dead 몬스터 (몸은 쓰러지는 중 — 자리 · 차원만 씀)
     * @param key 몬스터 키 (MONSTERS)
     * @param killer 잡은 플레이어 (killCredit, 없으면 null)
     * @param height 몬스터 키 (연출 높이)
     */
    public static void lootOnDeath(Entity dead, String key, ServerPlayer killer, double height) {
        if (killer == null || killer.isRemoved() || dead == null || !(dead.level() instanceof ServerLevel level)) return;
        Vec3 at = dead.position();
        giveXp(killer, key, level, V.up(at, Math.max(0.6, height * 0.75)));
        rollDrop(key, level, at, killer);
        killHook.accept(killer, dead, key); // 2026-12-04 갑옷 (드랍 · 행운 · 깨달음 — ArmorSystem)
    }

    /** 2026-12-04 갑옷 옵션: 드랍 확률 배율 (1 = 그대로 — 몬스터 전리품 · 은화 · 갑옷 드랍), 경험치 배율 (1 = 그대로) */
    public static java.util.function.ToDoubleFunction<ServerPlayer> dropMult = sp -> 1;
    public static java.util.function.ToDoubleFunction<ServerPlayer> xpMult = sp -> 1;

    /** 2026-12-04 몬스터를 잡은 뒤 (경험치 · 전리품 다음): 잡은 사람 · 몬스터 · 몬스터 키 */
    public interface KillHook {
        void accept(ServerPlayer killer, Entity dead, String key);
    }

    public static KillHook killHook = (sp, dead, key) -> {};

    /** 경험치를 주거나 (연출), 못 받으면 알림 */
    static void giveXp(ServerPlayer sp, String key, ServerLevel level, Vec3 from) {
        int xp = monsterXp(sp, key);
        if (xp <= 0) {
            capNote(sp, key);
            return;
        }
        xp = Math.max(1, (int) Math.round(xp * Math.max(0, xpMult.applyAsDouble(sp)))); // 2026-12-04 갑옷 경험치 옵션 (탐험 · 부옵션)
        sp.giveExperiencePoints(xp);
        DamageNumbers.showAt(level, from, "§a+" + xp + " 경험치");
        // 몸에서 빠져나와 플레이어에게 빨려 드는 연두 빛 (구슬 대신) — 같은 차원에 있을 때
        if (sp.level() == level) {
            Vec3 to = V.up(sp.position(), 1.1);
            for (int i = 0; i < 4; i++) {
                Vec3 s = V.add(from, new Vec3((rand.getAsDouble() - 0.5) * 0.7, rand.getAsDouble() * 0.5, (rand.getAsDouble() - 0.5) * 0.7));
                Vec3 d = V.sub(to, s);
                double len = V.len(d);
                if (len < 0.4) continue;
                SkillFx.fx(level, "rpg:arrow_spark", s, Opt.of("dir", V.unit(d), "speed", Math.min(40, len / 0.35), "size", 0.13, "grow", 0.5, "life", 0.35,
                        "color", XP_COLOR, "alpha", 1.0));
            }
        }
        SkillFx.playFor(sp, "random.orb", 0.9 + rand.getAsDouble() * 0.5, 0.55);
    }

    /** 경험치를 못 받는 까닭을 몬스터마다 한 번 (10분에 한 번) 채팅으로: 추천 사냥 몬스터와 함께 */
    static void capNote(ServerPlayer sp, String key) {
        String k = sp.getUUID() + "|" + key;
        long now = Tasks.now();
        Long last = NOTED.get(k);
        if (last != null && now - last < NOTE_GAP) return;
        NOTED.put(k, now);
        Obj m = MONSTERS.objOrNull(key);
        if (m == null) return;
        // 0.24.2 최고 레벨: 몬스터와 상관없이 경험치가 오르지 않음
        if (mmorpg.core.Leveling.atMax(sp.experienceLevel) && !xpCapped(sp, key)) {
            sp.sendSystemMessage(Component.literal(BedrockText.toJava("§7[경험치] §f최고 레벨 " + mmorpg.core.Leveling.maxLevel() + "§7 — 더는 경험치가 오르지 않습니다")));
            return;
        }
        String bestKey = huntKind(RpgCombat.reqLevelOf(sp));
        Obj best = bestKey == null ? null : MONSTERS.objOrNull(bestKey);
        String hint = best != null && !bestKey.equals(key) ? " §8· §7추천 사냥: §f" + best.str("name") + " (Lv." + (int) best.num("level") + ")" : "";
        sp.sendSystemMessage(Component.literal(BedrockText.toJava("§7[경험치] §f" + m.str("name") + "§7" + eunNeun(m.str("name")) + " 최고 레벨 "
                + (int) m.num("xpUntil") + "부터 경험치를 주지 않습니다" + hint)));
    }

    /** 받침이 있으면 "은", 없으면 "는" (트롤은 · 허수아비는) */
    static String eunNeun(String word) {
        if (word == null || word.isEmpty()) return "는";
        int c = word.charAt(word.length() - 1) - 0xAC00;
        return c >= 0 && c < 11172 && c % 28 != 0 ? "은" : "는";
    }

    /**
     * 전리품: chance (× 드랍 확률 옵션) 로 1개 + 짧은 빛기둥 (전리품 색, 흰 심지) · 반짝이 · 소리. 2026-12-04 사용자 "드랍템이 플레이어 몸으로 들어가게":
     * 몸 자리에서 튀어 오른 전리품이 잡은 사람에게 빨려 들어 가방으로 ({@link #absorb} — 잡은 사람이 없으면 예전처럼 땅에)
     */
    static void rollDrop(String key, ServerLevel level, Vec3 at, ServerPlayer killer) {
        rollDrop(key, level, at, killer, false);
    }

    /** extra = 행운 (초월 갑옷 특수 능력) 의 한 번 더 — 확률 굴림 없이 반드시 */
    public static void rollDrop(String key, ServerLevel level, Vec3 at, ServerPlayer killer, boolean extra) {
        Obj d = MONSTER_DROPS.objOrNull(key);
        double chance = d == null ? 0 : d.num("chance") * (killer == null ? 1 : Math.max(0, dropMult.applyAsDouble(killer)));
        if (d == null || (!extra && rand.getAsDouble() >= chance)) return;
        Vec3 spot = V.up(at, 0.4);
        ItemStack stack = dropItem(key, 1);
        if (stack.isEmpty()) return;
        if (killer != null && !killer.isRemoved()) {
            absorb(killer, level, spot, stack, null);
        } else {
            ItemEntity item = new ItemEntity(level, spot.x, spot.y, spot.z, stack);
            item.setDefaultPickUpDelay();
            if (!level.addFreshEntity(item)) return;
        }
        double[] rgb = Kit.rgb(d.list("rgb"));
        SkillFx.fx(level, "rpg:arrow_shot", V.up(at, 1.3), Opt.of("dir", V.UP, "speed", 0.0, "size", 1.2, "thick", 0.22, "life", 0.9, "color", rgb, "alpha", 0.85));
        SkillFx.fx(level, "rpg:arrow_shot", V.up(at, 1.3), Opt.of("dir", V.UP, "speed", 0.0, "size", 1.15, "thick", 0.07, "life", 0.8, "color", SkillFx.WHITE,
                "alpha", 0.9));
        SkillFx.sparks(level, spot, rgb, 5, 2.5);
        SkillFx.play(level, "random.pop", spot, 1.2 + rand.getAsDouble() * 0.3, 0.7);
    }

    // ------------------------------------------------------------ 2026-12-04 몸으로 빨려 드는 전리품

    /** 튀어 오른 뒤 빨려 들기까지 틱 */
    public static final int ABSORB_TICKS = 7;
    /** 이 거리 (칸) 밖이거나 다른 차원이면 연출 없이 바로 가방으로 */
    static final double ABSORB_RANGE = 48;
    /** 가방이 가득 찬 알림 (사람마다 이 틱에 한 번) */
    private static final Map<UUID, Long> FULL_NOTE = new HashMap<>();

    /**
     * 보이는 아이템이 from 에서 튀어 올랐다가 {@link #ABSORB_TICKS} 뒤 sp 에게 빨려 듦 (바닐라 줍기 연출 — ClientboundTakeItemEntityPacket · 줍는 소리는
     * 클라이언트가 냄). arrive 가 null 이면 가방으로 (가방이 차서 못 넣은 것은 그 사람 발밑에 떨어뜨리고 알림), 아니면 arrive 가 받음 (은화 → 지갑 —
     * 아이템은 보여 주기만). 튀어 오른 동안은 아무도 줍지 못하고 다른 아이템과 합쳐지지 않음.
     */
    public static void absorb(ServerPlayer sp, ServerLevel level, Vec3 from, ItemStack stack, java.util.function.Consumer<ItemStack> arrive) {
        if (sp == null || stack == null || stack.isEmpty()) return;
        ItemStack copy = stack.copy();
        if (sp.isRemoved() || sp.level() != level || sp.position().distanceTo(from) > ABSORB_RANGE) {
            land(sp, copy, arrive);
            return;
        }
        double a = rand.getAsDouble() * Math.PI * 2;
        // 2026-12-22 사용자 "갑옷 상자 깠을때 바닥에 아이템 떨어짐 몸으로 들어오게 해": 떨어지지 않고 살짝 떠오른 뒤 (중력 없음) 몸으로 빨려 듦 (바닐라 줍기 연출)
        ItemEntity item = new ItemEntity(level, from.x, from.y, from.z, copy.copy(), Math.cos(a) * 0.03, 0.09, Math.sin(a) * 0.03);
        item.setNoGravity(true);
        item.setNeverPickUp();
        if (!level.addFreshEntity(item)) {
            land(sp, copy, arrive);
            return;
        }
        Tasks.later(ABSORB_TICKS, () -> {
            if (item.isRemoved()) return;
            ItemStack got = item.getItem().copy();
            if (sp.isRemoved() || sp.level() != level) {
                item.setNoGravity(false);
                item.setDefaultPickUpDelay(); // 나갔거나 다른 곳으로 갔으면 땅에 (누구나 주움)
                return;
            }
            int n = got.getCount();
            if (arrive != null) {
                sp.take(item, n);
                item.discard();
                arrive.accept(got);
                return;
            }
            ItemStack rest = got.copy();
            sp.getInventory().add(rest);
            int taken = n - rest.getCount();
            if (taken > 0) sp.take(item, taken);
            if (rest.isEmpty()) {
                item.discard();
                return;
            }
            // 가방이 가득: 남은 것은 그 사람 발밑에 (바로 주울 수 있게) + 알림
            item.setItem(rest);
            item.setPos(sp.getX(), sp.getY() + 0.2, sp.getZ());
            item.setDeltaMovement(Vec3.ZERO);
            item.setNoGravity(false);
            item.setDefaultPickUpDelay();
            fullNote(sp);
        });
    }

    /** 연출 없이 바로 (멀리 · 다른 차원 · 엔티티를 못 세움) */
    private static void land(ServerPlayer sp, ItemStack stack, java.util.function.Consumer<ItemStack> arrive) {
        if (arrive != null) {
            arrive.accept(stack);
            return;
        }
        ItemStack rest = stack.copy();
        if (!sp.getInventory().add(rest) && !rest.isEmpty()) {
            sp.level().addFreshEntity(new ItemEntity(sp.level(), sp.getX(), sp.getY() + 0.2, sp.getZ(), rest));
            fullNote(sp);
        }
    }

    private static void fullNote(ServerPlayer sp) {
        long now = Tasks.now();
        Long last = FULL_NOTE.get(sp.getUUID());
        if (last != null && now - last < 100) return;
        FULL_NOTE.put(sp.getUUID(), now);
        mmorpg.fabric.Notify.warn(sp, "§c가방이 가득 찼습니다 §7— 전리품을 발밑에 떨어뜨렸습니다");
    }

    /** 플레이어가 나가면 알림 기록 · 때린 기록을 지움 (loot.js forgetLoot) */
    public static void forgetLoot(UUID playerId) {
        LAST_HIT.values().removeIf(h -> h.player().equals(playerId));
        String p = playerId + "|";
        NOTED.keySet().removeIf(k -> k.startsWith(p));
        FULL_NOTE.remove(playerId);
    }

    static void clear() {
        LAST_HIT.clear();
        NOTED.clear();
    }
}
