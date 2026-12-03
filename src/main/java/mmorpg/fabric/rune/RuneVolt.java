package mmorpg.fabric.rune;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import mmorpg.core.Obj;
import mmorpg.core.Runes;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.job.RuneArt;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import mmorpg.fabric.vfx.VfxKit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-03 새 룬 19 의 1묶음 — 번개 다섯 (사용자 "일반 3개 추가, 희귀 5개 추가, 고귀 7개 추가 영우 3개 추가 초월 1개 더 추가하자" → 컨셉 문서 「새 룬 19」 확인
 * "이대로 진행해"): 전기 원소 (원소 반응 — 물 룬 뒤 감전) · 그림 묶음 storm (전격 el_volt — 남보랏빛 몸 · 푸른 흰 번개, job.RuneArt). 판정은 숨긴 옛 번개 룬
 * (RuneStorm 연쇄 번개 · 뇌전 감옥 · 뇌운) 을 바탕으로, 그림 · 연출은 새로 (도트 2D 벼락 · 번개 기둥 · 번개 줄 · 먹구름 · 땅을 기는 번개 · 전기 구슬 + 3D 룬 칼).
 * <ul>
 * <li>스파크 체인 (일반 · 마력 · 시전 0.5초): 손끝에 번개가 모였다가 (charge 틱) 겨눈 적에 꽂히고, gap 틱마다 둘레 chainRange 칸의 안 맞은 적에게 chains 번 튐
 * (적마다 한 번) — 동작 rn_chain_lightning (motionAt 틱 뒤 — 쏘는 칸 = 꽂히는 틱)</li>
 * <li>라이트닝 스트라이크 (희귀 · 마력 · 시전 0.6초): 조준한 곳 하늘에 작은 먹구름 → first 틱부터 gap 틱마다 벼락 세 줄기 (둘레 radius 칸 · 셋째가 큼 · 기절) —
 * 동작 rn_divine_smite (12틱에 내리침)</li>
 * <li>스태틱 케이지 (고귀 · 마력 · 시전 0.7초): 번개 기둥 여섯이 둥글게 솟아 우리 → 기둥 사이 번개가 first 틱부터 gap 틱마다 안의 적을 hits 번 → 우리가 오그라들며
 * 터짐 (기절) — 동작 rn_static_prison (10틱에 움켜쥠)</li>
 * <li>썬더 클리브 (고귀 · 힘): 번개를 감은 3D 룬 칼을 치켜들어 앞을 내려찍고 (slam 틱 — 세로 참격은 앞을 봄 · 1인칭 화면 가운데 곧게) 번개 세 갈래가 땅을 타고
 * 앞 forkLen 칸까지 기어가 crawl 틱 뒤 터짐 — 동작 rn_execute (8틱에 내려찍음)</li>
 * <li>스톰 클라우드 (영웅 · 마력 · 시전 0.8초 · 장판): 조준한 곳 하늘에 큰 먹구름 → first 틱부터 gap 틱마다 구름 아래 가까운 적부터 돌아가며 벼락 (hits 번 · 둘레
 * strike 칸) → 끝에 가운데로 큰 벼락 (둘레 finalRadius 칸) — 동작 rn_thundercloud (12틱에 겨눔)</li>
 * </ul>
 * 피해 시각 = 표 (RUNE_SPREAD) 의 w · t. 같은 적은 10틱 넘게 띄움 (Kit.reserveHit — 몹 무적 시간). 화면 흔들림은 없음 (사용자 "화면 흔들림은 넣지마 멀미나").
 */
final class RuneVolt {
    private RuneVolt() {}

    static void register() {
        RuneCast.register("sparkChain", RuneVolt::sparkChain);
        RuneCast.register("lightningStrike", RuneVolt::lightningStrike);
        RuneCast.register("staticCage", RuneVolt::staticCage);
        RuneCast.register("thunderCleave", RuneVolt::thunderCleave);
        RuneCast.register("stormCloud", RuneVolt::stormCloud);
    }

    /** 전격 빛 · 속빛 (job.RuneArt — 칠한 그림을 전격 묶음으로 고르는 배열) */
    private static final double[] GLOW = RuneArt.GLOW;
    private static final double[] CORE = RuneArt.CORE;

    // ------------------------------------------------------------ 공용

    /** 잡아 둔 틱에 룬 피해 (같은 적 10틱 띄움 — RuneLimited.hit 과 같은 틀). then: 피해가 들어갔으면 */
    private static void hit(ServerPlayer sp, String life, LivingEntity e, double P, double mult, String stat, Consumer<LivingEntity> then) {
        if (!(mult > 0)) return;
        Kit.hitAt(sp, e, Kit.reserveHit(sp, e, Tasks.now()), () -> RuneKit.sameLife(sp, life), () -> {
            if (RuneKit.runeHit(sp, e, P, mult, stat) > 0 && then != null) then.accept(e);
        });
    }

    /** 쓴 사람이 보는 쪽 (수평 · 길이 1) */
    private static Vec3 front(ServerPlayer sp) {
        Vec3 d = V.flat(sp.getViewVector(1F));
        return V.len(d) < 1e-6 ? Kit.facingOf(sp) : V.unit(d);
    }

    /** 수평으로 r 칸 안 아무 데 */
    private static Vec3 jitter(Vec3 c, double r) {
        double a = Kit.rand() * Math.PI * 2;
        double d = Math.sqrt(Kit.rand()) * r;
        return new Vec3(c.x + Math.cos(a) * d, c.y, c.z + Math.sin(a) * d);
    }

    /** 화면 위쪽 (보는 쪽에 수직 — 고개를 들고 숙여도 화면에서 위) */
    private static Vec3 screenUp(Vec3 look) {
        Vec3 up = V.sub(V.UP, V.scale(look, V.dot(V.UP, look)));
        double l = V.len(up);
        return l < 1e-4 ? V.UP : V.scale(up, 1 / l);
    }

