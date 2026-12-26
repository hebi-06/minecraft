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
import static mmorpg.fabric.boss.BossMore.dirTo;
import static mmorpg.fabric.boss.BossMore.up;
import static mmorpg.fabric.boss.Bosses.step;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Obj;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-26 사막 전갈 · 바위 전갈 덧붙임 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘" — {@link BossMore}, 수치는 BOSSES.scorpions.more).
 * <ul>
 * <li>전갈자리 별비 (stars — 필드를 덮는 큰 광역기): 두 전갈이 집게 · 꼬리를 하늘로 세움 (새 동작 skyward) → 하늘이 밤으로 바뀌고 전갈자리 별 열셋이 하늘에 이어짐 →
 * 같은 모양이 땅에 비쳐 (별 = 원 · 별 사이 = 줄) 별이 떨어짐. 돌아간 · 뒤집힌 별자리가 잇따라 (2페이즈는 셋)</li>
 * <li>두 독의 중화 (venoms — 규칙 있는 기믹): 두 전갈이 독을 뿌림 (새 동작 spray) → 사람마다 사막의 노란 독 · 바위의 붉은 독. 다른 색끼리 붙거나 (곁 pair 칸) 다른 색 전갈
 * 곁에 가면 풀림 · 시간이 다 되면 터짐 (곁의 사람도 — 같은 색끼리 붙어 있으면 둘 다 터짐)</li>
 * <li>싸움터 (stage): 이글거리는 해 · 하늘을 도는 독수리 · 가장자리의 모래 회오리. 체력 절반 아래: 붉은 해 · 모래 바람</li>
 * </ul>
 */
public final class MoreScorpions implements BossMore.Add {
    static final double[] STAR = {1.0, 0.92, 0.6};
    static final double[] STARLINE = {1.0, 0.8, 0.35};
    static final double[] SANDV = {1.0, 0.86, 0.2};
    static final double[] ROCKV = {1.0, 0.25, 0.18};
    static final double[] SUN = {1.0, 0.86, 0.42};
    static final double[] SUN2 = {1.0, 0.36, 0.16};
    static final double[] CURE = {0.6, 1.0, 0.7};

    /** 전갈자리 (가로 x · 세로 y, −1 ~ 1): 머리 셋 (β δ π) · σ · 안타레스 · τ · ε · μ · ζ · η · θ · ι · κ · 꼬리 끝 독침 (λ 샤울라) */
    static final double[][] SCORPIUS = {{-0.55, 0.95}, {-0.25, 1.0}, {0.05, 0.92}, {-0.15, 0.58}, {-0.05, 0.32}, {0.05, 0.1}, {0.15, -0.12}, {0.2, -0.38},
            {0.12, -0.62}, {-0.08, -0.8}, {-0.35, -0.86}, {-0.6, -0.74}, {-0.7, -0.52}, {-0.6, -0.34}};
    /** 별 사이 줄 (차례 번호) */
    static final int[][] LINES = {{0, 1}, {1, 2}, {1, 3}, {3, 4}, {4, 5}, {5, 6}, {6, 7}, {7, 8}, {8, 9}, {9, 10}, {10, 11}, {11, 12}, {12, 13}};

    @Override
    public String key() {
        return "scorpions";
    }

    @Override
    public List<String> ids() {
        return List.of("stars", "venoms");
    }

    @Override
    public boolean forced() {
        return BossScorpions.forceNext != null;
    }

    @Override
    public boolean free(Bosses.Unit u, BossMore.State s) {
        BossScorpions.M m = BossScorpions.mem(u);
        if (m == null || s.data != null || mmorpg.fabric.Tasks.now() < m.bigUntil || m.burrow != null || m.venom != null || m.storm != null || m.sands != null
                || !m.buried.isEmpty())
            return false;
        // 다른 마리도 틀이 없을 때 (둘이 함께 하는 동작)
        for (Bosses.Unit o : u.enc.units) if (o.alive && o.cast != null && o != u) return false;
        return true;
    }

    @Override
    public int start(Bosses.Unit u, String id, BossMore.State s, long now, List<ServerPlayer> list) {
        return switch (id) {
            case "stars" -> stars(u, s, now);
            case "venoms" -> venoms(u, s, now);
            default -> 0;
        };
    }

