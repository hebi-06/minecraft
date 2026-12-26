package mmorpg.fabric.boss;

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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Js;
import mmorpg.core.Obj;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.Status;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-26 요르문간드 덧붙임 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘" — {@link BossMore}, 수치는 BOSSES.jormungandr.more).
 * <ul>
 * <li>세계뱀의 낙하 (fall — 필드를 덮는 큰 광역기): 해자에서 몸을 높이 세움 (새 동작 tower — 섬을 내려다봄) → 섬을 가로지르는 넓은 붉은 띠 예고 → 앞으로 무너지듯
 * 섬 위로 쓰러짐 (새 동작 fall — 머리가 띠를 따라 빠르게 · 지나간 자리 맞음 + 침묵) → 띠에 독 웅덩이가 남음. 2페이즈: 해자로 돌아가 한 번 더 (다른 띠)</li>
 * <li>독니의 사슬 (chains — 규칙 있는 기믹): 독을 토해 (spew) 두 사람씩 독 사슬로 묶음 (홀수면 남은 한 사람은 요르문간드의 머리와). 사슬은 snap 칸 넘게 떨어지면 끊어짐 —
 * 묶인 동안 조금씩 독 피해 · 사슬을 가로지르는 다른 사람도 다침 · 시간이 다 되면 두 끝이 터짐. 2페이즈: 더 멀리 떨어져야 끊어지고 사슬이 서로를 끌어당김</li>
 * <li>싸움터 (stage): 해 질 녘 · 수평선 바다에서 솟았다 잠기는 세계뱀의 똬리 (bm_coil) · 해자 위 독 안개. 체력 절반 아래: 더 어두운 하늘 · 똬리가 크게 다가옴 · 독비</li>
 * </ul>
 */
public final class MoreJormungandr implements BossMore.Add {
    static final double[] LANE = {1.0, 0.24, 0.16};
    static final double[] VENOM = BossJormungandr.VENOM;
    static final double[] TENSE = {1.0, 0.86, 0.2};
    static final double[] SNAP = {1.0, 0.3, 0.2};

    @Override
    public String key() {
        return "jormungandr";
    }

    @Override
    public List<String> ids() {
        return List.of("fall", "chains");
    }

    @Override
    public boolean forced() {
        return BossJormungandr.forceNext != null;
    }

    @Override
    public boolean free(Bosses.Unit u, BossMore.State s) {
        BossJormungandr.M m = BossJormungandr.mem(u);
        long now = Tasks.now();
        return m != null && s.data == null && m.flood == null && !m.floodDash && m.venom == null && m.ring == null && m.geyser == null && m.bridge == null
                && !m.swim.charging && now >= m.bigUntil;
    }

    @Override
    public int start(Bosses.Unit u, String id, BossMore.State s, long now, List<ServerPlayer> list) {
        return switch (id) {
            case "fall" -> fall(u, s, now);
            case "chains" -> chains(u, s, now);
            default -> 0;
        };
    }

    @Override
    public void stageStart(Bosses.Enc enc, BossMore.State s) {
        Stage g = new Stage();
        s.stage = g;
        g.fx = BossMore.fx(s, enc.center, 20 * 60 * 15);
        double a0 = random() * TAU;
        int n = (int) s.d("stage").num("coils");
        for (int i = 0; i < n; i++) g.coils.add(new Coil(a0 + i * TAU / n + (random() - 0.5) * 0.4, Tasks.now() + 20 + i * 45L));
    }

    @Override
    public void stagePhase(Bosses.Enc enc, BossMore.State s) {
        if (s.stage instanceof Stage g) {
            g.big = true;
            sound(enc, snd(enc, "roar"), enc.center, 0.6, 1.5);
        }
    }

    @Override
    public void tick(Bosses.Enc enc, BossMore.State s, long now) {
        if (s.data instanceof Fall F) fallTick(enc, s, F, now);
        if (s.data instanceof Chains C) chainTick(enc, s, C, now);
        if (s.stage instanceof Stage g) stageTick(enc, s, g, now);
    }

