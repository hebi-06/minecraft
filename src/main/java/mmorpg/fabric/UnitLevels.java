package mmorpg.fabric;

import java.util.function.Supplier;
import mmorpg.core.Units;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * 2026-12-24 보이는 숫자의 레벨 단위 (core Units — 사용자 "초반 체력하고 공격력이 너무 높음 … 초반은 옛날만큼 후반은 크게" · 카드 "레벨 따라 커짐"):
 * 엔티티의 레벨 — 플레이어 = 레벨, 몬스터 = 몬스터 레벨, 보스 · 보스 소품 = 보스 레벨, 훈련용 허수아비 = 곁의 플레이어 레벨 (재는 사람의 단위).
 */
public final class UnitLevels {
    private UnitLevels() {}

    /** 엔티티 e 의 레벨 (모르면 fallback) */
    public static int of(Entity e, int fallback) {
        if (e == null) return fallback;
        if (e instanceof ServerPlayer sp) return Math.max(0, mmorpg.fabric.RpgData.of(sp).lvmax()); // 2026-12-24 최고 레벨 (레벨 계수 — 체력 · 깡 스탯)
        if (e instanceof Player p) return Math.max(0, p.experienceLevel);
        mmorpg.fabric.mob.Monsters.Kind k = mmorpg.fabric.mob.Monsters.kindOf(e);
        if (k != null) return k.level();
        mmorpg.fabric.boss.Bosses.Enc enc = mmorpg.fabric.boss.Bosses.encounterOf(e);
        if (enc != null && enc.def != null) return (int) Math.round(enc.def.numOr("level", fallback));
        if (mmorpg.fabric.npc.Dummy.isDummy(e) && e.level() instanceof ServerLevel level) {
            Player near = level.getNearestPlayer(e, 24);
            if (near != null) return Math.max(0, near.experienceLevel);
        }
        return fallback;
    }

    /** 엔티티 e 의 레벨 (모르면 가장 높은 단위) */
    public static int of(Entity e) {
        return of(e, Units.TO);
    }

    /** e 의 레벨 단위로 f (숫자 글자를 만드는 곳을 감쌈) */
    public static <T> T at(Entity e, Supplier<T> f) {
        return Units.at(of(e), f);
    }

    /** 플레이어 sp 의 레벨 단위로 f */
    public static <T> T at(ServerPlayer sp, Supplier<T> f) {
        return Units.at(sp == null ? Units.TO : Math.max(0, mmorpg.fabric.RpgData.of(sp).lvmax()), f);
    }
}
