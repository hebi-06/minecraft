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
import static mmorpg.fabric.boss.BossMore.up;
import static mmorpg.fabric.boss.Bosses.step;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Obj;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-26 이미르 덧붙임 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘" — {@link BossMore}, 수치는 BOSSES.ymir.more).
 * <ul>
 * <li>빙하 붕괴 (break — 필드를 덮는 큰 광역기): 두 손으로 몽둥이를 들어 빙원을 내리찍음 (새 동작 shatter) → 빙원이 고리 · 부채꼴 조각으로 갈라짐 → 조각들이 둘레를 따라
 * 차례로 가라앉음 (금 → 물에 잠김 — 진짜 블록: 얼음물에 빠지면 다치고 느려짐) → 잠시 뒤 다시 얼어붙음 (안에 있던 사람은 위로). 2페이즈: 맞은편에서도 함께</li>
 * <li>발 구르기 세기 (count — 규칙 있는 기믹): 필드에 가운데부터 고리 넷 (2페이즈 다섯) → 이미르가 발을 n 번 구름 (새 동작 stamp) → 가운데에서 n 번째 고리만 안전,
 * 나머지 고리에 얼음 가시가 솟음 (피해 + 빙결). 숫자는 보이지 않음 — 발소리 · 충격을 세어야 함. 2페이즈: 두 번 잇따라</li>
 * <li>싸움터 (stage): 차가운 해 질 녘 · 싸우는 사람 둘레 눈 · 눈보라 너머 서리 거인들의 그림자. 체력 절반 아래: 밤 · 더 많은 거인 · 눈이 거세짐</li>
 * </ul>
 */
public final class MoreYmir implements BossMore.Add {
    static final double[] ICE = BossYmir.ICE;
    static final double[] CRACK = {0.55, 0.8, 1.0};
    static final double[] WATER = {0.2, 0.45, 0.9};
    static final double[][] RING_COLORS = {{0.45, 0.95, 1.0}, {0.35, 0.6, 1.0}, {0.7, 0.5, 1.0}, {0.95, 0.95, 1.0}, {0.6, 1.0, 0.75}};

    @Override
    public String key() {
        return "ymir";
    }

    @Override
    public List<String> ids() {
        return List.of("break", "count");
    }

    @Override
    public boolean forced() {
        return BossYmir.forceNext != null;
    }

    @Override
    public boolean free(Bosses.Unit u, BossMore.State s) {
        BossYmir.M m = BossYmir.mem(u);
        long now = Tasks.now();
        return m != null && m.body != null && s.data == null && m.leap == null && m.breath == null && now >= m.bigUntil && now >= m.kneelUntil;
    }

    @Override
    public int start(Bosses.Unit u, String id, BossMore.State s, long now, List<ServerPlayer> list) {
        return switch (id) {
            case "break" -> breakIce(u, s, now);
            case "count" -> count(u, s, now);
            default -> 0;
        };
    }

    @Override
    public void stageStart(Bosses.Enc enc, BossMore.State s) {
        Stage g = new Stage();
        s.stage = g;
        g.fx = BossMore.fx(s, enc.center, 20 * 60 * 15);
        giants(enc, s, g, (int) s.d("stage").num("giants"));
    }

    @Override
    public void stagePhase(Bosses.Enc enc, BossMore.State s) {
        if (s.stage instanceof Stage g) {
            g.big = true;
            giants(enc, s, g, (int) s.d("stage").num("giants2"));
            sound(enc, snd(enc, "roar"), enc.center, 0.5, 1.6);
        }
    }

    @Override
    public void tick(Bosses.Enc enc, BossMore.State s, long now) {
        if (s.data instanceof Break B) breakTick(enc, s, B, now);
        if (s.stage instanceof Stage g) stageTick(enc, s, g, now);
    }

    @Override
    public void end(Bosses.Enc enc, BossMore.State s) {
        if (s.data instanceof Break B) {
            for (Piece P : B.pieces) if (P.sunk) refreeze(enc, s, B, P, false);
        }
        s.data = null;
    }

    // ------------------------------------------------------------ 빙하 붕괴

