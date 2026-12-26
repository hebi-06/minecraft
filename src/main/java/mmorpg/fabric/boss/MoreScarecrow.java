package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.BossKit.disc;
import static mmorpg.fabric.boss.BossKit.fighters;
import static mmorpg.fabric.boss.BossKit.hdist;
import static mmorpg.fabric.boss.BossKit.play;
import static mmorpg.fabric.boss.BossKit.random;
import static mmorpg.fabric.boss.BossKit.snd;
import static mmorpg.fabric.boss.BossKit.sound;
import static mmorpg.fabric.boss.BossMore.TAU;
import static mmorpg.fabric.boss.BossMore.UP;
import static mmorpg.fabric.boss.BossMore.add;
import static mmorpg.fabric.boss.BossMore.angOf;
import static mmorpg.fabric.boss.BossMore.arenaR;
import static mmorpg.fabric.boss.BossMore.dirOf;
import static mmorpg.fabric.boss.BossMore.dirTo;
import static mmorpg.fabric.boss.BossMore.up;
import static mmorpg.fabric.boss.BossMore.wrapPi;
import static mmorpg.fabric.boss.Bosses.step;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Obj;
import mmorpg.fabric.Mmorpg;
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
 * 2026-12-26 허수아비 킹 덧붙임 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘" — {@link BossMore}, 수치는 BOSSES.scarecrow_king.more).
 * <ul>
 * <li>달밤의 대수확 (whirl — 필드를 덮는 큰 광역기): 가운데 제단으로 뛰어 낫을 몸 오른쪽으로 뻗고 돎 (새 동작 reap_low · reap_high) — 필드 끝까지 닿는 달빛 낫 (3D) 이 한
 * 바퀴씩 (바퀴마다 반대로). 낮은 낫 (주황 · 땅 위) 은 뛰어 피하고 높은 낫 (보랏빛 · 머리 높이) 은 웅크려 피함 (뛰면 맞음). 2페이즈는 둘이 맞은편에서 함께 도는 바퀴가 섞임</li>
 * <li>까마귀 배달 (post — 규칙 있는 기믹): 왕이 하늘로 팔을 뻗어 까마귀를 부름 (새 동작 call) → 모두의 머리 위에 까마귀 (토템 수까지) → 시간 안에 허수아비 토템 곁에 가면
 * 까마귀가 토템으로 옮겨 앉음 (토템 하나에 하나) · 앉은 토템은 잠시 뒤 불탐 (곁에서 비켜야 함). 못 넘기면 머리 위에서 터져 곁의 사람도 다침</li>
 * <li>싸움터 (stage): 노을 하늘 · 부른 사람 맞은편에 떠오른 큰 수확의 달과 둘레를 도는 까마귀 떼 · 기둥 위에 앉은 까마귀. 체력 절반 아래: 핏빛 달 · 밤 · 까마귀 떼가 늘고 불씨가 날림</li>
 * </ul>
 */
public final class MoreScarecrow implements BossMore.Add {
    static final double[] FIRE = {1.0, 0.48, 0.1};
    static final double[] EMBER = {1.0, 0.8, 0.32};
    static final double[] CROW = {0.6, 0.32, 0.98};
    static final double[] PALE = {0.95, 0.88, 1.0};
    static final double[] GOLD = {1.0, 0.82, 0.3};
    static final double[] RED = {1.0, 0.2, 0.1};
    static final double[] HARVEST = {1.0, 0.6, 0.22};
    static final double[] BLOOD = {0.92, 0.12, 0.07};
    /** 낫 높이 (발 높이 위): 낮은 낫 · 높은 낫 */
    static final double LOW_Y = 0.45;
    static final double HIGH_Y = 1.95;
    /** 달빛 낫 모델 길이 (sc_reaper — 날 끝 392 px ≈ 24.5칸) */
    static final double BLADE_LEN = 24.5;

    // ------------------------------------------------------------ 시험

    /** 진행 중인 기믹 (whirl · post · 없으면 null) */
    public static String running(Bosses.Enc enc) {
        Object d = enc.more == null ? null : enc.more.data;
        return d instanceof Whirl ? "whirl" : d instanceof Post ? "post" : null;
    }

    /** 까마귀를 받은 토템 수 */
    public static int delivered(Bosses.Enc enc) {
        if (enc.more == null || !(enc.more.data instanceof Post P)) return 0;
        int n = 0;
        for (boolean b : P.claimed) if (b) n++;
        return n;
    }

    /** 머리 위에 앉은 (아직 넘기지도 터지지도 않은) 까마귀 수 */
    public static int carried(Bosses.Enc enc) {
        if (enc.more == null || !(enc.more.data instanceof Post P)) return 0;
        int n = 0;
        for (Crow c : P.crows) if (c.landed && !c.done) n++;
        return n;
    }

    /** 싸움터의 달 (있으면 그 색 — 없으면 null) */
    public static double[] moon(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g && g.moon != null ? g.color.clone() : null;
    }

    @Override
    public String key() {
        return BossScarecrow.KEY;
    }

    @Override
    public List<String> ids() {
        return List.of("whirl", "post");
    }

