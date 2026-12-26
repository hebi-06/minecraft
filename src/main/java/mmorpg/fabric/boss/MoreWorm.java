package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.BossKit.disc;
import static mmorpg.fabric.boss.BossKit.fighters;
import static mmorpg.fabric.boss.BossKit.hdist;
import static mmorpg.fabric.boss.BossKit.play;
import static mmorpg.fabric.boss.BossKit.random;
import static mmorpg.fabric.boss.BossKit.snd;
import static mmorpg.fabric.boss.BossKit.sound;
import static mmorpg.fabric.boss.BossMore.TAU;
import static mmorpg.fabric.boss.BossMore.add;
import static mmorpg.fabric.boss.BossMore.angOf;
import static mmorpg.fabric.boss.BossMore.arenaR;
import static mmorpg.fabric.boss.BossMore.dirOf;
import static mmorpg.fabric.boss.BossMore.dirTo;
import static mmorpg.fabric.boss.BossMore.rightOf;
import static mmorpg.fabric.boss.BossMore.up;
import static mmorpg.fabric.boss.Bosses.step;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Obj;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.mob.RpgEntities;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-26 거대 웜 덧붙임 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘" — {@link BossMore}, 수치는 BOSSES.great_worm.more).
 * <ul>
 * <li>지하 질주 (run — 필드를 덮는 큰 광역기): 웜이 땅속으로 → 땅속을 가로질러 달림 (곧은 길 segs 개 — 길마다 먼저 주황 줄로 예고 · 지나가는 자리의 땅이 솟구침:
 * 흙 · 바위 덩이가 튀어 오름) → 마지막 길은 사람들 가까운 굴로 → 굴에서 하늘 높이 솟구침 (새 동작 breach — 큰 원). 2페이즈: 길이 하나 더 · 지나간 줄이 한 번 더 터짐</li>
 * <li>소리 돌 (stones — 규칙 있는 기믹): 웜이 땅속에서 소리로 사냥 (한 사람씩 — 머리 위 소리 표식 · 세는 숫자). 필드의 소리 돌 곁에 1초 서 있으면 돌이 울려 웜을
 * 꾀어냄 → 웜이 돌로 솟구쳐 들이받고 어지러워함 (새 동작 daze — 공격 기회, 돌 둘레는 맞음). 못 울리면 표식이 붙은 사람 발밑에서 솟구침</li>
 * <li>싸움터 (stage): 흙먼지 노을 · 필드 밖 먼 땅에서 솟았다 들어가는 거대한 웜들 (웜 유충 소품을 크게). 체력 절반 아래: 더 어두운 하늘 · 웜이 잦아짐 · 바위가 떨어짐</li>
 * </ul>
 */
public final class MoreWorm implements BossMore.Add {
    static final double[] RUN = {1.0, 0.5, 0.12};
    static final double[] STONE = {0.3, 0.9, 1.0};
    static final double[] PREY = {1.0, 0.28, 0.18};
    static final String[] RUBBLE = {"rpg:vfx/boulder", "minecraft:coarse_dirt", "minecraft:cobbled_deepslate", "rpg:vfx/boulder", "minecraft:gravel"};

    @Override
    public String key() {
        return "great_worm";
    }

    @Override
    public List<String> ids() {
        return List.of("run", "stones");
    }

    @Override
    public boolean forced() {
        return BossWorm.forceNext != null;
    }

    @Override
    public boolean free(Bosses.Unit u, BossMore.State s) {
        BossWorm.M m = BossWorm.mem(u);
        long now = Tasks.now();
        return m != null && s.data == null && m.under == null && m.quake == null && m.devour == null && m.tremor == null && m.collapse == null && m.howl == null
                && now >= m.bigUntil && !u.immune;
    }

    @Override
    public int start(Bosses.Unit u, String id, BossMore.State s, long now, List<ServerPlayer> list) {
        return switch (id) {
            case "run" -> run(u, s, now);
            case "stones" -> stones(u, s, now);
            default -> 0;
        };
    }

    @Override
    public void stageStart(Bosses.Enc enc, BossMore.State s) {
        Stage g = new Stage();
        s.stage = g;
        g.fx = BossMore.fx(s, enc.center, 20 * 60 * 15);
        g.nextWorm = Tasks.now() + 80;
    }

    @Override
    public void stagePhase(Bosses.Enc enc, BossMore.State s) {
        if (s.stage instanceof Stage g) {
            g.big = true;
            g.nextWorm = Math.min(g.nextWorm, Tasks.now() + 20);
            sound(enc, snd(enc, "roar"), enc.center, 0.6, 1.4);
        }
    }

    @Override
    public void tick(Bosses.Enc enc, BossMore.State s, long now) {
        if (s.data instanceof Run r) runTick(enc, s, r, now);
        if (s.data instanceof Hunt h) huntTick(enc, s, h, now);
        if (s.stage instanceof Stage g) stageTick(enc, s, g, now);
    }

    @Override
    public void end(Bosses.Enc enc, BossMore.State s) {
        s.data = null;
    }

    /** 흙 · 바위 덩이 하나가 땅에서 튀어 오름 (life 틱 뒤 가라앉아 사라짐) */
    static void rubble(Vfx.Fx fx, Vec3 at, double size, int life, double hop) {
        String m = RUBBLE[(int) (random() * RUBBLE.length)];
        Quaternionf q0 = new Quaternionf().rotateY((float) (random() * TAU)).rotateX((float) ((random() - 0.5) * 0.8));
        Vfx.Prop p = fx.prop(m, up(at, -0.7), x -> x.to(up(at, -0.7), q0, size * 0.6, 0));
        Quaternionf q1 = new Quaternionf(q0).rotateX((float) ((random() - 0.5) * 1.6)).rotateZ((float) ((random() - 0.5) * 1.6));
        p.to(up(at, hop), q1, size, 3);
        fx.on(fx.age() + 3, () -> p.move(up(at, hop * 0.6), Math.max(2, life - 8)));
        fx.on(fx.age() + life - 5, () -> p.to(up(at, -0.9), null, size * 0.5, 5));
        fx.on(fx.age() + life, p::remove);
    }

