package mmorpg.fabric.gear;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.core.Jobs;
import mmorpg.core.Obj;
import mmorpg.core.Weapon;
import mmorpg.core.WeaponConcepts;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.job.ElementSystem;
import mmorpg.fabric.job.JobSystem;
import mmorpg.fabric.rune.RuneProps;
import mmorpg.fabric.rune.RuneSwords;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import mmorpg.fabric.vfx.VfxKit;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-11 무기 컨셉: 초월 컨셉 무기의 특수 능력 (사용자 "초월급은 특수 능력이 존재함" — rules_more.json WEAPON_CONCEPTS.special).
 *
 * <p>2026-12-30 미스틸테인 「맹세하지 않은 가지」 (사용자 "레바테인 … 고귀등급으로 하향시키고 초월등급은 다른걸로 만들거임" → 카드 "미스틸테인 — 빛의 신을 죽인
 * 겨우살이. 하얀 가지 날에 금빛 열매, 방어를 뚫고 꿰뚫음"): 그 무기를 오른손에 들고 적을 맞힐 때마다 겨우살이 열매가 하나 맺힌다 (최대 stacks · 마지막으로 맺힌 뒤
 * secs 초 — 한 틱의 여러 타격은 하나). 열매가 가득 맺힌 뒤의 타격이 흰 가지 창을 부른다: 창은 맞은 적을 꿰뚫고 그 뒤로 length 칸을 날아가며 창에서 width 칸 안의 적
 * 모두 (맞은 적도) 에게 그 타격 피해의 burst % 를 준다 (몬스터는 방어력이 없어 "방어를 뚫음" 은 줄지어 꿰뚫음으로). 창의 피해는 열매를 맺지 않는다. 종류 (검 · 활 · 완드 …)
 * 와 무관하게 평타 · 직업 스킬 · 룬 모두 맺는다. (레바테인 「종말의 불꽃」 은 영웅으로 내려가며 없어짐 — 특수 능력은 초월만)
 *
 * <p>연출 (3D 효과 엔진 — 모드가 없어도 보임 · tools/vfx_mistil.py 의 모델): 등 뒤에 부서진 후광이 열려 천천히 돌고 열매가 한 알씩 맺힘 · 한 음씩 올라가는 소리 → 창이
 * 나갈 때 맞은 적 앞에 커다란 후광이 열리고, 오른쪽 어깨 위에서 흰 가지 창이 솟아 후광 한가운데를 꿰뚫고 금빛 일섬을 그으며 날아감 → 후광은 조각조각 부서져 튐. 화면 흔들림 없음.
 */
public final class WeaponPowers {
    private WeaponPowers() {}

    private static final class S {
        int berries;
        long until;
        long last = -1;
        Halo halo;
    }

    private static final Map<UUID, S> STATE = new ConcurrentHashMap<>();
    /** 창의 피해를 주는 중 (그 피해가 다시 열매를 맺지 않게 — 서버 스레드만) */
    private static boolean piercing;

    /** 신의 금빛 피 · 흰 금 심 · 짙은 금 */
    private static final double[] GOLD = {1.0, 0.76, 0.22};
    private static final double[] CORE = {1.0, 0.97, 0.84};
    private static final double[] AMBER = {0.96, 0.56, 0.08};
    private static final int OUTLINE = 0xFFD24E;