    /** 1인칭 화면 오른쪽 아래 (눈앞 ahead 칸 · 오른쪽 0.34 · 아래 0.27 — 손끝 스파크 · 번개 줄의 1인칭 시작) */
    private static Vec3 fpHand(ServerPlayer sp, double ahead) {
        Vec3 view = sp.getViewVector(1F);
        Vec3 right = V.rightOf(V.flat(view));
        return V.add(V.add(V.add(sp.getEyePosition(), view, ahead), right, 0.34 * ahead / 0.9), screenUp(view), -0.27 * ahead / 0.9);
    }

    /** 1인칭 화면 위쪽 가운데 (눈앞 1.2칸 · 위 0.42 — 치켜든 무기 자리) */
    private static Vec3 fpTop(ServerPlayer sp) {
        Vec3 view = sp.getViewVector(1F);
        return V.add(V.add(sp.getEyePosition(), view, 1.2), screenUp(view), 0.42);
    }

    /**
     * 가는 번개 줄 (step 칸마다 조각 — 칠한 줄의 굵기 = 조각 길이 / 4 라 눈 가까이에서는 짧게 나눔: 1인칭 줄이 화면을 덮지 않게). eye 가 있으면 그 눈에서 1.4칸 안의 조각은
     * 뺌 (눈 바로 앞 조각은 굵게 화면을 가림)
     */
    private static void fineArc(ServerLevel level, Vec3 eye, Vec3 from, Vec3 to, double step, double life, Opt o) {
        double len = V.len(V.sub(to, from));
        if (len < 0.2) return;
        int n = Math.max(1, (int) Math.ceil(len / step));
        for (int i = 0; i < n; i++) {
            Vec3 a = V.lerp(from, to, i / (double) n);
            Vec3 b = V.lerp(from, to, (i + 1) / (double) n);
            if (eye != null && V.len(V.sub(V.lerp(a, b, 0.5), eye)) < 1.4) continue;
            RuneArt.arc(level, a, b, life, o);
        }
    }

    /** 쓴 사람의 1인칭 눈에서 이만큼 안을 지나는 번개 줄은 그 눈에 가는 줄로 (zap) */
    private static final double NEAR_EYE = 2.6;

    /** 3D 거리: p 에서 선분 a → b 까지 */
    private static double segDist3(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = V.sub(b, a);
        double l2 = V.dot(ab, ab);
        double t = l2 < 1e-9 ? 0 : Math.max(0, Math.min(1, V.dot(V.sub(p, a), ab) / l2));
        return V.len(V.sub(p, V.add(a, ab, t)));
    }

    /** 꺾인 번개 길 (from → to 를 약 1.6칸 마디로 · 마디 끝을 옆으로 amp 칸까지 비틂 — 끝 두 점은 그대로) */
    private static List<Vec3> zigzag(Vec3 from, Vec3 to, double amp) {
        Vec3 ab = V.sub(to, from);
        double len = V.len(ab);
        List<Vec3> out = new ArrayList<>();
        out.add(from);
        int n = Math.max(1, (int) Math.round(len / 1.6));
        if (n > 1 && amp > 0) {
            Vec3 d = V.scale(ab, 1 / len);
            Vec3 side = Math.abs(d.y) > 0.95 ? new Vec3(1, 0, 0) : V.unit(V.cross(d, V.UP));
            Vec3 up = V.unit(V.cross(side, d));
            for (int i = 1; i < n; i++) {
                Vec3 p = V.lerp(from, to, i / (double) n);
                out.add(V.add(V.add(p, side, (Kit.rand() - 0.5) * 2 * amp), up, (Kit.rand() - 0.5) * 1.4 * amp));
            }
        }
        out.add(to);
        return out;
    }

    /**
     * 꺾인 번개 줄 (zigzag 마디마다 칠한 번개 줄 — o 의 flash 면 번쩍 한 번). 쓴 사람 (sp) 의 1인칭 눈 가까이 (NEAR_EYE 칸 안) 를 지나면 그 눈에는 굵은 조각 대신 짧게 나눈
     * 가는 줄 (2026-12-03 CI 47032704936 1인칭 — 둘레를 지나는 번개 줄 조각이 화면 위를 굵은 띠로 가로질렀음)
     */
    private static void zap(ServerPlayer sp, ServerLevel level, Vec3 from, Vec3 to, double amp, double life, Opt o) {
        List<Vec3> pts = zigzag(from, to, amp);
        boolean near = sp != null && segDist3(sp.getEyePosition(), from, to) < NEAR_EYE;
        Opt all = near ? o.with("view", 1.0, "owner", (double) sp.getId()) : o;
        for (int i = 0; i + 1 < pts.size(); i++) RuneArt.arc(level, pts.get(i), pts.get(i + 1), life, all);
        if (!near) return;
        Opt fp = o.with("view", 2.0, "owner", (double) sp.getId(), "alpha", 0.8 * o.num("alpha", 1));
        Vec3 eye = sp.getEyePosition();
        for (int i = 0; i + 1 < pts.size(); i++) fineArc(level, eye, pts.get(i), pts.get(i + 1), 0.9, life, fp);
    }

    /**
     * 벼락 하나 (하늘 높이 h 에서 땅 p 로): 굵은 번개 기둥 (내리꽂힘 → 땅에 튐 → 지직임 → 끊어짐) · 곁의 보랏빛 벼락 · 땅의 번개 고리 · 충격파 · 섬광 · 그을린 땅 · 불티 · 소리
     * (scale — 크기). 2026-12-03 CI 47032704936: 가는 벼락 (thunder) 하나는 3인칭 영상에서 실처럼 가늘었음 → 기둥을 더함
     */
    private static void bolt(ServerLevel level, Vec3 p, double h, double scale) {
        RuneArt.pillar(level, p, h, 1, 6, 0.42, false, Opt.of());
        RuneArt.thunder(level, jitter(p, 0.35), h, 0.34, Opt.of());
        RuneArt.volt(level, V.up(p, 0.06), 1.2 * scale, 0.42, Opt.of());
        RuneArt.shock(level, p, 2.8 * scale, 1, null);
        RuneArt.flash(level, V.up(p, 0.5), 2.1 * scale, null);
        RuneArt.crack(level, p, 2.2 * scale, null);
        RuneArt.embers(level, V.up(p, 0.3), (int) Math.round(9 * scale), 1.4 * scale, 0.32, 16);
        SkillFx.play(level, "entity.lightning_bolt.impact", p, 0.7, 1.1 + Kit.rand() * 0.25);
    }

