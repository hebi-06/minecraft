package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.BossKit.disc;
import static mmorpg.fabric.boss.BossKit.fighters;
import static mmorpg.fabric.boss.BossKit.hdist;
import static mmorpg.fabric.boss.BossKit.play;
import static mmorpg.fabric.boss.BossKit.random;
import static mmorpg.fabric.boss.BossKit.snd;
import static mmorpg.fabric.boss.BossKit.sound;
import static mmorpg.fabric.boss.BossMore.TAU;
import static mmorpg.fabric.boss.BossMore.arenaR;
import static mmorpg.fabric.boss.BossMore.up;
import static mmorpg.fabric.boss.Bosses.step;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Obj;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-26 니드호그 덧붙임 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘" — {@link BossMore}, 수치는 BOSSES.nidhogg.more).
 * <ul>
 * <li>부패의 꽃 (bloom — 필드를 덮는 큰 광역기): 몸을 일으켜 울부짖고 머리를 땅에 내리꽂음 (새 동작 bloom) → 니드호그 둘레부터 바깥으로 고리마다 썩은 꽃이 피었다 터짐
 * (고리 하나씩 — 물결처럼 번짐). 터진 고리 안쪽으로 따라 들어가면 안전. 2페이즈: 바깥 끝에서 다시 안쪽으로 번지는 물결 하나 더</li>
 * <li>날개 그림자 (shadow — 규칙 있는 기믹): 날아올라 (takeoff · 새 동작 screech) 필드 위를 8자로 천천히 남 → 그동안 필드 전체에 독비, 날아가는 니드호그의 날개 그림자
 * (땅에 비친 검보랏빛 그림자) 밑만 안전 → 내려앉음. 2페이즈: 더 빠르게 · 그림자가 좁음</li>
 * <li>싸움터 (stage): 해 질 녘 · 담장 둘레에 썩은 꽃이 피어 있음 · 떠도는 재. 체력 절반 아래: 밤 · 꽃이 늘어나 가끔 터짐 (포자)</li>
 * </ul>
 */
public final class MoreNidhogg implements BossMore.Add {
    static final double[] ROT = {0.62, 0.3, 0.7};
    static final double[] SPORE = {0.62, 0.95, 0.3};
    static final double[] SHADE = {0.1, 0.02, 0.12};

    @Override
    public String key() {
        return "nidhogg";
    }

    @Override
    public List<String> ids() {
        return List.of("bloom", "shadow");
    }

    @Override
    public boolean forced() {
        return BossNidhogg.forceNext != null;
    }

    @Override
    public boolean free(Bosses.Unit u, BossMore.State s) {
        BossNidhogg.M m = BossNidhogg.mem(u);
        long now = Tasks.now();
        return m != null && s.data == null && m.flight == null && m.brand == null && m.rot == null && m.gnaw == null && m.inhale == null && now >= m.bigUntil
                && now >= m.staggerUntil;
    }

    @Override
    public int start(Bosses.Unit u, String id, BossMore.State s, long now, List<ServerPlayer> list) {
        return switch (id) {
            case "bloom" -> bloom(u, s, now);
            case "shadow" -> shadow(u, s, now);
            default -> 0;
        };
    }

    @Override
    public void stageStart(Bosses.Enc enc, BossMore.State s) {
        Stage g = new Stage();
        s.stage = g;
        g.fx = BossMore.fx(s, enc.center, 20 * 60 * 15);
        plant(enc, g, (int) s.d("stage").num("flowers"));
    }

    @Override
    public void stagePhase(Bosses.Enc enc, BossMore.State s) {
        if (s.stage instanceof Stage g) {
            g.big = true;
            plant(enc, g, (int) s.d("stage").num("flowers2"));
            sound(enc, snd(enc, "roar"), enc.center, 0.6, 1.4);
        }
    }

    @Override
    public void tick(Bosses.Enc enc, BossMore.State s, long now) {
        if (s.data instanceof Shadow S) shadowTick(enc, s, S, now);
        if (s.stage instanceof Stage g) stageTick(enc, s, g, now);
    }

    @Override
    public void end(Bosses.Enc enc, BossMore.State s) {
        if (s.data instanceof Shadow) BossNidhogg.ground(enc);
        s.data = null;
    }

    // ------------------------------------------------------------ 부패의 꽃

    /** 고리 하나 (r0 ~ r1) · 피는 틱 · 터지는 틱 */
    record Ring(double r0, double r1, long warnAt, long burstAt) {}

