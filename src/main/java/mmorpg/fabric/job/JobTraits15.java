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
 * <li>2026-12-26 다크 나이트 「낙인」 (팔라딘의 반전 — 사용자 "다크나이트 먼가 스킬셋이 너무 촌티나는데 재 설계하자" · 카드 명계불 집행관. 12-25 「일식」 대신):
 * 직업 스킬 · 헬하임 아머의 망치 평타가 맞힌 적에 명계불 낙인 +1 (체력을 바친 스킬은 paid · 최대 max · keep 틱 — 맞힐 때마다 다시) → 낙인 하나당 그 적이 잃은 체력 몫
 * × exec 만큼 내게 받는 피해 + (RpgCombat.pairMult — 평타 · 직업 스킬 · 룬) · 머리 위 청백 해골 (낙인이 많을수록 큼). 라스트 벨이 체력 execute + 낙인 하나당
 * executePer 아래가 된 적을 처형 ({@link #executeLow} — 보스 제외). 헬하임 아머 (태세): 갑옷 틈의 명계불 · 망치 평타에 명계불 (평타 + 위력 × flame —
 * RpgCombat.addWeaponBonusHook) · 평타가 낙인 + brand · 준 피해 × steal 흡혈 (DamageNumbers.hitHook) · 밀려나지 않음. 게이지 = 마지막으로 맞힌 적의 낙인</li>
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
    /** 다크 나이트 (2026-12-26 명계불): 창백한 청백 명계불 · 그 속 (흰빛) · 짙은 남빛 (금 · 그늘) · 뼈빛 — PhantomFx.painter 가 소울 리퍼 묶음으로 칠함 */
    static final double[] GHOST = {0.46, 0.78, 1.0};
    static final double[] GHOST_CORE = {0.86, 0.96, 1.0};
    static final double[] DEEP = {0.03, 0.07, 0.15};
    static final double[] BONE = {0.92, 0.9, 0.84};

    static final class State {
        /** 이그드라실 워든: 바크 아머 가시가 마지막으로 돋은 틱 · 시험 — 수액이 회복한 합 · 아군마다 꽃잎 연출 틱 · 발밑 뿌리 연출 틱 */
        long burstAt = -9999;
        double sapGiven;
        final Map<UUID, Long> sapFx = new HashMap<>();
        long rootFx = -9999;
        /** 다크 나이트: 적마다 낙인 (수 · 끝나는 틱) · 마지막으로 낙인을 새긴 적 (게이지) */
        final Map<UUID, Brand> brands = new HashMap<>();
        UUID last;
    }

    /** 한 적의 낙인 */
    static final class Brand {
        int n;
        long until;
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
        // 2026-12-26 다크 나이트: 헬하임 아머 망치 평타 (명계불) · 흡혈 · 낙인 (그 적이 받는 피해 + — 잃은 체력만큼)
        RpgCombat.addWeaponBonusHook(JobTraits15::frenzyBonus);
        RpgCombat.addWeaponHitHook(JobTraits15::onWeaponHit);
        java.util.function.ToDoubleFunction<ServerPlayer> as = RpgCombat.attackSpeed;
        RpgCombat.attackSpeed = p -> as.applyAsDouble(p) * frenzySpeed(p);
        java.util.function.ToDoubleBiFunction<ServerPlayer, LivingEntity> pm = RpgCombat.pairMult;
        RpgCombat.pairMult = (p, e) -> pm.applyAsDouble(p, e) * brandMult(p, e);
        DamageNumbers.HitHook hit = DamageNumbers.hitHook;
        DamageNumbers.hitHook = (a, v, d, c) -> {
            hit.hit(a, v, d, c);
            armorSteal(a, v, d);
        };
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

    /** 죽음 · 차원 이동: 새긴 낙인이 사라짐 */
    static void lifeEnded(UUID id) {
        State st = STATES.get(id);
        if (st == null) return;
        st.brands.clear();
        st.last = null;
    }

    /** 영상 · 시험: 남은 낙인을 지움 (스킬마다 따로 보이게) */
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

    // ------------------------------------------------------------ 다크 나이트 — 낙인

    /** 이 적에 남은 낙인 (시험 — 없거나 끝났으면 0) */
    public static int brands(ServerPlayer sp, LivingEntity e) {
        State st = sp == null || e == null ? null : STATES.get(sp.getUUID());
        Brand b = st == null ? null : st.brands.get(e.getUUID());
        return b == null || b.until < Tasks.now() ? 0 : b.n;
    }

    /** 시험 · 영상용: 이 적의 낙인을 정함 */
    public static void setBrands(ServerPlayer sp, LivingEntity e, int n) {
        Jobs.Job j = jobIf(sp, DK);
        State st = of(sp);
        Brand b = st.brands.computeIfAbsent(e.getUUID(), x -> new Brand());
        b.n = Math.max(0, Math.min(brandMax(j), n));
        b.until = Tasks.now() + (long) trait(j, "keep", 160);
        st.last = e.getUUID();
        JobTraits.sendGauge(sp, false);
    }

    private static int brandMax(Jobs.Job j) {
        return j == null || j.trait() == null || j.trait().max() <= 0 ? 3 : j.trait().max();
    }

    /**
     * 낙인을 새김 (직업 스킬 · 헬하임 아머 평타가 맞힘): 그 적에 + n (최대 max · keep 틱 — 맞힐 때마다 다시). 새로 늘면 그 적의 몸에서 청백 혼불이 피어 머리 위로 ·
     * 가득 (max) 이 되면 해골이 비명 · 소리
     */
    static void brand(ServerPlayer sp, LivingEntity e, Jobs.Job j, int n) {
        if (sp == null || e == null || j == null || !DK.equals(j.id()) || n <= 0 || e == sp || e instanceof net.minecraft.world.entity.player.Player
                || !e.isAlive() || e.isRemoved()) return;
        State st = of(sp);
        long now = Tasks.now();
        Brand b = st.brands.computeIfAbsent(e.getUUID(), x -> new Brand());
        if (b.until < now) b.n = 0;
        int before = b.n;
        int max = brandMax(j);
        b.n = Math.min(max, b.n + n);
        b.until = now + (long) trait(j, "keep", 160);
        st.last = e.getUUID();
        if (st.brands.size() > 64) st.brands.values().removeIf(x -> x.until < now);
        if (b.n > before && e.level() instanceof ServerLevel level) {
            Vec3 top = RuneKit.overHead(e, 0.55);
            Opt o = Opt.of("vel", RuneKit.entVel(e));
            if (RuneKit.fxQuota("dkBrand" + sp.getId(), 3)) JobFx.soulFly(level, Kit.bodyPoint(e), top, 8, 0.16, j, o);
            if (b.n >= max) {
                DarkknightSkills.skullScream(e, j, 0.42);
                if (RuneKit.fxQuota("dkBrandFull" + sp.getId(), 1)) SkillFx.play(level, "entity.wither_skeleton.hurt", e.position(), 0.6, 0.9);
            }
        }
        JobTraits.sendGauge(sp, false);
    }

    /** RpgCombat.pairMult: 다크 나이트가 낙인을 새긴 적 — 낙인 하나당 그 적이 잃은 체력 몫 × exec 만큼 더 받음 */
    private static double brandMult(ServerPlayer p, LivingEntity e) {
        if (p == null || e == null) return 1;
        State st = STATES.get(p.getUUID());
        if (st == null || st.brands.isEmpty()) return 1;
        Brand b = st.brands.get(e.getUUID());
        if (b == null || b.n <= 0 || b.until < Tasks.now()) return 1;
        Jobs.Job j = jobIf(p, DK);
        if (j == null) return 1;
        double max = e.getMaxHealth();
        double missing = max > 0 ? Math.max(0, Math.min(1, 1 - e.getHealth() / max)) : 0;
        return 1 + trait(j, "exec", 0.08) * b.n * missing;
    }

    /** 시험: 이 적에게 지금 낙인이 더하는 배율 */
    public static double brandMultOf(ServerPlayer p, LivingEntity e) {
        return brandMult(p, e);
    }

    /** 시험: 처형한 수 */
    public static int executions;

    /**
     * 라스트 벨의 처형: 보스가 아니고 체력이 최대 × (base + per × 낙인) 아래면 쓰러뜨림 (true) — 남은 체력 (흡수 포함) 보다 넉넉한 마법 피해 → 그래도 남으면 마저
     * (죽음 처리 · 전리품 · 처치는 쓴 사람). 그림: 하늘에서 땅으로 꽂히는 청백 줄 · 해골 비명 · 몸에서 터지는 혼 · 쓴 사람에게 날아드는 혼불
     */
    static boolean executeLow(ServerPlayer sp, LivingEntity e, Jobs.Job j, double base, double per) {
        if (e == null || !e.isAlive() || e.isRemoved() || JobKit.isBoss(e) || e instanceof net.minecraft.world.entity.player.Player) return false;
        double line = base + per * brands(sp, e);
        if (e.getHealth() > e.getMaxHealth() * line) return false;
        if (!(e.level() instanceof ServerLevel level)) return false;
        executions++;
        Vec3 b = Kit.bodyPoint(e);
        double h = e.getBbHeight();
        e.setInvulnerableTime(0);
        Kit.applyJobDamage(sp, e, (e.getHealth() + e.getAbsorptionAmount()) * 1.25 + 2, true, Kit.Cause.MAGIC, DamageNumbers.Style.JOB_BIG, JobKit.grad(j));
        if (e.isAlive() && !e.isRemoved()) {
            e.setHealth(0F);
            e.die(sp.damageSources().playerAttack(sp));
        }
        JobFx.line(level, V.up(b, h + 3.0), V.up(b, -0.6), GHOST, GHOST_CORE, 0.3, Opt.empty());
        DarkknightSkills.skullScream(e, j, 0.6);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL, b.x, b.y, b.z, 12, 0.3, 0.5, 0.3, 0.06);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME, b.x, b.y, b.z, 16, 0.3, 0.5, 0.3, 0.05);
        JobFx.soulFly(level, b, chest(sp), 12, 0.24, j, Opt.empty());
        SkillFx.play(level, "entity.wither_skeleton.death", b, 0.7, 1.0);
        SkillFx.play(level, "particle.soul_escape", b, 0.5, 1.2);
        mmorpg.fabric.Notify.notify(sp, "§b§l처형", 20);
        return true;
    }

    /** 갑옷 틈 (명계불이 새는 자리 — 두 어깨 · 등 · 두 허리): 헬하임 아머 · 태세 연출 */
    static java.util.List<Vec3> armorGaps(ServerPlayer sp) {
        Vec3 f = Kit.facingOf(sp);
        Vec3 r = V.rightOf(f);
        Vec3 c = sp.position();
        double hgt = sp.getBbHeight();
        return java.util.List.of(V.up(V.add(c, r, 0.42), hgt * 0.82), V.up(V.add(c, r, -0.42), hgt * 0.82), V.up(V.add(c, f, -0.3), hgt * 0.7),
                V.up(V.add(c, r, 0.3), hgt * 0.45), V.up(V.add(c, r, -0.3), hgt * 0.45));
    }

    /** 헬하임 아머: 망치 평타에 명계불 (평타 + 위력 × flame) */
    private static RpgCombat.Bonus frenzyBonus(ServerPlayer sp, LivingEntity victim, Weapon w) {
        if (w == null || victim == null || !"hammer".equals(w.type()) || !JobTraits.stanceOn(sp, FRENZY)) return null;
        Jobs.Job j = jobIf(sp, DK);
        Jobs.Skill k = j == null ? null : j.skill(FRENZY);
        if (k == null) return null;
        double add = JobSystem.power(sp, j) * k.num("flame", 0.8) * mmorpg.fabric.stattree.StatTrees.atkMult(sp);
        return new RpgCombat.Bonus(add, "", KEY_FRENZY, DamageNumbers.Style.JOB, null, JobKit.grad(j));
    }

    private static double frenzySpeed(ServerPlayer p) {
        if (!JobTraits.stanceOn(p, FRENZY)) return 1;
        Jobs.Job j = jobIf(p, DK);
        Jobs.Skill k = j == null ? null : j.skill(FRENZY);
        return k == null ? 1 : 1 + k.num("speed", 0);
    }

    /** DamageNumbers.hitHook: 헬하임 아머 동안 들어간 피해 × steal 회복 (나에게 — 적에서 가슴으로 날아드는 혼불) */
    private static void armorSteal(Entity a, LivingEntity v, double dealt) {
        if (!(a instanceof ServerPlayer sp) || v == null || v == sp || !(dealt > 0) || v instanceof net.minecraft.world.entity.player.Player
                || !JobTraits.stanceOn(sp, FRENZY)) return;
        Jobs.Job j = jobIf(sp, DK);
        Jobs.Skill k = j == null ? null : j.skill(FRENZY);
        double amount = k == null ? 0 : dealt * k.num("steal", 0);
        if (!(amount > 0)) return;
        boolean full = sp.getHealth() >= sp.getMaxHealth(); // 가득이면 칸을 쓰지 않음 (JobLeech — 잼 기록은 함)
        int prev = Tasks.actor(-1);
        try {
            JobLeech.heal(sp, amount, JobLeech.cap(), "darkknight_armor", true); // 2026-12-26 12% → 5% · 1초에 최대 체력 3% 까지 (모든 직업 흡혈 합)
        } finally {
            Tasks.actor(prev);
        }
        if (full) return;
        if (RuneKit.fxQuota("dkSteal", 4) && v.level() instanceof ServerLevel level) {
            JobFx.soulFly(level, Kit.bodyPoint(v), chest(sp), 9 + Kit.rand() * 3, 0.16, j, Opt.empty());
        }
    }

    /** 무기로 맞힘: 헬하임 아머 동안 망치 평타 — 낙인 + brand · 맞은 적에 명계불이 터짐 (혼불 · 청백 섬광 · 혼불 불티) */
    private static void onWeaponHit(ServerPlayer sp, LivingEntity victim, Weapon w, RpgCombat.WeaponBonus bonus) {
        if (w == null || victim == null || !"hammer".equals(w.type()) || !Combat.isMeleeWeapon(w)) return;
        Jobs.Job j = jobIf(sp, DK);
        if (j == null) return;
        boolean flame = false;
        if (bonus != null) for (RpgCombat.Bonus b : bonus.parts()) if (KEY_FRENZY.equals(b.key())) flame = true;
        if (!flame) return;
        Jobs.Skill k = j.skill(FRENZY);
        brand(sp, victim, j, k == null ? 1 : (int) k.num("brand", 1));
        if (!(victim.level() instanceof ServerLevel el)) return;
        Vec3 g = victim.position();
        double pad = Kit.bodyPad(victim);
        Opt o = Opt.of("vel", RuneKit.entVel(victim), "alpha", 0.95);
        JobFx.soul(el, V.up(g, 0.55 + pad * 0.3), 0.36 + pad * 0.2, j, 0.45, o);
        JobFx.burst(el, Kit.bodyPoint(victim), 0.8 + pad * 0.3, j, 0.25, o);
        Vec3 b = Kit.bodyPoint(victim);
        el.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME, b.x, b.y, b.z, 6, 0.25 + pad * 0.2, 0.35, 0.25 + pad * 0.2, 0.03);
        if (RuneKit.fxQuota("dkArmorHit" + sp.getId(), 1)) SkillFx.play(el, "particle.soul_escape", g, 1.2, 0.8);
    }

    // ------------------------------------------------------------ 틱 · 태세 연출 · 게이지

    /** 사람마다 (JobTraits 가 4틱마다): 피의 대가 기운 · 낙인이 남은 적의 머리 위 청백 해골 (8틱마다 — 낙인이 많을수록 큼 · 가득이면 눈이 타오름) · 끝난 낙인 지움 */
    static void tick(ServerPlayer sp, Jobs.Job j, long now) {
        if (!j.id().equals(DK)) return;
        JobTraits14.bloodAura(sp, j, now, GHOST, GHOST_CORE); // 피의 대가 — 잃은 체력 40% 부터 몸에서 피어오르는 명계불 (2026-12-26 핏빛 대신 청백)
        State st = STATES.get(sp.getUUID());
        if (st == null || st.brands.isEmpty() || now % 8 != 0) return;
        ServerLevel level = sp.level();
        int max = brandMax(j);
        int shown = 0;
        java.util.Iterator<Map.Entry<UUID, Brand>> it = st.brands.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Brand> en = it.next();
            Brand b = en.getValue();
            if (b.until < now || b.n <= 0) {
                boolean wasLast = en.getKey().equals(st.last);
                it.remove();
                if (wasLast) JobTraits.sendGauge(sp, false);
                continue;
            }
            if (shown >= 12) continue;
            Entity ent = level.getEntity(en.getKey());
            if (!(ent instanceof LivingEntity e) || !e.isAlive() || e.isRemoved() || e.distanceToSqr(sp) > 48 * 48) continue;
            shown++;
            double u = b.n / (double) max;
            JobFx.skull(level, RuneKit.overHead(e, 0.5), 0.24 + 0.14 * u + Kit.bodyPad(e) * 0.15, 1, 3, 0.42, true, Opt.of("vel", RuneKit.entVel(e),
                    "fade", 0.05, "alpha", 0.7 + 0.3 * u), j);
            if (b.n >= max) {
                Vec3 top = RuneKit.overHead(e, 0.5);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME, top.x, top.y, top.z, 2, 0.12, 0.08, 0.12, 0.01);
            }
        }
    }

    /** 태세 연출 (JobTraits.stanceFx — 8틱마다): 바크 아머 (떨어지는 이끼 · 꽃잎) · 헬하임 아머 (망치 · 갑옷 틈의 명계불 · 남빛 연기 · 혼불 불티) */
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
            Vec3 head = V.up(V.add(h.hand(), h.f(), 0.35), 0.3);
            Opt self = JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp), "alpha", 0.95);
            JobFx.soul(level, head, 0.22, j, 0.45, self);
            java.util.List<Vec3> gaps = armorGaps(sp);
            JobFx.soul(level, gaps.get((int) (Kit.rand() * gaps.size())), 0.2, j, 0.45, self);
            JobFx.smoke(level, V.up(sp.position(), 0.9), 0.7, j, 0.7, JobFx.hide1p(sp).with("dir", V.UP, "speed", 0.5, "alpha", 0.4));
            Vec3 c = sp.position();
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME, c.x, c.y + 1.0, c.z, 3, 0.3, 0.6, 0.3, 0.02);
            return true;
        }
        return false;
    }

    /** 태세가 끝남 (JobTraits): 바크 아머 → 껍질이 벗겨져 떨어짐, 헬하임 아머 → 갑옷 틈의 명계불이 혼으로 흩어짐 */
    static void stanceEnded(ServerPlayer sp, String id) {
        ServerLevel level = sp.level();
        if (id.equals(BARK_SKILL)) {
            // 껍질이 벗겨져 떨어짐: 꽃잎 · 나무 조각 · 소리
            Jobs.Job j = jobIf(sp, PH);
            if (j != null) JobFx.petals(level, V.up(sp.position(), 1.2), 10, 2.0, 0.2, j, 0.9, Opt.empty());
            PhantomFx.rocks(level, V.up(sp.position(), 0.8), 5, 3.0, 0.14);
            SkillFx.play(level, "block.wood.break", sp.position(), 0.8, 0.8);
        } else if (id.equals(FRENZY)) {
            Vec3 c = sp.position();
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL, c.x, c.y + 1.2, c.z, 12, 0.4, 0.6, 0.4, 0.04);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME, c.x, c.y + 1.0, c.z, 16, 0.4, 0.7, 0.4, 0.03);
            SkillFx.play(level, "particle.soul_escape", c, 0.7, 1.0);
        }
    }

    /** 게이지 값: 다크 나이트 — 마지막으로 낙인을 새긴 적의 낙인 (0 ~ max) */
    static int gaugeValue(ServerPlayer sp, Jobs.Job j) {
        State st = STATES.get(sp.getUUID());
        if (st == null || st.last == null) return 0;
        Brand b = st.brands.get(st.last);
        return b == null || b.until < Tasks.now() ? 0 : Math.max(0, Math.min(brandMax(j), b.n));
    }
}
