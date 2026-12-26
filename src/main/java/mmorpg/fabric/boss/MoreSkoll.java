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
import static mmorpg.fabric.boss.BossMore.arenaR;
import static mmorpg.fabric.boss.BossMore.dirOf;
import static mmorpg.fabric.boss.BossMore.rightOf;
import static mmorpg.fabric.boss.BossMore.up;
import static mmorpg.fabric.boss.Bosses.step;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
 * 2026-12-26 스콜과 하티 덧붙임 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘" — {@link BossMore}, 수치는 BOSSES.skoll_hati.more).
 * <ul>
 * <li>해와 달의 궤도 (orbit — 필드를 덮는 큰 광역기): 두 머리가 엇갈려 해 · 달을 부름 (새 동작 orbit) → 필드 가장자리에 거대한 해 · 달이 떠올라 같은 쪽으로 돌며 안으로 좁혀 옴
 * (닿으면 불 · 얼음, 지나간 자리에 불 · 서리 자국이 한동안 남음) → 끝에 가운데에서 부딪쳐 일식 폭발. 2페이즈: 해 둘 · 달 둘</li>
 * <li>하늘의 시계 (clock — 규칙 있는 기믹): 두 머리가 하늘을 올려다봄 (새 동작 skygaze) → 하늘에 해 또는 달이 뜸. 해가 뜬 쪽 (빛) 은 안전 · 반대쪽 그늘은 하티의 냉기,
 * 달이 뜬 쪽은 달빛이 떨어짐 (반대쪽이 안전). 땅에는 가르는 줄만 (어느 쪽인지는 하늘을 봐야 함). 2페이즈: 해와 달이 함께 뜨기도 함 (해 쪽 · 달 반대쪽이 겹친 곳만)</li>
 * <li>싸움터 (stage): 낮 · 밤이 하늘에도 (싸우는 사람에게만 — 낮 정오 · 밤 한밤 · 황혼 노을) · 밤엔 별똥별 · 낮엔 햇살 알갱이. 체력 절반 아래: 별똥별 비 · 노을빛 알갱이</li>
 * </ul>
 */
public final class MoreSkoll implements BossMore.Add {
    static final double[] SUN = BossSkoll.SUN;
    static final double[] MOON = BossSkoll.MOON;
    static final double[] EMBER = BossSkoll.EMBER;
    static final double[] FROST = {0.72, 0.9, 1.0};
    static final double[] LINE = {1.0, 1.0, 1.0};

    @Override
    public String key() {
        return "skoll_hati";
    }

    @Override
    public List<String> ids() {
        return List.of("orbit", "clock");
    }

    @Override
    public boolean forced() {
        return BossSkoll.forceNext != null;
    }

    @Override
    public boolean free(Bosses.Unit u, BossMore.State s) {
        BossSkoll.M m = BossSkoll.mem(u);
        long now = Tasks.now();
        return m != null && s.data == null && m.leap == null && m.hunt == null && m.wheel == null && m.judge == null && m.dash == null && m.chains == null
                && m.eclipse == null && now >= m.bigUntil && now >= m.tiredUntil && now >= m.windedUntil;
    }

    @Override
    public int start(Bosses.Unit u, String id, BossMore.State s, long now, List<ServerPlayer> list) {
        return switch (id) {
            case "orbit" -> orbit(u, s, now);
            case "clock" -> clock(u, s, now);
            default -> 0;
        };
    }

    @Override
    public void stageStart(Bosses.Enc enc, BossMore.State s) {
        Stage g = new Stage();
        s.stage = g;
        g.fx = BossMore.fx(s, enc.center, 20 * 60 * 15);
        g.nextStar = Tasks.now() + 60;
    }

    @Override
    public void stagePhase(Bosses.Enc enc, BossMore.State s) {
        if (s.stage instanceof Stage g) g.big = true;
    }

    @Override
    public void tick(Bosses.Enc enc, BossMore.State s, long now) {
        if (s.data instanceof Orbit O) orbitTick(enc, s, O, now);
        if (s.stage instanceof Stage g) stageTick(enc, s, g, now);
    }

    @Override
    public void end(Bosses.Enc enc, BossMore.State s) {
        s.data = null;
    }

    // ------------------------------------------------------------ 해와 달의 궤도

    static final class Orb {
        final boolean sun;
        final double a0;
        Vfx.Sprite sp;
        Vec3 at;
        final Map<java.util.UUID, Long> hit = new HashMap<>();

