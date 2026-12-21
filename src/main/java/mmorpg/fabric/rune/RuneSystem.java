package mmorpg.fabric.rune;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 룬 (runes.js registerRunes · forgetRunes): 룬 도구 · 하늘빛 · 쓰기 · 스킬 칸 (11단계) · 뽑기 · 명령어 · 보호막 연출을 켜고, 계열 16개 (RuneFamilies) 의 룬 효과를 등록.
 * 나간 사람의 기록은 forget 이 모두 지움 (계열이 넣은 것도 — onForget).
 */
public final class RuneSystem {
    private RuneSystem() {}

    private static final List<Consumer<UUID>> FORGET = new ArrayList<>();
    /** 보호막이 피해를 막은 연출을 한 틱 (너무 자주 하지 않게) */
    private static final Map<UUID, Long> SHIELD_FX_AT = new HashMap<>();

    /** Mmorpg.onInitialize (아이템은 RpgItems.init 이 먼저 등록) */
    public static void init() {
        RuneData.init();
        RuneKit.init();
        RuneMarks.init(); // 0.49.0 룬 유틸 표식 (받는 피해 증가 · 가하는 피해 증가)
        Ult.init();
        RuneCast.init();
        SkillBar.init(); // 스킬 칸 (11단계 — 룬을 올려 키로 씀 · 저장 · 패킷)
        Breakthrough.init(); // 룬 돌파 (8단계 — 시전 단계 기록)
        RuneGacha.init();
        RuneCommands.init();
        RpgHealth.shieldBroken = RuneSystem::onShieldBreak;
        RpgHealth.shieldAbsorbed = (sp, amount) -> onShieldAbsorb(sp);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (Tasks.now() % 10 == 0) for (ServerPlayer sp : server.getPlayerList().getPlayers()) shieldTick(sp);
            if (Tasks.now() % 40 == 7) for (ServerPlayer sp : server.getPlayerList().getPlayers()) tipTick(sp);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            SHIELD_FX_AT.clear();
            TIP_KEY.clear();
        });
        RuneFamilies.registerAll();
        Mmorpg.LOG.info("MMO RPG: rune effects {}", RuneFamilies.count());
    }

    /** 2026-12-22 모드 없는 클라이언트의 룬 설명 숫자 (서버가 만듦 — 받는 사람의 스탯): 숫자에 쓰는 값이 바뀌면 가방을 다시 보냄 */
    private static final Map<UUID, String> TIP_KEY = new HashMap<>();

    private static void tipTick(ServerPlayer sp) {
        if (!mmorpg.fabric.vanilla.VanillaClients.isVanilla(sp)) return;
        String key;
        try {
            mmorpg.core.RuneTip.Viewer v = RuneItem.serverViewer(sp);
            key = v.stats() + "|" + Math.round(v.runeMult() * 1000) + "|" + Math.round(v.maxHp());
        } catch (RuntimeException e) {
            return;
        }
        String prev = TIP_KEY.put(sp.getUUID(), key);
        if (prev == null || prev.equals(key)) return;
        sp.inventoryMenu.sendAllDataToRemote();
        if (sp.containerMenu != sp.inventoryMenu) sp.containerMenu.sendAllDataToRemote();
    }

    /** 나간 사람의 룬 기록을 지울 때 할 일 (계열마다 넣음) */
    public static void onForget(Consumer<UUID> fn) {
        FORGET.add(fn);
    }

    /** 나감 (RpgPlayers): 이 사람의 룬 기록을 모두 지움 */
    public static void forget(UUID id) {
        RuneKit.forget(id);
        Ult.forget(id);
        RuneCast.forget(id);
        RuneGacha.forget(id);
        SHIELD_FX_AT.remove(id);
        TIP_KEY.remove(id);
        for (Consumer<UUID> fn : FORGET) {
            try {
                fn.accept(id);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[mmorpg] rune forget", e);
            }
        }
    }

    /** 보호막이 깨짐: 유리 깨지는 소리 + 금빛 조각 */
    private static void onShieldBreak(ServerPlayer sp) {
        ServerLevel level = sp.level();
        Vec3 at = V.up(sp.position(), 1.0);
        double[][] holy = RuneKit.colorOf("holy");
        SkillFx.burst(level, at, holy[0], 1.3, 0.3);
        SkillFx.sparks(level, at, holy[1], 10, 5);
        SkillFx.play(level, "random.glass", at, 1.2, 0.8);
        Notify.notify(sp, "§6보호막이 깨졌습니다", 24);
    }

    /** 보호막이 피해를 막음: 작은 금빛 고리 (5틱에 한 번) */
    private static void onShieldAbsorb(ServerPlayer sp) {
        long now = Tasks.now();
        Long last = SHIELD_FX_AT.get(sp.getUUID());
        if (last != null && now - last < 5) return;
        SHIELD_FX_AT.put(sp.getUUID(), now);
        ServerLevel level = sp.level();
        // 2026-12-03 가슴 높이 · 보는 쪽을 향한 고리라 그 사람의 1인칭에서는 눈앞 화면을 덮음 (워터 베일 1인칭 영상 — 화면 위쪽이 노란 판) → 그 사람 1인칭에서는 숨김
        SkillFx.fx(level, "rpg:bash_ring", V.up(sp.position(), 1.0), Opt.of("dir", sp.getViewVector(1F), "speed", 0.0, "size", 1.0, "life", 0.3, "color",
                RuneKit.colorOf("holy")[0], "alpha", 0.9, "view", 1.0, "owner", (double) sp.getId()));
        SkillFx.play(level, "item.shield.block", sp.position(), 1.4, 0.6);
    }

    /** 보호막이 있는 동안 몸 둘레 금빛 고리 (다른 사람에게도 보임 — 10틱마다) */
    private static void shieldTick(ServerPlayer sp) {
        if (RpgHealth.shieldOf(sp) <= 0) return;
        // 2026-12-03 그 사람의 1인칭에서는 숨김 (가슴 앞 고리가 눈앞 화면 위쪽을 노란 판으로 덮었음 — 워터 베일 1인칭 영상 CI 47066456717)
        SkillFx.fx(sp.level(), "rpg:bash_ring", V.up(sp.position(), 1.0), Opt.of("dir", sp.getViewVector(1F), "size", 0.85, "life", 0.5, "color",
                RuneKit.colorOf("holy")[0], "alpha", 0.45, "view", 1.0, "owner", (double) sp.getId()));
    }
}
