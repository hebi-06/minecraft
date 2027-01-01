package mmorpg.fabric;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import mmorpg.core.Combat;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.core.SlashColors;
import mmorpg.core.Weapon;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import mmorpg.fabric.motion.MotionSystem;

/**
 * 근접 무기 참격 연출 (slash.js 의 자바 판 — 같은 그림 · 크기 · 자리 · 색 · 소리, 수치는 rules.json 의 SLASH).
 * - 공격 동작 (허공 포함) 마다 눈앞에 참격이 나가며 사라짐: 칼 초승달 (좌우 번갈아) · 단검 가는 베기 + 반대 방향 한 번 더 (X자) ·
 *   도끼 두꺼운 내려찍기 · 마검 장밋빛 무거운 베기 + 1틱 뒤 하늘빛 룬 베기 · 방패 푸른 강철빛 고리 · 창 찌르기 빛줄기 (SLASH.spear — 애드온의 궁니르.
 *   자바 판은 도끼 초월이 세계수의 도끼 (0.12.2 반고의 도끼) 라 다른 도끼처럼 내려찍기 — 비취빛 SLASH.ygg_axe, 궁니르는 창 초월로 옮겨
 *   애드온 찌르기 SLASH.spear 를 바탕으로 청록빛 SLASH.gungnir — rules_more LOOK)
 *   (12단계 새 무기: 창 금빛 찌르기 빛줄기 (초월 궁니르는 하늘빛) · 낫 넓은 보랏빛 초승달 하나 (0.25.2 — 양옆 작은 초승달 둘을 뺌) · 전투 망치 무거운 내려찍기 ·
 *   성스러운 홀 금빛 고리 + 빛 십자)
 * - 맞혔을 때: 도끼 · 전투 망치 발밑 충격파, 방패 · 창 대상 앞 폭발 + 고리, 홀 금빛 십자 섬광, 치명타는 칼 금빛 초승달 · 단검 붉은 X · 마검 보랏빛 X + 장밋빛 초승달 ·
 *   낫 큰 초승달 하나 (0.25.2 — X 대신),
 *   화면 가운데에서 벗어난 대상을 맞혔으면 맞은 자리에도 작은 참격
 * - 영웅 · 초월은 참격 안쪽에 금빛 · 붉은빛 기운, 요구 조건이 모자라면 회색으로 작게 (피해 없음)
 * - 0.12.8: 영웅 · 초월 무기 21종은 무기마다 디자인 색의 모양 (rules_more LOOK → SLASH, base = 바탕 모양 — Weapons.slashStyle):
 *   빛 glow · 심지 core · 기운 aura (등급 기운 대신) · 치명타 crit [빛, 심지] (칼 · 단검 · 낫 · 마검 · 창) · critColor (방패 · 홀)
 * - 2027-01-01 색: 2차 직업 = 몸통 직업 색 · 날 끝 든 무기의 색, 2차 전직 전 = 든 무기의 색 (core SlashColors — rules_more SLASH_COLOR). 모양 · 크기는 그대로
 * - 도끼 · 방패로 맞히면 화면이 살짝 흔들림 (애드온 camerashake — 모드가 있는 클라이언트에 RpgNet.shake)
 * - 연출만 (피해는 평타 판정 그대로)
 */
public final class Slash {
    private Slash() {}

    private static final Obj SLASH = Rules.get().obj("SLASH");
    private static final double[] GREY = {0.55, 0.55, 0.55};
    private static final double[] WHITE = {1, 1, 1};
    /** 겹 (기운 → 빛 → 심지) 을 보는 방향으로 조금씩 앞뒤로 — 흰 심지가 늘 위에 */
    private static final double LAYER_GAP = 0.03;
    /** 번갈아 베는 방향 */
    private static final Map<UUID, Boolean> SIDE = new HashMap<>();
    /** 마지막 참격 틱 (한 번 누름에 공격 패킷 + 휘두르기 패킷이 같이 오므로 같은 틱은 한 번만) */
    private static final Map<UUID, Long> LAST = new HashMap<>();

    static void forget(UUID id) {
        SIDE.remove(id);
        LAST.remove(id);
        SwingArea.forget(id);
    }

    /** 휘두르기 패킷 (허공 · 블록 · 몹을 누를 때마다): 블록을 캐는 동작은 빼고 참격 (0.39.0 — 평타 사이가 지나지 않았으면 없음) */
    public static void onPunch(ServerPlayer sp) {
        if (sp.pick(sp.blockInteractionRange(), 1F, false) instanceof net.minecraft.world.phys.BlockHitResult b
                && b.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) return;
        if (!admit(sp, false)) return;
        once(sp, null);
    }

    /**
     * 몹을 침 (Player#attack 처음): 참격 (요구 조건이 모자라 공격이 막혀도 회색으로). 0.39.0: 같은 틱에 휘두르기 패킷이 먼저 와서 이미 휘둘렀으면
     * 조준한 적을 그 휘두르기에 붙임 (범위 피해에서 빠짐)
     */
    public static void onAttack(ServerPlayer sp, Entity target) {
        once(sp, target);
    }

    /**
     * 0.39.0 네트워크 공격 입력 (공격 패킷 · 허공 휘두르기 패킷) 을 받는지 — 공격 대기 대신 평타 사이 (MOTION.interval — 서버는 intervalSlack 여유):
     * 근접 무기 평타가 지난 휘두르기에서 Motions.serverInterval 틱이 안 지났으면 받지 않음 (빨리 누른 입력은 모드 클라이언트가 선입력으로 미뤄 보냄).
     * 같은 틱의 공격 패킷 · 휘두르기 패킷은 한 번 누름 — 공격 패킷은 그 휘두르기에 하나만. 직접 부른 Player#attack (스킬 · 시험) 은 여기를 거치지 않음
     */
    public static boolean admit(ServerPlayer sp, boolean attack) {
        Weapon held = RpgCombat.weaponOf(sp.getMainHandItem());
        if (held == null || !Combat.isMeleeWeapon(held) || mmorpg.core.Motions.combo(held.type()).isEmpty()) return true;
        MotionSystem.Swing last = MotionSystem.last(sp);
        long now = Tasks.now();
        // 0.51.0 공격 속도 (2차 직업 태세 — 평타 사이가 줄거나 늚)
        if (last == null || now < last.tick() || now - last.tick() >= mmorpg.core.Motions.serverInterval(RpgCombat.attackSpeed.applyAsDouble(sp))) return true;
        if (now == last.tick()) return attack && !SwingArea.hasPrimary(sp); // 같은 누름: 휘두르기 패킷이 먼저 왔으면 공격 패킷 하나는 받음
        return false;
    }

