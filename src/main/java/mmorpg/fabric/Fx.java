package mmorpg.fabric;

import java.util.List;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.core.Weapon;
import mmorpg.core.Weapons;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * 연출 (fx.js · combat.js 의 파티클 · 소리). 활 빛줄기 · 마법진 · 맞힘은 애드온 그림 그대로 (mmorpg:fx 파티클 — 클라이언트가 그림),
 * 완드 궤적 · 치명타 불꽃 등 애드온도 바닐라 파티클을 쓰는 것은 자바의 같은 파티클.
 * 0.12.8: 영웅 · 초월 활 · 완드는 무기 디자인 색 (rules_more LOOK → SLASH 의 glow · core — 등급 색 대신): 화살 빛줄기에 흰 심지 한 줄,
 * 마법진 · 번쩍임은 그 색, 완드 궤적은 바닐라 파티클 대신 그 색의 빛줄기 (활의 지나간 자리 선 조각) + 0.4칸마다 떠오르는 빛 방울,
 * 맞은 자리는 그 색의 번쩍임 + 튀는 불꽃
 */
public final class Fx {
    private Fx() {}

    private static final Obj BOW = Rules.get().obj("BOW");
    private static final Obj WAND = Rules.get().obj("WAND");
    private static final Obj SLASH = Rules.get().obj("SLASH");

