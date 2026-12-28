package mmorpg.fabric.rune;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mmorpg.core.Obj;
import mmorpg.core.RuneBreak;
import mmorpg.core.Runes;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.job.AwakenArt;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-28 돌파 다양화 (사용자 "지금 룬 돌파 한 애들이 너무 똑같은 패턴으로 쎄지고 있다고 생각하는데 이걸 다양하게 쎄지게 하고 싶음" — 카드: 룬마다 고유 돌파 ·
 * 영웅 · 초월 · 한정 · 6돌은 모양이 바뀌는 각성): 영웅 · 초월 · 한정 룬의 3돌 특성 · 6돌 각성 모듈 (규칙 코어 RuneBreak.Mod — rune_break.json awaken).
 * <ul>
 * <li>본 피해는 돌파 단계의 정의 (RuneBreak.def — 모듈 몫만큼 덜어냄), 모듈은 그 몫을 따로 넣음 → 한 적의 총 피해 = RuneBreak.total (예전 그대로)</li>
 * <li>맞을 때 (hit): 화상 · 출혈 · 서리 (dot — 쌓아 n 번에 나눠) · 낙인 · 잔상 · 벼락 (brand · after · bolt — 모아 뒤에 한 번), 유틸 (기절 · 둔화 · 묶음 · 띄움 ·
 * 끌어당김 · 흡혈 · 연쇄 · 얼음 조각 — 돌파 보상, 피해 값에 셈하지 않음)</li>
 * <li>쓸 때 (cast) · 처음 맞힌 뒤 (first) · 룬이 끝날 때 (end): 보호막 · 빨라짐 · 정화 · 재생 · 회복 · 묶음 (유틸), 각성 (쏟아짐 rain · 고리 nova · 소용돌이 vortex ·
 * 거대한 물체 giant · X 베기 cross · 갈래 line · 도는 무기 orbit · 기둥 pillars · 장판 field · 하늘의 일격 sky · 분신 clone · 검기 wave)</li>
 * <li>모듈의 피해는 몹 무적 시간 없이 (Kit.iframeFree — 본 타격 차례를 바꾸지 않음), 그 룬의 계열 · 원소 · 1인칭 나눔으로 (RuneCast 와 같게)</li>
 * </ul>
 */
public final class RuneAwaken {
    private RuneAwaken() {}

    /** 모듈 피해 중 (특성 · 시전 기록을 다시 부르지 않게) */
    private static int depth;
    /** 시험: 모듈이 넣은 피해 수 · 마지막 모듈 */
    public static int moduleHits;
    public static String lastModule;

    /** 시전 하나 (사람 · 룬 효과마다 마지막 것) */
    static final class Cast {
        final ServerPlayer sp;
        final Runes.Rune base;
        final int lv;
        final double P;
        final String theme;
        final double[] glow;
        final double[] core;
        final String life;
        final long start;
        final Vec3 aim;
        final Vec3 face;
        final List<RuneBreak.Mod> firstMods = new ArrayList<>();
        final Set<String> once = new HashSet<>();
        final Map<String, Pool> pools = new HashMap<>();
        LivingEntity first;
        LivingEntity last;
        Vec3 lastPos;
        /** 쓸 때 · 끝날 때 모듈을 잡았는지 (한 시전에 한 번) */
        boolean scheduled;

        Cast(ServerPlayer sp, Runes.Rune base, int lv, double P, String theme) {
            this.sp = sp;
            this.base = base;
            this.lv = lv;
            this.P = P;
            this.theme = theme;
            this.glow = AwakenArt.glow(theme);
            this.core = AwakenArt.core(theme);
            this.life = RuneKit.lifeToken(sp);
            this.start = Tasks.now();
            this.aim = RuneKit.groundAim(sp, base.def().numOr("range", 20));
            this.face = V.flat(sp.getViewVector(1F));
        }
    }

    /** 맞을 때 모아 두는 피해 (dot · brand · after · bolt — 적 하나마다) */
    static final class Pool {
        final LivingEntity e;
        double mult;
        int left;
        boolean running;
        double P;

        Pool(LivingEntity e) {
            this.e = e;
        }
    }

    /** "사람|fn" → 마지막 시전 */
    private static final Map<String, Cast> CASTS = new HashMap<>();
    /** Tasks.rune 꼬리표 ("계열:등급") → 룬 */
    private static final Map<String, Runes.Rune> BY_TAG = new HashMap<>();