    private static void once(ServerPlayer sp, Entity primary) {
        if (mmorpg.fabric.mount.Riding.blocked(sp, "attack")) return; // 탈것에 탄 동안 참격 없음 (피해도 막힘)
        long now = Tasks.now();
        Long last = LAST.get(sp.getUUID());
        Weapon held = RpgCombat.weaponOf(sp.getMainHandItem());
        boolean ok = held != null && Combat.isMeleeWeapon(held) && RpgCombat.lackOf(sp, held).isEmpty();
        // 2026-12-27 바뀐 평타 (job.PriestLine — 사제 · 세인트 홀 빛 탄 · 꽃잎 탄 / 워록 평타 없음): 참격 · 근접 범위 피해 없이 쏨 (몸 동작은 그대로) · 워록은 아무것도
        int kind = ok ? RpgCombat.basicKindOf(sp, held) : RpgCombat.BASIC_MELEE;
        LivingEntity aimed = primary instanceof LivingEntity le ? le : null;
        if (last != null && last == now) {
            if (kind != RpgCombat.BASIC_MELEE) RpgCombat.basicOverride.fire(sp, held, aimed); // 같은 누름의 공격 패킷: 쏠 대상을 눌러서 때린 몹으로
            else SwingArea.primary(sp, primary); // 같은 누름의 공격 패킷 (휘두르기 패킷이 먼저 옴)
            return;
        }
        LAST.put(sp.getUUID(), now);
        if (kind == RpgCombat.BASIC_NONE) {
            RpgCombat.basicOverride.fire(sp, held, aimed);
            return;
        }
        // 0.38.0 동작: 이 평타의 연타 단계 (가로 → 세로 → 회전 …) — 둘레 사람들에게 몸 동작을 알리고 참격 방향을 맞춤
        MotionSystem.Swing m = MotionSystem.swung(sp, ok ? held : null);
        if (kind == RpgCombat.BASIC_CAST) {
            RpgCombat.basicOverride.fire(sp, held, aimed);
            return;
        }
        swing(sp, m);
        // 0.39.0 참격 범위 피해: 범위 안 다른 적에게 평타 한 번씩 (1틱 뒤)
        if (ok) SwingArea.begin(sp, held, m, primary);
        if (ok) {
            try {
                RpgCombat.swingHook.accept(sp, held); // 0.51.0 곰의 화신 발톱 세 줄
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[mmorpg] swing hook", e);
            }
        }
    }

    // ------------------------------------------------------------ 도움

    private static double[] rgb(List<?> c) {
        return new double[] {((Number) c.get(0)).doubleValue(), ((Number) c.get(1)).doubleValue(), ((Number) c.get(2)).doubleValue()};
    }

    private static double[] rgb(Obj style, String key) {
        return rgb(style.list(key));
    }

    private static double[] whiten(double[] c, double t) {
        return new double[] {c[0] + (1 - c[0]) * t, c[1] + (1 - c[1]) * t, c[2] + (1 - c[2]) * t};
    }

    private static double gradeSize(Weapon w) {
        return Fx.gradeSize(w.gradeIndex());
    }

    /** 등급 기운 색 (영웅 · 초월만 — 무기 모양 style 에 aura 가 있으면 그 색: 세계수의 도끼 금빛). 0.41.0 평타 강화 모습이면 등급과 상관없이 그 기운 (lookAura) */
    private static double[] aura(Weapon w, Obj style) {
        if (style != null && style.has("lookAura")) return rgb(style, "lookAura");
        List<Object> a = SLASH.list("gradeAura");
        Object c = w.gradeIndex() >= 0 && w.gradeIndex() < a.size() ? a.get(w.gradeIndex()) : null;
        if (!(c instanceof List<?> l)) return null;
        return style != null && style.has("aura") ? rgb(style, "aura") : rgb(l);
    }

    /**
     * 이 사람이 무기 w 로 휘두르는 평타의 모양: 모양 · 크기는 무기 종류 (0.12.8 부터 영웅 · 초월은 무기 모양), 색은 2027-01-01 SlashColors — 사용자 "직업 평타색도 2차 전직으로
     * 각성이나 반전의 컨셉 색에 맞게" · "아니면 착용한 무기에 따라 색이 비뀌게" → 카드 "섞기": 2차 직업 = 몸통 직업 색 · 날 끝 무기 색, 그 전에는 든 무기의 색
     */
    static Obj styleOf(ServerPlayer sp, Weapon w) {
        return SlashColors.style(w, paintOf(sp, w), jobIdOf(sp));
    }

    /** 든 무기의 색: 무기 스킨을 꼈으면 보이는 스킨의 색, 아니면 무기 컨셉의 색 (예전 조합 무기는 null — 무기 종류의 색) */
    private static SlashColors.Paint paintOf(ServerPlayer sp, Weapon w) {
        String skin = mmorpg.fabric.vanilla.VanillaCosmetics.weaponSkin(sp, w.type());
        mmorpg.fabric.cosmetic.CosmeticDefs.Def d = skin == null ? null : mmorpg.fabric.cosmetic.CosmeticDefs.get(skin);
        SlashColors.Paint p = d == null ? null : SlashColors.skin(d.id(), d.color());
        return p != null ? p : SlashColors.weapon(w.concept());
    }

    private static String jobIdOf(ServerPlayer sp) {
        mmorpg.core.Jobs.Job j = mmorpg.fabric.job.JobSystem.job(sp);
        return j == null ? null : j.id();
    }

    /** 이 사람의 평타 색 (SlashColors — 정할 색이 없으면 null): 사제 줄기의 빛 탄 꼬리처럼 모양이 따로인 평타 */
    public static SlashColors.Tint tintOf(ServerPlayer sp, Weapon w) {
        return w == null ? null : SlashColors.mix(paintOf(sp, w), jobIdOf(sp));
    }