    @Override
    public void end(Bosses.Enc enc, BossMore.State s) {
        BossJormungandr.M m = BossJormungandr.mem(enc);
        if (s.data instanceof Fall && m != null) {
            m.swim.charging = false;
            m.swim.surface = false;
        }
        s.data = null;
    }

    static Vec3 chest(ServerPlayer p) {
        return new Vec3(p.getX(), p.getY() + 1.1, p.getZ());
    }

    // ------------------------------------------------------------ 세계뱀의 낙하

    record Pool(Vec3 a, Vec3 b, double width, long until) {}

    static final class Fall {
        final Vfx.Fx fx;
        final int falls;
        int i = -1;
        BossJormungandr.Lane ln;
        Vec3 to;
        long dashAt;
        int n;
        long endAt;
        /** 해자로 돌아가 도는 동안 (2페이즈 — 다음 낙하까지) */
        long swimUntil;
        long nextAt;
        final Set<UUID> hit = new HashSet<>();
        final List<Pool> pools = new ArrayList<>();
        final List<Vec3[]> lanes = new ArrayList<>();
        int fallen;

        Fall(Vfx.Fx fx, int falls) {
            this.fx = fx;
            this.falls = falls;
        }
    }

    int fall(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        Obj d = s.d("fall");
        BossJormungandr.M m = BossJormungandr.mem(u);
        if (m == null || fighters(enc).isEmpty()) return 0;
        double R = arenaR(u);
        int falls = s.phase2 ? 2 : 1;
        double speed = d.num("speed");
        int travel = (int) Math.ceil(2 * R / speed) + 30;
        int total = (int) (d.num("windup") + (falls - 1) * (d.num("windup2") + d.num("swim")) + falls * travel + 40);
        Fall F = new Fall(BossMore.fx(s, enc.center, total + 40), falls);
        if (!begin(u, s, F, now)) return 0;
        s.data = F;
        m.bigUntil = Math.max(m.bigUntil, now + total + 30);
        u.meleeAt = Math.max(u.meleeAt, now + total);
        u.farAt = Math.max(u.farAt, now + total);
        u.api.cast(u, "more_fall", total, step(total - 1, (x, n) -> {}));
        BossMore.explain(u, "fall", "§4[보스] 세계뱀의 낙하: §f요르문간드가 몸을 높이 세웠다가 섬을 가로질러 쓰러집니다 — §c붉은 띠§f 밖으로 비키세요 (띠에는 독 웅덩이가 남음)"
                + (s.phase2 ? " §7(해자로 돌아가 한 번 더)" : ""));
        BossMore.later(u, total, (x, n) -> {
            if (s.data == F) s.data = null;
        });
        return total;
    }

