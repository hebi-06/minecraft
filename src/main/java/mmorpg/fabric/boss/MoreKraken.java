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
import mmorpg.fabric.Tasks;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.mob.RpgEntities;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-26 크라켄 덧붙임 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘" — {@link BossMore}, 수치는 BOSSES.kraken.more).
 * <ul>
 * <li>여덟 팔의 포옹 (embrace — 필드를 덮는 큰 광역기): 크라켄이 팔을 활짝 폄 (새 동작 embrace) → 필드 가장자리 여덟 곳에서 거대한 촉수가 솟음 (촉수 소품 × scale) →
 * 물결마다 들린 촉수 하나만 남기고 일곱이 가운데 쪽으로 내려침 (새 소품 동작 smash). 들린 촉수 쪽 부채꼴 (45° · 가운데 inner 칸 밖) 만 안전 — 안전한 자리는 물결마다
 * 옆 칸으로 돎 (2페이즈는 도중에 반대로)</li>
 * <li>숨 참기 (deluge — 규칙 있는 기믹): 크라켄이 바다를 부름 (새 동작 deluge) → 물이 머리 위까지 차오름 (물낯 그림 — 위 · 아래 두 장) → 물속에서는 숨 (화면의 바닐라
 * 공기 방울) 이 줄고 다 떨어지면 피해. 공기 방울 기둥에 들어가면 숨이 가득 차고 그 기둥은 터짐 (기둥 하나에 한 사람) → 다른 곳에 새 기둥</li>
 * <li>싸움터 (stage): 폭풍 — 싸우는 사람에게만 비 · 천둥 하늘 ({@link BossRain}) · 해 질 녘 ({@link BossSky}) · 필드 밖의 번개 · 수평선의 유령선 · 가장자리 물보라.
 * 체력 절반 아래: 큰 폭풍 (천둥 · 번개가 잦아짐 · 담장에도) · 유령선이 다가옴</li>
 * </ul>
 */
public final class MoreKraken implements BossMore.Add {
    static final double[] DANGER = {1.0, 0.3, 0.2};
    static final double[] SAFE = {0.3, 1.0, 0.85};
    static final double[] SEA_TOP = {0.22, 0.58, 0.92};
    static final double[] SEA_UNDER = {0.16, 0.46, 0.86};
    static final double[] AIR = {0.86, 0.97, 1.0};
    static final double[] SHAFT = {0.7, 0.95, 1.0};

    @Override
    public String key() {
        return "kraken";
    }

    @Override
    public List<String> ids() {
        return List.of("embrace", "deluge");
    }

    @Override
    public boolean forced() {
        return BossKraken.forceNext != null;
    }

    @Override
    public boolean free(Bosses.Unit u, BossMore.State s) {
        BossKraken.M m = BossKraken.mem(u);
        long now = Tasks.now();
        return m != null && s.data == null && m.adds == null && m.tide == null && m.whirl == null && m.gaze == null && m.grab == null && now >= m.bigUntil
                && now >= m.staggerUntil;
    }

    @Override
    public int start(Bosses.Unit u, String id, BossMore.State s, long now, List<ServerPlayer> list) {
        return switch (id) {
            case "embrace" -> embrace(u, s, now);
            case "deluge" -> deluge(u, s, now);
            default -> 0;
        };
    }

    @Override
    public void stageStart(Bosses.Enc enc, BossMore.State s) {
        stageBegin(enc, s);
    }

    @Override
    public void stagePhase(Bosses.Enc enc, BossMore.State s) {
        if (s.stage instanceof Stage g) stageBig(enc, s, g);
    }

    @Override
    public void tick(Bosses.Enc enc, BossMore.State s, long now) {
        if (s.data instanceof Deluge D) delugeTick(enc, s, D, now);
        if (s.stage instanceof Stage g) stageTick(enc, s, g, now);
    }

    @Override
    public void end(Bosses.Enc enc, BossMore.State s) {
        if (s.data instanceof Deluge D) breatheAll(D);
        s.data = null;
        if (s.stage instanceof Stage g) {
            for (ServerPlayer p : new ArrayList<>(g.rained)) BossRain.release(p);
            g.rained.clear();
        }
    }

    static Quaternionf faceDown() {
        return new Quaternionf().rotateX((float) (Math.PI / 2));
    }

    /** 영상: 찍는 사람을 ticks 틱 동안 to 로 걸려 옮김 (틱마다 조금씩) */
    static void glide(Bosses.Unit u, BossMore.State s, ServerPlayer p, Vec3 to0, int ticks) {
        if (s.filmHome == null || p == null) return;
        // 2026-12-26 닿는 곳이 기둥 · 담장 속이면 둘레의 빈 곳으로 (CI 51925231082 크라켄 영상: 기둥 속에서 화면이 검었음)
        Vec3 to = clearSpot(u.dim, to0);
        Vec3 from = p.position();
        int n = Math.max(1, ticks);
        for (int i = 1; i <= n; i++) {
            double t = i / (double) n;
            double e = t * t * (3 - 2 * t);
            Vec3 q = new Vec3(from.x + (to.x - from.x) * e, from.y, from.z + (to.z - from.z) * e);
            BossMore.later(u, i, (x, now) -> {
                if (!p.isRemoved()) p.teleportTo(p.level(), q.x, q.y, q.z, java.util.Set.of(), p.getYRot(), p.getXRot(), true);
            });
        }
    }