    @Override
    public boolean forced() {
        return BossScarecrow.forceNext != null;
    }

    @Override
    public boolean free(Bosses.Unit u, BossMore.State s) {
        BossScarecrow.M m = BossScarecrow.mem(u);
        return m != null && m.cage == null && m.decoys == null && m.soldiers.isEmpty() && !m.staggering && s.data == null;
    }

    @Override
    public int start(Bosses.Unit u, String id, BossMore.State s, long now, List<ServerPlayer> list) {
        return switch (id) {
            case "whirl" -> whirl(u, s, now);
            case "post" -> post(u, s, now, list);
            default -> 0;
        };
    }

    @Override
    public void tick(Bosses.Enc enc, BossMore.State s, long now) {
        if (s.data instanceof Whirl w) whirlTick(enc, s, w, now);
        else if (s.data instanceof Post p) postTick(enc, s, p, now);
        if (s.stage instanceof Stage g) stageTick(enc, s, g, now);
    }

    @Override
    public void end(Bosses.Enc enc, BossMore.State s) {
        if (s.data instanceof Whirl w) whirlStop(enc, w);
        s.data = null;
    }

    // ------------------------------------------------------------ 달밤의 대수확

    /** 도는 달빛 낫 하나: 높은 낫인지 · 각도 (바퀴 각에 더함) · 3D 모양 */
    static final class Blade {
        final boolean high;
        final double off;
        Vfx.Group g;

        Blade(boolean high, double off) {
            this.high = high;
            this.off = off;
        }
    }

    static final class Whirl {
        final Vfx.Fx fx;
        final Vec3 c;
        final double R;
        final List<String> passes;
        final int[] periods;
        final int lead;
        final int gap;
        final long t0;
        final List<Blade> blades = new ArrayList<>();
        /** 몸가짐 기록 (틱마다 한 칸 밀림 — 1 = 그 틱에 떴음 · 웅크림) */
        final Map<UUID, Integer> air = new HashMap<>();
        final Map<UUID, Integer> crouch = new HashMap<>();
        final Set<String> hit = new HashSet<>();
        int pass = -1;
        long sweepFrom;
        long sweepTo;
        int dir = 1;
        double ang;
        boolean noAi;

        Whirl(Vfx.Fx fx, Vec3 c, double R, List<String> passes, int[] periods, int lead, int gap, long t0) {
            this.fx = fx;
            this.c = c;
            this.R = R;
            this.passes = passes;
            this.periods = periods;
            this.lead = lead;
            this.gap = gap;
            this.t0 = t0;
        }
    }