    /**
     * 이 사람이 쏘는 활 · 완드 평타의 색 (몸통 = 빛줄기 · 마법진, 심지 = 날 끝): 평타 강화 룬이 걸렸으면 몸통만 그 색, 아니면 {@link #tintOf} (없으면 null — 예전 무기 ·
     * 등급 색 {@link Fx#shotTint}). rich = 완드 광선의 빛 방울 (영웅 · 초월 · 평타 강화 모습 — 예전 그대로)
     */
    static Fx.ShotTint shotTint(ServerPlayer sp, Weapon w) {
        double[][] look = mmorpg.fabric.motion.SwingLook.shotColors(sp, w);
        SlashColors.Tint t = tintOf(sp, w);
        double[] edge = look == null ? null : SlashColors.edgeFor(t, look[0]);
        if (look != null) return new Fx.ShotTint(look[0], edge == null ? look[1] : edge, true);
        return t == null ? null : new Fx.ShotTint(t.body(), t.core(), Fx.rich(w));
    }

    /** 치명타 색 {빛, 심지}: 무기 모양의 crit (0.12.8 — 영웅 · 초월 무기 디자인 색) 이 있으면 그것, 없으면 종류의 기본 색 */
    private static double[][] critColors(Obj style, double[] glow, double[] core) {
        if (style != null && style.get("crit") instanceof List<?> l && l.size() >= 2 && l.get(0) instanceof List<?> a && l.get(1) instanceof List<?> b) {
            return new double[][] {rgb(a), rgb(b)};
        }
        return new double[][] {glow, core};
    }

    private static double jitter(Obj style, RandomSource r) {
        return (r.nextDouble() * 2 - 1) * style.numOr("jitter", 0);
    }

    private static Vec3 along(Vec3 p, Vec3 dir, double d) {
        return p.add(dir.scale(d));
    }

    private static void emit(ServerLevel level, FxSprite s, Vec3 at, Vec3 dir, double speed, double spin, double size, double life, double[] c,
            double alpha) {
        Fx.fx(level, at, FxOptions.ofSprite(s, dir, speed, size, life, spin, FxOptions.argb(c[0], c[1], c[2], alpha)));
    }

    private static FxSprite sprite(String shape, boolean flip, String layer) {
        return FxSprite.valueOf(("SLASH_" + shape + "_" + (flip ? "l" : "r") + "_" + layer).toUpperCase(java.util.Locale.ROOT));
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent s, double pitch, double volume) {
        Fx.sound(level, at, s, pitch, volume);
    }

    private static Vec3 eye(ServerPlayer sp) {
        return sp.getEyePosition();
    }

    // ------------------------------------------------------------ 참격 한 개 (slashAt)

    /**
     * 참격 한 개: (등급 기운) + 무기 색 빛 + 흰 심지. flip=false 는 오른쪽 위 → 왼쪽 아래 (방향 · 기울기는 그림에 들어 있음)
     * @param dist 보는 사람 눈에서 at 까지 거리 (겹을 앞뒤로 옮겨도 눈에는 딱 겹쳐 보이게 크기를 맞춤)
     */
    static void slashAt(ServerLevel level, Vec3 at, Vec3 dir, double dist, Weapon w, Obj style, boolean flip, boolean ok, double scale, double speed,
            RandomSource rnd) {
        slashAt(level, at, dir, dist, w, style, flip, ok, scale, speed, rnd, 0);
    }

    /** 같은 것 — 참격 그림을 turn 도 더 돌려서 (0.38.0 세로 베기) */
    static void slashAt(ServerLevel level, Vec3 at, Vec3 dir, double dist, Weapon w, Obj style, boolean flip, boolean ok, double scale, double speed,
            RandomSource rnd, double turn) {
        double size = style.num("size") * (ok ? gradeSize(w) : 0.7) * scale;
        String shape = style.str("shape");
        double spin = jitter(style, rnd) + turn;
        double life = style.num("life");
        double[] glow = ok ? rgb(style, "glow") : GREY;
        double[] aura = ok ? aura(w, style) : null;
        if (aura != null) {
            double k = 1;
            emit(level, sprite(shape, flip, "aura"), along(at, dir, k * LAYER_GAP), dir, speed, spin, size * (dist + k * LAYER_GAP) / dist, life, aura, 0.8);
        }
        emit(level, sprite(shape, flip, "glow"), at, dir, speed, spin, size, life, glow, ok ? 0.95 : 0.5);
        double k = -1;
        emit(level, sprite(shape, flip, "core"), along(at, dir, k * LAYER_GAP), dir, speed, spin, size * (dist + k * LAYER_GAP) / dist, life,
                ok ? (style.has("core") ? rgb(style, "core") : whiten(glow, 0.8)) : GREY, ok ? 1 : 0.5);
    }

    /** 공격 동작의 참격: 눈앞 가운데 (눈높이보다 SLASH.drop 아래) */
    private static void slashOnce(ServerPlayer sp, Weapon w, Obj style, boolean flip, boolean ok, double scale) {
        slashOnce(sp, w, style, flip, ok, scale, 0);
    }

    /** 같은 것 — 그림을 turn 도 더 돌려서 (0.38.0 세로 베기: SLASH.verticalTurn) */
    private static void slashOnce(ServerPlayer sp, Weapon w, Obj style, boolean flip, boolean ok, double scale, double turn) {
        Vec3 dir = sp.getViewVector(1F);
        Vec3 e = eye(sp);
        Vec3 at = along(new Vec3(e.x, e.y - SLASH.numOr("drop", 0), e.z), dir, style.num("dist"));
        slashAt(sp.level(), at, dir, style.num("dist"), w, style, flip, ok, scale, style.num("speed"), sp.getRandom(), turn);
    }

