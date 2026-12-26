package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.BossKit.fighters;
import static mmorpg.fabric.boss.BossKit.hdist;
import static mmorpg.fabric.boss.BossKit.play;
import static mmorpg.fabric.boss.BossKit.random;
import static mmorpg.fabric.boss.BossKit.snd;
import static mmorpg.fabric.boss.BossKit.sound;
import static mmorpg.fabric.boss.BossMore.TAU;
import static mmorpg.fabric.boss.BossMore.UP;
import static mmorpg.fabric.boss.BossMore.add;
import static mmorpg.fabric.boss.BossMore.arenaR;
import static mmorpg.fabric.boss.BossMore.dirOf;
import static mmorpg.fabric.boss.BossMore.up;
import static mmorpg.fabric.boss.Bosses.step;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Obj;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.rune.RuneProps;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-26 수르트 덧붙임 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘" — {@link BossMore}, 수치는 BOSSES.surtr.more).
 * <ul>
 * <li>세계를 가르는 칼 (cleave — 필드를 덮는 큰 광역기): 레바테인을 하늘로 들면 칼이 하늘까지 커짐 (새 동작 cleave · 커진 칼 모양 su_blade) → 오른쪽으로 쓰러져
 * 몸을 축으로 앞 반쪽을 휩씀 → 몸을 돌려 (칼을 다시 하늘로) 남은 반쪽. 휩쓸 쪽 바닥이 붉게 · 시작 줄과 끝 줄이 금빛 · 도는 쪽 화살표.
 * 2페이즈: 한 번에 세 쪽 (270°) — 남는 4분의 1만 안전, 다음 칼은 그 옆 4분의 1을 남김</li>
 * <li>불씨 돌리기 (kindle — 규칙 있는 기믹): 수르트가 왼손을 입 앞에 모아 불씨를 불어 날림 (새 동작 kindle) → 몸에서 먼 사람들 머리 위에 불씨 (bm_ember — time 틱 뒤 터짐:
 * 둘레 boom 칸 모두 피해 + 불). 필드 곳곳에 솟은 니플헤임의 얼음 조각에 닿으면 꺼짐 (조각은 한 번 쓰면 녹음 — respawn 틱 뒤 다른 곳에). 불씨를 지닌 사람이 다른 사람에게
 * 닿으면 옮겨붙음 (조금 더 뜨거워짐 — 남은 때 −pass 틱 · 옮긴 사람은 잠시 다시 받지 않음) → 얼음 조각에 더 가까운 동료에게 넘겨 주는 이어달리기.
 * 2페이즈: 불씨 하나 더 · 얼음 조각이 불씨 수만큼만 · 다시 솟지 않음 · 더 짧음</li>
 * <li>싸움터 (stage): 노을 하늘 · 싸우는 사람 둘레에 떠오르는 불티 · 아지랑이 너머 무스펠헤임 불의 거인들 (bm_firegiant). 체력 절반 아래: 더 어두운 하늘 · 거인이 더 ·
 * 담장 밖에 떨어지는 메테오</li>
 * </ul>
 */
public final class MoreSurtr implements BossMore.Add {
    static final double[] FIRE = BossSurtr.FIRE;
    static final double[] LAVA = BossSurtr.LAVA;
    static final double[] EMBER = BossSurtr.EMBER;
    static final double[] GOLD = BossSurtr.GOLD;
    static final double[] ICE = BossSurtr.ICE;
    static final double[] ASH = BossSurtr.ASH;
    static final double[] DANGER = {1.0, 0.3, 0.08};
    static final double[] LINE = {1.0, 0.9, 0.62};
    /** 커진 칼 물들임: 검은 날 몸 · 불빛 */
    static final double[] BLADE_BODY = {0.16, 0.07, 0.05};
    static final double[] BLADE_GLOW = {1.0, 0.42, 0.08};
    static final double[] GIANT = {1.0, 0.42, 0.14};
    /** 커진 칼 모델 길이 (su_blade — 날 끝 416 px = 26칸) */
    static final double BLADE_LEN = 26.0;

    @Override
    public String key() {
        return "surtr";
    }

    @Override
    public List<String> ids() {
        return List.of("cleave", "kindle");
    }

    @Override
    public boolean forced() {
        return BossSurtr.forceNext != null;
    }

    @Override
    public boolean free(Bosses.Unit u, BossMore.State s) {
        BossSurtr.M m = BossSurtr.mem(u);
        long now = Tasks.now();
        return m != null && m.body != null && s.data == null && m.leap == null && m.ragnarok == null && m.inferno == null && m.counter == null && now >= m.bigUntil
                && now >= m.groggyUntil && now >= m.bindUntil && now >= u.staggerUntil;
    }

    @Override
    public int start(Bosses.Unit u, String id, BossMore.State s, long now, List<ServerPlayer> list) {
        return switch (id) {
            case "cleave" -> cleave(u, s, now);
            case "kindle" -> kindle(u, s, now);
            default -> 0;
        };
    }

    @Override
    public void stageStart(Bosses.Enc enc, BossMore.State s) {
        Stage g = new Stage();
        s.stage = g;
        g.fx = BossMore.fx(s, enc.center, 20 * 60 * 15);
        giants(enc, s, g, (int) s.d("stage").num("giants"), false);
    }

    @Override
    public void stagePhase(Bosses.Enc enc, BossMore.State s) {
        if (s.stage instanceof Stage g) {
            g.big = true;
            giants(enc, s, g, (int) s.d("stage").num("giants2"), true);
            g.nextMeteor = Tasks.now() + 20;
            sound(enc, snd(enc, "roar"), enc.center, 0.5, 1.6);
        }
    }

    @Override
    public void tick(Bosses.Enc enc, BossMore.State s, long now) {
        if (s.data instanceof Cleave C) cleaveTick(enc, s, C, now);
        if (s.data instanceof Kindle K) kindleTick(enc, s, K, now);
        if (s.stage instanceof Stage g) stageTick(enc, s, g, now);
    }

    @Override
    public void end(Bosses.Enc enc, BossMore.State s) {
        if (s.data instanceof Cleave C && C.blade != null) C.blade.remove();
        if (s.data instanceof Kindle K) {
            for (Ember E : K.embers) dropMark(E);
            for (Shard S : K.shards) S.clear();
        }
        s.data = null;
    }

    // ------------------------------------------------------------ 세계를 가르는 칼

