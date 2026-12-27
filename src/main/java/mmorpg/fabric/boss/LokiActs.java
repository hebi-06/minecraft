package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.BossKit.bossHit;
import static mmorpg.fabric.boss.BossKit.hdist;
import static mmorpg.fabric.boss.BossKit.knock;
import static mmorpg.fabric.boss.BossKit.lineMarks;
import static mmorpg.fabric.boss.BossKit.play;
import static mmorpg.fabric.boss.BossKit.random;
import static mmorpg.fabric.boss.BossKit.rnd;
import static mmorpg.fabric.boss.BossKit.snd;
import static mmorpg.fabric.boss.BossKit.sound;
import static mmorpg.fabric.boss.BossKit.title;
import static mmorpg.fabric.boss.BossLoki.ATK;
import static mmorpg.fabric.boss.BossLoki.DEEP;
import static mmorpg.fabric.boss.BossLoki.GOLD;
import static mmorpg.fabric.boss.BossLoki.GOLD_DUST;
import static mmorpg.fabric.boss.BossLoki.LIGHT;
import static mmorpg.fabric.boss.BossLoki.MARK;
import static mmorpg.fabric.boss.BossLoki.NEVER;
import static mmorpg.fabric.boss.BossLoki.PINK;
import static mmorpg.fabric.boss.BossLoki.PINK_DUST;
import static mmorpg.fabric.boss.BossLoki.RED;
import static mmorpg.fabric.boss.BossLoki.STRING;
import static mmorpg.fabric.boss.BossLoki.TAU;
import static mmorpg.fabric.boss.BossLoki.VIOLET;
import static mmorpg.fabric.boss.BossLoki.WHITE;
import static mmorpg.fabric.boss.BossLoki.angOf;
import static mmorpg.fabric.boss.BossLoki.arenaRadius;
import static mmorpg.fabric.boss.BossLoki.coop;
import static mmorpg.fabric.boss.BossLoki.dirOf;
import static mmorpg.fabric.boss.BossLoki.dirTo;
import static mmorpg.fabric.boss.BossLoki.feetOf;
import static mmorpg.fabric.boss.BossLoki.heal;
import static mmorpg.fabric.boss.BossLoki.heightOf;
import static mmorpg.fabric.boss.BossLoki.mem;
import static mmorpg.fabric.boss.BossLoki.nearest;
import static mmorpg.fabric.boss.BossLoki.nova;
import static mmorpg.fabric.boss.BossLoki.ok;
import static mmorpg.fabric.boss.BossLoki.rift;
import static mmorpg.fabric.boss.BossLoki.stagger;
import static mmorpg.fabric.boss.BossLoki.targets;
import static mmorpg.fabric.boss.BossLoki.up;

import com.mojang.math.Transformation;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Obj;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.boss.BossLoki.M;
import mmorpg.fabric.FxDisplays;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.Status;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 2026-12-27 로키 3판의 새 패턴 · 새 협동 기믹 · 3페이즈 (사용자 "더 어렵고 더 많은 패턴을 주고 싶음" · 카드에서 일곱 모두 + 3페이즈 라그나로크 — claude/loki-raid.md).
 * <ul>
 * <li>칼날 카드 (cards): 거대한 카드 부채 (흰 바탕 글자 표시) 가 무대를 가르며 날아가 가장자리에서 멈춘 뒤 뒤집히며 십자로 터짐</li>
 * <li>슬레이프니르의 질주 (sleipnir): 여덟 다리 유령 말 (블록 표시) 이 틈에서 튀어나와 무대를 가로지르는 줄을 차례로 달림 — 줄은 사람의 자리를 지남</li>
 * <li>나글파르 (naglfar — 2페이즈): 손톱의 배가 무대 위 하늘을 지나며 못을 쏟음 — 무대 한쪽 가장자리의 금빛 띠만 안전 (3페이즈는 돌아오며 반대쪽 띠)</li>
 * <li>협동 (레이드): 상자 톱질 마술 (갇힌 사람을 동료가 상자를 부숴 구함 — 갇힌 사람의 공격은 상자에 안 통함) · 겨우살이 화살 (로키가 무적 — 겨우살이를 든 사람의
 *     공격만 통하고 맞힐 때마다 다음 사람에게) · 시긴의 그릇 (떨어지는 독을 그릇 든 사람이 받아내고, 가득 차면 쏟음 — 로키 곁에서 쏟으면 로키가 멈칫) ·
 *     로키의 그물 (걸린 사람을 밖의 동료가 매듭을 끊어 풀어 줌)</li>
 * <li>협동은 돌아가며 한 번에 하나 (coop.rotate — 다른 협동 · 막간극과 겹치지 않음)</li>
 * <li>3페이즈 라그나로크 (레이드 · 체력 phase3.at): 무대 가장자리가 불타 안전한 원이 줄어듦 · 재사용 × phase3.cd · 패턴을 겹쳐 씀 (double — 카드 · 말 · 배)</li>
 * </ul>
 * 설명 글자는 없음 (BOSS_HINTS — 사용자 "카운트만 텍스트로"): 무엇을 해야 하는지는 그림 (빛 · 색 · 줄 · 상자) 과 수 (남은 칸 · 인원 점 · 초) 로만 보임.
 */
public final class LokiActs {
    private LokiActs() {}

    public static final double[] GREEN = {0.45, 1.0, 0.32};
    public static final double[] VENOM = {0.62, 1.0, 0.18};
    public static final double[] FIRE = {1.0, 0.42, 0.12};
    static final DustParticleOptions GREEN_DUST = new DustParticleOptions(0x62FF4E, 1.6F);
    static final DustParticleOptions VENOM_DUST = new DustParticleOptions(0x9DFF2E, 1.5F);
    static final DustParticleOptions WHITE_THREAD = new DustParticleOptions(0xF4ECFF, 1.1F);
    static final DustParticleOptions MAG_DUST = new DustParticleOptions(0xFF4FD8, 2.0F);
    static final DustParticleOptions FIRE_DUST = new DustParticleOptions(0xFF6A1F, 2.0F);

    /** 새 패턴 이름 (pick · 영상) */
    public static final List<String> EVENTS = List.of("cards", "sleipnir", "naglfar");
    public static final List<String> COOPS = List.of("spot", "chandelier", "saw", "mistletoe", "masks", "bowl", "net");
    /** 3페이즈 겹치기 (BossLoki.doubleCast): 손짓 동작 · 돌아보기를 하지 않음 (먼저 쓴 큰 패턴의 동작을 지우지 않게) */
    static boolean quiet;

    // ------------------------------------------------------------ 기억

    public static final class S {
        public final List<Card> cards = new ArrayList<>();
        public final List<Box> boxes = new ArrayList<>();
        public Mist mist;
        public Bowl bowl;
        public Net net;
        /** 이벤트 패턴 (카드 · 말 · 배) 이 끝나는 틱 — 3페이즈 전에는 겹치지 않게 */
        public long eventUntil;
        public boolean phase3;
        public boolean phase3Pending;
        public long burnT0 = NEVER;
        public double safeR;
        /** 불타는 무대의 불꽃 벽 (안전한 원 둘레 — 주황 유리 판 · 마그마 밑단, 원이 줄면 함께 안으로) */
        final List<Display.BlockDisplay> wall = new ArrayList<>();
        /** 협동 돌림: 남은 차례 · 다음 협동 틱 · 지난 틱에 협동이 있었는지 */
        public final List<String> bag = new ArrayList<>();
        public String last;
        public long coopNext = NEVER;
        public boolean coopWas;
        /** 시험 · 영상 기록 */
        public int sawFreed;
        public int sawCut;
        public int mistHits;
        public int bowlCaught;
        public int bowlDrench;
        public int netCut;
        public int burned;
    }

    public static S of(Bosses.Unit u) {
        M m = mem(u);
        return m == null ? null : m.acts;
    }

    /** 이 싸움이 아직 이어지는지 (나중 틱의 일) */
    static boolean live(Bosses.Unit u, M m) {
        return u.alive && mem(u) == m && Bosses.encounterAt(u.enc.a) == u.enc;
    }

    /** 무대 위 안전한 반지름 (3페이즈 불타는 무대 — 아니면 무대 반지름) */
    public static double safeRadius(Bosses.Unit u) {
        S a = of(u);
        return a != null && a.phase3 && a.safeR > 0 ? a.safeR : arenaRadius(u);
    }

    static ServerPlayer player(Bosses.Unit u, UUID id) {
        if (id == null) return null;
        ServerPlayer p = u.dim.getServer().getPlayerList().getPlayer(id);
        return p == null || p.isRemoved() || !p.isAlive() ? null : p;
    }

    /** 협동에 필요한 사람 수 (둘 — 영상은 찍는 사람 하나라 하나: 동료 몫은 demo* 가 저절로) */
    static int minPlayers() {
        return Bosses.filmDemo ? 1 : 2;
    }