    /** 조각 하나 (고리 ring · 부채꼴 sector): 바닥 칸 · 가라앉는 틱 · 다시 어는 틱 */
    static final class Piece {
        final int ring;
        final int sector;
        final List<BlockPos> cells = new ArrayList<>();
        final Set<Long> cols = new HashSet<>();
        long warnAt;
        long sinkAt;
        long thawAt;
        boolean sunk;
        boolean done;

        Piece(int ring, int sector) {
            this.ring = ring;
            this.sector = sector;
        }
    }

    static final class Break {
        final Vfx.Fx fx;
        final List<Piece> pieces = new ArrayList<>();
        final Map<UUID, Long> chilled = new HashMap<>();
        int dunked;
        int sinks;
        int dir;
        int sectors;

        Break(Vfx.Fx fx) {
            this.fx = fx;
        }
    }

    static long col(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    int breakIce(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        Obj d = s.d("break");
        BossYmir.M m = BossYmir.mem(u);
        if (m == null || m.body == null) return 0;
        ServerLevel dim = u.dim;
        Vec3 c = enc.center;
        double R = arenaR(u) - 1;
        List<Double> rings = d.numbersOrNull("rings");
        int sectors = (int) d.num("sectors");
        int hit = (int) d.num("hit");
        int warn = (int) d.num("warn");
        int stepT = (int) d.num(s.phase2 ? "step2" : "step");
        int hold = (int) d.num("hold");
        Break B = new Break(BossMore.fx(s, c, 2400));
        // 바닥 칸: 발 높이 밑 블록이 차 있고 그 위가 빈 칸 (구조물 · 모닥불 자리는 빼고). 물이 새지 않게 옆 (두 층) 이 빈 칸인 곳은 뺌
        Map<Long, Piece> byKey = new HashMap<>();
        int y0 = (int) Math.floor(c.y) - 1;
        int r0 = (int) Math.ceil(R);
        int depth = (int) d.num("depth");
        Set<Long> floor = new HashSet<>();
        List<BlockPos> cand = new ArrayList<>();
        for (int dx = -r0; dx <= r0; dx++) {
            for (int dz = -r0; dz <= r0; dz++) {
                double x = Math.floor(c.x) + dx + 0.5;
                double z = Math.floor(c.z) + dz + 0.5;
                if (Math.hypot(x - c.x, z - c.z) > R) continue;
                BlockPos top = BlockPos.containing(x, y0, z);
                BlockState st = dim.getBlockState(top);
                if (st.isAir() || !dim.getBlockState(top.above()).isAir() || !st.getFluidState().isEmpty()) continue;
                floor.add(col(top.getX(), top.getZ()));
                cand.add(top);
            }
        }
        for (BlockPos top : cand) {
            boolean tight = true;
            for (int k = 0; k < depth && tight; k++) {
                BlockPos q = top.below(k);
                for (BlockPos nb : new BlockPos[] {q.north(), q.south(), q.east(), q.west()}) {
                    if (floor.contains(col(nb.getX(), nb.getZ())) && k == 0) continue;
                    BlockState ns = dim.getBlockState(nb);
                    if (ns.isAir() || !ns.getFluidState().isEmpty() || ns.canBeReplaced()) tight = false;
                }
                if (k > 0 && dim.getBlockState(q).isAir()) tight = false;
            }
            if (!tight) continue;
            double x = top.getX() + 0.5;
            double z = top.getZ() + 0.5;
            double r = Math.hypot(x - c.x, z - c.z);
            {
                int ring = 0;
                if (rings != null) for (double b : rings) if (r >= b) ring++;
                double a = Math.atan2(z - c.z, x - c.x);
                int sec = Math.floorMod((int) Math.floor((a + Math.PI) / TAU * sectors), sectors);
                int ringF = ring;
                Piece P = byKey.computeIfAbsent(ring * 1000L + sec, k -> new Piece(ringF, sec));
                P.cells.add(top);
                P.cols.add(col(top.getX(), top.getZ()));
            }
        }
        if (byKey.isEmpty()) return 0;
        // 차례: 사람들 쪽 부채꼴 셋 앞에서 시작해 둘레를 따라 (2페이즈는 맞은편 앞쪽도 함께)
        Vec3 cen = BossMore.centroid(fighters(enc), c);
        double pa = Math.atan2(cen.z - c.z, cen.x - c.x);
        int s0 = Math.floorMod((int) Math.floor((pa + Math.PI) / TAU * sectors) + 3, sectors);
        int dir = random() < 0.5 ? 1 : -1;
        B.dir = dir;
        B.sectors = sectors;
        long first = now + hit + warn;
        long last = first;
        for (Piece P : byKey.values()) {
            int k = Math.floorMod((P.sector - s0) * dir, sectors);
            if (s.phase2) k = k % (sectors / 2);
            P.sinkAt = first + (long) k * stepT + P.ring * 2L;
            P.warnAt = P.sinkAt - warn;
            P.thawAt = P.sinkAt + hold;
            last = Math.max(last, P.thawAt);
            B.pieces.add(P);
        }
        int total = (int) (last - now) + 20;
        s.data = B;
        m.bigUntil = Math.max(m.bigUntil, now + total + 30);
        m.body.want = null;
        u.api.anim(u, "shatter");
        u.api.cast(u, "more_break", total, step(total - 1, (x, n) -> {}));
        sound(u, snd(u, "roar"), BossYmir.headAt(u), 0.6, 1.6);
        BossMore.explain(u, "break", "§b[보스] 빙하 붕괴: §f빙원이 조각으로 갈라져 둘레를 따라 차례로 가라앉습니다 — §b금이 간 조각§f에서 비키세요 (얼음물에 빠지면 다치고 느려짐)"
                + (s.phase2 ? " §7(맞은편에서도 함께)" : ""));
        BossMore.later(u, hit, (x, n) -> {
            Vec3 b = BossYmir.bodyOf(x);
            Vec3 g = new Vec3(b.x, c.y, b.z);
            for (int i = 0; i < 3; i++) SkillFx.fx(x.dim, "rpg:shock_ring", up(g, 0.1 + i * 0.3), Opt.of("dir", Vec3.ZERO, "size", 6 + i * 6, "life", 0.5 + i * 0.1, "color", ICE,
                    "alpha", 0.9));
            for (int i = 0; i < 10; i++) {
                double a = random() * TAU;
                SkillFx.fx(x.dim, "rpg:ground_crack", up(add(c, dirOf(a), 3 + random() * (R - 4)), 0.06), Opt.of("dir", Vec3.ZERO, "size", 2.5 + random() * 2, "life", 2.0, "spin",
                        random() * 360, "color", CRACK, "alpha", 0.9));
            }
            play(x.dim, "mace.heavy_smash_ground", g, 0.5, 2.0);
            play(x.dim, "random.glass", c, 0.5, 1.6);
        });
        // 2026-12-26 끝나면 비움 (CI 51925231082 영상: 비우지 않아 다음 기믹이 시작되지 않았음) — 빙하 붕괴는 조각이 다 다시 얼어야 (end 가 남은 조각을 되돌림)
        BossMore.later(u, total, (x, nn) -> {
            if (s.data == B) {
                for (Piece P : B.pieces) if (P.sunk) refreeze(x.enc, s, B, P, false);
                s.data = null;
            }
        });
        return total;
    }

    static void breakTick(Bosses.Enc enc, BossMore.State s, Break B, long now) {
        Obj d = s.d("break");
        ServerLevel dim = enc.dim;
        Vec3 c = enc.center;
        for (Piece P : B.pieces) {
            if (P.done) continue;
            if (now == P.warnAt) {
                // 금: 조각 칸 몇 군데에 금 · 얼음 빛 판 · 깨지는 소리
                int n = Math.max(2, P.cells.size() / 14);
                for (int i = 0; i < n; i++) {
                    BlockPos q = P.cells.get((int) (random() * P.cells.size()));
                    Vec3 at = new Vec3(q.getX() + 0.5, c.y + 0.06, q.getZ() + 0.5);
                    SkillFx.fx(dim, "rpg:ground_crack", at, Opt.of("dir", Vec3.ZERO, "size", 1.6 + random(), "life", (P.sinkAt - now) / 20.0 + 0.2, "spin", random() * 360, "color",
                            CRACK, "alpha", 0.95));
                    if (i % 2 == 0) SkillFx.fx(dim, "rpg:tele_fill", at, Opt.of("dir", Vec3.ZERO, "size", 1.8, "life", (P.sinkAt - now) / 20.0, "color", WATER, "alpha", 0.45,
                            "grow", 1.0));
                }
                if (P.ring == 0) play(dim, "random.glass", centerOf(P, c), 0.7 + random() * 0.3, 0.9);
                // 영상: 찍는 사람이 금 간 조각 위면 앞쪽 (아직 멀쩡한) 부채꼴로
                if (s.filmHome != null) {
                    for (ServerPlayer p : fighters(enc)) {
                        if (!P.cols.contains(col((int) Math.floor(p.getX()), (int) Math.floor(p.getZ())))) continue;
                        double a = Math.atan2(p.getZ() - c.z, p.getX() - c.x) + B.dir * 4 * TAU / B.sectors;
                        double r = Math.max(4, hdist(p.position(), c));
                        MoreKraken.glide(enc, s, p, add(c, dirOf(a), r), 14);
                    }
                }
            }
            if (now == P.sinkAt) sink(enc, s, B, P);
            if (P.sunk && now >= P.thawAt) refreeze(enc, s, B, P, true);
        }
        // 얼음물: 빠진 사람은 다치고 느려짐
        if (now % 10 == 0) {
            for (ServerPlayer p : fighters(enc)) {
                // 바닥 높이보다 위 (뛰어 건너는 중) 는 빼고 — 물에 잠긴 칸 위 바닥 높이도 빠진 것 (CI 51925231082: 시험의 사람은 가라앉지 않아 맞지 않았음)
                if (p.getY() > c.y + 0.6) continue;
                long k = col((int) Math.floor(p.getX()), (int) Math.floor(p.getZ()));
                boolean in = false;
                for (Piece P : B.pieces) if (P.sunk && P.cols.contains(k)) in = true;
                if (!in) continue;
                B.dunked++;
                if (BossKit.bossHit(enc, p, d.num("damage"))) BossKit.addEffect(p, "slowness", 30, 3, true);
                dim.sendParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 1, p.getZ(), 8, 0.4, 0.4, 0.4, 0.02);
            }
        }
    }