    @Override
    public void tick(Bosses.Enc enc, BossMore.State s, long now) {
        if (s.data instanceof Venoms v) venomTick(enc, s, v, now);
        if (s.stage instanceof Stage g) stageTick(enc, s, g, now);
    }

    @Override
    public void end(Bosses.Enc enc, BossMore.State s) {
        s.data = null;
    }

    static List<Bosses.Unit> alive(Bosses.Enc enc) {
        List<Bosses.Unit> out = new ArrayList<>();
        for (Bosses.Unit o : enc.units) if (o.alive && o.boss != null && !o.boss.isRemoved()) out.add(o);
        return out;
    }

    /** 두 전갈 모두 (산 마리) 에 같은 틀 — 동작 · 붙잡기 */
    static void both(Bosses.Enc enc, String id, int length, String anim, Vec3 faceTo) {
        for (Bosses.Unit o : alive(enc)) {
            o.api.hold(o, true);
            if (faceTo != null) BossKit.teleport(o.boss, o.boss.position(), faceTo);
            o.api.anim(o, anim);
            o.api.cast(o, id, length, step(length - 1, (x, n) -> {
                x.api.hold(x, false);
                x.api.anim(x, "hiss");
            }));
        }
    }

    // ------------------------------------------------------------ 전갈자리 별비

    /** 별자리 하나 (필드에 비친 별 자리 · 줄) */
    record Sky(List<Vec3> stars, List<int[]> lines) {}

    /** 진행 중인 별비 (별자리 차례) */
    static final class StarRain {
        final List<Sky> skies = new ArrayList<>();
    }

    // ------------------------------------------------------------ 시험

    /** 진행 중인 별비의 첫 별자리 별 자리 (없으면 빈 목록) */
    public static List<Vec3> firstStars(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof StarRain r && !r.skies.isEmpty() ? List.copyOf(r.skies.get(0).stars()) : List.of();
    }

    /** 첫 별자리의 줄 (별 번호 짝) */
    public static List<int[]> lines() {
        List<int[]> out = new ArrayList<>();
        for (int[] l : LINES) out.add(l.clone());
        return out;
    }

    /** 아직 풀리지도 터지지도 않은 독 표식 수 */
    public static int marked(Bosses.Enc enc) {
        if (enc.more == null || !(enc.more.data instanceof Venoms v)) return 0;
        int n = 0;
        for (Mark m : v.marks) if (!m.done) n++;
        return n;
    }

    /** 싸움터의 해가 있는지 */
    public static boolean sun(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g && g.sun != null;
    }

    static Sky constellation(Vec3 c, double scale, double rot, boolean mirror) {
        List<Vec3> out = new ArrayList<>();
        double cs = Math.cos(rot);
        double sn = Math.sin(rot);
        for (double[] p : SCORPIUS) {
            double x = (mirror ? -p[0] : p[0]) * scale;
            double z = -p[1] * scale;
            out.add(new Vec3(c.x + x * cs - z * sn, c.y, c.z + x * sn + z * cs));
        }
        List<int[]> ls = new ArrayList<>();
        for (int[] l : LINES) ls.add(l);
        return new Sky(out, ls);
    }