    public static void sound(ServerLevel level, Vec3 at, SoundEvent sound, double pitch, double volume) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, (float) volume, (float) pitch);
    }

    public static void particle(ServerLevel level, ParticleOptions p, Vec3 at, int count, double spread, double speed) {
        level.sendParticles(p, at.x, at.y, at.z, count, spread, spread, spread, speed);
    }

    /** 등급 크기 배율 (SLASH.gradeSize) */
    static double gradeSize(int gradeIndex) {
        List<Double> s = SLASH.numbersOrNull("gradeSize");
        return s != null && gradeIndex >= 0 && gradeIndex < s.size() ? s.get(gradeIndex) : 1;
    }

    /**
     * 치명타 (fx.js critFx): 강한 공격 소리 + 모루 소리 (작게). 2026-11-26 사용자 "마크 파티클은 최소한으로" · "피격시 나오는 이펙트를 지워" (평타): 머리의 바닐라
     * 치명타 불꽃 (crit 14) 은 뺌 — 치명타는 노란 숫자로 보임
     */
    public static void crit(Entity victim) {
        if (!(victim.level() instanceof ServerLevel level)) return;
        Vec3 at = victim.getEyePosition();
        sound(level, at, SoundEvents.PLAYER_ATTACK_STRONG, 1.1, 1);
        sound(level, at, SoundEvents.ANVIL_LAND, 2.0, 0.25);
    }

    /** 방패 막기 (fx.js blockFx): 바라보는 쪽 앞에 불꽃 + 방패 소리 */
    public static void block(ServerPlayer sp) {
        Vec3 d = sp.getViewVector(1F);
        Vec3 h = sp.getEyePosition();
        Vec3 at = new Vec3(h.x + d.x * 0.8, h.y - 0.4, h.z + d.z * 0.8);
        particle(sp.level(), ParticleTypes.CRIT, at, 10, 0.15, 0.3);
        sound(sp.level(), at, SoundEvents.SHIELD_BLOCK.value(), 1, 1);
    }

    /** 스탯을 찍었을 때 (statui.js): 토템 반짝이 */
    public static void statUp(ServerPlayer sp) {
        Vec3 h = sp.getEyePosition();
        particle(sp.level(), ParticleTypes.TOTEM_OF_UNDYING, new Vec3(h.x, h.y - 0.6, h.z), 16, 0.3, 0.25);
    }

    // ------------------------------------------------------------ 이펙트 그림 (mmorpg:fx — 애드온 그림 그대로, 클라이언트가 그림)

    /** 등급 색 (config [[r,g,b], …] 0~1) */
    static double[] gradeRgb(Obj cfg, int gradeIndex) {
        List<Object> colors = cfg.list("color");
        Object c = gradeIndex >= 0 && gradeIndex < colors.size() ? colors.get(gradeIndex) : colors.get(0);
        List<?> rgb = (List<?>) c;
        return new double[] {((Number) rgb.get(0)).doubleValue(), ((Number) rgb.get(1)).doubleValue(), ((Number) rgb.get(2)).doubleValue()};
    }

    static int argb(double[] rgb, double alpha) {
        return FxOptions.argb(rgb[0], rgb[1], rgb[2], alpha);
    }

    private static double[] rgbOf(Obj o, String key) {
        List<Object> c = o.list(key);
        return new double[] {((Number) c.get(0)).doubleValue(), ((Number) c.get(1)).doubleValue(), ((Number) c.get(2)).doubleValue()};
    }

    /** 활 · 완드 평타의 색: 빛 (빛줄기 · 마법진) · 심지 (가운데 밝은 줄 — 없으면 null) · rich = 완드 광선에 빛 방울까지 (영웅 · 초월 · 평타 강화 모습) */
    record ShotTint(double[] glow, double[] core, boolean rich) {}

    /** 빛 방울까지 그리는 무기 (영웅 · 초월) */
    static boolean rich(Weapon w) {
        return w.gradeIndex() >= 3;
    }

    /**
     * 원거리 평타 색: 쏘는 사람 · 무기의 색 ({@link Slash#shotTint} — {@link #pushTint}). 그것이 없으면 (색이 없는 예전 무기) 영웅 · 초월은 무기 모양 (LOOK → SLASH) 의
     * glow · core (0.12.8), 그 밖에는 등급 색 (cfg = BOW · WAND 의 color)
     */
    static ShotTint shotTint(Obj cfg, Weapon w) {
        if (tint != null) return tint;
        Obj s = w.look() == null ? null : Weapons.slashStyle(w.look());
        if (s == null || !s.has("glow")) return new ShotTint(gradeRgb(cfg, w.gradeIndex()), null, false);
        double[] core = s.has("core") ? rgbOf(s, "core") : null;
        return new ShotTint(rgbOf(s, "glow"), core, core != null);
    }

    /** 지금 그리는 활 · 완드 평타의 색 (쏘는 사람마다 — 2차 직업 · 무기 · 평타 강화 모습) */
    private static ShotTint tint;

    /** 0.41.0 이제부터 그리는 활 · 완드 평타의 색을 t 로 (null = 무기 · 등급 색) — 돌려준 앞 값으로 {@link #popTint} (try/finally). 서버 스레드 하나라 정적 값으로 충분 */
    static ShotTint pushTint(ShotTint t) {
        ShotTint prev = tint;
        tint = t;
        return prev;
    }

    static void popTint(ShotTint prev) {
        tint = prev;
    }

    /** 시험 (2027-01-01): 마지막 활 화살 · 완드 광선의 색 */
    public static double[] lastShotGlow;
    public static double[] lastShotCore;

    private static void note(ShotTint t) {
        lastShotGlow = t.glow();
        lastShotCore = t.core();
    }

    /** 이펙트 하나를 그 자리 둘레 (늘 보이게) 에 보냄 */
    public static void fx(ServerLevel level, Vec3 at, FxOptions o) {
        level.sendParticles(o, true, true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
    }

    /** 그림 파티클 종류 (FxOptions.kind 0 ~ 4) → 같은 변수의 애드온 파티클 (애드온 그림 그대로) */
    public static final String[] ADDON_KIND = {"rpg:arrow_shot", "rpg:arrow_trail", "rpg:arrow_spark", "rpg:magic_circle", "rpg:magic_circle_flash"};
    /** 시험: 모드 없는 클라이언트에 애드온 그림 (글자 표시) 으로 보낸 활 · 완드 평타 그림 수 */
    public static int basicBridged;

    /**
     * 2026-11-26 사용자 "마크 파티클은 최소한으로" (평타 — 활 · 완드): 활 · 완드 평타의 그림 파티클 (빛줄기 · 지나간 자리 선 · 불꽃 · 마법진 · 마법진 번쩍임) 은
     * 모드 없는 클라이언트에서 비슷한 바닐라 파티클 (끝막대 · 초록 별 · 혼불 · 마녀 · 치명타 별 — VanillaParticles) 로 바뀌어 보였음 (CI 45787275345 영상 —
     * 활 · 완드 평타의 초록 별 · 흰 점). 모드 클라이언트에는 그대로, 모드 없는 클라이언트에는 같은 변수의 애드온 파티클 (ADDON_KIND) 을 서버가 계산한 글자 표시로
     * (vfx.PBridge — 애드온 그림 그대로). plain = 모드 없는 클라이언트에도 그림 (false 면 모드 클라이언트만 — 글자 표시 수를 줄일 때)
     */
    static void fxBasic(ServerLevel level, Vec3 at, FxOptions o, boolean plain) {
        java.util.List<ServerPlayer> vanilla = null;
        for (ServerPlayer sp : level.players()) {
            if (mmorpg.fabric.vanilla.VanillaClients.isModded(sp)) {
                level.sendParticles(sp, o, true, true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            } else if (plain) {
                if (vanilla == null) vanilla = new java.util.ArrayList<>(2);
                vanilla.add(sp);
            }
        }
        if (vanilla == null) return;
        AddonParticleOptions a = addonOf(o);
        if (a == null) return;
        basicBridged++;
        mmorpg.fabric.vfx.PBridge.spawn(level, a, at, vanilla);
    }

    static void fxBasic(ServerLevel level, Vec3 at, FxOptions o) {
        fxBasic(level, at, o, true);
    }

    /** 그림 파티클 (빛줄기 · 지나간 자리 선 · 불꽃 · 마법진 · 마법진 번쩍임) → 같은 변수의 애드온 파티클 (없으면 null) */
    public static AddonParticleOptions addonOf(FxOptions o) {
        if (o == null || o.kind() < 0 || o.kind() >= ADDON_KIND.length) return null;
        int p = AddonFxTable.particle(ADDON_KIND[o.kind()]);
        if (p < 0) return null;
        int c = o.color();
        double[] rgb = {(c >> 16 & 0xFF) / 255.0, (c >> 8 & 0xFF) / 255.0, (c & 0xFF) / 255.0};
        return AddonFx.vars().vec("dir", o.dir()).set("speed", o.speed()).set("size", o.size()).set("thick", o.thick()).set("life", o.life())
                .set("delay", o.delay()).set("grow", o.grow()).set("spin", o.spin()).set("progress", o.progress()).color("color", rgb, (c >>> 24) / 255.0)
                .options(p);
    }

    // ------------------------------------------------------------ 활 (combat.js arrowFx · arrowImpactFx)

    /** 빛줄기 모양 (combat.js SHOT): 반 길이 · 반 두께 · 지나간 자리 선 조각 간격 · 반 길이 · 반 두께 · 사라지는 시간 */
    static final double SHOT_HALF = 1.1;
    static final double SHOT_THICK = 0.2;
    static final double SEG_GAP = 0.5;
    static final double SEG_HALF = 0.3;
    static final double SEG_THICK = 0.08;
    static final double SEG_FADE = 0.4;

    /**
     * 화살 연출 (쏘는 순간 한 번에): 날아가는 빛줄기 + 빛줄기 가운데가 지나가는 순간 켜져 가늘어지며 사라지는 선 조각.
     * 빛줄기 앞끝이 수명이 끝날 때 조준점에 닿음 (RpgCombat.arrowShot).
     */
    static void arrowFx(ServerLevel level, RpgCombat.Path path, RpgCombat.Shot shot, Weapon w) {
        ShotTint cs = shotTint(BOW, w);
        note(cs);
        double[] c = cs.glow();
        Vec3 d = path.dir();
        float thick = (float) (SHOT_THICK * (shot.half() / SHOT_HALF));
        fxBasic(level, path.from().add(d.scale(shot.half())), new FxOptions(FxOptions.ARROW_SHOT, -1, d, (float) shot.speed(), (float) shot.half(), thick,
                (float) shot.life(), 0F, 0F, 0F, 1F, argb(c, 1)));
        // 빛줄기 가운데 심지 한 줄 (뒤에 보냄 — 위에 그려짐): 0.12.8 영웅 · 초월, 2027-01-01 부터 모든 무기 (2차 직업이면 든 무기의 색)
        if (cs.core() != null) fxBasic(level, path.from().add(d.scale(shot.half())), new FxOptions(FxOptions.ARROW_SHOT, -1, d, (float) shot.speed(),
                (float) (shot.half() * 0.9), thick * 0.38F, (float) shot.life(), 0F, 0F, 0F, 1F, argb(cs.core(), 1)));
        for (double s = SEG_GAP / 2; s <= path.length() - 0.1; s += SEG_GAP) {
            double delay = shot.speed() > 0 ? Math.max(0, (s - shot.half()) / shot.speed()) : 0;
            fxBasic(level, path.from().add(d.scale(s)), new FxOptions(FxOptions.ARROW_TRAIL, -1, d, 0F, (float) SEG_HALF, (float) SEG_THICK,
                    (float) (delay + SEG_FADE), (float) delay, 0F, 0F, 1F, argb(c, 0.9)));
        }
        // 2027-01-01 지나간 자리의 심지 (카드 "섞기" — 2차 직업이면 든 무기의 색): 날아가는 빛줄기는 2 ~ 4틱이면 지나가 그 심지가 눈에 남지 않음 → 선 조각 위에 같은 그림을
        // 길게 늘인 가는 줄 하나 (반쯤 날아갔을 때 켜져 선 조각과 함께 가늘어지며 사라짐)
        if (cs.core() != null && path.length() > 1) {
            double delay = shot.life() * 0.5;
            fxBasic(level, path.from().add(d.scale(path.length() / 2)), new FxOptions(FxOptions.ARROW_TRAIL, -1, d, 0F, (float) (path.length() / 2), (float) (SEG_THICK * 0.45),
                    (float) (delay + SEG_FADE), (float) delay, 0F, 0F, 1F, argb(cs.core(), 1)));
        }
    }

    /** 맞은 자리: 커지며 사라지는 번쩍임 + 쏜 쪽으로 튀는 불꽃 8개 */
    static void arrowImpact(ServerLevel level, Vec3 at, Vec3 dir, Weapon w) {
        ShotTint cs = shotTint(BOW, w);
        double[] c = cs.glow();
        fx(level, at, new FxOptions(FxOptions.ARROW_SPARK, -1, dir, 0F, 0.45F, 0F, 0.15F, 0F, 1.6F, 0F, 1F, argb(c, 0.95)));
        if (cs.core() != null) fx(level, at, new FxOptions(FxOptions.ARROW_SPARK, -1, dir, 0F, 0.22F, 0F, 0.12F, 0F, 1.4F, 0F, 1F, argb(cs.core(), 1)));
        Vec3 u = dir.cross(Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 v = u.cross(dir);
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4;
            Vec3 sd = dir.scale(-0.7).add(u.scale(Math.cos(a))).add(v.scale(Math.sin(a))).normalize();
            fx(level, at, new FxOptions(FxOptions.ARROW_SPARK, -1, sd, 5F, 0.1F, 0F, 0.25F, 0F, 0F, 0F, 1F, argb(c, 0.9)));
        }
    }

    // ------------------------------------------------------------ 완드 (combat.js startWandCast · fireWand)

    static double circleSize(int gradeIndex) {
        return WAND.obj("circle").num("size") * gradeSize(gradeIndex);
    }

    /** 마법진 한 틱 (0.1초짜리를 틱마다 새로 — 플레이어를 따라감): 보는 사람 쪽을 향하고, progress 만큼 그려진 그림 (10단계) */
    static void magicCircle(ServerLevel level, Vec3 at, Weapon w, double spinDeg, double progress) {
        Obj circle = WAND.obj("circle");
        fxBasic(level, at, new FxOptions(FxOptions.MAGIC_CIRCLE, -1, Vec3.ZERO, 0F, (float) circleSize(w.gradeIndex()), 0F, 0.1F, 0F, 0F, (float) spinDeg,
                (float) progress, argb(shotTint(WAND, w).glow(), circle.num("alpha"))));
    }

    /** 다 그려진 마법진이 1.35배로 커지며 사라짐 */
    static void circleFlash(ServerLevel level, Vec3 at, Weapon w, double spinDeg) {
        Obj circle = WAND.obj("circle");
        ShotTint cs = shotTint(WAND, w);
        fxBasic(level, at, new FxOptions(FxOptions.MAGIC_FLASH, -1, Vec3.ZERO, 0F, (float) circleSize(w.gradeIndex()), 0F, (float) circle.num("flashLife"), 0F, 0F,
                (float) spinDeg, 1F, argb(cs.glow(), 1)));
        // 가운데 심지 빛 (작게 번쩍): 0.12.8 영웅 · 초월, 2027-01-01 부터 모든 무기 (2차 직업이면 든 무기의 색)
        if (cs.core() != null) fxBasic(level, at, new FxOptions(FxOptions.ARROW_SPARK, -1, Vec3.ZERO, 0F, (float) (circleSize(w.gradeIndex()) * 0.55), 0F, 0.2F, 0F, 2.2F,
                0F, 1F, argb(cs.core(), 0.9)));
    }

    /** 완드 궤적 파티클 (WAND.trail — 베드락 이름을 자바 파티클로) */
    static ParticleOptions wandTrail(int gradeIndex) {
        return switch (gradeIndex) {
            case 1 -> ParticleTypes.SOUL_FIRE_FLAME; // blue_flame_particle
            case 2 -> ParticleTypes.WITCH; // dragon_breath_trail (보라)
            case 3 -> ParticleTypes.FLAME; // basic_flame_particle
            case 4 -> DustParticleOptions.REDSTONE; // redstone_wire_dust_particle
            default -> ParticleTypes.END_ROD; // endrod
        };
    }

    /**
     * 완드 광선: 몸통 = 활의 지나간 자리와 같은 선 조각이 한꺼번에 켜져 가늘어지며 사라짐 (2026-11-26 사용자 "마크 파티클은 최소한으로" — 일반 ~ 고귀 완드의 바닐라 궤적
     * 대신) · 심지 = 광선 전체에 가는 밝은 줄 하나 (2027-01-01 카드 "섞기" — 2차 직업이면 든 무기의 색). 영웅 · 초월 (0.12.8) 은 0.4칸마다 빛 방울까지
     */
    static void wandBeam(ServerLevel level, Vec3 from, Vec3 to, Weapon w) {
        ShotTint cs = shotTint(WAND, w);
        note(cs);
        Vec3 d = to.subtract(from);
        double len = d.length();
        Vec3 u = len > 1e-6 ? d.scale(1 / len) : Vec3.ZERO;
        boolean rich = cs.rich();
        // 2027-01-01 굵기 0.07 · 0.08 → 0.2 (활의 빛줄기와 같음 — 심지 둘레로 몸통 색이 보이게. 0.12 는 심지의 번진 빛에 덮여 무기 색 줄 하나로 보였음).
        // 반 칸짜리 조각 대신 1.8칸쯤 되는 조각을 3할씩 겹침: 조각 끝이 흐려 이음매마다 번진 빛이 끊겨 하늘에 옅은 네모 줄로 보였음 (조각 수도 셋 중 하나)
        double span = len - 0.2;
        if (span > 0.5) {
            int n = Math.max(1, (int) Math.round((span / 1.8 - 1) / 0.7 + 1));
            double piece = span / (1 + 0.7 * (n - 1));
            for (int k = 0; k < n; k++) {
                fxBasic(level, from.add(u.scale(0.2 + (0.7 * k + 0.5) * piece)), new FxOptions(FxOptions.ARROW_TRAIL, -1, u, 0F, (float) (piece / 2), 0.2F,
                        rich ? 0.45F : 0.4F, 0F, 0F, 0F, 1F, argb(cs.glow(), rich ? 0.9 : 0.85)));
            }
        }
        // 심지 (뒤에 보냄 — 위에 그려짐): 같은 선 조각 하나를 광선 길이로 늘임 (글자 표시 하나 — 몸통과 함께 가늘어지며 사라짐)
        // 마법진 앞 0.9칸은 몸통만 (눈앞에서는 같은 면에 겹친 두 줄이 자글거렸음)
        double lead = Math.min(0.9, len * 0.25);
        if (cs.core() != null && len > 1) fxBasic(level, from.add(u.scale((lead + len) / 2)), new FxOptions(FxOptions.ARROW_TRAIL, -1, u, 0F, (float) ((len - lead) / 2), 0.045F,
                rich ? 0.45F : 0.4F, 0F, 0F, 0F, 1F, argb(cs.core(), 1)));
        if (!rich) return;
        // 바닐라 궤적 자리 (0.4칸마다) 에 빛 방울 (보는 쪽을 향함 — 1인칭 앞으로 곧게 뻗어도 보임), 셋에 하나는 심지 색 · 조금씩 위로 떠오름
        Vec3[] b = basis(u);
        int i = 0;
        for (double s = 0.8; s <= len; s += 0.4, i++) {
            Vec3 drift = b[1].scale(0.8).add(b[0].scale(i % 2 == 0 ? 0.5 : -0.5)).normalize();
            // 모드 없는 클라이언트는 둘에 하나만 (글자 표시 수 — 빛 방울은 0.4칸마다)
            fxBasic(level, from.add(u.scale(s)), new FxOptions(FxOptions.ARROW_SPARK, -1, drift, 0.5F, 0.15F, 0F, 0.6F, 0F, 0.3F, 0F, 1F,
                    argb(i % 3 == 2 && cs.core() != null ? cs.core() : cs.glow(), 0.95)), i % 2 == 0);
        }
    }

    static void wandImpact(ServerLevel level, Vec3 at, Weapon w) {
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.3);
        ShotTint cs = shotTint(WAND, w);
        if (!cs.rich()) {
            level.sendParticles(wandTrail(w.gradeIndex()), at.x, at.y, at.z, 6, 0.15, 0.15, 0.15, 0.02);
            return;
        }
        // 영웅 · 초월: 무기 색 번쩍임 (빛 + 심지) + 사방으로 튀는 불꽃 6개 (빛 · 심지 색 번갈아)
        fx(level, at, new FxOptions(FxOptions.ARROW_SPARK, -1, Vec3.ZERO, 0F, 0.45F, 0F, 0.18F, 0F, 1.6F, 0F, 1F, argb(cs.glow(), 0.95)));
        double[] in = cs.core() != null ? cs.core() : cs.glow();
        fx(level, at, new FxOptions(FxOptions.ARROW_SPARK, -1, Vec3.ZERO, 0F, 0.22F, 0F, 0.14F, 0F, 1.4F, 0F, 1F, argb(in, 1)));
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3;
            Vec3 dir = new Vec3(Math.cos(a), k % 2 == 0 ? 0.6 : -0.2, Math.sin(a)).normalize();
            fx(level, at, new FxOptions(FxOptions.ARROW_SPARK, -1, dir, 4F, 0.1F, 0F, 0.28F, 0F, 0F, 0F, 1F, argb(k % 2 == 0 ? cs.glow() : in, 0.9)));
        }
    }

    /** dir 에 수직인 두 단위 벡터 (오른쪽 · 위) */
    static Vec3[] basis(Vec3 dir) {
        Vec3 r = dir.cross(new Vec3(0, 1, 0));
        Vec3 right = r.length() < 1e-3 ? new Vec3(1, 0, 0) : r.normalize();
        Vec3 up = right.cross(dir).normalize();
        return new Vec3[] {right, up};
    }
}