    /**
     * 0.38.0 회전 베기 (연타 3단 — 칼 · 마검 · 낫): 오른쪽에서 앞 → 왼쪽 → 뒤로 몸을 따라 도는 참격 여섯 + 가슴 높이 고리 + 휩쓰는 소리.
     * 둘레 적의 피해는 WeaponTraits (맞힌 피해 × MOTION.spin.ratio)
     */
    private static void spinSwing(ServerPlayer sp, Weapon w, Obj style, boolean ok) {
        ServerLevel level = sp.level();
        Vec3 c = sp.position();
        double yaw = Math.toRadians(sp.getYRot());
        Vec3 f = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 r = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        double[] glow = ok ? rgb(style, "glow") : GREY;
        double[] aura = ok ? aura(w, style) : null;
        double radius = Math.max(1.4, mmorpg.core.Motions.spinRange() * 0.62);
        double size = style.num("size") * (ok ? gradeSize(w) : 0.7) * 1.35;
        String shape = style.str("shape");
        for (int j = 0; j < 6; j++) {
            double a = j * Math.PI / 3; // 0 = 오른쪽, 90° = 앞 (왼쪽으로 돎)
            Vec3 out = r.scale(Math.cos(a)).add(f.scale(Math.sin(a)));
            Vec3 tangent = r.scale(-Math.sin(a)).add(f.scale(Math.cos(a)));
            Vec3 at = c.add(out.scale(radius)).add(0, 1.05, 0);
            Runnable draw = () -> {
                if (sp.isRemoved()) return;
                mmorpg.fabric.skill.SkillFx.arc(sp.level(), at, tangent, mmorpg.fabric.skill.Opt.of("shape", shape, "flip", false, "size", size, "life", 0.24,
                        "speed", 1.6, "spin", 90.0, "color", glow, "aura", aura, "basic", true)); // 2026-11-17 평타는 도트 다리 밖 (사용자 "도트로 하지말고")
            };
            Tasks.later(1 + j, draw); // 몸이 도는 빠르기에 맞춰 한 틱에 하나씩 (poses.json spin — 0.16 ~ 0.8 동안 한 바퀴)
        }
        emit(level, FxSprite.SHOCK_RING, c.add(0, 1.0, 0), Vec3.ZERO, 0, 0, mmorpg.core.Motions.spinRange() * 0.95, 0.32, glow, ok ? 0.75 : 0.4);
        sound(level, eye(sp), SoundEvents.PLAYER_ATTACK_SWEEP, 0.9, 0.8);
        Tasks.later(3, () -> {
            if (!sp.isRemoved()) sound(sp.level(), eye(sp), SoundEvents.SPEAR_ATTACK.value(), 0.8, 0.6);
        });
    }

    /** 0.40.0 회전 베기 (궤적이 그림): 휩쓰는 소리만 (spinSwing 과 같은 소리) */
    private static void spinSound(ServerPlayer sp) {
        sound(sp.level(), eye(sp), SoundEvents.PLAYER_ATTACK_SWEEP, 0.9, 0.8);
        Tasks.later(3, () -> {
            if (!sp.isRemoved()) sound(sp.level(), eye(sp), SoundEvents.SPEAR_ATTACK.value(), 0.8, 0.6);
        });
    }

    // ------------------------------------------------------------ 공격 동작 (slashSwing)

    /** 공격 동작 (허공 포함): 손에 든 근접 무기의 참격. ok = 요구 조건 (레벨 · 요구 스탯) 을 채웠는지 */
    public static void swing(ServerPlayer sp) {
        swing(sp, null);
    }

    /**
     * 같은 것 — m = 이 평타의 동작 (0.38.0 — 칼 · 마검 · 낫: 가로 베기 오른쪽 → 왼쪽 · 세로 베기 위 → 아래 · 회전 베기 둘레).
     * 0.40.0 참격 궤적: 궤적이 있는 평타 동작 (rules_more TRAIL.basic — 칼 · 마검 · 낫 · 단검 · 도끼 · 전투 망치 · 홀 · 0.42.0 창 가로 휘두르기) 은 클라이언트가 무기가 지나간 자리에 띠를 그리므로
     * 눈앞 초승달 참격 (회전 베기의 둘레 참격 · 고리, 단검 둘째 베기, 마검 룬 베기, 홀의 고리) 은 그리지 않고 소리 · 홀 빛 십자만. 창 찌르기 · 방패 밀치기 ·
     * 요구 조건이 모자란 회색 참격 (동작 없음) 은 그대로
     */
    public static void swing(ServerPlayer sp, MotionSystem.Swing m) {
        if (!SLASH.truthy("enabled")) return;
        Weapon w = RpgCombat.weaponOf(sp.getMainHandItem());
        if (w == null || !Combat.isMeleeWeapon(w)) return;
        Obj style = mmorpg.fabric.motion.SwingLook.styleFor(sp, w, styleOf(sp, w), tintOf(sp, w)); // 0.41.0 평타 강화 모습 (창 찌르기 · 방패 밀치기 색)
        if (style == null) return;
        boolean ok = RpgCombat.lackOf(sp, w).isEmpty();
        String motion = m != null ? m.motion() : "";
        boolean trail = ok && mmorpg.core.Motions.trailBasic(motion);
        // 2026-11-14 기본 평타 참격 판 (모드 없는 클라이언트에도 — 궤적 평타는 모드의 칼 궤적뿐이라 참격이 보이지 않았음): 몸 둘레 · 앞 큰 초승달.
        // 2판: 궤적이 없는 창 찌르기 · 방패 밀치기도 판 (slash_thrust · slash_bash — 예전 빛줄기 · 흰 고리 대신)
        boolean card = ok && BasicSlash.has(motion);
        if (trail || card) {
            try {
                // 2026-11-18 축복의 길: 연타의 마지막 타 (칼 둘째 · 대검 · 낫 셋째 · 창 둘째) 는 스킬급 마무리 (BasicFx)
                java.util.List<String> combo = mmorpg.core.Motions.combo(w.type());
                boolean finisher = m != null && combo.size() >= 2 && m.step() == combo.size();
                BasicSlash.swing(sp, w, style, motion, finisher);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[mmorpg] basic slash {}", motion, e);
            }
        }
        if (style.truthy("bash")) {
            if (trail || card) sound(sp.level(), eye(sp), SoundEvents.SPEAR_ATTACK.value(), 0.7, 0.6);
            else bashSwing(sp, w, style, ok);
            if (ok && style.truthy("holy")) holySwing(sp, w, style);
            return;
        }
        if (style.truthy("thrust")) {
            // 0.42.0 창 가로 휘두르기 (궤적이 그림): 휘두르는 소리만 — 찌르기는 예전 빛줄기
            if (trail) {
                sound(sp.level(), eye(sp), SoundEvents.PLAYER_ATTACK_SWEEP, 0.8, 0.75);
                sound(sp.level(), eye(sp), SoundEvents.SPEAR_ATTACK.value(), 0.75, 0.5);
            } else if (card) sound(sp.level(), eye(sp), SoundEvents.TRIDENT_THROW.value(), 1.3, 0.45); // 2026-11-14 찌르기 판 (빛줄기 대신)
            else thrustSwing(sp, w, style, ok);
            return;
        }
        if (motion.equals("spin")) {
            SIDE.put(sp.getUUID(), false);
            if (trail) spinSound(sp);
            else {
                slashOnce(sp, w, style, false, ok, 0.9);
                spinSwing(sp, w, style, ok);
            }
            return;
        }
        boolean flip = !SIDE.getOrDefault(sp.getUUID(), false);
        double turn = 0;
        if (motion.equals("slash_h")) flip = false; // 가로 베기: 늘 오른쪽 → 왼쪽
        else if (motion.equals("slash_hb")) flip = true; // 2026-11-14 반대 가로 베기: 왼쪽 → 오른쪽
        else if (motion.equals("slash_v") || motion.equals("gs_slam")) {
            flip = false;
            turn = SLASH.numOr("verticalTurn", -90); // 세로 베기: 그림을 세워 위 → 아래
        }
        SIDE.put(sp.getUUID(), flip);
        if (!trail) slashOnce(sp, w, style, flip, ok, 1, turn);
        final boolean side = flip;
        ServerLevel level = sp.level();
        Vec3 e = eye(sp);
        SoundEvent miss = SoundEvents.SPEAR_ATTACK.value();
        switch (w.type()) {
            case "dagger" -> {
                sound(level, e, miss, 1.7, 0.45);
                // 반대 방향으로 한 번 더 베어 X자 (0.40.0 궤적이면 소리만 — X 는 궤적이 그림)
                Tasks.later((int) style.numOr("second", 2), () -> {
                    if (sp.isRemoved()) return;
                    if (!trail) slashOnce(sp, w, style, !side, ok, 0.9);
                    sound(sp.level(), eye(sp), miss, 1.95, 0.35);
                });
            }
            case "axe" -> sound(level, e, miss, 0.6, 0.8);
            case "hammer" -> {
                sound(level, e, miss, 0.5, 0.85);
                sound(level, e, SoundEvents.MACE_SMASH_AIR, 0.8, 0.5);
            }
            // 낫: 넓은 초승달 하나 (0.25.2 — 양옆 작은 초승달 둘을 뺌: 사용자 "초승달 모양의 참격 하나만". 앞 120° 의 다른 적을 베는 것은 그대로 — WeaponTraits)
            case "scythe" -> sound(level, e, miss, 0.75, 0.7);
            case "greatsword" -> {
                sound(level, e, miss, 0.85, 0.75);
                if (ok && style.has("rune") && !trail) Tasks.later(1, () -> {
                    if (!sp.isRemoved()) runeSlash(sp, w, style, side);
                });
            }
            default -> sound(level, e, miss, 1.15, 0.6);
        }
    }