    int stars(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        Obj d = s.d("stars");
        Vec3 c = enc.center;
        double R = arenaR(u);
        int casts = s.phase2 ? 3 : 2;
        int show = (int) d.num("show");
        int windup = (int) d.num("windup");
        int gap = (int) d.num("gap");
        int total = (int) d.num("dusk") + (casts - 1) * gap + show + windup + 30;
        double scale = R * d.num("scale");
        BossScorpions.M m = BossScorpions.mem(u);
        if (m != null) m.bigUntil = Math.max(m.bigUntil, now + total + 40);
        Vfx.Fx fx = BossMore.fx(s, c, total + 40);
        both(enc, "more_stars", total, "skyward", null);
        sound(u, snd(u, "roar"), c, 1.3, 1.2);
        play(enc.dim, "mob.spider.say", c, 0.5, 1.4);
        BossMore.explain(u, "stars", "§e[보스] 전갈자리 별비: §f하늘의 전갈자리가 땅에 비칩니다 — §e별 자리 (원)§f과 §e별 사이 줄§f에 별이 떨어져요. 별자리가 돌아가며 잇따라 내려옵니다");
        // 밤이 내림 (싸움터 둘레 사람에게만 — 별이 보이게)
        if (s.stage instanceof Stage g) g.nightUntil = now + total;
        double rot0 = random() * TAU;
        int dusk = (int) d.num("dusk");
        StarRain rain = new StarRain();
        s.data = rain;
        for (int k = 0; k < casts; k++) {
            int at = dusk + k * gap;
            double rot = rot0 + k * Math.PI / 2 + (random() - 0.5) * 0.4;
            boolean mirror = k % 2 == 1;
            Sky sky = constellation(c, scale, rot, mirror);
            rain.skies.add(sky);
            BossMore.later(u, at, (x, n) -> skyShow(x, s, fx, sky, d, show, windup));
        }
        BossMore.later(u, total, (x, n) -> {
            if (s.data == rain) s.data = null;
        });
        return total;
    }

    /** 하늘에 별이 하나씩 켜지고 줄로 이어짐 → 땅에 예고 → 별이 떨어짐 */
    static void skyShow(Bosses.Unit u, BossMore.State s, Vfx.Fx fx, Sky sky, Obj d, int show, int windup) {
        ServerLevel dim = u.dim;
        double h = d.num("height");
        double radius = d.num("radius");
        double width = d.num("width");
        int n = sky.stars().size();
        List<Vfx.Sprite> sprites = new ArrayList<>();
        int age0 = fx.age();
        for (int i = 0; i < n; i++) {
            Vec3 g = sky.stars().get(i);
            Vec3 at = up(g, h);
            int ii = i;
            int on = age0 + i * show / n;
            fx.on(on, () -> {
                Vfx.Sprite sp = fx.sprite("bm_star", at).size(ii == 4 ? 4.2 : 2.8).color(ii == 4 ? new double[] {1.0, 0.45, 0.3} : STAR).play(fx.age(), 0, 4, 3, true);
                sprites.add(sp);
                play(dim, "block.amethyst_block.resonate", at, 1.2 + ii * 0.05, 0.8);
            });
        }
        // 별 사이 줄 (하늘) — 예고 · 떨어짐 · 맞음은 엔진 틱으로 (효과는 보는 사람이 없으면 흐르지 않음 — CI 51921165857 시험: 별이 떨어지지 않음)
        BossMore.later(u, show, (x, nn) -> {
            double life = (windup + 6) / 20.0;
            for (int[] l : sky.lines()) {
                Vec3 a = up(sky.stars().get(l[0]), h);
                Vec3 b = up(sky.stars().get(l[1]), h);
                SkillFx.beam(dim, a, b, STARLINE, Opt.of("half", 0.2, "thick", 0.12, "life", life, "alpha", 0.85));
            }
            // 땅에 비친 별자리
            for (int i = 0; i < n; i++) disc(dim, sky.stars().get(i), radius, windup, STAR);
            for (int[] l : sky.lines()) BossKit.lineMarks(dim, sky.stars().get(l[0]), sky.stars().get(l[1]), width, windup, STARLINE);
            play(dim, "block.beacon.activate", u.enc.center, 1.6, 1.2);
        });
        // 별이 떨어짐 (하늘 → 땅)
        BossMore.later(u, show + windup - 4, (x, nn) -> {
            for (int i = 0; i < n; i++) {
                Vec3 g = sky.stars().get(i);
                SkillFx.beam(dim, up(g, h), up(g, 0.2), STAR, Opt.of("half", 0.5, "thick", 0.3, "life", 0.3, "alpha", 0.95));
            }
        });
        BossMore.later(u, show + windup, (x, nn) -> {
            for (Vfx.Sprite sp : sprites) sp.fade(fx.age(), 6);
            strike(x, s, sky, d);
        });
    }