    static Vec3 centerOf(Piece P, Vec3 c) {
        double x = 0;
        double z = 0;
        for (BlockPos q : P.cells) {
            x += q.getX() + 0.5;
            z += q.getZ() + 0.5;
        }
        return new Vec3(x / P.cells.size(), c.y, z / P.cells.size());
    }

    /** 가라앉음: 바닥 두 칸을 물로 (얼음물) · 물보라 · 떠오른 얼음 덩이가 가라앉음 */
    static void sink(Bosses.Enc enc, BossMore.State s, Break B, Piece P) {
        ServerLevel dim = enc.dim;
        Obj d = s.d("break");
        Vec3 c = enc.center;
        BlockState water = Blocks.WATER.defaultBlockState();
        int depth = (int) d.num("depth");
        for (BlockPos q : P.cells) {
            for (int k = 0; k < depth; k++) s.edits.set(dim, q.below(k), water);
        }
        P.sunk = true;
        B.sinks++;
        Vec3 m = centerOf(P, c);
        for (int i = 0; i < Math.max(2, P.cells.size() / 10); i++) {
            BlockPos q = P.cells.get((int) (random() * P.cells.size()));
            Vec3 at = new Vec3(q.getX() + 0.5, c.y, q.getZ() + 0.5);
            dim.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.2, at.z, 10, 0.6, 0.1, 0.6, 0.2);
            if (i % 3 == 0) {
                Quaternionf q0 = new Quaternionf().rotateY((float) (random() * TAU)).rotateX((float) ((random() - 0.5) * 0.6));
                Vfx.Prop chunk = B.fx.prop("minecraft:packed_ice", up(at, 0.1), x -> x.to(up(at, 0.1), q0, 0.9 + random() * 0.4, 0));
                chunk.to(up(at, -1.4), new Quaternionf(q0).rotateZ((float) ((random() - 0.5) * 1.2)), -1, 24);
                B.fx.on(B.fx.age() + 24, chunk::remove);
            }
        }
        play(dim, "random.splash", m, 0.6, 1.0);
        if (P.ring == 0) play(dim, "random.glass", m, 0.5, 1.2);
    }

    /** 다시 얼어붙음: 물에 든 사람은 바닥 위로 · 블록을 되돌림 · 눈 결정 */
    static void refreeze(Bosses.Enc enc, BossMore.State s, Break B, Piece P, boolean fx) {
        ServerLevel dim = enc.dim;
        Vec3 c = enc.center;
        for (ServerPlayer p : fighters(enc)) {
            if (p.getY() > c.y - 0.2) continue;
            if (!P.cols.contains(col((int) Math.floor(p.getX()), (int) Math.floor(p.getZ())))) continue;
            BossWorm.movePlayer(p, new Vec3(p.getX(), c.y + 0.05, p.getZ()));
        }
        List<BlockPos> cells = new ArrayList<>();
        int depth = (int) s.d("break").num("depth");
        for (BlockPos q : P.cells) for (int k = 0; k < depth; k++) cells.add(q.below(k));
        s.edits.restore(dim, cells);
        P.sunk = false;
        P.done = true;
        if (!fx) return;
        for (int i = 0; i < Math.max(2, P.cells.size() / 12); i++) {
            BlockPos q = P.cells.get((int) (random() * P.cells.size()));
            dim.sendParticles(ParticleTypes.SNOWFLAKE, q.getX() + 0.5, c.y + 0.4, q.getZ() + 0.5, 6, 0.5, 0.2, 0.5, 0.02);
        }
        if (P.ring == 0) play(dim, "dig.snow", centerOf(P, c), 0.8, 0.8);
    }

    // ------------------------------------------------------------ 발 구르기 세기

    static final class Count {
        final Vfx.Fx fx;
        final List<int[]> seqs = new ArrayList<>();
        final List<Long> hitAt = new ArrayList<>();
        int hits;
        int safe;

        Count(Vfx.Fx fx) {
            this.fx = fx;
        }
    }

    int count(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        Obj d = s.d("count");
        BossYmir.M m = BossYmir.mem(u);
        if (m == null || m.body == null) return 0;
        int rings = (int) d.num(s.phase2 ? "rings2" : "rings");
        int gap = (int) d.num("gap");
        int windup = (int) d.num("windup");
        int seqN = s.phase2 ? 2 : 1;
        Count C = new Count(BossMore.fx(s, enc.center, 2400));
        long t = now + (long) d.num("lead");
        for (int q = 0; q < seqN; q++) {
            int n = 1 + (int) (random() * rings);
            if (q > 0 && n == C.seqs.get(q - 1)[0]) n = n % rings + 1;
            C.seqs.add(new int[] {n});
            for (int i = 0; i < n; i++) {
                long at = t + (long) i * gap;
                BossMore.later(u, (int) (at - now), (x, k) -> stamp(x, s, C, d));
            }
            long hitAt = t + (long) (n - 1) * gap + 9 + windup;
            C.hitAt.add(hitAt);
            int nn = n;
            BossMore.later(u, (int) (hitAt - now), (x, k) -> spikes(x, s, C, d, nn, rings));
            t = hitAt + (long) d.num("between");
        }
        int total = (int) (t - now) + 10;
        s.data = C;
        m.bigUntil = Math.max(m.bigUntil, now + total + 30);
        m.body.want = null;
        u.api.anim(u, "roar");
        u.api.cast(u, "more_count", total, step(total - 1, (x, k) -> {}));
        sound(u, snd(u, "roar"), BossYmir.headAt(u), 0.7, 1.4);
        BossMore.explain(u, "count", "§b[보스] 발 구르기 세기: §f이미르가 발을 구르는 횟수를 세세요 — §b가운데에서 그 번째 고리§f만 안전하고 나머지 고리에 얼음 가시가 솟습니다");
        // 고리 테 (번호마다 색 — 끝날 때까지)
        double R = arenaR(u) - 1;
        Vec3 c = enc.center;
        for (int k = 1; k <= rings; k++) {
            double rr = R * k / rings;
            disc(u.dim, c, rr, total, RING_COLORS[(k - 1) % RING_COLORS.length], Opt.of("fill", false, "alpha", 0.95));
        }
        // 영상: 찍는 사람이 안전한 고리로 (세기가 끝난 뒤)
        if (s.filmHome != null) {
            for (int q = 0; q < C.seqs.size(); q++) {
                int n = C.seqs.get(q)[0];
                long at = C.hitAt.get(q) - windup + 4;
                BossMore.later(u, (int) (at - now), (x, k) -> {
                    double mid = R * (n - 0.5) / rings;
                    for (ServerPlayer p : fighters(x.enc)) MoreKraken.glide(x, s, p, add(c, BossMore.dirTo(c, p.position()), mid), Math.max(8, windup - 10));
                });
            }
        }
        // 2026-12-26 끝나면 비움 (CI 51925231082 영상: 비우지 않아 다음 기믹이 시작되지 않았음)
        BossMore.later(u, total, (x, nn) -> {
            if (s.data == C) s.data = null;
        });
        return total;
    }

    /** 발을 한 번 구름: 동작 · 둘레 충격 · 쿵 (숫자는 보이지 않음) */
    static void stamp(Bosses.Unit u, BossMore.State s, Count C, Obj d) {
        u.api.anim(u, "stamp");
        BossMore.later(u, 9, (x, k) -> {
            Vec3 b = BossYmir.bodyOf(x);
            Vec3 g = new Vec3(b.x, x.enc.center.y, b.z);
            SkillFx.fx(x.dim, "rpg:shock_ring", up(g, 0.1), Opt.of("dir", Vec3.ZERO, "size", 7.0, "life", 0.45, "color", ICE, "alpha", 0.95));
            x.dim.sendParticles(ParticleTypes.SNOWFLAKE, g.x, g.y + 0.5, g.z, 30, 2.0, 0.3, 2.0, 0.08);
            x.dim.sendParticles(ParticleTypes.CLOUD, g.x, g.y + 0.3, g.z, 10, 1.6, 0.1, 1.6, 0.03);
            play(x.dim, "mace.smash_ground", g, 0.5, 2.0);
            play(x.dim, "mob.irongolem.death", g, 0.4, 0.6);
        });
    }

    /** n 번째 고리 밖 모두에 얼음 가시 */
    static void spikes(Bosses.Unit u, BossMore.State s, Count C, Obj d, int n, int rings) {
        ServerLevel dim = u.dim;
        Vec3 c = u.enc.center;
        double R = arenaR(u) - 1;
        double in = R * (n - 1) / rings;
        double out = R * n / rings;
        for (int i = 0; i < 90; i++) {
            double a = random() * TAU;
            double rr = Math.sqrt(random()) * R;
            if (rr >= in && rr < out) continue;
            Vec3 at = add(c, dirOf(a), rr);
            SkillFx.fx(dim, "rpg:ice_spike", at, Opt.of("size", 1.6 + random() * 0.8, "life", 1.2, "spin", random() * 30 - 15, "color", ICE, "alpha", 1.0));
        }
        // 안전한 고리 빛
        SkillFx.fx(dim, "rpg:shock_ring", up(c, 0.1), Opt.of("dir", Vec3.ZERO, "size", out, "life", 0.6, "color", RING_COLORS[(n - 1) % RING_COLORS.length], "alpha", 0.95));
        play(dim, "break.amethyst_block", c, 0.6, 1.6);
        play(dim, "random.glass", c, 0.8, 1.4);
        for (ServerPlayer p : fighters(u.enc)) {
            double r = hdist(p.position(), c);
            if (r >= in - 0.2 && r < out + 0.2) {
                C.safe++;
                continue;
            }
            C.hits++;
            if (BossKit.bossHit(u, p, d.num("damage"), Opt.of("noSource", true)) && BossYmir.open(p)) BossYmir.freeze(u, p, (int) d.num("freeze"));
        }
    }

    // ------------------------------------------------------------ 싸움터: 눈 · 눈보라 너머의 거인들

    static final class Stage {
        Vfx.Fx fx;
        final List<Vfx.Sprite> giants = new ArrayList<>();
        boolean big;
    }

    static void giants(Bosses.Enc enc, BossMore.State s, Stage g, int n) {
        Obj d = s.d("stage");
        Vec3 c = enc.center;
        double R = arenaR(enc);
        for (int i = 0; i < n; i++) {
            double a = random() * TAU;
            double dist = R + d.num("giantFar") + random() * 10;
            double size = d.num("giantSize") * (0.8 + random() * 0.4);
            Vec3 at = new Vec3(c.x + Math.cos(a) * dist, c.y + size * 0.42, c.z + Math.sin(a) * dist);
            Vfx.Sprite sp = g.fx.sprite("bm_giant", at).size(size).color(new double[] {0.75, 0.86, 1.0}).alpha(0.0).vertical().play(g.fx.age(), 0, 2, 30, true);
            sp.alpha(0.0);
            int delay = (int) (random() * 60);
            g.fx.on(g.fx.age() + delay, () -> sp.alpha(0.42));
            g.giants.add(sp);
        }
    }

    static void stageTick(Bosses.Enc enc, BossMore.State s, Stage g, long now) {
        Obj d = s.d("stage");
        ServerLevel dim = enc.dim;
        if (now % 10 == 0) {
            long sky = (long) d.num(g.big ? "sky2" : "sky");
            for (ServerPlayer p : fighters(enc)) BossSky.show(p, sky);
        }
        if (now % (g.big ? 3 : 6) == 0) {
            for (ServerPlayer p : fighters(enc)) {
                SkillFx.fx(dim, "rpg:snowfall", new Vec3(p.getX() + (random() - 0.5) * 10, p.getY() + 6, p.getZ() + (random() - 0.5) * 10), Opt.of("size", 1.0, "life", 1.6,
                        "color", BossYmir.SNOW, "alpha", 0.9));
                dim.sendParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 4, p.getZ(), g.big ? 14 : 6, 7, 2, 7, 0.01);
            }
        }
        // 거인이 가끔 숨 (눈빛이 짙어졌다 옅어짐)
        if (now % 40 == 0 && !g.giants.isEmpty()) {
            Vfx.Sprite sp = g.giants.get((int) (random() * g.giants.size()));
            sp.alpha(0.6);
            g.fx.on(g.fx.age() + 20, () -> sp.alpha(0.42));
        }
    }

    // ------------------------------------------------------------ 시험

    /** 빙하 붕괴: 조각 수 · 가라앉은 수 · 빠져 다친 수 · 조각 [고리, 부채꼴, 가라앉는 틱, 어는 틱, 첫 칸 x, z, 칸 수] */
    public static List<double[]> pieces(Bosses.Enc enc) {
        List<double[]> out = new ArrayList<>();
        if (enc.more != null && enc.more.data instanceof Break B) {
            for (Piece P : B.pieces) {
                BlockPos q = P.cells.get(P.cells.size() / 2);
                out.add(new double[] {P.ring, P.sector, P.sinkAt, P.thawAt, q.getX() + 0.5, q.getZ() + 0.5, P.cells.size()});
            }
        }
        return out;
    }

    public static int sinks(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Break B ? B.sinks : 0;
    }

    public static int dunked(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Break B ? B.dunked : 0;
    }

    /** 발 구르기 세기: 구른 수 (차례마다) · 맞는 틱 · 맞은 수 · 안전했던 수 */
    public static List<Integer> stomps(Bosses.Enc enc) {
        List<Integer> out = new ArrayList<>();
        if (enc.more != null && enc.more.data instanceof Count C) for (int[] q : C.seqs) out.add(q[0]);
        return out;
    }

    public static List<Long> countHitAt(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Count C ? List.copyOf(C.hitAt) : List.of();
    }

    public static int countHits(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Count C ? C.hits : 0;
    }

    public static int countSafe(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Count C ? C.safe : 0;
    }

    public static int giants(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g ? g.giants.size() : 0;
    }

    public static boolean bigStage(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g && g.big;
    }
}