    /** 마검의 안쪽 룬 베기: 같은 방향의 가는 하늘빛 베기 (빛 + 흰 심지), 조금 작고 가깝게 */
    private static void runeSlash(ServerPlayer sp, Weapon w, Obj style, boolean flip) {
        Vec3 dir = sp.getViewVector(1F);
        Vec3 e = eye(sp);
        double dist = style.num("dist") - 0.15;
        Vec3 at = along(new Vec3(e.x, e.y - SLASH.numOr("drop", 0), e.z), dir, dist);
        double size = style.num("size") * 0.78 * gradeSize(w);
        double spin = jitter(style, sp.getRandom());
        double life = style.num("life") * 0.85;
        double[] rune = rgb(style, "rune");
        emit(sp.level(), sprite("thin", flip, "glow"), at, dir, style.num("speed"), spin, size, life, rune, 0.9);
        emit(sp.level(), sprite("thin", flip, "core"), along(at, dir, -LAYER_GAP), dir, style.num("speed"), spin, size * (dist - LAYER_GAP) / dist, life,
                whiten(rune, 0.75), 1);
    }

    /** 성스러운 홀 (12단계): 금빛 고리 안에 빛 십자가 번쩍 (rpg:rfx_flare 별빛 — 1인칭 화면을 덮지 않게 작게) */
    private static void holySwing(ServerPlayer sp, Weapon w, Obj style) {
        Vec3 dir = sp.getViewVector(1F);
        Vec3 e = eye(sp);
        Vec3 at = along(new Vec3(e.x, e.y - SLASH.numOr("drop", 0), e.z), dir, style.num("dist") + 0.05);
        double[] glow = rgb(style, "glow");
        mmorpg.fabric.rune.RuneKit.rfx2(sp.level(), "flare", at, mmorpg.fabric.skill.Opt.of("size", 0.32 * gradeSize(w), "life", 0.22, "fade", 0.6, "spin", 45.0),
                glow, WHITE, new int[] {0, 1}, null);
    }

    /** 성스러운 홀로 맞힘 (12단계): 대상 앞 금빛 십자 별빛 + 발밑에서 솟는 빛줄기 (치명타는 크고 하얗게) */
    private static void holyHit(ServerLevel level, ServerPlayer attacker, LivingEntity victim, Vec3 mid, Weapon w, boolean crit, Obj style) {
        Vec3 to = mid.subtract(eye(attacker));
        double len = Math.max(1e-6, to.length());
        Vec3 u = to.scale(1 / len);
        Vec3 at = along(mid, u, -Math.min(0.45, len * 0.5));
        double[] glow = crit ? rgb(style, "critColor") : rgb(style, "glow");
        double size = (crit ? 0.95 : 0.7) * gradeSize(w);
        mmorpg.fabric.rune.RuneKit.rfx2(level, "flare", at, mmorpg.fabric.skill.Opt.of("size", size, "life", crit ? 0.34 : 0.26, "fade", 0.6, "spin", 45.0, "grow", 0.3),
                glow, WHITE, new int[] {0, 1}, null);
        Vec3 feet = victim.position();
        mmorpg.fabric.rune.RuneKit.rfx(level, "rays", feet, mmorpg.fabric.skill.Opt.of("size", crit ? 2.4 : 1.7, "life", 0.4, "fade", 0.6, "color", glow, "alpha", 0.8,
                "cell", 0.0));
        sound(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, crit ? 0.8 : 1.3, crit ? 1.0 : 0.6);
    }