    /** 낙하 하나를 시작 (솟구침 · 예고): 목뿌리에서 섬 가운데 쪽 (둘째는 옆으로 비켜) 으로 띠 */
    static boolean begin(Bosses.Unit u, BossMore.State s, Fall F, long now) {
        Obj d = s.d("fall");
        Vec3 c = u.enc.center;
        Vec3 piv = BossJormungandr.pivotOf(u);
        double neck = BossJormungandr.swimDef(u).num("neck");
        F.i++;
        Vec3 aim = c;
        if (F.i > 0) aim = add(c, rightOf(dirTo(piv, c)), (random() < 0.5 ? -1 : 1) * arenaR(u) * 0.22);
        Vec3 dir = dirTo(piv, aim);
        BossJormungandr.Lane ln = BossJormungandr.lane(u, new Vec3(piv.x + dir.x * neck, c.y, piv.z + dir.z * neck), dir);
        if (ln.L() < 8) return false;
        F.ln = ln;
        F.to = new Vec3(ln.from().x + dir.x * ln.L(), ln.from().y, ln.from().z + dir.z * ln.L());
        F.hit.clear();
        int windup = (int) d.num(F.i == 0 ? "windup" : "windup2");
        F.dashAt = now + windup;
        F.n = (int) Math.ceil(ln.L() / d.num("speed"));
        F.endAt = F.dashAt + F.n;
        F.lanes.add(new Vec3[] {ln.from(), F.to});
        u.api.face(u, dir);
        u.api.anim(u, "tower");
        sound(u, snd(u, "roar"), BossJormungandr.headAt(u), 0.6, 1.6);
        play(u.dim, "mob.enderdragon.growl", BossJormungandr.headAt(u), 0.5, 1.4);
        double w = d.num("width");
        BossKit.lineMarks(u.dim, ln.from(), F.to, w, windup + 4, LANE);
        BossKit.lineMarks(u.dim, ln.from(), F.to, w * 0.45, windup + 4, VENOM);
        // 쳐든 몸 둘레 물보라 · 해자의 물이 빨려 오름
        Vec3 hd = BossJormungandr.headAt(u);
        BossJormungandr.splash(u.dim, BossJormungandr.floorAt(u, piv.x, piv.z), 3.0, BossJormungandr.FOAM, 0.8);
        u.dim.sendParticles(ParticleTypes.SPLASH, hd.x, hd.y, hd.z, 40, 1.5, 3.0, 1.5, 0.3);
        // 영상: 찍는 사람이 띠 옆으로 비킴
        if (s.filmHome != null) {
            for (ServerPlayer p : fighters(u.enc)) {
                if (!BossKit.nearSegment(p.position(), ln.from(), F.to, w / 2 + 3)) continue;
                Vec3 side = rightOf(dir);
                double sg = (p.getX() - ln.from().x) * side.x + (p.getZ() - ln.from().z) * side.z >= 0 ? 1 : -1;
                MoreKraken.glide(u, s, p, add(p.position(), side, sg * (w / 2 + 4.5)), Math.max(8, windup - 12));
            }
        }
        return true;
    }

