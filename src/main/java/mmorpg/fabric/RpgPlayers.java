package mmorpg.fabric;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.core.Stats;
import mmorpg.fabric.skill.SkillCore;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/**
 * 플레이어 (main.js onJoin · levelUpTick, stats.js): 처음 접속하면 시작 포인트 · 스탯 책, 경험치 레벨이 처음 오를 때마다
 * 포인트 +3, 스탯 찍기 · 초기화. 데이터가 바뀌면 최대 체력을 다시 계산하고 클라이언트 (스탯 창 · HUD) 에 보냄.
 */
public final class RpgPlayers {
    private RpgPlayers() {}

    /** 이번 서버 실행에서 접속 처리를 한 플레이어 */
    private static final Set<UUID> JOINED = new HashSet<>();

    static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> onJoin(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> onLeave(handler.player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            RpgHealth.onRespawn(newPlayer, alive, oldPlayer.getHealth());
            RpgNet.sync(newPlayer, false);
        });
        ServerTickEvents.END_SERVER_TICK.register(RpgPlayers::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> JOINED.clear());
    }

    /** 접속 (애드온 onJoin · setupNewPlayer). 처음이면 스탯 0 · 시작 포인트 · 최고 레벨 = 지금 레벨, 2초 뒤 스탯 책 */
    public static void onJoin(ServerPlayer sp) {
        JOINED.add(sp.getUUID());
        capLevel(sp);
        RpgData d = RpgData.of(sp);
        boolean isNew = !d.started();
        if (isNew) RpgData.set(sp, RpgData.first(sp.experienceLevel));
        statRolesRefund(sp, isNew); // 2026-12-05 스탯 역할이 바뀐 뒤 처음 접속: 찍은 스탯을 한 번 돌려줌 (스탯 트리 · 최대 체력 계산 전에)
        // 스탯 트리 (7단계): 보너스 합 (최대 체력 계산 전에) · 이미 자란 칸의 보상 (처음 한 번 — 알림은 2초 뒤)
        mmorpg.fabric.artifact.ArtifactSystem.invalidate(sp); // 0.37.0 장신구 보너스 합도 다시 (처음 물을 때 셈)
        mmorpg.fabric.relic.RelicSystem.invalidate(sp); // 0.43.0 아티팩트 판 (착용 레벨 · 연결)
        mmorpg.fabric.stattree.StatTrees.refreshOnJoin(sp);
        RpgHealth.onJoin(sp);
        RpgNet.sync(sp, false);
        mmorpg.fabric.economy.EconomySystem.onJoin(sp); // 0.21.0 에메랄드 → 실버 (한 번) · 지갑 · 장터 대금
        mmorpg.fabric.storage.StorageSystem.onJoin(sp); // 0.22.0 바닐라 엔더 상자 → 엔더 창고 1번 상자 (에메랄드 → 실버 다음)
        mmorpg.fabric.rune.RuneMigrate.onJoin(sp); // 2026-11-17 룬 재개발: 옛 계열 아홉의 룬 → 새 룬 / 룬 조각, 스탯 룬 뽑기권 → 룬 뽑기권
        if (isNew) {
            Tasks.later(40, () -> {
                if (sp.isRemoved()) return;
                Notify.give(sp, new ItemStack(RpgItems.STAT_BOOK));
                Notify.say(sp, "스탯 책을 받았습니다. §7누르면 (또는 키 K) 스탯 창이 열립니다.");
            });
        }
    }

    /** 2026-12-05 스탯 역할 돌려주기를 하는지 (게임 시험은 끔 — 시험이 찍은 스탯을 지우지 않게) */
    public static java.util.function.Predicate<ServerPlayer> refundOn = p -> true;

    /**
     * 2026-12-05 스탯 역할 (core StatRoles — STAT_ROLES.refund): 이 값이 바뀐 뒤 처음 접속하면 찍은 스탯을 한 번 모두 포인트로 돌려줌 (2판 "2026-12-05-2": 요구 스탯이
     * 없어지고 직업 계수 스탯 — 탱커 체력 · 힐러 · 마법 마력 · 나머지 힘 — 으로 바뀌어 예전 분배는 쓸모없는 스탯이 생김). 새 플레이어는 표시만
     */
    static void statRolesRefund(ServerPlayer sp, boolean isNew) {
        Obj roles = Rules.get().root().objOrNull("STAT_ROLES");
        String ver = roles == null ? null : roles.strOrNull("refund");
        if (ver == null || !refundOn.test(sp) || ver.equals(Props.get(sp, "statRoles"))) return;
        Props.set(sp, "statRoles", ver);
        if (isNew) return;
        int n = reset(sp);
        if (n <= 0) return;
        Tasks.later(60, () -> {
            if (sp.isRemoved()) return;
            Notify.say(sp, "§e스탯 역할이 바뀌어 찍은 스탯 " + n + "포인트를 돌려드렸습니다. §7요구 스탯 없음 · 직업 계수 (탱커 체력 · 힐러 · 마법 마력 · 나머지 힘) · 민첩 = 치명타 · 공속 · 룬 = 레벨 비례 — 키 K 로 다시 찍으세요.");
        });
    }

    static void onLeave(ServerPlayer sp) {
        JOINED.remove(sp.getUUID());
        RpgHealth.saveRatio(sp, true);
        RpgHealth.forget(sp.getUUID());
        RpgStats.forget(sp.getUUID());
        RpgCombat.forget(sp.getUUID());
        Slash.forget(sp.getUUID());
        Notify.forget(sp.getUUID());
        SkillCore.forget(sp.getUUID());
        mmorpg.fabric.rune.RuneSystem.forget(sp.getUUID());
        mmorpg.fabric.economy.EconomySystem.onLeave(sp);
    }

    private static void tick(MinecraftServer server) {
        long now = Tasks.now();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            // 접속 알림을 받지 못한 플레이어 (다른 모드 · 시험용 가짜 플레이어) 도 접속 처리
            if (!JOINED.contains(sp.getUUID())) onJoin(sp);
            RpgHealth.feed(sp);
            if (now % 4 == 0) checkLevelUp(sp);
            if (now % 20 == 0) RpgHealth.periodic(sp);
        }
    }

    /**
     * 0.24.2 최고 레벨 (LEVELING.maxLevel = 60): 레벨이 그보다 높으면 (예전 저장 · 경험치 길을 거치지 않고 레벨을 바꾼 것) 최고 레벨로 · 막대는 비움,
     * 최고 레벨 기록 (lvmax — 최대 체력 · 룬 위력 · 렙제) 도 그 아래로. 이미 받은 스탯 포인트는 그대로
     */
    public static void capLevel(ServerPlayer sp) {
        int max = mmorpg.core.Leveling.maxLevel();
        if (sp.experienceLevel > max || (sp.experienceLevel >= max && sp.experienceProgress != 0F)) sp.setExperienceLevels(max);
        RpgData d = RpgData.of(sp);
        if (d.started() && d.lvmax() > max) update(sp, d.withLvmax(max));
    }

    /** 경험치 레벨이 처음 도달한 값이면 포인트 + 알림 (stats.js checkLevelUp, main.js levelUpTick). 받은 포인트 수 */
    public static int checkLevelUp(ServerPlayer sp) {
        capLevel(sp);
        RpgData d = RpgData.of(sp);
        int lv = sp.experienceLevel;
        if (lv <= d.lvmax()) return 0;
        int gained = (int) Stats.checkLevelUp(lv, d.lvmax());
        update(sp, d.withLvmax(lv).withPoint(d.point() + gained));
        Notify.notify(sp, "§e§l레벨 업! §r§f스탯 포인트 +" + gained + (mmorpg.core.Leveling.atMax(lv) ? " §6§l최고 레벨 " + lv + "§r§7 (더는 경험치가 오르지 않음)"
                : " §7(스탯 창: K · 스탯 책)"));
        Notify.sound(sp, SoundEvents.PLAYER_LEVELUP, 1F, 1.2F);
        return gained;
    }

    /** 데이터 바꿈 → 스탯 트리 (새로 열린 칸 · 보너스) → 최대 체력 다시 (스탯 · 레벨: 늘어난 만큼 체력도) → 클라이언트에 보냄 */
    public static void update(ServerPlayer sp, RpgData d) {
        RpgData.set(sp, d);
        mmorpg.fabric.artifact.ArtifactSystem.invalidate(sp); // 0.37.0 장신구 착용 레벨 (렙제 레벨이 바뀌었을 수 있음)
        mmorpg.fabric.relic.RelicSystem.invalidate(sp); // 0.43.0 아티팩트 판 착용 레벨
        mmorpg.fabric.stattree.StatTrees.refresh(sp, true);
        RpgHealth.refreshMax(sp, false);
        RpgNet.sync(sp, false);
    }

    /** 포인트를 써서 스탯 올림 (statui.js · stats.js spendPoint). 올린 수 (포인트가 모자라면 있는 만큼) */
    public static int spend(ServerPlayer sp, String key, int count) {
        if (!Stats.STAT_KEYS.contains(key) || count < 1) return 0;
        RpgData d = RpgData.of(sp);
        int n = Math.min(count, d.point());
        if (n <= 0) {
            Notify.sound(sp, SoundEvents.NOTE_BLOCK_BASS, 0.8F, 0.7F);
            RpgNet.sync(sp, false);
            return 0;
        }
        update(sp, d.withStat(key, d.stat(key) + n).withPoint(d.point() - n));
        Notify.sound(sp, SoundEvents.PLAYER_LEVELUP, 0.6F, 1.6F);
        Fx.statUp(sp);
        return n;
    }

    /** 포인트 더하기 (/rpg points, 음수는 빼기 — 0 아래로는 안 감) */
    public static void addPoints(ServerPlayer sp, int n) {
        RpgData d = RpgData.of(sp);
        update(sp, d.withPoint(Math.max(0, d.point() + n)));
    }

    /** 찍은 스탯을 모두 포인트로 되돌림 (stats.js resetStats). 돌려받은 포인트 */
    public static int reset(ServerPlayer sp) {
        RpgData d = RpgData.of(sp);
        int refund = d.str() + d.dex() + d.intel() + d.vit();
        update(sp, new RpgData(0, 0, 0, 0, d.point() + refund, d.lvmax(), d.hpRatio(), true));
        return refund;
    }

    /** 스탯 값을 바로 정함 (/rpg set — 시험용, 포인트는 그대로) */
    public static void setStat(ServerPlayer sp, String key, int value) {
        RpgData d = RpgData.of(sp);
        update(sp, d.withStat(key, Math.max(0, value)));
    }
}