    /** 칼질 하나: 시작 각 a0 (몸 둘레) · 도는 쪽 dir · 휩쓰는 각 span · 보는 쪽 face · 때 (들기 t0 → 쓰러짐 fallAt → 휩쓸기 sweepAt ~ endAt) */
    static final class Cut {
        final double a0;
        final int dir;
        final double span;
        final double face;
        final long t0;
        final long fallAt;
        final long sweepAt;
        final long endAt;
        final Set<UUID> hit = new HashSet<>();
        double prog = -0.02;
        Quaternionf raised;
        Vec3 hand;
        /** 단계를 했는지 (시작 틱이 이번 틱일 때도 — 덧붙임 틱이 고르기보다 먼저 돌았을 수 있음) */
        boolean begun;
        boolean landed;
        boolean faded;
        boolean removed;

        Cut(double a0, int dir, double span, long t0, int lead, int fall, int sweep) {
            this.a0 = a0;
            this.dir = dir;
            this.span = span;
            this.face = a0 + dir * span / 2;
            this.t0 = t0;
            this.fallAt = t0 + lead;
            this.sweepAt = fallAt + fall;
            this.endAt = sweepAt + sweep;
        }

        /** 각 a 가 이 칼질의 시작 줄에서 도는 쪽으로 얼마나 (0 ~ 2π) */
        double progOf(double a) {
            double v = (dir * (a - a0)) % TAU;
            return v < 0 ? v + TAU : v;
        }
    }

    static final class Cleave {
        final Vfx.Fx fx;
        final List<Cut> cuts = new ArrayList<>();
        Vec3 pivot;
        double len;
        double scale;
        Vfx.Group blade;
        int hits;
        final List<int[]> hitLog = new ArrayList<>();

        Cleave(Vfx.Fx fx) {
            this.fx = fx;
        }
    }

    int cleave(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        Obj d = s.d("cleave");
        BossSurtr.M m = BossSurtr.mem(u);
        if (m == null || m.body == null) return 0;
        Vec3 c = enc.center;
        double R = arenaR(u);
        int lead = (int) d.num("lead");
        int fall = (int) d.num("fall");
        int sweep = (int) d.num(s.phase2 ? "sweep2" : "sweep");
        int between = (int) d.num("between");
        int cuts = (int) d.num(s.phase2 ? "cuts2" : "cuts");
        double span = Math.toRadians(d.num(s.phase2 ? "span2" : "span"));
        Cleave C = new Cleave(BossMore.fx(s, c, 2400));
        BossSurtr.Body b = m.body;
        C.pivot = new Vec3(b.x, c.y + d.num("height"), b.z);
        C.len = hdist(C.pivot, c) + R + 1.0;
        C.scale = C.len / BLADE_LEN;
        // 앞 (지금 보는 쪽) 부터: 오른쪽에서 앞을 지나 왼쪽으로 (각이 줄어듦 — 동작 cleave 와 같은 쪽), 다음 칼은 그 끝 줄에서 이어서
        int dir = -1;
        double a0 = b.yaw + span / 2;
        long t = now;
        for (int k = 0; k < cuts; k++) {
            Cut K = new Cut(a0 + k * dir * span, dir, span, t, lead, fall, sweep);
            C.cuts.add(K);
            t = K.endAt + 14 + between;
        }
        int total = (int) (t - now) + 6;
        s.data = C;
        m.bigUntil = Math.max(m.bigUntil, now + total + 30);
        u.api.cast(u, "more_cleave", total, step(total - 1, (x, n) -> {}));
        BossMore.explain(u, "cleave", "§6[보스] 세계를 가르는 칼: §f레바테인이 하늘까지 커져 몸을 축으로 §6붉게 물든 쪽§f을 휩씁니다 — 금빛 줄 너머로 비키세요. "
                + "몸을 돌려 남은 쪽도 휩씁니다" + (s.phase2 ? " §7(한 번에 세 쪽 — 남는 4분의 1만 안전)" : ""));
        return total;
    }

    /** 칼을 든 손 (하늘로 든 자세 — 동작 cleave 1.0 ~ 2.7초): 몸 오른쪽 · 조금 앞 · 머리 높이 */
    static Vec3 handAt(Bosses.Unit u) {
        BossSurtr.Body b = BossSurtr.mem(u).body;
        Vec3 r = BossSurtr.rightOf(b.yaw);
        Vec3 f = dirOf(b.yaw);
        return new Vec3(b.x + r.x * 2.6 + f.x * 1.2, u.enc.center.y + b.h + 29, b.z + r.z * 2.6 + f.z * 1.2);
    }

    /** 하늘로 든 칼: 날 = 위 (조금 오른쪽으로 기움) · 앞 = 보는 쪽 */
    static Quaternionf raisedRot(double yaw) {
        Vec3 x = UP.scale(0.94).add(BossSurtr.rightOf(yaw).scale(0.34)).normalize();
        Vec3 f = dirOf(yaw);
        Vec3 z = f.subtract(x.scale(x.dot(f))).normalize();
        return Vfx.basis(x, z.cross(x).normalize(), z);
    }

    /** 누운 칼 (각 a 쪽으로 뻗음): 앞 (도는 쪽) 날이 tilt 만큼 아래로 — 땅에서도 날 판이 보이게 */
    static Quaternionf flatRot(double a, int dir, double tilt) {
        Vec3 x = dirOf(a);
        Vec3 f = new Vec3(-Math.sin(a) * dir, 0, Math.cos(a) * dir);
        Vec3 z = f.scale(Math.cos(tilt)).subtract(UP.scale(Math.sin(tilt))).normalize();
        return Vfx.basis(x, z.cross(x).normalize(), z);
    }

    /** p 에서 dir 쪽으로 필드 끝 (반지름 R) 까지 거리 */
    static double toEdge(Vec3 p, Vec3 c, Vec3 dir, double R) {
        double ox = p.x - c.x;
        double oz = p.z - c.z;
        double bb = ox * dir.x + oz * dir.z;
        double cc = ox * ox + oz * oz - R * R;
        double disc = bb * bb - cc;
        return disc <= 0 ? 0 : Math.max(0, -bb + Math.sqrt(disc));
    }