    /** 영상: 찍는 사람을 ticks 틱 동안 to 로 걸려 옮김 */
    static void glide(Bosses.Unit u, BossMore.State s, ServerPlayer p, Vec3 to, int ticks) {
        MoreKraken.glide(u, s, p, to, ticks);
    }

    // ------------------------------------------------------------ 지하 질주

    /** 곧은 길 하나 (땅속의 머리가 a → b) */
    static final class Leg {
        final Vec3 a;
        final Vec3 b;
        final Vec3 dir;
        final double len;
        long start;
        long end;
        final Set<UUID> hit = new HashSet<>();
        final Set<UUID> after = new HashSet<>();

        Leg(Vec3 a, Vec3 b) {
            this.a = a;
            this.b = b;
            this.dir = dirTo(a, b);
            this.len = hdist(a, b);
        }
    }

    static final class Run {
        final Vfx.Fx fx;
        final List<Leg> legs = new ArrayList<>();
        Vec3 burst;
        int hole = -1;
        long burstAt;
        double burstR;

        Run(Vfx.Fx fx) {
            this.fx = fx;
        }
    }

    /** a 에서 dir 쪽으로 가는 반직선이 원 (가운데 c · 반지름 r) 을 나가는 자리 */
    static Vec3 exit(Vec3 c, double r, Vec3 a, Vec3 dir) {
        double ox = a.x - c.x;
        double oz = a.z - c.z;
        double b = ox * dir.x + oz * dir.z;
        double cc = ox * ox + oz * oz - r * r;
        double t = -b + Math.sqrt(Math.max(0, b * b - cc));
        return new Vec3(a.x + dir.x * t, c.y, a.z + dir.z * t);
    }

    int run(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        Obj d = s.d("run");
        Vec3 c = enc.center;
        double R = arenaR(u);
        BossWorm.M m = BossWorm.mem(u);
        List<ServerPlayer> ps = fighters(enc);
        List<Vec3> holes = BossWorm.holes(u);
        if (m == null || ps.isEmpty() || holes.isEmpty()) return 0;
        int segs = (int) d.num(s.phase2 ? "segs2" : "segs");
        double v = d.num(s.phase2 ? "speed2" : "speed");
        int windup = (int) d.num("windup");
        int sink = (int) d.num("sink");
        double edgeR = R - d.num("edge");
        Run W = new Run(BossMore.fx(s, c, 2400));
        // 길: 굴 → (사람을 지나) 가장자리 → … → 마지막은 사람들 가까운 굴
        Vec3 a = up(u.home != null ? u.home : c, 0);
        a = new Vec3(a.x, c.y, a.z);
        Vec3 cen = BossMore.centroid(ps, c);
        int best = 0;
        for (int i = 0; i < holes.size(); i++) if (hdist(holes.get(i), cen) < hdist(holes.get(best), cen)) best = i;
        W.hole = best;
        Vec3 last = BossWorm.floorAt(u, holes.get(best).x, holes.get(best).z);
        for (int i = 0; i < segs; i++) {
            Vec3 b;
            if (i == segs - 1) {
                b = last;
            } else {
                ServerPlayer t = ps.get((i + (int) (random() * ps.size())) % ps.size());
                Vec3 aim = new Vec3(t.getX() + (random() - 0.5) * 3, c.y, t.getZ() + (random() - 0.5) * 3);
                if (hdist(aim, a) < 4) aim = add(a, dirOf(random() * TAU), 10);
                b = exit(c, edgeR, a, dirTo(a, aim));
                if (hdist(a, b) < 8) b = exit(c, edgeR, a, dirTo(a, c));
            }
            W.legs.add(new Leg(a, b));
            a = b;
        }
        long t = now + sink;
        for (Leg L : W.legs) {
            L.start = t + windup;
            L.end = L.start + (long) Math.ceil(L.len / v);
            t = L.end;
        }
        W.burstR = d.num(s.phase2 ? "burst2" : "burst");
        W.burstAt = W.legs.get(W.legs.size() - 1).end + 8;
        W.burst = last;
        int total = (int) (W.burstAt - now) + 56;
        m.bigUntil = Math.max(m.bigUntil, now + total + 30);
        s.data = W;
        u.meleeAt = Math.max(u.meleeAt, now + total);
        u.farAt = Math.max(u.farAt, now + total);
        BossWorm.dive(u);
        u.api.cast(u, "more_run", total, step(6, (x, n) -> x.immune = true));
        sound(u, snd(u, "roar"), c, 0.6, 1.4);
        BossMore.explain(u, "run", "§6[보스] 지하 질주: §f거대 웜이 땅속을 가로질러 달립니다 — §6주황 줄§f 위에서 비키세요 (땅이 솟구침). 마지막에는 굴에서 하늘 높이 솟구칩니다"
                + (s.phase2 ? " §7(지나간 줄이 한 번 더 터짐)" : ""));
        for (Leg L : W.legs) {
            BossMore.later(u, (int) (L.start - windup - now), (x, n) -> legMarks(x, s, W, L, windup));
        }
        // 마지막 굴: 머리가 오는 동안 예고
        Leg lastLeg = W.legs.get(W.legs.size() - 1);
        BossMore.later(u, (int) (lastLeg.start - now), (x, n) -> {
            int life = (int) (W.burstAt - n);
            disc(x.dim, W.burst, W.burstR, life, BossWorm.ORANGE);
            BossWorm.crack(x.dim, W.burst, W.burstR * 0.9, life / 20.0 + 0.3);
            play(x.dim, "mob.warden.dig", W.burst, 0.6, 1.4);
        });
        BossMore.later(u, (int) (W.burstAt - now), (x, n) -> burst(x, s, W, d));
        BossMore.later(u, total, (x, n) -> {
            if (s.data == W) s.data = null;
        });
        return total;
    }

