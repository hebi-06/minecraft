package mmorpg.fabric.rune;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Obj;
import mmorpg.core.Runes;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.RpgStats;
import mmorpg.fabric.job.WaterArt;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.PBridge;
import mmorpg.fabric.vfx.Vfx;
import mmorpg.fabric.vfx.VfxKit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-03 새 룬 19 의 4묶음 지원 둘 (사용자 "일반 3개 추가, 희귀 5개 추가, 고귀 7개 추가 영우 3개 추가 초월 1개 더 추가하자" → 컨셉 문서 「새 룬 19」 확인
 * "이대로 진행해"): 피해 없이 보호막 · 회복 (지원 룬 규칙 — 예산 = 등급 초당 값 × 쿨, 회복 · 보호막 = SUPPORT_HEAL 비율 · 둘레 아군은 share 몫, rune.RuneSupport 의 도움말을
 * 씀). 그림 묶음 tide (물결 el_water — water.py 의 밝은 비구름 · 빗줄기 · 빗방울 물결 · 물의 장막, 다리 job.WaterArt).
 * <ul>
 * <li>워터 베일 (고귀 · 체력 · 중거리): 쓴 자리에서 물보라가 솟고 둘레 radius 칸 아군 (나 포함 · 12명까지) 에게 물 구슬이 날아가 몸을 물의 장막이 감쌈 — shieldTicks 틱 보호막
 * (최대 체력 × shield × 회복 배율 · 아군은 share) → 다 막히면 장막이 깨지며 물보라 · 끝까지 남으면 끝날 때 남은 보호막을 거두고 그 endHeal 만큼 회복. 동작 rn_spirit_water</li>
 * <li>힐링 레인 (영웅 · 체력 · 원거리 장판): 조준한 곳 (range 칸) 위 RAIN_H 칸에 밝은 비구름 (덩이 다섯) 이 모여 zoneTicks 틱 머묾 — 빗줄기 다발 · 땅의 빗방울 물결 → first
 * 틱부터 gap 틱마다 구름 아래 (반지름 radius 칸) 아군 회복 (pulses 번 — 최대 체력 × heal ÷ pulses × 회복 배율 · 아군은 share) · 처음 들어선 사람마다 나쁜 효과 cleanse 개
 * 제거 → 구름이 흩어짐. 숨긴 옛 치유의 비 (healingRain) 와 겹치지 않게 mendRain. 동작 rn_healing_rain</li>
 * </ul>
 * 1인칭: 내 몸의 장막 · 내 둘레 빗줄기는 눈앞을 덮지 않게 (내 장막은 다른 사람에게만 — 내 화면에는 아래쪽 작은 물방울 신호), 화면 흔들림 없음
 */
final class RuneRain {
    private RuneRain() {}

    static void register() {
        RuneCast.register("waterVeil", RuneRain::waterVeil);
        RuneCast.register("mendRain", RuneRain::mendRain);
    }

    private static final double[] GLOW = WaterArt.GLOW;
    private static final double[] CORE = WaterArt.CORE;

    // ------------------------------------------------------------ 워터 베일 (고귀 지원)

    /** 장막 높이 (칸 — 너비는 × 0.7) · 장막을 감쌀 수 있는 사람 수 */
    private static final double VEIL = 2.6;
    private static final int VEIL_MAX = 12;

    static boolean waterVeil(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        double radius = k.num("radius");
        int ticks = (int) k.num("shieldTicks");
        double share = k.numOr("share", 0.5);
        double endHeal = k.numOr("endHeal", 0.5);
        double base = k.num("shield");
        double scale = Runes.supportScale(RpgStats.effective(sp), r.family());
        Vec3 c = sp.position();
        // 쓴 자리: 발밑에서 솟는 물보라 · 물방울 · 작은 물결
        WaterArt.splash(level, c, 2.4, 0.55, RuneSupport.others(sp));
        WaterArt.drops(level, V.up(c, 1.0), 8, 1.2, 0.3, 14, RuneSupport.others(sp));
        WaterArt.ripple(level, c, 3.0, 2, null);
        SkillFx.play(level, "entity.player.splash.high_speed", c, 0.9, 1.1);
        SkillFx.play(level, "block.amethyst_block.resonate", c, 1.0, 1.2);
        SkillFx.play(level, "item.bucket.empty", c, 1.0, 0.8);
        List<ServerPlayer> ps = new ArrayList<>();
        ps.add(sp);
        for (ServerPlayer pl : RuneKit.playersAround(level, c, radius, sp)) {
            if (pl == sp || !RuneSupport.ally(sp, pl) || Math.abs(pl.getY() - c.y) > 4) continue;
            ps.add(pl);
            if (ps.size() >= VEIL_MAX) break;
        }
        for (ServerPlayer pl : ps) {
            double amt = RpgHealth.maxOf(pl) * base * scale * (pl == sp ? 1 : share);
            int delay = pl == sp ? 3 : 3 + (int) Math.ceil(pl.distanceTo(sp) / 2.5);
            if (pl != sp) orbTo(sp, pl, delay);
            RuneKit.later(delay, () -> {
                if (!RuneKit.sameLife(sp, life) && pl != sp) return;
                if (pl.isRemoved() || !pl.isAlive()) return;
                veilOn(pl, amt, ticks, endHeal);
            });
        }
        return true;
    }