    static void cleaveTick(Bosses.Enc enc, BossMore.State s, Cleave C, long now) {
        Obj d = s.d("cleave");
        Bosses.Unit u = enc;
        BossSurtr.M m = BossSurtr.mem(u);
        if (m == null || m.body == null) return;
        ServerLevel dim = enc.dim;
        Vec3 c = enc.center;
        double R = arenaR(u);
        double tilt = Math.toRadians(d.num("tilt"));
        for (int ci = 0; ci < C.cuts.size(); ci++) {
            Cut K = C.cuts.get(ci);
            if (now < K.t0 || K.removed) continue;
            if (!K.begun) {
                K.begun = true;
                beginCut(u, s, C, K, ci);
            }
            if (now > K.t0 && now < K.fallAt) {
                // 들기: 칼이 하늘까지 자라남 (몸이 돌면 손을 따라)
                if ((now - K.t0) % 2 == 0 && C.blade != null) {
                    double g = Math.min(1, (now - K.t0) / 30.0);
                    double e = g * g * (3 - 2 * g);
                    Vec3 hand = handAt(u);
                    C.blade.to(hand, raisedRot(m.body.yaw), C.scale * (0.08 + 0.92 * e), 2);
                    for (int i = 0; i < 3; i++) {
                        double k = random() * C.len * e;
                        Vec3 at = add(hand, UP.scale(0.94).add(BossSurtr.rightOf(m.body.yaw).scale(0.34)).normalize(), k);
                        dim.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 4, 0.8, 0.8, 0.8, 0.03);
                    }
                    if ((now - K.t0) % 8 == 0) dim.sendParticles(ParticleTypes.LAVA, hand.x, hand.y, hand.z, 4, 1.0, 1.0, 1.0, 0.1);
                }
                if (now == K.fallAt - 1) {
                    K.hand = handAt(u);
                    K.raised = raisedRot(m.body.yaw);
                }
            }
            if (now >= K.fallAt && now < K.sweepAt && C.blade != null) {
                // 쓰러짐: 손에서 몸 둘레 바닥 쪽으로 · 하늘에서 시작 줄로 (점점 빠르게)
                if (K.hand == null) {
                    K.hand = handAt(u);
                    K.raised = raisedRot(m.body.yaw);
                }
                double t = (now - K.fallAt + 1) / (double) (K.sweepAt - K.fallAt);
                double e = t * t;
                Vec3 at = K.hand.add(C.pivot.subtract(K.hand).scale(e));
                Quaternionf q = new Quaternionf(K.raised).slerp(flatRot(K.a0, K.dir, tilt), (float) e);
                C.blade.to(at, q, C.scale, 1);
            }
            if (now >= K.sweepAt && !K.landed) {
                K.landed = true;
                landCut(u, s, C, K);
            }
            if (now > K.sweepAt && now <= K.endAt) sweepTick(u, s, C, K, now, tilt);
            if (now >= K.endAt + 4 && !K.faded && C.blade != null) {
                K.faded = true;
                // 칼이 불티로 흩어짐 (끝 줄을 따라)
                Vfx.Group g = C.blade;
                g.size(C.scale * 0.04, 8);
                double a1 = K.a0 + K.dir * K.span;
                Vec3 dv = dirOf(a1);
                double L = Math.min(C.len, toEdge(C.pivot, c, dv, R));
                for (double r = 4; r <= L; r += 4) {
                    Vec3 at = new Vec3(C.pivot.x + dv.x * r, c.y + 1.2, C.pivot.z + dv.z * r);
                    dim.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 6, 0.6, 0.5, 0.6, 0.06);
                    if (r % 8 < 4) SkillFx.fx(dim, "rpg:ember", at, Opt.of("size", 1.4, "life", 0.8, "speed", 2.0, "color", EMBER, "alpha", 0.9));
                }
                play(dim, snd(u, "burn"), C.pivot, 0.8, 1.2);
            }
            if (now >= K.endAt + 14) {
                K.removed = true;
                if (C.blade != null) C.blade.remove();
                C.blade = null;
            }
        }
        if (now > C.cuts.get(C.cuts.size() - 1).endAt + 20) {
            if (C.blade != null) C.blade.remove();
            C.blade = null;
            s.data = null;
        }
    }

    /** 칼질 시작: 몸을 휩쓸 쪽 가운데로 · 동작 · 하늘로 든 칼 · 바닥 예고 (붉은 쪽 · 시작 줄 · 끝 줄 · 도는 쪽 화살표) */
    static void beginCut(Bosses.Unit u, BossMore.State s, Cleave C, Cut K, int ci) {
        BossSurtr.M m = BossSurtr.mem(u);
        ServerLevel dim = u.dim;
        Vec3 c = u.enc.center;
        double R = arenaR(u);
        m.body.want = K.face;
        u.api.anim(u, "cleave");
        if (C.blade != null) C.blade.remove();
        C.blade = RuneProps.shape(C.fx, "su_blade", handAt(u), raisedRot(m.body.yaw), C.scale * 0.08, BLADE_BODY, BLADE_GLOW);
        int life = (int) (K.endAt - K.t0) + 2;
        Vec3 P = C.pivot;
        Vec3 Pf = new Vec3(P.x, c.y, P.z);
        BossMore.areaMarks(dim, c, R - 0.5, 4.4, life, DANGER, 0.42, (x, z) -> {
            double qx = c.x + x;
            double qz = c.z + z;
            if (Math.hypot(qx - P.x, qz - P.z) < 2.5) return false;
            return K.progOf(Math.atan2(qz - P.z, qx - P.x)) <= K.span;
        });
        for (double a : new double[] {K.a0, K.a0 + K.dir * K.span}) {
            Vec3 dv = dirOf(a);
            double L = toEdge(Pf, c, dv, R - 0.5);
            BossKit.lineMarks(dim, add(Pf, dv, 2.5), add(Pf, dv, L), 1.5, life, LINE);
        }
        // 도는 쪽 화살표 (가운데 · 바깥 두 줄)
        for (double rr : new double[] {R * 0.38, R * 0.7}) {
            int n = Math.max(2, (int) Math.round(K.span / Math.toRadians(34)));
            for (int i = 1; i < n; i++) {
                double a = K.a0 + K.dir * K.span * i / n;
                Vec3 tip = add(Pf, dirOf(a), rr);
                if (hdist(tip, c) > R - 1.5) continue;
                Vec3 fwd = new Vec3(-Math.sin(a) * K.dir, 0, Math.cos(a) * K.dir);
                Vec3 side = dirOf(a);
                for (int sgn = -1; sgn <= 1; sgn += 2) {
                    Vec3 tail = tip.subtract(fwd.scale(2.0)).add(side.scale(1.6 * sgn));
                    BossKit.lineMarks(dim, tail, tip, 0.8, life, GOLD);
                }
            }
        }
        sound(u, snd(u, "charge"), BossSurtr.headAt(u), 0.6, 1.6);
        sound(u, snd(u, ci == 0 ? "roar" : "ignite"), BossSurtr.headAt(u), 0.7, 1.4);
        // 영상: 찍는 사람을 남는 쪽 가운데로 (휩쓸 쪽 가운데의 맞은편)
        if (s.filmHome != null) {
            double safeA = K.face + Math.PI;
            for (ServerPlayer p : fighters(u.enc)) {
                double r = Math.max(14, Math.min(22, hdist(p.position(), Pf)));
                Vec3 to = add(Pf, dirOf(safeA), r);
                if (hdist(to, c) > R - 3) to = add(c, BossMore.dirTo(c, to), R - 3);
                MoreKraken.glide(u, s, p, to, Math.max(10, (int) (K.fallAt - K.t0) - 16));
            }
        }
    }

    /** 칼이 시작 줄에 떨어짐: 줄을 따라 불길 · 쿵 */
    static void landCut(Bosses.Unit u, BossMore.State s, Cleave C, Cut K) {
        ServerLevel dim = u.dim;
        Vec3 c = u.enc.center;
        Vec3 dv = dirOf(K.a0);
        double L = Math.min(C.len, toEdge(C.pivot, c, dv, arenaR(u)));
        for (double r = 5; r <= L; r += 4.5) {
            Vec3 at = new Vec3(C.pivot.x + dv.x * r, c.y, C.pivot.z + dv.z * r);
            BossSurtr.flame(dim, at, 3.6, 0.7, r % 9 < 4.5 ? FIRE : LAVA);
            BossSurtr.dust(dim, at, 3.0, ASH, 0.7);
        }
        Vec3 tip = new Vec3(C.pivot.x + dv.x * L, c.y, C.pivot.z + dv.z * L);
        SkillFx.fx(dim, "rpg:shock_ring", up(tip, 0.1), Opt.of("dir", Vec3.ZERO, "size", 6.0, "life", 0.5, "color", FIRE, "alpha", 0.9));
        sound(u, snd(u, "hit"), new Vec3(C.pivot.x + dv.x * L * 0.5, c.y, C.pivot.z + dv.z * L * 0.5), 0.5, 2.0);
        play(dim, snd(u, "erupt"), C.pivot, 0.6, 1.4);
    }

    /** 휩쓸기 한 틱: 칼을 돌림 · 지나간 사람 맞음 (칼질마다 한 번) · 칼이 지나는 줄에 불길 */
    static void sweepTick(Bosses.Unit u, BossMore.State s, Cleave C, Cut K, long now, double tilt) {
        Obj d = s.d("cleave");
        ServerLevel dim = u.dim;
        Vec3 c = u.enc.center;
        double R = arenaR(u);
        double prev = K.prog;
        double cur = K.span * (now - K.sweepAt) / (double) (K.endAt - K.sweepAt);
        K.prog = cur;
        double a = K.a0 + K.dir * cur;
        if (C.blade != null) C.blade.to(C.pivot, flatRot(a, K.dir, tilt), C.scale, 1);
        Vec3 dv = dirOf(a);
        double L = Math.min(C.len, toEdge(C.pivot, c, dv, R));
        // 불길 (칼이 지나는 줄 — 몇 군데)
        for (int i = 0; i < 3; i++) {
            double r = 4 + random() * Math.max(1, L - 4);
            Vec3 at = new Vec3(C.pivot.x + dv.x * r, c.y, C.pivot.z + dv.z * r);
            BossSurtr.flame(dim, at, 3.2 + random() * 1.4, 0.55, i == 0 ? LAVA : FIRE);
        }
        if ((now - K.sweepAt) % 2 == 0) {
            double r = 6 + random() * Math.max(1, L - 6);
            BossSurtr.scorch(dim, new Vec3(C.pivot.x + dv.x * r, c.y, C.pivot.z + dv.z * r), 3.0);
        }
        for (double r = 6; r <= L; r += 9) dim.sendParticles(ParticleTypes.FLAME, C.pivot.x + dv.x * r, c.y + 1.4, C.pivot.z + dv.z * r, 5, 0.6, 0.6, 0.6, 0.04);
        if ((now - K.sweepAt) % 6 == 1) sound(u, snd(u, "swing"), new Vec3(C.pivot.x + dv.x * L * 0.5, c.y + 2, C.pivot.z + dv.z * L * 0.5), 0.5, 1.4);
        if ((now - K.sweepAt) % 6 == 3) play(dim, snd(u, "fire"), new Vec3(C.pivot.x + dv.x * L * 0.4, c.y + 1, C.pivot.z + dv.z * L * 0.4), 0.7, 1.0);
        // 맞음
        double dmg = d.num("damage");
        int ci = C.cuts.indexOf(K);
        for (ServerPlayer p : fighters(u.enc)) {
            if (K.hit.contains(p.getUUID()) || !BossSurtr.onFloor(u, p)) continue;
            double r = hdist(p.position(), C.pivot);
            if (r > C.len + 0.6) continue;
            double pr = r < 1.5 ? 0 : K.progOf(Math.atan2(p.getZ() - C.pivot.z, p.getX() - C.pivot.x));
            // 칼 폭만큼 너그럽게 (가까운 곳은 각이 넓음)
            double pad = Math.min(0.25, 1.2 / Math.max(2, r));
            if (pr > K.span + pad || pr <= prev - pad || pr > cur + pad) continue;
            K.hit.add(p.getUUID());
            Vec3 fwd = new Vec3(-Math.sin(a) * K.dir, 0, Math.cos(a) * K.dir);
            double kn = d.num("knock");
            if (BossMore.hit(u, p, dmg, fwd.x * kn, fwd.z * kn, d.num("lift"))) {
                BossSurtr.burn(p, d.num("burn"));
                C.hits++;
                C.hitLog.add(new int[] {ci, (int) (now - K.sweepAt)});
            }
            dim.sendParticles(ParticleTypes.LAVA, p.getX(), p.getY() + 1, p.getZ(), 6, 0.3, 0.4, 0.3, 0.1);
        }
    }

    // ------------------------------------------------------------ 불씨 돌리기

    static final class Ember {
        ServerPlayer p;
        long until;
        UUID from;
        long noBack;
        long hopUntil;
        Vfx.Sprite mark;
        int shown = -1;
        boolean done;
        int passes;

        Ember(ServerPlayer p, long until) {
            this.p = p;
            this.until = until;
        }
    }

    /** 니플헤임의 얼음 조각 (한 번 쓰면 녹음 — 다시 솟는 때 backAt, 0 이면 다시 솟지 않음) */
    static final class Shard {
        Vec3 at;
        final List<Vfx.Prop> props = new ArrayList<>();
        boolean melted;
        long backAt;

        void clear() {
            for (Vfx.Prop q : props) q.remove();
            props.clear();
        }
    }

    static final class Kindle {
        final Vfx.Fx fx;
        final List<Ember> embers = new ArrayList<>();
        final List<Shard> shards = new ArrayList<>();
        int flying;
        int doused;
        int passes;
        int booms;
        int boomHits;
        long endAt;

        Kindle(Vfx.Fx fx) {
            this.fx = fx;
        }
    }

    int kindle(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        Obj d = s.d("kindle");
        BossSurtr.M m = BossSurtr.mem(u);
        if (m == null || m.body == null) return 0;
        List<ServerPlayer> fs = new ArrayList<>();
        for (ServerPlayer p : fighters(enc)) if (BossSurtr.onFloor(u, p)) fs.add(p);
        if (fs.isEmpty()) return 0;
        int n = fs.size();
        int k = Math.min(n, Math.max(1, (int) Math.round(n / 2.0)) + (s.phase2 ? 1 : 0));
        // 몸에서 먼 사람부터 (가까이 붙어 싸우는 사람은 남김)
        Vec3 bp = BossSurtr.bfloor(u);
        List<double[]> order = new ArrayList<>();
        for (int i = 0; i < n; i++) order.add(new double[] {i, hdist(fs.get(i).position(), bp) + random() * 0.5});
        order.sort((x, y) -> Double.compare(y[1], x[1]));
        List<ServerPlayer> targets = new ArrayList<>();
        for (int i = 0; i < k; i++) targets.add(fs.get((int) order.get(i)[0]));
        int hit = (int) d.num("hit");
        int fly = (int) d.num("fly");
        int time = (int) d.num(s.phase2 ? "time2" : "time");
        Kindle K = new Kindle(BossMore.fx(s, enc.center, 2400));
        int shardN = k + (s.phase2 ? 0 : (int) d.num("spare"));
        for (int i = 0; i < shardN; i++) {
            Shard S = new Shard();
            Vec3 at = shardSpot(u, s, K, targets);
            if (at == null) continue;
            K.shards.add(S);
            raise(u, K, S, at);
        }
        int total = hit + fly + time + 30;
        K.endAt = now + total;
        K.flying = targets.size();
        s.data = K;
        m.bigUntil = Math.max(m.bigUntil, now + total + 20);
        m.body.want = BossMore.angOf(BossMore.dirTo(bp, targets.get(0).position()));
        u.api.anim(u, "kindle");
        u.api.cast(u, "more_kindle", hit + 16, step(hit + 15, (x, nn) -> {}));
        sound(u, snd(u, "charge"), BossSurtr.headAt(u), 0.9, 1.4);
        BossMore.explain(u, "kindle", "§6[보스] 불씨 돌리기: §f머리 위의 불씨는 잠시 뒤 터집니다 (둘레 모두 피해) — 필드의 §b얼음 조각§f에 닿아 끄세요. "
                + "불씨를 지닌 채 다른 사람에게 닿으면 불씨가 옮겨붙습니다 (더 뜨거워짐)" + (s.phase2 ? " §7(얼음 조각이 불씨 수만큼만)" : ""));
        BossMore.later(u, hit, (x, nn) -> blow(x, s, K, targets, fly, time));
        return total;
    }

    /** 얼음 조각 자리: 화구 · 담장 · 구조물 · 수르트 · 불씨 받을 사람에게서 떨어진 곳 */
    static Vec3 shardSpot(Bosses.Unit u, BossMore.State s, Kindle K, List<ServerPlayer> targets) {
        Obj d = s.d("kindle");
        Vec3 c = u.enc.center;
        double R = arenaR(u);
        double pit = ArenaThemes.muspelSize(u.enc.key).pit();
        BossSurtr.M m = BossSurtr.mem(u);
        Vec3 bp = BossSurtr.bfloor(u);
        double far = d.num("far");
        for (int tries = 0; tries < 80; tries++) {
            double relax = tries < 50 ? 1 : 0.5;
            double a = random() * TAU;
            double r = pit + 5 + random() * Math.max(1, R - 6 - (pit + 5));
            Vec3 at = new Vec3(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r);
            if (hdist(at, bp) < 12 * relax) continue;
            boolean ok = true;
            for (ServerPlayer p : targets) if (hdist(at, p.position()) < far * relax) ok = false;
            for (Shard S : K.shards) if (S.at != null && hdist(at, S.at) < 10 * relax) ok = false;
            if (m != null) {
                for (BossSurtr.Struct st : m.chains) if (hdist(at, st.at) < st.half + 3) ok = false;
                for (BossSurtr.Struct st : m.crystals) if (hdist(at, st.at) < st.half + 3) ok = false;
            }
            if (ok) return at;
        }
        return null;
    }

    /** 얼음 조각이 솟음: 가운데 큰 결정 · 둘레 작은 결정 셋 · 눈보라 */
    static void raise(Bosses.Unit u, Kindle K, Shard S, Vec3 at) {
        S.at = at;
        S.melted = false;
        S.backAt = 0;
        S.clear();
        double y0 = random() * TAU;
        Quaternionf q0 = new Quaternionf().rotateY((float) y0).rotateX(0.06F);
        Vfx.Prop core = K.fx.prop("minecraft:blue_ice", up(at, 1.45), x -> {
            x.to(up(at, 1.45), q0, -1, 0);
            x.stretch(0.05, 0.05, 0.05, 0);
        });
        core.stretch(0.9, 2.9, 0.9, 12);
        S.props.add(core);
        for (int i = 0; i < 3; i++) {
            double a = y0 + i * TAU / 3 + 0.4;
            Vec3 p = add(at, dirOf(a), 0.85);
            Quaternionf q = new Quaternionf().rotateY((float) -a).rotateZ((float) (0.42 + random() * 0.2));
            Vfx.Prop side = K.fx.prop(i == 1 ? "minecraft:blue_ice" : "minecraft:packed_ice", up(p, 0.75), x -> {
                x.to(up(p, 0.75), q, -1, 0);
                x.stretch(0.05, 0.05, 0.05, 0);
            });
            side.stretch(0.55, 1.6, 0.55, 14);
            S.props.add(side);
        }
        u.dim.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 1.2, at.z, 30, 0.8, 1.0, 0.8, 0.06);
        SkillFx.fx(u.dim, "rpg:shock_ring", up(at, 0.1), Opt.of("dir", Vec3.ZERO, "size", 3.0, "life", 0.5, "color", ICE, "alpha", 0.9));
        play(u.dim, snd(u, "ice"), at, 0.7, 1.4);
    }

    /** 불어 날림: 입에서 불씨가 사람들 머리 위로 날아감 (fly 틱) */
    static void blow(Bosses.Unit u, BossMore.State s, Kindle K, List<ServerPlayer> targets, int fly, int time) {
        ServerLevel dim = u.dim;
        Vec3 mouth = BossSurtr.headAt(u);
        dim.sendParticles(ParticleTypes.FLAME, mouth.x, mouth.y, mouth.z, 40, 1.4, 1.0, 1.4, 0.12);
        SkillFx.fx(dim, "rpg:ember", mouth, Opt.of("size", 3.0, "life", 0.9, "speed", 4.0, "color", EMBER, "alpha", 0.95));
        sound(u, snd(u, "fire"), mouth, 0.6, 1.6);
        play(dim, "entity.blaze.shoot", mouth, 0.8, 1.4);
        for (ServerPlayer p : targets) {
            Vfx.Sprite orb = K.fx.sprite("bm_ember", mouth).size(2.4).play(K.fx.age(), 0, 4, 3, true);
            int steps = Math.max(1, fly / 2);
            for (int i = 1; i <= steps; i++) {
                double t = i / (double) steps;
                int ii = i;
                K.fx.on(K.fx.age() + (i - 1) * 2, () -> {
                    Vec3 head = new Vec3(p.getX(), p.getY() + 2.35, p.getZ());
                    Vec3 mid = mouth.add(head).scale(0.5).add(0, 8, 0);
                    double tt = t;
                    Vec3 at = mouth.scale((1 - tt) * (1 - tt)).add(mid.scale(2 * tt * (1 - tt))).add(head.scale(tt * tt));
                    orb.to(at, 2.4 - 1.4 * tt, 2);
                    if (ii % 2 == 0) dim.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 3, 0.2, 0.2, 0.2, 0.01);
                });
            }
            BossMore.later(u, fly, (x, nn) -> {
                orb.remove();
                K.flying--;
                if (p.isRemoved() || !p.isAlive()) return;
                land(x, s, K, p, Tasks.now() + time);
            });
        }
    }

    /** 불씨가 머리 위에 내려앉음 */
    static void land(Bosses.Unit u, BossMore.State s, Kindle K, ServerPlayer p, long until) {
        Ember E = new Ember(p, until);
        Vec3 head = new Vec3(p.getX(), p.getY() + 2.35, p.getZ());
        E.mark = K.fx.sprite("bm_ember", head).size(0.95).play(K.fx.age(), 0, 4, 3, true);
        K.embers.add(E);
        u.dim.sendParticles(ParticleTypes.LAVA, p.getX(), p.getY() + 1.6, p.getZ(), 8, 0.3, 0.3, 0.3, 0.1);
        play(u.dim, "item.firecharge.use", p.position(), 1.0, 0.9);
        // 영상: 첫 단계에선 가까운 얼음 조각으로 걸어가 끔 (2단계는 그대로 — 터지는 모습)
        if (s.filmHome != null && !s.phase2) {
            Shard best = null;
            for (Shard S : K.shards) if (!S.melted && S.at != null && (best == null || hdist(S.at, p.position()) < hdist(best.at, p.position()))) best = S;
            if (best != null) {
                Vec3 to = add(best.at, BossMore.dirTo(best.at, p.position()), 1.2);
                BossMore.later(u, 20, (x, nn) -> MoreKraken.glide(x, s, p, to, 70));
            }
        }
    }

    static void dropMark(Ember E) {
        if (E.mark != null) E.mark.remove();
        E.mark = null;
    }

    static boolean carrying(Kindle K, ServerPlayer q) {
        for (Ember E : K.embers) if (!E.done && E.p == q) return true;
        return false;
    }

    static void kindleTick(Bosses.Enc enc, BossMore.State s, Kindle K, long now) {
        Obj d = s.d("kindle");
        Bosses.Unit u = enc;
        ServerLevel dim = enc.dim;
        List<ServerPlayer> fs = fighters(enc);
        double touch = d.num("touch");
        double douse = d.num("douse");
        double boom = d.num("boom");
        int time = (int) d.num(s.phase2 ? "time2" : "time");
        for (Ember E : K.embers) {
            if (E.done) continue;
            ServerPlayer p = E.p;
            if (p == null || p.isRemoved() || !p.isAlive() || !fs.contains(p)) {
                // 지닌 사람이 쓰러지거나 떠남 — 불씨가 꺼짐
                E.done = true;
                dropMark(E);
                continue;
            }
            long left = E.until - now;
            double heat = 1 - Math.max(0, Math.min(1, left / (double) time));
            Vec3 head = new Vec3(p.getX(), p.getY() + 2.35, p.getZ());
            if (E.mark != null && now >= E.hopUntil) E.mark.to(head, 0.95 + 0.35 * heat + (now % 10 < 5 ? 0.06 * heat : 0), 1);
            if (now % 3 == 0) dim.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 2.1, p.getZ(), 1 + (int) (heat * 3), 0.15, 0.12, 0.15, 0.01);
            if (now % 10 == 0) BossKit.disc(dim, p.position(), boom, 11, heat > 0.7 ? DANGER : FIRE, Opt.of("fill", false, "alpha", 0.55 + 0.35 * heat));
            int sec = (int) Math.ceil(left / 20.0);
            if (sec <= 5 && sec >= 1 && sec != E.shown) {
                E.shown = sec;
                BossMore.count(u, p, sec, sec <= 2 ? "§c" : "§6");
                play(dim, "block.note_block.hat", p.position(), 1.0 + (5 - sec) * 0.12, 0.8);
            }
            // 얼음 조각에 닿음 → 꺼짐
            Shard hitShard = null;
            for (Shard S : K.shards) if (!S.melted && S.at != null && hdist(p.position(), S.at) <= douse && Math.abs(p.getY() - S.at.y) < 3) hitShard = S;
            if (hitShard != null) {
                douse(u, s, K, E, hitShard, now);
                continue;
            }
            // 다른 사람에게 닿음 → 옮겨붙음
            for (ServerPlayer q : fs) {
                if (q == p || carrying(K, q) || !BossSurtr.onFloor(u, q)) continue;
                if (E.from != null && q.getUUID().equals(E.from) && now < E.noBack) continue;
                if (hdist(p.position(), q.position()) > touch || Math.abs(p.getY() - q.getY()) > 2) continue;
                pass(u, s, K, E, q, now);
                break;
            }
            if (E.p != p) continue;
            if (now >= E.until) burst(u, s, K, E);
        }
        // 녹은 조각이 다시 솟음 (불씨가 남아 있을 때만)
        boolean live = K.flying > 0;
        for (Ember E : K.embers) if (!E.done) live = true;
        for (Shard S : K.shards) {
            if (!S.melted || S.backAt <= 0 || now < S.backAt) continue;
            S.backAt = 0;
            if (!live) continue;
            List<ServerPlayer> carriers = new ArrayList<>();
            for (Ember E : K.embers) if (!E.done) carriers.add(E.p);
            Vec3 at = shardSpot(u, s, K, carriers);
            if (at != null) raise(u, K, S, at);
        }
        // 얼음 조각 빛 (찾기 쉽게): 바닥 테 · 하늘로 옅은 빛줄
        if (now % 20 == 0) {
            for (Shard S : K.shards) {
                if (S.melted || S.at == null) continue;
                BossKit.disc(dim, S.at, douse, 21, ICE, Opt.of("fill", false, "alpha", 0.8));
                SkillFx.beam(dim, up(S.at, 2.8), up(S.at, 14), ICE, Opt.of("half", 0.12, "thick", 0.08, "life", 1.05, "alpha", 0.55));
                dim.sendParticles(ParticleTypes.SNOWFLAKE, S.at.x, S.at.y + 1.6, S.at.z, 6, 0.6, 0.8, 0.6, 0.02);
            }
        }
        if (!live && K.flying <= 0 && (now >= K.endAt || allDone(K))) {
            for (Shard S : K.shards) if (!S.melted) melt(u, S, false);
            s.data = null;
        }
    }

    static boolean allDone(Kindle K) {
        if (K.embers.isEmpty()) return false;
        for (Ember E : K.embers) if (!E.done) return false;
        return true;
    }

    /** 꺼짐: 김 · 조각이 녹음 */
    static void douse(Bosses.Unit u, BossMore.State s, Kindle K, Ember E, Shard S, long now) {
        Obj d = s.d("kindle");
        ServerLevel dim = u.dim;
        E.done = true;
        K.doused++;
        ServerPlayer p = E.p;
        dim.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 2.0, p.getZ(), 24, 0.5, 0.6, 0.5, 0.06);
        dim.sendParticles(ParticleTypes.SNOWFLAKE, S.at.x, S.at.y + 1.4, S.at.z, 40, 1.0, 1.2, 1.0, 0.08);
        if (E.mark != null) E.mark.fade(K.fx.age(), 6);
        Vfx.Sprite mk = E.mark;
        BossMore.later(u, 7, (x, nn) -> {
            if (mk != null) mk.remove();
        });
        E.mark = null;
        play(dim, snd(u, "melt"), p.position(), 0.9, 1.2);
        play(dim, "block.fire.extinguish", p.position(), 1.0, 1.0);
        int back = (int) d.num(s.phase2 ? "respawn2" : "respawn");
        melt(u, S, true);
        S.backAt = back > 0 ? now + back : 0;
    }

    static void melt(Bosses.Unit u, Shard S, boolean loud) {
        S.melted = true;
        for (Vfx.Prop q : S.props) q.stretch(0.05, 0.05, 0.05, 10);
        List<Vfx.Prop> gone = new ArrayList<>(S.props);
        S.props.clear();
        BossMore.later(u, 11, (x, nn) -> {
            for (Vfx.Prop q : gone) q.remove();
        });
        if (loud && S.at != null) {
            play(u.dim, snd(u, "ice"), S.at, 0.8, 1.2);
            SkillFx.fx(u.dim, "rpg:shock_ring", up(S.at, 0.1), Opt.of("dir", Vec3.ZERO, "size", 3.4, "life", 0.45, "color", ICE, "alpha", 0.9));
        }
    }

    /** 옮겨붙음: 불씨가 q 머리 위로 튐 · 조금 더 뜨거워짐 */
    static void pass(Bosses.Unit u, BossMore.State s, Kindle K, Ember E, ServerPlayer q, long now) {
        Obj d = s.d("kindle");
        ServerPlayer p = E.p;
        E.from = p.getUUID();
        E.noBack = now + 60;
        E.p = q;
        E.until = Math.max(now + (long) d.num("minLeft"), E.until - (long) d.num("pass"));
        E.shown = -1;
        E.passes++;
        K.passes++;
        E.hopUntil = now + 4;
        if (E.mark != null) E.mark.to(new Vec3(q.getX(), q.getY() + 2.35, q.getZ()), 1.2, 4);
        u.dim.sendParticles(ParticleTypes.FLAME, (p.getX() + q.getX()) / 2, p.getY() + 2.4, (p.getZ() + q.getZ()) / 2, 14, 0.4, 0.3, 0.4, 0.04);
        play(u.dim, "item.firecharge.use", q.position(), 1.3, 0.8);
        play(u.dim, snd(u, "ignite"), q.position(), 1.2, 0.7);
    }

    /** 터짐: 지닌 사람 둘레 boom 칸 모두 */
    static void burst(Bosses.Unit u, BossMore.State s, Kindle K, Ember E) {
        Obj d = s.d("kindle");
        ServerLevel dim = u.dim;
        E.done = true;
        K.booms++;
        Vec3 at = E.p.position();
        dropMark(E);
        double R = d.num("boom");
        BossSurtr.blast(dim, at, R, FIRE);
        BossSurtr.scorch(dim, at, R * 1.6);
        dim.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 1, at.z, 2, 0.6, 0.3, 0.6, 0);
        play(dim, snd(u, "erupt"), at, 0.9, 1.4);
        for (ServerPlayer p : fighters(u.enc)) {
            if (hdist(p.position(), at) > R + 0.3 || Math.abs(p.getY() - at.y) > 3) continue;
            Vec3 out = BossMore.dirTo(at, p.position());
            if (BossMore.hit(u, p, d.num("damage"), out.x * 0.9, out.z * 0.9, 0.4)) {
                BossSurtr.burn(p, d.num("burn"));
                K.boomHits++;
            }
        }
    }

    // ------------------------------------------------------------ 싸움터: 노을 · 불티 · 불의 거인들

    static final class Stage {
        Vfx.Fx fx;
        final List<Vfx.Sprite> giants = new ArrayList<>();
        boolean big;
        long nextMeteor;
        int meteors;
    }

    static void giants(Bosses.Enc enc, BossMore.State s, Stage g, int n, boolean near) {
        Obj d = s.d("stage");
        Vec3 c = enc.center;
        double R = arenaR(enc);
        for (int i = 0; i < n; i++) {
            double a = random() * TAU;
            double dist = R + d.num(near ? "giantFar2" : "giantFar") + random() * 10;
            double size = d.num(near ? "giantSize2" : "giantSize") * (0.85 + random() * 0.3);
            Vec3 at = new Vec3(c.x + Math.cos(a) * dist, c.y + size * 0.42, c.z + Math.sin(a) * dist);
            Vfx.Sprite sp = g.fx.sprite("bm_firegiant", at).size(size).color(GIANT).alpha(0.0).vertical().play(g.fx.age(), 0, 2, 12, true);
            int delay = (int) (random() * 50);
            g.fx.on(g.fx.age() + delay, () -> sp.alpha(0.42));
            g.giants.add(sp);
        }
    }

    static void stageTick(Bosses.Enc enc, BossMore.State s, Stage g, long now) {
        Obj d = s.d("stage");
        ServerLevel dim = enc.dim;
        Vec3 c = enc.center;
        if (now % 10 == 0) {
            long sky = (long) d.num(g.big ? "sky2" : "sky");
            for (ServerPlayer p : fighters(enc)) BossSky.show(p, sky);
        }
        // 떠오르는 불티 (싸우는 사람 둘레)
        if (now % (g.big ? 3 : 5) == 0) {
            for (ServerPlayer p : fighters(enc)) {
                double x = p.getX() + (random() - 0.5) * 16;
                double z = p.getZ() + (random() - 0.5) * 16;
                dim.sendParticles(ParticleTypes.SMALL_FLAME, x, c.y + 0.4 + random() * 2, z, 2, 0.6, 0.3, 0.6, 0.02);
                if (random() < 0.35) SkillFx.fx(dim, "rpg:ember", new Vec3(x, c.y + 0.3, z), Opt.of("size", 1.2, "life", 1.4, "speed", 1.6, "color", EMBER, "alpha", 0.85));
            }
        }
        // 거인이 가끔 숨 (짙어졌다 옅어짐)
        if (now % 40 == 0 && !g.giants.isEmpty()) {
            Vfx.Sprite sp = g.giants.get((int) (random() * g.giants.size()));
            sp.alpha(0.62);
            g.fx.on(g.fx.age() + 20, () -> sp.alpha(0.42));
        }
        // 2단계: 담장 밖에 떨어지는 메테오
        if (g.big && now >= g.nextMeteor) {
            List<Double> gap = d.numbersOrNull("meteor");
            g.nextMeteor = now + (long) (gap.get(0) + random() * (gap.get(1) - gap.get(0)));
            double R = arenaR(enc);
            double a = random() * TAU;
            double r = R + 8 + random() * 24;
            Vec3 hitAt = new Vec3(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r);
            Vec3 out = dirOf(a);
            Vec3 from = new Vec3(hitAt.x + out.x * 16, c.y + 48, hitAt.z + out.z * 16);
            Vec3 v = hitAt.subtract(from);
            double L = v.length();
            int t = 18;
            SkillFx.fx(dim, "rpg:meteor", from, Opt.of("dir", v.scale(1 / L), "speed", L / (t / 20.0), "size", 4.0, "life", t / 20.0, "color", new double[] {1, 1, 1}, "alpha",
                    1.0));
            g.meteors++;
            BossMore.later(enc, t, (x, nn) -> {
                BossSurtr.blast(dim, hitAt, 6, FIRE);
                play(dim, snd(enc, "erupt"), hitAt, 0.6, 0.5);
            });
        }
    }

    // ------------------------------------------------------------ 시험

    /** 세계를 가르는 칼: 칼질들 [시작 각, 도는 쪽, 휩쓰는 각, 들기 틱, 휩쓸기 시작 틱, 끝 틱] · 축 · 칼 길이 · 맞은 수 · 맞은 기록 [칼질, 휩쓸기 틱] */
    public static List<double[]> cuts(Bosses.Enc enc) {
        List<double[]> out = new ArrayList<>();
        if (enc.more != null && enc.more.data instanceof Cleave C) for (Cut K : C.cuts) out.add(new double[] {K.a0, K.dir, K.span, K.t0, K.sweepAt, K.endAt});
        return out;
    }

    public static Vec3 pivot(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Cleave C ? C.pivot : null;
    }

    public static double bladeLen(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Cleave C ? C.len : 0;
    }

    public static int cleaveHits(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Cleave C ? C.hits : 0;
    }

    public static List<int[]> cleaveLog(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Cleave C ? List.copyOf(C.hitLog) : List.of();
    }

    /** 불씨 돌리기: 불씨를 지닌 사람 · 그 불씨가 터지는 틱 · 얼음 조각 [x, z, 녹았으면 1] · 꺼진 수 · 옮겨붙은 수 · 터진 수 · 터짐에 맞은 수 */
    public static List<ServerPlayer> carriers(Bosses.Enc enc) {
        List<ServerPlayer> out = new ArrayList<>();
        if (enc.more != null && enc.more.data instanceof Kindle K) for (Ember E : K.embers) if (!E.done) out.add(E.p);
        return out;
    }

    public static long emberUntil(Bosses.Enc enc, ServerPlayer p) {
        if (enc.more != null && enc.more.data instanceof Kindle K) for (Ember E : K.embers) if (!E.done && E.p == p) return E.until;
        return -1;
    }

    public static List<double[]> shards(Bosses.Enc enc) {
        List<double[]> out = new ArrayList<>();
        if (enc.more != null && enc.more.data instanceof Kindle K) for (Shard S : K.shards) if (S.at != null) out.add(new double[] {S.at.x, S.at.z, S.melted ? 1 : 0});
        return out;
    }

    public static int[] kindleCounts(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Kindle K ? new int[] {K.doused, K.passes, K.booms, K.boomHits} : new int[] {0, 0, 0, 0};
    }

    public static int giants(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g ? g.giants.size() : 0;
    }

    public static boolean bigStage(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g && g.big;
    }

    public static int meteors(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g ? g.meteors : 0;
    }
}