    static void legMarks(Bosses.Unit u, BossMore.State s, Run W, Leg L, int windup) {
        Obj d = s.d("run");
        BossKit.lineMarks(u.dim, L.a, L.b, d.num("width") * 2, windup + (int) (L.end - L.start), RUN);
        for (double t = 0; t <= L.len; t += 4) {
            Vec3 q = add(L.a, L.dir, t);
            u.dim.sendParticles(ParticleTypes.CLOUD, q.x, q.y + 0.2, q.z, 2, 0.6, 0.05, 0.6, 0.01);
        }
        play(u.dim, "mob.warden.dig", L.a, 0.6, 1.4);
        play(u.dim, "mob.ravager.step", L.a, 0.5, 1.0);
        if (s.filmHome != null) {
            // 영상: 찍는 사람이 줄 옆으로 비킴 (줄에서 가까우면)
            for (ServerPlayer p : fighters(u.enc)) {
                if (!BossKit.nearSegment(p.position(), L.a, L.b, d.num("width") + 2.5)) continue;
                Vec3 side = rightOf(L.dir);
                double sg = (p.getX() - L.a.x) * side.x + (p.getZ() - L.a.z) * side.z >= 0 ? 1 : -1;
                glide(u, s, p, add(p.position(), side, sg * (d.num("width") + 4.0)), Math.max(6, windup - 6));
            }
        }
    }

    static void runTick(Bosses.Enc enc, BossMore.State s, Run W, long now) {
        Obj d = s.d("run");
        ServerLevel dim = enc.dim;
        Bosses.Unit u = enc.units.isEmpty() ? enc : enc.units.get(0);
        double v = d.num(s.phase2 ? "speed2" : "speed");
        double w = d.num("width");
        for (Leg L : W.legs) {
            if (now >= L.start && now <= L.end) {
                double t0 = Math.min(L.len, v * (now - 1 - L.start));
                double t1 = Math.min(L.len, v * (now - L.start));
                Vec3 h0 = add(L.a, L.dir, Math.max(0, t0));
                Vec3 h = add(L.a, L.dir, t1);
                // 솟구치는 땅: 머리 자리에 흙 · 바위 덩이 · 먼지 · 금
                Vec3 side = rightOf(L.dir);
                for (int k = 0; k < 2; k++) {
                    double off = (k == 0 ? -1 : 1) * (0.5 + random() * 0.9);
                    rubble(W.fx, add(add(h, side, off), L.dir, (random() - 0.5) * v), 0.7 + random() * 0.6, 14 + (int) (random() * 6), 0.15 + random() * 0.5);
                }
                dim.sendParticles(ParticleTypes.CLOUD, h.x, h.y + 0.3, h.z, 4, 0.7, 0.2, 0.7, 0.03);
                dim.sendParticles(ParticleTypes.ASH, h.x, h.y + 0.5, h.z, 10, 1.0, 0.4, 1.0, 0.05);
                if ((now - L.start) % 3 == 0) BossWorm.dust(dim, h, 1.8, BossWorm.EARTH, 0.6);
                if ((now - L.start) % 5 == 0) BossWorm.crack(dim, h, 1.6, 1.2);
                if ((now - L.start) % 4 == 0) play(dim, "dig.stone", h, 0.5 + random() * 0.2, 1.2);
                if ((now - L.start) % 8 == 0) play(dim, "mob.warden.dig", h, 0.8, 0.8);
                for (ServerPlayer p : fighters(enc)) {
                    if (L.hit.contains(p.getUUID()) || Math.abs(p.getY() - h.y) > 3) continue;
                    if (!BossKit.nearSegment(p.position(), h0, h, w)) continue;
                    L.hit.add(p.getUUID());
                    double sg = (p.getX() - h.x) * side.x + (p.getZ() - h.z) * side.z >= 0 ? 1 : -1;
                    BossMore.hit(u, p, d.num("damage"), side.x * sg * 0.55, side.z * sg * 0.55, d.num("lift"));
                }
                // 2페이즈: 지나간 줄이 갈라짐 (곧 한 번 더 터짐)
                if (s.phase2 && (now - L.start) % 3 == 0) BossKit.lineMarks(dim, h0, h, w * 1.6, (int) d.num("after") + 2, BossWorm.CRACK);
            }
            // 2페이즈: 지나간 줄이 한 번 더 터짐
            if (s.phase2 && now == L.end + (long) d.num("after")) {
                for (double t = 1; t <= L.len; t += 2.4) {
                    Vec3 q = add(L.a, L.dir, t);
                    W.fx.prop("rpg:vfx/rock_spike", up(q, -1.2), x -> x.to(up(q, -1.2), new Quaternionf().rotateY((float) (random() * TAU)), 0.9, 0)).to(up(q, -0.2), null, 1.1,
                            3);
                    if (((int) t) % 3 == 0) dim.sendParticles(ParticleTypes.CLOUD, q.x, q.y + 0.4, q.z, 3, 0.5, 0.2, 0.5, 0.04);
                }
                play(dim, "entity.warden.attack_impact", L.a, 0.7, 1.2);
                play(dim, "random.explode", add(L.a, L.dir, L.len / 2), 0.9, 0.8);
                for (ServerPlayer p : fighters(enc)) {
                    if (L.after.contains(p.getUUID()) || !BossKit.nearSegment(p.position(), L.a, L.b, w * 0.8)) continue;
                    L.after.add(p.getUUID());
                    BossMore.hit(u, p, d.num("afterDamage"), 0, 0, 0.55);
                }
            }
        }
    }