    /** RuneSystem.init (Breakthrough.init) */
    static void init() {
        RuneSystem.onForget(id -> {
            String p = id + "|";
            CASTS.keySet().removeIf(k -> k.startsWith(p));
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> CASTS.clear());
    }

    private static String key(ServerPlayer sp, String fn) {
        return sp.getUUID() + "|" + fn;
    }

    // ------------------------------------------------------------ 이음 (RuneCast · RuneKit)

    /**
     * 룬 효과를 부르기 바로 앞 (RuneCast — 쓰는 동안 바로 맞는 타격도 특성 · 처음 맞힌 뒤의 각성을 받게): 이 사람 · 이 룬 효과의 시전을 새로 엶
     * (leveled = 단계가 들어간 룬, P = 그 룬의 위력)
     */
    static void begin(ServerPlayer sp, Runes.Rune leveled, int level, double P) {
        if (sp == null || leveled == null || sp.isRemoved()) return;
        Runes.Rune base = baseOf(leveled);
        RuneBreak.Awaken aw = RuneBreak.awakenOf(base);
        if (aw == null) return;
        String k = key(sp, base.def().str("fn"));
        int lv = RuneBreak.clamp(level);
        List<RuneBreak.Mod> mods = RuneBreak.mods(base, lv);
        if (mods.isEmpty()) {
            CASTS.remove(k);
            return;
        }
        Cast c = new Cast(sp, base, lv, P, aw.theme());
        for (RuneBreak.Mod m : mods) if ("first".equals(m.at())) c.firstMods.add(m);
        CASTS.put(k, c);
    }

    private static Runes.Rune baseOf(Runes.Rune leveled) {
        Runes.Rune base = Runes.parseRune(leveled.id());
        return base != null ? base : leveled;
    }

    /** 룬이 나간 뒤 (Breakthrough.onCast — 쓸 때 · 끝날 때 모듈을 잡음) */
    static void onCast(ServerPlayer sp, Runes.Rune leveled, int level, double P) {
        if (sp == null || leveled == null || sp.isRemoved()) return;
        Runes.Rune base = baseOf(leveled);
        if (!RuneBreak.awakened(base)) return;
        int lv = RuneBreak.clamp(level);
        Cast c = CASTS.get(key(sp, base.def().str("fn")));
        if (c == null || c.lv != lv || c.scheduled || Tasks.now() - c.start > 40) {
            begin(sp, leveled, lv, P);
            c = CASTS.get(key(sp, base.def().str("fn")));
        }
        if (c == null || c.scheduled) return;
        c.scheduled = true;
        final Cast cc = c;
        for (RuneBreak.Mod m : RuneBreak.mods(base, lv)) {
            switch (m.at()) {
                case "hit", "first" -> {}
                case "cast" -> later(cc, m.delay(), () -> run(cc, m, center(cc, m, sp.position())));
                default -> later(cc, endTick(cc, m) + m.delay(), () -> run(cc, m, center(cc, m, focus(cc))));
            }
        }
        if (lv >= RuneBreak.max() && !RuneBreak.tiered(base)) heroAwakenCue(cc);
    }

    /** 룬 피해가 들어간 뒤 (RuneKit.runeHit — mult = 그 타격의 배율, dealt = 깎인 체력) */
    static void onHit(ServerPlayer sp, LivingEntity target, double P, double mult, double dealt) {
        if (depth > 0 || sp == null || target == null) return;
        String tag = Tasks.rune();
        if (tag == null) tag = Tasks.tag(); // 평타 강화 룬 (피의 칼날 · 검신 강림 — RuneStrike 는 꼬리표만 둠)
        if (tag == null) return;
        Runes.Rune base = BY_TAG.computeIfAbsent(tag, t -> {
            int i = t.indexOf(':');
            return i < 0 ? null : Runes.parseRune(Runes.runeId(t.substring(0, i), t.substring(i + 1)));
        });
        if (base == null || !RuneBreak.awakened(base)) return;
        Cast c = CASTS.get(key(sp, base.def().str("fn")));
        if (c == null || Tasks.now() - c.start > 1200) return;
        c.last = target;
        c.lastPos = target.position();
        if (c.first == null) {
            c.first = target;
            for (RuneBreak.Mod m : c.firstMods) later(c, m.delay(), () -> run(c, m, center(c, m, firstAt(c))));
        }
        for (RuneBreak.Mod m : RuneBreak.mods(c.base, c.lv)) {
            if (!m.onHit()) continue;
            try {
                hitMod(c, m, target, P, mult, dealt);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[mmorpg] rune awaken hit {}", m.type(), e);
            }
        }
    }

    /** 시험: 이 사람의 마지막 시전 단계 (없으면 -1) */
    public static int castLevel(ServerPlayer sp, String fn) {
        Cast c = CASTS.get(key(sp, fn));
        return c == null ? -1 : c.lv;
    }

    // ------------------------------------------------------------ 도구

    /** ticks 틱 뒤 (그 사이 죽거나 다른 삶이면 없음) */
    private static void later(Cast c, int ticks, Runnable fn) {
        Runnable r = () -> {
            if (c.sp.isRemoved() || !RuneKit.sameLife(c.sp, c.life)) return;
            try {
                fn.run();
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[mmorpg] rune awaken", e);
            }
        };
        if (ticks <= 0) r.run();
        else RuneKit.later(ticks, r);
    }

    /** 룬이 끝나는 틱 (after → 룬 표 t (마지막 피해) → ticks · delay) */
    private static int endTick(Cast c, RuneBreak.Mod m) {
        double after = m.o().numOr("after", -1);
        if (after >= 0) return (int) after;
        Obj sp = Runes.spreadEntry(c.base);
        Object t = sp == null ? null : sp.get("t");
        if (t instanceof Number n && n.doubleValue() > 0) return n.intValue();
        Obj d = c.base.def();
        double ticks = d.numOr("ticks", 0);
        if (ticks > 0) return (int) ticks;
        return (int) Math.max(10, d.numOr("delay", 20));
    }

    /** 모듈의 가운데: on = self (쓴 사람) · aim (쓸 때 겨눈 곳) · 없으면 fallback */
    private static Vec3 center(Cast c, RuneBreak.Mod m, Vec3 fallback) {
        String on = m.o().strOr("on", "");
        if ("self".equals(on)) return c.sp.position();
        if ("aim".equals(on)) return c.aim;
        return fallback;
    }

    /** 끝날 때의 가운데: 마지막으로 맞은 적 (살아 있으면) → 그 자리 → 겨눈 곳 */
    private static Vec3 focus(Cast c) {
        if (alive(c, c.last)) return c.last.position();
        if (c.lastPos != null) return c.lastPos;
        return c.aim;
    }

    private static Vec3 firstAt(Cast c) {
        return alive(c, c.first) ? c.first.position() : c.lastPos != null ? c.lastPos : c.aim;
    }

    private static boolean alive(Cast c, LivingEntity e) {
        return e != null && e.isAlive() && !e.isRemoved() && e.level() == c.sp.level();
    }

    /** 땅 위의 점 */
    static Vec3 ground(ServerLevel level, Vec3 p) {
        return new Vec3(p.x, RuneKit.groundAt(level, p, p.y), p.z);
    }

    private static Vec3 body(LivingEntity e) {
        return new Vec3(e.getX(), e.getY() + e.getBbHeight() * 0.55, e.getZ());
    }

    /** 그 룬으로 (계열 · 원소 · 1인칭 나눔) — 모듈 피해 */
    private static void inRune(Cast c, Runnable fn) {
        depth++;
        int own = RuneKit.enter(c.sp);
        String tg = Tasks.tag(RuneCast.lookFamily(c.base) + ":" + c.base.grade());
        String rn = Tasks.rune(c.base.family() + ":" + c.base.grade());
        Object elem = mmorpg.fabric.job.ElementSystem.enter(Runes.element(c.base), RuneCast.power(c.sp, c.base.family()), false);
        try {
            fn.run();
        } finally {
            mmorpg.fabric.job.ElementSystem.leave(elem);
            Tasks.rune(rn);
            Tasks.tag(tg);
            RuneKit.leave(own);
            depth--;
        }
    }

    /** 모듈 피해 한 번 (위력 P × mult — 몹 무적 시간 없이) */
    private static double hit(Cast c, LivingEntity e, double P, double mult) {
        if (!(mult > 0) || !alive(c, e) || !Kit.canHit(c.sp, e)) return 0;
        double[] out = {0};
        inRune(c, () -> out[0] = Kit.iframeFree(c.sp, e, () -> RuneKit.runeHit(c.sp, e, P, mult, c.base.stat())));
        if (out[0] > 0) moduleHits++;
        return out[0];
    }

    private static double hit(Cast c, LivingEntity e, double mult) {
        return hit(c, e, c.P, mult);
    }

    /** 둘레 적 (가운데 · 반지름) */
    private static List<LivingEntity> foes(Cast c, Vec3 at, double r) {
        return Kit.around(c.sp, at, r);
    }

    /** 한 번만 (시전마다 · 적마다) */
    private static boolean once(Cast c, String what, LivingEntity e) {
        return c.once.add(what + "|" + e.getId());
    }

    private static void sound(ServerLevel level, String id, Vec3 at, double pitch, double vol) {
        SkillFx.play(level, id, at, pitch, vol);
    }

    // ------------------------------------------------------------ 맞을 때 (3돌 특성 — 비례 피해 · 유틸)

    private static void hitMod(Cast c, RuneBreak.Mod m, LivingEntity e, double P, double mult, double dealt) {
        Obj o = m.o();
        ServerLevel level = c.sp.level();
        switch (m.type()) {
            case "dot", "brand", "after", "bolt" -> {
                double add = RuneBreak.modMult(c.base, c.lv, m, mult);
                if (add > 0) pool(c, m, e, P, add);
            }
            case "stun" -> {
                if (once(c, "stun", e)) RuneKit.stun(e, (int) o.numOr("ticks", 10), c.glow, true);
            }
            case "slow" -> {
                if (once(c, "slow", e)) {
                    RuneKit.effect(e, "slowness", (int) o.numOr("ticks", 40), (int) o.numOr("amp", 1));
                    AwakenArt.shards(level, c.theme, body(e), 4, 0.8, 0.28, 12);
                }
            }
            case "root" -> {
                if (once(c, "root", e)) {
                    PairKit.root(e, (int) o.numOr("ticks", 30));
                    AwakenArt.crack(level, c.theme, ground(level, e.position()), 2.2);
                }
            }
            case "lift" -> {
                if (once(c, "lift", e) && !PairKit.boss(e)) {
                    Kit.knockback(e, 0, 0, o.numOr("power", 0.5));
                    AwakenArt.shock(level, c.theme, ground(level, e.position()), 2.4);
                }
            }
            case "pull" -> {
                if (once(c, "pull", e) && !PairKit.boss(e)) {
                    Vec3 d = V.sub(c.aim, e.position());
                    double len = V.len(V.flat(d)) > 1e-3 ? Math.hypot(d.x, d.z) : 0;
                    if (len > 1.2) {
                        double k = Math.min(1.2, o.numOr("power", 0.5) * Math.min(1, len / 4));
                        Kit.knockback(e, d.x / len * k, d.z / len * k, 0.12);
                        RuneKit.zap(level, body(e), V.up(c.aim, 0.8), c.glow, c.core);
                    }
                }
            }
            case "leech" -> {
                double heal = dealt * o.numOr("pct", 0.03);
                if (heal > 0) mmorpg.fabric.job.JobLeech.heal(c.sp, heal, mmorpg.fabric.job.JobLeech.cap(), "rune_awaken", true);
            }
            case "chain" -> chain(c, m, e, P, mult);
            case "shatter" -> {
                if (once(c, "shatter", e)) {
                    double r = o.numOr("radius", 3);
                    AwakenArt.shards(level, c.theme, body(e), 7, r, 0.35, 14);
                    for (LivingEntity x : foes(c, e.position(), r)) if (x != e) hit(c, x, P, mult * o.numOr("pct", 0.3));
                }
            }
            default -> {}
        }
    }

    /** 연쇄: 맞은 적에서 둘레 range 칸의 다른 적 count 에게 (본 타격 × pct — 같은 적에게 시전마다 세 번까지) */
    private static void chain(Cast c, RuneBreak.Mod m, LivingEntity from, double P, double mult) {
        Obj o = m.o();
        ServerLevel level = c.sp.level();
        int n = (int) o.numOr("count", 1);
        double range = o.numOr("range", 5);
        List<LivingEntity> near = RuneKit.nearestTo(foes(c, from.position(), range), from.position());
        int done = 0;
        for (LivingEntity x : near) {
            if (x == from || done >= n) continue;
            String k = "chain|" + x.getId();
            int seen = 0;
            while (c.once.contains(k + "#" + seen)) seen++;
            if (seen >= 3) continue;
            c.once.add(k + "#" + seen);
            done++;
            RuneKit.zap(level, body(from), body(x), c.glow, c.core);
            AwakenArt.boomSmall(level, c.theme, body(x), 0.7);
            hit(c, x, P, mult * o.numOr("pct", 0.35));
        }
    }

    /** 모아 두는 피해: dot = n 번에 나눠 every 틱마다 · brand · after · bolt = wait 틱 뒤 한 번 (그 사이 맞은 몫까지) */
    private static void pool(Cast c, RuneBreak.Mod m, LivingEntity e, double P, double add) {
        String k = m.type() + "|" + e.getId();
        Pool p = c.pools.computeIfAbsent(k, x -> new Pool(e));
        p.mult += add;
        p.P = P;
        Obj o = m.o();
        ServerLevel level = c.sp.level();
        if ("dot".equals(m.type())) {
            p.left = Math.max(1, (int) o.numOr("n", 3));
            if (p.running) return;
            p.running = true;
            dotMark(c, m, e);
            dotTick(c, m, p, Math.max(1, (int) o.numOr("every", 20)));
            return;
        }
        if (p.running) return;
        p.running = true;
        int wait = (int) o.numOr("wait", "after".equals(m.type()) ? 8 : 24);
        if ("brand".equals(m.type())) brandMark(c, m, e, wait);
        later(c, wait, () -> {
            double amount = p.mult;
            p.mult = 0;
            p.running = false;
            if (!alive(c, e)) return;
            popVisual(c, m, e);
            hit(c, e, p.P, amount);
        });
    }

    private static void dotTick(Cast c, RuneBreak.Mod m, Pool p, int every) {
        later(c, every, () -> {
            if (!alive(c, p.e) || p.left <= 0) {
                p.running = false;
                p.mult = 0;
                return;
            }
            double part = p.mult / p.left;
            p.mult -= part;
            p.left--;
            dotVisual(c, m, p.e);
            hit(c, p.e, p.P, part);
            if (p.left > 0) dotTick(c, m, p, every);
            else p.running = false;
        });
    }

    /** 지속 피해가 붙을 때 (화상 = 불붙음 · 서리 = 둔화) */
    private static void dotMark(Cast c, RuneBreak.Mod m, LivingEntity e) {
        String look = m.o().strOr("look", "burn");
        int t = (int) (m.o().numOr("n", 3) * m.o().numOr("every", 20));
        if ("burn".equals(look)) RuneKit.burn(e, t / 20.0);
        if ("frost".equals(look)) RuneKit.effect(e, "slowness", t, 0);
    }

    private static void dotVisual(Cast c, RuneBreak.Mod m, LivingEntity e) {
        ServerLevel level = c.sp.level();
        String look = m.o().strOr("look", "burn");
        Vec3 b = body(e);
        switch (look) {
            case "burn" -> {
                AwakenArt.flame(level, "dragon", ground(level, e.position()), Math.max(1.2, e.getBbHeight() * 1.1));
                AwakenArt.embers(level, "dragon", b, 5, 0.8, 0.28, 12);
            }
            case "bleed" -> {
                AwakenArt.boomSmall(level, "blood", b, 0.55);
                AwakenArt.embers(level, "blood", b, 4, 0.7, 0.26, 12);
            }
            case "frost" -> {
                AwakenArt.sprite(level, "frost", "frost", b, 1.3, false, Kit.rand() * 360, 2, 0, false);
                AwakenArt.shards(level, "frost", b, 4, 0.9, 0.3, 12);
            }
            default -> AwakenArt.boomSmall(level, c.theme, b, 0.5);
        }
    }

    /** 낙인이 새겨짐 (머리 위 빛 고리 · 모이는 빛) */
    private static void brandMark(Cast c, RuneBreak.Mod m, LivingEntity e, int wait) {
        ServerLevel level = c.sp.level();
        Vec3 head = V.up(e.getEyePosition(), 0.7);
        String look = m.o().strOr("look", "ring");
        boolean drawn = switch (look) {
            case "moon" -> AwakenArt.tiled(level, "shadow", "eclipse", head, 1.5, null, 0, Math.max(1, wait / 8)) != null;
            case "stigma" -> AwakenArt.sprite(level, "holy", "stigma", head, 1.3, false, 0, 2, wait, true);
            case "mirror" -> AwakenArt.sprite(level, "illusion", "mirror", head, 1.4, false, 0, 2, wait, true);
            default -> false;
        };
        if (!drawn) AwakenArt.sprite(level, c.theme, "charge", head, 1.2, false, 0, 2, wait, true);
        SkillFx.rune(level, head, Opt.of("size", 0.55, "life", wait / 20.0, "color", c.glow, "alpha", 0.9, "rate", 240.0));
    }

    /** 모은 피해가 터짐 (낙인 · 잔상 · 벼락) */
    private static void popVisual(Cast c, RuneBreak.Mod m, LivingEntity e) {
        ServerLevel level = c.sp.level();
        Vec3 b = body(e);
        switch (m.type()) {
            case "after" -> {
                AwakenArt.xslash(level, c.theme, b, Math.max(2.2, e.getBbHeight() * 1.5), Kit.rand() * 360);
                sound(level, "entity.player.attack.sweep", b, 1.4, 0.6);
            }
            case "bolt" -> {
                RuneKit.zap(level, V.up(b, 9), b, c.glow, c.core);
                AwakenArt.boomSmall(level, c.theme, b, 0.9);
                sound(level, "item.trident.thunder", b, 1.6, 0.5);
            }
            default -> {
                AwakenArt.boomSmall(level, c.theme, b, 1.1);
                AwakenArt.flash(level, c.theme, b, 1.6);
                sound(level, "block.amethyst_block.break", b, 1.2, 0.8);
            }
        }
    }

    // ------------------------------------------------------------ 쓸 때 · 끝날 때 (유틸 · 각성)

    private static void run(Cast c, RuneBreak.Mod m, Vec3 at) {
        lastModule = m.type();
        switch (m.type()) {
            case "guard" -> guard(c, m);
            case "haste" -> haste(c, m);
            case "cleanse" -> cleanse(c, m);
            case "regen" -> regen(c, m);
            case "heal" -> heal(c, m, at);
            case "bind" -> bind(c, m, at);
            case "rain" -> rain(c, m, at);
            case "nova" -> nova(c, m, at);
            case "vortex" -> vortex(c, m, at);
            case "giant" -> giant(c, m, at);
            case "cross" -> cross(c, m, at);
            case "line" -> line(c, m, at);
            case "orbit" -> orbit(c, m);
            case "pillars" -> pillars(c, m, at);
            case "field" -> field(c, m, at);
            case "sky" -> sky(c, m, at);
            case "clone" -> clone(c, m, at);
            case "wave" -> wave(c, m);
            default -> {}
        }
    }

    /** 이 모듈을 받는 사람 (나 + allies 칸 안 아군) */
    private static Set<ServerPlayer> allies(Cast c, RuneBreak.Mod m) {
        Set<ServerPlayer> out = new LinkedHashSet<>();
        out.add(c.sp);
        double r = m.o().numOr("allies", 0);
        if (r > 0) out.addAll(RuneKit.playersAround(c.sp.level(), c.sp.position(), r, c.sp));
        return out;
    }

    private static void guard(Cast c, RuneBreak.Mod m) {
        double pct = m.o().numOr("pct", 0.05);
        int ticks = (int) m.o().numOr("ticks", 100);
        for (ServerPlayer p : allies(c, m)) {
            double amount = RpgHealth.maxOf(p) * pct;
            RpgHealth.addShield(p, amount, ticks, amount);
            RuneKit.shieldEmblem(p, p.level(), V.up(p.position(), 1.2), 1.3, c.glow, Opt.of("life", 0.7, "grow", 0.5, "alpha", 0.9, "core", c.core));
            AwakenArt.ring(p.level(), c.theme, ground(p.level(), p.position()), 1.3, 3, 8);
        }
        sound(c.sp.level(), "block.amethyst_block.resonate", c.sp.position(), 1.2, 0.8);
    }

    private static void haste(Cast c, RuneBreak.Mod m) {
        int ticks = (int) m.o().numOr("ticks", 60);
        int amp = (int) m.o().numOr("amp", 0);
        for (ServerPlayer p : allies(c, m)) {
            RuneKit.effect(p, "speed", ticks, amp);
            AwakenArt.embers(p.level(), c.theme, V.up(p.position(), 0.4), 6, 1.0, 0.28, 12);
        }
        RuneKit.selfCue(c.sp, c.glow, c.core, false);
        sound(c.sp.level(), "mob.breeze.whirl", c.sp.position(), 1.5, 0.6);
    }

    private static void cleanse(Cast c, RuneBreak.Mod m) {
        for (ServerPlayer p : allies(c, m)) {
            RuneKit.cleanse(p);
            AwakenArt.flash(p.level(), c.theme, V.up(p.position(), 1.1), 1.4);
        }
        sound(c.sp.level(), "block.amethyst_block.chime", c.sp.position(), 1.4, 0.8);
    }

    private static void regen(Cast c, RuneBreak.Mod m) {
        int ticks = (int) m.o().numOr("ticks", 100);
        int amp = (int) m.o().numOr("amp", 0);
        for (ServerPlayer p : allies(c, m)) {
            RuneKit.effect(p, "regeneration", ticks, amp);
            AwakenArt.sprite(p.level(), "petal", "bloom", V.up(p.position(), 1.0), 1.4, false, 0, 2, 0, false);
        }
        sound(c.sp.level(), "block.amethyst_block.chime", c.sp.position(), 1.6, 0.6);
    }

    private static void heal(Cast c, RuneBreak.Mod m, Vec3 at) {
        ServerLevel level = c.sp.level();
        Vec3 g = ground(level, at);
        double r = m.o().numOr("allies", 6);
        // 연꽃이 피어남 (가운데) · 꽃잎 고리 → 둘레 아군 회복
        if (!AwakenArt.sprite(level, "petal", m.o().strOr("look", "lotus"), V.up(g, 0.6), 3.2, false, 0, 2, 0, false)) AwakenArt.flash(level, "petal", V.up(g, 1), 3);
        AwakenArt.ring(level, "petal", g, r, 6, 10);
        AwakenArt.embers(level, "petal", V.up(g, 0.8), 18, r * 0.6, 0.35, 20);
        for (ServerPlayer p : RuneKit.playersAround(level, g, r, c.sp)) {
            RpgHealth.healBy(p, RpgHealth.maxOf(p) * m.o().numOr("pct", 0.08));
            AwakenArt.sprite(level, "petal", "heal", V.up(p.position(), 1.2), 1.4, false, 0, 2, 0, false);
        }
        sound(level, "block.amethyst_block.resonate", g, 1.5, 0.9);
    }

    private static void bind(Cast c, RuneBreak.Mod m, Vec3 at) {
        ServerLevel level = c.sp.level();
        Vec3 g = ground(level, at);
        double r = m.o().numOr("radius", 6);
        int ticks = (int) m.o().numOr("ticks", 30);
        AwakenArt.ring(level, c.theme, g, r, 5, ticks);
        for (LivingEntity e : foes(c, g, r)) {
            PairKit.root(e, ticks);
            if (!AwakenArt.sprite(level, c.theme, "chain", body(e), 2.0, false, Kit.rand() * 360, 2, 0, false)) AwakenArt.crack(level, c.theme, ground(level,
                    e.position()), 2.0);
        }
        sound(level, "block.chain.place", g, 0.7, 1.0);
    }

    // ------------------------------------------------------------ 각성: 쏟아짐 (rain)

    /** 하늘에서 count 개가 every 틱마다 쏟아짐 — 둘레 적에게 차례로 (없으면 아무 데나), 떨어진 자리 splash 칸 */
    private static void rain(Cast c, RuneBreak.Mod m, Vec3 at) {
        Obj o = m.o();
        ServerLevel level = c.sp.level();
        int n = Math.max(1, (int) o.numOr("count", 5));
        double R = o.numOr("radius", 4);
        int every = Math.max(1, (int) o.numOr("every", 3));
        double splash = o.numOr("splash", 2.4);
        String look = o.strOr("look", "sword");
        // 길이: 창은 가늘어 길게 (2026-12-28 영상: 3.4칸 빛의 창이 멀리서 막대처럼 보였음)
        double len = o.numOr("size", "comet".equals(look) ? 3.0 : "spear".equals(look) ? 5.0 : 3.4);
        double per = RuneBreak.modMult(c.base, c.lv, m, 0);
        Vec3 g0 = ground(level, at);
        AwakenArt.ring(level, c.theme, g0, R, 6, n * every + 10);
        RuneKit.domainSigil(level, V.up(g0, 10), R * 0.75, sigilStyle(c.theme), c.glow, c.core, Opt.of("life", (n * every + 14) / 20.0, "spinRate", 70.0,
                "alpha", 0.75, "grow", 0.25));
        sound(level, "beacon.activate", g0, 1.6, 0.7);
        for (int i = 0; i < n; i++) {
            final int k = i;
            later(c, i * every, () -> {
                Vec3 g = ground(level, pickPoint(c, at, R, k));
                int fall = drop(c, look, g, len, k);
                later(c, fall, () -> {
                    rainImpact(c, look, g, splash);
                    for (LivingEntity e : foes(c, g, splash)) hit(c, e, per);
                });
            });
        }
    }

    /** 쏟아질 자리: 둘레 적에게 차례로 (k 번째), 없으면 원 안 아무 데나 */
    private static Vec3 pickPoint(Cast c, Vec3 at, double R, int k) {
        List<LivingEntity> fs = foes(c, at, R + 1);
        if (!fs.isEmpty()) return fs.get(k % fs.size()).position();
        double a = Kit.rand() * Math.PI * 2;
        double d = Math.sqrt(Kit.rand()) * R;
        return new Vec3(at.x + Math.cos(a) * d, at.y, at.z + Math.sin(a) * d);
    }

    /** 떨어지는 물체 하나 (g 에 꽂힘): 틱 수 */
    private static int drop(Cast c, String look, Vec3 g, double len, int k) {
        ServerLevel level = c.sp.level();
        Vec3 side = V.rightOf(c.face);
        switch (look) {
            case "comet" -> {
                // 작은 운석: 비스듬히 떨어지는 3D 바위 + 메테오와 같은 불꼬리 (가는 쪽을 보는 그림 — 2026-12-28 영상: 카메라를 보는 꼬리 그림은 가로로 누워 보였음)
                int fall = 8;
                Vec3 from = V.up(V.add(g, V.turnY(c.face, k * 47.0), -6), 14);
                Vec3 d = V.unit(V.sub(g, from));
                double dist = V.len(V.sub(g, from));
                RuneInt.meteorRock(level, from, V.up(g, 0.5), d, fall, 2.1);
                RuneBoost.aura(level, "meteor", V.add(from, d, -0.6), Opt.of("dir", d, "speed", (dist - 0.6) / (fall / 20.0), "size", 1.6, "life", fall / 20.0,
                        "frames", 4.0, "fps", 12.0, "loop", true), RuneKit.FIRE[0], 1.35, 0.5);
                for (int t = 0; t < fall; t += 2) {
                    final int tt = t;
                    RuneKit.later(t, () -> AwakenArt.embers(level, "dragon", V.add(from, d, dist * tt / fall), 3, 0.5, 0.3, 10));
                }
                return fall;
            }
            case "maul" -> {
                fallBlade(c, "maul", g, len + 0.8, side, 7);
                return 7;
            }
            default -> {
                fallBlade(c, look, g, len, side, 5);
                return 5;
            }
        }
    }

    /** 긴 물체 (검 · 창 · 얼음 창 · 화살 · 망치 · 도끼) 가 끝을 아래로 하늘에서 내리꽂힘 — g 에 끝이 박힘, len = 길이 (칸) */
    private static RuneSwords.Blade fallBlade(Cast c, String look, Vec3 g, double len, Vec3 face, int ticks) {
        ServerLevel level = c.sp.level();
        Vec3 top = V.up(g, len + 10);
        Vfx.Fx fx = RuneProps.fx(level, top, ticks + 26);
        RuneSwords.Blade b = blade(fx, look, top, V.DOWN, face, len, c.glow, c.core);
        double reach = b.reach() / Math.max(1e-6, b.k) * 1.0;
        // 날 (검 · 창 · 화살) 은 땅에 박히고 (끝 30%), 머리 (망치 · 도끼) 는 땅에 닿음 (2026-12-28 영상: 망치 머리가 땅속에 묻혀 자루만 보였음)
        boolean blunt = "maul".equals(look) || "hammer".equals(look) || "axe".equals(look);
        Vec3 end = V.up(g, reach * (blunt ? 0.97 : 0.7));
        fx.on(1, () -> {
            b.grow(1, 2);
            b.pose(end, V.DOWN, face, ticks - 1);
        });
        fx.on(ticks + 12, () -> {
            b.grow(0.15, 6);
            b.prop.move(V.up(g, -0.6), 6);
        });
        fx.on(ticks + 19, b::remove);
        return b;
    }

    /** 긴 물체 하나 (look 의 모델) */
    static RuneSwords.Blade blade(Vfx.Fx fx, String look, Vec3 hilt, Vec3 dir, Vec3 face, double len, double[] glow, double[] core) {
        return switch (look) {
            case "spear" -> new RuneSwords.Blade(fx, RuneProps.LIGHT_SPEAR, RuneProps.FROST_SPEAR_GRIP, 31.95 - RuneProps.FROST_SPEAR_GRIP[1], RuneProps.FROST_SPEAR_LEN,
                    hilt, dir, face, len, 0.6, glow, core);
            case "icelance" -> RuneSwords.frostSpear(fx, hilt, dir, face, len, 0.6, glow, core);
            case "arrow" -> RuneSwords.arrow(fx, hilt, dir, face, len, 0.6, glow, core);
            case "maul", "hammer" -> new RuneSwords.Blade(fx, RuneProps.HAMMER, RuneProps.HAMMER_GRIP, 30.5 - RuneProps.HAMMER_GRIP[1], RuneProps.HAMMER_LEN, hilt,
                    dir, face, len, 0.6, glow, core);
            case "axe" -> RuneSwords.phantom(fx, RuneProps.GIANT_AXE, hilt, dir, face, len, 0.6, glow, core);
            case "thunder" -> RuneSwords.spear(fx, hilt, dir, face, len, 0.6, glow, core);
            default -> RuneSwords.phantom(fx, hilt, dir, face, len, 0.6, glow, core);
        };
    }

    private static void rainImpact(Cast c, String look, Vec3 g, double splash) {
        ServerLevel level = c.sp.level();
        if ("comet".equals(look)) {
            AwakenArt.boom(level, "dragon", V.up(g, 0.6), splash * 0.6);
            AwakenArt.crack(level, "dragon", g, splash * 1.6);
            sound(level, "random.explode", g, 1.2, 0.7);
            return;
        }
        AwakenArt.boomSmall(level, c.theme, V.up(g, 0.5), splash * 0.7);
        AwakenArt.shock(level, c.theme, g, splash * 1.9);
        if ("maul".equals(look)) {
            AwakenArt.crack(level, c.theme, g, splash * 1.4);
            sound(level, "mace.heavy_smash_ground", g, 0.9, 0.9);
        } else sound(level, "item.trident.hit", g, 1.0 + Kit.rand() * 0.3, 0.8);
    }

    private static String sigilStyle(String theme) {
        return switch (theme) {
            case "holy", "lance", "gold" -> "holy";
            case "steel", "blood", "shadow", "exec", "rage", "giant" -> "blade";
            case "grove", "petal", "water", "frost", "bear", "gale", "soul" -> "spirit";
            default -> "arcane";
        };
    }

    // ------------------------------------------------------------ 각성: 고리 (nova) · 소용돌이 (vortex)

    /** waves 겹의 고리가 every 틱마다 가운데에서 퍼짐 (겹마다 radius 안 적) — knock · stun 이면 밀쳐냄 · 기절 (투신) */
    private static void nova(Cast c, RuneBreak.Mod m, Vec3 at) {
        Obj o = m.o();
        ServerLevel level = c.sp.level();
        int n = Math.max(1, (int) o.numOr("waves", 1));
        double R = o.numOr("radius", 5);
        int every = Math.max(1, (int) o.numOr("every", 5));
        String look = o.strOr("look", "ring");
        double per = RuneBreak.modMult(c.base, c.lv, m, 0);
        Vec3 g = ground(level, at);
        if ("galaxy".equals(look)) {
            AwakenArt.tiled(level, "arcane", "galaxy", V.up(g, 0.12), R * 1.6, AwakenArt.flat(Kit.rand() * 360), 0, 2);
            RuneKit.vortexAt(level, V.up(g, 0.3), R * 0.7, c.glow, Opt.of("life", (n * every + 6) / 20.0, "alpha", 0.8));
        }
        if ("aura".equals(look)) {
            // 투신 현현: 등 뒤의 거대한 그림자 · 몸의 빛
            RuneKit.shadeClone(c.sp, level, V.add(c.sp.position(), c.face, -1.4), c.face, 0, c.glow, c.core, Opt.of("size", 2.6, "life", 0.9, "alpha", 0.8, "grow",
                    0.2));
            RuneKit.bodyAura(c.sp, c.glow, Opt.of("n", 6, "size", 1.2, "alpha", 0.8, "life", 0.6, "force", true));
        }
        for (int i = 0; i < n; i++) {
            final int w = i;
            later(c, i * every, () -> {
                String th = "element3".equals(look) ? AwakenArt.ELEMENTS3[w % 3] : c.theme;
                Vec3 cc = "aura".equals(look) ? ground(level, c.sp.position()) : g;
                double k = n == 1 ? 1 : 0.65 + 0.35 * w / (n - 1);
                AwakenArt.shock(level, th, cc, R * 2.1 * k);
                AwakenArt.ring(level, th, cc, R * k, 3, 3);
                RuneKit.novaRing(level, cc, 1.0, Math.max(0.5, R * k - 1), AwakenArt.glow(th), AwakenArt.core(th), Opt.of("life", 0.45, "alpha", 0.85));
                if (w == 0) {
                    AwakenArt.flash(level, th, V.up(cc, 1.0), R * 0.7);
                    AwakenArt.boomSmall(level, th, V.up(cc, 0.6), 1.6);
                }
                AwakenArt.embers(level, th, V.up(cc, 0.5), 10, R * k * 0.8, 0.3, 16);
                sound(level, w == 0 ? "random.explode" : "mace.smash_ground", cc, 1.1 + w * 0.15, 0.7);
                for (LivingEntity e : foes(c, cc, R * k)) {
                    if (per > 0) hit(c, e, per);
                    if (o.has("knock") && !PairKit.boss(e)) RuneKit.knock(e, V.sub(e.position(), cc), o.numOr("knock", 1), 0.35);
                    if (o.has("stun") && once(c, "novastun", e)) RuneKit.stun(e, (int) o.numOr("stun", 10), c.glow, true);
                }
            });
        }
    }

    /** 소용돌이가 ticks 틱 동안 radius 안 적을 빨아들인 뒤 터짐 */
    private static void vortex(Cast c, RuneBreak.Mod m, Vec3 at) {
        Obj o = m.o();
        ServerLevel level = c.sp.level();
        double R = o.numOr("radius", 5);
        int T = Math.max(6, (int) o.numOr("ticks", 24));
        String look = o.strOr("look", "vortex");
        double per = RuneBreak.modMult(c.base, c.lv, m, 0);
        Vec3 g = ground(level, at);
        if ("galaxy".equals(look)) {
            AwakenArt.tiled(level, "arcane", "galaxy", V.up(g, 0.15), R * 1.5, AwakenArt.flat(Kit.rand() * 360), 0, 2);
        } else if (!AwakenArt.sprite(level, c.theme, "vortex", V.up(g, 0.2), R * 1.6, false, 0, 2, T, true)) {
            AwakenArt.sprite(level, "water", "vortex", V.up(g, 0.2), R * 1.6, false, 0, 2, T, true);
        }
        RuneKit.vortexAt(level, V.up(g, 0.4), R * 0.8, c.glow, Opt.of("life", T / 20.0, "alpha", 0.85, "fps", 24.0));
        AwakenArt.ring(level, c.theme, g, R, 4, T);
        sound(level, "mob.breeze.whirl", g, 0.6, 1.0);
        for (int t = 2; t < T; t += 2) {
            later(c, t, () -> {
                for (LivingEntity e : foes(c, g, R + 2)) {
                    if (PairKit.boss(e)) continue;
                    Vec3 d = V.sub(g, e.position());
                    double len = Math.hypot(d.x, d.z);
                    if (len < 0.8) continue;
                    double k = Math.min(0.45, 0.12 + len * 0.05);
                    Kit.knockback(e, d.x / len * k, d.z / len * k, 0.04);
                }
            });
        }
        later(c, T, () -> {
            AwakenArt.boom(level, c.theme, V.up(g, 0.7), R * 0.6);
            AwakenArt.flash(level, c.theme, V.up(g, 1.2), R);
            AwakenArt.shock(level, c.theme, g, R * 2.2);
            sound(level, "random.explode", g, 0.9, 0.9);
            for (LivingEntity e : foes(c, g, R)) hit(c, e, per);
        });
    }

    // ------------------------------------------------------------ 각성: 거대한 물체 (giant)

    /** 하늘에서 거대한 것이 떨어져 radius 안 적을 침 (망치 · 검 · 도끼 · 창 · 화살 · 방패 · 매 · 늑대 · 달 · 손바닥 · 십자가) */
    private static void giant(Cast c, RuneBreak.Mod m, Vec3 at) {
        Obj o = m.o();
        ServerLevel level = c.sp.level();
        String look = o.strOr("look", "sword");
        double size = o.numOr("size", 6);
        double R = o.numOr("radius", 4);
        double per = RuneBreak.modMult(c.base, c.lv, m, 0);
        Vec3 g = ground(level, at);
        Vec3 f = V.len(V.flat(V.sub(g, c.sp.position()))) > 0.5 ? V.unit(V.flat(V.sub(g, c.sp.position()))) : c.face;
        int fall = 9;
        if (R > 0) AwakenArt.ring(level, c.theme, g, R, 4, fall + 4);
        sound(level, "beacon.power", g, 0.8, 0.8);
        switch (look) {
            case "falcon" -> {
                Vec3 from = V.up(V.add(g, f, -7), 9);
                if (!AwakenArt.flyer(level, "steel", "falcon", from, V.up(g, 1.4), 2.6, 4.2, fall, 2, false)) fallBlade(c, "arrow", g, size, V.rightOf(f), fall);
            }
            case "wolf" -> {
                // 늑대 무리와 같은 3D 영혼 늑대를 크게 — 달려와 덮쳐 묾 (2026-12-28 영상: 그린 늑대는 주황 불빛이라 초록 영혼 늑대 무리와 어긋났음)
                Vec3 st = ground(level, V.add(V.add(c.sp.position(), V.rightOf(f), 1.6), f, -1.0));
                Vec3 to = V.flat(V.sub(g, st)).lengthSqr() > 1e-4 ? V.unit(V.flat(V.sub(g, st))) : f;
                RuneMob w = RuneMob.spawn(RuneMob.WOLF, level, st, to, fall + 40, Math.max(2.2, size * 0.5), true);
                if (w != null) {
                    Vec3 land = V.add(g, to, -Math.max(1.0, size * 0.3));
                    w.anim("walk");
                    w.moveTo(V.lerp(st, land, 0.55), fall - 3, 0.0, RuneMob.LINEAR, true);
                    AwakenArt.ring(level, c.theme, st, size * 0.4, 3, 8);
                    sound(level, "entity.wolf.growl", st, 1.0, 0.6);
                    later(c, fall - 3, () -> {
                        if (!w.alive()) return;
                        w.moveTo(land, 3, size * 0.25, RuneMob.LINEAR, true);
                        w.anim("pounce");
                        sound(level, "entity.wolf.growl", land, 1.0, 0.8);
                    });
                    later(c, fall + 10, () -> w.leave("howl", 22));
                    later(c, fall + 12, () -> sound(level, "entity.wolf.howl", land, 1.0, 0.8));
                } else if (!AwakenArt.flyer(level, "rage", "wolf", V.up(st, 1.6), V.up(g, size * 0.3), size * 0.7, size * 1.25, fall, 2,
                        V.dot(V.rightOf(c.face), f) < 0)) AwakenArt.boom(level, c.theme, g, R * 0.5);
            }
            case "moon" -> {
                Vfx.Fx fx = AwakenArt.tiled(level, "blood", "moon", V.up(g, 12), size, null, 0, 2);
                if (fx != null) fx.shift(new Vec3(0, -11, 0), fall);
            }
            case "palm" -> {
                // 하늘에서 비스듬히 내리찍는 거대한 손바닥 (손바닥 면이 아래 앞 — 2026-12-28 영상: 아래만 보면 뒤 카메라에 납작한 판으로 보였음)
                Vfx.Fx fx = RuneProps.fx(level, V.up(g, 12), fall + 16);
                double s = size * 1.15 / (26.4 / 16.0);
                Vec3 push = V.unit(V.add(V.DOWN, f, 0.75));
                Quaternionf q = RuneProps.facing(push, V.unit(V.add(f, V.UP, 0.75)));
                Vec3 top = V.add(V.up(g, 12), f, -4);
                Vfx.Group hand = RuneProps.shape(fx, RuneProps.PALM, top, q, s * 0.35, c.glow, c.core);
                fx.on(1, () -> hand.to(V.up(V.add(g, f, -size * 0.18), size * 0.22), null, s, fall - 1));
                fx.on(fall + 7, () -> hand.size(s * 0.1, 7));
                fx.on(fall + 15, hand::remove);
                for (int t = 2; t < fall; t += 2) {
                    final double k = t / (double) fall;
                    RuneKit.later(t, () -> AwakenArt.embers(level, c.theme, V.lerp(top, V.up(g, 1), k), 4, 0.9, 0.32, 10));
                }
            }
            case "cross" -> {
                Vfx.Fx fx = RuneProps.fx(level, V.up(g, 14), fall + 22);
                double s = RuneProps.scaleFor(size, 64);
                Quaternionf q = RuneProps.along(V.UP, V.rightOf(f));
                Vfx.Group cr = RuneProps.shape(fx, "holy_cross", V.up(g, 14), q, s, c.glow, c.core);
                fx.on(1, () -> cr.to(V.up(g, -size * 0.12), null, s, fall - 1));
                fx.on(fall + 14, () -> cr.size(s * 0.05, 7));
                fx.on(fall + 21, cr::remove);
                RuneKit.godRays(c.sp, level, g, R * 0.6, 6, c.glow, c.core, Opt.of("h", 12.0, "life", (fall + 10) / 20.0, "alpha", 0.75, "skipNear", true));
            }
            case "aegis" -> {
                Vfx.Fx fx = RuneProps.fx(level, V.up(g, 10), fall + 22);
                double s = RuneProps.scaleFor(size, RuneProps.TOWER_SHIELD_H);
                Quaternionf q = RuneProps.facing(V.scale(f, -1), V.UP);
                Vfx.Prop p = RuneProps.prop(fx, RuneProps.TOWER_SHIELD, V.up(g, 10), new double[] {8, -1, 8}, q, s * 0.5, c.glow, c.core);
                fx.on(1, () -> p.to(V.up(g, -0.3), null, s, fall - 1));
                fx.on(fall + 14, () -> p.to(V.up(g, -size * 0.6), null, s * 0.4, 7));
                fx.on(fall + 21, p::remove);
            }
            default -> fallBlade(c, look, g, size, V.rightOf(f), fall);
        }
        later(c, fall, () -> {
            String th = switch (look) {
                case "falcon" -> "steel";
                case "wolf" -> "rage";
                case "moon" -> "blood";
                default -> c.theme;
            };
            double big = Math.max(1.5, R);
            AwakenArt.boom(level, th, V.up(g, 0.6), big * 0.6);
            AwakenArt.flash(level, th, V.up(g, 1.4), big * 1.1);
            AwakenArt.shock(level, th, g, big * 2.3);
            AwakenArt.crack(level, th, g, big * 1.7);
            RuneKit.novaRing(level, g, 1.0, Math.max(0.5, big - 1), AwakenArt.glow(th), AwakenArt.core(th), Opt.of("life", 0.5, "alpha", 0.85));
            sound(level, "mace.heavy_smash_ground", g, 0.7, 1.0);
            sound(level, "random.explode", g, 0.8, 0.7);
            if (per > 0) for (LivingEntity e : foes(c, g, R)) hit(c, e, per);
        });
    }

    // ------------------------------------------------------------ 각성: X 베기 (cross) · 분신 (clone) · 검기 (wave)

    /** 거대한 X 베기 count 번 (한 번에 두 줄기 — 줄기마다 radius 안 적) */
    private static void cross(Cast c, RuneBreak.Mod m, Vec3 at) {
        Obj o = m.o();
        ServerLevel level = c.sp.level();
        int n = Math.max(1, (int) o.numOr("count", 1));
        double size = o.numOr("size", 6);
        double R = o.numOr("radius", 3);
        double per = RuneBreak.modMult(c.base, c.lv, m, 0);
        for (int j = 0; j < n; j++) {
            final int jj = j;
            later(c, j * 9, () -> {
                Vec3 cc = V.up(alive(c, c.last) ? c.last.position() : at, 1.2);
                AwakenArt.xslash(level, c.theme, cc, size * 1.3, jj * 45 + Kit.rand() * 12);
                // 엇갈린 두 초승달 (보는 쪽에 선 면 — 한 X 에 두 줄기, 2026-12-28 영상: X 그림만으로는 가늘게 보였음)
                Vec3 view = V.unit(V.flat(V.sub(cc, c.sp.position())).lengthSqr() > 1e-4 ? V.flat(V.sub(cc, c.sp.position())) : c.face);
                Vec3 right = V.rightOf(view);
                double tilt = jj * 45;
                Vec3 a1 = V.unit(V.add(V.scale(V.UP, Math.cos(Math.toRadians(45 + tilt))), right, Math.sin(Math.toRadians(45 + tilt))));
                Vec3 a2 = V.unit(V.add(V.scale(V.UP, Math.cos(Math.toRadians(-45 + tilt))), right, Math.sin(Math.toRadians(-45 + tilt))));
                AwakenArt.slash(level, c.theme, cc, a1, V.cross(view, a1), size * 0.45);
                later(c, 3, () -> AwakenArt.slash(level, c.theme, cc, a2, V.cross(a2, view), size * 0.45));
                AwakenArt.ring(level, c.theme, ground(level, cc), R, 3, 6);
                sound(level, "entity.player.attack.sweep", cc, 0.8 + jj * 0.2, 1.0);
                for (int s = 0; s < 2; s++) {
                    later(c, 2 + s * 3, () -> {
                        if (s0(c)) return;
                        for (LivingEntity e : foes(c, cc, R)) hit(c, e, per);
                    });
                }
                later(c, 6, () -> {
                    AwakenArt.flash(level, c.theme, cc, size * 0.5);
                    AwakenArt.shards(level, c.theme, cc, 8, size * 0.4, 0.35, 14);
                });
            });
        }
    }

    /** 쓴 사람이 없어졌는지 */
    private static boolean s0(Cast c) {
        return c.sp.isRemoved();
    }

    /** 분신 count 이 적의 양옆에서 나타나 X 베기 (분신마다 두 줄기) */
    private static void clone(Cast c, RuneBreak.Mod m, Vec3 at) {
        ServerLevel level = c.sp.level();
        int n = Math.max(1, (int) m.o().numOr("count", 2));
        double per = RuneBreak.modMult(c.base, c.lv, m, 0);
        for (int i = 0; i < n; i++) {
            final int k = i;
            later(c, i * 4, () -> {
                LivingEntity t = alive(c, c.last) ? c.last : alive(c, c.first) ? c.first : null;
                Vec3 tp = t != null ? t.position() : at;
                Vec3 side = V.scale(V.rightOf(c.face), k % 2 == 0 ? 2.2 : -2.2);
                Vec3 feet = ground(level, V.add(V.add(tp, side), c.face, k / 2 * 1.2));
                Vec3 face = V.unit(V.flat(V.sub(tp, feet)));
                RuneKit.shadeClone(c.sp, level, feet, face, 2, c.glow, c.core, Opt.of("size", 1.1, "life", 0.55, "alpha", 0.9, "fade", 0.4));
                AwakenArt.embers(level, c.theme, V.up(feet, 1.0), 6, 0.8, 0.28, 10);
                later(c, 3, () -> {
                    Vec3 b = t != null && alive(c, t) ? body(t) : V.up(tp, 1.0);
                    AwakenArt.xslash(level, c.theme, b, 3.4, k * 60 + 20);
                    sound(level, "entity.player.attack.sweep", b, 1.3, 0.8);
                    for (int s = 0; s < 2; s++) later(c, 1 + s * 3, () -> {
                        if (t != null) hit(c, t, per);
                    });
                });
            });
        }
    }

    /** 앞으로 날아가는 거대한 검기 (length 칸 · 폭 width — 지나는 적마다 한 번) */
    private static void wave(Cast c, RuneBreak.Mod m) {
        Obj o = m.o();
        ServerLevel level = c.sp.level();
        double L = o.numOr("length", 12);
        double W = o.numOr("width", 3);
        double speed = Math.max(6, o.numOr("speed", 28));
        boolean moon = "moon".equals(o.strOr("look", "slash"));
        double per = RuneBreak.modMult(c.base, c.lv, m, 0);
        Vec3 f = V.flat(c.sp.getViewVector(1F));
        if (V.len(f) < 1e-3) f = c.face;
        Vec3 dir = V.unit(f);
        Vec3 from = V.up(c.sp.position(), 1.1);
        AwakenArt.wave(level, c.theme, V.add(from, dir, 1.4), dir, speed, W * 1.1, moon ? 0 : 90, L / speed);
        if (moon) AwakenArt.wave(level, "blood", V.up(V.add(from, dir, 1.0), 0.3), dir, speed, W * 0.8, 180, L / speed);
        sound(level, "entity.player.attack.sweep", from, 0.6, 1.0);
        sound(level, "item.trident.throw", from, 0.8, 0.8);
        for (Kit.LineHit h : RuneKit.lineTargets(c.sp, c.sp.position(), dir, L, W)) {
            LivingEntity e = h.e();
            int t = Math.max(1, (int) Math.round(h.t() / speed * 20));
            later(c, t, () -> {
                if (!alive(c, e)) return;
                AwakenArt.boomSmall(level, c.theme, body(e), 1.0);
                hit(c, e, per);
            });
        }
    }

    // ------------------------------------------------------------ 각성: 갈래 (line) · 기둥 (pillars) · 하늘의 일격 (sky)

    /** dirs 갈래 (1 = 앞 · 4 = 네 방향) 로 length 칸까지 count 번 솟음 (every 틱마다 — 적마다 한 번) */
    private static void line(Cast c, RuneBreak.Mod m, Vec3 at) {
        Obj o = m.o();
        ServerLevel level = c.sp.level();
        int dirs = Math.max(1, (int) o.numOr("dirs", 1));
        double L = o.numOr("length", 8);
        int n = Math.max(1, (int) o.numOr("count", 4));
        int every = Math.max(1, (int) o.numOr("every", 2));
        double w = o.numOr("width", 2.0);
        String look = o.strOr("look", "pillar");
        double per = RuneBreak.modMult(c.base, c.lv, m, 0);
        boolean self = "self".equals(o.strOr("on", "")) || dirs == 1;
        Vec3 origin = self ? c.sp.position() : at;
        Vec3 f0 = self ? V.flat(c.sp.getViewVector(1F)) : V.flat(V.sub(at, c.sp.position()));
        Vec3 f = V.len(f0) > 1e-3 ? V.unit(f0) : c.face;
        Set<Integer> hitOnce = new HashSet<>();
        List<Vec3[]> pts = new ArrayList<>();
        if (dirs > 1) pts.add(new Vec3[] {origin, f});
        for (int d = 0; d < dirs; d++) {
            Vec3 dd = V.turnY(f, d * 360.0 / dirs);
            for (int i = 1; i <= n; i++) pts.add(new Vec3[] {V.add(origin, dd, L * i / n), dd});
        }
        for (Vec3[] pd : pts) {
            Vec3 p = pd[0];
            Vec3 dd = pd[1];
            double dist = Math.hypot(p.x - origin.x, p.z - origin.z);
            int t = (int) Math.round(dist / Math.max(1e-6, L) * n) * every;
            later(c, t, () -> {
                Vec3 g = ground(level, p);
                erupt(c, look, g, dd);
                for (LivingEntity e : foes(c, g, w)) if (hitOnce.add(e.getId())) hit(c, e, per);
            });
        }
    }

    /** 솟음 하나 (빛기둥 · 바위 가시 · 물기둥 · 늑대) */
    private static void erupt(Cast c, String look, Vec3 g, Vec3 dir) {
        ServerLevel level = c.sp.level();
        switch (look) {
            case "spike" -> {
                RuneKit.rockSpike(c.sp, level, g, 1.5, c.glow, Opt.of("life", 0.9));
                AwakenArt.shock(level, "bear", g, 3.0);
                sound(level, "block.deepslate.break", g, 0.8, 0.8);
            }
            case "geyser" -> {
                if (!AwakenArt.sprite(level, "water", "geyser", g, 5.5, true, 0, 1, 0, false)) AwakenArt.pillar(level, "water", g, 5.5);
                AwakenArt.boomSmall(level, "water", V.up(g, 0.4), 1.4);
                sound(level, "entity.generic.splash", g, 0.8, 0.9);
            }
            case "wolf" -> {
                AwakenArt.flyer(level, "rage", "wolf", V.up(V.add(g, dir, -2.6), 1.1), V.up(V.add(g, dir, 2.6), 1.1), 2.6, 2.8, 6, 2, V.dot(V.rightOf(c.face), dir) < 0);
                AwakenArt.shock(level, "rage", g, 2.6);
                sound(level, "mob.ravager.roar", g, 1.6, 0.5);
            }
            default -> {
                AwakenArt.pillar(level, c.theme, g, 5.0);
                AwakenArt.boomSmall(level, c.theme, V.up(g, 0.5), 1.2);
                sound(level, "block.amethyst_block.break", g, 0.9, 0.8);
            }
        }
    }

    /**
     * 기둥: pattern all = radius 안 적마다 발밑에서 (적마다 한 번), tri · quad = 가운데 둘레 세 · 네 원소 기둥이 솟아 가운데로 모여 터짐,
     * ring = 둘레에 count 불기둥이 차례로 솟아 가운데로 모여 터짐
     */
    private static void pillars(Cast c, RuneBreak.Mod m, Vec3 at) {
        Obj o = m.o();
        ServerLevel level = c.sp.level();
        String pattern = o.strOr("pattern", "all");
        double R = o.numOr("radius", 5);
        String look = o.strOr("look", "pillar");
        double per = RuneBreak.modMult(c.base, c.lv, m, 0);
        Vec3 g = ground(level, at);
        if ("all".equals(pattern)) {
            AwakenArt.ring(level, c.theme, g, R, 4, 10);
            List<LivingEntity> fs = foes(c, g, R);
            int i = 0;
            for (LivingEntity e : fs) {
                if (i >= 12) break;
                final int k = i++;
                later(c, k, () -> {
                    if (!alive(c, e)) return;
                    Vec3 eg = ground(level, e.position());
                    erupt(c, look, eg, c.face);
                    hit(c, e, per);
                });
            }
            if (fs.isEmpty()) erupt(c, look, g, c.face);
            return;
        }
        int n = "tri".equals(pattern) ? 3 : "quad".equals(pattern) ? 4 : Math.max(3, (int) o.numOr("count", 8));
        double a0 = Math.atan2(c.face.z, c.face.x);
        for (int i = 0; i < n; i++) {
            final int k = i;
            double a = a0 + i * Math.PI * 2 / n;
            Vec3 p = ground(level, new Vec3(g.x + Math.cos(a) * R, g.y, g.z + Math.sin(a) * R));
            String th = "tri".equals(pattern) ? AwakenArt.ELEMENTS3[i % 3] : "quad".equals(pattern) ? AwakenArt.ELEMENTS4[i % 4] : "dragon";
            later(c, "ring".equals(pattern) ? i * 2 : i * 3, () -> {
                if ("dragon".equals(th)) AwakenArt.flame(level, th, p, 4.5);
                else if ("bear".equals(th)) RuneKit.rockSpike(c.sp, level, p, 1.6, AwakenArt.glow(th), Opt.of("life", 1.0));
                else AwakenArt.pillar(level, th, p, 8.0);
                AwakenArt.boomSmall(level, th, V.up(p, 0.5), 1.4);
                if (!"dragon".equals(th)) AwakenArt.shock(level, th, p, 3.0);
                RuneKit.zap(level, V.up(p, 2.5), V.up(g, 1.2), AwakenArt.glow(th), AwakenArt.core(th));
                if (k == 0) sound(level, "block.amethyst_block.resonate", g, 0.8, 0.9);
            });
        }
        int gather = ("ring".equals(pattern) ? n * 2 : n * 3) + 6;
        later(c, gather, () -> {
            String th = "ring".equals(pattern) ? "dragon" : c.theme;
            AwakenArt.boom(level, th, V.up(g, 0.7), R * 0.55);
            AwakenArt.flash(level, th, V.up(g, 1.3), R * 1.1);
            AwakenArt.shock(level, th, g, R * 2.4);
            if ("tri".equals(pattern) || "quad".equals(pattern)) {
                for (int i = 0; i < n; i++) AwakenArt.ring(level, AwakenArt.ELEMENTS4[i % 4], g, R * (0.5 + 0.15 * i), 3, 4);
            }
            sound(level, "random.explode", g, 1.0, 0.9);
            for (LivingEntity e : foes(c, g, R + 1.5)) hit(c, e, per);
        });
    }

    /** 하늘의 일격: 문양이 돈 뒤 거대한 벼락 (judge) · 룬의 기둥 (rune) 이 내리꽂힘 (radius 안 적) */
    private static void sky(Cast c, RuneBreak.Mod m, Vec3 at) {
        Obj o = m.o();
        ServerLevel level = c.sp.level();
        double R = o.numOr("radius", 5);
        String look = o.strOr("look", "judge");
        double per = RuneBreak.modMult(c.base, c.lv, m, 0);
        Vec3 g = ground(level, at);
        boolean rune = "rune".equals(look);
        RuneKit.domainSigil(level, V.up(g, 0.08), R, rune ? "arcane" : "spirit", c.glow, c.core, Opt.of("life", 0.9, "spinRate", 120.0, "alpha", 0.9, "grow", 0.25));
        if (rune) AwakenArt.sprite(level, "rune", "ninerunes", V.up(g, 2.0), R * 1.7, false, 0, 2, 14, true);
        else AwakenArt.sprite(level, c.theme, "cloud", V.up(g, 11), R * 2.2, false, 0, 2, 16, true);
        sound(level, rune ? "mob.evocation_illager.prepare_attack" : "item.trident.thunder", g, 0.8, 0.9);
        later(c, 12, () -> {
            if (rune) {
                if (!AwakenArt.sprite(level, "rune", "rpillar", g, 13, true, 0, 1, 0, false)) AwakenArt.pillar(level, "rune", g, 13);
            } else {
                if (!AwakenArt.sprite(level, c.theme, "judge", g, 13, true, 0, 1, 0, false)) AwakenArt.pillar(level, c.theme, g, 13);
                RuneKit.zap(level, V.up(g, 14), V.up(g, 0.5), c.glow, c.core);
                RuneKit.zap(level, V.up(V.add(g, V.rightOf(c.face), 0.6), 13), V.up(g, 0.5), c.glow, c.core);
            }
            AwakenArt.boom(level, c.theme, V.up(g, 0.7), R * 0.6);
            AwakenArt.flash(level, c.theme, V.up(g, 2.0), R * 1.3);
            AwakenArt.shock(level, c.theme, g, R * 2.4);
            AwakenArt.crack(level, c.theme, g, R * 1.6);
            sound(level, rune ? "mace.heavy_smash_ground" : "entity.lightning_bolt.thunder", g, 0.9, 1.0);
            for (LivingEntity e : foes(c, g, R)) hit(c, e, per);
        });
    }

    // ------------------------------------------------------------ 각성: 도는 무기 (orbit) · 장판 (field)

    /** count 개가 ticks 틱 동안 몸 둘레 radius 칸을 돌며 every 틱마다 둘레 적을 침 (검 · 도끼 = 3D, 회오리 · 혼 = 그림) */
    private static void orbit(Cast c, RuneBreak.Mod m) {
        Obj o = m.o();
        ServerLevel level = c.sp.level();
        int n = Math.max(1, (int) o.numOr("count", 3));
        int T = Math.max(10, (int) o.numOr("ticks", 60));
        double r = o.numOr("radius", 3);
        int every = Math.max(4, (int) o.numOr("every", 20));
        String look = o.strOr("look", "sword");
        double per = RuneBreak.modMult(c.base, c.lv, m, 0);
        if ("sword".equals(look) || "axe".equals(look)) orbitBlades(c, look, n, r, T);
        else orbitSprites(c, look, n, r, T);
        sound(level, "mob.evocation_illager.prepare_attack", c.sp.position(), 1.3, 0.8);
        for (int t = every; t <= T; t += every) {
            later(c, t, () -> {
                Vec3 p = c.sp.position();
                List<LivingEntity> fs = foes(c, p, r + 1.3);
                if (!fs.isEmpty()) {
                    AwakenArt.slash(level, c.theme, V.up(p, 1.0), V.turnY(c.face, Kit.rand() * 360), V.rightOf(V.turnY(c.face, Kit.rand() * 360)), r + 0.6);
                    sound(level, "entity.player.attack.sweep", p, 1.2, 0.6);
                }
                for (LivingEntity e : fs) hit(c, e, per);
            });
        }
    }

    /** 3D 검 · 도끼가 몸 둘레를 돎 (몸을 따라옴 — 끝에 바깥으로 날아가며 사라짐) */
    private static void orbitBlades(Cast c, String look, int n, double r, int T) {
        ServerLevel level = c.sp.level();
        Vfx.Fx fx = RuneProps.fx(level, c.sp.position(), T + 12);
        RuneSwords.Blade[] bl = new RuneSwords.Blade[n];
        double deg = 9;
        double len = "axe".equals(look) ? 2.2 : 1.9;
        for (int j = 0; j < n; j++) {
            double th = Math.toRadians(j * 360.0 / n);
            Vec3 out = new Vec3(Math.cos(th), 0, Math.sin(th));
            Vec3 tan = new Vec3(-Math.sin(th), 0, Math.cos(th));
            bl[j] = blade(fx, "axe".equals(look) ? "axe" : "sword", V.up(V.add(c.sp.position(), out, r * 0.5), 1.0), tan, V.UP, len, c.glow, c.core);
        }
        fx.on(1, () -> {
            for (RuneSwords.Blade b : bl) b.grow(1, 3);
        });
        Vec3[] last = {c.sp.position()};
        fx.each(1, T, 1, t -> {
            if (c.sp.isRemoved() || !RuneKit.sameLife(c.sp, c.life)) return;
            Vec3 p = c.sp.position();
            Vec3 lead = V.sub(p, last[0]);
            last[0] = p;
            if (V.len(lead) > 2) lead = Vec3.ZERO;
            Vec3 cc = V.add(p, lead);
            for (int j = 0; j < n; j++) {
                double th = Math.toRadians(t * deg + j * 360.0 / n);
                Vec3 out = new Vec3(Math.cos(th), 0, Math.sin(th));
                Vec3 tan = new Vec3(-Math.sin(th), 0, Math.cos(th));
                double rr = t < 4 ? r * (0.5 + 0.5 * t / 4.0) : r;
                Vec3 hilt = V.up(V.add(cc, out, rr), 1.0 + 0.15 * Math.sin(t * 0.3 + j * 1.7));
                bl[j].pose(V.add(hilt, tan, -len * 0.4), tan, V.unit(V.add(V.UP, out, 0.35)), 1);
            }
        });
        fx.on(T, () -> {
            for (RuneSwords.Blade b : bl) {
                b.grow(0.12, 6);
                b.prop.move(V.add(V.up(b.hilt(), 0.8), V.sub(b.hilt(), c.sp.position()), 1.2), 6);
            }
        });
        fx.on(T + 7, () -> {
            for (RuneSwords.Blade b : bl) b.remove();
        });
    }

    /** 그림 (회오리 · 혼) 이 몸 둘레를 돎 (2틱마다 옮김) */
    private static void orbitSprites(Cast c, String look, int n, double r, int T) {
        ServerLevel level = c.sp.level();
        String th = "twister".equals(look) ? "gale" : "soul".equals(look) ? "soul" : c.theme;
        for (int j = 0; j < n; j++) {
            final int jj = j;
            Vfx.Fx fx = Vfx.at(level, c.sp.position(), T + 8);
            String name = AwakenArt.has(th, look) ? look : "charge";
            double size = "twister".equals(look) ? 2.6 : 1.6;
            Vfx.Sprite[] sp = {null};
            fx.on(0, () -> sp[0] = spriteOf(fx, th, name, c.sp.position(), size));
            fx.each(1, T, 2, t -> {
                if (sp[0] == null || c.sp.isRemoved()) return;
                double a = Math.toRadians(t * 10 + jj * 360.0 / n);
                Vec3 p = V.up(c.sp.position(), "twister".equals(look) ? 1.2 : 1.4 + 0.2 * Math.sin(t * 0.2 + jj));
                sp[0].to(new Vec3(p.x + Math.cos(a) * r, p.y, p.z + Math.sin(a) * r), size, 2);
            });
            fx.on(T, () -> {
                if (sp[0] != null) sp[0].fade(fx.age(), 6);
            });
        }
    }

    /** 묶음 th 의 한 장 그림 (되풀이) — 없으면 null */
    private static Vfx.Sprite spriteOf(Vfx.Fx fx, String th, String kind, Vec3 at, double size) {
        String name = AwakenArt.sheetName(th, kind);
        if (name == null) return null;
        Vfx.Sheet s = Vfx.sheet(name);
        Vfx.Sprite sp = fx.sprite(name, at);
        sp.size(size);
        if (s.frames() > 1) sp.play(fx.age(), 0, s.frames(), 2, true);
        return sp;
    }

    /** 장판: ticks 틱 동안 every 틱마다 radius 안 적을 침 (follow 면 쓴 사람을 따라감) */
    private static void field(Cast c, RuneBreak.Mod m, Vec3 at) {
        Obj o = m.o();
        ServerLevel level = c.sp.level();
        double R = o.numOr("radius", 4);
        int T = Math.max(10, (int) o.numOr("ticks", 100));
        int every = Math.max(4, (int) o.numOr("every", 20));
        boolean follow = o.truthy("follow");
        String look = o.strOr("look", "ring");
        double per = RuneBreak.modMult(c.base, c.lv, m, 0);
        Vec3 fixed = ground(level, at);
        sound(level, "mob.breeze.whirl", fixed, 0.7, 0.9);
        for (int t = 0; t < T; t += 10) {
            final int tt = t;
            later(c, t, () -> {
                Vec3 g = follow ? ground(level, c.sp.position()) : fixed;
                if ("twister".equals(look)) AwakenArt.sprite(level, "rage", "twister", V.up(g, 0.1), R * 1.2, true, 0, 1, 12, true);
                else AwakenArt.ring(level, c.theme, g, R, 3, 7);
                AwakenArt.embers(level, c.theme, V.up(g, 0.4), 5, R * 0.7, 0.26, 12);
                if (tt == 0) AwakenArt.flash(level, c.theme, V.up(g, 1.0), R * 0.6);
            });
        }
        for (int t = every; t <= T; t += every) {
            later(c, t, () -> {
                Vec3 g = follow ? ground(level, c.sp.position()) : fixed;
                AwakenArt.shock(level, c.theme, g, R * 2.1);
                sound(level, "wind_charge.burst", g, 1.1, 0.6);
                for (LivingEntity e : foes(c, g, R)) hit(c, e, per);
            });
        }
    }

    // ------------------------------------------------------------ 영웅 6돌 쓸 때 (초월은 Breakthrough.awakenFx 금빛 각성)

    private static void heroAwakenCue(Cast c) {
        ServerLevel level = c.sp.level();
        RuneKit.selfCue(c.sp, c.glow, c.core, true);
        AwakenArt.ring(level, c.theme, ground(level, c.sp.position()), 1.6, 3, 6);
        AwakenArt.embers(level, c.theme, V.up(c.sp.position(), 1.0), 10, 1.4, 0.3, 14);
        sound(level, "beacon.power", c.sp.position(), 1.7, 0.5);
    }
}