    /** 맞은 자리의 전기 구슬 (적 몸 가운데를 따라감 — life 틱 동안 지직이다 옅어짐) */
    private static void orbOn(ServerLevel level, LivingEntity e, Vec3 at, int life, double size) {
        Vfx.Fx fx = Vfx.at(level, at, life + 6);
        Vfx.Sprite o = RuneArt.orb(fx, at, size * 0.5);
        o.to(null, size, 2);
        fx.each(1, life, 1, t -> {
            if (!e.isRemoved()) o.to(Kit.bodyPoint(e), -1, 1);
        });
        o.fade(life, 5);
    }

    /** 땅에 번지는 번개 줄 n 갈래 (가운데 p 에서 len 칸 — 바퀴 자국 · 끝의 잔 번개, 쓴 사람의 1인칭 눈 가까이는 가는 줄) */
    private static void spread(ServerPlayer sp, ServerLevel level, Vec3 p, int n, double len, double life) {
        double a0 = Kit.rand() * 360;
        for (int i = 0; i < n; i++) {
            Vec3 d = RuneKit.turn(new Vec3(1, 0, 0), a0 + i * 360.0 / n + (Kit.rand() - 0.5) * 40);
            Vec3 end = VfxKit.ground(level, V.add(p, d, len * (0.7 + Kit.rand() * 0.5)));
            RuneArt.wheel(level, V.up(p, 0.06), V.up(end, 0.06), life, Opt.of());
            zap(sp, level, V.up(p, 0.15), V.up(end, 0.15), 0.25, 0.18, Opt.of("flash", true));
        }
    }

    // ------------------------------------------------------------ 스파크 체인 (일반)