    static void burst(Bosses.Unit u, BossMore.State s, Run W, Obj d) {
        ServerLevel dim = u.dim;
        BossWorm.M m = BossWorm.mem(u);
        Vec3 at = W.burst;
        ServerPlayer t = BossWorm.nearest(u, at);
        u.api.seat(u, at, t != null ? angOf(dirTo(at, t.position())) : null);
        if (m != null && W.hole >= 0) m.hole = W.hole;
        u.immune = false;
        u.api.anim(u, "breach", null, BossWorm.DIG, null);
        sound(u, "mob.warden.emerge", at, 0.8, 1.6);
        play(dim, "random.explode", at, 0.6, 1.4);
        BossMore.later(u, 6, (x, n) -> {
            double r = W.burstR;
            for (int i = 0; i < 3; i++) {
                SkillFx.fx(dim, "rpg:shock_ring", up(at, 0.1 + i * 0.4), Opt.of("dir", Vec3.ZERO, "size", r * (0.55 + i * 0.25), "life", 0.5 + i * 0.1, "color",
                        BossWorm.EARTH, "alpha", 0.9));
            }
            BossWorm.dust(dim, at, r * 0.8, BossWorm.EARTH, 1.0);
            for (int i = 0; i < 12; i++) {
                double a = i / 12.0 * TAU;
                Vec3 q = add(at, dirOf(a), r * (0.35 + random() * 0.55));
                rubble(W.fx, q, 0.9 + random() * 0.8, 22 + (int) (random() * 10), 0.6 + random() * 1.4);
                BossWorm.dust(dim, q, 1.4, BossWorm.EARTH, 0.7);
            }
            BossWorm.chips(dim, at, 14, 0.5, 10);
            play(dim, "mace.heavy_smash_ground", at, 0.6, 1.8);
            for (ServerPlayer p : fighters(x.enc)) {
                double rr = hdist(p.position(), at);
                if (rr > r + 0.3 || Math.abs(p.getY() - at.y) > 4) continue;
                Vec3 out = dirTo(at, p.position());
                BossMore.hit(x, p, d.num("burstDamage"), out.x * 0.7, out.z * 0.7, d.num("burstLift"));
            }
        });
    }

    // ------------------------------------------------------------ 소리 돌

    static final class Stone {
        final Vec3 at;
        final List<Vfx.Prop> parts = new ArrayList<>();
        int charge;
        boolean broken;

        Stone(Vec3 at) {
            this.at = at;
        }
    }

    static final class Hunt {
        final Vfx.Fx fx;
        final List<Stone> stones = new ArrayList<>();
        int round = -1;
        int rounds;
        ServerPlayer prey;
        Vfx.Sprite mark;
        long due;
        Stone lured;
        long lureAt;
        long nextRound;
        long dazeEnd;
        boolean finished;
        int lures;
        int preyHits;

        Hunt(Vfx.Fx fx) {
            this.fx = fx;
        }
    }

    int stones(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        Obj d = s.d("stones");
        Vec3 c = enc.center;
        double R = arenaR(u);
        BossWorm.M m = BossWorm.mem(u);
        if (m == null || fighters(enc).isEmpty()) return 0;
        int n = (int) d.num(s.phase2 ? "stones2" : "stones");
        int rounds = (int) d.num(s.phase2 ? "rounds2" : "rounds");
        int time = (int) d.num(s.phase2 ? "time2" : "time");
        int perRound = time + (int) d.num("lure") + (int) d.num("daze") + (int) d.num("gap") + 10;
        int total = (int) d.num("sink") + rounds * perRound + 60;
        Hunt H = new Hunt(BossMore.fx(s, c, total + 40));
        H.rounds = rounds;
        s.data = H;
        m.bigUntil = Math.max(m.bigUntil, now + total + 30);
        u.meleeAt = Math.max(u.meleeAt, now + total);
        u.farAt = Math.max(u.farAt, now + total);
        BossWorm.dive(u);
        u.api.cast(u, "more_stones", total, step(6, (x, k) -> x.immune = true));
        sound(u, snd(u, "roar"), c, 0.8, 1.2);
        BossMore.explain(u, "stones", "§b[보스] 소리 돌: §f웜이 땅속에서 소리로 한 사람씩 사냥합니다 (머리 위 소리 표식). §b소리 돌§f 곁에 1초 서 있으면 돌이 울려 웜을 꾀어내요 — "
                + "웜이 돌을 들이받고 어지러워합니다 (공격 기회 · 돌 곁에서는 비키기). 못 울리면 표식이 붙은 사람 발밑에서 솟구침");
        // 소리 돌: 둘레 ring × R 에 고르게 (굴 · 담장을 피해)
        double a0 = random() * TAU;
        double rr = R * d.num("ring");
        for (int i = 0; i < n; i++) {
            double a = a0 + i * TAU / n;
            Vec3 at = BossWorm.floorAt(u, c.x + Math.cos(a) * rr, c.z + Math.sin(a) * rr);
            Stone st = new Stone(at);
            H.stones.add(st);
            int ii = i;
            BossMore.later(u, 4 + i * 3, (x, k) -> raiseStone(x, H, st, ii));
        }
        H.nextRound = now + (long) d.num("sink") + 16;
        return total;
    }