    static final class Bloom {
        final Vfx.Fx fx;
        final Vec3 c;
        final List<Ring> rings = new ArrayList<>();
        int bursts;

        Bloom(Vfx.Fx fx, Vec3 c) {
            this.fx = fx;
            this.c = c;
        }
    }

    int bloom(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        Obj d = s.d("bloom");
        BossNidhogg.M m = BossNidhogg.mem(u);
        if (m == null) return 0;
        Vec3 c = BossNidhogg.floorAt(u, m.body.x, m.body.z);
        double R = arenaR(u);
        int hit = (int) d.num("hit");
        int gap = (int) d.num("gap");
        int warn = (int) d.num("warn");
        double band = d.num("band");
        // 니드호그에서 필드 끝까지 (니드호그가 가운데에 있지 않아도 필드 모두를 덮게)
        double far = R + hdist(c, enc.center) + 1;
        List<double[]> out = new ArrayList<>();
        for (double r = d.num("start"); r < far; r += band) out.add(new double[] {r, r + band});
        Bloom B = new Bloom(BossMore.fx(s, c, 2400), c);
        long t = now + hit;
        for (double[] rr : out) {
            B.rings.add(new Ring(rr[0], rr[1], t - warn, t));
            t += gap;
        }
        if (s.phase2) {
            int gap2 = (int) d.num("gap2");
            t += warn;
            for (int i = out.size() - 1; i >= 0; i--) {
                B.rings.add(new Ring(out.get(i)[0], out.get(i)[1], t - warn, t));
                t += gap2;
            }
        }
        int total = (int) (t - now) + 20;
        s.data = B;
        m.bigUntil = Math.max(m.bigUntil, now + total + 30);
        m.body.want = null;
        u.api.anim(u, "bloom");
        u.api.cast(u, "more_bloom", total, step(total - 1, (x, n) -> {}));
        sound(u, snd(u, "roar"), BossNidhogg.headAt(u), 0.7, 1.4);
        BossMore.explain(u, "bloom", "§5[보스] 부패의 꽃: §f니드호그 둘레부터 바깥으로 고리마다 썩은 꽃이 피었다 터집니다 — §d꽃이 막 터진 안쪽 고리로 따라 들어가세요"
                + (s.phase2 ? " §7(바깥에서 안으로 한 번 더)" : ""));
        for (Ring g : B.rings) {
            BossMore.later(u, (int) Math.max(0, g.warnAt() - now), (x, n) -> ringWarn(x, s, B, g, c, d));
            BossMore.later(u, (int) (g.burstAt() - now), (x, n) -> ringBurst(x, s, B, g, c, d));
        }
        BossMore.later(u, hit, (x, n) -> {
            SkillFx.fx(x.dim, "rpg:shock_ring", up(c, 0.1), Opt.of("dir", Vec3.ZERO, "size", d.num("start") + 1, "life", 0.4, "color", ROT, "alpha", 0.9));
            BossNidhogg.dust(x.dim, c, 3.0, BossNidhogg.DUST, 0.8);
            play(x.dim, "mace.heavy_smash_ground", c, 0.6, 1.6);
            play(x.dim, "mob.warden.sonic_charge", c, 0.6, 1.0);
        });
        // 영상: 찍는 사람이 물결 뒤를 따라감 — 앞 고리가 터진 바로 뒤, 다음에 터질 고리에 있으면 막 터진 고리로 (첫 고리면 니드호그 밑으로)
        if (s.filmHome != null) {
            for (int i = 0; i < B.rings.size(); i++) {
                Ring next = B.rings.get(i);
                Ring prev = i > 0 && Math.abs(B.rings.get(i - 1).burstAt() - next.burstAt()) <= gap + 1 ? B.rings.get(i - 1) : null;
                long when = prev != null ? prev.burstAt() + 1 : next.warnAt() + 2;
                BossMore.later(u, (int) Math.max(0, when - now), (x, n) -> {
                    for (ServerPlayer p : fighters(x.enc)) {
                        double r = hdist(p.position(), c);
                        if (r < next.r0() - 0.3 || r > next.r1() + 0.3) continue;
                        double to = prev != null ? (prev.r0() + prev.r1()) / 2 : 1.5;
                        MoreKraken.glide(x, s, p, BossMore.add(c, BossMore.dirTo(c, p.position()), to), 5);
                    }
                });
            }
        }
        // 2026-12-26 끝나면 비움 (CI 51925231082 영상: 비우지 않아 다음 기믹이 시작되지 않았음)
        BossMore.later(u, total, (x, nn) -> {
            if (s.data == B) s.data = null;
        });
        return total;
    }