    /** 사람이 설 수 있는 곳 (발 · 머리 칸이 막히지 않음) — 막혔으면 둘레 (1 ~ 5칸, 12 쪽) 에서 가장 가까운 빈 곳, 없으면 그대로 */
    static Vec3 clearSpot(net.minecraft.server.level.ServerLevel level, Vec3 to) {
        if (open(level, to)) return to;
        for (int r = 1; r <= 5; r++) {
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6;
                Vec3 q = new Vec3(to.x + Math.cos(a) * r, to.y, to.z + Math.sin(a) * r);
                if (open(level, q)) return q;
            }
        }
        return to;
    }

    static boolean open(net.minecraft.server.level.ServerLevel level, Vec3 at) {
        for (double dy : new double[] {0.1, 1.0, 1.7}) {
            net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.containing(at.x, at.y + dy, at.z);
            if (!level.getBlockState(bp).getCollisionShape(level, bp).isEmpty()) return false;
        }
        return true;
    }

    // ------------------------------------------------------------ 여덟 팔의 포옹

    /** 가장자리의 거대한 촉수 하나 */
    record Arm(BedrockMob e, double ang, Vec3 base) {}

    static final class Embrace {
        final List<Arm> arms = new ArrayList<>();
        final int[] gaps;
        final long[] hits;
        final double inner;
        final double R;
        final double a0;

        Embrace(int waves, double inner, double R, double a0) {
            this.gaps = new int[waves];
            this.hits = new long[waves];
            this.inner = inner;
            this.R = R;
            this.a0 = a0;
        }

        double angOf(int k) {
            return a0 + k * TAU / 8;
        }
    }

    /** 거대한 촉수 소품 (맞지 않음 · 스킬 조준에서 빠짐 — 크기 scale 배, 가운데를 봄) */
    static BedrockMob giant(Bosses.Unit u, BossMore.State s, Vec3 at, Vec3 face, double scale) {
        EntityType<? extends BedrockMob> type = RpgEntities.type(BossKraken.TENTACLE);
        if (type == null) return null;
        BedrockMob e = type.create(u.dim, EntitySpawnReason.COMMAND);
        if (e == null) return null;
        float yaw = BossKit.yawTo(at, face);
        e.snapTo(at.x, at.y, at.z, yaw, 0F);
        e.setYHeadRot(yaw);
        e.setYBodyRot(yaw);
        AttributeInstance a = e.getAttribute(Attributes.SCALE);
        if (a != null) a.setBaseValue(scale);
        e.addTag("rpg_gone");
        e.setNoGravity(true);
        e.setSilent(true);
        if (!u.dim.addFreshEntity(e)) return null;
        e.refreshDimensions();
        u.api.addProp(u.enc, e, 0, 0);
        s.props.add(e);
        return e;
    }

    int embrace(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        Obj d = s.d("embrace");
        Vec3 c = enc.center;
        double R = arenaR(u);
        int waves = (int) d.num(s.phase2 ? "waves2" : "waves");
        int windup = (int) d.num(s.phase2 ? "windup2" : "windup");
        int period = (int) d.num(s.phase2 ? "period2" : "period");
        int lead = (int) d.num("lead");
        int flip = (int) d.num("flip");
        int total = lead + (waves - 1) * period + 40;
        BossKraken.M m = BossKraken.mem(u);
        if (m != null) m.bigUntil = Math.max(m.bigUntil, now + total + 30);
        // 팔 0 = 사람들 쪽 · 처음 안전한 자리는 그 옆 (움직여야 함) → 물결마다 한 칸씩 (2페이즈는 flip 번째 물결에서 반대로)
        Vec3 cen = BossMore.centroid(fighters(u), c);
        double a0 = hdist(cen, c) < 1.5 ? random() * TAU : angOf(dirTo(c, cen));
        Embrace E = new Embrace(waves, d.num("inner"), R, a0);
        int dir = random() < 0.5 ? 1 : -1;
        E.gaps[0] = Math.floorMod(dir, 8);
        for (int i = 1; i < waves; i++) {
            if (s.phase2 && i == flip) dir = -dir;
            E.gaps[i] = Math.floorMod(E.gaps[i - 1] + dir, 8);
        }
        for (int i = 0; i < waves; i++) E.hits[i] = now + lead + (long) i * period;
        s.data = E;
        // 크라켄: 팔을 활짝 폄 → 끌어안음 (2.6초) · 끝까지 제자리
        u.api.hold(u, true);
        u.api.anim(u, "embrace");
        u.api.cast(u, "more_embrace", total, step(total - 1, (x, n) -> x.api.hold(x, false)));
        sound(u, snd(u, "summon"), c, 0.7, 1.4);
        play(enc.dim, "mob.elderguardian.idle", c, 0.5, 1.2);
        BossMore.explain(u, "embrace", "§3[보스] 여덟 팔의 포옹: §f필드 가장자리의 거대한 촉수 여덟이 차례로 내려칩니다 — §b들린 촉수 쪽 (청록 부채꼴)§f만 안전하고 그 자리는 물결마다 옆으로 돕니다"
                + (s.phase2 ? " §7(도중에 반대로 돎)" : ""));
        // 가장자리에서 솟는 거대한 촉수
        double scale = d.num("scale");
        double baseR = R - d.num("base");
        for (int k = 0; k < 8; k++) {
            double ang = E.angOf(k);
            Vec3 at = BossMore.floor(u, c.x + Math.cos(ang) * baseR, c.z + Math.sin(ang) * baseR);
            int kk = k;
            BossMore.later(u, 2 + k, (x, n) -> {
                BedrockMob e = giant(x, s, up(at, -0.4), c, scale);
                if (e == null) return;
                BossKraken.tentAnim(e, "rise");
                E.arms.add(new Arm(e, ang, at));
                BossKraken.splash(x.dim, at, 3.2);
                SkillFx.fx(x.dim, "rpg:shock_ring", up(at, 0.1), Opt.of("dir", Vec3.ZERO, "size", 3.4, "life", 0.5, "color", BossKraken.SEA, "alpha", 0.9));
                x.dim.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.6, at.z, 10, 1.2, 0.3, 1.2, 0.05);
                if (kk % 2 == 0) play(x.dim, "mob.guardian.flop", at, 0.5, 1.4);
                if (kk == 0) play(x.dim, "entity.generic.splash", c, 0.6, 1.4);
            });
        }
        for (int i = 0; i < waves; i++) {
            int ii = i;
            long hit = E.hits[i];
            BossMore.later(u, (int) (hit - windup - now), (x, n) -> telegraph(x, s, E, ii, windup));
            BossMore.later(u, (int) (hit - 14 - now), (x, n) -> {
                for (Arm a : E.arms) if (armIndex(E, a) != E.gaps[ii]) BossKraken.tentAnim(a.e(), "smash");
            });
            BossMore.later(u, (int) (hit - now), (x, n) -> strike(x, s, E, ii, d));
        }
        long last = E.hits[waves - 1];
        BossMore.later(u, (int) (last + 22 - now), (x, n) -> {
            for (Arm a : E.arms) BossKraken.tentAnim(a.e(), "sink");
            play(x.dim, "entity.generic.splash", c, 0.5, 1.2);
        });
        BossMore.later(u, (int) (last + 38 - now), (x, n) -> {
            for (Arm a : E.arms) {
                BossKraken.splash(x.dim, a.base(), 2.6);
                s.props.remove(a.e());
                Bosses.dropProp(x.enc, a.e());
            }
            E.arms.clear();
            if (s.data == E) s.data = null;
        });
        return total;
    }

    static int armIndex(Embrace E, Arm a) {
        return Math.floorMod((int) Math.round(wrapPi(a.ang() - E.a0) / (TAU / 8)), 8);
    }

    /** 점 (가로) 이 안전한 부채꼴 (팔 k 쪽 · 가운데 inner 칸 밖) 안인지 — pad 만큼 너그럽게 */
    static boolean inGap(Embrace E, Vec3 c, Vec3 p, int k, double pad) {
        double r = hdist(p, c);
        if (r < E.inner - pad) return false;
        double a = Math.atan2(p.z - c.z, p.x - c.x);
        return Math.abs(wrapPi(a - E.angOf(k))) <= Math.PI / 8 + pad / Math.max(1, r);
    }

    /** 예고: 안전한 부채꼴 (청록) 밖 모두 붉게 · 들린 촉수 둘레 청록 빛 */
    static void telegraph(Bosses.Unit u, BossMore.State s, Embrace E, int i, int windup) {
        ServerLevel dim = u.dim;
        Vec3 c = u.enc.center;
        int g = E.gaps[i];
        double R = E.R;
        double ga = E.angOf(g);
        BossMore.areaMarks(dim, c, R - 0.6, 3.4, windup, DANGER, 0.42, (x, z) -> {
            double r = Math.hypot(x, z);
            return !(r >= E.inner && Math.abs(wrapPi(Math.atan2(z, x) - ga)) <= Math.PI / 8 - 0.04);
        });
        // 안전한 부채꼴: 두 변 · 바깥 호 · 성긴 판
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            double ea = ga + sgn * Math.PI / 8;
            BossKit.lineMarks(dim, new Vec3(c.x + Math.cos(ea) * E.inner, c.y, c.z + Math.sin(ea) * E.inner), new Vec3(c.x + Math.cos(ea) * (R - 0.8), c.y,
                    c.z + Math.sin(ea) * (R - 0.8)), 0.7, windup, SAFE);
        }
        for (double r = E.inner + 2.5; r < R - 1; r += 4.0) {
            int n = Math.max(1, (int) Math.round(r * Math.PI / 4 / 4.0));
            for (int j = 0; j < n; j++) {
                double a = ga - Math.PI / 8 + (j + 0.5) * (Math.PI / 4) / n;
                SkillFx.fx(dim, "rpg:tele_fill", new Vec3(c.x + Math.cos(a) * r, c.y + 0.07, c.z + Math.sin(a) * r), Opt.of("dir", Vec3.ZERO, "size", 1.6, "life",
                        windup / 20.0, "color", SAFE, "alpha", 0.35, "grow", 1.0));
            }
        }
        for (Arm a : E.arms) {
            if (armIndex(E, a) != g) continue;
            Vec3 b = a.base();
            SkillFx.fx(dim, "rpg:shock_ring", up(b, 0.15), Opt.of("dir", Vec3.ZERO, "size", 4.0, "life", windup / 20.0, "color", SAFE, "alpha", 0.9));
            dim.sendParticles(ParticleTypes.GLOW, b.x, b.y + 3, b.z, 24, 1.2, 3.0, 1.2, 0.02);
        }
        play(dim, "item.trident.riptide_1", c, 0.55 + i * 0.04, 1.3);
        if (i == 0) play(dim, "mob.elderguardian.curse", c, 0.8, 1.0);
        // 영상: 찍는 사람이 안전한 자리로
        if (s.filmHome != null) {
            double r = (E.inner + R) / 2;
            Vec3 to = new Vec3(c.x + Math.cos(ga) * r, c.y, c.z + Math.sin(ga) * r);
            for (ServerPlayer p : fighters(u.enc)) glide(u, s, p, to, Math.max(6, windup - 8));
        }
    }

    /** 내려침: 일곱 촉수 자리에 충격 · 물보라 · 안전한 부채꼴 밖 모두 맞음 */
    static void strike(Bosses.Unit u, BossMore.State s, Embrace E, int i, Obj d) {
        ServerLevel dim = u.dim;
        Vec3 c = u.enc.center;
        int g = E.gaps[i];
        double len = E.R - E.inner;
        for (Arm a : E.arms) {
            if (armIndex(E, a) == g) continue;
            Vec3 b = a.base();
            Vec3 in = dirTo(b, c);
            for (double t : new double[] {0.25, 0.55, 0.85}) {
                Vec3 q = add(b, in, len * t);
                SkillFx.fx(dim, "rpg:shock_ring", up(q, 0.1), Opt.of("dir", Vec3.ZERO, "size", 2.2 + 3.0 * t, "life", 0.45, "color", BossKraken.FOAM, "alpha", 0.9));
                BossKraken.splash(dim, q, 1.6 + t);
                dim.sendParticles(ParticleTypes.CLOUD, q.x, q.y + 0.4, q.z, 6, 1.4, 0.2, 1.4, 0.04);
            }
            dim.sendParticles(ParticleTypes.SPLASH, b.x, b.y + 0.5, b.z, 30, 2.4, 0.4, 2.4, 0.3);
        }
        SkillFx.fx(dim, "rpg:shock_ring", up(c, 0.12), Opt.of("dir", Vec3.ZERO, "size", E.inner + 1.0, "life", 0.4, "color", BossKraken.SEA, "alpha", 0.9));
        play(dim, "mace.heavy_smash_ground", c, 0.6, 1.8);
        play(dim, "random.explode", c, 0.55, 1.0);
        play(dim, "entity.generic.splash", c, 0.7, 1.4);
        double dmg = d.num("damage");
        int slow = (int) d.num("slow");
        double lift = d.num("knock");
        for (ServerPlayer p : fighters(u.enc)) {
            if (hdist(p.position(), c) > E.R + 1.5 || inGap(E, c, p.position(), g, 0.3)) continue;
            if (BossMore.hit(u, p, dmg, 0, 0, lift)) BossKit.addEffect(p, "slowness", slow, 1, true);
        }
    }

    // ------------------------------------------------------------ 숨 참기

    /** 공기 방울 기둥 */
    static final class Column {
        final Vec3 at;
        final long until;
        boolean used;

        Column(Vec3 at, long until) {
            this.at = at;
            this.until = until;
        }
    }

    static final class Deluge {
        final Vfx.Fx fx;
        Vfx.Sprite top;
        Vfx.Sprite under;
        long riseEnd;
        long underEnd;
        int max;
        double level;
        int want;
        final Map<UUID, Integer> breath = new HashMap<>();
        final Map<UUID, Long> drowned = new HashMap<>();
        final Map<UUID, ServerPlayer> who = new HashMap<>();
        final List<Column> cols = new ArrayList<>();
        final List<Long> pending = new ArrayList<>();
        int usedCount;

        Deluge(Vfx.Fx fx) {
            this.fx = fx;
        }
    }

    int deluge(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        Obj d = s.d("deluge");
        Vec3 c = enc.center;
        double R = arenaR(u);
        int rise = (int) d.num("rise");
        int drain = (int) d.num("drain");
        int time = (int) d.num(s.phase2 ? "time2" : "time");
        int total = rise + time + drain;
        BossKraken.M m = BossKraken.mem(u);
        if (m != null) m.bigUntil = Math.max(m.bigUntil, now + total + 30);
        Vfx.Fx fx = BossMore.fx(s, c, total + 30);
        Deluge D = new Deluge(fx);
        D.riseEnd = now + rise;
        D.underEnd = D.riseEnd + time;
        D.max = (int) d.num(s.phase2 ? "breath2" : "breath");
        D.level = d.num("level");
        D.want = Math.max(2, fighters(enc).size() + (s.phase2 ? 0 : 1));
        s.data = D;
        u.api.hold(u, true);
        u.api.anim(u, "deluge");
        u.api.cast(u, "more_deluge", total, step(total - 1, (x, n) -> {
            x.api.hold(x, false);
            x.api.anim(x, "roar");
        }));
        sound(u, snd(u, "roar"), c, 0.6, 1.4);
        play(enc.dim, "mob.elderguardian.curse", c, 0.6, 1.2);
        BossMore.explain(u, "deluge", "§9[보스] 숨 참기: §f크라켄이 바다를 불러 필드가 물에 잠깁니다 — 물속에서는 §b숨 (공기 방울)§f이 줄어요. §b공기 방울 기둥§f에 들어가면 숨이 가득 차고 "
                + "그 기둥은 터집니다 (기둥 하나에 한 사람)");
        // 물낯: 위에서 보는 판 · 아래에서 보는 판 (바닥에서 머리 위까지 차오름)
        double size = 2 * R + 3;
        D.top = fx.sprite("bm_sea", up(c, 0.15)).size(size).color(SEA_TOP).alpha(0.62).fixed(Vfx.flat(0)).play(fx.age(), 0, 2, 12, true);
        D.under = fx.sprite("bm_sea", up(c, 0.12)).size(size).color(SEA_UNDER).alpha(0.58).fixed(faceDown()).play(fx.age() + 6, 0, 2, 12, true);
        D.top.to(up(c, D.level + 0.02), 0, rise);
        D.under.to(up(c, D.level), 0, rise);
        // 차오르는 동안 담장 둘레에서 바다가 넘쳐 들어옴
        for (int t = 0; t < rise; t += 5) {
            int tt = t;
            BossMore.later(u, t, (x, n) -> {
                for (int k = 0; k < 6; k++) {
                    double a = random() * TAU;
                    Vec3 q = BossMore.floor(x, c.x + Math.cos(a) * (R - 1.2), c.z + Math.sin(a) * (R - 1.2));
                    BossKraken.splash(x.dim, up(q, tt / (double) rise * D.level), 2.6);
                    x.dim.sendParticles(ParticleTypes.FALLING_WATER, q.x, q.y + 4, q.z, 14, 1.2, 1.2, 1.2, 0);
                }
                if (tt % 10 == 0) play(x.dim, "random.splash", c, 0.5 + tt / (double) rise * 0.4, 1.2);
            });
        }
        BossMore.later(u, rise, (x, n) -> {
            play(x.dim, "ambient.underwater.enter", c, 1.0, 1.6);
            for (ServerPlayer p : fighters(x.enc)) {
                D.breath.put(p.getUUID(), D.max);
                D.who.put(p.getUUID(), p);
            }
            for (int k = 0; k < D.want; k++) D.pending.add(n + k * 6L);
        });
        // 물이 빠짐
        BossMore.later(u, rise + time, (x, n) -> {
            breatheAll(D);
            for (Column col : D.cols) popFx(x.dim, col, D.level, false);
            D.cols.clear();
            D.pending.clear();
            D.top.to(up(c, 0.1), 0, drain);
            D.under.to(up(c, 0.08), 0, drain);
            D.top.fade(fx.age() + drain - 12, 12);
            D.under.fade(fx.age() + drain - 12, 12);
            play(x.dim, "random.splash", c, 0.7, 1.6);
            play(x.dim, "bubble.down", c, 0.8, 1.2);
        });
        BossMore.later(u, total, (x, n) -> {
            if (s.data == D) s.data = null;
        });
        return total;
    }

    /** 모두 숨을 쉼 (화면의 공기 방울 가득) */
    static void breatheAll(Deluge D) {
        for (ServerPlayer p : D.who.values()) if (!p.isRemoved()) p.setAirSupply(p.getMaxAirSupply());
        D.breath.replaceAll((k, v) -> D.max);
    }

    static void delugeTick(Bosses.Enc enc, BossMore.State s, Deluge D, long now) {
        if (now < D.riseEnd || now >= D.underEnd) return;
        Obj d = s.d("deluge");
        ServerLevel dim = enc.dim;
        Vec3 c = enc.center;
        double R = arenaR(enc);
        double pad = d.num("pad");
        int respawn = (int) d.num(s.phase2 ? "respawn2" : "respawn");
        // 기둥: 때가 된 새 기둥 · 오래된 기둥은 옮겨감
        int due = 0;
        for (java.util.Iterator<Long> it = D.pending.iterator(); it.hasNext();) {
            if (it.next() > now) continue;
            it.remove();
            due++;
        }
        for (int k = 0; k < due; k++) {
            Vec3 q = columnSpot(enc, D, c, R, d.num("spread"));
            if (q == null) {
                D.pending.add(now + 10);
                continue;
            }
            D.cols.add(new Column(q, now + (long) d.num("life")));
            SkillFx.fx(dim, "rpg:shock_ring", up(q, 0.1), Opt.of("dir", Vec3.ZERO, "size", 2.2, "life", 0.5, "color", AIR, "alpha", 0.9));
            play(dim, "bubble.pop", q, 0.6, 1.2);
        }
        for (java.util.Iterator<Column> it = D.cols.iterator(); it.hasNext();) {
            Column col = it.next();
            if (col.used || now >= col.until) {
                if (!col.used) {
                    popFx(dim, col, D.level, false);
                    D.pending.add(now + 10);
                }
                it.remove();
            }
        }
        // 기둥 그림: 오르는 방울 · 빛줄기 · 바닥 고리
        for (Column col : D.cols) {
            if (now % 3 == 0) {
                for (int k = 0; k < 2; k++) {
                    Vec3 from = new Vec3(col.at.x + (random() - 0.5) * 1.4, col.at.y + 0.2, col.at.z + (random() - 0.5) * 1.4);
                    Vfx.Sprite b = D.fx.sprite("bm_bubble", from).size(0.3 + random() * 0.35).color(AIR).alpha(0.85).play(D.fx.age(), 0, 2, 4, true);
                    int life = 14 + (int) (random() * 8);
                    b.to(new Vec3(from.x + (random() - 0.5) * 0.6, col.at.y + D.level - 0.1, from.z + (random() - 0.5) * 0.6), 0, life);
                    D.fx.on(D.fx.age() + life, b::remove);
                }
            }
            if (now % 8 == 0) {
                SkillFx.beam(dim, up(col.at, 0.1), up(col.at, D.level + 0.4), SHAFT, Opt.of("half", 0.55, "thick", 0.32, "life", 0.5, "alpha", 0.6));
                dim.sendParticles(ParticleTypes.BUBBLE_POP, col.at.x, col.at.y + D.level - 0.2, col.at.z, 4, 0.5, 0.05, 0.5, 0.02);
            }
            if (now % 20 == 0) disc(dim, col.at, pad, 22, AIR, Opt.of("fill", false, "alpha", 0.9));
            if (now % 40 == 0) play(dim, "bubble.pop", col.at, 1.2, 0.5);
        }
        // 사람마다 숨
        for (ServerPlayer p : fighters(enc)) {
            UUID id = p.getUUID();
            D.who.put(id, p);
            int b = D.breath.getOrDefault(id, D.max);
            Column in = null;
            for (Column col : D.cols) if (!col.used && hdist(p.position(), col.at) <= pad && p.getY() < col.at.y + D.level) in = col;
            if (in != null) {
                in.used = true;
                D.usedCount++;
                b = D.max;
                popFx(dim, in, D.level, true);
                D.pending.add(now + respawn);
                p.setAirSupply(p.getMaxAirSupply());
                BossKit.hintFace(p, "§b§l숨!", Opt.of("dist", 2.3, "up", 0.4));
            } else {
                b = Math.max(0, b - 1);
            }
            D.breath.put(id, b);
            p.setAirSupply((int) Math.round(p.getMaxAirSupply() * b / (double) D.max));
            if (b > 0 && b <= 60 && b % 20 == 0) BossMore.count(enc, p, b / 20, "§b");
            if (b == 0) {
                Long last = D.drowned.get(id);
                if (last == null || now - last >= (long) d.num("drownEvery")) {
                    D.drowned.put(id, now);
                    if (BossKit.bossHit(enc, p, d.num("drown"))) {
                        dim.sendParticles(ParticleTypes.BUBBLE_POP, p.getX(), p.getEyeY(), p.getZ(), 10, 0.3, 0.2, 0.3, 0.05);
                        play(dim, "mob.guardian.flop", p.position(), 1.4, 0.6);
                    }
                }
            }
            // 내쉬는 방울 (물속)
            if (now % 6 == 0) {
                Vec3 head = new Vec3(p.getX(), p.getEyeY() + 0.1, p.getZ());
                Vfx.Sprite bb = D.fx.sprite("bm_bubble", head).size(0.22 + random() * 0.15).color(AIR).alpha(0.8);
                bb.to(new Vec3(head.x + (random() - 0.5) * 0.4, enc.center.y + D.level - 0.1, head.z + (random() - 0.5) * 0.4), 0, 16);
                D.fx.on(D.fx.age() + 16, bb::remove);
            }
            // 영상: 숨이 모자라면 가까운 기둥으로
            if (s.filmHome != null && b == D.max / 2) {
                Column best = null;
                for (Column col : D.cols) if (!col.used && (best == null || hdist(p.position(), col.at) < hdist(p.position(), best.at))) best = col;
                if (best != null) glide(enc, s, p, best.at, 14);
            }
        }
    }

    /** 새 기둥 자리: 가운데에서 8칸 · 담장에서 4칸 안 · 다른 기둥과 spread 칸 넘게 · 사람과 4칸 넘게 · 발 · 머리가 빈 칸 */
    static Vec3 columnSpot(Bosses.Enc enc, Deluge D, Vec3 c, double R, double spread) {
        ServerLevel dim = enc.dim;
        List<ServerPlayer> ps = fighters(enc);
        for (int tries = 0; tries < 24; tries++) {
            double a = random() * TAU;
            double r = 8 + random() * Math.max(1, R - 12);
            Vec3 q = new Vec3(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r);
            boolean ok = true;
            for (Column col : D.cols) if (!col.used && hdist(col.at, q) < spread - tries * 0.2) ok = false;
            for (ServerPlayer p : ps) if (hdist(p.position(), q) < 4) ok = false;
            BlockPos bp = BlockPos.containing(q.x, q.y + 0.2, q.z);
            if (!dim.getBlockState(bp).isAir() || !dim.getBlockState(bp.above()).isAir()) ok = false;
            if (ok) return q;
        }
        return null;
    }

    /** 기둥이 터짐 (쓴 기둥 — 크게 · 옮겨가는 기둥 — 작게) */
    static void popFx(ServerLevel dim, Column col, double level, boolean used) {
        Vec3 q = col.at;
        dim.sendParticles(ParticleTypes.BUBBLE_POP, q.x, q.y + 1.0, q.z, used ? 30 : 10, 0.6, level * 0.4, 0.6, 0.08);
        SkillFx.fx(dim, "rpg:shock_ring", up(q, 0.1), Opt.of("dir", Vec3.ZERO, "size", used ? 2.6 : 1.6, "life", 0.4, "color", AIR, "alpha", 0.9));
        if (used) {
            SkillFx.fx(dim, "rpg:bash_burst", up(q, 1.2), Opt.of("dir", new Vec3(0, 1, 0), "size", 1.8, "life", 0.35, "color", AIR, "alpha", 0.85));
            play(dim, "bubble.pop", q, 0.9, 1.4);
            play(dim, "random.splash", q, 1.4, 0.7);
        }
    }

    // ------------------------------------------------------------ 싸움터: 폭풍 · 번개 · 유령선

    static final class Stage {
        Vfx.Fx fx;
        Vfx.Sprite ship;
        double shipAng;
        double shipDist;
        double shipTarget;
        long nextBolt;
        double rain;
        double thunder;
        boolean big;
        final Set<ServerPlayer> rained = new HashSet<>();
    }

    static void stageBegin(Bosses.Enc enc, BossMore.State s) {
        Obj d = s.d("stage");
        Vec3 c = enc.center;
        Stage g = new Stage();
        s.stage = g;
        g.fx = BossMore.fx(s, c, 20 * 60 * 15);
        g.thunder = d.num("thunder");
        g.shipDist = d.num("shipDist");
        g.shipTarget = g.shipDist;
        Vec3 from = enc.starter != null && !enc.starter.isRemoved() ? enc.starter.position() : add(c, dirOf(random() * TAU), 10);
        g.shipAng = angOf(dirTo(from, c));
        g.ship = g.fx.sprite("bm_ship", shipAt(c, g, d)).size(d.num("shipSize")).alpha(0.86).play(g.fx.age(), 0, 2, 14, true);
        g.nextBolt = Tasks.now() + 40;
    }

    static Vec3 shipAt(Vec3 c, Stage g, Obj d) {
        return new Vec3(c.x + Math.cos(g.shipAng) * g.shipDist, c.y + d.num("shipHeight"), c.z + Math.sin(g.shipAng) * g.shipDist);
    }

    static void stageBig(Bosses.Enc enc, BossMore.State s, Stage g) {
        Obj d = s.d("stage");
        g.big = true;
        g.thunder = d.num("thunder2");
        g.shipTarget = d.num("shipDist2");
        Vec3 c = enc.center;
        double R = arenaR(enc);
        for (int k = 0; k < 3; k++) bolt(enc.dim, add(c, dirOf(random() * TAU), R + 1.5));
        sound(enc, snd(enc, "roar"), c, 0.5, 1.6);
        play(enc.dim, "ambient.weather.thunder", c, 0.8, 1.6);
    }

    /** 번개 엔티티 종류 · 보이기만 하게 하는 메서드 (26.3 — 이름이 바뀌었으면 번개 없이: 피해 · 불이 나는 번개는 띄우지 않음) */
    private static EntityType<?> boltType;
    private static java.lang.reflect.Method visualOnly;
    private static boolean boltTried;

    /** 보이기만 하는 번개 (불 · 피해 없음) */
    static void bolt(ServerLevel dim, Vec3 at) {
        if (!boltTried) {
            boltTried = true;
            try {
                boltType = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("lightning_bolt"));
                Entity probe = boltType == null ? null : boltType.create(dim, EntitySpawnReason.COMMAND);
                if (probe != null) {
                    visualOnly = probe.getClass().getMethod("setVisualOnly", boolean.class);
                    probe.discard();
                }
            } catch (ReflectiveOperationException | RuntimeException ex) {
                visualOnly = null;
            }
            if (visualOnly == null) mmorpg.fabric.Mmorpg.LOG.warn("[mmorpg] kraken storm: no visual-only lightning — storm without bolts");
        }
        if (boltType == null || visualOnly == null) return;
        Entity b = boltType.create(dim, EntitySpawnReason.COMMAND);
        if (b == null) return;
        try {
            visualOnly.invoke(b, true);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            b.discard();
            return;
        }
        b.snapTo(at.x, at.y, at.z, 0F, 0F);
        dim.addFreshEntity(b);
    }

    static void stageTick(Bosses.Enc enc, BossMore.State s, Stage g, long now) {
        Obj d = s.d("stage");
        ServerLevel dim = enc.dim;
        Vec3 c = enc.center;
        double R = arenaR(enc);
        List<ServerPlayer> ps = fighters(enc);
        if (now % 10 == 0) {
            g.rain = Math.min(d.num("rain"), g.rain + 0.06);
            long sky = (long) d.num("sky");
            for (ServerPlayer p : ps) {
                BossSky.show(p, sky);
                BossRain.show(p, g.rain, Math.min(g.thunder, g.rain));
                g.rained.add(p);
            }
            for (java.util.Iterator<ServerPlayer> it = g.rained.iterator(); it.hasNext();) {
                ServerPlayer p = it.next();
                if (!ps.contains(p)) {
                    BossRain.release(p);
                    it.remove();
                }
            }
        }
        // 번개: 필드 밖 (큰 폭풍이면 담장 위에도)
        if (now >= g.nextBolt) {
            List<Double> range = d.numbersOrNull(g.big ? "bolt2" : "bolt");
            double lo = range != null && !range.isEmpty() ? range.get(0) : 80;
            double hi = range != null && range.size() > 1 ? range.get(1) : lo;
            g.nextBolt = now + (long) (lo + random() * (hi - lo));
            double r = g.big && random() < 0.35 ? R + 1.5 : R + 8 + random() * 30;
            bolt(dim, add(c, dirOf(random() * TAU), r));
        }
        // 유령선: 수평선을 천천히 돎 (큰 폭풍이면 다가옴)
        if (now % 20 == 0 && g.ship != null) {
            g.shipAng += 0.03;
            g.shipDist += Math.max(-1.2, Math.min(1.2, g.shipTarget - g.shipDist));
            g.ship.to(shipAt(c, g, d), 0, 20);
            if (g.big && now % 60 == 0) {
                Vec3 q = shipAt(c, g, d);
                dim.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, q.x, q.y + 2, q.z, 16, 6, 2, 1.5, 0.01);
            }
        }
        // 가장자리 물보라
        if (now % (g.big ? 6 : 12) == 0) {
            double a = random() * TAU;
            BossKraken.splash(dim, BossMore.floor(enc, c.x + Math.cos(a) * (R - 0.8), c.z + Math.sin(a) * (R - 0.8)), g.big ? 2.4 : 1.6);
        }
    }

    // ------------------------------------------------------------ 시험

    /** 여덟 팔의 포옹: 물결 i 의 안전한 쪽 (각 — 없으면 NaN) */
    public static double gapAngle(Bosses.Enc enc, int i) {
        return enc.more != null && enc.more.data instanceof Embrace E && i < E.gaps.length ? E.angOf(E.gaps[i]) : Double.NaN;
    }

    /** 여덟 팔의 포옹: 물결 i 가 내려치는 틱 (없으면 −1) */
    public static long hitAt(Bosses.Enc enc, int i) {
        return enc.more != null && enc.more.data instanceof Embrace E && i < E.hits.length ? E.hits[i] : -1;
    }

    public static int arms(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Embrace E ? E.arms.size() : 0;
    }

    /** 숨 참기: 이 사람의 숨 (틱 — 없으면 −1) · 가장 많은 숨 */
    public static int breath(Bosses.Enc enc, ServerPlayer p) {
        return enc.more != null && enc.more.data instanceof Deluge D ? D.breath.getOrDefault(p.getUUID(), -1) : -1;
    }

    public static int maxBreath(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Deluge D ? D.max : 0;
    }

    /** 숨 참기: 쓸 수 있는 기둥 자리 · 쓴 기둥 수 */
    public static List<Vec3> columns(Bosses.Enc enc) {
        List<Vec3> out = new ArrayList<>();
        if (enc.more != null && enc.more.data instanceof Deluge D) for (Column col : D.cols) if (!col.used) out.add(col.at);
        return out;
    }

    public static int used(Bosses.Enc enc) {
        return enc.more != null && enc.more.data instanceof Deluge D ? D.usedCount : 0;
    }

    /** 싸움터: 유령선 · 비를 보낸 사람 수 · 큰 폭풍 */
    public static boolean ship(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g && g.ship != null && !g.ship.gone();
    }

    public static int rained(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g ? g.rained.size() : 0;
    }

    public static boolean storm(Bosses.Enc enc) {
        return enc.more != null && enc.more.stage instanceof Stage g && g.big;
    }
}