    /** 소리 돌을 세움: 받침 (검은 돌 벽돌) · 몸 (깎은 심층암 — 길게) · 머리의 빛나는 바다 등불 (기울임) */
    static void raiseStone(Bosses.Unit u, Hunt H, Stone st, int i) {
        Vfx.Fx fx = H.fx;
        Vec3 at = st.at;
        float yaw = (float) (random() * TAU);
        Quaternionf q = new Quaternionf().rotateY(yaw);
        Vfx.Prop base = fx.prop("minecraft:polished_blackstone_bricks", up(at, -1.2), x -> x.to(up(at, -1.2), q, 1, 0));
        base.stretch(1.6, 0.5, 1.6, 0);
        base.move(up(at, 0.25), 8);
        Vfx.Prop body = fx.prop("minecraft:chiseled_deepslate", up(at, -2.5), x -> x.to(up(at, -2.5), q, 1, 0));
        body.stretch(0.95, 2.6, 0.75, 0);
        body.move(up(at, 1.8), 10);
        Quaternionf tilt = new Quaternionf(q).rotateX((float) Math.toRadians(35)).rotateZ((float) Math.toRadians(45));
        Vfx.Prop cap = fx.prop("minecraft:sea_lantern", up(at, -1.0), x -> x.to(up(at, -1.0), tilt, 0.7, 0).bright());
        cap.move(up(at, 3.65), 12);
        st.parts.add(base);
        st.parts.add(body);
        st.parts.add(cap);
        BossWorm.dust(u.dim, at, 1.8, BossWorm.EARTH, 0.7);
        BossWorm.chips(u.dim, at, 6, 0.3, 5);
        disc(u.dim, at, 1.9, 30, STONE, Opt.of("fill", false));
        play(u.dim, "dig.stone", at, 0.6, 1.2);
        if (i == 0) play(u.dim, "block.bell.resonate", u.enc.center, 0.6, 0.8);
    }

    static void huntTick(Bosses.Enc enc, BossMore.State s, Hunt H, long now) {
        if (H.finished) return;
        Obj d = s.d("stones");
        ServerLevel dim = enc.dim;
        Bosses.Unit u = enc.units.isEmpty() ? enc : enc.units.get(0);
        double pad = d.num("pad");
        int chargeMax = (int) d.num("charge");
        // 돌 그림 · 울리기 (사냥 중이고 꾀지 않았을 때)
        for (Stone st : H.stones) {
            if (st.broken || st.parts.isEmpty()) continue;
            boolean in = false;
            for (ServerPlayer p : fighters(enc)) if (hdist(p.position(), st.at) <= pad && Math.abs(p.getY() - st.at.y) < 2.5) in = true;
            boolean hunting = H.prey != null && H.lured == null;
            if (in && hunting) {
                st.charge++;
                if (st.charge % 5 == 0) {
                    double k = st.charge / (double) chargeMax;
                    SkillFx.fx(dim, "rpg:shock_ring", up(st.at, 0.12), Opt.of("dir", Vec3.ZERO, "size", pad * (0.4 + 0.6 * k), "life", 0.3, "color", STONE, "alpha", 0.9));
                    play(dim, "block.respawn_anchor.charge", st.at, 0.8 + k * 0.8, 0.7);
                }
                if (st.charge >= chargeMax) ring(enc, s, H, st, now);
            } else st.charge = Math.max(0, st.charge - 2);
            if (now % 20 == 0) disc(dim, st.at, pad, 22, STONE, Opt.of("fill", false, "alpha", 0.8));
            if (now % 10 == 0) dim.sendParticles(ParticleTypes.GLOW, st.at.x, st.at.y + 3.6, st.at.z, 2, 0.3, 0.3, 0.3, 0.01);
        }
        // 다음 사냥
        if (H.prey == null && H.lured == null && now >= H.nextRound && now >= H.dazeEnd) {
            H.round++;
            if (H.round >= H.rounds) {
                finish(u, s, H, now);
                return;
            }
            List<ServerPlayer> ps = fighters(enc);
            if (ps.isEmpty()) {
                finish(u, s, H, now);
                return;
            }
            H.prey = ps.get(H.round % ps.size());
            H.due = now + (long) d.num(s.phase2 ? "time2" : "time");
            if (H.mark != null) H.mark.remove();
            H.mark = H.fx.sprite("bm_noise", up(H.prey.position(), 2.7)).size(1.0).color(PREY).play(H.fx.age(), 0, 3, 5, true);
            play(dim, "mob.warden.listening_angry", H.prey.position(), 0.8, 1.2);
            play(dim, "mob.warden.heartbeat", H.prey.position(), 1.0, 1.0);
            // 영상: 찍는 사람이 가까운 돌로
            if (s.filmHome != null && H.round == 0) {
                Stone best = null;
                for (Stone st : H.stones) if (!st.broken && (best == null || hdist(H.prey.position(), st.at) < hdist(H.prey.position(), best.at))) best = st;
                if (best != null) glide(u, s, H.prey, add(best.at, dirTo(best.at, enc.center), 0.6), 24);
            }
        }
        // 사냥감: 소리 표식이 따라감 · 발밑 붉은 고리 · 세는 숫자
        if (H.prey != null && H.lured == null) {
            ServerPlayer p = H.prey;
            if (p.isRemoved() || !fighters(enc).contains(p)) {
                H.prey = null;
                if (H.mark != null) H.mark.remove();
                H.nextRound = now + 10;
            } else {
                if (H.mark != null) H.mark.to(up(p.position(), 2.7), 0, 2);
                if (now % 10 == 0) {
                    SkillFx.fx(dim, "rpg:shock_ring", up(p.position(), 0.1), Opt.of("dir", Vec3.ZERO, "size", d.num("prey"), "life", 0.45, "color", PREY, "alpha", 0.85));
                    dim.sendParticles(ParticleTypes.ASH, p.getX(), p.getY() + 0.1, p.getZ(), 6, 0.8, 0.05, 0.8, 0.02);
                }
                long left = H.due - now;
                if (left > 0 && left % 20 == 0 && left <= 100) BossMore.count(enc, p, (int) (left / 20), "§c");
                if (now >= H.due) preyStrike(u, s, H, d, now);
            }
        }
        // 꾀인 웜: 돌로 솟구침
        if (H.lured != null && now >= H.lureAt) stoneStrike(u, s, H, d, now);
        // 어지러움이 끝남 → 다시 땅속
        if (H.dazeEnd > 0 && now == H.dazeEnd) {
            BossWorm.dive(u);
            u.immune = true;
            H.nextRound = now + (long) d.num("gap");
        }
    }

