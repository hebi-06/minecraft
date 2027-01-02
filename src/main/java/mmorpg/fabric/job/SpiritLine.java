package mmorpg.fabric.job;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Jobs;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.core.SlashColors;
import mmorpg.core.Weapon;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneMob;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 2027-01-02 정령술사 줄 (사용자 "새로운 마력 직업 정령술사 추가 할거고 2차 반전에 … 드라군 같은 컨셉으로 정령으로 변해서 육탄전하는 컨셉 … 1차랑 각성은 정령을 소환해 공격하는 컨셉임" ·
 * 카드: 동물 정령 · 속성을 바꿔 입는 정령 · 변신은 스킬 쓸 때만 · 새 무기 마법책) 이 함께 쓰는 것 —
 * <ul>
 * <li>마법책 평타 (rules TOME — 직업과 상관없이): 근접 참격 대신 책에서 정령 탄이 range (12) 칸까지 날아가 닿으면 평타 한 번 (마법 피해 — RpgCombat.castHit). 색은 든 무기의 색
 * (SlashColors). 스피릿 브롤러는 짧은 정령의 주먹 (trait reach 칸 · × fist — {@link SpiritForm#fist})</li>
 * <li>곁의 정령 (정령술사 「정령 계약」 하나 · 엘리멘탈리스트 「정령 공명」 서로 다른 셋까지): 직업 스킬로 부른 정령이 싸움을 마치면 작아져 stay 틱 동안 곁을 따라다님 — 마법책 평타가
 * 맞을 때마다 (every 틱에 한 번) 그 적에게 제 속성 탄 (위력 × assist — 그 속성의 원소를 묻힘). 몹 무적 시간 · 내 다른 스킬의 차례를 바꾸지 않음 (Kit.iframeFree)</li>
 * <li>공명 (엘리멘탈리스트): 셋이 모인 채 직업 스킬을 쓰면 셋이 겨눈 적에게 날아가 터짐 (하나마다 위력 × resonance · 둘레 resonanceRadius 칸)</li>
 * <li>동화 (스피릿 브롤러 「동화」): 지난번과 다른 속성의 직업 스킬을 쓸 때마다 +1 (최대 max · window 틱) — 하나마다 주는 피해 + per. 정령으로 변한 동안 받는 피해 − guard</li>
 * </ul>
 */
public final class SpiritLine {
    private SpiritLine() {}

    static final String SP = "spiritist";
    static final String EL = "elementalist";
    static final String BR = "spiritbrawler";
    static final String TOME = "tome";

    /** 곁의 정령 크기 (모델 배) · 몸 높이 (칸 — 크기 1) */
    private static final Map<String, Double> PET = Map.of("spirit_fox", 0.58, "spirit_fox3", 0.55, "spirit_serpent", 0.38, "spirit_leviathan", 0.36, "spirit_bird", 0.52,
            "spirit_thunderbird", 0.42, "spirit_stag", 0.5, "spirit_elk", 0.42, "spirit_bear", 0.5);
    /** 곁의 자리 (오른쪽 · 앞 칸): 1인칭 화면 아래 오른쪽 · 왼쪽 끝에 걸침 · 셋째는 등 뒤 */
    private static final double[][] SLOTS = {{1.55, 1.25}, {-1.6, 1.15}, {0.0, -1.9}};
    /** 이보다 멀어지면 (순간 이동 · 도약) 바로 곁으로 */
    private static final double FAR = 12;

    /** 곁의 정령 하나 */
    static final class Pal {
        final String el;
        final String key;
        final RuneMob m;
        final String life;
        long until;
        int slot;
        /** 공격 동작 중 (이 틱까지 걸음 동작으로 덮지 않음) */
        long acting;
        String loop = "";
        Vec3 last;
        int still;

        Pal(String el, String key, RuneMob m, String life) {
            this.el = el;
            this.key = key;
            this.m = m;
            this.life = life;
        }
    }

    static final class State {
        final List<Pal> pals = new ArrayList<>();
        long assistAt;
        int turn;
        Pending pending;
        /** 동화 (스피릿 브롤러) */
        int sync;
        long syncUntil;
        String lastEl = "";
        long guardUntil;
    }

    /** 휘두른 틱에 쏠 평타 (같은 틱의 공격 패킷이 눌러서 때린 몹을 정함 — 1틱 뒤 쏨) */
    static final class Pending {
        final Weapon w;
        LivingEntity primary;
        final long tick;

        Pending(Weapon w, LivingEntity primary, long tick) {
            this.w = w;
            this.primary = primary;
            this.tick = tick;
        }
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    /** 시험: 이 주인들의 곁의 정령은 치지 않음 (시간 시험이 스킬의 타격만 재게 — 몸은 그대로 움직임) */
    public static final Set<UUID> PASSIVE = java.util.concurrent.ConcurrentHashMap.newKeySet();

    static void init() {
        java.util.function.ToIntBiFunction<ServerPlayer, Weapon> kind = RpgCombat.basicKind;
        RpgCombat.basicKind = (p, w) -> w != null && TOME.equals(w.type()) ? RpgCombat.BASIC_CAST : kind.applyAsInt(p, w);
        RpgCombat.BasicCast cast = RpgCombat.basicOverride;
        RpgCombat.basicOverride = (p, w, e) -> w != null && TOME.equals(w.type()) ? fire(p, w, e) : cast.fire(p, w, e);
        RpgCombat.addWeaponHitHook(SpiritLine::onWeaponHit);
        java.util.function.ToDoubleFunction<ServerPlayer> dealt = RpgCombat.dealtMult;
        RpgCombat.dealtMult = p -> dealt.applyAsDouble(p) * syncMult(p);
        java.util.function.ToDoubleBiFunction<ServerPlayer, net.minecraft.world.damagesource.DamageSource> sr = RpgHealth.sourceReduce;
        RpgHealth.sourceReduce = (p, src) -> Math.max(sr.applyAsDouble(p, src), formGuard(p));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATES.clear());
    }

    private static State of(ServerPlayer sp) {
        return STATES.computeIfAbsent(sp.getUUID(), k -> new State());
    }

    static boolean line(Jobs.Job j) {
        return j != null && (SP.equals(j.id()) || EL.equals(j.id()) || BR.equals(j.id()));
    }

    /** 정령을 곁에 두는 직업 (1차 · 각성) */
    static boolean caller(Jobs.Job j) {
        return j != null && (SP.equals(j.id()) || EL.equals(j.id()));
    }

    static boolean brawler(Jobs.Job j) {
        return j != null && BR.equals(j.id());
    }

    static double trait(Jobs.Job j, String key, double fallback) {
        return j == null || j.trait() == null ? fallback : j.trait().def().numOr(key, fallback);
    }

    private static double tome(String key, double fallback) {
        Obj o = Rules.get().root().objOrNull("TOME");
        return o == null ? fallback : o.numOr(key, fallback);
    }

    // ------------------------------------------------------------ 끝 · 지움

    static void reset(ServerPlayer sp) {
        SpiritForm.drop(sp);
        State st = STATES.remove(sp.getUUID());
        if (st != null) for (Pal p : st.pals) drop(p, true);
    }

    static void forget(UUID id) {
        State st = STATES.remove(id);
        if (st != null) for (Pal p : st.pals) p.m.discard();
    }

    static void lifeEnded(UUID id) {
        State st = STATES.get(id);
        if (st == null) return;
        for (Pal p : st.pals) drop(p, true);
        st.pals.clear();
        st.pending = null;
        st.sync = 0;
        st.syncUntil = 0;
        st.lastEl = "";
        st.guardUntil = 0;
    }

    /** 곁의 정령이 떠남 (fx = 흩어지는 빛) */
    private static void drop(Pal p, boolean fx) {
        if (!p.m.alive()) return;
        if (fx) SpiritFx.vanish(p.m.level(), p.el, p.m.pos(), height(p));
        p.m.leave("vanish", 9);
    }

    /** 몸 높이 (칸) */
    private static double height(Pal p) {
        double h = switch (p.key) {
            case "spirit_stag", "spirit_elk" -> 1.9;
            case "spirit_serpent", "spirit_leviathan" -> 0.8;
            default -> 1.6;
        };
        return h * p.m.scale();
    }

    // ------------------------------------------------------------ 마법책 평타 (RpgCombat.basicKind · basicOverride — Slash.once)

    /** 휘두름: 1틱 뒤 쏨 (같은 틱의 공격 패킷이 때린 몹을 대상으로) */
    static boolean fire(ServerPlayer sp, Weapon w, LivingEntity primary) {
        State st = of(sp);
        long now = Tasks.now();
        if (st.pending != null && st.pending.tick == now) {
            if (primary != null) st.pending.primary = primary;
            return true;
        }
        Pending p = new Pending(w, primary, now);
        st.pending = p;
        String life = RuneKit.lifeToken(sp);
        Tasks.later(1, () -> {
            if (st.pending != p) return;
            st.pending = null;
            if (!RuneKit.sameLife(sp, life) || sp.isRemoved() || sp.isDeadOrDying()) return;
            Weapon held = RpgCombat.weaponOf(sp.getMainHandItem());
            if (held == null || !held.id().equals(p.w.id())) return;
            SpiritForm.interrupt(sp); // 스킬 뒤 남은 변신은 평타를 쓰면 바로 풀림 (책을 펼친 사람으로)
            Jobs.Job j = JobSystem.job(sp);
            if (brawler(j)) SpiritbrawlerSkills.basic(sp, j, held, p.primary, life);
            else bolt(sp, held, p.primary, life);
        });
        return true;
    }

    /** 책 (손 위에 떠 있는 자리) */
    static Vec3 book(ServerPlayer sp) {
        RuneKit.Hand h = RuneKit.handOf(sp);
        return V.up(V.add(h.hand(), h.f(), 0.3), 0.22);
    }

    /** 평타 대상: 눌러서 때린 몹 (사거리 + 1.5 안) → 조준 · 조준 보정 (없으면 null) */
    static LivingEntity aim(ServerPlayer sp, LivingEntity primary, double range) {
        if (primary != null && primary.isAlive() && !primary.isRemoved() && primary.level() == sp.level() && Kit.canHit(sp, primary)
                && Kit.bodyPoint(primary).distanceTo(sp.getEyePosition()) <= range + 1.5) return primary;
        RpgCombat.Aim a = RpgCombat.aimTarget(sp, range, tome("aimAssist", 8));
        return a.target() != null && Kit.canHit(sp, a.target()) ? a.target() : null;
    }

    /** 이 사람이 든 무기의 평타 색 {겉, 속} (없으면 정령의 민트빛) */
    static double[][] paint(ServerPlayer sp, Weapon w) {
        SlashColors.Paint p = mmorpg.fabric.Slash.paintOf(sp, w);
        return p != null ? new double[][] {p.glow(), p.core()} : new double[][] {{0.42, 0.95, 0.84}, {0.9, 1.0, 0.96}};
    }

    /** 정령 탄 한 발: 책에서 대상의 몸으로 — 닿으면 평타 한 번 · 없으면 사거리 끝 (막힌 곳) 에서 흩어짐 */
    static void bolt(ServerPlayer sp, Weapon w, LivingEntity primary, String life) {
        ServerLevel level = sp.level();
        double range = tome("range", 12);
        double speed = Math.max(5, tome("speed", 36));
        LivingEntity e = aim(sp, primary, range);
        Vec3 from = book(sp);
        Vec3 to;
        if (e != null) to = Kit.bodyPoint(e);
        else {
            Vec3 look = sp.getViewVector(1F);
            to = V.add(sp.getEyePosition(), look, Math.max(1.5, Kit.rayDist(level, sp.getEyePosition(), look, range) - 0.2));
        }
        double dist = V.len(V.sub(to, from));
        int ticks = Math.max(1, (int) Math.round(dist / speed * 20));
        double[][] c = paint(sp, w);
        // 탄 = 굵은 빛 꼬리 + 흰 속 줄기 (무기 색 — 칠한 그림은 색을 바꿀 수 없어 물들이는 판으로)
        PhantomArcher.trail2d(level, from, to, dist / speed, 0.5, c[0], c[1]);
        PhantomArcher.trail2d(level, from, to, dist / speed, 0.2, c[1], new double[] {1, 1, 1});
        PhantomArcher.spark2d(level, from, 0.42, c[0], c[1]);
        SkillFx.play(level, "item.book.page_turn", from, 1.5 + Kit.rand() * 0.2, 0.55);
        SkillFx.play(level, "block.amethyst_block.chime", from, 1.5 + Kit.rand() * 0.25, 0.4);
        RuneKit.later(ticks, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            if (e != null && e.isAlive() && !e.isRemoved() && e.level() == level && Kit.canHit(sp, e)) {
                Vec3 at = Kit.bodyPoint(e);
                RpgCombat.castHit(sp, e, w, 1.0);
                land(level, at, 1.0 + Kit.bodyPad(e) * 0.4, c);
            } else land(level, to, 0.55, c);
        });
    }

    /** 탄이 닿음: 작은 섬광 (무기 색) */
    private static void land(ServerLevel level, Vec3 at, double size, double[][] c) {
        if (!RuneKit.fxQuota("tomeHit", 8)) return;
        PhantomArcher.spark2d(level, at, size, c[0], c[1]);
        SkillFx.play(level, "block.amethyst_cluster.hit", at, 1.5, 0.4);
    }

    // ------------------------------------------------------------ 정령을 부름 · 곁에 둠

    /** 정령의 몹 키 (high = 고위 정령 — 각성이 부르고 반전이 변하는 몸 · 아니면 중위 정령) */
    static String key(String el, boolean high) {
        return switch (el) {
            case SpiritFx.WATER -> high ? "spirit_leviathan" : "spirit_serpent";
            case SpiritFx.THUNDER -> high ? "spirit_thunderbird" : "spirit_bird";
            case SpiritFx.ICE -> high ? "spirit_elk" : "spirit_stag";
            case SpiritFx.ROCK -> "spirit_bear";
            default -> high ? "spirit_fox3" : "spirit_fox";
        };
    }

    /**
     * 스킬이 부리는 정령 (at = 발 · face 를 봄 · 크기 scale · life 틱 뒤 스스로 사라짐): 같은 속성의 정령이 곁에 있으면 그 정령이 나가 싸우는 것 — 곁에서 떠남. 나타나는 동작은
     * 겹 (rise) 으로 틀어 달리기 · 공격과 함께. 못 세우면 null
     */
    static RuneMob call(ServerPlayer sp, String key, String el, Vec3 at, Vec3 face, double scale, int life) {
        State st = of(sp);
        for (Iterator<Pal> it = st.pals.iterator(); it.hasNext(); ) {
            Pal p = it.next();
            if (!p.el.equals(el)) continue;
            it.remove();
            if (p.m.alive()) p.m.leave("vanish", 6);
        }
        RuneMob m = RuneMob.spawn("rpg:" + key, sp.level(), at, face, life, scale, true);
        if (m != null) m.layer("rise", "summon");
        return m;
    }

    /** 스킬을 마친 정령이 작아져 곁에 남음 (1차는 하나 — 먼저 있던 정령은 떠남 · 각성은 서로 다른 셋 — 넘치면 가장 오래된 것이 떠남). 직업이 바뀌었으면 흩어짐 */
    static void stay(ServerPlayer sp, String el, String key, RuneMob m, String life) {
        if (m == null || !m.alive()) return;
        Jobs.Job j = JobSystem.job(sp);
        if (!caller(j) || !RuneKit.sameLife(sp, life) || sp.isRemoved() || m.level() != sp.level()) {
            SpiritFx.vanish(m.level(), el, m.pos(), 1.2 * m.scale());
            m.leave("vanish", 9);
            return;
        }
        State st = of(sp);
        int max = EL.equals(j.id()) ? Math.max(1, j.trait() == null ? 3 : j.trait().max()) : 1;
        st.pals.removeIf(p -> !p.m.alive());
        for (Iterator<Pal> it = st.pals.iterator(); it.hasNext(); ) {
            Pal p = it.next();
            if (!p.el.equals(el)) continue;
            it.remove();
            drop(p, true);
        }
        while (st.pals.size() >= max) drop(st.pals.remove(0), true);
        int stay = Math.max(20, (int) trait(j, "stay", 160));
        m.live(stay + 60);
        m.still();
        Pal p = new Pal(el, key, m, life);
        p.until = Tasks.now() + stay;
        boolean[] used = new boolean[SLOTS.length];
        for (Pal q : st.pals) used[q.slot] = true;
        for (int i = 0; i < used.length; i++) {
            if (!used[i]) {
                p.slot = i;
                break;
            }
        }
        st.pals.add(p);
        m.calm(true);
        double from = m.scale();
        double to = PET.getOrDefault(key, 0.55);
        int n = 7;
        for (int i = 1; i <= n; i++) {
            double u = i / (double) n;
            double s = from + (to - from) * (1 - (1 - u) * (1 - u));
            Tasks.later(i, () -> {
                if (m.alive()) m.size(s);
            });
        }
        SpiritFx.vanish(sp.level(), el, m.pos(), 1.4 * to);
        m.follow(() -> spot(sp, p), () -> heading(sp, p), 0.2, stay + 60);
        JobTraits.sendGauge(sp, false);
    }

    /** 곁의 자리 */
    private static Vec3 spot(ServerPlayer sp, Pal p) {
        Vec3 f = Kit.facingOf(sp);
        Vec3 r = V.rightOf(f);
        double[] o = SLOTS[p.slot];
        Vec3 at = V.add(V.add(sp.position(), r, o[0]), f, o[1]);
        double bob = Math.sin((Tasks.now() + p.slot * 13) * 0.16);
        return switch (p.key) {
            case "spirit_bird", "spirit_thunderbird" -> V.up(V.add(V.add(at, r, Math.signum(o[0]) * 0.45), f, 0.5), 1.45 + bob * 0.12); // 날갯짓이 1인칭 눈앞을 덮지 않게 조금 더 옆 · 앞
            case "spirit_serpent", "spirit_leviathan" -> V.up(V.add(at, f, -1.1), 0.85 + bob * 0.1);
            default -> SpiritFx.ground(sp.level(), at);
        };
    }

    /** 곁의 정령이 볼 쪽: 움직이는 동안은 가는 쪽 · 서 있으면 주인이 보는 쪽 */
    private static Vec3 heading(ServerPlayer sp, Pal p) {
        Vec3 now = p.m.pos();
        Vec3 d = p.last == null ? Vec3.ZERO : V.sub(now, p.last);
        p.last = now;
        double sp2 = Math.hypot(d.x, d.z);
        if (sp2 > 0.09) {
            p.still = 0;
            walk(p, true);
            return new Vec3(d.x, 0, d.z);
        }
        if (++p.still > 4) walk(p, false);
        return Kit.facingOf(sp);
    }

    /** 걸음 동작 (달리는 동안만 — 공격 동작은 끝까지) */
    private static void walk(Pal p, boolean on) {
        if (Tasks.now() < p.acting) return;
        String want = switch (p.key) {
            case "spirit_bird", "spirit_thunderbird" -> "fly"; // 늘 날갯짓
            case "spirit_serpent", "spirit_leviathan" -> on ? "swim" : "";
            case "spirit_stag", "spirit_elk" -> on ? "gallop" : "";
            case "spirit_bear" -> on ? "walk" : "";
            default -> on ? "run" : "";
        };
        if (want.equals(p.loop)) return;
        p.loop = want;
        if (want.isEmpty()) p.m.still();
        else p.m.hold(want);
    }

    /** 곁의 정령의 공격 동작 (틱 수만큼 걸음으로 덮지 않음) */
    private static void act(Pal p) {
        String a = switch (p.key) {
            case "spirit_bird", "spirit_thunderbird" -> "cry";
            case "spirit_stag", "spirit_elk" -> "gore";
            case "spirit_bear" -> "swipe";
            case "spirit_serpent", "spirit_leviathan" -> "";
            default -> "whip";
        };
        if (a.isEmpty()) return;
        p.acting = Tasks.now() + 12;
        p.loop = "";
        p.m.anim(a);
    }

    // ------------------------------------------------------------ 곁의 정령이 거듦 (마법책 평타가 맞음)

    private static void onWeaponHit(ServerPlayer sp, LivingEntity victim, Weapon w, RpgCombat.WeaponBonus bonus) {
        if (sp == null || victim == null || w == null || !TOME.equals(w.type()) || RpgCombat.bonusHitting()) return;
        Jobs.Job j = JobSystem.job(sp);
        if (!caller(j)) return;
        State st = STATES.get(sp.getUUID());
        if (st == null || st.pals.isEmpty()) return;
        long now = Tasks.now();
        if (now < st.assistAt) return;
        List<Pal> live = new ArrayList<>();
        for (Pal p : st.pals) if (p.m.alive()) live.add(p);
        if (live.isEmpty()) return;
        st.assistAt = now + Math.max(4, (int) trait(j, "every", 16));
        assist(sp, j, live.get(Math.floorMod(st.turn++, live.size())), victim);
    }

    /** 곁의 정령 하나가 e 에게 제 속성 탄을 쏨 (위력 × assist) */
    private static void assist(ServerPlayer sp, Jobs.Job j, Pal p, LivingEntity e) {
        ServerLevel level = sp.level();
        double range = trait(j, "range", 14);
        if (p.m.pos().distanceTo(e.position()) > range + 4) return;
        act(p);
        String el = p.el;
        String life = p.life;
        double mult = trait(j, "assist", 0.35);
        double P = JobSystem.power(sp, j);
        Jobs.Job tj = SpiritFx.tint(j, el);
        RuneKit.later(4, () -> {
            if (!RuneKit.sameLife(sp, life) || !p.m.alive() || e.isRemoved() || !e.isAlive() || e.level() != level) return;
            Vec3 f = p.m.forward();
            Vec3 from = V.add(V.up(p.m.pos(), height(p) * 0.75), f, 0.5 * p.m.scale());
            Vec3 to = Kit.bodyPoint(e);
            int fly = Math.max(1, (int) Math.round(V.len(V.sub(to, from)) / 24 * 20));
            SpiritFx.shot(level, el, from, to, fly, 0.3);
            SpiritFx.shotSound(level, el, from);
            RuneKit.later(fly, () -> {
                if (!RuneKit.sameLife(sp, life) || e.isRemoved() || !e.isAlive()) return;
                PhantomFx.flash(level, SpiritFx.lib(el), Kit.bodyPoint(e), 1.1);
                if (PASSIVE.contains(sp.getUUID())) return;
                free(sp, e, tj, el, P, mult, false);
            });
        });
    }

    /** 정령의 덤 타격 (탄 · 공명): 그 속성의 원소를 묻히며 직업 피해 한 번 — 몹 무적 시간 · 다른 스킬의 차례를 바꾸지 않음 */
    static double free(ServerPlayer sp, LivingEntity e, Jobs.Job tj, String el, double P, double mult, boolean big) {
        double[] out = {0};
        ElementSystem.with(el, P, true, () -> out[0] = Kit.iframeFree(sp, e, () -> JobKit.hit(sp, e, tj, P, mult, true, big)));
        return out[0];
    }

    // ------------------------------------------------------------ 공명 (엘리멘탈리스트)

    /**
     * 공명: 정령 셋이 모여 있으면 (그리고 칠 적이 있으면) 셋이 차례로 t 에게 날아가 터짐 (하나마다 위력 × resonance · 둘레 resonanceRadius 칸). t 가 null 이면 둘레 range 칸의
     * 가장 가까운 적. 터졌으면 true
     */
    static boolean resonate(ServerPlayer sp, Jobs.Job j, double P, LivingEntity t) {
        if (j == null || !EL.equals(j.id())) return false;
        State st = STATES.get(sp.getUUID());
        if (st == null) return false;
        st.pals.removeIf(p -> !p.m.alive());
        int max = Math.max(1, j.trait() == null ? 3 : j.trait().max());
        if (st.pals.size() < max) return false;
        double range = trait(j, "range", 14);
        if (t == null || !t.isAlive()) {
            List<LivingEntity> near = JobKit.near(sp, range, 1);
            if (near.isEmpty()) return false;
            t = near.get(0);
        }
        LivingEntity target = t;
        double mult = trait(j, "resonance", 1.0);
        double r = trait(j, "resonanceRadius", 2.5);
        List<Pal> pals = new ArrayList<>(st.pals);
        st.pals.clear();
        ServerLevel level = sp.level();
        SkillFx.play(level, "block.beacon.power_select", sp.position(), 1.6, 0.7);
        SkillFx.play(level, "block.amethyst_block.resonate", sp.position(), 1.2, 1.2);
        for (int i = 0; i < pals.size(); i++) {
            Pal p = pals.get(i);
            int at = i * 4;
            int fly = 7;
            Vec3[] last = {target.position()};
            Jobs.Job tj = SpiritFx.tint(j, p.el);
            RuneKit.later(at, () -> {
                if (!p.m.alive()) return;
                p.m.calm(false);
                p.acting = Tasks.now() + 40;
                p.m.size(p.m.scale() * 1.5);
                p.m.hold(switch (p.key) {
                    case "spirit_bird", "spirit_thunderbird" -> "glide";
                    case "spirit_serpent", "spirit_leviathan" -> "swim";
                    case "spirit_stag", "spirit_elk" -> "gallop";
                    case "spirit_bear" -> "walk";
                    default -> "run";
                });
                p.m.moveTo(() -> {
                    if (target.isAlive() && !target.isRemoved()) last[0] = target.position();
                    return last[0];
                }, fly, 1.3, RuneMob.IN, true);
                for (int k = 1; k < fly; k += 2) {
                    RuneKit.later(k, () -> {
                        if (p.m.alive()) SpiritFx.trail(level, p.el, p.m.pos(), height(p));
                    });
                }
            });
            RuneKit.later(at + fly, () -> {
                Vec3 g = SpiritFx.ground(level, last[0]);
                p.m.discard();
                if (!RuneKit.sameLife(sp, p.life)) return;
                SpiritFx.boom(level, p.el, g, r);
                if (PASSIVE.contains(sp.getUUID())) return;
                for (LivingEntity e : Kit.around(sp, g, r, 3)) {
                    if (free(sp, e, tj, p.el, P, mult, false) > 0) SpiritFx.hit(sp, e, tj, p.el, 1.2);
                }
            });
        }
        JobTraits.sendGauge(sp, false);
        return true;
    }

    // ------------------------------------------------------------ 동화 (스피릿 브롤러)

    /** 직업 스킬을 씀 (속성 el): 지난번과 다른 속성이면 동화 +1 — ticks 틱 동안 변신 (받는 피해 − guard) */
    static void sync(ServerPlayer sp, Jobs.Job j, String el, int ticks) {
        if (!brawler(j)) return;
        State st = of(sp);
        long now = Tasks.now();
        if (st.syncUntil <= now) st.sync = 0;
        int max = Math.max(1, j.trait() == null ? 5 : j.trait().max());
        if (!el.equals(st.lastEl)) st.sync = Math.min(max, st.sync + 1);
        st.lastEl = el;
        st.syncUntil = now + Math.max(1, (int) trait(j, "window", 160));
        st.guardUntil = Math.max(st.guardUntil, now + ticks);
        RpgCombat.setSteadfast(sp, ticks);
        JobTraits.sendGauge(sp, false);
    }

    /** 지금 동화 */
    public static int syncOf(ServerPlayer sp) {
        State st = STATES.get(sp.getUUID());
        return st == null || st.syncUntil <= Tasks.now() ? 0 : st.sync;
    }

    private static double syncMult(ServerPlayer sp) {
        int n = sp == null ? 0 : syncOf(sp);
        if (n <= 0) return 1;
        Jobs.Job j = JobSystem.job(sp);
        return brawler(j) ? 1 + n * trait(j, "per", 0.05) : 1;
    }

    /** RpgHealth.sourceReduce: 정령으로 변한 동안 guard */
    private static double formGuard(ServerPlayer sp) {
        State st = STATES.get(sp.getUUID());
        if (st == null || st.guardUntil <= Tasks.now()) return 0;
        Jobs.Job j = JobSystem.job(sp);
        return brawler(j) ? trait(j, "guard", 0.3) : 0;
    }

    // ------------------------------------------------------------ 틱 · 게이지 · 시험

    /** JobTraits 틱 (4틱마다): 끝난 정령이 떠남 · 너무 멀면 곁으로 */
    static void tick(ServerPlayer sp, Jobs.Job j, long now) {
        State st = STATES.get(sp.getUUID());
        if (st == null || st.pals.isEmpty()) return;
        boolean ok = caller(j) && !sp.isSpectator();
        for (Iterator<Pal> it = st.pals.iterator(); it.hasNext(); ) {
            Pal p = it.next();
            if (!p.m.alive() || p.m.level() != sp.level()) {
                it.remove();
                p.m.discard();
                continue;
            }
            if (!ok || now >= p.until) {
                it.remove();
                drop(p, true);
                continue;
            }
            Vec3 want = spot(sp, p);
            if (p.m.pos().distanceTo(want) > FAR) {
                p.m.place(want);
                p.last = null;
                p.m.follow(() -> spot(sp, p), () -> heading(sp, p), 0.2, (int) Math.max(1, p.until - now + 60));
            }
        }
    }

    static int gaugeValue(ServerPlayer sp, Jobs.Job j) {
        if (brawler(j)) return syncOf(sp);
        State st = STATES.get(sp.getUUID());
        if (st == null) return 0;
        long now = Tasks.now();
        int n = 0;
        long left = 0;
        for (Pal p : st.pals) {
            if (!p.m.alive() || p.until <= now) continue;
            n++;
            left = Math.max(left, p.until - now);
        }
        return EL.equals(j.id()) ? n : (int) Math.ceil(left / 20.0);
    }

    /** 시험: 곁의 정령의 속성들 (먼저 온 차례) */
    public static List<String> pals(ServerPlayer sp) {
        State st = STATES.get(sp.getUUID());
        List<String> out = new ArrayList<>();
        if (st != null) for (Pal p : st.pals) if (p.m.alive()) out.add(p.el);
        return out;
    }

    /** 시험: 지금 변신한 몸의 속성 (스피릿 브롤러 — 사람이면 "") */
    public static String formOf(ServerPlayer sp) {
        return SpiritForm.element(sp);
    }

    /** 시험: 곁의 정령의 자리 */
    public static List<Vec3> palSpots(ServerPlayer sp) {
        State st = STATES.get(sp.getUUID());
        List<Vec3> out = new ArrayList<>();
        if (st != null) for (Pal p : st.pals) if (p.m.alive()) out.add(p.m.pos());
        return out;
    }
}
