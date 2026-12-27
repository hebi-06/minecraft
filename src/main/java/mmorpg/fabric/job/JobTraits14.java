package mmorpg.fabric.job;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import mmorpg.core.Jobs;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-11-06 2차 직업 — 사제 2차 (재설계안 2판 — 사용자 "다음 작업") 의 특성 (서버 — jobs.json advance, 세인트의 신앙 쌓임 · 홀 흡혈 넘침은 JobTraits4 의 사제 줄기):
 * <ul>
 * <li>세인트 「신앙」: 사제와 같이 회복 · 보호막 스킬이 +1 · 공격 스킬이 모두 씀 + 넘치는 빛 — 직업 스킬 회복이 체력을 넘치면 넘친 만큼 overFor 틱 보호막 (최대 체력 × overCap
 * 까지 — {@link #saintHeal}). 페탈 베일 (꽃잎 장막 — 보호막이 깨지거나 끝나면 꽃잎이 터져 적을 밀쳐냄), 소울본드 (이어진 아군이 받을 피해의 share 를 세인트가 —
 * RpgHealth.lossShare · 회복 + healUp), 에버블룸 (꽃밭 안의 아군은 쓰러지지 않음 — RpgHealth.undying · 받은 피해를 적어 두었다가 꽃이 필 때 되돌림 — RpgHealth.lossHook)</li>
 * <li>워록 「피의 갈망」 (2026-12-23 리메이크 — 사용자 "진짜 하이리턴 하이 리스크로 할거고 본인 체력만 갈가 먹어"): 체력은 나만 씀 — 스킬의 체력 소모 (지금 체력 ×
 * 몫, {@link #payBlood}) 는 최대 체력 × floor (20%) 아래로 깎지 않음 (바닥이면 소모 없이 나감 · 다크 나이트도 같음). 체력이 low (10%) 미만일 때 스킬 (직업 · 룬 · 공용 —
 * SkillBarNet.skillHook) 을 쓰면 최대 체력 × heal 회복 (healCd 초에 한 번 — {@link #onSkill}). 블러드 윙 (태세 warlock_wings) = 가하는 피해 + amp (창세록 중 ultAmp —
 * RpgCombat.dealtMult), 피의 창세록 동안 ({@link #revelOn}) 모든 피해 steal 흡혈 (DamageNumbers.hitHook)</li>
 * <li>2026-11-28 피의 대가 (워록 · 다크 나이트 — 사용자 "워록은 피를 대가로 쓰기 때문에 하이리스크 하이리턴으로 만들고 다크 나이트도 비슷한 이유로 버프"): 잃은 체력 비율
 * (priceCap 까지) × price 만큼 주는 피해 + (평타 · 직업 스킬 · 룬 — RpgCombat.dealtMult, {@link #bloodPrice}). 잃은 체력 40% 부터 몸에 핏빛 기운 · 75% 부터 심장 고동
 * ({@link #bloodAura})</li>
 * </ul>
 */
public final class JobTraits14 {
    private JobTraits14() {}

    static final String SA = "saint";
    static final String WK = "warlock";
    static final String BOND = "saint_bond";
    /** 2026-12-23 워록 블러드 윙 (태세) · 피의 창세록 */
    static final String WINGS = "warlock_wings";
    static final String REVEL = "warlock_ult";
    static final double TAU = Math.PI * 2;

    /** 세인트: 금빛 · 새잎 초록 · 꽃잎 (장밋빛 흰) */
    static final double[] GOLD = {1.0, 0.88, 0.5};
    static final double[] GOLD_CORE = {1.0, 0.98, 0.88};
    static final double[] LEAF = {0.45, 1.0, 0.6};
    static final double[] LEAF_CORE = {0.9, 1.0, 0.92};
    static final double[] PETAL = {1.0, 0.62, 0.8};
    static final double[] PETAL_CORE = {1.0, 0.95, 0.97};
    /** 워록: 피 (짙은 진홍 몸 · 밝은 속) · 마녀의 금빛 · 불씨 · 재 */
    static final double[] BLOOD = {0.66, 0.02, 0.12};
    static final double[] BLOOD_CORE = {1.0, 0.34, 0.36};
    static final double[] WGOLD = {1.0, 0.68, 0.22};
    static final double[] WGOLD_CORE = {1.0, 0.95, 0.74};
    static final double[] EMBER = {1.0, 0.3, 0.12};
    static final double[] EMBER_CORE = {1.0, 0.86, 0.46};
    static final double[] ASHEN = {0.2, 0.14, 0.16};
    static final double[] ASHEN_CORE = {0.46, 0.36, 0.36};

    /** 페탈 베일: 세인트 · 감싸기 시작 틱 · 끝 틱 · 터지는 반지름 · 밀쳐냄 */
    record Veil(UUID saint, long from, long until, double radius, double knock) {}

    /** 에버블룸 꽃밭: 쓴 사람 · 차원 · 가운데 · 반지름 · 끝 틱 · 안에서 받은 피해 (사람마다) */
    static final class Field {
        final UUID owner;
        final ServerLevel level;
        final Vec3 center;
        final double radius;
        final long until;
        final Map<UUID, Double> lost = new HashMap<>();

        Field(UUID owner, ServerLevel level, Vec3 center, double radius, long until) {
            this.owner = owner;
            this.level = level;
            this.center = center;
            this.radius = radius;
            this.until = until;
        }
    }

    static final class State {
        /** 세인트 소울본드: 이어진 아군 (없으면 null — 회복만) */
        UUID bondTo;
        /** 2026-12-23 워록 게이지 (잃은 체력 % — 보낸 값) */
        int lost = -1;
        /** 2026-12-23 워록 「피의 갈망」 회복이 다시 되는 틱 */
        long healReady;
        /** 2026-12-23 워록 피의 창세록이 끝나는 틱 · 시작한 틱 */
        long revelUntil;
        long revelFrom;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    /** 페탈 베일: 감싼 사람 → 장막 */
    private static final Map<UUID, Veil> VEILS = new HashMap<>();
    /** 소울본드: 이어진 아군 → 세인트 */
    private static final Map<UUID, UUID> BONDS = new HashMap<>();
    /** 에버블룸 꽃밭 */
    private static final List<Field> FIELDS = new ArrayList<>();
    /** 에버블룸: 쓰러지지 않는 사람 → 끝 틱 */
    private static final Map<UUID, Long> BLOOM = new HashMap<>();

    static void init() {
        java.util.function.Predicate<ServerPlayer> und = RpgHealth.undying;
        java.util.function.Consumer<ServerPlayer> saved = RpgHealth.undyingSaved;
        RpgHealth.undying = p -> und.test(p) || bloomOn(p);
        RpgHealth.undyingSaved = p -> {
            if (und.test(p)) saved.accept(p);
            else bloomSaved(p);
        };
        RpgHealth.LossShare ls = RpgHealth.lossShare;
        RpgHealth.lossShare = (p, src, loss) -> {
            double a = ls.share(p, src, loss);
            return a > 0 ? a : bondShare(p, src, loss);
        };
        RpgHealth.LossHook lh = RpgHealth.lossHook;
        RpgHealth.lossHook = (sp, src, loss, before, after) -> {
            lh.lost(sp, src, loss, before, after);
            recordLoss(sp, before - after); // 실제로 깎인 체력 (쓰러지지 않음이 체력 1 에서 버틴 큰 피해는 깎인 만큼만 — 되돌림이 그 피해 전부가 아니게)
        };
        ServerTickEvents.END_SERVER_TICK.register(JobTraits14::tickGlobal);
        // 2026-11-28 피의 대가 (워록 · 다크 나이트): 잃은 체력만큼 주는 피해 + · 2026-12-23 워록 블러드 윙 (가하는 피해 + amp)
        java.util.function.ToDoubleFunction<ServerPlayer> dm = mmorpg.fabric.RpgCombat.dealtMult;
        mmorpg.fabric.RpgCombat.dealtMult = p -> dm.applyAsDouble(p) * bloodPrice(p) * wingsMult(p);
        // 2026-12-26 워록은 홀 평타 흡혈 없음 (trait scepterSteal 0 — 흡혈은 블러드 체인 · 피의 창세록만, 사용자 "… 특히 워록") · 2026-12-27 사제 · 세인트도
        // (홀 평타는 은총으로 아군을 살림 — PriestLine): 특성에 scepterSteal 이 있는 직업은 그 값
        java.util.function.ToDoubleFunction<ServerPlayer> ss = mmorpg.fabric.WeaponTraits.stealScale;
        mmorpg.fabric.WeaponTraits.stealScale = p -> {
            Jobs.Job j = JobSystem.job(p);
            return j == null || j.trait() == null || !j.trait().def().has("scepterSteal") ? ss.applyAsDouble(p) : trait(j, "scepterSteal", 1);
        };
        PriestLine.init(); // 2026-12-27 사제 · 세인트 배틀 힐러 (홀 빛 탄 · 은총 · 신앙 · 축복 · 꽃씨 · 나비) · 워록 평타 없음
        // 2026-12-23 피의 창세록: 모든 피해 흡혈 (평타 · 직업 스킬 · 룬 — 들어간 피해 × steal)
        DamageNumbers.HitHook hit = DamageNumbers.hitHook;
        DamageNumbers.hitHook = (a, v, d, c) -> {
            hit.hit(a, v, d, c);
            revelSteal(a, v, d);
        };
        // 2026-12-23 「피의 갈망」: 체력 10% 미만에서 스킬을 쓰면 회복 (재사용 대기가 처음부터 시작할 때 — 직업 · 룬 · 공용)
        java.util.function.BiConsumer<ServerPlayer, String> skill = mmorpg.fabric.rune.SkillBarNet.skillHook;
        mmorpg.fabric.rune.SkillBarNet.skillHook = (sp, n) -> {
            skill.accept(sp, n);
            onSkill(sp);
        };
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            STATES.clear();
            VEILS.clear();
            BONDS.clear();
            FIELDS.clear();
            BLOOM.clear();
        });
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
        BONDS.values().removeIf(s -> s.equals(sp.getUUID()));
        BLOOM.remove(sp.getUUID());
        WarlockSkills.endAll(sp);
        PriestLine.reset(sp);
    }

    static void forget(UUID id) {
        STATES.remove(id);
        BONDS.values().removeIf(s -> s.equals(id));
        BONDS.remove(id);
        VEILS.remove(id);
        BLOOM.remove(id);
        PriestLine.forget(id);
    }

    static void lifeEnded(UUID id) {
        State st = STATES.get(id);
        if (st != null) {
            st.bondTo = null;
            st.revelUntil = 0;
        }
        BONDS.values().removeIf(s -> s.equals(id));
        BONDS.remove(id);
        VEILS.remove(id);
        BLOOM.remove(id);
        PriestLine.lifeEnded(id);
    }

    static Vec3 chest(ServerPlayer p) {
        return V.up(p.position(), p.getBbHeight() * 0.62);
    }

    // ------------------------------------------------------------ 세인트 — 넘치는 빛 · 소울본드 회복

    /** 세인트의 직업 스킬 회복 배율 (소울본드 동안 1 + healUp) */
    static double healMult(ServerPlayer saint) {
        if (!JobTraits.stanceOn(saint, BOND)) return 1;
        Jobs.Job j = jobIf(saint, SA);
        Jobs.Skill k = j == null ? null : j.skill(BOND);
        return 1 + (k == null ? 0.4 : k.num("healUp", 0.4));
    }

    /**
     * 세인트의 직업 스킬 회복 (소울본드 × healMult): 오른 만큼 숫자 · 넘친 만큼 overFor 틱 보호막 (최대 체력 × overCap 까지 — 넘치는 빛 · 몸을 감싸는 꽃잎 빛). 실제로 오른 양
     */
    static double saintHeal(ServerPlayer saint, ServerPlayer to, double amount) {
        if (to == null || !(amount > 0)) return 0;
        double a = amount * healMult(saint);
        int prevActor = Tasks.actor(saint.getId()); // 2026-12-03 파티 기여도: 세인트의 회복 (넘친 만큼의 보호막 포함)
        try {
            double got = JobTraits4.heal(to, a);
            Jobs.Job j = jobIf(saint, SA);
            double over = a - got;
            if (j != null && over > 0.05 && RpgHealth.isRpgMode(to) && to.isAlive()) {
                double max = RpgHealth.maxOf(to);
                double added = RpgHealth.addShield(to, over * trait(j, "overShield", 1.0), (int) trait(j, "overFor", 80), max * trait(j, "overCap", 0.2));
                if (added > 0.05 && RuneKit.fxQuota("saintOver" + to.getId(), 1)) {
                    ServerLevel level = to.level();
                    JobFx14.lotus(level, V.up(to.position(), 0.08), 0.9, 2, 4, 0.5, false, Opt.of("alpha", 0.85, "vel", RuneKit.bodyVel(to)), PETAL, PETAL_CORE);
                    JobFx.aegis(level, V.up(to.position(), 1.1), 0.42, j, 0, 0.4, (to == saint ? JobFx.hide1p(saint) : Opt.empty()).with("vel", RuneKit.bodyVel(to)));
                }
            }
            return got;
        } finally {
            Tasks.actor(prevActor);
        }
    }

    /** 시험: 이 세인트가 소울본드로 이은 아군 (태세가 아니면 null) */
    public static UUID bondOf(ServerPlayer saint) {
        State st = STATES.get(saint.getUUID());
        return st == null || !JobTraits.stanceOn(saint, BOND) ? null : st.bondTo;
    }

    /** 소울본드를 이음 (아군이 없으면 나만 — 회복 +) */
    static void bondStart(ServerPlayer saint, ServerPlayer ally) {
        BONDS.values().removeIf(s -> s.equals(saint.getUUID()));
        if (ally != null && ally != saint) BONDS.put(ally.getUUID(), saint.getUUID());
        of(saint).bondTo = ally == null || ally == saint ? null : ally.getUUID();
    }

    /**
     * RpgHealth.lossShare: 소울본드로 이어진 아군이 받을 피해 loss 의 share 를 세인트가 (체력 1 아래로는 깎이지 않음 — 그만큼은 아군에게 남음). 다른 플레이어 (결투) 의 피해 ·
     * 즉사 기믹 (최대 체력 5배 넘게) 은 나누지 않음. 아군에게서 덜어 낸 양
     */
    private static double bondShare(ServerPlayer p, DamageSource src, double loss) {
        if (BONDS.isEmpty()) return 0;
        UUID sid = BONDS.get(p.getUUID());
        if (sid == null) return 0;
        ServerPlayer s = RuneKit.player(p.level(), sid);
        if (s == null || !JobTraits.stanceOn(s, BOND)) {
            BONDS.remove(p.getUUID());
            return 0;
        }
        if (s == p || !s.isAlive() || s.isDeadOrDying() || !RpgHealth.isRpgMode(s) || s.distanceTo(p) > 24) return 0;
        if (src.getEntity() instanceof Player || loss >= RpgHealth.maxOf(p) * 5) return 0;
        Jobs.Job j = jobIf(s, SA);
        Jobs.Skill k = j == null ? null : j.skill(BOND);
        if (k == null) return 0;
        double moved = loss * k.num("share", 0.2);
        double taken = RpgHealth.takeShared(s, moved);
        if (!(taken > 0)) return 0;
        ServerLevel level = p.level();
        if (RuneKit.fxQuota("saintBond" + p.getId(), 1)) {
            // 리본을 따라 금빛이 세인트에게로 · 아군 몸의 빛의 방패
            JobFx.soulFly(level, chest(p), chest(s), 14, 0.3, GOLD, GOLD_CORE, Opt.empty());
            JobFx.aegis(level, V.up(p.position(), 1.1), 0.4, j, 2, 0.3, Opt.of("alpha", 0.8, "vel", RuneKit.bodyVel(p)));
            SkillFx.play(level, "block.amethyst_block.hit", s.position(), 1.4, 0.6);
        }
        DamageNumbers.show(s, taken, DamageNumbers.Style.PLAYER, "", 0);
        mmorpg.fabric.party.Contrib.absorbedFor(p, s, Math.min(moved, taken)); // 2026-12-03 파티 기여도: 대신 받은 피해 = 탱
        return Math.min(moved, taken);
    }

    // ------------------------------------------------------------ 세인트 — 페탈 베일

    /** 페탈 베일: to 를 from 틱 뒤부터 ticks 동안 감쌈 (보호막은 PetalVeil 이 넣음 — 깨지거나 끝나면 터짐) */
    static void veilOn(ServerPlayer saint, ServerPlayer to, int from, int ticks, double radius, double knock) {
        long now = Tasks.now();
        VEILS.put(to.getUUID(), new Veil(saint.getUUID(), now + from, now + from + ticks, radius, knock));
    }

    /** 시험 · 사진첩: 이 사람에게 남은 페탈 베일 · 에버블룸 · 소울본드를 지움 (스킬마다 처음부터 — 영상 1: 앞 스킬의 장막이 다음 스킬 영상에서 터졌음) */
    public static void testClear(ServerPlayer p) {
        UUID id = p.getUUID();
        VEILS.remove(id);
        BLOOM.remove(id);
        BONDS.remove(id);
        BONDS.values().removeIf(s -> s.equals(id));
    }

    /** 시험: 페탈 베일이 감싸고 있는지 */
    public static boolean veiled(ServerPlayer p) {
        Veil v = VEILS.get(p.getUUID());
        return v != null && v.until() > Tasks.now();
    }

    /** 장막이 터짐: 꽃잎이 사방으로 · 꽃이 흩날림 · 둘레 radius 칸 적 밀쳐냄 */
    private static void veilBurst(ServerPlayer t, Veil v) {
        ServerLevel level = t.level();
        Vec3 c = chest(t);
        for (int i = 0; i < 14; i++) {
            double a = i * TAU / 14 + Kit.rand() * 0.3;
            Vec3 d = V.unit(new Vec3(Math.cos(a), 0.25 + Kit.rand() * 0.5, Math.sin(a)));
            petal(level, V.add(c, d, 0.4), d, 4.5 + Kit.rand() * 2.5, 0.16, 0.6, Opt.empty());
        }
        JobFx14.bloom(level, c, 0.8, 5, 3, 0.4, false, Opt.of("alpha", 0.9, "vel", RuneKit.bodyVel(t)), PETAL, PETAL_CORE);
        JobFx14.lotus(level, V.up(t.position(), 0.06), v.radius(), 5, 3, 0.45, false, Opt.of("alpha", 0.7), PETAL, PETAL_CORE);
        SkillFx.play(level, "block.cherry_leaves.break", t.position(), 1.2, 1.0);
        SkillFx.play(level, "block.amethyst_block.chime", t.position(), 1.6, 0.6);
        ServerPlayer saint = RuneKit.player(level, v.saint());
        if (saint == null) return;
        for (LivingEntity e : Kit.around(saint, t.position(), v.radius(), 3)) {
            if (!e.isAlive() || e.isRemoved() || !JobKit.pushable(e)) continue;
            RuneKit.knock(e, V.sub(e.position(), t.position()), v.knock(), 0.25);
        }
    }

    /** 꽃잎 하나 (rfx_jpetal2 4 ~ 7 — 팔랑임 · 세인트 꽃잎빛) dir 쪽으로 speed 칸/초 */
    static void petal(ServerLevel level, Vec3 at, Vec3 dir, double speed, double size, double life, Opt o) {
        JobFx.cells(level, "jpetal2", JobFx.PETAL, 4, 4, at, life, 10, true, o.with("dir", dir, "speed", speed, "size", size, "spin", Kit.rand() * 360, "spinRate",
                (Kit.rand() - 0.5) * 500), PETAL, PETAL_CORE);
    }

    // ------------------------------------------------------------ 세인트 — 에버블룸

    /** 꽃밭을 펼침 (center · radius · ticks) — 안에서 받은 피해를 적어 둠 */
    static Field fieldStart(ServerPlayer owner, Vec3 center, double radius, int ticks) {
        Field f = new Field(owner.getUUID(), owner.level(), center, radius, Tasks.now() + ticks);
        FIELDS.add(f);
        return f;
    }

    static void fieldEnd(Field f) {
        FIELDS.remove(f);
    }

    /** 시험: 이 꽃밭에 적힌 받은 피해 */
    public static double lostIn(Object field, ServerPlayer p) {
        return field instanceof Field f ? f.lost.getOrDefault(p.getUUID(), 0.0) : 0;
    }

    /** RpgHealth.lossHook: 꽃밭 안의 아군이 실제로 깎인 체력을 적음 (한 번에 최대 체력까지) */
    private static void recordLoss(ServerPlayer p, double loss) {
        if (FIELDS.isEmpty() || p == null || !(loss > 0)) return;
        long now = Tasks.now();
        for (Field f : FIELDS) {
            if (f.until < now || f.level != p.level() || V.hdist(p.position(), f.center) > f.radius) continue;
            ServerPlayer owner = RuneKit.player(p.level(), f.owner);
            if (owner != null && !JobTraits4.ally(owner, p)) continue;
            f.lost.merge(p.getUUID(), Math.min(loss, RpgHealth.maxOf(p)), Double::sum);
        }
    }

    /** ticks 동안 쓰러지지 않음 (에버블룸) */
    static void bloomFor(ServerPlayer p, int ticks) {
        BLOOM.merge(p.getUUID(), Tasks.now() + Math.max(0, ticks), Math::max);
    }

    /** 에버블룸으로 쓰러지지 않는 중인지 */
    public static boolean bloomOn(ServerPlayer p) {
        Long t = BLOOM.get(p.getUUID());
        return t != null && t > Tasks.now();
    }

    /** 에버블룸이 쓰러짐을 막음 (다음 틱): 꽃잎빛 번쩍 · 글자 */
    private static void bloomSaved(ServerPlayer p) {
        if (!RuneKit.fxQuota("saintBloomSaved" + p.getId(), 1)) return;
        ServerLevel level = p.level();
        JobFx14.bloom(level, chest(p), 0.7, 4, 3, 0.5, false, JobFx.hide1p(p).with("vel", RuneKit.bodyVel(p)), PETAL, PETAL_CORE);
        JobFx14.bloom(level, V.add(p.getEyePosition(), p.getViewVector(1F), 2.4), 0.4, 4, 3, 0.5, false, JobFx.only1p(p), PETAL, PETAL_CORE);
        SkillFx.play(level, "block.amethyst_block.chime", p.position(), 1.8, 0.8);
        Notify.notify(p, "§d§l엘리시움 블룸 §r§7— 쓰러지지 않았습니다", 30);
    }

    // ------------------------------------------------------------ 피의 대가 (워록 · 다크 나이트 — 2026-11-28)

    /** 피의 대가가 있는 직업 (trait.price) 이면 그 직업 — 아니면 null */
    private static Jobs.Job priceJob(ServerPlayer p) {
        Jobs.Job j = JobSystem.job(p);
        return j != null && (WK.equals(j.id()) || JobTraits15.DK.equals(j.id())) && trait(j, "price", 0) > 0 ? j : null;
    }

    /** 잃은 체력 비율 (0 ~ 1) */
    static double lostFrac(ServerPlayer p) {
        double max = Math.max(1, p.getMaxHealth());
        return Math.max(0, Math.min(1, 1 - p.getHealth() / max));
    }

    /**
     * RpgCombat.dealtMult: 1 + price × min(잃은 체력, priceCap) — 평타 · 직업 스킬 · 룬. 2026-12-19 7판 (사용자 "ㅈㄴ 쎄네 살짝만 낮출까? 한 1.27~1.29정도"):
     * jobs.json 의 price 0.4 → 0.2 · priceCap 0.9 → 0.75 (체력 25% 아래는 같음 · 최대 +15% — 특성 포함 최고점이 검사 바탕의 1.28)
     */
    public static double bloodPrice(ServerPlayer p) {
        Jobs.Job j = priceJob(p);
        if (j == null || !RpgHealth.isRpgMode(p)) return 1;
        return 1 + trait(j, "price", 0.4) * Math.min(lostFrac(p), trait(j, "priceCap", 0.9));
    }

    /** 알림 줄에 덧붙임 (" · 피의 대가 +N%" — 1% 아래면 빈 말) */
    static String priceNote(ServerPlayer p) {
        long n = Math.round((bloodPrice(p) - 1) * 100);
        return n >= 1 ? " §c· 피의 대가 +" + n + "%" : "";
    }

    /**
     * 핏빛 기운 (4틱마다 — JobTraits14 · 15 의 tick): 잃은 체력 40% 부터 8틱마다 몸에서 피어오르는 검붉은 연기 · 핏방울 불티 (잃을수록 짙고 많음), 75% 부터 40틱마다 가슴의
     * 심장 고동 (붉은 고리 · 낮은 고동 소리). 주인 1인칭에는 손 둘레의 붉은 불티만
     */
    static void bloodAura(ServerPlayer sp, Jobs.Job j, long now) {
        bloodAura(sp, j, now, BLOOD, BLOOD_CORE);
    }

    /** 같은 것 — 빛 · 심지 색을 정함 (2026-12-26 다크 나이트: 창백한 청백 명계불 — 잃을수록 짙게 피어오름) */
    static void bloodAura(ServerPlayer sp, Jobs.Job j, long now, double[] glow, double[] core) {
        if (now % 8 != 0 || sp.isSpectator() || trait(j, "price", 0) <= 0 || !RpgHealth.isRpgMode(sp)) return;
        double lost = lostFrac(sp);
        if (lost < 0.4) return;
        double k = Math.min(1, (lost - 0.4) / 0.5);
        ServerLevel level = sp.level();
        Vec3 c = chest(sp);
        JobFx.smoke(level, V.up(sp.position(), 0.8), 0.6 + 0.5 * k, glow, core, 0.6, JobFx.hide1p(sp).with("dir", V.UP, "speed", 0.5, "alpha", 0.3 + 0.4 * k, "vel",
                RuneKit.bodyVel(sp)));
        int n = 1 + (int) Math.round(3 * k);
        for (int i = 0; i < n; i++) {
            double a = Kit.rand() * TAU;
            Vec3 at = V.up(V.add(sp.position(), new Vec3(Math.cos(a), 0, Math.sin(a)), 0.45), 0.3 + Kit.rand() * 1.4);
            SkillFx.fx(level, "rpg:arrow_spark", at, Opt.of("dir", V.UP, "speed", 0.8, "size", 0.12, "grow", 0.5, "life", 0.45, "color", i % 2 == 0 ? glow : core,
                    "alpha", 0.95));
        }
        RuneKit.Hand h = RuneKit.handOf(sp);
        SkillFx.fx(level, "rpg:arrow_spark", V.up(h.hand(), 0.1), JobFx.only1p(sp).with("dir", V.UP, "speed", 0.6, "size", 0.08, "grow", 0.4, "life", 0.35, "color",
                core, "alpha", 0.9));
        if (lost >= 0.75 && now % 40 == 0) {
            SkillFx.shock(level, c, core, 0.9, 0.35);
            JobFx.burst(level, c, 0.6, glow, core, 0.25, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp)));
            SkillFx.play(level, "entity.warden.heartbeat", sp.position(), 1.0, 0.7);
        }
    }

    // ------------------------------------------------------------ 2026-12-23 워록 「피의 갈망」 · 체력 소모 (다크 나이트도)

    /** 체력 소모의 바닥 (최대 체력의 몫 — trait.floor, 없으면 0.2) */
    static double floorOf(Jobs.Job j) {
        return trait(j, "floor", 0.2);
    }

    /**
     * 체력 소모 (사용자 "체력을 쓸때 현재 체력에 80%까지 닳게 할거고 그 이하로는 자해가 안됨" · 카드 "최대 체력 20%가 바닥"): 지금 체력 × frac 을 깎음 — 최대 체력 ×
     * floor 아래로는 깎지 않음 (바닥이면 0 · 스킬은 그대로 나감). 가슴에서 피가 터지고 내 체력 숫자. 깎은 양
     */
    static double payBlood(ServerPlayer sp, Jobs.Job j, double frac) {
        return payBlood(sp, j, frac, BLOOD, BLOOD_CORE, "entity.player.hurt_sweet_berry_bush");
    }

    /** 같은 것 — 가슴에서 터지는 빛 · 심지 색 · 소리를 정함 (2026-12-26 다크 나이트: 피 대신 창백한 명계불이 터짐 · 혼이 빠지는 소리) */
    static double payBlood(ServerPlayer sp, Jobs.Job j, double frac, double[] glow, double[] core, String sound) {
        if (sp == null || !RpgHealth.isRpgMode(sp) || !(frac > 0) || sp.isDeadOrDying()) return 0;
        double hp = sp.getHealth();
        double room = hp - RpgHealth.maxOf(sp) * floorOf(j);
        double amount = Math.min(hp * Math.min(1, frac), room);
        if (!(amount > 0.05)) return 0;
        double got = RpgHealth.payHp(sp, amount);
        if (got > 0) {
            ServerLevel level = sp.level();
            Vec3 c = chest(sp);
            JobFx.burst(level, c, 0.5 + Math.min(0.6, frac), glow, core, 0.25, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp)));
            SkillFx.sparks(level, c, core, 6 + (int) Math.round(frac * 12), 3.0);
            SkillFx.play(level, sound, sp.position(), 0.7, 0.6);
            DamageNumbers.show(sp, got, DamageNumbers.Style.PLAYER, "", 0);
        }
        return got;
    }

    /** 피의 창세록 동안인지 */
    public static boolean revelOn(ServerPlayer sp) {
        State st = sp == null ? null : STATES.get(sp.getUUID());
        return st != null && st.revelUntil > Tasks.now();
    }

    /** 피의 창세록을 ticks 동안 */
    static void revelStart(ServerPlayer sp, int ticks) {
        State st = of(sp);
        st.revelFrom = Tasks.now();
        st.revelUntil = Tasks.now() + Math.max(1, ticks);
    }

    /** 피의 창세록이 남은 틱 (0 = 아님) */
    static int revelLeft(ServerPlayer sp) {
        State st = sp == null ? null : STATES.get(sp.getUUID());
        return st == null ? 0 : (int) Math.max(0, st.revelUntil - Tasks.now());
    }

    /** 창세록 중이면 그 스킬의 체력 소모 × costUp (피의 창세록 costUp — 1.5) */
    static double costOf(ServerPlayer sp, Jobs.Job j, double base) {
        if (!revelOn(sp)) return base;
        Jobs.Skill u = j == null ? null : j.skill(REVEL);
        return base * (u == null ? 1.5 : u.num("costUp", 1.5));
    }

    /** RpgCombat.dealtMult: 블러드 윙 동안 1 + amp (창세록 중 ultAmp) — 워록이 아니거나 날개가 없으면 1 */
    static double wingsMult(ServerPlayer p) {
        if (p == null || !JobTraits.stanceOn(p, WINGS)) return 1;
        Jobs.Job j = jobIf(p, WK);
        Jobs.Skill k = j == null ? null : j.skill(WINGS);
        if (k == null) return 1;
        return 1 + (revelOn(p) ? k.num("ultAmp", 1.0) : k.num("amp", 0.6));
    }

    /**
     * DamageNumbers.hitHook: 피의 창세록 동안 들어간 피해 × steal 흡혈 (나에게 — 파티 회복 기여로 세지 않음). 2026-12-26 사용자 "모피흡 비중을 낮춰" · "특히 워록":
     * 10% → 5% · 1초에 최대 체력 3% 까지 (JobLeech — 모든 직업 흡혈 합, 블러드 체인과 같은 칸)
     */
    private static void revelSteal(net.minecraft.world.entity.Entity a, LivingEntity v, double dealt) {
        if (!(a instanceof ServerPlayer sp) || v == null || v == sp || !(dealt > 0) || v instanceof Player || !revelOn(sp)) return;
        Jobs.Job j = jobIf(sp, WK);
        Jobs.Skill u = j == null ? null : j.skill(REVEL);
        double amount = dealt * (u == null ? 0.05 : u.num("steal", 0.05));
        if (!(amount > 0)) return;
        boolean full = sp.getHealth() >= sp.getMaxHealth(); // 가득이면 칸을 쓰지 않음 (JobLeech — 잼 기록은 함)
        int prev = Tasks.actor(-1);
        try {
            JobLeech.heal(sp, amount, JobLeech.cap(), "warlock_ult", true);
        } finally {
            Tasks.actor(prev);
        }
        if (full) return;
        if (RuneKit.fxQuota("warlockSteal", 6) && v.level() instanceof ServerLevel level) {
            Vec3 b = Kit.bodyPoint(v);
            JobFx.soulFly(level, b, chest(sp), 9 + Kit.rand() * 3, 0.18, BLOOD, BLOOD_CORE, Opt.empty());
        }
    }

    /**
     * SkillBarNet.skillHook: 스킬을 씀 — 「피의 갈망」 체력이 low (10%) 미만이면 최대 체력 × heal 회복 (healCd 초에 한 번 — 사용자 "패시브 회복량은 한 10%~20%" ·
     * "패시브에 쿨타임을 주고 싶음 30~40초 정도")
     */
    static void onSkill(ServerPlayer sp) {
        Jobs.Job j = jobIf(sp, WK);
        if (j == null || !RpgHealth.isRpgMode(sp) || sp.isDeadOrDying()) return;
        double max = RpgHealth.maxOf(sp);
        if (sp.getHealth() >= max * trait(j, "low", 0.1)) return;
        State st = of(sp);
        long now = Tasks.now();
        if (now < st.healReady) return;
        st.healReady = now + Math.round(trait(j, "healCd", 35) * 20);
        int prev = Tasks.actor(-1);
        try {
            JobTraits4.heal(sp, max * trait(j, "heal", 0.15));
        } finally {
            Tasks.actor(prev);
        }
        ServerLevel level = sp.level();
        Vec3 c = chest(sp);
        JobFx14.heart(level, V.up(c, 0.9), 0.7, 0, 7, 0.6, false, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp)), BLOOD, BLOOD_CORE);
        RuneKit.novaRing(level, V.up(sp.position(), 0.1), 0.5, 3.0, BLOOD, BLOOD_CORE, Opt.of("life", 0.4));
        for (int i = 0; i < 10; i++) {
            double a = i * TAU / 10;
            Vec3 from = V.up(V.add(sp.position(), new Vec3(Math.cos(a), 0, Math.sin(a)), 2.2), 0.3 + Kit.rand() * 1.2);
            JobFx.soulFly(level, from, c, 8 + i * 0.5, 0.22, BLOOD, BLOOD_CORE, Opt.empty());
        }
        SkillFx.play(level, "entity.warden.heartbeat", sp.position(), 1.4, 1.2);
        SkillFx.play(level, "entity.player.levelup", sp.position(), 0.5, 1.6);
        Notify.notify(sp, "§4§l" + traitName(j) + " §7— 체력 +" + Math.round(trait(j, "heal", 0.15) * 100) + "% §8(" + Math.round(trait(j, "healCd", 35)) + "초)", 40);
    }

    /** 특성 이름 (없으면 빈 말) */
    private static String traitName(Jobs.Job j) {
        return j == null || j.trait() == null ? "" : j.trait().name();
    }

    /** 시험: 「피의 갈망」 회복이 다시 되는 틱 (0 = 바로) */
    public static long healReady(ServerPlayer sp) {
        State st = STATES.get(sp.getUUID());
        return st == null ? 0 : st.healReady;
    }

    // ------------------------------------------------------------ 게이지 · 태세 · 틱

    /** 게이지: 워록 = 잃은 체력 % (0 ~ 100 — 4틱마다 셈 · 피의 대가의 몫) */
    static int gaugeValue(ServerPlayer sp, Jobs.Job j) {
        return (int) Math.round(lostFrac(sp) * 100);
    }

    /** 태세 연출 (JobTraits.stanceFx — 8틱마다): 2026-12-27 배틀 프레이어 · 버터플라이 댄스 (PriestLine) · 블러드 윙 (WarlockSkills 의 날개가 그림) */
    static boolean stanceFx(ServerPlayer sp, Jobs.Job j, String stance) {
        if (PriestLine.stanceFx(sp, j, stance)) return true;
        return BOND.equals(stance) || WINGS.equals(stance);
    }

    /** 태세가 끝남: 소울본드 → 리본을 끊음 · 블러드 윙 → 날개를 접음 */
    static void stanceEnded(ServerPlayer sp, String id) {
        if (WINGS.equals(id)) {
            WarlockSkills.wingsEnded(sp);
            return;
        }
        PriestLine.stanceEnded(sp, id); // 2026-12-27 배틀 프레이어 날개 · 버터플라이 댄스 나비
        if (!BOND.equals(id)) return;
        BONDS.values().removeIf(s -> s.equals(sp.getUUID()));
        State st = STATES.get(sp.getUUID());
        if (st != null) st.bondTo = null;
    }

    /** 4틱마다 (JobTraits.tick): 워록 — 핏빛 기운 · 게이지 (잃은 체력) · 피의 창세록 기운 (WarlockSkills.revelTick) */
    static void tick(ServerPlayer sp, Jobs.Job j, long now) {
        if (PriestLine.line(j)) PriestLine.tick(sp, j, now);
        if (!WK.equals(j.id())) return;
        bloodAura(sp, j, now);
        State st = of(sp);
        int lost = gaugeValue(sp, j);
        if (lost != st.lost) {
            st.lost = lost;
            JobTraits.sendGauge(sp, false);
        }
        if (revelOn(sp)) WarlockSkills.revelTick(sp, j, now, revelLeft(sp));
    }

    /** 서버 틱마다: 페탈 베일 (2틱마다 — 깨지거나 끝나면 터짐 · 도는 꽃잎) · 소울본드 리본 (4틱마다) · 끝난 것 지움 */
    private static void tickGlobal(MinecraftServer server) {
        long now = Tasks.now();
        if (!VEILS.isEmpty() && now % 2 == 0) {
            for (Iterator<Map.Entry<UUID, Veil>> it = VEILS.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<UUID, Veil> en = it.next();
                Veil v = en.getValue();
                ServerPlayer t = server.getPlayerList().getPlayer(en.getKey());
                if (t == null || !t.isAlive()) {
                    it.remove();
                    continue;
                }
                if (now < v.from()) continue;
                boolean broken = now >= v.from() + 2 && RpgHealth.shieldOf(t) <= 0.01;
                if (broken || now >= v.until()) {
                    it.remove();
                    veilBurst(t, v);
                    continue;
                }
                if (now % 4 == 0) drawVeil(t, now);
            }
        }
        if (!BONDS.isEmpty() && now % 4 == 0) drawBonds(server, now);
        if (now % 20 == 0) {
            if (!BLOOM.isEmpty()) BLOOM.values().removeIf(t -> t <= now);
            FIELDS.removeIf(f -> f.until + 40 < now);
        }
    }

    /** 감싼 꽃잎: 몸 둘레를 도는 꽃잎 여섯 (높이를 달리) · 발밑 작은 연꽃 (8틱마다) */
    private static void drawVeil(ServerPlayer t, long now) {
        ServerLevel level = t.level();
        Vec3 base = t.position();
        Vec3 vel = RuneKit.bodyVel(t);
        for (int i = 0; i < 6; i++) {
            double a = now * 0.32 + i * TAU / 6;
            double h = 0.35 + (i % 3) * 0.55 + Math.sin(now * 0.2 + i) * 0.12;
            Vec3 p = V.up(V.add(base, new Vec3(Math.cos(a), 0, Math.sin(a)), 0.82), h);
            Vec3 tan = V.unit(new Vec3(-Math.sin(a), 0.12, Math.cos(a)));
            petal(level, p, tan, 5.0, 0.15, 0.24, Opt.of("vel", vel));
        }
        if (now % 8 == 0) JobFx14.lotus(level, V.up(base, 0.07), 1.15, 3, 3, 0.45, true, Opt.of("alpha", 0.7, "vel", vel), PETAL, PETAL_CORE);
    }

    /** 소울본드 리본: 세인트 가슴 → 아군 가슴의 금빛 리본 · 그 위를 흐르는 꽃잎 · 둘의 머리 위 작은 연꽃 (16틱마다) */
    private static void drawBonds(MinecraftServer server, long now) {
        for (Iterator<Map.Entry<UUID, UUID>> it = BONDS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, UUID> en = it.next();
            ServerPlayer ally = server.getPlayerList().getPlayer(en.getKey());
            ServerPlayer s = server.getPlayerList().getPlayer(en.getValue());
            if (ally == null || s == null || !JobTraits.stanceOn(s, BOND)) {
                it.remove();
                continue;
            }
            if (ally.level() != s.level() || s.distanceTo(ally) > 24) continue;
            ServerLevel level = s.level();
            Vec3 a = chest(s);
            Vec3 b = chest(ally);
            JobFx.beam(level, a, b, GOLD, GOLD_CORE, 2.0, 0.26, Opt.of("alpha", 0.6, "fade", 0.3));
            if (now % 8 == 0) {
                double t = Kit.rand();
                Vec3 p = V.lerp(a, b, t);
                Vec3 d = V.sub(b, a);
                double len = V.len(d);
                if (len > 0.5) petal(level, p, V.scale(d, 1 / len), 2.5, 0.14, 0.5, Opt.empty());
            }
            if (now % 16 == 0) {
                for (ServerPlayer o : new ServerPlayer[] {s, ally}) {
                    JobFx14.lotus(level, V.up(o.position(), o.getBbHeight() + 0.45), 0.42, 3, 3, 0.85, true, (o == s ? JobFx.hide1p(s) : Opt.empty()).with("alpha", 0.85,
                            "vel", RuneKit.bodyVel(o)), GOLD, GOLD_CORE);
                }
            }
        }
    }
}
