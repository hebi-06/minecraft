package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.BossBaldr.NEVER;
import static mmorpg.fabric.boss.BossBaldr.TAU;
import static mmorpg.fabric.boss.BossBaldr.feetOf;
import static mmorpg.fabric.boss.BossBaldr.live;
import static mmorpg.fabric.boss.BossBaldr.mem;
import static mmorpg.fabric.boss.BossBaldr.night;
import static mmorpg.fabric.boss.BossKit.bossHit;
import static mmorpg.fabric.boss.BossKit.hdist;
import static mmorpg.fabric.boss.BossKit.knock;
import static mmorpg.fabric.boss.BossKit.play;
import static mmorpg.fabric.boss.BossKit.random;
import static mmorpg.fabric.boss.BossKit.rnd;
import static mmorpg.fabric.boss.BossKit.snd;
import static mmorpg.fabric.boss.BossKit.sound;
import static mmorpg.fabric.boss.BossKit.title;
import static mmorpg.fabric.boss.BossLoki.ahead;
import static mmorpg.fabric.boss.BossLoki.angOf;
import static mmorpg.fabric.boss.BossLoki.arenaRadius;
import static mmorpg.fabric.boss.BossLoki.dirOf;
import static mmorpg.fabric.boss.BossLoki.dirTo;
import static mmorpg.fabric.boss.BossLoki.ok;
import static mmorpg.fabric.boss.BossLoki.targets;
import static mmorpg.fabric.boss.BossLoki.up;
import static mmorpg.fabric.boss.LokiActs.bar;
import static mmorpg.fabric.boss.LokiActs.label;
import static mmorpg.fabric.boss.LokiActs.part;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Obj;
import mmorpg.fabric.FxDisplays;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.BossBaldr.M;
import mmorpg.fabric.boss.LokiActs.Group;
import mmorpg.fabric.boss.LokiActs.Part;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.skill.Opt;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2027-01-01 발드르 레이드의 협동 기믹 여섯 (rules_more BOSSES.baldr.coop — 한 번에 하나, 돌아가며). 글 설명은 없고 그림 · 수만:
 * <ul>
 * <li>맹세 깨기 (oath): 사람마다 머리 위에 다른 표시 — 같은 표시의 기둥을 제 손으로 hits 번 쳐 깸. 깨진 기둥은 window 틱 뒤 다시 서므로 모두 같은 때에 깨야 함. 그동안 보스는 무적 (기둥마다 금 사슬)</li>
 * <li>빛 잇기 (mirror): 번호 차례로 서서 보스의 빛을 끝의 봉인까지 이음 — 사이가 link 칸 안, hold 틱 동안</li>
 * <li>정오의 심판 (noon): 기둥 넷 가운데 둘이 무너지고 남은 둘의 그림자에 숨음 — 그림자 하나에 max 명까지</li>
 * <li>장례선 (ship): 불붙은 배를 뒤에서 함께 밀어 보스에게 들이받음</li>
 * <li>눈먼 형제 (hodr · 2페이즈): 회드가 가장 시끄러운 사람 쪽으로 가지를 던짐 — 그 줄 위에 보스가 오면 보스가 꿰뚫림</li>
 * <li>드라우프니르 (rings · 2페이즈): 굴러오는 금고리 하나를 한 사람이 받음 — 받은 사람은 한동안 뜨거워 또 받을 수 없음</li>
 * </ul>
 */
public final class BaldrActs {
    private BaldrActs() {}

    public static final List<String> COOPS = List.of("oath", "mirror", "noon", "ship", "hodr", "rings");
    /** 맹세의 표시 · 색 (머리 위 · 기둥 위) */
    static final String[] SIGN = {"§6§l☀", "§f§l☾", "§d§l★", "§b§l◆"};
    static final String[] NUM = {"§e§l①", "§e§l②", "§e§l③", "§e§l④", "§e§l⑤", "§e§l⑥", "§e§l⑦", "§e§l⑧"};

    public static final class S {
        public Oath oath;
        public Mirror mirror;
        public Noon noon;
        public Ship ship;
        public Hodr hodr;
        public Rings rings;
        public final List<String> bag = new ArrayList<>();
        public String last;
        public long coopNext = NEVER;
        public boolean coopWas;
        /** 시험 기록 */
        public int won;
        public int lost;
        public int pierced;
        public int caught;
        public int slipped;
    }

    public static S of(Bosses.Unit u) {
        M m = mem(u);
        return m == null ? null : m.acts;
    }

    static Obj coop(Bosses.Unit u, String id) {
        Obj c = u.def.objOrNull("coop");
        return c == null ? null : c.objOrNull(id);
    }

    static ServerPlayer player(Bosses.Unit u, UUID id) {
        return LokiActs.player(u, id);
    }

    /** 사람 머리 위의 표시들 (매 틱 따라감) */
    static void follow(Bosses.Unit u, Map<UUID, Display.TextDisplay> tags, double h) {
        for (Map.Entry<UUID, Display.TextDisplay> e : tags.entrySet()) {
            ServerPlayer p = player(u, e.getKey());
            if (p != null) FxDisplays.glide(e.getValue(), p.position().add(0, h, 0), 1);
        }
    }

    static void drop(Map<UUID, Display.TextDisplay> tags) {
        for (Display.TextDisplay d : tags.values()) FxDisplays.remove(d);
        tags.clear();
    }

    static void retext(Display.TextDisplay d, String text) {
        FxDisplays.retext(d, Component.literal(text));
    }

    static void countdown(Bosses.Unit u, long left, String color) {
        if (left > 0 && left <= 100 && left % 20 == 0) {
            title(u, color + "§l" + (left / 20), "");
            play(u.dim, snd(u, "tick"), u.center, 0.7, 1.2);
        }
    }

    static void heal(Bosses.Unit u, double frac) {
        if (!ok(u.boss) || !(frac > 0)) return;
        float max = u.boss.getMaxHealth();
        u.boss.setHealth((float) Math.min(max, u.boss.getHealth() + max * frac));
        Vec3 f = feetOf(u);
        u.dim.sendParticles(ParticleTypes.HEART, f.x, f.y + 16, f.z, 14, 4, 4, 4, 0.05);
    }

    /** 기믹 실패: 전당 위 모두 맞음 · 바닥 전체가 터지는 그림 */
    static void failAll(Bosses.Unit u, double dmg) {
        for (ServerPlayer p : targets(u)) bossHit(u, p, dmg, Opt.of("noSource", true, "knock", knock(0, 0, 0.5)));
        Vec3 f = feetOf(u);
        Chunky.wave(u.dim, up(f, 0.2), 4, arenaRadius(u), 12, night(u));
        for (int i = 0; i < 10; i++) Chunky.pillar(u.dim, ahead(u.center, dirOf(TAU * i / 10), 16 + (i % 2) * 9), dirOf(TAU * i / 10), 5, 5, 9, night(u));
        sound(u, snd(u, "hit"), f, 0.4, 2);
        play(u.dim, "entity.generic.explode", f, 0.6, 2);
        of(u).lost++;
    }

    // ------------------------------------------------------------ 맹세 깨기

    /** 맹세 기둥 하나: 주인 (null = 영상의 동료 몫) · 자리 · 맞는 소품 · 맞힌 수 · 다시 서는 틱 (0 = 서 있음) */
    public static final class Post {
        public UUID who;
        public Vec3 at;
        public BedrockMob prop;
        public int hits;
        public long openUntil;
        long lastHit;
        String sign;
        Group art;
        Display.TextDisplay mark;
        Chunky.Beam chain;
    }

    public static final class Oath {
        public final List<Post> posts = new ArrayList<>();
        final Map<UUID, Display.TextDisplay> tags = new HashMap<>();
        public long until;
        long nextTile;
    }

