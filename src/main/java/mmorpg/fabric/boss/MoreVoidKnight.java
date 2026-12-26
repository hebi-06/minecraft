package mmorpg.fabric.boss;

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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-26 공허의 기사 덧붙임 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘" — {@link BossMore}, 수치는 BOSSES.void_knight.more).
 * <ul>
 * <li>차원 붕괴 (collapse — 필드를 덮는 큰 광역기): 균열로 사라졌다 필드 가운데에 나타나 칼을 땅에 꽂음 (새 동작 rend) → 바닥이 바깥 고리부터 차례로 공허로 무너짐
 * (진짜 블록 — 금 · 보랏빛 예고 → 바닥이 떨어져 나가고 검은 공허) → 가운데 섬만 남음 → 잠시 뒤 안쪽부터 다시 이어짐. 공허에 떨어지면 다치고 어둠 · 섬 쪽으로 튕겨 나옴.
 * 2페이즈: 다시 이어진 뒤 칼을 다시 꽂아 이번엔 가운데부터 바깥으로 무너짐 — 담장 둘레 띠만 남음</li>
 * <li>공허의 발자국 (footprints — 규칙 있는 기믹): 두 팔을 벌렸다 왼손을 뻗어 (새 동작 brand) 몇 사람에게 공허의 눈 표식 (bm_voidmark) → 표식이 있는 동안 그 사람이 밟은 칸이
 * 잠시 뒤 공허로 무너짐 (hold 틱 뒤 다시) — 멈추거나 되돌아가면 자기 구멍에 빠짐 · 다른 사람은 그 길을 피해야 함. 2페이즈: 모두에게 · 더 빨리 무너짐</li>
 * <li>싸움터 (stage): 밤하늘 · 수평선 위 하늘의 공허 균열 (bm_rift) · 필드 둘레에 떠도는 바닥 조각 · 싸우는 사람 둘레 공허 알갱이. 체력 절반 아래: 한밤 · 균열 · 조각이 더</li>
 * </ul>
 */
public final class MoreVoidKnight implements BossMore.Add {
    static final double[] VIOLET = BossVoidKnight.VIOLET;
    static final double[] PINK = BossVoidKnight.PINK;
    static final double[] LIGHT = BossVoidKnight.LIGHT;
    static final double[] DEEP = BossVoidKnight.DEEP;
    static final double[] MARK = BossVoidKnight.MARK;
    static final double[] SAFE = BossVoidKnight.SAFE;
    static final String ATK = BossVoidKnight.ATK;
    static final String[] DEBRIS = {"minecraft:obsidian", "minecraft:crying_obsidian", "minecraft:polished_blackstone_bricks", "minecraft:deepslate_tiles",
            "minecraft:amethyst_block"};

    @Override
    public String key() {
        return "void_knight";
    }

    @Override
    public List<String> ids() {
        return List.of("collapse", "footprints");
    }

    @Override
    public boolean forced() {
        return BossVoidKnight.forceNext != null;
    }

    @Override
    public boolean free(Bosses.Unit u, BossMore.State s) {
        BossVoidKnight.M m = BossVoidKnight.mem(u);
        long now = Tasks.now();
        return m != null && s.data == null && m.move == null && !m.vanished && m.cross == null && !m.awakenPending && now < m.limit && now >= m.openUntil;
    }

    @Override
    public int start(Bosses.Unit u, String id, BossMore.State s, long now, List<ServerPlayer> list) {
        return switch (id) {
            case "collapse" -> collapse(u, s, now);
            case "footprints" -> footprints(u, s, now);
            default -> 0;
        };
    }

    @Override
    public void stageStart(Bosses.Enc enc, BossMore.State s) {
        Stage g = new Stage();
        s.stage = g;
        g.fx = BossMore.fx(s, enc.center, 20 * 60 * 15);
        Obj d = s.d("stage");
        rifts(enc, s, g, (int) d.num("rifts"));
        debris(enc, s, g, (int) d.num("debris"));
    }

    @Override
    public void stagePhase(Bosses.Enc enc, BossMore.State s) {
        if (s.stage instanceof Stage g) {
            g.big = true;
            Obj d = s.d("stage");
            rifts(enc, s, g, (int) d.num("rifts2"));
            debris(enc, s, g, (int) d.num("debris2"));
            sound(enc, snd(enc, "rift"), enc.center, 0.5, 1.6);
        }
    }

    @Override
    public void tick(Bosses.Enc enc, BossMore.State s, long now) {
        if (s.data instanceof Collapse C) collapseTick(enc, s, C, now);
        if (s.data instanceof Steps P) stepsTick(enc, s, P, now);
        if (s.stage instanceof Stage g) stageTick(enc, s, g, now);
    }

    @Override
    public void end(Bosses.Enc enc, BossMore.State s) {
        // 무너진 칸은 BossMore.end 가 s.edits 로 되돌림 — 남은 사람이 구멍 속이면 바닥 위로
        Vec3 c = enc.center;
        for (ServerPlayer p : fighters(enc)) if (p.getY() < c.y - 0.4 && hdist(p.position(), c) <= arenaR(enc)) BossWorm.movePlayer(p, new Vec3(p.getX(), c.y + 0.05, p.getZ()));
        if (s.data instanceof Steps P) for (Brand b : P.brands) if (b.mark != null) b.mark.remove();
        s.data = null;
    }

    // ------------------------------------------------------------ 공허 칸 (두 기믹이 함께 씀)

