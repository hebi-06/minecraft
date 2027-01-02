package mmorpg.fabric.job;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import mmorpg.core.Runes;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.rune.RuneCast;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneMob;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/**
 * 2027-01-02 스피릿 브롤러 변신 (사용자 "2차 반전에 창술사 반전인 드라군 같은 컨셉으로 정령으로 변해서 육탄전하는 컨셉" · 카드 "속성을 바꿔 입는 정령" · "스킬 쓸 때만" · 2판 "반전은 내가 원한게 저런개 아닌데
 * 정령 동물들로 바뀌어서 싸우는건데 이상한 건담이 있어서 별로임"): 직업 스킬을 쓰는 동안 사람은 사라지고 (투명 · 손에 든 책도 — {@link DragonForm#conceal}) 그 자리에 그 스킬 속성의 고위 정령
 * (불여우 · 썬더버드 · 바위곰 · 큰뿔사슴 · 레비아탄 — {@link SpiritLine#key}) 이 나타나 앞발 · 날개 · 뿔로 싸움. 다른 속성의 스킬을 이어 쓰면 빛이 터지며 그 동물로 바뀜. 스킬이 끝나고
 * {@link #LINGER} 틱 뒤 사람으로, 그 틈에 평타를 치거나 룬을 쓰면 바로 사람으로.
 *
 * <p>드래곤 변신 ({@link DragonForm}) 과 같은 틀 — 몸 자리 보간 (3틱) 만큼 앞당겨 놓음. 내 1인칭에서는 몸이 셰이더에서 사라지고 (RuneMob.selfView — F5 3인칭 · 남에게는 보임) 그 동물의 커다란
 * 앞발 · 날개 · 발굽 (vanilla.FpArms.spirit — {@link #fists}) 이 스킬에 맞춰 싸움. 거인 (궁극기) 의 레비아탄만 표시하지 않은 그림 — 내 머리 위로 솟아 앞으로 덮치는 몸이 1인칭에도 보임.
 */
final class SpiritForm {
    private SpiritForm() {}

    /** 몸 하나: 보통 크기 · 거인 크기 · 거인이 내 뒤에 서는 칸 · 떠 있는 칸 · 내 1인칭에서 숨기는지 · 거인이 내 오른쪽에 서는 칸 · 몸을 돌린 도 (+ 오른쪽) */
    private record Body(double size, double giant, double back, double lift, boolean hidden, double side, double turn) {
        Body(double size, double giant, double back, double lift, boolean hidden) {
            this(size, giant, back, lift, hidden, 0, 0);
        }
    }

    private static Body body(String el) {
        return switch (el) {
            case SpiritFx.THUNDER -> new Body(1.25, 2.3, 0, 0.35, true);
            // 거대한 레비아탄: 내 오른쪽에서 솟아 비스듬히 왼쪽 앞으로 덮침 (1인칭에 옆모습 · 아치가 다 들어옴 — 머리는 내 앞 약 4칸)
            case SpiritFx.WATER -> new Body(0.8, 1.6, 0.4, 0, false, 4.5, -46);
            case SpiritFx.ICE -> new Body(1.15, 2.4, 0, 0, true);
            case SpiritFx.ROCK -> new Body(1.2, 2.6, 1.0, 0, true);
            default -> new Body(1.35, 2.6, 0, 0, true);
        };
    }

    /** 늘 트는 동작 (몸마다 — 썬더버드는 날갯짓) */
    private static void rest(RuneMob m, String el) {
        if (SpiritFx.THUNDER.equals(el)) m.hold("fly");
    }

    /** 스킬이 끝난 뒤 정령으로 남는 틱 (이어 쓸 틈) */
    static final int LINGER = 12;
    private static final int LEAD = 3;
    private static final int MAX_LIFE = 1200;
    private static final double[] GROW = {0.3, 0.7, 1.1, 1.0};

    /** 스킬 하나의 변신 (begin 이 돌려줌 — 다음 스킬이 이어 쓰면 그 스킬의 것) */
    record Use(int id) {}

    private static final class Form {
        RuneMob m;
        String el;
        final String life;
        int id;
        long endAt;
        boolean busy = true;
        Vec3 face;
        long faceUntil;
        Vec3 last;
        /** 커진 몫 (0 = 보통 · 1 = 거인) */
        double k;
        /** 거인 (궁극기) — 몸마다 정한 만큼 내 뒤에 서고, 처음부터 그 자리에서 커짐 */
        boolean giant;
        /** 몸을 빛 속에 감춤 (번쩍 사라졌다 나타남 — 그 틱까지) */
        long gone;

        Form(RuneMob m, String el, String life) {
            this.m = m;
            this.el = el;
            this.life = life;
        }