    /** 고리가 핌: 테 둘 · 고리 따라 봉오리 → 반쯤 → 활짝 */
    static void ringWarn(Bosses.Unit u, BossMore.State s, Bloom B, Ring g, Vec3 c, Obj d) {
        ServerLevel dim = u.dim;
        int warn = (int) (g.burstAt() - Tasks.now());
        if (warn <= 0) return;
        disc(dim, c, g.r1(), warn, ROT, Opt.of("fill", false));
        if (g.r0() > 0.5) disc(dim, c, g.r0(), warn, ROT, Opt.of("fill", false, "alpha", 0.6));
        double mid = (g.r0() + g.r1()) / 2;
        int n = Math.max(4, (int) Math.round(TAU * mid / d.num("flower")));
        double a0 = random() * TAU;
        for (int i = 0; i < n; i++) {
            double a = a0 + i * TAU / n + (random() - 0.5) * 0.2;
            double rr = g.r0() + (g.r1() - g.r0()) * (0.25 + random() * 0.5);
            Vec3 at = new Vec3(c.x + Math.cos(a) * rr, c.y + 0.55, c.z + Math.sin(a) * rr);
            Vfx.Sprite sp = B.fx.sprite("bm_rose", at).size(0.9 + random() * 0.4).frame(0).vertical();
            int f1 = Math.max(1, warn / 2);
            B.fx.on(B.fx.age() + f1, () -> sp.frame(1));
            B.fx.on(B.fx.age() + Math.max(f1 + 1, warn - 5), () -> sp.frame(2).size(1.3));
            B.fx.on(B.fx.age() + warn, () -> sp.frame(3).size(1.6));
            B.fx.on(B.fx.age() + warn + 8, sp::remove);
            if (i % 3 == 0) {
                SkillFx.fx(dim, "rpg:tele_fill", new Vec3(at.x, c.y + 0.07, at.z), Opt.of("dir", Vec3.ZERO, "size", (g.r1() - g.r0()) * 0.6, "life", warn / 20.0, "color", ROT,
                        "alpha", 0.4, "grow", 1.0));
            }
        }
        play(dim, "dig.grass", up(c, 0.5), 0.6, 1.0);
    }

    /** 고리가 터짐: r0 ~ r1 안 피해 + 독 · 포자 */
    static void ringBurst(Bosses.Unit u, BossMore.State s, Bloom B, Ring g, Vec3 c, Obj d) {
        ServerLevel dim = u.dim;
        B.bursts++;
        SkillFx.fx(dim, "rpg:shock_ring", up(c, 0.12), Opt.of("dir", Vec3.ZERO, "size", g.r1(), "life", 0.35, "color", SPORE, "alpha", 0.9));
        double mid = (g.r0() + g.r1()) / 2;
        int n = Math.max(6, (int) Math.round(TAU * mid / 3.0));
        for (int i = 0; i < n; i++) {
            double a = i * TAU / n;
            Vec3 at = new Vec3(c.x + Math.cos(a) * mid, c.y + 0.4, c.z + Math.sin(a) * mid);
            if (i % 2 == 0) dim.sendParticles(ParticleTypes.SNEEZE, at.x, at.y, at.z, 3, 0.8, 0.3, 0.8, 0.03);
            else dim.sendParticles(ParticleTypes.WITCH, at.x, at.y, at.z, 2, 0.6, 0.3, 0.6, 0.02);
        }
        play(dim, "random.fizz", up(c, 1), 0.6, 1.2);
        play(dim, "block.respawn_anchor.deplete", up(c, 1), 0.8, 0.8);
        for (ServerPlayer p : fighters(u.enc)) {
            double r = hdist(p.position(), c);
            if (r < g.r0() - 0.2 || r > g.r1() + 0.2 || Math.abs(p.getY() - c.y) > 3) continue;
            if (BossKit.bossHit(u, p, d.num("damage"))) BossKit.addEffect(p, "poison", (int) d.num("poison"), 0, true);
        }
    }

    // ------------------------------------------------------------ 날개 그림자

    static final class Shadow {
        final Vfx.Fx fx;
        long t0;
        long riseEnd;
        long flyEnd;
        long landEnd;
        double x0;
        double z0;
        double A;
        double w;
        double ph;
        Vfx.Sprite shade;
        double sx;
        double sz;
        int safe;
        int rained;
        boolean landed;