    static final double POST_H = 9.5;

    /** 맹세 기둥 (몸 틀: 가운데 아래가 0): 흰 돌 · 금 띠 셋 · 꼭대기 금 */
    static List<Part> postParts() {
        List<Part> p = new ArrayList<>();
        BlockState w = Chunky.white();
        BlockState g = Chunky.gold();
        p.add(part(g, -2.2, 0, -2.2, 4.4, 0.8, 4.4, null, 12));
        p.add(part(w, -1.5, 0.8, -1.5, 3.0, 8.0, 3.0, null, 12));
        for (double y : new double[] {2.6, 5.4}) p.add(part(g, -1.7, y, -1.7, 3.4, 0.7, 3.4, null, 15));
        p.add(part(g, -2.0, 8.6, -2.0, 4.0, 0.9, 4.0, null, 15));
        return p;
    }

    public static boolean oath(Bosses.Unit u, long now) {
        Obj K = coop(u, "oath");
        S a = of(u);
        List<ServerPlayer> ts = new ArrayList<>(targets(u));
        if (K == null || a.oath != null || ts.size() < LokiActs.minPlayers()) return false;
        Collections.shuffle(ts);
        Oath o = new Oath();
        int time = (int) K.num("time");
        o.until = now + time;
        o.nextTile = now + 70;
        int n = Bosses.filmDemo ? Math.max(3, ts.size()) : ts.size();
        double a0 = random() * TAU;
        Vec3 f = feetOf(u);
        for (int i = 0; i < n; i++) {
            Post q = new Post();
            q.who = i < ts.size() ? ts.get(i).getUUID() : null;
            q.sign = SIGN[i % SIGN.length];
            q.at = ahead(u.center, dirOf(a0 + TAU * i / n), K.num("ring"));
            q.art = LokiActs.group(u.dim, up(q.at, -POST_H), 0, 1.0, postParts(), time + 40);
            LokiActs.glide(q.art, q.at, 12);
            try {
                q.prop = BossKit.spawn(u.dim, BossLoki.STRING, q.at, 0F);
            } catch (RuntimeException err) {
                q.prop = null;
            }
            if (q.prop != null) u.api.addProp(u.enc, q.prop);
            q.mark = label(u.dim, up(q.at, POST_H + 2.4), q.sign, 9, time + 40);
            q.chain = Chunky.beam(u.dim, up(q.at, 7), up(f, 14), 0.5, false, time + 40);
            o.posts.add(q);
            if (q.who != null) {
                Display.TextDisplay t = label(u.dim, ts.get(i).position().add(0, 3, 0), q.sign, 4.6, time + 40);
                if (t != null) o.tags.put(q.who, t);
            }
        }
        a.oath = o;
        u.cast = null;
        u.immune = true;
        u.api.anim(u, "guard", null, BossBaldr.ATK, "0");
        sound(u, snd(u, "bell"), f, 0.6, 2);
        play(u.dim, "block.chain.place", u.center, 0.5, 2);
        return true;
    }

    /** 맹세 동안 (보스 무적 · 막는 자세) */
    public static boolean guarding(Bosses.Unit u) {
        S a = of(u);
        return a != null && a.oath != null;
    }

    /** 맹세 동안의 보스: 몸짓 없이 해바닥 한 번씩 */
    static boolean guardPick(Bosses.Unit u, long now) {
        Oath o = of(u).oath;
        if (now < o.nextTile || o.until - now < 50) return false;
        o.nextTile = now + 110;
        return BossBaldr.tilesAs(u, rnd(0, 4), 1, false);
    }

    /** 소품이 맞음: 제 기둥만 맞음 (3틱에 한 번) */
    public static void propHit(Bosses.Unit u, Entity prop, ServerPlayer p) {
        S a = of(u);
        if (a == null || a.oath == null) return;
        long now = Tasks.now();
        for (Post q : a.oath.posts) {
            if (q.prop != prop) continue;
            if (q.openUntil > 0) return;
            if (q.who != null && !q.who.equals(p.getUUID())) {
                BossKit.showFaceText(p, q.sign + " §c§l✖", Opt.of("dist", 2.4, "side", 0.0, "up", 0.35));
                return;
            }
            if (now - q.lastHit < 3) return;
            q.lastHit = now;
            strike(u, q);
            return;
        }
    }

    static void strike(Bosses.Unit u, Post q) {
        int need = (int) coop(u, "oath").num("hits");
        q.hits++;
        retext(q.mark, q.sign + "\n" + bar(1 - q.hits / (double) need, need, "§e", "§8"));
        play(u.dim, snd(u, "stone"), up(q.at, 4), 0.8 + q.hits * 0.05, 1.2);
        Chunky.debris(u.dim, up(q.at, 3), 2, 3, Chunky.white(), Chunky.gold());
        if (q.hits < need) return;
        long window = (long) coop(u, "oath").num("window");
        q.openUntil = Tasks.now() + window;
        if (q.chain != null) q.chain.remove();
        q.chain = null;
        LokiActs.burst(q.art, 5, 4, 10);
        retext(q.mark, q.sign + " §a§l✔");
        Chunky.debris(u.dim, up(q.at, 4), 12, 7, Chunky.white(), Chunky.gold());
        play(u.dim, snd(u, "break"), q.at, 0.6, 1.6);
        play(u.dim, "block.chain.break", q.at, 0.6, 2);
        for (Post k : of(u).oath.posts) if (!opened(u, k)) return;
        oathEnd(u, true);
    }

    /** 이 기둥이 깨져 있는지 (주인이 쓰러졌거나 나갔으면 깨진 것으로 침) */
    static boolean opened(Bosses.Unit u, Post q) {
        if (q.openUntil > Tasks.now()) return true;
        if (q.who == null) return false;
        ServerPlayer p = player(u, q.who);
        return p == null || !targets(u).contains(p);
    }

    static void oathTick(Bosses.Unit u, long now) {
        S a = of(u);
        Oath o = a.oath;
        if (o == null) return;
        follow(u, o.tags, 2.9);
        for (Post q : o.posts) {
            if (q.openUntil == 0) continue;
            long left = q.openUntil - now;
            if (left > 0) {
                if (now % 10 == 0) retext(q.mark, q.sign + " §a§l" + (left + 19) / 20);
                continue;
            }
            // 다시 섬
            q.openUntil = 0;
            q.hits = 0;
            q.art = LokiActs.group(u.dim, up(q.at, -POST_H), 0, 1.0, postParts(), (int) (o.until - now) + 40);
            LokiActs.glide(q.art, q.at, 8);
            q.chain = Chunky.beam(u.dim, up(q.at, 7), up(feetOf(u), 14), 0.5, false, (int) (o.until - now) + 40);
            retext(q.mark, q.sign);
            play(u.dim, "block.chain.place", q.at, 0.6, 2);
        }
        long left = o.until - now;
        countdown(u, left, "§e");
        if (left <= 0) oathEnd(u, false);
    }

    static void oathEnd(Bosses.Unit u, boolean won) {
        S a = of(u);
        M m = mem(u);
        Obj K = coop(u, "oath");
        clearOath(u);
        u.immune = false;
        if (won) {
            a.won++;
            sound(u, snd(u, "light"), feetOf(u), 1.2, 2);
            BossBaldr.stagger(u, (int) K.num("stagger"), K.num("bonus"));
            return;
        }
        u.api.anim(u, "unguard", null, BossBaldr.ATK, "0");
        failAll(u, K.num("fail"));
        heal(u, K.num("heal"));
        m.shieldUntil = Tasks.now() + (long) K.num("shieldTicks");
        m.shield = K.num("shield");
        m.nextAttack = Tasks.now() + 30;
    }