    static long col(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    /** 바닥 칸 (발 밑 블록이 차 있고 그 위가 빈 곳 — 가운데 제단 둘레 빼고) 이면 그 윗블록 자리, 아니면 null */
    static BlockPos floorCell(ServerLevel dim, Vec3 c, int x, int z) {
        double cx = x + 0.5 - c.x;
        double cz = z + 0.5 - c.z;
        if (Math.hypot(cx, cz) < 1.3) return null;
        BlockPos top = new BlockPos(x, (int) Math.floor(c.y) - 1, z);
        BlockState st = dim.getBlockState(top);
        if (st.isAir() || !st.getFluidState().isEmpty() || !dim.getBlockState(top.above()).isAir()) return null;
        return top;
    }

    /** 칸 하나를 공허로: 위 두 층 비움 · 셋째 층 검은 바닥 (되돌릴 칸 목록에 더함) */
    static BlockState voidFloor;

    static void sinkCell(ServerLevel dim, BossMore.State s, BlockPos top, List<BlockPos> undo) {
        BlockState air = Blocks.AIR.defaultBlockState();
        // 26.3 에는 색 블록 필드가 없음 (Blocks.BLACK_CONCRETE — CI 51929740403) → 이름으로
        if (voidFloor == null) voidFloor = mmorpg.fabric.quest.Theater.state("black_concrete", Blocks.BLACKSTONE);
        s.edits.set(dim, top, air);
        s.edits.set(dim, top.below(), air);
        s.edits.set(dim, top.below(2), voidFloor);
        undo.add(top);
        undo.add(top.below());
        undo.add(top.below(2));
    }

    /** 떨어져 나가는 바닥 조각 (모양만 — 한 칸) */
    static void chunk(Vfx.Fx fx, ServerLevel dim, BlockPos top, Vec3 c) {
        String item = BuiltInRegistries.ITEM.getKey(dim.getBlockState(top).getBlock().asItem()).toString();
        if (item.equals("minecraft:air")) item = "minecraft:polished_blackstone";
        Vec3 at = new Vec3(top.getX() + 0.5, c.y - 0.5, top.getZ() + 0.5);
        Quaternionf q0 = new Quaternionf();
        Quaternionf q1 = new Quaternionf().rotateY((float) (random() * TAU)).rotateX((float) ((random() - 0.5) * 1.6)).rotateZ((float) ((random() - 0.5) * 1.6));
        String id = item;
        Vfx.Prop p = fx.prop(id, at, x -> x.to(at, q0, 1.0, 0));
        p.to(new Vec3(at.x, at.y - 7, at.z), q1, 0.55, 18);
        fx.on(fx.age() + 18, p::remove);
    }

    /** 공허에 빠진 사람: 다치고 어둠 · to 로 튕겨 나옴 (cd 틱에 한 번) */
    static boolean voidHit(Bosses.Unit u, BossMore.State s, ServerPlayer p, Vec3 to, Map<UUID, Long> cd, long now) {
        Obj d = s.d("void");
        Long last = cd.get(p.getUUID());
        if (last != null && now - last < (long) d.num("cd")) return false;
        cd.put(p.getUUID(), now);
        boolean hit = BossKit.bossHit(u, p, d.num("damage"), Opt.of("noSource", true));
        if (hit) p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, (int) d.num("dark"), 0, false, true));
        u.dim.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 30, 0.4, 0.8, 0.4, 0.08);
        if (to != null) BossWorm.movePlayer(p, to);
        play(u.dim, "entity.enderman.teleport", p.position(), 0.6, 0.9);
        return hit;
    }

    // ------------------------------------------------------------ 차원 붕괴

    /** 고리 하나 (r0 ~ r1): 바닥 칸 · 예고 틱 · 무너지는 틱 · 다시 잇는 틱 */
    static final class Ring {
        final double r0;
        final double r1;
        final List<BlockPos> cells = new ArrayList<>();
        final List<BlockPos> undo = new ArrayList<>();
        long warnAt;
        long fallAt;
        long backAt;
        boolean warned;
        boolean fell;
        boolean back;

        Ring(double r0, double r1) {
            this.r0 = r0;
            this.r1 = r1;
        }
    }

    /** 한 물결 (out = 바깥부터 · 아니면 가운데부터): 고리들 · 남는 곳 (섬 반지름 · 담장 띠 안쪽 반지름) */
    static final class Wave {
        final boolean out;
        final List<Ring> rings = new ArrayList<>();
        final Set<Long> holes = new HashSet<>();
        long plantAt;
        boolean planted;
        double keep;

        Wave(boolean out) {
            this.out = out;
        }
    }

    static final class Collapse {
        final Vfx.Fx fx;
        final List<Wave> waves = new ArrayList<>();
        final Map<UUID, Long> cd = new HashMap<>();
        long appearAt;
        boolean appeared;
        long endAt;
        int falls;
        int voided;

        Collapse(Vfx.Fx fx) {
            this.fx = fx;
        }
    }

    int collapse(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        Obj d = s.d("collapse");
        BossVoidKnight.M m = BossVoidKnight.mem(u);
        if (m == null) return 0;
        ServerLevel dim = u.dim;
        Vec3 c = enc.center;
        double R = arenaR(u) - 1;
        Collapse C = new Collapse(BossMore.fx(s, c, 2400));
        int vanish = (int) d.num("vanish");
        int hidden = (int) d.num("hidden");
        int plant = (int) d.num("plant");
        double band = d.num("band");
        // 칸 모으기 (한 번): 가운데에서 거리
        List<BlockPos> all = new ArrayList<>();
        List<Double> dist = new ArrayList<>();
        int r0 = (int) Math.ceil(R);
        for (int dx = -r0; dx <= r0; dx++) {
            for (int dz = -r0; dz <= r0; dz++) {
                int x = (int) Math.floor(c.x) + dx;
                int z = (int) Math.floor(c.z) + dz;
                double r = Math.hypot(x + 0.5 - c.x, z + 0.5 - c.z);
                if (r > R) continue;
                BlockPos top = floorCell(dim, c, x, z);
                if (top == null) continue;
                all.add(top);
                dist.add(r);
            }
        }
        if (all.size() < 20) return 0;
        long t = now + vanish + hidden;
        C.appearAt = t;
        // 첫 물결: 바깥부터 섬 (keep) 까지
        Wave w1 = new Wave(true);
        w1.keep = d.num(s.phase2 ? "keep2" : "keep");
        w1.plantAt = t + 9;
        long fall0 = w1.plantAt + plant + (long) d.num("warn");
        int step = (int) d.num("step");
        int i = 0;
        for (double hi = R; hi > w1.keep + 0.01; hi -= band, i++) {
            Ring g = new Ring(Math.max(w1.keep, hi - band), hi);
            g.fallAt = fall0 + (long) i * step;
            g.warnAt = g.fallAt - (long) d.num("warn");
            w1.rings.add(g);
        }
        long last = w1.rings.get(w1.rings.size() - 1).fallAt;
        long back0 = last + (long) d.num("hold");
        for (int k = 0; k < w1.rings.size(); k++) w1.rings.get(w1.rings.size() - 1 - k).backAt = back0 + (long) k * (int) d.num("reform");
        long end = back0 + (long) (w1.rings.size() - 1) * (int) d.num("reform");
        C.waves.add(w1);
        // 2페이즈: 가운데부터 담장 띠 (rim) 안쪽까지
        if (s.phase2) {
            Wave w2 = new Wave(false);
            double rim = R - d.num("rim");
            w2.keep = rim;
            w2.plantAt = end + 20;
            long f2 = w2.plantAt + plant + (long) d.num("warn2");
            int step2 = (int) d.num("step2");
            int j = 0;
            for (double lo = 1.3; lo < rim - 0.01; lo += band, j++) {
                Ring g = new Ring(lo, Math.min(rim, lo + band));
                g.fallAt = f2 + (long) j * step2;
                g.warnAt = g.fallAt - (long) d.num("warn2");
                w2.rings.add(g);
            }
            long last2 = w2.rings.get(w2.rings.size() - 1).fallAt;
            long b2 = last2 + (long) d.num("hold");
            for (int k = 0; k < w2.rings.size(); k++) w2.rings.get(w2.rings.size() - 1 - k).backAt = b2 + (long) k * (int) d.num("reform");
            end = b2 + (long) (w2.rings.size() - 1) * (int) d.num("reform");
            C.waves.add(w2);
        }
        for (int k = 0; k < all.size(); k++) {
            double r = dist.get(k);
            for (Wave w : C.waves) {
                for (Ring g : w.rings) {
                    if (r >= g.r0 && r < g.r1 + (g.r1 >= R - 0.01 ? 0.6 : 0)) {
                        g.cells.add(all.get(k));
                        break;
                    }
                }
            }
        }
        C.endAt = end + 12;
        int total = (int) (C.endAt - now) + 10;
        s.data = C;
        // 균열로 사라짐 → 가운데에 나타남
        Vec3 from = BossVoidKnight.feetOf(u);
        m.body.want = null;
        u.api.anim(u, "vanish", null, ATK, "0");
        BossVoidKnight.rift(dim, up(from, 2.2), 2.0, (vanish + 6) / 20.0);
        sound(u, snd(u, "vanish"), from, 0.6, 1);
        u.api.cast(u, "more_collapse", total, step(total - 1, (x, n) -> {}));
        BossMore.later(u, vanish, (x, n) -> {
            BossVoidKnight.M xm = BossVoidKnight.mem(x);
            xm.vanished = true;
            x.immune = true;
            if (x.boss != null && !x.boss.isRemoved()) x.boss.setInvisible(true);
            BossVoidKnight.rift(x.dim, up(c, 2.4), 2.6, (hidden + 10) / 20.0);
            x.dim.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y + 2, c.z, 40, 0.6, 1.4, 0.6, 0.05);
            sound(x, snd(x, "rift"), c, 0.7, 1.2);
        });
        BossMore.explain(u, "collapse", "§5[보스] 차원 붕괴: §f공허 기사가 가운데에 칼을 꽂으면 바닥이 §5바깥 고리부터§f 공허로 무너집니다 — 가운데 섬으로 모이세요 (공허에 빠지면 다치고 어둠)"
                + (s.phase2 ? " §7(다시 꽂으면 이번엔 가운데부터 — 담장 둘레로)" : ""));
        return total;
    }

    static void collapseTick(Bosses.Enc enc, BossMore.State s, Collapse C, long now) {
        Obj d = s.d("collapse");
        Bosses.Unit u = enc;
        BossVoidKnight.M m = BossVoidKnight.mem(u);
        if (m == null) return;
        ServerLevel dim = enc.dim;
        Vec3 c = enc.center;
        double R = arenaR(u) - 1;
        if (!C.appeared && now >= C.appearAt) {
            C.appeared = true;
            // 가운데에 나타남 (사람들 쪽을 보며)
            Vec3 cen = BossMore.centroid(fighters(enc), add(c, dirOf(random() * TAU), 5));
            double yaw = BossMore.angOf(BossMore.dirTo(c, cen));
            BossVoidKnight.Body b = m.body;
            b.x = c.x;
            b.z = c.z;
            b.h = 0;
            b.yaw = yaw;
            b.want = yaw;
            BossVoidKnight.place(u);
            m.vanished = false;
            u.immune = false;
            if (u.boss != null && !u.boss.isRemoved()) u.boss.setInvisible(false);
            u.api.anim(u, "appear", null, ATK, "0");
            SkillFx.burst(dim, up(c, 2.4), VIOLET, 2.6, 0.35);
            sound(u, "entity.warden.attack_impact", c, 1.2, 0.7);
        }
        for (Wave w : C.waves) {
            if (!w.planted && now >= w.plantAt) {
                w.planted = true;
                u.api.anim(u, "rend", null, ATK, "0");
                sound(u, snd(u, "summon"), c, 0.8, 1.2);
                int plant = (int) d.num("plant");
                BossMore.later(u, plant, (x, n) -> plantFx(x, s, C, w));
                // 영상: 찍는 사람을 남는 곳으로 (섬 · 담장 띠)
                if (s.filmHome != null) {
                    for (ServerPlayer p : fighters(enc)) {
                        double r = w.out ? Math.max(2.5, w.keep - 2.5) : w.keep + 2.2;
                        double a = Math.atan2(p.getZ() - c.z, p.getX() - c.x);
                        if (hdist(p.position(), c) < 1) a = random() * TAU;
                        MoreKraken.glide(u, s, p, add(c, dirOf(a), r), Math.max(12, plant + 12));
                    }
                }
            }
            for (Ring g : w.rings) {
                if (!g.warned && now >= g.warnAt) {
                    g.warned = true;
                    warnRing(u, s, C, w, g);
                }
                if (!g.fell && now >= g.fallAt) {
                    g.fell = true;
                    fallRing(u, s, C, w, g);
                }
                if (g.fell && !g.back && now >= g.backAt) {
                    g.back = true;
                    backRing(u, s, C, w, g);
                }
            }
            // 공허에 빠진 사람: 남는 곳 쪽으로 튕겨 나옴
            if (now % 2 == 0 && !w.holes.isEmpty()) {
                for (ServerPlayer p : fighters(enc)) {
                    if (p.getY() > c.y + 0.6 || p.getY() < c.y - 6) continue;
                    if (!w.holes.contains(col((int) Math.floor(p.getX()), (int) Math.floor(p.getZ())))) continue;
                    double a = Math.atan2(p.getZ() - c.z, p.getX() - c.x);
                    double r = w.out ? Math.max(2.0, w.keep - 1.2) : Math.min(R - 0.6, w.keep + 1.4);
                    Vec3 to = new Vec3(c.x + Math.cos(a) * r, c.y + 0.05, c.z + Math.sin(a) * r);
                    if (voidHit(u, s, p, to, C.cd, now)) C.voided++;
                }
            }
        }
        if (now >= C.endAt) {
            s.data = null;
            u.api.anim(u, "rend_rec", null, ATK, null);
        }
    }

    /** 칼이 꽂힘: 보랏빛 충격 · 균열 줄 · 남는 곳 테 (섬 · 담장 띠) */
    static void plantFx(Bosses.Unit u, BossMore.State s, Collapse C, Wave w) {
        ServerLevel dim = u.dim;
        Vec3 c = u.enc.center;
        BossVoidKnight.impact(u, c, 5.0);
        for (int i = 0; i < 6; i++) {
            double a = i * TAU / 6 + random() * 0.4;
            SkillFx.fx(dim, "rpg:ground_crack", up(add(c, dirOf(a), 6 + random() * 10), 0.06), Opt.of("dir", Vec3.ZERO, "size", 4.0 + random() * 3, "life", 2.4, "spin",
                    random() * 360, "color", DEEP, "alpha", 0.9));
        }
        int life = (int) Math.max(20, w.rings.get(w.rings.size() - 1).backAt - Tasks.now());
        BossKit.disc(dim, c, w.keep, life, SAFE, Opt.of("fill", false, "alpha", 0.95));
        if (!w.out) BossKit.disc(dim, c, arenaR(u) - 1, life, SAFE, Opt.of("fill", false, "alpha", 0.7));
        sound(u, snd(u, "heavy"), c, 0.7, 1.4);
        sound(u, snd(u, "cross"), c, 1.4, 0.6);
    }

    /** 예고: 고리 바깥 테 (보라) · 금 · 위로 오르는 공허 알갱이 */
    static void warnRing(Bosses.Unit u, BossMore.State s, Collapse C, Wave w, Ring g) {
        ServerLevel dim = u.dim;
        Vec3 c = u.enc.center;
        int life = (int) (g.fallAt - g.warnAt) + 2;
        BossKit.disc(dim, c, w.out ? g.r0 : g.r1, life, MARK, Opt.of("fill", false, "alpha", 0.95));
        int n = Math.min(18, Math.max(4, g.cells.size() / 18));
        for (int i = 0; i < n && !g.cells.isEmpty(); i++) {
            BlockPos q = g.cells.get((int) (random() * g.cells.size()));
            Vec3 at = new Vec3(q.getX() + 0.5, c.y + 0.06, q.getZ() + 0.5);
            SkillFx.fx(dim, "rpg:ground_crack", at, Opt.of("dir", Vec3.ZERO, "size", 1.8 + random() * 1.2, "life", life / 20.0 + 0.3, "spin", random() * 360, "color", VIOLET,
                    "alpha", 0.95));
            if (i % 2 == 0) dim.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 0.2, at.z, 6, 0.5, 0.1, 0.5, 0.02);
        }
        if (g == w.rings.get(0) || w.rings.indexOf(g) % 2 == 0) play(dim, "block.deepslate.break", add(c, dirOf(random() * TAU), (g.r0 + g.r1) / 2), 0.6, 0.9);
    }

    /** 무너짐: 칸들을 공허로 · 떨어지는 조각 · 알갱이 · 소리 */
    static void fallRing(Bosses.Unit u, BossMore.State s, Collapse C, Wave w, Ring g) {
        ServerLevel dim = u.dim;
        Vec3 c = u.enc.center;
        int chunks = 0;
        int every = Math.max(1, g.cells.size() / 14);
        for (int i = 0; i < g.cells.size(); i++) {
            BlockPos q = g.cells.get(i);
            if (i % every == 0 && chunks < 14) {
                chunk(C.fx, dim, q, c);
                chunks++;
            }
            sinkCell(dim, s, q, g.undo);
            w.holes.add(col(q.getX(), q.getZ()));
            if (i % 9 == 0) dim.sendParticles(ParticleTypes.REVERSE_PORTAL, q.getX() + 0.5, c.y - 0.5, q.getZ() + 0.5, 4, 0.4, 0.4, 0.4, 0.06);
        }
        C.falls++;
        Vec3 mid = add(c, dirOf(random() * TAU), (g.r0 + g.r1) / 2);
        play(dim, "block.deepslate_bricks.break", mid, 0.5, 1.6);
        sound(u, snd(u, "rift"), mid, 0.5, 0.8);
    }

    /** 다시 이어짐: 블록을 되돌림 · 빛 알갱이 */
    static void backRing(Bosses.Unit u, BossMore.State s, Collapse C, Wave w, Ring g) {
        ServerLevel dim = u.dim;
        Vec3 c = u.enc.center;
        // 아직 구멍 속에 있는 사람은 바닥 위로
        for (ServerPlayer p : fighters(u.enc)) {
            if (p.getY() > c.y - 0.3) continue;
            long k = col((int) Math.floor(p.getX()), (int) Math.floor(p.getZ()));
            boolean in = false;
            for (BlockPos q : g.cells) if (col(q.getX(), q.getZ()) == k) in = true;
            if (in) BossWorm.movePlayer(p, new Vec3(p.getX(), c.y + 0.05, p.getZ()));
        }
        s.edits.restore(dim, g.undo);
        g.undo.clear();
        for (BlockPos q : g.cells) w.holes.remove(col(q.getX(), q.getZ()));
        int n = Math.min(14, Math.max(3, g.cells.size() / 24));
        for (int i = 0; i < n && !g.cells.isEmpty(); i++) {
            BlockPos q = g.cells.get((int) (random() * g.cells.size()));
            dim.sendParticles(ParticleTypes.END_ROD, q.getX() + 0.5, c.y + 0.3, q.getZ() + 0.5, 2, 0.3, 0.1, 0.3, 0.02);
        }
        if (w.rings.indexOf(g) % 2 == 0) play(dim, "block.respawn_anchor.charge", add(c, dirOf(random() * TAU), (g.r0 + g.r1) / 2), 1.4, 0.4);
    }

    // ------------------------------------------------------------ 공허의 발자국

    static final class Brand {
        final ServerPlayer p;
        Vfx.Sprite mark;
        long until;
        boolean done;

        Brand(ServerPlayer p) {
            this.p = p;
        }
    }

    /** 무너질 칸 (밟은 뒤 delay 틱) · 다시 이어질 틱 */
    static final class Cell {
        final BlockPos top;
        final List<BlockPos> undo = new ArrayList<>();
        long fallAt;
        long backAt;
        boolean fell;
        boolean back;

        Cell(BlockPos top) {
            this.top = top;
        }
    }

    static final class Steps {
        final Vfx.Fx fx;
        final List<Brand> brands = new ArrayList<>();
        final Map<Long, Cell> cells = new HashMap<>();
        final Set<Long> holes = new HashSet<>();
        final Map<UUID, Long> cd = new HashMap<>();
        int flying;
        int falls;
        int voided;
        long endAt;

        Steps(Vfx.Fx fx) {
            this.fx = fx;
        }
    }

    int footprints(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        Obj d = s.d("footprints");
        BossVoidKnight.M m = BossVoidKnight.mem(u);
        if (m == null) return 0;
        List<ServerPlayer> fs = new ArrayList<>();
        for (ServerPlayer p : fighters(enc)) if (Math.abs(p.getY() - enc.center.y) < 4) fs.add(p);
        if (fs.isEmpty()) return 0;
        int n = fs.size();
        int k = s.phase2 ? n : Math.max(1, (int) Math.round(n / 2.0));
        // 멀리 있는 사람부터 (붙어 싸우는 사람 하나는 남김)
        Vec3 bp = BossVoidKnight.feetOf(u);
        Map<ServerPlayer, Double> far = new HashMap<>();
        for (ServerPlayer p : fs) far.put(p, hdist(p.position(), bp) + random() * 0.4);
        List<ServerPlayer> order = new ArrayList<>(fs);
        order.sort((p, q) -> Double.compare(far.get(q), far.get(p)));
        List<ServerPlayer> targets = new ArrayList<>(order.subList(0, k));
        int launch = (int) d.num("launch");
        int fly = (int) d.num("fly");
        int time = (int) d.num(s.phase2 ? "time2" : "time");
        int delay = (int) d.num(s.phase2 ? "delay2" : "delay");
        int hold = (int) d.num("hold");
        Steps P = new Steps(BossMore.fx(s, enc.center, 2400));
        P.flying = targets.size();
        P.endAt = now + launch + fly + time + delay + hold + 10;
        int total = launch + fly + time + 10;
        s.data = P;
        Vec3 cen = BossMore.centroid(targets, BossVoidKnight.feetOf(u));
        m.body.want = BossMore.angOf(BossMore.dirTo(bp, cen));
        u.api.anim(u, "brand", null, ATK, "0");
        u.api.cast(u, "more_footprints", launch + 14, step(launch + 13, (x, nn) -> {}));
        sound(u, snd(u, "roar"), BossVoidKnight.bodyOf(u), 1.2, 0.6);
        BossMore.explain(u, "footprints", "§5[보스] 공허의 발자국: §f눈 표식이 붙은 사람이 밟은 바닥은 잠시 뒤 공허로 무너집니다 — 표식이 있으면 §5멈추지 말고§f 사람들에게서 떨어져 걸으세요. "
                + "다른 사람은 그 길을 피하세요" + (s.phase2 ? " §7(모두에게 · 더 빨리)" : ""));
        BossMore.later(u, launch, (x, nn) -> launchMarks(x, s, P, targets, fly, time));
        return Math.max(total, (int) (P.endAt - now));
    }

    /** 왼손에서 눈 표식이 날아감 (fly 틱) */
    static void launchMarks(Bosses.Unit u, BossMore.State s, Steps P, List<ServerPlayer> targets, int fly, int time) {
        ServerLevel dim = u.dim;
        Vec3 b = BossVoidKnight.bodyOf(u);
        double h = BossKit.bossSize(u.def).height();
        Vec3 hand = new Vec3(b.x, b.y + h * 0.62, b.z);
        dim.sendParticles(ParticleTypes.REVERSE_PORTAL, hand.x, hand.y, hand.z, 30, 0.4, 0.4, 0.4, 0.1);
        sound(u, snd(u, "rift"), hand, 1.3, 0.8);
        for (ServerPlayer p : targets) {
            Vfx.Sprite orb = P.fx.sprite("bm_voidmark", hand).size(1.6).play(P.fx.age(), 0, 2, 6, true);
            int steps = Math.max(1, fly / 2);
            for (int i = 1; i <= steps; i++) {
                double t = i / (double) steps;
                P.fx.on(P.fx.age() + (i - 1) * 2, () -> {
                    Vec3 head = new Vec3(p.getX(), p.getY() + 2.3, p.getZ());
                    Vec3 mid = hand.add(head).scale(0.5).add(0, 3, 0);
                    Vec3 at = hand.scale((1 - t) * (1 - t)).add(mid.scale(2 * t * (1 - t))).add(head.scale(t * t));
                    orb.to(at, 1.6 - 0.8 * t, 2);
                });
            }
            BossMore.later(u, fly, (x, nn) -> {
                orb.remove();
                P.flying--;
                if (p.isRemoved() || !p.isAlive()) return;
                Brand B = new Brand(p);
                B.until = Tasks.now() + time;
                B.mark = P.fx.sprite("bm_voidmark", new Vec3(p.getX(), p.getY() + 2.3, p.getZ())).size(0.8).play(P.fx.age(), 0, 2, 6, true);
                P.brands.add(B);
                x.dim.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1.4, p.getZ(), 16, 0.3, 0.5, 0.3, 0.06);
                play(x.dim, "entity.enderman.stare", p.position(), 1.6, 0.5);
                // 영상: 표식이 있는 동안 둘레를 크게 돌며 걸음 (지나간 길이 뒤에서 무너짐)
                if (s.filmHome != null) {
                    Vec3 c = x.enc.center;
                    double r = Math.max(10, Math.min(20, hdist(p.position(), c)));
                    double a0 = Math.atan2(p.getZ() - c.z, p.getX() - c.x);
                    for (int i = 0; i * 10 < time; i++) {
                        double a = a0 + (i + 1) * 0.16;
                        Vec3 to = add(c, dirOf(a), r);
                        BossMore.later(x, i * 10, (y, nn2) -> MoreKraken.glide(y, s, p, to, 10));
                    }
                }
            });
        }
    }

    static void stepsTick(Bosses.Enc enc, BossMore.State s, Steps P, long now) {
        Obj d = s.d("footprints");
        Bosses.Unit u = enc;
        ServerLevel dim = enc.dim;
        Vec3 c = enc.center;
        double R = arenaR(u) - 1;
        int delay = (int) d.num(s.phase2 ? "delay2" : "delay");
        int hold = (int) d.num("hold");
        List<ServerPlayer> fs = fighters(enc);
        // 표식: 머리 위를 따라감 · 밟은 칸 (둘레 + 모양) 을 무너질 칸으로
        for (Brand B : P.brands) {
            if (B.done) continue;
            ServerPlayer p = B.p;
            if (p.isRemoved() || !p.isAlive() || !fs.contains(p) || now >= B.until) {
                B.done = true;
                if (B.mark != null) {
                    B.mark.fade(P.fx.age(), 6);
                    Vfx.Sprite mk = B.mark;
                    BossMore.later(u, 7, (x, nn) -> mk.remove());
                }
                B.mark = null;
                continue;
            }
            if (B.mark != null) B.mark.to(new Vec3(p.getX(), p.getY() + 2.3, p.getZ()), 0.8, 1);
            if (now % 4 == 0) dim.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 0.2, p.getZ(), 2, 0.25, 0.05, 0.25, 0.01);
            if (p.getY() > c.y + 3 || p.getY() < c.y - 3) continue;
            int px = (int) Math.floor(p.getX());
            int pz = (int) Math.floor(p.getZ());
            int[][] plus = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] o : plus) {
                int x = px + o[0];
                int z = pz + o[1];
                long key = col(x, z);
                if (P.cells.containsKey(key)) continue;
                if (Math.hypot(x + 0.5 - c.x, z + 0.5 - c.z) > R) continue;
                BlockPos top = floorCell(dim, c, x, z);
                if (top == null) continue;
                Cell q = new Cell(top);
                q.fallAt = now + delay;
                q.backAt = q.fallAt + hold;
                P.cells.put(key, q);
                Vec3 at = new Vec3(x + 0.5, c.y + 0.07, z + 0.5);
                SkillFx.fx(dim, "rpg:tele_fill", at, Opt.of("dir", Vec3.ZERO, "size", 0.95, "life", delay / 20.0, "color", MARK, "alpha", 0.6, "grow", 1.0));
                if (o[0] == 0 && o[1] == 0) SkillFx.fx(dim, "rpg:ground_crack", at, Opt.of("dir", Vec3.ZERO, "size", 1.3, "life", delay / 20.0 + 0.2, "spin", random() * 360,
                        "color", VIOLET, "alpha", 0.9));
            }
        }
        // 무너짐 · 다시 이어짐
        List<Long> doneKeys = new ArrayList<>();
        for (Map.Entry<Long, Cell> e : P.cells.entrySet()) {
            Cell q = e.getValue();
            if (!q.fell && now >= q.fallAt) {
                q.fell = true;
                if (random() < 0.4) chunk(P.fx, dim, q.top, c);
                sinkCell(dim, s, q.top, q.undo);
                P.holes.add(e.getKey());
                P.falls++;
                dim.sendParticles(ParticleTypes.REVERSE_PORTAL, q.top.getX() + 0.5, c.y - 0.4, q.top.getZ() + 0.5, 5, 0.3, 0.3, 0.3, 0.05);
                if (P.falls % 6 == 1) play(dim, "block.deepslate.break", new Vec3(q.top.getX() + 0.5, c.y, q.top.getZ() + 0.5), 0.7, 0.6);
            }
            if (q.fell && !q.back && now >= q.backAt) {
                // 구멍 속 사람은 바닥 위로
                for (ServerPlayer p : fs) {
                    if (p.getY() > c.y - 0.3) continue;
                    if ((int) Math.floor(p.getX()) == q.top.getX() && (int) Math.floor(p.getZ()) == q.top.getZ()) BossWorm.movePlayer(p, new Vec3(p.getX(), c.y + 0.05, p.getZ()));
                }
                q.back = true;
                s.edits.restore(dim, q.undo);
                q.undo.clear();
                P.holes.remove(e.getKey());
                doneKeys.add(e.getKey());
                dim.sendParticles(ParticleTypes.END_ROD, q.top.getX() + 0.5, c.y + 0.3, q.top.getZ() + 0.5, 1, 0.2, 0.05, 0.2, 0.01);
            }
        }
        // 다시 이어진 칸은 목록에서 (표식이 남았으면 다시 밟을 수 있게)
        for (Long kk : doneKeys) P.cells.remove(kk);
        // 공허에 빠진 사람: 가장 가까운 성한 바닥으로 튕겨 나옴
        if (now % 2 == 0 && !P.holes.isEmpty()) {
            for (ServerPlayer p : fs) {
                if (p.getY() > c.y + 0.6 || p.getY() < c.y - 6) continue;
                int px = (int) Math.floor(p.getX());
                int pz = (int) Math.floor(p.getZ());
                if (!P.holes.contains(col(px, pz))) continue;
                Vec3 to = nearestSolid(dim, c, P, px, pz, R);
                if (voidHit(u, s, p, to, P.cd, now)) P.voided++;
            }
        }
        boolean live = P.flying > 0;
        for (Brand B : P.brands) if (!B.done) live = true;
        if (!live && P.cells.isEmpty() && (now >= P.endAt || !P.brands.isEmpty())) s.data = null;
    }

    /** (px, pz) 둘레에서 무너지지 않은 가장 가까운 바닥 칸 위 (없으면 null — 제자리에서 바닥 높이로) */
    static Vec3 nearestSolid(ServerLevel dim, Vec3 c, Steps P, int px, int pz, double R) {
        for (int r = 1; r <= 4; r++) {
            Vec3 best = null;
            double bd = 1e9;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int x = px + dx;
                    int z = pz + dz;
                    long key = col(x, z);
                    if (P.holes.contains(key)) continue;
                    Cell q = P.cells.get(key);
                    if (q != null && !q.fell && q.fallAt - Tasks.now() < 4) continue;
                    if (Math.hypot(x + 0.5 - c.x, z + 0.5 - c.z) > R) continue;
                    if (floorCell(dim, c, x, z) == null) continue;
                    double dd = dx * dx + dz * dz;
                    if (dd < bd) {
                        bd = dd;
                        best = new Vec3(x + 0.5, c.y + 0.05, z + 0.5);
                    }
                }
            }
            if (best != null) return best;
        }
        return new Vec3(px + 0.5, c.y + 0.05, pz + 0.5);
    }

    // ------------------------------------------------------------ 싸움터: 밤 · 하늘의 균열 · 떠도는 조각

    static final class Floater {
        Vfx.Prop prop;
        Vec3 base;
        double phase;
        double spin;
        Quaternionf rot = new Quaternionf();
    }

    static final class Stage {
        Vfx.Fx fx;
        final List<Vfx.Sprite> rifts = new ArrayList<>();
        final List<Floater> debris = new ArrayList<>();
        boolean big;
    }

    static void rifts(Bosses.Enc enc, BossMore.State s, Stage g, int n) {
        Obj d = s.d("stage");
        Vec3 c = enc.center;
        double R = arenaR(enc);
        for (int i = 0; i < n; i++) {
            double a = random() * TAU;
            double dist = R + d.num("riftFar") + random() * 14;
            double size = d.num("riftSize") * (0.75 + random() * 0.5);
            Vec3 at = new Vec3(c.x + Math.cos(a) * dist, c.y + d.num("riftHeight") + random() * 10, c.z + Math.sin(a) * dist);
            Vfx.Sprite sp = g.fx.sprite("bm_rift", at).size(size).alpha(0.0).vertical().play(g.fx.age(), 0, 2, 14, true);
            int delay = (int) (random() * 40);
            g.fx.on(g.fx.age() + delay, () -> sp.alpha(0.85));
            g.rifts.add(sp);
        }
    }

    static void debris(Bosses.Enc enc, BossMore.State s, Stage g, int n) {
        Obj d = s.d("stage");
        Vec3 c = enc.center;
        double R = arenaR(enc);
        for (int i = 0; i < n; i++) {
            Floater f = new Floater();
            double a = random() * TAU;
            double dist = R + 4 + random() * d.num("debrisFar");
            f.base = new Vec3(c.x + Math.cos(a) * dist, c.y + 3 + random() * d.num("debrisHeight"), c.z + Math.sin(a) * dist);
            f.phase = random() * TAU;
            f.spin = (random() - 0.5) * 0.6;
            f.rot = new Quaternionf().rotateY((float) (random() * TAU)).rotateX((float) (random() * 0.8));
            double size = 1.2 + random() * 2.6;
            Quaternionf r0 = new Quaternionf(f.rot);
            Vec3 b0 = f.base;
            f.prop = g.fx.prop(DEBRIS[(int) (random() * DEBRIS.length)], b0, x -> x.to(b0, r0, size, 0));
            g.debris.add(f);
        }
    }

    static void stageTick(Bosses.Enc enc, BossMore.State s, Stage g, long now) {
        Obj d = s.d("stage");
        ServerLevel dim = enc.dim;
        if (now % 10 == 0) {
            long sky = (long) d.num(g.big ? "sky2" : "sky");
            for (ServerPlayer p : fighters(enc)) BossSky.show(p, sky);
        }
        // 떠도는 조각: 40틱마다 천천히 오르내리며 돎
        if (now % 40 == 0) {
            for (Floater f : g.debris) {
                f.phase += 0.9;
                f.rot = new Quaternionf(f.rot).rotateY((float) (f.spin * (g.big ? 1.6 : 1.0))).rotateX((float) (f.spin * 0.4));
                Vec3 at = new Vec3(f.base.x, f.base.y + Math.sin(f.phase) * 1.2, f.base.z);
                f.prop.to(at, f.rot, -1, 40);
            }
        }
        // 공허 알갱이 (싸우는 사람 둘레)
        if (now % (g.big ? 3 : 5) == 0) {
            for (ServerPlayer p : fighters(enc)) {
                double x = p.getX() + (random() - 0.5) * 14;
                double z = p.getZ() + (random() - 0.5) * 14;
                dim.sendParticles(ParticleTypes.REVERSE_PORTAL, x, enc.center.y + 0.3 + random() * 2, z, 2, 0.5, 0.3, 0.5, 0.02);
            }
        }
        // 균열이 가끔 일렁임
        if (now % 50 == 0 && !g.rifts.isEmpty()) {
            Vfx.Sprite sp = g.rifts.get((int) (random() * g.rifts.size()));
            sp.alpha(1.0);
            g.fx.on(g.fx.age() + 16, () -> sp.alpha(0.85));
        }
    }

    // ------------------------------------------------------------ 시험

    /** 차원 붕괴: 물결 [바깥부터 1 · 0, 남는 반지름] · 고리 [물결, r0, r1, 예고 틱, 무너지는 틱, 다시 잇는 틱, 칸 수] · 무너진 고리 수 · 공허에 빠진 수 */
    public static List<double[]> rings(Bosses.Enc enc) {
        List<double[]> out = new ArrayList<>();
        if (enc.more != null && enc.more.data instanceof Collapse C) {
            for (int i = 0; i < C.waves.size(); i++) {
                for (Ring g : C.waves.get(i).rings) out.add(new double[] {i, g.r0, g.r1, g.warnAt, g.fallAt, g.backAt, g.cells.size()});
            }
        }
        return out;
    }

    public static double keep(Bosses.Enc enc, int wave) {
        return enc.more != null && enc.more.data instanceof Collapse C && wave < C.waves.size() ? C.waves.get(wave).keep : -1;
    }

    public static int falls(Bosses.Enc enc) {
        if (enc.more != null && enc.more.data instanceof Collapse C) return C.falls;
        if (enc.more != null && enc.more.data instanceof Steps P) return P.falls;
        return 0;
    }

    public static int voided(Bosses.Enc enc) {
        if (enc.more != null && enc.more.data instanceof Collapse C) return C.voided;
        if (enc.more != null && enc.more.data instanceof Steps P) return P.voided;
        return 0;
    }

    /** 공허의 발자국: 표식이 있는 사람 · 무너질 · 무너진 칸 수 */
    public static List<ServerPlayer> branded(Bosses.Enc enc) {
        List<ServerPlayer> out = new ArrayList<>();
        if (enc.more != null && enc.more.data instanceof Steps P) for (Brand B : P.brands) if (!B.done) out.add(B.p);
        return out;
    }

    public static int pending(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Steps P ? P.cells.size() : 0;
    }

    public static int holes(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Steps P ? P.holes.size() : 0;
    }

    public static int rifts(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g ? g.rifts.size() : 0;
    }

    public static int debris(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g ? g.debris.size() : 0;
    }

    public static boolean bigStage(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g && g.big;
    }
}