    /** 쓴 사람 가슴에서 아군 가슴으로 물 구슬 (delay − 1 틱 — 곡선으로) */
    private static void orbTo(ServerPlayer sp, ServerPlayer to, int delay) {
        ServerLevel level = sp.level();
        Vec3 a = RuneSupport.chest(sp);
        Vfx.Fx fx = Vfx.at(level, a, delay + 4, RuneSupport.others(sp));
        Vfx.Sprite o = WaterArt.orb(fx, a, 0.3);
        int n = Math.max(1, delay - 1);
        for (int t = 1; t <= n; t++) {
            final double u = t / (double) n;
            fx.on(t, () -> {
                if (to.isRemoved()) return;
                Vec3 b = RuneSupport.chest(to);
                Vec3 mid = V.up(V.lerp(a, b, 0.5), 1.2);
                o.to(RuneSupport.bez(a, mid, b, u), 0.3 + 0.15 * Math.sin(Math.PI * u), 1);
            });
        }
        fx.on(n + 1, o::remove);
    }

    /**
     * 장막 하나: 보호막 (amt · ticks 틱 — 같은 사람의 다른 보호막과 한 덩이) · 몸을 따라가는 물의 장막 (다른 사람에게 — 1인칭인 그 사람 화면에는 아래쪽 작은 물방울 신호) →
     * 다 막히면 깨짐 (물보라) · 끝까지 남으면 끝날 때 남은 제 몫을 거두고 그 endHeal 만큼 회복 (초록 숫자 · 장막이 물방울로 흩어짐)
     */
    private static void veilOn(ServerPlayer pl, double amt, int ticks, double endHeal) {
        ServerLevel level = pl.level();
        double got = RpgHealth.addShield(pl, amt, ticks, amt);
        Vec3 at = V.up(pl.position(), pl.getBbHeight() * 0.52);
        Vfx.Fx fx = Vfx.at(level, at, ticks + 12, RuneSupport.others(pl));
        Vfx.Sprite v = WaterArt.veil(fx, at, VEIL);
        fx.on(4, () -> v.play(4, 2, 4, 3, true));
        WaterArt.drops(level, V.up(pl.position(), 0.3), 5, 0.9, 0.24, 12, RuneSupport.others(pl));
        SkillFx.play(level, "block.bubble_column.upwards_inside", pl.position(), 1.0, 1.0);
        RuneSupport.fpCue(pl, "el_water_veil", 0.42, 6, 0);
        boolean[] gone = {false};
        fx.each(1, ticks - 1, 1, t -> {
            if (gone[0]) return;
            if (pl.isRemoved() || !pl.isAlive()) {
                gone[0] = true;
                v.play(t, 6, 2, 3, false);
                v.fade(t + 3, 3);
                v.until(t + 7);
                return;
            }
            v.to(V.up(pl.position(), pl.getBbHeight() * 0.52), -1, 1);
            if (t % 2 == 0 && t > 4 && RpgHealth.shieldOf(pl) <= 1e-6) {
                // 다 막힘 — 장막이 깨짐
                gone[0] = true;
                v.play(t, 6, 2, 3, false);
                v.fade(t + 3, 3);
                v.until(t + 7);
                WaterArt.splash(level, pl.position(), 2.0, 0.45, RuneSupport.others(pl));
                WaterArt.drops(level, V.up(pl.position(), 1.2), 8, 1.4, 0.3, 14, RuneSupport.others(pl));
                SkillFx.play(level, "entity.generic.splash", pl.position(), 1.0, 1.2);
                SkillFx.play(level, "block.glass.break", pl.position(), 0.5, 1.6);
                return;
            }
            if (t % 12 == 0) WaterArt.drops(level, V.up(pl.position(), 1.1), 2, 0.7, 0.2, 10, RuneSupport.others(pl));
        });
        // 끝: 남은 제 몫을 거두고 그 endHeal 만큼 회복
        RuneKit.later(ticks - 1, () -> {
            if (gone[0] || pl.isRemoved() || !pl.isAlive()) return;
            gone[0] = true;
            double left = Math.min(RpgHealth.shieldOf(pl), got);
            if (left > 1e-6) {
                RpgHealth.takeShield(pl, left);
                RuneSupport.heal(pl, left * endHeal);
            }
            v.play(fx.age(), 6, 2, 3, false);
            v.fade(fx.age() + 3, 3);
            v.until(fx.age() + 7);
            WaterArt.drops(level, V.up(pl.position(), 1.2), 6, 1.0, 0.26, 14, RuneSupport.others(pl));
            // 가슴 섬광은 다른 사람에게만 (물보라 터짐의 물방울이 그 사람 1인칭 화면 아래에 큰 파란 덩어리로 날았음, CI 47070760838)
            WaterArt.flash(level, RuneSupport.chest(pl), 1.1, RuneSupport.others(pl));
            SkillFx.play(level, "entity.player.splash", pl.position(), 0.8, 1.3);
            if (left > 1e-6) {
                SkillFx.play(level, "block.amethyst_block.chime", pl.position(), 1.0, 1.4);
                RuneSupport.fpCue(pl, "el_water_splash", 0.4, 6, 0);
            }
        });
    }