    /**
     * 스파크 체인: 겨눈 적 (range 칸 · 시야 cone 도) 을 고르고 손끝에 번개가 모임 (charge 틱 — 3인칭 오른손 앞 · 1인칭 화면 오른쪽 아래의 전기 구슬과 잔 번개) → charge 틱에
     * 손에서 겨눈 적으로 번개가 꽂히고 gap 틱마다 둘레 chainRange 칸의 안 맞은 적 (가까운 것) 으로 chains 번 튐 (적마다 위력 × mult 한 번). 튄 자리마다 전기 구슬 ·
     * 번쩍 · 땅의 번개 고리, 튄 자리를 잇는 줄은 연쇄가 끝날 때까지 지직이며 남음 (잔광). 1인칭: 줄은 화면 오른쪽 아래에서 조준점으로 (짧은 조각 — 굵게 덮지 않게)
     */
    static boolean sparkChain(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        LivingEntity first = Kit.pickTarget(sp, k.num("range"), k.num("cone"));
        if (first == null) {
            Notify.warn(sp, "§c" + k.str("name") + ": §7" + k.text("range") + "칸 안에 대상이 없습니다");
            return false;
        }
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        int charge = (int) k.num("charge");
        double gap = k.num("gap");
        int chains = (int) k.num("chains");
        double chainRange = k.num("chainRange");
        double range = k.num("range");
        double cone = k.num("cone");
        chargeHand(sp, life, charge);
        SkillFx.play(level, "block.beacon.power_select", sp.position(), 0.45, 1.9);
        SkillFx.play(level, "item.trident.thunder", sp.position(), 0.2, 2.0);
        RuneKit.later(charge, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel d = sp.level();
            LivingEntity head = first.isAlive() && !first.isRemoved() ? first : Kit.pickTarget(sp, range, cone);
            if (head == null) {
                // 겨눈 적이 사라짐: 손끝의 번개가 흩어짐
                RuneArt.flash(d, RuneKit.bowHand(sp), 0.9, RuneArt.hideFor(sp));
                RuneArt.embers(d, RuneKit.bowHand(sp), 6, 0.8, 0.25, 10);
                return;
            }
            List<LivingEntity> chain = chainOf(sp, head, chains, chainRange);
            int n = chain.size();
            Vec3[] spots = new Vec3[n];
            for (int i = 0; i < n; i++) spots[i] = Kit.bodyPoint(chain.get(i));
            int last = (int) Math.round((n - 1) * gap);
            for (int i = 0; i < n; i++) {
                final int ii = i;
                final LivingEntity e = chain.get(i);
                final int at = (int) Math.round(i * gap);
                RuneKit.later(at, () -> {
                    if (!RuneKit.sameLife(sp, life)) return;
                    ServerLevel lv = sp.level();
                    Vec3 to = e.isRemoved() ? spots[ii] : Kit.bodyPoint(e);
                    spots[ii] = to;
                    double hold = (last - at) / 20.0 + 0.3; // 연쇄가 끝날 때까지 잇는 줄이 남음
                    if (ii == 0) {
                        // 손에서 겨눈 적으로: 3인칭 · 둘레 사람 — 꺾인 번개 두 가닥 (번쩍 · 남는 잔광), 쓴 사람 1인칭 — 화면 오른쪽 아래에서 조준점으로 가는 줄
                        Vec3 hand = RuneKit.bowHand(sp);
                        zap(null, lv, hand, to, 0.4, 0.3, RuneArt.hide1p(sp).with("flash", true));
                        zap(null, lv, hand, to, 0.3, hold, RuneArt.hide1p(sp).with("alpha", 0.75));
                        RuneArt.flash(lv, hand, 1.1, RuneArt.hideFor(sp));
                        Vec3 eye = sp.getEyePosition();
                        Vec3 fp = fpHand(sp, 1.1);
                        fineArc(lv, eye, fp, to, 1.2, 0.3, RuneArt.only1p(sp).with("flash", true));
                        fineArc(lv, eye, fp, to, 1.2, hold, RuneArt.only1p(sp).with("alpha", 0.7));
                        SkillFx.play(lv, "item.trident.thunder", to, 0.35, 1.7);
                    } else {
                        // 튐: 꺾인 번개 두 가닥 (번쩍 · 연쇄가 끝날 때까지 지직이는 잔광)
                        Vec3 from = spots[ii - 1];
                        zap(sp, lv, from, to, 0.45, 0.3, Opt.of("flash", true));
                        zap(sp, lv, from, to, 0.3, hold, Opt.of("alpha", 0.75));
                    }
                    double pad = Kit.bodyPad(e);
                    orbOn(lv, e, to, (int) Math.round(hold * 20) + 4, 0.9 + pad * 0.5);
                    RuneArt.flash(lv, to, 1.7 + pad * 0.5, null);
                    RuneArt.burst(lv, to, 0.9 + pad * 0.3, 0.3, Opt.of());
                    RuneArt.volt(lv, V.up(e.position(), 0.06), 0.8 + pad * 0.5, 0.35, Opt.of("vel", RuneKit.entVel(e)));
                    RuneArt.embers(lv, to, 6, 1.0, 0.3, 12);
                    SkillFx.play(lv, "entity.lightning_bolt.impact", to, 0.45, 1.5 + ii * 0.08);
                    hit(sp, life, e, P, k.num("mult"), r.stat(), null);
                });
            }
        });
        return true;
    }

    /** 연쇄: first 부터 둘레 range 칸의 안 맞은 적 (가장 가까운 것) 으로 chains 번 (없으면 거기서 끝) */
    private static List<LivingEntity> chainOf(ServerPlayer sp, LivingEntity first, int chains, double range) {
        List<LivingEntity> out = new ArrayList<>();
        Set<UUID> seen = new HashSet<>();
        out.add(first);
        seen.add(first.getUUID());
        for (int i = 0; i < chains; i++) {
            LivingEntity cur = out.get(out.size() - 1);
            LivingEntity best = null;
            double bd = Double.MAX_VALUE;
            for (LivingEntity e : Kit.around(sp, cur.position(), range, 3)) {
                if (seen.contains(e.getUUID()) || !e.isAlive()) continue;
                double dd = e.distanceToSqr(cur);
                if (dd < bd) {
                    bd = dd;
                    best = e;
                }
            }
            if (best == null) break;
            out.add(best);
            seen.add(best.getUUID());
        }
        return out;
    }

    /** 손끝에 번개가 모임 (ticks 틱): 3인칭 — 오른손 앞 전기 구슬이 커지고 둘레에 잔 번개, 1인칭 — 화면 오른쪽 아래의 작은 구슬 (손을 따라감) */
    private static void chargeHand(ServerPlayer sp, String life, int ticks) {
        ServerLevel level = sp.level();
        Vec3 h0 = RuneKit.bowHand(sp);
        Vfx.Fx out = Vfx.at(level, h0, ticks + 5, RuneArt.hideFor(sp));
        Vfx.Sprite o3 = RuneArt.orb(out, h0, 0.3);
        Vec3 f0 = fpHand(sp, 1.0);
        Vfx.Fx eye = Vfx.at(level, f0, ticks + 5, RuneArt.onlyFor(sp));
        Vfx.Sprite o1 = RuneArt.orb(eye, f0, 0.1);
        out.each(1, ticks, 1, t -> {
            if (!RuneKit.sameLife(sp, life)) {
                o3.remove();
                o1.remove();
                return;
            }
            double q = t / (double) Math.max(1, ticks);
            Vec3 h = RuneKit.bowHand(sp);
            o3.to(h, 0.3 + 0.6 * q, 1);
            o1.to(fpHand(sp, 1.0), 0.1 + 0.14 * q, 1);
            // 2026-12-03 CI 47032704936: 손 둘레의 짧은 번개 줄은 3인칭 영상에서 몸을 가로지르는 긴 가로 막대로 보였음 → 손에서 튀는 번개 불티
            if (t % 2 == 0) RuneArt.embers(sp.level(), h, 3, 0.6, 0.22, 8);
        });
        o3.fade(ticks, 3);
        o1.fade(ticks, 3);
    }

    // ------------------------------------------------------------ 라이트닝 스트라이크 (희귀)

    /** 작은 먹구름 높이 (땅 위 — 3인칭 화면 안 · 1인칭 조준점 위, ThunderlordSkills 하늘 5.2칸과 같은 뜻) */
    private static final double SKY_LOW = 4.6;

    /**
     * 라이트닝 스트라이크: 조준한 곳 (range 칸) 하늘에 작은 먹구름이 모이고 (0 ~ first 틱 — 땅에 범위 고리 · 구름 속 번쩍임) first 틱부터 gap 틱마다 벼락 세 줄기
     * (둘레 radius 칸의 적 — 첫째 · 둘째 위력 × mult, 셋째는 크고 위력 × crush · stun 틱 기절) → 구름이 흩어짐
     */
    static boolean lightningStrike(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Vec3 g = VfxKit.ground(level, RuneKit.groundAim(sp, k.num("range")));
        double R = k.num("radius");
        int first = (int) k.num("first");
        int gap = (int) k.num("gap");
        int bolts = (int) k.num("hits") + 1;
        int end = first + (bolts - 1) * gap;
        Vec3 sky = V.up(g, SKY_LOW);
        RuneArt.cloud(level, sky, 2.0, 0, 2, 0.4, false, Opt.of());
        RuneKit.later(8, () -> {
            if (RuneKit.sameLife(sp, life)) RuneArt.cloud(sp.level(), sky, 2.3, 2, 4, (end - 8) / 20.0 + 0.15, true, Opt.of());
        });
        RuneArt.ring(level, V.up(g, 0.03), R, first - 2, end - first + 8);
        SkillFx.play(level, "entity.lightning_bolt.thunder", g, 0.35, 1.6);
        // 모일 때: 구름 속 번쩍임 · 땅을 기는 잔 번개
        for (int t = 3; t < first; t += 3) {
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                RuneArt.arc(d, V.add(sky, new Vec3((Kit.rand() - 0.5) * 2.6, -0.3, (Kit.rand() - 0.5) * 2.6)),
                        V.add(sky, new Vec3((Kit.rand() - 0.5) * 2.6, -0.6, (Kit.rand() - 0.5) * 2.6)), 0.12, Opt.of("alpha", 0.85));
                Vec3 p = VfxKit.ground(d, jitter(g, R));
                zap(sp, d, V.up(p, 0.1), V.up(VfxKit.ground(d, jitter(p, 1.4)), 0.1), 0.2, 0.15, Opt.of("alpha", 0.7));
            });
        }
        double mult = k.num("mult");
        double crush = k.num("crush");
        int stun = (int) k.num("stun");
        for (int i = 0; i < bolts; i++) {
            final boolean last = i == bolts - 1;
            final int ii = i;
            RuneKit.later(first + i * gap, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                Vec3 p = ii == 0 || last ? g : VfxKit.ground(d, jitter(g, R * 0.45));
                double h = sky.y - p.y + 0.2;
                bolt(d, p, h, last ? 1.4 : 1.0);
                if (last) {
                    // 셋째 벼락: 굵은 번개 기둥 · 범위 끝까지 번개 고리 · 충격파 · 땅에 번지는 번개 줄
                    RuneArt.pillar(d, p, h, 1, 7, 0.55, false, Opt.of());
                    RuneArt.volt(d, V.up(p, 0.08), R, 0.5, Opt.of());
                    RuneArt.shock(d, p, R * 2.3, 1, null);
                    spread(sp, d, p, 4, R * 0.9, 0.6);
                    SkillFx.play(d, "entity.lightning_bolt.thunder", p, 0.6, 1.25);
                }
                for (LivingEntity e : Kit.around(sp, g, R, 4)) {
                    hit(sp, life, e, P, last ? crush : mult, r.stat(), last ? x -> RuneKit.stun(x, stun, GLOW, true) : null);
                }
            });
        }
        RuneKit.later(end + 2, () -> {
            if (RuneKit.sameLife(sp, life)) RuneArt.cloud(sp.level(), sky, 2.3, 6, 2, 0.5, false, Opt.of());
        });
        return true;
    }

    // ------------------------------------------------------------ 스태틱 케이지 (고귀)

    /** 우리 기둥 높이 (칸) */
    private static final double POST_H = 3.6;

    /**
     * 스태틱 케이지: 조준한 곳 (range 칸) 둘레 radius 칸에 번개 기둥 pillars 개가 2틱부터 한 틱씩 내리꽂혀 우리가 됨 (땅에 범위 고리 · 기둥 사이를 잇는 지직이는 줄) →
     * first 틱부터 gap 틱마다 기둥에서 안의 적에게 번개가 꽂힘 (hits 번 — 위력 × mult) → 마지막 6틱 동안 기둥이 가운데로 오그라들고 end 틱에 가운데에서 터짐
     * (위력 × crush · stun 틱 기절 — 둘레 radius + 0.5칸)
     */
    static boolean staticCage(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Vec3 g = VfxKit.ground(level, RuneKit.groundAim(sp, k.num("range")));
        double R = k.num("radius");
        int n = Math.max(3, (int) k.num("pillars"));
        int hits = (int) k.num("hits");
        int first = (int) k.num("first");
        int gap = (int) k.num("gap");
        int end = first + hits * gap;
        int shrink = end - 6;
        double a0 = Kit.rand() * 360;
        Vec3[] posts = new Vec3[n];
        for (int i = 0; i < n; i++) posts[i] = VfxKit.ground(level, V.add(g, RuneKit.turn(new Vec3(1, 0, 0), a0 + i * 360.0 / n), R));
        RuneArt.ring(level, V.up(g, 0.03), R, 6, shrink - 6);
        RuneArt.volt(level, V.up(g, 0.06), R, 0.5, Opt.of("alpha", 0.7));
        SkillFx.play(level, "block.beacon.activate", g, 0.6, 1.6);
        // 기둥이 하나씩 내리꽂힘 → 오그라들기 전까지 지직임
        for (int i = 0; i < n; i++) {
            final Vec3 p = posts[i];
            final int at = 2 + i;
            final int ii = i;
            RuneKit.later(at, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                RuneArt.pillar(d, p, POST_H, 0, 3, 0.15, false, Opt.of());
                RuneArt.volt(d, V.up(p, 0.05), 0.7, 0.35, Opt.of());
                RuneArt.flash(d, V.up(p, 0.4), 1.2, null);
                RuneArt.embers(d, V.up(p, 0.3), 5, 0.8, 0.28, 12);
                SkillFx.play(d, "entity.lightning_bolt.impact", p, 0.4, 1.45 + ii * 0.06);
            });
            RuneKit.later(at + 3, () -> {
                if (RuneKit.sameLife(sp, life)) RuneArt.pillar(sp.level(), p, POST_H, 3, 3, Math.max(0.1, (shrink - at - 3) / 20.0), true, Opt.of());
            });
        }
        // 기둥 사이를 잇는 지직이는 줄 (4틱마다 — 높이가 바뀜)
        for (int t = 8; t < shrink; t += 4) {
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                for (int i = 0; i < n; i++) {
                    zap(sp, d, V.up(posts[i], 0.5 + Kit.rand() * 2.6), V.up(posts[(i + 1) % n], 0.5 + Kit.rand() * 2.6), 0.25, 0.22, Opt.of("alpha", 0.9));
                }
            });
        }
        // 감전: 기둥에서 안의 적에게 번개 (hits 번)
        double mult = k.num("mult");
        for (int z = 0; z < hits; z++) {
            RuneKit.later(first + z * gap, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                int drawn = 0;
                for (LivingEntity e : Kit.around(sp, g, R + 0.3, 3)) {
                    Vec3 b = Kit.bodyPoint(e);
                    if (drawn++ < 5) {
                        int a = (int) (Kit.rand() * n);
                        int c = (a + 1 + (int) (Kit.rand() * (n - 1))) % n;
                        zap(sp, d, V.up(posts[a], 1.2 + Kit.rand() * 1.6), b, 0.35, 0.28, Opt.of("flash", true));
                        zap(sp, d, V.up(posts[c], 1.2 + Kit.rand() * 1.6), b, 0.35, 0.28, Opt.of("flash", true));
                        RuneArt.flash(d, b, 1.1 + Kit.bodyPad(e) * 0.4, null);
                    }
                    hit(sp, life, e, P, mult, r.stat(), null);
                }
                // 안을 가로지르는 번개 (맞은 적이 없어도)
                for (int j = 0; j < 2; j++) {
                    int a = (int) (Kit.rand() * n);
                    zap(sp, d, V.up(posts[a], 1.0 + Kit.rand() * 1.8), V.up(posts[(a + n / 2) % n], 1.0 + Kit.rand() * 1.8), 0.4, 0.25, Opt.of("flash", true));
                }
                RuneArt.volt(d, V.up(g, 0.06), R * 0.85, 0.4, Opt.of());
                SkillFx.play(d, "entity.lightning_bolt.impact", g, 0.5, 1.7);
            });
        }
        // 오그라듦: 기둥이 가운데 쪽으로 (두 번) → 가운데에서 터짐
        for (int s = 1; s <= 2; s++) {
            final double q = 1 - s / 3.0;
            final double pitch = 1.4 + s * 0.2;
            RuneKit.later(shrink + (s - 1) * 3, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                Vec3[] in = new Vec3[n];
                for (int i = 0; i < n; i++) in[i] = VfxKit.ground(d, V.lerp(g, posts[i], q));
                for (int i = 0; i < n; i++) {
                    RuneArt.pillar(d, in[i], POST_H * (0.75 + q * 0.25), 3, 2, 0.15, false, Opt.of());
                    zap(sp, d, V.up(in[i], 0.8 + Kit.rand() * 1.6), V.up(in[(i + 1) % n], 0.8 + Kit.rand() * 1.6), 0.2, 0.15, Opt.of("flash", true));
                }
                SkillFx.play(d, "block.beacon.power_select", g, 0.6, pitch);
            });
        }
        double crush = k.num("crush");
        int stun = (int) k.num("stun");
        RuneKit.later(end, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel d = sp.level();
            RuneArt.pillar(d, g, 6.5, 1, 7, 0.6, false, Opt.of());
            RuneArt.boom(d, V.up(g, 0.6), 1.6, null);
            RuneArt.volt(d, V.up(g, 0.08), R + 0.5, 0.5, Opt.of());
            RuneArt.shock(d, g, (R + 0.5) * 2.4, 1, null);
            RuneArt.flash(d, V.up(g, 1.2), 3.0, null);
            for (int i = 0; i < n; i++) zap(sp, d, V.up(g, 1.0), V.up(posts[i], 0.3), 0.3, 0.3, Opt.of("flash", true));
            spread(sp, d, g, 5, R + 0.8, 0.7);
            SkillFx.play(d, "entity.lightning_bolt.thunder", g, 0.7, 1.35);
            SkillFx.play(d, "entity.lightning_bolt.impact", g, 0.9, 1.0);
            for (LivingEntity e : Kit.around(sp, g, R + 0.5, 3)) hit(sp, life, e, P, crush, r.stat(), x -> RuneKit.stun(x, stun, GLOW, true));
        });
        return true;
    }

    // ------------------------------------------------------------ 썬더 클리브 (고귀)

    /**
     * 썬더 클리브: 3D 룬 칼을 치켜들고 (slam − 4 틱 — 칼날을 감는 번개 · 머리 위 전기 구슬) slam 틱에 앞 range 칸 · cone 도를 내려찍음 (위력 × mult — 세로 참격은 앞을 봄 ·
     * 1인칭 화면 가운데 곧게, 찍은 자리 섬광 · 번개 고리 · 그을린 땅 · 충격파) → 찍은 자리에서 번개 forks 갈래 (fan 도씩 벌어짐) 가 땅을 타고 쓴 사람 앞 forkLen 칸까지
     * crawl 틱 동안 기어감 (그을린 두 줄 · 머리의 번쩍임) → 다 닿은 틱에 갈래 줄이 번쩍이고 끝에서 터짐 (갈래에서 1.1칸 · 끝 둘레 2칸의 적에게 위력 × crush 한 번)
     */
    static boolean thunderCleave(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        int slam = (int) k.num("slam");
        int crawl = Math.max(1, (int) k.num("crawl"));
        int forks = Math.max(1, (int) k.num("forks"));
        double forkLen = k.num("forkLen");
        double fan = k.num("fan");
        double range = k.num("range");
        Vec3 f = front(sp);
        Vec3 c0 = sp.position();
        // 치켜듦: 3D 룬 칼 (세로 — 뒤 위에서 앞 아래로 내려찍음, slam − 2 ~ slam) · 칼날을 감는 번개 · 머리 위 전기 구슬
        RuneSwing.sword(sp, life, 1.2, 0.6, 3.6, 90, 95, -70, Math.max(1, slam - 3), 3, 4, "in", GLOW, CORE);
        // 2026-12-03 CI 47032704936: 머리 위 짧은 번개 줄은 3인칭 영상에서 칼자루를 가로지르는 긴 가로 막대로 보였음 → 전기 구슬 · 튀는 번개 불티.
        // 1인칭: 치켜든 칼이 화면 위 밖이라 화면 위쪽 가운데에 작은 전기 구슬
        Vec3 top0 = V.add(V.up(sp.getEyePosition(), 1.1), f, -0.3);
        Vfx.Fx up = Vfx.at(level, top0, slam + 4, RuneArt.hideFor(sp));
        Vfx.Sprite ball = RuneArt.orb(up, top0, 0.35);
        Vec3 fpTop0 = fpTop(sp);
        Vfx.Fx upFp = Vfx.at(level, fpTop0, slam + 4, RuneArt.onlyFor(sp));
        Vfx.Sprite ballFp = RuneArt.orb(upFp, fpTop0, 0.08);
        up.each(1, slam - 1, 1, t -> {
            if (!RuneKit.sameLife(sp, life)) {
                ball.remove();
                ballFp.remove();
                return;
            }
            Vec3 top = V.add(V.up(sp.getEyePosition(), 1.1), front(sp), -0.3);
            ball.to(top, 0.35 + 0.55 * t / slam, 1);
            ballFp.to(fpTop(sp), 0.08 + 0.14 * t / slam, 1);
            if (t % 2 == 1) RuneArt.embers(sp.level(), top, 3, 0.7, 0.24, 8);
        });
        ball.fade(slam - 1, 2);
        ballFp.fade(slam - 1, 2);
        SkillFx.play(level, "item.trident.thunder", c0, 0.35, 1.6);
        SkillFx.play(level, "block.beacon.power_select", c0, 0.5, 1.3);
        // 내려찍음
        Vec3 g = VfxKit.ground(level, V.add(c0, f, 2.2));
        RuneKit.later(slam, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel d = sp.level();
            Vec3 ff = front(sp);
            RuneKit.arc(d, V.up(V.add(sp.position(), ff, 2.2), 1.3), ff, Opt.of("shape", "heavy", "flip", false, "size", 3.4, "life", 0.26, "speed", 1.5, "spin", -6.0,
                    "front", true, "color", GLOW, "aura", CORE));
            // 칼에 감긴 번개가 찍은 자리로 떨어짐 (하늘에서 내리꽂는 벼락 · 번개 기둥)
            RuneArt.pillar(d, g, 4.6, 1, 6, 0.38, false, Opt.of());
            RuneArt.thunder(d, jitter(g, 0.3), 4.6, 0.3, Opt.of());
            RuneArt.flash(d, V.up(g, 0.6), 2.4, null);
            RuneArt.volt(d, V.up(g, 0.07), 1.8, 0.45, Opt.of());
            RuneArt.crack(d, g, 3.2, null);
            RuneArt.shock(d, g, 4.2, 1, RuneArt.hideFor(sp));
            RuneArt.embers(d, V.up(g, 0.3), 12, 1.6, 0.34, 16);
            SkillFx.play(d, "mace.heavy_smash_ground", g, 0.8, 1.0);
            SkillFx.play(d, "entity.lightning_bolt.impact", g, 0.7, 1.4);
            for (LivingEntity e : RuneKit.coneTargets(sp, range, k.num("cone"), 12)) hit(sp, life, e, P, k.num("mult"), r.stat(), null);
        });
        // 땅을 기는 번개 갈래
        Vec3[][] paths = new Vec3[forks][crawl + 1];
        for (int i = 0; i < forks; i++) {
            double ang = forks == 1 ? 0 : -fan + 2 * fan * i / (forks - 1);
            Vec3 d = RuneKit.turn(f, ang);
            Vec3 end = V.add(c0, d, forkLen);
            Vec3 side = V.rightOf(d);
            for (int s = 0; s <= crawl; s++) {
                double q = s / (double) crawl;
                Vec3 p = V.lerp(g, end, q);
                if (s > 0 && s < crawl) p = V.add(p, side, (Kit.rand() - 0.5) * 0.7); // 지그재그
                paths[i][s] = VfxKit.ground(level, p);
            }
        }
        for (int s = 1; s <= crawl; s++) {
            final int ss = s;
            RuneKit.later(slam + s, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                for (int i = 0; i < forks; i++) {
                    Vec3 a = paths[i][ss - 1];
                    Vec3 b = paths[i][ss];
                    RuneArt.wheel(d, V.up(a, 0.06), V.up(b, 0.06), 0.6 + (crawl - ss) * 0.05, Opt.of());
                    zap(sp, d, V.up(a, 0.2), V.up(b, 0.25), 0, 0.12, Opt.of("flash", true));
                    if (ss % 2 == 0) RuneArt.embers(d, V.up(b, 0.2), 3, 0.6, 0.22, 10);
                }
                if (ss % 3 == 0) SkillFx.play(d, "entity.lightning_bolt.impact", paths[forks / 2][ss], 0.25, 1.9);
            });
        }
        double crush = k.num("crush");
        RuneKit.later(slam + crawl, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel d = sp.level();
            Set<UUID> struck = new HashSet<>();
            for (int i = 0; i < forks; i++) {
                Vec3 end = paths[i][crawl];
                zap(sp, d, V.up(paths[i][0], 0.3), V.up(end, 0.3), 0.3, 0.3, Opt.of("flash", true));
                RuneArt.pillar(d, end, 3.2, 1, 6, 0.4, false, Opt.of());
                RuneArt.burst(d, V.up(end, 0.8), 1.4, 0.35, Opt.of());
                RuneArt.volt(d, V.up(end, 0.07), 1.6, 0.45, Opt.of());
                RuneArt.crack(d, end, 2.4, null);
                SkillFx.play(d, "entity.lightning_bolt.impact", end, 0.6, 1.2 + i * 0.1);
                for (LivingEntity e : Kit.around(sp, end, 2.0, 3)) if (struck.add(e.getUUID())) hit(sp, life, e, P, crush, r.stat(), null);
                for (LivingEntity e : Kit.around(sp, V.lerp(paths[i][0], end, 0.5), V.hdist(paths[i][0], end) / 2 + 1.5, 3)) {
                    if (struck.contains(e.getUUID()) || segDist(e.position(), paths[i][0], end) > 1.1 + Kit.bodyPad(e)) continue;
                    struck.add(e.getUUID());
                    hit(sp, life, e, P, crush, r.stat(), null);
                }
            }
            SkillFx.play(d, "item.trident.thunder", paths[forks / 2][crawl], 0.5, 1.3);
        });
        return true;
    }

    /** 수평 거리: p 에서 선분 a → b 까지 */
    private static double segDist(Vec3 p, Vec3 a, Vec3 b) {
        double dx = b.x - a.x;
        double dz = b.z - a.z;
        double l2 = dx * dx + dz * dz;
        double t = l2 < 1e-9 ? 0 : Math.max(0, Math.min(1, ((p.x - a.x) * dx + (p.z - a.z) * dz) / l2));
        return Math.hypot(p.x - (a.x + dx * t), p.z - (a.z + dz * t));
    }

    // ------------------------------------------------------------ 스톰 클라우드 (영웅)

    /** 큰 먹구름 높이 (땅 위 — 2026-12-03 CI 47032704936: 6.6칸은 영웅 3인칭 영상 화면 위로 구름 아래 절반만 보였음 → 5.6) */
    private static final double SKY_HIGH = 5.6;

    /**
     * 스톰 클라우드: 조준한 곳 (range 칸) 하늘에 큰 먹구름 (가운데 하나 · 둘레 넷 — 반지름 radius 칸을 덮음) 이 모여 머묾 (땅에 범위 고리 · 구름 속 번쩍임) → first 틱부터
     * gap 틱마다 구름 아래 적 (가까운 것부터 돌아가며) 에게 벼락 (둘레 strike 칸 — 위력 × mult, hits 번 · 땅에 번지는 번개 줄) → 끝 틱에 구름 가운데로 큰 벼락 (둘레
     * finalRadius 칸 — 위력 × crush) → 구름이 흩어짐. 적이 없으면 벼락은 구름 아래 아무 데. 1인칭: 구름은 하늘 위라 화면을 가리지 않음
     */
    static boolean stormCloud(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Vec3 g = VfxKit.ground(level, RuneKit.groundAim(sp, k.num("range")));
        double R = k.num("radius");
        double sr = k.num("strike");
        double fr = k.num("finalRadius");
        int hits = (int) k.num("hits");
        int first = (int) k.num("first");
        int gap = (int) k.num("gap");
        int end = first + hits * gap;
        Vec3 sky = V.up(g, SKY_HIGH);
        // 구름 다섯 (가운데 · 둘레 넷): 모임 (0 ~ 9) → 일렁임 (9 ~ end) → 흩어짐
        Vec3[] puffs = new Vec3[5];
        double[] sizes = new double[5];
        puffs[0] = sky;
        sizes[0] = 3.6;
        double a0 = Kit.rand() * 90;
        for (int i = 1; i < 5; i++) {
            puffs[i] = V.add(V.up(sky, (Kit.rand() - 0.5) * 0.6), RuneKit.turn(new Vec3(1, 0, 0), a0 + i * 90), R * 0.55);
            sizes[i] = 2.5;
        }
        for (int i = 0; i < 5; i++) RuneArt.cloud(level, puffs[i], sizes[i] * 0.85, 0, 2, 0.45, false, Opt.of());
        // 일렁임은 흩어지는 구름 (end + 2) 이 나온 뒤까지 옅어지지 않게 (fade 몫 작게 — CI 47032704936: 끝 1초 동안 옅어졌다가 흩어지는 구름이 다시 짙게 나와 깜빡였음)
        RuneKit.later(9, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            for (int i = 0; i < 5; i++) RuneArt.cloud(sp.level(), puffs[i], sizes[i], 2, 4, (end + 5 - 9) / 20.0, true, Opt.of("alpha", 0.95, "fade", 0.03));
        });
        // 땅의 범위: 1초마다 지직이는 번개 고리 (반지름 radius — 땅 고리 그림 ring 은 반지름 7칸에서 굵은 도트 띠로 화면 아래를 덮었음)
        for (int t = 6; t < end; t += 20) {
            RuneKit.later(t, () -> {
                if (RuneKit.sameLife(sp, life)) RuneArt.volt(sp.level(), V.up(g, 0.05), R, 0.6, Opt.of("alpha", 0.6));
            });
        }
        SkillFx.play(level, "entity.lightning_bolt.thunder", g, 0.45, 0.8);
        SkillFx.play(level, "block.beacon.activate", sp.position(), 0.6, 1.4);
        // 구름 속 번쩍임 (8틱마다)
        for (int t = 4; t < end; t += 8) {
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                Vec3 a = V.add(jitter(sky, R * 0.8), new Vec3(0, -0.4, 0), 1);
                RuneArt.arc(d, a, V.add(jitter(a, 2.4), new Vec3(0, -0.5, 0), 1), 0.15, Opt.of("alpha", 0.9));
            });
        }
        // 벼락: 구름 아래 가까운 적부터 돌아가며
        double mult = k.num("mult");
        int[] turn = {0};
        for (int z = 0; z < hits; z++) {
            RuneKit.later(first + z * gap, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel d = sp.level();
                List<LivingEntity> under = RuneKit.nearestTo(Kit.around(sp, g, R, 6), g);
                Vec3 p;
                if (under.isEmpty()) p = VfxKit.ground(d, jitter(g, R * 0.8));
                else {
                    LivingEntity tgt = under.get(turn[0]++ % under.size());
                    p = VfxKit.ground(d, tgt.position());
                }
                bolt(d, p, sky.y - p.y - 0.4, 1.15);
                spread(sp, d, p, 3, sr + 0.6, 0.5);
                for (LivingEntity e : Kit.around(sp, p, sr, 4)) hit(sp, life, e, P, mult, r.stat(), null);
            });
        }
        // 큰 벼락
        double crush = k.num("crush");
        RuneKit.later(end, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            ServerLevel d = sp.level();
            double h = sky.y - g.y;
            RuneArt.pillar(d, g, h + 0.6, 1, 7, 0.7, false, Opt.of());
            for (int i = 0; i < 3; i++) RuneArt.thunder(d, VfxKit.ground(d, jitter(g, fr * 0.7)), h, 0.35, Opt.of("alpha", 0.9));
            RuneArt.boom(d, V.up(g, 0.8), 2.2, null);
            RuneArt.volt(d, V.up(g, 0.08), fr, 0.55, Opt.of());
            RuneArt.shock(d, g, fr * 2.4, 1, null);
            RuneArt.crack(d, g, fr * 1.3, null);
            RuneArt.flash(d, V.up(g, 1.5), 3.4, null);
            spread(sp, d, g, 6, fr + 1.0, 0.8);
            SkillFx.play(d, "entity.lightning_bolt.thunder", g, 0.9, 1.0);
            SkillFx.play(d, "entity.lightning_bolt.impact", g, 1.0, 0.9);
            for (LivingEntity e : Kit.around(sp, g, fr, 5)) hit(sp, life, e, P, crush, r.stat(), null);
        });
        RuneKit.later(end + 2, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            for (int i = 0; i < 5; i++) RuneArt.cloud(sp.level(), puffs[i], sizes[i], 6, 2, 0.6, false, Opt.of());
        });
        return true;
    }
}
