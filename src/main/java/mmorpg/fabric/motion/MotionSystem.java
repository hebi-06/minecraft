package mmorpg.fabric.motion;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import mmorpg.core.Motions;
import mmorpg.core.Weapon;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Tasks;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/**
 * 0.38.0 동작 (서버): 평타 연타 단계 (가로 → 세로 → 회전 — 무기 종류마다 rules_more MOTION.combo), 스킬 동작, 구르기 확인을 정하고
 * 둘레 사람들에게 알림 (MotionNet.PlayPayload — 모습은 클라이언트가 그림).
 * <ul>
 *   <li>평타: 모드 클라이언트는 휘두르기 전에 단계를 보냄 (ReqPayload basic — 화면의 동작과 참격 방향이 같게). 없으면 서버가 같은 규칙으로 셈
 *       (Motions.nextStep). 한 번의 휘두르기 = Slash.once 가 부르는 {@link #swung}</li>
 *   <li>회전 베기 (spin 단계): {@link #spinNow} — WeaponTraits 가 둘레 적에게 맞힌 피해 × Motions.spinRatio</li>
 *   <li>스킬: 무기 스킬 · 룬 · 직업 스킬이 나가면 {@link #skill} (쓴 사람 화면에도)</li>
 *   <li>구르기: 클라이언트가 움직이고 (무적 없음) 서버는 재사용 대기 · 탈것 · 물 · 공중만 보고 둘레에 알림</li>
 * </ul>
 */
public final class MotionSystem {
    private MotionSystem() {}

    /** 평타 한 번: 동작 이름 · 연타 단계 · 틱 */
    public record Swing(String motion, int step, long tick) {}

    private static final Map<UUID, Swing> LAST = new HashMap<>();
    /** 클라이언트가 보낸 다음 평타의 단계 (받은 틱) */
    private static final Map<UUID, long[]> PENDING = new HashMap<>();
    private static final Map<UUID, Long> ROLLED = new HashMap<>();
    /** 시험: 마지막으로 보낸 동작 (사람 → 이름) */
    private static final Map<UUID, String> SENT = new HashMap<>();
    /** 시험: 마지막으로 보낸 동작의 평타 강화 모습 (0.41.0) */
    private static final Map<UUID, MotionNet.Look> SENT_LOOK = new HashMap<>();
    /** 시험: 마지막으로 보낸 동작의 빠르기 (2026-11-14 공속) */
    private static final Map<UUID, Float> SENT_SPEED = new HashMap<>();