    static void fallTick(Bosses.Enc enc, BossMore.State s, Fall F, long now) {
        Obj d = s.d("fall");
        Bosses.Unit u = enc.units.isEmpty() ? enc : enc.units.get(0);
        BossJormungandr.M m = BossJormungandr.mem(u);
        if (m == null) return;
        BossJormungandr.Swim sw = m.swim;
        ServerLevel dim = enc.dim;
        // 독 웅덩이
        if (now % (long) d.num("poolEvery") == 0) {
            for (Pool P : F.pools) {
                if (now >= P.until()) continue;
                for (ServerPlayer p : fighters(enc)) {
                    if (!BossKit.nearSegment(p.position(), P.a(), P.b(), P.width() / 2) || Math.abs(p.getY() - P.a().y) > 2.5) continue;
                    if (BossKit.bossHit(u, p, d.num("poolDamage"))) BossKit.addEffect(p, "poison", (int) d.num("poison"), 0, true);
                }
                for (int k = 0; k < 3; k++) {
                    double t = random();
                    Vec3 q = new Vec3(P.a().x + (P.b().x - P.a().x) * t, P.a().y, P.a().z + (P.b().z - P.a().z) * t);
                    BossJormungandr.mist(dim, q, 1.4, VENOM, 0.6);
                }
            }
            F.pools.removeIf(P -> now >= P.until());
        }
        // 해자로 돌아가 도는 동안 (다음 낙하 전): 모듈 대신 헤엄
        if (F.swimUntil > 0 && now < F.swimUntil) {
            BossJormungandr.swimTick(u, now);
            return;
        }
        if (F.nextAt > 0 && now >= F.nextAt) {
            F.nextAt = 0;
            F.swimUntil = 0;
            if (!begin(u, s, F, now)) {
                F.i = F.falls;
                return;
            }
        }
        if (F.ln == null || now < F.dashAt || now > F.endAt + 30) return;
        BossJormungandr.Lane ln = F.ln;
        int k = (int) (now - F.dashAt);
        if (k == 0) {
            u.api.anim(u, "fall");
            play(dim, "item.trident.riptide_1", ln.from(), 0.5, 1.4);
            play(dim, "mob.enderdragon.flap", ln.from(), 0.5, 1.6);
        }
        if (k <= F.n) {
            double speed = d.num("speed");
            double s0 = Math.max(0, (k - 1) * speed);
            double s1 = Math.min(ln.L(), k * speed);
            Vec3 at = new Vec3(ln.from().x + ln.dir().x * s1, ln.from().y, ln.from().z + ln.dir().z * s1);
            sw.charging = k < F.n;
            sw.onCircle = false;
            sw.surface = true;
            BossJormungandr.setHead(u, at, angOf(ln.dir()));
            sw.tailTo = angOf(ln.dir()) + Math.PI;
            sw.curveTo = 0;
            if (k % 2 == 0) {
                if (BossJormungandr.overMoat(u, at)) BossJormungandr.splash(dim, at, 2.0, BossJormungandr.FOAM, 0.5);
                else BossJormungandr.mist(dim, at, 2.0, BossJormungandr.DUST, 0.5);
            }
            double w = d.num("width");
            Vec3 side = rightOf(ln.dir());
            for (ServerPlayer p : fighters(enc)) {
                if (F.hit.contains(p.getUUID()) || Math.abs(p.getY() - ln.from().y) > 4) continue;
                double rx = p.getX() - ln.from().x;
                double rz = p.getZ() - ln.from().z;
                double t = rx * ln.dir().x + rz * ln.dir().z;
                if (t <= s0 - 1.0 || t > s1 + 1.0) continue;
                double lat = rx * side.x + rz * side.z;
                if (Math.abs(lat) > w / 2 + 0.3) continue;
                F.hit.add(p.getUUID());
                double sg = lat >= 0 ? 1 : -1;
                double[] kk = BossJormungandr.keepIn(u, p, side.x * sg * d.num("knock"), side.z * sg * d.num("knock"));
                boolean landed = BossKit.bossHit(u, p, d.num("damage"), Opt.of("knock", BossKit.knock(kk[0], kk[1], 0.5)));
                BossJormungandr.calm(u, p);
                if (landed) Status.silence(p, (int) d.num("silence"));
            }
            if (k == F.n) impact(u, s, F, d, now);
        }
        // 쓰러진 몸이 잠시 섬 위에 → 해자로
        if (now == F.endAt + 14) {
            sw.surface = false;
            BossJormungandr.dashEnd(u);
            F.fallen++;
            if (F.i + 1 < F.falls) {
                F.swimUntil = now + (long) d.num("swim");
                F.nextAt = F.swimUntil;
            } else {
                // 마지막 낙하: 틀을 줄여 바로 다시 헤엄 (기다리지 않게)
                u.api.cast(u, "more_fall", 6, step(5, (x, n) -> {}));
                s.busyUntil = Math.min(s.busyUntil, now + 6 + (long) s.cfg.numOr("gap", 60));
            }
        }
    }

    /** 몸이 섬에 떨어짐: 띠를 따라 충격 · 독 물보라 → 독 웅덩이 */
    static void impact(Bosses.Unit u, BossMore.State s, Fall F, Obj d, long now) {
        ServerLevel dim = u.dim;
        BossJormungandr.Lane ln = F.ln;
        double w = d.num("width");
        for (double t = 2; t <= ln.L(); t += 4) {
            Vec3 q = new Vec3(ln.from().x + ln.dir().x * t, ln.from().y, ln.from().z + ln.dir().z * t);
            SkillFx.fx(dim, "rpg:shock_ring", up(q, 0.1), Opt.of("dir", Vec3.ZERO, "size", w * 0.55, "life", 0.45, "color", VENOM, "alpha", 0.9));
            BossJormungandr.splash(dim, q, 2.2, VENOM, 0.7);
            dim.sendParticles(ParticleTypes.CLOUD, q.x, q.y + 0.4, q.z, 4, 1.2, 0.2, 1.2, 0.04);
        }
        play(dim, "mace.heavy_smash_ground", F.to, 0.55, 1.8);
        play(dim, "random.explode", u.enc.center, 0.6, 1.2);
        play(dim, "entity.generic.splash", u.enc.center, 0.6, 1.4);
        F.pools.add(new Pool(ln.from(), F.to, w * 0.8, now + (long) d.num("pool")));
        BossKit.lineMarks(dim, ln.from(), F.to, w * 0.8, (int) d.num("pool"), VENOM);
    }

