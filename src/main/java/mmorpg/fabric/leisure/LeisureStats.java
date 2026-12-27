package mmorpg.fabric.leisure;

import java.util.LinkedHashMap;
import java.util.Map;
import mmorpg.core.Leisure;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Props;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.stattree.StatTrees;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2026-12-27 도감 영구 스탯 · 음식 버프 → 스탯 트리 합 (StatTrees.extra — 갑옷 · 장신구 · 아티팩트와 같은 상한): 받은 도감 보상의 스탯 (캐릭터 모두) + 먹은 음식의 버프
 * (캐릭터마다 · 하나만 · 실제 시간 20분 — 플레이어 속성 rpg:food_buff = "음식 id|끝 ms").
 */
public final class LeisureStats {
    private LeisureStats() {}

    public static final String FOOD = "rpg:food_buff";

    static void init() {
        java.util.function.Function<ServerPlayer, Map<String, Double>> prev = StatTrees.extra;
        StatTrees.extra = sp -> {
            Map<String, Double> base = prev.apply(sp);
            Map<String, Double> mine = extras(sp);
            if (mine.isEmpty()) return base;
            Map<String, Double> out = new LinkedHashMap<>(base);
            for (Map.Entry<String, Double> e : mine.entrySet()) out.merge(e.getKey(), e.getValue(), Double::sum);
            return out;
        };
        ServerTickEvents.END_SERVER_TICK.register(LeisureStats::tick);
    }

    /** 도감 영구 스탯 + 음식 버프 */
    public static Map<String, Double> extras(ServerPlayer sp) {
        if (sp == null) return Map.of();
        Map<String, Double> out = new LinkedHashMap<>(Leisure.statTotals(LeisureData.of(sp).claimed));
        Leisure.Food f = food(sp);
        if (f != null) for (Map.Entry<String, Double> e : f.buff().entrySet()) out.merge(e.getKey(), e.getValue(), Double::sum);
        return out;
    }

    /** 걸린 음식 (없거나 끝났으면 null) */
    public static Leisure.Food food(ServerPlayer sp) {
        String v = Props.get(sp, FOOD);
        if (v == null || v.isEmpty()) return null;
        int bar = v.indexOf('|');
        if (bar < 0) return null;
        long end;
        try {
            end = Long.parseLong(v.substring(bar + 1));
        } catch (NumberFormatException e) {
            return null;
        }
        if (System.currentTimeMillis() >= end) return null;
        return Leisure.foodById(v.substring(0, bar));
    }

    /** 남은 초 (없으면 0) */
    public static long foodLeft(ServerPlayer sp) {
        String v = Props.get(sp, FOOD);
        if (v == null || v.indexOf('|') < 0) return 0;
        try {
            return Math.max(0, (Long.parseLong(v.substring(v.indexOf('|') + 1)) - System.currentTimeMillis()) / 1000);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** 먹음 (LeisureItem.finishUsingItem): 버프를 바꿈 */
    static void eat(ServerPlayer sp, String id) {
        Leisure.Food f = Leisure.foodById(id);
        if (f == null) return;
        Leisure.Food before = food(sp);
        long ms = Leisure.foodDuration() * 50L;
        Props.set(sp, FOOD, id + "|" + (System.currentTimeMillis() + ms));
        changed(sp);
        Notify.say(sp, "§a[요리] §f" + Leisure.gradeCode(f.grade()) + f.name() + " §7— §a" + Leisure.buffText(f.buff()) + " §7(" + ms / 60000 + "분)"
                + (before != null && !before.id().equals(id) ? " §8(" + before.name() + " 버프는 바뀜)" : ""));
        SkillFx.playFor(sp, "entity.player.burp", 1.0, 0.7);
        net.minecraft.world.phys.Vec3 c = sp.position().add(0, 1.2, 0);
        sp.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, c.x, c.y, c.z, 10, 0.4, 0.4, 0.4, 0.05);
    }

    /** 스탯이 바뀜 (최대 체력 · 이동 속도 다시 — 체력 비율 그대로) */
    static void changed(ServerPlayer sp) {
        StatTrees.extraChanged(sp, true);
    }

    /** 1초마다: 끝난 음식 버프 치움 */
    private static void tick(MinecraftServer server) {
        if (Tasks.now() % 20 != 11) return;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            String v = Props.get(sp, FOOD);
            if (v == null || v.isEmpty()) continue;
            if (food(sp) == null) {
                Props.set(sp, FOOD, null);
                changed(sp);
                Notify.notify(sp, "§7음식 버프가 끝났습니다", 40);
            }
        }
    }
}