    // ------------------------------------------------------------ 힐링 레인 (영웅 지원)

    /** 비구름 높이 (조준한 땅 위 칸 — 3인칭 영상 카메라에 들게: 스톰 클라우드와 같은 5.6) · 빗줄기 다발 수 · 높이 */
    private static final double RAIN_H = 5.6;
    private static final int RAIN_N = 9;
    private static final double RAIN_LEN = 4.2;

    static boolean mendRain(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        double range = k.num("range");
        double radius = k.num("radius");
        int pulses = Math.max(1, (int) k.num("pulses"));
        int gap = Math.max(1, (int) k.num("gap"));
        int first = (int) k.numOr("first", gap);
        int cleanse = (int) k.numOr("cleanse", 1);
        double share = k.numOr("share", 0.5);
        double per = k.num("heal") / pulses;
        double scale = Runes.supportScale(RpgStats.effective(sp), r.family());
        Vec3 c = VfxKit.ground(level, RuneKit.groundAim(sp, range));
        int end = first + (pulses - 1) * gap;
        Vec3 sky = V.up(c, RAIN_H);
        Vfx.Fx fx = Vfx.at(level, sky, end + 26);
        // 비구름 다섯 (가운데 · 둘레 넷): 모임 (0 ~ 6) → 일렁임 → 흩어짐 (end + 4 ~)
        Vfx.Sprite[] puffs = new Vfx.Sprite[5];
        double a0 = Kit.rand() * 90;
        for (int i = 0; i < 5; i++) {
            Vec3 p = i == 0 ? sky : V.add(V.up(sky, (Kit.rand() - 0.5) * 0.5), RuneKit.turn(new Vec3(1, 0, 0), a0 + i * 90), radius * 0.55);
            double sz = i == 0 ? 3.2 : 2.5;
            puffs[i] = WaterArt.cloud(fx, p, sz * 0.7);
            puffs[i].to(null, sz, 6);
        }
        fx.on(6, () -> {
            for (Vfx.Sprite s : puffs) s.play(6, 2, 4, 4, true);
        });
        fx.on(end + 4, () -> {
            for (Vfx.Sprite s : puffs) {
                s.play(end + 4, 6, 2, 4, false);
                s.fade(end + 10, 8);
            }
        });
        // 빗줄기 다발 (구름 아래 — 12틱마다 자리를 옮김)
        Vfx.Sprite[] rain = new Vfx.Sprite[RAIN_N];
        double rainY = c.y + 0.1 + RAIN_LEN / 2;
        fx.on(8, () -> {
            for (int i = 0; i < RAIN_N; i++) {
                rain[i] = WaterArt.rain(fx, rainSpot(c, radius, rainY), RAIN_LEN);
                rain[i].alpha(0.0);
                rain[i].to(null, RAIN_LEN, 0);
            }
        });
        fx.each(9, end + 4, 1, t -> {
            for (int i = 0; i < RAIN_N; i++) {
                if (rain[i] == null) continue;
                if (t == 9) rain[i].alpha(0.85);
                if ((t + i * 4) % 12 == 0) rain[i].to(rainSpot(c, radius, rainY), -1, 0);
            }
            // 땅의 빗방울 물결 · 물보라
            if (t % 3 == 0) {
                for (int j = 0; j < 2; j++) {
                    Vec3 g = VfxKit.ground(fx.level(), rainSpot(c, radius, c.y));
                    WaterArt.ripple(fx.level(), g, 1.0 + Kit.rand() * 0.9, 1, null);
                    // 바닐라 물보라 알갱이는 1인칭 눈 3칸 안이면 그 사람에게 보내지 않음 (구름 아래 선 쓴 사람 1인칭 화면 아래에 파란 네모, CI 47066456717)
                    Vec3 sp0 = V.up(g, 0.1);
                    WaterArt.splashDots(fx.level(), sp0, 4, 0.25, 0.05, p -> PBridge.thirdPersonOf(p) || p.getEyePosition().distanceTo(sp0) > 3.0);
                }
            }
        });
        fx.on(end + 4, () -> {
            for (Vfx.Sprite s : rain) {
                if (s == null) continue;
                s.fade(end + 4, 6);
                s.until(end + 11);
            }
        });
        SkillFx.play(level, "weather.rain", c, 0.9, 1.1);
        SkillFx.play(level, "block.beacon.activate", c, 0.6, 1.5);
        SkillFx.play(level, "entity.player.splash", sp.position(), 0.6, 1.2);
        for (int t = 40; t < end; t += 40) {
            RuneKit.later(t, () -> {
                if (RuneKit.sameLife(sp, life)) SkillFx.play(sp.level(), "weather.rain", c, 0.8, 1.0 + Kit.rand() * 0.2);
            });
        }
        // 회복 (gap 틱마다) · 처음 들어선 사람마다 나쁜 효과 하나 제거
        Set<UUID> entered = new HashSet<>();
        for (int i = 0; i < pulses; i++) {
            final int pi = i;
            RuneKit.later(first + i * gap, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel lv = sp.level();
                SkillFx.play(lv, "block.amethyst_block.chime", c, 0.9, 1.2 + pi * 0.05);
                int n = 0;
                for (ServerPlayer pl : RuneKit.playersAround(lv, c, radius, sp)) {
                    if (!RuneSupport.ally(sp, pl) || Math.abs(pl.getY() - c.y) > 4) continue;
                    double got = RuneSupport.heal(pl, RpgHealth.maxOf(pl) * per * scale * (pl == sp ? 1 : share));
                    boolean cleaned = false;
                    if (entered.add(pl.getUUID())) {
                        for (int q = 0; q < cleanse; q++) cleaned |= RuneSupport.cleanseOne(pl);
                        RuneSupport.fpCue(pl, "el_water_ripple", 0.4, 6, 0);
                    }
                    if (n++ >= 8) continue;
                    Vec3 ch = RuneSupport.chest(pl);
                    if (got > 0) WaterArt.drops(lv, V.up(ch, 0.4), 3, 0.6, 0.22, 12, RuneSupport.others(pl));
                    if (cleaned) {
                        WaterArt.flash(lv, ch, 1.3, RuneSupport.others(pl));
                        WaterArt.splash(lv, pl.position(), 1.6, 0.4, RuneSupport.others(pl));
                        SkillFx.play(lv, "block.fire.extinguish", pl.position(), 1.2, 0.6);
                        mmorpg.fabric.Notify.notify(pl, "§b정화 §7나쁜 효과 하나를 씻어 냈습니다", 30);
                    }
                }
            });
        }
        return true;
    }

    /** 구름 아래 아무 자리 (반지름 radius × 0.8 안 · 높이 y) */
    private static Vec3 rainSpot(Vec3 c, double radius, double y) {
        double a = Kit.rand() * Math.PI * 2;
        double d = Math.sqrt(Kit.rand()) * radius * 0.8;
        return new Vec3(c.x + Math.cos(a) * d, y, c.z + Math.sin(a) * d);
    }
}