        Shadow(Vfx.Fx fx) {
            this.fx = fx;
        }
    }

    int shadow(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        Obj d = s.d("shadow");
        BossNidhogg.M m = BossNidhogg.mem(u);
        if (m == null) return 0;
        Vec3 c = enc.center;
        int rise = (int) d.num("rise");
        int time = (int) d.num(s.phase2 ? "time2" : "time");
        int land = (int) d.num("land");
        int total = rise + time + land + 10;
        Shadow S = new Shadow(BossMore.fx(s, c, total + 30));
        S.t0 = now;
        S.riseEnd = now + rise;
        S.flyEnd = S.riseEnd + time;
        S.landEnd = S.flyEnd + land;
        S.x0 = m.body.x;
        S.z0 = m.body.z;
        S.A = arenaR(u) * d.num("path");
        double speed = d.num(s.phase2 ? "speed2" : "speed");
        // 8자 길 (x = A sin φ · z = A sin φ cos φ — 한 바퀴 길이 약 6.1 A) 를 speed 칸/틱으로
        S.w = TAU * speed / (6.1 * S.A);
        S.ph = random() * TAU;
        s.data = S;
        m.bigUntil = Math.max(m.bigUntil, now + total + 30);
        m.body.want = null;
        m.body.flyTo = 1;
        m.body.gaitTo = 0;
        u.api.anim(u, "takeoff");
        u.api.cast(u, "more_shadow", total, step(total - 1, (x, n) -> {}));
        sound(u, snd(u, "roar"), BossNidhogg.headAt(u), 0.8, 1.2);
        play(u.dim, "mob.enderdragon.flap", up(c, 2), 0.6, 1.2);
        BossMore.explain(u, "shadow", "§5[보스] 날개 그림자: §f니드호그가 필드 위를 나는 동안 필드 전체에 독비가 내립니다 — §5날아가는 니드호그의 그림자 밑§f만 안전해요. 그림자를 따라가세요");
        BossMore.later(u, rise, (x, n) -> {
            x.api.anim(x, "screech");
            sound(x, snd(x, "roar"), BossNidhogg.headAt(x), 0.6, 1.6);
            play(x.dim, "mob.enderdragon.growl", BossNidhogg.headAt(x), 0.5, 1.6);
            BossKit.hintTitle(x, "§5§l독비!", "§f날개 그림자 밑으로", fighters(x.enc));
        });
        BossMore.later(u, rise + time, (x, n) -> {
            x.api.anim(x, "land", null, BossNidhogg.AIR, null);
            play(x.dim, "mob.enderdragon.flap", BossNidhogg.headAt(x), 0.8, 1.0);
        });
        BossMore.later(u, total, (x, n) -> {
            if (s.data == S) s.data = null;
        });
        return total;
    }

    /** 8자 길의 자리 (가운데 c 기준) */
    static double[] pathAt(Shadow S, Vec3 c, double t) {
        double ph = S.ph + S.w * t;
        return new double[] {c.x + S.A * Math.sin(ph), c.z + S.A * Math.sin(ph) * Math.cos(ph)};
    }