    static void clearOath(Bosses.Unit u) {
        S a = of(u);
        if (a.oath == null) return;
        for (Post q : a.oath.posts) {
            LokiActs.remove(q.art);
            FxDisplays.remove(q.mark);
            if (q.chain != null) q.chain.remove();
            if (q.prop != null) {
                u.api.dropProp(u.enc, q.prop);
                if (!q.prop.isRemoved()) q.prop.discard();
            }
        }
        drop(a.oath.tags);
        a.oath = null;
    }

    // ------------------------------------------------------------ 빛 잇기

    public static final class Mirror {
        public final List<UUID> order = new ArrayList<>();
        /** 영상: 동료 몫의 자리 */
        final List<Vec3> ghosts = new ArrayList<>();
        public Vec3 seal;
        public double prog;
        public long until;
        Group art;
        Display.TextDisplay mark;
        final Map<UUID, Display.TextDisplay> tags = new HashMap<>();
        final List<Chunky.Beam> beams = new ArrayList<>();
    }

    /** 봉인 (몸 틀: 가운데 아래가 0 · 앞 +x): 네모난 검은 테 · 가운데 흰 덩어리 */
    static List<Part> sealParts() {
        List<Part> p = new ArrayList<>();
        BlockState d = Chunky.deep();
        BlockState g = Chunky.gold();
        p.add(part(g, -1.6, 0, -4, 3.2, 1, 8, null, 12));
        p.add(part(d, -1, 1, -3.6, 2, 7, 1.6, null, 10));
        p.add(part(d, -1, 1, 2.0, 2, 7, 1.6, null, 10));
        p.add(part(d, -1, 8, -3.6, 2, 1.6, 7.2, null, 10));
        p.add(part(Chunky.white(), -0.8, 2.8, -1.4, 1.6, 2.8, 2.8, null, 15));
        return p;
    }

    public static boolean mirror(Bosses.Unit u, long now) {
        Obj K = coop(u, "mirror");
        S a = of(u);
        List<ServerPlayer> ts = new ArrayList<>(targets(u));
        if (K == null || a.mirror != null || ts.size() < LokiActs.minPlayers()) return false;
        Collections.shuffle(ts);
        Mirror r = new Mirror();
        int time = (int) K.num("time");
        r.until = now + time;
        Vec3 f = feetOf(u);
        // 영상: 봉인을 오른쪽 옆에 (카메라 앞을 가리지 않게 · 동료 몫의 자리는 그 사이)
        double ang = Bosses.filmDemo ? angOf(dirTo(f, ts.get(0).position())) - 1.15 : random() * TAU;
        r.seal = ahead(u.center, dirOf(ang), K.num("ring"));
        r.art = LokiActs.group(u.dim, up(r.seal, -10), ang + Math.PI, 1.0, sealParts(), time + 40);
        LokiActs.glide(r.art, r.seal, 12);
        r.mark = label(u.dim, up(r.seal, 12), bar(0, 10, "§e", "§8"), 5, time + 40);
        for (int i = 0; i < ts.size(); i++) {
            UUID id = ts.get(i).getUUID();
            r.order.add(id);
            Display.TextDisplay t = label(u.dim, ts.get(i).position().add(0, 3, 0), NUM[i % NUM.length], 5, time + 40);
            if (t != null) r.tags.put(id, t);
        }
        if (Bosses.filmDemo && ts.size() == 1) r.ghosts.add(r.seal.add(ts.get(0).position()).scale(0.5).add(0, u.center.y - (r.seal.y + ts.get(0).getY()) / 2, 0));
        for (int i = 0; i <= ts.size() + r.ghosts.size(); i++) r.beams.add(Chunky.beam(u.dim, up(f, 15), up(f, 15.1), 0.05, false, time + 40));
        a.mirror = r;
        u.api.anim(u, "call", null, BossBaldr.ATK, "0");
        sound(u, snd(u, "light"), up(f, 20), 1.0, 2);
        return true;
    }

    static void mirrorTick(Bosses.Unit u, long now) {
        S a = of(u);
        Mirror r = a.mirror;
        if (r == null) return;
        Obj K = coop(u, "mirror");
        follow(u, r.tags, 2.9);
        Vec3 f = feetOf(u);
        List<Vec3> pts = new ArrayList<>();
        pts.add(up(f, 15));
        for (UUID id : r.order) {
            ServerPlayer p = player(u, id);
            if (p != null && targets(u).contains(p)) pts.add(p.position().add(0, 1.3, 0));
        }
        pts.addAll(r.ghosts.stream().map(v -> up(v, 1.3)).toList());
        pts.add(up(r.seal, 4.2));
        // 첫 마디는 보스 몸 둘레 몫을 더함
        boolean all = pts.size() > 2;
        for (int i = 0; i < r.beams.size(); i++) {
            Chunky.Beam b = r.beams.get(i);
            if (i + 1 >= pts.size()) {
                if (now % 2 == 0) b.aim(pts.get(0), up(pts.get(0), 0.1), 0.02, 1);
                continue;
            }
            Vec3 p = pts.get(i);
            Vec3 q = pts.get(i + 1);
            boolean near = all && hdist(p, q) <= K.num("link") + (i == 0 ? 5 : 0) + (Bosses.filmDemo ? 4 : 0);
            if (now % 2 == 0) b.aim(p, q, near ? 0.9 : all ? 0.16 : 0.03, 2);
            all = near;
        }
        r.prog = all ? r.prog + 1 : Math.max(0, r.prog - 0.4);
        double hold = K.num("hold");
        if (now % 4 == 0) {
            retext(r.mark, bar(r.prog / hold, 10, "§e", "§8"));
            if (all) play(u.dim, snd(u, "tile"), r.seal, 0.8 + r.prog / hold, 1.4);
        }
        if (r.prog >= hold) {
            Vec3 s = r.seal;
            clearMirror(u);
            a.won++;
            for (int i = 0; i < 5; i++) {
                Vec3 off = new Vec3(0, 0, 0);
                int k = i;
                Tasks.later(i * 2, () -> Chunky.blade(u.dim, ahead(s, dirTo(s, f), 2 + k), f.add(off), 6 + k * 2.5, 6, false));
            }
            Chunky.pillar(u.dim, s, dirTo(s, f), 7, 7, 12, false);
            sound(u, "entity.warden.sonic_boom", s, 1.5, 2);
            Tasks.later(7, () -> {
                if (live(u, mem(u)) && !mem(u).ending) BossBaldr.stagger(u, (int) K.num("stagger"), K.num("bonus"));
            });
            return;
        }
        long left = r.until - now;
        countdown(u, left, "§e");
        if (left <= 0) {
            clearMirror(u);
            failAll(u, K.num("fail"));
        }
    }

    static void clearMirror(Bosses.Unit u) {
        S a = of(u);
        if (a.mirror == null) return;
        LokiActs.burst(a.mirror.art, 4, 3, 10);
        FxDisplays.remove(a.mirror.mark);
        for (Chunky.Beam b : a.mirror.beams) b.remove();
        drop(a.mirror.tags);
        a.mirror = null;
    }

    // ------------------------------------------------------------ 정오의 심판

    /** 그늘 기둥: 방향 · 자리 · 무너지는 틱 (NEVER = 끝까지) */
    public static final class Shade {
        public Vec3 dir;
        public Vec3 at;
        public Vec3 mid;
        public long fall = NEVER;
        Group art;
        Display.BlockDisplay dark;
        Display.TextDisplay mark;
    }

    public static final class Noon {
        public final List<Shade> shades = new ArrayList<>();
        public long until;
        Display.BlockDisplay sun;
        Display.BlockDisplay rim;
        boolean cast;
    }