    static void strike(Bosses.Unit u, BossMore.State s, Sky sky, Obj d) {
        ServerLevel dim = u.dim;
        double radius = d.num("radius");
        double width = d.num("width");
        for (Vec3 g : sky.stars()) {
            dim.sendParticles(ParticleTypes.END_ROD, g.x, g.y + 0.5, g.z, 14, radius * 0.4, 0.4, radius * 0.4, 0.06);
            dim.sendParticles(ParticleTypes.EXPLOSION, g.x, g.y + 0.6, g.z, 1, 0, 0, 0, 0);
            SkillFx.fx(dim, "rpg:shock_ring", up(g, 0.1), Opt.of("dir", Vec3.ZERO, "size", radius, "life", 0.45, "color", STAR, "alpha", 0.9));
        }
        for (int[] l : sky.lines()) {
            Vec3 a = sky.stars().get(l[0]);
            Vec3 b = sky.stars().get(l[1]);
            for (int k = 0; k <= 6; k++) {
                double t = k / 6.0;
                dim.sendParticles(ParticleTypes.ELECTRIC_SPARK, a.x + (b.x - a.x) * t, a.y + 0.3, a.z + (b.z - a.z) * t, 2, 0.3, 0.2, 0.3, 0.05);
            }
            SkillFx.beam(dim, up(a, 0.25), up(b, 0.25), STARLINE, Opt.of("half", width * 0.5, "thick", 0.2, "life", 0.4, "alpha", 0.95));
        }
        play(dim, "random.explode", u.enc.center, 1.4, 1.0);
        play(dim, "block.amethyst_block.break", u.enc.center, 0.8, 1.6);
        // 때리는 마리: 살아 있는 전갈 (싸움 자체 — 시험 force 가 넘긴 enc — 로는 맞지 않음: CI 51925231082 별 시험 0 피해)
        Bosses.Unit from = hitter(u.enc, u);
        for (ServerPlayer p : fighters(u.enc)) {
            boolean in = false;
            for (Vec3 g : sky.stars()) if (hdist(p.position(), g) <= radius) in = true;
            if (!in) for (int[] l : sky.lines()) if (BossKit.nearSegment(p.position(), sky.stars().get(l[0]), sky.stars().get(l[1]), width / 2 + 0.3)) in = true;
            if (!in) continue;
            if (BossKit.bossHit(from, p, d.num("damage"))) BossKit.addEffect(p, "poison", (int) d.num("poison"), 0, true);
        }
    }

    /** 피해를 주는 마리: u 가 살아 있는 전갈이면 u, 아니면 사막 전갈 → 첫 마리 */
    static Bosses.Unit hitter(Bosses.Enc enc, Bosses.Unit u) {
        if (u != enc && u.alive && enc.units.contains(u)) return u;
        Bosses.Unit d = BossScorpions.desert(enc);
        if (d != null && d.alive) return d;
        for (Bosses.Unit x : enc.units) if (x.alive) return x;
        return enc.units.isEmpty() ? u : enc.units.get(0);
    }

    // ------------------------------------------------------------ 두 독의 중화

    static final class Mark {
        final ServerPlayer p;
        final boolean sand;
        Vfx.Sprite icon;
        long until;
        boolean done;
        int shown = -1;

        Mark(ServerPlayer p, boolean sand) {
            this.p = p;
            this.sand = sand;
        }
    }

    static final class Venoms {
        final Vfx.Fx fx;
        final List<Mark> marks = new ArrayList<>();
        long landAt;
        long end;

        Venoms(Vfx.Fx fx) {
            this.fx = fx;
        }
    }