    static void shadowTick(Bosses.Enc enc, BossMore.State s, Shadow S, long now) {
        if (S.landed) return;
        Obj d = s.d("shadow");
        Bosses.Unit u = enc;
        BossNidhogg.M m = BossNidhogg.mem(u);
        if (m == null) return;
        BossNidhogg.Body b = m.body;
        ServerLevel dim = enc.dim;
        Vec3 c = enc.center;
        double H = d.num("height");
        if (now < S.riseEnd) {
            // 날아오름: 길의 첫 자리로
            double k = (now - S.t0) / (double) (S.riseEnd - S.t0);
            double e = k * k * (3 - 2 * k);
            double[] p0 = pathAt(S, c, 0);
            b.x = S.x0 + (p0[0] - S.x0) * e;
            b.z = S.z0 + (p0[1] - S.z0) * e;
            b.h = H * e;
            double[] p1 = pathAt(S, c, 1);
            b.yaw = BossNidhogg.turnToward(b.yaw, Math.atan2(p1[1] - p0[1], p1[0] - p0[0]), 8 * Math.PI / 180);
            BossNidhogg.place(u);
            if (now % 8 == 0) play(dim, "mob.enderdragon.flap", up(new Vec3(b.x, c.y, b.z), b.h), 0.7, 0.8);
            return;
        }
        if (now < S.flyEnd) {
            double t = now - S.riseEnd;
            double[] pa = pathAt(S, c, t);
            double[] pb = pathAt(S, c, t + 1);
            b.x = pa[0];
            b.z = pa[1];
            b.h = H + Math.sin(t * 0.08) * 0.6;
            b.yaw = BossNidhogg.turnToward(b.yaw, Math.atan2(pb[1] - pa[1], pb[0] - pa[0]), 10 * Math.PI / 180);
            BossNidhogg.place(u);
            S.sx = b.x;
            S.sz = b.z;
            double r = d.num(s.phase2 ? "shadow2" : "shadow");
            Vec3 g = new Vec3(b.x, c.y, b.z);
            // 그림자 (땅에 눕힌 날개 그림 · 둘레 테)
            if (S.shade == null) {
                S.shade = S.fx.sprite("bm_wing", up(g, 0.12)).size(r * 2.2).color(SHADE).alpha(0.7).fixed(Vfx.flat(Math.toDegrees(b.yaw) + 90)).play(S.fx.age(), 0, 2, 8,
                        true);
            } else {
                S.shade.to(up(g, 0.12), 0, 1);
                S.shade.face(Vfx.flat(Math.toDegrees(b.yaw) + 90), 1);
            }
            if (now % 4 == 0) disc(dim, g, r, 5, SAFE_EDGE, Opt.of("fill", false, "alpha", 0.9));
            // 독비 (그림자 밖)
            double R = arenaR(u);
            for (int k = 0; k < 4; k++) {
                double a = random() * TAU;
                double rr = Math.sqrt(random()) * R;
                Vec3 at = new Vec3(c.x + Math.cos(a) * rr, c.y, c.z + Math.sin(a) * rr);
                if (hdist(at, g) < r) continue;
                double ft = 0.6;
                double fh = 0.5 * BossNidhogg.DROP_GRAVITY * ft * ft;
                SkillFx.fx(dim, "rpg:drop", new Vec3(at.x, at.y + fh, at.z), Opt.of("dir", new Vec3(0, -1, 0), "speed", 0.0, "size", 0.7, "life", ft, "color", SPORE, "alpha",
                        0.9));
            }
            if (now % 6 == 0) {
                double a = random() * TAU;
                double rr = Math.sqrt(random()) * R;
                Vec3 at = new Vec3(c.x + Math.cos(a) * rr, c.y, c.z + Math.sin(a) * rr);
                if (hdist(at, g) >= r) SkillFx.fx(dim, "rpg:splash", new Vec3(at.x, at.y + 0.8, at.z), Opt.of("size", 1.2, "life", 0.4, "color", SPORE, "alpha", 0.85));
            }
            if (now % 10 == 0) play(dim, "random.fizz", c, 0.5, 0.8);
            if (now > S.riseEnd && (now - S.riseEnd) % (long) d.num("rainEvery") == 0) {
                for (ServerPlayer p : fighters(enc)) {
                    if (hdist(p.position(), g) <= r) {
                        S.safe++;
                        continue;
                    }
                    S.rained++;
                    if (BossKit.bossHit(u, p, d.num("damage"))) BossKit.addEffect(p, "poison", (int) d.num("poison"), 0, true);
                }
            }
            // 영상: 찍는 사람이 그림자를 따라감
            if (s.filmHome != null) {
                for (ServerPlayer p : fighters(enc)) {
                    Vec3 to = new Vec3(g.x - Math.cos(b.yaw) * 1.2, p.getY(), g.z - Math.sin(b.yaw) * 1.2);
                    p.teleportTo(p.level(), to.x, to.y, to.z, java.util.Set.of(), p.getYRot(), p.getXRot(), true);
                }
            }
            return;
        }
        // 내려앉음
        if (S.shade != null) {
            S.shade.fade(S.fx.age(), 8);
            Vfx.Sprite sh = S.shade;
            S.fx.on(S.fx.age() + 8, sh::remove);
            S.shade = null;
        }
        double k = Math.min(1, (now - S.flyEnd) / (double) Math.max(1, S.landEnd - S.flyEnd));
        b.h = H * (1 - k) * (1 - k);
        if (k >= 0.6) b.flyTo = 0;
        BossNidhogg.place(u);
        if (k >= 1) {
            S.landed = true;
            b.h = 0;
            b.flyTo = 0;
            BossNidhogg.place(u);
            BossNidhogg.dust(dim, new Vec3(b.x, c.y, b.z), 4, BossNidhogg.DUST, 1);
            play(dim, "mob.ravager.step", new Vec3(b.x, c.y, b.z), 0.5, 1.2);
        }
    }