    // ------------------------------------------------------------ 독니의 사슬

    static final class Link {
        final ServerPlayer a;
        final ServerPlayer b;
        Vfx.Sprite ia;
        Vfx.Sprite ib;
        boolean broken;
        boolean burst;
        double ratio;

        Link(ServerPlayer a, ServerPlayer b) {
            this.a = a;
            this.b = b;
        }
    }

    static final class Chains {
        final Vfx.Fx fx;
        final List<Link> links = new ArrayList<>();
        long on;
        long until;
        boolean done;
        final Map<UUID, Long> crossed = new HashMap<>();
        int breaks;
        int bursts;

        Chains(Vfx.Fx fx) {
            this.fx = fx;
        }
    }

    int chains(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        Obj d = s.d("chains");
        List<ServerPlayer> ps = new ArrayList<>(fighters(enc));
        BossJormungandr.M m = BossJormungandr.mem(u);
        if (m == null || ps.isEmpty()) return 0;
        Vec3 c = enc.center;
        ps.sort((a, b) -> Double.compare(Math.atan2(a.getZ() - c.z, a.getX() - c.x), Math.atan2(b.getZ() - c.z, b.getX() - c.x)));
        int spit = (int) d.num("spit");
        int time = (int) d.num(s.phase2 ? "time2" : "time");
        int total = spit + time + 30;
        Chains C = new Chains(BossMore.fx(s, c, total + 30));
        // 맞은편끼리 (둘레 각으로 늘어놓아 반 바퀴 떨어진 사람과) — 홀수면 남은 한 사람은 머리와
        int half = ps.size() / 2;
        for (int i = 0; i < half; i++) C.links.add(new Link(ps.get(i), ps.get(i + half)));
        if (ps.size() % 2 == 1) C.links.add(new Link(ps.get(ps.size() - 1), null));
        C.on = now + spit;
        C.until = C.on + time;
        s.data = C;
        m.bigUntil = Math.max(m.bigUntil, now + total + 20);
        u.api.anim(u, "spew");
        u.api.cast(u, "more_chains", spit + 10, step(spit + 9, (x, n) -> {}));
        sound(u, snd(u, "roar"), BossJormungandr.headAt(u), 0.9, 1.2);
        play(u.dim, "mob.llama.spit", BossJormungandr.headAt(u), 0.6, 1.4);
        BossMore.explain(u, "chains", "§2[보스] 독니의 사슬: §f두 사람씩 독 사슬로 묶입니다 (홀로 남으면 요르문간드의 머리와) — §a" + Js.str(d.num(s.phase2 ? "snap2" : "snap"))
                + "칸 넘게 떨어지면 끊어져요§f. 묶인 동안 독 · 사슬을 가로지르면 다침 · 시간이 다 되면 두 끝이 터짐");
        BossMore.later(u, spit, (x, n) -> bind(x, s, C));
        BossMore.later(u, total, (x, n) -> {
            if (s.data == C) s.data = null;
        });
        // 영상: 찍는 사람이 머리에서 멀리 달아남
        if (s.filmHome != null) {
            BossMore.later(u, spit + 12, (x, n) -> {
                Vec3 hd = BossJormungandr.headAt(x);
                for (ServerPlayer p : fighters(x.enc)) {
                    Vec3 away = dirTo(hd, c);
                    MoreKraken.glide(x, s, p, add(c, away, arenaR(x) * 0.55), 40);
                }
            });
        }
        return total;
    }