    static List<ServerPlayer> others(List<ServerPlayer> list, UUID not) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : list) if (!p.getUUID().equals(not)) out.add(p);
        return out;
    }

    // ------------------------------------------------------------ 그림 도우미

    /** 블록 표시 묶음의 한 조각: 몸 틀 (x = 앞 · y = 위 · z = 오른쪽) 의 아래 모서리 off · 크기 size · 조각 회전 rot */
    record Part(BlockState state, Vec3 off, Vec3 size, Quaternionf rot, int light) {}

    static Part part(BlockState st, double x, double y, double z, double sx, double sy, double sz, Quaternionf rot, int light) {
        return new Part(st, new Vec3(x, y, z), new Vec3(sx, sy, sz), rot == null ? new Quaternionf() : rot, light);
    }

    /** 블록 표시 묶음 (말 · 배 · 상자): 자리 · 방향 yaw (라디안 — +x 에서 +z 쪽) · 크기 배율 k */
    static final class Group {
        final List<Display.BlockDisplay> ds = new ArrayList<>();
        final List<Part> parts = new ArrayList<>();
        Vec3 at;
        Quaternionf yaw;
        double k;
    }

    static Group group(ServerLevel level, Vec3 at, double yaw, double k, List<Part> parts, int life) {
        Group g = new Group();
        g.at = at;
        g.yaw = new Quaternionf().rotateY((float) -yaw);
        g.k = k;
        for (Part p : parts) {
            Display.BlockDisplay d = FxDisplays.block(level, at, p.state(), placed(g, p, 0), life, FxDisplays.light(p.light(), 15));
            if (d == null) continue;
            g.ds.add(d);
            g.parts.add(p);
        }
        return g;
    }

    /** 조각의 변환 (몸 방향 · 배율 · 덧붙인 아래로 내림 drop) */
    static Transformation placed(Group g, Part p, double drop) {
        Vector3f t = new Vector3f((float) (p.off().x * g.k), (float) (p.off().y * g.k - drop), (float) (p.off().z * g.k));
        g.yaw.transform(t);
        Quaternionf r = new Quaternionf(g.yaw).mul(p.rot());
        return FxDisplays.of(new Vec3(t.x(), t.y(), t.z()), r, p.size().x * g.k, p.size().y * g.k, p.size().z * g.k);
    }

    /** 묶음을 to 로 (매 틱 옮기면 ticks 1 — 부드럽게) */
    static void glide(Group g, Vec3 to, int ticks) {
        g.at = to;
        for (Display.BlockDisplay d : g.ds) FxDisplays.glide(d, to, ticks);
    }

    static void remove(Group g) {
        if (g == null) return;
        for (Display.BlockDisplay d : g.ds) FxDisplays.remove(d);
        g.ds.clear();
    }

    /** 묶음의 조각을 가운데에서 바깥으로 날리며 (부서짐 · 갈라짐) ticks 뒤 지움 */
    static void burst(Group g, double push, double lift, int ticks) {
        if (g == null) return;
        for (int i = 0; i < g.ds.size(); i++) {
            Display.BlockDisplay d = g.ds.get(i);
            Part p = g.parts.get(i);
            Transformation t = placed(g, p, 0);
            org.joml.Vector3fc tr = t.translation();
            Vec3 out = new Vec3(tr.x(), 0, tr.z());
            double L = out.length();
            Vec3 dir = L < 1e-3 ? new Vec3(random() - 0.5, 0, random() - 0.5).normalize() : out.scale(1 / L);
            Vec3 to = new Vec3(tr.x() + dir.x * push, tr.y() + lift * (0.5 + random()), tr.z() + dir.z * push);
            Quaternionf spin = new Quaternionf(t.leftRotation()).rotateX((float) ((random() - 0.5) * 2.4)).rotateZ((float) ((random() - 0.5) * 2.4));
            org.joml.Vector3fc sc = t.scale();
            FxDisplays.move(d, FxDisplays.of(to, spin, sc.x() * 0.6, sc.y() * 0.6, sc.z() * 0.6), ticks);
        }
        List<Display.BlockDisplay> ds = new ArrayList<>(g.ds);
        g.ds.clear();
        Tasks.later(ticks + 2, () -> {
            for (Display.BlockDisplay d : ds) FxDisplays.remove(d);
        });
    }

    static BlockState st(net.minecraft.world.level.block.Block b) {
        return b.defaultBlockState();
    }

    /** 색 블록은 이름으로 (26.3 에는 Blocks.RED_WOOL 같은 색 필드가 없음 — 없으면 fallback) */
    static BlockState st(String id, net.minecraft.world.level.block.Block fallback) {
        return mmorpg.fabric.quest.Theater.state(id, fallback);
    }

    static Quaternionf rz(double a) {
        return new Quaternionf().rotateZ((float) a);
    }

    static Quaternionf rx(double a) {
        return new Quaternionf().rotateX((float) a);
    }

    /** 가루 줄 (모두에게) */
    static void dustLine(ServerLevel l, Vec3 a, Vec3 b, DustParticleOptions d, double step) {
        Vec3 v = b.subtract(a);
        double L = v.length();
        int n = Math.max(1, (int) Math.ceil(L / step));
        for (int i = 0; i <= n; i++) {
            Vec3 q = a.add(v.scale((double) i / n));
            l.sendParticles(d, q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
    }

    /** 가루 줄 (그 사람에게만) */
    static void dustLineFor(ServerPlayer p, Vec3 a, Vec3 b, DustParticleOptions d, double step) {
        Vec3 v = b.subtract(a);
        double L = v.length();
        int n = Math.max(1, (int) Math.ceil(L / step));
        for (int i = 0; i <= n; i++) {
            Vec3 q = a.add(v.scale((double) i / n));
            p.level().sendParticles(p, d, true, false, q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
    }

    /** 가루 고리 (바닥에서 dy 높이) */
    static void dustRing(ServerLevel l, Vec3 c, double r, double dy, DustParticleOptions d, int n, double spin) {
        for (int i = 0; i < n; i++) {
            double a = TAU * i / n + spin;
            l.sendParticles(d, c.x + Math.cos(a) * r, c.y + dy, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
    }

    /** 원 (가운데 c · 반지름 R) 과 줄 (through 를 지나는 방향 dir) 이 만나는 두 점 (가로) */
    static Vec3[] chord(Vec3 c, double R, Vec3 through, Vec3 dir) {
        double px = through.x - c.x;
        double pz = through.z - c.z;
        double b = px * dir.x + pz * dir.z;
        double cc = px * px + pz * pz - R * R;
        double disc = Math.max(0, b * b - cc);
        double s = Math.sqrt(disc);
        double t0 = -b - s;
        double t1 = -b + s;
        return new Vec3[] {new Vec3(through.x + dir.x * t0, c.y, through.z + dir.z * t0), new Vec3(through.x + dir.x * t1, c.y, through.z + dir.z * t1)};
    }

    /** 큰 글자 표시 (수 · 점 — 늘 보는 사람 쪽) */
    static Display.TextDisplay label(ServerLevel level, Vec3 at, String text, double scale, int life) {
        return FxDisplays.text(level, at, Component.literal(text), FxDisplays.of(Vec3.ZERO, new Quaternionf(), scale), life, 0, Display.BillboardConstraints.CENTER, true);
    }

    /** 칸 막대 (■ 남은 · □ 빈) */
    static String bar(double frac, int n, String full, String empty) {
        int k = (int) Math.ceil(Math.max(0, Math.min(1, frac)) * n);
        StringBuilder b = new StringBuilder(full);
        for (int i = 0; i < n; i++) {
            if (i == k) b.append(empty);
            b.append(i < k ? "■" : "□");
        }
        return b.toString();
    }

    // ------------------------------------------------------------ 패턴: 칼날 카드

    /** 카드 한 장: 글자 표시 · 날아가는 줄 · 맞은 사람 */
    public static final class Card {
        Display.TextDisplay e;
        Vec3 from;
        Vec3 to;
        Vec3 dir;
        long flyAt;
        long landAt;
        long flipAt;
        Vec3 pos;
        boolean flipped;
        final Set<UUID> hit = new HashSet<>();
        String face;
    }

    static final String[] SUITS = {"♠", "♥", "♦", "♣"};
    static final String[] RANKS = {"A", "K", "Q", "J", "7"};
    /** 카드 앞면 (두 줄 — 위 숫자 · 아래 무늬: 트럼프 카드 비율) · 뒷면 (보라 무늬 — 같은 크기) */
    static final double CARD_SCALE = 13;
    static final String CARD_BACK = "§5 ✦ \n§d ✦ ";

    static String cardFace(int i) {
        String suit = SUITS[i % SUITS.length];
        String col = suit.equals("♥") || suit.equals("♦") ? "§c" : "§0";
        return col + " " + RANKS[i % RANKS.length] + " \n" + col + " " + suit + " ";
    }

    public static boolean cards(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj d = u.def.objOrNull("cards");
        M m = mem(u);
        S a = m.acts;
        List<ServerPlayer> ts = targets(u);
        if (d == null || ts.isEmpty() || !a.cards.isEmpty()) return false;
        int n = (int) d.num(m.phase2 ? "count2" : "count");
        Vec3 f = feetOf(u);
        Vec3 c = u.center;
        double R = safeRadius(u);
        ServerPlayer t = nearest(u, ts, 999);
        Vec3 main = dirTo(f, t.position());
        double spread = Math.toRadians(m.phase2 ? 24 : 30);
        int thr = (int) d.num("throw");
        int fly = (int) d.num("fly");
        int flip = (int) d.num("flip");
        double w = d.num("width");
        if (!quiet) {
            m.body.want = angOf(main);
            u.api.anim(u, "orb", null, ATK, "0");
        }
        sound(u, "item.book.page_turn", f, 0.6, 1.6);
        play(u.dim, "entity.illusioner.cast_spell", f, 1.3, 1.2);
        for (int i = 0; i < n; i++) {
            double ang = angOf(main) + (i - (n - 1) / 2.0) * spread;
            Vec3 dir = dirOf(ang);
            Vec3 from = new Vec3(f.x + dir.x * 3.5, c.y, f.z + dir.z * 3.5);
            Vec3[] ends = chord(c, R - 1.2, from, dir);
            Vec3 to = ends[1];
            if (hdist(from, to) < 6) continue;
            Card k = new Card();
            k.from = from;
            k.to = to;
            k.dir = dir;
            k.flyAt = now + thr;
            k.landAt = now + thr + fly;
            k.flipAt = k.landAt + flip;
            k.pos = new Vec3(from.x, c.y + 1.4, from.z);
            k.face = cardFace(i);
            // 부채처럼 로키 손 높이에서 펼쳐졌다가 (처음 8틱) 바닥 줄 위로 내려옴
            Vec3 fan = new Vec3(f.x + dir.x * 6, c.y + heightOf(u) * 0.32, f.z + dir.z * 6);
            k.e = FxDisplays.text(u.dim, fan, Component.literal(k.face), FxDisplays.of(Vec3.ZERO, new Quaternionf(), CARD_SCALE), thr + fly + flip + 20, 0xF7F2EAE0,
                    Display.BillboardConstraints.VERTICAL, false);
            Card kk = k;
            Tasks.later(8, () -> FxDisplays.glide(kk.e, kk.pos, Math.max(1, thr - 10)));
            lineMarks(u.dim, from, to, w, thr + fly, MARK);
            a.cards.add(k);
        }
        if (a.cards.isEmpty()) return false;
        u.api.cast(u, "cards", (int) d.num("length"));
        a.eventUntil = now + thr + fly + flip + 6;
        return true;
    }

    static void cardsTick(Bosses.Unit u, long now) {
        S a = of(u);
        if (a.cards.isEmpty()) return;
        Obj d = u.def.obj("cards");
        double w = d.num("width");
        double arm = d.num("arm");
        double cw = d.num("crossWidth");
        for (Card k : new ArrayList<>(a.cards)) {
            if (now >= k.flyAt && now <= k.landAt) {
                double t = (now - k.flyAt) / (double) Math.max(1, k.landAt - k.flyAt);
                Vec3 prev = k.pos;
                Vec3 at = new Vec3(k.from.x + (k.to.x - k.from.x) * t, u.center.y + 1.4, k.from.z + (k.to.z - k.from.z) * t);
                k.pos = at;
                FxDisplays.glide(k.e, at, 1);
                // 날의 바람 · 잘린 자리
                u.dim.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y + 1.6, at.z, 1, 0.2, 0.3, 0.2, 0);
                u.dim.sendParticles(PINK_DUST, at.x, at.y + 1.0, at.z, 6, 0.4, 0.8, 0.4, 0);
                for (ServerPlayer p : targets(u)) {
                    if (k.hit.contains(p.getUUID())) continue;
                    if (!BossKit.nearSegment(p.position(), prev, at, w / 2 + 0.4)) continue;
                    if (bossHit(u, p, d.num("damage"), Opt.of("noSource", true, "knock", knock(k.dir.x * 0.4, k.dir.z * 0.4, 0.25)))) k.hit.add(p.getUUID());
                }
                if (now == k.flyAt) play(u.dim, "entity.player.attack.sweep", k.from, 1.4, 1.0);
                if (now == k.landAt) {
                    // 멈춤: 십자 예고 (뒤집히기 전)
                    Vec3 side = new Vec3(-k.dir.z, 0, k.dir.x);
                    Vec3 g = new Vec3(at.x, u.center.y, at.z);
                    lineMarks(u.dim, g.add(k.dir.scale(-arm)), g.add(k.dir.scale(arm)), cw, (int) (k.flipAt - now), MARK);
                    lineMarks(u.dim, g.add(side.scale(-arm)), g.add(side.scale(arm)), cw, (int) (k.flipAt - now), MARK);
                    play(u.dim, "block.amethyst_block.place", g, 0.8, 1.0);
                }
                continue;
            }
            if (now > k.landAt && now < k.flipAt && (k.flipAt - now) % 6 == 0) {
                u.dim.sendParticles(ParticleTypes.ENCHANT, k.pos.x, k.pos.y + 2, k.pos.z, 10, 0.6, 1.0, 0.6, 0.6);
            }
            if (now >= k.flipAt && !k.flipped) {
                k.flipped = true;
                // 뒤집힘: 뒷면 (보라 무늬) 으로 바뀌며 십자로 터짐
                FxDisplays.retext(k.e, Component.literal(CARD_BACK));
                Vec3 g = new Vec3(k.pos.x, u.center.y, k.pos.z);
                Vec3 side = new Vec3(-k.dir.z, 0, k.dir.x);
                Vec3[][] armsAt = {{g.add(k.dir.scale(-arm)), g.add(k.dir.scale(arm))}, {g.add(side.scale(-arm)), g.add(side.scale(arm))}};
                Set<UUID> hurt = new HashSet<>();
                for (Vec3[] seg : armsAt) {
                    for (ServerPlayer p : targets(u)) {
                        if (hurt.contains(p.getUUID()) || !BossKit.nearSegment(p.position(), seg[0], seg[1], cw / 2 + 0.3)) continue;
                        if (bossHit(u, p, d.num("cross"), Opt.of("noSource", true))) hurt.add(p.getUUID());
                    }
                    Vec3 v = seg[1].subtract(seg[0]);
                    for (double s = 0; s <= 1.0001; s += 0.08) {
                        Vec3 q = seg[0].add(v.scale(s));
                        u.dim.sendParticles(MAG_DUST, q.x, q.y + 0.6, q.z, 2, 0.15, 0.4, 0.15, 0);
                        if ((int) Math.round(s * 100) % 24 == 0) u.dim.sendParticles(ParticleTypes.END_ROD, q.x, q.y + 0.5, q.z, 2, 0.1, 0.3, 0.1, 0.05);
                    }
                }
                nova(u.dim, g, 3.2, PINK, LIGHT, 0.45);
                play(u.dim, "block.glass.break", g, 1.3, 1.0);
                play(u.dim, "entity.firework_rocket.blast", g, 0.9, 0.8);
                Display.TextDisplay e = k.e;
                Tasks.later(6, () -> FxDisplays.remove(e));
                a.cards.remove(k);
            }
        }
    }

    // ------------------------------------------------------------ 패턴: 슬레이프니르의 질주

    /** 여덟 다리 유령 말 (몸 틀: 발 가운데가 0 · 앞 +x) — 검은 몸 · 분홍 갈기 · 빛나는 눈 */
    static List<Part> horseParts() {
        BlockState body = st("black_concrete", Blocks.BLACKSTONE);
        BlockState glow = st("magenta_concrete", Blocks.CRYING_OBSIDIAN);
        BlockState eye = st("pearlescent_froglight", Blocks.SHROOMLIGHT);
        List<Part> ps = new ArrayList<>();
        ps.add(part(body, -2.6, 2.2, -0.9, 5.2, 1.9, 1.8, null, 3));
        ps.add(part(body, 1.5, 2.0, -0.85, 1.3, 2.1, 1.7, null, 3));
        ps.add(part(body, 2.2, 3.4, -0.5, 1.1, 2.6, 1.0, rz(-0.5), 3));
        ps.add(part(body, 3.2, 5.0, -0.55, 2.1, 1.0, 1.1, rz(-0.18), 3));
        ps.add(part(body, 3.3, 5.9, -0.5, 0.3, 0.7, 0.25, null, 3));
        ps.add(part(body, 3.3, 5.9, 0.25, 0.3, 0.7, 0.25, null, 3));
        ps.add(part(eye, 4.5, 5.45, -0.62, 0.32, 0.26, 0.08, null, 15));
        ps.add(part(eye, 4.5, 5.45, 0.54, 0.32, 0.26, 0.08, null, 15));
        ps.add(part(glow, 2.45, 4.2, -0.18, 0.5, 2.8, 0.36, rz(-0.5), 15));
        ps.add(part(glow, -2.8, 2.6, -0.25, 0.6, 2.6, 0.5, rz(0.7), 15));
        // 다리 여덟 (달리는 자세 — 앞뒤로 엇갈림)
        double[][] legs = {{1.9, -0.75, -0.5}, {1.9, 0.3, 0.25}, {1.2, -0.75, 0.35}, {1.2, 0.3, -0.3}, {-1.5, -0.75, 0.5}, {-1.5, 0.3, -0.25}, {-2.2, -0.75, -0.35},
                {-2.2, 0.3, 0.4}};
        for (double[] l : legs) ps.add(part(body, l[0], 0.2, l[1], 0.45, 2.4, 0.45, rz(l[2]), 3));
        return ps;
    }

    public static boolean sleipnir(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj d = u.def.objOrNull("sleipnir");
        M m = mem(u);
        S a = m.acts;
        if (d == null || targets(u).isEmpty()) return false;
        int n = (int) d.num(a.phase3 && d.has("charges3") ? "charges3" : "charges");
        int summon = (int) d.num("summon");
        int tele = (int) d.num("tele");
        int every = (int) d.num("interval");
        int run = (int) d.num("run");
        if (!quiet) u.api.anim(u, "summon", null, ATK, "0");
        sound(u, "entity.skeleton_horse.ambient", feetOf(u), 0.6, 1.6);
        play(u.dim, "entity.horse.angry", feetOf(u), 0.5, 1.4);
        for (int i = 0; i < n; i++) {
            int at = summon + i * every;
            Tasks.later(at, () -> {
                if (!live(u, m)) return;
                List<ServerPlayer> ts = targets(u);
                if (ts.isEmpty()) return;
                ServerPlayer p = ts.get(rnd(0, ts.size() - 1));
                Vec3 dir = dirOf(random() * TAU);
                Vec3[] ends = chord(u.center, arenaRadius(u) + 3, p.position(), dir);
                Vec3 from = ends[0];
                Vec3 to = ends[1];
                lineMarks(u.dim, from, to, d.num("width"), tele, MARK);
                double hk = d.numOr("scale", 2.1);
                rift(u.dim, up(from, 3.0 * hk), 2.9 * hk, (tele + 8) / 20.0);
                play(u.dim, "entity.horse.breathe", from, 0.5, 1.4);
                Tasks.later(tele, () -> {
                    if (live(u, m)) gallop(u, m, from, to, run, d);
                });
            });
        }
        u.api.cast(u, "sleipnir", (int) d.num("length"));
        a.eventUntil = now + summon + (long) (n - 1) * every + tele + run + 4;
        return true;
    }

    /** 말 한 번 달림: 틈 (from) 에서 튀어나와 to 의 틈으로 — 지나는 줄의 사람이 맞고 달리는 쪽으로 밀림 */
    static void gallop(Bosses.Unit u, M m, Vec3 from, Vec3 to, int run, Obj d) {
        Vec3 dir = dirTo(from, to);
        double w = d.num("width");
        double hk = d.numOr("scale", 2.1);
        Group g = group(u.dim, from, angOf(dir), hk, horseParts(), run + 8);
        Set<UUID> hit = new HashSet<>();
        play(u.dim, "entity.horse.gallop", from, 0.8, 1.2);
        play(u.dim, "entity.horse.angry", from, 0.7, 0.9);
        rift(u.dim, up(to, 3.0 * hk), 2.9 * hk, (run + 10) / 20.0);
        Vec3[] last = {from};
        for (int t = 1; t <= run; t++) {
            int tt = t;
            Tasks.later(t, () -> {
                if (!live(u, m)) {
                    remove(g);
                    return;
                }
                double s = tt / (double) run;
                Vec3 at = new Vec3(from.x + (to.x - from.x) * s, from.y, from.z + (to.z - from.z) * s);
                glide(g, at, 1);
                Vec3 head = at.add(dir.scale(4.6 * hk));
                for (ServerPlayer p : targets(u)) {
                    if (hit.contains(p.getUUID()) || !BossKit.nearSegment(p.position(), last[0].subtract(dir.scale(2.8 * hk)), head, w / 2 + 0.3)) continue;
                    if (bossHit(u, p, d.num("damage"), Opt.of("noSource", true))) {
                        hit.add(p.getUUID());
                        double k = d.num("knock");
                        mmorpg.fabric.skill.Kit.knockback(p, dir.x * k, dir.z * k, 0.45);
                    }
                }
                last[0] = at;
                // 발굽 불꽃 · 유령 잔상
                u.dim.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.3, at.z, 12, 1.2 * hk, 0.1, 0.8 * hk, 0.02);
                u.dim.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 3 * hk, at.z, 14, 1.6 * hk, 1.2 * hk, 0.7 * hk, 0.05);
                u.dim.sendParticles(MAG_DUST, at.x - dir.x * 3.0 * hk, at.y + 3.0 * hk, at.z - dir.z * 3.0 * hk, 6, 0.4, 0.8, 0.4, 0);
                if (tt % 3 == 0) play(u.dim, "entity.horse.step_wood", at, 0.6, 1.4);
                if (tt == run) remove(g);
            });
        }
    }

    // ------------------------------------------------------------ 패턴: 나글파르 (손톱의 배)

    /** 손톱의 배 (몸 틀: 용골 가운데가 0 · 앞 +x · 길이 약 34) — 검은 나무 몸 · 밑에 늘어진 쇠못 · 보랏빛 유령 돛 · 분홍 뱃머리 */
    static List<Part> shipParts() {
        BlockState wood = st(Blocks.DARK_OAK_PLANKS);
        BlockState dark = st("stripped_dark_oak_wood", Blocks.DARK_OAK_PLANKS);
        BlockState log = st(Blocks.DARK_OAK_LOG);
        BlockState sail = st("purple_stained_glass", Blocks.CRYING_OBSIDIAN);
        BlockState glow = st("magenta_concrete", Blocks.CRYING_OBSIDIAN);
        BlockState lamp = st("pearlescent_froglight", Blocks.SHROOMLIGHT);
        BlockState nail = st("iron_bars", Blocks.IRON_BLOCK);
        List<Part> ps = new ArrayList<>();
        ps.add(part(wood, -13, 0, -4, 26, 2.5, 8, null, 4));
        ps.add(part(wood, -13, 2.5, -4.5, 26, 2.0, 0.8, null, 4));
        ps.add(part(wood, -13, 2.5, 3.7, 26, 2.0, 0.8, null, 4));
        ps.add(part(dark, -12, 2.4, -3.7, 24, 0.3, 7.4, null, 4));
        ps.add(part(wood, 13, 0.8, -2.5, 3, 2.6, 5, null, 4));
        ps.add(part(wood, 16, 1.6, -1.2, 2.5, 2.4, 2.4, null, 4));
        ps.add(part(glow, 18.2, 3.0, -0.45, 0.9, 1.8, 0.9, null, 15));
        ps.add(part(wood, -16, 2.5, -4, 4, 4.5, 8, null, 4));
        ps.add(part(lamp, -16.05, 4.6, -2.6, 0.1, 0.8, 1.2, null, 15));
        ps.add(part(lamp, -16.05, 4.6, 1.4, 0.1, 0.8, 1.2, null, 15));
        ps.add(part(log, -0.4, 2.5, -0.4, 0.8, 19, 0.8, null, 4));
        ps.add(part(log, 7.6, 2.5, -0.35, 0.7, 15, 0.7, null, 4));
        ps.add(part(sail, -0.1, 7.5, -6.5, 0.15, 12, 13, null, 13));
        ps.add(part(sail, 7.9, 6.5, -5, 0.15, 9.5, 10, null, 13));
        ps.add(part(glow, -0.6, 21.3, -0.6, 1.2, 0.5, 1.2, null, 15));
        for (int i = 0; i < 9; i++) ps.add(part(nail, -11.5 + i * 2.9, -2.6, -0.5 + (i % 2) * 0.4, 1.0, 2.6, 1.0, null, 6));
        return ps;
    }

    public static boolean naglfar(Bosses.Unit u, long now, List<ServerPlayer> list) {
        Obj d = u.def.objOrNull("naglfar");
        M m = mem(u);
        S a = m.acts;
        if (d == null || targets(u).isEmpty()) return false;
        if (!quiet) u.api.anim(u, "summon", null, ATK, "0");
        sound(u, "entity.elder_guardian.curse", feetOf(u), 0.5, 1.4);
        play(u.dim, "block.end_portal.spawn", u.center, 0.6, 1.0);
        double ang = random() * TAU;
        double side = random() < 0.5 ? 1 : -1;
        int wu = (int) d.num("windup");
        int sweep = (int) d.num("sweep");
        pass(u, m, ang, side, wu);
        // 3페이즈: 배가 지나가자마자 돌아옴 (반대쪽 띠가 안전 — 짧은 예고 동안 무대를 가로질러야 함 · 예고가 겹치지 않게 첫 배가 다 지나간 뒤)
        int wu2 = (int) d.numOr("windup2", 50);
        if (a.phase3) {
            Tasks.later(wu + sweep, () -> {
                if (live(u, m)) pass(u, m, ang + Math.PI, side, wu2);
            });
        }
        u.api.cast(u, "naglfar", (int) d.num("length"));
        a.eventUntil = now + wu + sweep + (a.phase3 ? wu2 + sweep : 0) + 6;
        return true;
    }

    /**
     * 배 한 번 지나감: 지나는 쪽 D (ang) · 안전한 띠는 D 에 수직인 N 쪽 가장자리 (side). 예고 windup 틱 (분홍 띠 · 금빛 띠) → sweep 틱 동안 배가 하늘을 지나며 못을 쏟음.
     * 맞는 곳 = 안전한 띠 밖 (s = (p − c)·N ≤ 경계) 가운데 배가 지난 자리
     */
    static void pass(Bosses.Unit u, M m, double ang, double side, int wu) {
        Obj d = u.def.obj("naglfar");
        Vec3 c = u.center;
        double R = safeRadius(u);
        Vec3 D = dirOf(ang);
        Vec3 N = dirOf(ang + Math.PI / 2).scale(side);
        double safeW = 2 * R * d.num("safe");
        double border = R - safeW;
        int sweep = (int) d.num("sweep");
        // 배 크기 (몸 틀 길이 약 34 × k) · 용골 높이
        double k = d.numOr("scale", 1.45);
        // 예고: 위험한 띠 (분홍 — 3.6칸 줄을 3.4칸마다) · 안전한 띠 (금빛 — 성기게). 배가 다 지나갈 때까지 남음 (어디가 안전한지 계속 보이게)
        int show = wu + sweep;
        for (double s = -R + 1.5; s <= border - 0.5; s += 3.4) {
            double half = Math.sqrt(Math.max(0, R * R - s * s)) - 0.6;
            if (half < 1) continue;
            Vec3 mid = c.add(N.scale(s));
            lineMarks(u.dim, mid.add(D.scale(-half)), mid.add(D.scale(half)), 3.6, show, MARK);
        }
        for (double s = border + 1.6; s < R - 0.8; s += 4.2) {
            double half = Math.sqrt(Math.max(0, R * R - s * s)) - 0.6;
            if (half < 1) continue;
            Vec3 mid = c.add(N.scale(s));
            lineMarks(u.dim, mid.add(D.scale(-half)), mid.add(D.scale(half)), 2.4, show, GOLD);
        }
        double halfB = Math.sqrt(Math.max(0, R * R - border * border));
        Vec3 bm = c.add(N.scale(border));
        lineMarks(u.dim, bm.add(D.scale(-halfB)), bm.add(D.scale(halfB)), 1.0, show, GOLD);
        // 배: 위험한 띠 가운데 위 하늘 (용골 높이 height) — 무대 밖 틈에서 나와 반대쪽 틈으로
        double sMid = (-R + border) / 2;
        double y0 = c.y + d.numOr("height", 11);
        double out = R + 22 * k;
        Vec3 start = c.add(N.scale(sMid)).add(D.scale(-out));
        Vec3 end = c.add(N.scale(sMid)).add(D.scale(out));
        start = new Vec3(start.x, y0, start.z);
        end = new Vec3(end.x, y0, end.z);
        Vec3 startF = start;
        Vec3 endF = end;
        double emerge = 8 * k;
        rift(u.dim, startF.add(D.scale(6 * k)).add(0, 6 * k, 0), 9.0 * k, (wu + 10) / 20.0);
        Tasks.later(Math.max(1, wu - 24), () -> {
            if (!live(u, m)) return;
            Group g = group(u.dim, startF, ang, k, shipParts(), 24 + sweep + 12);
            play(u.dim, "entity.elder_guardian.ambient", startF, 0.6, 1.2);
            play(u.dim, "block.bell.resonate", startF, 0.8, 0.6);
            // 틈에서 천천히 나옴 (24틱 동안 8 × k 칸)
            for (int t = 1; t <= 24; t++) {
                int tt = t;
                Tasks.later(t, () -> glide(g, startF.add(D.scale(emerge * tt / 24)), 1));
            }
            Set<UUID> hit = new HashSet<>();
            Vec3 from2 = startF.add(D.scale(emerge));
            int nails = (int) d.num("nails");
            for (int t = 1; t <= sweep; t++) {
                int tt = t;
                Tasks.later(24 + t, () -> {
                    if (!live(u, m)) {
                        remove(g);
                        return;
                    }
                    double s = tt / (double) sweep;
                    Vec3 at = new Vec3(from2.x + (endF.x - from2.x) * s, y0, from2.z + (endF.z - from2.z) * s);
                    glide(g, at, 1);
                    double along = (at.x - c.x) * D.x + (at.z - c.z) * D.z;
                    // 지나간 자리 (배 길이 ± 15) 의 위험한 띠 사람
                    for (ServerPlayer p : targets(u)) {
                        if (hit.contains(p.getUUID())) continue;
                        double ps = (p.getX() - c.x) * N.x + (p.getZ() - c.z) * N.z;
                        double pa = (p.getX() - c.x) * D.x + (p.getZ() - c.z) * D.z;
                        if (ps > border + 0.3 || Math.abs(pa - along) > 16 * k) continue;
                        if (bossHit(u, p, d.num("damage"), Opt.of("noSource", true, "knock", knock(D.x * 0.6, D.z * 0.6, 0.5)))) hit.add(p.getUUID());
                    }
                    // 쏟아지는 못 (위험한 띠 안 — 배 곁)
                    int per = Math.max(1, nails / Math.max(1, sweep / 2));
                    if (tt % 2 == 0) {
                        for (int i = 0; i < per; i++) {
                            double sa = along + (random() - 0.5) * 24 * k;
                            double ss = -R + random() * (border + R);
                            double half = Math.sqrt(Math.max(0, R * R - ss * ss));
                            if (Math.abs(sa) > half) continue;
                            Vec3 q = c.add(D.scale(sa)).add(N.scale(ss));
                            u.dim.sendParticles(ParticleTypes.CRIT, q.x, q.y + 0.4, q.z, 8, 0.3, 0.2, 0.3, 0.3);
                            u.dim.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, q.x, q.y + 0.3, q.z, 3, 0.2, 0.1, 0.2, 0.02);
                            SkillFx.fx(u.dim, "rpg:tele_disc", new Vec3(q.x, q.y + 0.06, q.z), Opt.of("dir", Vec3.ZERO, "size", 1.4, "life", 0.5, "color", VIOLET, "alpha", 0.9));
                        }
                        play(u.dim, "block.anvil.land", at.add(0, -8, 0), 1.6, 0.6);
                    }
                    u.dim.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 18, 12 * k, 1.2, 3.5 * k, 0.02);
                    u.dim.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 6 * k, at.z, 14, 8 * k, 5 * k, 4 * k, 0.05);
                    if (tt % 10 == 0) play(u.dim, "entity.elder_guardian.ambient", at, 0.5, 1.4);
                    if (tt == sweep) remove(g);
                });
            }
        });
    }

    // ------------------------------------------------------------ 협동: 상자 톱질 마술

    /** 마술 상자 하나: 갇힌 사람 · 자리 · 체력 (동료의 공격만) · 끝 틱 · 그림 (상자 · 톱) · 맞는 소품 */
    public static final class Box {
        public UUID who;
        public Vec3 at;
        public double hp;
        public double hpMax;
        public long t0;
        public long until;
        Group box;
        Group saw;
        double spin;
        public BedrockMob prop;
        Display.TextDisplay bar;
        Display.TextDisplay count;
        boolean done;
    }

    static final double BOX_W = 2.4;
    static final double BOX_H = 3.4;
    /** 톱 원판 지름 */
    static final double SAW_D = 4.8;

    /** 마술 상자 (몸 틀: 가운데 아래가 0) — 검은 참나무 틀 · 보랏빛 유리 판 · 금 모서리 · 앞 분홍 별 */
    static List<Part> boxParts() {
        BlockState log = st(Blocks.DARK_OAK_LOG);
        BlockState glass = st("purple_stained_glass", Blocks.CRYING_OBSIDIAN);
        BlockState gold = st(Blocks.GOLD_BLOCK);
        BlockState star = st("magenta_concrete", Blocks.CRYING_OBSIDIAN);
        double h = BOX_W / 2;
        List<Part> ps = new ArrayList<>();
        double t = 0.22;
        for (double[] q : new double[][] {{-h, -h}, {h - t, -h}, {-h, h - t}, {h - t, h - t}}) ps.add(part(log, q[0], 0, q[1], t, BOX_H, t, null, 8));
        for (double y : new double[] {0, BOX_H - 0.2}) {
            ps.add(part(log, -h, y, -h, BOX_W, 0.2, 0.2, null, 8));
            ps.add(part(log, -h, y, h - 0.2, BOX_W, 0.2, 0.2, null, 8));
            ps.add(part(log, -h, y, -h, 0.2, 0.2, BOX_W, null, 8));
            ps.add(part(log, h - 0.2, y, -h, 0.2, 0.2, BOX_W, null, 8));
        }
        ps.add(part(glass, -h + 0.1, 0.2, -h + 0.06, BOX_W - 0.2, BOX_H - 0.4, 0.06, null, 12));
        ps.add(part(glass, -h + 0.1, 0.2, h - 0.12, BOX_W - 0.2, BOX_H - 0.4, 0.06, null, 12));
        ps.add(part(glass, -h + 0.06, 0.2, -h + 0.1, 0.06, BOX_H - 0.4, BOX_W - 0.2, null, 12));
        ps.add(part(glass, h - 0.12, 0.2, -h + 0.1, 0.06, BOX_H - 0.4, BOX_W - 0.2, null, 12));
        ps.add(part(glass, -h, BOX_H, -h, BOX_W, 0.06, BOX_W, null, 12));
        for (double[] q : new double[][] {{-h, -h}, {h - 0.32, -h}, {-h, h - 0.32}, {h - 0.32, h - 0.32}}) ps.add(part(gold, q[0], BOX_H - 0.1, q[1], 0.32, 0.32, 0.32, null, 15));
        ps.add(part(star, -0.3, 1.3, -h - 0.05, 0.6, 0.6, 0.06, null, 15));
        return ps;
    }

    /** 거대한 톱 (원판 — 쇠 판 여덟을 11.25° 씩 돌려 겹친 톱니) · 가운데 금 축. 판의 면 = 몸 틀의 xy (상자를 위에서 아래로 가름) */
    static List<Part> sawParts(double spin) {
        BlockState iron = st(Blocks.IRON_BLOCK);
        BlockState gold = st(Blocks.GOLD_BLOCK);
        List<Part> ps = new ArrayList<>();
        double S = SAW_D;
        for (int i = 0; i < 8; i++) {
            Quaternionf q = rz(spin + i * Math.PI / 16);
            Vector3f o = new Vector3f((float) (-S / 2), (float) (-S / 2), -0.04F);
            q.transform(o);
            ps.add(new Part(iron, new Vec3(o.x(), o.y(), o.z()), new Vec3(S, S, 0.08), q, 12));
        }
        ps.add(part(gold, -0.45, -0.45, -0.14, 0.9, 0.9, 0.28, null, 15));
        return ps;
    }

    public static boolean saw(Bosses.Unit u, long now) {
        Obj K = coop(u, "saw");
        M m = mem(u);
        S a = m.acts;
        List<ServerPlayer> ts = targets(u);
        if (K == null || !a.boxes.isEmpty() || ts.size() < minPlayers()) return false;
        int n = Math.max(1, Math.min((int) K.num(m.phase2 ? "boxes2" : "boxes"), ts.size() - 1));
        List<ServerPlayer> pool = new ArrayList<>(ts);
        Collections.shuffle(pool);
        int time = (int) K.num("time");
        double hp = Math.max(1, u.boss.getMaxHealth() * K.num("hp"));
        u.api.anim(u, "masque", null, ATK, "0");
        sound(u, "entity.illusioner.cast_spell", feetOf(u), 0.8, 1.4);
        play(u.dim, "block.chest.locked", u.center, 0.7, 1.2);
        for (int i = 0; i < n; i++) {
            ServerPlayer p = pool.get(i);
            Box b = new Box();
            b.who = p.getUUID();
            b.at = new Vec3(p.getX(), u.center.y, p.getZ());
            b.t0 = now;
            b.until = now + time;
            b.hpMax = hp;
            b.hp = hp;
            BossKit.teleport(p, new Vec3(b.at.x, b.at.y + 0.05, b.at.z), feetOf(u));
            Status.root(p, time + 10, BossKit.rootLabel("상자 톱질 마술"));
            b.box = group(u.dim, b.at, 0, 1.0, boxParts(), time + 60);
            b.saw = group(u.dim, sawTop(b, 0), 0, 1.0, sawParts(0), time + 60);
            try {
                b.prop = BossKit.spawn(u.dim, STRING, b.at, 0F);
            } catch (RuntimeException err) {
                b.prop = null;
            }
            if (b.prop != null) u.api.addProp(u.enc, b.prop);
            b.bar = label(u.dim, up(b.at, BOX_H + 0.8), bar(1, 10, "§d", "§8"), 3.0, time + 40);
            b.count = label(u.dim, up(b.at, BOX_H + 2.0), "§f" + (time / 20), 4.0, time + 40);
            u.dim.sendParticles(ParticleTypes.REVERSE_PORTAL, b.at.x, b.at.y + 1.5, b.at.z, 40, 0.8, 1.2, 0.8, 0.1);
            a.boxes.add(b);
        }
        return true;
    }

    /** 톱의 가운데 자리: 상자 위 drop 칸에서 상자 가운데 (높이 BOX_H × 0.5) 까지 — 갈수록 빨라짐 */
    static Vec3 sawTop(Box b, double frac) {
        double drop = 14;
        double y = BOX_H * 0.5 + SAW_D * 0.5 + drop * (1 - frac * frac);
        return new Vec3(b.at.x, b.at.y + y, b.at.z);
    }

    static void sawTick(Bosses.Unit u, long now) {
        S a = of(u);
        if (a.boxes.isEmpty()) return;
        Obj K = coop(u, "saw");
        for (Box b : new ArrayList<>(a.boxes)) {
            if (b.done) continue;
            double frac = Math.min(1, (now - b.t0) / (double) Math.max(1, b.until - b.t0));
            Vec3 c = sawTop(b, frac);
            // 톱: 내려오며 돎 (2틱마다 18° — 판을 다시 놓음)
            if (now % 2 == 0 && b.saw != null) {
                b.spin += Math.PI / 10;
                List<Part> ps = sawParts(b.spin);
                for (int i = 0; i < b.saw.ds.size() && i < ps.size(); i++) {
                    b.saw.parts.set(i, ps.get(i));
                    FxDisplays.move(b.saw.ds.get(i), placed(b.saw, ps.get(i), 0), 2);
                }
            }
            if (b.saw != null) glide(b.saw, c, 1);
            if (frac > 0.6) u.dim.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y - 1.6, c.z, 4, 0.8, 0.1, 0.2, 0.05);
            ServerPlayer p = player(u, b.who);
            if (now % 5 == 0) {
                FxDisplays.retext(b.bar, Component.literal(bar(b.hp / b.hpMax, 10, "§d", "§8")));
                long left = Math.max(0, b.until - now);
                FxDisplays.retext(b.count, Component.literal((left <= 60 ? "§c§l" : "§f") + ((left + 19) / 20)));
                if (left <= 60 && now % 10 == 0) play(u.dim, "block.grindstone.use", c, 1.4, 0.7);
            }
            // 갇힌 사람은 머리 위 수를 못 봄 — 1초마다 눈앞에 남은 초 (수만)
            long leftT = b.until - now;
            if (p != null && leftT > 0 && leftT % 20 == 0) BossKit.showFaceText(p, (leftT <= 60 ? "§c§l" : "§f§l") + (leftT / 20), Opt.of("dist", 2.6, "side", 0.0, "up", 0.5));
            if (p != null && hdist(p.position(), b.at) > 0.8) BossKit.teleport(p, new Vec3(b.at.x, b.at.y + 0.05, b.at.z));
            if (b.hp <= 0) {
                sawEnd(u, b, true);
                continue;
            }
            if (now >= b.until) sawEnd(u, b, false);
        }
        if (a.boxes.stream().allMatch(b -> b.done)) a.boxes.clear();
    }

    /** 상자의 끝: 부숴 구함 (조각이 터져 날아감 · 꽃가루) / 톱이 가름 (상자가 둘로 갈라져 미끄러짐 · 갇힌 사람이 크게 맞음) */
    static void sawEnd(Bosses.Unit u, Box b, boolean freed) {
        S a = of(u);
        Obj K = coop(u, "saw");
        b.done = true;
        ServerPlayer p = player(u, b.who);
        if (p != null) Status.unroot(p);
        FxDisplays.remove(b.bar);
        FxDisplays.remove(b.count);
        if (b.prop != null) {
            u.api.dropProp(u.enc, b.prop);
            if (!b.prop.isRemoved()) b.prop.discard();
        }
        Vec3 mid = up(b.at, BOX_H * 0.5);
        if (freed) {
            a.sawFreed++;
            burst(b.box, 3.5, 2.5, 14);
            burst(b.saw, 2.0, 6.0, 12);
            u.dim.sendParticles(PINK_DUST, mid.x, mid.y, mid.z, 60, 1.2, 1.2, 1.2, 0);
            u.dim.sendParticles(GOLD_DUST, mid.x, mid.y, mid.z, 50, 1.4, 1.4, 1.4, 0);
            u.dim.sendParticles(ParticleTypes.FIREWORK, mid.x, mid.y + 1, mid.z, 30, 0.6, 0.6, 0.6, 0.15);
            play(u.dim, "block.chest.open", mid, 1.3, 1.2);
            play(u.dim, "entity.firework_rocket.twinkle", mid, 1.0, 1.0);
            boolean all = true;
            for (Box x : a.boxes) if (!x.done || x.hp > 0) all = false;
            if (all) stagger(u, (int) K.num("stagger"), K.num("bonus")); // 모두 구하면 마술이 망가져 로키가 멈칫
            return;
        }
        a.sawCut++;
        // 갈라짐: 상자 두 쪽이 양옆으로 미끄러짐 (마술의 끝)
        if (b.box != null) {
            for (int i = 0; i < b.box.ds.size(); i++) {
                Part q = b.box.parts.get(i);
                Transformation t = placed(b.box, q, 0);
                org.joml.Vector3fc tr = t.translation();
                double sx = tr.x() + q.size().x / 2 < 0 ? -1.4 : 1.4;
                org.joml.Vector3fc sc = t.scale();
                FxDisplays.move(b.box.ds.get(i), FxDisplays.of(new Vec3(tr.x() + sx, tr.y(), tr.z()), new Quaternionf(t.leftRotation()), sc.x(), sc.y(), sc.z()), 8);
            }
            Group g = b.box;
            Tasks.later(36, () -> remove(g));
        }
        if (b.saw != null) {
            Group s = b.saw;
            glide(s, up(b.at, BOX_H * 0.5 - 0.6), 2);
            Tasks.later(14, () -> remove(s));
        }
        if (p != null) bossHit(u, p, K.num("damage"), Opt.of("noSource", true));
        u.dim.sendParticles(ParticleTypes.CRIT, mid.x, mid.y, mid.z, 50, 0.4, 1.2, 0.4, 0.5);
        u.dim.sendParticles(ParticleTypes.SWEEP_ATTACK, mid.x, mid.y, mid.z, 4, 0.3, 0.8, 0.3, 0);
        play(u.dim, "block.grindstone.use", mid, 0.7, 1.4);
        play(u.dim, "entity.witch.celebrate", feetOf(u), 0.8, 1.4);
    }

    // ------------------------------------------------------------ 협동: 겨우살이 화살

    /** 겨우살이: 든 사람 · 맞힌 수 · 필요한 수 · 끝 틱 · 지난 사람들 */
    public static final class Mist {
        public UUID holder;
        public int hits;
        public int need;
        public long until;
        final List<UUID> held = new ArrayList<>();
        Display.TextDisplay count;
    }

    public static boolean mistletoe(Bosses.Unit u, long now) {
        Obj K = coop(u, "mistletoe");
        M m = mem(u);
        S a = m.acts;
        List<ServerPlayer> ts = targets(u);
        if (K == null || a.mist != null || ts.size() < minPlayers()) return false;
        Mist mi = new Mist();
        mi.until = now + (long) K.num("time");
        mi.need = Math.max((int) K.num("min"), (int) K.num("per") * ts.size());
        ServerPlayer first = ts.get(rnd(0, ts.size() - 1));
        mi.holder = first.getUUID();
        mi.held.add(mi.holder);
        Vec3 f = feetOf(u);
        mi.count = label(u.dim, up(f, heightOf(u) * 0.6), "§a✦ §f0 §7/ §f" + mi.need, 6.5, (int) K.num("time") + 30);
        a.mist = mi;
        u.api.anim(u, "orb", null, ATK, "0");
        sound(u, "block.beacon.power_select", f, 1.2, 1.4);
        play(u.dim, "entity.arrow.shoot", f, 0.8, 1.2);
        dart(u, up(f, heightOf(u) * 0.6), first);
        BossKit.showFaceText(first, "§a§l✦ §f0 §7/ §f" + mi.need, Opt.of("dist", 2.6, "side", 0.0, "up", 0.4));
        return true;
    }

    /** 겨우살이 화살이 날아감 (from → 그 사람 머리 위) */
    static void dart(Bosses.Unit u, Vec3 from, ServerPlayer to) {
        if (to == null) return;
        Vec3 at = to.position().add(0, 2.4, 0);
        Vec3 v = at.subtract(from);
        double L = v.length();
        for (double s = 0; s <= 1.0001; s += Math.min(0.08, 1.0 / Math.max(1, L * 1.5))) {
            Vec3 q = from.add(v.scale(s)).add(0, Math.sin(s * Math.PI) * L * 0.12, 0);
            u.dim.sendParticles(GREEN_DUST, q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
        u.dim.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y, at.z, 12, 0.3, 0.3, 0.3, 0);
        play(u.dim, "block.azalea_leaves.place", at, 1.4, 1.2);
    }

    static void mistTick(Bosses.Unit u, long now) {
        S a = of(u);
        Mist mi = a.mist;
        if (mi == null) return;
        Obj K = coop(u, "mistletoe");
        Vec3 f = feetOf(u);
        double h = heightOf(u);
        ServerPlayer p = player(u, mi.holder);
        if (p == null) {
            List<ServerPlayer> ts = targets(u);
            if (!ts.isEmpty()) passMist(u, mi, ts.get(rnd(0, ts.size() - 1)), null);
            p = player(u, mi.holder);
        }
        if (now % 2 == 0) {
            // 로키: 금빛 축복 (무적) — 몸을 도는 금빛 · 발밑 금빛 판
            for (int i = 0; i < 3; i++) {
                double ang = now * 0.25 + i * TAU / 3;
                double y = (now * 0.6 + i * 7) % h;
                u.dim.sendParticles(GOLD_DUST, f.x + Math.cos(ang) * 3.2, f.y + y, f.z + Math.sin(ang) * 3.2, 2, 0.1, 0.1, 0.1, 0);
            }
            if (p != null) {
                // 든 사람: 초록 고리 · 머리 위 잎 · 로키 가슴까지 초록 줄
                dustRing(u.dim, p.position(), 1.2, 0.15, GREEN_DUST, 12, now * 0.2);
                u.dim.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 2.6, p.getZ(), 2, 0.25, 0.15, 0.25, 0);
                for (double y = 2.2; y < 4.6; y += 0.4) u.dim.sendParticles(GREEN_DUST, p.getX(), p.getY() + y, p.getZ(), 1, 0, 0, 0, 0);
                dustLine(u.dim, p.position().add(0, 1.3, 0), up(f, h * 0.45), GREEN_DUST, 1.4);
            }
        }
        if (now % 6 == 0) SkillFx.fx(u.dim, "rpg:tele_disc", up(f, 0.08), Opt.of("dir", Vec3.ZERO, "size", 4.5, "life", 0.35, "color", GOLD, "alpha", 0.85));
        FxDisplays.glide(mi.count, up(f, h * 0.6), 1);
        if (mi.hits >= mi.need) {
            mistEnd(u, true);
            return;
        }
        long left = mi.until - now;
        if (left > 0 && left <= 100 && left % 20 == 0) title(u, "§a§l" + (left / 20), "");
        if (left <= 0) mistEnd(u, false);
    }

    /** 겨우살이를 다음 사람에게 (지난 사람들 중 가장 오래 안 든 사람 · 지금 든 사람 빼고) */
    static void passMist(Bosses.Unit u, Mist mi, ServerPlayer to, Vec3 from) {
        if (to == null) return;
        Vec3 f0 = from != null ? from : up(feetOf(u), heightOf(u) * 0.6);
        mi.holder = to.getUUID();
        mi.held.remove(mi.holder);
        mi.held.add(mi.holder);
        dart(u, f0, to);
        // 받은 사람 눈앞에 수 (내가 들었다는 것 — 설명 없이 수만)
        BossKit.showFaceText(to, "§a§l✦ §f" + mi.hits + " §7/ §f" + mi.need, Opt.of("dist", 2.6, "side", 0.0, "up", 0.4));
    }

    static ServerPlayer nextHolder(Bosses.Unit u, Mist mi) {
        List<ServerPlayer> ts = others(targets(u), mi.holder);
        if (ts.isEmpty()) return null;
        ServerPlayer best = null;
        int bestAt = Integer.MAX_VALUE;
        for (ServerPlayer p : ts) {
            int at = mi.held.indexOf(p.getUUID());
            if (at < bestAt) {
                bestAt = at;
                best = p;
            }
        }
        return best;
    }

    static void mistEnd(Bosses.Unit u, boolean won) {
        S a = of(u);
        Mist mi = a.mist;
        if (mi == null) return;
        a.mist = null;
        Obj K = coop(u, "mistletoe");
        FxDisplays.remove(mi.count);
        Vec3 f = feetOf(u);
        double h = heightOf(u);
        if (won) {
            u.dim.sendParticles(GOLD_DUST, f.x, f.y + h * 0.5, f.z, 120, 3, h * 0.3, 3, 0);
            u.dim.sendParticles(ParticleTypes.HAPPY_VILLAGER, f.x, f.y + h * 0.5, f.z, 60, 3, h * 0.3, 3, 0);
            play(u.dim, "block.glass.break", f, 0.6, 1.5);
            play(u.dim, "block.beacon.deactivate", f, 1.2, 1.4);
            stagger(u, (int) K.num("stagger"), K.num("bonus"));
            return;
        }
        nova(u.dim, f, arenaRadius(u) * 0.8, GOLD, LIGHT, 0.8);
        for (ServerPlayer p : targets(u)) bossHit(u, p, K.num("fail"), Opt.of("noSource", true));
        heal(u, K.num("heal"));
        sound(u, snd(u, "laugh"), f, 0.6, 1.5);
    }

    // ------------------------------------------------------------ 협동: 시긴의 그릇

    /** 그릇: 든 사람 · 찬 수 · 쏟는 틱 · 다음 방울 · 끝 · 떨어지는 방울 */
    public static final class Bowl {
        public UUID holder;
        public int fill;
        public long emptyAt = NEVER;
        public long next;
        public long until;
        Display.BlockDisplay cup;
        Display.TextDisplay count;
        final List<long[]> drops = new ArrayList<>();
        final List<Vec3> dropAt = new ArrayList<>();
    }

    public static boolean bowl(Bosses.Unit u, long now) {
        Obj K = coop(u, "bowl");
        M m = mem(u);
        S a = m.acts;
        List<ServerPlayer> ts = targets(u);
        if (K == null || a.bowl != null || ts.size() < minPlayers()) return false;
        Bowl b = new Bowl();
        b.until = now + (long) K.num("time");
        b.next = now + 24;
        ServerPlayer h = ts.get(rnd(0, ts.size() - 1));
        b.holder = h.getUUID();
        int life = (int) K.num("time") + 60;
        b.cup = FxDisplays.block(u.dim, h.position().add(0, 2.4, 0), st(Blocks.CAULDRON), FxDisplays.of(new Vec3(-0.75, 0, -0.75), new Quaternionf(), 1.5), life,
                FxDisplays.light(15, 15));
        b.count = label(u.dim, h.position().add(0, 4.4, 0), "§a0 §7/ §a" + (int) K.num("cap"), 3.4, life);
        BossKit.showFaceText(h, "§a§l⚗ §f0 §7/ §f" + (int) K.num("cap"), Opt.of("dist", 2.6, "side", 0.0, "up", 0.4));
        a.bowl = b;
        u.api.anim(u, "summon", null, ATK, "0");
        sound(u, snd(u, "snake"), u.center, 1.4, 1.0);
        play(u.dim, "entity.slime.squish", u.center, 0.6, 1.0);
        // 하늘의 독뱀 (무대 위 틈 · 초록 독 줄기)
        Vec3 sky = up(u.center, 26);
        rift(u.dim, sky, 10.0, (K.num("time") + 10) / 20.0);
        return true;
    }

    static void bowlTick(Bosses.Unit u, long now) {
        S a = of(u);
        Bowl b = a.bowl;
        if (b == null) return;
        Obj K = coop(u, "bowl");
        double catchR = K.num("catch");
        double r = K.num("radius");
        int cap = (int) K.num("cap");
        ServerPlayer h = player(u, b.holder);
        List<ServerPlayer> ts = targets(u);
        if (h == null && !ts.isEmpty()) {
            h = ts.get(rnd(0, ts.size() - 1));
            b.holder = h.getUUID();
        }
        if (h != null) {
            FxDisplays.glide(b.cup, h.position().add(0, 2.4, 0), 1);
            FxDisplays.glide(b.count, h.position().add(0, 4.4, 0), 1);
            if (now % 3 == 0) dustRing(u.dim, h.position(), catchR, 0.12, b.fill >= cap ? VENOM_DUST : GOLD_DUST, 20, now * 0.1);
        }
        Vec3 sky = up(u.center, 26);
        if (now % 4 == 0) u.dim.sendParticles(VENOM_DUST, sky.x, sky.y, sky.z, 8, 3, 1, 3, 0);
        // 새 방울 (사람 곁 · 하늘에서 20틱)
        if (now >= b.next && now < b.until - 20 && b.emptyAt == NEVER && !ts.isEmpty()) {
            b.next = now + (long) K.num(of(u).phase3 && K.has("every3") ? "every3" : "every");
            ServerPlayer t = ts.get(rnd(0, ts.size() - 1));
            Vec3 at = BossLoki.keepIn(u, t.getX() + (random() - 0.5) * 5, t.getZ() + (random() - 0.5) * 5);
            at = new Vec3(at.x, u.center.y, at.z);
            b.drops.add(new long[] {now + 20});
            b.dropAt.add(at);
            SkillFx.fx(u.dim, "rpg:tele_fill", up(at, 0.07), Opt.of("dir", Vec3.ZERO, "size", r, "life", 1.0, "color", VENOM, "alpha", 0.6, "grow", 1.0));
            BossMore.boldRing(u.dim, at, r, 20, VENOM, 1.0);
            Display.BlockDisplay drop = FxDisplays.block(u.dim, up(at, 20), st("lime_stained_glass", Blocks.SLIME_BLOCK), FxDisplays.of(new Vec3(-0.3, 0, -0.3), new Quaternionf(), 0.6), 24,
                    FxDisplays.light(15, 15));
            Tasks.later(2, () -> FxDisplays.move(drop, FxDisplays.of(new Vec3(-0.3, -19.6, -0.3), new Quaternionf(), 0.6), 18));
        }
        // 방울이 떨어짐
        for (int i = b.drops.size() - 1; i >= 0; i--) {
            if (now < b.drops.get(i)[0]) continue;
            Vec3 at = b.dropAt.get(i);
            b.drops.remove(i);
            b.dropAt.remove(i);
            if (h != null && hdist(h.position(), at) <= catchR && b.fill < cap && b.emptyAt == NEVER) {
                b.fill++;
                a.bowlCaught++;
                u.dim.sendParticles(VENOM_DUST, h.getX(), h.getY() + 2.9, h.getZ(), 14, 0.3, 0.2, 0.3, 0);
                play(u.dim, "item.bucket.fill", h.position(), 1.2, 1.0);
                FxDisplays.retext(b.count, Component.literal((b.fill >= cap ? "§c§l" : "§a") + b.fill + " §7/ §a" + cap));
                BossKit.showFaceText(h, (b.fill >= cap ? "§c§l⚗ " : "§a§l⚗ §f") + b.fill + " §7/ §f" + cap, Opt.of("dist", 2.6, "side", 0.0, "up", 0.4));
                if (b.fill >= cap) b.emptyAt = now + (long) K.num("empty");
                continue;
            }
            for (ServerPlayer p : ts) {
                if (hdist(p.position(), at) > r + 0.3) continue;
                if (bossHit(u, p, K.num("damage"), Opt.of("noSource", true))) p.addEffect(new MobEffectInstance(MobEffects.POISON, (int) K.num("poison"), 0, false, true));
            }
            u.dim.sendParticles(VENOM_DUST, at.x, at.y + 0.4, at.z, 30, r * 0.4, 0.2, r * 0.4, 0);
            u.dim.sendParticles(ParticleTypes.ITEM_SLIME, at.x, at.y + 0.4, at.z, 16, r * 0.3, 0.2, r * 0.3, 0.05);
            play(u.dim, "entity.slime.squish", at, 0.7, 0.9);
        }
        // 쏟음 (가득 찬 뒤): 든 사람 둘레의 동료가 맞음 · 로키 곁이면 로키가 독을 뒤집어씀 (멈칫)
        if (b.emptyAt != NEVER) {
            long left = b.emptyAt - now;
            if (h != null && now % 2 == 0) u.dim.sendParticles(VENOM_DUST, h.getX(), h.getY() + 3.0, h.getZ(), 6, 0.3, 0.3, 0.3, 0.02);
            if (left > 0 && left % 10 == 0 && h != null) FxDisplays.retext(b.count, Component.literal("§c§l" + ((left + 19) / 20) + " §2⚗"));
            if (left <= 0) {
                b.emptyAt = NEVER;
                b.fill = 0;
                if (h != null) {
                    double sp = K.num("splash");
                    Vec3 at = h.position();
                    for (ServerPlayer p : ts) {
                        if (p == h || hdist(p.position(), at) > sp) continue;
                        bossHit(u, p, K.num("splashDamage"), Opt.of("noSource", true));
                    }
                    SkillFx.fx(u.dim, "rpg:tele_fill", up(at, 0.07), Opt.of("dir", Vec3.ZERO, "size", sp, "life", 0.6, "color", VENOM, "alpha", 0.7, "grow", 1.0));
                    u.dim.sendParticles(VENOM_DUST, at.x, at.y + 1, at.z, 80, sp * 0.4, 0.6, sp * 0.4, 0);
                    play(u.dim, "item.bucket.empty", at, 0.8, 1.2);
                    if (hdist(at, feetOf(u)) <= K.num("drench")) {
                        a.bowlDrench++;
                        Vec3 f = feetOf(u);
                        u.dim.sendParticles(VENOM_DUST, f.x, f.y + heightOf(u) * 0.6, f.z, 160, 3, heightOf(u) * 0.3, 3, 0);
                        play(u.dim, "entity.ravager.hurt", f, 0.6, 1.4);
                        stagger(u, (int) K.num("stagger"), K.num("bonus"));
                    }
                    ServerPlayer nx = null;
                    double far = -1;
                    for (ServerPlayer p : others(ts, h.getUUID())) {
                        double dd = hdist(p.position(), at);
                        if (dd > far) {
                            far = dd;
                            nx = p;
                        }
                    }
                    if (nx != null) {
                        b.holder = nx.getUUID();
                        dustLine(u.dim, at.add(0, 2.6, 0), nx.position().add(0, 2.6, 0), GOLD_DUST, 0.8);
                        BossKit.showFaceText(nx, "§a§l⚗ §f0 §7/ §f" + cap, Opt.of("dist", 2.6, "side", 0.0, "up", 0.4));
                    }
                    FxDisplays.retext(b.count, Component.literal("§a0 §7/ §a" + cap));
                }
            }
        }
        if (now >= b.until && b.drops.isEmpty() && b.emptyAt == NEVER) {
            a.bowl = null;
            FxDisplays.remove(b.cup);
            FxDisplays.remove(b.count);
        }
    }

    // ------------------------------------------------------------ 협동: 로키의 그물

    /** 그물: 자리 · 떨어지는 틱 · 끝 틱 · 걸린 사람 · 매듭 (맞는 소품 · 체력 · 그림) */
    public static final class Net {
        public Vec3 at;
        public long landAt;
        public long until;
        public final Set<UUID> caught = new HashSet<>();
        public final List<BedrockMob> knots = new ArrayList<>();
        final Map<BedrockMob, double[]> hp = new HashMap<>();
        final Map<BedrockMob, Display.BlockDisplay> knotArt = new HashMap<>();
        Group mesh;
        boolean landed;
    }

    /** 그물 (반지름 r · 몸 틀 가운데 아래가 0): 흰 줄 격자 (2.6칸마다) · 분홍 매듭 */
    static List<Part> netParts(double r) {
        BlockState rope = st("white_wool", Blocks.BONE_BLOCK);
        BlockState knot = st("magenta_concrete", Blocks.CRYING_OBSIDIAN);
        List<Part> ps = new ArrayList<>();
        double step = 2.6;
        for (double o = -r + step / 2; o <= r - 0.3; o += step) {
            double half = Math.sqrt(Math.max(0, r * r - o * o));
            if (half < 0.8) continue;
            ps.add(part(rope, -half, 0, o - 0.05, half * 2, 0.1, 0.1, null, 12));
            ps.add(part(rope, o - 0.05, 0, -half, 0.1, 0.1, half * 2, null, 12));
        }
        for (double x = -r + step / 2; x <= r; x += step * 2) {
            for (double z = -r + step / 2; z <= r; z += step * 2) {
                if (Math.hypot(x, z) > r - 0.5) continue;
                ps.add(part(knot, x - 0.2, -0.1, z - 0.2, 0.4, 0.3, 0.4, null, 15));
            }
        }
        return ps;
    }

    public static boolean net(Bosses.Unit u, long now) {
        Obj K = coop(u, "net");
        M m = mem(u);
        S a = m.acts;
        List<ServerPlayer> ts = targets(u);
        if (K == null || a.net != null || ts.size() < minPlayers()) return false;
        double r = K.num("radius");
        // 가장 많이 모인 사람 쪽 (그 사람 둘레 r 안의 수)
        ServerPlayer best = ts.get(0);
        int most = -1;
        for (ServerPlayer p : ts) {
            int k = 0;
            for (ServerPlayer q : ts) if (hdist(p.position(), q.position()) <= r) k++;
            if (k > most) {
                most = k;
                best = p;
            }
        }
        Net n = new Net();
        Vec3 at = BossLoki.keepIn(u, best.getX(), best.getZ());
        n.at = new Vec3(at.x, u.center.y, at.z);
        int wu = (int) K.num("windup");
        n.landAt = now + wu;
        n.until = n.landAt + (long) K.num("hold");
        // 예고: 바닥의 격자 · 테두리
        for (double o = -r + 1.3; o <= r - 0.3; o += 2.6) {
            double half = Math.sqrt(Math.max(0, r * r - o * o));
            if (half < 0.8) continue;
            lineMarks(u.dim, n.at.add(-half, 0, o), n.at.add(half, 0, o), 0.9, wu, MARK);
            lineMarks(u.dim, n.at.add(o, 0, -half), n.at.add(o, 0, half), 0.9, wu, MARK);
        }
        BossMore.boldRing(u.dim, n.at, r, wu, MARK, 1.0);
        n.mesh = group(u.dim, up(n.at, 20), random() * TAU, 1.0, netParts(r), wu + (int) K.num("hold") + 40);
        Group g = n.mesh;
        Vec3 land = up(n.at, 0.15);
        Tasks.later(2, () -> {
            for (int i = 0; i < g.ds.size(); i++) FxDisplays.move(g.ds.get(i), placed(g, g.parts.get(i), 19.85), Math.max(1, wu - 2));
        });
        a.net = n;
        u.api.anim(u, "orb", null, ATK, "0");
        sound(u, "entity.fishing_bobber.throw", feetOf(u), 0.6, 1.6);
        play(u.dim, "block.wool.place", n.at, 0.6, 1.2);
        return true;
    }

    static void netTick(Bosses.Unit u, long now) {
        S a = of(u);
        Net n = a.net;
        if (n == null) return;
        Obj K = coop(u, "net");
        double r = K.num("radius");
        if (!n.landed && now >= n.landAt) {
            n.landed = true;
            play(u.dim, "block.wool.fall", n.at, 0.6, 1.4);
            u.dim.sendParticles(ParticleTypes.CLOUD, n.at.x, n.at.y + 0.4, n.at.z, 40, r * 0.5, 0.1, r * 0.5, 0.02);
            for (ServerPlayer p : targets(u)) {
                if (hdist(p.position(), n.at) > r) continue;
                n.caught.add(p.getUUID());
                Status.root(p, (int) (n.until - now) + 5, BossKit.rootLabel("로키의 그물"));
            }
            if (n.caught.isEmpty()) {
                // 아무도 안 걸림: 그물만 남았다가 사라짐
                n.until = now + 30;
                return;
            }
            int k = (int) K.num("knots");
            double hp = Math.max(1, u.boss.getMaxHealth() * K.num("knotHp"));
            double a0 = random() * TAU;
            for (int i = 0; i < k; i++) {
                double ang = a0 + TAU * i / k;
                Vec3 q = new Vec3(n.at.x + Math.cos(ang) * (r + 1.2), n.at.y, n.at.z + Math.sin(ang) * (r + 1.2));
                BedrockMob e;
                try {
                    e = BossKit.spawn(u.dim, LokiFaces.FACE, q, 0F);
                } catch (RuntimeException err) {
                    e = null;
                }
                if (e == null) continue;
                u.api.addProp(u.enc, e);
                n.knots.add(e);
                n.hp.put(e, new double[] {hp, hp});
                Display.BlockDisplay art = FxDisplays.block(u.dim, q.add(0, 1.0, 0), st("magenta_concrete", Blocks.CRYING_OBSIDIAN), FxDisplays.of(new Vec3(-0.5, 0, -0.5), rx(0.6), 1.0),
                        (int) (n.until - now) + 20, FxDisplays.light(15, 15));
                if (art != null) n.knotArt.put(e, art);
            }
            return;
        }
        if (!n.landed) {
            if (now % 4 == 0) u.dim.sendParticles(WHITE_THREAD, n.at.x, n.at.y + 10, n.at.z, 20, r * 0.5, 4, r * 0.5, 0);
            return;
        }
        // 걸린 사람: 매 초 조임 · 매듭까지 분홍 줄 (밖 사람에게 어디를 칠지)
        if (now % 20 == 0) {
            for (UUID id : n.caught) {
                ServerPlayer p = player(u, id);
                if (p != null) bossHit(u, p, K.num("dot"), Opt.of("noSource", true));
            }
        }
        if (now % 3 == 0) {
            for (BedrockMob e : n.knots) {
                if (!ok(e)) continue;
                Vec3 q = e.position();
                for (double y = 1; y < 9; y += 0.6) u.dim.sendParticles(MAG_DUST, q.x, q.y + y, q.z, 1, 0, 0, 0, 0);
                dustLine(u.dim, q.add(0, 1.2, 0), up(n.at, 0.3), WHITE_THREAD, 1.0);
            }
        }
        boolean allCut = !n.knots.isEmpty();
        for (BedrockMob e : n.knots) if (ok(e)) allCut = false;
        if (allCut || now >= n.until) netEnd(u, allCut);
    }

    static void netEnd(Bosses.Unit u, boolean freed) {
        S a = of(u);
        Net n = a.net;
        if (n == null) return;
        a.net = null;
        Obj K = coop(u, "net");
        for (UUID id : n.caught) {
            ServerPlayer p = player(u, id);
            if (p == null) continue;
            Status.unroot(p);
            if (!freed) bossHit(u, p, K.num("squeeze"), Opt.of("noSource", true));
        }
        for (BedrockMob e : n.knots) {
            u.api.dropProp(u.enc, e);
            if (!e.isRemoved()) e.discard();
        }
        for (Display.BlockDisplay d : n.knotArt.values()) FxDisplays.remove(d);
        if (freed) {
            burst(n.mesh, 2.5, 1.5, 14);
            u.dim.sendParticles(WHITE_THREAD, n.at.x, n.at.y + 0.6, n.at.z, 80, 4, 0.4, 4, 0);
            play(u.dim, "entity.sheep.shear", n.at, 1.0, 1.4);
        } else {
            remove(n.mesh);
            if (!n.caught.isEmpty()) {
                u.dim.sendParticles(ParticleTypes.CRIT, n.at.x, n.at.y + 1, n.at.z, 60, 3, 0.6, 3, 0.3);
                play(u.dim, "entity.player.hurt_sweet_berry_bush", n.at, 0.6, 1.4);
            }
        }
    }

    // ------------------------------------------------------------ 3페이즈: 라그나로크

    /** 3페이즈로 (레이드 · 체력 phase3.at — afterHurt 가 세운 phase3Pending 다음 pick) */
    public static void ragnarok(Bosses.Unit u, long now) {
        M m = mem(u);
        S a = m.acts;
        Obj P = u.def.obj("phase3");
        a.phase3Pending = false;
        a.phase3 = true;
        u.cast = null;
        u.immune = true;
        int len = (int) P.num("intro");
        u.api.anim(u, "laugh", null, ATK, "0");
        Vec3 f = feetOf(u);
        sound(u, "entity.wither.spawn", f, 0.6, 1.4);
        play(u.dim, "block.end_portal.spawn", u.center, 0.5, 1.4);
        title(u, "§4§l라그나로크", "");
        u.cdMult = P.num("cd");
        double R = arenaRadius(u);
        // 하늘에서 불덩이가 무대 위로 쏟아짐 (연출 — 피해 없음) · 가장자리에 불기둥 · 가운데에서 불꽃 물결
        int meteors = (int) P.numOr("meteors", 16);
        for (int i = 0; i < meteors; i++) {
            int at = 6 + i * Math.max(1, (len - 30) / Math.max(1, meteors));
            Tasks.later(at, () -> {
                if (!live(u, m)) return;
                double ang = random() * TAU;
                double rr = R * (0.3 + random() * 0.62);
                meteor(u, new Vec3(u.center.x + Math.cos(ang) * rr, u.center.y, u.center.z + Math.sin(ang) * rr));
            });
        }
        u.api.cast(u, "ragnarok", len, Bosses.step(20, (x, n2) -> {
            Vec3 c = x.center;
            for (int i = 0; i < 40; i++) {
                double ang = random() * TAU;
                double rr = R * (0.6 + random() * 0.4);
                x.dim.sendParticles(ParticleTypes.FLAME, c.x + Math.cos(ang) * rr, c.y + 12 + random() * 10, c.z + Math.sin(ang) * rr, 4, 0.3, 2, 0.3, 0.02);
            }
            nova(x.dim, c, R, FIRE, LIGHT, 1.2);
            SkillFx.fx(x.dim, "rpg:tele_wave", new Vec3(c.x, c.y + 0.2, c.z), Opt.of("dir", Vec3.ZERO, "speed", 22.0, "size", 1.2, "life", R / 22, "color", FIRE, "alpha", 0.95));
            for (int i = 0; i < 10; i++) {
                double ang = TAU * i / 10;
                Vec3 q = new Vec3(c.x + Math.cos(ang) * (R - 1), c.y, c.z + Math.sin(ang) * (R - 1));
                for (double y = 0; y < 16; y += 0.8) {
                    x.dim.sendParticles(ParticleTypes.FLAME, q.x, q.y + y, q.z, 3, 0.35, 0.2, 0.35, 0.01);
                    if (((int) (y * 10)) % 32 == 0) x.dim.sendParticles(ParticleTypes.LAVA, q.x, q.y + y, q.z, 1, 0.3, 0.2, 0.3, 0);
                }
            }
            play(x.dim, "entity.blaze.shoot", c, 1.6, 0.5);
        }), Bosses.step(48, (x, n2) -> {
            Vec3 c = x.center;
            SkillFx.fx(x.dim, "rpg:tele_wave", new Vec3(c.x, c.y + 0.2, c.z), Opt.of("dir", Vec3.ZERO, "speed", 26.0, "size", 1.4, "life", R / 26, "color", FIRE, "alpha", 0.95));
            play(x.dim, "entity.generic.explode", c, 0.8, 0.6);
        }), Bosses.step(len - 2, (x, n2) -> {
            x.immune = false;
            if (ok(x.boss)) x.boss.stopAnimation(ATK);
            S aa = of(x);
            aa.burnT0 = Tasks.now();
            aa.safeR = R;
        }));
    }

    /** 라그나로크의 불덩이 하나 (하늘 32칸에서 14틱 — 떨어질 자리에 붉은 원) · 땅에 닿으면 터짐 */
    static void meteor(Bosses.Unit u, Vec3 at) {
        int fall = 14;
        double k = 1.6 + random() * 1.0;
        SkillFx.fx(u.dim, "rpg:tele_fill", up(at, 0.07), Opt.of("dir", Vec3.ZERO, "size", k + 1.2, "life", fall / 20.0, "color", FIRE, "alpha", 0.6, "grow", 1.0));
        Display.BlockDisplay d = FxDisplays.block(u.dim, at, st("magma_block", Blocks.NETHERRACK), FxDisplays.of(new Vec3(-k / 2, 32, -k / 2), rx(random() * 2), k), fall + 4,
                FxDisplays.light(15, 15));
        Tasks.later(1, () -> FxDisplays.move(d, FxDisplays.of(new Vec3(-k / 2, 0, -k / 2), rx(random() * 2), k), fall - 1));
        for (int t = 2; t < fall; t += 3) {
            int tt = t;
            Tasks.later(t, () -> {
                double y = 32 * (1 - tt / (double) fall);
                u.dim.sendParticles(ParticleTypes.FLAME, at.x, at.y + y + k / 2, at.z, 10, 0.4, 0.8, 0.4, 0.02);
                u.dim.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + y + k, at.z, 4, 0.3, 0.6, 0.3, 0.01);
            });
        }
        Tasks.later(fall, () -> {
            FxDisplays.remove(d);
            u.dim.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.6, at.z, 2, 0.6, 0.3, 0.6, 0);
            u.dim.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.6, at.z, 40, k * 0.6, 0.5, k * 0.6, 0.08);
            u.dim.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.6, at.z, 10, 0.6, 0.3, 0.6, 0);
            u.dim.sendParticles(FIRE_DUST, at.x, at.y + 0.4, at.z, 24, k * 0.7, 0.2, k * 0.7, 0);
            play(u.dim, "entity.generic.explode", at, 0.7, 0.8 + random() * 0.3);
        });
    }

    static final int WALL_N = 32;
    /** 불꽃 벽 높이 (첫 판 2.6 은 멀리서 바닥 선처럼 보였음 — CI 52031896872) */
    static final double WALL_H = 4.6;

    /** 불꽃 벽 한 판 (가운데에서 각도 a · 반지름 r 의 둘레에 접한 판 — 너비 w · 높이 h · 두께 th) */
    static Transformation wallPanel(double a, double r, double w, double h, double th, double y0) {
        Quaternionf q = new Quaternionf().rotateY((float) -(a + Math.PI / 2));
        Vector3f local = new Vector3f((float) (w / 2), 0F, (float) (th / 2));
        q.transform(local);
        return FxDisplays.of(new Vec3(Math.cos(a) * r - local.x(), y0, Math.sin(a) * r - local.z()), q, w, h, th);
    }

    /** 불꽃 벽을 안전한 원 (반지름 r) 에 맞춤 (처음이면 만듦) — ticks 틱 동안 옮김 */
    static void wallTo(Bosses.Unit u, S a, double r, int ticks) {
        double w = TAU * r / WALL_N + 0.35;
        if (a.wall.isEmpty()) {
            BlockState glass = st("orange_stained_glass", Blocks.GLASS);
            BlockState base = st("magma_block", Blocks.NETHERRACK);
            int life = 20 * 60 * 15;
            for (int i = 0; i < WALL_N; i++) {
                double ang = TAU * i / WALL_N;
                Display.BlockDisplay g = FxDisplays.block(u.dim, u.center, glass, wallPanel(ang, r, w, WALL_H, 0.14, 0.3), life, FxDisplays.light(15, 15));
                Display.BlockDisplay b = FxDisplays.block(u.dim, u.center, base, wallPanel(ang, r, w, 0.3, 0.5, 0), life, FxDisplays.light(15, 15));
                a.wall.add(g);
                a.wall.add(b);
            }
            return;
        }
        for (int i = 0; i < a.wall.size(); i++) {
            double ang = TAU * (i / 2) / WALL_N;
            boolean glassPart = i % 2 == 0;
            FxDisplays.move(a.wall.get(i), glassPart ? wallPanel(ang, r, w, WALL_H, 0.14, 0.3) : wallPanel(ang, r, w, 0.3, 0.5, 0), ticks);
        }
    }

    /** 불타는 무대: 안전한 원이 burn.ticks 동안 R → R × burn.to 로 줄어듦 — 밖은 매 burn.every 틱 피해 · 둘레에 불꽃 벽 (원과 함께 안으로) */
    static void burnTick(Bosses.Unit u, long now) {
        S a = of(u);
        if (!a.phase3 || a.burnT0 == NEVER) return;
        Obj B = u.def.obj("phase3").obj("burn");
        double R = arenaRadius(u);
        double t = Math.min(1, (now - a.burnT0) / Math.max(1, B.num("ticks")));
        a.safeR = R * (1 - (1 - B.num("to")) * t);
        Vec3 c = u.center;
        if (a.wall.isEmpty() || now % 10 == 0) wallTo(u, a, a.safeR, 10);
        if (now % 4 == 0) {
            for (int i = 0; i < 36; i++) {
                double ang = random() * TAU;
                double rr = a.safeR + random() * (R - a.safeR + 0.5);
                double x = c.x + Math.cos(ang) * rr;
                double z = c.z + Math.sin(ang) * rr;
                u.dim.sendParticles(random() < 0.5 ? ParticleTypes.FLAME : ParticleTypes.SOUL_FIRE_FLAME, x, c.y + 0.2, z, 2, 0.3, 0.4, 0.3, 0.02);
            }
            for (int i = 0; i < 24; i++) {
                double ang = TAU * i / 24 + now * 0.01;
                u.dim.sendParticles(FIRE_DUST, c.x + Math.cos(ang) * a.safeR, c.y + WALL_H + 0.6, c.z + Math.sin(ang) * a.safeR, 1, 0, 0.3, 0, 0);
                u.dim.sendParticles(ParticleTypes.FLAME, c.x + Math.cos(ang) * a.safeR, c.y + WALL_H + 0.3, c.z + Math.sin(ang) * a.safeR, 2, 0.3, 0.3, 0.3, 0.01);
            }
        }
        if (now % (long) B.num("every") == 0) {
            for (ServerPlayer p : targets(u)) {
                if (hdist(p.position(), c) <= a.safeR) continue;
                if (bossHit(u, p, B.num("damage"), Opt.of("noSource", true))) {
                    a.burned++;
                    p.level().sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1, p.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
                }
            }
        }
    }

    // ------------------------------------------------------------ 협동 돌림

    /** 협동 기믹이 하나라도 진행 중 (막간극 포함) */
    public static boolean coopActive(Bosses.Unit u) {
        M m = mem(u);
        S a = m.acts;
        return m.spot != null || m.masks != null || m.chand != null || m.inter != null || !a.boxes.isEmpty() || a.mist != null || a.bowl != null || a.net != null;
    }

    static int phaseOf(M m) {
        return m.acts.phase3 ? 3 : m.phase2 ? 2 : 1;
    }

    /** 협동 하나를 시작 (이름) — 시작했으면 true */
    public static boolean startCoop(Bosses.Unit u, String id, long now) {
        return switch (id) {
            case "spot" -> BossLoki.spot(u, now);
            case "chandelier" -> BossLoki.chandelier(u, now);
            case "masks" -> BossLoki.masks(u, now);
            case "saw" -> saw(u, now);
            case "mistletoe" -> mistletoe(u, now);
            case "bowl" -> bowl(u, now);
            case "net" -> net(u, now);
            default -> false;
        };
    }

    /** 돌림 차례 (레이드): 이 페이즈에 나오는 협동을 섞어 차례로 — 같은 것이 잇달아 나오지 않게 */
    public static boolean coopPick(Bosses.Unit u, long now) {
        M m = mem(u);
        S a = m.acts;
        if (!m.raid || coopActive(u) || now < a.coopNext) return false;
        int ph = phaseOf(m);
        if (a.bag.isEmpty()) {
            for (String id : COOPS) {
                Obj o = coop(u, id);
                if (o != null && o.numOr("phase", 1) <= ph) a.bag.add(id);
            }
            Collections.shuffle(a.bag);
            if (a.bag.size() > 1 && a.bag.get(0).equals(a.last)) Collections.swap(a.bag, 0, a.bag.size() - 1);
        }
        while (!a.bag.isEmpty()) {
            String id = a.bag.remove(0);
            Obj o = coop(u, id);
            if (o == null || o.numOr("phase", 1) > ph) continue;
            if (startCoop(u, id, now)) {
                a.last = id;
                a.coopWas = true;
                return true;
            }
        }
        a.coopNext = now + 40;
        return false;
    }

    /** 협동이 끝난 틱을 보고 다음 차례를 잡음 (페이즈마다 rotate.gap) */
    static void coopClock(Bosses.Unit u, long now) {
        M m = mem(u);
        S a = m.acts;
        if (!m.raid) return;
        boolean act = coopActive(u);
        if (a.coopWas && !act) {
            Obj rot = coop(u, "rotate");
            List<Double> g = rot == null ? null : rot.numbersOrNull("gap");
            double[] gap = g == null || g.isEmpty() ? new double[] {520, 440, 380} : g.stream().mapToDouble(Double::doubleValue).toArray();
            int ph = phaseOf(m);
            a.coopNext = now + (long) gap[Math.min(gap.length, ph) - 1];
        }
        a.coopWas = act;
    }

    // ------------------------------------------------------------ 엔진 고리

    /** 싸움 시작 (BossLoki.start) */
    public static void start(Bosses.Unit u, M m, long now) {
        S a = m.acts;
        Obj rot = coop(u, "rotate");
        a.coopNext = rot == null ? NEVER : now + BossLoki.ARRIVE + (long) rot.num("first");
        for (String id : EVENTS) {
            Obj o = u.def.objOrNull(id);
            if (o != null) m.next.put(id, now + BossLoki.ARRIVE + (long) o.numOr("first", 200));
        }
    }

    /** 매 틱 (BossLoki.tick) */
    public static void tick(Bosses.Unit u, long now) {
        if (of(u) == null) return;
        cardsTick(u, now);
        sawTick(u, now);
        mistTick(u, now);
        bowlTick(u, now);
        netTick(u, now);
        burnTick(u, now);
        coopClock(u, now);
    }

    /** 받는 피해 (BossLoki.hurt 의 맨 앞): 겨우살이 동안은 든 사람만 (× mult), 나머지는 무적 */
    public static Bosses.Hurt hurt(Bosses.Unit u, ServerPlayer p, double amount) {
        S a = of(u);
        if (a == null || a.mist == null) return null;
        Mist mi = a.mist;
        if (p == null || !p.getUUID().equals(mi.holder)) return Bosses.Hurt.of(0);
        Obj K = coop(u, "mistletoe");
        mi.hits++;
        a.mistHits++;
        FxDisplays.retext(mi.count, Component.literal("§a✦ §f" + mi.hits + " §7/ §f" + mi.need));
        Vec3 from = p.position().add(0, 2.4, 0);
        ServerPlayer nx = nextHolder(u, mi);
        if (nx != null) passMist(u, mi, nx, from);
        play(u.dim, "block.azalea_leaves.break", feetOf(u), 1.4, 1.0);
        return Bosses.Hurt.of(amount * K.num("mult"), "§a겨우살이 ");
    }

    /** 소품이 맞음: 마술 상자 · 그물 매듭 (갇힌 · 걸린 사람의 공격은 안 통함). 처리했으면 true */
    public static boolean propHit(Bosses.Unit u, Entity prop, ServerPlayer p, double amount) {
        S a = of(u);
        if (a == null || p == null) return false;
        for (Box b : a.boxes) {
            if (b.prop != prop || b.done) continue;
            if (p.getUUID().equals(b.who)) {
                BossKit.showFaceText(p, "§7무적", Opt.of("dist", 2.4, "side", 0.5, "up", 0.1));
                return true;
            }
            b.hp -= amount;
            DamageNumbers.showAt(u.dim, up(b.at, BOX_H + 0.4), "§f" + String.format("%,d", Math.round(amount)));
            play(u.dim, "block.wood.hit", up(b.at, 1.5), 1.0, 1.0);
            u.dim.sendParticles(ParticleTypes.ENCHANTED_HIT, b.at.x, b.at.y + 1.5, b.at.z, 6, 0.6, 0.8, 0.6, 0.1);
            return true;
        }
        Net n = a.net;
        if (n != null && prop instanceof BedrockMob knot && n.hp.containsKey(knot)) {
            if (n.caught.contains(p.getUUID())) {
                BossKit.showFaceText(p, "§7무적", Opt.of("dist", 2.4, "side", 0.5, "up", 0.1));
                return true;
            }
            double[] h = n.hp.get(knot);
            if (h[0] <= 0) return true;
            h[0] -= amount;
            DamageNumbers.showAt(u.dim, knot.position().add(0, 2.2, 0), "§f" + String.format("%,d", Math.round(amount)));
            if (h[0] <= 0) {
                a.netCut++;
                Vec3 q = knot.position();
                u.dim.sendParticles(MAG_DUST, q.x, q.y + 1, q.z, 30, 0.5, 0.5, 0.5, 0);
                play(u.dim, "entity.sheep.shear", q, 1.2, 1.2);
                Display.BlockDisplay art = n.knotArt.remove(knot);
                FxDisplays.remove(art);
                u.api.dropProp(u.enc, knot);
                if (!knot.isRemoved()) knot.discard();
                int leftK = 0;
                for (BedrockMob e : n.knots) if (ok(e)) leftK++;
                for (UUID id : n.caught) {
                    ServerPlayer cp = player(u, id);
                    if (cp != null) BossKit.showFaceText(cp, "§d§l✂ §f" + leftK, Opt.of("dist", 2.6, "side", 0.0, "up", 0.4));
                }
            }
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------ 영상 (찍는 사람 하나 — 동료 몫을 저절로)

    /** 상자: 10틱마다 최대 체력의 13% 를 깎음 (동료가 치는 대신) */
    public static void demoSaw(Bosses.Unit u) {
        M m = mem(u);
        for (int t = 40; t < 160; t += 10) {
            Tasks.later(t, () -> {
                S a = of(u);
                if (a == null || mem(u) != m) return;
                for (Box b : a.boxes) {
                    if (b.done) continue;
                    double amt = b.hpMax * 0.13;
                    b.hp -= amt;
                    DamageNumbers.showAt(u.dim, up(b.at, BOX_H + 0.4), "§f" + String.format("%,d", Math.round(amt)));
                    u.dim.sendParticles(ParticleTypes.ENCHANTED_HIT, b.at.x, b.at.y + 1.5, b.at.z, 8, 0.6, 0.8, 0.6, 0.1);
                    play(u.dim, "block.wood.hit", up(b.at, 1.5), 1.0, 1.0);
                }
            });
        }
    }

    /** 겨우살이: 18틱마다 든 사람이 친 것으로 (든 사람이 하나뿐이라 넘기지 못함) */
    public static void demoMist(Bosses.Unit u) {
        M m = mem(u);
        for (int t = 30; t < 240; t += 18) {
            Tasks.later(t, () -> {
                S a = of(u);
                if (a == null || a.mist == null || mem(u) != m) return;
                ServerPlayer h = player(u, a.mist.holder);
                if (h == null) return;
                Bosses.Hurt r = hurt(u, h, 600);
                if (r != null) DamageNumbers.showAt(u.dim, up(feetOf(u), heightOf(u) * 0.55), "§a겨우살이 §f" + String.format("%,d", Math.round(r.amount())));
            });
        }
    }

    /** 그물: 30틱마다 매듭 하나를 끊음 (밖의 동료 대신) */
    public static void demoNet(Bosses.Unit u) {
        M m = mem(u);
        for (int t = 70; t < 230; t += 30) {
            Tasks.later(t, () -> {
                S a = of(u);
                if (a == null || a.net == null || mem(u) != m) return;
                for (BedrockMob e : a.net.knots) {
                    if (!ok(e)) continue;
                    double[] h = a.net.hp.get(e);
                    if (h == null || h[0] <= 0) continue;
                    h[0] = 0;
                    a.netCut++;
                    Vec3 q = e.position();
                    u.dim.sendParticles(MAG_DUST, q.x, q.y + 1, q.z, 30, 0.5, 0.5, 0.5, 0);
                    play(u.dim, "entity.sheep.shear", q, 1.2, 1.2);
                    FxDisplays.remove(a.net.knotArt.remove(e));
                    u.api.dropProp(u.enc, e);
                    if (!e.isRemoved()) e.discard();
                    break;
                }
            });
        }
    }

    /** 다 거둠 (쓰러짐 · 끝 · 막이 내림) */
    public static void clear(Bosses.Unit u) {
        S a = of(u);
        if (a == null) return;
        for (Display.BlockDisplay d : a.wall) FxDisplays.remove(d);
        a.wall.clear();
        for (Card k : a.cards) FxDisplays.remove(k.e);
        a.cards.clear();
        for (Box b : a.boxes) {
            ServerPlayer p = player(u, b.who);
            if (p != null) Status.unroot(p);
            remove(b.box);
            remove(b.saw);
            FxDisplays.remove(b.bar);
            FxDisplays.remove(b.count);
            if (b.prop != null) {
                u.api.dropProp(u.enc, b.prop);
                if (!b.prop.isRemoved()) b.prop.discard();
            }
        }
        a.boxes.clear();
        if (a.mist != null) FxDisplays.remove(a.mist.count);
        a.mist = null;
        if (a.bowl != null) {
            FxDisplays.remove(a.bowl.cup);
            FxDisplays.remove(a.bowl.count);
        }
        a.bowl = null;
        if (a.net != null) {
            for (UUID id : a.net.caught) {
                ServerPlayer p = player(u, id);
                if (p != null) Status.unroot(p);
            }
            for (BedrockMob e : a.net.knots) {
                u.api.dropProp(u.enc, e);
                if (!e.isRemoved()) e.discard();
            }
            for (Display.BlockDisplay d : a.net.knotArt.values()) FxDisplays.remove(d);
            remove(a.net.mesh);
        }
        a.net = null;
    }
}