    public static void init() {
        MotionNet.register();
        SwingLook.init();
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.player.getUUID()));
    }

    public static void forget(UUID id) {
        LAST.remove(id);
        PENDING.remove(id);
        ROLLED.remove(id);
        SENT.remove(id);
        SENT_LOOK.remove(id);
        SENT_SPEED.remove(id);
        SwingLook.forget(id);
    }

    // ------------------------------------------------------------ 클라이언트 요청

    static void request(ServerPlayer sp, String kind, int step, float yaw) {
        if (sp == null || sp.isRemoved()) return;
        switch (kind) {
            case "basic" -> PENDING.put(sp.getUUID(), new long[] {step, Tasks.now()});
            case "roll" -> roll(sp, yaw);
            default -> {}
        }
    }

    // ------------------------------------------------------------ 평타

    /**
     * 휘두르기 한 번 (Slash.once — 같은 틱의 공격 · 휘두르기 패킷은 한 번): 이 평타의 동작 (연타 단계) 을 정하고 둘레에 알림.
     * w = 든 무기 (근접 무기가 아니거나 동작이 없는 종류면 null 을 돌려줌)
     */
    public static Swing swung(ServerPlayer sp, Weapon w) {
        if (sp == null) return null;
        UUID id = sp.getUUID();
        long[] req = PENDING.remove(id);
        List<String> combo = w != null ? Motions.combo(w.type()) : List.of();
        if (combo.isEmpty()) return null;
        long now = Tasks.now();
        Swing last = LAST.get(id);
        boolean fromClient = req != null && now - req[1] <= 2 && req[0] >= 1 && req[0] <= combo.size();
        int step;
        if (fromClient) step = (int) req[0];
        else {
            boolean same = last != null && combo.contains(last.motion());
            step = Motions.nextStep(same ? last.step() : 0, same ? last.tick() : 0, now, combo.size());
        }
        Swing s = new Swing(combo.get(step - 1), step, now);
        LAST.put(id, s);
        // 2026-11-14 공속: 평타 몸 동작도 그만큼 빠르게 (Motions.playSpeed — 쓴 사람 모드 화면은 클라이언트가 같은 값으로 셈)
        float speed = (float) Motions.playSpeed(mmorpg.fabric.RpgCombat.attackSpeed.applyAsDouble(sp));
        broadcast(sp, s.motion(), sp.getYRot(), fromClient, SwingLook.forSwing(sp, s.motion()), speed);
        return s;
    }

    /** 마지막 평타 (없으면 null) */
    public static Swing last(ServerPlayer sp) {
        return sp == null ? null : LAST.get(sp.getUUID());
    }

    /** 지금 (이번 틱 · 바로 앞 틱) 의 평타가 회전 베기인지 */
    public static boolean spinNow(ServerPlayer sp) {
        Swing s = last(sp);
        return s != null && "spin".equals(s.motion()) && Tasks.now() - s.tick() <= 1;
    }

    // ------------------------------------------------------------ 스킬

    /** 스킬이 나감 (key = 무기 스킬 id · 직업 스킬 id · "rune:" + 룬 fn): 표에 있는 동작을 쓴 사람과 둘레에 */
    public static void skill(ServerPlayer sp, String key) {
        try {
            String m = Motions.skillMotion(key);
            if (m != null && sp != null && !sp.isRemoved()) broadcast(sp, m, sp.getYRot(), false);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] skill motion {}", key, e);
        }
    }

    /** 0.46.0 룬이 나감: 그 룬의 동작 (등급마다 다르면 rune:fn:등급 — 정령 소환, 아니면 rune:fn) 을 쓴 사람과 둘레에 */
    public static void rune(ServerPlayer sp, String fn, String grade) {
        try {
            String m = Motions.runeSkillMotion(fn, grade);
            if (m != null && sp != null && !sp.isRemoved()) broadcast(sp, m, sp.getYRot(), false);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] rune motion {} {}", fn, grade, e);
        }
    }

    /**
     * 2026-11-27 활 · 완드 평타 (RpgCombat.fireRanged — 사용자 "활하고 완드는 알아서 만들어봐"): 3인칭 몸 동작 (Motions.rangedMotion — 뼈 몸 · 모드 화면). 1인칭 무기
     * 프레임은 VanillaFirstPerson.basic 이 따로. 활은 공속 빠르기, 완드는 시전 틱 (castTicks) 이 정해져 있어 빠르기 1 (내지르는 때 = 광선이 나가는 때)
     */
    public static void ranged(ServerPlayer sp, String weaponType) {
        try {
            String m = Motions.rangedMotion(weaponType);
            if (m == null || sp == null || sp.isRemoved()) return;
            broadcast(sp, m, sp.getYRot(), false, MotionNet.Look.NONE, rangedSpeed(sp, weaponType), false);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] ranged motion {}", weaponType, e);
        }
    }

    /** 활 · 완드 평타 동작 빠르기 (3인칭 몸 · 1인칭 프레임 같음): 활 = 공속 빠르기, 완드 = 1 (시전 틱이 공속과 상관없어 내지르는 때 = 광선이 나가는 때) */
    public static float rangedSpeed(ServerPlayer sp, String weaponType) {
        if ("wand".equals(weaponType)) return 1F;
        return (float) Motions.playSpeed(mmorpg.fabric.RpgCombat.attackSpeed.applyAsDouble(sp));
    }

    // ------------------------------------------------------------ 구르기

    /** 구를 수 있는지 (서버 확인 — 클라이언트도 같은 조건) */
    public static boolean canRoll(ServerPlayer sp) {
        if (sp == null || sp.isRemoved() || !sp.isAlive() || sp.isSpectator()) return false;
        if (sp.isPassenger() || sp.isInWater() || sp.isFallFlying() || sp.isSleeping() || sp.getAbilities().flying) return false;
        Long t = ROLLED.get(sp.getUUID());
        // 클라이언트 틱과 조금 어긋나도 받게 2틱 여유
        return t == null || Tasks.now() - t >= Motions.rollCooldown() - 2;
    }

    /** 0.43.0 구르기가 나감 (아티팩트 스키드블라드니르 「순풍」 — RelicPassives) */
    public static java.util.function.Consumer<ServerPlayer> onRoll = p -> {};

    static void roll(ServerPlayer sp, float yaw) {
        if (!canRoll(sp)) return;
        ROLLED.put(sp.getUUID(), Tasks.now());
        broadcast(sp, "roll", yaw, true);
        try {
            onRoll.accept(sp);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] roll hook", e);
        }
    }

    /** 마지막 구르기 틱 (시험 — 없으면 -1) */
    public static long lastRoll(ServerPlayer sp) {
        Long t = sp == null ? null : ROLLED.get(sp.getUUID());
        return t == null ? -1 : t;
    }

    // ------------------------------------------------------------ 알림

    /** 둘레 (그 사람을 보는 사람들) 에 동작을 알림. exceptSelf = 쓴 사람은 이미 그리는 중 (클라이언트가 먼저 시작) */
    static void broadcast(ServerPlayer sp, String motion, float yaw, boolean exceptSelf) {
        broadcast(sp, motion, yaw, exceptSelf, MotionNet.Look.NONE);
    }

    /** 같은 것 — 0.41.0 평타 강화 모습과 함께 (평타만) */
    static void broadcast(ServerPlayer sp, String motion, float yaw, boolean exceptSelf, MotionNet.Look look) {
        broadcast(sp, motion, yaw, exceptSelf, look, 1F);
    }

    /** 같은 것 — 2026-11-14 동작 빠르기 speed (평타 공속) */
    static void broadcast(ServerPlayer sp, String motion, float yaw, boolean exceptSelf, MotionNet.Look look, float speed) {
        broadcast(sp, motion, yaw, exceptSelf, look, speed, true);
    }

    /** 같은 것 — fp = 쓴 사람의 1인칭 무기 프레임도 (활 · 완드 평타는 VanillaFirstPerson.basic 이 따로 그려 false) */
    static void broadcast(ServerPlayer sp, String motion, float yaw, boolean exceptSelf, MotionNet.Look look, float speed, boolean fp) {
        // 2026-11-13 모드 없는 클라이언트: 뼈 몸이 같은 동작을 함 (VanillaRig — 싸우는 동안)
        try {
            mmorpg.fabric.vanilla.VanillaRig.play(sp, motion, yaw, speed);
            // 2026-11-18 1인칭 모션 시범: 쓴 사람의 1인칭 무기 프레임 (쿨타임 패킷 — 시범을 켰을 때만)
            if (fp) mmorpg.fabric.vanilla.VanillaFirstPerson.play(sp, motion, speed);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] rig motion {}", motion, e);
        }
        SENT.put(sp.getUUID(), motion);
        SENT_LOOK.put(sp.getUUID(), look != null ? look : MotionNet.Look.NONE);
        SENT_SPEED.put(sp.getUUID(), speed);
        MotionNet.PlayPayload p = new MotionNet.PlayPayload(sp.getId(), motion, yaw, look != null ? look : MotionNet.Look.NONE, speed);
        for (ServerPlayer o : PlayerLookup.tracking(sp)) {
            if (o != sp) MotionNet.send(o, p);
        }
        if (!exceptSelf) MotionNet.send(sp, p);
    }

    /**
     * 2026-12-19 연출 동작 (5-8 「레바테인을 받아 냄」 — 막는 자세 guard): 그 사람과 둘레 (본인 포함 — 뼈 몸 · 모드 화면) 에 동작 하나. 연출 카메라라 1인칭 무기 프레임은 없음
     */
    public static void story(ServerPlayer sp, String motion, float yaw, float speed) {
        if (sp == null || sp.isRemoved()) return;
        broadcast(sp, motion, yaw, false, MotionNet.Look.NONE, speed, false);
    }

    /** 0.51.0 멈칫 알림 횟수 (시험) · 마지막으로 보낸 틱 수 */
    public static int stops;
    public static int lastStop;

    /**
     * 0.51.0 멈칫 (사용자 "타격감이 없었음" · "화면 흔들림은 넣지마 멀미나"): 이 사람이 하는 동작을 ticks 틱 그 자세로 멈춤 — 쓴 사람과 둘레에 (MotionNet.StopPayload).
     * 화면은 흔들지 않음 (카메라는 그대로 — 몸 · 1인칭 손 · 참격 궤적만 멈칫)
     */
    public static void hitStop(ServerPlayer sp, int ticks) {
        if (sp == null || sp.isRemoved() || ticks <= 0) return;
        stops++;
        lastStop = ticks;
        mmorpg.fabric.vanilla.VanillaRig.stop(sp, ticks);
        MotionNet.StopPayload p = new MotionNet.StopPayload(sp.getId(), ticks);
        for (ServerPlayer o : PlayerLookup.tracking(sp)) {
            if (o != sp && ServerPlayNetworking.canSend(o, MotionNet.StopPayload.TYPE)) ServerPlayNetworking.send(o, p);
        }
        if (ServerPlayNetworking.canSend(sp, MotionNet.StopPayload.TYPE)) ServerPlayNetworking.send(sp, p);
    }

    /** 시험: 이 사람의 마지막 동작 알림 (없으면 null) */
    public static String lastSent(ServerPlayer sp) {
        return sp == null ? null : SENT.get(sp.getUUID());
    }

    /** 시험: 이 사람의 마지막 동작 알림에 실린 평타 강화 모습 (없으면 NONE) */
    public static MotionNet.Look lastSentLook(ServerPlayer sp) {
        MotionNet.Look l = sp == null ? null : SENT_LOOK.get(sp.getUUID());
        return l == null ? MotionNet.Look.NONE : l;
    }

    /** 시험: 이 사람의 마지막 동작 알림의 빠르기 (없으면 1) */
    public static float lastSentSpeed(ServerPlayer sp) {
        Float f = sp == null ? null : SENT_SPEED.get(sp.getUUID());
        return f == null ? 1F : f;
    }

    /** 시험: 클라이언트 요청처럼 (ReqPayload) */
    public static void testRequest(ServerPlayer sp, String kind, int step, float yaw) {
        request(sp, kind, step, yaw);
    }
}