    /** 등 뒤의 부서진 후광 (열매 1 ~ 5알): 고리 가운데 (모델 픽셀) · 바깥 지름 (픽셀) */
    private static final String HALO = "rpg:vfx/mistil_halo_";
    private static final double[] HALO_MID = {8, 6.5, 7.5};
    private static final double HALO_D = 46;
    /** 흰 가지 창: 가운데 (모델 픽셀) · 길이 (픽셀) · 끝 +y */
    private static final String SPEAR = "rpg:vfx/mistil_spear";
    private static final double[] SPEAR_MID = {8, 8, 8};
    private static final double SPEAR_LEN = 47.5;
    /** 창의 길이 (칸) · 창이 맞은 적에 닿는 틱 · 끝에 닿는 틱 */
    private static final double SPEAR_BLOCKS = 6.0;
    static final int HIT_AT = 5;
    private static final int END_AT = 11;
    /** 부서진 후광의 조각 셋 (바깥쪽 +y): 가운데 (모델 픽셀) · 고리의 굵은 곳 반지름 (픽셀) */
    private static final String SHARD = "rpg:vfx/mistil_shard_";
    private static final double[][] SHARD_MID = {{8, 7, 8}, {8, 7, 8}, {8, 8, 7.5}};
    private static final double HALO_R = 17;
    /** 칠한 금빛 그림 묶음 (아스널 킹 — 일섬 · 섬광 · 충격 고리) */
    private static final String LIB = "ak";

