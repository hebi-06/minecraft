package mmorpg.fabric.job;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import mmorpg.core.Combat;
import mmorpg.core.Jobs;
import mmorpg.core.Weapon;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.skill.Taunts;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-11-06 2차 직업 — 수호기사 2차의 특성 (다시 — 사용자 "레인보우 컨셉이 개짜치고 반전도 이렇다할 멋이 없음" → 고른 것: 푸른 불사조 · 타락한 흑기사. 서버 — jobs.json
 * advance, 피닉스 가드의 반격 게이지는 JobTraits4 의 수호기사 줄기):
 * <ul>
 * <li>2026-11-28 이그드라실 워든 「뿌리 내림」 (피닉스 가드 자리 — 사용자 "전사 각성과 수호기사 각성을 추가할거임", 고른 컨셉 "막을 때 뿌리가 내려 밀려나지 않고 막은 피해
 * 일부가 아군 회복"): 수호기사와 같이 막은 피해 → 반격 게이지 (JobTraits4) + 막을 때 발밑에 뿌리가 내려 밀려나지 않음 (RpgCombat.setSteadfast) · 막은 피해 × sap 이
 * 수액이 되어 둘레 sapRadius 칸에서 체력 비율이 가장 낮은 아군 (나 포함) 을 회복 (RpgHealth.blockHook). 바크 아머 (태세): 받는 피해 − cut (RpgHealth.sourceReduce) ·
 * 밀려나지 않음 · 맞거나 막을 때마다 (every 틱에 한 번) 껍질에서 가시가 돋아 둘레 radius 칸 적에게 위력 × thorn (반격 게이지는 쓰지 않음) · 수액 × sap</li>
 * <li>다크 나이트 「탐식」 (1차와 거꾸로 — 막아 지키던 방패가 굶주린 아가리가 되어 적을 먹어 치움): 직업 스킬로 물어뜯을 때마다 적 하나당 굶주림 + bite (방패 평타 + basic ·
 * 최대 100 · keep 틱 동안 물지 못하면 1초에 decay 씩 줄어듦) → 가득이면 다음에 무는 적을 통째로 삼킴 (그 적 최대 체력 × devour (위력 × devourCap 까지) 를 고정 피해로 더함
 * — {@link #devourTake} · 내 최대 체력 × heal 회복 · 굶주림 0). 언홀리 프렌지 (태세): 방패 평타가 물어뜯기 (평타 + 위력 × bite — RpgCombat.addWeaponBonusHook) · 공격
 * 속도 + speed (RpgCombat.attackSpeed) · 굶주림 × hunger. 게이지 = 굶주림</li>
 * </ul>
 */
public final class JobTraits15 {
    private JobTraits15() {}

    /** 2026-11-28 이그드라실 워든 (피닉스 가드 자리 — 수호기사 줄기의 반격 게이지 · 막음 걸이를 이어 씀) */
    static final String PH = "yggwarden";
    static final String DK = "darkknight";
    static final String BARK_SKILL = "yggwarden_bark";
    static final String FRENZY = "darkknight_frenzy";
    /** 언홀리 프렌지 평타의 더한 몫 구분 (WeaponBonus.parts) */
    static final String KEY_FRENZY = "job_dk_frenzy";

    /** 이그드라실 워든: 이끼 초록 · 꽃빛 · 나무껍질 · 수액 (옅은 연둣빛) */
    static final double[] MOSS = {0.46, 0.86, 0.36};
    static final double[] BLOSSOM = {1.0, 0.8, 0.88};
    static final double[] BARK = {0.42, 0.28, 0.16};
    static final double[] SAP = {0.74, 1.0, 0.58};
    /** 다크 나이트: 심연 (검은 빛 — 그림의 빛 칸) · 핏빛 (그림의 심지 칸) · 붉은 빛 · 그 속 */
    static final double[] VOID = {0.16, 0.03, 0.06};
    static final double[] BLOOD = {1.0, 0.22, 0.28};
    static final double[] CRIMSON = {0.9, 0.12, 0.2};
    static final double[] CRIMSON_CORE = {1.0, 0.62, 0.6};

    static final class State {
        /** 이그드라실 워든: 바크 아머 가시가 마지막으로 돋은 틱 · 시험 — 수액이 회복한 합 · 아군마다 꽃잎 연출 틱 · 발밑 뿌리 연출 틱 */
        long burstAt = -9999;
        double sapGiven;
        final Map<UUID, Long> sapFx = new HashMap<>();
        long rootFx = -9999;
        /** 다크 나이트: 굶주림 (0 ~ 100) · 마지막으로 문 틱 · 마지막으로 줄어든 틱 · 시험 — 삼킨 수 */
        double hunger;
        long lastBite = -9999;
        long lastDecay = -9999;
        int devoured;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    static void init() {
        // 바크 아머: 받는 피해 − cut (다른 감소와 큰 쪽)
        java.util.function.ToDoubleBiFunction<ServerPlayer, DamageSource> sr = RpgHealth.sourceReduce;
        RpgHealth.sourceReduce = (p, src) -> Math.max(sr.applyAsDouble(p, src), barkCut(p));
        // 막음: 뿌리 내림 (밀려나지 않음 · 수액) · 바크 아머 가시
        RpgHealth.BlockHook bh = RpgHealth.blockHook;
        RpgHealth.blockHook = (p, src, a) -> {
            bh.blocked(p, src, a);
            onBlocked(p, src, a);
        };
        // 받은 피해 (보호막 앞): 바크 아머 가시
        RpgHealth.TakenHook th = RpgHealth.takenHook;
        RpgHealth.takenHook = (p, src, a) -> {
            th.taken(p, src, a);
            onTaken(p, src, a);
        };
        // 다크 나이트: 방패 평타 (굶주림 · 프렌지 물어뜯기) · 프렌지 공격 속도
        RpgCombat.addWeaponBonusHook(JobTraits15::frenzyBonus);
        RpgCombat.addWeaponHitHook(JobTraits15::onWeaponHit);
        java.util.function.ToDoubleFunction<ServerPlayer> as = RpgCombat.attackSpeed;
        RpgCombat.attackSpeed = p -> as.applyAsDouble(p) * frenzySpeed(p);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATES.clear());
    }

    static Jobs.Job jobIf(ServerPlayer sp, String id) {
        Jobs.Job j = JobSystem.job(sp);
        return j != null && id.equals(j.id()) ? j : null;
    }

    static double trait(Jobs.Job j, String key, double fallback) {
        return j == null || j.trait() == null ? fallback : j.trait().def().numOr(key, fallback);
    }

    private static State of(ServerPlayer sp) {
        return STATES.computeIfAbsent(sp.getUUID(), k -> new State());
    }

    static void reset(ServerPlayer sp) {
        STATES.remove(sp.getUUID());
    }

    static void forget(UUID id) {
        STATES.remove(id);
    }

    /** 죽음 · 차원 이동: 굶주림이 사라짐 */
    static void lifeEnded(UUID id) {
        State st = STATES.get(id);
        if (st != null) st.hunger = 0;
    }

    /** 영상 · 시험: 남은 굶주림 · 불꽃 틱을 지움 (스킬마다 따로 보이게) */
    public static void testClear(ServerPlayer p) {
        STATES.remove(p.getUUID());
    }

    static Vec3 chest(Entity p) {
        return V.up(p.position(), p.getBbHeight() * 0.62);
    }

    /** 도발 (스킬이 부름): ticks 동안 그 적이 나를 노림 (Taunts.tauntFor — 머리 위 "도발") */
    static void taunt(ServerPlayer sp, LivingEntity e, int ticks) {
        if (e == null || e.isRemoved() || !e.isAlive() || ticks <= 0) return;
        Taunts.tauntFor(sp, e, ticks, true);
    }

    // ------------------------------------------------------------ 이그드라실 워든 — 뿌리 내림 · 바크 아머

    private static double barkCut(ServerPlayer p) {
        if (!JobTraits.stanceOn(p, BARK_SKILL)) return 0;
        Jobs.Job j = jobIf(p, PH);
        Jobs.Skill k = j == null ? null : j.skill(BARK_SKILL);
        return k == null ? 0 : k.num("cut", 0.25);
    }

    /** 막음 (피해 앞): 뿌리 내림 — 이 피해에 밀려나지 않음 · 발밑에 뿌리 · 수액 (다음 틱 — 지금 회복하면 이 피해 앞이라 막은 몫이 겹침) · 바크 아머 가시 */
    private static void onBlocked(ServerPlayer p, DamageSource src, double a) {
        if (!(a > 0)) return;
        Jobs.Job j = jobIf(p, PH);
        if (j == null) return;
        RpgCombat.setSteadfast(p, 4);
        rootFx(p, j);
        barkThorns(p, j);
        double give = a * trait(j, "sap", 0.25);
        if (JobTraits.stanceOn(p, BARK_SKILL)) {
            Jobs.Skill k = j.skill(BARK_SKILL);
            give *= k == null ? 2 : k.num("sap", 2);
        }
        double g = give;
        RuneKit.later(1, () -> {
            if (!p.isRemoved() && p.isAlive()) sapGive(p, j, g);
        });
    }

    private static void onTaken(ServerPlayer p, DamageSource src, double a) {
        if (!(a > 0)) return;
        Jobs.Job j = jobIf(p, PH);
        if (j != null) barkThorns(p, j);
    }

    /** 둘레 r 칸에서 체력 비율이 가장 낮은 아군 (나 포함 — 같으면 나) */
    static ServerPlayer lowest(ServerPlayer sp, double r) {
        ServerPlayer best = sp;
        double low = sp.getHealth() / Math.max(1e-3, sp.getMaxHealth());
        for (ServerPlayer o : JobTraits4.allies(sp, sp.position(), r)) {
            if (o == sp || o.isDeadOrDying()) continue;
            double q = o.getHealth() / Math.max(1e-3, o.getMaxHealth());
            if (q < low - 1e-6) {
                low = q;
                best = o;
            }
        }
        return best;
    }

    /** 막을 때 발밑에 뿌리가 내림 (8틱에 한 번): 작은 3D 세계수 뿌리 셋이 방패 앞 땅을 움켜쥐었다 가라앉음 · 흙먼지 */
    private static void rootFx(ServerPlayer sp, Jobs.Job j) {
        State st = of(sp);
        long now = Tasks.now();
        if (now - st.rootFx < 8) return;
        st.rootFx = now;
        ServerLevel level = sp.level();
        Vec3 f = Kit.facingOf(sp);
        Vec3 c = sp.position();
        for (int i = 0; i < 3; i++) {
            double a = Math.toRadians(-50 + 50 * i);
            Vec3 out = V.add(V.scale(f, Math.cos(a)), V.rightOf(f), Math.sin(a));
            Vec3 g = EarthFx.ground(level, V.add(c, out, 0.55));
            WardenSkills.root(level, g, V.unit(V.add(V.UP, out, 0.9)), V.scale(out, -1), 0.28, 2, 6, 4, null);
        }
        JobFx.dirt(level, c, j, 4, 2, EarthFx.DUST);
        SkillFx.play(level, "block.rooted_dirt.break", c, 0.8, 0.7);
    }

    /**
     * 뿌리 내림의 수액: give 만큼 둘레 sapRadius 칸에서 체력 비율이 가장 낮은 아군 (나 포함) 을 회복 (숫자) — 방패에서 그 아군에게 꽃잎이 날아가 꽃이 핌 (나면 가슴 앞의 작은
     * 꽃 · 꽃잎)
     */
    private static void sapGive(ServerPlayer sp, Jobs.Job j, double give) {
        ServerPlayer o = lowest(sp, trait(j, "sapRadius", 8));
        int prevActor = Tasks.actor(sp.getId()); // 2026-12-03 파티 기여도: 수액 회복은 이 사람의 것
        double got;
        try {
            got = JobTraits4.heal(o, give);
        } finally {
            Tasks.actor(prevActor);
        }
        if (!(got > 0.01)) return;
        State st = of(sp);
        st.sapGiven += got;
        long now = Tasks.now();
        Long last = st.sapFx.get(o.getUUID());
        if (last != null && now - last < 6) return;
        st.sapFx.put(o.getUUID(), now);
        ServerLevel level = sp.level();
        RuneKit.Hand h = RuneKit.handOf(sp);
        Vec3 from = V.up(V.add(h.hand(), h.f(), 0.4), 0.25);
        if (o == sp) {
            JobFx14.bloom(level, V.add(chest(sp), Kit.facingOf(sp), 0.5), 0.45, 2, 4, 0.5, false, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp), "alpha", 0.9), MOSS,
                    BLOSSOM);
            JobFx.petals(level, chest(sp), 4, 1.2, 0.16, j, 0.6, JobFx.hide1p(sp));
            SkillFx.sparks(level, from, SAP, 5, 2.2);
        } else {
            // 방패에서 아군에게 날아가는 꽃잎 줄기 (0.3 ~ 0.6초) · 옅은 수액 줄 → 아군 가슴에 꽃이 핌
            Vec3 to = chest(o);
            Vec3 d = V.sub(to, from);
            double len = V.len(d);
            double go = Math.max(0.3, Math.min(0.6, len / 10));
            if (len > 0.3) {
                for (int i = 0; i < 4; i++) JobFx.petal(level, V.add(from, V.unit(d), i * 0.3), V.unit(d), len / go, 0.18, j, go + 0.1, Opt.empty());
                JobFx.line(level, from, to, SAP, BLOSSOM, go + 0.15, Opt.of("alpha", 0.5, "fade", 0.4));
            }
            RuneKit.later(Math.max(1, (int) Math.round(go * 20)), () -> {
                if (o.isRemoved()) return;
                JobFx14.bloom(o.level(), chest(o), 0.5, 2, 4, 0.5, false, Opt.of("vel", RuneKit.bodyVel(o), "alpha", 0.9), MOSS, BLOSSOM);
                JobFx.healCross(o.level(), V.up(o.position(), 2.1), 0.3, MOSS, BLOSSOM, 0.6, Opt.empty());
            });
        }
        if (RuneKit.fxQuota("jobSap" + sp.getId(), 1)) SkillFx.play(level, "block.azalea_leaves.break", sp.position(), 1.2, 0.9);
    }

    /** 시험: 뿌리 내림의 수액이 회복한 합 */
    public static double sapGiven(ServerPlayer sp) {
        State st = STATES.get(sp.getUUID());
        return st == null ? 0 : st.sapGiven;
    }

    /** 바크 아머: 맞거나 막을 때마다 (every 틱에 한 번) 껍질에서 가시가 돋아 둘레 radius 칸 적에게 위력 × thorn (반격 게이지는 쓰지 않음) */
    private static void barkThorns(ServerPlayer sp, Jobs.Job j) {
        if (!JobTraits.stanceOn(sp, BARK_SKILL)) return;
        Jobs.Skill k = j.skill(BARK_SKILL);
        if (k == null) return;
        State st = of(sp);
        long now = Tasks.now();
        if (now - st.burstAt < (long) k.num("every", 10)) return;
        st.burstAt = now;
        double P = JobSystem.power(sp, j);
        double r = k.num("radius", 3);
        ServerLevel level = sp.level();
        Vec3 c = sp.position();
        Vec3 g = EarthFx.ground(level, c);
        // 껍질에서 돋는 가시: 몸 둘레로 짧은 3D 뿌리 가시 여섯이 바깥으로 찌름 · 가시 고리 · 이끼 불티
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3 + Kit.rand() * 0.4;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
            WardenSkills.root(level, V.add(V.up(c, 0.5), out, 0.35), V.unit(V.add(out, V.UP, 0.25)), V.UP, 0.32, 2, 4, 3, null);
        }
        JobFx15.halo(level, V.up(g, 0.06), r, 0.4, Opt.of("alpha", 0.85), MOSS, BLOSSOM);
        JobFx.burst(level, V.up(c, 1.1), 1.4, MOSS, BLOSSOM, 0.26, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp)));
        SkillFx.play(level, "block.sweet_berry_bush.break", c, 0.8, 0.9);
        for (LivingEntity e : Kit.around(sp, c, r, 3)) {
            if (!e.isAlive() || e.isRemoved()) continue;
            quietHit(sp, e, j, P, k.num("thorn", 0.4));
            if (e.level() instanceof ServerLevel el) JobFx.burst(el, Kit.bodyPoint(e), 0.7 + Kit.bodyPad(e) * 0.3, MOSS, BLOSSOM, 0.25, Opt.of("vel", RuneKit.entVel(e)));
        }
    }

    /** 반격 게이지를 쓰지 않는 직업 피해 한 번 (이그니션 불꽃 — 지금 바로 · 무적 시간이면 버림) */
    static boolean quiet;

    private static void quietHit(ServerPlayer sp, LivingEntity e, Jobs.Job j, double P, double mult) {
        quiet = true;
        try {
            JobKit.hit(sp, e, j, P, mult, true, false);
        } finally {
            quiet = false;
        }
    }

    // ------------------------------------------------------------ 다크 나이트 — 탐식

    /** 굶주림 (시험) */
    public static double hunger(ServerPlayer sp) {
        State st = STATES.get(sp.getUUID());
        return st == null ? 0 : st.hunger;
    }

    /** 시험용: 굶주림을 정함 */
    public static void setHunger(ServerPlayer sp, double v) {
        State st = of(sp);
        st.hunger = Math.max(0, Math.min(100, v));
        st.lastBite = Tasks.now();
        JobTraits.sendGauge(sp, false);
    }

    /** 시험: 통째로 삼킨 수 */
    public static int devoured(ServerPlayer sp) {
        State st = STATES.get(sp.getUUID());
        return st == null ? 0 : st.devoured;
    }

    private static double hungerMax(Jobs.Job j) {
        return j == null || j.trait() == null || j.trait().max() <= 0 ? 100 : j.trait().max();
    }

    /** 물어뜯음 (직업 스킬의 물기가 들어감 — 적 하나): 굶주림 + bite (프렌지면 × hunger) — 가득 차면 눈이 붉게 · 으르렁 */
    static void bite(ServerPlayer sp, Jobs.Job j, double amount) {
        if (j == null || !DK.equals(j.id()) || !(amount > 0)) return;
        State st = of(sp);
        double before = st.hunger;
        double mult = 1;
        if (JobTraits.stanceOn(sp, FRENZY)) {
            Jobs.Skill k = j.skill(FRENZY);
            mult = k == null ? 2 : k.num("hunger", 2);
        }
        double max = hungerMax(j);
        st.hunger = Math.min(max, st.hunger + amount * mult);
        st.lastBite = Tasks.now();
        if (before < max && st.hunger >= max - 1e-6) {
            ServerLevel level = sp.level();
            RuneKit.Hand h = RuneKit.handOf(sp);
            JobFx15.dmaw(level, V.up(V.add(h.hand(), h.f(), 0.45), 0.2), 0.42, 5, 3, 0.45, false, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp)), VOID, BLOOD);
            JobFx.eyeRing(sp, j, 2.4, 0.9, 0.4);
            SkillFx.play(level, "entity.wolf.growl", sp.position(), 0.5, 1.0);
            SkillFx.play(level, "entity.warden.heartbeat", sp.position(), 1.0, 1.0);
            JobSystem.note(sp, "§4탐식 §7— 굶주림이 가득 참 (다음에 무는 적을 통째로 삼킴)");
        }
        JobTraits.sendGauge(sp, false);
    }

    /** 스킬의 물기 한 번 (그 적 e — 피해가 들어간 뒤): 굶주림 + trait bite */
    static void bitSkill(ServerPlayer sp, Jobs.Job j) {
        bite(sp, j, trait(j, "bite", 12));
    }

    /**
     * 통째로 삼킴 (스킬의 물기가 나가기 전): 굶주림이 가득이면 굶주림 0 · 그 적 e 에 더할 고정 피해 (최대 체력 × devour — 위력 × devourCap 까지) — 아니면 0. 들어가면
     * {@link #devoured} (회복 · 그림)
     */
    static double devourTake(ServerPlayer sp, Jobs.Job j, LivingEntity e, double P) {
        if (j == null || !DK.equals(j.id()) || e == null) return 0;
        State st = STATES.get(sp.getUUID());
        if (st == null || st.hunger < hungerMax(j) - 1e-6) return 0;
        st.hunger = 0;
        JobTraits.sendGauge(sp, false);
        return Math.min(e.getMaxHealth() * trait(j, "devour", 0.08), P * trait(j, "devourCap", 6));
    }

    /** 삼킴이 들어감: 내 최대 체력 × heal 회복 · 그 적을 덮치는 큰 아가리 · 핏빛 · 글자 */
    static void devoured(ServerPlayer sp, Jobs.Job j, LivingEntity e, double flat) {
        State st = of(sp);
        st.devoured++;
        double healed = JobTraits4.heal(sp, RpgHealth.maxOf(sp) * trait(j, "heal", 0.06));
        if (e.level() instanceof ServerLevel el) {
            Vec3 b = Kit.bodyPoint(e);
            double pad = Kit.bodyPad(e);
            JobFx15.dmaw(el, V.add(b, V.flat(V.sub(sp.position(), e.position())), 0.25), 1.25 + pad * 0.6, 2, 4, 0.5, false, Opt.of("vel", RuneKit.entVel(e), "alpha",
                    1.0), VOID, BLOOD);
            JobFx.burst(el, b, 1.6 + pad * 0.5, CRIMSON, CRIMSON_CORE, 0.35, Opt.empty());
            SkillFx.sparks(el, b, BLOOD, 16, 5);
            SkillFx.play(el, "entity.ravager.attack", b, 0.6, 1.0);
            SkillFx.play(el, "entity.generic.eat", b, 0.5, 1.0);
        }
        ServerLevel level = sp.level();
        JobFx.burst(level, chest(sp), 1.0, CRIMSON, CRIMSON_CORE, 0.3, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp)));
        SkillFx.sparks(level, chest(sp), CRIMSON_CORE, 8, 2.5);
        JobSystem.note(sp, "§4탐식 §7— 통째로 삼킴 +" + Math.round(flat) + (healed >= 0.5 ? " · 회복 " + Math.round(healed) : "") + JobTraits14.priceNote(sp));
    }

    /** 언홀리 프렌지: 방패 평타가 물어뜯기 (평타 + 위력 × bite) */
    private static RpgCombat.Bonus frenzyBonus(ServerPlayer sp, LivingEntity victim, Weapon w) {
        if (w == null || victim == null || !"shield".equals(w.type()) || !JobTraits.stanceOn(sp, FRENZY)) return null;
        Jobs.Job j = jobIf(sp, DK);
        Jobs.Skill k = j == null ? null : j.skill(FRENZY);
        if (k == null) return null;
        double add = JobSystem.power(sp, j) * k.num("bite", 0.5) * mmorpg.fabric.stattree.StatTrees.atkMult(sp);
        return new RpgCombat.Bonus(add, "", KEY_FRENZY, DamageNumbers.Style.JOB, null, JobKit.grad(j));
    }

    private static double frenzySpeed(ServerPlayer p) {
        if (!JobTraits.stanceOn(p, FRENZY)) return 1;
        Jobs.Job j = jobIf(p, DK);
        Jobs.Skill k = j == null ? null : j.skill(FRENZY);
        return k == null ? 1 : 1 + k.num("speed", 0.2);
    }

    /** 무기로 맞힘: 다크 나이트 방패 평타 — 굶주림 + basic (프렌지면 물어뜯는 작은 아가리 · 핏빛) */
    private static void onWeaponHit(ServerPlayer sp, LivingEntity victim, Weapon w, RpgCombat.WeaponBonus bonus) {
        if (w == null || victim == null || !"shield".equals(w.type()) || !Combat.isMeleeWeapon(w)) return;
        Jobs.Job j = jobIf(sp, DK);
        if (j == null) return;
        bite(sp, j, trait(j, "basic", 4));
        boolean frenzy = false;
        if (bonus != null) for (RpgCombat.Bonus b : bonus.parts()) if (KEY_FRENZY.equals(b.key())) frenzy = true;
        if (!frenzy || !(victim.level() instanceof ServerLevel el)) return;
        Vec3 b = Kit.bodyPoint(victim);
        double pad = Kit.bodyPad(victim);
        JobFx15.dmaw(el, V.add(b, V.flat(V.sub(sp.position(), victim.position())), 0.2), 0.6 + pad * 0.3, 2, 3, 0.3, false, Opt.of("vel", RuneKit.entVel(victim)), VOID,
                BLOOD);
        SkillFx.sparks(el, b, BLOOD, 6, 3);
        if (RuneKit.fxQuota("jobFrenzy" + sp.getId(), 1)) SkillFx.play(el, "entity.wolf.growl", b, 1.4, 0.45);
    }

    // ------------------------------------------------------------ 틱 · 태세 연출 · 게이지

    /** 사람마다 (JobTraits 가 4틱마다): 굶주림이 줄어듦 · 가득 찬 방패의 핏빛 숨 */
    static void tick(ServerPlayer sp, Jobs.Job j, long now) {
        if (!j.id().equals(DK)) return;
        JobTraits14.bloodAura(sp, j, now); // 2026-11-28 피의 대가 — 잃은 체력 40% 부터 핏빛 기운
        State st = STATES.get(sp.getUUID());
        if (st == null) return;
        int keep = (int) trait(j, "keep", 160);
        if (st.hunger > 0 && now - st.lastBite >= keep && now - st.lastDecay >= 20) {
            st.hunger = Math.max(0, st.hunger - trait(j, "decay", 10));
            st.lastDecay = now;
            JobTraits.sendGauge(sp, false);
        }
        if (st.hunger >= hungerMax(j) - 1e-6 && now % 12 == 0 && !sp.isSpectator()) {
            // 가득 찬 굶주림: 방패의 아가리에서 새는 핏빛 숨 · 붉은 불티
            ServerLevel level = sp.level();
            RuneKit.Hand h = RuneKit.handOf(sp);
            Vec3 at = V.up(V.add(h.hand(), h.f(), 0.4), 0.2);
            JobFx.smoke(level, at, 0.35, VOID, BLOOD, 0.6, JobFx.hide1p(sp).with("dir", V.UP, "speed", 0.6, "alpha", 0.6));
            SkillFx.fx(level, "rpg:arrow_spark", at, Opt.of("dir", V.UP, "speed", 1.2, "size", 0.12, "grow", 0.8, "life", 0.4, "color", BLOOD, "alpha", 0.95));
        }
    }

    /** 태세 연출 (JobTraits.stanceFx — 8틱마다): 바크 아머 (떨어지는 이끼 · 꽃잎) · 언홀리 프렌지 (방패의 아가리 · 붉은 눈 · 핏빛 숨) */
    static boolean stanceFx(ServerPlayer sp, Jobs.Job j, String stance) {
        ServerLevel level = sp.level();
        if (stance.equals(BARK_SKILL)) {
            // 바크 아머: 몸을 감은 껍질 (3D 뿌리 — WardenSkills.bark 가 따라 붙임) 둘레로 떨어지는 이끼 · 꽃잎 · 발밑 뿌리 빛
            JobFx.petals(level, V.up(sp.position(), 1.4), 2, 0.6, 0.14, j, 0.8, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp)));
            SkillFx.sparks(level, V.up(sp.position(), 0.4 + Kit.rand() * 1.2), SAP, 2, 1.2);
            return true;
        }
        if (stance.equals(FRENZY)) {
            RuneKit.Hand h = RuneKit.handOf(sp);
            Vec3 at = V.up(V.add(h.hand(), h.f(), 0.45), 0.2);
            JobFx15.dmaw(level, at, 0.4, 1, 2, 0.5, true, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp), "solo", 93.0, "fade", 0.05, "fps", 6.0, "phase", (Tasks
                    .now() * 6 / 20.0) % 2), VOID, BLOOD);
            JobFx.smoke(level, V.up(sp.position(), 1.0), 0.7, VOID, BLOOD, 0.7, JobFx.hide1p(sp).with("dir", V.UP, "speed", 0.5, "alpha", 0.45));
            SkillFx.fx(level, "rpg:arrow_spark", V.up(sp.position(), 0.4 + Kit.rand() * 1.2), Opt.of("dir", V.UP, "speed", 1.2, "size", 0.13, "grow", 0.8, "life", 0.4,
                    "color", BLOOD, "alpha", 0.95));
            return true;
        }
        return false;
    }

    /** 태세가 끝남 (JobTraits): 바크 아머 → 껍질이 벗겨져 떨어짐, 언홀리 프렌지 → 아가리가 다물며 연기 */
    static void stanceEnded(ServerPlayer sp, String id) {
        ServerLevel level = sp.level();
        if (id.equals(BARK_SKILL)) {
            // 껍질이 벗겨져 떨어짐: 꽃잎 · 나무 조각 · 소리
            Jobs.Job j = jobIf(sp, PH);
            if (j != null) JobFx.petals(level, V.up(sp.position(), 1.2), 10, 2.0, 0.2, j, 0.9, Opt.empty());
            PhantomFx.rocks(level, V.up(sp.position(), 0.8), 5, 3.0, 0.14);
            SkillFx.play(level, "block.wood.break", sp.position(), 0.8, 0.8);
        } else if (id.equals(FRENZY)) {
            RuneKit.Hand h = RuneKit.handOf(sp);
            JobFx15.dmaw(level, V.up(V.add(h.hand(), h.f(), 0.45), 0.2), 0.4, 7, 1, 0.4, false, JobFx.hide1p(sp).with("solo", 93.0), VOID, BLOOD);
            SkillFx.play(level, "entity.wolf.whine", sp.position(), 0.6, 0.5);
        }
    }

    /** 게이지 값: 다크 나이트 굶주림 (0 ~ 100) */
    static int gaugeValue(ServerPlayer sp, Jobs.Job j) {
        State st = STATES.get(sp.getUUID());
        if (st == null) return 0;
        return (int) Math.round(Math.max(0, Math.min(hungerMax(j), st.hunger)));
    }

    /** 이 사람이 다크 나이트이며 굶주림이 가득인지 (스킬 연출) */
    static boolean full(ServerPlayer sp) {
        Jobs.Job j = jobIf(sp, DK);
        State st = STATES.get(sp.getUUID());
        return j != null && st != null && st.hunger >= hungerMax(j) - 1e-6;
    }
}