    /** 방패 치기: 눈앞에서 퍼지며 사라지는 고리 (영웅 · 초월은 바깥에 등급 빛 고리) */
    private static void bashSwing(ServerPlayer sp, Weapon w, Obj style, boolean ok) {
        ServerLevel level = sp.level();
        Vec3 dir = sp.getViewVector(1F);
        Vec3 e = eye(sp);
        double dist = style.num("dist");
        Vec3 at = along(new Vec3(e.x, e.y - SLASH.numOr("drop", 0), e.z), dir, dist);
        double size = style.num("size") * (ok ? gradeSize(w) : 0.7);
        double[] aura = ok ? aura(w, style) : null;
        if (aura != null) {
            double k = dist + LAYER_GAP;
            emit(level, FxSprite.BASH_RING, along(at, dir, LAYER_GAP), dir, style.num("speed"), 0, size * 1.18 * k / dist, style.num("life") * 1.1, aura, 0.75);
        }
        emit(level, FxSprite.BASH_RING, at, dir, style.num("speed"), 0, size, style.num("life"), ok ? rgb(style, "glow") : GREY, ok ? 0.9 : 0.5);
        sound(level, e, SoundEvents.SPEAR_ATTACK.value(), 0.7, 0.6);
    }

    /** 창 찌르기 (SLASH 의 thrust — 애드온 궁니르 · 12단계 창): 눈앞으로 곧게 뻗는 빛줄기 (색 빛 + 흰 심지, 초월 기운) — 활 빛줄기 그림 */
    private static void thrustSwing(ServerPlayer sp, Weapon w, Obj style, boolean ok) {
        ServerLevel level = sp.level();
        Vec3 dir = sp.getViewVector(1F);
        Vec3 e = eye(sp);
        Vec3 at = along(new Vec3(e.x, e.y - SLASH.numOr("drop", 0) - 0.1, e.z), dir, style.num("dist") + style.num("length"));
        double grade = ok ? gradeSize(w) : 0.7;
        double[] glow = ok ? rgb(style, "glow") : GREY;
        double[] aura = ok ? aura(w, style) : null;
        if (aura != null) shot(level, at, dir, style, grade, aura, style.num("thick") * 2.2, 0.7);
        shot(level, at, dir, style, grade, glow, style.num("thick") * 1.4, 0.95);
        shot(level, at, dir, style, grade, ok ? rgb(style, "core") : GREY, style.num("thick") * 0.5, 1);
        sound(level, e, SoundEvents.TRIDENT_THROW.value(), 1.3, 0.45);
    }

    private static void shot(ServerLevel level, Vec3 at, Vec3 dir, Obj style, double grade, double[] c, double thick, double alpha) {
        Fx.fx(level, at, new FxOptions(FxOptions.ARROW_SHOT, -1, dir, (float) style.num("speed"), (float) (style.num("length") * grade), (float) (thick * grade),
                (float) style.num("life"), 0F, 0F, 0F, 1F, FxOptions.argb(c[0], c[1], c[2], alpha)));
    }

    // ------------------------------------------------------------ 맞혔을 때 (slashHit)