    int venoms(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        List<ServerPlayer> who = fighters(enc);
        if (who.isEmpty()) return 0;
        Obj d = s.d("venoms");
        Bosses.Unit desert = BossScorpions.desert(enc);
        Bosses.Unit rock = BossScorpions.rock(enc);
        boolean dOk = desert != null && desert.alive;
        boolean rOk = rock != null && rock.alive;
        int time = (int) d.num(s.phase2 ? "time2" : "time");
        int fly = (int) d.num("fly");
        int spray = (int) d.num("spray");
        Vfx.Fx fx = BossMore.fx(s, enc.center, spray + fly + time + 60);
        Venoms V = new Venoms(fx);
        // 사람을 둘레 각으로 늘어놓고 번갈아 (두 전갈이 살아 있으면) — 한 마리만 남았으면 그 마리가 풀 수 있는 색만
        List<ServerPlayer> order = new ArrayList<>(who);
        Vec3 c = enc.center;
        order.sort((a, b) -> Double.compare(Math.atan2(a.getZ() - c.z, a.getX() - c.x), Math.atan2(b.getZ() - c.z, b.getX() - c.x)));
        int flip = random() < 0.5 ? 0 : 1;
        for (int i = 0; i < order.size(); i++) {
            boolean sand = dOk && rOk ? (i + flip) % 2 == 0 : rOk;
            V.marks.add(new Mark(order.get(i), sand));
        }
        V.landAt = now + spray + fly;
        V.end = V.landAt + time + 40;
        s.data = V;
        BossScorpions.M m = BossScorpions.mem(u);
        if (m != null) m.bigUntil = Math.max(m.bigUntil, V.end);
        both(enc, "more_venoms", spray + 14, "spray", centroid(who, c));
        play(enc.dim, "mob.spider.say", c, 0.7, 1.4);
        BossMore.explain(u, "venoms", "§6[보스] 두 독의 중화: §e노란 독§f과 §c붉은 독§f은 서로 붙으면 풀립니다 (다른 색 전갈 곁도) — 같은 색끼리 붙어 있으면 함께 터져요");
        // 꼬리에서 날아가는 독 방울
        BossMore.later(u, spray, (x, n) -> {
            for (Mark mk : V.marks) {
                Bosses.Unit from = mk.sand ? (dOk ? desert : rock) : (rOk ? rock : desert);
                Vec3 a = from != null && from.boss != null ? from.boss.position().add(0, 3, 0) : up(c, 3);
                Vfx.Sprite sp = fx.sprite("bm_drop", a).size(1.2).color(mk.sand ? SANDV : ROCKV);
                sp.to(head(mk.p), 1.2, fly);
                mk.icon = sp;
                play(x.dim, "mob.llama.spit", a, mk.sand ? 1.2 : 0.8, 1.0);
            }
        });
        BossMore.later(u, spray + fly, (x, n) -> {
            for (Mark mk : V.marks) {
                mk.until = n + time;
                x.dim.sendParticles(ParticleTypes.ITEM_SLIME, mk.p.getX(), mk.p.getY() + 1.8, mk.p.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
            }
        });
        return spray + fly + time;
    }

    static Vec3 head(ServerPlayer p) {
        return new Vec3(p.getX(), p.getY() + 2.55, p.getZ());
    }

    static Vec3 centroid(List<ServerPlayer> ps, Vec3 c) {
        return BossMore.centroid(ps, c);
    }

    static void venomTick(Bosses.Enc enc, BossMore.State s, Venoms V, long now) {
        if (now < V.landAt) return;
        Obj d = s.d("venoms");
        ServerLevel dim = enc.dim;
        double pair = d.num("pair");
        double near = d.num("near");
        Bosses.Unit desert = BossScorpions.desert(enc);
        Bosses.Unit rock = BossScorpions.rock(enc);
        boolean any = false;
        for (Mark mk : V.marks) {
            if (mk.done) continue;
            if (mk.p.isRemoved() || !mk.p.isAlive() || !BossKit.okTarget(mk.p)) {
                cure(enc, mk, false);
                continue;
            }
            any = true;
            if (mk.icon != null) mk.icon.to(head(mk.p), 0, 1);
            // 다른 색 사람 · 다른 색 전갈 곁이면 풀림
            boolean cured = false;
            for (Mark o : V.marks) {
                if (o == mk || o.done || o.sand == mk.sand) continue;
                if (hdist(o.p.position(), mk.p.position()) <= pair && Math.abs(o.p.getY() - mk.p.getY()) < 2.5) {
                    cure(enc, o, true);
                    cured = true;
                    break;
                }
            }
            Bosses.Unit other = mk.sand ? rock : desert;
            if (!cured && other != null && other.alive && other.boss != null) {
                double half = BossKit.bossSize(other.def).half();
                if (hdist(other.boss.position(), mk.p.position()) <= half + near) cured = true;
            }
            if (cured) {
                cure(enc, mk, true);
                continue;
            }
            long left = mk.until - now;
            if (now % 8 == 0) disc(dim, mk.p.position(), left < 40 ? d.num("blast") : 0.9, 9, mk.sand ? SANDV : ROCKV, Opt.of("fill", false, "alpha", 0.8));
            if (now % 3 == 0) dim.sendParticles(mk.sand ? ParticleTypes.WAX_ON : ParticleTypes.LAVA, mk.p.getX(), mk.p.getY() + 1.2, mk.p.getZ(), 2, 0.3, 0.5, 0.3, 0.01);
            int sec = (int) Math.ceil(left / 20.0);
            if (sec <= 3 && sec >= 1 && sec != mk.shown) {
                mk.shown = sec;
                BossMore.count(enc, mk.p, sec, mk.sand ? "§e" : "§c");
                if (mk.icon != null) mk.icon.frame(sec % 2);
            }
            if (left <= 0) burst(enc, s, V, mk);
        }
        if (!any && now > V.landAt + 4) {
            V.fx.end();
            if (s.data == V) s.data = null;
        } else if (now > V.end + 200) {
            V.fx.end();
            s.data = null;
        }
    }

    static void cure(Bosses.Enc enc, Mark mk, boolean fx) {
        mk.done = true;
        if (mk.icon != null) mk.icon.remove();
        mk.icon = null;
        if (!fx) return;
        enc.dim.sendParticles(ParticleTypes.HAPPY_VILLAGER, mk.p.getX(), mk.p.getY() + 1.6, mk.p.getZ(), 12, 0.4, 0.5, 0.4, 0.05);
        enc.dim.sendParticles(ParticleTypes.END_ROD, mk.p.getX(), mk.p.getY() + 1.2, mk.p.getZ(), 8, 0.3, 0.5, 0.3, 0.04);
        play(enc.dim, "random.fizz", mk.p.position(), 1.4, 0.9);
        SkillFx.fx(enc.dim, "rpg:shock_ring", up(mk.p.position(), 0.1), Opt.of("dir", Vec3.ZERO, "size", 1.6, "life", 0.35, "color", CURE, "alpha", 0.9));
    }

    static void burst(Bosses.Enc enc, BossMore.State s, Venoms V, Mark mk) {
        Obj d = s.d("venoms");
        mk.done = true;
        if (mk.icon != null) mk.icon.remove();
        mk.icon = null;
        Vec3 at = mk.p.position();
        double R = d.num("blast");
        ServerLevel dim = enc.dim;
        play(dim, "random.explode", at, mk.sand ? 1.3 : 0.9, 1.2);
        dim.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 1, at.z, 1, 0, 0, 0, 0);
        dim.sendParticles(mk.sand ? ParticleTypes.WAX_ON : ParticleTypes.LAVA, at.x, at.y + 1, at.z, 40, R * 0.4, 0.6, R * 0.4, 0.1);
        SkillFx.fx(dim, "rpg:shock_ring", up(at, 0.1), Opt.of("dir", Vec3.ZERO, "size", R, "life", 0.45, "color", mk.sand ? SANDV : ROCKV, "alpha", 0.95));
        Bosses.Unit from = hitter(enc, enc);
        for (ServerPlayer p : fighters(enc)) {
            if (hdist(p.position(), at) > R || Math.abs(p.getY() - at.y) > 3) continue;
            if (BossKit.bossHit(from, p, d.num("damage"))) BossKit.addEffect(p, "poison", (int) d.num("poison"), 0, true);
        }
    }