        Orb(boolean sun, double a0) {
            this.sun = sun;
            this.a0 = a0;
        }
    }

    record Mark(Vec3 at, boolean sun, long until) {}

    static final class Orbit {
        final Vfx.Fx fx;
        final List<Orb> orbs = new ArrayList<>();
        final List<Mark> marks = new ArrayList<>();
        final Map<java.util.UUID, Long> burned = new HashMap<>();
        long t0;
        long end;
        int dir;
        boolean blasted;
        int contacts;

        Orbit(Vfx.Fx fx) {
            this.fx = fx;
        }
    }

    int orbit(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        Obj d = s.d("orbit");
        BossSkoll.M m = BossSkoll.mem(u);
        if (m == null) return 0;
        int rise = (int) d.num("rise");
        int time = (int) d.num(s.phase2 ? "time2" : "time");
        int total = rise + time + 40;
        Orbit O = new Orbit(BossMore.fx(s, enc.center, total + 30));
        O.t0 = now + rise;
        O.end = O.t0 + time;
        O.dir = random() < 0.5 ? 1 : -1;
        double a0 = random() * TAU;
        int pairs = s.phase2 ? 2 : 1;
        for (int i = 0; i < pairs * 2; i++) O.orbs.add(new Orb(i % 2 == 0, a0 + i * TAU / (pairs * 2)));
        s.data = O;
        m.bigUntil = Math.max(m.bigUntil, now + total + 30);
        m.body.want = null;
        u.api.anim(u, "orbit");
        u.api.cast(u, "more_orbit", total, step(total - 1, (x, n) -> {}));
        sound(u, snd(u, "roar"), BossSkoll.headAt(u), 0.8, 1.4);
        play(u.dim, "block.beacon.activate", enc.center, 0.7, 1.6);
        BossMore.explain(u, "orbit", "§6[보스] 해와 달의 궤도: §f거대한 해 · 달이 필드를 돌며 안으로 좁혀 옵니다 — §6해 · 달과 지나간 불 · 서리 자국§f을 피하고, 끝에는 가운데에서 부딪쳐 터지니 §e가장자리로§f");
        // 떠오름: 가장자리 바닥에서 솟음
        Vec3 c = enc.center;
        double R = arenaR(u) - d.num("edge");
        for (Orb o : O.orbs) {
            Vec3 g = new Vec3(c.x + Math.cos(o.a0) * R, c.y, c.z + Math.sin(o.a0) * R);
            o.at = g;
            double size = d.num(o.sun ? "sunSize" : "moonSize");
            o.sp = O.fx.sprite(o.sun ? "bm_sun" : "bm_moon", up(g, -size * 0.6)).size(size).color(o.sun ? SUN : MOON).play(O.fx.age(), 0, o.sun ? 2 : 1, 6, true);
            o.sp.to(up(g, d.num("height")), 0, rise);
            u.dim.sendParticles(o.sun ? ParticleTypes.FLAME : ParticleTypes.SNOWFLAKE, g.x, g.y + 1, g.z, 40, 2.0, 1.0, 2.0, 0.1);
            disc(u.dim, g, d.num("orbR"), rise, o.sun ? EMBER : FROST);
        }
        // 2026-12-26 끝나면 비움 (CI 51925231082 영상: 비우지 않아 다음 기믹이 시작되지 않았음)
        BossMore.later(u, total, (x, nn) -> {
            if (s.data == O) s.data = null;
        });
        return total;
    }

    static Vec3 orbAt(Orbit O, Orb o, Vec3 c, double R0, double R1, long now, Obj d) {
        double k = Math.max(0, Math.min(1, (now - O.t0) / (double) Math.max(1, O.end - O.t0)));
        double r = R0 + (R1 - R0) * k;
        double a = o.a0 + O.dir * d.num("spin") * (now - O.t0);
        return new Vec3(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r);
    }