    static final double[] SAFE_EDGE = {0.75, 0.45, 0.95};

    // ------------------------------------------------------------ 싸움터: 썩은 꽃 · 재

    static final class Stage {
        Vfx.Fx fx;
        final List<Vfx.Sprite> flowers = new ArrayList<>();
        final List<Vec3> spots = new ArrayList<>();
        boolean big;
    }

    /** 담장 둘레에 썩은 꽃 n 송이 (피어 있음) */
    static void plant(Bosses.Enc enc, Stage g, int n) {
        Vec3 c = enc.center;
        double R = arenaR(enc);
        for (int i = 0; i < n; i++) {
            double a = random() * TAU;
            double r = R - 1.2 - random() * 2.5;
            Vec3 at = new Vec3(c.x + Math.cos(a) * r, c.y + 0.55, c.z + Math.sin(a) * r);
            Vfx.Sprite sp = g.fx.sprite("bm_rose", at).size(1.0 + random() * 0.6).frame(0).vertical();
            int delay = 10 + (int) (random() * 40);
            g.fx.on(g.fx.age() + delay, () -> sp.frame(1));
            g.fx.on(g.fx.age() + delay + 12, () -> sp.frame(2));
            g.flowers.add(sp);
            g.spots.add(at);
        }
    }

    static void stageTick(Bosses.Enc enc, BossMore.State s, Stage g, long now) {
        Obj d = s.d("stage");
        ServerLevel dim = enc.dim;
        if (now % 10 == 0) {
            long sky = (long) d.num(g.big ? "sky2" : "sky");
            for (ServerPlayer p : fighters(enc)) BossSky.show(p, sky);
        }
        if (now % 5 == 0) {
            for (ServerPlayer p : fighters(enc)) dim.sendParticles(ParticleTypes.ASH, p.getX(), p.getY() + 3, p.getZ(), g.big ? 12 : 6, 8, 3, 8, 0.01);
        }
        // 꽃 둘레 포자 · 2페이즈: 가끔 터짐 (그림만)
        if (now % 14 == 0 && !g.spots.isEmpty()) {
            int i = (int) (random() * g.spots.size());
            Vec3 at = g.spots.get(i);
            dim.sendParticles(ParticleTypes.SNEEZE, at.x, at.y + 0.4, at.z, g.big ? 6 : 2, 0.3, 0.3, 0.3, 0.02);
            if (g.big) {
                Vfx.Sprite sp = g.flowers.get(i);
                sp.frame(3);
                g.fx.on(g.fx.age() + 8, () -> sp.frame(1));
                g.fx.on(g.fx.age() + 20, () -> sp.frame(2));
                play(dim, "random.fizz", at, 1.4, 0.4);
            }
        }
    }

    // ------------------------------------------------------------ 시험

    /** 부패의 꽃: 고리들 ([r0, r1, 터지는 틱]) · 니드호그 자리 (가로) · 터진 수 */
    public static List<double[]> rings(Bosses.Enc enc) {
        List<double[]> out = new ArrayList<>();
        if (enc.more != null && enc.more.data instanceof Bloom B) for (Ring g : B.rings) out.add(new double[] {g.r0(), g.r1(), g.burstAt()});
        return out;
    }

    public static Vec3 bloomCenter(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Bloom B ? B.c : null;
    }

    public static int bursts(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Bloom B ? B.bursts : 0;
    }

    /** 날개 그림자: 지금 그림자 가운데 (가로 — 나는 중이 아니면 null) · 안전했던 · 맞은 횟수 · 나는 동안 (시작 · 끝 틱) */
    public static Vec3 shade(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Shadow S && S.shade != null ? new Vec3(S.sx, enc.center.y, S.sz) : null;
    }

    public static int safe(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Shadow S ? S.safe : 0;
    }

    public static int rained(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Shadow S ? S.rained : 0;
    }

    public static long[] flying(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Shadow S ? new long[] {S.riseEnd, S.flyEnd} : null;
    }

    public static boolean bigStage(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g && g.big;
    }

    public static int flowers(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g ? g.flowers.size() : 0;
    }
}
