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
 * 2027-01-02 스피릿 브롤러 변신 (사용자 "2차 반전에 창술사 반전인 드라군 같은 컨셉으로 정령으로 변해서 육탄전하는 컨셉" · 카드 "속성을 바꿔 입는 정령" · "스킬 쓸 때만"): 직업 스킬을 쓰는 동안
 * 사람은 사라지고 (투명 · 손에 든 책도 — {@link DragonForm#conceal}) 그 자리에 그 스킬 속성의 정령의 몸 (rpg:brawler_fire · water · bolt · ice · rock — 3D 몹, tools/spirit_mobs.py) 이
 * 서서 주먹으로 싸움. 다른 속성의 스킬을 이어 쓰면 빛이 터지며 그 속성의 몸으로 갈아입음. 스킬이 끝나고 {@link #LINGER} 틱 뒤 사람으로, 그 사이 평타 · 룬을 쓰면 바로 사람으로.
 *
 * <p>드래곤 변신 ({@link DragonForm}) 과 같은 틀 — 몸 자리 보간 (3틱) 만큼 앞당겨 놓음. 내 1인칭에서는 몸이 셰이더에서 사라지고 (RuneMob.selfView — 눈앞을 가리지 않게, 영상
 * 53291396133 에서 어깨 · 팔이 화면의 반을 덮었음) 그 속성의 커다란 두 주먹 (vanilla.FpArms.spirit — {@link #fists}) 이 스킬에 맞춰 싸움. 3인칭 · 다른 사람에게는 몸 그대로.
 */
final class SpiritForm {
    private SpiritForm() {}

    /** 정령의 몸 크기 (모델 키 약 2.2칸) */
    static final double SCALE = 1.08;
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
        double scale = SCALE;
        /** 거인 (궁극기): 몸이 내 뒤 이만큼 (칸) 에 서고 표시하지 않은 그림 — 내 1인칭에도 거인의 두 팔이 머리 위에서 떨어짐 (0 = 보통: 내 자리 · 1인칭에서 사라짐) */
        double back;
        /** 몸을 빛 속에 감춤 (번쩍 사라졌다 나타남 — 그 틱까지) */
        long gone;

        Form(RuneMob m, String el, String life) {
            this.m = m;
            this.el = el;
            this.life = life;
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

    /** 속성의 몸 */
    static String body(String el) {
        return "rpg:brawler_" + switch (el) {
            case SpiritFx.THUNDER -> "bolt";
            case SpiritFx.WATER -> "water";
            case SpiritFx.ICE -> "ice";
            case SpiritFx.ROCK -> "rock";
            default -> "fire";
        };
    }

    /**
     * 속성 el 의 정령으로 (이미 그 속성이면 그대로 · 다른 속성이면 갈아입음 — 끝을 미루고 이 스킬의 것으로): 사람을 숨기고 발 자리에 생겨나 3틱에 커짐. maxTicks = 이 스킬이 {@link #end}
     * 를 부르지 못했을 때의 안전 끝. 못 세우면 null (사람 그대로)
     */
    static Use begin(ServerPlayer sp, String el, int maxTicks) {
        return begin(sp, el, maxTicks, 0);
    }

    /** back > 0 이면 거인 ({@link Form#back}) */
    static Use begin(ServerPlayer sp, String el, int maxTicks, double back) {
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
            boolean other = back > 0 != f.back > 0;
            f.back = back;
            if (other || !el.equals(f.el)) wear(sp, f, el);
            DragonForm.conceal(sp);
            if (Math.abs(f.scale - SCALE) > 1e-3) resize(sp, u, SCALE, 3);
            return u;
        }
        if (f != null) finish(sp, f, false, 0);
        ServerLevel level = sp.level();
        RuneMob m = RuneMob.spawn(body(el), level, V.add(sp.position(), Kit.facingOf(sp), -back), Kit.facingOf(sp), MAX_LIFE, SCALE * GROW[0], true);
        if (m == null) return null;
        if (back <= 0) m.selfView(sp);
        Form nf = new Form(m, el, life);
        nf.back = back;
        nf.id = ++ids;
        nf.endAt = now + Math.max(1, maxTicks);
        FORMS.put(id, nf);
        for (int i = 1; i < GROW.length; i++) {
            double g = GROW[i];
            Tasks.later(i, () -> {
                if (FORMS.get(id) == nf && nf.m == m && m.alive()) m.size(nf.scale * g);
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
        RuneMob m = RuneMob.spawn(body(el), old.level(), old.pos(), old.forward(), MAX_LIFE, old.scale(), true);
        if (m == null) return;
        if (f.back <= 0) m.selfView(sp);
        f.m = m;
        f.el = el;
        Tasks.later(1, old::discard); // 새 몸이 클라이언트에 나타날 때까지 앞의 몸을 둠 (바로 지우면 두세 칸 동안 몸이 없었음 — 영상 53295688069)
        burst(sp, el, Math.min(2.0, f.scale / SCALE));
    }

    /** 이 스킬이 아직 변신의 주인인지 (이어 쓴 다음 스킬이 가져가지 않았는지) */
    static boolean owns(ServerPlayer sp, Use u) {
        if (u == null) return false;
        Form f = FORMS.get(sp.getUUID());
        return f != null && f.id == u.id() && f.m.alive();
    }

    static void anim(ServerPlayer sp, Use u, String name) {
        if (owns(sp, u)) FORMS.get(sp.getUUID()).m.anim(name);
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

    /** 몸 크기를 ticks 틱에 걸쳐 scale 로 */
    static void grow(ServerPlayer sp, Use u, double scale, int ticks) {
        resize(sp, u, scale, ticks);
    }

    /**
     * 내 1인칭의 정령 주먹 (key = 스킬 — tools/spirit_fp.py 의 정의, 이 변신의 남는 틈까지 · null = 그리지 않음). 사람으로 돌아가면 치움
     */
    static void fists(ServerPlayer sp, Use u, String key) {
        if (owns(sp, u)) mmorpg.fabric.vanilla.FpArms.spirit(sp, key);
    }

    private static void resize(ServerPlayer sp, Use u, double scale, int ticks) {
        Form f = FORMS.get(sp.getUUID());
        if (f == null || !owns(sp, u)) return;
        double from = f.m.scale();
        f.scale = scale;
        int n = Math.max(1, ticks);
        for (int q = 1; q <= n; q++) {
            double sz = from + (scale - from) * q / n;
            Tasks.later(q, () -> {
                if (owns(sp, u)) FORMS.get(sp.getUUID()).m.size(sz);
            });
        }
    }

    /** ticks 틱 동안 몸이 보이지 않음 (번쩍 사라짐 — 크기를 아주 작게) */
    static void hide(ServerPlayer sp, Use u, int ticks) {
        if (!owns(sp, u)) return;
        Form f = FORMS.get(sp.getUUID());
        f.gone = Tasks.now() + ticks;
        f.m.size(0.07);
        Tasks.later(ticks, () -> {
            if (owns(sp, u)) FORMS.get(sp.getUUID()).m.size(f.scale);
        });
    }

    /** 몸의 한 점 (앞 fwd · 오른쪽 right · 위 up — 크기 1 칸) 의 지금 자리 (주먹 · 가슴) */
    static Vec3 at(ServerPlayer sp, double fwd, double right, double up) {
        Form f = FORMS.get(sp.getUUID());
        double s = f != null && f.m.alive() ? f.scale : SCALE;
        Vec3 dir = f != null && f.face != null && Tasks.now() < f.faceUntil ? f.face : Kit.facingOf(sp);
        return V.up(V.add(V.add(sp.position(), dir, fwd * s - (f == null ? 0 : f.back)), V.rightOf(dir), right * s), up * s);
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
            if (p == null) {
                Vec3 v = f.last == null ? Vec3.ZERO : cur.subtract(f.last);
                p = v.lengthSqr() > 2.25 ? cur : cur.add(v.scale(LEAD));
            }
            f.last = cur;
            Vec3 dir = f.face != null && now < f.faceUntil ? f.face : Kit.facingOf(sp);
            f.m.place(f.back > 0 ? V.add(p, dir, -f.back) : p);
            f.m.face(dir);
            MobEffectInstance inv = sp.getEffect(MobEffects.INVISIBILITY);
            if (inv == null || (!inv.isInfiniteDuration() && inv.getDuration() < 120)) DragonForm.conceal(sp);
        }
    }
}