    static void bind(Bosses.Unit u, BossMore.State s, Chains C) {
        ServerLevel dim = u.dim;
        for (Link L : C.links) {
            L.ia = C.fx.sprite("bm_drop", up(L.a.position(), 2.6)).size(0.8).color(VENOM).play(C.fx.age(), 0, 2, 8, true);
            if (L.b != null) L.ib = C.fx.sprite("bm_drop", up(L.b.position(), 2.6)).size(0.8).color(VENOM).play(C.fx.age(), 0, 2, 8, true);
            Vec3 a = chest(L.a);
            Vec3 b = L.b != null ? chest(L.b) : BossJormungandr.headAt(u);
            SkillFx.beam(dim, a, b, VENOM, Opt.of("half", 0.35, "thick", 0.25, "life", 0.5, "alpha", 0.95));
            SkillFx.fx(dim, "rpg:bash_burst", a, Opt.of("dir", new Vec3(0, 1, 0), "size", 1.4, "life", 0.35, "color", VENOM, "alpha", 0.9));
            play(dim, "place.chain", L.a.position(), 0.7, 1.2);
            if (L.b != null) play(dim, "place.chain", L.b.position(), 0.7, 1.2);
        }
        play(dim, "item.trident.throw", u.enc.center, 0.6, 1.4);
    }

    static void chainTick(Bosses.Enc enc, BossMore.State s, Chains C, long now) {
        if (C.done || now < C.on) return;
        Obj d = s.d("chains");
        ServerLevel dim = enc.dim;
        Bosses.Unit u = enc.units.isEmpty() ? enc : enc.units.get(0);
        double snap = d.num(s.phase2 ? "snap2" : "snap");
        List<ServerPlayer> ps = fighters(enc);
        for (Link L : C.links) {
            if (L.broken || L.burst) continue;
            if (L.a.isRemoved() || !ps.contains(L.a) || (L.b != null && (L.b.isRemoved() || !ps.contains(L.b)))) {
                L.broken = true;
                drop(L);
                continue;
            }
            Vec3 a = chest(L.a);
            Vec3 b = L.b != null ? chest(L.b) : BossJormungandr.headAt(u);
            double dist = hdist(a, b);
            L.ratio = dist / snap;
            if (L.ia != null) L.ia.to(up(L.a.position(), 2.6), 0, 2);
            if (L.ib != null && L.b != null) L.ib.to(up(L.b.position(), 2.6), 0, 2);
            // 사슬: 늘어날수록 초록 → 노랑 → 붉게
            if (now % 3 == 0) {
                double r = Math.min(1, L.ratio);
                double[] col = r < 0.6 ? Vfx.mix(VENOM, TENSE, r / 0.6) : Vfx.mix(TENSE, SNAP, (r - 0.6) / 0.4);
                SkillFx.beam(dim, a, b, col, Opt.of("half", 0.22 + 0.1 * (1 - r), "thick", 0.16, "life", 0.2, "alpha", 0.9, "gap", 0.6));
            }
            if (now % 8 == 0) {
                for (int k = 1; k <= 4; k++) {
                    double t = k / 5.0;
                    dim.sendParticles(ParticleTypes.ITEM_SLIME, a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t, 1, 0.05, 0.05, 0.05, 0.01);
                }
            }
            if (L.ratio >= 1) {
                // 끊어짐
                L.broken = true;
                C.breaks++;
                Vec3 mid = new Vec3((a.x + b.x) / 2, (a.y + b.y) / 2, (a.z + b.z) / 2);
                SkillFx.fx(dim, "rpg:bash_burst", mid, Opt.of("dir", new Vec3(0, 1, 0), "size", 2.0, "life", 0.4, "color", VENOM, "alpha", 0.9));
                dim.sendParticles(ParticleTypes.ITEM_SLIME, mid.x, mid.y, mid.z, 24, 0.8, 0.4, 0.8, 0.12);
                play(dim, "random.anvil_break", mid, 1.4, 0.9);
                play(dim, "hit.chain", L.a.position(), 0.8, 1.2);
                BossKit.hintFace(L.a, "§a§l사슬이 끊어졌습니다!", Opt.of("dist", 2.3, "up", 0.4));
                if (L.b != null) BossKit.hintFace(L.b, "§a§l사슬이 끊어졌습니다!", Opt.of("dist", 2.3, "up", 0.4));
                drop(L);
                continue;
            }
            // 묶인 동안 독
            if ((now - C.on) % 20 == 19) {
                BossKit.bossHit(u, L.a, d.num("tick"));
                if (L.b != null) BossKit.bossHit(u, L.b, d.num("tick"));
            }
            // 2페이즈: 사슬이 서로를 끌어당김
            if (s.phase2 && now % 10 == 0 && dist > 4) {
                double k = d.num("tug2");
                Vec3 ab = dirTo(a, b);
                mmorpg.fabric.skill.Kit.launch(L.a, ab.x * k, 0.05, ab.z * k);
                if (L.b != null) mmorpg.fabric.skill.Kit.launch(L.b, -ab.x * k, 0.05, -ab.z * k);
            }
            // 사슬을 가로지르는 다른 사람
            for (ServerPlayer p : ps) {
                if (p == L.a || p == L.b) continue;
                if (!BossKit.nearSegment(p.position(), a, b, 0.9)) continue;
                Long last = C.crossed.get(p.getUUID());
                if (last != null && now - last < 15) continue;
                C.crossed.put(p.getUUID(), now);
                if (BossKit.bossHit(u, p, d.num("cross"))) BossKit.addEffect(p, "poison", 40, 0, true);
            }
            // 남은 시간 (숫자만)
            long left = C.until - now;
            if (left > 0 && left <= 60 && left % 20 == 0) {
                BossMore.count(enc, L.a, (int) (left / 20), "§2");
                if (L.b != null) BossMore.count(enc, L.b, (int) (left / 20), "§2");
            }
        }
        if (now >= C.until) {
            C.done = true;
            for (Link L : C.links) {
                if (L.broken || L.burst) continue;
                L.burst = true;
                C.bursts++;
                for (ServerPlayer p : L.b != null ? List.of(L.a, L.b) : List.of(L.a)) burst(u, s, p, d);
                drop(L);
            }
        }
    }

