package mmorpg.fabric.job;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Jobs;
import mmorpg.core.Weapon;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneProps;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-27 사제 · 세인트 배틀 힐러 (사용자 "세인트랑 사제 1차 리메이크" · 카드 "배틀 힐러" · "스킬 열 개 모두 새로" · "사제랑 각성 둘다 마력챔으로 … 평타는 중거리") 와
 * 워록 평타 없음 (사용자 "워록 평타는 없애고 스킬 1이 사실상 무한 지속이잖아 그걸 평타 대용으로"): 사제 줄기가 함께 쓰는 것 —
 * <ul>
 * <li>홀 평타 = 빛 탄 (세인트는 꽃잎 탄): 근접 참격 대신 trait bolt (8) 칸까지 날아가 닿으면 평타 한 번 (마법 피해 — RpgCombat.castHit). 배틀 프레이어 동안은 빛의 창
 * 셋 (가운데 + 양옆 spread° · reach 칸 · 꿰뚫음) · 세 번째마다 맞은 적에게 작은 빛 기둥 (평타의 pillar 배). 워록은 홀 평타가 없음 (안내만)</li>
 * <li>은총: 직업 스킬 · 홀 평타가 적을 맞히면 둘레 graceRange 칸에서 체력 비율이 가장 낮은 아군 (나 포함) 에게 빛이 날아가 회복 — 스킬은 배율 1당 grace (스킬의 grace 가
 * 있으면 그 값을 맞힌 몫만큼), 홀 평타는 한 대에 graceBasic (graceCd 틱에 한 번). 넘친 만큼 overFor 틱 보호막 (최대 체력 × overCap 까지)</li>
 * <li>신앙: 직업 스킬이 적을 맞히면 시전마다 +1 (최대 max) · 가득 찬 채 쓴 다음 공격 스킬은 축복 — 은총이 둘레 blessRange 칸 아군 모두에게 · blessFor 틱 가하는 피해
 * + bless (RpgCombat.dealtMult)</li>
 * <li>세인트 꽃씨: 직업 스킬 · 홀 평타 (나비 포함) 가 맞힌 적 머리 위 꽃봉오리 +1 (최대 seedMax · seedFor 틱) — 가득이면 피며 터짐 (위력 × bloom · 마법 · 둘레
 * bloomRange 칸 아군 모두 최대 체력 × bloomHeal 회복). 엘리시움 블룸 동안은 피지 않고 모임 ({@link #holdBlooms})</li>
 * <li>세인트 버터플라이 댄스 (태세): 쉬는 빛의 나비가 맞은 적에게 날아가 한 번 더 침 (평타 × ratio · 꽃씨 +1) → 가장 다친 아군에게 날아가 회복 (allyHeal) → back 틱 뒤
 * 다시 맴돎</li>
 * </ul>
 */
public final class PriestLine {
    private PriestLine() {}

    static final String PR = "priest";
    static final String SA = JobTraits14.SA;
    static final String WK = JobTraits14.WK;
    /** 배틀 프레이어 (태세 — 예전 성흔 자리) · 버터플라이 댄스 (태세 — 예전 소울본드 자리) */
    /** 2026-12-27 배틀 프레이어 = 2차 세인트 (빛의 성녀) 의 넷째 칸 · 버터플라이 댄스 = 1차 사제 (꽃의 성녀) 의 넷째 칸 (사용자 "1차를 꽃의 성녀로 하고 2차를 빛의 성녀로") */
    static final String PRAYER = "saint_bond";
    static final String DANCE = "priest_stigma";

    /** 성광 (금빛 · 새벽빛 — 성광 묶음 HOLY), 꽃잎 (꽃잎 묶음 PETALS), 잎빛 */
    static final double[] GOLD = PriestSkills.GOLD;
    static final double[] DAWN = PriestSkills.DAWN;
    static final double[] PETAL = JobTraits14.PETAL;
    static final double[] PETAL_CORE = JobTraits14.PETAL_CORE;
    static final double[] LEAF = JobTraits14.LEAF;
    static final double[] LEAF_CORE = JobTraits14.LEAF_CORE;
    /** 3D 빛의 창 (얼음 여왕의 창 꼴을 금빛으로) — 날 · 홈 */
    static final double[] SPEAR_BLADE = {1.0, 0.86, 0.46};
    static final double[] SPEAR_GROOVE = {1.0, 0.98, 0.86};
    /** 얼음 여왕의 창: 쥔 곳에서 촉 끝까지 (픽셀) */
    static final double SPEAR_TIP_PX = 31.95 - 2.4;

    /** 빛 탄 · 꽃잎 탄이 나는 빠르기 (칸/초) */
    static final double BOLT_SPEED = 34;
    /** 은총의 빛이 아군에게 나는 빠르기 (칸/초) */
    static final double GRACE_SPEED = 28;

    static final class State {
        int cast;
        long graceReady;
        Pending pending;
        int prayerShots;
        final long[] flies = new long[3];
        LightWings prayerWings;
        long tipShown = -100000;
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

    /** 세인트 꽃씨 (세인트 · 적마다) */
    static final class Seed {
        final UUID saint;
        final LivingEntity e;
        int n;
        long until;

        Seed(UUID saint, LivingEntity e) {
            this.saint = saint;
            this.e = e;
        }
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    /** 세인트 꽃씨: "세인트|적" → 꽃씨 */
    private static final Map<String, Seed> SEEDS = new HashMap<>();
    /** 축복 (가하는 피해 +): 사람 → {끝 틱, 몫} */
    private static final Map<UUID, double[]> BLESS = new HashMap<>();
    /** 엘리시움 블룸 동안 꽃씨가 피지 않는 세인트 */
    private static final Set<UUID> HOLD = new HashSet<>();

    static void init() {
        RpgCombat.basicKind = (p, w) -> kind(p, w);
        RpgCombat.basicOverride = PriestLine::fire;
        RpgCombat.addWeaponHitHook(PriestLine::onWeaponHit);
        java.util.function.ToDoubleFunction<ServerPlayer> dm = RpgCombat.dealtMult;
        RpgCombat.dealtMult = p -> dm.applyAsDouble(p) * blessMult(p);
        java.util.function.ToDoubleBiFunction<ServerPlayer, Weapon> bm = RpgCombat.basicMult;
        RpgCombat.basicMult = (p, w) -> bm.applyAsDouble(p, w) * prayerMult(p, w);
        ServerTickEvents.END_SERVER_TICK.register(PriestLine::tickGlobal);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            STATES.clear();
            SEEDS.clear();
            BLESS.clear();
            HOLD.clear();
        });
    }

    private static State of(ServerPlayer sp) {
        return STATES.computeIfAbsent(sp.getUUID(), k -> new State());
    }

    static void reset(ServerPlayer sp) {
        State st = STATES.remove(sp.getUUID());
        if (st != null && st.prayerWings != null) st.prayerWings.end();
        forgetSeeds(sp.getUUID());
        HOLD.remove(sp.getUUID());
    }

    static void forget(UUID id) {
        STATES.remove(id);
        forgetSeeds(id);
        BLESS.remove(id);
        HOLD.remove(id);
    }

    static void lifeEnded(UUID id) {
        State st = STATES.get(id);
        if (st != null) {
            st.pending = null;
            st.prayerShots = 0;
            java.util.Arrays.fill(st.flies, 0);
            if (st.prayerWings != null) st.prayerWings.end();
            st.prayerWings = null;
        }
        BLESS.remove(id);
        HOLD.remove(id);
    }

    private static void forgetSeeds(UUID saint) {
        String p = saint + "|";
        SEEDS.keySet().removeIf(k -> k.startsWith(p));
    }

    /** 사제 줄기 (사제 · 세인트) */
    static boolean line(Jobs.Job j) {
        return j != null && (PR.equals(j.id()) || SA.equals(j.id()));
    }

    /** 2026-12-27 꽃의 성녀 = 1차 사제 (벚꽃 탄 · 나비 은총 · 꽃씨 · 버터플라이 댄스) */
    static boolean flower(Jobs.Job j) {
        return j != null && PR.equals(j.id());
    }

    /** 2026-12-27 빛의 성녀 = 2차 세인트 (빛 탄 · 빛 은총 · 성흔 · 배틀 프레이어) */
    static boolean light(Jobs.Job j) {
        return j != null && SA.equals(j.id());
    }

    static double trait(Jobs.Job j, String key, double fallback) {
        return j == null || j.trait() == null ? fallback : j.trait().def().numOr(key, fallback);
    }

    /** 홀 끝 (손 앞) */
    static Vec3 tip(ServerPlayer sp) {
        RuneKit.Hand h = RuneKit.handOf(sp);
        return V.up(V.add(h.hand(), h.f(), 0.45), 0.25);
    }

    static Vec3 chest(LivingEntity p) {
        return V.up(p.position(), p.getBbHeight() * 0.62);
    }

    /**
     * 누르는 쪽 (세라핌 차지 · 블로섬 블링크 — 움직임 입력 RpgMount.lastInput): 앞뒤 · 옆 키를 보는 쪽 (수평) 기준으로 · 아무것도 누르지 않으면 (입력을 모르면) 앞
     */
    static Vec3 pressDir(ServerPlayer sp) {
        Vec3 f = Kit.facingOf(sp);
        net.minecraft.world.entity.player.Input in = mmorpg.fabric.mob.RpgMount.lastInput(sp.getUUID());
        if (in == null) return f;
        double z = (in.forward() ? 1 : 0) - (in.backward() ? 1 : 0);
        double x = (in.right() ? 1 : 0) - (in.left() ? 1 : 0);
        if (z == 0 && x == 0) return f;
        return V.unit(V.add(V.scale(f, z), V.rightOf(f), x));
    }

    // ------------------------------------------------------------ 평타 (RpgCombat.basicKind · basicOverride — Slash.once)

    /** 이 사람의 이 근접 무기 평타: 사제 · 세인트의 홀 = 쏨 · 워록의 홀 = 없음 */
    static int kind(ServerPlayer sp, Weapon w) {
        if (w == null || !"scepter".equals(w.type())) return RpgCombat.BASIC_MELEE;
        Jobs.Job j = JobSystem.job(sp);
        if (line(j)) return RpgCombat.BASIC_CAST;
        if (j != null && WK.equals(j.id()) && trait(j, "basic", 1) <= 0) return RpgCombat.BASIC_NONE;
        return RpgCombat.BASIC_MELEE;
    }

    /** 휘두름 (Slash.once): 사제 · 세인트 = 1틱 뒤 쏨 (같은 틱의 공격 패킷이 때린 몹을 대상으로) · 워록 = 안내만 */
    static boolean fire(ServerPlayer sp, Weapon w, LivingEntity primary) {
        Jobs.Job j = JobSystem.job(sp);
        if (j != null && WK.equals(j.id())) {
            State st = of(sp);
            long now = Tasks.now();
            if (now - st.tipShown >= 200) {
                st.tipShown = now;
                Notify.notify(sp, "§7워록은 홀 평타가 없습니다 §8— §c" + skillName(j, "warlock_rain") + "§7이 평타 대신", 40);
            }
            return true;
        }
        if (!line(j) || w == null) return false;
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
            Jobs.Job jj = JobSystem.job(sp);
            Weapon held = RpgCombat.weaponOf(sp.getMainHandItem());
            if (!line(jj) || held == null || !held.id().equals(p.w.id())) return;
            if (light(jj) && JobTraits.stanceOn(sp, PRAYER)) prayerVolley(sp, jj, held, p.primary, life);
            else bolt(sp, jj, held, p.primary, life);
        });
        return true;
    }

    private static String skillName(Jobs.Job j, String id) {
        Jobs.Skill k = j == null ? null : j.skill(id);
        return k == null ? id : k.name();
    }

    /** 평타 대상: 눌러서 때린 몹 (사거리 + 1.5 안 · 보이는 곳) → 조준 · 조준 보정 (없으면 null) */
    private static LivingEntity aim(ServerPlayer sp, LivingEntity primary, double range) {
        if (primary != null && primary.isAlive() && !primary.isRemoved() && primary.level() == sp.level() && Kit.canHit(sp, primary)
                && Kit.bodyPoint(primary).distanceTo(sp.getEyePosition()) <= range + 1.5) return primary;
        RpgCombat.Aim a = RpgCombat.aimTarget(sp, range, 6);
        return a.target() != null && Kit.canHit(sp, a.target()) ? a.target() : null;
    }

    /** 빛 탄 (사제) · 꽃잎 탄 (세인트) 한 발: 홀 끝에서 대상의 몸으로 — 닿으면 평타 한 번 · 없으면 사거리 끝 (막힌 곳) 에서 흩어짐 */
    static void bolt(ServerPlayer sp, Jobs.Job j, Weapon w, LivingEntity primary, String life) {
        ServerLevel level = sp.level();
        double range = trait(j, "bolt", 8);
        LivingEntity e = aim(sp, primary, range);
        Vec3 from = tip(sp);
        Vec3 to;
        if (e != null) to = Kit.bodyPoint(e);
        else {
            Vec3 look = sp.getViewVector(1F);
            to = V.add(sp.getEyePosition(), look, Math.max(1.5, Kit.rayDist(level, sp.getEyePosition(), look, range) - 0.2));
        }
        double dist = V.len(V.sub(to, from));
        int ticks = Math.max(1, (int) Math.round(dist / BOLT_SPEED * 20));
        boolean saint = flower(j); // 꽃의 성녀 — 벚꽃 탄
        if (saint) petalBolt(level, from, to, ticks);
        else {
            JobFx.bolt(level, from, to, j, BOLT_SPEED, 0.3, Opt.of("alpha", 0.95));
            JobFx.burst(level, from, 0.28, GOLD, DAWN, 0.18, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp)));
        }
        tail(sp, w, from, to, dist / BOLT_SPEED);
        SkillFx.play(level, saint ? "block.cherry_leaves.place" : "block.amethyst_block.chime", from, saint ? 1.5 : 1.7 + Kit.rand() * 0.2, saint ? 0.55 : 0.4);
        RuneKit.later(ticks, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            if (e != null && e.isAlive() && !e.isRemoved() && e.level() == level && Kit.canHit(sp, e)) {
                Vec3 at = Kit.bodyPoint(e);
                RpgCombat.castHit(sp, e, w, 1.0);
                boltImpact(level, at, saint, Kit.bodyPad(e), RuneKit.entVel(e));
            } else boltImpact(level, to, saint, 0, Vec3.ZERO);
        });
    }

    /**
     * 2027-01-01 탄 뒤로 남는 빛 꼬리 (평타 색 — SlashColors · 카드 "섞기"): 세인트 = 몸통 직업 색 · 심지 든 무기의 색, 사제 (1차) = 든 무기의 색. 꽃 · 빛 탄 그림은 칠한 그림
     * (색을 바꿀 수 없음 — 직업 컨셉 그대로) 이라 무기 색은 이 꼬리에 (참격 판과 같은 그림체 — PhantomArcher.trail2d)
     */
    private static void tail(ServerPlayer sp, Weapon w, Vec3 from, Vec3 to, double travel) {
        mmorpg.core.SlashColors.Tint t = mmorpg.fabric.Slash.tintOf(sp, w);
        if (t != null) PhantomArcher.trail2d(sp.level(), from, to, travel, 0.2, t.body(), t.core());
    }

    /** 꽃잎 탄: 도는 꽃 (분홍 · 크림 속) 하나가 날아가며 꽃잎이 뒤로 흩날림 */
    private static void petalBolt(ServerLevel level, Vec3 from, Vec3 to, int ticks) {
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        if (len < 0.1) return;
        Vec3 u = V.scale(d, 1 / len);
        double life = Math.max(0.05, ticks / 20.0);
        JobFx.cells(level, "jpetal2", JobFx.PETAL, 0, 4, from, life, 10, true, Opt.of("dir", u, "speed", len / life, "size", 0.3, "spin", Kit.rand() * 360, "spinRate",
                900.0, "fade", 0.1), PETAL, PETAL_CORE);
        for (int i = 0; i < 3; i++) {
            Vec3 p = V.lerp(from, to, 0.2 + i * 0.25);
            Vec3 back = V.unit(V.add(V.scale(u, -1), new Vec3((Kit.rand() - 0.5) * 0.8, 0.3 + Kit.rand() * 0.4, (Kit.rand() - 0.5) * 0.8)));
            int at = (int) Math.round(ticks * (0.2 + i * 0.25));
            RuneKit.later(at, () -> JobTraits14.petal(level, p, back, 1.6 + Kit.rand(), 0.11, 0.45, Opt.empty()));
        }
    }

    /** 빛 탄 · 꽃잎 탄이 닿음: 작은 빛 터짐 (세인트는 꽃이 핌) · 반짝임 */
    private static void boltImpact(ServerLevel level, Vec3 at, boolean saint, double pad, Vec3 vel) {
        if (!RuneKit.fxQuota("priestBoltHit", 8)) return;
        if (saint) {
            JobFx14.bloom(level, at, 0.42 + pad * 0.2, 2, 5, 0.32, false, Opt.of("vel", vel), PETAL, PETAL_CORE);
            JobTraits14.petal(level, at, V.unit(new Vec3(Kit.rand() - 0.5, 0.7, Kit.rand() - 0.5)), 2.0, 0.12, 0.4, Opt.empty());
        } else {
            JobFx.burst(level, at, 0.45 + pad * 0.2, GOLD, DAWN, 0.22, Opt.of("vel", vel));
            JobFx.healCross(level, V.up(at, 0.1), 0.16, GOLD, DAWN, 0.3, Opt.of("vel", vel, "alpha", 0.8));
        }
        SkillFx.play(level, saint ? "block.cherry_leaves.break" : "block.amethyst_cluster.hit", at, saint ? 1.4 : 1.5, 0.45);
    }

    /**
     * 배틀 프레이어 동안의 홀 평타: 빛의 창 셋 (보는 쪽 · 양옆 spread°) 이 reach 칸까지 꿰뚫고 날아감 — 맞은 적마다 평타 한 번 (한 적은 한 번 · 평타 피해 + boost 는
     * basicMult), 세 번째 (every) 마다 맞은 적에게 작은 빛 기둥 (평타의 pillar 배)
     */
    static void prayerVolley(ServerPlayer sp, Jobs.Job j, Weapon w, LivingEntity primary, String life) {
        Jobs.Skill k = j.skill(PRAYER);
        if (k == null) {
            bolt(sp, j, w, primary, life);
            return;
        }
        ServerLevel level = sp.level();
        State st = of(sp);
        st.prayerShots++;
        boolean pillar = st.prayerShots % Math.max(1, (int) k.num("every", 3)) == 0;
        double reach = k.num("reach", 10);
        double spread = k.num("spread", 15);
        Vec3 eye = sp.getEyePosition();
        Vec3 look = sp.getViewVector(1F);
        LivingEntity aimed = aim(sp, primary, reach);
        if (aimed != null) look = V.unit(V.sub(Kit.bodyPoint(aimed), eye));
        Vec3 from = tip(sp);
        Set<UUID> struck = new HashSet<>();
        for (int s = -1; s <= 1; s++) {
            Vec3 dir = s == 0 ? look : turnAround(look, spread * s);
            double len = Math.max(1, Kit.rayDist(level, eye, dir, reach) - 0.1);
            Vec3 end = V.add(eye, dir, len);
            JobFx.spearFly(level, from, end, j, 40, 0.55, Opt.of("alpha", s == 0 ? 1.0 : 0.85));
            tail(sp, w, from, end, V.len(V.sub(end, from)) / 40.0);
            for (Kit.LineHit lh : Kit.lineHits(sp, eye, dir, len, 0.6)) {
                LivingEntity e = lh.e();
                if (!struck.add(e.getUUID())) continue;
                int at = Math.max(1, (int) Math.round(lh.t() / 40.0 * 20));
                RuneKit.later(at, () -> {
                    if (!RuneKit.sameLife(sp, life) || !e.isAlive() || e.isRemoved()) return;
                    RpgCombat.castHit(sp, e, w, 1.0);
                    Vec3 b = Kit.bodyPoint(e);
                    if (RuneKit.fxQuota("priestPrayerHit", 6)) {
                        JobFx.stab(level, b, 0.5 + Kit.bodyPad(e) * 0.2, j, 0.22, Opt.of("vel", RuneKit.entVel(e)));
                        SkillFx.play(level, "item.trident.hit", b, 1.5, 0.35);
                    }
                    if (pillar) smallPillar(sp, j, w, e, life);
                });
            }
        }
        JobFx.burst(level, from, 0.4, GOLD, DAWN, 0.2, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp)));
        SkillFx.play(level, "item.trident.throw", from, 1.5, 0.45);
        SkillFx.play(level, "block.amethyst_block.chime", from, 1.9, 0.35);
    }

    /** 수평으로 deg 돌린 방향 (높이 몫은 그대로) */
    private static Vec3 turnAround(Vec3 dir, double deg) {
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        double h = V.len(flat);
        if (h < 1e-4) return dir;
        Vec3 t = V.turnY(V.scale(flat, 1 / h), deg);
        return V.unit(new Vec3(t.x * h, dir.y, t.z * h));
    }

    /** 배틀 프레이어 세 번째 평타: 맞은 적 위 하늘에서 작은 빛 기둥이 꽂힘 (평타의 pillar 배 — 3틱 뒤) */
    private static void smallPillar(ServerPlayer sp, Jobs.Job j, Weapon w, LivingEntity e, String life) {
        Jobs.Skill k = j.skill(PRAYER);
        double ratio = k == null ? 1.5 : k.num("pillar", 1.5);
        ServerLevel level = sp.level();
        Vec3 g = new Vec3(e.getX(), e.getY(), e.getZ());
        beamDown(level, g, 7 + e.getBbHeight(), 0.85, 0.3);
        RuneKit.later(3, () -> {
            if (!RuneKit.sameLife(sp, life) || !e.isAlive() || e.isRemoved()) return;
            RpgCombat.bonusHit(sp, e, w, ratio);
            if (e.level() instanceof ServerLevel el) {
                JobFx.burst(el, V.up(e.position(), 0.4), 0.8 + Kit.bodyPad(e) * 0.3, GOLD, DAWN, 0.3, Opt.empty());
                JobFx.ring(el, V.up(e.position(), 0.08), 1.2 + Kit.bodyPad(e), j, false, 0.4, Opt.of("alpha", 0.8));
                SkillFx.play(el, "block.respawn_anchor.deplete", e.position(), 1.6, 0.45);
            }
        });
    }

    /** 하늘에서 내리꽂는 빛기둥 (굵은 광선 — 성광 묶음): 땅 g 위 h 칸에서 g 까지 · 굵기 width */
    static void beamDown(ServerLevel level, Vec3 g, double h, double width, double life) {
        JobFx.beam(level, V.up(g, h), V.up(g, 0.1), GOLD, DAWN, Math.max(1.5, width * 4), life, Opt.of("alpha", 0.95));
    }

    /** 배틀 프레이어 동안 평타 × (1 + boost) — 홀만 */
    private static double prayerMult(ServerPlayer sp, Weapon w) {
        if (sp == null || w == null || !"scepter".equals(w.type()) || !JobTraits.stanceOn(sp, PRAYER)) return 1;
        Jobs.Job j = JobSystem.job(sp);
        Jobs.Skill k = j == null || !light(j) ? null : j.skill(PRAYER);
        return k == null ? 1 : 1 + k.num("boost", 0.6);
    }

    // ------------------------------------------------------------ 평타가 맞음 (RpgCombat 맞힘 훅): 은총 · 꽃씨 · 나비

    private static void onWeaponHit(ServerPlayer sp, LivingEntity victim, Weapon w, RpgCombat.WeaponBonus bonus) {
        if (sp == null || victim == null || w == null || !"scepter".equals(w.type()) || RpgCombat.bonusHitting()) return;
        Jobs.Job j = JobSystem.job(sp);
        if (!line(j)) return;
        State st = of(sp);
        long now = Tasks.now();
        if (now >= st.graceReady) {
            st.graceReady = now + Math.max(1, (int) trait(j, "graceCd", 10));
            Jobs.Skill pk = light(j) && JobTraits.stanceOn(sp, PRAYER) ? j.skill(PRAYER) : null;
            double g = pk != null ? pk.num("graceBasic", 0.02) : trait(j, "graceBasic", 0.01);
            grace(sp, j, g, Kit.bodyPoint(victim), null);
        }
        seed(sp, j, victim, 1, true); // 꽃씨 (꽃의 성녀) · 성흔 (빛의 성녀)
        if (flower(j)) butterfly(sp, j, victim);
    }

    // ------------------------------------------------------------ 직업 스킬 시전 (PriestSkills · SaintSkills)

    /** 직업 스킬 한 번 (begin 이 만듦): 은총 몫 · 축복 · 신앙을 준 적 있는지 · 은총이 나간 사건 */
    static final class Cast {
        final ServerPlayer sp;
        final Jobs.Job j;
        final Jobs.Skill k;
        final boolean blessed;
        final double graceAll;
        final double total;
        final String life;
        boolean faithGiven;
        boolean blessGiven;
        final Set<Integer> events = new HashSet<>();

        Cast(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, boolean blessed, double graceAll) {
            this.sp = sp;
            this.j = j;
            this.k = k;
            this.blessed = blessed;
            this.graceAll = graceAll;
            this.total = Math.max(1e-6, k.total());
            this.life = RuneKit.lifeToken(sp);
        }

        /**
         * 사건 event (배율 mult — 한 번의 기둥 · 창 비 한 차례) 의 피해가 적 e 에게 들어감: 사건마다 처음 한 번 은총 (graceAll × mult ÷ 배율 합) · 시전에서 처음이면 신앙 +1,
         * 세인트는 그 적 꽃씨 +1 · 나비
         */
        void landed(int event, double mult, LivingEntity e) {
            if (!RuneKit.sameLife(sp, life)) return;
            if (events.add(event)) grace(sp, j, graceAll * mult / total, e == null ? chest(sp) : Kit.bodyPoint(e), this);
            if (!faithGiven) {
                faithGiven = true;
                addFaith(sp, j, 1);
            }
            if (e != null) {
                seed(sp, j, e, 1); // 꽃씨 (꽃의 성녀) · 성흔 (빛의 성녀)
                if (flower(j)) butterfly(sp, j, e);
            }
        }
    }

    /**
     * 공격 직업 스킬을 씀 (스킬 함수 처음): 신앙이 가득이면 이 시전은 축복 (신앙을 모두 씀). 은총 몫 = 스킬의 grace (강화 반영) · 없으면 배율 합 × trait grace
     */
    static Cast begin(ServerPlayer sp, Jobs.Job j, Jobs.Skill k) {
        State st = of(sp);
        st.cast++;
        int max = j.trait() == null ? 5 : Math.max(1, j.trait().max());
        boolean blessed = k.total() > 0 && JobTraits4.faith(sp) >= max;
        if (blessed) {
            JobTraits4.setFaith(sp, 0);
            ServerLevel level = sp.level();
            JobFx.halo(level, V.up(sp.position(), sp.getBbHeight() + 0.45), 0.55, GOLD, DAWN, 0.8, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp)));
            JobFx.aura(sp, GOLD, DAWN, 2.6, 0.6, 0.8);
            JobFx.eyeRing(sp, j, 2.4, 0.9, 0.45);
            SkillFx.play(level, "block.beacon.power_select", sp.position(), 1.6, 0.7);
        }
        double g = k.def().has("grace") ? JobUpgrades.num(sp, k, "grace", 0.06) : k.total() * trait(j, "grace", 0.015);
        return new Cast(sp, j, k, blessed, g);
    }

    /** 신앙 +n (최대 max): 손에 작은 십자 · 가득이면 눈앞 고리 · 종소리 */
    static void addFaith(ServerPlayer sp, Jobs.Job j, int n) {
        int max = j.trait() == null ? 5 : Math.max(1, j.trait().max());
        int cur = JobTraits4.faith(sp);
        if (cur >= max) return;
        int next = Math.min(max, cur + n);
        JobTraits4.setFaith(sp, next);
        ServerLevel level = sp.level();
        RuneKit.Hand h = RuneKit.handOf(sp);
        JobFx.healCross(level, V.up(h.hand(), 0.3), 0.14, GOLD, DAWN, 0.45, JobFx.hide1p(sp).with("vel", V.add(RuneKit.bodyVel(sp), new Vec3(0, 0.8, 0))));
        if (next == max) {
            JobFx.eyeRing(sp, j, 2.4, 0.7, 0.4);
            SkillFx.play(level, "block.amethyst_block.chime", sp.position(), 1.4, 0.8);
            Notify.notify(sp, "§e§l신앙 " + max + " §7— 다음 직업 스킬이 §e축복§7 (아군 모두 회복 · 주는 피해 +" + Math.round(trait(j, "bless", 0.05) * 100) + "%)", 40);
        }
    }

    // ------------------------------------------------------------ 은총 · 축복 · 넘침

    /**
     * 은총: amount (최대 체력 몫) — 보통은 둘레 graceRange 칸에서 체력 비율이 가장 낮은 아군 하나 (나 포함), 축복 시전 (cast.blessed) 이면 둘레 blessRange 칸 아군
     * 모두 + 처음 한 번 가하는 피해 + bless. from (맞은 적) 에서 빛이 날아가 닿을 때 회복 (넘치면 보호막)
     */
    static void grace(ServerPlayer sp, Jobs.Job j, double amount, Vec3 from, Cast cast) {
        if (!(amount > 0) || sp.isRemoved() || sp.isDeadOrDying()) return;
        boolean blessed = cast != null && cast.blessed;
        if (blessed) {
            boolean first = !cast.blessGiven;
            cast.blessGiven = true;
            for (ServerPlayer o : JobTraits4.allies(sp, sp.position(), trait(j, "blessRange", 10))) {
                graceTo(sp, j, o, amount, from);
                if (first) blessOn(sp, j, o);
            }
            return;
        }
        ServerPlayer best = lowest(sp, sp.position(), trait(j, "graceRange", 10));
        if (best != null) graceTo(sp, j, best, amount, from);
    }

    /** 둘레 r 칸 아군 (나 포함) 중 체력 비율이 가장 낮은 사람 (모두 가득이면 처음 찾은 사람 — 없으면 나) */
    static ServerPlayer lowest(ServerPlayer sp, Vec3 c, double r) {
        ServerPlayer best = null;
        double ratio = Double.MAX_VALUE;
        for (ServerPlayer o : JobTraits4.allies(sp, c, r)) {
            if (!RpgHealth.isRpgMode(o) || o.isDeadOrDying()) continue;
            // 같은 비율이면 나보다 아군 먼저 (나는 비율에 0.1% 를 더해 견줌 — 힐러가 같은 처지의 아군을 두고 자신을 고치지 않게)
            double q = o.getHealth() / Math.max(1e-6, o.getMaxHealth()) + (o == sp ? 0.001 : 0);
            if (q < ratio - 1e-9) {
                ratio = q;
                best = o;
            }
        }
        return best != null ? best : sp;
    }

    /** 은총의 빛 하나가 from → to 의 가슴으로 날아가 닿으면 회복 (to 최대 체력 × amount · 넘치면 보호막) */
    private static void graceTo(ServerPlayer sp, Jobs.Job j, ServerPlayer to, double amount, Vec3 from) {
        ServerLevel level = sp.level();
        Vec3 dest = chest(to);
        int ticks = 1;
        if (from != null && to.level() == level) {
            double d = V.len(V.sub(dest, from));
            ticks = Math.max(1, (int) Math.round(d / GRACE_SPEED * 20));
            if (RuneKit.fxQuota("priestGraceFly" + sp.getId(), 3)) {
                boolean saint = flower(j); // 꽃의 성녀 — 나비 은총
                if (saint) JobFx14.flyTo(level, from, dest, ticks, 0.2, 0.5, Opt.of("alpha", 0.9), GOLD, JobTraits14.GOLD_CORE);
                else JobFx.bolt(level, from, dest, GOLD, DAWN, GRACE_SPEED, 0.2, Opt.of("alpha", 0.85));
            }
        }
        String life = RuneKit.lifeToken(sp);
        RuneKit.later(ticks, () -> {
            if (!RuneKit.sameLife(sp, life) || to.isRemoved() || to.isDeadOrDying()) return;
            healOver(sp, j, to, RpgHealth.maxOf(to) * amount);
            if (to.level() instanceof ServerLevel tl && RuneKit.fxQuota("priestGraceCross", 6)) {
                JobFx.healCross(tl, V.up(to.position(), to.getBbHeight() + 0.5), 0.22, j, 0.5, (to == sp ? JobFx.hide1p(sp) : Opt.empty()).with("vel",
                        V.add(RuneKit.bodyVel(to), new Vec3(0, 0.6, 0))));
            }
        });
    }

    /** 회복 (숫자) · 넘친 만큼 overFor 틱 보호막 (최대 체력 × overCap 까지). 이 사람의 회복 (파티 기여도). 실제로 오른 체력 */
    static double healOver(ServerPlayer sp, Jobs.Job j, ServerPlayer to, double amount) {
        if (to == null || !(amount > 0)) return 0;
        int prev = Tasks.actor(sp.getId());
        try {
            double got = JobTraits4.heal(to, amount);
            double over = amount - got;
            if (over > 0.05 && RpgHealth.isRpgMode(to) && to.isAlive()) {
                double max = RpgHealth.maxOf(to);
                double added = RpgHealth.addShield(to, over, (int) trait(j, "overFor", 80), max * trait(j, "overCap", 0.15));
                if (added > 0.05 && RuneKit.fxQuota("priestOver" + to.getId(), 1) && to.level() instanceof ServerLevel level) {
                    boolean saint = flower(j);
                    if (saint) JobFx14.lotus(level, V.up(to.position(), 0.08), 0.8, 2, 4, 0.5, false, Opt.of("alpha", 0.85, "vel", RuneKit.bodyVel(to)), PETAL, PETAL_CORE);
                    JobFx.aegis(level, V.up(to.position(), 1.1), 0.4, j, 0, 0.4, (to == sp ? JobFx.hide1p(sp) : Opt.empty()).with("vel", RuneKit.bodyVel(to), "alpha", 0.8));
                }
            }
            return got;
        } finally {
            Tasks.actor(prev);
        }
    }

    /** 축복: o 에게 blessFor 틱 가하는 피해 + bless · 머리 위 금빛 고리 · 몸의 빛 */
    private static void blessOn(ServerPlayer sp, Jobs.Job j, ServerPlayer o) {
        double v = trait(j, "bless", 0.05);
        int ticks = (int) trait(j, "blessFor", 100);
        BLESS.put(o.getUUID(), new double[] {Tasks.now() + ticks, v});
        ServerLevel level = o.level();
        JobFx.halo(level, V.up(o.position(), o.getBbHeight() + 0.4), 0.5, GOLD, DAWN, 0.9, (o == sp ? JobFx.hide1p(sp) : Opt.empty()).with("vel", RuneKit.bodyVel(o)));
        JobFx.aura(o, GOLD, DAWN, 2.4, 0.7, 0.7);
        SkillFx.play(level, "block.beacon.power_select", o.position(), 1.8, 0.5);
        if (o != sp) Notify.notify(o, "§e§l축복 §7— " + sp.getName().getString() + " §7님 · 5초 주는 피해 +" + Math.round(v * 100) + "%", 40);
    }

    /** 축복이 걸렸는지 (시험) */
    public static boolean blessed(ServerPlayer p) {
        return blessMult(p) > 1;
    }

    /** 시험용: 축복을 걷음 (앞 단계의 축복 5초가 다음 스킬의 첫 타들에만 +5% 로 남지 않게) */
    public static void testUnbless(ServerPlayer p) {
        if (p != null) BLESS.remove(p.getUUID());
    }

    private static double blessMult(ServerPlayer p) {
        if (p == null || BLESS.isEmpty()) return 1;
        double[] b = BLESS.get(p.getUUID());
        return b != null && b[0] > Tasks.now() ? 1 + b[1] : 1;
    }

    // ------------------------------------------------------------ 세인트 꽃씨

    private static String seedKey(ServerPlayer sp, LivingEntity e) {
        return sp.getUUID() + "|" + e.getUUID();
    }

    /** 이 세인트가 e 에 심은 꽃씨 (시험) */
    public static int seeds(ServerPlayer sp, LivingEntity e) {
        Seed s = e == null ? null : SEEDS.get(seedKey(sp, e));
        return s == null || s.until <= Tasks.now() ? 0 : s.n;
    }

    /** 꽃씨 +add (최대 seedMax · seedFor 틱): 가득이면 핌 (엘리시움 블룸 동안은 모임) */
    static void seed(ServerPlayer sp, Jobs.Job j, LivingEntity e, int add) {
        seed(sp, j, e, add, false);
    }

    /** 같은 것 — later = 피는 것을 1틱 뒤로 (평타 맞힘 훅 — 피해를 처리하는 도중에 또 피해를 넣지 않게) */
    static void seed(ServerPlayer sp, Jobs.Job j, LivingEntity e, int add, boolean later) {
        if (!line(j) || e == null || !e.isAlive() || e.isRemoved()) return;
        int max = Math.max(1, (int) trait(j, "seedMax", 5));
        long now = Tasks.now();
        Seed s = SEEDS.computeIfAbsent(seedKey(sp, e), k -> new Seed(sp.getUUID(), e));
        if (s.until <= now) s.n = 0;
        int before = s.n;
        s.n = Math.min(max, s.n + add);
        s.until = now + (long) trait(j, "seedFor", 160);
        if (s.n > before && e.level() instanceof ServerLevel level && RuneKit.fxQuota("saintSeedPop", 6)) {
            if (flower(j)) {
                JobFx14.bloom(level, budAt(sp, e, s.n - 1, s.n), 0.2, 0, 2, 0.35, false, Opt.of("vel", RuneKit.entVel(e)), PETAL, PETAL_CORE);
                SkillFx.play(level, "block.azalea_leaves.place", e.position(), 1.6 + s.n * 0.08, 0.35);
            } else {
                // 성흔: 빛의 낙인이 하나 더 새겨짐 — 작은 금빛 십자가 번쩍 · 빛 조각
                Vec3 at = budAt(sp, e, s.n - 1, s.n);
                JobFx.healCross(level, at, 0.2, GOLD, DAWN, 0.35, Opt.of("vel", RuneKit.entVel(e)));
                JobFx.burst(level, at, 0.22, GOLD, DAWN, 0.2, Opt.of("vel", RuneKit.entVel(e)));
                SkillFx.play(level, "block.amethyst_block.chime", e.position(), 1.5 + s.n * 0.08, 0.4);
            }
        }
        if (s.n >= max && !HOLD.contains(sp.getUUID())) {
            int n = s.n;
            SEEDS.remove(seedKey(sp, e));
            if (later) {
                String life = RuneKit.lifeToken(sp);
                Tasks.later(1, () -> {
                    if (RuneKit.sameLife(sp, life) && e.isAlive() && !e.isRemoved()) bloom(sp, j, e, n, 1.0, false);
                });
            } else bloom(sp, j, e, n, 1.0, false);
        }
    }

    /** 꽃씨를 모두 거둠 (로즈 가든 끝 · 엘리시움 블룸 마지막 — 거둔 수) */
    static int takeSeeds(ServerPlayer sp, LivingEntity e) {
        Seed s = e == null ? null : SEEDS.remove(seedKey(sp, e));
        return s == null || s.until <= Tasks.now() ? 0 : s.n;
    }

    /** 엘리시움 블룸 동안: 꽃씨가 다섯이어도 피지 않고 모임 */
    public static void holdBlooms(ServerPlayer sp, boolean on) {
        if (on) HOLD.add(sp.getUUID());
        else HOLD.remove(sp.getUUID());
    }

    /**
     * 꽃이 핌 (꽃씨 n): 위력 × bloom × scale (마법 · 특성 피해 — 꽃씨를 더하지 않음) · 둘레 bloomRange 칸 아군 모두 최대 체력 × bloomHeal × scale 회복. big = 큰 숫자.
     * 피해는 바로 (몹의 연속 피해 막기 시간 없이 — 같은 틱에 맞은 스킬 다음 타의 틱이 밀리지 않게: 미뤄 넣으면 그 뒤 타가 모두 10틱씩 밀렸음)
     */
    static void bloom(ServerPlayer sp, Jobs.Job j, LivingEntity e, int n, double scale, boolean big) {
        SEEDS.remove(seedKey(sp, e));
        ServerLevel level = sp.level();
        double P = JobSystem.power(sp, j);
        if (Kit.canHit(sp, e)) e.damageCooldownTime = 0;
        double dealt = JobKit.hit(sp, e, j, P, trait(j, "bloom", 1.5) * scale, true, big);
        if (dealt > 0 && light(j) && e.level() instanceof ServerLevel el) stigmaBurst(el, j, e);
        else if (dealt > 0 && e.level() instanceof ServerLevel el) {
            Vec3 b = Kit.bodyPoint(e);
            double pad = Kit.bodyPad(e);
            JobFx14.bloom(el, b, 0.9 + pad * 0.4, 2, 6, 0.6, false, Opt.of("vel", RuneKit.entVel(e)), PETAL, PETAL_CORE);
            JobFx14.bloom(el, b, 1.2 + pad * 0.4, 3, 4, 0.5, false, Opt.of("alpha", 0.35, "coreAlpha", 0.3, "vel", RuneKit.entVel(e)), GOLD, JobTraits14.GOLD_CORE);
            JobFx14.lotus(el, V.up(e.position(), 0.06), 1.3 + pad, 2, 5, 0.6, false, Opt.of("alpha", 0.85), PETAL, PETAL_CORE);
            for (int i = 0; i < 8; i++) {
                double a = i * JobTraits14.TAU / 8 + Kit.rand() * 0.3;
                Vec3 dd = V.unit(new Vec3(Math.cos(a), 0.3 + Kit.rand() * 0.6, Math.sin(a)));
                JobTraits14.petal(el, V.add(b, dd, 0.3), dd, 3.5 + Kit.rand() * 2, 0.15, 0.6, Opt.empty());
            }
            SkillFx.play(el, "block.cherry_leaves.break", b, 1.0, 0.9);
            SkillFx.play(el, "block.amethyst_block.resonate", b, 1.5, 0.6);
        }
        double heal = trait(j, "bloomHeal", 0.03) * scale;
        for (ServerPlayer o : JobTraits4.allies(sp, sp.position(), trait(j, "bloomRange", 10))) {
            healOver(sp, j, o, RpgHealth.maxOf(o) * heal);
            if (!RuneKit.fxQuota("saintBloomHeal", 6)) continue;
            Opt who = (o == sp ? JobFx.hide1p(sp) : Opt.empty()).with("vel", RuneKit.bodyVel(o));
            if (light(j)) JobFx.healCross(o.level(), V.up(o.position(), o.getBbHeight() + 0.55), 0.3, GOLD, DAWN, 0.5, who);
            else JobFx14.bloom(o.level(), V.up(o.position(), o.getBbHeight() + 0.55), 0.3, 2, 5, 0.5, false, who, PETAL, PETAL_CORE);
        }
    }

    /**
     * 2026-12-27 성흔이 터짐 (빛의 성녀 — 낙인 다섯): 하늘에서 3D 빛의 창이 적에게 내리꽂힘 (2틱 — 피해는 꽂히는 틱에 bloom 이 넣음) → 금빛 빛기둥 · 터짐 · 땅의 빛
     * 고리 · 십자 빛살 · 깃털
     */
    static void stigmaBurst(ServerLevel level, Jobs.Job j, LivingEntity e) {
        Vec3 g = V.up(e.position(), 0.15);
        Vec3 b = Kit.bodyPoint(e);
        double pad = Kit.bodyPad(e);
        Vec3 vel = RuneKit.entVel(e);
        lightSpear(level, V.up(b, 7.0 + pad), V.up(g, 0.1), 2, 3.4 + pad * 0.6, 8);
        JobFx.beam(level, V.up(g, 9), V.up(g, 0.1), GOLD, DAWN, 2.2 + pad, 0.45, Opt.of("alpha", 0.95));
        RuneKit.later(2, () -> {
            if (!(e.level() instanceof ServerLevel el)) return;
            Vec3 bb = Kit.bodyPoint(e);
            JobFx.burst(el, bb, 1.1 + pad * 0.4, GOLD, DAWN, 0.45, Opt.of("vel", vel));
            JobFx.healCross(el, V.up(bb, 0.4), 0.75 + pad * 0.3, GOLD, DAWN, 0.5, Opt.of("vel", vel, "alpha", 0.95));
            JobFx.ring(el, V.up(e.position(), 0.08), 1.6 + pad, j, false, 0.5, Opt.of("alpha", 0.9));
            JobFx.feathers(el, V.up(bb, 0.3), 8, 0.9 + pad * 0.3, 0.32, GOLD, DAWN, 1.2, Opt.empty());
            SkillFx.play(el, "item.trident.hit", bb, 0.9, 0.9);
            SkillFx.play(el, "block.amethyst_block.resonate", bb, 1.6, 0.6);
        });
    }

    /** 꽃봉오리 i 번째 (n 개 중) 자리: 머리 위 · 세인트가 보는 쪽에서 가로로 (다섯이 넘으면 줄을 바꿈 — 최대 다섯) */
    static Vec3 budAt(ServerPlayer sp, LivingEntity e, int i, int n) {
        Vec3 right = V.rightOf(Kit.facingOf(sp));
        double gap = 0.3 + Kit.bodyPad(e) * 0.1;
        double x = (i - (n - 1) / 2.0) * gap;
        return V.add(RuneKit.overHead(e, 0.45), right, x);
    }

    // ------------------------------------------------------------ 세인트 버터플라이 댄스 (나비)

    /** 쉬는 나비 수 (시험) */
    public static int restingFlies(ServerPlayer sp) {
        State st = STATES.get(sp.getUUID());
        if (st == null || !JobTraits.stanceOn(sp, DANCE)) return 0;
        long now = Tasks.now();
        int n = 0;
        for (long t : st.flies) if (t <= now) n++;
        return n;
    }

    /** 나비 i 가 맴도는 자리 (몸 둘레 · 높이를 달리) */
    static Vec3 flyAt(ServerPlayer sp, int i, long now) {
        double a = now * 0.16 + i * JobTraits14.TAU / 3;
        double h = 1.0 + (i % 3) * 0.35 + Math.sin(now * 0.2 + i) * 0.15;
        return V.up(V.add(sp.position(), new Vec3(Math.cos(a), 0, Math.sin(a)), 1.05), h);
    }

    /** 맞은 적 e 에게 쉬는 나비 하나가 날아가 한 번 더 침 (평타 × ratio · 꽃씨 +1) → 가장 다친 아군에게 날아가 회복 → back 틱 뒤 다시 맴돎 */
    static void butterfly(ServerPlayer sp, Jobs.Job j, LivingEntity e) {
        if (!flower(j) || !JobTraits.stanceOn(sp, DANCE) || e == null || !e.isAlive() || e.isRemoved()) return;
        Jobs.Skill k = j.skill(DANCE);
        if (k == null) return;
        State st = of(sp);
        long now = Tasks.now();
        int n = Math.max(1, Math.min(st.flies.length, (int) k.num("butterflies", 3)));
        int idx = -1;
        for (int i = 0; i < n; i++) {
            if (st.flies[i] <= now) {
                idx = i;
                break;
            }
        }
        if (idx < 0) return;
        int out = 6;
        int toAlly = 6;
        int back = Math.max(0, (int) k.num("back", 20));
        st.flies[idx] = now + out + toAlly + back;
        ServerLevel level = sp.level();
        Vec3 from = flyAt(sp, idx, now);
        Vec3 at = Kit.bodyPoint(e);
        JobFx14.flyTo(level, from, at, out, 0.34, 0.6, Opt.of("alpha", 0.95), GOLD, JobTraits14.GOLD_CORE);
        String life = RuneKit.lifeToken(sp);
        double ratio = k.num("ratio", 0.5);
        double allyHeal = k.num("allyHeal", 0.01);
        RuneKit.later(out, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 hitAt = e.isAlive() && !e.isRemoved() ? Kit.bodyPoint(e) : at;
            Weapon w = RpgCombat.weaponOf(sp.getMainHandItem());
            if (e.isAlive() && !e.isRemoved() && w != null && "scepter".equals(w.type())) {
                RpgCombat.bonusHit(sp, e, w, ratio);
                seed(sp, j, e, 1);
                if (e.level() instanceof ServerLevel el) {
                    JobFx14.fly(el, hitAt, 0.45, 6, 2, 0.3, false, Opt.empty(), GOLD, JobTraits14.GOLD_CORE);
                    SkillFx.play(el, "block.amethyst_block.hit", hitAt, 1.8, 0.4);
                }
            }
            ServerPlayer to = lowest(sp, sp.position(), trait(j, "graceRange", 10));
            if (to == null) return;
            Vec3 dest = chest(to);
            JobFx14.flyTo(level, hitAt, dest, toAlly, 0.34, 0.6, Opt.of("alpha", 0.95), GOLD, JobTraits14.GOLD_CORE);
            RuneKit.later(toAlly, () -> {
                if (!RuneKit.sameLife(sp, life) || to.isRemoved() || to.isDeadOrDying()) return;
                healOver(sp, j, to, RpgHealth.maxOf(to) * allyHeal);
                if (RuneKit.fxQuota("saintFlyHeal", 3)) JobFx14.bloom(to.level(), V.up(to.position(), to.getBbHeight() + 0.5), 0.25, 2, 5, 0.45, false, (to == sp ? JobFx.hide1p(sp)
                        : Opt.empty()).with("vel", RuneKit.bodyVel(to)), PETAL, PETAL_CORE);
            });
        });
    }

    /** 버터플라이 댄스를 쓸 때: 나비 셋 모두 쉼 */
    static void danceStart(ServerPlayer sp) {
        java.util.Arrays.fill(of(sp).flies, 0);
    }

    // ------------------------------------------------------------ 태세 연출 · 끝 · 틱

    /** 배틀 프레이어를 쓸 때: 등 뒤 작은 빛 날개 둘 (태세 동안 — LightWings) · 쏜 수를 셈 */
    static void prayerStart(ServerPlayer sp, int ticks) {
        State st = of(sp);
        st.prayerShots = 0;
        if (st.prayerWings != null) st.prayerWings.end();
        LightWings wings = new LightWings(sp, 1, 1.4, ticks, 8, 2, 0.75, SPEAR_GROOVE, GOLD);
        wings.keep = () -> JobTraits.stanceOn(sp, PRAYER);
        st.prayerWings = wings;
    }

    /** 태세 연출 (JobTraits14.stanceFx — 8틱마다): 배틀 프레이어 (홀 머리의 빛 · 발밑 빛 고리) · 버터플라이 댄스 (맴도는 나비) */
    static boolean stanceFx(ServerPlayer sp, Jobs.Job j, String stance) {
        ServerLevel level = sp.level();
        long now = Tasks.now();
        if (PRAYER.equals(stance)) {
            Vec3 t = tip(sp);
            JobFx.burst(level, t, 0.22, GOLD, DAWN, 0.4, JobFx.hide1p(sp).with("vel", RuneKit.bodyVel(sp), "alpha", 0.8));
            SkillFx.fx(level, "rpg:arrow_spark", t, Opt.of("dir", V.UP, "speed", 1.2, "size", 0.12, "grow", 0.6, "life", 0.4, "color", DAWN, "alpha", 0.95));
            if (now % 32 == 0) JobFx.halo(level, V.up(sp.position(), 0.08), 1.3, GOLD, DAWN, 0.8, Opt.of("vel", RuneKit.bodyVel(sp), "alpha", 0.6));
            return true;
        }
        if (DANCE.equals(stance)) {
            State st = of(sp);
            Jobs.Skill k = j.skill(DANCE);
            int n = Math.max(1, Math.min(st.flies.length, k == null ? 3 : (int) k.num("butterflies", 3)));
            Vec3 vel = RuneKit.bodyVel(sp);
            for (int i = 0; i < n; i++) {
                if (st.flies[i] > now) continue;
                Vec3 p = flyAt(sp, i, now);
                Vec3 q = flyAt(sp, i, now + 8);
                Vec3 d = V.sub(q, p);
                double len = V.len(d);
                JobFx14.fly(level, p, 0.3, 0, 6, 0.42, true, Opt.of("alpha", 0.95, "vel", vel, "dir", len > 1e-3 ? V.scale(d, 1 / len) : V.UP, "speed", len / 0.4),
                        GOLD, JobTraits14.GOLD_CORE);
            }
            return true;
        }
        return false;
    }

    /** 태세가 끝남 (JobTraits14.stanceEnded): 배틀 프레이어 → 날개를 접음 · 버터플라이 댄스 → 나비가 반짝이로 흩어짐 */
    static void stanceEnded(ServerPlayer sp, String id) {
        State st = STATES.get(sp.getUUID());
        if (PRAYER.equals(id)) {
            if (st != null && st.prayerWings != null) {
                st.prayerWings.end();
                st.prayerWings = null;
            }
            JobFx.feathers(sp.level(), V.up(sp.position(), 1.6), 5, 0.5, 0.16, GOLD, DAWN, 1.0, Opt.empty());
            SkillFx.play(sp.level(), "block.amethyst_block.chime", sp.position(), 0.9, 0.6);
        } else if (DANCE.equals(id)) {
            for (int i = 0; i < 3; i++) JobFx14.fly(sp.level(), flyAt(sp, i, Tasks.now()), 0.3, 6, 2, 0.4, false, Opt.empty(), GOLD, JobTraits14.GOLD_CORE);
            if (st != null) java.util.Arrays.fill(st.flies, 0);
        }
    }

    /** 사람마다 (4틱마다 — JobTraits14.tick): 할 일 없음 (자리 — 꽃봉오리는 tickGlobal) */
    static void tick(ServerPlayer sp, Jobs.Job j, long now) {}

    /** 서버 틱: 꽃봉오리 다시 그림 (10틱마다) · 끝난 꽃씨 · 축복 지움 */
    private static void tickGlobal(MinecraftServer server) {
        long now = Tasks.now();
        if (now % 10 == 0 && !SEEDS.isEmpty()) {
            for (Iterator<Seed> it = SEEDS.values().iterator(); it.hasNext(); ) {
                Seed s = it.next();
                if (s.until <= now || s.e.isRemoved() || !s.e.isAlive() || s.n <= 0) {
                    it.remove();
                    continue;
                }
                if (!(s.e.level() instanceof ServerLevel level) || !RuneKit.fxQuota("saintBuds", 16)) continue;
                ServerPlayer sp = RuneKit.player(level, s.saint);
                if (sp == null) continue;
                boolean lit = light(JobSystem.job(sp));
                for (int i = 0; i < s.n; i++) {
                    if (lit) {
                        // 성흔 (빛의 성녀): 머리 위 금빛 낙인 (작은 빛의 십자) — 넷부터 크고 밝게
                        JobFx.healCross(level, budAt(sp, s.e, i, s.n), 0.15 + (s.n >= 4 ? 0.04 : 0), GOLD, DAWN, 0.55, Opt.of("vel", RuneKit.entVel(s.e), "fade", 0.3,
                                "alpha", s.n >= 4 ? 1.0 : 0.85));
                    } else {
                        JobFx14.bloom(level, budAt(sp, s.e, i, s.n), 0.17 + (s.n >= 4 ? 0.03 : 0), s.n >= 4 ? 1 : 0, 1, 0.55, false, Opt.of("vel", RuneKit.entVel(s.e), "fade",
                                0.3, "alpha", 0.95), PETAL, PETAL_CORE);
                    }
                }
            }
        }
        if (now % 20 == 0 && !BLESS.isEmpty()) BLESS.values().removeIf(b -> b[0] <= now);
    }

    // ------------------------------------------------------------ 3D 빛의 창

    /**
     * 3D 빛의 창 (rpg:vfx/light_spear — 얼음 여왕의 창 꼴 · 금빛 대 · 금빛 날 · 흰 홈) 하나: 촉이 from 에서 to 로 ticks 틱 (곧게) → 촉이 조금 박힌 채 hold 틱 → 작아지며 사라짐. len = 창 길이 (칸)
     */
    static void lightSpear(ServerLevel level, Vec3 from, Vec3 to, int ticks, double len, int hold) {
        Vec3 d = V.sub(to, from);
        double dist = V.len(d);
        if (dist < 0.2) return;
        Vec3 u = V.scale(d, 1 / dist);
        double sc = RuneProps.scaleFor(len, RuneProps.FROST_SPEAR_LEN);
        double tipOff = SPEAR_TIP_PX / 16.0 * sc;
        int n = Math.max(1, ticks);
        Vfx.Fx fx = RuneProps.fx(level, from, n + hold + 10);
        Vec3 side = V.cross(u, V.UP);
        if (V.len(side) < 1e-3) side = new Vec3(1, 0, 0);
        Quaternionf rot = RuneProps.along(u, side);
        Vec3 g0 = V.add(from, u, -tipOff);
        Vec3 g1 = V.add(to, u, -tipOff * 0.82);
        // 2026-12-27 금빛 빛의 창 (CI 52055367621 영상: 얼음 여왕의 창은 물들이지 않는 대 · 고리가 얼음빛이라 하늘빛 강철 창으로 보였음)
        Vfx.Prop p = RuneProps.prop(fx, RuneProps.LIGHT_SPEAR, g0, RuneProps.FROST_SPEAR_GRIP, rot, sc, SPEAR_BLADE, SPEAR_GROOVE);
        fx.on(1, () -> p.to(g1, null, sc, Math.max(1, n - 1)));
        fx.on(n + hold, () -> p.to(V.add(g1, u, -0.3), null, sc * 0.12, 6));
        fx.on(n + hold + 6, p::remove);
    }

    /** 땅 (턱 하나 위아래) */
    static Vec3 ground(ServerLevel level, Vec3 p) {
        return new Vec3(p.x, RuneKit.groundAt(level, p, p.y), p.z);
    }
}