        double size() {
            Body b = body(el);
            return b.size() + (b.giant() - b.size()) * k;
        }

        /** 발 자리 p · 보는 쪽 dir 일 때 몸을 세울 자리 */
        Vec3 spot(Vec3 p, Vec3 dir) {
            Body b = body(el);
            return V.up(giant ? V.add(V.add(p, dir, -b.back()), V.rightOf(dir), b.side()) : p, b.lift());
        }

        /** 몸이 보는 쪽 */
        Vec3 heading(Vec3 dir) {
            double t = giant ? body(el).turn() : 0;
            return t == 0 ? dir : V.turnY(dir, t);
        }
    }

    private static final Map<UUID, Form> FORMS = new HashMap<>();
    private static int ids;
    private static MinecraftServer server;
    private static boolean ready;

    static void init() {
        if (ready) return;
        ready = true;
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            server = s;
            tick();
        });
        java.util.function.BiConsumer<ServerPlayer, Runes.Rune> oc = RuneCast.onCast;
        RuneCast.onCast = (sp, r) -> {
            interrupt(sp);
            oc.accept(sp, r);
        };
        mmorpg.fabric.RpgLeave.register((h, s) -> {
            Form f = FORMS.remove(h.player.getUUID());
            if (f == null) return;
            f.m.discard();
            DragonForm.reveal(h.player);
        });
    }

    /**
     * 속성 el 의 정령으로 (이미 그 속성이면 그대로 · 다른 속성이면 바뀜 — 끝을 미루고 이 스킬의 것으로): 사람을 숨기고 발 자리에 그 동물을 세움. maxTicks = 스킬이 end 를 부르지 못했을 때의 안전 끝. 못
     * 세우면 null (사람 그대로)
     */
    static Use begin(ServerPlayer sp, String el, int maxTicks) {
        return begin(sp, el, maxTicks, false);
    }

    /** giant = 거인이 될 변신 ({@link #grow} 로 커짐) */
    static Use begin(ServerPlayer sp, String el, int maxTicks, boolean giant) {
        UUID id = sp.getUUID();
        Form f = FORMS.get(id);
        String life = RuneKit.lifeToken(sp);
        long now = Tasks.now();
        if (f != null && f.m.alive() && f.life.equals(life) && f.m.level() == sp.level()) {
            f.id = ++ids;
            f.busy = true;
            f.endAt = now + Math.max(1, maxTicks);
            f.face = null;
            Use u = new Use(f.id);
            f.giant = giant;
            if (!el.equals(f.el)) wear(sp, f, el);
            else rest(f.m, el);
            DragonForm.conceal(sp);
            if (f.k > 1e-3) grow(sp, u, 0, 3);
            return u;
        }
        if (f != null) finish(sp, f, false, 0);
        ServerLevel level = sp.level();
        Form nf = new Form(null, el, life);
        nf.giant = giant;
        Vec3 at = nf.spot(sp.position(), Kit.facingOf(sp));
        RuneMob m = RuneMob.spawn("rpg:" + SpiritLine.key(el, true), level, at, nf.heading(Kit.facingOf(sp)), MAX_LIFE, nf.size() * GROW[0], true);
        if (m == null) return null;
        nf.m = m;
        if (body(el).hidden()) {
            m.selfAt(at);
            m.selfView(sp);
        }
        rest(m, el);
        nf.id = ++ids;
        nf.endAt = now + Math.max(1, maxTicks);
        FORMS.put(id, nf);
        for (int i = 1; i < GROW.length; i++) {
            double g = GROW[i];
            Tasks.later(i, () -> {
                if (FORMS.get(id) == nf && nf.m == m && m.alive()) m.size(nf.size() * g);
            });
        }
        DragonForm.conceal(sp);
        burst(sp, el, 1.0);
        return new Use(nf.id);
    }

    /** 변신 · 갈아입는 빛: 몸에서 그 속성의 빛이 터짐 (1인칭 눈앞의 큰 불덩이는 거름) · 땅 고리 */
    private static void burst(ServerPlayer sp, String el, double k) {
        ServerLevel level = sp.level();
        Vec3 at = sp.position();
        PhantomFx.Lib L = SpiritFx.lib(el);
        PhantomFx.burst(level, L, V.up(at, 1.1 * k), 1.3 * k, PhantomFx.hide1p(sp));
        PhantomFx.shock(level, L, SpiritFx.ground(level, at), 3.4 * k, 1);
        PhantomFx.embersFor(level, L, V.up(at, 0.6 * k), 8, 1.5 * k, 0.32, 16, PhantomFx.hide1p(sp)); // 내 눈앞의 불티는 화면을 덮음
        SpiritFx.shotSound(level, el, at);
        SkillFx.play(level, "item.trident.riptide_1", at, 1.5, 0.5);
    }

    /** 이 스킬의 몸을 속성 el 로 갈아입음 (같은 자리 · 같은 크기에 새 몸 — 빛이 터지며) */
    static void swap(ServerPlayer sp, Use u, String el) {
        Form f = FORMS.get(sp.getUUID());
        if (f == null || u == null || f.id != u.id() || !f.m.alive() || el.equals(f.el)) return;
        wear(sp, f, el);
    }

    private static void wear(ServerPlayer sp, Form f, String el) {
        RuneMob old = f.m;
        f.el = el;
        Vec3 dir = looking(sp, f);
        Vec3 at = f.spot(sp.position(), dir);
        RuneMob m = RuneMob.spawn("rpg:" + SpiritLine.key(el, true), old.level(), at, f.heading(dir), MAX_LIFE, f.size(), true);
        if (m == null) return;
        if (body(el).hidden()) {
            m.selfAt(at);
            m.selfView(sp);
        }
        rest(m, el);
        f.m = m;
        Tasks.later(1, old::discard); // 새 몸이 클라이언트에 나타날 때까지 앞의 몸을 둠 (바로 지우면 두세 칸 동안 몸이 없었음 — 영상 53295688069)
        burst(sp, el, 1 + f.k);
    }

    /** 몸이 볼 쪽 (스킬이 정한 쪽 — 아니면 사람이 보는 쪽) */
    private static Vec3 looking(ServerPlayer sp, Form f) {
        return f.face != null && Tasks.now() < f.faceUntil ? f.face : Kit.facingOf(sp);
    }

    /** 이 스킬이 아직 변신의 주인인지 (이어 쓴 다음 스킬이 가져가지 않았는지) */
    static boolean owns(ServerPlayer sp, Use u) {
        if (u == null) return false;
        Form f = FORMS.get(sp.getUUID());
        return f != null && f.id == u.id() && f.m.alive();
    }

    /** 한 번 트는 동작 (지키던 자세를 대신함 — 썬더버드는 날갯짓 위에 겹쳐, 끝나면 날갯짓으로 돌아옴) */
    static void anim(ServerPlayer sp, Use u, String name) {
        if (!owns(sp, u)) return;
        Form f = FORMS.get(sp.getUUID());
        if (SpiritFx.THUNDER.equals(f.el)) f.m.layer("act", name);
        else f.m.anim(name);
    }

    static void hold(ServerPlayer sp, Use u, String name) {
        if (owns(sp, u)) FORMS.get(sp.getUUID()).m.hold(name);
    }

    /** ticks 틱 동안 몸이 dir 쪽을 봄 (아니면 사람이 보는 쪽) */
    static void face(ServerPlayer sp, Use u, Vec3 dir, int ticks) {
        if (!owns(sp, u) || dir == null || Math.hypot(dir.x, dir.z) < 1e-4) return;
        Form f = FORMS.get(sp.getUUID());
        f.face = V.flat(dir);
        f.faceUntil = Tasks.now() + Math.max(1, ticks);
    }

    /** ticks 틱에 걸쳐 커진 몫을 to 로 (0 = 보통 · 1 = 거인) */
    static void grow(ServerPlayer sp, Use u, double to, int ticks) {
        Form f = FORMS.get(sp.getUUID());
        if (f == null || !owns(sp, u)) return;
        double from = f.k;
        int n = Math.max(1, ticks);
        for (int q = 1; q <= n; q++) {
            double k = from + (to - from) * q / n;
            Tasks.later(q, () -> {
                if (!owns(sp, u)) return;
                Form g = FORMS.get(sp.getUUID());
                g.k = k;
                g.m.size(g.size());
            });
        }
    }

    /**
     * 내 1인칭의 정령 앞발 · 날개 (key = 스킬 — tools/spirit_fp.py 의 정의, 이 변신의 남는 틈까지 · null = 그리지 않음). 사람으로 돌아가면 치움
     */
    static void fists(ServerPlayer sp, Use u, String key) {
        if (owns(sp, u)) mmorpg.fabric.vanilla.FpArms.spirit(sp, key);
    }

    /** ticks 틱 동안 몸이 보이지 않음 (번쩍 사라짐 — 크기를 아주 작게) */
    static void hide(ServerPlayer sp, Use u, int ticks) {
        if (!owns(sp, u)) return;
        Form f = FORMS.get(sp.getUUID());
        f.gone = Tasks.now() + ticks;
        f.m.size(0.07);
        Tasks.later(ticks, () -> {
            if (owns(sp, u)) FORMS.get(sp.getUUID()).m.size(FORMS.get(sp.getUUID()).size());
        });
    }

    /** 몸의 한 점 (앞 fwd · 오른쪽 right · 위 up 칸 — 거인이면 그만큼 멀리) 의 지금 자리 (앞발 · 가슴) */
    static Vec3 at(ServerPlayer sp, double fwd, double right, double up) {
        Form f = FORMS.get(sp.getUUID());
        double s = f != null && f.m.alive() ? 1 + 1.3 * f.k : 1;
        Vec3 dir = f != null && f.face != null && Tasks.now() < f.faceUntil ? f.face : Kit.facingOf(sp);
        return V.up(V.add(V.add(sp.position(), dir, fwd * s), V.rightOf(dir), right * s), up * s);
    }

    /** 이 스킬이 끝남: after 틱 뒤 사람으로 (그 사이 다음 직업 스킬이면 정령 그대로) */
    static void end(ServerPlayer sp, Use u, int after) {
        Form f = FORMS.get(sp.getUUID());
        if (f == null || u == null || f.id != u.id()) return;
        f.busy = false;
        f.endAt = Tasks.now() + Math.max(0, after);
        f.face = null;
    }

    /** 변신 중인지 */
    public static boolean active(ServerPlayer sp) {
        Form f = FORMS.get(sp.getUUID());
        return f != null && f.m.alive();
    }

    /** 시험: 지금 몸의 속성 (변신 중이 아니면 "") */
    public static String element(ServerPlayer sp) {
        Form f = FORMS.get(sp.getUUID());
        return f != null && f.m.alive() ? f.el : "";
    }

    /** 남은 틈이면 바로 사람으로 (평타 — SpiritLine.fire · 룬) */
    static void interrupt(ServerPlayer sp) {
        Form f = FORMS.get(sp.getUUID());
        if (f != null && !f.busy) finish(sp, f, true, 0);
    }

    /** 직업이 바뀜 · 시험: 바로 사람으로 */
    static void drop(ServerPlayer sp) {
        Form f = FORMS.get(sp.getUUID());
        if (f != null) finish(sp, f, false, 0);
    }

    private static void finish(ServerPlayer sp, Form f, boolean fx, int reveal) {
        FORMS.remove(sp == null ? null : sp.getUUID(), f);
        if (sp == null) FORMS.values().remove(f);
        RuneMob m = f.m;
        if (m.alive()) {
            if (fx) {
                SpiritFx.vanish(m.level(), f.el, m.pos(), 2.0 * m.scale());
                SkillFx.play(m.level(), "block.amethyst_block.chime", m.pos(), 0.9, 0.6);
                m.leave("vanish", 7);
            } else m.discard();
        }
        if (sp == null) return;
        mmorpg.fabric.vanilla.FpArms.spiritStop(sp);
        Runnable show = () -> {
            if (!FORMS.containsKey(sp.getUUID())) DragonForm.reveal(sp);
        };
        if (reveal <= 0) show.run();
        else Tasks.later(reveal, show);
    }

    private static void tick() {
        if (FORMS.isEmpty()) return;
        long now = Tasks.now();
        for (Map.Entry<UUID, Form> e : new ArrayList<>(FORMS.entrySet())) {
            Form f = e.getValue();
            ServerPlayer sp = server == null ? null : server.getPlayerList().getPlayer(e.getKey());
            boolean gone = sp == null || sp.isRemoved() || !sp.isAlive() || sp.isSpectator() || !RuneKit.sameLife(sp, f.life);
            if (gone || !f.m.alive() || f.m.level() != sp.level()) {
                if (sp == null) FORMS.remove(e.getKey(), f);
                finish(sp, f, !gone && f.m.alive() && f.m.level() == sp.level(), 0);
                continue;
            }
            if (now >= f.endAt) {
                finish(sp, f, true, 2);
                continue;
            }
            Vec3 cur = sp.position();
            Vec3 p = JobMove.predict(sp, LEAD);
            Vec3 own = JobMove.predict(sp, 1); // 내 화면의 카메라가 있을 자리
            Vec3 v = f.last == null ? Vec3.ZERO : cur.subtract(f.last);
            if (v.lengthSqr() > 2.25) v = Vec3.ZERO;
            if (p == null) p = cur.add(v.scale(LEAD));
            if (own == null) own = cur.add(v);
            f.last = cur;
            Vec3 dir = looking(sp, f);
            f.m.place(f.spot(p, dir));
            f.m.selfAt(f.spot(own, dir));
            f.m.face(f.heading(dir));
            MobEffectInstance inv = sp.getEffect(MobEffects.INVISIBILITY);
            if (inv == null || (!inv.isInfiniteDuration() && inv.getDuration() < 120)) DragonForm.conceal(sp);
        }
    }
}