    /** 돌이 울림: 웜이 그 돌로 (사냥감의 표식이 풀림) */
    static void ring(Bosses.Enc enc, BossMore.State s, Hunt H, Stone st, long now) {
        Obj d = s.d("stones");
        ServerLevel dim = enc.dim;
        H.lured = st;
        H.lures++;
        H.lureAt = now + (long) d.num("lure");
        st.charge = 0;
        if (H.mark != null) {
            H.mark.remove();
            H.mark = null;
        }
        H.prey = null;
        for (int i = 0; i < 4; i++) {
            SkillFx.fx(dim, "rpg:shock_ring", up(st.at, 0.5 + i * 0.9), Opt.of("dir", Vec3.ZERO, "size", 3 + i * 2.5, "life", 0.4 + i * 0.12, "color", STONE, "alpha", 0.9));
        }
        dim.sendParticles(ParticleTypes.GLOW, st.at.x, st.at.y + 3.6, st.at.z, 30, 0.6, 0.6, 0.6, 0.08);
        play(dim, "block.bell.hit", st.at, 0.6, 1.8);
        play(dim, "block.bell.resonate", st.at, 0.8, 1.4);
        int life = (int) d.num("lure");
        disc(dim, st.at, d.num("blast"), life, PREY);
        BossWorm.crack(dim, st.at, d.num("blast") * 0.9, life / 20.0 + 0.3);
        if (!st.parts.isEmpty()) st.parts.get(2).to(null, new Quaternionf().rotateY((float) (random() * TAU)).rotateX(0.6F), 0.85, 6);
        // 영상: 울린 사람이 돌에서 비킴
        if (s.filmHome != null) {
            for (ServerPlayer p : fighters(enc)) {
                if (hdist(p.position(), st.at) > d.num("blast") + 1) continue;
                glide(enc, s, p, add(st.at, dirTo(enc.center, st.at), d.num("blast") + 3.5), 10);
            }
        }
    }

    /** 꾀인 웜이 돌을 들이받음: 돌이 부서짐 · 둘레 피해 · 웜이 어지러워함 (무적이 풀림 — 공격 기회) */
    static void stoneStrike(Bosses.Unit u, BossMore.State s, Hunt H, Obj d, long now) {
        ServerLevel dim = u.dim;
        Stone st = H.lured;
        H.lured = null;
        st.broken = true;
        Vec3 at = st.at;
        u.api.seat(u, at, angOf(dirTo(at, u.enc.center)));
        u.immune = false;
        u.api.anim(u, "breach", null, BossWorm.DIG, null);
        sound(u, "mob.warden.emerge", at, 1.0, 1.4);
        int daze = (int) d.num("daze");
        H.dazeEnd = now + 40 + daze;
        u.meleeAt = Math.max(u.meleeAt, H.dazeEnd + 10);
        BossMore.later(u, 6, (x, n) -> {
            for (Vfx.Prop p : st.parts) {
                Vec3 to = add(p.pos(), dirOf(random() * TAU), 2 + random() * 3);
                p.to(up(to, 1.5 + random()), new Quaternionf().rotateXYZ((float) random() * 3, (float) random() * 3, (float) random() * 3), -1, 6);
                H.fx.on(H.fx.age() + 6, () -> p.to(up(to, -0.6), null, -1, 8));
                H.fx.on(H.fx.age() + 16, p::remove);
            }
            st.parts.clear();
            dim.sendParticles(ParticleTypes.GLOW, at.x, at.y + 2, at.z, 40, 1.2, 1.2, 1.2, 0.15);
            BossWorm.dust(dim, at, 3.0, BossWorm.EARTH, 0.9);
            BossWorm.chips(dim, at, 10, 0.45, 8);
            SkillFx.fx(dim, "rpg:shock_ring", up(at, 0.1), Opt.of("dir", Vec3.ZERO, "size", d.num("blast"), "life", 0.45, "color", STONE, "alpha", 0.9));
            play(dim, "random.anvil_land", at, 0.5, 1.2);
            play(dim, "break.amethyst_block", at, 0.6, 1.4);
            for (ServerPlayer p : fighters(x.enc)) {
                if (hdist(p.position(), at) > d.num("blast") + 0.3) continue;
                Vec3 out = dirTo(at, p.position());
                BossMore.hit(x, p, d.num("blastDamage"), out.x * 0.6, out.z * 0.6, 0.6);
            }
        });
        // 돌을 들이받은 뒤 어지러움 (머리를 늘어뜨리고 비틀)
        BossMore.later(u, 40, (x, n) -> {
            x.api.anim(x, "daze", null, BossWorm.DIG, "0");
            BossKit.hintTitle(x, "§b§l웜이 어지러워합니다!", "§f지금 공격하세요", fighters(x.enc));
            play(x.dim, "mob.warden.listening", at, 0.6, 1.2);
        });
        for (int t = 50; t < 40 + daze; t += 12) {
            BossMore.later(u, t, (x, n) -> x.dim.sendParticles(ParticleTypes.CRIT, at.x, at.y + 6.5, at.z, 6, 0.8, 0.2, 0.8, 0.02));
        }
    }