    int whirl(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        if (enc.boss == null) return 0;
        Obj d = s.d("whirl");
        double R = arenaR(u);
        Vec3 c = enc.center;
        List<String> passes = s.phase2 ? List.of("low", "high", "both", "low") : List.of("low", "high", "low");
        List<Double> ps = d.numbersOrNull(s.phase2 ? "periods2" : "periods");
        int[] per = new int[passes.size()];
        for (int i = 0; i < per.length; i++) per[i] = (int) Math.round(ps.get(Math.min(i, ps.size() - 1)) * Math.max(0.6, Math.min(1, u.cdMult + 0.6)));
        int jump = (int) d.num("jump");
        int wu = (int) d.num("windup");
        int lead = (int) d.num("lead");
        int gap = (int) d.num("gap");
        int total = jump + wu;
        for (int p : per) total += lead + p + gap;
        total += 16;
        Vfx.Fx fx = BossMore.fx(s, c, total + 40);
        Whirl W = new Whirl(fx, c, R, passes, per, lead, gap, now + jump + wu);
        // 사람들 쪽에서 60° 앞 (첫 바퀴가 다가오는 것이 보이게 — 첫 바퀴는 + 쪽으로 돎)
        W.ang = angOf(BossMore.awayFromParty(u)) + Math.PI - Math.PI / 3;
        s.data = W;
        BossScarecrow.M m = BossScarecrow.mem(u);
        if (m != null && m.reapAt != null) m.reapAt = Math.max(m.reapAt, now + total + 60);
        Bosses.Api api = enc.api;
        api.hold(enc, true);
        BossMore.explain(u, "whirl", "§6[보스] 달밤의 대수확: §f필드를 도는 달빛 낫 — §6낮은 주황 낫§f은 뛰어 넘고 §5높은 보랏빛 낫§f은 웅크려 피하세요 (높은 낫에 뛰면 맞음)");
        List<Bosses.Step> steps = new ArrayList<>();
        steps.add(step(0, (x, n) -> {
            BossKit.teleport(x.enc.boss, new Vec3(c.x, c.y + 1, c.z), add(c, dirOf(W.ang + Math.PI / 2), 3));
            x.api.anim(x, "roar");
            sound(x, snd(x, "roar"), c, 0.7, 1.4);
            play(x.dim, "mob.evocation_illager.prepare_attack", c, 0.7, 1.2);
            if (x.enc.more != null && x.enc.more.stage instanceof Stage g) g.flare = n + 30;
            x.dim.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 1.5, c.z, 30, 1.2, 1.0, 1.2, 0.02);
        }));
        steps.add(step(jump, (x, n) -> {
            x.api.anim(x, passes.get(0).equals("high") ? "reap_high" : "reap_low");
            x.enc.boss.setNoAi(true);
            W.noAi = true;
            // 필드 둘레 고리가 달빛으로 빛남
            disc(x.dim, c, R, wu, HARVEST, Opt.of("fill", false, "alpha", 0.7));
            play(x.dim, "entity.player.attack.sweep", c, 0.5, 1.4);
        }));
        long at = jump + wu;
        for (int i = 0; i < passes.size(); i++) {
            int ii = i;
            String kind = passes.get(i);
            int p = per[i];
            steps.add(step(at, (x, n) -> passLead(x, W, ii, kind, n)));
            steps.add(step(at + lead, (x, n) -> {
                W.sweepFrom = n;
                W.sweepTo = n + p;
                play(x.dim, "item.trident.riptide_1", c, kind.equals("high") ? 1.3 : 0.7, 1.4);
            }));
            steps.add(step(at + lead + p, (x, n) -> passEnd(x, W)));
            if (i + 1 < passes.size()) {
                String nextKind = passes.get(i + 1);
                steps.add(step(at + lead + p + gap / 2, (x, n) -> x.api.anim(x, nextKind.equals("high") ? "reap_high" : "reap_low")));
            }
            at += lead + p + gap;
        }
        steps.add(step(at, (x, n) -> {
            whirlStop(x.enc, W);
            x.api.anim(x, "roar");
            sound(x, snd(x, "roar"), c, 0.9, 1.2);
        }));
        steps.add(step(at + 14, (x, n) -> {
            x.api.hold(x, false);
            if (x.enc.more != null && x.enc.more.data == W) x.enc.more.data = null;
        }));
        api.cast(enc, "more_whirl", (int) at + 16, steps);
        return (int) at + 16;
    }

    /** 바퀴 i 의 낫이 시작 각에 솟아 빛남 (lead 틱) */
    static void passLead(Bosses.Unit u, Whirl W, int i, String kind, long now) {
        for (Blade b : W.blades) if (b.g != null) b.g.remove();
        W.blades.clear();
        W.pass = i;
        W.dir = i % 2 == 0 ? 1 : -1;
        W.hit.clear();
        W.sweepFrom = Long.MAX_VALUE;
        W.sweepTo = Long.MAX_VALUE;
        if (kind.equals("both")) {
            W.blades.add(new Blade(false, 0));
            W.blades.add(new Blade(true, Math.PI));
        } else W.blades.add(new Blade(kind.equals("high"), 0));
        double scale = (W.R + 0.6) / BLADE_LEN;
        for (Blade b : W.blades) {
            Vec3 at = up(W.c, b.high ? HIGH_Y : LOW_Y);
            b.g = RuneProps.shape(W.fx, "sc_reaper", at, rot(W.ang + b.off, W.dir), scale * 0.15, b.high ? CROW : FIRE, b.high ? PALE : EMBER);
            b.g.size(scale, Math.max(1, W.lead - 4));
            // 시작 자리 줄 (예고 — 바닥) · 바깥 끝 불빛
            Vec3 tip = add(W.c, dirOf(W.ang + b.off), W.R);
            BossKit.lineMarks(u.dim, add(W.c, dirOf(W.ang + b.off), 2.0), tip, 1.4, W.lead + 4, b.high ? CROW : FIRE);
            u.dim.sendParticles(b.high ? ParticleTypes.WITCH : ParticleTypes.FLAME, tip.x, tip.y + (b.high ? HIGH_Y : LOW_Y), tip.z, 12, 0.4, 0.3, 0.4, 0.02);
        }
        play(u.dim, "block.bell.hit", W.c, kind.equals("high") ? 1.4 : 0.8, 1.2);
    }

    static void passEnd(Bosses.Unit u, Whirl W) {
        W.sweepFrom = Long.MAX_VALUE;
        W.sweepTo = Long.MAX_VALUE;
        for (Blade b : W.blades) if (b.g != null) b.g.size(0.02, Math.max(1, W.gap - 2));
    }

    /** 모델 +X = 각 a 쪽 · 도는 쪽 (dir) 이 모델 +Z (반대로 돌면 x 축으로 뒤집음 — 갈고리가 늘 앞) */
    static Quaternionf rot(double a, int dir) {
        Vec3 x = dirOf(a);
        Vec3 z = x.cross(UP).normalize();
        return dir > 0 ? Vfx.basis(x, UP, z) : Vfx.basis(x, UP.scale(-1), z.scale(-1));
    }

    static void whirlTick(Bosses.Enc enc, BossMore.State s, Whirl W, long now) {
        // 몸가짐 기록
        double floorY = W.c.y;
        List<ServerPlayer> ps = fighters(enc);
        for (ServerPlayer p : ps) {
            UUID id = p.getUUID();
            W.air.merge(id, BossMore.airborne(p, floorY) ? 1 : 0, (o, v) -> ((o << 1) | v) & 0xF);
            W.crouch.merge(id, p.isShiftKeyDown() ? 1 : 0, (o, v) -> ((o << 1) | v) & 0xF);
        }
        if (now < W.sweepFrom || now > W.sweepTo) return;
        Obj d = s.d("whirl");
        int period = W.periods[Math.max(0, W.pass)];
        double step = W.dir * TAU / period;
        double prev = W.ang;
        W.ang += step;
        double scale = (W.R + 0.6) / BLADE_LEN;
        for (Blade b : W.blades) {
            if (b.g == null) continue;
            b.g.to(up(W.c, b.high ? HIGH_Y : LOW_Y), rot(W.ang + b.off, W.dir), scale, 1);
        }
        // 왕이 낫 쪽 (몸 오른쪽) 을 따라 돎
        if (enc.boss != null && !enc.boss.isRemoved()) {
            Vec3 bd = dirOf(W.ang);
            float yaw = BossKit.yawOfAng(Math.atan2(-bd.x, bd.z));
            enc.boss.setYRot(yaw);
            enc.boss.setYHeadRot(yaw);
            enc.boss.setYBodyRot(yaw);
        }
        ServerLevel dim = enc.dim;
        double dmg = d.num("damage");
        for (int bi = 0; bi < W.blades.size(); bi++) {
            Blade b = W.blades.get(bi);
            double a0 = prev + b.off;
            // 날을 따라 불씨 · 보랏빛 (가로 휩쓸림)
            for (int k = 0; k < 5; k++) {
                double r = 2.5 + random() * (W.R - 2.0);
                double a = a0 + step * random();
                double y = floorY + (b.high ? HIGH_Y : LOW_Y);
                dim.sendParticles(b.high ? ParticleTypes.WITCH : ParticleTypes.FLAME, W.c.x + Math.cos(a) * r, y, W.c.z + Math.sin(a) * r, 1, 0.1, 0.08, 0.1, 0.01);
            }
            if (now % 3 == 0) {
                Vec3 tip = add(W.c, dirOf(a0 + step), W.R - 1);
                dim.sendParticles(ParticleTypes.SWEEP_ATTACK, tip.x, floorY + (b.high ? HIGH_Y : LOW_Y), tip.z, 1, 0, 0, 0, 0);
            }
            for (ServerPlayer p : ps) {
                double dx = p.getX() - W.c.x;
                double dz = p.getZ() - W.c.z;
                double r = Math.hypot(dx, dz);
                if (r > W.R + 1.5) continue;
                double rel = wrapPi((Math.atan2(dz, dx) - a0) * W.dir);
                // 영상: 낮은 낫이 닿기 조금 전에 찍는 사람이 뜀 (넘는 모습)
                if (s.filmHome != null && !b.high && p.onGround() && rel > Math.abs(step) * 2 && rel < Math.abs(step) * 4.5) mmorpg.fabric.skill.Kit.launch(p, 0, 0.46, 0);
                // 낫이 이번 틱에 그 사람의 각을 지났는지 (몸 가까이 1.6칸 안은 늘 — 가운데 왕 곁도 피할 곳이 아님)
                boolean crossed = r < 1.6 || (rel >= 0 && rel <= Math.abs(step) + 1e-9);
                if (!crossed) continue;
                String key = p.getUUID() + "/" + bi;
                if (W.hit.contains(key)) continue;
                int air = W.air.getOrDefault(p.getUUID(), 0);
                int cr = W.crouch.getOrDefault(p.getUUID(), 0);
                boolean safe = b.high ? (cr & 0b11) != 0 && (air & 0b1) == 0 : (air & 0b111) != 0;
                W.hit.add(key);
                if (safe) {
                    dim.sendParticles(ParticleTypes.ENCHANTED_HIT, p.getX(), p.getY() + 1, p.getZ(), 6, 0.3, 0.4, 0.3, 0.1);
                    continue;
                }
                Vec3 out = dirTo(W.c, p.position());
                Vec3 side = dirOf(Math.atan2(dz, dx) + W.dir * Math.PI / 2);
                double kk = d.num("knock");
                if (BossMore.hit(enc, p, dmg, side.x * kk + out.x * 0.2, side.z * kk + out.z * 0.2, b.high ? 0.1 : 0.35)) {
                    BossKit.addEffect(p, "slowness", (int) d.num("slow"), 1, true);
                    dim.sendParticles(b.high ? ParticleTypes.WITCH : ParticleTypes.LAVA, p.getX(), p.getY() + (b.high ? 1.6 : 0.4), p.getZ(), 10, 0.3, 0.2, 0.3,
                            0.02);
                    play(dim, "entity.player.attack.sweep", p.position(), 0.8, 1.0);
                }
            }
        }
    }

    static void whirlStop(Bosses.Enc enc, Whirl W) {
        for (Blade b : W.blades) if (b.g != null) b.g.remove();
        W.blades.clear();
        W.sweepFrom = Long.MAX_VALUE;
        W.sweepTo = Long.MAX_VALUE;
        if (W.noAi && enc.boss != null && !enc.boss.isRemoved()) enc.boss.setNoAi(false);
        W.noAi = false;
        W.fx.end();
    }

    // ------------------------------------------------------------ 까마귀 배달

    static final class Crow {
        final ServerPlayer p;
        Vfx.Sprite s;
        long deadline;
        int totem = -1;
        boolean done;
        boolean landed;
        int shown = -1;

        Crow(ServerPlayer p) {
            this.p = p;
        }
    }

    static final class Post {
        final Vfx.Fx fx;
        final List<Vec3> totems;
        final boolean[] claimed;
        final long[] burnAt;
        final long[] burnEnd;
        final Vfx.Sprite[] perch;
        final List<Crow> crows = new ArrayList<>();
        long end;
        /** 영상: 찍는 사람을 토템으로 옮길 틱 · 되돌릴 틱 */
        long filmTo;
        long filmBack;

        Post(Vfx.Fx fx, List<Vec3> totems) {
            this.fx = fx;
            this.totems = totems;
            int n = totems.size();
            claimed = new boolean[n];
            burnAt = new long[n];
            burnEnd = new long[n];
            perch = new Vfx.Sprite[n];
        }
    }

    static Vec3 totemTop(Vec3 t) {
        return new Vec3(t.x, t.y + 3.4, t.z);
    }

    int post(Bosses.Unit u, BossMore.State s, long now, List<ServerPlayer> list) {
        Bosses.Enc enc = u.enc;
        List<Vec3> totems = enc.feat.totems();
        List<ServerPlayer> who = BossScarecrow.free(enc, fighters(enc));
        if (totems.isEmpty() || who.isEmpty()) return 0;
        Obj d = s.d("post");
        int call = (int) d.num("call");
        int time = (int) d.num(s.phase2 ? "time2" : "time");
        int fuse = (int) d.num("fuse");
        int burnTime = (int) d.num("burnTime");
        Vfx.Fx fx = BossMore.fx(s, enc.center, call + time + fuse + burnTime + 120);
        Post P = new Post(fx, totems);
        P.end = now + call + time + fuse + burnTime + 40;
        s.data = P;
        BossScarecrow.M m = BossScarecrow.mem(u);
        if (m != null && m.reapAt != null) m.reapAt = Math.max(m.reapAt, P.end + 100);
        List<ServerPlayer> pick = new ArrayList<>(who);
        java.util.Collections.shuffle(pick, new java.util.Random((long) (random() * 1e12)));
        for (int i = 0; i < Math.min(pick.size(), totems.size()); i++) P.crows.add(new Crow(pick.get(i)));
        enc.api.hold(enc, true);
        if (enc.boss != null) BossKit.teleport(enc.boss, enc.boss.position(), P.crows.get(0).p.position());
        enc.api.anim(enc, "call");
        sound(enc, snd(enc, "summon"), enc.center, 1.2, 1.2);
        play(enc.dim, "mob.parrot.idle", enc.center, 0.6, 1.6);
        BossMore.explain(u, "post", "§5[보스] 까마귀 배달: §f머리 위 까마귀를 §e허수아비 토템§f에 넘기세요 (토템 하나에 하나) — 넘긴 토템은 곧 불탑니다. 못 넘기면 머리 위에서 터짐");
        // 토템마다 빈 자리 표시 (금빛 기둥 빛)
        for (int i = 0; i < totems.size(); i++) {
            Vec3 t = totems.get(i);
            disc(enc.dim, t, d.num("reach"), call + 20, GOLD, Opt.of("fill", false, "alpha", 0.95));
            SkillFx.beam(enc.dim, up(t, 0.2), up(t, 7), GOLD, Opt.of("half", 0.25, "thick", 0.18, "life", (call + 20) / 20.0, "alpha", 0.8));
        }
        // 하늘에서 까마귀가 날아 내려와 머리에 앉음
        for (Crow cw : P.crows) {
            Vec3 from = add(up(enc.center, 18), dirOf(random() * TAU), 14);
            cw.s = fx.sprite("bm_crow", from).size(1.6).play(0, 0, 6, 2, true);
        }
        List<Bosses.Step> steps = new ArrayList<>();
        steps.add(step(call / 2, (x, n) -> {
            for (Crow cw : P.crows) if (cw.s != null && !cw.p.isRemoved()) cw.s.to(head(cw.p), 1.2, call / 2);
            play(x.dim, "mob.phantom.swoop", x.enc.center, 1.3, 1.2);
        }));
        steps.add(step(call, (x, n) -> {
            P.filmTo = n + 46;
            for (Crow cw : P.crows) {
                cw.deadline = n + time;
                if (cw.s != null) cw.s.remove();
                cw.s = cw.p.isRemoved() ? null : fx.sprite("bm_crowsit", head(cw.p)).size(1.1).frame(0);
                cw.landed = true;
                play(x.dim, "mob.parrot.idle", cw.p.position(), 0.7, 1.0);
            }
        }));
        steps.add(step(call + 6, (x, n) -> x.api.hold(x, false)));
        enc.api.cast(enc, "more_post", call + 8, steps);
        return call + time + fuse + burnTime;
    }

    static Vec3 head(ServerPlayer p) {
        return new Vec3(p.getX(), p.getY() + 2.45, p.getZ());
    }

    static void postTick(Bosses.Enc enc, BossMore.State s, Post P, long now) {
        Obj d = s.d("post");
        ServerLevel dim = enc.dim;
        double reach = d.num("reach");
        if (s.filmHome != null && P.filmTo > 0 && now == P.filmTo) filmWalk(enc, s, P);
        if (s.filmHome != null && P.filmBack > 0 && now == P.filmBack) {
            for (ServerPlayer p : fighters(enc)) p.teleportTo(p.level(), s.filmHome.x, s.filmHome.y, s.filmHome.z, java.util.Set.of(), s.filmYaw, 0F, true);
        }
        boolean active = false;
        for (Crow cw : P.crows) {
            if (cw.done || !cw.landed) {
                active |= !cw.done;
                continue;
            }
            active = true;
            if (cw.p.isRemoved() || !cw.p.isAlive() || !BossKit.okTarget(cw.p)) {
                cw.done = true;
                if (cw.s != null) cw.s.remove();
                continue;
            }
            if (cw.s != null) cw.s.to(head(cw.p), 1.1, 1);
            // 가까운 빈 토템에 닿으면 옮겨 앉음
            int best = -1;
            double bd = reach;
            for (int i = 0; i < P.totems.size(); i++) {
                if (P.claimed[i]) continue;
                double dd = hdist(cw.p.position(), P.totems.get(i));
                if (dd <= bd) {
                    bd = dd;
                    best = i;
                }
            }
            if (best >= 0) {
                deliver(enc, s, P, cw, best, now);
                continue;
            }
            long left = cw.deadline - now;
            if (now % 10 == 0) disc(dim, cw.p.position(), left < 60 ? d.num("blast") : 1.1, 11, left < 60 ? RED : CROW, Opt.of("fill", false, "alpha", 0.75));
            int sec = (int) Math.ceil(left / 20.0);
            if (sec <= 5 && sec >= 1 && sec != cw.shown) {
                cw.shown = sec;
                BossMore.count(enc, cw.p, sec, "§5");
                if (cw.s != null) cw.s.frame(sec % 2);
                play(dim, "mob.parrot.idle", cw.p.position(), 0.5 + sec * 0.05, 0.8);
            }
            if (left <= 0) blast(enc, s, cw, now);
        }
        // 불타는 토템
        for (int i = 0; i < P.totems.size(); i++) {
            if (!P.claimed[i] || P.burnAt[i] == 0) continue;
            active = true;
            Vec3 t = P.totems.get(i);
            if (now < P.burnAt[i]) {
                if (now % 4 == 0) dim.sendParticles(ParticleTypes.SMOKE, t.x, t.y + 3, t.z, 4, 0.3, 0.4, 0.3, 0.01);
                continue;
            }
            if (P.burnEnd[i] == 0) {
                P.burnEnd[i] = now + (long) d.num("burnTime");
                play(dim, "fire.ignite", t, 0.6, 1.6);
                play(dim, "mob.ghast.fireball", t, 0.7, 1.2);
                SkillFx.fx(dim, "rpg:shock_ring", up(t, 0.1), Opt.of("dir", Vec3.ZERO, "size", d.num("burn"), "life", 0.6, "color", FIRE, "alpha", 0.9));
                if (P.perch[i] != null) {
                    P.perch[i].remove();
                    P.perch[i] = null;
                }
            }
            if (now > P.burnEnd[i]) continue;
            double R = d.num("burn");
            if (now % 2 == 0) {
                for (int k = 0; k < 6; k++) {
                    double a = random() * TAU;
                    double r = random() * R;
                    dim.sendParticles(ParticleTypes.FLAME, t.x + Math.cos(a) * r, t.y + 0.2 + random() * 0.6, t.z + Math.sin(a) * r, 1, 0.05, 0.2, 0.05, 0.03);
                }
                dim.sendParticles(ParticleTypes.LAVA, t.x, t.y + 2.5, t.z, 1, 0.3, 0.6, 0.3, 0);
                dim.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, t.x, t.y + 4, t.z, 1, 0.3, 0.4, 0.3, 0.02);
            }
            if ((now - P.burnAt[i]) % 10 == 0) {
                disc(dim, t, R, 11, FIRE, Opt.of("fill", false, "alpha", 0.95));
                for (ServerPlayer p : fighters(enc)) {
                    if (hdist(p.position(), t) > R || Math.abs(p.getY() - t.y) > 3) continue;
                    if (BossKit.bossHit(enc, p, d.num("burnDamage"))) p.igniteForSeconds((float) d.num("fire"));
                }
            }
        }
        if (!active || now > P.end + 200) {
            for (Crow cw : P.crows) if (cw.s != null) cw.s.remove();
            for (Vfx.Sprite sp : P.perch) if (sp != null) sp.remove();
            P.fx.end();
            if (s.data == P) s.data = null;
        }
    }

    /** 영상: 까마귀를 받은 찍는 사람을 가장 가까운 토템 곁으로 (넘기는 모습) — 불이 붙고 조금 뒤 제자리로 */
    static void filmWalk(Bosses.Enc enc, BossMore.State s, Post P) {
        for (Crow cw : P.crows) {
            if (cw.done || !cw.landed || cw.p.isRemoved()) continue;
            int best = -1;
            double bd = Double.MAX_VALUE;
            for (int i = 0; i < P.totems.size(); i++) {
                if (P.claimed[i]) continue;
                double dd = hdist(cw.p.position(), P.totems.get(i));
                if (dd < bd) {
                    bd = dd;
                    best = i;
                }
            }
            if (best < 0) continue;
            Vec3 t = P.totems.get(best);
            Vec3 to = add(t, dirTo(t, enc.center), 2.0);
            cw.p.teleportTo(cw.p.level(), to.x, cw.p.getY(), to.z, java.util.Set.of(), cw.p.getYRot(), 0F, true);
            P.filmBack = mmorpg.fabric.Tasks.now() + 8 + (long) s.d("post").num("fuse") + 14;
            return;
        }
    }

    static void deliver(Bosses.Enc enc, BossMore.State s, Post P, Crow cw, int i, long now) {
        Obj d = s.d("post");
        P.claimed[i] = true;
        cw.totem = i;
        cw.done = true;
        Vec3 t = P.totems.get(i);
        if (cw.s != null) cw.s.remove();
        cw.s = null;
        Vfx.Sprite fly = P.fx.sprite("bm_crow", head(cw.p)).size(1.4).play(P.fx.age(), 0, 6, 2, true);
        fly.to(totemTop(t), 1.4, 8);
        P.fx.on(P.fx.age() + 8, () -> {
            fly.remove();
            P.perch[i] = P.fx.sprite("bm_crowsit", totemTop(t)).size(1.3).frame(1);
        });
        int fuse = (int) d.num("fuse");
        P.burnAt[i] = now + 8 + fuse;
        disc(enc.dim, t, d.num("burn"), 8 + fuse, FIRE);
        play(enc.dim, "mob.parrot.idle", t, 1.1, 1.2);
        enc.dim.sendParticles(ParticleTypes.HAPPY_VILLAGER, cw.p.getX(), cw.p.getY() + 2.2, cw.p.getZ(), 8, 0.3, 0.2, 0.3, 0.02);
    }

    static void blast(Bosses.Enc enc, BossMore.State s, Crow cw, long now) {
        Obj d = s.d("post");
        cw.done = true;
        Vec3 at = cw.p.position();
        if (cw.s != null) cw.s.remove();
        cw.s = null;
        ServerLevel dim = enc.dim;
        double R = d.num("blast");
        play(dim, "random.explode", at, 0.8, 1.4);
        play(dim, "mob.parrot.idle", at, 0.4, 1.4);
        dim.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 1.6, at.z, 2, 0.4, 0.3, 0.4, 0);
        dim.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1.6, at.z, 30, R * 0.4, 0.6, R * 0.4, 0.03);
        dim.sendParticles(ParticleTypes.WITCH, at.x, at.y + 1.6, at.z, 30, R * 0.4, 0.5, R * 0.4, 0.1);
        SkillFx.fx(dim, "rpg:shock_ring", up(at, 0.1), Opt.of("dir", Vec3.ZERO, "size", R, "life", 0.5, "color", CROW, "alpha", 0.95));
        for (ServerPlayer p : fighters(enc)) {
            if (hdist(p.position(), at) > R || Math.abs(p.getY() - at.y) > 3) continue;
            Vec3 o = dirTo(at, p.position());
            if (BossMore.hit(enc, p, d.num("blastDamage"), o.x * 0.6, o.z * 0.6, 0.3)) BossKit.addEffect(p, "blindness", (int) d.num("blind"), 0, true);
        }
    }

    // ------------------------------------------------------------ 싸움터

    static final class Stage {
        Vfx.Fx fx;
        Vfx.Sprite moon;
        Vec3 moonAt;
        double moonSize;
        final List<Vfx.Sprite> flock = new ArrayList<>();
        final List<double[]> orbit = new ArrayList<>();
        final List<Vfx.Sprite> perched = new ArrayList<>();
        double[] color = HARVEST.clone();
        long bloodFrom = -1;
        long flare = -1;
        Vec3 east;
        Vec3 side;
    }

    @Override
    public void stageStart(Bosses.Enc enc, BossMore.State s) {
        Obj d = s.cfg.objOrNull("stage");
        if (d == null) return;
        Stage G = new Stage();
        s.stage = G;
        Vec3 c = enc.center;
        // 부른 사람 맞은편 하늘 (처음 바라보는 쪽 — 왕 뒤로 떠오른 보름달)
        Vec3 toward = enc.starter != null && !enc.starter.isRemoved() ? dirTo(enc.starter.position(), c) : new Vec3(0, 0, -1);
        if (enc.starter != null && hdist(enc.starter.position(), c) < 2) toward = new Vec3(0, 0, -1);
        G.east = toward;
        G.side = new Vec3(-toward.z, 0, toward.x);
        G.moonAt = new Vec3(c.x + toward.x * d.num("moonDist"), c.y + d.num("moonHeight"), c.z + toward.z * d.num("moonDist"));
        G.moonSize = d.num("moonSize");
        G.fx = BossMore.fx(s, c, 20 * 60 * 30);
        G.moon = G.fx.sprite("bm_moon", G.moonAt).size(G.moonSize).color(HARVEST);
        addCrows(G, (int) d.num("crows"));
        // 기둥 위에 앉은 까마귀
        List<Vec3> posts = enc.feat.posts();
        int n = Math.min(posts.size(), (int) d.num("perched"));
        for (int i = 0; i < n; i++) {
            Vec3 p = posts.get(i * posts.size() / Math.max(1, n));
            Vfx.Sprite sp = G.fx.sprite("bm_crowsit", new Vec3(p.x, c.y + 4.55, p.z)).size(1.2).frame(0);
            G.perched.add(sp);
        }
    }

    static void addCrows(Stage G, int n) {
        while (G.flock.size() < n) {
            int k = G.flock.size();
            double ph = random() * TAU;
            double r = G.moonSize * (0.5 + random() * 0.45);
            double sp = (random() < 0.5 ? -1 : 1) * (0.022 + random() * 0.02);
            double tilt = (random() - 0.5) * 0.6;
            G.orbit.add(new double[] {ph, r, sp, tilt});
            G.flock.add(G.fx.sprite("bm_crow", G.moonAt).size(1.4 + random() * 0.8).play(G.fx.age() + k, 0, 6, 2, true));
        }
    }

    @Override
    public void stagePhase(Bosses.Enc enc, BossMore.State s) {
        if (!(s.stage instanceof Stage G)) return;
        Obj d = s.cfg.objOrNull("stage");
        G.bloodFrom = mmorpg.fabric.Tasks.now();
        addCrows(G, d == null ? 16 : (int) d.num("crows2"));
        play(enc.dim, "mob.wither.spawn", enc.center, 1.6, 0.5);
        play(enc.dim, "mob.parrot.idle", enc.center, 0.4, 1.6);
        Mmorpg.LOG.info("[boss-more] scarecrow blood moon");
    }

    static void stageTick(Bosses.Enc enc, BossMore.State s, Stage G, long now) {
        Obj d = s.cfg.objOrNull("stage");
        if (d == null) return;
        // 하늘 (싸움터 둘레 사람에게만)
        if (now % 10 == 0) {
            long sky = (long) d.num(s.phase2 ? "sky2" : "sky");
            for (ServerPlayer p : BossKit.audience(enc)) BossSky.show(p, sky);
        }
        // 달빛: 핏빛으로 바뀜 (60틱) · 대수확 때 번쩍
        if (G.bloodFrom >= 0) {
            double t = Math.min(1, (now - G.bloodFrom) / 60.0);
            G.color = Vfx.mix(HARVEST, BLOOD, t);
            if (now % 2 == 0 && t < 1.01) G.moon.color(G.color);
        }
        if (G.flare >= 0) {
            double k = Math.max(0, (G.flare - now) / 30.0);
            G.moon.size(G.moonSize * (1 + 0.12 * k));
            if (now >= G.flare) G.flare = -1;
        }
        // 까마귀 떼: 달 둘레를 돎 (2틱마다)
        if (now % 2 == 0) {
            Vec3 toArena = dirTo(G.moonAt, enc.center);
            Vec3 right = new Vec3(-toArena.z, 0, toArena.x);
            for (int i = 0; i < G.flock.size(); i++) {
                double[] o = G.orbit.get(i);
                o[0] += o[2] * 2;
                double x = Math.cos(o[0]) * o[1];
                double y = Math.sin(o[0]) * o[1] * 0.55 + o[3] * o[1];
                Vec3 at = new Vec3(G.moonAt.x + right.x * x + toArena.x * 3, G.moonAt.y + y, G.moonAt.z + right.z * x + toArena.z * 3);
                G.flock.get(i).to(at, 0, 2);
            }
        }
        // 앉은 까마귀가 가끔 깍
        if (now % 23 == 0 && !G.perched.isEmpty()) {
            Vfx.Sprite sp = G.perched.get((int) (random() * G.perched.size()));
            sp.frame(1);
            G.fx.on(G.fx.age() + 12, () -> sp.frame(0));
            if (random() < 0.4) play(enc.dim, "mob.parrot.idle", sp.pos(), 0.6, 0.6);
        }
        // 2페이즈: 필드 가장자리에서 불씨가 날림
        if (s.phase2 && now % 3 == 0) {
            double R = arenaR(enc);
            for (int k = 0; k < 3; k++) {
                double a = random() * TAU;
                double r = R * (0.6 + random() * 0.4);
                enc.dim.sendParticles(random() < 0.5 ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME, enc.center.x + Math.cos(a) * r, enc.center.y + 0.3,
                        enc.center.z + Math.sin(a) * r, 1, 0.2, 0.6, 0.2, 0.02);
                enc.dim.sendParticles(ParticleTypes.ASH, enc.center.x + Math.cos(a) * r * 0.7, enc.center.y + 4 + random() * 4, enc.center.z + Math.sin(a) * r * 0.7, 2,
                        2, 1, 2, 0.01);
            }
        }
    }
}