    /**
     * 피해가 실제로 들어간 근접 공격의 연출 (DamageNumbers 가 부름).
     * @param crit 치명타였는지
     */
    public static void hit(ServerPlayer attacker, LivingEntity victim, Weapon w, boolean crit) {
        if (!SLASH.truthy("enabled") || !Combat.isMeleeWeapon(w) || victim.isRemoved()) return;
        if (!(victim.level() instanceof ServerLevel level)) return;
        Obj style = mmorpg.fabric.motion.SwingLook.styleFor(attacker, w, styleOf(attacker, w), tintOf(attacker, w)); // 0.41.0 평타 강화 모습 (맞힘 · 치명타 색)
        Vec3 head = victim.getEyePosition();
        Vec3 mid = new Vec3(head.x, head.y - 0.45, head.z);
        Vec3 dir = attacker.getViewVector(1F);
        Vec3 e = eye(attacker);
        RandomSource rnd = attacker.getRandom();
        // 2026-11-14 기본 평타 참격 판이 나간 휘두르기 (BasicSlash): 맞은 적마다의 흰 고리 · 섬광 · 벗어난 자리 참격은 그리지 않음 — 범위로 맞은 적마다 크게 떠서
        // 모드 없는 클라이언트에서 흰 네모 원판으로 참격을 덮었음 (영상 CI 43595133077 창 · 홀). 치명타 · 발밑 충격 · 홀 빛 십자 · 소리는 그대로
        MotionSystem.Swing sw = MotionSystem.last(attacker);
        boolean card = sw != null && Tasks.now() - sw.tick() <= 3 && BasicSlash.has(sw.motion());
        // 2026-11-26 사용자 "피격시 나오는 이펙트를 지워" (평타만): 맞은 적에 그리는 것 (맞은 자리 섬광 · 밀치기 · 찌르기 폭발 · 홀 빛 · 벗어난 자리 참격 · 도끼 ·
        // 망치 발밑 고리 · 흙먼지 · 마검 룬 불꽃 · 치명타 참격 · 화면 흔들림) 은 SLASH.hitFx 가 켜졌을 때만 — 소리는 그대로. 치명타는 노란 숫자로 보임
        if (!SLASH.truthy("hitFx")) {
            hitSounds(level, attacker, mid, victim, w, crit, style);
            return;
        }
        // 2026-11-14 2판: 판이 나간 휘두르기가 맞힌 적마다 맞은 자리 섬광 (hit_spark — 고해상도 빛살 · 고리, 예전 흰 도트 고리 대신)
        if (card && style != null) BasicSlash.hitSpark(attacker, victim, style, crit);
        if (style != null && style.truthy("bash")) {
            if (!card) bashHit(level, attacker, mid, w, crit, style, rnd);
            else sound(level, mid, SoundEvents.SHIELD_BLOCK.value(), crit ? 0.7 : 0.85, 0.9); // 판이 나간 밀치기 · 내려치기도 맞은 소리는 그대로
            if (style.truthy("holy")) holyHit(level, attacker, victim, mid, w, crit, style);
            if (crit) sound(level, mid, SoundEvents.PLAYER_ATTACK_CRIT, 1.0, 0.7);
            return;
        }
        if (style != null && style.truthy("thrust")) {
            if (!card) thrustHit(level, attacker, mid, w, crit, style, rnd);
            else sound(level, mid, SoundEvents.TRIDENT_HIT, crit ? 0.8 : 1.1, 0.8);
            if (crit) sound(level, mid, SoundEvents.PLAYER_ATTACK_CRIT, 1.0, 0.7);
            return;
        }
        // 화면 가운데에서 벗어난 대상을 맞혔으면 맞은 자리에도 참격 (가운데 참격과 같은 방향) — 낫은 빼고 (0.25.2: 넓은 초승달 하나가 앞 120° 를 덮음 · 참격은 하나만)
        if (style != null && !card && !w.type().equals("scythe") && offAxisDegrees(e, dir, victim) > SLASH.numOr("offAxis", 12)) {
            Vec3 to = mid.subtract(e);
            double len = to.length();
            if (len > 0.6) {
                Vec3 u = to.scale(1 / len);
                double d = Math.max(0.6, len - 0.4);
                slashAt(level, along(e, u, d), u, d, w, style, SIDE.getOrDefault(attacker.getUUID(), false), true, 0.7, 0, rnd);
            }
        }
        if (w.type().equals("axe")) {
            Vec3 feet = victim.position();
            // 발밑 고리: 도끼 색 (모양이 따로 있으면 그 색 — 세계수의 도끼 잎빛)
            Obj axe = style != null && style.has("glow") ? style : SLASH.obj("axe");
            emit(level, FxSprite.SHOCK_RING, new Vec3(feet.x, feet.y + 0.08, feet.z), Vec3.ZERO, 0, 0, crit ? 1.6 : 1.0, crit ? 0.5 : 0.35, rgb(axe, "glow"), 0.9);
            sound(level, feet, SoundEvents.MACE_SMASH_GROUND, crit ? 0.9 : 1.2, crit ? 0.9 : 0.5);
            if (SLASH.truthy("cameraShake")) RpgNet.shake(attacker, crit ? 0.35 : 0.12, crit ? 0.2 : 0.1);
        }
        if (w.type().equals("hammer") && style != null) {
            // 전투 망치: 발밑 충격파 둘 (안쪽 금빛 · 바깥 흰빛) + 흙먼지, 화면이 크게 흔들림 (내려찍기 — 둘레의 다른 적도 맞음: WeaponTraits)
            Vec3 feet = victim.position();
            double r = Math.max(1, w.typeDef().objOrNull("quake") != null ? w.typeDef().obj("quake").num("radius") : 2);
            double[] glow = rgb(style, "glow");
            emit(level, FxSprite.SHOCK_RING, new Vec3(feet.x, feet.y + 0.08, feet.z), Vec3.ZERO, 0, 0, r * (crit ? 1.0 : 0.8), crit ? 0.5 : 0.38, glow, 0.95);
            double[] outer = style.has("core") ? rgb(style, "core") : WHITE;
            emit(level, FxSprite.SHOCK_RING, new Vec3(feet.x, feet.y + 0.1, feet.z), Vec3.ZERO, 0, 0, r * (crit ? 1.35 : 1.1), crit ? 0.42 : 0.3, outer, 0.6);
            mmorpg.fabric.skill.SkillFx.fx(level, "rpg:dust", new Vec3(feet.x, feet.y + 0.3, feet.z), mmorpg.fabric.skill.Opt.of("size", r * 0.8, "life", 0.6, "color",
                    new double[] {0.62, 0.52, 0.4}, "alpha", 0.75));
            sound(level, feet, SoundEvents.MACE_SMASH_GROUND, crit ? 0.7 : 0.9, crit ? 1.0 : 0.7);
            if (SLASH.truthy("cameraShake")) RpgNet.shake(attacker, crit ? 0.4 : 0.18, crit ? 0.22 : 0.12);
        }
        if (w.type().equals("greatsword") && style != null && style.has("rune")) {
            // 마검: 맞힌 자리에 칼날 룬의 하늘빛 불꽃
            double[] rune = rgb(style, "rune");
            Fx.fx(level, along(mid, dir, -0.2), new FxOptions(FxOptions.ARROW_SPARK, -1, dir, 0F, 0.32F, 0F, 0.18F, 0F, 0F, 0F, 1F,
                    FxOptions.argb(rune[0], rune[1], rune[2], 1)));
        }
        if (!crit) return;
        Vec3 front = along(mid, dir, -LAYER_GAP);
        switch (w.type()) {
            case "dagger" -> {
                double[][] c = critColors(style, new double[] {1.0, 0.35, 0.3}, new double[] {1.0, 0.95, 0.8});
                emit(level, FxSprite.SLASH_X, mid, dir, 0, 0, 0.8, 0.28, c[0], 1);
                emit(level, FxSprite.SLASH_X, front, dir, 0, 0, 0.55, 0.22, c[1], 1);
            }
            case "sword" -> {
                double spin = (rnd.nextDouble() * 2 - 1) * 40;
                boolean l = rnd.nextBoolean();
                double[][] c = critColors(style, new double[] {1.0, 0.85, 0.35}, new double[] {1.0, 1.0, 0.9});
                emit(level, sprite("arc", l, "glow"), mid, dir, 0, spin, 1.1, 0.25, c[0], 0.95);
                emit(level, sprite("arc", l, "core"), front, dir, 0, spin, 1.1, 0.25, c[1], 1);
            }
            case "scythe" -> {
                // 낫 치명타: 휘두른 쪽의 큰 초승달 하나 (0.25.2 — 둘이 X 로 엇갈리던 것을 하나로: 낫은 늘 초승달 참격 하나)
                double spin = (rnd.nextDouble() * 2 - 1) * 25;
                boolean l = SIDE.getOrDefault(attacker.getUUID(), false);
                double[][] c = critColors(style, style != null ? rgb(style, "glow") : new double[] {0.66, 0.5, 1}, new double[] {0.95, 0.9, 1});
                emit(level, sprite("arc", l, "glow"), mid, dir, 0, spin, 1.4, 0.28, c[0], 0.95);
                emit(level, sprite("arc", l, "core"), front, dir, 0, spin, 1.39, 0.26, c[1], 1);
            }
            case "greatsword" -> {
                double spin = (rnd.nextDouble() * 2 - 1) * 30;
                boolean l = rnd.nextBoolean();
                double[][] c = critColors(style, new double[] {0.62, 0.36, 0.9}, new double[] {1.0, 0.92, 0.88});
                emit(level, FxSprite.SLASH_X, mid, dir, 0, 0, 0.95, 0.28, c[0], 1);
                double[] glow = style != null ? rgb(style, "glow") : new double[] {0.96, 0.52, 0.5};
                emit(level, sprite("heavy", l, "glow"), along(mid, dir, -LAYER_GAP), dir, 0, spin, 1.2, 0.26, glow, 0.95);
                emit(level, sprite("heavy", l, "core"), along(front, dir, -LAYER_GAP), dir, 0, spin, 1.19, 0.26, c[1], 1);
            }
            default -> {}
        }
        sound(level, mid, SoundEvents.PLAYER_ATTACK_CRIT, 1.0, 0.7);
    }