    /** 못 꾐: 사냥감 발밑에서 솟구침 */
    static void preyStrike(Bosses.Unit u, BossMore.State s, Hunt H, Obj d, long now) {
        ServerPlayer p = H.prey;
        H.prey = null;
        if (H.mark != null) {
            H.mark.remove();
            H.mark = null;
        }
        Vec3 at = BossWorm.floorAt(u, p.getX(), p.getZ());
        u.api.seat(u, at, angOf(dirTo(at, u.enc.center)));
        u.api.anim(u, "strike", null, BossWorm.DIG, "0");
        sound(u, "mob.warden.emerge", at, 1.2, 1.2);
        BossWorm.dust(u.dim, at, 2.6, BossWorm.EARTH, 0.9);
        BossWorm.chips(u.dim, at, 10, 0.45, 9);
        BossMore.later(u, 5, (x, n) -> {
            SkillFx.fx(x.dim, "rpg:shock_ring", up(at, 0.1), Opt.of("dir", Vec3.ZERO, "size", d.num("prey"), "life", 0.45, "color", PREY, "alpha", 0.9));
            play(x.dim, "mob.warden.attack", at, 0.8, 1.2);
            for (ServerPlayer q : fighters(x.enc)) {
                if (hdist(q.position(), at) > d.num("prey") + 0.3) continue;
                H.preyHits++;
                BossMore.hit(x, q, d.num("preyDamage"), 0, 0, d.num("preyLift"));
            }
        });
        H.nextRound = now + 30 + (long) d.num("gap");
    }

    /** 사냥이 끝남: 사람들 가까운 굴에서 솟음 */
    static void finish(Bosses.Unit u, BossMore.State s, Hunt H, long now) {
        H.finished = true;
        BossWorm.M m = BossWorm.mem(u);
        List<Vec3> holes = BossWorm.holes(u);
        Vec3 cen = BossMore.centroid(fighters(u.enc), u.enc.center);
        int best = 0;
        for (int i = 0; i < holes.size(); i++) if (hdist(holes.get(i), cen) < hdist(holes.get(best), cen)) best = i;
        Vec3 h = holes.isEmpty() ? u.enc.center : BossWorm.floorAt(u, holes.get(best).x, holes.get(best).z);
        if (m != null && !holes.isEmpty()) m.hole = best;
        BossWorm.riseMarks(u, h, 4.0, 24);
        BossMore.later(u, 24, (x, n) -> BossWorm.emerge(x, h, 4.0, s.d("stones").num("blastDamage")));
        for (Stone st : H.stones) {
            for (Vfx.Prop p : st.parts) {
                p.move(up(p.pos(), -3.5), 16);
                H.fx.on(H.fx.age() + 16, p::remove);
            }
            st.parts.clear();
        }
        // 틀을 줄임 (남은 사냥이 없어 기다리지 않게)
        u.api.cast(u, "more_stones", 40, step(39, (x, n) -> {}));
        s.busyUntil = Math.min(s.busyUntil, now + 40 + (long) s.cfg.numOr("gap", 60));
        BossMore.later(u, 40, (x, n) -> {
            if (s.data == H) s.data = null;
        });
    }

    // ------------------------------------------------------------ 싸움터: 먼 땅의 웜들 · 떨어지는 바위

    static final class Stage {
        Vfx.Fx fx;
        long nextWorm;
        boolean big;
        int worms;
    }