    // ------------------------------------------------------------ 싸움터

    static final class Stage {
        Vfx.Fx fx;
        Vfx.Sprite sun;
        Vec3 sunAt;
        double sunSize;
        final List<Vfx.Sprite> birds = new ArrayList<>();
        final List<double[]> orbit = new ArrayList<>();
        long nightUntil;
        long redFrom = -1;
        /** 2026-12-26 밤 동안 해를 숨김 (CI 51925231082 영상: 별비 밤하늘에 해가 떠 있었음) */
        boolean sunHidden;
    }

    @Override
    public void stageStart(Bosses.Enc enc, BossMore.State s) {
        Obj d = s.cfg.objOrNull("stage");
        if (d == null) return;
        Stage G = new Stage();
        s.stage = G;
        Vec3 c = enc.center;
        Vec3 toward = enc.starter != null && !enc.starter.isRemoved() && hdist(enc.starter.position(), c) > 2 ? dirTo(enc.starter.position(), c) : new Vec3(0, 0, -1);
        G.sunAt = new Vec3(c.x + toward.x * d.num("sunDist"), c.y + d.num("sunHeight"), c.z + toward.z * d.num("sunDist"));
        G.sunSize = d.num("sunSize");
        G.fx = BossMore.fx(s, c, 20 * 60 * 30);
        G.sun = G.fx.sprite("bm_sun", G.sunAt).size(G.sunSize).color(SUN).play(0, 0, 2, 10, true);
        int n = (int) d.num("vultures");
        for (int i = 0; i < n; i++) {
            double ph = i * TAU / n + random() * 0.5;
            double r = d.num("ring") * (0.7 + random() * 0.5);
            double h = d.num("birdHeight") + random() * 5;
            double sp = (0.012 + random() * 0.008) * (i % 2 == 0 ? 1 : -1);
            G.orbit.add(new double[] {ph, r, h, sp});
            G.birds.add(G.fx.sprite("bm_vulture", up(c, h)).size(2.0 + random() * 0.8).play(i, 0, 4, 4, true));
        }
    }