    static void drop(Link L) {
        if (L.ia != null) L.ia.remove();
        if (L.ib != null) L.ib.remove();
        L.ia = null;
        L.ib = null;
    }

    /** 시간이 다 된 사슬의 끝이 터짐: 둘레 burstR 칸 안 피해 + 독 */
    static void burst(Bosses.Unit u, BossMore.State s, ServerPlayer p, Obj d) {
        ServerLevel dim = u.dim;
        Vec3 at = p.position();
        SkillFx.fx(dim, "rpg:shock_ring", up(at, 0.1), Opt.of("dir", Vec3.ZERO, "size", d.num("burstR"), "life", 0.45, "color", VENOM, "alpha", 0.9));
        SkillFx.fx(dim, "rpg:bash_burst", up(at, 1.0), Opt.of("dir", new Vec3(0, 1, 0), "size", 2.2, "life", 0.4, "color", VENOM, "alpha", 0.9));
        BossJormungandr.splash(dim, at, 2.4, VENOM, 0.7);
        play(dim, "random.explode", at, 1.2, 0.9);
        for (ServerPlayer q : fighters(u.enc)) {
            if (hdist(q.position(), at) > d.num("burstR") + 0.3) continue;
            if (BossKit.bossHit(u, q, d.num("burst"))) BossKit.addEffect(q, "poison", (int) d.num("poison"), 0, true);
        }
    }

    // ------------------------------------------------------------ 싸움터: 수평선의 똬리 · 독 안개 · 독비

    static final class Coil {
        double ang;
        long next;
        Vfx.Sprite sp;
        long sinkAt;

        Coil(double ang, long next) {
            this.ang = ang;
            this.next = next;
        }
    }

    static final class Stage {
        Vfx.Fx fx;
        final List<Coil> coils = new ArrayList<>();
        boolean big;
    }