    static void stageTick(Bosses.Enc enc, BossMore.State s, Stage g, long now) {
        Obj d = s.d("stage");
        ServerLevel dim = enc.dim;
        Vec3 c = enc.center;
        double R = arenaR(enc);
        if (now % 10 == 0) {
            long sky = (long) d.num(g.big ? "sky2" : "sky");
            for (ServerPlayer p : fighters(enc)) BossSky.show(p, sky);
        }
        // 떠도는 흙먼지
        if (now % 4 == 0) {
            for (ServerPlayer p : fighters(enc)) dim.sendParticles(ParticleTypes.WHITE_ASH, p.getX(), p.getY() + 3, p.getZ(), g.big ? 10 : 5, 8, 3, 8, 0.01);
        }
        // 먼 땅에서 솟았다 들어가는 거대한 웜
        if (now >= g.nextWorm) {
            List<Double> ev = d.numbersOrNull(g.big ? "wormEvery2" : "wormEvery");
            double lo = ev != null && !ev.isEmpty() ? ev.get(0) : 300;
            double hi = ev != null && ev.size() > 1 ? ev.get(1) : lo;
            g.nextWorm = now + (long) (lo + random() * (hi - lo));
            List<Double> far = d.numbersOrNull("far");
            double f0 = far != null && !far.isEmpty() ? far.get(0) : 18;
            double f1 = far != null && far.size() > 1 ? far.get(1) : f0;
            List<Double> sc = d.numbersOrNull("wormScale");
            double s0 = sc != null && !sc.isEmpty() ? sc.get(0) : 4;
            double s1 = sc != null && sc.size() > 1 ? sc.get(1) : s0;
            int n = g.big ? 2 : 1;
            for (int i = 0; i < n; i++) {
                double a = random() * TAU;
                Vec3 at = new Vec3(c.x + Math.cos(a) * (R + f0 + random() * (f1 - f0)), c.y - 1.5, c.z + Math.sin(a) * (R + f0 + random() * (f1 - f0)));
                farWorm(enc, s, g, at, s0 + random() * (s1 - s0), i * 20);
            }
        }
        // 2페이즈: 담장 둘레에 바위가 떨어짐 (보이기만)
        if (g.big && now % (long) d.num("rocks2") == 0) {
            double a = random() * TAU;
            Vec3 q = new Vec3(c.x + Math.cos(a) * (R + 1 + random() * 6), c.y, c.z + Math.sin(a) * (R + 1 + random() * 6));
            Vfx.Prop p = g.fx.prop("rpg:vfx/boulder", up(q, 24), x -> x.to(up(q, 24), new Quaternionf().rotateY((float) (random() * TAU)), 1.6, 0));
            p.to(up(q, 0.3), new Quaternionf().rotateXYZ((float) random() * 4, (float) random() * 4, 0), 1.6, 14);
            g.fx.on(g.fx.age() + 14, () -> {
                BossWorm.dust(dim, q, 2.4, BossWorm.EARTH, 0.8);
                play(dim, "dig.stone", q, 0.5, 1.2);
            });
            g.fx.on(g.fx.age() + 40, () -> p.to(up(q, -1.5), null, 1.0, 10));
            g.fx.on(g.fx.age() + 50, p::remove);
        }
    }

    /** 먼 땅의 거대한 웜 (웜 유충 소품 × 크기 — 맞지 않음): 솟음 → 울부짖음 → 들어감 */
    static void farWorm(Bosses.Enc enc, BossMore.State s, Stage g, Vec3 at, double scale, int delay) {
        Bosses.Unit u = enc.units.isEmpty() ? enc : enc.units.get(0);
        BossMore.later(u, Math.max(0, delay), (x, n) -> {
            EntityType<? extends BedrockMob> type = RpgEntities.type(BossWorm.LARVA);
            if (type == null) return;
            BedrockMob e = type.create(x.dim, EntitySpawnReason.COMMAND);
            if (e == null) return;
            float yaw = BossKit.yawTo(at, x.enc.center);
            e.snapTo(at.x, at.y, at.z, yaw, 0F);
            e.setYHeadRot(yaw);
            e.setYBodyRot(yaw);
            AttributeInstance a = e.getAttribute(Attributes.SCALE);
            if (a != null) a.setBaseValue(scale);
            e.addTag("rpg_gone");
            e.setNoGravity(true);
            e.setSilent(true);
            if (!x.dim.addFreshEntity(e)) return;
            e.refreshDimensions();
            x.api.addProp(x.enc, e, 0, 0);
            s.props.add(e);
            g.worms++;
            e.playAnimation("animation.rpg.monster.worm_larva.emerge");
            x.dim.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 1.5, at.z, 20, 2.5, 0.6, 2.5, 0.05);
            play(x.dim, "mob.warden.emerge", at, 0.5, 2.0);
            BossMore.later(x, 50, (y, k) -> {
                if (!e.isRemoved()) e.playAnimation("animation.rpg.monster.worm_larva.attack");
                play(y.dim, "mob.warden.roar", at, 0.5, 1.6);
            });
            BossMore.later(x, 90, (y, k) -> {
                if (!e.isRemoved()) e.playAnimation("animation.rpg.monster.worm_larva.buried", null, "0");
                y.dim.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 1.5, at.z, 16, 2.5, 0.6, 2.5, 0.04);
            });
            BossMore.later(x, 130, (y, k) -> {
                s.props.remove(e);
                Bosses.dropProp(y.enc, e);
            });
        });
    }

    // ------------------------------------------------------------ 시험

    /** 지하 질주: 길들 ([a, b, 시작 틱, 끝 틱] — a · b 는 가로 x · z) */
    public static List<double[]> legs(Bosses.Enc enc) {
        List<double[]> out = new ArrayList<>();
        if (enc.more != null && enc.more.data instanceof Run W) for (Leg L : W.legs) out.add(new double[] {L.a.x, L.a.z, L.b.x, L.b.z, L.start, L.end});
        return out;
    }

    public static long burstAt(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Run W ? W.burstAt : -1;
    }

    public static Vec3 burstSpot(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Run W ? W.burst : null;
    }

    /** 소리 돌: 돌 자리 (안 부서진 것) · 지금 사냥감 · 꾄 수 · 사냥감 발밑에서 맞은 수 */
    public static List<Vec3> stoneSpots(Bosses.Enc enc) {
        List<Vec3> out = new ArrayList<>();
        if (enc.more != null && enc.more.data instanceof Hunt H) for (Stone st : H.stones) if (!st.broken) out.add(st.at);
        return out;
    }

    public static ServerPlayer prey(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Hunt H ? H.prey : null;
    }

    public static int lures(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Hunt H ? H.lures : 0;
    }

    /** 싸움터: 먼 땅에서 솟은 웜 수 · 2페이즈인지 */
    public static int farWorms(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g ? g.worms : 0;
    }

    public static boolean bigStage(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g && g.big;
    }

    public static int preyHits(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Hunt H ? H.preyHits : 0;
    }
}