    /** 2026-11-26 평타가 맞은 적에 그림을 그리는지 (SLASH.hitFx — 사용자 "피격시 나오는 이펙트를 지워": 끔) */
    public static boolean hitFx() {
        return SLASH.truthy("hitFx");
    }

    /** 2026-11-26 맞힘 그림 없이 소리만 (hit 의 갈래마다 같은 소리 — 밀치기 · 홀 · 찌르기 · 도끼 · 망치 · 치명타) */
    private static void hitSounds(ServerLevel level, ServerPlayer attacker, Vec3 mid, LivingEntity victim, Weapon w, boolean crit, Obj style) {
        if (style != null && style.truthy("bash")) {
            sound(level, mid, SoundEvents.SHIELD_BLOCK.value(), crit ? 0.7 : 0.85, 0.9);
            if (style.truthy("holy")) sound(level, mid, SoundEvents.AMETHYST_BLOCK_CHIME, crit ? 0.8 : 1.3, crit ? 1.0 : 0.6);
        } else if (style != null && style.truthy("thrust")) {
            sound(level, mid, SoundEvents.TRIDENT_HIT, crit ? 0.8 : 1.1, 0.8);
        } else if (w.type().equals("axe")) {
            sound(level, victim.position(), SoundEvents.MACE_SMASH_GROUND, crit ? 0.9 : 1.2, crit ? 0.9 : 0.5);
        } else if (w.type().equals("hammer") && style != null) {
            sound(level, victim.position(), SoundEvents.MACE_SMASH_GROUND, crit ? 0.7 : 0.9, crit ? 1.0 : 0.7);
        }
        if (crit) sound(level, mid, SoundEvents.PLAYER_ATTACK_CRIT, 1.0, 0.7);
    }

    /** 방패 치기 맞힘: 대상 몸 앞 (공격자 쪽) 에 가시 달린 충격 폭발 + 흰 고리 + 방패 소리, 치명타는 금빛으로 크고 길게 */
    private static void bashHit(ServerLevel level, ServerPlayer attacker, Vec3 mid, Weapon w, boolean crit, Obj style, RandomSource rnd) {
        Vec3 to = mid.subtract(eye(attacker));
        double len = Math.max(1e-6, to.length());
        Vec3 u = to.scale(1 / len);
        Vec3 at = along(mid, u, -Math.min(0.4, len * 0.5));
        double size = style.num("hitSize") * gradeSize(w) * (crit ? 1.35 : 1);
        double life = style.num("hitLife") * (crit ? 1.25 : 1);
        emit(level, FxSprite.BASH_BURST, at, u, 0, jitter(style, rnd), size, life, crit ? rgb(style, "critColor") : whiten(rgb(style, "glow"), 0.35), 0.95);
        emit(level, FxSprite.BASH_RING, along(at, u, -LAYER_GAP), u, 0, 0, size * 0.55, life * 0.8, WHITE, 0.9);
        sound(level, at, SoundEvents.SHIELD_BLOCK.value(), crit ? 0.7 : 0.85, 0.9);
        if (SLASH.truthy("cameraShake")) RpgNet.shake(attacker, crit ? 0.2 : 0.08, crit ? 0.15 : 0.08);
    }

    /** 창으로 맞혔을 때: 대상 앞에 얼음빛 섬광 + 흰 고리 (치명타는 금빛 · 크게) */
    private static void thrustHit(ServerLevel level, ServerPlayer attacker, Vec3 mid, Weapon w, boolean crit, Obj style, RandomSource rnd) {
        Vec3 to = mid.subtract(eye(attacker));
        double len = Math.max(1e-6, to.length());
        Vec3 u = to.scale(1 / len);
        Vec3 at = along(mid, u, -Math.min(0.35, len * 0.5));
        double size = style.num("hitSize") * gradeSize(w) * (crit ? 1.4 : 1);
        double[] critGlow = critColors(style, new double[] {1.0, 0.85, 0.35}, WHITE)[0];
        emit(level, FxSprite.BASH_BURST, at, u, 0, rnd.nextDouble() * 360, size, crit ? 0.3 : 0.22, crit ? critGlow : rgb(style, "glow"), 0.95);
        emit(level, FxSprite.BASH_RING, along(at, u, -LAYER_GAP), u, 0, 0, size * 0.6, 0.2, WHITE, 0.9);
        sound(level, at, SoundEvents.TRIDENT_HIT, crit ? 0.8 : 1.1, 0.8);
    }

    /** 보는 방향에서 대상이 얼마나 벗어났는지 (도): 발 ~ 머리 사이에서 가장 가까운 곳, 몸 폭만큼 빼줌 */
    static double offAxisDegrees(Vec3 eye, Vec3 dir, Entity victim) {
        Vec3 feet = victim.position();
        Vec3 head = victim.getEyePosition();
        double best = -1;
        double dist = 1;
        for (int i = 0; i <= 4; i++) {
            double s = i / 4.0;
            Vec3 p = new Vec3(feet.x + (head.x - feet.x) * s, feet.y + 0.1 + (head.y - feet.y - 0.1) * s, feet.z + (head.z - feet.z) * s);
            Vec3 v = p.subtract(eye);
            double len = v.length();
            if (len < 1e-9) len = 1;
            double dot = v.dot(dir) / len;
            if (dot > best) {
                best = dot;
                dist = len;
            }
        }
        double angle = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, best))));
        return angle - Math.toDegrees(Math.atan(0.35 / Math.max(0.5, dist)));
    }
}