    static void stageTick(Bosses.Enc enc, BossMore.State s, Stage g, long now) {
        Obj d = s.d("stage");
        ServerLevel dim = enc.dim;
        Vec3 c = enc.center;
        if (now % 10 == 0) {
            long sky = (long) d.num(g.big ? "sky2" : "sky");
            for (ServerPlayer p : fighters(enc)) BossSky.show(p, sky);
        }
        double dist = d.num(g.big ? "coilDist2" : "coilDist");
        double size = d.num(g.big ? "coilSize2" : "coilSize");
        double y0 = c.y + d.num("coilY");
        for (Coil k : g.coils) {
            if (k.sp == null && now >= k.next) {
                // 솟음: 바다 밑에서 올라옴 (60틱) → 머묾 → 잠김
                Vec3 at = new Vec3(c.x + Math.cos(k.ang) * dist, y0 - size * 0.6, c.z + Math.sin(k.ang) * dist);
                k.sp = g.fx.sprite("bm_coil", at).size(size).alpha(0.95).play(g.fx.age(), 0, 2, 10, true);
                k.sp.to(new Vec3(at.x, y0 + size * 0.16, at.z), 0, 58);
                k.sinkAt = now + 58 + 90 + (long) (random() * 80);
                dim.sendParticles(ParticleTypes.SPLASH, at.x, y0, at.z, 30, size * 0.3, 0.5, size * 0.3, 0.2);
            } else if (k.sp != null && now == k.sinkAt) {
                Vfx.Sprite sp = k.sp;
                sp.to(new Vec3(sp.pos().x, y0 - size * 0.7, sp.pos().z), 0, 58);
                g.fx.on(g.fx.age() + 58, sp::remove);
                k.sp = null;
                k.ang += (random() - 0.5) * 1.2;
                k.next = now + 70 + (long) (random() * 120);
            }
        }
        // 해자 위 독 안개
        if (now % 8 == 0) {
            double a = random() * TAU;
            double r = arenaR(enc) * (0.78 + random() * 0.14);
            BossJormungandr.mist(dim, BossJormungandr.floorAt(enc, c.x + Math.cos(a) * r, c.z + Math.sin(a) * r), 2.4, VENOM, 1.2);
        }
        // 2페이즈: 독비 (싸우는 사람 둘레)
        if (g.big && now % 3 == 0) {
            for (ServerPlayer p : fighters(enc)) {
                Vec3 top = new Vec3(p.getX() + (random() - 0.5) * 14, p.getY() + 9, p.getZ() + (random() - 0.5) * 14);
                Vfx.Sprite dr = g.fx.sprite("bm_drop", top).size(0.32).color(VENOM).alpha(0.85);
                dr.to(new Vec3(top.x, c.y + 0.2, top.z), 0, 14);
                g.fx.on(g.fx.age() + 14, () -> {
                    dr.remove();
                    dim.sendParticles(ParticleTypes.ITEM_SLIME, top.x, c.y + 0.2, top.z, 2, 0.1, 0.02, 0.1, 0.02);
                });
            }
        }
    }

    // ------------------------------------------------------------ 시험

    /** 세계뱀의 낙하: 띠들 ([from x, from z, to x, to z]) · 쓰러진 수 · 머리가 띠 끝에 닿는 틱 */
    public static List<double[]> lanes(Bosses.Enc enc) {
        List<double[]> out = new ArrayList<>();
        if (enc.more != null && enc.more.data instanceof Fall F) for (Vec3[] l : F.lanes) out.add(new double[] {l[0].x, l[0].z, l[1].x, l[1].z});
        return out;
    }

    public static long fallEnd(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Fall F ? F.endAt : -1;
    }

    public static int fallen(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Fall F ? F.fallen : 0;
    }

    /** 독니의 사슬: 사슬 수 · 끊어진 수 · 터진 수 · 사슬이 걸리는 틱 · 끝 틱 */
    public static int links(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Chains C ? C.links.size() : 0;
    }

    public static int breaks(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Chains C ? C.breaks : 0;
    }

    public static int bursts(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Chains C ? C.bursts : 0;
    }

    public static long chainOn(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Chains C ? C.on : -1;
    }

    public static long chainUntil(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Chains C ? C.until : -1;
    }

    /** 싸움터: 솟은 똬리 수 · 2단계인지 */
    public static int coilsUp(Bosses.Enc enc) {
        int n = 0;
        if (enc.more != null && enc.more.stage instanceof Stage g) for (Coil k : g.coils) if (k.sp != null) n++;
        return n;
    }

    public static boolean bigStage(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g && g.big;
    }
}