    static List<Part> shadeParts() {
        List<Part> p = new ArrayList<>();
        p.add(part(Chunky.gold(), -2.4, 0, -2.6, 4.8, 0.9, 5.2, null, 12));
        p.add(part(Chunky.white(), -1.7, 0.9, -2.0, 3.4, 8.2, 4.0, null, 11));
        p.add(part(Chunky.gold(), -1.95, 4.2, -2.25, 3.9, 0.9, 4.5, null, 14));
        p.add(part(Chunky.white(), -2.2, 9.1, -2.5, 4.4, 1.5, 5.0, null, 11));
        return p;
    }

    public static boolean noon(Bosses.Unit u, long now) {
        Obj K = coop(u, "noon");
        S a = of(u);
        if (K == null || a.noon != null || targets(u).isEmpty()) return false;
        Noon o = new Noon();
        int time = (int) K.num("time");
        o.until = now + time;
        Vec3 f = feetOf(u);
        int n = (int) K.num("pillars");
        double ring = K.num("ring");
        double depth = K.num("depth");
        double w = K.num("width");
        double a0 = random() * TAU;
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < n; i++) order.add(i);
        Collections.shuffle(order);
        int falls = Math.max(0, n - (int) K.num("left"));
        for (int i = 0; i < n; i++) {
            Shade s = new Shade();
            s.dir = dirOf(a0 + TAU * i / n);
            s.at = ahead(f, s.dir, ring);
            s.mid = ahead(f, s.dir, ring + 2.2 + depth / 2);
            s.art = LokiActs.group(u.dim, up(s.at, -11), angOf(s.dir), 1.0, shadeParts(), time + 30);
            LokiActs.glide(s.art, s.at, 10);
            s.dark = Chunky.put(u.dim, s.mid, Chunky.deep(), new Vec3(0, 0.05, 0), depth, 0.06, w, Chunky.yaw(s.dir), time + 10, 7);
            s.mark = label(u.dim, up(s.mid, 4.4), pips(0, (int) K.num("max")), 5, time + 10);
            int k = order.indexOf(i);
            if (k < falls) s.fall = now + Math.round(time * (0.36 + 0.24 * k));
            o.shades.add(s);
        }
        // 머리 위에서 커지는 네모난 해
        Vec3 top = up(f, 36);
        Quaternionf q = new Quaternionf().rotateY(0.785F).rotateX(0.5F);
        o.sun = Chunky.put(u.dim, top, Chunky.white(), Vec3.ZERO, 1, 1, 1, q, time + 12, 15);
        o.rim = Chunky.put(u.dim, top, Chunky.gold(), Vec3.ZERO, 0.8, 1.3, 1.3, q, time + 12, 15);
        Chunky.then(o.sun, 3, Chunky.box(Vec3.ZERO, 9, 9, 9, new Quaternionf(q).rotateY(2.4F)), time - 4);
        Chunky.then(o.rim, 3, Chunky.box(Vec3.ZERO, 7, 11, 11, new Quaternionf(q).rotateY(2.4F)), time - 4);
        a.noon = o;
        u.cast = null;
        u.api.anim(u, "eclipse", null, BossBaldr.ATK, "0");
        sound(u, snd(u, "light"), top, 0.5, 2);
        return true;
    }

    static String pips(int in, int max) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.max(in, max); i++) b.append(in > max ? "§c§l●" : i < in ? "§e§l●" : "§7§l○");
        return b.toString();
    }

    static List<ServerPlayer> inShade(Bosses.Unit u, Shade s, Obj K) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : targets(u)) if (Chunky.inSquare(p.position(), s.mid, s.dir, K.num("depth"), K.num("width"), 0.35)) out.add(p);
        return out;
    }

    static void noonTick(Bosses.Unit u, long now) {
        S a = of(u);
        Noon o = a.noon;
        if (o == null) return;
        Obj K = coop(u, "noon");
        int max = (int) K.num("max");
        for (Shade s : new ArrayList<>(o.shades)) {
            if (now >= s.fall) {
                crumble(u, s);
                o.shades.remove(s);
                continue;
            }
            if (now % 4 == 0) retext(s.mark, pips(inShade(u, s, K).size(), max));
            if (s.fall != NEVER && s.fall - now <= 24 && now % 5 == 0) {
                Chunky.debris(u.dim, up(s.at, 6), 2, 3, Chunky.white(), Chunky.gold());
                play(u.dim, "block.stone.break", s.at, 0.6, 1.2);
            }
        }
        long left = o.until - now;
        countdown(u, left, "§6");
        if (!o.cast && left <= 24) {
            o.cast = true;
            u.api.anim(u, "rays", null, BossBaldr.ATK, "0");
            sound(u, snd(u, "roar"), feetOf(u), 1.0, 2);
        }
        if (left > 0) return;
        // 쏟아지는 빛: 그림자 안 (max 명까지) 만 안전
        Set<UUID> safe = new HashSet<>();
        for (Shade s : o.shades) {
            List<ServerPlayer> in = inShade(u, s, K);
            if (in.size() <= max) for (ServerPlayer p : in) safe.add(p.getUUID());
        }
        Vec3 f = feetOf(u);
        int burned = 0;
        for (ServerPlayer p : targets(u)) {
            if (safe.contains(p.getUUID())) continue;
            burned++;
            Vec3 away = dirTo(f, p.position());
            double[] kk = BossLoki.knockIn(u, p, away.x * 0.8, away.z * 0.8);
            bossHit(u, p, K.num("damage"), Opt.of("noSource", true, "knock", knock(kk[0], kk[1], 0.5)));
        }
        List<Shade> rest = new ArrayList<>(o.shades);
        for (int i = 0; i < 16; i++) {
            Vec3 dd = dirOf(TAU * i / 16);
            boolean hidden = false;
            for (Shade s : rest) if (s.dir.dot(dd) > 0.95) hidden = true;
            if (!hidden) Chunky.blade(u.dim, ahead(f, dd, 6), ahead(f, dd, arenaRadius(u)), 1.8, 7, night(u));
        }
        Chunky.wave(u.dim, up(f, 0.2), 4, arenaRadius(u), 9, false);
        sound(u, "entity.warden.sonic_boom", up(f, 12), 1.1, 2);
        play(u.dim, "entity.generic.explode", f, 0.8, 2);
        for (Shade s : rest) crumble(u, s);
        o.shades.clear();
        clearNoon(u);
        if (burned == 0) {
            a.won++;
            BossBaldr.stagger(u, (int) K.num("stagger"), K.num("bonus"));
        } else a.lost++;
    }

    static void crumble(Bosses.Unit u, Shade s) {
        LokiActs.burst(s.art, 4, 3, 12);
        FxDisplays.remove(s.dark);
        FxDisplays.remove(s.mark);
        Chunky.debris(u.dim, up(s.at, 3), 10, 6, Chunky.white(), Chunky.gold());
        play(u.dim, "entity.generic.explode", s.at, 1.4, 1);
        play(u.dim, "block.stone.break", s.at, 0.5, 2);
    }

    static void clearNoon(Bosses.Unit u) {
        S a = of(u);
        if (a.noon == null) return;
        for (Shade s : a.noon.shades) {
            LokiActs.remove(s.art);
            FxDisplays.remove(s.dark);
            FxDisplays.remove(s.mark);
        }
        FxDisplays.remove(a.noon.sun);
        FxDisplays.remove(a.noon.rim);
        a.noon = null;
    }

    // ------------------------------------------------------------ 장례선

    public static final class Ship {
        /** 보스에서 배 쪽 · 보스까지 거리 (배 가운데) */
        public Vec3 dir;
        public double s;
        public long until;
        public int pushers;
        long nextSpark;
        Group art;
        Display.BlockDisplay zone;
        Display.TextDisplay mark;
    }

    static final double SHIP_HALF = 6.5;

    /** 불붙은 장례선 (몸 틀: 용골 가운데가 0 · 앞 +x · 길이 약 14): 나무 몸 · 방패 · 흰 돛 · 금 뱃머리 · 갑판의 불 */
    static List<Part> pyreParts() {
        List<Part> p = new ArrayList<>();
        BlockState wood = LokiActs.st(Blocks.SPRUCE_PLANKS);
        BlockState dark = LokiActs.st(Blocks.DARK_OAK_PLANKS);
        BlockState log = LokiActs.st(Blocks.DARK_OAK_LOG);
        BlockState fire = LokiActs.st(Blocks.FIRE);
        p.add(part(dark, -5.5, 0, -1.8, 11, 1.2, 3.6, null, 12));
        p.add(part(wood, -6.0, 1.2, -2.5, 12, 1.5, 0.7, null, 13));
        p.add(part(wood, -6.0, 1.2, 1.8, 12, 1.5, 0.7, null, 13));
        p.add(part(dark, -5.6, 1.1, -1.9, 11.2, 0.3, 3.8, null, 12));
        p.add(part(wood, 5.5, 0.8, -1.2, 1.6, 3.0, 2.4, null, 13));
        p.add(part(dark, 6.6, 2.6, -0.7, 1.2, 3.0, 1.4, null, 13));
        p.add(part(Chunky.gold(), 6.6, 5.2, -0.9, 2.4, 1.3, 1.8, null, 15));
        p.add(part(wood, -7.2, 1.0, -1.4, 1.6, 3.4, 2.8, null, 13));
        p.add(part(log, -0.4, 1.3, -0.4, 0.8, 9.5, 0.8, null, 13));
        p.add(part(Chunky.white(), 0.5, 4.2, -3.6, 0.2, 5.4, 7.2, null, 14));
        p.add(part(Chunky.gold(), 0.6, 6.2, -3.6, 0.2, 1.3, 7.2, null, 15));
        for (int i = 0; i < 4; i++) {
            p.add(part(i % 2 == 0 ? Chunky.gold() : Chunky.white(), -4.4 + i * 2.6, 1.4, -2.8, 1.5, 1.5, 0.3, null, 14));
            p.add(part(i % 2 == 0 ? Chunky.white() : Chunky.gold(), -4.4 + i * 2.6, 1.4, 2.5, 1.5, 1.5, 0.3, null, 14));
        }
        for (double[] f : new double[][] {{-4.4, -1.2, 2.2}, {-2.0, -0.6, 2.6}, {1.6, -1.4, 2.2}, {3.4, -0.4, 2.0}}) p.add(part(fire, f[0], 1.4, f[1], f[2], f[2] * 1.3, f[2], null, 15));
        return p;
    }

    public static boolean ship(Bosses.Unit u, long now) {
        Obj K = coop(u, "ship");
        S a = of(u);
        List<ServerPlayer> ts = targets(u);
        if (K == null || a.ship != null || ts.size() < LokiActs.minPlayers()) return false;
        Ship h = new Ship();
        int time = (int) K.num("time");
        Vec3 f = feetOf(u);
        h.dir = Bosses.filmDemo ? dirOf(angOf(dirTo(f, ts.get(0).position())) + 0.9) : dirOf(random() * TAU);
        // 미는 자리 (배 뒤) 가 싸움 원 안에 오는 가장 먼 거리에서 시작 (보스가 가운데에서 걸어 나와 있으면 그만큼 가까이)
        h.s = K.num("from");
        while (h.s > K.num("to") + 6 && hdist(zoneAt(u, h, K), u.center) > arenaRadius(u) - 4) h.s -= 0.5;
        h.until = now + time;
        h.nextSpark = now + 50;
        Vec3 at = ahead(f, h.dir, h.s);
        h.art = LokiActs.group(u.dim, up(at, -8), angOf(h.dir) + Math.PI, 1.0, pyreParts(), time + 30);
        LokiActs.glide(h.art, up(at, 0.1), 14);
        List<Double> z = K.numbersOrNull("zone");
        h.zone = Chunky.put(u.dim, zoneAt(u, h, K), Chunky.white(), new Vec3(0, 0.05, 0), z.get(0), 0.06, z.get(1), Chunky.yaw(h.dir), time + 20, 15);
        h.mark = label(u.dim, up(zoneAt(u, h, K), 3.8), pips(0, 3), 5, time + 20);
        a.ship = h;
        u.api.anim(u, "call", null, BossBaldr.ATK, "0");
        sound(u, snd(u, "bell"), at, 0.5, 2);
        play(u.dim, "item.goat_horn.sound.1", at, 0.8, 2);
        return true;
    }

    /** 미는 자리 (배 뒤 네모의 가운데) */
    public static Vec3 zoneAt(Bosses.Unit u, Ship h, Obj K) {
        return ahead(feetOf(u), h.dir, h.s + SHIP_HALF + K.numbersOrNull("zone").get(0) / 2 - 0.5);
    }

    static void shipTick(Bosses.Unit u, long now) {
        S a = of(u);
        Ship h = a.ship;
        if (h == null) return;
        Obj K = coop(u, "ship");
        List<Double> z = K.numbersOrNull("zone");
        Vec3 f = feetOf(u);
        Vec3 zone = zoneAt(u, h, K);
        int in = 0;
        for (ServerPlayer p : targets(u)) if (Chunky.inSquare(p.position(), zone, h.dir, z.get(0), z.get(1), 0.4)) in++;
        if (Bosses.filmDemo) in = Math.max(in, 3);
        h.pushers = (int) Math.min(K.num("max"), in);
        h.s -= h.pushers * K.num("push");
        Vec3 at = ahead(f, h.dir, h.s);
        if (now % 2 == 0) {
            LokiActs.glide(h.art, up(at, 0.1), 2);
            FxDisplays.glide(h.zone, zoneAt(u, h, K), 2);
            FxDisplays.glide(h.mark, up(zoneAt(u, h, K), 3.8), 2);
            u.dim.sendParticles(ParticleTypes.FLAME, at.x, at.y + 2.6, at.z, 5, 2.4, 0.4, 2.4, 0.02);
            u.dim.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 4, at.z, 1, 1.5, 0.5, 1.5, 0.02);
        }
        if (now % 4 == 0) retext(h.mark, pips(in, 3));
        if (h.pushers > 0 && now % 12 == 0) play(u.dim, "block.wood.step", at, 0.5, 1.6);
        // 불똥: 미는 사람 하나의 발밑
        if (now >= h.nextSpark) {
            h.nextSpark = now + 46;
            List<ServerPlayer> ts = targets(u);
            if (!ts.isEmpty()) {
                ServerPlayer t = ts.get(rnd(0, ts.size() - 1));
                Vec3 c = new Vec3(t.getX(), u.center.y, t.getZ());
                Chunky.square(u.dim, c, h.dir, 4.6, 4.6, 26, false);
                Tasks.later(26, () -> {
                    if (!live(u, mem(u)) || mem(u).ending) return;
                    Chunky.pillar(u.dim, c, h.dir, 4.4, 4.4, 5, false);
                    play(u.dim, "entity.blaze.shoot", c, 0.7, 1.2);
                    for (ServerPlayer p : targets(u)) if (Chunky.inSquare(p.position(), c, h.dir, 4.6, 4.6, 0.25)) bossHit(u, p, 720, Opt.of("noSource", true, "knock", knock(0, 0, 0.4)));
                });
            }
        }
        if (h.s <= K.num("to")) {
            Group g = h.art;
            clearShip(u, false);
            LokiActs.burst(g, 9, 7, 14);
            Chunky.pillar(u.dim, ahead(f, h.dir, 5), h.dir, 9, 9, 14, false);
            Chunky.debris(u.dim, up(ahead(f, h.dir, 5), 4), 30, 14, Chunky.gold(), Chunky.goldRim(), Chunky.white());
            sound(u, "entity.generic.explode", f, 0.5, 2);
            u.dim.sendParticles(ParticleTypes.FLAME, f.x, f.y + 8, f.z, 120, 5, 6, 5, 0.1);
            a.won++;
            if (ok(u.boss)) u.boss.setHealth((float) Math.max(u.boss.getMaxHealth() * 0.02, u.boss.getHealth() - u.boss.getMaxHealth() * K.num("cut")));
            BossBaldr.stagger(u, (int) K.num("stagger"), K.num("bonus"));
            return;
        }
        long left = h.until - now;
        countdown(u, left, "§6");
        if (left <= 0) {
            Group g = h.art;
            clearShip(u, false);
            LokiActs.burst(g, 9, 7, 14);
            failAll(u, K.num("fail"));
        }
    }

    static void clearShip(Bosses.Unit u, boolean art) {
        S a = of(u);
        if (a.ship == null) return;
        if (art) LokiActs.remove(a.ship.art);
        FxDisplays.remove(a.ship.zone);
        FxDisplays.remove(a.ship.mark);
        a.ship = null;
    }

    // ------------------------------------------------------------ 눈먼 형제

    public static final class Hodr {
        public Vec3 at;
        public int left;
        public long throwAt;
        public UUID who;
        public Vec3 dir;
        public boolean locked;
        public final Map<UUID, Double> noise = new HashMap<>();
        final Map<UUID, Vec3> was = new HashMap<>();
        final Map<UUID, Display.TextDisplay> tags = new HashMap<>();
        Group body;
        Group spear;
        Chunky.Beam aim;
    }

    /** 회드 (몸 틀: 발 가운데가 0 · 앞 +x · 키 약 17): 검은 덩어리 거인 · 눈을 가린 흰 띠 · 치켜든 오른팔 */
    static List<Part> hodrParts() {
        List<Part> p = new ArrayList<>();
        BlockState b = Chunky.dark();
        BlockState d = Chunky.deep();
        p.add(part(b, -1.4, 0, -3.0, 2.8, 5.5, 2.4, null, 7));
        p.add(part(b, -1.4, 0, 0.6, 2.8, 5.5, 2.4, null, 7));
        p.add(part(d, -1.9, 5.2, -3.4, 3.8, 1.4, 6.8, null, 8));
        p.add(part(b, -2.0, 6.4, -3.8, 4.0, 5.6, 7.6, null, 7));
        p.add(part(d, -2.3, 10.6, -4.6, 4.6, 1.8, 9.2, null, 8));
        p.add(part(b, -1.6, 12.4, -1.8, 3.4, 3.6, 3.6, null, 7));
        p.add(part(Chunky.white(), -1.75, 13.6, -1.95, 3.7, 1.2, 3.9, null, 15));
        p.add(part(Chunky.white(), -2.9, 12.6, 0.4, 1.3, 0.8, 0.8, null, 15));
        p.add(part(b, -1.3, 5.4, -6.4, 2.6, 5.4, 2.6, null, 7));
        p.add(part(b, -1.3, 2.4, -6.3, 2.4, 3.2, 2.4, null, 7));
        p.add(part(b, -1.6, 11.4, 4.0, 2.6, 5.6, 2.6, null, 7));
        p.add(part(d, -1.8, 16.6, 3.8, 3.0, 1.8, 3.0, null, 8));
        return p;
    }

    /** 흰 가지 창 (몸 틀: 가운데가 0 · 앞 +x · 길이 약 14): 흰 나무 · 곁가지 · 끝마다 금 열매 */
    static List<Part> branchParts() {
        List<Part> p = new ArrayList<>();
        BlockState w = Chunky.white();
        BlockState g = Chunky.gold();
        p.add(part(w, -7, -0.5, -0.5, 13, 1.0, 1.0, null, 15));
        p.add(part(g, 6, -0.75, -0.75, 1.5, 1.5, 1.5, null, 15));
        p.add(part(w, -4.5, 0.4, -0.35, 0.7, 2.4, 0.7, LokiActs.rz(0.6), 15));
        p.add(part(g, -6.2, 2.4, -0.5, 1.0, 1.0, 1.0, null, 15));
        p.add(part(w, -1.5, -0.35, 0.3, 0.7, 0.7, 2.6, null, 15));
        p.add(part(g, -1.65, -0.5, 2.8, 1.0, 1.0, 1.0, null, 15));
        p.add(part(w, 1.8, -0.35, -2.8, 0.7, 0.7, 2.6, null, 15));
        p.add(part(g, 1.65, -0.5, -3.8, 1.0, 1.0, 1.0, null, 15));
        return p;
    }

    public static boolean hodr(Bosses.Unit u, long now) {
        Obj K = coop(u, "hodr");
        S a = of(u);
        List<ServerPlayer> ts = targets(u);
        if (K == null || a.hodr != null || ts.size() < LokiActs.minPlayers()) return false;
        Hodr h = new Hodr();
        Vec3 f = feetOf(u);
        double ang = Bosses.filmDemo ? angOf(dirTo(f, ts.get(0).position())) + Math.PI + 0.12 : random() * TAU;
        h.at = ahead(u.center, dirOf(ang), K.num("ring"));
        h.left = (int) K.num("throws");
        h.throwAt = now + 30 + (long) K.num("aim");
        int life = 60 + h.left * ((int) K.num("aim") + 30);
        h.body = LokiActs.group(u.dim, up(h.at, -19), ang + Math.PI, 1.0, hodrParts(), life);
        LokiActs.glide(h.body, h.at, 20);
        h.spear = LokiActs.group(u.dim, up(h.at, -4), ang + Math.PI, 1.0, branchParts(), life);
        LokiActs.glide(h.spear, up(h.at, 19.4), 20);
        for (ServerPlayer p : ts) {
            Display.TextDisplay t = label(u.dim, p.position().add(0, 3, 0), "§8§l♪", 4.4, life);
            if (t != null) h.tags.put(p.getUUID(), t);
        }
        a.hodr = h;
        u.api.anim(u, "call", null, BossBaldr.ATK, "0");
        sound(u, snd(u, "void"), h.at, 0.5, 2);
        play(u.dim, "entity.warden.emerge", h.at, 0.7, 1.4);
        return true;
    }

    /** 사람이 보스를 침 (소리가 남) */
    static void heard(Bosses.Unit u, ServerPlayer p) {
        S a = of(u);
        if (a == null || a.hodr == null || p == null) return;
        a.hodr.noise.merge(p.getUUID(), 0.9, (x, y) -> Math.min(14, x + y));
    }

    static void hodrTick(Bosses.Unit u, long now) {
        S a = of(u);
        Hodr h = a.hodr;
        if (h == null) return;
        Obj K = coop(u, "hodr");
        follow(u, h.tags, 2.9);
        // 시끄러움: 움직인 만큼 + 친 만큼, 조금씩 가라앉음
        ServerPlayer loud = null;
        double most = -1;
        for (ServerPlayer p : targets(u)) {
            Vec3 w = h.was.put(p.getUUID(), p.position());
            double moved = w == null ? 0 : Math.min(1.2, w.distanceTo(p.position()) * 2.4);
            double v = Math.min(14, h.noise.getOrDefault(p.getUUID(), 0.0) * 0.93 + moved);
            h.noise.put(p.getUUID(), v);
            if (now % 4 == 0) {
                Display.TextDisplay t = h.tags.get(p.getUUID());
                int k = v > 7 ? 3 : v > 3 ? 2 : v > 0.8 ? 1 : 0;
                boolean me = p.getUUID().equals(h.who);
                retext(t, k == 0 ? "§8§l♪" : (me ? "§c§l" : "§f§l") + "♪".repeat(k));
            }
            if (v > most) {
                most = v;
                loud = p;
            }
        }
        long left = h.throwAt - now;
        if (loud == null) return;
        double L = arenaRadius(u) * 2 - 3;
        if (left > K.num("lock")) {
            h.who = loud.getUUID();
            h.dir = dirTo(h.at, loud.position());
            Vec3 from = up(h.at, 0.35);
            Vec3 to = up(ahead(h.at, h.dir, L), 0.35);
            if (left <= K.num("aim")) {
                if (h.aim == null) h.aim = Chunky.beam(u.dim, from, to, 0.5, true, (int) (left + 60));
                else if (now % 2 == 0) h.aim.aim(from, to, 2);
            }
            if (now % 20 == 0) play(u.dim, "entity.warden.heartbeat", h.at, 1.0, 2);
            return;
        }
        if (!h.locked) {
            h.locked = true;
            if (h.aim != null) h.aim.remove();
            h.aim = null;
            Chunky.square(u.dim, ahead(h.at, h.dir, L / 2), h.dir, L, K.num("width"), (int) Math.max(4, left), true);
            play(u.dim, "entity.warden.sonic_charge", h.at, 1.6, 2);
        }
        if (left > 0) return;
        // 던짐
        Vec3 dir = h.dir;
        Vec3 end = ahead(h.at, dir, L);
        Vec3 f = feetOf(u);
        double along = (f.x - h.at.x) * dir.x + (f.z - h.at.z) * dir.z;
        boolean boss = along > 0 && BossKit.nearSegment(f, h.at, end, 3.8);
        double reach = boss ? along : L;
        Group sp = LokiActs.group(u.dim, up(h.at, 16), angOf(dir), 1.0, branchParts(), 30);
        LokiActs.remove(h.spear);
        Vec3 land = ahead(h.at, dir, reach);
        Tasks.later(1, () -> LokiActs.glide(sp, up(land, boss ? 12 : 1.4), 6));
        Tasks.later(8, () -> LokiActs.burst(sp, 3, 3, 10));
        play(u.dim, "item.trident.throw", h.at, 0.5, 2);
        Tasks.later(5, () -> {
            if (!live(u, mem(u)) || mem(u).ending) return;
            for (ServerPlayer p : targets(u)) {
                double k = (p.getX() - h.at.x) * dir.x + (p.getZ() - h.at.z) * dir.z;
                if (k < 0 || k > reach + 1 || !BossKit.nearSegment(p.position(), h.at, end, K.num("width") / 2 + 0.3)) continue;
                bossHit(u, p, K.num("damage"), Opt.of("noSource", true, "knock", knock(dir.x * 0.6, dir.z * 0.6, 0.4)));
            }
        });
        if (boss) {
            a.pierced++;
            a.won++;
            Tasks.later(7, () -> {
                if (!live(u, mem(u)) || mem(u).ending) return;
                Chunky.debris(u.dim, up(f, 12), 26, 12, Chunky.white(), Chunky.gold(), Chunky.night());
                sound(u, "item.trident.hit", up(f, 12), 0.5, 2);
                sound(u, snd(u, "break"), up(f, 12), 0.5, 2);
                BossBaldr.stagger(u, (int) K.num("stagger"), K.num("bonus"));
            });
            clearHodr(u, true);
            return;
        }
        h.left--;
        h.locked = false;
        h.throwAt = now + 20 + (long) K.num("aim");
        if (h.left <= 0) {
            clearHodr(u, true);
            failAll(u, K.num("leave"));
            return;
        }
        Tasks.later(14, () -> {
            if (a.hodr != h) return;
            h.spear = LokiActs.group(u.dim, up(h.at, 19.4), angOf(dirTo(h.at, feetOf(u))), 1.0, branchParts(), (int) (h.left * (K.num("aim") + 30)) + 40);
            play(u.dim, "block.azalea_leaves.place", h.at, 0.6, 2);
        });
    }

    static void clearHodr(Bosses.Unit u, boolean sink) {
        S a = of(u);
        Hodr h = a.hodr;
        if (h == null) return;
        if (h.aim != null) h.aim.remove();
        LokiActs.remove(h.spear);
        Group b = h.body;
        if (sink) {
            LokiActs.glide(b, up(h.at, -20), 24);
            Tasks.later(26, () -> LokiActs.remove(b));
        } else LokiActs.remove(b);
        drop(h.tags);
        a.hodr = null;
    }

    // ------------------------------------------------------------ 드라우프니르

    public static final class Ring {
        public Vec3 dir;
        public double r;
        public boolean done;
        final Set<UUID> burned = new HashSet<>();
        final List<Display.BlockDisplay> parts = new ArrayList<>();
        Vec3 at;
    }

    public static final class Rings {
        public final List<Ring> rings = new ArrayList<>();
        public int wave;
        public long nextWave;
        public int slipped;
        /** 뜨거운 사람 → 식는 틱 */
        public final Map<UUID, Long> hot = new HashMap<>();
        final Map<UUID, Display.TextDisplay> tags = new HashMap<>();
    }

    static final double RING_R = 2.3;

    public static boolean rings(Bosses.Unit u, long now) {
        Obj K = coop(u, "rings");
        S a = of(u);
        if (K == null || a.rings != null || targets(u).size() < LokiActs.minPlayers()) return false;
        Rings r = new Rings();
        r.nextWave = now + 24;
        a.rings = r;
        u.api.anim(u, "call", null, BossBaldr.ATK, "0");
        sound(u, snd(u, "bell"), feetOf(u), 1.3, 2);
        return true;
    }

    static void ringWave(Bosses.Unit u, Rings r, Obj K) {
        int n = Math.max(Bosses.filmDemo ? 4 : 2, targets(u).size());
        double a0 = random() * TAU;
        for (int i = 0; i < n; i++) {
            Ring g = new Ring();
            g.dir = dirOf(a0 + TAU * i / n);
            g.r = K.num("from");
            g.at = ahead(feetOf(u), g.dir, g.r);
            for (int k = 0; k < 8; k++) {
                Display.BlockDisplay d = FxDisplays.block(u.dim, g.at, k % 2 == 0 ? Chunky.gold() : Chunky.goldRim(), ringPart(g, k, 0), (int) K.num("travel") + 30, FxDisplays.light(15, 15));
                if (d != null) g.parts.add(d);
            }
            // 굴러오는 길
            double L = K.num("from") - K.num("to");
            Chunky.put(u.dim, ahead(feetOf(u), g.dir, K.num("to") + L / 2), Chunky.goldRim(), new Vec3(0, 0.04, 0), L, 0.05, 0.9, Chunky.yaw(g.dir), (int) K.num("travel"), 15);
            r.rings.add(g);
        }
        r.wave++;
        play(u.dim, "block.bell.use", u.center, 1.2, 2);
    }

    /** 고리 한 토막의 변환 (고리 면 = 굴러가는 쪽과 위) */
    static com.mojang.math.Transformation ringPart(Ring g, int k, double spin) {
        double t = TAU * k / 8 - spin;
        Quaternionf q = Chunky.yaw(g.dir).rotateZ((float) t);
        Vec3 off = new Vec3(g.dir.x * Math.cos(t) * RING_R, RING_R + 0.4 + Math.sin(t) * RING_R, g.dir.z * Math.cos(t) * RING_R);
        return Chunky.box(off, 0.9, 2.1, 1.1, q);
    }

    static void ringsTick(Bosses.Unit u, long now) {
        S a = of(u);
        Rings r = a.rings;
        if (r == null) return;
        Obj K = coop(u, "rings");
        if (r.nextWave > 0 && now >= r.nextWave) {
            r.nextWave = 0;
            ringWave(u, r, K);
        }
        follow(u, r.tags, 2.9);
        r.hot.entrySet().removeIf(e -> {
            if (now < e.getValue()) return false;
            FxDisplays.remove(r.tags.remove(e.getKey()));
            return true;
        });
        double step = (K.num("from") - K.num("to")) / K.num("travel");
        Vec3 f = feetOf(u);
        for (Ring g : r.rings) {
            if (g.done) continue;
            g.r -= step;
            g.at = ahead(f, g.dir, g.r);
            if (now % 2 == 0) {
                double spin = (K.num("from") - g.r) / RING_R;
                for (int k = 0; k < g.parts.size(); k++) {
                    FxDisplays.glide(g.parts.get(k), g.at, 2);
                    FxDisplays.move(g.parts.get(k), ringPart(g, k, -spin), 2);
                }
            }
            List<ServerPlayer> cool = new ArrayList<>();
            for (ServerPlayer p : targets(u)) {
                if (hdist(p.position(), g.at) > K.num("catch")) continue;
                if (r.hot.containsKey(p.getUUID())) {
                    if (g.burned.add(p.getUUID())) bossHit(u, p, K.num("burn"), Opt.of("noSource", true, "knock", knock(0, 0, 0.5)));
                    continue;
                }
                cool.add(p);
            }
            if (Bosses.filmDemo && g.r < 17 && cool.isEmpty()) {
                ringGone(u, g, true);
                continue;
            }
            if (!cool.isEmpty()) {
                for (ServerPlayer p : cool) {
                    r.hot.put(p.getUUID(), now + (long) K.num("hot"));
                    Display.TextDisplay t = label(u.dim, p.position().add(0, 3, 0), "§6§l♨", 5, (int) K.num("hot") + 10);
                    if (t != null) FxDisplays.remove(r.tags.put(p.getUUID(), t));
                    // 둘이 함께 받으면 둘 다 크게 데임
                    if (cool.size() > 1) bossHit(u, p, K.num("burn") * 0.5, Opt.of("noSource", true));
                }
                ringGone(u, g, true);
                a.caught++;
                continue;
            }
            if (g.r <= K.num("to")) {
                ringGone(u, g, false);
                r.slipped++;
                a.slipped++;
                heal(u, K.num("heal"));
                for (ServerPlayer p : targets(u)) bossHit(u, p, K.num("slip"), Opt.of("noSource", true));
                Chunky.wave(u.dim, up(f, 0.2), 4, 18, 9, true);
            }
        }
        boolean moving = r.nextWave > 0;
        for (Ring g : r.rings) moving |= !g.done;
        if (moving) return;
        if (r.wave < (int) K.num("waves")) {
            r.rings.clear();
            r.nextWave = now + (long) K.num("gap");
            return;
        }
        boolean clean = r.slipped == 0;
        clearRings(u);
        if (clean) {
            a.won++;
            BossBaldr.stagger(u, (int) K.num("stagger"), K.num("bonus"));
        } else a.lost++;
    }

    static void ringGone(Bosses.Unit u, Ring g, boolean caught) {
        g.done = true;
        for (Display.BlockDisplay d : g.parts) FxDisplays.remove(d);
        g.parts.clear();
        if (caught) {
            Chunky.debris(u.dim, up(g.at, 1.5), 9, 5, Chunky.gold(), Chunky.goldRim());
            play(u.dim, "block.bell.use", g.at, 1.7, 2);
            play(u.dim, "item.shield.block", g.at, 0.7, 1.6);
        } else play(u.dim, "block.beacon.power_select", feetOf(u), 0.6, 2);
    }

    static void clearRings(Bosses.Unit u) {
        S a = of(u);
        if (a.rings == null) return;
        for (Ring g : a.rings.rings) for (Display.BlockDisplay d : g.parts) FxDisplays.remove(d);
        drop(a.rings.tags);
        a.rings = null;
    }

    // ------------------------------------------------------------ 돌림

    public static boolean coopActive(Bosses.Unit u) {
        S a = of(u);
        return a != null && (a.oath != null || a.mirror != null || a.noon != null || a.ship != null || a.hodr != null || a.rings != null);
    }

    /** 보스가 기믹에만 매달림 (다른 패턴 없음) */
    static boolean holds(Bosses.Unit u) {
        S a = of(u);
        return a.noon != null || a.oath != null;
    }

    /** 이 기믹 동안 함께 나와도 되는 패턴 */
    static boolean allows(Bosses.Unit u, String id) {
        S a = of(u);
        if (a.mirror != null) return id.equals("slam") || id.equals("sweep") || id.equals("rays");
        if (a.ship != null) return id.equals("slam") || id.equals("sweep");
        if (a.hodr != null) return id.equals("slam") || id.equals("sweep") || id.equals("gaze");
        if (a.rings != null) return id.equals("slam") || id.equals("sweep");
        return true;
    }

    public static boolean startCoop(Bosses.Unit u, String id, long now) {
        return switch (id) {
            case "oath" -> oath(u, now);
            case "mirror" -> mirror(u, now);
            case "noon" -> noon(u, now);
            case "ship" -> ship(u, now);
            case "hodr" -> hodr(u, now);
            case "rings" -> rings(u, now);
            default -> false;
        };
    }

    public static boolean coopPick(Bosses.Unit u, long now) {
        M m = mem(u);
        S a = m.acts;
        if (coopActive(u) || now < a.coopNext || u.cast != null) return false;
        int ph = m.phase;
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
            if (startCoop(u, id, now)) {
                a.last = id;
                a.coopWas = true;
                m.nextAttack = Math.max(m.nextAttack, now + 50);
                return true;
            }
        }
        a.coopNext = now + 40;
        return false;
    }

    static void coopClock(Bosses.Unit u, long now) {
        M m = mem(u);
        S a = m.acts;
        boolean act = coopActive(u);
        if (a.coopWas && !act) {
            Obj rot = coop(u, "rotate");
            if (rot != null) a.coopNext = now + (long) BossBaldr.per(rot, "gap", m.phase);
        }
        a.coopWas = act;
    }

    public static void start(Bosses.Unit u, M m, long now) {
        Obj rot = coop(u, "rotate");
        m.acts.coopNext = rot == null ? NEVER : now + BossBaldr.ARRIVE + (long) rot.num("first");
    }

    public static void tick(Bosses.Unit u, long now) {
        if (of(u) == null) return;
        oathTick(u, now);
        mirrorTick(u, now);
        noonTick(u, now);
        shipTick(u, now);
        hodrTick(u, now);
        ringsTick(u, now);
        coopClock(u, now);
    }

    public static void clear(Bosses.Unit u) {
        S a = of(u);
        if (a == null) return;
        boolean was = a.oath != null;
        clearOath(u);
        if (was) u.immune = false;
        clearMirror(u);
        clearNoon(u);
        clearShip(u, true);
        clearHodr(u, false);
        clearRings(u);
    }

    /** 영상: 찍는 사람이 하나뿐이라 동료 몫을 저절로 */
    static void demo(Bosses.Unit u, String id) {
        M m = mem(u);
        if (id.equals("oath")) {
            for (int t = 50; t < 300; t += 5) {
                int tt = t;
                Tasks.later(t, () -> {
                    if (!live(u, m) || m.acts.oath == null) return;
                    List<Post> ps = m.acts.oath.posts;
                    Post q = ps.get((tt / 5) % ps.size());
                    if (q.openUntil == 0) strike(u, q);
                });
            }
        }
        if (id.equals("noon")) {
            int time = (int) coop(u, "noon").num("time");
            Tasks.later(time - 50, () -> {
                if (!live(u, m) || m.acts.noon == null) return;
                Shade s = m.acts.noon.shades.get(0);
                for (ServerPlayer p : targets(u)) BossKit.teleport(p, up(s.mid, 0.1), feetOf(u));
            });
        }
    }
}