    @Override
    public void stagePhase(Bosses.Enc enc, BossMore.State s) {
        if (!(s.stage instanceof Stage G)) return;
        G.redFrom = mmorpg.fabric.Tasks.now();
        play(enc.dim, "mob.ravager.roar", enc.center, 1.2, 0.8);
    }

    static void stageTick(Bosses.Enc enc, BossMore.State s, Stage G, long now) {
        Obj d = s.cfg.objOrNull("stage");
        if (d == null) return;
        Vec3 c = enc.center;
        // 전갈자리 동안 밤
        if (now < G.nightUntil && now % 10 == 0) for (ServerPlayer p : BossKit.audience(enc)) BossSky.show(p, 18000);
        boolean night = now < G.nightUntil;
        if (night != G.sunHidden && G.sun != null) {
            G.sunHidden = night;
            G.sun.alpha(night ? 0.0 : 1.0);
        }
        if (G.redFrom >= 0 && now - G.redFrom <= 60 && now % 2 == 0) G.sun.color(Vfx.mix(SUN, SUN2, (now - G.redFrom) / 60.0));
        // 독수리
        if (now % 2 == 0) {
            for (int i = 0; i < G.birds.size(); i++) {
                double[] o = G.orbit.get(i);
                o[0] += o[3] * 2;
                double h = o[2] - (s.phase2 ? 5 : 0);
                G.birds.get(i).to(new Vec3(c.x + Math.cos(o[0]) * o[1], c.y + h, c.z + Math.sin(o[0]) * o[1]), 0, 2);
            }
        }
        double R = arenaR(enc);
        // 가장자리 모래 회오리 (가끔)
        if (now % 40 == 0) {
            double a = random() * TAU;
            Vec3 at = add(c, dirOf(a), R * (0.75 + random() * 0.2));
            for (int k = 0; k < 18; k++) {
                double h = k * 0.35;
                double aa = k * 0.9;
                enc.dim.sendParticles(ParticleTypes.POOF, at.x + Math.cos(aa) * (0.3 + h * 0.15), at.y + h, at.z + Math.sin(aa) * (0.3 + h * 0.15), 1, 0.05, 0.05, 0.05, 0.01);
            }
        }
        // 2페이즈: 모래 바람 (가로로 흐르는 모래)
        if (s.phase2 && now % 2 == 0) {
            for (int k = 0; k < 4; k++) {
                double x = (random() * 2 - 1) * R;
                double z = (random() * 2 - 1) * R;
                enc.dim.sendParticles(ParticleTypes.WHITE_ASH, c.x + x, c.y + 0.5 + random() * 3, c.z + z, 0, 1.0, 0.0, 0.2, 0.4);
            }
        }
    }
}