    static void orbitTick(Bosses.Enc enc, BossMore.State s, Orbit O, long now) {
        Obj d = s.d("orbit");
        ServerLevel dim = enc.dim;
        Bosses.Unit u = enc;
        Vec3 c = enc.center;
        double R0 = arenaR(enc) - d.num("edge");
        double R1 = d.num("inner");
        double orbR = d.num("orbR");
        double trailR = d.num("trailR");
        // 자국 (불 · 서리): 밟으면 조금씩
        if (now % 10 == 0) {
            O.marks.removeIf(k -> now >= k.until());
            for (ServerPlayer p : fighters(enc)) {
                for (Mark k : O.marks) {
                    if (hdist(p.position(), k.at()) > trailR || Math.abs(p.getY() - k.at().y) > 2.5) continue;
                    Long last = O.burned.get(p.getUUID());
                    if (last != null && now - last < 10) continue;
                    O.burned.put(p.getUUID(), now);
                    if (!BossKit.bossHit(u, p, d.num("trailDamage"))) continue;
                    if (k.sun()) p.igniteForSeconds(2F);
                    else BossKit.addEffect(p, "slowness", 30, 1, true);
                }
            }
        }
        if (now < O.t0 || O.blasted) return;
        if (now <= O.end) {
            for (Orb o : O.orbs) {
                Vec3 g = orbAt(O, o, c, R0, R1, now, d);
                o.at = g;
                o.sp.to(up(g, d.num("height")), 0, 1);
                if (now % 4 == 0) {
                    SkillFx.fx(dim, "rpg:tele_fill", up(g, 0.08), Opt.of("dir", Vec3.ZERO, "size", orbR, "life", 0.25, "color", o.sun ? EMBER : FROST, "alpha", 0.55));
                    dim.sendParticles(o.sun ? ParticleTypes.FLAME : ParticleTypes.SNOWFLAKE, g.x, g.y + 0.6, g.z, 6, orbR * 0.4, 0.4, orbR * 0.4, 0.04);
                }
                if (now % 3 == 0) {
                    long life = (long) d.num("trail");
                    O.marks.add(new Mark(g, o.sun, now + life));
                    SkillFx.fx(dim, "rpg:tele_fill", up(g, 0.06), Opt.of("dir", Vec3.ZERO, "size", trailR, "life", life / 20.0, "color", o.sun ? EMBER : FROST, "alpha", 0.3));
                }
                if (now % 12 == 0) play(dim, o.sun ? "fire.fire" : "block.amethyst_block.resonate", g, o.sun ? 0.6 : 0.5, 1.0);
                for (ServerPlayer p : fighters(enc)) {
                    if (hdist(p.position(), g) > orbR || Math.abs(p.getY() - g.y) > 4) continue;
                    Long last = o.hit.get(p.getUUID());
                    if (last != null && now - last < 20) continue;
                    o.hit.put(p.getUUID(), now);
                    O.contacts++;
                    Vec3 out = BossMore.dirTo(g, p.position());
                    if (!BossMore.hit(u, p, d.num("damage"), out.x * 0.7, out.z * 0.7, 0.4)) continue;
                    if (o.sun) p.igniteForSeconds(3F);
                    else BossKit.addEffect(p, "slowness", 50, 2, true);
                }
            }
            // 끝이 가까우면 가운데 예고 (일식 폭발)
            if (now == O.end - (long) d.num("warn")) {
                disc(dim, c, d.num("blast"), (int) d.num("warn") + 10, BossSkoll.SUN_MARK);
                SkillFx.fx(dim, "rpg:tele_disc", up(c, 0.09), Opt.of("dir", Vec3.ZERO, "size", d.num("blast") + 0.4, "life", (d.num("warn") + 10) / 20.0, "color", BossSkoll.NIGHT,
                        "alpha", 0.9));
                BossKit.hintTitle(u, "§6§l일식!", "§f가운데에서 멀리", fighters(enc));
            }
            return;
        }
        // 부딪침: 가운데로 모여 일식 폭발
        if (now == O.end + 1) {
            for (Orb o : O.orbs) o.sp.to(up(c, d.num("height")), 0, 9);
        }
        if (now >= O.end + 10) {
            O.blasted = true;
            for (Orb o : O.orbs) {
                o.sp.fade(O.fx.age(), 6);
                Vfx.Sprite sp = o.sp;
                O.fx.on(O.fx.age() + 6, sp::remove);
            }
            double r = d.num("blast");
            for (int i = 0; i < 3; i++) {
                SkillFx.fx(dim, "rpg:shock_ring", up(c, 0.2 + i * 0.6), Opt.of("dir", Vec3.ZERO, "size", r * (0.6 + i * 0.25), "life", 0.5 + i * 0.1, "color", i % 2 == 0 ? SUN
                        : MOON, "alpha", 0.9));
            }
            SkillFx.fx(dim, "rpg:bash_burst", up(c, 2.5), Opt.of("dir", new Vec3(0, 1, 0), "size", 5.0, "life", 0.6, "color", SUN, "alpha", 0.95));
            dim.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 3, c.z, 60, r * 0.4, 1.5, r * 0.4, 0.2);
            play(dim, "random.explode", c, 0.6, 1.6);
            play(dim, "block.beacon.deactivate", c, 0.6, 1.4);
            for (ServerPlayer p : fighters(enc)) {
                if (hdist(p.position(), c) > r + 0.3) continue;
                Vec3 out = BossMore.dirTo(c, p.position());
                BossMore.hit(u, p, d.num("blastDamage"), out.x * 0.9, out.z * 0.9, 0.7);
            }
        }
    }

    // ------------------------------------------------------------ 하늘의 시계

    /** 한 번의 시계: 하늘에 뜬 것 (해 · 달 · 둘 다) · 해 쪽 각 · 달 쪽 각 · 뜨는 틱 · 맞는 틱 */
    record Round(boolean sun, boolean moon, double sunAng, double moonAng, long showAt, long hitAt) {}

    static final class Clock {
        final Vfx.Fx fx;
        final List<Round> rounds = new ArrayList<>();
        int hits;
        int safe;

        Clock(Vfx.Fx fx) {
            this.fx = fx;
        }
    }

    int clock(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        Obj d = s.d("clock");
        BossSkoll.M m = BossSkoll.mem(u);
        if (m == null) return 0;
        int n = (int) d.num(s.phase2 ? "rounds2" : "rounds");
        int show = (int) d.num("show");
        int windup = (int) d.num(s.phase2 ? "windup2" : "windup");
        int gap = (int) d.num("gap");
        Clock C = new Clock(BossMore.fx(s, enc.center, 2400));
        long t = now + 20;
        double prev = random() * TAU;
        for (int i = 0; i < n; i++) {
            double a = prev + Math.PI * (0.5 + random());
            prev = a;
            boolean both = s.phase2 && i >= 1 && random() < 0.5;
            boolean sun = both || random() < 0.5;
            boolean moon = both || !sun;
            double ma = both ? a + (random() < 0.5 ? 1 : -1) * Math.PI / 2 : a;
            C.rounds.add(new Round(sun, moon, a, ma, t, t + show + windup));
            t += show + windup + gap;
        }
        int total = (int) (t - now) + 20;
        s.data = C;
        m.bigUntil = Math.max(m.bigUntil, now + total + 30);
        m.body.want = null;
        u.api.anim(u, "skygaze");
        u.api.cast(u, "more_clock", total, step(total - 1, (x, k) -> x.api.anim(x, "howl")));
        sound(u, snd(u, "roar"), BossSkoll.headAt(u), 1.0, 1.2);
        BossMore.explain(u, "clock", "§e[보스] 하늘의 시계: §f하늘을 보세요 — §e해가 뜬 쪽§f은 밝아 안전 (반대쪽은 냉기), §b달이 뜬 쪽§f은 달빛이 떨어집니다 (반대쪽이 안전)"
                + (s.phase2 ? " §7(둘이 함께 뜨면 해 쪽이면서 달 반대쪽)" : ""));
        for (Round r : C.rounds) {
            BossMore.later(u, (int) (r.showAt() - now), (x, k) -> roundShow(x, s, C, r, d));
            BossMore.later(u, (int) (r.hitAt() - now), (x, k) -> roundHit(x, s, C, r, d));
        }
        BossMore.later(u, total, (x, k) -> {
            if (s.data == C) s.data = null;
        });
        return total;
    }

    /** 안전한지: 해 쪽 (해가 떴으면) 이면서 달 반대쪽 (달이 떴으면) */
    static boolean safeAt(Round r, Vec3 c, Vec3 p) {
        double dx = p.x - c.x;
        double dz = p.z - c.z;
        boolean ok = true;
        if (r.sun()) ok &= dx * Math.cos(r.sunAng()) + dz * Math.sin(r.sunAng()) > 0;
        if (r.moon()) ok &= dx * Math.cos(r.moonAng()) + dz * Math.sin(r.moonAng()) < 0;
        return ok;
    }

    static void roundShow(Bosses.Unit u, BossMore.State s, Clock C, Round r, Obj d) {
        ServerLevel dim = u.dim;
        Vec3 c = u.enc.center;
        double R = arenaR(u);
        int life = (int) (r.hitAt() - Tasks.now()) + 14;
        double dist = d.num("skyDist");
        double h = d.num("skyHeight");
        // 하늘에 해 · 달 (지평선 쪽에서 떠오름)
        if (r.sun()) {
            Vec3 at = add(c, dirOf(r.sunAng()), dist);
            Vfx.Sprite sp = C.fx.sprite("bm_sun", up(at, h * 0.4)).size(d.num("sunSize")).color(SUN).play(C.fx.age(), 0, 2, 6, true);
            sp.to(up(at, h), 0, 18);
            sp.fade(C.fx.age() + life - 8, 8);
            C.fx.on(C.fx.age() + life, sp::remove);
            play(dim, "block.beacon.power_select", c, 1.4, 1.2);
        }
        if (r.moon()) {
            Vec3 at = add(c, dirOf(r.moonAng()), dist);
            Vfx.Sprite sp = C.fx.sprite("bm_moon", up(at, h * 0.4)).size(d.num("moonSize")).color(MOON);
            sp.to(up(at, h), 0, 18);
            sp.fade(C.fx.age() + life - 8, 8);
            C.fx.on(C.fx.age() + life, sp::remove);
            play(dim, "block.amethyst_block.resonate", c, 0.6, 1.4);
        }
        // 땅: 가르는 줄만 (흰 — 어느 쪽인지는 하늘을 봐야 함)
        int warn = (int) (r.hitAt() - Tasks.now());
        if (r.sun()) {
            Vec3 side = rightOf(dirOf(r.sunAng()));
            BossKit.lineMarks(dim, add(c, side, -R), add(c, side, R), 0.8, warn, LINE);
        }
        if (r.moon() && (!r.sun() || Math.abs(BossMore.wrapPi(r.moonAng() - r.sunAng())) > 0.1)) {
            Vec3 side = rightOf(dirOf(r.moonAng()));
            BossKit.lineMarks(dim, add(c, side, -R), add(c, side, R), 0.8, warn, LINE);
        }
        // 영상: 찍는 사람이 안전한 쪽으로
        if (s.filmHome != null) {
            for (ServerPlayer p : fighters(u.enc)) {
                if (safeAt(r, c, p.position())) continue;
                double a = r.sun() && r.moon() ? Math.atan2(Math.sin(r.sunAng()) - Math.sin(r.moonAng()), Math.cos(r.sunAng()) - Math.cos(r.moonAng()))
                        : r.sun() ? r.sunAng() : r.moonAng() + Math.PI;
                MoreKraken.glide(u, s, p, add(c, dirOf(a), R * 0.45), Math.max(10, warn - 14));
            }
        }
    }

    static void roundHit(Bosses.Unit u, BossMore.State s, Clock C, Round r, Obj d) {
        ServerLevel dim = u.dim;
        Vec3 c = u.enc.center;
        double R = arenaR(u);
        // 맞는 곳 그림: 냉기 (해가 뜬 반대쪽) · 달빛 (달 쪽)
        for (int i = 0; i < 34; i++) {
            double a = random() * TAU;
            double rr = Math.sqrt(random()) * (R - 1);
            Vec3 q = new Vec3(c.x + Math.cos(a) * rr, c.y, c.z + Math.sin(a) * rr);
            if (safeAt(r, c, q)) continue;
            boolean moonSide = r.moon() && (q.x - c.x) * Math.cos(r.moonAng()) + (q.z - c.z) * Math.sin(r.moonAng()) >= 0;
            if (moonSide) {
                SkillFx.beam(dim, up(q, 14), up(q, 0.2), MOON, Opt.of("half", 0.4, "thick", 0.25, "life", 0.35, "alpha", 0.9));
                SkillFx.fx(dim, "rpg:shock_ring", up(q, 0.1), Opt.of("dir", Vec3.ZERO, "size", 1.6, "life", 0.35, "color", MOON, "alpha", 0.9));
            } else {
                dim.sendParticles(ParticleTypes.SNOWFLAKE, q.x, q.y + 0.8, q.z, 8, 0.8, 0.6, 0.8, 0.05);
                SkillFx.fx(dim, "rpg:shock_ring", up(q, 0.1), Opt.of("dir", Vec3.ZERO, "size", 1.4, "life", 0.35, "color", FROST, "alpha", 0.9));
            }
        }
        play(dim, r.moon() ? "block.beacon.deactivate" : "block.glass.break", c, 0.7, 1.4);
        play(dim, "random.explode", c, 1.2, 0.8);
        for (ServerPlayer p : fighters(u.enc)) {
            if (safeAt(r, c, p.position())) {
                C.safe++;
                continue;
            }
            C.hits++;
            if (BossKit.bossHit(u, p, d.num("damage"))) BossKit.addEffect(p, "slowness", (int) d.num("slow"), 1, true);
        }
    }

    // ------------------------------------------------------------ 싸움터: 낮 · 밤 하늘 · 별똥별 · 햇살

    static final class Stage {
        Vfx.Fx fx;
        long nextStar;
        boolean big;
        String shown;
    }

    static void stageTick(Bosses.Enc enc, BossMore.State s, Stage g, long now) {
        Obj d = s.d("stage");
        ServerLevel dim = enc.dim;
        Vec3 c = enc.center;
        String awake = BossSkoll.awake(enc);
        if (now % 10 == 0) {
            long sky = (long) d.num(awake.equals("sun") ? "day" : awake.equals("moon") ? "night" : "dusk");
            for (ServerPlayer p : fighters(enc)) BossSky.show(p, sky);
            g.shown = awake;
        }
        // 낮: 떠오르는 햇살 알갱이 · 밤 (황혼): 별똥별
        if (awake.equals("sun")) {
            if (now % 6 == 0) {
                for (ServerPlayer p : fighters(enc)) {
                    SkillFx.fx(dim, "rpg:ember", new Vec3(p.getX() + (random() - 0.5) * 12, c.y + 0.3, p.getZ() + (random() - 0.5) * 12), Opt.of("dir", new Vec3(0, 1, 0), "speed",
                            1.0 + random(), "size", 0.5, "life", 1.6, "color", g.big ? EMBER : SUN, "alpha", 0.9));
                }
            }
        } else if (now >= g.nextStar) {
            g.nextStar = now + (long) (g.big ? 14 + random() * 20 : 40 + random() * 50);
            shootingStar(dim, g, c, arenaR(enc));
        }
    }

    /** 별똥별: 하늘 높이 한쪽에서 비스듬히 떨어지며 꼬리 (작은 별들) */
    static void shootingStar(ServerLevel dim, Stage g, Vec3 c, double R) {
        double a = random() * TAU;
        double dist = R + 10 + random() * 30;
        Vec3 from = new Vec3(c.x + Math.cos(a) * dist, c.y + 34 + random() * 10, c.z + Math.sin(a) * dist);
        Vec3 dir = dirOf(a + Math.PI / 2 + (random() - 0.5) * 0.8);
        Vec3 to = new Vec3(from.x + dir.x * 26, from.y - 12, from.z + dir.z * 26);
        Vfx.Sprite head = g.fx.sprite("bm_star", from).size(2.6).color(new double[] {1.0, 0.95, 0.8}).play(g.fx.age(), 0, 4, 2, true);
        head.to(to, 0, 16);
        g.fx.on(g.fx.age() + 16, head::remove);
        for (int k = 1; k <= 4; k++) {
            int kk = k;
            g.fx.on(g.fx.age() + k * 2, () -> {
                Vfx.Sprite t = g.fx.sprite("bm_star", from).size(2.0 - kk * 0.35).color(new double[] {0.8, 0.9, 1.0}).alpha(0.75);
                t.to(to, 0, 16);
                g.fx.on(g.fx.age() + 16, t::remove);
            });
        }
    }

    // ------------------------------------------------------------ 시험

    /** 궤도: 해 · 달 자리 (가로 — 움직이는 중) · 닿은 수 · 폭발 틱 */
    public static List<Vec3> orbs(Bosses.Enc enc) {
        List<Vec3> out = new ArrayList<>();
        if (enc.more != null && enc.more.data instanceof Orbit O) for (Orb o : O.orbs) if (o.at != null) out.add(o.at);
        return out;
    }

    public static int contacts(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Orbit O ? O.contacts : 0;
    }

    public static long orbitEnd(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Orbit O ? O.end : -1;
    }

    /** 시계: 차례들 ([해, 달, 해 각, 달 각, 맞는 틱]) · 맞은 수 · 안전했던 수 */
    public static List<double[]> rounds(Bosses.Enc enc) {
        List<double[]> out = new ArrayList<>();
        if (enc.more != null && enc.more.data instanceof Clock C) {
            for (Round r : C.rounds) out.add(new double[] {r.sun() ? 1 : 0, r.moon() ? 1 : 0, r.sunAng(), r.moonAng(), r.hitAt()});
        }
        return out;
    }

    public static int clockHits(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Clock C ? C.hits : 0;
    }

    public static int clockSafe(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Clock C ? C.safe : 0;
    }

    public static boolean bigStage(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g && g.big;
    }

    public static String skyShown(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g ? g.shown : null;
    }
}