    /** ArmorSystem.init */
    static void init() {
        DamageNumbers.HitHook hit = DamageNumbers.hitHook;
        DamageNumbers.hitHook = (a, v, d, c) -> {
            hit.hit(a, v, d, c);
            try {
                onHit(a, v, d);
            } catch (RuntimeException e) {
                mmorpg.fabric.Mmorpg.LOG.warn("[mmorpg] weapon power", e);
            }
        };
        mmorpg.fabric.RpgLeave.register((handler, server) -> {
            S s = STATE.remove(handler.player.getUUID());
            if (s != null && s.halo != null) s.halo.drop();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATE.clear());
    }

    /** 지금 맺힌 열매 (시간이 지났으면 0 — 시험) */
    public static int berries(ServerPlayer sp) {
        return berriesOf(sp == null ? null : STATE.get(sp.getUUID()));
    }

    private static int berriesOf(S s) {
        return s == null || Tasks.now() >= s.until ? 0 : s.berries;
    }

    /** 시험 · 사진: 열매를 정함 */
    public static void setBerries(ServerPlayer sp, int n, int ticks) {
        S s = STATE.computeIfAbsent(sp.getUUID(), k -> new S());
        s.berries = Math.max(0, n);
        s.until = Tasks.now() + ticks;
        s.last = -1;
        if (s.berries > 0) halo(sp, s);
    }

    /** 시험: 등 뒤에 후광이 떠 있는지 */
    public static boolean haloOpen(ServerPlayer sp) {
        S s = sp == null ? null : STATE.get(sp.getUUID());
        return s != null && s.halo != null && s.halo.live();
    }

    /** 오른손에 든 무기의 특수 능력 규칙 (쓸 수 없는 무기 · 능력 없는 무기는 null) */
    static Obj specialOf(ServerPlayer sp) {
        Weapon w = WeaponData.concept(sp.getMainHandItem());
        WeaponConcepts.Concept c = WeaponConcepts.of(w);
        Obj rule = WeaponConcepts.special(c);
        if (rule == null || !RpgHealth.isRpgMode(sp) || !RpgCombat.lackOf(sp, w).isEmpty()) return null;
        return rule;
    }

    /** 맞힘 (DamageNumbers.hitHook — 맞은 것 · 실제로 깎인 체력) */
    static void onHit(ServerPlayer sp, LivingEntity victim, double dealt) {
        if (piercing || sp == null || victim == null || victim == sp || victim instanceof Player || !(dealt > 0)) return;
        Obj rule = specialOf(sp);
        if (rule == null) return;
        S s = STATE.computeIfAbsent(sp.getUUID(), k -> new S());
        long t = Tasks.now();
        if (s.last == t) return; // 한 틱의 여러 타격 (광역 스킬) 은 한 번만
        s.last = t;
        if (t >= s.until) s.berries = 0;
        int max = (int) Math.max(1, rule.numOr("stacks", 5));
        long hold = Math.round(rule.numOr("secs", 6) * 20);
        if (s.berries >= max) {
            s.berries = 0;
            s.until = 0;
            if (s.halo != null) s.halo.release();
            pierce(sp, victim, dealt * rule.numOr("burst", 50) / 100, rule);
            return;
        }
        s.berries++;
        s.until = t + hold;
        halo(sp, s);
        berryFx(sp, s.berries, max);
    }

    /** 열매 하나: 손 높이의 금빛 티 (맺힐수록 많이) · 한 음씩 올라가는 소리, 가득 차면 몸 둘레 금빛 고리 */
    private static void berryFx(ServerPlayer sp, int n, int max) {
        if (!(sp.level() instanceof ServerLevel level)) return;
        Vec3 at = V.up(sp.position(), 1.1);
        SkillFx.sparks(level, at, n >= max ? CORE : GOLD, 3 + n * 2, 2.2);
        SkillFx.play(level, "note.pling", at, 0.9 + 0.18 * n, 0.35);
        if (n >= max) {
            Vfx.Fx fx = Vfx.at(level, sp.position(), 14);
            VfxKit.ring(fx, sp.position(), 1.5, GOLD, 0, 10);
            SkillFx.play(level, "block.amethyst_block.chime", at, 1.5, 0.9);
        }
    }

    // ------------------------------------------------------------ 등 뒤의 부서진 후광

    private static void halo(ServerPlayer sp, S s) {
        if (!(sp.level() instanceof ServerLevel)) return;
        if (s.halo == null || !s.halo.live() || s.halo.fx.level() != sp.level()) {
            if (s.halo != null) s.halo.drop();
            s.halo = new Halo(sp, s);
        }
        s.halo.berry(Math.min(5, Math.max(1, s.berries)));
    }

    /**
     * 등 뒤 (어깨 높이) 에 떠서 몸을 따라다니는 후광 하나 — 열매가 맺힐 때마다 모델을 바꾸며 한 번 부풂 · 가득 차면 커지고 빨리 돎. 몸에 붙은 효과 (Vfx.worn — 모드 없는
     * 클라이언트의 주인도 3인칭에서 보고 1인칭에서는 숨음). 시간이 다 되거나 무기를 바꾸거나 죽으면 오므라들어 사라짐
     */
    private static final class Halo {
        final ServerPlayer sp;
        final S s;
        final Vfx.Fx fx;
        final Vfx.Prop p;
        int n;
        double k = 0.15;
        double bump;
        double roll = -60;
        Vec3 last;
        boolean closing;

        Halo(ServerPlayer sp, S s) {
            this.sp = sp;
            this.s = s;
            this.last = sp.position();
            this.fx = Vfx.worn((ServerLevel) sp.level(), sp.position(), 40, sp, false);
            this.n = 1;
            Vec3 f = Kit.facingOf(sp);
            this.p = fx.prop(HALO + 1, at(last, f), q -> q.grip(HALO_MID[0], HALO_MID[1], HALO_MID[2]).bright().to(at(last, f), rot(f, roll), scale(k), 0));
            fx.each(1, 20 * 60 * 10, 1, this::step);
        }

        boolean live() {
            return !closing && !fx.ended();
        }

        /** 어깨 뒤 */
        private static Vec3 at(Vec3 c, Vec3 f) {
            return V.add(V.up(c, 1.46), f, -0.62);
        }

        /** 고리의 앞뒤 (모델 x) = 보는 쪽 · 위 (모델 y) 는 그 둘레로 roll 도 돎 */
        private static Quaternionf rot(Vec3 f, double roll) {
            Vec3 y = RuneSwords.rot(V.UP, f, roll);
            return Vfx.basis(f, y, V.unit(V.cross(f, y)));
        }

        /** 지름 2칸 × 몫 */
        private static double scale(double k) {
            return RuneProps.scaleFor(2.0 * k, HALO_D);
        }

        void berry(int n) {
            if (n != this.n) p.look(HALO + n);
            this.n = n;
            this.bump = 0.22;
        }

        private void step(int t) {
            if (closing) return;
            boolean gone = sp.isRemoved() || sp.isDeadOrDying() || sp.level() != fx.level();
            if (gone) {
                drop();
                return;
            }
            Vec3 c = sp.position();
            Vec3 lead = V.sub(c, last);
            last = c;
            if (V.len(lead) > 3) lead = Vec3.ZERO;
            Vec3 cc = V.add(c, lead);
            Vec3 f = Kit.facingOf(sp);
            fx.ref(cc);
            if (berriesOf(s) == 0 || t % 5 == 0 && specialOf(sp) == null) {
                close(cc, f, 0.02, 40, 6);
                return;
            }
            boolean full = n >= 5;
            k += ((full ? 1.12 : 0.62 + 0.08 * n) - k) * 0.35;
            bump *= 0.72;
            roll += full ? 7 : 2.4;
            p.to(at(cc, f), rot(f, roll), scale(k + bump), 1);
        }

        /** 창이 나감: 한 번 활짝 커졌다가 사라짐 */
        void release() {
            if (closing) return;
            Vec3 f = Kit.facingOf(sp);
            ServerLevel lv = fx.level();
            fx.ref(sp.position());
            p.to(at(sp.position(), f), rot(f, roll + 50), scale(1.7), 2);
            closing = true;
            int t0 = fx.age();
            fx.on(t0 + 2, () -> {
                fx.ref(sp.position());
                Vec3 c = at(sp.position(), Kit.facingOf(sp));
                p.to(c, rot(f, roll + 120), scale(0.02), 3);
                VfxKit.sparks(Vfx.at(lv, c, 14), c, GOLD, 12, 1.6, 0);
            });
            fx.on(t0 + 6, this::drop);
        }

        private void close(Vec3 c, Vec3 f, double to, double turn, int ticks) {
            closing = true;
            p.to(at(c, f), rot(f, roll + turn), scale(to), ticks);
            fx.on(fx.age() + ticks + 1, this::drop);
        }

        void drop() {
            closing = true;
            fx.end();
        }
    }

    // ------------------------------------------------------------ 흰 가지 창

    /**
     * 꿰뚫는 줄 {시작 · 맞은 적 자리 · 끝 · 방향}: 맞은 적이 나와 비슷한 높이면 눕힌 줄 (낮은 적 · 거인의 가운데를 겨누면 땅 · 하늘로 새서 뒤의 적을 못 꿰뚫음), 높이 떠 있거나
     * 한참 아래면 그 적의 몸 가운데로. 시작 = 내 어깨 앞 (6칸보다 멀면 — 활 · 룬 — 맞은 적 6칸 앞), 끝 = 맞은 적 뒤로 length 칸 (시험이 봄)
     */
    public static Vec3[] pierceLine(ServerPlayer sp, LivingEntity victim, double length) {
        double h = Math.max(0.4, victim.getBbHeight());
        double chest = sp.getY() + 1.15;
        double y = Math.max(victim.getY() + h * 0.35, Math.min(victim.getY() + h * 0.75, chest));
        boolean level = Math.abs(y - chest) <= 1.2;
        Vec3 body = new Vec3(victim.getX(), level ? y : victim.getY() + h * 0.5, victim.getZ());
        Vec3 from = new Vec3(sp.getX(), level ? y : chest, sp.getZ());
        Vec3 d = V.sub(body, from);
        Vec3 dir = V.len(d) > 0.4 ? V.unit(d) : Kit.facingOf(sp);
        Vec3 start = V.add(body, dir, -Math.min(6, V.len(d)));
        return new Vec3[] {start, body, V.add(body, dir, length), dir};
    }

    /**
     * 흰 가지 창: 맞은 적 앞에 후광이 열리고 (0 ~ 4틱) 오른쪽 어깨 위에서 솟은 창이 HIT_AT 틱에 후광과 맞은 적을 꿰뚫어 END_AT 틱에 줄의 끝까지 — 피해는 HIT_AT 틱에 줄 위의
     * 적 모두에게 (원소가 적혀 있으면 그 원소 피해, 없으면 무속성 — 흰 숫자)
     */
    private static void pierce(ServerPlayer sp, LivingEntity victim, double amount, Obj rule) {
        if (!(victim.level() instanceof ServerLevel level) || !(amount > 0)) return;
        double width = rule.numOr("width", 1.5);
        Vec3[] line = pierceLine(sp, victim, rule.numOr("length", 12));
        pierceFx(sp, level, victim, line);
        String element = rule.strOr("element", "");
        Tasks.later(HIT_AT, () -> {
            if (sp.isRemoved() || sp.isDeadOrDying() || sp.level() != level) return;
            Set<LivingEntity> hit = new LinkedHashSet<>();
            if (Kit.canHit(sp, victim) && !(victim instanceof Player)) hit.add(victim);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(line[0], line[2]).inflate(width + 1))) {
                if (e instanceof Player || !Kit.canHit(sp, e)) continue;
                AABB box = e.getBoundingBox().inflate(width);
                if (box.contains(line[0]) || box.clip(line[0], line[2]).isPresent()) hit.add(e);
            }
            piercing = true;
            try {
                Runnable blow = () -> {
                    for (LivingEntity e : hit) {
                        int cd = e.damageCooldownTime;
                        e.damageCooldownTime = 0;
                        // 2026-12-12 그 타격 피해에는 공격 쪽 배율 (보스 · 일반 몬스터 피해 % — RpgCombat.pairMult 의 ArmorSystem.foeMult) 이 이미 들어 있다 →
                        // 창에 한 번 더 곱해지지 않게 미리 나눠 둠 (창 = 그 타격 피해의 burst % 그대로)
                        double base = amount / Math.max(1, ArmorSystem.foeMult(sp, e));
                        boolean ok = Kit.applySkillDamage(sp, e, base, false, Kit.Cause.MAGIC, DamageNumbers.Style.RUNE);
                        if (!e.isRemoved()) e.damageCooldownTime = Math.max(cd, 0);
                        if (ok && !element.isEmpty()) ElementSystem.onHit(sp, e);
                        if (e != victim) stab(level, V.up(e.position(), e.getBbHeight() * 0.5), Math.min(2.2, 1.0 + e.getBbWidth() * 0.5), 2);
                    }
                };
                if (element.isEmpty()) {
                    blow.run();
                } else {
                    Jobs.Job job = JobSystem.job(sp);
                    ElementSystem.with(element, job == null ? 0 : JobSystem.basePower(sp, job), true, blow); // 2026-12-24 직업 몫 배율 없이 (무기 능력)
                }
            } finally {
                piercing = false;
            }
        });
    }

    /** 꿰뚫린 자리: 금빛 섬광 · 흰 불티 */
    private static void stab(ServerLevel level, Vec3 at, double size, int delay) {
        Vfx.Fx fx = Vfx.at(level, at, 20 + delay);
        fx.on(delay, () -> flash(fx, at, size));
        VfxKit.sparks(fx, at, CORE, 7, 1.5, delay);
    }

    /** 칠한 금빛 섬광 (네 갈래 빛 — 카메라를 봄) */
    private static void flash(Vfx.Fx fx, Vec3 at, double size) {
        if (!Vfx.hasSheet(LIB + "_flash")) return;
        fx.sprite(LIB + "_flash", at).size(size).roll(Kit.rand() * 30 - 15, 0).play(fx.age(), 0, 8, 1, false);
    }

    /** 칠한 금빛 충격 고리: 창이 날아가는 쪽 (dir) 을 보고 퍼짐 (앞뒤 두 장) */
    private static void shock(Vfx.Fx fx, Vec3 at, Vec3 dir, Vec3 up, double size) {
        if (!Vfx.hasSheet(LIB + "_shock_s")) return;
        for (int k = 0; k < 2; k++) {
            Vec3 z = V.scale(dir, k == 0 ? 1 : -1);
            fx.sprite(LIB + "_shock_s", at).fixed(Vfx.basis(V.unit(V.cross(up, z)), up, z)).size(size).play(fx.age(), 0, 10, 1, false);
        }
    }

    /** 칠한 금빛 일섬 (a → b): 그어짐 → 머묾 → 부풀어 터짐. 위 · 아래 · 양옆을 보는 네 장이라 어디서 봐도 줄로 보임 */
    private static void cut(Vfx.Fx fx, Vec3 a, Vec3 b, Vec3 up) {
        Vec3 d = V.sub(b, a);
        double len = V.len(d);
        if (len < 0.5 || !Vfx.hasSheet(LIB + "_cut")) return;
        Vec3 x = V.unit(d);
        Vec3 side = V.unit(V.cross(x, up));
        for (Vec3 n : new Vec3[] {up, V.scale(up, -1), side, V.scale(side, -1)}) {
            fx.sprite(LIB + "_cut", V.lerp(a, b, 0.5)).fixed(Vfx.basis(x, V.unit(V.cross(n, x)), n)).squash(1, 0.55).size(len / 0.94).play(fx.age(), 0, 8, 1, false);
        }
    }

    /** 후광이 부서짐: 고리 자리에서 조각 아홉이 바깥 · 창이 날아가는 쪽으로 튀며 돌다가 떨어져 사라짐 */
    private static void shatter(Vfx.Fx fx, Vec3 c, Vec3 dir, Vec3 up, double s) {
        int n = 9;
        double r = HALO_R / 16 * s;
        int t0 = fx.age();
        for (int i = 0; i < n; i++) {
            double a = i * 360.0 / n;
            Vec3 out = RuneSwords.rot(up, dir, a);
            Vec3 at = V.add(c, out, r);
            double[] mid = SHARD_MID[i % 3];
            double push = r * (0.7 + Kit.rand() * 0.6), fwd = 0.6 + Kit.rand() * 1.6;
            Vec3 axis = V.unit(new Vec3(Kit.rand() - 0.5, Kit.rand() - 0.5, Kit.rand() - 0.5));
            Quaternionf q0 = face(dir, up, a);
            Vfx.Prop p = fx.prop(SHARD + (i % 3 + 1), at, q -> q.grip(mid[0], mid[1], mid[2]).bright().to(at, q0, s, 0));
            fx.on(t0 + 1, () -> p.to(V.add(V.add(at, out, push), dir, fwd), tumble(q0, axis, 80), s, 3));
            fx.on(t0 + 4, () -> p.to(V.up(V.add(V.add(at, out, push * 1.7), dir, fwd * 1.9), -0.8 - Kit.rand()), tumble(q0, axis, 220), s * 0.12, 9));
            fx.on(t0 + 14, p::remove);
        }
    }

    private static Quaternionf tumble(Quaternionf q, Vec3 axis, double deg) {
        return new Quaternionf().rotateAxis((float) Math.toRadians(deg), (float) axis.x, (float) axis.y, (float) axis.z).mul(q);
    }

    private static void pierceFx(ServerPlayer sp, ServerLevel level, LivingEntity victim, Vec3[] line) {
        Vec3 body = line[1], end = line[2], dir = line[3];
        Vec3 right = V.rightOf(V.len(V.flat(dir)) > 0.1 ? V.unit(V.flat(dir)) : Kit.facingOf(sp));
        Vec3 up0 = V.unit(V.cross(right, dir));
        Vec3 up = up0.y < 0 ? V.scale(up0, -1) : up0;
        Vfx.Fx fx = Vfx.at(level, body, END_AT + 26);

        // 맞은 적 앞에 열리는 커다란 후광 (고리의 앞뒤 = 창이 날아가는 쪽) → 꿰뚫리면 산산이 부서짐
        double w = Math.max(0.5, victim.getBbWidth());
        double d = Math.max(2.8, Math.min(6.0, Math.max(victim.getBbHeight(), w) * 1.25));
        Vec3 gate = V.add(body, dir, -Math.min(V.len(V.sub(body, line[0])) * 0.6, w * 0.5 + 0.7));
        double gs = RuneProps.scaleFor(d, HALO_D);
        Vfx.Prop ring = fx.prop(HALO + 5, gate, q -> q.grip(HALO_MID[0], HALO_MID[1], HALO_MID[2]).bright().outline(OUTLINE).to(gate, face(dir, up, -100), gs * 0.08, 0));
        fx.on(1, () -> ring.to(gate, face(dir, up, 0), gs * 1.08, 3));
        fx.on(HIT_AT, () -> {
            ring.remove();
            shatter(fx, gate, dir, up, gs * 1.08);
        });

        // 흰 가지 창: 어깨 위에서 솟아 뒤로 당겨졌다가 → 맞은 적 → 줄의 끝. 넓은 면이 옆 (내 쪽 면은 조금 위) 을 봄 — 위를 보게 두면 1인칭에 그늘진 밑면이 보여 잿빛이었음
        Vec3 p0 = V.add(V.add(V.add(line[0], right, 1.15), up, 1.15), dir, -0.3);
        Vec3 back = V.add(p0, dir, -1.2);
        Vec3 aim = V.unit(V.sub(body, back));
        Vec3 broad = V.unit(V.add(right, up, -0.3));
        double ss = RuneProps.scaleFor(SPEAR_BLOCKS, SPEAR_LEN);
        Vfx.Prop spear = fx.prop(SPEAR, p0, q -> q.grip(SPEAR_MID[0], SPEAR_MID[1], SPEAR_MID[2]).bright().outline(OUTLINE).to(p0, shaft(aim, broad, -30), ss * 0.12, 0));
        fx.on(1, () -> spear.to(back, shaft(aim, broad, 0), ss, 2));
        fx.on(3, () -> spear.to(V.add(body, dir, -0.4), shaft(aim, broad, 5), ss, HIT_AT - 3));
        fx.on(HIT_AT, () -> spear.to(V.lerp(body, end, 0.45), shaft(dir, broad, 25), ss, 3));
        fx.on(HIT_AT + 3, () -> spear.to(end, shaft(dir, broad, 50), ss, END_AT - HIT_AT - 3));
        fx.on(END_AT + 4, () -> spear.to(V.add(end, dir, 0.6), shaft(dir, broad, 80), ss * 0.04, 5));
        fx.on(END_AT + 10, spear::remove);

        // 꿰뚫는 순간: 금빛 섬광 · 충격 고리 · 창이 지나갈 줄에 일섬
        fx.on(HIT_AT, () -> {
            flash(fx, body, Math.min(5.0, 2.6 + w));
            shock(fx, V.add(body, dir, 0.4), dir, up, d * 1.15);
            cut(fx, V.add(body, dir, 0.3), V.add(end, dir, 1.2), up);
            VfxKit.sparks(fx, body, GOLD, 16, 2.4, 0);
            VfxKit.sparks(fx, V.add(body, dir, 1.4), CORE, 10, 1.8, 1);
        });
        fx.on(END_AT, () -> shock(fx, end, dir, up, 3.0));
        fx.on(END_AT + 4, () -> {
            flash(fx, end, 2.4);
            VfxKit.sparks(fx, end, AMBER, 10, 1.8, 1);
        });
        SkillFx.play(level, "block.amethyst_block.resonate", gate, 1.4, 0.9);
        fx.on(2, () -> SkillFx.play(level, "item.trident.throw", back, 0.7, 1.0));
        fx.on(HIT_AT, () -> {
            SkillFx.play(level, "item.trident.hit", body, 0.75, 1.0);
            SkillFx.play(level, "block.amethyst_cluster.break", gate, 0.7, 1.0);
        });
    }

    /** 후광 고리: 앞뒤 (모델 x) = dir · 위 (모델 y) 가 up 에서 roll 도 돎 */
    private static Quaternionf face(Vec3 dir, Vec3 up, double roll) {
        Vec3 y = RuneSwords.rot(up, dir, roll);
        return Vfx.basis(dir, y, V.unit(V.cross(dir, y)));
    }

    /** 창: 끝 (모델 y) = dir · 넓은 면 (모델 x) 이 up 에서 roll 도 돎 */
    private static Quaternionf shaft(Vec3 dir, Vec3 up, double roll) {
        return RuneProps.along(dir, RuneSwords.rot(up, dir, roll));
    }
}
